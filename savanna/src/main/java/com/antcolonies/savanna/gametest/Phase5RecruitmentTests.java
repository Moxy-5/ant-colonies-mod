package com.antcolonies.savanna.gametest;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.UUID;

import com.antcolonies.colony.AwayLife;
import com.antcolonies.colony.Brood;
import com.antcolonies.colony.Brood.WorkerPath;
import com.antcolonies.colony.Caste;
import com.antcolonies.colony.Colony;
import com.antcolonies.colony.ColonyManager;
import com.antcolonies.colony.NurseFood;
import com.antcolonies.entity.AntEggEntity;
import com.antcolonies.entity.AntLarvaEntity;
import com.antcolonies.gametest.TestIsolation;
import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.block.FungusCombBlock;
import com.antcolonies.savanna.colony.FoodCycle;
import com.antcolonies.savanna.colony.LarvalStage;
import com.antcolonies.savanna.colony.SavannaParts;
import com.antcolonies.savanna.entity.TermiteSoldierEntity.Rank;
import com.antcolonies.savanna.entity.TermiteWorkerEntity;
import com.antcolonies.savanna.sandbox.TermiteForkScene;

import net.minecraft.core.BlockPos;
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

/** Controlled transition tests. The fork provides six adults and three preloaded nodules.
 * Direct laying bypasses queen credits. Injected care receipts here do NOT prove foraging or autonomous care. */
@EventBusSubscriber(modid = SavannaMod.MODID)
@GameTestHolder(SavannaMod.MODID)
@PrefixGameTestTemplate(false)
public class Phase5RecruitmentTests {
    private static Colony scene(GameTestHelper h) {
        var level = h.getLevel();
        var id = TermiteForkScene.start(level, h.absolutePos(new BlockPos(32, 12, 32)));
        var c = ColonyManager.get(level).getColony(id);
        FoodCycle.enable(c);
        SavannaMod.LOGGER.info("[p5-branch] fixture seed={} colony={} 6 workers 3 preload", level.getSeed(), id);
        TestIsolation.insectsOf(level, c, TermiteWorkerEntity.class).forEach(w -> w.setNoAi(true));
        h.assertTrue(c.nurseFood().counted(level) == 3 && !FoodCycle.hasAcceptedHarvestBroodMeal(c),
                "expected preloaded control only");
        return c;
    }

    private static AntEggEntity lay(GameTestHelper h, Colony c) {
        var level = h.getLevel();
        var p = c.brood().pickEggSpot(level, level.getRandom());
        h.assertTrue(p != null, "no space");
        c.queenCare().layStreamEgg(level, p.getX() + 0.5, p.getY(), p.getZ() + 0.5, 1);
        return c.brood().getEggs(level).stream().filter(e -> e.blockPosition().equals(p)).findFirst().orElseThrow();
    }

    private static AntLarvaEntity hatch(GameTestHelper h, Colony c, WorkerPath expected) {
        var level = h.getLevel();
        var egg = lay(h, c);
        var identity = egg.commitment();
        h.assertTrue(identity != null && identity.path() == (expected == WorkerPath.MALE_SECOND
                ? WorkerPath.MALE_SECOND : WorkerPath.FEMALE_OPEN), "wrong sex at laying: " + identity);
        h.assertTrue(c.brood().hatchEgg(level, egg) && !c.brood().hatchEgg(level, egg), "duplicate or missing hatch");
        var larva = c.brood().getLarvae(level).stream()
                .filter(l -> identity.id().equals(l.commitment().id())).findFirst().orElseThrow();
        h.assertTrue(larva.commitment().path() == expected && (expected == WorkerPath.FEMALE_MINOR_SOLDIER
                ? Rank.MINOR.caste().equals(larva.getGrowsInto(c)) : larva.getGrowsInto(c) == null),
                "wrong commitment: " + larva.commitment());
        SavannaMod.LOGGER.info("[p5-branch] tick={} egg={} -> {} rank={} demand={}", h.getTick(), identity, expected,
                larva.getGrowsInto(c), c.brood().soldierWanted(level));
        return larva;
    }

    /** Inject the same accepted event as the feeding goal to isolate the commitment boundary. */
    private static void receipt(GameTestHelper h, Colony c, UUID id) {
        FoodCycle.nutrition(c).served(h.getLevel(), NurseFood.Recipient.BROOD, id, true, false, 0, 1);
        h.assertTrue(FoodCycle.hasAcceptedHarvestBroodMeal(c), "missing controlled receipt");
    }

    @GameTest(template = "arena", timeoutTicks = 180, skyAccess = true)
    public static void phase5RecruitBoundaryAndWorkerCap(GameTestHelper h) {
        var c = scene(h);
        var level = h.getLevel();
        var brood = c.brood();
        var soldiers = c.part(SavannaParts.SOLDIERS).orElseThrow();
        var worker = hatch(h, c, WorkerPath.FEMALE_FIRST);
        var id = worker.commitment().id();
        var bed = c.nurseFood().findFood(level, level.getRandom());
        h.assertTrue(!c.nurseFood().takeFoodAt(level, bed, false).isEmpty() && brood.soldierWanted(level) == null,
                "withdrawal opened recruitment");
        var care = FoodCycle.nutrition(c);
        care.served(level, NurseFood.Recipient.QUEEN, null, true, false, 0, 1);
        care.served(level, NurseFood.Recipient.KING, null, true, false, 1, 0);
        care.served(level, NurseFood.Recipient.BROOD, id, true, false, 0, 0); // refused
        worker.takeFood(); // founding/fallback care, not a receipt
        h.assertTrue(brood.soldierWanted(level) == null && !care.harvestedMeal(), "non-brood or refused transfer qualified");
        worker.takeFood();
        care.served(level, NurseFood.Recipient.BROOD, id, true, false, 1, 2);
        h.assertTrue(Rank.MINOR.caste().equals(brood.soldierWanted(level)), "eligible garden did not open demand");
        hatch(h, c, WorkerPath.MALE_SECOND);
        h.assertTrue(Rank.MINOR.caste().equals(brood.soldierWanted(level)), "male used the allocation");
        var state = level.getBlockState(bed);
        level.setBlock(bed, state.setValue(FungusCombBlock.NODULES, 0), 3);
        hatch(h, c, WorkerPath.FEMALE_FIRST);
        h.assertTrue(brood.soldierWanted(level) == null, "empty garden still recruited");
        level.setBlock(bed, state, 3);
        var cap = c.profile().colony().maxWorkers();
        c.setCount(Caste.WORKER, cap);
        while (worker.wantsFood()) worker.takeFood();
        h.assertTrue(!brood.hatchLarva(level, worker) && worker.commitment().path() == WorkerPath.FEMALE_FIRST
                && worker.getGrowsInto(c) == null, "worker converted at cap");
        c.setCount(Caste.WORKER, 6);
        h.assertTrue(brood.hatchLarva(level, worker) && c.getCount(Caste.WORKER) == 7, "worker lost its place");
        hatch(h, c, WorkerPath.MALE_SECOND);
        hatch(h, c, WorkerPath.FEMALE_MINOR_SOLDIER);
        hatch(h, c, WorkerPath.FEMALE_FIRST); // same tick
        h.assertTrue(soldiers.nymphsToBe(level, Rank.MINOR) == 1 && brood.soldierWanted(level) == null
                && soldiers.addFor(cap, level.getGameTime()).isEmpty() && soldiers.count(Rank.MAJOR) == 0
                && soldiers.count(Rank.MINOR) == 0, "simultaneous recruitment or population bypass");
        h.succeed();
    }

    private static void missing(GameTestHelper h, boolean major) {
        var c = scene(h);
        var level = h.getLevel();
        receipt(h, c, UUID.randomUUID());
        h.assertTrue(Rank.MINOR.caste().equals(c.brood().soldierWanted(level)), "no demand in positive control");
        for (var w : TestIsolation.insectsOf(level, c, TermiteWorkerEntity.class)) {
            if (w.secondWorkerForm() != major) continue;
            w.discard();
            c.setCount(Caste.WORKER, c.getCount(Caste.WORKER) - 1);
        }
        h.assertTrue(c.brood().soldierWanted(level) == null, "missing form ignored");
        hatch(h, c, WorkerPath.FEMALE_FIRST);
        h.succeed();
    }

    @GameTest(template = "arena", timeoutTicks = 100, skyAccess = true)
    public static void phase5RecruitMissingMinor(GameTestHelper h) { missing(h, false); }

    @GameTest(template = "arena", timeoutTicks = 100, skyAccess = true)
    public static void phase5RecruitMissingMajor(GameTestHelper h) { missing(h, true); }

    private static AntLarvaEntity pale(GameTestHelper h, Colony c) {
        receipt(h, c, UUID.randomUUID());
        var young = hatch(h, c, WorkerPath.FEMALE_MINOR_SOLDIER);
        for (int step : new int[]{1, 1, 2, 3}) {
            h.assertTrue(LarvalStage.of(young) == step && young.getMeal() == 6, "skipped larval molt");
            young.takeFood();
        }
        h.assertTrue(LarvalStage.of(young) == 4 && young.wantsFood(), "no dependent pale stage");
        return young;
    }

    private static void checkPale(GameTestHelper h, Colony c, AntLarvaEntity young) {
        var level = h.getLevel();
        var s = c.part(SavannaParts.SOLDIERS).orElseThrow();
        h.assertTrue(young.isAlive() && young.getFed() == 4 && young.wantsFood() && LarvalStage.of(young) == 4
                && young.commitment().path() == WorkerPath.FEMALE_MINOR_SOLDIER && Rank.MINOR.caste().equals(young.getGrowsInto(c))
                && c.brood().countBrood(level) == 1 && s.nymphsToBe(level, Rank.MINOR) == 1
                && s.getSoldiers(level).isEmpty() && s.count(Rank.MINOR) == 0 && s.count(Rank.MAJOR) == 0
                && !c.brood().hatchLarva(level, young), "pale stage advanced or became a guard without care");
    }

    private static void finish(GameTestHelper h, Colony c, AntLarvaEntity young) {
        checkPale(h, c, young);
        young.takeFood();
        h.assertTrue(LarvalStage.of(young) == 4 && young.wantsFood(), "presoldier did not need its last meal");
        young.takeFood();
        h.assertTrue(LarvalStage.of(young) == 5 && !young.wantsFood() && !c.brood().hatchLarva(h.getLevel(), young),
                "guard before hardening");
        SavannaMod.LOGGER.info("[p5-molt] tick={} {} final portion=6 at={} hardening={}", h.getTick(),
                young.commitment(), young.getLastFed(), Brood.HARDEN_TICKS);
    }

    private static UUID adult(GameTestHelper h, Colony c) {
        var level = h.getLevel();
        var s = c.part(SavannaParts.SOLDIERS).orElseThrow();
        var guards = s.getSoldiers(level);
        h.assertTrue(guards.size() == 1 && guards.getFirst().getRank() == Rank.MINOR && s.count(Rank.MINOR) == 1
                && s.count(Rank.MAJOR) == 0 && s.nymphsToBe(level, Rank.MINOR) == 0 && c.brood().countBrood(level) == 0
                && c.brood().soldierWanted(level) == null, "guard missing, promoted or double-counted");
        var guard = guards.getFirst();
        SavannaMod.LOGGER.info("[p5-molt] tick={} minor={} adultAt={} living=1 committed=0 majors=0", h.getTick(),
                guard.getUUID(), guard.getGrownUpAt());
        return guard.getUUID();
    }

    @GameTest(template = "arena", timeoutTicks = 240, skyAccess = true)
    public static void phase5RecruitInterruptedMolt(GameTestHelper h) {
        var c = scene(h);
        var young = pale(h, c);
        h.runAfterDelay(60, () -> finish(h, c, young));
        h.runAfterDelay(90, () -> h.assertTrue(young.isAlive() && LarvalStage.of(young) == 5
                && c.getCount(Rank.MINOR.caste()) == 0, "duty before hardening"));
        h.runAfterDelay(140, () -> {
            adult(h, c);
            h.succeed();
        });
    }

    @GameTest(template = "arena", timeoutTicks = 220, skyAccess = true)
    public static void phase5RecruitFrozenAndDistant(GameTestHelper h) {
        var c = scene(h);
        var level = h.getLevel();
        var young = pale(h, c);
        var s = c.part(SavannaParts.SOLDIERS).orElseThrow();
        c.away().setOnForTests(true);
        c.away().setGraceForTests(0L);
        c.away().setFarForTests(false);
        c.away().setAwayForTests(true);
        c.away().freeze(level, young);
        h.assertTrue(c.brood().countBrood(level) == 1 && s.nymphsToBe(level, Rank.MINOR) == 1,
                "frozen slot counted twice or lost");
        h.assertTrue(AwayLife.backFromFrozen(level, young, c.getId()), "did not fold");
        var saved = Colony.load(c.save());
        var inside = saved.brood().youngInsideForTests().getFirst();
        h.assertTrue(inside.fed() == 4 && inside.commitment().equals(young.commitment())
                && Rank.MINOR.caste().equals(inside.growsInto()) && FoodCycle.hasAcceptedHarvestBroodMeal(saved)
                && saved.brood().countBrood(level) == 1, "lost simulated rank, meal or identity");
        h.runAfterDelay(60, () -> {
            var held = c.brood().youngInsideForTests().getFirst();
            h.assertTrue(held.fed() == 4 && held.commitment().equals(inside.commitment())
                    && s.nymphsToBe(level, Rank.MINOR) == 1 && s.count(Rank.MINOR) == 0, "advanced without simulated care");
            c.away().setAwayForTests(false);
        });
        h.runAfterDelay(110, () -> {
            var returned = c.brood().getLarvae(level).getFirst();
            h.assertTrue(returned.commitment().equals(inside.commitment()), "identity changed at return");
            finish(h, c, returned);
            c.away().setAwayForTests(true);
            c.away().freeze(level, returned);
            h.assertTrue(AwayLife.backFromFrozen(level, returned, c.getId()), "did not fold final molt");
        });
        h.runAfterDelay(190, () -> {
            h.assertTrue(c.away().isAway(level) && c.brood().countBrood(level) == 0
                    && s.count(Rank.MINOR) == 1 && c.population().inside(Rank.MINOR.caste()) == 1
                    && s.count(Rank.MAJOR) == 0, "distant emergence missing or duplicated");
            h.succeed();
        });
    }

    @GameTest(template = "arena", timeoutTicks = 120, skyAccess = true)
    public static void phase5RecruitQueuedSiblings(GameTestHelper h) {
        var c = scene(h);
        var level = h.getLevel();
        receipt(h, c, UUID.randomUUID());
        for (var worker : TestIsolation.insectsOf(level, c, TermiteWorkerEntity.class)) c.away().foldInNow(level, worker);
        var paths = List.of(WorkerPath.MALE_SECOND, WorkerPath.FEMALE_FIRST, WorkerPath.FEMALE_OPEN,
                WorkerPath.FEMALE_OPEN, WorkerPath.UNDECIDED);
        var eggs = paths.stream().map(path -> new Brood.Commitment(UUID.randomUUID(), path)).toList();
        for (var egg : eggs) c.brood().addInsideForTests(new Brood.Young(true, 1, 0, null, egg));
        c.away().setOnForTests(true);
        c.away().setGraceForTests(0L);
        c.away().setFarForTests(false);
        c.away().setAwayForTests(true);
        h.runAfterDelay(60, () -> {
            var young = c.brood().youngInsideForTests();
            var expected = List.of(WorkerPath.MALE_SECOND, WorkerPath.FEMALE_FIRST,
                    WorkerPath.FEMALE_MINOR_SOLDIER, WorkerPath.FEMALE_FIRST, WorkerPath.UNDECIDED);
            h.assertTrue(c.away().isAway(level) && c.population().inside(Caste.WORKER) == 6
                    && c.population().secondWorkersInside() == 4 && young.size() == eggs.size(), "invalid away fixture");
            for (int i = 0; i < young.size(); i++) {
                var one = young.get(i);
                h.assertTrue(!one.isEgg() && one.commitment().id().equals(eggs.get(i).id())
                        && one.commitment().path() == expected.get(i)
                        && (i == 2 ? Rank.MINOR.caste().equals(one.growsInto()) : one.growsInto() == null),
                        "wrong queued hatch " + i + ": " + one);
            }
            h.assertTrue(c.brood().insideGrowingInto(Rank.MINOR.caste()) == 1 && c.brood().soldierWanted(level) == null,
                    "queued siblings took the same vacancy");
            SavannaMod.LOGGER.info("[p5-branch] tick={} queued={} committed=1", h.getTick(), young);
            h.succeed();
        });
    }

    @GameTest(template = "arena", timeoutTicks = 120, skyAccess = true)
    public static void phase5RecruitTenthStreamEgg(GameTestHelper h) {
        var c = scene(h);
        var level = h.getLevel();
        var brood = c.brood();
        for (int i = 0; i < 9; i++)
            h.assertTrue(brood.placeEgg(level, brood.pickEggSpot(level, level.getRandom())), "no place " + i);
        var egg = lay(h, c);
        var original = egg.commitment();
        long hatchAt = level.getGameTime() + 483;
        egg.setHatchAt(hatchAt);
        var worker = TestIsolation.insectsOf(level, c, TermiteWorkerEntity.class).getFirst();
        h.assertTrue(original.path() == WorkerPath.FEMALE_OPEN && brood.pickUpEgg(level, worker, egg), "pickup failed");
        h.assertTrue(Colony.load(c.save()).brood().countBrood(level) == 10 && brood.countEggs(level) == 9,
                "lost or double-counted carried egg");
        c.queenCare().layStreamEgg(level, worker.getX(), worker.getY(), worker.getZ(), 1);
        h.assertTrue(c.queenCare().getEggsLaid() == 1 && brood.isFull(level), "eleventh egg accepted");
        worker.kill();
        h.assertTrue(brood.countBrood(level) == 10 && !brood.holdsEgg(worker.getUUID())
                && brood.getEggs(level).stream().filter(e -> original.equals(e.commitment())
                && e.getHatchAt() == hatchAt).count() == 1, "death changed clock or sex or duplicated the load");
        h.succeed();
    }

    @GameTest(template = "arena", timeoutTicks = 120, skyAccess = true)
    public static void phase5RecruitLossReopensDemand(GameTestHelper h) {
        var c = scene(h);
        var level = h.getLevel();
        var young = pale(h, c);
        hatch(h, c, WorkerPath.MALE_SECOND);
        var worker = hatch(h, c, WorkerPath.FEMALE_FIRST);
        c.brood().starveLarva(level, young);
        h.assertTrue(!young.isAlive() && Rank.MINOR.caste().equals(c.brood().soldierWanted(level))
                && worker.getGrowsInto(c) == null, "lost presoldier retained a vacancy or diverted a worker");
        hatch(h, c, WorkerPath.MALE_SECOND);
        var next = hatch(h, c, WorkerPath.FEMALE_MINOR_SOLDIER);
        h.assertTrue(!next.commitment().id().equals(young.commitment().id()) && next.getFed() == 0
                && c.brood().soldierWanted(level) == null, "replacement inherited identity or meals");
        h.succeed();
    }

    private static final String STEP = System.getenv("TERMITE_P5_MOLT");
    private static final String FILE = "p5-molt.txt";
    private static List<String> checkpoint;

    private static void save(GameTestHelper h, Colony c, UUID id, long fedAt) {
        var target = Path.of("checkpoint").toAbsolutePath();
        try {
            TermiteJourneyTests.saveCheckpoint(h.getLevel(), target);
            Files.write(target.resolve(FILE), List.of(c.getId().toString(), id.toString(),
                    Long.toString(h.getLevel().getGameTime()), Long.toString(fedAt)));
            SavannaMod.LOGGER.info("[p5-molt] save={} colony={} id={} lastFed={}", STEP, c.getId(), id, fedAt);
            h.succeed();
        } catch (IOException ex) {
            h.fail(ex.toString());
        }
    }

    @SubscribeEvent
    public static void restoreClock(ServerStartedEvent event) throws IOException {
        if (!("resume".equals(STEP) || "verify".equals(STEP)) || !(event.getServer() instanceof GameTestServer server)) return;
        if (!server.getWorldPath(LevelResource.ROOT).toAbsolutePath().normalize().equals(Path.of("world").toAbsolutePath()))
            throw new IllegalStateException("Expected disposable shard");
        checkpoint = Files.readAllLines(Path.of(FILE));
        server.getWorldData().overworldData().setGameTime(Long.parseLong(checkpoint.get(2)));
    }

    @GameTest(template = "arena", timeoutTicks = 400, skyAccess = true)
    public static void stressP5PresoldierRestart(GameTestHelper h) {
        if ("middle".equals(STEP)) {
            var c = scene(h);
            var young = pale(h, c);
            h.runAfterDelay(60, () -> {
                checkPale(h, c, young);
                save(h, c, young.commitment().id(), young.getLastFed());
            });
            return;
        }
        if (checkpoint == null) {
            h.fail("Use tools/termite-p5-molt.ps1 on a fresh shard");
            return;
        }
        var level = h.getLevel();
        var mgr = ColonyManager.get(level);
        var c = mgr.getColony(UUID.fromString(checkpoint.get(0)));
        var id = UUID.fromString(checkpoint.get(1));
        h.assertTrue(c != null && FoodCycle.hasAcceptedHarvestBroodMeal(c) && mgr.unreadCount() == 0, "lost trial");
        var center = new ChunkPos(c.getCenter());
        for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) level.setChunkForced(center.x + x, center.z + z, true);
        if ("resume".equals(STEP)) {
            h.runAfterDelay(80, () -> {
                var young = c.brood().getLarvae(level).getFirst();
                h.assertTrue(id.equals(young.commitment().id()) && young.getLastFed() == Long.parseLong(checkpoint.get(3)),
                        "identity or last meal changed on restart");
                finish(h, c, young);
            });
            h.runAfterDelay(160, () -> save(h, c, adult(h, c), 0));
        } else {
            h.runAfterDelay(100, () -> {
                h.assertTrue(adult(h, c).equals(id), "different soldier after second restart");
                h.succeed();
            });
        }
    }
}
