package com.antcolonies.savanna.animal;

import com.antcolonies.colony.LandReady;
import java.util.Comparator;
import java.util.List;

import javax.annotation.Nullable;

import com.antcolonies.entity.body.Duets;
import com.antcolonies.savanna.block.DryGrassBlock;
import com.antcolonies.savanna.block.EagleEggBlock;
import com.antcolonies.savanna.block.EagleNestBlock;
import com.antcolonies.savanna.block.EagleStickBlock;
import com.antcolonies.savanna.block.TallDryGrassBlock;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.DoublePlantBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * The martial eagle's mind (2026-11-29, {@code docs/plans/martial-eagle-game.md}; every number my pick, fun first,
 * inspired by the real eagle): what it does and why, one phase at a time; its flight ({@link EagleFlight}) says how it
 * gets there.
 * <ul>
 * <li><b>Its day:</b> it roosts on its perch from 18:30 to 6:30; by day it soars over its range in bouts, circling in
 * thermals, and glides home to sit between them. It climbs nose up on heavy beats, glides fast with its wings tucked
 * between thermals and home (Neon's flight set, 2026-11-29).</li>
 * <li><b>Why it does each thing</b> (the user, 2026-11-29: every clip for its real reason, never a dice roll): soaring,
 * it looks down for prey only while hungry and hunting, flaps twice when it has sunk under its height, wobbles in the bump
 * of rising air as it rides into a thermal; perched, it preens once each rest (at once after a meal), rouses its feathers
 * after a preen and before it leaves (not when it flees or goes after prey); it calls, once a bout at most, when a rival
 * comes into sight, over its own tree, and from its perch at dawn.</li>
 * <li><b>Its hunt:</b> once a day at most, on a grazing scrub hare out in the open within {@link #HUNT_REACH}, come at
 * from behind: a smooth stoop ending at the duet's fly-in point, then the duet {@code eagle_snatch}. One hunt in
 * {@link #MISS_ONE_IN} the hare hears it first and bolts, and the eagle strikes the empty ground and climbs away.</li>
 * <li><b>Its meal:</b> it mantles, then feeds on the kill under its spread wings, and leaves it eaten.</li>
 * <li><b>Shy:</b> perched, on the ground or on a kill, a player too near ({@link #tooNear}) or a hit sends it off.</li>
 * <li><b>Its nest</b> (2026-11-30, {@code docs/plans/eagle-nest.md}): the pair builds it stick by stick and lines it with
 * dead grass, one trip a load ({@link #wantedStep}), and tops it up before each egg; she sits on her egg.</li>
 * <li><b>Food for the chick</b> (2026-12-01, step 6): while a chick is in the nest he takes his first
 * {@link #CHICK_MEALS} hares of the day home in his talons, and she feeds the chick from them ({@link #feedChick}).</li>
 * </ul>
 */
final class EagleMind {
    /** Its range round its tree, and how high it soars over the ground (blocks; each thermal a little higher, up to SOAR_MORE). */
    static final double RANGE = 64.0, SOAR_HEIGHT = 24.0, SOAR_MORE = 12.0;
    /** Soaring and flapping speeds, and a planned flight's cruise home and in its stoop (blocks a tick). */
    static final double SOAR_SPEED = 0.25, FLAP_SPEED = 0.2, HOME_CRUISE = 0.32, STOOP_CRUISE = 0.55;
    /** A thermal's circle (blocks), and how long it rides one (ticks, and up to as many more). */
    static final double THERMAL_RADIUS = 11.0, THERMAL_MORE = 5.0;
    static final int THERMAL_TICKS = 600;
    /** By day: a soaring bout and a perched spell (ticks, and up to as many more). */
    static final int BOUT_TICKS = 1200, SPELL_TICKS = 800;
    /** The day: it roosts from 18:30 (12500) to 6:30 (500); hares are out from 17:00 (11000) to 7:00 (1000). */
    static final long ROOST_FROM = 12500L, ROOST_TO = 500L;
    /** It sees a grazing hare this far (blocks across the ground). */
    static final double HUNT_REACH = 40.0;
    /**
     * To stoop it comes round to a point this far behind the hare and this far over it (blocks), trying its stoop as it
     * goes; not down on it within this long, it gives that hare up, and leaves it be this long (ticks). My picks.
     */
    static final double RUN_IN = 18.0, RUN_UP = 10.0;
    static final int LINE_UP_TICKS = 300, LEAVE_BE = 2400;
    /**
     * The hare hears a stoop that starts more than this off its back (degrees): it bolts, and the strike misses. None is
     * begun from wider than the second. My picks: about two stoops in five catch (measured 2026-12-21).
     */
    static final double HEARD_OFF = 50.0, WIDEST_OFF = 65.0;
    /** A stoop that loses its hare lower than this over the ground is flown to its end, a miss; higher, it breaks off. */
    static final double TOO_LOW = 10.0;
    /** After a missed or broken-off hunt it waits this long before the next (ticks). */
    static final int HUNT_REST = 400;
    /** On a kill: it mantles this long, then feeds this long, then mantles a moment more and leaves (ticks). */
    static final int MANTLE_TICKS = 100, FEED_TICKS = 800, AFTER_TICKS = 40;
    /** A player nearer than this (blocks; crouching half) is too near: it leaves its perch or its kill, or hunts elsewhere. */
    static final double SHY = 10.0;
    /** A perch: the highest open top of its tree within this reach of its trunk, at least this high over the ground. */
    static final int PERCH_REACH = 12, PERCH_LOWEST = 5;
    /** An egg's eagle looks for a tree this far round. */
    static final int TREE_LOOK = 32;
    /** An eagle whose tree is gone, with none in reach, looks for one again this much later (ticks). */
    static final int TREE_LOOK_REST = 6000;
    /** The last settle of a landing: from this far off (blocks, at the landing's speed) over the clip's first 18 ticks. */
    static final double LAND_SPEED = 0.125, LAND_REACH = 9.0 * LAND_SPEED;
    static final int LAND_TICKS = 18;
    /** A takeoff's spring (ticks into its doing): the takeoff's clip tick 6, the kill's 7, each after the blend. */
    static final int SPRING = MartialEagleEntity.BLEND + 6, LIFT_SPRING = MartialEagleEntity.BLEND + 7;
    /** Its climbing beat's sound: the middle of the climb clip's downstroke (its tick 4 of 21). */
    static final int CLIMB_BEAT = 4;
    /**
     * Soaring in a thermal, a look down for prey or flaps at most every this many ticks and up to as many more (my pick:
     * 10 to 20 s, so it circles banked most of the time); each only for its reason (see {@link #glideReason}).
     */
    static final int GLIDE_LIFE = 200;
    /** Its reasons in a glide and on its perch (my picks): sunk this far under its soaring height it flaps (blocks). */
    static final double LOW = 2.0;
    /** Another eagle this near is a rival in sight; within this of its tree it is over its home (blocks). */
    static final double RIVAL_SIGHT = 48.0, OVER_HOME = 16.0;
    /** The bump of rising air as it rides into a thermal comes within this many ticks of its getting there. */
    static final int BUMP_TICKS = 40;

    enum Phase { START, PERCHED, TAKING_OFF, CLIMBING, SOARING, LINING_UP, STOOPING, STRIKING, DUET, ON_KILL, LIFTING_OFF,
        GOING_HOME, LANDING, GROUND, FETCHING, GATHERING }

    private final MartialEagleEntity e;
    private Phase phase = Phase.START;
    private int phaseSince;
    /** Soaring: its thermal's middle, circle, way round and height over the ground; until when it rides it, and the bout. */
    @Nullable
    private Vec3 thermal;
    private double radius = THERMAL_RADIUS, height = SOAR_HEIGHT;
    private int way = 1, thermalUntil, boutUntil, spellUntil, glideLifeAt;
    /** How fast it is turning, eased (degrees a tick): soaring, it banks into its turns. */
    private double turning;
    private float lastYaw;
    /** The hunt: its hare, the duet and its stage, whether the hare hears it first, and the next hunt's earliest tick. */
    @Nullable
    private ScrubHareEntity quarry;
    @Nullable
    private Duets.Duet duet;
    @Nullable
    private Duets.Stage stage;
    private boolean missed, warned;
    private int huntRest, replanAt, lineUpUntil;
    /** The hare it could not get behind, left be till this tick. */
    private int leftHare = -1, leftUntil;
    /** Its tries in a row to plan a glide down to its load with none clear, and the loads left out for a day (review R20-84). */
    private int noGlide;
    private final GivenUp leftLoads = new GivenUp();
    /** So many tries (10 ticks each: 30 s), and a day. */
    private static final int NO_GLIDE_MOST = 60, LOAD_LEFT_FOR = 24000;
    /** Where a takeoff goes (level, or null: ahead), and whether a hunt waits for it in the air. */
    @Nullable
    private Vec3 away;
    private boolean huntAfter;
    /** A landing: where it settles, from where, and its way in. */
    @Nullable
    private Vec3 landAt, landFrom;
    private Vec3 landWay = Vec3.ZERO;
    /**
     * What the landing under way was planned onto (null: the ground), and whether it is down to a load. Kept from the plan
     * (review R13-8, 2026-12-21: asked again at the touchdown, the answer could have changed on the way, and the eagle
     * jumped from its crown perch into its nest or back).
     */
    @Nullable
    private BlockPos landOn;
    private boolean forLoad;
    /** On a kill: until when it feeds. */
    private int feedUntil;
    private int nextPerchLook, nextTreeLook, planAt;
    /**
     * Its reasons for what it does in a glide and on its perch: the bump of riding into a thermal (till when), whether it
     * was on its way to one, a call it owes (a rival newly in sight, its tree come over, the dawn) and the next time it may
     * call, whether a rival is in sight and it is over its tree, whether it roosted, whether it has just eaten, and when it
     * preens on this perch.
     */
    private int bumpUntil, callRest, preenAt;
    private boolean wasBetween, callDue, rivalNear, overHome, wasRoosting, justAte;

    EagleMind(MartialEagleEntity e) {
        this.e = e;
    }

    Phase phase() {
        return phase;
    }

    String about() {
        return "phase " + phase + " for " + (e.tickCount - phaseSince) + (quarry != null ? ", quarry " + quarry.getId() : "")
                + (thermal != null ? String.format(", thermal %.1f %.1f r %.1f h %.1f", thermal.x, thermal.z, radius, height) : "");
    }

    private void to(Phase next) {
        if (e.getTags().contains("diary")) {             // (a test's or a film's eagle: its phases in the log)
            com.antcolonies.savanna.SavannaMod.LOGGER.info("[eagle] t{} {} -> {}: {}", e.tickCount, phase, next, e.about());
        }
        phase = next;
        phaseSince = e.tickCount;
    }

    private int inPhase() {
        return e.tickCount - phaseSince;
    }

    // --- each tick ------------------------------------------------------------------------------------------------------

    void tick(Duets.Step played) {
        if (e.led || !e.isAlive()) {
            return;
        }
        if (phase == Phase.START) {
            start();
        }
        trackTurn();
        switch (phase) {
            case PERCHED -> perched();
            case TAKING_OFF, LIFTING_OFF -> takingOff();
            case CLIMBING -> climbing();
            case SOARING -> soaring();
            case LINING_UP -> liningUp();
            case STOOPING -> stooping();
            case STRIKING -> striking();
            case DUET -> inDuet(played);
            case ON_KILL -> onKill();
            case GOING_HOME, FETCHING -> goingHome();
            case GATHERING -> gathering();
            case LANDING -> landing();
            case GROUND -> onGround();
            default -> {
            }
        }
    }

    /** Its first tick (new, or loaded): on its perch if it stands there, on the ground if it stands on it, else flying. */
    private void start() {
        if (e.leaving && e.tickCount < 5) {
            takeOff(null);                                  // a fledgling: off its nest at once, for good
            return;
        }
        BlockPos on = sitOn();
        // (on its nest: anywhere on it, a fledgling where its chick stood, set beside its middle)
        double onIt = on != null && on.equals(e.nest) ? 1.5 : 0.3;
        if (on != null && e.position().distanceTo(standOn(on)) < onIt && perchStands(e.level(), on)) {
            e.flight.placeAt(standOn(on), e.getYRot());
            if (e.carriesHare()) {
                e.setNoGravity(true);
                takeOff(null);                              // (saved as he landed with it: out and in again, to drop it)
            } else {
                perch(on);
            }
        } else if (onFoot()) {
            ground();
        } else {
            e.setNoGravity(true);
            boutUntil = e.tickCount + BOUT_TICKS;
            climb();
        }
    }

    /**
     * Whether it is down on the ground (its own weight on, a floor under it). Not Minecraft's {@code onGround}: an eagle a
     * duet sets on its place reads as in the air (review R13-9: hit in its catch, it rose off the hare with no takeoff).
     */
    private boolean onFoot() {
        return !e.isNoGravity() && com.antcolonies.entity.body.Placement.onFloor(e);
    }

    // --- perched ---------------------------------------------------------------------------------------------------------

    /**
     * Onto its perch: it preens once in each rest there (its feathers' upkeep), straight away after a meal (cleaning up
     * after eating), else some time in the rest.
     */
    private void perch(BlockPos on) {
        e.setNoGravity(true);
        e.flight.stop();
        e.setDoing(MartialEagleEntity.PERCH);
        perchedOn = on;
        makingRoom = false;
        spellUntil = e.tickCount + MartialEagleEntity.BLEND + SPELL_TICKS + e.getRandom().nextInt(SPELL_TICKS);
        // (on her nest to add the down: she preens soon, the down coming off her breast as she does)
        preenAt = e.tickCount + MartialEagleEntity.BLEND + (justAte || downDue() ? 20 : 100 + e.getRandom().nextInt(SPELL_TICKS));
        justAte = false;
        to(Phase.PERCHED);
    }

    /** What it stands on while perched (its perch or its nest: where it landed), whatever it would land on now. */
    @Nullable
    private BlockPos perchedOn;

    private void perched() {
        BlockPos p = perchedOn;
        if (p == null || !stands(p)) {
            if (p != null && p.equals(e.nest)) {
                if (!rebuildable() && laneLand(e.level(), e.nest)) {
                    e.nest = null;                          // its nest is gone and cannot be built again there
                }
            } else {
                e.perch = null;                             // its branch is gone
            }
            takeOff(null);
            return;
        }
        boolean atNest = p.equals(e.nest);
        byte d = e.doing();
        if (!p.equals(sitOn()) && !MartialEagleEntity.placingDoing(d) && d != MartialEagleEntity.STAND_UP) {
            takeOff(null);                                  // needed elsewhere (her nest, to lay or for her egg), or done here
            return;
        }
        e.flight.placeAt(atNest ? nestStand(p) : standOn(p), e.getYRot());
        if (atNest && inPhase() > LAY_AFTER && !MartialEagleEntity.placingDoing(d) && wantsToLay()
                && e.level() instanceof net.minecraft.server.level.ServerLevel server
                && com.antcolonies.savanna.block.EagleEggBlock.lay(server, p, e.getType())) {
            e.life().bred();                                // her one egg laid; the pair's wait till the next starts
            e.relined = false;                              // (before the next: a fresh lining, and his top-up)
            MartialEagleEntity mate = e.mateNow();
            if (mate != null) {
                mate.life().bred();
                mate.toppedUp = false;
            }
            nestCheckAt = 0;
        }
        if (d == MartialEagleEntity.PERCH_CALL && e.clipTick() == 7) {
            e.call();
        }
        if (d == MartialEagleEntity.STAND_UP) {
            if (!e.doingDone()) {
                return;                                     // getting up off her egg plays out
            }
            if (standFor != null) {
                Vec3 way = standFor;                        // up to go: after prey (its hunt set) or away from a player
                standFor = null;
                takeOff(way);
                return;
            }
            e.setDoing(MartialEagleEntity.PERCH);
            d = MartialEagleEntity.PERCH;
        }
        boolean sitting = MartialEagleEntity.sittingDoing(d);
        Player near = nearestTooNear(e.position());
        if (near != null) {
            leavePerch(e.position().subtract(near.position()), sitting);
            return;
        }
        if (atNest && delivered) {
            if (e.tickCount < stayUntil) {
                return;                                     // a moment on the nest after his drop (the chick begs at him)
            }
            delivered = false;
            takeOff(null);                                  // off again, out the way he came
            return;
        }
        if (atNest && makeRoom(d)) {
            return;
        }
        if (atNest && feedChick(d)) {
            return;
        }
        boolean roost = roosting();
        noticeCalls(false);
        if (wasRoosting && !roost) {
            callDue = true;                                 // awake at dawn: its call from its tree
        }
        wasRoosting = roost;
        if (!roost && (e.tickCount + e.getId()) % 10 == 0 && canHunt()) {
            ScrubHareEntity h = findQuarry();
            if (h != null) {
                quarry = h;
                com.antcolonies.savanna.watch.WildTally.note(e, "hunt begun");
                huntAfter = true;
                leavePerch(h.position().subtract(e.position()), sitting);   // (after prey, no rouse first)
                return;
            }
        }
        boolean brood = atNest && broods();
        if (sitting && !brood) {
            stand(null);                                    // her egg has pipped (she watches it hatch) or is gone
            return;
        }
        if (brood) {
            sitOnEgg(d);
            return;
        }
        if (atNest && (e.load() != MartialEagleEntity.LOAD_NONE || MartialEagleEntity.placingDoing(d))) {
            placeLoad(d);                                   // home with a load: worked into the nest
            return;
        }
        if (atNest && d == MartialEagleEntity.PERCH_PREEN && e.doingDone() && downDue()) {
            addDown();                                      // the down off her breast, preened into the lining
        }
        if (!roost && buildDue() && !(MartialEagleEntity.oneShot(d) && !e.doingDone())) {
            Vec3 at = searchForLoad();
            if (at != null) {
                takeOff(at.subtract(e.position()));          // off for its load (no rouse: it has somewhere to be)
                return;
            }
        }
        if (!roost && e.tickCount >= spellUntil && atNest && keepsNest()) {
            spellUntil = e.tickCount + SPELL_TICKS;          // she stays by her egg or chick (off only to hunt, or flushed)
        }
        if (!roost && e.tickCount >= spellUntil) {
            // its rest is over: it rouses its feathers, then goes (a raptor's shake before it flies)
            if (d != MartialEagleEntity.PERCH_ROUSE) {
                e.setDoing(MartialEagleEntity.PERCH_ROUSE);
                return;
            }
            if (!e.doingDone()) {
                return;
            }
            boutUntil = e.tickCount + BOUT_TICKS + e.getRandom().nextInt(BOUT_TICKS);
            takeOff(null);
            return;
        }
        if (MartialEagleEntity.oneShot(d) && !e.doingDone()) {
            return;                                         // a preen, a rouse or a call plays out
        }
        byte why = roost ? -1 : perchReason(d);
        e.setDoing(why >= 0 ? why : watching() ? MartialEagleEntity.PERCH_ALERT : MartialEagleEntity.PERCH);
    }

    /**
     * What it does on its perch, and why (or -1: it sits, watching what holds its eye): its call when one is owed (a rival
     * in sight, the dawn), its feathers shaken into place after a preen, its preen when its rest's preen is due.
     */
    private byte perchReason(byte d) {
        if (takeCall()) {
            return MartialEagleEntity.PERCH_CALL;
        }
        if (d == MartialEagleEntity.PERCH_PREEN) {
            return MartialEagleEntity.PERCH_ROUSE;
        }
        if (e.tickCount >= preenAt) {
            preenAt = Integer.MAX_VALUE;
            return MartialEagleEntity.PERCH_PREEN;
        }
        return -1;
    }

    // --- sitting on her egg (2026-11-30 evening, docs/plans/eagle-nest.md; Neon's clips) ------------------------------

    /** She turns her egg every this many ticks and up to as many more (my pick: 1 to 3 minutes; real birds about hourly). */
    static final int TURN_EVERY = 1200;
    /** When she next turns her egg. */
    private int turnAt;
    /** What she stood up off her egg to do: the way she takes off (a hunt or a flight from a player), or null: to stand. */
    @Nullable
    private Vec3 standFor;

    /** Whether she broods now: a female on her nest with her egg in it, not yet pipping (she gets up to watch it hatch). */
    private boolean broods() {
        if (e.life().isMale() || e.nest == null) {
            return false;
        }
        BlockState over = e.level().getBlockState(e.nest.above());
        return over.getBlock() instanceof com.antcolonies.savanna.block.EagleEggBlock
                && over.getValue(com.antcolonies.savanna.block.EagleEggBlock.LOOK) != com.antcolonies.savanna.block.EagleEggBlock.Look.PIPPING
                && over.getValue(com.antcolonies.savanna.block.EagleEggBlock.LOOK) != com.antcolonies.savanna.block.EagleEggBlock.Look.HATCHED;
    }

    /**
     * On her egg: she sits down on it once a call, a preen or a rouse she was in has played out (and her perched clip has
     * blended in after a landing), broods, turns it when a turn is due, and broods again. Night and day alike: she roosts
     * on it.
     */
    private void sitOnEgg(byte d) {
        if (MartialEagleEntity.sittingDoing(d)) {
            if (d == MartialEagleEntity.INCUBATE) {
                if (e.tickCount >= turnAt) {
                    e.setDoing(MartialEagleEntity.EGG_TURN);
                }
            } else if (e.doingDone()) {
                startBrooding();                            // sat down, or turned it: brooding again
            }
            return;
        }
        if (MartialEagleEntity.oneShot(d) && !e.doingDone() || e.doingFor() < MartialEagleEntity.BLEND) {
            return;
        }
        e.setDoing(MartialEagleEntity.SIT_DOWN);
    }

    private void startBrooding() {
        e.setDoing(MartialEagleEntity.INCUBATE);
        turnAt = e.tickCount + MartialEagleEntity.BLEND + TURN_EVERY + e.getRandom().nextInt(TURN_EVERY * 2);
    }

    /** Her next egg turn now (tests). */
    void turnEggNow() {
        turnAt = e.tickCount;
    }

    /** Off its perch toward {@code way}: at once, or, sitting on her egg, once she has stood up off it. */
    private void leavePerch(Vec3 way, boolean sitting) {
        if (sitting) {
            stand(way);
        } else {
            takeOff(way);
        }
    }

    /** Up off her egg ({@code then}: the way she takes off after, or null to stand by it). */
    private void stand(@Nullable Vec3 then) {
        standFor = then;
        e.setDoing(MartialEagleEntity.STAND_UP);
    }

    /**
     * Where she stands on her nest: beside its middle on her way in (the egg's and the chick's place left free), on the
     * egg at its middle while she sits; sitting down she shuffles over onto it through her clip, standing up back off it.
     */
    private Vec3 nestStand(BlockPos nest) {
        Vec3 beside = standOn(nest), on = spot(e.level(), nest);
        byte d = e.doing();
        double f;
        if (d == MartialEagleEntity.SIT_DOWN || d == MartialEagleEntity.STAND_UP) {
            f = Mth.clamp(e.doingFor() / (double) MartialEagleEntity.doingTicks(d), 0.0, 1.0);
            f = f * f * (3.0 - 2.0 * f);
            if (d == MartialEagleEntity.STAND_UP) {
                f = 1.0 - f;
            }
        } else {
            f = MartialEagleEntity.sittingDoing(d) ? 1.0 : 0.0;
        }
        return beside.add(on.subtract(beside).scale(f));
    }

    // --- building its nest (2026-11-30 night, docs/plans/eagle-nest.md step 5; Neon's clips; my picks) -----------------

    /** The clip ticks its load is taken and let go: the stick's grab, the tuft's pluck, each one's placing (Neon's card). */
    static final int GRAB_TICK = 20, PLUCK_TICK = 26, PLACE_STICK_TICK = 38, PLACE_GRASS_TICK = 24;
    /** Bowed to take its load, its beak is this far ahead of its feet (blocks, at size 1: the clips' 15.3 px at half size). */
    static final double BEAK_REACH = 0.48;
    /** Columns looked over a tick for a load, nearest its nest first, out to its range (about 8 ticks for all of it). */
    static final int LOOK_COLUMNS = 2048;
    /** No load in reach: it looks again this much later (ticks). */
    static final int NO_LOAD_REST = 1200;
    /** Home with a load while its mate stands on the nest, it circles this long at most, then lets the load fall (ticks). */
    static final int WAIT_MOST = 600;
    /** Its wing beat on the carry clips' downstroke (clip tick). */
    static final int CARRY_BEAT = 4;
    /** The step of its nest it fetches a load for (0 none, -1 her lining before an egg), and where its load lies. */
    private int claim;
    @Nullable
    private BlockPos loadAt;
    /** Its look round its nest for a load: the ring of columns it is on (-1: not looking), how far round it, and for what. */
    private int lookRing = -1, lookAt, lookFor;
    /** Its next look after finding none; its wanted step and her down, looked at once a second; how long it has waited. */
    private int buildRest, wantedAt, wanted, waitSince = -1;
    private boolean down;

    /** The claim it was saved with, its load still in its beak (review R13-22: without it her lining went in as a step). */
    void claim(int step) {
        claim = step;
    }

    int claim() {
        return claim;
    }

    /**
     * The step of its nest it would fetch a load for now (0 none; -1 her lining), by day only: a nest under 28 is built by
     * both, each the next step its mate is not fetching (the down, step 27, is hers without a trip: {@link #downDue}); a
     * lined nest, empty, gets her fresh dead grass once her wait is over and his next step till 32, once each before every
     * egg (a nest grows deeper over the years); a nest broken off its fork is built again from step 1 if its place is free.
     */
    private int wantedStep() {
        refreshBuild();
        return wanted;
    }

    /** Whether she should add the down now (her nest at step 26: she preens it in on the nest, no trip). */
    private boolean downDue() {
        refreshBuild();
        return down;
    }

    private void refreshBuild() {
        if (e.tickCount < wantedAt) {
            return;
        }
        wantedAt = e.tickCount + 20;
        down = false;
        wanted = 0;
        Level level = e.level();
        if (e.young() || e.leaving || e.nest == null || !LandReady.at(level, e.nest)) {
            return;
        }
        BlockState s = level.getBlockState(e.nest);
        MartialEagleEntity mate = e.mateNow();
        int mateClaim = mate != null ? mate.mind.claim : 0;
        if (!(s.getBlock() instanceof EagleNestBlock)) {
            if (!rebuildable()) {
                if (laneLand(level, e.nest)) {
                    e.nest = null;                          // its place is taken or grown over: the pair lives on with no nest
                }
            } else if (!roosting() && mateClaim != 1) {
                wanted = 1;
            }
            return;
        }
        int b = s.getValue(EagleNestBlock.BUILD);
        if (b < EagleNestBlock.LINED) {
            if (EagleNestBlock.load(b + 1) == 'w') {
                down = !e.life().isMale();
                return;
            }
            int step = mateClaim == b + 1 ? b + 2 : b + 1;
            if (!roosting() && step <= EagleNestBlock.LINED && EagleNestBlock.load(step) != 'w') {
                wanted = step;
            }
            return;
        }
        if (roosting() || !emptyNest()) {
            return;
        }
        if (!e.life().isMale()) {
            wanted = !e.relined && mate != null && e.life().readyToBreed() && mateClaim != -1 ? -1 : 0;
        } else if (!e.toppedUp && b < EagleNestBlock.OLD && mateClaim != b + 1 && (mate == null || !mate.mind.keepsNest())) {
            wanted = b + 1;
        }
    }

    /** Its nest holds nothing but old shells: no egg, no chick, no young eagle still at home. */
    private boolean emptyNest() {
        BlockState over = e.level().getBlockState(e.nest.above());
        boolean shells = over.getBlock() instanceof EagleEggBlock && over.getValue(EagleEggBlock.LOOK) == EagleEggBlock.Look.HATCHED;
        return (over.isAir() || shells) && !chickIn() && !youngHome();
    }

    /** Whether it would go for a load now: none in its beak, no trip on, rested from finding none, a step wanted. */
    private boolean buildDue() {
        return e.load() == MartialEagleEntity.LOAD_NONE && claim == 0 && e.tickCount >= buildRest && wantedStep() != 0;
    }

    /**
     * A nest's place still free to build in again (its nest broken off): an open cell on its tree's wood, open over it,
     * and its way in from the side still clear.
     */
    private boolean rebuildable() {
        Level level = e.level();
        BlockPos n = e.nest;
        if (n == null || !LandReady.at(level, n)) {
            return false;
        }
        BlockState here = level.getBlockState(n);
        return (here.isAir() || here.canBeReplaced() && here.getFluidState().isEmpty())
                && com.antcolonies.savanna.worldgen.EagleNests.wood(level.getBlockState(n.below()))
                && level.getBlockState(n.above()).getCollisionShape(level, n.above()).isEmpty()
                && level.getBlockState(n.above(2)).getCollisionShape(level, n.above(2)).isEmpty()
                && lane(level, n) != null;
    }

    /** Whether what it stands on still stands (its nest's empty place too, while it brings the first stick back to it). */
    private boolean stands(BlockPos p) {
        return perchStands(e.level(), p) || p.equals(e.nest) && e.load() != MartialEagleEntity.LOAD_NONE && rebuildable();
    }

    /** Whether the load of its trip is dry grass (else a stick). */
    private boolean grassTrip() {
        return claim < 0 || claim > 0 && EagleNestBlock.grassStep(claim);
    }

    /** A load at {@code at}: a ground stick, or a dry tuft (short, or a tall one's lower half). */
    private static boolean isLoad(Level level, BlockPos at, boolean grass) {
        BlockState s = level.getBlockState(at);
        if (!grass) {
            return s.getBlock() instanceof EagleStickBlock;
        }
        boolean tuft = s.getBlock() instanceof DryGrassBlock || s.getBlock() instanceof TallDryGrassBlock
                && s.getValue(DoublePlantBlock.HALF) == DoubleBlockHalf.LOWER;
        return tuft && s.getValue(DryGrassBlock.GROWTH) == DryGrassBlock.Growth.DRY;
    }

    /**
     * One tick of its look for the load of the step it would fetch, column by column round its nest, nearest first, out to
     * its range: the top of each column (open to the sky, so it can drop down to it) a ground stick or a dry tuft, not its
     * mate's, no player near it. Where it lies once found (its claim made), else null.
     */
    @Nullable
    private Vec3 searchForLoad() {
        int step = wantedStep();
        if (step == 0) {
            lookRing = -1;
            return null;
        }
        boolean grass = step < 0 || EagleNestBlock.grassStep(step);
        if (lookRing < 0 || lookFor != step) {
            lookRing = 0;
            lookAt = 0;
            lookFor = step;
        }
        Level level = e.level();
        BlockPos n = e.nest;
        int reach = (int) e.range;
        MartialEagleEntity mate = e.mateNow();
        BlockPos taken = mate != null ? mate.mind.loadAt : null;
        for (int done = 0; done < LOOK_COLUMNS; done++) {
            if (lookRing > reach) {
                lookRing = -1;
                buildRest = e.tickCount + NO_LOAD_REST;     // none in reach: it looks again later
                return null;
            }
            int r = lookRing, i = lookAt, dx, dz;
            if (r == 0) {
                dx = 0;
                dz = 0;
            } else {
                int side = i / (2 * r), off = i % (2 * r);
                switch (side) {
                    case 0 -> { dx = -r + off; dz = -r; }
                    case 1 -> { dx = r; dz = -r + off; }
                    case 2 -> { dx = r - off; dz = r; }
                    default -> { dx = -r; dz = r - off; }
                }
            }
            if (++lookAt >= (r == 0 ? 1 : 8 * r)) {
                lookAt = 0;
                lookRing++;
            }
            int x = n.getX() + dx, z = n.getZ() + dz;
            if (dx * dx + dz * dz > reach * reach || !LandReady.at(level, new BlockPos(x, n.getY(), z))) {
                continue;
            }
            BlockPos top = new BlockPos(x, level.getHeight(Heightmap.Types.WORLD_SURFACE, x, z) - 1, z);
            BlockPos at = isLoad(level, top, grass) ? top : grass && isLoad(level, top.below(), true) ? top.below() : null;
            if (at != null && !at.equals(taken) && !leftLoads.near(at, e.tickCount) && nearestTooNear(Vec3.atCenterOf(at)) == null) {
                lookRing = -1;
                if (step > 0 && mate != null && mate.mind.claim == step) {
                    wantedAt = 0;                           // (its mate claimed this step since it was worked out)
                    return null;
                }
                claim = step;
                loadAt = at;
                return Vec3.atBottomCenterOf(at);
            }
        }
        return null;
    }

    /** Its trip over (its load placed, or let go, or gone). */
    private void endTrip() {
        claim = 0;
        loadAt = null;
        lookRing = -1;
    }

    /** Off to its load: a planned flight down to it ({@link #goingHome} flies both). */
    private void fetch() {
        huntAfter = false;                                  // (a hunt it took off for is over: it has a load to bring)
        quarry = null;
        to(Phase.FETCHING);
        planAt = e.tickCount;
        noGlide = 0;
        nestLeg = 0;
        bank(MartialEagleEntity.GLIDE_FAST);
    }

    /**
     * Where it lands to take its load, its beak's reach off it: beside a stick's middle, square onto its long side, on its
     * own side of it (filmed 2026-11-30 night: walked up its length, its toes stood on the stick's end, a stick being 0.88
     * blocks long; a real eagle takes a stick by its middle, across its bill, as it already lies), so the stick comes up
     * lying the way it is carried; short of a grass tuft's middle on the way it comes in (it bows into the blades).
     */
    private Vec3 standBy(BlockPos at) {
        Vec3 c = Vec3.atBottomCenterOf(at);
        double reach = BEAK_REACH * e.getScale();
        BlockState s = e.level().getBlockState(at);
        if (s.getBlock() instanceof EagleStickBlock) {
            Direction across = s.getValue(EagleStickBlock.FACING);   // (a stick lies along its facing's side: north's lies east-west)
            double side = (e.getX() - c.x) * across.getStepX() + (e.getZ() - c.z) * across.getStepZ() >= 0.0 ? 1.0 : -1.0;
            return new Vec3(c.x + across.getStepX() * reach * side, at.getY(), c.z + across.getStepZ() * reach * side);
        }
        Vec3 flat = new Vec3(c.x - e.getX(), 0.0, c.z - e.getZ());
        Vec3 dir = flat.lengthSqr() > 1.0E-4 ? flat.normalize() : e.flight.forward();
        return new Vec3(c.x - dir.x * reach, at.getY(), c.z - dir.z * reach);
    }

    /** Landed by its load: it bows to it and takes it (the gather clip). */
    private void gather() {
        e.setNoGravity(false);
        e.flight.stop();
        Vec3 c = Vec3.atBottomCenterOf(loadAt);
        float yaw = EagleFlight.yawOf(c.x - e.getX(), c.z - e.getZ());
        e.setYRot(yaw);
        e.yBodyRot = yaw;
        e.yHeadRot = yaw;
        e.setDoing(grassTrip() ? MartialEagleEntity.GRASS_GATHER : MartialEagleEntity.STICK_GATHER);
        to(Phase.GATHERING);
    }

    private void gathering() {
        Player near = nearestTooNear(e.position());
        if (near != null) {
            if (e.load() == MartialEagleEntity.LOAD_NONE) {
                endTrip();
            }
            takeOff(e.position().subtract(near.position()));
            return;
        }
        boolean grass = grassTrip();
        if (e.load() == MartialEagleEntity.LOAD_NONE && e.clipTick() == (grass ? PLUCK_TICK : GRAB_TICK)) {
            take(grass);
        }
        if (!e.doingDone()) {
            return;
        }
        if (e.load() == MartialEagleEntity.LOAD_NONE) {
            endTrip();                                      // it was gone (eaten, taken): it looks again from the air
        }
        BlockPos h = e.nest != null ? e.nest : home();
        takeOff(new Vec3(h.getX() + 0.5 - e.getX(), 0.0, h.getZ() + 0.5 - e.getZ()));
    }

    /** The grab: the stick off the ground into its beak, or the tuft plucked (cut back to green: it dries again by itself). */
    private void take(boolean grass) {
        Level level = e.level();
        if (loadAt == null || !isLoad(level, loadAt, grass)) {
            return;
        }
        BlockState s = level.getBlockState(loadAt);
        if (grass) {
            level.setBlock(loadAt, s.setValue(DryGrassBlock.GROWTH, DryGrassBlock.Growth.GREEN), Block.UPDATE_ALL);
            BlockState top = level.getBlockState(loadAt.above());
            if (s.getBlock() instanceof TallDryGrassBlock && top.is(s.getBlock())) {
                level.setBlock(loadAt.above(), top.setValue(DryGrassBlock.GROWTH, DryGrassBlock.Growth.GREEN), Block.UPDATE_ALL);
            }
            level.playSound(null, loadAt, SoundEvents.GRASS_BREAK, SoundSource.NEUTRAL, 0.7F, 1.1F);
            e.setLoad(MartialEagleEntity.LOAD_GRASS);
        } else {
            e.setLoad(switch (s.getValue(EagleStickBlock.VARIANT)) {
                case FORK -> MartialEagleEntity.LOAD_FORK;
                case THORN -> MartialEagleEntity.LOAD_THORN;
                case GREEN -> MartialEagleEntity.LOAD_GREEN;
                case SCATTER -> MartialEagleEntity.LOAD_SCATTER;
            });
            level.removeBlock(loadAt, false);
            level.playSound(null, loadAt, SoundEvents.WOOD_HIT, SoundSource.NEUTRAL, 0.6F, 1.2F);
        }
    }

    /** The carry clip for what it carries. */
    private byte carryDoing() {
        if (e.carriesHare()) {
            // a hare in its talons: heavy beats while it climbs with it, a glide when level or coming down (each held a blend)
            byte d = e.doing();
            boolean now = d == MartialEagleEntity.CARRY_FLAP || d == MartialEagleEntity.GLIDE_CARRY;
            if (now && e.doingFor() < 2 * MartialEagleEntity.BLEND) {
                return d;
            }
            double up = e.flight.velocity().y;
            return up > RISING || d == MartialEagleEntity.CARRY_FLAP && up > RISING / 2 ? MartialEagleEntity.CARRY_FLAP
                    : MartialEagleEntity.GLIDE_CARRY;
        }
        return e.carriesGrass() ? MartialEagleEntity.CARRY_GRASS : MartialEagleEntity.CARRY_STICK;
    }

    /** On its nest with its load: it works it in (the place clip), the nest built a step at the clip's place tick. */
    private void placeLoad(byte d) {
        if (!MartialEagleEntity.placingDoing(d)) {
            if (MartialEagleEntity.oneShot(d) && !e.doingDone() || e.doingFor() < MartialEagleEntity.BLEND) {
                return;                                     // its landing blends in first
            }
            e.setDoing(e.carriesGrass() ? MartialEagleEntity.PLACE_GRASS : MartialEagleEntity.PLACE_STICK);
            return;
        }
        int at = d == MartialEagleEntity.PLACE_GRASS ? PLACE_GRASS_TICK : PLACE_STICK_TICK;
        if (e.load() != MartialEagleEntity.LOAD_NONE && e.clipTick() == at) {
            addLoad();
        }
        if (e.doingDone()) {
            e.setDoing(MartialEagleEntity.PERCH);           // (done here: it goes about its day, or for the next load)
        }
    }

    /**
     * Its load let go into the nest: the nest's next step, if its load is what that step takes (its mate may have got there
     * first: then it falls, lost); her lining adds nothing new to see; the first stick of a nest built again puts the nest
     * back in its place.
     */
    private void addLoad() {
        Level level = e.level();
        BlockPos n = e.nest;
        boolean grass = e.carriesGrass();
        int was = claim;
        e.setLoad(MartialEagleEntity.LOAD_NONE);
        endTrip();
        if (n == null) {
            return;
        }
        level.playSound(null, n, grass ? SoundEvents.GRASS_PLACE : SoundEvents.WOOD_PLACE, SoundSource.NEUTRAL, 0.6F, 1.0F);
        if (was < 0) {
            e.relined = true;                               // her fresh lining in: she is ready to lay
            return;
        }
        BlockState s = level.getBlockState(n);
        boolean there = s.getBlock() instanceof EagleNestBlock;
        int next = there ? s.getValue(EagleNestBlock.BUILD) + 1 : 1;
        if (next > EagleNestBlock.FULL || EagleNestBlock.load(next) == 'w' || EagleNestBlock.grassStep(next) != grass
                || !there && !rebuildable()) {
            return;
        }
        BlockState now = there ? s.setValue(EagleNestBlock.BUILD, next)
                : com.antcolonies.savanna.registry.SavannaBlocks.EAGLE_EYRIE.get().defaultBlockState().setValue(EagleNestBlock.BUILD, 1);
        level.setBlock(n, now, Block.UPDATE_ALL);
        if (e.life().isMale() && next > EagleNestBlock.LINED) {
            e.toppedUp = true;                              // his top-up before this egg brought
        }
    }

    /** The down (step 27): her breast feathers, preened off into the lining. */
    private void addDown() {
        Level level = e.level();
        BlockState s = level.getBlockState(e.nest);
        if (s.getBlock() instanceof EagleNestBlock && EagleNestBlock.load(s.getValue(EagleNestBlock.BUILD) + 1) == 'w') {
            level.setBlock(e.nest, s.setValue(EagleNestBlock.BUILD, s.getValue(EagleNestBlock.BUILD) + 1), Block.UPDATE_ALL);
            level.playSound(null, e.nest, SoundEvents.WOOL_PLACE, SoundSource.NEUTRAL, 0.5F, 1.2F);
            wantedAt = 0;
        }
    }

    /** Its mate stands on their nest now (perched there). */
    private boolean mateOnNest() {
        MartialEagleEntity mate = e.mateNow();
        return mate != null && mate.mind.phase == Phase.PERCHED && e.nest != null && e.nest.equals(mate.mind.perchedOn);
    }

    /**
     * Notices a reason to call (its territory's, every second): another eagle newly within {@link #RIVAL_SIGHT}, or, soaring,
     * coming over its own tree; the call is owed till it can give it.
     */
    private void noticeCalls(boolean soaring) {
        if ((e.tickCount + e.getId()) % 20 != 0) {
            return;
        }
        boolean rival = !e.level().getEntitiesOfClass(MartialEagleEntity.class, e.getBoundingBox().inflate(RIVAL_SIGHT),
                o -> o != e && o.isAlive() && o.distanceTo(e) < RIVAL_SIGHT && !o.getUUID().equals(e.mate)
                        && (e.nest == null || !e.nest.equals(o.nest))).isEmpty();   // (its mate and its young are no rivals)
        BlockPos h = home();
        boolean over = soaring && Math.hypot(e.getX() - h.getX() - 0.5, e.getZ() - h.getZ() - 0.5) < OVER_HOME;
        if (rival && !rivalNear || over && !overHome) {
            callDue = true;
        }
        rivalNear = rival;
        overHome = over;
    }

    /** Whether it calls now: a call is owed and it has not called this bout (one a bout at most: it is a quiet eagle). */
    private boolean takeCall() {
        if (!callDue) {
            return false;
        }
        callDue = false;
        if (e.tickCount < callRest) {
            return false;
        }
        callRest = e.tickCount + BOUT_TICKS;
        return true;
    }

    /** Something below holds its eye: a hare within 24 blocks or a player within 16 (not too near yet). */
    private boolean watching() {
        if ((e.tickCount + e.getId()) % 10 != 0) {
            return e.doing() == MartialEagleEntity.PERCH_ALERT;
        }
        AABB box = e.getBoundingBox().inflate(24.0, 32.0, 24.0);
        if (!e.level().getEntitiesOfClass(ScrubHareEntity.class, box, h -> h.isAlive() && h.distanceTo(e) < 24.0).isEmpty()) {
            return true;
        }
        return !e.level().getEntitiesOfClass(Player.class, box, pl -> !pl.isSpectator() && pl.distanceTo(e) < 16.0).isEmpty();
    }

    // --- off and up ------------------------------------------------------------------------------------------------------

    /** Takes off from its perch, the ground or its kill, toward {@code way} (null: the way it faces). */
    private void takeOff(@Nullable Vec3 way) {
        away = way == null || way.horizontalDistanceSqr() < 1.0E-4 ? e.flight.forward() : new Vec3(way.x, 0.0, way.z).normalize();
        NestLane.Lane lane = e.nest != null && e.position().distanceToSqr(Vec3.atBottomCenterOf(e.nest)) < 4.0 ? nestLane() : null;
        offNestY = Double.NaN;
        outLeg = 0;
        delivered = false;                                  // (off the nest, whatever sent it: his drop and her call are over)
        roomCall = false;
        if (lane != null) {
            away = lane.way();                              // off its nest the way it came in: out under the crown at its lane's height
            offNestY = e.nest.getY() + NestLane.FLY_AT;
            outLeg = 1;
        } else {
            away = e.flight.clearWay(away, underCrown() ? 0.0 : 2.0);   // (round a trunk or a wall in its way)
        }
        nestLeg = 0;
        e.flight.stop();
        boolean fromKill = e.onKill();
        e.setDoing(fromKill ? MartialEagleEntity.LIFT_OFF : MartialEagleEntity.TAKEOFF);
        to(fromKill ? Phase.LIFTING_OFF : Phase.TAKING_OFF);
    }

    private void takingOff() {
        int t = e.doingFor();
        int spring = phase == Phase.LIFTING_OFF ? LIFT_SPRING : SPRING;
        if (t < spring) {
            // crouched, it turns to the way it goes (12 degrees a tick)
            float yaw = Mth.approachDegrees(e.getYRot(), EagleFlight.yawOf(away.x, away.z), 12.0F);
            if (e.isNoGravity()) {
                e.flight.placeAt(e.position(), yaw);       // (on its perch: no gravity there)
            } else {
                e.setYRot(yaw);
                e.yBodyRot = yaw;
                e.yHeadRot = yaw;
            }
            return;
        }
        if (t == spring) {
            e.setNoGravity(true);
            e.wingBeat();
            if (forChick && quarry != null && !quarry.isRemoved()) {
                quarry.pickUp();                            // up off the ground in its talons: home with it
                e.carry(quarry);
                quarry = null;
            }
            forChick = false;
        }
        double f = Mth.clamp((t - spring) / 14.0, 0.0, 1.0);
        double up = outLeg > 0 ? Mth.clamp((offNestY - e.getY()) * 0.25, -0.02, 0.06)  // up to its lane, no higher, under the crown
                : underCrown() ? 0.0 : 0.04 + 0.08 * f;
        e.flight.push(new Vec3(away.x * (0.06 + 0.14 * f), up, away.z * (0.06 + 0.14 * f)));
        if ((t - spring) % 10 == 9) {
            e.wingBeat();
        }
        if (e.doingDone()) {
            climb();
        }
    }

    /** Flapping up to its soaring height, nose up (or, with a hunt waiting, a moment's flap before its stoop is planned). */
    private void climb() {
        e.setDoing(e.load() != MartialEagleEntity.LOAD_NONE ? carryDoing() : MartialEagleEntity.CLIMB);
        to(Phase.CLIMBING);
        if (thermal == null) {
            newThermal();
        }
    }

    private void climbing() {
        if (outLeg > 0) {
            leaveNest();                                    // off its nest: planned flights out from under the crown and over the tree
            if (e.doing() == MartialEagleEntity.CLIMB && e.loopPassed(CLIMB_BEAT)) {
                e.wingBeat();
            }
            carryBeat();
            return;
        }
        if (inPhase() >= MartialEagleEntity.BLEND) {
            if (e.load() != MartialEagleEntity.LOAD_NONE || makingRoom) {
                goHome();                                   // up with its load: home with it (or out of his way: back to wait)
                return;
            }
            if (huntAfter) {
                huntAfter = false;                          // off its perch or the ground after a hare
                lineUp();
                return;
            }
            if (loadAt != null || buildDue() && searchForLoad() != null) {
                fetch();                                    // off for its load
                return;
            }
            if (seesPrey()) {
                return;
            }
        }
        Vec3 aim = thermalAim();
        if (underCrown() && away != null) {
            // under a crown (off a perch under it): level out from under it first, then up
            e.flight.steer(new Vec3(e.getX() + away.x * 8.0, e.getY(), e.getZ() + away.z * 8.0), FLAP_SPEED, 4.0);
        } else {
            e.flight.steer(aim, FLAP_SPEED, 4.0);
        }
        if (e.doing() == MartialEagleEntity.CLIMB && e.loopPassed(CLIMB_BEAT)) {
            e.wingBeat();
        }
        if (roosting()) {
            goHome();
            return;
        }
        if (e.getY() >= aim.y - 2.0) {
            soar();
        }
    }

    /** Up at its height: soaring (straight into a bank if it is turning), its first something-to-do in its glide a while off. */
    private void soar() {
        wasBetween = betweenThermals();
        bank(wasBetween ? MartialEagleEntity.GLIDE_FAST : MartialEagleEntity.SOAR);
        glideLifeAt = e.tickCount + GLIDE_LIFE / 2 + e.getRandom().nextInt(GLIDE_LIFE);
        to(Phase.SOARING);
    }

    // --- soaring ---------------------------------------------------------------------------------------------------------

    private void newThermal() {
        BlockPos h = home();
        var rnd = e.getRandom();
        double a = rnd.nextDouble() * Math.PI * 2.0, r = Math.sqrt(rnd.nextDouble()) * Math.max(0.0, e.range - THERMAL_RADIUS);
        thermal = new Vec3(h.getX() + 0.5 + Math.cos(a) * r, 0.0, h.getZ() + 0.5 + Math.sin(a) * r);
        radius = THERMAL_RADIUS + rnd.nextDouble() * THERMAL_MORE;
        way = rnd.nextBoolean() ? 1 : -1;
        height = e.soarHeight + rnd.nextDouble() * Math.min(SOAR_MORE, e.soarHeight * 0.5);
        thermalUntil = e.tickCount + THERMAL_TICKS + rnd.nextInt(THERMAL_TICKS);
    }

    /** Whether it is still on its way to its thermal (farther than its circle and 6 blocks more): it glides there fast. */
    private boolean betweenThermals() {
        Vec3 c = thermal;
        return c != null && Math.hypot(e.getX() - c.x, e.getZ() - c.z) > radius + 6.0;
    }

    /** A point ahead on its thermal's circle at its height over the ground (or the thermal's middle while it is far off). */
    private Vec3 thermalAim() {
        Vec3 c = thermal;
        double dx = e.getX() - c.x, dz = e.getZ() - c.z;
        double ax, az;
        if (betweenThermals()) {
            ax = c.x;
            az = c.z;
        } else {
            double th = Math.atan2(dz, dx) + way * 0.6;
            ax = c.x + Math.cos(th) * radius;
            az = c.z + Math.sin(th) * radius;
        }
        Vec3 ahead = e.flight.forward().scale(8.0);
        double ground = Math.max(groundAt(e.getX(), e.getZ()), groundAt(e.getX() + ahead.x, e.getZ() + ahead.z));
        return new Vec3(ax, ground + height, az);
    }

    private void soaring() {
        if (e.tickCount >= thermalUntil || thermal == null) {
            newThermal();
        }
        boolean between = betweenThermals();
        if (wasBetween && !between) {
            bumpUntil = e.tickCount + BUMP_TICKS;           // riding into its thermal: the bump of the rising air
        }
        wasBetween = between;
        noticeCalls(true);
        Vec3 aim = thermalAim();
        e.flight.steer(aim, between ? HOME_CRUISE : SOAR_SPEED, 3.0);
        if (!glideLife(aim.y - e.getY() > LOW)) {
            bank(between ? MartialEagleEntity.GLIDE_FAST : MartialEagleEntity.SOAR);
        }
        if (buildDue() && searchForLoad() != null) {
            fetch();                                        // a load for its nest found
            return;
        }
        if (roosting() || e.tickCount >= boutUntil || keepsNest() || downDue()) {
            goHome();                                       // (her nest needs her: to lay, or her egg or chick, or her down)
            return;
        }
        seesPrey();
    }

    /** Its turn, eased each tick (degrees a tick, + to its right). */
    private void trackTurn() {
        float yaw = e.getYRot();
        turning += (Mth.wrapDegrees(yaw - lastYaw) - turning) * 0.2;
        lastYaw = yaw;
    }

    /**
     * Gliding, it banks into its turns: into a bank past 1 degree a tick, out of it under 0.4 back to its level glide
     * ({@code level}: soaring, or its fast glide), the server picking the clip. A glide or bank just started is held till
     * its blend is in (2026-11-29: the soaring film's way home swapped glide and banks every 1 to 4 ticks, its path
     * turning left, straight and right within a blend, so each clip was left before it had blended in).
     */
    private void bank(byte level) {
        if (e.load() != MartialEagleEntity.LOAD_NONE) {
            e.setDoing(carryDoing());                       // carrying, it flies on its carry clip's steady beats
            return;
        }
        byte d = e.doing();
        boolean banking = d == MartialEagleEntity.BANK_LEFT || d == MartialEagleEntity.BANK_RIGHT;
        if ((banking || d == MartialEagleEntity.SOAR || d == MartialEagleEntity.GLIDE_FAST) && e.doingFor() < MartialEagleEntity.BLEND) {
            return;
        }
        if (!banking && Math.abs(turning) > 1.0) {
            e.setDoing(turning > 0 ? MartialEagleEntity.BANK_RIGHT : MartialEagleEntity.BANK_LEFT);
        } else if (!banking || Math.abs(turning) < 0.4) {
            e.setDoing(level);                              // (the same loop asked again goes on as it is)
        }
    }

    /**
     * Soaring in its thermal, something done in its glide when it has a reason ({@link #glideReason}), played out before it
     * banks again (each starts and ends in the level soaring glide, so it levels its wings for it, circling banked as it
     * does nearly all the time in a thermal: 2026-11-29, the soaring test banked 600 ticks of 600). Not on its fast glide
     * between thermals. {@code low}: sunk under its soaring height. True while one plays.
     */
    private boolean glideLife(boolean low) {
        byte d = e.doing();
        int t = e.clipTick();
        if (d == MartialEagleEntity.GLIDE_FLAP && (t == 10 || t == 26)) {
            e.wingBeat();                                   // (the flaps' downstrokes)
        } else if (d == MartialEagleEntity.GLIDE_CALL && t == 7) {
            e.call();
        }
        if (glideOneShot(d) && !e.doingDone()) {
            return true;
        }
        boolean soaring = d == MartialEagleEntity.SOAR || d == MartialEagleEntity.BANK_LEFT || d == MartialEagleEntity.BANK_RIGHT;
        if (!soaring || e.doingFor() < MartialEagleEntity.BLEND) {
            return false;
        }
        byte why = glideReason(low);
        if (why < 0) {
            return false;
        }
        e.setDoing(why);
        return true;
    }

    /**
     * What it does in its glide, and why (or -1: it glides on): the bump of rising air as it rides into a thermal (a
     * wobble), a call owed (a rival newly in sight, its own tree come over), and, at most every {@link #GLIDE_LIFE} to twice
     * that, two flaps when it has sunk under its soaring height (the lift too weak: a higher thermal, rising ground) or,
     * hungry and hunting, a long look down for prey (a fed eagle does not search).
     */
    private byte glideReason(boolean low) {
        if (e.tickCount < bumpUntil) {
            bumpUntil = 0;
            return MartialEagleEntity.GLIDE_GUST;
        }
        if (takeCall()) {
            return MartialEagleEntity.GLIDE_CALL;
        }
        if (e.tickCount < glideLifeAt || !low && !canHunt()) {
            return -1;
        }
        glideLifeAt = e.tickCount + GLIDE_LIFE + e.getRandom().nextInt(GLIDE_LIFE);
        return low ? MartialEagleEntity.GLIDE_FLAP : MartialEagleEntity.GLIDE_SCAN;
    }

    static boolean glideOneShot(byte d) {
        return d >= MartialEagleEntity.GLIDE_SCAN && d <= MartialEagleEntity.GLIDE_CALL;
    }

    // --- the hunt ----------------------------------------------------------------------------------------------------------

    /**
     * Whether it hunts now: grown (a young eagle is fed by its parents, unseen), awake, not fed today, rested from its last
     * try. (Fed on another day than today, not an earlier one: {@code /time set} winds the days back, review R13-4.)
     */
    private boolean canHunt() {
        return !e.young() && !roosting() && e.fedDay != e.day() && e.tickCount >= huntRest && claim == 0
                && e.load() == MartialEagleEntity.LOAD_NONE;
    }

    /**
     * The grazing hare it goes for, or null: within its reach and its range, out in the open (the sky over it), its size
     * fitting the duet's, no player too near it, and the duet's ground flat and clear round it.
     */
    @Nullable
    private ScrubHareEntity findQuarry() {
        Duets.Duet d = MartialEagleEntity.DUETS.duet("eagle_snatch");
        if (d == null) {
            return null;
        }
        Level level = e.level();
        AABB box = new AABB(e.getX() - HUNT_REACH, e.getY() - 64.0, e.getZ() - HUNT_REACH, e.getX() + HUNT_REACH, e.getY() + 8.0,
                e.getZ() + HUNT_REACH);
        BlockPos h0 = home();
        List<ScrubHareEntity> hares = level.getEntitiesOfClass(ScrubHareEntity.class, box, h -> h.isAlive() && grazing(h) && !com.antcolonies.animal.PlayersOwn.is(h)
                && (h.getId() != leftHare || e.tickCount >= leftUntil)
                && h.distanceToSqr(h0.getX() + 0.5, h.getY(), h0.getZ() + 0.5) < e.range * e.range);
        hares.sort(Comparator.comparingDouble(h -> h.distanceToSqr(e)));
        for (ScrubHareEntity h : hares) {
            if (!d.fitsSizes(drawn(e), h.getScale()) || !level.canSeeSky(h.blockPosition().above())
                    || nearestTooNear(h.position()) != null) {
                continue;
            }
            Duets.Stage st = stageAt(d, e, h);
            if (!Duets.fits(d, st, e, h)) {
                continue;
            }
            return h;
        }
        return null;
    }

    /** A hare grazing, free (not in a duet, not taken, not running). */
    static boolean grazing(ScrubHareEntity h) {
        return h.doing() == ScrubHareEntity.GRAZE && !h.bolting() && !h.duet().on() && !h.taken();
    }

    /** Its drawn size (the duet's sizes are drawn sizes). */
    static double drawn(MartialEagleEntity e) {
        return MartialEagleEntity.MODEL_SCALE * e.getScale();
    }

    /** The duet's stage on a hare where it grazes: its first spot is the stage's middle, facing the stage's forward. */
    static Duets.Stage stageAt(Duets.Duet d, MartialEagleEntity e, ScrubHareEntity h) {
        return new Duets.Stage(h.getX(), h.getY(), h.getZ(), h.yBodyRot, d.stageSize(drawn(e), h.getScale()));
    }

    /**
     * In the air, it looks for a hare every half second when it would hunt, and goes for the one it finds (BUGS 538,
     * 2026-12-21: it looked only from its perch and while soaring, not as it climbed or glided home, half of the hares'
     * hours). True when it is off after one.
     */
    private boolean seesPrey() {
        if ((e.tickCount + e.getId()) % 10 != 0 || !canHunt()) {
            return false;
        }
        ScrubHareEntity h = findQuarry();
        if (h == null) {
            return false;
        }
        quarry = h;
        com.antcolonies.savanna.watch.WildTally.note(e, "hunt begun");
        lineUp();
        return true;
    }

    private void lineUp() {
        lineUpUntil = e.tickCount + LINE_UP_TICKS;
        replanAt = e.tickCount + MartialEagleEntity.BLEND;
        to(Phase.LINING_UP);
    }

    /**
     * After its hare: round and down (or up) to a point behind and over it, from where a stoop runs in along its back, and
     * down on it as soon as a clear smooth stoop fits (BUGS 538, 2026-12-21: it tried once from where it was, most often
     * high over the hare, where none fits, and gave up). A hare that only hops on is waited for; one that runs is lost.
     */
    private void liningUp() {
        ScrubHareEntity h = quarry;
        Duets.Duet d = MartialEagleEntity.DUETS.duet("eagle_snatch");
        if (h == null || d == null || !h.isAlive() || h.bolting() || h.duet().on() || h.taken() || e.tickCount >= lineUpUntil
                || nearestTooNear(h.position()) != null) {
            if (h != null && e.tickCount >= lineUpUntil) {
                leftHare = h.getId();                       // (no way in behind it: another first)
                leftUntil = e.tickCount + LEAVE_BE;
            }
            giveUp();
            return;
        }
        if (e.tickCount >= replanAt && grazing(h)) {
            replanAt = e.tickCount + 5;
            if (stoop()) {
                return;
            }
        }
        Duets.Stage st = stageAt(d, e, h);
        Vec3 in = st.flyIn(d, false), fwd = st.flyInVelocity(d, false);
        Vec3 back = new Vec3(fwd.x, 0.0, fwd.z).normalize().scale(-RUN_IN);
        Vec3 behind = new Vec3(in.x + back.x, in.y + RUN_UP, in.z + back.z);
        e.flight.steer(behind, HOME_CRUISE, 4.0);
        glideOrFlap(behind.y - e.getY());
    }

    /** Going somewhere {@code up} over it: flapping when that is well up, else its fast glide, banking. */
    private void glideOrFlap(double up) {
        boolean flaps = e.doing() == MartialEagleEntity.CLIMB;
        if (flaps && (up > 0.5 || e.doingFor() < MartialEagleEntity.BLEND)) {
            if (e.loopPassed(CLIMB_BEAT)) {
                e.wingBeat();
            }
        } else if (!flaps && up > LOW && e.doingFor() >= MartialEagleEntity.BLEND) {
            e.setDoing(MartialEagleEntity.CLIMB);
        } else {
            bank(MartialEagleEntity.GLIDE_FAST);
        }
    }

    /** Plans its stoop on its quarry and starts it; false when no clear smooth way down is there now. */
    private boolean stoop() {
        ScrubHareEntity h = quarry;
        Duets.Duet d = MartialEagleEntity.DUETS.duet("eagle_snatch");
        if (h == null || d == null) {
            return false;
        }
        Duets.Stage st = stageAt(d, e, h);
        Vec3 in = st.flyIn(d, false), run = st.flyInVelocity(d, false);
        double off = Math.abs(Mth.wrapDegrees(EagleFlight.yawOf(in.x - e.getX(), in.z - e.getZ()) - EagleFlight.yawOf(run.x, run.z)));
        if (off > WIDEST_OFF || !e.flight.plan(in, run, STOOP_CRUISE, false)) {
            return false;
        }
        duet = d;
        stage = st;
        // the hare hears it coming from the side, or still jumpy from its last fright (review R13-11, 2026-12-21: it was a
        // roll of the dice); a film or a test may name the outcome: "hunt.hit" or "hunt.miss" on the eagle
        missed = e.getTags().contains("hunt.miss")
                || !e.getTags().contains("hunt.hit") && (off > HEARD_OFF || h.tickCount < h.jumpyUntil);
        warned = false;
        replanAt = e.tickCount + 10;
        e.setDoing(MartialEagleEntity.STOOP);
        to(Phase.STOOPING);
        return true;
    }

    private void stooping() {
        ScrubHareEntity h = quarry;
        Duets.Duet d = duet;
        if (h == null || d == null || stage == null) {
            if (e.flight.follow()) {
                strike();                                   // (its hare lost on the way down, {@link #lose}: a miss)
            }
            return;
        }
        if (!h.isAlive() || !warned && (h.bolting() || h.duet().on() || h.taken())) {
            lose();
            return;
        }
        if (!warned) {
            // it grazes on, but may have moved or turned: the stoop is planned again onto where it is now
            Duets.Stage now = stageAt(d, e, h);
            boolean moved = Math.hypot(now.x() - stage.x(), now.z() - stage.z()) > 0.3
                    || Math.abs(Mth.wrapDegrees(now.yaw() - stage.yaw())) > 10.0F;
            if (moved && e.tickCount >= replanAt) {
                replanAt = e.tickCount + 10;
                if (e.flight.plan(now.flyIn(d, false), now.flyInVelocity(d, false), STOOP_CRUISE, false)) {
                    stage = now;
                } else {
                    lose();
                    return;
                }
            }
        }
        if (missed && !warned && e.flight.left() < 7.0) {
            warned = true;
            h.bolt(e, null);                                // it hears the wings first: away
        }
        if (!e.flight.follow()) {
            return;
        }
        // at its fly-in point, going the duet's speed
        if (!missed && grazing(h) && Duets.fits(d, stage, e, h)) {
            Duets.begin(d, stage, e, h);
            e.flight.stop();
            to(Phase.DUET);
            return;
        }
        strike();
    }

    /**
     * Its hare gone from under its stoop: high up it breaks off and climbs; low down it is too late to, and it flies its
     * planned way (known clear) to its end and strikes the empty ground (review R13-12: breaking off low, it sank on into
     * the ground or a tree).
     */
    private void lose() {
        if (e.flight.planned() && e.getY() - e.flight.floorUnder(e.position()) < TOO_LOW - 2.0) {
            quarry = null;
            return;
        }
        giveUp();
    }

    /** A strike at empty ground (a miss): on down past the hare's old spot, talons thrown, and up again. */
    private void strike() {
        com.antcolonies.savanna.watch.WildTally.note(e, "misses");
        e.setDoing(MartialEagleEntity.STRIKE);
        to(Phase.STRIKING);
        huntRest = e.tickCount + HUNT_REST;
        quarry = null;
    }

    private void striking() {
        Vec3 v = e.flight.velocity();
        Vec3 dir = v.horizontalDistanceSqr() > 1.0E-6 ? new Vec3(v.x, 0.0, v.z).normalize() : e.flight.forward();
        int t = e.doingFor();
        double ground = e.flight.floorUnder(e.position());  // (what is under its feet, never a crown over it)
        double aimY = t < MartialEagleEntity.BLEND + 10 ? ground + 0.4 : ground + 6.0;
        e.flight.steer(e.position().add(dir.scale(4.0)).with(net.minecraft.core.Direction.Axis.Y, aimY), 0.14, 1.0, true);
        if (e.doingDone()) {
            climb();
        }
    }

    /** A hunt broken off: it climbs away and rests before the next. */
    private void giveUp() {
        com.antcolonies.savanna.watch.WildTally.note(e, "gives up in " + phase);
        quarry = null;
        duet = null;
        stage = null;
        huntRest = e.tickCount + HUNT_REST;
        climb();
    }

    // --- the duet and the kill -----------------------------------------------------------------------------------------

    private void inDuet(Duets.Step played) {
        var player = e.duet();
        if (played == Duets.Step.ON) {
            if (player.clipTick() >= 0 && e.isNoGravity()) {
                e.setNoGravity(false);                      // on the stage: its clip's root carries its height now
            }
            beat(player.beat());
            return;
        }
        if (played == Duets.Step.DONE) {
            onItsKill();
            return;
        }
        // cut short (hurt, its partner gone): off it goes
        quarry = null;
        huntRest = e.tickCount + HUNT_REST;
        if (onFoot()) {
            e.setDoing(MartialEagleEntity.MANTLE);
            takeOff(e.flight.forward());
        } else {
            e.setNoGravity(true);
            climb();
        }
    }

    /**
     * The hare dead in its feet: on it, mantling. Its chick's (a male with a chick in his nest, under his hares a day): a
     * moment mantled over it, then home with it ({@link #onKill}); else its own meal, fed for the day.
     */
    private void onItsKill() {
        e.setNoGravity(false);
        e.setDoing(MartialEagleEntity.MANTLE);
        if (huntsForChick()) {
            forChick = true;
            carryAt = e.tickCount + BRIEF_MANTLE;
        } else {
            e.fedDay = e.day();
            feedUntil = e.tickCount + MANTLE_TICKS + FEED_TICKS;
        }
        to(Phase.ON_KILL);
    }

    /** A hare killed in its feet as its duet would leave it (tests: the hunt itself is the hunt's own test's). */
    void killForTests(ScrubHareEntity h) {
        quarry = h;
        h.takenForTests(e);
        onItsKill();
    }

    /** The duet's sounds (my picks): the thump of the strike, the hare's screams as it kicks, its last cry. */
    private void beat(@Nullable Duets.Beat beat) {
        if (beat == null) {
            return;
        }
        ScrubHareEntity h = quarry;
        Entity at = h != null ? h : e;
        switch (beat.name()) {
            case "strike_shoulders" -> {
                at.playSound(SoundEvents.PLAYER_ATTACK_KNOCKBACK, 0.8F, 0.7F);
                at.playSound(SoundEvents.RABBIT_HURT, 1.0F, 0.85F);
                e.wingBeat();
            }
            case "pinned_kick", "pinned_kick_3" -> at.playSound(SoundEvents.RABBIT_HURT, 0.7F, 0.8F);
            case "hare_dead" -> at.playSound(SoundEvents.RABBIT_DEATH, 0.8F, 0.85F);
            default -> {
            }
        }
    }

    private void onKill() {
        ScrubHareEntity h = quarry;
        Player near = nearestTooNear(e.position());
        if (forChick) {
            if (near != null || h == null || h.isRemoved()) {
                forChick = false;                           // flushed off it: the hare left lying
                quarry = null;
                takeOff(near != null ? e.position().subtract(near.position()) : e.flight.forward());
            } else if (e.tickCount >= carryAt && e.nest != null) {
                takeOff(Vec3.atCenterOf(e.nest).subtract(e.position()));   // up with it, the way home
            }
            return;
        }
        if (near != null || h == null || h.isRemoved()) {
            takeOff(near != null ? e.position().subtract(near.position()) : e.flight.forward());
            return;
        }
        int t = inPhase();
        byte d = e.doing();
        if (e.tickCount >= feedUntil) {
            if (d != MartialEagleEntity.MANTLE) {
                e.setDoing(MartialEagleEntity.MANTLE);
            }
            if (e.tickCount >= feedUntil + AFTER_TICKS) {
                h.eaten();
                quarry = null;
                justAte = true;                             // (it preens as soon as it next perches)
                takeOff(e.flight.forward());
            }
            return;
        }
        if (t >= MANTLE_TICKS && (d == MartialEagleEntity.MANTLE || e.doingDone())) {
            e.setDoing(MartialEagleEntity.FEED);           // another tear at it
        }
        if (d == MartialEagleEntity.FEED && e.clipTick() == 26) {
            e.playSound(SoundEvents.GENERIC_EAT, 0.5F, 0.7F + e.getRandom().nextFloat() * 0.2F);
        }
    }

    /** Hurt: off it goes, away from what hit it (a hunt or a meal left). */
    void hurt(DamageSource source) {
        Entity by = source.getEntity();
        Vec3 from = by != null ? by.position() : source.getSourcePosition();
        Vec3 way = from == null ? e.flight.forward() : e.position().subtract(from);
        if (e.duet().on()) {
            return;                                         // (the duet cuts itself on a hurt: its next tick says how)
        }
        switch (phase) {
            case PERCHED, GROUND, ON_KILL -> takeOff(way);
            case GATHERING -> {
                if (e.load() == MartialEagleEntity.LOAD_NONE) {
                    endTrip();
                }
                takeOff(way);
            }
            case LINING_UP, STOOPING -> giveUp();
            default -> {
            }
        }
    }

    // --- going home and landing ----------------------------------------------------------------------------------------

    /** Home it goes on its fast glide, wings tucked (a bank it is in goes on while it turns). */
    private void goHome() {
        bank(MartialEagleEntity.GLIDE_FAST);
        to(Phase.GOING_HOME);
        planAt = e.tickCount;
        nestLeg = 0;
        laneOf = null;                                      // its nest's way in looked at anew each time it comes home
        perchThisTrip = false;
        if (e.load() == MartialEagleEntity.LOAD_NONE) {
            endTrip();                                      // (a load it had found but not gone for: left)
        }
        if (e.perch != null && !perchStands(e.level(), e.perch)) {
            e.perch = null;                                 // (its branch went while it was out: it looks for another, R21-12)
            nextPerchLook = 0;
        }
        if ((e.life().isMale() || e.mate == null) && e.perch != null && besideAny(takenPerches(), e.perch)) {
            e.perch = null;                                 // (a pair on one perch: he finds another; a lone one always does)
            nextPerchLook = 0;
        }
    }

    /**
     * The perches it keeps off: its mate's; with no mate, every other eagle's round its home (a young one a player keeps
     * lives on by its parents' tree, {@link MartialEagleEntity#settle}).
     */
    private List<BlockPos> takenPerches() {
        if (e.mate != null) {
            MartialEagleEntity mate = e.mateNow();
            return mate != null && mate.perch != null ? List.of(mate.perch) : List.of();
        }
        return e.level().getEntitiesOfClass(MartialEagleEntity.class, new AABB(home()).inflate(RANGE),
                o -> o != e && o.isAlive() && o.perch != null).stream().map(o -> o.perch).toList();
    }

    private static boolean besideAny(List<BlockPos> taken, BlockPos p) {
        for (BlockPos t : taken) {
            if (beside(t, p)) {
                return true;
            }
        }
        return false;
    }

    /** Whether it is clear of its nest: not on it, nor on its way in or out along it (those flights read the nest). */
    boolean offNest() {
        return phase != Phase.START && phase != Phase.LANDING && outLeg == 0 && nestLeg == 0
                && !(phase == Phase.PERCHED && perchedOn != null && perchedOn.equals(e.nest));
    }

    /** Its home is another from now on, its nest given up: it looks for a perch and soars there. */
    void settled() {
        nextPerchLook = 0;
        newThermal();
    }

    /** Whether two perches are too close for two eagles (within 2 blocks: their wings would meet). */
    private static boolean beside(BlockPos a, BlockPos b) {
        return a.distSqr(b) <= 4.0;
    }

    /**
     * It looks for a perch on its tree, not beside its mate's (review R13-6, 2026-12-21: both found the same best block and
     * sat inside each other; beside or on it only when the tree has no other), one with no mate not beside any eagle's
     * ({@link #takenPerches}; it looks wider first). With its tree gone and no nest it looks
     * wider, now and then, and that tree is its home from then on (R13-13: it roosted on the open ground for good).
     */
    private void lookForPerch() {
        nextPerchLook = e.tickCount + 200;
        Level level = e.level();
        BlockPos h = home();
        List<BlockPos> taken = takenPerches();
        e.perch = findPerch(level, h, PERCH_REACH, taken);
        if (e.perch == null && e.mate != null && !taken.isEmpty()) {
            e.perch = findPerch(level, h, PERCH_REACH);
        }
        if (e.perch == null && e.nest == null && e.tickCount >= nextTreeLook && LandReady.round(level, h, PERCH_REACH)) {
            nextTreeLook = e.tickCount + TREE_LOOK_REST;
            BlockPos found = findPerch(level, h, TREE_LOOK, taken);
            if (found != null) {
                e.home = found;
                e.perch = found;
            }
        }
        if (e.perch == null && e.mate == null && !taken.isEmpty()) {
            e.perch = findPerch(level, e.home, PERCH_REACH);
        }
    }

    private void goingHome() {
        carryBeat();
        if (phase == Phase.FETCHING && (e.tickCount + e.getId()) % 10 == 0
                && (loadAt == null || roosting() || !LandReady.at(e.level(), loadAt) || !isLoad(e.level(), loadAt, grassTrip()))) {
            endTrip();                                      // its load gone meanwhile (eaten, taken), or night came
            climb();
            return;
        }
        if (phase == Phase.GOING_HOME && nestLeg == 0 && (!e.flight.planned() || e.flight.left() > 8.0)
                && !makingRoom && !downDue() && !keepsNest() && seesPrey()) {
            return;                                         // a hare seen on its way home
        }
        if (e.flight.planned()) {
            if (e.flight.follow()) {
                if (nestLeg == 1) {
                    glideIn();                              // lined up outside the crown: in along its nest's open side
                } else {
                    nestLeg = 0;
                    landing0();
                }
            } else {
                bank(MartialEagleEntity.GLIDE_FAST);
            }
            return;
        }
        if (phase == Phase.FETCHING) {
            if (!LandReady.at(e.level(), loadAt)) {
                endTrip();                                  // (its land gone from the game since it was seen)
                climb();
                return;
            }
            flyTo(standBy(loadAt), null);                   // down to its load
            return;
        }
        if (e.perch == null && e.tickCount >= nextPerchLook) {
            lookForPerch();
        }
        BlockPos on = sitOn();
        if (on != null && on.equals(e.nest)) {
            NestLane.Lane lane = nestLane();
            if (lane != null) {
                homeToNest(lane);
                return;
            }
            if (laneLand(e.level(), e.nest)) {
                com.antcolonies.savanna.SavannaMod.LOGGER.info("[eagle] {} has no way into its nest at {}: it leaves it", e.getId(), e.nest.toShortString());
                e.nest = null;                              // grown over or built round: the nest is given up
                nestCheckAt = 0;
            } else {
                perchThisTrip = true;                       // its way in not to be judged now: to its perch this time
            }
            on = sitOn();
        }
        flyTo(on != null ? spot(e.level(), on) : groundSpot(), on);
    }

    /**
     * A smooth planned flight down to a landing at {@code target} (its perch {@code on}, or the ground, its load: null); with
     * none clear from here, out to a point 16 blocks off it and 8 over it, and it tries again. Never down by a player who
     * would flush it at once (review R13-10, 2026-12-21: it landed and flew up again every quarter minute): its load it
     * leaves, by day it soars a while more, and else it circles till the player is gone.
     */
    private void flyTo(Vec3 target, @Nullable BlockPos on) {
        Vec3 flat = new Vec3(target.x - e.getX(), 0.0, target.z - e.getZ());
        boolean watched = nearestTooNear(target) != null;
        if (watched && phase == Phase.FETCHING) {
            endTrip();
            climb();
            return;
        }
        if (watched && !roosting() && !makingRoom && !downDue() && !keepsNest() && e.load() == MartialEagleEntity.LOAD_NONE) {
            boutUntil = e.tickCount + BOUT_TICKS;
            climb();
            return;
        }
        if (!watched && e.tickCount >= planAt) {
            planAt = e.tickCount + 10;
            if (flat.lengthSqr() > 9.0) {
                Vec3 in = new Vec3(flat.x, -0.35 * flat.length(), flat.z).normalize();
                Vec3 from = target.subtract(in.scale(LAND_REACH));
                if (e.flight.plan(from, in.scale(LAND_SPEED), HOME_CRUISE, true)) {
                    landAt = target;
                    landOn = on;
                    landFrom = from;
                    landWay = in;
                    nestLeg = 0;
                    return;
                }
            }
            if (phase == Phase.FETCHING && loadAt != null && ++noGlide >= NO_GLIDE_MOST) {
                leftLoads.leave(loadAt, e.tickCount, LOAD_LEFT_FOR);   // (walled in: it circled over it till dark)
                endTrip();
                climb();
                return;
            }
        }
        // no clear smooth way in from here: out to a point 16 blocks off its perch and 8 over it, and try again
        Vec3 out = flat.lengthSqr() > 1.0E-4 ? flat.normalize().scale(-16.0) : e.flight.forward().scale(16.0);
        e.flight.steer(new Vec3(target.x + out.x, Math.max(target.y + 8.0, groundAt(e.getX(), e.getZ()) + 6.0), target.z + out.z),
                SOAR_SPEED, 3.0);
        bank(MartialEagleEntity.GLIDE_FAST);
    }

    private void landing0() {
        forLoad = phase == Phase.FETCHING;
        e.setDoing(e.carriesHare() ? MartialEagleEntity.LAND_CARRY : MartialEagleEntity.LAND);
        to(Phase.LANDING);
    }

    private void landing() {
        Vec3 at = landAt, from = landFrom;
        if (at == null || from == null) {
            climb();
            return;
        }
        int t = e.doingFor();
        double f = Mth.clamp(t / (double) LAND_TICKS, 0.0, 1.0);
        double s = 1.0 - (1.0 - f) * (1.0 - f);
        e.flight.placeAt(from.add(at.subtract(from).scale(s)), EagleFlight.yawOf(landWay.x, landWay.z));
        if (e.carriesHare() && e.doing() == MartialEagleEntity.LAND_CARRY && e.clipTick() >= DROP_TICK) {
            dropHare();                                     // its talons open over the nest's floor: the hare let go
        }
        if (e.doingDone()) {
            if (forLoad && loadAt != null && e.load() == MartialEagleEntity.LOAD_NONE) {
                gather();                                   // down by its load
                return;
            }
            if (landOn != null && stands(landOn)) {
                perch(landOn);
            } else {
                endErrand();
                ground();
            }
        }
    }

    /**
     * Down on the ground, not where its errand meant (its nest gone, given up or covered): the errand ends there, its
     * load let fall and its marks of the nest's errands dropped (review R13-2, 2026-12-03: kept, they sent it home to a
     * nest it could not land on, onto the ground and up again for good, never to perch, hunt or build).
     */
    private void endErrand() {
        ScrubHareEntity h = e.carriedHare();
        if (h != null) {
            h.letFall();
        }
        if (e.load() != MartialEagleEntity.LOAD_NONE) {
            e.carry(null);
        }
        endTrip();
        makingRoom = false;
        delivered = false;
    }

    // --- on the ground (an egg's eagle, or no perch) --------------------------------------------------------------------

    private void ground() {
        e.setNoGravity(false);
        e.flight.stop();
        e.setDoing(MartialEagleEntity.STAND);
        spellUntil = e.tickCount + MartialEagleEntity.BLEND + 200 + e.getRandom().nextInt(200);
        to(Phase.GROUND);
    }

    private void onGround() {
        Player near = nearestTooNear(e.position());
        if (near != null) {
            takeOff(e.position().subtract(near.position()));
            return;
        }
        if (roosting()) {
            return;
        }
        if (canHunt() && (e.tickCount + e.getId()) % 10 == 0) {
            ScrubHareEntity h = findQuarry();
            if (h != null) {
                quarry = h;
                com.antcolonies.savanna.watch.WildTally.note(e, "hunt begun");
                huntAfter = true;
                takeOff(h.position().subtract(e.position()));
                return;
            }
        }
        if (e.tickCount >= spellUntil) {
            boutUntil = e.tickCount + BOUT_TICKS + e.getRandom().nextInt(BOUT_TICKS);
            takeOff(null);
        }
    }

    // --- its nest (2026-11-30, docs/plans/eagle-nest.md) ---------------------------------------------------------------

    /** She lays once she has stood this long on her nest (ticks). */
    static final int LAY_AFTER = 40;
    /** She stands this far to one side of her nest's middle, beside her egg or chick (blocks). */
    static final double BESIDE = 0.42;
    private int nestCheckAt;
    private boolean keeps;
    @Nullable
    private NestLane.Lane lane;
    @Nullable
    private BlockPos laneOf;
    /**
     * On this trip home its nest's way in could not be judged (part of the land it is read from not loaded): it goes to its
     * perch this time and looks again on its next trip home (review R13-3, 2026-12-03: judged with that land counted as
     * solid, the nest was given up for good).
     */
    private boolean perchThisTrip;
    /** Its flight home to its nest: 0 none, 1 to its line-up point, 2 gliding in. */
    private int nestLeg;
    /** Off its nest: 0 not, 1 out along its way in to the line-up point, 2 climbing out over its tree. */
    private int outLeg;
    /** Off its nest: its lane's height, while it springs off and flies out (NaN otherwise). */
    private double offNestY = Double.NaN;
    /**
     * Its nest's tree's top (the first open height over the highest thing within {@link #TREE_REACH} of the nest), and
     * the staging point it circles over the tree's top to come in from (null till needed): looked at with its way in.
     */
    private double nestTop;
    @Nullable
    private Vec3 staging;

    /** What it lands on and stands on now: its nest while she keeps it or while it is a young eagle at home, else its perch. */
    @Nullable
    private BlockPos sitOn() {
        if (perchThisTrip) {
            return e.perch;
        }
        return keepsNest() || e.youngAtHome() || e.load() != MartialEagleEntity.LOAD_NONE || downDue() || delivered || makingRoom
                ? e.nest : e.perch;
    }

    /** Carrying, a wing beat on its carry clip's downstroke. */
    private void carryBeat() {
        byte d = e.doing();
        if ((d == MartialEagleEntity.CARRY_STICK || d == MartialEagleEntity.CARRY_GRASS || d == MartialEagleEntity.CARRY_FLAP)
                && e.loopPassed(CARRY_BEAT)) {
            e.wingBeat();
        }
    }

    // --- food for the chick (2026-12-01, docs/plans/eagle-nest.md step 6; Neon's clips; my picks) ----------------------

    /** He brings his chick this many hares a day, then hunts for himself (my pick: about one in each of the hares' windows). */
    static final int CHICK_MEALS = 2;
    /** Mantled over a hare for its chick this long before he lifts off with it (ticks). */
    static final int BRIEF_MANTLE = 40;
    /** The clip ticks: land_carry lets the hare go; nest_feed_chick tears a bite off and passes it (Neon's card). */
    static final int DROP_TICK = 15, TEAR_TICK = 11, TRANSFER_TICK = 36;
    /** She feeds the chick this many bites from a hare; what is left of it is gone after. */
    static final int BITES = 3;
    /** Climbing faster than this with a hare (blocks a tick), he flaps. */
    static final double RISING = 0.03;
    /** She sees him coming home with a hare from this far off her nest (blocks), or waiting on her: she calls and makes room. */
    static final double ROOM_SIGHT = 32.0;
    /** He stays on the nest this long after his drop (ticks). */
    static final int STAY_TICKS = 30;
    /**
     * The hare lies along his way in, its middle this far from the cup's middle toward his feet (blocks): a hare is 0.8
     * long, so it lies wholly in the nest's own cell (filmed 2026-12-01: laid at his feet its head end went into the branch
     * beside the nest).
     */
    static final double FOOD_OUT = 0.1;
    /** Its hare is its chick's (carried home once it is off the kill), and when it lifts off with it. */
    private boolean forChick;
    private int carryAt;
    /** He has dropped a hare on the nest (and stays on it a moment, till when); she is off the nest out of his way. */
    private boolean delivered, makingRoom, roomCall;
    private int stayUntil;
    /** Her bites fed from this hare so far. */
    private int bites;

    /** Whether this kill goes home to its chick: a male with a chick in his nest and a way in, under his hares a day. */
    private boolean huntsForChick() {
        return e.life().isMale() && e.nest != null && LandReady.at(e.level(), e.nest) && chickIn() && nestLane() != null
                && (e.broughtDay != e.day() || e.brought < CHICK_MEALS);
    }

    /** The hare let go over the nest: it lies on the floor in the cup by his feet, along his way in. */
    private void dropHare() {
        ScrubHareEntity h = e.carriedHare();
        e.carry(null);
        if (h == null) {
            return;
        }
        if (e.nest == null || landAt == null || landAt.distanceToSqr(Vec3.atBottomCenterOf(e.nest)) >= 4.0) {
            h.letFall();                                    // (not landing on its nest: it falls)
            return;
        }
        NestLane.Lane l = nestLane();
        Vec3 at = spot(e.level(), e.nest);
        if (l != null) {
            at = at.add(l.wayX() * FOOD_OUT, 0.0, l.wayZ() * FOOD_OUT);
        }
        h.dropOnNest(at, e.getYRot());
        e.level().playSound(null, e.nest, SoundEvents.WOOL_PLACE, SoundSource.NEUTRAL, 0.6F, 0.8F);
        if (e.broughtDay != e.day()) {
            e.broughtDay = e.day();
            e.brought = 0;
        }
        e.brought++;
        delivered = true;
        stayUntil = e.tickCount + STAY_TICKS;
    }

    /** Its mate on their nest or in its way in (gliding in, landing on it, or flying out along it). */
    private boolean laneBusy() {
        MartialEagleEntity mate = e.mateNow();
        if (mate == null || e.nest == null || !e.nest.equals(mate.nest)) {
            return false;
        }
        EagleMind m = mate.mind;
        return m.phase == Phase.PERCHED && e.nest.equals(m.perchedOn) || m.outLeg == 1 || m.nestLeg == 2
                || m.phase == Phase.LANDING && m.landAt != null && m.landAt.distanceToSqr(Vec3.atBottomCenterOf(e.nest)) < 4.0;
    }

    /**
     * Whether it holds off coming in to its nest now, circling over its tree: it never lands on its mate (on the nest or in
     * its way in), with nothing for the chick itself it lets its mate bringing a hare home in first, and it never comes in
     * by a player too near where it would stand on the nest (BUGS 623, 2026-12-09: it came in, was flushed at once by its
     * perch's own shyness, and came in again, for good, its stick never placed). Judged where it stands on the nest, as
     * its perch judges it, so the two never disagree.
     */
    private boolean holdsOff() {
        return laneBusy() || waitsForDelivery() || nearestTooNear(standOn(e.nest)) != null;
    }

    /** With no hare itself, its mate brings one home: it lets him in first. */
    private boolean waitsForDelivery() {
        MartialEagleEntity mate = e.mateNow();
        return !e.carriesHare() && mate != null && mate.carriesHare() && e.nest != null && e.nest.equals(mate.nest);
    }

    /**
     * On her nest with her chick, she sees her mate coming home with a hare: she gives her call for food (a female's, as
     * the male brings it), then gets off the nest out of his way (two grown eagles and a chick do not fit in the cup) and
     * waits off it till he has dropped it and gone. True while she does.
     */
    private boolean makeRoom(byte d) {
        if (d == MartialEagleEntity.PERCH_CALL && roomCall) {
            if (!e.doingDone()) {
                return true;
            }
            roomCall = false;
            makingRoom = true;
            takeOff(null);                                  // out its way in, to wait off the nest
            return true;
        }
        MartialEagleEntity mate = e.mateNow();
        if (e.life().isMale() || mate == null || !mate.carriesHare() || mate.mind.phase != Phase.GOING_HOME
                || MartialEagleEntity.sittingDoing(d) || !chickIn()
                || mate.mind.waitSince < 0 && mate.position().distanceToSqr(Vec3.atCenterOf(e.nest)) > ROOM_SIGHT * ROOM_SIGHT
                || MartialEagleEntity.oneShot(d) && !e.doingDone() || e.doingFor() < MartialEagleEntity.BLEND) {
            return false;
        }
        roomCall = true;
        e.setDoing(MartialEagleEntity.PERCH_CALL);
        return true;
    }

    /** A hare lying on its nest as food (dropped by her mate), or null. */
    @Nullable
    private ScrubHareEntity nestFood() {
        return e.level().getEntitiesOfClass(ScrubHareEntity.class, new AABB(e.nest.above()).inflate(1.5, 1.0, 1.5),
                ScrubHareEntity::nestFood).stream().findFirst().orElse(null);
    }

    /** Its chick in its nest, or null. */
    @Nullable
    private MartialEagleChickEntity chickNow() {
        return e.level().getEntitiesOfClass(MartialEagleChickEntity.class, new AABB(e.nest.above()).inflate(1.5), Entity::isAlive)
                .stream().findFirst().orElse(null);
    }

    /**
     * On her nest with her chick and a hare her mate brought: she turns to the chick and feeds it {@link #BITES} bites,
     * each torn off the hare at her feet and passed beak to beak (the chick begging), eating from it herself (fed for the
     * day); the rest is gone after. True while she does.
     */
    private boolean feedChick(byte d) {
        if (e.life().isMale() || MartialEagleEntity.sittingDoing(d)) {
            return false;
        }
        ScrubHareEntity food = nestFood();
        MartialEagleChickEntity chick = chickNow();
        if (d == MartialEagleEntity.FEED_CHICK) {
            int t = e.clipTick();
            if (t == TEAR_TICK) {
                e.playSound(SoundEvents.GENERIC_EAT, 0.5F, 0.8F + e.getRandom().nextFloat() * 0.2F);
            } else if (t == TRANSFER_TICK && chick != null) {
                chick.morsel();
            }
            if (!e.doingDone()) {
                return true;
            }
            if (++bites >= BITES || food == null || chick == null) {
                bites = 0;
                if (food != null) {
                    food.eaten();                           // what is left of it is gone
                }
                e.fedDay = e.day();                         // (she ate from it as she fed: fed for today)
                e.setDoing(MartialEagleEntity.PERCH);
                preenAt = e.tickCount + MartialEagleEntity.BLEND + 20;   // cleaning up after the meal
                return true;
            }
        } else if (food == null || chick == null || MartialEagleEntity.oneShot(d) && !e.doingDone()
                || e.doingFor() < MartialEagleEntity.BLEND) {
            return false;
        }
        float want = EagleFlight.yawOf(chick.getX() - e.getX(), chick.getZ() - e.getZ());
        if (Math.abs(Mth.wrapDegrees(want - e.getYRot())) > 4.0F) {
            e.flight.placeAt(e.position(), Mth.approachDegrees(e.getYRot(), want, 8.0F));   // turned to her chick first
            if (d != MartialEagleEntity.PERCH) {
                e.setDoing(MartialEagleEntity.PERCH);
            }
            return true;
        }
        e.setDoing(MartialEagleEntity.FEED_CHICK);
        return true;
    }

    /** Whether she keeps to her nest now: a female whose nest has her egg or chick in it, or who is about to lay (once a second). */
    boolean keepsNest() {
        if (e.nest == null || e.leaving || e.life().isMale()) {
            return false;
        }
        if (e.tickCount >= nestCheckAt) {
            nestCheckAt = e.tickCount + 20;
            Level level = e.level();
            keeps = LandReady.at(level, e.nest) && level.getBlockState(e.nest).getBlock() instanceof com.antcolonies.savanna.block.EagleNestBlock
                    && (com.antcolonies.savanna.block.EagleEggBlock.egg(level, e.nest) || chickIn() || wantsToLay());
        }
        return keeps;
    }

    /**
     * Whether she would lay now: ready by her life file (its wait over, its season), her mate alive and near, her nest
     * lined with nothing in it but old shells, her fresh lining brought and no top-up of his on its way, and her last young
     * gone from home.
     */
    private boolean wantsToLay() {
        Level level = e.level();
        if (e.nest == null || e.leaving || e.life().isMale() || !e.life().readyToBreed() || roosting() || !LandReady.at(level, e.nest)
                || !com.antcolonies.savanna.block.EagleNestBlock.lined(level.getBlockState(e.nest))) {
            return false;
        }
        BlockState over = level.getBlockState(e.nest.above());
        boolean empty = over.isAir() || over.getBlock() instanceof com.antcolonies.savanna.block.EagleEggBlock
                && over.getValue(com.antcolonies.savanna.block.EagleEggBlock.LOOK) == com.antcolonies.savanna.block.EagleEggBlock.Look.HATCHED;
        MartialEagleEntity mate = e.mateNow();
        // (her fresh lining in, and his top-up brought or given up: he never comes home with a stick to her on her egg)
        return empty && e.relined && !chickIn() && mate != null && mate.mind.claim == 0 && !youngHome();
    }

    /** A young eagle of this nest still at home (round its tree within its range). */
    private boolean youngHome() {
        BlockPos n = e.nest;
        return !e.level().getEntitiesOfClass(MartialEagleEntity.class, new AABB(n).inflate(RANGE),
                o -> o != e && o.isAlive() && o.youngAtHome() && n.equals(o.nest)).isEmpty();
    }

    /** A chick in its nest. */
    private boolean chickIn() {
        return !e.level().getEntitiesOfClass(MartialEagleChickEntity.class, new AABB(e.nest.above()).inflate(1.5), Entity::isAlive).isEmpty();
    }

    /** Whether something stands over it: a crown (it flies level out from under it before it climbs). */
    private boolean underCrown() {
        return groundAt(e.getX(), e.getZ()) > e.getY() + 1.5;
    }

    /** Its nest's way in (looked at once each time it comes home, from the world: {@link #laneOf}), or null if it has none open. */
    @Nullable
    private NestLane.Lane nestLane() {
        if (e.nest == null) {
            return null;
        }
        if (!e.nest.equals(laneOf)) {
            if (!laneLand(e.level(), e.nest)) {
                return null;                                // (not judged with part of its land not loaded: none for now)
            }
            laneOf = e.nest;
            lane = lane(e.level(), e.nest);
            nestTop = treeTop(e.level(), e.nest);
            staging = null;
            inbound = false;
        }
        return lane;
    }

    /** The first open height over the highest thing within {@link #TREE_REACH} of a nest (its tree's top, sideways). */
    static double treeTop(Level level, BlockPos nest) {
        int top = nest.getY() + 1;
        for (int x = nest.getX() - TREE_REACH; x <= nest.getX() + TREE_REACH; x++) {
            for (int z = nest.getZ() - TREE_REACH; z <= nest.getZ() + TREE_REACH; z++) {
                if (LandReady.at(level, new BlockPos(x, nest.getY(), z))) {
                    top = Math.max(top, level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z));
                }
            }
        }
        return top;
    }

    /** Whether all the land a nest's way in is read from ({@link NestLane#REACH} round it) is loaded: only then is it judged. */
    static boolean laneLand(Level level, BlockPos nest) {
        int r = NestLane.REACH;
        return LandReady.round(level, nest, r);
    }

    /** A nest's way in, read from the world by the rule the nest was placed by ({@link NestLane}). */
    @Nullable
    static NestLane.Lane lane(Level level, BlockPos nest) {
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        return NestLane.find(new NestLane.Land() {
            @Override
            public boolean solid(int x, int y, int z) {
                p.set(x, y, z);
                return !LandReady.at(level, p) || !level.getBlockState(p).getCollisionShape(level, p).isEmpty();
            }

            @Override
            public boolean skyOver(int x, int y, int z) {
                return LandReady.at(level, p.set(x, y, z)) && level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z) <= y;
            }
        }, nest.getX(), nest.getY(), nest.getZ());
    }

    /**
     * Home to her nest under the crown: one smooth planned flight to its line-up point outside the crown, coming in along
     * its open side ({@link NestLane#lineUp}); with none clear from here, over the tree's top to its staging point
     * ({@link #staging}), circling there till one is.
     */
    private void homeToNest(NestLane.Lane lane) {
        Vec3 lineUp = NestLane.lineUp(e.nest, lane);
        boolean wait = holdsOff();
        if (!wait) {
            waitSince = -1;
        } else if (waitSince < 0) {
            waitSince = e.tickCount;
        } else if (e.load() != MartialEagleEntity.LOAD_NONE
                && e.tickCount - waitSince > (e.carriesHare() ? 2 * WAIT_MOST : WAIT_MOST)) {
            ScrubHareEntity h = e.carriedHare();
            if (h != null) {
                h.letFall();
                com.antcolonies.savanna.SavannaMod.LOGGER.info("[eagle] {} waited too long to bring its hare in to {}: let it fall",
                        e.getId(), e.nest.toShortString());
            }
            e.carry(null);                                  // waited too long: its load let fall, its day goes on
            endTrip();
            buildRest = e.tickCount + NO_LOAD_REST;         // (and no load fetched for a while: not straight back to wait again)
            waitSince = -1;
            climb();
            return;
        }
        if (!wait && e.tickCount >= planAt) {
            planAt = e.tickCount + 10;
            if (e.flight.plan(lineUp, lane.way().scale(-HOME_CRUISE), HOME_CRUISE, false)) {
                nestLeg = 1;
                return;
            }
        }
        // over the tree's top to a point out past its staging point, then back over it toward the line-up point (so it comes
        // along its way in, a flight in then nearly straight), and round again
        Vec3 at = staging(lane, lineUp), way = lane.way();
        Vec3 out = at.add(way.scale(STAGING_RUN));
        double toOut = Math.hypot(e.getX() - out.x, e.getZ() - out.z), toAt = Math.hypot(e.getX() - at.x, e.getZ() - at.z);
        if (inbound ? toAt < 2.0 : toOut < 3.0) {
            inbound = !inbound;
        }
        e.flight.steer(inbound ? at : out, HOME_CRUISE, 4.0);
        bank(MartialEagleEntity.GLIDE_FAST);
    }

    /**
     * Off its nest under a crown, in planned flights only (each checked clear of blocks): out along its way in at its
     * lane's height to the line-up point (the way in is clear there, {@link NestLane}), then up to a point over its tree's
     * top on along that way, the nearest whose flight is clear; with none clear, on along its way at its lane's height a
     * few blocks if that is clear, and again; with that not clear either, it climbs as it would anywhere (logged).
     */
    private void leaveNest() {
        if (e.flight.planned()) {
            if (e.flight.follow()) {
                outLeg = outLeg == 1 ? 2 : 0;               // out from under the crown: now up; over the tree: free
                if (outLeg == 0) {
                    offNestY = Double.NaN;
                }
            }
            return;
        }
        NestLane.Lane lane = nestLane();
        if (lane == null) {
            outLeg = 0;
            offNestY = Double.NaN;
            return;
        }
        Vec3 way = lane.way();
        if (outLeg == 1) {
            Vec3 x = NestLane.lineUp(e.nest, lane);
            double out = Math.hypot(e.getX() - e.nest.getX() - 0.5, e.getZ() - e.nest.getZ() - 0.5);
            if (out >= lane.mouth() + NestLane.LINE_UP - 0.5) {
                outLeg = 2;
            } else if (!e.flight.plan(x, way.scale(FLAP_SPEED), FLAP_SPEED, false)) {
                e.flight.push(way.scale(FLAP_SPEED).add(0.0, Mth.clamp((offNestY - e.getY()) * 0.25, -0.02, 0.06), 0.0));
            }
            return;
        }
        if (planClimbOut(way)) {
            return;
        }
        Vec3 on = new Vec3(e.getX() + way.x * 4.0, offNestY, e.getZ() + way.z * 4.0);
        if (!e.flight.plan(on, way.scale(FLAP_SPEED), FLAP_SPEED, false)) {
            com.antcolonies.savanna.SavannaMod.LOGGER.info("[eagle] {} found no clear way up from its nest at {}", e.getId(), e.nest.toShortString());
            outLeg = 0;
            offNestY = Double.NaN;
        }
    }

    /** A planned climb from here up over its nest's tree's top on along its way out, the nearest that is clear: whether one is. */
    private boolean planClimbOut(Vec3 way) {
        double over = nestTop + OVER_TREE;
        double first = Math.max(8.0, 1.5 * Math.max(0.0, over - e.getY()));
        for (double k : new double[] {1.0, 1.5, 2.0, 3.0}) {
            double d = first * k;
            if (e.flight.plan(new Vec3(e.getX() + way.x * d, over, e.getZ() + way.z * d), way.scale(FLAP_SPEED), FLAP_SPEED, false)) {
                return true;
            }
        }
        return false;
    }

    /** Over its tree's top by this much (blocks, its feet over the first open height): room for its free flight's sink to settle. */
    static final double OVER_TREE = 3.0;
    /** It turns back toward its staging point from this far out past it along its way in (blocks). */
    static final double STAGING_RUN = 12.0;
    /** Coming in over its staging point (else out past it). */
    private boolean inbound;
    /** Its nest's tree is looked over this far round the nest (blocks). */
    static final int TREE_REACH = 16;

    /**
     * Where it circles to come in to its nest when no smooth flight to the line-up point is clear from where it is: over
     * the tree's top, out along its way in from the line-up point, the nearest from which a straight run down to the
     * line-up point is clear (else the farthest).
     */
    private Vec3 staging(NestLane.Lane lane, Vec3 lineUp) {
        if (staging == null) {
            Vec3 way = lane.way();
            double over = nestTop + OVER_TREE;
            double[] outs = {6.0, 10.0, 14.0, 20.0, 28.0};
            for (double d : outs) {
                staging = new Vec3(lineUp.x + way.x * d, over, lineUp.z + way.z * d);
                if (clearRun(staging, lineUp)) {
                    break;
                }
            }
        }
        return staging;
    }

    /** Whether its box is clear of blocks all along a straight run (looked at every half block). */
    private boolean clearRun(Vec3 from, Vec3 to) {
        double length = from.distanceTo(to);
        for (double d = 0.0; d <= length; d += 0.5) {
            if (!EagleFlight.clearAt(e.level(), e, from.add(to.subtract(from).scale(d / length)), false)) {
                return false;
            }
        }
        return true;
    }

    /** Lined up outside the crown: in along her nest's open side, level, slowing to her landing speed just off the cup. */
    private void glideIn() {
        nestLeg = 0;
        if (holdsOff()) {
            return;                                         // its mate in the way now, or a player near: it circles to come in again
        }
        NestLane.Lane lane = e.nest != null ? nestLane() : null;
        if (lane == null) {
            climb();
            return;
        }
        Vec3 target = standOn(e.nest), way = lane.way();
        Vec3 in = new Vec3(-way.x, -0.35, -way.z).normalize();
        Vec3 from = target.subtract(in.scale(LAND_REACH));
        if (e.flight.plan(from, way.scale(-LAND_SPEED), HOME_CRUISE, false)) {
            landAt = target;
            landOn = e.nest;
            landFrom = from;
            landWay = in;
            nestLeg = 2;
        } else {
            laneOf = null;                                  // something new in its way: looked at again next time
            climb();
        }
        // (a glide in that fails at the line-up point is outside the crown, the sky open over it: it climbs from there)
    }

    /**
     * Where it stands on what it lands on: on her nest, on the cup's floor beside its middle on her way in's side (the
     * egg's and the chick's place left to them); else its perch's top ({@link #spot}).
     */
    private Vec3 standOn(BlockPos on) {
        Vec3 at = on.equals(e.nest) && !(LandReady.at(e.level(), on) && e.level().getBlockState(on).getBlock() instanceof EagleNestBlock)
                ? new Vec3(on.getX() + 0.5, on.getY() + EagleNestBlock.floor(1), on.getZ() + 0.5)   // (its fork, where the first sticks go)
                : spot(e.level(), on);
        NestLane.Lane l = on.equals(e.nest) ? nestLane() : null;
        return l == null ? at : at.add(l.wayX() * BESIDE, 0.0, l.wayZ() * BESIDE);
    }

    // --- its tree and perch --------------------------------------------------------------------------------------------

    /** Its range's middle: its tree, else (an egg's eagle with no tree found yet) where it is. */
    private BlockPos home() {
        if (e.home == null) {
            BlockPos found = findPerch(e.level(), e.blockPosition(), TREE_LOOK);
            e.home = found != null ? found : e.blockPosition();
            if (found != null && e.perch == null) {
                e.perch = found;
            }
        }
        return e.home;
    }

    /**
     * Where it stands on a perch block: the middle of its top (a thin branch's own top), or, where the block is not whole
     * (a new acacia's limb block, its cubes off the middle), the middle of its highest box's top, the box nearest the
     * block's middle of those as high.
     */
    static Vec3 spot(Level level, BlockPos perch) {
        double top = 1.0;
        if (LandReady.at(level, perch) && level.getBlockState(perch).getBlock() instanceof com.antcolonies.savanna.block.EagleNestBlock) {
            // on a nest: the middle of the cup's floor (an eagle's own nest: beside it, standOn)
            return new Vec3(perch.getX() + 0.5, perch.getY() + com.antcolonies.savanna.block.EagleNestBlock.floor(level.getBlockState(perch)),
                    perch.getZ() + 0.5);
        }
        double x = 0.5, z = 0.5;
        if (LandReady.at(level, perch)) {
            var shape = level.getBlockState(perch).getCollisionShape(level, perch);
            if (!shape.isEmpty()) {
                top = shape.max(net.minecraft.core.Direction.Axis.Y);
                double best = Double.MAX_VALUE;
                for (var box : shape.toAabbs()) {
                    if (box.maxY < top - 1e-6) {
                        continue;
                    }
                    if (box.minX <= 0.5 && box.maxX >= 0.5 && box.minZ <= 0.5 && box.maxZ >= 0.5) {
                        x = 0.5;                            // a top over the middle: its middle, as ever
                        z = 0.5;
                        break;
                    }
                    double cx = (box.minX + box.maxX) / 2, cz = (box.minZ + box.maxZ) / 2;
                    double d = (cx - 0.5) * (cx - 0.5) + (cz - 0.5) * (cz - 0.5);
                    if (d < best) {
                        best = d;
                        x = cx;
                        z = cz;
                    }
                }
            }
        }
        return new Vec3(perch.getX() + x, perch.getY() + top, perch.getZ() + z);
    }

    /**
     * A tree's wood (a log, its bark-all-round wood, a branch; a new acacia's bare limb block) or leaves (a new acacia's
     * limb block in its leaves counts as leaves): vanilla's and the savanna trees' own.
     */
    static boolean wood(BlockState s) {
        if (s.getBlock() instanceof com.antcolonies.savanna.block.AcaciaLimbBlock) {
            return s.getValue(com.antcolonies.savanna.block.AcaciaLimbBlock.LEAF) == com.antcolonies.savanna.block.AcaciaLimbBlock.Leaf.NONE;
        }
        return s.is(BlockTags.LOGS) || s.is(com.antcolonies.savanna.registry.TreeBlocks.TREE_WOOD);
    }

    static boolean leaves(BlockState s) {
        return s.is(BlockTags.LEAVES) || s.is(com.antcolonies.savanna.registry.TreeBlocks.TREE_LEAVES)
                || s.getBlock() instanceof com.antcolonies.savanna.block.AcaciaLimbBlock
                        && s.getValue(com.antcolonies.savanna.block.AcaciaLimbBlock.LEAF) != com.antcolonies.savanna.block.AcaciaLimbBlock.Leaf.NONE;
    }

    /** Where it lands with no perch: the ground at its home. */
    private Vec3 groundSpot() {
        BlockPos h = home();
        return new Vec3(h.getX() + 0.5, groundAt(h.getX() + 0.5, h.getZ() + 0.5), h.getZ() + 0.5);
    }

    /** Whether a perch block still stands: a tree's log or leaves, open over it. */
    static boolean perchStands(Level level, BlockPos p) {
        if (!LandReady.at(level, p)) {
            return true;                                    // (not loaded: it cannot have changed)
        }
        BlockState s = level.getBlockState(p);
        return (wood(s) || leaves(s) || s.getBlock() instanceof com.antcolonies.savanna.block.EagleNestBlock)
                && level.getBlockState(p.above()).getCollisionShape(level, p.above()).isEmpty()
                && level.getBlockState(p.above(2)).getCollisionShape(level, p.above(2)).isEmpty();
    }

    /**
     * Its perch on the tree round {@code around}: the highest top open to the sky within {@code reach} of it (a log top
     * three blocks better than leaves: a bare branch end), at least {@link #PERCH_LOWEST} over the ground under it; null
     * when there is none.
     */
    @Nullable
    static BlockPos findPerch(Level level, BlockPos around, int reach) {
        return findPerch(level, around, reach, List.of());
    }

    /** The same, none within 2 blocks of the {@code taken} ones ({@link #takenPerches}). */
    @Nullable
    private static BlockPos findPerch(Level level, BlockPos around, int reach, List<BlockPos> taken) {
        BlockPos best = null;
        double bestScore = Double.NEGATIVE_INFINITY;
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (int dx = -reach; dx <= reach; dx++) {
            for (int dz = -reach; dz <= reach; dz++) {
                if (dx * dx + dz * dz > reach * reach) {
                    continue;
                }
                int x = around.getX() + dx, z = around.getZ() + dz;
                if (!LandReady.at(level, p.set(x, around.getY(), z))) {
                    continue;
                }
                int top = level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z) - 1;
                BlockState s = level.getBlockState(p.set(x, top, z));
                boolean log = wood(s);
                if (!log && !leaves(s)) {
                    continue;
                }
                int ground = top;
                while (ground > top - 48) {
                    BlockState under = level.getBlockState(p.set(x, ground - 1, z));
                    if (!under.isAir() && !wood(under) && !leaves(under) && !under.canBeReplaced()) {
                        break;
                    }
                    ground--;
                }
                if (top + 1 - ground < PERCH_LOWEST) {
                    continue;
                }
                double score = top + (log ? 3.0 : 0.0) - 0.05 * Math.sqrt(dx * dx + dz * dz);
                if (score > bestScore && !besideAny(taken, p.set(x, top, z))) {
                    bestScore = score;
                    best = new BlockPos(x, top, z);
                }
            }
        }
        return best;
    }

    /** The ground's height over a column (its top that stops a body, leaves and all), or its own height unloaded. */
    private double groundAt(double x, double z) {
        Level level = e.level();
        int bx = Mth.floor(x), bz = Mth.floor(z);
        if (!LandReady.at(level, new BlockPos(bx, (int) e.getY(), bz))) {
            return e.getY() - height;
        }
        return level.getHeight(Heightmap.Types.MOTION_BLOCKING, bx, bz);
    }

    // --- its day and its shyness ---------------------------------------------------------------------------------------

    /** Whether it roosts now (18:30 to 6:30). */
    private boolean roosting() {
        long t = e.dayTime();
        return t >= ROOST_FROM || t < ROOST_TO;
    }

    /** The nearest player too near this place, or null: within {@link #SHY} blocks, half that crouching; spectators never. */
    @Nullable
    private Player nearestTooNear(Vec3 at) {
        Player best = null;
        double bestD = Double.MAX_VALUE;
        for (Player p : e.level().players()) {
            if (!tooNear(p, at)) {
                continue;
            }
            double d = p.position().distanceToSqr(at);
            if (d < bestD) {
                bestD = d;
                best = p;
            }
        }
        return best;
    }

    static boolean tooNear(Player p, Vec3 at) {
        if (p.isSpectator() || !p.isAlive()) {
            return false;
        }
        double reach = p.isCrouching() ? SHY * 0.5 : SHY;
        return p.position().distanceToSqr(at) < reach * reach;
    }
}
