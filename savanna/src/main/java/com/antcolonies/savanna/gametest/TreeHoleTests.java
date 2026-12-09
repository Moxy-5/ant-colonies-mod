package com.antcolonies.savanna.gametest;

import static com.antcolonies.savanna.gametest.MartialEagleTests.FEET;

import com.antcolonies.gametest.TestClock;
import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.bee.HiveBook;
import com.antcolonies.savanna.block.AcaciaTrunkBlock;
import com.antcolonies.savanna.block.hive.CavityHiveBlock;
import com.antcolonies.savanna.block.hive.HiveBlock;
import com.antcolonies.savanna.block.hive.HiveStage;
import com.antcolonies.savanna.block.hive.HiveWall;
import com.antcolonies.savanna.block.hole.TreeHoleBlock;
import com.antcolonies.savanna.registry.AcaciaBlocks;
import com.antcolonies.savanna.registry.HiveBlocks;
import com.antcolonies.savanna.registry.TreeHoleBlocks;
import com.antcolonies.savanna.tree.Forest;
import com.antcolonies.savanna.tree.TreeFall;
import com.antcolonies.savanna.tree.TreeHoles;
import com.antcolonies.savanna.tree.TreeLife;
import com.antcolonies.savanna.tree.TreeStage;
import com.antcolonies.savanna.worldgen.TreePlacer;
import com.antcolonies.savanna.worldgen.WildHives;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The tree hole as a block (the tree holes' plan {@code docs/plans/tree-holes.md}, step 1): put whole in a trunk where the
 * rule says it fits, listed, the trunk round it left uncut; its halves going together; swapped for a bee hollow and back
 * with both halves kept; and gone with its tree when it falls, in sight and out of it (step 0's judge), kept while the
 * tree stands dead.
 */
@GameTestHolder(SavannaMod.MODID)
@PrefixGameTestTemplate(false)
public class TreeHoleTests {
    /** A trunk 3 blocks square and 9 tall of the new umbrella thorn's trunk blocks, its foot at the arena's middle. */
    private static BlockPos pillar(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos foot = helper.absolutePos(new BlockPos(32, FEET, 32));
        BlockState trunk = AcaciaBlocks.UMBRELLA_THORN.trunk().get().defaultBlockState();
        for (BlockPos p : BlockPos.betweenClosed(foot.offset(-1, 0, -1), foot.offset(1, 8, 1))) {
            level.setBlock(p, trunk, Block.UPDATE_CLIENTS);
        }
        return foot;
    }

    /** The hole's upper block in the pillar: the middle of its north side, 5 up (its foot 4 up). */
    private static BlockPos upperIn(BlockPos foot) {
        return foot.offset(0, 5, -1);
    }

    private static void assertHole(GameTestHelper helper, BlockPos upper, Direction facing) {
        ServerLevel level = helper.getLevel();
        BlockState up = level.getBlockState(upper), down = level.getBlockState(upper.below());
        helper.assertTrue(TreeHoleBlock.is(up) && TreeHoleBlock.upper(up) && up.getValue(TreeHoleBlock.FACING) == facing,
                "no upper half facing " + facing.getName() + ": " + up);
        helper.assertTrue(TreeHoleBlock.is(down) && !TreeHoleBlock.upper(down) && down.getValue(TreeHoleBlock.FACING) == facing,
                "no lower half facing " + facing.getName() + ": " + down);
        helper.assertTrue(TreeHoles.get(level).at(upper) == facing, "the hole is not in the holes' list facing " + facing.getName());
    }

    /** No half of a hole left anywhere round {@code foot}. */
    private static int holesAround(ServerLevel level, BlockPos foot) {
        int n = 0;
        for (BlockPos p : BlockPos.betweenClosed(foot.offset(-20, -2, -20), foot.offset(20, 24, 20))) {
            n += TreeHoleBlock.is(level.getBlockState(p)) ? 1 : 0;
        }
        return n;
    }

    /**
     * The rule fits a hole only out of the trunk (into it no), and a hole put there is whole, listed and faces out; the
     * trunk round it is not marked cut (taking trunk away would show rings round every hole).
     */
    @GameTest(template = "arena", timeoutTicks = 40, skyAccess = true)
    public static void aTreeHoleIsPutWholeAndListedAndCutsNothing(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos foot = pillar(helper), upper = upperIn(foot);
        TreeHoles.Cells world = TreeHoles.world(level);
        helper.assertTrue(TreeHoles.fits(world, upper.getX(), upper.getY(), upper.getZ(), Direction.NORTH), "no fit out of the trunk's side");
        helper.assertTrue(!TreeHoles.fits(world, upper.getX(), upper.getY(), upper.getZ(), Direction.SOUTH), "a fit facing into the trunk");
        helper.assertTrue(!TreeHoles.fits(world, upper.getX(), foot.getY() + 1, upper.getZ(), Direction.NORTH),
                "a fit with no trunk under its lower block");
        TreeHoles.put(level, upper, Direction.NORTH);
        assertHole(helper, upper, Direction.NORTH);
        for (BlockPos half : new BlockPos[] {upper, upper.below()}) {
            for (Direction d : Direction.values()) {
                BlockState n = level.getBlockState(half.relative(d));
                if (n.getBlock() instanceof AcaciaTrunkBlock) {
                    helper.assertTrue(!AcaciaTrunkBlock.isCut(n), "the trunk " + d.getName() + " of the hole is marked cut: " + n);
                }
            }
        }
        helper.succeed();
    }

    /** Either half broken, the other goes too, and the hole leaves the list. */
    @GameTest(template = "arena", timeoutTicks = 40, skyAccess = true)
    public static void theTreeHolesHalvesGoTogether(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos upper = upperIn(pillar(helper));
        for (BlockPos broken : new BlockPos[] {upper, upper.below()}) {
            TreeHoles.put(level, upper, Direction.NORTH);
            assertHole(helper, upper, Direction.NORTH);
            level.destroyBlock(broken, true);
            helper.assertTrue(!TreeHoleBlock.is(level.getBlockState(upper)) && !TreeHoleBlock.is(level.getBlockState(upper.below())),
                    "a half of the hole stayed after the " + (broken.equals(upper) ? "upper" : "lower") + " was broken");
            helper.assertTrue(TreeHoles.get(level).at(upper) == null, "a broken hole is still in the list");
        }
        helper.succeed();
    }

    /**
     * Swapped for a bee hollow and back (bees moving in, step 4; leaving, later) through the one swap: both halves each
     * time, the hole out of the list and the hive's page in the book, then the other way round.
     */
    @GameTest(template = "arena", timeoutTicks = 40, skyAccess = true)
    public static void aTreeHoleSwapsWithABeeHollowKeepingBothHalves(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos upper = upperIn(pillar(helper));
        TreeHoles.put(level, upper, Direction.NORTH);
        CavityHiveBlock hollow = HiveBlocks.ACACIA_CAVITY_HIVE.get();
        BlockState top = hollow.upperState(HiveStage.STAGE_3, Direction.NORTH, HiveWall.FULL);
        TreeHoleBlock.setPair(level, upper, top, top.setValue(HiveBlock.HALF, DoubleBlockHalf.LOWER));
        helper.assertTrue(level.getBlockState(upper).is(hollow) && level.getBlockState(upper.below()).is(hollow),
                "a half lost swapping the hole for a hollow: " + level.getBlockState(upper) + " over " + level.getBlockState(upper.below()));
        helper.assertTrue(TreeHoles.get(level).at(upper) == null, "the hole is still listed with bees in it");
        helper.assertTrue(HiveBook.get(level).at(upper) != null, "the hollow has no page in the hive book");
        TreeHoleBlock hole = TreeHoleBlocks.TREE_HOLE.get();
        TreeHoleBlock.setPair(level, upper, hole.half(Direction.NORTH, true), hole.half(Direction.NORTH, false));
        assertHole(helper, upper, Direction.NORTH);
        helper.assertTrue(HiveBook.get(level).at(upper) == null, "the hollow's page stayed after the hole came back");
        helper.succeed();
    }

    // ---------------------------------------------------------------- the hole goes with its tree (step 0's judge)

    private static final String CAMEL = "camel_thorn_v2";

    /** A grown camel thorn in the tree book with a hole put at its bee hollow site (the same rule); the hole's upper block. */
    private static BlockPos treeWithHole(GameTestHelper helper, Forest forest, Forest.Tree[] tree) {
        ServerLevel level = helper.getLevel();
        BlockPos foot = helper.absolutePos(new BlockPos(32, FEET, 32));
        for (long seed = 1; seed < 100; seed++) {
            WildHives.Site s = WildHives.site(TreePlacer.placed(CAMEL, seed, 1.0, TreeStage.LIVING), CAMEL, 1.0, foot);
            if (s == null || s.kind() != WildHives.Kind.ACACIA_HOLLOW) {
                continue;
            }
            Forest.Tree t = forest.add(new Forest.Tree(CAMEL, foot, seed, 1.0, TreeStage.LIVING, -1, Forest.today(level)));
            forest.update(level, t, Forest.today(level));
            BlockPos upper = foot.offset(s.at());
            TreeHoles.Cells world = TreeHoles.world(level);
            helper.assertTrue(TreeHoles.fits(world, upper.getX(), upper.getY(), upper.getZ(), s.facing()),
                    "the hollow site from the shape does not fit the tree in the world");
            TreeHoles.put(level, upper, s.facing());
            assertHole(helper, upper, s.facing());
            tree[0] = t;
            return upper;
        }
        helper.fail("no grown camel thorn in 100 with a hollow site");
        return null;
    }

    /** A hole stays in its tree dead (its snag); when the tree falls out of sight it goes with the wood, and leaves the list. */
    @GameTest(template = "arena", timeoutTicks = 200, skyAccess = true)
    public static void aTreeHoleGoesWithItsTreeWhenItFallsOutOfSight(GameTestHelper helper) {
        TestClock.still(helper, 10.0);
        ServerLevel level = helper.getLevel();
        Forest.shapesAtOnce = true;
        Forest forest = Forest.get(level);
        Forest.Tree[] tree = new Forest.Tree[1];
        BlockPos upper = treeWithHole(helper, forest, tree);
        Forest.Tree t = tree[0];
        helper.assertTrue(forest.killNow(level, t) && t.dead(), "the camel thorn was not killed");
        forest.update(level, t, t.died + 2, t.died + 2.0);
        helper.assertTrue(t.placedStage == TreeStage.SNAG, "two days dead it is not a snag: " + t.placedStage.id);
        helper.assertTrue(TreeHoleBlock.is(level.getBlockState(upper)) && TreeHoleBlock.is(level.getBlockState(upper.below())),
                "the hole did not stay in the dead tree: " + level.getBlockState(upper));
        double lies = t.died + TreeLife.stageFrom(TreePlacer.kind(CAMEL), t.seed, TreeStage.FALLEN) + TreeLife.RAIN_WAIT + 0.5;
        forest.update(level, t, (long) Math.floor(lies), lies);
        helper.assertTrue(t.placedStage == TreeStage.FALLEN, "it does not lie: " + t.placedStage.id);
        int left = holesAround(level, t.foot);
        helper.assertTrue(left == 0, left + " hole blocks left where the tree stood (in the air over its stump)");
        helper.assertTrue(TreeHoles.get(level).at(upper) == null, "the fallen tree's hole is still in the list");
        forest.forgetInside(helper.getBounds());
        helper.succeed();
    }

    /** The same falling in sight (the testing command's fell): the hole goes as the trunk swings over. */
    @GameTest(template = "arena", timeoutTicks = 300, skyAccess = true)
    public static void aTreeHoleGoesWithItsTreeAsItFallsInSight(GameTestHelper helper) {
        TestClock.still(helper, 10.0);
        ServerLevel level = helper.getLevel();
        Forest.shapesAtOnce = true;
        Forest forest = Forest.get(level);
        Forest.Tree[] tree = new Forest.Tree[1];
        BlockPos upper = treeWithHole(helper, forest, tree);
        Forest.Tree t = tree[0];
        helper.assertTrue(forest.fellNow(level, t), "the camel thorn would not fall");
        helper.runAfterDelay(TreeFall.CREAK + TreeFall.DROP + 10, () -> {
            helper.assertTrue(!forest.falling(t) && t.placedStage == TreeStage.FALLEN, "it did not land: " + t.placedStage.id);
            int left = holesAround(level, t.foot);
            helper.assertTrue(left == 0, left + " hole blocks left where the tree stood (in the air over its stump)");
            helper.assertTrue(TreeHoles.get(level).at(upper) == null, "the fallen tree's hole is still in the list");
            forest.forgetInside(helper.getBounds());
            helper.succeed();
        });
    }
}
