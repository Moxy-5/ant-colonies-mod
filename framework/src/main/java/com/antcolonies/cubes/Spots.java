package com.antcolonies.cubes;

import java.util.Arrays;

/**
 * Where a small insect can be in ground dug by cubes (half-size tunnels, {@code docs/plans/half-tunnels-walking.md}). A
 * <b>spot</b> is a free place of 2 by 2 by 2 cubes (8 pixels each way) with soil under it or beside it to hold on to. It is
 * named by its lowest corner cube and belongs to that cube's block, though it may reach over into the next ones. Two spots
 * are neighbours when they lie one cube apart along one or two axes. The spots of one block that hang together are one
 * <b>way</b>, called by its lowest spot: the route planner goes from way to way, about one a block.
 *
 * <p>Not {@link CubeRules#joined}: that says no to wide loads on slopes and yes to holes nobody can bend in.
 * Plain numbers only, no Minecraft.
 */
public final class Spots {
    /** Cubes along one side of a spot. */
    public static final int SIZE = 2;
    /** At most this many ways of one block are kept, the largest (one is usual, two is a crossing; a pick). */
    public static final int MOST_WAYS = 4;
    /** No way: the block holds no spot. */
    public static final long[] NONE = {};

    /** The 18 steps between neighbours: 6 along one axis, then 12 along two. Three numbers each. */
    private static final int[] STEPS = {
        1, 0, 0, -1, 0, 0, 0, 1, 0, 0, -1, 0, 0, 0, 1, 0, 0, -1,
        1, 1, 0, 1, -1, 0, -1, 1, 0, -1, -1, 0, 1, 0, 1, 1, 0, -1, -1, 0, 1, -1, 0, -1, 0, 1, 1, 0, 1, -1, 0, -1, 1, 0, -1, -1};
    /** How many steps there are. */
    public static final int STEP_COUNT = STEPS.length / 3;

    private static final long X0 = 0x1111_1111_1111_1111L;
    private static final long Z0 = 0x000F_000F_000F_000FL;

    private Spots() {
    }

    public static int stepX(int step) {
        return STEPS[3 * step];
    }

    public static int stepY(int step) {
        return STEPS[3 * step + 1];
    }

    public static int stepZ(int step) {
        return STEPS[3 * step + 2];
    }

    /**
     * The spots of the block at (x, y, z), one bit for each lowest corner in {@link CubeMask}'s order. Reads that block and,
     * only when some of it is open, the blocks its spots reach into.
     */
    public static long at(CubeGround ground, int x, int y, int z) {
        long here = ~ground.cubes(x, y, z);
        if (here == 0) {
            return 0;
        }
        // Each cube and the next one toward +x free, then those pairs with the next toward +z, then +y. The far layers come
        // from the neighbours, asked only when a pair could cross into them.
        long west = pairX(here, ground, x, y, z);
        if (west == 0) {
            return 0;
        }
        long flat = west & (west >>> 4 & ~(Z0 << 12));
        long edge = west & Z0 << 12;
        if (edge != 0) {
            flat |= edge & pairX(~ground.cubes(x, y, z + 1), ground, x, y, z + 1) << 12;
        }
        long free = flat & flat >>> 16;
        long top = flat & 0xFFFFL << 48;
        if (top != 0) {
            long above = ~ground.cubes(x, y + 1, z) & 0xFFFFL;
            if (above != 0) {
                long next = pairX(above, ground, x, y + 1, z) & 0xFFFFL;
                long up = next & (next >>> 4 & 0x0FFFL);
                if ((next & 0xF000L) != 0 && (top & 0xF000L << 48) != 0) {
                    up |= next & 0xF000L & pairX(~ground.cubes(x, y + 1, z + 1) & 0xFL, ground, x, y + 1, z + 1) << 12;
                }
                free |= top & up << 48;
            }
        }
        long held = 0;
        for (long left = free; left != 0; left &= left - 1) {
            int spot = Long.numberOfTrailingZeros(left);
            if (isHeld(ground, 4 * x + CubeMask.x(spot), 4 * y + CubeMask.y(spot), 4 * z + CubeMask.z(spot))) {
                held |= 1L << spot;
            }
        }
        return held;
    }

    /** Of these open cubes of a block, those whose neighbour toward +x is open too. */
    private static long pairX(long open, CubeGround ground, int x, int y, int z) {
        long pair = open & (open >>> 1 & ~(X0 << 3));
        long edge = open & X0 << 3;
        return edge == 0 ? pair : pair | edge & (~ground.cubes(x + 1, y, z) & X0) << 3;
    }

    /** Whether the spot with this lowest corner (in cubes of the whole world) is free and has something to hold. */
    public static boolean isSpot(CubeGround ground, int x, int y, int z) {
        return isFree(ground, x, y, z) && isHeld(ground, x, y, z);
    }

    /** Whether the 2 by 2 by 2 cubes from this lowest corner on are free, with something to hold or not. */
    public static boolean isFree(CubeGround ground, int x, int y, int z) {
        for (int dy = 0; dy < SIZE; dy++) {
            for (int dz = 0; dz < SIZE; dz++) {
                for (int dx = 0; dx < SIZE; dx++) {
                    if (isSoil(ground, x + dx, y + dy, z + dz)) {
                        return false;
                    }
                }
            }
        }
        return true;
    }

    /** Whether there is soil right under a spot or beside it: one hanging in the open is no place to walk. */
    private static boolean isHeld(CubeGround ground, int x, int y, int z) {
        for (int a = 0; a < SIZE; a++) {
            for (int b = 0; b < SIZE; b++) {
                if (isSoil(ground, x + a, y - 1, z + b)) {
                    return true;
                }
            }
        }
        for (int a = 0; a < SIZE; a++) {
            for (int b = 0; b < SIZE; b++) {
                if (isSoil(ground, x - 1, y + b, z + a) || isSoil(ground, x + SIZE, y + b, z + a)
                        || isSoil(ground, x + a, y + b, z - 1) || isSoil(ground, x + a, y + b, z + SIZE)) {
                    return true;
                }
            }
        }
        return false;
    }

    /** Whether the cube at this place (in cubes of the whole world) is soil. */
    public static boolean isSoil(CubeGround ground, int x, int y, int z) {
        return (ground.cubes(x >> 2, y >> 2, z >> 2) >>> ((x & 3) | (z & 3) << 2 | (y & 3) << 4) & 1) != 0;
    }

    /** These spots cut into ways, the largest first, at most {@link #MOST_WAYS}: which spots each has. */
    public static long[] ways(long spots) {
        if (spots == 0) {
            return NONE;
        }
        long[] ways = new long[MOST_WAYS];
        int count = 0;
        for (long left = spots; left != 0;) {
            long way = left & -left;
            for (long grown; (grown = grow(way) & left) != way;) {
                way = grown;
            }
            left &= ~way;
            int at = count;
            while (at > 0 && Long.bitCount(ways[at - 1]) < Long.bitCount(way)) {
                at--;
            }
            if (at < MOST_WAYS) {
                System.arraycopy(ways, at, ways, at + 1, MOST_WAYS - 1 - at);
                ways[at] = way;
                count = Math.min(MOST_WAYS, count + 1);
            }
        }
        return count == MOST_WAYS ? ways : Arrays.copyOf(ways, count);
    }

    /** These spots of a block and all their neighbours in it. */
    private static long grow(long s) {
        long x = s << 1 & ~X0 | s >>> 1 & ~(X0 << 3);
        long z = s << 4 & ~Z0 | s >>> 4 & ~(Z0 << 12);
        long y = s << 16 | s >>> 16;
        return s | x | y | z | x << 4 & ~Z0 | x >>> 4 & ~(Z0 << 12) | x << 16 | x >>> 16 | z << 16 | z >>> 16;
    }

    /** What a way is called: its lowest spot. */
    public static int name(long way) {
        return Long.numberOfTrailingZeros(way);
    }

    /** The way that holds this spot, or 0. */
    public static long wayOf(long[] ways, int spot) {
        for (long way : ways) {
            if ((way >>> spot & 1) != 0) {
                return way;
            }
        }
        return 0;
    }

    /** The way called by this spot, or 0. */
    public static long named(long[] ways, int name) {
        long way = wayOf(ways, name);
        return way != 0 && name(way) == name ? way : 0;
    }

    /**
     * The spots of a way that lie one cube from the block next to it at (dx, dy, dz), 0 or 1 or -1 each and at most two not
     * 0: only from these can a step lead there.
     */
    public static long facing(long way, int dx, int dy, int dz) {
        return way & (dx == 0 ? -1L : dx > 0 ? X0 << 3 : X0) & (dz == 0 ? -1L : dz > 0 ? Z0 << 12 : Z0)
                & (dy == 0 ? -1L : dy > 0 ? 0xFFFFL << 48 : 0xFFFFL);
    }

    /** The cubes of a block on that side of it, (dx, dy, dz) as in {@link #facing}. */
    public static long side(int dx, int dy, int dz) {
        return facing(-1L, dx, dy, dz);
    }

    /**
     * Whether some spot of a way of the block at (x, y, z) has a free place next to it in the block beside, on the side
     * (dx, dy, dz). Outside a hole high in a wall there is no soil to hold: she comes out onto the wall round it.
     */
    public static boolean hasDoor(CubeGround ground, int x, int y, int z, long way, int dx, int dy, int dz) {
        for (long left = facing(way, dx, dy, dz); left != 0; left &= left - 1) {
            int spot = Long.numberOfTrailingZeros(left);
            if (isFree(ground, 4 * x + CubeMask.x(spot) + dx, 4 * y + CubeMask.y(spot) + dy, 4 * z + CubeMask.z(spot) + dz)) {
                return true;
            }
        }
        return false;
    }

    /**
     * Whether a way is linked with the way {@code next} of the block next to it at (dx, dy, dz): some spot of the one is a
     * neighbour of some spot of the other.
     */
    public static boolean linked(long way, long next, int dx, int dy, int dz) {
        for (long left = facing(way, dx, dy, dz); left != 0; left &= left - 1) {
            int spot = Long.numberOfTrailingZeros(left);
            for (int s = 0; s < STEP_COUNT; s++) {
                int x = CubeMask.x(spot) + stepX(s), y = CubeMask.y(spot) + stepY(s), z = CubeMask.z(spot) + stepZ(s);
                if (x >> 2 == dx && y >> 2 == dy && z >> 2 == dz && (next >>> ((x & 3) | (z & 3) << 2 | (y & 3) << 4) & 1) != 0) {
                    return true;
                }
            }
        }
        return false;
    }

    /** What walking a way is like. */
    public enum Kind {
        LEVEL, GENTLE, STEEP, SHAFT
    }

    /**
     * The kind of a way: a shaft if it goes straight up over more than a gentle step's height; else steep if some spot can
     * go on only slantwise up or down, else gentle if it climbs at all, else level.
     */
    public static Kind kind(long way) {
        long up = way & way >>> 16;
        if ((up & up >>> 16) != 0) {
            return Kind.SHAFT;
        }
        long layers = 0;
        for (int y = 0; y < CubeMask.SIDE; y++) {
            layers |= (way >>> 16 * y & 0xFFFFL) != 0 ? 1L << y : 0;
        }
        if (Long.bitCount(layers) < 2) {
            return Kind.LEVEL;
        }
        long level = way & (way << 1 & ~X0 | way >>> 1 & ~(X0 << 3) | way << 4 & ~Z0 | way >>> 4 & ~(Z0 << 12));
        return level == 0 ? Kind.STEEP : Kind.GENTLE;
    }
}
