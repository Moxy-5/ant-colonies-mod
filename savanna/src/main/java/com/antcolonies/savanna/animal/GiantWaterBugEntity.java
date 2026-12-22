package com.antcolonies.savanna.animal;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import javax.annotation.Nullable;

import com.antcolonies.colony.Colony;
import com.antcolonies.entity.body.BlockMoves;
import com.antcolonies.entity.body.Placement;
import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.block.HippoGrassBlock;
import com.antcolonies.savanna.block.ReedBlock;
import com.antcolonies.savanna.block.plant.BlueNileLotusBlock;
import com.antcolonies.savanna.registry.WoodlandPlantBlocks;
import com.antcolonies.season.Seasons;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.Bucketable;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import software.bernie.geckolib.animation.RawAnimation;

/**
 * The giant water bug, the "toe-biter" ({@code docs/plans/giant-water-bug-game.md}, "my picks" there; Neon's card
 * {@code docs/handoff/giant_water_bug.md}): a big flat bug of still and slow water, fun first, inspired by the real
 * <i>Lethocerus</i>.
 *
 * <p>Step 1, the bug in the water: it lives round its home water. It hangs head down just under the surface from a hang
 * spot within {@link #REACH} blocks of home ({@code hang_breathe}, the clip carrying the tilt), the tips of its breathing
 * straps at the surface: best a reed stem standing in the water, then the edge of a floating mat or pad (hippo grass, a
 * lily pad, the lotus), then the bank, always the top block of the water, facing out over open water with its back to what
 * it clings to ({@link #hangsNear}). It swims between spots ({@code swim}, 0.6 blocks a second) on the flight planner the
 * bees, the dragonfly and the moth fly on ({@link HoverFlight}, taught water); after {@link #MOVE_ON} empty ticks hungry
 * it moves to another spot. Hit, it darts off along the bottom ({@code swim_fast}) and settles there. It breathes at the
 * surface, so it never drowns (it is in Minecraft's {@code can_breathe_under_water} entity tag); in the water its phases place it every tick (no physics), so it never sinks or drifts while
 * it lives. Dead, it sinks to the bed. Out of the water (put on land) it drops to the ground and keeps still
 * ({@code idle}) for now: crawling and flying back are steps 3 and 4.
 *
 * <p>Step 2, the hunt: hungry ({@link #hungry}), hanging at its spot, prey whose middle comes within {@link #STRIKE_REACH}
 * of its claws ahead of it is struck ({@code strike}, its body lunging at most {@link #LUNGE_MOST}); at the clip's
 * {@code hold} note ({@link #HOLD_AT}) it is caught if still within {@link #CATCH_REACH}, else missed; either way the barbs
 * and tadpoles near burst away. Slow prey within {@link #STALK_FROM} (a still tadpole, a snail, a young frog; never the
 * quick barbs and fry) it lets go for and swims at slowly ({@link #STALK_SPEED}), striking from the swim. Its prey is
 * whatever its holds file holds ({@link Holds}: tadpoles, barbs, tilapia fry, snails, young bullfrogs) drawn no longer than
 * the file's longest, in the water, free, never a named one or one from a bucket ({@link #takes}). Caught, the prey rides
 * it and is drawn at its claws' bone by its renderer ({@link Placement.DrawsRider}), playing its own held clip, thrashing
 * {@link #VENOM_TICKS} then weak ({@link #heldPace}); the bug drifts back to its spot (or up to the surface after a stalk)
 * and feeds in {@code hold_feed} for {@link #FEED_TICKS}, then lets go of an empty skin (gone in a few bubbles) and is full
 * for 6 game hours, 12 after a barb or a young frog. Hungry with nothing in reach for {@link #MOVE_ON} it moves to the spot
 * nearest the nearest prey it sees within {@link #SEES} blocks. Hit while feeding it drops its prey (dead once the venom has
 * worked) and darts off.
 *
 * <p>Step 3, danger: in the water it keeps watch ({@link #watch}, while it hangs, swims to a spot or stalks; not on a dart,
 * not with prey in its claws). A player in the water whose feet come within {@link #TOE_REACH} of its claws ahead of it gets
 * its strike at the feet ({@code strike}, {@link #TOE_BITE} at the clip's {@code hold} note; a creative player is never
 * hurt), and it darts off. A player in the water within {@link #PLAYER_NEAR} ({@link #CROUCHER_NEAR} crouching), or a
 * crocodile, catfish or otter within {@link #HUNTER_NEAR}, sends it darting 3 to 5 blocks off along the bottom (one dart,
 * the hit's), and it never takes a spot that near one ({@link #alarmReach}, one judge for both). On land a player within the
 * same reach, or a hit, makes it play dead ({@code play_dead_in}, {@code play_dead} for 6 to 12 s, {@code play_dead_out});
 * a player within {@link #BITE_REACH} when it gets up is bitten ({@code bite}, {@link #LAND_BITE} at its {@code hit} note), and
 * it crawls off ({@code crawl}): to water within {@link #CRAWL_TO_WATER} blocks, else {@link #CRAWL_AWAY} away from them.
 *
 * <p>Step 4, night flights ({@link #nightFlight}): on dry nights in the rains (the shared season source), from 20:00 to
 * 2:00, hanging at its spot, it leaves its water at most once a night, each time for a reason it senses: a light it senses
 * ({@link LightSense}, the moth's rule, shared) pulls it when it last left its water {@link #NIGHTS_BETWEEN} nights ago or
 * more, and its water empty for it (hungry a game day with no meal, {@link #EMPTY_WATER}) sends it to other water
 * {@link #NEW_WATER_NEAR} to {@link #NEW_WATER_FAR} blocks off, its home from then on. It swims up to the surface
 * ({@code swim}), takes off ({@code takeoff}, its feet lifted into the air over the water as the clip lifts its body),
 * flies ({@code fly}, {@link #FLY_WINGS} at 3 blocks a second, on the flight planner, up over the ground on a long flight as
 * the moth) and comes down ({@code land}): on the ground within {@link #LIGHT_GROUND} blocks of the light's foot, where it
 * crawls in under the light ({@code crawl}) and keeps still ({@code idle}) till 4:30; or on the water, where it settles in
 * and swims to a spot. From 4:30 at a light, or out of the water on any dry night (put there, crawled off), it flies to the
 * nearest water it can come down on within {@link #NEW_WATER_FAR} blocks. Hit in the air it drops and plays dead.
 */
public class GiantWaterBugEntity extends SmallCreature implements Placement.DrawsRider {
    /** Neon's drawn scale (0.51 blocks long, 0.77 across its open wings: 1 model px a hundredth of a block). */
    public static final float MODEL_SCALE = 0.16F;
    /** Its two coats: the olive-tan dead leaf and the dark river mahogany. */
    public static final String[] COATS = {"", "_mahogany"};
    public static final int OLIVE = 0, MAHOGANY = 1;
    /** Of every hundred, this many wear the mahogany (Neon's card: about 35 in 100). */
    static final int MAHOGANY_IN_100 = 35;
    /** Its clips blend over this many ticks (its body plan's {@code checks.blend}: at the small creatures' 4 one change jumps). */
    static final int OWN_BLEND = 6;

    public static final byte HANG = 1, SWIM = 2, SWIM_FAST = 3, STRIKE = 4, FEED = 5, CRAWL = 6, BITE = 7, DEAD_IN = 8, DEAD = 9,
            DEAD_OUT = 10, TAKEOFF = 11, FLY = 12, LAND = 13;
    static final String[] CLIPS = {"idle", "hang_breathe", "swim", "swim_fast", "strike", "hold_feed", "crawl", "bite", "play_dead_in",
            "play_dead", "play_dead_out", "takeoff", "fly", "land"};

    /** Its body for the water it needs (half its width and its height, blocks) and its swim's speed (0.6 blocks a second). */
    public static final HoverFlight.Wings WINGS = new HoverFlight.Wings(0.24, 0.12, 0.6 / 20.0, true);
    /** Its dart's speed (blocks a tick: 1.8 blocks a second); played as {@code swim_fast} above this (blocks a tick). */
    public static final double DART_SPEED = 1.8 / 20.0, FAST_FROM = 0.05;
    /** Its hang spots are within this many blocks of its home. */
    public static final int REACH = 8;
    /** A hang spot's kinds, best first. */
    public static final int REED = 0, COVER = 1, BANK = 2, OPEN = 3;
    /** A worse kind of spot is worth this many blocks farther off (a reed 6 blocks farther than a bank still wins). */
    static final double KIND_BLOCKS = 3.0;
    /**
     * In {@code hang_breathe} the tips of its breathing straps are 0.29 to 0.32 blocks over its feet at size 1 (measured on
     * Neon's clip), its tail 0.28 behind them: its feet are put this far under the surface, so the tips just break it.
     */
    public static final double STRAPS_UP = 0.29;
    /**
     * At the bank its feet are this far out from the bank's face (size 1): its tail tip 0.10 off it, so its straps clear
     * the bank as they lie back into its swim (the films, 2026-12-10: at 0.30 they went 0.05 into it as it left).
     */
    public static final double BANK_OUT = 0.38;
    /** At a reed its feet are this far out from the stems' middle (size 1): its tail among the stems. */
    static final double REED_OUT = 0.20;
    /** Its hang's heading is off square by at most this much (degrees; fixed for each spot, so a bed of bugs is never in step). */
    static final float HANG_SKEW = 15.0F;
    /** Another bug's spot this near (blocks) takes a spot. */
    static final double TAKEN_NEAR = 0.8;
    /** Hungry and nothing in reach this long hanging (ticks: 3 minutes), it moves to another spot. */
    public static final int MOVE_ON = 3600;
    /** Hit, it darts this far off (blocks). */
    static final double DART_NEAR = 3.0, DART_FAR = 5.0;
    /** How far it turns a tick swimming, and turning round on its hang spot (degrees). */
    static final float TURN = 12.0F, HANG_TURN = 9.0F;
    /** Its body tilts to its swim's climb at most this much (degrees). */
    static final float PITCH_MOST = 25.0F;
    /**
     * Dead in the water it sinks this fast (blocks a tick: 1.2 blocks a second, my pick; Minecraft's own sinking, half a
     * block a second, outlasted its body in water 3 deep) and lies this long (ticks): to the bed first.
     */
    static final double SINK = 0.06;
    static final int SINKS = 100;

    // ---- the hunt (step 2; my picks)
    /**
     * Its claws' middle, ahead of its feet and over them (blocks at size 1): its beak's tip is 19 to 25 px ahead and 0 to
     * 3 px up through the hang, the strike and the feed (measured on Neon's clips; 1 px a hundredth of a block).
     */
    public static final double CLAWS_AHEAD = 0.24, CLAWS_UP = 0.02;
    /** Prey whose middle comes this near its claws is struck (blocks); at the strike's hold it is caught if still this near. */
    public static final double STRIKE_REACH = 0.55, CATCH_REACH = 0.8;
    /** It strikes only at prey at most this far round from straight ahead (degrees). */
    static final float STRIKE_ARC = 70.0F;
    /** Its strike lunges its body at most this far toward its prey (blocks), turning to it at most this much a tick (degrees). */
    static final double LUNGE_MOST = 0.3;
    static final float STRIKE_TURN = 20.0F;
    /** The strike's clip's {@code hold} note: its claws close this many clip ticks in (0.20 s). */
    public static final int HOLD_AT = 4;
    /**
     * Slow prey (moving under {@link #SLOW} blocks a tick) within this many blocks it lets go for and stalks, at this
     * pace (blocks a tick: 0.25 a second); it gives up past {@link #STALK_LOSE} blocks or after {@link #STALK_MOST} ticks.
     */
    public static final double STALK_FROM = 3.0, SLOW = 0.02, STALK_SPEED = 0.25 / 20.0, STALK_LOSE = 5.0;
    static final int STALK_MOST = 600;
    /** Moving on hungry, it goes to the spot nearest the nearest prey it sees within this many blocks. */
    static final int SEES = 12;
    /** A meal is held this long (ticks: 40 s); the prey thrashes this long (2 s) and then is weak, its clip at this pace. */
    public static final int FEED_TICKS = 800, VENOM_TICKS = 40;
    public static final float WEAK_PACE = 0.3F;
    /** Fed, it is full this long (ticks): 6 game hours after a small meal, 12 after a big one (a barb, a young frog). */
    public static final int SMALL_FULL = 6000, BIG_FULL = 12000;
    /** With its catch it drifts to where it feeds this fast (blocks a tick). */
    static final double DRIFT = 0.02;
    /** A strike startles the barbs and tadpoles this near its claws (blocks). */
    static final double STARTLE_NEAR = 3.0;

    // ---- danger (step 3; my picks)
    /**
     * A player this near (blocks, from its feet to theirs; in the water only while it is in the water) alarms it, this
     * near crouching; a crocodile, catfish or otter this near alarms it in the water.
     */
    public static final double PLAYER_NEAR = 2.0, CROUCHER_NEAR = 1.0, HUNTER_NEAR = 3.0;
    /**
     * A player in the water whose feet (the bottom {@link #FEET_TALL} of their body, toes to shins) come this near its claws
     * ahead of it gets its strike at them (blocks), for this much harm (1.5 hearts; Minecraft scales it by difficulty).
     */
    public static final double TOE_REACH = 0.6;
    static final double FEET_TALL = 0.5;
    public static final float TOE_BITE = 3.0F;
    /** On land it plays dead from this many ticks to this many (6 to 12 s). */
    public static final int DEAD_LEAST = 120, DEAD_MOST = 240;
    /** A player this near when it gets up is bitten (blocks), for this much harm (1 heart). */
    public static final double BITE_REACH = 1.5;
    public static final float LAND_BITE = 2.0F;
    /** The bite's clip's {@code hit} note: its beak goes in this many clip ticks in (0.30 s). */
    public static final int BITE_AT = 6;
    /** Crawling off it makes for water this near (blocks), else this far straight away from the danger; at most this long. */
    static final int CRAWL_TO_WATER = 4;
    static final double CRAWL_AWAY = 2.0;
    static final int CRAWL_MOST = 600;
    /** Its crawl's pace (blocks a second at size 1: Neon's clip's own, 14 model px a second). */
    static final double CRAWL_PACE = 0.14;

    // ---- night flights (step 4; my picks)
    /**
     * Its night (Minecraft's day time, 0 is 6:00): it leaves its water from 20:00 to 2:00, stays at a light till 4:30, and
     * flies back to water from land any time from 20:00 to 6:00.
     */
    public static final long FLIGHT_FROM = 14000, FLIGHT_TO = 20000, LIGHT_TILL = 22500, NIGHT_END = 24000;
    /** A light pulls it when it last left its water this many nights ago or more (so about once in 4 nights). */
    public static final int NIGHTS_BETWEEN = 4;
    /** Hungry in its water this long with no meal (ticks: a game day), its water is empty for it and it flies to other water. */
    public static final int EMPTY_WATER = 24000;
    /** Other water is this far from its home (blocks); from land it flies to the nearest water within the far one. */
    public static final int NEW_WATER_NEAR = 16, NEW_WATER_FAR = 48;
    /** It looks for a flight every this many ticks hanging, and on land with no water found, again after this long. */
    static final int FLIGHT_LOOK = 100, LOOK_AGAIN = 1200;
    /** Its body in the air (half its open wings' width, its height; a little more than its box) and its flight's speed (3 blocks a second). */
    public static final HoverFlight.Wings FLY_WINGS = new HoverFlight.Wings(0.35, 0.3, 3.0 / 20.0);
    /** Flights longer than this go up to this over the highest ground under them (blocks), as the moth's. */
    static final double LONG_FLIGHT = 8.0, FLY_UP = 3.0;
    /** Under a light it comes down on the ground within this many blocks of the light's column, at most this far under it. */
    public static final int LIGHT_GROUND = 2, LIGHT_DROP = 6;
    /** It crawls in to within this of the ground nearest the light (blocks). */
    public static final double LIGHT_NEAR = 0.7;
    /** Its flight ends this far over the ground it comes down on (blocks); {@code land} brings it down the rest. */
    static final double LAND_HIGH = 0.2;
    /** Over water its flight ends this far over the water block's top (blocks: in the air over it). */
    static final double AIR_GAP = 0.02;
    /**
     * Its body's height over its feet in {@code swim} (blocks at size 1: Neon's clip, 7.5 px); a ground clip ({@code takeoff},
     * {@code land}) draws it at its feet. Its feet rise or sink this much as the one blends into the other, so its body
     * keeps its place; on the water its body floats this far under the surface.
     */
    static final double SWIM_BODY = 0.075, FLOAT = 0.03;
    /** The clips' moves: {@code takeoff} lifts its body from clip tick 12 to 18; {@code land} drops it in its first 6. */
    static final int LIFT_FROM = 12, LIFT_TO = 18, LAND_DROP = 6;

    private static final EntityDataAccessor<Byte> DATA_COAT = SynchedEntityData.defineId(GiantWaterBugEntity.class, EntityDataSerializers.BYTE);
    /** When it caught what it holds (game time; -1: none): its prey's clip reads how long it has been held. */
    private static final EntityDataAccessor<Long> DATA_CAUGHT_AT = SynchedEntityData.defineId(GiantWaterBugEntity.class, EntityDataSerializers.LONG);
    /** Where its catch was taken from (its feet then; drawn pulled in from there, {@code client/GiantWaterBugRenderer}). */
    private static final EntityDataAccessor<org.joml.Vector3f> DATA_CAUGHT_FROM = SynchedEntityData.defineId(GiantWaterBugEntity.class,
            EntityDataSerializers.VECTOR3);

    /**
     * What it does now (the server's): in the water hanging at a spot, swimming, stalking slow prey, striking, feeding on a
     * catch; on land still (out), playing dead, biting, crawling off.
     */
    public enum Phase {
        HANG, SWIM, STALK, STRIKE, FEED, OUT, PLAY_DEAD, BITE, CRAWL, RISE, TAKEOFF, FLY, LAND;

        /** Whether it is on land in this phase. */
        public boolean ashore() {
            return this == OUT || this == PLAY_DEAD || this == BITE || this == CRAWL;
        }

        /** Whether it takes off, flies or comes down in this phase (placed by its flight, no physics). */
        public boolean aloft() {
            return this == TAKEOFF || this == FLY || this == LAND;
        }

        /** Whether this phase is part of a flight (the swim up to the surface before it too). */
        boolean flight() {
            return this == RISE || aloft();
        }
    }

    /** A hang spot: where its feet are, the way it faces and its kind ({@link #REED} to {@link #OPEN}). */
    public record Hang(Vec3 at, float yaw, int kind) {
    }

    // ---- the server's
    private Phase phase = Phase.HANG;
    private int phaseTicks;
    @Nullable
    private HoverFlight swim;
    /** The spot it hangs at or swims to (null on a dart: it looks for one where it ends). */
    @Nullable
    private Hang hang;
    /** Its tick it is hungry again (0: hungry now). */
    private int hungryAt;
    /** The prey it stalks or strikes at (null: none). */
    @Nullable
    private LivingEntity target;
    /** Its strike's lunge, from where to where its feet go (null: none). */
    @Nullable
    private Vec3 lungeFrom, lungeTo;
    /** Its meal: how long it has fed yet, whether it is a big one, and whether its prey was kept still before (no AI). */
    private int fedFor;
    private boolean bigMeal, preyWasStill;
    /** Put down or loaded with no spot saved: it looks on its first tick where it is ({@link #settleWhereItIs}). */
    private boolean settle = true;
    /** Where the danger it will flee was (a foot it struck at, a player or hitter while it plays dead; null: none). */
    @Nullable
    private Vec3 fleeFrom;
    /** Playing dead, its tick it gets up. */
    private int deadUntil;
    /** Its night flight: its route in the air, where its feet come down and whether on water. */
    @Nullable
    private HoverFlight flight;
    @Nullable
    private Vec3 downAt;
    private boolean downOnWater;
    /**
     * Its takeoff's lift (its feet from where to where its flight starts; from the water its body is floated up first), and
     * its landing's start.
     */
    @Nullable
    private Vec3 liftFrom, liftTo;
    private boolean liftFromWater;
    /** Knocked out of the air: it comes down in its landing and plays dead there. */
    private boolean hitDown;
    /** The light it flew to and the ground nearest it, that it crawls in to (null: none). */
    @Nullable
    private BlockPos light;
    @Nullable
    private Vec3 underLight;
    /** The night it last left its water (the shared clock's day number). */
    private long leftOn = Long.MIN_VALUE / 2;
    /** How long it has been hungry in the water with no meal (ticks). */
    private int hungryFor;
    /** On land with no water found to fly to, it looks again at this tick. */
    private int lookAgainAt;

    public GiantWaterBugEntity(EntityType<? extends GiantWaterBugEntity> type, Level level) {
        super(type, level);
        noPhysics = true;
        setNoGravity(true);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return PathfinderMob.createMobAttributes().add(Attributes.MAX_HEALTH, 4.0).add(Attributes.MOVEMENT_SPEED, 0.25)
                .add(Attributes.FOLLOW_RANGE, 16.0);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_COAT, (byte) OLIVE);
        builder.define(DATA_CAUGHT_AT, -1L);
        builder.define(DATA_CAUGHT_FROM, new org.joml.Vector3f());
    }

    // --- what a small creature says -----------------------------------------------------------------------------------

    @Override
    public String model() {
        return "giant_water_bug";
    }

    @Override
    public float modelScale() {
        return MODEL_SCALE;
    }

    /** It has no walking gait: in the water its phases place it (its crawl on land comes with step 3). */
    @Override
    protected boolean walks() {
        return false;
    }

    @Override
    protected BlockMoves moves() {
        return null;
    }

    /** Its one pace on land is its crawl's (it has no walking gait; the shared walk turn reads its pace from this). */
    @Override
    public double pace(String gait) {
        return CRAWL_PACE;
    }

    @Override
    protected double feetOutPx() {
        return 20.0;
    }

    @Override
    protected String[] doingClips() {
        return CLIPS;
    }

    @Override
    protected int blend() {
        return OWN_BLEND;
    }

    @Override
    protected double drawDistance() {
        return 32.0;
    }

    @Override
    public int coat() {
        return Mth.clamp(entityData.get(DATA_COAT), 0, COATS.length - 1);
    }

    public void setCoat(int coat) {
        entityData.set(DATA_COAT, (byte) Mth.clamp(coat, 0, COATS.length - 1));
    }

    // --- its body: placed by its phases in the water ---------------------------------------------------------------------

    /**
     * In the water no game movement while it lives (its phases place it); out of it it falls and stands; dead in the water
     * it sinks at its own pace ({@link #SINK}), dead out of it it drops.
     */
    @Override
    public void travel(Vec3 travelVector) {
        if (isDeadOrDying() && isInWater()) {
            Vec3 m = getDeltaMovement();
            setDeltaMovement(m.x * 0.5, -SINK, m.z * 0.5);
            move(MoverType.SELF, getDeltaMovement());
        } else if (isDeadOrDying() || phase.ashore()) {
            super.travel(travelVector);
        }
    }

    /** No current carries it while it lives (its phases place it). */
    @Override
    public boolean isPushedByFluid() {
        return !isAlive();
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

    @Override
    public void die(DamageSource source) {
        super.die(source);
        letGo();
        swim = null;
        noPhysics = false;
        setNoGravity(false);                             // it sinks (or drops) where it died
        pitchTo(0.0F);
    }

    /** Dead in the water it lies long enough to sink to the bed first; killed in flight, its landing's fold first too. */
    @Override
    protected int liesDead() {
        return isInWater() ? SINKS : super.liesDead() + (doing() == FLY ? doingTicks(LAND) : 0);
    }

    /** Killed in flight it folds its wings in its {@code land} as it drops, then dies (a straight blend snapped them shut). */
    private static final RawAnimation FALL_DEAD = RawAnimation.begin().thenPlay("land").thenPlayAndHold("death");

    @Override
    @Nullable
    protected RawAnimation deathAnim() {
        return doing() == FLY ? FALL_DEAD : null;
    }

    /** In the water or the air: its phases place it, no physics; on land: it falls and stands as any animal. */
    private void placed(boolean placed) {
        noPhysics = placed;
        setNoGravity(placed);
        if (placed) {
            setDeltaMovement(Vec3.ZERO);
        }
    }

    /** Whether its feet are in water. */
    boolean wet() {
        return level().getFluidState(BlockPos.containing(getX(), getY() + 0.05, getZ())).is(FluidTags.WATER);
    }

    /** Its body tilted this much (degrees, nose up; 0 level), eased there on the players' side. */
    private void pitchTo(float pitch) {
        plantPose(pitch, PLANT_OFF);
    }

    // --- its mind -------------------------------------------------------------------------------------------------------

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        if (led || isDeadOrDying() || duet().on() || held() || !(level() instanceof ServerLevel level)) {
            return;
        }
        if (super.home() == null) {                      // summoned with data (no finalizeSpawn): its water, as a spawned one
            BlockPos w = waterNear(level, blockPosition(), REACH);
            setHome(w != null ? w : blockPosition());
        }
        if (settle) {
            settle = false;
            settleWhereItIs(level);
        }
        phaseTicks++;
        if (hungry() && !phase.ashore() && !phase.aloft()) {
            hungryFor++;                                 // its water empty for it: a day of this and it flies (step 4)
        }
        switch (phase) {
            case HANG -> hanging(level);
            case SWIM -> swimming(level);
            case STALK -> stalking(level);
            case STRIKE -> striking(level);
            case FEED -> feeding(level);
            case OUT -> ashore(level);
            case PLAY_DEAD -> playingDead(level);
            case BITE -> biting(level);
            case CRAWL -> crawling(level);
            case RISE -> rising(level);
            case TAKEOFF -> takingOff(level);
            case FLY -> flying(level);
            case LAND -> landing(level);
        }
    }

    /** Whether it is hungry (full for a while after each meal). */
    public boolean hungry() {
        return tickCount >= hungryAt;
    }

    /** Put down, loaded with no spot, or come into the water: in the water it goes to a hang spot, out of it it drops. */
    void settleWhereItIs(ServerLevel level) {
        swim = null;
        target = null;
        fleeFrom = null;
        halt();                                          // (crawling into the water: its route ends)
        if (!wet()) {
            letGo();
            placed(false);
            hang = null;
            setDoing(CALM);
            setPhase(Phase.OUT);
            return;
        }
        placed(true);
        sinkIn(level);
        goToSpot(level, null);
    }

    /** Come into the water at its top (down from a flight, dropped in): its feet sunk to a swim's depth, its body in it. */
    private void sinkIn(ServerLevel level) {
        if (WINGS.room(level, WINGS.body(position()))) {
            return;
        }
        BlockPos top = topWater(level, Mth.floor(getX()), Mth.floor(getZ()));
        if (top != null) {
            Vec3 under = new Vec3(getX(), top.getY() + surfaceIn(level, top) - (FLOAT + SWIM_BODY) * getScale(), getZ());
            if (under.y < getY() && WINGS.room(level, WINGS.body(under))) {
                setPos(under.x, under.y, under.z);
            }
        }
    }

    /**
     * Swims to the best hang spot it can get to (the nearest one when {@code from} is null, else one of the few best that
     * is not {@code from}); with none it hangs at the top of the water where it is, and with no way up there where it is.
     */
    private void goToSpot(ServerLevel level, @Nullable Hang from) {
        goToSpot(level, from, null);
    }

    /**
     * The same, moving on toward prey it sees ({@code toward}): first a spot round the prey (within its stalk's reach; that
     * water its home now, as at a dart's end), else the spot round home nearest the prey; with none, one of the few best.
     */
    private void goToSpot(ServerLevel level, @Nullable Hang from, @Nullable Vec3 toward) {
        if (toward != null) {
            List<Hang> near = freeSpots(level, BlockPos.containing(toward), (int) Math.ceil(STALK_FROM));
            near.removeIf(h -> h.at.distanceTo(toward) > STALK_FROM || from != null && h.at.distanceTo(from.at) < TAKEN_NEAR);
            near.sort(Comparator.comparingDouble(h -> h.at.distanceTo(toward)));
            for (int i = 0; i < Math.min(6, near.size()); i++) {
                if (swimTo(level, near.get(i), WINGS.cruise())) {
                    setHome(BlockPos.containing(near.get(i).at));
                    return;
                }
            }
        }
        List<Hang> spots = freeSpots(level, home(), REACH);
        if (from != null) {
            spots.removeIf(h -> h.at.distanceTo(from.at) < TAKEN_NEAR);
            if (toward != null) {
                spots.sort(Comparator.comparingDouble(h -> h.at.distanceTo(toward)));
            } else {
                int few = Math.min(4, spots.size());
                if (few > 1) {                           // one of the few best, so it does not shuttle between two
                    spots.add(0, spots.remove(random.nextInt(few)));
                }
            }
        }
        for (int i = 0; i < Math.min(6, spots.size()); i++) {
            if (swimTo(level, spots.get(i), WINGS.cruise())) {
                return;
            }
        }
        BlockPos top = topWater(level, Mth.floor(getX()), Mth.floor(getZ()));
        if (top != null && from == null) {
            Hang free = new Hang(new Vec3(getX(), top.getY() + surfaceIn(level, top) - STRAPS_UP * getScale(), getZ()), getYRot(), OPEN);
            if (swimTo(level, free, WINGS.cruise())) {
                return;
            }
        }
        if (from == null) {
            startHang(new Hang(position(), getYRot(), OPEN));
        } else {
            phaseTicks = 0;                              // nowhere else to go: it hangs on where it is
        }
    }

    /** Starts swimming to a spot (or along the bottom on a dart, {@code to} with no spot); false when no way there. */
    private boolean swimTo(ServerLevel level, Hang to, double speed) {
        if (position().distanceTo(to.at) < 0.02) {
            startHang(to);
            return true;
        }
        HoverFlight f = HoverFlight.plan(level, WINGS, position(), to.at, swim != null ? swim.velocity() : Vec3.ZERO, speed);
        if (f == null) {
            return false;
        }
        swim = f;
        hang = to.kind < 0 ? null : to;
        setPhase(Phase.SWIM);
        return true;
    }

    private void setPhase(Phase p) {
        phase = p;
        phaseTicks = 0;
        if (!p.flight()) {
            flight = null;                               // (a flight cut short: a dart, a hit, a fall)
            downAt = liftFrom = liftTo = null;
            hitDown = false;
        }
    }

    private void startHang(Hang h) {
        swim = null;
        hang = h;
        setPos(h.at.x, h.at.y, h.at.z);
        setDeltaMovement(Vec3.ZERO);
        pitchTo(0.0F);
        setPhase(Phase.HANG);
    }

    private void hanging(ServerLevel level) {
        if (hang == null) {
            settleWhereItIs(level);
            return;
        }
        setPos(hang.at.x, hang.at.y, hang.at.z);
        setDeltaMovement(Vec3.ZERO);
        if (watch(level)) {
            return;
        }
        if (Math.abs(Mth.wrapDegrees(hang.yaw - getYRot())) > 1.0F) {
            turnTo(hang.yaw, HANG_TURN);                 // round to face out, its oars paddling
            setDoing(SWIM);
            return;
        }
        setDoing(HANG);
        if (phaseTicks % FLIGHT_LOOK == 0 && nightFlight(level)) {
            return;
        }
        if (!hungry()) {
            return;                                      // full: prey may swim past
        }
        LivingEntity near = strikable(level);
        if (near != null) {
            strikeAt(level, near);
            return;
        }
        if (phaseTicks % 10 == 0) {
            LivingEntity slow = stalkable(level);
            if (slow != null && stalkTo(level, slow)) {
                return;
            }
        }
        if (phaseTicks > MOVE_ON) {
            LivingEntity seen = nearestPrey(level, SEES);
            goToSpot(level, hang, seen == null ? null : seen.position());
        }
    }

    private void swimming(ServerLevel level) {
        if (swim == null) {
            settleWhereItIs(level);
            return;
        }
        if (hang != null && watch(level)) {
            return;                                      // (on a dart, hang null, it is fleeing already)
        }
        Vec3 at = along(swim);
        setDoing(swim.velocity().length() > FAST_FROM ? SWIM_FAST : SWIM);
        if (swim.there(at)) {
            swim = null;
            if (hang != null) {
                startHang(hang);
            } else {
                setHome(blockPosition());                // a dart's end: its home now, a spot near it
                goToSpot(level, null);
            }
        } else if (swim.late()) {
            settleWhereItIs(level);                      // something in its way: it looks again
        }
    }

    /** One tick along a swim or a flight: placed there, turned to its way, tilted to its climb. Its new place. */
    private Vec3 along(HoverFlight route) {
        Vec3 at = route.step(position());
        Vec3 v = route.velocity();
        setPos(at.x, at.y, at.z);
        setDeltaMovement(v);
        double flat = Math.sqrt(v.x * v.x + v.z * v.z);
        if (flat > 0.004) {
            turnTo((float) (Mth.atan2(v.z, v.x) * Mth.RAD_TO_DEG) - 90.0F, TURN);
        }
        pitchTo(v.length() > 0.004 ? Mth.clamp((float) (Mth.atan2(v.y, flat) * Mth.RAD_TO_DEG), -PITCH_MOST, PITCH_MOST) : 0.0F);
        return at;
    }

    /**
     * Hit: in the water it darts off along the bottom away from what hit it and settles at a spot there; on land it plays
     * dead; in the air it drops (into the water: it darts; onto land: it plays dead).
     */
    @Override
    protected void hurtBy(DamageSource source) {
        if (!(level() instanceof ServerLevel level)) {
            return;
        }
        Entity by = source.getEntity();
        if (phase.aloft()) {
            Vec3 from = by != null ? by.position() : null;
            if (wet()) {
                settleWhereItIs(level);
                flee(level, from != null ? from : position().add(random.nextDouble() - 0.5, 0, random.nextDouble() - 0.5));
            } else if (phase != Phase.FLY || !knockedDown(level, from)) {
                placed(false);                           // it drops where it is, stiff
                playDead(from);
            }
            return;
        }
        if (phase.ashore()) {
            if (phase == Phase.PLAY_DEAD && doing() != DEAD_OUT) {
                deadUntil = tickCount + deadTime();      // hit lying still: it lies on, its time again
            } else if (phase == Phase.OUT || phase == Phase.CRAWL) {
                playDead(by != null ? by.position() : null);
            }                                            // (getting up or biting: it goes on)
            return;
        }
        letGo();
        target = null;
        flee(level, by != null ? by.position() : position().add(random.nextDouble() - 0.5, 0, random.nextDouble() - 0.5));
    }

    /** Darts off from a place ({@link #dartFrom}); with no way to dart it swims to its nearest safe spot. */
    private void flee(ServerLevel level, Vec3 from) {
        fleeFrom = null;
        target = null;
        if (!dartFrom(level, from)) {
            goToSpot(level, null);
        }
    }

    /** Darts 3 to 5 blocks straight away from a place (a little to one side), along the bottom; false when no way off. */
    boolean dartFrom(ServerLevel level, Vec3 from) {
        double a = Math.atan2(getZ() - from.z, getX() - from.x) + (random.nextDouble() - 0.5) * Math.PI / 3;
        for (int tries = 0; tries < 8; tries++) {
            double far = DART_NEAR + random.nextDouble() * (DART_FAR - DART_NEAR);
            double x = getX() + Math.cos(a) * far, z = getZ() + Math.sin(a) * far;
            BlockPos bed = bedWater(level, Mth.floor(x), Mth.floor(z));
            if (bed != null && swimTo(level, new Hang(new Vec3(x, bed.getY() + 0.02, z), getYRot(), -1), DART_SPEED)) {
                return true;
            }
            a += (tries % 2 == 0 ? 1 : -1) * (tries + 1) * Math.PI / 8;
        }
        return false;
    }

    // --- danger (step 3) ---------------------------------------------------------------------------------------------------

    /**
     * How near this comes before it alarms the bug (blocks, feet to feet; 0: never): a player (not a spectator; while the bug
     * is in the water, only a player in the water) {@link #PLAYER_NEAR}, crouching {@link #CROUCHER_NEAR}; in the water a
     * crocodile, catfish or otter {@link #HUNTER_NEAR}. The one judge of what alarms it, for its watch and the spots it takes.
     */
    static double alarmReach(Entity e, boolean inWater) {
        if (!e.isAlive() || e.isRemoved() || e.isPassenger()) {
            return 0.0;
        }
        if (e instanceof Player p) {
            return p.isSpectator() || inWater && !wading(p) ? 0.0 : p.isCrouching() ? CROUCHER_NEAR : PLAYER_NEAR;
        }
        return inWater && (e instanceof CrocodileEntity || e instanceof CatfishEntity || e instanceof OtterEntity) ? HUNTER_NEAR : 0.0;
    }

    /** Whether something stands or swims in water (its feet in it: the world's own water, so it holds for any player). */
    static boolean wading(Entity e) {
        return e.level().getFluidState(BlockPos.containing(e.getX(), e.getY() + 0.1, e.getZ())).is(FluidTags.WATER);
    }

    /** What alarms it nearest (as a share of its reach) within its reach of a place, or null. */
    @Nullable
    private Entity alarmAt(ServerLevel level, Vec3 at, boolean inWater) {
        Entity best = null;
        double bestShare = 1.0;
        for (Entity e : level.getEntities(this, new AABB(at, at).inflate(HUNTER_NEAR + 1.0), e -> alarmReach(e, inWater) > 0.0)) {
            double share = e.position().distanceTo(at) / alarmReach(e, inWater);
            if (share <= bestShare) {
                best = e;
                bestShare = share;
            }
        }
        return best;
    }

    /** A player's feet: the bottom of their body, toes to shins. */
    static AABB feet(Entity e) {
        AABB b = e.getBoundingBox();
        return new AABB(b.minX, b.minY, b.minZ, b.maxX, Math.min(b.maxY, b.minY + FEET_TALL), b.maxZ);
    }

    /** Where it aims a strike: a prey's middle, a player's feet where they are nearest its claws. */
    Vec3 aim(LivingEntity e) {
        if (!(e instanceof Player)) {
            return middle(e);
        }
        AABB f = feet(e);
        Vec3 c = claws();
        return new Vec3(Mth.clamp(c.x, f.minX, f.maxX), Mth.clamp(c.y, f.minY, f.maxY), Mth.clamp(c.z, f.minZ, f.maxZ));
    }

    /**
     * Its watch in the water (hanging, swimming to a spot, stalking): a player's feet in the water at its claws ahead of it
     * get its strike; else anything that alarms it near sends it darting off. True when it acts.
     */
    private boolean watch(ServerLevel level) {
        Vec3 c = claws();
        for (Player p : level.getEntitiesOfClass(Player.class, new AABB(c, c).inflate(TOE_REACH + 1.0), p -> alarmReach(p, true) > 0.0)) {
            if (aim(p).distanceTo(c) <= TOE_REACH && facing(p.getX(), p.getZ(), STRIKE_ARC)) {
                strikeAt(level, p);                      // a foot in front of its claws: taken for prey
                return true;
            }
        }
        Entity near = alarmAt(level, position(), true);
        if (near == null) {
            return false;
        }
        flee(level, near.position());
        return true;
    }

    /** The harm it does a player (its toe-bite, its bite on land): never a creative player or a spectator. */
    private void bitePlayer(Player p, float harm) {
        playSound(SoundEvents.FOX_BITE, 0.5F, 1.5F);
        if (!p.isCreative() && !p.isSpectator()) {
            p.hurt(damageSources().mobAttack(this), harm);
        }
    }

    /** How long it plays dead this time (ticks). */
    private int deadTime() {
        return DEAD_LEAST + random.nextInt(DEAD_MOST - DEAD_LEAST + 1);
    }

    /**
     * On land: it keeps still, alarmed by a player near; into the water (crawled or put in), it settles there. At a light at
     * night it crawls in under it; with no light (put on land, crawled off, or 4:30 come) it flies back to water on a dry
     * night.
     */
    private void ashore(ServerLevel level) {
        setDoing(CALM);
        if (intoWater(level)) {
            return;
        }
        Entity near = alarmAt(level, position(), false);
        if (near != null) {
            playDead(near.position());
            return;
        }
        if (light != null) {
            atLight(level);
        } else if (tickCount >= lookAgainAt && dryNight(level, FLIGHT_FROM, NIGHT_END) && onGround()) {
            backToWater(level);
        }
    }

    /** Whether it has come into the water (and so settles there). */
    private boolean intoWater(ServerLevel level) {
        if (!wet()) {
            return false;
        }
        settleWhereItIs(level);                          // fallen, crawled or put into the water
        return true;
    }

    /** Stiff on its back: it plays dead (its time from {@link #DEAD_LEAST} to {@link #DEAD_MOST} once it is down). */
    private void playDead(@Nullable Vec3 from) {
        halt();
        fleeFrom = from;
        target = null;
        deadUntil = tickCount + doingTicks(DEAD_IN) + deadTime();
        setPhase(Phase.PLAY_DEAD);
        setDoing(DEAD_IN);
    }

    private void playingDead(ServerLevel level) {
        if (intoWater(level)) {
            return;
        }
        byte d = doing();
        if (d == DEAD_IN && playedOut()) {
            setDoing(DEAD);
        } else if (d == DEAD && tickCount >= deadUntil) {
            setDoing(DEAD_OUT);
        } else if (d == DEAD_OUT && playedOut()) {
            Player near = nearestPlayer(level, BITE_REACH);
            Player seen = near != null ? near : nearestPlayer(level, SEES);
            if (seen != null) {
                fleeFrom = seen.position();
            }
            if (near != null) {
                target = near;                           // up, and a player right there: it bites
                setPhase(Phase.BITE);
                setDoing(BITE);
            } else {
                crawlOff(level);
            }
        } else if (d != DEAD_IN && d != DEAD && d != DEAD_OUT) {
            setDoing(DEAD);                              // (loaded or cut short: down again)
        }
    }

    /** The nearest player (not a spectator) within this many blocks of it, or null. */
    @Nullable
    private Player nearestPlayer(ServerLevel level, double reach) {
        Player best = null;
        double bestD = reach;
        for (Player p : level.getEntitiesOfClass(Player.class, getBoundingBox().inflate(reach), p -> p.isAlive() && !p.isSpectator())) {
            double d = p.position().distanceTo(position());
            if (d <= bestD) {
                best = p;
                bestD = d;
            }
        }
        return best;
    }

    private void biting(ServerLevel level) {
        LivingEntity p = target;
        int t = clipTick();
        if (p != null && t <= BITE_AT) {
            turnTo((float) (Mth.atan2(p.getZ() - getZ(), p.getX() - getX()) * Mth.RAD_TO_DEG) - 90.0F, STRIKE_TURN);
        }
        if (t == BITE_AT && p instanceof Player player) {
            if (player.isAlive() && player.position().distanceTo(position()) <= BITE_REACH) {
                bitePlayer(player, LAND_BITE);
            }
            target = null;
        }
        if (playedOut() || doing() != BITE) {
            target = null;
            crawlOff(level);
        }
    }

    /** It crawls off: to water near if there is any, else straight away from the danger; with no way, it keeps still. */
    private void crawlOff(ServerLevel level) {
        Vec3 from = fleeFrom;
        fleeFrom = null;
        BlockPos w = waterNear(level, blockPosition(), CRAWL_TO_WATER);
        boolean sent = w != null && go(w.getX() + 0.5, w.getY(), w.getZ() + 0.5, CRAWL_PACE);
        if (!sent && from != null) {
            Vec3 away = new Vec3(getX() - from.x, 0.0, getZ() - from.z);
            away = (away.lengthSqr() < 1.0E-4 ? Vec3.directionFromRotation(0.0F, getYRot() + 180.0F) : away).normalize().scale(CRAWL_AWAY);
            sent = go(getX() + away.x, getY(), getZ() + away.z, CRAWL_PACE);
        }
        if (sent) {
            setPhase(Phase.CRAWL);
            setDoing(CRAWL);
        } else {
            setPhase(Phase.OUT);
            setDoing(CALM);
        }
    }

    private void crawling(ServerLevel level) {
        if (intoWater(level)) {
            return;
        }
        if (!onTheWay() || phaseTicks > CRAWL_MOST) {
            halt();
            setPhase(Phase.OUT);                         // there (or given up): still again
            setDoing(CALM);
            return;
        }
        setDoing(CRAWL);
    }

    // --- night flights (step 4) -----------------------------------------------------------------------------------------

    /** The day time on the shared clock here (Minecraft's: 0 is 6:00), within one day. */
    private long dayTime(Level level) {
        return Math.floorMod(Colony.dayTimeAt(level, blockPosition()), 24000L);
    }

    /** Which night it is (the shared clock's day number: a night from 20:00 to 6:00 lies within one). */
    private long night(Level level) {
        return Math.floorDiv(Colony.dayTimeAt(level, blockPosition()), 24000L);
    }

    /** Whether it is a dry night here between these day times. */
    private boolean dryNight(Level level, long from, long to) {
        long t = dayTime(level);
        return t >= from && t < to && !level.isRainingAt(BlockPos.containing(getX(), getY() + 1.0, getZ()));
    }

    /**
     * Its night flight out of its water, looked for while it hangs: on a dry night in the rains, 20:00 to 2:00, once a night
     * at most. A light it senses pulls it, when it left its water {@link #NIGHTS_BETWEEN} nights ago or more; else, hungry
     * a game day with no meal (its water empty for it), it flies to other water. True when it sets off (swimming up first).
     */
    private boolean nightFlight(ServerLevel level) {
        if (!dryNight(level, FLIGHT_FROM, FLIGHT_TO) || Seasons.now(level, blockPosition()) != Seasons.Season.RAINS) {
            return false;
        }
        long tonight = night(level);
        if (tonight == leftOn) {
            return false;
        }
        if (tonight - leftOn >= NIGHTS_BETWEEN) {
            BlockPos l = LightSense.find(level, position());
            if (l != null) {
                List<Vec3> grounds = groundsUnder(level, l);
                if (!grounds.isEmpty()) {
                    // it comes down on the first ground by the light it reaches (the nearest to it), then crawls in to the
                    // ground nearest the light on its side (the films, 2026-12-10: down anywhere near, it often landed past
                    // the light and crawled a slow U-turn back round it for 27 s)
                    Vec3 me = position();
                    Comparator<Vec3> fromMe = Comparator.comparingDouble(g -> Math.hypot(g.x - me.x, g.z - me.z));
                    Vec3 down = grounds.stream().min(fromMe).orElseThrow();
                    Vec3 c = Vec3.atCenterOf(l);
                    double nearest = Math.hypot(grounds.get(0).x - c.x, grounds.get(0).z - c.z) + 0.01;
                    Vec3 in = grounds.stream().filter(g -> Math.hypot(g.x - c.x, g.z - c.z) <= nearest).min(fromMe).orElseThrow();
                    if (leaveWater(level, down, false)) {
                        light = l;
                        underLight = in;
                        leftOn = tonight;
                        return true;
                    }
                }
            }
        }
        if (hungryFor >= EMPTY_WATER) {
            BlockPos w = waterToComeDownOn(level, home(), NEW_WATER_NEAR, NEW_WATER_FAR);
            if (w != null && leaveWater(level, onWater(level, w), true)) {
                leftOn = tonight;
                hungryFor = 0;
                return true;
            }
        }
        return false;
    }

    /**
     * Off out of the water: it swims up to the surface where it is, then takes off, its flight planned from the air over
     * the water to where its feet come down; false when there is no way.
     */
    private boolean leaveWater(ServerLevel level, Vec3 down, boolean onWater) {
        BlockPos top = topWater(level, Mth.floor(getX()), Mth.floor(getZ()));
        if (top == null) {
            return false;
        }
        double s = getScale();
        Vec3 up = new Vec3(getX(), top.getY() + surfaceIn(level, top) - (FLOAT + SWIM_BODY) * s, getZ());
        Vec3 off = new Vec3(getX(), top.getY() + 1.0 + AIR_GAP, getZ());
        if (!WINGS.room(level, WINGS.body(up)) || !FLY_WINGS.room(level, FLY_WINGS.body(off))) {
            return false;
        }
        HoverFlight air = planAir(level, off, down, onWater);
        HoverFlight rise = air == null ? null : HoverFlight.plan(level, WINGS, position(), up, Vec3.ZERO, WINGS.cruise());
        if (rise == null) {
            return false;
        }
        target = null;
        hang = null;
        swim = rise;
        setPhase(Phase.RISE);
        flight = air;
        downAt = down;
        downOnWater = onWater;
        liftTo = off;
        liftFromWater = true;
        return true;
    }

    /** Off from land: it takes off where it stands, its flight planned from there; false when there is no way. */
    private boolean leaveLand(ServerLevel level, Vec3 down, boolean onWater) {
        Vec3 up = position().add(0.0, AIR_GAP, 0.0);     // its flight starts just clear of the ground, never resting on it
        HoverFlight air = planAir(level, up, down, onWater);
        if (air == null) {
            return false;
        }
        halt();
        setPhase(Phase.TAKEOFF);
        flight = air;
        downAt = down;
        downOnWater = onWater;
        liftTo = up;
        liftFromWater = false;
        startTakeoff();
        return true;
    }

    /** Its route in the air from where it takes off to over where its feet come down. */
    @Nullable
    private HoverFlight planAir(ServerLevel level, Vec3 from, Vec3 down, boolean onWater) {
        Vec3 to = over(down, onWater);
        if (!FLY_WINGS.room(level, FLY_WINGS.body(to))) {
            return null;
        }
        return HoverFlight.cruise(level, FLY_WINGS, from, to, Vec3.ZERO, FLY_WINGS.cruise(), LONG_FLIGHT, FLY_UP);
    }

    /** Where its flight ends over where its feet come down: over the ground, or in the air over the water block. */
    static Vec3 over(Vec3 down, boolean onWater) {
        return onWater ? new Vec3(down.x, Mth.floor(down.y) + 1.0 + AIR_GAP, down.z) : down.add(0.0, LAND_HIGH, 0.0);
    }

    /** Where its feet come down on a water block: its middle, its body floating at the surface. */
    Vec3 onWater(LevelReader level, BlockPos w) {
        return new Vec3(w.getX() + 0.5, w.getY() + surfaceIn(level, w) - FLOAT * getScale(), w.getZ() + 0.5);
    }

    /** At the surface or on the ground: the takeoff begins (its feet held, then lifted into the air with the clip's body). */
    private void startTakeoff() {
        swim = null;
        liftFrom = position();
        placed(true);
        setPhase(Phase.TAKEOFF);
        setDoing(TAKEOFF);
    }

    private void rising(ServerLevel level) {
        if (swim == null || flight == null) {
            settleWhereItIs(level);
            return;
        }
        if (watch(level)) {
            return;                                      // alarmed on its way up: it darts off instead
        }
        Vec3 at = along(swim);
        setDoing(SWIM);
        if (swim.there(at)) {
            startTakeoff();
        } else if (swim.late()) {
            settleWhereItIs(level);
        }
    }

    private void takingOff(ServerLevel level) {
        if (flight == null || liftFrom == null || liftTo == null) {
            fall(level);
            return;
        }
        int t = doingFor();
        double floated = liftFromWater ? Mth.clamp(t / (double) blend(), 0.0, 1.0) * SWIM_BODY * getScale() : 0.0;
        double lift = Mth.clamp((clipTick() - LIFT_FROM) / (double) (LIFT_TO - LIFT_FROM), 0.0, 1.0);
        double y = Mth.lerp(lift, liftFrom.y + floated, liftTo.y);
        setPos(liftFrom.x, y, liftFrom.z);
        setDeltaMovement(Vec3.ZERO);
        pitchTo(0.0F);
        if (playedOut()) {
            setPos(liftTo.x, liftTo.y, liftTo.z);
            setPhase(Phase.FLY);
            setDoing(FLY);
        }
    }

    private void flying(ServerLevel level) {
        if (flight == null) {
            fall(level);
            return;
        }
        Vec3 at = along(flight);
        setDoing(FLY);
        if (flight.there(at)) {
            liftFrom = position();
            setPhase(Phase.LAND);
            setDoing(LAND);
        } else if (flight.late()) {
            fall(level);                                 // something put in its way: it drops
        }
    }

    /**
     * Hit in flight: it comes down in its landing (its wings folding) on what is under it, the ground (where it plays dead)
     * or the water (where it settles in); false when nothing is under it near enough.
     */
    private boolean knockedDown(ServerLevel level, @Nullable Vec3 from) {
        BlockPos.MutableBlockPos p = BlockPos.containing(getX(), getY(), getZ()).mutable();
        for (int i = 0; i < 16 && level.isLoaded(p); i++, p.move(Direction.DOWN)) {
            BlockState s = level.getBlockState(p);
            if (s.getFluidState().is(FluidTags.WATER)) {
                BlockPos w = topWater(level, p.getX(), p.getZ());
                if (w == null) {
                    return false;
                }
                downAt = new Vec3(getX(), onWater(level, w).y, getZ());
                downOnWater = true;
            } else if (!s.getCollisionShape(level, p).isEmpty()) {
                double top = p.getY() + s.getCollisionShape(level, p).max(Direction.Axis.Y);
                if (top > getY() + 1.0E-3) {
                    return false;                        // (in a block already: it just drops)
                }
                downAt = new Vec3(getX(), top, getZ());
                downOnWater = false;
            } else {
                continue;
            }
            flight = null;
            liftFrom = position();
            hitDown = true;
            fleeFrom = from;
            setPhase(Phase.LAND);
            setDoing(LAND);
            return true;
        }
        return false;
    }

    /** Its flight cut short: it drops where it is (into the water it settles there). */
    private void fall(ServerLevel level) {
        placed(false);
        setPhase(Phase.OUT);
        setDoing(CALM);
    }

    /**
     * Coming down: it is lowered to where its feet come down as the clip brakes and thumps down; on the water its feet then
     * sink to a swim's depth as it blends into its swim (its body keeping its place), and it settles in.
     */
    private void landing(ServerLevel level) {
        if (downAt == null || liftFrom == null) {
            fall(level);
            return;
        }
        int t = doingFor();
        setDeltaMovement(Vec3.ZERO);
        if (doing() == LAND) {
            double share = Mth.clamp(t / (double) (blend() + LAND_DROP), 0.0, 1.0);
            Vec3 at = liftFrom.lerp(downAt, share);
            setPos(at.x, at.y, at.z);
            pitchTo(0.0F);
            if (!playedOut()) {
                return;
            }
            if (downOnWater) {
                liftFrom = position();
                setDoing(SWIM);                          // into the water: its body floats on as its feet sink
                return;
            }
            placed(false);
            if (hitDown) {
                Vec3 from = fleeFrom;
                playDead(from);                          // knocked down: it lies stiff
                return;
            }
            setPhase(Phase.OUT);                         // down on the ground (under its light, or wherever it came)
            setDoing(CALM);
            return;
        }
        double sink = Mth.clamp(t / (double) blend(), 0.0, 1.0) * SWIM_BODY * getScale();
        setPos(liftFrom.x, liftFrom.y - sink, liftFrom.z);
        if (t >= blend()) {
            BlockPos w = topWater(level, Mth.floor(getX()), Mth.floor(getZ()));
            setHome(w != null ? w : blockPosition());   // its new water (or its old one, back from a light)
            light = null;
            underLight = null;
            settleWhereItIs(level);
        }
    }

    /**
     * At its light: it crawls in to the ground nearest the light (unless a player there would alarm it) and keeps still
     * there facing it; at 4:30 (or by day, or its light out) the light holds it no more.
     */
    private void atLight(ServerLevel level) {
        long t = dayTime(level);
        if (!level.isLoaded(light) || !LightSense.shines(level, light) || t >= LIGHT_TILL || t < FLIGHT_FROM) {
            light = null;                                // back to water next
            underLight = null;
            return;
        }
        if (underLight == null || position().distanceTo(underLight) <= LIGHT_NEAR) {
            Vec3 c = Vec3.atCenterOf(light);
            turnTo((float) (Mth.atan2(c.z - getZ(), c.x - getX()) * Mth.RAD_TO_DEG) - 90.0F, HANG_TURN * 0.5F);
            return;                                      // under it: still, facing it
        }
        if (phaseTicks % 20 == 10 && onGround() && !alarmed(level, underLight, false)
                && go(underLight.x, underLight.y, underLight.z, CRAWL_PACE)) {
            setPhase(Phase.CRAWL);                       // pulled in to the light
            setDoing(CRAWL);
        }
    }

    /** Whether anything would alarm it at a place ({@link #alarmReach}). */
    private boolean alarmed(ServerLevel level, Vec3 at, boolean inWater) {
        for (Entity e : level.getEntities(this, new AABB(at, at).inflate(HUNTER_NEAR + 1.0), e -> alarmReach(e, inWater) > 0.0)) {
            if (e.position().distanceTo(at) <= alarmReach(e, inWater)) {
                return true;
            }
        }
        return false;
    }

    /** Out of the water on a dry night: off to the nearest water it can come down on (none: it looks again in a minute). */
    private void backToWater(ServerLevel level) {
        BlockPos w = waterToComeDownOn(level, blockPosition(), 0, NEW_WATER_FAR);
        if (w == null || !leaveLand(level, onWater(level, w), true)) {
            lookAgainAt = tickCount + LOOK_AGAIN;
        }
    }

    /**
     * The ground it comes down on under a light: within {@link #LIGHT_GROUND} blocks of its column, at most
     * {@link #LIGHT_DROP} under it, dry and firm, with room to come down, none where a player would alarm it; nearest the
     * light's column first.
     */
    List<Vec3> groundsUnder(ServerLevel level, BlockPos l) {
        List<Vec3> out = new ArrayList<>();
        for (int dx = -LIGHT_GROUND; dx <= LIGHT_GROUND; dx++) {
            for (int dz = -LIGHT_GROUND; dz <= LIGHT_GROUND; dz++) {
                if (dx * dx + dz * dz > LIGHT_GROUND * LIGHT_GROUND) {
                    continue;
                }
                for (int y = l.getY() + 1; y >= l.getY() - LIGHT_DROP; y--) {
                    BlockPos p = new BlockPos(l.getX() + dx, y, l.getZ() + dz);
                    if (!level.isLoaded(p)) {
                        break;
                    }
                    BlockState s = level.getBlockState(p);
                    if (!s.getFluidState().isEmpty()) {
                        break;                           // water under the light: no ground here
                    }
                    if (!s.getCollisionShape(level, p).isEmpty()) {
                        continue;
                    }
                    BlockPos below = p.below();
                    BlockState b = level.getBlockState(below);
                    if (below.equals(l) || !b.getFluidState().isEmpty() || !b.isFaceSturdy(level, below, Direction.UP)) {
                        continue;
                    }
                    Vec3 feet = new Vec3(p.getX() + 0.5, p.getY(), p.getZ() + 0.5);
                    if (FLY_WINGS.room(level, FLY_WINGS.body(feet)) && FLY_WINGS.room(level, FLY_WINGS.body(over(feet, false)))
                            && !alarmed(level, feet, false)) {
                        out.add(feet);
                    }
                    break;
                }
            }
        }
        Vec3 c = Vec3.atCenterOf(l);
        out.sort(Comparator.comparingDouble(f -> Math.hypot(f.x - c.x, f.z - c.z) + Math.abs(f.y - c.y) * 0.1));
        return out;
    }

    /**
     * The nearest water it can come down on from {@code near} to {@code far} blocks of a place (the top water, open over
     * it to come down, room to swim under its surface), looked for ring by ring outward, or null.
     */
    @Nullable
    BlockPos waterToComeDownOn(ServerLevel level, BlockPos c, int near, int far) {
        for (int r = near; r <= far; r++) {
            BlockPos best = null;
            double bestD = Double.MAX_VALUE;
            for (int dx = -r; dx <= r; dx++) {
                for (int dz = -r; dz <= r; dz++) {
                    if (Math.max(Math.abs(dx), Math.abs(dz)) != r) {
                        continue;                        // this ring only
                    }
                    double d = dx * dx + dz * dz;
                    if (d < (double) near * near || d > (double) far * far || d >= bestD) {
                        continue;
                    }
                    BlockPos w = topWater(level, c.getX() + dx, c.getZ() + dz);
                    if (w != null && comesDownOn(level, w)) {
                        best = w;
                        bestD = d;
                    }
                }
            }
            if (best != null) {
                return best;
            }
        }
        return null;
    }

    /** Whether it can come down on this top water: room in the air over it and to swim under its surface. */
    private boolean comesDownOn(ServerLevel level, BlockPos w) {
        Vec3 down = onWater(level, w);
        return FLY_WINGS.room(level, FLY_WINGS.body(over(down, true)))
                && WINGS.room(level, WINGS.body(down.subtract(0.0, SWIM_BODY * getScale(), 0.0)));
    }

    // --- its hunt (step 2) ------------------------------------------------------------------------------------------------

    /** Its holds: where each prey lies in its claws, and the longest it takes ({@code tools/water_bug_holds.py write}). */
    static Holds.Book holds() {
        return Holds.of("giant_water_bug");
    }

    /** The holds' name of an animal's kind (its entity id's, the model's), or null when it is none of its prey. */
    @Nullable
    public static String preyKind(Entity e) {
        ResourceLocation id = BuiltInRegistries.ENTITY_TYPE.getKey(e.getType());
        return SavannaMod.MODID.equals(id.getNamespace()) && holds().get(id.getPath()) != null ? id.getPath() : null;
    }

    /**
     * Whether it takes this animal: one of its prey (its holds file's) drawn no longer than its claws hold, alive, its middle
     * in the water (a frog with only its feet in it is not), free (held by nothing, holding nothing), not a named one, nor
     * one from a bucket.
     */
    public static boolean takes(Entity e) {
        if (!(e instanceof LivingEntity l) || !l.isAlive() || l.isRemoved() || l.isPassenger() || l.isVehicle() || l.hasCustomName()
                || l.isInvulnerable() || l instanceof Bucketable b && b.fromBucket()
                || !l.level().getFluidState(BlockPos.containing(middle(l))).is(FluidTags.WATER)) {
            return false;
        }
        String kind = preyKind(l);
        return kind != null && holds().get(kind).length() * l.getScale() <= holds().longest() + 1.0E-4;
    }

    /** Whether it takes this animal and it moves slowly enough to be stalked (never a barb or a tilapia fry: too quick). */
    static boolean slow(LivingEntity e) {
        if (e instanceof BarbEntity || e instanceof TilapiaEntity) {
            return false;
        }
        double dx = e.getX() - e.xo, dy = e.getY() - e.yo, dz = e.getZ() - e.zo;
        return dx * dx + dy * dy + dz * dz < SLOW * SLOW;
    }

    /** Where its claws close: their middle ahead of its feet (as it faces now). */
    public Vec3 claws() {
        float yaw = getYRot() * Mth.DEG_TO_RAD;
        double s = getScale();
        return new Vec3(getX() - Mth.sin(yaw) * CLAWS_AHEAD * s, getY() + CLAWS_UP * s, getZ() + Mth.cos(yaw) * CLAWS_AHEAD * s);
    }

    /** An animal's middle. */
    static Vec3 middle(Entity e) {
        return e.getBoundingBox().getCenter();
    }

    /** Prey another bug holds, stalks or strikes at is its. */
    private boolean claimed(ServerLevel level, LivingEntity prey) {
        return !level.getEntitiesOfClass(GiantWaterBugEntity.class, prey.getBoundingBox().inflate(STALK_LOSE + 2),
                b -> b != this && b.isAlive() && b.target == prey).isEmpty();
    }

    /** Prey within its strike's reach ahead of it now (the nearest), or null. */
    @Nullable
    private LivingEntity strikable(ServerLevel level) {
        Vec3 c = claws();
        LivingEntity best = null;
        double bestD = Double.MAX_VALUE;
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new AABB(c, c).inflate(STRIKE_REACH + 0.3),
                GiantWaterBugEntity::takes)) {
            double d = middle(e).distanceTo(c);
            if (d <= STRIKE_REACH && d < bestD && facing(e.getX(), e.getZ(), STRIKE_ARC) && !claimed(level, e)) {
                best = e;
                bestD = d;
            }
        }
        return best;
    }

    /** Slow prey within its stalk's reach (the nearest), or null. */
    @Nullable
    private LivingEntity stalkable(ServerLevel level) {
        LivingEntity best = null;
        double bestD = Double.MAX_VALUE;
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(STALK_FROM),
                e -> takes(e) && slow(e))) {
            double d = middle(e).distanceTo(position());
            if (d <= STALK_FROM && d < bestD && !claimed(level, e)) {
                best = e;
                bestD = d;
            }
        }
        return best;
    }

    /** The nearest prey it sees within this many blocks, or null. */
    @Nullable
    private LivingEntity nearestPrey(ServerLevel level, double reach) {
        LivingEntity best = null;
        double bestD = Double.MAX_VALUE;
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(reach), GiantWaterBugEntity::takes)) {
            double d = e.distanceToSqr(this);
            if (d < bestD && d <= reach * reach) {
                best = e;
                bestD = d;
            }
        }
        return best;
    }

    /**
     * Strikes at prey near its claws (or a player's foot, taken for prey: it darts off after): its body lunges at it (as far
     * as the water lets it) as the claws come out.
     */
    private void strikeAt(ServerLevel level, LivingEntity prey) {
        target = prey;
        fleeFrom = prey instanceof Player ? prey.position() : null;
        swim = null;
        lungeFrom = position();
        Vec3 want = aim(prey).subtract(claws());
        if (want.length() > LUNGE_MOST) {
            want = want.normalize().scale(LUNGE_MOST);
        }
        lungeTo = lungeFrom;
        for (double share = 1.0; share > 0.1; share -= 0.25) {
            Vec3 to = lungeFrom.add(want.scale(share));
            if (WINGS.room(level, WINGS.body(to))) {
                lungeTo = to;
                break;
            }
        }
        setDeltaMovement(Vec3.ZERO);
        pitchTo(0.0F);
        setPhase(Phase.STRIKE);
        setDoing(STRIKE);
        if (doing() == STRIKE && doingFor() > 0) {
            setDoing(SWIM);                              // (a strike still on: its clip from the start again)
            setDoing(STRIKE);
        }
    }

    private void striking(ServerLevel level) {
        int t = clipTick();
        LivingEntity prey = target;
        if (prey != null && t <= HOLD_AT) {
            Vec3 to = aim(prey);
            turnTo((float) (Mth.atan2(to.z - getZ(), to.x - getX()) * Mth.RAD_TO_DEG) - 90.0F, STRIKE_TURN);
            double share = Mth.clamp((doingFor() + 1) / (double) (blend() + HOLD_AT), 0.0, 1.0);
            Vec3 at = lungeFrom.lerp(lungeTo, share);
            setPos(at.x, at.y, at.z);
        }
        setDeltaMovement(Vec3.ZERO);
        if (t == HOLD_AT) {
            Vec3 c = claws();
            if (prey instanceof Player p) {
                if (p.isAlive() && aim(p).distanceTo(c) <= CATCH_REACH) {
                    bitePlayer(p, TOE_BITE);             // the toe-bite: once, then it darts off
                }
                fleeFrom = p.position();
            } else if (prey != null && takes(prey) && middle(prey).distanceTo(c) <= CATCH_REACH && grab(prey)) {
                playSound(SoundEvents.FOX_BITE, 0.3F, 1.8F);
            }
            startleNear(level, c);
            target = null;
        }
        if (playedOut()) {
            lungeFrom = lungeTo = null;
            if (holding() != null) {
                startFeed(level);
            } else if (fleeFrom != null) {
                flee(level, fleeFrom);                   // it struck at a foot: off it goes
            } else if (hang != null) {
                swimTo(level, hang, WINGS.cruise());     // missed: back to its spot
            } else {
                goToSpot(level, null);
            }
        }
    }

    /** The barbs and tadpoles near a strike burst away from it. */
    private void startleNear(ServerLevel level, Vec3 at) {
        for (net.minecraft.world.entity.animal.AbstractSchoolingFish f : level.getEntitiesOfClass(
                net.minecraft.world.entity.animal.AbstractSchoolingFish.class, new net.minecraft.world.phys.AABB(at, at).inflate(STARTLE_NEAR),
                f -> f.isAlive() && !f.isPassenger())) {
            if (f instanceof BarbEntity barb) {
                barb.startle(at);
            } else if (f instanceof TadpoleEntity tadpole) {
                tadpole.startle(at);
            }
        }
    }

    /** Lets go of its spot and swims slowly at slow prey; false when there is no way to it. */
    private boolean stalkTo(ServerLevel level, LivingEntity prey) {
        HoverFlight f = HoverFlight.plan(level, WINGS, position(), stalkAim(prey), swim != null ? swim.velocity() : Vec3.ZERO, STALK_SPEED);
        if (f == null) {
            return false;
        }
        target = prey;
        swim = f;
        hang = null;
        setPhase(Phase.STALK);
        return true;
    }

    /** Where its feet go to have its claws at its prey: short of it by its claws' reach, at its height. */
    private Vec3 stalkAim(LivingEntity prey) {
        Vec3 m = middle(prey);
        Vec3 flat = new Vec3(m.x - getX(), 0, m.z - getZ());
        Vec3 back = flat.lengthSqr() < 1.0E-6 ? Vec3.ZERO : flat.normalize().scale(CLAWS_AHEAD * getScale());
        return new Vec3(m.x - back.x, m.y - CLAWS_UP * getScale(), m.z - back.z);
    }

    private void stalking(ServerLevel level) {
        if (watch(level)) {
            return;
        }
        LivingEntity prey = target;
        if (prey == null || !takes(prey) || prey.distanceTo(this) > STALK_LOSE || phaseTicks > STALK_MOST || claimed(level, prey)) {
            target = null;
            goToSpot(level, null);                       // given up: to the nearest spot
            return;
        }
        if (middle(prey).distanceTo(claws()) <= STRIKE_REACH && facing(prey.getX(), prey.getZ(), STRIKE_ARC)) {
            strikeAt(level, prey);
            return;
        }
        if (swim == null || phaseTicks % 10 == 0 || swim.late() || swim.there(position())) {
            HoverFlight f = HoverFlight.plan(level, WINGS, position(), stalkAim(prey), swim != null ? swim.velocity() : Vec3.ZERO, STALK_SPEED);
            if (f == null) {
                target = null;
                goToSpot(level, null);
                return;
            }
            swim = f;
        }
        Vec3 at = swim.step(position());
        Vec3 v = swim.velocity();
        setPos(at.x, at.y, at.z);
        setDeltaMovement(v);
        Vec3 to = middle(prey);
        turnTo((float) (Mth.atan2(to.z - getZ(), to.x - getX()) * Mth.RAD_TO_DEG) - 90.0F, TURN);
        double flat = Math.sqrt(v.x * v.x + v.z * v.z);
        pitchTo(v.length() > 0.004 ? Mth.clamp((float) (Mth.atan2(v.y, flat) * Mth.RAD_TO_DEG), -PITCH_MOST, PITCH_MOST) : 0.0F);
        setDoing(SWIM);
    }

    /**
     * Its claws close on its catch: the prey rides it from now on (drawn at its claws by its renderer), its own will off
     * and kept from harm while held.
     */
    boolean grab(LivingEntity prey) {
        boolean still = prey instanceof Mob m && m.isNoAi();
        Vec3 from = prey.position();
        if (!prey.startRiding(this, true)) {
            return false;
        }
        preyWasStill = still;
        if (prey instanceof Mob m) {
            m.setNoAi(true);
        }
        prey.setInvulnerable(true);
        bigMeal = prey instanceof BarbEntity || prey instanceof BullfrogEntity;
        fedFor = 0;
        entityData.set(DATA_CAUGHT_AT, level().getGameTime());
        entityData.set(DATA_CAUGHT_FROM, new org.joml.Vector3f((float) from.x, (float) from.y, (float) from.z));
        return true;
    }

    /** Where its catch was taken from (both sides; its feet then). */
    public Vec3 caughtFrom() {
        org.joml.Vector3f f = entityData.get(DATA_CAUGHT_FROM);
        return new Vec3(f.x, f.y, f.z);
    }

    /** What it holds in its claws (both sides; null: nothing). */
    @Nullable
    public LivingEntity holding() {
        return getFirstPassenger() instanceof LivingEntity l ? l : null;
    }

    /** Whether the venom has worked on what it holds (both sides): it is weak, a frog limp. */
    public boolean venomTook() {
        long at = entityData.get(DATA_CAUGHT_AT);
        return at >= 0 && level().getGameTime() - at >= VENOM_TICKS;
    }

    /** The pace its held prey's clip plays at: thrashing at first, weak once the venom works. */
    public float heldPace() {
        return venomTook() ? WEAK_PACE : 1.0F;
    }

    /** Its meal begins: back to its spot, or after a stalk up to the top of the water where it is, to feed there. */
    private void startFeed(ServerLevel level) {
        if (hang == null) {
            BlockPos top = topWater(level, Mth.floor(getX()), Mth.floor(getZ()));
            Vec3 up = top == null ? position()
                    : new Vec3(getX(), top.getY() + surfaceIn(level, top) - STRAPS_UP * getScale(), getZ());
            hang = new Hang(WINGS.room(level, WINGS.body(up)) ? up : position(), getYRot(), OPEN);
        }
        swim = null;
        setPhase(Phase.FEED);
        setDoing(FEED);
    }

    private void feeding(ServerLevel level) {
        if (holding() == null) {
            entityData.set(DATA_CAUGHT_AT, -1L);         // its catch gone (a hunter took it, it was unloaded): hungry still
            if (hang == null || !swimTo(level, hang, WINGS.cruise())) {
                goToSpot(level, null);
            }
            return;
        }
        fedFor++;
        setDoing(FEED);
        setDeltaMovement(Vec3.ZERO);
        if (hang != null) {
            Vec3 to = hang.at.subtract(position());
            if (to.length() > 0.001) {                   // drifting to where it feeds, its catch held
                Vec3 at = to.length() <= DRIFT ? hang.at : position().add(to.normalize().scale(DRIFT));
                if (WINGS.room(level, WINGS.body(at))) {
                    setPos(at.x, at.y, at.z);
                }
            } else if (Math.abs(Mth.wrapDegrees(hang.yaw - getYRot())) > 1.0F) {
                turnTo(hang.yaw, HANG_TURN);
            }
        }
        if (fedFor >= FEED_TICKS) {
            eat(level);
        }
    }

    /** Its meal is over: it lets go of an empty skin, gone in a few bubbles, and is full for a while. */
    private void eat(ServerLevel level) {
        LivingEntity prey = holding();
        Vec3 c = claws();
        if (prey != null) {
            prey.stopRiding();
            prey.discard();
        }
        entityData.set(DATA_CAUGHT_AT, -1L);
        level.sendParticles(ParticleTypes.BUBBLE, c.x, c.y, c.z, 8, 0.06, 0.06, 0.06, 0.02);
        hungryAt = tickCount + (bigMeal ? BIG_FULL : SMALL_FULL);
        hungryFor = 0;
        fedFor = 0;
        if (hang == null) {
            settleWhereItIs(level);
        } else if (!swimTo(level, hang, WINGS.cruise())) {      // (at its spot it hangs at once; short of it, swims there)
            startHang(new Hang(position(), hang.yaw, hang.kind));
        }
    }

    /**
     * Drops what it holds: alive and well while it still thrashes, dead once the venom has worked (it sinks, belly up).
     * On the server.
     */
    void letGo() {
        LivingEntity prey = holding();
        boolean dead = venomTook();
        entityData.set(DATA_CAUGHT_AT, -1L);
        fedFor = 0;
        if (prey == null || level().isClientSide) {
            return;
        }
        prey.stopRiding();
        prey.setInvulnerable(false);
        if (prey instanceof Mob m) {
            m.setNoAi(preyWasStill);
        }
        if (dead) {
            prey.kill();
        }
    }

    /** Nobody steers a water bug: its catch rides it but never drives it. */
    @Override
    @Nullable
    public LivingEntity getControllingPassenger() {
        return null;
    }

    @Override
    public boolean shouldRiderSit() {
        return false;
    }

    /** Its catch held across its claws (its renderer draws it there exactly; this is its place for the game). */
    @Override
    protected void positionRider(Entity passenger, Entity.MoveFunction callback) {
        Vec3 c = claws();
        Placement.seat(passenger, callback, c.x, c.y - passenger.getBbHeight() * 0.5, c.z, getYRot() + 90.0F);
    }

    /** Gone: what it holds is let go (eaten already in all but name once the venom worked and it is gone for good). */
    @Override
    public void remove(RemovalReason reason) {
        if (!level().isClientSide && reason != RemovalReason.UNLOADED_TO_CHUNK && reason != RemovalReason.UNLOADED_WITH_PLAYER
                && reason != RemovalReason.CHANGED_DIMENSION) {
            LivingEntity prey = holding();
            if (prey != null && venomTook() && reason.shouldDestroy()) {
                prey.stopRiding();
                prey.discard();
            } else {
                letGo();
            }
        }
        super.remove(reason);
    }

    // --- its water and its hang spots --------------------------------------------------------------------------------------

    /**
     * The top block of the water in a column, when it is a water source (with no water over it; a plant over it or in it
     * may be), or null: dry land, or water under something solid.
     */
    @Nullable
    public static BlockPos topWater(LevelReader level, int x, int z) {
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos(x, 0, z);
        if (!level.hasChunkAt(p)) {
            return null;
        }
        int top = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z) - 1;
        for (int y = top; y >= top - 3; y--) {
            p.setY(y);
            FluidState f = level.getFluidState(p);
            if (f.is(FluidTags.WATER)) {
                return f.isSource() ? p.immutable() : null;
            }
            BlockState s = level.getBlockState(p);
            if (!cover(level, p, s) && !s.getCollisionShape(level, p).isEmpty()) {
                return null;
            }
        }
        return null;
    }

    /** The water block on the bed under a column's top water, or null. */
    @Nullable
    static BlockPos bedWater(LevelReader level, int x, int z) {
        BlockPos w = topWater(level, x, z);
        if (w == null) {
            return null;
        }
        while (level.getFluidState(w.below()).is(FluidTags.WATER) && w.getY() > level.getMinBuildHeight()) {
            w = w.below();
        }
        return w;
    }

    /** The top water within this many blocks of a place nearest it, or null. */
    @Nullable
    public static BlockPos waterNear(LevelReader level, BlockPos at, int reach) {
        BlockPos best = null;
        double bestD = Double.MAX_VALUE;
        for (int dx = -reach; dx <= reach; dx++) {
            for (int dz = -reach; dz <= reach; dz++) {
                double d = dx * dx + dz * dz;
                if (d >= bestD || d > reach * reach) {
                    continue;
                }
                BlockPos w = topWater(level, at.getX() + dx, at.getZ() + dz);
                if (w != null) {
                    best = w;
                    bestD = d;
                }
            }
        }
        return best;
    }

    /** A plant floating on the water it can hang under: a hippo grass mat, a lily pad, the lotus's pads. */
    static boolean cover(LevelReader level, BlockPos p, BlockState s) {
        return s.getBlock() instanceof HippoGrassBlock || s.is(Blocks.LILY_PAD) || s.getBlock() instanceof BlueNileLotusBlock
                || s.is(WoodlandPlantBlocks.LOTUS_GUARD.get());
    }

    /** The water's surface in a top water block (blocks over its floor: 8 ninths for a source). */
    static double surfaceIn(LevelReader level, BlockPos w) {
        return level.getFluidState(w).getHeight(level, w);
    }

    /**
     * The hang spots within {@code reach} blocks of {@code center} for a bug of this size, in the top block of the water,
     * facing out over open water (a water block in front): in a reed's block, its tail among the stems; under a floating
     * mat or pad whose edge it is, its tail under it and its head out; or by the bank, its back to it. Each one its body
     * fits at.
     */
    public static List<Hang> hangsNear(Level level, BlockPos center, int reach, double scale) {
        List<Hang> out = new ArrayList<>();
        for (int dx = -reach; dx <= reach; dx++) {
            for (int dz = -reach; dz <= reach; dz++) {
                if (dx * dx + dz * dz > reach * reach) {
                    continue;
                }
                BlockPos w = topWater(level, center.getX() + dx, center.getZ() + dz);
                if (w != null) {
                    spotsAt(level, w, scale, out);
                }
            }
        }
        return out;
    }

    /** The hang spots in one top water block (one for each way out over open water it has). */
    static void spotsAt(Level level, BlockPos w, double scale, List<Hang> out) {
        BlockState in = level.getBlockState(w);
        boolean reed = in.getBlock() instanceof ReedBlock;
        Vec3 stems = reed ? Vec3.atLowerCornerOf(w).add(0.5, 0, 0.5).add(in.getOffset(level, w)) : null;
        boolean covered = cover(level, w.above(), level.getBlockState(w.above()));
        double y = w.getY() + surfaceIn(level, w) - STRAPS_UP * scale;
        for (Direction f : Direction.Plane.HORIZONTAL) {
            BlockPos front = w.relative(f);
            if (!level.getFluidState(front).is(FluidTags.WATER)) {
                continue;
            }
            Vec3 way = new Vec3(f.getStepX(), 0, f.getStepZ());
            Vec3 middle = Vec3.atLowerCornerOf(w).add(0.5, 0, 0.5);
            Vec3 feet;
            int kind;
            BlockPos back = w.relative(f.getOpposite());
            BlockState behind = level.getBlockState(back);
            if (reed) {
                feet = stems.add(way.scale(REED_OUT * scale));
                kind = REED;
            } else if (covered && !cover(level, front.above(), level.getBlockState(front.above()))) {
                feet = middle.add(way.scale(0.5));       // at the edge: its tail under the mat, its head out
                kind = COVER;
            } else if (behind.getFluidState().isEmpty() && behind.isFaceSturdy(level, back, f)) {
                feet = middle.add(way.scale(-0.5 + BANK_OUT * scale));
                kind = BANK;
            } else {
                continue;
            }
            Vec3 at = new Vec3(feet.x, y, feet.z);
            if (!WINGS.room(level, WINGS.body(at))) {
                continue;
            }
            float skew = (Math.floorMod(w.hashCode() * 31 + f.ordinal() * 7, 61) - 30) / 30.0F * HANG_SKEW;
            out.add(new Hang(at, f.toYRot() + skew, kind));
        }
    }

    /**
     * Its spots within {@code reach} of a place, best first (a better kind, then nearer), none another bug hangs at or swims
     * to, none within the reach of anything that alarms it ({@link #alarmReach}: so a dart never ends back beside it).
     */
    private List<Hang> freeSpots(ServerLevel level, BlockPos center, int reach) {
        List<Hang> spots = hangsNear(level, center, reach, getScale());
        List<GiantWaterBugEntity> others = level.getEntitiesOfClass(GiantWaterBugEntity.class, getBoundingBox().inflate(REACH * 2 + 2),
                b -> b != this && b.isAlive());
        spots.removeIf(h -> others.stream().anyMatch(b -> b.hang != null && b.hang.at.distanceTo(h.at) < TAKEN_NEAR));
        List<Entity> alarms = level.getEntities(this, new AABB(center).inflate(reach + HUNTER_NEAR + 1.0), e -> alarmReach(e, true) > 0.0);
        if (!alarms.isEmpty()) {
            spots.removeIf(h -> alarms.stream().anyMatch(e -> e.position().distanceTo(h.at) <= alarmReach(e, true)));
        }
        Vec3 me = position();
        spots.sort(Comparator.comparingDouble(h -> h.at.distanceTo(me) + h.kind * KIND_BLOCKS));
        return spots;
    }

    /** Its home (where it first came, set to its water when it spawns). */
    @Override
    public BlockPos home() {
        BlockPos h = super.home();
        return h == null ? blockPosition() : h;
    }

    // --- in the world --------------------------------------------------------------------------------------------------------

    /** The world spawns one only where a hang spot lies within this many blocks of the column it drew (my pick). */
    static final int SPAWN_SPOT = 3;

    @Override
    public SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, MobSpawnType spawnType, @Nullable SpawnGroupData data) {
        SpawnGroupData out = super.finalizeSpawn(level, difficulty, spawnType, data);
        setCoat(level.getRandom().nextInt(100) < MAHOGANY_IN_100 ? MAHOGANY : OLIVE);
        if (spawnType == MobSpawnType.NATURAL || spawnType == MobSpawnType.CHUNK_GENERATION) {
            Hang h = spawnSpot(level.getLevel(), blockPosition(), getScale());
            if (h != null) {                             // the world's own: set down on the spot by where it was drawn
                moveTo(h.at().x, h.at().y, h.at().z, h.yaw(), 0.0F);
                yBodyRot = yHeadRot = h.yaw();
            }
        }
        BlockPos w = waterNear(level, blockPosition(), REACH);
        setHome(w != null ? w : blockPosition());
        settle = true;                                   // (where it is looked at on its first tick)
        return out;
    }

    /**
     * Where the world may spawn one by itself (Minecraft's spawner draws one height in a column and keeps it): anywhere in
     * the water of a column whose top water is still and open above (nothing but a floating plant over it), all water from
     * there up to the top, with a hang spot within {@link #SPAWN_SPOT} blocks; {@link #finalizeSpawn} sets it down on it.
     */
    public static boolean canSpawn(EntityType<GiantWaterBugEntity> type, LevelAccessor level, MobSpawnType reason, BlockPos pos, RandomSource random) {
        if (!level.getFluidState(pos).is(FluidTags.WATER)) {
            return false;
        }
        BlockPos top = topWater(level, pos.getX(), pos.getZ());
        if (top == null || top.getY() < pos.getY()) {
            return false;
        }
        for (BlockPos.MutableBlockPos p = pos.mutable(); p.getY() < top.getY(); p.move(Direction.UP)) {
            if (!level.getFluidState(p.above()).is(FluidTags.WATER)) {
                return false;                            // a pocket under the bed, not this water
            }
        }
        Level world = level instanceof Level l ? l : level instanceof ServerLevelAccessor a ? a.getLevel() : null;
        return world != null && spawnSpot(world, top, 1.0) != null;
    }

    /** The best hang spot within {@link #SPAWN_SPOT} blocks of a column's top water (a better kind, then nearer), or null. */
    @Nullable
    static Hang spawnSpot(Level level, BlockPos at, double scale) {
        BlockPos top = topWater(level, at.getX(), at.getZ());
        if (top == null) {
            return null;
        }
        Vec3 middle = Vec3.atCenterOf(top);
        return hangsNear(level, top, SPAWN_SPOT, scale).stream()
                .min(Comparator.comparingDouble(h -> Math.hypot(h.at().x - middle.x, h.at().z - middle.z) + h.kind() * KIND_BLOCKS))
                .orElse(null);
    }

    /** One at a spot: Minecraft's spawner makes up to 4 at each spot it tries by default. A lone ambusher. */
    @Override
    public int getMaxSpawnClusterSize() {
        return 1;
    }

    /** Water in its box is no matter (it lives in it): only other mobs in the way stop a spawn. */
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
        tag.putInt("FullFor", Math.max(0, hungryAt - tickCount));
        tag.putInt("HungryFor", hungryFor);
        if (leftOn > Long.MIN_VALUE / 2) {
            tag.putLong("LeftOn", leftOn);
        }
        if (light != null && underLight != null) {
            tag.putLong("Light", light.asLong());
            tag.putDouble("UnderLightX", underLight.x);
            tag.putDouble("UnderLightY", underLight.y);
            tag.putDouble("UnderLightZ", underLight.z);
        }
        boolean feeding = phase == Phase.FEED && holding() != null;
        if (feeding) {                                   // (its catch is saved with it, as its rider)
            tag.putInt("FedFor", fedFor);
            tag.putBoolean("BigMeal", bigMeal);
            tag.putBoolean("PreyStill", preyWasStill);
            tag.putLong("CaughtAgo", Math.max(0L, level().getGameTime() - entityData.get(DATA_CAUGHT_AT)));
        }
        if ((phase == Phase.HANG || feeding) && hang != null) {
            tag.putDouble("HangX", hang.at.x);
            tag.putDouble("HangY", hang.at.y);
            tag.putDouble("HangZ", hang.at.z);
            tag.putFloat("HangYaw", hang.yaw);
            tag.putByte("HangKind", (byte) hang.kind);
        }
    }

    /** (A summon may name its coat, {@code {Coat:1b}} the mahogany.) */
    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.contains("Coat")) {
            setCoat(tag.getByte("Coat"));
        }
        hungryAt = tickCount + tag.getInt("FullFor");
        hungryFor = tag.getInt("HungryFor");
        if (tag.contains("LeftOn")) {
            leftOn = tag.getLong("LeftOn");
        }
        if (tag.contains("Light")) {
            light = BlockPos.of(tag.getLong("Light"));
            underLight = new Vec3(tag.getDouble("UnderLightX"), tag.getDouble("UnderLightY"), tag.getDouble("UnderLightZ"));
        }
        if (tag.contains("HangY")) {
            startHang(new Hang(new Vec3(tag.getDouble("HangX"), tag.getDouble("HangY"), tag.getDouble("HangZ")), tag.getFloat("HangYaw"),
                    tag.getByte("HangKind")));
            settle = false;
            if (tag.contains("FedFor")) {                // feeding: on with its meal (its catch comes back as its rider)
                fedFor = tag.getInt("FedFor");
                bigMeal = tag.getBoolean("BigMeal");
                preyWasStill = tag.getBoolean("PreyStill");
                entityData.set(DATA_CAUGHT_AT, level().getGameTime() - tag.getLong("CaughtAgo"));
                setPhase(Phase.FEED);
            }
        } else {
            settle = true;                               // (the world read on its first tick, not while it loads)
        }
    }

    @Override
    protected String aboutMore() {
        return ", " + (coat() == MAHOGANY ? "mahogany" : "olive") + ", " + phase + (hungry() ? ", hungry" : ", full for " + (hungryAt - tickCount))
                + (target == null ? "" : ", after " + target.getType().getDescriptionId() + " " + String.format("%.2f", middle(target).distanceTo(claws())))
                + (holding() == null ? "" : ", holding " + holding().getType().getDescriptionId() + " fed " + fedFor)
                + (hang == null ? "" : " at " + String.format("%.2f %.2f %.2f", hang.at.x, hang.at.y, hang.at.z) + " kind " + hang.kind)
                + (phase == Phase.PLAY_DEAD ? ", up in " + (deadUntil - tickCount) : "")
                + (downAt == null ? "" : ", coming down " + (downOnWater ? "on water" : "on land") + " at "
                        + String.format("%.2f %.2f %.2f", downAt.x, downAt.y, downAt.z))
                + (light == null ? "" : ", at the light " + light.toShortString())
                + ", hungry with no meal " + hungryFor
                + ", for " + phaseTicks;
    }

    @Override
    public void filmFacts(java.util.Map<String, Object> out) {
        super.filmFacts(out);
        out.put("phase", phase.name());
        out.put("hang_kind", hang == null ? -1 : hang.kind);
        out.put("hungry", hungry());
        out.put("holding", holding() != null);
    }

    // --- for tests -----------------------------------------------------------------------------------------------------------------

    public Phase phaseForTests() {
        return phase;
    }

    @Nullable
    public Hang hangForTests() {
        return hang;
    }

    /** Its hang's clock (ticks), so a test need not wait the 3 minutes before it moves on. */
    public void setPhaseTicksForTests(int ticks) {
        phaseTicks = ticks;
    }

    /** Full for this many ticks (0: hungry now). */
    public void setFullForTests(int ticks) {
        hungryAt = tickCount + ticks;
    }

    /** How long it has fed on its catch (ticks), set so a test need not wait the 40 s meal. */
    public void setFedForTests(int ticks) {
        fedFor = ticks;
    }

    public int fedForTests() {
        return fedFor;
    }

    @Nullable
    public LivingEntity targetForTests() {
        return target;
    }

    /** Hungry in the water with no meal this long (ticks), so a test need not wait a game day. */
    public void setHungryForTests(int ticks) {
        hungryFor = ticks;
    }

    /** It left its water this many nights ago. */
    public void setLeftNightsAgoForTests(int nights) {
        leftOn = night(level()) - nights;
    }

    /** The light it flew to (null: none). */
    @Nullable
    public BlockPos lightForTests() {
        return light;
    }

    /** Where its feet come down at the end of its flight (null: no flight). */
    @Nullable
    public Vec3 downAtForTests() {
        return downAt;
    }
}
