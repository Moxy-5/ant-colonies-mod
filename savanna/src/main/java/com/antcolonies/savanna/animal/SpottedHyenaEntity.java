package com.antcolonies.savanna.animal;

import java.util.Comparator;
import java.util.List;

import javax.annotation.Nullable;

import com.antcolonies.animal.AnimalLife;
import com.antcolonies.animal.Attention;
import com.antcolonies.animal.HasLife;
import com.antcolonies.animal.TrueFloors;
import com.antcolonies.colony.Colony;
import com.antcolonies.colony.GroundTop;
import com.antcolonies.colony.LandReady;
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
import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.registry.SavannaEntities;
import com.antcolonies.savanna.registry.SavannaSounds;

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
 * The spotted hyena (2026-12-21, {@code docs/plans/spotted-hyena.md}; Neon's model, two coats, the dark cub's coat, 22 clips
 * and voice, {@code docs/handoff/spotted_hyena.md}): the clan that comes out at dusk and eats what others killed, bones and
 * all. Animals are fun first: every number my pick.
 * <p>
 * A clan is the hyenas within {@link #CLAN_REACH}, led by a grown female ({@link #leader}); the world sends one and it brings
 * its clan ({@link #bringClan}). Alone it runs from lions; three grown ones or more stand their ground ({@link #stands}) in a
 * bluff, till a lion comes at them in earnest and they scatter. Two at one body fight over its leg bone, a duet
 * ({@link #DUETS}, {@link SpottedHyenaTug}). Its stomach ({@link Hunger}) empties by the hour, and with nothing dead to smell a
 * clan runs down an impala ({@link SpottedHyenaHunt}), or, hungry, goes out to find one ({@link SpottedHyenaSearch}). The rest of its nights and days: {@link SpottedHyenaGoals}.
 */
public class SpottedHyenaEntity extends PathfinderMob implements GeoEntity, HasLife, IdleMoments.Idler<SpottedHyenaEntity>, com.antcolonies.debug.FilmFacts {
    /** What it is doing (synced). Calm is standing, or on the move. */
    public static final byte CALM = 0, SIT_DOWN = 1, SIT = 2, SIT_UP = 3, REST_DOWN = 4, REST = 5, REST_UP = 6, DRINK = 7,
            BITE = 8, SNIFF = 9, LAUGH = 10, BRISTLE = 11, FEED = 12, CRUNCH = 13, HURT = 14, RUN_BITE = 15;
    /** Its idle moments that it has alone ({@link SpottedHyenaMoments}). */
    public static final byte SCRATCH_EAR = 16, YAWN_STRETCH = 17, ROLL_BACK = 18, CUB_SHY = 19, CUB_DOZE = 20, CUB_WHOOP = 21, CUB_STICK = 22;
    /** Each doing's clip, by its number (calm: standing, {@code idle}). */
    static final String[] DOING_CLIPS = {"idle", "sit_down", "sit", "sit_up", "rest_down", "rest", "rest_up", "drink", "bite",
            "sniff", "laugh", "threat_bristle", "feed", "bone_crunch", "hurt", "run_bite",
            "scratch_ear", "yawn_stretch", "roll_back", "cub_shy", "cub_doze", "cub_whoop", "cub_stick"};
    /** The clips' beats (clip ticks, Neon's card): the voice, the jaws' snap, a bone's crack, the tear of meat; and two loops' lengths. */
    static final int LAUGH_AT = 1, GROWL_AT = 1, BARK_AT = 3, SNAP_AT = 6, CRACK_AT = 3, TEAR_AT = 18, FEED_LOOP = 48, CRUNCH_LOOP = 32;

    /** The stick in a cub's mouth ({@link #stick}): none, one to play with, or the longer one two pull at. */
    public static final byte NO_STICK = 0, STICK = 1, LONG_STICK = 2;

    /** Its two grown coats (synced, saved): sandy ochre, and about one in three pale ash. A cub wears the dark cub's. */
    public static final byte COAT_OCHRE = 0, COAT_ASH = 1;
    static final float ASH_SHARE = 0.35F;

    /** Drawn at the model's 16 px a block; a cub at its life's size of it (0.55, {@code animal_life/spotted_hyena.json}). */
    public static final float MODEL_SCALE = 1.0F;
    /** The clips' blend (ticks), read by {@code tools/clip_check.py} (its plan's {@code checks.blend}). */
    public static final int BLEND = 6;
    /** Within this many blocks of a player it is never removed. */
    static final double KEEP_NEAR = 96.0;
    /** Its paces on level land (blocks a second): walking, trotting, loping, and running for its life. */
    public static final double WALK_PACE = 0.9, TROT_PACE = 2.1, LOPE_PACE = 3.2, FLEE_PACE = 6.0;
    /** It moved within this many ticks: it is drawn on the move. */
    static final int WALK_HOLD = 3;
    /** It turns at most this much a tick (degrees) on the move, and on the spot to face something. */
    static final float MAX_TURN = 40.0F, FACE_TURN = 14.0F;

    /** Hyenas within this many blocks are one clan; those within {@link #TOGETHER} count when it comes to standing up to a lion. */
    static final double CLAN_REACH = 32.0, TOGETHER = 12.0;
    /** This many grown ones together stand their ground. */
    public static final int BOLD_CLAN = 3;
    /** It minds a grown lion within this many blocks. */
    static final double LION_REACH = 16.0;
    /** Ticks a clan that a lion came at has lost its nerve for, it lets a lion be after its bluff for, and it snaps back at whoever hurt it. */
    static final int NERVE_TICKS = 1200, BLUFFED_TICKS = 1200, SNAP_TICKS = 160;
    /** A full stomach is empty after this long (ticks: two and a half days; at half of it a clan of five ate ten impala in six days), and a meal: bites from just hungry to full. */
    static final int STOMACH_TICKS = 60000, MEAL = 10;
    /** What a bite fills, and how full it eats itself once it has begun (shares of a stomach). */
    static final float BITE_FILLS = (1.0F - Hunger.PECKISH_ABOVE) / MEAL, BRIM = 1.0F - BITE_FILLS / 2.0F;
    /** A clan is as hungry as this part of its grown ones is: one in so many. */
    static final int CLAN_PART = 3;
    /** Starving at a carcass they stand up to lions with this many. */
    static final int STARVING_CLAN = 2;
    /** Its day's rest: from 5:30 to 18:00 (the day clock: 0 is 6:00); each its own few minutes later. */
    static final int REST_FROM = 23500, REST_TO = 12000;

    private static final EntityDataAccessor<Byte> DATA_LIFE = AnimalLife.dataFor(SpottedHyenaEntity.class);
    private static final EntityDataAccessor<Byte> DATA_DOING = SynchedEntityData.defineId(SpottedHyenaEntity.class, EntityDataSerializers.BYTE);
    /** Counted up at every doing started, so the same one-shot started again plays from its start. */
    private static final EntityDataAccessor<Integer> DATA_DOING_ID = SynchedEntityData.defineId(SpottedHyenaEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Byte> DATA_COAT = SynchedEntityData.defineId(SpottedHyenaEntity.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<CompoundTag> DATA_MOVE = SynchedEntityData.defineId(SpottedHyenaEntity.class, EntityDataSerializers.COMPOUND_TAG);
    /** Its half of the duet it plays now (synced, never saved: after a load it is simply free). */
    private static final EntityDataAccessor<CompoundTag> DATA_DUET = SynchedEntityData.defineId(SpottedHyenaEntity.class, EntityDataSerializers.COMPOUND_TAG);
    /** Whether it holds a leg bone in its jaws, on its way to fight over it (synced, never saved). */
    private static final EntityDataAccessor<Boolean> DATA_LEG = SynchedEntityData.defineId(SpottedHyenaEntity.class, EntityDataSerializers.BOOLEAN);

    /** The stick a cub plays with, in its mouth (synced, never saved). */
    private static final EntityDataAccessor<Byte> DATA_STICK = SynchedEntityData.defineId(SpottedHyenaEntity.class, EntityDataSerializers.BYTE);

    /** Its duets: the tug of war over a leg of meat ({@code docs/plans/hyena-hunting-clips.md}), and its idle moments with another. */
    public static final Duets DUETS = Duets.of(SpottedHyenaEntity.class, SavannaMod.MODID, "spotted_hyena");

    /** Its block moves (Neon's {@code step_up} and {@code step_down}, at a walk). */
    public static final BlockMoves MOVES = BlockMoves.of(SpottedHyenaEntity.class, SavannaMod.MODID, "spotted_hyena");
    /** Who leads a clan: a grown female before a grown male before a cub, then the lower id, so every member picks the same one. */
    private static final Comparator<SpottedHyenaEntity> LEADS = Comparator.comparing(SpottedHyenaEntity::isCub)
            .thenComparing(h -> h.life.isMale()).thenComparing(Entity::getUUID);

    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    private final AnimalLife life;
    /** Its gaits from its body plan, and its postures and the clips between them. */
    final Gaits gaits = BodyPlans.gaitsOf("spotted_hyena");
    final ClipMap clipMap = BodyPlans.clipMapOf("spotted_hyena");
    /** The gait drawn (client): a change waits for the stride's matching moment. */
    private final GaitShift gaitShift = new GaitShift();
    /**
     * Rides a grown one up and down a block at a walk; faster, or smaller, it takes Minecraft's own step. Its body 1.15 blocks
     * ahead of its box's middle to the nose, 0.85 behind to the tail and 1.34 tall, its paws 2.72 px out (its geo, 2026-12-21).
     */
    private final MoveRider rider = new MoveRider(this, new MoveRider.Setup(MOVES, DATA_MOVE)
            .edge(MoveRider.Edge.UP, "step_up").edge(MoveRider.Edge.DOWN, "step_down")
            .modelScale(MODEL_SCALE).feetOut(2.72).body(1.15, 0.85, 1.34).smallest(0.9));

    /** In a duet its place is set each tick. */
    final Placement placement = new Placement(this);
    private final Duets.Player duet = new Duets.Player(this, DUETS, DATA_DUET, placement);
    /** The tug of war it is in, from the walk to its place on (both hold the same one), or null. */
    @Nullable
    SpottedHyenaTug tug;
    /** The small things it does by chance while nothing is the matter. */
    final SpottedHyenaMoments moments = new SpottedHyenaMoments(this);
    /** The hunt it runs in with its clan, or null; and the world's time before which its clan starts no other. */
    @Nullable
    SpottedHyenaHunt hunt;
    long huntAfter;
    /** Leading its clan out to prey it cannot see yet ({@link SpottedHyenaSearch}), and at what pace (blocks a second). Not saved. */
    boolean out;
    double outPace = LOPE_PACE;

    /** The game tick its doing started. */
    private int doingSince;
    /** The last tick it moved, and how far a tick, eased (for the clips). */
    private int movedTick = -100;
    private double stride;
    /** Drawing only: the doing whose clip was last started. */
    private int shownDoingId = -1;
    /**
     * Drawing only: its running bite. It starts and ends in step with the sprint (its first and last frame are the sprint's at
     * 0 of its loop), so it waits for the stride to come round, and both changes are made without a blend. And the sprint's
     * clip tick last seen.
     */
    private static final int NO_BITE = 0, STRIDE_COMES = 1, BITES = 2;
    private int runBite = NO_BITE;
    private double strideSeen;

    /** Its clan as last looked for, its leader, and the tick it looks again. */
    private List<SpottedHyenaEntity> clan = List.of();
    @Nullable
    private SpottedHyenaEntity leader;
    private int clanCheck;

    /** What it runs from (or, not in a panic, only backs off from), till it is this far off or till this tick. */
    @Nullable
    Entity fright;
    boolean panic;
    double clearAt;
    private int frightUntil;
    /** The lion or cheetah it stands up to now, and since when. */
    @Nullable
    LivingEntity rival;
    int rivalSince;
    /** Till when (its tick) it lets lions, and cheetahs, be after its bluff; and till when a clan scattered by a lion does not stand again. */
    private int lionsLetBe, cheetahsLetBe, nerveLost;
    /** Whom it snaps back at, and until when. */
    @Nullable
    LivingEntity foe;
    int foeUntil;
    /** The carcass it is going to or eats at, and which place round it is its own (-1: none). */
    @Nullable
    RemainsEntity food;
    int place = -1;
    /** Carcasses it found no way to, left out for a while: the next one is not (review R20-83). */
    final GivenUp noWay = new GivenUp();
    /** How full it is; and whether it is in the middle of a meal (it eats on to the brim, not only till it is no more hungry). */
    final Hunger hunger = new Hunger(STOMACH_TICKS);
    boolean meal;
    /** The night it last drank. */
    long drankNight = -1;
    private final Wariness players = new Wariness();
    /** Led by a game test or the film camera ("Led:1b"): its own goals are off, so only where it is sent moves it. */
    public boolean led;

    /** Where its eyes go (drawn only, {@code client/SpottedHyenaModel}): a lion or a cheetah near, a player within 10, else anything stirring within 8. */
    public final Attention attention = new Attention(20.0, SpottedHyenaEntity::catchesEye);

    public SpottedHyenaEntity(EntityType<? extends SpottedHyenaEntity> type, Level level) {
        super(type, level);
        life = new AnimalLife(this, DATA_LIFE);
        moveControl = new HeavyTurn(this, MAX_TURN, new RunUp(this, 1.0, () -> 5.0, 6.5,
                () -> doing() == CALM && !duet.on()));   // (picks: a runner over distance, no sprinter)
        hunger.set(level.getGameTime(), Hunger.Mood.HUNGRY);  // (one from an egg or a command; the world's own and a saved one get theirs after)
    }

    public static AttributeSupplier.Builder createAttributes() {
        return PathfinderMob.createMobAttributes().add(Attributes.MAX_HEALTH, 24.0).add(Attributes.MOVEMENT_SPEED, 0.3)
                .add(Attributes.STEP_HEIGHT, 1.0).add(Attributes.ATTACK_DAMAGE, 4.0).add(Attributes.FOLLOW_RANGE, 56.0);
    }

    /** Minecraft's ground route finder reading a square's floor truly: no route onto a root step on a block (BUGS 567). */
    @Override
    protected PathNavigation createNavigation(Level level) {
        return TrueFloors.ground(this, level);
    }

    @Override
    protected void registerGoals() {
        SpottedHyenaGoals.register(this, goalSelector);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        AnimalLife.define(builder, DATA_LIFE);
        builder.define(DATA_DOING, CALM);
        builder.define(DATA_DOING_ID, 0);
        builder.define(DATA_COAT, COAT_OCHRE);
        MoveRider.define(builder, DATA_MOVE);
        Duets.Player.define(builder, DATA_DUET);
        builder.define(DATA_LEG, false);
        builder.define(DATA_STICK, NO_STICK);
    }

    @Override
    public Duets.Player duet() {
        return duet;
    }

    /** Whether it holds a leg bone in its jaws (its renderer draws it). */
    public boolean holdsLeg() {
        return entityData.get(DATA_LEG);
    }

    void holdLeg(boolean holds) {
        entityData.set(DATA_LEG, holds);
    }

    /** The stick in its mouth (its renderer draws it), 0: none. */
    public byte stick() {
        return entityData.get(DATA_STICK);
    }

    void holdStick(byte stick) {
        entityData.set(DATA_STICK, stick);
    }

    // --- its idle moments ({@link IdleMoments}) -------------------------------------------------------------------------

    @Override
    public IdleMoments<SpottedHyenaEntity> idles() {
        return moments.idles;
    }

    @Override
    public boolean atEase() {
        return isAlive() && free() && !frightened() && rival == null && foe == null && food == null && hunt == null && tug == null && !leader().out
                && hurtTime == 0 && !isInWater() && !isPassenger();
    }

    @Override
    public boolean toFeet() {
        return onFeet();
    }

    @Override
    public void act(String clip) {
        setDoing(doingOf(clip));
    }

    @Override
    public boolean acts(String clip) {
        return doing() == doingOf(clip) && !playedOut();
    }

    /** (Lying down, or yelping, it goes on with that.) */
    @Override
    public void stopActing() {
        if (doing() >= SCRATCH_EAR || doing() == SNIFF || doing() == CRUNCH) {
            setDoing(CALM);
        }
    }

    @Override
    public double stroll(boolean far) {
        return speedFor(far ? TROT_PACE : WALK_PACE);
    }

    @Override
    public IdleMoments.Before before(String moment, int ticks) {
        return moments.before(moment, ticks);
    }

    @Override
    public boolean after(String moment, int ticks) {
        return moments.after(ticks);
    }

    /** What it was fighting over it lets go of (both do), if it was. */
    private void letGo() {
        if (tug != null) {
            tug.end(false);
        }
    }

    // --- its life and look --------------------------------------------------------------------------------------------

    @Override
    public AnimalLife life() {
        return life;
    }

    /** Whether it is a cub: small, in the dark coat (after that a teen is a small grown one). */
    public boolean isCub() {
        return life.isYoung();
    }

    @Override
    public void grew() {
        var hp = getAttribute(Attributes.MAX_HEALTH);
        double max = isCub() ? 10.0 : 24.0;
        if (hp != null && hp.getBaseValue() != max) {
            boolean whole = getHealth() >= getMaxHealth();
            hp.setBaseValue(max);
            setHealth(whole ? (float) max : Math.min(getHealth(), (float) max));
        }
        refreshDimensions();                                 // (its box takes its size at once, not a tick after a load)
    }

    /** Makes it a cub (a clan's own, and tests). */
    public void becomeCub() {
        life.setUp(true, random);
        grew();
    }

    public byte coat() {
        return entityData.get(DATA_COAT);
    }

    public void setCoat(byte coat) {
        entityData.set(DATA_COAT, coat == COAT_ASH ? COAT_ASH : COAT_OCHRE);
    }

    // --- its clan -----------------------------------------------------------------------------------------------------

    /** The other living hyenas within {@link #CLAN_REACH} (looked for again every two seconds). Server side. */
    List<SpottedHyenaEntity> clan() {
        if (tickCount >= clanCheck || leader != null && !leader.isAlive()) {
            clanCheck = tickCount + 40;
            clan = level().getEntitiesOfClass(SpottedHyenaEntity.class, getBoundingBox().inflate(CLAN_REACH, 12.0, CLAN_REACH),
                    o -> o != this && o.isAlive());
            leader = this;
            for (SpottedHyenaEntity o : clan) {
                if (LEADS.compare(o, leader) < 0) {
                    leader = o;
                }
            }
        }
        return clan;
    }

    /** The one its clan keeps near (itself, if it leads or is alone). */
    SpottedHyenaEntity leader() {
        clan();
        return leader == null ? this : leader;
    }

    /** How many grown ones stand together here, itself counted. */
    public int strength() {
        int n = isCub() ? 0 : 1;
        for (SpottedHyenaEntity o : clan()) {
            if (o.isAlive() && !o.isCub() && distanceToSqr(o) < TOGETHER * TOGETHER) {
                n++;
            }
        }
        return n;
    }

    /**
     * Whether it would stand up to this many lions: a grown one, its nerve not just lost, three or more together and more than
     * they; at a carcass ({@code kill}) a starving clan also two together, and as many as they.
     */
    boolean stands(int lions, boolean kill) {
        int n = strength();
        return !isCub() && tickCount >= nerveLost
                && (n >= BOLD_CLAN && n > lions || kill && n >= STARVING_CLAN && n >= lions && clanIs(Hunger.Mood.STARVING));
    }

    /** How many grown ones its clan has, itself counted, near or strayed. */
    int grownInClan() {
        int n = isCub() ? 0 : 1;
        for (SpottedHyenaEntity o : clan()) {
            n += o.isAlive() && !o.isCub() ? 1 : 0;
        }
        return n;
    }

    /** Whether its clan is this hungry or more: one in {@link #CLAN_PART} of its grown ones is (so one empty stomach never drags five full ones about). */
    boolean clanIs(Hunger.Mood mood) {
        int n = isCub() || mood().compareTo(mood) < 0 ? 0 : 1;
        for (SpottedHyenaEntity o : clan()) {
            n += o.isAlive() && !o.isCub() && o.mood().compareTo(mood) >= 0 ? 1 : 0;
        }
        return n > 0 && n * CLAN_PART >= grownInClan();
    }

    // --- its night and day (the one shared day clock) -----------------------------------------------------------------

    /** The day clock where it is, its own few minutes behind (0 is 6:00, 24,000 a day, counting on over the days). */
    private long clock() {
        return Colony.dayTimeAt(level(), blockPosition()) - Math.floorMod(getUUID().hashCode(), 300);
    }

    /** Whether it is its time to lie up: from first light to dusk. */
    public boolean restTime() {
        long t = Math.floorMod(clock(), 24000L);
        return t >= REST_FROM || t < REST_TO;
    }

    /** Which night it is (one number from 18:00 to 18:00). */
    long night() {
        return Math.floorDiv(clock() + 12000L, 24000L);
    }

    /** What its stomach makes of it now. */
    Hunger.Mood mood() {
        return hunger.mood(level().getGameTime());
    }

    /** Whether it would eat: anything but full. */
    public boolean hungry() {
        return mood() != Hunger.Mood.FULL;
    }

    /** Whether it can eat no more. */
    boolean brimful() {
        return hunger.food(level().getGameTime()) >= BRIM;
    }

    /** A bite's worth eaten. */
    void ateABite() {
        hunger.ate(level().getGameTime(), BITE_FILLS);
    }

    // --- what it does -------------------------------------------------------------------------------------------------

    boolean free() {
        return !led;
    }

    public byte doing() {
        return entityData.get(DATA_DOING);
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

    /** A doing whose clip plays once (its clip file says so). */
    static boolean oneShot(byte doing) {
        return doing > CALM && doing < DOING_CLIPS.length && !clips().loops(DOING_CLIPS[doing]);
    }

    /** Whether its doing is a one-shot that has played out. */
    boolean playedOut() {
        byte d = doing();
        return oneShot(d) && clipTick() >= clips().ticks(DOING_CLIPS[d]);
    }

    /** The doing whose clip this is (calm: a clip that is none of them). */
    private static byte doingOf(String clip) {
        return (byte) Math.max(CALM, List.of(DOING_CLIPS).indexOf(clip));
    }

    /** Asks for a doing: its clip map walks the way there (up first, or down, then the clip). True once on it. */
    boolean want(byte doing) {
        setDoing(doingOf(clipMap.toward(DOING_CLIPS[doing()], playedOut(), DOING_CLIPS[doing])));
        return doing() == doing;
    }

    /** Asks to be on its feet to move off: up from lying or sitting first, a standing clip stopped. True once it may. */
    boolean onFeet() {
        String way = clipMap.way(DOING_CLIPS[doing()], playedOut(), ClipMap.STANDING);
        setDoing(way == null ? CALM : doingOf(way));
        return way == null;
    }

    /** Whether it lies or sits (or is on its way down or up). */
    public boolean down() {
        byte d = doing();
        return d >= SIT_DOWN && d <= REST_UP;
    }

    /** The speed setting that moves it this many blocks a second on level land (the honey badger's sum); a cub's legs are shorter. */
    double speedFor(double blocksPerSecond) {
        return Math.sqrt(blocksPerSecond * Mth.clamp(getScale(), 0.6F, 1.0F) / 20.0 * 0.454) / getAttributeValue(Attributes.MOVEMENT_SPEED);
    }

    // --- what it fears, and what it stands up to ----------------------------------------------------------------------

    private static double catchesEye(Entity seen, double distance, boolean moving) {
        if (seen instanceof Player p) {
            return Attention.playerInReach(p, distance, 10.0, 5.0) && !p.isSpectator() ? 0.6 : 0;
        }
        if (seen instanceof LionEntity || seen instanceof CheetahEntity) {
            return 0.4;
        }
        return moving && distance < 8.0 ? 1.5 : 0;
    }

    /** Whether it runs or backs off from something now. */
    public boolean frightened() {
        return fright != null && fright.isAlive() && tickCount < frightUntil;
    }

    /** Runs for its life till it is 28 blocks off; whatever it was at is dropped. */
    void runFrom(Entity from) {
        fright(from, true, 28.0);
    }

    /** Backs off at a lope till it is this far off. */
    void backOff(Entity from, double clear) {
        fright(from, false, clear);
    }

    private void fright(Entity from, boolean inPanic, double clear) {
        letGo();
        fright = from;
        panic = inPanic;
        clearAt = clear;
        frightUntil = tickCount + 240;
        rival = null;
        foe = null;
        food = null;
    }

    /** It has bluffed long enough: it lets this one be for a while, and with nothing here to hold it moves off. */
    void bluffed(LivingEntity by) {
        if (by instanceof LionEntity) {
            lionsLetBe = tickCount + BLUFFED_TICKS;
        } else {
            cheetahsLetBe = tickCount + BLUFFED_TICKS;
        }
        rival = null;
        if (food == null) {
            backOff(by, 26.0);
        }
    }

    /**
     * Looks about twice a second. A lion that is after a hyena scatters the clan; another grown one within
     * {@link #LION_REACH} sends it running if it is alone, a cub or outnumbered, and else is stood up to; so is a cheetah near
     * the carcass it is after, even by one alone. A player coming near (7 blocks, crouching 3; one who keeps still a while is
     * minded no more) it backs off from, but a clan at its meal or on a hunt, and two at a tug of war, let them come to 3 and a half.
     */
    private void watch() {
        if ((tickCount + getId()) % 10 != 0) {
            return;
        }
        LionEntity lion = null;
        CheetahEntity cheetah = null;
        Player player = null;
        int lions = 0;
        for (Entity e : level().getEntities(this, getBoundingBox().inflate(LION_REACH, 6.0, LION_REACH))) {
            if (e instanceof LionEntity l && l.isAlive() && !l.isCub() && !l.frozen()) {
                if (l.angryAt() instanceof SpottedHyenaEntity) {
                    scatter(l);
                    return;
                }
                lions++;
                lion = nearer(lion, l);
            } else if (e instanceof AfricanElephantEntity elephant && elephant.isAlive() && distanceTo(elephant) < elephant.scareReach()) {
                if (!frightened()) {
                    backOff(elephant, elephant.scareReach() + 6.0);
                }
                return;
            } else if (e instanceof CheetahEntity c && c.isAlive()) {
                cheetah = nearer(cheetah, c);
            } else if (e instanceof Player p && !p.isSpectator() && !p.isInvisible() && players.minds(p, tickCount)
                    && distanceTo(p) < (p.isCrouching() ? 3.0 : tug != null || hunt != null || food != null && strength() >= BOLD_CLAN ? 3.5 : 7.0)) {
                player = nearer(player, p);
            }
        }
        if (foe != null) {
            return;
        }
        if (lion != null) {
            boolean kill = food != null || clanIs(Hunger.Mood.STARVING) && !level().getEntitiesOfClass(RemainsEntity.class,
                    getBoundingBox().inflate(LION_REACH, 6.0, LION_REACH), RemainsEntity::carcass).isEmpty();
            if (isCub() && leader() != this && leader().stands(lions, kill)) {
                if (distanceTo(lion) < 8.0) {
                    backOff(lion, 14.0);                     // behind the grown ones
                }
            } else if (!stands(lions, kill)) {
                runFrom(lion);
            } else if (rival == null && !frightened() && (tickCount >= lionsLetBe || distanceTo(lion) < 2.5)) {
                standUpTo(lion);
            }
        } else if (cheetah != null && food != null && rival == null && !isCub() && tickCount >= cheetahsLetBe) {
            standUpTo(cheetah);
        }
        if (player != null && rival == null && !frightened()) {
            backOff(player, 14.0);
        }
    }

    @Nullable
    private <T extends Entity> T nearer(@Nullable T a, T b) {
        return a == null || distanceToSqr(b) < distanceToSqr(a) ? b : a;
    }

    private void standUpTo(LivingEntity e) {
        letGo();
        rival = e;
        rivalSince = tickCount;
    }

    /** A lion comes at them in earnest: the whole clan runs, and does not stand up to a lion again for a minute. */
    private void scatter(LivingEntity from) {
        lostNerve(from);
        for (SpottedHyenaEntity o : clan()) {
            o.lostNerve(from);
        }
    }

    private void lostNerve(LivingEntity from) {
        nerveLost = tickCount + NERVE_TICKS;
        if (free()) {
            runFrom(from);
        }
    }

    /**
     * Hurt by a lion, the clan scatters. By anything else: three or more grown ones together snap back for eight seconds;
     * fewer (or a cub, or at one that cannot be hurt) run, and those near with it.
     */
    @Override
    public boolean hurt(DamageSource source, float amount) {
        boolean hit = super.hurt(source, amount);
        if (!hit || level().isClientSide || !isAlive() || !free() || !(source.getEntity() instanceof LivingEntity by) || by instanceof SpottedHyenaEntity) {
            return hit;
        }
        if (!down()) {
            setDoing(HURT);
        }
        if (by instanceof LionEntity) {
            scatter(by);
            return true;
        }
        boolean back = Anger.canBeFoe(by) && strength() >= BOLD_CLAN;
        meet(by, back);
        for (SpottedHyenaEntity o : clan()) {
            if (o.free() && distanceToSqr(o) < 16.0 * 16.0) {
                o.meet(by, back);
            }
        }
        return true;
    }

    /** A clan mate or itself is hurt by this one: it snaps back, or runs. */
    private void meet(LivingEntity by, boolean back) {
        if (!back || isCub()) {
            runFrom(by);
            return;
        }
        letGo();
        fright = null;
        rival = null;
        food = null;
        foe = by;
        foeUntil = tickCount + SNAP_TICKS;
    }

    // --- its body -----------------------------------------------------------------------------------------------------

    /** Its block moves' rider (both sides). */
    public MoveRider rider() {
        return rider;
    }

    /** On a block move its move places it; else it walks as any animal. */
    @Override
    public void travel(Vec3 travelVector) {
        if (!rider.travel(mayStartMove())) {
            super.travel(travelVector);
        }
    }

    /** Whether a block move may start: calm at a walk (faster, or in a duet: Minecraft's own step). */
    private boolean mayStartMove() {
        return doing() == CALM && !duet.on() && !frightened() && foe == null && !isDeadOrDying()
                && "walk".equals(gaits.pick(Gaits.perSize(stride, drawnSize())).clip());
    }

    @Override
    public void tick() {
        super.tick();
        duet.tick();                                         // (on its spot this tick: before the placement)
        placement.afterTick();
        rider.noteMoved();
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
        if (rider.play() != null && (hurtTime > 0 || doing() != CALM || duet.on())) {
            rider.cut();                                     // hurt, or a doing of its own: it stops where it is
        }
        if (!isAlive()) {
            letGo();
            moments.tick();                                  // (no stick stays in a dead one's mouth)
            return;
        }
        voice();
        moments.tick();
        if (tug != null) {
            SpottedHyenaTug.sounds(this);
        } else if (duet.on()) {
            SpottedHyenaMoments.sounds(this);
        }
        if (led) {
            return;
        }
        watch();
        if (playedOut()) {
            setDoing(doingOf(clipMap.after(DOING_CLIPS[doing()])));   // what its clip map says it leads into
        }
    }

    /** Its voice and its jaws, at its clips' own beats (a loop's growl every third time round). */
    private void voice() {
        int t = clipTick();
        switch (doing()) {
            case LAUGH -> sound(t == LAUGH_AT, SavannaSounds.HYENA_LAUGH.get(), 2.0F);
            case BRISTLE -> sound(t >= 0 && t % (3 * clips().ticks("threat_bristle")) == GROWL_AT, SavannaSounds.HYENA_GROWL.get(), 1.5F);
            case RUN_BITE -> sound(t == SpottedHyenaHunt.TEETH - BLEND - 2, SavannaSounds.HYENA_BITE.get(), 1.0F);
            case BITE -> sound(t == BARK_AT, SavannaSounds.HYENA_BITE.get(), 1.0F);
            case CRUNCH -> sound(t >= 0 && t % CRUNCH_LOOP == CRACK_AT, SavannaSounds.HYENA_BONE_CRUNCH.get(), 1.0F);
            default -> {
            }
        }
    }

    private void sound(boolean now, SoundEvent sound, float volume) {
        if (now) {
            playSound(sound, volume, getVoicePitch());
        }
    }

    /** Whether it is on the move (drawing only): it moved within the last {@link #WALK_HOLD} ticks. */
    public boolean walking() {
        return tickCount - movedTick <= WALK_HOLD;
    }

    /** Its drawn size (its life's size times its model's scale): its stride's yardstick. */
    private double drawnSize() {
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

    /** Kept near a player, else removed far away (Minecraft's own rule past 128); but never on the way to its food, or at it. */
    @Override
    public boolean removeWhenFarAway(double distanceToClosestPlayer) {
        return distanceToClosestPlayer > KEEP_NEAR * KEEP_NEAR && !hasCustomName() && !led && hunt == null && food == null && !leader().out;
    }

    /** Lying, sitting, in a duet or an idle moment, nothing pushes it about. */
    @Override
    public boolean isPushable() {
        return !down() && !placement.placed() && doing() < SCRATCH_EAR && super.isPushable();
    }

    @Override
    protected void doPush(Entity other) {
        if (!placement.placed()) {
            super.doPush(other);
        }
    }

    /** Drawn while its nose or tail is still in sight (in a duet, the leg they fight over too: one of the two draws it). */
    @Override
    public net.minecraft.world.phys.AABB getBoundingBoxForCulling() {
        return duet.on() ? getBoundingBox().inflate(3.0, 1.0, 3.0) : getBoundingBox().inflate(1.0, 0.5, 1.0);
    }

    // --- spawning by itself (the spawning check list) -----------------------------------------------------------------

    @Override
    public SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, MobSpawnType spawnType, @Nullable SpawnGroupData data) {
        SpawnGroupData out = super.finalizeSpawn(level, difficulty, spawnType, data);
        var follow = getAttribute(Attributes.FOLLOW_RANGE);
        if (follow != null) {
            follow.removeModifiers();                        // Minecraft's random bonus off: its reaches are rules
        }
        RandomSource dice = level.getRandom();
        life.setUp(false, dice);
        grew();
        setCoat(dice.nextFloat() < ASH_SHARE ? COAT_ASH : COAT_OCHRE);
        if (spawnType == MobSpawnType.NATURAL || spawnType == MobSpawnType.CHUNK_GENERATION) {
            hunger.set(level.getLevel().getGameTime(), Mth.lerp(dice.nextFloat(), 0.45F, 0.95F));
            bringClan(level, difficulty);
        } else if (Hunger.byHand(spawnType)) {
            hunger.set(level.getLevel().getGameTime(), Hunger.Mood.STARVING);
        }
        return out;
    }

    /** The one the world sends brings its clan: 2 to 4 more grown ones and up to 2 cubs, each on ground of its own within 5 blocks. */
    private void bringClan(ServerLevelAccessor level, DifficultyInstance difficulty) {
        RandomSource dice = level.getRandom();
        int grown = 2 + dice.nextInt(3), all = grown + dice.nextInt(3);
        BlockPos at = blockPosition();
        for (int tries = 0, placed = 0; placed < all && tries < 80; tries++) {
            int x = at.getX() + dice.nextInt(11) - 5, z = at.getZ() + dice.nextInt(11) - 5;
            if (x == at.getX() && z == at.getZ() || !LandReady.at(level, x, z)) {
                continue;
            }
            BlockPos cell = GroundTop.cell(level, x, z);
            if (Math.abs(cell.getY() - at.getY()) > 3 || !canSpawn(SavannaEntities.SPOTTED_HYENA.get(), level, MobSpawnType.NATURAL, cell, dice)
                    || !level.noCollision(getType().getSpawnAABB(x + 0.5, cell.getY(), z + 0.5))) {
                continue;
            }
            SpottedHyenaEntity mate = SavannaEntities.SPOTTED_HYENA.get().create(level.getLevel());
            if (mate == null) {
                return;
            }
            mate.moveTo(x + 0.5, cell.getY(), z + 0.5, dice.nextFloat() * 360.0F, 0.0F);
            mate.finalizeSpawn(level, difficulty, MobSpawnType.EVENT, null);
            if (placed >= grown) {
                mate.becomeCub();
            }
            long now = level.getLevel().getGameTime();
            mate.hunger.set(now, hunger.food(now) + (dice.nextFloat() - 0.5F) * 0.1F);   // (they have eaten together)
            level.addFreshEntityWithPassengers(mate);
            placed++;
        }
    }

    /** One at a spot: Minecraft's spawner makes three groups at each spot it tries, and each brings its whole clan (the dragonfly's rule, R20-4). */
    @Override
    public int getMaxSpawnClusterSize() {
        return 1;
    }

    /**
     * Where it may spawn by itself: on grass, earth or the flats' hard pan (never mud), out of water, at the ground's top in its
     * column with nothing over it but leaves (the honey badger's rule).
     */
    public static boolean canSpawn(EntityType<SpottedHyenaEntity> type, LevelAccessor level, MobSpawnType reason, BlockPos pos, RandomSource random) {
        BlockState ground = level.getBlockState(pos.below());
        return ground.is(BlockTags.DIRT) && !ground.is(Blocks.MUD) && level.getFluidState(pos).isEmpty()
                && !level.getFluidState(pos.below()).is(FluidTags.WATER) && pos.getY() == GroundTop.y(level, pos.getX(), pos.getZ());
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
        life.save(tag);
        tag.putByte("Coat", coat());
        hunger.save(tag, level().getGameTime());
        tag.putLong("HuntAfter", huntAfter);
        tag.putLong("DrankNight", drankNight);
        if (led) {
            tag.putBoolean("Led", true);
        }
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        life.load(tag);
        grew();
        setCoat(tag.getByte("Coat"));
        long now = level().getGameTime();
        if (!hunger.load(tag)) {
            // (from before it had a stomach: hungry from the time it was to be hungry again, which one not saved at all is now)
            hunger.set(now, Hunger.PECKISH_ABOVE + Math.max(0L, tag.getLong("HungryAt") - now) / (float) STOMACH_TICKS);
        }
        huntAfter = Math.min(tag.getLong("HuntAfter"), now + SpottedHyenaHunt.TRY_AGAIN);
        drankNight = tag.contains("DrankNight") ? tag.getLong("DrankNight") : -1;
        led = tag.getBoolean("Led");
    }

    /** For the in-game camera's recordings: its doing, whom it stands up to, its meal, its block move. */
    @Override
    public void filmFacts(java.util.Map<String, Object> out) {
        out.put("doing", DOING_CLIPS[doing()]);
        out.put("rival", rival == null ? "" : String.format("%s at %.1f", rival.getName().getString(), distanceTo(rival)));
        out.put("food", food == null ? "" : String.format("%d bites at %.1f", food.bitesLeft(), distanceTo(food)));
        out.put("move", rider.clip());
        out.put("duet", duet.clip());
        out.put("moment", moments.idles.name());
        out.put("hunt", hunt == null ? "" : String.format("an impala at %.1f", distanceTo(hunt.prey)));
        out.put("hunger", hunger.about(level().getGameTime()));
    }

    /** For game tests: whether it is in a tug of war (from the walk to its place on). */
    public boolean inTugForTests() {
        return tug != null;
    }

    /** For game tests: the clip of what it does, and how long an idle moment's lasts (ticks). */
    public String doingClip() {
        return DOING_CLIPS[doing()];
    }

    public int momentTicks(String moment) {
        return clips().ticks(moment);
    }

    /** For game tests: whether it is in an idle moment (from the walk to it to the end of its stick). */
    public boolean inMomentForTests() {
        return moments.idles.on();
    }

    /** For game tests: whether it runs in a hunt. */
    public boolean inHuntForTests() {
        return hunt != null;
    }

    /** For game tests: whether it leads its clan out to find prey. */
    public boolean outForTests() {
        return out;
    }

    /** For game tests: it is just into this mood. */
    public void moodForTests(Hunger.Mood mood) {
        hunger.set(level().getGameTime(), mood);
    }

    /** For game tests: its stomach as it is so many ticks from now, 0 to 1. */
    public float foodForTests(int ticksOn) {
        return hunger.food(level().getGameTime() + ticksOn);
    }

    /** For game tests: a bite's worth eaten. */
    public void biteForTests() {
        ateABite();
    }

    /** What it is about, for tests' messages. */
    public String about() {
        return "doing " + DOING_CLIPS[doing()] + (isCub() ? ", a cub" : "") + ", " + strength() + " together, fright "
                + (frightened() ? fright.getName().getString() : "-") + ", rival " + (rival == null ? "-" : rival.getName().getString())
                + ", food " + (food == null ? "-" : String.format("%.1f off", distanceTo(food))) + ", " + hunger.about(level().getGameTime()) + (out ? ", leads them out" : "")
                + ", moment " + (moments.idles.on() ? moments.idles.name() : "-") + ", duet " + duet.clip() + (tug == null ? "" : ", in a tug of war")
                + ", hunt " + (hunt == null ? "-" : String.format("%.1f off", distanceTo(hunt.prey)))
                + ", rest time " + restTime() + ", at " + blockPosition();
    }

    // --- sounds (Neon's; its voice: {@link #voice}) -------------------------------------------------------------------

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SavannaSounds.HYENA_HURT.get();
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SavannaSounds.HYENA_DEATH.get();
    }

    @Override
    public float getVoicePitch() {
        return (isCub() ? 1.4F : 1.0F) + (random.nextFloat() - 0.5F) * 0.08F;
    }

    @Override
    protected void playStepSound(BlockPos pos, BlockState state) {
        playSound(SoundEvents.WOLF_STEP, 0.1F, 0.85F);
    }

    // --- clips --------------------------------------------------------------------------------------------------------

    /** Its clips as its clip file says them (each one's length and whether it loops). */
    static Clips clips() {
        return Clips.of(SpottedHyenaEntity.class, SavannaMod.MODID, "spotted_hyena");
    }

    /** Clips named by the film camera ({@code film:<clip>}, played looped), and its duets' and block moves' clips. */
    private static final java.util.Map<String, RawAnimation> FILM_CLIPS = new java.util.concurrent.ConcurrentHashMap<>();
    private static final java.util.Map<String, RawAnimation> MOVE_CLIPS = new java.util.concurrent.ConcurrentHashMap<>();
    private static final RawAnimation IDLE = RawAnimation.begin().thenLoop("idle");
    private static final RawAnimation DEATH = RawAnimation.begin().thenPlayAndHold("death");

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new SteadyController<>(this, "body", BLEND, this::animate).clock((h, clip, tick) -> {
            double at = h.duet.clock(clip, tick);          // a duet's clip at the duet's moment, a move's at the move's
            return at >= 0.0 ? at : h.rider.clock(clip, tick);
        }));
    }

    /** How fast its idling, sitting, lying and sniffing play: 0.92 to 1.08 of their speed, fixed for each hyena. */
    private double loopRate() {
        long bits = getUUID().getLeastSignificantBits() ^ getUUID().getMostSignificantBits();
        return 0.92 + 0.16 * (Math.floorMod(bits, 1000L) / 999.0);
    }

    private PlayState animate(AnimationState<SpottedHyenaEntity> state) {
        AnimationController<SpottedHyenaEntity> player = state.getController();
        player.setAnimationSpeed(1.0);
        player.transitionLength(BLEND);
        Component film = getCustomName();
        if (film != null && film.getString().startsWith("film:")) {
            return state.setAndContinue(FILM_CLIPS.computeIfAbsent(film.getString().substring(5), c -> RawAnimation.begin().thenLoop(c)));
        }
        if (isDeadOrDying()) {
            return state.setAndContinue(DEATH);
        }
        String part = duet.clip();
        if (part != null) {
            return state.setAndContinue(MOVE_CLIPS.computeIfAbsent(part, n -> RawAnimation.begin().thenPlayAndHold(n)));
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
            if (d == RUN_BITE) {
                runBite = STRIDE_COMES;
                strideSeen = 0.0;
            } else if (d != CALM) {
                player.forceAnimationReset();                // a new doing: its clip from the start
            }
        }
        if (runBite != NO_BITE && (d == CALM || d == RUN_BITE) && walking() && player instanceof SteadyController<SpottedHyenaEntity> steady) {
            return biteOnTheRun(state, steady);
        }
        runBite = NO_BITE;
        if (d > CALM && d < DOING_CLIPS.length && d != RUN_BITE) {
            if (d == SIT || d == REST || d == SNIFF) {
                player.setAnimationSpeed(loopRate());        // (the others keep time with their sounds and bites)
            }
            return state.setAndContinue(clips().anim(DOING_CLIPS[d]));
        }
        if (walking()) {
            // its gait by how fast it goes, each clip's pace following its stride so its paws never slide
            double s = Gaits.perSize(stride, drawnSize());
            Gaits.Gait gait = gaitShift.shown(gaits.pick(s), s, player);
            player.setAnimationSpeed(gait.rate(s));
            return state.setAndContinue(gait.loop());
        }
        player.setAnimationSpeed(loopRate());
        return state.setAndContinue(IDLE);
    }

    /** Its running bite drawn: the sprint till its stride comes round to 0, the bite once through at the sprint's own pace, then the sprint from 0 again. */
    private PlayState biteOnTheRun(AnimationState<SpottedHyenaEntity> state, SteadyController<SpottedHyenaEntity> player) {
        Gaits.Gait sprint = gaits.of("sprint");
        player.setAnimationSpeed(sprint.rate(Gaits.perSize(stride, drawnSize())));
        var playing = player.getCurrentAnimation();
        String clip = playing == null || player.getAnimationState() == AnimationController.State.TRANSITIONING ? "" : playing.animation().name();
        double at = player.clipTicks();
        if (runBite == STRIDE_COMES) {
            boolean sprints = clip.equals("sprint");
            if (sprints && at >= strideSeen - 2.0) {         // (a loop come round falls back by all of its 11 ticks)
                strideSeen = Math.max(strideSeen, at);
                return state.setAndContinue(sprint.loop());
            }
            runBite = BITES;
            player.transitionLength(sprints ? 0 : BLEND);
        } else if (clip.equals("run_bite") && at >= playing.animation().length()) {
            runBite = NO_BITE;
            player.transitionLength(0);
            return state.setAndContinue(gaitShift.shown(sprint, Gaits.perSize(stride, drawnSize()), player).loop());
        }
        return state.setAndContinue(MOVE_CLIPS.computeIfAbsent("run_bite", n -> RawAnimation.begin().thenPlayAndHold(n)));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return cache;
    }
}
