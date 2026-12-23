package com.antcolonies.savanna.sandbox;

import java.util.UUID;

import com.antcolonies.colony.Brood;
import com.antcolonies.colony.Brood.WorkerPath;
import com.antcolonies.colony.Caste;
import com.antcolonies.colony.Colony;
import com.antcolonies.colony.NurseFood;
import com.antcolonies.entity.AntLarvaEntity;
import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.colony.FoodCycle;
import com.antcolonies.savanna.colony.Phase7Trial;
import com.antcolonies.savanna.colony.Phase8Development;
import com.antcolonies.savanna.colony.SavannaParts;
import com.antcolonies.savanna.entity.TermiteSoldierEntity.Rank;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Prepared development decision, not a claim of natural harvest, survival or flight. */
@GameTestHolder(SavannaMod.MODID)
@PrefixGameTestTemplate(false)
public final class Phase85GuardTests {
    private static AntLarvaEntity open(GameTestHelper h, Colony c, WorkerPath sex) {
        var p = c.brood().eggSpots(h.getLevel()).getFirst();
        var young = c.brood().spawnLarva(h.getLevel(), p.getX() + .5, p.getY() + Brood.restingHeight(h.getLevel(), p), p.getZ() + .5);
        young.setCommitment(new Brood.Commitment(UUID.randomUUID(), sex));
        young.takeFood();
        return young;
    }

    @GameTest(template = "arena", batch = "phase85guard", timeoutTicks = 200, skyAccess = true)
    public static void phase85OrdinaryParentCanReplaceLostMajor(GameTestHelper h) {
        var level = h.getLevel();
        var session = TermiteSandboxSession.get(level);
        session.startLineage(level, h.absolutePos(new BlockPos(32, 30, 24)), TermiteSandboxSession.Kind.LINEAGE_FLIGHT);
        var c = session.lineageColony(level, false);
        // Use an established soldier; the species applies its initial attributes on first tick.
        h.runAfterDelay(20, () -> loseMajor(h, c));
    }

    private static void loseMajor(GameTestHelper h, Colony c) {
        var level = h.getLevel();
        var soldiers = c.part(SavannaParts.SOLDIERS).orElseThrow();
        var old = soldiers.getSoldiers(level).stream().filter(a -> a.getRank() == Rank.MAJOR).findFirst().orElseThrow();
        h.assertTrue(old.tickCount > 0, "major never initialized");
        old.hurt(old.damageSources().starve(), 1000);
        h.assertTrue(!old.isAlive() && soldiers.count(Rank.MAJOR) == 0 && soldiers.count(Rank.MINOR) == 1
                && c.getCount(Caste.WORKER) == 12 && !Phase7Trial.active(c), "ordinary loss, not defense");
        h.assertTrue(c.nurseFood().counted(level) >= 3 && c.brood().soldierWanted(level) == null, "stock alone must not qualify");
        // Inject one completed harvest receipt to isolate recruitment from ripening and nurse selection.
        FoodCycle.nutrition(c).served(level, NurseFood.Recipient.BROOD, UUID.randomUUID(), true, false, 0, 1);
        var male = open(h, c, WorkerPath.LINEAGE_MALE_OPEN);
        var first = open(h, c, WorkerPath.LINEAGE_FEMALE_OPEN);
        var second = open(h, c, WorkerPath.LINEAGE_FEMALE_OPEN);
        var third = open(h, c, WorkerPath.LINEAGE_FEMALE_OPEN);
        SavannaMod.LOGGER.info("[p85-guard] afterMajorLoss workers={} ranks={}/{} tips={} target={}/{} male={} females={}/{}/{}",
                c.getCount(Caste.WORKER), soldiers.count(Rank.MINOR), soldiers.count(Rank.MAJOR), c.nurseFood().counted(level),
                soldiers.wanted(level, Rank.MINOR), soldiers.wanted(level, Rank.MAJOR), male.commitment().path(),
                first.commitment().path(), second.commitment().path(), third.commitment().path());
        h.assertTrue(male.getFed() == 1 && first.getFed() == 1 && second.getFed() == 1 && third.getFed() == 1
                && male.commitment().path() == WorkerPath.MALE_SECOND && first.commitment().path() == WorkerPath.FEMALE_MINOR_SOLDIER
                && second.commitment().path() == WorkerPath.FEMALE_MAJOR_SOLDIER && second.getMeal() == 10
                && third.commitment().path() == WorkerPath.FEMALE_FIRST && c.brood().soldierWanted(level) == null,
                "Missing earned major replacement, changed male path or double-counted commitments");
        h.assertTrue(!Phase8Development.fedParentsReady(level, c), "commitments must not stand in for guards");
        for (int i = 1; i < 10; i++) second.takeFood(); // controlled portions, not nurse proof
        long fed = second.getLastFed();
        h.assertTrue(second.getFed() == 10 && !c.brood().hatchLarva(level, second), "major skipped hardening");
        h.runAfterDelay(70, () -> {
            var living = soldiers.getSoldiers(level).stream().filter(a -> a.getRank() == Rank.MAJOR && a.isAlive()).toList();
            SavannaMod.LOGGER.info("[p85-guard] time={} fedAt={} stillAlive={} pos={} tickCount={} fed={}/{} allows={} nymphs={} counts={} inside={} bodies={}",
                    level.getGameTime(), fed, second.isAlive(), second.position(), second.tickCount, second.getFed(), second.getMeal(),
                    c.brood().allowsTrialCommitment(second.commitment(), second.getGrowsInto(c)), soldiers.nymphsToBe(level, Rank.MAJOR),
                    soldiers.count(Rank.MAJOR), c.population().inside(Rank.MAJOR.caste()), living.size());
            h.assertTrue(!old.isAlive() && level.getEntity(old.getUUID()) == null && !second.isAlive() && soldiers.count(Rank.MAJOR) == 1 && living.size() == 1
                     && living.getFirst().getGrownUpAt() >= fed + Brood.HARDEN_TICKS
                     && !living.getFirst().getUUID().equals(old.getUUID()), "exactly one real replacement after hardening");
            SavannaMod.LOGGER.info("[p85-guard] old={} young={} fed={} replacement={} born={} defense={}",
                    old.getUUID(), second.commitment().id(), fed, living.getFirst().getUUID(), living.getFirst().getGrownUpAt(), Phase7Trial.active(c));
            h.succeed();
        });
    }
}
