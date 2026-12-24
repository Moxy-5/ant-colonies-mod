package com.antcolonies.savanna.animal;

import java.util.EnumSet;

import javax.annotation.Nullable;

import com.antcolonies.colony.GroundTop;
import com.antcolonies.colony.LandReady;

import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.util.DefaultRandomPos;
import net.minecraft.world.entity.ai.util.LandRandomPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

/**
 * The gemsbok's goals ({@code docs/plans/gemsbok.md}; every number my pick): its fight, its flight, a newborn's hiding,
 * keeping with the herd, and its day. Its paces: a grazing step 0.6 of its speed, a walk 0.7, a trot 0.9, the flight's
 * gallop 1.3, the charge 1.35 (a mob's pace on level ground grows with the square of this). A calf steps and walks by its
 * size ({@link GemsbokEntity#walkSpeed}), and trots and gallops as fast as the herd, to keep up.
 */
final class GemsbokGoals {
    private GemsbokGoals() {
    }

    static final double STEP = 0.6, WALK = 0.7, TROT = 0.9, GALLOP = 1.3;

    /** The charge: after the horn warning, at what turned it to fight. */
    static final class HornAttackGoal extends MeleeAttackGoal {
        private final GemsbokEntity gemsbok;

        HornAttackGoal(GemsbokEntity gemsbok, double speed) {
            super(gemsbok, speed, true);
            this.gemsbok = gemsbok;
        }

        @Override
        public boolean canUse() {
            return !gemsbok.isCalf() && !gemsbok.warning() && super.canUse();
        }
    }

    /** The flight: at a gallop away from what scared it, a new way every second and a half, until the entity's clock ends it. */
    static final class FleeGoal extends Goal {
        private final GemsbokEntity gemsbok;
        private int repath;

        FleeGoal(GemsbokEntity gemsbok) {
            this.gemsbok = gemsbok;
            setFlags(EnumSet.of(Flag.MOVE));
        }

        @Override
        public boolean canUse() {
            return gemsbok.fleeing() && gemsbok.getTarget() == null;
        }

        @Override
        public void start() {
            repath = 0;
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void tick() {
            // cornered, each way ends at once: a new one no sooner than half a second after the last (review R21-72)
            if (--repath > (gemsbok.getNavigation().isDone() ? 20 : 0)) {
                return;
            }
            LivingEntity from = gemsbok.scare();
            Vec3 spot = from != null ? from.position() : gemsbok.fleeSpot();
            // (standing on the very spot it runs from, any way is away)
            Vec3 to = spot != null && (from != null || gemsbok.distanceToSqr(spot) > 1.0)
                    ? DefaultRandomPos.getPosAway(gemsbok, 16, 7, spot) : LandRandomPos.getPos(gemsbok, 16, 7);
            if (to != null) {
                repath = 30;
                gemsbok.getNavigation().moveTo(to.x, to.y, to.z, GALLOP);
            }
        }

        @Override
        public void stop() {
            gemsbok.getNavigation().stop();
        }
    }

    /** A newborn lies hidden where it was born, flat, until its hiding is over or something comes within 3 blocks. */
    static final class HideGoal extends Goal {
        private final GemsbokEntity gemsbok;

        HideGoal(GemsbokEntity gemsbok) {
            this.gemsbok = gemsbok;
            setFlags(EnumSet.of(Flag.MOVE));
        }

        @Override
        public boolean canUse() {
            return gemsbok.hiddenLeft() > 0 && gemsbok.onGround();
        }

        @Override
        public boolean canContinueToUse() {
            return gemsbok.hiddenLeft() > 0;
        }

        @Override
        public void start() {
            gemsbok.lieDown(false);
        }

        @Override
        public void stop() {
            gemsbok.standUp(false);
        }
    }

    /**
     * Keeping with the herd: a gemsbok that has strayed from the one it keeps near ({@link GemsbokEntity#anchor}: 10
     * blocks, a calf 5; after a scare 4 and 3, so the herd bunches up) walks back to it, trotting when it is far behind,
     * and stops once it is close again. Not while it lies, runs or fights. Cut off from it (a fence between), it steps aside
     * for a while and has its own day where it is ({@link com.antcolonies.animal.Nearing}).
     */
    static final class FollowHerdGoal extends Goal {
        private final GemsbokEntity gemsbok;
        private GemsbokEntity lead;
        private int repath;
        private final com.antcolonies.animal.Nearing keeping = new com.antcolonies.animal.Nearing();

        FollowHerdGoal(GemsbokEntity gemsbok) {
            this.gemsbok = gemsbok;
            setFlags(EnumSet.of(Flag.MOVE));
        }

        @Override
        public boolean canUse() {
            if (gemsbok.isResting() || gemsbok.getTarget() != null || keeping.aside(gemsbok)) {
                return false;
            }
            GemsbokEntity found = gemsbok.anchor();
            double far = gemsbok.wary() ? (gemsbok.isCalf() ? 3.0 : 4.0) : gemsbok.isCalf() ? 5.0 : 10.0;
            if (found == null || gemsbok.distanceToSqr(found) < far * far || gemsbok.distanceToSqr(found) >= 64.0 * 64.0) {
                return false;
            }
            lead = found;
            return true;
        }

        @Override
        public boolean canContinueToUse() {
            double near = gemsbok.wary() ? 2.5 : gemsbok.isCalf() ? 3.0 : 5.0;
            return lead != null && lead.isAlive() && gemsbok.getTarget() == null && !gemsbok.isResting() && !keeping.aside(gemsbok)
                    && gemsbok.distanceToSqr(lead) > near * near && gemsbok.distanceToSqr(lead) < 64.0 * 64.0;
        }

        @Override
        public void start() {
            gemsbok.setDoing(GemsbokEntity.CALM);
            repath = 0;
            keeping.reset();
        }

        @Override
        public void tick() {
            if (!keeping.givesUp(gemsbok, lead.position()) && --repath <= 0) {
                repath = 10;
                gemsbok.getNavigation().moveTo(lead, gemsbok.distanceToSqr(lead) > 14.0 * 14.0 ? TROT : gemsbok.walkSpeed(WALK));
            }
        }

        @Override
        public void stop() {
            gemsbok.getNavigation().stop();
            lead = null;
        }
    }

    /**
     * Calm and in water (a flight that ended in a pool or a river): it walks out to dry ground. Its day does not run in
     * water, and a leader or a lone one has nobody to walk to, so it stood there for good and its herd with it (review
     * R14-1).
     */
    static final class LeaveWaterGoal extends Goal {
        private final GemsbokEntity gemsbok;
        private int wait;

        LeaveWaterGoal(GemsbokEntity gemsbok) {
            this.gemsbok = gemsbok;
            setFlags(EnumSet.of(Flag.MOVE));
        }

        @Override
        public boolean canUse() {
            if (!gemsbok.isInWater() || !gemsbok.calm() || --wait > 0) {
                return false;
            }
            wait = 10;
            Vec3 to = LandRandomPos.getPos(gemsbok, 16, 7);       // (never a spot in water)
            return to != null && gemsbok.getNavigation().moveTo(to.x, to.y, to.z, gemsbok.walkSpeed(WALK));
        }

        @Override
        public boolean canContinueToUse() {
            return gemsbok.calm() && !gemsbok.getNavigation().isDone();
        }

        @Override
        public void stop() {
            gemsbok.getNavigation().stop();
        }
    }

    /**
     * Its day, by the day clock (each one's own clock up to ten seconds off, so a herd does not move as one machine):
     * <ul>
     * <li>morning and afternoon it grazes: a pause with its head up, then a few steps on (the leader mostly: the others
     * follow it) or to the nearest grass within 5 blocks, which it eats (tall grass is cropped short, short grass left: a
     * herd never bares the ground); with no plant near it grazes the ground where it stands;</li>
     * <li>in the afternoon, once a day, it walks to water within 16 blocks (a follower 8) and drinks;</li>
     * <li>at midday the leader walks to shade within 20 blocks if there is any and lies down; the others lie down when it
     * does;</li>
     * <li>at night all lie down and sleep but the one whose watch it is ({@link GemsbokEntity#onWatch}).</li>
     * </ul>
     * Only while nothing is the matter ({@link GemsbokEntity#calm}).
     */
    static final class DayGoal extends Goal {
        private static final int PAUSE = 0, GO = 1, EAT = 2, TO_WATER = 3, SIP = 4;
        private final GemsbokEntity gemsbok;
        private final int ownOffset;
        private int step, timer, restWait;
        @Nullable
        private BlockPos plant;
        private long drankDay = -1;
        private boolean shadeTried, calm;

        DayGoal(GemsbokEntity gemsbok) {
            this.gemsbok = gemsbok;
            this.ownOffset = Math.floorMod(gemsbok.getUUID().hashCode(), 200);
            setFlags(EnumSet.of(Flag.MOVE));
        }

        @Override
        public boolean canUse() {
            return gemsbok.calm() && !gemsbok.isInWater();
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
            gemsbok.getNavigation().stop();
            if (gemsbok.doing() == GemsbokEntity.GRAZE || gemsbok.doing() == GemsbokEntity.DRINK) {
                gemsbok.setDoing(GemsbokEntity.CALM);
            }
            plant = null;
        }

        private void pause() {
            step = PAUSE;
            timer = 40 + gemsbok.getRandom().nextInt(80);
            plant = null;
            calm = true;
        }

        @Override
        public void tick() {
            long clock = gemsbok.dayClock();
            long t = (clock + ownOffset) % 24000;
            boolean night = t >= GemsbokEntity.NIGHT_FROM && t < GemsbokEntity.NIGHT_TO;
            boolean midday = t >= GemsbokEntity.MIDDAY_FROM && t < GemsbokEntity.MIDDAY_TO;
            byte d = gemsbok.doing();
            if (gemsbok.isResting()) {
                boolean stay = night ? !gemsbok.onWatch(clock) : midday;
                if (!stay) {
                    gemsbok.standUp(false);
                } else if (d == GemsbokEntity.REST_LOOP && night) {
                    gemsbok.setDoing(GemsbokEntity.SLEEP_LOOP);
                } else if (d == GemsbokEntity.SLEEP_LOOP && !night) {
                    gemsbok.setDoing(GemsbokEntity.REST_LOOP);
                }
                return;
            }
            if (night || midday) {
                if (d == GemsbokEntity.GRAZE || d == GemsbokEntity.DRINK) {
                    gemsbok.setDoing(GemsbokEntity.CALM);
                }
                step = PAUSE;
                restWait++;
                boolean lie = night ? !gemsbok.onWatch(clock) : readyForMidday();
                if (lie && gemsbok.onGround() && gemsbok.doing() == GemsbokEntity.CALM) {
                    gemsbok.lieDown(night);
                }
                return;
            }
            restWait = 0;
            shadeTried = false;
            graze(clock, t);
        }

        /**
         * Whether it lies down for the midday rest now: the leader (or one alone) once it has walked to shade, or at
         * once where there is none; another when the one it keeps near lies, or after half a minute anyway.
         */
        private boolean readyForMidday() {
            GemsbokEntity lead = gemsbok.anchor();
            if (lead != null) {
                return lead.isResting() || restWait > 600;
            }
            if (!shadeTried) {
                shadeTried = true;
                BlockPos shade = shadeNear(gemsbok, 20);
                if (shade != null && shade.distSqr(gemsbok.blockPosition()) > 9.0) {
                    gemsbok.getNavigation().moveTo(shade.getX() + 0.5, shade.getY(), shade.getZ() + 0.5, gemsbok.walkSpeed(WALK));
                }
            }
            return gemsbok.getNavigation().isDone() || restWait > 400;
        }

        private void graze(long clock, long t) {
            RandomSource random = gemsbok.getRandom();
            long day = clock / 24000;
            switch (step) {
                case PAUSE -> {
                    if (calm || gemsbok.idles().asked() != null && gemsbok.tickCount % 20 == 0) {
                        calm = false;
                        gemsbok.idles().roll(GemsbokEntity.MOMENT_CHANCE);
                    }
                    if (--timer > 0) {
                        return;
                    }
                    boolean leads = gemsbok.anchor() == null;
                    if (t >= GemsbokEntity.MIDDAY_TO && t < GemsbokEntity.NIGHT_FROM && drankDay != day && !gemsbok.isCalf()) {
                        BlockPos water = gemsbok.waterNear(leads ? 16 : 8);
                        if (water != null) {
                            gemsbok.getNavigation().moveTo(water.getX() + 0.5, water.getY() + 1.0, water.getZ() + 0.5, gemsbok.walkSpeed(WALK));
                            step = TO_WATER;
                            timer = 400;
                            return;
                        }
                        drankDay = day;
                    }
                    if (random.nextFloat() < (leads ? 0.3F : 0.1F)) {
                        Vec3 on = LandRandomPos.getPos(gemsbok, 8, 3);
                        if (on != null) {
                            gemsbok.getNavigation().moveTo(on.x, on.y, on.z, gemsbok.walkSpeed(STEP));
                            step = GO;
                            timer = 200;
                            return;
                        }
                    }
                    plant = Grazing.plantNear(gemsbok.level(), gemsbok.blockPosition(), 5);
                    if (plant != null && plant.distToCenterSqr(gemsbok.position()) > 2.25) {
                        gemsbok.getNavigation().moveTo(plant.getX() + 0.5, plant.getY(), plant.getZ() + 0.5, gemsbok.walkSpeed(STEP));
                        step = GO;
                        timer = 160;
                        return;
                    }
                    eat();
                }
                case GO -> {
                    boolean there = plant != null && plant.distToCenterSqr(gemsbok.position()) < 2.25;
                    if (there || gemsbok.getNavigation().isDone() || --timer <= 0) {
                        gemsbok.getNavigation().stop();
                        if (plant != null) {
                            eat();
                        } else {
                            pause();
                        }
                    }
                }
                case EAT -> {
                    if (gemsbok.doing() != GemsbokEntity.GRAZE) {
                        pause();
                    } else if (--timer <= 0) {
                        Grazing.crop(gemsbok, plant, false);
                        gemsbok.setDoing(GemsbokEntity.CALM);
                        pause();
                    }
                }
                case TO_WATER -> {
                    BlockPos water = gemsbok.waterNear(2);
                    if (water != null) {
                        gemsbok.getNavigation().stop();
                        gemsbok.getLookControl().setLookAt(water.getX() + 0.5, water.getY(), water.getZ() + 0.5);
                        gemsbok.setDoing(GemsbokEntity.DRINK);
                        step = SIP;
                        timer = 80 + random.nextInt(60);
                    } else if (gemsbok.getNavigation().isDone() || --timer <= 0) {
                        drankDay = day;
                        pause();
                    }
                }
                case SIP -> {
                    if (gemsbok.doing() != GemsbokEntity.DRINK || --timer <= 0) {
                        gemsbok.setDoing(GemsbokEntity.CALM);
                        drankDay = day;
                        pause();
                    }
                }
                default -> pause();
            }
        }

        private void eat() {
            if (!gemsbok.onGround()) {
                pause();
                return;
            }
            if (plant != null) {
                gemsbok.getLookControl().setLookAt(plant.getX() + 0.5, plant.getY(), plant.getZ() + 0.5);
            }
            gemsbok.setDoing(GemsbokEntity.GRAZE);
            step = EAT;
            timer = 100 + gemsbok.getRandom().nextInt(100);
        }
    }

    /**
     * The nearest shaded spot to stand on within {@code reach} blocks (40 columns tried by dice): dry ground whose top
     * has a crown, a branch or a roof 2 or more blocks over it, within 6 blocks of its own height; else null.
     */
    @Nullable
    static BlockPos shadeNear(GemsbokEntity gemsbok, int reach) {
        Level level = gemsbok.level();
        RandomSource random = gemsbok.getRandom();
        BlockPos at = gemsbok.blockPosition();
        BlockPos best = null;
        double bestD = Double.MAX_VALUE;
        for (int i = 0; i < 40; i++) {
            int x = at.getX() + random.nextInt(reach * 2 + 1) - reach, z = at.getZ() + random.nextInt(reach * 2 + 1) - reach;
            if (!LandReady.at(level, x, z)) {
                continue;
            }
            BlockPos stand = GroundTop.cell(level, x, z);
            double far = stand.distSqr(at);
            if (far < bestD && Math.abs(stand.getY() - at.getY()) <= 6 && level.getFluidState(stand).isEmpty()
                    && level.getFluidState(stand.below()).isEmpty()
                    && level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z) >= stand.getY() + 2) {
                bestD = far;
                best = stand;
            }
        }
        return best;
    }
}
