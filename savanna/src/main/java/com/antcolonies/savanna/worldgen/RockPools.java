package com.antcolonies.savanna.worldgen;

import java.util.ArrayList;
import java.util.List;

import com.antcolonies.savanna.registry.GroundBlocks;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

/**
 * Small rain pools worn into the rocky steppe's flat granite (gnammas; {@code docs/plans/rocky-steppe.md}, step 2): one block deep, two to a dozen
 * blocks of water, with whole granite all round, so none runs out. Each lies inside one chunk. Their floor is the kopjes' own
 * ({@link com.antcolonies.savanna.block.ground.RockPoolBlock}): the rain fills them, the sun dries them.
 */
public final class RockPools {
    /** How many spots of a chunk are tried: most are no granite, or too near its edge (measured: a pool to about every 48 by 48 blocks). My pick. */
    private static final int TRIES = 1;

    private RockPools() {
    }

    /** Wears a chunk's pools into the granite that lies there; how many. */
    static int lay(WorldGenLevel level, int x0, int z0, long seed) {
        int pools = 0;
        for (int t = 0; t < TRIES; t++) {
            int mx = 3 + (int) (10 * DryGround.hash(seed, x0, z0, 820 + 10 * t)), mz = 3 + (int) (10 * DryGround.hash(seed, x0, z0, 821 + 10 * t));
            double wide = 0.9 + 1.1 * DryGround.hash(seed, x0, z0, 822 + 10 * t), longer = 1 + 0.6 * DryGround.hash(seed, x0, z0, 823 + 10 * t);
            boolean alongX = DryGround.hash(seed, x0, z0, 824 + 10 * t) < 0.5, wet = DryGround.hash(seed, x0, z0, 825 + 10 * t) < KopjeStructure.WET;
            pools += wear(level, x0 + mx, z0 + mz, alongX ? wide * longer : wide, alongX ? wide : wide * longer, wet) ? 1 : 0;
        }
        return pools;
    }

    /** One pool about a column, if the granite there is whole and level all round it. */
    private static boolean wear(WorldGenLevel level, int mx, int mz, double rx, double rz, boolean wet) {
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
        int y = DryGroundFeature.grassTop(level, at, mx, mz);
        if (y == Integer.MIN_VALUE || !granite(level, at, mx, y, mz)) {
            return false;
        }
        List<BlockPos> pool = new ArrayList<>();
        for (int dx = -4; dx <= 4; dx++) { // (the widest pool is 3.2 out, its rim a block more; review R21-53)
            for (int dz = -4; dz <= 4; dz++) {
                double off = Math.hypot(dx / rx, dz / rz);
                if (Math.hypot(Math.max(0, Math.abs(dx) - 1) / rx, Math.max(0, Math.abs(dz) - 1) / rz) > 1) {
                    continue; // (neither it nor its rim)
                }
                if (!granite(level, at, mx + dx, y, mz + dz)) {
                    return false;
                }
                if (off <= 1) {
                    pool.add(new BlockPos(mx + dx, y, mz + dz));
                }
            }
        }
        for (BlockPos p : pool) {
            level.setBlock(p.below(), GroundBlocks.ROCK_POOL.get().defaultBlockState(), Block.UPDATE_CLIENTS);
            level.setBlock(p, (wet ? Blocks.WATER : Blocks.AIR).defaultBlockState(), Block.UPDATE_CLIENTS);
        }
        return true;
    }

    private static boolean granite(WorldGenLevel level, BlockPos.MutableBlockPos at, int x, int y, int z) {
        return level.getBlockState(at.set(x, y, z)).is(GroundBlocks.BEDROCK_PAVEMENT.get()) && level.getBlockState(at.set(x, y + 1, z)).isAir();
    }
}
