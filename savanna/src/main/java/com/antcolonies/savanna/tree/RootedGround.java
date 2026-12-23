package com.antcolonies.savanna.tree;

import com.antcolonies.colony.LandReady;
import com.antcolonies.savanna.registry.RootBlocks;
import com.antcolonies.savanna.registry.TreeBlocks;
import com.antcolonies.savanna.worldgen.DryGround;
import com.antcolonies.savanna.worldgen.TreePlacer;

import it.unimi.dsi.fastutil.longs.Long2ObjectMap;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

/**
 * The soil full of roots under every tree of ours ({@code docs/plans/tree-roots.md}): round and below the trunk, dense there and
 * thinning outward, wider and deeper under a thick one. The ground's top block stays as it is, so nothing of it is seen from
 * above; only right under the wood it is rooted too. The same tree at the same place always gets the same soil, whichever chunk
 * is made first.
 */
public final class RootedGround {
    /** Past the trunk's edge it reaches this far at least, and as much more in places (blocks). */
    private static final double REACH = 2.2, MORE = 1.4;
    /** Its depth under a sapling's stem and at most. */
    private static final int DEEP = 3, DEEPEST = 6;
    /** How far over and under the foot the ground beside it is looked for. */
    private static final int UP = 3, DOWN = 7;

    private RootedGround() {
    }

    /** How thick the trunk is at its foot (half its breadth, blocks), told from its wood there; -1: no trunk stands at the foot. */
    public static double trunk(TreePlacer.Placed tree) {
        int wood = 0;
        boolean stands = false;
        for (int i = 0; i < tree.size(); i++) {
            int x = tree.xs()[i], z = tree.zs()[i];
            if (tree.ys()[i] == 0 && Math.abs(x) <= 5 && Math.abs(z) <= 5 && tree.states()[i].is(TreeBlocks.TREE_WOOD)) {
                wood++;
                stands |= Math.abs(x) <= 1 && Math.abs(z) <= 1;
            }
        }
        return stands ? Math.sqrt(wood / Math.PI) : -1.0;
    }

    /** The same of a fig's or a doum palm's blocks round its foot. */
    private static double trunk(Long2ObjectMap<BlockState> blocks) {
        int wood = 0;
        boolean stands = false;
        for (int x = -5; x <= 5; x++) {
            for (int z = -5; z <= 5; z++) {
                BlockState there = blocks.get(BlockPos.asLong(x, 0, z));
                if (there != null && there.is(TreeBlocks.TREE_WOOD)) {
                    wood++;
                    stands |= Math.abs(x) <= 1 && Math.abs(z) <= 1;
                }
            }
        }
        return stands ? Math.sqrt(wood / Math.PI) : -1.0;
    }

    /** Roots the soil under a tree standing at {@code foot}, only in the columns of {@code clip} (one chunk, as new land is made; how deep it goes does not matter: a tree's own box ends at its feet). How many blocks. */
    public static int under(LevelAccessor level, TreePlacer.Placed tree, BlockPos foot, BoundingBox clip, int flags) {
        return under(level, trunk(tree), foot, clip, flags);
    }

    /** The same for a fig or a doum palm, by its blocks round its foot. */
    public static int under(LevelAccessor level, Long2ObjectMap<BlockState> blocks, BlockPos foot, BoundingBox clip, int flags) {
        return under(level, trunk(blocks), foot, clip, flags);
    }

    private static int under(LevelAccessor level, double trunk, BlockPos foot, BoundingBox clip, int flags) {
        if (trunk < 0) {
            return 0;
        }
        int wide = Mth.ceil(trunk + REACH + MORE), deep = Math.min(DEEPEST, DEEP + (int) Math.round(trunk)), rooted = 0;
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
        for (int dx = -wide; dx <= wide; dx++) {
            for (int dz = -wide; dz <= wide; dz++) {
                int x = foot.getX() + dx, z = foot.getZ() + dz;
                double out = Math.hypot(dx, dz) / (trunk + REACH + MORE * DryGround.hash(foot.asLong(), x, z, 7151));
                if (out > 1.0 || x < clip.minX() || x > clip.maxX() || z < clip.minZ() || z > clip.maxZ()) {
                    continue;
                }
                if (level instanceof ServerLevel && !LandReady.at(level, x, z)) {
                    continue; // (a tree growing at the edge of the land that is there: none is made for this)
                }
                int top = foot.getY() + UP;
                while (top > foot.getY() - DOWN && !TreePlacer.isSoil(level.getBlockState(at.set(x, top, z)))) {
                    top--;
                }
                boolean underWood = level.getBlockState(at.set(x, top + 1, z)).is(TreeBlocks.TREE_WOOD);
                for (int down = underWood ? 0 : 1; down <= deep; down++) {
                    at.set(x, top - down, z);
                    BlockState there = level.getBlockState(at);
                    if (!TreePlacer.isSoil(there)) {
                        break; // (rock, water, a hollow: nothing under it)
                    }
                    BlockState full = RootBlocks.rooted(there);
                    double chance = 1.15 - 0.75 * out * out - 0.1 * down;
                    if (full != null && DryGround.hash(foot.asLong() + 31L * at.getY(), x, z, 7152) < chance) {
                        level.setBlock(at, full, flags);
                        rooted++;
                    }
                }
            }
        }
        return rooted;
    }
}
