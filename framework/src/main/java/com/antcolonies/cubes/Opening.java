package com.antcolonies.cubes;

import net.minecraft.core.Direction;

/**
 * A hole in the face between two blocks: through the {@code side} of the block at x, y, z. {@code cubes} says which of the
 * face's 4 by 4 squares belong to the hole, 16 bits: bit = u + 4 v, where v is y and u is x (north and south faces) or z
 * (west and east faces); for the faces up and down u is x and v is z. The same hole seen from the block behind it has the
 * same 16 bits ({@link #fromBehind}). Get them from {@link CubeRules#openings}: one for each separate hole.
 */
public record Opening(int x, int y, int z, Direction side, int cubes) {
    public Opening {
        if ((cubes & ~0xFFFF) != 0) {
            throw new IllegalArgumentException("A block's face has 16 squares, not these: " + Integer.toHexString(cubes));
        }
    }

    /** The same hole, told from the block on its other side. */
    public Opening fromBehind() {
        return new Opening(x + side.getStepX(), y + side.getStepY(), z + side.getStepZ(), side.getOpposite(), cubes);
    }
}
