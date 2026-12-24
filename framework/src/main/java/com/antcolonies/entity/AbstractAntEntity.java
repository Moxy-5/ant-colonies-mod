package com.antcolonies.entity;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.jetbrains.annotations.Nullable;

import com.antcolonies.ColonyFrameworkMod;
import com.antcolonies.colony.ColonyHooks;
import com.antcolonies.colony.ColonyQuestions;
import com.antcolonies.nav.AntMoveControl;
import com.antcolonies.colony.Colony;
import com.antcolonies.registry.ModTags;
import com.antcolonies.colony.ColonyManager;
import com.antcolonies.colony.ColonyNews;
import com.antcolonies.colony.ColonyRole;
import com.antcolonies.colony.Nest;
import com.antcolonies.debug.Perf;
import com.antcolonies.entity.body.AntAnimationController;
import com.antcolonies.entity.body.BodyPlans;
import com.antcolonies.entity.body.EdgeOver;
import com.antcolonies.entity.body.Spine;
import com.antcolonies.entity.load.CarriedLoad;
import com.antcolonies.entity.load.FrameworkLoads;
import com.antcolonies.entity.load.LoadKind;
import com.antcolonies.entity.body.LostLegs;
import com.antcolonies.fight.FightNumbers;
import com.antcolonies.fight.Fights;
import com.antcolonies.entity.goal.AllogroomGoal;
import com.antcolonies.entity.goal.AntWanderGoal;
import com.antcolonies.entity.goal.GroomGoal;
import com.antcolonies.entity.goal.NapGoal;
import com.antcolonies.entity.goal.NoticeGoal;
import com.antcolonies.nav.AntNavigator;
import com.antcolonies.nav.AntPathFinder;
import com.antcolonies.nav.Doorway;
import com.antcolonies.species.SpeciesProfile;
import com.antcolonies.species.SpeciesProfiles;
import com.antcolonies.nav.Foothold;
import com.antcolonies.nav.Slope;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationState;
import software.bernie.geckolib.animation.PlayState;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

/** Shared base for every colony insect: never despawns, doesn't push, plays idle/walk animations. */
public abstract class AbstractAntEntity extends PathfinderMob implements GeoEntity {
    private static final RawAnimation IDLE = RawAnimation.begin().thenLoop("idle");
    private static final RawAnimation WALK = RawAnimation.begin().thenLoop("walk");
    /**
     * The walks for each speed (2026-10-16): real ants walk faster mostly by taking longer strides, so a slow ant takes
     * short steps and a fast one long ones. Slowest first; each clip says the speeds it is for (its "speeds" note), and
     * the body player changes between them in step ({@code AntAnimationController.gearFor}). Every model's file has
     * them (the termites' since 2026-10-18, made by tools/termite_models.py).
     */
    private static final RawAnimation WALK_SLOW = RawAnimation.begin().thenLoop("walk_slow");
    private static final RawAnimation WALK_FAST = RawAnimation.begin().thenLoop("walk_fast");
    private static final List<RawAnimation> WALKS = List.of(WALK_SLOW, WALK, WALK_FAST);
    /** The walks with legs bitten off, by clip name (M8 step 2d, {@link LostLegs#walkClip}). */
    private static final java.util.Map<String, RawAnimation> LOST_WALKS = new java.util.concurrent.ConcurrentHashMap<>();
    /** Stepping round to turn where it stands (to the right, to the left; see {@link #measureWalk}). Ants and termites. */
    private static final RawAnimation TURN_R = RawAnimation.begin().thenLoop("turn_r");
    private static final RawAnimation TURN_L = RawAnimation.begin().thenLoop("turn_l");
    /** Asleep: still, and now and then a short bout of antenna twitches (see {@link #napTicks}). Ants only. */
    private static final RawAnimation SLEEP = RawAnimation.begin().thenLoop("sleep");
    private static final RawAnimation SLEEP_TWITCH = RawAnimation.begin().thenLoop("sleep_twitch");
    /** On hot ground: standing and walking tall on straight legs, the gaster up. Ants only. */
    private static final RawAnimation IDLE_HOT = RawAnimation.begin().thenLoop("idle_hot");
    private static final RawAnimation WALK_HOT = RawAnimation.begin().thenLoop("walk_hot");
    /** Ticks to blend into a nap and out of it (slow, as a real ant settles; other changes take 3). */
    private static final int SETTLE_TICKS = 20;
    /**
     * Noticing a player (see {@code NoticeGoal}): standing taller, forebody up, antennae pointed and flicking, the head
     * cocked one way and the other (look), or the same with the jaws open (look_wary, a shy ant). Ants only.
     */
    private static final RawAnimation LOOK = RawAnimation.begin().thenLoop("look");
    private static final RawAnimation LOOK_WARY = RawAnimation.begin().thenLoop("look_wary");
    /** A termite frozen at a shake of the ground: antennae raised and quivering. Termites only. */
    private static final RawAnimation FREEZE = RawAnimation.begin().thenLoop("freeze");
    /** Ticks to blend into a look and out of it. */
    private static final int LOOK_SETTLE_TICKS = 6;
    /**
     * Cleaning an antenna with the comb on the front leg (see {@code GroomGoal}), the left, the right, or both one after
     * the other. Played once at the speed they were made; the last frame (the standing pose) is held. Ants only.
     */
    private static final RawAnimation GROOM_L = RawAnimation.begin().thenPlayAndHold("groom_antenna_l");
    private static final RawAnimation GROOM_R = RawAnimation.begin().thenPlayAndHold("groom_antenna_r");
    private static final RawAnimation GROOM_BOTH = RawAnimation.begin().thenPlayAndHold("groom_antenna_both");
    /**
     * Cleaning a nestmate (M8 step 3Q, see {@code AllogroomGoal}): bowed over it, the jaws nibbling, the antennae tapping
     * it. A loop, at the speed it was made.
     */
    private static final RawAnimation GROOM_NESTMATE = RawAnimation.begin().thenLoop("groom_nestmate");
    // M8 step 5: dabbing the metapleural gland's secretion on a nestmate's infected wound; carried home by a nestmate,
    // legs and antennae folded tight (the "pupal pose" real hurt Megaponera take, Frank et al. 2017).
    private static final RawAnimation GLAND_DAB = RawAnimation.begin().thenLoop("gland_dab");
    private static final RawAnimation CARRIED = RawAnimation.begin().thenLoop("carried");
    /**
     * Digging (see {@code DigGoal}): the forebody and head down, the jaws biting, the front legs raking the loose soil
     * back by turns, the antennae tapping the face it digs. Ants only.
     */
    private static final RawAnimation DIG = RawAnimation.begin().thenLoop("dig");
    /**
     * Carrying something in the jaws (played by the head player only, over the walk or the stand): the head held up, the
     * jaws closed on the load, the antennae high. Ants only.
     */
    private static final RawAnimation CARRY = RawAnimation.begin().thenLoop("carry");
    /** How long the cleaning clips last (ticks; worker_ant.animation.json, made by tools/ant_models.py). */
    public static final int GROOM_ONE_TICKS = 52;
    public static final int GROOM_BOTH_TICKS = 104;
    /** Ticks to blend into a cleaning clip and out of it (my pick, to confirm). */
    public static final int GROOM_SETTLE_TICKS = 4;
    /** The look round with the head out of a chimney's mouth (termites; see DoorwayMotion). */
    private static final RawAnimation PEEK = RawAnimation.begin().thenPlay("peek");
    /** How far (blocks a tick) a worker climbs at its normal speed: its legs then step at 1.5 times the walk animation. */
    private static final double CLIMB_STEP = 0.05;

    /**
     * The surface the body is on (a {@link Direction} 3D id in the low 3 bits: 0 = DOWN = a floor, 1 = UP = a ceiling,
     * 2 to 5 = the wall on that side; on a ceiling the high bits hold the wall its heading is measured from), and where
     * the head points (degrees: on a wall 0 up, 180 down, +90 to its left; on a ceiling see
     * {@link AntNavigator#getCeilingRef}). Synced so the renderer can lay the body on the surface (see
     * {@link #getBodyTilt} and the other body angles).
     */
    private static final EntityDataAccessor<Byte> DATA_SURFACE =
            SynchedEntityData.defineId(AbstractAntEntity.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<Float> DATA_HEADING =
            SynchedEntityData.defineId(AbstractAntEntity.class, EntityDataSerializers.FLOAT);
    /** How fast the drawn body turns (degrees per tick) onto a new surface, round a corner or to a new heading. */
    private static final float BODY_TURN_SPEED = 30.0F;
    /** How fast (degrees a tick) the drawn body tilts to the slope it walks on. */
    private static final float SLOPE_TILT_SPEED = 9.0F;
    /**
     * What the body is doing besides holding its surface, for the client: bit 0 = looking round with its head out of a
     * doorway's mouth (plays the "peek" animation), bit 1 = tipping over to its new surface slowly (over a mouth's rim),
     * bit 2 = inside a channel (a termite tunnel: drawn in the channel's middle, not pressed against a wall), bit 3 =
     * asleep (see {@code NapGoal}), bit 4 = on hot ground (see {@link #checkHeat}).
     */
    private static final EntityDataAccessor<Byte> DATA_POSE_FLAGS =
            SynchedEntityData.defineId(AbstractAntEntity.class, EntityDataSerializers.BYTE);
    /**
     * What it is noticing (see {@code NoticeGoal}): {@link #NOTICE_NONE}, {@link #NOTICE_LOOK} (looking at a player: the
     * look clips, the head turned toward it), {@link #NOTICE_WARY} (the same, jaws open, a shy one) or
     * {@link #NOTICE_FREEZE} (a termite frozen at a shake of the ground). Synced for the clips and the head look.
     */
    private static final EntityDataAccessor<Byte> DATA_NOTICE =
            SynchedEntityData.defineId(AbstractAntEntity.class, EntityDataSerializers.BYTE);
    public static final byte NOTICE_NONE = 0;
    public static final byte NOTICE_LOOK = 1;
    public static final byte NOTICE_WARY = 2;
    public static final byte NOTICE_FREEZE = 3;
    /**
     * A short piece of body work it is doing, for the client's clips: {@link #ACTIVITY_NONE}, cleaning its left, right
     * or both antennae ({@link #ACTIVITY_GROOM_L}, {@link #ACTIVITY_GROOM_R}, {@link #ACTIVITY_GROOM_BOTH}; see
     * {@code GroomGoal}) or biting soil loose ({@link #ACTIVITY_DIG}). Synced.
     */
    private static final EntityDataAccessor<Byte> DATA_ACTIVITY =
            SynchedEntityData.defineId(AbstractAntEntity.class, EntityDataSerializers.BYTE);
    public static final byte ACTIVITY_NONE = 0;
    public static final byte ACTIVITY_GROOM_L = 1;
    public static final byte ACTIVITY_GROOM_R = 2;
    public static final byte ACTIVITY_GROOM_BOTH = 3;
    public static final byte ACTIVITY_DIG = 4;
    /** Cleaning a nestmate (M8 step 3Q, {@code AllogroomGoal}). */
    public static final byte ACTIVITY_ALLOGROOM = 5;
    /** Dabbing gland secretion on a nestmate's infected wound (M8 step 5, {@code WoundCareGoal}). */
    public static final byte ACTIVITY_GLAND_DAB = 6;
    /** How pale a young worker is drawn, 0 (grown dark) to 100 (just grown up). Synced for the renderer. */
    private static final EntityDataAccessor<Byte> DATA_YOUTH =
            SynchedEntityData.defineId(AbstractAntEntity.class, EntityDataSerializers.BYTE);
    /** In a tunnel dug by cubes: how the body is turned, and the bends of its neck and rear (0: in no such tunnel; {@link com.antcolonies.entity.body.TunnelPose}). */
    private static final EntityDataAccessor<org.joml.Quaternionf> DATA_TUNNEL_TURN =
            SynchedEntityData.defineId(AbstractAntEntity.class, EntityDataSerializers.QUATERNION);
    private static final EntityDataAccessor<Integer> DATA_TUNNEL_BENDS =
            SynchedEntityData.defineId(AbstractAntEntity.class, EntityDataSerializers.INT);
    /** {@link #grownUpAt} before it is known (a worker from a spawn egg or an older save: its colony gives it an age). */
    public static final long AGE_NOT_SET = Long.MIN_VALUE;
    private static final int PEEKING = 1;
    private static final int TURNING_SLOWLY = 2;
    private static final int IN_CHANNEL = 4;
    private static final int ASLEEP = 8;
    private static final int ON_HOT_GROUND = 16;
    private static final int PARALYSED = 32;
    /**
     * The attack clip it is playing (M8 step 2b, the Matabele's grab and sting or bite and stab down; empty for none),
     * chosen by {@link #attackFor}. Synced so the client plays it.
     */
    private static final EntityDataAccessor<String> DATA_STRIKE =
            SynchedEntityData.defineId(AbstractAntEntity.class, EntityDataSerializers.STRING);
    /** The legs bitten off (M8 step 2d, six bits, {@link LostLegs}). Synced so the model hides them and walks without. */
    private static final EntityDataAccessor<Byte> DATA_LOST_LEGS =
            SynchedEntityData.defineId(AbstractAntEntity.class, EntityDataSerializers.BYTE);
    /**
     * A foe clamped on to a leg (M8 step 2c, {@link Clamp}): 0 for none, else the leg's index plus 1, and
     * {@link #CLAMP_DEAD} for a dead head (drawn on the leg); with the head's look and size. Synced so the client draws it.
     */
    private static final EntityDataAccessor<Byte> DATA_CLAMP =
            SynchedEntityData.defineId(AbstractAntEntity.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<String> DATA_CLAMP_LOOK =
            SynchedEntityData.defineId(AbstractAntEntity.class, EntityDataSerializers.STRING);
    private static final EntityDataAccessor<Float> DATA_CLAMP_SIZE =
            SynchedEntityData.defineId(AbstractAntEntity.class, EntityDataSerializers.FLOAT);
    private static final byte CLAMP_DEAD = 8;
    /** It is clamped on to another insect's leg (M8 step 2c): the client plays its hold-on clip. */
    private static final EntityDataAccessor<Boolean> DATA_CLAMPING =
            SynchedEntityData.defineId(AbstractAntEntity.class, EntityDataSerializers.BOOLEAN);

    /**
     * What it holds (a soil pellet, a seed, bread, forage, a nodule in the jaws or the crop, an egg, a dead nestmate, or
     * a species' own load): one row of the load list, {@link LoadKind} (Project Apex part 3, step T3). One slot: it
     * holds one load at a time. Synced so the renderer can draw it ({@code client.LoadLooks}). Saved, each row with its
     * own save words.
     */
    private static final EntityDataAccessor<CarriedLoad> DATA_LOAD =
            SynchedEntityData.defineId(AbstractAntEntity.class, CarriedLoad.SERIALIZER);

    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);

    private final AntNavigator navigator = new AntNavigator(this);

    /** Which colony this ant belongs to (null = none). Saved with the ant. */
    @Nullable
    private UUID colonyId;
    /** The game time this worker grew up (came out of its egg or nymph stage); its age decides its usual job. Saved. */
    private long grownUpAt = AGE_NOT_SET;

    /** How many seconds in a row the ant has had nothing to do. Server side only, not saved. */
    private int idleSeconds;
    /** Whether the navigator set the motion last tick (so the leftover ladder push can be cleared when it lets go). */
    private boolean wasAttached;
    /** The navigator's exact motion on the last tick it held this insect to a surface (server). */
    private Vec3 lastClimbMotion = Vec3.ZERO;

    // Client only: how the body is drawn, turned smoothly toward the synced surface and heading (see AntRenderer).
    // While on a wall (or tipping onto or off one) the body is drawn by these three angles instead of the body yaw:
    // the yaw of the wall it faces, the tilt (0 = lying on the floor, 90 = upright on the wall) and the heading within it.
    private boolean wallPose;
    private float bodyTilt;
    private float bodyTiltO;
    /** Client: going over an outside edge, where the drawn feet are put (see {@link #getEdgeShift}); null otherwise. */
    @Nullable
    private Vec3 edgeShift;
    @Nullable
    private Vec3 edgeShiftO;
    /** Client: what is left of the edge pose's shift while it fades out (see {@link #fadeEdge}). */
    private Vec3 edgeLeft = Vec3.ZERO;
    private boolean edgeFading;
    /** Client: how the drawn body tilts on a slope (a ramp): head up (pitch) and right side up (roll), in degrees. */
    private float slopePitch;
    private float slopePitchO;
    private float slopeSink;
    private float slopeSinkO;
    private float slopeRoll;
    private float slopeRollO;
    private float wallYaw;
    private float wallYawO;
    private float bodyHeading;
    private float bodyHeadingO;
    /** The way the body faced when it last lay on a floor (drawn by its body yaw), to tip up onto a wall from. */
    private float floorYaw;

    protected AbstractAntEntity(EntityType<? extends AbstractAntEntity> type, Level level) {
        super(type, level);
        this.moveControl = new AntMoveControl(this);
        applyBodySize();
    }

    /**
     * Real sizes (2026-11-05, {@link com.antcolonies.entity.body.BodySizes}): its own size on top of its body's (1 for
     * every insect but one with a size of its own, a Matabele drawn at its own length).
     */
    protected float ownSize() {
        return 1.0F;
    }

    /**
     * Sets its {@link Attributes#SCALE} to its body's size factor times its own size: the drawing, the box and the
     * climbing body follow (the game sends it to the players). On being made, after loading (an old save's scale is not
     * kept) and when its own size changes.
     */
    public final void applyBodySize() {
        AttributeInstance scale = getAttribute(Attributes.SCALE);
        if (scale != null) {
            double size = com.antcolonies.entity.body.BodySizes.of(getType()) * ownSize();
            if (Math.abs(scale.getBaseValue() - size) > 1.0E-6) {
                scale.setBaseValue(size);
            }
        }
    }

    /** Real sizes: how far off insects are drawn (blocks, times the player's entity distance setting), whatever their size. */
    public static final double DRAW_DISTANCE = 48.0;

    /**
     * Drawn out to {@link #DRAW_DISTANCE} (real sizes, 2026-11-05): the game's own rule draws a mob out to 64 times its
     * box's size, so a termite worker at its real size would vanish 7 blocks off and a raid column blink out half way
     * down.
     */
    @Override
    public boolean shouldRenderAtSqrDistance(double distanceSqr) {
        double reach = DRAW_DISTANCE * getViewScale();
        return distanceSqr < reach * reach;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_SURFACE, (byte) Direction.DOWN.get3DDataValue());
        builder.define(DATA_HEADING, 0.0F);
        builder.define(DATA_POSE_FLAGS, (byte) 0);
        builder.define(DATA_NOTICE, NOTICE_NONE);
        builder.define(DATA_ACTIVITY, ACTIVITY_NONE);
        builder.define(DATA_YOUTH, (byte) 0);
        builder.define(DATA_LOAD, CarriedLoad.NONE);
        builder.define(DATA_STRIKE, "");
        builder.define(DATA_LOST_LEGS, (byte) 0);
        builder.define(DATA_CLAMP, (byte) 0);
        builder.define(DATA_CLAMP_LOOK, "");
        builder.define(DATA_CLAMP_SIZE, 0.1F);
        builder.define(DATA_CLAMPING, false);
        builder.define(DATA_TUNNEL_TURN, new org.joml.Quaternionf());
        builder.define(DATA_TUNNEL_BENDS, 0);
    }

    /** What it holds ({@link CarriedLoad#NONE}: nothing). */
    public CarriedLoad getLoad() {
        return entityData.get(DATA_LOAD);
    }

    /** Whether it holds a load of this row. */
    public boolean isCarrying(LoadKind kind) {
        return getLoad().is(kind);
    }

    /**
     * Takes this load into its jaws (or its crop); {@link CarriedLoad#NONE} empties them. It holds one load at a time:
     * the jobs only pick something up with empty jaws ({@link #hasFullMandibles}).
     */
    public void setLoad(CarriedLoad load) {
        CarriedLoad held = getLoad();
        if (!held.isEmpty() && !load.isEmpty() && held.kind() != load.kind()) {
            // Never seen: every job picks up only with empty jaws. Logged so a full run would show it if one did.
            ColonyFrameworkMod.LOGGER.warn("[load] insect {} took a load of {} while holding {}, which it let go", getId(), load.kind(), held.kind());
        }
        entityData.set(DATA_LOAD, load);
    }

    /** Empties its jaws if it holds a load of one of these rows (and only then). */
    public void letGoOf(LoadKind... kinds) {
        for (LoadKind kind : kinds) {
            if (isCarrying(kind)) {
                entityData.set(DATA_LOAD, CarriedLoad.NONE);
                return;
            }
        }
    }

    /** The block type of the pellet this ant carries, or null if it holds no soil. */
    @Nullable
    public BlockState getCarriedBlock() {
        return isCarrying(FrameworkLoads.SOIL) ? getLoad().block() : null;
    }

    /** Whether this ant can carry soil out and pack it into place. A queen can only dig: the soil stays where it falls. */
    public boolean canPlaceBlocks() {
        return true;
    }

    /** Whether it holds a soil pellet. */
    public boolean isCarrying() {
        return isCarrying(FrameworkLoads.SOIL);
    }

    /** Takes a soil pellet of this block; null lets go of the pellet it holds (if it holds one). */
    public void setCarriedBlock(@Nullable BlockState state) {
        if (state == null) {
            letGoOf(FrameworkLoads.SOIL);
        } else {
            setLoad(CarriedLoad.of(FrameworkLoads.SOIL, state));
        }
    }

    /**
     * The item it carries in its jaws or its crop: a seed, a piece of ant bread, forage, a fungus nodule (empty if
     * none).
     */
    public ItemStack getCarriedSeed() {
        CarriedLoad load = getLoad();
        return load.is(FrameworkLoads.ITEM) || load.is(FrameworkLoads.CROP) ? load.item() : ItemStack.EMPTY;
    }

    /** Whether the ant holds a seed (on its way to the food store or the mill). */
    public boolean isCarryingSeed() {
        return !getCarriedSeed().isEmpty() && !isCarryingBread();
    }

    /**
     * Whether the ant holds the nurses' food for the queen and the young: a piece of ant bread, plain or rich, or a
     * termite's fungus nodule (on its way to the queen or a larva or nymph): {@link ModTags#NURSE_FOOD}.
     */
    public boolean isCarryingBread() {
        return getCarriedSeed().is(ModTags.NURSE_FOOD) || isCarryingRichBread();
    }

    /** Whether the piece of bread the ant holds is rich ant bread ({@link ModTags#RICH_NURSE_FOOD}). */
    public boolean isCarryingRichBread() {
        return getCarriedSeed().is(ModTags.RICH_NURSE_FOOD);
    }

    /** Takes this item into its jaws; empty lets go of the item it holds, in its jaws or its crop (if it holds one). */
    public void setCarriedSeed(ItemStack seed) {
        if (seed.isEmpty()) {
            letGoOf(FrameworkLoads.ITEM, FrameworkLoads.CROP);
        } else {
            setLoad(CarriedLoad.of(FrameworkLoads.ITEM, seed));
        }
    }

    /**
     * The nurse ate this piece of nurse food to pass it on mouth to mouth: it counts as carried (the same jobs follow it
     * through), but it is in the crop, so nothing shows in the jaws.
     */
    public void swallowToPassOn(ItemStack food) {
        if (food.isEmpty()) {
            letGoOf(FrameworkLoads.ITEM, FrameworkLoads.CROP);
        } else {
            setLoad(CarriedLoad.of(FrameworkLoads.CROP, food));
        }
    }

    /** Whether what it carries is in its crop (to pass on mouth to mouth), not in its jaws. */
    public boolean isFoodInCrop() {
        return isCarrying(FrameworkLoads.CROP);
    }

    /**
     * Where its head is (its mouth, for mouth-to-mouth feeding): half its body length in front of its middle. A swollen
     * termite queen's head is well in front of her middle.
     */
    public net.minecraft.world.phys.Vec3 headPoint() {
        net.minecraft.world.phys.Vec3 forward = net.minecraft.world.phys.Vec3.directionFromRotation(0.0F, yBodyRot);
        return position().add(forward.scale(getBbWidth() * 0.5));
    }

    /** Whether this ant holds an egg in its mandibles (a worker bringing it to the nursery). */
    public boolean isCarryingEgg() {
        return isCarrying(FrameworkLoads.EGG);
    }

    /** Takes an egg into its jaws; false lets go of the egg it holds (if it holds one). */
    public void setCarryingEgg(boolean carrying) {
        if (carrying) {
            setLoad(CarriedLoad.of(FrameworkLoads.EGG));
        } else {
            letGoOf(FrameworkLoads.EGG);
        }
    }

    /** Whether this ant holds a dead nestmate in its mandibles (a worker bringing it to the refuse chamber). */
    public boolean isCarryingCorpse() {
        return isCarrying(FrameworkLoads.CORPSE);
    }

    /** Takes a dead nestmate into its jaws; false lets go of the one it holds (if it holds one). */
    public void setCarryingCorpse(boolean carrying) {
        if (carrying) {
            setLoad(CarriedLoad.of(FrameworkLoads.CORPSE));
        } else {
            letGoOf(FrameworkLoads.CORPSE);
        }
    }

    /**
     * Whether the mandibles are full (any load: a soil pellet, a seed, bread, food in the crop, an egg, a dead ant, a
     * species' own), so the ant can't pick up anything else.
     */
    public boolean hasFullMandibles() {
        return !getLoad().isEmpty();
    }

    /** Whether this caste leaves a body when it dies (workers and soldiers; not the queen and king, whose colony ends with them). */
    protected boolean leavesBody() {
        return false;
    }

    /**
     * A dead worker or soldier leaves its body where it died (once the death animation is over, so also after
     * {@code /kill}), for its nestmates to deal with.
     */
    @Override
    public void remove(net.minecraft.world.entity.Entity.RemovalReason reason) {
        if (reason == net.minecraft.world.entity.Entity.RemovalReason.KILLED && leavesBody() && level() instanceof ServerLevel serverLevel) {
            Colony colony = getColonyId() == null ? null : ColonyManager.get(serverLevel).getColony(getColonyId());
            if (colony != null) {
                colony.refuse().spawnCorpse(serverLevel, getX(), getY(), getZ());
            } else {
                // One that belongs to no colony (put down with a spawn egg far from a queen) still leaves a body; with
                // no nestmates to deal with it, it crumbles to dust after a while.
                AntCorpseEntity corpse = new AntCorpseEntity(bodyType(), serverLevel);
                corpse.moveTo(getX(), getY(), getZ(), getRandom().nextFloat() * 360.0F, 0.0F);
                serverLevel.addFreshEntity(corpse);
            }
        }
        super.remove(reason);
    }

    /**
     * The caste this insect is counted under in its colony, when it is one the colony may turn into numbers inside the
     * nest and back (workers and soldiers, see {@code colony.Population}); null for the queen and king, who are always real.
     */
    @Nullable
    public String nestCaste() {
        return null;
    }

    /**
     * It comes out of its colony's numbers as a real mob (it is counted already, so the headcount stays): it belongs to
     * the colony at once, at this age ({@link #getGrownUpAt}), fed (it ate inside).
     */
    public void comeOutOfNest(Colony colony, long grownUpAt) {
        setColonyId(colony.getId());
        setGrownUpAt(grownUpAt);
    }

    /**
     * The game time of its last meal, for the colony's numbers when it goes into them ({@code Colony.NOT_SET}: it does
     * not eat, or has not started its clock yet). Overridden by the insects that eat.
     */
    public long getLastMeal() {
        return com.antcolonies.colony.Colony.NOT_SET;
    }

    /** Coming out of the numbers: when it last ate inside (only for the insects that eat). */
    public void setLastMeal(long gameTime) {
    }

    /**
     * Review R6-21: before it is written into its colony's numbers, a meal under way in its jaws is eaten (its eat goal's
     * own end), so the fold never takes the meal for food it carries.
     */
    public void eatUpItsMeal() {
        for (net.minecraft.world.entity.ai.goal.WrappedGoal goal : goalSelector.getAvailableGoals()) {
            if (goal.isRunning() && goal.getGoal() instanceof com.antcolonies.entity.goal.EatGoal eat) {
                eat.eatUp();
            }
        }
    }

    /** Whether it may go back into its colony's numbers now: not while it holds anything or is after an enemy. */
    public boolean mayGoIntoNest() {
        return isAlive() && !hasFullMandibles() && getTarget() == null && !isPassenger() && !clamp.isOn() && clampingOn == null
                && !staysABody();
    }

    /**
     * Review R3-38: whether its body carries a state the colony's numbers cannot hold, one that passes: venom at work, a
     * foe's jaws on it, an open wound (it closes or kills). Such an insect stays a real mob: going into the numbers, near
     * a player or when the colony goes away, it came out again whole, so wound care and a sting were undone by walking
     * off. Lost legs are for life, so they go into the numbers with it and come out with it (the numbers keep them,
     * {@code Population}'s legs inside; keeping every such ant a mob for ever would fill the real-mob cap).
     */
    public boolean staysABody() {
        return isDowned() || pinnedBy != null || wounds.isOpen() || level().getGameTime() < bodyUntil;
    }

    /** Game time until which it stays a real mob whatever its colony's crew says ({@link #stayABodyUntil}). Not saved. */
    private long bodyUntil = Long.MIN_VALUE;

    /**
     * It stays a real mob until then (game time): a member its colony brought out of the numbers where hunters are at
     * its galleries (BUGS 202: the termites feeding under the mud at a raid's spot). Without this the colony's crew
     * count, already full, took it back into the numbers a second later, out of the raiders' jaws.
     */
    public void stayABodyUntil(long until) {
        bodyUntil = Math.max(bodyUntil, until);
    }

    /** The kind of body this insect leaves: its species' dead ({@link com.antcolonies.species.SpeciesBodies}). */
    protected net.minecraft.world.entity.EntityType<AntCorpseEntity> bodyType() {
        return com.antcolonies.species.SpeciesBodies.of(species()).corpse().get();
    }

    /**
     * A dying ant lets go of what it holds, so another can pick it up, as its row says ({@link LoadKind}): an egg or a
     * dead ant falls where it died, a piece of nurse food (bread, a fungus nodule) is put down as a heap if there is a
     * floor, a seed or a piece of forage drops as an item. Food in the crop dies with it, a soil pellet is just lost.
     */
    protected void dropLoadOnDeath(ServerLevel level, Colony colony) {
        CarriedLoad load = getLoad();
        if (!load.isEmpty()) {
            load.kind().drop(level, colony, this, load);
            entityData.set(DATA_LOAD, CarriedLoad.NONE);
        }
    }

    /** How long (in seconds) an ant must have nothing to do before it helps with work that is not its role's. */
    public static final int IDLE_SECONDS = 5;

    /** Nothing to do for a few seconds: time to help with other work. */
    public boolean isIdle() {
        return idleSeconds >= IDLE_SECONDS;
    }

    /**
     * Whether a goal that looks for work looks now. Goals look only one time in {@code oneIn}, so the ants don't all
     * think on the same tick; but in its last {@link #LAST_LOOK_SECONDS} before it counts as idle, an ant looks every
     * time. Otherwise a builder with blocks still to dig could miss its work by chance for 5 seconds (about 1 pause in
     * 13), count as idle and go out on a forager's search of up to 5 minutes, leaving the nest undug (found by the hill
     * test on a step, 2026-10-16, see docs/BUGS.md 31).
     */
    public boolean looksForWork(int oneIn) {
        return idleSeconds >= IDLE_SECONDS - LAST_LOOK_SECONDS && idleSeconds < IDLE_SECONDS || getRandom().nextInt(oneIn) == 0;
    }

    /** How long (in seconds) before it counts as idle an ant looks for its own work at every chance (see {@link #looksForWork}). */
    private static final int LAST_LOOK_SECONDS = 2;

    /**
     * This insect joins no colony on its own (one a game test walks around by hand). The insects that join the nearest
     * colony of their species by themselves (workers, soldiers) say how; the others never join one by themselves.
     */
    public void keepOutOfColonies() {
    }

    /** Whether this insect is a worker that gets a role from its colony (builder, forager, nurse). Queens and kings don't. */
    protected boolean hasColonyRole() {
        return false;
    }

    /** Whether this insect is one of the colony's workers (one that gets a role: not a queen, king or soldier). */
    public final boolean isColonyWorker() {
        return hasColonyRole();
    }

    /**
     * Whether this ant takes up work of this role now: its own role's work always, the others' only when it is idle.
     * Everything goes for insects without roles, and for a worker without a colony.
     */
    public boolean mayDo(ColonyRole role) {
        return !hasColonyRole() || isIdle() || getColonyId() == null || hasRole(role) || !(level() instanceof ServerLevel serverLevel)
                || ColonyManager.get(serverLevel).getColony(getColonyId()) == null;
    }

    /** The game time this worker grew up, or {@link #AGE_NOT_SET}. */
    public long getGrownUpAt() {
        return grownUpAt;
    }

    /** Sets when this worker grew up: now for one just out of the brood, earlier for one given an age by its colony. */
    public void setGrownUpAt(long gameTime) {
        grownUpAt = gameTime;
        updateYouth();
    }

    /** How long ago (in ticks) this worker grew up, or 0 if not known yet. */
    public long getAgeTicks() {
        return grownUpAt == AGE_NOT_SET ? 0 : Math.max(0, level().getGameTime() - grownUpAt);
    }

    /** How pale the body is drawn: 1 just grown up, fading to 0 by the end of its time as a nurse. */
    public float getYouth() {
        return entityData.get(DATA_YOUTH) / 100.0F;
    }

    private void updateYouth() {
        if (level().isClientSide || !hasColonyRole() || grownUpAt == AGE_NOT_SET || getColonyId() == null
                || !(level() instanceof ServerLevel serverLevel)) {
            return;
        }
        Colony colony = ColonyManager.get(serverLevel).getColony(getColonyId());
        if (colony == null) {
            return;
        }
        int nurseUntil = Math.max(1, colony.profile().worker().nurseUntilTicks());
        float youth = 1.0F - (float) getAgeTicks() / nurseUntil;
        entityData.set(DATA_YOUTH, (byte) Math.round(Math.max(0.0F, Math.min(1.0F, youth)) * 100.0F));
        // Old age: a worker lives the profile's lifespan (a little more or less for each), then dies and leaves its body.
        // In a living colony the queen's eggs replace it; in a queenless one nobody does, so the colony dwindles.
        long lifespan = colony.profile().worker().lifespanFor((getUUID().getLeastSignificantBits() >>> 11) * 0x1.0p-53);
        if (lifespan > 0 && getAgeTicks() >= lifespan && isAlive()) {
            kill();
        }
    }

    /** Whether this ant's own role is {@code role}. */
    public boolean hasRole(ColonyRole role) {
        if (!hasColonyRole() || getColonyId() == null || !(level() instanceof ServerLevel serverLevel)) {
            return false;
        }
        Colony colony = ColonyManager.get(serverLevel).getColony(getColonyId());
        return colony != null && colony.roleOf(serverLevel, this) == role;
    }

    /**
     * Hurt by something that is not of its own colony (a player, an ant of another colony): the
     * colony's alarm goes up (level 2 at the attacker; only species that raise one, see {@code colony.Alarm}).
     */
    @Override
    public boolean hurt(DamageSource source, float amount) {
        if ((clampingOn != null || getVehicle() instanceof AbstractAntEntity) && (source.is(net.minecraft.world.damagesource.DamageTypes.IN_WALL)
                || source.is(net.minecraft.tags.DamageTypeTags.IS_FALL))) {
            // Dragged along on a leg, past walls (M8 step 2c); or a hurt nestmate held in a carrier's jaws, its body
            // where the jaws put it (BUGS 503: one carried down the nest's shaft stuck out into its wall and suffocated).
            return false;
        }
        boolean hurt = super.hurt(source, amount);
        if (hurt && level() instanceof ServerLevel serverLevel && source.getEntity() instanceof net.minecraft.world.entity.LivingEntity attacker
                && !(attacker instanceof AbstractAntEntity insect && getColonyId() != null && getColonyId().equals(insect.getColonyId()))) {
            Colony colony = getColony();
            if (colony != null) {
                // The colony news (colony parts step 4): the alarm, a patroller turning back, the danger memory and a
                // forager hurt near its spot each hear it, if the colony has them (their rows in ColonyParts).
                colony.news().tell(serverLevel, ColonyNews.MEMBER_HURT, new ColonyNews.MemberHurt(this, blockPosition(), attacker, isDeadOrDying()));
            }
        }
        return hurt;
    }

    /**
     * Once a second: a member out on the surface (under the open sky, outside the nest) that sees a hostile mob close by
     * (a monster, or any mob hunting insects) tells the danger memory (brain step 4g).
     */
    private void lookForHostiles(ServerLevel level) {
        Colony colony = getColonyId() == null ? null : getColony();
        if (colony == null || colony.danger().numbers() == null || !level.canSeeSky(blockPosition())
                || colony.nest().isInside(level, blockPosition())) {
            return;
        }
        double within = colony.danger().numbers().seenWithin();
        for (Mob mob : level.getEntitiesOfClass(Mob.class, getBoundingBox().inflate(within),
                mob -> mob.isAlive() && !(mob instanceof AbstractAntEntity)
                        && (mob instanceof net.minecraft.world.entity.monster.Enemy || mob.getTarget() instanceof AbstractAntEntity))) {
            colony.danger().seen(level, blockPosition(), mob.getUUID(), mob.getType().toShortString());
        }
    }

    /**
     * Once a second (brain step 4g, step 5): a member out on the surface that comes within {@code colony.neighbours.within}
     * blocks of an insect of another colony of its species, or stands on such a colony's trunk trail, tells its colony of
     * the meeting ({@code colony.Neighbours}; real harvester ant foragers meeting a neighbour's). Not danger: nobody is hurt.
     */
    private void lookForNeighbours(ServerLevel level) {
        Colony colony = getColonyId() == null ? null : getColony();
        if (colony == null || colony.neighbours().numbers() == null || !level.canSeeSky(blockPosition())
                || colony.nest().isInside(level, blockPosition())) {
            return;
        }
        double within = colony.neighbours().numbers().within();
        for (AbstractAntEntity other : level.getEntitiesOfClass(AbstractAntEntity.class, getBoundingBox().inflate(within),
                other -> other.isAlive() && other.getColonyId() != null && !other.getColonyId().equals(getColonyId())
                        && other.distanceTo(this) <= within)) {
            Colony theirs = other.getColony();
            if (theirs != null && theirs.getSpecies().equals(colony.getSpecies()) && colony.neighbours().canMeet(theirs)) {
                colony.news().tell(level, ColonyNews.NEIGHBOUR_MET, new ColonyNews.NeighbourMet(blockPosition(), theirs.getId(), other.getUUID()));
            }
        }
    }

    /** The legs: plans routes (walk, climb, drop) and walks them. Goals only say where to go. */
    public AntNavigator getNavigator() {
        return navigator;
    }

    /** The colony this insect belongs to, if it has one and it still exists (server only). */
    @Nullable
    public Colony getColony() {
        return getColonyId() != null && level() instanceof ServerLevel serverLevel ? ColonyManager.get(serverLevel).getColony(getColonyId()) : null;
    }

    /** The species this insect is (for its profile while it has no colony). */
    public abstract ResourceLocation species();

    /** Server: this insect's species profile (its colony's, or its species' own while it has none). */
    public SpeciesProfile profile() {
        Colony colony = getColony();
        return colony != null ? colony.profile() : SpeciesProfiles.get(species());
    }

    // --- fighting (M8 step 2, the shared fight system: com.antcolonies.fight) --------------------------------------

    /** {@link #paralysedAt} while it is not paralysed. */
    private static final long NOT_PARALYSED = Long.MIN_VALUE;
    /** How many hunter's stings it has taken (saved): it falls paralysed at its body's {@code stings_to_fall}. */
    private int stingsTaken;
    /** When it fell paralysed (game time; saved), or {@link #NOT_PARALYSED}. */
    private long paralysedAt = NOT_PARALYSED;
    /** Whether its body's health and damage from the species file are set (on its first server tick). */
    private boolean fightNumbersSet;
    /** Whether it came from a save (it keeps the health it had; a new one starts at full health). */
    private boolean loadedFromSave;
    /** Ticks the attack clip still plays (server). */
    private int strikeTicks;
    /** The blow under way (server, not saved): how it attacks, at whom, and how many ticks since it began. */
    @Nullable
    private Attack attack;
    @Nullable
    private LivingEntity attackTarget;
    private int attackTick;
    /** Whether the jaws of the blow under way have closed on its target (it is held). */
    private boolean gripping;
    /** The insect holding this one in its jaws (server, not saved), or null. */
    @Nullable
    private AbstractAntEntity pinnedBy;
    /** {@link #venomAt} while no venom is working in it. */
    private static final long NO_VENOM = Long.MIN_VALUE;
    /**
     * When the dose that fells it went in (game time; saved), or {@link #NO_VENOM}: it staggers, slowed, for its body's
     * {@code venom_ticks}, then flips onto its back paralysed (M8 fight polish, round A).
     */
    private long venomAt = NO_VENOM;
    /** The slowing of a body with the venom working in it (staggering). */
    private static final ResourceLocation STAGGER = ResourceLocation.fromNamespaceAndPath("colonyframework", "venom_stagger");
    /** The slowing of an insect with legs bitten off (M8 step 2d, {@link LostLegs#slowing}). */
    private static final ResourceLocation LIMP = ResourceLocation.fromNamespaceAndPath("colonyframework", "lost_legs");
    /** The game time its last leg was bitten off (server; saved); none while it has all six. */
    private long lostLegAt = Long.MIN_VALUE;
    /**
     * Until when (game time) it stays in after fleeing from a hunter (M8 fight polish, round B; not saved: after a
     * reload the danger is over).
     */
    private long hideUntil = Long.MIN_VALUE;
    /** Where it was sent to fight (the skirmish command; step 4's raids later), and until when; not saved. */
    @Nullable
    private BlockPos fightSpot;
    private long fightUntil;
    private double fightReach = com.antcolonies.entity.goal.FightGoal.SPOT_REACH;
    /** The foe its fight goal is after now, null for none (BUGS 483: its nestmates count who is after whom); not saved. */
    @Nullable
    private UUID huntedFoe;
    /**
     * Who gave the fight order (the raid code review, finding 4): a colony part or a group job, or null for anyone (the
     * skirmish command, the tests). Only its giver ends an order with {@link #endFightOrder(Object)}, so one part
     * calling its fighters off never clears an order another gave.
     */
    @Nullable
    private Object fightOrderBy;
    /** Until when (game time) it may not sting a player again (M8 step 2e: at most once every {@code defence.sting.every_ticks}). */
    private long nextPlayerSting;

    /**
     * One way of attacking: the clip it plays and for how many ticks (the whole clip, played to its end), and the
     * moments in it (ticks from its start) the jaws close on the foe ({@code gripAt}, from then the foe is held), the
     * blow lands ({@code hitAt}: the sting goes in, the bite closes) and the jaws let go ({@code letGoAt}). A blow with
     * no moments of its own lands at once.
     */
    public record Attack(String clip, int ticks, int gripAt, int hitAt, int letGoAt) {
        public Attack(String clip, int ticks) {
            this(clip, ticks, 0, 0, 0);
        }
    }

    /**
     * The name of its body in its species file's {@code fight.bodies} ({@link FightNumbers}): its nest caste unless a
     * species says otherwise (the termite king and queen, the Matabele's major and minor), null for none.
     */
    @Nullable
    public String fightBody() {
        return nestCaste();
    }

    /** Its body's fight numbers from its species file, if any. */
    public java.util.Optional<FightNumbers.Body> fightNumbers() {
        String body = fightBody();
        return body == null ? java.util.Optional.empty() : FightNumbers.of(profile()).flatMap(numbers -> numbers.body(body));
    }

    /** Once, on its first server tick: its health and damage from its species file (a new one at full health). */
    private void setFightNumbers() {
        fightNumbersSet = true;
        fightNumbers().ifPresent(body -> {
            AttributeInstance health = getAttribute(Attributes.MAX_HEALTH);
            AttributeInstance damage = getAttribute(Attributes.ATTACK_DAMAGE);
            if (health != null) {
                health.setBaseValue(body.health());
            }
            if (damage != null) {
                damage.setBaseValue(body.damage());
            }
            if (!loadedFromSave || getHealth() > getMaxHealth()) {
                setHealth(getMaxHealth());
            }
        });
    }

    /** Each server tick: the fight numbers once, the attack clip running out, and a paralysed insect dying in time. */
    private void tickFight() {
        if (!fightNumbersSet) {
            setFightNumbers();
        }
        if (strikeTicks > 0 && --strikeTicks == 0) {
            entityData.set(DATA_STRIKE, "");
        }
        if (attack != null) {
            tickAttack();
        }
        if (pinnedBy != null && (!pinnedBy.isAlive() || pinnedBy.attackTarget != this || !pinnedBy.gripping)) {
            pinnedBy = null; // let go (the clip's end, or the holder died or lost its grip)
        }
        if (tickCount % 20 == 0 && lostLegs() != 0) {
            updateLimp();
        }
        if (level() instanceof ServerLevel level) {
            clamp.tick(level);
            tickClamping(level);
            wounds.tick(level);
            tickRescue(level);
        }
        if (venomAt != NO_VENOM && paralysedAt == NOT_PARALYSED
                && level().getGameTime() - venomAt >= fightNumbers().map(FightNumbers.Body::venomTicks).orElse(0)) {
            fallParalysed();
        }
        if (paralysedAt != NOT_PARALYSED && tickCount % 20 == 0 && isAlive()) {
            int lasts = FightNumbers.of(profile()).map(FightNumbers::paralysedTicks).orElse(FightNumbers.DEFAULT_PARALYSED_TICKS);
            if (level().getGameTime() - paralysedAt >= lasts) {
                kill(); // nobody took it: it dies where it lies
            }
        }
    }

    /** The goals it is running now, by class name (for test failure messages and debug lines). */
    public String runningGoals() {
        return goalSelector.getAvailableGoals().stream().filter(net.minecraft.world.entity.ai.goal.WrappedGoal::isRunning)
                .map(goal -> goal.getGoal().getClass().getSimpleName()).toList().toString();
    }

    /** Whether it is running a goal of this kind now (group jobs ask, to tell an insect held for a reason from a stuck one). */
    public boolean runsGoal(Class<?> kind) {
        return goalSelector.getAvailableGoals().stream().anyMatch(goal -> goal.isRunning() && kind.isInstance(goal.getGoal()));
    }

    /** Whether it lies paralysed by a hunter's sting (synced: true on the client too). */
    public boolean isParalysed() {
        return level().isClientSide ? (entityData.get(DATA_POSE_FLAGS) & PARALYSED) != 0 : paralysedAt != NOT_PARALYSED;
    }

    /** Server: how long (ticks) it has lain paralysed (0 when it is not; the raid test bench's prey-ends rule). */
    public long paralysedForTicks() {
        return paralysedAt == NOT_PARALYSED ? 0 : level().getGameTime() - paralysedAt;
    }

    /** Server: how long its paralysis lasts before it dies where it lies, if nobody takes it (ticks). */
    public int paralysisLasts() {
        return FightNumbers.of(profile()).map(FightNumbers::paralysedTicks).orElse(FightNumbers.DEFAULT_PARALYSED_TICKS);
    }

    /** Server: whether the dose that fells it is in and working (it staggers, not yet down). */
    public boolean isEnvenomed() {
        return venomAt != NO_VENOM && paralysedAt == NOT_PARALYSED;
    }

    /** Server: whether it is out of the fight: felled by venom (staggering or already lying paralysed). */
    public boolean isDowned() {
        return venomAt != NO_VENOM || paralysedAt != NOT_PARALYSED;
    }

    /** Server: whether another insect takes it along just now (two carry one load): it is where that one is, so the legs neither make room for it nor move it. */
    public boolean isTakenAlong() {
        return false;
    }

    /** Server: whether another insect holds it in its jaws now (the blow under way, M8 fight polish, round A). */
    public boolean isPinned() {
        return pinnedBy != null;
    }

    /**
     * Server: whether its legs must keep it where it is now (felled, held in jaws, in a blow, riding): personal space
     * never shuffles it aside, the others give way round it (real sizes, step 3, {@code nav/Crowd}).
     */
    public boolean holdsStill() {
        return isDowned() || pinnedBy != null || attack != null || isPassenger();
    }

    /** The legs bitten off, six bits in {@link LostLegs#LEGS}' order (0: all six; synced). */
    public int lostLegs() {
        return entityData.get(DATA_LOST_LEGS) & 0x3F;
    }

    /** Whether so many legs are gone that it fights no more and limps home ({@link LostLegs#CRIPPLED}). */
    public boolean isCrippled() {
        return LostLegs.count(lostLegs()) >= LostLegs.CRIPPLED;
    }

    /**
     * Whether it fights no more and goes home: crippled (3 or more legs gone, M8 step 2d), with a living foe clamped on
     * a leg (M8 step 2c: real Matabele with a termite clinging crawl and cannot keep up) or badly wounded (M8 step 3S,
     * {@link #badlyWounded}).
     */
    public boolean fightsNoMore() {
        return isCrippled() || clamp.isLiving() || badlyWounded();
    }

    /** Review R6-7: what a nestmate may be called away to ({@link #mayBeCalledAway}). */
    public enum Call {
        /** A colony errand out of the nest: a raid, a scouting trip. */
        ERRAND,
        /** Helping a nestmate: a rescue, wound care, a clamped head bitten off. */
        HELP,
        /** The nest's defence (it gives its own fight orders and renews them, and a dead head on a leg fights on, BUGS 173). */
        DEFENCE
    }

    /**
     * Review R6-7: whether it is fit and free to be called away now, the one judge every taker asks (the raid, the
     * scouts, the rescue, the two care goals, the nest's defence; before, each had its own rule, and a new state such as
     * the wound or the carried ant was added to some and not to others). Never: dead, felled, carried or carrying
     * (anything in its jaws, a hurt nestmate too), its jaws locked on a foe, out of the fight ({@link #fightsNoMore}),
     * or a wound still open (the design's "the hurt rest until the wound closes"; for the defence too, the user's call
     * 2026-11-28 on R6-6: real Megaponera with a leg gone do fight again, once the wound has closed). For an errand or to
     * help, also no fight order (whoever gave it) and no dead head on a leg (it waits in the nest to have it bitten off).
     * Each taker adds only whom it wants (a worker, a major).
     */
    public boolean mayBeCalledAway(Call call) {
        if (!isAlive() || isDowned() || isPassenger() || isVehicle() || hasFullMandibles() || clampingOn != null
                || fightsNoMore() || wounds.isOpen()) {
            return false;
        }
        return call == Call.DEFENCE || getFightSpot() == null && !clamp.isOn();
    }

    /**
     * Whether it runs a goal it was given at this number of its goal table now (review R6-8: "busy with a chore" asks
     * the table's chore number, not a hand-kept list of goal classes that forgot the care and the rescue).
     */
    public boolean runsGoalAt(int priority) {
        return goalSelector.getAvailableGoals().stream().anyMatch(goal -> goal.isRunning() && goal.getPriority() == priority);
    }

    /**
     * M8 step 3S (the user, 2026-11-05: "just retreat when badly wounded"): whether it is hurt so badly it leaves the
     * fight and goes home. A species says when (none by default).
     */
    public boolean badlyWounded() {
        return false;
    }

    // --- M8 step 2c, clamping (Clamp) ---

    /** What is clamped on to its legs (server; nothing: {@link Clamp#isOn} false). */
    private final Clamp clamp = new Clamp(this);
    /** The insect it is clamped on to (server), and its id (saved, found again after a reload). */
    @Nullable
    private AbstractAntEntity clampingOn;
    @Nullable
    private UUID clampingOnId;
    private int clampingMissing;
    /** Tests only: the chance its landed blows clamp on (below 0: its body's {@code clamp}). */
    private double clampForTests = -1.0;

    /** What is clamped on to its legs (server). */
    public Clamp clamp() {
        return clamp;
    }

    /** The insect it is clamped on to now (server), or null. */
    @Nullable
    public AbstractAntEntity clampingOn() {
        return clampingOn;
    }

    /** Its jaws lock on to that insect's leg: it is dragged along beside it, holding still, out of the fight. */
    void startClamping(AbstractAntEntity victim) {
        clampingOn = victim;
        clampingOnId = victim.getUUID();
        clampingMissing = 0;
        noPhysics = true;
        setNoGravity(true);
        entityData.set(DATA_CLAMPING, true);
        navigator.stop();
        attack = null;
        attackTarget = null;
        gripping = false;
    }

    /** It lets go (or died on the leg): it walks and falls again. */
    void stopClamping() {
        clampingOn = null;
        clampingOnId = null;
        noPhysics = false;
        setNoGravity(false);
        entityData.set(DATA_CLAMPING, false);
    }

    /** Each server tick, for one clamped on: finds its insect again after a reload; lets go once it is gone. */
    private void tickClamping(ServerLevel level) {
        if (clampingOnId == null) {
            return;
        }
        if (clampingOn == null) {
            if (level.getEntity(clampingOnId) instanceof AbstractAntEntity victim && victim.isAlive()) {
                clampingOn = victim; // the insect finds it again by its own save (Clamp.tick)
            } else if (++clampingMissing > 100) {
                stopClamping();
            }
            return;
        }
        AbstractAntEntity holder = clampingOn.clamp().holder();
        if (!clampingOn.isAlive() || clampingOn.isRemoved() || !clampingOn.clamp().isLiving() || holder != null && holder != this) {
            stopClamping();
        }
    }

    /** The chance one of its landed blows clamps on to a foe's leg (its body's {@code clamp}, M8 step 2c). */
    public double clampChance() {
        return clampForTests >= 0.0 ? clampForTests : fightNumbers().map(FightNumbers.Body::clamp).orElse(0.0);
    }

    /** Tests only: its landed blows clamp on with this chance (below 0 for its body's). */
    public void setClampForTests(double chance) {
        clampForTests = chance;
    }

    /** Sets what the client draws of the clamp on its legs ({@link Clamp}). */
    void showClamp(int leg, boolean dead, String look, float size) {
        entityData.set(DATA_CLAMP, (byte) (leg < 0 ? 0 : (leg + 1) | (dead ? CLAMP_DEAD : 0)));
        entityData.set(DATA_CLAMP_LOOK, look);
        entityData.set(DATA_CLAMP_SIZE, size);
    }

    /** The leg a living foe is clamped on to (synced, for its clips), or -1 for none or a dead head. */
    public int clampedLegLiving() {
        int shown = entityData.get(DATA_CLAMP);
        return shown == 0 || (shown & CLAMP_DEAD) != 0 ? -1 : (shown & 7) - 1;
    }

    /** Whether it is clamped on to another insect's leg (synced, for its hold-on clip). */
    public boolean isClampingOn() {
        return entityData.get(DATA_CLAMPING);
    }

    /**
     * Whether its model has the clamping clips (M8 step 2c): {@code clamp_hold} for one that clamps on (a termite
     * soldier), {@code walk_clamped_<leg>} and {@code clamp_twist_l}/{@code _r} for one that is clamped (a Matabele).
     */
    protected boolean hasClampClips() {
        return false;
    }

    // --- M8 step 5, rescue and wound care (Wounds, RescueGoal, WoundCareGoal) ---

    /** Its open wound, if any (server). */
    private final Wounds wounds = new Wounds(this);
    /** Until when (game time) it stands calling for help, and until when a nestmate tends it (it holds still). */
    private long callingUntil;
    /** It calls for help by itself again no sooner than this (game time). */
    private long callAgainAt;
    private long tendedUntil;
    @Nullable
    private UUID tendedBy;
    /** BUGS 349: the kinds of care a nestmate gives it, each with its own carer, so the two go on side by side. */
    public enum CareJob { CLAMP, WOUND, RESCUE }

    /**
     * BUGS 349: for each kind of care ({@link CareJob}), the nestmate that has picked it (on its way or at work) and until
     * when (game time; renewed while it walks and works). One carer of a kind at a time: the carer used to be written
     * down only once it stood at the patient's side, so every free nestmate within reach set off for the same patient at
     * once (35 in the soak).
     */
    private final UUID[] careBy = new UUID[CareJob.values().length];
    private final long[] careUntil = new long[CareJob.values().length];
    /** BUGS 349: a claim to care for it lasts this long (ticks) unless renewed: a carer that stopped without a word frees it soon. */
    public static final int CARE_CLAIM_TICKS = 40;

    public Wounds wounds() {
        return wounds;
    }

    /**
     * Whether its animation file has the rescue clips ({@code carried}, {@code gland_dab}); without them it plays its
     * standing clip while carried and cleans a nestmate's wound with the cleaning clip.
     */
    protected boolean hasRescueClips() {
        return false;
    }

    /**
     * Whether it is hurt in a way its nestmates help with (M8 step 5): a living foe clamped on a leg, or legs gone (at
     * most its species' {@code call_legs_max}) with the wound still open. With more legs gone it calls no more (it flails;
     * real Megaponera with 5 legs gone do not call and are left, Frank et al. 2017). Never while felled or carried. A dead
     * head left locked on does not count (BUGS 173: step 2c's rule, confirmed in-game: it slows the ant a little and it
     * may fight on; nestmates bite it off in the nest, {@code ClampCareGoal}).
     */
    public boolean needsRescue() {
        FightNumbers.Rescue n = Wounds.numbers(this);
        if (n == null || !isAlive() || isDowned() || isPassenger()) {
            return false;
        }
        int gone = LostLegs.count(lostLegs());
        return clamp.isLiving() || gone > 0 && gone <= n.callLegsMax() && wounds.isOpen();
    }

    /** Whether a nestmate may carry it home: legs gone, at most its species' {@code carry_legs_max} (and it needs rescue). */
    public boolean isCarriable() {
        FightNumbers.Rescue n = Wounds.numbers(this);
        int gone = LostLegs.count(lostLegs());
        return n != null && needsRescue() && gone > 0 && gone <= n.carryLegsMax();
    }

    /** It stands calling for help until this game time (0: stops now). */
    public void callForHelp(long until) {
        if (until > callingUntil && !isCallingForHelp()) {
            squeak();
        }
        callingUntil = until;
    }

    /**
     * It calls for help by itself no sooner than this game time (BUGS 175: set down outside the nest after a carry that
     * failed, it is not picked up again and again). A new wound lifts it.
     */
    public void holdHelpCalls(long until) {
        callAgainAt = Math.max(callAgainAt, until);
    }

    /** Whether it stands calling for help now (its head's alarm smell; real hurt Megaponera release it, Frank et al. 2017). */
    public boolean isCallingForHelp() {
        return callingUntil > level().getGameTime() && needsRescue();
    }

    /** A nestmate tends it (pulls a clamp, licks or treats a wound) until this game time: it holds still. */
    public void tendedBy(UUID nestmate, long until) {
        tendedBy = nestmate;
        tendedUntil = until;
    }

    /** The nestmate tending it now, or null. */
    @Nullable
    public UUID tender() {
        return tendedBy != null && tendedUntil > level().getGameTime() ? tendedBy : null;
    }

    private boolean isTended() {
        return tender() != null;
    }

    /** A nestmate picks it for this kind of care, until this game time: false (and nothing changes) if another has it now. */
    public boolean claimCare(CareJob job, UUID nestmate, long until) {
        UUID taker = careTaker(job);
        if (taker != null && !taker.equals(nestmate)) {
            return false;
        }
        careBy[job.ordinal()] = nestmate;
        careUntil[job.ordinal()] = until;
        return true;
    }

    /** The nestmate that has picked it for this kind of care now, or null. */
    @Nullable
    public UUID careTaker(CareJob job) {
        UUID taker = careBy[job.ordinal()];
        return taker != null && careUntil[job.ordinal()] > level().getGameTime() ? taker : null;
    }

    /** That nestmate is done with this kind of care, or gives up: another may come at once. */
    public void releaseCare(CareJob job, UUID nestmate) {
        if (nestmate.equals(careBy[job.ordinal()])) {
            careBy[job.ordinal()] = null;
        }
    }

    /**
     * BUGS 349: whether it has come to rest where a nestmate may work on it (take a clamp off, lick a wound): its legs
     * have stopped and it stands in one of its nest's rooms. Never on its way in: every insect coming home walks down
     * the shaft and along the tunnel, and one held still there stood in the way with a route it could not walk (the
     * watch's not-stuck alarm) for the whole of the care.
     */
    public boolean restsForCare(Level level, Colony colony) {
        return !isPassenger() && getNavigator().isDone() && colony.nest().getAllRoomCells(level).contains(blockPosition());
    }

    /** The hurt nestmate it carries home, or null. */
    @Nullable
    public AbstractAntEntity carriedNestmate() {
        return getFirstPassenger() instanceof AbstractAntEntity hurt ? hurt : null;
    }

    /**
     * A carrier takes up a hurt nestmate only if it is at least this share of the nestmate's width (the design's
     * "minors carry minors, majors anyone"; 0.8 the user-era pick, kept: as far as known the papers do not say how a
     * rescuer's size matches the hurt one's).
     */
    public static final double CARRIER_SIZE = 0.8;

    /**
     * Review R6-10: whether it is big enough to carry this hurt nestmate home. The one rule for every carrier: before,
     * only the raid column asked it, so at the doorstep a 7.5 mm minor took up an 18 mm major.
     */
    public boolean bigEnoughToCarry(AbstractAntEntity hurt) {
        return getBbWidth() >= hurt.getBbWidth() * CARRIER_SIZE;
    }

    /**
     * Takes a hurt nestmate in its jaws to carry it home (M8 step 5): the nestmate rides it, its legs folded. False if
     * it cannot (its jaws full, the nestmate not carriable, already carried, or too big for it: {@link #bigEnoughToCarry}).
     */
    public boolean pickUpHurt(AbstractAntEntity hurt) {
        if (hasFullMandibles() || isPassenger() || isVehicle() || hurt == this || !hurt.isCarriable() || !bigEnoughToCarry(hurt)) {
            return false;
        }
        hurt.getNavigator().stop();
        hurt.callingUntil = 0;
        if (!hurt.startRiding(this, true)) {
            return false;
        }
        setLoad(CarriedLoad.of(FrameworkLoads.HURT));
        return true;
    }

    /** Puts the hurt nestmate it carries down in front of it, on its floor. */
    public void setDownHurt() {
        AbstractAntEntity hurt = carriedNestmate();
        letGoOf(FrameworkLoads.HURT);
        if (hurt == null) {
            return;
        }
        hurt.stopRiding();
        float yaw = yBodyRot * Mth.DEG_TO_RAD;
        double ahead = getBbWidth() * 0.5;
        hurt.moveTo(getX() - Mth.sin(yaw) * ahead, getY(), getZ() + Mth.cos(yaw) * ahead, getYRot(), 0.0F);
        if (!level().noCollision(hurt)) {
            hurt.moveTo(getX(), getY(), getZ(), getYRot(), 0.0F); // no room ahead: under it
        }
        hurt.getNavigator().stop();
    }

    /** Ants never steer the ant they ride (a carried nestmate is a load). */
    @Override
    @Nullable
    public LivingEntity getControllingPassenger() {
        return null;
    }

    /**
     * A carried nestmate hangs in its jaws, under its head and forebody, facing the way it goes (Frank et al. 2017's
     * pictures: the hurt ant held beneath the rescuer; where exactly is my pick).
     */
    @Override
    protected void positionRider(net.minecraft.world.entity.Entity passenger, net.minecraft.world.entity.Entity.MoveFunction move) {
        if (!(passenger instanceof AbstractAntEntity hurt)) {
            super.positionRider(passenger, move);
            return;
        }
        float yaw = yBodyRot * Mth.DEG_TO_RAD;
        double ahead = getBbWidth() * 0.4;
        move.accept(passenger, getX() - Mth.sin(yaw) * ahead, getY() + getBbHeight() * 0.1, getZ() + Mth.cos(yaw) * ahead);
        hurt.setYRot(getYRot());
        hurt.setYBodyRot(yBodyRot);
        hurt.setYHeadRot(yBodyRot);
    }

    /** Once a tick (server): the carried load and the rider kept in step, and the help call's squeak. */
    private void tickRescue(ServerLevel level) {
        if (isCarrying(FrameworkLoads.HURT) && carriedNestmate() == null) {
            letGoOf(FrameworkLoads.HURT); // it fell off (a reload, a hurt that died): nothing to carry
        }
        if (getVehicle() instanceof AbstractAntEntity carrier && (!carrier.isCarrying(FrameworkLoads.HURT) || !isAlive())) {
            stopRiding();
        }
        if (isCallingForHelp() && (tickCount + getId()) % 60 == 0) {
            squeak(); // and squeaks now and then (real Megaponera stridulate when in trouble)
        }
        if ((tickCount + getId()) % 100 == 0 && level.getGameTime() >= callAgainAt && !isCallingForHelp() && needsRescue()
                && answersHelpCalls() && helpWithin(level)) {
            callForHelp(level.getGameTime() + 200); // out of the nest with a nestmate near: it stops and calls 10 s
            callAgainAt = level.getGameTime() + 200 + 600; // (unanswered, it limps on 30 s before it calls again; my pick)
        }
    }

    /** Whether, out of its nest, a nestmate free to help is within its species' help reach. */
    private boolean helpWithin(ServerLevel level) {
        Colony colony = getColony();
        FightNumbers.Rescue n = Wounds.numbers(this);
        if (colony == null || n == null || colony.nest().isInside(level, blockPosition())) {
            return false;
        }
        return !level.getEntitiesOfClass(AbstractAntEntity.class, getBoundingBox().inflate(n.helpReach()),
                other -> other != this && colony.getId().equals(other.getColonyId())
                        && com.antcolonies.entity.goal.RescueGoal.mayHelp(other) && other.answersHelpCalls()).isEmpty();
    }

    /**
     * Whether it answers a hurt nestmate's call now (M8 step 5): a species says no while another job holds it (a
     * Matabele marching in a raid column; the column fetches its own hurt).
     */
    public boolean answersHelpCalls() {
        return true;
    }

    /** The leg a dead head is locked on to (synced, for drawing it), or -1 for none. */
    public int clampedHeadLeg() {
        int shown = entityData.get(DATA_CLAMP);
        return shown == 0 || (shown & CLAMP_DEAD) == 0 ? -1 : (shown & 7) - 1;
    }

    /** The look (a texture) of the head locked on its leg. */
    public String clampedHeadLook() {
        return entityData.get(DATA_CLAMP_LOOK);
    }

    /** How big (blocks) the head locked on its leg is. */
    public float clampedHeadSize() {
        return entityData.get(DATA_CLAMP_SIZE);
    }

    /** Whether its legs can be bitten off (its body's {@code loses_legs} in its species file; M8 step 2d). */
    public boolean canLoseLegs() {
        return fightNumbers().map(FightNumbers.Body::losesLegs).orElse(false);
    }

    /**
     * A leg bitten off (M8 step 2d), one of those left by the dice, from the knee down: the piece drops to the ground
     * ({@link LostLegEntity}, it lies there a while), and it walks slower at once, learning to walk without it over about
     * a day ({@link LostLegs#slowing}). With {@link LostLegs#CRIPPLED} gone it stops fighting and limps home.
     */
    public void loseLeg() {
        int lost = lostLegs();
        List<Integer> left = new java.util.ArrayList<>();
        for (int i = 0; i < LostLegs.LEGS.size(); i++) {
            if (!LostLegs.isGone(lost, i)) {
                left.add(i);
            }
        }
        if (!left.isEmpty()) {
            loseLeg(left.get(getRandom().nextInt(left.size())));
        }
    }

    /** This leg (its index in {@link LostLegs#LEGS}) bitten off, as {@link #loseLeg()}. */
    public void loseLeg(int leg) {
        int lost = lostLegs();
        if (LostLegs.isGone(lost, leg)) {
            return;
        }
        entityData.set(DATA_LOST_LEGS, (byte) (lost | 1 << leg));
        lostLegAt = level().getGameTime();
        updateLimp();
        clamp.legLost(leg); // a foe holding that leg comes off with it
        wounds.open(); // M8 step 5: the stump is an open wound
        callAgainAt = 0; // (BUGS 175: a new wound, a new call for help)
        if (level() instanceof ServerLevel level) {
            LostLegEntity.drop(level, this, leg);
        }
        if (isCrippled()) {
            endFightOrder(); // it fights no more: its usual work takes it home
        }
    }

    /** Its walking speed by the legs it has left and how long since it lost the last ({@link LostLegs#slowing}). */
    private void updateLimp() {
        AttributeInstance speed = getAttribute(Attributes.MOVEMENT_SPEED);
        if (speed == null) {
            return;
        }
        long since = lostLegAt == Long.MIN_VALUE ? LostLegs.RECOVERY_TICKS : level().getGameTime() - lostLegAt;
        double slowing = LostLegs.slowing(lostLegs(), since);
        AttributeModifier was = speed.getModifier(LIMP);
        if (was != null && Math.abs(was.amount() + slowing) < 1.0E-3) {
            return;
        }
        speed.removeModifier(LIMP);
        if (slowing > 0.0) {
            speed.addTransientModifier(new AttributeModifier(LIMP, -slowing, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
        }
    }

    /** How long (blocks) the bitten-off piece of leg is at its size: its box's width times 0.65 (the shin and foot). */
    public float lostLegLength() {
        return getBbWidth() * 0.65F;
    }

    /** Tests only: the chance its landed blows bite a leg off (below 0: its body's {@code leg_cut}). */
    private double legCutForTests = -1.0;

    /** Tests only: its landed blows bite a leg off with this chance (below 0 for its body's). */
    public void setLegCutForTests(double chance) {
        legCutForTests = chance;
    }

    /** Whether its head is a shield (its body's {@code head_shield}; see {@link Fights#shielded}). */
    public boolean headShield() {
        return fightNumbers().map(FightNumbers.Body::headShield).orElse(false);
    }

    /** The chance one of its landed blows bites a leg off a foe that can lose legs (its body's {@code leg_cut}). */
    public double legCut() {
        return legCutForTests >= 0.0 ? legCutForTests : fightNumbers().map(FightNumbers.Body::legCut).orElse(0.0);
    }

    /** When it lost its last leg (game time; {@code Long.MIN_VALUE} if none), kept with it in the numbers (review R3-38). */
    public long lostLegAt() {
        return lostLegAt;
    }

    /**
     * Review R3-38: it comes out of its colony's numbers with the legs it lost before it went in (six bits) and the time
     * the last went: no piece dropped, no new wound (it closed inside), its limp as long since then says.
     */
    public void comeOutWithLegsGone(int lost, long at) {
        entityData.set(DATA_LOST_LEGS, (byte) (lost & 0x3F));
        lostLegAt = lost == 0 ? Long.MIN_VALUE : at;
        updateLimp();
    }

    /** Tests: these legs gone (six bits), the last lost {@code ticksAgo} ticks ago; no piece dropped. */
    public void setLostLegsForTests(int lost, long ticksAgo) {
        entityData.set(DATA_LOST_LEGS, (byte) (lost & 0x3F));
        lostLegAt = lost == 0 ? Long.MIN_VALUE : level().getGameTime() - ticksAgo;
        updateLimp();
    }

    /**
     * A hunter's sting (see {@link Fights#strike}): one dose of venom; with its body's {@code stings_to_fall} doses (1 if
     * the file names none) the venom fells it: for its body's {@code venom_ticks} it staggers, slowed, still on its feet
     * (it cannot fight back), then it flips onto its back paralysed ({@link #fallParalysed}): it drops what it holds,
     * lets go of any wall and lies still, twitching, until it is taken or dies ({@code fight.paralysed_ticks}).
     */
    public void takeSting() {
        if (isDowned()) {
            return;
        }
        stingsTaken++;
        if (stingsTaken >= fightNumbers().map(FightNumbers.Body::stingsToFall).orElse(1)) {
            venomAt = level().getGameTime();
            if (fightNumbers().map(FightNumbers.Body::venomTicks).orElse(0) <= 0) {
                fallParalysed();
                return;
            }
            AttributeInstance speed = getAttribute(Attributes.MOVEMENT_SPEED);
            if (speed != null && !speed.hasModifier(STAGGER)) {
                speed.addTransientModifier(new AttributeModifier(STAGGER, -0.7, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
            }
        }
    }

    /** The venom has done its work: it falls paralysed (see {@link #takeSting}). */
    private void fallParalysed() {
        if (venomAt == NO_VENOM) {
            venomAt = level().getGameTime();
        }
        paralysedAt = level().getGameTime();
        AttributeInstance speed = getAttribute(Attributes.MOVEMENT_SPEED);
        if (speed != null) {
            speed.removeModifier(STAGGER);
        }
        navigator.stop();
        setLoad(CarriedLoad.NONE);
        asleep = false;
        setDeltaMovement(Vec3.ZERO);
    }

    /**
     * A hunter carries it off where it lay paralysed (M8 step 3c: the Matabele take stung termites home to eat): it leaves
     * its colony's headcount and the world. M8 step 3d: where each counted member stands for many real insects (the
     * profile's {@code colony.stands_for}), the one carried off was one of those many: only one time in so many does the
     * headcount lose it; else it goes back into the numbers inside (counted already) as it leaves the world.
     */
    public void carriedOff(ServerLevel level) {
        Colony colony = getColonyId() == null ? null : ColonyManager.get(level).getColony(getColonyId());
        String caste = nestCaste();
        if (colony != null && caste != null) {
            if (colony.population().takenCostsOne()) {
                colony.setCount(caste, Math.max(0, colony.getCount(caste) - 1));
            } else {
                colony.away().foldInNow(level, this);
            }
            ColonyManager.get(level).markChanged();
        }
        discard();
    }

    /** Tests: falls paralysed at once. */
    public void paralyseForTests() {
        fallParalysedNow();
    }

    /**
     * Falls paralysed at once, the venom already worked (an insect stung earlier, dropped from a hunter's jaws when the
     * hunter died, say); it dies of the venom as any stung insect does.
     */
    public void fallParalysedNow() {
        stingsTaken = Integer.MAX_VALUE - 1;
        takeSting();
        if (paralysedAt == NOT_PARALYSED) {
            fallParalysed();
        }
    }

    // A paralysed insect thinks and walks no more (its goals and its legs stop; it still falls); nor does one held in a
    // hunter's jaws.
    @Override
    protected boolean isImmobile() {
        return super.isImmobile() || isKnockedOff() || isParalysed() || getVehicle() instanceof AbstractAntEntity
                || !level().isClientSide && (pinnedBy != null || clampingOn != null || clamp.isHeldStill()
                || isCallingForHelp() || isTended());
    }

    /** How it attacks this foe (its clip), or null if it has no attack clip of its own. */
    @Nullable
    protected Attack attackFor(LivingEntity foe) {
        return null;
    }

    /**
     * Server: whether it may grab, sting or bite now (the user's rule, M8 fight polish, round A; shared by every
     * species): only standing on a floor, not on a wall, sideways or head down, not on a ceiling, not falling; and not
     * with venom working in it or held in another's jaws.
     */
    public boolean standsToFight() {
        return isAlive() && !isDowned() && pinnedBy == null && clampingOn == null && navigator.getSurface() == Direction.DOWN
                && !isClimbing() && onGround() && navigator.getTunnelPose() == null && !fightsNoMore(); // (nobody fights in a small tunnel)
    }

    /**
     * Real sizes, step 2 ({@code docs/plans/real-sizes.md}, audit 2): how far its jaws reach past its box, sideways: a
     * third of its body's length (my pick, the jaws' reach; it keeps today's share, 0.35 blocks on the old 0.94-block
     * major). A body with no length signed up (the red harvester ant, until its rework) keeps the old
     * {@link #FIXED_JAW_REACH}.
     */
    public double jawReach() {
        double length = bodyLength();
        return length > 0.0 ? length / 3.0 : FIXED_JAW_REACH;
    }

    /** The jaws' reach of a body with no length signed up (blocks past its box): the reach every insect had before real sizes. */
    public static final double FIXED_JAW_REACH = 0.35;

    /**
     * Real sizes, step 2: its body's length front to back in play (blocks, jaws included): its model's length times its
     * game scale (a Matabele's own length in it); 0 if its mod signed no length up
     * ({@link com.antcolonies.entity.body.BodySizes#signUp(net.minecraft.resources.ResourceLocation, float, float)}).
     */
    public double bodyLength() {
        return com.antcolonies.entity.body.BodySizes.modelLength(getType()) * getScale();
    }

    /** Whether its jaws and sting reach the foe (their boxes nearly touch; a little more downward, into a broken tunnel). */
    public boolean reachesInFight(LivingEntity target) {
        double reach = jawReach();
        return getBoundingBox().inflate(reach, 0.2, reach).expandTowards(0.0, -0.6, 0.0).intersects(target.getBoundingBox());
    }

    /**
     * Real sizes, step 2: whether its jaws touch the thing, sideways within {@link #jawReach} of its box, and up or down
     * within 0.2 (a soldier biting what touches it, a nurse at a body, picking a thing up).
     */
    public boolean touches(net.minecraft.world.entity.Entity thing) {
        double reach = jawReach();
        return getBoundingBox().inflate(reach, 0.2, reach).intersects(thing.getBoundingBox());
    }

    /** What {@link #closeIn} did this tick. */
    public enum CloseIn {
        /** It steps straight at the point. */
        STEPPING,
        /** Beside it, its walk over, but it can get no nearer (a step of comb, a wall's corner, a hole's edge, a second of trying). */
        NO_NEARER,
        /** Not beside it (farther than asked, a level up or down too far, or still walking a route): the mind walks it there. */
        FAR
    }

    /** {@link #closeIn}: blocks up or down the point may be (lower: down in a broken tunnel, it leans over the edge). */
    private static final double CLOSE_IN_UP = 0.5;
    private static final double CLOSE_IN_DOWN = 1.5;
    /** {@link #closeIn}: ticks without getting nearer before it counts as no nearer (as a walk's arriving gives up, a second). */
    private static final int CLOSE_IN_TICKS = 20;
    /** {@link #closeIn}: its pace for the last little bit (my pick: a careful step, slower than walking). */
    private static final double CLOSE_IN_PACE = 0.8;
    @Nullable
    private Vec3 closingOn;
    private double closingBest;
    private int closingTicks;
    private int closingAt = -2;

    /**
     * Real sizes, step 2: once its walk to a thing's cell is over, the last little bit straight at the point (within
     * {@code near} blocks of it sideways; its legs step, {@link AntNavigator#stepToward}). A walk ends anywhere within
     * 0.3 of a cell's middle, which reached a foe or a body when insects were big; at real sizes the jaws reach a third
     * of a body length, so the mind asks for this step and acts once {@link #touches} (or {@link #reachesInFight}) says
     * so. It tells how it went: {@link CloseIn#NO_NEARER} lets the mind fall back to the reach it had before real sizes,
     * so nothing is ever stuck for want of a few hundredths of a block. Asked on every tick of the goal that wants it (a gap
     * of more than two game ticks starts it afresh).
     */
    public CloseIn closeIn(Vec3 point, double near) {
        double dx = point.x - getX();
        double dz = point.z - getZ();
        double flat = Math.sqrt(dx * dx + dz * dz);
        double dy = point.y - getY();
        if (flat > near || dy > CLOSE_IN_UP || dy < -CLOSE_IN_DOWN || !navigator.isDone()) {
            closingOn = null;
            return CloseIn.FAR;
        }
        // (a goal asks on each of its ticks, every other game tick for most: a gap is more than that, and the clock
        // counts game ticks; review R3-32: with "a gap of a tick" the clock started afresh on every ask and never ran)
        if (closingOn == null || closingAt < tickCount - 2 || closingOn.distanceToSqr(point) > 0.5 * 0.5) {
            closingBest = flat;
            closingTicks = 0;
        } else if (flat < closingBest - 0.01) {
            closingBest = flat;
            closingTicks = 0;
        } else {
            closingTicks += tickCount - closingAt;
        }
        closingOn = point;
        closingAt = tickCount;
        if (closingTicks > CLOSE_IN_TICKS || !navigator.stepToward(point, CLOSE_IN_PACE)) {
            return CloseIn.NO_NEARER;
        }
        return CloseIn.STEPPING;
    }

    /**
     * Begins one blow at the foe by the shared rules (M8 fight polish, round A): its attack clip plays to its end; the
     * jaws close at the clip's {@code gripAt} (the foe, if an insect, is held still from then) and the blow lands at its
     * {@code hitAt} ({@link Fights#strike}); a foe pulled out of reach before then, or the striker knocked off its feet,
     * and the blow misses. A blow with no moments of its own lands at once. False if it may not strike now
     * ({@link #standsToFight}) or is in the middle of a blow; else true (the blow begun, or landed at once).
     */
    public boolean strike(LivingEntity foe) {
        if (attack != null || !standsToFight()) {
            return false;
        }
        if (foe instanceof net.minecraft.world.entity.player.Player) {
            long now = level().getGameTime();
            if (now < nextPlayerSting) {
                return false;
            }
            nextPlayerSting = now + com.antcolonies.fight.DefenceNumbers.of(profile()).map(numbers -> numbers.sting().everyTicks()).orElse(0);
        }
        Attack how = attackFor(foe);
        swing(net.minecraft.world.InteractionHand.MAIN_HAND);
        // Review R3-37: the grip holds an insect still till the blow lands; nothing else can be held (a player, an
        // animal), so a blow on it lands as the clip begins: a player who kept walking was out of reach long before the
        // clip's hit moment and was almost never stung.
        if (how == null || how.hitAt() <= 0 || !(foe instanceof AbstractAntEntity)) {
            if (how != null) {
                playAttack(how);
            }
            return Fights.strike(this, foe);
        }
        playAttack(how);
        attack = how;
        attackTarget = foe;
        attackTick = 0;
        gripping = false;
        return true;
    }

    /** The blow under way, one tick on: the grip, the moment it lands, the letting go, the clip's end. */
    private void tickAttack() {
        Attack how = attack;
        LivingEntity target = attackTarget;
        attackTick++;
        boolean holds = target != null && target.isAlive() && isAlive() && reachesInFight(target)
                && navigator.getSurface() == Direction.DOWN && !isClimbing() && pinnedBy == null;
        if (attackTick == how.gripAt() && !holds && target != null) {
            com.antcolonies.fight.FightDiary.note(this, "its jaws close on nothing: " + foeName(target) + " out of reach or it is off its feet");
        }
        if (attackTick == how.gripAt() && holds) {
            if (target instanceof AbstractAntEntity prey) {
                if (Fights.hunts(profile(), prey) && Fights.shielded(prey)) {
                    // (a prey holding its cell head out is never gripped: held still it would stop holding it)
                    com.antcolonies.fight.FightDiary.note(this, "its jaws slide off the head of " + foeName(target));
                } else if (prey.pinnedBy == null && !prey.isParalysed() && prey.dodges(this)) {
                    grabsMissed++;
                    com.antcolonies.fight.FightDiary.note(this, "grabs at " + foeName(target) + ": it twists away");
                } else if (prey.pinnedBy == null && !prey.isParalysed()) {
                    gripping = true;
                    prey.pinnedBy = this;
                    prey.navigator.stop();
                    prey.setDeltaMovement(Vec3.ZERO);
                    com.antcolonies.fight.FightDiary.note(this, "grips " + foeName(target));
                } else {
                    com.antcolonies.fight.FightDiary.note(this, "grabs at " + foeName(target) + ": already " + (prey.isParalysed() ? "stung" : "held by another"));
                }
            } else {
                gripping = true;
            }
        }
        if (gripping && !holds) {
            gripping = false; // pulled away, or the striker knocked off its feet: a miss
            com.antcolonies.fight.FightDiary.note(this, "loses its grip on " + foeName(target));
        }
        if (attackTick == how.hitAt() && gripping) {
            boolean hit = Fights.strike(this, target);
            com.antcolonies.fight.FightDiary.note(this, (hit ? "stings " : "strikes and misses ") + foeName(target));
        }
        if (attackTick >= how.letGoAt() && attackTick >= how.hitAt()) {
            gripping = false;
        }
        if (attackTick >= how.ticks()) {
            attack = null;
            attackTarget = null;
            gripping = false;
        }
    }

    /** A foe's short name for the fight diary (BUGS 189): its kind and the start of its id. */
    public static String foeName(@Nullable LivingEntity foe) {
        return foe == null ? "nothing" : foe.getType().toShortString() + " " + foe.getUUID().toString().substring(0, 4);
    }

    /** Grabs of its that the foe twisted out of (server, not saved; for the game tests). */
    private int grabsMissed;

    /**
     * A bite or sting from another insect does not fling it (M8 fight polish, round B): the game's knockback threw a
     * Matabele bitten by termite soldiers blocks away; real insect bites clamp and cut, they do not throw. Anything
     * bigger (a player, a chicken) still knocks it back.
     */
    @Override
    public void knockback(double strength, double x, double z) {
        if (getLastHurtByMob() instanceof AbstractAntEntity && getLastHurtByMobTimestamp() == tickCount) {
            return;
        }
        super.knockback(strength, x, z);
        if (!level().isClientSide) {
            // A blow that flings it takes it off its feet until it lands: off its wall or ceiling, which it falls from
            // (the user, 2026-11-26), and off its way on a floor, where its walk is planned again from where it comes
            // down (review R2-43: one rule for both).
            knockedOffAt = tickCount;
            navigator.flung();
        }
    }

    /** The tick a flinging blow knocked it off its feet (server, not saved); far back when none did. */
    private int knockedOffAt = Integer.MIN_VALUE / 2;
    /** Knocked off a wall, it does not catch hold again for this long at most (a fall of about 12 blocks). */
    private static final int KNOCKED_OFF_TICKS = 40;

    /** Flung by a blow and still in the air: its legs hold nothing and walk nowhere until it lands, on ground or in water (or the time is up). */
    private boolean isKnockedOff() {
        int since = tickCount - knockedOffAt;
        return since >= 0 && since < KNOCKED_OFF_TICKS && !((onGround() || isInWater()) && since > 2);
    }

    /** Tests only: its chance to dodge a grab and to bite back as it does (below 0: its body's). */
    private double dodgeForTests = -1.0;
    private double biteBackForTests;

    /** Tests only: it dodges a hunter's grab with this chance, and bites back as it does with that one. */
    public void setDodgeForTests(double dodge, double biteBack) {
        dodgeForTests = dodge;
        biteBackForTests = biteBack;
    }

    /** Server: how many of its grabs the foe twisted out of since it was made (for the game tests). */
    public int grabsMissed() {
        return grabsMissed;
    }

    /**
     * A hunter's jaws close on it (M8 fight polish, round B): by its body's {@code dodge} it twists away, the grab a
     * miss; as it does, by its body's {@code bite_back}, it bites the hunter first if it may attack it (a termite soldier
     * standing on the floor: a soldier is harder to grab than a worker). It jerks a step away from the hunter. True
     * if it got away.
     */
    private boolean dodges(AbstractAntEntity hunter) {
        if (isDowned() || !onGround()) {
            return false;
        }
        FightNumbers.Body body = fightNumbers().orElse(null);
        double dodge = dodgeForTests >= 0.0 ? dodgeForTests : body == null ? 0.0 : body.dodge();
        double biteBack = dodgeForTests >= 0.0 ? biteBackForTests : body == null ? 0.0 : body.biteBack();
        if (getRandom().nextDouble() >= dodge) {
            return false;
        }
        if (getRandom().nextDouble() < biteBack && Fights.mayAttack(profile(), hunter)) {
            strike(hunter);
        }
        // One short step back, walls and all (a push to its speed slid a still body on and on).
        Vec3 away = position().subtract(hunter.position()).multiply(1.0, 0.0, 1.0);
        if (away.lengthSqr() > 1.0E-4) {
            move(net.minecraft.world.entity.MoverType.SELF, away.normalize().scale(0.15));
        }
        return true;
    }

    /** Server: whether a blow is under way (from its first frame to the clip's end). */
    public boolean isInABlow() {
        return attack != null;
    }

    /** Server: the foe of the blow under way, or null. */
    @Nullable
    public LivingEntity blowTarget() {
        return attackTarget;
    }

    /** Plays an attack clip (a blow, or biting mud open) without hitting anything. */
    protected void playAttack(Attack attack) {
        strikeTicks = attack.ticks();
        entityData.set(DATA_STRIKE, attack.clip());
    }

    /** Whether its attack clip is still playing. */
    public boolean isStriking() {
        return !entityData.get(DATA_STRIKE).isEmpty();
    }

    /**
     * When it cannot reach the foe (it is under mud, in a closed gallery), it may open the way to it (a Matabele major
     * bites the mud open, M8 step 2b). True if it did something about it this tick. None by default.
     */
    public boolean openWayTo(ServerLevel level, LivingEntity foe) {
        return false;
    }

    /** How many foes it went after and found no way to (M8 step 2g, for the tests: it was 600 in 2 minutes for 10 ants). */
    private int chasesNotFound;

    /** Counts one foe it found no way to ({@code FightGoal}). */
    public void countChaseNotFound() {
        chasesNotFound++;
    }

    /** How many foes it found no way to, for the tests. */
    public int chasesNotFoundForTests() {
        return chasesNotFound;
    }

    /**
     * Whether it is one that breaks the way in at a fight spot (M8 step 2g: a Matabele major) rather than going after
     * prey under cover itself: it leaves prey shut in under logs, mud and soil to {@link #breakIn}. False by default.
     */
    public boolean breaksIn() {
        return false;
    }

    /**
     * At its fight spot with no foe to go at (M8 step 2g): it works at breaking the way in to the prey it smells round
     * the spot, within {@code reach} blocks of it (a Matabele major bites open the galleries and sheeting). True while it
     * has such work (walking to it, biting). None by default.
     */
    public boolean breakIn(ServerLevel level, BlockPos spot, double reach) {
        return false;
    }

    /**
     * Where it smells prey round its fight spot, within {@code reach} blocks of it, that it may walk to (M8 step 2g: the
     * opened galleries and the termites in them, for the minors to go into). Its search round the spot goes there
     * first. None by default.
     */
    public List<BlockPos> scentNear(ServerLevel level, BlockPos spot, double reach) {
        return List.of();
    }

    /** It fled from a hunter: it stays in until then (game time), out of {@link #mayGoOut} (M8 fight polish, round B). */
    public void hideUntil(long until) {
        if (until > hideUntil) {
            hideUntil = until;
        }
    }

    /** Server: whether it is staying in after fleeing from a hunter. */
    public boolean isKeepingIn() {
        return level().getGameTime() < hideUntil;
    }

    /**
     * Server: whether it is out of the hunters' reach in its own nest (M8 fight polish, round B): inside it, but not in
     * a feeding way (a feeding gallery or runway, what a raid breaks into: real Megaponera raid the termites' feeding
     * sites, never the mound). Following the termites down their galleries, and the termites sealing them behind, is
     * the termites' side, step 2f.
     */
    public boolean isSheltered() {
        // The raid queue and openings fix (the user's raid of 2026-11-06: termite workers packing soil into a broken
        // gallery stood untouched beside the raiders): one at an opening, a step or two in from the open, is not sheltered
        // (real Macrotermes workers rush to mend a breach, and that is where Megaponera seize them; the deep nest is safe).
        Colony colony = getColony();
        return colony != null && shelteredAt(level(), colony, blockPosition());
    }

    /**
     * <b>The one judge of "out of the hunters' reach" for a cell of this colony's nest</b> (review R5-56): inside the
     * nest, not in a feeding way (a feeding gallery or runway, what a raid breaks into), and either in its built home
     * (the mound: raids keep off it) or more than {@link #OPENING_STEPS} steps in from the open. The hunters ask it of
     * the insect they would go for ({@link #isSheltered}), and a fleeing insect asks it of the cell it runs to
     * ({@code FleeGoal}), so a worker never stops where it is still fair prey.
     */
    public static boolean shelteredAt(net.minecraft.world.level.Level level, Colony colony, BlockPos cell) {
        Nest nest = colony.nest();
        return nest.isInside(level, cell) && !nest.isFeedingWay(cell) && (nest.isStructureCell(level, cell)
                || Fights.stepsToTheOpen(level, cell, OPENING_STEPS, at -> nest.isStructureCell(level, at)) < 0);
    }

    /**
     * Server: whether it is inside its own nest and not in a feeding way, wherever in it (an opening or not): the rule
     * {@link #isSheltered} had before the openings fix, kept for a scout looking for termites feeding (one mending a hole
     * is not feeding).
     */
    public boolean isIndoors() {
        Colony colony = getColony();
        return colony != null && colony.nest().isInside(level(), blockPosition()) && !colony.nest().isFeedingWay(blockPosition());
    }

    /**
     * How many members of a nest lie this many steps or fewer from the open count as at an opening, reachable (the raid
     * queue and openings fix; my pick, 2: a broken gallery's mouth and a body length in).
     */
    public static final int OPENING_STEPS = 2;

    /**
     * Server: how many steps it stands in from an opening of its own nest, through open cells ({@link Fights#stepsToTheOpen},
     * at most {@link #OPENING_STEPS}): 0 to {@link #OPENING_STEPS} at one (a broken gallery, a hole being sealed), -1 if
     * deeper, with no colony, or in its colony's built home (the mound: raids keep off it).
     */
    public int stepsToAnOpening() {
        Colony colony = getColony();
        if (colony == null) {
            return -1;
        }
        BlockPos at = blockPosition();
        Nest nest = colony.nest();
        if (nest.isStructureCell(level(), at)) {
            return -1;
        }
        return Fights.stepsToTheOpen(level(), at, OPENING_STEPS, cell -> nest.isStructureCell(level(), cell));
    }

    /** Server: whether it fled from a hunter and is now hiding in its nest, out of reach ({@link #isSheltered}). */
    public boolean isHiding() {
        return isKeepingIn() && isSheltered();
    }

    /** Sends it to fight round this spot until then (game time; the skirmish command, M8 step 2b). */
    public void orderToFight(BlockPos spot, long until) {
        orderToFight(spot, until, com.antcolonies.entity.goal.FightGoal.SPOT_REACH);
    }

    /**
     * Sends it to fight foes within {@code reach} blocks of this spot until then (M8 step 2e: a defender chases a
     * provoking player up to its colony's {@code defence.reach} from where it was provoked).
     */
    public void orderToFight(BlockPos spot, long until, double reach) {
        orderToFight(spot, until, reach, null);
    }

    /** As {@link #orderToFight(BlockPos, long, double)}, the order given by {@code by} (a part or a group job; null for anyone). */
    public void orderToFight(BlockPos spot, long until, double reach, @Nullable Object by) {
        fightSpot = spot.immutable();
        fightUntil = until;
        fightReach = reach;
        fightOrderBy = by;
    }

    /** Who gave the fight order that holds now (null if none holds, or it was given by anyone). */
    @Nullable
    public Object fightOrderBy() {
        return getFightSpot() == null ? null : fightOrderBy;
    }

    /**
     * Server: whether it is out on a job for its colony that a meal must not interrupt (a species' own: walking in a raid
     * column, out scouting, on its way home from one). {@code EatGoal} stands aside while it is.
     */
    public boolean isOnColonyErrand() {
        return false;
    }

    /** How far (blocks) round its fight spot it looks for foes. */
    public double getFightReach() {
        return fightReach;
    }

    /** The foe its fight goal is after now (null for none; {@code FightGoal} says so as it picks and lets go). */
    @Nullable
    public UUID huntedFoe() {
        return huntedFoe;
    }

    public void setHuntedFoe(@Nullable UUID foe) {
        huntedFoe = foe;
    }

    /**
     * How much it would rather leave this foe for later (0 first, higher later; nearest first among equals; M8 step 3b:
     * raiders go for the prey first, a species' own rule). A foe that hurt it is always fought first.
     */
    public int foeRank(LivingEntity foe) {
        return 0;
    }

    /** Server: whether it walks in one of its colony's columns now (M8 step 3b, a raid column; a player standing in one provokes it). */
    public boolean isInAColumn() {
        return false;
    }

    /**
     * Its squeak (M8 step 2e; real Megaponera stridulate loudly when disturbed): when sent out to defend, when a foe
     * clamps on, near a player at its column. At most once every {@link #SQUEAK_EVERY} ticks. Silent for a species
     * with no {@link #squeakSound}.
     */
    public void squeak() {
        net.minecraft.sounds.SoundEvent sound = squeakSound();
        long now = level().getGameTime();
        if (sound != null && !level().isClientSide && now - lastSqueak >= SQUEAK_EVERY) {
            lastSqueak = now;
            playSound(sound, 0.6F, 0.9F + getRandom().nextFloat() * 0.25F);
        }
    }

    /** Its squeak's sound, or null for an insect that does not squeak. */
    @Nullable
    protected net.minecraft.sounds.SoundEvent squeakSound() {
        return null;
    }

    private static final int SQUEAK_EVERY = 30;
    private long lastSqueak = Long.MIN_VALUE / 2;

    /** Where it was sent to fight, if the order still holds (server). */
    @Nullable
    public BlockPos getFightSpot() {
        if (fightSpot != null && level().getGameTime() >= fightUntil) {
            fightSpot = null;
        }
        return fightSpot;
    }

    /** Ends its fight order, whoever gave it (nothing left to fight, or it can fight no more). */
    public void endFightOrder() {
        fightSpot = null;
        fightOrderBy = null;
    }

    /** Ends its fight order only if {@code by} gave it (one part calling its fighters off never clears another's order). */
    public void endFightOrder(Object by) {
        if (fightSpot != null && fightOrderBy == by) {
            endFightOrder();
        }
    }

    /** Server: whether it is having a nap (set by {@code NapGoal}; not saved: after a reload the nap is over). */
    private boolean asleep;
    /** Server: whether it stands on hot ground (see {@link #checkHeat}). */
    private boolean onHotGround;

    /** Tests only: the chance a second it falls asleep when it may (below 0: its profile's). */
    private float napChanceForTests = -1.0F;

    /** Tests only: gives it this chance a second to fall asleep when it may (below 0 for its profile's). */
    public void setNapChanceForTests(float chance) {
        napChanceForTests = chance;
    }

    /** The chance a second it falls asleep when it may, or below 0 for its profile's (see {@code NapGoal}). */
    public float napChanceForTests() {
        return napChanceForTests;
    }

    /** Tests only: the chance it notices a moving player it can tell is there (below 0: its profile's and its curiosity). */
    private float noticeChanceForTests = -1.0F;

    /** Tests only: gives it this chance to notice a moving player (below 0 for its profile's). */
    public void setNoticeChanceForTests(float chance) {
        noticeChanceForTests = chance;
    }

    /** The chance it notices a moving player, or below 0 for its profile's (see {@code NoticeGoal}). */
    public float noticeChanceForTests() {
        return noticeChanceForTests;
    }

    /** Tests only: the only players it may notice (null: the players in its level). */
    @Nullable
    private List<? extends Player> playersForTests;

    /** Tests only: lets it notice only these players (mock players, not in the level), or null for the level's. */
    public void setPlayersForTests(@Nullable List<? extends Player> players) {
        playersForTests = players;
    }

    /** The players it may notice: its level's, or the test's (see {@code NoticeGoal}). */
    public List<? extends Player> playersToNotice() {
        return playersForTests != null ? playersForTests : level().players();
    }

    /** The player whose jump or landing it last felt through the ground, and when (see {@code GroundShakes}; not saved). */
    @Nullable
    private UUID shakenBy;
    private long shakenAt;

    /** Server: it feels this player's jump or landing through the ground (see {@code GroundShakes}). */
    public void feelShake(UUID player, long gameTime) {
        shakenBy = player;
        shakenAt = gameTime;
    }

    /** The player whose jump or landing it felt at this game time or since, or null (see {@code NoticeGoal}). */
    @Nullable
    public UUID shakeFeltSince(long since) {
        return shakenBy != null && shakenAt >= since ? shakenBy : null;
    }

    /** It has had its chance to freeze at the shake it felt. */
    public void forgetShake() {
        shakenBy = null;
    }

    /** Server: falls asleep or wakes up (see {@code NapGoal}). */
    public void setAsleep(boolean asleep) {
        this.asleep = asleep;
    }

    /** Whether it is having a nap (synced, for the sleeping clips). */
    public boolean isAsleep() {
        return (entityData.get(DATA_POSE_FLAGS) & ASLEEP) != 0;
    }

    /** Whether it stands on ground too hot to touch (synced: it stands and walks tall, the gaster up). */
    public boolean isOnHotGround() {
        return (entityData.get(DATA_POSE_FLAGS) & ON_HOT_GROUND) != 0;
    }

    /** What it is noticing now ({@link #NOTICE_NONE}, {@link #NOTICE_LOOK}, {@link #NOTICE_WARY} or {@link #NOTICE_FREEZE}; synced). */
    public byte getNoticing() {
        return entityData.get(DATA_NOTICE);
    }

    /** Server: starts or stops noticing something (see {@code NoticeGoal}). */
    public void setNoticing(byte what) {
        entityData.set(DATA_NOTICE, what);
    }

    /** The piece of body work it is doing now ({@link #ACTIVITY_NONE}, a cleaning or digging; synced). */
    public byte getActivity() {
        return entityData.get(DATA_ACTIVITY);
    }

    /** Server: starts or stops a piece of body work (see {@code GroomGoal}, {@code DigGoal}). */
    public void setActivity(byte what) {
        entityData.set(DATA_ACTIVITY, what);
    }

    /** Tests only: the chance a second it starts cleaning its antennae when it may (below 0: its profile's). */
    private float groomChanceForTests = -1.0F;

    /** Tests only: gives it this chance a second to start cleaning its antennae (below 0 for its profile's). */
    public void setGroomChanceForTests(float chance) {
        groomChanceForTests = chance;
    }

    /** The chance a second it starts cleaning its antennae, or below 0 for its profile's (see {@code GroomGoal}). */
    public float groomChanceForTests() {
        return groomChanceForTests;
    }

    // --- personality (the animation engine, 2026-10-16) -------------------------------------------------------------
    /**
     * Server: its personality, each trait 0 to 1 (see {@link SpeciesProfile.Traits}): drawn from its profile the first
     * time it is asked for, then its own for life. Saved. An insect that goes into its colony's numbers loses it; a new
     * real one draws its own (the numbers carry no individuals).
     */
    private float boldness = Float.NaN;
    private float curiosity = Float.NaN;
    private float restlessness = Float.NaN;

    private SpeciesProfile.Traits traits() {
        return profile().bodyLanguage().flatMap(SpeciesProfile.BodyLanguage::traits).orElse(SpeciesProfile.Traits.EVEN);
    }

    private void drawTraits() {
        if (!Float.isNaN(boldness)) {
            return;
        }
        SpeciesProfile.Traits traits = traits();
        boldness = SpeciesProfile.Traits.draw(traits.boldness(), getRandom().nextDouble());
        curiosity = SpeciesProfile.Traits.draw(traits.curiosity(), getRandom().nextDouble());
        restlessness = SpeciesProfile.Traits.draw(traits.restlessness(), getRandom().nextDouble());
    }

    /**
     * Server: how bold it is now (0 to 1): its own boldness, and bolder as it grows older (real foragers, the older
     * workers, are bolder than the young nurses).
     */
    public float boldness() {
        drawTraits();
        return Mth.clamp(boldness + traits().olderBolder() * (0.5F - getYouth()), 0.0F, 1.0F);
    }

    /** Server: how curious it is (0 to 1): how often it stops to look at something new, and for how long. */
    public float curiosity() {
        drawTraits();
        return curiosity;
    }

    /** Server: how restless it is (0 to 1): restless ones nap less and fidget and groom more. */
    public float restlessness() {
        drawTraits();
        return restlessness;
    }

    /**
     * Server, once a second: whether the ground under it is hot (its profile's {@code body_language.hot}: outside on a
     * floor under the open sky, no rain, in a hot biome, in the hottest hours of the day).
     */
    private void checkHeat(ServerLevel level) {
        SpeciesProfile.Heat heat = profile().bodyLanguage().flatMap(SpeciesProfile.BodyLanguage::heat).orElse(null);
        if (heat == null || isClimbing() || !onGround()) {
            onHotGround = false;
            return;
        }
        Colony colony = getColony();
        BlockPos at = blockPosition();
        onHotGround = level.canSeeSky(at) && !level.isRainingAt(at) && (colony == null || !colony.nest().isInside(level, at))
                && heat.hotAt(colony != null ? colony.timeOfDay(level) : level.getDayTime(), level.getBiome(at).value().getBaseTemperature(),
                        profile().food().dayClock());
    }

    /**
     * Whether this insect may work outside its nest and mound now. Always, unless its colony keeps a schedule (termites:
     * out only at night and in the rain) and it is not foraging time: then it stays inside, out of the sun. A species
     * whose foragers keep a day clock ({@code food.day_clock}, the harvester ant) keeps it for all its workers' surface
     * work too (the user's decision, brain step 4b: in at night, in the rain and in the midday rest); not the queen.
     */
    public boolean mayGoOut() {
        Colony colony = getColony();
        if (colony == null) {
            return true;
        }
        if (isKeepingIn()) {
            return false; // it fled from a hunter: it stays in a while (M8 fight polish, round B)
        }
        if (hasColonyRole() && colony.isAlarmed(level(), blockPosition())) {
            return false; // its colony feels trouble here (a foe, a broken wall): it goes in and stays in
        }
        if (colony.keepsASchedule()) {
            return colony.isForagingTime(level());
        }
        return !isColonyWorker() || colony.profile().food().dayClock().isEmpty() || colony.isForagingTime(level());
    }

    /**
     * Whether this insect, with nothing to do, rests inside its nest near the entrance instead of strolling about: a
     * worker of a species with {@code worker.rest_near_entrance} (real red harvester ants keep their spare workers in the
     * upper chambers, see {@code SpeciesProfile.WorkerNumbers}). The blocks it rests within, or 0 if it strolls anywhere.
     */
    public int restsNearEntrance() {
        Colony colony = getColony();
        return colony == null || !hasColonyRole() ? 0 : colony.profile().worker().restNearEntrance();
    }

    /**
     * Whether this insect, while it stays in (see {@link #mayGoOut}), keeps to the nest's rooms: a worker of a species
     * with {@code worker.rest_in_rooms} (real Megaponera crowd into their chamber with the queen and the brood), so it
     * never settles in the shaft or a tunnel on its way in.
     */
    public boolean restsInRooms() {
        Colony colony = getColony();
        return colony != null && hasColonyRole() && colony.profile().worker().restInRooms() && !mayGoOut();
    }

    /**
     * Where this insect settles when it has nothing to do (M8 step 3Q, {@code body_language.idle}), or null: it rests
     * wherever it stopped. A species says (a Matabele: by its queen and the prey pile, as real ones crowd the brood chamber).
     */
    @Nullable
    public BlockPos idlePlace() {
        return null;
    }

    /** Who is cleaning it now ({@code AllogroomGoal}), and until when (game time): it holds still meanwhile. */
    @Nullable
    private java.util.UUID groomedBy;
    private long groomedUntil;

    /** Server: a nestmate cleans it until this game time (it holds still: no strolls), or says it is done (until 0). */
    public void groomedBy(java.util.UUID groomer, long until) {
        groomedBy = until > 0 ? groomer : null;
        groomedUntil = until;
    }

    /** Whether a nestmate is cleaning it now (other than {@code except}, null for anyone). */
    public boolean isBeingGroomed(@Nullable java.util.UUID except) {
        return groomedBy != null && groomedUntil > level().getGameTime() && !groomedBy.equals(except);
    }

    /** Whether this cell may be the end of a walk now: anywhere while it may go out (see {@link #mayGoOut}), otherwise only inside. */
    public boolean mayBeAt(BlockPos cell) {
        Colony colony = getColony();
        return mayGoOut() || colony == null || colony.nest().isInside(level(), cell);
    }

    /**
     * The hidden ways this insect's legs may travel unseen (its colony's closed galleries, termites underground step 2b,
     * {@code colony.HiddenTrips}), or null: none, or an insect its colony does not count (a queen, a king).
     */
    @Nullable
    public com.antcolonies.nav.HiddenWays hiddenWays() {
        if (nestCaste() == null || !(level() instanceof ServerLevel serverLevel)) {
            return null;
        }
        Colony colony = getColony();
        ColonyHooks.HiddenAway hidden = colony == null ? null : colony.hooks().first(ColonyHooks.HIDDEN_AWAY);
        return hidden == null ? null : hidden.ways(serverLevel);
    }

    /** Tests only: the habits every walk gets (null: the usual ones, see {@link #walkHabits}). */
    @Nullable
    private AntPathFinder.StepCosts habitsForTests;

    /**
     * How this insect would like to walk this time (asked by the legs once for each new walk; they give way when no
     * route keeps to them). An insect comes out of or goes in by a chimney's mouth only on some walks (its colony's
     * structure says how often, {@code ColonyHooks.Structure#mouthTripChance}; termites about 1 in 10): on the others
     * it takes another way, such as a foraging hole,
     * if there is one.
     */
    public AntPathFinder.StepCosts walkHabits() {
        if (habitsForTests != null) {
            return habitsForTests;
        }
        Colony colony = getColony();
        ColonyHooks.Structure structure = colony == null ? null : colony.hooks().first(ColonyHooks.STRUCTURE);
        float chance = structure == null ? 1.0F : structure.mouthTripChance();
        return chance >= 1.0F || getRandom().nextFloat() < chance ? AntPathFinder.StepCosts.NONE : Doorway.avoidMouths(level(), this);
    }

    /** Tests only: gives every walk these habits (null for the usual ones). */
    public void setWalkHabitsForTests(@Nullable AntPathFinder.StepCosts habits) {
        habitsForTests = habits;
    }

    // Runs every tick, just before the move control: keeps the ant walking its planned route.
    /**
     * The safety net for BUGS 112: an insect found standing inside a low floor block (fungus comb grown round it, a heap,
     * or put there by older code) is lifted onto it, as it cannot walk out of it. Once a second (public for the tests).
     */
    public void liftIfSunk() {
        if (isPassenger() || isDeadOrDying()) {
            return;
        }
        // (Even one its legs think is on a wall: its middle in the low block's own cell, below its top, is inside it; a
        // real climber of the block's side has its middle out in the cell beside. Real sizes, 2026-11-05: a termite
        // worker's small body put in the comb read as holding on to it, so it was never lifted.)
        BlockPos feet = blockPosition();
        double top = com.antcolonies.colony.NestWalls.lowFloorTop(level(), feet);
        if (Double.isNaN(top)) {
            return;
        }
        double sunk = top - getY();
        if (sunk > 0.01 && sunk < 0.6) {
            com.antcolonies.colony.NestWalls.liftOnto(level(), this, feet, top);
        }
    }

    /** Whether it goes along a tunnel dug by cubes, its place set exactly by {@link com.antcolonies.nav.TunnelWalk}. */
    private boolean crawlsFree;

    /** In such a tunnel its box meets no soil: the walk itself sees that the tunnel is free (a box turned on its side would catch). */
    private void crawlFree(boolean free) {
        if (free != crawlsFree) {
            crawlsFree = free;
            noPhysics = free || clampingOnId != null;
            if (!noPhysics) {
                standOnSoil();
            }
        }
    }

    /**
     * Out of such a tunnel, or stopped half way in one: its place there was exact only to a hair, and the ground does not hold a
     * body that is in it already by so little as that (driver ants stopped on dug soil sank into it and were stifled). So it is
     * set on top of the soil it is in, by a small step at most.
     */
    private void standOnSoil() {
        AABB box = getBoundingBox();
        double top = box.minY;
        for (net.minecraft.world.phys.shapes.VoxelShape soil : level().getBlockCollisions(this, box)) {
            double over = soil.max(Direction.Axis.Y);
            if (over - box.minY < SETS_UP) {
                top = Math.max(top, over);
            }
        }
        if (top > box.minY) {
            setPos(getX(), top, getZ());
        }
    }

    /** The most it is set up by (blocks): more than that and it is a wall beside it, not the soil under it. */
    private static final double SETS_UP = 0.1;

    /**
     * Whether it is small enough for the tunnels dug by cubes, half a block wide and high: by its body plan's {@code
     * tunnel_width} if it has one, else by its box.
     */
    public boolean fitsSmallTunnels() {
        if (navigator.getTunnelPose() != null) {
            return true;                    // (it is in one: whatever it carries now, or before it has its own size after loading)
        }
        com.antcolonies.entity.body.BodyPlans.Plan plan = com.antcolonies.entity.body.BodyPlans.of(
                getType().builtInRegistryHolder().key().location().getPath());
        double width = plan == null || Float.isNaN(plan.tunnelWidth()) ? Math.max(getBbWidth(), getBbHeight()) : plan.tunnelWidth() / 16.0 * getScale();
        return width <= SMALL_TUNNEL_BODY;
    }

    /** The widest body (blocks) for those tunnels: a little over 4 pixels, so two can pass (a pick, the walking plan). */
    private static final double SMALL_TUNNEL_BODY = 0.27;

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        boolean timed = Perf.begin(Perf.Part.WALKING);
        try {
            navigator.tick();
        } finally {
            if (timed) {
                Perf.end();
            }
        }
        // Once a second (staggered): is the ant doing anything, or only wandering and looking around?
        if (tickCount % 20 == getId() % 20) {
            boolean busy = goalSelector.getAvailableGoals().stream().anyMatch(wrapped -> wrapped.isRunning()
                    && !(wrapped.getGoal() instanceof FloatGoal || wrapped.getGoal() instanceof AntWanderGoal
                    || wrapped.getGoal() instanceof RandomLookAroundGoal || wrapped.getGoal() instanceof NapGoal
                    || wrapped.getGoal() instanceof NoticeGoal || wrapped.getGoal() instanceof GroomGoal
                    || wrapped.getGoal() instanceof AllogroomGoal));
            idleSeconds = busy ? 0 : idleSeconds + 1;
            updateYouth();
            liftIfSunk();
            if (level() instanceof ServerLevel serverLevel) {
                checkHeat(serverLevel);
                lookForHostiles(serverLevel);
                lookForNeighbours(serverLevel);
            }
        }
        crawlFree(navigator.getTunnelPose() != null);
        if (navigator.isAttached()) {
            // Holding a wall or going round an edge: the navigator decides the exact motion along the surface.
            setDeltaMovement(navigator.getClimbMotion());
            lastClimbMotion = navigator.getClimbMotion();
        } else if (navigator.getTunnelPose() != null) {
            setDeltaMovement(Vec3.ZERO); // (in a tunnel, planning anew this tick: nothing there would stop it from sinking into the soil)
        } else if (wasAttached) {
            // Just let go: no leftover ladder push. Let go onto a floor (at a wall's foot, over its top) it walks on at
            // the pace it had along the floor, standing on it from this tick: from a standstill, and a tick in the air
            // before the game noticed the floor, it crept and then dashed (docs/BUGS.md 53).
            if (navigator.getSurface() == Direction.DOWN && !level().noCollision(this, getBoundingBox().move(0.0, -0.01, 0.0))) {
                setDeltaMovement(lastClimbMotion.x, -0.0784, lastClimbMotion.z);
                setOnGround(true);
            } else {
                setDeltaMovement(Vec3.ZERO);
            }
        }
        wasAttached = navigator.isAttached();
    }

    /**
     * Far colonies' speed (2026-11-09): the queen and king of a colony that lives as numbers though its land is loaded
     * (no player within 64 blocks, {@code colony.AwayLife}) stand as they are: their body, legs and goals do not run
     * (nobody can see them, and the away brain feeds the queen and lays her eggs meanwhile). What a queen's own class
     * does once a second after this (starving, swelling) still runs. They carry on the moment their colony is here
     * again. Before, these were the only real mobs a far colony still ran, four fifths of its whole cost. Never one
     * that is hurt, dying, in the air or in water, or in its first second (it still has to find its colony).
     */
    private boolean restingFar;

    /** Whether this insect rested on its last server tick because its colony is far ({@link #restsWhileColonyIsFar}). */
    public boolean isRestingFar() {
        return restingFar;
    }

    private boolean restsWhileColonyIsFar(ServerLevel level) {
        if (nestCaste() != null || tickCount < 20 || !isAlive() || hurtTime > 0 || !onGround() || isInWater() || getColonyId() == null) {
            return false;
        }
        com.antcolonies.colony.Colony colony = getColony();
        return colony != null && colony.away().isAway(level);
    }

    /** The game time of this insect's last server tick (not saved: after a load it has always just come back). */
    private long lastServerTick = Long.MIN_VALUE;

    @Override
    public void tick() {
        if (level() instanceof ServerLevel serverLevel && backFromFrozen(serverLevel)) {
            return; // it was frozen in unloaded land and is one of its colony's numbers now: it has left the world
        }
        if (level() instanceof ServerLevel serverLevel) {
            restingFar = restsWhileColonyIsFar(serverLevel);
            if (restingFar) {
                return;
            }
        }
        boolean timed = !level().isClientSide && Perf.begin(Perf.Part.INSECTS);
        long started = timed ? System.nanoTime() : 0L;
        try {
            tickBody();
        } finally {
            if (timed) {
                Perf.end();
                com.antcolonies.colony.Colony mine = getColony();
                Perf.insectKind(getType().builtInRegistryHolder().key().location().getPath()
                        + (mine == null ? ", no colony" : mine.away().isComingBack() ? ", its colony far" : ""), System.nanoTime() - started);
            }
        }
    }

    /**
     * Whether this insect has just come back from being frozen (its chunk went out of range) and has left the world
     * because its colony counts it among the numbers now ({@code colony.AwayLife}). Asked on the first tick after any gap,
     * and once a second besides.
     */
    private boolean backFromFrozen(ServerLevel level) {
        long now = level.getGameTime();
        boolean gap = now != lastServerTick + 1;
        lastServerTick = now;
        if (!gap && tickCount % 20 != 0) {
            return false;
        }
        if (nestCaste() == null) {
            // A queen or king is always real: only a colony that died out while away takes one (review R5-24: she
            // starved in her room, frozen; woken with no colony she founded a new one). Dead, she leaves her body.
            if (getColonyId() != null && !isDeadOrDying() && ColonyManager.get(level).endedAway(getColonyId())
                    && ColonyManager.get(level).getColony(getColonyId()) == null) {
                hurt(damageSources().starve(), 1000.0F);
                return true;
            }
            return false;
        }
        return com.antcolonies.colony.AwayLife.backFromFrozen(level, this, getColonyId());
    }

    private void tickBody() {
        if (!level().isClientSide && isImmobile() && (wasAttached || navigator.isAttached() || navigator.isClimbing())) {
            // Frozen (paralysed, gripped, calling for help, carried, dead, knocked off its wall): its legs do not run, so they let go here.
            navigator.letGo();
            crawlFree(false);
            wasAttached = false;
            lastClimbMotion = Vec3.ZERO;
        }
        super.tick();
        // Only the route's climbing stretches make the ant climb, so ants never wander up walls by themselves.
        if (!level().isClientSide) {
            entityData.set(DATA_SURFACE, (byte) (navigator.getSurface().get3DDataValue() | navigator.getCeilingRef().get3DDataValue() << 3));
            entityData.set(DATA_HEADING, navigator.getHeading());
            entityData.set(DATA_POSE_FLAGS, (byte) ((navigator.isPeeking() ? PEEKING : 0) | (navigator.isTurningSlowly() ? TURNING_SLOWLY : 0)
                    | (navigator.isInChannel() ? IN_CHANNEL : 0) | (asleep ? ASLEEP : 0) | (onHotGround ? ON_HOT_GROUND : 0)
                    | (paralysedAt != NOT_PARALYSED ? PARALYSED : 0)));
            sendTunnelPose();
            tickFight();
        } else {
            if (!lieInTunnel()) {
                turnBody();
                tiltOnSlope();
            }
            measureWalk();
            tickNap();
            tickLookWeight();
            tickWaist();
            tickSteam();
        }
    }

    /** Tells the players how the body lies in a tunnel dug by cubes, when that has changed by more than about a degree. */
    private void sendTunnelPose() {
        com.antcolonies.nav.TunnelWalk.Pose held = navigator.getTunnelPose();
        if (held == null) {
            entityData.set(DATA_TUNNEL_BENDS, 0);
            return;
        }
        entityData.set(DATA_TUNNEL_BENDS, com.antcolonies.entity.body.TunnelPose.pack(held.neckYaw(), held.neckPitch(), held.gasterYaw(), held.gasterPitch()));
        org.joml.Quaternionf turn = com.antcolonies.entity.body.TunnelPose.turn(held.forward(), held.up());
        if (Math.abs(turn.dot(entityData.get(DATA_TUNNEL_TURN))) < 0.99995F) {
            entityData.set(DATA_TUNNEL_TURN, turn);
        }
    }

    private final com.antcolonies.entity.body.TunnelPose tunnelPose = new com.antcolonies.entity.body.TunnelPose();

    /** Client: how it lies in a tunnel dug by cubes (asked only while {@code isActive}, and for the bends that fade after). */
    public com.antcolonies.entity.body.TunnelPose getTunnelPose() {
        return tunnelPose;
    }

    /** Client: true while the body lies in such a tunnel, or on its way in or out; the usual turning rests meanwhile. */
    private boolean lieInTunnel() {
        int bends = entityData.get(DATA_TUNNEL_BENDS);
        if (bends != 0) {
            org.joml.Quaternionf usual = wallPose
                    ? com.mojang.math.Axis.YP.rotationDegrees(180.0F - wallYaw).mul(com.mojang.math.Axis.XP.rotationDegrees(bodyTilt))
                            .mul(com.mojang.math.Axis.YP.rotationDegrees(bodyHeading))
                    : com.mojang.math.Axis.YP.rotationDegrees(180.0F - yBodyRot);
            Vec3 shift = edgeShift != null ? edgeShift : usualDrawShift();
            tunnelPose.tick(entityData.get(DATA_TUNNEL_TURN), bends, getBbHeight(), usual, shift == null ? Vec3.ZERO : shift, tickCount < 3);
            wallPose = false;
            bodyTilt = bodyTiltO = 0.0F;
            edgeShift = edgeShiftO = null;
            edgeFading = false;
            edgeFromTilt = Float.NaN;
            slopePitch = slopePitchO = slopeRoll = slopeRollO = slopeSink = slopeSinkO = 0.0F;
            faceAlong(tunnelPose.forward());
            return true;
        }
        if (tunnelPose.tickOutside()) {
            edgeShift = edgeShiftO = tunnelPose.shift(1.0F); // (what is left of its shift fades out, fadeEdge)
            Direction surface = getSurface();
            if (surface == Direction.DOWN) {
                faceAlong(tunnelPose.forward());
                yBodyRotO = yBodyRot;
            } else {
                // Out onto a wall or a ceiling: it is there already, no tipping up from a floor.
                wallPose = true;
                wallYaw = wallYawO = (surface == Direction.UP ? getCeilingRef() : surface).toYRot();
                bodyTilt = bodyTiltO = surface == Direction.UP ? 180.0F : 90.0F;
                // (on a wall the way its head points now: where it goes on to, it turns from here)
                org.joml.Vector3f forward = tunnelPose.forward();
                Direction left = surface.getCounterClockWise(Direction.Axis.Y);
                bodyHeading = bodyHeadingO = surface == Direction.UP ? entityData.get(DATA_HEADING)
                        : (float) Math.toDegrees(Math.atan2(forward.x * left.getStepX() + forward.z * left.getStepZ(), forward.y));
            }
        }
        return false;
    }

    private void faceAlong(org.joml.Vector3f forward) {
        if (forward.x * forward.x + forward.z * forward.z > 0.1F) {
            float yaw = (float) Math.toDegrees(Math.atan2(-forward.x, forward.z));
            setYRot(yaw);
            yBodyRot = yaw;
            yHeadRot = yaw;
            floorYaw = yaw;
        }
    }

    /**
     * Client: steam off an ant on hot ground (the user's choice, 2026-10-15, and the mod's one knowingly unrealistic
     * touch, so a player sees the heat at a glance): now and then a wisp of white smoke rises off its back. About one
     * every 30 ticks (my pick, to confirm). Not near a sleeping ant (it rests inside, out of the heat).
     */
    private void tickSteam() {
        if (!isOnHotGround() || isAsleep() || random.nextInt(30) != 0) {
            return;
        }
        level().addParticle(net.minecraft.core.particles.ParticleTypes.WHITE_SMOKE,
                getX() + (random.nextDouble() - 0.5) * 0.2, getY() + getBbHeight(), getZ() + (random.nextDouble() - 0.5) * 0.2,
                0.0, 0.015, 0.0);
    }

    /**
     * Client: the edge curve (the animation engine, step 9, 2026-10-16; by distance since the review of the same day;
     * every body's own spine since 2026-10-18). Going over an edge, onto a wall or a ceiling, up a ramp or round a turn,
     * the front turns first and the rear follows the same path ("follow the leader", {@link Spine}): the front's turns
     * this tick are handed to the spine, which bends each piece behind the thorax (the ant's waist and gaster, the
     * termite's abdomen) the way the path lay under it. Where the pieces lie, the tightest curve and how far each bends
     * at most come from the body's plan ({@link BodyPlans}; the worker's numbers without one). My picks, to confirm: the
     * worker at most 60 degrees up or down and 25 to the side.
     */
    private final Spine spine = new Spine();
    /** Across an edge or a corner now: the tilt of the surface its hind feet still stand on (as the body's); else NaN. */
    private float edgeFromTilt = Float.NaN;

    private void tickWaist() {
        // On a wall the body tips about its own side-to-side line only when the head points up or down the wall (the
        // tilt turns it about the wall's level line, the heading turns it within the wall).
        float tipped = (bodyTilt - bodyTiltO) * Mth.cos(bodyHeading * Mth.DEG_TO_RAD);
        // Turning right is a growing body yaw on a floor; on a wall the heading grows turning left.
        float turned = tunnelPose.isActive() ? 0.0F // (there the rear's bend is the tunnel's, TunnelPose)
                : wallPose ? -Mth.wrapDegrees(bodyHeading - bodyHeadingO) : Mth.wrapDegrees(yBodyRot - yBodyRotO);
        // Across an edge the thorax leans from the old surface to the new one; the rear behind the hind feet follows the
        // ground they walked over, the old surface until they are over the edge.
        float lean = Float.isNaN(edgeFromTilt) ? 0.0F
                : (bodyTilt - edgeFromTilt) * Mth.cos(bodyHeading * Mth.DEG_TO_RAD);
        spine.tick(tipped + (slopePitch - slopePitchO), lean, turned, moved, drawScale / 16.0, tickCount <= 2, rear, climb.tightestCurve(), climb.hindFeet());
    }

    /** Client: how far the front has tipped up past the rear (degrees, the first piece's bend; see {@link #tickWaist}). */
    public float getWaistPitch(float partialTick) {
        return spine.pitch(0, partialTick);
    }

    /** Client: how far the piece in front of this spine piece has tipped up past it (degrees, its bend). */
    public float getSpinePitch(int piece, float partialTick) {
        float tunnel = tunnelPose.weight(partialTick);
        return tunnel <= 0.0F ? spine.pitch(piece, partialTick)
                : Mth.lerp(tunnel, spine.pitch(piece, partialTick), -tunnelPose.rearUp(partialTick) / Math.max(1, spine.pieces()));
    }

    /** Client: how many pieces its spine bends (for the in-game camera's log). */
    public int getSpinePieces() {
        return spine.pieces();
    }

    /** Client: how far the piece in front of this spine piece has turned right past it (degrees, its bend). */
    public float getSpineYaw(int piece, float partialTick) {
        float tunnel = tunnelPose.weight(partialTick);
        return tunnel <= 0.0F ? spine.yaw(piece, partialTick)
                : Mth.lerp(tunnel, spine.yaw(piece, partialTick), tunnelPose.rearLeft(partialTick) / Math.max(1, spine.pieces()));
    }

    /**
     * Client: tilts the drawn body toward the slope it stands on (a ramp, {@link Slope}): head up walking uphill, head
     * down walking down, leaning sideways across it; flat anywhere else. The slope is read from the ramp's own surface
     * under the body's middle, so corners tilt the right way too.
     */
    private void tiltOnSlope() {
        slopePitchO = slopePitch;
        slopeRollO = slopeRoll;
        float pitch = 0.0F;
        float roll = 0.0F;
        slopeSinkO = slopeSink;
        slopeSink = 0.0F;
        double[] rise = null;
        if (!wallPose && getSurface() == Direction.DOWN) {
            rise = settlesOnSlopes() ? settle() : slopeUnder();
        }
        if (rise != null) {
            double yaw = Math.toRadians(yBodyRot);
            double forwardX = -Math.sin(yaw);
            double forwardZ = Math.cos(yaw);
            pitch = (float) Math.toDegrees(Math.atan(rise[0] * forwardX + rise[1] * forwardZ));
            roll = (float) Math.toDegrees(Math.atan(-rise[0] * forwardZ + rise[1] * forwardX));
        }
        slopePitch = approach(slopePitch, pitch, SLOPE_TILT_SPEED);
        slopeRoll = approach(slopeRoll, roll, SLOPE_TILT_SPEED);
    }

    /**
     * How steeply the slope under the body's middle rises toward east and toward south (height per distance), or null
     * if it stands on no slope.
     */
    @Nullable
    private double[] slopeUnder() {
        BlockPos pos = blockPosition();
        BlockState state = level().getBlockState(pos);
        if (!(state.getBlock() instanceof Slope) && getY() - pos.getY() < 0.1) {
            pos = pos.below();
            state = level().getBlockState(pos);
        }
        if (!(state.getBlock() instanceof Slope slope)) {
            return null;
        }
        return riseOf(slope, state, pos);
    }

    private double[] riseOf(Slope slope, BlockState state, BlockPos pos) {
        int last = Slope.COLUMNS - 1;
        int u = Mth.clamp(Mth.floor((getX() - pos.getX()) * Slope.COLUMNS), 0, last);
        int w = Mth.clamp(Mth.floor((getZ() - pos.getZ()) * Slope.COLUMNS), 0, last);
        int u0 = Math.max(0, u - 1);
        int u1 = Math.min(last, u + 1);
        int w0 = Math.max(0, w - 1);
        int w1 = Math.min(last, w + 1);
        double columnPixels = (double) Slope.PIXELS / Slope.COLUMNS;
        double east = (slope.surfaceHeight(state, u1, w) - slope.surfaceHeight(state, u0, w)) / ((u1 - u0) * columnPixels);
        double south = (slope.surfaceHeight(state, u, w1) - slope.surfaceHeight(state, u, w0)) / ((w1 - w0) * columnPixels);
        return new double[] {east, south};
    }

    /**
     * Whether its body is drawn lying on a slope with its middle. The hitbox of a broad one rests on the highest step under
     * it, so on a slope it stands over the ground, and near a block's edge it seems to stand on none.
     */
    protected boolean settlesOnSlopes() {
        return false;
    }

    /** Client: finds the ground under the body's middle, sinks the drawn body onto it, and tells its rise ({@link #slopeUnder}). */
    @Nullable
    private double[] settle() {
        BlockPos pos = blockPosition();
        for (int down = 0; down < 2; down++, pos = pos.below()) {
            BlockState state = level().getBlockState(pos);
            if (state.getBlock() instanceof Slope slope) {
                double[] rise = riseOf(slope, state, pos);
                int last = Slope.COLUMNS - 1;
                double x = (getX() - pos.getX()) * Slope.COLUMNS, z = (getZ() - pos.getZ()) * Slope.COLUMNS;
                int u = Mth.clamp(Mth.floor(x), 0, last), w = Mth.clamp(Mth.floor(z), 0, last);
                double ground = pos.getY() + slope.surfaceHeight(state, u, w) / (double) Slope.PIXELS
                        + ((x - u - 0.5) * rise[0] + (z - w - 0.5) * rise[1]) / Slope.COLUMNS;
                slopeSink = (float) Mth.clamp(getY() - ground, 0.0, 0.5);
                return rise;
            }
            double top = state.getCollisionShape(level(), pos).max(Direction.Axis.Y);
            if (top > 0.0) {
                slopeSink = (float) Mth.clamp(getY() - pos.getY() - top, 0.0, 0.5);
                return null;
            }
        }
        return null;
    }

    /** Client: how far under its hitbox's foot the body is drawn on a slope (blocks). */
    public float getSlopeSink(float partialTick) {
        return Mth.lerp(partialTick, slopeSinkO, slopeSink);
    }

    /** Client: how far the drawn body tilts head up on a slope (degrees; negative = head down). */
    public float getSlopePitch(float partialTick) {
        return Mth.lerp(partialTick, slopePitchO, slopePitch);
    }

    /** Client: how far the drawn body leans right side up on a slope (degrees). */
    public float getSlopeRoll(float partialTick) {
        return Mth.lerp(partialTick, slopeRollO, slopeRoll);
    }

    /** The surface the body is on: {@link Direction#DOWN} = a floor, {@link Direction#UP} = a ceiling, a horizontal direction = the wall on that side. */
    public Direction getSurface() {
        return Direction.from3DDataValue(entityData.get(DATA_SURFACE) & 7);
    }

    /** On a ceiling: the wall the head's direction is measured from (see {@link AntNavigator#getCeilingRef}). */
    private Direction getCeilingRef() {
        Direction ref = Direction.from3DDataValue(entityData.get(DATA_SURFACE) >> 3 & 7);
        return ref.getAxis().isHorizontal() ? ref : Direction.NORTH;
    }

    /** True while it holds still looking round with its head out of a doorway's mouth (see DoorwayMotion). */
    public boolean isPeeking() {
        return (entityData.get(DATA_POSE_FLAGS) & PEEKING) != 0;
    }

    /** Client: true while it is inside a channel (a termite tunnel): the body is drawn in the channel's middle. */
    public boolean isInChannel() {
        return (entityData.get(DATA_POSE_FLAGS) & IN_CHANNEL) != 0;
    }

    /** True while the drawn body tips over to its new surface slowly (over the rim of a doorway's mouth). */
    private boolean isTurningSlowly() {
        return (entityData.get(DATA_POSE_FLAGS) & TURNING_SLOWLY) != 0;
    }

    /** True while the body is on a wall or a ceiling. */
    public boolean isClimbing() {
        return getSurface() != Direction.DOWN;
    }

    // The body turns after the head smoothly, pivoting on its legs (the game's own rule snapped it round in jumps).
    @Override
    protected net.minecraft.world.entity.ai.control.BodyRotationControl createBodyControl() {
        return new com.antcolonies.entity.body.BodyTurn(this);
    }

    // Tells the game this entity is holding on to something (no falling while the navigator moves it along a surface).
    @Override
    public boolean onClimbable() {
        return isClimbing() || (!level().isClientSide && navigator.isAttached());
    }

    /**
     * Client: turns the drawn body a little toward the synced surface and heading, so it never snaps round. The tilt is
     * 0 on a floor, 90 upright on a wall and 180 upside down on a ceiling: going from a wall onto the ceiling the body
     * just tips on over, so it keeps the yaw of the wall it came up (on a ceiling the yaw and the heading both turn the
     * body round the vertical, so one can stand in for the other). Onto a wall facing the other way (over the top of a
     * thin wall, such as a chimney's rim) it first lies flat and then tips up onto the new wall, never spinning round
     * within the old one. Going over an outside edge (the top of a wall, the brink of a drop) the body is drawn across
     * the edge instead, from where it is ({@link EdgeOver}; 2026-10-16), and the usual turning takes over after.
     */
    private void turnBody() {
        bodyTiltO = bodyTilt;
        wallYawO = wallYaw;
        bodyHeadingO = bodyHeading;
        edgeShiftO = edgeShift;
        Direction surface = getSurface();
        float turn = isTurningSlowly() ? BODY_TURN_SPEED / 2.0F : BODY_TURN_SPEED;
        EdgeOver.Pose edge = overAnEdge();
        edgeFromTilt = edge != null ? edge.fromTilt() : Float.NaN;
        if (edge != null) {
            goOverEdge(edge, turn);
            return;
        }
        Vec3 lastShift = edgeShift;
        turnToSurface(surface, turn);
        fadeEdge(lastShift);
    }

    /** Client: the usual turning of the drawn body toward the synced surface and heading (see {@link #turnBody}). */
    private void turnToSurface(Direction surface, float turn) {
        if (surface != Direction.DOWN) {
            Direction wall = surface == Direction.UP ? getCeilingRef() : surface;
            float targetTilt = surface == Direction.UP ? 180.0F : 90.0F;
            if (!wallPose) {
                // Tipping up from the floor: start from how the body lay there (its body yaw of the last tick; this
                // tick's has already begun to turn toward the wall).
                wallPose = true;
                wallYaw = wall.toYRot();
                bodyHeading = Mth.wrapDegrees(wallYaw - floorYaw);
                bodyTilt = 0.0F;
                if (tickCount < 3) {
                    // Just loaded (or spawned) already on a wall or a ceiling: no tipping up, it is simply there.
                    bodyTilt = targetTilt;
                    bodyHeading = entityData.get(DATA_HEADING);
                }
                wallYawO = wallYaw;
                bodyHeadingO = bodyHeading;
                bodyTiltO = bodyTilt;
            }
            if (surface != Direction.UP && bodyTilt <= 90.0F && Math.abs(Mth.wrapDegrees(wall.toYRot() - wallYaw)) > 90.0F) {
                // Onto a wall facing the other way: lie flat first. Once it lies flat (this tick and the last), the
                // same pose is put as lying against the new wall (wall yaw and heading turned by the same amount), and
                // from the next tick it tips up onto it.
                if (bodyTilt <= 0.0F && bodyTiltO <= 0.0F) {
                    float shift = Mth.wrapDegrees(wall.toYRot() - wallYaw);
                    wallYaw += shift;
                    wallYawO += shift;
                    bodyHeading += shift;
                    bodyHeadingO += shift;
                } else {
                    bodyTilt = Math.max(0.0F, bodyTilt - turn);
                }
                return;
            }
            if (surface == Direction.UP) {
                // Keep the yaw it has; turn the heading so the head points the synced way.
                bodyHeading = approach(bodyHeading, entityData.get(DATA_HEADING) + Mth.wrapDegrees(wall.toYRot() - wallYaw), turn);
            } else {
                if (bodyTilt > 90.0F && Mth.wrapDegrees(wall.toYRot() - wallYaw) != 0.0F) {
                    // Coming off the ceiling onto another wall: take that wall's yaw, and turn the heading back by as
                    // much, which looks the same while the body is upside down.
                    float shift = Mth.wrapDegrees(wall.toYRot() - wallYaw);
                    wallYaw += shift;
                    wallYawO += shift;
                    bodyHeading -= shift;
                    bodyHeadingO -= shift;
                }
                wallYaw = approach(wallYaw, wall.toYRot(), turn);
                bodyHeading = approach(bodyHeading, entityData.get(DATA_HEADING), turn);
            }
            bodyTilt = bodyTilt < targetTilt ? Math.min(targetTilt, bodyTilt + turn)
                    : Math.max(targetTilt, bodyTilt - turn);
        } else if (wallPose) {
            // Tipping back onto the floor, going on the way the head pointed on the wall (2026-10-16, seen in the
            // climbing film): on a wall the game's yaw faces the wall, so one coming down head first would land facing
            // back into it and swing round as it walked off. This side's yaw is put where the drawn body goes on; the
            // game's own turns from there as usual.
            float onward = wallYaw - bodyHeading;
            setYRot(onward);
            yRotO = onward;
            yBodyRot = onward;
            yBodyRotO = onward;
            yHeadRot = onward;
            yHeadRotO = onward;
            bodyTilt = Math.max(0.0F, bodyTilt - turn);
            bodyHeading = approach(bodyHeading, wallYaw - yBodyRot, turn);
            if (bodyTilt <= 0.0F && Math.abs(Mth.wrapDegrees(bodyHeading - (wallYaw - yBodyRot))) < 1.0F) {
                wallPose = false;
            }
        }
        if (!wallPose) {
            floorYaw = yBodyRot;
        }
    }

    private static float approach(float from, float to, float speed) {
        return from + Mth.clamp(Mth.wrapDegrees(to - from), -speed, speed);
    }

    /**
     * Client: the pose across an outside edge it is going over now, or round the inside corner at a wall's foot (see
     * {@link EdgeOver}), or null. Not in a channel,
     * over a doorway's rim (those tip over their own way) or peeking out of one.
     */
    @Nullable
    private EdgeOver.Pose overAnEdge() {
        if (tickCount < 3 || isInChannel() || isTurningSlowly() || isPeeking()) {
            return null;
        }
        EdgeOver.Pose edge = EdgeOver.find(level(), position(), getBbWidth(), getBbHeight(), getSurface(),
                entityData.get(DATA_HEADING), getYRot(), climb, drawScale / 16.0, drawLift, drawIntoWall);
        if (edge != null) {
            return edge;
        }
        // or round an inside corner, the foot of a wall (see EdgeOver.findCorner)
        double dx = getX() - xo;
        double dz = getZ() - zo;
        double going = Math.sqrt(dx * dx + dz * dz), yaw = Math.toRadians(getYRot());
        if (settlesOnSlopes() && !wallPose && getSurface() == Direction.DOWN && dz * Math.cos(yaw) - dx * Math.sin(yaw) < 0.9 * going) {
            return null; // (a broad one sidling to her place with a wall before her does not go up it: she once stood up there in one tick)
        }
        return EdgeOver.findCorner(level(), position(), getBbWidth(), getBbHeight(), getSurface(),
                entityData.get(DATA_HEADING), getYRot(), climb, drawScale / 16.0, drawLift, drawIntoWall,
                wallPose ? Direction.fromYRot(wallYaw) : null, bodyHeading, dx * dx + dz * dz > 1.0E-5);
    }

    /** Client: draws the body across the edge, as {@link EdgeOver} has it. */
    private void goOverEdge(EdgeOver.Pose edge, float turn) {
        float yaw = edge.wall().toYRot();
        if (!wallPose) {
            // From the floor (the brink of a drop ahead): begin from how the body lay there.
            wallPose = true;
            wallYaw = yaw;
            bodyHeading = Mth.wrapDegrees(yaw - floorYaw);
            wallYawO = wallYaw;
            bodyHeadingO = bodyHeading;
            bodyTiltO = edge.tilt();
        } else {
            // Another wall (lying flat on top of a thin wall, now over its far side): the same look, measured from it.
            float shift = Mth.wrapDegrees(yaw - wallYaw);
            wallYaw += shift;
            wallYawO += shift;
            bodyHeading += shift;
            bodyHeadingO += shift;
        }
        bodyHeading = approach(bodyHeading, edge.heading(), turn);
        bodyTilt = edge.tilt();
        edgeShift = edge.shift();
        edgeFading = false;
    }

    /**
     * Client: after the edge pose, the usual pose takes over. Leaving it at either end of the edge they agree; leaving it
     * part way (it turned away from the edge, or the navigator put it on a doorway's rim) what is left of the edge pose's
     * shift fades out over a few ticks, so the body never jumps.
     */
    private void fadeEdge(@Nullable Vec3 lastShift) {
        if (lastShift == null) {
            return;
        }
        Vec3 usual = usualDrawShift();
        if (usual == null) {
            edgeShift = null;
            edgeFading = false;
            return;
        }
        edgeLeft = edgeFading ? edgeLeft.scale(0.5) : lastShift.subtract(usual);
        edgeFading = true;
        if (edgeLeft.lengthSqr() < 1.0E-5) {
            edgeShift = null;
            edgeFading = false;
        } else {
            edgeShift = usual.add(edgeLeft);
        }
    }

    /**
     * Client: where the usual pose draws the middle of the feet, from the insect's position (blocks, world axes): on a
     * wall lifted up it and pushed in toward it as far as it has tipped up (see {@code AntRenderer}); null where that is
     * not worked out here (on a ceiling, in a channel).
     */
    @Nullable
    private Vec3 usualDrawShift() {
        if (!wallPose) {
            return Vec3.ZERO;
        }
        if (bodyTilt > 90.0F || isInChannel()) {
            return null;
        }
        double share = bodyTilt / 90.0;
        double yaw = wallYaw * Mth.DEG_TO_RAD;
        double into = drawIntoWall * share;
        return new Vec3(-Math.sin(yaw) * into, drawLift * share, Math.cos(yaw) * into);
    }

    /**
     * Client: where the middle of the drawn body's feet is put from its position while it goes over an outside edge
     * (blocks, world axes; see {@link EdgeOver}), or null in the usual pose.
     */
    @Nullable
    public Vec3 getEdgeShift(float partialTick) {
        if (edgeShift == null) {
            return null;
        }
        return edgeShiftO == null ? edgeShift : edgeShiftO.lerp(edgeShift, partialTick);
    }

    /** Client: whether the body is drawn by the wall angles below (on a wall, or tipping onto or off one). */
    public boolean isInWallPose() {
        return wallPose;
    }

    /** Client: how far the body is tipped up onto the wall, 0 (floor) to 90 (upright on the wall) to 180 (upside down on a ceiling). */
    public float getBodyTilt(float partialTick) {
        return Mth.lerp(partialTick, bodyTiltO, bodyTilt);
    }

    /** Client: the yaw of the wall the body faces. */
    public float getWallYaw(float partialTick) {
        return Mth.lerp(partialTick, wallYawO, wallYaw);
    }

    /** Client: where the head points within the wall (0 up, 180 down, +90 to its left). */
    public float getBodyHeading(float partialTick) {
        return Mth.lerp(partialTick, bodyHeadingO, bodyHeading);
    }

    // Ants are light enough to survive any fall (needed for the deep shaft).
    @Override
    public boolean causeFallDamage(float fallDistance, float multiplier, DamageSource source) {
        return false;
    }

    @Nullable
    public UUID getColonyId() {
        return colonyId;
    }

    protected void setColonyId(@Nullable UUID colonyId) {
        this.colonyId = colonyId;
    }

    /**
     * The raid test bench's labels ({@link com.antcolonies.watch.Labels}) are custom names shown for a while; they are
     * never saved (only insects with no name of their own are labelled).
     */
    @Override
    public CompoundTag saveWithoutId(CompoundTag tag) {
        CompoundTag saved = super.saveWithoutId(tag);
        if (!level().isClientSide && com.antcolonies.watch.Labels.isLabelled(getUUID())) {
            saved.remove("CustomName");
            saved.remove("CustomNameVisible");
        }
        return saved;
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        if (colonyId != null) {
            tag.putUUID("ColonyId", colonyId);
        }
        if (grownUpAt != AGE_NOT_SET) {
            tag.putLong("GrownUpAt", grownUpAt);
        }
        // What the ant holds in its mandibles, so nothing is lost when the world is saved and loaded again: the job that
        // carries it picks it up again after the reload (each one carries on when the ant already holds its load).
        // Each row writes its own save words, the same as before the one slot (CarriedBlock, CarriedSeed, FoodInCrop,
        // CarryingEgg, CarryingCorpse), so loads carried in a world saved before it are still held.
        CarriedLoad load = getLoad();
        if (!load.isEmpty()) {
            load.kind().write(tag, load, registryAccess());
        }
        if (stingsTaken > 0) {
            tag.putInt("StingsTaken", stingsTaken);
        }
        if (paralysedAt != NOT_PARALYSED) {
            tag.putLong("ParalysedAt", paralysedAt);
        }
        if (venomAt != NO_VENOM) {
            tag.putLong("VenomAt", venomAt);
        }
        if (lostLegs() != 0) {
            tag.putByte("LostLegs", (byte) lostLegs());
            tag.putLong("LostLegAt", lostLegAt);
        }
        clamp.save(tag);
        wounds.save(tag);
        if (clampingOnId != null) {
            tag.putUUID("ClampingOn", clampingOnId);
        }
        if (!Float.isNaN(boldness)) {
            tag.putFloat("Boldness", boldness);
            tag.putFloat("Curiosity", curiosity);
            tag.putFloat("Restlessness", restlessness);
        }
        // The wall or ceiling it holds on to (or the channel it is in), so after a reload it is still there instead of
        // dropping to the bottom.
        Foothold hold = navigator.getHold();
        if (hold != null) {
            tag.putLong("HoldCell", hold.cell().asLong());
            tag.putByte("HoldSurface", (byte) hold.surface().get3DDataValue());
            tag.putBoolean("HoldChannel", hold.isChannel());
            if (hold.isWay()) {
                tag.putInt("HoldSpot", hold.spot());
            }
            tag.putFloat("HoldHeading", navigator.getHeading());
            com.antcolonies.nav.TunnelWalk.Pose held = navigator.getTunnelPose();
            if (held != null) {
                net.minecraft.nbt.ListTag way = new net.minecraft.nbt.ListTag();
                for (double each : new double[] {held.forward().x, held.forward().y, held.forward().z, held.up().x, held.up().y, held.up().z}) {
                    way.add(net.minecraft.nbt.DoubleTag.valueOf(each));
                }
                tag.put("HoldBody", way);
            }
        }
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        applyBodySize();
        if (tag.hasUUID("ColonyId")) {
            colonyId = tag.getUUID("ColonyId");
        }
        grownUpAt = tag.contains("GrownUpAt") ? tag.getLong("GrownUpAt") : AGE_NOT_SET;
        entityData.set(DATA_LOAD, LoadKind.readFrom(tag, registryAccess()));
        stingsTaken = tag.getInt("StingsTaken");
        paralysedAt = tag.contains("ParalysedAt") ? tag.getLong("ParalysedAt") : NOT_PARALYSED;
        venomAt = tag.contains("VenomAt") ? tag.getLong("VenomAt") : paralysedAt != NOT_PARALYSED ? paralysedAt : NO_VENOM;
        entityData.set(DATA_LOST_LEGS, (byte) (tag.getByte("LostLegs") & 0x3F));
        lostLegAt = tag.contains("LostLegAt") ? tag.getLong("LostLegAt") : Long.MIN_VALUE;
        clamp.load(tag);
        wounds.load(tag);
        if (tag.hasUUID("ClampingOn")) {
            clampingOnId = tag.getUUID("ClampingOn");
            noPhysics = true;
            setNoGravity(true);
            entityData.set(DATA_CLAMPING, true);
        }
        loadedFromSave = true;
        if (tag.contains("Boldness")) {
            boldness = tag.getFloat("Boldness");
            curiosity = tag.getFloat("Curiosity");
            restlessness = tag.getFloat("Restlessness");
        }
        if (tag.contains("HoldCell") && tag.contains("HoldSurface")) {
            BlockPos cell = BlockPos.of(tag.getLong("HoldCell"));
            navigator.restoreHold(tag.contains("HoldSpot") ? Foothold.way(cell, tag.getInt("HoldSpot"))
                    : new Foothold(cell, Direction.from3DDataValue(tag.getByte("HoldSurface")), tag.getBoolean("HoldChannel")), tag.getFloat("HoldHeading"));
            net.minecraft.nbt.ListTag way = tag.getList("HoldBody", net.minecraft.nbt.Tag.TAG_DOUBLE);
            if (way.size() == 6) {
                org.joml.Vector3d forward = new org.joml.Vector3d(way.getDouble(0), way.getDouble(1), way.getDouble(2));
                org.joml.Vector3d up = new org.joml.Vector3d(way.getDouble(3), way.getDouble(4), way.getDouble(5));
                if (Math.abs(forward.length() - 1) < 0.01 && Math.abs(up.length() - 1) < 0.01 && Math.abs(forward.dot(up)) < 0.01) {
                    navigator.restoreTunnelPose(forward, up);
                }
            }
        }
    }

    // Colony members never despawn.
    @Override
    public boolean removeWhenFarAway(double distanceToClosestPlayer) {
        return false;
    }

    // Colony members don't push each other.
    @Override
    public boolean isPushable() {
        return false;
    }

    // Nor does an insect push anything else: the game's own push looked for mobs in every insect's box on every tick,
    // and shoved animals and players an insect stood in (review R2-31).
    @Override
    protected void pushEntities() {
    }

    /**
     * The insect's three animation players (see {@link AntAnimationController}), each moving its own bones: the body and
     * legs at the pace of its steps, the head and antennae at the insect's own pace, and the little extras (none yet:
     * added last, so it would win on the bones its clip moves). Whole-body work such as cleaning the antennae is played
     * by both the body and the head player at once, at the speed it was made.
     */
    public static final String BODY_PLAYER = "body";
    public static final String HEAD_PLAYER = "head";
    public static final String EXTRA_PLAYER = "extra";

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AntAnimationController<>(this, BODY_PLAYER, 3, this::animateBody, AntAnimationController.BODY_BONES));
        controllers.add(new AntAnimationController<>(this, HEAD_PLAYER, 3, this::animateHead, AntAnimationController.HEAD_BONES));
        controllers.add(new AntAnimationController<>(this, EXTRA_PLAYER, 3, state -> PlayState.STOP, AntAnimationController.ALL_BONES));
    }

    /** Lying paralysed by a hunter's sting (M8 step 2b): the clip of every insect that can be stung so. */
    // Felled: it flips onto its back (paralysed_fall, M8 fight polish, round A), then lies twitching (paralysed).
    private static final RawAnimation PARALYSED_CLIP = RawAnimation.begin().thenPlay("paralysed_fall").thenLoop("paralysed");
    // Clamped on to a foe's leg and dragged (M8 step 2c): jaws locked, legs scrabbling.
    private static final RawAnimation CLAMP_HOLD = RawAnimation.begin().thenLoop("clamp_hold");
    // With a foe clamped on a leg: dragging it (one walk per leg held), and standing, twisting round to bite at it.
    private static final Map<Integer, RawAnimation> CLAMPED_WALKS = new HashMap<>();
    private static final RawAnimation CLAMP_TWIST_L = RawAnimation.begin().thenLoop("clamp_twist_l");
    private static final RawAnimation CLAMP_TWIST_R = RawAnimation.begin().thenLoop("clamp_twist_r");
    /** The attack clips, by name (made once each). */
    private static final Map<String, RawAnimation> STRIKE_CLIPS = new HashMap<>();

    /** Clips asked for by the in-game camera, by name (made once each). */
    private static final Map<String, RawAnimation> FILM_CLIPS = new HashMap<>();

    /**
     * For the in-game camera ({@code client/FilmDirector}, development only): an insect named {@code film:<clip>} plays
     * only that clip, looping, so the camera can film any animation on a still insect. Null for every other insect.
     */
    @Nullable
    private RawAnimation filmClip() {
        Component name = getCustomName();
        if (name == null) {
            return null;
        }
        String text = name.getString();
        return text.startsWith("film:") ? FILM_CLIPS.computeIfAbsent(text.substring(5), c -> RawAnimation.begin().thenLoop(c)) : null;
    }

    /** For the in-game camera's walker (development only): takes away every goal, so only the camera tells it where to go. */
    public void forgetGoalsForFilm() {
        goalSelector.removeAllGoals(goal -> true);
        targetSelector.removeAllGoals(goal -> true);
    }

    /** For the in-game camera's log (development only): the drawn body this tick, on one line. */
    public String filmReport() {
        return String.format(java.util.Locale.ROOT,
                "pos %.3f %.3f %.3f surface %s yaw %.1f heading %.1f tilt %.1f walk %.4f moved %.4f turn %.2f turning %b waist %.1f %.1f front %.1f %.1f",
                getX(), getY(), getZ(), getSurface(), yBodyRot, bodyHeading, bodyTilt, walkSpeed, moved, turnSpeed, turning,
                spine.pitch(0, 1.0F), spine.yaw(0, 1.0F), spine.frontPitch(), spine.frontYaw())
                + (edgeShift == null ? " edge -" : String.format(java.util.Locale.ROOT, " edge %.3f %.3f %.3f", edgeShift.x, edgeShift.y, edgeShift.z));
    }

    /**
     * The lane it walks in, from -1 (its left) to 1 (its right); {@code own}: the one it was born with. An insect on a trail
     * used both ways may keep to one side instead.
     */
    public double lane(double own) {
        return own;
    }

    /**
     * Server: it meets this one head on in a tunnel dug by cubes, their feelers about to touch ({@code nav/TunnelWalk}). How
     * long it stops for that (ticks), if nobody else is near ({@code quiet}); 0: it goes by.
     */
    public int greetInPassing(AbstractAntEntity other, boolean quiet) {
        return 0;
    }

    /** A clip only its head and feelers play, over whatever the legs do, or null. */
    @Nullable
    protected RawAnimation headClip() {
        return null;
    }

    /** An animation this insect plays instead of walking or standing (a soldier's head bang), or null. */
    @Nullable
    protected RawAnimation specialAnimation() {
        return null;
    }

    /**
     * A clip both the body and the head play whole, at the speed it was made, instead of their usual ones: the camera's
     * clip, a special one (a soldier's head bang) or the look round out of a doorway's mouth. Null for none.
     */
    @Nullable
    private RawAnimation wholeBodyClip() {
        RawAnimation film = filmClip();
        if (film != null) {
            return film;
        }
        if (isParalysed()) {
            return PARALYSED_CLIP;
        }
        if (isClampingOn() && hasClampClips()) {
            return CLAMP_HOLD;
        }
        if (getVehicle() instanceof AbstractAntEntity && hasRescueClips()) {
            return CARRIED; // M8 step 5: carried home by a nestmate
        }
        String strike = entityData.get(DATA_STRIKE);
        if (!strike.isEmpty()) {
            return STRIKE_CLIPS.computeIfAbsent(strike, c -> RawAnimation.begin().thenPlay(c));
        }
        RawAnimation special = specialAnimation();
        if (special != null) {
            return special;
        }
        return isPeeking() ? PEEK : null;
    }

    /**
     * The body player: the walk with its legs in step with the ground (the walk for its speed; on hot ground the tall
     * walk), stepping round to turn, asleep, or standing about at the insect's own pace.
     */
    private PlayState animateBody(AnimationState<AbstractAntEntity> state) {
        AntAnimationController<?> player = (AntAnimationController<?>) state.getController();
        RawAnimation whole = wholeBodyClip();
        if (whole != null) {
            player.transitionLength(3);
            player.playAt(1.0);
            return state.setAndContinue(whole);
        }
        turnReach = player.turnReach(TURN_R);
        RawAnimation clip = usualClip();
        RawAnimation lostWalk = clip == WALK || clip == WALK_HOT ? lostWalk() : null;
        if (lostWalk != null) {
            clip = lostWalk; // one walk for every speed with legs gone (M8 step 2d)
        } else if (clip == WALK) {
            clip = player.gearFor(WALKS, WALK, walkSpeed);
        }
        settleInto(player, clip);
        if (WALKS.contains(clip) || clip == WALK_HOT || clip == lostWalk || CLAMPED_WALKS.containsValue(clip)) {
            player.keepPace(walkSpeed, walkRateWithoutStride());
        } else if (clip == TURN_R || clip == TURN_L) {
            player.keepTurn(turnSpeed);
        } else if (isMadeSpeed(clip)) {
            player.playAt(1.0);
        } else {
            player.playAt(ownPace(0));
        }
        return state.setAndContinue(clip);
    }

    /**
     * With a living foe clamped on a leg and all six legs (M8 step 2c): dragging it, or standing, twisting round to bite
     * at it. Null otherwise (with legs gone it plays the walk for those, the foe dragged along all the same).
     */
    @Nullable
    private RawAnimation clampedClip() {
        int leg = clampedLegLiving();
        if (leg < 0 || !hasClampClips() || lostLegs() != 0) {
            return null;
        }
        if (walking) {
            return CLAMPED_WALKS.computeIfAbsent(leg, l -> RawAnimation.begin().thenLoop("walk_clamped_" + LostLegs.LEGS.get(l)));
        }
        return leg % 2 == 0 ? CLAMP_TWIST_L : CLAMP_TWIST_R;
    }

    /** The walk of its model for the legs it has lost ({@link LostLegs#walkClip}), or null with all six. */
    @Nullable
    private RawAnimation lostWalk() {
        String name = LostLegs.walkClip(lostLegs());
        return name == null ? null : LOST_WALKS.computeIfAbsent(name, c -> RawAnimation.begin().thenLoop(c));
    }

    /**
     * The head player: the same clip as the body (its head, mandibles and antennae), but always at the insect's own pace,
     * so the antennae sweep at their own speed however fast the legs go.
     */
    private PlayState animateHead(AnimationState<AbstractAntEntity> state) {
        AntAnimationController<?> player = (AntAnimationController<?>) state.getController();
        RawAnimation whole = wholeBodyClip();
        if (whole != null) {
            player.transitionLength(3);
            player.playAt(1.0);
            return state.setAndContinue(whole);
        }
        RawAnimation clip = activityClip();
        if (clip == null) {
            clip = noticingClip(true);
        }
        if (clip == null && hasFullMandibles() && !isAsleep()) {
            clip = carryClip();
        }
        if (clip == null) {
            clip = usualClip();
        }
        settleInto(player, clip);
        player.playAt(isMadeSpeed(clip) ? 1.0 : ownPace(1));
        return state.setAndContinue(clip);
    }

    /**
     * What the body and the head play when nothing special is going on: walking or standing, hot or not, asleep,
     * stepping round to turn, or standing still noticing something.
     */
    private RawAnimation usualClip() {
        if (isAsleep()) {
            return twitching ? SLEEP_TWITCH : SLEEP;
        }
        RawAnimation work = activityClip();
        if (work != null) {
            return work;
        }
        if (turning) {
            return turnSpeed > 0.0 ? TURN_R : TURN_L;
        }
        RawAnimation clamped = clampedClip();
        if (clamped != null) {
            return clamped;
        }
        RawAnimation noticing = walking ? null : noticingClip(false);
        if (noticing != null) {
            return noticing;
        }
        if (isOnHotGround()) {
            return walking ? WALK_HOT : IDLE_HOT;
        }
        return walking ? WALK : IDLE;
    }

    /**
     * The clip for what it is noticing, or null for none. The head keeps it while the legs walk ({@code head}: a bold ant
     * walking closer with its antennae out, a shy one backing off with its jaws open).
     */
    @Nullable
    private RawAnimation noticingClip(boolean head) {
        RawAnimation own = head ? headClip() : null;
        if (own != null) {
            return own;
        }
        return switch (getNoticing()) {
            case NOTICE_LOOK -> LOOK;
            case NOTICE_WARY -> LOOK_WARY;
            case NOTICE_FREEZE -> head || !walking ? FREEZE : null;
            default -> null;
        };
    }

    /** The clip for the body work it is doing (cleaning an antenna, digging), or null for none (or no such clips). */
    @Nullable
    private RawAnimation activityClip() {
        return switch (getActivity()) {
            case ACTIVITY_GROOM_L -> hasGroomClips() ? GROOM_L : null;
            case ACTIVITY_GROOM_R -> hasGroomClips() ? GROOM_R : null;
            case ACTIVITY_GROOM_BOTH -> hasGroomClips() ? GROOM_BOTH : null;
            case ACTIVITY_ALLOGROOM -> hasGroomClips() ? GROOM_NESTMATE : null;
            case ACTIVITY_GLAND_DAB -> hasRescueClips() ? GLAND_DAB : hasGroomClips() ? GROOM_NESTMATE : null;
            case ACTIVITY_DIG -> hasWorkClips() ? DIG : null;
            default -> null;
        };
    }

    /**
     * Whether its animation file has the cleaning clips (groom_antenna_l, _r, _both, and groom_nestmate where its species
     * cleans nestmates): every model with the work clips, and (M8 step 3Q) the Matabele and the termites, which have the
     * cleaning clips but not the digging and carrying ones.
     */
    protected boolean hasGroomClips() {
        return hasWorkClips();
    }

    /**
     * Whether its animation file has the work clips (cleaning, digging, carrying): the ant model's does (made by
     * tools/ant_models.py); the termites' do not yet, so they keep their usual clips while they work. (Turning on the
     * spot goes by its own clip's reach note, {@link #turnReach}.)
     */
    protected boolean hasWorkClips() {
        return false;
    }

    /**
     * What the head plays over the walk while the jaws hold something: the model's "carry" when it has the work clips,
     * else nothing. A species may pick by its load (M8 step 3c: the Matabele hold a stack of termites high, one or two
     * lower).
     */
    @Nullable
    protected RawAnimation carryClip() {
        return hasWorkClips() ? CARRY : null;
    }

    /** Whether this clip plays at the speed it was made (a piece of work played once), not at the insect's own pace. */
    private static boolean isMadeSpeed(RawAnimation clip) {
        return clip == GROOM_L || clip == GROOM_R || clip == GROOM_BOTH || clip == GROOM_NESTMATE;
    }

    /**
     * Into a nap and out of it the pose blends slowly (a real ant settles down and gets up), into a look and out of it a
     * little faster; otherwise quickly.
     */
    private static void settleInto(AntAnimationController<?> player, RawAnimation clip) {
        RawAnimation now = player.getCurrentRawAnimation();
        boolean napping = clip == SLEEP || clip == SLEEP_TWITCH || now == SLEEP || now == SLEEP_TWITCH;
        boolean looking = clip == LOOK || clip == LOOK_WARY || clip == FREEZE || now == LOOK || now == LOOK_WARY || now == FREEZE;
        boolean working = isMadeSpeed(clip) || isMadeSpeed(now);
        player.transitionLength(napping ? SETTLE_TICKS : looking ? LOOK_SETTLE_TICKS : working ? GROOM_SETTLE_TICKS : 3);
    }

    /**
     * Client: how much the head is turned toward what it looks at (0 to 1; see {@code client.InsectModel}): it eases in
     * when the insect starts looking at a player and out when it stops, so the head never snaps.
     */
    private float lookWeight;
    private float lookWeightO;

    private void tickLookWeight() {
        lookWeightO = lookWeight;
        byte noticing = getNoticing();
        boolean turnsHead = (noticing == NOTICE_LOOK || noticing == NOTICE_WARY) && !isClimbing();
        lookWeight = approach(lookWeight, turnsHead ? 1.0F : 0.0F, 0.2F);
    }

    /** Client: how much the head turns toward what it looks at, this frame (0 to 1). */
    public float getLookWeight(float partialTick) {
        return Mth.lerp(partialTick, lookWeightO, lookWeight);
    }

    /**
     * Client: a nap is lying still, then a short bout of antenna twitches (the "rapid antennal movement" of sleeping ants,
     * Cassill et al. 2009), by turns: still stretches of 15 to 25 seconds, twitch bouts of 6 (one play of the twitch
     * clip; my picks, to confirm). The ticks left of the present stretch, whether it is a twitch bout, and whether a nap
     * is under way.
     */
    private int napTicks;
    private boolean twitching;
    private boolean dozing;
    private static final int TWITCH_TICKS = 120;

    private void tickNap() {
        if (!isAsleep()) {
            dozing = false;
            twitching = false;
            return;
        }
        if (!dozing) {
            dozing = true;
            twitching = false;
            napTicks = 300 + getRandom().nextInt(201);
        } else if (--napTicks <= 0) {
            twitching = !twitching;
            napTicks = twitching ? TWITCH_TICKS : 300 + getRandom().nextInt(201);
        }
    }

    /**
     * How fast a walk without a stride note plays (today's termite walks, not made by the motion library yet): the old
     * guess from the speed, so their legs roughly keep up.
     */
    private double walkRateWithoutStride() {
        if (isClimbing()) {
            // The legs keep pace with the body: slower when it climbs slowly (poking its head out of a chimney).
            return Mth.clamp(walkSpeed / CLIMB_STEP * 1.5, 0.4, 1.5);
        }
        return Math.max(0.6, Math.min(walkSpeed * 4.0, 1.0) * 6.0);
    }

    /**
     * This insect's own pace for what is not tied to its steps (standing about, the head and antennae): 0.88 to 1.12
     * times as made, the same all its life (from its id; {@code which} picks one of several), so no two insects move in
     * step (my pick, to confirm).
     */
    private double ownPace(int which) {
        long bits = getUUID().getMostSignificantBits() >>> (which * 16) & 0xFFFF;
        return 0.88 + 0.24 * bits / 65535.0;
    }

    /** Client: how far it moves a tick (blocks; along a wall too while climbing), smoothed over a few ticks. */
    private double walkSpeed;
    /** Client: whether it is walking (its legs step), from {@link #walkSpeed}, with a gap so it never flickers between. */
    private boolean walking;
    /** Client: how big the renderer draws it (its scale), for the stride (set by {@code AntRenderer}). */
    private float drawScale = 1.0F;
    /** Client: the renderer's climbing lift and push into a wall (blocks; set by {@code AntRenderer}). */
    private double drawLift;
    private double drawIntoWall;
    /** Client: its body's climbing numbers and its spine's pieces (its body plan's; set by {@code AntRenderer}). */
    private BodyPlans.Climb climb = BodyPlans.WORKER_CLIMB;
    private List<BodyPlans.Piece> rear = List.of(BodyPlans.WORKER_WAIST);
    /** Walking starts above this speed and stops below the lower one (blocks a tick; my picks, to confirm). */
    private static final double START_WALKING = 0.008;
    private static final double STOP_WALKING = 0.004;
    /** Client: how far it moved this tick (blocks; along a wall too while climbing). */
    private double moved;
    /** Client: how fast the drawn body turns (degrees a tick, positive to the right), smoothed like {@link #walkSpeed}. */
    private double turnSpeed;
    /**
     * Client: whether its legs step round to turn where it stands (2026-10-16, the review's third fix): real ants step
     * to turn, their feet never skate round. It steps when the body turns faster than {@link #START_TURNING} (until it
     * is below {@link #STOP_TURNING}) and the turn moves the feet more than walking does (curving while walking, the walk
     * steps). Not on hot ground (the tall stance has no turning clip). Any model whose file has the turning clips (the
     * ant's, and the termites' since 2026-10-18).
     */
    private boolean turning;
    /** Degrees a tick (40 and 20 a second; my picks, to confirm). */
    private static final double START_TURNING = 2.0;
    private static final double STOP_TURNING = 1.0;
    /**
     * Client: how far the outer feet of its model stand from the body's middle while turning (model units), from the
     * turning clip's {@code reach} note (each model's own legs); NaN until the model is known, or if it has no turning clip.
     */
    private double turnReach = Double.NaN;

    /**
     * Client, once a tick: how fast it moves, for the legs (see {@link AntAnimationController}). On a floor only its
     * movement over the ground counts (a falling ant does not walk); on a wall or a ceiling its movement along it.
     */
    private void measureWalk() {
        double dx = getX() - xo;
        double dy = isClimbing() || tunnelPose.isActive() ? getY() - yo : 0.0;
        double dz = getZ() - zo;
        moved = Math.sqrt(dx * dx + dy * dy + dz * dz);
        walkSpeed += (moved - walkSpeed) * 0.4;
        walking = walkSpeed > (walking ? STOP_WALKING : START_WALKING);
        // Turning: the drawn body's turn this tick (right is a growing body yaw on a floor; on a wall the heading grows
        // turning left). Its feet step round when the turn would move them over the ground faster than the walk does.
        double turned = tunnelPose.isActive() ? tunnelPose.turned()
                : wallPose ? -Mth.wrapDegrees(bodyHeading - bodyHeadingO) : Mth.wrapDegrees(yBodyRot - yBodyRotO);
        turnSpeed += (turned - turnSpeed) * 0.4;
        double feet = Math.abs(turnSpeed) * Mth.DEG_TO_RAD * turnReach / 16.0 * drawScale;
        turning = !Double.isNaN(turnReach) && !isOnHotGround() && feet > walkSpeed
                && Math.abs(turnSpeed) > (turning ? STOP_TURNING : START_TURNING);
    }

    /** Client: whether it is drawn with its model's far look just now ({@code InsectModel.pickLook}). */
    private boolean farLook;

    /** Client: whether it is drawn with the far model (fewer boxes, the same bones), set by the renderer each frame. */
    public boolean isFarLook() {
        return farLook;
    }

    public void setFarLook(boolean far) {
        farLook = far;
    }

    /** Client: what the drawing code keeps for it between frames (its last pose, {@code client/PoseMemory}). */
    private Object drawMemory;

    public Object getDrawMemory() {
        return drawMemory;
    }

    public void setDrawMemory(Object memory) {
        drawMemory = memory;
    }

    /** Client: how big the renderer draws it (1 = the model's own size). */
    public float getDrawScale() {
        return drawScale;
    }

    /** Client: set by the renderer each frame (its scale), so the stride is known in blocks. */
    public void setDrawScale(float scale) {
        drawScale = scale;
    }

    /**
     * Client: set by the renderer each frame, how far its climbing pose lifts the drawn body up a wall and pushes it in
     * toward it (blocks), for drawing it over an edge ({@link EdgeOver}).
     */
    public void setClimbPose(double lift, double intoWall) {
        drawLift = lift;
        drawIntoWall = intoWall;
    }

    /**
     * Client: set by the renderer each frame, the body plan of the model it is drawn with (null: none, the worker's
     * numbers), for the waist's bend and for drawing it over an edge.
     */
    public void setBodyPlan(@Nullable BodyPlans.Plan plan) {
        climb = plan != null ? plan.climb() : BodyPlans.WORKER_CLIMB;
        rear = plan != null && !plan.spine().isEmpty() ? plan.spine() : List.of(BodyPlans.WORKER_WAIST);
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return cache;
    }
}
