package com.antcolonies.savanna.gametest;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.UUID;

import com.antcolonies.colony.Brood;
import com.antcolonies.colony.Caste;
import com.antcolonies.colony.Colony;
import com.antcolonies.colony.ColonyManager;
import com.antcolonies.colony.ColonyRole;
import com.antcolonies.colony.NurseFood;
import com.antcolonies.colony.QueenCare;
import com.antcolonies.entity.AntLarvaEntity;
import com.antcolonies.entity.goal.FeedLarvaGoal;
import com.antcolonies.gametest.TestIsolation;
import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.colony.FoodCycle;
import com.antcolonies.savanna.colony.FungusGarden;
import com.antcolonies.savanna.colony.Nutrition;
import com.antcolonies.savanna.colony.SavannaParts;
import com.antcolonies.savanna.entity.TermiteKingEntity;
import com.antcolonies.savanna.entity.TermiteSoldierEntity.Rank;
import com.antcolonies.savanna.entity.TermiteWorkerEntity;
import com.antcolonies.savanna.sandbox.TermiteForkScene;
import com.antcolonies.savanna.sandbox.TermiteFoundingScene;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GameTestServer;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.LevelResource;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Controlled transfers in a dug nest, not evidence that a founding colony can feed itself. */
@EventBusSubscriber(modid = SavannaMod.MODID)
@GameTestHolder(SavannaMod.MODID)
@PrefixGameTestTemplate(false)
public final class TermiteNutritionTests {
    private record Room(Colony colony, TermiteWorkerEntity nurse, FungusGarden garden, BlockPos bed, Nutrition meals) {}

    private static Room room(GameTestHelper h) {
        var level = h.getLevel();
        var id = TermiteForkScene.start(level, h.absolutePos(new BlockPos(32, 12, 32)));
        var c = ColonyManager.get(level).getColony(id);
        h.assertTrue(!FoodCycle.active(c), "ordinary fork unexpectedly enrolled");
        FoodCycle.enable(c); // fixture only
        c.setHungerOn(true);
        c.getQueen(level).setNoAi(true);
        c.getKing(level).setNoAi(true);
        var workers = TestIsolation.insectsOf(level, c, TermiteWorkerEntity.class);
        workers.forEach(w -> w.setNoAi(true));
        var nurse = workers.stream().filter(w -> !w.secondWorkerForm() && w.hasRole(ColonyRole.NURSE)).findFirst().orElseThrow();
        var garden = c.part(SavannaParts.FUNGUS_GARDEN).orElseThrow();
        var bed = garden.getCombs(level).getFirst();
        h.assertTrue(garden.available(level) == 3 && garden.countCombLayers(level) == 1, "starter changed");
        return new Room(c, nurse, garden, bed, FoodCycle.nutrition(c));
    }

    /** Artificial six-piece queen reserve prevents the isolated brood test from becoming a queen test. */
    private static void fillQueen(GameTestHelper h, Colony c) {
        for (int i = 0; i < c.profile().queen().meal(); i++)
            h.assertTrue(c.queenCare().feedQueen(h.getLevel(), false), "queen refused fixture portion");
        h.assertTrue(FoodCycle.nutrition(c).queenMeals() == 0, "fixture allowance counted as a transfer");
    }

    private static AntLarvaEntity young(GameTestHelper h, Room r) {
        var level = h.getLevel();
        r.colony.queenCare().layFoundingEgg(level, r.nurse.getX(), r.nurse.getY(), r.nurse.getZ());
        var brood = r.colony.brood();
        brood.hatchEgg(level, brood.getEggs(level).getFirst());
        return brood.getLarvae(level).getFirst();
    }

    @GameTest(template = "arena", timeoutTicks = 100, skyAccess = true)
    public static void trialNutritionFirstComb(GameTestHelper h) {
        var level = h.getLevel();
        var id = TermiteFoundingScene.start(level, h.absolutePos(new BlockPos(32, 12, 32)), UUID.randomUUID());
        var c = ColonyManager.get(level).getColony(id);
        c.setHungerOn(true);
        c.setCount(Caste.WORKER, 5);
        TermiteScenes.digNestAtOnce(level, c);
        var bed = c.food().pickFoodSpot(level, c.random());
        var king = (TermiteKingEntity) c.getKing(level);
        var raw = c.food().harvestedPiece();
        king.setLastFed(level.getGameTime() - c.profile().worker().mealIntervalTicks() - 1);
        h.assertTrue(!raw.isEmpty() && !c.isFounding() && !QueenCare.royalsGetHungry(c) && !king.wantsFood()
                && king.getLastFed() == level.getGameTime() && c.food().getFood() == 0, "grace ended before first layer");
        h.assertTrue(bed != null && c.food().depositCarried(level, bed, raw), "no bed");
        h.assertTrue(QueenCare.royalsGetHungry(c) && c.food().getFood() == 1 && c.nurseFood().available(level) == 0
                && !king.wantsFood() && !FoodCycle.hasAcceptedHarvestBroodMeal(c), "wrong first-comb boundary");
        SavannaMod.LOGGER.info("[nutrition] first comb t={} raw=1 layers=0->1 hungryGate=false->true tips=0 bed={}",
                h.getTick(), bed.toShortString());
        h.succeed();
    }

    @GameTest(template = "arena", timeoutTicks = 3200, skyAccess = true)
    public static void trialNutritionRoyalCompetition(GameTestHelper h) {
        var r = room(h);
        var level = h.getLevel();
        var c = r.colony;
        var king = (TermiteKingEntity) c.getKing(level);
        // One remaining portion each. The three recipients compete; which one goes first is not prescribed.
        int bread = c.profile().queen().meal() - 1;
        for (int i = 0; i < bread; i++) c.queenCare().feedQueen(level, false);
        c.queenCare().setQueenLastFed(level.getGameTime() - 500);
        long previous = level.getGameTime() - c.profile().worker().mealIntervalTicks() - 1;
        king.setLastFed(previous);
        var larva = young(h, r);
        int fed = larva.getMeal() - 1;
        larva.setFed(fed);
        h.assertTrue(king.wantsFood() && c.queenCare().needsFeeding(level) && larva.wantsFood(), "not all hungry");
        r.nurse.setNoAi(false);
        h.onEachTick(new Runnable() {
            boolean sawCrop, queen, servedKing, brood;

            public void run() {
                int tips = r.garden.available(level);
                // If the young one eats first, it may already be a second available nurse.
                long transit = TestIsolation.insectsOf(level, c, TermiteWorkerEntity.class).stream()
                        .filter(TermiteWorkerEntity::isFoodInCrop).count();
                int eaten = r.meals.queenMeals() + r.meals.kingMeals() + r.meals.broodMeals();
                h.assertTrue(tips + transit + eaten == 3 && !r.meals.harvestedMeal(),
                        "starter imbalance or false harvest: tips=" + tips + " crops=" + transit + " eaten=" + eaten);
                sawCrop |= transit > 0;
                if (!queen && r.meals.queenMeals() == 1) {
                    h.assertTrue(sawCrop && c.queenCare().getQueenBread() == bread + 1
                            && c.queenCare().getQueenLastFed() >= level.getGameTime() - 1, "no actual queen transfer");
                    queen = true;
                    SavannaMod.LOGGER.info("[nutrition] queen t={} bread={}->{} lastFed={} tips={}",
                            h.getTick(), bread, bread + 1, c.queenCare().getQueenLastFed(), tips);
                }
                if (!servedKing && r.meals.kingMeals() == 1) {
                    h.assertTrue(!king.wantsFood() && king.getLastFed() > previous, "no actual king transfer");
                    servedKing = true;
                    SavannaMod.LOGGER.info("[nutrition] king t={} lastFed={}->{} tips={}", h.getTick(), previous, king.getLastFed(), tips);
                }
                if (!brood && r.meals.broodMeals() == 1) {
                    h.assertTrue(larva.getFed() == fed + 1, "brood transfer missing");
                    brood = true;
                    SavannaMod.LOGGER.info("[nutrition] starter brood t={} id={} fed={}->{} tips={} harvest=false",
                            h.getTick(), larva.commitment().id(), fed, fed + 1, tips);
                }
                if (queen && servedKing && brood) h.succeed();
            }
        });
    }

    /** Replace the entire starter, use a marked cut fixture and exercise the real conversion, not a fake meal. */
    private static void freshTip(GameTestHelper h, Room r) {
        var level = h.getLevel();
        var c = r.colony;
        level.removeBlock(r.bed, false);
        c.food().used(1);
        h.assertTrue(r.garden.available(level) == 0 && c.food().getFood() == 0, "starter remains");
        c.random().setSeed(20261215L);
        h.assertTrue(c.food().depositCarried(level, r.bed, c.food().harvestedPiece()), "fresh layer refused");
        int steps = 0;
        while (steps < 10000 && r.garden.available(level) == 0 && c.food().getFood() > 0) {
            r.garden.grow(level);
            steps++;
        }
        h.assertTrue(r.garden.available(level) == 1 && r.garden.harvestTips() == 1, "no marked growth after " + steps);
        SavannaMod.LOGGER.info("[nutrition] seed=20261215 one marked input, garden seconds={} at bed={}", steps, r.bed.toShortString());
    }

    @GameTest(template = "arena", timeoutTicks = 2400, skyAccess = true)
    public static void trialNutritionHarvestToCommitment(GameTestHelper h) {
        var r = room(h);
        var level = h.getLevel();
        var c = r.colony;
        fillQueen(h, c);
        freshTip(h, r);
        var larva = young(h, r);
        var original = larva.commitment();
        h.assertTrue(r.garden.putBack(level, r.bed, false), "no space for comparison reserve");
        r.nurse.setNoAi(false);
        h.onEachTick(new Runnable() {
            long pickup = -1;
            public void run() {
                if (r.nurse.isFoodInCrop() && pickup < 0) {
                    pickup = h.getTick();
                    h.assertTrue(NurseFood.harvested(r.nurse.getCarriedSeed()) && r.garden.available(level) == 1
                            && !r.meals.harvestedMeal() && larva.getFed() == 0 && c.brood().soldierWanted(level) == null,
                            "premature or unmarked handoff");
                }
                if (r.meals.broodMeals() == 0) return;
                h.assertTrue(pickup >= 0 && h.getTick() > pickup && larva.getFed() == 1 && r.meals.harvestedBroodMeals() == 1
                        && original.id().equals(r.meals.firstBrood()) && !r.nurse.isFoodInCrop()
                        && Rank.MINOR.caste().equals(c.brood().soldierWanted(level)), "verified serving not credited");
                var reload = FoodCycle.nutrition(Colony.load(c.save()));
                h.assertTrue(reload.harvestedBroodMeals() == 1 && original.id().equals(reload.firstBrood()), "lost receipt");
                // Ordinals two and three after this fixture's single founding egg. The queen has six fixture credits.
                for (var expected : List.of(Brood.WorkerPath.MALE_SECOND, Brood.WorkerPath.FEMALE_MINOR_SOLDIER)) {
                    c.queenCare().layStreamEgg(level, larva.getX(), larva.getY(), larva.getZ(), 1);
                    var egg = c.brood().getEggs(level).getFirst();
                    var id = egg.commitment().id();
                    c.brood().hatchEgg(level, egg);
                    h.assertTrue(c.brood().getLarvae(level).stream().anyMatch(y -> y.commitment().id().equals(id)
                            && y.commitment().path() == expected), "wrong next commitment " + expected);
                    SavannaMod.LOGGER.info("[nutrition] next id={} committed={}", id, expected);
                }
                h.assertTrue(c.brood().soldierWanted(level) == null && original.equals(larva.commitment()), "double assignment");
                SavannaMod.LOGGER.info("[nutrition] pickup={} received={} id={} fed=0->1 tips=1 (unmarked) verified=1",
                        pickup, h.getTick(), original.id());
                h.succeed();
            }
        });
    }

    @GameTest(template = "arena", timeoutTicks = 2000, skyAccess = true)
    public static void trialNutritionInterruptedReturn(GameTestHelper h) {
        interrupted(h, Interruption.DEATH);
    }

    @GameTest(template = "arena", timeoutTicks = 2000, skyAccess = true)
    public static void trialNutritionBlockedReturn(GameTestHelper h) {
        interrupted(h, Interruption.BLOCKED);
    }

    @GameTest(template = "arena", timeoutTicks = 2000, skyAccess = true)
    public static void trialNutritionStaleServing(GameTestHelper h) {
        interrupted(h, Interruption.OTHER_HELPER);
    }

    @GameTest(template = "arena", timeoutTicks = 2000, skyAccess = true)
    public static void trialNutritionReassignedClaim(GameTestHelper h) {
        interrupted(h, Interruption.REASSIGNED);
    }

    private enum Interruption { DEATH, BLOCKED, OTHER_HELPER, REASSIGNED }

    private static void interrupted(GameTestHelper h, Interruption cause) {
        var r = room(h);
        var level = h.getLevel();
        fillQueen(h, r.colony);
        freshTip(h, r);
        var larva = young(h, r);
        r.nurse.setNoAi(false);
        h.onEachTick(new Runnable() {
            long pickup = -1;
            public void run() {
                h.assertTrue(!r.meals.harvestedMeal() && r.meals.broodMeals() == 0, "credited a failed transfer");
                if (r.nurse.isFoodInCrop() && pickup < 0) {
                    pickup = h.getTick();
                    h.assertTrue(r.garden.available(level) == 0, "withdrawal duplicated");
                    switch (cause) {
                        case DEATH -> larva.kill();
                        case REASSIGNED -> {
                            larva.releaseFeeder(r.nurse.getUUID());
                            larva.claimFeeder(UUID.randomUUID(), level.getGameTime() + 2100);
                        }
                        case BLOCKED -> {
                            var home = r.colony.getCenter();
                            for (boolean left : List.of(true, false)) {
                                level.setBlock(TermiteForkScene.route(home, left), Blocks.RED_CONCRETE.defaultBlockState(), 3);
                            }
                            var far = TermiteForkScene.route(home, true).south(4);
                            larva.moveTo(far.getX() + 0.5, far.getY(), far.getZ() + 0.5, 0, 0);
                        }
                        case OTHER_HELPER -> {
                            // Isolate a late helper's race. One additional unmarked fixture portion has just won.
                            h.assertTrue(r.garden.putBack(level, r.bed, false), "no room for helper portion");
                            var other = r.garden.takeFoodAt(level, r.bed, false);
                            h.assertTrue(!other.isEmpty() && !NurseFood.harvested(other), "wrong helper portion");
                            larva.takeFood();
                        }
                    }
                }
                if (pickup < 0 || r.nurse.isFoodInCrop()) return;
                if (cause == Interruption.REASSIGNED)
                    h.assertTrue(larva.hasFeeder(level.getGameTime()), "overwrote a different nurse's claim");
                h.assertTrue(larva.getFed() == (cause == Interruption.OTHER_HELPER ? 1 : 0)
                        && r.garden.available(level) == 1 && r.garden.harvestTips() == 1, "failed to restore one tip");
                SavannaMod.LOGGER.info("[nutrition] {} pickup={} return={} tips=1->0->1", cause, pickup, h.getTick());
                h.succeed();
            }
        });
    }

    @GameTest(template = "arena", timeoutTicks = 1600, skyAccess = true)
    public static void trialNutritionCountedReturnAndMeal(GameTestHelper h) {
        counted(h, false, true);
    }

    @GameTest(template = "arena", timeoutTicks = 1600, skyAccess = true)
    public static void trialNutritionCountedVerifiedTip(GameTestHelper h) {
        counted(h, true, true);
    }

    @GameTest(template = "arena", timeoutTicks = 1600, skyAccess = true)
    public static void trialNutritionWatchedHiddenNurse(GameTestHelper h) {
        counted(h, true, false);
    }

    private static void counted(GameTestHelper h, boolean verified, boolean away) {
        var r = room(h);
        var c = r.colony;
        var level = h.getLevel();
        fillQueen(h, c);
        c.population().setOnForTests(false);
        if (verified) {
            freshTip(h, r);
            r.garden.setAgeingSpeedForTests(0);
        } else {
            r.nurse.swallowToPassOn(r.garden.takeFoodAt(level, r.bed, false));
            r.garden.grow(level); // update the last seen balance before the worker folds
            c.away().foldInNow(level, r.nurse);
            h.assertTrue(c.ledger().nurseFood() == 1 && r.garden.available(level) == 2 && r.meals.broodMeals() == 0,
                    "folding crop was not exactly one return");
        }
        // A single number is a builder. Fold the other five too so the normal split assigns a nurse.
        for (var w : TestIsolation.insectsOf(level, c, TermiteWorkerEntity.class)) {
            if (!w.isRemoved()) c.away().foldInNow(level, w);
        }
        h.assertTrue(c.population().inside(Caste.WORKER) == 6, "expected six folded workers");
        var identity = new Brood.Commitment(UUID.randomUUID(), Brood.WorkerPath.MALE_SECOND);
        c.brood().addInsideForTests(new Brood.Young(false, 100, 0, null, identity));
        c.away().setOnForTests(true);
        if (!away) {
            // No invisible pop-in of a larva: every possible emergence spot is watched.
            c.population().setViewersForTests(java.util.stream.Stream.of(c.nest().getGardenCells(level),
                    c.nest().getNurseryCells(level), c.nest().getHomeRoomCells(level))
                    .flatMap(java.util.Collection::stream).map(net.minecraft.world.phys.Vec3::atCenterOf).toList());
            c.away().setNearForTests(true);
        }
        c.away().setAwayForTests(away);
        c.away().setGraceForTests(0L);
        c.away().setFarForTests(false);
        h.onEachTick(() -> {
            if (r.meals.broodMeals() == 0) return;
            var inside = c.brood().youngInsideForTests().getFirst();
            h.assertTrue(c.away().isAway(level) == away && inside.fed() == 1 && identity.equals(inside.commitment())
                    && r.garden.counted(level) == (verified ? 0 : 2) && r.meals.harvestedMeal() == verified
                    && (!verified || identity.id().equals(r.meals.firstBrood())), "wrong away meal or provenance");
            SavannaMod.LOGGER.info("[nutrition] counted away={} t={} id={} fed=0->1 tips={}->{} verified={}",
                    away, h.getTick(), identity.id(), verified ? 1 : 3, r.garden.counted(level), verified);
            h.succeed();
        });
    }

    private static final String STEP = System.getenv("TERMITE_MEAL_CHECK");
    private static List<String> record;

    @SubscribeEvent
    public static void restore(ServerStartedEvent event) throws IOException {
        if (!("reload".equals(STEP) || "finish".equals(STEP)) || !(event.getServer() instanceof GameTestServer server)) return;
        if (!server.getWorldPath(LevelResource.ROOT).toAbsolutePath().normalize().equals(Path.of("world").toAbsolutePath()))
            throw new IllegalStateException("Expected disposable shard");
        record = Files.readAllLines(Path.of("meal.txt"));
        server.getWorldData().overworldData().setGameTime(Long.parseLong(record.get(2)));
    }

    private static void checkpoint(GameTestHelper h, Colony c, TermiteWorkerEntity nurse) {
        nurse.setNoAi(true);
        var dest = Path.of("checkpoint").toAbsolutePath();
        try {
            TermiteJourneyTests.saveCheckpoint(h.getLevel(), dest);
            Files.write(dest.resolve("meal.txt"), List.of(c.getId().toString(), nurse.getUUID().toString(),
                    Long.toString(h.getLevel().getGameTime())));
            SavannaMod.LOGGER.info("[meal] {} t={} carrier={} crop={} bread={} tips=0", STEP, h.getTick(),
                    nurse.getUUID(), nurse.isFoodInCrop(), c.queenCare().getQueenBread());
            h.succeed();
        } catch (IOException failure) {
            h.fail(failure.toString());
        }
    }

    /** A real nurse leaves the comb. Its interrupted crop must survive the first restart and not the second. */
    @GameTest(template = "arena", timeoutTicks = 2400, skyAccess = true)
    public static void stressTrialNutritionRestart(GameTestHelper h) {
        var level = h.getLevel();
        if ("pickup".equals(STEP)) {
            var r = room(h);
            freshTip(h, r);
            var larva = young(h, r);
            // Reserve the queen's six service slots in this process only. Interrupted crops resume with
            // FeedQueenGoal after reload, irrespective of the intended recipient of the old transient claim.
            for (int i = 0; i < r.colony.profile().queen().meal(); i++)
                h.assertTrue(r.colony.queenCare().claimFeeding(level, UUID.randomUUID()), "royal slot unavailable");
            r.nurse.setNoAi(false);
            h.onEachTick(() -> {
                if (!r.nurse.isFoodInCrop()) return;
                h.assertTrue(NurseFood.harvested(r.nurse.getCarriedSeed()) && r.garden.available(level) == 0
                        && r.meals.queenMeals() == 0, "pickup did not move a single marked portion");
                h.assertTrue(r.nurse.runsGoal(FeedLarvaGoal.class) && larva.hasFeeder(level.getGameTime())
                        && larva.getFed() == 0, "not a brood-directed withdrawal");
                SavannaMod.LOGGER.info("[meal] original recipient={} fed=0", larva.commitment().id());
                checkpoint(h, r.colony, r.nurse);
            });
            return;
        }
        h.assertTrue(record != null, "use tools/termite-meal.ps1");
        var manager = ColonyManager.get(level);
        var c = manager.getColony(UUID.fromString(record.getFirst()));
        var carrier = UUID.fromString(record.get(1));
        h.assertTrue(FoodCycle.active(c) && manager.unreadCount() == 0, "missing or unread nutrition trial");
        var home = new ChunkPos(c.getCenter());
        for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) level.setChunkForced(home.x + x, home.z + z, true);
        var meals = FoodCycle.nutrition(c);
        boolean resume = "reload".equals(STEP);
        h.onEachTick(new Runnable() {
            long loaded = -1;
            public void run() {
                if (!(level.getEntity(carrier) instanceof TermiteWorkerEntity nurse) || c.getQueen(level) == null) return;
                var young = c.brood().getLarvae(level);
                if (young.isEmpty()) return;
                h.assertTrue(young.size() == 1 && young.getFirst().getFed() == 0, "interrupted brood meal counted twice");
                h.assertTrue(c.nurseFood().available(level) == 0 && !meals.harvestedMeal() && meals.broodMeals() == 0,
                        "tip restored or adult credited to brood");
                if (loaded < 0) {
                    loaded = h.getTick();
                    h.assertTrue(nurse.isNoAi() && c.getId().equals(nurse.getColonyId()) && nurse.isFoodInCrop() == resume
                            && NurseFood.harvested(nurse.getCarriedSeed()) == resume && meals.queenMeals() == (resume ? 0 : 1),
                            "wrong carrier state on fresh process");
                    if (resume) nurse.setNoAi(false);
                }
                if (nurse.isFoodInCrop()) return;
                h.assertTrue(c.queenCare().getQueenBread() == 1 && meals.queenMeals() == 1, "missing or repeated queen delivery");
                if (resume) checkpoint(h, c, nurse);
                else if (h.getTick() - loaded >= 100) {
                    SavannaMod.LOGGER.info("[meal] finish t={} carrier={} crop=false tips=0 queen=1 brood=0", h.getTick(), carrier);
                    h.succeed();
                }
            }
        });
    }
}
