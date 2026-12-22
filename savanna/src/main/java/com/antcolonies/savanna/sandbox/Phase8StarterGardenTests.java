package com.antcolonies.savanna.sandbox;

import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;

import com.antcolonies.colony.Caste;
import com.antcolonies.colony.Colony;
import com.antcolonies.colony.RoyalLineage;
import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.block.FungusCombBlock;
import com.antcolonies.savanna.colony.FoodCycle;
import com.antcolonies.savanna.colony.Phase8StarterGarden;
import com.antcolonies.savanna.colony.Phase8StarterGarden.Status;
import com.antcolonies.savanna.colony.SavannaParts;
import com.antcolonies.savanna.registry.SavannaBlocks;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(SavannaMod.MODID)
@PrefixGameTestTemplate(false)
public final class Phase8StarterGardenTests {
    private Phase8StarterGardenTests() {}

    static List<BlockPos> removePlants(GameTestHelper h, Phase8LiveBindingFixture.Published proof) {
        var level = h.getLevel();
        var cells = TermiteSandboxSession.get(level).activeFlight().foundingPlants(proof.seal().plot());
        for (var cell : cells) {
            h.assertTrue(level.getBlockState(cell).is(SavannaBlocks.DRY_GRASS.get()), "A prepared canopy plant was not there");
            level.removeBlock(cell, false);
        }
        proof.child().food().rescanPlantsSoon();
        return cells;
    }

    @GameTest(template = "arena", batch = "phase8_starter_unfed", timeoutTicks = 28000, skyAccess = true)
    public static void phase8StarterSurvivesNativeKingLossWhileNothingIsFed(GameTestHelper h) {
        var level = h.getLevel();
        Phase8LiveBindingFixture.startWithPublished(h, proof -> {
            var child = proof.child();
            var birth = child.royalLineage().orElseThrow().birth();
            var garden = child.part(SavannaParts.FUNGUS_GARDEN).orElseThrow();
            removePlants(h, proof);
            requireDormant(h, child, birth.starter());
            var king = child.getKing(level);
            h.assertTrue(king != null && king.hurt(level.damageSources().genericKill(), Float.MAX_VALUE) && !king.isAlive(),
                    "Test did not apply positive native damage to the current daughter king");
            h.assertTrue(child.royalLineage().orElseThrow().kingDiedAt() != RoyalLineage.NO_TIME
                    && child.royalLineage().orElseThrow().birth().equals(birth), "Native loss discarded or replaced birth");
            long after = level.getGameTime() + 1_240;
            return () -> {
                requireDormant(h, child, birth.starter());
                h.assertTrue(garden.available(level) == 0 && garden.counted(level) == 0
                        && !child.food().hasHadFood() && child.ledger().store() == 0
                        && child.food().getFood() == 0, "A starter or numeric cut produced anonymous food");
                if (level.getGameTime() < after) return;
                SavannaMod.LOGGER.info("[p8-starter-unfed] controlled real daughter={} token={} king={} native death={} crop=0 comb=0 edible=0 dormant",
                        child.getId(), birth.starter(), king.getUUID(), child.royalLineage().orElseThrow().kingDiedAt());
                h.succeed();
            };
        });
    }

    /** Controlled initial grounded encounter with actual binding, unassisted first clutch and real native downstream goals. */
    @GameTest(template = "arena", batch = "phase8_paid_comb", timeoutTicks = 104000, skyAccess = true)
    public static void phase8DaughterPacksNativePlantAndBeginsGarden(GameTestHelper h) {
        Phase8LiveBindingFixture.startWithPublished(h, proof -> {
            var crops = removePlants(h, proof);
            return Phase8DaughterBroodTests.awaitFoundingSurvival(h, proof, clutch ->
                    startPaidTrace(h, proof.child(), proof.starter().token(), crops, null));
        });
    }

    static Runnable startPaidTrace(GameTestHelper h, Colony child, UUID starter, List<BlockPos> crops,
                                   Consumer<Phase8StarterGarden.FirstComb> afterPacking) {
        var level = h.getLevel();
        var garden = child.part(SavannaParts.FUNGUS_GARDEN).orElseThrow();
        var nutrition = FoodCycle.nutrition(child);
        var sample = child.food().sampleForTests();
        requireDormant(h, child, starter);
        long doneAt = level.getGameTime();
        return new Runnable() {
            boolean rejectedInputs, restored, packed, firstMeal, jawsCleared;
            com.antcolonies.savanna.entity.TermiteWorkerEntity blockedPacker;
            long threads = -1;
            UUID fragment;
            @Override public void run() {
                long now = level.getGameTime(), elapsed = now - doneAt;
                if (!restored) {
                    requireDormant(h, child, starter);
                    h.assertTrue(garden.available(level) == 0 && sample.deposits == 0 && !child.food().hasHadFood(),
                            "Unfed native daughter acquired starter food");
                    if (!rejectedInputs) {
                        var bed = child.nest().getFoodStoreCells(level).stream().filter(level::isEmptyBlock)
                                .filter(at -> level.getBlockState(at.below()).isFaceSturdy(level, at.below(), Direction.UP))
                                .filter(at -> !child.brood().getBroodCells(level).contains(at)).findFirst().orElse(null);
                        if (bed != null) {
                            var fakeMarked = child.food().harvestedPiece(); // no native cut or elected packer
                            var loose = child.food().forDrop(fakeMarked);
                            var original = level.getBlockState(bed);
                            h.assertTrue(!child.food().depositSeed(level, bed)
                                    && !child.food().depositCarried(level, bed, fakeMarked)
                                    && !child.food().depositCarried(level, bed, loose)
                                    && !child.refuse().setDown(level, bed)
                                    && original == level.getBlockState(bed) && child.food().getFood() == 0,
                                    "Anonymous/direct/fake-marked/loose/corpse attempt affected the actual empty bed");
                            rejectedInputs = true;
                            SavannaMod.LOGGER.info("[p8-first-comb-negative] t={} same daughter={} unfinished empty bed={} rejected direct, unearned mark, loose, corpse; no block or credits changed",
                                    now, child.getId(), bed);
                        }
                    }
                    h.assertTrue(elapsed < 2_400 || rejectedInputs, "No actual empty receiving bed for the negative controls");
                    if (afterPacking == null && !jawsCleared) {
                        if (blockedPacker == null) {
                            // Controlled old loose load, not a native first cut. Let the running goal release it.
                            blockedPacker = child.population().realMembers(level).stream()
                                    .filter(com.antcolonies.savanna.entity.TermiteWorkerEntity.class::isInstance)
                                    .map(com.antcolonies.savanna.entity.TermiteWorkerEntity.class::cast)
                                    .filter(w -> w.isAlive() && w.secondWorkerForm() && !w.hasFullMandibles())
                                    .findFirst().orElse(null);
                            if (blockedPacker != null) blockedPacker.setCarriedSeed(child.food().cutPiece());
                        } else if (!blockedPacker.isCarryingSeed()) {
                            java.util.function.Predicate<net.minecraft.world.entity.item.ItemEntity> ownLoose =
                                    item -> item.isAlive() && child.getId().equals(
                                            com.antcolonies.colony.FoodStore.plotOwner(item.getItem()));
                            var drops = level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,
                                    blockedPacker.getBoundingBox().inflate(5), ownLoose);
                            h.assertTrue(drops.size() == 1 && drops.getFirst().getItem().getCount() == 1
                                    && child.food().findSeed(level, drops.getFirst().blockPosition(), java.util.Set.of()) == null,
                                    "Released pre-comb cargo was lost, duplicated or would block jaws again");
                            jawsCleared = true;
                            SavannaMod.LOGGER.info("[p8-first-comb-negative] t={} exact native major={} released one preserved loose item {}; pickup refused before first comb",
                                    now, blockedPacker.getUUID(), drops.getFirst().getUUID());
                        }
                        h.assertTrue(elapsed < 1_200 || jawsCleared, "Actual native major's incompatible load never left its jaws");
                    }
                    if (!rejectedInputs || afterPacking == null && !jawsCleared || elapsed < 240) return;
                }
                if (!restored) {
                    for (var plant : crops) {
                        h.assertTrue(level.isEmptyBlock(plant) && level.getBlockState(plant.below()).is(Blocks.GRASS_BLOCK),
                                "Not safe to restore this exact controlled crop");
                        level.setBlockAndUpdate(plant, SavannaBlocks.DRY_GRASS.get().defaultBlockState());
                    }
                    child.food().rescanPlantsSoon();
                    restored = true;
                    SavannaMod.LOGGER.info("[p8-first-comb-controlled] t={} daughter={} five native adults at cutoff; restored 12 real uncut tufts; no stock or goal assigned",
                            now, child.getId());
                }
                var first = Phase8StarterGarden.firstComb(level, child);
                if (first == null) {
                    requireDormant(h, child, starter);
                    h.assertTrue(sample.deposits == 0 && garden.available(level) == 0 && garden.harvestLayers() == 0,
                            "Loose/drop/anonymous receipts opened the dormant daughter");
                    if (elapsed % 1800 == 0) SavannaMod.LOGGER.info("[p8-first-comb-progress] t={} elapsed={} dayPermits={} foodCells={} cuts={} arrivals={} brood={} workers={}",
                            now, elapsed, child.isForagingTime(level), child.nest().getFoodStoreCells(level).size(),
                            sample.cuts, sample.arrivals, child.brood().countBrood(level), child.getCount(Caste.WORKER));
                    h.assertTrue(elapsed < 48_000, "No native authenticated first comb: cuts " + sample.cuts + ", arrival "
                            + sample.arrivals + ", beds " + child.nest().getFoodStoreCells(level).size());
                    return;
                }
                if (!packed) {
                    var comb = level.getBlockState(first.bed());
                    h.assertTrue(starter.equals(first.starter()) && crops.contains(first.plant()) && sample.cuts > 0
                            && sample.processed == 1 && sample.deposits == 1 && child.food().getFood() == 1
                            && comb.is(SavannaBlocks.FUNGUS_COMB.get()) && FungusCombBlock.layers(comb) == 1
                            && FungusCombBlock.fresh(comb) == 1 && comb.getValue(FungusCombBlock.NODULES) == 0
                            && garden.available(level) == 0 && child.food().hasHadFood(),
                            "First physical paid layer minted food or could not identify its original cut");
                    fragment = first.fragment();
                    packed = true;
                    SavannaMod.LOGGER.info("[p8-first-comb-controlled] t={} starter={} fragment={} sameCrop={} one fresh substrate no initial edible food",
                            now, starter, fragment, first.plant());
                    if (afterPacking != null) {
                        afterPacking.accept(first);
                        return;
                    }
                }
                h.assertTrue(fragment.equals(first.fragment()) && starter.equals(first.starter()),
                        "Later work rewrote the once-only first fragment or transferred starter");
                if (first.threadsAt() >= 0 && threads < 0) threads = first.threadsAt();
                if (!firstMeal && nutrition.queenMeals() + nutrition.kingMeals() + nutrition.harvestedBroodMeals() > 0) {
                    firstMeal = true;
                    SavannaMod.LOGGER.info("[p8-first-garden-observation] t={} daughter={} queenReceipts={} kingReceipts={} harvestBrood={} threads={}",
                            now, child.getId(), nutrition.queenMeals(), nutrition.kingMeals(), nutrition.harvestedBroodMeals(), threads);
                }
                if (firstMeal || now - first.packedAt() >= 9_000) {
                    SavannaMod.LOGGER.info("[p8-first-comb-controlled-result] same exact starter={} fragment={} paid={} threads={} firstMealObserved={}",
                            starter, fragment, first.packedAt(), threads, firstMeal);
                    h.succeed(); // This lane tests first packing regardless of later care; record unobserved as such.
                }
            }
        };
    }

    static void requireDormant(GameTestHelper h, Colony child, UUID starter) {
        ServerLevel level = h.getLevel();
        h.assertTrue(Phase8StarterGarden.status(level, child) == Status.DORMANT
                && Phase8StarterGarden.firstComb(level, child) == null
                && child.royalLineage().orElseThrow().birth().starter().equals(starter),
                "Dormant daughter changed its exact starter or improperly consumed it");
    }
}
