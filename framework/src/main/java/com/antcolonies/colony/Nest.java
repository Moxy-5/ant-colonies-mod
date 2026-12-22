package com.antcolonies.colony;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.jetbrains.annotations.Nullable;

import com.antcolonies.ColonyFrameworkMod;
import com.antcolonies.block.FacedWall;
import com.antcolonies.block.GardenBed;
import com.antcolonies.block.SeedPileBlock;
import com.antcolonies.block.SoilRampBlock;
import com.antcolonies.block.SoilRamps;
import com.antcolonies.registry.ModTags;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/**
 * The underground nest of one colony: where its shaft and rooms go (the plan, see {@link NestPlan}), the next block to
 * dig, and which floor cells of each room are already dug out. Species-neutral: the plan will come from the species profile.
 */
public class Nest {
    /** How deep the entrance shaft goes, in blocks (will come from the species profile later). */
    public static final int SHAFT_DEPTH = 3;
    /**
     * Where the soil is too thin or too stony for the rooms at full depth, the whole nest sits one block higher
     * (the shaft is one block shorter). Never shallower than this.
     */
    public static final int MIN_SHAFT_DEPTH = 2;

    /** Nested Phase 6 record; deliberately absent in every existing layout. */
    public static final String PHASE6_KEY = "nestPhase6";

    private final Colony colony;
    private final BlockPos center;
    @Nullable
    private Phase6NestTrial phase6;
    @Nullable
    private NestLayout phase6PlannedLayout;
    @Nullable
    private Phase6NestLinks.Plan phase6Plan;
    private Phase6Routes phase6Routes = Phase6Routes.EMPTY;
    private long phase6RoutesTick = Long.MIN_VALUE;

    private record Phase6Routes(Set<BlockPos> openLinks, Set<BlockPos> protectedCells, Map<BlockPos, BlockPos> towardShaft,
            Set<BlockPos> bypass) {
        private static final Phase6Routes EMPTY = new Phase6Routes(Set.of(), Set.of(), Map.of(), Set.of());

        Set<BlockPos> reached() {
            return towardShaft.keySet();
        }
    }

    private static final String PHASE6_DIG_KEY = "nestPhase6Dig";
    private static final int PHASE6_MAX_PARTIAL_DIGS = 128;
    /** Bite progress for each active source. Legacy nests still restart a half-dug block on reload. */
    private final Map<BlockPos, Float> digProgress = new HashMap<>();

    /** Where the rooms go (see {@link #getLayout}); null until worked out. */
    @Nullable
    private NestLayout layout;
    /**
     * M8 step 1d: what a nest of ready spaces moved into ({@link #settle}), a word for the colony list ("a dead mound",
     * "under a fallen log", "the ground"); null for a nest dug from the plan ({@code nest.dug}).
     */
    @Nullable
    private String site;
    /**
     * Cells of a nest of ready spaces that are carved into a soil ramp rather than dug out (a sloping burrow's floor,
     * {@code docs/plans/soil-ramp.md}), each with the ramp's high side. Saved with the rooms.
     */
    private Map<BlockPos, Direction> ramps = Map.of();
    /**
     * How many levels of the nest the workers may dig (nest stages, see {@link #levelsUnlocked}): it only ever goes up.
     * Saved; nests from before nest stages may dig them all.
     */
    private int levelsUnlocked;
    /** The foraging tunnels of {@link #layout}, worked out once for it. */
    private List<NestPlan.ForagingTunnel> foragingTunnels = List.of();
    /**
     * The planned foraging tunnels as fitted to the ground (see {@link #fitToGround}), saved so they never move once
     * worked out (the mound growing over the land later must not change them). Null until worked out.
     */
    @Nullable
    private List<NestPlan.ForagingTunnel> fittedTunnels;
    @Nullable
    private NestLayout foragingTunnelsFor;
    /** The fit to the ground was left unfinished (a hole's land was not loaded): it is done as soon as that land is there. */
    private boolean fitUnfinished;
    /** The planned foraging tunnels and the new ones together, worked out again when either changes. */
    private List<NestPlan.ForagingTunnel> allForagingTunnels = List.of();
    private boolean allForagingTunnelsStale = true;
    /** The tunnels out to rich food, their feeding galleries and the runways of mud sheeting. Saved with the nest. */
    private final FoodWays foodWays;
    /** The cells that count as inside (see {@link #isInside}), worked out at most once a tick. */
    private Set<BlockPos> inside = Set.of();
    /** The mound's planned channel cells (tunnels, spire pieces, mouths): inside only where the block is built. */
    private Set<BlockPos> insideChannels = Set.of();
    /** The mud casts joined to a feeding gallery (see {@link #isInside}), each with the gallery cell it is joined to. */
    private Map<BlockPos, BlockPos> castGalleries = Map.of();
    /** The cells the colony's built home ({@link ColonyHooks.Structure}, the termites' mound) adds to the inside (see {@link #isStructureCell}). */
    private Set<BlockPos> structureCells = Set.of();
    private long insideTick = Long.MIN_VALUE;

    Nest(Colony colony) {
        this.colony = colony;
        this.center = colony.getCenter();
        this.foodWays = new FoodWays(colony, () -> {
            allForagingTunnelsStale = true;
            insideTick = Long.MIN_VALUE;
            if (phase6Cathedral()) {
                nestCellsTick = Long.MIN_VALUE;
                phase6RoutesTick = Long.MIN_VALUE;
            }
        });
    }

    /** Both explicitly created Phase 6 comparison scenes are marked; all existing nests are unmarked. */
    public boolean phase6Active() {
        return phase6 != null;
    }

    /** Only the Cathedral side of the comparison uses the trial geometry and mechanics. */
    public boolean phase6Cathedral() {
        return phase6 != null && phase6.cathedral();
    }

    /** The explicit comparison seed; meaningful only while {@link #phase6Active()}. */
    public long phase6Seed() {
        return phase6 == null ? 0L : phase6.seed();
    }

    /** Called by the sandbox only, when creating a fresh comparison colony, before placing trial construction. */
    public void configurePhase6Trial(boolean cathedral, long seed) {
        if (!Phase6NestTrial.supports(colony.getSpecies().toString(), colony.version())) {
            throw new IllegalStateException("Phase 6 requires a versioned Macrotermes trial colony");
        }
        if (phase6 != null) {
            throw new IllegalStateException("The Phase 6 layout cannot be changed after creation");
        }
        phase6 = new Phase6NestTrial(cathedral, seed);
        waysChanged();
    }

    /** Presence, even if unrecognized, is important when freezing or protecting a saved colony. */
    public static boolean hasPhase6Record(CompoundTag colonyTag) {
        return colonyTag.contains(PHASE6_KEY) || colonyTag.contains(PHASE6_DIG_KEY);
    }

    /** Read only the identity/format; the enclosing colony loader validates the supported colony version as well. */
    public static boolean canReadPhase6(CompoundTag colonyTag) {
        if (!hasPhase6Record(colonyTag)) {
            return true;
        }
        Phase6NestTrial trial = Phase6NestTrial.read(colonyTag);
        return trial != null && (!colonyTag.contains(PHASE6_DIG_KEY)
                || trial.cathedral() && readPhase6Dig(colonyTag) != null);
    }

    /**
     * The split, step S2: the colony's web of galleries changed its pieces or holes ({@link ColonyHooks.Underground}),
     * so the list of foraging tunnels and what counts as inside are out of date.
     */
    public void waysChanged() {
        allForagingTunnelsStale = true;
        insideTick = Long.MIN_VALUE;
        nestCellsTick = Long.MIN_VALUE;
        phase6RoutesTick = Long.MIN_VALUE;
    }

    /** {@link #nestCells}' answer for the game tick {@link #nestCellsTick} (review R1-21: it was built anew on every call). */
    private Set<BlockPos> nestCellsKept = Set.of();
    private long nestCellsTick = Long.MIN_VALUE;
    private int nestCellsShafts = -1;
    /** When the room planner last found no plan (land not loaded, or no room): not asked again for {@link #PLAN_AGAIN_TICKS}. */
    private long noPlanAt = Long.MIN_VALUE;
    /** A room plan that did not fit is tried again this often (ticks; review R1-20: it was tried on every call, many a tick). */
    private static final int PLAN_AGAIN_TICKS = 40;

    /**
     * M8 step 1d, a nest of ready spaces: for a species whose nest is not dug from the plan ({@code nest.dug} false), the
     * species lays out its rooms from what it found on the ground (an old termite mound's empty rooms, the soil under a
     * fallen log, a few rooms in the ground) and the colony settles in them. {@code rooms} as the plan's levels: each
     * room's {@code cells} are what is dug to reach it and the room itself, in digging order from the entrance (the
     * colony's center), with {@code wayIn} every block from the entrance to the room's door; cells already open are
     * simply not dug. The queen's room ({@link NestPlan.Kind#QUEEN}) is her home once its way in and its whole room are
     * open. Saved with the nest. {@code site} is a word for the colony list.
     */
    public void settle(String site, List<NestPlan.Chamber> rooms) {
        settle(site, rooms, Map.of());
    }

    /**
     * As {@link #settle(String, List)}, with cells of the rooms' ways carved into soil ramps ({@code ramps}: each
     * cell's high side) instead of dug out: a burrow's sloping floor ({@code docs/plans/soil-ramp.md}).
     */
    public void settle(String site, List<NestPlan.Chamber> rooms, Map<BlockPos, Direction> ramps) {
        this.site = site;
        this.ramps = Map.copyOf(ramps);
        this.layout = new NestLayout(List.copyOf(rooms), List.of(), List.of(), 0, Direction.NORTH, null, NestPlan.RoomSizes.DEFAULT);
        waysChanged();
    }

    /**
     * What a dug block of soil becomes: the soil ramp its plan carves it into ({@link #settle(String, List, Map)}), or
     * null if it is dug out whole (no ramp planned there, or none for that soil).
     */
    @Nullable
    public BlockState carvedInto(BlockPos pos, BlockState soil) {
        Direction highSide = ramps.get(pos);
        return highSide == null ? null : SoilRamps.carved(soil, highSide);
    }

    /** What a nest of ready spaces moved into (see {@link #settle}), or null for a nest dug from the plan. */
    @Nullable
    public String site() {
        return site;
    }

    /** For the colony list: " | nest in a dead mound, rooms open 2 of 4" for a nest of ready spaces, nothing otherwise. */
    public String describeSite(Level level) {
        if (site == null || layout == null) {
            return "";
        }
        int open = 0;
        for (NestPlan.Chamber room : layout.chambers()) {
            open += isFinished(level, room) ? 1 : 0;
        }
        return " | nest " + site + ", rooms open " + open + " of " + layout.chambers().size();
    }

    /** The tunnels out to rich food, their feeding galleries and the runways of mud sheeting (see {@link FoodWays}). */
    public FoodWays foodWays() {
        return foodWays;
    }

    /**
     * The next block to dig, or null if all the digging is done (or blocked). Order: the founding chamber if the
     * species has one (the shaft down to it, then its tunnel and room: the queen's first home), then the rest of the
     * entrance shaft, then the levels from the top down (the stair, the tunnel and the room of each: seed store,
     * nursery, queen, refuse chamber), then the side rooms (the termites' food store; only once the colony has workers),
     * then the foraging tunnels, and at foraging time a closed foraging hole at the end of one (see {@link ForagingHoles}).
     * While the colony is still founding (the queen alone), only the founding chamber is dug. The shaft is never
     * widened, so its walls stay solid for the ants to climb.
     */
    @Nullable
    public BlockPos findDigTarget(Level level) {
        return findDigTarget(level, null);
    }

    /**
     * Like {@link #findDigTarget(Level)}, for a worker that is about to dig ({@code digger}). Once the nest is dug, a
     * species that builds a mound goes on with the mound's digging (see {@link Mound#findDigTarget}): what has to be
     * cleared out of the mound, and the galleries for its soil.
     */
    @Nullable
    public BlockPos findDigTarget(Level level, @Nullable java.util.UUID digger) {
        return findDigTarget(level, digger, true);
    }

    /**
     * The next block of the nest's plan the builder numbers dig while the colony is away (the brain, step 2d, see
     * {@link BuildLife}): the same order as the real diggers, without what only the real ones do on the spot (opening
     * the plug or a foraging hole at foraging time, cutting grass on a runway) and without the mound's own digging
     * ({@link BuildLife} builds the mound itself).
     */
    @Nullable
    BlockPos findPlannedDigTarget(Level level) {
        return findDigTarget(level, null, false);
    }

    @Nullable
    private BlockPos findDigTarget(Level level, @Nullable java.util.UUID digger, boolean live) {
        if (!colony.profile().nest().dug()) {
            // A species whose nest is not dug from a plan (nest.dug false) digs only what joins the ready spaces it settled
            // in (see settle), and only with workers: a queen alone digs nothing.
            return site == null || colony.isFounding() ? null : readyDigTarget(level);
        }
        // A plant growing in the entrance (grass, a flower) is bitten away first: until it is gone nobody can stand over
        // the shaft's first block to dig it (the user's bug, 2026-10-15: founders that had stepped off the spot never dug).
        if (isPlantInEntrance(level)) {
            return center;
        }
        // A colony that closed itself in while it was founded opens up again once it has workers: the plug first (a
        // colony that keeps a schedule only at night, see mayOpenEntrance).
        if (live && isEntrancePlugged(level) && mayOpenEntrance(level)) {
            return center;
        }
        // The rooms are planned before the first block is dug, because the plan decides how deep the shaft goes.
        NestLayout planned = getLayout(level);
        if (planned != null && planned.founding() != null) {
            List<BlockPos> top = new ArrayList<>();
            for (int i = 1; i <= NestPlan.FOUNDING_DEPTH; i++) {
                top.add(center.below(i));
            }
            BlockPos next = firstDiggable(level, top);
            if (next != null) {
                return next;
            }
            BlockPos shaftCell = center.below(NestPlan.FOUNDING_DEPTH);
            if (!LandReady.at(level, shaftCell) || !level.getBlockState(shaftCell).isAir()) {
                return null;
            }
            next = firstDiggable(level, planned.founding().cells());
            if (next != null || colony.isFounding()) {
                return next; // the queen alone digs nothing but her founding chamber
            }
        }
        if (planned == null) {
            return null; // no plan (yet, or none fits here): no shaft either, its depth is the plan's (review R1-20)
        }
        int depth = shaftDepth(level);
        List<BlockPos> shaft = new ArrayList<>();
        for (int i = 1; i <= depth; i++) {
            shaft.add(center.below(i));
        }
        BlockPos next = firstDiggable(level, shaft);
        if (next != null) {
            return next;
        }
        // Only start the tunnels once the shaft is completely open down to its bottom.
        BlockPos bottom = center.below(depth);
        if (!LandReady.at(level, bottom) || !level.getBlockState(bottom).isAir()) {
            return null;
        }
        NestLayout layout = getLayout(level);
        if (layout == null) {
            return null;
        }
        int allowed = levelsUnlocked(level);
        for (int i = 0; i < layout.chambers().size() && i < allowed; i++) {
            next = firstDiggable(level, layout.chambers().get(i).cells());
            if (next != null) {
                return next;
            }
        }
        if (colony.isFounding()) {
            return null; // the founders dig only their own chamber; the side rooms are the workers' job
        }
        for (NestPlan.Chamber chamber : layout.sideRooms()) {
            next = firstDiggable(level, chamber.cells());
            if (next != null) {
                return next;
            }
        }
        // The first garden room before the foraging tunnels (the food goes there), the others as the colony grows.
        List<NestPlan.Chamber> gardens = wantedGardens(layout);
        if (!gardens.isEmpty()) {
            next = firstDiggable(level, gardens.get(0).cells());
            if (next != null) {
                return next;
            }
        }
        ColonyHooks.Underground web = colony.underground();
        for (NestPlan.ForagingTunnel tunnel : getForagingTunnels(level)) {
            next = firstDiggable(level, web == null ? tunnel.tunnel() : web.digCells(tunnel)); // (a gallery's piece: its own blocks, its parent comes first)
            if (next != null) {
                return next;
            }
            // A piece out to rich food (they come first): its feeding gallery up under the food right after it.
            FoodWays.NewTunnel toFood = web != null ? foodWays.newTunnelAt(tunnel.hole()) : null;
            if (toFood != null && toFood.gallery() != null && !foodWays.isSpent(tunnel.hole()) && ForagingHoles.isDug(level, tunnel)) {
                next = firstDiggable(level, toFood.gallery());
                if (next != null) {
                    return next;
                }
            }
        }
        // The feeding galleries up under rich food, once their tunnels are dug (in the order planned: from the tunnel up).
        for (FoodWays.NewTunnel tunnel : foodWays.getNewTunnels()) {
            if (tunnel.gallery() != null && !foodWays.isSpent(tunnel.tunnel().hole()) && ForagingHoles.isDug(level, tunnel.tunnel())) {
                next = firstDiggable(level, tunnel.gallery());
                if (next != null) {
                    return next;
                }
            }
        }
        // Grass growing where a runway of sheeting runs is cut away.
        BlockPos plant = live ? foodWays.runwayPlant(level) : null;
        if (plant != null) {
            return plant;
        }
        // (The night's closed holes are not on this list: each digger takes one of them first, its own job,
        // ForagingHoles.pickHoleToOpen, review R5-63.)
        for (NestPlan.Chamber chamber : gardens) {
            next = firstDiggable(level, chamber.cells());
            if (next != null) {
                return next;
            }
        }
        // The optional side links get real builders only: away work cannot advance them or mint their soil.
        if (live && phase6Cathedral() && digger != null) {
            next = nextPhase6Link(level, layout, gardens);
            if (next != null) {
                return next;
            }
        }
        ColonyHooks.Structure structure = live ? colony.hooks().first(ColonyHooks.STRUCTURE) : null;
        return structure == null ? null : structure.digTarget(level, digger);
    }

    @Nullable
    private Phase6NestLinks.Plan phase6Plan(Level level) {
        if (!phase6Cathedral() || site != null) {
            return null;
        }
        NestLayout current = getLayout(level);
        if (current != phase6PlannedLayout) {
            phase6Plan = current == null ? null : Phase6NestLinks.Plan.of(center.below(current.shaftDepth()), current);
            phase6PlannedLayout = current;
            phase6RoutesTick = Long.MIN_VALUE;
        }
        return phase6Plan;
    }

    /** The floor study compares actual safe cells, never uncarved planned corridors. Read-only, trial-side only. */
    public Set<BlockPos> phase6ReachableFloor(Level level) {
        return phase6Routes(level).reached();
    }

    /** Floor connected to the shaft without any royal chamber cell. */
    public Set<BlockPos> phase6ReturnBypass(Level level) {
        return phase6Routes(level).bypass();
    }

    /** Positions belonging to beds even if a door closes. Never use this as a routing result. */
    public List<BlockPos> phase6StructuralGardenCells(Level level) {
        Phase6NestLinks.Plan plan = phase6Plan(level);
        return plan != null ? plan.gardenCells() : getGardens(level).stream().flatMap(room -> room.room().stream()).toList();
    }

    /** A ledger with no bed address cannot reconcile around isolated or unreadable physical stock. */
    public boolean phase6HasStrandedComb(Level level) {
        if (!phase6Cathedral()) return false;
        Set<BlockPos> reached = phase6ReachableFloor(level);
        for (BlockPos bed : phase6StructuralGardenCells(level)) {
            if (!LandReady.at(level, bed) || !reached.contains(bed) && GardenBed.isBed(level.getBlockState(bed))) {
                return true;
            }
        }
        return false;
    }

    /** Candidate corner beds, not actual storage capacity; keep the two near corners of G1 for brood. */
    public Set<BlockPos> phase6PreferredBeds(Level level) {
        if (!phase6Cathedral()) {
            return Set.of();
        }
        var bypass = phase6ReturnBypass(level);
        var gardens = getGardens(level);
        if (bypass.isEmpty() || gardens.isEmpty()) {
            return Set.of();
        }
        Set<BlockPos> beds = new HashSet<>();
        Direction forward = phase6PlannedLayout.direction();
        for (int i = 0; i < gardens.size(); i++) {
            BlockPos middle = gardens.get(i).center();
            for (int back : new int[] {-1, 1}) {
                if (i == 0 && back == -1) continue;
                for (int side : new int[] {-1, 1}) {
                    BlockPos bed = middle.relative(forward, back).relative(forward.getClockWise(), side);
                    if (bypass.contains(bed)) beds.add(bed);
                }
            }
        }
        return beds;
    }

    /** Never send a preferred returning load into the queen's room, nor any load into an unsafe new passage. */
    public Set<BlockPos> phase6RouteExclusions(Level level, boolean avoidRoyal) {
        Phase6NestLinks.Plan plan = phase6Plan(level);
        if (plan == null) return Set.of();
        Set<BlockPos> skip = new HashSet<>(plan.additions());
        skip.removeAll(phase6Routes(level).openLinks());
        if (avoidRoyal) skip.addAll(phase6PlannedLayout.of(NestPlan.Kind.QUEEN).room());
        return skip;
    }

    /** The two five-cell approaches in planned orientation, then the corresponding G1 cross-doors, for observation. */
    public List<BlockPos> phase6LinkCells(Level level, int side) {
        Phase6NestLinks.Plan plan = phase6Plan(level);
        if (plan == null || (side != -1 && side != 1)) {
            return List.of();
        }
        List<BlockPos> cells = new ArrayList<>(side < 0 ? plan.west() : plan.east());
        cells.add(side < 0 ? plan.westCross() : plan.eastCross());
        return List.copyOf(cells);
    }

    private Phase6Routes phase6Routes(Level level) {
        Phase6NestLinks.Plan plan = phase6Plan(level);
        if (plan == null) {
            return Phase6Routes.EMPTY;
        }
        // At most one bounded refresh per tick for external changes (including door/roof edits and chunk loads).
        // Our own excavation/repairs and the sandbox can also invalidate in the same tick through waysChanged().
        long now = level.getGameTime();
        if (phase6RoutesTick != now) {
            Set<BlockPos> protectedCells = new HashSet<>(foodWays.galleryCells());
            for (NestPlan.ForagingTunnel tunnel : getForagingTunnels(level)) {
                protectedCells.addAll(tunnel.tunnel());
                protectedCells.add(tunnel.hole());
            }
            for (NestPlan.Chamber room : phase6PlannedLayout.sideRooms()) {
                protectedCells.addAll(room.cells());
            }
            Map<BlockPos, BlockPos> towardShaft = Map.of();
            Set<BlockPos> bypass = Set.of();
            Set<BlockPos> openLinks = new HashSet<>();
            for (BlockPos cell : plan.additions()) {
                if (phase6LinkTerrain(level, plan, protectedCells, cell) && phase6WalkableFloor(level, cell)) {
                    openLinks.add(cell);
                }
            }
            if (isShaftOpen(level, phase6PlannedLayout)) {
                BlockPos bottom = center.below(phase6PlannedLayout.shaftDepth());
                Set<BlockPos> walkable = new HashSet<>(openLinks);
                for (BlockPos cell : plan.floor()) {
                    // Here native workers can cling to the shaft wall above a soil quarry.
                    if (cell.equals(bottom) ? phase6ShaftAnchor(level, cell) : phase6WalkableFloor(level, cell)) {
                        walkable.add(cell);
                    }
                }
                towardShaft = Phase6NestLinks.connections(walkable, bottom);
                if (!openLinks.isEmpty()) {
                    walkable.removeAll(phase6PlannedLayout.of(NestPlan.Kind.QUEEN).room());
                    bypass = Phase6NestLinks.connections(walkable, bottom).keySet();
                }
            }
            phase6Routes = new Phase6Routes(Set.copyOf(openLinks), Set.copyOf(protectedCells), towardShaft, bypass);
            phase6RoutesTick = now;
        }
        return phase6Routes;
    }

    private static boolean phase6FullFace(Level level, BlockPos cell, Direction side) {
        return LandReady.at(level, cell) && Block.isFaceFull(level.getBlockState(cell).getCollisionShape(level, cell), side);
    }

    private static boolean phase6ShaftAnchor(Level level, BlockPos cell) {
        if (!isWayOpen(level, cell)) return false;
        if (phase6FullFace(level, cell.below(), Direction.UP)) return true;
        for (Direction direction : Direction.Plane.HORIZONTAL) {
            if (phase6FullFace(level, cell.relative(direction), direction.getOpposite())) return true;
        }
        return false;
    }

    private static boolean phase6WalkableFloor(Level level, BlockPos cell) {
        if (!LandReady.at(level, cell)
                || !phase6FullFace(level, cell.below(), Direction.UP) || !phase6FullFace(level, cell.above(), Direction.DOWN)) {
            return false;
        }
        BlockState state = level.getBlockState(cell);
        if (!state.getFluidState().isEmpty()) {
            return false;
        }
        var shape = state.getCollisionShape(level, cell);
        // A full roof still leaves half a block over the tallest allowed comb. Thin wall plates do not qualify.
        return shape.isEmpty() || state.getBlock() instanceof SeedPileBlock && shape.max(Direction.Axis.Y) <= 0.5;
    }

    private static boolean phase6LinkTerrain(Level level, Phase6NestLinks.Plan plan, Set<BlockPos> protectedCells,
            BlockPos cell) {
        if (!LandReady.at(level, cell) || protectedCells.contains(cell) || protectedCells.contains(cell.above())
                || !phase6FullFace(level, cell.below(), Direction.UP) || !phase6FullFace(level, cell.above(), Direction.DOWN)
                || !isSoil(level.getBlockState(cell.above())) || touchesFluid(level, cell)) {
            return false;
        }
        // Never open into a cave, existing gallery, or unintended pocket. Solid neighbours may later be safely dug.
        for (Direction direction : Direction.Plane.HORIZONTAL) {
            BlockPos next = cell.relative(direction);
            if (!LandReady.at(level, next) || protectedCells.contains(next)
                    || !plan.floor().contains(next) && !plan.additions().contains(next) && !phase6FullFace(level, next, direction.getOpposite())) {
                return false;
            }
        }
        return true;
    }

    /** Used by the real bite goal to distinguish an experimental job from a native gallery in the same shallow layer. */
    public boolean isPhase6LinkTarget(Level level, BlockPos target) {
        Phase6NestLinks.Plan plan = phase6Plan(level);
        return plan != null && plan.additions().contains(target) && !phase6Routes(level).protectedCells().contains(target);
    }

    /** Real bite checks this again at its actual face; a stale target alone never permits it to alter a block. */
    public boolean phase6CanBiteLink(Level level, BlockPos target, BlockPos face) {
        if (!isPhase6LinkTarget(level, target)) {
            return false;
        }
        Phase6NestLinks.Plan plan = phase6Plan;
        Phase6Routes routes = phase6Routes(level);
        return Phase6NestLinks.safeToExcavate(target, face, pos -> LandReady.at(level, pos),
                pos -> isSoil(level.getBlockState(pos)) && !level.getBlockState(pos).hasBlockEntity()
                        && level.getFluidState(pos).isEmpty() && phase6LinkTerrain(level, plan, routes.protectedCells(), pos),
                pos -> isSoil(level.getBlockState(pos)), routes.protectedCells()::contains,
                pos -> routes.reached().contains(pos) && isDugOut(level, pos));
    }

    /** Check the actual cached retreat route again before changing progress or taking a pellet. */
    public boolean phase6CanCommitLinkBite(Level level, BlockPos target, BlockPos face) {
        return phase6CanBiteLink(level, target, face) && phase6RouteStillClear(level, face);
    }

    /** Live verification for a chosen physical bite/bed, even if the gate changed inside this tick. */
    public boolean phase6RouteStillClear(Level level, BlockPos at) {
        Phase6Routes routes = phase6Routes(level);
        if (!routes.reached().contains(at)) return false;
        if (!isShaftOpen(level, phase6PlannedLayout)) {
            waysChanged();
            return false;
        }
        BlockPos cell = at;
        for (int remaining = routes.towardShaft().size(); remaining > 0; remaining--) {
            BlockPos prev = routes.towardShaft().get(cell);
            if (cell.equals(prev) && phase6ShaftAnchor(level, cell)) {
                return true;
            }
            if (prev == null || !phase6WalkableFloor(level, cell)
                    || routes.openLinks().contains(cell) && !phase6LinkTerrain(level, phase6Plan, routes.protectedCells(), cell)) {
                break;
            }
            cell = prev;
        }
        // An external edit may have happened after this tick's snapshot. Let the next attempt choose a real path.
        waysChanged();
        return false;
    }

    public List<BlockPos> phase6LinkStandSpots(Level level, BlockPos target) {
        List<BlockPos> stands = new ArrayList<>(2);
        for (Direction direction : Direction.Plane.HORIZONTAL) {
            BlockPos spot = target.relative(direction);
            if (phase6CanBiteLink(level, target, spot)) {
                stands.add(spot);
            }
        }
        return stands;
    }

    @Nullable
    private BlockPos nextPhase6Link(Level level, NestLayout layout, List<NestPlan.Chamber> eligibleGardens) {
        Phase6NestLinks.Plan plan = phase6Plan(level);
        int workers = colony.getCount(Caste.WORKER);
        if (plan == null || workers < 8 || eligibleGardens.size() < 3) {
            return null;
        }
        Set<BlockPos> reached = phase6Routes(level).reached();
        // At eight workers the side rooms can acquire approaches. Alternate deterministic priority by seed.
        // Choosing the busier side from delivered loads is evaluated separately alongside route preferences.
        for (int side : (phase6Seed() & 1L) == 0L ? new int[] {-1, 1} : new int[] {1, -1}) {
            int room = side < 0 ? 1 : 2;
            if (reached.containsAll(layout.gardens().get(room).room())) {
                for (BlockPos cell : side < 0 ? plan.west() : plan.east()) {
                    if (!phase6LinkStandSpots(level, cell).isEmpty()) {
                        return cell;
                    }
                }
            }
        }
        // Cross-doors open only when both chambers already have safe traversable floors.
        boolean g1 = reached.containsAll(layout.gardens().getFirst().room());
        if (g1 && workers >= 12 && eligibleGardens.size() >= 4
                && reached.containsAll(layout.gardens().get(3).room())
                && !phase6LinkStandSpots(level, plan.westCross()).isEmpty()) {
            return plan.westCross();
        }
        if (g1 && workers >= 16 && eligibleGardens.size() >= 5
                && reached.containsAll(layout.gardens().get(4).room())
                && !phase6LinkStandSpots(level, plan.eastCross()).isEmpty()) {
            return plan.eastCross();
        }
        return null;
    }

    /** The next block a nest of ready spaces digs (see {@link #settle}): a plant in the entrance, then each room's blocks in order. */
    @Nullable
    private BlockPos readyDigTarget(Level level) {
        if (layout == null) {
            return null;
        }
        if (isPlantInEntrance(level)) {
            return center;
        }
        for (NestPlan.Chamber room : layout.chambers()) {
            BlockPos next = firstDiggable(level, room.cells());
            if (next != null) {
                return next;
            }
        }
        return null;
    }

    /** The garden rooms the colony wants dug now: the first, and one more for every few workers (the profile's {@code garden}). */
    private List<NestPlan.Chamber> wantedGardens(NestLayout layout) {
        var garden = colony.profile().gardenRooms();
        if (garden.isEmpty()) {
            return List.of();
        }
        int wanted = garden.get().roomsFor(colony.getCount(Caste.WORKER));
        return layout.gardens().subList(0, Math.min(wanted, layout.gardens().size()));
    }

    /**
     * The middle of the room the queen lives in, or null if there is none yet (or the chunk is not loaded). That is
     * her own room (the queen level) once it is finished; until then the nursery, where the bread is, once that is
     * finished (see {@link #getHomeChamber}). The other rooms don't matter here.
     */
    @Nullable
    public BlockPos getFinishedRoomCenter(Level level) {
        NestPlan.Chamber home = getHomeChamber(level);
        return home == null ? null : home.center();
    }

    /**
     * The level the queen lives in: the queen level once it is finished (the shaft, every stair down to it, its tunnel
     * and the whole room are dug out). Until then her founding chamber once that is finished, if the nest has one (she
     * digs it herself and moves down when the workers have dug her deep room). In nests planned without one (older
     * saves): the nursery once that is finished (the bread is there), or where the soil is too thin for a nursery,
     * the first finished level from the top. Null if she has no home yet. The refuse chamber is never a home, and
     * neither is the seed store when the plan has a nursery.
     */
    @Nullable
    public NestPlan.Chamber getHomeChamber(Level level) {
        NestLayout layout = getLayout(level);
        if (layout == null) {
            return null;
        }
        NestPlan.Chamber queen = layout.of(NestPlan.Kind.QUEEN);
        if (queen != null && isShaftOpen(level, layout) && isFinished(level, queen)) {
            return queen;
        }
        if (layout.founding() != null) {
            return isShaftOpen(level, NestPlan.FOUNDING_DEPTH) && isFinished(level, layout.founding()) ? layout.founding() : null;
        }
        if (!isShaftOpen(level, layout)) {
            return null;
        }
        NestPlan.Chamber nursery = layout.of(NestPlan.Kind.NURSERY);
        if (nursery != null) {
            return isFinished(level, nursery) ? nursery : null;
        }
        for (NestPlan.Chamber chamber : layout.chambers()) {
            if (chamber.kind() != NestPlan.Kind.REFUSE && isFinished(level, chamber)) {
                return chamber;
            }
        }
        return null;
    }

    /** True once everything needed to live in this level is dug out: the way in and the whole room (bread may lie on its floor). */
    private static boolean isFinished(Level level, NestPlan.Chamber chamber) {
        for (BlockPos pos : chamber.wayIn()) {
            if (!isWayOpen(level, pos)) {
                return false;
            }
        }
        for (BlockPos pos : chamber.room()) {
            if (!isDugOut(level, pos)) {
                return false;
            }
        }
        return true;
    }

    /** True when the whole entrance shaft is dug out. */
    private boolean isShaftOpen(Level level, NestLayout layout) {
        return isShaftOpen(level, layout.shaftDepth());
    }

    /** True when the entrance shaft is dug out down to {@code depth} blocks (something the insects walk through may stand in it). */
    private boolean isShaftOpen(Level level, int depth) {
        for (int i = 1; i <= depth; i++) {
            BlockPos pos = center.below(i);
            if (!LandReady.at(level, pos) || !level.getBlockState(pos).isAir() && !isWayOpen(level, pos)) {
                return false;
            }
        }
        return true;
    }

    /**
     * Whether a cell of a way in (the shaft, the stairs, a tunnel to a room) lets the insects through: dug out, or
     * holding something they walk through (review R6-20: a torch a player put down a Matabele nest's chimney to look in
     * hid every room of the nest, so the queen was "not home" and nobody fed her). Only the ways in ask this; what is
     * dug or filled ({@link #isDugOut}) is not changed by it. A solid block still shuts the way, as a stone would.
     */
    private static boolean isWayOpen(Level level, BlockPos pos) {
        if (isDugOut(level, pos)) {
            return true;
        }
        if (!LandReady.at(level, pos)) {
            return false;
        }
        BlockState state = level.getBlockState(pos);
        return state.getCollisionShape(level, pos).isEmpty() && state.getFluidState().isEmpty();
    }

    /**
     * The floor cells of the food store that are dug out and can be walked to (the room, without its tunnel): the seed
     * store level of the ant nest, the termites' side room. The room does not have to be finished: every cell that is
     * already dug counts. Empty until the way in is dug.
     */
    public List<BlockPos> getFoodStoreCells(Level level) {
        List<BlockPos> cells = getRoomCells(level, NestPlan.Kind.FOOD);
        List<BlockPos> gardens = getGardenCells(level);
        if (gardens.isEmpty()) {
            return cells;
        }
        // Termites keep their food in the gardens, built into fungus comb.
        List<BlockPos> all = new ArrayList<>(cells);
        all.addAll(gardens);
        return all;
    }

    /**
     * The floor cells of all the garden rooms (termites' fungus gardens) that are dug out and can be walked to, every
     * garden counted on its own (see {@link #getRoomCells}). Empty for a species without gardens.
     */
    public List<BlockPos> getGardenCells(Level level) {
        NestLayout layout = getLayout(level);
        if (layout == null || layout.gardens().isEmpty()) {
            return List.of();
        }
        List<BlockPos> cells = new ArrayList<>();
        for (NestPlan.Chamber garden : layout.gardens()) {
            cells.addAll(getRoomCells(level, layout, garden));
        }
        return cells;
    }

    /**
     * The dug-out floor cells of every room the nest has (the levels' rooms, side rooms, gardens, the founding chamber),
     * where the colony's insects that are only numbers come out as real mobs (see {@link Population}).
     */
    public List<BlockPos> getAllRoomCells(Level level) {
        NestLayout layout = getLayout(level);
        if (layout == null) {
            return List.of();
        }
        Set<BlockPos> cells = new java.util.LinkedHashSet<>();
        List<NestPlan.Chamber> rooms = new ArrayList<>(layout.chambers());
        rooms.addAll(layout.sideRooms());
        rooms.addAll(layout.gardens());
        if (layout.founding() != null) {
            rooms.add(layout.founding());
        }
        for (NestPlan.Chamber room : rooms) {
            cells.addAll(getRoomCells(level, layout, room));
        }
        return new ArrayList<>(cells);
    }

    /** The garden rooms of the plan (empty if the nest has none, or no plan yet). For tests and debugging. */
    public List<NestPlan.Chamber> getGardens(Level level) {
        NestLayout layout = getLayout(level);
        return layout == null ? List.of() : layout.gardens();
    }

    /** The floor cells of the nursery that are dug out and can be walked to (the room does not have to be finished). */
    public List<BlockPos> getNurseryCells(Level level) {
        return getRoomCells(level, NestPlan.Kind.NURSERY);
    }

    /** The floor cells of the queen's room that are dug out and can be walked to. */
    public List<BlockPos> getQueenRoomCells(Level level) {
        return getRoomCells(level, NestPlan.Kind.QUEEN);
    }

    /**
     * M8 step 5: where the hurt rest and are tended, the dug-out floor of the room nearest the entrance (not the refuse
     * chamber), or of the queen's room if no other is dug; empty with no room yet. My pick (the design notes' "one room
     * near the entrance"; where real Megaponera tend their hurt in the nest is not recorded).
     */
    public List<BlockPos> getHurtRoomCells(Level level) {
        NestLayout layout = getLayout(level);
        if (layout == null) {
            return List.of();
        }
        BlockPos entrance = getEntrance();
        List<NestPlan.Chamber> rooms = new ArrayList<>(layout.chambers());
        rooms.removeIf(c -> c.kind() == NestPlan.Kind.REFUSE || c.kind() == NestPlan.Kind.FOUNDING);
        rooms.sort(java.util.Comparator.comparingDouble(c -> c.center().distSqr(entrance)));
        for (NestPlan.Chamber room : rooms) {
            List<BlockPos> cells = getRoomCells(level, layout, room);
            if (!cells.isEmpty()) {
                return cells;
            }
        }
        return getHomeRoomCells(level);
    }

    /** The floor cells of the refuse chamber that are dug out and can be walked to (the room does not have to be finished). */
    public List<BlockPos> getRefuseCells(Level level) {
        return getRoomCells(level, NestPlan.Kind.REFUSE);
    }

    /** The floor cells of the room the queen lives in now (see {@link #getHomeChamber}); empty if she has none yet. */
    public List<BlockPos> getHomeRoomCells(Level level) {
        NestPlan.Chamber home = getHomeChamber(level);
        return home == null ? List.of() : getRoomCells(level, home.kind());
    }

    /**
     * The block right above the top of the shaft, at ground level: the hole a founding pair closes from inside (see
     * the species profile's {@code seal_while_founding}). It is not part of the plan, so nobody digs it open again.
     */
    public BlockPos getEntrance() {
        return center;
    }

    /** The bottom block of the entrance shaft (where the first level's tunnel leaves it), or null while there is no plan yet. */
    @Nullable
    public BlockPos getShaftBottom(Level level) {
        NestLayout planned = getLayout(level);
        return planned == null ? null : center.below(planned.shaftDepth());
    }

    /**
     * Whether the entrance is closed with the soil the founders packed into it while the colony has members to open
     * it again (species with {@code seal_while_founding}).
     */
    public boolean isEntrancePlugged(Level level) {
        return colony.profile().nest().sealWhileFounding() && !colony.isFounding() && LandReady.at(level, center)
                && colony.profile().nest().isPlug(level.getBlockState(center));
    }

    /**
     * Whether the workers may bite the plug in the entrance open now: always for a species that keeps no schedule; for
     * one that does (termites) at foraging time, or once the mound covers the entrance (it is then only the way up into
     * the mound's shaft). By day the plug of a young, open mound stays (see {@link ForagingHoles}).
     */
    public boolean mayOpenEntrance(Level level) {
        return !colony.keepsASchedule() || colony.isForagingTime(level) || isEntranceCovered(level);
    }

    /**
     * Whether something stands over the entrance higher up (the mound's roof over its shaft), so it is no longer open
     * to the sky. A plug in the entrance itself does not count.
     */
    public boolean isEntranceCovered(Level level) {
        // (Land not ready: not known, so no; asked before the column is read, review R1-47.)
        return LandReady.at(level, center) && GroundTop.isRoofed(level, center);
    }

    /**
     * Whether a plant grows in the entrance cell: grass, a fern, a flower, a sapling, a thin layer of snow (anything with
     * nothing to stand on, no water). Real founding queens and kings clear their spot before they dig in.
     */
    public boolean isPlantInEntrance(Level level) {
        if (!LandReady.at(level, center)) {
            return false;
        }
        BlockState state = level.getBlockState(center);
        return !state.isAir() && state.getFluidState().isEmpty() && state.getCollisionShape(level, center).isEmpty()
                && (state.canBeReplaced() || state.is(net.minecraft.tags.BlockTags.FLOWERS) || state.is(net.minecraft.tags.BlockTags.SAPLINGS));
    }

    /**
     * Bites the plant in the entrance away: a food plant is cut down and its pieces left lying for the foragers (a
     * tuft's seeds), any other plant is simply gone.
     */
    public void clearPlantInEntrance(Level level, @Nullable net.minecraft.world.entity.Entity by) {
        if (colony.profile().food().plantFor(level.getBlockState(center)) != null) {
            colony.food().cutAwayForTheForagers(level, center);
        } else {
            level.destroyBlock(center, false, by);
        }
    }

    /**
     * What the founders (the queen alone, or the royal pair) still have to dig before they can close themselves in: the
     * plant in the entrance, the shaft down to their chamber and the chamber (the founding chamber, or the rooms the
     * founders dig themselves). Empty when it is all dug; null while some of it is not loaded (or there is no plan yet).
     */
    @Nullable
    public List<BlockPos> foundersDigLeft(Level level) {
        NestLayout planned = getLayout(level);
        if (planned == null) {
            return null;
        }
        List<BlockPos> cells = new ArrayList<>();
        if (planned.founding() != null) {
            for (int i = 1; i <= NestPlan.FOUNDING_DEPTH; i++) {
                cells.add(center.below(i));
            }
            cells.addAll(planned.founding().cells());
        } else {
            for (int i = 1; i <= shaftDepth(level); i++) {
                cells.add(center.below(i));
            }
            int allowed = levelsUnlocked(level);
            for (int i = 0; i < planned.chambers().size() && i < allowed; i++) {
                cells.addAll(planned.chambers().get(i).cells());
            }
        }
        List<BlockPos> left = new ArrayList<>();
        if (isPlantInEntrance(level)) {
            left.add(center);
        }
        for (BlockPos pos : cells) {
            if (!LandReady.at(level, pos)) {
                return null;
            }
            // (Never a cell with water or lava beside it: the real diggers leave those too, see firstDiggable. The
            // catch-up dug them, which flooded the founders' chamber as the player came back; review R1-22.)
            if (isSoil(level.getBlockState(pos)) && !touchesFluid(level, pos)) {
                left.add(pos);
            }
        }
        return left;
    }

    /**
     * What the workers still have to dig before the food store room is open, in the diggers' order: the plug in the
     * entrance, the shaft and every level down to and including the food room. With which level the food room is and how
     * many floor cells it has. Null if the plan has no food room (termites keep their food in the gardens) or some of it
     * is not loaded. For the brain while away ({@link NestLife}): a young nest's first workers dig their store before
     * they can bring food in.
     */
    @Nullable
    public StoreDig foodStoreDigLeft(Level level) {
        NestLayout planned = getLayout(level);
        if (planned == null) {
            return null;
        }
        List<BlockPos> cells = new ArrayList<>();
        cells.add(center);
        for (int i = 1; i <= shaftDepth(level); i++) {
            cells.add(center.below(i));
        }
        for (int i = 0; i < planned.chambers().size(); i++) {
            NestPlan.Chamber chamber = planned.chambers().get(i);
            cells.addAll(chamber.cells());
            if (chamber.kind() != NestPlan.Kind.FOOD) {
                continue;
            }
            List<BlockPos> left = new ArrayList<>();
            for (BlockPos pos : cells) {
                if (!LandReady.at(level, pos)) {
                    return null;
                }
                if (isSoil(level.getBlockState(pos))) {
                    left.add(pos);
                }
            }
            return new StoreDig(left, i, chamber.room().size());
        }
        return null;
    }

    /** See {@link #foodStoreDigLeft}: the blocks left to dig, the food room's level (0 for the top one) and its floor cells. */
    public record StoreDig(List<BlockPos> left, int level, int floorCells) {
    }

    /**
     * Whether a worker may bite this block: soil (the diggable tag), the plug in its own entrance, or the mound's soil
     * where it must be hollow. A foraging hole only at foraging time (soil or its plug).
     */
    public boolean canDig(Level level, BlockPos pos) {
        if (!LandReady.at(level, pos)) {
            return false; // (never read land that is not loaded: the read would load it, review R3-22)
        }
        if (colony.foragingHoles().isHole(level, pos)) {
            return colony.foragingHoles().mayOpen(level, pos);
        }
        return isSoil(level.getBlockState(pos)) || (pos.equals(center) && (isEntrancePlugged(level) && mayOpenEntrance(level) || isPlantInEntrance(level)))
                || colony.questions().ask(level, ColonyQuestions.CLEAR_JOB, pos) || foodWays.isRunwayPlant(level, pos);
    }

    /**
     * Where a worker can stand to bite this block (see {@link #findStandSpots}): only inside the nest's own space, at
     * the entrance or out in the open, never down a cave or a crack next to the nest (the hole it came in by may be
     * sealed while it is in there, and it would be shut in). The entrance plug is bitten from the top of the shaft
     * under it, clinging to the shaft wall.
     */
    public List<BlockPos> standSpotsFor(Level level, BlockPos target) {
        return standSpotsFor(level, target, nestCells(level));
    }

    private List<BlockPos> standSpotsFor(Level level, BlockPos target, Set<BlockPos> nestCells) {
        List<BlockPos> spots = new ArrayList<>();
        for (BlockPos spot : findStandSpots(level, target)) {
            if (spot.equals(center) || nestCells.contains(spot) || spot.getY() >= center.getY()) { // nest, entrance, or above ground
                spots.add(spot);
            }
        }
        if (target.equals(center)) {
            spots.add(0, center.below());
        }
        // A foraging hole is opened from the end of its tunnel, under it.
        if (colony.foragingHoles().isHole(level, target) && nestCells.contains(target.below())) {
            spots.remove(target.below());
            spots.add(0, target.below());
        }
        // A foraging tunnel climbing a slope is dug upward too, from the tunnel block under it (the stand spots above only
        // look sideways and on top: the last block of a new tunnel up a slope was never dug, the user's bug, 2026-10-14).
        if (nestCells.contains(target.below()) && !spots.contains(target.below()) && isForagingTunnelCell(level, target)) {
            spots.add(target.below());
        }
        // The mound's own soil in a shaft is cleared from below too (the old cap of a chimney that grew).
        if (colony.questions().ask(level, ColonyQuestions.CLEAR_JOB, target) && level.getBlockState(target.below()).isAir()) {
            spots.add(target.below());
        }
        return spots;
    }

    /** A cell of a foraging tunnel or of a feeding gallery (both may climb, so they are dug upward too). */
    private boolean isForagingTunnelCell(Level level, BlockPos pos) {
        for (NestPlan.ForagingTunnel tunnel : getForagingTunnels(level)) {
            if (tunnel.tunnel().contains(pos)) {
                return true;
            }
        }
        return foodWays.galleryCells().contains(pos);
    }

    /** Whether the entrance hole is open: nothing solid in it (grass or snow do not close it). */
    public boolean isEntranceOpen(Level level) {
        if (!LandReady.at(level, center)) {
            return false; // (asked before the block is read: reading land not loaded loads it on the spot, review R1-24)
        }
        BlockState state = level.getBlockState(center);
        return state.canBeReplaced() && state.getFluidState().isEmpty();
    }

    /**
     * Soil a worker may bite: the diggable blocks, and a crust of mud standing where the nest wants open space (the wall of
     * an older gallery in the way of a new one).
     */
    static boolean isSoil(BlockState state) {
        return state.is(ModTags.DIGGABLE) || FacedWall.isWall(state);
    }

    /** Open, or only a heap of seeds, bread or forage on the floor, or carved into a soil ramp: the block is dug out. A chunk that is not loaded counts as not dug. */
    public static boolean isDugOut(Level level, BlockPos pos) {
        if (!LandReady.at(level, pos)) {
            return false;
        }
        BlockState state = level.getBlockState(pos);
        return state.isAir() || state.getBlock() instanceof SeedPileBlock || state.getBlock() instanceof SoilRampBlock; // (a ramp is a floor)
    }

    private static boolean touchesSideways(BlockPos a, BlockPos b) {
        return a.getY() == b.getY() && Math.abs(a.getX() - b.getX()) + Math.abs(a.getZ() - b.getZ()) == 1;
    }

    /**
     * The dug-out floor cells of one room. They count once the shaft, the stairs down to its level and the tunnel to
     * the room are dug; after that every cell that is dug and joins up with the tunnel (or with another counted cell)
     * is in.
     */
    private List<BlockPos> getRoomCells(Level level, NestPlan.Kind kind) {
        NestLayout layout = getLayout(level);
        NestPlan.Chamber chamber = layout == null ? null : layout.of(kind);
        return chamber == null ? List.of() : getRoomCells(level, layout, chamber);
    }

    private List<BlockPos> getRoomCells(Level level, NestLayout layout, NestPlan.Chamber chamber) {
        if (!isShaftOpen(level, chamber.kind() == NestPlan.Kind.FOUNDING ? NestPlan.FOUNDING_DEPTH : layout.shaftDepth())) {
            return List.of();
        }
        for (BlockPos pos : chamber.wayIn()) {
            if (!isWayOpen(level, pos)) {
                return List.of();
            }
        }
        BlockPos tunnelEnd = chamber.tunnelEnd();
        List<BlockPos> reached = new ArrayList<>();
        for (BlockPos pos : chamber.room()) {
            if (!isDugOut(level, pos)) {
                continue;
            }
            boolean joined = touchesSideways(pos, tunnelEnd);
            for (int k = 0; k < reached.size() && !joined; k++) {
                joined = touchesSideways(pos, reached.get(k));
            }
            if (joined) {
                reached.add(pos);
            }
        }
        return reached;
    }

    /** The rooms this nest is being dug with (empty until the layout is decided). For tests and debugging. */
    public List<NestPlan.Chamber> getPlannedChambers(Level level) {
        NestLayout layout = getLayout(level);
        return layout == null ? List.of() : layout.chambers();
    }

    /** The side rooms of the plan (empty if the nest has none, or no plan yet). For tests and debugging. */
    public List<NestPlan.Chamber> getSideRooms(Level level) {
        NestLayout layout = getLayout(level);
        return layout == null ? List.of() : layout.sideRooms();
    }

    /** The founding chamber of the plan, or null if the nest has none (or no plan yet). For tests and debugging. */
    @Nullable
    public NestPlan.Chamber getFoundingChamber(Level level) {
        NestLayout layout = getLayout(level);
        return layout == null ? null : layout.founding();
    }

    /**
     * Every block that is part of the nest plan: the shaft, and the rooms once their layout is decided. Worked out once
     * a game tick (as {@link #isInside}) and when the ways change; the set cannot be changed, copy it to add to it.
     */
    public Set<BlockPos> nestCells(Level level) {
        long now = level.getGameTime();
        // The two blocks the list turns on (the shaft's bottom and the founders' shaft, open or not) are looked at each
        // time: dug in the middle of a tick (a colony catching up digs many blocks a tick), the list is made again.
        int shafts = (isOpenAir(level, center.below(shaftDepth(level))) ? 1 : 0) + (isOpenAir(level, center.below(NestPlan.FOUNDING_DEPTH)) ? 2 : 0);
        if (now != nestCellsTick || shafts != nestCellsShafts) {
            nestCellsKept = java.util.Collections.unmodifiableSet(buildNestCells(level));
            nestCellsTick = now;
            nestCellsShafts = shafts;
        }
        return nestCellsKept;
    }

    private static boolean isOpenAir(Level level, BlockPos pos) {
        return LandReady.at(level, pos) && level.getBlockState(pos).isAir();
    }

    private Set<BlockPos> buildNestCells(Level level) {
        Set<BlockPos> cells = new HashSet<>();
        int depth = shaftDepth(level);
        for (int i = 1; i <= depth; i++) {
            cells.add(center.below(i));
        }
        NestPlan.Chamber founding = getFoundingChamber(level);
        BlockPos foundingShaft = center.below(NestPlan.FOUNDING_DEPTH);
        if (founding != null && LandReady.at(level, foundingShaft) && level.getBlockState(foundingShaft).isAir()) {
            cells.addAll(founding.cells());
        }
        BlockPos bottom = center.below(depth);
        if (site != null && layout != null) {
            cells.addAll(layout.cells()); // a nest of ready spaces: its ways and rooms (no shaft of its own, see settle)
        } else if (LandReady.at(level, bottom) && level.getBlockState(bottom).isAir()) {
            NestLayout layout = getLayout(level);
            if (layout != null) {
                cells.addAll(layout.cells());
            }
            for (ColonyHooks.Structure structure : colony.hooks().all(ColonyHooks.STRUCTURE)) {
                cells.addAll(structure.tunnels(level)); // (the mound's tunnels; none for species without one)
            }
        }
        for (NestPlan.ForagingTunnel tunnel : getForagingTunnels(level)) {
            cells.addAll(tunnel.tunnel());
        }
        cells.addAll(foodWays.galleryCells());
        if (phase6Cathedral()) {
            cells.addAll(phase6Routes(level).openLinks());
        }
        return cells;
    }

    /**
     * The foraging tunnels of the plan (the profile's {@code nest.foraging_holes}; see {@link NestPlan#foragingTunnels}),
     * none until the plan is made.
     */
    public List<NestPlan.ForagingTunnel> getForagingTunnels(Level level) {
        NestLayout planned = getLayout(level);
        if (planned == null) {
            return List.of();
        }
        // A fit left unfinished (a hole's land not loaded yet) is done as soon as that land is there (review R1-19:
        // tried once only, a tunnel on a hillside stayed flat for the whole sitting, its hole under the soil).
        if (planned != foragingTunnelsFor || fitUnfinished) {
            if (fittedTunnels != null) {
                foragingTunnels = fittedTunnels;
                fitUnfinished = false;
                allForagingTunnelsStale = true;
            } else {
                var numbers = colony.profile().nest();
                List<NestPlan.ForagingTunnel> flat = NestPlan.foragingTunnels(center, planned.direction(), numbers.foragingHoles(), numbers.foragingHoleDistance());
                if (planned != foragingTunnelsFor || isLandReadyFor(level, flat)) {
                    foragingTunnels = fitToGround(level, planned, flat);
                    fitUnfinished = fittedTunnels == null;
                    allForagingTunnelsStale = true;
                }
            }
            foragingTunnelsFor = planned;
        }
        if (allForagingTunnelsStale) {
            List<NestPlan.ForagingTunnel> all = new ArrayList<>(foragingTunnels);
            ColonyHooks.Underground web = colony.underground();
            if (web != null) {
                all.addAll(web.arms());
            }
            foodWays.getNewTunnels().stream().filter(tunnel -> web == null || !web.hasPiece(tunnel.tunnel().hole())) // (one of the pieces)
                    .forEach(tunnel -> all.add(tunnel.tunnel()));
            if (web != null) {
                all.addAll(web.holesAlong());
            }
            allForagingTunnels = List.copyOf(all);
            allForagingTunnelsStale = false;
        }
        return allForagingTunnels;
    }

    /** Only the nest plan's own foraging tunnels (not the arms, the new tunnels to food or the holes along them). */
    public List<NestPlan.ForagingTunnel> ownForagingTunnels(Level level) {
        getForagingTunnels(level);
        return foragingTunnels == null ? List.of() : foragingTunnels;
    }

    /**
     * The planned foraging tunnels run straight and level out from the shaft. On a hillside the ground over the far end
     * is higher or lower than the plan expects, and the hole was never at the surface (the user's bug of 2026-10-14:
     * workers opened the one block over the tunnel's end, and the soil above it still closed the way out). A tunnel
     * whose hole is not at the surface is planned again to follow the ground ({@link TunnelRoute#straight}, real galleries
     * follow the lie of the land); one that is kept as it is (flat ground, and nests whose holes already work). Kept and
     * saved once every column of them is loaded.
     */
    /** Whether the land {@link #fitToGround} looks at for these tunnels is all loaded (the same two checks as there). */
    private static boolean isLandReadyFor(Level level, List<NestPlan.ForagingTunnel> flat) {
        for (NestPlan.ForagingTunnel tunnel : flat) {
            if (!LandReady.at(level, tunnel.hole()) || !LandReady.at(level, tunnel.hole().relative(tunnel.side(), 2))) {
                return false;
            }
        }
        return true;
    }

    private List<NestPlan.ForagingTunnel> fitToGround(Level level, NestLayout planned, List<NestPlan.ForagingTunnel> flat) {
        Set<BlockPos> rooms = new HashSet<>(planned.cells());
        for (int i = 1; i <= planned.shaftDepth(); i++) {
            rooms.add(center.below(i));
        }
        if (planned.founding() != null) {
            rooms.addAll(planned.founding().cells());
        }
        GroundReader ground = new GroundReader(level, colony, rooms);
        List<NestPlan.ForagingTunnel> fitted = new ArrayList<>();
        boolean allLoaded = true;
        for (NestPlan.ForagingTunnel tunnel : flat) {
            BlockPos hole = tunnel.hole();
            if (!LandReady.at(level, hole) || !LandReady.at(level, hole.relative(tunnel.side(), 2))) {
                allLoaded = false;
                fitted.add(tunnel);
                continue;
            }
            // At the surface: the hole is the top ground block of its column, or it was opened there already (open, the
            // tunnel's end under it dug, solid ground under that). Not on a hillside: soil over it (uphill) or air
            // under it (downhill, the tunnel would run out in the open).
            Integer top = ground.groundTop(hole.getX(), hole.getZ());
            boolean opened = Nest.isDugOut(level, hole) && Nest.isDugOut(level, hole.below())
                    && !level.getBlockState(hole.below(2)).getCollisionShape(level, hole.below(2)).isEmpty();
            boolean atSurface = top == null || top == hole.getY() || opened;
            TunnelRoute.Plan plan = atSurface ? null
                    : TunnelRoute.straight(center.below(NestPlan.FORAGING_TUNNEL_DEPTH), tunnel.side(), tunnel.tunnel().size(), MIN_FITTED_TUNNEL, ground);
            if (plan != null) {
                ColonyFrameworkMod.LOGGER.debug("[ground] the foraging tunnel to the {} follows the ground: {} blocks, hole at {} (was {})",
                        tunnel.side(), plan.cells().size(), plan.hole().toShortString(), hole.toShortString());
            }
            fitted.add(plan == null ? tunnel : new NestPlan.ForagingTunnel(plan.cells(), plan.hole(), tunnel.side()));
        }
        if (allLoaded) {
            fittedTunnels = List.copyOf(fitted);
            if (level instanceof net.minecraft.server.level.ServerLevel server) {
                ColonyManager.get(server).markChanged();
            }
        }
        return List.copyOf(fitted);
    }

    /** A foraging tunnel fitted to the ground is at least this many columns long (shorter: the level plan is kept). */
    private static final int MIN_FITTED_TUNNEL = 4;


    /**
     * Whether a cell is inside the colony's home, out of the sun: the entrance, the nest's shaft, rooms, galleries and
     * foraging tunnels, and the hollow shaft, the tunnels, the hollow spire pieces and chimney mouths of the mound (a
     * termite in their channels is inside), but those only once they are built (the plan's empty cell where a tunnel or a
     * spire piece will go is open air: termites stood there by day thinking they were in, the user's report). Not the
     * foraging holes themselves (the way out), not the open air round the mound, and not the mound's hollow shaft while it
     * is still open to the sky (a young mound without its roof).
     */
    /**
     * Whether this cell is one of the colony's feeding ways (a feeding gallery under its food, a runway): the parts of the
     * nest a raid breaks into (M8 fight polish, round B; the rest of the nest is out of the raiders' reach).
     */
    public boolean isFeedingWay(BlockPos cell) {
        if (foodWays.galleryCells().contains(cell)) {
            return true;
        }
        for (FoodWays.Runway runway : foodWays.getRunways()) {
            if (runway.cells().contains(cell)) {
                return true;
            }
        }
        return false;
    }

    // The excavation plan includes uncut soil and even empty space under a cliff.
    // Only a connected passage is a destination. Keep isInside unchanged for walls,
    // construction, combat and ownership. Refresh lazily with the existing inside cache.
    private Set<BlockPos> plannedQuarry = Set.of();
    @Nullable private Set<BlockPos> connectedQuarry;

    public boolean isHomeDestination(Level level, BlockPos cell) {
        if (!isInside(level, cell)) return false;
        if (colony.version() != 1 || cell.getY() >= center.getY() - shaftDepth(level)) return true;
        if (connectedQuarry == null) {
            var structure = colony.hooks().first(ColonyHooks.STRUCTURE);
            plannedQuarry = structure == null ? Set.of() : new HashSet<>(structure.tunnels(level));
            connectedQuarry = connectedQuarry(level, center.below(shaftDepth(level)));
        }
        return !plannedQuarry.contains(cell) || connectedQuarry.contains(cell);
    }

    private Set<BlockPos> connectedQuarry(Level level, BlockPos hub) {
        if (plannedQuarry.isEmpty() || !phase6ShaftAnchor(level, hub)) return Set.of();
        Set<BlockPos> reached = new HashSet<>();
        var queue = new ArrayDeque<BlockPos>();
        queue.add(hub);
        while (!queue.isEmpty()) {
            var from = queue.removeFirst();
            for (var direction : Direction.values()) {
                var next = from.relative(direction);
                if (next.getY() >= hub.getY() || reached.contains(next) || !plannedQuarry.contains(next)) continue;
                boolean shaft = next.getX() == hub.getX() && next.getZ() == hub.getZ();
                if (shaft ? phase6ShaftAnchor(level, next) : phase6WalkableFloor(level, next)) {
                    reached.add(next);
                    queue.addLast(next);
                }
            }
        }
        return reached;
    }

    public boolean isInside(Level level, BlockPos cell) {
        long now = level.getGameTime();
        if (now != insideTick) {
            Set<BlockPos> cells = new HashSet<>(nestCells(level));
            cells.add(center);
            // A feeding gallery cell is inside only while it has a roof (the food over it, the mud cast left of it, a
            // branch cased in mud): once the roof is gone it is open to the sky. Where the gallery steps down, the open cell
            // over the lower step is the upper one, inside while it has its own roof: from the top down, so each knows (the
            // user's report, 2026-10-19: by day the workers never went down the gallery's step under a dead tree, as it
            // looked open to the sky, and idled in the tunnel till night).
            List<BlockPos> galleries = foodWays.galleryCells();
            List<BlockPos> topDown = new ArrayList<>(galleries);
            topDown.sort((a, b) -> Integer.compare(b.getY(), a.getY()));
            for (BlockPos gallery : topDown) {
                if (LandReady.at(level, gallery) && level.getBlockState(gallery.above()).getCollisionShape(level, gallery.above()).isEmpty()
                        && !NestWalls.isWalkThroughFood(level, gallery.above()) && !cells.contains(gallery.above())) {
                    cells.remove(gallery);
                }
            }
            // A runway is inside only once it is finished, closed all round, and then its hole too (the way into it from
            // the tunnel under it): its builders out on it at night were outside.
            for (FoodWays.Runway runway : foodWays.getRunways()) {
                if (foodWays.isRunwayClosed(level, runway)) {
                    cells.add(runway.hole());
                } else {
                    runway.cells().forEach(cells::remove);
                }
            }
            Set<BlockPos> channels = new HashSet<>();
            // What is left of eaten food joined to a gallery (the termites' mud casts left of eaten wood): inside too
            // (eaten on from there).
            ColonyHooks.FeedingWays feeding = colony.hooks().first(ColonyHooks.FEEDING_WAYS);
            Map<BlockPos, BlockPos> casts = feeding == null || galleries.isEmpty() ? Map.of() : feeding.joined(level, galleries, cells);
            channels.addAll(casts.keySet());
            castGalleries = casts;
            ColonyHooks.Structure structure = colony.hooks().first(ColonyHooks.STRUCTURE); // (the mound's hollow shaft and channels)
            Set<BlockPos> fromStructure = new HashSet<>();
            if (structure != null) {
                structure.addInside(level, recording(cells, fromStructure), recording(channels, fromStructure));
            }
            structureCells = fromStructure;
            inside = cells;
            insideChannels = channels;
            connectedQuarry = null;
            insideTick = now;
        }
        if (inside.contains(cell)) {
            return true;
        }
        ColonyHooks.Structure structure = insideChannels.contains(cell) ? colony.hooks().first(ColonyHooks.STRUCTURE) : null;
        return structure != null && structure.isChannel(level.getBlockState(cell));
    }

    /**
     * The raid queue and openings fix (2026-11-06): whether this cell is part of the colony's built home, a cell its
     * structure ({@link ColonyHooks.Structure}, the termites' mound) counts as inside: its hollows and channels. A
     * member at an opening there is not reachable by hunters (raids hit feeding sites, never the mound).
     */
    public boolean isStructureCell(Level level, BlockPos cell) {
        isInside(level, cell); // brings the cells up to date
        return structureCells.contains(cell);
    }

    /** A set that also notes in {@code added} every cell added to it (what the structure added to the inside). */
    private static Set<BlockPos> recording(Set<BlockPos> into, Set<BlockPos> added) {
        return new com.google.common.collect.ForwardingSet<>() {
            @Override
            protected Set<BlockPos> delegate() {
                return into;
            }

            @Override
            public boolean add(BlockPos cell) {
                added.add(cell);
                return into.add(cell);
            }

            @Override
            public boolean addAll(java.util.Collection<? extends BlockPos> cells) {
                added.addAll(cells);
                return into.addAll(cells);
            }
        };
    }

    /**
     * The feeding gallery cell this inside cell eats from: a mud cast's gallery cell (see {@link #isInside}), or the
     * cell itself.
     */
    BlockPos galleryFor(Level level, BlockPos cell) {
        isInside(level, cell); // brings the casts up to date
        return castGalleries.getOrDefault(cell, cell);
    }

    /** The first block in the list that is diggable, has a place to stand next to it (see {@link #standSpotsFor}), and is safe to open. */
    @Nullable
    public BlockPos firstDiggable(Level level, List<BlockPos> cells) {
        Set<BlockPos> nestCells = null;
        for (BlockPos pos : cells) {
            if (!LandReady.at(level, pos)) {
                return null;
            }
            if (!isSoil(level.getBlockState(pos))) {
                continue;
            }
            if (nestCells == null) {
                nestCells = nestCells(level);
            }
            if (!standSpotsFor(level, pos, nestCells).isEmpty()
                    && !touchesFluid(level, pos)) {
                return pos;
            }
        }
        return null;
    }

    /**
     * The layout of the rooms (see {@link NestLayout}): worked out the first time it is needed, then kept and saved
     * (worked out again after a reload the answer could differ: the ground has changed since, seed and bread heaps lie
     * in the rooms). Null = wait (chunk not loaded) or no room.
     */
    @Nullable
    private NestLayout getLayout(Level level) {
        if (!colony.profile().nest().dug()) {
            return layout; // a nest of ready spaces (see settle), or none yet
        }
        if (layout == null) {
            long now = level.getGameTime();
            if (noPlanAt != Long.MIN_VALUE && now >= noPlanAt && now - noPlanAt < PLAN_AGAIN_TICKS) {
                return null;
            }
            layout = new NestLayout.Planner(colony, center, NestLayout.sizesFor(colony)).choose(level);
            noPlanAt = layout == null ? now : Long.MIN_VALUE;
            nestCellsTick = Long.MIN_VALUE;
        }
        return layout;
    }

    /** How deep the entrance shaft goes for this nest: the depth of the room plan (the normal depth until it is known). */
    public int shaftDepth(Level level) {
        NestLayout planned = getLayout(level);
        return planned == null ? SHAFT_DEPTH : planned.shaftDepth();
    }


    /** Open space next to a block where an ant can stand to bite it: above first, then the four sides. */
    @Nullable
    public static BlockPos findStandSpot(Level level, BlockPos target) {
        List<BlockPos> spots = findStandSpots(level, target);
        return spots.isEmpty() ? null : spots.get(0);
    }

    /**
     * All the open cells next to a block where an ant could stand to bite it, best first (above, then the four
     * sides). Not every one can be walked to: a sealed-off cave pocket next to the block is open space too, so
     * an ant tries them one after the other until it finds a route.
     */
    public static List<BlockPos> findStandSpots(Level level, BlockPos target) {
        List<BlockPos> spots = new ArrayList<>();
        BlockPos above = target.above();
        if (LandReady.at(level, above) && level.getBlockState(above).isAir()) {
            spots.add(above);
        }
        for (Direction side : Direction.Plane.HORIZONTAL) {
            BlockPos pos = target.relative(side);
            // Beside it on a heap of food or a fungus comb is fine too (a room partly dug and already in use).
            if (LandReady.at(level, pos) && isDugOut(level, pos)) {
                spots.add(pos);
            }
        }
        return spots;
    }

    /**
     * Ants never open a block that touches water or lava (it would flood the nest). The one judge of it, for the nest,
     * the ground reader and the foraging holes. Land not loaded, the block's own or a neighbour's across a chunk's
     * edge, counts as water, the careful answer: reading it would load or make that land on the spot, a freeze (review
     * R1-8, R1-18: the cell was guarded, its neighbours were not). Public for a species that digs a nest at once (the
     * termites' mounds of new land, review R5-21).
     */
    public static boolean touchesFluid(Level level, BlockPos pos) {
        if (!LandReady.at(level, pos)) {
            return true;
        }
        for (Direction direction : Direction.values()) {
            BlockPos next = pos.relative(direction);
            boolean sameChunk = next.getX() >> 4 == pos.getX() >> 4 && next.getZ() >> 4 == pos.getZ() >> 4;
            if (!sameChunk && !LandReady.at(level, next) || !level.getFluidState(next).isEmpty()) {
                return true;
            }
        }
        return false;
    }

    /** Adds bite progress to a block and returns the new total. Several ants share it. */
    public float addDigProgress(BlockPos pos, float amount) {
        if (!phase6Cathedral()) {
            return digProgress.merge(pos.immutable(), amount, Float::sum);
        }
        if (digProgress.size() >= PHASE6_MAX_PARTIAL_DIGS && !digProgress.containsKey(pos)) {
            return 0.0F; // do not start unknown soil once checked ownership tracking is full
        }
        return digProgress.merge(pos.immutable(), Math.min(1.0F, amount), (a, b) -> Math.min(1.0F, a + b));
    }

    public void clearDigProgress(BlockPos pos) {
        digProgress.remove(pos);
    }

    /**
     * Nest stages: how many levels (top to bottom: each a stair, a tunnel and a room) the workers may dig now. A level
     * opens once the colony has the workers and the stored food its species profile asks for ({@code nest.level_unlocks}),
     * so a young colony has a small, shallow nest that grows deeper as the colony grows. Once open a level stays open,
     * even if the colony shrinks again.
     */
    public int levelsUnlocked(Level level) {
        int now = colony.profile().nest().levelsFor(colony.getCount(Caste.WORKER), colony.food().getFood());
        if (now > levelsUnlocked) {
            levelsUnlocked = now;
        }
        return levelsUnlocked;
    }

    /** Every level may be dug (an old colony placed in new land, M8 step 1b, dug them all long ago). */
    public void unlockAllLevels() {
        levelsUnlocked = Integer.MAX_VALUE;
    }

    /** Tests only: every level may be dug at once (for tests about the digging itself, not about nest stages). */
    public void unlockAllLevelsForTests() {
        unlockAllLevels();
    }

    void save(CompoundTag tag) {
        if (phase6 != null) {
            tag.put(PHASE6_KEY, phase6.save());
        }
        if (phase6Cathedral() && !digProgress.isEmpty()) {
            ListTag digs = new ListTag();
            digProgress.forEach((pos, progress) -> {
                CompoundTag entry = new CompoundTag();
                entry.putLong("at", pos.asLong());
                entry.putFloat("progress", progress);
                digs.add(entry);
            });
            tag.put(PHASE6_DIG_KEY, digs);
        }
        tag.putInt("nestLevelsUnlocked", levelsUnlocked);
        foodWays.save(tag);
        if (fittedTunnels != null) {
            ListTag fitted = new ListTag();
            for (NestPlan.ForagingTunnel tunnel : fittedTunnels) {
                CompoundTag entry = new CompoundTag();
                entry.putLongArray("cells", tunnel.tunnel().stream().mapToLong(BlockPos::asLong).toArray());
                entry.putLong("hole", tunnel.hole().asLong());
                entry.putInt("side", tunnel.side().get3DDataValue());
                fitted.add(entry);
            }
            tag.put("fittedTunnels", fitted);
        }
        if (site != null && layout != null) {
            tag.putString("nestSite", site);
            ListTag rooms = new ListTag();
            for (NestPlan.Chamber room : layout.chambers()) {
                CompoundTag entry = new CompoundTag();
                entry.putString("kind", room.kind().name());
                entry.putLong("center", room.center().asLong());
                entry.putLongArray("cells", room.cells().stream().mapToLong(BlockPos::asLong).toArray());
                entry.putLongArray("wayIn", room.wayIn().stream().mapToLong(BlockPos::asLong).toArray());
                entry.putLongArray("room", room.room().stream().mapToLong(BlockPos::asLong).toArray());
                rooms.add(entry);
            }
            tag.put("nestReadyRooms", rooms);
            if (!ramps.isEmpty()) {
                List<Map.Entry<BlockPos, Direction>> carved = List.copyOf(ramps.entrySet());
                tag.putLongArray("nestRampCells", carved.stream().mapToLong(entry -> entry.getKey().asLong()).toArray());
                tag.putIntArray("nestRampSides", carved.stream().mapToInt(entry -> entry.getValue().get2DDataValue()).toArray());
            }
        } else if (layout != null) {
            tag.putInt("nestDepth", layout.shaftDepth());
            tag.putInt("nestDirection", layout.direction().get2DDataValue());
            tag.putInt("nestLevels", layout.chambers().size());
            tag.putBoolean("nestFounding", layout.founding() != null);
            tag.putIntArray("nestRoomSizes", layout.sizes().toArray());
        }
    }

    void load(CompoundTag tag) {
        if (!canReadPhase6(tag)) {
            // Do not run a future structure under the old rules. The manager keeps the complete unread colony.
            throw new IllegalArgumentException("Unrecognized Phase 6 nest " + tag.get(PHASE6_KEY));
        }
        phase6 = Phase6NestTrial.read(tag);
        digProgress.clear();
        if (phase6Cathedral() && tag.contains(PHASE6_DIG_KEY)) {
            digProgress.putAll(readPhase6Dig(tag));
        }
        phase6PlannedLayout = null;
        phase6Plan = null;
        phase6Routes = Phase6Routes.EMPTY;
        waysChanged();
        // A nest saved before nest stages existed digs all its levels, as it did then.
        levelsUnlocked = tag.contains("nestLevelsUnlocked") ? tag.getInt("nestLevelsUnlocked") : Integer.MAX_VALUE;
        foodWays.load(tag);
        fittedTunnels = null;
        if (tag.contains("fittedTunnels")) {
            List<NestPlan.ForagingTunnel> fitted = new ArrayList<>();
            for (Tag element : tag.getList("fittedTunnels", Tag.TAG_COMPOUND)) {
                CompoundTag entry = (CompoundTag) element;
                List<BlockPos> cells = new ArrayList<>();
                for (long cell : entry.getLongArray("cells")) {
                    cells.add(BlockPos.of(cell));
                }
                if (!cells.isEmpty()) {
                    fitted.add(new NestPlan.ForagingTunnel(List.copyOf(cells), BlockPos.of(entry.getLong("hole")), Direction.from3DDataValue(entry.getInt("side"))));
                }
            }
            fittedTunnels = List.copyOf(fitted);
        }
        foragingTunnelsFor = null;
        allForagingTunnelsStale = true;
        // A nest of ready spaces (M8 step 1d), its rooms as they were laid out.
        site = null;
        if (tag.contains("nestSite")) {
            List<NestPlan.Chamber> rooms = new ArrayList<>();
            for (Tag element : tag.getList("nestReadyRooms", Tag.TAG_COMPOUND)) {
                CompoundTag entry = (CompoundTag) element;
                NestPlan.Kind kind;
                try {
                    kind = NestPlan.Kind.valueOf(entry.getString("kind"));
                } catch (IllegalArgumentException e) {
                    continue;
                }
                rooms.add(new NestPlan.Chamber(kind, positions(entry.getLongArray("cells")), BlockPos.of(entry.getLong("center")),
                        positions(entry.getLongArray("wayIn")), positions(entry.getLongArray("room"))));
            }
            Map<BlockPos, Direction> carved = new HashMap<>();
            long[] cells = tag.getLongArray("nestRampCells");
            int[] sides = tag.getIntArray("nestRampSides");
            for (int i = 0; i < cells.length && i < sides.length; i++) {
                carved.put(BlockPos.of(cells[i]), Direction.from2DDataValue(sides[i]));
            }
            settle(tag.getString("nestSite"), rooms, carved);
        } else if (tag.contains("nestLevels")) {
            // The nest plan it was digging (old saves have none: it is worked out again from the ground).
            int depth = tag.getInt("nestDepth");
            Direction direction = Direction.from2DDataValue(tag.getInt("nestDirection"));
            // Nests planned before founding chambers existed have none (the key is missing: false), and nests planned
            // before the room sizes came from the species profile have the default sizes (no sizes saved).
            NestPlan.RoomSizes sizes = NestPlan.RoomSizes.fromArray(tag.getIntArray("nestRoomSizes"));
            layout = new NestLayout.Planner(colony, center, sizes).rebuild(depth, direction, tag.getInt("nestLevels"), tag.getBoolean("nestFounding"));
        }
    }

    @Nullable
    private static Map<BlockPos, Float> readPhase6Dig(CompoundTag tag) {
        if (!(tag.get(PHASE6_DIG_KEY) instanceof ListTag digs) || digs.size() > PHASE6_MAX_PARTIAL_DIGS
                || !digs.isEmpty() && digs.getElementType() != Tag.TAG_COMPOUND) {
            return null;
        }
        Map<BlockPos, Float> progress = new HashMap<>();
        for (Tag element : digs) {
            CompoundTag entry = (CompoundTag) element;
            float amount = entry.getFloat("progress");
            if (entry.size() != 2 || !entry.contains("at", Tag.TAG_LONG) || !entry.contains("progress", Tag.TAG_FLOAT)
                    || !Float.isFinite(amount) || amount <= 0.0F || amount > 1.0F
                    || progress.putIfAbsent(BlockPos.of(entry.getLong("at")), amount) != null) {
                return null;
            }
        }
        return progress;
    }

    private static List<BlockPos> positions(long[] cells) {
        List<BlockPos> out = new ArrayList<>(cells.length);
        for (long cell : cells) {
            out.add(BlockPos.of(cell));
        }
        return List.copyOf(out);
    }
}
