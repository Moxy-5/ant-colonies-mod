package com.antcolonies.savanna.animal;

import java.util.ArrayList;
import java.util.List;

import javax.annotation.Nullable;

import org.joml.Matrix3f;
import org.joml.Quaternionf;

import com.antcolonies.entity.body.Clips;
import com.antcolonies.entity.body.SteadyController;
import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.bee.FlowerSurvey;
import com.antcolonies.savanna.bee.Hive;
import com.antcolonies.savanna.bee.HiveBook;
import com.antcolonies.savanna.bee.HiveSlots;
import com.antcolonies.savanna.block.hive.CavityHiveBlock;
import com.antcolonies.savanna.block.hive.HiveBlock;
import com.antcolonies.savanna.block.hive.HiveModels;
import com.antcolonies.savanna.block.hive.HiveWall;
import com.antcolonies.savanna.block.plant.Blooming;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.Vec3;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.AnimationState;
import software.bernie.geckolib.animation.PlayState;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

/**
 * A real honey bee out of a wild hive (the bees' plan {@code docs/plans/honey-bees-game.md}, stage 3; Neon's model and
 * 12 clips, {@code docs/handoff/east_african_honey_bee.md}). Fun first, inspired by the East African lowland honey bee
 * (<i>Apis mellifera scutellata</i>); every number my pick. The hive's life is sums in the hive book; these few are what
 * a player near a hive sees of it: a hive sends them out by day and dry ({@code bee/HiveBees}), they are never saved,
 * and they go back in at dusk, in rain or when no player is near.
 *
 * <p>Each does what its job is, for its reason: a <b>guard</b> sits on the comb's curtain or the hollow's landing apron,
 * fanning in the hot hours; a <b>forager</b> flies to the flowers its hive found, lands on one or two, sips and packs
 * pollen, comes home with its pollen baskets full and, when its hive's flowers are rich, dances on the comb before it
 * goes in; a <b>water carrier</b> drinks at the bank of the nearest water in the hot hours; a <b>drone</b> of a mature
 * hive flies a loop high over it in the afternoon. On the comb it clings at the wall's own slots, tipped as the wall's
 * bees are, a bee's thickness out on them; it takes off away from the comb and rights itself, and lands the other way
 * about ({@link #surface}, drawn by its renderer). Its flight is {@link HoverFlight}.
 */
public class HoneyBeeEntity extends PathfinderMob implements GeoEntity, com.antcolonies.debug.FilmFacts {
    public static final byte IDLE = 0, FORAGE = 1, FAN = 2, DANCE = 3, TAKEOFF = 4, HOVER = 5, CRUISE = 6, LAND = 7, DIVE = 8,
            CLING = 9;
    static final String[] CLIPS = {"idle_crawl", "flower_forage", "entrance_fan", "waggle_dance", "takeoff", "hover_fly",
            "cruise_fly", "land", "dive_sting", "cling_sting"};
    /** Neon's drawn scale (a worker 0.23 blocks long). */
    public static final float MODEL_SCALE = 0.142F;
    /** The clips' blend (ticks, the card's). */
    public static final int BLEND = 3;
    /** How long its takeoff and landing take (ticks: the card's clips, 0.55 s and 0.5 s). */
    public static final int TAKEOFF_TICKS = 11, LAND_TICKS = 10;
    /** How far it sits out on the wall's bees (blocks: about a bee's thickness), and leaves the comb before flying. */
    static final double PROUD = 0.06, OFF = 0.6;
    /** How high over a flower or a bank it hovers before it drops onto it (blocks). */
    static final double OVER = 0.4;
    /** A forager's sip at a flower, a water carrier's drink, a dance (four rounds of the waggle, 1.8 s each), a guard's turn. */
    static final int SIP = 100, DRINK = 160, DANCE_TICKS = 4 * 36, GUARD_TURN = 200;
    /** It settles a moment between landing and what it does there, and before taking off (its clips change through idle). */
    static final int SETTLE = 8;

    public enum Role {
        GUARD, FORAGER, WATER, DRONE,
        /** One of an angry hive's stingers (stage 4, {@link BeeDefender}). */
        DEFENDER,
        /** A bee flying in a calm swarm's cloud (stage 6, {@link BeeSwarmer}). */
        SWARMER
    }

    /** What it sits on. */
    enum On {
        HIVE, FLOWER, WATER
    }

    /** Where it sits: its feet, the way out of what it sits on, its body's turn there, and what it is. */
    record Perch(Vec3 at, Vec3 out, Quaternionf turn, On on) {
    }

    private enum Phase {
        SIT, TAKEOFF, FLY, LAND
    }

    private static final EntityDataAccessor<Byte> DATA_DOING = SynchedEntityData.defineId(HoneyBeeEntity.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<Integer> DATA_DOING_ID = SynchedEntityData.defineId(HoneyBeeEntity.class, EntityDataSerializers.INT);
    /** Its pollen baskets full (1) and whether it is a drone (2). */
    private static final EntityDataAccessor<Byte> DATA_FLAGS = SynchedEntityData.defineId(HoneyBeeEntity.class, EntityDataSerializers.BYTE);
    /** Its body's turn on what it sits on (or is landing on, or took off from). */
    private static final EntityDataAccessor<Quaternionf> DATA_SURFACE = SynchedEntityData.defineId(HoneyBeeEntity.class, EntityDataSerializers.QUATERNION);
    /** The creature a stinger clings to (its id, -1 none) and the cling point it is on ({@link BeeDefender#POINTS}). */
    private static final EntityDataAccessor<Integer> DATA_RIDE = SynchedEntityData.defineId(HoneyBeeEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Byte> DATA_RIDE_POINT = SynchedEntityData.defineId(HoneyBeeEntity.class, EntityDataSerializers.BYTE);

    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    private int doingSince;
    private int shownDoingId = -1;

    // ---- the server's: none of it is saved (a hive sends new bees)
    @Nullable
    private BlockPos hive;
    private Role role = Role.FORAGER;
    private Phase phase = Phase.SIT;
    @Nullable
    private Perch perch;
    /** Where it is landing (or, null, it stops in the air there). */
    @Nullable
    private Perch goal;
    private Vec3 goalPoint = Vec3.ZERO;
    @Nullable
    private HoverFlight flight;
    private Vec3 moveFrom = Vec3.ZERO, moveTo = Vec3.ZERO;
    private int phaseTicks;
    /** Its sit: settling, then its doing for its time, then settling again. */
    private byte sitDoing = IDLE;
    private int sitFor;
    private boolean goingIn, danced, drank;
    private int flowersLeft;
    @Nullable
    private BlockPos lastFlower;
    private final List<Vec3> loop = new ArrayList<>();
    private int tries;
    /** Its mind while it defends its hive (stage 4), or null. */
    @Nullable
    private BeeDefender defender;
    /** Its mind while it flies in a calm swarm (stage 6), or null. */
    @Nullable
    private BeeSwarmer swarmer;

    public HoneyBeeEntity(EntityType<? extends HoneyBeeEntity> type, Level level) {
        super(type, level);
        noPhysics = true;
        setNoGravity(true);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return PathfinderMob.createMobAttributes().add(Attributes.MAX_HEALTH, 1.0).add(Attributes.MOVEMENT_SPEED, 0.2)
                .add(Attributes.FLYING_SPEED, 0.2);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_DOING, IDLE);
        builder.define(DATA_DOING_ID, 0);
        builder.define(DATA_FLAGS, (byte) 0);
        builder.define(DATA_SURFACE, new Quaternionf());
        builder.define(DATA_RIDE, -1);
        builder.define(DATA_RIDE_POINT, (byte) 0);
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (DATA_DOING_ID.equals(key) && level().isClientSide) {
            doingSince = tickCount;
        }
    }

    // ---------------------------------------------------------------- what others read

    public byte doing() {
        return entityData.get(DATA_DOING);
    }

    public int doingFor() {
        return tickCount - doingSince;
    }

    public boolean pollen() {
        return (entityData.get(DATA_FLAGS) & 1) != 0;
    }

    public boolean drone() {
        return (entityData.get(DATA_FLAGS) & 2) != 0;
    }

    private void flag(int bit, boolean on) {
        byte f = entityData.get(DATA_FLAGS);
        entityData.set(DATA_FLAGS, (byte) (on ? f | bit : f & ~bit));
    }

    /** Its body's turn on what it sits on (a copy). */
    public Quaternionf surface() {
        return new Quaternionf(entityData.get(DATA_SURFACE));
    }

    /** Whether it is in the air now (taking off and landing count as neither: its renderer turns it between the two). */
    public boolean inAir() {
        byte d = doing();
        return d == HOVER || d == CRUISE || d == DIVE || isDeadOrDying();
    }

    /** The creature it clings to stinging, on this side, or null. */
    @Nullable
    public Entity riding() {
        int id = entityData.get(DATA_RIDE);
        return id < 0 ? null : level().getEntity(id);
    }

    /** The cling point it is on ({@link BeeDefender#POINTS}). */
    public int ridePoint() {
        return entityData.get(DATA_RIDE_POINT);
    }

    /** Whether its stinger is out (only in its two sting clips: Neon's card). */
    public boolean stinging() {
        byte d = doing();
        return d == DIVE || d == CLING;
    }

    @Nullable
    public BlockPos hive() {
        return hive;
    }

    public Role role() {
        return role;
    }

    /** Whether it has been called home (its hive goes in, or has too many out). */
    public boolean goingIn() {
        return goingIn;
    }

    /** Whether it sits on its comb or apron now (the tests). */
    public boolean atHive() {
        return phase == Phase.SIT && perch != null && perch.on == On.HIVE;
    }

    /** Whether it sits on a flower now (the tests). */
    public boolean atFlower() {
        return phase == Phase.SIT && perch != null && perch.on == On.FLOWER;
    }

    /** Whether it sits drinking at the water's bank now (the tests). */
    public boolean atWater() {
        return phase == Phase.SIT && perch != null && perch.on == On.WATER;
    }

    private void setDoing(byte doing) {
        if (doing == doing()) {
            return;
        }
        doingSince = tickCount;
        entityData.set(DATA_DOING, doing);
        entityData.set(DATA_DOING_ID, entityData.get(DATA_DOING_ID) + 1);
    }

    /** The body's turn of a bee with its head along {@code head} and its back toward {@code up} (the wall's basis). */
    public static Quaternionf turnOf(Vec3 head, Vec3 up) {
        Vec3 u = head.normalize();
        Vec3 n = up.subtract(u.scale(up.dot(u)));
        n = n.lengthSqr() < 1.0E-6 ? new Vec3(0, 1, 0) : n.normalize();
        Vec3 x = u.cross(n);
        Matrix3f m = new Matrix3f((float) x.x, (float) x.y, (float) x.z, (float) n.x, (float) n.y, (float) n.z,
                (float) -u.x, (float) -u.y, (float) -u.z);
        return m.getNormalizedRotation(new Quaternionf());
    }

    /** Its head's way at a heading and a pitch (Minecraft's: 0 south, pitch down positive). */
    public static Vec3 headAt(float yaw, float pitch) {
        return Vec3.directionFromRotation(pitch, yaw);
    }

    // ---------------------------------------------------------------- sent out by its hive

    /**
     * A bee comes out of its hive onto a slot of its comb or apron (the hive's own block, {@code bee/HiveBees}): it sits
     * a moment, then goes about its job.
     */
    public static HoneyBeeEntity out(ServerLevel level, EntityType<HoneyBeeEntity> type, BlockPos hive, Role role) {
        HoneyBeeEntity bee = type.create(level);
        if (bee == null) {
            return null;
        }
        bee.hive = hive.immutable();
        bee.role = role;
        bee.flag(2, role == Role.DRONE);
        Perch at = bee.hiveSlot(level, role == Role.GUARD);
        if (at == null) {
            return null;
        }
        bee.moveTo(at.at.x, at.at.y, at.at.z, level.random.nextFloat() * 360.0F, 0.0F);
        bee.sitOn(at, IDLE, 20 + level.random.nextInt(60));
        bee.flowersLeft = 1 + level.random.nextInt(2);
        return bee;
    }

    /** Calls it home: it goes back in (dusk, rain, no player near, too many out). */
    public void callHome() {
        goingIn = true;
    }

    // ---------------------------------------------------------------- defending its hive (stage 4)

    /**
     * A stinger of an angry hive comes out of its swarm's cloud ({@code bee/HiveBees}: the swarm one bee fewer), in the
     * air round the target.
     */
    @Nullable
    public static HoneyBeeEntity defender(ServerLevel level, EntityType<HoneyBeeEntity> type, BlockPos hive, AngryBeeSwarm swarm) {
        HoneyBeeEntity bee = type.create(level);
        if (bee == null) {
            return null;
        }
        Vec3 at = swarm.position().add(level.random.nextGaussian() * 0.5, level.random.nextGaussian() * 0.3, level.random.nextGaussian() * 0.5);
        if (!HoverFlight.fits(level, HoverFlight.BEE.body(at))) {
            at = swarm.position();
        }
        bee.hive = hive.immutable();
        bee.moveTo(at.x, at.y, at.z, level.random.nextFloat() * 360.0F, 0.0F);
        bee.defend(swarm);
        return bee;
    }

    /** A real bee in a calm swarm's cloud (stage 6), in the air at its middle. */
    @Nullable
    public static HoneyBeeEntity swarmer(ServerLevel level, EntityType<HoneyBeeEntity> type, BeeSwarm swarm) {
        HoneyBeeEntity bee = type.create(level);
        if (bee == null) {
            return null;
        }
        Vec3 at = swarm.position().add(level.random.nextGaussian() * 0.5, level.random.nextGaussian() * 0.3, level.random.nextGaussian() * 0.5);
        if (!HoverFlight.fits(level, HoverFlight.BEE.body(at))) {
            at = swarm.position();
        }
        bee.hive = swarm.from();
        bee.role = Role.SWARMER;
        bee.phase = Phase.FLY;
        bee.moveTo(at.x, at.y, at.z, level.random.nextFloat() * 360.0F, 0.0F);
        bee.swarmer = new BeeSwarmer(bee, swarm);
        return bee;
    }

    /** It turns on the intruder: one of its hive's stingers now, whatever it was doing. */
    public void defend(AngryBeeSwarm swarm) {
        role = Role.DEFENDER;
        goingIn = false;
        flight = null;
        goal = null;
        loop.clear();
        flag(1, false);
        flag(2, false);
        defender = new BeeDefender(this, swarm);
    }

    /** Its mind while defending, or null. */
    @Nullable
    BeeDefender defender() {
        return defender;
    }

    /** The way out of what it sits on (or is landing on), or null in the air. */
    @Nullable
    Vec3 perchOut() {
        Perch p = phase == Phase.LAND ? goal : phase == Phase.SIT || phase == Phase.TAKEOFF ? perch : null;
        return p == null ? null : p.out;
    }

    /** Off its perch for good (its defender's takeoff done). */
    void leavePerch() {
        perch = null;
        goal = null;
        phase = Phase.FLY;
    }

    /** Its clip now (its defender's). */
    void act(byte doing) {
        setDoing(doing);
    }

    /** Where it is now (its defender places it each tick). */
    void place(Vec3 at) {
        Vec3 was = position();
        setPos(at.x, at.y, at.z);
        setDeltaMovement(at.subtract(was));
    }

    /** Its heading toward {@code way}, pitched. */
    void faceWay(Vec3 way, float pitch) {
        face(way, pitch);
    }

    /** It clings to {@code on} at a cling point (its renderer draws it there from the body's own place each frame). */
    void ride(LivingEntity on, int point) {
        entityData.set(DATA_RIDE, on.getId());
        entityData.set(DATA_RIDE_POINT, (byte) point);
        entityData.set(DATA_SURFACE, BeeDefender.clingTurn(on, point, 1.0F));
    }

    void unride() {
        entityData.set(DATA_RIDE, -1);
    }

    // ---------------------------------------------------------------- its slots on the hive

    /** The hive's block (its upper half) or null when it is gone. */
    @Nullable
    private BlockState hiveBlock(Level level) {
        if (hive == null) {
            return null;
        }
        BlockState s = level.getBlockState(hive);
        return s.getBlock() instanceof HiveBlock && HiveBlock.upper(s) ? s : null;
    }

    /**
     * A free slot on its hive to sit on: a hanging comb's curtain (a guard in its lowest part), a closed hollow's hole (a
     * guard on its sill, others on the sill or the lip) or an opened one's apron, the slot's way out into open air.
     */
    @Nullable
    Perch hiveSlot(Level level, boolean low) {
        BlockState s = hiveBlock(level);
        if (s == null) {
            return null;
        }
        HiveBlock block = (HiveBlock) s.getBlock();
        String stage = block.stage(s).getSerializedName();
        boolean hollow = block instanceof CavityHiveBlock;
        float[][] slots = hollow ? HiveSlots.perches(stage, s.getValue(CavityHiveBlock.OPENED), low) : HiveSlots.slots("hanging", stage);
        if (!hollow && s.getValue(HiveBlock.WALL) == HiveWall.THINNED) {
            slots = HiveSlots.afterLaunch(slots, HiveSlots.launched(slots.length));
        }
        if (slots.length == 0) {
            return null;
        }
        int turns = HiveModels.quarterTurns(s);
        float lowest = Float.MAX_VALUE, highest = -Float.MAX_VALUE;
        for (float[] slot : slots) {
            lowest = Math.min(lowest, slot[1]);
            highest = Math.max(highest, slot[1]);
        }
        for (int t = 0; t < 12; t++) {
            float[] slot = slots[random.nextInt(slots.length)];
            if (low && !hollow && slot[1] > lowest + (highest - lowest) * 0.4F) {
                continue;
            }
            HiveSlots.Spot spot = HiveSlots.spot(hive, slot, turns, PROUD);
            Vec3 off = spot.at().add(spot.out().scale(OFF));
            if (!HoverFlight.fits(level, HoverFlight.BEE.body(off))) {
                continue;
            }
            Quaternionf turn = HiveSlots.cling(slot, turns).getNormalizedRotation(new Quaternionf());
            return new Perch(spot.at(), spot.out(), turn, On.HIVE);
        }
        return null;
    }

    /** Where it lands on a flowering plant at {@code pos} (one of its open flowers, facing as it came), or null. */
    @Nullable
    Perch flowerAt(Level level, BlockPos pos, float yaw) {
        BlockState s = level.getBlockState(pos);
        List<Vec3> flowers;
        if (s.getBlock() instanceof Blooming plant) {
            flowers = plant.flowers(s);
        } else if (s.is(BlockTags.SMALL_FLOWERS)) {
            flowers = List.of(new Vec3(0.5, 0.55, 0.5));
        } else if (s.is(BlockTags.TALL_FLOWERS) && (!s.hasProperty(BlockStateProperties.DOUBLE_BLOCK_HALF)
                || s.getValue(BlockStateProperties.DOUBLE_BLOCK_HALF) == DoubleBlockHalf.LOWER)) {
            flowers = List.of(new Vec3(0.5, 1.45, 0.5));
        } else {
            flowers = List.of();
        }
        if (flowers.isEmpty()) {
            return null;
        }
        Vec3 f = flowers.get(random.nextInt(flowers.size()));
        Vec3 at = new Vec3(pos.getX() + f.x, pos.getY() + f.y, pos.getZ() + f.z);
        return new Perch(at, new Vec3(0, 1, 0), turnOf(headAt(yaw, 0), new Vec3(0, 1, 0)), On.FLOWER);
    }

    /** Where it drinks at its hive's water: on the bank at its edge, facing the water, or null. */
    @Nullable
    Perch bankAt(Level level, BlockPos water) {
        BlockPos bank = FlowerSurvey.bank(level, water);
        if (bank == null) {
            return null;
        }
        Vec3 toWater = Vec3.atLowerCornerOf(water.subtract(bank));
        Vec3 at = Vec3.atBottomCenterOf(bank.above()).add(toWater.scale(0.4));
        return new Perch(at, new Vec3(0, 1, 0), turnOf(toWater, new Vec3(0, 1, 0)), On.WATER);
    }

    /** Where it hovers before dropping onto a perch: off the comb's face, or over a flower or the bank. */
    static Vec3 approach(Perch p) {
        return p.on == On.HIVE ? p.at.add(p.out.scale(OFF)) : p.at.add(0, OVER, 0);
    }

    // ---------------------------------------------------------------- the server's tick

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        if (!(level() instanceof ServerLevel level) || isDeadOrDying() || filmed()) {
            return;
        }
        if (defender != null) {
            defender.tick(level);                // (a stinger lives with its swarm, even when its hive was broken)
            return;
        }
        if (swarmer != null) {
            swarmer.tick(level);                 // (a swarm's bee lives with its cloud: its old hive may be empty now)
            return;
        }
        if (hive == null || hiveBlock(level) == null || HiveBook.get(level).at(hive) == null) {
            discard();                       // its hive is gone (taken away, died out), and with it its bees
            return;
        }
        switch (phase) {
            case SIT -> sit(level);
            case TAKEOFF -> takeoff(level);
            case FLY -> fly(level);
            case LAND -> land(level);
        }
    }

    /** No game movement: its phases place it each tick. */
    @Override
    public void travel(Vec3 travelVector) {
        if (isDeadOrDying()) {
            super.travel(travelVector);
        }
    }

    private void sitOn(Perch p, byte doing, int ticks) {
        perch = p;
        phase = Phase.SIT;
        phaseTicks = 0;
        sitDoing = doing;
        sitFor = ticks;
        entityData.set(DATA_SURFACE, new Quaternionf(p.turn));
        setPos(p.at.x, p.at.y, p.at.z);
        setDeltaMovement(Vec3.ZERO);
        setDoing(IDLE);
    }

    private void sit(ServerLevel level) {
        phaseTicks++;
        if (perch == null) {
            decide(level);
            return;
        }
        setPos(perch.at.x, perch.at.y, perch.at.z);
        if (goingIn && perch.on == On.HIVE && phaseTicks > SETTLE) {
            discard();                       // in through the curtain or the slit
            return;
        }
        if (goingIn && perch.on != On.HIVE) {
            phaseTicks = Math.max(phaseTicks, SETTLE + sitFor);   // (called home from a flower: off at once)
        }
        if (phaseTicks <= SETTLE) {
            setDoing(IDLE);
        } else if (phaseTicks <= SETTLE + sitFor) {
            setDoing(sitDoing);
        } else if (phaseTicks <= SETTLE * 2 + sitFor && sitDoing != IDLE) {
            setDoing(IDLE);
        } else {
            decide(level);
        }
    }

    /** At the end of a sit (or in the air at a loop's point): what next, by its job. */
    private void decide(ServerLevel level) {
        On on = phase == Phase.SIT && perch != null ? perch.on : null;
        if (goingIn) {
            if (on == On.HIVE) {
                discard();
            } else {
                home(level);
            }
            return;
        }
        switch (role) {
            case GUARD -> {
                if (on == On.HIVE) {
                    sitOn(perch, hot(level) ? FAN : IDLE, GUARD_TURN);
                } else {
                    home(level);
                }
            }
            case FORAGER -> forager(level, on);
            case WATER -> {
                if (on == On.HIVE && !drank) {
                    Hive h = HiveBook.get(level).at(hive);
                    Perch bank = h == null || h.water == null ? null : bankAt(level, h.water);
                    if (bank == null || !flyTo(level, bank)) {
                        role = Role.FORAGER;     // (no water to fetch: it forages)
                    }
                } else if (on == On.WATER) {
                    drank = true;
                    home(level);
                } else if (on == On.HIVE) {
                    discard();
                } else {
                    home(level);
                }
            }
            case DEFENDER, SWARMER -> discard();       // (a stinger or a swarm's bee without its mind: its swarm is gone)
            case DRONE -> {
                if (on == On.HIVE && loop.isEmpty() && !danced) {
                    loopOver(level);
                    danced = true;           // (once: a drone's one flight)
                    if (loop.isEmpty()) {
                        discard();
                        return;
                    }
                    nextLoopPoint(level);
                } else if (on == null && !loop.isEmpty()) {
                    nextLoopPoint(level);
                } else if (on == On.HIVE) {
                    discard();
                } else {
                    home(level);
                }
            }
        }
    }

    private void forager(ServerLevel level, @Nullable On on) {
        if (on == On.HIVE) {
            if (pollen()) {
                Hive h = HiveBook.get(level).at(hive);
                boolean rich = h != null && h.flowers >= RICH;
                if (rich && !danced && !(hiveBlock(level).getBlock() instanceof CavityHiveBlock)) {
                    danced = true;
                    sitOn(perch, DANCE, DANCE_TICKS);   // the way and the distance to its flowers, danced on the comb
                } else {
                    discard();
                }
                return;
            }
            if (!toAFlower(level, null)) {
                discard();                   // (nothing in flower it can get to: it stays in)
            }
        } else if (on == On.FLOWER) {
            flag(1, true);                   // its pollen baskets packed
            if (--flowersLeft > 0 && toAFlower(level, lastFlower)) {
                return;
            }
            home(level);
        } else {
            home(level);
        }
    }

    /** A hive's flowers are rich at this many points: its foragers dance (my pick; the woodland gives about 52). */
    public static final int RICH = 30;

    /**
     * Off to one of its hive's flowers: any of the nearest its hive found, or (on from one) one within 6 blocks of it.
     * False when none can be reached.
     */
    private boolean toAFlower(ServerLevel level, @Nullable BlockPos near) {
        Hive h = HiveBook.get(level).at(hive);
        if (h == null || h.spots.isEmpty()) {
            return false;
        }
        List<BlockPos> choice = new ArrayList<>();
        for (BlockPos p : h.spots) {
            if (near == null || (!p.equals(near) && p.distSqr(near) <= 36)) {
                choice.add(p);
            }
        }
        for (int t = 0; t < 3 && !choice.isEmpty(); t++) {
            BlockPos p = choice.remove(random.nextInt(choice.size()));
            if (!level.isLoaded(p)) {
                continue;
            }
            Perch f = flowerAt(level, p, yawToward(Vec3.atCenterOf(p)));
            if (f != null && flyTo(level, f)) {
                lastFlower = p;
                return true;
            }
        }
        return false;
    }

    private float yawToward(Vec3 to) {
        return (float) (Mth.atan2(to.z - getZ(), to.x - getX()) * Mth.RAD_TO_DEG) - 90.0F;
    }

    /** Home to its comb or apron (in the air: there and in). With no way home it is gone. */
    private void home(ServerLevel level) {
        for (int t = 0; t < 3; t++) {
            Perch slot = hiveSlot(level, role == Role.GUARD);
            if (slot != null && flyTo(level, slot)) {
                return;
            }
        }
        discard();
    }

    /** A drone's loop: four points on a ring 6 to 9 blocks across, 8 to 12 over its hive, in open sky. */
    private void loopOver(ServerLevel level) {
        loop.clear();
        double r = 6 + random.nextDouble() * 3, up = 8 + random.nextDouble() * 4, a0 = random.nextDouble() * Math.PI * 2;
        for (int i = 0; i < 4; i++) {
            double a = a0 + i * Math.PI / 2;
            Vec3 p = Vec3.atBottomCenterOf(hive).add(Math.cos(a) * r, up, Math.sin(a) * r);
            if (HoverFlight.fits(level, HoverFlight.BEE.body(p)) && level.canSeeSky(BlockPos.containing(p))) {
                loop.add(p);
            }
        }
    }

    private void nextLoopPoint(ServerLevel level) {
        while (!loop.isEmpty()) {
            Vec3 p = loop.remove(0);
            if (flyThrough(level, p)) {
                return;
            }
        }
        home(level);
    }

    /** Off to land on a perch: takes off first if it sits. False when no route there. */
    private boolean flyTo(ServerLevel level, Perch p) {
        return start(level, approach(p), p);
    }

    /** Off to a point in the air (a drone's loop). */
    private boolean flyThrough(ServerLevel level, Vec3 p) {
        return start(level, p, null);
    }

    private boolean start(ServerLevel level, Vec3 point, @Nullable Perch landing) {
        Vec3 from = phase == Phase.SIT && perch != null ? offFrom(perch) : position();
        HoverFlight f = HoverFlight.plan(level, HoverFlight.BEE, from, point, phase == Phase.FLY && flight != null ? flight.velocity() : Vec3.ZERO, HoverFlight.BEE.cruise());
        if (f == null) {
            return false;
        }
        flight = f;
        goal = landing;
        goalPoint = point;
        if (phase == Phase.SIT && perch != null) {
            phase = Phase.TAKEOFF;
            phaseTicks = 0;
            moveFrom = perch.at;
            moveTo = from;
            setDoing(TAKEOFF);
        } else {
            phase = Phase.FLY;
        }
        return true;
    }

    /** Where it is once off a perch: off the comb's face, or a little up from a flower or the bank. */
    private static Vec3 offFrom(Perch p) {
        return p.on == On.HIVE ? p.at.add(p.out.scale(OFF)) : p.at.add(0, 0.3, 0);
    }

    private void takeoff(ServerLevel level) {
        phaseTicks++;
        double t = ease(phaseTicks / (double) TAKEOFF_TICKS);
        Vec3 at = moveFrom.lerp(moveTo, t);
        setPos(at.x, at.y, at.z);
        if (flight != null) {
            face(flight.end().subtract(at), 0.0F);
        }
        if (phaseTicks >= TAKEOFF_TICKS) {
            perch = null;
            phase = Phase.FLY;
            setDoing(HOVER);
        }
    }

    private void fly(ServerLevel level) {
        if (flight == null) {
            decide(level);
            return;
        }
        Vec3 at = flight.step(position());
        Vec3 v = flight.velocity();
        setPos(at.x, at.y, at.z);
        setDeltaMovement(v);
        double speed = v.length();
        if (speed > 1.0E-3) {
            face(v, (float) Mth.clamp(-Math.toDegrees(Math.atan2(v.y, Math.sqrt(v.x * v.x + v.z * v.z))), -30.0, 30.0));
        }
        byte d = doing();
        setDoing(d == CRUISE ? (speed < 0.09 ? HOVER : CRUISE) : (speed > 0.13 ? CRUISE : HOVER));
        if (flight.there(at)) {
            flight = null;
            if (goal != null) {
                phase = Phase.LAND;
                phaseTicks = 0;
                moveFrom = at;
                moveTo = goal.at;
                setDoing(LAND);
                entityData.set(DATA_SURFACE, new Quaternionf(goal.turn));
            } else {
                decide(level);
            }
        } else if (flight.late()) {
            flight = null;
            if (++tries > 3) {
                discard();
            } else {
                home(level);
            }
        }
    }

    private void land(ServerLevel level) {
        phaseTicks++;
        double t = ease(phaseTicks / (double) LAND_TICKS);
        Vec3 at = moveFrom.lerp(moveTo, t);
        setPos(at.x, at.y, at.z);
        setDeltaMovement(Vec3.ZERO);
        if (phaseTicks >= LAND_TICKS && goal != null) {
            Perch p = goal;
            goal = null;
            switch (p.on) {
                case HIVE -> sitOn(p, IDLE, goingIn || role != Role.GUARD ? 0 : GUARD_TURN);
                case FLOWER -> sitOn(p, FORAGE, SIP + random.nextInt(40));
                case WATER -> sitOn(p, FORAGE, DRINK + random.nextInt(40));
            }
        }
    }

    private void face(Vec3 way, float pitch) {
        if (way.horizontalDistanceSqr() > 1.0E-8) {
            float yaw = (float) (Mth.atan2(way.z, way.x) * Mth.RAD_TO_DEG) - 90.0F;
            setYRot(yaw);
            yBodyRot = yaw;
            yHeadRot = yaw;
        }
        setXRot(pitch);
    }

    private static double ease(double t) {
        t = Mth.clamp(t, 0, 1);
        return t * t * (3 - 2 * t);
    }

    /** The hot hours (11:00 to 16:00): guards fan at the entrance, a forager fetches water. */
    public static boolean hot(Level level, BlockPos at) {
        long time = Math.floorMod(com.antcolonies.colony.Colony.dayTimeAt(level, at), 24000L);
        return time >= 5000 && time < 10000;
    }

    private boolean hot(Level level) {
        return hot(level, hive);
    }

    // ---------------------------------------------------------------- a light, unsaved creature

    /** Never saved with its chunk: its hive sends new ones. */
    @Override
    public boolean shouldBeSaved() {
        return false;
    }

    @Override
    public boolean removeWhenFarAway(double distanceToClosestPlayer) {
        return false;
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    protected void doPush(Entity other) {
    }

    @Override
    public boolean canBeCollidedWith() {
        return false;
    }

    @Override
    public boolean causeFallDamage(float fallDistance, float multiplier, DamageSource source) {
        return false;
    }

    @Override
    protected void checkFallDamage(double y, boolean onGround, BlockState state, BlockPos pos) {
    }

    /** Killed, it drops to the ground. */
    @Override
    public void die(DamageSource source) {
        super.die(source);
        noPhysics = false;
        setNoGravity(false);
        setXRot(0.0F);
    }

    /** The death clip is played to its end (0.65 s), and it lies a second more. */
    @Override
    protected void tickDeath() {
        deathTime++;
        if (deathTime >= 33 && !level().isClientSide && !isRemoved()) {
            remove(RemovalReason.KILLED);
        }
    }

    @Override
    protected net.minecraft.sounds.SoundEvent getHurtSound(DamageSource source) {
        return null;
    }

    @Override
    protected net.minecraft.sounds.SoundEvent getDeathSound() {
        return null;
    }

    // ---------------------------------------------------------------- its clips

    public static Clips clips() {
        return Clips.of(HoneyBeeEntity.class, SavannaMod.MODID, "honey_bee");
    }

    private static final java.util.Map<String, RawAnimation> FILM_CLIPS = new java.util.concurrent.ConcurrentHashMap<>();
    private static final RawAnimation DEATH = RawAnimation.begin().thenPlayAndHold("death");

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        SteadyController<HoneyBeeEntity> body = new SteadyController<>(this, "body", BLEND, this::animate);
        body.setCustomInstructionKeyframeHandler(note -> {
        });
        controllers.add(body);
    }

    /** How fast its looping clips play: 0.92 to 1.08 of their speed, fixed for each, so a wall never breathes in step. */
    public double loopRate() {
        long bits = getUUID().getLeastSignificantBits() ^ getUUID().getMostSignificantBits();
        return 0.92 + 0.16 * (Math.floorMod(bits, 1000L) / 999.0);
    }

    private PlayState animate(AnimationState<HoneyBeeEntity> state) {
        AnimationController<HoneyBeeEntity> player = state.getController();
        player.setAnimationSpeed(1.0);
        Component film = getCustomName();
        if (film != null && film.getString().startsWith("film:")) {
            return state.setAndContinue(FILM_CLIPS.computeIfAbsent(film.getString().substring(5), c -> RawAnimation.begin().thenLoop(c)));
        }
        if (isDeadOrDying()) {
            return state.setAndContinue(DEATH);
        }
        byte d = doing();
        int id = entityData.get(DATA_DOING_ID);
        if (id != shownDoingId) {
            shownDoingId = id;
            if (d == TAKEOFF || d == LAND) {
                player.forceAnimationReset();        // a one-shot from its start
            }
        }
        String clip = CLIPS[Mth.clamp(d, 0, CLIPS.length - 1)];
        if (clips().loops(clip)) {
            player.setAnimationSpeed(loopRate());
        }
        return state.setAndContinue(clips().anim(clip));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return cache;
    }

    /** A bee named for the film camera ({@code film:<clip>}) stays where it is put, playing that clip. */
    public boolean filmed() {
        Component name = getCustomName();
        return name != null && name.getString().startsWith("film:");
    }

    /**
     * For the film camera: its job, its clip, what it sits on (or is landing on; air in flight), the compass side of the
     * comb it faces out to, and all four as one {@code take} (so the camera's {@code until} and {@code aim} pick the same bee).
     */
    @Override
    public void filmFacts(java.util.Map<String, Object> out) {
        Perch p = phase == Phase.LAND ? goal : phase == Phase.FLY ? null : perch;
        String on = p == null ? "air" : p.on.name().toLowerCase(java.util.Locale.ROOT);
        String side = p == null || p.on != On.HIVE ? "up"
                : net.minecraft.core.Direction.getNearest(p.out.x, 0, p.out.z).getSerializedName();
        Entity target = riding();
        if (target != null) {                // a stinger clinging to its target: the compass side of the body it is on
            Vec3 n = BeeDefender.normal(target, ridePoint(), 1.0F);
            on = "target";
            side = net.minecraft.core.Direction.getNearest(n.x, 0, n.z).getSerializedName();
        } else if (role == Role.DEFENDER) {
            on = "air";
            side = "up";
        }
        // a dying bee plays its death (the drawing side's own, as Minecraft's dying mobs), whatever its clip was
        String clip = isDeadOrDying() ? "death" : CLIPS[Mth.clamp(doing(), 0, CLIPS.length - 1)];
        String job = role.name().toLowerCase(java.util.Locale.ROOT);
        out.put("role", job);
        out.put("doing", clip);
        out.put("on", on);
        out.put("side", side);
        out.put("take", job + "-" + clip + "-" + on + "-" + side);
        out.put("pollen", pollen());
        out.put("going_in", goingIn);
    }

    @Override
    public String toString() {
        return "honey bee " + role + " " + phase + (goingIn ? " going in" : "") + " at " + blockPosition();
    }
}
