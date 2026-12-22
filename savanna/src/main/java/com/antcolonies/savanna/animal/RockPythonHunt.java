package com.antcolonies.savanna.animal;

import com.antcolonies.colony.GroundTop;
import com.antcolonies.entity.body.Duets;
import com.antcolonies.gametest.TestIsolation;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import javax.annotation.Nullable;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * The rock python's hunt (2026-12-10, {@code docs/plans/python-hunt.md}; every number my pick, fun first, inspired by the
 * real rock python, which lies in wait beside game trails and burrows).
 * <ul>
 * <li><b>The wait.</b> Hungry, from 16:00 it looks for a warthog family's burrow within {@link #FAMILY_REACH} blocks
 * with a young one out that one of its duets fits ({@link #duetFor}: the sizes in the duet's own proportion). It picks a
 * spot on the family's way home (the line from their leader to the burrow's way in), {@link #SPOT_FROM} to
 * {@link #SPOT_TO} blocks out, where the duet's whole circle is flat open ground ({@link Duets#fits}): the young's start
 * spot on the line, heading home, and so where it must lie and which way it must face (the duet's stage set on the
 * young, {@link Duets.Stage#onB}). It slithers to a point its body's length behind that place, creeps in straight, and
 * lies out along the grass, its snout to the path. It waits till 18:30 or till the family is all in.</li>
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
    /** It hunts a family whose burrow lies within this (blocks). */
    static final double FAMILY_REACH = 48.0;
    /** The young's start spot lies this many blocks out from the burrow's way in, along the family's way home. */
    static final int SPOT_FROM = 5, SPOT_TO = 14;
    /** The way home is tried turned this much each side too (degrees): the family's line is a guess. */
    static final float[] SPOT_TURNS = {0.0F, 12.0F, -12.0F, 24.0F, -24.0F};
    /** A young one this near its start spot (blocks) is drawn onto it. */
    static final double LURE_REACH = 3.0;
    /** It waits till this time (the day clock's: 18:30), and plans from its evening (16:00). */
    static final long WAIT_UNTIL = 12500L;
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
     * creeps in from, the duet and its size.
     */
    record Plan(WarthogBurrow.Site site, Vec3 root, float yaw, Vec3 head, Vec3 from, Duets.Duet duet, double size) {
    }

    private final RockPythonEntity p;
    /** Full until this game time (-1: never fed), fed at this game time; the day it last hunted (the shared clock's). */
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
    private int plannedAt = -1000, lureSince, tries, straight, misses;
    private long missesDay = -1L;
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
        TALLY.merge(what, 1, Integer::sum);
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

    /** Whether it would hunt now: hungry, not yet this evening, in its evening (or set off by hand), not fleeing nor afloat. */
    boolean wants() {
        if (full() || p.fleeing() || p.isInWater() || p.isDeadOrDying()) {
            return false;
        }
        if (forced) {
            return true;
        }
        long t = dayTime();
        return huntedDay != day() && t >= RockPythonMind.OUT_FROM && t < WAIT_UNTIL;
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
        return w.isAlive() && !w.grownUp() && w.den() == WarthogDen.OUT && w.free() && !w.fleeing() && w.lure() == null && !w.duet().on()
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
        if (missesDay == day() && misses >= MISSES && !forced) {
            return false;
        }
        if (p.tickCount - plannedAt < PLAN_EVERY) {
            return false;
        }
        plannedAt = p.tickCount;
        plan = find();
        return plan != null;
    }

    /**
     * A place to lie in wait: the nearest family's burrow within {@link #FAMILY_REACH} with a young one it can take out,
     * and on that family's way home the nearest spot (from {@link #SPOT_FROM} out) whose duet circle fits.
     */
    @Nullable
    Plan find() {
        Level level = p.level();
        List<WarthogEntity> near = level.getEntitiesOfClass(WarthogEntity.class, p.getBoundingBox().inflate(FAMILY_REACH, 16.0, FAMILY_REACH),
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
                if (site.equals(o.burrow()) && prey(o)) {
                    prey = o;
                    break;
                }
            }
            if (prey == null) {
                continue;
            }
            if (preyDay != day()) {
                preyDay = day();
                tally("evenings with young of its size near");
            }
            WarthogEntity lead = WarthogDen.leader(prey);
            Vec3 from = lead != null && lead != prey ? lead.position() : prey.position();
            Plan plan = spotOn(site, WarthogDen.entry(site), from, duetFor(p, prey), prey);
            if (plan != null) {
                tally("spots found");
                if (spotDay != day()) {
                    spotDay = day();
                    tally("evenings with a spot found");
                }
                return plan;
            }
        }
        return null;
    }

    /** The nearest spot on the way from there to the way in whose circle fits, or null. */
    @Nullable
    private Plan spotOn(WarthogBurrow.Site site, Vec3 in, Vec3 from, Duets.Duet d, WarthogEntity prey) {
        double dx = from.x - in.x, dz = from.z - in.z, far = Math.sqrt(dx * dx + dz * dz);
        if (far < SPOT_FROM + 2.0) {
            tally("searches: the family at its door");
            return null;                                     // the family is at its door: no way home to lie beside
        }
        double base = Math.atan2(dz, dx), size = d.stageSize(p.getScale() * RockPythonEntity.MODEL_SCALE, prey.drawnSize());
        for (int k = SPOT_FROM; k <= Math.min(SPOT_TO, far - 2.0); k++) {
            for (float turn : SPOT_TURNS) {
                double a = base + Math.toRadians(turn);
                double sx = in.x + Math.cos(a) * k, sz = in.z + Math.sin(a) * k;
                int y = GroundTop.y(p.level(), Mth.floor(sx), Mth.floor(sz));
                float home = (float) (Mth.atan2(in.z - sz, in.x - sx) * Mth.RAD_TO_DEG) - 90.0F;   // the young heads home
                Duets.Stage st = Duets.Stage.onB(d, new Vec3(sx, y, sz), home, size);
                if (!Duets.fits(d, st, p, prey, e -> e instanceof WarthogEntity)) {
                    continue;
                }
                Vec3 root = st.spot(d, false);
                float yaw = st.firstFacing(d, false);
                float r = yaw * Mth.DEG_TO_RAD;
                double ahead = RockPythonEntity.HEAD_PX * RockPythonEntity.MODEL_SCALE * p.getScale() / 16.0;
                double back = 8.0 * RockPythonEntity.MODEL_SCALE * p.getScale() + 2.0;   // its body's length and a little
                Vec3 head = new Vec3(root.x - Mth.sin(r) * ahead, st.y(), root.z + Mth.cos(r) * ahead);
                Vec3 behind = new Vec3(head.x + Mth.sin(r) * back, st.y(), head.z - Mth.cos(r) * back);
                return new Plan(site, new Vec3(root.x, st.y(), root.z), yaw, head, behind, d, size);
            }
        }
        tally("searches: no circle fits");
        return null;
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
        if (missesDay != day()) {
            missesDay = day();
            misses = 0;
        }
        misses++;
        tally("gave up: " + why.replaceAll(" \\(.*|[-0-9.,()]+$", "").trim());
        end();
    }

    /** The hunt over for now (its goal stops; its day goes on). */
    private void end() {
        release();
        phase = Phase.NONE;
        plan = null;
        duet = null;
        stage = null;
        p.setProwl(false);
    }

    /** Lets the young drawn onto its spot go. */
    private void release() {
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
        if (!forced && dayTime() >= WAIT_UNTIL) {
            huntedDay = day();                               // its evening over: it tries again tomorrow
            tally(phase == Phase.WAITING ? "nobody came" : "too late to lie in wait");
            com.antcolonies.savanna.SavannaMod.LOGGER.info("[python] {} at {}: its evening over ({}); it tries again tomorrow",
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
        if (!forced && familyIn()) {
            huntedDay = day();
            tally("nobody came");
            com.antcolonies.savanna.SavannaMod.LOGGER.info("[python] {} at {}: the family is in, nobody came; it tries again tomorrow",
                    p.getName().getString(), p.blockPosition().toShortString());
            end();
            return;
        }
        if ((p.tickCount + p.getId()) % 4 != 0) {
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
            release();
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

    /** Its duet's end: fed (played out, or cut after the swallow), or the meal lost. */
    void tick(Duets.Step played) {
        if (played == Duets.Step.ON) {
            if (p.duet().ate()) {
                ateSeen = true;
            }
            return;
        }
        if (phase != Phase.EATING || p.duet().on()) {
            return;                                          // (cut by a hit, its duet is gone with no step: as a cut)
        }
        if (played == Duets.Step.DONE || ateSeen) {
            fed(duet);
            if (played == Duets.Step.DONE) {
                p.setDoing(isPiglet(duet) ? RockPythonEntity.FULL_PIGLET : RockPythonEntity.FULL_TEEN);   // lying on, swollen
            }
        } else {
            huntedDay = day();                               // let go before the swallow: the meal lost this evening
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
        huntedDay = day();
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
        forced = true;
        plannedAt = -1000;
        end();
    }

    void save(CompoundTag tag) {
        tag.putLong("FullUntil", fullUntil);
        tag.putLong("FedAt", fedAt);
        tag.putLong("Hunted", huntedDay);
    }

    void load(CompoundTag tag) {
        fullUntil = tag.contains("FullUntil") ? tag.getLong("FullUntil") : -1L;
        fedAt = tag.contains("FedAt") ? tag.getLong("FedAt") : -1L;
        huntedDay = tag.contains("Hunted") ? tag.getLong("Hunted") : -1L;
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
