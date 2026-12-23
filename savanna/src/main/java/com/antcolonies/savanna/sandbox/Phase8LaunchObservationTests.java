package com.antcolonies.savanna.sandbox;

import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import com.antcolonies.colony.Colony;
import com.antcolonies.colony.LandReady;
import com.antcolonies.colony.LineageBrood.Sex;
import com.antcolonies.entity.AbstractAntEntity;
import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.block.FungusCombBlock;
import com.antcolonies.savanna.colony.Phase8Development;
import com.antcolonies.savanna.colony.Phase8FlankTrial;
import com.antcolonies.savanna.colony.Phase8FlankTrial.Side;
import com.antcolonies.savanna.colony.Phase8FlightClock;
import com.antcolonies.savanna.colony.SavannaParts;
import com.antcolonies.savanna.entity.TermiteAlateEntity;
import com.antcolonies.savanna.entity.TermiteSoldierEntity;
import com.antcolonies.savanna.entity.TermiteWorkerEntity;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.navigation.GroundPathNavigation;
import net.minecraft.world.level.PathNavigationRegion;
import net.minecraft.world.level.pathfinder.Node;
import net.minecraft.world.level.pathfinder.PathFinder;
import net.minecraft.world.level.pathfinder.WalkNodeEvaluator;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Additive, identical before/after observation. Not a success test for launch or lineage.
 * Preparation is the existing live-smoke recipe per parent. No actor, AI, aperture, proof, or weather
 * is set by the observer after setup. All cold paths are discarded, never installed.
 */
@GameTestHolder(SavannaMod.MODID)
@PrefixGameTestTemplate(false)
public final class Phase8LaunchObservationTests {
    private static final int END = 61_220;
    private static final Phase8FlightClock.LaunchGates CLOCK = new Phase8FlightClock.LaunchGates(true, true, true, false);

    @GameTest(template = "arena", batch = "p8_launch_observe", timeoutTicks = END + 150, skyAccess = true)
    public static void phase8ObserveTwoParentLaunchAndClosure(GameTestHelper h) {
        var l = h.getLevel();
        var session = TermiteSandboxSession.get(l);
        session.startLineage(l, h.absolutePos(new BlockPos(32, 30, 24)), TermiteSandboxSession.Kind.LINEAGE_FLIGHT_PAIR);
        var host = session.activeFlight();
        var parents = host.parents(l);
        h.assertTrue(parents.size() == 2, "No exact pair of current parents");
        session.prepareRetainedPair(l, false);
        session.prepareRetainedPair(l, true);
        session.prepareFlightWeather(l);
        long start = l.getGameTime();
        var observations = new HashMap<UUID, Map<Side, Counts>>();
        var shadow = new HashSet<String>();
        for (var c : parents) {
            observations.put(c.getId(), new EnumMap<>(Side.class));
            for (var side : Side.values()) observations.get(c.getId()).put(side, new Counts());
            var roster = Phase8Development.loadedHomeAdults(l, c);
            SavannaMod.LOGGER.info("[p8-watch] mode=prepared-two seed={} start={} parent={} center={} cadence={} actors={}",
                    l.getSeed(), start, c.getId(), c.getCenter(), Math.floorMod(c.getId().hashCode(), 20),
                    roster.stream().map(a -> a.sex() + ":" + a.getUUID()).toList());
        }
        h.runAfterDelay(24000, () -> parents.forEach(c -> stock(l, c)));
        int[] samples = {0};
        h.onEachTick(() -> {
            int dt = (int) (l.getGameTime() - start);
            if (dt < 24001 || dt > END) return;
            samples[0]++;
            for (var c : parents) {
                var clock = Phase8Development.flightClock(l, c, host.id(), CLOCK);
                boolean edge = dt == 24001 || dt == 25201 || dt == 27001 || dt == 36201
                        || dt == 49201 || dt == 51001 || dt == 60201 || dt == END;
                if (edge) {
                    SavannaMod.LOGGER.info("[p8-watch] t={} dt={} parent={} clock={} home={} issued={} pairs={}",
                            l.getGameTime(), dt, c.getId(), clock, Phase8Development.loadedHomeAdults(l, c).size(),
                            Phase8Development.issuedDepartureMembers(l, c, host.id()), host.pairs().size());
                }
                boolean due = l.getGameTime() % 20 == Math.floorMod(c.getId().hashCode(), 20);
                if (clock != null && clock.preparationOpen() && due && (dt <= 27001 || dt >= 48001)) {
                    for (var a : Phase8Development.loadedHomeAdults(l, c)) {
                        if (a.sex() != Sex.MALE || !a.onGround()) continue;
                        var state = l.getBlockState(a.blockPosition());
                        int layers = state.getBlock() instanceof FungusCombBlock ? FungusCombBlock.layers(state) : 0;
                        if (shadow.add(a.getUUID() + "/" + layers)) trace(l, c, a, layers);
                    }
                }
                for (var side : Side.values()) {
                    var tally = observations.get(c.getId()).get(side);
                    if (host.outletOpen(l, c, side)) {
                        tally.open++;
                        if (clock != null && !clock.preparationOpen()) tally.closure(l, c, side);
                    }
                    if (dt == END) SavannaMod.LOGGER.info("[p8-watch] END parent={} side={} openNow={} openTicks={} "
                                    + "closeDemand={} bothPhysical={} clearBoth={} longestClearBoth={} exterior={} "
                                    + "exteriorBoth={} mouth={} notLoaded={} firstExterior={}",
                            c.getId(), side, host.outletOpen(l, c, side), tally.open, tally.request, tally.both,
                            tally.bothSafe, tally.longest, tally.exterior, tally.exteriorBoth, tally.mouth, tally.unloaded, tally.first);
                }
            }
            if (dt == END) {
                h.assertTrue(samples[0] == END - 24000, "Interrupted observations: " + samples[0]);
                SavannaMod.LOGGER.info("[p8-watch] observation-complete samples={} (not a positive launch assertion)", samples[0]);
                h.succeed();
            }
        });
    }

    static void stock(ServerLevel l, Colony c) {
        var garden = c.part(SavannaParts.FUNGUS_GARDEN).orElseThrow();
        var beds = c.nest().getFoodStoreCells(l).stream().filter(l::isEmptyBlock).limit(8).toList();
        int placed = 0;
        for (var bed : beds) for (int i = 0; i < 3; i++)
            if (c.food().depositCarried(l, bed, c.food().harvestedPiece())) placed++;
        garden.setAgeingSpeedForTests(100000);
        garden.grow(l);
        garden.setAgeingSpeedForTests(0);
        for (int i = 0; i < 10000 && garden.harvestTips() < Math.min(12, placed); i++) garden.grow(l);
        garden.setAgeingSpeedForTests(1);
        SavannaMod.LOGGER.info("[p8-watch] prepared-stock t={} parent={} beds={} placed={} tips={}",
                l.getGameTime(), c.getId(), beds.size(), placed, garden.harvestTips());
    }

    // Counts the two actual posts (any physically eligible colony bodies, NOT an inferred runtime assignment).
    private static final class Counts {
        int open, request, both, bothSafe, longest, run, exterior, exteriorBoth, mouth, unloaded;
        long last = -1;
        String first = "-";

        void closure(ServerLevel l, Colony c, Side side) {
            request++;
            var f = Phase8FlankTrial.flank(c.getCenter(), side);
            var out = f.plug().above();
            if (!LandReady.round(l, out, 6)) {
                unloaded++;
                return;
            }
            boolean worker = !l.getEntitiesOfClass(TermiteWorkerEntity.class, new AABB(f.worker()),
                    w -> at(c, w, f.worker()) && !w.hasFullMandibles()).isEmpty();
            boolean guard = !l.getEntitiesOfClass(TermiteSoldierEntity.class, new AABB(f.guard()),
                    s -> at(c, s, f.guard())).isEmpty();
            boolean staffed = worker && guard;
            boolean occupied = !l.getEntitiesOfClass(LivingEntity.class, new AABB(f.plug())
                    .minmax(new AABB(f.plug().above(2))).inflate(.025), LivingEntity::isAlive).isEmpty();
            var outside = l.getEntitiesOfClass(AbstractAntEntity.class, new AABB(out).inflate(6, 1, 6),
                    a -> a.isAlive() && c.getId().equals(a.getColonyId()) && a.getBoundingBox().maxY > out.getY()
                            && !c.nest().isInside(l, a.blockPosition()));
            if (staffed) both++;
            if (occupied) mouth++;
            if (!outside.isEmpty()) {
                exterior++;
                if (staffed) exteriorBoth++;
                if (first.equals("-")) {
                    var a = outside.getFirst();
                    first = a.getUUID() + "@" + a.blockPosition() + ":" + a.runningGoals();
                }
            }
            if (staffed && !occupied && outside.isEmpty()) {
                bothSafe++;
                run = last + 1 == l.getGameTime() ? run + 1 : 1;
                longest = Math.max(run, longest);
                last = l.getGameTime();
            }
        }

        private static boolean at(Colony c, AbstractAntEntity a, BlockPos post) {
            return a.isAlive() && !a.isPassenger() && !a.isDowned() && !a.isPinned() && a.onGround()
                    && c.getId().equals(a.getColonyId()) && a.blockPosition().equals(post);
        }
    }

    private static final class Start extends WalkNodeEvaluator {
        int fan = -1;
        @Override public int getNeighbors(Node[] nodes, Node start) {
            int result = super.getNeighbors(nodes, start);
            if (fan == -1) fan = result;
            return result;
        }
    }

    static void trace(ServerLevel l, Colony parent, TermiteAlateEntity a, int layers) {
        var old = a.getNavigation().getPath();
        var here = a.blockPosition();
        if (!LandReady.round(l, here, 24)) return;
        for (var side : Side.values()) {
            var end = Phase8FlankTrial.flank(parent.getCenter(), side).worker();
            var region = new PathNavigationRegion(l, here.offset(-24, -24, -24), here.offset(24, 24, 24));
            var search = new Start();
            search.setCanPassDoors(true);
            var path = new PathFinder(search, 256).findPath(region, a, Set.of(end), 16, 0, 1f);
            var cold = new GroundPathNavigation(a, l).createPath(end, 0);
            SavannaMod.LOGGER.info("[p8-shadow] t={} id={} feet={} box={} layers={} cell={} ceiling={} side={} "
                            + "start={} type={} fan={} coldReach={} coldN={} liveDone={}",
                    l.getGameTime(), a.getUUID(), a.position(), a.getBoundingBox(), layers, l.getBlockState(here),
                    l.getBlockState(here.above()), side, path == null ? null : path.getNode(0).asBlockPos(),
                    path == null ? null : path.getNode(0).type, search.fan, cold != null && cold.canReach(),
                    cold == null ? 0 : cold.getNodeCount(), old == null || old.isDone());
        }
        if (old != a.getNavigation().getPath()) throw new AssertionError("Shadow route disturbed a live body");
    }
}
