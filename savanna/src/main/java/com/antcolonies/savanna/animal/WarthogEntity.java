package com.antcolonies.savanna.animal;

import java.util.List;

import javax.annotation.Nullable;

import com.antcolonies.animal.AnimalLife;
import com.antcolonies.animal.Attention;
import com.antcolonies.animal.HasLife;
import com.antcolonies.animal.TrueFloors;
import com.antcolonies.entity.body.BodyPlans;
import com.antcolonies.entity.body.ClipMap;
import com.antcolonies.entity.body.Clips;
import com.antcolonies.entity.body.Duets;
import com.antcolonies.entity.body.GaitShift;
import com.antcolonies.entity.body.Gaits;
import com.antcolonies.entity.body.Placement;
import com.antcolonies.entity.body.SteadyController;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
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
import net.minecraft.world.level.ServerLevelAccessor;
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
 * The common warthog (M9 savanna land animals, 2026-12-03, {@code docs/plans/warthog-game.md}; Neon's three models and 27
 * clips, {@code docs/handoff/warthog.md}). Animals are fun first: inspired by the real warthog (<i>Phacochoerus
 * africanus</i>), every number my pick.
 * <p>
 * One kind, three looks by age and sex ({@link #look}): a piglet the piglet's model, a teen the sow's, a grown male the
 * boar's, a grown female the sow's. Its sizes are shares of a boar's (its life file), and each model is drawn at that size
 * over its own share of a boar ({@link Look#share}), so its box, its shadow and its drawing agree. The clips are shared;
 * each model's stride is the boar's times its legs' share ({@link Look#legs}), so its gaits play at the speed its own
 * hooves need.
 * <p>
 * Its day is {@link WarthogGoals}': out from 7:00 grazing on its knees, the wallow or the shade at midday, a drink, home at
 * 17:30; watching what it fears with its tail up, running from it tail up, its tusks for a player who hurts it or a piglet
 * of its family. A family is the warthogs sharing a home ({@link HomeGroup}); its young keep to their mother.
 * <p>
 * New land lays its families and lone boars ({@code worldgen/WarthogFamilyFeature}, 2026-12-03). Not yet (the plan's later
 * steps): its burrow, breeding, block moves; nothing hunts it yet.
 */
public class WarthogEntity extends PathfinderMob implements GeoEntity, HasLife, Duets.Dancer, com.antcolonies.debug.FilmFacts {
    /** What it is doing (synced). Calm is standing, or moving in its gait. */
    public static final byte CALM = 0, KNEEL_DOWN = 1, KNEEL_GRAZE = 2, KNEEL_UP = 3, GRAZE_STAND = 4, WALLOW_DOWN = 5,
            WALLOW_ROLL = 6, WALLOW_UP = 7, REST_DOWN = 8, REST = 9, REST_UP = 10, DRINK = 11, MOOD_ALERT = 12, SNIFF_GRUNT = 13,
            EAR_FLICK = 14, THREAT_CHARGE = 15, TUSK_GORE = 16;
    /** Each doing's clip, by its number (calm: standing, {@code idle}). */
    static final String[] DOING_CLIPS = {"idle", "kneel_down", "kneel_graze", "kneel_up", "graze_stand", "wallow_down",
            "wallow_roll", "wallow_up", "rest_down", "rest", "rest_up", "drink", "mood_alert", "sniff_grunt", "ear_flick",
            "threat_charge", "tusk_gore"};

    /** The doing whose clip this is (calm: a clip that is none of them). */
    static byte doingOf(String clip) {
        for (byte d = 0; d < DOING_CLIPS.length; d++) {
            if (DOING_CLIPS[d].equals(clip)) {
                return d;
            }
        }
        return CALM;
    }

    /**
     * Its looks: each model's share of a boar's length (Neon's card: boar 1.48 blocks, sow 1.34, piglet 0.91) and its legs'
     * share of a boar's (measured on the geos 2026-12-03, shoulder pivot to hoof: boar 9.31 px, sow 8.44, piglet 4.87).
     */
    public enum Look {
        BOAR("warthog", 1.0, 1.0), SOW("warthog_sow", 0.905, 0.906), PIGLET("warthog_piglet", 0.615, 0.523);

        public final String model;
        public final double share, legs;

        Look(String model, double share, double legs) {
            this.model = model;
            this.share = share;
            this.legs = legs;
        }
    }

    /**
     * The models are made at real sizes (16 px a block, Neon's boar 1.48 blocks long); a warthog of size 1 (a boar) is drawn
     * at this many times its model, as the mod's other land animals are drawn well over life size (the lions, the otter
     * and the python 1.7 to 1.9 times; the user, 2026-12-03: "it is really small like there smaller than the otter"). A
     * newborn piglet stays at its own model's size (the user: "keep the newborn piglet at its original size and then size
     * up for the rest"): its life file's {@code young_size} is set so (Neon's python duet is made at that size).
     */
    public static final float MODEL_SCALE = 1.7F;
    /**
     * The clips' blend (ticks): GeckoLib eases from one clip into the next this long, then plays the new one from its start.
     * Read by {@code tools/clip_check.py} (its plan's {@code checks.blend}).
     */
    public static final int BLEND = 5;
    /** Drawn this far off (blocks): Minecraft would draw a box this small only to about 55. */
    static final double DRAW_DISTANCE = 80.0;
    /** It moved within this many ticks: it is drawn in its gait. */
    static final int WALK_HOLD = 3;
    /**
     * Its paces on level land (blocks a second, at size 1), each near its clip's own pace at the drawn size (the clip's
     * pace times {@link #MODEL_SCALE}): stepping on between grazes, walking somewhere (the walk clip's 1.91), trotting to
     * catch up (the trot's 3.19), running (the run's 5.31, and over the run clip's start at 5.95; a sprinting player runs
     * 5.6).
     */
    static final double GRAZE_PACE = 1.2, WALK_PACE = 1.8, TROT_PACE = 3.1, RUN_PACE = 6.0;
    /** It turns at most this much a tick (degrees): a 2.5-block body never swings round in one tick. */
    static final float MAX_TURN = 30.0F;
    /** Its tusks: the hook's damage, the clip's tick it lands on (Neon's card: tick 8) and how near it must be (blocks). */
    static final float GORE_DAMAGE = 4.0F;
    static final int GORE_HIT_TICK = 8;
    static final double GORE_REACH = 2.6;
    /** A family keeps within this many blocks of each other (its mates found this far off). */
    static final double FAMILY_REACH = 48.0;
    /** One from a spawn egg or a summon joins the family of the nearest warthog with a home within this many blocks. */
    static final double HOME_FROM_MATE = 16.0;
    /** A grown boar's health at size 1 (8 hearts); a piglet's its size of it. */
    static final double FULL_HEALTH = 16.0;

    private static final EntityDataAccessor<Byte> DATA_DOING = SynchedEntityData.defineId(WarthogEntity.class, EntityDataSerializers.BYTE);
    /** Counted up at every doing started, so the same one-shot started again plays from its start. */
    private static final EntityDataAccessor<Integer> DATA_DOING_ID = SynchedEntityData.defineId(WarthogEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Byte> DATA_LIFE = AnimalLife.dataFor(WarthogEntity.class);
    /** Where it is about its burrow ({@link WarthogDen}: out, going in or out, backing, inside). */
    private static final EntityDataAccessor<Byte> DATA_DEN = SynchedEntityData.defineId(WarthogEntity.class, EntityDataSerializers.BYTE);
    /** The duet it plays now (a young one caught by a rock python, B's part of its duets; empty: none). */
    private static final EntityDataAccessor<CompoundTag> DATA_DUET = SynchedEntityData.defineId(WarthogEntity.class, EntityDataSerializers.COMPOUND_TAG);
    /** Its going into and out of its burrow (step 2, part B). */
    final WarthogDen den = new WarthogDen();
    /** The slope its body lies on (drawing only, degrees, nose up; eased) and the tick before's. */
    public float tilt, tiltO;

    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    private final AnimalLife life;
    /** Its gaits (walk, trot, run) from its body plan, and its clip map (kneeling, wallowing, lying and the ways between). */
    final Gaits gaits = BodyPlans.gaitsOf("warthog");
    final ClipMap clipMap = BodyPlans.clipMapOf("warthog");
    /** The gait drawn (client): a change waits for the stride's matching moment. */
    private final GaitShift gaitShift = new GaitShift();

    /** The game tick its doing started. */
    int doingSince;
    /** The last tick it moved, and how far a tick, eased (for the clips). */
    private int movedTick = -100;
    private double stride;
    /** Drawing only: the doing whose clip was last started. */
    private int shownDoingId = -1;

    /** Its family's home (the place its family belongs to: where it first came, or its burrow's top). */
    @Nullable
    BlockPos home;
    /** Its family's burrow (step 2; null: none, it sleeps out at home). */
    @Nullable
    WarthogBurrow.Site burrow;
    /** What it is wary of now (noticed within its reach), and what it runs from (null: nothing). */
    @Nullable
    Entity wary;
    @Nullable
    Entity fright;
    /** Where it was frightened from when nothing can be named (a hit from nowhere), and until when it runs (its tick). */
    @Nullable
    Vec3 frightFrom;
    int fleeUntil;
    /** The last tick it noticed a danger, and until when it stands watching after a flight (its ticks). */
    int waryLast = -1000, watchUntil;
    /** Who it turns its tusks on (a player who hurt it or a piglet of its family), and until when (its tick). */
    @Nullable
    LivingEntity foe;
    int foeUntil;
    /** The day (the world's day count) it last wallowed, last drank, and found no wet mud near (the shade that day). */
    long wallowedDay = -1, drankDay = -1, shadeDay = -1;
    /** Whether rain fell on it last tick (an ear flick when it starts). */
    boolean wasRainedOn;
    /**
     * Led by a game test or the film camera ("Led:1b"): its own goals are off, so only where it is sent moves it.
     */
    public boolean led;

    /**
     * Where its eyes go (drawn only, {@code client/WarthogModel}): what it is wary of, the same rules as its mind's
     * ({@link #noticeReach}), else anything stirring within 6 blocks. My picks.
     */
    public final Attention attention = new Attention(16.0, WarthogEntity::catchesEye);

    public WarthogEntity(EntityType<? extends WarthogEntity> type, Level level) {
        super(type, level);
        life = new AnimalLife(this, DATA_LIFE);
        moveControl = new HeavyTurn(this, MAX_TURN, new RunUp(this, 1.8, () -> 5.5, 6.0,
                () -> doing() == CALM && !duet.on()));   // (picks)
    }

    public static AttributeSupplier.Builder createAttributes() {
        return PathfinderMob.createMobAttributes().add(Attributes.MAX_HEALTH, FULL_HEALTH).add(Attributes.MOVEMENT_SPEED, 0.25)
                .add(Attributes.ATTACK_DAMAGE, GORE_DAMAGE).add(Attributes.STEP_HEIGHT, 1.0).add(Attributes.FOLLOW_RANGE, 32.0)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.3);
    }

    /** Minecraft's ground route finder reading a square's floor truly: no route onto a root step on a block (BUGS 567). */
    @Override
    protected PathNavigation createNavigation(Level level) {
        return TrueFloors.ground(this, level);
    }

    /** Set on its place by a duet, not walking there: nothing pushes it. */
    final Placement placement = new Placement(this);
    private final Duets.Player duet = new Duets.Player(this, RockPythonEntity.DUETS, DATA_DUET, placement);
    /** Drawn onto its start spot by a python lying in wait (the server; {@link WarthogGoals.LureGoal}): the python, its duet, its stage. */
    @Nullable
    private RockPythonEntity luredBy;
    @Nullable
    Duets.Duet lureDuet;
    @Nullable
    Duets.Stage lureStage;
    /** In a python's duet: the clips' tick it last played (the server; where a cut leaves it). */
    private int caughtTick = -1;
    @Nullable
    private Entity caughtBy;
    @Nullable
    private Duets.Duet caughtIn;

    @Override
    protected void registerGoals() {
        WarthogGoals.register(this, goalSelector);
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
        builder.define(DATA_DEN, WarthogDen.OUT);
        Duets.Player.define(builder, DATA_DUET);
    }

    /**
     * Whether its own mind runs: not led, not on a line into or out of its burrow nor asleep in it ({@link WarthogDen}),
     * not caught in a python's duet.
     */
    boolean free() {
        return !led && den() == WarthogDen.OUT && !duet.on();
    }

    /** Its duet player (both sides): B's part of a rock python's duet, caught. */
    @Override
    public Duets.Player duet() {
        return duet;
    }

    /** The python drawing it onto its start spot (the server; null: none). */
    @Nullable
    public RockPythonEntity lure() {
        return luredBy;
    }

    /** Draws it onto this duet's start spot for this python (the server), or lets it go (null). */
    void lure(@Nullable RockPythonEntity python, @Nullable Duets.Duet d, @Nullable Duets.Stage st) {
        luredBy = python;
        lureDuet = python == null ? null : d;
        lureStage = python == null ? null : st;
    }

    /** Its drawn size: how many times its own model's size it is drawn (a duet's sizes are these). */
    public double drawnSize() {
        return getScale() * MODEL_SCALE / look().share;
    }

    /** Where it is about its burrow (both sides): {@link WarthogDen#OUT}, {@code GOING}, {@code BACKING}, {@code INSIDE}. */
    public byte den() {
        return entityData.get(DATA_DEN);
    }

    void setDen(byte where) {
        entityData.set(DATA_DEN, where);
    }

    /**
     * On a line or inside it is moved by its line alone (no falling, pushing or suffocation) with a slim box; out, its own
     * box again (Minecraft moves it off anything the bigger box would be in).
     */
    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (DATA_DEN.equals(key)) {
            boolean in = den() != WarthogDen.OUT;
            noPhysics = in;
            setNoGravity(in);
            refreshDimensions();
        }
    }

    /** The slim box on a line and inside: under a block wide and a block tall, as a crawling player's (my pick 0.8 by 1.0). */
    static final float SLIM_WIDTH = 0.8F, SLIM_HEIGHT = 1.0F;

    @Override
    protected net.minecraft.world.entity.EntityDimensions getDefaultDimensions(net.minecraft.world.entity.Pose pose) {
        net.minecraft.world.entity.EntityDimensions own = super.getDefaultDimensions(pose);
        if (den() == WarthogDen.OUT) {
            return own;
        }
        float s = Math.max(getScale(), 0.05F);
        return net.minecraft.world.entity.EntityDimensions.scalable(Math.min(own.width(), SLIM_WIDTH / s), Math.min(own.height(), SLIM_HEIGHT / s))
                .withEyeHeight(Math.min(own.eyeHeight(), SLIM_HEIGHT * 0.7F / s));
    }

    /** Back on the grass at a line's end: if its own box is in a block (a step up beside the trench), up onto it. */
    void standOnGround() {
        for (int up = 0; up < 2 && !level().noCollision(this, getBoundingBox()); up++) {
            setPos(getX(), Math.floor(getY()) + 1.0, getZ());
        }
    }

    /** For tests: its den. */
    public WarthogDen denForTests() {
        return den;
    }

    // --- who it is ----------------------------------------------------------------------------------------------------

    /** Its look (both sides): a piglet's while young, the sow's while a teen, then by its sex. */
    public Look look() {
        return switch (life.stage()) {
            case YOUNG -> Look.PIGLET;
            case TEEN -> Look.SOW;
            default -> life.isMale() ? Look.BOAR : Look.SOW;
        };
    }

    /** Whether it is grown (a piglet and a teen keep to their mother and never fight). */
    public boolean grownUp() {
        return life.stage().grown();
    }

    /** Its family's home (null until it has one). */
    @Nullable
    public BlockPos home() {
        return home;
    }

    public void setHome(BlockPos home) {
        this.home = home.immutable();
    }

    /** Its family's burrow (null: none). */
    @Nullable
    public WarthogBurrow.Site burrow() {
        return burrow;
    }

    /** Gives it a burrow, its top its home. */
    public void setBurrow(@Nullable WarthogBurrow.Site burrow) {
        this.burrow = burrow;
        if (burrow != null) {
            setHome(burrow.top());
        }
    }

    /**
     * Its family: the living warthogs with its home within {@link #FAMILY_REACH}, nearest first (looked for again once a
     * second: many goals ask every tick).
     */
    public List<WarthogEntity> family() {
        if (familyAt < 0 || tickCount - familyAt >= 20 || tickCount < familyAt) {
            familyAt = tickCount;
            family = HomeGroup.find(this, WarthogEntity.class, home, WarthogEntity::home, FAMILY_REACH);
        }
        return family;
    }

    private List<WarthogEntity> family = List.of();
    private int familyAt = -1;

    /** Its family looked for anew at its next asking (a litter just born, a son just moved). */
    void refreshFamily() {
        familyAt = -1;
    }

    // --- births (step 3, WarthogBirths) ---
    /** A sow's litter on the way: ticks until it is due (-1: none; 0: due, born the next time she lies in). */
    int carrying = -1;
    /** A young one's keeping with its mother: whether it gets to her. */
    final com.antcolonies.animal.Nearing keeping = new com.antcolonies.animal.Nearing();
    /** Its mother (her id; null: not known, a warthog of the spawn egg or one grown before births). */
    @Nullable
    java.util.UUID motherId;
    /** A newborn stays below till this game time (-1: not kept below). */
    long nestUntil = -1L;
    /** The day (the shared clock's) a boar last visited a sow. */
    long visitedDay = -1L;
    /** Whether its burrow holds newborns kept below (looked at once a second, since this tick). */
    boolean nursery;
    int nurseryAt = -1;

    /** Ticks until her litter is due (-1: none). */
    public int carryingLeft() {
        return carrying;
    }

    /** Sets her litter due in this many ticks (-1: none; tests and commands). */
    public void setCarrying(int ticks) {
        carrying = ticks;
    }

    /** Tells it its mother (new land's litters, tests). */
    public void setMother(@Nullable java.util.UUID mother) {
        motherId = mother;
    }

    /** Its mother's id (null: not known). */
    @Nullable
    public java.util.UUID motherId() {
        return motherId;
    }

    /** Whether it is a newborn kept below in its burrow now. */
    public boolean nestling() {
        return WarthogBirths.nestling(this);
    }

    /** Whether she is the one of her family who breeds (the leading sow). */
    public boolean breeder() {
        return WarthogBirths.breeder(this);
    }

    /** Her litter born now (tests and the command), where she is; the piglets born. */
    public List<WarthogEntity> giveBirthNow() {
        return level() instanceof net.minecraft.server.level.ServerLevel level ? WarthogBirths.giveBirth(this, level) : List.of();
    }

    /**
     * A young one's mother: its own mother if she is alive in its family, else the nearest grown female of its family (an
     * orphan taken in, as real sows do); null when grown, or none left.
     */
    @Nullable
    public WarthogEntity mother() {
        if (grownUp()) {
            return null;
        }
        if (motherId != null) {
            for (WarthogEntity w : family()) {
                if (w.isAlive() && w.grownUp() && motherId.equals(w.getUUID())) {
                    return w;
                }
            }
        }
        for (WarthogEntity w : family()) {
            if (w.isAlive() && w.grownUp() && !w.life.isMale()) {
                return w;
            }
        }
        return null;
    }

    /**
     * A young one that never knew its mother takes the one grown female of its family for her: the litters laid with new land
     * before 2026-12-21 were written down before they were told (review R20-12). With two or more nobody can tell.
     */
    private void knowMother() {
        WarthogEntity only = null;
        for (WarthogEntity w : family()) {
            if (w.isAlive() && w.grownUp() && !w.life.isMale()) {
                if (only != null) {
                    return;
                }
                only = w;
            }
        }
        if (only != null) {
            motherId = only.getUUID();
        }
    }

    /** Its health at its size (a piglet's its size of a boar's, at least 4). */
    public void fitHealth() {
        var max = getAttribute(Attributes.MAX_HEALTH);
        if (max == null) {
            return;
        }
        double want = Math.max(4.0, Math.round(FULL_HEALTH * getScale()));
        if (Math.abs(max.getBaseValue() - want) >= 0.5) {
            float share = getHealth() / getMaxHealth();
            max.setBaseValue(want);
            setHealth((float) (want * share));
        }
    }

    @Override
    public void grew() {
        fitHealth();
        if (motherId == null && !grownUp()) {
            knowMother();
        }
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

    /** A doing whose clip plays once (its clip file says so: the ways down and up, the little things, the tusks). */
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

    /**
     * Asks for a doing: its clip map walks the way there (up first, then down, then the clip, each way played out). True
     * once it is on it.
     */
    boolean want(byte doing) {
        byte d = doing();
        String next = clipMap.toward(DOING_CLIPS[d], playedOut(), DOING_CLIPS[doing]);
        setDoing(doingOf(next));
        return doing() == doing;
    }

    /**
     * Asks to stand: from kneeling, wallowing or lying its way up first (each way played out). True once it stands; a
     * standing clip of its own (grazing standing, drinking, its alert, a little thing) goes on.
     */
    boolean standUp() {
        String way = clipMap.way(DOING_CLIPS[doing()], playedOut(), ClipMap.STANDING);
        if (way != null) {
            setDoing(doingOf(way));
            return false;
        }
        return true;
    }

    /**
     * Asks to be on its feet to move off: standing ({@link #standUp}), and a standing clip of its own gives way at once
     * (its tusks play out). True once it may move.
     */
    boolean onFeet() {
        if (!standUp()) {
            return false;
        }
        byte d = doing();
        if (d == THREAT_CHARGE || d == TUSK_GORE) {
            return playedOut();                              // its tusks play out
        }
        if (d != CALM) {
            setDoing(CALM);
        }
        return true;
    }

    /**
     * Asks to stand still: standing ({@link #standUp}), a standing loop (grazing standing, drinking, its alert) stopped,
     * a one-shot (a sniff, an ear flick) let play out. True once it stands.
     */
    boolean standStill() {
        if (!standUp()) {
            return false;
        }
        byte d = doing();
        if (d != CALM && !oneShot(d)) {
            setDoing(CALM);
        }
        return true;
    }

    /** Whether it is down on its knees, in a wallow or lying (on the way down or up too). */
    public boolean down() {
        String clip = DOING_CLIPS[doing()];
        return !clipMap.startsIn(clip).equals(ClipMap.STANDING) || !clipMap.endsIn(clip).equals(ClipMap.STANDING);
    }

    /** Whether it is running from something now. */
    public boolean fleeing() {
        return tickCount < fleeUntil;
    }

    /**
     * Whether it is the time it is out (7:00 to 17:30: real warthogs come out after sunrise and are in before dark); while
     * its burrow holds newborns kept below, not the midday heat (11:00 to 14:00: the sow comes back to nurse, her family
     * with her).
     */
    public boolean outTime() {
        long t = dayTime();
        if (t >= MIDDAY_FROM && t < MIDDAY_TO && WarthogBirths.nursing(this)) {
            return false;                                    // newborns below: the family home for the midday heat
        }
        return t >= OUT_FROM && t < HOME_FROM;
    }

    /** Whether it is the midday heat (11:00 to 14:00): its wallow, or a rest in the shade. */
    public boolean middayTime() {
        long t = dayTime();
        return t >= MIDDAY_FROM && t < MIDDAY_TO;
    }

    static final long OUT_FROM = 1000L, HOME_FROM = 11500L, MIDDAY_FROM = 5000L, MIDDAY_TO = 8000L;

    /** The time of day by the one shared day clock (Minecraft's scale: 0 is 6:00, 1000 an hour). */
    long dayTime() {
        return com.antcolonies.colony.Colony.dayTimeAt(level(), blockPosition()) % 24000L;
    }

    /** The day it is (the shared clock's day count). */
    long day() {
        return com.antcolonies.colony.Colony.dayTimeAt(level(), blockPosition()) / 24000L;
    }

    /**
     * The speed setting (a share of its speed attribute, as routes take) that moves it this many blocks a second on level
     * land at its size: Minecraft squares it on land, so it moves (attribute x setting)^2 / 0.454 blocks a tick (the
     * otter's {@code speedFor}, measured there). A piglet goes its size of a grown one's pace, but never under 0.7 of it (a
     * piglet keeps up with its mother at a quicker step).
     */
    double speedFor(double blocksPerSecond) {
        double bps = blocksPerSecond * Mth.clamp(getScale(), 0.7, 1.1);
        return Math.sqrt(bps / 20.0 * 0.454) / getAttributeValue(Attributes.MOVEMENT_SPEED);
    }

    // --- what it fears ------------------------------------------------------------------------------------------------

    /**
     * How near it lets this come before it notices it (blocks; 0: never): a player standing up 12 (crouching 6), a lion 24
     * (one creeping 10, one frozen flat never), a crocodile or a monitor 8, a python 6. Spectators and the invisible are
     * never seen.
     */
    double noticeReach(Entity e) {
        if (!danger(e)) {
            return 0.0;
        }
        if (e instanceof AfricanElephantEntity elephant) {
            return elephant.scareReach() + 3.0;
        }
        if (e instanceof Player p) {
            return p.isCrouching() ? 6.0 : 12.0;
        }
        if (e instanceof LionEntity lion) {
            return lion.stalking() ? 10.0 : 24.0;
        }
        if (e instanceof RockPythonEntity) {
            return 6.0;
        }
        return 8.0;
    }

    /**
     * How near it lets this come before it runs (blocks): a player 7 (sprinting 12, crouching 3.5), a lion 16 (creeping 8),
     * a crocodile or a monitor 5, a python 4.
     */
    double fleeReach(Entity e) {
        if (!danger(e)) {
            return 0.0;
        }
        if (e instanceof AfricanElephantEntity elephant) {
            return elephant.scareReach();
        }
        if (e instanceof Player p) {
            return p.isSprinting() ? 12.0 : p.isCrouching() ? 3.5 : 7.0;
        }
        if (e instanceof LionEntity lion) {
            return lion.stalking() ? 8.0 : 16.0;
        }
        if (e instanceof RockPythonEntity) {
            return 4.0;
        }
        return 5.0;
    }

    /** Whether it fears this at all: players, lions, crocodiles, monitors and pythons. */
    static boolean danger(Entity e) {
        if (!e.isAlive() || e.isInvisible()) {
            return false;
        }
        if (e instanceof Player p) {
            return !p.isSpectator();
        }
        if (e instanceof LionEntity lion) {
            return !lion.frozen();
        }
        if (e instanceof RockPythonEntity python) {
            return !python.still();                          // a python lying still is not seen (its camouflage)
        }
        return e instanceof CrocodileEntity || e instanceof MonitorEntity || e instanceof AfricanElephantEntity elephant && elephant.scareReach() > 0.0;
    }

    private static double catchesEye(Entity seen, double distance, boolean moving) {
        if (danger(seen)) {
            boolean crouching = seen instanceof Player p && p.isCrouching();
            return distance < (crouching ? 6.0 : 12.0) ? 0.4 : 0;
        }
        return moving && !(seen instanceof WarthogEntity) && distance < 6.0 ? 1.0 : 0;
    }

    /**
     * Runs from this (or from where it was hit, {@code at}, when nothing can be named), its family with it: every one of
     * its family within 16 blocks that is not running already runs from the same (the real warthog's alarm grunt, the whole
     * family off at once).
     */
    public void flee(@Nullable Entity from, @Nullable Vec3 at) {
        startFleeing(from, at);
        for (WarthogEntity w : family()) {
            if (!w.fleeing() && w.distanceTo(this) < 16.0 && w.free()) {
                w.startFleeing(from, at);
            }
        }
    }

    void startFleeing(@Nullable Entity from, @Nullable Vec3 at) {
        fright = from;
        frightFrom = from != null ? from.position() : at;
        fleeUntil = tickCount + FLEE_TICKS;
        foe = null;
    }

    /** A flight runs at most this long (ticks; 24 blocks at its run take about 4.5 s), and it watches this long after. */
    static final int FLEE_TICKS = 160, WATCH_AFTER = 100;

    /** Turns its tusks on this (a player who hurt it, or hurt a piglet of its family) for a few seconds. */
    void turnOn(LivingEntity who) {
        foe = who;
        foeUntil = tickCount + FOE_TICKS;
        fleeUntil = tickCount;
    }

    /** Its tusks are turned on a foe this long at most (ticks): the paw and charge, the dash and the hook. */
    static final int FOE_TICKS = 100;

    @Override
    public boolean hurt(DamageSource source, float amount) {
        boolean hit = super.hurt(source, amount);
        if (!hit || level().isClientSide || led || duet.on() || den.rushing) {
            return hit;
        }
        // (a blow that kills it answers too, by its family: review R20-14)
        Entity by = source.getEntity();
        Vec3 at = by != null ? null : source.getSourcePosition() != null ? source.getSourcePosition() : position();
        Player p = by instanceof Player q && !q.isSpectator() && !q.isCreative() ? q : null;
        boolean below = den() != WarthogDen.OUT;
        if (!below && p != null && isAlive() && grownUp() && distanceTo(p) < 5.0) {
            if (foe == null) {
                turnOn(p);                                   // a grown one turns its tusks on who hurt it
            }
        } else if (below || foe == null || !isAlive()) {
            flee(by, at);
        }
        if (below) {
            wakeBelow(by, at, p);
        }
        if (p != null && !grownUp()) {
            WarthogEntity mother = mother();
            if (mother != null && mother.free() && mother.distanceTo(p) < 16.0 && mother.foe == null) {
                mother.turnOn(p);                            // its mother comes for who hurt her piglet
            }
        }
        return hit;
    }

    /** Struck in its burrow, or on a line in or out of it: every one of its family in there runs out (review R20-11). */
    private void wakeBelow(@Nullable Entity by, @Nullable Vec3 at, @Nullable Player striker) {
        List<WarthogEntity> all = new java.util.ArrayList<>(family());
        all.add(this);
        for (WarthogEntity w : all) {
            if (burrow != null && w.isAlive() && !w.led && w.den() != WarthogDen.OUT && burrow.equals(w.burrow)) {
                w.den.rushOut(w, burrow, by, at, striker);
            }
        }
    }

    /** How near its foe must be for its tusks to reach (blocks, centre to centre less the foe's half width): by its size. */
    double goreReach() {
        return GORE_REACH * Mth.clamp(getScale(), 0.5, 1.1);
    }

    /**
     * Its tusks' hook lands at its clip's hit tick on its foe if within {@link #goreReach}: {@link #GORE_DAMAGE}, a
     * knock up and back (a warthog's hook throws upward).
     */
    void goreLands() {
        LivingEntity f = foe;
        if (f == null || !f.isAlive() || distanceTo(f) > goreReach() + f.getBbWidth() * 0.5) {
            return;
        }
        float damage = (float) (GORE_DAMAGE * Mth.clamp(getScale(), 0.5, 1.1));
        if (f.hurt(damageSources().mobAttack(this), damage)) {
            Vec3 push = f.position().subtract(position()).multiply(1, 0, 1);
            push = push.lengthSqr() < 1.0E-4 ? Vec3.ZERO : push.normalize().scale(0.5);
            f.push(push.x, 0.3, push.z);
        }
    }

    // --- its body -----------------------------------------------------------------------------------------------------

    @Override
    public void tick() {
        super.tick();
        Duets.Step played = duet.tick();                // (on its duet's spot this tick, both sides: before the placement)
        placement.afterTick();
        double dx = getX() - xo, dz = getZ() - zo, moved = Math.sqrt(dx * dx + dz * dz);
        if (moved > 0.004) {
            // a start from standing takes its real first move (BUGS 486)
            stride = tickCount - movedTick > WALK_HOLD ? moved : stride + (moved - stride) * 0.5;
            movedTick = tickCount;
        }
        if (level().isClientSide) {
            attention.tick(this);
            tiltO = tilt;
            tilt += (slope(moved) - tilt) * 0.3F;
            return;
        }
        if (home == null) {
            WarthogEntity near = HomeGroup.nearestWithHome(this, WarthogEntity.class, HOME_FROM_MATE, WarthogEntity::home);
            home = near != null ? near.home : blockPosition();
            burrow = near != null ? near.burrow : null;
        }
        if (led) {
            return;
        }
        if (caught(played)) {
            return;
        }
        if (!isAlive()) {
            if (den() != WarthogDen.OUT) {
                setDeltaMovement(Vec3.ZERO);                 // dead in its burrow: it lies there
            }
            return;                                          // dead: no line, no birth, no hook of its tusks
        }
        den.tick(this);
        WarthogBirths.tick(this);
        if (!free()) {
            // on a line or asleep inside: its clips still lead on (down into lying, up to standing)
            if (oneShot(doing()) && playedOut()) {
                setDoing(doingOf(clipMap.after(DOING_CLIPS[doing()])));
            }
            return;
        }
        WarthogGoals.look(this);
        byte d = doing();
        // its tusks' hook lands at the clip's tick
        if (d == TUSK_GORE && clipTick() == GORE_HIT_TICK) {
            goreLands();
        }
        // a one-shot played out: what its clip map says it leads into (down into kneeling, wallowing or lying; the rest
        // back to standing)
        if (oneShot(d) && playedOut()) {
            setDoing(doingOf(clipMap.after(DOING_CLIPS[d])));
            d = doing();
        }
        // moving: a standing clip of its own gives way to its gait (down, it is never moved by its own goals)
        if (moved > 0.02 && !down() && d != CALM && d != THREAT_CHARGE && d != TUSK_GORE) {
            setDoing(CALM);
        }
    }

    /**
     * Caught in a python's duet (the server): while it plays it does nothing of its own. Cut short ({@code docs/plans/python-hunt.md}):
     * before it went limp in the coils it gets away hurt and runs; after, it dies where it lies. True while it is caught.
     */
    private boolean caught(Duets.Step played) {
        if (played == Duets.Step.ON) {
            caughtTick = duet.clipTick();
            caughtIn = duet.duet();
            Duets.Show s = duet.show();
            caughtBy = s == null ? null : level().getEntity(s.partner());
            return true;
        }
        Duets.Duet d = caughtIn;
        Entity by = caughtBy;
        int at = caughtTick;
        caughtTick = -1;
        caughtIn = null;
        caughtBy = null;
        if (played != Duets.Step.CUT || at < 0 || d == null) {
            return false;
        }
        int limp = Integer.MAX_VALUE;
        for (Duets.Beat b : d.beats()) {
            if (b.name().endsWith("_limp")) {
                limp = b.tick();
            }
        }
        net.minecraft.world.damagesource.DamageSource bite = by instanceof LivingEntity l ? damageSources().mobAttack(l) : damageSources().generic();
        if (at >= limp) {
            setDoing(REST);                                  // limp in the coils: it dies where it lies
            hurt(bite, Float.MAX_VALUE);
            return true;
        }
        hurt(bite, getMaxHealth() * 0.4F);
        if (isAlive() && !fleeing()) {
            flee(by, by == null ? position() : null);        // let go before it went limp: away, hurt
        }
        return false;
    }

    /** The slope it goes along (drawing only, degrees, nose up): on a line, the rise of its last move over its run along its heading. */
    private float slope(double moved) {
        byte where = den();
        if (where != WarthogDen.GOING && where != WarthogDen.BACKING) {
            return 0.0F;
        }
        double yaw = Math.toRadians(yBodyRot);
        double along = (getX() - xo) * -Math.sin(yaw) + (getZ() - zo) * Math.cos(yaw);
        if (moved < 0.01 || Math.abs(along) < 0.01) {
            return tilt;                                     // standing on the slope: as it was
        }
        return (float) Mth.clamp(Math.toDegrees(Math.atan((getY() - yo) / along)), -35.0, 35.0);
    }

    /** Whether it walks (drawing only): it moved within the last {@link #WALK_HOLD} ticks. */
    public boolean walking() {
        return tickCount - movedTick <= WALK_HOLD;
    }

    /** How fast it moved lately (blocks a tick, eased). */
    public double stride() {
        return stride;
    }

    /** Kept for good, as every animal laid with the land (never removed far from players). */
    @Override
    public boolean removeWhenFarAway(double distanceToClosestPlayer) {
        return false;
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double distanceSqr) {
        double reach = DRAW_DISTANCE * getViewScale();
        return distanceSqr < reach * reach;
    }

    /** Never pushed along while down (kneeling, wallowing, lying) or in its burrow: a family lying together stays put. */
    @Override
    public boolean isPushable() {
        return !down() && den() == WarthogDen.OUT && !placement.placed() && super.isPushable();
    }

    @Override
    public SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, MobSpawnType spawnType, @Nullable SpawnGroupData data) {
        SpawnGroupData out = super.finalizeSpawn(level, difficulty, spawnType, data);
        var follow = getAttribute(Attributes.FOLLOW_RANGE);
        if (follow != null) {
            follow.removeModifiers();                        // Minecraft's random bonus off: its reaches are rules
        }
        life.setUp(life.spawnsYoung(level.getRandom()), level.getRandom());
        life.apply();
        fitHealth();
        setHealth(getMaxHealth());
        return out;
    }

    /**
     * The death clip played to its end (lying already, it dies where it lies: {@code death_down}), its body stays as a
     * carcass, lying just so ({@link RemainsEntity.Kind#WARTHOG}). In deep water or down its burrow it goes after a second
     * more; held in a hunter's jaws or coils it is the hunter's to swallow.
     */
    @Override
    protected void tickDeath() {
        deathTime++;
        if (deathTime >= clips().ticks("death") + BLEND && level() instanceof net.minecraft.server.level.ServerLevel server && !isRemoved()
                && !isPassenger() && !duet.on() && den() == WarthogDen.OUT
                && getFluidHeight(net.minecraft.tags.FluidTags.WATER) < getBbHeight() * 0.5) {
            RemainsEntity body = RemainsEntity.leave(server, RemainsEntity.Kind.WARTHOG, position(), yBodyRot, getScale(), look().ordinal());
            if (body != null) {
                body.muddyAs(this);
            }
            remove(Entity.RemovalReason.KILLED);
            return;
        }
        if (deathTime >= clips().ticks("death") + BLEND + 20 && !level().isClientSide() && !isRemoved()) {
            level().broadcastEntityEvent(this, (byte) 60);
            remove(Entity.RemovalReason.KILLED);
        }
    }

    // --- saving -------------------------------------------------------------------------------------------------------

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        life.save(tag);
        if (home != null) {
            tag.put("Home", NbtUtils.writeBlockPos(home));
        }
        if (burrow != null) {
            tag.put("Burrow", burrow.save());
        }
        den.save(this, tag);
        tag.putLong("Wallowed", wallowedDay);
        tag.putLong("Drank", drankDay);
        tag.putInt("Carrying", carrying);
        if (motherId != null) {
            tag.putUUID("Mother", motherId);
        }
        if (nestUntil >= 0) {
            tag.putLong("NestUntil", nestUntil);
        }
        tag.putLong("Visited", visitedDay);
        if (led) {
            tag.putBoolean("Led", true);
        }
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        life.load(tag);
        home = NbtUtils.readBlockPos(tag, "Home").orElse(null);
        burrow = tag.contains("Burrow") ? WarthogBurrow.Site.load(tag.getCompound("Burrow")) : null;
        wallowedDay = tag.contains("Wallowed") ? tag.getLong("Wallowed") : -1;
        drankDay = tag.contains("Drank") ? tag.getLong("Drank") : -1;
        carrying = tag.contains("Carrying") ? tag.getInt("Carrying") : -1;
        motherId = tag.hasUUID("Mother") ? tag.getUUID("Mother") : null;
        nestUntil = tag.contains("NestUntil") ? tag.getLong("NestUntil") : -1L;
        visitedDay = tag.contains("Visited") ? tag.getLong("Visited") : -1L;
        led = tag.getBoolean("Led");
        den.load(this, tag);
        life.apply();
    }

    /** For the in-game camera's recordings: its doing, its look, what it watches and runs from, its home. */
    @Override
    public void filmFacts(java.util.Map<String, Object> out) {
        out.put("doing", DOING_CLIPS[Mth.clamp(doing(), 0, DOING_CLIPS.length - 1)]);
        out.put("doing_for", doingFor());
        out.put("look", look().name().toLowerCase(java.util.Locale.ROOT));
        Duets.Duet playing = duet.duet();
        out.put("duet", playing == null ? "none" : playing.name());
        if (playing != null) {
            out.put("duet_tick", duet.clipTick());
        }
        out.put("lured", luredBy != null);
        out.put("wary", wary == null ? "" : wary.getType().toShortString() + " " + wary.getId());
        out.put("fleeing", fleeing());
        out.put("home", home == null ? "" : home.toShortString());
        out.put("burrow", burrow == null ? "" : burrow.origin().toShortString() + " " + burrow.facing().getSerializedName());
        out.put("den", den());
        out.put("carrying", carrying);
        out.put("nestling", nestling());
        out.put("tilt", tilt);
    }

    /** For game tests: ticks on its doing, what it is wary of, who it has turned on. */
    public int doingForTests() {
        return doingFor();
    }

    @Nullable
    public Entity waryForTests() {
        return wary;
    }

    @Nullable
    public LivingEntity foeForTests() {
        return foe;
    }

    /** What it is about, for tests' messages. */
    public String about() {
        var p = getNavigation().getPath();
        return look().name().toLowerCase(java.util.Locale.ROOT) + " doing " + DOING_CLIPS[Mth.clamp(doing(), 0, DOING_CLIPS.length - 1)]
                + " for " + doingFor() + ", wary " + (wary == null ? "-" : wary.getName().getString() + " at " + String.format("%.1f", distanceTo(wary)))
                + ", fleeing " + fleeing() + ", foe " + (foe == null ? "-" : foe.getName().getString()) + ", home " + home
                + ", at " + blockPosition() + ", route " + (p == null ? "none" : p.getNextNodeIndex() + "/" + p.getNodeCount() + " to " + p.getTarget())
                + ", day " + dayTime();
    }

    // --- sounds (vanilla ones: a hog's grunts and squeals) ------------------------------------------------------------

    /** Its grunts; asleep in its burrow, snoring under your feet (a fox's sleep, low: my pick until sounds of its own). */
    @Override
    protected SoundEvent getAmbientSound() {
        if (den() == WarthogDen.INSIDE && down()) {
            return SoundEvents.FOX_SLEEP;
        }
        return down() ? null : SoundEvents.HOGLIN_AMBIENT;
    }

    @Override
    public int getAmbientSoundInterval() {
        return den() == WarthogDen.INSIDE ? 120 : 400;
    }

    /** The warning snort at the burrow's mouth (a hoglin's grunt, loud and short; my pick until sounds of its own). */
    void snort() {
        playSound(SoundEvents.HOGLIN_AMBIENT, 1.0F, 1.3F);
    }

    /** The squeal of its charge out of the burrow. */
    void squeal() {
        playSound(SoundEvents.HOGLIN_ANGRY, 1.2F, 1.2F);
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.PIG_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.PIG_DEATH;
    }

    @Override
    protected float getSoundVolume() {
        return 0.6F;
    }

    @Override
    public float getVoicePitch() {
        return (grownUp() ? 0.7F : 1.4F) + (random.nextFloat() - 0.5F) * 0.1F;
    }

    @Override
    protected void playStepSound(BlockPos pos, BlockState state) {
        playSound(SoundEvents.PIG_STEP, 0.12F, 1.0F);
    }

    // --- clips --------------------------------------------------------------------------------------------------------

    /** Its clips as its clip file says them (each one's length and whether it loops). Every look plays the same file. */
    static Clips clips() {
        return Clips.of(WarthogEntity.class, com.antcolonies.savanna.SavannaMod.MODID, "warthog");
    }

    /** Clips named by the film camera ({@code film:<clip>}, played looped). */
    private static final java.util.Map<String, RawAnimation> FILM_CLIPS = new java.util.concurrent.ConcurrentHashMap<>();
    private static final RawAnimation IDLE = RawAnimation.begin().thenLoop("idle");
    private static final RawAnimation DEATH = RawAnimation.begin().thenPlayAndHold("death");
    private static final RawAnimation DEATH_DOWN = RawAnimation.begin().thenPlayAndHold("death_down");
    private static final java.util.Map<String, RawAnimation> DUET_CLIPS = new java.util.concurrent.ConcurrentHashMap<>();

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        SteadyController<WarthogEntity> body = new SteadyController<>(this, "body", BLEND, this::animate);
        body.clock((warthog, clip, tick) -> warthog.duet.clock(clip, tick));     // its duet's clip at the duet's moment
        body.setCustomInstructionKeyframeHandler(note -> {
        });         // (the duet clip's stage note is for the tools only)
        controllers.add(body);
    }

    /** How fast its looping clips play: 0.92 to 1.08 of their speed, fixed for each warthog, so a family never breathes in step. */
    public double loopRate() {
        long bits = getUUID().getLeastSignificantBits() ^ getUUID().getMostSignificantBits();
        return 0.92 + 0.16 * (Math.floorMod(bits, 1000L) / 999.0);
    }

    /**
     * The size its gaits are judged at: its drawn model's size times its legs' share of a boar's (a piglet's short legs
     * step quicker than a boar's played small).
     */
    double strideSize() {
        Look l = look();
        return getScale() * MODEL_SCALE / l.share * l.legs;
    }

    private PlayState animate(AnimationState<WarthogEntity> state) {
        AnimationController<WarthogEntity> player = state.getController();
        player.setAnimationSpeed(1.0);
        Component film = getCustomName();
        if (film != null && film.getString().startsWith("film:")) {
            return state.setAndContinue(FILM_CLIPS.computeIfAbsent(film.getString().substring(5), c -> RawAnimation.begin().thenLoop(c)));
        }
        if (isDeadOrDying()) {
            return state.setAndContinue(down() ? DEATH_DOWN : DEATH);     // down already: it dies where it lies
        }
        String duetClip = duet.clip();
        if (duetClip != null) {                         // caught: the duet wins over everything else it does
            return state.setAndContinue(DUET_CLIPS.computeIfAbsent(duetClip, n -> RawAnimation.begin().thenPlayAndHold(n)));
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
        if (den() == WarthogDen.BACKING) {
            // backing into its burrow: its walk played backwards at its stride's pace (Neon's back_in to come)
            Gaits.Gait walk = gaits.of("walk");
            player.setAnimationSpeed(-walk.rate(Gaits.perSize(Math.max(stride, 0.03), strideSize())));
            return state.setAndContinue(walk.loop());
        }
        if (walking()) {
            // its gait by how fast it goes, each clip's pace following its stride so its hooves never slide
            double s = Gaits.perSize(stride, strideSize());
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
