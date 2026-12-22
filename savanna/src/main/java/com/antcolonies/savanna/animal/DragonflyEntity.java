package com.antcolonies.savanna.animal;

import com.antcolonies.colony.LandReady;
import java.util.ArrayList;
import java.util.List;

import javax.annotation.Nullable;

import com.antcolonies.entity.body.BlockMoves;
import com.antcolonies.savanna.block.lily.GrownLilyBlock;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.RawAnimation;

/**
 * The dragonfly (Neon's prey batch 2, {@code docs/plans/prey-batch-2-game.md} step 3, "my picks" there; Neon's card
 * {@code docs/handoff/dragonfly.md}): a hunter of the air over still water, fun first, inspired by the real emperors.
 *
 * <p>By day (7:00 to 18:30, dry) it holds a stretch of water within {@link #STRETCH} blocks of its home: it flies beats to
 * points over the water ({@code glide}), hovers a moment at each ({@code hover}), and after a few beats perches on a plant's
 * top, a lotus's floating pad or the bank ({@code idle_perch}); at midday a perched one points its tail at the sun
 * ({@code sun_obelisk}). Hungry with a fly cloud near, it darts into it and takes a fly ({@code dart_fly}); a male darts at
 * another male in his stretch, and the one chased goes off to other water; a female with ripe eggs comes down to the water
 * and dips her tail into it ({@code tail_dip}); a player or a big animal close and it darts away. At dusk and in rain it
 * perches and keeps still till the morning.
 *
 * <p>It never walks: its phases place it every tick (no physics while it lives, as the honey bee), flown along a
 * {@link HoverFlight} (the bees' flight, made shared), its takeoff and landing played on its perch. Its box is its feet's
 * place; in the air its clips draw its body a little over it.
 */
public class DragonflyEntity extends SmallCreature {
    /** Neon's drawn scale (0.43 blocks long, 0.58 across the wings). */
    public static final float MODEL_SCALE = 0.135F;
    /** Its two coats: the Blue Emperor and the Emerald Cruiser. */
    public static final String[] COATS = {"", "_emerald"};
    public static final int BLUE = 0, EMERALD = 1;
    /** Of every ten, this many wear the Emerald Cruiser (Neon's card: about 4 in 10). */
    static final int EMERALD_IN_TEN = 4;

    public static final byte OBELISK_IN = 1, OBELISK = 2, OBELISK_OUT = 3, TAKEOFF = 4, HOVER = 5, DART = 6, GLIDE = 7, TAIL_DIP = 8,
            LAND = 9;
    static final String[] CLIPS = {"idle_perch", "sun_obelisk_in", "sun_obelisk", "sun_obelisk_out", "takeoff", "hover",
            "dart_fly", "glide", "tail_dip", "land"};
    private static final RawAnimation PERCHED = RawAnimation.begin().thenLoop("idle_perch");

    /** Its body for the air it needs (half its span and its height, blocks) and its beat's speed (3.5 blocks a second). */
    public static final HoverFlight.Wings WINGS = new HoverFlight.Wings(0.3, 0.26, 3.5 / 20.0);
    /** A dart's speed (blocks a tick: 9 blocks a second). */
    public static final double DART_SPEED = 9.0 / 20.0;
    /** Its stretch: the water within this many blocks of its home. */
    public static final int STRETCH = 10;
    /** A beat's point is this high over the water (blocks), and this far from where it is (blocks). */
    static final double OVER_LOW = 0.7, OVER_HIGH = 1.5, LEG_NEAR = 3.0, LEG_FAR = 8.0;
    /** This many beats, then it perches. */
    static final int LEGS_FEWEST = 4, LEGS_MOST = 8;
    /** It hovers at a beat's end this long (ticks), and perches this long by day and at midday. */
    static final int HOLD_SHORTEST = 20, HOLD_LONGEST = 60, PERCH_SHORTEST = 200, PERCH_LONGEST = 500, NOON_SHORTEST = 800,
            NOON_LONGEST = 1200;
    /** Its hours, and the midday it points its tail at the sun in (Minecraft's day: 0 is 6:00, 1000 an hour). */
    static final long OUT_FROM = 1000, OUT_TO = 12500, NOON_FROM = 5000, NOON_TO = 9000;
    /** Hungry this long after its last fly (ticks: a minute), it hawks a fly cloud within this many blocks. */
    static final int HUNGRY = 1200;
    static final double CLOUD_REACH = 12.0;
    /** It hovers chewing a fly this long (ticks). */
    static final int CHEW = 40;
    /** A male chases a rival this near his home while he is this near it (blocks), for at most this long (ticks). */
    static final double RIVAL_NEAR = 5.0, HOME_NEAR = 8.0;
    static final int CHASE_LONGEST = 60;
    /** The one chased darts this far from the chaser's home (blocks) and makes its home at the still water nearest there. */
    static final double SENT_NEAR = 10.0, SENT_FAR = 14.0;
    /** A female's eggs are ripe after this many flies; she dips her tail at this many spots this far apart (blocks). */
    static final int EGGS_AFTER = 3, DIP_SPOTS = 5;
    static final double DIP_APART = 0.7;
    /** A dip's parts (ticks): down to the water, the clip's one run at a spot, the slide to the next, up again. */
    static final int DIP_DOWN = 12, DIP_AT = 32, DIP_SLIDE = 10, DIP_UP = 12;
    /** How high over the water's surface she comes in before going down to dip (blocks). */
    static final double DIP_OVER = 0.6;
    /**
     * How far open water stretches round a dip spot every way (blocks): her wings' half span and her legs ahead, so nothing
     * reaches over the bank, which stands a ninth of a block over the water's surface (found on her film, 2026-12-09).
     */
    static final double DIP_CLEAR = 0.45;
    /** A hold carries on with the speed it came in with, losing this share of it each tick (a dart stops in about 0.6 blocks). */
    static final double HOLD_COAST = 0.6;
    /** The water's surface in a still block with air over it (blocks over the block's floor: Minecraft's 8 ninths). */
    public static final double SURFACE = 8.0 / 9.0;
    /** What it darts from, and how far it goes (blocks). */
    static final double PLAYER_NEAR = 3.0, CROUCHER_NEAR = 1.5, SPIDER_NEAR = 2.0, BIG_NEAR = 3.0, AWAY_NEAR = 6.0, AWAY_FAR = 10.0;
    /** Its watch is looked at this often (ticks). */
    static final int WATCH_EVERY = 4;
    /** How far it turns a tick (degrees). */
    static final float TURN = 30.0F;
    /** Its takeoff and landing (ticks: Neon's clips, 0.85 and 0.75 s); its tail to and from the sun (0.65 s). */
    static final int TAKEOFF_TICKS = 17, LAND_TICKS = 15, OBELISK_TICKS = 13;

    private static final EntityDataAccessor<Byte> DATA_COAT = SynchedEntityData.defineId(DragonflyEntity.class, EntityDataSerializers.BYTE);

    /** What it does now (the server's). */
    public enum Phase {
        PERCHED, TAKEOFF, FLY, HOLD, DIP, LAND
    }

    /** Why it flies (the clip its flight plays: a dart's for a dart, a glide's on a beat). */
    public enum Why {
        BEAT, PERCH, AWAY, CHASE, SENT_OFF, HAWK, TO_LAY;

        boolean dart() {
            return this == AWAY || this == CHASE || this == SENT_OFF || this == HAWK;
        }
    }

    // ---- the server's
    private Phase phase = Phase.HOLD;
    private int phaseTicks, phaseFor = 10;
    @Nullable
    private HoverFlight flight;
    private Why why = Why.BEAT;
    /** Where it sits (its feet) and the way it faces there; and where it is landing. */
    @Nullable
    private Vec3 perch;
    private float perchYaw;
    @Nullable
    private Vec3 landing;
    private float landingYaw;
    /** Beats left before it perches. */
    private int legsLeft;
    /** The tick it last took a fly; flies eaten since a female last laid. */
    private int fedAt = -HUNGRY;
    private int flies;
    /** The cloud it darts at; the rival it chases or is chased by. */
    @Nullable
    private FlyCloudEntity cloud;
    @Nullable
    private DragonflyEntity rival;
    /** A dip: the spot now, where her slide began, the way she slides, her height at the surface. */
    private Vec3 dipAt = Vec3.ZERO, dipFrom = Vec3.ZERO, dipWay = Vec3.ZERO;
    private double dipSurface;
    /** Where her laying flight was aimed: the middle of a block of water clear all round, her first dip spot. */
    @Nullable
    private Vec3 layAt;
    /** A hold's coasting speed (blocks a tick). */
    private Vec3 coast = Vec3.ZERO;
    /** Its stretch's water (the blocks of still water open to the sky), found when its home is set and now and then after. */
    private final List<BlockPos> water = new ArrayList<>();
    @Nullable
    private BlockPos waterFor;
    private int waterAt = -100000;
    /** Loaded or summoned with no perch saved: it looks on its first tick whether it stands on a perch ({@link #settleWhereItIs}). */
    private boolean settle;
    /** For tests: the chases it began and was sent off in, and the eggs it laid (its dips). */
    private int chases, sentOff, dipsDone;

    public DragonflyEntity(EntityType<? extends DragonflyEntity> type, Level level) {
        super(type, level);
        noPhysics = true;
        setNoGravity(true);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return PathfinderMob.createMobAttributes().add(Attributes.MAX_HEALTH, 2.0).add(Attributes.MOVEMENT_SPEED, 0.25)
                .add(Attributes.FOLLOW_RANGE, 16.0);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_COAT, (byte) BLUE);
    }

    // --- what a small creature says -----------------------------------------------------------------------------------

    @Override
    public String model() {
        return "dragonfly";
    }

    @Override
    public float modelScale() {
        return MODEL_SCALE;
    }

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
        return 12.0;
    }

    @Override
    protected String[] doingClips() {
        return CLIPS;
    }

    @Override
    protected double drawDistance() {
        return 48.0;
    }

    @Override
    public int coat() {
        return Mth.clamp(entityData.get(DATA_COAT), 0, COATS.length - 1);
    }

    public void setCoat(int coat) {
        entityData.set(DATA_COAT, (byte) Mth.clamp(coat, 0, COATS.length - 1));
    }

    public boolean male() {
        return life().isMale();
    }

    /** Perched and calm it plays its perch's idle (it has no gait). */
    @Override
    protected RawAnimation stillClip(AnimationController<SmallCreature> player) {
        player.setAnimationSpeed(loopRate());
        return PERCHED;
    }

    @Override
    protected byte after(byte doing) {
        return switch (doing) {
            case OBELISK_IN -> OBELISK;
            case TAKEOFF -> HOVER;
            default -> CALM;
        };
    }

    // --- its body: placed by its phases ---------------------------------------------------------------------------------

    /** No game movement while it lives: its phases place it each tick. Dead, it falls. */
    @Override
    public void travel(Vec3 travelVector) {
        if (isDeadOrDying()) {
            super.travel(travelVector);
        }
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
        noPhysics = false;
        setNoGravity(false);                             // it drops where it died
    }

    /** Whether it is in the air (or taking off, or landing). */
    public boolean inAir() {
        return phase != Phase.PERCHED;
    }

    // --- its mind -------------------------------------------------------------------------------------------------------

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        if (led || isDeadOrDying() || duet().on() || held() || !(level() instanceof ServerLevel level)) {
            return;
        }
        if (super.home() == null) {                      // summoned with data (no finalizeSpawn): its water, as a spawned one
            BlockPos w = stillWaterNear(level, blockPosition(), 8);
            setHome(w != null ? w : blockPosition());
        }
        if (settle) {
            settle = false;
            settleWhereItIs();
        }
        if (tickCount % WATCH_EVERY == 0) {
            watch(level);
        }
        phaseTicks++;
        switch (phase) {
            case PERCHED -> perched(level);
            case TAKEOFF -> takingOff(level);
            case FLY -> flying(level);
            case HOLD -> holding(level);
            case DIP -> dipping(level);
            case LAND -> landing();
        }
    }

    /** Whether it is out now: its hours, dry. */
    boolean outNow() {
        return between(OUT_FROM, OUT_TO) && !level().isRainingAt(BlockPos.containing(getX(), getY() + 1, getZ()));
    }

    /** Midday in the sun, dry. */
    boolean noonSun() {
        BlockPos over = BlockPos.containing(getX(), getY() + 0.5, getZ());
        return between(NOON_FROM, NOON_TO) && !level().isRainingAt(over.above()) && level().canSeeSky(over);
    }

    private void setPhase(Phase p, int lasts) {
        phase = p;
        phaseTicks = 0;
        phaseFor = lasts;
    }

    /** Whether what it sits on is still there under it (review R16-15: it sat on in the air till the morning). */
    private boolean perchThere(ServerLevel level) {
        BlockPos p = BlockPos.containing(perch.x, perch.y - 0.01, perch.z);
        BlockState s = level.getBlockState(p);
        if (!s.isAir() && s.getFluidState().isEmpty() || s.getBlock() instanceof GrownLilyBlock
                || level.getBlockState(p.above()).getBlock() instanceof GrownLilyBlock) {
            return true;
        }
        VoxelShape low = level.getBlockState(p.below()).getShape(level, p.below());   // (an outline higher than its block)
        return !low.isEmpty() && p.getY() - 1 + low.max(Direction.Axis.Y) >= perch.y - 0.05;
    }

    private void perched(ServerLevel level) {
        if (perch != null && (tickCount + getId()) % 20 == 0 && !perchThere(level)) {
            perch = null;
            hold(HOLD_SHORTEST);                         // off, and to another perch
            return;
        }
        if (perch != null) {
            setPos(perch.x, perch.y, perch.z);
        }
        setDeltaMovement(Vec3.ZERO);
        turnTo(perchYaw, TURN);
        byte d = doing();
        boolean noon = noonSun() && outNow();
        if (noon && d == CALM && phaseTicks > 10 && phaseTicks < phaseFor - OBELISK_TICKS - 20) {
            setDoing(OBELISK_IN);                        // in the midday sun: its tail to the sun
        } else if (!noon && (d == OBELISK || d == OBELISK_IN)) {
            setDoing(OBELISK_OUT);
        }
        if (!outNow()) {
            phaseTicks = Math.min(phaseTicks, 1);        // its night (or the rain): still till the morning
            return;
        }
        if (phaseTicks < phaseFor) {
            return;
        }
        if (d == OBELISK || d == OBELISK_IN) {
            setDoing(OBELISK_OUT);                       // its tail down first
            return;
        }
        if (d != CALM) {
            return;
        }
        legsLeft = LEGS_FEWEST + random.nextInt(LEGS_MOST - LEGS_FEWEST + 1);
        nextBeat(level);
    }

    private void takingOff(ServerLevel level) {
        setDeltaMovement(Vec3.ZERO);
        if (perch != null) {
            setPos(perch.x, perch.y, perch.z);
        }
        if (flight != null) {
            Vec3 to = flight.end();
            turnTo((float) (Mth.atan2(to.z - getZ(), to.x - getX()) * Mth.RAD_TO_DEG) - 90.0F, TURN / 2);
        }
        if (phaseTicks >= TAKEOFF_TICKS) {
            perch = null;
            setDoing(HOVER);
            setPhase(flight == null ? Phase.HOLD : Phase.FLY, HOLD_SHORTEST);
        }
    }

    private void flying(ServerLevel level) {
        if (flight == null) {
            hold(HOLD_SHORTEST);
            return;
        }
        if (why == Why.CHASE && (rival == null || !rival.isAlive() || phaseTicks > CHASE_LONGEST || rival.distanceToSqr(Vec3.atCenterOf(home())) > HOME_NEAR * HOME_NEAR * 1.5)) {
            endChase();
            hold(HOLD_SHORTEST);
            holding(level);                              // it brakes from this very tick (it hung still for one, then flew on)
            return;
        }
        if (why == Why.CHASE && phaseTicks % 10 == 0 && rival != null) {
            fly(level, rival.position().add(0, 0.2, 0), Why.CHASE, DART_SPEED);   // after it as it goes
        }
        Vec3 at = flight.step(position());
        Vec3 v = flight.velocity();
        setPos(at.x, at.y, at.z);
        setDeltaMovement(v);
        double speed = Math.sqrt(v.x * v.x + v.z * v.z);
        if (speed > 0.02) {
            turnTo((float) (Mth.atan2(v.z, v.x) * Mth.RAD_TO_DEG) - 90.0F, TURN);
        }
        byte d = doing();
        byte fast = why.dart() ? DART : GLIDE;
        boolean going = d == fast ? speed > 0.08 : speed > (why.dart() ? 0.12 : 0.1);
        setDoing(going ? fast : HOVER);
        if (why == Why.HAWK && cloud != null && cloud.isAlive() && position().distanceToSqr(cloud.position()) < 1.2 * 1.2) {
            takeFly();
            return;
        }
        if (flight.there(at)) {
            arrived(level);
        } else if (flight.late()) {
            flight = null;
            hold(HOLD_SHORTEST);
        }
    }

    private void arrived(ServerLevel level) {
        flight = null;
        setDeltaMovement(Vec3.ZERO);
        switch (why) {
            case PERCH -> {
                if (landing != null) {
                    setDoing(LAND);
                    setPhase(Phase.LAND, LAND_TICKS);
                } else {
                    hold(HOLD_SHORTEST);
                }
            }
            case TO_LAY -> startDip();
            case HAWK -> {
                if (cloud != null && cloud.isAlive() && position().distanceToSqr(cloud.position()) < 2.0 * 2.0) {
                    takeFly();
                } else {
                    cloud = null;
                    hold(HOLD_SHORTEST);
                }
            }
            case SENT_OFF -> {
                BlockPos near = stillWaterNear(level, blockPosition(), STRETCH);
                if (near != null) {
                    setHome(near);                       // a new stretch: other water
                }
                rival = null;
                hold(HOLD_SHORTEST);
            }
            case CHASE -> {
                endChase();
                hold(HOLD_SHORTEST);
            }
            default -> hold(HOLD_SHORTEST + random.nextInt(HOLD_LONGEST - HOLD_SHORTEST + 1));
        }
    }

    private void hold(int ticks) {
        flight = null;
        coast = phase == Phase.FLY ? getDeltaMovement() : Vec3.ZERO;
        setDoing(HOVER);
        setPhase(Phase.HOLD, ticks);
    }

    private void holding(ServerLevel level) {
        setDeltaMovement(Vec3.ZERO);
        if (coast.lengthSqr() > 1.0E-4) {               // coming in fast (a fly taken, a chase given up): it brakes
            Vec3 next = position().add(coast);
            if (HoverFlight.fits(level, WINGS.body(next))) {
                setPos(next.x, next.y, next.z);
                setDeltaMovement(coast);
                // (a share of its speed each tick, but no more than it can turn by: from a chase's dart the share alone was a dead stop)
                double fast = coast.length();
                coast = coast.scale(1.0 - Math.min(HOLD_COAST, HoverFlight.STEER_MOST / fast));
            } else {
                coast = Vec3.ZERO;
            }
        }
        if (doing() != HOVER) {
            setDoing(HOVER);
        }
        if (phaseTicks < phaseFor) {
            return;
        }
        if (!outNow()) {
            goPerch(level);
            return;
        }
        nextBeat(level);
    }

    /** Its next flight by day: to lay, to hawk, a beat, or to a perch when its beats are flown. */
    private void nextBeat(ServerLevel level) {
        if (!outNow()) {
            goPerch(level);
            return;
        }
        if (!male() && flies >= EGGS_AFTER && toLay(level)) {
            return;
        }
        if (hungry() && hawk(level)) {
            return;
        }
        if (legsLeft <= 0) {
            goPerch(level);
            return;
        }
        legsLeft--;
        for (int i = 0; i < 6; i++) {
            Vec3 p = beatPoint(level);
            if (p != null && fly(level, p, Why.BEAT, WINGS.cruise())) {
                return;
            }
        }
        goPerch(level);
    }

    /** Starts a flight (taking off first from a perch); false when no route there. */
    boolean fly(ServerLevel level, Vec3 to, Why reason, double speed) {
        Vec3 from = position();
        HoverFlight f = HoverFlight.plan(level, WINGS, from, to, flight != null ? flight.velocity() : Vec3.ZERO, speed);
        if (f == null) {
            return false;
        }
        boolean reaimed = phase == Phase.FLY && reason == why;   // (a chase after its rival as it goes keeps its clock)
        flight = f;
        why = reason;
        if (phase == Phase.PERCHED) {
            setDoing(TAKEOFF);
            setPhase(Phase.TAKEOFF, TAKEOFF_TICKS);
        } else if (phase != Phase.TAKEOFF && !reaimed) {
            setPhase(Phase.FLY, 0);
        }
        return true;
    }

    private void goPerch(ServerLevel level) {
        Perch p = findPerch(level);
        if (p != null) {
            landing = p.at;
            landingYaw = p.yaw;
            if (fly(level, p.at, Why.PERCH, WINGS.cruise())) {
                return;
            }
        }
        landing = null;
        hold(HOLD_LONGEST);                              // nowhere to perch it can get to: it hovers and looks again
    }

    private void landing() {
        if (landing == null) {
            hold(HOLD_SHORTEST);
            return;
        }
        setPos(landing.x, landing.y, landing.z);
        setDeltaMovement(Vec3.ZERO);
        turnTo(landingYaw, TURN / 2);
        if (phaseTicks >= LAND_TICKS) {
            perch = landing;
            perchYaw = landingYaw;
            landing = null;
            setDoing(CALM);
            boolean noon = noonSun();
            setPhase(Phase.PERCHED, noon ? NOON_SHORTEST + random.nextInt(NOON_LONGEST - NOON_SHORTEST + 1)
                    : PERCH_SHORTEST + random.nextInt(PERCH_LONGEST - PERCH_SHORTEST + 1));
        }
    }

    // --- its stretch and its perches -----------------------------------------------------------------------------------------

    /** A place it perches: its feet and the way it faces. */
    record Perch(Vec3 at, float yaw) {
    }

    /** Its home (where it first came, set to its water when it spawns). */
    @Override
    public BlockPos home() {
        BlockPos h = super.home();
        return h == null ? blockPosition() : h;
    }

    /** Its stretch's water, found again when its home moved or a minute on. */
    List<BlockPos> water(ServerLevel level) {
        BlockPos h = home();
        if (!h.equals(waterFor) || tickCount - waterAt > 1200) {
            water.clear();
            for (int dx = -STRETCH; dx <= STRETCH; dx++) {
                for (int dz = -STRETCH; dz <= STRETCH; dz++) {
                    if (dx * dx + dz * dz > STRETCH * STRETCH) {
                        continue;
                    }
                    BlockPos w = openWater(level, h.getX() + dx, h.getZ() + dz);
                    if (w != null) {
                        water.add(w);
                    }
                }
            }
            waterFor = h;
            waterAt = tickCount;
        }
        return water;
    }

    /** The column's top block when it is still water open to the sky (a water source with air over it), or null. */
    @Nullable
    static BlockPos openWater(LevelReader level, int x, int z) {
        BlockPos col = new BlockPos(x, 0, z);
        if (!LandReady.at(level, col)) {
            return null;
        }
        int top = level.getHeight(Heightmap.Types.WORLD_SURFACE, x, z) - 1;
        BlockPos p = new BlockPos(x, top, z);
        FluidState f = level.getFluidState(p);
        return f.is(FluidTags.WATER) && f.isSource() && level.getBlockState(p.above()).isAir() ? p : null;
    }

    /** The still water open to the sky nearest a place within this many blocks, or null. */
    @Nullable
    static BlockPos stillWaterNear(LevelReader level, BlockPos at, int reach) {
        BlockPos best = null;
        double bestD = Double.MAX_VALUE;
        for (int dx = -reach; dx <= reach; dx++) {
            for (int dz = -reach; dz <= reach; dz++) {
                double d = dx * dx + dz * dz;
                if (d >= bestD || d > reach * reach) {
                    continue;
                }
                BlockPos w = openWater(level, at.getX() + dx, at.getZ() + dz);
                if (w != null) {
                    best = w;
                    bestD = d;
                }
            }
        }
        return best;
    }

    /** A beat's point: over its water 3 to 8 blocks from where it is (over the ground round home when it has no water). */
    @Nullable
    private Vec3 beatPoint(ServerLevel level) {
        List<BlockPos> w = water(level);
        BlockPos h = home();
        for (int tries = 0; tries < 8; tries++) {
            double x, z, floor;
            if (!w.isEmpty()) {
                BlockPos c = w.get(random.nextInt(w.size()));
                x = c.getX() + 0.2 + random.nextDouble() * 0.6;
                z = c.getZ() + 0.2 + random.nextDouble() * 0.6;
                floor = c.getY() + SURFACE;
            } else {
                x = h.getX() + 0.5 + (random.nextDouble() * 2 - 1) * STRETCH * 0.6;
                z = h.getZ() + 0.5 + (random.nextDouble() * 2 - 1) * STRETCH * 0.6;
                floor = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Mth.floor(x), Mth.floor(z));
            }
            double d = Math.sqrt((x - getX()) * (x - getX()) + (z - getZ()) * (z - getZ()));
            if (d < LEG_NEAR || d > LEG_FAR) {
                continue;
            }
            Vec3 p = new Vec3(x, floor + OVER_LOW + random.nextDouble() * (OVER_HIGH - OVER_LOW), z);
            if (HoverFlight.fits(level, WINGS.body(p))) {
                return p;
            }
        }
        return null;
    }

    /**
     * A perch in its stretch: a plant's top with nothing over it (any plant with no collision: grass, flowers, reeds, the
     * lilies), a lotus's pad, else the bank's ground beside its water; never another dragonfly's. The nearest to it and to
     * its water first (a plant before the ground), with a little chance in it so it does not sit on one stem all day.
     */
    @Nullable
    Perch findPerch(ServerLevel level) {
        return findPerch(level, null);
    }

    /** As {@link #findPerch(ServerLevel)}, also keeping off this spot (a mate's perch, its mate not yet in the world). */
    @Nullable
    Perch findPerch(ServerLevel level, @Nullable Vec3 alsoTaken) {
        List<BlockPos> w = water(level);
        BlockPos h = home();
        Perch best = null;
        double bestScore = Double.MAX_VALUE;
        List<DragonflyEntity> others = level.getEntitiesOfClass(DragonflyEntity.class, new AABB(h).inflate(STRETCH + 2), e -> e != this);
        for (int dx = -STRETCH; dx <= STRETCH; dx++) {
            for (int dz = -STRETCH; dz <= STRETCH; dz++) {
                int x = h.getX() + dx, z = h.getZ() + dz;
                for (Spot spot : perchesIn(level, w, x, z)) {
                    Vec3 p = spot.at;
                    double score = Math.sqrt(p.distanceToSqr(position())) * 0.5 + random.nextDouble() * 3.0;
                    if (!w.isEmpty() && nearestWater(w, p) > 3.0) {
                        score += 8.0;
                    }
                    if (spot.ground) {
                        score += 6.0;
                    }
                    if (score >= bestScore || taken(others, p) || alsoTaken != null && alsoTaken.distanceToSqr(p) < 0.8 * 0.8
                            || !HoverFlight.fits(level, WINGS.body(p))) {
                        continue;
                    }
                    bestScore = score;
                    best = new Perch(p, facingWater(w, p));
                }
            }
        }
        return best;
    }

    /** A place to perch, and whether it is the bare ground. */
    record Spot(Vec3 at, boolean ground) {
    }

    /**
     * The perches in a column: the top of a plant there, a lotus's pads, or the ground's top within 2 blocks of its water
     * (anywhere, for one with no water).
     */
    static List<Spot> perchesIn(LevelReader level, List<BlockPos> water, int x, int z) {
        if (!LandReady.at(level, new BlockPos(x, 0, z))) {
            return List.of();
        }
        int y = level.getHeight(Heightmap.Types.WORLD_SURFACE, x, z) - 1;
        BlockPos p = new BlockPos(x, y, z);
        BlockState s = level.getBlockState(p);
        if (s.getBlock() instanceof GrownLilyBlock lily && !lily.pads(s).isEmpty()) {
            return lily.pads(s).stream().map(v -> new Spot(new Vec3(x + v.x, y + v.y, z + v.z), false)).toList();
        }
        if (!level.getBlockState(p.above()).isAir() || !s.getFluidState().isEmpty()) {
            return List.of();
        }
        if (plantTop(level, p, s)) {
            VoxelShape outline = s.getShape(level, p);
            return List.of(new Spot(new Vec3(x + 0.5, y + outline.max(Direction.Axis.Y), z + 0.5), false));
        }
        Vec3 top = new Vec3(x + 0.5, y + 1.0, z + 0.5);
        if (s.isFaceSturdy(level, p, Direction.UP) && (water.isEmpty() || nearestWater(water, top) <= 2.6)) {
            return List.of(new Spot(top, true));
        }
        return List.of();
    }

    /** Whether a block is a plant it may sit on top of: something there with no collision and an outline (no fluid). */
    static boolean plantTop(LevelReader level, BlockPos p, BlockState s) {
        return !s.isAir() && s.getFluidState().isEmpty() && s.getCollisionShape(level, p).isEmpty() && !s.getShape(level, p).isEmpty();
    }

    private static double nearestWater(List<BlockPos> w, Vec3 p) {
        double best = Double.MAX_VALUE;
        for (BlockPos c : w) {
            double dx = c.getX() + 0.5 - p.x, dz = c.getZ() + 0.5 - p.z;
            best = Math.min(best, dx * dx + dz * dz);
        }
        return Math.sqrt(best);
    }

    /** The way to face on a perch: toward its nearest water (else as it is). */
    private float facingWater(List<BlockPos> w, Vec3 p) {
        BlockPos best = null;
        double bestD = Double.MAX_VALUE;
        for (BlockPos c : w) {
            double dx = c.getX() + 0.5 - p.x, dz = c.getZ() + 0.5 - p.z, d = dx * dx + dz * dz;
            if (d < bestD && d > 0.25) {
                bestD = d;
                best = c;
            }
        }
        if (best == null) {
            return getYRot();
        }
        return (float) (Mth.atan2(best.getZ() + 0.5 - p.z, best.getX() + 0.5 - p.x) * Mth.RAD_TO_DEG) - 90.0F;
    }

    private static boolean taken(List<DragonflyEntity> others, Vec3 p) {
        for (DragonflyEntity o : others) {
            Vec3 at = o.perch != null ? o.perch : o.landing;
            if (at != null && at.distanceToSqr(p) < 0.8 * 0.8) {
                return true;
            }
        }
        return false;
    }

    // --- hawking flies -------------------------------------------------------------------------------------------------------

    /** Whether a minute has gone since its last fly. */
    public boolean hungry() {
        return tickCount - fedAt > HUNGRY;
    }

    /** Darts at the nearest fly cloud with flies in reach; false when there is none it can get to. */
    private boolean hawk(ServerLevel level) {
        FlyCloudEntity best = null;
        double bestD = CLOUD_REACH * CLOUD_REACH;
        for (FlyCloudEntity c : level.getEntitiesOfClass(FlyCloudEntity.class, getBoundingBox().inflate(CLOUD_REACH))) {
            double d = c.distanceToSqr(this);
            if (c.flies() > 0 && d < bestD) {
                bestD = d;
                best = c;
            }
        }
        if (best == null || !fly(level, best.position(), Why.HAWK, DART_SPEED)) {
            return false;
        }
        cloud = best;
        return true;
    }

    private void takeFly() {
        if (cloud != null && cloud.flies() > 0) {
            cloud.takeFly();
            fedAt = tickCount;
            if (!male()) {
                flies++;
            }
        }
        cloud = null;
        hold(CHEW);                                      // it hovers, chewing
    }

    // --- laying ----------------------------------------------------------------------------------------------------------------

    /** A female with ripe eggs off to her water to lay; false when there is no water she can get to. */
    private boolean toLay(ServerLevel level) {
        List<BlockPos> w = water(level);
        for (int tries = 0; tries < 6 && !w.isEmpty(); tries++) {
            BlockPos c = w.get(random.nextInt(w.size()));
            Vec3 over = new Vec3(c.getX() + 0.5, c.getY() + SURFACE + DIP_OVER, c.getZ() + 0.5);
            if (clearToDip(level, over) && fly(level, over, Why.TO_LAY, WINGS.cruise())) {
                dipSurface = c.getY() + SURFACE;
                layAt = new Vec3(over.x, dipSurface, over.z);
                return true;
            }
        }
        return false;
    }

    /** Whether open water stretches {@link #DIP_CLEAR} every way round this spot (its column and 8 points round it). */
    private static boolean clearToDip(LevelReader level, Vec3 at) {
        for (int i = -1; i < 8; i++) {
            double a = i * Math.PI / 4;
            double x = i < 0 ? at.x : at.x + Math.cos(a) * DIP_CLEAR, z = i < 0 ? at.z : at.z + Math.sin(a) * DIP_CLEAR;
            if (openWater(level, Mth.floor(x), Mth.floor(z)) == null) {
                return false;
            }
        }
        return true;
    }

    private void startDip() {
        dipFrom = position();
        dipAt = layAt != null ? layAt : new Vec3(getX(), dipSurface, getZ());   // down to the middle of her clear water
        layAt = null;
        double a = random.nextDouble() * Math.PI * 2;
        dipWay = new Vec3(Math.cos(a), 0, Math.sin(a)).scale(DIP_APART);
        setDoing(HOVER);
        setPhase(Phase.DIP, 0);
    }

    /** Down to the water, a run of the tail dip at each spot, a slide to the next, and up again. */
    private void dipping(ServerLevel level) {
        setDeltaMovement(Vec3.ZERO);
        int t = phaseTicks;
        if (t <= DIP_DOWN) {
            Vec3 at = dipFrom.lerp(dipAt, ease(t / (double) DIP_DOWN));
            setPos(at.x, at.y, at.z);
            if (t == DIP_DOWN) {
                setDoing(TAIL_DIP);
            }
            return;
        }
        int spotTicks = DIP_AT + DIP_SLIDE;
        int upFrom = DIP_DOWN + 1 + (DIP_SPOTS - 1) * spotTicks + DIP_AT;
        int into = (t - DIP_DOWN - 1) % spotTicks;
        if (t >= upFrom) {
            int up = t - upFrom;
            if (up == 0) {
                setDoing(HOVER);
                dipsDone++;
                flies = 0;
            }
            Vec3 at = dipAt.lerp(dipAt.add(0, DIP_OVER, 0), ease(Math.min(1.0, up / (double) DIP_UP)));
            setPos(at.x, at.y, at.z);
            if (up >= DIP_UP) {
                hold(HOLD_SHORTEST);
            }
            return;
        }
        if (into < DIP_AT) {
            setPos(dipAt.x, dipAt.y, dipAt.z);
            return;
        }
        // the slide to the next spot, over still water only (turned another way when the bank is that way)
        if (into == DIP_AT) {
            Vec3 next = dipAt.add(dipWay);
            for (int turn = 0; turn < 6 && !clearToDip(level, next); turn++) {
                dipWay = dipWay.yRot((float) (Math.PI / 3));
                next = dipAt.add(dipWay);
            }
            if (!clearToDip(level, next)) {
                phaseTicks = upFrom - 1;                 // nowhere on: she goes up from here
                return;
            }
            dipFrom = dipAt;
            turnTo((float) (Mth.atan2(dipWay.z, dipWay.x) * Mth.RAD_TO_DEG) - 90.0F, TURN);
        }
        double s = (into - DIP_AT + 1) / (double) DIP_SLIDE;
        Vec3 at = dipFrom.lerp(dipFrom.add(dipWay), ease(s));
        setPos(at.x, at.y, at.z);
        if (into == spotTicks - 1) {
            dipAt = dipFrom.add(dipWay);
        }
    }

    private static double ease(double t) {
        t = Mth.clamp(t, 0.0, 1.0);
        return t * t * (3 - 2 * t);
    }

    // --- its watch: dangers and rivals -------------------------------------------------------------------------------------------

    private void watch(ServerLevel level) {
        if (!outNow()) {
            return;                                      // cold at night: it keeps still
        }
        Entity near = null;
        double best = Double.MAX_VALUE;
        for (Entity e : level.getEntities(this, getBoundingBox().inflate(PLAYER_NEAR + 1), PreyInsect::minds)) {
            double reach = e instanceof Player p ? (p.isCrouching() ? CROUCHER_NEAR : PLAYER_NEAR)
                    : e instanceof KingBaboonSpiderEntity ? SPIDER_NEAR : BIG_NEAR;
            double d = distanceTo(e);
            if (d < reach && d / reach < best) {
                best = d / reach;
                near = e;
            }
        }
        if (near != null && (why != Why.AWAY || phase != Phase.FLY && phase != Phase.TAKEOFF)) {
            dartFrom(level, near.position());
            return;
        }
        if (male() && rival == null && (phase == Phase.FLY && !why.dart() || phase == Phase.HOLD || phase == Phase.PERCHED)) {
            lookForRivals(level);
        }
    }

    /** Darts off 6 to 10 blocks straight away from a place (a little to one side). */
    private void dartFrom(ServerLevel level, Vec3 from) {
        endChase();
        cloud = null;
        if (phase == Phase.DIP || phase == Phase.LAND) {
            perch = phase == Phase.LAND ? null : perch;
            landing = null;
            setPhase(Phase.HOLD, 0);
        }
        double dx = getX() - from.x, dz = getZ() - from.z;
        double a = Math.atan2(dz, dx) + (random.nextDouble() - 0.5) * Math.PI / 3;
        for (int tries = 0; tries < 6; tries++) {
            double far = AWAY_NEAR + random.nextDouble() * (AWAY_FAR - AWAY_NEAR);
            double x = getX() + Math.cos(a) * far, z = getZ() + Math.sin(a) * far;
            double floor = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Mth.floor(x), Mth.floor(z));
            Vec3 to = new Vec3(x, Math.max(floor + OVER_LOW, getY()) + random.nextDouble() * 0.6, z);
            if (fly(level, to, Why.AWAY, DART_SPEED)) {
                legsLeft = Math.max(legsLeft, 2);
                return;
            }
            a += (tries % 2 == 0 ? 1 : -1) * (tries + 1) * Math.PI / 6;
        }
    }

    /** Another male in his stretch: the bigger chases when both see each other; the one chased is sent off. */
    private void lookForRivals(ServerLevel level) {
        BlockPos h = home();
        if (distanceToSqr(Vec3.atCenterOf(h)) > HOME_NEAR * HOME_NEAR) {
            return;
        }
        for (DragonflyEntity o : level.getEntitiesOfClass(DragonflyEntity.class, getBoundingBox().inflate(HOME_NEAR), e -> e != this)) {
            if (!o.male() || !o.isAlive() || o.led || o.rival != null || !o.outNow()
                    || o.distanceToSqr(Vec3.atCenterOf(h)) > RIVAL_NEAR * RIVAL_NEAR) {
                continue;
            }
            boolean seesMe = o.distanceToSqr(Vec3.atCenterOf(o.home())) <= HOME_NEAR * HOME_NEAR
                    && distanceToSqr(Vec3.atCenterOf(o.home())) <= RIVAL_NEAR * RIVAL_NEAR;
            boolean mine = !seesMe || getScale() > o.getScale() || getScale() == o.getScale() && getId() < o.getId();
            if (mine && fly(level, o.position().add(0, 0.2, 0), Why.CHASE, DART_SPEED)) {
                rival = o;
                chases++;
                o.sentOffBy(level, this);
                return;
            }
        }
    }

    /** Chased by a male in his stretch: it darts 10 to 14 blocks off from his home and makes its home at the water there. */
    private void sentOffBy(ServerLevel level, DragonflyEntity chaser) {
        rival = chaser;
        cloud = null;
        if (phase == Phase.DIP || phase == Phase.LAND) {
            landing = null;
            setPhase(Phase.HOLD, 0);
        }
        Vec3 h = Vec3.atCenterOf(chaser.home());
        double a = Math.atan2(getZ() - h.z, getX() - h.x);
        for (int tries = 0; tries < 8; tries++) {
            double far = SENT_NEAR + random.nextDouble() * (SENT_FAR - SENT_NEAR);
            double x = h.x + Math.cos(a) * far, z = h.z + Math.sin(a) * far;
            double floor = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Mth.floor(x), Mth.floor(z));
            if (fly(level, new Vec3(x, floor + OVER_LOW + random.nextDouble() * 0.6, z), Why.SENT_OFF, DART_SPEED)) {
                sentOff++;
                legsLeft = Math.max(legsLeft, 2);
                return;
            }
            a += (tries % 2 == 0 ? 1 : -1) * (tries + 1) * Math.PI / 8;
        }
        rival = null;
    }

    /** Its chase (or its being sent off) is over, for it: the other's ends on its own. */
    private void endChase() {
        rival = null;
    }

    /** Hit: it darts away from what hit it (from where it is, at night: to another perch). */
    @Override
    protected void hurtBy(DamageSource source) {
        if (!(level() instanceof ServerLevel level)) {
            return;
        }
        Entity by = source.getEntity();
        Vec3 from = by != null ? by.position() : position().add(random.nextDouble() - 0.5, 0, random.nextDouble() - 0.5);
        dartFrom(level, from);
    }

    // --- in the world (the spawning check list, CLAUDE.md) -----------------------------------------------------------------------

    /** One in this many the world spawns comes as a couple, a male and a female on one stretch of water (the user, 2026-12-09). */
    static final int COUPLE_ONE_IN = 2;

    /** Handed to the mate's {@link #finalizeSpawn}: the one it came with. */
    record Mate(DragonflyEntity first) implements SpawnGroupData {
    }

    @Override
    public SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, MobSpawnType spawnType, @Nullable SpawnGroupData data) {
        SpawnGroupData out = super.finalizeSpawn(level, difficulty, spawnType, data);
        DragonflyEntity first = data instanceof Mate m ? m.first : null;
        if (first != null) {                             // a mate: the other sex, on the same water
            life().setUp(false, first.male() ? com.antcolonies.animal.Sex.FEMALE : com.antcolonies.animal.Sex.MALE, level.getRandom());
            setHealth(getMaxHealth());
        }
        setCoat(level.getRandom().nextInt(10) < EMERALD_IN_TEN ? EMERALD : BLUE);
        BlockPos w = first != null ? first.home() : stillWaterNear(level, blockPosition(), 8);
        setHome(w != null ? w : blockPosition());
        if (spawnType == MobSpawnType.NATURAL) {
            Perch p = findPerch(level.getLevel(), first != null ? first.perch : null);   // set down on a perch by its water
            if (p != null) {
                moveTo(p.at.x, p.at.y, p.at.z, p.yaw, 0.0F);
                sitAt(p);
            } else {
                if (first != null) {
                    setPos(first.getX() + 0.7, first.getY(), first.getZ());
                } else if (w != null) {
                    setPos(w.getX() + 0.5, w.getY() + SURFACE + 1.0, w.getZ() + 0.5);
                }
                settleWhereItIs();
            }
            if (first == null && level.getRandom().nextInt(COUPLE_ONE_IN) == 0) {
                DragonflyEntity mate = (DragonflyEntity) getType().create(level.getLevel());
                if (mate != null) {
                    mate.moveTo(getX(), getY(), getZ(), getYRot(), 0.0F);
                    mate.finalizeSpawn(level, difficulty, MobSpawnType.NATURAL, new Mate(this));
                    level.addFreshEntity(mate);
                }
            }
            return out;
        }
        settleWhereItIs();
        return out;
    }

    /** Put down (an egg, a summon, a test): on the ground or a plant's top it is perched there, else it hovers. */
    void settleWhereItIs() {
        settle = false;
        BlockPos under = BlockPos.containing(getX(), getY() - 0.01, getZ());
        BlockState s = level().getBlockState(under);
        boolean onGround = getY() - under.getY() <= 1.01 && s.isFaceSturdy(level(), under, Direction.UP);
        BlockPos in = blockPosition();
        BlockState plant = level().getBlockState(in);
        boolean onPlant = plantTop(level(), in, plant);
        if (onGround || onPlant) {
            double y = onPlant ? in.getY() + plant.getShape(level(), in).max(Direction.Axis.Y) : getY();
            sitAt(new Perch(new Vec3(getX(), y, getZ()), getYRot()));
        } else {
            perch = null;
            hold(HOLD_SHORTEST);
        }
    }

    private void sitAt(Perch p) {
        perch = p.at;
        perchYaw = p.yaw;
        flight = null;
        setPos(p.at.x, p.at.y, p.at.z);
        setYRot(p.yaw);
        yBodyRot = p.yaw;
        yHeadRot = p.yaw;
        setDoing(CALM);
        setPhase(Phase.PERCHED, PERCH_SHORTEST + random.nextInt(PERCH_LONGEST - PERCH_SHORTEST + 1));
    }

    /**
     * Where one may spawn by itself (Minecraft's spawner draws one height in the column): any spot in the column's water or
     * the free block over its top, by still water open to the sky (in the column or within 2 blocks of it).
     * {@link #finalizeSpawn} sets it down on a perch.
     */
    public static boolean canSpawn(EntityType<DragonflyEntity> type, LevelAccessor level, MobSpawnType reason, BlockPos pos, RandomSource random) {
        int top = level.getHeight(Heightmap.Types.WORLD_SURFACE, pos.getX(), pos.getZ());
        if (pos.getY() > top || pos.getY() < top - 3 || pos.getY() < top && !level.getFluidState(pos).is(FluidTags.WATER)) {
            return false;
        }
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                if (openWater(level, pos.getX() + dx, pos.getZ() + dz) != null) {
                    return true;
                }
            }
        }
        return false;
    }

    /**
     * One at a spot: Minecraft's spawner makes three groups at each spot it tries and stops at this many (4 by default),
     * which put dragonflies down in threes and fours. A solo hunter (the user, 2026-12-09).
     */
    @Override
    public int getMaxSpawnClusterSize() {
        return 1;
    }

    /** Water in its box is no matter (it is set on a perch after): only other mobs in the way stop a spawn. */
    @Override
    public boolean checkSpawnObstruction(LevelReader level) {
        return level.isUnobstructed(this);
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
        tag.putInt("Flies", flies);
        tag.putInt("FedAgo", Math.min(HUNGRY + 1, tickCount - fedAt));
        if (phase == Phase.PERCHED && perch != null) {
            tag.putDouble("PerchX", perch.x);
            tag.putDouble("PerchY", perch.y);
            tag.putDouble("PerchZ", perch.z);
            tag.putFloat("PerchYaw", perchYaw);
        }
    }

    /** (A summon may name its coat, {@code {Coat:1b}} the Emerald Cruiser, and its flies, {@code {Flies:3}} a female ready to lay.) */
    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.contains("Coat")) {
            setCoat(tag.getByte("Coat"));
        }
        flies = tag.getInt("Flies");
        fedAt = tickCount - (tag.contains("FedAgo") ? tag.getInt("FedAgo") : HUNGRY + 1);
        if (tag.contains("PerchY")) {
            sitAt(new Perch(new Vec3(tag.getDouble("PerchX"), tag.getDouble("PerchY"), tag.getDouble("PerchZ")), tag.getFloat("PerchYaw")));
        } else {
            perch = null;
            settle = true;                               // (the world read on its first tick, not while it loads)
        }
    }

    @Override
    protected String aboutMore() {
        return super.aboutMore() + ", " + (male() ? "male" : "female") + (coat() == EMERALD ? " emerald" : " blue") + ", " + phase
                + (phase == Phase.FLY ? " (" + why + ")" : "") + ", flies " + flies + (hungry() ? " hungry" : "")
                + ", rival " + (rival == null ? "-" : rival.getId());
    }

    @Override
    public void filmFacts(java.util.Map<String, Object> out) {
        super.filmFacts(out);
        out.put("phase", phase.name());
        out.put("why", why.name());
        out.put("rival", rival == null ? -1 : rival.getId());
    }

    // --- for tests -----------------------------------------------------------------------------------------------------------------

    public Phase phaseForTests() {
        return phase;
    }

    public Why whyForTests() {
        return why;
    }

    public int fliesForTests() {
        return flies;
    }

    public void setFliesForTests(int n) {
        flies = n;
    }

    /** Fed just now (not hungry for a minute), or hungry now. */
    public void setHungryForTests(boolean hungry) {
        fedAt = hungry ? tickCount - HUNGRY - 1 : tickCount;
    }

    public int chasesForTests() {
        return chases;
    }

    public int sentOffForTests() {
        return sentOff;
    }

    public int dipsForTests() {
        return dipsDone;
    }

    @Nullable
    public Vec3 perchForTests() {
        return perch;
    }

    /** For tests: its surface height while dipping (the water's, in blocks). */
    public double dipSurfaceForTests() {
        return dipSurface;
    }
}
