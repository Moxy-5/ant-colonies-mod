package com.antcolonies.savanna.gametest;

import com.antcolonies.gametest.TestClock;
import com.antcolonies.gametest.TestScenes;
import static com.antcolonies.gametest.TestScenes.*;
import static com.antcolonies.gametest.TestScenes.MIDDLE;
import static com.antcolonies.gametest.TestScenes.SURFACE;

import java.util.List;

import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.colony.Caste;
import com.antcolonies.colony.Colony;
import com.antcolonies.savanna.colony.SavannaParts;
import com.antcolonies.entity.AbstractAntEntity;
import com.antcolonies.savanna.entity.TermiteSoldierEntity;
import com.antcolonies.savanna.entity.TermiteWorkerEntity;
import com.antcolonies.savanna.registry.SavannaEntities;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;


/**
 * The brain, part 1 ({@link Population}): most of the colony is numbers inside the nest, a few are real mobs. Game tests
 * have no players, so each test says where pretend players' eyes are ({@link Population#setViewersForTests}).
 * The termites' scenes; the crew, coming out unseen, old age and growing up into the numbers were the red harvester
 * ant's tests until it left the mod (2026-11-23) and run on a termite colony since: the rules are the shared brain's.
 */
@GameTestHolder(SavannaMod.MODID)
@PrefixGameTestTemplate(false)
public class TermitePopulationTests {
    @GameTest(template = "arena", timeoutTicks = 600, skyAccess = true)
    public static void trialFormsAgeAwayAndLoseOneWorker(GameTestHelper h) {
        var level = h.getLevel();
        dugNest(h, original -> {
            var tag = original.save();
            tag.putInt(Colony.VERSION_KEY, SavannaParts.TERMITE_TRIAL);
            var c = Colony.load(tag);
            com.antcolonies.colony.ColonyManager.get(level).replaceForTests(c);
            c.setHungerOn(false);
            c.population().setOnForTests(false);
            c.away().setOnForTests(true);
            c.away().setGraceForTests(20L);
            c.away().setAwayForTests(true);
            h.runAfterDelay(80, () -> {
                h.assertTrue(c.away().isAway(level), "not in away simulation");
                var pop = c.population();
                long young = level.getGameTime() - 2400;
                long old = level.getGameTime() - Math.round(c.profile().worker().lifespanTicks() * 1.2);
                pop.addNewMembers(Caste.WORKER, young, 3);
                pop.addNewMembers(Caste.WORKER, old, 1);
                pop.addSecondWorkers(young, 2);
                pop.addSecondWorkers(old, 3);
                h.assertTrue(pop.insideTotal() == 9 && c.getCount(Caste.WORKER) == 9, "double-counted adults");
            });
            h.runAfterDelay(180, () -> {
                h.assertTrue(c.away().isAway(level), "returned early");
                var pop = c.population();
                h.assertTrue(pop.inside(Caste.WORKER) == 5 && pop.secondWorkersInside() == 2
                        && c.getCount(Caste.WORKER) == 5, "age losses crossed forms");
                int lost = pop.loseInside(level, Caste.WORKER, 1,
                        com.antcolonies.colony.AwayReport.What.LOST_IN_DANGER);
                var copy = Colony.load(c.save());
                int majors = copy.population().secondWorkersInside();
                h.assertTrue(lost == 1 && copy.getCount(Caste.WORKER) == 4 && copy.population().insideTotal() == 4
                        && (majors == 1 || majors == 2), "lost worker counted twice");
                SavannaMod.LOGGER.info("[phase3] away 9 -> 5 -> 4 minors={} majors={}", 4 - majors, majors);
                h.succeed();
            });
        });
    }

    @GameTest(template = "arena", timeoutTicks = 1400, skyAccess = true)
    public static void trialFormsSwapRepeatedly(GameTestHelper h) {
        var level = h.getLevel();
        dugNest(h, original -> {
            var tag = original.save();
            tag.putInt(Colony.VERSION_KEY, SavannaParts.TERMITE_TRIAL);
            var c = Colony.load(tag);
            com.antcolonies.colony.ColonyManager.get(level).replaceForTests(c);
            c.setHungerOn(false);
            var pop = c.population();
            pop.setOnForTests(true);
            pop.setViewersForTests(List.of());
            pop.setCrewForTests(5);
            pop.addNewMembers(Caste.WORKER, -12000, 3);
            pop.addSecondWorkers(-120000, 2);
            for (int i = 1; i <= 6; i++) {
                boolean outside = i % 2 == 1;
                h.runAfterDelay(180 * i, () -> {
                    var workers = real(h, c).stream().filter(TermiteWorkerEntity.class::isInstance)
                            .map(TermiteWorkerEntity.class::cast).toList();
                    int count = 0;
                    for (var w : workers) {
                        boolean major = w.workerForm() == TermiteWorkerEntity.Form.MAJOR;
                        if (major) count++;
                        h.assertTrue(Math.floorDiv(w.getGrownUpAt(), 1200) == (major ? -100 : -10), "age crossed forms");
                    }
                    h.assertTrue(workers.size() == (outside ? 5 : 0) && count + pop.secondWorkersInside() == 2
                            && pop.insideTotal() + workers.size() == 5 && c.getCount(Caste.WORKER) == 5,
                            "crew mismatch bodies=" + workers.size() + " majors=" + count + " inside=" + pop.insideTotal());
                    pop.setCrewForTests(outside ? 0 : 5);
                });
            }
            h.runAfterDelay(1081, h::succeed);
        });
    }

    @GameTest(template = "arena", timeoutTicks = 1200, skyAccess = true)
    public static void trialFormsSingleMajorWaitsForSlot(GameTestHelper h) {
        var level = h.getLevel();
        dugNest(h, original -> {
            var tag = original.save();
            tag.putInt(Colony.VERSION_KEY, SavannaParts.TERMITE_TRIAL);
            var c = Colony.load(tag);
            com.antcolonies.colony.ColonyManager.get(level).replaceForTests(c);
            c.setHungerOn(false);
            var pop = c.population();
            pop.setOnForTests(true);
            pop.setViewersForTests(List.of());
            pop.setCrewForTests(50);
            pop.addNewMembers(Caste.WORKER, -12000, 50);
            h.runAfterDelay(650, () -> {
                h.assertTrue(pop.insideTotal() == 0 && real(h, c).size() == 50, "did not reach 50 workers");
                pop.addSecondWorkers(-120000, 1);
            });
            h.runAfterDelay(760, () -> {
                var workers = real(h, c);
                h.assertTrue(pop.secondWorkersInside() == 1 && workers.size() == 50 && c.getCount(Caste.WORKER) == 51
                        && workers.stream().noneMatch(w -> w instanceof TermiteWorkerEntity t && t.secondWorkerForm()),
                        "invented a major or exceeded the cap");
                workers.getFirst().kill();
            });
            h.runAfterDelay(860, () -> {
                var workers = real(h, c);
                var majors = workers.stream().filter(w -> w instanceof TermiteWorkerEntity t && t.secondWorkerForm()).toList();
                h.assertTrue(majors.size() == 1 && workers.size() == 50 && c.getCount(Caste.WORKER) == 50
                        && pop.insideTotal() == 0 && Math.floorDiv(majors.getFirst().getGrownUpAt(), 1200) == -100,
                        "wrong worker after vacancy " + pop.describe(level));
                h.succeed();
            });
        });
    }

    @GameTest(template = "arena", timeoutTicks = 1300, skyAccess = true)
    public static void trialFormsSpecialistMajorInReserve(GameTestHelper h) {
        specialistInReserve(h, true);
    }

    @GameTest(template = "arena", timeoutTicks = 1300, skyAccess = true)
    public static void trialFormsSpecialistMinorInReserve(GameTestHelper h) {
        specialistInReserve(h, false);
    }

    private static void specialistInReserve(GameTestHelper h, boolean rareMajor) {
        var level = h.getLevel();
        Runnable[] check = {() -> {}};
        h.onEachTick(() -> check[0].run());
        dugNest(h, original -> {
            var tag = original.save();
            tag.putInt(Colony.VERSION_KEY, SavannaParts.TERMITE_TRIAL);
            var c = Colony.load(tag);
            com.antcolonies.colony.ColonyManager.get(level).replaceForTests(c);
            c.setHungerOn(false);
            c.foodMap().enableInvestigationsForTests();
            var pop = c.population();
            pop.setOnForTests(true);
            pop.setViewersForTests(List.of());
            pop.setCrewForTests(50);
            if (rareMajor) pop.addNewMembers(Caste.WORKER, -12000, 199);
            else pop.addSecondWorkers(-12000, 199);
            pop.addNewMembers(TermiteSoldierEntity.Rank.MINOR.caste(), -12000, 40);
            pop.addNewMembers(TermiteSoldierEntity.Rank.MAJOR.caste(), -12000, 10);
            long start = h.getTick();
            check[0] = new Runnable() {
                boolean added, vacancy;
                long emerged = -1;

                public void run() {
                    long elapsed = h.getTick() - start;
                    var bodies = real(h, c);
                    int workers = 0, specialists = 0;
                    TermiteWorkerEntity common = null;
                    for (var body : bodies) {
                        if (!(body instanceof TermiteWorkerEntity w)) continue;
                        workers++;
                        if (w.secondWorkerForm() == rareMajor) {
                            specialists++;
                            h.assertTrue(Math.floorDiv(w.getGrownUpAt(), 1200) == -100, "wrong specialist age");
                        } else common = w;
                    }
                    int soldiers = bodies.size() - workers;
                    int expected = 199 + (added ? 1 : 0) - (vacancy ? 1 : 0);
                    int stored = rareMajor ? pop.secondWorkersInside() : pop.inside(Caste.WORKER) - pop.secondWorkersInside();
                    h.assertTrue(bodies.size() <= 50 && c.getCount(Caste.WORKER) == expected
                            && workers + pop.inside(Caste.WORKER) == expected && bodies.size() + pop.insideTotal() == expected + 50
                            && specialists + stored == (added ? 1 : 0), "population drift " + pop.describe(level));
                    if (elapsed < 650) return;
                    if (!added) {
                        h.assertTrue(bodies.size() == 50 && soldiers > 0 && common != null, "no mixed crew " + pop.describe(level));
                        if (rareMajor) pop.addSecondWorkers(-120000, 1);
                        else pop.addNewMembers(Caste.WORKER, -120000, 1);
                        added = true;
                        return;
                    }
                    if (!vacancy) {
                        h.assertTrue(bodies.size() == 50 && specialists == 0, "specialist displaced a body");
                        if (elapsed < 760) return;
                        h.assertTrue(common != null && pop.inside(Caste.WORKER) > 100, "no competing workers");
                        SavannaMod.LOGGER.info("[specialist] full rareMajor={} workers={} soldiers={} reserve={} specialists={}",
                                rareMajor, workers, soldiers, pop.inside(Caste.WORKER), stored);
                        common.kill();
                        vacancy = true;
                        return;
                    }
                    if (bodies.size() < 50) return;
                    h.assertTrue(specialists == 1, "first vacancy missed specialist " + pop.describe(level));
                    if (emerged < 0) emerged = elapsed;
                    if (elapsed - emerged >= 100) {
                        SavannaMod.LOGGER.info("[specialist] rareMajor={} emerged={} workers={} soldiers={} specialists={} reserve={}",
                                rareMajor, emerged, workers, soldiers, specialists, pop.inside(Caste.WORKER));
                        h.succeed();
                    }
                }
            };
        });
    }

    @GameTest(template = "arena", timeoutTicks = 500, skyAccess = true)
    public static void trialFormsStarvationStaysWithMajor(GameTestHelper h) {
        var level = h.getLevel();
        dugNest(h, original -> {
            var tag = original.save();
            tag.putInt(Colony.VERSION_KEY, SavannaParts.TERMITE_TRIAL);
            tag.putBoolean("hadFood", true);
            var c = Colony.load(tag);
            com.antcolonies.colony.ColonyManager.get(level).replaceForTests(c);
            c.setHungerOn(true);
            var pop = c.population();
            pop.setOnForTests(false);
            long now = level.getGameTime();
            pop.addSecondWorkers(now - 120000, 1);
            var at = c.nest().getHomeChamber(level).room().getFirst();
            var major = (TermiteWorkerEntity) pop.comeOutAt(level, Caste.WORKER, at);
            h.assertTrue(major != null && major.secondWorkerForm() && c.workerFood().hungerRuns(), "no hungry major");
            major.setLastMeal(now - c.profile().worker().starveAfterTicks() - 1200);
            major.comeOutWithLegsGone(1, now - 4800);
            c.away().foldInNow(level, major);
            pop.addNewMembers(Caste.WORKER, now - 12000, 3);
            h.runAfterDelay(100, () -> {
                h.assertTrue(c.getCount(Caste.WORKER) == 3 && pop.insideTotal() == 3 && pop.secondWorkersInside() == 0,
                        "starvation debited wrong form " + pop.describe(level));
                pop.addSecondWorkers(now - 12000, 1);
                h.assertTrue(pop.withLegsGoneInside(Caste.WORKER) == 0, "replacement inherited the dead worker's injury");
                h.succeed();
            });
        });
    }

    /** Isolate the cost of restoring a batch from path search, entity loading and the live colony tick. */
    @GameTest(template = "arena", timeoutTicks = 1000, skyAccess = true)
    public static void stressTermiteReturnCost(GameTestHelper h) {
        var level = h.getLevel();
        TermiteScenes.colony(h, List.of(), original -> {
            digNestAtOnce(level, original);
            TestClock.still(h, 12.0);
            var tag = original.save();
            tag.putInt(Colony.VERSION_KEY, SavannaParts.TERMITE_TRIAL);
            Colony trial = Colony.load(tag);
            com.antcolonies.colony.ColonyManager.get(level).replaceForTests(trial);
            trial.setHungerOn(false);
            trial.population().setOnForTests(true);
            trial.population().setViewersForTests(List.of(Vec3.atCenterOf(trial.getCenter().east(20).above(2))));
            long now = level.getGameTime();
            trial.population().addNewMembers(Caste.WORKER, now - 100000, 200);
            trial.population().addNewMembers(TermiteSoldierEntity.Rank.MINOR.caste(), now, 40);
            trial.population().addNewMembers(TermiteSoldierEntity.Rank.MAJOR.caste(), now, 10);
        });
        h.runAfterDelay(600, () -> {
            Colony trial = TermiteMoundTests.colony(h);
            var bodies = real(h, trial);
            var workers = bodies.stream().filter(TermiteWorkerEntity.class::isInstance).toList();
            int count = workers.size();
            h.assertTrue(count >= 20 && bodies.size() <= trial.profile().colony().realCap()
                    && count + trial.population().inside(Caste.WORKER) == 200, "invalid sample population");
            h.assertTrue(trial.danger().isEmpty(), "expected a quiet colony");
            // Make detached copies of the active workers. No second body enters the world.
            BlockPos base = h.absolutePos(new BlockPos(MIDDLE + 11, SURFACE, MIDDLE + 7));
            for (int x = 3; x <= 7; x++) for (int z = -2; z <= 2; z++)
                for (int y = 0; y < 2; y++) level.setBlock(base.offset(-x, y, z), net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(), 3);
            var copies = new TermiteWorkerEntity[count];
            var tags = new net.minecraft.nbt.CompoundTag[3][count];
            for (int i = 0; i < count; i++) {
                var worker = copies[i] = SavannaEntities.TERMITE_WORKER.get().create(level);
                worker.load(workers.get(i).saveWithoutId(new net.minecraft.nbt.CompoundTag()));
                worker.setCarriedSeed(new net.minecraft.world.item.ItemStack(com.antcolonies.savanna.registry.SavannaItems.FORAGE.get()));
                for (int kind = 0; kind < 3; kind++) {
                    BlockPos start = kind == 2 ? base : base.north(4);
                    worker.moveTo(start.getX() + 0.5, start.getY(), start.getZ() + 0.5, 0, 0);
                    worker.getNavigator().letGo();
                    if (kind != 0) h.assertTrue(worker.getNavigator().moveTo(start.west(6).above(kind == 2 ? 2 : 0), 1),
                            "no sample route");
                    var saved = tags[kind][i] = worker.saveWithoutId(new net.minecraft.nbt.CompoundTag());
                    h.assertTrue(saved.contains("ReturnWalk") == (kind != 0)
                            && saved.contains("ReturnFaces") == (kind == 2), "unexpected sample route " + kind);
                }
            }
            int samples = 40;
            long[][] times = new long[3][samples];
            for (int round = 0; round < samples + 10; round++) {
                for (int j = 0; j < 3; j++) {
                    int kind = (j + round) % 3;
                    for (int i = 0; i < count; i++) copies[i].load(tags[kind][i]);
                    long start = System.nanoTime();
                    for (var copy : copies) copy.resumeReturn(level, trial, 120);
                    long nanos = System.nanoTime() - start;
                    if (round >= 10) times[kind][round - 10] = nanos;
                    BlockPos expected = kind == 2 ? base.west(6).above(2) : base.north(4).west(kind == 0 ? 0 : 6);
                    for (var copy : copies) h.assertTrue(copy.isCarryingSeed() && copy.blockPosition().equals(expected),
                            "invalid end of timed walk " + kind + " at " + copy.blockPosition());
                }
            }
            for (int kind = 0; kind < 3; kind++) {
                SavannaMod.LOGGER.info("[return-cost] active={} workers={} inside={} kind={} ns={}", bodies.size(), count,
                        trial.population().inside(Caste.WORKER), List.of("none", "flat", "wall").get(kind),
                        java.util.Arrays.toString(times[kind]));
            }
            h.succeed();
        });
    }

    /**
     * A big termite colony: 200 workers, minors and majors in the numbers, a player near. Real termites come out, never
     * more than the cap of 50, and no more soldiers than they have posts for (plus none outside by day); some of the real
     * ones are termite workers. The headcount stays.
     */
    @GameTest(template = "arena", timeoutTicks = 1600, skyAccess = true)
    public static void aBigTermiteColonyShowsNoMoreThanTheCap(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        int[] counted = {0};
        TermiteScenes.colony(helper, List.of(), colony -> {
            helper.assertTrue(colony != null, "no termite colony");
            digNestAtOnce(level, colony);
            TestClock.still(helper, 12.0); // midday: the foragers stay in
            colony.population().setOnForTests(true);
            colony.population().setViewersForTests(List.of(Vec3.atCenterOf(helper.absolutePos(new BlockPos(MIDDLE + 20, SURFACE + 2, MIDDLE)))));
            long now = level.getGameTime();
            colony.population().addNewMembers(Caste.WORKER, now - 100000, 200);
            colony.population().addNewMembers(TermiteSoldierEntity.Rank.MINOR.caste(), now, 15);
            colony.population().addNewMembers(TermiteSoldierEntity.Rank.MAJOR.caste(), now, 5);
            counted[0] = colony.getMemberCount();
        });
        helper.onEachTick(() -> {
            Colony colony = TermiteMoundTests.colony(helper);
            if (colony != null && counted[0] > 0) {
                int real = real(helper, colony).size();
                helper.assertTrue(real <= colony.profile().colony().realCap(), real + " real termites, more than the cap");
            }
        });
        helper.runAfterDelay(1500, () -> {
            Colony colony = TermiteMoundTests.colony(helper);
            List<AbstractAntEntity> real = real(helper, colony);
            SavannaMod.LOGGER.info("[population-test] big termite colony: {} | {}", colony.population().describe(level), colony.part(SavannaParts.SOLDIERS).orElseThrow().describe(level));
            long workers = real.stream().filter(mob -> mob instanceof TermiteWorkerEntity).count();
            for (TermiteSoldierEntity.Rank rank : TermiteSoldierEntity.Rank.values()) {
                long soldiers = real.stream().filter(mob -> mob instanceof TermiteSoldierEntity s && s.getRank() == rank).count();
                int posts = colony.part(SavannaParts.SOLDIERS).orElseThrow().posts(level, rank).size();
                helper.assertTrue(soldiers <= posts, soldiers + " real " + rank + " soldiers for " + posts + " posts");
            }
            helper.assertTrue(workers >= 20, "only " + workers + " real termite workers came out: " + colony.population().describe(level));
            int inside = colony.population().inside(Caste.WORKER);
            helper.assertTrue(colony.getCount(Caste.WORKER) == inside + workers, "the headcount " + colony.getCount(Caste.WORKER)
                    + " is not the " + inside + " inside and the " + workers + " real workers");
            helper.succeed();
        });
    }

    // --- the shared brain's rules, on a termite colony (the harvester's tests until 2026-11-23) -----------------------

    /** A termite colony with its nest dug at once, no hunger, the brain on and nobody watching, at a still midday (the foragers stay in). */
    private static void dugNest(GameTestHelper helper, java.util.function.Consumer<Colony> then) {
        TermiteScenes.colony(helper, List.of(), colony -> {
            helper.assertTrue(colony != null, "no termite colony");
            digNestAtOnce(helper.getLevel(), colony);
            TestClock.still(helper, 12.0);
            colony.setHungerOn(false);
            colony.population().setOnForTests(true);
            colony.population().setViewersForTests(List.of());
            then.accept(colony);
        });
    }

    /**
     * With a small crew (10, set for the test) and nobody near, 10 real workers come out of the 40 in the numbers, two a
     * second, and the headcount stays 40. A player near (eyes 20 blocks off, above ground): all 40 come out (fewer than
     * the cap of 50). The player gone: they go back in down to the crew again. Then the species' own crew (the whole cap,
     * the user's decision: a loaded colony works as before the brain): all 40 come out with nobody near. Nothing is lost.
     */
    @GameTest(template = "arena", timeoutTicks = 3000, skyAccess = true)
    public static void aCrewWorksWhileNobodyIsNearAndMoreComeOutWhenAPlayerIs(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Colony[] found = {null};
        long[] start = {-1};
        dugNest(helper, colony -> {
            colony.population().setCrewForTests(10);
            colony.population().addNewMembers(Caste.WORKER, level.getGameTime(), 40);
            found[0] = colony;
            start[0] = helper.getTick();
        });
        boolean[] done = new boolean[4];
        helper.onEachTick(() -> {
            Colony colony = found[0];
            if (colony == null) {
                return;
            }
            long since = helper.getTick() - start[0];
            int real = (int) real(helper, colony).stream().filter(mob -> mob instanceof TermiteWorkerEntity).count();
            if (!done[0] && since >= 250) {
                done[0] = true;
                SavannaMod.LOGGER.info("[population-test] nobody near: {}", colony.population().describe(level));
                helper.assertTrue(real == 10, "with nobody near the crew should be out: " + real + " real, " + colony.population().describe(level));
                helper.assertTrue(colony.getCount(Caste.WORKER) == 40 && colony.population().inside(Caste.WORKER) == 30,
                        "40 workers, 30 inside expected: " + colony.getCount(Caste.WORKER) + ", " + colony.population().inside(Caste.WORKER));
                colony.population().setViewersForTests(List.of(Vec3.atCenterOf(helper.absolutePos(new BlockPos(MIDDLE + 20, SURFACE + 2, MIDDLE)))));
            } else if (!done[1] && since >= 990) {
                done[1] = true;
                SavannaMod.LOGGER.info("[population-test] a player near: {}", colony.population().describe(level));
                helper.assertTrue(real == 40 && colony.population().inside(Caste.WORKER) == 0,
                        "with a player near all 40 should be out: " + real + " real, " + colony.population().describe(level));
                colony.population().setViewersForTests(List.of());
            } else if (!done[2] && since >= 2290) {
                done[2] = true;
                SavannaMod.LOGGER.info("[population-test] the player gone: {}", colony.population().describe(level));
                helper.assertTrue(real == 10, "the player gone, back to the crew expected: " + real + " real, " + colony.population().describe(level));
                helper.assertTrue(colony.getCount(Caste.WORKER) == 40 && colony.population().inside(Caste.WORKER) + real == 40,
                        "nobody should be lost: " + colony.getCount(Caste.WORKER) + " counted, " + colony.population().inside(Caste.WORKER)
                                + " inside, " + real + " real");
                colony.population().setCrewForTests(null);
            } else if (!done[3] && since >= 2790) {
                done[3] = true;
                SavannaMod.LOGGER.info("[population-test] the species' crew, nobody near: {}", colony.population().describe(level));
                helper.assertTrue(real == 40 && colony.population().inside(Caste.WORKER) == 0 && colony.getCount(Caste.WORKER) == 40,
                        "with the species' crew all 40 should be out with nobody near: " + real + " real, " + colony.population().describe(level));
                helper.succeed();
            }
        });
    }

    /**
     * Insects come out only where no player can see: a player's eyes in the middle of the nest's first room and one up
     * on the surface. Every new real worker must appear out of both players' sight.
     */
    @GameTest(template = "arena", timeoutTicks = 900, skyAccess = true)
    public static void insectsComeOutOnlyWhereNoPlayerCanSee(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        java.util.Set<java.util.UUID> seen = new java.util.HashSet<>();
        List<Vec3> eyes = new java.util.ArrayList<>();
        int[] cameOut = {0};
        Colony[] found = {null};
        long[] start = {-1};
        dugNest(helper, colony -> {
            com.antcolonies.colony.NestPlan.Chamber first = colony.nest().getPlannedChambers(level).get(0);
            eyes.add(Vec3.atCenterOf(first.center()));
            eyes.add(Vec3.atCenterOf(helper.absolutePos(new BlockPos(MIDDLE + 3, SURFACE + 1, MIDDLE + 3))));
            colony.population().setViewersForTests(eyes);
            colony.population().addNewMembers(Caste.WORKER, level.getGameTime(), 20);
            found[0] = colony;
            start[0] = helper.getTick();
        });
        helper.onEachTick(() -> {
            Colony colony = found[0];
            if (colony == null) {
                return;
            }
            for (AbstractAntEntity mob : real(helper, colony)) {
                if (mob instanceof TermiteWorkerEntity && seen.add(mob.getUUID())) {
                    cameOut[0]++;
                    helper.assertTrue(com.antcolonies.colony.Population.outOfSight(level, mob.position().add(0, 0.2, 0), eyes),
                            "a worker came out where a player can see it, at " + mob.blockPosition().toShortString());
                }
            }
            if (helper.getTick() - start[0] >= 700) {
                SavannaMod.LOGGER.info("[population-test] {} came out unseen", cameOut[0]);
                helper.assertTrue(cameOut[0] >= 10, "only " + cameOut[0] + " came out");
                helper.succeed();
            }
        });
    }

    /**
     * Workers in the numbers grow old and die like real ones: 20 grew up longer ago than any worker lives, 10 not long
     * ago. Within a few seconds the 20 are dead (the headcount drops to 10), the 10 live on. And the numbers with their
     * ages are saved with the colony.
     */
    @GameTest(template = "arena", timeoutTicks = 500, skyAccess = true)
    public static void workersInTheNumbersDieOfOldAgeAndAreSaved(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Colony[] found = {null};
        long[] start = {-1};
        dugNest(helper, colony -> {
            colony.population().setOnForTests(false); // only the numbers, no swapping
            long lifespan = colony.profile().worker().lifespanTicks();
            helper.assertTrue(lifespan > 0, "termite workers should die of old age");
            colony.population().addNewMembers(Caste.WORKER, level.getGameTime() - Math.round(lifespan * 1.2), 20);
            colony.population().addNewMembers(Caste.WORKER, level.getGameTime() - 2400, 10);
            Colony copy = Colony.load(colony.save());
            helper.assertTrue(copy.population().inside(Caste.WORKER) == 30 && copy.getCount(Caste.WORKER) == 30,
                    "after a reload the numbers are " + copy.population().inside(Caste.WORKER));
            found[0] = colony;
            start[0] = helper.getTick();
        });
        helper.onEachTick(() -> {
            Colony colony = found[0];
            if (colony != null && helper.getTick() - start[0] >= 110) {
                helper.assertTrue(colony.getCount(Caste.WORKER) == 10 && colony.population().inside(Caste.WORKER) == 10,
                        "the 20 old workers should have died: " + colony.getCount(Caste.WORKER) + " counted, "
                                + colony.population().inside(Caste.WORKER) + " inside");
                helper.succeed();
            }
        });
    }

    /**
     * A nymph that has eaten its fill grows into a worker in the numbers when the colony has all the real workers it
     * wants (a crew of 10, set for the test, nobody near) and nobody can see it; with the brain off it comes out as a
     * real worker as before.
     */
    @GameTest(template = "arena", timeoutTicks = 700, skyAccess = true)
    public static void aYoungOneGrowsUpIntoTheNumbersWhenNoMoreRealOnesAreWanted(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Colony[] found = {null};
        long[] start = {-1};
        dugNest(helper, colony -> {
            colony.population().setCrewForTests(10);
            colony.population().addNewMembers(Caste.WORKER, level.getGameTime(), 12);
            found[0] = colony;
            start[0] = helper.getTick();
        });
        helper.onEachTick(() -> {
            Colony colony = found[0];
            if (colony == null || helper.getTick() - start[0] < 290) {
                return;
            }
            java.util.function.IntSupplier realWorkers = () -> (int) real(helper, colony).stream().filter(mob -> mob instanceof TermiteWorkerEntity).count();
            helper.assertTrue(realWorkers.getAsInt() == 10, "the crew is not out: " + colony.population().describe(level));
            BlockPos spot = java.util.Objects.requireNonNull(colony.brood().pickEggSpot(level, level.getRandom()), "no room for a nymph");
            com.antcolonies.entity.AntLarvaEntity larva = colony.brood().spawnLarva(level, spot.getX() + 0.5, spot.getY(), spot.getZ() + 0.5);
            int before = realWorkers.getAsInt();
            helper.assertTrue(colony.brood().hatchLarva(level, larva), "the nymph did not grow up");
            helper.assertTrue(colony.getCount(Caste.WORKER) == 13 && colony.population().inside(Caste.WORKER) == 3
                    && realWorkers.getAsInt() == before, "the new worker should be one of the numbers: " + colony.population().describe(level));
            colony.population().setOnForTests(false);
            com.antcolonies.entity.AntLarvaEntity second = colony.brood().spawnLarva(level, spot.getX() + 0.5, spot.getY(), spot.getZ() + 0.5);
            helper.assertTrue(colony.brood().hatchLarva(level, second), "the second nymph did not grow up");
            helper.assertTrue(realWorkers.getAsInt() == before + 1 && colony.getCount(Caste.WORKER) == 14,
                    "with the brain off it should come out real: " + realWorkers.getAsInt() + " real");
            helper.succeed();
        });
    }

    /**
     * docs/BUGS.md 95: the game crashed when a worker put forage on a comb whose floor was gone (dug away by a block
     * change that told nobody): the new layer's block update took the comb next to it away, which took this one away
     * too, and the squelch read the comb's height off air. Now a comb with no floor takes no forage, and nothing crashes.
     */
    private static void combWithNoFloorTakesNoForage(GameTestHelper helper, net.minecraft.server.level.ServerLevel level,
            com.antcolonies.colony.Colony colony) {
        com.antcolonies.savanna.block.FungusCombBlock combBlock = com.antcolonies.savanna.registry.SavannaBlocks.FUNGUS_COMB.get();
        java.util.Set<BlockPos> young = colony.brood().getBroodCells(level);
        BlockPos a = null;
        BlockPos b = null;
        for (BlockPos cell : colony.nest().getGardenCells(level)) {
            if (young.contains(cell) || !level.getBlockState(cell.below()).isFaceSturdy(level, cell.below(), net.minecraft.core.Direction.UP)) {
                continue;
            }
            for (net.minecraft.core.Direction side : net.minecraft.core.Direction.Plane.HORIZONTAL) {
                BlockPos next = cell.relative(side);
                var there = level.getBlockState(next);
                if (!young.contains(next) && (there.isAir() || there.is(combBlock))
                        && level.getBlockState(next.below()).isFaceSturdy(level, next.below(), net.minecraft.core.Direction.UP)) {
                    a = cell;
                    b = next;
                    break;
                }
            }
            if (a != null) {
                break;
            }
        }
        helper.assertTrue(a != null, "no two garden cells side by side to check a comb with no floor");
        int quiet = net.minecraft.world.level.block.Block.UPDATE_CLIENTS; // (a change that tells no neighbour, as some building does)
        var oneLayer = combBlock.defaultBlockState().setValue(com.antcolonies.block.SeedPileBlock.LAYERS, 1);
        var wasA = level.getBlockState(a);
        var wasB = level.getBlockState(b);
        var floorA = level.getBlockState(a.below());
        var floorB = level.getBlockState(b.below());
        level.setBlock(a, oneLayer, quiet);
        level.setBlock(b, oneLayer, quiet);
        level.setBlock(a.below(), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), quiet);
        level.setBlock(b.below(), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), quiet);
        int food = colony.food().getFood();
        boolean put = colony.food().depositSeed(level, a); // (crashed the game before the fix)
        helper.assertTrue(!put, "forage was put on a comb with no floor under it at " + a);
        helper.assertTrue(colony.food().getFood() == food, "forage counted into the store though nothing was put down");
        helper.assertTrue(!colony.food().foodSpots(level, level.getRandom()).contains(a), "a comb with no floor is still offered as a place for forage");
        level.setBlock(a.below(), floorA, quiet);
        level.setBlock(b.below(), floorB, quiet);
        level.setBlock(a, wasA, quiet);
        level.setBlock(b, wasB, quiet);
    }
}
