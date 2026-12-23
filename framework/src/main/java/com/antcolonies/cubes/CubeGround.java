package com.antcolonies.cubes;

/**
 * The ground as the cube rules see it: which of the 64 little cubes of a block are soil. The rules know nothing else of
 * the world, so they can be tested without the game.
 */
@FunctionalInterface
public interface CubeGround {
    /**
     * The cubes of the block at this place ({@link CubeMask}: a set bit is soil still there), in ordinary block
     * coordinates: section and chunk borders are nothing special. Open air gives {@link CubeMask#EMPTY}; stone, any other
     * whole block, and a place that is not loaded give {@link CubeMask#FULL}; so should
     * everything one is not sure of, because full means "no way through". Must never load a chunk.
     */
    long cubes(int x, int y, int z);
}
