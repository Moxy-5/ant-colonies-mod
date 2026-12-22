package com.antcolonies.savanna.gametest;

import static com.antcolonies.savanna.gametest.MartialEagleTests.FEET;

import com.antcolonies.gametest.TestClock;
import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.bee.Hive;
import com.antcolonies.savanna.bee.HiveBook;
import com.antcolonies.savanna.bee.HiveHomes;
import com.antcolonies.savanna.bee.HiveLife;
import com.antcolonies.savanna.block.hive.CavityHiveBlock;
import com.antcolonies.savanna.block.hive.HangingHiveBlock;
import com.antcolonies.savanna.block.hive.HiveBlock;
import com.antcolonies.savanna.block.hive.HiveStage;
import com.antcolonies.savanna.block.hive.HiveWall;
import com.antcolonies.savanna.registry.HiveBlocks;
import com.antcolonies.savanna.tree.Forest;
import com.antcolonies.savanna.tree.TreeFall;
import com.antcolonies.savanna.tree.TreeLife;
import com.antcolonies.savanna.tree.TreeStage;
import com.antcolonies.savanna.worldgen.GiantTreeStructure;
import com.antcolonies.savanna.worldgen.TreePlacer;
import com.antcolonies.savanna.worldgen.WildHives;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Wild hives in new land (the bees' plan {@code docs/plans/honey-bees-game.md}, stage 7; {@link WildHives}): a real
 * new-land tree's hive goes where the tree's shape says (a comb under a crown limb with leaves over it and air under it,
 * a hollow in the tree's first hole facing open air, since the tree holes' step 4), its page comes with its stage's numbers
 * and its founding days back; never in a young, dead or lying tree, never where the world differs from the shape; one too
 * near a living hive is taken away again (a hollow leaving its tree hole empty); new land's hives wait on the book's list till their land is ready. The share of
 * trees with a place for one is logged for the balance.
 */
@GameTestHolder(SavannaMod.MODID)
@PrefixGameTestTemplate(false)
public class WildHiveTests {
    /** Tests' spacing, inside an arena (the game's is {@link HiveHomes#SPACING}). */
    private static final int SPACING = 30;

    private static BlockPos foot(GameTestHelper helper) {
        return helper.absolutePos(new BlockPos(32, FEET, 32));
    }

    /** A living tree's holes as new land lays them (the tree holes' step 2): a hollow goes only into the first. */
    static java.util.List<com.antcolonies.savanna.tree.TreeHoles.Place> holes(String tree, long seed, double age, TreePlacer.Placed p) {
        return com.antcolonies.savanna.tree.TreeHoles.newLand(new GiantTreeStructure.Pick(tree, seed, age, TreeStage.LIVING), p);
    }

    /** The tree's hive as new land works it out (not rolled: every tree has its site), in its first hole if it has one. */
    private static WildHives.Site site(String tree, long seed, double age, BlockPos foot) {
        TreePlacer.Placed p = TreePlacer.placed(tree, seed, age, TreeStage.LIVING);
        return WildHives.site(p, tree, age, foot, holes(tree, seed, age, p));
    }

    /**
     * The first seed of this kind and age whose tree has a hive site of {@code kind} (living or an empty comb: that is
     * the foot's dice).
     */
    private static long seedWith(String tree, double age, WildHives.Kind kind, BlockPos foot) {
        for (long seed = 1; seed < 100; seed++) {
            WildHives.Site s = site(tree, seed, age, foot);
            if (s != null && s.kind() == kind) {
                return seed;
            }
        }
        return -1;
    }

    /** Puts the tree and its hive, the hive taken into the book with the tests' spacing. */
    private static WildHives.Site layTree(GameTestHelper helper, String tree, long seed, double age, BlockPos foot) {
        ServerLevel level = helper.getLevel();
        TreePlacer.Placed p = TreePlacer.placed(tree, seed, age, TreeStage.LIVING);
        TreePlacer.place(level, p, foot, p.box(foot), Block.UPDATE_CLIENTS);
        WildHives.Site site = site(tree, seed, age, foot);
        helper.assertTrue(site != null, "no site in " + tree + " seed " + seed);
        BoundingBox all = BoundingBox.fromCorners(foot.offset(-40, -10, -40), foot.offset(40, 60, 40));
        helper.assertTrue(WildHives.put(level, site, foot, all, false), "the site from its shape did not fit the tree in the world: " + site);
        HiveBook.get(level).unbook(foot.offset(site.at()));       // (loaded land gave it a page; new land's chunks do not)
        HiveBook.takeIn(level, foot.offset(site.at()), site.settledDaysAgo(), SPACING);
        return site;
    }

    /** An umbrella thorn's hive hangs under a limb with leaves over it and air under it, and gets its page. */
    @GameTest(template = "arena", timeoutTicks = 40, skyAccess = true)
    public static void aCombHangsUnderACrownLimbWithItsPage(GameTestHelper helper) {
        TestClock.still(helper, 10.0);
        ServerLevel level = helper.getLevel();
        BlockPos foot = foot(helper);
        long seed = seedWith("umbrella_thorn_v2", 0.8, WildHives.Kind.HANGING, foot);
        helper.assertTrue(seed > 0, "no grown umbrella thorn in 100 with a comb site");
        WildHives.Site site = layTree(helper, "umbrella_thorn_v2", seed, 0.8, foot);
        BlockPos upper = foot.offset(site.at());
        BlockState s = level.getBlockState(upper);
        helper.assertTrue(s.getBlock() instanceof HangingHiveBlock && HiveBlock.upper(s), "no comb at the site: " + s);
        helper.assertTrue(HiveBlock.holds(level, upper.above()), "the comb's wood does not hold it: " + level.getBlockState(upper.above()));
        helper.assertTrue(HiveHomes.free(level, upper.below(2)), "no clear block under the comb");
        boolean leaves = false;
        for (BlockPos q : BlockPos.betweenClosed(upper.offset(-1, 2, -1), upper.offset(1, 7, 1))) {
            BlockState l = level.getBlockState(q);
            leaves |= l.is(BlockTags.LEAVES) || l.is(com.antcolonies.savanna.registry.TreeBlocks.TREE_LEAVES)
                    || l.getBlock() instanceof com.antcolonies.savanna.block.AcaciaLimbBlock && l.getValue(com.antcolonies.savanna.block.AcaciaLimbBlock.LEAF) != com.antcolonies.savanna.block.AcaciaLimbBlock.Leaf.NONE;
        }
        helper.assertTrue(leaves, "no leaves over the comb's wood: not in the crown");
        helper.assertTrue(upper.getY() - foot.getY() >= 4, "hung too low: " + (upper.getY() - foot.getY()));
        helper.assertTrue(level.getBlockState(upper.below()).getBlock() instanceof HangingHiveBlock, "a laid comb is stage 3 or more, two blocks");
        pageOrEmpty(helper, site, upper);
        helper.succeed();
    }

    /** A living laid hive has its page, its stage's numbers and its founding days back; an empty one is on the book's list. */
    private static void pageOrEmpty(GameTestHelper helper, WildHives.Site site, BlockPos upper) {
        HiveBook book = HiveBook.get(helper.getLevel());
        if (site.empty()) {
            helper.assertTrue(book.at(upper) == null && book.emptyHomes().contains(upper), "an empty old comb not on the book's list");
            return;
        }
        Hive h = book.at(upper);
        helper.assertTrue(h != null, "the laid hive has no page");
        helper.assertTrue(h.comb == HiveLife.combOf(site.stage()) && h.bees > 0 && h.honey > 0, "its numbers are not its stage's: comb " + h.comb);
        helper.assertTrue(h.time - h.settledAt == site.settledDaysAgo() * 24000L, "not founded its days back");
    }

    /** A baobab's hive is a hollow in its trunk, two blocks, the entrance to open air, trunk over and under it. */
    @GameTest(template = "arena", timeoutTicks = 40, skyAccess = true)
    public static void aBaobabHoldsAHollowFacingOut(GameTestHelper helper) {
        TestClock.still(helper, 10.0);
        ServerLevel level = helper.getLevel();
        BlockPos foot = foot(helper);
        long seed = seedWith("baobab", 1.0, WildHives.Kind.BAOBAB_HOLLOW, foot);
        helper.assertTrue(seed > 0, "no grown baobab in 100 with a hollow");
        WildHives.Site site = layTree(helper, "baobab", seed, 1.0, foot);
        BlockPos upper = foot.offset(site.at());
        BlockState s = level.getBlockState(upper), lower = level.getBlockState(upper.below());
        helper.assertTrue(s.getBlock() instanceof CavityHiveBlock && HiveBlock.upper(s) && lower.getBlock() == s.getBlock() && !HiveBlock.upper(lower),
                "no two-block hollow at the site: " + s + " / " + lower);
        helper.assertTrue(s.getValue(HiveBlock.FACING) == site.facing() && !s.getValue(CavityHiveBlock.OPENED), "facing or opened wrong: " + s);
        for (int r = 1; r <= 3; r++) {
            helper.assertTrue(level.getBlockState(upper.relative(site.facing(), r)).isAir(), "its entrance does not face open air");
        }
        helper.assertTrue(level.getBlockState(upper.above()).is(BlockTags.LOGS) || !level.getBlockState(upper.above()).isAir(), "no trunk over it");
        pageOrEmpty(helper, site, upper);
        helper.succeed();
    }

    /**
     * Where a hive may be: only a big living standing tree; a site found from the shape is not put where the world
     * differs (its wood gone, a block in its cells).
     */
    @GameTest(template = "arena", timeoutTicks = 40, skyAccess = true)
    public static void neverInYoungDeadOrLyingTreesNorWhereTheWorldDiffers(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        TreePlacer.Placed grown = TreePlacer.placed("umbrella_thorn_v2", 7, 0.8, TreeStage.LIVING);
        helper.assertTrue(WildHives.mayHold(new GiantTreeStructure.Pick("umbrella_thorn_v2", 7, 0.8, TreeStage.LIVING), grown), "a grown tree may hold one");
        TreePlacer.Placed young = TreePlacer.placed("umbrella_thorn_v2", 7, 0.3, TreeStage.LIVING);
        helper.assertTrue(!WildHives.mayHold(new GiantTreeStructure.Pick("umbrella_thorn_v2", 7, 0.3, TreeStage.LIVING), young), "a young tree holds none");
        for (TreeStage dead : new TreeStage[] {TreeStage.SNAG, TreeStage.MUD, TreeStage.SHED, TreeStage.FALLEN}) {
            TreePlacer.Placed p = TreePlacer.placed("umbrella_thorn_v2", 7, 0.8, dead);
            helper.assertTrue(!WildHives.mayHold(new GiantTreeStructure.Pick("umbrella_thorn_v2", 7, 0.8, dead), p), "a dead tree (" + dead.id + ") holds none");
        }
        // the world differs from the shape: no tree there at all, or a stone in the comb's cells
        BlockPos foot = foot(helper);
        long seed = seedWith("umbrella_thorn_v2", 0.8, WildHives.Kind.HANGING, foot);
        TreePlacer.Placed p = TreePlacer.placed("umbrella_thorn_v2", seed, 0.8, TreeStage.LIVING);
        WildHives.Site site = site("umbrella_thorn_v2", seed, 0.8, foot);
        BoundingBox all = BoundingBox.fromCorners(foot.offset(-40, -10, -40), foot.offset(40, 60, 40));
        helper.assertTrue(!WildHives.put(level, site, foot, all, false), "a comb put with no tree over it");
        TreePlacer.place(level, p, foot, p.box(foot), Block.UPDATE_CLIENTS);
        BlockPos upper = foot.offset(site.at());
        level.setBlock(upper.below(2), net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(), Block.UPDATE_CLIENTS);
        helper.assertTrue(!WildHives.put(level, site, foot, all, false), "a comb put with a stone in its way");
        helper.assertTrue(!(level.getBlockState(upper).getBlock() instanceof HiveBlock), "a comb left there");
        // and only by the chunk that holds it
        level.setBlock(upper.below(2), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
        helper.assertTrue(!WildHives.put(level, site, foot, BoundingBox.fromCorners(upper.offset(20, 0, 20), upper.offset(30, 0, 30)), false),
                "put by a chunk that does not hold it");
        helper.succeed();
    }

    /** A new-land hive too near a living hive is taken away again; far enough, it lives. */
    @GameTest(template = "arena", timeoutTicks = 40, skyAccess = true)
    public static void oneTooNearALivingHiveIsTakenAway(GameTestHelper helper) {
        TestClock.still(helper, 10.0);
        ServerLevel level = helper.getLevel();
        HoneyBeeTests.hanging(helper, 8, 8, HiveStage.STAGE_5, 52);
        BlockPos near = comb(helper, 20, 20), far = comb(helper, 56, 56);
        HiveBook.takeIn(level, near, 4, SPACING);
        HiveBook.takeIn(level, far, 4, SPACING);
        BlockState n = level.getBlockState(near);
        helper.assertTrue(!(n.getBlock() instanceof HiveBlock) && !(level.getBlockState(near.below()).getBlock() instanceof HiveBlock)
                && HiveBook.get(level).at(near) == null && !HiveBook.get(level).emptyHomes().contains(near), "the near one is still there: " + n);
        helper.assertTrue(HiveBook.get(level).at(far) != null, "the far one has no page");
        // a hollow too near is a tree hole with combs in it: taken away, its hole is left empty, on the holes' list (the
        // tree holes' step 4; it left two blocks of air in the trunk)
        BlockPos hollow = TreeHoleTests.upperIn(TreeHoleTests.pillar(helper, 8, 30, com.antcolonies.savanna.registry.AcaciaBlocks.UMBRELLA_THORN.trunk().get().defaultBlockState()));
        BlockState top = com.antcolonies.savanna.registry.HiveBlocks.ACACIA_CAVITY_HIVE.get().upperState(HiveStage.STAGE_5, net.minecraft.core.Direction.NORTH,
                com.antcolonies.savanna.block.hive.HiveWall.FULL);
        level.setBlock(hollow.below(), top.setValue(HiveBlock.HALF, net.minecraft.world.level.block.state.properties.DoubleBlockHalf.LOWER), Block.UPDATE_CLIENTS);
        level.setBlock(hollow, top, Block.UPDATE_CLIENTS);
        HiveBook.get(level).unbook(hollow);
        HiveBook.takeIn(level, hollow, 4, SPACING);
        TreeHoleTests.assertHole(helper, hollow, net.minecraft.core.Direction.NORTH);
        helper.assertTrue(HiveBook.get(level).at(hollow) == null && !HiveBook.get(level).emptyHomes().contains(hollow), "the near hollow is still a hive");
        helper.succeed();
    }

    /** A mature comb laid (as new land does, with no page) under a log at (x, 8, z). */
    private static BlockPos comb(GameTestHelper helper, int x, int z) {
        ServerLevel level = helper.getLevel();
        BlockPos log = helper.absolutePos(new BlockPos(x, 8, z));
        level.setBlock(log, net.minecraft.world.level.block.Blocks.ACACIA_LOG.defaultBlockState(), Block.UPDATE_CLIENTS);
        // (set without its page, as new land's chunks do: no onPlace there)
        HiveBlock block = com.antcolonies.savanna.registry.HiveBlocks.HANGING_HIVE.get();
        BlockState top = block.upperState(HiveStage.STAGE_6, net.minecraft.core.Direction.SOUTH, com.antcolonies.savanna.block.hive.HiveWall.FULL);
        level.setBlock(log.below(), top, Block.UPDATE_CLIENTS);
        level.setBlock(log.below(2), top.setValue(HiveBlock.HALF, net.minecraft.world.level.block.state.properties.DoubleBlockHalf.LOWER), Block.UPDATE_CLIENTS);
        HiveBook.get(level).unbook(log.below());
        return log.below();
    }

    /** New land's hives wait on the book's list and are taken in on its turn: an empty one onto the empty combs. */
    @GameTest(template = "arena", timeoutTicks = 200, skyAccess = true)
    public static void newLandHivesAreTakenInOnTheBooksTurn(GameTestHelper helper) {
        TestClock.still(helper, 10.0);
        ServerLevel level = helper.getLevel();
        BlockPos laid = comb(helper, 32, 32);
        BlockPos old = comb(helper, 50, 20);
        BlockState top = level.getBlockState(old);
        level.setBlock(old, top.setValue(com.antcolonies.savanna.block.hive.HangingHiveBlock.STAGE, HiveStage.ABANDONED), Block.UPDATE_CLIENTS);
        level.setBlock(old.below(), level.getBlockState(old.below()).setValue(com.antcolonies.savanna.block.hive.HangingHiveBlock.STAGE, HiveStage.ABANDONED), Block.UPDATE_CLIENTS);
        HiveBook.get(level).unbook(old);
        HiveBook.laid(level, laid, 6);
        HiveBook.laid(level, old, 0);
        helper.succeedWhen(() -> {
            HiveBook book = HiveBook.get(level);
            helper.assertTrue(book.emptyHomes().contains(old), "the empty old comb is not on the book's list");
            // (a living hive of a neighbouring test within the game's spacing takes it away: that is the rule too)
            helper.assertTrue(book.at(laid) != null || !(level.getBlockState(laid).getBlock() instanceof HiveBlock), "the laid hive was not taken in");
        });
    }

    /**
     * The balance: of grown trees, how many have a place for a hive (a hollow or a comb), by kind and age. Logged; every
     * baobab and every ancient acacia must, and at least a third of the younger grown umbrella thorns and a quarter of the
     * camel thorns (measured 2026-12-08, {@code WildHiveBalanceTest}: 65 to 83 in 100 umbrella thorns and 38 to 63 camel
     * thorns at 0.6 to 0.8, every one from 1.0).
     */
    @GameTest(template = "arena", timeoutTicks = 40)
    public static void mostGrownTreesHaveAPlaceForAHive(GameTestHelper helper) {
        BlockPos foot = foot(helper);
        StringBuilder log = new StringBuilder();
        for (Object[] k : new Object[][] {{"umbrella_thorn_v2", 0.7, 3}, {"umbrella_thorn_v2", 1.2, 1}, {"camel_thorn_v2", 0.7, 4},
                {"camel_thorn_v2", 1.2, 1}, {"baobab", 0.7, 1}, {"baobab", 1.2, 1}}) {
            String kind = (String) k[0];
            double age = (Double) k[1];
            int share = (Integer) k[2];
            int sites = 0, hollows = 0, n = 24;
            for (long seed = 1; seed <= n; seed++) {
                WildHives.Site s = site(kind, seed, age, foot.offset((int) seed * 7, 0, 0));
                if (s != null) {
                    sites++;
                    hollows += s.kind() == WildHives.Kind.HANGING ? 0 : 1;
                }
            }
            log.append(String.format(" %s %.1f: %d of %d (%d hollows);", kind, age, sites, n, hollows));
            helper.assertTrue(sites * share >= n, kind + " at " + age + ": only " + sites + " of " + n + " trees have a place for a hive");
        }
        SavannaMod.LOGGER.info("[bees] wild hive places:{}", log);
        helper.succeed();
    }

    // ---------------------------------------------------------------- a hollow goes with its tree (BUGS 626)

    private static final String CAMEL = "camel_thorn_v2";

    /** A grown camel thorn in the tree book with a hollow site; null (the test failed) when no seed in 100 has one. */
    private static Forest.Tree hollowTree(GameTestHelper helper, Forest forest, BlockPos foot) {
        long seed = seedWith(CAMEL, 1.0, WildHives.Kind.ACACIA_HOLLOW, foot);
        helper.assertTrue(seed > 0, "no grown camel thorn in 100 with a hollow site");
        Forest.Tree t = forest.add(new Forest.Tree(CAMEL, foot, seed, 1.0, TreeStage.LIVING, -1, Forest.today(helper.getLevel())));
        forest.update(helper.getLevel(), t, Forest.today(helper.getLevel()));
        return t;
    }

    /** A living hive (stage 6) put in the tree's hollow site; its upper block, with its page. */
    private static BlockPos putHollow(GameTestHelper helper, Forest.Tree t) {
        ServerLevel level = helper.getLevel();
        WildHives.Site site = site(CAMEL, t.seed, 1.0, t.foot);
        BlockPos upper = t.foot.offset(site.at());
        String why = HiveBlocks.ACACIA_CAVITY_HIVE.get().put(level, upper, HiveStage.STAGE_6, site.facing(), HiveWall.FULL, false);
        helper.assertTrue(why == null, "the hollow was not put: " + why);
        helper.assertTrue(HiveBook.get(level).at(upper) != null, "the hollow has no page");
        return upper;
    }

    /** Hollow blocks within the tree's reach. */
    private static int hollowsAround(ServerLevel level, BlockPos foot) {
        int n = 0;
        for (BlockPos p : BlockPos.betweenClosed(foot.offset(-20, -2, -20), foot.offset(20, 24, 20))) {
            n += level.getBlockState(p).getBlock() instanceof CavityHiveBlock ? 1 : 0;
        }
        return n;
    }

    /**
     * A hollow lives in its tree's wood (BUGS 626): it stays in the tree dead (its snag), and when the tree falls out of
     * sight it goes with the wood, its page with it, its colony away. The old code left it in the air over the stump.
     */
    @GameTest(template = "arena", timeoutTicks = 200, skyAccess = true)
    public static void aHollowGoesWithItsTreeWhenItFallsOutOfSight(GameTestHelper helper) {
        TestClock.still(helper, 10.0);
        ServerLevel level = helper.getLevel();
        Forest.shapesAtOnce = true;
        Forest forest = Forest.get(level);
        Forest.Tree t = hollowTree(helper, forest, foot(helper));
        BlockPos upper = putHollow(helper, t);
        HiveBook book = HiveBook.get(level);
        helper.assertTrue(forest.killNow(level, t) && t.dead(), "the camel thorn was not killed");
        forest.update(level, t, t.died + 2, t.died + 2.0);
        helper.assertTrue(t.placedStage == TreeStage.SNAG, "two days dead it is not a snag: " + t.placedStage.id);
        helper.assertTrue(level.getBlockState(upper).getBlock() instanceof CavityHiveBlock && book.at(upper) != null,
                "the hollow did not stay in the dead tree: " + level.getBlockState(upper));
        double lies = t.died + TreeLife.stageFrom(TreePlacer.kind(CAMEL), t.seed, TreeStage.FALLEN) + TreeLife.RAIN_WAIT + 0.5;
        forest.update(level, t, (long) Math.floor(lies), lies);
        helper.assertTrue(t.placedStage == TreeStage.FALLEN, "it does not lie: " + t.placedStage.id);
        int left = hollowsAround(level, t.foot);
        helper.assertTrue(left == 0, left + " hollow blocks left where the tree stood (in the air over its stump)");
        helper.assertTrue(book.at(upper) == null && !book.emptyHomes().contains(upper), "the fallen tree's hollow is still in the hive book");
        forest.forgetInside(helper.getBounds());
        helper.succeed();
    }

    /** The same falling in sight (the testing command's fell): the hollow goes as the trunk swings over, its page with it. */
    @GameTest(template = "arena", timeoutTicks = 300, skyAccess = true)
    public static void aHollowGoesWithItsTreeAsItFallsInSight(GameTestHelper helper) {
        TestClock.still(helper, 10.0);
        ServerLevel level = helper.getLevel();
        Forest.shapesAtOnce = true;
        Forest forest = Forest.get(level);
        Forest.Tree t = hollowTree(helper, forest, foot(helper));
        BlockPos upper = putHollow(helper, t);
        helper.assertTrue(forest.fellNow(level, t), "the camel thorn would not fall");
        helper.runAfterDelay(TreeFall.CREAK + TreeFall.DROP + 10, () -> {
            helper.assertTrue(!forest.falling(t) && t.placedStage == TreeStage.FALLEN, "it did not land: " + t.placedStage.id);
            int left = hollowsAround(level, t.foot);
            helper.assertTrue(left == 0, left + " hollow blocks left where the tree stood (in the air over its stump)");
            helper.assertTrue(HiveBook.get(level).at(upper) == null, "the fallen tree's hive still has its page");
            forest.forgetInside(helper.getBounds());
            helper.succeed();
        });
    }
}
