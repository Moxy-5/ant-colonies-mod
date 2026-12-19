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
