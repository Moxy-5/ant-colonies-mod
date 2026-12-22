package com.antcolonies.savanna.animal;

import java.util.EnumSet;

import javax.annotation.Nullable;

import com.antcolonies.colony.GroundTop;
import com.antcolonies.colony.LandReady;

import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.GoalSelector;
import net.minecraft.world.entity.ai.util.DefaultRandomPos;
import net.minecraft.world.entity.ai.util.LandRandomPos;
import net.minecraft.world.phys.Vec3;

/**
 * The cheetah's goals ({@code docs/plans/cheetah.md}; every number my pick), the most pressing first: out of the water, away
 * from what it fears, its hunt ({@link CheetahHunt}), its meal, its day (cooling down after a chase, lying up through the
 * midday heat and the night, a drink, wandering, and sitting on high ground looking out over the plain).
 */
final class CheetahGoals {
    private CheetahGoals() {
    }

    static void register(CheetahEntity c, GoalSelector goals) {
        goals.addGoal(0, new FloatGoal(c));                  // (no goal here takes its JUMP: fleeing it swims on, R14-2, R20-2)
        goals.addGoal(0, new SwimOutGoal(c, c.speedFor(CheetahEntity.WALK_PACE)));
        goals.addGoal(1, new FleeGoal(c));
        goals.addGoal(2, new CheetahHunt(c));
        goals.addGoal(3, new FeedGoal(c));
        goals.addGoal(4, new DayGoal(c));
    }

    /** Away from what frightened it, till it is 24 blocks off or its ten seconds are up. */
    static final class FleeGoal extends Goal {
        private final CheetahEntity c;
        private int repath;

        FleeGoal(CheetahEntity c) {
            this.c = c;
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            return c.free() && c.frightened() && !c.duet().on();
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void start() {
            repath = 0;
        }

        @Override
        public void tick() {
            if (!c.onFeet() || c.fright == null) {
                return;
            }
            if (c.distanceTo(c.fright) > 24.0F) {
                c.fright = null;
                return;
            }
            if (--repath <= 0 || c.getNavigation().isDone()) {
                repath = 20;
                Vec3 to = DefaultRandomPos.getPosAway(c, 16, 6, c.fright.position());
                if (to != null) {
                    c.getNavigation().moveTo(to.x, to.y, to.z, c.speedFor(CheetahEntity.FLEE_PACE));
                }
            }
        }

        @Override
        public void stop() {
            c.getNavigation().stop();
        }
    }

    /**
     * Its meal: rested after the kill, it eats at its impala's carcass (or any impala carcass within 24 blocks), standing
     * over it with its head down: a bite each time its head is down (Neon's {@code drink} clip; it has no eating clip yet).
     * Full, or with no meat left, it goes to lie down.
     */
    static final class FeedGoal extends Goal {
        /** How far from the carcass's middle it stands (blocks): its mouth over the body. */
        private static final double STAND = 1.0;
        /** The tick of the clip its bite comes at (its head down). */
        private static final int BITE_AT = 20;
        private final CheetahEntity c;
        @Nullable
        private RemainsEntity carcass;
        private int since;
        private boolean bitten;

        FeedGoal(CheetahEntity c) {
            this.c = c;
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            if (!c.free() || c.meal <= 0 || c.frightened() || c.tickCount < c.restUntil || (c.tickCount + c.getId()) % 20 != 0) {
                return false;
            }
            carcass = null;
            double best = Double.MAX_VALUE;
            for (RemainsEntity r : c.level().getEntitiesOfClass(RemainsEntity.class, c.getBoundingBox().inflate(24.0, 6.0, 24.0),
                    r -> r.kind() == RemainsEntity.Kind.IMPALA && r.bitesLeft() > 0)) {
                if (c.distanceToSqr(r) < best) {
                    best = c.distanceToSqr(r);
                    carcass = r;
                }
            }
            if (carcass == null) {
                c.meal = 0;                                  // gone: another has eaten it
            }
            return carcass != null;
        }

        @Override
        public boolean canContinueToUse() {
            return c.free() && c.meal > 0 && carcass != null && carcass.isAlive() && carcass.bitesLeft() > 0 && !c.frightened();
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void start() {
            since = c.tickCount;
        }

        @Override
        public void stop() {
            c.getNavigation().stop();
            if (c.doing() == CheetahEntity.DRINK) {
                c.setDoing(CheetahEntity.CALM);
            }
            if (c.meal <= 0 || carcass == null || carcass.bitesLeft() <= 0) {
                c.meal = 0;
                c.restUntil = c.tickCount + 1200;            // full: a minute's rest
            }
        }

        @Override
        public void tick() {
            Vec3 at = carcass.position();
            double dx = c.getX() - at.x, dz = c.getZ() - at.z, d = Math.sqrt(dx * dx + dz * dz);
            if (c.doing() != CheetahEntity.DRINK) {
                if (!c.onFeet()) {
                    return;
                }
                double nx = d < 0.05 ? 1.0 : dx / d, nz = d < 0.05 ? 0.0 : dz / d;
                if (Math.abs(d - STAND) > 0.3 && c.tickCount - since < 400) {
                    double x = at.x + nx * STAND, z = at.z + nz * STAND;
                    if (d < 3.0) {
                        c.getNavigation().stop();
                        c.getMoveControl().setWantedPosition(x, at.y, z, c.speedFor(CheetahEntity.WALK_PACE));
                    } else if (c.getNavigation().isDone() || c.tickCount % 20 == 0) {
                        c.getNavigation().moveTo(x, at.y, z, c.speedFor(CheetahEntity.WALK_PACE));
                    }
                    return;
                }
                if (d > 2.5) {
                    c.meal = 0;                              // no way to it: left
                    return;
                }
            }
            c.getNavigation().stop();
            if (!face(c, at.x, at.z)) {
                return;
            }
            c.setDoing(CheetahEntity.DRINK);                 // (played out, it starts again: the next bite)
            int tick = c.clipTick();
            if (tick < BITE_AT) {
                bitten = false;
            } else if (!bitten) {
                bitten = true;
                if (carcass.bite(c)) {
                    c.meal--;
                    c.heal(1.0F);
                    c.playSound(SoundEvents.FOX_EAT, 0.8F, 0.7F);
                }
            }
        }
    }

    /** Turns on the spot to face a place; true once it does (within 20 degrees). */
    static boolean face(CheetahEntity c, double x, double z) {
        float to = (float) (Mth.atan2(z - c.getZ(), x - c.getX()) * Mth.RAD_TO_DEG) - 90.0F;
        float off = Mth.wrapDegrees(to - c.yBodyRot);
        float yaw = c.yBodyRot + Mth.clamp(off, -CheetahEntity.FACE_TURN, CheetahEntity.FACE_TURN);
        c.setYRot(yaw);
        c.yBodyRot = yaw;
        c.yHeadRot = yaw;
        return Math.abs(off) < 20.0F;
    }

    /**
     * Its day when nothing presses: it lies while it cools down; at midday it walks to shade within 20 blocks and lies up; at
     * night it lies where it is; once a day it drinks at water within 16; else it wanders (a new way every few seconds), and
     * now and then climbs the highest ground within 14 blocks and sits there a while looking out.
     */
    static final class DayGoal extends Goal {
        private static final int PAUSE = 0, GO = 1, TO_LOOKOUT = 2, LOOKOUT = 3, TO_WATER = 4, SIP = 5;
        private final CheetahEntity c;
        private int step, timer;
        private boolean shadeTried;
        @Nullable
        private BlockPos water;

        DayGoal(CheetahEntity c) {
            this.c = c;
            setFlags(EnumSet.of(Flag.MOVE));
        }

        @Override
        public boolean canUse() {
            return c.free() && !c.duet().on();
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void start() {
            pause();
        }

        @Override
        public void stop() {
            c.getNavigation().stop();
        }

        private void pause() {
            step = PAUSE;
            timer = 40 + c.getRandom().nextInt(100);
        }

        private boolean goTo(double x, double y, double z) {
            return c.getNavigation().moveTo(x, y, z, c.speedFor(CheetahEntity.WALK_PACE));
        }

        @Override
        public void tick() {
            if (c.doing() == CheetahEntity.BRAKE && !c.playedOut()) {
                return;                                      // out of its sprint first
            }
            if (c.isInWater() && step != TO_WATER && step != SIP) {
                ashore();
                return;
            }
            if (c.tickCount < c.restUntil) {
                c.want(CheetahEntity.REST);
                return;
            }
            if (c.lyingUp()) {
                lieUp();
                return;
            }
            shadeTried = false;
            if (step != LOOKOUT && step != SIP && !c.onFeet()) {
                return;
            }
            RandomSource random = c.getRandom();
            switch (step) {
                case PAUSE -> {
                    if (--timer > 0) {
                        return;
                    }
                    if (c.drankDay != c.day()) {
                        c.drankDay = c.day();                // (looked for once a day; with none near, tomorrow again)
                        water = waterNear(16);
                        if (water != null && goTo(water.getX() + 0.5, water.getY() + 1.0, water.getZ() + 0.5)) {
                            step = TO_WATER;
                            timer = 600;
                            return;
                        }
                    }
                    if (random.nextInt(4) == 0) {
                        BlockPos high = lookout(14);
                        if (high != null && goTo(high.getX() + 0.5, high.getY(), high.getZ() + 0.5)) {
                            step = TO_LOOKOUT;
                            timer = 500;
                            return;
                        }
                    }
                    Vec3 on = LandRandomPos.getPos(c, 16, 5);
                    if (on != null && goTo(on.x, on.y, on.z)) {
                        step = GO;
                        timer = 500;
                    } else {
                        pause();
                    }
                }
                case GO -> {
                    if (c.getNavigation().isDone() || --timer <= 0) {
                        c.getNavigation().stop();
                        pause();
                    }
                }
                case TO_LOOKOUT -> {
                    if (c.getNavigation().isDone() || --timer <= 0) {
                        c.getNavigation().stop();
                        step = LOOKOUT;
                        timer = 300 + random.nextInt(400);
                    }
                }
                case LOOKOUT -> {
                    if (--timer > 0) {
                        c.want(CheetahEntity.SIT);
                    } else if (c.onFeet()) {
                        pause();
                    }
                }
                case TO_WATER -> {
                    boolean there = water != null && HomeGroup.flat(c.position(), water.getX() + 0.5, water.getZ() + 0.5) < 1.6;
                    if (there || c.getNavigation().isDone()) {
                        c.getNavigation().stop();
                        step = there ? SIP : PAUSE;
                        timer = 200;
                    } else if (--timer <= 0) {
                        pause();
                    }
                }
                case SIP -> {
                    if (--timer <= 0 || water == null) {
                        if (c.doing() != CheetahEntity.DRINK || c.playedOut()) {
                            c.setDoing(CheetahEntity.CALM);
                            pause();
                        }
                    } else if (face(c, water.getX() + 0.5, water.getZ() + 0.5)) {
                        c.setDoing(CheetahEntity.DRINK);
                    }
                }
                default -> pause();
            }
        }

        /** Wet, it goes on across to where it was going, or else to dry ground near by; it rests and looks about on land (R20-2). */
        private void ashore() {
            if (c.onFeet() && c.getNavigation().isDone() && c.tickCount % 10 == 0) {
                Vec3 dry = LandRandomPos.getPos(c, 10, 5);
                if (dry != null) {
                    goTo(dry.x, dry.y, dry.z);
                }
            }
        }

        /** Lying up: at midday it looks for shade once and walks there first. */
        private void lieUp() {
            step = PAUSE;
            timer = 40;
            if (!c.down() && !shadeTried) {
                shadeTried = true;
                BlockPos shade = c.dayTime() < CheetahEntity.NIGHT_FROM ? WarthogGoals.shade(c.level(), c.blockPosition(), 20) : null;
                if (shade != null && c.onFeet()) {
                    goTo(shade.getX() + 0.5, shade.getY(), shade.getZ() + 0.5);
                }
            }
            if (c.down() || c.getNavigation().isDone()) {
                c.want(CheetahEntity.REST);
            }
        }

        /** The highest dry ground of 16 columns tried within this many blocks, if it is higher than where it stands. */
        @Nullable
        private BlockPos lookout(int reach) {
            RandomSource random = c.getRandom();
            BlockPos at = c.blockPosition(), best = null;
            for (int i = 0; i < 16; i++) {
                int x = at.getX() + random.nextInt(reach * 2 + 1) - reach, z = at.getZ() + random.nextInt(reach * 2 + 1) - reach;
                if (!LandReady.at(c.level(), x, z)) {
                    continue;
                }
                BlockPos top = GroundTop.cell(c.level(), x, z);
                if (top.getY() >= (best == null ? at.getY() + 1 : best.getY() + 1) && top.getY() <= at.getY() + 8
                        && c.level().getFluidState(top).isEmpty() && c.level().getFluidState(top.below()).isEmpty()) {
                    best = top;
                }
            }
            return best;
        }

        /** The nearest open water within this many blocks, at most two below its feet, or null. */
        @Nullable
        private BlockPos waterNear(int reach) {
            BlockPos at = c.blockPosition(), best = null;
            for (BlockPos p : BlockPos.betweenClosed(at.offset(-reach, -2, -reach), at.offset(reach, 0, reach))) {
                if ((best == null || p.distSqr(at) < best.distSqr(at)) && LandReady.at(c.level(), p)
                        && c.level().getFluidState(p).is(FluidTags.WATER) && c.level().getFluidState(p.above()).isEmpty()) {
                    best = p.immutable();
                }
            }
            return best;
        }
    }
}
