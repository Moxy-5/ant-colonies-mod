package com.antcolonies.savanna.colony;

import com.antcolonies.colony.LandReady;
import com.antcolonies.colony.Colony;
import com.antcolonies.colony.ColonyManager;
import com.antcolonies.colony.ForagingHoles;
import com.antcolonies.colony.NestPlan;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import org.jetbrains.annotations.Nullable;

import com.antcolonies.entity.AbstractAntEntity;
import com.antcolonies.fight.Fights;
import com.antcolonies.savanna.entity.TermiteSoldierEntity;
import com.antcolonies.savanna.entity.TermiteSoldierEntity.Rank;

import com.antcolonies.savanna.species.SavannaNumbers;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * The colony's alarm (species with {@code alarm} in their profile: termites). The termite alarm rework, step 3
 * (2026-11-12, {@code docs/plans/termite-alarm-rework.md}): the alarm is local. It keeps a short list of
 * <b>troubles</b>: a place, what kind it is, and a strength that fades on its own. Real Macrotermes soldiers that feel
 * trouble drum their heads on the ground; soldiers near drum back and walk toward it, so the alarm runs along the
 * gallery at about 1.3 m a second (43.3 blocks a second at the mod's scale) and fades with distance, the workers there run deeper, and the rest of the colony
 * carries on (Hager and Kirchner 2013).
 * <ul>
 * <li><b>Kinds</b> ({@link Kind}): something <i>felt</i> (a player sprinting or jumping on the mound), a <i>foe</i> (a
 * member hurt by something, an enemy at a forager outside or at an open way out), a <i>breach</i> (a player breaks a
 * block of the mound or a wall of the nest, a raider bites a gallery open).</li>
 * <li><b>Strength</b> is how far (blocks) the trouble is felt now: it starts at the kind's number in the species file
 * and shrinks by {@code fade_per_second} from the last thing that fed it; at nothing the trouble is over. Something
 * new within {@code merge_within} blocks feeds the trouble that is there (a foe's trouble follows the foe; a breach
 * stays where the wall was broken).</li>
 * <li><b>Soldiers</b>: the drumming runs out from the trouble at {@code drum_speed} blocks a second as far as its
 * strength; a soldier it reaches drums a moment and comes ({@link #listen}), near ones first, far ones later, none past
 * its reach. At something felt they come to the nest cells nearest it and drum once; at a foe or a breach they take
 * places round it facing out, a major in the opening itself, and bite what comes near ({@link #taskFor},
 * {@code DefendGoal}). Soldiers kept as numbers in the nest come out when the drumming reaches the nest
 * ({@link #reachesNest}).</li>
 * <li><b>Workers</b>: only where a foe or a breach is felt ({@link #keepsIn}) the foragers go in, no food is fetched
 * and the holes are shut behind them ({@link #keepsShut}); everywhere else the colony forages on.</li>
 * </ul>
 * Gone with the rework: the four levels and their calm times, "everyone in" for the whole colony, the footsteps'
 * two lookers, the raid mode beside the player mode, the waves' tenth, the soldier boost after repeated break-ins
 * (a colony short of soldiers raises more anyway, {@link Soldiers#rankForNewNymph}).
 *
 * <p>Nothing is saved: a trouble lasts a minute or two.
 */
public class Alarm {
    /** What a trouble is: its strength at the start comes from the species file ({@link SavannaNumbers.AlarmNumbers}). */
    public enum Kind {
        /** Felt through the ground (footsteps on the mound): the soldiers near come to look and drum; the workers carry on. */
        FELT,
        /** A member hurt, or an enemy at the foragers or at an open way out. */
        FOE,
        /** A wall broken: the mound, the nest, a gallery's cover. */
        BREACH
    }

    /**
     * What a soldier is to do about a trouble: stand in {@code cell} (at {@code spot} in it, if said) facing
     * {@code facing}, drumming once on arrival if asked. {@code guard}: the place it guards (the trouble's): standing,
     * it snaps at a foe touching it and lunges at one it feels near, but never one farther than {@link #STAND_LEASH}
     * blocks from that place.
     */
    public record Task(BlockPos cell, BlockPos facing, boolean drumOnArrival, BlockPos guard, @Nullable Vec3 spot) {
    }

    /**
     * Real sizes, step 3: a place round a trouble is a spot inside a cell, several to a cell ({@link #SLOT_GAP} apart,
     * a 3 by 3 grid), so the soldiers pack an opening shoulder to shoulder; {@code slot} 0 to 8, 4 the middle.
     */
    private record Place(BlockPos cell, int slot) {
        Vec3 spot() {
            return Vec3.atBottomCenterOf(cell).add((slot % 3 - 1) * SLOT_GAP, 0.0, (slot / 3 - 1) * SLOT_GAP);
        }
    }

    /** One trouble. */
    private static final class Trouble {
        Kind kind;
        BlockPos at;
        /** Its strength (blocks) when it was last fed, and when that was. */
        double base;
        long fedAt;
        /** When its drumming started running out (at its start, and again when it grew into a stronger kind). */
        long startedAt;
        /** The soldiers the drumming has reached, and when. */
        final Map<UUID, Long> heard = new HashMap<>();
        /** Each soldier's place round it (kept, so one coming or going moves nobody), and places no way to. */
        final Map<UUID, Place> places = new HashMap<>();
        final Map<BlockPos, Long> badPlaces = new HashMap<>();
        /** The places round it and the nest cells near it, kept for a second. */
        List<BlockPos> ring = List.of();
        List<Place> slots = List.of();
        List<BlockPos> spots = List.of();
        @Nullable
        BlockPos cellsFor;
        long cellsAt = Long.MIN_VALUE;
        /**
         * Step 5: insects made it (a raid): the soldiers take places only under cover, where they hold the galleries
         * from inside. Against anything else (a chicken, a player) they also stand out in the open round it, as before.
         */
        boolean insects;
        /** The saved plug key belongs to RaidDefence; this is only its fading local signal. */
        @Nullable
        BlockPos branch;
        final Map<UUID, Long> retryPost = new HashMap<>();
        final Map<UUID, Integer> nextPost = new HashMap<>();

        Trouble(Kind kind, BlockPos at, double base, long now) {
            this.kind = kind;
            this.at = at;
            this.base = base;
            this.fedAt = now;
            this.startedAt = now;
        }
    }

    /** The gap (blocks) between the soldiers' spots in a cell round a trouble (real-size soldiers side by side). */
    private static final double SLOT_GAP = 0.3;
    /**
     * A soldier standing at a trouble lunges only at a foe within this many blocks of the place it guards: blind
     * soldiers defend the place, they do not hunt (my pick).
     */
    public static final double STAND_LEASH = 4.0;
    /** How long (ticks) a soldier drums when it feels the alarm, before it acts. */
    public static final int DRUM_ON_HEARING = 24;
    /** How far (blocks) from a trouble the nest cells the soldiers stand in may be. */
    private static final double SPOTS_REACH = 24.0;
    /** An enemy this close (blocks) to a forager outside, or to an open way out, is a trouble. */
    private static final double ENEMY_NEAR_FORAGER = 4.0;
    private static final double ENEMY_NEAR_WAY_OUT = 3.0;
    /** A foe this near (blocks) a trouble's place keeps it up. */
    private static final double FOE_AT_TROUBLE = 4.0;
    /** Within this many blocks of the entrance (sideways) a player counts as on the mound, even without mound blocks. */
    private static final int ON_MOUND_RADIUS = 3;
    /** How far (blocks, sideways) round a foe or a breach the soldiers' places are, and up or down. */
    private static final int RING = 3;
    private static final int RING_HEIGHT = 2;
    /** A place round a trouble a soldier found no way to is given to nobody this long (ticks). */
    private static final int BAD_PLACE_TICKS = 200;
    /** At most this many troubles at once (the weakest is forgotten). */
    private static final int MOST = 8;

    private final Colony colony;
    private final List<Trouble> troubles = new ArrayList<>();
    /** In a game test: its arena (see {@link #ofThisTest}). */
    @Nullable
    private AABB testArea;
    /** Each soldier's task, worked out every half second. */
    private Map<UUID, Task> tasks = Map.of();
    private long tasksAt = Long.MIN_VALUE;
    private long tickedAt = Long.MIN_VALUE;

    Alarm(Colony colony) {
        this.colony = colony;
    }

    /** The alarm numbers of this colony's species, or null if it raises no alarm. */
    @Nullable
    public SavannaNumbers.AlarmNumbers numbers() {
        return colony.profile().section(SavannaNumbers.ALARM).orElse(null);
    }

    // --- the troubles -------------------------------------------------------------------------------------------

    private double strength(Trouble trouble, long now) {
        SavannaNumbers.AlarmNumbers numbers = numbers();
        double fade = numbers == null ? 0.2 : numbers.fadePerSecond();
        return trouble.base - fade * Math.max(0, now - trouble.fedAt) / 20.0;
    }

    /** The troubles still felt now (the faded ones dropped), strongest first. */
    private List<Trouble> live(Level world) {
        if (troubles.isEmpty()) {
            return troubles;
        }
        long now = world.getGameTime();
        if (troubles.removeIf(trouble -> strength(trouble, now) <= 0 || trouble.fedAt > now)) {
            tasksAt = Long.MIN_VALUE;
        }
        return troubles;
    }

    /**
     * Something troubling at {@code at}. It feeds the trouble already within {@code merge_within} blocks (its strength
     * back up to this kind's, never down; a stronger kind makes it that kind and its drumming runs out anew; the place
     * moves to the newest, but a breach stays where the wall was broken), or starts a new one.
     */
    public void trouble(ServerLevel world, Kind kind, BlockPos at) {
        trouble(world, kind, at, null);
    }

    /** {@link #trouble(ServerLevel, Kind, BlockPos)} with what made it, if known (insects are met from under cover). */
    public void trouble(ServerLevel world, Kind kind, BlockPos at, @Nullable Entity by) {
        boolean insects = by instanceof AbstractAntEntity;
        SavannaNumbers.AlarmNumbers numbers = numbers();
        if (numbers == null) {
            return;
        }
        long now = world.getGameTime();
        double strength = numbers.strength(kind);
        double merge = numbers.mergeWithin();
        // (the worst trouble within the merge distance takes it, then the nearest: a foe seen by a breach is the breach's)
        Trouble near = null;
        if (kind == Kind.FOE && Phase7Trial.active(colony)) {
            RaidDefence defence = colony.part(SavannaParts.RAID_DEFENCE).orElse(null);
            if (defence != null) {
                for (Trouble trouble : live(world)) {
                    if (trouble.branch != null && defence.affects(world, trouble.branch, at)
                            && (near == null || trouble.at.distSqr(at) < near.at.distSqr(at))) near = trouble;
                }
                if (near != null) {
                    near.base = Math.max(strength(near, now), strength);
                    near.fedAt = now;
                    return;
                }
            }
        }
        for (Trouble trouble : live(world)) {
            if (trouble.branch != null) continue;
            if (trouble.at.distSqr(at) <= merge * merge && (near == null || trouble.kind.ordinal() > near.kind.ordinal()
                    || trouble.kind == near.kind && trouble.at.distSqr(at) < near.at.distSqr(at))) {
                near = trouble;
            }
        }
        if (near == null) {
            Trouble made = new Trouble(kind, at.immutable(), strength, now);
            made.insects = insects;
            troubles.add(made);
            prune(now);
            tasksAt = Long.MIN_VALUE;
            return;
        }
        near.base = Math.max(strength(near, now), strength);
        near.fedAt = now;
        if (insects && !near.insects) {
            near.insects = true;
            near.cellsAt = Long.MIN_VALUE;
            tasksAt = Long.MIN_VALUE;
        }
        if (kind.ordinal() > near.kind.ordinal()) {
            near.kind = kind;
            near.startedAt = now;
            near.at = at.immutable();
            tasksAt = Long.MIN_VALUE;
            foldInto(near, merge, now);
        } else if (kind == near.kind && kind != Kind.BREACH && !near.insects && !near.at.equals(at)) {
            // (Review R5-55: a trouble insects made stays where it began, as a breach does. With 20 raiders round a
            // feeding place it jumped each second to whichever one was looked at last, and every soldier got a new place.)
            near.at = at.immutable();
            foldInto(near, merge, now);
        }
    }

    /** Called only by RaidDefence, after a real breach has registered its own work face. */
    public void phase7Breach(ServerLevel world, BlockPos anchor, BlockPos at, @Nullable Entity by) {
        if (!Phase7Trial.active(colony) || numbers() == null) return;
        long now = world.getGameTime();
        double strength = numbers().strength(Kind.BREACH);
        for (Trouble trouble : live(world)) {
            if (anchor.equals(trouble.branch)) {
                trouble.base = Math.max(strength(trouble, now), strength);
                trouble.fedAt = now;
                return;
            }
        }
        Trouble made = new Trouble(Kind.BREACH, at.immutable(), strength, now);
        made.branch = anchor.immutable();
        made.insects = by instanceof AbstractAntEntity;
        troubles.removeIf(t -> t.branch == null && t.at.equals(at) && t.kind != Kind.FELT);
        troubles.add(made);
        prune(now);
        tasksAt = Long.MIN_VALUE;
    }

    record Signal(long started, long fed, double base, boolean insects) {}

    @Nullable
    Signal signal(BlockPos anchor) {
        for (Trouble t : troubles) {
            if (anchor.equals(t.branch)) return new Signal(t.startedAt, t.fedAt, t.base, t.insects);
        }
        return null;
    }

    void restoreSignal(BlockPos anchor, BlockPos at, Signal signal, long savedAt) {
        Trouble t = new Trouble(Kind.BREACH, at, signal.base(), signal.fed());
        t.branch = anchor;
        t.startedAt = signal.started();
        t.insects = signal.insects();
        // Keep the original fade clock. live() also checks the actual world time on first use.
        if (strength(t, savedAt) > 0) troubles.add(t);
    }

    /** Releasing one branch never clears the trouble on a nearby branch. */
    public void phase7Clear(BlockPos anchor) {
        if (troubles.removeIf(trouble -> anchor.equals(trouble.branch))) tasksAt = Long.MIN_VALUE;
    }

    private void prune(long now) {
        while (troubles.size() > MOST) {
            troubles.remove(troubles.stream().min(Comparator
                    .comparing((Trouble trouble) -> trouble.branch != null)
                    .thenComparingDouble(trouble -> strength(trouble, now))).orElseThrow());
        }
    }

    /**
     * Review R5-55: how long each enemy has been standing by (when first seen, when last). One that only stands there
     * (a raider stuck in a hole, one with its legs cut off) keeps the alarm up no longer than a seal stays shut
     * ({@code RaidDefence.SEAL_MOST}); one that hurts a termite raises it again ({@link #memberHurt}). It counts anew once it
     * has been gone as long as a foe's trouble lasts.
     */
    private final Map<UUID, long[]> standingBy = new HashMap<>();

    /** Whether this enemy, seen now, still keeps the alarm up by standing there (see {@link #standingBy}). */
    private boolean stillFelt(LivingEntity foe, long now, long gone) {
        long[] seen = standingBy.get(foe.getUUID());
        if (seen == null || now - seen[1] > gone) {
            seen = new long[] {now, now};
            standingBy.put(foe.getUUID(), seen);
        }
        seen[1] = now;
        return now - seen[0] < RaidDefence.SEAL_MOST;
    }

    /**
     * Troubles no worse than this one within the merge distance of it become part of it: their soldiers answer it (step
     * 5: a foe's trouble left beside a breach kept most of the soldiers, their places moving with the foe).
     */
    private void foldInto(Trouble into, double merge, long now) {
        for (java.util.Iterator<Trouble> others = troubles.iterator(); others.hasNext();) {
            Trouble other = others.next();
            if (other != into && other.branch == null && other.kind.ordinal() <= into.kind.ordinal() && other.at.distSqr(into.at) <= merge * merge) {
                into.base = Math.max(strength(into, now), strength(other, now));
                into.fedAt = now;
                other.heard.forEach(into.heard::putIfAbsent);
                if (other.insects && !into.insects) {
                    into.insects = true;
                    into.cellsAt = Long.MIN_VALUE;
                }
                others.remove();
                tasksAt = Long.MIN_VALUE;
            }
        }
    }

    /** A member of the colony was hurt by {@code attacker}: a foe where the attacker is. */
    public void memberHurt(ServerLevel world, Entity attacker) {
        trouble(world, Kind.FOE, attacker.blockPosition(), attacker);
    }

    /** A player broke this block (before it is gone). A block of the mound, or one touching a dug-out nest cell, is a breach. */
    public void blockBroken(ServerLevel world, BlockPos pos, @Nullable Entity breaker) {
        if (numbers() != null && isBreakIn(world, pos)) {
            trouble(world, Kind.BREACH, pos);
        }
    }

    /** Whether breaking this block breaks into the colony's home: a block of the mound, or a wall of the dug-out nest. */
    public boolean isBreakIn(Level world, BlockPos pos) {
        if (colony.moundParts(world).containsKey(pos)) {
            return true;
        }
        Set<BlockPos> planned = colony.nest().nestCells(world);
        boolean nearNest = planned.contains(pos);
        for (Direction side : Direction.values()) {
            nearNest |= planned.contains(pos.relative(side));
        }
        if (!nearNest) {
            return false; // nowhere near the nest: no need to look through the whole of it
        }
        Set<BlockPos> joined = colony.walls().joinedCells(world, planned);
        if (joined.contains(pos)) {
            return false; // already open: nothing is broken into
        }
        for (Direction side : Direction.values()) {
            if (joined.contains(pos.relative(side))) {
                return true;
            }
        }
        return false;
    }

    /** A player jumped or is sprinting: something felt, if it is on the mound and not sneaking. */
    public void footsteps(ServerLevel world, Player player) {
        if (numbers() == null || player.isSpectator() || player.isShiftKeyDown() || !isOnMound(world, player)) {
            return;
        }
        trouble(world, Kind.FELT, player.blockPosition());
    }

    /** Whether the player stands on the mound: on a block of it, or right round the entrance. */
    private boolean isOnMound(Level world, Player player) {
        BlockPos feet = player.blockPosition();
        Map<BlockPos, ?> parts = colony.moundParts(world);
        if (parts.containsKey(feet) || parts.containsKey(feet.below())) {
            return true;
        }
        BlockPos center = colony.getCenter();
        return Math.abs(feet.getX() - center.getX()) <= ON_MOUND_RADIUS && Math.abs(feet.getZ() - center.getZ()) <= ON_MOUND_RADIUS
                && Math.abs(feet.getY() - center.getY()) <= 3;
    }

    /**
     * Once a second (called by the queen): players sprinting on the mound (felt), enemies near a forager outside or an
     * open way out (a foe), and a foe still at a trouble (it keeps it up).
     */
    public void tick(ServerLevel world) {
        if (numbers() == null) {
            return;
        }
        long now = world.getGameTime();
        if (tickedAt != Long.MIN_VALUE && now - tickedAt < 20 && now >= tickedAt) {
            return;
        }
        tickedAt = now;
        BlockPos center = colony.getCenter();
        for (Player player : world.getEntitiesOfClass(Player.class, new AABB(center).inflate(16, 12, 16),
                player -> player.isSprinting() && player.onGround())) {
            footsteps(world, player);
        }
        double reach = colony.foragingRadius() + 8.0;
        long gone = Math.round(numbers().strength(Kind.FOE) / Math.max(0.01, numbers().fadePerSecond()) * 20.0);
        AABB area = new AABB(center).inflate(reach, 24.0, reach);
        List<LivingEntity> enemies = world.getEntitiesOfClass(LivingEntity.class, area, foe -> isEnemy(foe) && ofThisTest(world, foe));
        List<AbstractAntEntity> outside = enemies.isEmpty() ? List.of() : world.getEntitiesOfClass(AbstractAntEntity.class, area,
                ant -> ant.isAlive() && !ant.isDowned() && ant.isColonyWorker() && colony.getId().equals(ant.getColonyId())
                        && !colony.nest().isInside(world, ant.blockPosition()));
        if (!enemies.isEmpty()) {
            List<BlockPos> ways = colony.foragingHoles().waysOut(world).stream().map(ForagingHoles.WayOut::mouth).toList();
            for (LivingEntity foe : enemies) {
                BlockPos at = foe.blockPosition();
                boolean near = ways.stream().anyMatch(way -> way.distSqr(at) <= ENEMY_NEAR_WAY_OUT * ENEMY_NEAR_WAY_OUT)
                        || outside.stream().anyMatch(ant -> ant.distanceToSqr(foe) <= ENEMY_NEAR_FORAGER * ENEMY_NEAR_FORAGER);
                if (!near) {
                    for (Trouble trouble : live(world)) {
                        near |= trouble.kind != Kind.FELT && trouble.at.distSqr(at) <= FOE_AT_TROUBLE * FOE_AT_TROUBLE;
                    }
                }
                if (near && stillFelt(foe, now, gone)) {
                    trouble(world, Kind.FOE, at, foe);
                }
            }
        }
        standingBy.values().removeIf(seen -> now - seen[1] > gone);
    }

    /** The game tests: this enemy has been standing by for {@code ticks} already. */
    public void standingByForTests(LivingEntity foe, long now, long ticks) {
        standingBy.put(foe.getUUID(), new long[] {now - ticks, now});
    }

    /**
     * Always, except in a game test: only an enemy inside the test's arena, and an ant or termite only if its own colony
     * lives in the same arena (workers of the tests next door wandered over and kept a colony from foraging).
     */
    private boolean ofThisTest(ServerLevel world, LivingEntity foe) {
        if (testArea == null) {
            return true;
        }
        if (!testArea.contains(foe.position())) {
            return false;
        }
        if (foe instanceof AbstractAntEntity ant && ant.getColonyId() != null) {
            Colony other = ColonyManager.get(world).getColony(ant.getColonyId());
            return other != null && testArea.contains(other.getCenter().getCenter());
        }
        return true;
    }

    /** Only enemies in this box count (see {@link #ofThisTest}). For the game tests. */
    public void setTestArea(@Nullable AABB area) {
        testArea = area;
    }

    /**
     * An enemy of the colony, by the shared fight rules ({@link Fights#isFoe}, M8 step 2a): an animal of the species
     * file's {@code fight.foe_types} (none for the termites today), an insect of a species it lists (the Matabele), or an ant
     * or termite of another colony.
     */
    public boolean isEnemy(Entity entity) {
        return Fights.isFoe(colony.profile(), colony.getSpecies(), colony.getId(), entity);
    }

    // --- asked by the colony ------------------------------------------------------------------------------------

    /** Whether no trouble is felt anywhere now. */
    public boolean isCalm(Level world) {
        return live(world).isEmpty();
    }

    /** Whether a foe or a breach is felt anywhere now (a quick check before asking of each place). */
    public boolean anyKeptIn(Level world) {
        for (Trouble trouble : live(world)) {
            if (trouble.kind != Kind.FELT) {
                return true;
            }
        }
        return false;
    }

    @Nullable
    private Trouble keeping(Level world, BlockPos pos) {
        if (troubles.isEmpty()) {
            return null;
        }
        long now = world.getGameTime();
        RaidDefence defence = null;
        for (Trouble trouble : live(world)) {
            double felt = strength(trouble, now);
            if (trouble.kind == Kind.FELT || trouble.at.distSqr(pos) > felt * felt) continue;
            if (trouble.branch != null) {
                if (defence == null) defence = colony.part(SavannaParts.RAID_DEFENCE).orElse(null);
                if (defence == null || !defence.affects(world, trouble.branch, pos)) continue;
            }
            return trouble;
        }
        return null;
    }

    /**
     * Whether a foe or a breach is felt at this place now: the workers there go in and stay in, no food is fetched
     * there, nobody grooms or naps. As the trouble fades its reach shrinks, so the places farthest from it are free
     * first.
     */
    public boolean keepsIn(Level world, BlockPos pos) {
        return keeping(world, pos) != null;
    }

    /**
     * Whether a foe's or a breach's drumming has reached the nest now: the colony's soldiers kept as numbers in it
     * come out ({@link Soldiers#wantReal}).
     */
    public boolean reachesNest(Level world) {
        if (troubles.isEmpty()) {
            return false;
        }
        long now = world.getGameTime();
        AABB nest = colony.nestArea();
        for (Trouble trouble : live(world)) {
            if (trouble.kind == Kind.FELT) {
                continue;
            }
            Vec3 at = Vec3.atCenterOf(trouble.at);
            double dx = Math.max(0, Math.max(nest.minX - at.x, at.x - nest.maxX));
            double dy = Math.max(0, Math.max(nest.minY - at.y, at.y - nest.maxY));
            double dz = Math.max(0, Math.max(nest.minZ - at.z, at.z - nest.maxZ));
            if (reached(trouble, Math.sqrt(dx * dx + dy * dy + dz * dz), now)) {
                return true;
            }
        }
        return false;
    }

    /** Whether the trouble's drumming has got {@code distance} blocks out by now, and is still felt that far. */
    private boolean reached(Trouble trouble, double distance, long now) {
        SavannaNumbers.AlarmNumbers numbers = numbers();
        double speed = numbers == null ? 43.3 : numbers.drumSpeed();
        return distance <= strength(trouble, now) && (now - trouble.startedAt) * speed / 20.0 >= distance;
    }

    // --- the drumming spreading ---------------------------------------------------------------------------------

    /**
     * Asked by each soldier now and then: has a trouble's drumming reached it? Then it drums a moment (the others feel
     * that in turn) and answers that trouble until it is over.
     */
    public void listen(ServerLevel world, TermiteSoldierEntity soldier) {
        if (troubles.isEmpty()) return;
        long now = world.getGameTime();
        if (Phase7Trial.active(colony)) {
            live(world);
            Trouble already = response(soldier.getUUID());
            if (already != null && already.branch != null) return;
            Trouble keyed = troubles.stream().filter(trouble -> trouble.branch != null
                    && reached(trouble, Math.sqrt(soldier.blockPosition().distSqr(trouble.at)), now))
                    .min(Comparator.comparingInt((Trouble trouble) -> trouble.heard.size())
                            .thenComparingDouble(trouble -> soldier.blockPosition().distSqr(trouble.at))
                            .thenComparingLong(trouble -> trouble.branch.asLong())).orElse(null);
            if (keyed != null) {
                answer(soldier, keyed, now);
                return;
            }
        }
        if (hasHeard(soldier.getUUID())) return;
        for (Trouble trouble : live(world)) {
            if (reached(trouble, Math.sqrt(soldier.blockPosition().distSqr(trouble.at)), now)) {
                answer(soldier, trouble, now);
                return;
            }
        }
    }

    @Nullable
    private Trouble response(UUID soldier) {
        for (Trouble trouble : troubles) if (trouble.heard.containsKey(soldier)) return trouble;
        return null;
    }

    private void answer(TermiteSoldierEntity soldier, Trouble trouble, long now) {
        UUID id = soldier.getUUID();
        for (Trouble other : troubles) {
            if (other == trouble) continue;
            other.heard.remove(id);
            other.places.remove(id);
        }
        trouble.heard.put(id, now);
        // Existing server action also updates the visible head-drum on clients.
        soldier.drum(DRUM_ON_HEARING);
        tasksAt = Long.MIN_VALUE;
    }

    /** Whether this soldier is answering a trouble now. */
    public boolean hasHeard(UUID soldier) {
        for (Trouble trouble : troubles) {
            if (trouble.heard.containsKey(soldier)) {
                return true;
            }
        }
        return false;
    }

    /** The game time the drumming reached this soldier, or {@link Colony#NOT_SET}. */
    public long heardAt(UUID soldier) {
        for (Trouble trouble : troubles) {
            Long at = trouble.heard.get(soldier);
            if (at != null) {
                return at;
            }
        }
        return Colony.NOT_SET;
    }

    // --- what each soldier does ---------------------------------------------------------------------------------

    /** What this soldier is to do about a trouble now, or null (nothing: back to its beat). */
    @Nullable
    public Task taskFor(ServerLevel world, TermiteSoldierEntity soldier) {
        if (troubles.isEmpty()) {
            return null;
        }
        long now = world.getGameTime();
        if (tasksAt == Long.MIN_VALUE || now - tasksAt >= 10 || now < tasksAt) {
            tasks = workOutTasks(world);
            tasksAt = now;
        }
        return tasks.get(soldier.getUUID());
    }

    /** Whether this soldier has something to do about a trouble (it may then be outside). */
    public boolean isBusy(ServerLevel world, TermiteSoldierEntity soldier) {
        return taskFor(world, soldier) != null;
    }

    private Map<UUID, Task> workOutTasks(ServerLevel world) {
        Map<UUID, Task> out = new HashMap<>();
        if (live(world).isEmpty()) {
            return out;
        }
        List<TermiteSoldierEntity> soldiers = colony.part(SavannaParts.SOLDIERS).map(part -> part.getSoldiers(world)).orElse(List.of());
        boolean trial = Phase7Trial.active(colony);
        Map<BlockPos, Trouble> takenCells = new HashMap<>();
        List<Trouble> ordered = troubles;
        if (trial) {
            ordered = new ArrayList<>(troubles);
            ordered.sort(Comparator.comparing((Trouble t) -> t.branch == null)
                    .thenComparingLong(t -> t.branch == null ? 0L : t.branch.asLong()));
            staffNewBranches(world, ordered, soldiers);
            Set<UUID> loaded = new HashSet<>();
            soldiers.stream().filter(Alarm::usable).forEach(soldier -> loaded.add(soldier.getUUID()));
            for (var branch : ordered) if (branch.branch != null) {
                branch.places.keySet().retainAll(loaded);
                for (Place old : branch.places.values()) takenCells.putIfAbsent(old.cell(), branch);
            }
        }
        for (Trouble trouble : ordered) {
            List<TermiteSoldierEntity> answering = new ArrayList<>();
            for (TermiteSoldierEntity soldier : soldiers) {
                if (trouble.heard.containsKey(soldier.getUUID()) && (!trial || usable(soldier))) {
                    answering.add(soldier);
                }
            }
            answering.sort(Comparator.comparingDouble(soldier -> soldier.blockPosition().distSqr(trouble.at)));
            cellsNear(world, trouble);
            if (trouble.kind == Kind.FELT) {
                // Something felt: they come as near as the nest goes, and drum once there.
                int next = 0;
                for (TermiteSoldierEntity soldier : answering) {
                    if (next < trouble.spots.size()) {
                        BlockPos cell = trouble.spots.get(next++);
                        out.put(soldier.getUUID(), new Task(cell, trouble.at, true, cell, null));
                    }
                }
            } else {
                if (trouble.branch != null) phase7Places(world, trouble, answering, out, takenCells);
                else places(world, trouble, answering, out);
            }
        }
        return out;
    }

    private static boolean usable(TermiteSoldierEntity soldier) {
        return soldier.isAlive() && !soldier.isDowned() && !soldier.isPinned() && !soldier.isPassenger();
    }

    /**
     * A later branch can receive a guard when everyone already heard the first one. Keep the first staffed;
     * move only a redundant guard and never keep two simultaneous assignments for the same body.
     */
    private void staffNewBranches(ServerLevel world, List<Trouble> ordered, List<TermiteSoldierEntity> soldiers) {
        long now = world.getGameTime();
        Map<Trouble, Integer> staffing = new HashMap<>();
        for (var soldier : soldiers) {
            if (!usable(soldier)) continue;
            Trouble current = response(soldier.getUUID());
            if (current != null) staffing.merge(current, 1, Integer::sum);
        }
        for (Trouble branch : ordered) {
            if (branch.branch == null || staffing.getOrDefault(branch, 0) > 0) continue;
            TermiteSoldierEntity best = null;
            double nearest = Double.POSITIVE_INFINITY;
            for (var soldier : soldiers) {
                double distance = soldier.blockPosition().distSqr(branch.at);
                if (!usable(soldier) || !reached(branch, Math.sqrt(distance), now)) continue;
                Trouble current = response(soldier.getUUID());
                if (current != null && current.branch != null && staffing.getOrDefault(current, 0) <= 1) continue;
                if (distance < nearest || (distance == nearest && best != null
                        && soldier.getUUID().compareTo(best.getUUID()) < 0)) {
                    best = soldier;
                    nearest = distance;
                }
            }
            if (best == null) continue;
            Trouble old = response(best.getUUID());
            if (old != null) staffing.computeIfPresent(old, (ignored, count) -> count - 1);
            staffing.put(branch, 1);
            answer(best, branch, now);
        }
    }

    private void phase7Places(ServerLevel world, Trouble trouble, List<TermiteSoldierEntity> answering,
            Map<UUID, Task> out, Map<BlockPos, Trouble> takenCells) {
        if (answering.isEmpty()) {
            trouble.places.clear();
            trouble.retryPost.clear();
            return;
        }
        RaidDefence defence = colony.part(SavannaParts.RAID_DEFENCE).orElse(null);
        if (defence == null) return;
        long now = world.getGameTime();
        trouble.badPlaces.values().removeIf(until -> until <= now || until > now + BAD_PLACE_TICKS);
        BlockPos work = defence.workStand(trouble.branch);
        var nest = colony.nest();
        var home = nest.getHomeChamber(world);
        List<NestPlan.Chamber> gardens = nest.getGardens(world);
        Set<BlockPos> reserved = new HashSet<>();
        if (home != null && !home.wayIn().isEmpty()) reserved.add(home.tunnelEnd());
        if (!gardens.isEmpty() && !gardens.getFirst().wayIn().isEmpty()) reserved.add(gardens.getFirst().tunnelEnd());
        List<Trouble> otherBranches = new ArrayList<>();
        // Don't occupy any incident's work face simply because geometries overlap.
        for (Trouble other : troubles) {
            if (other.branch == null) continue;
            reserved.add(other.branch);
            BlockPos otherWork = defence.workStand(other.branch);
            if (otherWork != null) reserved.add(otherWork);
            if (other != trouble) otherBranches.add(other);
        }
        Set<BlockPos> cells = new HashSet<>();
        Set<BlockPos> seenCells = new HashSet<>();
        for (Place candidate : trouble.slots) {
            BlockPos cell = candidate.cell();
            if (!seenCells.add(cell) || reserved.contains(cell)
                    || takenCells.getOrDefault(cell, trouble) != trouble) continue;
            if (otherBranches.stream().noneMatch(other -> defence.affects(world, other.branch, cell))) cells.add(cell);
        }
        Set<UUID> active = new HashSet<>();
        answering.forEach(soldier -> active.add(soldier.getUUID()));
        trouble.retryPost.keySet().retainAll(active);
        trouble.nextPost.keySet().retainAll(active);
        trouble.places.keySet().retainAll(active);
        trouble.places.values().removeIf(place -> !cells.contains(place.cell()));
        Set<BlockPos> owned = new HashSet<>();
        for (Place old : trouble.places.values()) owned.add(old.cell());
        // A major covers a reachable protected approach, a minor nearer the actual work/traffic.
        answering.sort(Comparator.comparing((TermiteSoldierEntity soldier) -> soldier.getRank() != Rank.MAJOR)
                .thenComparing(TermiteSoldierEntity::getUUID));
        for (var soldier : answering) {
            UUID id = soldier.getUUID();
            Place place = trouble.places.get(id);
            if (place == null && now >= trouble.retryPost.getOrDefault(id, Long.MIN_VALUE)) {
                var preferred = soldier.getRank() == Rank.MAJOR && work != null ? work : trouble.at;
                var choices = cells.stream().filter(cell -> !owned.contains(cell)
                                && !trouble.badPlaces.containsKey(cell))
                        .sorted(Comparator.comparingDouble((BlockPos cell) -> cell.distSqr(preferred))
                                .thenComparingDouble(cell -> cell.distSqr(soldier.blockPosition()))
                                .thenComparingLong(BlockPos::asLong)).toList();
                int start = trouble.nextPost.getOrDefault(id, 0);
                if (start >= choices.size()) start = 0;
                int end = Math.min(start + 5, choices.size());
                BlockPos cell = Phase7SealWork.reachableGuardCell(world, soldier, choices.subList(start, end));
                if (cell == null) {
                    trouble.nextPost.put(id, end);
                    trouble.retryPost.put(id, now + BAD_PLACE_TICKS);
                } else {
                    place = new Place(cell, 4);
                    owned.add(cell);
                    trouble.places.put(id, place);
                    trouble.retryPost.remove(id);
                    trouble.nextPost.remove(id);
                }
            }
            if (place != null) {
                takenCells.put(place.cell(), trouble);
                out.put(id, new Task(place.cell(), trouble.at, false, trouble.at, place.spot()));
            }
        }
    }

    /**
     * A foe or a breach: every soldier that heard comes, majors too, and takes a place under cover by it (nearest
     * first, minors before majors, the ones nearer coming first), facing it, each keeping its own place; any past the
     * places stand at the nest cells nearest it. Every one guards the trouble's place (it bites foes within the leash
     * of it), and at its place is a wall to its foes ({@code HeldCells}, steps 4 and 5).
     */
    private void places(ServerLevel world, Trouble trouble, List<TermiteSoldierEntity> answering, Map<UUID, Task> out) {
        long time = world.getGameTime();
        BlockPos spot = trouble.at;
        Map<UUID, Place> places = trouble.places;
        Map<BlockPos, Long> badPlaces = trouble.badPlaces;
        badPlaces.values().removeIf(until -> until <= time || until > time + BAD_PLACE_TICKS);
        Set<BlockPos> cellSet = new HashSet<>();
        trouble.slots.forEach(slot -> cellSet.add(slot.cell()));
        Set<UUID> ids = new HashSet<>();
        answering.forEach(soldier -> ids.add(soldier.getUUID()));
        places.keySet().retainAll(ids);
        places.values().removeIf(place -> !cellSet.contains(place.cell()) || badPlaces.containsKey(place.cell()));
        Set<Place> taken = new HashSet<>(places.values());
        // (BUGS 210: against insects the majors take the places nearest the opening, their big heads the plug, the minors
        // behind and beside them; minors first left the majors at the back, where they never met a raider)
        Rank[] order = trouble.insects ? new Rank[] {Rank.MAJOR, Rank.MINOR} : new Rank[] {Rank.MINOR, Rank.MAJOR};
        for (Rank rank : order) {
            for (TermiteSoldierEntity soldier : answering) {
                if (soldier.getRank() != rank) {
                    continue;
                }
                Place place = places.get(soldier.getUUID());
                if (place == null) {
                    for (Place slot : trouble.slots) {
                        if (!taken.contains(slot) && !badPlaces.containsKey(slot.cell())) {
                            place = slot;
                            places.put(soldier.getUUID(), slot);
                            taken.add(slot);
                            break;
                        }
                    }
                }
                if (place != null) {
                    BlockPos cell = place.cell();
                    BlockPos facing = cell.equals(spot) ? spot : cell.offset(cell.getX() - spot.getX(), 0, cell.getZ() - spot.getZ());
                    out.put(soldier.getUUID(), new Task(cell, facing, false, spot, place.spot()));
                }
            }
        }
    }

    /**
     * The cells soldiers stand in at this trouble, kept for a second. The nest cells near it ({@code spots}, nearest
     * first): the place itself if it is open with a floor and opens into the nest (the hole a player made in a wall),
     * then the dug-out nest cells joined to the shaft that have a floor, within {@link #SPOTS_REACH} blocks. And for a
     * foe or a breach the places by it ({@code ring}, nearest first): the cells under cover with a floor within
     * {@link #RING} blocks sideways and {@link #RING_HEIGHT} up or down that open into it (the gallery behind a broken
     * cover; never a cell out in the open, step 5), each with its spots ({@code slots}).
     */
    private void cellsNear(Level world, Trouble trouble) {
        long now = world.getGameTime();
        BlockPos at = trouble.at;
        if (at.equals(trouble.cellsFor) && trouble.cellsAt != Long.MIN_VALUE && now - trouble.cellsAt < 20 && now >= trouble.cellsAt) {
            return;
        }
        trouble.cellsFor = at;
        trouble.cellsAt = now;
        Set<BlockPos> joined = colony.walls().joinedCells(world, colony.nest().nestCells(world));
        List<BlockPos> spots = new ArrayList<>();
        for (BlockPos cell : joined) {
            if (cell.distSqr(at) <= SPOTS_REACH * SPOTS_REACH && standable(world, cell)) {
                spots.add(cell);
            }
        }
        spots.sort(Comparator.comparingDouble((BlockPos cell) -> cell.distSqr(at)).thenComparingLong(BlockPos::asLong));
        if (!joined.contains(at) && standable(world, at) && touchesAny(at, joined)) {
            spots.add(0, at);
        }
        trouble.spots = List.copyOf(spots);
        if (trouble.kind == Kind.FELT) {
            trouble.ring = List.of();
            trouble.slots = List.of();
            return;
        }
        List<BlockPos> cells = new ArrayList<>();
        double most = (RING + 0.5) * (RING + 0.5);
        java.util.ArrayDeque<BlockPos> open = new java.util.ArrayDeque<>();
        Set<BlockPos> seen = new HashSet<>();
        seen.add(at);
        if (passable(world, at)) {
            open.add(at);
        } else {
            for (Direction side : Direction.values()) {
                BlockPos next = at.relative(side);
                if (passable(world, next) && seen.add(next)) {
                    open.add(next);
                }
            }
        }
        while (!open.isEmpty()) {
            BlockPos cell = open.poll();
            // Step 5 (the user, 2026-11-12: soldiers fight from inside the hole): the places are under cover, along the
            // gallery behind the opening or the galleries nearest the foe, never out in the open (there the Matabele
            // got round the soldiers and stung them all, and each one stepping up into the opening itself was stung
            // in turn). With no cover this near, they take the nest cells nearest it.
            if (standable(world, cell) && (!trouble.insects || !com.antcolonies.fight.Fights.isInTheOpen(world, cell))) {
                cells.add(cell);
            }
            for (Direction side : Direction.values()) {
                BlockPos next = cell.relative(side);
                if (Math.abs(next.getY() - at.getY()) <= RING_HEIGHT && next.distSqr(at) <= most && passable(world, next) && seen.add(next)) {
                    open.add(next);
                }
            }
        }
        cells.sort(Comparator.comparingDouble((BlockPos cell) -> cell.distSqr(at)).thenComparingLong(BlockPos::asLong));
        trouble.ring = List.copyOf(cells);
        // The spots: every cell SLOT_GAP-apart spots, so the first dozen stand shoulder to shoulder.
        Vec3 middle = Vec3.atBottomCenterOf(at);
        List<Place> slots = new ArrayList<>();
        for (BlockPos cell : cells) {
            for (int slot = 0; slot < 9; slot++) {
                slots.add(new Place(cell, slot));
            }
        }
        slots.sort(Comparator.comparingDouble((Place place) -> flatSqr(place.spot(), middle))
                .thenComparingInt(place -> Math.abs(place.cell().getY() - at.getY()))
                .thenComparingLong(place -> place.cell().asLong()).thenComparingInt(Place::slot));
        // Past those, the nest cells nearest it that are under cover, one soldier each: kept like any place (step 5:
        // handed out afresh each time, soldiers swapped sides through the opening, and one was the open cell itself).
        Set<BlockPos> ringed = new HashSet<>(cells);
        for (BlockPos cell : spots) {
            if (!ringed.contains(cell) && (!trouble.insects || !com.antcolonies.fight.Fights.isInTheOpen(world, cell))) {
                slots.add(new Place(cell, 4));
            }
        }
        trouble.slots = List.copyOf(slots);
    }

    private static double flatSqr(Vec3 a, Vec3 b) {
        double dx = a.x - b.x;
        double dz = a.z - b.z;
        return dx * dx + dz * dz;
    }

    /** This soldier found no way to its place round a trouble: nobody is given it for a while. */
    public void noWayTo(TermiteSoldierEntity soldier, BlockPos cell) {
        for (Trouble trouble : troubles) {
            Place place = trouble.places.get(soldier.getUUID());
            if (place != null && cell.equals(place.cell())) {
                trouble.places.remove(soldier.getUUID());
                long now = soldier.level().getGameTime();
                trouble.badPlaces.put(cell.immutable(), now + BAD_PLACE_TICKS);
                if (trouble.branch != null) trouble.retryPost.put(soldier.getUUID(), now + 20L);
                tasksAt = Long.MIN_VALUE;
            }
        }
    }

    /** Whether this soldier holds a place at a foe or a breach now (it stands out to fight there, not sheltered). */
    public boolean holdsPlace(UUID soldier) {
        for (Trouble trouble : troubles) {
            if (trouble.places.containsKey(soldier)) {
                return true;
            }
        }
        return false;
    }

    /** Open to walk through: loaded, nothing solid, no water. */
    private static boolean passable(Level world, BlockPos cell) {
        return LandReady.at(world, cell) && world.getBlockState(cell).getCollisionShape(world, cell).isEmpty()
                && world.getBlockState(cell).getFluidState().isEmpty();
    }

    static boolean standable(Level world, BlockPos cell) {
        BlockPos floor = cell.below();
        return LandReady.at(world, cell) && world.getBlockState(cell).getCollisionShape(world, cell).isEmpty()
                && world.getBlockState(cell).getFluidState().isEmpty() && world.getBlockState(floor).isFaceSturdy(world, floor, Direction.UP);
    }

    private static boolean touchesAny(BlockPos cell, Set<BlockPos> cells) {
        for (Direction side : Direction.values()) {
            if (cells.contains(cell.relative(side))) {
                return true;
            }
        }
        return false;
    }

    // --- the list and the tests ---------------------------------------------------------------------------------

    /** What is felt at one place now (tests and the list). */
    public record Felt(Kind kind, BlockPos at, double strength, int soldiers) {
    }

    /** The troubles felt now, strongest first. */
    public List<Felt> felt(Level world) {
        long now = world.getGameTime();
        List<Felt> out = new ArrayList<>();
        for (Trouble trouble : live(world)) {
            out.add(new Felt(trouble.kind, trouble.at, strength(trouble, now), trouble.heard.size()));
        }
        out.sort(Comparator.comparingDouble((Felt felt) -> -felt.strength()));
        return out;
    }

    /** The strongest kind of trouble felt now, or null (calm). */
    @Nullable
    public Kind worst(Level world) {
        Kind worst = null;
        for (Trouble trouble : live(world)) {
            if (worst == null || trouble.kind.ordinal() > worst.ordinal()) {
                worst = trouble.kind;
            }
        }
        return worst;
    }

    /** For the colony list: " | calm" or " | trouble: breach at 1, 2, 3 (felt 14 blocks, 4 soldiers); foe at ...". */
    public String describe(Level world) {
        if (numbers() == null) {
            return "";
        }
        List<Felt> all = felt(world);
        if (all.isEmpty()) {
            return " | calm";
        }
        StringBuilder text = new StringBuilder(" | trouble: ");
        for (int i = 0; i < all.size(); i++) {
            Felt felt = all.get(i);
            String what = switch (felt.kind()) {
                case FELT -> "something felt";
                case FOE -> "foe";
                case BREACH -> "breach";
            };
            text.append(i == 0 ? "" : "; ").append(what).append(" at ").append(felt.at().toShortString()).append(" (felt ")
                    .append(Math.round(felt.strength())).append(" blocks, ").append(felt.soldiers()).append(" soldiers)");
        }
        return text.toString();
    }

    /** Forgets every trouble: for tests and the command {@code /antcolonies alarm calm}. */
    public void calmForTests() {
        troubles.clear();
        tasksAt = Long.MIN_VALUE;
    }

    /** The soldiers answering a trouble now (for tests). */
    public Set<UUID> alarmedSoldiers() {
        Set<UUID> out = new HashSet<>();
        for (Trouble trouble : troubles) {
            out.addAll(trouble.heard.keySet());
        }
        return out;
    }
}
