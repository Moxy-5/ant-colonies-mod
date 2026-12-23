package com.antcolonies.cubes;

import net.minecraft.core.Direction;

/** The box of blocks around two openings, each block read from the ground once, when it is first looked at. */
final class Passages {
    private static final Direction[] SIDES = Direction.values();

    final CubeGround ground;
    final int x0;
    final int y0;
    final int z0;
    final int nx;
    final int ny;
    final int nz;
    private final long[] air;
    private final long[] known;

    private Passages(CubeGround ground, int x0, int y0, int z0, int nx, int ny, int nz) {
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

    static Passages around(CubeGround ground, Opening a, Opening b) {
        if (Math.abs((long) a.x() - b.x()) > CubeRules.FARTHEST || Math.abs((long) a.y() - b.y()) > CubeRules.FARTHEST || Math.abs((long) a.z() - b.z()) > CubeRules.FARTHEST) {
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
        return new Passages(ground, x0, y0, z0, x1 - x0 + 1, y1 - y0 + 1, z1 - z0 + 1);
    }

    int blocks() {
        return air.length;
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
        return switch (side) {
            case WEST -> block % nx == 0 ? -1 : block - 1;
            case EAST -> block % nx == nx - 1 ? -1 : block + 1;
            case NORTH -> block % (nx * nz) < nx ? -1 : block - nx;
            case SOUTH -> block % (nx * nz) >= nx * (nz - 1) ? -1 : block + nx;
            case DOWN -> block < nx * nz ? -1 : block - nx * nz;
            case UP -> block >= nx * nz * (ny - 1) ? -1 : block + nx * nz;
        };
    }

    /** The cubes on the opening's own side of it that are still open through it. */
    long doorstep(Opening o) {
        int block = block(o.x(), o.y(), o.z());
        return Long.expand(o.cubes(), CubeRules.LAYER[o.side().ordinal()]) & air(block) & CubeRules.across(air(next(block, o.side())), o.side().getOpposite());
    }

    /** For a body of one cube: a flood through the air, block by block. */
    boolean joined(Opening a, Opening b) {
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
            long here = CubeRules.flood(reached[block], air(block));
            reached[block] = here;
            if (block == goalBlock && (here & goal) != 0) {
                return true;
            }
            for (Direction side : SIDES) {
                long over = CubeRules.across(here, side);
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
