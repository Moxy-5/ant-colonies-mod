package com.antcolonies.savanna.animal;

import com.antcolonies.colony.LandReady;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import javax.annotation.Nullable;

import com.antcolonies.entity.body.Duets;
import com.antcolonies.savanna.block.bush.BushHides;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.util.LandRandomPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * The day the three prey insects share (2026-12-03, {@code docs/plans/tarantula-and-prey-game.md}): out in their own hours,
 * still in cover outside them; feeding at a spot until full ({@code feedTicks}), resting while full, then on to a spot it
 * has not eaten at lately (the last {@link #REMEMBERED}); nothing in sight, it goes looking. Its watch (every 4 ticks)
 * finds what comes within its kind's reach; its kind says what it does then (hunkers, stinks, flies off), and what it does
 * when touched; kept near too long, touched or hit, it runs. Its kind keeps its own clips, numbers and reactions.
 */
public abstract class PreyInsect extends SmallCreature {
    /** It does not go back to the last this many spots it ate at. */
    static final int REMEMBERED = 5;
    /** Its watch is looked at this often (ticks), and a danger is let go once past its reach this long (ticks). */
    static final int WATCH_EVERY = 4, CALM_AFTER = 20;
    /** Nothing in sight, it looks again after this long (ticks). */
    static final int LOOK_AGAIN = 100;
    /**
     * A kind that hides in bushes looks this far for a grown bush with room (blocks; my pick: the cricket walks it in about
     * a minute and a quarter, and a woodland clump or a raisin bush clump is mostly within it of the grass round it).
     */
    static final int BUSH_REACH = 16;
    /** While it hides in a bush it looks this often that the bush still stands (ticks: burned, broken). */
    static final int BUSH_CHECK = 20;

    /** What it watches now (null: nothing), how long it has been near, and until when it runs (its tick) from where. */
    @Nullable
    Entity danger;
    int dangerGoneFor, nearFor, fleeUntil;
    @Nullable
    Vec3 fleeFrom;
    /** The spots it ate at lately, newest first, and until when it is full (its tick). */
    final Deque<BlockPos> ate = new ArrayDeque<>();
    /** Food spots (and the places of remains) it found no way to, passed over till its hours end. */
    private final java.util.Set<BlockPos> noWay = new java.util.HashSet<>();
    int fullUntil;
    /** Where it hides outside its hours (found once for each time out): its block, and the very place it sits. */
    @Nullable
    BlockPos hide;
    @Nullable
    Vec3 hideAt;
    /** The bush it hides in (its root block; null: none), which of its roosts, and the climb up to it ({@link BushHides#climbs}). */
    @Nullable
    BlockPos hideBush;
    int hidePlace;
    @Nullable
    List<Vec3> hideLine;
    /** Its climb up into its bush, its sit there and its way back down (null: on the ground). */
    @Nullable
    BushClimb climb;

    protected PreyInsect(EntityType<? extends PreyInsect> type, Level level) {
        super(type, level);
    }

    // --- what each kind says ------------------------------------------------------------------------------------------

    /** Whether it is out now (its hours, its weather). */
    protected abstract boolean outNow();

    /** Whether it feeds standing at this spot (the block it stands in). */
    protected abstract boolean foodAt(BlockPos p, BlockState s);

    /** How far it looks for food (blocks). */
    protected abstract int foodReach();

    /** Its feeding clip's doing, how long a meal at one spot lasts and how long it rests full after (ticks). */
    protected abstract byte feedDoing();

    /** Whether it is so taken up with a doing of its kind's own that the spider can take it unaware (the field cricket singing). */
    protected boolean absorbed() {
        return false;
    }

    protected abstract int feedTicks();

    protected abstract int fullTicks();

    /** How near this may come before it reacts (blocks; 0: it does not mind it). */
    protected abstract double dangerReach(Entity e);

    /** Nearer than this (blocks, centre to the near side of the other's box) it is touched. */
    protected abstract double touchReach();

    /** Its hunker's doing (its defence standing its ground). */
    protected abstract byte hunkerDoing();

    /** Kept near this long while hunkered (ticks), it runs; and how far (blocks). */
    protected abstract int keptNearTicks();

    protected abstract int fleeFar();

    /** The gait it runs on (the locust has only its walk). */
    protected String fleeGait() {
        return "walk_fast";
    }

    /** Its hunker begins (a stink's first puff). */
    protected void hunkerStarted(Entity danger) {
    }

    /** Each tick hunkered (the stink's puffs). */
    protected void hunkering(Entity danger) {
    }

    /** Touched or hit (a squirt of blood, a nip). */
    protected void touched(@Nullable Entity by) {
    }

    /** Its own answer to a danger in place of the hunker (the beetle flies off); true when it took it. */
    protected boolean startled(Entity danger) {
        return false;
    }

    /** Something living it feeds at instead of a spot (the cricket at remains), or null. */
    @Nullable
    protected Entity foodEntity() {
        return null;
    }

    /** Goes to a spot (the beetle may fly); false when it cannot. */
    protected boolean goTo(BlockPos spot) {
        return go(spot.getX() + 0.5, spot.getY(), spot.getZ() + 0.5, pace("walk"));
    }

    // --- where it hides -----------------------------------------------------------------------------------------------

    /**
     * Where it hides now: a free roost up in the nearest grown bush within {@link #BUSH_REACH} (a kind that hides in
     * bushes, {@link #hidesInBushes}; it goes first to its climb's foot), else the nearest cover within 6 blocks, else
     * where it stands.
     */
    void pickHide() {
        hideBush = null;
        hideLine = null;
        if (hidesInBushes() && pickBush()) {
            return;
        }
        BlockPos cover = hideSpot();
        hide = cover != null ? cover : blockPosition();
        hideAt = Vec3.atBottomCenterOf(hide);
    }

    /**
     * A free roost in the nearest grown bush within reach, claimed (its {@link #hideBush}); false when there is none. A
     * roost is taken while another insect sits there or is on its way to it: so never more than {@link BushHides#PLACES}
     * to a bush.
     */
    private boolean pickBush() {
        BlockPos at = blockPosition();
        Map<BlockPos, Integer> taken = new HashMap<>();
        // (a claimer may be a reach beyond the bush on its far side)
        for (PreyInsect o : level().getEntitiesOfClass(PreyInsect.class, new AABB(at).inflate(2 * BUSH_REACH + 2),
                o -> o != this && o.hideBush != null)) {
            taken.merge(o.hideBush, 1 << o.hidePlace, (a, b) -> a | b);
        }
        BlockPos best = null;
        List<List<Vec3>> bestClimbs = List.of();
        double bestD = BUSH_REACH * BUSH_REACH + 1;
        for (BlockPos p : BlockPos.betweenClosed(at.offset(-BUSH_REACH, -2, -BUSH_REACH), at.offset(BUSH_REACH, 2, BUSH_REACH))) {
            double d = p.distSqr(at);
            if (d >= bestD || !LandReady.at(level(), p)) {
                continue;
            }
            BlockState s = level().getBlockState(p);
            if (!BushHides.shelters(s)) {
                continue;
            }
            List<List<Vec3>> climbs = BushHides.climbs(p, s);
            if (taken.getOrDefault(p, 0) == (1 << climbs.size()) - 1) {
                continue;                               // (full, or no roost at all)
            }
            best = p.immutable();
            bestClimbs = climbs;
            bestD = d;
        }
        if (best == null) {
            return false;
        }
        int mask = taken.getOrDefault(best, 0), pick = -1;
        double pickD = Double.MAX_VALUE;
        for (int i = 0; i < bestClimbs.size(); i++) {
            Vec3 v = bestClimbs.get(i).getFirst();
            double d = (v.x - getX()) * (v.x - getX()) + (v.z - getZ()) * (v.z - getZ());
            if ((mask & 1 << i) == 0 && d < pickD) {
                pick = i;
                pickD = d;
            }
        }
        hideBush = best;
        hidePlace = pick;
        hideLine = bestClimbs.get(pick);
        hideAt = hideLine.getFirst();
        hide = BlockPos.containing(hideAt);
        return true;
    }

    /** Whether it is up in a bush (or on its way up or down; both sides). */
    public boolean inBush() {
        return onPlant();
    }

    /**
     * Its climb a tick on (from its day rest, every tick: else the game's gravity takes it down): turned and moved along
     * its line, set there, its body drawn pitched to the line; back on the ground, off its line.
     */
    void climbTick() {
        if (climb == null) {
            return;
        }
        climb.tick(pace("walk") / 20.0 * getScale());
        if (climb.stage() == BushClimb.Stage.DONE) {
            climb = null;
            plantPose(0.0F, PLANT_OFF);
            return;
        }
        Vec3 p = climb.at();
        placement.place(p.x, p.y, p.z, climb.yaw());
        plantPose(climb.pitch(), climb.moving() ? PLANT_CLIMBING : PLANT_SITTING);
    }

    /** Off its bush at once (hit, its bush gone, led away): it lets go and falls to the ground. */
    void dropOff() {
        if (climb != null) {
            climb = null;
            plantPose(0.0F, PLANT_OFF);
        }
    }

    /** For tests: where it sits up in its bush (null: not roosted). */
    @Nullable
    public Vec3 roostedForTests() {
        return climb != null && climb.stage() == BushClimb.Stage.ROOSTED ? climb.at() : null;
    }

    /** On its way to where it hides: a bush's climb on foot to its very foot, else its kind's way to its cover. */
    private boolean goToHide() {
        return hideBush != null ? go(hideAt.x, hideAt.y, hideAt.z, pace("walk")) : goTo(hide);
    }

    /** Whether it hides under a bush now (for tests). */
    @Nullable
    public BlockPos hideBushForTests() {
        return hideBush;
    }

    /** Whether it is on its way by its own means (a flight), so its mind waits. */
    protected boolean busy() {
        return false;
    }

    /** Feeding at a spot it faces this (a trunk beside it), or null to keep its heading. */
    @Nullable
    protected Vec3 faceAt(BlockPos spot) {
        return null;
    }

    /** Where it hides outside its hours, or null (it stays where it is): a plant near it (the rhinoceros beetle by dead wood). */
    @Nullable
    protected BlockPos hideSpot() {
        return coverNear(6);
    }

    /** Each tick it is at its hiding spot outside its hours: still (the rhinoceros beetle digs itself in). */
    protected void atCover(BlockPos spot) {
        if (doing() != CALM) {
            setDoing(CALM);
        }
    }

    // --- its watch ----------------------------------------------------------------------------------------------------

    /**
     * An animal moving slower than this is not noticed (blocks a tick: 0.2 blocks a second): standing still or creeping,
     * it is not seen (the hunt plan's part A, docs/plans/spider-hunt.md; my pick: the spider walks at 0.31 and creeps at
     * about 0.12). A rule of the insects', not the spider's, so any hunter that creeps later goes unnoticed the same way.
     * Big animals were seen from 0.4 a second; now from this, as the spider (one rule). Players are seen as before.
     */
    static final double SEEN_MOVING = 0.2 / 20.0;

    /** Whether this is a thing an insect minds: a player (not a spectator), or the spider or a big animal on the move. */
    static boolean minds(Entity e) {
        if (!e.isAlive() || e.isInvisible()) {
            return false;
        }
        if (e instanceof Player p) {
            return !p.isSpectator();
        }
        boolean hunter = e instanceof KingBaboonSpiderEntity;
        boolean big = e instanceof LivingEntity && !(e instanceof SmallCreature) && e.getBbWidth() >= 0.8F;
        return (hunter || big) && moving(e);
    }

    /** Whether it moved faster than {@link #SEEN_MOVING} over its last tick (on its own legs or on a block move). */
    static boolean moving(Entity e) {
        double dx = e.getX() - e.xo, dy = e.getY() - e.yo, dz = e.getZ() - e.zo;
        return dx * dx + dy * dy + dz * dz > SEEN_MOVING * SEEN_MOVING;
    }

    /** For tests: what it watches now (null: nothing). */
    @Nullable
    public Entity dangerForTests() {
        return danger;
    }

    /** Its watch: the nearest thing within its reach (one already watched is held while within one and a half reaches). */
    void watch() {
        Entity nearest = null;
        double best = Double.MAX_VALUE;
        for (Entity e : level().getEntities(this, getBoundingBox().inflate(4.0, 2.0, 4.0), PreyInsect::minds)) {
            double reach = dangerReach(e);
            if (reach <= 0) {
                continue;
            }
            double d = distanceTo(e);
            if ((d < reach || e == danger && d < reach * 1.5) && d / reach < best) {
                best = d / reach;
                nearest = e;
            }
        }
        if (nearest != null) {
            if (nearest != danger) {
                nearFor = 0;
            }
            danger = nearest;
            dangerGoneFor = 0;
        } else if (danger != null) {
            dangerGoneFor += WATCH_EVERY;
            if (dangerGoneFor >= CALM_AFTER) {
                danger = null;
                nearFor = 0;
            }
        }
    }

    public boolean fleeing() {
        return tickCount < fleeUntil;
    }

    /** A place to run to with no way there costs this much of its running time (ticks), so it tries only a few. */
    static final int FLEE_TRY = 20;

    /** Runs from this place (and gives up the spot it was on, {@link #leaveSpot}). */
    void flee(Vec3 from) {
        fleeFrom = from;
        fleeUntil = tickCount + 100;
        leaveSpot();
        halt();
    }

    /**
     * Scared off the spot it stands on, it gives it up for a while as if it had eaten there (one of its last
     * {@link #REMEMBERED}): it does not go straight back to the danger.
     */
    void leaveSpot() {
        BlockPos here = blockPosition().immutable();
        if (!ate.contains(here)) {
            ate.addFirst(here);
            while (ate.size() > REMEMBERED) {
                ate.removeLast();
            }
        }
    }

    /** For tests: whether it has given up this spot for now. */
    public boolean leftForTests(BlockPos spot) {
        return ate.contains(spot);
    }

    /** Whether this is within its touch (centre to the near side of the other's box). */
    boolean touches(Entity e) {
        return distanceTo(e) - e.getBbWidth() / 2 <= touchReach();
    }

    @Override
    protected void hurtBy(DamageSource source) {
        dropOff();                                      // (hit up in a bush, it lets go and drops)
        Entity by = source.getEntity();
        touched(by);
        flee(by != null ? by.position() : source.getSourcePosition() != null ? source.getSourcePosition() : position());
    }

    // --- driver ants --------------------------------------------------------------------------------------------------

    @Override
    protected void gripStarts() {
        super.gripStarts();
        leaveSpot();
    }

    @Override
    protected void tornLoose(Vec3 from) {
        flee(from);
    }

    // --- taken by the spider (the hunt plan's part C) ------------------------------------------------------------------

    /** How far into its duet's clips it got (ticks), and the tick its clips end limp at (its duet's {@code dead} beat). */
    private int duetAt = -1, limpAt = Integer.MAX_VALUE;

    /**
     * Its part in the spider's catch: its kind's answer at the clips' beats ({@link #duetBeat}); at the end dead in the
     * spider's jaws; cut short before it went limp, alive, it runs from the spider (after it, it dies where it is).
     */
    @Override
    protected void duetTick(Duets.Step step, @javax.annotation.Nullable Duets.Beat beat) {
        if (step == Duets.Step.ON) {
            danger = null;
            fleeUntil = 0;
            Duets.Duet d = duet().duet();
            duetAt = duet().clipTick();
            limpAt = Integer.MAX_VALUE;
            for (Duets.Beat b : d == null ? java.util.List.<Duets.Beat>of() : d.beats()) {
                if (b.name().equals("dead")) {
                    limpAt = b.tick();
                }
            }
            if (beat != null) {
                duetBeat(beat.name());
            }
            return;
        }
        Entity by = level().getEntity(duetPartner);
        // (a catch with no dead beat lets its prey go alive at its end: the shield bug spat out at its stink)
        boolean limp = limpAt != Integer.MAX_VALUE && (step == Duets.Step.DONE || duetAt >= limpAt);
        boolean played = step == Duets.Step.DONE;
        duetAt = -1;
        limpAt = Integer.MAX_VALUE;
        if (!limp && played) {
            letGo(by != null ? by.position() : position());
        } else if (!limp) {
            flee(by != null ? by.position() : position());   // let go alive: it runs
        } else if (played && by instanceof SmallCreature hunter && hunter.isAlive()) {
            killedBy(hunter);
        } else {
            setHealth(0.0F);
            die(damageSources().generic());              // its hunter gone, or cut short: it dies where it lies
        }
    }

    /** A catch played to its end that lets it go alive (spat out): it runs from where its hunter is (its kind may first right itself). */
    protected void letGo(Vec3 from) {
        flee(from);
    }

    /** Its answer at a beat of the catch (the bite: its cry). */
    protected void duetBeat(String beat) {
        if (beat.equals("bite")) {
            playSound(getHurtSound(damageSources().generic()), getSoundVolume(), getVoicePitch());
        }
    }

    @Override
    public void tick() {
        super.tick();
        // (up in a bush it keeps still and hidden, whatever comes near: only a hit drops it out)
        if (!level().isClientSide && free() && climb == null && (tickCount + getId()) % WATCH_EVERY == 0) {
            watch();
        }
    }

    /** Whether it may eat at this spot now: food, not one of its last spots, its feet on firm ground. */
    boolean freshFood(BlockPos p) {
        if (ate.contains(p) || noWay.contains(p) || !LandReady.at(level(), p)) {
            return false;
        }
        BlockState s = level().getBlockState(p);
        return foodAt(p, s) && level().getBlockState(p.below()).isFaceSturdy(level(), p.below(), Direction.UP);
    }

    /** The nearest fresh food spot within its reach (its level and one up or down), or null. */
    @Nullable
    BlockPos foodNear() {
        BlockPos at = blockPosition();
        int r = foodReach();
        BlockPos best = null;
        double bestD = Double.MAX_VALUE;
        for (BlockPos p : BlockPos.betweenClosed(at.offset(-r, -2, -r), at.offset(r, 2, r))) {
            double d = p.distSqr(at) + spotCost(p);
            if (d < bestD && freshFood(p)) {
                bestD = d;
                best = p.immutable();
            }
        }
        return best;
    }

    /** What a spot costs it beside its distance (squared blocks; the shield bug likes one near its own kind). */
    protected double spotCost(BlockPos p) {
        return 0.0;
    }

    // --- in the world (docs/plans/spiders-in-the-world.md, step 1) ------------------------------------------------------

    /**
     * Kept within this many blocks of a player, gone past it at once (its group's removal distance too,
     * {@link com.antcolonies.savanna.registry.SavannaMobCategories#savannaInsect}): one number, so the spawner puts them only
     * 24 to 64 blocks from a player and none is taken away now and then while near (a stalk takes a minute or two).
     */
    public static final double KEEP_NEAR = 64.0;

    /**
     * Where the world's spawner may put one (with the quiet-savanna gate round it, {@code SavannaEvents}): inside a plant it
     * hides in ({@link SmallCreature#cover}: grass, a fern, a dead bush, a dry tuft, a flower) on firm ground, at the
     * ground's top, never in water. So it comes where it belongs, already in cover. Eggs and commands are not asked.
     */
    public static boolean canSpawn(EntityType<? extends PreyInsect> type, net.minecraft.world.level.LevelAccessor level,
            net.minecraft.world.entity.MobSpawnType reason, BlockPos pos, net.minecraft.util.RandomSource random) {
        BlockPos below = pos.below();
        return cover(level.getBlockState(pos)) && level.getFluidState(pos).isEmpty() && level.getFluidState(below).isEmpty()
                && level.getBlockState(below).isFaceSturdy(level, below, Direction.UP);
    }

    /**
     * Gone once no player is within {@link #KEEP_NEAR} blocks; kept while named, led (a test or the film camera), caught
     * or held in a hunter's jaws (alive or dead, and while it waits for its hunter to find it again after a load).
     */
    @Override
    public boolean removeWhenFarAway(double distanceToClosestPlayer) {
        return distanceToClosestPlayer > KEEP_NEAR * KEEP_NEAR && !hasCustomName() && !led && !held() && !awaitHolder
                && !duet().on();
    }

    // --- its mind -----------------------------------------------------------------------------------------------------

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(1, new AlarmGoal(this));
        goalSelector.addGoal(2, new RestGoal(this));
        goalSelector.addGoal(3, new FeedGoal(this));
    }

    /** Running, or its kind's answer to a danger near: by default its hunker, touched or kept near too long it runs. */
    static final class AlarmGoal extends Goal {
        private final PreyInsect b;

        AlarmGoal(PreyInsect b) {
            this.b = b;
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        /** Its counts are in ticks: it runs every tick (Minecraft runs a goal every other tick unless it asks). */
        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public boolean canUse() {
            return b.free() && !b.busy() && b.climb == null && (b.fleeing() || b.danger != null);
        }

        @Override
        public void start() {
            b.halt();
        }

        @Override
        public void tick() {
            if (b.busy()) {
                return;
            }
            if (b.fleeing()) {
                if (b.doing() != CALM) {
                    b.setDoing(CALM);
                    return;
                }
                if (!b.onTheWay()) {
                    Vec3 away = b.fleeFrom == null ? null : LandRandomPos.getPosAway(b, b.fleeFar(), 2, b.fleeFrom);
                    if (away == null) {
                        b.fleeUntil = b.tickCount;       // nowhere to go: it stands its ground
                    } else if (!b.go(away.x, away.y, away.z, b.pace(b.fleeGait()))) {
                        b.fleeUntil -= FLEE_TRY;         // no way there (a fence): another place, a few tries
                    }
                }
                return;
            }
            Entity d = b.danger;
            if (d == null) {
                return;
            }
            if (b.startled(d)) {
                return;
            }
            b.halt();
            b.face(d.getX(), d.getZ());
            if (b.doing() != b.hunkerDoing()) {
                b.setDoing(b.hunkerDoing());
                b.hunkerStarted(d);
            }
            b.hunkering(d);
            b.nearFor++;
            if (b.touches(d)) {
                b.touched(d);
                b.flee(d.position());
            } else if (b.nearFor >= b.keptNearTicks()) {
                b.flee(d.position());
            }
        }

        @Override
        public void stop() {
            b.halt();
            if (b.doing() == b.hunkerDoing()) {
                b.setDoing(CALM);
            }
        }
    }

    /**
     * Outside its hours: still in cover near it (up in a bush, in grass; where it is when there is none). Up in a bush when
     * its hours come, it climbs down first (the goal holds on till it is down).
     */
    static final class RestGoal extends Goal {
        private final PreyInsect b;
        private int bushCheck;

        RestGoal(PreyInsect b) {
            this.b = b;
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        /** Its counts are in ticks: it runs every tick (Minecraft runs a goal every other tick unless it asks). */
        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public boolean canUse() {
            return b.free() && !b.busy() && !b.outNow();
        }

        @Override
        public boolean canContinueToUse() {
            return canUse() || b.climb != null && b.free() && !b.busy();
        }

        @Override
        public void start() {
            b.noWay.clear();                             // (by its next hours a gate may stand open)
            b.pickHide();
            bushCheck = 0;
        }

        @Override
        public void tick() {
            if (b.busy()) {
                return;
            }
            if (b.hideBush != null && ++bushCheck >= BUSH_CHECK) {
                bushCheck = 0;
                if (!BushHides.shelters(b.level().getBlockState(b.hideBush))) {
                    b.dropOff();                         // its bush burned or gone: down, and somewhere else
                    b.halt();
                    if (b.outNow()) {
                        b.hideBush = null;
                        return;
                    }
                    b.pickHide();
                }
            }
            if (b.climb != null) {
                if (b.outNow()) {
                    b.climb.down();                      // its hours: back down, head first
                }
                b.climbTick();
                return;
            }
            if (b.outNow()) {
                return;                                  // (down: the goal ends)
            }
            Vec3 spot = b.hideAt;
            double dx = spot.x - b.getX(), dz = spot.z - b.getZ();
            if (dx * dx + dz * dz > 0.3 * 0.3 || Math.abs(spot.y - b.getY()) >= 1.0) {
                if (b.doing() != CALM) {
                    b.setDoing(CALM);
                    return;
                }
                // (its kind's way there: on foot, or a flier's leap over a far way; 2026-12-08)
                if (!b.onTheWay() && !b.goToHide()) {
                    if (b.hideBush != null) {
                        b.hideBush = null;               // no way to its bush: cover near instead
                        b.hideLine = null;
                        BlockPos cover = b.hideSpot();
                        b.hide = cover != null ? cover : b.blockPosition();
                    } else {
                        b.hide = b.blockPosition();      // no way to its cover: it stays where it is
                    }
                    b.hideAt = Vec3.atBottomCenterOf(b.hide);
                }
                return;
            }
            b.halt();
            if (b.hideLine != null) {
                if (b.doing() != CALM) {
                    b.setDoing(CALM);
                }
                b.climb = new BushClimb(b.hideLine, b.position(), b.getYRot());   // at its climb's foot: up it goes
                b.climbTick();
            } else {
                b.atCover(b.hide);
            }
        }

        @Override
        public void stop() {
            b.halt();
            b.dropOff();
            b.hide = null;
            b.hideAt = null;
            b.hideBush = null;
            b.hideLine = null;
        }
    }

    /** In its hours: to a fresh food spot, a meal there, a rest while full; nothing in sight, it goes looking. */
    static final class FeedGoal extends Goal {
        private final PreyInsect b;
        @Nullable
        private BlockPos spot;
        @Nullable
        private Entity at;
        private int fedFor, lookAt;

        FeedGoal(PreyInsect b) {
            this.b = b;
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        /** Its counts are in ticks: it runs every tick (Minecraft runs a goal every other tick unless it asks). */
        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public boolean canUse() {
            return b.free() && b.outNow();
        }

        @Override
        public void start() {
            spot = null;
            at = null;
            fedFor = 0;
        }

        @Override
        public void tick() {
            if (b.busy()) {
                if (spot == null && at == null) {
                    // its look round waits for its feet: a flier's search flight took the whole wait, so it flew
                    // again the tick it landed (the beetle's film, 2026-12-08)
                    lookAt = Math.max(lookAt, b.tickCount + LOOK_AGAIN);
                }
                return;
            }
            if (b.tickCount < b.fullUntil) {
                b.halt();                                // full: a rest
                if (b.doing() != CALM) {
                    b.setDoing(CALM);
                }
                return;
            }
            if (spot == null && at == null) {
                if (b.tickCount < lookAt) {
                    return;
                }
                at = b.foodEntity();
                if (at != null && b.noWay.contains(at.blockPosition())) {
                    at = null;
                }
                spot = at == null ? b.foodNear() : null;
                fedFor = 0;
                if (spot == null && at == null) {
                    // nothing in sight: it goes looking a few blocks off
                    lookAt = b.tickCount + LOOK_AGAIN;
                    Vec3 to = LandRandomPos.getPos(b, 6, 2);
                    if (to != null) {
                        b.goTo(BlockPos.containing(to));
                    }
                    return;
                }
            }
            if (at != null && (!at.isAlive() || at instanceof RemainsEntity r && r.bitesLeft() <= 0 || b.distanceTo(at) > b.foodReach() * 1.5)) {
                at = null;
                return;
            }
            Vec3 there = at != null ? at.position() : Vec3.atBottomCenterOf(spot);
            double dx = there.x - b.getX(), dz = there.z - b.getZ();
            double near = at != null ? at.getBbWidth() / 2 + b.getBbWidth() / 2 + 0.1 : 0.3;
            if (dx * dx + dz * dz > near * near || Math.abs(there.y - b.getY()) >= 1.0) {
                if (b.doing() != CALM) {
                    b.setDoing(CALM);
                    return;
                }
                if (spot != null && !b.freshFood(spot)) {
                    spot = null;                         // gone (trampled, cut)
                    return;
                }
                if (!b.onTheWay() && !b.goTo(spot != null ? spot : BlockPos.containing(there))) {
                    // no way there: given up (not among its few last meals: a fenced garden holds more plants than those)
                    b.noWay.add(spot != null ? spot : at.blockPosition());
                    spot = null;
                    at = null;
                    lookAt = b.tickCount + 20;
                }
                return;
            }
            b.halt();
            Vec3 face = at != null ? at.position() : b.faceAt(spot);
            if (face != null && !b.facing(face.x, face.z, 10.0)) {
                b.face(face.x, face.z);
                return;
            }
            b.setDoing(b.feedDoing());
            if (++fedFor >= b.feedTicks()) {
                // full: this spot remembered, a rest; at remains its meal is a bite of them (2026-12-04: it stood at them
                // and took nothing, so a spider's bolus never went)
                if (at instanceof RemainsEntity r) {
                    r.bite(b);
                }
                if (spot != null) {
                    b.ate.addFirst(spot);
                    while (b.ate.size() > REMEMBERED) {
                        b.ate.removeLast();
                    }
                }
                b.fullUntil = b.tickCount + b.fullTicks();
                spot = null;
                at = null;
                b.setDoing(CALM);
            }
        }

        @Override
        public void stop() {
            if (b.doing() == b.feedDoing()) {
                b.setDoing(CALM);
            }
            spot = null;
            at = null;
            if (!b.busy()) {
                b.halt();
            }
        }
    }

    @Override
    protected String aboutMore() {
        return ", danger " + (danger == null ? "-" : danger.getName().getString() + " at " + String.format("%.2f", distanceTo(danger)))
                + ", fleeing " + fleeing() + ", full " + (tickCount < fullUntil) + ", ate " + ate.size() + ", out " + outNow()
                + (hideBush == null ? "" : ", hides in the bush at " + hideBush.toShortString() + " roost " + hidePlace
                        + (climb == null ? "" : " (" + climb.stage().name().toLowerCase(java.util.Locale.ROOT) + ")"));
    }

    @Override
    public void filmFacts(java.util.Map<String, Object> out) {
        super.filmFacts(out);
        out.put("danger", danger == null ? "" : danger.getType().toShortString() + " " + danger.getId());
        out.put("fleeing", fleeing());
    }
}
