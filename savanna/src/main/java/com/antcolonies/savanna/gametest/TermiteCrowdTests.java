package com.antcolonies.savanna.gametest;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;

import com.antcolonies.colony.Caste;
import com.antcolonies.colony.Colony;
import com.antcolonies.colony.ColonyManager;
import com.antcolonies.colony.ColonyRole;
import com.antcolonies.colony.FoodStore;
import com.antcolonies.debug.Perf;
import com.antcolonies.entity.AbstractAntEntity;
import com.antcolonies.entity.goal.ClipGrassGoal;
import com.antcolonies.gametest.TestClock;
import com.antcolonies.gametest.TestIsolation;
import com.antcolonies.gametest.TestScenes;
import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.colony.Galleries;
import com.antcolonies.savanna.colony.SavannaParts;
import com.antcolonies.savanna.entity.TermiteSoldierEntity;
import com.antcolonies.savanna.entity.TermiteWorkerEntity;
import com.antcolonies.savanna.registry.SavannaBlocks;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Run alone. System-wide path counters and tick samples include every colony on the server. */
@GameTestHolder(SavannaMod.MODID)
@PrefixGameTestTemplate(false)
public class TermiteCrowdTests {
    private static final int START = 610;
    private static final boolean SUSTAINED = "1".equals(System.getenv("TERMITE_SUSTAINED"));
    private static final int LENGTH = SUSTAINED ? 9600 : 2400;
    private static final String MINOR = TermiteSoldierEntity.Rank.MINOR.caste();
    private static final String MAJOR = TermiteSoldierEntity.Rank.MAJOR.caste();
    private enum Mode { EMPTY, ORIGINAL, TRIAL }

    @GameTest(template = "arena", timeoutTicks = START + 9600 + 1300, skyAccess = true)
    public static void stressTermiteCrowdedFork(GameTestHelper h) {
        var mode = Mode.valueOf(System.getenv().getOrDefault("TERMITE_CROWD", "TRIAL"));
        var level = h.getLevel();
        var sample = new Sample();
        TestClock.still(h, 0);
        if (mode == Mode.EMPTY) {
            TestScenes.deepGround(h);
            TermiteForkTests.buildLoop(level, h.absolutePos(new BlockPos(TestScenes.MIDDLE, TestScenes.SURFACE, TestScenes.MIDDLE)));
        } else TermiteScenes.colony(h, List.of(), original -> {
            TermiteScenes.digNestAtOnce(level, original);
            var tag = original.save();
            if (mode == Mode.TRIAL) tag.putInt(Colony.VERSION_KEY, SavannaParts.TERMITE_TRIAL);
            Colony c = sample.colony = Colony.load(tag);
            ColonyManager.get(level).replaceForTests(c);
            c.random().setSeed(2381L);
            c.setHungerOn(false);
            c.setRainForTests(false);
            Galleries.of(c).setSwitchForTests(false);
            TermiteForkTests.buildLoop(level, c.getCenter());
            c.population().setOnForTests(true);
            c.population().setViewersForTests(List.of(Vec3.atCenterOf(c.getCenter().east(20).above(2))));
            long now = level.getGameTime();
            // Controlled adult mix only. The three age bands still total 100, 70 and 30.
            boolean forms = mode == Mode.TRIAL && "1".equals(System.getenv("TERMITE_FORMS"));
            sample.forms = forms;
            c.population().addNewMembers(Caste.WORKER, now - 210000, forms ? 70 : 100);
            if (forms) {
                c.population().addSecondWorkers(now - 210000, 30);
                c.population().addSecondWorkers(now - 100000, 21);
                c.population().addSecondWorkers(now - 1000, 9);
            }
            c.population().addNewMembers(Caste.WORKER, now - 100000, forms ? 49 : 70);
            c.population().addNewMembers(Caste.WORKER, now - 1000, forms ? 21 : 30);
            c.population().addNewMembers(MINOR, now, 38);
            c.population().addNewMembers(MAJOR, now, 12);
        });
        h.onEachTick(() -> sample.tick(h, mode, (int) h.getTick() - START));
    }

    private static final class Sample {
        Colony colony;
        FoodStore.ForageSample food = new FoodStore.ForageSample();
        long[] times = new long[LENGTH];
        long searches, failures, previous;
        int maxBodies, overCap;
        int peak, firstCut = -1, firstDeposit = -1;
        BlockPos gate;
        int patches = 1;
        boolean forms;
        String lastLane = "";
        int cutsAtOpening = -1;

        void tick(GameTestHelper h, Mode mode, int t) {
            if (t < 0) return;
            if (t > LENGTH) {
                reconcile(h, mode, t - LENGTH);
                return;
            }
            var level = h.getLevel();
            if (t == 0) {
                searches = previous = Perf.searchesForTests();
                failures = Perf.failuresForTests();
                if (colony != null) start(h);
            }
            if (t > 0) {
                var server = level.getServer();
                var ring = server.getTickTimesNanos();
                times[t - 1] = ring[Math.floorMod(server.getTickCount() - 1, ring.length)];
            }
            long now = Perf.searchesForTests();
            peak = Math.max(peak, (int) (now - previous));
            previous = now;
            if (firstCut < 0 && food.cuts > 0) firstCut = t;
            if (firstDeposit < 0 && food.deposits > 0) firstDeposit = t;
            if (colony != null) {
                int workers = colony.getCount(Caste.WORKER) - colony.population().inside(Caste.WORKER);
                int minor = colony.getCount(MINOR) - colony.population().inside(MINOR);
                int major = colony.getCount(MAJOR) - colony.population().inside(MAJOR);
                int outside = workers + minor + major;
                maxBodies = Math.max(maxBodies, outside);
                if (outside > 50) overCap++;
                if (mode == Mode.TRIAL) h.assertTrue(outside <= 50, "trial exceeded cap at " + t);
                if (t % 200 != 0) return;
                int hidden = colony.part(SavannaParts.HIDDEN_TRIPS).orElseThrow().travelling();
                var bodies = TestIsolation.insectsOf(level, colony, AbstractAntEntity.class);
                long active = bodies.stream().filter(w -> w instanceof TermiteWorkerEntity || w instanceof TermiteSoldierEntity)
                        .filter(w -> w.isAlive() && !w.isNoAi()).count();
                SavannaMod.LOGGER.info("[crowd] {} t={} workers={} minor={} major={} active={} hidden={} extra={} searches={} failed={} selects={} misses={} cuts={} deposits={}",
                        mode, t, workers, minor, major, active, hidden, bodies.size() - active, now - searches,
                        Perf.failuresForTests() - failures, food.selections, food.failures, food.cuts, food.deposits);
                h.assertTrue(colony.getCount(Caste.WORKER) == 200 && colony.getCount(MINOR) == 38 && colony.getCount(MAJOR) == 12,
                        "population changed");
                h.assertTrue(active + hidden == workers + minor + major && active >= 20,
                        "body accounting mismatch");
                if (forms) {
                    var center = colony.getCenter();
                    // A growing mound can wall off the only opening of the artificial fork.
                    // In the recovery variant remove one fixture stone beside the east arm.
                    if (t == 5600 && SUSTAINED && "1".equals(System.getenv("TERMITE_SIDE_EXIT"))) {
                        var side = center.offset(3, 0, 3);
                        h.assertTrue(level.getBlockState(side).is(Blocks.STONE), "unexpected side wall");
                        cutsAtOpening = food.cuts;
                        SavannaMod.LOGGER.info("[side-exit] t={} cuts={} held={} centerApproach={}", t, food.cuts,
                                food.cuts - food.deposits, level.getBlockState(center.south(2)));
                        level.setBlock(side, Blocks.AIR.defaultBlockState(), 3);
                    }
                    if (t == LENGTH && cutsAtOpening >= 0)
                        h.assertTrue(food.cuts > cutsAtOpening && food.deposits > cutsAtOpening, "no recovery after side exit");
                    var lane = new StringBuilder();
                    for (int z = 0; z <= 4; z++) {
                        for (int x = -1; x <= 1; x++) {
                            var cell = center.offset(x, 0, z);
                            if (!level.getBlockState(cell).isAir()) lane.append(x).append(",").append(z).append("=")
                                    .append(level.getBlockState(cell)).append(" ");
                        }
                    }
                    if (!lastLane.equals(lane.toString())) {
                        lastLane = lane.toString();
                        SavannaMod.LOGGER.info("[lane] t={} {}", t, lastLane);
                    }
                    for (var w : bodies) if (w instanceof TermiteWorkerEntity && w.isCarryingSeed()) {
                        SavannaMod.LOGGER.info("[load] t={} id={} at={} walking={} beds={}", t, w.getId(),
                                w.blockPosition().subtract(center), !w.getNavigator().isDone(),
                                colony.food().foodSpots(level, net.minecraft.util.RandomSource.create(1L)).size());
                    }
                    long majors = bodies.stream().filter(w -> w instanceof TermiteWorkerEntity worker
                            && worker.isAlive() && worker.workerForm() == TermiteWorkerEntity.Form.MAJOR).count();
                    int travelling = 0;
                    for (var tag : colony.save().getList("hiddenTrips", 10)) {
                        var body = ((net.minecraft.nbt.CompoundTag) tag).getCompound("body");
                        if ("MAJOR".equals(body.getString("WorkerForm"))) travelling++;
                    }
                    int stored = colony.population().secondWorkersInside();
                    h.assertTrue(majors + travelling + stored == 60 && majors + travelling <= workers
                            && stored <= colony.population().inside(Caste.WORKER), "form count drift at " + t);
                    if (t % 1200 == 0) SavannaMod.LOGGER.info("[phase3] t={} majorBodies={} hidden={} counted={}",
                            t, majors, travelling, stored);
                }
                if (SUSTAINED) {
                    long held = bodies.stream().filter(w -> w instanceof TermiteWorkerEntity && w.isAlive() && w.isCarryingSeed()).count();
                    h.assertTrue(food.cuts == food.deposits + held && food.cuts <= 4 * patches,
                            "unbalanced crop at " + t + " held=" + held);
                    var tuft = colony.getCenter().south(10);
                    if (food.cuts == 4 * patches && t < LENGTH - 1200) {
                        h.assertTrue(!colony.food().isFoodPlant(level.getBlockState(tuft)), "still edible");
                        level.setBlock(tuft, SavannaBlocks.DRY_GRASS.get().defaultBlockState(), 3);
                        colony.food().rescanPlantsSoon();
                        colony.foodMap().knowForTests(tuft);
                        patches++;
                        SavannaMod.LOGGER.info("[refill] t={} patches={}", t, patches);
                    }
                    if (t % 1200 == 0) SavannaMod.LOGGER.info("[soak] t={} held={} pending={} bytes={}", t, held,
                            colony.save().getList("pendingFinds", 10).size(), colony.save().sizeInBytes());
                }
                if (t == 1200) level.setBlock(gate, Blocks.AIR.defaultBlockState(), 3);
            }
            if (t != LENGTH) return;
            int over = 0, streak = 0, longest = 0, worst = 0;
            for (int i = 0; i < LENGTH; i++) {
                if (times[i] > times[worst]) worst = i;
                if (times[i] > 50000000L) {
                    over++;
                    longest = Math.max(longest, ++streak);
                } else streak = 0;
            }
            Arrays.sort(times);
            h.assertTrue(times[0] > 0, "no server timing data");
            SavannaMod.LOGGER.info(String.format(Locale.ROOT,
                    "[crowd-result] %s n=%d median=%.3f p95=%.3f p99=%.3f max=%.3f worstAt=%d over50=%d streak=%d searches=%d failed=%d peak=%d selects=%d misses=%d shared=%d cuts=%d deposits=%d firstCut=%d firstDeposit=%d scoutMisses=%d scoutSkips=%d maxBodies=%d overCap=%d",
                    mode, LENGTH, times[LENGTH/2-1]/1e6, times[LENGTH*95/100-1]/1e6, times[LENGTH*99/100-1]/1e6, times[LENGTH-1]/1e6, worst, over, longest,
                    now - searches, Perf.failuresForTests() - failures, peak, food.selections, food.failures,
                    colony == null ? 0 : colony.food().sharedFailuresForTests(), food.cuts, food.deposits, firstCut, firstDeposit, food.scoutMisses, food.scoutSkips, maxBodies, overCap));
            reconcile(h, mode, 0);
        }

        // Do not include the time needed to finish carrying the last cut in the timed window.
        void reconcile(GameTestHelper h, Mode mode, int extra) {
            if (colony == null) {
                h.succeed();
                return;
            }
            if (extra % 20 != 0) return;
            var workers = TestIsolation.insectsOf(h.getLevel(), colony, TermiteWorkerEntity.class);
            long carried = workers.stream().filter(w -> w.isAlive() && w.isCarryingSeed()).count();
            h.assertTrue(food.cuts <= 4 * patches && food.cuts == food.deposits + carried,
                    "unbalanced tuft: cuts=" + food.cuts + " deposits=" + food.deposits + " carried=" + carried);
            if (extra == 0 || carried == 0 || extra == 1200)
                SavannaMod.LOGGER.info("[crowd-recovery] {} extra={} cuts={} deposits={} carried={}", mode,
                        extra, food.cuts, food.deposits, carried);
            if (SUSTAINED && mode == Mode.TRIAL)
                h.assertTrue(patches > 1 && food.cuts > 4 && (extra < 1200 || carried == 0), "no sustained delivery");
            if (carried == 0 || extra == 1200) h.succeed();
        }

        void start(GameTestHelper h) {
            var level = h.getLevel();
            var center = colony.getCenter();
            var tuft = center.south(10);
            level.setBlock(tuft, SavannaBlocks.DRY_GRASS.get().defaultBlockState(), 3);
            colony.food().rescanPlantsSoon();
            colony.foodMap().knowForTests(tuft);
            var workers = TestIsolation.insectsOf(level, colony, TermiteWorkerEntity.class).stream()
                    .filter(w -> w.isAlive() && !w.isCarrying() && w.hasRole(ColonyRole.FORAGER)).toList();
            h.assertTrue(workers.size() >= 6, "not enough free foragers " + workers.size());
            // Place four foragers in the closed arm and two in the open arm. Keep all AI running.
            for (int i = 0; i < 6; i++) {
                var p = center.offset(i < 4 ? -3 : 3, 0, 5 + i % 4);
                var w = workers.get(i);
                w.getNavigator().letGo();
                w.teleportTo(p.getX() + 0.5, p.getY(), p.getZ() + 0.5);
                w.getNavigator().stop();
            }
            var first = workers.getFirst();
            var clip = new ClipGrassGoal(first);
            first.getRandom().setSeed(0L);
            food = colony.food().sampleForTests();
            h.assertTrue(clip.canUse(), "first worker could not claim tuft");
            clip.start();
            gate = center.offset(-3, 0, 9);
            level.setBlock(gate, Blocks.STONE.defaultBlockState(), 3);
            level.setBlock(center.offset(-3, 0, 4), Blocks.STONE.defaultBlockState(), 3);
            clip.tick();
            if (food.failures == 0) SavannaMod.LOGGER.info("[crowd] unexpected route from {} via {}",
                    first.blockPosition(), first.getNavigator().getRoute());
            clip.stop();
            h.assertTrue(food.failures == 1 && !colony.food().hasGrassClaimForTests(first.getUUID()), "missing initial failure");
        }
    }
}
