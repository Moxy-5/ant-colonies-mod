package com.antcolonies.savanna.bee;

import com.antcolonies.savanna.block.hive.CavityHiveBlock;
import com.antcolonies.savanna.block.hive.HiveBlock;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Whether a wild hive is smoked (the bees' plan {@code docs/plans/honey-bees-game.md}, stage 5, part A; the one judge
 * of it). Smoke hides the guards' alarm smell and sends the bees into the comb to gorge, so a smoked hive parts its
 * curtain, is never angered and sends no bees out.
 *
 * <p>A hanging comb: a lit campfire under its lowest block by Minecraft's own rule for its bees
 * ({@link CampfireBlock#isSmokeyPos}: within 5 blocks below, through blocks that let smoke by), so players know it. A
 * hollow: a lit campfire on the ground in front of its entrance (my pick, the honey hunter's fire at the slit): 1 to
 * {@link #FRONT} blocks out from its face, one to either side, at its lower block's height or one under. Nothing else
 * counts (a grass fire near a hive is a reason to leave, stage 6).
 */
public final class HiveSmoke {
    /** How far out in front of a hollow's entrance its fire may burn (blocks). */
    static final int FRONT = 3;

    private HiveSmoke() {
    }

    /** Whether the hive whose upper block is at {@code upper} is smoked now. */
    public static boolean smoked(Level level, BlockPos upper) {
        BlockState s = level.getBlockState(upper);
        if (!(s.getBlock() instanceof HiveBlock hive) || !HiveBlock.upper(s)) {
            return false;
        }
        BlockPos lowest = hive.twoBlocks(s) ? upper.below() : upper;
        if (!(hive instanceof CavityHiveBlock)) {
            return CampfireBlock.isSmokeyPos(level, lowest);
        }
        Direction out = s.getValue(HiveBlock.FACING), side = out.getClockWise();
        for (int d = 1; d <= FRONT; d++) {
            for (int w = -1; w <= 1; w++) {
                for (int dy = -1; dy <= 0; dy++) {
                    BlockState f = level.getBlockState(lowest.relative(out, d).relative(side, w).above(dy));
                    if (CampfireBlock.isLitCampfire(f)) {
                        return true;
                    }
                }
            }
        }
        return false;
    }
}
