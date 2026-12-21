package com.antcolonies.savanna.animal;

import java.util.ArrayDeque;
import java.util.Iterator;

import javax.annotation.Nullable;

import com.antcolonies.animal.AnimalLife;
import com.antcolonies.animal.Attention;
import com.antcolonies.animal.HasLife;
import com.antcolonies.animal.HitChain;
import com.antcolonies.animal.TrueFloors;
import com.antcolonies.entity.body.BodyPlans;
import com.antcolonies.entity.body.ClipMap;
import com.antcolonies.entity.body.Clips;
import com.antcolonies.entity.body.Duets;
import com.antcolonies.entity.body.GaitShift;
import com.antcolonies.entity.body.Placement;
import com.antcolonies.entity.body.Gaits;
import com.antcolonies.entity.body.RailedSnake;
import com.antcolonies.entity.body.SnakeRail;
import com.antcolonies.entity.body.SteadyController;
import com.antcolonies.entity.body.Turns;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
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
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.control.MoveControl;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.pathfinder.PathType;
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
 * The African rock python (M9 savanna land animals, 2026-12-02, {@code docs/plans/rock-python-game.md}; the user: "they
 * wont have any prey yet just putting them in the game with there animations"). Its model, two looks and clips are
 * Neon's ({@code docs/handoff/african_rock_python.md}). Animals are fun first: inspired by the real rock python
 * (<i>Python sebae</i>), every number my pick.
 * <p>
 * Its day ({@link RockPythonMind}): it basks coiled in the morning sun, lies up coiled in shade through the midday heat, and
 * from late afternoon through the night slithers to ambush spots, often by the water, where it lies coiled a while (no prey
 * yet: the ambush only waits). Something coming near it warns: the open hiss out on the ground, the coiled fortress when
 * coiled; too near, it strikes; pressed, it flees, to water if there is any near.
 * <p>
 * Its body, the starting idea (rethought 2026-12-02, {@code docs/plans/python-rail.md}): <b>the head leads and the body
 * is one rail laid in the world behind it.</b> Its box is its head (routes, collisions, water), the box's front the tip
 * of its snout ({@link #HEAD_PX}); on each screen one line is laid through the world along the way the box went (the
 * framework's {@code SnakeRail}: smoothed sideways with the slither's wave laid square to it, its height a heavy stiff
 * rope over the blocks) and every part of the body is put on it by how far back from the nose it is
 * ({@link #rail}, {@code client/RockPythonModel}). Coiled (the coils and the turret: Neon's coil gathers the body round the model's middle, behind the head) it is
 * drawn where it coiled ({@link #coilSpot}), its box moved onto the coil while coiled. Its hit boxes lie along the head's
 * track ({@link HitChain}), round the coil when coiled.
 * <p>
 * Its hunt (2026-12-10, {@code docs/plans/python-hunt.md}, {@link RockPythonHunt}): hungry in the evening it lies in wait
 * on a warthog family's way home and takes a young one in Neon's duets ({@link #DUETS}, A's part: the strike, the coils,
 * the swallow); full, it sleeps its days away in shade ({@link #SLEEP}) till it is hungry again.
 */
public class RockPythonEntity extends PathfinderMob implements GeoEntity, HasLife, Duets.Dancer, com.antcolonies.debug.FilmFacts {
    /** What it is doing (synced): calm is lying still or moving in its gait or swimming; the rest each play their clip. */
    public static final byte CALM = 0, FLICK = 1, COIL_IN = 2, COILED = 3, COIL_OUT = 4, HISS_IN = 5, HISS = 6, HISS_OUT = 7,
            TURRET_IN = 8, TURRET = 9, TURRET_OUT = 10, STRIKE = 11, YAWN = 12,
            SLEEP_IN = 13, SLEEP = 14, SLEEP_OUT = 15, FULL_PIGLET = 16, FULL_TEEN = 17;
    /**
     * Each doing's clip (calm: lying still, {@code idle}). Asleep (Neon's cinnamon-roll bun, 2026-12-10) is drawn round
     * where it coiled, as the coils. Full: lying on with its swollen middle after a meal, the hunt clip's last frame held
     * for the clip's length ({@link #clipClock}).
     */
    static final String[] DOING_CLIPS = {"idle", "tongue_flick", "coil_in", "coil_rest", "coil_out", "alert_hiss_in",
            "alert_hiss", "alert_hiss_out", "alert_turret_in", "alert_turret", "alert_turret_out", "strike_lunge", "gape_yawn",
            "sleep_in", "sleep", "sleep_out", "hunt_piglet_swallow", "hunt_teen_swallow"};
    /** Its duets (Neon's, 2026-12-10: a young warthog taken, coiled and swallowed whole; A's part is the python's). */
    public static final Duets DUETS = Duets.of(RockPythonEntity.class, com.antcolonies.savanna.SavannaMod.MODID, "african_rock_python");

    /** The model is made 8 blocks long (128 px, 16 a block) at size 1; drawn at this share of it. */
    public static final float MODEL_SCALE = 1.0F;
    /**
     * The clips' blend (ticks): GeckoLib eases from one clip into the next this long, then plays the new one from its start
     * (0.6 s, Neon's card for an 8-block snake). Read by {@code tools/clip_check.py} (its plan's {@code checks.controller}).
     */
    public static final int BLEND = 12;
    /**
     * Where its box is on the model: this far toward the snout from the model's own middle (model px; the snout's tip is
     * at 64, and the box is 0.6 wide, 9.6 px: its front is the snout's tip, so the snout stops where the box stops. It
     * was 56, the head's middle, and the snout went 0.2 to 0.3 of a block into any wall the box touched). A coiled model
     * is drawn this far behind where the box was.
     */
    public static final double HEAD_PX = 59.2;
    /** Drawn this far off (blocks: an 8-block animal), and never removed within this many blocks of a player. */
    static final double DRAW_DISTANCE = 80.0, KEEP_NEAR = 96.0;
    /** Its paces at size 1 (blocks a second): the slither, the creep, the flight, swimming (Neon's clip-matched speeds). */
    static final double SLITHER_SPEED = 2.0, PROWL_SPEED = 1.5, FAST_SPEED = 3.0, SWIM_SPEED = 2.4;
    /** The swim clip's own pace (blocks a second at size 1; my pick inside the card's 2.2 to 2.6). */
    static final double SWIM_MADE_FOR = 2.4;
    /** How far it turns at most a tick (degrees): a long body turns in a curve, never on the spot (my pick). */
    static final float TURN = 6.0F;
    /**
     * It steers for the point of its route this far on (blocks at size 1; the shared pure pursuit, {@link Turns#steer}), so
     * it takes a corner as one smooth bend no tighter than a circle half this wide (my pick: a block): its body, on its
     * head's track, never knots up at a corner.
     */
    static final double STEER_REACH = 2.0;
    /**
     * Held up by a block it steers for a nearer point: its reach times this at each bump, never under the least, and back
     * up by this much a tick going freely (aiming two blocks on round a corner it pushed into the corner for good: the
     * offline stress test's head box, {@code tools/snake_rail.js}). At the least it goes straight for its route's next
     * point, as any Minecraft mob walks.
     */
    static final double NEAR_AT_BUMP = 0.7, NEAR_LEAST = 0.2, NEAR_BACK = 0.02;
    /**
     * It steps up a whole block only where its route itself climbs within this many blocks (at size 1 and under; times its
     * size over that); anywhere else only this high (slabs, snow). Minecraft steps a box up the moment it touches a block
     * one higher, so steering round a corner it hopped onto blocks its route only passed and dropped off them again:
     * up and down a block for nothing, which threw the front of its body.
     */
    static final double CLIMBS_WITHIN = 1.5;
    static final float LOW_STEP = 0.6F;
    /** How many of its route's next points every screen is told (for the body's look ahead). */
    static final int WAY_SENT = 8;
    /**
     * Its slithers' waves as the rail lays them in the world (blocks at size 1: half width and length, measured on Neon's
     * clips; swimming it lies in its slither's).
     */
    static final SnakeRail.Gait SLITHER_WAVE = new SnakeRail.Gait(0.50, 4.25), PROWL_WAVE = new SnakeRail.Gait(0.34, 4.5),
            FAST_WAVE = new SnakeRail.Gait(0.61, 3.9);
    /** The rail takes the body from a clip, or gives it back, over this many ticks; the neck's own sway comes and goes over this many. */
    static final int RAIL_HAND_OVER = 6, SWAY_EASE = 8;
    /** It moved within this many ticks: it is drawn in its gait. */
    static final int WALK_HOLD = 3;
    /**
     * In water it floats with its waterline this high over its belly (model px at size 1: Neon's card, the crown, eyes and
     * nostrils at the surface), the middle line of its body this far under the surface (model px).
     */
    public static final double SURFACE_PX = 4.5, BODY_UNDER_PX = 1.5;
    /** Its strike's bite lands on the clip's own tick 10 (Neon's card), its snout then about this far ahead of its box (blocks at size 1). */
    static final int BITE_TICK = 10;
    static final double BITE_REACH = 1.6;
    /** How hard it bites when grown (by its size), and its health (8 and this much more by its size). */
    static final double BITE = 4.0, HEALTH_BY_SIZE = 20.0;
    /** One grown world spawn in this many is an old river giant (my pick), its size between these. */
    static final int GIANT_ONE_IN = 15;
    static final float GIANT_FROM = 1.25F, GIANT_TO = 1.5F;
    /** A grown one at this size or more wears the giant's look (Neon's card: 10 blocks long). */
    public static final float GIANT_LOOK = 1.25F;
    /** Never spawns this near another python (blocks; my pick: they live alone). */
    static final double SPAWN_APART = 48.0;
    /** Its box stays put this long after uncoiling, so every screen has it back at its head before it moves (ticks). */
    static final int SETTLE = 5;

    private static final EntityDataAccessor<Byte> DATA_DOING = SynchedEntityData.defineId(RockPythonEntity.class, EntityDataSerializers.BYTE);
    /** Counted up at every doing started, so the same one-shot started again plays from its start. */
    private static final EntityDataAccessor<Integer> DATA_DOING_ID = SynchedEntityData.defineId(RockPythonEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Byte> DATA_LIFE = AnimalLife.dataFor(RockPythonEntity.class);
    /** Creeping the last stretch to an ambush spot (synced: drawn in its creep). */
    private static final EntityDataAccessor<Boolean> DATA_PROWL = SynchedEntityData.defineId(RockPythonEntity.class, EntityDataSerializers.BOOLEAN);
    /** Where it coiled (synced): the model's middle in the world and its heading; empty while not coiled. */
    private static final EntityDataAccessor<CompoundTag> DATA_COIL = SynchedEntityData.defineId(RockPythonEntity.class, EntityDataSerializers.COMPOUND_TAG);
    /** Its route's next points (synced, "n": each a block's place), for the body's look ahead; empty with no route. */
    private static final EntityDataAccessor<CompoundTag> DATA_WAY = SynchedEntityData.defineId(RockPythonEntity.class, EntityDataSerializers.COMPOUND_TAG);
    /** The duet it plays now ({@link Duets.Show}; empty: none). */
    private static final EntityDataAccessor<CompoundTag> DATA_DUET = SynchedEntityData.defineId(RockPythonEntity.class, EntityDataSerializers.COMPOUND_TAG);

    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    private final AnimalLife life;
    /** Its gaits (the slither, the fast slither, and the creep by name) from its body plan. */
    final Gaits gaits = BodyPlans.gaitsOf("african_rock_python");
    /** Its clip map (the coil, the hiss, the turret: each one's way in and out) from its body plan. */
    final ClipMap clipMap = BodyPlans.clipMapOf("african_rock_python");
    /** The gait drawn (client): a change waits for the stride's matching moment. */
    private final GaitShift gaitShift = new GaitShift();

    /**
     * Its hit boxes along the body behind the head (the box itself is the head): measured on the model, 6.8 blocks of body
     * at size 1 from the forebody to the tail's tip, thinning toward the tail ({@code ahead} below 0: how far back along
     * its track from its box, whose front is its snout). Coiled, they lie round the coil ({@link #placeBeads}).
     */
    private final HitChain chain = new HitChain(this,
            new HitChain.Link("fore", -1.1, 0.0, 0.55F, 0.45F),
            new HitChain.Link("body1", -1.95, 0.0, 0.6F, 0.5F),
            new HitChain.Link("body2", -2.8, 0.0, 0.6F, 0.5F),
            new HitChain.Link("body3", -3.65, 0.0, 0.6F, 0.5F),
            new HitChain.Link("body4", -4.5, 0.0, 0.6F, 0.45F),
            new HitChain.Link("hind", -5.35, 0.0, 0.5F, 0.4F),
            new HitChain.Link("tail", -6.2, 0.0, 0.4F, 0.3F),
            new HitChain.Link("tip", -6.95, 0.0, 0.3F, 0.2F));
    /** Its head's way over the ground, newest first, a point every {@link #TRACK_STEP} blocks (both sides; for the beads). */
    private final ArrayDeque<Vec3> track = new ArrayDeque<>();
    static final double TRACK_STEP = 0.25;

    /** Set on its place by a duet (its box ahead of the stage's spot for its model's middle: its box is its head). */
    final Placement placement = new Placement(this);
    private final Duets.Player duet = new Duets.Player(this, DUETS, DATA_DUET, placement)
            .boxAhead(() -> HEAD_PX * MODEL_SCALE * getScale() / 16.0);
    /** Its hunt's state (the server): hunger, the evening's wait, the meal ({@link RockPythonHunt}). */
    final RockPythonHunt hunt = new RockPythonHunt(this);
    /** The server: the last tick it moved or did anything but lie still (a warthog does not see it still 2 s on). */
    int stirredAt;

    /** The game tick its doing started. */
    int doingSince;
    /** The last tick it moved, and how far a tick, eased (for the clips). */
    private int movedTick = -100;
    private double stride;
    /** Drawing only: the doing whose clip was last started. */
    private int shownDoingId = -1;
    /** The pace it is sent at (blocks a second at size 1; its move control turns it into a speed for land or water). */
    double pace = SLITHER_SPEED;
    /** The tick its last coil ended (its box back at its head). */
    int uncoiledAt = -100;

    /** The middle of its range (where it first came; it keeps within reach of it). */
    @Nullable
    BlockPos home;
    /** What it watches now (a danger within its notice), and what last hurt it and when. */
    @Nullable
    Entity foe;
    @Nullable
    Entity hurtBy;
    int hurtAt = -1000;
    /** Fleeing until this tick, from this; and until when it stays jumpy after (its ticks). */
    int fleeUntil;
    @Nullable
    Vec3 fleeFrom;
    /** How many times it struck at its foe this time, and since when it has been warning (its tick; -1: not warning). */
    int strikes;
    int warningSince = -1;
    /** The tick it last tasted the air at a foe, and that foe's id. */
    int tastedAt = -1000, tastedFoe = -1;
    /** Whether it is at its resting spot (stopped there, or resting): a foe then finds it guarding it, coiled up. */
    boolean atRest;
    /** Led by a game test or the film camera ("Led:1b"): its own goals are off, only where it is sent moves it. */
    public boolean led;

    /** Client: where it is drawn coiled (held until its box is back at its head after it uncoils), and for how many ticks held since. */
    @Nullable
    private Coil drawnCoil;
    private int heldFor;
    /** Client: its pupils' width for the light, eased (1: as its clips have them). */
    public float pupilLight = 1.0F;
    /**
     * Client: the drawn body's rail (made by {@code client/RockPythonModel} at its first draw, from the model's own
     * bones; ticked here), whether it was off at the last tick, how much it has the body (0 its clip, 1 the rail; -1 not
     * yet set) and how much of its clip's sway the neck keeps (1 lying still, 0 crawling), each now and a tick ago.
     */
    @Nullable
    public RailedSnake rail;
    private boolean railOff;
    private float railWeight = -1.0F, railWeightO, railSway = 1.0F, railSwayO = 1.0F;
    private final double[] wayNodes = new double[2 * WAY_SENT];
    /** Server: the route's points last sent. */
    private long[] sentWay = new long[0];

    /**
     * Where its eyes go (drawn only, {@code client/RockPythonModel}): a danger within its notice reach, else anything
     * stirring within 6 blocks. My picks.
     */
    public final Attention attention = new Attention(14.0, RockPythonEntity::catchesEye);

    /** Where it coiled: the model's middle in the world and its heading (degrees). */
    public record Coil(double x, double y, double z, float yaw) {
        CompoundTag save() {
            CompoundTag t = new CompoundTag();
            t.putDouble("x", x);
            t.putDouble("y", y);
            t.putDouble("z", z);
            t.putFloat("yaw", yaw);
            return t;
        }

        @Nullable
        static Coil of(CompoundTag t) {
            return t.contains("x") ? new Coil(t.getDouble("x"), t.getDouble("y"), t.getDouble("z"), t.getFloat("yaw")) : null;
        }

        /** Where the head's middle (the box) is when the model's middle is here, at this size. */
        public Vec3 head(double scale) {
            double ahead = HEAD_PX * MODEL_SCALE * scale / 16.0;
            float r = yaw * Mth.DEG_TO_RAD;
            return new Vec3(x - Mth.sin(r) * ahead, y, z + Mth.cos(r) * ahead);
        }
    }

    public RockPythonEntity(EntityType<? extends RockPythonEntity> type, Level level) {
        super(type, level);
        setId(ENTITY_COUNTER.getAndAdd(chain.size() + 1) + 1);   // its hit boxes take the ids right after its own
        life = new AnimalLife(this, DATA_LIFE);
        moveControl = new PythonMoveControl(this);
        setPathfindingMalus(PathType.WATER, 0.0F);
        setPathfindingMalus(PathType.WATER_BORDER, 0.0F);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return PathfinderMob.createMobAttributes().add(Attributes.MAX_HEALTH, 28.0).add(Attributes.MOVEMENT_SPEED, 0.3)
                .add(Attributes.ATTACK_DAMAGE, BITE).add(Attributes.STEP_HEIGHT, 1.0).add(Attributes.KNOCKBACK_RESISTANCE, 0.5)
                .add(Attributes.FOLLOW_RANGE, 40.0);
    }

    @Override
    protected PathNavigation createNavigation(Level level) {
        return TrueFloors.amphibious(this, level);   // routes that read a square's floor truly (BUGS 565)
    }

    @Override
    protected void registerGoals() {
        RockPythonMind.register(this, goalSelector);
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
        builder.define(DATA_PROWL, false);
        builder.define(DATA_COIL, new CompoundTag());
        builder.define(DATA_WAY, new CompoundTag());
        Duets.Player.define(builder, DATA_DUET);
    }

    /** Whether its own mind runs: not led, not in a duet. */
    boolean free() {
        return !led && !duet.on();
    }

    /** Its duet player (both sides). */
    @Override
    public Duets.Player duet() {
        return duet;
    }

    /**
     * Whether it lies still (the server): it has not moved, nor done anything but lie, coil, sleep or taste the air, for
     * {@link RockPythonHunt#STILL_FOR} ticks. A warthog does not see a still python (the real snake's camouflage); in a
     * duet it is still only till its strike is near.
     */
    public boolean still() {
        if (level().isClientSide) {
            return !duet.on() && !walking() && stillDoing(doing());   // (a screen: for a warthog's eyes only)
        }
        if (duet.on()) {
            return !hunt.struck();
        }
        return tickCount - stirredAt >= RockPythonHunt.STILL_FOR;
    }

    /** Whether this doing is lying still (the tongue's flick and sleeping included). */
    static boolean stillDoing(byte d) {
        return d == CALM || d == FLICK || d == COILED || d == SLEEP || d == FULL_PIGLET || d == FULL_TEEN;
    }

    // --- what it does -------------------------------------------------------------------------------------------------

    public byte doing() {
        return entityData.get(DATA_DOING);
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

    /** Whether a one-shot is still playing (nothing may cut in but a flight). */
    boolean busy() {
        byte d = doing();
        return oneShot(d) && doingFor() < doingTicks(d);
    }

    /** The coils and the turret: drawn round the model's middle where it coiled. */
    public static boolean coiledDoing(byte d) {
        return d == COIL_IN || d == COILED || d == COIL_OUT || d == TURRET_IN || d == TURRET || d == TURRET_OUT
                || d == SLEEP_IN || d == SLEEP || d == SLEEP_OUT;
    }

    /** Whether it warns now (the hiss or the turret, their ways in included). */
    public boolean warning() {
        byte d = doing();
        return d == HISS_IN || d == HISS || d == TURRET_IN || d == TURRET;
    }

    /**
     * Starts a doing and its clip (the server). The doing it is on already goes on as it is, unless it is a one-shot that
     * has played out, which plays again from its start. Into a coil from lying out, it notes where it coiled and its box
     * goes onto the coil; out of one, its box goes back to its head ({@link #coilSpot}).
     */
    public void setDoing(byte doing) {
        byte now = doing();
        if (doing == now && !(oneShot(now) && doingFor() >= doingTicks(now))) {
            return;
        }
        if (coiledDoing(doing) && !coiledDoing(now)) {
            coilHere();
        } else if (!coiledDoing(doing) && coiledDoing(now)) {
            uncoil();
        }
        doingSince = tickCount;
        entityData.set(DATA_DOING, doing);
        entityData.set(DATA_DOING_ID, entityData.get(DATA_DOING_ID) + 1);
        if (doing != CALM) {
            getNavigation().stop();
            setProwl(false);
        }
    }

    /** The doing a clip is (CALM for the idle). */
    static byte doingOf(String clip) {
        for (byte d = 0; d < DOING_CLIPS.length; d++) {
            if (DOING_CLIPS[d].equals(clip)) {
                return d;
            }
        }
        return CALM;
    }

    /**
     * Toward a doing, a step at a time as its clip map walks the way (out of a coil before a hiss, into it before a rest):
     * a one-shot playing is left to end. The coil and the turret go straight into each other (both lie coiled round the
     * same middle). True once it is there (or on its way in).
     */
    boolean want(byte target) {
        byte d = doing();
        if (d == target || clipMap != null && clipMap.after(DOING_CLIPS[d]).equals(DOING_CLIPS[target]) && busy()) {
            return true;
        }
        if (busy()) {
            return false;
        }
        if (target == TURRET && d == COILED || target == COILED && d == TURRET) {
            setDoing(target);
            return true;
        }
        String next = clipMap == null ? DOING_CLIPS[target] : clipMap.toward(DOING_CLIPS[d], true, DOING_CLIPS[target]);
        setDoing(doingOf(next));
        return doing() == target;
    }

    /** Whether it creeps (synced: drawn in its creep while it moves). */
    public boolean prowling() {
        return entityData.get(DATA_PROWL);
    }

    void setProwl(boolean on) {
        if (prowling() != on) {
            entityData.set(DATA_PROWL, on);
        }
    }

    /** Sends it toward a place at a pace (blocks a second at size 1). False if no way there is found. */
    boolean goTo(double x, double y, double z, double blocksPerSecond) {
        pace = blocksPerSecond;
        if (doing() != CALM) {
            want(CALM);
            return false;
        }
        return getNavigation().moveTo(x, y, z, 1.0);
    }

    /**
     * As {@link #goTo}, to the very block (Minecraft's own route ends anywhere within a block of it, and its walk within
     * its waypoint reach of that: up to 2 blocks short; the hunt's creep to its place needs the place).
     */
    boolean goToExactly(double x, double y, double z, double blocksPerSecond) {
        pace = blocksPerSecond;
        if (doing() != CALM) {
            want(CALM);
            return false;
        }
        net.minecraft.world.level.pathfinder.Path path = getNavigation().createPath(BlockPos.containing(x, y, z), 0);
        return path != null && getNavigation().moveTo(path, 1.0);
    }

    /** Whether it may move now: lying out (calm), its box back at its head after a coil. */
    boolean mayMove() {
        return doing() == CALM && tickCount - uncoiledAt >= SETTLE && !isDeadOrDying();
    }

    /**
     * The speed setting its move control gives Minecraft for its pace now (a share of its speed attribute): on land
     * Minecraft moves it (attribute x setting)^2 / 0.454 blocks a tick (the hare's and the otter's {@code speedFor},
     * measured there); swimming its own way ({@link #travel}), 10 (attribute x setting)^2.
     */
    double speedSetting() {
        double bps = pace * getScale();
        double s = isInWater() && !onGround() ? Math.sqrt(bps / 200.0) : Math.sqrt(bps / 20.0 * 0.454);
        return s / getAttributeValue(Attributes.MOVEMENT_SPEED);
    }

    // --- coiled -------------------------------------------------------------------------------------------------------

    /** Where it coiled (synced), or null while it lies out. */
    @Nullable
    public Coil coilSpot() {
        return Coil.of(entityData.get(DATA_COIL));
    }

    /** The model's middle in the world now, lying out (its box is its head's middle; the model's middle lies behind it). */
    Coil middleNow() {
        double back = HEAD_PX * MODEL_SCALE * getScale() / 16.0;
        float yaw = getYRot();
        float r = yaw * Mth.DEG_TO_RAD;
        return new Coil(getX() + Mth.sin(r) * back, getY(), getZ() - Mth.cos(r) * back, yaw);
    }

    /** Into a coil: notes where (the model's middle) and moves its box onto it, if it fits there. */
    private void coilHere() {
        getNavigation().stop();
        Coil c = middleNow();
        entityData.set(DATA_COIL, c.save());
        AABB box = getBoundingBox().move(c.x() - getX(), 0.0, c.z() - getZ());
        if (level().noCollision(this, box)) {
            setPos(c.x(), getY(), c.z());
        }
    }

    /** Out of a coil: its box back at its head's place, where it was when it coiled. */
    private void uncoil() {
        Coil c = coilSpot();
        if (c != null) {
            setPos(headPlace(c));
            setYRot(c.yaw());
            entityData.set(DATA_COIL, new CompoundTag());
        }
        uncoiledAt = tickCount;
        track.clear();                                   // (it lies straight behind its head as its clip ends it)
    }

    /**
     * Where its box goes as it uncoils: its head's place, if the way there from where the box is now is free (review
     * R20-51: a fence built round the coil holds it); else it stays where it is. Low pieces on the way (snow, a carpet)
     * do not count.
     */
    private Vec3 headPlace(Coil c) {
        Vec3 head = c.head(getScale());
        AABB box = getBoundingBox(), over = box.setMinY(box.minY + box.getYsize() * 0.6);
        double dx = head.x - getX(), dz = head.z - getZ();
        int steps = Math.max(1, Mth.ceil(Math.hypot(dx, dz) / 0.4));
        for (int i = 1; i <= steps; i++) {
            if (!level().noCollision(this, (i == steps ? box : over).move(dx * i / steps, 0.0, dz * i / steps))) {
                return position();
            }
        }
        return new Vec3(head.x, getY(), head.z);
    }

    /** Whether its box is no longer by this coil: teleported, pulled off on a lead, or the ground dug from under it (review R14-16). */
    private boolean movedOff(Coil c) {
        return Math.hypot(getX() - c.x(), getZ() - c.z()) > HEAD_PX * MODEL_SCALE * getScale() / 16.0 + 1.0 || Math.abs(getY() - c.y()) > 0.9;
    }

    /**
     * Where it is drawn coiled (client): the coil while coiled, and after it uncoils, until its box is back at its head
     * on this screen (Minecraft eases a box to a new place over a few ticks), so the drawing never jumps.
     */
    @Nullable
    public Coil drawnCoil() {
        return drawnCoil;
    }

    private void tickDrawnCoil() {
        Coil c = coilSpot();
        if (c != null) {
            drawnCoil = c;
            heldFor = 0;
        } else if (drawnCoil != null) {
            Vec3 head = drawnCoil.head(getScale());
            double dx = getX() - head.x, dz = getZ() - head.z;
            if (dx * dx + dz * dz < 0.01 || ++heldFor > 20 || movedOff(drawnCoil)) {
                drawnCoil = null;
            }
        }
    }

    // --- what it fears ------------------------------------------------------------------------------------------------

    /** Whether it minds this at all: players not in spectator, lions not frozen flat, crocodiles. */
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
        return e instanceof CrocodileEntity;
    }

    /** Where it feels from: its head lying out, the coil's middle coiled. */
    Vec3 senseAt() {
        Coil c = coilSpot();
        return c != null ? new Vec3(c.x(), getY(), c.z()) : position();
    }

    /**
     * How far off this is from where it feels (blocks, to its box's nearest side; up and down counts, review R20-16: it
     * had warned at people on a roof over it and in a mine under it as if they stood beside it).
     */
    double distanceFrom(Entity e) {
        Vec3 at = senseAt();
        AABB b = e.getBoundingBox();
        double dx = Math.max(0.0, Math.max(b.minX - at.x, at.x - b.maxX)), dz = Math.max(0.0, Math.max(b.minZ - at.z, at.z - b.maxZ));
        double dy = Math.max(0.0, Math.max(b.minY - at.y, at.y - b.maxY));
        return Math.sqrt(dx * dx + dy * dy + dz * dz);
    }

    /** Within this many blocks it notices a danger: 10 (a crouching player 5). */
    static double noticeReach(Entity e) {
        return e instanceof Player p && p.isCrouching() ? 5.0 : 10.0;
    }

    /** Within this many it warns: 5 (a crouching player 3), and a little more for a big one. */
    double warnReach(Entity e) {
        double r = e instanceof Player p && p.isCrouching() ? 3.0 : 5.0;
        return r + Math.max(0.0, getScale() - 1.0) * 2.0;
    }

    /** Whether it can strike this now: lying out, the foe within its lunge ahead of its head, roughly in front and no wall between. */
    boolean inStrikeReach(Entity e) {
        if (coilSpot() != null) {
            return false;
        }
        double d = distanceFrom(e);
        if (d > BITE_REACH * getScale() + 0.3 || Math.abs(e.getY() - getY()) > 1.5) {
            return false;
        }
        double ang = Mth.wrapDegrees(Mth.atan2(e.getZ() - getZ(), e.getX() - getX()) * Mth.RAD_TO_DEG - 90.0F - getYRot());
        return Math.abs(ang) < 50.0 && hasLineOfSight(e);
    }

    private static double catchesEye(Entity seen, double distance, boolean moving) {
        if (danger(seen)) {
            return distance < noticeReach(seen) ? 0.5 : 0;
        }
        return moving && !(seen instanceof RockPythonEntity) && distance < 6.0 ? 1.0 : 0;
    }

    /** The bite, on the strike's own tick: whatever of its foe is in front of its snout's way out is bitten. */
    private void bite() {
        Entity target = foe;
        if (target == null || !target.isAlive() || !hasLineOfSight(target)) {
            return;
        }
        float r = getYRot() * Mth.DEG_TO_RAD;
        double fx = -Mth.sin(r), fz = Mth.cos(r), reach = BITE_REACH * getScale();
        AABB box = target.getBoundingBox().inflate(0.25 * getScale());
        for (int i = 1; i <= 4; i++) {
            double d = reach * i / 4.0;
            if (box.contains(getX() + fx * d, getY() + 0.3 * getScale(), getZ() + fz * d)) {
                target.hurt(damageSources().mobAttack(this), (float) getAttributeValue(Attributes.ATTACK_DAMAGE));
                if (target instanceof LivingEntity living) {
                    living.knockback(0.4, -fx, -fz);
                }
                return;
            }
        }
    }

    /** Flees from this for a while (to water if near: its mind picks where); coiled, its flight unwinds it first. */
    void flee(@Nullable Vec3 from) {
        fleeFrom = from != null ? from : position();
        fleeUntil = tickCount + 200;
        warningSince = -1;
        strikes = 0;
        if (!coiledDoing(doing()) && (doing() != STRIKE || !busy())) {
            setDoing(CALM);
        }
    }

    boolean fleeing() {
        return tickCount < fleeUntil;
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        boolean hit = super.hurt(source, amount);
        if (hit && !level().isClientSide && isAlive() && !led && duet.on()) {
            duet.cut();                                      // hit while it eats: it lets go and goes (its prey's half is cut on its own tick)
            hurtBy = source.getEntity();
            hurtAt = tickCount;
            flee(hurtBy != null ? hurtBy.position() : source.getSourcePosition());
            return hit;
        }
        if (hit && !level().isClientSide && isAlive() && free()) {
            Entity by = source.getEntity();
            hurtBy = by;
            hurtAt = tickCount;
            if (by == null || distanceFrom(by) > 6.0 || coilSpot() != null || getHealth() < getMaxHealth() * 0.35F) {
                flee(by != null ? by.position() : source.getSourcePosition());    // from afar, coiled, or badly hurt: away
            } else {
                foe = by;                                    // near: its mind strikes back
            }
        }
        return hit;
    }

    // --- its body -----------------------------------------------------------------------------------------------------

    @Override
    public void tick() {
        super.tick();
        Duets.Step played = duet.tick();                // (on its duet's spot this tick, both sides: before the placement)
        placement.afterTick();
        Coil c = coilSpot();
        if (c != null && !level().isClientSide && movedOff(c)) {
            entityData.set(DATA_COIL, new CompoundTag());    // no longer where it coiled: it lies out where it is
            setDoing(CALM);
            c = null;
        }
        if (c != null) {
            setYRot(c.yaw());
        }
        yBodyRot = getYRot();                                // its head leads: the body is drawn from its heading
        yHeadRot = getYRot();
        double dx = getX() - xo, dz = getZ() - zo, moved = Math.sqrt(dx * dx + dz * dz);
        if (moved > 0.004 && c == null) {
            stride = tickCount - movedTick > WALK_HOLD ? moved : stride + (moved - stride) * 0.5;
            movedTick = tickCount;
        }
        noteTrack();
        placeBeads(c);
        if (level().isClientSide) {
            tickDrawnCoil();
            tickRail();
            attention.tick(this);
            return;
        }
        sendWay();
        if (home == null) {
            home = blockPosition();
        }
        if (moved > 0.01 || !stillDoing(doing()) || walking()) {
            stirredAt = tickCount;
        }
        hunt.tick(played);
        RockPythonMind.look(this);
        byte d = doing();
        if (oneShot(d) && doingFor() >= doingTicks(d)) {
            setDoing(clipMap == null ? CALM : doingOf(clipMap.after(DOING_CLIPS[d])));   // a way in, out or a one-shot played out
        }
        if (!isAlive()) {
            hunt.letGo();                                    // (its goals no longer run: a young one it was drawing goes free)
        } else if (d == STRIKE && clipTick() == BITE_TICK) {
            bite();
        } else if (d == HISS && Math.floorMod(clipTick(), clips().ticks("alert_hiss")) == 26
                || d == TURRET && Math.floorMod(clipTick(), clips().ticks("alert_turret")) == 22) {
            playSound(SoundEvents.CAT_HISS, 0.7F, 0.55F + random.nextFloat() * 0.1F);   // the clips' hiss peaks (Neon's card)
        }
        // in water it floats with its crown at the surface
        if (isInWater()) {
            double depth = getFluidHeight(FluidTags.WATER) - SURFACE_PX * MODEL_SCALE * getScale() / 16.0;
            Vec3 v = getDeltaMovement();
            setDeltaMovement(v.x, Mth.clamp(depth * 0.1, -0.02, 0.04) + v.y * 0.5, v.z);
        }
    }

    // --- its body's rail (client) -------------------------------------------------------------------------------------

    /**
     * Whether the rail has the body now (client): lying out in the clips that leave the body where it lies (calm and
     * its gaits, swimming, the tongue, the yawn, the hiss, death). The coils, the turret and the strike gather the body
     * themselves; a clip played by name for the film camera is drawn as made.
     */
    public boolean railed() {
        Component film = getCustomName();
        if (film != null && film.getString().startsWith("film:") || drawnCoil != null || coilSpot() != null || duet.on()) {
            return false;
        }
        if (isDeadOrDying()) {
            return true;
        }
        byte d = doing();
        return d == CALM || d == FLICK || d == YAWN || d == HISS_IN || d == HISS || d == HISS_OUT;
    }

    /** The model's first draw: its rail, from the body the model measured on its own bones. */
    public void startRail(SnakeRail.Body body) {
        rail = new RailedSnake(body, SURFACE_PX / 16.0);
        railOff = false;
        tickRail();
    }

    /** How much the rail has the body at this moment between two ticks (0 its clip, 1 the rail). */
    public float railWeight(float partial) {
        float w = Mth.clamp(Mth.lerp(partial, railWeightO, railWeight), 0.0F, 1.0F);
        return w * w * (3.0F - 2.0F * w);
    }

    /** How much of its clip's side to side sway its neck and head keep at this moment (1 lying still, 0 crawling). */
    public float railSway(float partial) {
        return Mth.clamp(Mth.lerp(partial, railSwayO, railSway), 0.0F, 1.0F);
    }

    /** The wave the rail lays now: its creep's, its flight's (by how fast it goes), else its slither's (swimming too). */
    private SnakeRail.Gait wave() {
        if (prowling()) {
            return PROWL_WAVE;
        }
        return !swimming() && walking() && "slither_fast".equals(gaits.pick(Gaits.perSize(stride, getScale())).clip()) ? FAST_WAVE : SLITHER_WAVE;
    }

    private void tickRail() {
        if (rail == null) {
            return;
        }
        boolean on = railed();
        railWeightO = railWeight;
        railSwayO = railSway;
        if (on) {
            if (railOff) {
                rail.restart();                              // a clip gathered it and laid it out straight behind its head
            }
            railOff = false;
            long[] way = entityData.get(DATA_WAY).getLongArray("n");
            int count = Math.min(way.length, WAY_SENT);
            double half = (int) (getBbWidth() + 1.0F) * 0.5;      // (where Minecraft stands a box this wide on a route's point)
            for (int i = 0; i < count; i++) {
                wayNodes[2 * i] = BlockPos.getX(way[i]) + half;
                wayNodes[2 * i + 1] = BlockPos.getZ(way[i]) + half;
            }
            double scale = MODEL_SCALE * getScale();
            rail.tick(level(), getX(), getY(), getZ(), getYRot(), scale, wave(), SLITHER_WAVE, wayNodes, count,
                    STEER_REACH * getScale(), SLITHER_SPEED * getScale() / 20.0, TURN);
        } else {
            railOff = true;
        }
        float want = on && rail.ready() ? 1.0F : 0.0F;
        if (railWeight < 0.0F) {
            railWeight = railWeightO = want;                 // first seen: as it is, no easing in
        } else {
            railWeight = Mth.approach(railWeight, want, 1.0F / RAIL_HAND_OVER);
        }
        railSway = Mth.approach(railSway, walking() || swimming() ? 0.0F : 1.0F, 1.0F / SWAY_EASE);
    }

    /** Server: tells every screen its route's next points, when they change. */
    private void sendWay() {
        net.minecraft.world.level.pathfinder.Path path = getNavigation().getPath();
        int from = 0, count = 0;
        if (path != null && !path.isDone() && coilSpot() == null) {
            from = path.getNextNodeIndex();
            count = Math.min(WAY_SENT, path.getNodeCount() - from);
        }
        long[] way = new long[count];
        for (int i = 0; i < count; i++) {
            net.minecraft.world.level.pathfinder.Node node = path.getNode(from + i);
            way[i] = BlockPos.asLong(node.x, node.y, node.z);
        }
        if (!java.util.Arrays.equals(way, sentWay)) {
            sentWay = way;
            CompoundTag t = new CompoundTag();
            if (count > 0) {
                t.putLongArray("n", way);
            }
            entityData.set(DATA_WAY, t);
        }
    }

    /**
     * It steps up a whole block only where its route climbs just ahead ({@link #CLIMBS_WITHIN}); with no route, or in
     * water, as ever.
     */
    @Override
    public float maxUpStep() {
        float step = super.maxUpStep();
        if (step <= LOW_STEP || level().isClientSide || isInWater()) {
            return step;
        }
        net.minecraft.world.level.pathfinder.Path path = getNavigation().getPath();
        if (path == null || path.isDone()) {
            return step;
        }
        double left = CLIMBS_WITHIN * Math.max(1.0, getScale()), px = getX(), pz = getZ();
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
        for (int i = path.getNextNodeIndex(); i < path.getNodeCount(); i++) {
            net.minecraft.world.level.pathfinder.Node node = path.getNode(i);
            Vec3 n = path.getEntityPosAtNode(this, i);
            left -= Math.hypot(n.x - px, n.z - pz);
            if (left < 0.0 && i > path.getNextNodeIndex()) {
                break;
            }
            if (net.minecraft.world.level.pathfinder.WalkNodeEvaluator.getFloorLevel(level(), at.set(node.x, node.y, node.z)) > getY() + 1.0E-3) {
                return step;
            }
            px = n.x;
            pz = n.z;
        }
        return LOW_STEP;
    }

    /** Notes its head's way over the ground (both sides), forgetting what lies past its body's length. */
    private void noteTrack() {
        if (coilSpot() != null) {
            return;
        }
        Vec3 now = position();
        if (track.isEmpty() || track.peekFirst().distanceToSqr(now) >= TRACK_STEP * TRACK_STEP) {
            track.addFirst(now);
        }
        double keep = (HEAD_PX + 64.0) * MODEL_SCALE * getScale() / 16.0 + 1.0, along = 0;
        Vec3 last = now;
        Iterator<Vec3> it = track.iterator();
        while (it.hasNext()) {
            Vec3 p = it.next();
            if (along > keep) {
                it.remove();
                continue;
            }
            along += p.distanceTo(last);
            last = p;
        }
    }

    /**
     * Its hit boxes (both sides): lying out, each its own length back along its head's way (straight back along its
     * heading past what the way remembers); coiled, round the coil's middle, the forebody's at the middle.
     */
    private void placeBeads(@Nullable Coil c) {
        double scale = getScale();
        if (c != null) {
            float r = c.yaw() * Mth.DEG_TO_RAD;
            for (int i = 0; i < chain.size(); i++) {
                if (i == 0) {
                    chain.placeAt(i, c.x(), c.y(), c.z());
                    continue;
                }
                double a = r + i * (Math.PI * 2 / (chain.size() - 1)), ring = 0.75 * scale;
                chain.placeAt(i, c.x() + Math.cos(a) * ring, c.y(), c.z() + Math.sin(a) * ring);
            }
            return;
        }
        float r = getYRot() * Mth.DEG_TO_RAD;
        double bx = Mth.sin(r), bz = -Mth.cos(r);
        for (int i = 0; i < chain.size(); i++) {
            double want = -chain.link(i).ahead() * scale, along = 0;
            Vec3 last = position(), at = null;
            for (Vec3 p : track) {
                double seg = p.distanceTo(last);
                if (seg > 1.0E-6 && along + seg >= want) {
                    at = last.add(p.subtract(last).scale((want - along) / seg));
                    break;
                }
                along += seg;
                last = p;
            }
            if (at == null) {
                double more = want - along;
                at = new Vec3(last.x + bx * more, last.y, last.z + bz * more);
            }
            chain.placeAt(i, at.x, at.y, at.z);
        }
    }

    /** In water it swims where it points, weightless at the surface (its tick holds it there), as the otter. */
    @Override
    public void travel(Vec3 travelVector) {
        if (isControlledByLocalInstance() && isInWater()) {
            moveRelative(getSpeed(), new Vec3(travelVector.x, 0.0, travelVector.z));
            double before = getY();
            move(MoverType.SELF, getDeltaMovement());
            Vec3 v = getDeltaMovement().scale(0.9);
            // against a bank: after half a second, a lift out onto it (its step up alone does not start from afloat)
            pressedFor = horizontalCollision ? pressedFor + 1 : 0;
            if (pressedFor > 10 && isFree(v.x, v.y + 0.6 - getY() + before, v.z)) {
                v = new Vec3(v.x, 0.3, v.z);
            }
            setDeltaMovement(v);
        } else {
            super.travel(travelVector);
        }
    }

    private int pressedFor;

    /** Afloat its nostrils are out, and a python holds its breath long: it never drowns. */
    @Override
    public boolean canDrownInFluidType(net.neoforged.neoforge.fluids.FluidType type) {
        return false;
    }

    @Override
    public boolean isPushedByFluid() {
        return false;
    }

    /** Whether it moves (drawing only): it moved within the last {@link #WALK_HOLD} ticks. */
    public boolean walking() {
        return tickCount - movedTick <= WALK_HOLD;
    }

    /** How fast it moved lately (blocks a tick, eased). */
    public double stride() {
        return stride;
    }

    /** Whether it is swimming now (in water, off the bottom). */
    public boolean swimming() {
        return isInWater() && !onGround();
    }

    /** Its land unloaded, or it is gone: a young one it was drawing onto its spot goes free (review R14-15). */
    @Override
    public void onRemovedFromLevel() {
        super.onRemovedFromLevel();
        hunt.letGo();
    }

    /** The death clip is played to its end, and it lies two seconds more before the body goes. */
    @Override
    protected void tickDeath() {
        deathTime++;
        if (deathTime >= clips().ticks("death") + BLEND + 40 && !level().isClientSide() && !isRemoved()) {
            level().broadcastEntityEvent(this, (byte) 60);
            remove(Entity.RemovalReason.KILLED);
        }
    }

    @Override
    public boolean removeWhenFarAway(double distanceToClosestPlayer) {
        return distanceToClosestPlayer > KEEP_NEAR * KEEP_NEAR && !hasCustomName() && !led;
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double distanceSqr) {
        double reach = DRAW_DISTANCE * getViewScale();
        return distanceSqr < reach * reach;
    }

    /** A heavy snake lying on the ground: nothing pushes it about, and it pushes nothing. */
    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    protected void doPush(Entity other) {
    }

    @Override
    public SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, MobSpawnType spawnType, @Nullable SpawnGroupData data) {
        SpawnGroupData out = super.finalizeSpawn(level, difficulty, spawnType, data);
        var follow = getAttribute(Attributes.FOLLOW_RANGE);
        if (follow != null) {
            follow.removeModifiers();                        // Minecraft's random bonus off: its reaches are rules
        }
        boolean young = life.spawnsYoung(level.getRandom());
        life.setUp(young, level.getRandom());
        if (!young && level.getRandom().nextInt(GIANT_ONE_IN) == 0) {
            life.setOwnSize(GIANT_FROM + (GIANT_TO - GIANT_FROM) * level.getRandom().nextFloat());   // an old river giant
        }
        life.apply();
        sizeStats();
        setHealth(getMaxHealth());
        home = blockPosition();
        return out;
    }

    @Override
    public void grew() {
        sizeStats();
    }

    /** Its health and bite by its size (a 4-block young one is not as strong as a 12-block giant). */
    private void sizeStats() {
        double scale = getScale();
        var health = getAttribute(Attributes.MAX_HEALTH);
        if (health != null) {
            health.setBaseValue(Math.round(8.0 + HEALTH_BY_SIZE * scale));
        }
        var bite = getAttribute(Attributes.ATTACK_DAMAGE);
        if (bite != null) {
            bite.setBaseValue(BITE * scale);
        }
    }

    // --- spawning by itself (the spawning check list, CLAUDE.md) ------------------------------------------------------

    /**
     * Where it may spawn by itself: on grass, dirt or sand (never mud), out of water, at the ground's top in its column
     * with nothing over it but leaves, never within {@link #SPAWN_APART} blocks of another python (they live alone).
     */
    public static boolean canSpawn(EntityType<RockPythonEntity> type, LevelAccessor level, MobSpawnType reason, BlockPos pos, RandomSource random) {
        BlockState ground = level.getBlockState(pos.below());
        if (!(ground.is(BlockTags.DIRT) || ground.is(BlockTags.SAND)) || ground.is(net.minecraft.world.level.block.Blocks.MUD)
                || !level.getFluidState(pos).isEmpty() || level.getFluidState(pos.below()).is(FluidTags.WATER)) {
            return false;
        }
        if (pos.getY() != com.antcolonies.colony.GroundTop.y(level, pos.getX(), pos.getZ())) {
            return false;
        }
        return level.getEntitiesOfClass(RockPythonEntity.class, new AABB(pos).inflate(SPAWN_APART)).isEmpty();
    }

    /** The world's own rules (light, grass blocks only) do not apply: its spawn rule has said where it may be. */
    @Override
    public boolean checkSpawnRules(LevelAccessor level, MobSpawnType reason) {
        return true;
    }

    // --- its hit boxes ------------------------------------------------------------------------------------------------

    @Override
    public void setId(int id) {
        super.setId(id);
        if (chain != null) {                              // null while Entity's own constructor runs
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

    /** Drawn whenever any of its body is in view: its box with its hit beads, and a block more for the clips' sway. */
    @Override
    public AABB getBoundingBoxForCulling() {
        return chain.cullingBox(1.2, 0.6);
    }

    // --- saving -------------------------------------------------------------------------------------------------------

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        life.save(tag);
        if (home != null) {
            tag.put("Home", NbtUtils.writeBlockPos(home));
        }
        if (led) {
            tag.putBoolean("Led", true);
        }
        hunt.save(tag);
        Coil c = coilSpot();
        if (c != null) {                                     // saved coiled, it comes back lying out: its box at its head
            Vec3 head = headPlace(c);
            net.minecraft.nbt.ListTag list = new net.minecraft.nbt.ListTag();
            list.add(net.minecraft.nbt.DoubleTag.valueOf(head.x));
            list.add(net.minecraft.nbt.DoubleTag.valueOf(getY()));
            list.add(net.minecraft.nbt.DoubleTag.valueOf(head.z));
            tag.put("Pos", list);
        }
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        life.load(tag);
        home = NbtUtils.readBlockPos(tag, "Home").orElse(null);
        led = tag.getBoolean("Led");
        hunt.load(tag);
        life.apply();
        sizeStats();
    }

    /** For the in-game camera's recordings: its doing, its foe, whether it flees, where it coiled. */
    @Override
    public void filmFacts(java.util.Map<String, Object> out) {
        out.put("doing", DOING_CLIPS[Mth.clamp(doing(), 0, DOING_CLIPS.length - 1)]);
        out.put("doing_for", doingFor());
        out.put("foe", foe == null ? "" : foe.getType().toShortString() + " " + foe.getId());
        out.put("fleeing", fleeing());
        out.put("prowl", prowling());
        Coil c = coilSpot();
        out.put("coil", c == null ? "" : String.format("%.2f %.2f %.2f", c.x(), c.y(), c.z()));
        out.put("rail_us", RailedSnake.cost());             // (the film's own screen is in this game: what the body's rail costs a tick)
        Duets.Duet playing = duet.duet();
        out.put("duet", playing == null ? "none" : playing.name());
        if (playing != null) {
            out.put("duet_tick", duet.clipTick());
        }
        out.put("full_days", hunt.fullDaysLeft());
        out.put("hunt", hunt.phase());
    }

    /** What it is about, for tests' messages. */
    public String about() {
        var p = getNavigation().getPath();
        return "doing " + DOING_CLIPS[Mth.clamp(doing(), 0, DOING_CLIPS.length - 1)] + " for " + doingFor()
                + ", foe " + (foe == null ? "-" : foe.getName().getString() + " at " + String.format("%.1f", distanceFrom(foe)))
                + ", fleeing " + fleeing() + ", strikes " + strikes + ", coil " + coilSpot() + ", at " + blockPosition()
                + ", route " + (p == null ? "none" : p.getNextNodeIndex() + "/" + p.getNodeCount() + " to " + p.getTarget())
                + ", day " + com.antcolonies.colony.Colony.dayTimeAt(level(), blockPosition()) % 24000L
                + ", hunt " + hunt.phase() + ", full days " + String.format("%.2f", hunt.fullDaysLeft())
                + (duet.on() ? ", duet " + duet.duet().name() + " at " + duet.clipTick() : "");
    }

    /** Hungry now and off to hunt at once, at any time of day (the command {@code /antcolonies python hunt}). */
    public void huntNow() {
        hunt.startByHand();
    }

    /** Full for this many days from now (0: hungry; the command and tests). */
    public void setFullDays(double days) {
        hunt.fedAt = level().getGameTime();
        hunt.fullUntil = days <= 0.0 ? -1L : hunt.fedAt + Math.round(days * 24000.0);
    }

    /** Its hunt now: its phase, and how many days it is full for. */
    public String huntAbout() {
        return hunt.phase() + (hunt.full() ? String.format(java.util.Locale.ROOT, ", full %.1f days", hunt.fullDaysLeft()) : ", hungry");
    }

    /** For game tests: whether it is full, its hunt's phase, and the young it struck at and ate. */
    public boolean fullForTests() {
        return hunt.full();
    }

    public double fullDaysForTests() {
        return hunt.fullDaysLeft();
    }

    public String huntPhaseForTests() {
        return hunt.phase();
    }

    public int takenForTests() {
        return hunt.taken;
    }

    public int eatenForTests() {
        return hunt.eaten;
    }

    /** Every python's hunting counted so far (the soak's; a copy). */
    public static java.util.Map<String, Integer> huntTally() {
        return new java.util.TreeMap<>(RockPythonHunt.TALLY);
    }

    /** For game tests: whether one of its duets takes this warthog (its look's, in the duet's proportion). */
    public boolean takesForTests(WarthogEntity w) {
        return RockPythonHunt.duetFor(this, w) != null;
    }

    /** For game tests: it strikes at this young where it stands (put on its own spot); false when no duet fits. */
    public boolean strikeForTests(WarthogEntity w) {
        return hunt.strikeNow(w);
    }

    /** For game tests: where it plans to lie in wait (its head's place), or null. */
    @Nullable
    public Vec3 ambushForTests() {
        return hunt.plan == null ? null : hunt.plan.head();
    }

    /** For game tests: its doing's ticks, its foe, its hit boxes. */
    public int doingForTests() {
        return doingFor();
    }

    @Nullable
    public Entity foeForTests() {
        return foe;
    }

    public net.neoforged.neoforge.entity.PartEntity<?>[] beadsForTests() {
        return chain.parts();
    }

    /** For game tests: whether it flees, its strikes at its foe, whether it is at its resting spot. */
    public boolean fleeingForTests() {
        return fleeing();
    }

    public int strikesForTests() {
        return strikes;
    }

    public boolean restingForTests() {
        return atRest;
    }

    // --- sounds (snakes are quiet: a hiss when hurt and in its warnings) ----------------------------------------------

    @Override
    protected SoundEvent getAmbientSound() {
        return null;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.CAT_HISS;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return null;
    }

    @Override
    public float getVoicePitch() {
        return 0.5F + (random.nextFloat() - 0.5F) * 0.1F;
    }

    @Override
    protected void playStepSound(BlockPos pos, BlockState state) {
    }

    // --- clips --------------------------------------------------------------------------------------------------------

    /** Its clips as its clip file says them (each one's length and whether it loops). */
    static Clips clips() {
        return Clips.of(RockPythonEntity.class, com.antcolonies.savanna.SavannaMod.MODID, "african_rock_python");
    }

    /** Clips named by the film camera ({@code film:<clip>}, played looped). */
    private static final java.util.Map<String, RawAnimation> FILM_CLIPS = new java.util.concurrent.ConcurrentHashMap<>();
    private static final RawAnimation IDLE = RawAnimation.begin().thenLoop("idle");
    private static final RawAnimation SWIM = RawAnimation.begin().thenLoop("swim");
    private static final RawAnimation DEATH = RawAnimation.begin().thenPlayAndHold("death");
    private static final java.util.Map<String, RawAnimation> DUET_CLIPS = new java.util.concurrent.ConcurrentHashMap<>();

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        SteadyController<RockPythonEntity> body = new SteadyController<>(this, "body", BLEND, this::animate);
        body.clock(RockPythonEntity::clipClock);
        body.setCustomInstructionKeyframeHandler(note -> {
        });         // (the duet clips' stage note is for the tools only)
        controllers.add(body);
    }

    /**
     * Its clips' own clock: a duet's clip at the duet's moment; full after a meal, the hunt clip held on its last frame
     * (its swollen middle); any other clip on its own.
     */
    private double clipClock(String clip, double tick) {
        double at = duet.clock(clip, tick);
        if (at >= 0.0) {
            return at;
        }
        byte d = doing();
        return (d == FULL_PIGLET || d == FULL_TEEN) && clip.equals(DOING_CLIPS[d]) ? clips().ticks(clip) : -1.0;
    }

    /** How fast its looping rests play: 0.92 to 1.08 of their speed, fixed for each snake, so no two breathe in step. */
    public double loopRate() {
        long bits = getUUID().getLeastSignificantBits() ^ getUUID().getMostSignificantBits();
        return 0.92 + 0.16 * (Math.floorMod(bits, 1000L) / 999.0);
    }

    private PlayState animate(AnimationState<RockPythonEntity> state) {
        AnimationController<RockPythonEntity> player = state.getController();
        player.setAnimationSpeed(1.0);
        Component film = getCustomName();
        if (film != null && film.getString().startsWith("film:")) {
            return state.setAndContinue(FILM_CLIPS.computeIfAbsent(film.getString().substring(5), c -> RawAnimation.begin().thenLoop(c)));
        }
        if (isDeadOrDying()) {
            return state.setAndContinue(DEATH);
        }
        String duetClip = duet.clip();
        if (duetClip != null) {                         // a duet wins over everything else it does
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
            if (d == COILED) {
                player.setAnimationSpeed(loopRate());        // (the hiss and the turret at their own pace: their hisses are heard on their peaks)
            }
            return state.setAndContinue(clips().anim(DOING_CLIPS[d]));
        }
        if (swimming()) {
            // its swim wave at the pace it swims; lying afloat, a slow wave keeps it there
            double s = walking() ? stride * 20.0 / getScale() : 0.0;
            player.setAnimationSpeed(walking() ? Mth.clamp(s / SWIM_MADE_FOR, 0.4, 1.5) : 0.35);
            return state.setAndContinue(SWIM);
        }
        if (walking()) {
            // its gait by how fast it goes (the creep by name), each clip's pace following its wave so it never skids
            double s = Gaits.perSize(stride, getScale());
            Gaits.Gait wanted = prowling() ? gaits.of("slither_prowl") : gaits.pick(s).at(getScale());
            Gaits.Gait gait = gaitShift.shown(wanted, s, player);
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

    /**
     * Its legs, the move control: along its route as a curve ({@link #STEER_REACH}, the shared pure pursuit); on its
     * route's last stretch straight for its point, turning at most {@link #TURN} a tick and slowing on a sharp turn so it
     * curves in rather than circling it; never a jump (it flows up a block's step). Its speed from its pace
     * ({@link #speedSetting}).
     */
    static final class PythonMoveControl extends MoveControl {
        private final RockPythonEntity python;
        /** How far on it steers, as a share of its reach: less after bumping into blocks ({@link #NEAR_AT_BUMP}). */
        private double near = 1.0;
        /** Where it was and how far it meant to go at its last steering, and that tick. */
        private double lastX, lastZ, meant;
        private int steeredAt = -100;

        PythonMoveControl(RockPythonEntity python) {
            super(python);
            this.python = python;
        }

        /**
         * Points of its route its head has slid past (behind it, within its steering reach) are passed: a snake never
         * turns back for one. (Minecraft counts a point passed only within 0.45 of a block of a box this narrow, which a
         * head turning no tighter than a block's circle swings wide of, and it circled back for it: the film, 2026-12-02.)
         * Never its route's last point.
         */
        private void passBehind(double reach) {
            net.minecraft.world.level.pathfinder.Path path = mob.getNavigation().getPath();
            if (path == null || path.isDone()) {
                return;
            }
            float r = mob.getYRot() * Mth.DEG_TO_RAD;
            double fx = -Mth.sin(r), fz = Mth.cos(r);
            while (path.getNextNodeIndex() < path.getNodeCount() - 1) {
                Vec3 n = path.getEntityPosAtNode(mob, path.getNextNodeIndex());
                double nx = n.x - mob.getX(), nz = n.z - mob.getZ();
                if (nx * fx + nz * fz >= 0.0 || nx * nx + nz * nz > reach * reach) {
                    break;
                }
                path.advance();
            }
        }

        @Override
        public void tick() {
            if (operation != Operation.MOVE_TO || !python.mayMove()) {
                if (operation != Operation.MOVE_TO) {
                    mob.setZza(0.0F);
                    mob.setSpeed(0.0F);
                }
                if (!python.mayMove()) {
                    mob.setSpeed(0.0F);
                }
                return;
            }
            operation = Operation.WAIT;
            if (!python.free()) {                            // led (the film camera): the pace it was sent at, 1 its slither
                python.pace = (python.isInWater() ? SWIM_SPEED : SLITHER_SPEED) * speedModifier;
            }
            double dx = wantedX - mob.getX(), dz = wantedZ - mob.getZ(), dy = wantedY - mob.getY();
            if (dx * dx + dy * dy + dz * dz < 2.5E-7) {
                mob.setZza(0.0F);
                return;
            }
            double slow = 1.0, walked = python.pace * python.getScale() / 20.0;
            // held up by a block it looks nearer; going freely, far again
            if (mob.tickCount - steeredAt == 1) {
                boolean heldUp = mob.horizontalCollision && Math.hypot(mob.getX() - lastX, mob.getZ() - lastZ) < meant * 0.6;
                near = heldUp ? Math.max(NEAR_LEAST, near * NEAR_AT_BUMP) : Math.min(1.0, near + NEAR_BACK);
            } else {
                near = 1.0;
            }
            double reach = STEER_REACH * python.getScale() * near;
            passBehind(reach);
            // (still held up looking as near as it can: straight for its route's next point)
            Float steered = near <= NEAR_LEAST + 0.01 ? null : Turns.steer(mob, mob.getYRot(), reach, walked);
            if (steered != null) {
                mob.setYRot(steered);                        // along its route as a curve
            } else {
                // its route's last stretch: straight for its point, slowing on a sharp turn so it curves in rather than circling it
                float target = (float) (Mth.atan2(dz, dx) * Mth.RAD_TO_DEG) - 90.0F;
                float off = Math.abs(Mth.wrapDegrees(target - mob.getYRot()));
                mob.setYRot(rotlerp(mob.getYRot(), target, TURN));
                slow = Mth.clamp(Math.cos(Math.toRadians(Math.min(off, 90.0F))), 0.3, 1.0);
            }
            mob.setSpeed((float) (python.speedSetting() * slow * python.getAttributeValue(Attributes.MOVEMENT_SPEED)));
            lastX = mob.getX();
            lastZ = mob.getZ();
            meant = walked * slow;
            steeredAt = mob.tickCount;
        }
    }
}
