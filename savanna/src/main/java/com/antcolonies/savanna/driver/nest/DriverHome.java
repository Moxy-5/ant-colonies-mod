package com.antcolonies.savanna.driver.nest;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import com.antcolonies.colony.Colony;
import com.antcolonies.colony.LandReady;
import com.antcolonies.colony.Nest;
import com.antcolonies.colony.NestPlan;
import com.antcolonies.cubes.CubeDig;
import com.antcolonies.cubes.CubeMask;
import com.antcolonies.cubes.CutSoils;
import com.antcolonies.savanna.colony.SavannaParts;
import com.antcolonies.savanna.SavannaSpecies;
import com.antcolonies.savanna.block.TreeRootsBlock;
import com.antcolonies.savanna.registry.CurtainBlocks;
import com.antcolonies.savanna.registry.RootBlocks;
import com.antcolonies.savanna.driver.nest.DriverPlan.Job;
import com.antcolonies.savanna.driver.nest.DriverPlan.Kind;
import com.antcolonies.savanna.driver.nest.DriverPlan.Part;
import com.antcolonies.savanna.driver.nest.DriverSoil.State;
import com.antcolonies.savanna.entity.DriverAntEntity;

import org.jetbrains.annotations.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * A driver ant colony's home under its tree: which part of the {@link DriverPlan} is dug next, who digs and who carries,
 * the loose piles at the walls and the heap round the trunk, and what the shared nest code is told of the finished rooms.
 *
 * <p><b>The ground is the truth.</b> A job is done when its cubes are gone, never because somebody said so: a player, a
 * blast or a reload in the middle changes nothing that has to be put right here. Saved are only the plan, where the heap
 * may lie, and the piles.
 */
public final class DriverHome {
    /** A pile smaller than this many cubes still moves on with its digger; 8 are one layer of 2 pixels over a whole block. */
    static final int LOAD = 8;
    /** A pile this big is in the way: if nobody comes when she calls, the digger clears it herself before she digs on. */
    static final int PILE_FULL = 24;
    /** The pile's middle is this far behind the digger's (blocks; in the film 4 pixels). */
    static final double BEHIND = 0.25;
    /** A place at a wall, or a pile, is kept this long for an ant that is not heard of (ticks). */
    private static final int KEPT = 600;
    /** So many jobs are open at a time (two diggers each); one slope at a time, as nobody gets past the end of it. */
    private static final int JOBS_AT_ONCE = 2;
    /** An ant in the nest that stands on no floor and does nothing is set on one after this long (seconds). */
    private static final int CAUGHT = 10;

    /** How many times quicker they dig: 1 in the game. Tests turn it up. */
    public static int pace = 1;

    /** A pile of loose soil at a wall. */
    static final class Pile {
        static final int LEFT_BEHIND = 2;
        final int job;
        /** Whose it is, 0 or 1; {@link #LEFT_BEHIND} more: nobody's, she has gone on. */
        int half;
        Vec3 at;
        int cubes;
        BlockState soil;
        /** Who comes for it ({@link DriverScoop}). Never saved: what they have in their arms still counts here. */
        final List<DriverScoop.Comer> comers = new ArrayList<>();
        /** Its digger has called for help; until then she does not again. */
        long calledUntil;
        /** Nobody found a way to it just now: until then nobody tries again. */
        long restUntil;
        /** What the players see of it. Never saved. */
        @Nullable
        SoilPile shown;
        private int shownAs = -1;
        /** How its soil lies about, and for whom it was laid so last. */
        final LyingSoil dirt = new LyingSoil();
        @Nullable
        LyingSoil.Lane lane;

        Pile(int job, int half, Vec3 at, int cubes, BlockState soil) {
            this.job = job;
            this.half = half;
            this.at = at;
            this.cubes = cubes;
            this.soil = soil;
        }

        @Nullable
        DriverScoop.Comer comer(UUID ant) {
            return comers.stream().filter(c -> c.ant.equals(ant)).findFirst().orElse(null);
        }

        /** Cubes that lie there still: not those in somebody's arms. */
        int lying() {
            return cubes - comers.stream().mapToInt(c -> c.taken).sum();
        }

        /** Cubes nobody comes for. */
        int free() {
            return cubes - comers.stream().mapToInt(c -> c.load).sum();
        }
    }

    /** One digger's half of a job. */
    static final class Place {
        final int job, half;
        UUID digger;
        long until;
        /** The side she struck last. */
        int side = -1;
        /** Cubes of hers have gone, and what comes of it for the whole piece ({@link #settles}) is still to be done. */
        boolean unsettled;

        Place(int job, int half, UUID digger, long until) {
            this.job = job;
            this.half = half;
            this.digger = digger;
            this.until = until;
        }
    }

    /** Null: a nest cut to look at, nobody's. */
    @Nullable
    private final Colony colony;
    @Nullable
    private DriverPlan plan;
    private List<Job> jobs = List.of();
    private DriverHeap heap;
    private final List<Pile> piles = new ArrayList<>();
    private final List<Place> places = new ArrayList<>();
    /** The ants on their way to the heap with a load, and until when we wait to hear of them. */
    private final Map<UUID, Load> carrying = new HashMap<>();
    /** What an ant has in her jaws, and until when nobody asks after her (below 0: not set yet, the game was loaded). */
    private record Load(BlockState soil, int cubes, long until) {
    }
    /** Since when the queen has found no way to her finished room (0: she has one). */
    private long shutOutSince;
    private Vec3 queenWasAt = Vec3.ZERO;
    /** For how many seconds something that can be dug has shut the cell they would dig from. */
    private int shut;
    /** How each job stands, as looked at last (once a second, and after each strike). */
    private State[] states = {};
    private long lookedAt = Long.MIN_VALUE;
    /** The first slope and the start of the room were finished once. Saved. */
    private boolean ready;
    /** Ants that found no way to a place, and until when they do not ask again. */
    private final Map<UUID, Long> noWayTo = new HashMap<>(), noWayToPile = new HashMap<>();
    /** What the shared nest code was told last. */
    private Set<BlockPos> told = Set.of();
    private boolean wasAway;
    /** Cubes dug and cubes laid on the heap, ever (for the command, and a test that no soil is lost). */
    /** How many ants were caught down in the nest and set free since the world was opened (a test's eye: it should stay 0). */
    private int freed;
    private int helped;
    /** The latest stage they ever dug at, or that was cut by command. Saved. */
    private int cut;
    /** It lies in the bank behind glass that a command made ({@link DriverShow}). Saved. */
    private boolean shown;
    private int dug, laid, lost;
    private final Map<UUID, BlockPos> heading = new HashMap<>();
    /** How often in a row each found no way to a pile that others can walk to. */
    private final Map<UUID, Integer> fencedIn = new HashMap<>();
    private final Map<UUID, Integer> caught = new HashMap<>();
    /** Soil the window took the place of, to be put back before it is dug ({@link DriverWindow}). */
    private final Map<BlockPos, BlockState> behindGlass = new HashMap<>();

    public DriverHome(@Nullable Colony colony) {
        this.colony = colony;
    }

    public static Optional<DriverHome> of(Colony colony) {
        return colony.part(SavannaParts.DRIVER_HOME);
    }

    // ---------------------------------------------------------------- the start, and all at once

    /** From now on this is the nest they dig. */
    public void begin(ServerLevel level, DriverPlan plan) {
        this.plan = plan;
        this.jobs = plan.jobs();
        this.heap = DriverHeap.round(level, plan);
        this.states = new State[jobs.size()];
        lookedAt = Long.MIN_VALUE;
        for (int x = -1; x <= 0; x++) {
            // (the tree's roots go through here for sure: the curtain will hang on them)
            BlockState there = level.getBlockState(plan.cell(x, DriverPlan.UPPER, 0)), full = RootBlocks.rooted(there);
            if (DriverSite.isSoil(there)) {
                level.setBlock(plan.cell(x, DriverPlan.UPPER, 0), full != null ? full : RootBlocks.ROOTED_DIRT.get().defaultBlockState(), net.minecraft.world.level.block.Block.UPDATE_CLIENTS);
            }
        }
        look(level);
        changed(level);
    }

    // ---------------------------------------------------------------- the tree's roots in the room ({@link TreeRootsBlock})

    /**
     * Which roots hang in this cell now that its soil is gone: in a nest's room the curtain's own, along the middle under the
     * roof, and no others (null); anywhere else the {@code loose} ones.
     */
    @Nullable
    public static BlockState rootsAt(ServerLevel level, BlockPos pos, BlockState loose) {
        for (Colony colony : com.antcolonies.colony.ColonyManager.get(level).getColonies()) {
            DriverPlan plan = colony.getSpecies().equals(SavannaSpecies.DORYLUS) ? of(colony).map(DriverHome::plan).orElse(null) : null;
            if (plan == null) {
                continue;
            }
            int[] at = plan.local(pos);
            if (at[1] < DriverPlan.FLOOR || at[1] > DriverPlan.UPPER || plan.columnStage(at[0], at[2]) < 0) {
                continue;
            }
            return at[1] != DriverPlan.UPPER || at[2] != 0 || at[0] < -1 || at[0] > 0 ? null
                    : loose.setValue(TreeRootsBlock.WHERE, at[0] < 0 ? TreeRootsBlock.Where.LEFT : TreeRootsBlock.Where.RIGHT).setValue(TreeRootsBlock.FRONT, plan.front());
        }
        return loose;
    }

    /** The outer cells keep some soil under the roof: once they are dug their roots are shown with those beside them. */
    private void widenRoots(ServerLevel level) {
        for (int i = 0; i < jobs.size(); i++) {
            int[] at = plan.local(jobs.get(i).parts().get(0).block());
            if (jobs.get(i).kind() != Kind.ROOM || states[i] != State.DONE || at[2] != 0 || at[0] != DriverPlan.X0 && at[0] != DriverPlan.X1) {
                continue;
            }
            BlockPos beside = plan.cell(at[0] < 0 ? -1 : 0, DriverPlan.UPPER, 0);
            BlockState roots = level.getBlockState(beside);
            if (roots.is(RootBlocks.TREE_ROOTS.get()) && roots.getValue(TreeRootsBlock.WHERE) != TreeRootsBlock.Where.LOOSE && !roots.getValue(TreeRootsBlock.WHERE).wide) {
                level.setBlock(beside, roots.setValue(TreeRootsBlock.WHERE, at[0] < 0 ? TreeRootsBlock.Where.LEFT_WIDE : TreeRootsBlock.Where.RIGHT_WIDE), net.minecraft.world.level.block.Block.UPDATE_CLIENTS);
            }
        }
    }

    /** Cuts everything up to the stage for so many ants, and lays the soil on the heap. */
    public void cutNow(ServerLevel level, int ants) {
        if (plan == null) {
            return;
        }
        for (Place place : List.copyOf(places)) {
            settles(level, place);                  // (they went away in the middle of a swipe)
        }
        int stage = DriverPlan.stageFor(ants);
        cut = Math.max(cut, stage);
        Map<BlockState, Integer> soils = new java.util.LinkedHashMap<>();
        for (Job job : jobs) {
            if (job.stage() <= stage) {
                takeGlassOut(level, job);
                BlockState soil = soilOf(level, job);
                int cubes = DriverSoil.finish(level, job);
                if (cubes > 0) {
                    soils.merge(soil, cubes, Integer::sum);
                    dug += cubes;
                }
            }
        }
        for (Pile pile : piles) {
            if (pile.cubes > 0) {
                soils.merge(pile.soil, pile.cubes, Integer::sum);
            }
            hide(pile);
        }
        piles.clear();
        places.clear();
        RandomSource random = RandomSource.create(plan.seed());
        // (half at each open hole, mixed as it comes up)
        int turn = 0;
        while (!soils.isEmpty()) {
            for (Iterator<Map.Entry<BlockState, Integer>> it = soils.entrySet().iterator(); it.hasNext();) {
                Map.Entry<BlockState, Integer> e = it.next();
                int some = Math.min(e.getValue(), 3 * LOAD);
                int hole = stage > 0 && turn++ % 3 == 2 ? 1 - plan.firstHole() : plan.firstHole();
                laid += some - heap.pourAll(level, plan.mouth(hole), e.getKey(), some, random);
                if (e.getValue() <= some) {
                    it.remove();
                } else {
                    e.setValue(e.getValue() - some);
                }
            }
        }
        look(level);
        tellNest(level);
        changed(level);
    }

    private static BlockState soilOf(ServerLevel level, Job job) {
        for (Part part : job.parts()) {
            BlockState soil = CutSoils.soilAt(level, part.block());
            if (DriverSite.isSoil(soil)) {
                return DriverSoil.loose(soil);
            }
        }
        return Blocks.DIRT.defaultBlockState();
    }

    // ---------------------------------------------------------------- once a second

    public void tick(ServerLevel level) {
        if (plan == null || !loaded(level)) {
            return;
        }
        if (wasAway) {
            wasAway = false;
            askAfterCarriers(level, true);
            cutNow(level, colony.getMemberCount());
        }
        long now = level.getGameTime();
        for (Place place : List.copyOf(places)) {
            if (place.until < now || place.unsettled && !(level.getEntity(place.digger) instanceof DriverAntEntity ant && ant.isAlive())) {
                leave(level, place);
            }
        }
        askAfterCarriers(level, false);
        noWayTo.values().removeIf(until -> until < now);
        noWayToPile.values().removeIf(until -> until < now);
        for (Pile pile : piles) {
            pile.comers.removeIf(c -> c.until < now || !(level.getEntity(c.ant) instanceof DriverAntEntity ant && ant.isAlive()));
        }
        look(level);
        widenRoots(level);
        for (Pile pile : piles) {
            show(level, pile);
        }
        tellNest(level);
        openTheWay(level);
        freeTheCaught(level);
        letTheQueenIn(level);
    }

    /** The colony is only numbers now: nothing is dug, it is made good when somebody comes back. */
    public void tickAway(ServerLevel level) {
        if (plan != null && !wasAway) {
            wasAway = true;
            changed(level);
        }
    }

    /** Whether all the nest's land is there. */
    private boolean loaded(ServerLevel level) {
        BlockPos a = plan.mouth(DriverPlan.LEFT), b = plan.mouth(DriverPlan.RIGHT), c = plan.cell(0, 0, 8), d = plan.cell(0, 0, -8);
        return LandReady.box(level, Math.min(Math.min(a.getX(), b.getX()), Math.min(c.getX(), d.getX())), Math.min(Math.min(a.getZ(), b.getZ()), Math.min(c.getZ(), d.getZ())),
                Math.max(Math.max(a.getX(), b.getX()), Math.max(c.getX(), d.getX())), Math.max(Math.max(a.getZ(), b.getZ()), Math.max(c.getZ(), d.getZ())));
    }

    private void look(ServerLevel level) {
        cut = Math.max(cut, stage());
        for (int i = 0; i < jobs.size(); i++) {
            states[i] = DriverSoil.state(level, jobs.get(i));
            if (jobs.get(i).stage() > cut) {
                continue; // (what is only planned is anybody's ground: a player may dig a cellar there)
            }
            if ((states[i] == State.DONE || states[i] == State.BLOCKED) && colony != null) {
                DriverSoil.stopUp(level, jobs.get(i));
            }
            if (states[i] == State.BLOCKED && DriverSoil.mend(level, jobs.get(i))) {
                states[i] = DriverSoil.state(level, jobs.get(i));
            }
        }
        lookedAt = level.getGameTime();
        ready |= roomDone();
    }

    private void changed(ServerLevel level) {
        if (colony != null) {
            com.antcolonies.colony.ColonyManager.get(level).markChanged();
        }
    }

    /** Tells the shared nest code which rooms there are, whenever another cell is open or shut. Nothing before the first room is done. */
    private void tellNest(ServerLevel level) {
        Set<BlockPos> open = new LinkedHashSet<>();
        Map<BlockPos, Direction> ramps = new HashMap<>();
        List<BlockPos> floors = new ArrayList<>();
        if (roomReady()) {
            for (int i = 0; i < jobs.size(); i++) {
                Job job = jobs.get(i);
                if (states[i] == State.DONE && job.kind() != Kind.BITES) {
                    for (Part part : job.parts()) {
                        if (Nest.isDugOut(level, part.block()) || level.getBlockState(part.block()).is(RootBlocks.TREE_ROOTS.get())) {
                            open.add(part.block());
                        }
                    }
                    if (job.high() != null) {
                        ramps.put(job.parts().get(0).block(), job.high());
                    } else if (open.contains(job.parts().get(0).block())) {
                        floors.add(job.parts().get(0).block());
                    }
                }
            }
        }
        if (colony == null || open.equals(told) || !roomReady()) {
            return;
        }
        told = open;
        BlockPos door = null;
        int first = plan.firstHole();
        for (int i = 0; i <= DriverPlan.X1 - DriverPlan.X0 && door == null; i++) {
            BlockPos at = plan.cell(first == DriverPlan.LEFT ? DriverPlan.X0 + i : DriverPlan.X1 - i, DriverPlan.FLOOR, DriverPlan.Z0);
            door = floors.contains(at) ? at : null;
        }
        if (door == null) {
            colony.nest().settle("under a tree", List.of(), ramps);
            return;
        }
        List<BlockPos> reached = new ArrayList<>(List.of(door));
        for (int i = 0; i < reached.size(); i++) {
            for (Direction side : Direction.Plane.HORIZONTAL) {
                BlockPos by = reached.get(i).relative(side);
                if (floors.contains(by) && !reached.contains(by)) {
                    reached.add(by);
                }
            }
        }
        List<BlockPos> room = new ArrayList<>(reached.subList(1, reached.size()));
        List<BlockPos> brood = new ArrayList<>(room.stream().filter(c -> plan.local(c)[2] > DriverPlan.Z0).toList());
        room.add(door);
        BlockPos center = plan.cell(-1, DriverPlan.FLOOR, 0);
        List<BlockPos> cells = List.copyOf(open), way = List.of(door);
        List<NestPlan.Chamber> rooms = new ArrayList<>(List.of(new NestPlan.Chamber(NestPlan.Kind.QUEEN, cells, center, way, List.copyOf(room))));
        if (!brood.isEmpty()) {
            rooms.add(new NestPlan.Chamber(NestPlan.Kind.NURSERY, cells, center, way, List.copyOf(brood)));
        }
        colony.nest().settle("under a tree", rooms, ramps);
    }

    // ---------------------------------------------------------------- who does what

    /** The stage they dig at now, or have dug: by how many they are. */
    public int stage() {
        return colony == null ? cut : DriverPlan.stageFor(colony.getMemberCount());
    }

    /** What a job still waits for: the finished cell it is dug from. (Not one half dug, though no body bumps into what is left there: no carrier finds a way over it.) */
    private boolean within(ServerLevel level, Job job) {
        BlockPos from = DriverFace.approach(plan, job);
        return Nest.isDugOut(level, from) || DriverSite.isFree(level, from) && !(level.getBlockState(from).getBlock() instanceof com.antcolonies.cubes.CutSoilBlock);
    }

    /** Soil somebody put into the very cell they would dig from (the hole's mouth) comes loose after a while: else all would wait for good. */
    private void openTheWay(ServerLevel level) {
        BlockPos at = null;
        if (openJobs(level).isEmpty()) {
            for (int i = 0; i < jobs.size() && jobs.get(i).stage() <= stage() && at == null; i++) {
                BlockPos cell = states[i] == State.OPEN ? DriverFace.approach(plan, jobs.get(i)) : null;
                at = cell != null && !within(level, jobs.get(i)) && DriverSite.isSoil(level.getBlockState(cell)) ? cell : null;
            }
        }
        shut = at == null ? 0 : shut + 1;
        if (shut > 10) {
            shut = 0;
            level.destroyBlock(at, !(level.getBlockState(at).getBlock() instanceof com.antcolonies.cubes.CutSoilBlock));
        }
    }

    /** The jobs that can be dug now, first ones first. */
    private List<Integer> openJobs(ServerLevel level) {
        List<Integer> open = new ArrayList<>();
        int stage = stage();
        for (int i = 0; i < jobs.size() && open.size() < JOBS_AT_ONCE; i++) {
            Job job = jobs.get(i);
            if (job.stage() > stage) {
                break;
            }
            if (!behindGlass.isEmpty() && takeGlassOut(level, job)) {
                states[i] = DriverSoil.state(level, job);
            }
            if (states[i] == State.OPEN && within(level, job)) {
                open.add(i);
                if (job.kind() == Kind.RAMP) {
                    break;
                }
            }
        }
        return open;
    }

    /** A free place at a wall for this ant, kept for her from now on; null if there is none. */
    @Nullable
    Place takePlace(ServerLevel level, DriverAntEntity ant) {
        long now = level.getGameTime();
        for (Place place : places) {
            if (place.digger.equals(ant.getUUID())) {
                place.until = now + KEPT;
                return place;
            }
        }
        if (plan == null || !loaded(level) || noWayTo.getOrDefault(ant.getUUID(), 0L) > now) {
            return null;
        }
        // (a soldier only now and then: one at a time, and never where the slope is dug)
        boolean soldier = ant.build() == DriverAntEntity.Build.SOLDIER;
        for (int j : openJobs(level)) {
            for (int half = 0; half < 2; half++) {
                int h = half, job = j;
                if (places.stream().anyMatch(p -> p.job == job && p.half == h) || soldier && (jobs.get(j).kind() == Kind.RAMP || soldiersDigging(level) > 0)
                        || strike(level, ant, j, half, -1) == null) {
                    continue;
                }
                Pile pile = pileAt(j, half);
                if (pile != null && pile.cubes >= PILE_FULL && !pile.comers.isEmpty()) {
                    continue;
                }
                Place place = new Place(j, half, ant.getUUID(), now + KEPT);
                places.add(place);
                return place;
            }
        }
        return null;
    }

    private long soldiersDigging(ServerLevel level) {
        return places.stream().filter(p -> level.getEntity(p.digger) instanceof DriverAntEntity a && a.build() == DriverAntEntity.Build.SOLDIER).count();
    }

    /** The places where cubes have left the wall and their swipe is not over yet (a test's eye). */
    List<Place> halfway() {
        return places.stream().filter(p -> p.unsettled).toList();
    }

    /** Cubes of ragged edge that still stand at finished pieces (a test's eye: it should be 0). */
    int raggedLeft(ServerLevel level) {
        int left = 0;
        for (int i = 0; i < jobs.size(); i++) {
            int job = i;
            if (states[i] == State.DONE && jobs.get(i).stage() <= cut && halfway().stream().noneMatch(p -> p.job == job)) {
                for (Part edge : jobs.get(i).edges()) {
                    left += DriverSite.isSoil(level.getBlockState(edge.block())) ? CubeMask.count(CutSoils.remaining(level, edge.block()) & edge.cubes()) : 0;
                }
            }
        }
        return left;
    }

    boolean keeps(Place place) {
        return places.contains(place);
    }

    /** She found no way to her place: she asks for none for a while. */
    void noWay(ServerLevel level, Place place) {
        noWayTo.put(place.digger, level.getGameTime() + 200);
    }

    void leave(ServerLevel level, Place place) {
        settles(level, place);
        places.remove(place);
        Pile pile = pileAt(place.job, place.half);
        if (pile != null && pile.cubes <= 0) {
            piles.remove(pile);
            hide(pile);
        }
    }

    void stays(ServerLevel level, Place place) {
        place.until = level.getGameTime() + KEPT;
    }

    Job job(int number) {
        return jobs.get(number);
    }

    static int cubesAStrike(DriverAntEntity.Build build) {
        return switch (build) {
            case SMALL -> 1;
            case MEDIUM -> 2;
            case SOLDIER -> 4;
        };
    }

    /** From the wall to her middle while she digs ({@code clips.md}, section 3), for an ant of her length. */
    static double reach(DriverAntEntity ant, boolean down) {
        double made = switch (ant.build()) {
            case SMALL -> down ? 0.042 : 0.047;
            case MEDIUM -> down ? 0.070 : 0.080;
            case SOLDIER -> 0.174;
        };
        return made * (ant.getLengthMm() > 0 ? ant.getLengthMm() / ant.build().commonest : 1.0);
    }

    @Nullable
    DriverFace.Strike strike(ServerLevel level, DriverAntEntity ant, int job, int half, int side) {
        return DriverFace.next(block -> DriverSite.isSoil(level.getBlockState(block)) ? CutSoils.remaining(level, block) : CubeMask.EMPTY,
                plan, jobs.get(job), half, cubesAStrike(ant.build()) * pace, reach(ant, false), reach(ant, true), side);
    }

    /**
     * The cubes leave the wall, those that lose their hold with them too, and count as lying on her pile. To the eye they are all
     * still there and come loose stroke by stroke ({@link SwipeBits}). How many went.
     */
    int breaks(ServerLevel level, DriverAntEntity ant, Place place, DriverFace.Strike strike) {
        Job job = jobs.get(place.job);
        BlockState[] soil = {null};
        List<Part> gone = new ArrayList<>(takes(level, ant, strike.cubes(), soil));
        place.side = strike.side();
        states[place.job] = DriverSoil.state(level, job);
        if (gone.isEmpty()) {
            return 0;
        }
        gone.addAll(takes(level, null, crumbles(level, job, gone), soil));
        place.unsettled = true;
        // (it stays where the soil was told to fly to, even if somebody has just taken a load off it)
        Pile pile = pileAt(place.job, place.half);
        pile = pile == null ? pileBehind(level, place, strike) : pile;
        pile.lane = lane(place.job, place.half, strike.stand(), DriverSwipe.back(ant.build()) + (strike.down() ? 2 * Math.max(0, strike.front() - 1) : 0));
        int[] to = lands(level, pile, gone, soil[0]);
        if (pile.shown != null) {
            pile.shown.breaks(gone, pile.dirt, to);
        }
        return count(gone);
    }

    /** Digs these cubes for the colony, or for nobody in particular ({@code ant} null). Those that really went; {@code soil}: of what, the first told. */
    private List<Part> takes(ServerLevel level, @Nullable DriverAntEntity ant, List<Part> cubes, BlockState[] soil) {
        List<Part> gone = new ArrayList<>();
        for (Part part : cubes) {
            CubeDig.Result result = DriverSite.isSoil(level.getBlockState(part.block())) ? CubeDig.dig(level, ant == null ? null : colony, part.block(), part.cubes(), null, ant, CubeDig.NO_VERSION) : null;
            if (result != null && result.cubes() > 0) {
                soil[0] = soil[0] == null ? result.soil() : soil[0];
                gone.add(new Part(part.block(), result.removed()));
            }
        }
        return gone;
    }

    private static int count(List<Part> cubes) {
        return cubes.stream().mapToInt(p -> CubeMask.count(p.cubes())).sum();
    }

    /** It is on the pile from now on. The places where it comes to lie. */
    private int[] lands(ServerLevel level, Pile pile, List<Part> gone, BlockState soil) {
        int cubes = count(gone);
        dug += cubes;
        if (pile.cubes == 0) {
            pile.soil = DriverSoil.loose(soil);
        }
        pile.cubes += cubes;
        changed(level);
        return show(level, pile);
    }

    /** The soil has given: if that was the last of the piece, its slope is trodden smooth and its ragged edges come down. Also when she is called away before. */
    void settles(ServerLevel level, Place place) {
        if (!place.unsettled) {
            return;
        }
        place.unsettled = false;
        if (places.stream().anyMatch(p -> p.job == place.job && p.unsettled)) {
            return;                                 // (the bits of the one beside her still stand there: it is hers to finish)
        }
        Job job = jobs.get(place.job);
        smooths(level, job);
        states[place.job] = DriverSoil.state(level, job);
        if (states[place.job] == State.DONE) {
            ready |= roomDone();
            BlockState[] soil = {null};
            List<Part> gone = takes(level, null, job.edges(), soil);
            Pile pile = pileAt(place.job, place.half);
            if (!gone.isEmpty() && pile != null) {
                int[] to = lands(level, pile, gone, soil[0]);
                if (pile.shown != null) {
                    pile.shown.comesDown(gone, pile.dirt, to);
                }
            } else if (!gone.isEmpty()) {
                int cubes = count(gone);
                dug += cubes;
                leaves(level, soil[0], cubes);
            }
            tellNest(level);
        }
        changed(level);
    }

    /** All the steps of a slope are dug: it becomes a ramp. */
    private static void smooths(ServerLevel level, Job job) {
        if (job.high() != null && job.parts().stream().allMatch(p -> (CutSoils.remaining(level, p.block()) & p.cubes()) == 0)) {
            DriverSoil.carve(level, job);
        }
    }

    /** The pile that belongs to a digger's place, behind her. It moves on with the wall; a big one lies where it lies until it is carried off. */
    private Pile pileBehind(ServerLevel level, Place place, DriverFace.Strike strike) {
        Vec3 behind = DriverFace.pile(plan, strike.stand(), strike.yaw(), DriverFace.behind(strike));
        Pile pile = pileAt(place.job, place.half);
        if (strike.down()) {                        // what fell from the wall lies where she steps back to: she shoves it back behind the pit
            for (Pile there : piles) {
                if (there.job == place.job && DriverFace.covers(there.at, strike)) {
                    there.at = behind;
                }
            }
        }
        if (pile != null && pile.cubes >= LOAD && pile.at.distanceTo(behind) > 0.6) {
            pile.half |= Pile.LEFT_BEHIND;
            pile = null;
        }
        if (pile == null) {
            pile = new Pile(place.job, place.half, behind, 0, DriverSoil.loose(CutSoils.soilAt(level, strike.cubes().get(0).block())));
            piles.add(pile);
        } else if (pile.cubes < LOAD) {
            pile.at = behind;
        }
        return pile;
    }

    /** She begins a swipe: the players' games are told what will go and when, so that they can take its look before. */
    void bites(ServerLevel level, Place place, DriverFace.Strike strike, DriverSwipe swipe) {
        Pile pile = pileBehind(level, place, strike);
        show(level, pile);
        if (pile.shown != null) {
            Job job = jobs.get(place.job);
            List<Part> along = crumbles(level, job, strike.cubes());
            Set<BlockPos> blocks = new LinkedHashSet<>();
            strike.cubes().forEach(p -> blocks.add(p.block()));
            along.forEach(p -> blocks.add(p.block()));
            job.edges().forEach(p -> blocks.add(p.block()));
            pile.shown.bites(strike.cubes(), along, blocks, swipe, strike.stand(), floorUnder(level, strike.stand()), strike.yaw(), strike.down());
        }
    }

    /** She is at it still; {@code over}: that swipe has come to its end. */
    void strikes(Place place, boolean over) {
        Pile pile = pileAt(place.job, place.half);
        if (pile != null && pile.shown != null) {
            if (over) {
                pile.shown.done();
            } else {
                pile.shown.atWork();
            }
        }
    }

    private static double floorUnder(ServerLevel level, Vec3 at) {
        return SoilPile.groundUnder(level, at);
    }

    /** What of the wall's ragged edge loses its hold with these cubes and comes down with them. */
    private static List<Part> crumbles(ServerLevel level, Job job, List<Part> gone) {
        List<Part> all = new ArrayList<>();
        for (Part edge : job.edges()) {
            long now = 0;
            for (long left = edge.cubes(); left != 0; left &= left - 1) {
                int c = Long.numberOfTrailingZeros(left);
                for (Direction d : Direction.Plane.HORIZONTAL) {
                    int x = CubeMask.x(c) + d.getStepX(), z = CubeMask.z(c) + d.getStepZ();
                    if (x < 0 || x > 3 || z < 0 || z > 3) {
                        BlockPos by = edge.block().relative(d);
                        long bit = CubeMask.bit(x & 3, CubeMask.y(c), z & 3);
                        for (Part part : gone) {
                            now |= part.block().equals(by) && (part.cubes() & bit) != 0 ? 1L << c : 0;
                        }
                    }
                }
            }
            if (now != 0 && DriverSite.isSoil(level.getBlockState(edge.block())) && (now &= CutSoils.remaining(level, edge.block())) != 0) {
                all.add(new Part(edge.block(), now));
            }
        }
        return all;
    }

    // ---------------------------------------------------------------- piles and loads

    @Nullable
    Pile pileAt(int job, int half) {
        for (Pile pile : piles) {
            if (pile.job == job && pile.half == half) {
                return pile;
            }
        }
        return null;
    }

    /** The pile with most that nobody comes for, a load of it hers from now on; null if there is none for her. */
    @Nullable
    Pile takePile(ServerLevel level, DriverAntEntity ant) {
        long now = level.getGameTime();
        if (noWayToPile.getOrDefault(ant.getUUID(), 0L) > now) {
            return null;
        }
        Pile best = null;
        for (Pile pile : piles) {
            if (pile.comer(ant.getUUID()) != null) {
                return pile;
            }
            int free = pile.free();
            boolean over = pile.half >= Pile.LEFT_BEHIND || states[pile.job] != State.OPEN || jobs.get(pile.job).stage() > stage();
            if (pile.comers.size() < DriverScoop.MOST_AT_ONE && pile.restUntil < now && (DriverScoop.unasked(ant, pile) || over && free > 0) && (best == null || free > best.free())) {
                best = pile;
            }
        }
        if (best != null) {
            comes(level, ant, best, false);
        }
        return best;
    }

    /** She comes for a load of it. */
    void comes(ServerLevel level, DriverAntEntity ant, Pile pile, boolean called) {
        pile.comers.removeIf(c -> c.ant.equals(ant.getUUID()));
        pile.comers.add(new DriverScoop.Comer(ant.getUUID(), DriverScoop.load(ant.build()) * pace, called, level.getGameTime() + KEPT));
    }

    /** Its digger has called: the nearest who are free come for it. How many. */
    int calls(ServerLevel level, DriverAntEntity ant, Pile pile) {
        pile.calledUntil = level.getGameTime() + DriverScoop.CALLS_AGAIN;
        List<DriverAntEntity> come = colony == null ? List.of() : DriverScoop.hear(level, colony, this, ant, pile.free(), DriverScoop.MOST_AT_ONE - pile.comers.size());
        come.forEach(helper -> comes(level, helper, pile, true));
        helped += come.size();
        return come.size();
    }

    /** How many came because a digger called, since the world was opened (a test's eye). */
    int helped() {
        return helped;
    }

    /** One who has soil in her arms, not lifted yet, comes for it no more (a test's hand). */
    boolean callsAScooperAway() {
        return piles.stream().anyMatch(p -> p.comers.stream().filter(c -> c.taken > 0).findFirst().map(p.comers::remove).orElse(false));
    }

    /** She draws some of it to her: so many cubes more in her arms, those that lie nearest to {@code mouth}. False: nothing lies there any more. */
    boolean scoops(ServerLevel level, Pile pile, DriverAntEntity ant, int upTo, Vec3 mouth) {
        DriverScoop.Comer hers = pile.comer(ant.getUUID());
        int more = hers == null ? 0 : Math.min(Math.min(upTo, hers.load) - hers.taken, pile.lying());
        if (more <= 0) {
            return false;
        }
        hers.taken += more;
        pile.dirt.takeFrom(mouth);
        if (pile.shown != null) {
            pile.shown.scoops(ant, (float) hers.taken / hers.load);
        }
        show(level, pile);
        pile.dirt.takeFrom(null);
        return true;
    }

    /** Where those stand who dig or load here, but her. */
    List<Vec3> inTheWay(ServerLevel level, Pile pile, DriverAntEntity ant) {
        List<Vec3> all = new ArrayList<>();
        for (Pile other : piles) {
            other.comers.stream().filter(c -> c.stand != null && !c.ant.equals(ant.getUUID())).forEach(c -> all.add(c.stand));
        }
        for (Place place : places) {
            if (place.job == pile.job && level.getEntity(place.digger) instanceof DriverAntEntity digger && digger != ant) {
                all.add(digger.position());
            }
        }
        return all;
    }

    boolean isAtPlace(UUID ant) {
        return places.stream().anyMatch(p -> p.digger.equals(ant));
    }

    boolean isComingForAPile(UUID ant) {
        return piles.stream().anyMatch(p -> p.comer(ant) != null);
    }

    /** Which open hole is nearer from here. */
    int nearerHole(Vec3 from) {
        int first = plan.firstHole(), other = 1 - first;
        return holeOpen(other) && plan.mouth(other).distToCenterSqr(from) < plan.mouth(first).distToCenterSqr(from) ? other : first;
    }

    /** Where on the heap a carrier goes: each to a place of her own, so that they spread out over it. */
    void heapFor(UUID ant, BlockPos base) {
        heading.put(ant, base);
    }

    boolean sharesHeap(UUID ant, BlockPos base) {
        return heading.entrySet().stream().noneMatch(e -> !e.getKey().equals(ant) && carrying.containsKey(e.getKey()) && e.getValue().equals(base));
    }

    /** Soil that found no way to the heap by an ant's feet: it goes there all the same; what has no room even so is lost. */
    void leaves(ServerLevel level, BlockState soil, int cubes) {
        int left = heap.pourAll(level, plan.mouth(plan.firstHole()), DriverSoil.loose(soil), cubes, level.random);
        laid += cubes - left;
        lost += left;
        changed(level);
    }

    /** Tests hurry the side steps too. */
    double stepPace() {
        return pace;
    }

    boolean isFor(Pile pile, DriverAntEntity ant) {
        return piles.contains(pile) && pile.comer(ant.getUUID()) != null;
    }

    /** She does not come for it any more; what she had scooped lies there again. */
    void givesUp(ServerLevel level, Pile pile, DriverAntEntity ant) {
        DriverScoop.Comer hers = pile.comer(ant.getUUID());
        if (hers != null) {
            pile.comers.remove(hers);
            if (hers.taken > 0 && piles.contains(pile)) {
                show(level, pile);
            }
        }
    }

    /** She found no way to a pile a moment ago: it is no use to call her. */
    boolean knowsNoWay(ServerLevel level, UUID ant) {
        return noWayToPile.getOrDefault(ant, 0L) > level.getGameTime();
    }

    /** She is still on her way to it: it stays hers. */
    void stillComing(ServerLevel level, Pile pile, DriverAntEntity ant) {
        DriverScoop.Comer hers = pile.comer(ant.getUUID());
        if (hers != null) {
            hers.until = level.getGameTime() + KEPT;
        }
    }

    /** She has found no way to it from where she is: another may, she does not ask again for a while. */
    void outOfReach(ServerLevel level, DriverAntEntity ant, Pile pile) {
        noWayToPile.put(ant.getUUID(), level.getGameTime() + 200);
        pile.restUntil = level.getGameTime() + 20;
        BlockPos mouth = plan.mouth(plan.firstHole());
        com.antcolonies.nav.LevelCellMap map = new com.antcolonies.nav.LevelCellMap(level);
        if (com.antcolonies.nav.AntPathFinder.find(map, mouth, DriverFace.approach(plan, jobs.get(pile.job)), 3000) == null) {
            fencedIn.remove(ant.getUUID());         // (nobody comes there just now)
        } else if (fencedIn.merge(ant.getUUID(), 1, Integer::sum) >= 3) {
            // others have a way and she has none, again and again: roots fence her in, and she climbs over them when nobody looks
            List<Vec3> eyes = colony.population().viewersInSight(level);
            Vec3 to = Vec3.atBottomCenterOf(mouth);
            if (com.antcolonies.colony.Population.outOfSight(level, ant.getEyePosition(), eyes) && com.antcolonies.colony.Population.outOfSight(level, to.add(0.0, 0.2, 0.0), eyes)) {
                com.antcolonies.savanna.SavannaMod.LOGGER.info("[driver nest] an ant fenced in at {} is set at the hole", ant.blockPosition().toShortString());
                ant.getNavigator().stop();
                ant.moveTo(to.x, to.y, to.z);
                fencedIn.remove(ant.getUUID());
            }
        }
    }

    /** She lifts what she has scooped. How many cubes it is. */
    int lift(ServerLevel level, Pile pile, DriverAntEntity ant) {
        fencedIn.remove(ant.getUUID());
        DriverScoop.Comer hers = pile.comer(ant.getUUID());
        int load = hers == null ? 0 : Math.min(hers.taken, pile.cubes);
        pile.comers.remove(hers);
        pile.cubes -= load;
        show(level, pile);
        if (pile.cubes <= 0 && places.stream().noneMatch(p -> p.job == pile.job && p.half == pile.half)) {
            piles.remove(pile);
            hide(pile);
        }
        if (load > 0) {
            carrying.put(ant.getUUID(), new Load(pile.soil, load, level.getGameTime() + 2 * KEPT));
        }
        changed(level);
        return load;
    }

    void carries(ServerLevel level, DriverAntEntity ant) {
        carrying.computeIfPresent(ant.getUUID(), (id, load) -> new Load(load.soil, load.cubes, level.getGameTime() + 2 * KEPT));
    }

    /** How many cubes of ours she has in her jaws; 0: none that is not on the heap already. */
    int loadOf(DriverAntEntity ant) {
        Load load = carrying.get(ant.getUUID());
        return load == null ? 0 : load.cubes;
    }

    /** She lets go of her load: how many cubes it is. It is in the list once, so no load can come to the heap twice. */
    int takeLoad(DriverAntEntity ant) {
        heading.remove(ant.getUUID());
        Load load = carrying.remove(ant.getUUID());
        return load == null ? 0 : load.cubes;
    }

    /** Loads whose ant has died, or is only a number now: that soil comes to the heap all the same. {@code all}: whoever is not here now. */
    private void askAfterCarriers(ServerLevel level, boolean all) {
        long now = level.getGameTime();
        for (Map.Entry<UUID, Load> e : List.copyOf(carrying.entrySet())) {
            Load load = e.getValue();
            if (load.until >= now && !all) {
                continue;
            }
            boolean hers = level.getEntity(e.getKey()) instanceof DriverAntEntity ant && ant.isAlive() && ant.getCarriedBlock() != null;
            if (hers || load.until < 0 && !all) {
                carrying.put(e.getKey(), new Load(load.soil, load.cubes, now + 2 * KEPT));
            } else {
                carrying.remove(e.getKey());
                heading.remove(e.getKey());
                leaves(level, load.soil, load.cubes);
            }
        }
    }

    /** She has let go of her load, or lost it. */
    void carriesNoMore(DriverAntEntity ant) {
        heading.remove(ant.getUUID());
        carrying.remove(ant.getUUID());
    }

    DriverHeap heap() {
        return heap;
    }

    /** A load is let go over the heap. */
    void pour(ServerLevel level, BlockPos base, Vec3 at, BlockState soil, int cubes) {
        int fell = heap.pour(level, base, at, DriverSoil.loose(soil), cubes, level.random);
        if (fell < cubes) { // (that place was fuller than it looked: the rest rolls on to the next)
            fell += cubes - fell - heap.pourAll(level, base, DriverSoil.loose(soil), cubes - fell, level.random);
        }
        lost += cubes - fell;
        laid += fell;
        changed(level);
    }

    /** Its soil lies as much as it is, and the players see it so. The places of what came to lie just now. */
    private int[] show(ServerLevel level, Pile pile) {
        if (pile.lane == null) {                    // (loaded: as if she stood before it)
            Vec3 stand = pile.at.add(Vec3.directionFromRotation(0, DriverFace.facing(jobs.get(pile.job)).toYRot()).scale(BEHIND));
            pile.lane = lane(pile.job, pile.half, stand, DriverSwipe.back(DriverAntEntity.Build.MEDIUM));
        }
        int[] came = pile.dirt.fit(LyingSoil.Ground.of(level), pile.lane, piles.stream().map(p -> p.dirt).toList(), pile.lying());
        if (pile.shown == null || pile.shown.isRemoved()) {
            pile.shown = SoilPile.put(level, pile.at, pile.soil, 0.0F, 0);
            pile.shownAs = -1;
        }
        pile.shown.setLook(pile.soil);
        if (pile.shownAs != pile.dirt.version()) {
            pile.shownAs = pile.dirt.version();
            pile.shown.lies(pile.dirt);
        }
        pile.shown.stays();
        return came;
    }

    private LyingSoil.Lane lane(int job, int half, Vec3 stand, float back) {
        Job of = jobs.get(job);
        return new LyingSoil.Lane(of.parts().get(0).block(), DriverFace.facing(of), half & 1, stand, back, of.kind() == Kind.RAMP, plan::inQueen);
    }

    private static void hide(Pile pile) {
        if (pile.shown != null) {
            pile.shown.goes();
            pile.shown = null;
        }
    }

    // ---------------------------------------------------------------- what others ask

    void setShown() {
        shown = true;
    }

    boolean isShown() {
        return shown;
    }

    @Nullable
    public DriverPlan plan() {
        return plan;
    }

    /** Whether the first slope and the start of the room are finished: the queen may go in. (What cannot be dug is not waited for.) */
    public boolean roomReady() {
        return ready;
    }

    /** Whether it is so now. Once it was, she lives there, whatever a player or a blast does to it later ({@link #ready}). */
    private boolean roomDone() {
        Set<BlockPos> shut = new HashSet<>();
        for (int i = 0; i < jobs.size(); i++) {
            if (states[i] == State.BLOCKED) {
                shut.add(jobs.get(i).parts().get(0).block());
            }
        }
        boolean room = false;
        for (int i = 0; i < jobs.size() && jobs.get(i).stage() == 0; i++) {
            if (jobs.get(i).kind() != Kind.BITES) {
                if (states[i] == State.OPEN && jobs.get(i).kind() == Kind.ROOM && shut.contains(DriverFace.approach(plan, jobs.get(i)))) {
                    shut.add(jobs.get(i).parts().get(0).block()); // (behind something they cannot dig: it stays as it is)
                    continue;
                }
                if (states[i] == State.OPEN || states[i] == State.UNKNOWN || states[i] == State.BLOCKED && jobs.get(i).kind() == Kind.RAMP) {
                    return false;
                }
                room |= jobs.get(i).kind() == Kind.ROOM && states[i] == State.DONE;
            }
        }
        return room;
    }

    /** The foot of each open slope, two blocks of it: behind the room's side wall, where nobody at the window sees who comes. */
    public List<BlockPos> waysIn(ServerLevel level) {
        List<BlockPos> cells = new ArrayList<>();
        for (int hole = DriverPlan.LEFT; hole <= DriverPlan.RIGHT && roomReady(); hole++) {
            if (holeOpen(hole)) {
                cells.add(plan.ramp(hole, 0));
                cells.add(plan.ramp(hole, 1));
            }
        }
        return cells;
    }

    /** Whether one can walk out by this hole. */
    public boolean holeOpen(int hole) {
        if (plan == null || lookedAt == Long.MIN_VALUE) {
            return false;
        }
        boolean any = false;
        for (int i = 0; i < jobs.size(); i++) {
            Job job = jobs.get(i);
            if (job.kind() == Kind.RAMP && job.high() == plan.outward(hole)) {
                if (states[i] != State.DONE) {
                    return false;
                }
                any = true;
            }
        }
        return any;
    }

    /** From the mouth down to the room's first cell, both included. */
    public List<BlockPos> holeWay(int hole) {
        return plan == null ? List.of() : plan.holeWay(hole);
    }

    /** The room as it is dug now, in the living curtain's coordinates (y 0 to 2). */
    public AABB openRoom() {
        int x0 = 99, x1 = -99, z0 = 99, z1 = -99;
        for (int i = 0; i < jobs.size(); i++) {
            if (jobs.get(i).kind() == Kind.ROOM && states[i] == State.DONE) {
                int[] at = plan.local(jobs.get(i).parts().get(0).block());
                x0 = Math.min(x0, at[0]);
                x1 = Math.max(x1, at[0]);
                z0 = Math.min(z0, at[2]);
                z1 = Math.max(z1, at[2]);
            }
        }
        return x0 > x1 ? new AABB(0, 0, 0, 0, 0, 0) : new AABB(x0, 0, z0 - 0.5, x1 + 1, 2, z1 + 0.5);
    }

    /** Whether there is soil to dig or to carry that this ant could take on. */
    public boolean hasWorkFor(DriverAntEntity ant) {
        if (plan == null || !(ant.level() instanceof ServerLevel level) || !loaded(level)) {
            return false;
        }
        return isWorking(ant.getUUID()) || !openJobs(level).isEmpty() || piles.stream().anyMatch(p -> DriverScoop.unasked(ant, p));
    }

    /** Whether she digs or carries now. */
    public boolean isWorking(UUID ant) {
        return carrying.containsKey(ant) || places.stream().anyMatch(p -> p.digger.equals(ant)) || isComingForAPile(ant);
    }

    /** The nearest place of the nest where one can stand and get out from; before there is any, the ground before the first hole. */
    public Vec3 nearestFloor(Vec3 from) {
        List<BlockPos> floors = new ArrayList<>();
        for (int i = 0; i < jobs.size(); i++) {
            if (states[i] == State.DONE && jobs.get(i).kind() != Kind.BITES) {
                floors.add(jobs.get(i).parts().get(0).block());
            }
        }
        BlockPos best = plan.mouth(plan.firstHole());
        double least = floors.isEmpty() ? 0 : best.distToCenterSqr(from);
        for (BlockPos floor : floors) {
            double d = floor.distToCenterSqr(from);
            if (d < least) {
                least = d;
                best = floor;
            }
        }
        // (over a slope she is set down at half its height)
        BlockPos on = best;
        boolean slope = jobs.stream().anyMatch(j -> j.high() != null && j.parts().get(0).block().equals(on));
        return Vec3.atBottomCenterOf(best).add(0, slope ? 0.5 : 0, 0);
    }

    /** Whoever stands in the nest's ground on no floor, holds no wall and has no work there is set free. */
    private void freeTheCaught(ServerLevel level) {
        AABB about = new AABB(Vec3.atLowerCornerOf(plan.mouth(0)), Vec3.atLowerCornerOf(plan.mouth(1))).inflate(2, 0, 4).setMinY(plan.ground().getY() + DriverPlan.FLOOR - 1)
                .setMaxY(plan.ground().getY() + 2);
        Set<UUID> seen = new HashSet<>();
        com.antcolonies.nav.LevelCellMap map = new com.antcolonies.nav.LevelCellMap(level);
        for (DriverAntEntity ant : level.getEntitiesOfClass(DriverAntEntity.class, about, a -> a.isAlive() && a.curtain() == 0 && !a.isPassenger())) {
            BlockPos cell = ant.blockPosition();
            boolean fine = ant.isClimbing() || isAtWall(ant.getUUID()) || ant.getNavigator().getTunnelPose() != null
                    || new com.antcolonies.nav.Foothold(cell, Direction.DOWN).isValid(map) || map.isSlope(cell);
            if (fine) {
                continue;
            }
            seen.add(ant.getUUID());
            int seconds = caught.merge(ant.getUUID(), 1, Integer::sum);
            if (seconds >= CAUGHT) {
                boolean below = cell.getY() < plan.ground().getY() - 1;
                Vec3 to = below ? nearestFloor(ant.position()) : besideHer(map, cell);
                // (first she walks out of there by herself, if the legs know a way)
                if (to == null || seconds < 2 * CAUGHT && (!ant.getNavigator().isDone() || ant.getNavigator().moveTo(BlockPos.containing(to), 1.0))) {
                    continue;
                }
                com.antcolonies.savanna.SavannaMod.LOGGER.info("[driver nest] an ant was caught at {} and is set on the floor at {}", cell.toShortString(), to);
                ant.getNavigator().stop();
                ant.moveTo(to.x, to.y, to.z);
                freed += below ? 1 : 0;
                seen.remove(ant.getUUID());
            }
        }
        caught.keySet().retainAll(seen);
    }

    /** Her room is ready and something has closed her way to it for a minute: she goes on from the hole's mouth. */
    private void letTheQueenIn(ServerLevel level) {
        com.antcolonies.entity.AbstractAntEntity queen = colony == null || !roomReady() ? null : colony.getQueen(level);
        if (queen == null || queen.position().distanceTo(plan.queenPlace()) < 1.5) {
            shutOutSince = 0;
        } else if (shutOutSince == 0 || queen.position().distanceTo(queenWasAt) > 1.0) { // (she comes on)
            shutOutSince = level.getGameTime();
            queenWasAt = queen.position();
        } else if (level.getGameTime() - shutOutSince > 1200) {
            shutOutSince = 0;
            Vec3 to = Vec3.atBottomCenterOf(plan.mouth(plan.firstHole()));
            com.antcolonies.savanna.SavannaMod.LOGGER.info("[driver nest] the queen found no way from {} and is set at the hole, {}", queen.blockPosition().toShortString(), to);
            queen.getNavigator().stop();
            queen.moveTo(to.x, to.y, to.z);
        }
    }

    /** The nearest cell round this one where one can stand, null if there is none. */
    @Nullable
    private static Vec3 besideHer(com.antcolonies.nav.LevelCellMap map, BlockPos cell) {
        for (BlockPos by : BlockPos.withinManhattan(cell, 2, 2, 2)) {
            if (new com.antcolonies.nav.Foothold(by.immutable(), Direction.DOWN).isValid(map)) {
                return Vec3.atBottomCenterOf(by);
            }
        }
        return null;
    }

    /** The height of its higher mouth: on a hillside a slope begins over the ground at the tree. */
    int highest() {
        return Math.max(plan.ground().getY(), Math.max(plan.mouth(DriverPlan.LEFT).getY(), plan.mouth(DriverPlan.RIGHT).getY()));
    }

    /** The slope she can step out onto from the half dug piece she stands in with no work there; null if she is in none. */
    @Nullable
    BlockPos wayOutOf(ServerLevel level, DriverAntEntity ant) {
        BlockPos at = ant.blockPosition();
        if (plan == null || at.getY() > highest() || isAtWall(ant.getUUID())) {
            return null;
        }
        for (int i = 0; i < jobs.size(); i++) {
            Job job = jobs.get(i);
            if (states[i] == State.OPEN && job.kind() != Kind.BITES && job.parts().stream().anyMatch(p -> p.block().equals(at))) {
                BlockPos out = DriverFace.approach(plan, job);
                return level.getBlockState(out).getBlock() instanceof com.antcolonies.nav.Slope ? out : null;
            }
        }
        return null;
    }

    private boolean isAtWall(UUID ant) {
        return places.stream().anyMatch(p -> p.digger.equals(ant)) || isComingForAPile(ant);
    }

    /** Finishes the jobs that are open now, for {@code /antcolonies driver hurry}. How many. */
    public int hurry(ServerLevel level) {
        if (plan == null) {
            return 0;
        }
        look(level);
        List<Integer> open = openJobs(level);
        for (int i : open) {
            BlockState soil = soilOf(level, jobs.get(i));
            takeGlassOut(level, jobs.get(i));
            int cubes = DriverSoil.finish(level, jobs.get(i));
            dug += cubes;
            laid += cubes - heap.pourAll(level, plan.mouth(plan.firstHole()), soil, cubes, level.random);
            places.removeIf(p -> p.job == i);
        }
        look(level);
        tellNest(level);
        changed(level);
        return open.size();
    }

    /** How the digging stands, in words. */
    public String describe(ServerLevel level) {
        if (plan == null) {
            return "no nest yet";
        }
        look(level);
        int stage = stage(), todo = 0, blocked = 0, done = 0;
        for (int i = 0; i < jobs.size(); i++) {
            if (jobs.get(i).stage() <= stage) {
                todo += states[i] == State.OPEN ? 1 : 0;
                blocked += states[i] == State.BLOCKED ? 1 : 0;
                done += states[i] == State.DONE ? 1 : 0;
            }
        }
        return "stage " + (stage + 1) + " of 4: " + done + " pieces dug, " + todo + " to dig" + (blocked > 0 ? ", " + blocked + " blocked by something they cannot dig" : "")
                + "; " + places.size() + " dig, " + piles.stream().mapToInt(p -> p.comers.size()).sum() + " come for a load, " + carrying.size() + " carry, " + helped + " came when called, " + piles.stream().mapToInt(p -> p.cubes).sum() + " cubes loose; dug " + dug + " cubes, on the heap " + laid
                + (roomReady() ? "; the room is ready" : "");
    }

    /** One digger, one carrier and one who scoops, for a camera to follow: those who are at work now. */
    public List<UUID> atWork() {
        List<UUID> all = new ArrayList<>();
        all.add(places.stream().filter(p -> p.side >= 0).map(p -> p.digger).findFirst().orElse(null)); // (she has struck already)
        all.add(carrying.entrySet().stream().max(java.util.Comparator.comparingLong(e -> e.getValue().until)).map(Map.Entry::getKey).orElse(null)); // (who loaded last has the longest way before her)
        all.add(piles.stream().flatMap(p -> p.comers.stream()).filter(c -> c.stand != null).map(c -> c.ant).findFirst().orElse(null));
        return all;
    }

    /** For the tests: cubes dug, on piles, laid on the heap, and lost. */
    public int[] soilCount() {
        return new int[] {dug, piles.stream().mapToInt(p -> p.cubes).sum(), laid, lost};
    }

    public int freed() {
        return freed;
    }

    /** How many pieces they still have to dig now. */
    public int toDig(ServerLevel level) {
        look(level);
        int left = 0;
        for (int i = 0; i < jobs.size() && jobs.get(i).stage() <= stage(); i++) {
            left += states[i] == State.OPEN || states[i] == State.BLOCKED && jobs.get(i).parts().stream().anyMatch(p -> behindGlass.containsKey(p.block())) ? 1 : 0;
        }
        return left;
    }

    // ---------------------------------------------------------------- the window

    /** The soil a window's glass stands in for. */
    Map<BlockPos, BlockState> behindGlass() {
        return behindGlass;
    }

    /** Before a column behind glass is dug its soil is put back, so that there is something to dig. */
    private boolean takeGlassOut(ServerLevel level, Job job) {
        boolean any = false;
        List<Part> all = new ArrayList<>(job.parts());
        all.addAll(job.edges());
        for (Part part : all) {
            BlockState soil = behindGlass.remove(part.block());
            if (soil != null && level.getBlockState(part.block()).is(CurtainBlocks.CLEAR_GLASS.get())) {
                level.setBlock(part.block(), soil, net.minecraft.world.level.block.Block.UPDATE_ALL);
                any = true;
            }
        }
        return any;
    }

    /** Every column of the front row that is not dug yet, as glass; the soil is kept. */
    void glaze(ServerLevel level) {
        for (Job job : jobs) {
            for (Part part : job.parts()) {
                BlockState soil = level.getBlockState(part.block());
                if (job.kind() == Kind.ROOM && plan.local(part.block())[2] == DriverPlan.Z1 && DriverSite.isSoil(soil) && CutSoils.remaining(level, part.block()) == CubeMask.FULL) {
                    behindGlass.put(part.block(), soil);
                    level.setBlock(part.block(), CurtainBlocks.CLEAR_GLASS.get().defaultBlockState(), net.minecraft.world.level.block.Block.UPDATE_CLIENTS);
                }
            }
        }
        changed(level);
    }

    // ---------------------------------------------------------------- saving

    /** Tests: something in every number that is saved. */
    public void fillForTests(ServerLevel level) {
        plan = new DriverPlan(new BlockPos(5, 60, 3), Direction.EAST, 7L, true, 4, 5, new BlockPos(7, 60, 3));
        jobs = plan.jobs();
        states = new State[jobs.size()];
        java.util.Arrays.fill(states, State.UNKNOWN);
        heap = new DriverHeap(plan, List.of(new BlockPos(9, 60, 3)));
        piles.add(new Pile(1, 1, new Vec3(5.5, 57.0, 3.5), 9, Blocks.DIRT.defaultBlockState()));
        behindGlass.put(new BlockPos(5, 57, 4), Blocks.DIRT.defaultBlockState());
        carrying.put(new UUID(1, 2), new Load(Blocks.DIRT.defaultBlockState(), 5, 100));
        dug = 35;
        laid = 21;
        cut = 2;
        shown = true;
    }

    public void save(CompoundTag tag) {
        if (plan == null) {
            return;
        }
        CompoundTag home = new CompoundTag();
        home.put("Plan", plan.save());
        home.putLongArray("Heap", heap.bases().stream().mapToLong(BlockPos::asLong).toArray());
        home.putBoolean("Away", wasAway);
        home.putBoolean("Ready", ready);
        home.putInt("Stage", cut);
        home.putBoolean("Shown", shown);
        home.putInt("Dug", dug);
        home.putInt("Laid", laid);
        home.putInt("Lost", lost);
        ListTag list = new ListTag();
        for (Pile pile : piles) {
            CompoundTag t = new CompoundTag();
            t.putInt("Job", pile.job);
            t.putInt("Half", pile.half);
            t.putDouble("X", pile.at.x);
            t.putDouble("Y", pile.at.y);
            t.putDouble("Z", pile.at.z);
            t.putInt("Cubes", pile.cubes);
            t.put("Soil", NbtUtils.writeBlockState(pile.soil));
            pile.dirt.save(t);
            list.add(t);
        }
        home.put("Piles", list);
        // (saved in the middle of a swipe: once loaded it is brought to its end, {@link #settles})
        home.putIntArray("Unsettled", places.stream().filter(p -> p.unsettled).mapToInt(p -> p.job * 2 + p.half).toArray());
        ListTag loads = new ListTag();
        carrying.forEach((ant, load) -> {
            CompoundTag t = new CompoundTag();
            t.putUUID("Ant", ant);
            t.putInt("Cubes", load.cubes);
            t.put("Soil", NbtUtils.writeBlockState(load.soil));
            loads.add(t);
        });
        home.put("Loads", loads);
        ListTag glass = new ListTag();
        behindGlass.forEach((pos, soil) -> {
            CompoundTag t = new CompoundTag();
            t.putLong("At", pos.asLong());
            t.put("Soil", NbtUtils.writeBlockState(soil));
            glass.add(t);
        });
        home.put("Glass", glass);
        tag.put("DriverHome", home);
    }

    /** Never throws: what cannot be read is left out. */
    public void load(CompoundTag tag) {
        CompoundTag home = tag.getCompound("DriverHome");
        plan = DriverPlan.load(home.getCompound("Plan")).orElse(null);
        if (plan == null) {
            return;
        }
        jobs = plan.jobs();
        states = new State[jobs.size()];
        java.util.Arrays.fill(states, State.UNKNOWN);
        List<BlockPos> bases = new ArrayList<>();
        for (long at : home.getLongArray("Heap")) {
            bases.add(BlockPos.of(at));
        }
        heap = new DriverHeap(plan, bases);
        wasAway = home.getBoolean("Away");
        ready = home.getBoolean("Ready");
        cut = home.getInt("Stage");
        shown = home.getBoolean("Shown");
        dug = home.getInt("Dug");
        laid = home.getInt("Laid");
        lost = home.getInt("Lost");
        piles.clear();
        for (Tag t : home.getList("Piles", Tag.TAG_COMPOUND)) {
            CompoundTag p = (CompoundTag) t;
            if (p.getInt("Job") >= 0 && p.getInt("Job") < jobs.size() && p.getInt("Cubes") > 0) {
                piles.add(new Pile(p.getInt("Job"), p.getInt("Half") & 3, new Vec3(p.getDouble("X"), p.getDouble("Y"), p.getDouble("Z")), p.getInt("Cubes"),
                        DriverSoil.loose(NbtUtils.readBlockState(BuiltInRegistries.BLOCK.asLookup(), p.getCompound("Soil")))));
                piles.get(piles.size() - 1).dirt.load(p);
            }
        }
        places.clear();
        for (int at : home.getIntArray("Unsettled")) {
            if (at >= 0 && at / 2 < jobs.size()) {
                Place place = new Place(at / 2, at % 2, new UUID(0, 0), 0);
                place.unsettled = true;
                places.add(place);
            }
        }
        carrying.clear();
        for (Tag t : home.getList("Loads", Tag.TAG_COMPOUND)) {
            CompoundTag l = (CompoundTag) t;
            if (l.hasUUID("Ant") && l.getInt("Cubes") > 0) {
                carrying.put(l.getUUID("Ant"), new Load(DriverSoil.loose(NbtUtils.readBlockState(BuiltInRegistries.BLOCK.asLookup(), l.getCompound("Soil"))), l.getInt("Cubes"), -1));
            }
        }
        behindGlass.clear();
        for (Tag t : home.getList("Glass", Tag.TAG_COMPOUND)) {
            CompoundTag g = (CompoundTag) t;
            behindGlass.put(BlockPos.of(g.getLong("At")), NbtUtils.readBlockState(BuiltInRegistries.BLOCK.asLookup(), g.getCompound("Soil")));
        }
    }
}
