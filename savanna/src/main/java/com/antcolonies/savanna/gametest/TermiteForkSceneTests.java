package com.antcolonies.savanna.gametest;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.UUID;

import com.antcolonies.colony.Colony;
import com.antcolonies.colony.ColonyManager;
import com.antcolonies.colony.ColonyRole;
import com.antcolonies.gametest.TestClock;
import com.antcolonies.gametest.TestIsolation;
import com.antcolonies.gametest.TestScenes;
import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.colony.SavannaParts;
import com.antcolonies.savanna.entity.TermiteWorkerEntity;
import com.antcolonies.savanna.sandbox.TermiteForkScene;
import com.antcolonies.savanna.sandbox.TermiteFoundingScene;
import com.antcolonies.savanna.entity.TermiteKingEntity;
import com.antcolonies.savanna.registry.SavannaBlocks;
import com.antcolonies.savanna.sandbox.TermiteSandboxSession;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GameTestServer;
import net.minecraft.world.level.storage.LevelResource;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** The autonomous run stays independent of the controlled recruitment and restart tests. */
@EventBusSubscriber(modid = SavannaMod.MODID)
@GameTestHolder(SavannaMod.MODID)
@PrefixGameTestTemplate(false)
public class TermiteForkSceneTests {
    /** Same plot as the command. No orders, pre-dug chamber, starter meal, or simulated time jump. */
    @GameTest(template = "arena", timeoutTicks = 45000, skyAccess = true)
    public static void trialFoundingSceneAutonomous(GameTestHelper h) {
        var level = h.getLevel();
        TestClock.still(h, 0);
        var origin = h.absolutePos(new BlockPos(32, 12, 32));
        var id = TermiteFoundingScene.start(level, origin, UUID.randomUUID());
        var c = ColonyManager.get(level).getColony(id);
        h.assertTrue(c != null && c.getQueen(level) != null && !c.getQueen(level).isNoAi()
                && TestIsolation.insectsOf(level, c, TermiteKingEntity.class).size() == 1
                && c.brood().countBrood(level) == 0 && c.getCount(TermiteWorkerEntity.CASTE) == 0
                && c.queenCare().getEggsLaid() == 0, "Expected only two live founders");
        var room = c.nest().getPlannedChambers(level).getFirst();
        h.assertTrue(room.cells().stream().allMatch(p -> level.getBlockState(p).is(Blocks.DIRT)
                && level.getBlockState(p.above()).is(Blocks.GLASS)
                && level.getBlockState(p.above(2)).is(Blocks.GLASS)), "Room not sealed soil under glass");
        h.assertTrue(c.food().plants(level).contains(origin.south(6))
                && !c.foodMap().isKnown(origin.south(6)), "Grass absent or discovery was gifted");
        h.onEachTick(new Runnable() {
            long seal = -1, egg = -1, larva = -1, first = -1, open = -1;
            public void run() {
                long now = h.getTick();
                if (seal < 0 && level.getBlockState(origin).is(SavannaBlocks.TERMITE_MOUND.get())) seal = now;
                if (egg < 0 && c.brood().countEggs(level) > 0) egg = now;
                if (larva < 0 && c.brood().countLarvae(level) > 0) larva = now;
                int adults = c.getCount(TermiteWorkerEntity.CASTE);
                if (first < 0 && adults > 0) first = now;
                if (seal >= 0 && open < 0 && c.nest().isEntranceOpen(level)) open = now;
                if (adults == 5 && open >= 0 && c.nest().isEntranceOpen(level)) {
                    var workers = TestIsolation.insectsOf(level, c, TermiteWorkerEntity.class);
                    h.assertTrue(seal <= egg && egg < larva && larva < first && first <= open
                            && c.queenCare().getEggsLaid() == 5 && c.brood().countBrood(level) == 0
                            && workers.size() == 5 && workers.stream().filter(TermiteWorkerEntity::secondWorkerForm).count() == 2,
                            "Incomplete or out-of-order founding milestones");
                    SavannaMod.LOGGER.info("[founding-scene] seal={} egg={} larva={} first={} exit={} five={} minor=3 major=2",
                            seal, egg, larva, first, open, now);
                    h.succeed();
                } else if (now > 44900) {
                    h.fail("Stalled: sealed=" + seal + " egg=" + egg + " larva=" + larva + " adults=" + adults + " exit=" + open);
                }
            }
        });
    }

    @GameTest(template = "arena", timeoutTicks = 3600, skyAccess = true)
    public static void sandboxForkAutonomous(GameTestHelper h) {
        var level = h.getLevel();
        TestClock.still(h, 0.0);
        var origin = h.absolutePos(new BlockPos(TestScenes.MIDDLE, TestScenes.SURFACE, TestScenes.MIDDLE));
        var id = TermiteForkScene.start(level, origin);
        var c = ColonyManager.get(level).getColony(id);
        h.assertTrue(c != null && c.version() == SavannaParts.TERMITE_TRIAL && c.getQueen(level) != null,
                "No active trial queen");
        var saved = Colony.load(c.save());
        h.assertTrue(saved.getId().equals(id) && saved.foodMap().investigationsEnabled()
                && saved.foodMap().surveyRadius() == c.foodMap().surveyRadius() && saved.underground() == null
                && !saved.part(SavannaParts.HIDDEN_TRIPS).orElseThrow().isOn(),
                "Investigation or fixed-enclosure settings lost on round trip");
        var workers = TestIsolation.insectsOf(level, c, TermiteWorkerEntity.class);
        h.assertTrue(workers.size() == 6 && workers.stream().filter(TermiteWorkerEntity::secondWorkerForm).count() == 4
                && workers.stream().noneMatch(w -> w.isNoAi() || w.isCarryingSeed()), "Incorrect initial workers");
        var garden = c.part(SavannaParts.FUNGUS_GARDEN).orElseThrow();
        int initial = garden.countCombLayers(level);
        h.assertTrue(initial == 1 && c.foodMap().knownCount() == 0, "Incorrect initial knowledge or comb baseline");
        var plants = List.of(TermiteForkScene.patch(origin, true), TermiteForkScene.patch(origin, false));
        for (boolean left : new boolean[]{true, false}) {
            var route = TermiteForkScene.route(origin, left);
            h.assertTrue(level.isEmptyBlock(route)
                    && level.getBlockState(route.above()).isCollisionShapeFullBlock(level, route.above())
                    && level.getBlockState(TermiteForkScene.patch(origin, left)).is(Blocks.HAY_BLOCK),
                    "Unusable arm or missing patch");
        }

        var sample = c.food().sampleForTests(); // excludes the single starter layer
        h.onEachTick(new Runnable() {
            boolean privateFind, claimed, carried, returned;

            @Override
            public void run() {
                for (var w : workers) {
                    privateFind |= c.foodMap().hasPrivateDiscovery(w.getUUID());
                    var selected = c.food().claimedPlant(level, w.getUUID());
                    if (selected != null && plants.contains(selected)) {
                        h.assertTrue(w.secondWorkerForm(), "A minor claimed hay");
                        claimed = true;
                    }
                    carried |= w.secondWorkerForm() && w.isCarryingSeed();
                }
                returned |= plants.stream().anyMatch(c.foodMap()::confirmed);
                h.assertTrue(sample.deposits <= sample.cuts, "More deposits than cuts");
                if (privateFind && claimed && carried && returned && sample.deposits >= 2
                        && garden.countCombLayers(level) >= initial + 2) {
                    SavannaMod.LOGGER.info("[sandbox] autonomous fork tick={} cuts={} deposits={} known={} layers={}",
                            h.getTick(), sample.cuts, sample.deposits, c.foodMap().knownCount(), garden.countCombLayers(level));
                    h.succeed();
                } else if (h.getTick() > 3550) {
                    h.fail("Fork stalled: private=" + privateFind + " claimed=" + claimed + " carried=" + carried
                            + " confirmed=" + returned + " cuts=" + sample.cuts + " deposits=" + sample.deposits
                            + " scout misses=" + sample.scoutMisses + " " + c.foodMap().describe());
                }
            }
        });
    }

    // Control only the competitors. The minor discovers and reports on the fixed night,
    // and the selected major must claim, cut, return and deposit that same patch unaided.
    @GameTest(template = "arena", timeoutTicks = 3600, skyAccess = true)
    public static void sandboxForkRecruitment(GameTestHelper h) {
        TestClock.still(h, 0);
        var level = h.getLevel();
        var origin = h.absolutePos(new BlockPos(32, 12, 32));
        var patch = TermiteForkScene.patch(origin, true);
        boolean checkpoint = "cut".equals(System.getenv("TERMITE_PLOT_CHECK"));
        var id = checkpoint ? TermiteSandboxSession.get(level).build(level, origin).colonyId()
                : TermiteForkScene.start(level, origin);
        var c = ColonyManager.get(level).getColony(id);
        var map = c.foodMap();
        level.setBlock(TermiteForkScene.patch(origin, false), Blocks.AIR.defaultBlockState(), 3);
        c.food().rescanPlantsSoon();
        var sample = c.food().sampleForTests();
        var workers = TestIsolation.insectsOf(level, c, TermiteWorkerEntity.class);
        var foragers = workers.stream().filter(w -> w.hasRole(ColonyRole.FORAGER)).toList();
        var minor = foragers.stream().filter(w -> !w.secondWorkerForm()).findFirst().orElseThrow();
        var major = foragers.stream().filter(TermiteWorkerEntity::secondWorkerForm).findFirst().orElseThrow();
        workers.forEach(w -> w.setNoAi(true));
        minor.moveTo(patch.getX() + 1.5, patch.getY(), patch.getZ() + 0.5, 0, 0);
        h.onEachTick(new Runnable() {
            long found = -1, report = -1, claim = -1, cut = -1, home = -1;

            public void run() {
                long t = h.getTick();
                if (report < 0 && !map.isKnown(patch)) {
                    h.assertTrue(!map.knows(patch, major.getUUID()) && sample.cuts == 0, "early recruitment");
                    if (found < 0 && map.knows(patch, minor.getUUID())) {
                        found = t;
                        minor.setNoAi(false);
                    }
                    return;
                }
                if (report < 0) {
                    h.assertTrue(found >= 0 && found < t && c.nest().isInside(level, minor.blockPosition())
                            && !map.hasPrivateDiscovery(minor.getUUID()) && map.investigating(patch), "unlinked report");
                    report = t;
                    minor.setNoAi(true);
                    major.setNoAi(false);
                }
                if (claim < 0 && patch.equals(c.food().claimedPlant(level, major.getUUID()))) claim = t;
                if (cut < 0 && major.isCarryingSeed()) {
                    h.assertTrue(claim >= report && c.food().getPiecesCut(patch) == 1 && !map.confirmed(patch),
                            "wrong cutter, plant or early confirmation");
                    cut = t;
                    if (checkpoint) {
                        save(h, major, "cut");
                        return;
                    }
                }
                if (map.confirmed(patch) && home < 0) {
                    h.assertTrue(cut >= 0 && c.nest().isInside(level, major.blockPosition()), "wrong return");
                    home = t;
                }
                if (sample.deposits == 1) {
                    h.assertTrue(home >= cut && cut >= 0 && sample.cuts == 1 && !major.isCarryingSeed()
                            && c.part(SavannaParts.FUNGUS_GARDEN).orElseThrow().countCombLayers(level) == 2,
                            "missing delivery");
                    SavannaMod.LOGGER.info("[plot] minor={} major={} found={} report={} claim={} cut={} home={} deposit={}",
                            minor.getUUID(), major.getUUID(), found, report, claim, cut, home, t);
                    h.succeed();
                }
            }
        });
    }

    private static void save(GameTestHelper h, TermiteWorkerEntity major, String stage) {
        try {
            major.setNoAi(true);
            var dest = Path.of("checkpoint").toAbsolutePath();
            TermiteJourneyTests.saveCheckpoint(h.getLevel(), dest);
            Files.write(dest.resolve("plot.txt"), List.of(stage, major.getColonyId().toString(),
                    major.getUUID().toString(), Long.toString(h.getLevel().getGameTime())));
            SavannaMod.LOGGER.info("[plot] {} carrier={} loaded={}", stage, major.getUUID(), major.isCarryingSeed());
            h.succeed();
        } catch (IOException e) {
            h.fail(e.toString());
        }
    }

    // GameTestServer normally starts its clock at zero. Restore it before any per-tick
    // assertions are scheduled, otherwise the jump runs many callbacks in a single tick.
    @SubscribeEvent
    public static void restoreClock(ServerStartedEvent event) throws IOException {
        String stage = System.getenv("TERMITE_PLOT_CHECK");
        if (!("deliver".equals(stage) || "verify".equals(stage))
                || !(event.getServer() instanceof GameTestServer server)) return;
        if (!server.getWorldPath(LevelResource.ROOT).toAbsolutePath().normalize().equals(Path.of("world").toAbsolutePath()))
            throw new IllegalStateException("Expected disposable test shard");
        var record = Files.readAllLines(Path.of("plot.txt"));
        server.getWorldData().overworldData().setGameTime(Long.parseLong(record.get(3)));
    }

    /** Only run in a fresh disposable shard via tools/termite-sandbox-trip.ps1. */
    @GameTest(template = "arena", timeoutTicks = 2400, skyAccess = true)
    public static void stressForkResume(GameTestHelper h) throws IOException {
        var level = h.getLevel();
        var record = Files.readAllLines(Path.of("plot.txt"));
        boolean deliver = "deliver".equals(System.getenv("TERMITE_PLOT_CHECK"));
        h.assertTrue(record.getFirst().equals(deliver ? "cut" : "accepted"), "wrong checkpoint");
        var c = TermiteSandboxSession.get(level).colony(level);
        h.assertTrue(c != null && c.getId().equals(UUID.fromString(record.get(1))), "lost session or colony");
        var origin = c.getCenter();
        var patch = TermiteForkScene.patch(origin, true);
        var id = UUID.fromString(record.get(2));
        TestClock.movingOver(h, new AABB(origin).inflate(30), 18000);
        var center = new ChunkPos(origin);
        for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++)
            level.setChunkForced(center.x + x, center.z + z, true);
        var garden = c.part(SavannaParts.FUNGUS_GARDEN).orElseThrow();
        var sample = c.food().sampleForTests();
        h.onEachTick(new Runnable() {
            long start = -1;
            public void run() {
                if (!level.isPositionEntityTicking(patch) || !level.isPositionEntityTicking(origin)
                        || !(level.getEntity(id) instanceof TermiteWorkerEntity worker)) return;
                if (start < 0) {
                    start = level.getGameTime();
                    h.assertTrue(worker.isNoAi() && worker.secondWorkerForm() && c.getId().equals(worker.getColonyId())
                            && worker.isCarryingSeed() == deliver && garden.countCombLayers(level) == (deliver ? 1 : 2)
                            && c.food().getPiecesCut(patch) == 1, "wrong carrier or saved accounting");
                    if (deliver) worker.setNoAi(false);
                }
                h.assertTrue(sample.cuts == 0 && sample.deposits <= (deliver ? 1 : 0), "duplicate transfer");
                if (deliver && sample.deposits == 0) return;
                h.assertTrue(!worker.isCarryingSeed() && garden.countCombLayers(level) == 2
                        && c.foodMap().successfulReturns(patch) == 1, "invalid final garden or confirmation");
                if (deliver) save(h, worker, "accepted");
                else if (level.getGameTime() - start >= 100) {
                    SavannaMod.LOGGER.info("[plot] verified carrier={} layers=2 returns=1 replay=0", id);
                    h.succeed();
                }
            }
        });
    }
}
