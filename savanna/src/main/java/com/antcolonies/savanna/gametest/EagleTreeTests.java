package com.antcolonies.savanna.gametest;

import static com.antcolonies.savanna.gametest.MartialEagleTests.FEET;

import java.util.ArrayList;
import java.util.Random;

import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.block.EagleEggBlock;
import com.antcolonies.savanna.block.EagleNestBlock;
import com.antcolonies.savanna.block.EagleStickBlock;
import com.antcolonies.savanna.registry.SavannaEntities;
import com.antcolonies.savanna.tree.Forest;
import com.antcolonies.savanna.tree.GroundSticks;
import com.antcolonies.savanna.tree.TreeFall;
import com.antcolonies.savanna.tree.TreeLife;
import com.antcolonies.savanna.tree.TreeStage;
import com.antcolonies.savanna.worldgen.EagleNests;
import com.antcolonies.savanna.worldgen.TreePlacer;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The martial eagle's nest and its tree (review round 13: R13-5, R13-15, R13-21): the nest stands as long as its tree's
 * wood is under it and comes down with it, and the tree drops its sticks where an eagle can take them.
 */
@GameTestHolder(SavannaMod.MODID)
@PrefixGameTestTemplate(false)
public class EagleTreeTests {
    private static final int MIDDLE = 32;

    private static BlockPos foot(GameTestHelper helper) {
        MartialEagleTests.field(helper.getLevel(), helper.absolutePos(BlockPos.ZERO), 0, 0, 64, 64);
        return helper.absolutePos(new BlockPos(MIDDLE, FEET, MIDDLE));
    }

    private static boolean nestAndEgg(ServerLevel level, BlockPos nest) {
        return level.getBlockState(nest).getBlock() instanceof EagleNestBlock && EagleEggBlock.egg(level, nest);
    }

    private static boolean bothGone(ServerLevel level, BlockPos nest) {
        return !(level.getBlockState(nest).getBlock() instanceof EagleNestBlock)
                && !(level.getBlockState(nest.above()).getBlock() instanceof EagleEggBlock);
    }

    /**
     * Every kind of tree a nest is laid in (grown, by the finder that lays new land's): the nest stands where it was laid
     * when the blocks round it are read again; old shells rise with the cup as it is topped up to its last step; it and its
     * egg stand on the wood charred by a fire and through the tree's standing dead stages, and both go when the tree falls
     * or slumps out of sight (the tree book's way, {@code TreePlacer.grow}).
     */
    @GameTest(template = "arena", timeoutTicks = 200, skyAccess = true)
    public static void anEagleNestStandsOnItsTreesWoodAndGoesWithIt(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos foot = foot(helper);
        for (String kind : new String[] {"umbrella_thorn_v2", "camel_thorn_v2", "baobab"}) {
            long seed = 1;
            while (seed < 40 && EagleNests.site(TreePlacer.placed(kind, seed, 1.0, TreeStage.LIVING)) == null) {
                seed++;
            }
            TreePlacer.Placed now = TreePlacer.placed(kind, seed, 1.0, TreeStage.LIVING);
            TreePlacer.place(level, now, foot, now.box(foot), Block.UPDATE_CLIENTS);
            BlockPos nest = EagleNests.putEmpty(level, now, foot, EagleNestBlock.OLD - 1);
            helper.assertTrue(nest != null, kind + ": no nest laid");
            BlockState laid = level.getBlockState(nest);
            helper.assertTrue(Block.updateFromNeighbourShapes(laid, level, nest) == laid, kind + ": the nest just laid does not stand on "
                    + level.getBlockState(nest.below()));

            EagleEggBlock.leaveShells(level, nest.above());
            helper.assertTrue(level.getBlockState(nest.above()).getValue(EagleEggBlock.LOW), kind + ": no shells low in the cup");
            level.setBlock(nest, laid.setValue(EagleNestBlock.BUILD, EagleNestBlock.OLD), Block.UPDATE_ALL);
            helper.assertTrue(!level.getBlockState(nest.above()).getValue(EagleEggBlock.LOW), kind + ": the shells lie under the topped-up cup's floor");

            helper.assertTrue(EagleEggBlock.lay(level, nest, SavannaEntities.MARTIAL_EAGLE.get()), kind + ": no egg laid");
            BlockState wood = level.getBlockState(nest.below()), burnt = TreePlacer.burnt(wood);
            helper.assertTrue(burnt != null && !burnt.equals(wood), kind + ": " + wood + " does not char");
            level.setBlock(nest.below(), burnt, Block.UPDATE_CLIENTS);
            helper.assertTrue(nestAndEgg(level, nest), kind + ": the nest went as the wood under it charred");

            boolean baobab = kind.equals("baobab");
            TreeStage[] dead = baobab ? new TreeStage[] {TreeStage.SLUMP}
                    : new TreeStage[] {TreeStage.SNAG, TreeStage.MUD, TreeStage.SHED, TreeStage.FALLEN};
            for (TreeStage stage : dead) {
                TreePlacer.Placed next = TreePlacer.placed(kind, seed, 1.0, stage, TreeLife.fullStep(stage));
                boolean down = stage == TreeStage.FALLEN || stage == TreeStage.SLUMP;
                TreePlacer.grow(level, now, next, foot, Block.UPDATE_ALL, new ArrayList<>(), null, !down);
                now = next;
                helper.assertTrue(down ? bothGone(level, nest) : nestAndEgg(level, nest), kind + " " + stage.id + ": the nest's cell holds "
                        + level.getBlockState(nest) + ", the egg's " + level.getBlockState(nest.above()) + ", on " + level.getBlockState(nest.below()));
            }
            TreePlacer.remove(level, now, foot, Block.UPDATE_CLIENTS);
        }
        helper.succeed();
    }

    /**
     * An eagle tree falling in sight (drawn swinging over, {@code tree/TreeFall}): its nest and egg come down as its
     * standing wood is taken away, the nest as a lined one's 7 sticks.
     */
    @GameTest(template = "arena", timeoutTicks = 300, skyAccess = true)
    public static void anEagleNestComesDownAsItsTreeFallsInSight(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos foot = foot(helper);
        Forest.shapesAtOnce = true;
        Forest forest = Forest.get(level);
        long base = Forest.today(level);
        Forest.Tree t = forest.add(new Forest.Tree(EagleNestTests.TREE, foot, EagleNestTests.TREE_SEED, 1.0, TreeStage.LIVING, -1, base));
        forest.update(level, t, base);
        BlockPos nest = EagleNests.putEmpty(level, TreePlacer.placed(EagleNestTests.TREE, EagleNestTests.TREE_SEED, 1.0, TreeStage.LIVING), foot,
                EagleNestBlock.LINED);
        helper.assertTrue(nest != null && EagleEggBlock.lay(level, nest, SavannaEntities.MARTIAL_EAGLE.get()), "no nest with an egg in the test tree");
        helper.assertTrue(forest.fellNow(level, t), "the tree would not fall");
        helper.assertTrue(nestAndEgg(level, nest), "the nest went before its tree fell");
        helper.runAfterDelay(TreeFall.CREAK + 10, () -> {
            helper.assertTrue(forest.falling(t), "the tree is not falling");
            helper.assertTrue(bothGone(level, nest), "left in the air: " + level.getBlockState(nest) + ", " + level.getBlockState(nest.above()));
            int sticks = level.getEntitiesOfClass(ItemEntity.class, new AABB(nest).inflate(4.0, 24.0, 4.0), i -> i.getItem().is(Items.STICK))
                    .stream().mapToInt(i -> i.getItem().getCount()).sum();
            helper.assertTrue(sticks == EagleNestBlock.LINED / 4, "the nest came down as " + sticks + " sticks");
            forest.forgetInside(helper.getBounds());
            helper.succeed();
        });
    }

    /** A grown thorn's sticks, dropped till no more fall, all lie under open sky, where an eagle looks for them. */
    @GameTest(template = "arena", timeoutTicks = 200, skyAccess = true)
    public static void anAcaciaDropsItsSticksWhereAnEagleCanTakeThem(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos foot = foot(helper);
        TreePlacer.Placed tree = TreePlacer.placed(EagleNestTests.TREE, EagleNestTests.TREE_SEED, 1.0, TreeStage.LIVING);
        TreePlacer.place(level, tree, foot, tree.box(foot), Block.UPDATE_CLIENTS);
        for (int i = 0; i < GroundSticks.MOST_ROUND; i++) {
            helper.assertTrue(GroundSticks.drop(level, foot, tree, new Random(i), TreePlacer.kind(EagleNestTests.TREE).trunk().radius()),
                    "stick " + i + " did not fall");
        }
        int open = 0;
        for (BlockPos p : BlockPos.betweenClosed(foot.offset(-30, 0, -30), foot.offset(30, 0, 30))) {
            if (level.getBlockState(p).getBlock() instanceof EagleStickBlock) {
                helper.assertTrue(level.getHeight(Heightmap.Types.WORLD_SURFACE, p.getX(), p.getZ()) == p.getY() + 1, "a stick under the crown at " + p.subtract(foot));
                open++;
            }
        }
        helper.assertTrue(open >= GroundSticks.MOST_ROUND - 1, "only " + open + " sticks lie round the tree");   // (two may fall on one spot)
        helper.succeed();
    }
}
