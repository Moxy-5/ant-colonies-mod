package com.antcolonies.savanna.animal;

import java.util.function.Predicate;

import javax.annotation.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PathfinderMob;

/**
 * A hungry hunter's way to prey it cannot see yet ({@code docs/plans/real-hunger.md}): it knows of the nearest it may take
 * within {@link #FAR} (its nose and its memory, not its eyes) and walks there in legs ({@link Trip}), until its own hunt sees
 * it. One it finds no way to is left out for a while, its whole herd with it. It only walks: when to search, and the hunt, are its owner's. Not
 * saved: after a load it looks again. All numbers my picks.
 */
final class PreySearch<T extends LivingEntity> {
    /**
     * It knows of prey this far off (blocks: over most of the land that runs about a player; at 200 a clan starved for five
     * days with two herds 260 and more off, counted 2026-12-23), and this far up and down.
     */
    static final double FAR = 400.0, UP = 40.0;
    /** It looks again after finding none, and sets its way anew to prey that has moved, this often (ticks). */
    static final int LOOK_EVERY = 200, AIM_EVERY = 200;
    /** Prey it has no way to is left out this long (ticks), and all of its kind this near it (blocks: its herd, behind the same water). */
    static final int LEFT_FOR = 2400;
    static final double HERD = 24.0;

    private final PathfinderMob mob;
    private final Class<T> kind;
    private final Predicate<T> may;
    private final Trip trip = new Trip();
    private final GivenUp noWay = new GivenUp();
    @Nullable
    private T prey;
    private int nextLook, aimedAt;

    /** {@code may}: which it may take (its own rule; those in land that stands still are left out here). */
    PreySearch(PathfinderMob mob, Class<T> kind, Predicate<T> may) {
        this.mob = mob;
        this.kind = kind;
        this.may = may;
    }

    /** Whom it is on its way to, or null. */
    @Nullable
    T prey() {
        return prey;
    }

    /** Looks for the nearest to set out for, at most every {@link #LOOK_EVERY}; whether it has one. */
    boolean look() {
        if (prey != null && good(prey)) {
            return true;
        }
        prey = null;
        if (mob.tickCount < nextLook) {
            return false;
        }
        nextLook = mob.tickCount + LOOK_EVERY + mob.getId() % 20;
        double best = Double.MAX_VALUE;
        for (T e : mob.level().getEntitiesOfClass(kind, mob.getBoundingBox().inflate(FAR, UP, FAR), this::good)) {
            double d = mob.distanceToSqr(e);
            if (LiveLand.edgeNear((ServerLevel) mob.level(), e.blockPosition(), LiveLand.SHALLOW)) {
                d += FAR * FAR * 3.0;                        // (by the edge of the running land: only if there is none farther in)
            }
            if (d < best && !noWay.has(e.getUUID(), mob.tickCount) && !LiveLand.tooNear(e)) {
                best = d;
                prey = e;
            }
        }
        if (prey != null) {
            aim();
        }
        return prey != null;
    }

    private boolean good(T e) {
        return e != mob && e.isAlive() && !e.isRemoved() && may.test(e) && mob.level() instanceof ServerLevel level
                && level.isPositionEntityTicking(e.blockPosition());
    }

    private void aim() {
        trip.to(prey.blockPosition());
        aimedAt = mob.tickCount;
    }

    /**
     * One tick on its way at this pace (a move control share); true once within {@code near} blocks of its prey. False with
     * {@link #prey} null: it is lost, or there is no way to it (left out for a while).
     */
    boolean walk(double pace, double near) {
        if (prey == null || !good(prey)) {
            drop();
            return false;
        }
        if (HomeGroup.flat(mob.position(), prey.getX(), prey.getZ()) <= near) {
            mob.getNavigation().stop();
            trip.drop();
            return true;
        }
        if (!mob.onGround() && !mob.isInWater()) {
            return false;                                    // (no route starts in the air: it would count as no way there)
        }
        BlockPos at = trip.stand();
        if (at == null || mob.tickCount - aimedAt > AIM_EVERY && HomeGroup.flat(prey.position(), at) > near / 2.0) {
            aim();
        }
        switch (trip.step(mob, pace, near / 2.0, near)) {
            case ARRIVED -> aim();                           // (it has moved on since: after it)
            case CANNOT_REACH, UNLOADED -> {
                for (T e : mob.level().getEntitiesOfClass(kind, prey.getBoundingBox().inflate(HERD))) {
                    noWay.leave(e.getUUID(), mob.tickCount, LEFT_FOR);
                }
                drop();
            }
            default -> {
            }
        }
        return false;
    }

    /** Drops its way (it hunts now, or something else has it). */
    void drop() {
        prey = null;
        trip.drop();
    }
}
