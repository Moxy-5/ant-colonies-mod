package com.antcolonies.savanna.gametest;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

import com.antcolonies.colony.Colony;
import com.antcolonies.colony.ColonyManager;
import com.antcolonies.colony.FoodStore;
import com.antcolonies.gametest.TestClock;
import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.colony.FoodCycle;
import com.antcolonies.savanna.colony.Galleries;
import com.antcolonies.savanna.colony.SavannaParts;
import com.antcolonies.savanna.entity.TermiteWorkerEntity;
import com.antcolonies.savanna.sandbox.TermiteGrowthScene;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GameTestServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.AABB;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Three separate disposable processes; physical closure and a privately held, genuinely cut fragment. */
@GameTestHolder(SavannaMod.MODID)
@PrefixGameTestTemplate(false)
@EventBusSubscriber(modid = SavannaMod.MODID)
public final class Phase6RouteReplayTests {
    private static final String STEP = System.getenv("TERMITE_P6_ROUTE");
    private static final String NOTE = "p6-route.txt";
    private static List<String> record;

    @SubscribeEvent
    public static void restoreTime(ServerStartedEvent event) throws IOException {
        if (!("reopen".equals(STEP) || "verify".equals(STEP)) || !(event.getServer() instanceof GameTestServer s)) return;
        if (!s.getWorldPath(LevelResource.ROOT).toAbsolutePath().normalize().equals(Path.of("world").toAbsolutePath()))
            throw new IllegalStateException("Expected a disposable GameTest shard.");
        record = Files.readAllLines(Path.of(NOTE));
        s.getWorldData().overworldData().setGameTime(Long.parseLong(record.get(2)));
    }

    @GameTest(template = "arena", timeoutTicks = 9000, skyAccess = true)
    public static void stressPhase6RouteRestart(GameTestHelper h) {
        var level = h.getLevel();
        if ("blocked".equals(STEP)) {
            TestClock.still(h, 0);
            var origin = h.absolutePos(new BlockPos(32, 14, 32));
            var c = ColonyManager.get(level).getColony(TermiteGrowthScene.start(level, origin, UUID.randomUUID(), true, 42));
            Galleries.of(c).setSwitchForTests(false);
            c.population().setOnForTests(false);
            c.setRainForTests(false);
            var nest = c.nest();
            for (var room : nest.getGardens(level).stream().skip(1).toList())
                for (var p : room.cells()) level.setBlock(p, Blocks.AIR.defaultBlockState(), 3);
            for (var tunnel : nest.ownForagingTunnels(level)) {
                for (var p : tunnel.tunnel()) level.setBlock(p, Blocks.AIR.defaultBlockState(), 3);
                level.setBlock(tunnel.hole(), Blocks.AIR.defaultBlockState(), 3);
            }
            var west = nest.phase6LinkCells(level, -1);
            var east = nest.phase6LinkCells(level, 1);
            h.assertTrue(west.size() == 6 && east.size() == 6, "missing planned route");
            for (var pos : java.util.stream.Stream.concat(west.stream().limit(5), east.stream().limit(5)).toList())
                level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
            nest.waysChanged();
            var gate = west.getFirst();
            h.assertTrue(nest.phase6ReachableFloor(level).contains(gate), "missing prepared connection before blockage");
            c.foodMap().knowForTests(origin.offset(-8, 0, 2));
            c.foodMap().knowForTests(origin.offset(8, 0, 2));
            var natural = c.food().sampleForTests();
            h.onEachTick(() -> {
                if (natural.cuts == 0) return;
                for (var worker : workers(level, c)) {
                    if (!raw(worker, c)) continue;
                    // Stop all bodies for a deterministic mid-carry save; no new worker, load or meal is supplied.
                    workers(level, c).forEach(w -> {
                        w.setNoAi(true);
                        w.getNavigator().stop();
                    });
                    level.setBlock(gate, Blocks.BRICKS.defaultBlockState(), 3);
                    nest.waysChanged();
                    h.assertTrue(!nest.phase6ReachableFloor(level).contains(gate)
                            && nest.phase6ReachableFloor(level).contains(east.getFirst()), "blocking west damaged both routes");
                    checkpoint(h, c, worker, gate);
                    return;
                }
            });
            return;
        }

        h.assertTrue(record != null && record.size() == 9, "Use tools/termite-p6-route.ps1 to run this replay.");
        var c = ColonyManager.get(level).getColony(UUID.fromString(record.get(0)));
        var workerId = UUID.fromString(record.get(1));
        h.assertTrue(c != null && c.nest().phase6Cathedral() && c.nest().phase6Seed() == 42L, "wrong colony or variant after reopen");
        var ch = new ChunkPos(c.getCenter());
        for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) level.setChunkForced(ch.x + x, ch.z + z, true);
        TestClock.movingOver(h, new AABB(c.getCenter()).inflate(24), 18000);
        boolean reopen = "reopen".equals(STEP);
        var gate = BlockPos.of(Long.parseLong(record.get(4)));
        var garden = c.part(SavannaParts.FUNGUS_GARDEN).orElseThrow();
        int baseLayers = Integer.parseInt(record.get(5));
        int baseMarked = Integer.parseInt(record.get(6));

        h.onEachTick(new Runnable() {
            int loaded = -1;
            FoodStore.ForageSample sample;

            @Override
            public void run() {
                if (!(level.getEntity(workerId) instanceof TermiteWorkerEntity worker) || c.getQueen(level) == null) return;
                if (loaded == -1) {
                    loaded = (int) h.getTick();
                    Galleries.of(c).setSwitchForTests(false);
                    c.setRainForTests(false);
                    c.population().setOnForTests(false);
                    var state = level.getBlockState(gate);
                    h.assertTrue(worker.isNoAi() && worker.getColonyId().equals(c.getId())
                            && (reopen ? raw(worker, c) : worker.getCarriedSeed().isEmpty())
                            && record.get(3).equals(cargo(level, worker))
                            && garden.countCombLayers(level) == baseLayers && garden.harvestLayers() == baseMarked
                            && garden.available(level) == Integer.parseInt(record.get(7))
                            && record.get(8).equals(young(level, c)), "body, raw load, garden stock or brood changed on reload");
                    h.assertTrue((reopen ? state.is(Blocks.BRICKS) : state.isAir())
                            && c.nest().phase6ReachableFloor(level).contains(gate) != reopen,
                            "route did not restore from the loaded blocks");
                    SavannaMod.LOGGER.info("[p6-route-replay] {} opened t={} worker={} gate={} cargo={} layers={} marked={} brood={}",
                            STEP, loaded, workerId, gate.subtract(c.getCenter()), cargo(level, worker), baseLayers, baseMarked, young(level, c));
                    sample = c.food().sampleForTests();
                    if (reopen) {
                        level.setBlockAndUpdate(gate, Blocks.AIR.defaultBlockState());
                        c.nest().waysChanged();
                        h.assertTrue(c.nest().phase6ReachableFloor(level).contains(gate),
                                "clearing the real block did not restore the route");
                        worker.setNoAi(false);
                    }
                }
                if (reopen && worker.getCarriedSeed().isEmpty()) {
                    h.assertTrue(sample.deposits == 1 && garden.countCombLayers(level) == baseLayers + 1
                            && garden.harvestLayers() == baseMarked + 1, "reopening did not deliver exactly one marked layer");
                    checkpoint(h, c, worker, gate);
                } else if (!reopen && h.getTick() - loaded >= 100) {
                    h.assertTrue(sample.deposits == 0 && garden.countCombLayers(level) == baseLayers
                            && garden.harvestLayers() == baseMarked, "previously settled load duplicated");
                    SavannaMod.LOGGER.info("[p6-route-replay] verify stable at final layer balance; same worker={} no new deposits", workerId);
                    h.succeed();
                }
            }
        });
    }

    private static List<TermiteWorkerEntity> workers(ServerLevel level, Colony c) {
        return level.getEntitiesOfClass(TermiteWorkerEntity.class, new AABB(c.getCenter()).inflate(20),
                w -> c.getId().equals(w.getColonyId()));
    }

    private static boolean raw(TermiteWorkerEntity worker, Colony c) {
        return FoodCycle.active(c) && !worker.isFoodInCrop() && worker.getCarriedSeed().getCount() == 1
                && ItemStack.isSameItemSameComponents(worker.getCarriedSeed(), c.food().harvestedPiece());
    }

    private static String cargo(ServerLevel level, TermiteWorkerEntity worker) {
        return worker.getCarriedSeed().isEmpty() ? "-" : worker.getCarriedSeed().save(level.registryAccess()).toString();
    }

    private static String young(ServerLevel level, Colony c) {
        return java.util.stream.Stream.concat(
                c.brood().getEggs(level).stream().map(e -> e.getUUID().toString()),
                c.brood().getLarvae(level).stream().map(e -> e.getUUID().toString()))
                .sorted(Comparator.naturalOrder()).collect(java.util.stream.Collectors.joining(","));
    }

    private static void checkpoint(GameTestHelper h, Colony c, TermiteWorkerEntity worker, BlockPos gate) {
        worker.setNoAi(true);
        worker.getNavigator().stop();
        var level = h.getLevel();
        var garden = c.part(SavannaParts.FUNGUS_GARDEN).orElseThrow();
        Path path = Path.of("checkpoint").toAbsolutePath();
        try {
            TermiteJourneyTests.saveCheckpoint(level, path);
            Files.write(path.resolve(NOTE), List.of(c.getId().toString(), worker.getUUID().toString(),
                    Long.toString(level.getGameTime()), cargo(level, worker), Long.toString(gate.asLong()),
                    Integer.toString(garden.countCombLayers(level)), Integer.toString(garden.harvestLayers()),
                    Integer.toString(garden.available(level)), young(level, c)));
            SavannaMod.LOGGER.info("[p6-route-replay] save={} tick={} colony={} worker={} cargo={} layers={} marked={} tips={} brood={}",
                    STEP, h.getTick(), c.getId(), worker.getUUID(), cargo(level, worker), garden.countCombLayers(level),
                    garden.harvestLayers(), garden.available(level), young(level, c));
            h.succeed();
        } catch (IOException ex) {
            h.fail(ex.toString());
        }
    }

}
