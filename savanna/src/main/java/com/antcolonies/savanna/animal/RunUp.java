package com.antcolonies.savanna.animal;

import java.util.function.BooleanSupplier;
import java.util.function.DoubleSupplier;

import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.AABB;

/**
 * An animal builds up to a run and slows down out of it. Minecraft pushes an animal to any speed in about three ticks and
 * stops it as fast, so 600 kg of buffalo stood still and then ran 5 blocks a second (the user, 2026-12-24: "so sudden").
 * Used by {@link HeavyTurn}, for an animal that gives it one.
 * <p>
 * The speed itself grows evenly, through the walk and the trot into the gallop (the pace an animal is sent at is no speed:
 * Minecraft's walking push goes with its square). A walk or slower is reached at once, as before. A run given up while the
 * animal is free runs out over a few strides; a doing of its own (a butt with its braking in its clip) stops it as it
 * always did.
 * <p>
 * The numbers are the animals' own where they are known, metres as blocks: collars on wild ones measured (the most gained
 * and lost, m/s each second) cheetah 8.3 and 10.6, impala 5.7 and 6.3, lion 5.2 and 7.0, zebra 3.9 and 3.8 (Wilson and
 * others, Nature 554, 2018); a lion filmed off the mark after prey 9.5, wildebeest 5.6, zebra 5.0, gazelle 4.5 (Elliott
 * and others, Can. J. Zool. 55, 1977): its rush works by that burst (staged on open ground: 16 of 48 caught one; at 5.2,
 * 6 of 36; before there was a run-up, 15 of 36. Cheetahs 35 of 48, before 36). The others are picks between those: on land the lighter gathers speed the quicker.
 */
final class RunUp {
    /** Not moving this many ticks, whatever stood in its way: it builds up from a walk again. */
    private static final int STOOD = 5;
    private static final double MOVED = 0.005;

    /** Steady speed on plain ground: this x (pace x speed attribute) squared, blocks a second (measured 2026-11-25). */
    private static final double PUSH = 43.3;

    private final Mob mob;
    /** Its walk (blocks a second), up to which it is at its pace at once. */
    private final double walk;
    /** Blocks a second gained each second, asked each tick (a fright quicker than a charge); and lost each second. */
    private final DoubleSupplier gains;
    private final double loses;
    /** Whether it is free to run out (not held, no doing of its own). */
    private final BooleanSupplier free;
    /** The speed it has built up to (blocks a second). */
    private double speed;
    private int stood;
    private boolean runningOut;

    RunUp(Mob mob, double walk, DoubleSupplier gains, double loses, BooleanSupplier free) {
        this.mob = mob;
        this.walk = walk;
        this.gains = gains;
        this.loses = loses;
        this.free = free;
    }

    /** The pace it goes at this tick, wanting this one. */
    double toward(double pace) {
        runningOut = false;
        if (mob.isInWater()) {
            speed = 0.0;                    // water slows its push by itself; out on the bank it builds up from a walk
            return pace;
        }
        // (its push left from the last tick, not its place: it has not moved yet this tick when this is asked)
        stood = mob.getDeltaMovement().horizontalDistance() < MOVED ? stood + 1 : 0;
        if (stood > STOOD) {
            speed = 0.0;
        }
        double attribute = mob.getAttributeValue(Attributes.MOVEMENT_SPEED), want = PUSH * Mth.square(pace * attribute);
        if (want <= walk && speed <= walk || want < speed && !free.getAsBoolean()) {
            speed = want;
            return pace;
        }
        speed = Math.max(speed, walk);
        speed = want > speed ? Math.min(want, speed + gains.getAsDouble() / 20.0) : Math.max(want, speed - loses / 20.0);
        return Math.sqrt(speed / PUSH) / attribute;
    }

    /** It wants to go nowhere: pushed on a little slower each tick till it walks, then no more. */
    void runOut() {
        speed -= loses / 20.0;
        runningOut = speed > walk && free.getAsBoolean() && mob.onGround() && !mob.horizontalCollision && wayOn();
        if (!runningOut) {
            speed = 0.0;
            return;
        }
        mob.setSpeed((float) Math.sqrt(speed / PUSH));
    }

    /** Whether it runs out of a run now: its legs are still going, so no standing clip yet. */
    boolean runningOut() {
        return runningOut;
    }

    /** Let go by what held it: it builds up from a walk again. */
    void again() {
        speed = 0.0;
    }

    /** Whether the ground goes on just ahead: no drop over a block, no water, no wall. */
    private boolean wayOn() {
        float yaw = mob.getYRot() * Mth.DEG_TO_RAD;
        double ahead = mob.getBbWidth() / 2.0 + 1.0;
        double dx = -Mth.sin(yaw) * ahead, dz = Mth.cos(yaw) * ahead;
        BlockPos at = BlockPos.containing(mob.getX() + dx, mob.getY() + 0.1, mob.getZ() + dz);
        var level = mob.level();
        if (!level.getFluidState(at).isEmpty() || !level.getFluidState(at.below()).isEmpty()) {
            return false;
        }
        AABB box = mob.getBoundingBox().deflate(0.1);
        return !level.noBlockCollision(mob, box.move(dx, -1.2, dz)) && level.noBlockCollision(mob, box.move(dx, mob.maxUpStep(), dz));
    }
}
