package com.antcolonies.savanna.animal;

import com.antcolonies.colony.GroundTop;
import com.antcolonies.colony.LandReady;
import com.antcolonies.entity.body.Duets;
import com.antcolonies.gametest.TestIsolation;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import javax.annotation.Nullable;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.Vec3;

/**
 * The rock python's hunt (2026-12-10, {@code docs/plans/python-hunt.md}; every number my pick, fun first, inspired by the
 * real rock python, which lies in wait beside game trails and burrows).
 * <ul>
 * <li><b>The wait.</b> Hungry, from 16:00 it looks for a warthog family's burrow within {@link #FAMILY_REACH} blocks
 * with a young one out that one of its duets fits ({@link #duetFor}: the sizes in the duet's own proportion). It picks a
 * spot on the family's way home (from their leader to the burrow's way in, its own route once it walks home), from
 * {@link #SPOT_FROM} blocks out to {@link #UNSEEN} short of them, where the ground its two bodies cover is flat and open ({@link Duets#fits}): the young's start
 * spot on the line, heading home, and so where it must lie and which way it must face (the duet's stage set on the
 * young, {@link Duets.Stage#onB}). It slithers to a point its body's length behind that place, creeps in straight, and
 * lies out along the grass, its snout to the path. All the while it senses where they are ({@link #senses}): it moves when
 * they would come home another way, and gives up when no young is left outside. It waits till 18:30 at the latest. Where
 * the ground allows it lies right by the way in ({@link #doorSpot}), and it hunts there again from 4:30, for the family
 * coming out at 7:00.</li>
 * <li><b>The strike.</b> A young one of the right size coming within {@link #LURE_REACH} of its start spot is drawn
 * onto it ({@link WarthogEntity#lure}: it walks there and turns its way home, unaware of the still snake) and the duet
 * plays: the young trots across its face, the strike, the coils, the swallow (the young gone at the duet's
 * {@code consume_tick}).</li>
 * <li><b>Full.</b> Swallowed, it lies on with its swollen middle ({@link RockPythonEntity#FULL_PIGLET}), then sleeps its
 * days away in shade ({@link RockPythonMind}: {@link #PIGLET_DAYS} days after a piglet, {@link #TEEN_DAYS} after a
 * teen), basking in the mornings. Hit while it eats, it lets go and flees: the meal is lost unless it was swallowed.</li>
 * </ul>
 * A still python is not seen by warthogs ({@link RockPythonEntity#still}). Its state here (the server only); its hunger is
 * saved.
 */
final class RockPythonHunt {
    /** It is still after this many ticks of lying still (2 s). */
    static final int STILL_FOR = 40;
    /**
     * It senses a family this far off (blocks): by 16:00 most pythons are 70 to 100 blocks from the nearest (new land,
     * 2026-12-21), and it slithers 150 before the family walks home ({@link #inTime} says whether it can be there).
     */
    static final double FAMILY_REACH = 112.0;
    /**
     * The young's start spot lies at least this many blocks out from the burrow's way in along the family's way home, and
     * this many short of them (a warthog sees a moving python within 6).
     */
    static final int SPOT_FROM = 5, UNSEEN = 7;
    /**
     * And on the way or this much aside of it (blocks), the whole way looked along for one near it first: they never walk
     * quite the line it senses, and by a spot 2.5 aside the young passed 3.1 off (2026-12-21).
     */
    static final double[][] SPOT_ASIDE = {{0.0, 1.25, -1.25}, {2.5, -2.5}};
    /** A way home passing within this of its spot (blocks) still is by it. */
    static final double BY_SPOT = 3.0;
    /** On its way or in wait it senses its prey anew this often (ticks: half a minute). */
    static final int SENSE_EVERY = 600;
    /** Its own way is this much longer than the straight line, and it wants to lie there this long before they come (seconds; longer in the morning, when it is coiled up first). */
    static final double WINDING = 1.3, SETTLE = 5.0, SETTLE_MORNING = 12.0;
    /** A young one this near its start spot (blocks) is drawn onto it. */
    static final double LURE_REACH = 4.0;
    /** It waits till this time (the day clock's: 18:30), and plans from its evening (16:00). */
    static final long WAIT_UNTIL = 12500L;
    /** Its second hunt of the day: from 4:30, to lie by the burrow as the family comes out at 7:00, till 7:50. */
    static final long MORNING_FROM = 22500L, MORNING_UNTIL = 1850L;
    /** A spot by the burrow lies this far from the way in (blocks; all within {@link #BY_SPOT} and {@link #LURE_REACH} of it). */
    static final double[] DOOR_SPOTS = {2.9, 2.0};
    /**
     * The young's heading on a spot is tried turned so much from its way home (degrees): drawn onto its spot it turns
     * whichever way it needs. All round, 2026-12-21: on uneven ground, with the way home alone, 20 hunts with prey in reach
     * found 5 spots.
     */
    static final float[] TURNS = {0.0F, 45.0F, -45.0F, 90.0F, -90.0F, 135.0F, -135.0F, 180.0F};
    /** Full this many days after a piglet, and after a teen. */
    static final int PIGLET_DAYS = 3, TEEN_DAYS = 6;
    /** It looks for a family to hunt this often (ticks), and gives up for the evening after this many spots it could not reach. */
    static final int PLAN_EVERY = 100, MISSES = 3;
    /** A young one drawn onto its spot gets this long to get there (ticks), else it is let go. */
    static final int LURE_MOST = 160;
    /** It is at its place within this (blocks), and steers straight for it within this. */
    static final double AT_PLACE = 0.8, STRAIGHT_IN = 1.6;
    /** Steered straight for its place at most this long (ticks), then it lies where it stopped. */
    static final int STRAIGHT_MOST = 40;
    /** Its strike is seen this many ticks before the duet's strike beat (the gather before the lunge). */
    static final int STRIKE_SEEN = 8;

    enum Phase {
        NONE, GOING, CREEPING, WAITING, LURING, EATING
    }

    /**
     * Where it will lie in wait: its model's middle (the duet's root for it) and heading, its head's place, the point it
     * creeps in from, the duet and its size, and the young's start spot on the family's way.
     */
    record Plan(WarthogBurrow.Site site, Vec3 root, float yaw, Vec3 head, Vec3 from, Duets.Duet duet, double size, Vec3 spot) {
    }

    private final RockPythonEntity p;
    /** Full until this game time (-1: never fed), fed at this game time; the last hunt it is through with ({@link #hunt}). */
    long fullUntil = -1L, fedAt = -1L, huntedDay = -1L;
    /** Started by the command: it hunts at any time of day, this once. */
    boolean forced;
    Phase phase = Phase.NONE;
    @Nullable
    Plan plan;
    /** Lying in wait: the duet and its stage as it lies, and the young drawn onto its spot. */
    @Nullable
    private Duets.Duet duet;
    @Nullable
    private Duets.Stage stage;
    @Nullable
    private WarthogEntity young;
    private int plannedAt = -1000, sensedAt, lureSince, tries, straight, misses;
    private long missesDay = -1L, planned = -1L;
    /** This hunt's places it could not get to or lie at: no spot by the burrow is tried there again ({@link #doorSpot}). */
    private final List<Plan> missed = new ArrayList<>();
    /** In its duet, the swallow has come (its meal is in it, even if it is cut after). */
    private boolean ateSeen;
    /** For tests: the duets begun and the young eaten, by this python. */
    int taken, eaten;
    /** The days (the shared clock's) it last had young near when it looked, and last found a spot. */
    private long preyDay = -1L, spotDay = -1L;

    /**
     * Every python's hunting counted (the soak's, {@code watch/PythonSoak}): evenings with young near, evenings with a spot
     * found, waits, strikes, meals, and why it gave up. A count a call, never read by the game.
     */
    static final java.util.Map<String, Integer> TALLY = new java.util.concurrent.ConcurrentHashMap<>();

    static void tally(String what) {
        tally(what, 1);
    }

    private static void tally(String what, int much) {
        TALLY.merge(what, much, Integer::sum);
    }

    RockPythonHunt(RockPythonEntity p) {
        this.p = p;
    }

    // --- what it is about ---------------------------------------------------------------------------------------------

    long now() {
        return p.level().getGameTime();
    }

    long day() {
        return com.antcolonies.colony.Colony.dayTimeAt(p.level(), p.blockPosition()) / 24000L;
    }

    long dayTime() {
        return com.antcolonies.colony.Colony.dayTimeAt(p.level(), p.blockPosition()) % 24000L;
    }

    /** Whether it is its morning's hunt now. */
    private boolean morning() {
        long t = dayTime();
        return t >= MORNING_FROM || t < MORNING_UNTIL;
    }

    /** Whether the family is still to come out to it (sent by the command once they are out, it hunts them as by day). */
    private boolean dawn() {
        return morning() && !(forced && late());
    }

    /** Whether it is a morning's hunt with the family's hour to come out begun. */
    private boolean late() {
        long t = dayTime();
        return t >= WarthogEntity.OUT_FROM && t < MORNING_UNTIL;
    }

    /** Whether it is the time for a hunt: its evening's or its morning's. */
    private boolean hours() {
        long t = dayTime();
        return morning() || t >= RockPythonMind.OUT_FROM && t < WAIT_UNTIL;
    }

    /** Which hunt it is now: two a day by the shared clock, a morning's (from before its day begins, at 6:00) and an evening's. */
    private long hunt() {
        long t = dayTime();
        return t >= MORNING_FROM ? 2 * (day() + 1) : t < MORNING_UNTIL ? 2 * day() : 2 * day() + 1;
    }

    /** Whether it is full (digesting a meal). */
    boolean full() {
        return fullUntil >= 0 && now() < fullUntil;
    }

    double fullDaysLeft() {
        return full() ? (fullUntil - now()) / 24000.0 : 0.0;
    }

    String phase() {
        return phase.name().toLowerCase(java.util.Locale.ROOT);
    }

    /** In its duet, whether its strike is near or past (a warthog sees it then). */
    boolean struck() {
        Duets.Duet d = p.duet().duet();
        if (d == null) {
            return false;
        }
        int strike = d.beats().isEmpty() ? 0 : d.beats().get(0).tick();
        return p.duet().clipTick() >= strike - STRIKE_SEEN;
    }

    /** Whether it would hunt now: hungry, not through with this hunt, in its hours (or set off by hand), not fleeing nor afloat. */
    boolean wants() {
        if (full() || p.fleeing() || p.isInWater() || p.isDeadOrDying()) {
            return false;
        }
        if (forced) {
            return true;
        }
        return hours() && huntedDay != hunt();
    }

    /** The duet it can take this warthog in (its look's, the sizes in the duet's proportion), or null: a boar never. */
    @Nullable
    static Duets.Duet duetFor(RockPythonEntity p, WarthogEntity w) {
        String name = switch (w.look()) {
            case PIGLET -> "python_eat_piglet";
            case SOW -> "python_eat_warthog_teen";
            default -> null;
        };
        Duets.Duet d = name == null ? null : RockPythonEntity.DUETS.duet(name);
        return d != null && d.fitsSizes(p.getScale() * RockPythonEntity.MODEL_SCALE, w.drawnSize()) ? d : null;
    }

    /** Whether this warthog could be taken now: a young one out on its feet, free, not running, one of its duets fitting it. */
    private boolean prey(WarthogEntity w) {
        return canTake(w) && w.den() == WarthogDen.OUT && w.free() && !w.fleeing() && w.lure() == null && !w.duet().on();
    }

    /**
     * Whether this warthog is prey at all, busy or running just now or not: a wild young one of a size it can swallow,
     * outside, or in the morning in its burrow and old enough to come out.
     */
    private boolean canTake(WarthogEntity w) {
        return w.isAlive() && !w.grownUp() && (w.den() == WarthogDen.OUT || morning() && !WarthogBirths.nestling(w)) && !com.antcolonies.animal.PlayersOwn.is(w)
                && duetFor(p, w) != null && !TestIsolation.inDifferentTests(p.blockPosition(), w.blockPosition());
    }

    // --- the plan -----------------------------------------------------------------------------------------------------

    /** Whether it should hunt now (its goal's start): it wants to and has a plan (looked for every {@link #PLAN_EVERY} ticks). */
    boolean ready() {
        if (!wants()) {
            return false;
        }
        if (phase != Phase.NONE) {
            return true;
        }
        if (missesDay == hunt() && misses >= MISSES && !forced) {
            return false;
        }
        if (p.tickCount - plannedAt < PLAN_EVERY) {
            return false;
        }
        plannedAt = p.tickCount;
        plan = find();
        planned = hunt();
        return plan != null;
    }

    /**
     * A place to lie in wait: the nearest family's burrow within {@link #FAMILY_REACH} with a young one it can take out,
     * and on that family's way home the spot nearest the burrow whose duet circle fits ({@link #spotOn}).
     */
    @Nullable
    Plan find() {
        Level level = p.level();
        List<WarthogEntity> near = level.getEntitiesOfClass(WarthogEntity.class, p.getBoundingBox().inflate(FAMILY_REACH, 24.0, FAMILY_REACH),
                w -> w.isAlive() && w.burrow() != null && !TestIsolation.inDifferentTests(p.blockPosition(), w.blockPosition()));
        near.sort(java.util.Comparator.comparingDouble(w -> w.distanceToSqr(p)));
        Set<WarthogBurrow.Site> seen = new HashSet<>();
        for (WarthogEntity w : near) {
            WarthogBurrow.Site site = w.burrow();
            if (!seen.add(site)) {
                continue;
            }
            WarthogEntity prey = null;
            for (WarthogEntity o : near) {
                if (site.equals(o.burrow()) && (dawn() ? canTake(o) && o.den() != WarthogDen.OUT : prey(o))) {
                    prey = o;
                    break;
                }
            }
            if (prey == null) {
                continue;
            }
            if (preyDay != hunt()) {
                preyDay = hunt();
                tally((morning() ? "mornings" : "evenings") + " with young of its size near");
            }
            WarthogEntity lead = WarthogDen.leader(prey);
            Vec3 in = WarthogDen.entry(site);
            long began = System.nanoTime();
            Plan plan = doorSpot(site, in, flat(in, lead != null ? lead : prey), duetFor(p, prey), prey);
            tally(plan != null ? "spots by the burrow" : "searches: none by the burrow");
            if (plan == null && !dawn()) {
                plan = spotOn(site, in, wayHome(lead != null ? lead : prey, in), duetFor(p, prey), prey);
            }
            tally("time: microseconds searching", (int) ((System.nanoTime() - began) / 1000L));
            if (plan != null) {
                sensedAt = p.tickCount;
                tally("spots found");
                if (spotDay != hunt()) {
                    spotDay = hunt();
                    tally((morning() ? "mornings" : "evenings") + " with a spot found");
                }
                return plan;
            }
        }
        return null;
    }

    /**
     * The family's way home as it senses it: from where their leader is, along its own route once it walks home for the
     * night, to the burrow's way in.
     */
    private static List<Vec3> wayHome(WarthogEntity lead, Vec3 in) {
        List<Vec3> way = new ArrayList<>();
        way.add(lead.position());
        Path route = lead.getNavigation().getPath();
        if (!lead.outTime() && route != null && !route.isDone()) {
            for (int i = route.getNextNodeIndex(); i < route.getNodeCount(); i++) {
                way.add(Vec3.atBottomCenterOf(route.getNodePos(i)));
            }
        }
        way.add(in);
        return way;
    }

    /** How far a spot lies aside of a way (blocks, over the ground). */
    private static double aside(List<Vec3> way, Vec3 spot) {
        double best = Double.MAX_VALUE;
        for (int i = 1; i < way.size(); i++) {
            Vec3 a = way.get(i - 1), b = way.get(i);
            double dx = b.x - a.x, dz = b.z - a.z, l = dx * dx + dz * dz;
            double t = l < 1.0E-6 ? 0.0 : Mth.clamp(((spot.x - a.x) * dx + (spot.z - a.z) * dz) / l, 0.0, 1.0);
            best = Math.min(best, Math.hypot(a.x + dx * t - spot.x, a.z + dz * t - spot.z));
        }
        return best;
    }

    /**
     * The spot nearest the burrow on this way home whose circle fits and where it can be lying still before they come by,
     * or null. All ways home meet at the burrow, so near it is surest; but the ground there is seldom flat (three families'
     * measured, 2026-12-21: 0, 9 and 49 circles in 100 fit within 15 blocks of the burrow, 17, 38 and 63 at 35 to 45), so the whole
     * way is looked along, up to {@link #UNSEEN} blocks from them.
     */
    @Nullable
    private Plan spotOn(WarthogBurrow.Site site, Vec3 in, List<Vec3> way, Duets.Duet d, WarthogEntity prey) {
        double far = 0.0;
        for (int i = 1; i < way.size(); i++) {
            far += Math.hypot(way.get(i).x - way.get(i - 1).x, way.get(i).z - way.get(i - 1).z);
        }
        if (far < SPOT_FROM + UNSEEN) {
            tally("searches: the family at its door");
            return null;                                     // the family is at its door: no way home to lie beside
        }
        double size = d.stageSize(p.getScale() * RockPythonEntity.MODEL_SCALE, prey.drawnSize());
        for (double[] sides : SPOT_ASIDE) {
            Plan plan = spotOn(site, way, far, sides, d, size, prey);
            if (plan != null) {
                return plan;
            }
        }
        tally("searches: no circle fits in time");
        return null;
    }

    /** The same, this much aside of the way ({@code far}: how long it is). */
    @Nullable
    private Plan spotOn(WarthogBurrow.Site site, List<Vec3> way, double far, double[] sides, Duets.Duet d, double size, WarthogEntity prey) {
        double done = 0.0;                                   // (the way walked from the burrow outward)
        int k = SPOT_FROM;
        for (int i = way.size() - 1; i > 0; i--) {
            Vec3 b = way.get(i), a = way.get(i - 1);
            double dx = a.x - b.x, dz = a.z - b.z, leg = Math.hypot(dx, dz);
            for (; k <= done + leg && k <= far - UNSEEN; k++) {
                double ox = dx / leg, oz = dz / leg, along = k - done;
                for (double side : sides) {
                    double sx = b.x + ox * along - oz * side, sz = b.z + oz * along + ox * side;
                    if (!LandReady.at(p.level(), Mth.floor(sx), Mth.floor(sz))) {
                        continue;                            // (a family's way home, up to 112 blocks off, may cross land not made yet)
                    }
                    int y = GroundTop.y(p.level(), Mth.floor(sx), Mth.floor(sz));
                    float home = (float) (Mth.atan2(-oz, -ox) * Mth.RAD_TO_DEG) - 90.0F;   // the young heads home
                    Vec3 spot = new Vec3(sx, y, sz);
                    for (float turn : TURNS) {
                        Duets.Stage st = Duets.Stage.onB(d, spot, home + turn, size);
                        Plan plan = planAt(site, st, d, size, spot);
                        if (inTime(plan.from(), far - k) && Duets.fits(d, st, p, prey, e -> e instanceof WarthogEntity)) {
                            return plan;
                        }
                    }
                }
            }
            done += leg;
        }
        return null;
    }

    /** The plan for this stage: where it lies and faces there, and where it creeps in from. */
    private Plan planAt(WarthogBurrow.Site site, Duets.Stage st, Duets.Duet d, double size, Vec3 spot) {
        Vec3 root = st.spot(d, false);
        float yaw = st.firstFacing(d, false);
        float r = yaw * Mth.DEG_TO_RAD;
        double ahead = RockPythonEntity.HEAD_PX * RockPythonEntity.MODEL_SCALE * p.getScale() / 16.0, back = creepLength();
        Vec3 head = new Vec3(root.x - Mth.sin(r) * ahead, st.y(), root.z + Mth.cos(r) * ahead);
        Vec3 behind = new Vec3(head.x + Mth.sin(r) * back, st.y(), head.z - Mth.cos(r) * back);
        return new Plan(site, new Vec3(root.x, st.y(), root.z), yaw, head, behind, d, size, spot);
    }

    /** How far it creeps in: its body's length and a little (blocks). */
    private double creepLength() {
        return 8.0 * RockPythonEntity.MODEL_SCALE * p.getScale() + 2.0;
    }

    /**
     * A spot right before the burrow's way in, or null (2026-12-21, the user: far more hunts; many families graze within
     * a dozen blocks of their burrow, with no way home to lie by): every young one passes here, going in at dusk and coming
     * out in the morning. Taken only while none of the family is outside near enough to see it come.
     */
    @Nullable
    private Plan doorSpot(WarthogBurrow.Site site, Vec3 in, double theirs, Duets.Duet d, WarthogEntity prey) {
        List<WarthogEntity> outside = p.level().getEntitiesOfClass(WarthogEntity.class, new net.minecraft.world.phys.AABB(in, in).inflate(32.0, 16.0, 32.0),
                w -> w.isAlive() && w.den() == WarthogDen.OUT);
        Vec3 out = site.point(WarthogDen.ENTRY_X, 0, WarthogDen.ENTRY_Z - 1.0).subtract(in);
        double size = d.stageSize(p.getScale() * RockPythonEntity.MODEL_SCALE, prey.drawnSize());
        for (double far : DOOR_SPOTS) {
            for (int i = 0; i < 16; i++) {
                double a = i * Math.PI / 8.0, ox = Math.cos(a), oz = Math.sin(a);
                if (ox * out.x + oz * out.z < -0.2) {
                    continue;                                // (behind the way in lie the trench and the mound)
                }
                double sx = in.x + ox * far, sz = in.z + oz * far;
                if (!LandReady.at(p.level(), Mth.floor(sx), Mth.floor(sz))) {
                    continue;                                // (land not made yet)
                }
                Vec3 spot = new Vec3(sx, GroundTop.y(p.level(), Mth.floor(sx), Mth.floor(sz)), sz);
                if (Math.abs(spot.y - in.y) > 1.0) {
                    continue;
                }
                float home = (float) (Mth.atan2(-oz, -ox) * Mth.RAD_TO_DEG) - 90.0F;
                for (float turn : TURNS) {
                    Duets.Stage st = Duets.Stage.onB(d, spot, home + turn, size);
                    Plan plan = planAt(site, st, d, size, spot);
                    if (missed.stream().noneMatch(m -> m.from().distanceTo(plan.from()) < 3.0 || m.head().distanceTo(plan.head()) < 1.5)
                            && inTime(plan.from(), theirs)
                            && outside.stream().allMatch(w -> flat(plan.head(), w) > UNSEEN && flat(plan.from(), w) > UNSEEN)
                            && Duets.fits(d, st, p, prey, e -> e instanceof WarthogEntity)) {
                        return plan;
                    }
                }
            }
        }
        return null;
    }

    private static double flat(Vec3 a, WarthogEntity w) {
        return Math.hypot(a.x - w.getX(), a.z - w.getZ());
    }

    /** Whether it can be lying still at a place before the family, this far from it along their way, comes by. */
    private boolean inTime(Vec3 behind, double theirs) {
        if (forced) {
            return true;
        }
        double creep = creepLength();
        double mine = (flat(behind) * WINDING / RockPythonEntity.SLITHER_SPEED + creep / RockPythonEntity.PROWL_SPEED) / Math.min(1.0, p.getScale());
        long t = dayTime(), till = morning() ? (t >= MORNING_FROM ? 24000L : 0L) + WarthogEntity.OUT_FROM - t : WarthogEntity.HOME_FROM - t;
        return mine + (morning() ? SETTLE_MORNING : SETTLE) < Math.max(0L, till) / 20.0 + (morning() ? 0.0 : theirs / WarthogEntity.WALK_PACE);
    }

    /**
     * On its way there or lying in wait, it senses its prey anew every {@link #SENSE_EVERY} ticks: none of the family's
     * young it could take left outside, it gives the wait up; they would come home another way than by its spot, it moves
     * to one they will pass, if there is one it can reach before them (the user's call, 2026-12-21: it knows when there is
     * prey to ambush). False when its plan changed or is over.
     */
    private boolean senses() {
        if (p.tickCount - sensedAt < SENSE_EVERY) {
            return true;
        }
        sensedAt = p.tickCount;
        WarthogEntity prey = null;
        for (WarthogEntity w : p.level().getEntitiesOfClass(WarthogEntity.class, p.getBoundingBox().inflate(FAMILY_REACH + 16.0, 24.0, FAMILY_REACH + 16.0),
                w -> plan.site().equals(w.burrow()) && canTake(w))) {
            if (prey == null || w.distanceToSqr(p) < prey.distanceToSqr(p)) {
                prey = w;
            }
        }
        if (prey == null) {
            tally("gave up: no young left outside");
            com.antcolonies.savanna.SavannaMod.LOGGER.info("[python] {} at {} senses no young left outside: no ambush here",
                    p.getName().getString(), p.blockPosition().toShortString());
            plannedAt = p.tickCount;
            end();
            return false;
        }
        WarthogEntity lead = WarthogDen.leader(prey);
        Vec3 in = WarthogDen.entry(plan.site());
        List<Vec3> way = wayHome(lead != null ? lead : prey, in);
        if (morning() || aside(way, plan.spot()) <= BY_SPOT) {
            return true;
        }
        Plan better = spotOn(plan.site(), in, way, duetFor(p, prey), prey);
        if (better == null) {
            return true;                                     // (nowhere better: they may drift back)
        }
        com.antcolonies.savanna.SavannaMod.LOGGER.info("[python] {} at {} senses the family {} blocks aside of its spot: it moves to {}",
                p.getName().getString(), p.blockPosition().toShortString(), Math.round(aside(way, plan.spot())),
                net.minecraft.core.BlockPos.containing(better.head()).toShortString());
        tally("moved with its prey");
        plan = better;
        duet = null;
        stage = null;
        tries = 0;
        straight = 0;
        phase = Phase.GOING;
        return false;
    }

    /** Gives up this plan (a spot it could not reach, or a wait interrupted); after {@link #MISSES} in an evening, the evening. */
    private void miss(String why) {
        com.antcolonies.savanna.SavannaMod.LOGGER.info("[python] {} at {} gives up its ambush: {} (its place {} {} {}, {} blocks off, size {})",
                p.getName().getString(), p.blockPosition().toShortString(), why,
                plan == null ? "-" : String.format(java.util.Locale.ROOT, "%.1f", plan.head().x),
                plan == null ? "-" : String.format(java.util.Locale.ROOT, "%.1f", plan.head().y),
                plan == null ? "-" : String.format(java.util.Locale.ROOT, "%.1f", plan.head().z),
                plan == null ? "-" : String.format(java.util.Locale.ROOT, "%.2f", flat(plan.head())),
                String.format(java.util.Locale.ROOT, "%.2f", p.getScale()));
        if (missesDay != hunt()) {
            missesDay = hunt();
            misses = 0;
            missed.clear();
        }
        misses++;
        if (plan != null && (phase == Phase.GOING || phase == Phase.CREEPING)) {
            missed.add(plan);
        }
        tally("gave up: " + why.replaceAll(" \\(.*|[-0-9.,()]+$", "").trim());
        end();
    }

    /** The hunt over for now (its goal stops; its day goes on). */
    private void end() {
        letGo();
        phase = Phase.NONE;
        plan = null;
        duet = null;
        stage = null;
        p.setProwl(false);
    }

    /** Lets the young drawn onto its spot go. */
    void letGo() {
        if (young != null && young.lure() == p) {
            young.lure(null, null, null);
        }
        young = null;
    }

    // --- the hunt played (its goal's tick) ----------------------------------------------------------------------------

    void goalTick() {
        if (plan == null) {
            end();
            return;
        }
        // (or another hunt's hours: the clock was set, review R20-77; or still on its way as the family comes out: it would
        // only frighten them back in)
        if (!forced && (!hours() || hunt() != planned || late() && (phase == Phase.NONE || phase == Phase.GOING || phase == Phase.CREEPING))) {
            huntedDay = planned;                             // this hunt over: it tries again at the next
            tally(phase == Phase.WAITING ? "nobody came" : "too late to lie in wait");
            com.antcolonies.savanna.SavannaMod.LOGGER.info("[python] {} at {}: its hunt over ({}); it tries again at the next",
                    p.getName().getString(), p.blockPosition().toShortString(), phase());
            end();
            return;
        }
        switch (phase) {
            case NONE, GOING -> go();
            case CREEPING -> creep();
            case WAITING -> waitFor();
            case LURING -> lure();
            case EATING -> {
            }
        }
    }

    /** To the point its body's length behind its place. */
    private void go() {
        phase = Phase.GOING;
        if (!p.mayMove()) {
            if (!p.busy() && p.doing() != RockPythonEntity.CALM) {
                p.want(RockPythonEntity.CALM);           // out of its coil first
            }
            return;
        }
        if (!senses()) {
            return;
        }
        p.setProwl(false);
        double left = flat(plan.from());
        if (left < 2.0 || tries > 3 && left < 5.0) {
            phase = Phase.CREEPING;
            tries = 0;
            straight = 0;
            return;
        }
        if (p.getNavigation().isDone()) {
            if (tries++ > 4) {
                miss("no way to " + plan.from());
                return;
            }
            p.goTo(plan.from().x, plan.from().y, plan.from().z, RockPythonEntity.SLITHER_SPEED);
        }
    }

    /** Creeping in straight to its place, its body laid out behind it. */
    private void creep() {
        if (!p.mayMove()) {
            return;
        }
        Vec3 head = plan.head();
        double left = flat(head);
        if (left < AT_PLACE) {
            arrive();
            return;
        }
        p.setProwl(true);
        p.pace = RockPythonEntity.PROWL_SPEED;
        if (left < STRAIGHT_IN) {
            p.getNavigation().stop();
            p.getMoveControl().setWantedPosition(head.x, head.y, head.z, 1.0);   // the last stretch straight for it
            if (++straight > STRAIGHT_MOST) {
                arrive();                                    // (near enough: it lies where it stopped)
            }
            return;
        }
        if (p.getNavigation().isDone()) {
            if (tries++ > 6) {
                miss("no way in to its place");
                return;
            }
            p.goToExactly(head.x, head.y, head.z, RockPythonEntity.PROWL_SPEED);
        }
    }

    /** There: the duet's stage as planned (its place and heading fix the young's spot), still clear; it tastes the air. */
    private void arrive() {
        p.getNavigation().stop();
        p.setProwl(false);
        duet = plan.duet();
        stage = stageHere(duet, plan.size());
        String why = Duets.misfit(duet, stage, p, p, e -> e instanceof WarthogEntity);
        if (why != null) {
            com.antcolonies.savanna.SavannaMod.LOGGER.info("[python] {} lies {} blocks from its place, heading {} (planned {}), the stage at {} {}: {}",
                    p.getName().getString(), String.format(java.util.Locale.ROOT, "%.2f", flat(plan.head())), Math.round(p.getYRot()),
                    Math.round(plan.yaw()), String.format(java.util.Locale.ROOT, "%.1f", stage.x()), String.format(java.util.Locale.ROOT, "%.1f", stage.z()), why);
            miss("its circle does not fit where it lies");
            return;
        }
        com.antcolonies.savanna.SavannaMod.LOGGER.info("[python] {} lies in wait at {} by the burrow at {}, facing {}",
                p.getName().getString(), p.blockPosition().toShortString(), plan.site().origin().toShortString(), Math.round(p.getYRot()));
        p.setDoing(RockPythonEntity.FLICK);
        phase = Phase.WAITING;
        tally("lay in wait");
    }

    /**
     * The duet's stage set on its planned lie, at this size (the planned young's: the very stage it planned; another
     * young's: set from the same lie). Where it really lies is within {@link #AT_PLACE} and a few degrees of it: the duet
     * eases it onto its first spot as it begins.
     */
    private Duets.Stage stageHere(Duets.Duet d, double size) {
        return Duets.Stage.onA(d, plan.root(), plan.yaw(), size);
    }

    /** Lying in wait till 18:30 or the family is in: a young one of a size it can take near its spot is drawn onto it. */
    private void waitFor() {
        p.getNavigation().stop();
        if (p.doing() != RockPythonEntity.CALM && !p.busy()) {
            p.want(RockPythonEntity.CALM);
        }
        if (!forced && !morning() && familyIn()) {
            huntedDay = hunt();
            tally("nobody came");
            com.antcolonies.savanna.SavannaMod.LOGGER.info("[python] {} at {}: the family is in, nobody came; it tries again in the morning",
                    p.getName().getString(), p.blockPosition().toShortString());
            end();
            return;
        }
        if (!senses() || (p.tickCount + p.getId()) % 4 != 0) {
            return;
        }
        for (WarthogEntity w : p.level().getEntitiesOfClass(WarthogEntity.class, p.getBoundingBox().inflate(14.0, 3.0, 14.0), this::prey)) {
            Duets.Duet d = duetFor(p, w);
            Duets.Stage st = stageHere(d, d.stageSize(p.getScale() * RockPythonEntity.MODEL_SCALE, w.drawnSize()));
            Vec3 spot = st.spot(d, true);
            if (Math.hypot(w.getX() - spot.x, w.getZ() - spot.z) > LURE_REACH || Math.abs(w.getY() - spot.y) > 1.0
                    || !Duets.fits(d, st, p, w, e -> e instanceof WarthogEntity)) {
                continue;
            }
            duet = d;
            stage = st;
            young = w;
            w.lure(p, d, st);
            tally("young drawn onto its spot");
            lureSince = p.tickCount;
            phase = Phase.LURING;
            return;
        }
    }

    /** Whether its family is all in (every one sleeping in the burrow it waits by is in it, and it is past their hours). */
    private boolean familyIn() {
        if (dayTime() < WarthogEntity.HOME_FROM) {
            return false;
        }
        for (WarthogEntity w : p.level().getEntitiesOfClass(WarthogEntity.class, p.getBoundingBox().inflate(64.0, 16.0, 64.0),
                w -> w.isAlive() && plan.site().equals(w.burrow()))) {
            if (w.den() == WarthogDen.OUT) {
                return false;
            }
        }
        return true;
    }

    /** The young walking onto its spot: on it, turned its way and the circle clear, the duet begins. */
    private void lure() {
        WarthogEntity w = young;
        if (w == null || !w.isAlive() || w.isRemoved() || w.lure() != p || w.fleeing() || p.tickCount - lureSince > LURE_MOST) {
            letGo();
            phase = Phase.WAITING;
            return;
        }
        if (stage.ready(duet, true, w) && Duets.fits(duet, stage, p, w, e -> e instanceof WarthogEntity)) {
            w.lure(null, null, null);
            p.setDoing(RockPythonEntity.CALM);
            Duets.begin(duet, stage, p, w);
            phase = Phase.EATING;
            ateSeen = false;
            taken++;
            tally("strikes: " + duet.name());
            com.antcolonies.savanna.SavannaMod.LOGGER.info("[python] {} at {} strikes at a {} ({})", p.getName().getString(),
                    p.blockPosition().toShortString(), w.look().name().toLowerCase(java.util.Locale.ROOT), duet.name());
        }
    }

    private double flat(Vec3 at) {
        return Math.hypot(at.x - p.getX(), at.z - p.getZ());
    }

    // --- every tick (the server) --------------------------------------------------------------------------------------

    /** Fed the moment the young one is swallowed (saved from then on, review R14-17); its duet's end: lying on full, or the meal lost. */
    void tick(Duets.Step played) {
        if (played == Duets.Step.ON) {
            if (!ateSeen && phase == Phase.EATING && p.duet().ate()) {
                ateSeen = true;
                fed(duet);
            }
            return;
        }
        if (phase != Phase.EATING || p.duet().on()) {
            return;                                          // (cut by a hit, its duet is gone with no step: as a cut)
        }
        if (ateSeen) {
            if (played == Duets.Step.DONE) {
                p.setDoing(isPiglet(duet) ? RockPythonEntity.FULL_PIGLET : RockPythonEntity.FULL_TEEN);   // lying on, swollen
            }
        } else {
            huntedDay = planned;                             // let go before the swallow: this hunt's meal lost
            tally("let go before the swallow");
        }
        forced = false;
        end();
    }

    private static boolean isPiglet(@Nullable Duets.Duet d) {
        return d != null && d.name().equals("python_eat_piglet");
    }

    /** Fed: full for its days. */
    void fed(@Nullable Duets.Duet d) {
        int days = isPiglet(d) ? PIGLET_DAYS : TEEN_DAYS;
        fedAt = now();
        fullUntil = fedAt + days * 24000L;
        huntedDay = hunt();
        eaten++;
        tally("eaten: " + (d == null ? "?" : d.name()));
        com.antcolonies.savanna.SavannaMod.LOGGER.info("[python] {} at {} has eaten ({}): full {} days", p.getName().getString(),
                p.blockPosition().toShortString(), d == null ? "?" : d.name(), days);
    }

    /**
     * Strikes at this young now where it stands (tests): the duet's stage set on it, its heading kept, the python put on
     * its own first spot; as the hunt does from its wait. False when no duet takes it or the circle does not fit.
     */
    boolean strikeNow(WarthogEntity w) {
        Duets.Duet d = duetFor(p, w);
        if (d == null) {
            return false;
        }
        Duets.Stage st = Duets.Stage.onB(d, w.position(), w.getYRot(), d.stageSize(p.getScale() * RockPythonEntity.MODEL_SCALE, w.drawnSize()));
        if (!Duets.fits(d, st, p, w, e -> e instanceof WarthogEntity)) {
            return false;
        }
        Vec3 root = st.spot(d, false);
        float yaw = st.firstFacing(d, false);
        double ahead = RockPythonEntity.HEAD_PX * RockPythonEntity.MODEL_SCALE * p.getScale() / 16.0;
        float r = yaw * Mth.DEG_TO_RAD;
        p.moveTo(root.x - Mth.sin(r) * ahead, st.y(), root.z + Mth.cos(r) * ahead, yaw, 0.0F);
        p.setYBodyRot(yaw);
        p.setYHeadRot(yaw);
        end();
        duet = d;
        stage = st;
        planned = hunt();
        p.setDoing(RockPythonEntity.CALM);
        Duets.begin(d, st, p, w);
        phase = Phase.EATING;
        ateSeen = false;
        taken++;
        return true;
    }

    /** The command: hungry now and off to hunt at once, at any time of day. */
    void startByHand() {
        fullUntil = -1L;
        huntedDay = -1L;
        misses = 0;
        missed.clear();
        forced = true;
        plannedAt = -1000;
        end();
    }

    void save(CompoundTag tag) {
        tag.putLong("FullUntil", fullUntil);
        tag.putLong("FedAt", fedAt);
        tag.putLong("HuntDone", huntedDay);
    }

    void load(CompoundTag tag) {
        fullUntil = tag.contains("FullUntil") ? tag.getLong("FullUntil") : -1L;
        fedAt = tag.contains("FedAt") ? tag.getLong("FedAt") : -1L;
        huntedDay = tag.contains("HuntDone") ? tag.getLong("HuntDone") : -1L;
    }

    // --- its goal -----------------------------------------------------------------------------------------------------

    /** The hunt's goal: over its day while it hunts; a flight or a warning cuts in (and the wait is given up). */
    static final class HuntGoal extends Goal {
        private final RockPythonEntity p;

        HuntGoal(RockPythonEntity p) {
            this.p = p;
            setFlags(EnumSet.of(Flag.MOVE));
        }

        @Override
        public boolean canUse() {
            return p.free() && p.hunt.ready();
        }

        @Override
        public boolean canContinueToUse() {
            // (its evening's end is the hunt's own: it records why it stopped)
            return p.free() && p.hunt.phase != Phase.NONE && !p.hunt.full() && !p.fleeing() && !p.isDeadOrDying();
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void start() {
            p.hunt.tries = 0;
            p.atRest = false;
        }

        @Override
        public void tick() {
            p.hunt.goalTick();
        }

        @Override
        public void stop() {
            p.getNavigation().stop();
            if (p.hunt.phase != Phase.EATING && !p.duet().on()) {
                if (p.hunt.phase != Phase.NONE) {
                    p.hunt.miss("interrupted");              // a warning, a flight, or its evening over
                }
                p.hunt.end();
            }
        }
    }
}
