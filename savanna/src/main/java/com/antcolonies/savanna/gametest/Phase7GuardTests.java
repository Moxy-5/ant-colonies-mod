package com.antcolonies.savanna.gametest;

import static com.antcolonies.gametest.TestScenes.MIDDLE;
import static com.antcolonies.gametest.TestScenes.SURFACE;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import com.antcolonies.block.FacedWall;
import com.antcolonies.block.SeedPileBlock;
import com.antcolonies.colony.Colony;
import com.antcolonies.colony.FoodWays;
import com.antcolonies.colony.NestPlan;
import com.antcolonies.entity.AntLarvaEntity;
import com.antcolonies.gametest.TestClock;
import com.antcolonies.gametest.TestIsolation;
import com.antcolonies.nav.LevelCellMap;
import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.block.FungusCombBlock;
import com.antcolonies.savanna.colony.FeedingSpots;
import com.antcolonies.savanna.colony.SavannaParts;
import com.antcolonies.savanna.colony.Soldiers;
import com.antcolonies.savanna.entity.TermiteSoldierEntity;
import com.antcolonies.savanna.entity.TermiteSoldierEntity.Rank;
import com.antcolonies.savanna.entity.TermiteWorkerEntity;
import com.antcolonies.savanna.registry.SavannaBlocks;
import com.antcolonies.savanna.registry.SavannaEntities;
import com.antcolonies.savanna.species.SavannaNumbers;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Prepared quiet controls. The adults and the larva receive meals via the real worker goals. */
@GameTestHolder(SavannaMod.MODID)
@PrefixGameTestTemplate(false)
public final class Phase7GuardTests {
    @GameTest(template = "arena", timeoutTicks = 6000, skyAccess = true, batch = "phase7_guard_controls")
    public static void phase7QuietNightGuardAndNurseryMeals(GameTestHelper h) {
        quiet(h, false);
    }

    @GameTest(template = "arena", timeoutTicks = 6000, skyAccess = true, batch = "phase7_guard_controls")
    public static void phase7CoveredDayGuardAndNurseryMeals(GameTestHelper h) {
        quiet(h, true);
    }

    private static void quiet(GameTestHelper h, boolean coveredDay) {
        ServerLevel level = h.getLevel();
        level.getServer().tickRateManager().setTickRate(2000.0F);
        TestClock.still(h, coveredDay ? 9.0 : 0.0);
        var workers = TermiteScenes.spots(5, i -> new BlockPos(MIDDLE - 2 + i, SURFACE, MIDDLE - 2));
        var guards = new ArrayList<TermiteSoldierEntity>();
        Colony[] home = {null};
        AntLarvaEntity[] young = {null};
        BlockPos[] nurseryDoor = {null};
        long[] hungryAt = {-1};
        var yardPosts = new HashSet<BlockPos>();
        var nurseryTraffic = new HashSet<UUID>();
        var beats = new HashSet<Rank>();
        TermiteScenes.colony(h, workers, colony -> {
            h.assertTrue(colony != null && !colony.isFounding(), "no ordinary termite colony");
            home[0] = colony;
            colony.random().setSeed(20261215L);
            colony.setHungerOn(true);
            TestIsolation.insectsOf(h, TermiteWorkerEntity.class)
                    .forEach(worker -> worker.setGrownUpAt(level.getGameTime()));
            TermiteScenes.digNestAtOnce(level, colony);
            var garden = colony.nest().getGardens(level).getFirst();
            h.assertTrue(garden.room().size() >= 4, "test garden too small");
            for (int i = 1; i <= 3; i++) {
                level.setBlockAndUpdate(garden.room().get(garden.room().size() - i),
                        SavannaBlocks.FUNGUS_COMB.get().defaultBlockState().setValue(SeedPileBlock.LAYERS, 2)
                                .setValue(FungusCombBlock.NODULES, FungusCombBlock.MAX_NODULES));
            }
            // A block state alone is not a ledger deposit. Establish the normal hunger clock
            // with one initialized store entry, without crediting any meal.
            var bed = colony.nest().getFoodStoreCells(level).stream()
                    .filter(pos -> level.getBlockState(pos).isAir()).findFirst().orElseThrow();
            h.assertTrue(colony.food().depositCarried(level, bed, colony.food().harvestedPiece())
                    && colony.workerFood().hungerRuns(), "normal guard hunger clock did not start");
            var royal = colony.nest().getHomeChamber(level);
            nurseryDoor[0] = royal.wayIn().isEmpty() ? royal.room().getFirst() : royal.wayIn().getLast();
            // Controlled demand: set the starting ages, never inject a meal.
            BlockPos at = royal.room().stream().filter(pos -> !pos.equals(nurseryDoor[0]))
                    .min(java.util.Comparator.comparingDouble(pos -> pos.distSqr(nurseryDoor[0]))).orElseThrow();
            var egg = colony.brood().spawnEgg(level, at.getX() + 0.5, at.getY(), at.getZ() + 0.5);
            h.assertTrue(colony.brood().hatchEgg(level, egg), "prepared nymph did not hatch");
            young[0] = colony.brood().getLarvae(level).stream().filter(larva -> larva.blockPosition().equals(at))
                    .findFirst().orElseThrow();
            if (coveredDay) prepareCoveredFeeding(h, colony);
            guards.add(TermiteSoldierTests.put(level, SavannaEntities.TERMITE_MAJOR_SOLDIER.get(), royal.room().getFirst()));
            guards.add(TermiteSoldierTests.put(level, SavannaEntities.TERMITE_MINOR_SOLDIER.get(), royal.room().get(1)));
            // This real mound tunnel type accepts a worker, but neither soldier rank.
            var channel = SavannaBlocks.TERMITE_TUNNEL.get();
            h.assertTrue(TestIsolation.insectsOf(h, TermiteWorkerEntity.class).stream().anyMatch(channel::fits)
                    && guards.stream().noneMatch(channel::fits), "guard/worker channel access widened");
            h.assertTrue(colony.isForagingTime(level) != coveredDay, "wrong day/night control");
        });
        h.runAfterDelay(40, () -> {
            h.assertTrue(home[0] != null && guards.size() == 2, "fixture incomplete");
            hungryAt[0] = level.getGameTime();
            var numbers = home[0].profile().section(SavannaNumbers.SOLDIERS).orElseThrow();
            for (var guard : guards) {
                h.assertTrue(home[0].getId().equals(guard.getColonyId()), "guard did not join fixture colony");
                guard.setLastFed(hungryAt[0] - numbers.mealIntervalTicks() - 1);
                h.assertTrue(guard.wantsFood(), "guard not hungry: " + guard.getRank());
            }
        });
        h.onEachTick(() -> {
            if (hungryAt[0] < 0) return;
            var colony = home[0];
            var alarm = colony.part(SavannaParts.ALARM).orElseThrow();
            var soldiers = colony.part(SavannaParts.SOLDIERS).orElseThrow();
            h.assertTrue(alarm.isCalm(level), "quiet control unexpectedly under alarm");
            h.assertTrue(colony.workerFood().hungerRuns(), "clock cannot fake a guard meal");
            Set<BlockPos> posts = new HashSet<>();
            for (var guard : guards) {
                var post = soldiers.beatOf(level, guard);
                if (post == null || TermiteSoldierTests.offItsBeat(guard, post) != null) continue;
                h.assertTrue(posts.add(post.cell()), "two rank assignments share a quiet post: " + post);
                LevelCellMap map = new LevelCellMap(level, guard);
                h.assertTrue(map.channelSides(guard.blockPosition()) == 0 && !alarm.holdsPlace(guard.getUUID()),
                        "quiet guard in worker-only channel or using alarm shelter exception");
                yardPosts.add(post.cell());
                if (!coveredDay || guard.getRank() == Rank.MAJOR || post.kind() == Soldiers.Kind.FEEDING) {
                    beats.add(guard.getRank());
                }
            }
            if (posts.stream().anyMatch(post -> post.distManhattan(nurseryDoor[0]) <= 2)) {
                for (var w : TestIsolation.insectsOf(h, TermiteWorkerEntity.class)) {
                    if (w.isCarryingBread() && w.blockPosition().distManhattan(nurseryDoor[0]) <= 3) {
                        nurseryTraffic.add(w.getUUID());
                    }
                }
            }
            if (h.getTick() % 500 == 0) {
                SavannaMod.LOGGER.info("[p7-quiet-guards] day={} t={} guards={} nursery={} door={} loadedNurses={}",
                        coveredDay, h.getTick(), guards.stream().map(guard -> guard.getRank() + "@"
                                + guard.blockPosition().toShortString() + ":" + guard.getLastFed()).toList(),
                        young[0].getFed(), nurseryDoor[0], nurseryTraffic);
            }
            if (beats.size() == 2 && yardPosts.size() >= 2 && young[0].getLastFed() >= hungryAt[0] && young[0].getFed() > 0
                    && !nurseryTraffic.isEmpty() && guards.stream().allMatch(guard -> guard.getLastFed() >= hungryAt[0] && !guard.wantsFood())) {
                SavannaMod.LOGGER.info("[p7-quiet-guards] day={} seed={} t={} ranks={} distinctPosts={} broodId={} broodFed={} crossingNurses={} guardIds={} guardMealTimes={}",
                        coveredDay, level.getSeed(), h.getTick(), beats, yardPosts, young[0].getUUID(), young[0].getLastFed(),
                        nurseryTraffic, guards.stream().map(TermiteSoldierEntity::getUUID).toList(),
                        guards.stream().map(TermiteSoldierEntity::getLastFed).toList());
                h.succeed();
            }
        });
    }

    private static void prepareCoveredFeeding(GameTestHelper h, Colony colony) {
        ServerLevel level = h.getLevel();
        NestPlan.ForagingTunnel tunnel = colony.nest().getForagingTunnels(level).getFirst();
        List<BlockPos> cells = tunnel.tunnel();
        int at = cells.size() - 2;
        h.assertTrue(at >= 4, "not enough tunnel for a covered feeding-way");
        List<BlockPos> gallery = List.of(cells.get(at - 3), cells.get(at - 2), cells.get(at - 1), cells.get(at));
        var mud = ((FacedWall) SavannaBlocks.MUD_CRUST.get())
                .withFace(SavannaBlocks.MUD_CRUST.get().defaultBlockState(), Direction.DOWN);
        for (int i = 0; i < gallery.size(); i++) {
            level.setBlockAndUpdate(gallery.get(i).above(), i == 1 || i == 2 ? mud : SavannaBlocks.DEAD_WOOD.get().defaultBlockState());
        }
        BlockPos food = gallery.getLast().above();
        colony.foodMap().knowForTests(food);
        colony.nest().foodWays().addNewTunnelForTests(new FoodWays.NewTunnel(tunnel, food, gallery));
        h.assertTrue(FeedingSpots.byDayPlaces(level, colony).size() == 1, "not a covered-day feeding-way");
    }
}
