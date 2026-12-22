package com.antcolonies.savanna.gametest;

import com.antcolonies.gametest.TestIsolation;
import com.antcolonies.gametest.TestClock;
import com.antcolonies.gametest.TestScenes;
import static com.antcolonies.savanna.gametest.TermiteMoundTests.MIDDLE;
import static com.antcolonies.savanna.gametest.TermiteMoundTests.SURFACE;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import com.antcolonies.colony.Caste;
import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.block.FungusCombBlock;
import com.antcolonies.block.SeedPileBlock;
import com.antcolonies.colony.Colony;
import com.antcolonies.savanna.colony.SavannaParts;
import com.antcolonies.colony.NestPlan;
import com.antcolonies.savanna.colony.Soldiers;
import com.antcolonies.entity.AntEggEntity;
import com.antcolonies.entity.AntLarvaEntity;
import com.antcolonies.savanna.entity.TermiteSoldierEntity;
import com.antcolonies.savanna.entity.TermiteSoldierEntity.Rank;
import com.antcolonies.savanna.entity.TermiteWorkerEntity;
import com.antcolonies.savanna.registry.SavannaBlocks;
import com.antcolonies.savanna.registry.SavannaEntities;

import com.antcolonies.savanna.species.SavannaNumbers;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import org.jetbrains.annotations.Nullable;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Termite soldiers (M7 step 6a): nymphs grow into minor and major soldiers when the colony is short of them, nurses
 * feed the soldiers fungus nodules, the soldiers stand guard inside the nest (majors at both ends of the royal chamber's
 * tunnel, minors in the foraging tunnels), they drum standing still, and they do not fit the termites'
 * tunnels.
 */
@GameTestHolder(SavannaMod.MODID)
@PrefixGameTestTemplate(false)
public class TermiteSoldierTests {
    /**
     * Soldiers on demand. A colony of 10 workers wants one minor: the first nymph to hatch grows into a minor (with the
     * minor's meal), the next into a worker. At 20 workers (as many as it may have) it wants 2 minors and a major: the
     * next nymphs grow into a minor and a major (the major's bigger meal), then a worker. A nymph keeps what it grows
     * into after a reload. Fed their meals, the minor and the major nymphs grow into a minor and a major soldier of the
     * colony. A worker nymph that has eaten its fill while the colony has all the workers it may have grows into a
     * soldier instead once the colony is short of one (it then eats the soldier's meal first).
     */
    @GameTest(template = "arena", timeoutTicks = 400)
    public static void nymphsGrowIntoSoldiersWhenTheColonyNeedsThem(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        TestScenes.deepGround(helper);
        helper.spawn(SavannaEntities.TERMITE_QUEEN.get(), MIDDLE, SURFACE, MIDDLE);
        AntLarvaEntity[] nymphs = new AntLarvaEntity[5];
        helper.runAfterDelay(5, () -> {
            Colony colony = TermiteMoundTests.colony(helper);
            helper.assertTrue(colony != null, "no termite colony");
            var numbers = colony.profile().section(SavannaNumbers.SOLDIERS).orElseThrow();
            int workerMeal = colony.profile().brood().larvaMeal();
            colony.setCount(Caste.WORKER, 10);
            nymphs[0] = hatch(helper, colony, 0);
            nymphs[1] = hatch(helper, colony, 1);
            helper.assertTrue(rank(colony, nymphs[0]) == Rank.MINOR, "with 10 workers the first nymph should grow into a minor: "
                    + rank(colony, nymphs[0]));
            helper.assertTrue(nymphs[0].getMeal() == numbers.minorMeal(), "the minor nymph's meal is " + nymphs[0].getMeal());
            helper.assertTrue(rank(colony, nymphs[1]) == null && nymphs[1].getMeal() == workerMeal, "the second nymph should grow into a worker");
            colony.setCount(Caste.WORKER, 20); // 2 minors and 1 major wanted
            nymphs[2] = hatch(helper, colony, 2);
            nymphs[3] = hatch(helper, colony, 3);
            nymphs[4] = hatch(helper, colony, 4);
            helper.assertTrue(rank(colony, nymphs[2]) == Rank.MINOR, "the second minor: " + rank(colony, nymphs[2]));
            helper.assertTrue(rank(colony, nymphs[3]) == Rank.MAJOR && nymphs[3].getMeal() == numbers.majorMeal(),
                    "the major: " + rank(colony, nymphs[3]) + ", meal " + nymphs[3].getMeal());
            helper.assertTrue(rank(colony, nymphs[4]) == null, "with every soldier on its way the next nymph grows into a worker");
            // Saved and read back, the major nymph is still one.
            AntLarvaEntity copy = new AntLarvaEntity(SavannaEntities.TERMITE_NYMPH.get(), level);
            copy.load(nymphs[3].saveWithoutId(new CompoundTag()));
            helper.assertTrue(rank(colony, copy) == Rank.MAJOR, "after a reload the major nymph is a " + rank(colony, copy));
            // Apex step 10: the young body keeps only the caste's number, synced and saved as before (2 a major, under
            // "soldier"), so the renderer draws its big head and an old world's soldier nymphs load as they were.
            CompoundTag saved = nymphs[3].saveWithoutId(new CompoundTag());
            helper.assertTrue(copy.getGrowsIntoNumber() == 2 && saved.getByte("soldier") == 2 && nymphs[0].getGrowsIntoNumber() == 1
                    && nymphs[1].getGrowsIntoNumber() == 0, "caste numbers: major " + copy.getGrowsIntoNumber() + ", saved "
                    + saved.getByte("soldier") + ", minor " + nymphs[0].getGrowsIntoNumber() + ", worker " + nymphs[1].getGrowsIntoNumber());
            CompoundTag old = nymphs[1].saveWithoutId(new CompoundTag());
            old.putByte("soldier", (byte) 1); // a minor nymph as saved before step 10
            AntLarvaEntity oldCopy = new AntLarvaEntity(SavannaEntities.TERMITE_NYMPH.get(), level);
            oldCopy.load(old);
            helper.assertTrue(rank(colony, oldCopy) == Rank.MINOR, "an old save's minor nymph loads as a " + rank(colony, oldCopy));
            // Fed their meals: they grow up.
            nymphs[0].setFed(nymphs[0].getMeal());
            nymphs[3].setFed(nymphs[3].getMeal());
        });
        helper.runAfterDelay(60, () -> {
            Colony colony = TermiteMoundTests.colony(helper);
            helper.assertTrue(!nymphs[0].isAlive() && !nymphs[3].isAlive(), "the fed soldier nymphs did not grow up");
            List<TermiteSoldierEntity> soldiers = colony.part(SavannaParts.SOLDIERS).orElseThrow().getSoldiers(level);
            helper.assertTrue(soldiers.stream().filter(s -> s.getRank() == Rank.MINOR).count() == 1
                    && soldiers.stream().filter(s -> s.getRank() == Rank.MAJOR).count() == 1, "expected a minor and a major soldier, found "
                    + soldiers.stream().map(TermiteSoldierEntity::getRank).toList());
            helper.assertTrue(colony.part(SavannaParts.SOLDIERS).orElseThrow().count(Rank.MINOR) == 1 && colony.part(SavannaParts.SOLDIERS).orElseThrow().count(Rank.MAJOR) == 1,
                    "the colony counts " + colony.part(SavannaParts.SOLDIERS).orElseThrow().describe(level));
            // The colony now has all the workers it may have (and wants more soldiers at that size): the worker nymph
            // that has eaten its fill cannot grow into a worker, so it grows into a soldier instead.
            colony.setCount(Caste.WORKER, colony.profile().colony().maxWorkers());
            nymphs[1].setFed(nymphs[1].getMeal());
        });
        helper.runAfterDelay(100, () -> {
            Colony colony = TermiteMoundTests.colony(helper);
            helper.assertTrue(nymphs[1].isAlive() && rank(colony, nymphs[1]) == Rank.MINOR, "the full worker nymph at the worker limit should now grow into a minor: "
                    + rank(colony, nymphs[1]));
            helper.assertTrue(!nymphs[1].isFull() && nymphs[1].getMeal() == colony.profile().section(SavannaNumbers.SOLDIERS).orElseThrow().minorMeal(),
                    "it should eat the minor's meal first");
            helper.succeed();
        });
    }

    /** The soldier rank a nymph grows into, asked of its colony (null: a worker). */
    @Nullable
    private static Rank rank(Colony colony, AntLarvaEntity nymph) {
        return Rank.byCaste(nymph.getGrowsInto(colony));
    }

    /** An egg of the colony laid next to the queen and hatched at once; the new nymph. */
    private static AntLarvaEntity hatch(GameTestHelper helper, Colony colony, int index) {
        ServerLevel level = helper.getLevel();
        BlockPos spot = helper.absolutePos(new BlockPos(MIDDLE - 4 + index * 2, SURFACE, MIDDLE + 4));
        AntEggEntity egg = colony.brood().spawnEgg(level, spot.getX() + 0.5, spot.getY(), spot.getZ() + 0.5);
        helper.assertTrue(colony.brood().hatchEgg(level, egg), "the egg did not hatch");
        return colony.brood().getLarvae(level).stream().filter(nymph -> nymph.blockPosition().equals(spot)).findFirst()
                .orElseThrow(() -> new AssertionError("no nymph at " + spot));
    }

    /**
     * Soldiers stand guard. A colony with a royal chamber, a garden with fungus comb and nodules, and both foraging
     * tunnels dug out (by day, three young workers: one of them the nurse). Two majors and a minor are put in the royal
     * chamber. The majors walk to the first two majors' posts (both ends of the royal chamber's tunnel: its doorway, and
     * the way in from the shaft),
     * the minor to a post in a foraging tunnel, and each stands there facing out. One major is hungry: a nurse brings it
     * a nodule (it holds still for her).
     */
    @GameTest(template = "arena", timeoutTicks = 6000, skyAccess = true)
    public static void soldiersStandGuardAndANurseFeedsAHungrySoldier(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        level.getServer().tickRateManager().setTickRate(2000.0F);
        TermiteScenes.start(helper, TermiteScenes.spots(3, i -> new BlockPos(MIDDLE - 2 + i, SURFACE, MIDDLE - 2)), false);
        List<TermiteSoldierEntity> soldiers = new ArrayList<>();
        long[] hungrySince = {-1};
        int[] guarding = {0};
        // (the alarm rework, step 2: no statues; the cells each soldier was seen in while on its beat)
        java.util.Map<java.util.UUID, Set<BlockPos>> walked = new java.util.HashMap<>();
        helper.runAfterDelay(10, () -> {
            Colony colony = TermiteMoundTests.colony(helper);
            helper.assertTrue(colony != null && !colony.isFounding(), "no termite colony with workers");
            TestClock.still(helper, 12.0); // midday: everybody stays in
            for (TermiteWorkerEntity worker : TestIsolation.insectsOf(helper, TermiteWorkerEntity.class)) {
                worker.setGrownUpAt(level.getGameTime()); // young: the colony's nurse is one of them
            }
            TermiteScenes.digNestAtOnce(level, colony);
            NestPlan.Chamber garden = colony.nest().getGardens(level).get(0);
            for (int i = 0; i < 3; i++) {
                level.setBlock(garden.room().get(garden.room().size() - 1 - i), SavannaBlocks.FUNGUS_COMB.get().defaultBlockState()
                        .setValue(SeedPileBlock.LAYERS, 2).setValue(FungusCombBlock.NODULES, FungusCombBlock.MAX_NODULES), 3);
            }
            List<BlockPos> room = colony.nest().getHomeChamber(level).room();
            soldiers.add(put(level, SavannaEntities.TERMITE_MAJOR_SOLDIER.get(), room.get(0)));
            soldiers.add(put(level, SavannaEntities.TERMITE_MAJOR_SOLDIER.get(), room.get(1)));
            soldiers.add(put(level, SavannaEntities.TERMITE_MINOR_SOLDIER.get(), room.get(2)));
        });
        helper.runAfterDelay(40, () -> {
            // Joined, and the first major has gone without food for longer than a day.
            Colony colony = TermiteMoundTests.colony(helper);
            helper.assertTrue(colony != null, "no termite colony");
            for (TermiteSoldierEntity soldier : soldiers) {
                helper.assertTrue(colony.getId().equals(soldier.getColonyId()), "a soldier did not join the colony");
            }
            hungrySince[0] = level.getGameTime();
            soldiers.get(0).setLastFed(hungrySince[0] - colony.profile().section(SavannaNumbers.SOLDIERS).orElseThrow().mealIntervalTicks() - 100);
            helper.assertTrue(soldiers.get(0).wantsFood(), "the major is not hungry");
        });
        helper.onEachTick(() -> {
            Colony colony = TermiteMoundTests.colony(helper);
            if (colony == null || soldiers.size() < 3 || hungrySince[0] < 0) {
                return;
            }
            guarding[0] = allAtTheirPosts(level, colony, soldiers) == null ? guarding[0] + 1 : 0;
            if (guarding[0] > 0) {
                soldiers.forEach(soldier -> walked.computeIfAbsent(soldier.getUUID(), id -> new HashSet<>()).add(soldier.blockPosition()));
            }
            if (helper.getTick() % 500 == 0) {
                SavannaMod.LOGGER.info("[soldier-test] tick {}: {}; {}; hungry major fed at {}", helper.getTick(),
                        allAtTheirPosts(level, colony, soldiers), colony.part(SavannaParts.SOLDIERS).orElseThrow().describe(level), soldiers.get(0).getLastFed());
            }
        });
        helper.succeedWhen(() -> {
            Colony colony = TermiteMoundTests.colony(helper);
            helper.assertTrue(hungrySince[0] >= 0, "not started");
            helper.assertTrue(soldiers.get(0).getLastFed() >= hungrySince[0] && !soldiers.get(0).wantsFood(),
                    "no nurse has fed the hungry major yet (nodules " + colony.part(SavannaParts.FUNGUS_GARDEN).orElseThrow().available(level) + ")");
            String wrong = allAtTheirPosts(level, colony, soldiers);
            helper.assertTrue(wrong == null, wrong);
            helper.assertTrue(guarding[0] >= 60, "the soldiers have been on their beats for only " + guarding[0] + " ticks");
            for (TermiteSoldierEntity soldier : soldiers) {
                helper.assertTrue(walked.getOrDefault(soldier.getUUID(), Set.of()).size() >= 2, "the " + soldier.getRank() + " soldier at "
                        + soldier.blockPosition().toShortString() + " has not walked its beat yet (it stands like a statue)");
            }
            SavannaMod.LOGGER.info("[soldier-test] all at their posts at tick {}: {} (major posts {}, minor posts {}); hungry major fed at {}",
                    helper.getTick(), soldiers.stream().map(s -> s.getRank() + " " + s.blockPosition().toShortString()).toList(),
                    colony.part(SavannaParts.SOLDIERS).orElseThrow().posts(level, Rank.MAJOR), colony.part(SavannaParts.SOLDIERS).orElseThrow().posts(level, Rank.MINOR), soldiers.get(0).getLastFed());
        });
    }

    /** A soldier of this kind put at the middle of this cell (it joins the nearest termite colony). */
    static TermiteSoldierEntity put(ServerLevel level, EntityType<TermiteSoldierEntity> type, BlockPos cell) {
        TermiteSoldierEntity soldier = type.create(level);
        soldier.moveTo(cell.getX() + 0.5, cell.getY(), cell.getZ() + 0.5, 0.0F, 0.0F);
        level.addFreshEntity(soldier);
        return soldier;
    }

    /**
     * Null if the two majors hold the first two majors' beats and the minor a minor's beat, each on the floor within
     * its beat's reach of the beat's middle (the alarm rework, step 2: a soldier walks its beat, it no longer stands in
     * one cell facing one way); otherwise what is wrong.
     */
    private static String allAtTheirPosts(ServerLevel level, Colony colony, List<TermiteSoldierEntity> soldiers) {
        Soldiers part = colony.part(SavannaParts.SOLDIERS).orElseThrow();
        List<Soldiers.Post> majorPosts = part.posts(level, Rank.MAJOR);
        List<Soldiers.Post> minorPosts = part.posts(level, Rank.MINOR);
        if (majorPosts.size() < 3 || minorPosts.size() < 2) {
            return "posts missing: majors " + majorPosts + ", minors " + minorPosts;
        }
        Set<BlockPos> wanted = new HashSet<>(List.of(majorPosts.get(0).cell(), majorPosts.get(1).cell()));
        Set<BlockPos> majorsAt = new HashSet<>();
        for (TermiteSoldierEntity soldier : soldiers) {
            Soldiers.Post post = part.beatOf(level, soldier);
            String wrong = offItsBeat(soldier, post);
            if (wrong != null) {
                return wrong;
            }
            if (soldier.getRank() == Rank.MAJOR) {
                majorsAt.add(post.cell());
            }
        }
        return majorsAt.equals(wanted) ? null : "the majors hold the beats at " + majorsAt + ", expected " + wanted;
    }

    /** Null if the soldier is on this beat (its own): on a floor within the beat's reach of its middle; otherwise what is wrong. */
    static String offItsBeat(TermiteSoldierEntity soldier, Soldiers.Post post) {
        if (post == null) {
            return soldier.getRank() + " soldier at " + soldier.blockPosition().toShortString() + " holds no beat";
        }
        int reach = Soldiers.beatReach(post.kind());
        BlockPos at = soldier.blockPosition();
        if (soldier.isClimbing() || Math.abs(at.getX() - post.cell().getX()) > reach || Math.abs(at.getZ() - post.cell().getZ()) > reach
                || Math.abs(at.getY() - post.cell().getY()) > 1) {
            return soldier.getRank() + " soldier at " + at.toShortString() + (soldier.isClimbing() ? " (climbing)" : "") + " is not on its beat ("
                    + post.kind() + " round " + post.cell().toShortString() + ")";
        }
        return null;
    }

    /** Digs the termite colony's shaft, royal chamber, first garden room and foraging tunnels out at once. */
    /**
     * This way, or the opposite one if it points north or west: toward the open middle of the 65 x 65 arena (the old
     * arena is its north-west corner). Food put 11 blocks out from a hole the other way lay outside the arena (a finder
     * put down there suffocated in the arena's barrier wall, the test failing now and then, 2026-10-14).
     */
    static net.minecraft.core.Direction intoArena(net.minecraft.core.Direction way) {
        return way == net.minecraft.core.Direction.NORTH || way == net.minecraft.core.Direction.WEST ? way.getOpposite() : way;
    }

    /**
     * The minors out at foraging time (step 6b). A colony with its royal chamber, a garden and both foraging tunnels dug
     * out, both holes open, and the entrance in the middle closed with stone (so the foragers go out by the holes). Five
     * old workers (mostly foragers) and five minors. A hay bale lies 11 blocks from the first hole, along the ground at a
     * right angle to its tunnel. At night the foragers cut at the hay; the minors come out: one stands beside the
     * first hole, three line the trail from it to the hay (every 3 blocks, on both sides, right beside it), and one
     * stands beside the second hole (nobody's trail), each facing out. Then the night is over (4:00, before dawn): the
     * minors stay at their posts while any worker is still outside, and go in only after the last one; once everybody
     * is in, both holes are plugged. On the test clock (roadmap 3a): midday at first, then the night from 20:00 runs at
     * real speed (8000 ticks to 4:00, the old limit for getting to their posts); once the minors have stood guard while a forager is at the hay, the clock skips on to 4:00 (as if
     * slept through), so the night ends with a forager out (on a real night the five foragers were sometimes all home
     * by 4:00, and then nothing tells whether the minors go in last).
     */
    @GameTest(template = "arena", timeoutTicks = 12000, skyAccess = true)
    public static void minorsGuardTheHolesAndLineTheForagersTrailThenGoInLast(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        level.getServer().tickRateManager().setTickRate(2000.0F);
        List<TermiteSoldierEntity> minors = new ArrayList<>();
        BlockPos[] trail = new BlockPos[2]; // the first hole's mouth, the hay
        int[] phase = {0}; // 0 setting up, 1 night, 2 day, 3 everybody in
        long[] at = {0, -1, -1, -1}; // since when all guard outside, when the day began, last tick a worker was out, first tick a minor was in
        boolean[] stoodGuard = {false};
        Set<Long> seenOut = new HashSet<>(); // (BUGS 75: logged once a second per worker)
        TestClock[] clock = {TestClock.still(helper, 12.0)}; // midday: setting up
        TermiteScenes.colony(helper, TermiteScenes.spots(5, i -> new BlockPos(MIDDLE - 2 + i, SURFACE, MIDDLE - 2)), colony -> {
            helper.assertTrue(colony != null && !colony.isFounding(), "no termite colony with workers");
            long old = level.getGameTime() - colony.profile().worker().builderUntilTicks() - 1000;
            for (TermiteWorkerEntity worker : TestIsolation.insectsOf(helper, TermiteWorkerEntity.class)) {
                worker.setGrownUpAt(old); // old workers: foragers first
            }
            TermiteScenes.digNestAtOnce(level, colony);
            level.setBlock(colony.nest().getEntrance(), Blocks.STONE.defaultBlockState(), 3);
            List<NestPlan.ForagingTunnel> tunnels = colony.nest().getForagingTunnels(level);
            helper.assertTrue(tunnels.size() == 2, "the nest has " + tunnels.size() + " foraging tunnels");
            for (NestPlan.ForagingTunnel tunnel : tunnels) {
                level.setBlock(tunnel.hole(), Blocks.AIR.defaultBlockState(), 3);
            }
            trail[0] = tunnels.get(0).hole().above();
            trail[1] = trail[0].relative(intoArena(tunnels.get(0).side().getClockWise()), 11);
            colony.foodMap().knowForTests(trail[1]); // (finding it is tested in TermiteFoodTests)
            level.setBlock(trail[1], Blocks.HAY_BLOCK.defaultBlockState(), 3);
            // (On the plant list before the night's hole is picked, 2 s from now: the list is renewed only every 5 s, and
            // since review R5-61 the foragers go only round the night's holes, so the turn must go to the hole by the hay.)
            colony.food().rescanPlantsSoon();
            List<BlockPos> room = colony.nest().getHomeChamber(level).room();
            for (int i = 0; i < 5; i++) {
                minors.add(put(level, SavannaEntities.TERMITE_MINOR_SOLDIER.get(), room.get(i)));
            }
        });
        helper.runAfterDelay(40, () -> {
            Colony colony = TermiteMoundTests.colony(helper);
            helper.assertTrue(colony != null, "no termite colony");
            clock[0] = TestClock.moving(helper, 20.0); // night
            phase[0] = 1;
        });
        helper.onEachTick(() -> {
            Colony colony = TermiteMoundTests.colony(helper);
            if (colony == null || phase[0] == 0) {
                return;
            }
            long tick = helper.getTick();
            if (phase[0] == 1) {
                String wrong = minorsOnTheirPostsOutside(level, colony, minors, trail);
                at[0] = wrong == null ? (at[0] == 0 ? tick : at[0]) : 0;
                if (tick % 500 == 0) {
                    SavannaMod.LOGGER.info("[sentry-test] tick {}: {}; {}", tick, wrong, colony.part(SavannaParts.SOLDIERS).orElseThrow().describe(level));
                }
                // They stand guard a while, while a forager is out at the hay; then the night ends (4:00).
                boolean foragerAtTheHay = !level.getEntitiesOfClass(TermiteWorkerEntity.class, new AABB(trail[1]).inflate(2),
                        worker -> colony.getId().equals(worker.getColonyId())).isEmpty();
                if (!stoodGuard[0] && wrong == null && tick - at[0] >= 40 && foragerAtTheHay) {
                    SavannaMod.LOGGER.info("[sentry-test] tick {} ({}): the minors stand guard outside {}; {}", tick, clock[0].describe(),
                            minors.stream().map(m -> m.blockPosition().toShortString()).toList(), colony.part(SavannaParts.SOLDIERS).orElseThrow().describe(level));
                    stoodGuard[0] = true;
                    clock[0].skipTo(colony, TestClock.Phase.BEFORE_DAWN);
                }
                if (clock[0].phase(colony) == TestClock.Phase.BEFORE_DAWN) {
                    helper.assertTrue(stoodGuard[0], "by the end of the night the minors had not all stood guard outside while a forager was at the hay: " + wrong);
                    SavannaMod.LOGGER.info("[sentry-test] tick {}: the night is over ({})", tick, clock[0].describe());
                    at[1] = tick;
                    phase[0] = 2;
                }
                return;
            }
            boolean workerOut = !TestIsolation.insectsOf(helper, 8, TermiteWorkerEntity.class,
                    worker -> colony.getId().equals(worker.getColonyId()) && !colony.nest().isInside(level, worker.blockPosition())).isEmpty();
            boolean minorIn = minors.stream().anyMatch(minor -> colony.nest().isInside(level, minor.blockPosition()));
            // (BUGS 75: every worker seen stepping out by day, with what it is doing, and the holes)
            for (TermiteWorkerEntity worker : TestIsolation.insectsOf(helper, 8, TermiteWorkerEntity.class,
                    w -> colony.getId().equals(w.getColonyId()) && !colony.nest().isInside(level, w.blockPosition()))) {
                if (seenOut.add(worker.getId() * 100000L + tick / 20)) {
                    SavannaMod.LOGGER.info("[sentry-test] tick {} ({} into the day): worker {} out at {} doing {}; holes open {}, minors in {}",
                            tick, tick - at[1], worker.getId(), worker.blockPosition().toShortString(), worker.runningGoals(),
                            colony.nest().getForagingTunnels(level).stream().map(t -> t.hole().toShortString() + "="
                                    + com.antcolonies.colony.ForagingHoles.isOpen(level, t.hole())).toList(), minorIn);
                }
            }
            if (workerOut) {
                at[2] = tick;
            }
            Soldiers soldiersNow = colony.part(SavannaParts.SOLDIERS).orElseThrow();
            if (minorIn && soldiersNow.minorsOut(level) && seenOut.add(-tick)) {
                SavannaMod.LOGGER.info("[sentry-test] tick {} ({} into the day): a minor is in while the minors are out: {}; workers out (colony) {}; {}",
                        tick, tick - at[1], minors.stream().map(minor -> minor.blockPosition().toShortString() + (colony.nest().isInside(level, minor.blockPosition())
                                ? " in" : " out") + " " + minor.runningGoals()).toList(), colony.trails().workersOutside(level), soldiersNow.describe(level));
            }
            if (minorIn && at[3] < 0) {
                at[3] = tick;
                SavannaMod.LOGGER.info("[sentry-test] tick {}: the first minor is in, {} ticks into the day (the last worker came in {} ticks into it)",
                        tick, tick - at[1], at[2] - at[1]);
            }
            if (phase[0] == 2 && tick - at[1] < colony.profile().section(SavannaNumbers.SOLDIERS).orElseThrow().escortHomeTicks() - 20) {
                if (workerOut && minorIn) {
                    // (BUGS 75: name the worker outside, the minors in and what the colony counted outside)
                    String out = TestIsolation.insectsOf(helper, 8, TermiteWorkerEntity.class,
                                    worker -> colony.getId().equals(worker.getColonyId()) && !colony.nest().isInside(level, worker.blockPosition()))
                            .stream().map(worker -> worker.blockPosition().toShortString() + " (" + level.getBlockState(worker.blockPosition()).getBlock()
                                    + ", on " + level.getBlockState(worker.blockPosition().below()).getBlock() + ", carrying " + worker.isCarrying()
                                    + ", hidden " + worker.isRemoved() + ")").toList().toString();
                    String in = minors.stream().filter(minor -> colony.nest().isInside(level, minor.blockPosition()))
                            .map(minor -> minor.blockPosition().toShortString()).toList().toString();
                    helper.fail("a minor went in while a worker was still outside: tick " + tick + " (" + (tick - at[1]) + " into the day, "
                            + clock[0].describe() + "), workers out " + out + ", minors in " + in + ", the colony counts "
                            + colony.trails().workersOutside(level) + " outside; holes " + colony.nest().getForagingTunnels(level).stream()
                            .map(t -> t.hole().toShortString()).toList());
                }
            }
            boolean everybodyIn = !workerOut && minors.stream().allMatch(minor -> colony.nest().isInside(level, minor.blockPosition()));
            if (everybodyIn && phase[0] == 2) {
                SavannaMod.LOGGER.info("[sentry-test] tick {}: everybody is in, {} ticks into the day; {}", tick, tick - at[1],
                        colony.part(SavannaParts.SOLDIERS).orElseThrow().describe(level));
                phase[0] = 3;
            }
        });
        helper.succeedWhen(() -> {
            Colony colony = TermiteMoundTests.colony(helper);
            helper.assertTrue(colony != null && phase[0] > 0, "not started");
            helper.assertTrue(phase[0] == 3, phase[0] == 1 ? "the minors did not all stand guard outside: "
                    + minorsOnTheirPostsOutside(level, colony, minors, trail) : "not everybody went in by day (" + colony.part(SavannaParts.SOLDIERS).orElseThrow().describe(level) + ")");
            helper.assertTrue(at[2] >= at[1], "no worker was outside when the day began");
            helper.assertTrue(at[3] > at[2], "a minor went in (tick " + at[3] + ") before the last worker (tick " + at[2] + ")");
            for (NestPlan.ForagingTunnel tunnel : colony.nest().getForagingTunnels(level)) {
                helper.assertTrue(colony.profile().nest().isPlug(level.getBlockState(tunnel.hole())), "a foraging hole was not plugged");
            }
        });
    }

    /**
     * Null if the five minors walk beats outside: one beside each hole and three on the trail from the first hole to
     * the hay, on both sides of it; otherwise what is wrong.
     */
    private static String minorsOnTheirPostsOutside(ServerLevel level, Colony colony, List<TermiteSoldierEntity> minors, BlockPos[] trail) {
        List<Soldiers.Post> outside = colony.part(SavannaParts.SOLDIERS).orElseThrow().posts(level, Rank.MINOR).stream().filter(post -> post.kind() != Soldiers.Kind.INSIDE).toList();
        if (outside.size() < 5 || outside.get(0).kind() != Soldiers.Kind.WAY_OUT || !outside.get(0).cell().closerThan(trail[0], 1.5)
                || outside.stream().filter(post -> post.kind() == Soldiers.Kind.TRAIL).count() != 3) {
            return "the posts outside should be the first hole's, three on its trail and the second hole's: " + outside;
        }
        Soldiers part = colony.part(SavannaParts.SOLDIERS).orElseThrow();
        Set<Integer> sides = new HashSet<>();
        Set<BlockPos> beats = new HashSet<>();
        for (TermiteSoldierEntity minor : minors) {
            Soldiers.Post post = part.beatOf(level, minor);
            String wrong = post != null && post.kind() == Soldiers.Kind.INSIDE ? "minor at " + minor.blockPosition().toShortString()
                    + " holds a beat inside, not one outside" : offItsBeat(minor, post);
            if (wrong != null) {
                return wrong;
            }
            beats.add(post.cell());
            if (post.kind() == Soldiers.Kind.TRAIL) {
                // The trail runs straight from the first hole's mouth to the hay: which side of it is this sentry's beat on?
                int side = Integer.signum((post.cell().getX() - trail[0].getX()) * (trail[1].getZ() - trail[0].getZ())
                        - (post.cell().getZ() - trail[0].getZ()) * (trail[1].getX() - trail[0].getX()));
                if (side == 0) {
                    return "a sentry's beat is on the trail itself at " + post.cell().toShortString();
                }
                sides.add(side);
            }
        }
        if (beats.size() != minors.size()) {
            return "two minors hold one beat: " + beats;
        }
        return sides.size() == 2 ? null : "the sentries stand on one side of the trail only";
    }
}
