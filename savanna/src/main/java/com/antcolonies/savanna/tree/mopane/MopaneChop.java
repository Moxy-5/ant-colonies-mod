package com.antcolonies.savanna.tree.mopane;

import com.antcolonies.savanna.block.MistletoeBlock;
import com.antcolonies.savanna.block.MopaneLeavesBlock;
import com.antcolonies.savanna.registry.MopaneBlocks;
import com.antcolonies.savanna.tree.cube.CubeChop;
import com.antcolonies.savanna.worldgen.TreePlacer;

import it.unimi.dsi.fastutil.longs.Long2LongOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongArrayList;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;

/**
 * What a chop does to a standing mopane, as {@link CubeChop} for the trees of cubes but block by block: its wood is followed from
 * the ground up, from block to block over sides, edges and corners (its boughs step out cornerwise), and what hangs by nothing any
 * more comes down. Cut through the trunk, the whole tree falls; a bough cut off breaks to the ground with its leaves.
 */
public final class MopaneChop {
    private MopaneChop() {
    }

    /** Whether the trunk is cut through: its top joined to the ground no more. */
    public static boolean through(ServerLevel level, BlockPos foot, TreePlacer.Placed standing) {
        int top = 0;
        for (int i = 0; i < standing.size(); i++) {
            if (standing.xs()[i] == 0 && standing.zs()[i] == 0 && MopaneBlocks.isWood(standing.states()[i])) {
                top = Math.max(top, standing.ys()[i]);
            }
        }
        return !joinedToGround(level, foot, standing).contains(BlockPos.asLong(0, top, 0));
    }

    /** Breaks every block of the tree's wood joined to the ground no more, and what grew nearest to it (leaves, mistletoe). Returns how many. */
    public static int bringDownLoose(ServerLevel level, BlockPos foot, TreePlacer.Placed standing) {
        LongOpenHashSet held = joinedToGround(level, foot, standing);
        Long2LongOpenHashMap bough = CubeChop.boughs(standing, i -> MopaneBlocks.isWood(standing.states()[i]));
        int broken = 0;
        for (int i = 0; i < standing.size(); i++) {
            long at = BlockPos.asLong(standing.xs()[i], standing.ys()[i], standing.zs()[i]);
            BlockPos pos = foot.offset(standing.xs()[i], standing.ys()[i], standing.zs()[i]);
            BlockState there = level.getBlockState(pos);
            if (!held.contains(bough.getOrDefault(at, at))
                    && (MopaneBlocks.isWood(there) || there.getBlock() instanceof MopaneLeavesBlock || there.getBlock() instanceof MistletoeBlock)) {
                level.destroyBlock(pos, true);
                broken++;
            }
        }
        return broken;
    }

    /** The places of the tree's wood still there (one under the soil counts) and joined down to the ground. */
    private static LongOpenHashSet joinedToGround(ServerLevel level, BlockPos foot, TreePlacer.Placed standing) {
        LongOpenHashSet there = new LongOpenHashSet(), out = new LongOpenHashSet();
        LongArrayList todo = new LongArrayList();
        for (int i = 0; i < standing.size(); i++) {
            if (!MopaneBlocks.isWood(standing.states()[i])) {
                continue;
            }
            long at = BlockPos.asLong(standing.xs()[i], standing.ys()[i], standing.zs()[i]);
            BlockState state = level.getBlockState(foot.offset(standing.xs()[i], standing.ys()[i], standing.zs()[i]));
            boolean own = MopaneBlocks.isWood(state), soil = !own && standing.ys()[i] <= 1 && !TreePlacer.isOpen(state);
            if (own || soil) {
                there.add(at);
                if (soil || standing.ys()[i] == 0) {
                    out.add(at);
                    todo.add(at);
                }
            }
        }
        for (int i = 0; i < todo.size(); i++) {
            long c = todo.getLong(i);
            for (int dx = -1; dx <= 1; dx++) {
                for (int dy = -1; dy <= 1; dy++) {
                    for (int dz = -1; dz <= 1; dz++) {
                        long n = BlockPos.offset(c, dx, dy, dz);
                        if (there.contains(n) && out.add(n)) {
                            todo.add(n);
                        }
                    }
                }
            }
        }
        return out;
    }
}
