package com.antcolonies.cubes;

import java.util.Arrays;

import net.minecraft.core.Direction;

/**
 * {@link CubeRules#joined} for bodies of more than one cube, which must not only find air but be turned the right way. A
 * pose says which axis the body's width lies along and which its height; it walks along the third. It takes up a slice of
 * cubes, width by height, one cube deep, and steps along its way slice by slice. It turns only inside a free box that holds
 * the whole turn: to the side in width by width, up or down in height by height. From the floor onto a wall it comes by
 * those two (to the side, then up).
 *
 * <p>Slices and boxes are told by their lowest corner, so all the places where one kind of them can be in a block are one 64
 * bit number, and the search floods these numbers block by block instead of place by place.
 */
final class BigBody {
    /** The six poses, then three boxes each for the turns to the side and up or down. */
    private static final int POSES = 6;
    private static final int KINDS = 12;
    private static final Direction[] PLUS = {Direction.EAST, Direction.UP, Direction.SOUTH};
    private static final Direction[] MINUS = {Direction.WEST, Direction.DOWN, Direction.NORTH};
    /** How far a cube's bit moves for one step along x, y, z, and the cubes that stay in the block on a step up. */
    private static final int[] STEP = {1, 16, 4};
    private static final long[] STAYS = {
            CubeMask.box(0, 0, 0, 3, 4, 4), CubeMask.box(0, 0, 0, 4, 3, 4), CubeMask.box(0, 0, 0, 4, 4, 3)};

    /** The axis each pose walks along, and the two poses each kind of box turns into each other. */
    private static final int[] WAY = new int[POSES];
    private static final int[][] TURNS = new int[KINDS][];
    /** For each body, by width and height in cubes less one: the size of each kind along x, y, z. */
    private static final int[][][][] SIZE = new int[CubeMask.SIDE][CubeMask.SIDE][KINDS][3];

    static {
        for (int w = 0; w < 3; w++) {
            for (int h = 0; h < 3; h++) {
                if (h != w) {
                    WAY[pose(w, h)] = 3 - w - h;
                }
            }
        }
        for (int still = 0; still < 3; still++) {       // (the axis that a turn leaves as it is)
            int p = (still + 1) % 3;
            int q = (still + 2) % 3;
            TURNS[POSES + still] = new int[] {pose(p, still), pose(q, still)};
            TURNS[POSES + 3 + still] = new int[] {pose(still, p), pose(still, q)};
        }
        for (int wide = 1; wide <= CubeMask.SIDE; wide++) {
            for (int high = 1; high <= CubeMask.SIDE; high++) {
                int[][] size = SIZE[wide - 1][high - 1];
                for (int w = 0; w < 3; w++) {
                    for (int h = 0; h < 3; h++) {
                        if (h != w) {
                            int[] slice = size[pose(w, h)];
                            slice[w] = wide;
                            slice[h] = high;
                            slice[3 - w - h] = 1;
                        }
                    }
                    int[] side = size[POSES + w];
                    int[] upOrDown = size[POSES + 3 + w];
                    Arrays.fill(side, wide);
                    side[w] = high;
                    Arrays.fill(upOrDown, high);
                    upOrDown[w] = wide;
                }
            }
        }
    }

    private static int pose(int w, int h) {
        return w * 2 + (h > w ? h - 1 : h);
    }

    private final Passages box;
    private final int[][] size;
    /** For each block looked at, by kind: where there is room, which of that is worked out, what is reached, what is gone on from. */
    private final long[][] room;
    private final int[] roomKnown;
    private final long[][] reached;
    private final long[][] done;
    /** The blocks with something new, each at most once. */
    private final int[] queue;
    private final boolean[] waiting;
    private int head;
    private int count;

    BigBody(Passages box, int wide, int high) {
        this.box = box;
        int blocks = box.blocks();
        room = new long[blocks][];
        roomKnown = new int[blocks];
        reached = new long[blocks][];
        done = new long[blocks][];
        queue = new int[blocks];
        waiting = new boolean[blocks];
        size = SIZE[wide - 1][high - 1];
    }

    boolean joined(Opening a, Opening b) {
        int goalBlock = box.block(b.x(), b.y(), b.z());
        long[] goal = new long[POSES];
        long any = 0;
        for (int pose = 0; pose < POSES; pose++) {
            goal[pose] = doorway(b, pose);
            any |= goal[pose];
        }
        if (any == 0) {
            return false;
        }
        for (int pose = 0; pose < POSES; pose++) {
            reach(pose, box.block(a.x(), a.y(), a.z()), doorway(a, pose));
        }
        while (count > 0) {
            int block = queue[head];
            head = head + 1 == queue.length ? 0 : head + 1;
            count--;
            goOn(block);
            waiting[block] = false;
            if (block == goalBlock) {
                for (int pose = 0; pose < POSES; pose++) {
                    if ((reached[block][pose] & goal[pose]) != 0) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    /** Where the body stands in the opening in that pose, on the opening's own side, with room on both sides of it. */
    private long doorway(Opening o, int pose) {
        int across = o.side().getAxis().ordinal();
        if (WAY[pose] != across) {
            return 0;
        }
        int tiles = CubeRules.tiles(o.cubes(), size[pose][across == 0 ? 2 : 0], size[pose][across == 1 ? 2 : 1]);
        if (tiles == 0) {
            return 0;
        }
        int block = box.block(o.x(), o.y(), o.z());
        return Long.expand(tiles, CubeRules.LAYER[o.side().ordinal()]) & room(pose, block)
                & CubeRules.across(room(pose, box.next(block, o.side())), o.side().getOpposite());
    }

    /** Goes on from everything new in the block until nothing in it is new. */
    private void goOn(int block) {
        long[] here = reached[block];
        long[] gone = done[block];
        boolean more = true;
        while (more) {
            more = false;
            for (int kind = 0; kind < KINDS; kind++) {
                long fresh = here[kind] & ~gone[kind];
                if (fresh == 0) {
                    continue;
                }
                more = true;
                gone[kind] |= fresh;
                if (kind < POSES) {
                    fresh = walked(kind, block, fresh);
                    here[kind] |= fresh;
                    gone[kind] |= fresh;
                    leave(kind, block, fresh, true);
                    leave(kind, block, fresh, false);
                    for (int turn = POSES; turn < KINDS; turn++) {
                        if (TURNS[turn][0] == kind || TURNS[turn][1] == kind) {
                            spread(turn, block, fresh, kind, turn, 0, false);       // (every box this slice lies in)
                        }
                    }
                } else {
                    spread(TURNS[kind][0], block, fresh, TURNS[kind][0], kind, 0, true);    // (every slice in this box)
                    spread(TURNS[kind][1], block, fresh, TURNS[kind][1], kind, 0, true);
                }
            }
        }
    }

    /** Along x, y and z by as much as the slice has to spare in the box. */
    private void spread(int kind, int block, long bits, int slice, int turn, int axis, boolean up) {
        while (axis < 3 && size[turn][axis] == size[slice][axis]) {
            axis++;
        }
        if (axis == 3) {
            reach(kind, block, bits);
            return;
        }
        int spare = size[turn][axis] - size[slice][axis];
        long in = bits;
        long out = 0;
        for (int i = 0; i < spare; i++) {
            out |= shifted(out, axis, up) | over(in, axis, up);
            in |= shifted(in, axis, up);
        }
        spread(kind, block, in, slice, turn, axis + 1, up);
        if (out != 0) {
            int next = box.next(block, (up ? PLUS : MINUS)[axis]);
            if (next >= 0) {
                spread(kind, next, out, slice, turn, axis + 1, up);
            }
        }
    }

    /** All the body gets to in the block by walking on along its way from there. */
    private long walked(int pose, int block, long from) {
        long free = room(pose, block);
        int axis = WAY[pose];
        for (int i = 0; i < 3; i++) {
            from |= (shifted(from, axis, true) | shifted(from, axis, false)) & free;
        }
        return from;
    }

    /** Walks on into the next block along its way. */
    private void leave(int pose, int block, long bits, boolean up) {
        long out = over(bits, WAY[pose], up);
        if (out != 0) {
            int next = box.next(block, (up ? PLUS : MINUS)[WAY[pose]]);
            if (next >= 0) {
                reach(pose, next, out);
            }
        }
    }

    private void reach(int kind, int block, long bits) {
        if (bits == 0) {
            return;
        }
        long[] here = reached[block];
        if (here == null) {
            here = reached[block] = new long[KINDS];
            done[block] = new long[KINDS];
        }
        long fresh = bits & ~here[kind];
        if (fresh == 0) {
            return;
        }
        fresh &= room(kind, block);
        if (fresh != 0) {
            here[kind] |= fresh;
            if (!waiting[block]) {
                waiting[block] = true;
                queue[(head + count) % queue.length] = block;
                count++;
            }
        }
    }

    /** Where that kind of slice or box can lie with its lowest corner in this block: all air, inside the blocks looked at. */
    private long room(int kind, int block) {
        if (room[block] == null) {
            room[block] = new long[KINDS];
        }
        if ((roomKnown[block] >> kind & 1) == 0) {
            roomKnown[block] |= 1 << kind;
            room[block][kind] = roomFrom(size[kind], 0, block);
        }
        return room[block][kind];
    }

    private long roomFrom(int[] dims, int axis, int block) {
        if (axis == 3) {
            return box.air(block);
        }
        long here = roomFrom(dims, axis + 1, block);
        if (dims[axis] == 1 || here == 0) {
            return here;
        }
        int next = box.next(block, PLUS[axis]);
        long beyond = next < 0 ? 0 : roomFrom(dims, axis + 1, next);
        long all = here;
        for (int i = 1; i < dims[axis]; i++) {
            here = shifted(here, axis, false) | over(beyond, axis, false);
            beyond = shifted(beyond, axis, false);
            all &= here;
        }
        return all;
    }

    /** The cubes one step along the axis, those that stay in the block. */
    private static long shifted(long bits, int axis, boolean up) {
        return up ? (bits & STAYS[axis]) << STEP[axis] : bits >>> STEP[axis] & STAYS[axis];
    }

    /** The cubes that leave the block on one step along the axis, as they lie in the next one. */
    private static long over(long bits, int axis, boolean up) {
        return CubeRules.across(bits, (up ? PLUS : MINUS)[axis]);
    }
}
