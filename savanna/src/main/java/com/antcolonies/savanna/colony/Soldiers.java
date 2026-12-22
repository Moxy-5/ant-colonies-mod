package com.antcolonies.savanna.colony;

import com.antcolonies.colony.LandReady;
import com.antcolonies.colony.Caste;
import com.antcolonies.colony.Brood;
import com.antcolonies.savanna.entity.TermiteWorkerEntity;
import com.antcolonies.colony.Colony;
import com.antcolonies.colony.ColonyHooks;
import com.antcolonies.colony.ForagingHoles;
import com.antcolonies.colony.ForagingTrails;
import com.antcolonies.colony.Nest;
import com.antcolonies.colony.NestPlan;
import com.antcolonies.colony.Population;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import org.jetbrains.annotations.Nullable;

import com.antcolonies.entity.AntLarvaEntity;
import com.antcolonies.savanna.entity.TermiteSoldierEntity;
import com.antcolonies.savanna.entity.TermiteSoldierEntity.Rank;
import com.antcolonies.species.SpeciesProfile;

import com.antcolonies.savanna.species.SavannaNumbers;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

/**
 * The colony's soldiers (species with {@code soldiers} in their profile: termites). How many it wants (about 1 in 10
 * of its termites, 3 minors to a major), which nymphs grow into soldiers instead of workers ("on demand": when the
 * colony has fewer than it wants), and where they keep watch (see {@link #posts}): the majors inside the nest, the
 * minors outside at foraging time (beside the ways out and along the foragers' trails) and inside otherwise. When the
 * foraging is over the minors stay out until the workers are in, then go in last ({@link #minorsOut}).
 * <p>
 * The termite alarm rework, step 2 (2026-11-12): a post is the middle of a soldier's <b>beat</b>, a short stretch it
 * walks up and down ({@code WalkBeatGoal}; no soldier stands still on guard), and the soldiers go where the workers
 * are: by day the feeding places the workers eat at under cover ({@link FeedingSpots#byDayPlaces}) each get a minor
 * first, a major once the heart of the nest is held, then a second minor ({@link Kind#FEEDING}).
 */
public class Soldiers {
    /**
     * A soldier's beat: {@code cell} is its middle (the soldier walks a few blocks round it, see {@link #beatReach}),
     * {@code facing} a block the way trouble would come from (it mostly looks that way when it pauses).
     */
    public record Post(BlockPos cell, BlockPos facing, Kind kind) {
    }

    /**
     * Where a beat is: inside the nest, in a feeding place fed at by day under cover, outside beside a way out, or
     * outside along a foragers' trail.
     */
    public enum Kind {
        INSIDE, FEEDING, WAY_OUT, TRAIL
    }

    /** How far (blocks) from its beat's middle a soldier walks: a few steps under cover, a step or two in the open. */
    public static int beatReach(Kind kind) {
        return kind == Kind.INSIDE || kind == Kind.FEEDING ? 2 : 1;
    }

    /** How often (ticks) the beats at the feeding places are worked out again. */
    private static final int FEEDING_TICKS = 100;

    /** How often (ticks) the posts outside are worked out again (the trails change as the foragers move on). */
    private static final int OUTSIDE_TICKS = 20;

    private final Colony colony;
    /** Post cell -> the soldier holding it. Not saved: after a reload the soldiers simply take their posts again. */
    private final Map<BlockPos, UUID> held = new HashMap<>();
    /** The minors' posts outside, and when they were worked out. */
    private List<Post> outsidePosts = List.of();
    private long outsideAt = Long.MIN_VALUE;
    /** The beats at the by-day feeding places: a first minor's, a major's and a second minor's per place; and when worked out. */
    private List<List<Post>> feedingPosts = List.of(List.of(), List.of(), List.of());
    private long feedingAt = Long.MIN_VALUE;
    /** Whether the minors went out this foraging time and have not been called in yet. Not saved. */
    private boolean escorting;
    /** When the foraging time was seen to be over (from then on the minors wait for the workers). */
    private long foragingEndedAt = Colony.NOT_SET;

    Soldiers(Colony colony) {
        this.colony = colony;
    }

    /** The soldier numbers of this colony's species, or null if it has no soldiers. */
    @Nullable
    public SavannaNumbers.SoldierNumbers numbers() {
        return colony.profile().section(SavannaNumbers.SOLDIERS).orElse(null);
    }

    /** How many soldiers of this kind the colony has. */
    public int count(Rank rank) {
        return colony.getCount(rank.caste());
    }

    /** How many soldiers of this kind the colony wants now (from how many workers it has; none for a species without soldiers). */
    public int wanted(Level level, Rank rank) {
        SavannaNumbers.SoldierNumbers numbers = numbers();
        if (numbers == null) {
            return 0;
        }
        if (Phase7Trial.active(colony) || level instanceof ServerLevel server && FoodCycle.flightGuards(server, colony)) {
            var target = Phase7SoldierDemand.targets(colony.getCount(Caste.WORKER));
            return rank == Rank.MINOR ? target.minor() : target.major();
        }
        if (FoodCycle.active(colony)) {
            // The earlier first-soldier experiment only replaces one minor. No new major allocation.
            return rank == Rank.MINOR && level instanceof ServerLevel server
                    && FoodCycle.gardenCanSupportRecruitment(colony, server) && bothForms(server) ? 1 : 0;
        }
        int workers = colony.getCount(Caste.WORKER);
        return rank == Rank.MINOR ? numbers.wantedMinors(workers) : numbers.wantedMajors(workers);
    }

    /** Read-only Phase 7 demand and body sample; no allocation, post registration, or body spawn. */
    @Nullable
    public Phase7SoldierDemand phase7Demand(ServerLevel level) {
        return Phase7Trial.active(colony) ? samplePhase7Demand(level, true) : null;
    }

    private Phase7SoldierDemand samplePhase7Demand(ServerLevel level, boolean includeBodies) {
        int committedMinor = 0;
        int committedMajor = 0;
        // A frozen live representation is a tombstone/waiting copy, not another commitment.
        for (AntLarvaEntity larva : colony.brood().getLarvae(level)) {
            if (colony.away().isFrozen(larva.getUUID())) continue;
            String caste = larva.getGrowsInto(colony);
            if (Rank.MINOR.caste().equals(caste)) committedMinor++;
            if (Rank.MAJOR.caste().equals(caste)) committedMajor++;
        }
        // Carried brood are eggs whose role hasn't been allocated. Folded records already moved into "inside".
        committedMinor += colony.brood().insideGrowingInto(Rank.MINOR.caste()) + colony.away().waitingYoung(Rank.MINOR.caste());
        committedMajor += colony.brood().insideGrowingInto(Rank.MAJOR.caste()) + colony.away().waitingYoung(Rank.MAJOR.caste());
        boolean foodCycle = FoodCycle.active(colony);
        return Phase7SoldierDemand.evaluate(colony.getCount(Caste.WORKER),
                new Phase7SoldierDemand.Ranks(count(Rank.MINOR), count(Rank.MAJOR)),
                new Phase7SoldierDemand.Ranks(committedMinor, committedMajor),
                bothForms(level), foodCycle && FoodCycle.hasAcceptedHarvestBroodMeal(colony),
                foodCycle ? colony.nurseFood().counted(level) : 0,
                includeBodies ? phase7Bodies(level) : Phase7SoldierDemand.BodyUsage.NOT_SAMPLED);
    }

    private Phase7SoldierDemand.BodyUsage phase7Bodies(ServerLevel level) {
        int workers = 0;
        int minor = 0;
        int major = 0;
        for (var mob : colony.population().realMembers(level)) {
            if (Caste.WORKER.equals(mob.nestCaste())) workers++;
            if (Rank.MINOR.caste().equals(mob.nestCaste())) minor++;
            if (Rank.MAJOR.caste().equals(mob.nestCaste())) major++;
        }
        int travellingWorkers = 0;
        int travellingMinor = 0;
        int travellingMajor = 0;
        for (var away : colony.hooks().all(ColonyHooks.HIDDEN_AWAY)) {
            travellingWorkers += away.travelling(Caste.WORKER);
            travellingMinor += away.travelling(Rank.MINOR.caste());
            travellingMajor += away.travelling(Rank.MAJOR.caste());
        }
        return new Phase7SoldierDemand.BodyUsage(workers, new Phase7SoldierDemand.Ranks(minor, major),
                travellingWorkers, new Phase7SoldierDemand.Ranks(travellingMinor, travellingMajor));
    }

    Colony colony() { return colony; }

    boolean firstSoldierTrial() {
        return FoodCycle.active(colony);
    }

    boolean strictTrialBodyCap() {
        return Phase7Trial.active(colony) || FoodCycle.hasGuardPath(colony);
    }

    Brood.WorkerPath trialSoldierPath(String caste) {
        return (Phase7Trial.active(colony) || FoodCycle.hasGuardPath(colony)) && Rank.MAJOR.caste().equals(caste)
                ? Brood.WorkerPath.FEMALE_MAJOR_SOLDIER : Brood.WorkerPath.FEMALE_MINOR_SOLDIER;
    }

    /** Set sex at laying, not by arrival order. Repeat F M F M F; no mutable extra clock. */
    @Nullable
    Brood.WorkerPath streamEggPath(int ordinal) {
        if (!FoodCycle.active(colony)) return null;
        int slot = Math.floorMod(ordinal - 1, 5);
        return slot == 1 || slot == 3 ? Brood.WorkerPath.MALE_SECOND : Brood.WorkerPath.FEMALE_OPEN;
    }

    private boolean bothForms(ServerLevel level) {
        var pop = colony.population();
        boolean major = pop.secondWorkersInside() > 0 || colony.away().waitingWorker(true);
        boolean minor = pop.inside(Caste.WORKER) > pop.secondWorkersInside() || colony.away().waitingWorker(false);
        if (major && minor) return true;
        var area = colony.nestArea().minmax(new AABB(colony.getCenter()).inflate(colony.foragingRadius() + 16, 16, colony.foragingRadius() + 16));
        for (var worker : level.getEntitiesOfClass(TermiteWorkerEntity.class, area, w -> w.isAlive()
                && colony.getId().equals(w.getColonyId()) && !colony.away().isFrozen(w.getUUID()))) {
            if (worker.secondWorkerForm()) major = true;
            else minor = true;
            if (major && minor) return true;
        }
        return false;
    }

    /** The nymphs that are growing into soldiers of this kind (the real ones and the numbers). */
    public int nymphsToBe(Level level, Rank rank) {
        int count = 0;
        for (AntLarvaEntity nymph : colony.brood().getLarvae(level)) {
            if (rank.caste().equals(nymph.getGrowsInto(colony))) {
                count++;
            }
        }
        return count + colony.brood().insideGrowingInto(rank.caste())
                + (FoodCycle.active(colony) ? colony.away().waitingYoung(rank.caste()) : 0);
    }

    /**
     * What a new nymph grows into: a soldier of the kind the colony is short of (soldiers and nymphs already growing
     * into them both count; minors first, they are the first line), or null for a worker.
     */
    @Nullable
    public Rank rankForNewNymph(Level level) {
        if (Phase7Trial.active(colony) || FoodCycle.hasGuardPath(colony)) {
            if (!(level instanceof ServerLevel server)
                    || !Phase7Trial.active(colony) && !FoodCycle.flightGuards(server, colony)) return null;
            // One allocation decision per female hatch. No body accounting, capacity conversion,
            // or reservation besides the resulting commitment. The next sibling observes it.
            var eligible = samplePhase7Demand(server, false).eligible();
            if (eligible.minor() > 0) return Rank.MINOR;
            return eligible.major() > 0 ? Rank.MAJOR : null;
        }
        for (Rank rank : Rank.values()) {
            if (count(rank) + nymphsToBe(level, rank) < wanted(level, rank)) {
                return rank;
            }
        }
        return null;
    }

    /** How many pieces of food a nymph growing into this (null: a worker) eats before it grows up. */
    public int mealFor(@Nullable Rank rank) {
        SavannaNumbers.SoldierNumbers numbers = numbers();
        if (rank == null || numbers == null) {
            return colony.profile().brood().larvaMeal();
        }
        return rank == Rank.MINOR ? numbers.minorMeal() : numbers.majorMeal();
    }

    /**
     * For {@code /antcolonies population}: as many soldiers added to the numbers as {@code workers} want, and the words
     * for it (", 2 minor soldiers, 1 major soldiers"); nothing without the profile's soldier numbers.
     */
    public String addFor(int workers, long now) {
        SavannaNumbers.SoldierNumbers numbers = numbers();
        if (numbers == null) {
            return "";
        }
        if (FoodCycle.active(colony)) return ""; // never skip the trial's nursery via a population command
        StringBuilder soldiers = new StringBuilder();
        for (Rank rank : Rank.values()) {
            int want = rank == Rank.MINOR ? numbers.wantedMinors(workers) : numbers.wantedMajors(workers);
            int more = Math.max(0, want - colony.getCount(rank.caste()));
            colony.population().addNewMembers(rank.caste(), now, more);
            soldiers.append(", ").append(more).append(" ").append(rank == Rank.MINOR ? "minor" : "major").append(" soldiers");
        }
        return soldiers.toString();
    }

    /**
     * This colony's soldiers around the nest and out along its galleries (loaded and alive): the nest's area, or the
     * foraging reach plus 16 if wider (M8 step 3S: a raid's break at a feeding spot 40 or more blocks out is the
     * soldiers' fight too, and the nest's area alone did not reach it).
     */
    public List<TermiteSoldierEntity> getSoldiers(Level level) {
        AABB area = colony.nestArea().minmax(new AABB(colony.getCenter()).inflate(colony.foragingRadius() + 16, 16, colony.foragingRadius() + 16));
        return level.getEntitiesOfClass(TermiteSoldierEntity.class, area,
                soldier -> soldier.isAlive() && colony.getId().equals(soldier.getColonyId()));
    }

    // --- guard posts --------------------------------------------------------------------------------------------

    /**
     * Where soldiers of this kind stand guard, most important first; only posts that are dug out, with a floor to stand
     * on, count. Majors (who guard the heart of the nest, like real Macrotermes majors): the royal chamber's doorway (the
     * end of its tunnel, facing back along it), the way in from the shaft (the start of that tunnel, facing the shaft;
     * not the shaft's foot itself, which the workers later dig on down to their galleries), and each garden room's
     * doorway (facing the room it opens into). Minors: while they are out ({@link #minorsOut}) the posts outside first
     * ({@link #outsidePosts}), then the ones inside; inside, one in each foraging tunnel, one block before its end,
     * facing the end under the hole.
     */
    public List<Post> posts(Level level, Rank rank) {
        List<Post> posts = new ArrayList<>();
        Nest nest = colony.nest();
        if (rank == Rank.MAJOR) {
            NestPlan.Chamber royal = null;
            for (NestPlan.Chamber chamber : nest.getPlannedChambers(level)) {
                if (chamber.kind() == NestPlan.Kind.QUEEN) {
                    royal = chamber;
                }
            }
            BlockPos bottom = nest.getShaftBottom(level);
            if (royal != null && bottom != null && !royal.wayIn().isEmpty()) {
                List<BlockPos> wayIn = royal.wayIn();
                BlockPos door = royal.tunnelEnd();
                add(level, posts, door, wayIn.size() >= 2 ? wayIn.get(wayIn.size() - 2) : bottom);
                if (wayIn.size() >= 2) {
                    add(level, posts, wayIn.get(0), bottom);
                }
            }
            // The heart held, one major goes out to the first feeding place (the user's ask: majors where the workers
            // are too); further feeding places only after the garden doorways.
            List<Post> feeding = feedingPosts(level).get(1);
            if (!feeding.isEmpty()) {
                posts.add(feeding.get(0));
            }
            for (NestPlan.Chamber garden : nest.getGardens(level)) {
                BlockPos door = garden.cells().get(0);
                BlockPos out = door.offset(Integer.signum(door.getX() - garden.center().getX()), 0,
                        Integer.signum(door.getZ() - garden.center().getZ()));
                add(level, posts, door, out);
            }
            posts.addAll(feeding.subList(Math.min(1, feeding.size()), feeding.size()));
        } else {
            if (minorsOut(level)) {
                posts.addAll(outsidePosts(level));
            }
            // Where the workers feed by day: a minor to each feeding place before the tunnel ends.
            posts.addAll(feedingPosts(level).get(0));
            List<NestPlan.ForagingTunnel> own = nest.ownForagingTunnels(level);
            for (NestPlan.ForagingTunnel tunnel : nest.getForagingTunnels(level)) {
                List<BlockPos> cells = tunnel.tunnel();
                // Holes taking turns (termites underground): the nest's own tunnels are always guarded (its main ways
                // in); out along the arms only the holes in use, not every plugged one.
                ColonyHooks.Underground web = colony.underground();
                if (!own.contains(tunnel) && web != null && !web.isInTurn(tunnel.hole()) && !ForagingHoles.isOpen(level, tunnel.hole())) {
                    continue;
                }
                if (cells.size() >= 2) {
                    add(level, posts, cells.get(cells.size() - 2), tunnel.end());
                }
            }
            posts.addAll(feedingPosts(level).get(2));
        }
        // (a feeding gallery may share a cell with a tunnel's end or a doorway: one beat to a cell)
        Set<BlockPos> seen = new HashSet<>();
        posts.removeIf(post -> !seen.add(post.cell()));
        return posts;
    }

    /**
     * The beats at the colony's by-day feeding places ({@link FeedingSpots#byDayPlaces}: galleries under dead wood and
     * closed mud runways, where the workers eat by day and the raids come), worked out every {@link #FEEDING_TICKS}:
     * three lists, a first minor's beat per place (the middle of its cells), a major's (the nest end) and a second
     * minor's (the far end), each facing the food. Only cells under the colony's cover with a floor count; a place
     * with fewer such cells has fewer beats (a cell is one soldier's).
     */
    private List<List<Post>> feedingPosts(Level level) {
        long now = level.getGameTime();
        if (feedingAt != Long.MIN_VALUE && now - feedingAt < FEEDING_TICKS && now >= feedingAt) {
            return feedingPosts;
        }
        feedingAt = now;
        List<Post> first = new ArrayList<>(), majors = new ArrayList<>(), second = new ArrayList<>();
        if (numbers() != null && level instanceof ServerLevel server) {
            for (FeedingSpots.ByDay place : FeedingSpots.byDayPlaces(server, colony)) {
                List<BlockPos> cells = new ArrayList<>();
                for (BlockPos cell : place.cells()) {
                    if (isBeatCellInside(level, cell)) {
                        cells.add(cell);
                    }
                }
                if (cells.isEmpty()) {
                    continue;
                }
                first.add(new Post(cells.get(cells.size() / 2), place.food(), Kind.FEEDING));
                if (cells.size() >= 2) {
                    majors.add(new Post(cells.get(0), place.food(), Kind.FEEDING));
                }
                if (cells.size() >= 3) {
                    second.add(new Post(cells.get(cells.size() - 1), place.food(), Kind.FEEDING));
                }
            }
        }
        feedingPosts = List.of(List.copyOf(first), List.copyOf(majors), List.copyOf(second));
        return feedingPosts;
    }

    /** Whether a soldier may walk its beat through this cell under cover: loaded, open, with a floor, inside the colony's nest or galleries. */
    public boolean isBeatCellInside(Level level, BlockPos cell) {
        if (!LandReady.at(level, cell)) {
            return false;
        }
        BlockPos floor = cell.below();
        return Nest.isDugOut(level, cell) && level.getBlockState(floor).isFaceSturdy(level, floor, Direction.UP)
                && colony.nest().isInside(level, cell);
    }

    /** Whether a soldier on a beat of this kind may walk through this cell. */
    public boolean isBeatCell(Level level, Kind kind, BlockPos cell) {
        return kind == Kind.INSIDE || kind == Kind.FEEDING ? isBeatCellInside(level, cell) : isGuardSpotOutside(level, cell);
    }

    /** The beat this soldier holds now, or null (for tests and the colony list). */
    @Nullable
    public Post beatOf(Level level, TermiteSoldierEntity soldier) {
        Post bySeal = sealBeat(soldier.getUUID());
        if (bySeal != null) {
            return bySeal;
        }
        for (Post post : posts(level, soldier.getRank())) {
            if (soldier.getUUID().equals(held.get(post.cell()))) {
                return post;
            }
        }
        return null;
    }

    private static void add(Level level, List<Post> posts, BlockPos cell, BlockPos facing) {
        BlockPos floor = cell.below();
        if (Nest.isDugOut(level, cell) && level.getBlockState(floor).isFaceSturdy(level, floor, Direction.UP)) {
            posts.add(new Post(cell, facing, Kind.INSIDE));
        }
    }

    // --- the minors outside -------------------------------------------------------------------------------------

    /**
     * Whether the minors are out now: at foraging time (termites: at night and in the rain), and after it for as long
     * as workers are still outside (at most the profile's {@code escort_home_ticks}): the minors go in last, behind the
     * workers.
     */
    public boolean minorsOut(Level level) {
        SavannaNumbers.SoldierNumbers numbers = numbers();
        if (numbers == null) {
            return false;
        }
        if (colony.isForagingTime(level)) {
            escorting = true;
            foragingEndedAt = Colony.NOT_SET;
            return true;
        }
        if (!escorting) {
            return false;
        }
        long now = level.getGameTime();
        if (foragingEndedAt == Colony.NOT_SET || foragingEndedAt > now) {
            foragingEndedAt = now;
        }
        if (now - foragingEndedAt >= numbers.escortHomeTicks() || colony.trails().workersOutside(level) == 0) {
            escorting = false;
        }
        return escorting;
    }

    /**
     * The minors' posts outside (worked out once a second), most important first. For every way out that is open
     * (foraging holes and the open entrance, see {@link ForagingHoles#waysOut}), the one with the busiest trail first
     * (see {@link ForagingTrails#trails}): a post on the ground right beside it, facing out from the nest, then the
     * sentry line along its trail ({@link SentryLine}: one every {@code sentry_spacing} blocks on alternate sides, facing
     * away from the trail). Ways out no forager has used lately come last and have no line. A post must be on solid
     * ground (not leaves), in the open, outside the nest and the mound and not in a cell the mound is to grow into.
     */
    public List<Post> outsidePosts(Level level) {
        long now = level.getGameTime();
        if (outsideAt != Long.MIN_VALUE && now - outsideAt < OUTSIDE_TICKS && now >= outsideAt) {
            return outsidePosts;
        }
        outsideAt = now;
        SavannaNumbers.SoldierNumbers numbers = numbers();
        List<ForagingHoles.WayOut> ways = colony.foragingHoles().waysOut(level);
        if (numbers == null || ways.isEmpty()) {
            outsidePosts = List.of();
            return outsidePosts;
        }
        List<ForagingTrails.Trail> trails = colony.trails().trails(level);
        List<ForagingHoles.WayOut> ordered = new ArrayList<>();
        for (ForagingTrails.Trail trail : trails) {
            ways.stream().filter(way -> way.mouth().equals(trail.exit())).findFirst().ifPresent(ordered::add);
        }
        for (ForagingHoles.WayOut way : ways) {
            if (!ordered.contains(way)) {
                ordered.add(way);
            }
        }
        List<Post> posts = new ArrayList<>();
        Set<BlockPos> taken = new HashSet<>();
        for (ForagingHoles.WayOut way : ordered) {
            BlockPos mouth = way.mouth();
            ForagingTrails.Trail trail = trails.stream().filter(t -> t.exit().equals(mouth)).findFirst().orElse(null);
            Direction out = way.outward() != null ? way.outward()
                    : trail != null ? towards(trail.patch().getX() - mouth.getX(), trail.patch().getZ() - mouth.getZ()) : Direction.NORTH;
            for (Direction side : List.of(out, out.getClockWise(), out.getCounterClockWise(), out.getOpposite())) {
                BlockPos beside = mouth.relative(side);
                BlockPos cell = groundNear(level, beside.getX(), beside.getZ(), mouth.getY(), taken);
                if (cell != null) {
                    posts.add(new Post(cell, cell.relative(out, 3), Kind.WAY_OUT));
                    taken.add(cell);
                    break;
                }
            }
            if (trail == null) {
                continue;
            }
            int y = mouth.getY();
            for (SentryLine.Spot spot : SentryLine.along(mouth.getX(), mouth.getZ(), trail.patch().getX(), trail.patch().getZ(),
                    numbers.sentrySpacing())) {
                BlockPos cell = groundNear(level, spot.x(), spot.z(), y, taken);
                if (cell != null) {
                    posts.add(new Post(cell, new BlockPos(spot.faceX(), cell.getY(), spot.faceZ()), Kind.TRAIL));
                    taken.add(cell);
                    y = cell.getY();
                }
            }
        }
        outsidePosts = List.copyOf(posts);
        return outsidePosts;
    }

    /** The horizontal direction nearest to (dx, dz). */
    private static Direction towards(int dx, int dz) {
        if (Math.abs(dx) >= Math.abs(dz)) {
            return dx >= 0 ? Direction.EAST : Direction.WEST;
        }
        return dz >= 0 ? Direction.SOUTH : Direction.NORTH;
    }

    /** A cell in this column, within 3 blocks up or down of {@code y} (nearest first), where a minor can stand guard outside; null if none. */
    @Nullable
    private BlockPos groundNear(Level level, int x, int z, int y, Set<BlockPos> taken) {
        for (int dy : new int[] {0, 1, -1, 2, -2, 3, -3}) {
            BlockPos cell = new BlockPos(x, y + dy, z);
            if (!taken.contains(cell) && isGuardSpotOutside(level, cell)) {
                return cell;
            }
        }
        return null;
    }

    /**
     * Whether a minor can stand guard here outside: an open cell (no fluid) on solid ground that isn't leaves, outside
     * the nest and the mound, not a foraging hole, and not where the mound is to grow.
     */
    public boolean isGuardSpotOutside(Level level, BlockPos cell) {
        if (!LandReady.at(level, cell)) {
            return false;
        }
        BlockState state = level.getBlockState(cell);
        BlockPos floor = cell.below();
        BlockState below = level.getBlockState(floor);
        if (!state.getCollisionShape(level, cell).isEmpty() || !state.getFluidState().isEmpty()
                || !below.isFaceSturdy(level, floor, Direction.UP) || below.is(BlockTags.LEAVES)) {
            return false;
        }
        return !colony.nest().isInside(level, cell) && !colony.foragingHoles().isHole(level, cell)
                && !colony.moundParts(level).containsKey(cell);
    }

    // --- holding posts ------------------------------------------------------------------------------------------

    /**
     * The post this soldier should guard, or null if there is none free: the most important one that is free or its
     * own (not in {@code avoid}: posts it found no way to), which it then holds. So a soldier moves up to a more
     * important post when one comes free (a minor waiting inside when a way out opens, a sentry when its trail moves).
     */
    @Nullable
    public Post claimPost(ServerLevel level, TermiteSoldierEntity soldier, Set<BlockPos> avoid) {
        Post bySeal = sealBeat(soldier.getUUID());
        if (bySeal != null) {
            releasePost(soldier.getUUID()); // (it cannot get back to its old beat: another soldier takes that)
            return bySeal;
        }
        pruneHolders(level);
        for (Post post : posts(level, soldier.getRank())) {
            UUID holder = held.get(post.cell());
            if ((holder == null || holder.equals(soldier.getUUID())) && !avoid.contains(post.cell())) {
                releasePost(soldier.getUUID());
                held.put(post.cell(), soldier.getUUID());
                return post;
            }
        }
        releasePost(soldier.getUUID());
        return null;
    }

    /**
     * Whether this soldier still holds this post: it is still a post, its own, and no more important post (not in
     * {@code avoid}) is free.
     */
    public boolean holds(ServerLevel level, TermiteSoldierEntity soldier, Post post, Set<BlockPos> avoid) {
        Post bySeal = sealBeat(soldier.getUUID());
        if (bySeal != null) {
            return post.equals(bySeal); // shut out: its beat is by the seal (let in again, it holds nothing: a new beat)
        }
        if (!soldier.getUUID().equals(held.get(post.cell()))) {
            return false;
        }
        pruneHolders(level);
        for (Post other : posts(level, soldier.getRank())) {
            if (other.equals(post)) {
                return true;
            }
            if (!held.containsKey(other.cell()) && !avoid.contains(other.cell())) {
                return false; // a more important post is free: it moves up to it
            }
        }
        return false;
    }

    /**
     * The alarm rework, step 3 (no statues): a soldier shut out by a raid's seal walks a beat by the seal, looking
     * toward it, till it opens at night ({@link RaidDefence#sealBeat}); null for a soldier not shut out.
     */
    @Nullable
    private Post sealBeat(UUID soldier) {
        BlockPos[] beat = colony.part(SavannaParts.RAID_DEFENCE).map(raid -> raid.sealBeat(soldier)).orElse(null);
        return beat == null ? null : new Post(beat[0], beat[1], Kind.INSIDE);
    }

    /** Frees the posts of soldiers that are gone (dead, unloaded, in another colony). */
    private void pruneHolders(ServerLevel level) {
        held.values().removeIf(id -> !(level.getEntity(id) instanceof TermiteSoldierEntity holder) || !holder.isAlive()
                || !colony.getId().equals(holder.getColonyId()));
    }

    /** The soldier gives its post up (another soldier may take it). */
    public void releasePost(UUID soldier) {
        held.values().removeIf(soldier::equals);
    }

    /**
     * For the colony list: " | soldiers 1 minor (wants 2), 0 major (wants 1), nymphs growing into soldiers 1, posts held 2
     * (1 beside ways out, 1 on trails)" and, while the minors are out, the trails. Empty for a species without soldiers.
     */
    public String describe(Level level) {
        if (numbers() == null) {
            return "";
        }
        int toBe = nymphsToBe(level, Rank.MINOR) + nymphsToBe(level, Rank.MAJOR);
        int holding = 0;
        for (Rank rank : Rank.values()) {
            for (Post post : posts(level, rank)) {
                holding += held.containsKey(post.cell()) ? 1 : 0;
            }
        }
        String line = " | soldiers " + count(Rank.MINOR) + " minor (wants " + wanted(level, Rank.MINOR) + "), " + count(Rank.MAJOR) + " major (wants "
                + wanted(level, Rank.MAJOR) + "), nymphs growing into soldiers " + toBe + ", posts held " + holding;
        if (!minorsOut(level)) {
            return line + ", minors in";
        }
        int byWays = 0;
        int onTrails = 0;
        for (Post post : outsidePosts(level)) {
            if (held.containsKey(post.cell())) {
                if (post.kind() == Kind.WAY_OUT) {
                    byWays++;
                } else {
                    onTrails++;
                }
            }
        }
        return line + " (" + byWays + " beside ways out, " + onTrails + " on trails)"
                + (colony.isForagingTime(level) ? "" : ", waiting for the workers to come in") + colony.trails().describe(level);
    }

    /**
     * How many real soldiers the colony wants now, by rank (see {@link Population#targets}): watched (a player near), as
     * many as there are beats for them, up to a quarter of the real cap; while a foe's or a breach's drumming reaches the
     * nest ({@link Alarm#reachesNest}), every soldier the colony has within that quarter (the alarm rework, step 3: no
     * "tenth" and no waves; the ones coming out hear the drumming like any other soldier and go to it). Not watched,
     * only while a trouble keeps workers in. Returns how many in all.
     */
    int wantReal(ServerLevel level, boolean watched, int cap, Map<String, Integer> wanted) {
        if (numbers() == null) {
            return 0;
        }
        int soldiers = 0;
        Alarm alarm = colony.part(SavannaParts.ALARM).orElse(null);
        boolean trouble = alarm != null && alarm.anyKeptIn(level);
        boolean called = alarm != null && alarm.reachesNest(level);
        int soldierCap = cap / 4;
        Rank[] ranks = Rank.values();
        int[] asked = new int[ranks.length];
        for (int i = 0; i < ranks.length; i++) {
            int count = colony.getCount(ranks[i].caste());
            int posts = called ? count : posts(level, ranks[i]).size();
            // (no more than the colony has, so the workers get the rest of the cap)
            asked[i] = watched || trouble ? Math.min(posts, count) : 0;
        }
        int[] given = shareOut(asked, soldierCap, numbers().minorsPerMajor());
        for (int i = 0; i < ranks.length; i++) {
            wanted.put(ranks[i].caste(), given[i]);
            soldiers += given[i];
        }
        return soldiers;
    }

    /**
     * Review R5-57: the real places shared between the minors (first) and the majors (second) in the colony's own ratio
     * ({@code minors_per_major}, 3 to 1: of 12 places 9 and 3) when they ask for more than there are; what one rank
     * does not need of its share goes to the other. Before, the minors were served first and took all 12 at night and
     * at every alarm, so every real major was sent into the numbers just as it was needed.
     */
    static int[] shareOut(int[] asked, int places, int minorsPerMajor) {
        int minorShare = Math.round(places * minorsPerMajor / (minorsPerMajor + 1.0F));
        int minors = Math.min(asked[0], minorShare);
        int majors = Math.min(asked[1], places - minors);
        minors = Math.min(asked[0], places - majors);
        return new int[] {Math.max(0, minors), Math.max(0, majors)};
    }

    /** For the colony list: the soldiers that are numbers in the nest. */
    String inside(Population population) {
        if (numbers() == null) {
            return "";
        }
        return "; soldiers " + population.inside(Rank.MINOR.caste()) + " minor, " + population.inside(Rank.MAJOR.caste()) + " major";
    }
}
