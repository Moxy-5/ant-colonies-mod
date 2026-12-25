package com.antcolonies.savanna.animal;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import javax.annotation.Nullable;

import com.antcolonies.animal.AnimalLife;
import com.antcolonies.animal.Attention;
import com.antcolonies.animal.HasLife;
import com.antcolonies.animal.LifeStage;
import com.antcolonies.animal.RoomToBreed;
import com.antcolonies.animal.TrueFloors;
import com.antcolonies.entity.body.BlockMoves;
import com.antcolonies.entity.body.BodyPlans;
import com.antcolonies.entity.body.ClipMap;
import com.antcolonies.entity.body.Duets;
import com.antcolonies.entity.body.Placement;
import com.antcolonies.entity.body.Clips;
import com.antcolonies.entity.body.GaitShift;
import com.antcolonies.entity.body.Gaits;
import com.antcolonies.entity.body.MoveRider;
import com.antcolonies.entity.body.SteadyController;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.Pose;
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
 * The impala (M9 savanna land animals, 2026-12-04, {@code docs/plans/impala-game.md}; Neon's three models, two coats each
 * and 23 clips, {@code docs/handoff/impala.md}). Animals are fun first: inspired by the real impala (<i>Aepyceros
 * melampus</i>), every number my pick.
 * <p>
 * One kind, three looks by age and sex ({@link #look}): a fawn the fawn's model, a teen the ewe's (a young ram the ram's,
 * his horns drawn small), a grown one by its sex. Drawn at Neon's own size (the user, 2026-12-04: "skinny and tall thats
 * perfect"): a grown one at its model's size times its own size (0.95 to 1.05), a fawn on its small model, so a newborn
 * is drawn at the fawn model's size and grows to the ewe's model as a teen ({@link Look#share}). Its coat is look A or B
 * ({@link #coat}), kept for good; a fawn wears its mother's.
 * <p>
 * A herd is the impala sharing a home ({@link HomeGroup}), led by its lead ewe ({@link #leader}); its day is
 * {@link ImpalaGoals}': grazing with one head always up, water at late morning with a watcher, the midday shade in turns,
 * the night in the open; whoever sees danger first snorts, the herd watches, and when it comes on the herd explodes (each
 * its own way, high bounds first, then a gallop) and meets again on the far side ({@link #flee}). It never fights.
 * <p>
 * Step 2 (2026-12-06): herds laid with new land ({@code worldgen/ImpalaHerds}); births ({@link #breed}: a ewe with a grown
 * ram of her herd near carries 3 days and drops her fawn at the midday rest); the newborn lies hidden its first day
 * ({@link #hidden}) while its mother keeps near ({@link #tether}) and comes to it now and then ({@link #nursing}); young
 * rams leave as teens for a bachelor herd ({@link #leaveForBachelors}), their horns growing through their teen days
 * ({@link #horns}). The cheetah hunts it ({@link CheetahHunt}, 2026-12-21).
 */
public class ImpalaEntity extends PathfinderMob implements GeoEntity, HasLife, Duets.Dancer, com.antcolonies.debug.FilmFacts {
    /** What it is doing (synced). Calm is standing, or moving in its gait. */
    public static final byte CALM = 0, MOOD_ALERT = 1, EAR_FLICK = 2, SNORT_ALARM = 3, GRAZE_DOWN = 4, GRAZE_LOOP = 5,
            GRAZE_UP = 6, DRINK = 7, REST_DOWN = 8, REST = 9, REST_UP = 10, HORN_BUTT = 11, SPAR_LOCK = 12;
    /** Each doing's clip, by its number (calm: standing, {@code idle}). */
    static final String[] DOING_CLIPS = {"idle", "mood_alert", "ear_flick", "snort_alarm", "graze_down", "graze_loop",
            "graze_up", "drink", "rest_down", "rest", "rest_up", "horn_butt", "spar_lock"};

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
     * Its looks: each model, the size it is drawn at over the impala's own size ({@code share}: the ram's and the ewe's
     * models at their own size, the fawn's small model made at a fawn's size, 0.6 of a grown one: its body 0.77 blocks to
     * the ewe's 1.28), its legs' share of the ram's (measured on the geos 2026-12-04, shoulder pivot to hoof), and its box
     * at its model's own size (Neon's card: the ram 0.9 by 1.6, the ewe 0.8 by 1.5; the fawn 0.5 by 0.95, my pick; the
     * horns outside it, as the buffalo's).
     */
    public enum Look {
        RAM("impala", 1.0, 1.0, 0.9F, 1.6F), EWE("impala_female", 1.0, 0.943, 0.8F, 1.5F), FAWN("impala_fawn", 0.6, 0.642, 0.5F, 0.95F);

        public final String model;
        public final double share, legs;
        public final float width, height;

        Look(String model, double share, double legs, float width, float height) {
            this.model = model;
            this.share = share;
            this.legs = legs;
            this.width = width;
            this.height = height;
        }
    }

    /** Its coats (Neon's two, the user's pick "both, random"): A the natural tan, B the golden. */
    public static final byte COAT_A = 0, COAT_B = 1;

    /** The models are made at real sizes (16 px a block) and drawn at that (the user, 2026-12-04). */
    public static final float MODEL_SCALE = 1.0F;
    /**
     * The clips' blend (ticks): GeckoLib eases from one clip into the next this long, then plays the new one from its start.
     * Read by {@code tools/clip_check.py} (its plan's {@code checks.blend}).
     */
    public static final int BLEND = 5;
    /** Drawn this far off (blocks), so a herd is seen across the plain (Minecraft would draw its box to about 80). */
    static final double DRAW_DISTANCE = 96.0;
    /** It moved within this many ticks: it is drawn in its gait. */
    static final int WALK_HOLD = 3;
    /**
     * Its paces on level land (blocks a second): stepping on while grazing (the walk clip at 0.64), walking (the walk
     * clip's own 1.25), trotting (the trot's 2.5), the flight's high bounds (the pronk clip at 1.43: a bound about every
     * 11 ticks) and its gallop (the gallop clip at 1.95; a sprinting player runs 5.6, a charging lioness about 7.5).
     */
    public static final double GRAZE_PACE = 0.8, WALK_PACE = 1.25, TROT_PACE = 2.5, PRONK_PACE = 5.0, GALLOP_PACE = 7.8;
    /** Its fastest gait clip's top speed at its made-for pace (the gallop's 4 blocks a second played at most 2 times). */
    static final double LEGS_TOP = 8.0;
    /** It turns at most this much a tick (degrees): an impala is quick on its feet (the warthog's 30). */
    static final float MAX_TURN = 45.0F;
    /** A herd's mates are found this far off (blocks); one from a spawn egg joins the herd of the nearest impala within the second. */
    static final double HERD_REACH = 64.0, HOME_FROM_MATE = 16.0;
    /** A grown ram's health at size 1 (7 hearts); a ewe's 0.86 of that, a fawn its size of it. */
    static final double FULL_HEALTH = 14.0;
    /** The snort's peak and the stamp in {@code snort_alarm} (clip ticks, Neon's card). */
    static final int SNORT_TICK = 13, STAMP_TICK = 14;
    /** A young ram's horns are drawn this big as a teen (real horns grow over a year or two). */
    public static final float TEEN_HORNS = 0.45F;

    private static final EntityDataAccessor<Byte> DATA_DOING = SynchedEntityData.defineId(ImpalaEntity.class, EntityDataSerializers.BYTE);
    /** Counted up at every doing started, so the same one-shot started again plays from its start. */
    private static final EntityDataAccessor<Integer> DATA_DOING_ID = SynchedEntityData.defineId(ImpalaEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Byte> DATA_LIFE = AnimalLife.dataFor(ImpalaEntity.class);
    private static final EntityDataAccessor<Byte> DATA_COAT = SynchedEntityData.defineId(ImpalaEntity.class, EntityDataSerializers.BYTE);
    /** Whether it bounds high now (the flight's first bounds: its gait drawn as {@code pronk}). */
    private static final EntityDataAccessor<Boolean> DATA_PRONK = SynchedEntityData.defineId(ImpalaEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<CompoundTag> DATA_MOVE = SynchedEntityData.defineId(ImpalaEntity.class, EntityDataSerializers.COMPOUND_TAG);
    /** A young ram's horns, drawn this share of full (0 to 255: {@link #TEEN_HORNS} at the start of his teen days, full grown). */
    private static final EntityDataAccessor<Byte> DATA_HORNS = SynchedEntityData.defineId(ImpalaEntity.class, EntityDataSerializers.BYTE);

    /** The spar it plays with another ram now ({@link Duets.Show}; empty: none). */
    private static final EntityDataAccessor<CompoundTag> DATA_DUET = SynchedEntityData.defineId(ImpalaEntity.class, EntityDataSerializers.COMPOUND_TAG);
    /** The rams' spars (step 3, part A: {@code tools/impala_spar.py}, Neon's horn butt and locked push on one stage). */
    public static final Duets DUETS = Duets.of(ImpalaEntity.class, com.antcolonies.savanna.SavannaMod.MODID, "impala");
    /** The cheetah's hunts, in which it is the prey ({@code docs/plans/cheetah.md}): read here so every screen has them. */
    private static final Duets HUNTS = CheetahEntity.DUETS;
    /** The lioness's, the same ({@link LionAmbush}). */
    private static final Duets LION_HUNTS = LionEntity.HUNT_DUETS;
    /** Where the lions feed on its body ({@code tools/spots.py}, its body plan's spots). */
    public static final com.antcolonies.entity.body.Spots SPOTS = com.antcolonies.entity.body.Spots.of(ImpalaEntity.class,
            com.antcolonies.savanna.SavannaMod.MODID, "impala");
    final Placement placement = new Placement(this);
    private final Duets.Player duet = new Duets.Player(this, DUETS, DATA_DUET, placement);

    /** Its block moves (Neon's {@code up} and {@code down} at a walk; the running ones wait for step 2). */
    public static final BlockMoves MOVES = BlockMoves.of(ImpalaEntity.class, com.antcolonies.savanna.SavannaMod.MODID, "impala");

    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    private final AnimalLife life;
    /** Its gaits (walk, trot, gallop, and the pronk apart) from its body plan, and its clip map (grazing, lying). */
    final Gaits gaits = BodyPlans.gaitsOf("impala");
    final ClipMap clipMap = BodyPlans.clipMapOf("impala");
    /** The gait drawn (client): a change waits for the stride's matching moment. */
    private final GaitShift gaitShift = new GaitShift();
    /**
     * Rides it up and down a block: at a walk Neon's {@code up} and {@code down} (1.25 s each), at a trot its running
     * {@code up_fast} and {@code down_fast} (0.8 s, 2.3 blocks a second: its trot's pace; step 2, part C), taken from
     * the trot's start in its gait table on; a gallop keeps Minecraft's own step ({@link #mayStartMove}). Its body 0.86
     * blocks ahead of its box's middle to the muzzle, 0.76 behind to the rump and 1.9 tall at the head (the ram's geo,
     * measured 2026-12-04), its hooves 2.4 px out; fawns and teens (under 0.9) take Minecraft's own step.
     */
    private final MoveRider rider = new MoveRider(this, new MoveRider.Setup(MOVES, DATA_MOVE)
            .edge(MoveRider.Edge.UP, "up").edge(MoveRider.Edge.DOWN, "down")
            .edge(MoveRider.Edge.RUN_UP, "up_fast").edge(MoveRider.Edge.RUN_DOWN, "down_fast").run(gaits.of("trot").from())
            .modelScale(MODEL_SCALE).feetOut(2.4).body(0.86, 0.76, 1.9).smallest(0.9));

    /** The game tick its doing started. */
    int doingSince;
    /** The last tick it moved, and how far a tick, eased (for the clips). */
    private int movedTick = -100;
    private double stride;
    /** Drawing only: the doing whose clip was last started. */
    private int shownDoingId = -1;
    /** Whether its coat has been picked (the first server tick: a fawn takes its mother's). */
    private boolean coatSet;

    /** Its herd's home (where its herd belongs: where it first came, or its herd's). */
    @Nullable
    BlockPos home;
    /** A fawn's mother (kept through saves; null: grown, or not found yet). */
    @Nullable
    UUID motherId;
    /** What it is wary of now (noticed within its reach, or a herd mate's snort), and what it runs from (null: nothing). */
    @Nullable
    Entity wary;
    @Nullable
    Entity fright;
    /** Where it was frightened from (what it ran from, or where a hit came from), and until when it runs (its tick). */
    @Nullable
    Vec3 frightFrom;
    int fleeUntil;
    /** The flight: its own way (degrees, Minecraft's yaw), its high bounds before the gallop (2 to 4), where the herd meets again. */
    float fleeYaw;
    int bounds;
    @Nullable
    Vec3 meet;
    /** The last tick it noticed a danger, until when it stands watching (its ticks). */
    int waryLast = -1000, watchUntil;
    /** A herd mate's alarm heard: what it snorted at and when (its tick). */
    @Nullable
    Entity alarm;
    int alarmAt = -1000;
    /** When it last snorted (its tick), and whether a snort is due once it stands. */
    int snortedAt = -1000;
    boolean snortDue;
    /** The day (the world's day count) it last drank. */
    long drankDay = -1;
    /** Whether it stands at the water's edge in its drink now (for its mates' turns). */
    boolean atWater;
    /**
     * When its head went down (the world's game time, so mates compare; -1: head up), and until when it stands watching
     * for its herd (its own tick; -1: not on watch).
     */
    int headDownSince = -1, watchingUntil = -1;

    /** Whether it stands watching for its herd and its watch is over: it wants its head down again once another is up. */
    boolean watchDone() {
        return watchingUntil >= 0 && tickCount >= watchingUntil;
    }
    /** Whether rain fell on it last tick (an ear flick when it starts). */
    boolean wasRainedOn;
    /** The leader's choices for its herd, each for one day: where they drink, where they rest at midday, where they sleep. */
    @Nullable
    BlockPos[] herdWater;
    @Nullable
    BlockPos herdShade, nightSpot;
    long waterDay = -1, shadeDay = -1, nightDay = -1;
    /** Led by a game test or the film camera ("Led:1b"): its own goals are off, so only where it is sent moves it. */
    public boolean led;

    // the rams (step 3, ImpalaRams)
    /** The spar it is in now (both rams hold the same one; null: none). */
    @Nullable
    ImpalaRams.Spar spar;
    /** A herd ram's: the rival he goes to see off now, the ewe he herds now, and when he last herded one (his ticks). */
    @Nullable
    ImpalaEntity rival, herding;
    int herdedAt = -100000;
    /** A ram seen off: by whom, how ({@link ImpalaRams.GiveWayGoal}'s stand, trot or gallop) and since when (its ticks). */
    @Nullable
    ImpalaEntity seenOffBy;
    byte offMode;
    int offSince;
    /** The day it was last seen off (a bachelor keeps away from that herd the rest of it), and the day it last sparred in play. */
    long keepAwayDay = -1, sparDay = -1;
    /** A ewe herded back: until when she trots back to her spot (her ticks; -1: not herded). */
    int herdedUntil = -1;
    /** A bachelor leader's visit this afternoon (where it grazes toward; null: none), and when it was last looked for. */
    @Nullable
    Vec3 visit;
    int visitAt = -1000;

    /**
     * Where its eyes go (drawn only, {@code client/ImpalaModel}): what it is wary of, by the same reaches as its mind's,
     * else anything stirring within 8 blocks (an impala's ears and eyes are always on the move). My picks.
     */
    public final Attention attention = new Attention(24.0, ImpalaEntity::catchesEye);

    public ImpalaEntity(EntityType<? extends ImpalaEntity> type, Level level) {
        super(type, level);
        life = new AnimalLife(this, DATA_LIFE);
        moveControl = new HeavyTurn(this, MAX_TURN, new RunUp(this, 1.3, () -> 5.7, 6.3,
                () -> doing() == CALM && !duet.on()));   // (a real impala's, measured)
    }

    public static AttributeSupplier.Builder createAttributes() {
        return PathfinderMob.createMobAttributes().add(Attributes.MAX_HEALTH, FULL_HEALTH).add(Attributes.MOVEMENT_SPEED, 0.3)
                .add(Attributes.STEP_HEIGHT, 1.0).add(Attributes.FOLLOW_RANGE, 40.0);
    }

    /** Minecraft's ground route finder reading a square's floor truly: no route onto a root step on a block (BUGS 567). */
    @Override
    protected PathNavigation createNavigation(Level level) {
        return TrueFloors.ground(this, level);
    }

    @Override
    protected void registerGoals() {
        ImpalaGoals.register(this, goalSelector);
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
        builder.define(DATA_COAT, COAT_A);
        builder.define(DATA_PRONK, false);
        builder.define(DATA_HORNS, (byte) -1);
        MoveRider.define(builder, DATA_MOVE);
        Duets.Player.define(builder, DATA_DUET);
    }

    /** Its spar's player (both sides). */
    @Override
    public Duets.Player duet() {
        return duet;
    }

    /** A new look (grown into the ewe's or the ram's model) takes its own box. */
    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (DATA_LIFE.equals(key)) {
            refreshDimensions();
        }
    }

    /** Its look's box at its drawn size (Minecraft scales the type's box by its size; the look's share is undone here). */
    @Override
    protected EntityDimensions getDefaultDimensions(Pose pose) {
        if (life == null) {
            return super.getDefaultDimensions(pose);         // (asked while it is still being made)
        }
        Look l = look();
        float k = (float) (MODEL_SCALE / l.share);
        return EntityDimensions.scalable(l.width * k, l.height * k).withEyeHeight(l.height * k * 0.9F);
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

    /** Whether a block move may start: calm and grown, walking or trotting (galloping, bounding or fleeing: the old step). */
    private boolean mayStartMove() {
        return doing() == CALM && grownUp() && !fleeing() && !pronking() && !isDeadOrDying() && !duet.on() && spar == null
                && !"gallop".equals(gaits.pick(Gaits.perSize(stride, strideSize())).clip());
    }

    // --- who it is ----------------------------------------------------------------------------------------------------

    /** Its look (both sides): a fawn's while young; a teen ewe the ewe's, a teen ram the ram's (horns small); then by its sex. */
    public Look look() {
        return switch (life.stage()) {
            case YOUNG -> Look.FAWN;
            default -> life.isMale() ? Look.RAM : Look.EWE;
        };
    }

    /** Its coat ({@link #COAT_A} or {@link #COAT_B}, both sides). */
    public byte coat() {
        return entityData.get(DATA_COAT);
    }

    public void setCoat(byte coat) {
        entityData.set(DATA_COAT, coat);
        coatSet = true;
    }

    /** Whether it is grown (a fawn and a teen keep out of block moves; a fawn keeps to its mother). */
    public boolean grownUp() {
        return life.stage().grown();
    }

    /** Whether it is a fawn (it keeps to its mother and does as she does). */
    public boolean fawn() {
        return life.isYoung();
    }

    /** Its herd's home (null until it has one). */
    @Nullable
    public BlockPos home() {
        return home;
    }

    public void setHome(BlockPos home) {
        this.home = home.immutable();
    }

    /** Makes it this fawn's mother (laying a herd, a birth, tests). */
    public void adopt(ImpalaEntity fawn) {
        fawn.motherId = getUUID();
    }

    /**
     * Its herd: the living impala with its home within {@link #HERD_REACH}, nearest first (looked for again once a second:
     * many goals ask every tick).
     */
    /** Its herd looked for anew at once (a new home). */
    void refreshHerd() {
        herdAt = -1;
        leader = null;
    }

    public List<ImpalaEntity> herd() {
        if (herdAt < 0 || tickCount - herdAt >= 20 || tickCount < herdAt) {
            herdAt = tickCount;
            herd = HomeGroup.find(this, ImpalaEntity.class, home, ImpalaEntity::home, HERD_REACH);
            leader = null;
        }
        return herd;
    }

    private List<ImpalaEntity> herd = List.of();
    private int herdAt = -1;
    @Nullable
    private ImpalaEntity leader;

    /**
     * Its herd's leader (itself, perhaps): the lead ewe (the first grown ewe by id), else the first grown one (a bachelor
     * herd's first ram), else the first by id. Every mate works out the same one from its own list.
     */
    public ImpalaEntity leader() {
        List<ImpalaEntity> mates = herd();
        if (leader != null && leader.isAlive()) {
            return leader;
        }
        ImpalaEntity best = this;
        for (ImpalaEntity m : mates) {
            if (leads(m, best)) {
                best = m;
            }
        }
        leader = best;
        return best;
    }

    /** Whether {@code a} comes before {@code b} as leader: grown ewes first, then grown rams, then the young; then by id. */
    private static boolean leads(ImpalaEntity a, ImpalaEntity b) {
        int ra = a.leadClass(), rb = b.leadClass();
        return ra != rb ? ra < rb : a.getUUID().compareTo(b.getUUID()) < 0;
    }

    private int leadClass() {
        return grownUp() ? (life.isMale() ? 1 : 0) : 2;
    }

    /** Whether it leads its herd. */
    public boolean leads() {
        return leader() == this;
    }

    /** Its grown and teen herd mates (the fawns left out: they keep to their mothers). */
    List<ImpalaEntity> adultMates() {
        List<ImpalaEntity> out = new ArrayList<>();
        for (ImpalaEntity m : herd()) {
            if (!m.fawn()) {
                out.add(m);
            }
        }
        return out;
    }

    /**
     * Its place in its herd (the order its spots round a place, its share of the flight's fan and its turns go by): 0 the
     * leader, then 1, 2, ... by id among the other grown and teens; a fawn 1, 2, ... among the herd's fawns.
     */
    public int place() {
        ImpalaEntity lead = leader();
        if (lead == this) {
            return 0;
        }
        int p = 1;
        boolean f = fawn();
        for (ImpalaEntity m : herd()) {
            if (m != lead && m.fawn() == f && m.getUUID().compareTo(getUUID()) < 0) {
                p++;
            }
        }
        return p;
    }

    /** A fawn's keeping with its mother: whether it gets to her. */
    final com.antcolonies.animal.Nearing keeping = new com.antcolonies.animal.Nearing();

    /**
     * A fawn's mother: the grown ewe it was first found beside (the nearest of its herd then, kept through saves); null if
     * grown or none. Should she die, the nearest grown ewe of its herd takes it on (a fawn on its own is no game).
     */
    @Nullable
    public ImpalaEntity mother() {
        if (!fawn()) {
            return null;
        }
        List<ImpalaEntity> mates = herd();
        if (motherId != null) {
            for (ImpalaEntity m : mates) {
                if (m.getUUID().equals(motherId)) {
                    return m;
                }
            }
        }
        for (ImpalaEntity m : mates) {
            if (m.grownUp() && !m.life.isMale()) {
                motherId = m.getUUID();
                return m;
            }
        }
        return null;
    }

    /** Its health at its size (a ewe's 0.86 of a ram's, a fawn its size of a ewe's, at least 4). */
    public void fitHealth() {
        var max = getAttribute(Attributes.MAX_HEALTH);
        if (max == null) {
            return;
        }
        double want = Math.max(4.0, Math.round(FULL_HEALTH * getScale() * (life.isMale() ? 1.0 : 0.86)));
        if (Math.abs(max.getBaseValue() - want) >= 0.5) {
            float share = getHealth() / getMaxHealth();
            max.setBaseValue(want);
            setHealth((float) (want * share));
        }
    }

    @Override
    public void grew() {
        fitHealth();
        fitHorns();
        refreshDimensions();
    }

    /** How big its horns are drawn (both sides): a share of full, {@link #TEEN_HORNS} as a young ram turns teen, full grown. */
    public float horns() {
        return (entityData.get(DATA_HORNS) & 0xFF) / 255.0F;
    }

    /** Its horns for its age (server): a teen ram's grow from {@link #TEEN_HORNS} to full through his teen days. */
    void fitHorns() {
        float share = 1.0F;
        if (life.stage() == LifeStage.TEEN) {
            var n = life.numbers();
            float through = Mth.clamp((life.age() - n.youngTicks()) / (float) Math.max(1, n.teenTicks()), 0.0F, 1.0F);
            share = TEEN_HORNS + (1.0F - TEEN_HORNS) * through;
        } else if (life.stage() == LifeStage.YOUNG) {
            share = TEEN_HORNS;
        }
        byte b = (byte) Math.round(share * 255.0F);
        if (entityData.get(DATA_HORNS) != b) {
            entityData.set(DATA_HORNS, b);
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

    /** A doing whose clip plays once (its clip file says so: the ways down and up, the snort, a sip, the little things). */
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
     * Asks to stand: from grazing or lying its way up first (each way played out). True once it stands; a standing clip
     * of its own (its alert, a sip, a little thing) goes on.
     */
    boolean standUp() {
        String way = clipMap.way(DOING_CLIPS[doing()], playedOut(), ClipMap.STANDING);
        if (way != null) {
            setDoing(doingOf(way));
            return false;
        }
        return true;
    }

    /** Asks to be on its feet to move off: standing ({@link #standUp}), and a standing clip of its own gives way at once. */
    boolean onFeet() {
        if (!standUp()) {
            return false;
        }
        if (doing() != CALM) {
            setDoing(CALM);
        }
        return true;
    }

    /**
     * Asks to stand still: standing ({@link #standUp}), a standing loop (its alert) stopped, a one-shot (a sip, a snort,
     * an ear flick) let play out. True once it stands.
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

    /** Whether it is down grazing or lying (on the way down or up too). */
    public boolean down() {
        String clip = DOING_CLIPS[doing()];
        return !clipMap.startsIn(clip).equals(ClipMap.STANDING) || !clipMap.endsIn(clip).equals(ClipMap.STANDING);
    }

    /** Something rustled there: its head comes up and it turns to look, for so many ticks (its own mind; no alarm to the herd). */
    void hears(Vec3 at, int ticks) {
        rustle = at;
        rustleUntil = tickCount + ticks;
        watchUntil = Math.max(watchUntil, rustleUntil);
    }

    /** Where it heard a rustle just now, or null. */
    @Nullable
    Vec3 rustle() {
        return tickCount < rustleUntil ? rustle : null;
    }

    /** Tests: one held where it stands (led) turns to a rustle at once, as its own mind would have it do. */
    public void listenForTests() {
        if (rustle() != null) {
            float to = (float) (Mth.atan2(rustle.z - getZ(), rustle.x - getX()) * Mth.RAD_TO_DEG) - 90.0F;
            setYRot(to);
            yBodyRot = to;
            yHeadRot = to;
        }
    }

    @Nullable
    private Vec3 rustle;
    private int rustleUntil;

    /** Whether its head is down (grazing, on the way down, or a sip at the water): it sees little. Coming up it looks again. */
    public boolean headDown() {
        byte d = doing();
        return d == GRAZE_DOWN || d == GRAZE_LOOP || d == DRINK;
    }

    /** Whether it is running from something now. */
    public boolean fleeing() {
        return tickCount < fleeUntil;
    }

    /** Whether it bounds high now (both sides). */
    public boolean pronking() {
        return entityData.get(DATA_PRONK);
    }

    void setPronking(boolean on) {
        if (pronking() != on) {
            entityData.set(DATA_PRONK, on);
        }
    }

    /** Whether its own mind runs (not led, not in a cheetah's jaws). */
    boolean free() {
        return !led && !caught();
    }

    /** Whether a cheetah has it: it plays the prey's part of a hunting duet (both sides). */
    public boolean caught() {
        return duet.playing(HUNTS) || duet.playing(LION_HUNTS);
    }

    // --- its day ------------------------------------------------------------------------------------------------------

    /**
     * The day's times (Minecraft's scale: 0 is 6:00, 1000 an hour): water from 10:30, the midday shade from 11:30, both
     * over by 15:00; the night in the open from 18:30 to 6:00. My picks.
     */
    static final long DRINK_FROM = 4500L, SHADE_FROM = 5500L, MIDDAY_TO = 9000L, NIGHT_FROM = 12500L;

    /** Whether it is the night (18:30 to 6:00): in the open, lying, one standing at a time. */
    public boolean nightTime() {
        return dayTime() >= NIGHT_FROM;
    }

    /** The time of day by the one shared day clock. */
    long dayTime() {
        return com.antcolonies.colony.Colony.dayTimeAt(level(), blockPosition()) % 24000L;
    }

    /** The day it is (the shared clock's day count). */
    long day() {
        return com.antcolonies.colony.Colony.dayTimeAt(level(), blockPosition()) / 24000L;
    }

    /**
     * The speed setting (a share of its speed attribute, as routes take) that moves it this many blocks a second on level
     * land: Minecraft squares it on land, so it moves (attribute x setting)^2 / 0.454 blocks a tick (the otter's
     * {@code speedFor}). A herd moves as one: a fawn keeps up with a quicker stride, but never faster than its legs'
     * clips can carry it ({@link #legsTop}).
     */
    double speedFor(double blocksPerSecond) {
        double bps = Math.min(blocksPerSecond, legsTop());
        return Math.sqrt(bps / 20.0 * 0.454) / getAttributeValue(Attributes.MOVEMENT_SPEED);
    }

    /** The fastest it can go (blocks a second): its gallop clip at its top play speed, at its stride's size; run tired, that share of it. */
    double legsTop() {
        return LEGS_TOP * strideSize() * (tickCount < tiredUntil ? tired : 1.0);
    }

    /** Run down by a hunter that keeps after it: this share of its top speed is left, till nothing tells it so for a second. */
    private double tired = 1.0;
    private int tiredUntil;

    void tire(double left) {
        tired = left;
        tiredUntil = tickCount + 20;
    }

    // --- what it fears ------------------------------------------------------------------------------------------------

    /**
     * How near it lets this come before it notices it (blocks; 0: never): a lion 32 (one creeping crouched
     * only as {@link LionAmbush#seenWithin} says), a cheetah the same (creeping by {@link CheetahHunt#seenWithin}), a crocodile out of the water or with its eyes up 10, a python 6, a player 16 (crouching 6, sprinting 24).
     * Spectators and the invisible are never seen.
     */
    double noticeReach(Entity e) {
        if (!danger(e)) {
            return 0.0;
        }
        if (e instanceof AfricanElephantEntity elephant) {
            return elephant.scareReach() + 3.0;
        }
        if (e instanceof Player p) {
            return p.isCrouching() ? 6.0 : p.isSprinting() ? 24.0 : 16.0;
        }
        if (e instanceof LionEntity lion) {
            return lion.crouching() ? LionAmbush.seenWithin(this, lion) : 32.0;
        }
        if (e instanceof CheetahEntity cheetah) {
            return cheetah.stalking() ? CheetahHunt.seenWithin(this, cheetah) : 32.0;
        }
        if (e instanceof CrocodileEntity) {
            return 10.0;
        }
        return 6.0;
    }

    /**
     * How near it lets this come before the herd explodes (blocks): a lion 16 (galloping at them 24, creeping 8 at most, by {@link LionAmbush#seenWithin}), a player
     * 8 (sprinting 14, crouching 3), a cheetah 14 (chasing 24; stalking 5, or 2 while its own head is down), a crocodile 6,
     * a python 4.
     */
    double fleeReach(Entity e) {
        if (!danger(e)) {
            return 0.0;
        }
        if (e instanceof AfricanElephantEntity elephant) {
            return elephant.scareReach();
        }
        if (e instanceof Player p) {
            return p.isSprinting() ? 14.0 : p.isCrouching() ? 3.0 : 8.0;
        }
        if (e instanceof LionEntity lion) {
            return lion.galloping() ? 24.0 : lion.crouching() ? Math.min(8.0, LionAmbush.seenWithin(this, lion)) : 16.0;
        }
        if (e instanceof CheetahEntity cheetah) {
            return cheetah.chasing() ? 24.0 : !cheetah.stalking() ? 14.0 : headDown() ? 2.0 : 5.0;
        }
        if (e instanceof CrocodileEntity) {
            return 6.0;
        }
        return 4.0;
    }

    /**
     * Whether it fears this at all: players (not spectators: a creative player is run from too, as the warthog does), lions
     * (not cubs, nor one frozen flat), cheetahs, crocodiles not under water, and pythons.
     */
    static boolean danger(Entity e) {
        if (!e.isAlive() || e.isInvisible()) {
            return false;
        }
        if (e instanceof Player p) {
            return !p.isSpectator();
        }
        if (e instanceof LionEntity lion) {
            return !lion.isCub() && !lion.frozen();
        }
        if (e instanceof CrocodileEntity croc) {
            return !croc.isUnderWater();
        }
        return e instanceof RockPythonEntity || e instanceof CheetahEntity || e instanceof AfricanElephantEntity elephant && elephant.scareReach() > 0.0;
    }

    private static double catchesEye(Entity seen, double distance, boolean moving) {
        if (danger(seen)) {
            boolean crouching = seen instanceof Player p && p.isCrouching();
            return distance < (crouching ? 6.0 : 16.0) ? 0.4 : 0;
        }
        return moving && !(seen instanceof ImpalaEntity) && distance < 8.0 ? 1.0 : 0;
    }

    /**
     * A flight lasts at most this long (ticks: the bounds and gallop out take about 5 s, the trot back to the herd about
     * 12) unless the danger stays on its heels, and it watches this long after (20 s).
     */
    static final int FLEE_TICKS = 600, WATCH_AFTER = 400;
    /** Its explosion: each runs up to this far off straight away (degrees), this many ticks a bound, out this far (blocks). */
    static final double SPREAD = 70.0, SCATTER = 24.0, MEET_FAR = 40.0;
    static final int BOUND_TICKS = 11;
    /** Its herd within this many blocks of the one that explodes goes with it. */
    static final double EXPLODE_REACH = 24.0;

    /**
     * The explosion (the real impala's trick to baffle a hunter): it and every herd mate within {@link #EXPLODE_REACH} that
     * is not running already runs from the same, each its own way (up to {@link #SPREAD} degrees off straight away by its
     * place in the herd's order, never dice), 2 to 4 high bounds first, then a gallop out to {@link #SCATTER} blocks; then
     * they meet again {@link #MEET_FAR} beyond the herd's middle on the far side (the same spot for all).
     */
    public void flee(@Nullable Entity from, @Nullable Vec3 at) {
        Vec3 src = from != null ? from.position() : at != null ? at : position();
        List<ImpalaEntity> going = new ArrayList<>();
        going.add(this);
        for (ImpalaEntity m : herd()) {
            if (!m.fleeing() && m.free() && !m.hidden() && m.distanceTo(this) < EXPLODE_REACH) {
                going.add(m);
            }
        }
        double mx = 0, mz = 0;
        for (ImpalaEntity m : going) {
            mx += m.getX();
            mz += m.getZ();
        }
        mx /= going.size();
        mz /= going.size();
        Vec3 away = new Vec3(mx - src.x, 0, mz - src.z);
        if (away.lengthSqr() < 1.0E-4) {
            float yaw = getYRot() * Mth.DEG_TO_RAD;
            away = new Vec3(-Mth.sin(yaw), 0, Mth.cos(yaw));
        }
        away = away.normalize();
        // (dry ground: straight on, else the nearest way that is, never the middle of a river, review R20-9)
        Vec3 meetAt = ImpalaGoals.clearAhead(this, new Vec3(mx, getY(), mz),
                (float) (Mth.atan2(away.z, away.x) * Mth.RAD_TO_DEG) - 90.0F, MEET_FAR);
        for (ImpalaEntity m : going) {
            m.startFleeing(from, src, meetAt);
        }
    }

    private void startFleeing(@Nullable Entity from, Vec3 src, Vec3 meetAt) {
        ImpalaRams.endSpar(this);                            // a spar is over: the herd runs
        duet.cut();
        fright = from;
        frightFrom = src;
        fleeUntil = tickCount + FLEE_TICKS;
        meet = meetAt;
        int r = place();
        // its own way: straight away from the danger, turned by its place in the herd (the golden angle folded into
        // -SPREAD..SPREAD), so the herd fans out the same way every time from the same order
        double fold = (r * HomeGroup.GOLDEN_ANGLE / (Math.PI * 2.0)) % 1.0;
        double off = r == 0 ? 0.0 : -SPREAD + 2.0 * SPREAD * fold;
        float straight = (float) (Mth.atan2(getZ() - src.z, getX() - src.x) * Mth.RAD_TO_DEG) - 90.0F;
        fleeYaw = straight + (float) off;
        bounds = 2 + r % 3;
        byte d = doing();
        if (d == GRAZE_DOWN || d == GRAZE_LOOP || d == GRAZE_UP || d == DRINK) {
            setDoing(CALM);           // startled on its feet: its head snaps up in the blend and it goes at once (lying, it gets up first)
        }
        watchingUntil = -1;
        headDownSince = -1;
        atWater = false;
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        boolean hit = super.hurt(source, amount);
        if (hit && !level().isClientSide && isAlive() && free()) {
            endHiding();                                     // a hidden fawn found and hurt: up and away, its hiding over
            Entity by = source.getEntity();
            if (!fleeing() || by != null && fright == null) {
                flee(by, by == null ? (source.getSourcePosition() != null ? source.getSourcePosition() : position()) : null);
            }
        }
        return hit;
    }

    // --- births and growing up (step 2, part B) -------------------------------------------------------------------------

    /** How often a ewe looks to breed (ticks), how near a grown ram of her herd must be (blocks), how long she carries (3 days). */
    static final int BREED_LOOK = 200;
    static final double RAM_NEAR = 16.0;
    public static final int GESTATION = 72000;
    /** A newborn lies at its mother's left side, this far out at her size (blocks). */
    static final double BIRTH_SIDE = 0.9;
    /**
     * A newborn lies hidden this long (a game day: real impala fawns lie out in the grass their first days), at the nearest
     * tall grass or fern within {@link #HIDE_REACH} (else a short plant, else where it was born); only something within
     * {@link #BOLT_REACH} sends it up and running. Its mother keeps within {@link #TETHER} of it, and comes to it every
     * {@link #VISIT_EVERY} ticks (2 game hours) to stand with it {@link #NURSE_TICKS} (30 s). My picks.
     */
    public static final int HIDE_TICKS = 24000;
    static final int HIDE_REACH = 6;
    public static final double BOLT_REACH = 3.0, TETHER = 20.0;
    public static final int VISIT_EVERY = 2400, NURSE_TICKS = 600;
    /**
     * A young ram looks this often (ticks) for a bachelor herd to join, this far off at most (blocks: about one site
     * across), one of fewer than {@link #BACHELOR_MOST}; with none he stays with his mother's herd. My picks.
     */
    static final int LEAVE_LOOK = 200;
    static final double BACHELOR_REACH = 160.0;
    public static final int BACHELOR_MOST = 6;

    /** A ewe's fawn on the way: ticks until it is due (-1: none; 0: due, born at the next midday rest). */
    int carrying = -1;
    /** A newborn hides till this game time (-1: not hidden), lying here. */
    long hiddenUntil = -1;
    @Nullable
    BlockPos hideSpot;
    /** A mother's next visit to her hidden fawn, and until when she stands with it now (her ticks; -1: not now). */
    int nextVisit, visitUntil = -1;

    /** For game tests: her next visit to her hidden fawn comes in this many ticks. */
    public void visitInForTests(int ticks) {
        nextVisit = tickCount + ticks;
    }

    /** Ticks until her fawn is due (-1: none); tests set it. */
    public int carryingLeft() {
        return carrying;
    }

    public void setCarrying(int ticks) {
        carrying = ticks;
    }

    /** Whether it lies hidden (a newborn's first day, server). */
    public boolean hidden() {
        return hiddenUntil >= 0 && hideSpot != null && life.isYoung() && level().getGameTime() < hiddenUntil;
    }

    /** Where it lies hidden (null: not hidden). */
    @Nullable
    public BlockPos hideSpot() {
        return hidden() ? hideSpot : null;
    }

    /** Its hiding is over (it bolted, or a test): from now it keeps to its mother. */
    void endHiding() {
        hiddenUntil = -1;
    }

    /** A mother's fawn lying hidden (null: none), from her herd. */
    @Nullable
    public ImpalaEntity hiddenFawn() {
        if (life.isMale() || !grownUp()) {
            return null;
        }
        for (ImpalaEntity m : herd()) {
            if (m.hidden() && getUUID().equals(m.motherId)) {
                return m;
            }
        }
        return null;
    }

    /** Whether she stands with her hidden fawn now (her visit). */
    public boolean nursing() {
        return visitUntil >= 0 && tickCount < visitUntil;
    }

    /**
     * A spot it would go to, pulled to within {@link #TETHER} of its hidden fawn when it has one (a mother keeps near; a
     * herd she leads stays near with her).
     */
    Vec3 tether(Vec3 spot) {
        ImpalaEntity f = hiddenFawn();
        if (f == null || f.hideSpot == null) {
            return spot;
        }
        Vec3 c = Vec3.atBottomCenterOf(f.hideSpot);
        double dx = spot.x - c.x, dz = spot.z - c.z, d = Math.sqrt(dx * dx + dz * dz);
        if (d <= TETHER) {
            return spot;
        }
        return new Vec3(c.x + dx * TETHER / d, spot.y, c.z + dz * TETHER / d);
    }

    /**
     * A ewe's breeding (no courting walk: the herd grazes together): every {@link #BREED_LOOK} ticks a grown ewe ready to
     * breed (her life kit's wait, room for impala round her: its local limit, the fawns on the way counted) with a grown
     * ram of her herd within {@link #RAM_NEAR} has bred and carries {@link #GESTATION}; once due, her fawn is born at the
     * midday rest (real impala drop their fawns about midday, when the hunters lie up), standing or lying, never running.
     */
    private void breed() {
        if (!(level() instanceof ServerLevel level) || life.isMale() || !grownUp()) {
            return;
        }
        if (carrying > 0) {
            carrying--;
            return;
        }
        if (carrying == 0) {
            long t = dayTime();
            if (t >= SHADE_FROM && t < MIDDAY_TO && !fleeing() && onGround() && !isInWater()) {
                carrying = -1;
                giveBirth(level);
            }
            return;
        }
        if ((tickCount + getId()) % BREED_LOOK != 0 || !life.readyToBreed() || !roomToBreed(level)) {
            return;
        }
        for (ImpalaEntity m : herd()) {
            if (m.life.isMale() && m.grownUp() && distanceTo(m) <= RAM_NEAR) {
                life.bred();
                carrying = GESTATION;
                return;
            }
        }
    }

    /**
     * Room for a fawn: her whole herd wherever its mates are (a herd split by a scare or spread over its range is still one
     * herd: counting only those within reach, two halves 50 blocks apart each bred as if alone, and a soak's herd of 11
     * grew to 13, BUGS 602) and any other impala within {@link RoomToBreed#REACH}, the fawns on the way counted, under the
     * local limit.
     */
    private boolean roomToBreed(ServerLevel level) {
        java.util.Set<ImpalaEntity> counted = new java.util.HashSet<>(herd());
        counted.add(this);
        counted.addAll(level.getEntitiesOfClass(ImpalaEntity.class, getBoundingBox().inflate(RoomToBreed.REACH), ImpalaEntity::isAlive));
        int count = 0;
        for (ImpalaEntity i : counted) {
            if (i.isAlive()) {
                count += i.carrying >= 0 ? 2 : 1;
            }
        }
        return count < life.numbers().localLimit();
    }

    /**
     * Her fawn is born at her left side: young (its age 0), of her herd, knowing her, in her coat; it lies hidden its first
     * day ({@link #HIDE_TICKS}) at the nearest tall grass or fern within {@link #HIDE_REACH}. Her first visit comes
     * {@link #VISIT_EVERY} later.
     */
    @Nullable
    public ImpalaEntity giveBirth(ServerLevel level) {
        ImpalaEntity fawn = com.antcolonies.savanna.registry.SavannaEntities.IMPALA.get().create(level);
        if (fawn == null) {
            return null;
        }
        fawn.moveTo(getX(), getY(), getZ(), getYRot(), 0.0F);
        fawn.setYBodyRot(getYRot());
        fawn.setYHeadRot(getYRot());
        fawn.life.setUp(true, level.getRandom());
        fawn.life.setAge(0);
        fawn.life.apply();
        fawn.fitHealth();
        fawn.fitHorns();
        fawn.setHealth(fawn.getMaxHealth());
        HomeGroup.bornBeside(this, fawn, BIRTH_SIDE * getScale());
        if (home != null) {
            fawn.setHome(home);
        }
        adopt(fawn);
        if (coatSet) {
            fawn.setCoat(coat());
        }
        fawn.hideSpot = ImpalaGoals.hidingPlace(level, fawn.blockPosition(), HIDE_REACH);
        fawn.hiddenUntil = level.getGameTime() + HIDE_TICKS;
        nextVisit = tickCount + VISIT_EVERY;
        level.addFreshEntity(fawn);
        return fawn;
    }

    /**
     * A young ram of a breeding herd, a teen now, leaves for the nearest bachelor herd within {@link #BACHELOR_REACH} with
     * fewer than {@link #BACHELOR_MOST}: its home becomes his (his grazing then takes him there, as a lone impala's takes
     * it home). With none, he stays with his mother's herd.
     */
    void leaveForBachelors() {
        if (newHome && (home == null || HomeGroup.flat(position(), home) <= ImpalaGoals.HOME_RANGE)) {
            newHome = false;                                 // there
        }
        if (newHome || day() < staysUntil) {
            return;                                          // on his way to a home already, or he found no way out of here
        }
        // a teen ram of a breeding herd, or a grown ram alone (a son seen off by his herd's ram, step 3)
        boolean teen = life.stage() == LifeStage.TEEN && adultMates().stream().anyMatch(m -> !m.life.isMale());
        boolean alone = grownUp() && herd().isEmpty();
        if (!life.isMale() || home == null || !teen && !alone || seenOffBy != null || spar != null) {
            return;
        }
        java.util.Map<BlockPos, int[]> homes = new java.util.HashMap<>();   // each other home: {rams, ewes}
        for (ImpalaEntity o : level().getEntitiesOfClass(ImpalaEntity.class, getBoundingBox().inflate(BACHELOR_REACH, 32.0, BACHELOR_REACH),
                o -> o.isAlive() && o.home != null && !o.home.equals(home))) {
            int[] c = homes.computeIfAbsent(o.home, h -> new int[2]);
            c[o.life.isMale() || o.fawn() ? 0 : 1]++;
        }
        BlockPos best = null;
        double bestD = Double.MAX_VALUE;
        for (var e : homes.entrySet()) {
            double d = HomeGroup.flat(position(), e.getKey());
            if (e.getValue()[1] == 0 && e.getValue()[0] < BACHELOR_MOST && d <= BACHELOR_REACH && d < bestD) {
                bestD = d;
                best = e.getKey();
            }
        }
        if (best != null) {
            com.antcolonies.savanna.SavannaMod.LOGGER.info("[impala] a {} ram {} leaves {} for the bachelors at {}",
                    teen ? "young" : "lone", getId(), home.toShortString(), best.toShortString());
            home = best;
            newHome = true;
            refreshHerd();                                   // his herd looked for anew
        }
    }

    /**
     * A ram on his way to a home he has just taken (a bachelor herd's, a herd's with no ram, his own): alone till he is
     * within its range, he looks for no other (review R20-38, R14-9). Saved.
     */
    boolean newHome;
    /** Till this day he looks for no new home and answers no call: there was no way to the last. */
    long staysUntil = Long.MIN_VALUE;
    /** After a home it found no way to it stays so long (days; my pick). */
    static final int STAY_DAYS = 3;

    /**
     * No way home (led off, fenced in; review R20-10): home is where it is now, for it and its herd with it; one on its own
     * by another herd at home here joins that one. Not a grown ram a herd whose ram drove him off: one of it again, he would
     * be driven off again and again (review R21-3); his home is his own, here, and he is left alone the rest of the day.
     */
    void settleHere() {
        BlockPos old = home;
        List<ImpalaEntity> mates = herd();
        ImpalaEntity host = !mates.isEmpty() ? null : HomeGroup.nearestWithHome(this, ImpalaEntity.class, 32.0,
                o -> o.isAlive() && o.home != null && !o.home.equals(old)
                        && HomeGroup.flat(position(), o.home) <= ImpalaGoals.HOME_RANGE ? o.home : null);
        if (host != null && ImpalaRams.grownRam(this) && ImpalaRams.herdRam(host) != null) {
            host = null;
        }
        BlockPos here = host != null ? host.home : blockPosition();
        com.antcolonies.savanna.SavannaMod.LOGGER.info("[impala] {} finds no way home to {}: its home is {} now ({} with it)", getId(),
                old == null ? "-" : old.toShortString(), here.toShortString(), mates.size());
        List<ImpalaEntity> all = new ArrayList<>(mates);
        all.add(this);
        for (ImpalaEntity m : all) {
            m.home = here;
            m.newHome = false;
            m.staysUntil = m.day() + STAY_DAYS;
            m.refreshHerd();
        }
    }

    // --- its body -----------------------------------------------------------------------------------------------------

    @Override
    public void tick() {
        super.tick();
        boolean wasCaught = caught();
        Entity hunter = wasCaught && !level().isClientSide && duet.show() != null ? level().getEntity(duet.show().partner()) : null;
        Duets.Step played = duet.tick();                    // (on its spar's spot this tick, both sides: before the placement)
        placement.afterTick();
        rider.noteMoved();                                   // its pace for the rider: running moves at a trot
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
        if (!isAlive()) {
            return;                                          // dying: it looks at nothing, runs from nothing
        }
        if (home == null) {
            ImpalaEntity near = HomeGroup.nearestWithHome(this, ImpalaEntity.class, HOME_FROM_MATE, ImpalaEntity::home);
            home = near != null ? near.home : blockPosition();
        }
        if (!coatSet) {
            ImpalaEntity m = mother();
            if (m != null && m.coatSet) {
                setCoat(m.coat());                           // a fawn wears its mother's coat
            } else if (m == null || tickCount > 40) {
                setCoat(random.nextBoolean() ? COAT_B : COAT_A);
            }
        }
        if (headDown()) {
            if (headDownSince < 0) {
                headDownSince = (int) (level().getGameTime() & 0x3FFFFFFF);
            }
        } else {
            headDownSince = -1;
        }
        if (played == Duets.Step.ON) {
            ImpalaRams.beat(this);
        }
        if (wasCaught && played == Duets.Step.CUT) {
            flee(hunter, position());                        // the cheetah let go (hurt, scared off): up and away
        }
        if (rider.play() != null && (hurtTime > 0 || doing() != CALM || fleeing() || duet.on())) {
            rider.cut();                                     // hurt, a doing of its own, running: it stops where it is
        }
        if (!free()) {
            return;
        }
        breed();
        if ((tickCount + getId()) % LEAVE_LOOK == 0) {
            leaveForBachelors();
            ImpalaRams.callRam(this);
        }
        ImpalaGoals.look(this);
        byte d = doing();
        if (d == SNORT_ALARM) {
            if (clipTick() == SNORT_TICK) {
                snortSound();
            } else if (clipTick() == STAMP_TICK) {
                playSound(SoundEvents.GOAT_STEP, 0.8F, 0.7F);   // its forehoof's stamp
            }
        }
        // a one-shot played out: what its clip map says it leads into (down into grazing or lying; the rest back to standing)
        if (oneShot(d) && playedOut()) {
            setDoing(doingOf(clipMap.after(DOING_CLIPS[d])));
            d = doing();
        }
        // moving: a standing clip of its own gives way to its gait (down, it is never moved by its own goals)
        if (moved > 0.02 && !down() && d != CALM && d != SNORT_ALARM) {
            setDoing(CALM);
        }
        if (!fleeing()) {
            setPronking(false);
        }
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

    /** Never pushed along while down (grazing, lying): a herd lying together stays put; nor in a spar ({@link Placement}). */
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
        fitHorns();
        setHealth(getMaxHealth());
        refreshDimensions();
        return out;
    }

    /** Whether a hunter that eats it killed it: its body stays as a carcass, and it drops nothing. */
    private boolean preyed;

    /** A hunter that eats it has it: should it die now, its body stays as a carcass. */
    void preyOf() {
        preyed = true;
    }

    @Override
    protected boolean shouldDropLoot() {
        return !preyed && super.shouldDropLoot();
    }

    /**
     * Dead in a hunter's jaws: it is gone, its carcass lying in its place just as it lay ({@link RemainsEntity.Kind#IMPALA};
     * no death clip, no drops: the hunting duet has played its end).
     */
    @Nullable
    RemainsEntity toCarcass() {
        return toCarcass(false);
    }

    /** The same, lying limp as the lioness's catch leaves it ({@link RemainsEntity#LIMP}), or in its usual {@code dead}. */
    @Nullable
    RemainsEntity toCarcass(boolean limp) {
        if (!(level() instanceof ServerLevel server) || isRemoved()) {
            return null;
        }
        RemainsEntity carcass = RemainsEntity.leave(server, RemainsEntity.Kind.IMPALA, position(), yBodyRot, getScale(),
                look().ordinal() + (coat() == COAT_B ? RemainsEntity.GOLDEN : 0) + (limp ? RemainsEntity.LIMP : 0));
        discard();
        return carcass;
    }

    /**
     * The death clip played to its end (lying already, it dies where it lies: {@code death_down}), its body stays as a
     * carcass, lying just so. In deep water it sinks away; held in a hunter's jaws it is the hunter's to swallow.
     */
    @Override
    protected void tickDeath() {
        deathTime++;
        if (deathTime >= clips().ticks("death") + BLEND && !level().isClientSide()
                && (preyed || !isPassenger() && getFluidHeight(net.minecraft.tags.FluidTags.WATER) < getBbHeight() * 0.5)) {
            toCarcass();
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
        if (motherId != null) {
            tag.putUUID("Mother", motherId);
        }
        if (coatSet) {
            tag.putByte("Coat", coat());
        }
        tag.putLong("Drank", drankDay);
        tag.putInt("Carrying", carrying);
        if (hiddenUntil >= 0 && hideSpot != null) {
            tag.putLong("HiddenUntil", hiddenUntil);
            tag.put("HideSpot", NbtUtils.writeBlockPos(hideSpot));
        }
        if (led) {
            tag.putBoolean("Led", true);
        }
        if (newHome) {
            tag.putBoolean("NewHome", true);
        }
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        life.load(tag);
        home = NbtUtils.readBlockPos(tag, "Home").orElse(null);
        motherId = tag.hasUUID("Mother") ? tag.getUUID("Mother") : null;
        if (tag.contains("Coat")) {
            setCoat(tag.getByte("Coat") == COAT_B ? COAT_B : COAT_A);
        }
        drankDay = tag.contains("Drank") ? tag.getLong("Drank") : -1;
        carrying = tag.contains("Carrying") ? tag.getInt("Carrying") : -1;
        hideSpot = NbtUtils.readBlockPos(tag, "HideSpot").orElse(null);
        hiddenUntil = hideSpot != null && tag.contains("HiddenUntil") ? tag.getLong("HiddenUntil") : -1;
        led = tag.getBoolean("Led");
        newHome = tag.getBoolean("NewHome");
        life.apply();
        fitHorns();
        refreshDimensions();
    }

    /** For the in-game camera's recordings: its doing, its look and coat, what it watches and runs from, its home. */
    @Override
    public void filmFacts(java.util.Map<String, Object> out) {
        out.put("doing", DOING_CLIPS[Mth.clamp(doing(), 0, DOING_CLIPS.length - 1)]);
        out.put("doing_for", doingFor());
        out.put("look", look().name().toLowerCase(java.util.Locale.ROOT));
        out.put("coat", coat() == COAT_B ? "golden" : "natural");
        out.put("wary", wary == null ? "" : wary.getType().toShortString() + " " + wary.getId());
        out.put("fleeing", fleeing());
        out.put("pronk", pronking());
        out.put("home", home == null ? "" : home.toShortString());
        out.put("move", rider.clip());
        out.put("hidden", hidden());
        out.put("carrying", carrying);
        Duets.Duet playing = duet.duet();
        out.put("duet", playing == null ? "none" : playing.name());
        if (playing != null) {
            out.put("duet_tick", duet.clipTick());
        }
        out.put("ram", ImpalaRams.role(this));
    }

    /** For game tests: its part among the rams (herd_ram, son, bachelor, young or -). */
    public String ramRole() {
        return ImpalaRams.role(this);
    }

    /** For game tests: the spar it is in now (its duet's name; null: none). */
    @Nullable
    public String sparForTests() {
        return spar == null ? null : spar.duet.name();
    }

    /** For game tests: the herd ram seeing it off now (null: none), and whether it was seen off today. */
    @Nullable
    public ImpalaEntity seenOffForTests() {
        return seenOffBy;
    }

    public boolean keptAwayToday() {
        return keepAwayDay == day();
    }

    /** For game tests: whether it sparred in play today, and whether it is being herded back now. */
    public boolean sparredToday() {
        return sparDay == day();
    }

    public boolean herdedNow() {
        return herdedUntil > tickCount;
    }

    /** For game tests: ticks on its doing, what it is wary of, where its herd meets after a flight. */
    public int doingForTests() {
        return doingFor();
    }

    @Nullable
    public Entity waryForTests() {
        return wary;
    }

    @Nullable
    public Vec3 meetForTests() {
        return meet;
    }

    /** For game tests: the speed setting for a pace (blocks a second), as its own goals ask. */
    public double speedForTests(double blocksPerSecond) {
        return speedFor(blocksPerSecond);
    }

    /** For game tests: the gait its clips are drawn in now (by its stride, as the client picks it; or the bounds). */
    public String gaitForTests() {
        return gaitNow().clip();
    }

    /**
     * For game tests: the play speed its stride needs of its gait's clip, unclamped, and that gait's limits: within
     * them its hooves never slide.
     */
    public double[] gaitNeedForTests() {
        Gaits.Gait g = gaitNow();
        return new double[] {Gaits.perSize(stride, strideSize()) / g.madeFor(), g.min(), g.max()};
    }

    private Gaits.Gait gaitNow() {
        return pronking() ? gaits.of("pronk") : gaits.pick(Gaits.perSize(stride, strideSize()));
    }

    /** For game tests: whether it has drunk today, and to have it so (a midday scene). */
    public boolean drankToday() {
        return drankDay == day();
    }

    public void drankTodayForTests() {
        drankDay = day();
    }

    /** For game tests: whether its coat has been picked. */
    public boolean coatPicked() {
        return coatSet;
    }

    /** What it is about, for tests' messages. */
    public String about() {
        var p = getNavigation().getPath();
        return look().name().toLowerCase(java.util.Locale.ROOT) + " " + getId() + " doing " + DOING_CLIPS[Mth.clamp(doing(), 0, DOING_CLIPS.length - 1)]
                + " for " + doingFor() + ", wary " + (wary == null ? "-" : wary.getName().getString() + " at " + String.format("%.1f", distanceTo(wary)))
                + ", fleeing " + fleeing() + (pronking() ? " (bounding)" : "") + ", home " + home + ", at " + blockPosition()
                + ", route " + (p == null ? "none" : p.getNextNodeIndex() + "/" + p.getNodeCount() + " to " + p.getTarget())
                + ", day " + dayTime();
    }

    // --- sounds (vanilla ones as stand-ins, my picks) -----------------------------------------------------------------

    /** Grown impala keep quiet; a fawn bleats now and then (a goat's call, high). */
    @Override
    protected SoundEvent getAmbientSound() {
        return fawn() && !down() ? SoundEvents.GOAT_AMBIENT : null;
    }

    @Override
    public int getAmbientSoundInterval() {
        return 600;
    }

    /** The alarm snort, a sharp blow through the nose (a horse's breath, loud and high). */
    void snortSound() {
        playSound(SoundEvents.HORSE_BREATHE, 1.4F, 1.7F);
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.GOAT_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.GOAT_DEATH;
    }

    @Override
    protected float getSoundVolume() {
        return 0.6F;
    }

    @Override
    public float getVoicePitch() {
        return (fawn() ? 1.5F : 1.1F) + (random.nextFloat() - 0.5F) * 0.1F;
    }

    @Override
    protected void playStepSound(BlockPos pos, BlockState state) {
        playSound(SoundEvents.GOAT_STEP, 0.08F, 1.3F);
    }

    // --- clips --------------------------------------------------------------------------------------------------------

    /** Its clips as its clip file says them (each one's length and whether it loops). Every look plays the same file. */
    static Clips clips() {
        return Clips.of(ImpalaEntity.class, com.antcolonies.savanna.SavannaMod.MODID, "impala");
    }

    /** Clips named by the film camera ({@code film:<clip>}, played looped). */
    private static final java.util.Map<String, RawAnimation> FILM_CLIPS = new java.util.concurrent.ConcurrentHashMap<>();
    private static final java.util.Map<String, RawAnimation> MOVE_CLIPS = new java.util.concurrent.ConcurrentHashMap<>();
    private static final RawAnimation IDLE = RawAnimation.begin().thenLoop("idle");
    private static final RawAnimation DEATH = RawAnimation.begin().thenPlayAndHold("death");
    private static final RawAnimation DEATH_DOWN = RawAnimation.begin().thenPlayAndHold("death_down");

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new SteadyController<>(this, "body", BLEND, this::animate).clock((b, clip, tick) -> {
            double at = b.duet.clock(clip, tick);          // a spar's clip at the spar's moment, a move's at the move's
            return at >= 0.0 ? at : b.rider.clock(clip, tick);
        }));
    }

    /** How fast its looping clips play: 0.92 to 1.08 of their speed, fixed for each impala, so a herd never breathes in step. */
    public double loopRate() {
        long bits = getUUID().getLeastSignificantBits() ^ getUUID().getMostSignificantBits();
        return 0.92 + 0.16 * (Math.floorMod(bits, 1000L) / 999.0);
    }

    /**
     * The size its gaits are judged at: its drawn model's size times its legs' share of the ram's (a fawn's short legs step
     * quicker than a grown one's played small).
     */
    double strideSize() {
        Look l = look();
        return getScale() * MODEL_SCALE / l.share * l.legs;
    }

    private PlayState animate(AnimationState<ImpalaEntity> state) {
        AnimationController<ImpalaEntity> player = state.getController();
        player.setAnimationSpeed(1.0);
        Component film = getCustomName();
        if (film != null && film.getString().startsWith("film:")) {
            return state.setAndContinue(FILM_CLIPS.computeIfAbsent(film.getString().substring(5), c -> RawAnimation.begin().thenLoop(c)));
        }
        if (isDeadOrDying()) {
            // lying already it dies where it lies; grazing it stands, and falls from its feet
            return state.setAndContinue(clipMap.touches(DOING_CLIPS[doing()], "lying") ? DEATH_DOWN : DEATH);
        }
        String sparClip = duet.clip();
        if (sparClip != null) {                         // a spar wins over everything else it does
            return state.setAndContinue(MOVE_CLIPS.computeIfAbsent(sparClip, n -> RawAnimation.begin().thenPlayAndHold(n)));
        }
        BlockMoves.Play move = rider.play();
        if (move != null) {
            if (move.turning(level().getGameTime())) {
                // turning square to the step on the spot first: its walk at half its pace, its hooves stepping round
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
            double s = Gaits.perSize(stride, strideSize());
            if (pronking()) {
                // the flight's high bounds, at the pace its bounds carry it
                Gaits.Gait pronk = gaits.of("pronk");
                player.setAnimationSpeed(pronk.rate(s));
                return state.setAndContinue(pronk.loop());
            }
            // its gait by how fast it goes, each clip's pace following its stride so its hooves never slide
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
