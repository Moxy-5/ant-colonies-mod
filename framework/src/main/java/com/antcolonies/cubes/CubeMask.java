package com.antcolonies.cubes;

/**
 * The 64 little cubes of one block as one 64 bit number (half-size tunnels, docs/plans/half-tunnels.md): 4 by 4 by 4
 * cubes of 4 pixels each. Bit = x + 4 z + 16 y, with x, y and z from 0 to 3 counted from the block's lowest corner (x
 * east, y up, z south). A set bit is soil still there, a clear bit is dug out. This order is saved in worlds: never
 * change it. Plain numbers only, no Minecraft.
 */
public final class CubeMask {
    /** Cubes along one side of a block. */
    public static final int SIDE = 4;
    /** Pixels along one side of a cube. */
    public static final int CUBE_PIXELS = 4;
    /** Cubes in a block. */
    public static final int CUBES = 64;
    /** Nothing left: all 64 dug out. */
    public static final long EMPTY = 0L;
    /** The whole block, nothing dug. */
    public static final long FULL = -1L;

    private CubeMask() {
    }

    /** The number of a cube, 0 to 63. Each of x, y, z must be 0 to 3. */
    public static int index(int x, int y, int z) {
        if (((x | y | z) & ~3) != 0) {
            throw new IllegalArgumentException("No such cube in a block: " + x + " " + y + " " + z);
        }
        return x | z << 2 | y << 4;
    }

    /** The mask with only that cube in it. */
    public static long bit(int x, int y, int z) {
        return 1L << index(x, y, z);
    }

    public static int x(int index) {
        return index & 3;
    }

    public static int y(int index) {
        return index >> 4 & 3;
    }

    public static int z(int index) {
        return index >> 2 & 3;
    }

    /** Whether that cube is in the mask. */
    public static boolean has(long mask, int x, int y, int z) {
        return (mask & bit(x, y, z)) != 0;
    }

    /** How many cubes are in the mask, 0 to 64. */
    public static int count(long mask) {
        return Long.bitCount(mask);
    }

    public static boolean isEmpty(long mask) {
        return mask == EMPTY;
    }

    public static boolean isFull(long mask) {
        return mask == FULL;
    }

    /**
     * All cubes from the first corner up to, but not including, the second: {@code box(0, 0, 0, 4, 4, 4)} is the whole
     * block, {@code box(1, 1, 0, 3, 3, 4)} a tunnel of 8 by 8 pixels along z. Every corner is 0 to 4, else it is
     * a mistake; a box with no size in some direction (the second corner not past the first) is empty.
     */
    public static long box(int x0, int y0, int z0, int x1, int y1, int z1) {
        if (((x0 | y0 | z0 | x1 | y1 | z1) & ~7) != 0 || Math.max(Math.max(x0, x1), Math.max(Math.max(y0, y1), Math.max(z0, z1))) > SIDE) {
            throw new IllegalArgumentException("A box outside the block: " + x0 + " " + y0 + " " + z0 + " to " + x1 + " " + y1 + " " + z1);
        }
        long mask = 0;
        if (x0 < x1) {
            long row = (1L << x1) - (1L << x0);
            for (int y = y0; y < y1; y++) {
                for (int z = z0; z < z1; z++) {
                    mask |= row << (z * 4 + y * 16);
                }
            }
        }
        return mask;
    }

    /** Takes one box of cubes: from the first corner up to, not including, the second, in cubes 0 to 4. */
    @FunctionalInterface
    public interface BoxTaker {
        void take(int x0, int y0, int z0, int x1, int y1, int z1);
    }

    /**
     * Cuts the mask into few boxes that together are exactly it and never lie over each other (for the shape things bump
     * into, and for drawing). The same mask always gives the same boxes in the same order. An empty mask gives none, a full
     * one gives one. Few, but not promised to be the fewest.
     */
    public static void boxes(long mask, BoxTaker taker) {
        while (mask != 0) {
            int first = Long.numberOfTrailingZeros(mask);
            int x0 = x(first);
            int y0 = y(first);
            int z0 = z(first);
            long part = 1L << first;
            int x1 = x0 + 1;
            while (x1 < SIDE && (mask >>> first + x1 - x0 & 1) != 0) {
                part |= part << 1;
                x1++;
            }
            int z1 = z0 + 1;
            long row = part;
            while (z1 < SIDE && (mask & row << 4) == row << 4) {
                row <<= 4;
                part |= row;
                z1++;
            }
            int y1 = y0 + 1;
            long layer = part;
            while (y1 < SIDE && (mask & layer << 16) == layer << 16) {
                layer <<= 16;
                part |= layer;
                y1++;
            }
            taker.take(x0, y0, z0, x1, y1, z1);
            mask &= ~part;
        }
    }
}
