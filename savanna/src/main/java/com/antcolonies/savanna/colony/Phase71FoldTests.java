package com.antcolonies.savanna.colony;

import com.antcolonies.colony.Caste;
import com.antcolonies.gametest.TestClock;
import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.entity.MatabeleEntity;
import com.antcolonies.savanna.entity.MatabeleLoads;
import com.antcolonies.savanna.entity.TermiteWorkerEntity;
import com.antcolonies.savanna.sandbox.TermiteSandboxSession;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Phase 7 audit R4 regression. Stages one regroup assignment and paralysed body;
 * production capture, carrier fold, numerical march and home-credit paths run unchanged.
 * Not an autonomous raid, natural player unload, save/reload test or source replacement.
 */
@GameTestHolder(SavannaMod.MODID)
@PrefixGameTestTemplate(false)
public final class Phase71FoldTests {
    @GameTest(template = "arena", batch = "p71_accounting", timeoutTicks = 400, skyAccess = true)
    public static void phase71FeedingOwnerAndLossLimits(GameTestHelper h) {
        var level = h.getLevel();
        var session = TermiteSandboxSession.get(level);
        var origin = h.absolutePos(new BlockPos(32, 14, 18));
        session.build(level, origin, TermiteSandboxSession.Kind.DEFENSE);
        var home = session.colony(level);
        var at = origin.offset(9, 0, 2);
        var manager = com.antcolonies.colony.ColonyManager.get(level);
        var neighbour = manager.createColony(home.getSpecies(), UUID.randomUUID(), at.east(2));
        neighbour.population().addNewMembers(Caste.WORKER, 0, 20);
        try {
            h.assertTrue(Raid.feedingSite(level, at, 24, 6, true, null).owner() == home,
                    "a closer nonfeeding colony displaced the runway owner");
            h.assertTrue(Raid.feedingSite(level, at, 24, 6, false, null).owner() == null,
                    "unverified overlapping away colonies must not be charged");
        } finally {
            manager.removeColony(neighbour.getId());
        }
        var pop = home.population();
        String minor = com.antcolonies.savanna.entity.TermiteSoldierEntity.Rank.MINOR.caste();
        String major = com.antcolonies.savanna.entity.TermiteSoldierEntity.Rank.MAJOR.caste();
        pop.addNewMembers(minor, 0, 1);
        pop.addNewMembers(major, 0, 9);
        h.assertTrue(pop.inside(minor) == 1 && pop.inside(major) == 9 && pop.standsFor() == 1, "wrong soldier fixture");
        h.assertTrue(Raid.takeSoldiers(level, home, 2) == 2 && pop.inside(minor) == 0 && pop.inside(major) == 8,
                "catch must debit across ranks");
        h.assertTrue(Raid.takeSoldiers(level, home, 10) == 8 && pop.inside(major) == 0, "overcredited soldiers");
        pop.setOnForTests(true);
        pop.addNewMembers(Caste.WORKER, 0, 20);
        int bodies = pop.realMembers(level).size();
        pop.setStress(bodies);
        h.assertTrue(Raid.feedersOut(level, home, at, 6, 1, level.getGameTime() + 40) == 0
                && pop.inside(Caste.WORKER) == 20, "raid exceeded full body budget");
        pop.setStress(bodies + 1);
        h.assertTrue(Raid.feedersOut(level, home, at, 6, 2, level.getGameTime() + 40) == 1
                && pop.inside(Caste.WORKER) == 19, "raid did not respect one remaining slot");
        session.clearForReset(level);
        h.succeed();
    }

    @GameTest(template = "arena", batch = "p7_audit_fold", timeoutTicks = 1800, skyAccess = true)
    public static void phase71SinglePreyFoldHasOneReceipt(GameTestHelper h) throws Exception {
        var level = h.getLevel();
        var session = TermiteSandboxSession.get(level);
        var origin = h.absolutePos(new BlockPos(32, 14, 18));
        var scene = session.build(level, origin, TermiteSandboxSession.Kind.DEFENSE);
        var bounds = AABB.encapsulatingFullBlocks(scene.min(), scene.max());
        var termites = session.colony(level);
        var ants = session.matabele(level);
        h.assertTrue(termites != null && ants != null, "fixture needs matched defense pair");
        TestClock.still(h, 1.0); // no ordinary Matabele scouts competing for receipts
        termites.setRainForTests(false);
        ants.setRainForTests(false);

        var raids = ants.part(SavannaParts.RAIDS).orElseThrow();
        var pile = ants.part(SavannaParts.PREY_PILE).orElseThrow();
        var carrier = level.getEntitiesOfClass(MatabeleEntity.class, bounds,
                a -> ants.getId().equals(a.getColonyId()) && a.isAlive() && !a.staysABody()
                    && a.nestCaste() != null && !a.hasFullMandibles() && a.termitesItCanCarry() > 0)
                .stream().findFirst().orElseThrow();
        var victim = level.getEntitiesOfClass(TermiteWorkerEntity.class, bounds,
                w -> termites.getId().equals(w.getColonyId()) && w.isAlive() && !w.staysABody())
                .stream().findFirst().orElseThrow();
        carrier.setNoAi(true);
        victim.setNoAi(true);
        var entrance = ants.getCenter();
        var contact = entrance.north(7);
        h.assertTrue(bounds.contains(contact.getCenter()), "contact outside the saved pair");
        carrier.moveTo(contact.getX() + 0.45, contact.getY(), contact.getZ() + 0.5, 0, 0);
        victim.moveTo(contact.getX() + 0.65, contact.getY(), contact.getZ() + 0.5, 0, 0);
        victim.fallParalysedNow();
        h.assertTrue(victim.isParalysed() && victim.isAlive() && !carrier.staysABody(),
                "fixture must be a live downed worker and a foldable carrier");

        var t = level.getGameTime();
        var path = List.of(entrance, entrance.north(2), entrance.north(4), entrance.north(6), contact);
        var find = new Raids.Find(contact, 6, t, t, path, carrier.getUUID());
        var trail = raids.trailFor(level, find, t);
        var raid = new Raid(level, ants, raids.columnNumbers(), raids.carryNumbers(), raids.trailNumbers(),
                find, trail, List.of(carrier), 0, new Raid.Termites(1, false), t);

        var stage = Raid.class.getDeclaredField("stage");
        stage.setAccessible(true);
        stage.set(raid, Raid.Stage.REGROUP);
        var assignment = Raid.class.getDeclaredField("taking");
        assignment.setAccessible(true);
        @SuppressWarnings("unchecked")
        var taking = (Map<UUID, UUID>) assignment.get(raid);
        taking.put(carrier.getUUID(), victim.getUUID());

        int beforeCredit = pile.broughtIn();
        int beforeFood = pile.looseTermites() + pile.edibleTermites();
        int beforeWorkers = termites.getCount(Caste.WORKER);
        UUID preyId = victim.getUUID();
        UUID carrierId = carrier.getUUID();
        h.assertTrue(raid.pickUp(level, carrier, preyId), "native pickup did not happen");
        h.assertTrue(victim.isRemoved() && termites.getCount(Caste.WORKER) == beforeWorkers - 1
                        && MatabeleLoads.termitesHeldBy(carrier) == 1 && pile.broughtIn() == beforeCredit,
                "native pickup must remove one worker and transfer exactly one prey without a pile credit");
        var witness = MatabeleLoads.witnessedPrey(carrier.getLoad());
        h.assertTrue(witness != null && preyId.equals(witness.prey()) && carrierId.equals(witness.ant()),
                "native witness did not tag the one captured body");
        SavannaMod.LOGGER.info("[audit-fold] stage=pickup seed={} tick={} prey={} ant={} termiteColony={} antColony={} workers={}->{} brought={} food={} jaws=1",
                level.getSeed(), t, preyId, carrierId, termites.getId(), ants.getId(), beforeWorkers,
                termites.getCount(Caste.WORKER), beforeCredit, beforeFood);

        // Same entry called by Raids.tickAway after watcher check. Deliberately isolate the transition.
        raid.goOnAsNumbers(level);
        h.assertTrue(raid.goesAsNumbers() && raid.numbersAlong() == 1 && carrier.isRemoved(),
                "the staged native fold did not yield one virtual carrier");
        SavannaMod.LOGGER.info("[audit-fold] stage=fold tick={} prey={} ant={} broughtDelta={} foodDelta={} hiddenCatch={} numbersAlong={} bodyRemoved={}",
                level.getGameTime(), preyId, carrierId, pile.broughtIn() - beforeCredit,
                pile.looseTermites() + pile.edibleTermites() - beforeFood,
                raid.hiddenCatch(), raid.numbersAlong(), carrier.isRemoved());

        h.assertTrue(pile.broughtIn() == beforeCredit && raid.hiddenCatch() == 1,
                "fold must transfer sole ownership to the raid");
        // Keep the isolated numerical march away from re-showing; drive native Raid.update on real game ticks.
        h.onEachTick(() -> {
            if (raids.lastRaid() == raid) return;
            raid.update(level);
            if (raid.stage() != Raid.Stage.DONE) return;
            h.assertTrue("all home".equals(raid.endedWhy()), "the simulated carrier did not march its route home: " + raid.endedWhy());
            h.assertTrue(raids.column() == null, "unrelated column interrupted the dry/night fixture");
            raids.putRaid(raid);
            raids.tick(level); // production stepRaid -> raidHome -> bringHiddenHome
            h.assertTrue(raids.lastRaid() == raid, "production raid closure was not processed");
            int delta = pile.broughtIn() - beforeCredit;
            SavannaMod.LOGGER.info("[audit-fold] stage=home seed={} tick={} prey={} ant={} broughtDelta={} foodDelta={} hiddenCatch={} cameHome={} preyReappeared={} receipt={}",
                    level.getSeed(), level.getGameTime(), preyId, carrierId, delta,
                    pile.looseTermites() + pile.edibleTermites() - beforeFood, raid.hiddenCatch(), raid.cameHome(),
                    level.getEntity(preyId) != null, session.preyReceipt());
            h.assertTrue(delta == 1,
                    "one-prey accounting invariant: expected exactly one pile credit from one captured prey; received " + delta);
            h.runAfterDelay(100, () -> {
                h.assertTrue(pile.broughtIn() == beforeCredit + 1 && level.getEntity(preyId) == null,
                        "prey was credited again or reappeared");
                session.clearForReset(level);
                h.succeed();
            });
        });
    }
}
