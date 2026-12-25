package com.antcolonies.savanna.animal;

import java.util.Comparator;
import java.util.List;
import java.util.UUID;

import javax.annotation.Nullable;

import com.antcolonies.animal.AnimalLife;
import com.antcolonies.animal.Attention;
import com.antcolonies.animal.HasLife;
import com.antcolonies.animal.LifeStage;
import com.antcolonies.animal.RoomToBreed;
import com.antcolonies.animal.Sex;
import com.antcolonies.animal.TrueFloors;
import com.antcolonies.colony.Colony;
import com.antcolonies.entity.body.BlockMoves;
import com.antcolonies.entity.body.BodyPlans;
import com.antcolonies.entity.body.ClipMap;
import com.antcolonies.entity.body.Clips;
import com.antcolonies.entity.body.GaitShift;
import com.antcolonies.entity.body.Gaits;
import com.antcolonies.entity.body.MoveRider;
import com.antcolonies.entity.body.SteadyController;
import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.block.AcaciaLeavesBlock;
import com.antcolonies.savanna.block.TreeLeavesBlock;
import com.antcolonies.savanna.registry.SavannaEntities;
import com.antcolonies.savanna.registry.SavannaSounds;
import com.antcolonies.savanna.registry.SavannaTags;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.EntityCollisionContext;

import org.joml.Vector3f;

import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.AnimationState;
import software.bernie.geckolib.animation.PlayState;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

/**
 * The African savanna elephant (2026-12-21, {@code docs/plans/african-elephant.md}; Neon's bull, cow, calf and old tusker on
 * one rig, 20 clips each for grown and calf, {@code docs/handoff/african_elephant.md}). Animals are fun first: every number
 * my pick.
 * <p>
 * A herd is the elephants with one home ({@link HomeGroup}), led by its matriarch ({@link #leader}); she alone chooses where
 * it goes and what it does there ({@link #lead}), the others read it from her. A bull of the herd keeps some way off; a bull
 * alone has a home of his own. New land lays them ({@code worldgen/ElephantHerds}) and they stay for good. Their day and
 * their temper: {@link AfricanElephantGoals}.
 */
public class AfricanElephantEntity extends PathfinderMob implements GeoEntity, HasLife, com.antcolonies.debug.FilmFacts {
    /** What it is doing (synced). Calm is standing, or on the move. */
    public static final byte CALM = 0, REST_DOWN = 1, REST = 2, REST_UP = 3, FEED = 4, BROWSE = 5, DRINK = 6, DUST = 7,
            EAR_FAN = 8, ALERT = 9, TRUMPET = 10, FLARE = 11, GORE = 12, SHOVE = 13, SHOWER = 14;
    /** Each doing's clip, by its number (calm: standing, {@code idle}). */
    static final String[] DOING_CLIPS = {"idle", "rest_down", "rest", "rest_up", "feed_ground", "browse_high", "drink", "dust_bath",
            "ear_fan", "mood_alert", "trumpet", "threat_flare", "tusk_gore", "tree_shove", "shower",
            // 15 to 19: the family ("idle": a number not used yet)
            "idle", "idle", "idle", "idle", "idle",
            // 20 to 24: the calf and the mud
            "trunk_puzzle", "kneel_drink", "mud_bath", "idle", "idle",
            // 25 to 29: you and food
            "take_fruit", "pick_fruit", "sniff", "flinch", "pat"};
    /**
     * The calf and the mud (20 to 24, {@code tools/elephant_scenes_calf_mud.py}): a calf puzzled by its own trunk; it kneels and
     * drinks with its mouth; a grown one throws mud over itself.
     */
    public static final byte PUZZLE = 20, KNEEL = 21, MUD_BATH = 22;
    /** Their beats: the calf stands on its trunk and comes free, goes into the water and swallows; the forefoot's kicks, the scoops, the throws, the mud landing. */
    private static final int STEP_AT = 111, FREE_AT = 152;
    private static final List<Integer> GULPS_AT = List.of(103, 115, 154, 164), KICKS_AT = List.of(21, 36), SCOOPS_AT = List.of(60, 117),
            THROWS_AT = List.of(85, 143), LANDS_AT = List.of(94, 99, 105, 152, 157, 163);
    /** You and food (25 to 29, {@code tools/elephant_scenes_food.py}): fruit taken from a hand; it closes on it, it is in its mouth, it chews. */
    public static final byte TAKE_FRUIT = 25;
    static final int TAKE_AT = 68, EAT_AT = 108, CHEW_AT = 120, CHEWED = 156;
    /** Fruit picked off a tree: its tip closes on it, it snaps off, it is in its mouth, it chews. */
    public static final byte PICK_FRUIT = 26;
    /** It smells a player who stands still: from its first sniff to the end of the huff, each sniff, the huff. */
    public static final byte SNIFF = 27;
    static final int SNIFFS_FROM = 59, HUFF_AT = 140;
    /** That player jumps: a fright, it walks back, shakes its head, sighs, asks. They crouch: it pats them on the head, three times. */
    public static final byte FLINCH = 28, PAT = 29;
    static final int SNORT_AT = -4, SHAKE_AT = 48, BREATH_AT = 68, ASK_AT = 89, HUM_AT = 30, PAT_AT = 42, PATS_APART = 14, GLAD_AT = 99;
    static final int CLOSE_AT = 67, SNAP_AT = 80, PICK_EAT_AT = 122, PICK_CHEW_AT = 133, PICK_CHEWED = 187;
    /** The clips' beats (clip ticks, Neon's card): the grass is plucked, the call, the dust thrown, the stomp, the tusks' hit, the push. */
    static final int PLUCK_AT = 28, CALL_AT = 6, DUST_AT = 34, STOMP_AT = 14, GORE_AT = 12, PUSH_AT = 16, FAN_AT = 2, SIGH_AT = 24;
    /** Drinking and showering ({@code tools/water_spray.py}): the water sucked up, blown into its mouth and swallowed; blown over its back, twice. */
    static final int SUCK_AT = 31, SQUIRT_AT = 85, GULP_AT = 115, BLOW_AT = 88, BLOW_AGAIN_AT = 112;

    /**
     * Its looks: each model, the share of a grown one's size the model is made at (the calf's 0.47), its box and eye height at
     * the model's own size, its health, and how far ahead of its middle its trunk's tip comes down (blocks). The boxes are
     * Neon's, a bull's 0.3 narrower: under 3 blocks at his largest, so his routes need a gap of 3 blocks, not 4.
     */
    public enum Look {
        BULL("african_elephant", 1.0F, 2.9F, 4.6F, 3.8F, 120.0, 4.2),
        COW("african_elephant_cow", 1.0F, 2.8F, 4.1F, 3.4F, 100.0, 3.6),
        TUSKER("african_elephant_tusker", 1.0F, 2.9F, 4.7F, 3.9F, 150.0, 4.3),
        CALF("african_elephant_calf", 0.47F, 1.5F, 2.0F, 1.6F, 30.0, 1.8);

        public final String model;
        public final float share, width, height, eyeHeight;
        public final double maxHealth, trunk;

        Look(String model, float share, float width, float height, float eyeHeight, double maxHealth, double trunk) {
            this.model = model;
            this.share = share;
            this.width = width;
            this.height = height;
            this.eyeHeight = eyeHeight;
            this.maxHealth = maxHealth;
            this.trunk = trunk;
        }

        public static Look byIndex(int i) {
            return values()[Mth.clamp(i, 0, values().length - 1)];
        }

        /** The grown ones' suite of clips, or the calf's own. */
        public String suite() {
            return this == CALF ? "african_elephant_calf" : "african_elephant";
        }
    }

    /** The clips' blend (ticks), read by {@code tools/clip_check.py} (its plan's {@code checks.blend}). */
    public static final int BLEND = 8;
    /** Its paces on level land (blocks a second): walking, hurrying to the ring, and charging. A sprinting player runs 5.6. */
    public static final double WALK_PACE = 1.3, HURRY_PACE = 2.9, CHARGE_PACE = 5.0;
    /** It moved within this many ticks: it is drawn on the move. */
    static final int WALK_HOLD = 3;
    /** It turns at most this much a tick (degrees) on the move, and on the spot to face something. */
    static final float MAX_TURN = 10.0F, FACE_TURN = 4.0F;
    /** One bull in this many grows into an old tusker. */
    public static final int TUSKER_ONE_IN = 10;

    /** Mates are looked for this far off (blocks). */
    static final double HERD_REACH = 64.0;
    /** The day (the day clock, 0 is 6:00): to the water from 10:00, the midday shade 11:30 to 14:30, asleep 20:00 to 4:00. */
    static final int DRINK_FROM = 4000, NOON_FROM = 5500, NOON_TO = 8500, NIGHT_FROM = 14000, NIGHT_TO = 22000;
    /** The herd feeds this long at a place (ticks, and up to this much more), within this many blocks of its home. */
    static final int FEED_TICKS = 1200, FEED_SPREAD = 1200;
    static final double ROAM = 56.0;
    /** Water is looked for this far round (blocks), and the herd stays at it this long at most (ticks, the walk there included). */
    static final int WATER_REACH = 72, WATER_TICKS = 5000, WATER_STAY = 1500;

    /** A cow carries this long (ticks: 4 days), looks for a bull this often, and needs him this near (blocks). */
    public static final int GESTATION = 96000, BREED_LOOK = 200;
    static final double BULL_NEAR = 40.0;

    /** A grown bull pushes a small tree over at most this often (ticks of the day clock: 8 days). */
    public static final long PUSH_EVERY = 192000L;

    private static final EntityDataAccessor<Byte> DATA_LIFE = AnimalLife.dataFor(AfricanElephantEntity.class);
    private static final EntityDataAccessor<Byte> DATA_DOING = SynchedEntityData.defineId(AfricanElephantEntity.class, EntityDataSerializers.BYTE);
    /** Counted up at every doing started, so the same one-shot started again plays from its start. */
    private static final EntityDataAccessor<Integer> DATA_DOING_ID = SynchedEntityData.defineId(AfricanElephantEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> DATA_TUSKER = SynchedEntityData.defineId(AfricanElephantEntity.class, EntityDataSerializers.BOOLEAN);
    /** What its trunk is after: an entity's id (-1: none), and a place in the world ({@code client/trunk/TrunkMarks}). */
    private static final EntityDataAccessor<Integer> DATA_AIM = SynchedEntityData.defineId(AfricanElephantEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Vector3f> DATA_AIM_POINT = SynchedEntityData.defineId(AfricanElephantEntity.class, EntityDataSerializers.VECTOR3);
    /** What its trunk's tip holds (drawn there, {@code client/AfricanElephantRenderer}). */
    private static final EntityDataAccessor<ItemStack> DATA_CARRIED = SynchedEntityData.defineId(AfricanElephantEntity.class, EntityDataSerializers.ITEM_STACK);
    private static final EntityDataAccessor<CompoundTag> DATA_MOVE = SynchedEntityData.defineId(AfricanElephantEntity.class, EntityDataSerializers.COMPOUND_TAG);

    /** Its block moves (Neon's slow step up and down, four feet one after another), the grown one's and the calf's. */
    public static final BlockMoves MOVES = BlockMoves.of(AfricanElephantEntity.class, SavannaMod.MODID, "african_elephant"),
            CALF_MOVES = BlockMoves.of(AfricanElephantEntity.class, SavannaMod.MODID, "african_elephant_calf");
    /** Who leads: a grown cow before a bull before a young one, then the lower id, so every member picks the same one. */
    private static final Comparator<AfricanElephantEntity> LEADS = Comparator.comparing((AfricanElephantEntity e) -> !e.cow())
            .thenComparing(e -> !e.grown()).thenComparing(AfricanElephantEntity::isCalf).thenComparing(Entity::getUUID);

    /** What the herd does at its place, as its leader has it. */
    enum Does {
        FEED, WATER, SHADE, SLEEP
    }

    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    private final AnimalLife life;
    private final Gaits gaits = BodyPlans.gaitsOf("african_elephant"), calfGaits = BodyPlans.gaitsOf("african_elephant_calf");
    final ClipMap clipMap = BodyPlans.clipMapOf("african_elephant");
    private final GaitShift gaitShift = new GaitShift();
    /** Rides one up and down a block at a walk where its whole body has room; elsewhere, or at another size, it takes Minecraft's own step. */
    private final MoveRider rider = new MoveRider(this, new MoveRider.Setup(MOVES, DATA_MOVE)
            .edge(MoveRider.Edge.UP, "up").edge(MoveRider.Edge.DOWN, "down").feetOut(14.0).body(3.5, 2.4, 4.6).smallest(0.94));
    private final MoveRider calfRider = new MoveRider(this, new MoveRider.Setup(CALF_MOVES, DATA_MOVE)
            .edge(MoveRider.Edge.UP, "up").edge(MoveRider.Edge.DOWN, "down").modelScale(1.0 / Look.CALF.share).feetOut(6.0)
            .body(1.6 * Look.CALF.share, 1.0 * Look.CALF.share, 2.1 * Look.CALF.share).smallest(0.4));

    private int doingSince;
    private int movedTick = -100;
    /** When it was last in water too deep to wade (server side). */
    int deepAt = -100;
    private double stride;
    private int shownDoingId = -1;

    /** Its herd's home (saved): where new land laid it, or where it first stood. */
    @Nullable
    private BlockPos home;
    @Nullable
    private UUID mother;
    private List<AfricanElephantEntity> herd = List.of();
    @Nullable
    private AfricanElephantEntity leader;
    private int herdCheck;

    /** As the leader: what the herd does, where, the place's number (a new one sends them all off), and since and until when. */
    Does does = Does.FEED;
    @Nullable
    BlockPos place;
    int placeNumber;
    private int doesSince, feedUntil;
    /** The water the herd knows (saved), when it last looked for some, and the day it last drank (saved). */
    @Nullable
    private BlockPos water;
    private int waterLook = -100000;
    private long waterDay = Long.MIN_VALUE;

    /** What has it on its guard, till when, whether it is near enough for the ring and a defender, and since when. */
    @Nullable
    LivingEntity alarm;
    int alarmUntil, alarmSince;
    boolean alarmHigh;
    /** Where the calves stand while the cows stand round them (null: no calves). */
    @Nullable
    Vec3 ringAt;
    /** The mud it goes to or bathes at, so that no other of its herd picks the same (server side). */
    @Nullable
    BlockPos bathes;
    /** Whether it is the one that faces the threat for the herd, and whether it runs at it now. */
    boolean defending, charging;
    /** Whoever hurt it or its calf, till when it goes for them. */
    @Nullable
    LivingEntity revengeOn;
    int revengeUntil;
    /** Whom it has looked at long enough: minded again only this much later, or once 3 blocks nearer than this. */
    private int letBeId = -1, letBeUntil;
    private double letBeAt;
    final WarnMemory warned = new WarnMemory(600);
    /** Whoever hurt it or one of its herd: no fruit from them for so long (a mere warning is made up for with fruit). */
    private final WarnMemory hurtBy = new WarnMemory(600);
    /** The player its herd last made room for, and when: whoever comes after them then is warned, not made room for again. */
    @Nullable
    private UUID roomFor;
    private int roomAt;
    /** Where the player it looks at was at its last look, and when that was. */
    @Nullable
    private Vec3 seenAt;
    @Nullable
    private UUID seenWho;
    private int seenTick;
    private final Wariness players = new Wariness();

    /** A cow's calf on the way: ticks left, 0 due, -1 none. */
    private int carrying = -1;
    /** When it may push over its next tree (the day clock, saved; not chosen yet: the lowest). */
    private long pushFrom = Long.MIN_VALUE;
    /** Led by a game test ("Led:1b"): its own goals are off, so only where it is sent moves it. */
    public boolean led;
    /** Led, the doing it does over and over ("Led:1b,Doing:6b" drinks, 14b showers): to look at one, in the game or a film. */
    private byte ledDoes;

    /** Where its eyes go (drawn only, {@code client/AfricanElephantModel}). */
    public final Attention attention = new Attention(20.0, AfricanElephantEntity::catchesEye);

    public AfricanElephantEntity(EntityType<? extends AfricanElephantEntity> type, Level level) {
        super(type, level);
        life = new AnimalLife(this, DATA_LIFE);
        moveControl = new HeavyTurn(this, MAX_TURN, new RunUp(this, 1.4, () -> 2.5, 4.0,
                () -> doing() == CALM));   // (picks: tonnes of it, it gathers speed over some 1.5 s)
        refreshDimensions();
    }

    public static AttributeSupplier.Builder createAttributes() {
        return PathfinderMob.createMobAttributes().add(Attributes.MAX_HEALTH, 120.0).add(Attributes.MOVEMENT_SPEED, 0.25)
                .add(Attributes.STEP_HEIGHT, 1.1).add(Attributes.ATTACK_DAMAGE, 12.0).add(Attributes.ATTACK_KNOCKBACK, 2.0)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1.0).add(Attributes.FOLLOW_RANGE, 40.0);
    }

    /** True floors (BUGS 567), and the savanna trees' leaves read as open: it walks through a crown's edge, brushing the leaves aside. */
    @Override
    protected PathNavigation createNavigation(Level level) {
        return TrueFloors.ground(this, level, AfricanElephantEntity::brushesThrough);
    }

    /** Our own trees' leaves (never the wood of a limb, nor Minecraft's leaves, which a player builds with). */
    public static boolean brushesThrough(BlockState s) {
        return s.getBlock() instanceof AcaciaLeavesBlock || s.getBlock() instanceof TreeLeavesBlock;
    }

    /** Whether it is an elephant asking what it bumps into: the savanna trees' leaves are nothing to one. */
    public static boolean asks(CollisionContext context) {
        return context instanceof EntityCollisionContext c && c.getEntity() instanceof AfricanElephantEntity;
    }

    @Override
    protected void registerGoals() {
        AfricanElephantGoals.register(this, goalSelector);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        AnimalLife.define(builder, DATA_LIFE);
        builder.define(DATA_DOING, CALM);
        builder.define(DATA_DOING_ID, 0);
        builder.define(DATA_TUSKER, false);
        builder.define(DATA_CARRIED, ItemStack.EMPTY);
        builder.define(DATA_AIM, -1);
        builder.define(DATA_AIM_POINT, new Vector3f());
        MoveRider.define(builder, DATA_MOVE);
    }

    // --- its life and look --------------------------------------------------------------------------------------------

    @Override
    public AnimalLife life() {
        return life;
    }

    /** A calf while young; then a cow, or a bull (a teen is a small one), and one grown bull in ten an old tusker. */
    public Look look() {
        if (life == null) {
            return Look.BULL;                                // (asked while it is still being made)
        }
        if (life.isYoung()) {
            return Look.CALF;
        }
        return !life.isMale() ? Look.COW : tusker() && grown() ? Look.TUSKER : Look.BULL;
    }

    public boolean isCalf() {
        return life.isYoung();
    }

    public boolean grown() {
        return life.stage().grown();
    }

    /** A grown cow. */
    public boolean cow() {
        return grown() && !life.isMale();
    }

    public boolean tusker() {
        return entityData.get(DATA_TUSKER);
    }

    public void setTusker(boolean tusker) {
        entityData.set(DATA_TUSKER, tusker);
        grew();
    }

    /** Makes it a grown bull or cow, or a calf (laying a herd, a birth, tests). */
    public void become(boolean calf, @Nullable Sex sex, RandomSource dice) {
        life.setUp(calf, sex, dice);
        entityData.set(DATA_TUSKER, life.isMale() && dice.nextInt(TUSKER_ONE_IN) == 0);
        grew();
        setHealth(getMaxHealth());
    }

    @Override
    public void grew() {
        var hp = getAttribute(Attributes.MAX_HEALTH);
        double max = look().maxHealth * (life.stage() == LifeStage.TEEN ? 0.6 : 1.0);
        if (hp != null && hp.getBaseValue() != max) {
            boolean whole = getHealth() >= getMaxHealth();
            hp.setBaseValue(max);
            setHealth(whole ? (float) max : Math.min(getHealth(), (float) max));
        }
        refreshDimensions();
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (DATA_LIFE.equals(key) || DATA_TUSKER.equals(key)) {
            refreshDimensions();
        }
    }

    @Override
    protected EntityDimensions getDefaultDimensions(Pose pose) {
        Look l = look();
        return EntityDimensions.scalable(l.width / l.share, l.height / l.share).withEyeHeight(l.eyeHeight / l.share);   // (times its life's size)
    }

    /** The size its model is drawn at (1: as Neon made it). */
    public float drawnSize() {
        return getScale() / look().share;
    }

    // --- its herd -----------------------------------------------------------------------------------------------------

    @Nullable
    public BlockPos home() {
        return home;
    }

    public void setHome(BlockPos home) {
        this.home = home.immutable();
    }

    /** One with no home yet (from an egg, a summon) joins the nearest herd within 24 blocks, else its home is where it stands. */
    private void findHome() {
        AfricanElephantEntity near = HomeGroup.nearestWithHome(this, AfricanElephantEntity.class, 24.0, e -> e.home);
        setHome(near != null ? near.home : blockPosition());
    }

    /** The others of its herd, nearest first (looked for again every two seconds). Server side. */
    public List<AfricanElephantEntity> herd() {
        if (tickCount >= herdCheck || leader != null && !leader.isAlive()) {
            herdCheck = tickCount + 40;
            herd = HomeGroup.find(this, AfricanElephantEntity.class, home, e -> e.home, HERD_REACH);
            leader = this;
            for (AfricanElephantEntity o : herd) {
                if (LEADS.compare(o, leader) < 0) {
                    leader = o;
                }
            }
        }
        return herd;
    }

    /** The matriarch (itself, if it leads or is alone). */
    public AfricanElephantEntity leader() {
        herd();
        return leader == null ? this : leader;
    }

    /** Its place in the herd's order, the leader 0. */
    int rank() {
        return HomeGroup.rank(this, herd(), LEADS);
    }

    /** Whom a calf keeps by: its mother, else the matriarch. */
    AfricanElephantEntity guardian() {
        return mother != null && level() instanceof ServerLevel l && l.getEntity(mother) instanceof AfricanElephantEntity m && m.isAlive()
                && distanceTo(m) < HERD_REACH ? m : leader();
    }

    /** Makes it this cow's calf. */
    public void bornOf(AfricanElephantEntity cow) {
        mother = cow.getUUID();
    }

    /** Whether a calf of its herd is with it. */
    boolean withCalves() {
        return isCalf() || herd().stream().anyMatch(e -> e.isAlive() && e.isCalf());
    }

    /** The day clock where it is (0 is 6:00, 24,000 a day, counting on over the days). */
    long clock() {
        return Colony.dayTimeAt(level(), blockPosition());
    }

    long day() {
        return Math.floorDiv(clock(), 24000L);
    }

    /** What the hour asks for (the water only once a day, and only while there is some). */
    private Does hourAsks() {
        long t = Math.floorMod(clock(), 24000L);
        if (t >= NIGHT_FROM && t < NIGHT_TO) {
            return Does.SLEEP;
        }
        if (t >= DRINK_FROM && t < NIGHT_FROM - 1500 && waterDay != day()) {
            return Does.WATER;
        }
        return t >= NOON_FROM && t < NOON_TO ? Does.SHADE : Does.FEED;
    }

    /**
     * The leader's choosing, once a second: when the hour asks for something else, or the feeding here is done, the herd's next
     * place: a feeding place within {@link #ROAM} of its home (one with trees rather than one without), the water, shade
     * within 24 blocks, or where it stands for the night.
     */
    private void lead() {
        if ((tickCount + getId()) % 20 != 0 || alarm != null || leader() != this) {
            return;
        }
        Does now = hourAsks();
        if (now == Does.WATER && !knowsWater()) {
            waterDay = day();                                // no water it knows of: tomorrow again
            return;
        }
        if (now == does && place != null) {
            if (does == Does.WATER) {
                if (drinkFrom == 0 && HomeGroup.flat(position(), place) < 8.0) {
                    drinkFrom = tickCount;
                }
                if (drinkFrom != 0 ? tickCount - drinkFrom > WATER_STAY : tickCount - doesSince > WATER_TICKS) {
                    waterDay = day();                        // drunk, or it cannot get there today
                }
                return;
            }
            if (does != Does.FEED || tickCount < feedUntil) {
                return;
            }
        }
        does = now;
        makesRoom = false;
        doesSince = tickCount;
        drinkFrom = 0;
        BlockPos next = switch (now) {
            case WATER -> water;
            case SHADE -> {
                BlockPos shade = WarthogGoals.shade(level(), blockPosition(), 24);
                yield shade == null || deepBetween(shade) ? null : shade;
            }
            case SLEEP -> null;
            case FEED -> nextFeeding();
        };
        if (now == Does.FEED) {
            feedUntil = tickCount + FEED_TICKS + random.nextInt(FEED_SPREAD);
        }
        place = next != null ? next : blockPosition();
        placeNumber++;
    }

    /** Since when it has been at the water. */
    private int drinkFrom;

    /** The next feeding place: of eight at random round its home, on dry grass 10 to 60 blocks off, the one with the most trees near. */
    @Nullable
    private BlockPos nextFeeding() {
        BlockPos best = null;
        double bestWorth = -1.0;
        var forest = level() instanceof ServerLevel l ? com.antcolonies.savanna.tree.Forest.get(l) : null;
        for (int i = 0; i < 8; i++) {
            Vec3 at = HomeGroup.dicePoint(home, random.nextLong(), 1L, 0.0, ROAM);
            BlockPos stand = Grazing.grassStand(level(), Mth.floor(at.x), Mth.floor(at.z), getBlockY(), 14);
            double far = stand == null ? 0.0 : HomeGroup.flat(position(), stand);
            if (stand == null || far < 10.0 || far > 60.0 || deepBetween(stand)) {
                continue;
            }
            double worth = random.nextDouble() * 2.0 + (forest == null ? 0 : Math.min(3, forest.near(stand, 10).size()));
            if (worth > bestWorth) {
                bestWorth = worth;
                best = stand;
            }
        }
        return best;
    }

    /** Whether water too deep to wade lies on the straight way there: the herd keeps to its own side of a river. */
    private boolean deepBetween(BlockPos to) {
        double dx = to.getX() + 0.5 - getX(), dz = to.getZ() + 0.5 - getZ(), far = Math.hypot(dx, dz);
        for (double d = 2.0; d < far; d += 2.0) {
            BlockPos column = BlockPos.containing(getX() + dx / far * d, getY(), getZ() + dz / far * d);
            if (com.antcolonies.colony.LandReady.at(level(), column)) {
                BlockPos top = com.antcolonies.colony.GroundTop.cell(level(), column).below();
                if (level().getFluidState(top).is(FluidTags.WATER) && level().getFluidState(top.below()).is(FluidTags.WATER)) {
                    return true;
                }
            }
        }
        return false;
    }

    /**
     * Whether it knows of water: the one it drank at last, or one found now (at most once in half a day): every fourth column
     * within {@link #WATER_REACH} read for its top block, the nearest wet one with a bank.
     */
    private boolean knowsWater() {
        if (water != null && (!com.antcolonies.colony.LandReady.at(level(), water) || WarthogGoals.bank(level(), water, 5) != null)) {
            return true;
        }
        water = null;
        if (tickCount - waterLook < 12000) {
            return false;
        }
        waterLook = tickCount;
        BlockPos at = blockPosition();
        List<BlockPos> wet = new java.util.ArrayList<>();
        for (int dx = -WATER_REACH; dx <= WATER_REACH; dx += 4) {
            for (int dz = -WATER_REACH; dz <= WATER_REACH; dz += 4) {
                BlockPos column = at.offset(dx, 0, dz);
                if (com.antcolonies.colony.LandReady.at(level(), column)) {
                    BlockPos cell = com.antcolonies.colony.GroundTop.cell(level(), column);
                    if (Math.abs(cell.getY() - at.getY()) < 20 && level().getFluidState(cell.below()).is(FluidTags.WATER)) {
                        wet.add(cell);
                    }
                }
            }
        }
        wet.sort(Comparator.comparingDouble(at::distSqr));
        for (BlockPos w : wet.subList(0, Math.min(6, wet.size()))) {
            BlockPos[] bank = WarthogGoals.bank(level(), w, 6);
            if (bank != null && !deepBetween(bank[0])) {
                water = bank[0];
                return true;
            }
        }
        return false;
    }

    // --- what it does -------------------------------------------------------------------------------------------------

    boolean free() {
        return !led && home != null;
    }

    public byte doing() {
        return entityData.get(DATA_DOING);
    }

    /** Counts its doings, so each is known from the one before (drawing only). */
    public int doingId() {
        return entityData.get(DATA_DOING_ID);
    }

    /** What its trunk scene is to reach for (server side): this one's mouth, back, hand..., whichever mark the scene names. */
    public void aimAt(Entity at) {
        entityData.set(DATA_AIM, at.getId());
    }

    /** What its trunk scene is to reach for (server side): this place in the world, the scene's mark {@code point}. */
    public void aimAt(Vec3 at) {
        entityData.set(DATA_AIM_POINT, at.toVector3f());
    }

    public void aimAtNothing() {
        entityData.set(DATA_AIM, -1);
    }

    /** Whom its trunk is after, or null (both sides). */
    @Nullable
    public Entity aimedAt() {
        int id = entityData.get(DATA_AIM);
        return id < 0 ? null : level().getEntity(id);
    }

    public Vec3 aimedPoint() {
        return new Vec3(entityData.get(DATA_AIM_POINT));
    }

    /** The trunk scene laid over what it does now ({@code trunk/african_elephant.json}, named as its clip), or null: its clip's own trunk. */
    @Nullable
    public String trunkScene() {
        byte d = doing();
        return d == DRINK || d >= SHOWER ? DOING_CLIPS[d] : null;
    }

    /** Starts a doing and its clip; the one it is on already goes on, unless it is a one-shot that has played out (it plays again). */
    public void setDoing(byte doing) {
        byte now = doing();
        if (doing == now && !(oneShot(now) && playedOut())) {
            return;
        }
        doingSince = tickCount;
        entityData.set(DATA_DOING, doing);
        entityData.set(DATA_DOING_ID, entityData.get(DATA_DOING_ID) + 1);
    }

    /** How far into its doing's clip it is (clip ticks; below 0 while the clip is still being eased into). */
    int clipTick() {
        return tickCount - doingSince - BLEND;
    }

    boolean oneShot(byte doing) {
        return doing > CALM && doing < DOING_CLIPS.length && !clips().loops(DOING_CLIPS[doing]);
    }

    boolean playedOut() {
        byte d = doing();
        return oneShot(d) && clipTick() >= clips().ticks(DOING_CLIPS[d]);
    }

    /** Whether it is of the age for a doing: a calf's own scenes, a grown one's mud. */
    private boolean ofAge(byte doing) {
        return doing == PUZZLE || doing == KNEEL ? isCalf() : doing != MUD_BATH || !isCalf();
    }

    /** Startled, it drops a long scene of its own at once. */
    private void breakOff() {
        byte d = doing();
        if (d == PUZZLE || d == KNEEL || d == MUD_BATH) {
            setDoing(CALM);
        }
    }

    /** The mud its trunk comes down on, or stands in (both sides); null: none. */
    @Nullable
    private BlockState mudHere() {
        Vec3 tip = trunkTip();
        for (BlockPos at : new BlockPos[] {BlockPos.containing(tip.x, getY() - 0.3, tip.z), BlockPos.containing(getX(), getY() - 0.3, getZ())}) {
            BlockState s = level().getBlockState(at);
            if (AfricanElephantGoals.mud(s)) {
                return s;
            }
        }
        return null;
    }

    /** The soil colour of the mud it throws ({@link com.antcolonies.coat.MudCoat}'s tone): this mud's own, and olive for Minecraft's. */
    public int mudTone() {
        BlockState mud = mudHere();
        return mud != null && mud.getBlock() instanceof com.antcolonies.savanna.block.SavannaMudBlock
                ? mud.getValue(com.antcolonies.savanna.block.SavannaMudBlock.TONE).ordinal() : 0;
    }

    /** Whether a one-shot still plays. */
    boolean busy() {
        return oneShot(doing()) && !playedOut();
    }

    private static byte doingOf(String clip) {
        return (byte) Math.max(CALM, List.of(DOING_CLIPS).indexOf(clip));
    }

    /** Asks for a doing: its clip map walks the way there (up first, or down, then the clip). True once on it. */
    boolean want(byte doing) {
        setDoing(doingOf(clipMap.toward(DOING_CLIPS[doing()], playedOut(), DOING_CLIPS[doing])));
        return doing() == doing;
    }

    /** Asks to be on its feet to move off: up from lying first, a standing clip stopped. True once it may. */
    boolean onFeet() {
        String way = clipMap.way(DOING_CLIPS[doing()], playedOut(), ClipMap.STANDING);
        setDoing(way == null ? CALM : doingOf(way));
        return way == null;
    }

    /** Whether it lies (or is on its way down or up). */
    public boolean down() {
        byte d = doing();
        return d >= REST_DOWN && d <= REST_UP;
    }

    /** The speed setting that moves it this many blocks a second on level land (the honey badger's sum). */
    double speedFor(double blocksPerSecond) {
        return Math.sqrt(blocksPerSecond / 20.0 * 0.454) / getAttributeValue(Attributes.MOVEMENT_SPEED);
    }

    /** Where its trunk's tip comes down ahead of it. */
    Vec3 trunkTip() {
        double r = yBodyRot * Mth.DEG_TO_RAD, ahead = look().trunk * drawnSize();
        return position().add(-Math.sin(r) * ahead, 0.0, Math.cos(r) * ahead);
    }

    /** Whether he feels like pushing a tree over: a grown bull, feeding by day in peace, his last one 8 days ago. */
    boolean wantsToPush() {
        if (!grown() || !life.isMale() || alarm != null || down() || hourAsks() != Does.FEED) {
            return false;
        }
        if (pushFrom == Long.MIN_VALUE) {
            pushFrom = clock() + (long) (random.nextDouble() * PUSH_EVERY);
        }
        return clock() >= pushFrom && level().getGameRules().getBoolean(net.minecraft.world.level.GameRules.RULE_MOBGRIEFING);
    }

    /** His next tree so much later (ticks). */
    public void pushNext(long later) {
        pushFrom = clock() + later;
    }

    // --- danger -------------------------------------------------------------------------------------------------------

    private static double catchesEye(Entity seen, double distance, boolean moving) {
        if (seen instanceof Player p) {
            return Attention.playerInReach(p, distance, 16.0, 8.0) && !p.isSpectator() ? 0.6 : 0;
        }
        if (seen instanceof LionEntity) {
            return 0.5;
        }
        return moving && distance < 9.0 && !(seen instanceof AfricanElephantEntity) ? 1.5 : 0;
    }

    /** Whether it runs at something now (what other animals run from; {@link #scareReach}). */
    public boolean charging() {
        return charging;
    }

    /** How near other animals let this one come before they make way (blocks): a step aside as it walks up, more from one on its guard, well off from a charge; one that stands or sleeps bothers nobody. */
    public double scareReach() {
        return isCalf() ? 0.0 : charging ? 12.0 : alarmHigh ? 8.0 : walking() && !down() ? 4.0 : 0.0;
    }

    /** What it minds: a player (one who keeps still for ten seconds no more), a grown lion; with calves about also a hyena, and a crocodile out of the water. */
    private boolean minds(LivingEntity e, boolean calves) {
        if (!e.isAlive() || e.isInvisible()) {
            return false;
        }
        if (e instanceof Player p) {
            return !p.isSpectator() && players.minds(p, tickCount) && !welcomes(p);
        }
        if (e instanceof LionEntity lion) {
            return !lion.isCub() && !lion.frozen();
        }
        return calves && (e instanceof SpottedHyenaEntity h && !h.isCub() || e instanceof CrocodileEntity c && !c.isUnderWater());
    }

    /** How near it lets one come before it looks up (blocks), before it warns, and, warned, before it charges in earnest. */
    static double noticeReach(LivingEntity e) {
        return e instanceof Player p ? p.isCrouching() ? 8.0 : 16.0 : e instanceof LionEntity ? 18.0 : 10.0;
    }

    /** (A player is not warned for being near, but for what they do: {@link #provokes}.) */
    private double warnReach(LivingEntity e) {
        double near = e instanceof LionEntity ? 10.0 : 6.0;
        return withCalves() ? near + 2.0 : near;
    }

    /** Made room for a player, the herd takes it for so long as being followed if they come on (ticks), after the first of these. */
    private static final int ROOM_FROM = 60, ROOM_TICKS = 1200;
    /** Too near (blocks), room made or not: to a grown one, and to a calf. For its first ticks in the world ({@link #NEW_HERE}) nobody is. */
    private static final double TOO_NEAR = 4.5, CALF_NEAR = 6.0;
    private static final int NEW_HERE = 200;
    /** How far its herd moves off (blocks), and how long it looks at who comes first (ticks). */
    private static final double[] ROOM = {22.0, 14.0};
    private static final int LOOK_FIRST = 20;

    private boolean madeRoomFor(Player p, int sinceAtLeast) {
        int since = tickCount - roomAt;
        return p.getUUID().equals(roomFor) && since >= sinceAtLeast && since < ROOM_TICKS;
    }

    /** Whether this player has come nearer since its last look, by their own steps and not by its own. Asked once each look. */
    private boolean comesOn(Player p) {
        Vec3 before = p.getUUID().equals(seenWho) && tickCount - seenTick <= 20 ? seenAt : null;
        seenWho = p.getUUID();
        seenAt = p.position();
        seenTick = tickCount;
        return before != null && HomeGroup.flat(position(), p.getX(), p.getZ()) < HomeGroup.flat(position(), before.x, before.z) - 0.2;
    }

    /**
     * Whether a player who comes on has earned a warning: right up to it or to a calf, running at it, or after a herd that has
     * made room for them (or warned them) already. Whoever stands, digs or walks away never does.
     */
    private boolean provokes(Player p, double d) {
        boolean again = warned.warnedLately(this, p);
        if (tickCount < NEW_HERE && !again) {
            return false;                                    // (one just summoned beside them)
        }
        double wary = wary(p);
        return d < TOO_NEAR * wary
                || d < (p.isCrouching() ? 5.0 : 9.0) * wary && (p.isSprinting() || again || madeRoomFor(p, ROOM_FROM))
                || herd().stream().anyMatch(m -> m.isAlive() && m.isCalf() && m.distanceTo(p) < CALF_NEAR * wary);
    }

    /**
     * Room made for a player who comes up: the leader takes the herd's place some 22 blocks farther from them, and all walk there
     * as to any other place. Not at the water, nor asleep, nor out of the herd's own land: there it stays and holds its ground.
     */
    private void makeRoom(Player p) {
        roomMade(p);
        herd().forEach(m -> m.roomMade(p));                  // (the herd: the others, not itself)
        leader().moveOff(p);
    }

    private void roomMade(Player p) {
        roomFor = p.getUUID();
        roomAt = tickCount;
        if (alarm == p && !alarmHigh) {
            alarmUntil = 0;
        }
    }

    private void moveOff(Player p) {
        if (does != Does.FEED && does != Does.SHADE || home == null) {
            return;
        }
        Vec3 middle = position();
        for (AfricanElephantEntity m : herd()) {
            middle = middle.add(m.position());
        }
        middle = middle.scale(1.0 / (herd().size() + 1));
        if (HomeGroup.flat(middle, p.getX(), p.getZ()) < 3.0) {
            middle = position();                             // (they stand in the midst of them)
        }
        double way = Math.atan2(middle.z - p.getZ(), middle.x - p.getX());
        for (double far : ROOM) {
            for (int turn : new int[] {0, 35, -35, 70, -70}) {
                double a = way + Math.toRadians(turn);
                BlockPos to = Grazing.grassStand(level(), Mth.floor(getX() + Math.cos(a) * far), Mth.floor(getZ() + Math.sin(a) * far), getBlockY(), 10);
                if (to != null && HomeGroup.flat(Vec3.atBottomCenterOf(to), home) < ROAM + 8.0 && !deepBetween(to)) {
                    place = to;
                    placeNumber++;
                    makesRoom = true;
                    doesSince = tickCount;
                    feedUntil = tickCount + FEED_TICKS + random.nextInt(FEED_SPREAD);
                    return;
                }
            }
        }
    }

    /** As the leader: whether the herd's place is one it moved off to, so they all set off together. */
    boolean makesRoom;

    double chargeReach(LivingEntity e) {
        double near = e instanceof Player p ? (p.isCrouching() ? 4.0 : 6.0) * wary(p) : e instanceof LionEntity ? 8.0 : 5.0;
        return withCalves() ? near + 1.0 : near;
    }

    /** Every grown one looks about twice a second (asleep half as far) and puts its herd on its guard. */
    private void watch() {
        if ((tickCount + getId()) % 10 != 0 || isCalf()) {
            return;
        }
        boolean calves = withCalves();
        LivingEntity worst = null;
        double worstShare = 1.0;
        for (LivingEntity e : level().getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(17.0, 6.0, 17.0), e -> minds(e, calves))) {
            double share = distanceTo(e) / (noticeReach(e) * (e instanceof Player p ? wary(p) : 1.0)) * (down() ? 2.0 : 1.0);
            if (share < worstShare && hasLineOfSight(e)) {
                worstShare = share;
                worst = e;
            }
        }
        if (worst == null) {
            return;
        }
        double d = distanceTo(worst);
        boolean high;
        if (worst instanceof Player p) {
            boolean comes = comesOn(p);
            high = comes && provokes(p, d);
            if (!high && !alarmHigh && madeRoomFor(p, 0)) {
                return;                                      // on its way off, or let graze: no more staring
            }
            if (comes && !high && alarm == p && !alarmHigh && tickCount - alarmSince >= LOOK_FIRST && trust(p) < FULL_TRUST / 2) {
                makeRoom(p);
                return;
            }
        } else {
            high = d < warnReach(worst);
        }
        double nearer = worst instanceof Player p && warned.warnedLately(this, p) ? 1.5 : 3.0;
        if (!high && down() || worst.getId() == letBeId && tickCount < letBeUntil && d > letBeAt - nearer) {
            return;
        }
        Vec3 ring = high && calves ? ringPlace() : null;
        guard(worst, high, ring);
        for (AfricanElephantEntity m : herd()) {
            if (m.isAlive() && m.distanceTo(worst) < (high ? 40.0F : 20.0F) && (high || !m.down())) {
                m.guard(worst, high, ring);
            }
        }
    }

    /** Puts it on its guard against this one (or keeps it so). */
    void guard(LivingEntity e, boolean high, @Nullable Vec3 ring) {
        boolean fresh = alarm == null || !alarm.isAlive();
        if (!fresh && alarm != e && !(high && !alarmHigh)) {
            return;
        }
        if (fresh || high && !alarmHigh) {
            breakOff();
            alarm = e;
            alarmHigh = high;
            alarmSince = tickCount;
            ringAt = ring;
        }
        alarmUntil = tickCount + (alarmHigh ? 100 : 40);
    }

    /** It has looked at this one long enough. */
    void letBe(LivingEntity e) {
        letBeId = e.getId();
        letBeUntil = tickCount + 1200;
        letBeAt = distanceTo(e);
        for (AfricanElephantEntity m : herd()) {
            if (m.alarm == e || m.alarm == null) {
                m.letBeId = letBeId;
                m.letBeUntil = m.tickCount + 1200;
                m.letBeAt = m.distanceTo(e);
                m.alarmUntil = m.defending ? m.alarmUntil : 0;   // (the herd settles as one: no mate starts the warning over)
            }
        }
    }

    /** Where the calves are to stand: by the cow nearest to them. */
    @Nullable
    private Vec3 ringPlace() {
        for (AfricanElephantEntity m : herd()) {
            if (m.isAlive() && m.isCalf()) {
                AfricanElephantEntity by = m.guardian();
                return (by == m ? m : by).position();
            }
        }
        return null;
    }

    /** A falling tree and its limbs do an elephant nothing: he stands beside the one he pushes. */
    @Override
    public boolean isInvulnerableTo(DamageSource source) {
        return super.isInvulnerableTo(source) || source.is(com.antcolonies.savanna.tree.TreeFall.FALLING_TREE)
                || source.is(com.antcolonies.savanna.tree.Forest.FALLING_BRANCH);
    }

    /** Hurt, a grown one goes for whoever did it, and its herd is on its guard; for a hurt calf the two nearest grown ones do. */
    @Override
    public boolean hurt(DamageSource source, float amount) {
        boolean hit = super.hurt(source, amount);
        if (hit && !level().isClientSide) {
            breakOff();
        }
        if (!hit || level().isClientSide || !isAlive() || !free() || !(source.getEntity() instanceof LivingEntity by) || by instanceof AfricanElephantEntity) {
            return hit;
        }
        if (by instanceof Player p) {
            forget(p);
            herd().forEach(m -> m.forget(p));
        }
        Vec3 ring = withCalves() ? ringPlace() : null;
        guard(by, true, ring);
        herd().forEach(m -> m.guard(by, true, ring));
        if (Anger.canBeFoe(by)) {
            if (!isCalf()) {
                revenge(by);
            } else {
                herd().stream().filter(m -> !m.isCalf() && m.distanceTo(this) < 32.0F).limit(2).forEach(m -> m.revenge(by));
            }
        }
        return true;
    }

    /** Whoever hurts it comes before whatever else it was on its guard against. */
    private void revenge(LivingEntity on) {
        alarm = on;
        alarmHigh = true;
        alarmUntil = tickCount + 100;
        revengeOn = on;
        revengeUntil = tickCount + 300;
    }

    // --- you and food -------------------------------------------------------------------------------------------------

    /** This many gifts are all the trust there is (my picks, all of this part): it is half as wary of that player, and comes to them from farthest. */
    public static final int FULL_TRUST = 10;
    /** The players who fed it and how often, to {@link #FULL_TRUST} (saved). Whoever hurts it or one of its herd starts over. */
    private final java.util.Map<UUID, Integer> trust = new java.util.HashMap<>();
    /** The player it is with now, and till when it goes to none (server side). */
    @Nullable
    Player guest;
    int noGuestUntil, noSniffUntil;

    /** Whether a player has stood in one spot for ten seconds, as it has seen them. */
    boolean still(Player p) {
        return players.still(p, tickCount);
    }

    public int trust(Player p) {
        return trust.getOrDefault(p.getUUID(), 0);
    }

    void gift(Player p) {
        trust.merge(p.getUUID(), 1, (a, b) -> Math.min(FULL_TRUST, a + b));
    }

    /** It was hurt by them: no trust, and no fruit from them for half a minute. */
    private void forget(Player p) {
        trust.remove(p.getUUID());
        warned.warn(this, p);
        hurtBy.warn(this, p);
    }

    /** The share of its reaches (noticing, warning, charging) this player gets: 1, down to a half with full trust. */
    private double wary(Player p) {
        return 1.0 - 0.5 * trust(p) / FULL_TRUST;
    }

    /** The fruit a player holds out, in either hand (none: empty). */
    static ItemStack fruitOf(Player p) {
        return p.getMainHandItem().is(SavannaTags.FRUIT) ? p.getMainHandItem() : p.getOffhandItem().is(SavannaTags.FRUIT) ? p.getOffhandItem() : ItemStack.EMPTY;
    }

    /** Whether a player holds fruit out to it as a friend would: not running, and they have not hurt it or its herd lately. */
    boolean offers(Player p) {
        return !fruitOf(p).isEmpty() && !p.isSprinting() && revengeOn != p && !hurtBy.warnedLately(this, p);
    }

    /** Whether a player with fruit in the hand is let come: not while it is warning anyone. */
    boolean welcomes(Player p) {
        return offers(p) && !(alarmHigh && alarm == p) && !defending;
    }

    /** What its trunk's tip holds (both sides). */
    public ItemStack carried() {
        return entityData.get(DATA_CARRIED);
    }

    void carry(ItemStack stack) {
        entityData.set(DATA_CARRIED, stack);
    }

    // --- its body -----------------------------------------------------------------------------------------------------

    /** Its block moves' rider (both sides): the grown one's or the calf's. */
    public MoveRider rider() {
        return isCalf() ? calfRider : rider;
    }

    /** On a block move its move places it; else it walks as any animal. */
    @Override
    public void travel(Vec3 travelVector) {
        if (!rider().travel(mayStartMove())) {
            super.travel(travelVector);
        }
    }

    /** Whether a block move may start: calm, at a walk, and drawn about as big as the move was made (a teen, or a big calf, takes the plain step). */
    private boolean mayStartMove() {
        return doing() == CALM && alarm == null && !isDeadOrDying() && Math.abs(drawnSize() - 1.0F) < 0.12F
                && "walk".equals(gaits().pick(Gaits.perSize(stride, drawnSize())).clip());
    }

    private Gaits gaits() {
        return isCalf() ? calfGaits : gaits;
    }

    @Override
    public void tick() {
        super.tick();
        rider().noteMoved();
        double dx = getX() - xo, dz = getZ() - zo, moved = Math.sqrt(dx * dx + dz * dz);
        if (moved > 0.004) {
            stride = tickCount - movedTick > WALK_HOLD ? moved : stride + (moved - stride) * 0.5;
            movedTick = tickCount;
        } else if (Math.abs(Mth.wrapDegrees(yBodyRot - yBodyRotO)) > 1.0F) {
            stride = 0.045;                                  // turning on the spot: its feet step round
            movedTick = tickCount;
        }
        if (level().isClientSide) {
            attention.tick(this);
            return;
        }
        if (rider().play() != null && (hurtTime > 0 || doing() != CALM)) {
            rider().cut();
        }
        if (!isAlive()) {
            return;
        }
        beats();
        if (home == null) {
            findHome();
        }
        if (led) {
            if ((ledDoes == TAKE_FRUIT || ledDoes >= SNIFF) && level().getNearestPlayer(this, 16.0) instanceof Player near) {
                aimAt(near);
            }
            if (ledDoes != CALM && playedOut() && ofAge(ledDoes)) {
                setDoing(ledDoes);
            }
            return;
        }
        if (alarm != null && tickCount > alarmUntil + 5) {
            alarm = null;                                    // (gone before its guard was up)
            alarmHigh = false;
        }
        if (isInWater() && getFluidHeight(FluidTags.WATER) > AfricanElephantGoals.WADES) {
            deepAt = tickCount;
        }
        watch();
        lead();
        breed();
        if (playedOut()) {
            setDoing(doingOf(clipMap.after(DOING_CLIPS[doing()])));   // what its clip map says it leads into
        }
    }

    /** What its clips do at their own beats: the call, the stomp, the dust over its back, the sounds of its water. */
    private void beats() {
        int t = clipTick();
        if (!(level() instanceof ServerLevel level)) {
            return;
        }
        switch (doing()) {
            case TRUMPET -> {
                if (t == CALL_AT) {
                    trumpet();
                }
            }
            case REST_DOWN -> {
                if (t == SIGH_AT && isCalf()) {
                    murmur(SavannaSounds.ELEPHANT_CALF_SLEEPY.get());
                }
            }
            case EAR_FAN -> {
                if (t == FAN_AT && !isCalf()) {
                    say(SavannaSounds.ELEPHANT_EAR_FAN.get(), 1.0F);
                }
            }
            case FLARE -> {
                if (t == STOMP_AT) {
                    playSound(SoundEvents.GENERIC_BIG_FALL, 1.5F, 0.6F);
                    soil(level, position().add(0, 0.1, 0), 20, 1.2);
                }
            }
            case DUST -> {
                if (t >= DUST_AT && t < DUST_AT + 12 && t % 2 == 0) {
                    soil(level, position().add(0, getBbHeight() * 0.95, 0), 10, getBbWidth() * 0.4);
                }
                if (t == DUST_AT) {
                    playSound(SoundEvents.SAND_FALL, 1.0F, 0.6F);
                }
            }
            case PUZZLE -> {
                if (t == STEP_AT) {
                    playSound(SoundEvents.WOOL_STEP, 0.6F, 0.7F);
                } else if (t == FREE_AT) {
                    playSound(SoundEvents.WOOL_PLACE, 0.8F, 1.4F);
                }
            }
            case KNEEL -> {
                if (GULPS_AT.contains(t)) {
                    playSound(SoundEvents.GENERIC_DRINK, 0.6F, 0.9F);
                }
            }
            case MUD_BATH -> bathe(level, t);
            // (the water itself is each player's own: client/trunk/TrunkPlay)
            case DRINK -> {
                if (t == SUCK_AT || t == GULP_AT) {
                    playSound(SoundEvents.GENERIC_DRINK, 1.0F, 0.5F);
                } else if (t == SQUIRT_AT) {
                    playSound(SoundEvents.GENERIC_SPLASH, 0.35F, 1.3F);
                }
            }
            case SHOWER -> {
                if (t == SUCK_AT) {
                    playSound(SoundEvents.GENERIC_DRINK, 1.0F, 0.5F);
                } else if (t == BLOW_AT || t == BLOW_AGAIN_AT) {
                    playSound(SoundEvents.GENERIC_SPLASH, 0.7F, 1.1F);
                }
            }
            default -> {
            }
        }
    }

    /** Its mud bath's beats: mud kicked and scooped up where it lies, and a coat of it thicker with each throw. */
    private void bathe(ServerLevel level, int t) {
        if (KICKS_AT.contains(t) || SCOOPS_AT.contains(t)) {
            BlockState mud = mudHere();
            double r = yBodyRot * Mth.DEG_TO_RAD, ahead = KICKS_AT.contains(t) ? 2.4 * drawnSize() : look().trunk * drawnSize();
            level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, mud != null ? mud : net.minecraft.world.level.block.Blocks.MUD.defaultBlockState()),
                    getX() - Math.sin(r) * ahead, getY() + 0.2, getZ() + Math.cos(r) * ahead, 24, 0.35, 0.1, 0.35, 0.12);
            playSound(SoundEvents.MUD_BREAK, 1.0F, 0.6F);
        } else if (THROWS_AT.contains(t)) {
            playSound(SoundEvents.MUD_HIT, 0.8F, 0.7F);
        } else if (LANDS_AT.contains(t)) {
            com.antcolonies.coat.MudCoat.pickUp(this, LANDS_AT.indexOf(t) + 1, mudTone());
            if (t == LANDS_AT.get(1) || t == LANDS_AT.get(4)) {
                playSound(SoundEvents.MUD_FALL, 1.2F, 0.7F);
            }
        }
    }

    /** Bits of the ground it stands on, thrown up. */
    private void soil(ServerLevel level, Vec3 at, int count, double spread) {
        BlockState ground = level.getBlockState(blockPosition().below());
        if (ground.isAir() || !ground.getFluidState().isEmpty()) {
            return;
        }
        BlockState dirt = ground.is(net.minecraft.world.level.block.Blocks.GRASS_BLOCK) ? net.minecraft.world.level.block.Blocks.DIRT.defaultBlockState() : ground;
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, dirt), at.x, at.y, at.z, count, spread, 0.2, spread, 0.05);
    }

    /** Whether it is on the move (drawing only). */
    public boolean walking() {
        return tickCount - movedTick <= WALK_HOLD;
    }

    @Override
    public boolean isPushable() {
        return !down() && super.isPushable();
    }

    /** Drawn while its trunk, tusks or tail are still in sight. */
    @Override
    public net.minecraft.world.phys.AABB getBoundingBoxForCulling() {
        return getBoundingBox().inflate(6.0 * drawnSize(), 1.5, 6.0 * drawnSize());
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double distanceSqr) {
        double reach = 160.0 * getViewScale();
        return distanceSqr < reach * reach;
    }

    // --- calves -------------------------------------------------------------------------------------------------------

    /**
     * A cow's breeding, slow: a grown cow with a grown bull within {@link #BULL_NEAR} and room for one more carries for four
     * days, and drops one calf by day while nothing is the matter; then she waits out her life file's days. The limit counts
     * every elephant within 48 blocks and every calf on the way, so a herd grows to it and stops.
     */
    private void breed() {
        if (!(level() instanceof ServerLevel level) || !cow()) {
            return;
        }
        if (carrying > 0) {
            carrying--;
        } else if (carrying == 0) {
            if ((tickCount + getId()) % 20 == 0 && alarm == null && !down() && onGround() && !isInWater() && hourAsks() != Does.SLEEP) {
                carrying = -1;
                giveBirth(level);
            }
        } else if ((tickCount + getId()) % BREED_LOOK == 0 && life.readyToBreed() && roomToBreed(level)
                && !level.getEntitiesOfClass(AfricanElephantEntity.class, getBoundingBox().inflate(BULL_NEAR, 16.0, BULL_NEAR),
                        e -> e.isAlive() && e.grown() && e.life.isMale()).isEmpty()) {
            life.bred();
            carrying = GESTATION;
        }
    }

    public boolean roomToBreed(ServerLevel level) {
        int count = 0;
        for (AfricanElephantEntity e : level.getEntitiesOfClass(AfricanElephantEntity.class, getBoundingBox().inflate(RoomToBreed.REACH), LivingEntity::isAlive)) {
            count += e.carrying >= 0 ? 2 : 1;
        }
        return count < life.numbers().localLimit();
    }

    /** Her calf is born at her side, of her herd. */
    @Nullable
    public AfricanElephantEntity giveBirth(ServerLevel level) {
        AfricanElephantEntity born = SavannaEntities.AFRICAN_ELEPHANT.get().create(level);
        if (born == null) {
            return null;
        }
        born.become(true, null, random);
        born.life.setAge(0);
        born.grew();
        double r = yBodyRot * Mth.DEG_TO_RAD;
        for (int side : new int[] {1, -1, 0}) {
            born.moveTo(getX() + Math.cos(r) * 2.4 * side, getY(), getZ() + Math.sin(r) * 2.4 * side, yBodyRot, 0.0F);
            if (level.noCollision(born)) {
                break;
            }
        }
        born.setYBodyRot(yBodyRot);
        born.home = home;
        born.bornOf(this);
        level.addFreshEntity(born);
        return born;
    }

    public int carryingLeft() {
        return carrying;
    }

    public void setCarrying(int ticks) {
        carrying = ticks;
    }

    // --- the world ----------------------------------------------------------------------------------------------------

    /** Its death clip played to its end, its body stays as a carcass, lying just so; one in deep water sinks away. */
    @Override
    protected void tickDeath() {
        deathTime++;
        if (deathTime >= clips().ticks("death") + BLEND && !level().isClientSide() && !isRemoved()) {
            if (level() instanceof ServerLevel level && getFluidHeight(FluidTags.WATER) < getBbHeight() * 0.4) {
                RemainsEntity.leave(level, RemainsEntity.Kind.ELEPHANT, position(), yBodyRot, getScale(), look().ordinal());
            } else {
                level().broadcastEntityEvent(this, (byte) 60);
            }
            remove(Entity.RemovalReason.KILLED);
        }
    }

    @Override
    public SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, MobSpawnType spawnType, @Nullable SpawnGroupData data) {
        SpawnGroupData out = super.finalizeSpawn(level, difficulty, spawnType, data);
        var follow = getAttribute(Attributes.FOLLOW_RANGE);
        if (follow != null) {
            follow.removeModifiers();                        // Minecraft's random bonus off: its reaches are rules
        }
        become(false, null, level.getRandom());
        return out;
    }

    /** Laid with new land and kept for good: never removed far away. */
    @Override
    public boolean removeWhenFarAway(double distanceToClosestPlayer) {
        return false;
    }

    @Override
    public boolean checkSpawnRules(LevelAccessor level, MobSpawnType reason) {
        return true;
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        life.save(tag);
        tag.putBoolean("tusker", tusker());
        if (home != null) {
            tag.put("home", NbtUtils.writeBlockPos(home));
        }
        if (water != null) {
            tag.put("water", NbtUtils.writeBlockPos(water));
        }
        if (mother != null) {
            tag.putUUID("mother", mother);
        }
        if (waterDay != Long.MIN_VALUE) {
            tag.putLong("water_day", waterDay);
        }
        tag.putInt("carrying", carrying);
        CompoundTag trusts = new CompoundTag();
        trust.forEach((who, gifts) -> trusts.putInt(who.toString(), gifts));
        tag.put("trust", trusts);
        if (pushFrom != Long.MIN_VALUE) {
            tag.putLong("push_from", pushFrom);
        }
        if (led) {
            tag.putBoolean("Led", true);
            tag.putByte("Doing", ledDoes);
        }
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        float health = getHealth();
        life.load(tag);
        entityData.set(DATA_TUSKER, tag.getBoolean("tusker"));
        grew();
        if (tag.contains("Health")) {
            setHealth(health);
        }
        home = NbtUtils.readBlockPos(tag, "home").orElse(null);
        water = NbtUtils.readBlockPos(tag, "water").orElse(null);
        mother = tag.hasUUID("mother") ? tag.getUUID("mother") : null;
        waterDay = tag.contains("water_day") ? tag.getLong("water_day") : Long.MIN_VALUE;
        trust.clear();
        CompoundTag trusts = tag.getCompound("trust");
        trusts.getAllKeys().forEach(who -> trust.put(UUID.fromString(who), trusts.getInt(who)));
        carrying = tag.contains("carrying") ? tag.getInt("carrying") : -1;
        pushFrom = tag.contains("push_from") ? tag.getLong("push_from") : Long.MIN_VALUE;
        led = tag.getBoolean("Led");
        ledDoes = led ? (byte) Mth.clamp(tag.getByte("Doing"), CALM, DOING_CLIPS.length - 1) : CALM;
        if (ledDoes != CALM && ofAge(ledDoes)) {
            setDoing(ledDoes);
        }
    }

    /** Sends a led one somewhere at a walk (tests). */
    public void sendForTests(BlockPos to) {
        getNavigation().moveTo(to.getX() + 0.5, to.getY(), to.getZ() + 0.5, speedFor(WALK_PACE));
    }

    /** What it is about, for tests' messages. */
    public String about() {
        AfricanElephantEntity l = leader();
        return look() + " doing " + DOING_CLIPS[doing()] + ", the herd " + l.does + " at " + l.place + ", alarm "
                + (alarm == null ? "-" : alarm.getName().getString() + (alarmHigh ? " near" : "") + String.format(" %.1f off", distanceTo(alarm)))
                + (defending ? ", defending" : "") + (charging ? ", charging" : "") + ", " + herd().size() + " mates, at " + blockPosition();
    }

    // --- sounds (its own, but for being hurt, dying and a calf's steps: Minecraft's as stand-ins) ----------------------

    /** The warning's length, and how long one calf's cry keeps the herd's others quiet (ticks). */
    private static final int WARNING_TICKS = 38, ONE_CRY = 100;
    private int warningUntil, quietUntil, nuzzleFrom;

    /** One of its own sounds, at its own pitch give or take a little. A volume over 1 is no louder, it carries farther (16 blocks each). */
    private void say(SoundEvent sound, float volume) {
        playSound(sound, volume, 0.97F + random.nextFloat() * 0.06F);
    }

    /** With its trunk up: a warning to whoever it stands against, else a leader's soft greeting to its herd. */
    private void trumpet() {
        if (isCalf()) {
            return;
        }
        if (defending) {
            warningUntil = tickCount + WARNING_TICKS;
            say(SavannaSounds.ELEPHANT_WARNING.get(), 3.0F);
        } else if (alarm == null) {
            say(SavannaSounds.ELEPHANT_GREETING.get(), 1.5F);
        }
    }

    /** As it sets off in earnest; not over its own warning. */
    void chargeCry() {
        if (!isCalf() && tickCount >= warningUntil) {
            say(SavannaSounds.ELEPHANT_CHARGE.get(), 3.0F);
        }
    }

    /** A calf's fright, one for the whole herd: a short cry, or a long call when the grown one it goes to is far off. */
    void cryOut() {
        if (down() || hurtTime > 0 || !isAlive() || tickCount < quietUntil) {
            return;
        }
        for (AfricanElephantEntity m : herd()) {
            m.quietUntil = m.tickCount + ONE_CRY;
        }
        quietUntil = tickCount + ONE_CRY;
        AfricanElephantEntity by = guardian();
        boolean far = by != this && by.isAlive() && !by.isCalf() && distanceTo(by) > AfricanElephantGoals.CALF_FAR;
        playSound(far ? SavannaSounds.ELEPHANT_CALF_LOST.get() : SavannaSounds.ELEPHANT_CALF_STARTLE.get(), 2.0F, 1.0F);
    }

    /** A calf's soft little sound, and none by chance for a while after it. */
    private void murmur(SoundEvent sound) {
        say(sound, 2.0F);
        ambientSoundTime = -getAmbientSoundInterval();
    }

    /** A calf that has caught up with the grown one it goes to, once a minute at most. */
    void nuzzle() {
        if (alarm == null && !down() && tickCount >= nuzzleFrom) {
            nuzzleFrom = tickCount + 1200;
            murmur(SavannaSounds.ELEPHANT_CALF_NUZZLE.get());
        }
    }

    /** At peace: a grown one's rumble, on its feet; a calf's hum, peeps or puff, or, lying asleep, its sighs. */
    @Override
    public void playAmbientSound() {
        if (alarm != null) {
            return;
        }
        if (doing() == CALM || doing() == FEED || doing() == BROWSE) {
            if (isCalf()) {
                murmur(SavannaSounds.ELEPHANT_CALF_CONTENT.get());
            } else {
                say(SavannaSounds.ELEPHANT_RUMBLE.get(), 1.5F);
            }
        } else if (doing() == REST && isCalf()) {
            murmur(SavannaSounds.ELEPHANT_CALF_SLEEPY.get());
        }
    }

    /** Two minutes: a herd of five rumbles about twice a minute; a calf up and about, one. */
    @Override
    public int getAmbientSoundInterval() {
        return isCalf() && !down() ? 1200 : 2400;
    }

    @Override
    protected float getSoundVolume() {
        return 0.6F;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.RAVAGER_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.RAVAGER_DEATH;
    }

    @Override
    public float getVoicePitch() {
        return (isCalf() ? 1.3F : 0.6F) + (random.nextFloat() - 0.5F) * 0.08F;
    }

    @Override
    protected void playStepSound(BlockPos pos, BlockState state) {
        if (isCalf()) {
            playSound(SoundEvents.RAVAGER_STEP, 0.08F, 1.3F);
        } else {
            say(SavannaSounds.ELEPHANT_STEP.get(), charging ? 2.0F : 0.7F);
        }
    }

    // --- clips --------------------------------------------------------------------------------------------------------

    /** Its clips as its file says them, the grown ones' or the calf's (a scene only the other has is its {@code idle}). */
    Clips clips() {
        return Clips.of(AfricanElephantEntity.class, SavannaMod.MODID, look().suite());
    }

    private static final java.util.Map<String, RawAnimation> MOVE_CLIPS = new java.util.concurrent.ConcurrentHashMap<>();
    private static final RawAnimation IDLE = RawAnimation.begin().thenLoop("idle"), DEATH = RawAnimation.begin().thenPlayAndHold("death"),
            DEATH_DOWN = RawAnimation.begin().thenPlayAndHold("death_down");

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new SteadyController<>(this, "body", BLEND, this::animate).clock((e, clip, tick) -> e.rider().clock(clip, tick)));
    }

    /** How fast its idling and lying play: 0.92 to 1.08 of their speed, fixed for each elephant. */
    private double loopRate() {
        return 0.92 + 0.16 * (Math.floorMod(getUUID().getLeastSignificantBits() ^ getUUID().getMostSignificantBits(), 1000L) / 999.0);
    }

    @Override
    public void filmFacts(java.util.Map<String, Object> out) {
        out.put("doing", DOING_CLIPS[Mth.clamp(doing(), 0, DOING_CLIPS.length - 1)]);
        out.put("clip_tick", clipTick());
    }

    private PlayState animate(AnimationState<AfricanElephantEntity> state) {
        AnimationController<AfricanElephantEntity> player = state.getController();
        player.setAnimationSpeed(1.0);
        byte d = doing();
        if (isDeadOrDying()) {
            return state.setAndContinue(d == REST_DOWN || d == REST ? DEATH_DOWN : DEATH);
        }
        BlockMoves.Play move = rider().play();
        if (move != null) {
            if (move.turning(level().getGameTime())) {
                player.setAnimationSpeed(0.5);               // turning square to the step first, its feet stepping round
                return state.setAndContinue(gaits().of("walk").loop());
            }
            return state.setAndContinue(MOVE_CLIPS.computeIfAbsent((isCalf() ? CALF_MOVES : MOVES).clip(move), n -> RawAnimation.begin().thenPlayAndHold(n)));
        }
        int id = entityData.get(DATA_DOING_ID);
        if (id != shownDoingId) {
            shownDoingId = id;
            if (d != CALM) {
                player.forceAnimationReset();                // a new doing: its clip from the start
            }
        }
        if (d > CALM && d < DOING_CLIPS.length) {
            if (d == REST || d == ALERT) {
                player.setAnimationSpeed(loopRate());
            }
            return state.setAndContinue(clips().anim(DOING_CLIPS[d]));
        }
        if (walking()) {
            // its gait by how fast it goes, each clip's pace following its stride so its feet never slide
            double s = Gaits.perSize(stride, drawnSize());
            Gaits.Gait gait = gaitShift.shown(gaits().pick(s), s, player);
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
