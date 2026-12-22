package com.antcolonies.savanna.gametest;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.UUID;

import com.antcolonies.colony.AwayLife;
import com.antcolonies.colony.Brood;
import com.antcolonies.colony.Caste;
import com.antcolonies.colony.Colony;
import com.antcolonies.colony.ColonyRole;
import com.antcolonies.savanna.entity.TermiteKingEntity;
import com.antcolonies.colony.ColonyManager;
import com.antcolonies.entity.AbstractAntEntity;
import com.antcolonies.entity.AntLarvaEntity;
import com.antcolonies.gametest.TestIsolation;
import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.colony.LarvalStage;
import com.antcolonies.savanna.colony.SavannaParts;
import com.antcolonies.savanna.entity.TermiteWorkerEntity;
import com.antcolonies.savanna.registry.SavannaBlocks;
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

@EventBusSubscriber(modid = SavannaMod.MODID)
@GameTestHolder(SavannaMod.MODID)
@PrefixGameTestTemplate(false)
public class TermiteEggTests {
    private static final String STEP = System.getenv("TERMITE_EGG_CHECK");
    private static List<String> record;

    private record Transfer(Colony colony, AbstractAntEntity nurse, Brood.Commitment identity) {}

    private static Transfer pickup(GameTestHelper h) {
        var level = h.getLevel();
        var origin = h.absolutePos(new BlockPos(32, 12, 32));
        var id = TermiteForkScene.start(level, origin);
        var c = ColonyManager.get(level).getColony(id);
        var workers = TestIsolation.insectsOf(level, c, TermiteWorkerEntity.class);
        workers.forEach(w -> w.setNoAi(true));
        var nurse = workers.stream().filter(w -> !w.secondWorkerForm()).findFirst().orElseThrow();
        var brood = c.brood();
        for (int i = 0; i < 9; i++) {
            var spot = brood.pickEggSpot(level, level.getRandom());
            h.assertTrue(spot != null && brood.placeEgg(level, spot), "missing nursery space at " + i);
        }
        h.assertTrue(!brood.isFull(level), "ninth egg took two places");
        // Controlled rescue of a displaced founding egg with part of its incubation left.
        c.queenCare().layFoundingEgg(level, nurse.getX(), nurse.getY(), nurse.getZ());
        var egg = brood.getEggs(level).stream().filter(e -> e.commitment() != null).findFirst().orElseThrow();
        egg.setPlaced(false);
        egg.setHatchAt(level.getGameTime() + 600);
        h.assertTrue(brood.pickUpEgg(level, nurse, egg), "pickup failed");
        h.assertTrue(!brood.pickUpEgg(level, workers.get(1), egg), "a second worker got the same egg");
        h.assertTrue(brood.countEggs(level) == 9 && brood.countBrood(level) == 10 && brood.isFull(level),
                "pickup reopened a full nursery");
        int laid = c.queenCare().getEggsLaid();
        c.queenCare().layStreamEgg(level, nurse.getX(), nurse.getY(), nurse.getZ(), 1);
        h.assertTrue(c.queenCare().getEggsLaid() == laid && brood.countBrood(level) == 10, "eleventh egg accepted");
        return new Transfer(c, nurse, egg.commitment());
    }

    @GameTest(template = "arena", timeoutTicks = 200, skyAccess = true)
    public static void trialTenthEggFoldsOnce(GameTestHelper h) {
        var t = pickup(h);
        var level = h.getLevel();
        t.colony.away().foldInNow(level, t.nurse);
        var saved = Colony.load(t.colony.save());
        var inside = saved.brood().youngInsideForTests();
        h.assertTrue(inside.size() == 1 && inside.getFirst().isEgg() && inside.getFirst().left() == 600
                && t.identity.equals(inside.getFirst().commitment()) && saved.brood().countBrood(level) == 10
                && !saved.save().contains("carriedEggs"), "away transfer duplicated or changed the egg");
        h.succeed();
    }

    @GameTest(template = "arena", timeoutTicks = 200, skyAccess = true)
    public static void trialTenthEggDropsOnce(GameTestHelper h) {
        var t = pickup(h);
        var level = h.getLevel();
        t.nurse.kill();
        var brood = t.colony.brood();
        h.assertTrue(brood.countBrood(level) == 10 && brood.countEggs(level) == 10
                && brood.getEggs(level).stream().filter(e -> t.identity.equals(e.commitment())
                && !e.isPlaced() && e.getHatchAt() == level.getGameTime() + 600).count() == 1
                && !t.colony.save().contains("carriedEggs"), "wrong death drop");
        h.succeed();
    }

    @GameTest(template = "arena", timeoutTicks = 200, skyAccess = true)
    public static void trialTenthEggInterrupted(GameTestHelper h) {
        var t = pickup(h);
        var level = h.getLevel();
        var brood = t.colony.brood();
        var occupied = brood.getEggs(level).getFirst().blockPosition();
        h.assertTrue(!brood.placeEgg(level, occupied, t.nurse) && t.nurse.isCarryingEgg()
                && brood.countBrood(level) == 10, "blocked bed consumed the load");
        t.nurse.fallParalysedNow();
        h.assertTrue(!t.nurse.isCarryingEgg() && brood.countBrood(level) == 10 && brood.countEggs(level) == 10
                && brood.getEggs(level).stream().anyMatch(e -> t.identity.equals(e.commitment()) && !e.isPlaced())
                && !t.colony.save().contains("carriedEggs"), "interruption stranded the slot");
        h.succeed();
    }

    @GameTest(template = "arena", timeoutTicks = 200, skyAccess = true)
    public static void trialTenthEggRepeatedHandoffs(GameTestHelper h) {
        var t = pickup(h);
        var level = h.getLevel();
        var brood = t.colony.brood();
        var worker = t.nurse;
        var other = TestIsolation.insectsOf(level, t.colony, TermiteWorkerEntity.class).stream()
                .filter(w -> !w.secondWorkerForm() && w != t.nurse).findFirst().orElseThrow();
        other.moveTo(worker.position());
        for (int i = 0; i < 12; i++) {
            brood.dropEgg(level, worker);
            var egg = brood.getEggs(level).stream().filter(e -> t.identity.equals(e.commitment())).findFirst().orElseThrow();
            worker = worker == t.nurse ? other : t.nurse;
            h.assertTrue(brood.pickUpEgg(level, worker, egg) && brood.countBrood(level) == 10
                    && t.colony.save().getList("carriedEggs", 10).size() == 1, "bad handoff " + i);
        }
        brood.dropEgg(level, worker);
        // A later loose egg must gain identity without acquiring a founding worker path.
        var loose = brood.getEggs(level).stream().filter(e -> e.commitment() == null).findFirst().orElseThrow();
        loose.setPlaced(false);
        h.assertTrue(brood.pickUpEgg(level, worker, loose), "loose egg refused");
        brood.dropEgg(level, worker);
        h.assertTrue(brood.getEggs(level).stream().anyMatch(e -> e.commitment() != null
                && e.commitment().id().equals(loose.getUUID()) && e.commitment().path() == Brood.WorkerPath.UNDECIDED)
                && brood.countBrood(level) == 10 && !t.colony.save().contains("carriedEggs"), "stale or changed load");
        h.succeed();
    }

    @GameTest(template = "arena", timeoutTicks = 300, skyAccess = true)
    public static void trialFirstFiveSimulatedCap(GameTestHelper h) {
        var level = h.getLevel();
        var c = ColonyManager.get(level).getColony(TermiteForkScene.start(level, h.absolutePos(new BlockPos(32, 12, 32))));
        TestIsolation.insectsOf(level, c, TermiteWorkerEntity.class).forEach(w -> w.setNoAi(true));
        c.setHungerOn(false);
        int cap = c.profile().colony().maxWorkers();
        c.setCount(Caste.WORKER, cap);
        var identity = new Brood.Commitment(UUID.randomUUID(), Brood.WorkerPath.MALE_SECOND);
        c.brood().addInsideForTests(new Brood.Young(false, 0, c.profile().brood().larvaMeal(), null, identity));
        c.away().setOnForTests(true);
        c.away().setAwayForTests(true);
        c.away().setGraceForTests(0L);
        c.away().setFarForTests(false);
        h.runAfterDelay(80, () -> {
            var waiting = c.brood().youngInsideForTests();
            h.assertTrue(c.away().isAway(level) && c.brood().soldierWanted(level) != null
                    && waiting.size() == 1 && waiting.getFirst().growsInto() == null
                    && identity.equals(waiting.getFirst().commitment()), "away worker diverted at cap");
            int majors = c.population().secondWorkersInside();
            c.setCount(Caste.WORKER, cap - 1);
            h.runAfterDelay(60, () -> {
                h.assertTrue(c.brood().insideCount() == 0 && c.getCount(Caste.WORKER) == cap
                        && c.population().secondWorkersInside() == majors + 1, "away major failed to emerge");
                h.succeed();
            });
        });
    }

    private record RoyalRoom(Colony colony, TermiteKingEntity king, TermiteWorkerEntity nurse,
            BlockPos edge, Brood.Commitment egg) {}

    // Control the layout and the available helpers. All movement after setup uses the ordinary goals.
    private static RoyalRoom clutch(GameTestHelper h, boolean isolated) {
        var level = h.getLevel();
        var origin = h.absolutePos(new BlockPos(32, 12, 32));
        var c = ColonyManager.get(level).getColony(TermiteForkScene.start(level, origin));
        var workers = TestIsolation.insectsOf(level, c, TermiteWorkerEntity.class);
        workers.forEach(w -> w.setNoAi(true));
        var nurse = workers.stream().filter(w -> !w.secondWorkerForm() && w.hasRole(ColonyRole.NURSE))
                .findFirst().orElseThrow();
        var king = (TermiteKingEntity) c.getKing(level);
        var room = c.nest().getHomeRoomCells(level);
        var edge = room.stream().max(java.util.Comparator.comparingDouble(p -> p.distSqr(king.blockPosition()))).orElseThrow();
        var cluster = room.stream().filter(p -> p.distSqr(edge) > 2)
                .sorted(java.util.Comparator.comparingDouble(p -> p.distSqr(king.blockPosition()))).limit(4).toList();
        h.assertTrue(cluster.size() == 4, "need four cluster cells");
        var first = isolated ? edge : room.stream().filter(p -> !cluster.contains(p)
                && cluster.stream().anyMatch(q -> q.distSqr(p) == 1)).findFirst().orElseThrow();
        c.queenCare().layFoundingEgg(level, first.getX() + 0.5, first.getY(), first.getZ() + 0.5);
        var egg = c.brood().getEggs(level).getFirst().commitment();
        for (var p : cluster) c.queenCare().layFoundingEgg(level, p.getX() + 0.5, p.getY(), p.getZ() + 0.5);
        return new RoyalRoom(c, king, nurse, first, egg);
    }

    @GameTest(template = "arena", timeoutTicks = 1000, skyAccess = true)
    public static void trialRoyalHandoff(GameTestHelper h) {
        var room = clutch(h, true);
        var c = room.colony;
        var care = c.part(SavannaParts.KING_CARE).orElseThrow();
        var level = h.getLevel();
        // This fixture needs a free nurse. The fork's starter comb can send her to
        // feed the queen for longer than the observation window.
        var comb = BlockPos.findClosestMatch(c.getCenter(), 12, 12,
                p -> level.getBlockState(p).is(SavannaBlocks.FUNGUS_COMB.get())).orElseThrow();
        level.removeBlock(comb, false);
        h.assertTrue(c.nurseFood().available(level) == 0, "expected a free nurse without starter food");
        var outside = TermiteForkScene.route(c.getCenter(), true);
        var home = room.nurse.position();
        room.nurse.moveTo(outside.getX() + 0.5, outside.getY(), outside.getZ() + 0.5, 0, 0);
        h.onEachTick(new Runnable() {
            long held = -1, placed = -1, handoff = -1;
            public void run() {
                h.assertTrue(c.brood().countBrood(level) == 5 && c.queenCare().getEggsLaid() == 5, "clutch changed");
                if (room.king.isCarryingEgg()) {
                    held = h.getTick();
                    h.assertTrue(c.brood().countEggs(level) == 4 && c.brood().holdsEgg(room.king.getUUID()), "lost egg");
                    return;
                }
                if (held < 0) return;
                if (placed < 0) {
                    var egg = c.brood().getEggs(level).stream().filter(e -> room.egg.equals(e.commitment())).findFirst().orElseThrow();
                    h.assertTrue(egg.isPlaced() && !room.edge.equals(egg.blockPosition())
                            && c.brood().getEggs(level).stream().anyMatch(e -> e.blockPosition().distSqr(egg.blockPosition()) == 1),
                            "king did not place beside the cluster");
                    placed = level.getGameTime();
                }
                if (care.lastInspection() <= placed) {
                    h.assertTrue(!care.nurseTookOver(), "handoff while the minor was outside");
                    return;
                }
                if (room.nurse.isNoAi()) {
                    room.nurse.moveTo(home);
                    room.nurse.setNoAi(false);
                }
                if (!care.nurseTookOver()) return;
                if (handoff < 0) handoff = level.getGameTime();
                h.assertTrue(care.lastInspection() <= handoff, "king resumed after the nurse took over");
                if (level.getGameTime() - handoff >= 120) {
                    h.assertTrue(Colony.load(c.save()).part(SavannaParts.KING_CARE).orElseThrow().nurseTookOver(),
                            "handoff forgotten");
                    SavannaMod.LOGGER.info("[royal] placed={} inspected={} handoff={}", placed, care.lastInspection(), handoff);
                    h.succeed();
                }
            }
        });
    }

    @GameTest(template = "arena", timeoutTicks = 500, skyAccess = true)
    public static void trialRoyalLeavesClusterAlone(GameTestHelper h) {
        var room = clutch(h, false);
        var care = room.colony.part(SavannaParts.KING_CARE).orElseThrow();
        h.runAfterDelay(300, () -> {
            h.assertTrue(!care.gathered() && care.lastInspection() != Colony.NOT_SET
                    && room.colony.brood().countEggs(h.getLevel()) == 5, "disturbed a grouped clutch or missed inspection");
            h.succeed();
        });
    }

    @GameTest(template = "arena", timeoutTicks = 900, skyAccess = true)
    public static void trialRoyalCarryInterruptedByDeath(GameTestHelper h) {
        var room = clutch(h, true);
        var level = h.getLevel();
        var brood = room.colony.brood();
        h.onEachTick(() -> {
            if (!room.king.isCarryingEgg()) return;
            room.king.kill();
            h.assertTrue(brood.countBrood(level) == 5 && brood.countEggs(level) == 5
                    && !brood.holdsEgg(room.king.getUUID()) && !room.colony.save().contains("kingWithEgg")
                    && brood.getEggs(level).stream().filter(e -> room.egg.equals(e.commitment())
                    && !e.isPlaced() && e.getHatchAt() > level.getGameTime()).count() == 1, "lost or duplicated royal drop");
            h.succeed();
        });
    }

    @GameTest(template = "arena", timeoutTicks = 900, skyAccess = true)
    public static void trialRoyalCarryWhileAway(GameTestHelper h) {
        var room = clutch(h, true);
        var level = h.getLevel();
        var c = room.colony;
        var brood = c.brood();
        h.onEachTick(new Runnable() {
            boolean away;
            public void run() {
                if (away || !room.king.isCarryingEgg()) return;
                away = true;
                room.king.setNoAi(true);
                c.away().setOnForTests(true);
                c.away().setFarForTests(false);
                c.away().setGraceForTests(0L);
                c.away().setAwayForTests(true);
                h.runAfterDelay(80, () -> {
                    var young = brood.youngInsideForTests();
                    h.assertTrue(c.away().isAway(level) && young.size() == 1 && room.egg.equals(young.getFirst().commitment())
                            && !room.king.isCarryingEgg() && !c.save().contains("kingWithEgg")
                            && !brood.holdsEgg(room.king.getUUID()) && brood.countBrood(level) == 5, "away royal transfer");
                    c.away().setAwayForTests(false);
                    room.king.setNoAi(false);
                    h.runAfterDelay(100, () -> {
                        h.assertTrue(!room.king.isCarryingEgg() && brood.countBrood(level) == 5
                                && c.queenCare().getEggsLaid() == 5, "duplicated clutch on return");
                        h.succeed();
                    });
                });
            }
        });
    }

    @GameTest(template = "arena", timeoutTicks = 400, skyAccess = true)
    public static void trialRoyalSingleFeeding(GameTestHelper h) {
        var room = clutch(h, false);
        var level = h.getLevel();
        var c = room.colony;
        // Keep the queen's founding allowance active and intercept the next feeding window.
        c.setCount(Caste.WORKER, 1);
        var brood = c.brood();
        brood.hatchEgg(level, brood.getEggs(level).getFirst());
        var larva = brood.getLarvae(level).getFirst();
        var nurse = room.nurse.getUUID();
        larva.claimFeeder(nurse, level.getGameTime() + 400);
        h.onEachTick(() -> {
            long now = level.getGameTime();
            if (now % c.profile().founding().orElseThrow().feedIntervalTicks() >= 20) return;
            c.queenCare().raiseFoundingBatch(level, c.getQueen(level));
            h.assertTrue(larva.getFed() == 0, "founders fed a nurse's reserved larva");
            larva.takeFood();
            larva.releaseFeeder(nurse);
            c.queenCare().raiseFoundingBatch(level, c.getQueen(level));
            h.assertTrue(larva.getFed() == 1, "founders repeated the nurse's meal");
            h.succeed();
        });
    }

    @SubscribeEvent
    public static void restore(ServerStartedEvent event) throws IOException {
        if (STEP == null || STEP.equals("pickup") || !(event.getServer() instanceof GameTestServer server)) return;
        if (!server.getWorldPath(LevelResource.ROOT).toAbsolutePath().normalize().equals(Path.of("world").toAbsolutePath()))
            throw new IllegalStateException("Expected disposable shard");
        record = Files.readAllLines(Path.of("egg.txt"));
        server.getWorldData().overworldData().setGameTime(Long.parseLong(record.get(3)));
    }

    private static void save(GameTestHelper h, Transfer t) throws IOException {
        t.nurse.setNoAi(true);
        var dest = Path.of("checkpoint").toAbsolutePath();
        TermiteJourneyTests.saveCheckpoint(h.getLevel(), dest);
        Files.write(dest.resolve("egg.txt"), List.of(t.colony.getId().toString(), t.nurse.getUUID().toString(),
                t.identity.id().toString(), Long.toString(h.getLevel().getGameTime())));
        SavannaMod.LOGGER.info("[egg] {} carrier={} brood={} held={}", STEP, t.nurse.getUUID(), t.identity, t.nurse.isCarryingEgg());
        h.succeed();
    }

    /** Three disposable servers via tools/termite-egg.ps1. */
    @GameTest(template = "arena", timeoutTicks = 900, skyAccess = true)
    public static void stressTrialEggRestart(GameTestHelper h) throws IOException {
        if ("pickup".equals(STEP)) {
            if (!"king".equals(System.getenv("TERMITE_EGG_CARRIER"))) {
                save(h, pickup(h));
                return;
            }
            var room = clutch(h, true);
            h.onEachTick(() -> {
                if (!room.king.isCarryingEgg()) return;
                h.assertTrue(room.colony.brood().countBrood(h.getLevel()) == 5, "missing egg at pickup");
                try {
                    save(h, new Transfer(room.colony, room.king, room.egg));
                } catch (IOException e) {
                    h.fail(e.toString());
                }
            });
            return;
        }
        var level = h.getLevel();
        var manager = ColonyManager.get(level);
        var c = manager.getColony(UUID.fromString(record.get(0)));
        h.assertTrue(c != null && c.version() == SavannaParts.TERMITE_TRIAL && manager.unreadCount() == 0,
                "missing or unread trial colony");
        var carrier = UUID.fromString(record.get(1));
        var identity = new Brood.Commitment(UUID.fromString(record.get(2)), Brood.WorkerPath.FEMALE_FIRST);
        boolean deliver = "deliver".equals(STEP);
        boolean royal = "king".equals(System.getenv("TERMITE_EGG_CARRIER"));
        int expected = royal ? 5 : 10;
        var center = new ChunkPos(c.getCenter());
        for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++)
            level.setChunkForced(center.x + x, center.z + z, true);
        h.onEachTick(new Runnable() {
            long start = -1;

            public void run() {
                var brood = c.brood();
                if (!(level.getEntity(carrier) instanceof AbstractAntEntity nurse)
                        || brood.countEggs(level) < expected - (deliver ? 1 : 0)) return;
                if (start < 0) {
                    h.assertTrue(royal ? nurse instanceof TermiteKingEntity : nurse instanceof TermiteWorkerEntity, "wrong carrier");
                    h.assertTrue(nurse.isNoAi() && nurse.isCarryingEgg() == deliver && c.getId().equals(nurse.getColonyId()),
                            "wrong saved nurse");
                    start = level.getGameTime();
                    if (deliver) nurse.setNoAi(false);
                }
                h.assertTrue(brood.countBrood(level) == expected && (royal ? c.queenCare().getEggsLaid() == 5
                        : brood.isFull(level)), "changed nursery count");
                if (nurse.isCarryingEgg()) return;
                var eggs = brood.getEggs(level).stream().filter(e -> identity.equals(e.commitment())).toList();
                h.assertTrue(eggs.size() == 1 && eggs.getFirst().isPlaced() && !c.save().contains("carriedEggs"),
                        "missing, loose or duplicated egg");
                long left = eggs.getFirst().getHatchAt() - level.getGameTime();
                h.assertTrue(left > 0 && left <= (royal ? 1200 : 600), "incubation reset");
                if (royal) h.assertTrue(brood.getEggs(level).stream().anyMatch(e ->
                        e.blockPosition().distSqr(eggs.getFirst().blockPosition()) == 1), "king missed cluster");
                if (deliver) {
                    try {
                        save(h, new Transfer(c, nurse, identity));
                    } catch (IOException e) {
                        h.fail(e.toString());
                    }
                } else if (level.getGameTime() - start >= 100) {
                    SavannaMod.LOGGER.info("[egg] verified brood={} left={} count={}", identity, left, expected);
                    h.succeed();
                }
            }
        });
    }

    // Controlled comparison, not a demonstration of autonomous feeding. Keep one
    // larva as a body and fold its sibling while both are on their second step.
    private static final String MOLT = System.getenv("TERMITE_MOLT_CHECK");
    private static List<String> moltRecord;

    @GameTest(template = "arena", timeoutTicks = 100, skyAccess = true)
    public static void trialFoundingMoltBoundaries(GameTestHelper h) {
        var level = h.getLevel();
        var c = ColonyManager.get(level).getColony(TermiteForkScene.start(level, h.absolutePos(new BlockPos(32, 12, 32))));
        var larva = c.brood().spawnLarva(level, c.getCenter().getX(), c.getCenter().getY(), c.getCenter().getZ());
        h.assertTrue(LarvalStage.of(larva) == 0, "ordinary larva opted into founding steps");
        larva.setCommitment(new Brood.Commitment(UUID.randomUUID(), Brood.WorkerPath.UNDECIDED));
        larva.setGrowsInto(c, null);
        h.assertTrue(LarvalStage.of(larva) == 0, "a carried but undecided egg opted in");
        larva.setCommitment(new Brood.Commitment(UUID.randomUUID(), Brood.WorkerPath.FEMALE_FIRST));
        larva.setGrowsInto(c, null);
        int[] steps = {1, 1, 2, 2, 3, 3};
        h.assertTrue(larva.getMeal() == 5, "fixture requires the five-portion profile");
        for (int i = 0; i < steps.length; i++) {
            if (i != 0) larva.takeFood();
            h.assertTrue(larva.getFed() == i && LarvalStage.of(larva) == steps[i] && larva.isFull() == (i == 5),
                    "wrong larval step or meal at " + i);
        }
        var legacy = new Colony(c.getId(), c.getSpecies(), UUID.randomUUID(), c.getCenter());
        larva.setGrowsInto(legacy, null);
        h.assertTrue(LarvalStage.of(larva) == 0, "legacy brood used the trial renderer");
        c.setCount(Caste.WORKER, c.profile().colony().maxWorkers());
        larva.setGrowsInto(c, c.brood().soldierWanted(level));
        h.assertTrue(larva.getGrowsIntoNumber() != 0 && LarvalStage.of(larva) == 0, "soldier used worker steps");
        larva.setCommitment(null);
        h.succeed();
    }

    private record Middle(UUID female, UUID male, long watchedLastFed, long insideHunger) {}

    @GameTest(template = "arena", timeoutTicks = 500, skyAccess = true)
    public static void trialFoundingMoltRoundTrip(GameTestHelper h) {
        prepareMiddle(h, false);
    }

    private static void prepareMiddle(GameTestHelper h, boolean save) {
        var level = h.getLevel();
        var c = ColonyManager.get(level).getColony(TermiteForkScene.start(level, h.absolutePos(new BlockPos(32, 12, 32))));
        TestIsolation.insectsOf(level, c, TermiteWorkerEntity.class).forEach(w -> w.setNoAi(true));
        var brood = c.brood();
        var cells = c.nest().getHomeRoomCells(level);
        for (int i = 0; i < 2; i++) {
            var p = cells.get(i);
            c.queenCare().layFoundingEgg(level, p.getX() + 0.5, p.getY(), p.getZ() + 0.5);
            var egg = brood.getEggs(level).getFirst();
            var identity = egg.commitment();
            brood.hatchEgg(level, egg);
            var larva = brood.getLarvae(level).stream().filter(l -> identity.equals(l.commitment())).findFirst().orElseThrow();
            h.assertTrue(LarvalStage.of(larva) == 1 && larva.getFed() == 0, "wrong initial step");
            for (int portion = 0; portion < 2 + i; portion++) larva.takeFood();
            larva.setLastFed(level.getGameTime() - 80 - i);
            h.assertTrue(LarvalStage.of(larva) == 2 && !larva.isFull(), "middle step missing");
        }
        var watched = larvaOf(h, c, Brood.WorkerPath.FEMALE_FIRST);
        var away = larvaOf(h, c, Brood.WorkerPath.MALE_SECOND);
        c.away().setOnForTests(true);
        c.away().setGraceForTests(0L);
        c.away().setFarForTests(false);
        c.away().setAwayForTests(true);
        long start = level.getGameTime();
        long lastMeal = watched.getLastFed();
        c.away().freeze(level, away);
        h.assertTrue(AwayLife.backFromFrozen(level, away, c.getId()) && !away.isAlive(),
                "frozen larva did not yield its slot");
        Middle[] checkpoint = new Middle[1];
        if (!save) continueMiddle(h, c, () -> checkpoint[0]);
        h.runAfterDelay(60, () -> {
            var inside = brood.youngInsideForTests();
            h.assertTrue(inside.size() == 1 && watched.isAlive() && c.away().isAway(level)
                    && brood.countBrood(level) == 2, "lost or duplicated larvae while away");
            var young = inside.getFirst();
            // The colony advances hunger in 20-tick steps on its own UUID slot.
            long elapsed = level.getGameTime() - start;
            h.assertTrue(!young.isEgg() && away.commitment().equals(young.commitment()) && young.growsInto() == null
                    && young.fed() == 3 && (young.left() - 81) % 20 == 0
                    && Math.abs(young.left() - 81 - elapsed) < 20 && LarvalStage.step(young.fed(), brood.mealFor(null)) == 2,
                    "simulated identity, hunger or step changed: " + young);
            var middle = new Middle(watched.commitment().id(), young.commitment().id(), watched.getLastFed(), young.left());
            h.assertTrue(watched.getFed() == 2 && middle.watchedLastFed == lastMeal && lastMeal == start - 80,
                    "visible hunger changed: fed=" + watched.getFed() + " last=" + middle.watchedLastFed + " expected=" + lastMeal);
            if (save) {
                moltSave(h, c, middle.female, middle.male, middle.watchedLastFed, middle.insideHunger);
            } else {
                c.away().setAwayForTests(false);
                checkpoint[0] = middle;
            }
        });
    }

    private static AntLarvaEntity larvaOf(GameTestHelper h, Colony c, Brood.WorkerPath path) {
        return c.brood().getLarvae(h.getLevel()).stream()
                .filter(l -> l.commitment() != null && l.commitment().path() == path).findFirst().orElseThrow();
    }

    private static void continueMiddle(GameTestHelper h, Colony c, java.util.function.Supplier<Middle> checkpoint) {
        var level = h.getLevel();
        var brood = c.brood();
        // Register this observer once, not from inside another scheduled GameTest callback.
        h.onEachTick(new Runnable() {
            long since = -1;
            List<TermiteWorkerEntity> before, adults;
            TermiteWorkerEntity first;
            AntLarvaEntity watched, returned;

            public void run() {
                var middle = checkpoint.get();
                if (middle == null) return;
                if (since < 0) {
                    if (brood.countLarvae(level) < 2) return;
                    before = TestIsolation.insectsOf(level, c, TermiteWorkerEntity.class);
                    if (before.size() < 6) return;
                    watched = larvaOf(h, c, Brood.WorkerPath.FEMALE_FIRST);
                    returned = larvaOf(h, c, Brood.WorkerPath.MALE_SECOND);
                    if (watched.tickCount < 1 || returned.tickCount < 1) return;
                    since = h.getTick();
                    resume(middle);
                    return;
                }
                long elapsed = h.getTick() - since;
                if (elapsed == 45) {
                    h.assertTrue(watched.isAlive() && returned.isAlive() && brood.soldierWanted(level) != null
                            && LarvalStage.of(watched) == 3 && LarvalStage.of(returned) == 3, "diverted at cap");
                    c.setCount(Caste.WORKER, c.profile().colony().maxWorkers() - 1);
                } else if (elapsed == 90) {
                    adults = TestIsolation.insectsOf(level, c, TermiteWorkerEntity.class);
                    first = adults.stream().filter(w -> !before.contains(w)).findFirst().orElseThrow();
                    h.assertTrue(adults.size() == 7 && brood.countBrood(level) == 1
                            && c.getCount(Caste.WORKER) == c.profile().colony().maxWorkers()
                            && watched.isAlive() != returned.isAlive() && first.secondWorkerForm() == watched.isAlive(),
                            "one place did not produce one matching adult");
                    first.setNoAi(true);
                    c.setCount(Caste.WORKER, 7); // remove the artificial cap fixture
                } else if (elapsed == 140) {
                    var workers = TestIsolation.insectsOf(level, c, TermiteWorkerEntity.class);
                    var second = workers.stream().filter(w -> !adults.contains(w)).findFirst().orElseThrow();
                    second.setNoAi(true);
                    var minor = first.secondWorkerForm() ? second : first;
                    var major = first.secondWorkerForm() ? first : second;
                    checkAdults(h, c, minor.getUUID(), major.getUUID());
                    if ("resume".equals(MOLT)) moltSave(h, c, minor.getUUID(), major.getUUID(), 0, 0);
                    else h.succeed();
                }
            }

            private void resume(Middle middle) {
                h.assertTrue(before.size() == 6 && c.getCount(Caste.WORKER) == 6 && brood.countBrood(level) == 2
                        && brood.insideCount() == 0 && watched.commitment().id().equals(middle.female)
                        && returned.commitment().id().equals(middle.male), "wrong identity or double ownership");
                long hungry = level.getGameTime() - returned.getLastFed();
                h.assertTrue(watched.getLastFed() == middle.watchedLastFed && hungry >= middle.insideHunger
                        && hungry < middle.insideHunger + 100, "hunger not preserved at return: " + hungry);
                h.assertTrue(LarvalStage.of(watched) == 2 && watched.getFed() == 2 && watched.getMeal() == 5
                        && LarvalStage.of(returned) == 2 && returned.getFed() == 3 && returned.getMeal() == 5,
                        "lost a meal or middle step");
                SavannaMod.LOGGER.info("[molt] resumed {} step=2 fed=2/5 {} step=2 fed=3/5 hungry={}",
                        watched.commitment(), returned.commitment(), hungry);
                c.setCount(Caste.WORKER, c.profile().colony().maxWorkers());
                for (var larva : List.of(watched, returned)) {
                    while (larva.wantsFood()) larva.takeFood();
                    h.assertTrue(larva.getFed() == 5 && LarvalStage.of(larva) == 3, "last step required an extra meal");
                }
            }
        });
    }

    private static void checkAdults(GameTestHelper h, Colony c, UUID minor, UUID major) {
        var level = h.getLevel();
        var workers = TestIsolation.insectsOf(level, c, TermiteWorkerEntity.class);
        h.assertTrue(c.getCount(Caste.WORKER) == 8 && workers.size() == 8 && c.brood().countBrood(level) == 0
                && workers.stream().anyMatch(w -> w.getUUID().equals(minor) && !w.secondWorkerForm())
                && workers.stream().anyMatch(w -> w.getUUID().equals(major) && w.secondWorkerForm()),
                "lost or duplicate adult, wrong form or stale larva");
        SavannaMod.LOGGER.info("[molt] eight workers, no larvae; new minor={} major={}", minor, major);
    }

    private static void moltSave(GameTestHelper h, Colony c, UUID first, UUID second, long lastFed, long hunger) {
        var dest = Path.of("checkpoint").toAbsolutePath();
        try {
            TermiteJourneyTests.saveCheckpoint(h.getLevel(), dest);
            Files.write(dest.resolve("molt.txt"), List.of(c.getId().toString(), first.toString(), second.toString(),
                    Long.toString(h.getLevel().getGameTime()), Long.toString(lastFed), Long.toString(hunger)));
            SavannaMod.LOGGER.info("[molt] {} first={} second={} lastFed={} hunger={}", MOLT, first, second, lastFed, hunger);
            h.succeed();
        } catch (IOException e) {
            h.fail(e.toString());
        }
    }

    @SubscribeEvent
    public static void restoreMolt(ServerStartedEvent event) throws IOException {
        if (!("resume".equals(MOLT) || "verify".equals(MOLT)) || !(event.getServer() instanceof GameTestServer server)) return;
        if (!server.getWorldPath(LevelResource.ROOT).toAbsolutePath().normalize().equals(Path.of("world").toAbsolutePath()))
            throw new IllegalStateException("Expected disposable shard");
        moltRecord = Files.readAllLines(Path.of("molt.txt"));
        server.getWorldData().overworldData().setGameTime(Long.parseLong(moltRecord.get(3)));
    }

    /** Opt in via tools/termite-molt.ps1: middle, resume, then verify both adults. */
    @GameTest(template = "arena", timeoutTicks = 600, skyAccess = true)
    public static void stressTrialMoltRestart(GameTestHelper h) {
        if ("middle".equals(MOLT)) {
            prepareMiddle(h, true);
            return;
        }
        if (moltRecord == null) {
            h.fail("Use tools/termite-molt.ps1 with a fresh shard");
            return;
        }
        var level = h.getLevel();
        var manager = ColonyManager.get(level);
        var c = manager.getColony(UUID.fromString(moltRecord.get(0)));
        h.assertTrue(c != null && c.version() == SavannaParts.TERMITE_TRIAL && manager.unreadCount() == 0,
                "missing or unread trial colony");
        var center = new ChunkPos(c.getCenter());
        for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++)
            level.setChunkForced(center.x + x, center.z + z, true);
        var first = UUID.fromString(moltRecord.get(1));
        var second = UUID.fromString(moltRecord.get(2));
        if ("resume".equals(MOLT)) {
            var middle = new Middle(first, second, Long.parseLong(moltRecord.get(4)), Long.parseLong(moltRecord.get(5)));
            continueMiddle(h, c, () -> middle);
        } else {
            h.runAfterDelay(100, () -> {
                checkAdults(h, c, first, second);
                h.succeed();
            });
        }
    }
}
