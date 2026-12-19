package com.antcolonies.savanna.worldgen;

import net.minecraft.core.BlockPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;

/**
 * The one rule for sun and shade on the rocky steppe ({@code docs/plans/rocky-steppe.md}, step 3), read from the blocks: a spot lies in the shade
 * under anything that hides the sky (an overhang, a crown), or behind rock two blocks tall close on its south side. Everything that goes by
 * shade asks here: the aloe and the lichen want sun, the sansevieria shade.
 */
public final class RockShade {
    /** How near the rock to the south must be, in blocks. */
    private static final int NEAR = 2;

    private RockShade() {
    }

    public static boolean sunny(LevelReader level, BlockPos pos) {
        if (level.getHeight(Heightmap.Types.MOTION_BLOCKING, pos.getX(), pos.getZ()) > pos.getY()) {
            return false;
        }
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
        for (int off = 1; off <= NEAR; off++) {
            if (stone(level, at.setWithOffset(pos, 0, 0, off)) && stone(level, at.setWithOffset(pos, 0, 1, off))) {
                return false;
            }
        }
        return true;
    }

    private static boolean stone(LevelReader level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        return !state.isAir() && !state.is(BlockTags.LEAVES) && state.isSolidRender(level, pos);
    }
}
