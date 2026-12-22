package com.antcolonies.savanna.sandbox;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

import com.antcolonies.colony.Caste;
import com.antcolonies.colony.Colony;
import com.antcolonies.colony.ColonyManager;
import com.antcolonies.debug.Perf;
import com.antcolonies.gametest.TestClock;
import com.antcolonies.gametest.TestIsolation;
import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.colony.FoodCycle;
import com.antcolonies.savanna.colony.Phase7Trial;
import com.antcolonies.savanna.colony.SavannaParts;
import com.antcolonies.savanna.entity.TermiteSoldierEntity;
import com.antcolonies.savanna.entity.TermiteWorkerEntity;
import com.antcolonies.savanna.registry.SavannaEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** One parameterized test name per fresh JVM. The attack arm is a guided physical cover-opening workload. */
@GameTestHolder(SavannaMod.MODID)
@PrefixGameTestTemplate(false)
public final class Phase7WorkloadTests {
    private static final int WARMUP = 600, SAMPLE = 2400, BREACH = 200, LEAVE = 650;
    private static final String MINOR = TermiteSoldierEntity.Rank.MINOR.caste();
    private static final String MAJOR = TermiteSoldierEntity.Rank.MAJOR.caste();

    @GameTest(template = "arena", timeoutTicks = WARMUP + SAMPLE + 100, skyAccess = true)
    public static void stressPhase7DefenseWorkload(GameTestHelper h) {
        String mode = System.getenv("P7_BENCH_MODE");
        h.assertTrue(mode != null && List.of("quiet-control", "quiet-trial", "breach-control", "breach-trial").contains(mode),
                "run one exact named workload per server and set P7_BENCH_MODE");
        boolean defend = mode.endsWith("-trial"), attack = mode.startsWith("breach-");
        TestClock.still(h, 7.0);
        ServerLevel level = h.getLevel();
        level.setWeatherParameters(8000, 0, false, false);
        var manager = ColonyManager.get(level);
        var session = TermiteSandboxSession.get(level);
        var origin = h.absolutePos(new BlockPos(32, 14, 18));
        var scene = session.build(level, origin, TermiteSandboxSession.Kind.DEFENSE);
        // No natural raid traffic in this controlled cost comparison; that is tested separately.
        TestIsolation.insectsOf(level, session.matabele(level), com.antcolonies.entity.AbstractAntEntity.class)
                .forEach(net.minecraft.world.entity.Entity::discard);
        manager.removeColony(scene.matabeleId());
        Colony c = session.colony(level);
        if (!defend) {
            var initial = c.save();
            h.assertTrue(initial.getList("raidSeals", net.minecraft.nbt.Tag.TAG_COMPOUND).isEmpty(),
                    "control can only omit markers from the new, uneventful comparison fixture");
            initial.remove(Colony.PHASE7_DEFENSE_KEY);
            initial.remove("phase7IncidentClock"); // save extension belongs only to the fresh opt-in marker
            c = Colony.load(initial);
            manager.replaceForTests(c);
        }
        h.assertTrue(Phase7Trial.active(c) == defend, "comparison used wrong behavior");
        c.random().setSeed(7007L);
        c.setRainForTests(false);
        c.population().setOnForTests(true);
        c.population().setViewersForTests(List.of(Vec3.atCenterOf(origin.north(6).above(2))));
        long start = level.getGameTime();
        int[] ages = {1100, 96000, 210000}, pairs = {13, 33, 48};
        for (int i = 0; i < ages.length; ++i) {
            c.population().addNewMembers(Caste.WORKER, start - ages[i], pairs[i]);
            c.population().addSecondWorkers(start - ages[i], pairs[i]);
        }
        c.population().addNewMembers(MINOR, start - 50000, 35);
        c.population().addNewMembers(MAJOR, start - 50000, 11);
        h.assertTrue(c.getCount(Caste.WORKER) == 200 && c.getCount(MINOR) == 38 && c.getCount(MAJOR) == 12,
                "workload not at matched headcount");
        // Matched prepared edible reserve at the actual beds. Not a measured cut, meal or post-raid deposit.
        var garden = c.part(SavannaParts.FUNGUS_GARDEN).orElseThrow();
        int beds = 0;
        for (var room : c.nest().getGardens(level).stream().limit(2).toList()) {
            for (BlockPos bed : room.room().stream().filter(cell -> cell.distManhattan(room.center()) == 2).limit(4).toList()) {
                if (!level.getBlockState(bed).isAir()) continue;
                for (int i = 0; i < 3; ++i) h.assertTrue(c.food().depositSeed(level, bed), "matched garden bed refused");
                var state = level.getBlockState(bed);
                level.setBlockAndUpdate(bed, state.setValue(com.antcolonies.savanna.block.FungusCombBlock.NODULES, 3)
                        .setValue(com.antcolonies.savanna.block.FungusCombBlock.OLD, 3)
                        .setValue(com.antcolonies.savanna.block.FungusCombBlock.FRESH, 0));
                beds++;
            }
        }
        h.assertTrue(beds == 8 && garden.available(level) == 30, "did not prepare matched edible reserve");
        var nursery = c.nest().getHomeChamber(level).room().stream()
                .filter(cell -> level.isEmptyBlock(cell) && level.getBlockState(cell.below()).isFaceSturdy(level, cell.below(),
                        net.minecraft.core.Direction.UP))
                .limit(3).toList();
        h.assertTrue(nursery.size() == 3, "three matched open nursery cells required");
        var stagedColony = c;
        var dependents = nursery.stream().map(cell -> stagedColony.brood().spawnLarva(level, cell.getX() + .5, cell.getY(), cell.getZ() + .5))
                .toList();
        for (var young : dependents) young.setLastFed(start - 1000); // matched hunger, not a meal
        // Known food does not supply a fragment or a meal.
        for (boolean east : new boolean[]{true, false})
            c.foodMap().knowForTests(TermiteDefenseScene.patch(origin, east, 2));
        var nutrition = FoodCycle.nutrition(c);
        var watched = c;
        var times = new long[SAMPLE];
        var food = c.food().sampleForTests();
        BlockPos lid = TermiteDefenseScene.cover(origin, true);
        com.antcolonies.savanna.entity.MatabeleEntity[] foe = {null};
        long[] counters = new long[7];
        int[] cap = {0, 0, 0}, transfer = {-1, -1, -1, -1};
        SavannaMod.LOGGER.info("[p7-workload-setup] mode={} colonySeed=7007 worldSeed={} warmup={} sample={} dry covered morning; 200 workers, 38+12 soldiers; counted body cap=50; 30 prepared tips, 3 prepared dependent larvae; guided cover opening={}",
                mode, level.getSeed(), WARMUP, SAMPLE, attack);
        h.onEachTick(() -> {
            int t = (int) h.getTick() - WARMUP;
            if (t < 0) return;
            if (t == 0) {
                counters[0] = Perf.searchesForTests(); counters[1] = Perf.failuresForTests();
                counters[2] = garden.harvestLayers(); counters[3] = nutrition.broodMeals();
                counters[4] = food.cuts; counters[5] = food.deposits;
                counters[6] = watched.brood().countBrood(level);
            } else {
                var server = level.getServer();
                var ring = server.getTickTimesNanos();
                times[t - 1] = ring[Math.floorMod(server.getTickCount() - 1, ring.length)];
            }
            if (attack && t == BREACH) {
                var ant = SavannaEntities.MATABELE_MAJOR.get().create(level);
                if (ant == null) throw new IllegalStateException("no Matabele fixture actor");
                ant.keepOutOfColonies();
                ant.setNoAi(true);
                ant.moveTo(Vec3.atBottomCenterOf(lid.above()));
                level.addFreshEntity(ant);
                foe[0] = ant;
                h.assertTrue(level.removeBlock(lid, false), "no physical cover in attack workload");
                watched.part(SavannaParts.RAID_DEFENCE).orElseThrow().brokenOpen(level, lid, ant);
                transfer[1] = food.deposits;
            }
            if (t == LEAVE && foe[0] != null) {
                foe[0].discard();
                TestClock.still(h, 0); // repeat the same eligible reopening window in both attack workloads
            }
            if (t % 10 == 0) {
                int active = 0;
                for (var entity : TestIsolation.insectsOf(level, watched, com.antcolonies.entity.AbstractAntEntity.class)) {
                    if (entity.isAlive() && !entity.isNoAi()
                            && (entity instanceof TermiteWorkerEntity || entity instanceof TermiteSoldierEntity)) {
                        active++;
                        if (entity.getNavigator().heldForCrowd()) cap[1]++;
                    }
                }
                cap[0] = Math.max(cap[0], active);
                cap[2] = Math.max(cap[2], watched.getCount(Caste.WORKER) - watched.population().inside(Caste.WORKER)
                        + watched.getCount(MINOR) - watched.population().inside(MINOR)
                        + watched.getCount(MAJOR) - watched.population().inside(MAJOR));
                h.assertTrue(active <= 50, "actual worker/soldier body cap exceeded: " + active);
            }
            if (transfer[0] < 0 && food.deposits > counters[5]) transfer[0] = t;
            if (transfer[3] < 0 && nutrition.broodMeals() > counters[3]) transfer[3] = t;
            if (attack && t >= BREACH && transfer[2] < 0 && food.deposits > transfer[1]) transfer[2] = t - BREACH;
            if (t != SAMPLE) return;
            Arrays.sort(times);
            h.assertTrue(times[0] > 0 && cap[0] >= 20, "no representative active workload");
            SavannaMod.LOGGER.info(String.format(Locale.ROOT,
                    "[p7-workload-result] %s n=%d median=%.3f p95=%.3f max=%.3f over50=%d searches=%d failures=%d "
                    + "bodies=%d counted=%d crowdWaitSamples=%d cuts=%d deposits=%d markedLayersDelta=%d broodMeals=%d "
                    + "tipsAtEnd=%d firstMeasuredDeposit=%d firstSinceBreach=%d firstBroodMeal=%d broodStart=%d broodEnd=%d preparedDependentsAlive=%d",
                    mode, SAMPLE, times[SAMPLE / 2 - 1] / 1e6, times[SAMPLE * 95 / 100 - 1] / 1e6,
                    times[SAMPLE - 1] / 1e6, Arrays.stream(times).filter(ms -> ms > 50000000).count(),
                    Perf.searchesForTests() - counters[0], Perf.failuresForTests() - counters[1],
                    cap[0], cap[2], cap[1], food.cuts - counters[4], food.deposits - counters[5],
                    garden.harvestLayers() - counters[2], nutrition.broodMeals() - counters[3],
                    garden.available(level), transfer[0], transfer[2], transfer[3], counters[6],
                    watched.brood().countBrood(level), dependents.stream().filter(net.minecraft.world.entity.Entity::isAlive).count()));
            if (foe[0] != null && foe[0].isAlive()) foe[0].discard();
            h.succeed();
        });
    }
}
