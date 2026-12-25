package com.antcolonies.savanna.animal;

import com.antcolonies.colony.LandReady;
import java.util.Comparator;
import java.util.List;

import javax.annotation.Nullable;

import com.antcolonies.animal.AnimalLife;
import com.antcolonies.animal.Attention;
import com.antcolonies.animal.HasLife;
import com.antcolonies.animal.HitChain;
import com.antcolonies.animal.TrueFloors;
import com.antcolonies.entity.body.BlockMoves;
import com.antcolonies.entity.body.BodyPlans;
import com.antcolonies.entity.body.ClipMap;
import com.antcolonies.entity.body.MoveRider;
import com.antcolonies.entity.body.GaitShift;
import com.antcolonies.entity.body.Gaits;
import com.antcolonies.entity.body.Turns;
import com.antcolonies.entity.body.Duets;
import com.antcolonies.entity.body.Placement;
import com.antcolonies.entity.body.SteadyController;
import com.antcolonies.savanna.registry.SavannaEntities;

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
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.AABB;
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
 * The African lion (into the game 2026-11-25, {@code docs/plans/lion.md}, step 1; Neon's models, coats and clips,
 * {@code docs/handoff/lion.md}). An animal: fun first, inspired by real lions, every number my pick unless said. One class
 * for three entity types, its {@link Form}: the male ({@code lion}), the lioness and the cub, each its own box, spawn egg
 * and clips.
 * <ul>
 * <li>Prides are laid with new land beside some pans ({@code worldgen/LionPrides}) and kept for good; never spawned by the
 * world's spawner. A pride's den (a tree's shade) is its only name: a mate is a lion with the same den ({@link #mates}).
 * Every member also keeps its pride's water (its pan's middle and how far across it is) and the way the pride lies at
 * the den. One from a spawn egg or a summon joins the nearest pride within {@link #DEN_FROM_MATE}, else its den is where it
 * stands.</li>
 * <li>Its body: two hit beads ({@link HitChain}) for its head and rump (a cub's head only), drawn whenever any of it is in
 * view; up and down a block by Neon's step clips where it has room at a walk or a trot ({@link MoveRider}, 2026-12-03),
 * else Minecraft's own 1-block step, its trunk tilted on the ground ({@code client/LionModel}); it turns at most
 * {@link #MAX_TURN} degrees a tick; it floats and swims out of deep water.</li>
 * <li>What it does has a clip of its own ({@link #doing}, synced), and its face a second layer over its gaits and poses
 * ({@link #mood}, synced). Its day and its temper are the goals' ({@link LionGoals}).</li>
 * </ul>
 */
public class LionEntity extends PathfinderMob implements GeoEntity, HasLife, com.antcolonies.debug.FilmFacts, HeavyTurn.Handed,
        Duets.Dancer {
    /** The male, the lioness and the cub: one class, three entity types. */
    public enum Form {
        MALE("lion"), LIONESS("lioness"), CUB("lion_cub");

        /** The name of its clips and its body plan (both males, the Kalahari's own model too, play the lion's clips). */
        public final String clips;

        Form(String clips) {
            this.clips = clips;
        }
    }

    /** What it is doing, for the clips (synced). One-shots end by themselves ({@link #tick}); the loops last until a goal ends them. */
    public static final byte CALM = 0, SIT_DOWN = 1, SIT = 2, SIT_UP = 3, REST_DOWN = 4, REST = 5, REST_UP = 6, STRETCH_UP = 7, GROOM = 8,
            DRINK = 9, ROAR = 10, GREET = 11, NUZZLE = 12, CUB_GROOM = 13, PLAY_POUNCE = 14, PLAY_WRESTLE = 15, MOOD_ALERT = 16,
            MOOD_ANGRY = 17, MOOD_FLEHMEN = 18, MOOD_CURIOUS = 19, BLUFF = 20, SWIPE = 21, SWIPE_QUICK = 22, SWIPE_HEAVY = 23,
            SWIPE_COMBO = 24, BITE = 25, POUNCE = 26, GALLOP_SWAT = 27,
            // the hunt (lion step 2): creeping crouched, frozen flat, the leap from the stalk, the bounding smack, the pin
            STALK = 28, FREEZE = 29, LEAP_BITE = 30, JUMP_SMACK = 31, PIN = 32,
            // holds made against the buffalo (the Motion Studio phase 3, step 3): its throat, going down with it, holding it down
            THROAT_HOLD = 33, HOLD_SINK = 34, HOLD_DOWN = 35,
            // lying at a carcass, its jaw on a feeding spot (the Motion Studio phase 3, step 5)
            FEED = 36,
            // Neon's lion batch 1 (2026-11-29): staggered by a buffalo's horns; rearing on a standing buffalo's haunch, gripping it
            HIT_RECOIL = 37, CLING = 38,
            // small moments lying at rest (2026-12-24, docs/plans/idle-moments.md): flies, a yawn that ends on a paw, a roll on its back
            REST_FLIES = 39, REST_YAWN = 40, REST_ROLL = 41;
    /** Each doing's clip, by its number (a cub's roar is its {@code cub_call}). */
    private static final String[] DOING_CLIPS = {"idle", "sit_down", "sit", "sit_up", "rest_down", "rest", "rest_up", "rest_stretch_up",
            "groom", "drink", "roar", "pride_greet", "mama_nuzzle", "cub_groom", "play_pounce", "play_wrestle", "mood_alert", "mood_angry",
            "mood_flehmen", "mood_curious", "bluff_charge", "swipe", "swipe_quick", "swipe_heavy", "swipe_combo", "bite", "pounce", "gallop_swat",
            "stalk", "ambush_freeze", "stalk_leap_bite", "jump_smack", "takedown_pin", "throat_hold", "hold_sink", "hold_down", "feed",
            "hit_recoil", "cling", "rest_flies", "rest_yawn", "rest_roll"};
    /** The moods, by number: the face clips {@code face_<mood>}. */
    public static final String[] MOODS = {"content", "alert", "curious", "angry", "fearful", "sleepy", "flehmen"};
    public static final byte CONTENT = 0, ALERT = 1, CURIOUS = 2, ANGRY = 3, FEARFUL = 4, SLEEPY = 5, FLEHMEN = 6;
    /** The coats, by number: a male's Pride King, Golden Monarch and Kalahari black mane; a lioness's tawny, pale sand and the elder's. */
    public static final byte COAT_FIRST = 0, COAT_SECOND = 1, COAT_THIRD = 2;

    private static final EntityDataAccessor<Byte> DATA_DOING = SynchedEntityData.defineId(LionEntity.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<Integer> DATA_DOING_ID = SynchedEntityData.defineId(LionEntity.class, EntityDataSerializers.INT);
    /** The duet a cub plays with a sibling now ({@link Duets.Show}; empty: none). */
    private static final EntityDataAccessor<net.minecraft.nbt.CompoundTag> DATA_DUET = SynchedEntityData.defineId(LionEntity.class,
            EntityDataSerializers.COMPOUND_TAG);
    /** The lioness's hunts that end in a duet ({@link LionAmbush}). */
    public static final Duets HUNT_DUETS = Duets.of(LionEntity.class, com.antcolonies.savanna.SavannaMod.MODID, "lioness");
    /**
     * The cubs' play-wrestling duets (2026-11-28, Neon's plan {@code docs/handoff/play-duets.md}): the ambushes
     * {@code cub_pounce_tumble}, {@code cub_box_flip} and {@code cub_tail_stalk} (v6, 2026-11-29), played by two cubs
     * through {@link LionGoals.CubDuet}.
     */
    public static final Duets CUB_DUETS = Duets.of(LionEntity.class, com.antcolonies.savanna.SavannaMod.MODID, "lion_cub");
    private static final EntityDataAccessor<Byte> DATA_MOOD = SynchedEntityData.defineId(LionEntity.class, EntityDataSerializers.BYTE);
    /** The id of the mate whose hunt it watches ({@link #watched}; 0: none). */
    private static final EntityDataAccessor<Integer> DATA_WATCHED = SynchedEntityData.defineId(LionEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Byte> DATA_COAT = SynchedEntityData.defineId(LionEntity.class, EntityDataSerializers.BYTE);
    /** The spot of its prey it holds (the prey's spot table's index; -1: none), for the players' screens to place it on. */
    private static final EntityDataAccessor<Byte> DATA_HOLD = SynchedEntityData.defineId(LionEntity.class, EntityDataSerializers.BYTE);
    /** The server's word on the strike playing now (-1 not yet, 0 it grips, 1 it missed): the screens place it by it. */
    private static final EntityDataAccessor<Byte> DATA_STRIKE_WORD = SynchedEntityData.defineId(LionEntity.class, EntityDataSerializers.BYTE);
    /** The server's turn playing: its number (each new one counts on) times 2, plus 1 for a left turn; 0: none (screens draw its clip). */
    private static final EntityDataAccessor<Integer> DATA_TURN = SynchedEntityData.defineId(LionEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Byte> DATA_LIFE = AnimalLife.dataFor(LionEntity.class);
    /** Whether it pants lying ({@link #panting}): hot from a run or from the midday sun. */
    private static final EntityDataAccessor<Boolean> DATA_PANTING = SynchedEntityData.defineId(LionEntity.class, EntityDataSerializers.BOOLEAN);
    /** Its block move now ({@link MoveRider}; empty: none). */
    private static final EntityDataAccessor<CompoundTag> DATA_MOVE = SynchedEntityData.defineId(LionEntity.class, EntityDataSerializers.COMPOUND_TAG);

    /** The clips' blend (ticks; Neon's card: all 120 switches checked at 4). */
    public static final int BLEND = 4;
    /** Its paces (the move control's share of its speed; Minecraft's push goes about with its square, 1.73 x pace squared blocks a second): a shift of a few steps, a walk about 1.2, a trot about 2.8, a gallop about 7.5. Measured in game tests (BUGS 246). */
    public static final double STEP = 0.6, WALK = 0.83, TROT = 1.27, GALLOP = 2.08;
    /**
     * Its speed (Minecraft's movement speed): the paces above are an adult's; a cub's shorter legs go at its own clips' paces,
     * its trot clip made for 2.02 blocks a second against an adult's 2.8 (so 0.2 x the root of 2.02 / 2.8, the push going
     * with the square; BUGS 386: at an adult's paces a cub's walk sat on its trot's start and its trot on its gallop's, and
     * its gait flipped on every wobble of its speed).
     */
    public static final double SPEED = 0.2, CUB_SPEED = 0.17;
    /** It turns at most this much a tick while moving, and this much standing (degrees). */
    static final float MAX_TURN = 20.0F, STAND_TURN = 10.0F;
    /** In water deeper than this over its feet (blocks, at size 1) it swims up. */
    static final double FLOAT_DEPTH = 1.1;
    /** A spawn egg's or a summon's lion takes the den of the nearest lion this near that has one (blocks; the buffalo's). */
    static final double DEN_FROM_MATE = 16.0;
    /** Mates are looked for this far round it (blocks), anew once a second. */
    static final double MATES_REACH = 96.0;
    static final int MATES_EVERY = 20;
    /** Drawn this far off (blocks). */
    static final double DRAW_DISTANCE = 128.0;
    /** How often it checks it is not stuck inside blocks (ticks), and how far it looks for room (blocks). */
    static final int FREE_EVERY = 60, FREE_REACH = 6;
    static final int WALK_HOLD = 3;

    private final Form form = formOf(getType());
    /**
     * The model's measures for its form (model px, 16 a block, at size 1; measured from Neon's geo): drawn this far toward
     * its head (negative: toward its tail) so the middle between its feet sits on its box's middle; its front and hind feet
     * from that middle and how far out; its eyes ahead of the middle; the front of its head bead (blocks).
     */
    public final Measures measures = Measures.of(form);
    /**
     * Its gaits (walk, trot, gallop, and the stalk by name): each clip's own speed, where each starts and its play-speed
     * limits, from its body plan (the Motion Studio, phase 2, step 2; before, copies here, the lioness's and cub's stalk
     * a little off).
     */
    public final Gaits gaits = BodyPlans.gaitsOf(form.clips);
    /**
     * Its clip map: its clips lying, sitting and standing and the ways between (its body plan's postures: the Motion
     * Studio, the new phase 2, step 5; before, each goal wrote its own "lying: up first", BUGS 376).
     */
    final ClipMap clipMap = BodyPlans.clipMapOf(form.clips);
    /** The gait drawn (client): a change waits for the stride's matching moment. */
    private final GaitShift gaitShift = new GaitShift();
    /**
     * Its turns that carry themselves (the Motion Studio phase 3, part C step 5, 2026-11-28; its body plan's turns, null:
     * none, so it steers as before): a sharp turn at a walk is a clip of its walk walked round a curve, the server
     * handing it the clip's heading ({@link #handedHeading}), each screen drawing the clip made to start nearest its own
     * stride ({@link Turns.Hand#drawn}).
     */
    @Nullable
    final Turns turns = BodyPlans.turnsOf(form.clips);
    /** Its turns as the game plays them (the framework's, shared with the buffalo; null: none). */
    @Nullable
    private final Turns.Hand turnHand = turns == null ? null : new Turns.Hand(this, turns, DATA_TURN, TURN_MOST);
    /**
     * Drawing only: the curve its steered walk is drawn bowed round (the turn clips' bow on its neck, head and tail; step
     * 5 part 3), and whether this frame draws its walk's own loop (a turn clip bows itself).
     */
    public final Turns.Bowed bowed = new Turns.Bowed();
    private boolean onWalkLoop;
    /** The most a 90 degree turn clip is scaled to (degrees): further, the move control steers the rest (my pick: its feet slide a third of a pixel a tick at most). */
    static final double TURN_MOST = 135.0;

    /** The model's measures for one form. */
    public record Measures(double drawAheadPx, double feetPx, double feetOutPx, double eyesAheadPx, double headFront) {
        static Measures of(Form form) {
            return switch (form) {
                case MALE -> new Measures(-3.2, 13.4, 5.5, 30.2, 2.15);
                case LIONESS -> new Measures(-2.85, 11.85, 4.3, 26.9, 1.9);
                case CUB -> new Measures(-0.85, 5.55, 3.15, 14.1, 1.02);
            };
        }
    }

    /** Its pride's den (null until it has one), its water (its pan's middle; null: none) and how far across, and the way the pride lies at the den (degrees). */
    @Nullable
    BlockPos den, water;
    int waterAcross;
    float denYaw;
    /** The pride's elder (the first lioness laid): she leads every trip and wears the elder's coat. */
    boolean elder;
    /** The evening it last drank (or found no water to drink), so its mates know when all have. */
    long drankEvening = Long.MIN_VALUE;
    /** The chorus it last roared in (its number). */
    long roaredChorus = Long.MIN_VALUE;
    /** The mate it greets, nuzzles or plays with now (its day goal's; read by that mate). */
    @Nullable
    LionEntity focus;
    /** The game tick its doing started (on the players' screens too, for where it is placed holding prey). */
    int doingSince;
    /** On its way onto its spot on its prey, on each side (from its strike's start, or a grip); null when it holds nothing. */
    @Nullable
    com.antcolonies.entity.body.Strikes.Ride settle;
    private List<LionEntity> mates = List.of();
    private int matesAt = -MATES_EVERY;
    private int movedTick = -100;
    private double stride;
    private int shownDoingId = -1;
    private int moodSince;
    /** Drawing only: the ground under its feet as drawn, and the neck's lift while lying and watching (degrees, eased). */
    public final DrawnGround drawn = new DrawnGround();
    public double drawnNeckLift;
    public long neckNanos;
    /** Led by a game test or the film camera: its own day goal is off ("Led:1b"). */
    public boolean led;
    private final Anger anger = new Anger();
    /** Its temper now and at whom (the temper goal's; read by tests and its mood). */
    LionGoals.Temper temper = LionGoals.Temper.NONE;
    @Nullable
    LivingEntity temperOn;
    /** The part of its day it is on (the day goal's; read by its mood). */
    LionGoals.Act act = LionGoals.Act.REST;

    /** Where its eyes go (drawn only): a player within 24 (12 crouching; spectators too), a buffalo within 24, any other animal stirring within 10; never another lion. */
    public final Attention attention = new Attention(24.0, LionEntity::catchesEye);

    private static double catchesEye(Entity seen, double distance, boolean moving) {
        if (seen instanceof LionEntity) {
            return 0;
        }
        if (seen instanceof Player player) {
            return Attention.playerInReach(player, distance, 24.0, 12.0) ? 0.5 : 0;
        }
        if (seen instanceof BuffaloEntity) {
            return distance < 24.0 ? 0.3 : 0;
        }
        return moving && distance < 10.0 ? 1.0 : 0;
    }

    private final AnimalLife life;
    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    /** Its hit beads (measured on the geo, moved with the drawing): an adult's head and rump, a cub's head. */
    private final HitChain chain = chainFor(form, this);

    public LionEntity(EntityType<? extends LionEntity> type, Level level) {
        super(type, level);
        setId(ENTITY_COUNTER.getAndAdd(chain.size() + 1) + 1);   // its hit beads take the ids right after its own
        life = new AnimalLife(this, DATA_LIFE);
        hunt.hunger.set(level.getGameTime(), Hunger.Mood.FULL);  // (a start of its own comes with its spawn or its save)
        moveControl = new HeavyTurn(this, MAX_TURN, new RunUp(this, 1.2, () -> hunting() ? 9.5 : 5.2, 7.0,
                () -> doing() == CALM && !duet.on()));   // (a real lion's, measured; on a hunt its burst off the mark)
        getNavigation().setCanFloat(true);
    }

    static Form formOf(EntityType<?> type) {
        if (type == SavannaEntities.LIONESS.get()) {
            return Form.LIONESS;
        }
        if (type == SavannaEntities.LION_CUB.get()) {
            return Form.CUB;
        }
        return Form.MALE;
    }

    private static HitChain chainFor(Form form, LionEntity lion) {
        return switch (form) {
            case MALE -> new HitChain(lion, new HitChain.Link("head", 1.6, 0.75, 1.1F, 1.25F), new HitChain.Link("rump", -0.85, 0.3, 0.8F, 1.2F));
            case LIONESS -> new HitChain(lion, new HitChain.Link("head", 1.43, 0.7, 0.95F, 1.05F), new HitChain.Link("rump", -0.75, 0.25, 0.7F, 1.05F));
            case CUB -> new HitChain(lion, new HitChain.Link("head", 0.72, 0.45, 0.6F, 0.55F));
        };
    }

    /** A male: 50 health, armour 3, a hit of 9 (at Normal); my picks. */
    public static AttributeSupplier.Builder maleAttributes() {
        return base(50.0, 3.0, 9.0, 0.6, SPEED);
    }

    /** A lioness: 40 health, armour 2, a hit of 7. */
    public static AttributeSupplier.Builder lionessAttributes() {
        return base(40.0, 2.0, 7.0, 0.6, SPEED);
    }

    /** A cub: 10 health, no armour; it never hits a player. */
    public static AttributeSupplier.Builder cubAttributes() {
        return base(10.0, 0.0, 1.0, 0.0, CUB_SPEED);
    }

    private static AttributeSupplier.Builder base(double health, double armour, double hit, double knockback, double speed) {
        return PathfinderMob.createMobAttributes().add(Attributes.MAX_HEALTH, health).add(Attributes.MOVEMENT_SPEED, speed)
                .add(Attributes.ATTACK_DAMAGE, hit).add(Attributes.STEP_HEIGHT, 1.0).add(Attributes.FOLLOW_RANGE, 32.0)
                .add(Attributes.KNOCKBACK_RESISTANCE, knockback).add(Attributes.ARMOR, armour);
    }

    /** Minecraft's ground route finder reading a square's floor truly: no route onto a root step on a block (BUGS 567). */
    @Override
    protected PathNavigation createNavigation(Level level) {
        return TrueFloors.ground(this, level);
    }

    @Override
    protected void registerGoals() {
        LionGoals.register(this, goalSelector);
    }

    @Override
    public AnimalLife life() {
        return life;
    }

    public Form form() {
        return form;
    }

    public boolean isCub() {
        return form == Form.CUB;
    }

    public boolean isAdult() {
        return form != Form.CUB;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        AnimalLife.define(builder, DATA_LIFE);
        builder.define(DATA_DOING, CALM);
        Duets.Player.define(builder, DATA_DUET);
        builder.define(DATA_DOING_ID, 0);
        builder.define(DATA_MOOD, CONTENT);
        builder.define(DATA_COAT, COAT_FIRST);
        builder.define(DATA_WATCHED, 0);
        builder.define(DATA_HOLD, (byte) -1);
        builder.define(DATA_STRIKE_WORD, (byte) -1);
        builder.define(DATA_TURN, 0);
        builder.define(DATA_PANTING, false);
        MoveRider.define(builder, DATA_MOVE);
    }

    /** Its block moves' rider (both sides). */
    public MoveRider rider() {
        return rider;
    }

    /** On a block move its move places it; else it walks as any animal. */
    @Override
    public void travel(Vec3 travelVector) {
        // A cub running for cover skips the playful wind-up. The rider syncs the
        // chosen move, so a change of temper never retimes a leap in progress.
        rider.hurry = isCub() && temper == LionGoals.Temper.HIDE;
        if (rider.travel(mayStartMove())) {
            return;
        }
        super.travel(travelVector);
    }

    /** Whether a block move may start: calm, on its own feet, not in a duet or set on a place, walking or trotting (at a gallop: the old step). */
    private boolean mayStartMove() {
        return doing() == CALM && !isPassenger() && !isVehicle() && !duet.on() && !placement.placed() && !isDeadOrDying()
                && !"gallop".equals(gaits.pick(Gaits.perSize(stride, getScale())).clip());
    }

    // --- what it does ----------------------------------------------------------------------------------------------------

    public byte doing() {
        return entityData.get(DATA_DOING);
    }

    /** Starts a doing and its clip; a loop it is on goes on as it is, a one-shot played out plays again from its start. */
    void setDoing(byte doing) {
        byte now = doing();
        if (doing == now && !(oneShot(now) && doingFor() >= doingTicks(now))) {
            return;
        }
        doingSince = tickCount;
        entityData.set(DATA_DOING, doing);
        entityData.set(DATA_DOING_ID, entityData.get(DATA_DOING_ID) + 1);
        newStrike();
        if (doing == MOOD_ANGRY && isAdult() && now != MOOD_ANGRY) {
            playSound(SoundEvents.WOLF_GROWL, 1.6F, form == Form.MALE ? 0.45F : 0.55F);
        }
    }

    int doingFor() {
        return tickCount - doingSince;
    }

    /** How far into its doing's clip it is (below 0 while the clip is still being eased into). */
    public int clipTick() {
        return doingFor() - BLEND;
    }

    /**
     * Its form's clips as their files say them: each clip's length and whether it loops (the Motion Studio, the new
     * phase 2, step 3: before, a table here typed from the files by hand, the lioness's roar and the cub's call apart).
     */
    public com.antcolonies.entity.body.Clips clips() {
        return com.antcolonies.entity.body.Clips.of(LionEntity.class, com.antcolonies.savanna.SavannaMod.MODID, form.clips);
    }

    /** A doing's clip for its form (a cub's roar is its {@code cub_call}; lying still while hot, it pants: {@link #panting}). */
    String clipOf(byte doing) {
        if (doing == REST && panting()) {
            return "pant";
        }
        return doing == ROAR && isCub() ? "cub_call" : DOING_CLIPS[doing];
    }

    /**
     * Its heat (ticks of panting owed): each tick at a gallop adds {@link #HEAT_PER_GALLOP}, up to {@link #HEAT_MOST}, and
     * it cools one a tick whatever it does (a 6-second rush, the hunt's longest, is a minute of panting; a cub's dash at
     * play a few seconds). All my picks (fun first, inspired by real lions, which pant hard after a chase).
     */
    private int heat;
    /** Whether it lay in the midday heat when last looked ({@link #inMiddayHeat}, once a second). */
    private boolean midday;
    static final int HEAT_PER_GALLOP = 10, HEAT_MOST = 2400;
    /**
     * Not hungry it gets back one of so many parts of its health this often
     * (ticks): from nearly dead to whole in two game days. My pick.
     */
    static final int HEAL_EVERY = 1200;
    static final float HEAL_PARTS = 40.0F;
    /**
     * The midday heat (my picks): from 12:00 to 14:00 (day ticks), dry, with open sky over its head; in a tree's shade it
     * rests (lions live only in the savanna, so no biome is asked).
     */
    static final long HOT_FROM = 6000, HOT_UNTIL = 8000;

    /**
     * Whether it pants when it lies still ({@code pant} in place of {@code rest}; synced): hot from a run, or lying out in
     * the midday sun. Worked out on the server ({@link #tick}); a test may set it ({@link #heatForTests}).
     */
    public boolean panting() {
        return entityData.get(DATA_PANTING);
    }

    /** Tests: it has just galloped this many ticks. */
    public void heatForTests(int gallopTicks) {
        heated(gallopTicks);
    }

    /** As hot as from a gallop this long (ticks): it pants till it has cooled. */
    void heated(int gallopTicks) {
        heat = Math.min(heat + gallopTicks * HEAT_PER_GALLOP, HEAT_MOST);
    }

    /** Whether it lies in the midday heat now: the hot hours, dry, open sky over its head. */
    boolean inMiddayHeat() {
        long time = com.antcolonies.colony.Colony.dayTimeAt(level(), blockPosition()) % 24000L;
        if (time < HOT_FROM || time >= HOT_UNTIL || level().isRaining()) {
            return false;
        }
        BlockPos head = BlockPos.containing(getX(), getY() + getBbHeight(), getZ());
        return level().canSeeSky(head);
    }

    /** Whether a doing is a one-shot (its clip file plays it once; a clip its form lacks ends at once, never a loop). */
    boolean oneShot(byte doing) {
        return doing > CALM && doing < DOING_CLIPS.length && !clips().loops(clipOf(doing));
    }

    /** A one-shot's clip length for its form (ticks, from its clip file). */
    int oneShotTicks(byte doing) {
        return clips().ticks(clipOf(doing));
    }

    /** How long a one-shot doing lasts (ticks, its blend in); 0 for calm and the loops. */
    int doingTicks(byte doing) {
        return oneShot(doing) ? oneShotTicks(doing) + BLEND : 0;
    }

    /** Whether the one-shot playing has played out (a loop never has: it goes on until it is changed). */
    boolean playedOut() {
        byte d = doing();
        return oneShot(d) && doingFor() >= doingTicks(d);
    }

    /** A one-shot played out gives way to what it leads into (its clip map's: lying after lying down, standing after getting up). */
    private void endPlayedOut() {
        if (playedOut()) {
            setDoing(doingOf(clipMap.after(clipOf(doing()))));
        }
    }

    /**
     * Plays on toward a doing: its clip map's way there first (up, then down: lying down into a feed, up from it to
     * roar), then the doing itself, nothing between and nothing skipped; whether it plays it now. A goal asks each tick.
     */
    boolean toward(byte want) {
        byte d = doing();
        boolean out = playedOut();
        String next = clipMap.toward(clipOf(d), out, clipOf(want));
        byte n = next.equals(clipOf(want)) ? want : doingOf(next);
        if (n < 0) {
            return false;                               // (a way its doings do not have: it stays as it is)
        }
        if (n != d || out) {
            setDoing(n);
        }
        return n == want;
    }

    /** On its feet, getting up first from lying or sitting (its clip map's way up); whether it stands now (any standing clip). */
    boolean upright() {
        byte d = doing();
        String way = clipMap.way(clipOf(d), playedOut(), ClipMap.STANDING);
        if (way == null) {
            endPlayedOut();                             // (up: idle at once, not a tick of its way up held)
            return true;
        }
        byte n = doingOf(way);
        if (n >= 0 && n != d) {
            setDoing(n);
        }
        return false;
    }

    /** The doing whose clip this is (-1: none). */
    static byte doingOf(String clip) {
        for (byte d = 0; d < DOING_CLIPS.length; d++) {
            if (DOING_CLIPS[d].equals(clip)) {
                return d;
            }
        }
        return -1;
    }

    /** Whether it is in its strike (the leap or the bounding smack) and its clip has not played out yet. */
    public boolean striking() {
        byte d = doing();
        return (d == LEAP_BITE || d == JUMP_SMACK) && doingFor() < doingTicks(d);
    }

    /** The strike it plays now (its travel and its hit, from its spot table: the Motion Studio phase 3, step 4), or null. */
    @Nullable
    public com.antcolonies.entity.body.Spots.Strike strike() {
        return striking() ? spots().strike(DOING_CLIPS[doing()]) : null;
    }

    /** A strike's own (its travel and its hit, from its spot table), by its doing; null: it has none. */
    @Nullable
    com.antcolonies.entity.body.Spots.Strike strikeOf(byte doing) {
        return has(doing) ? spots().strike(DOING_CLIPS[doing]) : null;
    }

    /** Whether its form has this doing's clip. */
    boolean has(byte doing) {
        return switch (doing) {
            case NUZZLE, PLAY_POUNCE, PLAY_WRESTLE, MOOD_CURIOUS -> form == Form.CUB;
            case CUB_GROOM -> form == Form.LIONESS;
            case SWIPE_HEAVY, SWIPE_COMBO -> form == Form.MALE;
            case MOOD_FLEHMEN, BLUFF, GALLOP_SWAT, LEAP_BITE, JUMP_SMACK, PIN, CLING -> form != Form.CUB;
            case FREEZE, THROAT_HOLD, HOLD_SINK, HOLD_DOWN -> form == Form.LIONESS;
            default -> true;
        };
    }

    /** Lying (going down, still, a clip played lying: a groom, the feed; or getting up): its clip map's lying posture. */
    public boolean lying() {
        return clipMap.touches(clipOf(doing()), "lying");
    }

    /** Sitting (going down, still or getting up): its clip map's sitting posture. */
    boolean sitting() {
        return clipMap.touches(clipOf(doing()), "sitting");
    }

    /** Down, and not getting up: lying or sitting, or going down into it (its clip leaves it there). */
    public boolean down() {
        return !ClipMap.STANDING.equals(clipMap.endsIn(clipOf(doing())));
    }

    public float ownSize() {
        return life.ownSize();
    }

    // --- its pride -----------------------------------------------------------------------------------------------------------

    @Nullable
    public BlockPos den() {
        return den;
    }

    @Nullable
    public BlockPos water() {
        return water;
    }

    public int waterAcross() {
        return waterAcross;
    }

    public float denYaw() {
        return denYaw;
    }

    public boolean isElder() {
        return elder;
    }

    /** Its pride's den, the way the pride lies there, and its water (null: none). */
    public void setDen(BlockPos den, float yaw, @Nullable BlockPos water, int across) {
        this.den = den.immutable();
        this.denYaw = yaw;
        this.water = water == null ? null : water.immutable();
        this.waterAcross = water == null ? 0 : across;
        matesAt = tickCount - MATES_EVERY;
    }

    /** The pride's elder: she leads every trip and wears the elder's coat. */
    public void setElder(boolean elder) {
        this.elder = elder && form == Form.LIONESS;
        if (this.elder) {
            setCoat(COAT_THIRD);
        }
    }

    public byte coat() {
        return entityData.get(DATA_COAT);
    }

    public void setCoat(byte coat) {
        entityData.set(DATA_COAT, coat);
    }

    /** A coat rolled for its form: a male Pride King 1 in 2, Golden Monarch 1 in 3, Kalahari 1 in 6; a lioness tawny, 1 in 4 pale sand. */
    public void rollCoat(RandomSource random) {
        float r = random.nextFloat();
        setCoat(switch (form) {
            case MALE -> r < 0.5F ? COAT_FIRST : r < 0.8333F ? COAT_SECOND : COAT_THIRD;
            case LIONESS -> r < 0.25F ? COAT_SECOND : COAT_FIRST;
            case CUB -> COAT_FIRST;
        });
    }

    /** The mate whose hunt it watches now, its eyes on her and its neck lifted ({@link LionHunt}; both sides), or null. */
    @Nullable
    public LionEntity watched() {
        int id = entityData.get(DATA_WATCHED);
        return id != 0 && level().getEntity(id) instanceof LionEntity l ? l : null;
    }

    void watch(@Nullable LionEntity her) {
        entityData.set(DATA_WATCHED, her == null ? 0 : her.getId());
    }

    /** Its pride mates (lions with the same den), nearest first; looked for anew at most once a second. */
    public List<LionEntity> mates() {
        if (tickCount - matesAt >= MATES_EVERY || tickCount < matesAt) {
            matesAt = tickCount;
            mates = HomeGroup.find(this, LionEntity.class, den, LionEntity::den, MATES_REACH);
        }
        return mates;
    }

    /** The pride's order: the elder first, then the lionesses, the cubs and the males last; by id within each. */
    static final Comparator<LionEntity> ORDER = Comparator.comparingInt(LionEntity::orderGroup).thenComparing(Entity::getUUID);

    private int orderGroup() {
        return elder ? 0 : switch (form) {
            case LIONESS -> 1;
            case CUB -> 2;
            case MALE -> 3;
        };
    }

    /** Its place in its pride's order (0 first). */
    int rank() {
        return HomeGroup.rank(this, mates(), ORDER);
    }

    /** Whether a cub is in its pride (a lioness is then a mother: the creche). */
    boolean prideHasCubs() {
        for (LionEntity m : mates()) {
            if (m.isCub()) {
                return true;
            }
        }
        return false;
    }

    /** One from an egg or a summon joins the nearest pride within {@link #DEN_FROM_MATE}; with none, its den is where it stands. */
    private void takeDen() {
        LionEntity nearest = HomeGroup.nearestWithHome(this, LionEntity.class, DEN_FROM_MATE, LionEntity::den);
        if (nearest != null) {
            setDen(nearest.den, nearest.denYaw, nearest.water, nearest.waterAcross);
        } else {
            setDen(blockPosition(), getYRot(), null, 0);
        }
    }

    // --- its temper ------------------------------------------------------------------------------------------------------

    /** Whoever hurt it, while it is still angry at them ({@link LionGoals#REVENGE_TICKS} from the last hurt), or null. */
    @Nullable
    public LivingEntity angryAt() {
        return anger.at(this);
    }

    @Nullable
    Vec3 hurtAt() {
        return anger.where();
    }

    void calmDown() {
        anger.calm();
    }

    /** The part of its day it is on (for tests). */
    public LionGoals.Act act() {
        return act;
    }

    /** The evening it last drank (for tests). */
    public long drankEvening() {
        return drankEvening;
    }

    public LionGoals.Temper temper() {
        return temper;
    }

    @Nullable
    public LivingEntity temperOn() {
        return temperOn;
    }

    /** Hurt by anything but a pride mate, it is angry at whoever did it. */
    @Override
    public boolean hurt(DamageSource source, float amount) {
        boolean hurt = super.hurt(source, amount);
        if (hurt) {
            // never angry at its own pride, nor ever at a buffalo (no revenge on prey: a lion backs off from a charging
            // buffalo, LionHunt; a revenge fight there was a pride-against-herd brawl)
            anger.hurt(this, source, by -> by instanceof BuffaloEntity || by instanceof LionEntity l && den != null && den.equals(l.den),
                    LionGoals.REVENGE_TICKS);
            if (source.getEntity() instanceof BuffaloEntity b) {
                hunt.hitBy(this, b);
                if (!down() && !duet.on()) {
                    setDoing(HIT_RECOIL);                   // horned: it staggers sideways and back (on its feet; a hold let go)
                }
            }
        }
        return hurt;
    }

    /** Its hunt's state (lion step 2; kept on the lion, so a short interruption resumes it). */
    final LionHunt.State hunt = new LionHunt.State();
    /** A lioness's ambush of an impala, her own small hunt ({@link LionAmbush}). */
    final LionAmbush.State ambush = new LionAmbush.State();
    /** Set on a place by its hunt (lying at its feeding spot), or carried by its prey (a hold): the framework's rule for both. */
    final Placement placement = new Placement(this);
    private final Duets.Player duet = new Duets.Player(this, CUB_DUETS, DATA_DUET, placement);
    /**
     * Its block moves (Neon's, {@code block_moves/<form>.json}: the adults step up and down a block paw by paw in 1.5 s,
     * the cub hops), played by the shared {@link MoveRider} as a long body (2026-12-03): calm and at a walk or a trot
     * (at a gallop the old step), not holding prey, in a duet or set on a place by its hunt; its body's reach from its
     * head bead's front to its rump bead's back and its box's height; under 0.9 the old step (the clips are made at 1.0).
     */
    private final MoveRider rider = new MoveRider(this, blockMoveSetup());

    private MoveRider.Setup blockMoveSetup() {
        MoveRider.Setup setup = new MoveRider.Setup(
            BlockMoves.of(LionEntity.class, com.antcolonies.savanna.SavannaMod.MODID, form.clips), DATA_MOVE)
            .edge(MoveRider.Edge.UP, "step_up").edge(MoveRider.Edge.DOWN, "step_down")
            .feetOut(measures.feetOutPx()).drawAhead(measures.drawAheadPx())
            .body(measures.headFront(), switch (form) {
                case MALE -> 1.25;
                case LIONESS -> 1.1;
                case CUB -> 0.7;
            }, getType().getHeight()).smallest(0.9);
        // Only the explicit hurry flag selects RUN_UP, never ordinary stride speed.
        return form == Form.CUB
                ? setup.edge(MoveRider.Edge.RUN_UP, "escape_up").run(Double.POSITIVE_INFINITY)
                : setup;
    }
    /** The play-wrestling duet it is in with a sibling (a cub), or null; run by the cub that asked. */
    @Nullable
    LionGoals.CubDuet cubDuet;
    /** The cub that copies the hunter it watches, and the lioness it does it by (both of them), or null. */
    @Nullable
    LionCubCopies copies;
    /**
     * A cub out from the den on its own, standing still and looking about (its day goal's potter, 2026-11-29): a sibling
     * that sees it may stalk it and ambush it ({@link LionGoals.CubDuet#ambush}).
     */
    boolean pottering;

    /** Its duet player (both sides): a cub's play, a lioness's catch ({@link LionAmbush}). */
    @Override
    public Duets.Player duet() {
        return duet;
    }

    /** Whether it is creeping crouched (and moving): a buffalo with its head up sees it within 12. */
    public boolean stalking() {
        return doing() == STALK && tickCount - movedTick <= WALK_HOLD;
    }

    /** Whether it is down in its creeping crouch, moving or still between steps. */
    boolean crouching() {
        return doing() == STALK;
    }

    /** For how long it has crept on without a stop (ticks; 0: it lies still, or is not creeping). */
    int creptFor() {
        return creptFor;
    }

    private int creptFor;

    /** Tests: it takes this doing as though it had just moved (creeping, walking: not standing still). */
    void poseForTests(byte doing) {
        setDoing(doing);
        movedTick = tickCount;
    }

    /** Whether it lies frozen flat ({@code ambush_freeze}): never seen. */
    public boolean frozen() {
        return doing() == FREEZE;
    }

    /** Whether it runs at a gallop now. */
    public boolean galloping() {
        return tickCount - movedTick <= WALK_HOLD && gaits.pick(Gaits.perSize(stride, getScale())).clip().equals("gallop");
    }

    /** Whether it is on a hunt now (spread, stalking or in the fight): it stares at no player. */
    public boolean hunting() {
        return hunt.hunting() || ambush.on();
    }

    /** The wildlife count's hungry mode: hungry again at once, unless it is at a hunt or a feast. */
    public void hungryForCount() {
        if (hunt.stage == LionHunt.Stage.NONE && !hunt.mood(this).searches()) {
            hunt.hunger.set(level().getGameTime(), Hunger.Mood.HUNGRY);
        }
    }

    /** Tests: whether she is creeping up on an impala now ({@link LionAmbush}). */
    public boolean ambushCreepForTests() {
        return ambush.step == LionAmbush.Step.CREEP;
    }

    /** Tests: whether she is up and after an impala at a gallop. */
    public boolean ambushRushForTests() {
        return ambush.step == LionAmbush.Step.RUSH;
    }

    /** Where it is in a hunt now (tests). */
    public LionHunt.Stage huntStage() {
        return hunt.stage;
    }

    /** Whether it knows a feast's carcass (kept through a save; tests). */
    public boolean feastKnown() {
        return hunt.feastId != null;
    }

    /** Its prey of the hunt it is on, or null (tests). */
    @Nullable
    public BuffaloEntity huntPrey() {
        return hunt.prey;
    }

    /** Whether it has come to a hunting try yet (the leader's window: a try is taken whatever comes of it; tests). */
    public boolean huntTried() {
        return hunt.tryKey != Long.MIN_VALUE;
    }

    /** Whether it has eaten its fill at a kill (tests). */
    public boolean fedFull() {
        return hunt.full;
    }

    /** Whether it clings to prey now. */
    public boolean holding() {
        return hunt.holding();
    }

    /** The spot of its prey it holds (its prey's spot table's index), or -1 (synced: the screens place it there too). */
    public int holdSpot() {
        return entityData.get(DATA_HOLD);
    }

    void setHoldSpot(int spot) {
        entityData.set(DATA_HOLD, (byte) spot);
    }

    /** Its holds (the clips it grips with, the tick each bites, its jaw then) from its form's spot table (tools/spots.py). */
    public com.antcolonies.entity.body.Spots spots() {
        return com.antcolonies.entity.body.Spots.of(LionEntity.class, com.antcolonies.savanna.SavannaMod.MODID, form.clips);
    }

    /** A doing started: its clip's tick counted on the players' screens too. */
    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (key == DATA_DOING_ID && level().isClientSide) {
            doingSince = tickCount;
            newStrike();
        }
    }

    /**
     * A strike starting rides from where it stands now, on the server and every screen alike (the hunt film, 2026-11-26:
     * a smack struck again while still on the calf was drawn on the last strike's ride, 3.5 blocks off).
     */
    private void newStrike() {
        if (strikeOf(doing()) != null) {
            settle = null;
            if (!level().isClientSide) {
                entityData.set(DATA_STRIKE_WORD, (byte) -1);
            }
        }
    }

    /** The server's word on its strike now: -1 not yet, 0 it grips, 1 it missed. */
    int strikeWord() {
        return entityData.get(DATA_STRIKE_WORD);
    }

    void strikeWord(int word) {
        entityData.set(DATA_STRIKE_WORD, (byte) word);
    }

    /** How long ago its stomach was full, by what is in it (ticks; hungry from {@link LionHunt#HUNGRY}, empty at {@link LionHunt#STOMACH}). */
    public int sinceMeal() {
        return Math.round((1.0F - food()) * LionHunt.STOMACH);
    }

    /** Its stomach was full this long ago. */
    public void setSinceMeal(int ticks) {
        float food = LionHunt.foodAfter(ticks);
        hunt.hunger.set(level().getGameTime(), ticks >= LionHunt.HUNGRY ? Math.min(food, Hunger.PECKISH_ABOVE) : food);
    }

    /** What is in its stomach (0 to 1), and what that makes of it. */
    public float food() {
        return hunt.hunger.food(level().getGameTime());
    }

    public Hunger.Mood hunger() {
        return hunt.mood(this);
    }

    /** Tests: whom she is on her way to, out seeking prey far off, or null. */
    @Nullable
    public PathfinderMob seeksForTests() {
        return hunt.stage == LionHunt.Stage.SEEK && hunt.search != null ? hunt.search.prey() : null;
    }

    /** Its head bead's box: a hit lands only where this touches. */
    AABB headBox() {
        return chain.parts()[0].getBoundingBox();
    }

    /** The gap between the front of its head and someone (blocks, flat). */
    double headGap(Entity e) {
        double dx = e.getX() - getX(), dz = e.getZ() - getZ();
        return Math.sqrt(dx * dx + dz * dz) - measures.headFront() * getScale() - e.getBbWidth() / 2.0;
    }

    /** How far it moves a tick now (blocks, eased). */
    double stride() {
        return stride;
    }

    /** A strike lands: its hit and a light shove along the way it faces. */
    void hitLands(LivingEntity target) {
        if (target.hurt(damageSources().mobAttack(this), (float) getAttributeValue(Attributes.ATTACK_DAMAGE))) {
            float yaw = yBodyRot * Mth.DEG_TO_RAD;
            target.knockback(LionGoals.SHOVE, Mth.sin(yaw), -Mth.cos(yaw));
            target.hurtMarked = true;
            playSound(SoundEvents.RAVAGER_ATTACK, 0.8F, 1.3F);
        }
    }

    /** Faces a place, turning at most {@code step} degrees (never more than it may). */
    void face(double x, double z, float step) {
        double dx = x - getX(), dz = z - getZ();
        if (dx * dx + dz * dz < 0.02) {
            return;
        }
        faceYaw((float) Math.toDegrees(Math.atan2(dz, dx)) - 90.0F, step);
    }

    /** Turns toward a way (degrees), at most {@code step} (and {@link #STAND_TURN} standing); whether it faces that way now. */
    boolean faceYaw(float want, float step) {
        float most = tickCount - movedTick <= WALK_HOLD ? MAX_TURN : STAND_TURN;
        float yaw = Mth.approachDegrees(getYRot(), want, Math.min(step, most));
        setYRot(yaw);
        yBodyRot = yaw;
        yHeadRot = yaw;
        return Math.abs(Mth.wrapDegrees(want - yaw)) < 3.0F;
    }

    private int turnedTick = -100;

    /**
     * Its turn's heading this tick (server; {@link HeavyTurn}'s hook), or null: the move control steers. A turn starts
     * when it walks (its walk gait, no doing, on the ground or only a few ticks off it) on its way and the way ahead on
     * its route (as far on as the clip takes to turn) lies the plan's {@code turns.from} degrees or more off its heading,
     * with room on the route for the turn; it turns that much (at most {@link #TURN_MOST}) by the clip's share, at the
     * walk's play rate, so its box goes round the clip's curve, till the clip's heading is whole. It is left (the screens
     * told) when it stops walking, trots, starts a doing or is off the ground longer than
     * {@link Turns.Hand#AIR_HOLD} ticks (a step down keeps it); after its turn is handed, no new one starts until its clip
     * has played out (no turn chained on a turn: no circling). Every gentler bend of its route, and its way on after a
     * turn clip, is steered as a curve no tighter than its turn clip turns ({@link Turns#steer}; step 5 part 3); a bend
     * tighter than that (at its route's end) the move control turns, as before. The points of its route it has passed
     * are dropped each tick it walks so ({@link Turns#keepUp}).
     */
    @Override
    @Nullable
    public Float handedHeading(boolean moving, float before) {
        if (turnHand == null || turns.of("walk") == null) {
            return null;
        }
        Gaits.Gait walk = gaits.of("walk");
        boolean footed = turnHand.footed();             // (kept fresh every tick: a step down keeps the turn)
        boolean walkingOn = moving && doing() == CALM && !isPassenger() && footed && !isInWater()
                && tickCount - movedTick <= WALK_HOLD && gaits.pick(Gaits.perSize(stride, getScale())) == walk && rider.play() == null;
        return turnHand.heading(walkingOn ? walk : null, clips(), getScale(), stride, before);
    }

    @Override
    public double drawnAhead() {
        return measures.drawAheadPx() * getScale() / 16.0;
    }

    // --- its mood ----------------------------------------------------------------------------------------------------------

    /** Its mood now (synced): the face its face layer shows. */
    public byte mood() {
        return entityData.get(DATA_MOOD);
    }

    /** A calmer mood waits this long after the last change (ticks: 3 s), so the face does not flicker. */
    static final int MOOD_HOLD = 60;

    /**
     * Its mood, looked up (never judged anew): from its temper stage, what it is doing and the part of its day. The
     * temper is the one judge of a player's threat; the mood only shows it.
     */
    byte workOutMood() {
        switch (temper) {
            case WATCH -> {
                return isCub() ? CURIOUS : ALERT;
            }
            case WARN, BLUFF, ATTACK, CALM, RING -> {
                return ANGRY;
            }
            case HIDE -> {
                return FEARFUL;
            }
            default -> {
            }
        }
        if (watched() != null) {
            return isCub() ? CURIOUS : ALERT;
        }
        byte d = doing();
        if (d == MOOD_FLEHMEN) {
            return FLEHMEN;
        }
        if (d == GREET || d == NUZZLE || d == CUB_GROOM || d == PLAY_POUNCE || d == PLAY_WRESTLE) {
            return CONTENT;
        }
        if (lying()) {
            // (the nearest of those it minds: a nearer one in creative hid the next from it, review R21-73)
            if (level().getNearestPlayer(getX(), getY(), getZ(), 24.0, e -> e instanceof Player p && !p.isSpectator() && !p.isCreative()
                    && Attention.playerInReach(p, distanceTo(p), 24.0, 12.0)) != null) {
                return ALERT;                           // a lying lion watched: it lifts its head and stares, and stays down
            }
            return act == LionGoals.Act.REST ? SLEEPY : CONTENT;
        }
        return CONTENT;
    }

    /** Mood urgency: a more urgent mood comes at once, a calmer one only after {@link #MOOD_HOLD}. */
    private static int urgency(byte mood) {
        return switch (mood) {
            case ANGRY, FEARFUL -> 3;
            case ALERT, CURIOUS -> 2;
            case FLEHMEN -> 1;
            default -> 0;
        };
    }

    // --- its body ----------------------------------------------------------------------------------------------------------

    @Override
    public void tick() {
        super.tick();
        Duets.Step played = duet.tick();                // (on its duet's spot this tick, both sides: before the placement)
        placement.afterTick();                          // (placed by its hunt this tick: there, after the game's physics)
        if (!isPassenger()) {
            settle = null;
        } else if (!level().isClientSide && getVehicle() instanceof BuffaloEntity prey && (!hunt.holding() || !prey.isAlive())) {
            settle = null;
            stopRiding();                               // its hold is over (let go, shaken, hit, its prey dying, the hunt ended, a reload): it stands there
        }
        if (!level().isClientSide && !isPassenger() && holdSpot() >= 0) {
            setHoldSpot(-1);
            byte pose = doing();
            if (pose == CLING || pose == THROAT_HOLD || pose == HOLD_SINK || pose == HOLD_DOWN) {
                setDoing(CALM);                         // (these clips go on for ever: nothing else ends them, review R20-6)
            }
        }
        chain.place();
        double moved = Math.abs(com.antcolonies.entity.body.Turns.forward(this));   // (along its heading: its turns swing its box, BUGS 528)
        Gaits.Gait fastest = gaits.order().get(gaits.order().size() - 1);
        if (moved > 0.004 && Gaits.perSize(moved, getScale()) <= fastest.madeFor() * fastest.max()) {
            // a start from standing takes its real first move: a stride kept from the last run would draw its first ticks
            // on a faster gait's legs (BUGS 486); a move faster than its fastest legs go is a jump of place (BUGS 386)
            stride = tickCount - movedTick > WALK_HOLD ? moved : stride + (moved - stride) * 0.5;
            movedTick = tickCount;
        }
        if (Math.abs(Mth.wrapDegrees(yBodyRot - yBodyRotO)) > 1.0F) {
            turnedTick = tickCount;                     // a turn in place shows a slow walk (its feet never skate); both sides
        }
        creptFor = stalking() ? creptFor + 1 : 0;
        if (level().isClientSide) {
            attention.keepOn(watched());
            attention.tick(this);
            return;
        }
        LionAmbush.tick(this, played);
        if (copies != null) {
            copies.check();
        }
        if (den == null) {
            takeDen();
        }
        if (tickCount % HEAL_EVERY == 0 && isAlive() && (tickCount % (HEAL_EVERY * 2) == 0 || !hunt.mood(this).searches())) {
            // its hurts mend slowly (a pride hunts for life, review R20-7), hungry at half the pace: a hurt lioness hunts
            // again only once mended (LionHunt.HUNTS_FROM), so one alone must mend unfed
            heal(getMaxHealth() / HEAL_PARTS);
        }
        heat = galloping() ? Math.min(heat + HEAT_PER_GALLOP, HEAT_MOST) : Math.max(heat - 1, 0);
        if (tickCount % 20 == 0) {
            midday = inMiddayHeat();                    // (the sun and the clock looked at once a second)
        }
        entityData.set(DATA_PANTING, heat > 0 || midday);
        if (rider.play() != null && (hurtTime > 0 || doing() != CALM || isPassenger() || isVehicle() || duet.on() || placement.placed())) {
            rider.cut();                                // hurt, a doing of its own, holding or held, a duet, placed: it stops where it is
        }
        if (tickCount % FREE_EVERY == 1 && !level().noBlockCollision(this, getBoundingBox().deflate(0.05))) {
            free();
        }
        byte d = doing();
        if (d == ROAR && clipTick() == (isCub() ? 5 : 10)) {
            roarSound();
        }
        if (played == Duets.Step.ON && !duet.playing(HUNT_DUETS)) {
            duetBeat();
        }
        endPlayedOut();
        if (tickCount % 5 == 0) {
            byte now = mood(), want = workOutMood();
            if (want != now && (urgency(want) > urgency(now) || tickCount - moodSince >= MOOD_HOLD)) {
                entityData.set(DATA_MOOD, want);
                moodSince = tickCount;
            }
        }
    }

    /**
     * A duet's beats (the server, A's half only, so each is heard once): a cub's play squeak at each touch, a soft growl
     * as it shoves off (my picks: fun, as real cubs mew and growl at play).
     */
    private void duetBeat() {
        Duets.Beat beat = duet.beat();
        Duets.Show show = duet.show();
        if (beat == null || show == null || show.asB()) {
            return;
        }
        if (beat.name().equals("shove_off")) {
            playSound(SoundEvents.CAT_HISS, 0.25F, 1.6F);
        } else if (!beat.name().equals("pounce_launch")) {
            playSound(SoundEvents.CAT_PURREOW, 0.4F, 1.45F + random.nextFloat() * 0.2F);
        }
    }

    /** Its roar: heard far (a male's about 128 blocks, a lioness's 64, a cub's call 16). */
    private void roarSound() {
        switch (form) {
            case MALE -> playSound(SoundEvents.RAVAGER_ROAR, 8.0F, 0.7F);
            case LIONESS -> playSound(SoundEvents.RAVAGER_ROAR, 4.0F, 0.85F);
            case CUB -> playSound(SoundEvents.CAT_PURREOW, 1.0F, 1.3F);
        }
    }

    private void free() {
        AABB box = getBoundingBox();
        BlockPos at = blockPosition();
        for (int r = 1; r <= FREE_REACH; r++) {
            for (int ox = -r; ox <= r; ox++) {
                for (int oz = -r; oz <= r; oz++) {
                    if (Math.max(Math.abs(ox), Math.abs(oz)) != r) {
                        continue;
                    }
                    for (int oy = -1; oy <= 2; oy++) {
                        BlockPos p = at.offset(ox, oy, oz);
                        if (!LandReady.at(level(), p)) {
                            continue;
                        }
                        double x = p.getX() + 0.5, y = p.getY(), z = p.getZ() + 0.5;
                        AABB moved = box.move(x - getX(), y - getY(), z - getZ());
                        if (level().noBlockCollision(this, moved) && !level().containsAnyLiquid(moved)
                                && !level().getBlockState(p.below()).getCollisionShape(level(), p.below()).isEmpty()) {
                            moveTo(x, y, z, getYRot(), getXRot());
                            getNavigation().stop();
                            return;
                        }
                    }
                }
            }
        }
    }

    @Override
    public double getFluidJumpThreshold() {
        return FLOAT_DEPTH * getScale() * (isCub() ? 0.5 : 1.0);
    }

    /**
     * Placed (lying at its feeding spot, clinging to its prey: the framework's {@link Placement}) nothing shoves it off,
     * the dead calf's mother standing by, nor does it shove anything.
     */
    @Override
    public boolean isPushable() {
        return !placement.placed() && super.isPushable();
    }

    /** Lions never shove each other (a pride lies touching, in a row; a shove slid them off their beds). */
    @Override
    protected void doPush(Entity other) {
        if (!placement.placed() && !(other instanceof LionEntity)) {
            super.doPush(other);
        }
    }

    @Override
    protected void tickDeath() {
        deathTime++;
        if (deathTime >= clips().ticks("death") + BLEND && !level().isClientSide() && !isRemoved()) {   // (its death played to its end)
            level().broadcastEntityEvent(this, (byte) 60);
            remove(Entity.RemovalReason.KILLED);
        }
    }

    /** Kept for good: the pride a player left is there when they come back. */
    @Override
    public boolean removeWhenFarAway(double distanceToClosestPlayer) {
        return false;
    }

    /** Drawn whenever any of its body is in view: its box with its hit beads, and a little more for the tail. */
    @Override
    public AABB getBoundingBoxForCulling() {
        return chain.cullingBox(isCub() ? 0.6 : 1.3, 0.3);
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double distanceSqr) {
        double reach = DRAW_DISTANCE * getViewScale();
        return distanceSqr < reach * reach;
    }

    @Override
    public SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, MobSpawnType spawnType, @Nullable SpawnGroupData data) {
        SpawnGroupData out = super.finalizeSpawn(level, difficulty, spawnType, data);
        var follow = getAttribute(Attributes.FOLLOW_RANGE);
        if (follow != null) {
            follow.removeModifiers();               // its 32 is a rule (a hurt lion gives up past it), the same for every lion
        }
        life.setUp(false, level.getRandom());
        life.apply();
        rollCoat(level.getRandom());
        ambush.eager = Hunger.byHand(spawnType);
        hunt.hunger.set(level().getGameTime(), ambush.eager ? Hunger.Mood.STARVING : Hunger.Mood.HUNGRY);   // (a hunt can be set up at once); the world's prides roll theirs
        return out;
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        life.save(tag);
        if (den != null) {
            tag.put("Den", NbtUtils.writeBlockPos(den));
            tag.putFloat("DenYaw", denYaw);
        }
        if (water != null) {
            tag.put("Water", NbtUtils.writeBlockPos(water));
            tag.putInt("WaterAcross", waterAcross);
        }
        tag.putBoolean("Elder", elder);
        tag.putByte("Coat", coat());
        tag.putLong("Drank", drankEvening);
        tag.putLong("Roared", roaredChorus);
        hunt.save(tag, level().getGameTime());
        ambush.save(tag);
        byte d = doing() == GROOM || doing() >= REST_FLIES ? REST : doing();
        if (d == REST || d == SIT) {
            tag.putByte("Lying", d);                    // a lying pride comes back lying, not standing up in front of you
        }
        if (led) {
            tag.putBoolean("Led", true);
        }
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        life.load(tag);
        den = NbtUtils.readBlockPos(tag, "Den").orElse(null);
        denYaw = tag.getFloat("DenYaw");
        water = NbtUtils.readBlockPos(tag, "Water").orElse(null);
        waterAcross = tag.getInt("WaterAcross");
        elder = tag.getBoolean("Elder");
        setCoat(tag.getByte("Coat"));
        drankEvening = tag.contains("Drank") ? tag.getLong("Drank") : Long.MIN_VALUE;
        roaredChorus = tag.contains("Roared") ? tag.getLong("Roared") : Long.MIN_VALUE;
        led = tag.getBoolean("Led");
        hunt.load(tag, level().getGameTime());
        byte lying = tag.getByte("Lying");
        if (lying == REST || lying == SIT) {
            setDoing(lying);
        }
        ambush.load(tag, this);
        life.apply();
    }

    /** What it is about, for tests' messages. */
    public String about() {
        Path p = getNavigation().getPath();
        return form + " den " + den + ", doing " + DOING_CLIPS[Mth.clamp(doing(), 0, DOING_CLIPS.length - 1)] + " for " + doingFor()
                + ", act " + act + ", temper " + temper + (temperOn == null ? "" : " on " + temperOn.getName().getString())
                + ", mood " + MOODS[Mth.clamp(mood(), 0, MOODS.length - 1)] + ", route " + (p == null ? "none" : p.getNextNodeIndex() + "/"
                + p.getNodeCount() + " to " + p.getTarget() + (p.canReach() ? "" : " (can't reach)")) + ", on ground " + onGround()
                + ambush.about() + ", hunt " + hunt.stage + (hunt.holding ? " holding" : "") + ", " + hunt.hunger.about(level().getGameTime()) + (hunt.full ? " full" : "")
                + (seeksForTests() == null ? "" : ", seeks " + seeksForTests().getType().toShortString() + " " + Math.round(distanceTo(seeksForTests())) + " off")
                + (pottering ? ", pottering" : "") + (cubDuet == null ? "" : ", cub duet " + cubDuet) + (copies == null ? "" : ", " + copies);
    }

    /**
     * What its mind is doing, for the in-game camera's recordings (development only; the Motion Studio, phase 0): its
     * doing and how far into its clip, its part of the day and its temper, and its hunt (stage, its prey, whether and
     * where it holds on, its hunger).
     */
    @Override
    public void filmFacts(java.util.Map<String, Object> out) {
        out.put("doing", DOING_CLIPS[Mth.clamp(doing(), 0, DOING_CLIPS.length - 1)]);
        out.put("clip_tick", clipTick());
        out.put("act", act.name());
        out.put("temper", temper.name());
        out.put("stage", hunt.stage.name());
        out.put("holding", hunt.holding());
        if (hunt.holding() && hunt.prey != null && hunt.holdSpot >= 0) {
            out.put("hold_spot", BuffaloEntity.SPOTS.name(hunt.holdSpot));
        }
        if (hunt.prey != null) {
            out.put("prey", hunt.prey.getId());
        }
        out.put("hunger", hunt.hunger.about(level().getGameTime()));
        out.put("ambush", ambush.about());
        String turn = turnHand == null ? null : turnHand.fact();
        if (turn != null) {
            out.put("turn", turn);
        }
        String move = rider.clip();
        if (move != null) {
            out.put("move", move);                      // (a block move's clip)
        }
        out.put("full", hunt.full);
        out.put("panting", panting());
        out.put("age", tickCount);
        Duets.Duet playing = duet.duet();
        out.put("duet", playing == null ? "none" : playing.name());
        if (isCub()) {
            out.put("pottering", pottering);
            out.put("cub_duet", cubDuet == null ? "none" : cubDuet.step());
        }
        if (playing != null) {
            out.put("duet_tick", duet.clipTick());
        }
    }

    // --- sounds (vanilla ones, re-pitched) ----------------------------------------------------------------------------------

    @Override
    protected SoundEvent getAmbientSound() {
        return isCub() ? SoundEvents.CAT_AMBIENT : null;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return isCub() ? SoundEvents.CAT_HURT : SoundEvents.RAVAGER_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return isCub() ? SoundEvents.CAT_DEATH : SoundEvents.RAVAGER_DEATH;
    }

    @Override
    public float getVoicePitch() {
        float base = switch (form) {
            case MALE -> 0.75F;
            case LIONESS -> 0.9F;
            case CUB -> 1.3F;
        };
        return base + (random.nextFloat() - 0.5F) * 0.1F;
    }

    @Override
    public int getAmbientSoundInterval() {
        return 600;
    }

    @Override
    protected void playStepSound(BlockPos pos, BlockState state) {
        playSound(SoundEvents.WOLF_STEP, isCub() ? 0.1F : 0.2F, isCub() ? 1.2F : 0.7F);
    }

    // --- clips -----------------------------------------------------------------------------------------------------------

    private static final java.util.Map<String, RawAnimation> FILM_CLIPS = new java.util.concurrent.ConcurrentHashMap<>();
    private static final java.util.Map<String, RawAnimation> DUET_CLIPS = new java.util.concurrent.ConcurrentHashMap<>();
    private static final RawAnimation IDLE = RawAnimation.begin().thenLoop("idle");
    private static final RawAnimation DEATH = RawAnimation.begin().thenPlayAndHold("death");
    private static final RawAnimation[] FACES = new RawAnimation[MOODS.length];

    static {
        for (int m = 0; m < MOODS.length; m++) {
            FACES[m] = RawAnimation.begin().thenLoop("face_" + MOODS[m]);
        }
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new SteadyController<>(this, "body", BLEND, this::animate).clock((lion, clip, tick) -> {
            double at = lion.duet.clock(clip, tick);    // a duet's clip at the duet's moment, a block move's at the move's
            return at >= 0.0 ? at : lion.rider.clock(clip, tick);
        }));
        // the face's own layer: face_<mood> over the plain loops only (idle, the gaits, sitting, lying); during a one-shot
        // or a whole-body mood clip it stops, as the otter's head layer does, because every lion clip keys the face's
        // bones and the later controller's keys win (a face over the roar would hold its jaw shut)
        controllers.add(new AnimationController<>(this, "face", BLEND, state -> {
            if (!faceShows()) {
                state.getController().forceAnimationReset();
                return PlayState.STOP;
            }
            byte m = mood();
            if (m == FLEHMEN && isCub()) {
                m = CONTENT;                            // (a cub has no flehmen face)
            }
            return state.setAndContinue(FACES[Mth.clamp(m, 0, FACES.length - 1)]);
        }));
    }

    /** Whether its face layer shows: alive, on a plain loop (calm and its gaits, sitting, lying still), not a film clip. */
    public boolean faceShows() {
        if (isDeadOrDying()) {
            return false;
        }
        Component film = getCustomName();
        if (film != null && film.getString().startsWith("film:")) {
            return film.getString().startsWith("film:face:");
        }
        byte d = doing();
        // (a duet's clip carries its whole face, and the pant its open mouth)
        return (d == CALM || d == SIT || d == REST && !panting()) && !duet.on();
    }

    /** Whether it walks (drawing only): it moved within the last few ticks, or is turning in place. */
    public boolean walking() {
        return tickCount - movedTick <= WALK_HOLD || tickCount - turnedTick <= WALK_HOLD;
    }

    /** How fast its looping clips play: 0.92 to 1.08 of their speed, fixed for each lion from its id. */
    public double loopRate() {
        long bits = getUUID().getLeastSignificantBits() ^ getUUID().getMostSignificantBits();
        return 0.92 + 0.16 * (Math.floorMod(bits, 1000L) / 999.0);
    }

    /** Its body plan's turns (null: none). */
    @Nullable
    public Turns turns() {
        return turns;
    }

    /** How far to turn its drawing from its drawn heading this frame so it faces as its turn clip has turned it (degrees; 0: none). */
    public double turnCorrection() {
        return turnHand == null ? 0.0 : turnHand.correction();
    }

    /** Whether this frame draws its walk's own loop (drawing only; asked by its model after the clips are picked). */
    public boolean onWalkLoop() {
        return onWalkLoop;
    }

    /** The walk's turn clips' tightest (degrees a model px at size 1; 0 when it has none): its drawn bow goes no further. */
    public double turnSharpest() {
        Turns.Gait walkTurns = turns == null ? null : turns.of("walk");
        float[] arc = walkTurns == null ? null : clips().arc(walkTurns.left().get(0).clip());
        return arc == null ? 0.0 : Turns.sharpestPerPx(arc, gaits.of("walk").madeFor());
    }

    private PlayState animate(AnimationState<LionEntity> state) {
        onWalkLoop = false;
        AnimationController<LionEntity> player = state.getController();
        player.setAnimationSpeed(1.0);
        player.transitionLength(turnHand == null ? BLEND : turnHand.blend(tickCount, BLEND));   // (out of a played-out turn: one tick)
        if (turnHand != null) {
            turnHand.frame();
        }
        Component film = getCustomName();
        if (film != null && film.getString().startsWith("film:")) {
            String clip = film.getString().startsWith("film:face:") ? "idle" : film.getString().substring(5);
            return state.setAndContinue(FILM_CLIPS.computeIfAbsent(clip, c -> RawAnimation.begin().thenLoop(c)));
        }
        if (isDeadOrDying()) {
            return state.setAndContinue(DEATH);
        }
        String duetClip = duet.clip();
        if (duetClip != null) {                         // a duet wins over everything else it does
            return state.setAndContinue(DUET_CLIPS.computeIfAbsent(duetClip, c -> RawAnimation.begin().thenPlayAndHold(c)));
        }
        com.antcolonies.entity.body.BlockMoves.Play move = rider.play();
        if (move != null) {
            if (move.turning(level().getGameTime())) {
                // turning square to the step on the spot first: its walk at half its pace, its paws stepping round
                player.setAnimationSpeed(0.5);
                return state.setAndContinue(gaits.of("walk").at(getScale()).loop());
            }
            // (its step clip, played once and held, at the move's own time: MoveRider)
            return state.setAndContinue(DUET_CLIPS.computeIfAbsent(rider.clip(), c -> RawAnimation.begin().thenPlayAndHold(c)));
        }
        byte d = doing();
        int id = entityData.get(DATA_DOING_ID);
        if (id != shownDoingId) {
            shownDoingId = id;
            if (d != CALM) {
                player.forceAnimationReset();
            }
        }
        if (d == STALK) {
            // creeping: the stalk at its pace; still between steps, held where it is (crouched, not frozen flat)
            double s = Gaits.perSize(stride, getScale());
            player.setAnimationSpeed(tickCount - movedTick > WALK_HOLD ? 0.0 : gaits.of("stalk").rate(s));
            return state.setAndContinue(clips().anim(clipOf(d)));
        }
        if (d > CALM && d < DOING_CLIPS.length) {
            if (!oneShot(d) && spots().hold(DOING_CLIPS[d]) == null) {
                player.setAnimationSpeed(loopRate());   // (a hold's or a feed's loop at its own pace: its bite is counted in ticks)
            }
            return state.setAndContinue(clips().anim(clipOf(d)));   // (looped or held as its clip file says)
        }
        if (walking()) {
            // its gait by how fast it goes, each clip's pace following its stride (its body plan's gaits), changed on the
            // matching footfall when the old gait can carry the speed (GaitShift); turning in place: a slow walk at half
            // its pace, its feet never skating (its stride still holds the last run's speed: a turn is judged by its own)
            boolean turning = tickCount - movedTick > WALK_HOLD;
            // (a cub plays a gait's young clip where its plan names one: Gait.at)
            Gaits.Gait walk = gaits.of("walk").at(getScale());
            double s = turning ? 0.5 * walk.madeFor() : Gaits.perSize(stride, getScale());
            if (turnHand != null && turns.of(walk.clip()) != null) {
                // a sharp turn at a walk: the server's turn clip, entered nearest where this screen's walk is; at its end
                // the walk goes on from its start, the same pose (the Motion Studio phase 3, part C step 5)
                String turnClip = turnHand.drawn(clips(), player, g -> gaits.of(g).at(getScale()).rate(s), tickCount,
                        Mth.rotLerp(state.getPartialTick(), yBodyRotO, yBodyRot));
                if (turnClip != null) {
                    player.setAnimationSpeed(walk.rate(s));
                    return state.setAndContinue(clips().anim(turnClip));
                }
            }
            Gaits.Gait gait = gaitShift.shown(turning ? walk : gaits.pick(s).at(getScale()), s, player);
            player.setAnimationSpeed(gait.rate(s));
            onWalkLoop = !turning && gait == walk;
            return state.setAndContinue(gait.loop());
        }
        player.setAnimationSpeed(loopRate());
        return state.setAndContinue(IDLE);
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return cache;
    }

    @Override
    public void setId(int id) {
        super.setId(id);
        if (chain != null) {
            chain.setIds(id);
        }
    }

    @Override
    public boolean isMultipartEntity() {
        return true;
    }

    @Override
    public net.neoforged.neoforge.entity.PartEntity<?>[] getParts() {
        return chain.parts();
    }
}
