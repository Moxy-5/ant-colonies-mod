package com.antcolonies.savanna.animal;

import com.antcolonies.colony.LandReady;
import com.antcolonies.savanna.block.ground.Turf;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;

import javax.annotation.Nullable;

import com.antcolonies.colony.GroundTop;

import net.minecraft.core.BlockPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.GoalSelector;
import net.minecraft.world.entity.ai.util.LandRandomPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * The impala's day (2026-12-04, {@code docs/plans/impala-game.md}; every number my pick, fun first, inspired by the real
 * impala): it watches (every few ticks, {@link #look}), the first to see danger snorts, the herd explodes when it comes
 * on and meets again; by day it grazes with one head always up, drinks at late morning with a watcher and rests in the
 * midday shade in turns; at night it lies in the open, one standing at a time. Its fawn keeps to its mother and does as
 * she does. Highest first: swimming, the flight, watching, the fawn with its mother, the night, drinking, midday,
 * grazing. Every clip plays for a reason (the user's rule: no dice).
 */
final class ImpalaGoals {
    private ImpalaGoals() {
    }

    /** How far from its home its herd grazes before the leader turns back (blocks), and how far it looks for water and shade. */
    static final double HOME_RANGE = 48.0;
    static final int WATER_REACH = 64, SHADE_REACH = 32, OPEN_REACH = 24;
    /**
     * A grazing leader with no fresh grass within the first walks toward the nearest within the second (2026-12-19, the gold
     * grass plains: green patches about 40 blocks apart in gold grass no grazer eats; my picks).
     */
    static final int GRASS_HERE = 4, GRASS_REACH = 24;
    /** Its watch is looked at this often (ticks). */
    static final int LOOK_EVERY = 4;
    /** With its head down it sees this share of its reach (its ears still hear): the herd's head up sees for it. */
    static final double HEAD_DOWN_SIGHT = 0.6;
    /** A snort is heard this far (blocks); no second snort within this many ticks; a heard alarm keeps it wary this long. */
    static final double SNORT_HEARD = 24.0;
    static final int SNORT_QUIET = 200, HEARD_FOR = 100;
    /** Flies within this many blocks make it flick its ears, every this many ticks while they stay. */
    static final double FLIES_NEAR = 4.0;
    static final int FLICK_EVERY = 60;
    /** One head always up among the grown mates this near (blocks), looked at this often (ticks). */
    static final double HEADS_NEAR = 12.0;
    static final int HEADS_EVERY = 20;
    /** Its herd mates graze this far apart round the leader (blocks, a sunflower's spacing). */
    static final double GRAZE_APART = 2.5;
    /** The night's spot is open ground: no tree or bush higher than this over the ground within {@link #OPEN_CLEAR} blocks. */
    static final int OPEN_CLEAR = 6, OPEN_TALL = 2;
    /** At night, one stands watch at a time, each this long (ticks: a minute); at midday they swap lying and standing this often. */
    static final int NIGHT_WATCH = 1200, SHADE_SWAP = 2400;
    /** Its mates drink at banks within this many blocks of the leader's (2 or more blocks apart). */
    static final int SHORE_REACH = 8;

    static void register(ImpalaEntity i, GoalSelector goals) {
        goals.addGoal(0, new FloatGoal(i));
        goals.addGoal(1, new FleeGoal(i));
        goals.addGoal(1, new LeaveWaterGoal(i));
        ImpalaRams.register(i, goals);                   // (the rams' goals first among their equals: a spar is not broken off to watch)
        goals.addGoal(2, new WatchGoal(i));
        goals.addGoal(3, new HideGoal(i));
        goals.addGoal(3, new VisitFawnGoal(i));
        goals.addGoal(3, new KeepToMotherGoal(i));
        goals.addGoal(4, new NightGoal(i));
        goals.addGoal(5, new DrinkGoal(i));
        goals.addGoal(6, new MiddayGoal(i));
        goals.addGoal(7, new GrazeGoal(i));
    }

    /** Whether it acts on its own (grown or a teen, or a fawn with no mother left or cut off from her): the day's goals are its own. */
    static boolean onItsOwn(ImpalaEntity i) {
        return !i.fawn() || i.keeping.aside(i) || i.mother() == null;
    }

    /**
     * Its watch (the server, every {@link #LOOK_EVERY} ticks): the danger nearest for its reach that it notices
     * ({@link ImpalaEntity#noticeReach}, less with its head down) is what it is wary of, or what a herd mate snorted at;
     * the first to see a danger snorts (its herd within {@link #SNORT_HEARD} hears it and looks); any danger inside its
     * flight reach makes the herd explode. Its ears flick at flies, at rain starting and at a mate's snort.
     */
    static void look(ImpalaEntity i) {
        boolean rained = i.isInWaterOrRain() && !i.isInWater();
        if (rained && !i.wasRainedOn && i.doing() == ImpalaEntity.CALM && !i.walking() && !i.hidden()) {
            i.setDoing(ImpalaEntity.EAR_FLICK);
        }
        i.wasRainedOn = rained;
        if ((i.tickCount + i.getId()) % LOOK_EVERY != 0) {
            return;
        }
        Entity seen = null;
        double best = Double.MAX_VALUE;
        Entity runFrom = null;
        double runBest = Double.MAX_VALUE;
        double sight = i.headDown() ? HEAD_DOWN_SIGHT : 1.0;
        for (Entity e : i.level().getEntities(i, i.getBoundingBox().inflate(32.0, 10.0, 32.0), ImpalaEntity::danger)) {
            double d = i.distanceTo(e);
            double notice = i.noticeReach(e) * sight;
            if (d < notice && d / notice < best) {
                best = d / notice;
                seen = e;
            }
            double flee = i.hidden() ? Math.min(ImpalaEntity.BOLT_REACH, i.fleeReach(e)) : i.fleeReach(e);
            if (d < flee && d < runBest) {
                runBest = d;
                runFrom = e;
            }
        }
        Entity wary = seen;
        boolean heard = i.alarm != null && i.alarm.isAlive() && i.tickCount - i.alarmAt < HEARD_FOR && i.distanceTo(i.alarm) < 48.0;
        if (wary == null && heard) {
            wary = i.alarm;                                  // a mate's snort: it looks where the herd looks
        }
        if (wary != null) {
            i.waryLast = i.tickCount;
            i.watchUntil = Math.max(i.watchUntil, i.tickCount + 100);
        }
        i.wary = wary;
        // the first to see it snorts and stamps (not a fawn; not when a mate snorted lately)
        if (seen != null && !i.fawn() && !i.fleeing() && runFrom == null && i.tickCount - i.snortedAt > SNORT_QUIET
                && i.tickCount - i.alarmAt > SNORT_QUIET) {
            i.snortDue = true;
            i.snortedAt = i.tickCount;
            for (ImpalaEntity m : i.herd()) {
                if (m.distanceTo(i) < SNORT_HEARD) {
                    m.alarm = seen;
                    m.alarmAt = m.tickCount;
                    if (m.doing() == ImpalaEntity.CALM && !m.walking() && m.free()) {
                        m.setDoing(ImpalaEntity.EAR_FLICK);  // its ears go to the snort
                    }
                }
            }
        }
        if (runFrom != null) {
            if (i.hidden()) {
                i.endHiding();                               // found: up and away to its mother, its hiding over
            }
            if (!i.fleeing()) {
                i.flee(runFrom, null);
            } else {
                if (i.fright == null) {
                    i.fright = runFrom;                      // ran from a hit: now from what it sees
                }
                i.fleeUntil = Math.max(i.fleeUntil, i.tickCount + LOOK_EVERY * 5);   // still on its heels: it keeps running
            }
        }
        // flies about it: its ears flick them off, every few seconds while they stay (standing still only)
        if ((i.tickCount + i.getId()) % FLICK_EVERY == 0 && i.doing() == ImpalaEntity.CALM && !i.walking()
                && !i.level().getEntitiesOfClass(FlyCloudEntity.class, i.getBoundingBox().inflate(FLIES_NEAR)).isEmpty()) {
            i.setDoing(ImpalaEntity.EAR_FLICK);
        }
    }

    // --- the flight ---------------------------------------------------------------------------------------------------

    /**
     * The explosion ({@link ImpalaEntity#flee}): up off the ground at once, its high bounds along its own way (white rump
     * flashing), then a gallop out to {@link ImpalaEntity#SCATTER} blocks from the danger, then to its spot by where the
     * herd meets ({@link ImpalaEntity#meet}); a danger still on its heels sends it straight away again. A fawn runs at its
     * mother's heels, bounding as she bounds.
     */
    static final class FleeGoal extends Goal {
        private static final int BOUNDS = 0, OUT = 1, REGROUP = 2;
        private final ImpalaEntity i;
        private int stage, since, repath;
        private final Leg leg = new Leg();

        FleeGoal(ImpalaEntity i) {
            this.i = i;
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            return i.free() && i.fleeing();
        }

        @Override
        public boolean canContinueToUse() {
            return canUse();
        }

        @Override
        public void start() {
            go(BOUNDS);
            lastFrom = null;
            i.getNavigation().stop();
        }

        @Nullable
        private Vec3 lastFrom;

        /** Whether what it runs from is coming at it (over 1 block a second toward it since last tick): a chase. */
        private boolean coming(Vec3 from) {
            boolean on = false;
            if (lastFrom != null && i.fright != null && i.fright.isAlive()) {
                double mx = from.x - lastFrom.x, mz = from.z - lastFrom.z;
                double tx = i.getX() - from.x, tz = i.getZ() - from.z, len = Math.sqrt(tx * tx + tz * tz);
                on = len > 1.0E-3 && (mx * tx + mz * tz) / len > 0.05;
            }
            lastFrom = from;
            return on;
        }

        @Override
        public void tick() {
            if (!i.onFeet()) {
                return;                                      // up first
            }
            ImpalaEntity m = i.fawn() ? i.mother() : null;
            if (m != null && m.fleeing() && m.distanceTo(i) < 32.0) {
                i.setPronking(m.pronking());                // at her heels, bounding as she bounds
                if (--repath <= 0) {
                    repath = 5;
                    i.getNavigation().moveTo(m, i.speedFor(m.pronking() ? ImpalaEntity.PRONK_PACE : ImpalaEntity.GALLOP_PACE));
                }
                return;
            }
            Vec3 from = from();
            if (from == null) {
                i.fleeUntil = i.tickCount;
                return;
            }
            boolean coming = coming(from);
            double dist = HomeGroup.flat(from, i.getX(), i.getZ());
            if (stage == REGROUP && (onItsHeels() || coming && dist < ImpalaEntity.SCATTER)) {
                // still coming: straight away again at a gallop
                i.fleeYaw = (float) (Mth.atan2(i.getZ() - from.z, i.getX() - from.x) * Mth.RAD_TO_DEG) - 90.0F;
                go(OUT);
            }
            switch (stage) {
                case BOUNDS -> {
                    if (!i.pronking()) {
                        since = i.tickCount;                 // its bounds count from its first one (up off the ground first)
                    }
                    i.setPronking(true);
                    run(ImpalaEntity.PRONK_PACE);
                    if (i.tickCount - since >= i.bounds * ImpalaEntity.BOUND_TICKS) {
                        i.setPronking(false);
                        go(OUT);
                    }
                }
                case OUT -> {
                    i.setPronking(false);
                    run(ImpalaEntity.GALLOP_PACE);
                    if (dist >= ImpalaEntity.SCATTER && !coming || i.tickCount - since > 160) {
                        go(REGROUP);                         // out of reach and no longer chased (or stuck): to the herd
                    }
                }
                default -> {
                    Vec3 spot = meetSpot();
                    if (spot == null || HomeGroup.flat(spot, i.getX(), i.getZ()) <= 2.0 || leg.gaveUp()) {
                        i.fleeUntil = i.tickCount;           // with the herd again: it stops and looks back
                        return;
                    }
                    boolean near = HomeGroup.flat(from, i.getX(), i.getZ()) < ImpalaEntity.SCATTER;
                    leg.step(i, spot, near ? ImpalaEntity.GALLOP_PACE : ImpalaEntity.TROT_PACE);
                }
            }
        }

        @Override
        public void stop() {
            i.getNavigation().stop();
            i.setPronking(false);
            i.watchUntil = i.tickCount + ImpalaEntity.WATCH_AFTER;
            i.fleeUntil = Math.min(i.fleeUntil, i.tickCount);
        }

        private void go(int next) {
            stage = next;
            since = i.tickCount;
            repath = 0;
            leg.reset();
            if (next == REGROUP) {
                i.getNavigation().stop();                    // the flight's leg dropped: its walk to the meeting place next
            }
        }

        /** What it runs from: the danger where it is now, else where it was. */
        @Nullable
        private Vec3 from() {
            return i.fright != null && i.fright.isAlive() ? i.fright.position() : i.frightFrom;
        }

        private boolean onItsHeels() {
            return i.fright != null && i.fright.isAlive() && i.distanceTo(i.fright) < i.fleeReach(i.fright);
        }

        /**
         * Along its own way at this pace: a leg of 12 blocks at a time, straight ahead (a random leg up to 90 degrees off,
         * as Minecraft's own, sent it zigzagging at half its gallop and let a running player cut across to it).
         */
        private void run(double pace) {
            if (--repath > 0 && !i.getNavigation().isDone()) {
                return;
            }
            repath = 10;
            Vec3 to = clearAhead(i, i.fleeYaw, 12.0);
            i.getNavigation().moveTo(to.x, to.y, to.z, i.speedFor(pace));
        }

        /** Its own spot by where the herd meets: the meeting place, its place in the order out round it. */
        @Nullable
        private Vec3 meetSpot() {
            if (i.meet == null) {
                return null;
            }
            int r = i.place();
            return i.meet.add(HomeGroup.offset(r, 2.2 * Math.sqrt(r)));
        }
    }

    /**
     * Calm and in water with nowhere it is going (a flight that ended in a river): it goes out to the nearest dry ground
     * within {@link #BANK_REACH}. A way that crosses water is never broken off (review R20-9).
     */
    static final class LeaveWaterGoal extends Goal {
        private static final int BANK_REACH = 32, LOOK_AGAIN = 40;
        private final ImpalaEntity i;
        private final Leg leg = new Leg();
        @Nullable
        private Vec3 to;
        private int lookAt;

        LeaveWaterGoal(ImpalaEntity i) {
            this.i = i;
            setFlags(EnumSet.of(Flag.MOVE));
        }

        private boolean calm() {
            return i.free() && !i.fleeing() && i.wary == null && i.spar == null;
        }

        @Override
        public boolean canUse() {
            if (!i.isInWater() || !calm() || !i.getNavigation().isDone() || i.tickCount < lookAt) {
                return false;
            }
            lookAt = i.tickCount + LOOK_AGAIN;
            BlockPos bank = openSpot(i.level(), i.blockPosition(), BANK_REACH, 0);
            to = bank == null ? null : Vec3.atBottomCenterOf(bank);
            return to != null;
        }

        @Override
        public boolean canContinueToUse() {
            return to != null && calm() && !leg.gaveUp() && HomeGroup.flat(to, i.getX(), i.getZ()) > 1.0;
        }

        @Override
        public void start() {
            leg.reset();
        }

        @Override
        public void tick() {
            if (to != null && i.onFeet()) {
                leg.step(i, to, ImpalaEntity.TROT_PACE);
            }
        }

        @Override
        public void stop() {
            i.getNavigation().stop();
            to = null;
        }
    }

    // --- watching -----------------------------------------------------------------------------------------------------

    /**
     * Watching: something it has noticed or a mate snorted at, or the look back after a flight (20 s after nothing more is
     * seen). It gets up and stands tall, ears forward ({@code mood_alert}), facing it; the first to see it snorts and
     * stamps first ({@code snort_alarm}); a fawn goes to its mother's side first.
     */
    static final class WatchGoal extends Goal {
        private final ImpalaEntity i;

        WatchGoal(ImpalaEntity i) {
            this.i = i;
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            return i.free() && !i.fleeing() && !i.hidden() && (i.wary != null || i.tickCount < i.watchUntil);
        }

        @Override
        public boolean canContinueToUse() {
            return canUse();
        }

        @Override
        public void start() {
            i.getNavigation().stop();
        }

        @Override
        public void tick() {
            ImpalaEntity mother = i.fawn() ? i.mother() : null;
            if (mother != null && !i.keeping.aside(i) && mother.distanceTo(i) > 2.5) {
                if (i.onFeet() && i.keeping.lookAgain(i, 20)) {
                    i.getNavigation().moveTo(mother, i.speedFor(ImpalaEntity.TROT_PACE));
                }
                return;
            }
            i.getNavigation().stop();
            if (!i.standUp()) {
                return;
            }
            Vec3 at = i.rustle() != null ? i.rustle() : i.wary != null ? i.wary.position() : i.fright != null && i.fright.isAlive() ? i.fright.position() : i.frightFrom;
            if (at != null) {
                i.getLookControl().setLookAt(at.x, at.y + 1.0, at.z, 30.0F, 30.0F);   // its body turns to face it, a little at a time
            }
            if (ImpalaEntity.oneShot(i.doing()) && !i.playedOut()) {
                return;                                      // its snort or ear flick plays out
            }
            if (i.snortDue) {
                i.snortDue = false;
                i.setDoing(ImpalaEntity.SNORT_ALARM);
                return;
            }
            i.setDoing(ImpalaEntity.MOOD_ALERT);
        }

        @Override
        public void stop() {
            i.snortDue = false;
            if (i.doing() == ImpalaEntity.MOOD_ALERT) {
                i.setDoing(ImpalaEntity.CALM);
            }
        }
    }

    // --- the fawn with its mother -------------------------------------------------------------------------------------

    /**
     * A fawn with its mother: it keeps to its own spot at her side (its place among the herd's fawns by the golden angle,
     * 1.5 blocks out), trotting to catch up when it falls behind, and does as she does: grazing, a sip beside her at the
     * water, lying down, standing. Cut off from her it steps aside for a while and has its own day where it is
     * ({@link com.antcolonies.animal.Nearing}).
     */
    static final class KeepToMotherGoal extends Goal {
        private final ImpalaEntity i;
        @Nullable
        private ImpalaEntity mother;

        KeepToMotherGoal(ImpalaEntity i) {
            this.i = i;
            setFlags(EnumSet.of(Flag.MOVE));
        }

        @Override
        public boolean canUse() {
            if (!i.free() || !i.fawn() || i.hidden() || i.keeping.aside(i)) {
                return false;
            }
            mother = i.mother();
            return mother != null;
        }

        @Override
        public boolean canContinueToUse() {
            if ((i.tickCount + i.getId()) % 20 == 0) {
                mother = i.mother();
            }
            return i.free() && i.fawn() && !i.hidden() && !i.keeping.aside(i) && mother != null && mother.isAlive();
        }

        @Override
        public void start() {
            i.keeping.reset();
        }

        @Override
        public void tick() {
            ImpalaEntity m = mother;
            if (m == null) {
                return;
            }
            Vec3 spot = m.position().add(HomeGroup.offset(i.place(), 1.5));
            double off = HomeGroup.flat(spot, i.getX(), i.getZ());
            boolean moving = m.walking();
            if (off > (moving ? 1.2 : 2.5)) {
                if (!i.onFeet()) {
                    return;
                }
                if (i.keeping.givesUp(i, spot)) {
                    return;                                  // no way to her: its own day for a while
                }
                if (i.keeping.lookAgain(i, 20)) {
                    // her real pace (blocks a second) and a little more to close up; far behind, a trot
                    double herPace = m.stride() * 20.0 * 1.15;
                    double pace = off > 8.0 ? ImpalaEntity.TROT_PACE : Math.max(ImpalaEntity.WALK_PACE, herPace);
                    i.getNavigation().moveTo(spot.x, m.getY(), spot.z, i.speedFor(pace));
                }
                return;
            }
            i.keeping.reset();
            i.getNavigation().stop();
            String hers = m.clipMap.startsIn(ImpalaEntity.DOING_CLIPS[m.doing()]);
            String into = m.clipMap.endsIn(ImpalaEntity.DOING_CLIPS[m.doing()]);
            if (hers.equals("lying") || into.equals("lying")) {
                i.want(ImpalaEntity.REST);
            } else if (hers.equals("grazing") || into.equals("grazing")) {
                i.want(ImpalaEntity.GRAZE_LOOP);
            } else if (m.doing() == ImpalaEntity.DRINK && waterAtJaws(i)) {
                i.want(ImpalaEntity.DRINK);
            } else if (i.standStill() && !m.walking()) {
                i.getLookControl().setLookAt(m.getX(), m.getEyeY(), m.getZ(), 10.0F, 10.0F);
            }
        }

        @Override
        public void stop() {
            i.getNavigation().stop();
        }
    }

    // --- the hidden newborn (step 2, part B) ------------------------------------------------------------------------

    /**
     * Where a newborn lies hidden: the nearest tall grass or large fern within {@code reach} it can lie in, else the
     * nearest short grass or fern, else where it was born.
     */
    static BlockPos hidingPlace(Level level, BlockPos born, int reach) {
        BlockPos tall = null, low = null;
        double tallD = Double.MAX_VALUE, lowD = Double.MAX_VALUE;
        for (int dx = -reach; dx <= reach; dx++) {
            for (int dz = -reach; dz <= reach; dz++) {
                for (int dy = -1; dy <= 1; dy++) {
                    BlockPos p = born.offset(dx, dy, dz);
                    double d = dx * dx + dz * dz;
                    if (d > reach * reach || !LandReady.at(level, p)) {
                        continue;
                    }
                    BlockState s = level.getBlockState(p);
                    boolean isTall = Grazing.tall(s)
                            && s.getValue(net.minecraft.world.level.block.DoublePlantBlock.HALF) == net.minecraft.world.level.block.state.properties.DoubleBlockHalf.LOWER;
                    boolean isLow = Grazing.low(s);
                    if (!(isTall || isLow) || !footing(level, p)) {
                        continue;
                    }
                    if (isTall && d < tallD) {
                        tallD = d;
                        tall = p;
                    } else if (isLow && d < lowD) {
                        lowD = d;
                        low = p;
                    }
                }
            }
        }
        return tall != null ? tall.immutable() : low != null ? low.immutable() : born.immutable();
    }

    /**
     * A newborn's first day (real impala fawns lie out, hidden in the grass, while their mothers graze off): it walks to
     * its hiding place and lies there, still (Neon's {@code hide} asked for; {@code rest} stands in); in a herd's
     * explosion it stays down, only something within {@link ImpalaEntity#BOLT_REACH} sends it up and running
     * ({@link #look}). When its mother comes to it ({@link VisitFawnGoal}) it gets up and stands at her flank (Neon's
     * {@code suckle} asked for), then lies down again where it was.
     */
    static final class HideGoal extends Goal {
        private final ImpalaEntity i;
        private final Leg leg = new Leg();

        HideGoal(ImpalaEntity i) {
            this.i = i;
            setFlags(EnumSet.of(Flag.MOVE));
        }

        @Override
        public boolean canUse() {
            return i.free() && i.hidden();
        }

        @Override
        public boolean canContinueToUse() {
            return canUse();
        }

        @Override
        public void start() {
            leg.reset();
        }

        @Override
        public void tick() {
            BlockPos spot = i.hideSpot();
            if (spot == null) {
                return;
            }
            ImpalaEntity m = i.mother();
            if (m != null && m.nursing() && m.distanceTo(i) < 6.0) {
                // its mother is here: up, and to her flank (her left side, a little behind her middle), facing her way
                float yaw = m.getYRot() * Mth.DEG_TO_RAD;
                double side = 0.7 * m.getScale(), back = 0.2 * m.getScale();
                Vec3 at = new Vec3(m.getX() + Mth.cos(yaw) * side + Mth.sin(yaw) * back, m.getY(), m.getZ() + Mth.sin(yaw) * side - Mth.cos(yaw) * back);
                if (!i.onFeet()) {
                    return;
                }
                if (HomeGroup.flat(at, i.getX(), i.getZ()) > 0.4) {
                    leg.step(i, at, ImpalaEntity.WALK_PACE * 0.6);
                    return;
                }
                i.getNavigation().stop();
                face(i, m.position().add(-Mth.sin(yaw) * 4.0, 0, Mth.cos(yaw) * 4.0));
                return;
            }
            Vec3 bed = Vec3.atBottomCenterOf(spot);
            if (HomeGroup.flat(bed, i.getX(), i.getZ()) > 0.6 && !leg.gaveUp()) {
                if (i.onFeet()) {
                    leg.step(i, bed, ImpalaEntity.WALK_PACE * 0.6);
                }
                return;
            }
            if (leg.gaveUp()) {
                i.hideSpot = i.blockPosition();              // no way to that grass: it hides where it stands
            }
            leg.reset();
            i.getNavigation().stop();
            i.want(ImpalaEntity.REST);
        }

        @Override
        public void stop() {
            i.getNavigation().stop();
        }
    }

    /**
     * A mother's visit to her hidden fawn: every {@link ImpalaEntity#VISIT_EVERY} ticks (not while running) she walks to it
     * and stands there {@link ImpalaEntity#NURSE_TICKS} while it stands at her flank, then goes back to her day.
     */
    static final class VisitFawnGoal extends Goal {
        private final ImpalaEntity i;
        private final Leg leg = new Leg();
        @Nullable
        private ImpalaEntity fawn;

        VisitFawnGoal(ImpalaEntity i) {
            this.i = i;
            setFlags(EnumSet.of(Flag.MOVE));
        }

        @Override
        public boolean canUse() {
            if (!i.free() || i.fleeing() || i.tickCount < i.nextVisit) {
                return false;
            }
            fawn = i.hiddenFawn();
            return fawn != null;
        }

        @Override
        public boolean canContinueToUse() {
            return i.free() && !i.fleeing() && fawn != null && fawn.isAlive() && fawn.hidden()
                    && (i.visitUntil < 0 || i.tickCount < i.visitUntil) && !leg.gaveUp();
        }

        @Override
        public void start() {
            leg.reset();
            i.visitUntil = -1;
        }

        @Override
        public void tick() {
            if (fawn == null || fawn.hideSpot() == null) {
                return;
            }
            Vec3 bed = Vec3.atBottomCenterOf(fawn.hideSpot());
            if (i.visitUntil < 0) {
                // to its side: her middle 1.2 blocks off the bed, on her way in
                Vec3 off = new Vec3(i.getX() - bed.x, 0, i.getZ() - bed.z);
                Vec3 at = off.lengthSqr() < 1.0E-4 ? bed : bed.add(off.normalize().scale(1.2 * i.getScale()));
                if (HomeGroup.flat(at, i.getX(), i.getZ()) > 0.8) {
                    if (i.onFeet()) {
                        leg.step(i, at, ImpalaEntity.WALK_PACE);
                    }
                    return;
                }
                i.visitUntil = i.tickCount + ImpalaEntity.NURSE_TICKS;
            }
            i.getNavigation().stop();
            if (i.standStill()) {
                i.getLookControl().setLookAt(fawn.getX(), fawn.getEyeY(), fawn.getZ(), 10.0F, 10.0F);
            }
        }

        @Override
        public void stop() {
            i.getNavigation().stop();
            i.visitUntil = -1;
            i.nextVisit = i.tickCount + ImpalaEntity.VISIT_EVERY;
        }
    }

    // --- the night ----------------------------------------------------------------------------------------------------

    /**
     * The night (18:30 to 6:00) in the open, where a lion is seen coming (real impala sleep away from cover): the leader
     * picks open ground near it (no tree or bush within {@link #OPEN_CLEAR} blocks) once a night; each lies on its own spot
     * round it, about 2 blocks apart; one stands watch at a time, in turns of a minute.
     */
    static final class NightGoal extends Goal {
        private final ImpalaEntity i;
        private final Leg leg = new Leg();

        NightGoal(ImpalaEntity i) {
            this.i = i;
            setFlags(EnumSet.of(Flag.MOVE));
        }

        @Override
        public boolean canUse() {
            return i.free() && i.nightTime() && onItsOwn(i);
        }

        @Override
        public boolean canContinueToUse() {
            return canUse();
        }

        @Override
        public void start() {
            leg.reset();
        }

        @Override
        public void tick() {
            ImpalaEntity lead = i.leader();
            if (lead == i && (i.nightDay != i.day() || i.nightSpot == null)) {
                // clear of cover by OPEN_CLEAR round every one of them: the herd lies up to 2 * sqrt(its last place) out
                // (its mates, herd(), are the places after its own 0)
                int spread = (int) Math.ceil(2.0 * Math.sqrt(i.herd().size()));
                i.nightSpot = openSpot(i.level(), i.blockPosition(), OPEN_REACH, OPEN_CLEAR + spread);
                if (i.nightSpot == null) {
                    i.nightSpot = openSpot(i.level(), i.blockPosition(), OPEN_REACH, OPEN_CLEAR);   // a tighter herd
                }
                if (i.nightSpot == null) {
                    i.nightSpot = i.blockPosition();         // no open ground near: where it stands
                }
                i.nightDay = i.day();
            }
            BlockPos base = lead.nightDay == lead.day() ? lead.nightSpot : null;
            if (base == null) {
                i.standStill();                              // the leader has not chosen yet
                return;
            }
            int r = i.place();
            Vec3 spot = i.tether(Vec3.atBottomCenterOf(base).add(HomeGroup.offset(r, 2.0 * Math.sqrt(r))));
            if (HomeGroup.flat(spot, i.getX(), i.getZ()) > 1.5 && !leg.gaveUp()) {
                if (i.onFeet()) {
                    leg.step(i, spot, ImpalaEntity.WALK_PACE);
                }
                return;
            }
            i.getNavigation().stop();
            if (onWatch(i)) {
                i.standStill();                              // its turn on watch: standing, looking round
            } else {
                i.want(ImpalaEntity.REST);
            }
        }

        @Override
        public void stop() {
            i.getNavigation().stop();
        }

        /** Whether it is its turn to stand at night: the grown and teens in order by id, a minute each (a lone one lies). */
        static boolean onWatch(ImpalaEntity i) {
            List<ImpalaEntity> all = new ArrayList<>(i.adultMates());
            if (all.isEmpty()) {
                return false;
            }
            all.add(i);
            all.sort((a, b) -> a.getUUID().compareTo(b.getUUID()));
            int turn = (int) ((i.dayTime() / NIGHT_WATCH) % all.size());
            return all.get(turn) == i;
        }
    }

    // --- drinking -----------------------------------------------------------------------------------------------------

    /**
     * Late morning (from 10:30, once a day): the leader picks water within {@link #WATER_REACH} (not where a crocodile
     * shows itself within 12 of the water: then a bank 16 blocks along, if there is one; one lying under the water is not
     * seen, so it can take a drinker, BUGS 603); each goes to a bank of its own
     * near the leader's and drinks one to three sips ({@code drink}, each sip one clip), while one stands watching
     * ({@code mood_alert}): the last in order of those at the water not yet drunk, until one has drunk and stands up. The
     * ones done stand till their mates have drunk.
     */
    static final class DrinkGoal extends Goal {
        private final ImpalaEntity i;
        @Nullable
        private BlockPos stand, water;
        private final Leg leg = new Leg();
        private int sips, sipsWanted, sipFrom = -1;

        DrinkGoal(ImpalaEntity i) {
            this.i = i;
            setFlags(EnumSet.of(Flag.MOVE));
        }

        @Override
        public boolean canUse() {
            if (!i.free() || !onItsOwn(i) || i.nightTime() || i.drankDay == i.day()) {
                return false;
            }
            long t = i.dayTime();
            if (t < ImpalaEntity.DRINK_FROM || t >= ImpalaEntity.MIDDAY_TO) {
                return false;
            }
            ImpalaEntity lead = i.leader();
            return lead == i || lead.waterDay == lead.day();   // a mate goes once its leader has chosen the water
        }

        @Override
        public boolean canContinueToUse() {
            return i.free() && onItsOwn(i) && !i.nightTime() && (i.drankDay != i.day() || stand != null && mateDrinking());
        }

        @Override
        public void start() {
            leg.reset();
            sips = 0;
            sipFrom = -1;
            stand = null;
            water = null;
            ImpalaEntity lead = i.leader();
            if (lead == i && i.waterDay != i.day()) {
                i.herdWater = findWater(i);
                i.waterDay = i.day();
            }
            BlockPos[] herd = lead.herdWater;
            if (herd == null) {
                i.drankDay = i.day();                        // no water near today
                return;
            }
            int r = i.place();
            BlockPos[] mine = r > 0 ? alongShore(i.level(), herd, r) : herd;
            stand = mine[0];
            water = mine[1];
            sipsWanted = 1 + r % 3;                          // one to three sips, by its place (its thirst, as the herd reads it)
        }

        @Override
        public void tick() {
            if (stand == null || water == null) {
                return;
            }
            if (HomeGroup.flat(i.position(), stand) < 0.7) {
                i.getNavigation().stop();
                i.atWater = true;
                face(i, Vec3.atCenterOf(water));
                if (i.drankDay == i.day()) {
                    // done: it stands watch, head high, till its mates have drunk (a waterhole is where lions wait)
                    if (i.doing() != ImpalaEntity.MOOD_ALERT && i.standUp() && !(ImpalaEntity.oneShot(i.doing()) && !i.playedOut())) {
                        i.setDoing(ImpalaEntity.MOOD_ALERT);
                    }
                    return;
                }
                if (i.doing() == ImpalaEntity.DRINK) {
                    return;                                  // a sip on
                }
                if (sipFrom >= 0) {
                    // a sip just ended: it counts if it played through (a move cuts a standing clip short: first counted
                    // at its start, a ewe still drifting onto the bank "took" her 3 sips in 3 ticks without one played)
                    if (i.tickCount - sipFrom >= ImpalaEntity.doingTicks(ImpalaEntity.DRINK) - 1) {
                        sips++;
                    }
                    sipFrom = -1;
                }
                if (!i.standUp() || ImpalaEntity.oneShot(i.doing()) && !i.playedOut()) {
                    return;
                }
                if (sips >= sipsWanted) {
                    i.drankDay = i.day();
                    i.setDoing(ImpalaEntity.CALM);
                    return;
                }
                if (watcher()) {
                    i.setDoing(ImpalaEntity.MOOD_ALERT);     // its turn to watch while the others drink
                    return;
                }
                if (i.walking()) {
                    return;                                  // still coming to a stop on the bank
                }
                sipFrom = i.tickCount;
                i.setDoing(ImpalaEntity.DRINK);
                return;
            }
            i.atWater = false;
            if (leg.gaveUp()) {
                i.drankDay = i.day();                        // it cannot get to the water today
                stand = null;
                return;
            }
            if (i.onFeet()) {
                leg.step(i, Vec3.atBottomCenterOf(stand), ImpalaEntity.WALK_PACE);
            }
        }

        @Override
        public void stop() {
            i.getNavigation().stop();
            i.atWater = false;
            if (i.doing() == ImpalaEntity.DRINK || i.doing() == ImpalaEntity.MOOD_ALERT) {
                i.setDoing(ImpalaEntity.CALM);
            }
        }

        /**
         * Whether it watches while its mates drink: it puts its head down for a sip only while a grown mate within
         * {@link #HEADS_NEAR} has its head up (the grazing herd's rule: one head always up), so with every mate near at a
         * sip it stands alert till one looks up. Alone it drinks. (Minecraft ticks its animals one by one, so two never
         * both take the last head up.) First built as "the last by id at the water watches", which let a sip already
         * begun run on while the others came down to drink: all three at once.
         */
        private boolean watcher() {
            boolean mates = false;
            for (ImpalaEntity m : i.adultMates()) {
                if (m.distanceTo(i) > HEADS_NEAR || m.fleeing()) {
                    continue;
                }
                mates = true;
                if (!m.headDown() && !m.down()) {
                    return false;
                }
            }
            return mates;
        }

        /** Whether a mate within 16 is still at the water to drink (the done ones stand for it). */
        private boolean mateDrinking() {
            for (ImpalaEntity m : i.adultMates()) {
                if (m.atWater && m.drankDay != m.day() && m.distanceTo(i) < 16.0) {
                    return true;
                }
            }
            return false;
        }

        /**
         * A mate's own place at the water: the banks within {@link #SHORE_REACH} of the leader's, nearest first, each
         * kept only 2 or more blocks from the leader's and those kept before it; place 1 takes the first kept, place 2 the
         * next, and so on (every mate reads the same list, so no two pick one spot, round a pool's corner too); with more
         * of them than banks, they share in turn. (2 blocks along the shore each side, as first built, ran off a pool's
         * corner and sent two to the leader's spot, where they shoved each other off it.)
         */
        private static BlockPos[] alongShore(Level level, BlockPos[] lead, int place) {
            BlockPos ls = lead[0];
            int w = lead[1].getY();
            List<BlockPos[]> banks = new ArrayList<>();
            for (int dx = -SHORE_REACH; dx <= SHORE_REACH; dx++) {
                for (int dz = -SHORE_REACH; dz <= SHORE_REACH; dz++) {
                    BlockPos s = Grazing.bankStand(level, ls.getX() + dx, ls.getZ() + dz, w);
                    if (s == null) {
                        continue;
                    }
                    for (var side : net.minecraft.core.Direction.Plane.HORIZONTAL) {
                        BlockPos water = new BlockPos(s.getX() + side.getStepX(), w, s.getZ() + side.getStepZ());
                        if (LandReady.at(level, water) && level.getFluidState(water).is(FluidTags.WATER)) {   // (the block beside may be in land not made yet)
                            banks.add(new BlockPos[] {s, water});
                            break;
                        }
                    }
                }
            }
            banks.sort(java.util.Comparator.comparingDouble((BlockPos[] b) -> b[0].distSqr(ls)).thenComparingLong(b -> b[0].asLong()));
            List<BlockPos[]> kept = new ArrayList<>();
            kept.add(lead);
            for (BlockPos[] b : banks) {
                if (kept.stream().allMatch(k -> HomeGroup.flat(Vec3.atBottomCenterOf(k[0]), b[0].getX() + 0.5, b[0].getZ() + 0.5) >= 2.0)) {
                    kept.add(b);
                    if (kept.size() > place) {
                        return b;
                    }
                }
            }
            return kept.get(place % kept.size());
        }

        /** The water the leader picks: the nearest bank, or (a crocodile showing itself there) a bank 16 blocks along, if there is one. */
        @Nullable
        private static BlockPos[] findWater(ImpalaEntity i) {
            BlockPos[] b = WarthogGoals.bank(i.level(), i.blockPosition(), WATER_REACH);
            if (b == null) {
                return null;
            }
            CrocodileEntity croc = crocNear(i.level(), b[1]);
            if (croc != null) {
                Vec3 away = Vec3.atCenterOf(b[0]).subtract(croc.position()).multiply(1, 0, 1);
                away = away.lengthSqr() < 1.0E-4 ? new Vec3(1, 0, 0) : away.normalize();
                BlockPos along = BlockPos.containing(Vec3.atCenterOf(b[0]).add(away.scale(16.0)));
                BlockPos[] b2 = WarthogGoals.bank(i.level(), along, 8);
                if (b2 != null && crocNear(i.level(), b2[1]) == null) {
                    return b2;
                }
            }
            return b;                                        // (no better bank: thirst wins)
        }

        /**
         * A crocodile showing itself within 12 of this water (out of it, or afloat with its eyes up: what the impala sees,
         * {@link ImpalaEntity#danger}); one lying under the water is not seen (BUGS 603: every crocodile counted kept every
         * herd 16 blocks along, out of its 14-block hunt, and a soak's crocodile took none in 20 days).
         */
        @Nullable
        private static CrocodileEntity crocNear(Level level, BlockPos water) {
            List<CrocodileEntity> crocs = level.getEntitiesOfClass(CrocodileEntity.class, new AABB(water).inflate(12.0, 6.0, 12.0), ImpalaEntity::danger);
            return crocs.isEmpty() ? null : crocs.get(0);
        }
    }

    // --- midday -------------------------------------------------------------------------------------------------------

    /**
     * Midday (11:30 to 15:00, once it has drunk): to the shade of a tree's crown within {@link #SHADE_REACH} of the leader
     * (else where it stands), each on its own spot round the leader's; half lie ({@code rest_down}, {@code rest} chewing
     * the cud, {@code rest_up}) and half stand, swapping every 2 minutes so someone is always up.
     */
    static final class MiddayGoal extends Goal {
        private final ImpalaEntity i;
        @Nullable
        private Vec3 to;
        private final Leg leg = new Leg();

        MiddayGoal(ImpalaEntity i) {
            this.i = i;
            setFlags(EnumSet.of(Flag.MOVE));
        }

        @Override
        public boolean canUse() {
            if (!i.free() || !onItsOwn(i) || i.nightTime() || i.drankDay != i.day()) {
                return false;
            }
            long t = i.dayTime();
            return t >= ImpalaEntity.SHADE_FROM && t < ImpalaEntity.MIDDAY_TO;
        }

        @Override
        public boolean canContinueToUse() {
            return canUse();
        }

        @Override
        public void start() {
            leg.reset();
            to = null;
        }

        @Override
        public void tick() {
            if (to == null) {
                ImpalaEntity lead = i.leader();
                if (lead == i && i.shadeDay != i.day()) {
                    i.herdShade = deepShade(i.level(), i.blockPosition(), SHADE_REACH);
                    i.shadeDay = i.day();
                }
                if (lead.shadeDay != lead.day()) {
                    i.standStill();                          // the leader has not chosen yet (still at the water)
                    return;
                }
                int r = i.place();
                if (lead.herdShade == null) {
                    to = i.position();                       // no shade near: where it stands
                } else {
                    Vec3 want = Vec3.atBottomCenterOf(lead.herdShade).add(HomeGroup.offset(r, 2.0 * Math.sqrt(r)));
                    BlockPos shaded = WarthogGoals.shade(i.level(), BlockPos.containing(want), 3);
                    to = shaded != null ? Vec3.atBottomCenterOf(shaded) : want;
                }
                to = i.tether(to);
            }
            if (HomeGroup.flat(to, i.getX(), i.getZ()) > 1.2 && !leg.gaveUp()) {
                if (i.onFeet()) {
                    leg.step(i, to, ImpalaEntity.WALK_PACE);
                }
                return;
            }
            i.getNavigation().stop();
            int r = i.place();
            boolean lies = r % 2 == (int) ((i.dayTime() / SHADE_SWAP) % 2);
            if (lies) {
                i.want(ImpalaEntity.REST);
            } else {
                i.standStill();
            }
        }

        @Override
        public void stop() {
            i.getNavigation().stop();
        }
    }

    /**
     * The walk to a spot of its own, for every goal that sends it somewhere (its bed at night, its shade at midday, its
     * bank, the herd's meeting place after a flight); the one judge of whether it can get there. A route is asked for
     * whenever the last has ended, no sooner than {@link #EVERY} ticks after the last ask (Minecraft plans none while it
     * is not on the ground, as on its first tick in the world: a goal that asked again every tick gave up in 5 ticks and
     * lay down under the tree it was leaving); the last 2 blocks it is steered straight there by hand (a route ends a
     * block short at most). It gives up after {@link #TRIES} routes that did not get it there, or 5 s steered without
     * getting there (pushed off it).
     */
    static final class Leg {
        static final int TRIES = 5, EVERY = 20, STEERED = 100;
        private int tries, wait, steered;

        void reset() {
            tries = 0;
            wait = 0;
            steered = 0;
        }

        boolean gaveUp() {
            return tries > TRIES;
        }

        /** One tick of the walk to {@code to} at {@code pace} (blocks a second); call it once on its feet. */
        void step(ImpalaEntity i, Vec3 to, double pace) {
            if (wait > 0) {
                wait--;
            }
            if (HomeGroup.flat(to, i.getX(), i.getZ()) < 2.0) {
                i.getNavigation().stop();
                i.getMoveControl().setWantedPosition(to.x, to.y, to.z, i.speedFor(Math.min(pace, ImpalaEntity.GRAZE_PACE)));
                if (++steered > STEERED) {
                    tries = TRIES + 1;
                }
                return;
            }
            if (!i.getNavigation().isDone()) {
                i.getNavigation().setSpeedModifier(i.speedFor(pace));
                return;
            }
            if (wait == 0) {
                wait = EVERY;
                tries++;
                i.getNavigation().moveTo(to.x, to.y, to.z, i.speedFor(pace));
            }
        }
    }

    /**
     * A spot this far along this way that it can run to: straight ahead, else the nearest way turned 15, 30 ... up to 90
     * degrees off it (dry ground no more than 4 blocks up or down); straight ahead if none is.
     */
    static Vec3 clearAhead(ImpalaEntity i, float yaw, double far) {
        return clearAhead(i, i.position(), yaw, far);
    }

    /** {@link #clearAhead(ImpalaEntity, float, double)} from another place than its own (its herd's middle). */
    static Vec3 clearAhead(ImpalaEntity i, Vec3 from, float yaw, double far) {
        Level level = i.level();
        for (int k = 0; k <= 12; k++) {
            float off = (k + 1) / 2 * 15.0F * (k % 2 == 1 ? -1.0F : 1.0F);
            float a = (yaw + off) * Mth.DEG_TO_RAD;
            int x = Mth.floor(from.x - Mth.sin(a) * far), z = Mth.floor(from.z + Mth.cos(a) * far);
            if (!LandReady.at(level, new BlockPos(x, i.getBlockY(), z))) {
                continue;
            }
            BlockPos cell = GroundTop.cell(level, x, z);
            if (Math.abs(cell.getY() - i.getBlockY()) <= 4 && footing(level, cell)) {
                return Vec3.atBottomCenterOf(cell);
            }
        }
        float a = yaw * Mth.DEG_TO_RAD;
        return from.add(-Mth.sin(a) * far, 0.0, Mth.cos(a) * far);
    }

    /**
     * The shade a herd lies up in: the nearest crown's shade within reach, then the cell under that crown with the most
     * shade round it (within 3 blocks), so the whole herd fits under the crown rather than along its edge.
     */
    @Nullable
    static BlockPos deepShade(Level level, BlockPos from, int reach) {
        BlockPos edge = WarthogGoals.shade(level, from, reach);
        if (edge == null) {
            return null;
        }
        BlockPos best = edge;
        int most = shadeAround(level, edge);
        for (int dx = -6; dx <= 6; dx++) {
            for (int dz = -6; dz <= 6; dz++) {
                BlockPos c = WarthogGoals.shade(level, edge.offset(dx, 0, dz), 0);
                if (c == null) {
                    continue;
                }
                int n = shadeAround(level, c);
                if (n > most || n == most && c.distSqr(edge) < best.distSqr(edge)) {
                    best = c;
                    most = n;
                }
            }
        }
        return best;
    }

    /** How many of the 49 cells within 3 blocks of this one lie in shade (a crown 2 or more blocks over the ground); 0 while some of them lie in land not made yet. */
    private static int shadeAround(Level level, BlockPos c) {
        if (!LandReady.round(level, c, 3)) {
            return 0;
        }
        int n = 0;
        for (int dx = -3; dx <= 3; dx++) {
            for (int dz = -3; dz <= 3; dz++) {
                if (level.getHeight(Heightmap.Types.MOTION_BLOCKING, c.getX() + dx, c.getZ() + dz) > c.getY() + 2) {
                    n++;
                }
            }
        }
        return n;
    }

    // --- grazing ------------------------------------------------------------------------------------------------------

    /**
     * By day: it grazes a patch with its head down ({@code graze_down}, {@code graze_loop}, {@code graze_up}), a bite for
     * every 4 s of grazing: tall grass or a big fern 4 bites, short grass or a fern 3, a bare grass block 2 (bare soil has
     * nothing: it walks on). The time counts however often a watch breaks it (BUGS 600 and 601: a herd of two takes turns
     * on watch faster than a bite, and counted afresh after each, no patch was ever finished); it changes no block (the plan: a herd never bares the savanna). Then on to the next patch: the leader 3 to 6
     * blocks (back toward home when farther than {@link #HOME_RANGE}); each mate to its own spot round the leader
     * ({@link #GRAZE_APART} blocks apart). One head is always up: the last head up among its mates within
     * {@link #HEADS_NEAR} stays up and watches; when every mate near has its head down, the one down longest lifts its
     * head and stands watching 3 to 6 s (by its place in the order), till another is up.
     */
    static final class GrazeGoal extends Goal {
        private final ImpalaEntity i;
        private static final int GRAZING = 0, WALKING = 1, WATCHING = 2;
        static final int BITE_EVERY = 80;
        /** A walk to the next patch lasts this long at least (ticks: at a fence it is over at once, and asked for again). */
        private static final int WALK_LEAST = 20;
        /** This many legs toward home (or a visit), one after another, that brought the leader no nearer: there is no way. */
        private static final int HOME_LEGS = 30;
        /** Its state, when it gives up waiting for its head to go down, the bites left of this patch, its grazing toward the next. */
        private int on, until, bites, chewed, walkedAt;
        /** Its way home: the home, the nearest it has come to it, and the legs since then that brought it no nearer. */
        @Nullable
        private BlockPos homeward;
        private double homeNearest;
        private int homeLegs;
        /** The same of a bachelor leader's afternoon visit (its ewe walks about: no place kept). */
        private double visitNearest = Double.MAX_VALUE;
        private int visitLegs;

        GrazeGoal(ImpalaEntity i) {
            this.i = i;
            setFlags(EnumSet.of(Flag.MOVE));
        }

        @Override
        public boolean canUse() {
            return i.free() && onItsOwn(i) && !i.nightTime();
        }

        @Override
        public boolean canContinueToUse() {
            return canUse();
        }

        @Override
        public void start() {
            begin(i.headDown() || bitesAtSnout(i) > 0 ? GRAZING : WALKING);
        }

        @Override
        public void tick() {
            switch (on) {
                case WALKING -> {
                    if (!i.onFeet()) {
                        return;
                    }
                    if (i.getNavigation().isDone() && i.tickCount - walkedAt >= WALK_LEAST || i.tickCount >= until) {
                        i.getNavigation().stop();
                        begin(GRAZING);
                    }
                }
                case WATCHING -> {
                    i.getNavigation().stop();
                    if (!i.standStill()) {
                        return;
                    }
                    if (i.watchDone() && relieved(i)) {
                        on = GRAZING;                        // back to the same patch, what it had grazed kept
                        i.watchingUntil = -1;
                        until = i.tickCount + 600;
                    }
                }
                default -> {
                    if ((i.tickCount + i.getId()) % HEADS_EVERY == 0 && i.headDown() && mustLift(i)) {
                        begin(WATCHING);
                        return;
                    }
                    if (!i.headDown() && !relieved(i)) {
                        begin(WATCHING);                     // the last head up near: it stays up
                        return;
                    }
                    if (!i.want(ImpalaEntity.GRAZE_LOOP)) {
                        if (i.tickCount >= until) {          // still going down: only grazing counts
                            begin(WALKING);
                        }
                        return;
                    }
                    if (++chewed >= BITE_EVERY) {
                        chewed = 0;
                        if (--bites <= 0) {
                            begin(WALKING);
                        }
                    }
                }
            }
        }

        @Override
        public void stop() {
            i.getNavigation().stop();
            i.watchingUntil = -1;
        }

        private void begin(int what) {
            on = what;
            if (what != WATCHING) {
                i.watchingUntil = -1;
            }
            switch (what) {
                case GRAZING -> {
                    if (ImpalaRams.travelling(i)) {
                        begin(WALKING);                      // a bachelor herd going visiting far: no stop to graze
                        return;
                    }
                    bites = bitesAtSnout(i);
                    if (bites <= 0 && !i.headDown()) {
                        begin(WALKING);                      // bare: nothing here, it walks on
                        return;
                    }
                    bites = Math.max(bites, 1);
                    chewed = 0;
                    until = i.tickCount + 600;               // (a head down that never comes: walk on after 30 s)
                }
                case WATCHING -> {
                    // 3 to 6 s by its place in the order, then it waits to be relieved
                    i.watchingUntil = i.tickCount + 60 + 20 * (i.place() % 4);
                }
                default -> {
                    Vec3 to = nextPatch();
                    if (to == null || to.distanceToSqr(i.position()) < 1.0) {
                        on = GRAZING;                        // nowhere to go: this patch again
                        bites = 2;
                        chewed = 0;
                        until = i.tickCount + 600;
                        return;
                    }
                    boolean far = HomeGroup.flat(to, i.getX(), i.getZ()) > 10.0 && !ImpalaRams.walksBack(i);
                    i.getNavigation().moveTo(to.x, to.y, to.z, i.speedFor(far ? ImpalaEntity.TROT_PACE : ImpalaEntity.WALK_PACE));
                    until = i.tickCount + 200;
                    walkedAt = i.tickCount;
                }
            }
        }

        /** Whether it goes on home from {@code off} blocks away; false once no leg brings it nearer (a fence, led off): it settles here. */
        private boolean onHome(double off) {
            if (!i.home.equals(homeward) || off < homeNearest - 1.0 || off > homeNearest + 32.0) {
                homeward = i.home;
                homeNearest = off;
                homeLegs = 0;
            } else if (++homeLegs > HOME_LEGS) {
                homeward = null;
                i.settleHere();
                return false;
            }
            return true;
        }

        /**
         * Whether a visit still {@code off} blocks away goes on; false once no leg brings it nearer (rams in a pen, review
         * R21-26): it is over for today, as when one of them is seen off.
         */
        private boolean onVisit(double off) {
            if (off <= ImpalaRams.TRAVEL_FAR || off < visitNearest - 1.0 || off > visitNearest + 32.0) {
                visitNearest = off;
                visitLegs = 0;
            } else if (++visitLegs > HOME_LEGS) {
                visitNearest = Double.MAX_VALUE;
                visitLegs = 0;
                i.keepAwayDay = i.day();
                i.visit = null;
                return false;
            }
            return true;
        }

        /**
         * Where it grazes next: the leader (or one alone) 3 to 6 blocks on, back toward home when too far; a mate its own
         * spot round the leader, or when there already the nearest grass by it.
         */
        @Nullable
        private Vec3 nextPatch() {
            ImpalaEntity lead = i.leader();
            if (lead == i || i.adultMates().isEmpty()) {
                Vec3 visit = ImpalaRams.visitSpot(i);
                double off = visit == null ? 0.0 : HomeGroup.flat(visit, i.getX(), i.getZ());
                if (visit == null) {
                    visitNearest = Double.MAX_VALUE;
                } else if (onVisit(off)) {
                    // a bachelor herd's afternoon visit to the nearest breeding herd (step 3): grazing over toward it
                    // (far off it goes 16 blocks a leg at a trot without stopping to graze, ImpalaRams.travelling)
                    return off > 4.0 ? LandRandomPos.getPosTowards(i, off > ImpalaRams.TRAVEL_FAR ? 16 : 6, 3, visit) : LandRandomPos.getPos(i, 3, 2);
                }
                ImpalaEntity hidden = i.hiddenFawn();
                if (hidden != null && hidden.hideSpot() != null
                        && HomeGroup.flat(i.position(), hidden.hideSpot()) > ImpalaEntity.TETHER - 4.0) {
                    return LandRandomPos.getPosTowards(i, 6, 3, Vec3.atBottomCenterOf(hidden.hideSpot()));   // back toward her fawn
                }
                off = i.home == null || hidden != null ? 0.0 : HomeGroup.flat(i.position(), i.home);
                if (off <= HOME_RANGE) {
                    homeward = null;                         // (home, or by her hidden fawn, whom she keeps near first)
                } else if (onHome(off)) {
                    // far from home: trotting back 16 blocks a leg, no stop to graze (ImpalaRams.travelling)
                    return LandRandomPos.getPosTowards(i, 16, 3, Vec3.atBottomCenterOf(i.home));
                }
                // no fresh grass where it stands (the gold grass plains, whose food is their green patches): the herd's
                // leader heads for the nearest it can make out, the herd grazing along behind; in grass it wanders as ever
                if (Grazing.plantNear(i.level(), i.blockPosition(), GRASS_HERE) == null) {
                    BlockPos fresh = Grazing.plantNear(i.level(), i.blockPosition(), GRASS_REACH);
                    Vec3 toward = fresh == null ? null : LandRandomPos.getPosTowards(i, 6, 3, Vec3.atBottomCenterOf(fresh));
                    if (toward != null) {
                        return toward;
                    }
                }
                Vec3 to = LandRandomPos.getPos(i, 6, 2);
                return to != null && to.distanceToSqr(i.position()) >= 9.0 ? to : LandRandomPos.getPos(i, 6, 2);
            }
            int r = i.place();
            Vec3 spot = i.tether(lead.position().add(HomeGroup.offset(r, GRAZE_APART * Math.sqrt(r))));
            if (HomeGroup.flat(spot, i.getX(), i.getZ()) > 2.0) {
                return spot;
            }
            BlockPos plant = Grazing.plantNear(i.level(), BlockPos.containing(spot), 3);
            return plant != null ? Vec3.atBottomCenterOf(plant) : spot;
        }
    }

    /**
     * Whether it may put its head down (or keep it down): a grown mate within {@link #HEADS_NEAR} has its head up and is
     * not waiting to be relieved itself, or none is near.
     */
    static boolean relieved(ImpalaEntity i) {
        List<ImpalaEntity> near = nearMates(i);
        if (near.isEmpty()) {
            return true;
        }
        for (ImpalaEntity m : near) {
            if (!m.headDown() && !m.watchDone()) {
                return true;
            }
        }
        return false;
    }

    /**
     * Whether it lifts its head for its mates: every grown mate within {@link #HEADS_NEAR} has its head down (or stands
     * waiting to be relieved), and of those down it has been down longest (ties by id). Alone it never has to.
     */
    static boolean mustLift(ImpalaEntity i) {
        List<ImpalaEntity> near = nearMates(i);
        if (near.isEmpty()) {
            return false;
        }
        for (ImpalaEntity m : near) {
            if (!m.headDown() && !m.watchDone()) {
                return false;                                // someone is up and watching
            }
        }
        for (ImpalaEntity m : near) {
            if (m.headDown() && (m.headDownSince < i.headDownSince
                    || m.headDownSince == i.headDownSince && m.getUUID().compareTo(i.getUUID()) < 0)) {
                return false;                                // another has been down longer
            }
        }
        return true;
    }

    /** Its grown and teen mates within {@link #HEADS_NEAR}, not running. */
    private static List<ImpalaEntity> nearMates(ImpalaEntity i) {
        List<ImpalaEntity> out = new ArrayList<>();
        for (ImpalaEntity m : i.adultMates()) {
            if (m.isAlive() && !m.fleeing() && m.distanceTo(i) <= HEADS_NEAR) {
                out.add(m);
            }
        }
        return out;
    }

    // --- shared pieces ------------------------------------------------------------------------------------------------

    /** How far ahead of its middle its mouth is, head down (blocks: about its size; a fawn's small model alike). */
    static double snoutAhead(ImpalaEntity i) {
        return 0.9 * i.getScale();
    }

    /** The bites at its snout: tall grass or a big fern 4, short grass or a fern 3, a bare grass block 2, else 0. */
    static int bitesAtSnout(ImpalaEntity i) {
        float yaw = i.getYRot() * Mth.DEG_TO_RAD;
        double ahead = snoutAhead(i), x = i.getX() - Mth.sin(yaw) * ahead, z = i.getZ() + Mth.cos(yaw) * ahead;
        BlockPos plant = Grazing.plantAt(i.level(), x, i.getY(), z);
        if (plant != null) {
            var s = i.level().getBlockState(plant);
            return Grazing.tall(s) ? 4 : 3;
        }
        return Turf.is(i.level().getBlockState(BlockPos.containing(x, i.getY() - 0.5, z))) ? 2 : 0;
    }

    /** Whether water lies under its snout (a fawn drinking beside its mother). */
    static boolean waterAtJaws(ImpalaEntity i) {
        float yaw = i.getYRot() * Mth.DEG_TO_RAD;
        double ahead = snoutAhead(i) + 0.3;
        BlockPos at = BlockPos.containing(i.getX() - Mth.sin(yaw) * ahead, i.getY() - 0.5, i.getZ() + Mth.cos(yaw) * ahead);
        return i.level().getFluidState(at).is(FluidTags.WATER) || i.level().getFluidState(at.above()).is(FluidTags.WATER);
    }

    /** Turns it toward a place, a third of its quickest turn a tick. */
    static void face(ImpalaEntity i, Vec3 at) {
        float yaw = (float) (Mth.atan2(at.z - i.getZ(), at.x - i.getX()) * Mth.RAD_TO_DEG) - 90.0F;
        yaw = Mth.approachDegrees(i.getYRot(), yaw, ImpalaEntity.MAX_TURN / 3.0F);
        i.setYRot(yaw);
        i.setYBodyRot(yaw);
        i.setYHeadRot(yaw);
    }

    /**
     * Open ground for the night within {@code reach} of {@code from}: the nearest dry ground (every 2 blocks, ring by
     * ring) with nothing over {@link #OPEN_TALL} blocks high within {@code clear} blocks (looked at every 2 blocks: a
     * tree's crown or a bush is motion-blocking, grass is not); else null.
     */
    @Nullable
    static BlockPos openSpot(Level level, BlockPos from, int reach, int clear) {
        for (int r = 0; r <= reach; r += 2) {
            for (int dx = -r; dx <= r; dx += 2) {
                for (int dz = -r; dz <= r; dz += 2) {
                    if (Math.max(Math.abs(dx), Math.abs(dz)) != r) {
                        continue;
                    }
                    int x = from.getX() + dx, z = from.getZ() + dz;
                    if (!LandReady.at(level, new BlockPos(x, from.getY(), z))) {
                        continue;
                    }
                    BlockPos cell = GroundTop.cell(level, x, z);
                    if (Math.abs(cell.getY() - from.getY()) > 4 || !footing(level, cell)) {
                        continue;
                    }
                    if (open(level, cell, clear)) {
                        return cell;
                    }
                }
            }
        }
        return null;
    }

    /**
     * Whether an impala can stand in this cell on real ground: soil or sand under it, no water, room for it (the cell and
     * the one over it free). A stump's or a rock's top is no ground: from up there every crown round looks low, and the
     * night's search took a test tree's 4-block trunk top for open ground.
     */
    static boolean footing(Level level, BlockPos cell) {
        BlockState under = level.getBlockState(cell.below());
        return (under.is(BlockTags.DIRT) || under.is(BlockTags.SAND)) && level.getFluidState(cell).isEmpty()
                && level.getBlockState(cell).getCollisionShape(level, cell).isEmpty()
                && level.getBlockState(cell.above()).getCollisionShape(level, cell.above()).isEmpty();
    }

    private static boolean open(Level level, BlockPos cell, int clear) {
        for (int dx = -clear; dx <= clear; dx += 2) {
            for (int dz = -clear; dz <= clear; dz += 2) {
                int x = cell.getX() + dx, z = cell.getZ() + dz;
                if (!LandReady.at(level, new BlockPos(x, cell.getY(), z))) {
                    continue;
                }
                if (level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z) > cell.getY() + OPEN_TALL) {
                    return false;
                }
            }
        }
        return true;
    }
}
