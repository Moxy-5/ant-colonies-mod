package com.antcolonies.savanna.gametest;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.UUID;

import com.antcolonies.colony.Brood;
import com.antcolonies.colony.Brood.WorkerPath;
import com.antcolonies.colony.Colony;
import com.antcolonies.colony.ColonyManager;
import com.antcolonies.colony.NurseFood;
import com.antcolonies.entity.AntLarvaEntity;
import com.antcolonies.gametest.TestIsolation;
import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.colony.FoodCycle;
import com.antcolonies.savanna.colony.LarvalStage;
import com.antcolonies.savanna.colony.Phase7Trial;
import com.antcolonies.savanna.colony.SavannaParts;
import com.antcolonies.savanna.entity.TermiteSoldierEntity.Rank;
import com.antcolonies.savanna.entity.TermiteWorkerEntity;

import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GameTestServer;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.storage.LevelResource;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@EventBusSubscriber(modid = SavannaMod.MODID)
@GameTestHolder(SavannaMod.MODID)
@PrefixGameTestTemplate(false)
public class Phase7MajorReplayTests {
    private static final String STAGE = System.getenv("TERMITE_P7_MAJOR");
    private static final String FILE = "p7-major.txt";
    private static List<String> restored;

    @SubscribeEvent
    public static void restoreClock(ServerStartedEvent event) throws IOException {
        if (!("full".equals(STAGE) || "adult".equals(STAGE) || "verify".equals(STAGE))
                || !(event.getServer() instanceof GameTestServer server)) return;
        if (!server.getWorldPath(LevelResource.ROOT).toAbsolutePath().normalize().equals(Path.of("world").toAbsolutePath()))
            throw new IllegalStateException("Expected disposable GameTest shard");
        restored = Files.readAllLines(Path.of(FILE));
        server.getWorldData().overworldData().setGameTime(Long.parseLong(restored.get(0)));
    }

    /** Four fresh JVMs, controlled portions. Actual physical nurse delivery is tested separately. */
    @GameTest(template = "arena", timeoutTicks = 500, skyAccess = true)
    public static void stressPhase7MajorRestart(GameTestHelper h) {
        var level = h.getLevel();
        if ("precursor".equals(STAGE)) {
            Colony c = Phase7SoldierDevelopmentTests.prepared(h);
            c.setHungerOn(false);
            c.getQueen(level).setNoAi(true);
            c.getKing(level).setNoAi(true);
            TestIsolation.insectsOf(level, c, TermiteWorkerEntity.class).forEach(w -> w.setNoAi(true));
            c.population().addNewMembers(Rank.MINOR.caste(), level.getGameTime(), 2);
            FoodCycle.nutrition(c).served(level, NurseFood.Recipient.BROOD, UUID.randomUUID(), true, false, 0, 1);
            var juvenile = Phase7SoldierDevelopmentTests.hatchPrepared(h, c, WorkerPath.FEMALE_OPEN, WorkerPath.FEMALE_MAJOR_SOLDIER);
            var dependent = Phase7SoldierDevelopmentTests.hatchPrepared(h, c, WorkerPath.MALE_SECOND, WorkerPath.MALE_SECOND);
            dependent.takeFood();
            h.runAfterDelay(20, () -> {
                for (int i = 0; i < 6; i++) juvenile.takeFood();
                h.assertTrue(LarvalStage.of(juvenile) == LarvalStage.MAJOR_SOFT_PRECURSOR,
                        "major is not at the dependent soft precursor checkpoint");
                save(h, c, juvenile.commitment().id(), juvenile.getUUID(), juvenile.getLastFed(),
                        dependent.commitment().id(), null);
            });
            return;
        }
        if (restored == null) {
            h.fail("Run the four disposable processes from tools/termite-p7-major.ps1");
            return;
        }
        UUID colonyId = UUID.fromString(restored.get(1));
        UUID commitmentId = UUID.fromString(restored.get(2));
        UUID juvenileBody = UUID.fromString(restored.get(3));
        long lastMeal = Long.parseLong(restored.get(4));
        UUID siblingId = UUID.fromString(restored.get(5));
        Colony c = ColonyManager.get(level).getColony(colonyId);
        h.assertTrue(c != null && Phase7Trial.active(c) && ColonyManager.get(level).unreadCount() == 0,
                "valid Phase 7 commitment lost, legacy conversion, or unsupported colony");
        c.population().setOnForTests(false);
        var center = new ChunkPos(c.getCenter());
        for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) level.setChunkForced(center.x + x, center.z + z, true);

        if ("full".equals(STAGE)) {
            h.runAfterDelay(80, () -> {
                var juvenile = young(h, c, commitmentId);
                h.assertTrue(juvenile.getUUID().equals(juvenileBody) && juvenile.getFed() == 6 && juvenile.getLastFed() == lastMeal
                        && juvenile.commitment().path() == WorkerPath.FEMALE_MAJOR_SOLDIER
                        && LarvalStage.of(juvenile) == LarvalStage.MAJOR_SOFT_PRECURSOR
                        && c.getCount(Rank.MAJOR.caste()) == 0 && c.brood().countBrood(level) == 2
                        && young(h, c, siblingId).getFed() == 1, "precursor or dependent sibling did not resume");
                while (juvenile.wantsFood()) juvenile.takeFood();
                h.assertTrue(juvenile.getFed() == 10 && LarvalStage.of(juvenile) == LarvalStage.MAJOR_HARDENING
                        && !c.brood().hatchLarva(level, juvenile), "committed major skipped hardening");
                save(h, c, commitmentId, juvenile.getUUID(), juvenile.getLastFed(), siblingId, null);
            });
        } else if ("adult".equals(STAGE)) {
            h.runAfterDelay(130, () -> {
                var soldier = adult(h, c, commitmentId, siblingId, lastMeal);
                save(h, c, commitmentId, juvenileBody, lastMeal, siblingId, soldier);
            });
        } else {
            UUID soldier = UUID.fromString(restored.get(6));
            h.runAfterDelay(80, () -> h.assertTrue(adult(h, c, commitmentId, siblingId, lastMeal).equals(soldier),
                    "different soldier on second reopen"));
            h.runAfterDelay(180, () -> {
                h.assertTrue(adult(h, c, commitmentId, siblingId, lastMeal).equals(soldier), "soldier duplicated or left on replay");
                SavannaMod.LOGGER.info("[p7-major-replay] verify colony={} commitment={} adult={} stable=100 sibling={}",
                        c.getId(), commitmentId, soldier, siblingId);
                h.succeed();
            });
        }
    }

    private static AntLarvaEntity young(GameTestHelper h, Colony c, UUID key) {
        return c.brood().getLarvae(h.getLevel()).stream()
                .filter(l -> l.commitment() != null && l.commitment().id().equals(key)).findFirst().orElseThrow();
    }

    private static UUID adult(GameTestHelper h, Colony c, UUID key, UUID siblingId, long lastMeal) {
        var level = h.getLevel();
        var s = c.part(SavannaParts.SOLDIERS).orElseThrow();
        var majors = s.getSoldiers(level).stream().filter(w -> w.getRank() == Rank.MAJOR).toList();
        h.assertTrue(s.count(Rank.MAJOR) == 1 && s.nymphsToBe(level, Rank.MAJOR) == 0 && majors.size() == 1
                && c.brood().getLarvae(level).stream().noneMatch(l -> l.commitment() != null && l.commitment().id().equals(key))
                && c.brood().countBrood(level) == 1 && young(h, c, siblingId).getFed() == 1
                && majors.getFirst().getGrownUpAt() - lastMeal >= Brood.HARDEN_TICKS, "hardening replay did not reconcile");
        return majors.getFirst().getUUID();
    }

    private static void save(GameTestHelper h, Colony c, UUID commitment, UUID juvenile, long lastMeal,
                             UUID sibling, UUID adult) {
        var level = h.getLevel();
        var dest = Path.of("checkpoint").toAbsolutePath();
        try {
            TermiteJourneyTests.saveCheckpoint(level, dest);
            long now = level.getGameTime();
            Files.write(dest.resolve(FILE), List.of(Long.toString(now), c.getId().toString(), commitment.toString(),
                    juvenile.toString(), Long.toString(lastMeal), sibling.toString(), adult == null ? "-" : adult.toString()));
            SavannaMod.LOGGER.info("[p7-major-replay] stage={} now={} colony={} commitment={} young={} lastMeal={} sibling={} adult={}",
                    STAGE, now, c.getId(), commitment, juvenile, lastMeal, sibling, adult);
            h.succeed();
        } catch (IOException error) {
            h.fail(error.toString());
        }
    }
}
