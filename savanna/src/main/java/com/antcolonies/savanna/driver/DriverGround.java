package com.antcolonies.savanna.driver;

import com.antcolonies.nav.LevelCellMap;
import com.antcolonies.savanna.registry.TreeBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.Level;

import org.jetbrains.annotations.Nullable;

/** The ground driver ants walk and search on: never a branch of the tree over it. */
public final class DriverGround {
    /** It is looked for at most so far over or under the height given (blocks). */
    private static final int RISES = 5;

    private DriverGround() {
    }

    /** The highest ground in this column, near the height given. Null: none to stand on. */
    @Nullable
    public static BlockPos highest(Level level, BlockPos at) {
        LevelCellMap map = new LevelCellMap(level);
        for (int y = RISES; y >= -RISES; y--) {
            if (is(level, map, at.above(y))) {
                return at.above(y);
            }
        }
        return null;
    }

    /** The same, but the one nearest to the height given: under a roof the floor, not the roof. */
    @Nullable
    public static BlockPos nearest(Level level, BlockPos at) {
        LevelCellMap map = new LevelCellMap(level);
        for (int y = 0; y <= RISES; y++) {
            if (is(level, map, at.above(y))) {
                return at.above(y);
            }
            if (is(level, map, at.below(y))) {
                return at.below(y);
            }
        }
        return null;
    }

    private static boolean is(Level level, LevelCellMap map, BlockPos cell) {
        return map.isOpen(cell) && map.isSolidFace(cell.below(), Direction.UP) && !level.getBlockState(cell.below()).is(TreeBlocks.TREE_WOOD)
                && !level.getBlockState(cell.below()).is(BlockTags.LOGS) && !level.getBlockState(cell.below()).is(BlockTags.LEAVES);
    }
}
