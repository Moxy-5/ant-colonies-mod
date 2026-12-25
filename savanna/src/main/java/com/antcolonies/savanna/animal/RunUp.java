package com.antcolonies.savanna.animal;

import java.util.function.BooleanSupplier;
import java.util.function.DoubleSupplier;

import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.AABB;

/**
 * A heavy animal builds up to a run and slows down out of it. Minecraft pushes an animal to any speed in about three ticks
 * and stops it as fast, so 600 kg of buffalo stood still and then ran 5 blocks a second (the user, 2026-12-24: "so sudden").
 * Used by {@link HeavyTurn}, for an animal that gives it one.
 * <p>
 * It counts in drive, the pace squared, because Minecraft's walking push goes with the square of the pace: drive goes with
 * the real speed, so the speed itself grows evenly, through the walk and the trot into the gallop. A walk or slower is
 * reached at once, as before. A run given up while the animal is free runs out over a few strides; a doing of its own (a
 * butt with its braking in its clip) stops it as it always did.
 */
final class RunUp {
    /** Not moving this many ticks, whatever stood in its way: it builds up from a walk again. */
    private static final int STOOD = 5;
    private static final double MOVED = 0.005;

    private final Mob mob;
    /** The drive of its walk, up to which it is at its pace at once. */
    private final double walk;
    /** What its drive gains a tick, asked each tick (a fright quicker than a charge); what it loses a tick running out. */
    private final DoubleSupplier gains;
    private final double loses;
    /** Whether it is free to run out (not held, no doing of its own). */
    private final BooleanSupplier free;
    private double drive;
    private int stood;
    private boolean runningOut;

    RunUp(Mob mob, double walkPace, DoubleSupplier gains, double loses, BooleanSupplier free) {
        this.mob = mob;
        this.walk = walkPace * walkPace;
        this.gains = gains;
        this.loses = loses;
        this.free = free;
    }

    /** Drive a tick for this many blocks a second gained each second, at an animal's speed attribute (steady speed: 43.3 x its push squared). */
    static double perTick(double blocksPerSecondSquared, double attribute) {
        return blocksPerSecondSquared / 20.0 / (43.3 * attribute * attribute);
    }

    /** The pace it goes at this tick, wanting this one. */
    double toward(double pace) {
        runningOut = false;
        // (its push left from the last tick, not its place: it has not moved yet this tick when this is asked)
        stood = mob.getDeltaMovement().horizontalDistance() < MOVED ? stood + 1 : 0;
        if (stood > STOOD) {
            drive = 0.0;
        }
        double want = pace * pace;
        if (want <= walk && drive <= walk || want < drive && !free.getAsBoolean()) {
            drive = want;
            return pace;
        }
        drive = Math.max(drive, walk);
        drive = want > drive ? Math.min(want, drive + gains.getAsDouble()) : Math.max(want, drive - loses);
        return Math.sqrt(drive);
    }

    /** It wants to go nowhere: pushed on a little slower each tick till it walks, then no more. */
    void runOut() {
        drive -= loses;
        runningOut = drive > walk && free.getAsBoolean() && mob.onGround() && !mob.horizontalCollision && wayOn();
        if (!runningOut) {
            drive = 0.0;
            return;
        }
        mob.setSpeed((float) (Math.sqrt(drive) * mob.getAttributeValue(Attributes.MOVEMENT_SPEED)));
    }

    /** Whether it runs out of a run now: its legs are still going, so no standing clip yet. */
    boolean runningOut() {
        return runningOut;
    }

    /** Let go by what held it: it builds up from a walk again. */
    void again() {
        drive = 0.0;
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
