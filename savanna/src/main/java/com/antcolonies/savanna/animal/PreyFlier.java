package com.antcolonies.savanna.animal;

import com.antcolonies.colony.LandReady;
import javax.annotation.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

/**
 * A prey insect that flies (2026-12-08, {@code docs/plans/prey-batch-2-game.md}: moved out of the sun beetle, written
 * 2026-12-03, so the locust shares it, never a copy): its takeoff played on the ground, then carried along its flight's line
 * ({@link BeetleFlight}, the legs) while its kind's flying doings play, then its landing played on the ground. It flies to
 * food farther than its kind walks to, and away from a danger when its kind says ({@link #flyAwayFrom}): straight away from
 * it give or take 30 degrees, its kind's near to far blocks, nearer when there is no ground to land on there. Anything that
 * stops it on the way ends the flight where it is, and it drops. One with no block moves (the locust) leaps over a step on
 * its route the same way ({@link #pastStep}). Its kind keeps its clips, its numbers and when it may fly.
 */
public abstract class PreyFlier extends PreyInsect {
    /** Its flight now (server; null: on the ground). */
    @Nullable
    private BeetleFlight flight;

    protected PreyFlier(EntityType<? extends PreyFlier> type, Level level) {
        super(type, level);
    }

    // --- what each kind says ------------------------------------------------------------------------------------------

    /** The doing its takeoff starts with, played on the ground (its kind's {@link #after} leads on into its flight). */
    protected abstract byte takeoffDoing();

    /** Whether it is carried along its flight in this doing. */
    protected abstract boolean carried(byte doing);

    /** Its landing's doing, played on the ground at its flight's end. */
    protected abstract byte landDoing();

    /** Its flight's speed (blocks a second). */
    protected abstract double flySpeed();

    /** Food farther than this (blocks) it flies to; nearer it walks. */
    protected abstract double walkUpTo();

    /** Flying off from a danger, it lands this many to this many blocks away. */
    protected abstract int awayNear();

    protected abstract int awayFar();

    /** Whether it may take off now (its hours, its weather). */
    protected abstract boolean mayFly();

    /** Each tick it is carried along its flight, after its move (the locust glides its descent). */
    protected void inFlight(BeetleFlight f) {
    }

    // --- its flight ---------------------------------------------------------------------------------------------------

    /** Whether it is in the air or taking off or landing. */
    public boolean flying() {
        byte d = doing();
        return flight != null || d == takeoffDoing() || carried(d) || d == landDoing();
    }

    @Override
    protected boolean busy() {
        return flying();
    }

    /** No block move while it takes off, flies or lands. */
    @Override
    protected boolean mayStartMove() {
        return super.mayStartMove() && flight == null;
    }

    /** Its feet's place on the ground's top in this column (not in water or lava), or null. */
    @Nullable
    Vec3 landingAt(double x, double z) {
        BlockPos col = BlockPos.containing(x, 0, z);
        if (!LandReady.at(level(), col)) {
            return null;
        }
        BlockPos top = level().getHeightmapPos(Heightmap.Types.MOTION_BLOCKING, col);
        BlockPos under = top.below();
        if (!level().getFluidState(top).isEmpty() || !level().getBlockState(under).isFaceSturdy(level(), under, Direction.UP)) {
            return null;
        }
        return new Vec3(x, top.getY(), z);
    }

    /** Whether it stands on firm ground (also the tick it was put down, before Minecraft has marked it on the ground). */
    boolean standing() {
        if (onGround()) {
            return true;
        }
        BlockPos under = BlockPos.containing(getX(), getY() - 0.01, getZ());
        return getY() - under.getY() <= 1.01 && level().getBlockState(under).isFaceSturdy(level(), under, Direction.UP);
    }

    /**
     * Flies off from this place: straight away from it (a little to one side or the other by {@link #awaySwing}),
     * {@link #awayNear} to {@link #awayFar} blocks, nearer when there is no ground to land on there; it gives up the spot
     * it was on. False when it may not fly now, is off its feet, or no line has room.
     */
    boolean flyAwayFrom(Vec3 from) {
        if (!mayFly() || !standing()) {
            return false;
        }
        double dx = getX() - from.x, dz = getZ() - from.z, d = Math.sqrt(dx * dx + dz * dz);
        double angle = d < 1.0E-3 ? getYRot() * Math.PI / 180.0 : Math.atan2(dz, dx);
        angle += awaySwing() * Math.PI / 180.0;
        int far = awayNear() + Math.floorMod(getId() + tickCount / 20, awayFar() - awayNear() + 1);
        for (int go = far; go >= awayNear() - 4; go -= 2) {
            Vec3 to = landingAt(getX() + Math.cos(angle) * go, getZ() + Math.sin(angle) * go);
            if (to != null && takeOff(to)) {
                leaveSpot();
                return true;
            }
        }
        return false;
    }

    /** How far to one side of straight away it flies off (degrees, -30 to 30, by itself and the time). */
    private int awaySwing() {
        return Math.floorMod(getId() * 37 + tickCount / 20, 61) - 30;
    }

    /** Far food (and far cover) by air, near on foot. */
    @Override
    protected boolean goTo(BlockPos spot) {
        Vec3 to = Vec3.atBottomCenterOf(spot);
        double dx = to.x - getX(), dz = to.z - getZ();
        if (dx * dx + dz * dz > walkUpTo() * walkUpTo() && mayFly() && standing() && takeOff(to)) {
            return true;
        }
        return super.goTo(spot);
    }

    /** Plans a flight to this place (its feet's place on the ground there) and starts its takeoff; false when no line there has room. */
    boolean takeOff(Vec3 to) {
        BeetleFlight f = BeetleFlight.plan(this, to, flySpeed() / 20.0);
        if (f == null) {
            return false;
        }
        halt();
        rider().cut();
        flight = f;
        setDeltaMovement(Vec3.ZERO);
        setDoing(takeoffDoing());
        return true;
    }

    /** In a carried doing it is carried along its line; taking off and landing it stands where it is. */
    @Override
    public void travel(Vec3 travelVector) {
        if (level().isClientSide || flight == null) {
            super.travel(travelVector);
            return;
        }
        if (!carried(doing())) {
            setDeltaMovement(Vec3.ZERO);                 // taking off: on the ground, readying
            return;
        }
        setNoGravity(true);
        Vec3 want = flight.next();
        Vec3 step = want.subtract(position());
        setYRot(flight.heading());
        yBodyRot = getYRot();
        yHeadRot = getYRot();
        move(MoverType.SELF, step);
        setDeltaMovement(step);
        resetFallDistance();
        boolean stopped = position().distanceToSqr(want) > 0.15 * 0.15;
        if (flight.done() || stopped) {
            // down (or stopped on the way: it drops where it is)
            flight = null;
            setNoGravity(false);
            setDeltaMovement(Vec3.ZERO);
            setDoing(stopped && !onGround() ? CALM : landDoing());
            return;
        }
        inFlight(flight);
    }

    /**
     * No block moves: a step up or down on its route within its next steps, near, and it flies over it, landing on the
     * step's far level a step past it (the locust's leap, its card: it has no climb). Run after its route's own step.
     */
    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        if (moves() != null || flight != null || doing() != CALM || !onTheWay() || !mayFly() || !standing()) {
            return;
        }
        Vec3 past = pastStep(1.6, true);
        if (past != null) {
            takeOff(past);
        }
    }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide) {
            return;
        }
        byte d = doing();
        if (flight != null && d != takeoffDoing() && !carried(d)) {
            flight = null;                               // its flight broken off (hurt, led): back on its feet
            setNoGravity(false);
        } else if (flight == null && carried(d)) {
            setDoing(CALM);                              // a takeoff whose flight was broken off: nothing to fly
        }
    }

    @Override
    protected void hurtBy(DamageSource source) {
        if (flight != null) {
            flight = null;
            setNoGravity(false);
            setDoing(CALM);
        }
        super.hurtBy(source);
    }

    /** Killed as it takes off or flies: its flight is over, and it drops where it was (its body flew on, dead: review R16-7). */
    @Override
    public void die(DamageSource source) {
        super.die(source);
        if (!level().isClientSide && flight != null) {
            flight = null;
            setNoGravity(false);
            setDeltaMovement(Vec3.ZERO);
        }
    }

    /**
     * Saved in the air: Minecraft keeps "no gravity", its flight is not kept, so it hung there for good (review
     * R16-1). It drops to the ground and goes on.
     */
    @Override
    public void readAdditionalSaveData(net.minecraft.nbt.CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        setNoGravity(false);
    }

    /** Never hurt by falling (it opens its wings). */
    @Override
    public boolean causeFallDamage(float distance, float multiplier, DamageSource source) {
        return false;
    }

    @Override
    protected String aboutMore() {
        return super.aboutMore() + ", flight " + (flight == null ? "-" : String.format("%.1f blocks to %.1f %.1f %.1f", flight.length(), flight.end().x, flight.end().y, flight.end().z));
    }

    /** For tests: flies off from this place now ({@link #flyAwayFrom}). */
    public boolean flyAwayFromForTests(Vec3 from) {
        return flyAwayFrom(from);
    }

    /** For tests: its flight's landing place (null: none). */
    @Nullable
    public Vec3 landingForTests() {
        return flight == null ? null : flight.end();
    }
}
