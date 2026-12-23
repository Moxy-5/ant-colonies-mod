package com.antcolonies.savanna.gametest;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import com.antcolonies.colony.Brood;
import com.antcolonies.colony.Caste;
import com.antcolonies.colony.Colony;
import com.antcolonies.colony.ColonyManager;
import com.antcolonies.colony.ColonyRole;
import com.antcolonies.colony.FoodStore;
import com.antcolonies.entity.AntEggEntity;
import com.antcolonies.gametest.TestClock;
import com.antcolonies.gametest.TestIsolation;
import com.antcolonies.gametest.TestScenes;
import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.SavannaSpecies;
import com.antcolonies.savanna.colony.SavannaParts;
import com.antcolonies.savanna.entity.TermiteWorkerEntity;
import com.antcolonies.savanna.registry.SavannaBlocks;
import com.antcolonies.savanna.registry.SavannaEntities;
import com.antcolonies.savanna.registry.SavannaItems;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;

/** Paired forced cohorts, not an emergence test. No worker is given a task or a piece of the harvest. */
final class FoundingComparison {
    enum Case { GROUP, RECOVERY, BEFORE, CARRYING, LOOSE }

    static void run(GameTestHelper h, String order, Case variant) {
        var comparison = new FoundingComparison(h, order, variant);
        comparison.emerge();
        h.onEachTick(comparison::observe);
    }

    private final GameTestHelper h;
    private final ServerLevel level;
    private final String order;
    private final Case variant;
    private final Colony c;
    private final BlockPos plant;
    private final FoodStore.ForageSample sample;
    private final List<AntEggEntity> eggs = new ArrayList<>();
    private final List<TermiteWorkerEntity> adults = new ArrayList<>();
    private final int laid;
    private long open = -1, nurse = -1, contact = -1, claim = -1, cut = -1, loss = -1, deposit = -1;
    private UUID firstClaimant, activeClaim, cutter;
    private final List<TermiteWorkerEntity> returning = new ArrayList<>();
    private int cuts, dropped, maxReturns, totalLayers, bodyLayers;
    private TermiteWorkerEntity bodyCarrier;

    private FoundingComparison(GameTestHelper h, String order, Case variant) {
        this.h = h;
        this.level = h.getLevel();
        this.order = order;
        this.variant = variant;
        TestClock.still(h, 0);
        TestScenes.deepGround(h);
        TermiteTests.trialQueen(h);
        // Simulate an already-laid batch. Assign paths ONCE at creation, never rewrite an existing animal.
        var tag = TestScenes.colony(h, SavannaSpecies.MACROTERMES).save();
        boolean recovery = variant == Case.RECOVERY || variant == Case.BEFORE || variant == Case.CARRYING;
        laid = recovery ? 7 : 5;
        tag.putInt("eggsLaid", laid);
        tag.putBoolean("secondBatch", recovery);
        c = Colony.load(tag);
        ColonyManager.get(level).replaceForTests(c);
        c.setRainForTests(false);
        c.population().setOnForTests(false);
        c.foodMap().enableTrialPlot(6);
        var origin = c.getCenter();
        var hub = origin.below(3);
        for (var rib : List.of(hub.south(), hub.east(), hub.west()))
            level.setBlock(rib, Blocks.STONE.defaultBlockState(), 3);
        TermiteScenes.digNestAtOnce(level, c);
        var room = c.nest().getFinishedRoomCenter(level);
        var queen = c.getQueen(level);
        queen.moveTo(room.getX() + 0.5, room.getY(), room.getZ() + 0.5, 0, 0);
        var king = SavannaEntities.TERMITE_KING.get().create(level);
        king.becomeKingOf(level, c);
        king.moveTo(room.getX() + 1.5, room.getY(), room.getZ() + 0.5, 0, 0);
        h.assertTrue(level.addFreshEntity(king), "missing king");
        level.setBlock(origin, SavannaBlocks.TERMITE_MOUND.get().defaultBlockState(), 3);
        h.assertTrue(!c.nest().isEntranceOpen(level) && c.food().wantsSeeds(level), "expected sealed shaft and receiving bed");
        // Contiguous row of unhatched eggs: no isolated edge egg for the king to move.
        var cells = List.of(room.south().west(), room.west(), room.north().west(), room.north(), room.north().east());
        for (int i = 0; i < order.length(); i++) {
            var p = cells.get(i);
            var egg = c.brood().spawnEgg(level, p.getX() + 0.5, p.getY(), p.getZ() + 0.5);
            egg.setCommitment(new Brood.Commitment(UUID.randomUUID(),
                    order.charAt(i) == 'M' ? Brood.WorkerPath.MALE_SECOND : Brood.WorkerPath.FEMALE_FIRST));
            egg.setPlaced(true);
            eggs.add(egg);
        }
        plant = origin.south(5);
        if (variant == Case.LOOSE) {
            var piece = new ItemEntity(level, plant.getX() + 0.5, plant.getY(), plant.getZ() + 0.5,
                    new ItemStack(SavannaItems.FORAGE.get()));
            h.assertTrue(level.addFreshEntity(piece), "missing loose control");
        } else {
            level.setBlock(plant, SavannaBlocks.DRY_GRASS.get().defaultBlockState(), 3);
            c.food().rescanPlantsSoon();
            h.assertTrue(c.food().plants(level).contains(plant) && c.food().piecesOf(level.getBlockState(plant)) == 4,
                    "expected one four-piece tuft");
        }
        c.foodMap().setTestArea(new AABB(plant).inflate(2));
        var garden = c.part(SavannaParts.FUNGUS_GARDEN).orElseThrow();
        garden.setAgeingSpeedForTests(0);
        h.assertTrue(garden.countCombLayers(level) == 0 && garden.available(level) == 0 && c.queenCare().getQueenBread() == 0,
                "starting reserves differ");
        sample = c.food().sampleForTests();
    }

    private void emerge() {
        int index = adults.size();
        var egg = eggs.get(index);
        h.assertTrue(egg.isAlive() && c.brood().hatchEgg(level, egg), "lost scheduled egg");
        var larva = c.brood().getLarvae(level).getFirst();
        larva.setFed(c.profile().brood().larvaMeal()); // fixture: bypass waits, not a measured meal
        h.assertTrue(c.brood().hatchLarva(level, larva), "fixture failed to emerge");
        var worker = TestIsolation.insectsOf(level, c, TermiteWorkerEntity.class).stream()
                .filter(w -> !adults.contains(w)).findFirst().orElseThrow();
        h.assertTrue(worker.secondWorkerForm() == (order.charAt(index) == 'M'), "wrong emergence form");
        adults.add(worker);
    }

    private int loose() {
        return level.getEntitiesOfClass(ItemEntity.class, new AABB(c.getCenter()).inflate(12),
                e -> e.isAlive() && e.getItem().is(SavannaItems.FORAGE.get())).stream()
                .mapToInt(e -> e.getItem().getCount()).sum();
    }

    private void observe() {
        long t = h.getTick();
        if (adults.size() < eggs.size() && t == 400 + (adults.size() - 1) * 40L) emerge();
        if (open < 0 && c.nest().isEntranceOpen(level)) open = t;
        if (contact < 0 && c.part(SavannaParts.KING_CARE).orElseThrow().nurseTookOver()) {
            h.assertTrue(adults.stream().anyMatch(w -> !w.secondWorkerForm()), "major ended royal care");
            contact = t;
        }
        for (var worker : adults) {
            if (!worker.isAlive()) continue;
            if (nurse < 0 && !worker.secondWorkerForm() && c.assignedRole(worker.getUUID()).orElse(null) == ColonyRole.NURSE)
                nurse = t;
            if (plant.equals(c.food().claimedPlant(level, worker.getUUID()))) {
                h.assertTrue(worker.secondWorkerForm(), "minor claimed intact tuft");
                if (claim < 0) {
                    claim = t;
                    firstClaimant = worker.getUUID();
                }
                activeClaim = worker.getUUID();
                if (variant == Case.BEFORE && loss < 0) {
                    h.assertTrue(sample.cuts == 0 && !worker.isCarryingSeed(), "expected pre-cut claim");
                    worker.kill();
                    loss = t;
                }
            }
        }
        if (sample.cuts != cuts) {
            var worker = adults.stream().filter(w -> w.getUUID().equals(activeClaim)).findFirst().orElseThrow();
            h.assertTrue(sample.cuts == cuts + 1 && worker.secondWorkerForm() && worker.isCarryingSeed()
                    && worker.isAlive(), "cut did not transfer to the claiming major");
            if (cut < 0) {
                cut = t;
                cutter = activeClaim;
            }
            cuts = sample.cuts;
            if (cuts < 4) returning.add(worker); // the final cut exhausts the plant and retires the report
            activeClaim = null;
            if (variant == Case.CARRYING && loss < 0) {
                h.assertTrue(!c.nest().isInside(level, worker.blockPosition()), "loss must precede return");
                worker.kill();
                loss = t;
                dropped = loose();
                h.assertTrue(dropped == 1, "expected exactly one loose piece on death");
            }
        }
        // Refuse.setDown uses the same deposit counter as StoreFoodGoal. A surviving minor can
        // recycle the dead major *without* retrieving its loose load. Count this independently,
        // and only on the live carrier's transition from holding a body to depositing it.
        if (loss >= 0) {
            if (bodyCarrier != null && !bodyCarrier.isCarryingCorpse() && sample.deposits > totalLayers) {
                h.assertTrue(bodyCarrier.isAlive() && c.nest().isInside(level, bodyCarrier.blockPosition())
                        && sample.deposits == totalLayers + 1 && bodyLayers == 0, "invalid body credit");
                bodyLayers++;
            }
            bodyCarrier = adults.stream().filter(w -> w.isAlive() && w.isCarryingCorpse()).findFirst().orElse(null);
        }
        totalLayers = sample.deposits;
        int forageDeposits = totalLayers - bodyLayers;
        if (deposit < 0 && forageDeposits > 0) deposit = t;
        int held = adults.stream().filter(w -> w.isAlive() && w.isCarryingSeed())
                .mapToInt(w -> w.getCarriedSeed().getCount()).sum();
        int ground = loose();
        int returns = c.foodMap().successfulReturns(plant);
        if (returns > maxReturns) {
            var arrived = returning.stream().filter(w -> w.isAlive() && w.secondWorkerForm() && w.isCarryingSeed()
                    && c.nest().isInside(level, w.blockPosition())).findFirst();
            h.assertTrue(returns == maxReturns + 1 && returns <= cuts && arrived.isPresent(), "false patch return");
            returning.remove(arrived.orElseThrow());
            maxReturns = returns;
        }
        h.assertTrue(cuts + (variant == Case.LOOSE ? 1 : 0) == ground + held + forageDeposits,
                "forage conservation: cuts=" + cuts + " loose=" + ground + " held=" + held + " deposits=" + forageDeposits + " bodyLayers=" + bodyLayers);
        if (variant != Case.LOOSE) {
            boolean intact = c.food().isFoodPlant(level.getBlockState(plant));
            h.assertTrue(cuts <= 4 && (cuts == 4 ? !intact : intact && c.food().getPiecesCut(plant) == cuts),
                    "plant and clipping record differ");
        }
        if (loss >= 0 || variant == Case.LOOSE)
            h.assertTrue(returns == 0 && cuts == (variant == Case.CARRYING ? 1 : 0), "false confirmation or post-loss cut");
        h.assertTrue(c.getCount(Caste.WORKER) == adults.size() - (loss >= 0 ? 1 : 0)
                && c.queenCare().getEggsLaid() == laid, "unexpected adult or replacement egg");
        if (t < 3000) return;
        var garden = c.part(SavannaParts.FUNGUS_GARDEN).orElseThrow();
        h.assertTrue(garden.countCombLayers(level) == sample.deposits && garden.available(level) == 0
                && c.queenCare().getQueenBread() == 0 && c.brood().countBrood(level) == 0, "unexplained garden or brood change");
        h.assertTrue(adults.size() == eggs.size(), "incomplete cohort");
        SavannaMod.LOGGER.info("[mix] {} {} open={} minorNurse={} contact={} claim={} claimant={} cut={} cutter={} loss={} dropped={} deposit={} cuts={} returns={} held={} loose={} deposits={} bodyLayers={} eggs={} newAdult=0",
                variant, order, open, nurse, contact, claim, firstClaimant, cut, cutter, loss, dropped, deposit, cuts, maxReturns, held, ground, forageDeposits, bodyLayers, laid);
        if (variant == Case.BEFORE || variant == Case.CARRYING) h.assertTrue(loss >= 0, "loss was never exercised");
        h.succeed();
    }
}
