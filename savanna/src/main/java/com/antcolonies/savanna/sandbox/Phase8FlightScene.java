package com.antcolonies.savanna.sandbox;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Predicate;

import org.jetbrains.annotations.Nullable;

import com.antcolonies.colony.Caste;
import com.antcolonies.colony.Colony;
import com.antcolonies.colony.ColonyManager;
import com.antcolonies.colony.LandReady;
import com.antcolonies.colony.LineageBrood.Sex;
import com.antcolonies.colony.RoyalLineage.BirthOrigin;
import com.antcolonies.savanna.block.TermiteMoundBlock;
import com.antcolonies.savanna.colony.FoodCycle;
import com.antcolonies.savanna.colony.Phase8DaughterBinding;
import com.antcolonies.savanna.colony.Phase8Development;
import com.antcolonies.savanna.colony.Phase8FlankTrial;
import com.antcolonies.savanna.colony.Phase8FlightClock;
import com.antcolonies.savanna.colony.Phase8FlightProgress;
import com.antcolonies.savanna.colony.Phase8FlightRuntime;
import com.antcolonies.savanna.colony.Phase8StarterGarden;
import com.antcolonies.savanna.colony.Phase8Tandem;
import com.antcolonies.savanna.entity.TermiteAlateEntity;
import com.antcolonies.savanna.entity.TermiteSoldierEntity.Rank;
import com.antcolonies.savanna.registry.SavannaEntities;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** The single scene-local 8B host. No normally played world creates this companion. */
final class Phase8FlightScene implements Phase8FlightRuntime.Scope, Phase8Settlement.Authority {
    static final int SESSION_FORMAT = 9;
    private static final int LEGACY_FORMAT = 2, FORMAT = 3;
    private static final String PALETTE = "finished-old-lids";
    private static final int FLAGS = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS;
    private static final Set<String> KEYS = Set.of("format", "owner", "clock", "controlledAt", "beganAt", "skyBase", "outlets", "pairs", "plots");

    private final TermiteSandboxSession session;
    private final TermiteSandboxSession.Scene scene;
    private final List<UUID> parentIds;
    private final Phase8Settlement settling;
    private final List<net.minecraft.world.entity.Entity> setupGuards = new ArrayList<>();
    private final Phase8FlightRuntime runtime = new Phase8FlightRuntime();
    private final Map<UUID, Phase8Tandem.Pair> pairs = new LinkedHashMap<>();
    private final Map<UUID, Long> worked = new HashMap<>();
    private final Set<UUID> acknowledged = new HashSet<>();
    private final Map<UUID, SiteChoice> siteChoices = new HashMap<>();

    private record SiteChoice(long checked, @Nullable BlockPos mouth) {}
    private record Lid(UUID owner, int bit) {}
    private final boolean packedLids;
    private final Map<BlockPos, Lid> reservedOutlets = new HashMap<>();
    private final Map<BlockPos, BlockState> authored = new LinkedHashMap<>();
    private final Map<BlockPos, BlockState> before = new LinkedHashMap<>();
    private long clock;
    private long controlledAt = -1;
    private @Nullable Phase8SceneWeather sky;
    private int outlets;

    Phase8FlightScene(TermiteSandboxSession session, TermiteSandboxSession.Scene scene, List<UUID> parents) {
        this(session, scene, parents, new Phase8Settlement(scene.colonyId(), scene.origin(), Set.copyOf(parents)), true);
    }

    private Phase8FlightScene(TermiteSandboxSession session, TermiteSandboxSession.Scene scene, List<UUID> parents,
            Phase8Settlement settling, boolean packedLids) {
        this.packedLids = packedLids;
        this.session = session;
        this.scene = scene;
        this.parentIds = List.copyOf(parents);
        this.settling = settling;
        if (packedLids) settling.usePackedSeal();
        planAuthoredBlocks();
    }

    private void planAuthoredBlocks() {
        for (int i = 0; i < parentIds.size(); i++) {
            var center = Phase8Arena.parent(scene.origin(), i == 1);
            for (var side : Phase8FlankTrial.Side.values()) {
                int d = side == Phase8FlankTrial.Side.WEST ? -1 : 1;
                var flank = Phase8FlankTrial.flank(center, side);
                flank.approach().forEach(p -> plan(p, Blocks.AIR.defaultBlockState()));
                plan(flank.plug(), plug());
                reservedOutlets.put(flank.plug(), new Lid(parentIds.get(i), outletBit(i, side)));
                // Actual native-height route from the y−3 north tunnel: a half-step, then the y−2 shelf.
                plan(center.offset(d, -3, -2), Blocks.MUD_BRICK_SLAB.defaultBlockState());
                plan(center.offset(d, -2, -2), Blocks.AIR.defaultBlockState());
                plan(center.offset(2 * d, -2, -2), Blocks.AIR.defaultBlockState());
                plan(center.offset(2 * d, -2, -1), Blocks.AIR.defaultBlockState());
            }
        }
        for (int plot = 0; plot < Phase8Arena.PLOTS; plot++) {
            settling.requiredRibs(plot).forEach(p -> plan(p, Blocks.STONE.defaultBlockState()));
            foundingPlants(plot).forEach(p -> plan(p,
                    com.antcolonies.savanna.registry.SavannaBlocks.DRY_GRASS.get().defaultBlockState()));
        }
    }

    List<BlockPos> foundingPlants(int plot) {
        var center = settling.geometry(plot).mouth();
        var result = new ArrayList<BlockPos>(12);
        for (int dz : new int[]{2, 4, 6}) for (int dx : new int[]{-4, -2, 2, 4})
            result.add(center.offset(dx, 0, dz));
        return List.copyOf(result);
    }

    /** A fresh fixture spans air. A one-layer lid there falls on any neighbour update; only a
     * finished, fully aged lid is both self-supporting and stable under random drying ticks.
     * Never accept either palette for the other, or infer authority from a replacement block. */
    private BlockState plug() {
        var old = com.antcolonies.savanna.registry.SavannaBlocks.TERMITE_MOUND.get().defaultBlockState();
        return packedLids ? old.setValue(TermiteMoundBlock.LAYERS, TermiteMoundBlock.FINISHED)
                .setValue(TermiteMoundBlock.AGE, TermiteMoundBlock.OLDEST) : old;
    }

    private void plan(BlockPos cell, BlockState state) {
        if (!scene.bounds().contains(cell.getCenter()) || authored.putIfAbsent(cell, state) != null)
            throw new IllegalArgumentException("A controlled 8B structural cell escaped or overlapped its footprint.");
    }

    void prepare(ServerLevel level) {
        sky = Phase8SceneWeather.begin(level.getGameTime(), level.getDayTime());
        clock = level.getGameTime();
        for (var e : authored.entrySet()) {
            var p = e.getKey();
            var actual = level.getBlockState(p);
            if (actual != session.preparedTerrain(scene, p))
                throw new IllegalStateException("Controlled flight terrain was not untouched at " + p.toShortString());
        }
        for (var e : authored.entrySet()) {
            var p = e.getKey();
            var state = e.getValue();
            before.put(p, level.getBlockState(p));
            if (level.getBlockState(p) != state && !level.setBlock(p, state, FLAGS))
                throw new IllegalStateException("Could not author the exact 8B cell " + p.toShortString());
        }
        for (var c : parents(level)) {
            FoodCycle.enableFlightGuards(level, c, id());
            int i = 0;
            for (var side : Phase8FlankTrial.Side.values()) {
                var f = Phase8FlankTrial.flank(c.getCenter(), side);
                var guard = (i == 0 ? SavannaEntities.TERMITE_MINOR_SOLDIER : SavannaEntities.TERMITE_MAJOR_SOLDIER)
                        .get().create(level);
                if (guard == null) throw new IllegalStateException("No real guard for the 8B household.");
                setupGuards.add(guard);
                guard.joinColony(c);
                guard.setGrownUpAt(level.getGameTime() - 50_000 - i++);
                guard.setLastFed(level.getGameTime());
                var at = f.guard();
                guard.moveTo(at.getX() + .5, at.getY(), at.getZ() + .5, 0, 0);
                if (!level.addFreshEntity(guard)) throw new IllegalStateException("A prepared 8B guard failed registration.");
            }
        }
    }

    void undo(ServerLevel level) {
        for (var guard : setupGuards) if (level.getEntity(guard.getUUID()) == guard) guard.discard();
        before.forEach((p, prior) -> {
            if (level.getBlockState(p) == authored.get(p)) level.setBlock(p, prior, FLAGS);
        });
        before.clear();
    }

    void prepared() { before.clear(); setupGuards.clear(); }

    boolean matchesCell(BlockPos p, BlockState state) {
        var known = authored.get(p);
        var lid = reservedOutlets.get(p);
        // An opened outlet is air. A newly placed lid there is not our closed checkpoint.
        return known != null && state == known && (lid == null || (outlets & lid.bit()) == 0);
    }

    @Override public UUID id() { return scene.colonyId(); }

    @Override public List<Colony> parents(ServerLevel level) {
        var found = new ArrayList<Colony>();
        for (int i = 0; i < parentIds.size(); i++) {
            var c = session.lineageColony(level, i == 1);
            if (c != null) found.add(c);
        }
        return List.copyOf(found);
    }

    @Override public Predicate<AABB> bounds() {
        var b = scene.bounds().inflate(0, 8, 0);
        return a -> a.minX >= b.minX && a.maxX <= b.maxX && a.minY >= scene.bounds().minY && a.maxY <= b.maxY
                && a.minZ >= b.minZ && a.maxZ <= b.maxZ;
    }

    boolean current(ServerLevel level) { return session.scene() == scene && session.activeFlight() == this
            && level.getServer().isSameThread() && sky != null && level.getGameTime() >= clock; }

    @Override public boolean arenaReady(ServerLevel level, UUID arena, BlockPos origin) {
        return current(level) && id().equals(arena) && scene.origin().equals(origin);
    }

    boolean recognizes(ServerLevel level, Colony c) {
        int idx = parentIds.indexOf(c.getId());
        return current(level) && idx >= 0 && session.lineageColony(level, idx == 1) == c;
    }

    @Override public Phase8FlightRuntime.Weather weather(ServerLevel level, Colony c) {
        var sample = sky.at(level.getGameTime());
        return new Phase8FlightRuntime.Weather(sample.sky(), sample.raining());
    }

    /** The weather origin and the departure spell are separate saved witnesses. Never infer an
     * extra day from the current sky or trust a mismatched/overflowed history. */
    @Override public long firstDawn(ServerLevel level, Colony c, Phase8FlightProgress p) {
        long cutoff = p.dawnCutoff();
        if (cutoff < 0 || !recognizes(level, c) || !p.natal().equals(c.getId())
                || !p.course().mound().equals(c.getCenter()) || p.changedAt() > level.getGameTime()
                || p.spell() < sky.beganAt() || (p.spell() - sky.beganAt()) % Phase8SceneWeather.PERIOD
                        != Phase8SceneWeather.CLEAR_AFTER
                || sky.at(p.spell()).sky() % Phase8FlightClock.DAY_TICKS != Phase8FlightClock.DUSK_START
                || sky.at(cutoff).sky() % Phase8FlightClock.DAY_TICKS != Phase8FlightClock.DAWN_START)
            return -1;
        return cutoff;
    }

    @Override public boolean controlledPrepared(ServerLevel level, Colony c) {
        return controlledAt >= 0 && recognizes(level, c);
    }

    void enableControlled(ServerLevel level) {
        if (!current(level) || controlledAt >= 0)
            throw new IllegalStateException("The current exact 8B scene already has a weather schedule, or is unavailable.");
        controlledAt = clock = level.getGameTime();
        dirty();
    }

    boolean controlled() { return controlledAt >= 0; }

    boolean reservesOutlet(ServerLevel level, Colony c, BlockPos hole) {
        var lid = reservedOutlets.get(hole);
        return lid != null && lid.owner().equals(c.getId()) && recognizes(level, c);
    }

    private static int outletBit(int parent, Phase8FlankTrial.Side side) {
        return 1 << (parent * 2 + side.ordinal());
    }

    private int outletBit(Colony c, Phase8FlankTrial.Side side) {
        return outletBit(parentIds.indexOf(c.getId()), side);
    }

    @Override public boolean ownsFlank(ServerLevel level, Colony c, Phase8FlankTrial.Side side) {
        if (!recognizes(level, c)) return false;
        var f = Phase8FlankTrial.flank(c.getCenter(), side);
        if (!LandReady.round(level, f.plug(), 1) || !authored.containsKey(f.plug())) return false;
        BlockState expected = (outlets & outletBit(c, side)) == 0 ? plug() : Blocks.AIR.defaultBlockState();
        return level.getBlockState(f.plug()) == expected && level.getBlockEntity(f.plug()) == null
                && f.approach().stream().allMatch(pos -> LandReady.at(level, pos) && level.isEmptyBlock(pos));
    }

    @Override public boolean outletOpen(ServerLevel level, Colony c, Phase8FlankTrial.Side side) {
        return ownsFlank(level, c, side) && (outlets & outletBit(c, side)) != 0;
    }

    @Override public boolean writeOutlet(ServerLevel level, Colony c, Phase8FlankTrial.Side side, boolean open) {
        if (!ownsFlank(level, c, side) || outletOpen(level, c, side) == open) return false;
        var f = Phase8FlankTrial.flank(c.getCenter(), side);
        if (!level.isEmptyBlock(f.plug().above()) || !level.isEmptyBlock(f.plug().above(2))
                || !level.getEntitiesOfClass(LivingEntity.class, new AABB(f.plug()).expandTowards(0, 2, 0), LivingEntity::isAlive).isEmpty()) return false;
        for (var direction : Direction.Plane.HORIZONTAL) if (!level.getFluidState(f.plug().relative(direction)).isEmpty()) return false;
        if (!level.setBlock(f.plug(), open ? Blocks.AIR.defaultBlockState() : plug(), FLAGS)) return false;
        outlets ^= outletBit(c, side);
        clock = level.getGameTime();
        dirty();
        return true;
    }

    /** Read-only observations. None of these calls ticks the scene, refreshes contact or authorizes work. */
    public String diagnostics(UUID parent) { return runtime.diagnostics(parent); }
    public @Nullable Phase8FlightRuntime.LaunchObservation getLaunch(UUID member) { return runtime.getLaunch(member); }
    List<Phase8Settlement.PlotView> plots() { return settling.plots(); }
    @Nullable Phase8Settlement.Seal recordedSeal(UUID pair) { return settling.recordedSeal(pair); }

    @Override public List<Phase8Tandem.Pair> pairs() { return List.copyOf(pairs.values()); }

    @Override public boolean writePair(@Nullable Phase8Tandem.Pair prior, @Nullable Phase8Tandem.Pair next) {
        if (prior == null && next == null || prior != null && !prior.equals(pairs.get(prior.id()))) return false;
        if (prior != null && next == null) {
            if (settling.ownsPair(prior.id())) return false;
            pairs.remove(prior.id());
            worked.remove(prior.id());
            siteChoices.remove(prior.id());
        } else if (next != null) {
            if (prior == null && (pairs.size() >= 8 || pairs.containsKey(next.id())
                    || settling.ownsMember(next.female()) || settling.ownsMember(next.male())) || !matchesPair(next)
                    || prior != null && (!prior.id().equals(next.id()) || !prior.female().equals(next.female())
                        || !prior.male().equals(next.male()) || prior.pairedAt() != next.pairedAt()
                        || next.checkedAt() < prior.checkedAt())) return false;
            for (var other : pairs.values()) {
                if (prior != null && other.id().equals(prior.id())) continue;
                if (other.female().id().equals(next.female().id()) || other.male().id().equals(next.male().id())) return false;
            }
            pairs.put(next.id(), next);
            clock = Math.max(clock, next.checkedAt());
        }
        dirty();
        return true;
    }

    private boolean matchesPair(Phase8Tandem.Pair pair) {
        return parentIds.contains(pair.female().natal()) && parentIds.contains(pair.male().natal())
                && bounds().test(new AABB(pair.lastContact()));
    }

    /** Negative HOME witness, including a later session with no loaded child or natal departure row. */
    boolean recordsDeparture(UUID member) {
        if (settling.recordsDeparture(member)) return true;
        for (var pair : pairs.values()) {
            if (pair.female().id().equals(member) || pair.male().id().equals(member)) return true;
        }
        return false;
    }

    @Override public boolean settlementOwns(UUID pair) { return settling.ownsPair(pair); }
    @Override public boolean settlementOwnsMember(Phase8Tandem.Member member) { return settling.ownsMember(member); }

    @Override public @Nullable BlockPos nextWaypoint(ServerLevel level, Phase8Tandem.Pair pair,
            TermiteAlateEntity female, TermiteAlateEntity male) {
        if (!pair.equals(pairs.get(pair.id())) || settlementOwns(pair.id())) return null;
        var target = nearestSite(level, pair, female.blockPosition());
        if (target == null) return null;
        var from = female.blockPosition();
        Vec3 step = Vec3.atBottomCenterOf(target).subtract(Vec3.atBottomCenterOf(from));
        double len = step.horizontalDistance();
        var goal = len <= 7 ? target : BlockPos.containing(Vec3.atBottomCenterOf(from).add(step.scale(7 / len)));
        // This is a direction, not authorization to enter. The tandem controller inspects the
        // actual native path and can try adjacent waypoints around an obstructed intermediate cell.
        return bounds().test(new AABB(goal)) && LandReady.at(level, goal) ? goal : null;
    }

    private @Nullable BlockPos nearestSite(ServerLevel level, Phase8Tandem.Pair pair, BlockPos here) {
        long now = level.getGameTime();
        var previous = siteChoices.get(pair.id());
        if (previous != null && now - previous.checked < 15) return previous.mouth;
        BlockPos nearest = null;
        double distance = Double.POSITIVE_INFINITY;
        for (int i = 0; i < Phase8Arena.PLOTS; i++) {
            if (!settling.available(level, this, pair.id(), i)) continue;
            var p = settling.geometry(i).mouth();
            double d = here.distSqr(p);
            if (d < distance) { nearest = p; distance = d; }
        }
        siteChoices.put(pair.id(), new SiteChoice(now, nearest));
        return nearest;
    }

    @Override public @Nullable Phase8Settlement.Pair currentPair(ServerLevel level, UUID pairId) {
        var p = pairs.get(pairId);
        if (!current(level) || p == null) return null;
        if (!(level.getEntity(p.female().id()) instanceof TermiteAlateEntity female)
                || !(level.getEntity(p.male().id()) instanceof TermiteAlateEntity male)) return null;
        var f = Phase8Development.departedBody(level, female);
        var m = Phase8Development.departedBody(level, male);
        if (f == null || m == null || f.progress().stage() != Phase8FlightProgress.Stage.GROUNDED
                || m.progress().stage() != Phase8FlightProgress.Stage.GROUNDED || m.starter() == null
                || f.progress().shedAt() > p.pairedAt() || m.progress().shedAt() > p.pairedAt()
                || m.starter().key().departedAt() > p.pairedAt()
                || !p.female().id().equals(f.progress().member()) || !p.female().natal().equals(f.progress().natal())
                || !p.male().id().equals(m.progress().member()) || !p.male().natal().equals(m.progress().natal())) return null;
        var receipt = m.starter();
        return new Phase8Settlement.Pair(p.id(), new Phase8Settlement.Founder(p.female().natal(), p.female().id()),
                new Phase8Settlement.Founder(p.male().natal(), p.male().id()), new Phase8Settlement.Starter(receipt.token(),
                    p.male().natal(), p.male().id(), receipt.source(), receipt.key().generation(), receipt.key().departedAt(), receipt.observedAt()), p.pairedAt());
    }

    @Override public boolean publishedBirth(ServerLevel level, Phase8Settlement.Seal seal) {
        return Phase8DaughterBinding.hasPublishedBirth(level, seal);
    }

    @Override public boolean confirmedDeath(ServerLevel level, Phase8Settlement.Founder member) {
        var receipt = Phase8Development.departureFor(level, member.natal(), member.member());
        return receipt != null && receipt.diedAt() >= 0;
    }

    @Override public void trySettle(ServerLevel level, Phase8Tandem.Pair pair, TermiteAlateEntity female, TermiteAlateEntity male) {
        if (!pair.equals(pairs.get(pair.id())) || !current(level)) return;
        Long oldWork = worked.put(pair.id(), level.getGameTime());
        if (oldWork != null && oldWork == level.getGameTime()) return;
        var sealed = settling.recordedSeal(pair.id());
        if (sealed != null) { finish(level, sealed); return; }
        if (!settling.ownsPair(pair.id())) {
            for (int i = 0; i < Phase8Arena.PLOTS; i++) {
                var at = settling.geometry(i).mouth();
                if (female.blockPosition().distSqr(at) <= 9 && male.blockPosition().distSqr(at) <= 9
                        && settling.reserve(level, this, pair.id(), i) != null) {
                    female.getNavigation().stop();
                    male.getNavigation().stop();
                    break;
                }
            }
            return;
        }
        var work = settling.work(level, this, pair.id());
        if (work == null) return;
        var g = settling.geometry(work.plot());
        if (work.target() != null) {
            var actor = work.worker() == Sex.FEMALE ? female : male;
            if (approach(level, actor, g, work.openCells(), work.stand()))
                settling.dig(level, this, pair.id(), actor, work.target());
        } else {
            var room = g.room().getFirst();
            approach(level, female, g, work.openCells(), room);
            approach(level, male, g, work.openCells(), g.mouth().below());
            var proof = settling.seal(level, this, pair.id(), male);
            if (proof != null) finish(level, proof);
        }
    }

    private boolean approach(ServerLevel level, TermiteAlateEntity body, Phase8Settlement.Geometry g,
            List<BlockPos> opened, BlockPos target) {
        if (target == null || !opened.contains(target)) return false;
        var at = body.blockPosition();
        if (!opened.contains(at)) {
            if (body.position().distanceToSqr(Vec3.atBottomCenterOf(g.mouth())) > 81
                    || !opened.contains(g.mouth())) return false;
            // A native goal may finish just short of the mouth. Use one supported cardinal step for
            // its last cell (two for a diagonal), both before the first bite and after the shaft opens.
            int cells = at.distManhattan(g.mouth());
            if (cells <= 2 && at.getY() == g.mouth().getY() && supported(level, at)) {
                var step = cells == 1 ? g.mouth() : chooseCollar(level, body, g.mouth());
                if (step != null && at.distManhattan(step) == 1) {
                    body.getNavigation().stop();
                    moveToward(level, body, step);
                    return false;
                }
            }
            if (!body.getNavigation().isDone() || Math.floorMod(level.getGameTime() + body.getId(), 10) != 0)
                return false;
            var goal = supported(level, g.mouth()) ? g.mouth() : chooseCollar(level, body, g.mouth());
            if (goal != null && LandReady.round(level, at, 10)) {
                var path = body.getNavigation().createPath(goal, 0);
                if (path == null || !path.canReach() || !goal.equals(path.getTarget()) || path.getNodeCount() > 14) return false;
                for (int i = 0; i < path.getNodeCount(); i++) {
                    var node = path.getNode(i).asBlockPos();
                    if (!bounds().test(new AABB(node)) || !LandReady.at(level, node) || !level.getFluidState(node).isEmpty())
                        return false;
                }
                body.getNavigation().moveTo(path, 1);
            }
            return false;
        }
        if (at.equals(target) && body.position().distanceToSqr(Vec3.atBottomCenterOf(target)) < .025) return true;
        var next = nextOpen(at, target, opened);
        if (next == null) return false;
        body.getNavigation().stop();
        moveToward(level, body, next);
        return false;
    }

    private static boolean supported(ServerLevel level, BlockPos pos) {
        var floor = pos.below();
        return LandReady.at(level, pos) && level.isEmptyBlock(pos) && level.getFluidState(floor).isEmpty()
                && level.getBlockState(floor).isFaceSturdy(level, floor, Direction.UP);
    }

    private static @Nullable BlockPos chooseCollar(ServerLevel level, TermiteAlateEntity body, BlockPos mouth) {
        BlockPos best = null;
        double distance = Double.POSITIVE_INFINITY;
        for (var dir : Direction.Plane.HORIZONTAL) {
            var p = mouth.relative(dir);
            double away = body.blockPosition().distSqr(p);
            if (away < distance && supported(level, p)) { best = p; distance = away; }
        }
        return best;
    }

    private void moveToward(ServerLevel level, TermiteAlateEntity body, BlockPos next) {
        var at = body.blockPosition();
        if (at.distManhattan(next) > 1 || !LandReady.round(level, at, 1) || !LandReady.at(level, next)) return;
        if (next.getY() > at.getY() && !hasGrip(level, at)) return;
        var destination = Vec3.atBottomCenterOf(next);
        // A small body can enter an open cell while still straddling its previous solid rim.
        // Turn only after its entire cross section fits the next face, never cut a corner.
        var box = body.getBoundingBox();
        if (at.getY() != next.getY() && (box.minX < at.getX() || box.maxX > at.getX() + 1
                || box.minZ < at.getZ() || box.maxZ > at.getZ() + 1)) {
            destination = new Vec3(at.getX() + .5, body.getY(), at.getZ() + .5);
        } else if (at.getY() == next.getY() && (box.maxY > at.getY() + 1
                || at.getX() == next.getX() && (box.minX < at.getX() || box.maxX > at.getX() + 1)
                || at.getZ() == next.getZ() && (box.minZ < at.getZ() || box.maxZ > at.getZ() + 1))) {
            destination = Vec3.atBottomCenterOf(at);
        }
        Vec3 delta = destination.subtract(body.position());
        if (delta.length() > .15) delta = delta.normalize().scale(.15);
        AABB swept = body.getBoundingBox().expandTowards(delta);
        if (!bounds().test(swept) || !level.getWorldBorder().isWithinBounds(swept)
                || level.containsAnyLiquid(swept) || !level.noCollision(body, swept)) return;
        body.setDeltaMovement(Vec3.ZERO); // no saved no-gravity flag or teleport
        body.move(MoverType.SELF, delta);
    }

    private static boolean hasGrip(ServerLevel level, BlockPos at) {
        for (var side : Direction.Plane.HORIZONTAL) {
            var wall = at.relative(side);
            if (level.getFluidState(wall).isEmpty()
                    && level.getBlockState(wall).isFaceSturdy(level, wall, side.getOpposite())) return true;
        }
        return false;
    }

    private static @Nullable BlockPos nextOpen(BlockPos from, BlockPos to, List<BlockPos> open) {
        if (from.equals(to)) return to;
        var queue = new ArrayDeque<BlockPos>();
        var path = new HashMap<BlockPos, BlockPos>();
        queue.add(from); path.put(from, from);
        while (!queue.isEmpty()) {
            var p = queue.remove();
            for (var direction : Direction.values()) {
                var n = p.relative(direction);
                if (!open.contains(n) || path.putIfAbsent(n, p) != null) continue;
                if (n.equals(to)) {
                    while (!path.get(n).equals(from)) n = path.get(n);
                    return n;
                }
                queue.add(n);
            }
        }
        return null;
    }

    private void finish(ServerLevel level, Phase8Settlement.Seal seal) {
        if (acknowledged.contains(seal.pair())) return;
        boolean published = publishedBirth(level, seal);
        if (!published) {
            if (settling.bound(seal.pair())) return; // a torn save cannot mint an already-published child again
            if (settling.rejectUnboundDeath(level, this, seal.pair())) {
                dropPair(seal.pair());
                com.antcolonies.savanna.SavannaMod.LOGGER.info("[p8-8b] pair={} physical seal rejected before any daughter: confirmed departure death", seal.pair());
                return;
            }
            // A new bind still needs the exact original current reciprocal pair and both departed bodies.
            if (!pairs.containsKey(seal.pair()) || currentPair(level, seal.pair()) == null) return;
            var room = settling.geometry(seal.plot()).room();
            var queenCell = room.stream().min(Comparator.comparingDouble(p -> room.stream()
                    .mapToDouble(q -> p.distSqr(q)).sum())).orElseThrow();
            var kingCell = room.stream().filter(p -> !p.equals(queenCell)).min(Comparator.comparingDouble(queenCell::distSqr)).orElseThrow();
            if (Phase8DaughterBinding.bindSealed(level, settling, this, seal, queenCell, kingCell) == null) return;
        }
        if (settling.acknowledgeBound(level, this, seal) && Phase8Development.finishVerifiedSettlement(level, seal)) {
            acknowledged.add(seal.pair());
            dropPair(seal.pair());
            com.antcolonies.savanna.SavannaMod.LOGGER.info("[p8-8b] exact sealed daughter={} pair={} starter={} tick={} mode={}",
                    seal.daughter(), seal.pair(), seal.starter().token(), seal.sealedAt(), controlled() ? "controlled" : "hands-off");
        }
    }

    private void dropPair(UUID id) {
        worked.remove(id);
        siteChoices.remove(id);
        if (pairs.remove(id) != null) dirty();
    }

    boolean isJournal(UUID arena, Phase8Settlement journal) { return id().equals(arena) && settling == journal; }

    boolean recordedChild(UUID child) { return settling.recordedChild(child) != null; }

    boolean committed(Phase8Settlement.Seal proof) { return proof != null && proof.equals(settling.recordedSeal(proof.pair())); }

    boolean matchesPointer(UUID arena, int plot, UUID pair, UUID daughter, long sealedAt) {
        var proof = settling.recordedSeal(pair);
        return proof != null && settling.bound(pair) && proof.arena().equals(arena) && proof.plot() == plot && proof.daughter().equals(daughter)
                && proof.sealedAt() == sealedAt;
    }

    boolean initialSeal(ServerLevel level, Phase8Settlement.Seal proof) { return settling.hasExactSeal(level, this, proof); }

    boolean matchesBirth(BirthOrigin b) {
        var proof = settling.recordedChild(b.daughter());
        return proof != null && proof.arena().equals(b.arena()) && proof.plot() == b.plot() && proof.pair().equals(b.pair())
                && proof.center().asLong() == b.site() && proof.female().natal().equals(b.queenNatal())
                && proof.female().member().equals(b.queenMember()) && proof.male().natal().equals(b.kingNatal())
                && proof.male().member().equals(b.kingMember()) && proof.starter().token().equals(b.starter())
                && proof.starter().source().asLong() == b.starterSource()
                && proof.starter().generation() == b.starterGeneration()
                && proof.starter().tick() == b.startDeparture() && proof.starter().observedAt() == b.starterObservedAt()
                && proof.sealedAt() == b.sealedAt();
    }

    void tick(ServerLevel level) {
        if (!current(level)) return;
        // Canonical seal resolution is independent of the ephemeral C3 ticker and of a removed reciprocal row.
        if (level.getGameTime() % 20 == 0) for (var state : settling.plots()) {
            var seal = settling.recordedSeal(state.pair());
            if (seal != null) finish(level, seal);
        }
        runtime.tick(level, this);
        for (var state : settling.plots()) {
            if (!state.stage().equals("DIGGING")) continue;
            var p = pairs.get(state.pair());
            if (p == null) continue;
            if (settling.release(level, this, p.id()) || level.getGameTime() % 30 == 0 && settling.releaseAltered(level, this, p.id())) {
                dropPair(p.id());
                continue;
            }
            if (level.getEntity(p.female().id()) instanceof TermiteAlateEntity female
                    && level.getEntity(p.male().id()) instanceof TermiteAlateEntity male)
                trySettle(level, p, female, male);
        }
    }

    @Override public void dirty() { clock = Math.max(clock, settling.savedClock()); session.setDirty(); }

    String status(ServerLevel level) {
        if (sky == null || level.getGameTime() < clock) return "private clock unavailable; all 8B transitions held";
        return (controlled() ? "prepared eligibility; " : "unassisted rules (not a readiness guarantee); ")
                + "private " + (sky.at(level.getGameTime()).raining() ? "rain" : "clear sky") + " t+" + (level.getGameTime() - sky.beganAt()) + "; open exits " + Integer.bitCount(outlets)
                + "; paired rows " + pairs.size() + "; claim receipts " + settling.plots() + daughterStatus(level)
                + Phase8FlightReadout.describe(level, this, parentIds);
    }

    /** Keep the useful part in the last visible chat lines. Never scan a room, claim food or advance a clock here. */
    String growthStatus(ServerLevel level) {
        if (!current(level)) return "\nPrivate clock unavailable; no progress assumed.";
        var out = new StringBuilder("\nPrivate t+").append(level.getGameTime() - sky.beganAt())
                .append(controlled() ? " (controlled)" : " (normal rules)");
        for (int i = 0; i < parentIds.size(); i++) {
            var parent = session.lineageColony(level, i == 1);
            out.append(i == 0 ? "\nFirst: " : "\nSecond: ");
            var care = FoodCycle.nutrition(parent);
            if (parent == null || !parent.getId().equals(parentIds.get(i)) || care == null) {
                out.append("household unavailable");
                continue;
            }
            out.append("workers ").append(parent.getCount(Caste.WORKER));
            if (!controlled()) out.append('/').append(Phase8Development.WORKER_THRESHOLD);
            out.append(", guards minor/major ").append(parent.getCount(Rank.MINOR.caste()))
                    .append('/').append(parent.getCount(Rank.MAJOR.caste()))
                    .append(", brood meals ").append(care.broodMeals());
            if (!parent.royalLineage().orElseThrow().hasLivingPair()) out.append(", incomplete royal pair");
        }
        return out.append("\nView: /termites trial lookout parent").toString();
    }

    private String daughterStatus(ServerLevel level) {
        var text = new StringBuilder();
        for (var plot : settling.plots()) {
            if (!settling.bound(plot.pair())) continue;
            var child = ColonyManager.get(level).getColony(plot.reservedDaughter());
            var starter = child == null ? null : Phase8StarterGarden.status(level, child);
            text.append(" | daughter ").append(plot.plot() + 1).append(": starter ")
                    .append(starter == null ? "not resolved" : starter.name().toLowerCase(java.util.Locale.ROOT));
            var first = child == null ? null : Phase8StarterGarden.firstComb(level, child);
            if (first != null) text.append("; first comb ").append(first.bed().toShortString()).append(" t")
                    .append(first.packedAt()).append(first.threadsAt() < 0 ? ", threads not witnessed" : ", threads t" + first.threadsAt());
        }
        return text.toString();
    }

    boolean hasClaims() { return !pairs.isEmpty() || !settling.plots().isEmpty() || outlets != 0; }

    CompoundTag save() {
        var tag = new CompoundTag();
        tag.putInt("format", packedLids ? FORMAT : LEGACY_FORMAT);
        if (packedLids) tag.putString("outletPalette", PALETTE);
        tag.putUUID("owner", id());
        tag.putLong("clock", clock);
        tag.putLong("controlledAt", controlledAt);
        tag.putLong("beganAt", sky.beganAt());
        tag.putLong("skyBase", sky.skyBase());
        tag.putInt("outlets", outlets);
        var rows = new ListTag();
        pairs.values().forEach(p -> rows.add(p.save()));
        tag.put("pairs", rows);
        tag.put("plots", settling.save());
        return tag;
    }

    private static boolean same(Phase8Tandem.Member actual, Phase8Settlement.Founder claimed, Sex sex) {
        return actual.sex() == sex && actual.id().equals(claimed.member()) && actual.natal().equals(claimed.natal());
    }

    private static boolean agrees(Phase8Tandem.Pair contact, Phase8Settlement.Pair claim, long started) {
        return contact.id().equals(claim.id()) && contact.pairedAt() == claim.pairedAt() && contact.pairedAt() <= started
                && claim.starter().tick() <= contact.pairedAt()
                && same(contact.female(), claim.female(), Sex.FEMALE) && same(contact.male(), claim.male(), Sex.MALE);
    }

    static @Nullable Phase8FlightScene read(CompoundTag tag, TermiteSandboxSession session,
            TermiteSandboxSession.Scene scene, List<UUID> parents) {
        if (!tag.contains("format", Tag.TAG_INT)) return null;
        boolean packed = tag.getInt("format") == FORMAT;
        if (packed) {
            if (!tag.contains("outletPalette", Tag.TAG_STRING) || !PALETTE.equals(tag.getString("outletPalette"))
                    || tag.size() != KEYS.size() + 1 || !tag.getAllKeys().containsAll(KEYS)) return null;
        } else if (tag.getInt("format") != LEGACY_FORMAT || !tag.getAllKeys().equals(KEYS)) return null;
        if (!tag.hasUUID("owner") || !scene.colonyId().equals(tag.getUUID("owner"))
                || !tag.contains("clock", Tag.TAG_LONG) || !tag.contains("controlledAt", Tag.TAG_LONG) || !tag.contains("beganAt", Tag.TAG_LONG) || !tag.contains("skyBase", Tag.TAG_LONG)
                || !tag.contains("outlets", Tag.TAG_INT) || !tag.contains("plots", Tag.TAG_COMPOUND)
                || !(tag.get("pairs") instanceof ListTag list) || list.size() > 8) return null;
        long clock = tag.getLong("clock"), controlled = tag.getLong("controlledAt"), began = tag.getLong("beganAt");
        int outlets = tag.getInt("outlets");
        if (clock < 0 || began < 0 || began > clock || controlled < -1 || controlled > clock
                || controlled >= 0 && controlled < began || outlets < 0 || outlets >= 1 << (parents.size() * 2)) return null;
        var plot = Phase8Settlement.read(tag.getCompound("plots"), scene.colonyId(), scene.origin(), Set.copyOf(parents), clock);
        if (!plot.operational() || !plot.authenticatedStarterSources()) return null;
        var out = new Phase8FlightScene(session, scene, parents, plot, packed);
        out.clock = clock;
        out.controlledAt = controlled;
        try { out.sky = new Phase8SceneWeather(began, tag.getLong("skyBase")); }
        catch (IllegalArgumentException unsupported) { return null; }
        out.outlets = outlets;
        var members = new HashSet<UUID>();
        for (Tag raw : list) {
            if (!(raw instanceof CompoundTag row)) return null;
            var pair = Phase8Tandem.Pair.read(row, clock).orElse(null);
            if (pair == null || !out.matchesPair(pair) || !members.add(pair.female().id())
                    || !members.add(pair.male().id()) || out.pairs.putIfAbsent(pair.id(), pair) != null) return null;
        }
        for (var row : plot.plots()) {
            var p = out.pairs.get(row.pair());
            if (row.stage().equals("DIGGING") && p == null) return null;
            if (p != null) {
                var claim = plot.claimPair(row.pair());
                if (claim == null || !agrees(p, claim, row.started())) return null;
            }
        }
        for (var contact : out.pairs.values()) {
            if (!plot.ownsPair(contact.id()) && (plot.ownsMember(contact.female()) || plot.ownsMember(contact.male())))
                return null;
        }
        return out;
    }
}
