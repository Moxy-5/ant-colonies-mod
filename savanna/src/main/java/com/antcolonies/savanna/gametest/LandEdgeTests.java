package com.antcolonies.savanna.gametest;

import com.antcolonies.colony.LandReady;
import com.antcolonies.savanna.SavannaMod;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Minecraft's own blocks at the edge of land still being made ({@code mixin/TrialChamberEdgeMixin}, BUGS 183). */
@GameTestHolder(SavannaMod.MODID)
@PrefixGameTestTemplate(false)
public class LandEdgeTests {
    /**
     * A vault and a trial spawner at a chunk's edge leave the blocks beside them alone while the next chunk is not made
     * (telling them would freeze the server until it is), and tell them again once it is; a chest there tells them all
     * the while. Seen on a comparator beside each, left wrongly lit: told, it plans to look again.
     */
    @GameTest(template = "arena", timeoutTicks = 20)
    public static void onlyVaultsAndTrialSpawnersWaitForTheLandBesideThem(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos o = helper.absolutePos(new BlockPos(20, 5, 20));
        int edge = o.getX() | 15, z0 = (o.getZ() | 15) - 12;     // the last column of a chunk, clear of its other edges
        Block[] kinds = {Blocks.VAULT, Blocks.TRIAL_SPAWNER, Blocks.CHEST, Blocks.VAULT};
        for (int k = 0; k < kinds.length; k++) {
            int in = k == 3 ? 1 : 0;                             // (the last one block in: Minecraft looks two off, through a full block)
            BlockPos at = new BlockPos(edge - in, o.getY(), z0 + k * 3), comparator = at.west();
            level.setBlock(comparator.below(), Blocks.STONE.defaultBlockState(), 2 | 16);
            level.setBlock(at, kinds[k].defaultBlockState(), 2 | 16);
            level.setBlock(comparator, Blocks.COMPARATOR.defaultBlockState().setValue(net.minecraft.world.level.block.ComparatorBlock.POWERED, true), 2 | 16);
            var block = level.getBlockEntity(at);
            helper.assertTrue(block != null && !level.getBlockTicks().hasScheduledTick(comparator, Blocks.COMPARATOR), "the comparator looks again before anything told it");
            boolean told;
            LandReady.pretendNotReadyForTests(at.east(1 + in), 0, true);
            try {
                block.setChanged();
                told = level.getBlockTicks().hasScheduledTick(comparator, Blocks.COMPARATOR);
            } finally {
                LandReady.pretendNotReadyForTests(at.east(1 + in), 0, false);
            }
            helper.assertTrue(told == (kinds[k] == Blocks.CHEST), kinds[k] + " beside land not made yet: its comparator told " + told);
            block.setChanged();
            helper.assertTrue(level.getBlockTicks().hasScheduledTick(comparator, Blocks.COMPARATOR), kinds[k] + " with the land made: its comparator was not told");
        }
        helper.succeed();
    }
}
