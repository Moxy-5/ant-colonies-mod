package com.antcolonies.savanna.animal;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import javax.annotation.Nullable;

import org.joml.Quaternionf;

import com.antcolonies.entity.body.BlockMoves;
import com.antcolonies.savanna.bee.Hive;
import com.antcolonies.savanna.bee.HiveBook;
import com.antcolonies.savanna.bee.HiveDefence;
import com.antcolonies.savanna.bee.HiveSlots;
import com.antcolonies.savanna.bee.HiveSmoke;
import com.antcolonies.savanna.block.AcaciaTrunkBlock;
import com.antcolonies.savanna.block.bush.RaisinBushBlock;
import com.antcolonies.savanna.block.hive.CavityHiveBlock;
import com.antcolonies.savanna.block.hive.HiveBlock;
import com.antcolonies.savanna.block.hive.HiveModels;
import com.antcolonies.savanna.block.hive.HiveStage;
import com.antcolonies.savanna.block.hole.TreeHoleBlock;
import com.antcolonies.savanna.block.lily.RiverLilyBlock;
import com.antcolonies.savanna.registry.SavannaSounds;
import com.antcolonies.savanna.registry.TreeBlocks;
import com.antcolonies.savanna.tree.TreeHoles;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.entity.EntityTypeTest;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.RawAnimation;

/**
 * The death's-head hawk moth (Neon's prey batch 2, {@code docs/plans/prey-batch-2-game.md} step 4, "my picks" there; Neon's
 * card {@code docs/handoff/deaths_head_hawk_moth.md}): a big night moth, fun first, inspired by the real
 * <i>Acherontia atropos</i>.
 *
 * <p>By day it clings head up to tree bark ({@code idle_perch} turned onto the bark, as a bee clings to its comb). From
 * dusk it flies: to a light it senses (it circles it, then rests by it), into a wild hive once a night for honey (the bees
 * let it be; now and then they sting it to death inside), to open river lilies' nectar, ripe raisin fruit and living
 * acacias' sap, hovering with its tongue out ({@code feed_sip}); after a few feeds it rests. Disturbed resting, it throws
 * up its wings, flashes its yellow hind wings and squeaks ({@code threat_squeak}), then flies off. At 4:30 it flies to a
 * day roost: a free tree hole within {@link #REACH_HOLE} blocks (the tree holes' plan {@code docs/plans/tree-holes.md},
 * step 5), else the nearer of bark and a crown's leaves, hanging belly up under them ({@link #underLeaf}). At a hole it lands on the lip under the opening, climbs over onto the sill and walks in, flutters
 * into the dark and rests on the chamber's back wall, head up, its back (the skull) to the opening, drawn a little dimmer
 * there; every way of leaving goes back out over the sill ({@link #wayOut}). A day moth the world puts on bark near a
 * free hole is set in it.
 *
 * <p>It never walks on routes (no gait): its phases place it every tick (no physics while it lives, as the dragonfly), flown
 * along a {@link HoverFlight}; its only walk is the crawl into a hive. On what it sits on it is drawn turned as it clings
 * there ({@link #surface}); in the air along its heading.
 */
public class DeathsHeadHawkMothEntity extends SmallCreature {
    /** Neon's drawn scale (0.34 blocks long, 0.60 across its wings). */
    public static final float MODEL_SCALE = 0.150F;
    /** Its two coats: the Classic Savanna and the Midnight Obsidian. */
    public static final String[] COATS = {"", "_midnight"};
    public static final int CLASSIC = 0, MIDNIGHT = 1;
    /** One in this many wears the Midnight Obsidian (Neon's card: about 1 in 4). */
    static final int MIDNIGHT_ONE_IN = 4;

    public static final byte SQUEAK_IN = 1, SQUEAK = 2, SQUEAK_OUT = 3, TAKEOFF = 4, HOVER = 5, SIP = 6, CRUISE = 7, LAND = 8,
            WALK = 9;
    static final String[] CLIPS = {"idle_perch", "threat_squeak_in", "threat_squeak", "threat_squeak_out", "takeoff", "hover_fly",
            "feed_sip", "cruise_fly", "land", "walk"};
    private static final RawAnimation PERCHED = RawAnimation.begin().thenLoop("idle_perch");

    /** Its body for the air it needs (half its span and its height, blocks) and its cruise (4 blocks a second). */
    public static final HoverFlight.Wings WINGS = new HoverFlight.Wings(0.32, 0.32, 4.0 / 20.0);
    /** Its speed round a light (blocks a tick: 2.5 a second). */
    static final double CIRCLE_SPEED = 2.5 / 20.0;
    /** Where its tongue's tip is at {@code feed_sip}'s middle (blocks at size 1, measured on Neon's clip): ahead and over its feet. */
    public static final double TONGUE_AHEAD = 0.204, TONGUE_UP = 0.108;
    /** Its night (Minecraft's day: 0 is 6:00, 1000 an hour): out from dusk (each one up to an hour later) to 4:30. */
    static final long DUSK = 12500, DAWN = 22500, LATE_MOST = 1000;
    /** Its takeoff and landing (ticks: Neon's clips, 0.85 and 0.8 s); its squeak (the clip once, 1.6 s). */
    static final int TAKEOFF_TICKS = 17, LAND_TICKS = 16, SQUEAK_TICKS = 32;
    /** Clinging to a face its feet are this far off it, and it lands from and takes off to this far out (blocks). */
    public static final double CLING = 0.014;
    static final double OFF_FACE = 0.36, OVER_LEVEL = 0.2;
    /** How far it looks for each thing (blocks). */
    static final int REACH_LILY = 48, REACH_FRUIT = 24, REACH_SAP = 24, REACH_HIVE = 32, REACH_ROOST = 32, REACH_REST = 12,
            REACH_GROUND = 6;
    /**
     * Under a crown (the user's ask, 2026-12-10: "hang under the leaves"; my pick): a leaf's flat underside with open air
     * under it, at least this many blocks over the ground (a crown, not a bush), is a roost and a rest as bark is, the
     * nearer of the two its pick; it hangs there belly up, its back to the ground.
     */
    static final int UNDER_LEAVES_UP = 3;
    /** How long it sips at a lily's flower, a berry and bark (ticks: five, sixteen and fourteen runs of {@code feed_sip}). */
    static final int LILY_TICKS = 140, FRUIT_TICKS = 460, SAP_TICKS = 400;
    /** It eases in to its tongue's place and back out (ticks). */
    static final int EASE_IN = 10, EASE_OUT = 8;
    /** It takes this many feeds, then rests this long (ticks: 1 to 3 minutes). */
    static final int FEEDS_FEWEST = 3, FEEDS_MOST = 5, REST_SHORTEST = 1200, REST_LONGEST = 3600;
    /** It never feeds at one of its last this many places. */
    static final int REMEMBERS = 4;
    /** A light: sensed at these distances round it; its source gives this much light or more; one within this of one circled tonight pulls it no more. */
    static final int[] LIGHT_SENSE = {12, 20};
    static final int LIGHT_LEAST = 10;
    static final double LIGHT_APART = 8.0;
    /**
     * Round a light: its loops' reach (the nearest clears a light block's corners with its wings at any angle) and how far
     * over and under the light (blocks), how long (ticks: 1 to 2 minutes); a loop is drawn afresh up to {@link #LOOP_TRIES}
     * times when walls or the ground leave too few points of it clear.
     */
    static final double LOOP_NEAR = 1.2, LOOP_FAR = 1.8, LOOP_UP = 0.6;
    static final int LOOP_TRIES = 4;
    static final int CIRCLE_SHORTEST = 1200, CIRCLE_LONGEST = 2400;
    /** After a light it rests within this of it (blocks) this long (ticks: 2 to 4 minutes). */
    static final double LIGHT_REST_NEAR = 2.5;
    static final int LIGHT_REST_SHORTEST = 2400, LIGHT_REST_LONGEST = 4800;
    /** A player this near (blocks; crouching, the less) sets off its warning; it flies off this far. */
    static final double PLAYER_NEAR = 1.5, CROUCHER_NEAR = 0.8, AWAY_NEAR = 6.0, AWAY_FAR = 12.0;
    /** With nothing found it flies this far a new way (blocks). */
    static final double ROAM_NEAR = 8.0, ROAM_FAR = 16.0;
    /** Flights longer than this (blocks) go up to this over the ground and along. */
    static final double LONG_FLIGHT = 8.0, CRUISE_UP = 3.0;
    /**
     * Over the treetops (BUGS 639, my picks): a flight longer than {@link #OVER_FROM} blocks whose low way is blocked goes
     * over the crowns, {@link #OVER_TOPS} over the highest block under it; it looks for open sky to climb and come down in
     * within {@link #OPEN_SKY} blocks of either end (where nothing stands more than {@link #OPEN_RISE} over the end), the
     * best {@link #OPEN_SKY_PICKS} each, trying {@link #OVER_TRIES} pairs; its climbs lean up to {@link #CLIMB_ALONG} along.
     */
    static final double OVER_FROM = 24.0, OVER_TOPS = 2.0, OPEN_RISE = 4.0, CLIMB_ALONG = 6.0;
    static final int OPEN_SKY = 20, OPEN_SKY_PICKS = 3, OVER_TRIES = 6;
    /** Over the treetops planned, found, and its time (a soak's measure). */
    static long overPlanned, overFound, overNanos, overWorstNanos;
    /** Its day roosts out of a hole chosen (a soak's measure): on bark, under leaves; with no crown leaf in reach; nearest bark and leaf (blocks, summed). */
    static long roostBark, roostLeaves, roostNoCanopy;
    static double roostBarkNear, roostLeafNear;
    /** A hive: the least honey it goes in for (kg), what it drinks (kg), how long it stays (ticks), one raid in this many it dies. */
    static final double HONEY_LEAST = 0.1, HONEY_DRUNK = 0.01;
    static final int RAID_STAY = 1200, STUNG_ONE_IN = 6;
    /** How far it crawls in among a comb's bees (blocks), and how far over the bees it lands (blocks). */
    static final double CRAWL_IN = 0.2, PROUD = 0.03;
    /** Stung to death in a hive, its body lies this long (ticks: 3 minutes). */
    static final int STUNG_LIES = 3600;
    /** Its look round (the lilies, bushes and bark) is kept this long (ticks) unless it has moved this far (blocks). */
    static final int SCAN_EVERY = 400;
    static final int SCAN_MOVED = 6;
    /** Its hover after a flight (ticks). */
    static final int HOLD_SHORTEST = 10, HOLD_LONGEST = 30;
    /**
     * Its day roost in a tree hole (the tree holes' plan, step 5): how far it looks for a free hole at dawn (blocks: step 4
     * measured a free hole within 128 blocks of 70% of spots once the bees took theirs, my pick there), and how near one a
     * day moth the world puts on bark is set in it instead; at most this many holes tried for a route.
     */
    static final int REACH_HOLE = 128, SPAWN_HOLE = 16, HOLE_TRIES = 3;
    /** Its flutter inside a hole between the sill's inner edge and its roost on the back wall (ticks). */
    static final int HOP_TICKS = 12;
    /**
     * How much darker it is drawn deep in a hole (light levels off its sky and block light: my pick on the tree hole page,
     * {@code tools/tree_hole.py}'s {@code MOTH_DIM}), from this deep behind the bark's face to this deep (blocks).
     */
    public static final int HOLE_DIM = 5;
    static final double DIM_FROM = 0.2, DIM_FULL = 0.6;
    /** Its watch is looked at this often (ticks); how far it turns a tick (degrees). */
    static final int WATCH_EVERY = 4;
    static final float TURN = 30.0F;
    private static final Vec3 UP = new Vec3(0, 1, 0), DOWN = new Vec3(0, -1, 0);

    private static final EntityDataAccessor<Byte> DATA_COAT = SynchedEntityData.defineId(DeathsHeadHawkMothEntity.class, EntityDataSerializers.BYTE);
    /** How it clings to what it sits on (its body's turn there: head up on bark, level on the ground). */
    private static final EntityDataAccessor<Quaternionf> DATA_SURFACE = SynchedEntityData.defineId(DeathsHeadHawkMothEntity.class,
            EntityDataSerializers.QUATERNION);

    /** What it does now (the server's). */
    public enum Phase {
        PERCHED, TAKEOFF, FLY, HOLD, SIP, LAND, CRAWL, HIVE, HIDDEN
    }

    /** Why it flies. */
    public enum Why {
        ROAM, FOOD, PERCH, AWAY, LIGHT, CIRCLE, HIVE
    }

    /** What it feeds at. */
    public enum Kind {
        LILY, FRUIT, SAP
    }

    /**
     * A place it sits: its feet, the way out of what it sits on, the way its head points, its heading there, whether it
     * clings to a face (bark, a wall, a comb), and the block it sits on.
     */
    record Perch(Vec3 at, Vec3 out, Vec3 head, float yaw, boolean face, @Nullable BlockPos on) {
        /** Where it lands from and takes off to: out from a face, the place itself on level ground. */
        /** Where it hovers before it lands and after it takes off: off a face, or a little over level ground. */
        Vec3 approach() {
            return face ? at.add(out.scale(OFF_FACE)) : at.add(0, OVER_LEVEL, 0);
        }

        Quaternionf turn() {
            return HoneyBeeEntity.turnOf(head, out);
        }
    }

    /**
     * A leg of its way into or out of a hole or a hive: from and to (its feet), its body's turn at each end (turned between
     * them on a walk), its doing ({@code walk}, {@code takeoff}, {@code hover_fly} or {@code land}), how long (ticks) and its
     * heading.
     */
    record Leg(Vec3 from, Vec3 to, Quaternionf turnFrom, Quaternionf turnTo, byte doing, int ticks, float yaw) {
    }

    /** What comes at the end of a way: on its roost in a hole, out on the sill, in a hive, out of a hive. */
    enum WayEnd {
        ROOST, LEAVE, RAID_IN, RAID_OUT
    }

    /** A feed: what, the plant or trunk block, its tongue's place (its feet there), where it comes in from, its heading, how long. */
    record Food(Kind kind, BlockPos block, Vec3 at, Vec3 approach, float yaw, int ticks, int flower) {
    }

    // ---- the server's
    private Phase phase = Phase.HOLD;
    private int phaseTicks, phaseFor = HOLD_SHORTEST;
    @Nullable
    private HoverFlight flight;
    private Why why = Why.ROAM;
    @Nullable
    private Perch perch, landing;
    private float perchYaw;
    /** How long it rests where it lands (ticks). */
    private int restFor = REST_SHORTEST;
    /** Whether it sits on a day roost now: tree bark, or under a crown's leaves. */
    private boolean onRoost;
    /** It has looked for a day roost this day already (none found). */
    private boolean roostTried;
    /** Its hover's coasting speed after a fast flight (blocks a tick). */
    private Vec3 coast = Vec3.ZERO;
    /** The feed it is at or going to; for a lily, its flowers sipped and how many more. */
    @Nullable
    private Food food;
    private Vec3 sipFrom = Vec3.ZERO;
    private boolean foodGone;
    private final Set<Integer> flowersSipped = new HashSet<>();
    private int flowersLeft;
    private int feedsLeft = FEEDS_FEWEST;
    private final ArrayDeque<BlockPos> recent = new ArrayDeque<>();
    /** A warning: where the danger was (it flies from there once its wings are folded); whether its squeak was heard. */
    @Nullable
    private Vec3 alarmFrom;
    private boolean squeaked;
    /** The light it is circling, how long it goes round it, the way round, and the lights circled tonight. */
    @Nullable
    private BlockPos light;
    private int circleUntil, circleWay = 1;
    private final List<BlockPos> lightsTonight = new ArrayList<>();
    private long lightsNight = Long.MIN_VALUE;
    /** A raid: the hive, whether it is a hollow, the way out of its comb, where it crawls to, the tick it dies at (-1 none). */
    @Nullable
    private BlockPos raidHive;
    private boolean raidHollow;
    private Vec3 raidOut = Vec3.ZERO, crawlFrom = Vec3.ZERO, crawlTo = Vec3.ZERO;
    private int stungAt = -1;
    private long raidNight = Long.MIN_VALUE;
    /** Killed by the bees in a hive: its body lies to be found. */
    private boolean stung;
    /** A raid into a closed hollow: in through its hole's mouth (the hole's turns, for its places). */
    private boolean raidHole;
    private int raidTurns;
    /**
     * Its tree hole (the upper block, the way it faces): the one it is flying to (its claim: no other moth takes it), on
     * its way into or out of, or sitting in ({@link #inHole}); null for none.
     */
    @Nullable
    private BlockPos hole;
    private Direction holeFacing = Direction.NORTH;
    private boolean inHole;
    /** The hole it last found taken on arriving (passed over at its next look). */
    @Nullable
    private BlockPos refusedHole;
    /** Loaded with a hole saved: its first tick puts it back in it (or outside, the hole gone). */
    private boolean settleHole;
    /** Its way into or out of a hole or a hive, a leg at a time; what comes at its end and the place it ends on. */
    private final ArrayDeque<Leg> way = new ArrayDeque<>();
    private WayEnd wayEnd = WayEnd.LEAVE;
    @Nullable
    private Perch wayLast;
    /** Its look round: river lilies, raisin bushes, tree wood 1 to 3 blocks over the ground and crowns' lowest leaves. */
    private final List<BlockPos> lilies = new ArrayList<>(), bushes = new ArrayList<>(), trunks = new ArrayList<>(), canopy = new ArrayList<>();
    @Nullable
    private BlockPos scannedFrom;
    private int scannedAt = -100000;
    private long scanNanos;
    /** Loaded or summoned with no perch saved: it looks on its first tick whether it sits on something. */
    private boolean settle;
    /** For tests: sips of nectar, fruit and sap feeds, raids, lights circled, squeaks. */
    private int sips, fruitFeeds, sapFeeds, raids, lightsCircled, squeaks;

    public DeathsHeadHawkMothEntity(EntityType<? extends DeathsHeadHawkMothEntity> type, Level level) {
        super(type, level);
        noPhysics = true;
        setNoGravity(true);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return PathfinderMob.createMobAttributes().add(Attributes.MAX_HEALTH, 3.0).add(Attributes.MOVEMENT_SPEED, 0.25)
                .add(Attributes.FOLLOW_RANGE, 16.0);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_COAT, (byte) CLASSIC);
        builder.define(DATA_SURFACE, new Quaternionf(0, 0, 0, 0));   // none yet: drawn level along its heading (a film's still)
    }

    // --- what a small creature says -----------------------------------------------------------------------------------

    @Override
    public String model() {
        return "deaths_head_hawk_moth";
    }

    @Override
    public float modelScale() {
        return MODEL_SCALE;
    }

    @Override
    protected boolean walks() {
        return false;
    }

    @Override
    protected BlockMoves moves() {
        return null;
    }

    @Override
    protected double feetOutPx() {
        return 14.0;
    }

    @Override
    protected String[] doingClips() {
        return CLIPS;
    }

    @Override
    protected double drawDistance() {
        return 48.0;
    }

    @Override
    public int coat() {
        return Mth.clamp(entityData.get(DATA_COAT), 0, COATS.length - 1);
    }

    public void setCoat(int coat) {
        entityData.set(DATA_COAT, (byte) Mth.clamp(coat, 0, COATS.length - 1));
    }

    /** Its body's turn on what it sits on (the renderer's: head up on bark, level on the ground). */
    public Quaternionf surface() {
        return new Quaternionf(entityData.get(DATA_SURFACE));
    }

    /**
     * How many light levels darker it is drawn deep in a tree hole (the renderer's): none at the sill, all of
     * {@link #HOLE_DIM} from {@link #DIM_FULL} blocks behind the bark's face (on its roost on the back wall).
     */
    public int holeDim() {
        BlockPos at = blockPosition();
        BlockState s = level().getBlockState(at);
        if (!TreeHoleBlock.is(s)) {
            return 0;
        }
        Direction f = s.getValue(TreeHoleBlock.FACING);
        Vec3 face = Vec3.atCenterOf(at).add(f.getStepX() * 0.5, 0, f.getStepZ() * 0.5);
        double deep = (face.x - getX()) * f.getStepX() + (face.z - getZ()) * f.getStepZ();
        return (int) Math.round(HOLE_DIM * Mth.clamp((deep - DIM_FROM) / (DIM_FULL - DIM_FROM), 0.0, 1.0));
    }

    /** Sitting and calm it plays its perch's idle (it has no gait). */
    @Override
    protected RawAnimation stillClip(AnimationController<SmallCreature> player) {
        player.setAnimationSpeed(loopRate());
        return PERCHED;
    }

    @Override
    protected byte after(byte doing) {
        return switch (doing) {
            case SQUEAK_IN -> SQUEAK;
            case TAKEOFF -> HOVER;
            default -> CALM;
        };
    }

    /** Whether a doing is drawn in the air (its heading's turn), not on what it sits on. */
    public static boolean airDoing(byte doing) {
        return doing == HOVER || doing == SIP || doing == CRUISE;
    }

    // --- its body: placed by its phases ---------------------------------------------------------------------------------

    /** No game movement while it lives: its phases place it each tick. Dead, it falls. */
    @Override
    public void travel(Vec3 travelVector) {
        if (isDeadOrDying()) {
            super.travel(travelVector);
        }
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    protected void doPush(Entity other) {
    }

    @Override
    public boolean causeFallDamage(float distance, float multiplier, DamageSource source) {
        return false;
    }

    /** Inside a hive's hollow it is out of reach. */
    @Override
    public boolean isPickable() {
        return !isInvisible() && super.isPickable();
    }

    @Override
    public void die(DamageSource source) {
        super.die(source);
        setInvisible(false);
        noPhysics = false;
        setNoGravity(false);                             // it drops where it died
    }

    /** Stung to death in a hive its body lies to be found; else as every small creature's. */
    @Override
    protected int liesDead() {
        return stung ? STUNG_LIES : super.liesDead();
    }

    private static float yawOf(Vec3 way) {
        return (float) (Mth.atan2(way.z, way.x) * Mth.RAD_TO_DEG) - 90.0F;
    }

    private static double ease(double t) {
        t = Mth.clamp(t, 0.0, 1.0);
        return t * t * (3 - 2 * t);
    }

    // --- its mind -------------------------------------------------------------------------------------------------------

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        if (led || isDeadOrDying() || duet().on() || held() || !(level() instanceof ServerLevel level)) {
            return;
        }
        if (settleHole) {
            settleHole = false;
            settleInHole(level);
        }
        if (settle) {
            settle = false;
            settleWhereItIs();
        }
        if (tickCount % WATCH_EVERY == 0) {
            watch(level);
        }
        phaseTicks++;
        switch (phase) {
            case PERCHED -> perched(level);
            case TAKEOFF -> takingOff();
            case FLY -> flying(level);
            case HOLD -> holding(level);
            case SIP -> sipping(level);
            case LAND -> landing(level);
            case CRAWL -> crawling(level);
            case HIVE -> inHive(level, false);
            case HIDDEN -> inHive(level, true);
        }
    }

    /** Its own dusk (each moth up to an hour after the first). */
    long dusk() {
        return DUSK + Math.floorMod(getUUID().getLeastSignificantBits(), LATE_MOST + 1);
    }

    /** The night (its out hours from dusk to 4:30). */
    boolean night() {
        return between(DUSK, DAWN);
    }

    /** Whether it is out now: its night from its own dusk, dry. */
    boolean outNow() {
        return between(dusk(), DAWN) && !level().isRainingAt(BlockPos.containing(getX(), getY() + 1, getZ()));
    }

    /** Which night it is (the day's number on the shared clock: a night lies within one day of it). */
    long nightNumber() {
        return Math.floorDiv(com.antcolonies.colony.Colony.dayTimeAt(level(), blockPosition()), 24000L);
    }

    private void setPhase(Phase p, int lasts) {
        phase = p;
        phaseTicks = 0;
        phaseFor = lasts;
    }

    private void perched(ServerLevel level) {
        if (perch != null) {
            setPos(perch.at);
        }
        setDeltaMovement(Vec3.ZERO);
        turnTo(perchYaw, TURN);
        byte d = doing();
        if (d == SQUEAK) {
            if (!squeaked) {
                squeaked = true;
                squeaks++;
                playSound(SavannaSounds.MOTH_SQUEAK.get(), 0.9F, 0.9F + random.nextFloat() * 0.2F);
            }
            if (doingFor() >= SQUEAK_TICKS) {
                setDoing(SQUEAK_OUT);
            }
            return;
        }
        if (d != CALM) {
            return;                                      // its wings coming up, or folding
        }
        if (inHole) {
            int k = holeKind(level);
            if (k == 0) {
                holeGone();                              // broken or filled under it: off at once
                return;
            }
            if (k == 2) {
                leaveHole(level);                        // bees moved in: out over the sill
                return;
            }
        }
        if (alarmFrom != null) {
            if (inHole) {
                leaveHole(level);                        // out over the sill first, then off from the danger
                return;
            }
            Vec3 from = alarmFrom;
            alarmFrom = null;
            flyFrom(level, from);
            return;
        }
        if (!outNow()) {
            if (!night() && !inHole && !roostTried) {
                roostTried = true;                       // morning: to a day roost, once (on bark or under leaves: to a
                if (onRoost) {                           // free hole if there is one, else it stays)
                    goHole(level, REACH_HOLE, null);
                } else {
                    goRoost(level);
                }
                return;
            }
            phaseTicks = Math.min(phaseTicks, 1);        // its day (or the rain): still till its dusk,
            phaseFor = Math.min(phaseFor, 40);           // then off within 2 seconds
            return;
        }
        roostTried = false;
        refusedHole = null;
        if (phaseTicks >= phaseFor) {
            if (inHole) {
                leaveHole(level);                        // its dusk: out over the sill, then its night
                return;
            }
            next(level);
        }
    }

    private void takingOff() {
        setDeltaMovement(Vec3.ZERO);
        if (perch != null) {
            setPos(perch.at.lerp(perch.approach(), ease(phaseTicks / (double) TAKEOFF_TICKS)));
        }
        if (flight != null) {
            Vec3 to = flight.end();
            if (Math.abs(to.x - getX()) + Math.abs(to.z - getZ()) > 0.05) {
                turnTo(yawOf(to.subtract(position())), TURN / 2);
            }
        }
        if (phaseTicks >= TAKEOFF_TICKS) {
            perch = null;
            onRoost = false;
            setDoing(HOVER);
            setPhase(flight == null ? Phase.HOLD : Phase.FLY, HOLD_SHORTEST);
        }
    }

    private void flying(ServerLevel level) {
        if (flight == null) {
            hold(HOLD_SHORTEST);
            return;
        }
        if (why == Why.CIRCLE && flight.left(position()) < 1.0) {
            if (tickCount >= circleUntil || !nextLoop(level)) {
                endCircle(level);
                return;
            }
        }
        Vec3 at = flight.step(position());
        Vec3 v = flight.velocity();
        setPos(at);
        setDeltaMovement(v);
        double speed = Math.sqrt(v.x * v.x + v.z * v.z);
        if (speed > 0.02) {
            turnTo(yawOf(v), TURN);
        }
        boolean going = doing() == CRUISE ? speed > 0.08 : speed > 0.12;
        setDoing(going ? CRUISE : HOVER);
        if (flight.there(at)) {
            arrived(level);
        } else if (flight.late()) {
            flight = null;
            hold(HOLD_SHORTEST);
        }
    }

    private void arrived(ServerLevel level) {
        flight = null;
        setDeltaMovement(Vec3.ZERO);
        switch (why) {
            case PERCH, HIVE -> {
                if (landing != null) {
                    startLanding();
                } else {
                    endRaid();
                    hold(HOLD_SHORTEST);
                }
            }
            case FOOD -> {
                if (food != null) {
                    sipFrom = position();
                    foodGone = false;
                    setDoing(HOVER);
                    setPhase(Phase.SIP, 0);
                } else {
                    hold(HOLD_SHORTEST);
                }
            }
            case LIGHT -> startCircle(level);
            case CIRCLE -> endCircle(level);
            default -> hold(HOLD_SHORTEST + random.nextInt(HOLD_LONGEST - HOLD_SHORTEST + 1));
        }
    }

    private void hold(int ticks) {
        flight = null;
        coast = phase == Phase.FLY ? getDeltaMovement() : Vec3.ZERO;
        setDoing(HOVER);
        setPhase(Phase.HOLD, ticks);
    }

    private void holding(ServerLevel level) {
        setDeltaMovement(Vec3.ZERO);
        if (coast.lengthSqr() > 1.0E-4) {               // coming in fast (a flight cut short): it brakes
            Vec3 next = position().add(coast);
            if (HoverFlight.fits(level, WINGS.body(next))) {
                setPos(next);
                setDeltaMovement(coast);
                coast = coast.scale(0.6);
            } else {
                coast = Vec3.ZERO;
            }
        }
        if (doing() != HOVER) {
            setDoing(HOVER);
        }
        if (phaseTicks >= phaseFor) {
            next(level);
        }
    }

    /** What it does next: out, a light, a hive, a feed, a new way; a rest after its feeds; off its night, its roost. */
    private void next(ServerLevel level) {
        if (!outNow()) {
            if (night()) {
                restNear(level, REST_SHORTEST, REST_LONGEST);   // its night's rain, or not yet its dusk: it rests near
            } else {
                goRoost(level);
            }
            return;
        }
        if (feedsLeft <= 0) {
            feedsLeft = FEEDS_FEWEST + random.nextInt(FEEDS_MOST - FEEDS_FEWEST + 1);
            restNear(level, REST_SHORTEST, REST_LONGEST);
            return;
        }
        if (toLight(level) || toHive(level) || toFood(level)) {
            return;
        }
        roam(level);
    }

    /**
     * Starts a flight (taking off first from a perch); false when there is no way there. Longer than {@link #LONG_FLIGHT}
     * it goes up to {@link #CRUISE_UP} over the ground, along and down, when that way is clear.
     */
    boolean fly(ServerLevel level, Vec3 to, Why reason, double speed) {
        if (hole != null && !inHole && way.isEmpty() && (landing == null || !hole.equals(landing.on))) {
            hole = null;                                 // (any flight but to its hole's lip drops its claim on it)
        }
        boolean sitting = phase == Phase.PERCHED || phase == Phase.HIVE || phase == Phase.CRAWL;
        Vec3 from = sitting && perch != null ? perch.approach() : position();
        Vec3 velocity = flight != null ? flight.velocity() : phase == Phase.HOLD ? coast : Vec3.ZERO;
        HoverFlight f = planFlight(level, from, to, velocity, speed);
        if (f == null) {
            return false;
        }
        flight = f;
        why = reason;
        if (sitting) {
            setDoing(TAKEOFF);
            setPhase(Phase.TAKEOFF, TAKEOFF_TICKS);
        } else if (phase != Phase.TAKEOFF) {
            setPhase(Phase.FLY, 0);
        }
        return true;
    }

    /**
     * Its route from {@code from} to {@code to}: on a long flight up to {@link #CRUISE_UP} over the ground, along and down
     * when that way is clear, else (farther than {@link #OVER_FROM}) over the treetops, else the flight's own route search;
     * null when there is none.
     */
    @Nullable
    private static HoverFlight planFlight(ServerLevel level, Vec3 from, Vec3 to, Vec3 velocity, double speed) {
        Vec3 flat = new Vec3(to.x - from.x, 0, to.z - from.z);
        double far = flat.length();
        if (far > LONG_FLIGHT) {
            HoverFlight f = HoverFlight.through(level, WINGS, from, cruiseWay(level, from, to), velocity, speed);
            if (f != null) {
                return f;
            }
            if (far > OVER_FROM) {
                f = overTheTops(level, from, to, velocity, speed);
                if (f != null) {
                    return f;
                }
            }
        }
        return HoverFlight.plan(level, WINGS, from, to, velocity, speed);
    }

    /**
     * A long flight over the treetops (BUGS 639: its low way meets the crowns, and the route search gives up long before a
     * far tree hole across a woodland): out from under its tree to open sky near where it is, up on a slant over the highest
     * block under its way, across, down in the open near where it goes (outside a hole tree's crown) and in under the crown
     * on the route search; null when no such way is found in a few tries.
     */
    @Nullable
    private static HoverFlight overTheTops(ServerLevel level, Vec3 from, Vec3 to, Vec3 velocity, double speed) {
        long t0 = System.nanoTime();
        HoverFlight found = null;
        List<Vec3> starts = openSky(level, from, to), ends = openSky(level, to, from);
        int tries = 0;
        search:
        for (Vec3 p : starts) {
            List<Vec3> out = null;
            for (Vec3 q : ends) {
                if (tries++ >= OVER_TRIES) {
                    break search;
                }
                double high = treetops(level, p, q);
                if (Double.isNaN(high)) {
                    continue;
                }
                Vec3 up = climb(level, p, q, high), down = climb(level, q, p, high);
                if (up == null || down == null || !WINGS.clear(level, up, down)) {
                    continue;
                }
                if (out == null) {
                    out = route(level, from, p, speed);
                    if (out == null) {
                        continue search;                 // no way out to this patch of sky: the next
                    }
                }
                List<Vec3> in = route(level, q, to, speed);
                if (in == null) {
                    continue;
                }
                List<Vec3> points = new ArrayList<>(out);
                points.add(up);
                points.add(down);
                if (q.distanceToSqr(to) > 1.0E-6) {
                    points.add(q);
                }
                points.addAll(in);
                found = HoverFlight.through(level, WINGS, from, points, velocity, speed);
                if (found != null) {
                    break;
                }
            }
        }
        long nanos = System.nanoTime() - t0;
        overPlanned++;
        overFound += found != null ? 1 : 0;
        overNanos += nanos;
        overWorstNanos = Math.max(overWorstNanos, nanos);
        return found;
    }

    /**
     * Open sky near an end of a long flight, best first: places within {@link #OPEN_SKY} blocks of it where nothing stands
     * over its body (nothing higher than a few blocks over the end), at the end's height or just over what is under it; a
     * place toward the other end and near is better (its cost: 1.5 a block out, less what it saves of the way).
     */
    private static List<Vec3> openSky(ServerLevel level, Vec3 end, Vec3 other) {
        double base = Math.hypot(other.x - end.x, other.z - end.z);
        List<Vec3> found = new ArrayList<>();
        List<Double> costs = new ArrayList<>();
        for (int r = 0; r <= OPEN_SKY; r += 2) {
            int n = r == 0 ? 1 : Math.max(8, r * 3);
            for (int k = 0; k < n; k++) {
                double a = Math.PI * 2 * k / n;
                double x = end.x + Math.cos(a) * r, z = end.z + Math.sin(a) * r;
                int top = tops(level, x, z, WINGS.half());
                if (top > end.y + OPEN_RISE) {
                    continue;
                }
                Vec3 low = new Vec3(x, Math.max(end.y, top + 0.05), z);
                if (!HoverFlight.fits(level, WINGS.body(low))) {
                    continue;
                }
                found.add(low);
                costs.add(1.5 * r + Math.hypot(other.x - x, other.z - z) - base);
            }
        }
        List<Integer> order = new ArrayList<>();
        for (int i = 0; i < found.size(); i++) {
            order.add(i);
        }
        order.sort(Comparator.comparingDouble(costs::get));
        List<Vec3> out = new ArrayList<>();
        for (int i = 0; i < Math.min(OPEN_SKY_PICKS, order.size()); i++) {
            out.add(found.get(order.get(i)));
        }
        return out;
    }

    /** The highest top (the first free height, leaves and all) of the columns under its body here; very high where not loaded. */
    private static int tops(LevelReader level, double x, double z, double half) {
        int most = Integer.MIN_VALUE;
        for (int bx = Mth.floor(x - half); bx <= Mth.floor(x + half); bx++) {
            for (int bz = Mth.floor(z - half); bz <= Mth.floor(z + half); bz++) {
                if (!level.hasChunk(bx >> 4, bz >> 4)) {
                    return Integer.MAX_VALUE;
                }
                most = Math.max(most, level.getHeight(Heightmap.Types.MOTION_BLOCKING, bx, bz));
            }
        }
        return most;
    }

    /**
     * Its height across from {@code p} to {@code q}: {@link #OVER_TOPS} over the highest top under the way and a block
     * each side of it (so a corner cut at a climb's top still clears), at least a block over either end; NaN where the way
     * crosses land not loaded.
     */
    private static double treetops(LevelReader level, Vec3 p, Vec3 q) {
        double len = Math.hypot(q.x - p.x, q.z - p.z);
        int steps = Math.max(1, (int) Math.ceil(len));
        int most = Integer.MIN_VALUE;
        for (int i = 0; i <= steps; i++) {
            double x = p.x + (q.x - p.x) * i / steps, z = p.z + (q.z - p.z) * i / steps;
            int top = tops(level, x, z, 1.0 + WINGS.half());
            if (top == Integer.MAX_VALUE) {
                return Double.NaN;
            }
            most = Math.max(most, top);
        }
        return Math.max(most + OVER_TOPS, Math.max(p.y, q.y) + 1.0);
    }

    /**
     * The top of a climb from {@code low} up to {@code high}, leaning toward {@code other} (along up to
     * {@link #CLIMB_ALONG} blocks, a block along for each block up), else straight up; null when neither is clear.
     */
    @Nullable
    private static Vec3 climb(ServerLevel level, Vec3 low, Vec3 other, double high) {
        Vec3 flat = new Vec3(other.x - low.x, 0, other.z - low.z);
        double len = flat.length();
        double along = len < 1.0E-6 ? 0 : Math.min(CLIMB_ALONG, Math.min(high - low.y, len / 3));
        for (double a : along > 0 ? new double[] {along, 0} : new double[] {0}) {
            Vec3 top = a == 0 ? new Vec3(low.x, high, low.z) : new Vec3(low.x + flat.x / len * a, high, low.z + flat.z / len * a);
            if (WINGS.clear(level, low, top)) {
                return top;
            }
        }
        return null;
    }

    /** The corners of a short route from {@code a} to {@code b} (after {@code a}, its last {@code b}); empty when they meet. */
    @Nullable
    private static List<Vec3> route(ServerLevel level, Vec3 a, Vec3 b, double speed) {
        if (a.distanceToSqr(b) < 1.0E-6) {
            return List.of();
        }
        HoverFlight f = HoverFlight.plan(level, WINGS, a, b, Vec3.ZERO, speed);
        return f == null ? null : f.corners().subList(1, f.corners().size());
    }

    /** A long flight's way: up to its cruise over the highest ground under it, along, down and in. */
    private static List<Vec3> cruiseWay(ServerLevel level, Vec3 from, Vec3 to) {
        Vec3 flat = new Vec3(to.x - from.x, 0, to.z - from.z);
        double far = flat.length();
        Vec3 way = flat.scale(1.0 / far);
        double edge = Math.min(4.0, far / 3.0);
        double high = Math.max(from.y, to.y);
        for (int i = 1; i <= 4; i++) {
            Vec3 p = from.add(flat.scale(i / 5.0));
            high = Math.max(high, ground(level, p.x, p.z, from.y) + CRUISE_UP);
        }
        Vec3 up = new Vec3(from.x + way.x * edge, high, from.z + way.z * edge);
        Vec3 down = new Vec3(to.x - way.x * edge, high, to.z - way.z * edge);
        return List.of(up, down, to);
    }

    /**
     * The top a flight over a column clears (its first free height): the ground, or a crown of the savanna trees' leaves
     * on purpose (they stop this height map, BUGS 641), or {@code otherwise} where the land is not loaded.
     */
    private static double ground(LevelReader level, double x, double z, double otherwise) {
        int bx = Mth.floor(x), bz = Mth.floor(z);
        if (!level.hasChunk(bx >> 4, bz >> 4)) {
            return otherwise;
        }
        return level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, bx, bz);
    }

    /** With nothing to go to: 8 to 16 blocks a new way, 1.5 to 3 blocks over the ground. */
    private void roam(ServerLevel level) {
        for (int tries = 0; tries < 6; tries++) {
            double a = random.nextDouble() * Math.PI * 2, far = ROAM_NEAR + random.nextDouble() * (ROAM_FAR - ROAM_NEAR);
            double x = getX() + Math.cos(a) * far, z = getZ() + Math.sin(a) * far;
            Vec3 to = new Vec3(x, ground(level, x, z, getY()) + 1.5 + random.nextDouble() * 1.5, z);
            if (HoverFlight.fits(level, WINGS.body(to)) && fly(level, to, Why.ROAM, WINGS.cruise())) {
                return;
            }
        }
        hold(HOLD_LONGEST);
    }

    // --- landing, perching and resting ------------------------------------------------------------------------------------

    /** Flies to a perch to rest there this long (ticks); false when it cannot get there. */
    private boolean goPerch(ServerLevel level, Perch p, int rest) {
        landing = p;
        restFor = rest;
        if (fly(level, p.approach(), Why.PERCH, WINGS.cruise())) {
            return true;
        }
        landing = null;
        return false;
    }

    private void startLanding() {
        if (landing == null) {
            return;
        }
        entityData.set(DATA_SURFACE, landing.turn());
        setDoing(LAND);
        setPhase(Phase.LAND, LAND_TICKS);
    }

    private void landing(ServerLevel level) {
        if (landing == null) {
            hold(HOLD_SHORTEST);
            return;
        }
        double t = ease(phaseTicks / (double) LAND_TICKS);
        setPos(landing.approach().lerp(landing.at, t));
        setDeltaMovement(Vec3.ZERO);
        turnTo(landing.yaw, TURN / 2);
        if (phaseTicks >= LAND_TICKS) {
            Perch p = landing;
            landing = null;
            if (raidHive != null && why == Why.HIVE) {
                sitAt(p, RAID_STAY);
                if (raidHole) {                          // over the sill and in through the mouth
                    Perch sill = holePerch(raidHive, raidTurns, "sill", false), inside = holePerch(raidHive, raidTurns, "inside", false);
                    startWay(List.of(walk(p, sill), walk(sill, inside)), WayEnd.RAID_IN, inside);
                } else {
                    startCrawl(p.at, crawlTo, false);    // in among the bees, or up an opened hollow's apron
                }
                return;
            }
            if (hole != null && hole.equals(p.on) && !inHole) {
                atHole(level, p);
                return;
            }
            sitAt(p, restFor);
        }
    }

    /** Sits on a perch now (no flight), for this long (ticks). */
    private void sitAt(Perch p, int lasts) {
        perch = p;
        perchYaw = p.yaw;
        onRoost = p.face && p.on != null && (woody(level().getBlockState(p.on)) || p.out.y < -0.5 && level().getBlockState(p.on).is(BlockTags.LEAVES));
        flight = null;
        setPos(p.at);
        setYRot(p.yaw);
        yBodyRot = p.yaw;
        yHeadRot = p.yaw;
        entityData.set(DATA_SURFACE, p.turn());
        setDoing(CALM);
        setPhase(Phase.PERCHED, lasts);
    }

    /**
     * To a day roost: a free tree hole within its reach, else bark or a crown's leaves within {@link #REACH_ROOST} blocks
     * (else a rest near).
     */
    private void goRoost(ServerLevel level) {
        if (goHole(level, REACH_HOLE, null)) {
            return;
        }
        Perch p = roostPerch(level, REACH_ROOST, null);
        if (p != null) {
            countRoost(p);
        }
        if (p != null && goPerch(level, p, REST_SHORTEST)) {
            return;
        }
        restNear(level, REST_SHORTEST, REST_LONGEST);
    }

    /**
     * A rest: bark or a crown's leaves within {@link #REACH_REST} blocks, else a plant's top or the ground near; else it
     * hovers and looks again.
     */
    private void restNear(ServerLevel level, int shortest, int longest) {
        int rest = shortest + random.nextInt(longest - shortest + 1);
        Perch p = roostPerch(level, REACH_REST, null);
        if (p != null && goPerch(level, p, rest)) {
            return;
        }
        p = levelPerch(level, position(), REACH_GROUND);
        if (p != null && goPerch(level, p, rest)) {
            return;
        }
        if (phase == Phase.PERCHED) {
            phaseTicks = 0;
            phaseFor = rest;                             // nowhere better: it stays where it sits
            return;
        }
        hold(HOLD_LONGEST);
    }

    /** Tree wood: the trunks, limbs and logs it rests on (any tree's, dead or living). */
    static boolean woody(BlockState s) {
        return s.is(TreeBlocks.TREE_WOOD) || s.is(BlockTags.LOGS);
    }

    /** A face perch on a block's side, or null when that side is not a sturdy face with room in front of it. */
    @Nullable
    static Perch facePerch(LevelReader level, BlockPos on, Direction d) {
        BlockState s = level.getBlockState(on);
        BlockPos front = on.relative(d);
        BlockState f = level.getBlockState(front);
        if (!s.isFaceSturdy(level, on, d) || !f.getCollisionShape(level, front).isEmpty() || !f.getFluidState().isEmpty()) {
            return null;
        }
        Vec3 out = new Vec3(d.getStepX(), 0, d.getStepZ());
        Vec3 at = Vec3.atCenterOf(on).add(out.scale(0.5 + CLING));
        Perch p = new Perch(at, out, UP, yawOf(out.reverse()), true, on.immutable());
        return clingRoom(level, p) ? p : null;
    }

    /**
     * Whether its folded body has room on a face perch: out from the face, a little each side, its length along its head
     * (up and down on bark, level under leaves).
     */
    static boolean clingRoom(LevelReader level, Perch p) {
        if (!(level instanceof Level l)) {
            return true;
        }
        Vec3 side = p.head.cross(p.out).normalize();
        Vec3 a = p.at.add(p.out.scale(0.005)).add(side.scale(0.16)).add(p.head.scale(-0.22));
        Vec3 b = p.at.add(p.out.scale(0.2)).add(side.scale(-0.16)).add(p.head.scale(0.22));
        return HoverFlight.fits(l, new AABB(a, b));
    }

    /**
     * Hanging under a leaf: its feet on the leaf's underside in the middle of the cell, belly up, its back to the ground,
     * heading {@code yaw}; null unless the leaf's underside is flat the whole cell wide (a whole leaf, or a rim's plate),
     * the block under it is air (no hanging thorns or pods in the way) and its body has room.
     */
    @Nullable
    static Perch underLeaf(LevelReader level, BlockPos leaf, float yaw) {
        BlockState s = level.getBlockState(leaf);
        if (!s.is(BlockTags.LEAVES) || !level.getBlockState(leaf.below()).isAir()) {
            return null;
        }
        net.minecraft.world.phys.shapes.VoxelShape shape = s.getCollisionShape(level, leaf);
        if (shape.isEmpty()) {
            return null;
        }
        AABB b = shape.bounds();
        if (b.minX > 0.01 || b.minZ > 0.01 || b.maxX < 0.99 || b.maxZ < 0.99) {
            return null;
        }
        Vec3 at = new Vec3(leaf.getX() + 0.5, leaf.getY() + b.minY - CLING, leaf.getZ() + 0.5);
        Perch p = new Perch(at, DOWN, HoneyBeeEntity.headAt(yaw, 0), yaw, true, leaf.immutable());
        return clingRoom(level, p) ? p : null;
    }

    /**
     * The roost within reach (from its look round): bark on a trunk or the underside of a crown's leaves, nearest first with
     * a little chance, none another moth's. Under leaves it hangs headed the way it comes in from.
     */
    @Nullable
    Perch roostPerch(ServerLevel level, double reach, @Nullable Vec3 awayFrom) {
        scan(level);
        List<DeathsHeadHawkMothEntity> others = otherMoths(level, reach + 4);
        Perch best = null;
        double bestScore = Double.MAX_VALUE;
        for (BlockPos t : trunks) {
            double d = Math.sqrt(t.distToCenterSqr(position()));
            if (d > reach || perch != null && t.equals(perch.on)) {
                continue;
            }
            double score = d + random.nextDouble() * 4.0 + (awayFrom != null && awayFrom.distanceTo(Vec3.atCenterOf(t)) < AWAY_NEAR ? 50 : 0);
            if (score >= bestScore) {
                continue;
            }
            for (Direction dir : Direction.Plane.HORIZONTAL) {
                Perch p = facePerch(level, t, dir);
                if (p != null && !taken(others, p.at) && HoverFlight.fits(level, WINGS.body(p.approach()))) {
                    best = p;
                    bestScore = score;
                    break;
                }
            }
        }
        for (BlockPos leaf : canopy) {
            double d = Math.sqrt(leaf.distToCenterSqr(position()));
            if (d > reach || perch != null && leaf.equals(perch.on)) {
                continue;
            }
            Vec3 c = Vec3.atBottomCenterOf(leaf);       // (where it would hang)
            double score = d + random.nextDouble() * 4.0 + (awayFrom != null && awayFrom.distanceTo(c) < AWAY_NEAR ? 50 : 0);
            if (score >= bestScore) {
                continue;
            }
            float yaw = Math.abs(c.x - getX()) + Math.abs(c.z - getZ()) > 0.1 ? yawOf(c.subtract(position())) : getYRot();
            Perch p = underLeaf(level, leaf, yaw);
            if (p != null && !taken(others, p.at) && HoverFlight.fits(level, WINGS.body(p.approach()))) {
                best = p;
                bestScore = score;
            }
        }
        return best;
    }

    /** A plant's top or the ground's top within reach of a place (nothing over it), nearest first. */
    @Nullable
    Perch levelPerch(ServerLevel level, Vec3 near, int reach) {
        List<DeathsHeadHawkMothEntity> others = otherMoths(level, reach + 4);
        Perch best = null;
        double bestScore = Double.MAX_VALUE;
        int cx = Mth.floor(near.x), cz = Mth.floor(near.z);
        for (int dx = -reach; dx <= reach; dx++) {
            for (int dz = -reach; dz <= reach; dz++) {
                int x = cx + dx, z = cz + dz;
                if (dx * dx + dz * dz > reach * reach || !level.hasChunk(x >> 4, z >> 4)) {
                    continue;
                }
                int y = level.getHeight(Heightmap.Types.WORLD_SURFACE, x, z) - 1;
                BlockPos p = new BlockPos(x, y, z);
                BlockState s = level.getBlockState(p);
                if (!level.getBlockState(p.above()).isAir() || !s.getFluidState().isEmpty()) {
                    continue;
                }
                double top;
                if (DragonflyEntity.plantTop(level, p, s)) {
                    top = y + s.getShape(level, p).max(Direction.Axis.Y);
                } else if (s.isFaceSturdy(level, p, Direction.UP)) {
                    top = y + 1.0;
                } else {
                    continue;
                }
                Vec3 at = new Vec3(x + 0.5, top, z + 0.5);
                double score = Math.sqrt(at.distanceToSqr(near)) + random.nextDouble() * 2.0;
                if (score >= bestScore || taken(others, at) || !HoverFlight.fits(level, WINGS.body(at))) {
                    continue;
                }
                float yaw = random.nextFloat() * 360.0F;
                best = new Perch(at, UP, HoneyBeeEntity.headAt(yaw, 0), yaw, false, p);
                bestScore = score;
            }
        }
        return best;
    }

    private List<DeathsHeadHawkMothEntity> otherMoths(ServerLevel level, double reach) {
        return level.getEntitiesOfClass(DeathsHeadHawkMothEntity.class, getBoundingBox().inflate(reach), e -> e != this && e.isAlive());
    }

    private static boolean taken(List<DeathsHeadHawkMothEntity> others, Vec3 p) {
        for (DeathsHeadHawkMothEntity o : others) {
            Perch at = o.perch != null ? o.perch : o.landing;
            if (at != null && at.at.distanceToSqr(p) < 0.6 * 0.6) {
                return true;
            }
        }
        return false;
    }

    // --- its day roost in a tree hole (the tree holes' plan, step 5) ---------------------------------------------------------------

    /** A hole's quarter turns (its model faces south at none; a state file's y is 90 a step from south through west). */
    static int holeTurns(Direction facing) {
        return Math.floorMod(-facing.get2DDataValue(), 4);
    }

    /**
     * A place on its way into a hole whose upper block is {@code upper} (the hole's slot file, {@code tools/tree_hole.py}'s
     * {@code MOTH_WAY}): {@code step} on the lip's front under the opening (head up, where it lands), {@code sill} on the
     * sill just out from the bark, {@code inside} at the sill's inner edge (level, head in; head out when {@code out}),
     * {@code roost} on the chamber's back wall (head up, its back to the opening).
     */
    static Perch holePerch(BlockPos upper, int q, String key, boolean out) {
        float[] m = HiveSlots.mothPlace(key);
        Vec3 norm = HiveSlots.turn(m[3], m[4], m[5], q), head = HiveSlots.turn(m[6], m[7], m[8], q);
        Vec3 at = HiveSlots.place(upper, new float[] {m[0], m[1], m[2]}, q);
        boolean face = Math.abs(norm.y) < 0.5;
        if (face) {
            at = at.add(norm.scale(CLING));
        } else if (out) {
            head = head.reverse();
        }
        return new Perch(at, norm, head, face ? yawOf(norm.reverse()) : yawOf(head), face, upper.immutable());
    }

    /** What its hole is now: 0 gone (broken, or something else put there), 1 still an empty hole, 2 bees moved in. */
    private int holeKind(ServerLevel level) {
        if (hole == null) {
            return 0;
        }
        if (!level.isLoaded(hole)) {
            return 1;
        }
        BlockState s = level.getBlockState(hole);
        if (TreeHoleBlock.is(s) && TreeHoleBlock.upper(s)) {
            return 1;
        }
        return s.getBlock() instanceof CavityHiveBlock && HiveBlock.upper(s) ? 2 : 0;
    }

    /** The holes other moths have (flying to one, on their way in or out, or in it): one pass over the level's moths. */
    private Set<BlockPos> holesTaken(ServerLevel level) {
        Set<BlockPos> out = new HashSet<>();
        for (DeathsHeadHawkMothEntity o : level.getEntities(EntityTypeTest.forClass(DeathsHeadHawkMothEntity.class),
                e -> e != this && e.isAlive() && e.hole != null)) {
            out.add(o.hole);
        }
        return out;
    }

    /**
     * The free tree holes within reach, nearest first (the holes' own list, never a world search): an empty hole (never
     * one with bees: a hollow is off the list) no other moth has, not the one it just left or found taken, loaded, with
     * room to come in to its lip; at least {@link #AWAY_NEAR} from a danger when one is given.
     */
    private List<BlockPos> freeHoles(ServerLevel level, double reach, @Nullable Vec3 awayFrom) {
        double r = Math.min(reach, holeReach);
        if (r <= 0) {
            return List.of();
        }
        List<BlockPos> near = TreeHoles.get(level).near(blockPosition(), r);
        if (near.isEmpty()) {
            return near;
        }
        Set<BlockPos> taken = holesTaken(level);
        List<BlockPos> out = new ArrayList<>();
        for (BlockPos h : near) {
            if (taken.contains(h) || h.equals(refusedHole) || !level.isLoaded(h)
                    || awayFrom != null && Vec3.atCenterOf(h).distanceTo(awayFrom) < AWAY_NEAR) {
                continue;
            }
            BlockState s = level.getBlockState(h);
            if (!TreeHoleBlock.is(s) || !TreeHoleBlock.upper(s)) {
                continue;
            }
            Perch step = holePerch(h, holeTurns(s.getValue(TreeHoleBlock.FACING)), "step", false);
            if (HoverFlight.fits(level, WINGS.body(step.approach()))) {
                out.add(h);
            }
        }
        out.sort(Comparator.comparingDouble(h -> h.distToCenterSqr(position())));
        return out;
    }

    /** To the nearest free hole it can fly to within reach (its lip's front, then in); false for none. */
    private boolean goHole(ServerLevel level, double reach, @Nullable Vec3 awayFrom) {
        int tries = 0;
        for (BlockPos h : freeHoles(level, reach, awayFrom)) {
            if (tries++ >= HOLE_TRIES) {
                break;
            }
            Direction f = level.getBlockState(h).getValue(TreeHoleBlock.FACING);
            hole = h.immutable();                        // (its claim, before the flight: fly() keeps it for its lip)
            holeFacing = f;
            if (goPerch(level, holePerch(h, holeTurns(f), "step", false), REST_SHORTEST)) {
                return true;
            }
            hole = null;
        }
        return false;
    }

    /** Whether another moth is in this hole or on its way into it (it got there first). */
    private boolean holeInUse(ServerLevel level, BlockPos h) {
        for (DeathsHeadHawkMothEntity o : level.getEntities(EntityTypeTest.forClass(DeathsHeadHawkMothEntity.class),
                e -> e != this && e.isAlive() && h.equals(e.hole) && (e.inHole || !e.way.isEmpty()))) {
            return true;
        }
        return false;
    }

    /**
     * Landed on its hole's lip: over onto the sill and in on Neon's walk, a flutter up into the dark and onto the back
     * wall, head up (my pick on the tree hole page: on a side wall it would hide behind the opening's edge). A hole gone,
     * bees in it or another moth there first: it looks again from the lip.
     */
    private void atHole(ServerLevel level, Perch step) {
        if (hole == null || holeKind(level) != 1 || holeInUse(level, hole)) {
            refusedHole = hole;
            hole = null;
            roostTried = false;
            sitAt(step, 1);
            return;
        }
        int q = holeTurns(holeFacing);
        Perch sill = holePerch(hole, q, "sill", false), inside = holePerch(hole, q, "inside", false), roost = holePerch(hole, q, "roost", false);
        sitAt(step, REST_SHORTEST);
        startWay(List.of(walk(step, sill), walk(sill, inside),
                new Leg(inside.at, inside.approach(), inside.turn(), inside.turn(), TAKEOFF, TAKEOFF_TICKS, inside.yaw),
                new Leg(inside.approach(), roost.approach(), inside.turn(), roost.turn(), HOVER, HOP_TICKS, roost.yaw),
                new Leg(roost.approach(), roost.at, roost.turn(), roost.turn(), LAND, LAND_TICKS, roost.yaw)), WayEnd.ROOST, roost);
    }

    /**
     * Out of its hole (its dusk, a player, a hit, bees moving in): off the back wall, a flutter round to the sill's inner
     * edge, down onto it, and out on Neon's walk to the sill's front, where it takes off as from any perch.
     */
    private void leaveHole(ServerLevel level) {
        if (hole == null) {
            inHole = false;
            return;
        }
        int q = holeTurns(holeFacing);
        Perch roost = holePerch(hole, q, "roost", true), inside = holePerch(hole, q, "inside", true), sill = holePerch(hole, q, "sill", true);
        Perch on = perch != null ? perch : roost;
        refusedHole = hole;                              // (not straight back in)
        startWay(List.of(new Leg(on.at, on.approach(), on.turn(), on.turn(), TAKEOFF, TAKEOFF_TICKS, on.yaw),
                new Leg(on.approach(), inside.approach(), on.turn(), inside.turn(), HOVER, HOP_TICKS, inside.yaw),
                new Leg(inside.approach(), inside.at, inside.turn(), inside.turn(), LAND, LAND_TICKS, inside.yaw),
                walk(inside, sill)), WayEnd.LEAVE, sill);
    }

    /** Its hole broken (or filled) under it: a squeak and off at once, out the front, from wherever it is. */
    private void holeGone() {
        BlockPos h = hole;
        Direction f = holeFacing;
        way.clear();
        wayLast = null;
        inHole = false;
        hole = null;
        perch = null;
        landing = null;
        onRoost = false;
        roostTried = false;
        squeaks++;
        playSound(SavannaSounds.MOTH_SQUEAK.get(), 0.9F, 0.9F + random.nextFloat() * 0.2F);
        setDoing(HOVER);
        setPhase(Phase.HOLD, HOLD_SHORTEST);
        if (!(level() instanceof ServerLevel level) || h == null) {
            return;
        }
        if (!HoverFlight.fits(level, WINGS.body(position()))) {
            setPos(holePerch(h, holeTurns(f), "step", false).approach());   // (something put where it sat: out in front, never stuck)
        }
        flyFrom(level, Vec3.atCenterOf(h).subtract(f.getStepX() * 2.0, 0, f.getStepZ() * 2.0));
    }

    /** Put straight into a free hole within reach (a day moth the world put on bark near one): on its roost there. */
    private boolean intoHole(ServerLevel level, double reach) {
        List<BlockPos> free = freeHoles(level, reach, null);
        if (free.isEmpty()) {
            return false;
        }
        BlockPos h = free.get(0);
        hole = h.immutable();
        holeFacing = level.getBlockState(h).getValue(TreeHoleBlock.FACING);
        sitAt(holePerch(h, holeTurns(holeFacing), "roost", false), REST_SHORTEST);
        inHole = true;
        roostTried = true;
        return true;
    }

    /** Loaded with a hole saved: back on its roost when the hole is still there and free, else out in front of it. */
    private void settleInHole(ServerLevel level) {
        if (hole == null) {
            return;
        }
        BlockPos h = hole;
        Direction f = holeFacing;
        if (holeKind(level) == 1 && !holeInUse(level, h)) {
            sitAt(holePerch(h, holeTurns(f), "roost", false), REST_SHORTEST);
            inHole = true;
            roostTried = !night();
            return;
        }
        hole = null;
        inHole = false;
        setPos(holePerch(h, holeTurns(f), "step", false).approach());
        settleWhereItIs();
    }

    // --- its look round: lilies, bushes, bark ----------------------------------------------------------------------------------

    /**
     * Its look round (kept {@link #SCAN_EVERY} ticks unless it moved {@link #SCAN_MOVED} blocks): each column's top within
     * {@link #REACH_LILY} blocks holds a river lily's or raisin bush's root block (they have no collision, so the ground's
     * height reaches them); a column topped by tree wood or leaves is followed down to the ground (a lily or bush under a
     * crown found there, BUGS 641), and its tree wood 1 to 3 blocks over the ground is bark it may rest on (the acacias'
     * trunks give sap at the lowest two); a column with leaves over the ground has its lowest leaf, when
     * {@link #UNDER_LEAVES_UP} or more over the ground, to hang under.
     */
    void scan(ServerLevel level) {
        BlockPos at = blockPosition();
        if (scannedFrom != null && tickCount - scannedAt < SCAN_EVERY && scannedFrom.closerThan(at, SCAN_MOVED)) {
            return;
        }
        long t0 = System.nanoTime();
        lilies.clear();
        bushes.clear();
        trunks.clear();
        canopy.clear();
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        int r = REACH_LILY, roost = Math.max(REACH_ROOST, REACH_SAP);
        // chunk by chunk, each read once (a column's blocks straight from its chunk, not looked up for each block)
        for (int cx = (at.getX() - r) >> 4; cx <= (at.getX() + r) >> 4; cx++) {
            for (int cz = (at.getZ() - r) >> 4; cz <= (at.getZ() + r) >> 4; cz++) {
                net.minecraft.world.level.chunk.LevelChunk chunk = level.getChunkSource().getChunkNow(cx, cz);
                if (chunk != null) {
                    scanChunk(level, chunk, at, r, roost, p);
                }
            }
        }
        scannedFrom = at;
        scannedAt = tickCount;
        scanNanos = System.nanoTime() - t0;
    }

    private void scanChunk(ServerLevel level, net.minecraft.world.level.chunk.LevelChunk chunk, BlockPos at, int r, int roost,
                           BlockPos.MutableBlockPos p) {
        int x0 = Math.max(chunk.getPos().getMinBlockX(), at.getX() - r), x1 = Math.min(chunk.getPos().getMaxBlockX(), at.getX() + r);
        int z0 = Math.max(chunk.getPos().getMinBlockZ(), at.getZ() - r), z1 = Math.min(chunk.getPos().getMaxBlockZ(), at.getZ() + r);
        for (int x = x0; x <= x1; x++) {
            for (int z = z0; z <= z1; z++) {
                int dx = x - at.getX(), dz = z - at.getZ();
                int d2 = dx * dx + dz * dz;
                if (d2 > r * r) {
                    continue;
                }
                int h = chunk.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x & 15, z & 15) + 1;
                p.set(x, h, z);
                if (plantAt(chunk.getBlockState(p), p, d2)) {
                    continue;
                }
                p.setY(h - 1);
                BlockState top = chunk.getBlockState(p);
                // the mod's own leaves are no LeavesBlock, so the height map stops on a crown of them (BUGS 641): a column
                // topped by one is followed down to the ground, where a lily or a bush may stand, out to a lily's reach
                boolean crown = top.is(BlockTags.LEAVES);
                if (d2 > roost * roost && !crown) {
                    continue;
                }
                if (!woody(top) && !crown) {
                    int leaves = chunk.getHeight(Heightmap.Types.MOTION_BLOCKING, x & 15, z & 15);
                    for (int y = h; y <= leaves && leaves >= h + UNDER_LEAVES_UP; y++) {
                        p.setY(y);                       // under a crown: its lowest leaf, high enough over the ground
                        if (chunk.getBlockState(p).is(BlockTags.LEAVES)) {
                            if (y >= h + UNDER_LEAVES_UP) {
                                canopy.add(p.immutable());
                            }
                            break;
                        }
                    }
                    continue;
                }
                // down to the ground, noting the column's lowest leaf with no wood under it (the mod's own leaves are no
                // LeavesBlock, so the heightmap above stops on them: a crown of them is read here)
                int y = h - 1, floor = Math.max(level.getMinBuildHeight(), h - 48), lowLeaf = Integer.MIN_VALUE;
                boolean woodUnder = false;
                while (y > floor) {
                    p.setY(y);
                    BlockState b = chunk.getBlockState(p);
                    boolean through = b.isAir() || b.is(BlockTags.LEAVES) || woody(b)
                            || b.getFluidState().isEmpty() && b.getCollisionShape(level, p).isEmpty();
                    if (!through) {
                        break;
                    }
                    if (b.is(BlockTags.LEAVES)) {
                        lowLeaf = y;
                        woodUnder = false;
                    } else if (woody(b)) {
                        woodUnder = true;
                    }
                    y--;
                }
                p.setY(y + 1);
                if (plantAt(chunk.getBlockState(p), p, d2) || d2 > roost * roost) {
                    continue;
                }
                if (lowLeaf != Integer.MIN_VALUE && !woodUnder && lowLeaf >= y + 1 + UNDER_LEAVES_UP) {
                    canopy.add(new BlockPos(x, lowLeaf, z));
                }
                for (int k = 1; k <= 3; k++) {
                    p.setY(y + k);
                    if (woody(chunk.getBlockState(p))) {
                        trunks.add(p.immutable());
                    }
                }
            }
        }
    }

    /**
     * A river lily's or raisin bush's root block at a column's ground: kept (a bush only within {@link #REACH_FRUIT}).
     * Whether it was one.
     */
    private boolean plantAt(BlockState s, BlockPos.MutableBlockPos p, int d2) {
        if (s.getBlock() instanceof RiverLilyBlock) {
            lilies.add(p.immutable());
            return true;
        }
        if (s.getBlock() instanceof RaisinBushBlock) {
            if (d2 <= REACH_FRUIT * REACH_FRUIT) {
                bushes.add(p.immutable());
            }
            return true;
        }
        return false;
    }

    // --- its foods ---------------------------------------------------------------------------------------------------------

    /** To the nearest food: an open river lily with nectar, else a fruiting raisin bush, else a living acacia's sap. */
    private boolean toFood(ServerLevel level) {
        scan(level);
        Food f = lily(level, null);
        if (f == null) {
            f = fruit(level);
        }
        if (f == null) {
            f = sap(level);
        }
        if (f == null) {
            return false;
        }
        if (f.kind == Kind.LILY) {
            flowersSipped.clear();
            flowersLeft = 2 + random.nextInt(2);
        }
        food = f;
        if (fly(level, f.approach, Why.FOOD, WINGS.cruise())) {
            return true;
        }
        food = null;
        return false;
    }

    /** Its tongue's place at a point, coming at it along {@code forward} (level): its feet, where it comes in from, its heading. */
    private Food sipAt(Kind kind, BlockPos block, Vec3 tip, Vec3 forward, int ticks, int flower) {
        double s = getScale();
        Vec3 at = tip.subtract(forward.scale(TONGUE_AHEAD * s)).subtract(0, TONGUE_UP * s, 0);
        Vec3 approach = at.subtract(forward.scale(0.3));
        return new Food(kind, block, at, approach, yawOf(forward), ticks, flower);
    }

    /** Whether there is air for its wings at a hover point and where it comes in from. */
    private static boolean hoverRoom(ServerLevel level, Food f) {
        return HoverFlight.fits(level, WINGS.body(f.at)) && HoverFlight.fits(level, WINGS.body(f.approach))
                && WINGS.clear(level, f.approach, f.at);
    }

    /** The way to come at a point from a plant's middle: inward (from where it is when the point is at the middle). */
    private Vec3 inward(Vec3 middle, Vec3 point) {
        Vec3 w = new Vec3(middle.x - point.x, 0, middle.z - point.z);
        if (w.lengthSqr() < 0.05 * 0.05) {
            w = new Vec3(point.x - getX(), 0, point.z - getZ());
        }
        return w.lengthSqr() < 1.0E-6 ? new Vec3(0, 0, 1) : w.normalize();
    }

    /** The nearest open river lily with nectar (its flower nearest it), or the next flower of {@code only}. */
    @Nullable
    private Food lily(ServerLevel level, @Nullable BlockPos only) {
        List<BlockPos> roots = only != null ? List.of(only) : nearestFirst(lilies, REACH_LILY);
        for (BlockPos root : roots) {
            if (only == null && recent.contains(root)) {
                continue;
            }
            BlockState s = level.getBlockState(root);
            if (!(s.getBlock() instanceof RiverLilyBlock lily) || !s.getValue(RiverLilyBlock.STAGE).open()
                    || s.getValue(RiverLilyBlock.NECTAR) == 0) {
                continue;
            }
            List<Vec3> flowers = lily.flowers(s);
            Vec3 middle = Vec3.atBottomCenterOf(root);
            Food best = null;
            double bestD = Double.MAX_VALUE;
            for (int i = 0; i < flowers.size(); i++) {
                if (only != null && flowersSipped.contains(i)) {
                    continue;
                }
                Vec3 tip = Vec3.atLowerCornerOf(root).add(flowers.get(i));
                Food f = sipAt(Kind.LILY, root, tip, inward(middle, tip), LILY_TICKS, i);
                double d = f.approach.distanceToSqr(position());
                if (d < bestD && hoverRoom(level, f)) {
                    best = f;
                    bestD = d;
                }
            }
            if (best != null) {
                return best;
            }
        }
        return null;
    }

    /** The nearest raisin bush with fruit: an outer berry of it (one of its three outermost, the nearest to it). */
    @Nullable
    private Food fruit(ServerLevel level) {
        for (BlockPos root : nearestFirst(bushes, REACH_FRUIT)) {
            if (recent.contains(root)) {
                continue;
            }
            BlockState s = level.getBlockState(root);
            if (!(s.getBlock() instanceof RaisinBushBlock) || !s.getValue(RaisinBushBlock.STAGE).fruiting()
                    || s.getValue(RaisinBushBlock.BITES) <= 0) {
                continue;
            }
            Vec3 middle = Vec3.atBottomCenterOf(root);
            List<Vec3> berries = new ArrayList<>(RaisinBushBlock.shapeOf(s)
                    .perches(com.antcolonies.savanna.block.bush.RaisinBushShape.quarters(s.getValue(RaisinBushBlock.FACING)))
                    .stream().map(p -> Vec3.atLowerCornerOf(root).add(p.berry())).toList());
            berries.sort((a, b) -> Double.compare(flat(b, middle), flat(a, middle)));
            Food best = null;
            double bestD = Double.MAX_VALUE;
            for (int i = 0; i < Math.min(3, berries.size()); i++) {
                Vec3 tip = berries.get(i);
                Food f = sipAt(Kind.FRUIT, root, tip, inward(middle, tip), FRUIT_TICKS, i);
                double d = f.approach.distanceToSqr(position());
                if (d < bestD && hoverRoom(level, f)) {
                    best = f;
                    bestD = d;
                }
            }
            if (best != null) {
                return best;
            }
        }
        return null;
    }

    private static double flat(Vec3 a, Vec3 b) {
        double dx = a.x - b.x, dz = a.z - b.z;
        return dx * dx + dz * dz;
    }

    /** The nearest living acacia trunk's bark at its lowest two blocks with air in front, its tongue on the bark. */
    @Nullable
    private Food sap(ServerLevel level) {
        for (BlockPos t : nearestFirst(trunks, REACH_SAP)) {
            if (recent.contains(t) || !AcaciaTrunkBlock.weepsSap(level.getBlockState(t)) || woody(level.getBlockState(t.below(2)))) {
                continue;                                // (its lowest two blocks only: the block two down is the ground)
            }
            for (Direction d : Direction.Plane.HORIZONTAL) {
                BlockPos front = t.relative(d);
                BlockState f = level.getBlockState(front);
                if (!level.getBlockState(t).isFaceSturdy(level, t, d) || !f.getCollisionShape(level, front).isEmpty()
                        || !f.getFluidState().isEmpty()) {
                    continue;
                }
                Vec3 out = new Vec3(d.getStepX(), 0, d.getStepZ());
                Vec3 tip = Vec3.atCenterOf(t).add(out.scale(0.5));
                Food here = sipAt(Kind.SAP, t.immutable(), tip, out.reverse(), SAP_TICKS, 0);
                if (sapRoom(level, here, out) && HoverFlight.fits(level, WINGS.body(here.approach))) {
                    return here;
                }
            }
        }
        return null;
    }

    /**
     * Whether its hovering body has room at bark (its wings' box would reach into the trunk, so the box is laid square to
     * the bark: from just off it out past its tail, its wings' span each side, its body's height in the air).
     */
    private static boolean sapRoom(ServerLevel level, Food f, Vec3 out) {
        Vec3 side = new Vec3(-out.z, 0, out.x);
        Vec3 face = f.at.subtract(out.scale(out.dot(f.at.subtract(Vec3.atCenterOf(f.block))) - 0.5));
        Vec3 a = face.add(out.scale(0.014)).add(side.scale(0.31)).add(0, 0.06, 0);
        Vec3 b = face.add(out.scale(0.41)).add(side.scale(-0.31)).add(0, 0.30, 0);
        return HoverFlight.fits(level, new AABB(a, b));
    }

    /** These places within reach of it, nearest first. */
    private List<BlockPos> nearestFirst(List<BlockPos> places, double reach) {
        List<BlockPos> out = new ArrayList<>();
        for (BlockPos p : places) {
            if (p.distToCenterSqr(position()) <= reach * reach) {
                out.add(p);
            }
        }
        out.sort((a, b) -> Double.compare(a.distToCenterSqr(position()), b.distToCenterSqr(position())));
        return out;
    }

    /** Whether its feed is still there (the lily open with nectar, the fruit on the bush, the trunk living). */
    private static boolean stillThere(ServerLevel level, Food f) {
        BlockState s = level.getBlockState(f.block);
        return switch (f.kind) {
            case LILY -> s.getBlock() instanceof RiverLilyBlock && s.getValue(RiverLilyBlock.STAGE).open()
                    && s.getValue(RiverLilyBlock.NECTAR) > 0;
            case FRUIT -> s.getBlock() instanceof RaisinBushBlock && s.getValue(RaisinBushBlock.STAGE).fruiting()
                    && s.getValue(RaisinBushBlock.BITES) > 0;
            case SAP -> AcaciaTrunkBlock.weepsSap(s);
        };
    }

    /** At a feed: in to its tongue's place, {@code feed_sip} its time (a sip of nectar at its end), back out. */
    private void sipping(ServerLevel level) {
        setDeltaMovement(Vec3.ZERO);
        if (food == null) {
            hold(HOLD_SHORTEST);
            return;
        }
        Food f = food;
        int t = phaseTicks;
        turnTo(f.yaw, TURN);
        if (t <= EASE_IN) {
            setPos(sipFrom.lerp(f.at, ease(t / (double) EASE_IN)));
            if (t == EASE_IN) {
                setDoing(SIP);
            }
            return;
        }
        int end = EASE_IN + f.ticks;
        if (t < end) {
            setPos(f.at);
            if (t % 20 == 0 && !stillThere(level, f)) {
                foodGone = true;                         // picked bare, closed or felled under it: it leaves
                phaseTicks = end - 1;
            }
            return;
        }
        if (t == end) {
            setDoing(HOVER);
            if (!foodGone) {
                fed(level, f);
            }
        }
        setPos(f.at.lerp(f.approach, ease((t - end) / (double) EASE_OUT)));
        if (t >= end + EASE_OUT) {
            afterFood(level, f);
        }
    }

    private void fed(ServerLevel level, Food f) {
        switch (f.kind) {
            case LILY -> {
                flowersSipped.add(f.flower);
                if (RiverLilyBlock.sip(level, f.block)) {
                    sips++;
                }
                flowersLeft--;
            }
            case FRUIT -> fruitFeeds++;
            case SAP -> sapFeeds++;
        }
    }

    private void afterFood(ServerLevel level, Food f) {
        food = null;
        if (f.kind == Kind.LILY && !foodGone && flowersLeft > 0) {
            Food again = lily(level, f.block);           // its next flower on the same plant
            if (again != null) {
                food = again;
                if (fly(level, again.approach, Why.FOOD, WINGS.cruise())) {
                    return;
                }
                food = null;
            }
        }
        if (!foodGone || f.kind == Kind.LILY && !flowersSipped.isEmpty()) {
            feedsLeft--;
        }
        remember(f.block);
        hold(HOLD_SHORTEST);
    }

    private void remember(BlockPos p) {
        recent.remove(p);
        recent.addLast(p.immutable());
        while (recent.size() > REMEMBERS) {
            recent.removeFirst();
        }
    }

    // --- lights ---------------------------------------------------------------------------------------------------------------

    /** The lights it circled tonight (cleared each night). */
    private List<BlockPos> lightsTonight() {
        long n = nightNumber();
        if (n != lightsNight) {
            lightsNight = n;
            lightsTonight.clear();
        }
        return lightsTonight;
    }

    /**
     * A light it senses: block light reaching where it is or a point 12 or 20 blocks round it, followed up to where it is
     * brightest, and the block there giving {@link #LIGHT_LEAST} or more (never fire or lava); null when none.
     */
    @Nullable
    BlockPos senseLight(ServerLevel level) {
        BlockPos best = null;
        int bestLight = 0;
        List<BlockPos> samples = new ArrayList<>();
        samples.add(BlockPos.containing(getX(), getY() + 0.2, getZ()));
        for (int far : LIGHT_SENSE) {
            for (int i = 0; i < 8; i++) {
                double a = i * Math.PI / 4;
                double x = getX() + Math.cos(a) * far, z = getZ() + Math.sin(a) * far;
                samples.add(BlockPos.containing(x, Math.max(getY() + 0.2, ground(level, x, z, getY()) + 0.5), z));
            }
        }
        for (BlockPos s : samples) {
            if (!level.isLoaded(s)) {
                continue;
            }
            int l = level.getBrightness(LightLayer.BLOCK, s);
            if (l > bestLight) {
                bestLight = l;
                best = s;
            }
        }
        if (best == null) {
            return null;
        }
        BlockPos at = best;
        for (int step = 0; step < 24; step++) {
            BlockPos up = null;
            int upLight = bestLight;
            for (Direction d : Direction.values()) {
                BlockPos n = at.relative(d);
                if (level.isLoaded(n)) {
                    int l = level.getBrightness(LightLayer.BLOCK, n);
                    if (l > upLight) {
                        upLight = l;
                        up = n;
                    }
                }
            }
            if (up == null) {
                break;
            }
            at = up;
            bestLight = upLight;
        }
        for (BlockPos p : BlockPos.betweenClosed(at.offset(-1, -1, -1), at.offset(1, 1, 1))) {
            BlockState s = level.getBlockState(p);
            if (s.getLightEmission(level, p) >= LIGHT_LEAST && !s.is(BlockTags.FIRE) && s.getFluidState().isEmpty()) {
                return p.immutable();
            }
        }
        return null;
    }

    /** To a light it senses that it has not circled tonight (none within {@link #LIGHT_APART} of one it has). */
    private boolean toLight(ServerLevel level) {
        if (foodsOnly) {
            return false;
        }
        BlockPos src = senseLight(level);
        if (src == null) {
            return false;
        }
        List<BlockPos> done = lightsTonight();
        for (BlockPos l : done) {
            if (l.closerThan(src, LIGHT_APART)) {
                return false;
            }
        }
        done.add(src);
        Vec3 c = Vec3.atCenterOf(src);
        double a0 = Math.atan2(getZ() - c.z, getX() - c.x);
        for (int i = 0; i < 8; i++) {
            double a = a0 + (i % 2 == 0 ? 1 : -1) * (i + 1) / 2 * Math.PI / 4;
            double r = (LOOP_NEAR + LOOP_FAR) / 2;
            Vec3 start = new Vec3(c.x + Math.cos(a) * r, c.y - 0.17, c.z + Math.sin(a) * r);
            if (HoverFlight.fits(level, WINGS.body(start)) && fly(level, start, Why.LIGHT, WINGS.cruise())) {
                light = src;
                return true;
            }
        }
        return false;
    }

    private void startCircle(ServerLevel level) {
        if (light == null) {
            hold(HOLD_SHORTEST);
            return;
        }
        circleUntil = tickCount + CIRCLE_SHORTEST + random.nextInt(CIRCLE_LONGEST - CIRCLE_SHORTEST + 1);
        circleWay = random.nextBoolean() ? 1 : -1;
        setPhase(Phase.FLY, 0);
        if (!nextLoop(level)) {
            endCircle(level);
        }
    }

    /**
     * Its next loop round the light from where it is: points every 36 degrees, each a little nearer or farther and over or
     * under the light (a smooth wave), those with room kept, flown as one curve on from how it is moving.
     */
    private boolean nextLoop(ServerLevel level) {
        for (int i = 0; i < LOOP_TRIES; i++) {
            if (loop(level)) {
                return true;
            }
        }
        return false;
    }

    private boolean loop(ServerLevel level) {
        if (light == null) {
            return false;
        }
        Vec3 c = Vec3.atCenterOf(light);
        double a0 = Math.atan2(getZ() - c.z, getX() - c.x);
        double r0 = LOOP_NEAR + random.nextDouble() * (LOOP_FAR - LOOP_NEAR), r1 = LOOP_NEAR + random.nextDouble() * (LOOP_FAR - LOOP_NEAR);
        double wave = 0.2 + random.nextDouble() * (LOOP_UP - 0.2), phase0 = random.nextDouble() * Math.PI * 2;
        List<Vec3> points = new ArrayList<>();
        Vec3 last = position();
        for (int i = 1; i <= 10; i++) {
            double a = a0 + circleWay * i * Math.PI / 5;
            double r = Mth.lerp(i / 10.0, r0, r1);
            Vec3 p = new Vec3(c.x + Math.cos(a) * r, c.y - 0.17 + wave * Math.sin(2 * a + phase0), c.z + Math.sin(a) * r);
            if (HoverFlight.fits(level, WINGS.body(p)) && WINGS.clear(level, last, p)) {
                points.add(p);
                last = p;
            }
        }
        if (points.size() < 5) {
            return false;
        }
        HoverFlight f = HoverFlight.through(level, WINGS, position(), points, flight != null ? flight.velocity() : getDeltaMovement(),
                CIRCLE_SPEED);
        if (f == null) {
            return false;
        }
        flight = f;
        why = Why.CIRCLE;
        return true;
    }

    /** Its time round the light up: it rests on a wall or the ground within {@link #LIGHT_REST_NEAR} of it. */
    private void endCircle(ServerLevel level) {
        BlockPos l = light;
        light = null;
        lightsCircled++;
        if (l != null) {
            int rest = LIGHT_REST_SHORTEST + random.nextInt(LIGHT_REST_LONGEST - LIGHT_REST_SHORTEST + 1);
            Perch p = lightRest(level, l);
            if (p != null && goPerch(level, p, rest)) {
                return;
            }
        }
        hold(HOLD_SHORTEST);
    }

    /** A wall's face or the ground's top within {@link #LIGHT_REST_NEAR} of a light (not on the light itself). */
    @Nullable
    Perch lightRest(ServerLevel level, BlockPos light) {
        Vec3 c = Vec3.atCenterOf(light);
        List<DeathsHeadHawkMothEntity> others = otherMoths(level, 8);
        Perch best = null;
        double bestScore = Double.MAX_VALUE;
        for (BlockPos p : BlockPos.betweenClosed(light.offset(-3, -3, -3), light.offset(3, 3, 3))) {
            if (p.equals(light)) {
                continue;
            }
            BlockState s = level.getBlockState(p);
            if (s.isAir()) {
                continue;
            }
            List<Perch> spots = new ArrayList<>();
            for (Direction d : Direction.Plane.HORIZONTAL) {
                Perch f = facePerch(level, p, d);
                if (f != null) {
                    spots.add(f);
                }
            }
            BlockPos over = p.above();
            if (s.isFaceSturdy(level, p, Direction.UP) && level.getBlockState(over).getCollisionShape(level, over).isEmpty()
                    && level.getBlockState(over).getFluidState().isEmpty() && !over.equals(light)) {
                float yaw = yawOf(new Vec3(c.x - (p.getX() + 0.5), 0, c.z - (p.getZ() + 0.5)));
                Vec3 at = new Vec3(p.getX() + 0.5, p.getY() + 1.0, p.getZ() + 0.5);
                spots.add(new Perch(at, UP, HoneyBeeEntity.headAt(yaw, 0), yaw, false, p.immutable()));
            }
            for (Perch q : spots) {
                double d = q.at.distanceTo(c);
                if (d > LIGHT_REST_NEAR || d < 0.7) {
                    continue;
                }
                double score = d + random.nextDouble();
                if (score < bestScore && !taken(others, q.at) && HoverFlight.fits(level, WINGS.body(q.approach()))) {
                    best = q;
                    bestScore = score;
                }
            }
        }
        return best;
    }

    // --- the hive raid ---------------------------------------------------------------------------------------------------------

    /**
     * Once a night, into a wild hive within {@link #REACH_HIVE} blocks: calm (not warned, angry or smoked), its comb there
     * (not abandoned or raided, not a swarm's cluster) with {@link #HONEY_LEAST} kg of honey or more, no other moth in it.
     */
    private boolean toHive(ServerLevel level) {
        long night = nightNumber();
        if (raidNight == night || foodsOnly) {
            return false;
        }
        Hive best = null;
        double bestD = REACH_HIVE * REACH_HIVE;
        for (Hive h : HiveBook.get(level).all()) {
            double d = h.pos.distToCenterSqr(position());
            if (d >= bestD || !level.isLoaded(h.pos) || h.bivouac || h.honey < HONEY_LEAST) {
                continue;
            }
            BlockState s = level.getBlockState(h.pos);
            if (!(s.getBlock() instanceof HiveBlock hb) || !HiveBlock.upper(s)) {
                continue;
            }
            HiveStage stage = hb.stage(s);
            if (stage == HiveStage.ABANDONED || stage == HiveStage.RAIDED || stage == HiveStage.STAGE_0) {
                continue;
            }
            if (HiveDefence.mood(level, h.pos) != null || HiveSmoke.smoked(level, h.pos) || raidedByAnother(level, h.pos)) {
                continue;
            }
            best = h;
            bestD = d;
        }
        if (best == null || !hiveLanding(level, best.pos)) {
            return false;
        }
        raidNight = night;                               // (one try a night, whether it gets in or not)
        if (!goPerch(level, landing, RAID_STAY)) {
            endRaid();
            return false;
        }
        why = Why.HIVE;
        boolean dies = forcedFate >= 0 ? forcedFate == 1 : random.nextInt(STUNG_ONE_IN) == 0;
        stungAt = !dies ? -1 : forcedFate == 1 ? 200 : 200 + random.nextInt(RAID_STAY - 300);
        forcedFate = -1;
        return true;
    }

    private boolean raidedByAnother(ServerLevel level, BlockPos hive) {
        for (DeathsHeadHawkMothEntity o : otherMoths(level, REACH_HIVE + 8)) {
            if (hive.equals(o.raidHive)) {
                return true;
            }
        }
        return false;
    }

    /**
     * Where it lands at a hive and crawls to ({@link #landing}, {@link #crawlTo}): on a hanging comb, on the curtain of bees
     * on its side nearest it, crawling up among them; at a closed hollow, on the front of its hole's lip, over onto the sill
     * and in through the mouth, as into a moth's own hole ({@link #holePerch}); opened, on the guards' apron, crawling up
     * into it.
     */
    private boolean hiveLanding(ServerLevel level, BlockPos upper) {
        BlockState s = level.getBlockState(upper);
        if (!(s.getBlock() instanceof HiveBlock hb)) {
            return false;
        }
        int q = HiveModels.quarterTurns(s);
        raidHole = false;
        if (hb instanceof CavityHiveBlock && !s.getValue(CavityHiveBlock.OPENED)) {
            if (HiveSlots.wayIn(hb.stage(s).getSerializedName(), false).length == 0) {
                return false;                            // (no bees live there)
            }
            Perch land = holePerch(upper, q, "step", false);   // the hole's way in, as to a moth's roost
            if (!HoverFlight.fits(level, WINGS.body(land.approach()))) {
                return false;
            }
            landing = land;
            raidHollow = true;
            raidHole = true;
            raidTurns = q;
        } else if (hb instanceof CavityHiveBlock) {
            float[][] way = HiveSlots.wayIn(hb.stage(s).getSerializedName(), true);
            if (way.length == 0) {
                return false;
            }
            float[] low = way[0], high = way[1];
            HiveSlots.Spot a = HiveSlots.spot(upper, low, q, PROUD), b = HiveSlots.spot(upper, high, q, PROUD);
            Vec3 out = new Vec3(a.out().x, 0, a.out().z);
            if (out.lengthSqr() < 1.0E-4) {
                return false;
            }
            out = out.normalize();
            Perch land = new Perch(a.at(), out, UP, yawOf(out.reverse()), true, upper.immutable());
            if (!HoverFlight.fits(level, WINGS.body(land.approach()))) {
                return false;
            }
            landing = land;
            raidHollow = true;
            crawlTo = new Vec3(b.at().x, Math.max(b.at().y, a.at().y) + 0.1, b.at().z);
        } else {
            Perch best = null;
            double bestDot = -2;
            for (float[] slot : HiveSlots.shown(hb, s)) {
                HiveSlots.Spot sp = HiveSlots.spot(upper, slot, q, PROUD);
                Vec3 n = sp.out();
                if (Math.abs(n.y) > 0.35) {
                    continue;                            // (its sides only: it clings head up)
                }
                Vec3 out = new Vec3(n.x, 0, n.z).normalize();
                Vec3 toMe = new Vec3(getX() - sp.at().x, 0, getZ() - sp.at().z);
                double dot = toMe.lengthSqr() < 1.0E-6 ? 0 : toMe.normalize().dot(out) - Math.abs(sp.at().y - (upper.getY() + 0.1)) * 0.2;
                if (dot <= bestDot) {
                    continue;
                }
                Vec3 head = UP.subtract(n.scale(n.y)).normalize();
                Perch p = new Perch(sp.at(), n.normalize(), head, yawOf(out.reverse()), true, upper.immutable());
                if (HoverFlight.fits(level, WINGS.body(p.approach()))) {
                    best = p;
                    bestDot = dot;
                }
            }
            if (best == null) {
                return false;
            }
            landing = best;
            raidHollow = false;
            crawlTo = best.at.add(best.head.scale(CRAWL_IN));
        }
        raidHive = upper.immutable();
        raidOut = landing.out;
        return true;
    }

    /** Crawls (Neon's {@code walk}, at its pace) from one place to another on what it clings to (a hive's way in or out). */
    private void startCrawl(Vec3 from, Vec3 to, boolean out) {
        crawlFrom = from;
        crawlTo = to;
        Perch on = perch;
        Quaternionf turn = on != null ? on.turn() : entityData.get(DATA_SURFACE);
        float yaw = on != null ? on.yaw : getYRot();
        Perch end = on != null ? new Perch(to, on.out, on.head, on.yaw, true, on.on) : null;
        startWay(List.of(new Leg(from, to, turn, turn, WALK, walkTicks(from, to), yaw)), out ? WayEnd.RAID_OUT : WayEnd.RAID_IN, end);
    }

    /** How long it walks from one place to another (ticks: Neon's {@code walk} at its pace, 6.5 px a second). */
    private int walkTicks(Vec3 from, Vec3 to) {
        double pace = 0.0609 * getScale() / 20.0;
        return Math.max(1, (int) Math.ceil(from.distanceTo(to) / pace));
    }

    /** A walk from one perch to the next, its body turned from the one's way to the other's as it goes. */
    private Leg walk(Perch from, Perch to) {
        return new Leg(from.at, to.at, from.turn(), to.turn(), WALK, walkTicks(from.at, to.at), to.yaw);
    }

    /** Starts a way (its legs in turn), ending on {@code last} with what {@code end} says. */
    private void startWay(List<Leg> legs, WayEnd end, @Nullable Perch last) {
        way.clear();
        way.addAll(legs);
        wayEnd = end;
        wayLast = last;
        flight = null;
        nextLeg();
    }

    private void nextLeg() {
        Leg leg = way.peekFirst();
        if (leg == null) {
            return;
        }
        if (leg.doing == LAND) {
            entityData.set(DATA_SURFACE, leg.turnTo);    // (turned from the air onto where it lands, as a landing)
        } else if (leg.doing != HOVER) {
            entityData.set(DATA_SURFACE, leg.turnFrom);  // (a takeoff turns from here into the air)
        }
        setDoing(leg.doing);
        setPhase(Phase.CRAWL, leg.ticks);
    }

    /** On its way: each leg's place a tick (a walk at its pace, the rest eased), its body turned along a walk. */
    private void crawling(ServerLevel level) {
        setDeltaMovement(Vec3.ZERO);
        Leg leg = way.peekFirst();
        if (leg == null) {
            endWay();
            return;
        }
        if (hole != null && (wayEnd == WayEnd.ROOST || wayEnd == WayEnd.LEAVE) && holeKind(level) == 0) {
            holeGone();                                  // the hole broken under it on its way: off at once
            return;
        }
        double t = Math.min(1.0, phaseTicks / (double) leg.ticks);
        boolean walking = leg.doing == WALK;
        setPos(leg.from.lerp(leg.to, walking ? t : ease(t)));
        turnTo(leg.yaw, leg.doing == HOVER ? TURN : TURN / 2);
        if (walking && !leg.turnFrom.equals(leg.turnTo)) {
            entityData.set(DATA_SURFACE, new Quaternionf(leg.turnFrom).slerp(leg.turnTo, (float) ease(t)));
        }
        if (phaseTicks < leg.ticks) {
            return;
        }
        way.removeFirst();
        if (way.isEmpty()) {
            endWay();
        } else {
            nextLeg();
        }
    }

    /** At its way's end: on its roost in its hole; out on the sill; in a hive (among the bees, or hidden in a hollow); out of one. */
    private void endWay() {
        Perch last = wayLast;
        wayLast = null;
        way.clear();
        switch (wayEnd) {
            case ROOST -> {
                if (last != null) {
                    sitAt(last, REST_SHORTEST);
                }
                inHole = true;
            }
            case LEAVE -> {
                inHole = false;
                hole = null;
                roostTried = false;                      // (by day it looks for a roost again from the sill)
                if (last != null) {
                    sitAt(last, 1);                      // on the sill: it takes off from here
                } else {
                    setPhase(Phase.PERCHED, 1);
                }
            }
            case RAID_IN -> {
                setDoing(CALM);
                if (last != null) {
                    perch = last;
                    entityData.set(DATA_SURFACE, last.turn());
                }
                if (raidHive == null) {
                    setPhase(Phase.PERCHED, 1);
                } else if (raidHollow) {
                    setInvisible(true);                  // gone into the hollow
                    setPhase(Phase.HIDDEN, RAID_STAY);
                } else {
                    setPhase(Phase.HIVE, RAID_STAY);     // still among the bees, drinking
                }
            }
            case RAID_OUT -> {
                endRaid();
                if (last != null) {
                    sitAt(last, 1);                      // out: it takes off from here
                } else {
                    setDoing(CALM);
                    setPhase(Phase.PERCHED, 1);
                }
            }
        }
    }

    /** Among a comb's bees ({@code hidden}: inside a hollow): a minute, unless the bees kill it; then its honey, and out. */
    private void inHive(ServerLevel level, boolean hidden) {
        setDeltaMovement(Vec3.ZERO);
        if (perch != null) {
            setPos(perch.at);
            turnTo(perch.yaw, TURN);
        }
        if (stungAt >= 0 && phaseTicks >= stungAt) {
            stungToDeath(level);
            return;
        }
        if (phaseTicks < phaseFor) {
            return;
        }
        drinkHoney(level);
        raids++;
        if (hidden && raidHole && raidHive != null) {
            setInvisible(false);                         // out through the mouth, head first, onto the sill
            Perch inside = holePerch(raidHive, raidTurns, "inside", true), sill = holePerch(raidHive, raidTurns, "sill", true);
            perch = inside;
            setPos(inside.at);
            startWay(List.of(walk(inside, sill)), WayEnd.RAID_OUT, sill);
            return;
        }
        if (hidden && perch != null) {
            setInvisible(false);                         // out head first, down the bark onto the apron
            Perch down = new Perch(perch.at, perch.out, DOWN, perch.yaw, true, perch.on);
            perch = down;
            entityData.set(DATA_SURFACE, down.turn());
            startCrawl(down.at, landingSpotOfHollow(), true);
            return;
        }
        endRaid();
        setPhase(Phase.PERCHED, 1);
    }

    /** A hollow's apron spot it crawls back out to (the spot it landed on: its crawl's start). */
    private Vec3 landingSpotOfHollow() {
        return crawlFrom;
    }

    private void drinkHoney(ServerLevel level) {
        if (raidHive == null) {
            return;
        }
        HiveBook book = HiveBook.get(level);
        Hive h = book.at(raidHive);
        if (h != null) {
            h.honey = Math.max(0.0, h.honey - HONEY_DRUNK);
            book.setDirty();
        }
        feedsLeft--;
    }

    /** The bees found it out: it dies where it is, and its body falls out (off the comb, out of the slit) to lie there. */
    private void stungToDeath(ServerLevel level) {
        setInvisible(false);
        if (raidHole && raidHive != null) {              // out of the mouth, its whole box clear of the bark, to fall
            Vec3 lip = holePerch(raidHive, raidTurns, "step", false).at;
            setPos(new Vec3(lip.x, position().y, lip.z).add(raidOut.scale(getBbWidth() / 2 + 0.05)));
        } else {
            setPos(position().add(raidOut.scale(0.3)));
        }
        stung = true;
        endRaid();
        hurt(damageSources().generic(), Float.MAX_VALUE);
    }

    private void endRaid() {
        raidHive = null;
        raidHole = false;
        stungAt = -1;
    }

    // --- its watch and its warning ------------------------------------------------------------------------------------------------

    /**
     * Resting, a player near sets off its warning (not one in creative's spectator mode); in a hole, a player's eyes that
     * near the hole's mouth (looking in).
     */
    private void watch(ServerLevel level) {
        if (phase != Phase.PERCHED || doing() != CALM || alarmFrom != null) {
            return;
        }
        Vec3 mouth = inHole && hole != null ? HiveSlots.place(hole, HiveSlots.mouth(), holeTurns(holeFacing)) : null;
        for (Player p : level.getEntitiesOfClass(Player.class, getBoundingBox().inflate(PLAYER_NEAR + 2), p -> p.isAlive() && !p.isSpectator())) {
            double reach = p.isCrouching() ? CROUCHER_NEAR : PLAYER_NEAR;
            if ((mouth != null ? p.getEyePosition().distanceTo(mouth) : distanceTo(p)) < reach) {
                warn(p.position());
                return;
            }
        }
    }

    /** Its wings up, the flash of yellow and its squeak, its wings folded again; then it flies off from {@code from}. */
    private void warn(Vec3 from) {
        alarmFrom = from;
        squeaked = false;
        setDoing(SQUEAK_IN);
    }

    /** Off 6 to 12 blocks from a danger (by day to another hole or bark roost within 32 blocks, away from it). */
    private void flyFrom(ServerLevel level, Vec3 from) {
        food = null;
        light = null;
        endRaid();
        if (!night()) {
            if (goHole(level, REACH_ROOST, from)) {
                return;
            }
            Perch p = roostPerch(level, REACH_ROOST, from);
            if (p != null && p.at.distanceTo(from) >= AWAY_NEAR && goPerch(level, p, REST_SHORTEST)) {
                roostTried = true;                       // (it stays on that bark today)
                return;
            }
        }
        double a = Math.atan2(getZ() - from.z, getX() - from.x) + (random.nextDouble() - 0.5) * Math.PI / 3;
        for (int tries = 0; tries < 6; tries++) {
            double far = AWAY_NEAR + random.nextDouble() * (AWAY_FAR - AWAY_NEAR);
            double x = getX() + Math.cos(a) * far, z = getZ() + Math.sin(a) * far;
            Vec3 to = new Vec3(x, Math.max(ground(level, x, z, getY()) + 1.5, getY()) + random.nextDouble(), z);
            if (fly(level, to, Why.AWAY, WINGS.cruise())) {
                return;
            }
            a += (tries % 2 == 0 ? 1 : -1) * (tries + 1) * Math.PI / 6;
        }
        if (phase != Phase.PERCHED) {
            hold(HOLD_SHORTEST);
        }
    }

    /** Hit: resting, its warning and off; in the air, its squeak and off. */
    @Override
    protected void hurtBy(DamageSource source) {
        if (!(level() instanceof ServerLevel level)) {
            return;
        }
        Entity by = source.getEntity();
        Vec3 from = by != null ? by.position() : position().add(random.nextDouble() - 0.5, 0, random.nextDouble() - 0.5);
        if (phase == Phase.CRAWL && (wayEnd == WayEnd.ROOST || wayEnd == WayEnd.LEAVE)) {
            squeaks++;                                   // on its way into or out of its hole: a squeak, and its way goes on
            playSound(SavannaSounds.MOTH_SQUEAK.get(), 0.9F, 0.9F + random.nextFloat() * 0.2F);
            alarmFrom = from;                            // (in: straight back out; out: off from the sill)
            return;
        }
        if (phase == Phase.CRAWL || phase == Phase.HIVE || phase == Phase.HIDDEN) {
            endRaid();
            way.clear();
            wayLast = null;
            setInvisible(false);
            if (perch != null) {
                perch = new Perch(position(), perch.out, perch.head, perch.yaw, true, perch.on);
            }
            setPhase(Phase.PERCHED, 1);                  // (sitting where it is, on the comb or the bark)
        }
        if (phase == Phase.PERCHED) {
            if (doing() == CALM) {
                warn(from);
            } else {
                alarmFrom = from;
            }
            return;
        }
        squeaks++;
        playSound(SavannaSounds.MOTH_SQUEAK.get(), 0.9F, 0.9F + random.nextFloat() * 0.2F);
        if (phase == Phase.SIP && food != null) {
            setPos(food.approach);                       // (out from the flower or the bark first)
        }
        landing = null;
        flyFrom(level, from);
    }

    // --- in the world (the spawning check list, CLAUDE.md) -----------------------------------------------------------------------

    @Override
    public SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, MobSpawnType spawnType, @Nullable SpawnGroupData data) {
        SpawnGroupData out = super.finalizeSpawn(level, difficulty, spawnType, data);
        setCoat(level.getRandom().nextInt(MIDNIGHT_ONE_IN) == 0 ? MIDNIGHT : CLASSIC);
        setHome(blockPosition());
        feedsLeft = FEEDS_FEWEST + level.getRandom().nextInt(FEEDS_MOST - FEEDS_FEWEST + 1);
        settleWhereItIs();
        if (spawnType == MobSpawnType.NATURAL && !night()) {
            intoHole(level.getLevel(), SPAWN_HOLE);      // by day put on bark: in a free hole near instead
        }
        return out;
    }

    /**
     * Put down (spawned, an egg, a summon, a test): beside a block's side within 0.6 blocks it clings to it (tree bark,
     * or any wall); within 0.6 under a leaf it hangs from it; on the ground or a plant's top it sits there; else it hovers.
     */
    void settleWhereItIs() {
        settle = false;
        BlockPos in = blockPosition();
        BlockPos under = BlockPos.containing(getX(), getY() - 0.01, getZ());
        BlockState s = level().getBlockState(under);
        boolean onGround = getY() - under.getY() <= 1.01 && s.isFaceSturdy(level(), under, Direction.UP);
        BlockState plant = level().getBlockState(in);
        boolean onPlant = DragonflyEntity.plantTop(level(), in, plant);
        int rest = night() ? 40 + random.nextInt(61) : REST_SHORTEST;
        Perch best = null;
        double bestD = 0.6;
        for (Direction d : Direction.Plane.HORIZONTAL) {
            BlockPos on = in.relative(d);
            Perch p = (onGround || onPlant) && !woody(level().getBlockState(on)) ? null : facePerch(level(), on, d.getOpposite());
            if (p == null) {
                continue;
            }
            double far = Math.abs((getX() - p.at.x) * d.getStepX() + (getZ() - p.at.z) * d.getStepZ());
            if (far < bestD) {
                Vec3 side = new Vec3(-p.out.z, 0, p.out.x);
                double along = (getX() - p.at.x) * side.x + (getZ() - p.at.z) * side.z;
                Vec3 at = p.at.add(side.scale(Mth.clamp(along, -0.3, 0.3)));
                Perch slid = new Perch(new Vec3(at.x, Mth.clamp(getY() + 0.15, on.getY() + 0.25, on.getY() + 0.75), at.z), p.out, p.head,
                        p.yaw, true, p.on);
                if (clingRoom(level(), slid)) {
                    best = slid;
                    bestD = far;
                }
            }
        }
        if (best != null) {
            sitAt(best, rest);
            return;
        }
        Perch hang = onGround || onPlant ? null : underLeaf(level(), BlockPos.containing(getX(), getY() + 0.6, getZ()), getYRot());
        if (hang != null && hang.at.y - getY() <= 0.6) {
            sitAt(hang, rest);                           // just under a leaf: hanging from it
            return;
        }
        if (onGround || onPlant) {
            double y = onPlant ? in.getY() + plant.getShape(level(), in).max(Direction.Axis.Y) : getY();
            sitAt(new Perch(new Vec3(getX(), y, getZ()), UP, HoneyBeeEntity.headAt(getYRot(), 0), getYRot(), false, onPlant ? in : under),
                    rest);
        } else {
            perch = null;
            hold(HOLD_SHORTEST);
        }
    }

    /**
     * Where one may spawn by itself (Minecraft's spawner draws one height in the column, the group keeps it): at night
     * in the air 1 to 4 blocks over dry land; by day only beside tree bark 1 to 3 blocks over the ground (set clinging to it
     * by {@link #settleWhereItIs}).
     */
    public static boolean canSpawn(EntityType<DeathsHeadHawkMothEntity> type, LevelAccessor level, MobSpawnType reason, BlockPos pos, RandomSource random) {
        if (!(level instanceof Level l)) {
            return false;
        }
        BlockState here = level.getBlockState(pos);
        if (!here.getCollisionShape(level, pos).isEmpty() || !here.getFluidState().isEmpty()) {
            return false;
        }
        long t = com.antcolonies.colony.Colony.dayTimeAt(l, pos) % 24000L;
        if (t >= DUSK && t < DAWN) {
            int ground = com.antcolonies.colony.GroundTop.y(level, pos.getX(), pos.getZ()); // under a crown too (BUGS 641)
            int over = pos.getY() - ground;
            return over >= 1 && over <= 4 && level.getFluidState(new BlockPos(pos.getX(), ground - 1, pos.getZ())).isEmpty();
        }
        int over = 0;
        BlockPos.MutableBlockPos p = pos.mutable();
        while (over <= 3) {
            p.move(Direction.DOWN);
            BlockState b = level.getBlockState(p);
            if (!b.getCollisionShape(level, p).isEmpty() || !b.getFluidState().isEmpty()) {
                break;
            }
            over++;
        }
        if (over < 1 || over > 3 || !level.getFluidState(p).isEmpty()) {
            return false;
        }
        for (Direction d : Direction.Plane.HORIZONTAL) {
            BlockPos on = pos.relative(d);
            if (woody(level.getBlockState(on)) && facePerch(level, on, d.getOpposite()) != null) {
                return true;
            }
        }
        return false;
    }

    /** Only other mobs in the way stop a spawn (it clings to bark beside its spot after). */
    @Override
    public boolean checkSpawnObstruction(LevelReader level) {
        return level.isUnobstructed(this);
    }

    /** Gone once no player is within the insects' reach; kept while named or led. */
    @Override
    public boolean removeWhenFarAway(double distanceToClosestPlayer) {
        return distanceToClosestPlayer > PreyInsect.KEEP_NEAR * PreyInsect.KEEP_NEAR && !hasCustomName() && !led;
    }

    // --- saving ------------------------------------------------------------------------------------------------------------------

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putByte("Coat", (byte) coat());
        tag.putInt("FeedsLeft", feedsLeft);
        tag.putLong("RaidNight", raidNight);
        if (hole != null && (inHole || !way.isEmpty() && (wayEnd == WayEnd.ROOST || wayEnd == WayEnd.LEAVE))) {
            tag.putLong("Hole", hole.asLong());          // (in it, or on its way in or out: back in it when loaded)
            tag.putByte("HoleFacing", (byte) holeFacing.get3DDataValue());
        }
        if (phase == Phase.PERCHED && perch != null && raidHive == null) {
            tag.putDouble("PerchX", perch.at.x);
            tag.putDouble("PerchY", perch.at.y);
            tag.putDouble("PerchZ", perch.at.z);
            tag.putDouble("OutX", perch.out.x);
            tag.putDouble("OutY", perch.out.y);
            tag.putDouble("OutZ", perch.out.z);
            tag.putDouble("HeadX", perch.head.x);
            tag.putDouble("HeadY", perch.head.y);
            tag.putDouble("HeadZ", perch.head.z);
            tag.putFloat("PerchYaw", perch.yaw);
            tag.putBoolean("Face", perch.face);
            if (perch.on != null) {
                tag.putLong("On", perch.on.asLong());
            }
        }
    }

    /** (A summon may name its coat: {@code {Coat:1b}} the Midnight Obsidian.) */
    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.contains("Coat")) {
            setCoat(tag.getByte("Coat"));
        }
        if (tag.contains("FeedsLeft")) {
            feedsLeft = tag.getInt("FeedsLeft");
        }
        if (tag.contains("RaidNight")) {
            raidNight = tag.getLong("RaidNight");
        }
        if (tag.contains("PerchY")) {
            Perch p = new Perch(new Vec3(tag.getDouble("PerchX"), tag.getDouble("PerchY"), tag.getDouble("PerchZ")),
                    new Vec3(tag.getDouble("OutX"), tag.getDouble("OutY"), tag.getDouble("OutZ")),
                    new Vec3(tag.getDouble("HeadX"), tag.getDouble("HeadY"), tag.getDouble("HeadZ")), tag.getFloat("PerchYaw"),
                    tag.getBoolean("Face"), tag.contains("On") ? BlockPos.of(tag.getLong("On")) : null);
            perch = p;
            perchYaw = p.yaw;
            flight = null;
            entityData.set(DATA_SURFACE, p.turn());
            setDoing(CALM);
            setPhase(Phase.PERCHED, REST_SHORTEST);
            settle = false;
            onRoost = p.face;                            // (the block is read on its first tick by its roost)
        } else {
            perch = null;
            settle = true;                               // (the world read on its first tick, not while it loads)
        }
        if (tag.contains("Hole")) {
            hole = BlockPos.of(tag.getLong("Hole"));
            holeFacing = Direction.from3DDataValue(tag.getByte("HoleFacing"));
            settleHole = true;                           // (its first tick: back in it, or outside it gone)
            settle = false;
        }
    }

    @Override
    protected String aboutMore() {
        return super.aboutMore() + ", " + (coat() == MIDNIGHT ? "midnight" : "classic") + ", " + phase
                + (phase == Phase.FLY ? " (" + why + ")" : "") + (outNow() ? ", out" : ", resting") + ", feeds left " + feedsLeft
                + ", sips " + sips + ", raids " + raids;
    }

    @Override
    public void filmFacts(java.util.Map<String, Object> out) {
        super.filmFacts(out);
        out.put("phase", phase.name());
        out.put("why", why.name());
        // its tree hole: none, flying to one, on its way in or out, in it
        out.put("hole", inHole && way.isEmpty() ? "in" : hole != null && !way.isEmpty() ? "way" : hole != null ? "to" : "none");
        // hanging under a leaf (perched belly up), or landing to hang there
        Perch p = phase == Phase.LAND ? landing : perch;
        out.put("hang", p != null && p.out.y < -0.5 ? (phase == Phase.LAND ? "landing" : "yes") : "no");
    }

    // --- for tests -----------------------------------------------------------------------------------------------------------------

    public Phase phaseForTests() {
        return phase;
    }

    public Why whyForTests() {
        return why;
    }

    @Nullable
    public Vec3 perchForTests() {
        return perch != null ? perch.at : null;
    }

    /** Whether it clings to a face (bark, a wall, a comb, a leaf's underside) now. */
    public boolean onFaceForTests() {
        return perch != null && perch.face && phase == Phase.PERCHED;
    }

    /** Whether it hangs under a leaf now (belly up, its back to the ground), and the leaf. */
    @Nullable
    public BlockPos underLeafForTests() {
        return perch != null && phase == Phase.PERCHED && perch.out.y < -0.5 && perch.on != null
                && level().getBlockState(perch.on).is(BlockTags.LEAVES) ? perch.on : null;
    }

    /** How many crown leaves its last look round found to hang under. */
    public int canopyForTests() {
        return canopy.size();
    }

    @Nullable
    public Kind feedingForTests() {
        return food != null ? food.kind : null;
    }

    public int sipsForTests() {
        return sips;
    }

    public int fruitFeedsForTests() {
        return fruitFeeds;
    }

    public int sapFeedsForTests() {
        return sapFeeds;
    }

    public int raidsForTests() {
        return raids;
    }

    public int lightsCircledForTests() {
        return lightsCircled;
    }

    public int squeaksForTests() {
        return squeaks;
    }

    public boolean stungForTests() {
        return stung;
    }

    @Nullable
    public BlockPos raidHiveForTests() {
        return raidHive;
    }

    @Nullable
    public BlockPos lightForTests() {
        return light;
    }

    /** The look round's last cost (nanoseconds) and what it found: lilies, bushes, bark blocks. */
    public long scanNanosForTests() {
        return scanNanos;
    }

    public int[] scanFoundForTests() {
        return new int[] {lilies.size(), bushes.size(), trunks.size()};
    }

    public void setFeedsLeftForTests(int n) {
        feedsLeft = n;
    }

    /** A raid tonight forgotten (so a test may send it again), and whether the bees kill it this time. */
    public void setRaidForTests(boolean dies) {
        raidNight = Long.MIN_VALUE;
        forcedFate = dies ? 1 : 0;
    }

    private int forcedFate = -1;
    /** For tests: lights and hives left alone (another test's near). */
    private boolean foodsOnly;

    public void setFoodsOnlyForTests(boolean only) {
        foodsOnly = only;
    }

    /** Its time round a light is up now. */
    public void endCircleSoonForTests() {
        circleUntil = tickCount;
    }

    /** Its rest cut short (it goes on at once). */
    public void endRestForTests() {
        if (phase == Phase.PERCHED) {
            phaseFor = Math.min(phaseFor, phaseTicks + 1);
        }
    }

    /** Whether it sits in a tree hole now (on its roost there), and the hole (its upper block) it has or goes to. */
    public boolean inHoleForTests() {
        return inHole && phase == Phase.PERCHED;
    }

    @Nullable
    public BlockPos holeForTests() {
        return hole;
    }

    /** What it is doing, for a soak's notes: its phase, why, its roost try, its hole, where it lands. */
    public String stateForTests() {
        return String.format(java.util.Locale.ROOT, "%s %d/%d, why %s, roost tried %s, on roost %s, hole %s%s, refused %s, landing %s", phase,
                phaseTicks, phaseFor, why, roostTried, onRoost, hole == null ? "none" : hole.toShortString(), inHole ? " (in)" : "",
                refusedHole == null ? "none" : refusedHole.toShortString(), landing == null ? "none" : landing.on == null ? "air" : landing.on.toShortString());
    }

    /**
     * Why it does not roost in this hole now (a soak's measure, {@code watch/HoleSoak}): asks the hole rule's own questions
     * in its order (listed, in reach, free, among the nearest it tries, a flight to its lip).
     */
    public String roostWhyForTests(BlockPos h) {
        if (!(level() instanceof ServerLevel level)) {
            return "not on the server";
        }
        double d = Math.sqrt(h.distToCenterSqr(position()));
        if (TreeHoles.get(level).at(h) == null) {
            return "not listed";
        }
        if (d > Math.min(REACH_HOLE, holeReach)) {
            return String.format(java.util.Locale.ROOT, "out of reach (%.0f)", d);
        }
        if (h.equals(refusedHole)) {
            return "the hole it refused or left today";
        }
        if (holesTaken(level).contains(h)) {
            return "another moth has it";
        }
        BlockState s = level.getBlockState(h);
        if (!TreeHoleBlock.is(s) || !TreeHoleBlock.upper(s)) {
            return "no hole block";
        }
        Perch step = holePerch(h, holeTurns(s.getValue(TreeHoleBlock.FACING)), "step", false);
        if (!HoverFlight.fits(level, WINGS.body(step.approach()))) {
            return "no room in front of its lip";
        }
        List<BlockPos> free = freeHoles(level, REACH_HOLE, null);
        int i = free.indexOf(h);
        Vec3 from = perch != null && phase == Phase.PERCHED ? perch.approach() : position();
        String nth = i < 0 ? "not among its free holes" : "its free hole " + (i + 1) + " of " + free.size() + " by nearness";
        boolean way = new Vec3(step.approach().x - from.x, 0, step.approach().z - from.z).length() > LONG_FLIGHT
                && HoverFlight.through(level, WINGS, from, cruiseWay(level, from, step.approach()), Vec3.ZERO, WINGS.cruise()) != null;
        boolean search = !way && HoverFlight.plan(level, WINGS, from, step.approach(), Vec3.ZERO, WINGS.cruise()) != null;
        return String.format(java.util.Locale.ROOT, "%s; %s (%.0f blocks)", nth,
                way ? "its cruise way there is clear" : search ? "the route search finds a way" : "no flight there: its cruise way is blocked and the route search finds none",
                d);
    }

    /** How far it looks for a tree hole (a test's own holes only: other tests' holes are on the same list). */
    /** Its flights over the treetops so far in this server (a soak's measure): planned, found, and their time. */
    /** A day roost chosen, for a soak's measure: which kind, and how near the nearest of each was. */
    private void countRoost(Perch p) {
        if (p.out.y < -0.5) {
            roostLeaves++;
        } else {
            roostBark++;
        }
        if (canopy.isEmpty()) {
            roostNoCanopy++;
        }
        roostBarkNear += nearestOf(trunks);
        roostLeafNear += nearestOf(canopy);
    }

    private double nearestOf(List<BlockPos> list) {
        double best = REACH_ROOST;
        for (BlockPos q : list) {
            best = Math.min(best, Math.sqrt(q.distToCenterSqr(position())));
        }
        return best;
    }

    public static String roostsForSoaks() {
        long n = roostBark + roostLeaves;
        return String.format(java.util.Locale.ROOT, "day roosts out of a hole: bark %d, leaves %d (%d with no crown leaf in reach), nearest bark %.1f, "
                + "nearest leaf %.1f blocks on average", roostBark, roostLeaves, roostNoCanopy, n == 0 ? 0.0 : roostBarkNear / n,
                n == 0 ? 0.0 : roostLeafNear / n);
    }

    public static String overTheTopsForSoaks() {
        return String.format(java.util.Locale.ROOT, "over the treetops %d planned, %d found, %.2f ms each, %.2f ms at most", overPlanned,
                overFound, overPlanned == 0 ? 0.0 : overNanos / 1e6 / overPlanned, overWorstNanos / 1e6);
    }

    public void setHoleReachForTests(int reach) {
        holeReach = reach;
    }

    private int holeReach = REACH_HOLE;

    /** Its look round done again now (a test changed the blocks). */
    public void rescanForTests() {
        scannedFrom = null;
    }

    public void scanForTests() {
        if (level() instanceof ServerLevel level) {
            scan(level);
        }
    }
}
