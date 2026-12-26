package com.antcolonies.savanna.driver;

import com.antcolonies.colony.LandReady;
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
    /** So many blocks on end with no ground she still finds a way round ({@link #runs}). */
    private static final int TRUNK = 3;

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

    /** Ground all the way between the two, with no water and no cliff in it. */
    public static boolean between(Level level, BlockPos a, BlockPos b) {
        int steps = Math.max(Math.abs(b.getX() - a.getX()), Math.abs(b.getZ() - a.getZ()));
        BlockPos at = a;
        for (int i = 1; i <= steps; i++) {
            BlockPos next = nearest(level, BlockPos.containing(a.getX() + 0.5 + (b.getX() - a.getX()) * i / (double) steps, at.getY(),
                    a.getZ() + 0.5 + (b.getZ() - a.getZ()) * i / (double) steps));
            if (next == null || Math.abs(next.getY() - at.getY()) > 2) {
                return false;
            }
            at = next;
        }
        return true;
    }

    /**
     * How far one could walk from there this way (radians, 0 is east, a quarter turn on is south) before water or a cliff, at most so far (blocks).
     * What is only as wide as a trunk she goes round; land that is not loaded counts as ground.
     */
    public static int runs(Level level, BlockPos from, double way, int most) {
        BlockPos at = from;
        int none = 0;
        for (int i = 1; i <= most; i++) {
            BlockPos there = BlockPos.containing(from.getX() + 0.5 + Math.cos(way) * i, at.getY(), from.getZ() + 0.5 + Math.sin(way) * i);
            if (!LandReady.at(level, there)) {
                return most;
            }
            BlockPos next = nearest(level, there);
            if (next != null && Math.abs(next.getY() - at.getY()) <= 2) {
                at = next;
                none = 0;
            } else if (++none > TRUNK) {
                return i - none;
            }
        }
        return most;
    }

    private static boolean is(Level level, LevelCellMap map, BlockPos cell) {
        return map.isOpen(cell) && map.isSolidFace(cell.below(), Direction.UP) && !level.getBlockState(cell.below()).is(TreeBlocks.TREE_WOOD)
                && !level.getBlockState(cell.below()).is(BlockTags.LOGS) && !level.getBlockState(cell.below()).is(BlockTags.LEAVES);
    }
}
