package com.antcolonies.savanna.animal;

import com.antcolonies.colony.LandReady;
import javax.annotation.Nullable;

import com.antcolonies.animal.AnimalLife;
import com.antcolonies.animal.GoExactly;
import com.antcolonies.animal.HasLife;
import com.antcolonies.animal.TrueFloors;
import com.antcolonies.entity.body.BlockMoves;
import com.antcolonies.entity.body.BodyPlans;
import com.antcolonies.entity.body.Clips;
import com.antcolonies.entity.body.Duets;
import com.antcolonies.entity.body.GaitShift;
import com.antcolonies.entity.body.Gaits;
import com.antcolonies.entity.body.MoveRider;
import com.antcolonies.entity.body.Placement;
import com.antcolonies.entity.body.SteadyController;
import com.antcolonies.entity.body.Turns;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.util.Mth;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoublePlantBlock;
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
 * What the king baboon spider and its prey insects share (2026-12-03, {@code docs/plans/tarantula-and-prey-game.md}): the
 * plumbing the warthog wrote for itself, written once for the four small creatures, never their motion. Each kind gives
 * its model, its drawn scale, its clips by doing ({@link #doingClips}) and its block moves; this keeps its doing and its
 * clip (a one-shot played out, then what its kind says), plays its gaits from its body plan at the speed its stride needs,
 * rides it up and down a block on its moves (the shared {@link MoveRider}), keeps its life (the animal life kit), its
 * home, its saving and its death clip. Its mind is its own kind's.
 * <p>
 * The hunt (2026-12-04, {@code docs/plans/spider-hunt.md} part C): each plays its part of the spider's catches, all in the
 * spider's duet table ({@link KingBaboonSpiderEntity#DUETS}), set on its place from the duet's one clock (the framework's
 * {@link Duets}); and the prey, killed in one, is held in the hunter's jaws ({@link #heldBy}): drawn there by the hunter's
 * renderer in its held pose ({@link #heldClip}), never on its own, till eaten.
 */
public abstract class SmallCreature extends PathfinderMob implements GeoEntity, HasLife, Duets.Dancer, com.antcolonies.debug.FilmFacts,
        HeavyTurn.Handed, com.antcolonies.savanna.driver.hunt.JawHeld {
    /** Calm: standing (its {@code idle}) or moving in its gait. Every kind's doing 0. */
    public static final byte CALM = 0;
    /**
     * The clips' blend (ticks): GeckoLib eases from one clip into the next this long. Neon's four body plans say 4 (their
     * {@code checks.blend}, read by {@code tools/clip_check.py}).
     */
    public static final int BLEND = 4;
    /** It moved within this many ticks: drawn in its gait. */
    static final int WALK_HOLD = 3;

    private static final EntityDataAccessor<Byte> DATA_DOING = SynchedEntityData.defineId(SmallCreature.class, EntityDataSerializers.BYTE);
    /** Counted up at every doing started, so the same one-shot started again plays from its start. */
    private static final EntityDataAccessor<Integer> DATA_DOING_ID = SynchedEntityData.defineId(SmallCreature.class, EntityDataSerializers.INT);
    /** Its block move now ({@link MoveRider}; empty: none). */
    private static final EntityDataAccessor<CompoundTag> DATA_MOVE = SynchedEntityData.defineId(SmallCreature.class, EntityDataSerializers.COMPOUND_TAG);
    private static final EntityDataAccessor<Byte> DATA_LIFE = AnimalLife.dataFor(SmallCreature.class);
    /** Its part in a duet now (the spider's catches; empty: none). */
    private static final EntityDataAccessor<CompoundTag> DATA_DUET = SynchedEntityData.defineId(SmallCreature.class, EntityDataSerializers.COMPOUND_TAG);
    /** The hunter holding it in its jaws (its entity id; -1: none). */
    private static final EntityDataAccessor<Integer> DATA_HELD_BY = SynchedEntityData.defineId(SmallCreature.class, EntityDataSerializers.INT);
    /** Up a plant (a cricket in its bush by day, {@code BushClimb}): off it, sitting, or climbing; and its body's slope there. */
    private static final EntityDataAccessor<Byte> DATA_PLANT = SynchedEntityData.defineId(SmallCreature.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<Float> DATA_PITCH = SynchedEntityData.defineId(SmallCreature.class, EntityDataSerializers.FLOAT);
    /** In driver ants' jaws, and killed there ({@link JawGrip}). */
    private static final EntityDataAccessor<CompoundTag> DATA_JAWS = SynchedEntityData.defineId(SmallCreature.class, EntityDataSerializers.COMPOUND_TAG);
    private static final EntityDataAccessor<Boolean> DATA_CAUGHT = SynchedEntityData.defineId(SmallCreature.class, EntityDataSerializers.BOOLEAN);
    static final byte PLANT_OFF = 0, PLANT_SITTING = 1, PLANT_CLIMBING = 2;
    /** Its drawn slope eases to the line's at most this a tick (degrees): it bends round a corner of its climb, never snaps. */
    static final float PITCH_TURN = 12.0F;

    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    /** Its body's slope as drawn, this tick and the last (degrees, nose up; both sides). */
    private float pitchDrawn, pitchDrawnO;
    private final AnimalLife life;
    /** Its gaits ({@code walk}, {@code walk_fast}) from its body plan (null: a kind that never walks, the dragonfly). */
    @Nullable
    final Gaits gaits;
    /** The gait drawn (client): a change waits for the stride's matching moment. */
    private final GaitShift gaitShift = new GaitShift();
    /** Rides it up and down a block on its kind's moves. */
    private final MoveRider rider;
    /** Set on its place by a duet, not walking there: nothing pushes it. */
    final Placement placement = new Placement(this);
    /** Its part in the spider's catches. */
    private final Duets.Player duet = new Duets.Player(this, KingBaboonSpiderEntity.DUETS, DATA_DUET, placement);
    /** What driver ants do with it (null: they leave its kind alone). */
    @Nullable
    private final JawGrip jaws;
    /** Its duet's partner (the entity's id) while in one, kept a tick past its end (-1: none). */
    int duetPartner = -1;

    /** The game tick its doing started. */
    int doingSince;
    /** Drawing only: the doing whose clip was last started. */
    private int shownDoingId = -1;
    /** Its home (where it first came; the spider's burrow in step 2). */
    @Nullable
    BlockPos home;
    /** Led by a game test or the film camera ("Led:1b"): its own goals are off, so only where it is sent moves it. */
    public boolean led;

    protected SmallCreature(EntityType<? extends SmallCreature> type, Level level) {
        super(type, level);
        life = new AnimalLife(this, DATA_LIFE);
        jaws = preyBug() == null ? null : new JawGrip(this, preyBug(), DATA_JAWS, DATA_CAUGHT);
        gaits = walks() ? BodyPlans.gaitsOf(model()) : null;
        BlockMoves moves = moves();
        // standing below half its walk's pace a tick (at most the rider's 0.004: only a kind as slow as the locust is told)
        MoveRider.Setup setup = new MoveRider.Setup(moves, DATA_MOVE).modelScale(modelScale()).feetOut(feetOutPx()).smallest(0.8)
                .still(gaits == null ? 0.004 : Math.min(0.004, pace("walk") / 20.0 * 0.5));
        if (moves != null) {
            setup.edge(MoveRider.Edge.UP, "up").edge(MoveRider.Edge.DOWN, "down");
        }                                                // (none: the rider never starts a move)
        rider = new MoveRider(this, setup);
        moveControl = new HeavyTurn(this, maxTurn());
    }

    /**
     * Minecraft's ground route finder reading a square's floor truly: no route onto a root step on a block (BUGS 567); a
     * kind that hides in bushes walks in under them ({@link #hidesInBushes}).
     */
    @Override
    protected PathNavigation createNavigation(Level level) {
        return hidesInBushes() ? TrueFloors.ground(this, level, com.antcolonies.savanna.block.bush.BushHides::bushBlock)
                : TrueFloors.ground(this, level);
    }

    /**
     * Whether it hides by day up in a grown bush ({@link com.antcolonies.savanna.block.bush.BushHides}, at most two to a
     * bush, climbed by {@link BushClimb}; the cricket) and so walks in under bushes, which are walls to every other
     * animal's routes. Asked while it is made: a constant of its kind.
     */
    protected boolean hidesInBushes() {
        return false;
    }

    // --- what each kind says ------------------------------------------------------------------------------------------

    /** Its model's name: its geo, its clip file, its body plan and its block moves. */
    public abstract String model();

    /** The drawn scale of its model at size 1 (Neon's card). */
    public abstract float modelScale();

    /**
     * Its block moves (made for its model at size 1), or null: it has none, and crosses a step its own way (the locust
     * leaps over one, {@link PreyFlier}; 2026-12-08, {@code docs/plans/prey-batch-2-game.md}).
     */
    @Nullable
    protected abstract BlockMoves moves();

    /** How far out from its middle line its feet stand (model px), for its moves' room. */
    protected abstract double feetOutPx();

    /** Its clips by doing: index 0 is calm ({@code idle}); a doing's number is its clip's place here. */
    protected abstract String[] doingClips();

    /** Drawn this far off (blocks): Minecraft draws a box this small only a few blocks off. */
    protected abstract double drawDistance();

    /**
     * GeckoLib's blend into each of its clips (ticks; the clips are checked offline at its body plan's {@code checks.blend}):
     * {@link #BLEND} unless its kind's clips were made for another (the giant water bug's 6, 2026-12-10: at 4 its let-go
     * into the hang jumped 4.3 px).
     */
    protected int blend() {
        return BLEND;
    }

    /**
     * Drawing only: whether its first clip is still blending in from the model's rest pose, when it is not drawn. GeckoLib
     * blends a creature new to sight in from its model's rest pose, and the giant water bug's has its wings open (they
     * flicked shut over its first frames and its legs dipped into the bed: the water bug's films, 2026-12-10). So its first
     * clip blends in over {@link #FIRST_BLEND} tick and it is hidden for {@link #FIRST_SEEN} (hidden for its whole blend, a
     * creature first seen popped in 0.3 s late and the films lost a still clip's first 6 ticks). A blend of 0 is no way
     * round it: GeckoLib then skips the first clip.
     */
    public boolean blendingIn() {
        return firstDrawn < 0L || level().getGameTime() - firstDrawn < FIRST_SEEN;
    }

    /** Ticks: its first clip's blend in from the rest pose ({@link #blendingIn}). */
    private static final int FIRST_BLEND = 1;
    /** Ticks: how long it is hidden when first drawn, its first blend over whatever part of a tick it was first drawn in. */
    private static final int FIRST_SEEN = FIRST_BLEND + 1;

    /** Its turn at most a tick (degrees). */
    protected float maxTurn() {
        return 30.0F;
    }

    // --- turning as it walks (BUGS 566) ---------------------------------------------------------------------------------

    /**
     * Walking, it turns at most so far a tick that its planted feet, {@link #feetOutPx} out from its middle, slide this
     * far (model px; my pick): its stepping legs hide that much. Turned by Minecraft's move control (30 degrees a tick) the
     * spider's feet slid 9 to 15 px as it set off and 2.5 to 3 px a tick at its route's corners (BUGS 566); at 0.5 the
     * spider turns about 2 degrees a tick at its walk, the insects 2.4 to 2.6.
     */
    static final double TURN_SLIDE_PX = 0.5;
    /** Setting off with its way more than this round (degrees), a kind with a stepping pivot pivots round first. */
    static final float PIVOT_OVER = 20.0F;
    /** Sent on a new route, not yet set off: it may first turn on the spot ({@link #turnOnTheSpot}). */
    private boolean settingOff;
    /** Drawing only: the game tick its clips were first played here (-1: not yet; {@link #blendingIn}). */
    private long firstDrawn = -1L;

    /**
     * Its turn at most a tick walking (degrees), going {@code walked} blocks a tick: {@link #TURN_SLIDE_PX} at its feet at
     * its walk, more in step with its pace when it goes faster (its legs step round quicker: a fleeing insect turns away
     * in a second or two, not five; fun first), never more than {@link #maxTurn}.
     */
    public float walkTurn(double walked) {
        double walkPace = pace("walk") * Mth.clamp(getScale(), 0.5, 1.2) / 20.0;
        double faster = walkPace > 0.0 ? Math.max(1.0, walked / walkPace) : 1.0;
        return (float) Math.min(maxTurn(), Math.toDegrees(TURN_SLIDE_PX / feetOutPx()) * faster);
    }

    /** How far it goes a tick at its move control's speed setting (blocks; the other way round from {@link #speedFor}). */
    private double walkedPerTick() {
        double s = getAttributeValue(Attributes.MOVEMENT_SPEED) * getMoveControl().getSpeedModifier();
        return s * s / 0.454;
    }

    /**
     * Its heading as it walks (the move control asks each tick): steered along its route as a curve no tighter than
     * {@link #walkTurn} (the framework's pure pursuit, {@link Turns#steer}, aimed as far on as that curve needs, so it
     * starts round a corner before it and keeps to its route), and at its route's end or on the last of its way the
     * gentlest curve that reaches its point (at least that turn, sharper only where its point lies closer to one side
     * than that curve could reach, so it never circles its point). Null (the move control's own turn, at most
     * {@link #maxTurn}) when it is not walking on: standing, in a block move, or held still.
     */
    @Override
    @Nullable
    public Float handedHeading(boolean moving, float before) {
        if (!moving || rider.play() != null || getMoveControl().getSpeedModifier() <= 0.0) {
            return null;
        }
        double walked = walkedPerTick();
        if (walked <= 1.0E-6) {
            return null;
        }
        float most = walkTurn(walked);
        Float steered = Turns.steer(this, before, 2.0 * walked / Math.toRadians(most), walked);
        if (steered != null) {
            return steered;
        }
        double dx = getMoveControl().getWantedX() - getX(), dz = getMoveControl().getWantedZ() - getZ();
        double chord = Math.sqrt(dx * dx + dz * dz);
        if (chord < 1.0E-3) {
            return before;
        }
        float off = Mth.wrapDegrees((float) (Mth.atan2(dz, dx) * Mth.RAD_TO_DEG) - 90.0F - before);
        double a = Math.abs(off), sin = a >= 90.0 ? 1.0 : Math.sin(Math.toRadians(a));
        double reaches = Math.min(maxTurn(), Math.toDegrees(2.0 * sin / chord * walked));
        double turn = Math.min(a, Math.max(reaches, most));
        return before + (float) Math.copySign(turn, off);
    }

    /** Its turns are about its box's middle (its model is drawn there). */
    @Override
    public double drawnAhead() {
        return 0.0;
    }

    /**
     * Set off on a new route: its way more than {@link #PIVOT_OVER} round and a kind that steps round on the spot turns
     * first, held still meanwhile (true); otherwise it sets off at once, turning as it walks.
     */
    private boolean settingOff() {
        if (!settingOff) {
            return false;
        }
        double walked = walkedPerTick();
        double[] p = getNavigation().isDone() || walked <= 1.0E-6 ? null
                : Turns.ahead(this, 2.0 * walked / Math.toRadians(walkTurn(walked)), 0.0);
        float off = p == null ? 0.0F
                : Mth.wrapDegrees((float) (Mth.atan2(p[1] - getZ(), p[0] - getX()) * Mth.RAD_TO_DEG) - 90.0F - getYRot());
        if (Math.abs(off) <= PIVOT_OVER || !turnOnTheSpot(off)) {
            settingOff = false;
            return false;
        }
        getMoveControl().setWantedPosition(getX(), getY(), getZ(), 0.0);
        return true;
    }

    /**
     * Turns toward its way, {@code off} degrees round (Minecraft's yaw: - is to its left), on the spot before it sets off
     * (asked each tick till its way is within {@link #PIVOT_OVER}); false when its kind has no stepping turn on the spot
     * (it then turns as it walks, its legs stepping on).
     */
    protected boolean turnOnTheSpot(float off) {
        return false;
    }

    /** Whether its own mind runs: not led, not in a duet, not in driver ants' jaws. */
    boolean free() {
        return !led && !duet.on() && !gripped();
    }

    // --- driver ants (driver/hunt/Catch, JawGrip) ---------------------------------------------------------------------

    /** How driver ants take its kind, by which legs; null: they leave it alone. Asked while it is made: a constant of its kind. */
    @Override
    @Nullable
    public com.antcolonies.savanna.driver.hunt.PreyBug preyBug() {
        return null;
    }

    /** What they do with it (null: nothing, ever). */
    @Nullable
    public JawGrip jaws() {
        return jaws;
    }

    /** Whether they bite at it or have it by the legs now (the server). */
    public boolean gripped() {
        return jaws != null && jaws.gripped();
    }

    /** Whether they may go after it: alive, on the ground, nobody else's. */
    public boolean mayBeCaught() {
        return jaws != null && isAlive() && !isRemoved() && !held() && !duet.on() && !led && !onPlant() && !com.antcolonies.animal.PlayersOwn.is(this);
    }

    /** Whether its feet are on the ground, so that somebody can bite at them (not in a hop, not in the air). */
    public boolean onItsFeet() {
        return true;
    }

    /** What it does in their jaws (the clip of this doing, a loop); calm: it only stands. */
    protected byte struggleDoing() {
        return CALM;
    }

    /** They have bitten: whatever it was about is over. */
    protected void gripStarts() {
        rider.cut();
    }

    /** Every tick they have it: it cannot go. */
    protected void heldStill() {
    }

    /** Every tick jaws are closed on it. */
    protected void struggle() {
        if (doing() != struggleDoing()) {
            setDoing(struggleDoing());
        }
    }

    /** They let go of it, and it did not tear loose. */
    protected void gripEnds() {
        if (doing() != CALM && doing() == struggleDoing()) {
            setDoing(CALM);
        }
    }

    /** Every tick jaws are closed on it, after {@link #struggle}: its kind's own defence. */
    public void inJaws(com.antcolonies.savanna.driver.hunt.Jaws jaws) {
    }

    /** Whether it works itself loose now. {@code enough}: their weight holds it down. */
    public boolean breaksFree(com.antcolonies.savanna.driver.hunt.Jaws jaws, boolean enough) {
        return !enough;
    }

    /** It is loose: away from there. */
    protected void tornLoose(Vec3 from) {
    }

    @Override
    public int pulledBy(int leg) {
        return jaws == null ? 0 : jaws.pulledBy(leg);
    }

    @Override
    public PulledLegs pulledLegs() {
        return jaws.legs;
    }

    @Override
    public double drawnSize() {
        return Math.max(0.05, getScale());
    }

    @Override
    public Vec3 drawnAt(float partialTick) {
        return getPosition(partialTick);
    }

    @Override
    public float drawnYaw(float partialTick) {
        return Mth.rotLerp(partialTick, yBodyRotO, yBodyRot);
    }

    @Override
    public int ticks() {
        return tickCount;
    }

    @Override
    public Duets.Player duet() {
        return duet;
    }

    /** The hunter holding it in its jaws (both sides; null: none, or not known here). */
    @Nullable
    public SmallCreature heldBy() {
        int id = entityData.get(DATA_HELD_BY);
        return id >= 0 && level().getEntity(id) instanceof SmallCreature c ? c : null;
    }

    /** Whether a hunter holds it (both sides). */
    public boolean held() {
        return entityData.get(DATA_HELD_BY) >= 0;
    }

    /** Held in a hunter's jaws (or let go: null). */
    void setHeldBy(@Nullable SmallCreature by) {
        entityData.set(DATA_HELD_BY, by == null ? -1 : by.getId());
    }

    /** Its pose in a hunter's jaws (its clip, held). */
    public String heldClip() {
        return "in_fangs";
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
        MoveRider.define(builder, DATA_MOVE);
        Duets.Player.define(builder, DATA_DUET);
        builder.define(DATA_HELD_BY, -1);
        builder.define(DATA_JAWS, new CompoundTag());
        builder.define(DATA_CAUGHT, false);
        builder.define(DATA_PLANT, PLANT_OFF);
        builder.define(DATA_PITCH, 0.0F);
    }

    /** Up a plant now: sitting or climbing ({@link #PLANT_OFF} when on the ground), its body this steep (degrees, nose up). */
    void plantPose(float pitch, byte plant) {
        entityData.set(DATA_PLANT, plant);
        entityData.set(DATA_PITCH, pitch);
    }

    /** Whether it is up a plant (sitting or climbing; both sides). */
    public boolean onPlant() {
        return entityData.get(DATA_PLANT) != PLANT_OFF;
    }

    /** Drawing only: its body's slope (degrees, nose up; 0 on the ground), eased between ticks. */
    public float drawnPitch(float partialTick) {
        return Mth.lerp(partialTick, pitchDrawnO, pitchDrawn);
    }

    /** The players' side: a new doing's clock starts as its clip does here (its clip's own timing, a pivot's heading). */
    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (DATA_DOING_ID.equals(key) && level().isClientSide) {
            doingSince = tickCount;
        }
    }

    /**
     * Its body and head always on its heading, on both sides (it has no neck; the server turns all three together): on
     * the players' side Minecraft keeps a standing mob's body where it was till its head is well round, then swings it,
     * so a creature turning on the spot was drawn not turning and then snapping round (the spider's pivots, 2026-12-04).
     */
    @Override
    protected float tickHeadTurn(float yRot, float amount) {
        yBodyRot = getYRot();
        yHeadRot = getYRot();
        return amount;
    }

    /** Its block moves' rider (both sides). */
    public MoveRider rider() {
        return rider;
    }

    /** Its home (null until it has one). */
    @Nullable
    public BlockPos home() {
        return home;
    }

    public void setHome(BlockPos home) {
        this.home = home.immutable();
    }

    // --- what it does -------------------------------------------------------------------------------------------------

    public byte doing() {
        return entityData.get(DATA_DOING);
    }

    /** Its doing's clip (calm: {@code idle}). */
    public String doingClip() {
        String[] clips = doingClips();
        return clips[Mth.clamp(doing(), 0, clips.length - 1)];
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
    public int doingFor() {
        return tickCount - doingSince;
    }

    /** How far into its doing's clip it is (clip ticks; below 0 while the clip is still being eased into). */
    public int clipTick() {
        return doingFor() - blend();
    }

    /** A doing whose clip plays once (its clip file says so). */
    boolean oneShot(byte doing) {
        return doing > CALM && doing < doingClips().length && !clips().loops(doingClips()[doing]);
    }

    /** How long a one-shot doing lasts (ticks: its clip and its blend in); 0 for the loops. */
    int doingTicks(byte doing) {
        return oneShot(doing) ? clips().ticks(doingClips()[doing]) + blend() : 0;
    }

    /** Whether its doing is a one-shot that has played out. */
    boolean playedOut() {
        byte d = doing();
        return oneShot(d) && doingFor() >= doingTicks(d);
    }

    /** The doing of that clip (calm when it is none of its doings). */
    byte doingOf(String clip) {
        String[] clips = doingClips();
        for (byte d = 0; d < clips.length; d++) {
            if (clips[d].equals(clip)) {
                return d;
            }
        }
        return CALM;
    }

    /** The time of day by the one shared day clock (Minecraft's scale: 0 is 6:00, 1000 an hour). */
    public long dayTime() {
        return com.antcolonies.colony.Colony.dayTimeAt(level(), blockPosition()) % 24000L;
    }

    /** Whether the time of day is from {@code from} up to {@code to} (Minecraft's scale; across midnight when to is less). */
    boolean between(long from, long to) {
        long t = dayTime();
        return from <= to ? t >= from && t < to : t >= from || t < to;
    }

    /**
     * The speed setting (a share of its speed attribute, as routes take) that moves it this many blocks a second on level
     * land at size 1, its own size times that at its size (a bigger one's longer legs): Minecraft squares it on land, so it
     * moves (attribute x setting)^2 / 0.454 blocks a tick (the otter's {@code speedFor}, measured there).
     */
    public double speedFor(double blocksPerSecond) {
        double bps = blocksPerSecond * Mth.clamp(getScale(), 0.5, 1.2);
        return Math.sqrt(bps / 20.0 * 0.454) / getAttributeValue(Attributes.MOVEMENT_SPEED);
    }

    /** Its gait clip's own pace (blocks a second at size 1): its clip's speed in its body plan at its drawn scale. */
    public double pace(String gait) {
        return gaits.of(gait).madeFor() * 20.0 * modelScale();
    }

    /**
     * Where it was sent and at what speed setting (null: nowhere). Minecraft's route ends within a block of its goal and
     * counts a point reached 0.6 blocks off it, made for animals a block or more long: a 0.2-block insect stopped 1.5 blocks
     * short of its food and never got there (found 2026-12-03 by the step tests). So its route goes into the goal's block
     * itself ({@link GoExactly}), and it walks the last of the way, within that block, on its own.
     */
    @Nullable
    private Vec3 sentTo;
    private double sentSpeed, sentReach;
    /**
     * The last of the way it walks on its own only this near (blocks: a route into a block ends at most 0.83 off its
     * middle), and farther by as much as the place itself is off its block's middle (a place under a bush, 2026-12-09:
     * three in one block, 0.45 off its middle; a cricket's route ended 1.02 from its place and it never got there).
     */
    static final double LAST_STRETCH = 0.9;

    /**
     * Sends it walking (its route) to a place at this pace (blocks a second at size 1). False when there is no way there:
     * no route was found, or only one to the nearest spot it can get to and it is there already ({@link #cannotGetNearer};
     * a far place is still walked to in such parts).
     * Off its feet ({@link #footed}) no route can be planned yet, which is not "no way there": it stops and says true, so
     * its mind, finding it not on its way ({@link #onTheWay}), sends it again next tick, and once it stands the route is
     * planned (BUGS 590: a cricket put down at noon found no route to its cover on its first tick, before Minecraft had
     * marked it on the ground, and stood in the open for good).
     */
    boolean go(double x, double y, double z, double blocksPerSecond) {
        if (!footed()) {
            halt();
            return true;
        }
        if (getNavigation().isDone()) {
            // (Minecraft keeps its finished route when a new one is the same and will not walk it again: sent once more
            // to the block it last went to, it took that for "no way there", 2026-12-09)
            getNavigation().stop();
        }
        sentTo = new Vec3(x, y, z);
        sentSpeed = speedFor(blocksPerSecond);
        sentReach = LAST_STRETCH + Math.hypot(x - Math.floor(x) - 0.5, z - Math.floor(z) - 0.5);
        boolean found = GoExactly.to(this, x, y, z, sentSpeed);
        settingOff = found;
        if (!found) {
            sentTo = null;
        } else if (cannotGetNearer()) {
            halt();
            return false;
        }
        return found;
    }

    /**
     * Whether its route ends short of where it is sent and it stands at that end already, too far off for the last of the
     * way on its own. Minecraft's route finder gives the route to the nearest spot it can get to when a place cannot be
     * reached, and calls it found: an insect at a fence stood there all day, planning it again each tick (R16-8). (A route
     * ends up to 0.65 from its last square's middle, so in the next square at times: within a block is there.)
     */
    private boolean cannotGetNearer() {
        net.minecraft.world.level.pathfinder.Path path = getNavigation().getPath();
        var end = path == null || path.canReach() ? null : path.getEndNode();
        return end != null && Math.abs(end.x + 0.5 - getX()) < 1.0 && Math.abs(end.z + 0.5 - getZ()) < 1.0
                && Math.abs(end.y - getY()) < 1.0
                && (Math.hypot(sentTo.x - getX(), sentTo.z - getZ()) > sentReach || Math.abs(sentTo.y - getY()) > 0.6);
    }

    /**
     * Whether a route can be planned for it now: Minecraft's ground route finder plans one only for an animal on the
     * ground, in water or lava, or riding (its {@code GroundPathNavigation.canUpdatePath}). One just put into the world
     * (not on the ground till its first move), falling, knocked up by a hit or just out over its burrow's rim is not.
     */
    boolean footed() {
        return onGround() || isInLiquid() || isPassenger();
    }

    /**
     * The next step up or down on its route, for a kind that leaps over one instead of climbing it ({@link PreyFlier},
     * moved here 2026-12-15 for the field cricket's hop): its feet's place past the step, when the step's far square is
     * within {@code reach} (blocks) of it, else null. {@code on} true: a square further on, where the route goes on level.
     */
    @Nullable
    Vec3 pastStep(double reach, boolean on) {
        net.minecraft.world.level.pathfinder.Path path = getNavigation().getPath();
        if (path == null || path.isDone()) {
            return null;
        }
        int floor = Mth.floor(getY() + 1.0E-3), next = path.getNextNodeIndex();
        for (int i = Math.max(0, next - 1); i <= Math.min(path.getNodeCount() - 2, next + 1); i++) {
            var a = path.getNode(i);
            var b = path.getNode(i + 1);
            if (a.y != floor || b.y == a.y) {
                continue;
            }
            double ex = b.x + 0.5 - getX(), ez = b.z + 0.5 - getZ();
            if (ex * ex + ez * ez > reach * reach) {
                return null;                             // the step still a way off: it walks on
            }
            var land = on && i + 2 < path.getNodeCount() && path.getNode(i + 2).y == b.y ? path.getNode(i + 2) : b;
            return new Vec3(land.x + 0.5, land.y, land.z + 0.5);
        }
        return null;
    }

    /** Stops on its route. */
    void halt() {
        getNavigation().stop();
        sentTo = null;
        settingOff = false;
    }

    /** Whether it is on its way somewhere (its route, or the last of the way on its own). */
    boolean onTheWay() {
        return !getNavigation().isDone() || sentTo != null;
    }

    /** Its route done, the last of the way to where it was sent (run after its route, before its move control). */
    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        if (settingOff()) {
            return;                                      // turning round on the spot before it sets off
        }
        if (sentTo == null || !getNavigation().isDone()) {
            return;
        }
        double dx = sentTo.x - getX(), dz = sentTo.z - getZ(), d = Math.sqrt(dx * dx + dz * dz);
        if (d < 0.05 || d > sentReach || Math.abs(sentTo.y - getY()) > 0.6 || horizontalCollision) {
            sentTo = null;                               // there (or its route ended elsewhere, or a wall): done
            return;
        }
        getMoveControl().setWantedPosition(sentTo.x, getY(), sentTo.z, sentSpeed);
    }

    /** Turns to face a place (on the spot, at most its turn a tick). */
    void face(double x, double z) {
        float want = (float) (Mth.atan2(z - getZ(), x - getX()) * Mth.RAD_TO_DEG) - 90.0F;
        float turn = Mth.clamp(Mth.wrapDegrees(want - getYRot()), -maxTurn(), maxTurn());
        setYRot(getYRot() + turn);
        yBodyRot = getYRot();
        yHeadRot = getYRot();
    }

    /** Turns toward a heading (Minecraft's yaw), at most this many degrees this tick. */
    void turnTo(float yaw, float most) {
        float turn = Mth.clamp(Mth.wrapDegrees(yaw - getYRot()), -most, most);
        setYRot(getYRot() + turn);
        yBodyRot = getYRot();
        yHeadRot = getYRot();
    }

    /** Whether it faces this place within this many degrees. */
    boolean facing(double x, double z, double degrees) {
        float want = (float) (Mth.atan2(z - getZ(), x - getX()) * Mth.RAD_TO_DEG) - 90.0F;
        return Math.abs(Mth.wrapDegrees(want - getYRot())) <= degrees;
    }

    /**
     * Cover for a small creature: a plant it can sit in, hidden (tall grass, a fern, a dead bush, a dry tuft, short grass,
     * a flower; never a berry bush, whose thorns hurt anything moving in it).
     */
    static boolean cover(BlockState s) {
        if (Grazing.edible(s) || s.is(Blocks.DEAD_BUSH) || s.is(net.minecraft.tags.BlockTags.SMALL_FLOWERS)) {
            return true;
        }
        return s.getBlock() instanceof DoublePlantBlock || s.getBlock() instanceof com.antcolonies.savanna.block.DryGrassBlock
                || s.getBlock() instanceof com.antcolonies.savanna.block.TallDryGrassBlock;
    }

    /** The nearest block of cover it can stand in within this many blocks (its level or one off), or null. */
    @Nullable
    BlockPos coverNear(int reach) {
        BlockPos at = blockPosition();
        if (cover(level().getBlockState(at))) {
            return at;
        }
        BlockPos best = null;
        double bestD = Double.MAX_VALUE;
        for (BlockPos p : BlockPos.betweenClosed(at.offset(-reach, -1, -reach), at.offset(reach, 1, reach))) {
            if (!LandReady.at(level(), p) || !cover(level().getBlockState(p)) || !level().getBlockState(p.below()).isFaceSturdy(level(), p.below(), net.minecraft.core.Direction.UP)) {
                continue;
            }
            double d = p.distSqr(at);
            if (d < bestD) {
                bestD = d;
                best = p.immutable();
            }
        }
        return best;
    }

    // --- its body -----------------------------------------------------------------------------------------------------

    /** Its slow walk's speed kept from tick to tick (see {@link SlowWalk}). */
    private final SlowWalk slowWalk = new SlowWalk();

    /**
     * On a block move its move places it; else it walks as any animal, its slow walk's speed kept from tick to tick
     * ({@link SlowWalk}: Minecraft dropped it, the cricket walked at under half its pace).
     */
    @Override
    public void travel(Vec3 travelVector) {
        if (placement.placed()) {
            slowWalk.stop();
            return;                                      // (its duet sets it on its place: no walking, no falling)
        }
        if (rider.travel(mayStartMove())) {
            slowWalk.stop();
            return;
        }
        slowWalk.keep(this, zza != 0.0F);
        super.travel(travelVector);
        slowWalk.carried(this);
    }

    /** Whether a block move may start: calm, alive, its kind willing, in no duet. */
    protected boolean mayStartMove() {
        return doing() == CALM && !isDeadOrDying() && !isPassenger() && !duet.on() && !gripped();
    }

    /** Placed by a duet, nothing pushes it; and small creatures never push one another (a cricket shoved by a creeping spider). */
    @Override
    public boolean isPushable() {
        return !placement.placed() && super.isPushable();
    }

    @Override
    protected void doPush(Entity other) {
        if (!placement.placed() && !(other instanceof SmallCreature)) {
            super.doPush(other);
        }
    }

    @Override
    public void tick() {
        super.tick();
        Duets.Show show = duet.show();
        if (show != null) {
            duetPartner = show.partner();
        }
        Duets.Step step = duet.tick();                   // (on its duet's spot this tick, both sides: before the placement)
        placement.afterTick();
        rider.noteMoved();
        pitchDrawnO = pitchDrawn;
        pitchDrawn += Mth.clamp(entityData.get(DATA_PITCH) - pitchDrawn, -PITCH_TURN, PITCH_TURN);
        if (jaws != null) {
            jaws.tick();
        }
        if (level().isClientSide) {
            return;
        }
        if (step != Duets.Step.NONE) {
            duetTick(step, duet.beat());
        }
        if (step == Duets.Step.DONE || step == Duets.Step.CUT) {
            duetPartner = -1;
        }
        if (home == null) {
            home = blockPosition();
        }
        if (rider.play() != null && (hurtTime > 0 || doing() != CALM)) {
            rider.cut();                                // hurt, or a doing of its own: it stops where it is
        }
        if (duet.on()) {
            return;
        }
        // a one-shot played out: what its kind says comes after it (else calm); led too, since its body ends what it began
        // (a leap's crouch into its kick-off; 2026-12-08: a led locust stood crouched for good)
        if (oneShot(doing()) && playedOut()) {
            setDoing(after(doing()));
        }
    }

    /** What comes after a one-shot that has played out (calm unless its kind says). */
    protected byte after(byte doing) {
        return CALM;
    }

    /**
     * Its duet this tick (the server): on ({@link Duets.Step#ON}, with the clips' beat at this tick or null), played out
     * ({@link Duets.Step#DONE}) or cut short ({@link Duets.Step#CUT}); {@link #duetPartner} is its partner's id.
     */
    protected void duetTick(Duets.Step step, @Nullable Duets.Beat beat) {
    }

    /** Whether it walks (drawing only): it moved within the last {@link #WALK_HOLD} ticks (never a kind with no gait). */
    public boolean walking() {
        return gaits != null && rider.movedWithin(WALK_HOLD);
    }

    /**
     * Whether its kind walks at all (its body plan has gaits). A kind that only flies (the dragonfly, 2026-12-09) says no:
     * it has no gait, never walks and is never drawn walking; its own phases place it.
     */
    protected boolean walks() {
        return true;
    }

    /** How fast it moved lately (blocks a tick, eased). */
    public double stride() {
        return rider.stride();
    }

    /** Kept for good (the spider; the insects come and go near a player, {@link PreyInsect#removeWhenFarAway}). */
    @Override
    public boolean removeWhenFarAway(double distanceToClosestPlayer) {
        return false;
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double distanceSqr) {
        double reach = drawDistance() * getViewScale();
        return distanceSqr < reach * reach;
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
        setHealth(getMaxHealth());
        return out;
    }

    /**
     * The death clip played to its end (lying where it died), and a second more before the body goes. Held in a hunter's
     * jaws it stays (its hunter carries it, {@link #followHolder}, and eats it); let go, it lies {@link #LET_GO_LIES} first.
     */
    @Override
    protected void tickDeath() {
        deathTime++;
        if (level().isClientSide() || isRemoved()) {
            return;
        }
        if (awaitHolder && !held()) {
            if (tickCount - heldTick <= 40) {
                return;
            }
            awaitHolder = false;
            deathTime = 0;
            droppedDead = true;
        }
        if (held()) {
            awaitHolder = false;
            SmallCreature by = heldBy();
            if (by == null || !by.isAlive() || tickCount - heldTick > 40) {
                setHeldBy(null);                         // its hunter gone (unloaded, dead): it falls where it was
                deathTime = 0;
                droppedDead = true;
            }
            return;
        }
        int lies = droppedDead ? LET_GO_LIES : liesCaught() ? JawGrip.LIES : liesDead();
        if (deathTime >= lies) {
            level().broadcastEntityEvent(this, (byte) 60);
            remove(Entity.RemovalReason.KILLED);
        } else if (jaws != null) {
            jaws.dying();
        }
    }

    /**
     * How long its body lies where it died before it goes (ticks): its death clip played out and a second more, unless its
     * kind says (the moth the bees stung to death lies to be found, 2026-12-09).
     */
    protected int liesDead() {
        return clips().ticks("death") + blend() + 20;
    }

    /** Killed by driver ants and lying as their prey: drawn without the red of a hurt animal (both sides). */
    public boolean liesCaught() {
        return entityData.get(DATA_CAUGHT);
    }

    /** A body let go of by its hunter lies this long (ticks) before it goes. */
    static final int LET_GO_LIES = 200;
    /** The tick its hunter last carried it, and whether it was let go of dead. */
    private int heldTick;
    private boolean droppedDead;

    /** Carried in its hunter's jaws this tick (the server): kept where its hunter is, so it is loaded and seen with it. */
    void followHolder(SmallCreature hunter) {
        heldTick = tickCount;
        setDeltaMovement(Vec3.ZERO);
        setPos(hunter.getX(), hunter.getY() + 0.05, hunter.getZ());
    }

    /** Never pushed, hit or shown on its own while held. */
    @Override
    public boolean isPickable() {
        return !held() && super.isPickable();
    }

    /** Killed in a hunter's duet (the server): dead at once (its clip ended dead), no loot, held in the hunter's jaws. */
    void killedBy(SmallCreature hunter) {
        setHeldBy(hunter);
        heldTick = tickCount;
        setHealth(0.0F);
        die(damageSources().mobAttack(hunter));
    }

    @Override
    protected boolean shouldDropLoot() {
        return !held() && !liesCaught() && super.shouldDropLoot();
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        boolean hit = super.hurt(source, amount);
        if (hit && !level().isClientSide && isAlive() && !led) {
            hurtBy(source);                              // (in a duet too: the duet is cut, hurt, on its next tick)
        }
        return hit;
    }

    /** What its kind does when it is hurt (its mind's own). */
    protected abstract void hurtBy(DamageSource source);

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
        if (held()) {
            tag.putBoolean("Held", true);
        }
        if (liesCaught()) {
            tag.putBoolean("Caught", true);
        }
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        life.load(tag);
        home = NbtUtils.readBlockPos(tag, "Home").orElse(null);
        led = tag.getBoolean("Led");
        entityData.set(DATA_CAUGHT, tag.getBoolean("Caught"));
        life.apply();
        if (tag.getBoolean("Held")) {
            awaitHolder = true;                          // (its hunter finds it again by its id: KingBaboonSpiderEntity.holdPrey)
            heldTick = tickCount;
        }
    }

    /** Loaded held: its hunter has a few ticks to find it again before it falls. */
    boolean awaitHolder;

    /** For the in-game camera's recordings: its doing, its move, its home (each kind adds its own). */
    @Override
    public void filmFacts(java.util.Map<String, Object> out) {
        out.put("doing", doingClip());
        out.put("doing_for", doingFor());
        out.put("move", rider.clip() == null ? "" : rider.clip());
        out.put("home", home == null ? "" : home.toShortString());
        Duets.Duet playing = duet.duet();
        out.put("duet", playing == null ? "none" : playing.name());
        out.put("in_duet", duet.on());
        out.put("held", held());
        byte plant = entityData.get(DATA_PLANT);
        out.put("plant", plant == PLANT_CLIMBING ? "climbing" : plant == PLANT_SITTING ? "sitting" : "off");
    }

    /** What it is about, for tests' messages. */
    public String about() {
        var p = getNavigation().getPath();
        return model() + " doing " + doingClip() + " for " + doingFor() + ", move " + rider.clip() + ", home " + home
                + ", at " + String.format("%.2f %.2f %.2f", getX(), getY(), getZ())
                + ", route " + (p == null ? "none" : p.getNextNodeIndex() + "/" + p.getNodeCount() + " to " + p.getTarget())
                + ", day " + dayTime() + aboutMore();
    }

    /** More of what it is about (each kind's own). */
    protected String aboutMore() {
        return "";
    }

    // --- clips --------------------------------------------------------------------------------------------------------

    /** Its clips as its clip file says them (each one's length and whether it loops). */
    public Clips clips() {
        return Clips.of(getClass(), com.antcolonies.savanna.SavannaMod.MODID, model());
    }

    /** Clips named by the film camera ({@code film:<clip>}, played looped), and the moves' and the doings' clips. */
    private static final java.util.Map<String, RawAnimation> FILM_CLIPS = new java.util.concurrent.ConcurrentHashMap<>();
    private static final java.util.Map<String, RawAnimation> HELD_CLIPS = new java.util.concurrent.ConcurrentHashMap<>();
    private static final RawAnimation IDLE = RawAnimation.begin().thenLoop("idle");

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        SteadyController<SmallCreature> body = new SteadyController<>(this, "body", blend(), this::animate);
        body.clock((c, clip, tick) -> c.clipClock(clip, tick));
        body.setCustomInstructionKeyframeHandler(note -> {
        });         // (the clips' stage, arc and place notes are for the tools and the game's own reading)
        controllers.add(body);
    }

    /**
     * Drawing only: how far into this clip it is drawn (ticks of the clip), or below 0 to let the clip play on its own:
     * its duet's clip at the duet's moment; a block move's clip on the move's own time; a kind's own clips its own
     * ({@link #ownClip}).
     */
    protected double clipClock(String clip, double tick) {
        double d = duet.clock(clip, tick);
        return d >= 0.0 ? d : rider.clock(clip, tick);
    }

    /** Drawing only: the blend into its own clip ({@link #ownClip}; ticks, at least 1: GeckoLib divides by it). */
    protected int ownBlend() {
        return blend();
    }

    /**
     * Drawing only: its death's clips when its kind plays more than its {@code death} (one made once and kept; null: its
     * {@code death} alone). The giant water bug killed in flight folds its wings in its {@code land} first (2026-12-10).
     */
    @Nullable
    protected RawAnimation deathAnim() {
        return null;
    }

    /** Drawing only: a clip of its kind's own that comes before everything but a film's and its death (null: none). */
    @Nullable
    protected RawAnimation ownClip() {
        return null;
    }

    /**
     * Drawing only: where its model's root is drawn (blocks; null: at its box), turned {@link #pinnedYaw}, its clip's own
     * path drawn at the world's size whatever its own (the spider's clips in its burrow carry it themselves).
     */
    @Nullable
    public Vec3 pinnedRoot() {
        return null;
    }

    /** Drawing only: the heading its model is drawn at while {@link #pinnedRoot} pins it. */
    public float pinnedYaw() {
        return yBodyRot;
    }

    /**
     * Drawing only: while pinned, its root's place and y turn now (model px and degrees in the pinned frame, from its
     * clip's own place note), drawn as they are and never blended from the clip before, so a change of clip smears no
     * path; null: GeckoLib's own.
     */
    @Nullable
    public float[] drawnRoot(float partialTick) {
        return null;
    }

    /** Drawing only: whether its root stays at rest whenever it is not pinned (its kind's clips never move it). */
    public boolean rootStill() {
        return false;
    }

    /**
     * Drawing only: the model it is drawn with, its geo and its coats' first name (its kind's {@link #model}, unless its
     * kind draws one of its own: the rhinoceros beetle's hornless female, 2026-12-08). Its clips and body plan stay its kind's.
     */
    public String look() {
        return model();
    }

    /** Drawing only: the first part of its coat's file name: its look's, unless its looks share their coats (the cicada's and the field cricket's female wears the male's). */
    public String coatLook() {
        return look();
    }

    /** Drawing only: its coat, a place in its kind's list of coats (0: the first; the shield bug's eight, the rhinoceros beetle's two). */
    public int coat() {
        return 0;
    }

    /**
     * Drawing only: how far down into the ground its model is drawn now (blocks at its size; 0: on its box's floor). The
     * rhinoceros beetle dug in by day (2026-12-08): its box stays where it is, only its drawing sinks.
     */
    public double drawnSink(float partialTick) {
        return 0.0;
    }

    /** How fast its looping clips play: 0.92 to 1.08 of their speed, fixed for each one, so a crowd never breathes in step. */
    public double loopRate() {
        long bits = getUUID().getLeastSignificantBits() ^ getUUID().getMostSignificantBits();
        double own = 0.92 + 0.16 * (Math.floorMod(bits, 1000L) / 999.0);
        return jaws != null && doing() != CALM && doing() == struggleDoing() ? own * jaws.tired() : own;
    }

    /** The speed its gait is judged at (blocks a tick at its model's size 1). */
    double gaitSpeed() {
        return stride() / Math.max(0.01, getScale() * modelScale());
    }

    /** Drawing only: the gait it walks in at this speed (by speed, unless its kind's mind picks one: the spider's creep). */
    protected Gaits.Gait gaitFor(double speed) {
        return gaits.pick(speed);
    }

    /**
     * Drawing only: what it plays standing calm (its idle, at its own pace, unless its kind says: the spider frozen
     * mid-creep, or holding its prey).
     */
    protected RawAnimation stillClip(AnimationController<SmallCreature> player) {
        player.setAnimationSpeed(loopRate());
        return IDLE;
    }

    /** Its clip as a loop or held, as its clip file says (one made once and kept, so asking again never restarts it). */
    protected RawAnimation clipAnim(String clip) {
        return clips().anim(clip);
    }

    private PlayState animate(AnimationState<SmallCreature> state) {
        AnimationController<SmallCreature> player = state.getController();
        player.setAnimationSpeed(1.0);
        if (firstDrawn < 0L) {
            firstDrawn = level().getGameTime();             // new to this player's sight: hidden while its first clip blends in
        }
        boolean first = blendingIn();
        player.transitionLength(first ? FIRST_BLEND : blend());
        Component film = getCustomName();
        if (film != null && film.getString().startsWith("film:")) {
            return state.setAndContinue(FILM_CLIPS.computeIfAbsent(film.getString().substring(5), c -> RawAnimation.begin().thenLoop(c)));
        }
        String duetClip = duet.clip();
        if (duetClip != null) {                          // a duet wins over everything else it does (dead at its end too)
            return state.setAndContinue(HELD_CLIPS.computeIfAbsent(duetClip, n -> RawAnimation.begin().thenPlayAndHold(n)));
        }
        if (isDeadOrDying()) {
            RawAnimation dying = held() ? null : deathAnim();
            if (dying != null) {
                return state.setAndContinue(dying);
            }
            String last = held() ? heldClip() : "death";
            return state.setAndContinue(HELD_CLIPS.computeIfAbsent(last, c -> RawAnimation.begin().thenPlayAndHold(c)));
        }
        RawAnimation own = ownClip();
        if (own != null) {
            player.transitionLength(first ? FIRST_BLEND : ownBlend());
            return state.setAndContinue(own);
        }
        BlockMoves.Play move = rider.play();
        if (move != null) {
            if (move.turning(level().getGameTime())) {
                // turning square to the step on the spot first: its walk at half its pace, its feet stepping round
                player.setAnimationSpeed(0.5);
                return state.setAndContinue(gaits.of("walk").loop());
            }
            return state.setAndContinue(HELD_CLIPS.computeIfAbsent(moves().clip(move), n -> RawAnimation.begin().thenPlayAndHold(n)));
        }
        byte d = doing();
        int id = entityData.get(DATA_DOING_ID);
        if (id != shownDoingId) {
            shownDoingId = id;
            if (d != CALM) {
                player.forceAnimationReset();                // a new doing: its clip from the start
            }
        }
        String[] clips = doingClips();
        if (d > CALM && d < clips.length) {
            if (!oneShot(d)) {
                player.setAnimationSpeed(loopRate());
            }
            return state.setAndContinue(clips().anim(clips[d]));
        }
        if (entityData.get(DATA_PLANT) == PLANT_CLIMBING) {
            // climbing a plant, at its walk's own pace (BushClimb): its walk at its own speed
            return state.setAndContinue(gaits.of("walk").loop());
        }
        if (walking()) {
            // its gait by how fast it goes, each clip's pace following its stride so its feet never slide
            double s = gaitSpeed();
            Gaits.Gait gait = gaitShift.shown(gaitFor(s), s, player);
            player.setAnimationSpeed(gait.rate(s));
            return state.setAndContinue(gait.loop());
        }
        return state.setAndContinue(stillClip(player));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return cache;
    }
}
