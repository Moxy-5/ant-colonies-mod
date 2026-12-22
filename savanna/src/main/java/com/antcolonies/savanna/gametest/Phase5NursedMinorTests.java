package com.antcolonies.savanna.gametest;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import com.antcolonies.colony.Brood;
import com.antcolonies.colony.Caste;
import com.antcolonies.colony.ColonyManager;
import com.antcolonies.colony.ColonyRole;
import com.antcolonies.gametest.TestIsolation;
import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.colony.FoodCycle;
import com.antcolonies.savanna.colony.LarvalStage;
import com.antcolonies.savanna.colony.SavannaParts;
import com.antcolonies.savanna.entity.TermiteSoldierEntity.Rank;
import com.antcolonies.savanna.entity.TermiteWorkerEntity;
import com.antcolonies.savanna.sandbox.TermiteForkScene;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(SavannaMod.MODID)
@PrefixGameTestTemplate(false)
public class Phase5NursedMinorTests {
    /** Controlled supply, normal feeding, laying, incubation, molts and adult emergence.
     * This is NOT the empty-reserve survival test. No direct feeding or direct hatching. */
    @GameTest(template = "arena", timeoutTicks = 16000, skyAccess = true)
    public static void phase5RecruitNursedMinor(GameTestHelper h) {
        var level = h.getLevel();
        var id = TermiteForkScene.start(level, h.absolutePos(new BlockPos(32, 12, 32)));
        var c = ColonyManager.get(level).getColony(id);
        FoodCycle.enable(c);
        c.setHungerOn(true);
        c.getQueen(level).setNoAi(true);
        c.getKing(level).setNoAi(true);
        var workers = TestIsolation.insectsOf(level, c, TermiteWorkerEntity.class);
        var nurse = workers.stream().filter(w -> !w.secondWorkerForm() && w.hasRole(ColonyRole.NURSE)).findFirst().orElseThrow();
        workers.forEach(w -> w.setNoAi(w != nurse));
        var garden = c.part(SavannaParts.FUNGUS_GARDEN).orElseThrow();
        var soldiers = c.part(SavannaParts.SOLDIERS).orElseThrow();
        var care = FoodCycle.nutrition(c);
        var brood = c.brood();
        level.removeBlock(garden.getCombs(level).getFirst(), false);
        c.food().used(1);
        h.assertTrue(c.food().getFood() == 0 && garden.available(level) == 0 && c.queenCare().getQueenBread() == 0,
                "starter remains");
        var beds = c.nest().getFoodStoreCells(level).stream().filter(p -> level.getBlockState(p).isAir()).limit(11).toList();
        h.assertTrue(beds.size() == 11, "not enough beds: " + beds.size());
        for (var bed : beds) for (int i = 0; i < 3; i++)
            h.assertTrue(c.food().depositCarried(level, bed, c.food().harvestedPiece()), "input refused");
        c.random().setSeed(20261215L);
        garden.setAgeingSpeedForTests(100000);
        garden.grow(level); // ripen all fresh layers
        garden.setAgeingSpeedForTests(0); // no age-only loss or crumble in this controlled supply
        int steps = 0;
        while (garden.available(level) < 33 && steps < 10000) {
            garden.grow(level);
            steps++;
        }
        h.assertTrue(garden.harvestTips() == 33 && garden.available(level) == 33, "not enough marked tips");
        SavannaMod.LOGGER.info("[p5-care] world={} fixtureSeed=20261215 layers=33 tips=33 steps={} startingNurse={}",
                level.getSeed(), steps, nurse.getUUID());

        h.onEachTick(new Runnable() {
            final Map<UUID, Integer> portions = new HashMap<>();
            final Set<UUID> laying = new HashSet<>(), carriers = new HashSet<>();
            UUID minor;
            int molts;
            long finalMeal = -1;
            public void run() {
                if (h.getTick() % 1000 == 0) SavannaMod.LOGGER.info(
                        "[p5-care] t={} eggs={} workers={} queen={} king={} brood={} tips={} carriers={}",
                        h.getTick(), c.queenCare().getEggsLaid(), c.getCount(Caste.WORKER), care.queenMeals(),
                        care.kingMeals(), care.broodMeals(), garden.available(level), carriers);
                for (var egg : brood.getEggs(level)) if (egg.commitment() != null && laying.add(egg.commitment().id()))
                    SavannaMod.LOGGER.info("[p5-care] t={} laid={}", h.getTick(), egg.commitment());
                int transit = 0;
                for (var w : TestIsolation.insectsOf(level, c, TermiteWorkerEntity.class)) {
                    if (w.isFoodInCrop()) {
                        carriers.add(w.getUUID());
                        transit++;
                    }
                }
                h.assertTrue(garden.available(level) + transit + care.queenMeals() + care.kingMeals()
                        + care.broodMeals() == 33, "unreconciled portion at " + h.getTick());
                for (var young : brood.getLarvae(level)) {
                    var key = young.commitment();
                    var previous = portions.put(key.id(), young.getFed());
                    if (previous == null || previous != young.getFed()) {
                        h.assertTrue(previous == null ? young.getFed() == 0 : young.getFed() == previous + 1,
                                "skipped a transfer for " + key);
                        SavannaMod.LOGGER.info("[p5-care] t={} {} fed={} stage={} harvested={} tips={}", h.getTick(),
                                key, young.getFed(), LarvalStage.of(young), care.harvestedBroodMeals(), garden.available(level));
                    }
                    if (key.path() != Brood.WorkerPath.FEMALE_MINOR_SOLDIER) continue;
                    if (minor == null) minor = key.id();
                    h.assertTrue(minor.equals(key.id()) && young.getMeal() == 6 && soldiers.count(Rank.MINOR) == 0
                            && soldiers.nymphsToBe(level, Rank.MINOR) == 1, "duplicate or premature guard");
                    molts |= 1 << LarvalStage.of(young);
                    if (young.isFull()) finalMeal = young.getLastFed();
                }
                if (soldiers.count(Rank.MINOR) == 0) return;
                var guards = soldiers.getSoldiers(level);
                h.assertTrue(minor != null && laying.contains(minor) && portions.get(minor) == 6 && molts == 62
                        && finalMeal >= 0 && guards.size() == 1 && guards.getFirst().getRank() == Rank.MINOR
                        && guards.getFirst().getGrownUpAt() - finalMeal >= Brood.HARDEN_TICKS
                        && soldiers.count(Rank.MAJOR) == 0 && soldiers.nymphsToBe(level, Rank.MINOR) == 0
                        && care.broodMeals() == care.harvestedBroodMeals() && c.getCount(Caste.WORKER) >= 7,
                        "incomplete care or early guard");
                SavannaMod.LOGGER.info("[p5-care] t={} minor={} adult={} last={} grown={} brood={} queen={} king={} tips={} carriers={}",
                        h.getTick(), minor, guards.getFirst().getUUID(), finalMeal, guards.getFirst().getGrownUpAt(),
                        care.broodMeals(), care.queenMeals(), care.kingMeals(), garden.available(level), carriers);
                h.succeed();
            }
        });
    }
}
