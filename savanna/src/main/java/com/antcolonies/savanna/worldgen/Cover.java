package com.antcolonies.savanna.worldgen;

import com.antcolonies.savanna.registry.LeadwoodBlocks;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;

/**
 * What stands on a chunk of the deadwood flats and how its ground steps, read once: where a boulder, dead wood or a stump meets
 * the ground and how high every column's ground lies. Bones lie near what stands ({@link BonesFeature}), and the last clipped grass is
 * tucked in round it and under the steps ({@link GrassFields#tucked}).
 */
final class Cover {
    private static final int NONE = Integer.MIN_VALUE;
    private final int x0, z0, side;
    /** The ground's top in a column (a rock's or a trunk's: where it meets the ground); {@link #NONE}: no ground of the flats or their plain. */
    private final int[] ground;
    private final Stands[] stands;

    private enum Stands {
        NOTHING, ROCK, WOOD
    }

    private Cover(int x0, int z0, int side) {
        this.x0 = x0;
        this.z0 = z0;
        this.side = side;
        ground = new int[side * side];
        stands = new Stands[side * side];
    }

    /** The 16 by 16 columns from {@code x0, z0} and so many round them. */
    static Cover read(WorldGenLevel level, int x0, int z0, int round) {
        Cover cover = new Cover(x0 - round, z0 - round, 16 + 2 * round);
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
        for (int i = 0; i < cover.ground.length; i++) {
            int x = cover.x0 + i % cover.side, z = cover.z0 + i / cover.side, y = DryGroundFeature.grassTop(level, at, x, z);
            if (y != NONE) {
                cover.stands[i] = stands(level.getBlockState(at.set(x, y + 1, z)));
            } else { // a boulder's middle has stone under it, not earth
                int top = level.getHeight(Heightmap.Types.WORLD_SURFACE_WG, x, z);
                // (on land long made this height is the one from before the boulder: so the block over it is asked too)
                for (y = top; y > top - 8 && stands(level.getBlockState(at.set(x, y, z))) != Stands.NOTHING || y == top; y--) {
                }
                cover.stands[i] = stands(level.getBlockState(at.set(x, y + 1, z)));
                y = cover.stands[i] != Stands.NOTHING ? y : NONE;
            }
            cover.ground[i] = y;
        }
        return cover;
    }

    private static Stands stands(BlockState state) {
        DustDrifts.Stops stops = DustDriftFeature.stops(state);
        return stops == DustDrifts.Stops.ROCK ? Stands.ROCK : stops == DustDrifts.Stops.WOOD || state.is(LeadwoodBlocks.DEAD_STUMP.get()) ? Stands.WOOD : Stands.NOTHING;
    }

    private int index(int x, int z) {
        return x < x0 || z < z0 || x >= x0 + side || z >= z0 + side ? -1 : (z - z0) * side + x - x0;
    }

    /** Whether something stands in a column, on its ground. */
    boolean stands(int x, int z) {
        int i = index(x, z);
        return i >= 0 && stands[i] != Stands.NOTHING;
    }

    /** How many blocks off the nearest thing that stands near the height of a column's own ground is ({@code far + 1}: none so near). */
    int off(int x, int z, int far) {
        return off(x, z, far, false, true);
    }

    /** The same for what shelters the last grass: a rock always, dead wood only where grass has gathered round it ({@link DeadForest#grassy}). */
    int offShelter(long seed, int x, int z, int far) {
        return off(x, z, far, false, DeadForest.grassy(seed, x, z));
    }

    /** The same for the nearest ground a block higher, so that the column lies under a step. */
    int offStep(int x, int z, int far) {
        return off(x, z, far, true, true);
    }

    private int off(int x, int z, int far, boolean step, boolean wood) {
        int here = index(x, z), y = here < 0 ? NONE : ground[here], least = far + 1;
        if (y == NONE) {
            return least;
        }
        for (int dx = -far; dx <= far; dx++) {
            for (int dz = -far; dz <= far; dz++) {
                int off = Math.max(Math.abs(dx), Math.abs(dz)), i = index(x + dx, z + dz);
                if (off > 0 && off < least && i >= 0 && ground[i] != NONE && (step ? stands[i] == Stands.NOTHING && ground[i] == y + 1
                        : (stands[i] == Stands.ROCK || wood && stands[i] == Stands.WOOD) && Math.abs(ground[i] - y) <= 1)) {
                    least = off;
                }
            }
        }
        return least;
    }
}
