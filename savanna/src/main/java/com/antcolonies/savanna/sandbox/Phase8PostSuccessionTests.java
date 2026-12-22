package com.antcolonies.savanna.sandbox;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

import com.antcolonies.colony.Caste;
import com.antcolonies.colony.LineageBrood;
import com.antcolonies.colony.RoyalLineage;
import com.antcolonies.entity.AntLarvaEntity;
import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.colony.FoodCycle;
import com.antcolonies.savanna.colony.SavannaParts;
import com.antcolonies.savanna.entity.TermiteWorkerEntity;
import com.antcolonies.gametest.TestIsolation;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(SavannaMod.MODID)
@PrefixGameTestTemplate(false)
public final class Phase8PostSuccessionTests {
    /** Prepared starting household, supplies, and losses; no injected feed credit, egg, larva or molt. */
    @GameTest(template = "arena", batch = "p8_paid_successor", skyAccess = true, timeoutTicks = 11000)
    public static void phase8SuccessorLaysPaidEggAndRaisesItsWorker(GameTestHelper h) {
        var level = h.getLevel();
        var session = TermiteSandboxSession.get(level);
        var scene = session.startLineage(level, h.absolutePos(new BlockPos(32, 30, 24)), TermiteSandboxSession.Kind.LINEAGE);
        var colony = session.lineageColony(level, false);
        h.assertTrue(colony != null, "No registered prepared household");
        var initial = colony.royalLineage().orElseThrow();
        var home = colony.nest().getHomeChamber(level).center();
        h.assertTrue(colony.brood().countBrood(level) == 0, "prepared household started with other brood");
        int oldEggs = colony.queenCare().getEggsLaid();
        var nutrition = FoodCycle.nutrition(colony);
        var garden = colony.part(SavannaParts.FUNGUS_GARDEN).orElseThrow();
        var beds = colony.nest().getFoodStoreCells(level).stream()
                .filter(p -> level.getBlockState(p).isAir()).limit(11).toList();
        h.assertTrue(beds.size() >= 5, "too few safe prepared comb beds");
        for (var bed : beds) for (int i = 0; i < 3; i++) {
            h.assertTrue(colony.food().depositCarried(level, bed, colony.food().harvestedPiece()), "could not prepare additional physical stock");
        }
        garden.setAgeingSpeedForTests(100000);
        garden.grow(level);
        garden.setAgeingSpeedForTests(0);
        for (int n = 0; n < 10000 && garden.harvestTips() < 3 * beds.size(); n++) garden.grow(level);
        h.assertTrue(garden.harvestTips() >= 3 * beds.size(), "marked tips failed to grow on prepared stock");
        garden.setAgeingSpeedForTests(1);
        Set<UUID> oldWorkers = new HashSet<>();
        TestIsolation.insectsOf(level, colony, TermiteWorkerEntity.class).forEach(w -> oldWorkers.add(w.getUUID()));
        // Keep this watched lane physical; do not add/adult-credit anybody to a numeric workforce.
        colony.away().setOnForTests(false);
        colony.population().setOnForTests(false);

        session.prepareRetainedPair(level, false);
        session.challengeRoyalLoss(level, false, RoyalLineage.Role.QUEEN);
        session.challengeRoyalLoss(level, false, RoyalLineage.Role.KING);
        SavannaMod.LOGGER.info("[p8-successor-cohort] prepared colony={} oldQueen={} oldKing={} beds={} markedTips={} physicalWorkers={}",
                colony.getId(), initial.queen(), initial.king(), beds.size(), garden.harvestTips(), oldWorkers.size());

        h.onEachTick(new Runnable() {
            long promotionAt = -1;
            UUID member;
            Vec3 lastLarvaPos;
            UUID larvaUuid;
            long lastLarvaTick;
            int previousBread;
            int target;
            int portions;
            UUID adult;
            long adultAt;
            int preQueenMeals;

            @Override public void run() {
                var now = level.getGameTime();
                h.assertTrue(session.lineageColony(level, false) == colony && colony.getId().equals(scene.colonyId())
                        && home.equals(colony.nest().getHomeChamber(level).center()), "original colony/chamber changed");
                var pair = colony.royalLineage().orElseThrow();
                if (h.getTick() % 500 == 0) {
                    SavannaMod.LOGGER.info("[p8-successor-cohort] progress t={} gen={} atHome={} queenMeals={} bread={} eggs={} tips={} brood={} workers={} selected={} serving={}",
                            now, pair.generation(), colony.queenCare().isQueenHome(level), nutrition.queenMeals(),
                            colony.queenCare().getQueenBread(), colony.queenCare().getEggsLaid(), garden.available(level),
                            colony.brood().countBrood(level), colony.getCount(Caste.WORKER), member, portions);
                }
                if (pair.generation() == initial.generation()) return;
                h.assertTrue(pair.hasLivingPair() && pair.generation() == initial.generation() + 1
                        && colony.hasSuccessorRoyals() && pair.attempt().status() == RoyalLineage.Status.RESTORED,
                        "not the real installed successor pair");
                if (promotionAt < 0) {
                    promotionAt = now;
                    preQueenMeals = nutrition.queenMeals();
                    h.assertTrue(colony.queenCare().getQueenBread() == 0 && colony.queenCare().getEggsLaid() == oldEggs,
                            "successor inherited food or got a founding egg");
                    SavannaMod.LOGGER.info("[p8-successor-cohort] promotion tick={} colony={} queen={} king={}",
                            now, colony.getId(), pair.queen(), pair.king());
                }
                if (member == null && colony.queenCare().getEggsLaid() > oldEggs) {
                    var eggs = colony.brood().getEggs(level);
                    h.assertTrue(eggs.size() == 1 && colony.queenCare().getEggsLaid() == oldEggs + 1,
                            "first actual egg was not isolated from other brood");
                    var egg = eggs.getFirst();
                    var laying = colony.profile().laying().orElseThrow();
                    int bread = colony.queenCare().getQueenBread();
                    h.assertTrue(egg.commitment() != null && LineageBrood.isOpen(egg.commitment().path())
                            && nutrition.queenMeals() >= preQueenMeals + laying.foodPerEgg()
                            && previousBread - bread == laying.foodPerEgg(),
                            "no protected paid egg or exact royal bread debit");
                    member = egg.commitment().id();
                    SavannaMod.LOGGER.info("[p8-successor-cohort] paid egg tick={} member={} egg={} mother={} mealReceipts={} bread={}->{}",
                            now, member, egg.getUUID(), pair.queen(), nutrition.queenMeals() - preQueenMeals, previousBread, bread);
                }
                previousBread = colony.queenCare().getQueenBread();
                if (member == null) return;

                var larvae = colony.brood().getLarvae(level);
                AntLarvaEntity larva = larvae.stream()
                        .filter(l -> l.commitment() != null && member.equals(l.commitment().id())).findFirst().orElse(null);
                if (larva != null) {
                    if (larvaUuid == null) {
                        larvaUuid = larva.getUUID();
                        SavannaMod.LOGGER.info("[p8-successor-cohort] viable hatch tick={} member={} larva={}", now, member, larvaUuid);
                    }
                    h.assertTrue(larvaUuid.equals(larva.getUUID()), "tracked physical larva was replaced unexpectedly");
                    if (larva.getFed() > portions) {
                        h.assertTrue(larva.getFed() == portions + 1, "skipped observed larval portion");
                        portions = larva.getFed();
                        SavannaMod.LOGGER.info("[p8-successor-cohort] portion tick={} member={} portion={} receipts={}",
                                now, member, portions, nutrition.broodMeals());
                    }
                    target = larva.getMeal();
                    lastLarvaPos = larva.position();
                    lastLarvaTick = now;
                    return;
                }
                if (lastLarvaPos == null) return;
                if (adult == null) {
                    // The ordinary worker record does not persist the larval member UUID. Attribute only a
                    // unique same-tick emergence at its precise last position with no other mature brood there.
                    h.assertTrue(now - lastLarvaTick <= 1 && portions >= target && target > 0
                            && larvae.stream().noneMatch(l -> l.getFed() >= l.getMeal() && l.distanceToSqr(lastLarvaPos) < 1),
                            "tracked larva disappeared without a unique paid molt");
                    var candidates = TestIsolation.insectsOf(level, colony, TermiteWorkerEntity.class).stream()
                            .filter(w -> !oldWorkers.contains(w.getUUID()) && w.getGrownUpAt() >= lastLarvaTick
                                    && w.getGrownUpAt() <= now && w.distanceToSqr(lastLarvaPos) < .16).toList();
                    h.assertTrue(candidates.size() == 1, "no unique new worker physically emerged at the tracked larva");
                    adult = candidates.getFirst().getUUID();
                    adultAt = now;
                    SavannaMod.LOGGER.info("[p8-successor-cohort] physical molt tick={} member={} larva={} worker={} portions={}/{} at={}",
                            now, member, larvaUuid, adult, portions, target, lastLarvaPos);
                }
                h.assertTrue(level.getEntity(adult) instanceof TermiteWorkerEntity w && w.isAlive()
                        && colony.getId().equals(w.getColonyId()), "observed successor-born worker did not remain alive and owned");
                if (now - adultAt >= 100) {
                    SavannaMod.LOGGER.info("[p8-successor-cohort] survived tick={} colony={} member={} adult={} since={}",
                            now, colony.getId(), member, adult, now - adultAt);
                    h.succeed();
                }
            }
        });
    }
}
