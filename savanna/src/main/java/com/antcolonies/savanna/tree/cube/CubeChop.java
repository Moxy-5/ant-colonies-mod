package com.antcolonies.savanna.tree.cube;

import com.antcolonies.savanna.block.AcaciaLeavesBlock;
import com.antcolonies.savanna.block.AcaciaLimbBlockEntity;
import com.antcolonies.savanna.block.CubeWoodBlock;
import com.antcolonies.savanna.worldgen.TreePlacer;

import it.unimi.dsi.fastutil.longs.Long2LongOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongArrayList;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;

/**
 * What a chop does to a standing tree of cubes ({@link CubeTree}): its wood is read cube by cube from the ground up, and
 * what is joined to the ground no more comes down. Cut through the trunk, the whole tree falls (the tree book's, {@code
 * Forest}); cut off higher up, the bough breaks to the ground under it, its leaves with it.
 */
public final class CubeChop {
    private CubeChop() {
    }

    /** Whether the trunk is cut through: the tree's hold on the ground ({@link CubeTree#held}) is gone. */
    public static boolean through(ServerLevel level, BlockPos foot, TreePlacer.Placed standing, LongOpenHashSet held) {
        LongOpenHashSet joined = joinedToGround(level, foot, standing);
        for (long c : held) {
            if (joined.contains(c)) {
                return false;
            }
        }
        return true;
    }

    /**
     * Breaks every block of the tree whose wood is joined to the ground no more (a bough sawn off), and the leaves that
     * grew on it: a leaf goes with the wood nearest it in the whole tree. Returns how many.
     */
    public static int bringDownLoose(ServerLevel level, BlockPos foot, TreePlacer.Placed standing) {
        LongOpenHashSet held = new LongOpenHashSet();
        for (long c : joinedToGround(level, foot, standing)) {
            held.add(BlockPos.asLong(BlockPos.getX(c) >> 2, BlockPos.getY(c) >> 2, BlockPos.getZ(c) >> 2));
        }
        Long2LongOpenHashMap bough = boughs(standing, i -> standing.cubesAt(i) != null);
        int broken = 0;
        for (int i = 0; i < standing.size(); i++) {
            BlockPos pos = foot.offset(standing.xs()[i], standing.ys()[i], standing.zs()[i]);
            long at = BlockPos.asLong(standing.xs()[i], standing.ys()[i], standing.zs()[i]);
            if (!held.contains(bough.getOrDefault(at, at)) && (standing.cubesAt(i) == null ? level.getBlockState(pos).getBlock() instanceof AcaciaLeavesBlock
                    : level.getBlockState(pos).getBlock() instanceof CubeWoodBlock)) {
                level.destroyBlock(pos, true);
                broken++;
            }
        }
        return broken;
    }

    /** For every block of a standing tree (from its foot) the block of wood ({@code wood}, by its number) nearest it, stepping through the tree; a block of wood is its own. */
    public static Long2LongOpenHashMap boughs(TreePlacer.Placed standing, java.util.function.IntPredicate wood) {
        LongOpenHashSet all = new LongOpenHashSet();
        Long2LongOpenHashMap bough = new Long2LongOpenHashMap();
        LongArrayList todo = new LongArrayList();
        for (int i = 0; i < standing.size(); i++) {
            long at = BlockPos.asLong(standing.xs()[i], standing.ys()[i], standing.zs()[i]);
            all.add(at);
            if (wood.test(i)) {
                bough.put(at, at);
                todo.add(at);
            }
        }
        for (int i = 0; i < todo.size(); i++) {
            long c = todo.getLong(i);
            for (Direction d : Direction.values()) {
                long n = BlockPos.offset(c, d);
                if (all.contains(n) && !bough.containsKey(n)) {
                    bough.put(n, bough.get(c));
                    todo.add(n);
                }
            }
        }
        return bough;
    }

    /** The cells of the tree still there (a block of it under the soil counts) and joined face to face down to the ground. */
    private static LongOpenHashSet joinedToGround(ServerLevel level, BlockPos foot, TreePlacer.Placed standing) {
        LongOpenHashSet there = new LongOpenHashSet(), ground = new LongOpenHashSet();
        for (int i = 0; i < standing.size(); i++) {
            if (standing.cubesAt(i) == null) {
                continue;                                    // a leaf
            }
            BlockPos pos = foot.offset(standing.xs()[i], standing.ys()[i], standing.zs()[i]);
            BlockState state = level.getBlockState(pos);
            boolean own = state.getBlock() instanceof CubeWoodBlock, soil = !own && !TreePlacer.isOpen(state);
            if (!own && !soil) {
                continue;
            }
            long cubes = own && level.getBlockEntity(pos) instanceof AcaciaLimbBlockEntity be ? be.cubes().all() : standing.cubesAt(i).all();
            for (int b = 0; b < 64; b++) {
                if ((cubes >>> b & 1) != 0) {
                    long c = BlockPos.asLong(standing.xs()[i] * 4 + (b & 3), standing.ys()[i] * 4 + (b >> 4), standing.zs()[i] * 4 + (b >> 2 & 3));
                    there.add(c);
                    if (soil && standing.ys()[i] <= 1 || BlockPos.getY(c) == 0) {
                        ground.add(c);
                    }
                }
            }
        }
        return CubeTree.reached(there, ground);
    }
}
