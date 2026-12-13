package com.antcolonies.savanna.tree.leadwood;

import com.antcolonies.savanna.block.AcaciaLimbBlockEntity;
import com.antcolonies.savanna.block.LeadwoodLimbBlock;
import com.antcolonies.savanna.worldgen.TreePlacer;

import it.unimi.dsi.fastutil.longs.LongArrayList;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;

/**
 * What a chop does to a standing leadwood: its wood is read cube by cube from the ground up, and what is joined to the
 * ground no more comes down. Cut through the trunk, the whole tree falls (the tree book's, {@code Forest}); cut off higher
 * up, the bough breaks to the ground under it.
 */
public final class LeadwoodChop {
    private LeadwoodChop() {
    }

    /** Whether the trunk is cut through: the tree's hold on the ground, a little over half way up the trunk, is gone. */
    public static boolean through(ServerLevel level, BlockPos foot, TreePlacer.Placed standing, long seed) {
        LongOpenHashSet held = joinedToGround(level, foot, standing);
        for (long c : LeadwoodShape.held(seed)) {
            if (held.contains(c)) {
                return false;
            }
        }
        return true;
    }

    /** Breaks every block of the tree whose wood is joined to the ground no more (a bough sawn off). Returns how many. */
    public static int bringDownLoose(ServerLevel level, BlockPos foot, TreePlacer.Placed standing) {
        LongOpenHashSet held = new LongOpenHashSet();
        for (long c : joinedToGround(level, foot, standing)) {
            held.add(BlockPos.asLong(BlockPos.getX(c) >> 2, BlockPos.getY(c) >> 2, BlockPos.getZ(c) >> 2));
        }
        int broken = 0;
        for (int i = 0; i < standing.size(); i++) {
            BlockPos pos = foot.offset(standing.xs()[i], standing.ys()[i], standing.zs()[i]);
            if (!held.contains(BlockPos.asLong(standing.xs()[i], standing.ys()[i], standing.zs()[i]))
                    && level.getBlockState(pos).getBlock() instanceof LeadwoodLimbBlock) {
                level.destroyBlock(pos, true);
                broken++;
            }
        }
        return broken;
    }

    /** The cells of the tree still there (a block of it under the soil counts) and joined face to face down to the ground. */
    private static LongOpenHashSet joinedToGround(ServerLevel level, BlockPos foot, TreePlacer.Placed standing) {
        LongOpenHashSet there = new LongOpenHashSet(), held = new LongOpenHashSet();
        LongArrayList todo = new LongArrayList();
        for (int i = 0; i < standing.size(); i++) {
            BlockPos pos = foot.offset(standing.xs()[i], standing.ys()[i], standing.zs()[i]);
            BlockState state = level.getBlockState(pos);
            boolean own = state.getBlock() instanceof LeadwoodLimbBlock, soil = !own && !TreePlacer.isOpen(state);
            if (!own && !soil) {
                continue;
            }
            long cubes = own && level.getBlockEntity(pos) instanceof AcaciaLimbBlockEntity be ? be.cubes().all() : standing.cubesAt(i).all();
            for (int b = 0; b < 64; b++) {
                if ((cubes >>> b & 1) != 0) {
                    long c = BlockPos.asLong(standing.xs()[i] * 4 + (b & 3), standing.ys()[i] * 4 + (b >> 4), standing.zs()[i] * 4 + (b >> 2 & 3));
                    there.add(c);
                    if (soil && standing.ys()[i] <= 1 || BlockPos.getY(c) == 0) {
                        held.add(c);
                        todo.add(c);
                    }
                }
            }
        }
        while (!todo.isEmpty()) {
            long c = todo.removeLong(todo.size() - 1);
            for (Direction d : Direction.values()) {
                long n = BlockPos.offset(c, d);
                if (there.contains(n) && held.add(n)) {
                    todo.add(n);
                }
            }
        }
        return held;
    }
}
