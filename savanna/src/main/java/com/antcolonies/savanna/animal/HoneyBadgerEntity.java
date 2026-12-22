package com.antcolonies.savanna.animal;

import com.antcolonies.savanna.block.ground.Turf;
import javax.annotation.Nullable;

import com.antcolonies.animal.AnimalLife;
import com.antcolonies.animal.Attention;
import com.antcolonies.animal.HasLife;
import com.antcolonies.animal.TrueFloors;
import com.antcolonies.entity.body.BlockMoves;
import com.antcolonies.entity.body.BodyPlans;
import com.antcolonies.entity.body.ClipMap;
import com.antcolonies.entity.body.Clips;
import com.antcolonies.entity.body.GaitShift;
import com.antcolonies.entity.body.Gaits;
import com.antcolonies.entity.body.MoveRider;
import com.antcolonies.entity.body.SteadyController;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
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
 * The honey badger (M9 savanna land animals, 2026-12-12, {@code docs/plans/honey-badger-game.md}; Neon's model, two coats
 * and 23 clips, approved by the user 2026-12-10, {@code docs/handoff/honey_badger.md}). Animals are fun first: inspired by
 * the real one (<i>Mellivora capensis</i>), every number my pick.
 * <p>
 * His day ({@link HoneyBadgerGoals}): out from the afternoon through the night into the morning, trotting wide rounds,
 * nosing out grubs and digging them up, snapping up insects; asleep curled in a scraped bed through the heat. He comes to
 * honeycomb thrown on the ground. He runs from nothing: he snarls at who comes close, snaps at who stays, and charges who
 * hurts him.
 * <p>
 * His body: his clips by name from his clip file ({@link Clips}); standing and lying and the clips between them from his
 * body plan ({@link ClipMap}); his gaits (walk, trot, run) played at the speed his stride needs ({@link Gaits}); Neon's
 * moves up and down a block ({@link MoveRider}); what he is doing synced as one byte.
 */
public class HoneyBadgerEntity extends PathfinderMob implements GeoEntity, HasLife, com.antcolonies.debug.FilmFacts {
    /** What he is doing (synced). Calm is standing, or on the move. */
    public static final byte CALM = 0, ALERT = 1, SNIFF = 2, SNARL = 3, BITE = 4, DIG = 5, DIG_BED = 6, EAT = 7, DRINK = 8,
            SHAKE = 9, REST_DOWN = 10, REST = 11, REST_UP = 12;
    /** Each doing's clip, by its number (calm: standing, {@code idle}). */
    static final String[] DOING_CLIPS = {"idle", "mood_alert", "sniff_ground", "snarl_threat", "bite_lunge", "dig_burrow",
            "dig_burrow_rhythm", "eat_honey", "drink", "shake_off", "rest_down", "rest", "rest_up"};

    /** The doing whose clip this is (calm: a clip that is none of them). */
    static byte doingOf(String clip) {
        for (byte d = 0; d < DOING_CLIPS.length; d++) {
            if (DOING_CLIPS[d].equals(clip)) {
                return d;
            }
        }
        return CALM;
    }

    /** His two coats (synced, saved): the silver back, three in four; the smoky one. */
    public static final byte COAT_SILVER = 0, COAT_SMOKY = 1;
    static final float SMOKY_SHARE = 0.25F;

    /** The model is made at 16 px a block and drawn at its own size (Neon's card: 1.75 blocks long). */
    public static final float MODEL_SCALE = 1.0F;
    /**
     * The clips' blend (ticks): GeckoLib eases from one clip into the next this long, then plays the new one from its start.
     * Read by {@code tools/clip_check.py} (his plan's {@code checks.controller}); Neon checked all 77 switches at 5.
     */
    public static final int BLEND = 5;
    /** Within this many blocks of a player he is never removed (as the hare and the tortoise). */
    static final double KEEP_NEAR = 96.0;
    /** His paces on level land (blocks a second): nosing about, his jog-trot, his charge. */
    public static final double WALK_PACE = 1.0, TROT_PACE = 1.7, RUN_PACE = 3.6;
    /** He moved within this many ticks: he is drawn on the move. */
    static final int WALK_HOLD = 4;
    /** He turns at most this much a tick (degrees) on the move, and on the spot to face something. */
    static final float MAX_TURN = 30.0F, FACE_TURN = 14.0F;
    /** His bite: the clip's tick it lands on (Neon's card: tick 7), and how far from his middle his jaws reach (blocks, to the other's near side). */
    static final int BITE_TICK = 7;
    static final double BITE_REACH = 1.45;
    /** His anger at who hurt him lasts this long after the last hurt (ticks), and while they are within this many blocks. */
    static final int FOE_TICKS = 200;
    static final double FOE_REACH = 16.0;

    private static final EntityDataAccessor<Byte> DATA_DOING = SynchedEntityData.defineId(HoneyBadgerEntity.class, EntityDataSerializers.BYTE);
    /** Counted up at every doing started, so the same one-shot started again plays from its start. */
    private static final EntityDataAccessor<Integer> DATA_DOING_ID = SynchedEntityData.defineId(HoneyBadgerEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Byte> DATA_LIFE = AnimalLife.dataFor(HoneyBadgerEntity.class);
    private static final EntityDataAccessor<Byte> DATA_COAT = SynchedEntityData.defineId(HoneyBadgerEntity.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<CompoundTag> DATA_MOVE = SynchedEntityData.defineId(HoneyBadgerEntity.class, EntityDataSerializers.COMPOUND_TAG);

    /** His block moves (Neon's: {@code up} and {@code down} at a walk, {@code up_fast} and {@code down_fast} at a trot). */
    public static final BlockMoves MOVES = BlockMoves.of(HoneyBadgerEntity.class, com.antcolonies.savanna.SavannaMod.MODID, "honey_badger");

    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    private final AnimalLife life;
    /** His gaits from his body plan, and his postures and the clips between them. */
    final Gaits gaits = BodyPlans.gaitsOf("honey_badger");
    final ClipMap clipMap = BodyPlans.clipMapOf("honey_badger");
    /** The gait drawn (client): a change waits for the stride's matching moment. */
    private final GaitShift gaitShift = new GaitShift();
    /**
     * Rides him up and down a block. His body 0.86 blocks ahead of his box's middle to the nose, 0.88 behind to the tail's
     * tip and 0.65 tall, his paws 2.36 px out (his geo, measured 2026-12-12). Charging he takes Minecraft's own step.
     */
    private final MoveRider rider = new MoveRider(this, new MoveRider.Setup(MOVES, DATA_MOVE)
            .edge(MoveRider.Edge.UP, "up").edge(MoveRider.Edge.DOWN, "down")
            .edge(MoveRider.Edge.RUN_UP, "up_fast").edge(MoveRider.Edge.RUN_DOWN, "down_fast").run(gaits.of("trot").from())
            .modelScale(MODEL_SCALE).feetOut(2.36).body(0.86, 0.88, 0.65));

    /** The game tick his doing started. */
    int doingSince;
    /** The last tick he moved, and how far a tick, eased (for the clips). */
    private int movedTick = -100;
    private double stride;
    /** Drawing only: the doing whose clip was last started. */
    private int shownDoingId = -1;

    /** Where he first came (his rounds keep within {@link HoneyBadgerGoals#HOME_RANGE} of it). */
    @Nullable
    BlockPos home;
    /** What has his attention (a player or a big animal near; null: nothing), kept by {@link HoneyBadgerGoals#look}. */
    @Nullable
    Entity wary;
    /** Those he has looked at long enough for now, by entity id, and his tick till when. */
    final java.util.Map<Integer, Integer> usedTo = new java.util.HashMap<>();
    /** Who hurt him, and until when (his tick) he is after them. */
    @Nullable
    LivingEntity foe;
    int foeUntil;
    /** Whom his bite is at, whether that bite landed, and whether it was an insect he has in his mouth now. */
    @Nullable
    LivingEntity biteAt;
    boolean bit, swallowed;
    /** He means to shake himself (wet, stung, after a fight). */
    boolean shakeSoon;
    private boolean wet;
    /** Full till this tick (a meal), full of honey till this one, easy with players till this one (fed honey). */
    int fullUntil, honeyFullUntil, easyUntil;
    /** The day he last drank, and the day he scraped his bed. */
    long drankDay = -1, bedDay = -1;
    /** Led by a game test or the film camera ("Led:1b"): his own goals are off, so only where he is sent moves him. */
    public boolean led;

    /** Where his eyes go (drawn only, {@code client/HoneyBadgerModel}): a player within 8 blocks, else anything stirring within 6. */
    public final Attention attention = new Attention(8.0, HoneyBadgerEntity::catchesEye);

    public HoneyBadgerEntity(EntityType<? extends HoneyBadgerEntity> type, Level level) {
        super(type, level);
        life = new AnimalLife(this, DATA_LIFE);
        moveControl = new HeavyTurn(this, MAX_TURN);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return PathfinderMob.createMobAttributes().add(Attributes.MAX_HEALTH, 24.0).add(Attributes.ARMOR, 6.0)
                .add(Attributes.MOVEMENT_SPEED, 0.25).add(Attributes.KNOCKBACK_RESISTANCE, 0.5).add(Attributes.STEP_HEIGHT, 1.0)
                .add(Attributes.ATTACK_DAMAGE, 3.0).add(Attributes.FOLLOW_RANGE, 40.0);
    }

    /** Minecraft's ground route finder reading a square's floor truly: no route onto a root step on a block (BUGS 567). */
    @Override
    protected PathNavigation createNavigation(Level level) {
        return TrueFloors.ground(this, level);
    }

    @Override
    protected void registerGoals() {
        HoneyBadgerGoals.register(this, goalSelector);
    }

    @Override
    public AnimalLife life() {
        return life;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        AnimalLife.define(builder, DATA_LIFE);
        builder.define(DATA_DOING, CALM);
        builder.define(DATA_DOING_ID, 0);
        builder.define(DATA_COAT, COAT_SILVER);
        MoveRider.define(builder, DATA_MOVE);
    }

    /** Whether his own mind runs: not led. */
    boolean free() {
        return !led;
    }

    public byte coat() {
        return entityData.get(DATA_COAT);
    }

    public void setCoat(byte coat) {
        entityData.set(DATA_COAT, coat == COAT_SMOKY ? COAT_SMOKY : COAT_SILVER);
    }

    /** His block moves' rider (both sides). */
    public MoveRider rider() {
        return rider;
    }

    /** On a block move his move places him; else he walks as any animal. */
    @Override
    public void travel(Vec3 travelVector) {
        if (rider.travel(mayStartMove())) {
            return;
        }
        super.travel(travelVector);
    }

    /** Whether a block move may start: calm, walking or trotting (charging or in a fight: Minecraft's own step). */
    private boolean mayStartMove() {
        return doing() == CALM && foe == null && !isDeadOrDying() && !"run".equals(gaits.pick(Gaits.perSize(stride, drawnSize())).clip());
    }

    // --- what he does -------------------------------------------------------------------------------------------------

    public byte doing() {
        return entityData.get(DATA_DOING);
    }

    /**
     * Starts a doing and its clip. The doing he is on already goes on as it is, unless it is a one-shot that has played
     * out, which plays again from its start.
     */
    public void setDoing(byte doing) {
        byte now = doing();
        if (doing == now && !(oneShot(now) && doingFor() >= doingTicks(now))) {
            return;
        }
        doingSince = tickCount;
        entityData.set(DATA_DOING, doing);
        entityData.set(DATA_DOING_ID, entityData.get(DATA_DOING_ID) + 1);
        if (doing == BITE) {
            bit = false;
        }
    }

    /** Ticks since his doing started. */
    int doingFor() {
        return tickCount - doingSince;
    }

    /** How far into his doing's clip he is (clip ticks; below 0 while the clip is still being eased into). */
    public int clipTick() {
        return doingFor() - BLEND;
    }

    /** A doing whose clip plays once (his clip file says so: the bite, the shake, down and up). */
    static boolean oneShot(byte doing) {
        return doing > CALM && doing < DOING_CLIPS.length && !clips().loops(DOING_CLIPS[doing]);
    }

    /** How long a one-shot doing lasts (ticks: its clip and its blend in); 0 for the loops. */
    static int doingTicks(byte doing) {
        return oneShot(doing) ? clips().ticks(DOING_CLIPS[doing]) + BLEND : 0;
    }

    /** Whether his doing is a one-shot that has played out. */
    boolean playedOut() {
        byte d = doing();
        return oneShot(d) && doingFor() >= doingTicks(d);
    }

    /** Asks for a doing: his clip map walks the way there (up first, or down, then the clip). True once on it. */
    boolean want(byte doing) {
        byte d = doing();
        if (d == BITE && !playedOut()) {
            return doing == BITE;                            // a bite plays out first, whatever is asked
        }
        String next = clipMap.toward(DOING_CLIPS[d], playedOut(), DOING_CLIPS[doing]);
        setDoing(doingOf(next));
        return doing() == doing;
    }

    /** Asks to be on his feet to move off: up from lying first, a standing clip of his own stopped (a bite plays out). True once he may. */
    boolean onFeet() {
        String way = clipMap.way(DOING_CLIPS[doing()], playedOut(), ClipMap.STANDING);
        if (way != null) {
            setDoing(doingOf(way));
            return false;
        }
        if (doing() == BITE && !playedOut()) {
            return false;
        }
        setDoing(CALM);
        return true;
    }

    /** Whether he lies curled up (going down, lying, or getting up). */
    public boolean lying() {
        byte d = doing();
        return d == REST_DOWN || d == REST || d == REST_UP;
    }

    // --- his day (the one shared day clock) ---------------------------------------------------------------------------

    /** The time of day (Level#getDayTime's scale: 0 is 6:00, 1000 an hour) where he is. */
    long dayTime() {
        return Math.floorMod(com.antcolonies.colony.Colony.dayTimeAt(level(), blockPosition()), 24000L);
    }

    /** The day count where he is. */
    long day() {
        return Math.floorDiv(com.antcolonies.colony.Colony.dayTimeAt(level(), blockPosition()), 24000L);
    }

    /** He sleeps through the heat, 10:00 to 16:00. */
    static final long BED = 4000L, WAKE = 10000L;

    /** Whether it is his time to sleep (10:00 to 16:00). */
    public boolean bedTime() {
        long t = dayTime();
        return t >= BED && t < WAKE;
    }

    /** Whether he has eaten lately. */
    boolean full() {
        return tickCount < fullUntil;
    }

    /**
     * The speed setting (a share of his speed attribute, as routes take) that moves him this many blocks a second on level
     * land: Minecraft squares it on land, so he moves (attribute x setting)^2 / 0.454 blocks a tick (the otter's
     * {@code speedFor}, measured there).
     */
    double speedFor(double blocksPerSecond) {
        return Math.sqrt(blocksPerSecond / 20.0 * 0.454) / getAttributeValue(Attributes.MOVEMENT_SPEED);
    }

    // --- his temper ---------------------------------------------------------------------------------------------------

    private static double catchesEye(Entity seen, double distance, boolean moving) {
        if (seen instanceof Player p) {
            return Attention.playerInReach(p, distance, 8.0, 4.0) && !p.isSpectator() ? 0.5 : 0;
        }
        return moving && !(seen instanceof HoneyBadgerEntity) && distance < 6.0 ? 1.0 : 0;
    }

    /** Flat distance from his middle to the other's near side. */
    double near(Entity e) {
        return HomeGroup.flat(position(), e.getX(), e.getZ()) - e.getBbWidth() * 0.5;
    }

    /** His bite lands at the clip's tick, on whom it is at if still in reach: an insect goes down whole, anyone else is hurt. */
    private void biteLands() {
        LivingEntity at = biteAt;
        biteAt = null;
        if (at == null || !at.isAlive() || near(at) > BITE_REACH || Math.abs(at.getY() - getY()) > 1.5) {
            return;
        }
        if (at instanceof PreyInsect p) {
            if (HoneyBadgerGoals.edible(p)) {
                p.discard();
                swallowed = bit = true;
                playSound(SoundEvents.FOX_BITE, 0.7F, 0.9F);
            }
            return;
        }
        bit = doHurtTarget(at);
        playSound(SoundEvents.FOX_BITE, 1.0F, 0.75F);
    }

    /** His snarl: a deep rattle for his size. */
    void growl() {
        playSound(SoundEvents.POLAR_BEAR_WARNING, 0.7F, 1.5F + random.nextFloat() * 0.15F);
    }

    /**
     * Hurt by anyone who can be a foe, he is after them ({@link HoneyBadgerGoals.FightGoal}); by no one (a cactus, a fall), or
     * by a creative player, who cannot be hurt back, he only shakes it off.
     */
    @Override
    public boolean hurt(DamageSource source, float amount) {
        boolean hit = super.hurt(source, amount);
        if (hit && !level().isClientSide && isAlive() && free()) {
            if (source.getEntity() instanceof LivingEntity by && by != this && Anger.canBeFoe(by)) {
                if (foe != by) {
                    growl();
                }
                foe = by;
                foeUntil = tickCount + FOE_TICKS;
            } else {
                shakeSoon = true;
            }
        }
        return hit;
    }

    /** No venom troubles him. */
    @Override
    public boolean canBeAffected(MobEffectInstance effect) {
        return !effect.is(MobEffects.POISON) && super.canBeAffected(effect);
    }

    // --- his body -----------------------------------------------------------------------------------------------------

    @Override
    public void tick() {
        super.tick();
        rider.noteMoved();                                   // his pace for the rider: running moves at a trot
        double dx = getX() - xo, dz = getZ() - zo, moved = Math.sqrt(dx * dx + dz * dz);
        if (moved > 0.004) {
            // a start from standing takes its real first move (BUGS 486)
            stride = tickCount - movedTick > WALK_HOLD ? moved : stride + (moved - stride) * 0.5;
            movedTick = tickCount;
        }
        if (level().isClientSide) {
            attention.tick(this);
            return;
        }
        if (home == null) {
            home = blockPosition();
        }
        if (rider.play() != null && (hurtTime > 0 || doing() != CALM || foe != null)) {
            rider.cut();                                     // hurt, or a doing of his own: he stops where he is
        }
        if (led) {
            return;
        }
        if (isInWater()) {
            wet = true;
        } else if (wet && onGround()) {
            wet = false;
            shakeSoon = true;                                // out of the water
        }
        HoneyBadgerGoals.look(this);
        byte d = doing();
        if (d == BITE && clipTick() == BITE_TICK) {
            biteLands();
        }
        // a one-shot played out: what his clip map says it leads into (down into sleep, the rest back to standing)
        if (oneShot(d) && playedOut()) {
            setDoing(doingOf(clipMap.after(DOING_CLIPS[d])));
        }
    }

    /**
     * His claws at work: soil thrown back past him from between his front paws, with its sound (the server, each tick of a
     * dig; a few bits every third tick).
     */
    void throwSoil() {
        if (!(level() instanceof ServerLevel server) || clipTick() < 2 || tickCount % 3 != 0) {
            return;
        }
        float yaw = getYRot() * Mth.DEG_TO_RAD;
        double ax = -Mth.sin(yaw), az = Mth.cos(yaw);
        double px = getX() + ax * 0.65, pz = getZ() + az * 0.65;
        BlockPos under = BlockPos.containing(px, getY() - 0.2, pz);
        BlockState soil = level().getBlockState(under);
        if (soil.isAir() || !soil.getFluidState().isEmpty() || Turf.is(soil)) {
            soil = Blocks.DIRT.defaultBlockState();          // (the turf's own bits are plain grey)
        }
        for (int i = 0; i < 4; i++) {
            double side = (random.nextDouble() - 0.5) * 0.3;
            server.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, soil), px - az * side, getY() + 0.08, pz + ax * side, 0,
                    -ax * (0.6 + random.nextDouble() * 0.5), 0.9 + random.nextDouble() * 0.5, -az * (0.6 + random.nextDouble() * 0.5), 0.35);
        }
        if (tickCount % 6 == 0) {
            playSound(soil.getSoundType(level(), under, this).getHitSound(), 0.5F, 0.8F + random.nextFloat() * 0.2F);
        }
    }

    /** Whether he is on the move (drawing only): he moved within the last {@link #WALK_HOLD} ticks. */
    public boolean walking() {
        return tickCount - movedTick <= WALK_HOLD;
    }

    /** His drawn size (his life's size times his model's scale): his stride's yardstick. */
    double drawnSize() {
        return getScale() * MODEL_SCALE;
    }

    /** The death clip is played to its end, and he lies a second more before the body goes. */
    @Override
    protected void tickDeath() {
        deathTime++;
        if (deathTime >= clips().ticks("death") + BLEND + 20 && !level().isClientSide() && !isRemoved()) {
            level().broadcastEntityEvent(this, (byte) 60);
            remove(Entity.RemovalReason.KILLED);
        }
    }

    /** Kept near a player (as the hare), else removed far away (Minecraft's own rule past 128). */
    @Override
    public boolean removeWhenFarAway(double distanceToClosestPlayer) {
        return distanceToClosestPlayer > KEEP_NEAR * KEEP_NEAR && !hasCustomName() && !led;
    }

    /** Asleep, nothing pushes him about. */
    @Override
    public boolean isPushable() {
        return !lying() && super.isPushable();
    }

    @Override
    public SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, MobSpawnType spawnType, @Nullable SpawnGroupData data) {
        SpawnGroupData out = super.finalizeSpawn(level, difficulty, spawnType, data);
        var follow = getAttribute(Attributes.FOLLOW_RANGE);
        if (follow != null) {
            follow.removeModifiers();                        // Minecraft's random bonus off: his reaches are rules
        }
        life.setUp(life.spawnsYoung(level.getRandom()), level.getRandom());
        life.apply();
        setCoat(level.getRandom().nextFloat() < SMOKY_SHARE ? COAT_SMOKY : COAT_SILVER);
        home = blockPosition();
        return out;
    }

    // --- spawning by himself (the spawning check list, CLAUDE.md) -----------------------------------------------------

    /**
     * Where he may spawn by himself: on grass, coarse dirt or dirt (never mud), out of water, at the ground's top in its
     * column with nothing over it but leaves (the hare's and the tortoise's rule). His group spawns one at a time.
     */
    public static boolean canSpawn(EntityType<HoneyBadgerEntity> type, LevelAccessor level, MobSpawnType reason, BlockPos pos, RandomSource random) {
        BlockState ground = level.getBlockState(pos.below());
        if (!ground.is(BlockTags.DIRT) || ground.is(Blocks.MUD) || !level.getFluidState(pos).isEmpty()
                || level.getFluidState(pos.below()).is(FluidTags.WATER)) {
            return false;
        }
        return pos.getY() == com.antcolonies.colony.GroundTop.y(level, pos.getX(), pos.getZ());
    }

    /** The world's own rules (light, grass blocks only) do not apply: his spawn rule has said where he may be. */
    @Override
    public boolean checkSpawnRules(LevelAccessor level, MobSpawnType reason) {
        return true;
    }

    // --- saving -------------------------------------------------------------------------------------------------------

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        life.save(tag);
        if (home != null) {
            tag.put("Home", NbtUtils.writeBlockPos(home));
        }
        tag.putByte("Coat", coat());
        tag.putLong("DrankDay", drankDay);
        tag.putLong("BedDay", bedDay);
        if (led) {
            tag.putBoolean("Led", true);
        }
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        life.load(tag);
        home = NbtUtils.readBlockPos(tag, "Home").orElse(null);
        setCoat(tag.getByte("Coat"));
        drankDay = tag.contains("DrankDay") ? tag.getLong("DrankDay") : -1;
        bedDay = tag.contains("BedDay") ? tag.getLong("BedDay") : -1;
        led = tag.getBoolean("Led");
        life.apply();
    }

    /** For the in-game camera's recordings: his doing, what he is wary of, his foe, his block move. */
    @Override
    public void filmFacts(java.util.Map<String, Object> out) {
        out.put("doing", DOING_CLIPS[Mth.clamp(doing(), 0, DOING_CLIPS.length - 1)]);
        out.put("doing_for", doingFor());
        out.put("wary", wary == null ? "" : wary.getType().toShortString() + " " + wary.getId());
        out.put("foe", foe == null ? "" : foe.getType().toShortString() + " " + foe.getId());
        out.put("move", rider.clip());
    }

    /** For game tests: ticks on his doing, where he came, the day he last drank, his foe, whether he was fed honey lately. */
    public int doingForTests() {
        return doingFor();
    }

    @Nullable
    public BlockPos homeForTests() {
        return home;
    }

    public long drankDayForTests() {
        return drankDay;
    }

    @Nullable
    public LivingEntity foeForTests() {
        return foe;
    }

    public boolean easyForTests() {
        return tickCount < easyUntil;
    }

    /** For game tests: full for this long (ticks; 0: hungry now). */
    public void fullForTests(int ticks) {
        fullUntil = tickCount + ticks;
    }

    /** For game tests: has drunk today. */
    public void drankTodayForTests() {
        drankDay = day();
    }

    /** For game tests: the route speed that moves him this many blocks a second. */
    public double speedForTests(double blocksPerSecond) {
        return speedFor(blocksPerSecond);
    }

    /** What he is about, for tests' messages. */
    public String about() {
        var p = getNavigation().getPath();
        return "doing " + DOING_CLIPS[Mth.clamp(doing(), 0, DOING_CLIPS.length - 1)] + " for " + doingFor()
                + ", wary " + (wary == null ? "-" : wary.getName().getString() + " at " + String.format("%.1f", distanceTo(wary)))
                + ", foe " + (foe == null ? "-" : foe.getName().getString() + " at " + String.format("%.1f", distanceTo(foe)))
                + ", full " + full() + ", home " + home + ", at " + blockPosition()
                + ", route " + (p == null ? "none" : p.getNextNodeIndex() + "/" + p.getNodeCount() + " to " + p.getTarget())
                + ", day " + dayTime();
    }

    // --- sounds (vanilla ones as stand-ins, my picks) -----------------------------------------------------------------

    @Override
    protected SoundEvent getAmbientSound() {
        return null;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.POLAR_BEAR_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.POLAR_BEAR_DEATH;
    }

    @Override
    protected float getSoundVolume() {
        return 0.6F;
    }

    @Override
    public float getVoicePitch() {
        return 1.55F + (random.nextFloat() - 0.5F) * 0.1F;
    }

    @Override
    protected void playStepSound(BlockPos pos, BlockState state) {
        playSound(SoundEvents.WOLF_STEP, 0.1F, 0.9F);
    }

    // --- clips --------------------------------------------------------------------------------------------------------

    /** His clips as his clip file says them (each one's length and whether it loops). */
    static Clips clips() {
        return Clips.of(HoneyBadgerEntity.class, com.antcolonies.savanna.SavannaMod.MODID, "honey_badger");
    }

    /** Clips named by the film camera ({@code film:<clip>}, played looped), and his block moves' clips. */
    private static final java.util.Map<String, RawAnimation> FILM_CLIPS = new java.util.concurrent.ConcurrentHashMap<>();
    private static final java.util.Map<String, RawAnimation> MOVE_CLIPS = new java.util.concurrent.ConcurrentHashMap<>();
    private static final RawAnimation IDLE = RawAnimation.begin().thenLoop("idle");
    private static final RawAnimation DEATH = RawAnimation.begin().thenPlayAndHold("death");
    private static final RawAnimation DEATH_DOWN = RawAnimation.begin().thenPlayAndHold("death_down");

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new SteadyController<>(this, "body", BLEND, this::animate).clock((b, clip, tick) -> b.rider.clock(clip, tick)));
    }

    /** How fast his looping clips play: 0.92 to 1.08 of their speed, fixed for each badger, so no two breathe in step. */
    public double loopRate() {
        long bits = getUUID().getLeastSignificantBits() ^ getUUID().getMostSignificantBits();
        return 0.92 + 0.16 * (Math.floorMod(bits, 1000L) / 999.0);
    }

    private PlayState animate(AnimationState<HoneyBadgerEntity> state) {
        AnimationController<HoneyBadgerEntity> player = state.getController();
        player.setAnimationSpeed(1.0);
        Component film = getCustomName();
        if (film != null && film.getString().startsWith("film:")) {
            return state.setAndContinue(FILM_CLIPS.computeIfAbsent(film.getString().substring(5), c -> RawAnimation.begin().thenLoop(c)));
        }
        if (isDeadOrDying()) {
            return state.setAndContinue(lying() ? DEATH_DOWN : DEATH);    // down already: he dies where he lies
        }
        BlockMoves.Play move = rider.play();
        if (move != null) {
            if (move.turning(level().getGameTime())) {
                // turning square to the step on the spot first: his walk at half its pace, his paws stepping round
                player.setAnimationSpeed(0.5);
                return state.setAndContinue(gaits.of("walk").loop());
            }
            return state.setAndContinue(MOVE_CLIPS.computeIfAbsent(MOVES.clip(move), n -> RawAnimation.begin().thenPlayAndHold(n)));
        }
        byte d = doing();
        int id = entityData.get(DATA_DOING_ID);
        if (id != shownDoingId) {
            shownDoingId = id;
            if (d != CALM) {
                player.forceAnimationReset();                // a new doing: its clip from the start
            }
        }
        if (d > CALM && d < DOING_CLIPS.length) {
            if (!oneShot(d)) {
                player.setAnimationSpeed(loopRate());
            }
            return state.setAndContinue(clips().anim(DOING_CLIPS[d]));
        }
        if (walking()) {
            // his gait by how fast he goes, each clip's pace following his stride so his paws never slide
            double s = Gaits.perSize(stride, drawnSize());
            Gaits.Gait gait = gaitShift.shown(gaits.pick(s), s, player);
            player.setAnimationSpeed(gait.rate(s));
            return state.setAndContinue(gait.loop());
        }
        player.setAnimationSpeed(loopRate());
        return state.setAndContinue(IDLE);
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return cache;
    }
}
