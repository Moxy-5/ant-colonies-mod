package com.antcolonies.cubes;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.IntConsumer;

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
    /** Openings further apart than this many blocks along any axis are never called joined: ask piece by piece. */
    public static final int FARTHEST = 32;
    /** Sizes a hair over a whole cube still count as that cube (a scale worked out in floats), in pixels. */
    private static final double HAIR = 0.001;

    private static final Direction[] SIDES = Direction.values();
    /** The cubes lying against each side of the block, by the side's ordinal. */
    private static final long[] LAYER = new long[6];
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
     * cube inside these two blocks. Nothing when she stands in soil.
     */
    public static long reachable(CubeGround ground, int x, int y, int z, Direction from, int stand) {
        if (stand < 0 || stand >= CubeMask.CUBES) {
            throw new IllegalArgumentException("No such cube in a block: " + stand);
        }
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

    /** Whether none of the shape's cubes in this one block is soil any more. */
    public static boolean shapeDone(long block, long shape) {
        return (block & shape) == 0;
    }

    /** Whether the whole shape, laid with its first block at x, y, z, is dug out in every block it lies in. */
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
     * one face: a passage that lies half in the next block's face is told only by {@link #joined}.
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
     * is joined with C, if each is one hole from {@link #openings}. For bigger bodies ask for the two ends.
     */
    public static boolean joined(CubeGround ground, Opening a, Opening b, double width, double height) {
        if (!fits(a, width, height) || !fits(b, width, height)) {
            return false;
        }
        int wide = cubesFor(width);
        int high = cubesFor(height);
        Around around = Around.of(ground, a, b);
        if (around == null) {
            return false;
        }
        return wide == 1 && high == 1 ? around.joinedSmall(a, b) : new BigBody(around, wide, high).joined(a, b);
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
    private static int tiles(int face, int wide, int high) {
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
    private static long flood(long start, long air) {
        long before;
        do {
            before = start;
            start = grown(grown(start) & air) & air;
        } while (start != before);
        return start;
    }

    /** The cubes of the next block on that side that touch these: the layer against the side, carried over the border. */
    private static long across(long cubes, Direction side) {
        return switch (side) {
            case DOWN -> cubes << 48;
            case UP -> cubes >>> 48;
            case NORTH -> (cubes & Z0) << 12;
            case SOUTH -> (cubes & Z3) >>> 12;
            case WEST -> (cubes & X0) << 3;
            case EAST -> (cubes & X3) >>> 3;
        };
    }

    /** The box of blocks around two openings, each block read from the ground once, when it is first looked at. */
    private static final class Around {
        final CubeGround ground;
        final int x0;
        final int y0;
        final int z0;
        final int nx;
        final int ny;
        final int nz;
        private final long[] air;
        private final long[] known;

        private Around(CubeGround ground, int x0, int y0, int z0, int nx, int ny, int nz) {
            this.ground = ground;
            this.x0 = x0;
            this.y0 = y0;
            this.z0 = z0;
            this.nx = nx;
            this.ny = ny;
            this.nz = nz;
            this.air = new long[nx * ny * nz];
            this.known = new long[(air.length + 63) / 64];
        }

        static Around of(CubeGround ground, Opening a, Opening b) {
            if (Math.abs((long) a.x() - b.x()) > FARTHEST || Math.abs((long) a.y() - b.y()) > FARTHEST || Math.abs((long) a.z() - b.z()) > FARTHEST) {
                return null;
            }
            Direction s = a.side();
            Direction t = b.side();
            int x0 = Math.min(a.x() + Math.min(s.getStepX(), 0), b.x() + Math.min(t.getStepX(), 0));
            int y0 = Math.min(a.y() + Math.min(s.getStepY(), 0), b.y() + Math.min(t.getStepY(), 0));
            int z0 = Math.min(a.z() + Math.min(s.getStepZ(), 0), b.z() + Math.min(t.getStepZ(), 0));
            int x1 = Math.max(a.x() + Math.max(s.getStepX(), 0), b.x() + Math.max(t.getStepX(), 0));
            int y1 = Math.max(a.y() + Math.max(s.getStepY(), 0), b.y() + Math.max(t.getStepY(), 0));
            int z1 = Math.max(a.z() + Math.max(s.getStepZ(), 0), b.z() + Math.max(t.getStepZ(), 0));
            return new Around(ground, x0, y0, z0, x1 - x0 + 1, y1 - y0 + 1, z1 - z0 + 1);
        }

        int block(int x, int y, int z) {
            return x - x0 + nx * (z - z0 + nz * (y - y0));
        }

        long air(int block) {
            if ((known[block >> 6] >>> block & 1) == 0) {
                known[block >> 6] |= 1L << block;
                air[block] = ~ground.cubes(x0 + block % nx, y0 + block / (nx * nz), z0 + block / nx % nz);
            }
            return air[block];
        }

        /** The block on that side, or -1 outside the box. */
        int next(int block, Direction side) {
            int x = block % nx + side.getStepX();
            int z = block / nx % nz + side.getStepZ();
            int y = block / (nx * nz) + side.getStepY();
            return x < 0 || x >= nx || y < 0 || y >= ny || z < 0 || z >= nz ? -1 : x + nx * (z + nz * y);
        }

        /** The cubes on the opening's own side of it that are still open through it. */
        long doorstep(Opening o) {
            int block = block(o.x(), o.y(), o.z());
            return Long.expand(o.cubes(), LAYER[o.side().ordinal()]) & air(block) & across(air(next(block, o.side())), o.side().getOpposite());
        }

        /** For a body of one cube: a flood through the air, block by block. */
        boolean joinedSmall(Opening a, Opening b) {
            long start = doorstep(a);
            long goal = doorstep(b);
            if (start == 0 || goal == 0) {
                return false;
            }
            int goalBlock = block(b.x(), b.y(), b.z());
            long[] reached = new long[air.length];
            boolean[] waiting = new boolean[air.length];
            int[] queue = new int[air.length];      // (a ring: each block waits in it once at most)
            int first = block(a.x(), a.y(), a.z());
            reached[first] = start;
            queue[0] = first;
            waiting[first] = true;
            for (int head = 0, count = 1; count > 0; count--) {
                int block = queue[head];
                head = head + 1 == queue.length ? 0 : head + 1;
                waiting[block] = false;
                long here = flood(reached[block], air(block));
                reached[block] = here;
                if (block == goalBlock && (here & goal) != 0) {
                    return true;
                }
                for (Direction side : SIDES) {
                    long over = across(here, side);
                    int next = over == 0 ? -1 : next(block, side);
                    if (next >= 0 && (over & air(next) & ~reached[next]) != 0) {
                        reached[next] |= over & air(next);
                        if (!waiting[next]) {
                            waiting[next] = true;
                            queue[(head + count - 1) % queue.length] = next;
                            count++;
                        }
                    }
                }
            }
            return false;
        }
    }

    /**
     * The same for bodies of more than one cube, which must not only find air but be turned the right way. A pose is which
     * axis the body's width lies along and which its height; it walks along the third. It takes up a slice of cubes, width
     * by height, one cube deep. It steps along its way slice by slice, and turns (to the side, up or down, or over onto its
     * side) only inside a free box that holds the whole turn. Slower than the flood, and rarely asked.
     */
    private static final class BigBody {
        private final Around around;
        private final int[] size;           // of the box, in cubes: x, y, z
        private final int wide;
        private final int high;
        private final long[] seen;
        private int[] queue = new int[256];
        private int count;

        BigBody(Around around, int wide, int high) {
            this.around = around;
            this.size = new int[] {around.nx * 4, around.ny * 4, around.nz * 4};
            this.wide = wide;
            this.high = high;
            this.seen = new long[(size[0] * size[1] * size[2] * 9 + 63) / 64];
        }

        boolean joined(Opening a, Opening b) {
            doorway(a, this::add);
            Set<Integer> goal = new HashSet<>();
            doorway(b, goal::add);
            if (goal.isEmpty()) {
                return false;
            }
            for (int i = 0; i < count; i++) {
                if (goal.contains(queue[i])) {
                    return true;
                }
                spread(queue[i]);
            }
            return false;
        }

        /** Every slice of the body that stands in the opening's own block, in the doorway, with air on both sides of it. */
        private void doorway(Opening o, IntConsumer take) {
            int way = o.side().getAxis().ordinal();
            int plus = o.side().getAxisDirection().getStep();
            int[] corner = {(o.x() - around.x0) * 4, (o.y() - around.y0) * 4, (o.z() - around.z0) * 4};
            corner[way] += plus > 0 ? 3 : 0;
            int u = way == 0 ? 2 : 0;       // (as Opening counts its squares)
            int v = way == 1 ? 2 : 1;
            for (int w = 0; w < 3; w++) {
                if (w == way) {
                    continue;
                }
                int h = 3 - way - w;
                int tiles = tiles(o.cubes(), w == u ? wide : high, w == u ? high : wide);
                for (; tiles != 0; tiles &= tiles - 1) {
                    int square = Integer.numberOfTrailingZeros(tiles);
                    int[] at = corner.clone();
                    at[u] += square & 3;
                    at[v] += square >> 2;
                    int[] behind = at.clone();
                    behind[way] += plus;
                    if (slice(w, h, at) && slice(w, h, behind)) {
                        take.accept(key(w, h, at));
                    }
                }
            }
        }

        private int key(int w, int h, int[] at) {
            return (at[0] + size[0] * (at[2] + size[2] * at[1])) * 9 + w * 3 + h;
        }

        private void add(int key) {
            if ((seen[key >> 6] >>> key & 1) == 0) {
                seen[key >> 6] |= 1L << key;
                if (count == queue.length) {
                    queue = Arrays.copyOf(queue, count * 2);
                }
                queue[count++] = key;
            }
        }

        private void spread(int key) {
            int w = key % 9 / 3;
            int h = key % 3;
            int t = 3 - w - h;
            int cell = key / 9;
            int[] at = {cell % size[0], cell / (size[0] * size[2]), cell / size[0] % size[2]};
            for (int step = -1; step <= 1; step += 2) {
                at[t] += step;
                if (slice(w, h, at)) {
                    add(key(w, h, at));
                }
                at[t] -= step;
            }
            turn(at, w, t, wide, high, t, h);       // to the side: width and way change places
            turn(at, h, t, high, wide, w, t);       // up or down: height and way change places
            roll(at, w, h, t, Math.max(wide, high));
        }

        /**
         * A turn that swaps axis {@code p} (along which the slice is {@code n} long) with the way {@code t}: it needs a box of
         * n by n in that plane and {@code thick} along the third axis; after it the slice may be anywhere in the box, in
         * the pose {@code w2, h2}.
         */
        private void turn(int[] at, int p, int t, int n, int thick, int w2, int h2) {
            int third = 3 - p - t;
            int[] box = new int[3];
            int[] dims = new int[3];
            dims[p] = n;
            dims[t] = n;
            dims[third] = thick;
            for (int back = 0; back < n; back++) {
                System.arraycopy(at, 0, box, 0, 3);
                box[t] -= back;
                if (free(box, dims)) {
                    for (int i = 0; i < n; i++) {
                        int[] to = box.clone();
                        to[p] += i;
                        add(key(w2, h2, to));
                    }
                }
            }
        }

        /** Over onto its side: width and height change places, in a free square of n by n across the way. */
        private void roll(int[] at, int w, int h, int t, int n) {
            int[] dims = new int[3];
            dims[w] = n;
            dims[h] = n;
            dims[t] = 1;
            for (int i = 0; i <= n - wide; i++) {
                for (int j = 0; j <= n - high; j++) {
                    int[] box = at.clone();
                    box[w] -= i;
                    box[h] -= j;
                    if (free(box, dims)) {
                        for (int k = 0; k <= n - high; k++) {
                            for (int m = 0; m <= n - wide; m++) {
                                int[] to = box.clone();
                                to[w] += k;
                                to[h] += m;
                                add(key(h, w, to));
                            }
                        }
                    }
                }
            }
        }

        private boolean slice(int w, int h, int[] at) {
            int[] dims = {1, 1, 1};
            dims[w] = wide;
            dims[h] = high;
            return free(at, dims);
        }

        /** Whether the whole box lies inside the blocks looked at and is all air. */
        private boolean free(int[] at, int[] dims) {
            for (int i = 0; i < 3; i++) {
                if (at[i] < 0 || at[i] + dims[i] > size[i]) {
                    return false;
                }
            }
            for (int y = at[1]; y < at[1] + dims[1]; y++) {
                for (int z = at[2]; z < at[2] + dims[2]; z++) {
                    for (int x = at[0]; x < at[0] + dims[0]; x++) {
                        long air = around.air((x >> 2) + around.nx * ((z >> 2) + around.nz * (y >> 2)));
                        if ((air >>> (x & 3 | (z & 3) << 2 | (y & 3) << 4) & 1) == 0) {
                            return false;
                        }
                    }
                }
            }
            return true;
        }
    }
}
