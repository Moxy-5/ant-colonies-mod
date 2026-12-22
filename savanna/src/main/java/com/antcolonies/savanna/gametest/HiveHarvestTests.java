package com.antcolonies.savanna.gametest;

import java.util.List;

import com.antcolonies.gametest.TestClock;
import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.animal.HoneyBeeQueenEntity;
import com.antcolonies.savanna.bee.Hive;
import com.antcolonies.savanna.bee.HiveBees;
import com.antcolonies.savanna.bee.HiveBook;
import com.antcolonies.savanna.bee.HiveHomes;
import com.antcolonies.savanna.bee.HiveDefence;
import com.antcolonies.savanna.bee.HiveHarvest;
import com.antcolonies.savanna.bee.HiveSmoke;
import com.antcolonies.savanna.block.hive.CavityHiveBlock;
import com.antcolonies.savanna.block.hive.HiveBlock;
import com.antcolonies.savanna.block.hive.HiveStage;
import com.antcolonies.savanna.block.hive.HiveWall;
import com.antcolonies.savanna.registry.HiveBlocks;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Smoke and the harvest (the bees' plan {@code docs/plans/honey-bees-game.md}, stage 5; {@link HiveSmoke},
 * {@link HiveHarvest}, {@link HoneyBeeQueenEntity}): a campfire under a comb parts its wall, calms a warning, keeps a
 * player beside it unwarned and its bees in, and the smoke gone the wall is full again; shears and a bottle take comb and
 * honey out of the store; a take without smoke erupts the hive; an empty store gives nothing; breaking into a closed
 * hollow opens it and its queen comes and walks her comb; an abandoned comb gives wax and never angers, a hollow's cut
 * out leaving an empty tree hole (the tree holes' step 4).
 */
@GameTestHolder(SavannaMod.MODID)
@PrefixGameTestTemplate(false)
public class HiveHarvestTests {
    private static final int FLOOR = 1;

    private static void floor(GameTestHelper helper, int size) {
        for (int x = 0; x < size; x++) {
            for (int z = 0; z < size; z++) {
                helper.setBlock(new BlockPos(x, FLOOR, z), Blocks.GRASS_BLOCK);
            }
        }
    }

    private static ServerPlayer playerAt(GameTestHelper helper, double x, double y, double z) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        BlockPos at = helper.absolutePos(BlockPos.ZERO);
        player.moveTo(at.getX() + x, at.getY() + y, at.getZ() + z, 0, 0);
        return player;
    }

    private static HiveWall wall(GameTestHelper helper, BlockPos pos) {
        return helper.getLevel().getBlockState(pos).getValue(HiveBlock.WALL);
    }

    /** A lit campfire on the floor under the comb at (5, 6..7, 6): 4 blocks under its lower block. */
    private static void campfire(GameTestHelper helper, int x, int z) {
        helper.setBlock(new BlockPos(x, FLOOR + 1, z), Blocks.CAMPFIRE);
    }

    private static int honeycomb(GameTestHelper helper, BlockPos near) {
        int n = 0;
        for (ItemEntity item : helper.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(near).inflate(2))) {
            if (item.getItem().is(Items.HONEYCOMB)) {
                n += item.getItem().getCount();
            }
        }
        return n;
    }

    @GameTest(template = "arena", timeoutTicks = 600, skyAccess = true)
    public static void smokePartsTheWallAndCalmsIt(GameTestHelper helper) {
        floor(helper, 12);
        TestClock.still(helper, 9.0);
        ServerLevel level = helper.getLevel();
        Hive h = HoneyBeeTests.hanging(helper, 5, 6, HiveStage.STAGE_6, 30);
        for (int x = 1; x <= 9; x += 2) {
            helper.setBlock(new BlockPos(x, FLOOR + 1, 10), Blocks.POPPY);
        }
        // a player 2 blocks from the comb: warned first (stage 4)
        BlockPos at = helper.absolutePos(BlockPos.ZERO);
        ServerPlayer player = playerAt(helper, 5.5, 5.0, 4.0);
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(HiveDefence.mood(level, h.pos) == HiveDefence.Mood.WARNING,
                        "a player 2 blocks off is warned, unsmoked"))
                .thenExecute(() -> campfire(helper, 5, 6))
                .thenExecute(() -> helper.assertTrue(HiveSmoke.smoked(level, h.pos), "a lit campfire 4 under its lower block smokes it"))
                .thenWaitUntil(() -> helper.assertTrue(wall(helper, h.pos) == HiveWall.PARTED && wall(helper, h.pos.below()) == HiveWall.PARTED,
                        "its wall parts in both blocks"))
                .thenWaitUntil(() -> helper.assertTrue(HiveDefence.mood(level, h.pos) == null, "the warning calms in the smoke"))
                .thenExecute(() -> player.moveTo(at.getX() + 5.5, at.getY() + 5.0, at.getZ() + 5.0, 0, 0))
                .thenExecuteFor(200, () -> helper.assertTrue(HiveDefence.mood(level, h.pos) == null && HiveDefence.swarmOf(level, h.pos) == null,
                        "a player a block off a smoked comb is never warned"))
                .thenExecute(() -> {
                    HiveDefence.provoke(level, h.pos, player, false);
                    helper.assertTrue(HiveDefence.mood(level, h.pos) == null, "nor does a hit anger it");
                })
                .thenWaitUntil(() -> helper.assertTrue(HiveBees.outOf(level, h.pos).stream().allMatch(b -> b.goingIn()),
                        "it sends no bees and its bees out go home: " + HiveBees.outOf(level, h.pos)))
                .thenExecute(() -> player.moveTo(at.getX() + 5.5, at.getY() + 5.0, at.getZ() + 14.0, 0, 0))
                .thenExecute(() -> helper.setBlock(new BlockPos(5, FLOOR + 1, 6), Blocks.AIR))
                .thenWaitUntil(() -> helper.assertTrue(wall(helper, h.pos) == HiveWall.FULL && wall(helper, h.pos.below()) == HiveWall.FULL,
                        "the smoke gone, its wall is full again"))
                .thenSucceed();
    }

    @GameTest(template = "arena", timeoutTicks = 200, skyAccess = true)
    public static void shearsAndABottleTakeFromTheStore(GameTestHelper helper) {
        floor(helper, 12);
        TestClock.still(helper, 9.0);
        ServerLevel level = helper.getLevel();
        Hive h = HoneyBeeTests.hanging(helper, 5, 6, HiveStage.STAGE_6, 30);
        campfire(helper, 5, 6);
        ServerPlayer player = playerAt(helper, 5.5, 5.0, 4.0);
        double honey = h.honey;
        helper.assertTrue(honey >= 3, "a mature comb put down has its store half full: " + honey);
        // shears on its lower block, as a player's right click
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.SHEARS));
        BlockPos lower = h.pos.below();
        BlockState s = level.getBlockState(lower);
        s.useItemOn(player.getMainHandItem(), level, player, InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(lower), Direction.SOUTH, lower, false));
        helper.assertTrue(Math.abs(h.honey - (honey - HiveHarvest.CUT_KG)) < 1.0E-9, "a cut takes 1 kg: " + h.honey);
        helper.assertTrue(honeycomb(helper, lower) == HiveHarvest.COMB, "a cut drops 3 honeycomb: " + honeycomb(helper, lower));
        // an empty bottle on its upper block
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.GLASS_BOTTLE));
        level.getBlockState(h.pos).useItemOn(player.getMainHandItem(), level, player, InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(h.pos), Direction.SOUTH, h.pos, false));
        helper.assertTrue(Math.abs(h.honey - (honey - HiveHarvest.CUT_KG - HiveHarvest.BOTTLE_KG)) < 1.0E-9, "a bottle takes 0.5 kg: " + h.honey);
        helper.assertTrue(player.getInventory().contains(new ItemStack(Items.HONEY_BOTTLE)), "the player has a honey bottle");
        helper.assertTrue(h.cuts == 2 && h.lastCut != Long.MIN_VALUE, "both takes counted on its page: " + h.cuts);
        helper.assertTrue(HiveDefence.mood(level, h.pos) == null, "smoked, neither angered it");
        // the store nearly empty: nothing comes
        h.honey = 0.4;
        helper.assertTrue(HiveHarvest.take(level, lower, HiveHarvest.Take.COMB, player) == null
                && HiveHarvest.take(level, lower, HiveHarvest.Take.BOTTLE, player) == null && h.honey == 0.4 && h.cuts == 2,
                "under the honey a take needs nothing comes and nothing is counted");
        helper.succeed();
    }

    @GameTest(template = "arena", timeoutTicks = 100, skyAccess = true)
    public static void aCutWithoutSmokeErupts(GameTestHelper helper) {
        floor(helper, 12);
        TestClock.still(helper, 9.0);
        ServerLevel level = helper.getLevel();
        Hive h = HoneyBeeTests.hanging(helper, 5, 6, HiveStage.STAGE_6, 30);
        ServerPlayer player = playerAt(helper, 9.5, 2.0, 1.5);
        ItemStack got = HiveHarvest.take(level, h.pos, HiveHarvest.Take.COMB, player);
        helper.assertTrue(got != null && got.is(Items.HONEYCOMB), "the comb still comes");
        helper.assertTrue(HiveDefence.mood(level, h.pos) == HiveDefence.Mood.ANGRY && HiveDefence.swarmOf(level, h.pos) != null,
                "unsmoked, the hive erupts at the taker");
        helper.assertTrue(wall(helper, h.pos) == HiveWall.THINNED, "its wall thins as its swarm pours off");
        helper.succeed();
    }

    /** A trunk of acacia logs with a closed mature baobab hollow in it, its upper block returned; the entrance to the south. */
    private static BlockPos hollow(GameTestHelper helper, int x, int z, HiveStage stage, boolean opened) {
        ServerLevel level = helper.getLevel();
        BlockPos foot = helper.absolutePos(new BlockPos(x, FLOOR + 1, z));
        for (int y = 0; y < 5; y++) {
            level.setBlockAndUpdate(foot.above(y), Blocks.ACACIA_LOG.defaultBlockState());
        }
        BlockPos upper = foot.above(2);
        String why = HiveBlocks.BAOBAB_CAVITY_HIVE.get().put(level, upper, stage, Direction.SOUTH, HiveWall.FULL, opened);
        helper.assertTrue(why == null, "a hollow in the trunk: " + why);
        return upper;
    }

    @GameTest(template = "arena", timeoutTicks = 900, skyAccess = true)
    public static void breakingIntoAHollowShowsItsQueen(GameTestHelper helper) {
        floor(helper, 12);
        TestClock.still(helper, 9.0);
        ServerLevel level = helper.getLevel();
        BlockPos upper = hollow(helper, 5, 5, HiveStage.STAGE_6, false);
        Hive h = HiveBook.get(level).at(upper);
        helper.assertTrue(h != null, "a closed hollow put down has its page");
        // the honey hunter's fire 2 blocks in front of its slit
        helper.setBlock(new BlockPos(5, FLOOR + 1, 7), Blocks.CAMPFIRE);
        helper.assertTrue(HiveSmoke.smoked(level, upper), "a campfire in front of a hollow's entrance smokes it");
        ServerPlayer player = playerAt(helper, 5.5, 2.0, 9.5);
        helper.assertTrue(HiveHarvest.take(level, upper, HiveHarvest.Take.COMB, player) == null,
                "a closed hollow's comb is inside its bark: nothing to take");
        BlockState lower = level.getBlockState(upper.below());
        boolean removed = lower.onDestroyedByPlayer(level, upper.below(), player, true, level.getFluidState(upper.below()));
        helper.assertTrue(!removed && level.getBlockState(upper).getValue(CavityHiveBlock.OPENED)
                && level.getBlockState(upper.below()).getValue(CavityHiveBlock.OPENED), "breaking its bark opens it, both blocks");
        helper.assertTrue(h.cuts == 1 && HiveBook.get(level).at(upper) == h, "the same hive lives on, broken into once");
        helper.assertTrue(HiveDefence.mood(level, upper) == null, "smoked, it stays calm");
        Vec3[] first = new Vec3[1];
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(HiveBees.queenOf(level, upper) != null, "its queen comes"))
                .thenExecute(() -> {
                    HoneyBeeQueenEntity q = HiveBees.queenOf(level, upper);
                    first[0] = q.position();
                    helper.assertTrue(upper.equals(q.hive()) && q.position().distanceTo(Vec3.atBottomCenterOf(upper)) < 0.6,
                            "on her perch in the hollow: " + q);
                    helper.assertTrue(HiveHarvest.take(level, upper, HiveHarvest.Take.COMB, player) != null, "opened, its comb can be cut");
                })
                .thenWaitUntil(() -> helper.assertTrue(HiveBees.queenOf(level, upper).doing() == HoneyBeeQueenEntity.WALK,
                        "she walks her comb now and then"))
                .thenExecuteFor(40, () -> {
                    HoneyBeeQueenEntity q = HiveBees.queenOf(level, upper);
                    helper.assertTrue(q.position().distanceTo(first[0]) <= 0.13, "never more than her step from her perch: "
                            + q.position().distanceTo(first[0]));
                })
                .thenExecute(() -> HiveBlock.take(level, upper))
                .thenWaitUntil(() -> helper.assertTrue(HiveBees.queenOf(level, upper) == null, "her hive gone, she is gone"))
                .thenSucceed();
    }

    @GameTest(template = "arena", timeoutTicks = 300, skyAccess = true)
    public static void anAbandonedHiveGivesWaxAndStaysCalm(GameTestHelper helper) {
        floor(helper, 12);
        TestClock.still(helper, 9.0);
        ServerLevel level = helper.getLevel();
        BlockPos log = helper.absolutePos(new BlockPos(5, 8, 6));
        level.setBlockAndUpdate(log, Blocks.ACACIA_LOG.defaultBlockState());
        BlockPos comb = log.below();
        HiveBlocks.HANGING_HIVE.get().put(level, comb, HiveStage.ABANDONED, Direction.NORTH, HiveWall.FULL, false);
        helper.assertTrue(HiveBook.get(level).at(comb) == null, "an abandoned comb has no page");
        BlockPos upper = hollow(helper, 9, 9, HiveStage.ABANDONED, true);
        ServerPlayer player = playerAt(helper, 5.5, 5.0, 5.0);
        helper.startSequence()
                .thenExecuteFor(120, () -> helper.assertTrue(HiveDefence.mood(level, comb) == null && HiveDefence.swarmOf(level, comb) == null,
                        "a player beside an empty comb is never warned"))
                .thenExecute(() -> {
                    HiveDefence.provoke(level, comb, player, false);
                    helper.assertTrue(HiveDefence.swarmOf(level, comb) == null, "a hit on it sends no swarm");
                    helper.assertTrue(HiveHarvest.take(level, comb, HiveHarvest.Take.BOTTLE, player) == null, "a bottle gets nothing from dry wax");
                    ItemStack wax = HiveHarvest.take(level, comb, HiveHarvest.Take.COMB, player);
                    helper.assertTrue(wax != null && wax.is(Items.HONEYCOMB) && wax.getCount() == 2 * HiveHarvest.WAX_A_BLOCK,
                            "shears take all its old comb, 3 honeycomb a block: " + wax);
                    helper.assertTrue(level.getBlockState(comb).isAir() && level.getBlockState(comb.below()).isAir(), "the old comb is gone");
                    ItemStack old = HiveHarvest.take(level, upper, HiveHarvest.Take.COMB, player);
                    helper.assertTrue(old != null && old.getCount() == 2 * HiveHarvest.WAX_A_BLOCK, "an empty hollow's old comb too: " + old);
                    // (the tree holes' step 4, the user's call: the hollow cut out leaves an empty tree hole, both halves, back
                    // on the holes' list, a home for a later swarm; it filled with its trunk's wood before)
                    TreeHoleTests.assertHole(helper, upper, Direction.SOUTH);
                    helper.assertTrue(HiveBook.get(level).at(upper) == null && !HiveBook.get(level).emptyHomes().contains(upper),
                            "the cut-out hollow is still a hive or an old comb");
                    helper.assertTrue(level.getBlockState(upper.above()).is(Blocks.ACACIA_LOG) && level.getBlockState(upper.below(2)).is(Blocks.ACACIA_LOG),
                            "the trunk round the hole is not as it was");
                    helper.assertTrue(upper.equals(HiveHomes.home(level, upper.offset(20, 0, 20), 20, 30, 1, level.getRandom())),
                            "the empty hole is not a home for a swarm");
                })
                .thenSucceed();
    }

    /**
     * What judging the smoke costs (the plan's part H): five mature combs, every other one over a campfire, each looked
     * at 4 times a second by the tempers' turn. Written to the log as {@code [bee cost] smoke}.
     */
    @GameTest(template = "arena", timeoutTicks = 100, skyAccess = true)
    public static void whatJudgingTheSmokeCosts(GameTestHelper helper) {
        floor(helper, 16);
        TestClock.still(helper, 9.0);
        ServerLevel level = helper.getLevel();
        List<Hive> hives = new java.util.ArrayList<>();
        for (int i = 0; i < 5; i++) {
            hives.add(HoneyBeeTests.hanging(helper, 2 + 3 * i, 6, HiveStage.STAGE_6, 30));
            if (i % 2 == 0) {
                campfire(helper, 2 + 3 * i, 6);
            }
        }
        int smoked = 0;
        for (int r = 0; r < 200; r++) {
            for (Hive h : hives) {
                HiveSmoke.smoked(level, h.pos);
            }
        }
        long began = System.nanoTime();
        int runs = 20000;
        for (int r = 0; r < runs; r++) {
            for (Hive h : hives) {
                smoked += HiveSmoke.smoked(level, h.pos) ? 1 : 0;
            }
        }
        double each = (System.nanoTime() - began) / 1000.0 / (runs * hives.size());
        helper.assertTrue(smoked == 3 * runs, "three of five smoked: " + smoked);
        SavannaMod.LOGGER.info("[bee cost] smoke: a hive's smoke judged in {} microseconds; 5 hives 4 times a second, {} ms a tick",
                String.format(java.util.Locale.ROOT, "%.2f", each), String.format(java.util.Locale.ROOT, "%.4f", each * 5 * 4 / 20 / 1000));
        helper.succeed();
    }
}
