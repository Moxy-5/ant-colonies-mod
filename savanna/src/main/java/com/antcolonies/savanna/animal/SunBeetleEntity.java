package com.antcolonies.savanna.animal;

import javax.annotation.Nullable;

import com.antcolonies.entity.body.BlockMoves;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * The African sun beetle (<i>Pachnoda marginata</i>, a flower chafer; 2026-12-03, {@code
 * docs/plans/tarantula-and-prey-game.md}; Neon's model and 10 clips, {@code docs/handoff/prey_batch1.md}). Fun first,
 * inspired by the real golden-edged chafer of sunny days; every number my pick.
 * <p>
 * Out on sunny days (8:00 to 17:00, not in rain), still under a plant at night and in rain. It eats at flowers and at the
 * sap at the foot of a living acacia's trunk ({@code fruit_nibble} 15 s, facing the trunk), and goes to the next by air
 * when it is more than {@link #WALK_UP_TO} blocks off: its open-elytra takeoff ({@code buzz_takeoff}) on the ground, its
 * flight ({@code buzz_fly}, {@link #FLY_SPEED} blocks a second, {@link BeetleFlight}), and its landing ({@code buzz_land})
 * on the ground; nearer, it walks. Anything within 2.5 blocks (a crouching player 1.2) and it flies 8 to 12 blocks away;
 * in rain or at night it scuttles off instead.
 */
public class SunBeetleEntity extends PreyInsect {
    public static final byte NIBBLE = 1, TAKEOFF = 2, FLY = 3, LAND = 4;
    static final String[] CLIPS = {"idle", "fruit_nibble", "buzz_takeoff", "buzz_fly", "buzz_land"};
    /** Neon's drawn scale (0.23 blocks long). */
    public static final float MODEL_SCALE = 0.145F;
    public static final BlockMoves MOVES = BlockMoves.of(SunBeetleEntity.class, com.antcolonies.savanna.SavannaMod.MODID, "sun_beetle");
    /** Out from 8:00 to 17:00 (and not in rain). */
    static final long OUT_FROM = 2000L, OUT_TO = 11000L;
    /** A meal of 15 s; a rest of 20 s after. */
    static final int FEED_TICKS = 300, FULL_TICKS = 400;
    /** Its flight's speed (blocks a second), and the farthest it walks to food (blocks). */
    static final double FLY_SPEED = 2.5, WALK_UP_TO = 4.0;
    /** Startled, it flies this far away (blocks), a little more each time by its place. */
    static final int AWAY_NEAR = 8, AWAY_FAR = 12;

    /** Its flight now (server; null: on the ground), and where it is to land. */
    @Nullable
    private BeetleFlight flight;

    public SunBeetleEntity(EntityType<? extends SunBeetleEntity> type, Level level) {
        super(type, level);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return PathfinderMob.createMobAttributes().add(Attributes.MAX_HEALTH, 2.0).add(Attributes.MOVEMENT_SPEED, 0.25)
                .add(Attributes.STEP_HEIGHT, 1.0).add(Attributes.FOLLOW_RANGE, 20.0);
    }

    @Override
    public String model() {
        return "sun_beetle";
    }

    @Override
    public float modelScale() {
        return MODEL_SCALE;
    }

    @Override
    protected BlockMoves moves() {
        return MOVES;
    }

    /** Its legs stand about 12 px out from its middle line (0.23 blocks across its legs). */
    @Override
    protected double feetOutPx() {
        return 12.0;
    }

    @Override
    protected String[] doingClips() {
        return CLIPS;
    }

    @Override
    protected double drawDistance() {
        return 28.0;
    }

    /** After the takeoff its flight; after the landing, calm. */
    @Override
    protected byte after(byte doing) {
        return doing == TAKEOFF ? FLY : CALM;
    }

    /** No block move while it takes off, flies or lands. */
    @Override
    protected boolean mayStartMove() {
        return super.mayStartMove() && flight == null;
    }

    @Override
    protected boolean outNow() {
        return between(OUT_FROM, OUT_TO) && !level().isRainingAt(blockPosition().above());
    }

    /** Whether it may fly now: by day and dry. */
    boolean mayFly() {
        return outNow();
    }

    /** Whether it is in the air or taking off or landing. */
    public boolean flying() {
        byte d = doing();
        return flight != null || d == TAKEOFF || d == FLY || d == LAND;
    }

    @Override
    protected boolean busy() {
        return flying();
    }

    /** Flowers, and the ground beside a living acacia's trunk (its sap). */
    @Override
    protected boolean foodAt(BlockPos p, BlockState s) {
        if (s.is(BlockTags.SMALL_FLOWERS)) {
            return true;
        }
        if (!s.canBeReplaced() && !s.isAir()) {
            return false;
        }
        return trunkBeside(p) != null;
    }

    /** A living acacia trunk beside this spot (north, south, east or west), or null. */
    @Nullable
    private BlockPos trunkBeside(BlockPos p) {
        for (Direction d : Direction.Plane.HORIZONTAL) {
            BlockPos t = p.relative(d);
            if (level().getBlockState(t).getBlock() instanceof com.antcolonies.savanna.block.AcaciaTrunkBlock) {
                return t;
            }
        }
        return null;
    }

    /** At the sap it faces the trunk. */
    @Override
    @Nullable
    protected Vec3 faceAt(BlockPos spot) {
        BlockPos t = trunkBeside(spot);
        return t == null ? null : Vec3.atCenterOf(t);
    }

    @Override
    protected int foodReach() {
        return 16;
    }

    @Override
    protected byte feedDoing() {
        return NIBBLE;
    }

    @Override
    protected int feedTicks() {
        return FEED_TICKS;
    }

    @Override
    protected int fullTicks() {
        return FULL_TICKS;
    }

    /** A player 2.5 blocks (crouching 1.2), the spider 2.5, a big animal on the move 2. */
    @Override
    protected double dangerReach(Entity e) {
        if (e instanceof Player p) {
            return p.isCrouching() ? 1.2 : 2.5;
        }
        return e instanceof KingBaboonSpiderEntity ? 2.5 : 2.0;
    }

    @Override
    protected double touchReach() {
        return 0.5;
    }

    /** It has no hunker: by day it flies off, else it scuttles (its idle, never played as a stand). */
    @Override
    protected byte hunkerDoing() {
        return CALM;
    }

    @Override
    protected int keptNearTicks() {
        return 1;
    }

    @Override
    protected int fleeFar() {
        return 4;
    }

    /**
     * By day and dry it flies off from what came near: straight away from it (a little to one side or the other by
     * {@link #awaySwing}), {@link #AWAY_NEAR} to {@link #AWAY_FAR} blocks, nearer when there is no ground to land on
     * there; it gives up the spot it was on. At night, in rain or with no flight, it scuttles off.
     */
    @Override
    protected boolean startled(Entity danger) {
        if (mayFly() && standing()) {
            double dx = getX() - danger.getX(), dz = getZ() - danger.getZ(), d = Math.sqrt(dx * dx + dz * dz);
            double angle = d < 1.0E-3 ? getYRot() * Math.PI / 180.0 : Math.atan2(dz, dx);
            angle += awaySwing() * Math.PI / 180.0;
            int far = AWAY_NEAR + Math.floorMod(getId() + tickCount / 20, AWAY_FAR - AWAY_NEAR + 1);
            for (int go = far; go >= AWAY_NEAR - 4; go -= 2) {
                Vec3 to = landingAt(getX() + Math.cos(angle) * go, getZ() + Math.sin(angle) * go);
                if (to != null && takeOff(to)) {
                    leaveSpot();
                    return true;
                }
            }
        }
        flee(danger.position());
        return true;
    }

    /** How far to one side of straight away it flies off (degrees, -30 to 30, by itself and the time). */
    private int awaySwing() {
        return Math.floorMod(getId() * 37 + tickCount / 20, 61) - 30;
    }

    /** Its feet's place on the ground's top in this column (not in water or lava), or null. */
    @Nullable
    private Vec3 landingAt(double x, double z) {
        BlockPos col = BlockPos.containing(x, 0, z);
        if (!level().isLoaded(col)) {
            return null;
        }
        BlockPos top = level().getHeightmapPos(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, col);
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

    /** Far food by air, near food on foot. */
    @Override
    protected boolean goTo(BlockPos spot) {
        Vec3 to = Vec3.atBottomCenterOf(spot);
        double dx = to.x - getX(), dz = to.z - getZ();
        if (dx * dx + dz * dz > WALK_UP_TO * WALK_UP_TO && mayFly() && standing() && takeOff(to)) {
            return true;
        }
        return super.goTo(spot);
    }

    /** Plans a flight to this place (its feet's place on the ground there) and starts its takeoff; false when no line there has room. */
    boolean takeOff(Vec3 to) {
        BeetleFlight f = BeetleFlight.plan(this, to, FLY_SPEED / 20.0);
        if (f == null) {
            return false;
        }
        halt();
        rider().cut();
        flight = f;
        setDoing(TAKEOFF);
        return true;
    }

    /** On its flight it is carried along its line; taking off and landing it stands where it is. */
    @Override
    public void travel(Vec3 travelVector) {
        if (level().isClientSide || flight == null) {
            super.travel(travelVector);
            return;
        }
        byte d = doing();
        if (d != FLY) {
            setDeltaMovement(Vec3.ZERO);                 // taking off: on the ground, wings opening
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
            setDoing(stopped && !onGround() ? CALM : LAND);
        }
    }

    @Override
    public void tick() {
        super.tick();
        if (!level().isClientSide && flight != null && doing() != TAKEOFF && doing() != FLY) {
            flight = null;                               // its flight broken off (hurt, led): back on its feet
            setNoGravity(false);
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

    @Override
    protected String aboutMore() {
        return super.aboutMore() + ", flight " + (flight == null ? "-" : String.format("%.1f blocks to %.1f %.1f %.1f", flight.length(), flight.end().x, flight.end().y, flight.end().z));
    }

    /** For tests: its flight's landing place (null: none). */
    @Nullable
    public Vec3 landingForTests() {
        return flight == null ? null : flight.end();
    }

    /** In the spider's jaws: its wing case popped at the beat {@code wings}, its hind wing buzzing (the hunt plan's part E). */
    @Override
    protected void duetBeat(String beat) {
        super.duetBeat(beat);
        if (beat.equals("wings")) {
            playSound(SoundEvents.BEE_LOOP_AGGRESSIVE, 0.5F, 1.4F);
        }
    }

    @Override
    @Nullable
    protected SoundEvent getAmbientSound() {
        return doing() == FLY ? SoundEvents.BEE_LOOP : null;
    }

    @Override
    public int getAmbientSoundInterval() {
        return 20;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.SILVERFISH_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.SILVERFISH_DEATH;
    }

    @Override
    protected float getSoundVolume() {
        return 0.15F;
    }

    @Override
    public float getVoicePitch() {
        return 1.6F + (random.nextFloat() - 0.5F) * 0.1F;
    }

    @Override
    protected void playStepSound(BlockPos pos, BlockState state) {
    }

    /** Never hurt by falling (it opens its wings). */
    @Override
    public boolean causeFallDamage(float distance, float multiplier, DamageSource source) {
        return false;
    }
}
