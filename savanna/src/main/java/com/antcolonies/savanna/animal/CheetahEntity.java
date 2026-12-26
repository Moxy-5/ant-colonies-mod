package com.antcolonies.savanna.animal;

import javax.annotation.Nullable;

import com.antcolonies.animal.Attention;
import com.antcolonies.animal.TrueFloors;
import com.antcolonies.entity.body.BlockMoves;
import com.antcolonies.entity.body.BodyPlans;
import com.antcolonies.entity.body.ClipMap;
import com.antcolonies.entity.body.Clips;
import com.antcolonies.entity.body.Duets;
import com.antcolonies.entity.body.GaitShift;
import com.antcolonies.entity.body.Gaits;
import com.antcolonies.entity.body.MoveRider;
import com.antcolonies.entity.body.Placement;
import com.antcolonies.entity.body.SteadyController;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.damagesource.DamageSource;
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
 * The cheetah (2026-12-21, {@code docs/plans/cheetah.md}; Neon's model, two coats and 23 clips, approved by the user
 * 2026-12-14, {@code docs/handoff/cheetah.md}): the gold grass plains' lone hunter of impala. Animals are fun first: inspired
 * by the real one, every number my pick.
 * <p>
 * Its hunt ({@link CheetahHunt}): it creeps up low, runs its prey down in a sprint that builds up over three seconds and
 * lasts ten, and takes it in one of Neon's three hunting duets ({@link #DUETS}, by the gait it is in); on ground too
 * rough for a duet, with a leap. Then it lies panting and eats. When it hunts, and how far it goes for it, is its
 * stomach's say ({@link #hunger}, {@code docs/plans/real-hunger.md}): only what it eats fills it. The rest of its day:
 * {@link CheetahGoals}.
 * <p>
 * Its body: what it is doing synced as one byte, whether it stalks or chases as another; its gaits, postures and block
 * moves from Neon's files, as the honey badger's.
 */
public class CheetahEntity extends PathfinderMob implements GeoEntity, Duets.Dancer, com.antcolonies.debug.FilmFacts {
    /** What it is doing (synced). Calm is standing, or on the move. */
    public static final byte CALM = 0, SIT_DOWN = 1, SIT = 2, SIT_UP = 3, REST_DOWN = 4, REST = 5, REST_UP = 6, DRINK = 7,
            BITE = 8, POUNCE = 9, LAUNCH = 10, BRAKE = 11, EAT_DOWN = 12, EAT = 13, EAT_UP = 14, PANT = 15, LOOKOUT = 16, PANT_STAND = 17;
    /** Each doing's clip, by its number (calm: standing, {@code idle}). */
    static final String[] DOING_CLIPS = {"idle", "sit_down", "sit", "sit_up", "rest_down", "rest", "rest_up", "drink", "bite",
            "pounce", "sprint_launch", "sprint_brake", "eat_down", "eat", "eat_up", "pant", "lookout", "pant_stand"};

    /** The doing whose clip this is (calm: a clip that is none of them). */
    static byte doingOf(String clip) {
        for (byte d = 0; d < DOING_CLIPS.length; d++) {
            if (DOING_CLIPS[d].equals(clip)) {
                return d;
            }
        }
        return CALM;
    }

    /** Its two coats (synced, saved): the spotted one, and one in twenty the king's blotches. */
    public static final byte COAT_CLASSIC = 0, COAT_KING = 1;
    static final float KING_SHARE = 0.05F;

    /** Drawn at this much of the model's 16 px a block: the size the hunting duets were made for beside an impala of 1. */
    public static final float MODEL_SCALE = 0.9F;
    /** The clips' blend (ticks), read by {@code tools/clip_check.py} (its plan's {@code checks.blend}). */
    public static final int BLEND = 4;
    /** Within this many blocks of a player it is never removed. */
    static final double KEEP_NEAR = 96.0;
    /**
     * Its paces on level land (blocks a second): creeping, walking, trotting, running from something, and the sprint's
     * start and top (its sprint clip plays at most 1.8 times, 8.87 at this size; the impala gallops 7.8. At 8.8 it caught one in two).
     */
    public static final double STALK_PACE = 1.0, WALK_PACE = 1.0, TROT_PACE = 2.3, FLEE_PACE = 6.5, SPRINT_FROM = 4.5, SPRINT_TOP = 8.3;
    /** It moved within this many ticks: it is drawn on the move. */
    static final int WALK_HOLD = 3;
    /** It turns at most this much a tick (degrees) on the move, and on the spot to face something. */
    static final float MAX_TURN = 40.0F, FACE_TURN = 14.0F;

    private static final EntityDataAccessor<Byte> DATA_DOING = SynchedEntityData.defineId(CheetahEntity.class, EntityDataSerializers.BYTE);
    /** Counted up at every doing started, so the same one-shot started again plays from its start. */
    private static final EntityDataAccessor<Integer> DATA_DOING_ID = SynchedEntityData.defineId(CheetahEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Byte> DATA_COAT = SynchedEntityData.defineId(CheetahEntity.class, EntityDataSerializers.BYTE);
    /** 0: no hunt, 1: it creeps up low, 2: it runs its prey down. */
    private static final EntityDataAccessor<Byte> DATA_HUNT = SynchedEntityData.defineId(CheetahEntity.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<CompoundTag> DATA_MOVE = SynchedEntityData.defineId(CheetahEntity.class, EntityDataSerializers.COMPOUND_TAG);
    private static final EntityDataAccessor<CompoundTag> DATA_DUET = SynchedEntityData.defineId(CheetahEntity.class, EntityDataSerializers.COMPOUND_TAG);

    /** Its hunts, played with an impala (Neon's: {@code cheetah_hunt_sprint}, {@code _canter}, {@code _stalk}). */
    public static final Duets DUETS = Duets.of(CheetahEntity.class, com.antcolonies.savanna.SavannaMod.MODID, "cheetah");
    /** Its block moves (Neon's {@code step_up} and {@code step_down}, at a walk). */
    public static final BlockMoves MOVES = BlockMoves.of(CheetahEntity.class, com.antcolonies.savanna.SavannaMod.MODID, "cheetah");

    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    final Placement placement = new Placement(this);
    private final Duets.Player duet = new Duets.Player(this, DUETS, DATA_DUET, placement);
    /** Its gaits from its body plan, and its postures and the clips between them. */
    final Gaits gaits = BodyPlans.gaitsOf("cheetah");
    final ClipMap clipMap = BodyPlans.clipMapOf("cheetah");
    /** The gait drawn (client): a change waits for the stride's matching moment. */
    private final GaitShift gaitShift = new GaitShift();
    /**
     * Rides it up and down a block at a walk; faster it takes Minecraft's own step. Its body 0.98 blocks ahead of its box's
     * middle to the nose, 1.85 behind to the tail's tip and 1.28 tall, its paws 2.18 px out (its geo, measured 2026-12-21).
     */
    private final MoveRider rider = new MoveRider(this, new MoveRider.Setup(MOVES, DATA_MOVE)
            .edge(MoveRider.Edge.UP, "step_up").edge(MoveRider.Edge.DOWN, "step_down")
            .modelScale(MODEL_SCALE).feetOut(2.18).body(0.98 * MODEL_SCALE, 1.85 * MODEL_SCALE, 1.28 * MODEL_SCALE));

    /** The game tick its doing started. */
    int doingSince;
    /** The last tick it moved, and how far a tick, eased (for the clips). */
    private int movedTick = -100;
    private double stride;
    /** Drawing only: the doing whose clip was last started. */
    private int shownDoingId = -1;

    /** Its stomach, empty a day and a half after it was full (ticks), and what each bite puts in: eight fill it from hungry to full. */
    static final int STOMACH_TICKS = 36000;
    static final float A_BITE = (1.0F - Hunger.PECKISH_ABOVE) / CheetahHunt.MEAL;
    final Hunger hunger = new Hunger(STOMACH_TICKS);
    /** The world's time it may hunt again from, after a hunt (whether it worked or not). */
    long nextTry;
    /** One from an egg or a command has not killed yet: it is hungry at once, and soon tries again (for whoever wants to see a hunt). */
    boolean eager = true;
    /** Bites it still wants of the impala it has killed (0: none), and until when it lies cooling down after a chase (its tick). */
    int meal, restUntil;
    /** Out of breath from a sprint or a kill: it has its panting ({@code pant}, {@code pant_stand}) still to do (saved). */
    boolean pantDue;
    /** The hunt's prey now, or null. */
    @Nullable
    ImpalaEntity prey;
    /** On its way to prey out of its sight. */
    boolean searching;
    /** What it runs from, and until when (its tick). */
    @Nullable
    Entity fright;
    int frightUntil;
    /** The day it last drank. */
    long drankDay = -1;
    private final Wariness players = new Wariness();
    /** Led by a game test or the film camera ("Led:1b"): its own goals are off, so only where it is sent moves it. */
    public boolean led;

    /** Where its eyes go (drawn only, {@code client/CheetahModel}): an impala within 32 blocks, a player within 10, else anything stirring within 8. */
    public final Attention attention = new Attention(32.0, CheetahEntity::catchesEye);

    public CheetahEntity(EntityType<? extends CheetahEntity> type, Level level) {
        super(type, level);
        moveControl = new HeavyTurn(this, MAX_TURN, new RunUp(this, 1.1, () -> 8.3, 10.6,
                () -> doing() == CALM && !duet.on()));   // (a real cheetah's, measured)
    }

    public static AttributeSupplier.Builder createAttributes() {
        return PathfinderMob.createMobAttributes().add(Attributes.MAX_HEALTH, 20.0).add(Attributes.MOVEMENT_SPEED, 0.3)
                .add(Attributes.STEP_HEIGHT, 1.0).add(Attributes.ATTACK_DAMAGE, 5.0).add(Attributes.FOLLOW_RANGE, 64.0);
    }

    /** Minecraft's ground route finder reading a square's floor truly: no route onto a root step on a block (BUGS 567). */
    @Override
    protected PathNavigation createNavigation(Level level) {
        return TrueFloors.ground(this, level);
    }

    @Override
    protected void registerGoals() {
        CheetahGoals.register(this, goalSelector);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_DOING, CALM);
        builder.define(DATA_DOING_ID, 0);
        builder.define(DATA_COAT, COAT_CLASSIC);
        builder.define(DATA_HUNT, (byte) 0);
        MoveRider.define(builder, DATA_MOVE);
        Duets.Player.define(builder, DATA_DUET);
    }

    /** Whether its own mind runs: not led. */
    boolean free() {
        return !led;
    }

    @Override
    public Duets.Player duet() {
        return duet;
    }

    public byte coat() {
        return entityData.get(DATA_COAT);
    }

    public void setCoat(byte coat) {
        entityData.set(DATA_COAT, coat == COAT_KING ? COAT_KING : COAT_CLASSIC);
    }

    /** Whether it creeps up on its prey now, low in the grass (both sides). */
    public boolean stalking() {
        return entityData.get(DATA_HUNT) == 1;
    }

    /** Whether it runs its prey down now (both sides). */
    public boolean chasing() {
        return entityData.get(DATA_HUNT) == 2;
    }

    void setHunt(int how) {
        entityData.set(DATA_HUNT, (byte) how);
    }

    /** Its block moves' rider (both sides). */
    public MoveRider rider() {
        return rider;
    }

    /** On a block move its move places it; else it walks as any animal. */
    @Override
    public void travel(Vec3 travelVector) {
        if (rider.travel(mayStartMove())) {
            return;
        }
        super.travel(travelVector);
    }

    /** Whether a block move may start: calm at a walk (faster, stalking or in a duet: Minecraft's own step). */
    private boolean mayStartMove() {
        return doing() == CALM && !stalking() && !chasing() && !frightened() && !isDeadOrDying() && !duet.on()
                && "walk".equals(gaits.pick(Gaits.perSize(stride, drawnSize())).clip());
    }

    // --- what it does -------------------------------------------------------------------------------------------------

    public byte doing() {
        return entityData.get(DATA_DOING);
    }

    /**
     * Starts a doing and its clip. The doing it is on already goes on as it is, unless it is a one-shot that has played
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
    }

    /** Ticks since its doing started. */
    int doingFor() {
        return tickCount - doingSince;
    }

    /** How far into its doing's clip it is (clip ticks; below 0 while the clip is still being eased into). */
    public int clipTick() {
        return doingFor() - BLEND;
    }

    /** A doing whose clip plays once (its clip file says so). */
    static boolean oneShot(byte doing) {
        return doing > CALM && doing < DOING_CLIPS.length && !clips().loops(DOING_CLIPS[doing]);
    }

    /** How long a one-shot doing lasts (ticks: its clip and its blend in); 0 for the loops. */
    static int doingTicks(byte doing) {
        return oneShot(doing) ? clips().ticks(DOING_CLIPS[doing]) + BLEND : 0;
    }

    /** Whether its doing is a one-shot that has played out. */
    boolean playedOut() {
        byte d = doing();
        return oneShot(d) && doingFor() >= doingTicks(d);
    }

    /** Asks for a doing: its clip map walks the way there (up first, or down, then the clip). True once on it. */
    boolean want(byte doing) {
        setDoing(doingOf(clipMap.toward(DOING_CLIPS[doing()], playedOut(), DOING_CLIPS[doing])));
        return doing() == doing;
    }

    /** Asks to be on its feet to move off: up from lying or sitting first, a standing clip stopped. True once it may. */
    boolean onFeet() {
        String way = clipMap.way(DOING_CLIPS[doing()], playedOut(), ClipMap.STANDING);
        if (way != null) {
            setDoing(doingOf(way));
            return false;
        }
        setDoing(CALM);
        return true;
    }

    /** Whether it lies or sits, at its meal too (or is on its way down or up). */
    public boolean down() {
        byte d = doing();
        return d >= SIT_DOWN && d <= REST_UP || d >= EAT_DOWN && d <= LOOKOUT;
    }

    /** Whether it lies at its meal (or is on its way down to it or up). */
    boolean eating() {
        byte d = doing();
        return d >= EAT_DOWN && d <= EAT_UP;
    }

    /** Whether it is getting its breath back, or is about to: nothing else is begun till it has. */
    boolean panting() {
        byte d = doing();
        return pantDue || d == PANT || d == PANT_STAND;
    }

    // --- its day (the one shared day clock) ---------------------------------------------------------------------------

    /** The time of day (Level#getDayTime's scale: 0 is 6:00, 1000 an hour) where it is. */
    long dayTime() {
        return Math.floorMod(com.antcolonies.colony.Colony.dayTimeAt(level(), blockPosition()), 24000L);
    }

    /** The day count where it is. */
    long day() {
        return Math.floorDiv(com.antcolonies.colony.Colony.dayTimeAt(level(), blockPosition()), 24000L);
    }

    /** Lying in the shade 11:00 to 14:30, asleep 19:00 to 5:00. */
    static final long NOON_FROM = 5000L, NOON_TO = 8500L, NIGHT_FROM = 13000L, NIGHT_TO = 23000L;

    /** Whether it is its time to lie up: the midday heat, or the night. */
    public boolean lyingUp() {
        long t = dayTime();
        return t >= NOON_FROM && t < NOON_TO || t >= NIGHT_FROM && t < NIGHT_TO;
    }

    /** The speed setting that moves it this many blocks a second on level land (the honey badger's sum). */
    double speedFor(double blocksPerSecond) {
        return Math.sqrt(blocksPerSecond / 20.0 * 0.454) / getAttributeValue(Attributes.MOVEMENT_SPEED);
    }

    /** What its stomach makes of it now. */
    public Hunger.Mood mood() {
        return hunger.mood(level().getGameTime());
    }

    /** Whether it would hunt: not full, no kill of its own to eat, and rested from its last hunt. */
    public boolean hungry() {
        return meal <= 0 && level().getGameTime() >= nextTry && mood() != Hunger.Mood.FULL;
    }

    /** Whether it goes out to find prey now, near or far, at any hour. */
    boolean searches() {
        return hungry() && mood().searches();
    }

    /** It has killed: a meal of eight bites waits. That fills nobody: it is as hungry as it was till it has eaten them. */
    void killed() {
        com.antcolonies.savanna.watch.WildTally.note(this, "killed");
        eager = false;
        meal = CheetahHunt.MEAL;
        nextTry = level().getGameTime() + CheetahHunt.TRY_AGAIN;   // (robbed of it, it has its rest before the next)
        restUntil = tickCount + CheetahHunt.PANT_TICKS;
        pantDue = true;
        playSound(SoundEvents.CAT_PURREOW, 0.8F, 0.7F);
    }

    // --- what it fears ------------------------------------------------------------------------------------------------

    private static double catchesEye(Entity seen, double distance, boolean moving) {
        if (seen instanceof Player p) {
            return Attention.playerInReach(p, distance, 10.0, 5.0) && !p.isSpectator() ? 0.5 : 0;
        }
        if (seen instanceof ImpalaEntity) {
            return 1.0;
        }
        return moving && !(seen instanceof CheetahEntity) && distance < 8.0 ? 1.5 : 0;
    }

    /** Whether it runs from something now. */
    public boolean frightened() {
        return fright != null && fright.isAlive() && tickCount < frightUntil;
    }

    /** Runs from this for ten seconds at most; whatever it was at is dropped (a meal it may come back to). */
    void flee(Entity from) {
        fright = from;
        frightUntil = tickCount + 200;
        restUntil = 0;
        pantDue = false;
    }

    /**
     * Looks about for what it fears, twice a second: a grown lion within 16 blocks, a player walking within 7 (crouching 3;
     * one who keeps still a while is minded no more), a grown hyena within 6 (it gives up its carcass to one, as the real one
     * does). In a hunt it minds only what comes within half of that.
     */
    private void watch() {
        if ((tickCount + getId()) % 10 != 0 || duet.on()) {
            return;
        }
        double share = prey != null ? 0.5 : 1.0;
        for (Entity e : level().getEntities(this, getBoundingBox().inflate(16.0, 6.0, 16.0))) {
            double reach = 0.0;
            if (e instanceof LionEntity lion) {
                reach = lion.isCub() || !lion.isAlive() ? 0.0 : 16.0;
            } else if (e instanceof SpottedHyenaEntity hyena) {
                reach = hyena.isCub() || !hyena.isAlive() ? 0.0 : 6.0;
            } else if (e instanceof AfricanElephantEntity elephant) {
                reach = elephant.scareReach();
            } else if (e instanceof Player p && !p.isSpectator() && !p.isInvisible() && players.minds(p, tickCount)) {
                reach = p.isCrouching() ? 3.0 : 7.0;
            }
            if (reach > 0.0 && distanceTo(e) < reach * share) {
                flee(e);
                return;
            }
        }
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        boolean hit = super.hurt(source, amount);
        if (hit && !level().isClientSide && isAlive() && free() && source.getEntity() instanceof LivingEntity by && by != this) {
            flee(by);
        }
        return hit;
    }

    // --- its body -----------------------------------------------------------------------------------------------------

    @Override
    public void tick() {
        super.tick();
        Duets.Step played = duet.tick();                     // (on its hunt's spot this tick: before the placement)
        placement.afterTick();
        rider.noteMoved();
        double dx = getX() - xo, dz = getZ() - zo, moved = Math.sqrt(dx * dx + dz * dz);
        if (moved > 0.004) {
            // a start from standing takes its real first move (BUGS 486)
            stride = tickCount - movedTick > WALK_HOLD ? moved : stride + (moved - stride) * 0.5;
            movedTick = tickCount;
        }
        creptFor = stalking() && tickCount - movedTick < 3 ? creptFor + 1 : 0;
        if (level().isClientSide) {
            attention.tick(this);
            return;
        }
        if (played == Duets.Step.ON) {
            CheetahHunt.beat(this);
        } else if (played == Duets.Step.DONE && prey != null && prey.isAlive()) {
            com.antcolonies.savanna.SavannaMod.LOGGER.info("[cheetah] {} killed an impala at {}", getId(), prey.blockPosition().toShortString());
            prey.toCarcass();
            killed();
        }
        if (rider.play() != null && (hurtTime > 0 || doing() != CALM || duet.on() || prey != null)) {
            rider.cut();                                     // hurt, or a doing of its own: it stops where it is
        }
        if (led) {
            return;
        }
        watch();
        // a one-shot played out: what its clip map says it leads into (down into lying, the rest back to standing)
        byte d = doing();
        if (oneShot(d) && playedOut()) {
            setDoing(doingOf(clipMap.after(DOING_CLIPS[d])));
        }
    }

    /** Whether it is on the move (drawing only): it moved within the last {@link #WALK_HOLD} ticks. */
    public boolean walking() {
        return tickCount - movedTick <= WALK_HOLD;
    }

    /** How fast it moved lately (blocks a tick, eased). */
    public double stride() {
        return stride;
    }

    private int creptFor;

    /** For how long it has crept on without a stop (ticks; 0: it lies still, or is not creeping). */
    int creptFor() {
        return creptFor;
    }

    /** Its drawn size (its size times its model's scale): its stride's yardstick, and the duets'. */
    double drawnSize() {
        return getScale() * MODEL_SCALE;
    }

    /** The death clip is played to its end, and it lies a second more before the body goes. */
    @Override
    protected void tickDeath() {
        deathTime++;
        if (deathTime >= clips().ticks("death") + BLEND + 20 && !level().isClientSide() && !isRemoved()) {
            level().broadcastEntityEvent(this, (byte) 60);
            remove(Entity.RemovalReason.KILLED);
        }
    }

    /** Kept near a player, on its way to prey, in its hunt and at its meal; else removed far away (Minecraft's own rule past 128). */
    @Override
    public boolean removeWhenFarAway(double distanceToClosestPlayer) {
        return distanceToClosestPlayer > KEEP_NEAR * KEEP_NEAR && !hasCustomName() && !led && !searching && prey == null && meal <= 0;
    }

    /** Lying, sitting or on its prey, nothing pushes it about. */
    @Override
    public boolean isPushable() {
        return !down() && !placement.placed() && super.isPushable();
    }

    @Override
    protected void doPush(Entity other) {
        if (!placement.placed()) {
            super.doPush(other);
        }
    }

    /** Drawn while its long tail or its leap is still in sight. */
    @Override
    public net.minecraft.world.phys.AABB getBoundingBoxForCulling() {
        return getBoundingBox().inflate(1.6, 0.6, 1.6);
    }

    @Override
    public SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, MobSpawnType spawnType, @Nullable SpawnGroupData data) {
        SpawnGroupData out = super.finalizeSpawn(level, difficulty, spawnType, data);
        var follow = getAttribute(Attributes.FOLLOW_RANGE);
        if (follow != null) {
            follow.removeModifiers();                        // Minecraft's random bonus off: its reaches are rules
        }
        setCoat(level.getRandom().nextFloat() < KING_SHARE ? COAT_KING : COAT_CLASSIC);
        long now = level.getLevel().getGameTime();
        if (spawnType == MobSpawnType.NATURAL || spawnType == MobSpawnType.CHUNK_GENERATION) {
            // one the world sends is somewhere between peckish and full
            eager = false;
            hunger.set(now, Mth.lerp(level.getRandom().nextFloat(), Hunger.PECKISH_ABOVE + 0.01F, 1.0F));
        } else {
            hunger.set(now, Hunger.byHand(spawnType) ? Hunger.Mood.STARVING : Hunger.Mood.HUNGRY);
        }
        return out;
    }

    // --- spawning by itself (the spawning check list) -----------------------------------------------------------------

    /** One at a spot: Minecraft's spawner makes three groups at each spot it tries, and a cheetah lives alone (the dragonfly's rule, R20-4). */
    @Override
    public int getMaxSpawnClusterSize() {
        return 1;
    }

    /**
     * Where it may spawn by itself: on grass, coarse dirt or dirt (never mud), out of water, at the ground's top in its
     * column with nothing over it but leaves (the honey badger's rule). Its group spawns one at a time.
     */
    public static boolean canSpawn(EntityType<CheetahEntity> type, LevelAccessor level, MobSpawnType reason, BlockPos pos, RandomSource random) {
        BlockState ground = level.getBlockState(pos.below());
        if (!ground.is(BlockTags.DIRT) || ground.is(Blocks.MUD) || !level.getFluidState(pos).isEmpty()
                || level.getFluidState(pos.below()).is(FluidTags.WATER)) {
            return false;
        }
        return pos.getY() == com.antcolonies.colony.GroundTop.y(level, pos.getX(), pos.getZ());
    }

    /** The world's own rules (light, grass blocks only) do not apply: its spawn rule has said where it may be. */
    @Override
    public boolean checkSpawnRules(LevelAccessor level, MobSpawnType reason) {
        return true;
    }

    // --- saving -------------------------------------------------------------------------------------------------------

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putByte("Coat", coat());
        hunger.save(tag, level().getGameTime());
        tag.putLong("NextTry", nextTry);
        tag.putBoolean("Eager", eager);
        tag.putInt("Meal", meal);
        tag.putBoolean("Pant", panting());                   // (cut short by a save, it pants from the start)
        tag.putLong("DrankDay", drankDay);
        if (led) {
            tag.putBoolean("Led", true);
        }
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        setCoat(tag.getByte("Coat"));
        if (!hunger.load(tag) && tag.contains("HungryAt")) {
            // from before the stomach: full for three days after a kill, so as full as it had of them left
            long now = level().getGameTime();
            float left = Mth.clamp((tag.getLong("HungryAt") - now) / 72000.0F, 0.0F, 1.0F);
            hunger.set(now, Mth.lerp(left, Hunger.PECKISH_ABOVE, 1.0F));
        }
        nextTry = tag.getLong("NextTry");
        eager = !tag.contains("Eager") || tag.getBoolean("Eager");
        meal = tag.getInt("Meal");
        pantDue = tag.getBoolean("Pant");
        drankDay = tag.contains("DrankDay") ? tag.getLong("DrankDay") : -1;
        led = tag.getBoolean("Led");
    }

    /** For the in-game camera's recordings: its doing, its hunt, its duet, its block move. */
    @Override
    public void filmFacts(java.util.Map<String, Object> out) {
        out.put("doing", DOING_CLIPS[Mth.clamp(doing(), 0, DOING_CLIPS.length - 1)]);
        out.put("hunt", chasing() ? "chase" : stalking() ? "stalk" : "");
        out.put("prey", prey == null ? "" : String.format("%d at %.1f", prey.getId(), distanceTo(prey)));
        out.put("duet", duet.clip());
        out.put("move", rider.clip());
    }

    /** Whether it has a kill it has not eaten its fill of (vultures keep off it till then). */
    boolean hasMeal() {
        return meal > 0;
    }

    /** For game tests: hungry as one the world sent (never eager), from now on. */
    public void wildAndHungryForTests() {
        wildForTests(Hunger.Mood.HUNGRY);
    }

    /** For game tests: one the world sent, just come into this mood, and rested. */
    public void wildForTests(Hunger.Mood mood) {
        eager = false;
        nextTry = 0;
        restUntil = 0;
        hunger.set(level().getGameTime(), mood);
    }

    public float foodForTests() {
        return hunger.food(level().getGameTime());
    }

    public int mealForTests() {
        return meal;
    }

    public long nextTryForTests() {
        return nextTry;
    }

    /** What it is about, for tests' messages. */
    public String about() {
        return "doing " + DOING_CLIPS[Mth.clamp(doing(), 0, DOING_CLIPS.length - 1)] + " for " + doingFor() + (stalking() ? ", stalking" : "")
                + (chasing() ? ", chasing" : "") + ", prey " + (prey == null ? "-" : String.format("%.1f off", distanceTo(prey)))
                + ", fright " + (frightened() ? fright.getName().getString() : "-") + ", meal " + meal + ", " + hunger.about(level().getGameTime()) + ", hunts " + hungry()
                + ", duet " + duet.clip() + ", at " + blockPosition() + ", day " + dayTime();
    }

    // --- sounds (vanilla ones as stand-ins, my picks: a cheetah chirps and purrs, it does not roar) --------------------

    @Override
    protected SoundEvent getAmbientSound() {
        return prey == null && random.nextInt(4) == 0 ? SoundEvents.CAT_STRAY_AMBIENT : null;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.CAT_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.CAT_DEATH;
    }

    @Override
    protected float getSoundVolume() {
        return 0.6F;
    }

    @Override
    public float getVoicePitch() {
        return 0.75F + (random.nextFloat() - 0.5F) * 0.1F;
    }

    @Override
    protected void playStepSound(BlockPos pos, BlockState state) {
        playSound(SoundEvents.WOLF_STEP, stalking() ? 0.02F : 0.1F, 0.9F);
    }

    // --- clips --------------------------------------------------------------------------------------------------------

    /** Its clips as its clip file says them (each one's length and whether it loops). */
    static Clips clips() {
        return Clips.of(CheetahEntity.class, com.antcolonies.savanna.SavannaMod.MODID, "cheetah");
    }

    /** Clips named by the film camera ({@code film:<clip>}, played looped), and its duets' and block moves' clips. */
    private static final java.util.Map<String, RawAnimation> FILM_CLIPS = new java.util.concurrent.ConcurrentHashMap<>();
    private static final java.util.Map<String, RawAnimation> MOVE_CLIPS = new java.util.concurrent.ConcurrentHashMap<>();
    private static final RawAnimation IDLE = RawAnimation.begin().thenLoop("idle");
    private static final RawAnimation DEATH = RawAnimation.begin().thenPlayAndHold("death");

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new SteadyController<>(this, "body", BLEND, this::animate).clock((c, clip, tick) -> {
            double at = c.duet.clock(clip, tick);          // a duet's clip at the duet's moment, a move's at the move's
            return at >= 0.0 ? at : c.rider.clock(clip, tick);
        }));
    }

    /** How fast its looping clips play: 0.92 to 1.08 of their speed, fixed for each cheetah. */
    public double loopRate() {
        long bits = getUUID().getLeastSignificantBits() ^ getUUID().getMostSignificantBits();
        return 0.92 + 0.16 * (Math.floorMod(bits, 1000L) / 999.0);
    }

    private PlayState animate(AnimationState<CheetahEntity> state) {
        AnimationController<CheetahEntity> player = state.getController();
        player.setAnimationSpeed(1.0);
        Component film = getCustomName();
        if (film != null && film.getString().startsWith("film:")) {
            return state.setAndContinue(FILM_CLIPS.computeIfAbsent(film.getString().substring(5), c -> RawAnimation.begin().thenLoop(c)));
        }
        if (isDeadOrDying()) {
            return state.setAndContinue(DEATH);
        }
        String hunt = duet.clip();
        if (hunt != null) {
            return state.setAndContinue(MOVE_CLIPS.computeIfAbsent(hunt, n -> RawAnimation.begin().thenPlayAndHold(n)));
        }
        BlockMoves.Play move = rider.play();
        if (move != null) {
            if (move.turning(level().getGameTime())) {
                // turning square to the step on the spot first: its walk at half its pace, its paws stepping round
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
        double s = Gaits.perSize(stride, drawnSize());
        if (stalking()) {
            // low in the grass; an impala's head up: it freezes in mid step
            Gaits.Gait creep = gaits.of("stalk");
            player.setAnimationSpeed(walking() ? creep.rate(s) : 0.0);
            return state.setAndContinue(creep.loop());
        }
        if (walking()) {
            // its gait by how fast it goes, each clip's pace following its stride so its paws never slide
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
