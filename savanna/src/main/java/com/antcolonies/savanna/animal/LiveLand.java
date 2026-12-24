package com.antcolonies.savanna.animal;

import java.util.EnumSet;
import java.util.function.BooleanSupplier;
import java.util.function.DoubleSupplier;

import javax.annotation.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.goal.Goal;

/**
 * The land the game runs about the players, and its edge: past it an animal stands still till a player comes nearer. Hunters
 * that search and chase far were carried over it and stood there, so that the land about the player emptied of them (counted
 * 2026-12-23: the cheetah and the whole hyena clan within two days). So they break off a chase at the edge, and one that finds
 * itself near it walks back in ({@link Back}). Where there is no open land to go back to (a small patch kept running by itself),
 * nothing of this happens. Every number my pick.
 */
final class LiveLand {
    /** A chase ends this near the edge; one this near it walks back in; prey nearer to it than this is a hunter's second choice (blocks). */
    static final int BREAK_OFF = 16, NEAR = 24, SHALLOW = 48;
    /** How far back in it goes (blocks), all of that way and twice as much again past it running land. */
    private static final int IN = 64;
    private static final int STEP = 16;
    private static final int[][] WAYS = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}, {1, 1}, {1, -1}, {-1, 1}, {-1, -1}};

    private LiveLand() {
    }

    private static boolean runs(ServerLevel level, BlockPos at, int dx, int dz) {
        return level.isPositionEntityTicking(at.offset(dx, 0, dz));
    }

    /** Whether the edge is within so many blocks of here (looked for along the four sides). */
    static boolean edgeNear(ServerLevel level, BlockPos at, int blocks) {
        return !runs(level, at, blocks, 0) || !runs(level, at, -blocks, 0) || !runs(level, at, 0, blocks) || !runs(level, at, 0, -blocks);
    }

    /** Whether this one is about to leave the running land, and has land to go back to. */
    static boolean leaving(PathfinderMob mob, int blocks) {
        return mob.level() instanceof ServerLevel level && edgeNear(level, mob.blockPosition(), blocks) && inward(level, mob.blockPosition()) != null;
    }

    /** Whether this prey stands so near the edge ({@link #NEAR}) that a chase would only end there, with land inside to hunt in. */
    static boolean tooNear(net.minecraft.world.entity.LivingEntity prey) {
        return prey.level() instanceof ServerLevel level && edgeNear(level, prey.blockPosition(), NEAR) && inward(level, prey.blockPosition()) != null;
    }

    /** A place well inside, the way the running land reaches farthest from here; null where it reaches nowhere far enough. */
    @Nullable
    static BlockPos inward(ServerLevel level, BlockPos at) {
        int[] best = null;
        int farthest = 3 * IN - STEP;
        for (int[] w : WAYS) {
            int far = 0;
            double unit = w[0] != 0 && w[1] != 0 ? Math.sqrt(0.5) : 1.0;
            while (far < 4 * IN && runs(level, at, (int) (w[0] * unit * (far + STEP)), (int) (w[1] * unit * (far + STEP)))) {
                far += STEP;
            }
            if (far > farthest) {
                farthest = far;
                best = w;
            }
        }
        if (best == null) {
            return null;
        }
        double unit = best[0] != 0 && best[1] != 0 ? Math.sqrt(0.5) : 1.0;
        return at.offset((int) (best[0] * unit * IN), 0, (int) (best[1] * unit * IN));
    }

    /** Near the edge it walks back in: under its hunt, its meal and its fear, over its search and its day. */
    static final class Back extends Goal {
        private static final int LOOK_EVERY = 100, MOST = 1200;
        private final PathfinderMob mob;
        private final BooleanSupplier may, onFeet;
        private final DoubleSupplier pace;
        private final Trip trip = new Trip();
        private int since, notBefore;
        private boolean over;

        /** {@code may}: nothing else in hand; {@code onFeet}: gets it up, and whether it stands; {@code pace}: a move control share. */
        Back(PathfinderMob mob, BooleanSupplier may, BooleanSupplier onFeet, DoubleSupplier pace) {
            this.mob = mob;
            this.may = may;
            this.onFeet = onFeet;
            this.pace = pace;
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            if ((mob.tickCount + mob.getId()) % LOOK_EVERY != 0 || mob.tickCount < notBefore || !may.getAsBoolean() || !leaving(mob, NEAR)) {
                return false;
            }
            trip.to(inward((ServerLevel) mob.level(), mob.blockPosition()));
            return true;
        }

        @Override
        public boolean canContinueToUse() {
            return !over && may.getAsBoolean() && mob.tickCount - since < MOST;
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void start() {
            over = false;
            since = mob.tickCount;
        }

        @Override
        public void tick() {
            if (over || !onFeet.getAsBoolean() || !mob.onGround() && !mob.isInWater()) {
                return;
            }
            Trip.Step step = trip.step(mob, pace.getAsDouble(), 6.0, 10.0);
            if (step != Trip.Step.ON_WAY) {
                over = true;
                notBefore = step == Trip.Step.ARRIVED ? 0 : mob.tickCount + 600;
            }
        }

        @Override
        public void stop() {
            trip.drop();
            mob.getNavigation().stop();
        }
    }
}
