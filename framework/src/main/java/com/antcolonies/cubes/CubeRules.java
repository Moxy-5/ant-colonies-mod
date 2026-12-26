package com.antcolonies.cubes;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.core.Direction;

/**
 * What an insect can pass, reach and dig in blocks made of 64 little cubes (half-size tunnels,
 * docs/plans/half-tunnels.md). Plain maths on {@link CubeMask} numbers and a {@link CubeGround}, no world.
 *
 * <p>Bodies are measured in pixels, width by height, as they walk there (legs drawn in: 3.3 to 3.7 wide, 3.8 tall at
 * most). A body fills whole cubes: up to 4 pixels one cube, up to 8 two. Insects walk on walls and ceilings, so a body may
 * pass lying on its side, with width and height swapped. Its length is not asked: it bends.
 *
 * <p><b>"Does not fit" is a hard no.</b> {@link #fits} and {@link #joined} belong in the search itself, as what is not a
 * way at all. Never turn them into a cost or a habit that a second search may drop. Whether there is a foothold is a
 * question for the walking code.
 */
public final class CubeRules {
    /** Openings further apart than this many blocks along some axis are never called joined: ask piece by piece. */
    public static final int FARTHEST = 16;
    /** Sizes a hair over a whole cube still count as that cube (a scale worked out in floats), in pixels. */
    private static final double HAIR = 0.001;

    /** The cubes lying against each side of the block, by the side's ordinal. */
    static final long[] LAYER = new long[6];
    private static final long X0 = CubeMask.box(0, 0, 0, 1, 4, 4);
    private static final long X3 = X0 << 3;
    private static final long Z0 = CubeMask.box(0, 0, 0, 4, 4, 1);
    private static final long Z3 = Z0 << 12;

    static {
        LAYER[Direction.DOWN.ordinal()] = 0xFFFFL;
        LAYER[Direction.UP.ordinal()] = 0xFFFFL << 48;
        LAYER[Direction.NORTH.ordinal()] = Z0;
        LAYER[Direction.SOUTH.ordinal()] = Z3;
        LAYER[Direction.WEST.ordinal()] = X0;
        LAYER[Direction.EAST.ordinal()] = X3;
    }

    private CubeRules() {
    }

    // --- digging ---------------------------------------------------------------------------------------------------------

    /** The cubes of soil still in that block. How many: {@link CubeMask#count}. */
    public static long remaining(CubeGround ground, int x, int y, int z) {
        return ground.cubes(x, y, z);
    }

    /**
     * The cubes of the block a digger can bite now, standing in the cube of air {@code stand} (a {@link CubeMask#index}) of
     * the block that lies on the {@code from} side of it: every cube of soil with a face to air that is linked with her own
     * cube inside these two blocks. Nothing when she stands in soil. For the block she stands in herself: {@link
     * #reachableInside}. Whether this kind of block is soil one may dig at all is the caller's question: stone and a block
     * that is not loaded are full of cubes too.
     */
    public static long reachable(CubeGround ground, int x, int y, int z, Direction from, int stand) {
        checkCube(stand);
        long airHere = ~ground.cubes(x, y, z);
        long airBeside = ~ground.cubes(x + from.getStepX(), y + from.getStepY(), z + from.getStepZ());
        long beside = 1L << stand & airBeside;
        long here = 0;
        Direction back = from.getOpposite();
        while (true) {
            beside = flood(beside | across(here, from) & airBeside, airBeside);
            long more = flood(here | across(beside, back) & airHere, airHere);
            if (more == here) {
                return ~airHere & (grown(here) | across(beside, back));
            }
            here = more;
        }
    }

    /**
     * The same for a digger who can get at every open cube on that side of the block (it stands in the open, or there is
     * only one hole there). Where soil parts that side into several holes, say which cube she stands in.
     */
    public static long reachable(CubeGround ground, int x, int y, int z, Direction from) {
        long soil = ground.cubes(x, y, z);
        long airBeside = ~ground.cubes(x + from.getStepX(), y + from.getStepY(), z + from.getStepZ());
        long touched = across(airBeside, from.getOpposite());
        return soil & (touched | grown(flood(touched & ~soil, ~soil)));
    }

    /** The cubes a digger can bite of the block she stands in, from its cube of air {@code stand}, without leaving the block. */
    public static long reachableInside(CubeGround ground, int x, int y, int z, int stand) {
        checkCube(stand);
        long soil = ground.cubes(x, y, z);
        return soil & grown(flood(1L << stand & ~soil, ~soil));
    }

    private static void checkCube(int index) {
        if (index < 0 || index >= CubeMask.CUBES) {
            throw new IllegalArgumentException("No such cube in a block: " + index);
        }
    }

    /** Whether none of the shape's cubes in this one block is soil any more. */
    public static boolean shapeDone(long block, long shape) {
        return (block & shape) == 0;
    }

    /** Whether the whole shape, laid at x, y, z, is dug out in every block it lies in. */
    public static boolean shapeDone(CubeGround ground, int x, int y, int z, CubeShape shape) {
        for (int i = 0; i < shape.blocks(); i++) {
            if ((ground.cubes(x + shape.dx(i), y + shape.dy(i), z + shape.dz(i)) & shape.cubes(i)) != 0) {
                return false;
            }
        }
        return true;
    }

    // --- passing ---------------------------------------------------------------------------------------------------------

    /**
     * How many cubes in a row a body of that many pixels fills: 1 up to 4 pixels, 2 up to 8 and so on; 5 for all that is
     * more than a block (and for no number at all), which never fits through a block's face.
     */
    public static int cubesFor(double pixels) {
        if (!(pixels <= CubeMask.SIDE * CubeMask.CUBE_PIXELS + HAIR)) {
            return CubeMask.SIDE + 1;
        }
        return Math.max(1, (int) Math.ceil((pixels - HAIR) / CubeMask.CUBE_PIXELS));
    }

    /**
     * Every separate hole through that side of the block: squares of the face with air on both sides. Two holes that do
     * not touch along an edge are two openings, so a route put together from openings never jumps from one to the other.
     */
    public static List<Opening> openings(CubeGround ground, int x, int y, int z, Direction side) {
        List<Opening> found = new ArrayList<>(2);
        int left = hole(ground, x, y, z, side);
        while (left != 0) {
            int piece = Integer.lowestOneBit(left);
            int before;
            do {
                before = piece;
                piece |= (piece << 1 & 0xEEEE | piece >> 1 & 0x7777 | piece << 4 | piece >> 4) & left;
            } while (piece != before);
            found.add(new Opening(x, y, z, side, piece));
            left &= ~piece;
        }
        return found;
    }

    /** The squares of that side of the block with air on both sides, separate holes together, as {@link Opening#cubes}. */
    public static int hole(CubeGround ground, int x, int y, int z, Direction side) {
        long here = ~ground.cubes(x, y, z);
        long behind = ~ground.cubes(x + side.getStepX(), y + side.getStepY(), z + side.getStepZ());
        return (int) Long.compress(here & across(behind, side.getOpposite()), LAYER[side.ordinal()]);
    }

    /**
     * Whether a body of that width and height, in pixels, passes through the opening, upright or on its side. Looks at this
     * one face: of a passage that lies half in the next block's face it sees half, and so does {@link #joined} at its two ends.
     * That is a needless no for bodies more than one cube high in a way with its floor at 3 cubes, never a wrong yes.
     */
    public static boolean fits(Opening opening, double width, double height) {
        int a = cubesFor(width);
        int b = cubesFor(height);
        return a <= CubeMask.SIDE && b <= CubeMask.SIDE && (tiles(opening.cubes(), a, b) | tiles(opening.cubes(), b, a)) != 0;
    }

    /**
     * Whether a body of that width and height, in pixels, can go from the one opening to the other. It asks the ground as it
     * is now, so an opening that has been filled since is joined with nothing. The way must stay inside the box of blocks
     * around both openings (the blocks on both sides of each): a way round outside it is for the route search to find,
     * opening by opening. Never true for openings more than {@link #FARTHEST} blocks apart.
     *
     * <p>For bodies of one cube (up to 4 pixels each way) answers can be put together: A joined with B and B with C means A
     * can be reached from C, if each is one hole from {@link #openings} (asked in one go it may be a no, when B lies outside
     * the box around A and C). For bigger bodies do not put answers together, ask for the two ends; that is many times
     * slower too, so not every tick.
     */
    public static boolean joined(CubeGround ground, Opening a, Opening b, double width, double height) {
        if (!fits(a, width, height) || !fits(b, width, height)) {
            return false;
        }
        int wide = cubesFor(width);
        int high = cubesFor(height);
        Passages box = Passages.around(ground, a, b);
        return box != null && (wide == 1 && high == 1 ? box.joined(a, b) : new BigBody(box, wide, high).joined(a, b));
    }

    // --- putting down ----------------------------------------------------------------------------------------------------

    /**
     * Whether there is room to put something down: another question than whether one can walk there, never use the one for
     * the other. The thing lies with its lowest corner in the cube at x, y, z, counted in cubes (block times 4, plus 0 to
     * 3), and stretches from there along +x, +y and +z by these sizes in pixels. True when every cube it fills is air and
     * every cube right under it is soil, so that it neither sticks in the soil nor hangs over an edge. Whether one can
     * still walk past it is not asked.
     */
    public static boolean roomToPutDown(CubeGround ground, int cubeX, int cubeY, int cubeZ, double sizeX, double sizeY, double sizeZ) {
        int nx = cubesFor(sizeX);
        int ny = cubesFor(sizeY);
        int nz = cubesFor(sizeZ);
        if (nx > CubeMask.SIDE || ny > CubeMask.SIDE || nz > CubeMask.SIDE) {
            return false;       // (nothing bigger than a block is carried)
        }
        for (int dx = 0; dx < nx; dx++) {
            for (int dz = 0; dz < nz; dz++) {
                for (int dy = -1; dy < ny; dy++) {
                    if (soilAt(ground, cubeX + dx, cubeY + dy, cubeZ + dz) != (dy < 0)) {
                        return false;
                    }
                }
            }
        }
        return true;
    }

    /** Whether the cube at this place, counted in cubes (block times 4, plus 0 to 3), is soil. */
    public static boolean soilAt(CubeGround ground, int cubeX, int cubeY, int cubeZ) {
        return (ground.cubes(cubeX >> 2, cubeY >> 2, cubeZ >> 2) >>> (cubeX & 3 | (cubeZ & 3) << 2 | (cubeY & 3) << 4) & 1) != 0;
    }

    // --- bits ------------------------------------------------------------------------------------------------------------

    /** Where a rectangle of {@code wide} by {@code high} squares lies wholly in the 16 of a face, by its lowest corner. */
    static int tiles(int face, int wide, int high) {
        for (int i = 1; i < wide; i++) {
            face &= face >> 1 & 0x7777;
        }
        for (int i = 1; i < high; i++) {
            face &= face >> 4;
        }
        return face;
    }

    /** The cubes and all that share a face with one of them, inside the block. */
    private static long grown(long cubes) {
        return cubes | (cubes & ~X3) << 1 | (cubes & ~X0) >>> 1 | (cubes & ~Z3) << 4 | (cubes & ~Z0) >>> 4 | cubes << 16 | cubes >>> 16;
    }

    /** All of {@code air} that is linked, face to face inside the block, with {@code start} (which must lie in it). */
    static long flood(long start, long air) {
        long before;
        do {
            before = start;
            start = grown(grown(start) & air) & air;
        } while (start != before);
        return start;
    }

    /** The cubes of the next block on that side that touch these: the layer against the side, carried over the border. */
    static long across(long cubes, Direction side) {
        return switch (side) {
            case DOWN -> cubes << 48;
            case UP -> cubes >>> 48;
            case NORTH -> (cubes & Z0) << 12;
            case SOUTH -> (cubes & Z3) >>> 12;
            case WEST -> (cubes & X0) << 3;
            case EAST -> (cubes & X3) >>> 3;
        };
    }
}
