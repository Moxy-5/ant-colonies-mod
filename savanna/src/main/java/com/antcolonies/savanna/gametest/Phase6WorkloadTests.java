package com.antcolonies.savanna.gametest;

import java.util.Arrays;
import java.util.Comparator;
import java.util.TreeMap;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

import com.antcolonies.colony.Caste;
import com.antcolonies.colony.Colony;
import com.antcolonies.colony.ColonyManager;
import com.antcolonies.colony.FoodStore;
import com.antcolonies.colony.ForagingHoles;
import com.antcolonies.debug.Perf;
import com.antcolonies.gametest.TestClock;
import com.antcolonies.gametest.TestIsolation;
import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.block.FungusCombBlock;
import com.antcolonies.savanna.colony.FoodCycle;
import com.antcolonies.savanna.colony.FungusGarden;
import com.antcolonies.savanna.colony.Galleries;
import com.antcolonies.savanna.colony.Nutrition;
import com.antcolonies.savanna.colony.SavannaParts;
import com.antcolonies.savanna.entity.TermiteQueenEntity;
import com.antcolonies.savanna.entity.TermiteSoldierEntity;
import com.antcolonies.savanna.entity.TermiteWorkerEntity;
import com.antcolonies.savanna.sandbox.TermiteGrowthScene;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.ai.goal.WrappedGoal;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Sequential single-test shards only: the timer and path counters cover the whole server. */
@GameTestHolder(SavannaMod.MODID)
@PrefixGameTestTemplate(false)
public final class Phase6WorkloadTests {
    private static final boolean DIAGNOSE = Boolean.getBoolean("antcolonies.phase6.diagnoseWorkload");
    private static final int WARMUP = 600;
    private static final int SAMPLE = 2400;
    private static final int SAMPLE_INTERVAL = 5;
    private static final String MINOR = TermiteSoldierEntity.Rank.MINOR.caste();
    private static final String MAJOR = TermiteSoldierEntity.Rank.MAJOR.caste();

    @GameTest(template = "arena", timeoutTicks = WARMUP + SAMPLE + 100, skyAccess = true)
    public static void phase6PerfOriginal(GameTestHelper h) {
        run(h, false);
    }

    @GameTest(template = "arena", timeoutTicks = WARMUP + SAMPLE + 100, skyAccess = true)
    public static void phase6PerfCathedral(GameTestHelper h) {
        run(h, true);
    }

    private static void run(GameTestHelper h, boolean cathedral) {
        TestClock.still(h, 0);
        ServerLevel level = h.getLevel();
        BlockPos start = h.absolutePos(new BlockPos(32, 14, 32));
        var colony = ColonyManager.get(level).getColony(TermiteGrowthScene.start(level, start, UUID.randomUUID(), cathedral, 42));
        colony.setRainForTests(false);
        level.setWeatherParameters(8000, 0, false, false);
        Galleries.of(colony).setSwitchForTests(false);
        colony.population().setOnForTests(true);
        colony.population().setViewersForTests(List.of(Vec3.atCenterOf(start.east(16).above(2))));

        long now = level.getGameTime();
        // Match 30 young, 70 middle, 100 older, half of each form. The scene creates four of each age.
        int[] extra = {26, 66, 96};
        int[] age = {1000, 90_000, 210_000};
        for (int i = 0; i < extra.length; i++) {
            colony.population().addNewMembers(Caste.WORKER, now - age[i], extra[i] / 2);
            colony.population().addSecondWorkers(now - age[i], extra[i] / 2);
        }
        colony.population().addNewMembers(MINOR, now, 38);
        colony.population().addNewMembers(MAJOR, now, 12);
        var queen = (TermiteQueenEntity) colony.getQueen(level);
        queen.setSize(1.0F);
        var garden = colony.part(SavannaParts.FUNGUS_GARDEN).orElseThrow();
        prepare(h, colony, garden, cathedral);
        var reader = new Workload(h, colony, queen, garden, cathedral);
        h.onEachTick(reader::tick);
    }

    private static void prepare(GameTestHelper h, Colony colony, FungusGarden garden, boolean cathedral) {
        var level = h.getLevel();
        var nest = colony.nest();
        for (var room : nest.getGardens(level).stream().skip(1).toList()) {
            for (BlockPos p : room.cells())
                level.setBlock(p, Blocks.AIR.defaultBlockState(), 3);
        }
        for (var tunnel : nest.ownForagingTunnels(level)) {
            for (BlockPos p : tunnel.tunnel())
                level.setBlock(p, Blocks.AIR.defaultBlockState(), 3);
            level.setBlock(tunnel.hole(), Blocks.AIR.defaultBlockState(), 3);
        }
        nest.waysChanged();
        if (cathedral) {
            var west = nest.phase6LinkCells(level, -1);
            var east = nest.phase6LinkCells(level, 1);
            h.assertTrue(west.size() == 6 && east.size() == 6, "prepared Cathedral missing its link plan");
            for (BlockPos p : java.util.stream.Stream.concat(west.stream(), east.stream()).toList()) {
                h.assertTrue(level.getBlockState(p).is(Blocks.DIRT), "unexpected starter passage block " + p);
                level.setBlock(p, Blocks.AIR.defaultBlockState(), 3);
            }
            nest.waysChanged();
            var reachable = nest.phase6ReachableFloor(level);
            h.assertTrue(reachable.containsAll(west) && reachable.containsAll(east), "bench routes not physically connected");
        }

        // Two early prepared beds already exist. Add four old comb layers and three edible tips
        // in each far corner of each following room. No magic regenerating stock or starter cargo.
        int added = 0;
        for (var room : nest.getGardens(level).stream().skip(1).toList()) {
            var farCorners = room.room().stream().filter(p -> p.distManhattan(room.center()) == 2)
                    .sorted(java.util.Comparator.comparingInt((BlockPos p) -> -p.distManhattan(colony.getCenter()))
                            .thenComparingInt(BlockPos::getX).thenComparingInt(BlockPos::getZ)).limit(2).toList();
            for (var bed : farCorners) {
                for (int i = 0; i < 4; i++)
                    h.assertTrue(colony.food().depositSeed(level, bed), "could not prepare matched bed at " + bed);
                var state = level.getBlockState(bed).setValue(FungusCombBlock.NODULES, 3)
                        .setValue(FungusCombBlock.OLD, 3).setValue(FungusCombBlock.FRESH, 0);
                level.setBlock(bed, state, 3);
                added++;
            }
        }
        h.assertTrue(added == 10 && garden.countCombLayers(level) == 42 && garden.available(level) == 36,
                "prepared stock was not identical");
        h.assertTrue(colony.queenCare().isQueenHome(level), "size-one queen must start in her real chamber");

        // Known only in this controlled workload; leaves real cutting, travel and handoffs to the workers.
        for (int side : new int[]{-1, 1})
            colony.foodMap().knowForTests(colony.getCenter().offset(side * 8, 0, 2));
        SavannaMod.LOGGER.info("[p6-workload] mode={} worldSeed={} shapeSeed={} weather=dry clock=midnight "
                + "queenSize=1.0 headcount=200/50 king/queen separate preparedLayers=42 preparedTips=36 preparedLinks={} "
                + "knownTufts=2 warmup={} sample={}", cathedral ? "cathedral" : "original", level.getSeed(),
                colony.nest().phase6Seed(), cathedral ? 12 : 0, WARMUP, SAMPLE);
    }

    private static final class Workload {
        private final GameTestHelper h;
        private final ServerLevel level;
        private final Colony colony;
        private final TermiteQueenEntity queen;
        private final FungusGarden garden;
        private final boolean cathedral;
        private final Nutrition nutrition;
        private final long[] times = new long[SAMPLE];
        private FoodStore.ForageSample food;
        private long searches, failures, crowdWaitSamples, collisionSamples, nearSamples, nearLoadedSamples;
        private int queenBaseline, kingBaseline, broodBaseline, firstQueen = -1, firstKing = -1, firstMarkedDeposit = -1;
        private int maxBodies, maxObserved, minObserved = 50, startLayers, startTips, startMarked, activeSamples;

        Workload(GameTestHelper h, Colony colony, TermiteQueenEntity queen, FungusGarden garden, boolean cathedral) {
            this.h = h;
            this.level = h.getLevel();
            this.colony = colony;
            this.queen = queen;
            this.garden = garden;
            this.cathedral = cathedral;
            this.nutrition = FoodCycle.nutrition(colony);
        }

        void tick() {
            int t = (int) h.getTick() - WARMUP;
            int representedBodies = colony.getCount(Caste.WORKER) - colony.population().inside(Caste.WORKER)
                    + colony.getCount(MINOR) - colony.population().inside(MINOR)
                    + colony.getCount(MAJOR) - colony.population().inside(MAJOR);
            h.assertTrue(representedBodies <= 50, "worker/soldier count exceeds normal body budget");
            maxBodies = Math.max(maxBodies, representedBodies);
            if (t < 0) return;
            if (t == 0) {
                searches = Perf.searchesForTests();
                failures = Perf.failuresForTests();
                food = colony.food().sampleForTests();
                queenBaseline = nutrition.queenMeals();
                kingBaseline = nutrition.kingMeals();
                broodBaseline = nutrition.broodMeals();
                startLayers = garden.countCombLayers(level);
                startTips = garden.available(level);
                startMarked = garden.harvestLayers();
                // Inject hunger at the same measured tick, not a meal, worker task or recipient receipt.
                colony.part(SavannaParts.KING_CARE).orElseThrow().setLastFed(
                        level.getGameTime() - colony.profile().worker().mealIntervalTicks() - 20);
            } else {
                var server = level.getServer();
                var ring = server.getTickTimesNanos();
                times[t - 1] = ring[Math.floorMod(server.getTickCount() - 1, ring.length)];
            }
            if (nutrition.queenMeals() > queenBaseline && firstQueen < 0) firstQueen = t;
            if (nutrition.kingMeals() > kingBaseline && firstKing < 0) firstKing = t;
            if (garden.harvestLayers() > startMarked && firstMarkedDeposit < 0) firstMarkedDeposit = t;
            if (t % SAMPLE_INTERVAL == 0 && t < SAMPLE) {
                int activeWorkers = 0, activeSoldiers = 0;
                for (var member : TestIsolation.insectsOf(level, colony, com.antcolonies.entity.AbstractAntEntity.class)) {
                    if (!member.isAlive() || member.isNoAi()) continue;
                    if (member instanceof TermiteWorkerEntity worker) {
                        activeWorkers++;
                        if (worker.distanceToSqr(queen) <= 9 && Math.abs(worker.getY() - queen.getY()) < 1.5) {
                            nearSamples++;
                            if (worker.isCarryingSeed() || worker.isCarryingBread()) nearLoadedSamples++;
                            if (worker.getNavigator().heldForCrowd()) crowdWaitSamples++;
                            if (worker.horizontalCollision) collisionSamples++;
                        }
                    }
                    if (member instanceof TermiteSoldierEntity) activeSoldiers++;
                }
                h.assertTrue(activeWorkers + activeSoldiers <= 50, "actual active entities exceed cap");
                maxObserved = Math.max(maxObserved, activeWorkers + activeSoldiers);
                minObserved = Math.min(minObserved, activeWorkers + activeSoldiers);
                activeSamples++;
                if (t % 600 == 0) SavannaMod.LOGGER.info(
                        "[p6-workload-sample] {} t={} workers={} soldiers={} realWorkers={} realSoldiers={} layers={} tips={} drops={}",
                        cathedral ? "cathedral" : "original", t, colony.getCount(Caste.WORKER),
                        colony.getCount(MINOR) + colony.getCount(MAJOR), activeWorkers, activeSoldiers,
                        garden.countCombLayers(level), garden.available(level), food.deposits);
            }
            if (DIAGNOSE && t % 600 == 0) diagnose(t);
            if (t != SAMPLE) return;
            Arrays.sort(times);
            h.assertTrue(times[0] > 0 && maxObserved >= 20 && queen.isAlive() && queen.getSize() == 1.0F,
                    "timings or representative adult bodies were missing");
            h.assertTrue(colony.getCount(Caste.WORKER) == 200 && colony.getCount(MINOR) + colony.getCount(MAJOR) == 50,
                    "headcount changed during workload");
            SavannaMod.LOGGER.info(String.format(Locale.ROOT,
                    "[p6-workload-result] %s n=%d median=%.3f p95=%.3f max=%.3f over50=%d searches=%d failures=%d "
                    + "bodyMax=%d activeMin=%d activeMax=%d bodySamples=%d nearQueen=%d nearLoaded=%d crowdWait=%d horizontalCollision=%d "
                    + "layers=%d->%d tips=%d->%d cuts=%d deposits=%d markedDeposits=%d firstMarkedDeposit=%d queenMeals=%d firstQueen=%d "
                    + "kingMeals=%d kingHungerToFirst=%d broodMeals=%d",
                    cathedral ? "cathedral" : "original", times.length, times[times.length / 2 - 1] / 1e6,
                    times[times.length * 95 / 100 - 1] / 1e6, times[times.length - 1] / 1e6,
                    Arrays.stream(times).filter(value -> value > 50_000_000).count(),
                    Perf.searchesForTests() - searches, Perf.failuresForTests() - failures,
                    maxBodies, minObserved, maxObserved, activeSamples, nearSamples, nearLoadedSamples, crowdWaitSamples,
                    collisionSamples, startLayers, garden.countCombLayers(level), startTips, garden.available(level),
                    food.cuts, food.deposits, garden.harvestLayers() - startMarked, firstMarkedDeposit, nutrition.queenMeals() - queenBaseline, firstQueen,
                    nutrition.kingMeals() - kingBaseline, firstKing, nutrition.broodMeals() - broodBaseline));
            h.succeed();
        }

        // Deliberately excluded from quiet timings: the route queries and log formatting add work.
        void diagnose(int t) {
            var nest = colony.nest();
            var origin = colony.getCenter();
            var comb = garden.getCombs(level);
            var reachable = cathedral ? nest.phase6ReachableFloor(level) : java.util.Set.copyOf(nest.getFoodStoreCells(level));
            var reachableCombs = comb.stream().filter(reachable::contains).toList();
            int reachableTips = reachableCombs.stream().map(level::getBlockState)
                    .mapToInt(state -> state.getValue(FungusCombBlock.NODULES)).sum();
            var shaft = java.util.stream.IntStream.rangeClosed(-4, 3).mapToObj(y -> {
                var cell = origin.offset(0, y, 0);
                return y + "=" + level.getBlockState(cell);
            }).toList();
            var holes = nest.ownForagingTunnels(level).stream().map(tunnel -> tunnel.hole().subtract(origin)
                    + "=" + level.getBlockState(tunnel.hole()) + "/" + level.getBlockState(tunnel.hole().above())
                    + ":open=" + ForagingHoles.isOpen(level, tunnel.hole()) + ":dug=" + ForagingHoles.isDug(level, tunnel)).toList();
            var sources = java.util.stream.IntStream.of(-8, 8).mapToObj(x -> {
                var cell = origin.offset(x, 0, 2);
                return cell.subtract(origin) + "=" + level.getBlockState(cell) + ":known=" + colony.foodMap().isKnown(cell)
                        + ":edible=" + colony.food().isFoodPlant(level.getBlockState(cell));
            }).toList();
            var beds = comb.stream().map(p -> p.subtract(origin) + ":"
                    + level.getBlockState(p).getValue(FungusCombBlock.NODULES) + ":"
                    + (reachable.contains(p) ? "reachable" : "not-reachable")).toList();

            var actors = new TreeMap<String, Integer>();
            var examples = new TreeMap<String, String>();
            int crops = 0, raw = 0, builders = 0, outside = 0, allowedOutside = 0, alarmed = 0, waiting = 0;
            for (var worker : TestIsolation.insectsOf(level, colony, TermiteWorkerEntity.class)) {
                if (!worker.isAlive() || worker.isNoAi()) continue;
                boolean hasCrop = worker.isCarryingBread() && worker.isFoodInCrop();
                boolean hasFood = worker.isCarryingSeed() && !hasCrop;
                if (hasCrop) crops++;
                if (hasFood) raw++;
                if (worker.isCarrying()) builders++;
                if (!worker.isIndoors()) outside++;
                if (worker.mayGoOut()) allowedOutside++;
                if (colony.isAlarmed(level, worker.blockPosition())) alarmed++;
                if (worker.getNavigator().heldForCrowd()) waiting++;
                String role = colony.assignedRole(worker.getUUID()).map(Enum::name).orElse("unassigned");
                String goal = worker.goalSelector.getAvailableGoals().stream().filter(WrappedGoal::isRunning)
                        .min(Comparator.comparingInt(WrappedGoal::getPriority)).map(w -> w.getGoal().getClass().getSimpleName())
                        .orElse("no-active-goal");
                String key = worker.workerForm() + "/" + role + "/" + goal;
                actors.merge(key, 1, Integer::sum);
                examples.putIfAbsent(key, worker.getUUID() + "@" + worker.blockPosition().subtract(origin)
                        + ":goal=" + (worker.getNavigator().isDone() ? "-" : worker.getNavigator().getGoal().subtract(origin))
                        + ":failed=" + worker.getNavigator().hasFailed());
            }
            String mode = cathedral ? "cathedral" : "original";
            SavannaMod.LOGGER.info("[p6-workload-diag] {} t={} origin={} biome={} queen={} queenHome={} queenBread={} kingHungry={} "
                            + "reachable={} openBypass={} combs={} reachableCombs={} tips={} reachableTips={} food={} cuts={} deposits={}",
                    mode, t, origin, level.getBiome(origin).unwrapKey().map(Object::toString).orElse("unknown"),
                    queen.blockPosition().subtract(origin), colony.queenCare().isQueenHome(level), colony.queenCare().getQueenBread(),
                    colony.part(SavannaParts.KING_CARE).orElseThrow().wantsFood(level), reachable.size(),
                    nest.phase6ReturnBypass(level).size(), comb.size(), reachableCombs.size(), garden.available(level), reachableTips,
                    colony.food().getFood(), food.cuts, food.deposits);
            SavannaMod.LOGGER.info("[p6-workload-diag] {} t={} shaft={} holes={} sources={} beds={}", mode, t, shaft, holes, sources, beds);
            SavannaMod.LOGGER.info("[p6-workload-diag] {} t={} allowedOutside={} notIndoors={} alarmed={} crop={} raw={} soil={} "
                            + "crowdWait={} actorCounts={} examples={}",
                    mode, t, allowedOutside, outside, alarmed, crops, raw, builders, waiting, actors, examples);
        }
    }
}
