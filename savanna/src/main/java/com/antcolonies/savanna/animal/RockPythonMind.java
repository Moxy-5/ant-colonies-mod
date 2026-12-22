package com.antcolonies.savanna.animal;

import java.util.EnumSet;

import javax.annotation.Nullable;

import com.antcolonies.colony.GroundTop;

import net.minecraft.core.BlockPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.GoalSelector;
import net.minecraft.world.entity.ai.util.DefaultRandomPos;
import net.minecraft.world.entity.ai.util.LandRandomPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * The rock python's mind (2026-12-02, {@code docs/plans/rock-python-game.md}; every number my pick, fun first, inspired by
 * the real rock python). It watches every few ticks ({@link #look}); highest first: fleeing, its warnings and strikes, its
 * day. Its day: basking coiled in the morning sun (7:00 to 10:00), lying up coiled in shade through the midday heat (10:00 to
 * 16:00), and from 16:00 through the night slithering to ambush spots (often by the water), creeping the last stretch, and
 * lying coiled there a few minutes (no prey yet: the ambush only waits). Every clip plays for its reason: the tongue as it
 * stops somewhere new or notices something, the yawn as it wakes from a long rest.
 */
final class RockPythonMind {
    private RockPythonMind() {
    }

    /** Its watch is looked at this often (ticks). */
    static final int LOOK_EVERY = 4;
    /** The times of its day (the day clock's ticks: 0 is 6:00): basking from 7:00, in shade from 10:00, out from 16:00. */
    static final long BASK_FROM = 1000L, SHADE_FROM = 4000L, OUT_FROM = 10000L;
    /** An ambush lasts this long (ticks: one to four minutes). */
    static final int AMBUSH = 1200, AMBUSH_MORE = 3600;
    /** A rest at least this long ends with a yawn (ticks: a minute). */
    static final int LONG_REST = 1200;
    /** An ambush spot lies this far off (blocks), and this share of them by the water (within {@link #BY_WATER}).
     * Farther than about 28 the look would reach land not made yet and freeze the game (an animal moves once the land 32
     * blocks round it is made; Minecraft's own search asks nothing). */
    static final int OUT_NEAR = 12, OUT_FAR = 24;
    static final double TO_WATER = 0.6;
    static final int BY_WATER = 3;
    /** It keeps within this far of the middle of its range (blocks). */
    static final double RANGE = 48.0;
    /** It creeps the last this many blocks to an ambush spot. */
    static final double CREEP = 5.0;
    /** A foe this long gone past its warning reach (and two blocks more) and it relaxes (ticks). */
    static final int CALM_AFTER = 60;
    /** It gives up warning and flees after this many strikes, or a foe staying within its warning reach this long (ticks). */
    static final int STRIKES = 2, WARN_MOST = 200;
    /** While a foe stays in its notice, it tastes the air again every so often (ticks, and up to this much more). */
    static final int TASTE_AGAIN = 200, TASTE_MORE = 100;
    /** It looks for water to flee into this far (blocks). */
    static final int FLEE_WATER = 16;
    /** Fleeing on land it makes for a spot at least this far from what it flees (blocks), the farthest of this many tries. */
    static final double FLEE_FAR = 14.0;
    static final int FLEE_TRIES = 8;
    /** Out of its coil it still flees at least this long (ticks; my pick). */
    static final int AFTER_COIL = 120;
    /** It turns to face its foe at most this far a tick while it hisses (degrees). */
    static final float FACE_TURN = 3.0F;

    static void register(RockPythonEntity p, GoalSelector goals) {
        goals.addGoal(1, new FleeGoal(p));
        goals.addGoal(2, new ThreatGoal(p));
        goals.addGoal(3, new RockPythonHunt.HuntGoal(p));
        goals.addGoal(4, new DayGoal(p));
    }

    /** Which part of its day it is in: basking, in shade, or out (the evening and the night). */
    enum Part {
        BASK, SHADE, OUT
    }

    static Part partNow(RockPythonEntity p) {
        long t = com.antcolonies.colony.Colony.dayTimeAt(p.level(), p.blockPosition()) % 24000L;   // the one shared day clock
        return t >= BASK_FROM && t < SHADE_FROM ? Part.BASK : t >= SHADE_FROM && t < OUT_FROM ? Part.SHADE : Part.OUT;
    }

    /**
     * The part of its day it lives by: full after a meal ({@link RockPythonHunt}), its evening and night are its midday's,
     * in shade, asleep ({@link RockPythonEntity#SLEEP}); it still basks in the mornings.
     */
    static Part partFor(RockPythonEntity p) {
        Part part = partNow(p);
        return part == Part.OUT && p.hunt.full() ? Part.SHADE : part;
    }

    /**
     * Its watch (the server, every {@link #LOOK_EVERY} ticks): the danger nearest for its reach within its notice is its
     * foe (what hurt it lately counts while near). A foe newly noticed, or still about a while later, and it stops and
     * tastes the air (its tongue); in the water it does not warn: a foe near and it swims off.
     */
    static void look(RockPythonEntity p) {
        if (!p.free() || (p.tickCount + p.getId()) % LOOK_EVERY != 0) {
            return;
        }
        Entity nearest = null;
        double best = Double.MAX_VALUE;
        for (Entity e : p.level().getEntities(p, p.getBoundingBox().inflate(14.0 * Math.max(1.0, p.getScale())), RockPythonEntity::danger)) {
            double d = p.distanceFrom(e), notice = RockPythonEntity.noticeReach(e);
            if (d < notice && d / notice < best) {
                best = d / notice;
                nearest = e;
            }
        }
        if (p.hurtBy != null && p.hurtBy.isAlive() && p.tickCount - p.hurtAt < 200 && p.distanceFrom(p.hurtBy) < 12.0) {
            nearest = p.hurtBy;
        }
        Entity before = p.foe;
        p.foe = nearest;
        if (nearest == null) {
            return;
        }
        if (p.swimming()) {
            if (!p.fleeing() && p.distanceFrom(nearest) <= p.warnReach(nearest)) {
                p.flee(nearest.position());
            }
            return;
        }
        boolean fresh = before != nearest && p.tastedFoe != nearest.getId();
        if ((fresh || p.tickCount - p.tastedAt >= TASTE_AGAIN + p.getRandom().nextInt(TASTE_MORE + 1))
                && p.doing() == RockPythonEntity.CALM && !p.busy() && !p.fleeing() && p.onGround()) {
            p.setDoing(RockPythonEntity.FLICK);              // it stops and tastes the air at what it noticed
            p.tastedAt = p.tickCount;
            p.tastedFoe = nearest.getId();
        }
    }

    // --- fleeing ------------------------------------------------------------------------------------------------------

    /** Its flight: fast, into water if any is near, else well away from what it flees. */
    static final class FleeGoal extends Goal {
        private final RockPythonEntity p;
        @Nullable
        private Vec3 to;
        private boolean water;

        FleeGoal(RockPythonEntity p) {
            this.p = p;
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            return p.free() && p.fleeing() && !p.isDeadOrDying();
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public boolean canContinueToUse() {
            return canUse();
        }

        @Override
        public void start() {
            to = p.isInWater() ? null : water(p);           // (already in the water: away through it)
            water = to != null;
            if (to == null) {
                Vec3 from = p.fleeFrom == null ? p.position() : p.fleeFrom;
                to = awayFrom(p, from);
            }
            if (to == null) {
                p.fleeUntil = p.tickCount;
            }
        }

        @Override
        public void tick() {
            if (to == null) {
                return;
            }
            if (!p.mayMove()) {
                if (RockPythonEntity.coiledDoing(p.doing())) {
                    p.want(RockPythonEntity.CALM);           // out of a coil it unwinds first (its coil_out)
                    p.fleeUntil = Math.max(p.fleeUntil, p.tickCount + AFTER_COIL);   // (from its sleep that takes 5 s and more)
                } else if (!p.busy() && p.doing() != RockPythonEntity.CALM) {
                    p.setDoing(RockPythonEntity.CALM);       // (a flight cuts any other rest short)
                }
                return;
            }
            if (p.getNavigation().isDone()) {
                if (p.position().distanceTo(to) < 2.5 || water && p.isInWater()) {
                    p.fleeUntil = p.tickCount;               // there: safe
                    return;
                }
                if (!p.goTo(to.x, to.y, to.z, RockPythonEntity.FAST_SPEED)) {
                    p.fleeUntil = p.tickCount;
                }
            }
        }

        @Override
        public void stop() {
            p.getNavigation().stop();
            p.fleeUntil = Math.min(p.fleeUntil, p.tickCount);
            p.foe = null;
            to = null;
        }

        /**
         * A spot well away, never a few blocks off: the farthest from what it flees of a few tries; null if there is none.
         * On land each is lifted out of the ground onto it: picked at any height, only one at just the ground's own counted,
         * and one flight in thirty found none and was over before it began (BUGS 692).
         */
        @Nullable
        private static Vec3 awayFrom(RockPythonEntity p, Vec3 from) {
            Vec3 far = null;
            double best = -1;
            for (int i = 0; i < FLEE_TRIES && best < FLEE_FAR; i++) {
                Vec3 at = p.isInWater() ? DefaultRandomPos.getPosAway(p, 20, 7, from) : null;   // (through the water, if it can)
                if (at == null) {
                    at = LandRandomPos.getPosAway(p, 20, 7, from);
                }
                if (at != null && at.distanceTo(from) > best) {
                    best = at.distanceTo(from);
                    far = at;
                }
            }
            return far;
        }

        /** The nearest water's surface within {@link #FLEE_WATER} blocks (looked at in rings), or null. */
        @Nullable
        private static Vec3 water(RockPythonEntity p) {
            Level level = p.level();
            for (int r = 2; r <= FLEE_WATER; r += 2) {
                for (int i = 0; i < 16; i++) {
                    double a = i * Math.PI / 8;
                    int x = Mth.floor(p.getX() + Math.cos(a) * r), z = Mth.floor(p.getZ() + Math.sin(a) * r);
                    int y = GroundTop.y(level, x, z);
                    BlockPos at = new BlockPos(x, y, z);
                    if (level.getFluidState(at).is(FluidTags.WATER) || level.getFluidState(at.below()).is(FluidTags.WATER)) {
                        return Vec3.atBottomCenterOf(at);
                    }
                }
            }
            return null;
        }
    }

    // --- its warnings and strikes -------------------------------------------------------------------------------------

    /**
     * A foe within its warning reach (or what just hurt it, near): out on the ground it hisses at it, turned to face it,
     * and strikes when it comes within reach of its lunge; coiled, it rears up into its fortress, and a foe pressing right
     * up to the coil sends it off in its watchful retreat. After its second strike, or a foe that stays within its reach
     * too long, it flees; the foe gone a while and it relaxes (back into its coil if it was resting).
     */
    static final class ThreatGoal extends Goal {
        private final RockPythonEntity p;
        private int goneFor;
        private boolean retreat;

        ThreatGoal(RockPythonEntity p) {
            this.p = p;
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        private boolean pressed() {
            Entity f = p.foe;
            if (f == null || !f.isAlive()) {
                return false;
            }
            return p.distanceFrom(f) <= p.warnReach(f) || f == p.hurtBy && p.tickCount - p.hurtAt < 100;
        }

        @Override
        public boolean canUse() {
            return p.free() && !p.fleeing() && !p.isInWater() && !p.isDeadOrDying() && pressed();
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public boolean canContinueToUse() {
            return p.free() && !p.fleeing() && !p.isInWater() && !p.isDeadOrDying() && (p.foe != null || p.busy())
                    && (goneFor < CALM_AFTER || p.busy());
        }

        @Override
        public void start() {
            goneFor = 0;
            retreat = false;
            p.strikes = 0;
            p.warningSince = p.tickCount;
            p.getNavigation().stop();
        }

        @Override
        public void tick() {
            Entity f = p.foe;
            if (retreat) {                                   // the turret's watchful retreat played out: off it goes
                if (p.want(RockPythonEntity.CALM) && !p.busy()) {
                    p.flee(f != null ? f.position() : null);
                }
                return;
            }
            if (f == null || p.distanceFrom(f) > p.warnReach(f) + 2.0) {
                goneFor += 1;
                return;
            }
            goneFor = 0;
            double d = p.distanceFrom(f);
            boolean coiled = p.coilSpot() != null;
            if (coiled) {
                p.want(RockPythonEntity.TURRET);
                if (p.doing() == RockPythonEntity.TURRET && (d <= 1.0 + 0.6 * p.getScale() || p.tickCount - p.warningSince > WARN_MOST)) {
                    retreat = true;                          // right up to its coil, or there too long: it retreats watching
                    p.want(RockPythonEntity.CALM);
                }
                return;
            }
            byte doing = p.doing();
            if (p.atRest && doing == RockPythonEntity.CALM && !p.busy() && coilFits(p) || doing == RockPythonEntity.TURRET_IN) {
                p.want(RockPythonEntity.TURRET);             // lying still at its resting spot: it draws up into its fortress
                return;
            }
            boolean hurtNow = f == p.hurtBy && p.tickCount - p.hurtAt < 100;
            if (p.strikes < STRIKES && p.inStrikeReach(f) && !p.busy() && (doing == RockPythonEntity.HISS || doing == RockPythonEntity.CALM || hurtNow)
                    && doing != RockPythonEntity.STRIKE) {
                p.setDoing(RockPythonEntity.STRIKE);         // straight from its hiss: its S-coil is its strike's spring
                p.strikes++;
                return;
            }
            if (p.strikes >= STRIKES && !p.busy() || p.tickCount - p.warningSince > WARN_MOST && !p.busy()) {
                p.flee(f.position());
                return;
            }
            if (p.want(RockPythonEntity.HISS) || doing == RockPythonEntity.HISS_IN) {
                face(f);
            }
        }

        /** Turns its head toward the foe a little a tick (its body follows the way its head swings). */
        private void face(Entity f) {
            float want = (float) (Mth.atan2(f.getZ() - p.getZ(), f.getX() - p.getX()) * Mth.RAD_TO_DEG) - 90.0F;
            float now = p.getYRot();
            p.setYRot(now + Mth.clamp(Mth.wrapDegrees(want - now), -FACE_TURN, FACE_TURN));
        }

        @Override
        public void stop() {
            p.warningSince = -1;
            p.strikes = 0;
            retreat = false;
            if (p.doing() == RockPythonEntity.HISS) {
                p.want(RockPythonEntity.CALM);               // relaxed: its hiss out (a turret is left to its day: back into its coil)
            }
        }
    }

    // --- its day ------------------------------------------------------------------------------------------------------

    /**
     * Its day: it goes to a spot for the part of the day it is in (a sunny one to bask, a shady one in the heat, an ambush
     * spot in the evening and night), tastes the air as it stops, coils if the ground there takes its coil, rests till the
     * part of the day is over (an ambush: one to four minutes), uncoils, yawns after a long rest and goes on.
     */
    static final class DayGoal extends Goal {
        private enum Phase {
            GO, ARRIVE, REST, WAKE
        }

        private final RockPythonEntity p;
        private Phase phase = Phase.GO;
        private Part part = Part.OUT;
        @Nullable
        private Vec3 target;
        /** Where its head lay as it came to rest. */
        private Vec3 restAt = Vec3.ZERO;
        private int tries, straighten, restFrom, restUntil, wakeAt;
        private boolean coiling, yawned;

        DayGoal(RockPythonEntity p) {
            this.p = p;
            setFlags(EnumSet.of(Flag.MOVE));
        }

        @Override
        public boolean canUse() {
            return p.free() && !p.isDeadOrDying();
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public boolean canContinueToUse() {
            return canUse();
        }

        private void restart() {
            // a rest broken by a warning goes on where it was (back into its coil), if its part of the day is not over and it
            // lies there still (a flight or a hunt took it off: a new spot, never coiled wherever it stopped, afloat even)
            if (phase == Phase.REST && stillThere() && part == partFor(p) && (part != Part.OUT || p.tickCount < restUntil)) {
                return;
            }
            plan();
        }

        private boolean stillThere() {
            RockPythonEntity.Coil c = p.coilSpot();
            Vec3 head = c != null ? c.head(p.getScale()) : p.position();   // (coiled, its box is on the coil's middle)
            return HomeGroup.flat(head, restAt.x, restAt.z) < 1.5;
        }

        @Override
        public void stop() {
            p.getNavigation().stop();
            p.setProwl(false);
        }

        @Override
        public void start() {
            restart();
        }

        /** Picks where to go for the part of the day it is in, and sets off. */
        private void plan() {
            part = partFor(p);
            target = pick(part);
            if (target == null) {
                target = LandRandomPos.getPos(p, 10, 4);
            }
            if (target == null) {
                target = p.position();
            }
            tries = 0;
            straighten = 0;
            yawned = false;
            wakeAt = 0;
            phase = Phase.GO;
        }

        @Override
        public void tick() {
            p.atRest = phase == Phase.ARRIVE || phase == Phase.REST;
            switch (phase) {
                case GO -> go();
                case ARRIVE -> arrive();
                case REST -> rest();
                case WAKE -> wake();
            }
        }

        private void go() {
            if (!p.mayMove()) {
                if (!p.busy() && p.doing() != RockPythonEntity.CALM) {
                    p.want(RockPythonEntity.CALM);           // out of its coil or its hiss first
                }
                return;
            }
            double left = Math.sqrt(p.distanceToSqr(target.x, p.getY(), target.z));
            boolean creep = part == Part.OUT && left < CREEP * Math.max(0.6, p.getScale());
            p.setProwl(creep);
            double pace = creep ? RockPythonEntity.PROWL_SPEED : p.isInWater() ? RockPythonEntity.SWIM_SPEED : RockPythonEntity.SLITHER_SPEED;
            p.pace = pace;
            if (p.getNavigation().isDone()) {
                if (left < 2.5 || tries++ > 3) {
                    p.setProwl(false);
                    p.setDoing(RockPythonEntity.FLICK);      // stopped somewhere new: it tastes the air
                    phase = Phase.ARRIVE;
                    return;
                }
                p.goTo(target.x, target.y, target.z, pace);
            }
        }

        private void arrive() {
            if (p.busy() || p.doing() != RockPythonEntity.CALM) {
                return;
            }
            if (p.isInWater()) {                             // (never rests afloat: on to land)
                plan();
                return;
            }
            coiling = coilFits(p);
            if (!coiling && straighten < 2) {
                // the ground behind its head does not take its coil: on a little way straight, its body straightening
                straighten++;
                float r = p.getYRot() * Mth.DEG_TO_RAD;
                double on = 3.0 * p.getScale() + 1.0;
                target = new Vec3(p.getX() - Mth.sin(r) * on, p.getY(), p.getZ() + Mth.cos(r) * on);
                tries = 0;
                phase = Phase.GO;
                return;
            }
            restAt = p.position();
            restFrom = p.tickCount;
            restUntil = p.tickCount + AMBUSH + p.getRandom().nextInt(AMBUSH_MORE + 1);
            phase = Phase.REST;
        }

        private void rest() {
            if (coiling) {
                // full, its shade rest is sleep (Neon's cinnamon-roll bun); else its coil
                p.want(part == Part.SHADE && p.hunt.full() ? RockPythonEntity.SLEEP : RockPythonEntity.COILED);
            } else if (p.doing() != RockPythonEntity.CALM && !p.busy()) {
                p.want(RockPythonEntity.CALM);
            }
            boolean over = part != partFor(p) || part == Part.OUT && p.tickCount >= restUntil;
            if (over && wakeAt == 0) {
                wakeAt = p.tickCount + p.getRandom().nextInt(601);   // not every python at the stroke of the hour
            }
            if (wakeAt != 0 && p.tickCount >= wakeAt) {
                phase = Phase.WAKE;
            }
        }

        private void wake() {
            if (!p.want(RockPythonEntity.CALM) || p.busy()) {
                return;
            }
            if (coiling && !yawned && p.tickCount - restFrom >= LONG_REST) {
                yawned = true;
                p.setDoing(RockPythonEntity.YAWN);           // a long rest over: it sets its jaws before it goes
                return;
            }
            plan();
        }

        /** A spot for this part of the day, or null: sunny and open to bask, shaded in the heat, an ambush spot out. */
        @Nullable
        private Vec3 pick(Part part) {
            Level level = p.level();
            boolean far = p.home != null && p.blockPosition().distSqr(p.home) > RANGE * RANGE;
            boolean byWater = part == Part.OUT && p.getRandom().nextDouble() < TO_WATER;
            Vec3 fallback = null;
            for (int i = 0; i < 20; i++) {
                Vec3 at;
                if (far) {
                    at = LandRandomPos.getPosTowards(p, 24, 7, Vec3.atBottomCenterOf(p.home));
                } else {
                    int reach = part == Part.BASK ? 12 : part == Part.SHADE ? 20 : OUT_FAR;
                    at = LandRandomPos.getPos(p, reach, 6);
                }
                if (at == null) {
                    continue;
                }
                BlockPos pos = BlockPos.containing(at);
                if (part == Part.OUT && !far && Math.sqrt(p.distanceToSqr(at)) < OUT_NEAR || !level.getFluidState(pos).isEmpty()) {
                    continue;
                }
                boolean good = switch (part) {
                    case BASK -> level.canSeeSky(pos.above());
                    case SHADE -> shaded(level, pos);
                    case OUT -> !byWater || nearWater(level, pos);
                };
                if (good) {
                    return at;
                }
                if (fallback == null) {
                    fallback = at;
                }
            }
            return fallback;
        }

        /** Under a tree's leaves (within 10 blocks over it) or in tall cover (the hare's cover). */
        private static boolean shaded(Level level, BlockPos pos) {
            if (level.getBlockState(pos).is(com.antcolonies.savanna.registry.SavannaTags.HARE_COVER)) {
                return true;
            }
            for (int up = 1; up <= 10; up++) {
                if (level.getBlockState(pos.above(up)).is(BlockTags.LEAVES)) {
                    return true;
                }
            }
            return false;
        }

        private static boolean nearWater(Level level, BlockPos pos) {
            for (BlockPos q : BlockPos.betweenClosed(pos.offset(-BY_WATER, -1, -BY_WATER), pos.offset(BY_WATER, 0, BY_WATER))) {
                if (level.getFluidState(q).is(FluidTags.WATER)) {
                    return true;
                }
            }
            return false;
        }
    }

    /**
     * Whether the ground behind its head takes its coil: where the coil's middle would be (the model's middle, its box
     * then moves there) and a coil's reach round it, the ground within a little of level with where its head lies, dry,
     * with room over it.
     */
    static boolean coilFits(RockPythonEntity p) {
        Level level = p.level();
        RockPythonEntity.Coil c = p.middleNow();
        double reach = 1.1 * p.getScale();
        int head = Mth.floor(p.getY() + 0.01);
        double[][] at = {{0, 0}, {reach, 0}, {-reach, 0}, {0, reach}, {0, -reach}};
        for (double[] o : at) {
            int x = Mth.floor(c.x() + o[0]), z = Mth.floor(c.z() + o[1]);
            int y = GroundTop.y(level, x, z);
            if (Math.abs(y - head) > 0) {
                return false;
            }
            BlockPos pos = new BlockPos(x, y, z);
            if (!level.getFluidState(pos).isEmpty() || !level.getFluidState(pos.below()).isEmpty()   // (water's top counts as ground)
                    || !level.getBlockState(pos).getCollisionShape(level, pos).isEmpty()) {
                return false;
            }
        }
        return true;
    }
}
