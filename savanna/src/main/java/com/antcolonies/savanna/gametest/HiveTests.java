package com.antcolonies.savanna.gametest;

import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.block.hive.CavityHiveBlock;
import com.antcolonies.savanna.block.hive.HangingHiveBlock;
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
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The honey bees' hives as blocks (the bees' plan {@code docs/plans/honey-bees-game.md}, stage 1): a hanging comb hangs
 * from wood reaching down to its block's underside and falls with it, takes its lower block from stage 3 on, the two
 * halves of a hive go together, a hollow-tree hive takes the place of two trunk blocks, and the command puts a hive
 * under the block the runner looks at. (The wall of bees is the client's picture: {@code HiveModelsTest} checks its
 * files, the film its look.)
 */
@GameTestHolder(SavannaMod.MODID)
@PrefixGameTestTemplate(false)
public class HiveTests {
    private static final int FLOOR = 1;

    private static void floor(GameTestHelper helper) {
        for (int x = 0; x < 12; x++) {
            for (int z = 0; z < 12; z++) {
                helper.setBlock(new BlockPos(x, FLOOR, z), Blocks.GRASS_BLOCK);
            }
        }
    }

    private static boolean hive(ServerLevel level, BlockPos p, boolean upper) {
        BlockState s = level.getBlockState(p);
        return s.getBlock() instanceof HiveBlock && HiveBlock.upper(s) == upper;
    }

    @GameTest(template = "arena", timeoutTicks = 40, skyAccess = true)
    public static void aHangingCombHangsFromWoodAndFallsWithIt(GameTestHelper helper) {
        floor(helper);
        ServerLevel level = helper.getLevel();
        HangingHiveBlock hanging = HiveBlocks.HANGING_HIVE.get();
        BlockPos log = helper.absolutePos(new BlockPos(3, 7, 3)), upper = log.below();
        level.setBlockAndUpdate(log, Blocks.ACACIA_LOG.defaultBlockState());
        String why = hanging.put(level, upper, HiveStage.STAGE_6, Direction.EAST, HiveWall.FULL, false);
        helper.assertTrue(why == null, "a mature comb under a log: " + why);
        helper.assertTrue(hive(level, upper, true) && hive(level, upper.below(), false), "the mature comb takes two blocks");
        BlockState top = level.getBlockState(upper);
        helper.assertTrue(top.getValue(HiveBlock.FACING) == Direction.EAST && top.getValue(HangingHiveBlock.STAGE) == HiveStage.STAGE_6,
                "its upper block is " + top);
        AABB outline = top.getShape(level, upper).bounds();
        helper.assertTrue(outline.maxY > 0.99 && outline.getXsize() > 0.5, "its upper block's outline reaches the log: " + outline);
        // smaller again: one block, the lower one gone; bigger again: two
        hanging.put(level, upper, HiveStage.STAGE_1, Direction.EAST, HiveWall.FULL, false);
        helper.assertTrue(hive(level, upper, true) && level.getBlockState(upper.below()).isAir(), "a stage 1 comb is one block");
        hanging.put(level, upper, HiveStage.STAGE_7, Direction.EAST, HiveWall.THINNED, false);
        helper.assertTrue(hive(level, upper.below(), false) && level.getBlockState(upper.below()).getValue(HiveBlock.WALL) == HiveWall.THINNED,
                "a swarming comb, thinned, takes two blocks with its wall on both");
        // the log gone, the comb falls
        level.destroyBlock(log, false);
        helper.assertTrue(level.getBlockState(upper).isAir() && level.getBlockState(upper.below()).isAir(),
                "the log broken left " + level.getBlockState(upper) + " and " + level.getBlockState(upper.below()));
        helper.succeed();
    }

    @GameTest(template = "arena", timeoutTicks = 40, skyAccess = true)
    public static void aCombHangsOnlyWhereWoodReachesTheUnderside(GameTestHelper helper) {
        floor(helper);
        ServerLevel level = helper.getLevel();
        HangingHiveBlock hanging = HiveBlocks.HANGING_HIVE.get();
        Object[][] holds = {
                {Blocks.AIR.defaultBlockState(), false},
                {Blocks.ACACIA_LEAVES.defaultBlockState(), false},
                {Blocks.ACACIA_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.TOP), false},
                {Blocks.ACACIA_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.BOTTOM), true},
                {Blocks.ACACIA_FENCE.defaultBlockState(), true},
                {Blocks.STONE.defaultBlockState(), true},
                {Blocks.ACACIA_LOG.defaultBlockState(), true}};
        int x = 1;
        for (Object[] h : holds) {
            BlockState above = (BlockState) h[0];
            BlockPos at = helper.absolutePos(new BlockPos(x, 7, 6)), upper = at.below();
            level.setBlockAndUpdate(at, above);
            String why = hanging.put(level, upper, HiveStage.STAGE_3, Direction.NORTH, HiveWall.FULL, false);
            boolean put = why == null;
            helper.assertTrue(put == (Boolean) h[1], "a comb under " + above + (put ? " was put" : " was refused: " + why));
            helper.assertTrue(put == hive(level, upper, true), "under " + above + ": the block is " + level.getBlockState(upper));
            x++;
        }
        // something in the way of the lower block: refused, nothing put
        BlockPos log = helper.absolutePos(new BlockPos(9, 7, 9));
        level.setBlockAndUpdate(log, Blocks.ACACIA_LOG.defaultBlockState());
        level.setBlockAndUpdate(log.below(2), Blocks.STONE.defaultBlockState());
        String why = hanging.put(level, log.below(), HiveStage.STAGE_6, Direction.NORTH, HiveWall.FULL, false);
        helper.assertTrue(why != null && level.getBlockState(log.below()).isAir(), "a mature comb over stone: " + why);
        helper.succeed();
    }

    @GameTest(template = "arena", timeoutTicks = 40, skyAccess = true)
    public static void aHivesTwoHalvesGoTogether(GameTestHelper helper) {
        floor(helper);
        ServerLevel level = helper.getLevel();
        // a hanging comb broken at its lower block
        BlockPos log = helper.absolutePos(new BlockPos(2, 7, 2));
        level.setBlockAndUpdate(log, Blocks.ACACIA_LOG.defaultBlockState());
        HiveBlocks.HANGING_HIVE.get().put(level, log.below(), HiveStage.STAGE_5, Direction.SOUTH, HiveWall.FULL, false);
        level.destroyBlock(log.below(2), false);
        helper.assertTrue(level.getBlockState(log.below()).isAir(), "its lower block broken left " + level.getBlockState(log.below()));
        // a hollow-tree hive in a trunk of logs: two trunk blocks become the hive, opened
        CavityHiveBlock baobab = HiveBlocks.BAOBAB_CAVITY_HIVE.get();
        BlockPos foot = helper.absolutePos(new BlockPos(6, FLOOR + 1, 6));
        for (int y = 0; y < 5; y++) {
            level.setBlockAndUpdate(foot.above(y), Blocks.ACACIA_LOG.defaultBlockState());
        }
        BlockPos upper = foot.above(2);
        String why = baobab.put(level, upper, HiveStage.STAGE_7, Direction.WEST, HiveWall.PARTED, true);
        helper.assertTrue(why == null, "a hollow in the trunk: " + why);
        BlockState top = level.getBlockState(upper), bottom = level.getBlockState(upper.below());
        helper.assertTrue(top.is(baobab) && top.getValue(HiveBlock.HALF) == DoubleBlockHalf.UPPER && top.getValue(CavityHiveBlock.OPENED)
                && bottom.is(baobab) && bottom.getValue(HiveBlock.HALF) == DoubleBlockHalf.LOWER && bottom.getValue(CavityHiveBlock.OPENED)
                && top.getValue(CavityHiveBlock.STAGE) == HiveStage.STAGE_7 && top.getValue(HiveBlock.WALL) == HiveWall.PARTED,
                "the hollow is " + top + " over " + bottom);
        helper.assertTrue(level.getBlockState(upper.above()).is(Blocks.ACACIA_LOG) && level.getBlockState(upper.below(2)).is(Blocks.ACACIA_LOG),
                "the trunk above and below is still there");
        level.destroyBlock(upper, false);
        helper.assertTrue(level.getBlockState(upper.below()).isAir(), "its upper block broken left " + level.getBlockState(upper.below()));
        baobab.put(level, upper, HiveStage.STAGE_1, Direction.WEST, HiveWall.FULL, false);
        level.destroyBlock(upper.below(), false);
        helper.assertTrue(level.getBlockState(upper).isAir(), "its lower block broken left " + level.getBlockState(upper));
        helper.succeed();
    }

    @GameTest(template = "arena", timeoutTicks = 40, skyAccess = true)
    public static void theCommandHangsACombUnderTheBlockLookedAt(GameTestHelper helper) {
        floor(helper);
        ServerLevel level = helper.getLevel();
        BlockPos log = helper.absolutePos(new BlockPos(5, 8, 5));
        level.setBlockAndUpdate(log, Blocks.ACACIA_LOG.defaultBlockState());
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        player.moveTo(log.getX() + 0.5, helper.absolutePos(new BlockPos(5, FLOOR + 1, 5)).getY(), log.getZ() + 0.5, 0, -90);
        level.getServer().getCommands().performPrefixedCommand(player.createCommandSourceStack().withSuppressedOutput().withPermission(2),
                "antcolonies hive hanging stage_4 north thinned");
        BlockState top = level.getBlockState(log.below());
        helper.assertTrue(top.is(HiveBlocks.HANGING_HIVE.get()) && top.getValue(HangingHiveBlock.STAGE) == HiveStage.STAGE_4
                && top.getValue(HiveBlock.FACING) == Direction.NORTH && top.getValue(HiveBlock.WALL) == HiveWall.THINNED
                && hive(level, log.below(2), false), "the command's comb: " + top + " over " + level.getBlockState(log.below(2)));
        // a hollow put where the player looks at a trunk block from the side, its entrance out of that face
        BlockPos trunk = helper.absolutePos(new BlockPos(9, FLOOR + 2, 5));
        level.setBlockAndUpdate(trunk, Blocks.ACACIA_LOG.defaultBlockState());
        level.setBlockAndUpdate(trunk.below(), Blocks.ACACIA_LOG.defaultBlockState());
        player.moveTo(trunk.getX() - 3 + 0.5, trunk.getY() - 1.62 + 0.5, trunk.getZ() + 0.5, -90, 0);   // eye level with it, looking east
        player.setYHeadRot(-90);                // a mob looks the way its head turns, not its body
        player.yHeadRotO = -90;
        level.getServer().getCommands().performPrefixedCommand(player.createCommandSourceStack().withSuppressedOutput().withPermission(2),
                "antcolonies hive acacia stage_6");
        BlockState hollow = level.getBlockState(trunk);
        helper.assertTrue(hollow.is(HiveBlocks.ACACIA_CAVITY_HIVE.get()) && hollow.getValue(HiveBlock.FACING) == Direction.WEST
                && !hollow.getValue(CavityHiveBlock.OPENED) && hive(level, trunk.below(), false),
                "the command's hollow: " + hollow + " over " + level.getBlockState(trunk.below()));
        helper.succeed();
    }
}
