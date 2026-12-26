package com.antcolonies.savanna.animal;

import java.util.EnumSet;

import javax.annotation.Nullable;

import com.antcolonies.colony.LandReady;
import com.antcolonies.savanna.block.bone.CarcassBlock;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.GoalSelector;
import net.minecraft.world.entity.ai.util.DefaultRandomPos;
import net.minecraft.world.entity.ai.util.LandRandomPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

/**
 * The spotted hyena's goals ({@code docs/plans/spotted-hyena.md}; every number my pick), the most pressing first: out of the
 * water, away from what it fears, snapping back at whoever hurt one of them, standing up to a lion (or to a cheetah at a
 * carcass), a tug of war over a leg bone ({@link SpottedHyenaTug}), its meal of a carcass and its bones, a hunt with
 * its clan ({@link SpottedHyenaHunt}), leading a hungry clan out to prey ({@link SpottedHyenaSearch}), an idle moment
 * ({@link SpottedHyenaMoments}), keeping with its clan, and its night and day.
 */
final class SpottedHyenaGoals {
    private SpottedHyenaGoals() {
    }

    static void register(SpottedHyenaEntity h, GoalSelector goals) {
        goals.addGoal(0, new FloatGoal(h));
        goals.addGoal(1, new FleeGoal(h));
        goals.addGoal(2, new SnapGoal(h));
        goals.addGoal(3, new StandGoal(h));
        goals.addGoal(4, new SpottedHyenaTug.TugGoal(h));
        goals.addGoal(5, new FeedGoal(h));
        goals.addGoal(6, new SpottedHyenaHunt.HuntGoal(h));
        goals.addGoal(7, new LiveLand.Back(h, () -> h.free() && !h.frightened() && h.leader() == h && h.rival == null && h.foe == null && h.tug == null,
                h::onFeet, () -> h.speedFor(SpottedHyenaEntity.WALK_PACE)));
        goals.addGoal(8, new SpottedHyenaSearch(h));
        goals.addGoal(9, IdleMoments.goal(h));
        goals.addGoal(10, new FollowGoal(h));
        goals.addGoal(11, new DayGoal(h));
    }

    /** What its goals share: every one moves it, thinks every tick, and leaves it standing still where it stops. */
    abstract static class HyenaGoal extends Goal {
        final SpottedHyenaEntity h;

        HyenaGoal(SpottedHyenaEntity h) {
            this.h = h;
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void stop() {
            h.getNavigation().stop();
            if (!h.down() && !SpottedHyenaEntity.oneShot(h.doing())) {
                h.setDoing(SpottedHyenaEntity.CALM);
            }
        }

        boolean go(double x, double y, double z, double pace) {
            return h.getNavigation().moveTo(x, y, z, h.speedFor(pace));
        }

        boolean go(Vec3 to, double pace) {
            return to != null && go(to.x, to.y, to.z, pace);
        }

        /** A pace in blocks a second whatever its size ({@code speedFor} makes a small one's shorter). */
        double own(double pace) {
            return pace / Mth.clamp(h.getScale(), 0.6F, 1.0F);
        }

        /** Whether a one-shot clip (a bite, a laugh, a yelp) still plays. */
        boolean busy(byte doing) {
            return h.doing() == doing && !h.playedOut();
        }

        /** Turns on the spot to face a place; true once it does (within 20 degrees). */
        boolean face(double x, double z) {
            float to = (float) (Mth.atan2(z - h.getZ(), x - h.getX()) * Mth.RAD_TO_DEG) - 90.0F;
            float off = Mth.wrapDegrees(to - h.yBodyRot);
            float yaw = h.yBodyRot + Mth.clamp(off, -SpottedHyenaEntity.FACE_TURN, SpottedHyenaEntity.FACE_TURN);
            h.setYRot(yaw);
            h.yBodyRot = yaw;
            h.yHeadRot = yaw;
            return Math.abs(off) < 20.0F;
        }

        /** Whether its jaws reach this one: their boxes less than this far apart. */
        boolean reaches(LivingEntity e, double gap) {
            return h.getBoundingBox().inflate(gap, 0.5, gap).intersects(e.getBoundingBox());
        }
    }

    /** Away from what frightened it: for its life, or only backing off at a lope, till it is far enough or its twelve seconds are up. */
    static final class FleeGoal extends HyenaGoal {
        private int repath;

        FleeGoal(SpottedHyenaEntity h) {
            super(h);
        }

        @Override
        public boolean canUse() {
            return h.free() && h.frightened();
        }

        @Override
        public void start() {
            repath = 0;
        }

        @Override
        public void tick() {
            Entity from = h.fright;
            if (from == null || h.distanceTo(from) > h.clearAt) {
                h.fright = null;
                return;
            }
            if (h.onFeet() && (--repath <= 0 || h.getNavigation().isDone())) {
                repath = 20;
                go(DefaultRandomPos.getPosAway(h, 16, 6, from.position()), h.panic ? SpottedHyenaEntity.FLEE_PACE : SpottedHyenaEntity.LOPE_PACE);
            }
        }
    }

    /** The clan snapping back: at whoever hurt one of them for eight seconds, a bite each time it gets its jaws there; then they back off. */
    static final class SnapGoal extends HyenaGoal {
        SnapGoal(SpottedHyenaEntity h) {
            super(h);
        }

        @Override
        public boolean canUse() {
            return h.free() && h.foe != null;
        }

        @Override
        public void tick() {
            LivingEntity foe = h.foe;
            if (foe == null || busy(SpottedHyenaEntity.HURT)) {
                return;
            }
            if (!foe.isAlive() || !Anger.canBeFoe(foe)) {
                h.foe = null;
                return;
            }
            if (h.tickCount > h.foeUntil || h.distanceTo(foe) > 20.0F) {
                h.backOff(foe, 20.0);
                return;
            }
            if (busy(SpottedHyenaEntity.BITE)) {
                face(foe.getX(), foe.getZ());
                if (h.clipTick() == SpottedHyenaEntity.SNAP_AT && reaches(foe, 1.0)) {
                    h.doHurtTarget(foe);
                }
                return;
            }
            if (!h.onFeet()) {
                return;
            }
            if (reaches(foe, 0.7)) {
                h.getNavigation().stop();
                if (face(foe.getX(), foe.getZ())) {
                    h.setDoing(SpottedHyenaEntity.BITE);
                }
            } else if (h.getNavigation().isDone() || h.tickCount % 10 == 0) {
                h.getNavigation().moveTo(foe, h.speedFor(SpottedHyenaEntity.FLEE_PACE));
            }
        }

        @Override
        public void stop() {
            super.stop();
            h.foe = null;
        }
    }

    /**
     * Standing up to a lion: it faces it with its hackles up, growling, laughing now and then, where it is if it has a
     * carcass to hold, else having come within 7 blocks. All bluff: only if the lion comes within a bite does it nip, once in
     * half a minute at most, half a heart, and never a lion at half its health. After 25 seconds it lets the lion be. A
     * cheetah at a carcass is walked up to and bluffed at for five.
     */
    static final class StandGoal extends HyenaGoal {
        private static final int LION_TICKS = 500, CHEETAH_TICKS = 100, NIP_EVERY = 600;
        private int nipAt;

        StandGoal(SpottedHyenaEntity h) {
            super(h);
        }

        @Override
        public boolean canUse() {
            return h.free() && h.rival != null && !h.frightened();
        }

        @Override
        public void tick() {
            LivingEntity rival = h.rival;
            if (rival == null || !rival.isAlive() || h.distanceTo(rival) > 18.0F) {
                h.rival = null;
                return;
            }
            boolean lion = rival instanceof LionEntity;
            if (h.tickCount - h.rivalSince > (lion ? LION_TICKS : CHEETAH_TICKS)) {
                h.bluffed(rival);
                return;
            }
            if (busy(SpottedHyenaEntity.BITE)) {
                if (h.clipTick() == SpottedHyenaEntity.SNAP_AT && reaches(rival, 1.0)) {
                    rival.hurt(h.damageSources().mobAttack(h), 1.0F);
                }
                return;
            }
            if (h.down()) {
                h.onFeet();
                return;
            }
            double near = !lion ? 4.0 : h.food != null ? 18.0 : 7.0;
            if (h.distanceTo(rival) > near) {
                if (h.onFeet() && (h.getNavigation().isDone() || h.tickCount % 20 == 0)) {
                    h.getNavigation().moveTo(rival, h.speedFor(SpottedHyenaEntity.TROT_PACE));
                }
                return;
            }
            h.getNavigation().stop();
            boolean faces = face(rival.getX(), rival.getZ());
            if (busy(SpottedHyenaEntity.LAUGH)) {
                return;
            }
            if (lion && faces && h.tickCount >= nipAt && rival.getHealth() > rival.getMaxHealth() * 0.5F && reaches(rival, 0.6)) {
                nipAt = h.tickCount + NIP_EVERY;
                h.setDoing(SpottedHyenaEntity.BITE);
            } else if (h.doing() == SpottedHyenaEntity.BRISTLE && h.clipTick() > 60 && h.getRandom().nextInt(160) == 0) {
                h.setDoing(SpottedHyenaEntity.LAUGH);
            } else {
                h.setDoing(SpottedHyenaEntity.BRISTLE);
            }
        }
    }

    /**
     * Its meal: anything but full, it smells a carcass 48 blocks off by night (24 from its day's rest, unless it is truly
     * hungry), one no lion lies by unless its clan would stand up to it; goes there, takes a place of its own round it (six,
     * along its sides), and eats: a bite each time it tears at the meat, till it can eat no more. Bared bones it cracks, and after twelve rounds there is nothing left; the
     * leg bone, when it comes off, two that eat at one body may fight over ({@link SpottedHyenaTug#over}).
     */
    static final class FeedGoal extends HyenaGoal {
        private static final double NIGHT_SMELL = 48.0, DAY_SMELL = 24.0;
        private static final int PLACES = 6, BONE_ROUNDS = 12, GIVE_UP = 900, CLOSE_ENOUGH = 80;
        private int since, close, rounds;
        private boolean there;

        FeedGoal(SpottedHyenaEntity h) {
            super(h);
        }

        private boolean disturbed() {
            return !h.free() || h.frightened() || h.rival != null || h.foe != null || h.hunt != null;
        }

        @Override
        public boolean canUse() {
            if ((h.tickCount + h.getId()) % 40 != 0 || disturbed() || !h.hungry() && !h.meal) {
                return false;
            }
            h.food = carcass(h);
            h.meal = h.food != null;
            return h.meal;
        }

        /** The nearest carcass it smells and may have, or null. */
        @Nullable
        static RemainsEntity carcass(SpottedHyenaEntity h) {
            double smell = h.restTime() && !h.mood().searches() ? DAY_SMELL : NIGHT_SMELL, best = Double.MAX_VALUE;
            RemainsEntity found = null;
            for (RemainsEntity r : h.level().getEntitiesOfClass(RemainsEntity.class, h.getBoundingBox().inflate(smell, 12.0, smell),
                    r -> r.carcass() && !r.isInWater())) {
                double far = h.distanceTo(r) + (r.bitesLeft() > 0 ? 0.0 : 16.0);
                if (far < best && !h.noWay.has(r.getUUID(), h.tickCount) && !lionsKeep(h, r)) {
                    best = far;
                    found = r;
                }
            }
            return found;
        }

        /** Whether lions within 14 blocks of a carcass keep it from this one. */
        private static boolean lionsKeep(SpottedHyenaEntity h, RemainsEntity r) {
            int lions = h.level().getEntitiesOfClass(LionEntity.class, r.getBoundingBox().inflate(14.0, 6.0, 14.0),
                    l -> l.isAlive() && !l.isCub() && !l.frozen()).size();
            return lions > 0 && !h.stands(lions, true);
        }

        @Override
        public boolean canContinueToUse() {
            if (h.brimful()) {
                h.meal = false;
            }
            return h.meal && h.food != null && h.food.isAlive() && !disturbed();
        }

        @Override
        public void start() {
            since = h.tickCount;
            rounds = close = 0;
            there = false;
            double best = Double.MAX_VALUE;
            for (int p = 0; p < PLACES; p++) {
                int its = p;
                double d = h.distanceToSqr(placeAt(h.food, p));
                if (d < best && h.clan().stream().noneMatch(o -> o.food == h.food && o.place == its)) {
                    best = d;
                    h.place = p;
                }
            }
        }

        @Override
        public void stop() {
            super.stop();
            h.place = -1;
            if (h.rival == null) {
                h.food = null;                               // (standing up to a rival for it, it keeps it in mind)
            }
        }

        /** The middle of a carcass's drawn body: a buffalo's is drawn some way toward its head. */
        static Vec3 middle(RemainsEntity r) {
            double ahead = r.kind() == RemainsEntity.Kind.BUFFALO ? BuffaloEntity.DRAW_AHEAD_PX / 16.0 * BuffaloEntity.MODEL_SCALE * r.size() : 0.0;
            double way = Math.toRadians(r.getYRot() + 90.0);
            return r.position().add(Math.cos(way) * ahead, 0.0, Math.sin(way) * ahead);
        }

        /**
         * A place round a carcass: 30, 90, 150 degrees and so on from the way it lies, its mouth (0.9 blocks ahead of it) over
         * the body's edge ({@link RemainsEntity#bodyReach}).
         */
        private Vec3 placeAt(RemainsEntity r, int p) {
            double turn = Math.toRadians(30.0 + 60.0 * p);
            double along = r.bodyReach(), across = along * 0.5;
            double c = Math.cos(turn) / along, s = Math.sin(turn) / across;
            double out = 1.0 / Math.sqrt(c * c + s * s) + 0.9 * h.getScale();
            double way = Math.toRadians(r.getYRot() + 90.0) + turn;
            return middle(r).add(Math.cos(way) * out, 0.0, Math.sin(way) * out);
        }

        @Override
        public void tick() {
            RemainsEntity r = h.food;
            if (r == null) {
                return;                                      // frightened off it since: Minecraft asks a goal whether it goes on only every other tick (R20-1)
            }
            if (!there) {
                walkUp(r);
                return;
            }
            h.getNavigation().stop();
            Vec3 body = middle(r);
            if (busy(SpottedHyenaEntity.LAUGH) || !face(body.x, body.z)) {
                return;
            }
            int t = h.clipTick();
            byte eating = r.bitesLeft() > 0 ? SpottedHyenaEntity.FEED : SpottedHyenaEntity.CRUNCH;
            if (h.doing() != eating) {
                h.setDoing(eating);
            } else if (eating == SpottedHyenaEntity.FEED) {
                if (t >= 0 && t % SpottedHyenaEntity.FEED_LOOP == SpottedHyenaEntity.TEAR_AT && r.bite(h)) {
                    h.heal(1.0F);
                    h.playSound(SoundEvents.FOX_EAT, 0.8F, 0.6F);
                    h.ateABite();
                }
            } else if (t >= 0 && t % SpottedHyenaEntity.CRUNCH_LOOP == SpottedHyenaEntity.CRUNCH_LOOP - 1) {
                splinters(h, r.position(), 6);
                // (a rib gone, the other, the leg bone; then all of it)
                if (rounds % 3 == 2 && RemainsEntity.LEG_BONE.equals(r.snapBone()) && SpottedHyenaTug.over(r, h)) {
                    return;                                  // (another wants the leg too: they carry it off and pull)
                }
                if (++rounds >= BONE_ROUNDS) {
                    splinters(h, r.position(), 24);
                    r.discard();
                }
                if (rounds % 3 == 0) {
                    h.ateABite();                                 // (poor food: three rounds of bone are a bite)
                }
            }
        }

        private void walkUp(RemainsEntity r) {
            if (!h.onFeet()) {
                return;
            }
            Vec3 to = placeAt(r, Math.max(0, h.place));
            double d = HomeGroup.flat(h.position(), to.x, to.z), carcass = HomeGroup.flat(h.position(), middle(r).x, middle(r).z);
            int took = h.tickCount - since;
            if (d < 0.4 || close > CLOSE_ENOUGH && carcass < 3.0) {      // (crowded off its own place: it eats where it stands)
                there = true;
                if (h.strength() > 1 && h.getRandom().nextInt(3) == 0) {
                    h.setDoing(SpottedHyenaEntity.LAUGH);
                }
            } else if (took > GIVE_UP) {
                h.noWay.leave(h.food.getUUID(), h.tickCount, 1200);   // no way to it: left for a minute
                h.food = null;
            } else if (d < 2.5) {
                close++;
                h.getNavigation().stop();
                h.getMoveControl().setWantedPosition(to.x, to.y, to.z, h.speedFor(SpottedHyenaEntity.WALK_PACE));
            } else if (h.getNavigation().isDone() || h.tickCount % 20 == 0) {
                go(to, d > 24.0 ? SpottedHyenaEntity.LOPE_PACE : d > 6.0 ? SpottedHyenaEntity.TROT_PACE : SpottedHyenaEntity.WALK_PACE);
            }
        }
    }

    /** Bits of bone flying. */
    static void splinters(SpottedHyenaEntity h, Vec3 at, int count) {
        if (h.level() instanceof ServerLevel level) {
            level.sendParticles(new ItemParticleOption(ParticleTypes.ITEM, new ItemStack(Items.BONE_MEAL)), at.x, at.y + 0.3, at.z, count, 0.3, 0.1, 0.3, 0.04);
        }
    }

    /**
     * Keeping with the clan, loosely: strayed 10 blocks from its leader (a cub 6), it goes back to within 5 (a cub 3), the faster
     * the farther. A leader on her way out to prey ({@link SpottedHyenaSearch}) all of them get up for, day or night, and keep up
     * with at her pace: the grown ones on her heels, the cubs a little behind.
     */
    static final class FollowGoal extends HyenaGoal {
        /** So many routes that end no nearer the leader, and it lets it be for a while (ticks): a fence, a pit, an island (R20-5). */
        private static final int TRIES = 5, LET_BE = 400;
        /** On her heels (blocks; a cub this much farther back), and faster than she to catch up with her past so much more. */
        private static final double HEELS = 3.5, CUB_BACK = 3.0, BEHIND = 4.5, CATCH_UP = 1.15;
        private int tries, notBefore, wait;
        private double nearest;
        private Vec3 was = Vec3.ZERO;

        FollowGoal(SpottedHyenaEntity h) {
            super(h);
        }

        @Override
        public boolean canUse() {
            if (!h.free() || h.tickCount < notBefore || (h.tickCount + h.getId()) % 10 != 0) {
                return false;
            }
            SpottedHyenaEntity lead = h.leader();
            if (lead != h && lead.out) {
                return true;
            }
            double far = h.isCub() ? 6.0 : 10.0;
            return lead != h && lead.rival == null && !(h.down() && (h.restTime() || h.distanceTo(lead) < 18.0F)) && h.distanceTo(lead) > far;
        }

        @Override
        public boolean canContinueToUse() {
            SpottedHyenaEntity lead = h.leader();
            return tries < TRIES && h.free() && lead != h && lead.isAlive() && lead.rival == null
                    && (lead.out || h.distanceTo(lead) > (h.isCub() ? 3.0 : 5.0));
        }

        @Override
        public void start() {
            tries = wait = 0;
            nearest = Double.MAX_VALUE;
        }

        @Override
        public void stop() {
            super.stop();
            if (tries >= TRIES) {
                notBefore = h.tickCount + LET_BE;
            }
        }

        @Override
        public void tick() {
            if (h.onFeet() && --wait <= 0) {
                wait = 10;
                double d = h.distanceTo(h.leader());
                if (h.leader().out) {
                    heel(h.leader(), d);
                    return;
                }
                if (d < nearest - 1.0) {
                    nearest = d;
                    tries = 0;
                } else if (h.getNavigation().isDone()) {
                    tries++;
                }
                h.getNavigation().moveTo(h.leader(), h.speedFor(d > 16.0 ? SpottedHyenaEntity.LOPE_PACE : d > 7.0 ? SpottedHyenaEntity.TROT_PACE : SpottedHyenaEntity.WALK_PACE));
            }
        }

        /** With a leader on her way out: at her pace on her heels, faster when it is behind, standing where she stands. */
        private void heel(SpottedHyenaEntity lead, double d) {
            double near = h.isCub() ? HEELS + CUB_BACK : HEELS;
            if (d < near) {
                h.getNavigation().stop();
                tries = 0;
                return;
            }
            // (it gets on: she moves off as it comes, so only standing still counts as a try that failed)
            tries = h.position().distanceToSqr(was) > 0.25 ? 0 : tries + 1;
            was = h.position();
            h.getNavigation().moveTo(lead, h.speedFor(own(d > near + BEHIND ? SpottedHyenaEntity.LOPE_PACE * CATCH_UP : lead.outPace)));
        }
    }

    /**
     * Its night and day when nothing presses. From first light to dusk it lies: the leader in shade within 20 blocks if there
     * is any, the others by it. By night it drinks once at water within 16, and between pauses the leader patrols (up to 24
     * blocks on, at a walk or a trot, the clan after it) while the others stroll; each stops to nose about, sits a while,
     * laughs, or gnaws at old bones lying within 12 blocks (the land's own bone blocks, which it leaves as they are).
     */
    static final class DayGoal extends HyenaGoal {
        private static final int PAUSE = 0, GO = 1, TO_WATER = 2, SIP = 3, TO_BONES = 4, GNAW = 5, SITS = 6, NOSES = 7;
        private int step, timer, waited, bonesFrom;
        private boolean shadeTried, calm, slept;
        @Nullable
        private BlockPos goal;

        DayGoal(SpottedHyenaEntity h) {
            super(h);
        }

        @Override
        public boolean canUse() {
            return h.free();
        }

        @Override
        public void start() {
            h.food = null;
            pause();
        }

        private void pause() {
            step = PAUSE;
            timer = 40 + h.getRandom().nextInt(100);
            goal = null;
            calm = true;
        }

        private void step(int next, int ticks) {
            step = next;
            timer = ticks;
        }

        @Override
        public void tick() {
            if (h.restTime() && !h.isInWater()) {
                lieUp();
                return;
            }
            shadeTried = false;
            waited = 0;
            switch (step) {
                case PAUSE -> {
                    if (busy(SpottedHyenaEntity.LAUGH) || busy(SpottedHyenaEntity.BITE) || !h.onFeet()) {
                        break;
                    }
                    if (slept) {
                        slept = false;                       // up at dusk: a long stretch
                        if (!h.isCub() && h.getRandom().nextFloat() < SpottedHyenaMoments.ON_GETTING_UP && h.idles().begin("yawn_stretch")) {
                            break;
                        }
                    }
                    if (calm || h.idles().asked() != null && h.tickCount % 20 == 0) {
                        calm = false;
                        h.moments.pause();
                    }
                    if (--timer <= 0) {
                        next();
                    }
                }
                case GO -> {
                    if (h.getNavigation().isDone() || --timer <= 0) {
                        h.getNavigation().stop();
                        pause();
                    }
                }
                case TO_WATER, TO_BONES -> {
                    boolean there = goal != null && HomeGroup.flat(h.position(), goal) < 1.7;
                    if (there) {
                        h.getNavigation().stop();
                        step(step == TO_WATER ? SIP : GNAW, step == TO_WATER ? 140 : 200 + h.getRandom().nextInt(200));
                    } else if (h.getNavigation().isDone() || --timer <= 0) {
                        pause();
                    }
                }
                case SIP -> {
                    if (goal == null || --timer <= 0 && !busy(SpottedHyenaEntity.DRINK)) {
                        pause();
                    } else if (timer > 0 && face(goal.getX() + 0.5, goal.getZ() + 0.5)) {
                        h.setDoing(SpottedHyenaEntity.DRINK);
                    }
                }
                case GNAW -> {
                    if (goal == null || --timer <= 0 || !bones(goal)) {
                        pause();
                    } else if (face(goal.getX() + 0.5, goal.getZ() + 0.5)) {
                        h.setDoing(SpottedHyenaEntity.CRUNCH);
                        if (h.clipTick() % SpottedHyenaEntity.CRUNCH_LOOP == SpottedHyenaEntity.CRACK_AT + 3) {
                            splinters(h, goal.getBottomCenter(), 3);
                        }
                    }
                }
                case SITS, NOSES -> {
                    if (--timer <= 0) {
                        pause();
                    } else {
                        h.want(step == SITS ? SpottedHyenaEntity.SIT : SpottedHyenaEntity.SNIFF);
                    }
                }
                default -> pause();
            }
        }

        /** What to do next, by night. */
        private void next() {
            RandomSource random = h.getRandom();
            boolean leads = h.leader() == h;
            if (h.drankNight != h.night()) {
                h.drankNight = h.night();                    // (looked for once a night; with none near, tomorrow again)
                goal = nearest(16, 2, p -> h.level().getFluidState(p).is(FluidTags.WATER) && h.level().getFluidState(p.above()).isEmpty());
                if (goal != null && go(goal.getX() + 0.5, goal.getY() + 1.0, goal.getZ() + 0.5, SpottedHyenaEntity.WALK_PACE)) {
                    step(TO_WATER, 600);
                    return;
                }
            }
            if (h.tickCount >= bonesFrom) {
                bonesFrom = h.tickCount + 1200 + random.nextInt(1200);
                goal = nearest(12, 2, this::bones);
                if (goal != null && go(goal.getX() + 0.5, goal.getY(), goal.getZ() + 0.5, SpottedHyenaEntity.WALK_PACE)) {
                    step(TO_BONES, 500);
                    return;
                }
            }
            int dice = random.nextInt(20);
            if (dice < (leads ? 12 : 6)) {
                Vec3 on = LandRandomPos.getPos(h, leads ? 24 : 8, 6);
                if (go(on, leads && random.nextInt(5) < 2 ? SpottedHyenaEntity.TROT_PACE : SpottedHyenaEntity.WALK_PACE)) {
                    step(GO, 700);
                    return;
                }
                pause();
            } else if (dice < 16) {
                step(NOSES, 90 + random.nextInt(90));
            } else if (dice < 19) {
                step(SITS, 200 + random.nextInt(300));
            } else {
                pause();
                h.setDoing(SpottedHyenaEntity.LAUGH);
            }
        }

        private boolean bones(BlockPos p) {
            return h.level().getBlockState(p).getBlock() instanceof CarcassBlock;
        }

        /** The nearest block like this within {@code reach} blocks and {@code up} up or down, or null (a look round now and then, never every tick). */
        @Nullable
        private BlockPos nearest(int reach, int up, java.util.function.Predicate<BlockPos> like) {
            BlockPos at = h.blockPosition(), best = null;
            for (BlockPos p : BlockPos.betweenClosed(at.offset(-reach, -up, -reach), at.offset(reach, up, reach))) {
                if ((best == null || p.distSqr(at) < best.distSqr(at)) && LandReady.at(h.level(), p) && like.test(p)) {
                    best = p.immutable();
                }
            }
            return best;
        }

        /** Lying up: the leader once it has walked to shade (looked for once a day), the others once it lies, or after half a minute anyway. */
        private void lieUp() {
            step = PAUSE;
            timer = 40;
            if (h.down()) {
                slept = true;
                h.want(SpottedHyenaEntity.REST);
                h.moments.lies();
                return;
            }
            waited++;
            SpottedHyenaEntity lead = h.leader();
            if (lead == h && !shadeTried && h.onFeet()) {
                shadeTried = true;
                BlockPos shade = WarthogGoals.shade(h.level(), h.blockPosition(), 20);
                if (shade != null) {
                    go(shade.getX() + 0.5, shade.getY(), shade.getZ() + 0.5, SpottedHyenaEntity.WALK_PACE);
                }
            }
            if (waited > 600 || (lead == h ? h.getNavigation().isDone() : lead.down())) {
                h.getNavigation().stop();
                h.want(SpottedHyenaEntity.REST);
            }
        }
    }
}
