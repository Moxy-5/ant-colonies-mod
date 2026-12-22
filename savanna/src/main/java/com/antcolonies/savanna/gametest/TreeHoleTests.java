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
import com.antcolonies.savanna.worldgen.GiantTreeStructure;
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
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The tree hole as a block (the tree holes' plan {@code docs/plans/tree-holes.md}, step 1): put whole in a trunk where the
 * rule says it fits, listed, the trunk round it left uncut; its halves going together; swapped for a bee hollow and back
 * with both halves kept; and gone with its tree when it falls, in sight and out of it (step 0's judge), kept while the
 * tree stands dead. Step 2: a tree opens its holes (heart rot's hollow stage, out of sight, where the pure rule picks),
 * keeps them as it grows with their mouths clear, and new land lays them with the tree.
 */
@GameTestHolder(SavannaMod.MODID)
@PrefixGameTestTemplate(false)
public class TreeHoleTests {
    /** A trunk 3 blocks square and 9 tall of the new umbrella thorn's trunk blocks, its foot at the arena's middle. */
    private static BlockPos pillar(GameTestHelper helper) {
        return pillar(helper, 32, 32, AcaciaBlocks.UMBRELLA_THORN.trunk().get().defaultBlockState());
    }

    /** A trunk 3 blocks square and 9 tall of {@code trunk}, its foot at (x, FEET, z) of the arena (the bees' tests too). */
    static BlockPos pillar(GameTestHelper helper, int x, int z, BlockState trunk) {
        ServerLevel level = helper.getLevel();
        BlockPos foot = helper.absolutePos(new BlockPos(x, FEET, z));
        for (BlockPos p : BlockPos.betweenClosed(foot.offset(-1, 0, -1), foot.offset(1, 8, 1))) {
            level.setBlock(p, trunk, Block.UPDATE_CLIENTS);
        }
        return foot;
    }

    /** The hole's upper block in the pillar: the middle of its north side, 5 up (its foot 4 up). */
    static BlockPos upperIn(BlockPos foot) {
        return foot.offset(0, 5, -1);
    }

    static void assertHole(GameTestHelper helper, BlockPos upper, Direction facing) {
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

    /** A grown camel thorn in the tree book with a hole put at the lowest place the rule finds in it; the hole's upper block. */
    private static BlockPos treeWithHole(GameTestHelper helper, Forest forest, Forest.Tree[] tree) {
        ServerLevel level = helper.getLevel();
        BlockPos foot = helper.absolutePos(new BlockPos(32, FEET, 32));
        for (long seed = 1; seed < 100; seed++) {
            java.util.List<TreeHoles.Place> places = TreeHoles.places(TreePlacer.placed(CAMEL, seed, 1.0, TreeStage.LIVING));
            if (places.isEmpty()) {
                continue;
            }
            TreeHoles.Place s = places.get(0);
            Forest.Tree t = forest.add(new Forest.Tree(CAMEL, foot, seed, 1.0, TreeStage.LIVING, -1, Forest.today(level)));
            forest.update(level, t, Forest.today(level));
            BlockPos upper = foot.offset(s.upper());
            TreeHoles.Cells world = TreeHoles.world(level);
            helper.assertTrue(TreeHoles.fits(world, upper.getX(), upper.getY(), upper.getZ(), s.facing()),
                    "the hole's place from the shape does not fit the tree in the world");
            TreeHoles.put(level, upper, s.facing());
            assertHole(helper, upper, s.facing());
            tree[0] = t;
            return upper;
        }
        helper.fail("no grown camel thorn in 100 with a place for a hole");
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
    // ---------------------------------------------------------------- the trees open their holes (step 2)

    /** A grown camel thorn put in the tree book whose shape has places for two holes apart (its first and its second). */
    private static Forest.Tree rotTree(GameTestHelper helper, Forest forest) {
        ServerLevel level = helper.getLevel();
        BlockPos foot = helper.absolutePos(new BlockPos(32, FEET, 32));
        for (long seed = 1; seed < 300; seed++) {
            if (TreeHoles.pick(TreePlacer.placed(CAMEL, seed, 1.0, TreeStage.LIVING), seed, 2).size() == 2) {
                Forest.Tree t = forest.add(new Forest.Tree(CAMEL, foot, seed, 1.0, TreeStage.LIVING, -1, Forest.today(level)));
                forest.update(level, t, Forest.today(level));
                return t;
            }
        }
        helper.fail("no grown camel thorn in 300 with places for two holes");
        return null;
    }

    /**
     * Heart rot opens a hole on its hollow day (16), not before, where the pure rule picks it, listed; the camel thorn its
     * second on rot day 32; 30 days of growth on both are still there with their mouths clear.
     */
    @GameTest(template = "arena", timeoutTicks = 200, skyAccess = true)
    public static void aRottingTreeOpensItsHoleOnDay16AndKeepsIt(GameTestHelper helper) {
        TestClock.still(helper, 10.0);
        ServerLevel level = helper.getLevel();
        Forest.shapesAtOnce = true;
        Forest forest = Forest.get(level);
        Forest.Tree t = rotTree(helper, forest);
        long today = Forest.today(level);
        t.rotFrom = today - 15;
        forest.update(level, t, today);
        helper.assertTrue(t.holes == 0 && holesAround(level, t.foot) == 0, "a hole on rot day 15");
        t.rotFrom = today - 16;
        forest.update(level, t, today);
        helper.assertTrue(t.holes == 1 && holesAround(level, t.foot) == 2, "no hole on rot day 16: " + t.holes + " opened, "
                + holesAround(level, t.foot) + " hole blocks");
        java.util.List<TreeHoles.Place> pure = TreeHoles.pick(TreePlacer.placed(CAMEL, t.seed, 1.0, TreeStage.LIVING), t.seed, 2);
        TreeHoles.Place first = pure.get(0), second = pure.get(1);
        BlockPos upper = t.foot.offset(first.upper());
        assertHole(helper, upper, first.facing());
        t.rotFrom = today - 32;                        // the camel thorn's second, the same day
        forest.update(level, t, today);
        helper.assertTrue(t.holes == 2 && holesAround(level, t.foot) == 4, "the camel thorn did not open its second hole on rot day 32: "
                + t.holes + " opened, " + holesAround(level, t.foot) + " hole blocks, " + TreeHoles.free(level, t.foot, t.placedShape()).size()
                + " places free");
        assertHole(helper, t.foot.offset(second.upper()), second.facing());
        for (int pass = 0; pass < 3; pass++) {
            forest.update(level, t, today + 30);    // grown 30 days on (placed)
        }
        helper.assertTrue(t.living(), "the camel thorn died in the 30 days (" + t.cause + ")");
        for (TreeHoles.Place h : pure) {
            BlockPos u = t.foot.offset(h.upper());
            assertHole(helper, u, h.facing());
            for (int r = 1; r <= 2; r++) {
                for (BlockPos half : new BlockPos[] {u, u.below()}) {
                    BlockState front = level.getBlockState(half.relative(h.facing(), r));
                    helper.assertTrue(TreePlacer.isOpen(front), "a hole's mouth was grown over " + r + " out: " + front);
                }
            }
        }
        helper.assertTrue(t.holes == 2 && holesAround(level, t.foot) == 4, "30 days on the camel thorn has " + t.holes + " holes opened, "
                + holesAround(level, t.foot) + " hole blocks");
        forest.forgetInside(helper.getBounds());
        helper.succeed();
    }

    /** A pillar's shape from x0 to x1 and z0 to z1, h tall, of one block (for growing it by hand). */
    private static TreePlacer.Placed slab(int x0, int x1, int z0, int z1, int h, BlockState s) {
        int n = (x1 - x0 + 1) * (z1 - z0 + 1) * h, i = 0;
        int[] xs = new int[n], ys = new int[n], zs = new int[n];
        BlockState[] states = new BlockState[n];
        for (int x = x0; x <= x1; x++) {
            for (int z = z0; z <= z1; z++) {
                for (int y = 0; y < h; y++) {
                    xs[i] = x;
                    ys[i] = y;
                    zs[i] = z;
                    states[i++] = s;
                }
            }
        }
        return new TreePlacer.Placed(xs, ys, zs, states, new boolean[n], x0, 0, z0, x1, h - 1, z1, null);
    }

    /**
     * The trunk thickens round a hole's mouth, never over it: growing the pillar a block out on every side keeps the two
     * cells straight out from the hole's mouth open (and the hole), and fills the rest.
     */
    @GameTest(template = "arena", timeoutTicks = 40, skyAccess = true)
    public static void theTreeGrowsNothingOverAHolesMouth(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos foot = pillar(helper), upper = upperIn(foot);
        TreeHoles.put(level, upper, Direction.NORTH);
        BlockState trunk = AcaciaBlocks.UMBRELLA_THORN.trunk().get().defaultBlockState();
        TreePlacer.grow(level, slab(-1, 1, -1, 1, 9, trunk), slab(-2, 2, -3, 2, 9, trunk), foot, Block.UPDATE_CLIENTS, new java.util.ArrayList<>());
        assertHole(helper, upper, Direction.NORTH);
        for (int r = 1; r <= 2; r++) {
            for (BlockPos half : new BlockPos[] {upper, upper.below()}) {
                helper.assertTrue(level.getBlockState(half.north(r)).isAir(), "the trunk grew " + r + " out in front of the hole's mouth");
                helper.assertTrue(level.getBlockState(half.north(r).east()).getBlock() instanceof AcaciaTrunkBlock,
                        "the trunk did not grow beside the mouth " + r + " out");
            }
        }
        helper.assertTrue(level.getBlockState(upper.above().north(2)).getBlock() instanceof AcaciaTrunkBlock, "the trunk did not grow over the mouth");
        helper.succeed();
    }

    /**
     * New land lays a tree's holes where the pure rule says, from its seed (a rotting camel thorn, a grown baobab, a dead
     * snag), puts them on the list once its land is ready, and the tree joins the book counting them; a hive's hollow
     * goes into the tree's first hole.
     */
    @GameTest(template = "arena", timeoutTicks = 100, skyAccess = true)
    public static void newLandLaysATreesHolesWhereThePureRuleSays(GameTestHelper helper) {
        TestClock.still(helper, 10.0);
        ServerLevel level = helper.getLevel();
        Forest.shapesAtOnce = true;
        BlockPos foot = helper.absolutePos(new BlockPos(32, FEET, 32));
        GiantTreeStructure.Pick pick = null;
        java.util.List<TreeHoles.Place> holes = java.util.List.of();
        for (long seed = 1; seed < 300 && holes.isEmpty(); seed++) {
            pick = new GiantTreeStructure.Pick(CAMEL, seed, 1.1, TreeStage.LIVING);
            holes = TreeHoles.newLand(pick, TreePlacer.placed(CAMEL, seed, 1.1, TreeStage.LIVING));
        }
        helper.assertTrue(!holes.isEmpty(), "no camel thorn of new land in 300 has a hole");
        TreePlacer.Placed tree = TreePlacer.placed(CAMEL, pick.seed(), pick.age(), pick.stage());
        BoundingBox all = BoundingBox.fromCorners(foot.offset(-40, -10, -40), foot.offset(40, 60, 40));
        TreePlacer.place(level, tree, foot, all, Block.UPDATE_CLIENTS);
        TreeHoles.lay(level, holes, null, foot, all);
        TreeHoles.get(level).second(level);
        for (TreeHoles.Place h : holes) {
            assertHole(helper, foot.offset(h.upper()), h.facing());
        }
        // the other kinds: a grown baobab 1 to 3 apart, a dead snag one; a log none
        for (long seed = 1; seed <= 20; seed++) {
            java.util.List<TreeHoles.Place> b = TreeHoles.newLand(new GiantTreeStructure.Pick("baobab", seed, 0.8, TreeStage.LIVING),
                    TreePlacer.placed("baobab", seed, 0.8, TreeStage.LIVING));
            helper.assertTrue(!b.isEmpty() && b.size() <= 3, "a grown baobab of new land with " + b.size() + " holes");
            for (int i = 0; i < b.size(); i++) {
                for (int j = i + 1; j < b.size(); j++) {
                    helper.assertTrue(!b.get(i).near(b.get(j).upper()), "two of a baobab's holes side by side: " + b);
                }
            }
            helper.assertTrue(TreeHoles.newLand(CAMEL, seed, 0.9, TreeStage.SNAG) == 1 && TreeHoles.newLand(CAMEL, seed, 0.9, TreeStage.FALLEN) == 0,
                    "a dead snag of new land has no hole, or a log has one");
        }
        // a hive rolled in a tree with a hole is in its first hole (the dice of each foot)
        int checked = 0;
        for (int i = 0; i < 400 && checked < 3; i++) {
            BlockPos f = new BlockPos(i * 97, 64, i * 31);
            WildHives.Site site = WildHives.planned(pick, tree, f, holes);
            if (site != null && site.kind() != WildHives.Kind.HANGING) {
                helper.assertTrue(site.at().equals(holes.get(0).upper()) && site.facing() == holes.get(0).facing(),
                        "a hive's hollow not in the tree's hole: " + site + " against " + holes.get(0));
                checked++;
            }
        }
        helper.assertTrue(checked > 0, "no hive in 400 rolled in the tree with a hole");
        // the tree joins the book counting its holes
        GiantTreeStructure.Pick p = pick;
        int laid = holes.size();
        Forest.queue(level, CAMEL, foot, p.seed(), p.age(), p.stage());
        helper.runAfterDelay(25, () -> {
            Forest.Tree t = Forest.get(level).at(foot);
            helper.assertTrue(t != null, "the tree did not join the book");
            helper.assertTrue(t.holes == laid, "the tree joined the book with " + t.holes + " holes, new land laid " + laid);
            Forest.get(level).forgetInside(helper.getBounds());
            helper.succeed();
        });
    }

    /** A tree due a hole opens it only out of every player's sight (never in front of a player). */
    @GameTest(template = "arena", timeoutTicks = 200, skyAccess = true)
    public static void aTreeOpensItsHoleOnlyOutOfSight(GameTestHelper helper) {
        TestClock.still(helper, 10.0);
        ServerLevel level = helper.getLevel();
        Forest.shapesAtOnce = true;
        Forest forest = Forest.get(level);
        Forest.Tree t = rotTree(helper, forest);
        long today = Forest.today(level);
        t.rotFrom = today - 20;
        net.minecraft.server.level.ServerPlayer p = helper.makeMockServerPlayerInLevel();
        p.moveTo(t.foot.getX() + 0.5, t.foot.getY(), t.foot.getZ() - 12.5, 0.0F, 0.0F);
        try {
            forest.update(level, t, today);
            helper.assertTrue(t.holes == 0 && holesAround(level, t.foot) == 0, "a hole opened in front of a player");
        } finally {
            level.getServer().getPlayerList().remove(p);
        }
        forest.update(level, t, today);
        helper.assertTrue(t.holes == 1 && holesAround(level, t.foot) == 2, "no hole opened with nobody looking");
        forest.forgetInside(helper.getBounds());
        helper.succeed();
    }
}
