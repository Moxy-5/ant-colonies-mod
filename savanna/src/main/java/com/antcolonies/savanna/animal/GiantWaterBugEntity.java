package com.antcolonies.savanna.animal;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import javax.annotation.Nullable;

import com.antcolonies.entity.body.BlockMoves;
import com.antcolonies.savanna.block.HippoGrassBlock;
import com.antcolonies.savanna.block.ReedBlock;
import com.antcolonies.savanna.block.plant.BlueNileLotusBlock;
import com.antcolonies.savanna.registry.WoodlandPlantBlocks;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.Vec3;

/**
 * The giant water bug, the "toe-biter" ({@code docs/plans/giant-water-bug-game.md}, "my picks" there; Neon's card
 * {@code docs/handoff/giant_water_bug.md}): a big flat bug of still and slow water, fun first, inspired by the real
 * <i>Lethocerus</i>.
 *
 * <p>Step 1, the bug in the water: it lives round its home water. It hangs head down just under the surface from a hang
 * spot within {@link #REACH} blocks of home ({@code hang_breathe}, the clip carrying the tilt), the tips of its breathing
 * straps at the surface: best a reed stem standing in the water, then the edge of a floating mat or pad (hippo grass, a
 * lily pad, the lotus), then the bank, always the top block of the water, facing out over open water with its back to what
 * it clings to ({@link #hangsNear}). It swims between spots ({@code swim}, 0.6 blocks a second) on the flight planner the
 * bees, the dragonfly and the moth fly on ({@link HoverFlight}, taught water); after {@link #MOVE_ON} empty ticks hungry
 * it moves to another spot. Hit, it darts off along the bottom ({@code swim_fast}) and settles there. It breathes at the
 * surface, so it never drowns (it is in Minecraft's {@code can_breathe_under_water} entity tag); in the water its phases place it every tick (no physics), so it never sinks or drifts while
 * it lives. Dead, it sinks to the bed. Out of the water (put on land) it drops to the ground and keeps still
 * ({@code idle}) for now: crawling and flying back are steps 3 and 4.
 */
public class GiantWaterBugEntity extends SmallCreature {
    /** Neon's drawn scale (0.51 blocks long, 0.77 across its open wings: 1 model px a hundredth of a block). */
    public static final float MODEL_SCALE = 0.16F;
    /** Its two coats: the olive-tan dead leaf and the dark river mahogany. */
    public static final String[] COATS = {"", "_mahogany"};
    public static final int OLIVE = 0, MAHOGANY = 1;
    /** Of every hundred, this many wear the mahogany (Neon's card: about 35 in 100). */
    static final int MAHOGANY_IN_100 = 35;
    /** Its clips blend over this many ticks (its body plan's {@code checks.blend}: at the small creatures' 4 one change jumps). */
    static final int OWN_BLEND = 6;

    public static final byte HANG = 1, SWIM = 2, SWIM_FAST = 3;
    static final String[] CLIPS = {"idle", "hang_breathe", "swim", "swim_fast"};

    /** Its body for the water it needs (half its width and its height, blocks) and its swim's speed (0.6 blocks a second). */
    public static final HoverFlight.Wings WINGS = new HoverFlight.Wings(0.24, 0.12, 0.6 / 20.0, true);
    /** Its dart's speed (blocks a tick: 1.8 blocks a second); played as {@code swim_fast} above this (blocks a tick). */
    public static final double DART_SPEED = 1.8 / 20.0, FAST_FROM = 0.05;
    /** Its hang spots are within this many blocks of its home. */
    public static final int REACH = 8;
    /** A hang spot's kinds, best first. */
    public static final int REED = 0, COVER = 1, BANK = 2, OPEN = 3;
    /** A worse kind of spot is worth this many blocks farther off (a reed 6 blocks farther than a bank still wins). */
    static final double KIND_BLOCKS = 3.0;
    /**
     * In {@code hang_breathe} the tips of its breathing straps are 0.29 to 0.32 blocks over its feet at size 1 (measured on
     * Neon's clip), its tail 0.28 behind them: its feet are put this far under the surface, so the tips just break it.
     */
    public static final double STRAPS_UP = 0.29;
    /** At the bank its feet are this far out from the bank's face (size 1): its tail tip 0.02 off it. */
    static final double BANK_OUT = 0.30;
    /** At a reed its feet are this far out from the stems' middle (size 1): its tail among the stems. */
    static final double REED_OUT = 0.20;
    /** Its hang's heading is off square by at most this much (degrees; fixed for each spot, so a bed of bugs is never in step). */
    static final float HANG_SKEW = 15.0F;
    /** Another bug's spot this near (blocks) takes a spot. */
    static final double TAKEN_NEAR = 0.8;
    /** Hungry and nothing in reach this long hanging (ticks: 3 minutes), it moves to another spot. */
    public static final int MOVE_ON = 3600;
    /** Hit, it darts this far off (blocks). */
    static final double DART_NEAR = 3.0, DART_FAR = 5.0;
    /** How far it turns a tick swimming, and turning round on its hang spot (degrees). */
    static final float TURN = 12.0F, HANG_TURN = 9.0F;
    /** Its body tilts to its swim's climb at most this much (degrees). */
    static final float PITCH_MOST = 25.0F;
    /**
     * Dead in the water it sinks this fast (blocks a tick: 1.2 blocks a second, my pick; Minecraft's own sinking, half a
     * block a second, outlasted its body in water 3 deep) and lies this long (ticks): to the bed first.
     */
    static final double SINK = 0.06;
    static final int SINKS = 100;

    private static final EntityDataAccessor<Byte> DATA_COAT = SynchedEntityData.defineId(GiantWaterBugEntity.class, EntityDataSerializers.BYTE);

    /** What it does now (the server's): hanging at a spot, swimming, or out of the water. */
    public enum Phase {
        HANG, SWIM, OUT
    }

    /** A hang spot: where its feet are, the way it faces and its kind ({@link #REED} to {@link #OPEN}). */
    public record Hang(Vec3 at, float yaw, int kind) {
    }

    // ---- the server's
    private Phase phase = Phase.HANG;
    private int phaseTicks;
    @Nullable
    private HoverFlight swim;
    /** The spot it hangs at or swims to (null on a dart: it looks for one where it ends). */
    @Nullable
    private Hang hang;
    /** The tick it last ate (step 2: its meals); hungry since. */
    private int fedAt = -100000;
    /** Put down or loaded with no spot saved: it looks on its first tick where it is ({@link #settleWhereItIs}). */
    private boolean settle = true;

    public GiantWaterBugEntity(EntityType<? extends GiantWaterBugEntity> type, Level level) {
        super(type, level);
        noPhysics = true;
        setNoGravity(true);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return PathfinderMob.createMobAttributes().add(Attributes.MAX_HEALTH, 4.0).add(Attributes.MOVEMENT_SPEED, 0.25)
                .add(Attributes.FOLLOW_RANGE, 16.0);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_COAT, (byte) OLIVE);
    }

    // --- what a small creature says -----------------------------------------------------------------------------------

    @Override
    public String model() {
        return "giant_water_bug";
    }

    @Override
    public float modelScale() {
        return MODEL_SCALE;
    }

    /** It has no walking gait: in the water its phases place it (its crawl on land comes with step 3). */
    @Override
    protected boolean walks() {
        return false;
    }

    @Override
    protected BlockMoves moves() {
        return null;
    }

    @Override
    protected double feetOutPx() {
        return 20.0;
    }

    @Override
    protected String[] doingClips() {
        return CLIPS;
    }

    @Override
    protected int blend() {
        return OWN_BLEND;
    }

    @Override
    protected double drawDistance() {
        return 32.0;
    }

    @Override
    public int coat() {
        return Mth.clamp(entityData.get(DATA_COAT), 0, COATS.length - 1);
    }

    public void setCoat(int coat) {
        entityData.set(DATA_COAT, (byte) Mth.clamp(coat, 0, COATS.length - 1));
    }

    // --- its body: placed by its phases in the water ---------------------------------------------------------------------

    /**
     * In the water no game movement while it lives (its phases place it); out of it it falls and stands; dead in the water
     * it sinks at its own pace ({@link #SINK}), dead out of it it drops.
     */
    @Override
    public void travel(Vec3 travelVector) {
        if (isDeadOrDying() && isInWater()) {
            Vec3 m = getDeltaMovement();
            setDeltaMovement(m.x * 0.5, -SINK, m.z * 0.5);
            move(MoverType.SELF, getDeltaMovement());
        } else if (isDeadOrDying() || phase == Phase.OUT) {
            super.travel(travelVector);
        }
    }

    /** No current carries it while it lives (its phases place it). */
    @Override
    public boolean isPushedByFluid() {
        return !isAlive();
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    protected void doPush(Entity other) {
    }

    @Override
    public boolean causeFallDamage(float distance, float multiplier, DamageSource source) {
        return false;
    }

    @Override
    public void die(DamageSource source) {
        super.die(source);
        swim = null;
        noPhysics = false;
        setNoGravity(false);                             // it sinks (or drops) where it died
        pitchTo(0.0F);
    }

    /** Dead in the water it lies long enough to sink to the bed first. */
    @Override
    protected int liesDead() {
        return isInWater() ? SINKS : super.liesDead();
    }

    /** In the water: its phases place it, no physics; out of it: it falls and stands as any animal. */
    private void waterMode(boolean inWater) {
        noPhysics = inWater;
        setNoGravity(inWater);
        if (inWater) {
            setDeltaMovement(Vec3.ZERO);
        }
    }

    /** Whether its feet are in water. */
    boolean wet() {
        return level().getFluidState(BlockPos.containing(getX(), getY() + 0.05, getZ())).is(FluidTags.WATER);
    }

    /** Its body tilted this much (degrees, nose up; 0 level), eased there on the players' side. */
    private void pitchTo(float pitch) {
        plantPose(pitch, PLANT_OFF);
    }

    // --- its mind -------------------------------------------------------------------------------------------------------

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        if (led || isDeadOrDying() || duet().on() || held() || !(level() instanceof ServerLevel level)) {
            return;
        }
        if (super.home() == null) {                      // summoned with data (no finalizeSpawn): its water, as a spawned one
            BlockPos w = waterNear(level, blockPosition(), REACH);
            setHome(w != null ? w : blockPosition());
        }
        if (settle) {
            settle = false;
            settleWhereItIs(level);
        }
        phaseTicks++;
        switch (phase) {
            case HANG -> hanging(level);
            case SWIM -> swimming(level);
            case OUT -> ashore(level);
        }
    }

    /** Whether it is hungry (step 1 has no meals yet: it always is). */
    public boolean hungry() {
        return tickCount - fedAt > 0;
    }

    /** Put down, loaded with no spot, or come into the water: in the water it goes to a hang spot, out of it it drops. */
    void settleWhereItIs(ServerLevel level) {
        swim = null;
        if (!wet()) {
            waterMode(false);
            hang = null;
            setDoing(CALM);
            setPhase(Phase.OUT);
            return;
        }
        waterMode(true);
        goToSpot(level, null);
    }

    /**
     * Swims to the best hang spot it can get to (the nearest one when {@code from} is null, else one of the few best that
     * is not {@code from}); with none it hangs at the top of the water where it is, and with no way up there where it is.
     */
    private void goToSpot(ServerLevel level, @Nullable Hang from) {
        List<Hang> spots = freeSpots(level);
        if (from != null) {
            spots.removeIf(h -> h.at.distanceTo(from.at) < TAKEN_NEAR);
            int few = Math.min(4, spots.size());
            if (few > 1) {                               // one of the few best, so it does not shuttle between two
                spots.add(0, spots.remove(random.nextInt(few)));
            }
        }
        for (int i = 0; i < Math.min(6, spots.size()); i++) {
            if (swimTo(level, spots.get(i), WINGS.cruise())) {
                return;
            }
        }
        BlockPos top = topWater(level, Mth.floor(getX()), Mth.floor(getZ()));
        if (top != null && from == null) {
            Hang free = new Hang(new Vec3(getX(), top.getY() + surfaceIn(level, top) - STRAPS_UP * getScale(), getZ()), getYRot(), OPEN);
            if (swimTo(level, free, WINGS.cruise())) {
                return;
            }
        }
        if (from == null) {
            startHang(new Hang(position(), getYRot(), OPEN));
        } else {
            phaseTicks = 0;                              // nowhere else to go: it hangs on where it is
        }
    }

    /** Starts swimming to a spot (or along the bottom on a dart, {@code to} with no spot); false when no way there. */
    private boolean swimTo(ServerLevel level, Hang to, double speed) {
        if (position().distanceTo(to.at) < 0.02) {
            startHang(to);
            return true;
        }
        HoverFlight f = HoverFlight.plan(level, WINGS, position(), to.at, swim != null ? swim.velocity() : Vec3.ZERO, speed);
        if (f == null) {
            return false;
        }
        swim = f;
        hang = to.kind < 0 ? null : to;
        setPhase(Phase.SWIM);
        return true;
    }

    private void setPhase(Phase p) {
        phase = p;
        phaseTicks = 0;
    }

    private void startHang(Hang h) {
        swim = null;
        hang = h;
        setPos(h.at.x, h.at.y, h.at.z);
        setDeltaMovement(Vec3.ZERO);
        pitchTo(0.0F);
        setPhase(Phase.HANG);
    }

    private void hanging(ServerLevel level) {
        if (hang == null) {
            settleWhereItIs(level);
            return;
        }
        setPos(hang.at.x, hang.at.y, hang.at.z);
        setDeltaMovement(Vec3.ZERO);
        if (Math.abs(Mth.wrapDegrees(hang.yaw - getYRot())) > 1.0F) {
            turnTo(hang.yaw, HANG_TURN);                 // round to face out, its oars paddling
            setDoing(SWIM);
            return;
        }
        setDoing(HANG);
        if (hungry() && phaseTicks > MOVE_ON) {
            goToSpot(level, hang);
        }
    }

    private void swimming(ServerLevel level) {
        if (swim == null) {
            settleWhereItIs(level);
            return;
        }
        Vec3 at = swim.step(position());
        Vec3 v = swim.velocity();
        setPos(at.x, at.y, at.z);
        setDeltaMovement(v);
        double flat = Math.sqrt(v.x * v.x + v.z * v.z);
        if (flat > 0.004) {
            turnTo((float) (Mth.atan2(v.z, v.x) * Mth.RAD_TO_DEG) - 90.0F, TURN);
        }
        double speed = v.length();
        pitchTo(speed > 0.004 ? Mth.clamp((float) (Mth.atan2(v.y, flat) * Mth.RAD_TO_DEG), -PITCH_MOST, PITCH_MOST) : 0.0F);
        setDoing(speed > FAST_FROM ? SWIM_FAST : SWIM);
        if (swim.there(at)) {
            swim = null;
            if (hang != null) {
                startHang(hang);
            } else {
                setHome(blockPosition());                // a dart's end: its home now, a spot near it
                goToSpot(level, null);
            }
        } else if (swim.late()) {
            settleWhereItIs(level);                      // something in its way: it looks again
        }
    }

    private void ashore(ServerLevel level) {
        setDoing(CALM);
        if (phaseTicks % 10 == 0 && wet()) {
            settleWhereItIs(level);                      // fallen or put into the water
        }
    }

    /** Hit: in the water it darts off along the bottom away from what hit it and settles at a spot there. */
    @Override
    protected void hurtBy(DamageSource source) {
        if (phase == Phase.OUT || !(level() instanceof ServerLevel level)) {
            return;
        }
        Entity by = source.getEntity();
        dartFrom(level, by != null ? by.position() : position().add(random.nextDouble() - 0.5, 0, random.nextDouble() - 0.5));
    }

    /** Darts 3 to 5 blocks straight away from a place (a little to one side), along the bottom. */
    void dartFrom(ServerLevel level, Vec3 from) {
        double a = Math.atan2(getZ() - from.z, getX() - from.x) + (random.nextDouble() - 0.5) * Math.PI / 3;
        for (int tries = 0; tries < 8; tries++) {
            double far = DART_NEAR + random.nextDouble() * (DART_FAR - DART_NEAR);
            double x = getX() + Math.cos(a) * far, z = getZ() + Math.sin(a) * far;
            BlockPos bed = bedWater(level, Mth.floor(x), Mth.floor(z));
            if (bed != null && swimTo(level, new Hang(new Vec3(x, bed.getY() + 0.02, z), getYRot(), -1), DART_SPEED)) {
                return;
            }
            a += (tries % 2 == 0 ? 1 : -1) * (tries + 1) * Math.PI / 8;
        }
    }

    // --- its water and its hang spots --------------------------------------------------------------------------------------

    /**
     * The top block of the water in a column, when it is a water source (with no water over it; a plant over it or in it
     * may be), or null: dry land, or water under something solid.
     */
    @Nullable
    public static BlockPos topWater(LevelReader level, int x, int z) {
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos(x, 0, z);
        if (!level.hasChunkAt(p)) {
            return null;
        }
        int top = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z) - 1;
        for (int y = top; y >= top - 3; y--) {
            p.setY(y);
            FluidState f = level.getFluidState(p);
            if (f.is(FluidTags.WATER)) {
                return f.isSource() ? p.immutable() : null;
            }
            BlockState s = level.getBlockState(p);
            if (!cover(level, p, s) && !s.getCollisionShape(level, p).isEmpty()) {
                return null;
            }
        }
        return null;
    }

    /** The water block on the bed under a column's top water, or null. */
    @Nullable
    static BlockPos bedWater(LevelReader level, int x, int z) {
        BlockPos w = topWater(level, x, z);
        if (w == null) {
            return null;
        }
        while (level.getFluidState(w.below()).is(FluidTags.WATER) && w.getY() > level.getMinBuildHeight()) {
            w = w.below();
        }
        return w;
    }

    /** The top water within this many blocks of a place nearest it, or null. */
    @Nullable
    public static BlockPos waterNear(LevelReader level, BlockPos at, int reach) {
        BlockPos best = null;
        double bestD = Double.MAX_VALUE;
        for (int dx = -reach; dx <= reach; dx++) {
            for (int dz = -reach; dz <= reach; dz++) {
                double d = dx * dx + dz * dz;
                if (d >= bestD || d > reach * reach) {
                    continue;
                }
                BlockPos w = topWater(level, at.getX() + dx, at.getZ() + dz);
                if (w != null) {
                    best = w;
                    bestD = d;
                }
            }
        }
        return best;
    }

    /** A plant floating on the water it can hang under: a hippo grass mat, a lily pad, the lotus's pads. */
    static boolean cover(LevelReader level, BlockPos p, BlockState s) {
        return s.getBlock() instanceof HippoGrassBlock || s.is(Blocks.LILY_PAD) || s.getBlock() instanceof BlueNileLotusBlock
                || s.is(WoodlandPlantBlocks.LOTUS_GUARD.get());
    }

    /** The water's surface in a top water block (blocks over its floor: 8 ninths for a source). */
    static double surfaceIn(LevelReader level, BlockPos w) {
        return level.getFluidState(w).getHeight(level, w);
    }

    /**
     * The hang spots within {@code reach} blocks of {@code center} for a bug of this size, in the top block of the water,
     * facing out over open water (a water block in front): in a reed's block, its tail among the stems; under a floating
     * mat or pad whose edge it is, its tail under it and its head out; or by the bank, its back to it. Each one its body
     * fits at.
     */
    public static List<Hang> hangsNear(Level level, BlockPos center, int reach, double scale) {
        List<Hang> out = new ArrayList<>();
        for (int dx = -reach; dx <= reach; dx++) {
            for (int dz = -reach; dz <= reach; dz++) {
                if (dx * dx + dz * dz > reach * reach) {
                    continue;
                }
                BlockPos w = topWater(level, center.getX() + dx, center.getZ() + dz);
                if (w != null) {
                    spotsAt(level, w, scale, out);
                }
            }
        }
        return out;
    }

    /** The hang spots in one top water block (one for each way out over open water it has). */
    static void spotsAt(Level level, BlockPos w, double scale, List<Hang> out) {
        BlockState in = level.getBlockState(w);
        boolean reed = in.getBlock() instanceof ReedBlock;
        Vec3 stems = reed ? Vec3.atLowerCornerOf(w).add(0.5, 0, 0.5).add(in.getOffset(level, w)) : null;
        boolean covered = cover(level, w.above(), level.getBlockState(w.above()));
        double y = w.getY() + surfaceIn(level, w) - STRAPS_UP * scale;
        for (Direction f : Direction.Plane.HORIZONTAL) {
            BlockPos front = w.relative(f);
            if (!level.getFluidState(front).is(FluidTags.WATER)) {
                continue;
            }
            Vec3 way = new Vec3(f.getStepX(), 0, f.getStepZ());
            Vec3 middle = Vec3.atLowerCornerOf(w).add(0.5, 0, 0.5);
            Vec3 feet;
            int kind;
            BlockPos back = w.relative(f.getOpposite());
            BlockState behind = level.getBlockState(back);
            if (reed) {
                feet = stems.add(way.scale(REED_OUT * scale));
                kind = REED;
            } else if (covered && !cover(level, front.above(), level.getBlockState(front.above()))) {
                feet = middle.add(way.scale(0.5));       // at the edge: its tail under the mat, its head out
                kind = COVER;
            } else if (behind.getFluidState().isEmpty() && behind.isFaceSturdy(level, back, f)) {
                feet = middle.add(way.scale(-0.5 + BANK_OUT * scale));
                kind = BANK;
            } else {
                continue;
            }
            Vec3 at = new Vec3(feet.x, y, feet.z);
            if (!WINGS.room(level, WINGS.body(at))) {
                continue;
            }
            float skew = (Math.floorMod(w.hashCode() * 31 + f.ordinal() * 7, 61) - 30) / 30.0F * HANG_SKEW;
            out.add(new Hang(at, f.toYRot() + skew, kind));
        }
    }

    /** Its spots round home, best first (a better kind, then nearer), none another bug hangs at or swims to. */
    private List<Hang> freeSpots(ServerLevel level) {
        List<Hang> spots = hangsNear(level, home(), REACH, getScale());
        List<GiantWaterBugEntity> others = level.getEntitiesOfClass(GiantWaterBugEntity.class, getBoundingBox().inflate(REACH * 2 + 2),
                b -> b != this && b.isAlive());
        spots.removeIf(h -> others.stream().anyMatch(b -> b.hang != null && b.hang.at.distanceTo(h.at) < TAKEN_NEAR));
        Vec3 me = position();
        spots.sort(Comparator.comparingDouble(h -> h.at.distanceTo(me) + h.kind * KIND_BLOCKS));
        return spots;
    }

    /** Its home (where it first came, set to its water when it spawns). */
    @Override
    public BlockPos home() {
        BlockPos h = super.home();
        return h == null ? blockPosition() : h;
    }

    // --- in the world --------------------------------------------------------------------------------------------------------

    @Override
    public SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, MobSpawnType spawnType, @Nullable SpawnGroupData data) {
        SpawnGroupData out = super.finalizeSpawn(level, difficulty, spawnType, data);
        setCoat(level.getRandom().nextInt(100) < MAHOGANY_IN_100 ? MAHOGANY : OLIVE);
        BlockPos w = waterNear(level, blockPosition(), REACH);
        setHome(w != null ? w : blockPosition());
        settle = true;                                   // (where it is looked at on its first tick)
        return out;
    }

    /** Gone once no player is within the insects' reach; kept while named or led. */
    @Override
    public boolean removeWhenFarAway(double distanceToClosestPlayer) {
        return distanceToClosestPlayer > PreyInsect.KEEP_NEAR * PreyInsect.KEEP_NEAR && !hasCustomName() && !led;
    }

    // --- saving ------------------------------------------------------------------------------------------------------------------

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putByte("Coat", (byte) coat());
        if (phase == Phase.HANG && hang != null) {
            tag.putDouble("HangX", hang.at.x);
            tag.putDouble("HangY", hang.at.y);
            tag.putDouble("HangZ", hang.at.z);
            tag.putFloat("HangYaw", hang.yaw);
            tag.putByte("HangKind", (byte) hang.kind);
        }
    }

    /** (A summon may name its coat, {@code {Coat:1b}} the mahogany.) */
    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.contains("Coat")) {
            setCoat(tag.getByte("Coat"));
        }
        if (tag.contains("HangY")) {
            startHang(new Hang(new Vec3(tag.getDouble("HangX"), tag.getDouble("HangY"), tag.getDouble("HangZ")), tag.getFloat("HangYaw"),
                    tag.getByte("HangKind")));
            settle = false;
        } else {
            settle = true;                               // (the world read on its first tick, not while it loads)
        }
    }

    @Override
    protected String aboutMore() {
        return ", " + (coat() == MAHOGANY ? "mahogany" : "olive") + ", " + phase
                + (hang == null ? "" : " at " + String.format("%.2f %.2f %.2f", hang.at.x, hang.at.y, hang.at.z) + " kind " + hang.kind)
                + ", for " + phaseTicks;
    }

    @Override
    public void filmFacts(java.util.Map<String, Object> out) {
        super.filmFacts(out);
        out.put("phase", phase.name());
        out.put("hang_kind", hang == null ? -1 : hang.kind);
    }

    // --- for tests -----------------------------------------------------------------------------------------------------------------

    public Phase phaseForTests() {
        return phase;
    }

    @Nullable
    public Hang hangForTests() {
        return hang;
    }

    /** Its hang's clock (ticks), so a test need not wait the 3 minutes before it moves on. */
    public void setPhaseTicksForTests(int ticks) {
        phaseTicks = ticks;
    }
}
