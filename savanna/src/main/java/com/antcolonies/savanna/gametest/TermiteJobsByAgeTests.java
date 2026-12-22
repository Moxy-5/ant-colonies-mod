package com.antcolonies.savanna.gametest;

import com.antcolonies.gametest.TestScenes;
import static com.antcolonies.gametest.TestScenes.MIDDLE;
import static com.antcolonies.gametest.TestScenes.SURFACE;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import com.antcolonies.colony.Caste;
import com.antcolonies.colony.ForagingHoles;
import com.antcolonies.colony.ColonyManager;
import com.antcolonies.entity.goal.Errand;
import com.antcolonies.gametest.TestClock;
import com.antcolonies.gametest.TestIsolation;
import com.antcolonies.savanna.SavannaSpecies;
import com.antcolonies.savanna.colony.SavannaParts;
import com.antcolonies.savanna.entity.goal.FoundingCareGoal;
import com.antcolonies.savanna.registry.SavannaBlocks;
import com.antcolonies.savanna.registry.SavannaItems;
import com.antcolonies.savanna.sandbox.TermiteForkScene;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;

import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.colony.Colony;
import com.antcolonies.colony.ColonyRole;
import com.antcolonies.savanna.entity.TermiteWorkerEntity;
import com.antcolonies.savanna.registry.SavannaEntities;

import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Jobs by age (step 5b): a worker's age decides its usual job, and young workers are drawn paler. */
@GameTestHolder(SavannaMod.MODID)
@PrefixGameTestTemplate(false)
public class TermiteJobsByAgeTests {
    /**
     * Six termite workers of three ages (two just grown up, two a few days old, two old): the young ones nurse, the
     * middle-aged ones build and the old ones forage. The young are pale, the others not, and the age is saved.
     */
    @GameTest(template = "arena", timeoutTicks = 400)
    public static void termiteWorkersTakeTheJobOfTheirAge(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        TestScenes.deepGround(helper);
        helper.spawn(SavannaEntities.TERMITE_QUEEN.get(), MIDDLE, SURFACE, MIDDLE);
        List<TermiteWorkerEntity> workers = new ArrayList<>();
        long[] ages = {0, 1000, 100000, 150000, 200000, 300000};
        ColonyRole[] expected = {ColonyRole.NURSE, ColonyRole.NURSE, ColonyRole.BUILDER, ColonyRole.BUILDER, ColonyRole.FORAGER, ColonyRole.FORAGER};
        helper.runAfterDelay(5, () -> {
            for (int i = 0; i < ages.length; i++) {
                workers.add(helper.spawn(SavannaEntities.TERMITE_WORKER.get(), MIDDLE - 2 + i % 3, SURFACE, MIDDLE - 2 + i / 3));
            }
        });
        helper.runAfterDelay(20, () -> {
            for (int i = 0; i < ages.length; i++) {
                workers.get(i).setGrownUpAt(level.getGameTime() - ages[i]);
            }
        });
        helper.runAfterDelay(80, () -> {
            Colony colony = TermiteMoundTests.colony(helper);
            helper.assertTrue(colony != null, "no termite colony");
            for (int i = 0; i < ages.length; i++) {
                TermiteWorkerEntity worker = workers.get(i);
                helper.assertTrue(colony.getId().equals(worker.getColonyId()), "worker " + i + " did not join the colony");
                ColonyRole role = colony.roleOf(level, worker);
                helper.assertTrue(role == expected[i], "worker " + i + " (" + ages[i] + " ticks old) is a " + role + ", expected " + expected[i]
                        + "; " + colony.describeJobs(level));
            }
            // The share-out rule (the red harvester ant's check until 2026-11-23): the jobs handed out are the rule's for
            // these workers' ages, with the nurses the headcount wants.
            int[] roles = new int[ColonyRole.values().length];
            int[] natural = new int[ColonyRole.values().length];
            for (TermiteWorkerEntity worker : workers) {
                roles[colony.roleOf(level, worker).ordinal()]++;
                natural[colony.profile().worker().roleForAge(level.getGameTime() - worker.getGrownUpAt()).ordinal()]++;
            }
            int[] shared = Colony.shareOut(workers.size(), colony.profile().colony().nurses(workers.size()), natural);
            helper.assertTrue(java.util.Arrays.equals(roles, shared), "roles (nurse, builder, forager): " + java.util.Arrays.toString(roles)
                    + ", the share-out rule gives " + java.util.Arrays.toString(shared));
            helper.assertTrue(workers.get(0).getYouth() > 0.9F, "the newest worker is not pale: " + workers.get(0).getYouth());
            helper.assertTrue(workers.get(2).getYouth() == 0.0F, "a middle-aged worker is still pale: " + workers.get(2).getYouth());
            CompoundTag saved = new CompoundTag();
            workers.get(3).saveWithoutId(saved);
            helper.assertTrue(saved.getLong("GrownUpAt") == workers.get(3).getGrownUpAt(), "the age was not saved");
            SavannaMod.LOGGER.info("[jobs-test] {}", colony.describeJobs(level));
            helper.succeed();
        });
    }

    /** Unassisted: real digging, laying, meals and emergence. Observation must not assign roles. */
    @GameTest(template = "arena", timeoutTicks = 45000, skyAccess = true)
    public static void trialFoundingJobsNatural(GameTestHelper h) {
        var level = h.getLevel();
        TestClock.moving(h, 18.5);
        TestScenes.deepGround(h);
        TermiteTests.trialQueen(h);
        h.runAfterDelay(5, () -> h.spawn(SavannaEntities.TERMITE_KING.get(), MIDDLE + 2, SURFACE, MIDDLE + 1));
        var c = TestScenes.colony(h, SavannaSpecies.MACROTERMES);
        var care = c.part(SavannaParts.KING_CARE).orElseThrow();
        h.onEachTick(new Runnable() {
            boolean sealed, opened;
            int adults;
            long handoff = -1;
            UUID touching;
            long lastContact = -1;
            List<TermiteWorkerEntity> workers = List.of();

            public void run() {
                if (!sealed && level.getBlockState(c.getCenter()).is(SavannaBlocks.TERMITE_MOUND.get())) sealed = true;
                if (c.getCount(Caste.WORKER) != adults) {
                    adults = c.getCount(Caste.WORKER);
                    workers = TestIsolation.insectsOf(level, c, TermiteWorkerEntity.class);
                    h.assertTrue(workers.size() == adults, "a watched adult was not present");
                    log("emergence");
                }
                if (adults == 0) return;
                if (!care.nurseTookOver()) {
                    for (var worker : workers) if (atBrood(level, c, worker)) {
                        touching = worker.getUUID();
                        lastContact = level.getGameTime();
                    }
                } else if (handoff < 0) {
                    handoff = level.getGameTime();
                    h.assertTrue(touching != null && handoff - lastContact <= 2,
                            "handoff without an observed minor beside the brood");
                    SavannaMod.LOGGER.info("[first-jobs] nurse={} contact={} inspection={} handoff={} remaining={}",
                            touching, lastContact, care.lastInspection(), handoff, c.brood().countBrood(level));
                }
                if (handoff >= 0) h.assertTrue(care.lastInspection() <= handoff, "king resumed after nurse contact");
                if (!opened && sealed && c.nest().isEntranceOpen(level)) {
                    opened = true;
                    log("opened");
                }
                if (h.getTick() % 100 == 0 && adults < 5) log("working");
                if (!opened || adults != 5 || !c.nest().isEntranceOpen(level)
                        || workers.stream().anyMatch(w -> c.assignedRole(w.getUUID()).isEmpty())) return;
                h.assertTrue(c.queenCare().getEggsLaid() == 5 && c.brood().countBrood(level) == 0
                        && workers.stream().filter(TermiteWorkerEntity::secondWorkerForm).count() == 2,
                        "first five or clutch changed");
                h.assertTrue(care.lastInspection() != Colony.NOT_SET, "king did not inspect");
                h.assertTrue(handoff >= 0, "no natural nurse contact before final emergence");
                log("five");
                h.succeed();
            }

            private void log(String event) {
                SavannaMod.LOGGER.info("[first-jobs] {} t={} adults={} inspection={} role/action={}", event,
                        h.getTick(), adults, care.lastInspection(), workers.stream().map(w -> w.getUUID() + ":"
                        + w.workerForm() + ":" + c.assignedRole(w.getUUID()) + ":" + w.runningGoals()).toList());
            }
        });
    }

    private static boolean atBrood(ServerLevel level, Colony c, TermiteWorkerEntity w) {
        if (w.secondWorkerForm() || !w.runsGoal(FoundingCareGoal.class)
                || c.assignedRole(w.getUUID()).orElse(null) != ColonyRole.NURSE) return false;
        var distance = new Errand<BlockPos>(w);
        return java.util.stream.Stream.concat(c.brood().getEggs(level).stream(), c.brood().getLarvae(level).stream())
                .anyMatch(young -> w.touches(young) || distance.within(young, 0.65));
    }

    /** Prepared shortage: a major first, then a loaded minor, then a second free minor. */
    @GameTest(template = "arena", timeoutTicks = 1100, skyAccess = true)
    public static void trialFoundingJobsOccupiedMinor(GameTestHelper h) {
        var level = h.getLevel();
        TestClock.still(h, 12.0);
        var c = prepared(h, 3);
        // The fork preloads a comb with three nodules. Without that competing 1,200-tick
        // FeedQueenGoal, the second minor really is free to visit the two eggs.
        var comb = BlockPos.findClosestMatch(c.getCenter(), 12, 12,
                p -> level.getBlockState(p).is(SavannaBlocks.FUNGUS_COMB.get())).orElseThrow();
        level.removeBlock(comb, false);
        h.assertTrue(c.nurseFood().available(level) == 0, "shortage fixture still has nurse food");
        var care = c.part(SavannaParts.KING_CARE).orElseThrow();
        var room = c.nest().getHomeRoomCells(level);
        var at = c.nest().getHomeChamber(level).center();
        for (var p : List.of(at.north(), at.north().east())) {
            h.assertTrue(room.contains(p), "missing egg cell");
            c.queenCare().layFoundingEgg(level, p.getX() + 0.5, p.getY(), p.getZ() + 0.5);
        }
        var major = worker(level, c, at.south(), true, 2000);
        h.onEachTick(new Runnable() {
            TermiteWorkerEntity busy, nurse;
            long inspection, age, meal;
            boolean contact;

            public void run() {
                h.assertTrue(!major.runsGoal(FoundingCareGoal.class), "major counted as nurse");
                if (nurse == null) h.assertTrue(!care.nurseTookOver(), "major or occupied worker ended royal care");
                if (busy == null) {
                    if (care.lastInspection() == Colony.NOT_SET) return;
                    inspection = care.lastInspection();
                    busy = worker(level, c, at.west(), false, 0);
                    busy.setCarriedSeed(new ItemStack(SavannaItems.FORAGE.get()));
                    busy.setNoAi(true); // hold a real load through several role-cache refreshes
                    age = busy.getGrownUpAt();
                    meal = busy.getLastMeal();
                }
                h.assertTrue(busy.isCarryingSeed() && busy.getCarriedSeed().getCount() == 1
                        && busy.getGrownUpAt() == age && busy.getLastMeal() == meal && !busy.secondWorkerForm(),
                        "changed the occupied minor's cargo, form or clocks");
                if (care.lastInspection() == inspection) return;
                if (nurse == null) {
                    nurse = worker(level, c, at.south().east(), false, 1000);
                    h.assertTrue(nurse.hasRole(ColonyRole.NURSE), "free minor did not cover care");
                }
                contact |= atBrood(level, c, nurse);
                if (!care.nurseTookOver()) return;
                h.assertTrue(contact && c.brood().countBrood(level) == 2, "no contact with the intact clutch");
                SavannaMod.LOGGER.info("[first-jobs] occupied={} nurse={} major={} inspected={}/{} handoff={}",
                        busy.getUUID(), nurse.getUUID(), major.getUUID(), inspection, care.lastInspection(), level.getGameTime());
                h.succeed();
            }
        });
    }

    /** With a real open route, a sole young major need not wait for age or a second worker. */
    @GameTest(template = "arena", timeoutTicks = 4600, skyAccess = true)
    public static void trialFoundingJobsLoneMajor(GameTestHelper h) {
        var level = h.getLevel();
        TestClock.still(h, 0.0);
        var c = prepared(h, 5);
        var major = worker(level, c, c.getCenter().below(2).east(3), true, 0);
        var grown = major.getGrownUpAt();
        var sample = c.food().sampleForTests();
        h.assertTrue(major.hasRole(ColonyRole.FORAGER), "no eligible major forager on an open route");
        h.onEachTick(new Runnable() {
            boolean discovery, claim, carried;

            public void run() {
                discovery |= c.foodMap().hasPrivateDiscovery(major.getUUID());
                claim |= c.food().claimedPlant(level, major.getUUID()) != null;
                carried |= major.isCarryingSeed();
                h.assertTrue(major.getGrownUpAt() == grown && major.secondWorkerForm()
                        && c.getCount(Caste.WORKER) == 1 && sample.deposits <= sample.cuts, "age, form or accounting changed");
                if (sample.deposits == 0) return;
                h.assertTrue(discovery && claim && carried && sample.cuts == 1 && sample.deposits == 1,
                        "major did not discover, claim, carry and deposit the same piece");
                SavannaMod.LOGGER.info("[first-jobs] lone major={} t={} cuts={} deposits={}",
                        major.getUUID(), h.getTick(), sample.cuts, sample.deposits);
                h.succeed();
            }
        });
    }

    /** The older minor must leave the younger major free to cut on the open recovery route. */
    @GameTest(template = "arena", timeoutTicks = 4600, skyAccess = true)
    public static void trialFoundingJobsRecoveryDelivery(GameTestHelper h) {
        var level = h.getLevel();
        TestClock.still(h, 0.0);
        var history = prepared(h, 7).save();
        history.putBoolean("secondBatch", true);
        var c = Colony.load(history);
        ColonyManager.get(level).replaceForTests(c);
        var at = c.getCenter().below(2);
        var minor = worker(level, c, at.west(3), false, 1000);
        var major = worker(level, c, at.east(3), true, 0);
        var sample = c.food().sampleForTests();
        // The fork has a glass roof over the centre and two open side exits.
        h.assertTrue(c.nest().getForagingTunnels(level).stream().anyMatch(arm ->
                ForagingHoles.isDug(level, arm) && ForagingHoles.isOpen(level, arm.hole())), "no open foraging exit");
        h.assertTrue(major.hasRole(ColonyRole.FORAGER), "recovery major did not get the forager role");
        h.onEachTick(new Runnable() {
            boolean claimed, cut;

            public void run() {
                h.assertTrue(minor.isAlive() && major.isAlive() && !minor.isCarryingSeed()
                        && !minor.isCarryingCorpse() && !major.isCarryingCorpse(), "unexpected loss or cargo");
                claimed |= c.food().claimedPlant(level, major.getUUID()) != null;
                if (!cut && sample.cuts > 0) {
                    h.assertTrue(claimed && major.isCarryingSeed(), "cut did not reach the claiming major");
                    cut = true;
                }
                if (sample.deposits == 0) return;
                h.assertTrue(cut && !major.isCarryingSeed() && sample.cuts == 1 && sample.deposits == 1,
                        "expected one plant delivery from the recovery major");
                SavannaMod.LOGGER.info("[first-jobs] recovery delivery t={} cuts={} deposits={}",
                        h.getTick(), sample.cuts, sample.deposits);
                h.succeed();
            }
        });
    }

    /** A major emerged before the minor. Nursing must not remove the pair's only digger. */
    @GameTest(template = "arena", timeoutTicks = 100, skyAccess = true)
    public static void trialFoundingJobsSealedPair(GameTestHelper h) {
        var level = h.getLevel();
        TestClock.still(h, 0.0);
        var c = prepared(h, 4);
        var at = c.nest().getHomeChamber(level).center();
        c.queenCare().layFoundingEgg(level, at.getX() + 0.5, at.getY(), at.getZ() - 0.5);
        level.setBlock(c.getCenter(), SavannaBlocks.TERMITE_MOUND.get().defaultBlockState(), 3);
        var major = worker(level, c, at.south(), true, 1000);
        var minor = worker(level, c, at.west(), false, 0);
        h.assertTrue(c.nest().isEntrancePlugged(level) && c.nest().mayOpenEntrance(level), "need a diggable plug");
        h.assertTrue(minor.hasRole(ColonyRole.NURSE) && major.hasRole(ColonyRole.BUILDER)
                && major.mayDo(ColonyRole.BUILDER), "both workers waiting inside a sealed chamber");
        h.succeed();
    }

    /** A reduction in visible bodies does not start founding again. */
    @GameTest(template = "arena", timeoutTicks = 100, skyAccess = true)
    public static void trialFoundingJobsScope(GameTestHelper h) {
        var level = h.getLevel();
        TestClock.still(h, 0.0);
        var fork = prepared(h, 0);
        var major = worker(level, fork, fork.getCenter().below(2).east(3), true, 0);
        h.assertTrue(major.hasRole(ColonyRole.BUILDER), "depleted fork got the founding exception");
        var history = fork.save();
        record Batch(int eggs, boolean recovery) {}
        for (var batch : List.of(new Batch(5, false), new Batch(6, false), new Batch(7, false),
                new Batch(8, false), new Batch(7, true))) {
            int laid = batch.eggs();
            boolean recovery = batch.recovery();
            history.putInt("eggsLaid", laid);
            history.putBoolean("secondBatch", recovery);
            var colony = Colony.load(history);
            ColonyManager.get(level).replaceForTests(colony);
            var expected = laid == 5 || recovery ? ColonyRole.FORAGER : ColonyRole.BUILDER;
            h.assertTrue(major.hasRole(expected), "wrong role at eggs=" + laid + " recovery=" + recovery);
        }
        history.putBoolean("secondBatch", false);
        history.putInt("eggsLaid", 5);
        var older = Colony.load(history);
        ColonyManager.get(level).replaceForTests(older);
        major.setGrownUpAt(level.getGameTime() - older.profile().worker().nurseUntilTicks());
        h.assertTrue(major.hasRole(ColonyRole.BUILDER), "older adult got the founding exception");
        older.setCount(Caste.WORKER, 200);
        major.setGrownUpAt(level.getGameTime());
        h.assertTrue(major.hasRole(ColonyRole.BUILDER), "one visible worker changed a mature workforce");
        h.succeed();
    }

    // Use only the fork's geometry, founders and receiving garden. Replace its six fixture workers before tick one.
    private static Colony prepared(GameTestHelper h, int priorEggs) {
        var level = h.getLevel();
        var id = TermiteForkScene.start(level, h.absolutePos(new BlockPos(MIDDLE, SURFACE, MIDDLE)));
        var c = ColonyManager.get(level).getColony(id);
        TestIsolation.insectsOf(level, c, TermiteWorkerEntity.class).forEach(TermiteWorkerEntity::discard);
        c.setCount(Caste.WORKER, 0);
        if (priorEggs == 0) return c;
        // Test-only clutch history: laid before setup, not additional servings or live brood.
        var history = c.save();
        history.putInt("eggsLaid", priorEggs);
        var founder = Colony.load(history);
        ColonyManager.get(level).replaceForTests(founder);
        return founder;
    }

    private static TermiteWorkerEntity worker(ServerLevel level, Colony c, BlockPos at, boolean major, int age) {
        var worker = SavannaEntities.TERMITE_WORKER.get().create(level);
        worker.restoreWorkerForm(c, major);
        worker.joinColony(c);
        worker.setGrownUpAt(level.getGameTime() - age);
        worker.setLastAte(level.getGameTime());
        worker.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, 0, 0);
        level.addFreshEntity(worker);
        c.roleOf(level, worker);
        return worker;
    }
}
