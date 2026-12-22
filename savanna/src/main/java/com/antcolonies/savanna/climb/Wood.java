package com.antcolonies.savanna.climb;

import java.util.List;

/**
 * A tree as a climber feels it: quarter-block cells round it, each open, wood, leaves or the ground, and the hive's wax as
 * boxes. Everything the climb's rule asks of the world it asks of this copy, so it can be worked out away from the game's own
 * thread. Places are in blocks from the tree's foot (the block {@code 0, 0, 0}); a cell {@code q} is its place in quarters.
 * Outside the copy is open air, and under it ground.
 *
 * <p>The answers are the offline tools' ({@code tools/badger_raid_poses.py}'s Tree), which step along a line in small steps:
 * here whole cells are jumped, and the same step is found.
 */
public final class Wood {
    public static final byte OPEN = 0, WOOD = 1, LEAF = 2, GROUND = 3;
    /** The six ways out of a cell (x, y, z), in the tools' order. */
    private static final int[][] WAYS = {{1, 0, 0}, {-1, 0, 0}, {0, 1, 0}, {0, -1, 0}, {0, 0, 1}, {0, 0, -1}};
    /** Where a cast line met the wood: just outside it, and the way out of the face it met. */
    record Hit(double[] at, double[] normal) {
    }

    private final int x0, y0, z0, nx, ny, nz;
    private final byte[] cells;
    /** The hive's wax (x, y, z from and to, blocks), and one box round it all. */
    private double[][] wax = new double[0][];
    private double[] round;

    /** An empty copy: from quarter cell (x0, y0, z0), so many cells each way. */
    public Wood(int x0, int y0, int z0, int nx, int ny, int nz) {
        this.x0 = x0;
        this.y0 = y0;
        this.z0 = z0;
        this.nx = nx;
        this.ny = ny;
        this.nz = nz;
        this.cells = new byte[nx * ny * nz];
    }

    private int index(int qx, int qy, int qz) {
        return (qy * nz + qz) * nx + qx;
    }

    /** Puts a cell; wood goes over leaves, nothing goes over wood. */
    public void put(int qx, int qy, int qz, byte what) {
        int x = qx - x0, y = qy - y0, z = qz - z0;
        if (x >= 0 && y >= 0 && z >= 0 && x < nx && y < ny && z < nz) {
            int i = index(x, y, z);
            if (cells[i] == OPEN || what != LEAF) {
                cells[i] = what;
            }
        }
    }

    /** Whether a cell is over the land read (outside it nothing is known, and no way goes there). */
    boolean within(int qx, int qz) {
        return qx >= x0 && qx < x0 + nx && qz >= z0 && qz < z0 + nz;
    }

    /** Puts a whole block. */
    public void block(int x, int y, int z, byte what) {
        for (int i = 0; i < 64; i++) {
            put(x * 4 + (i & 3), y * 4 + (i >> 4), z * 4 + ((i >> 2) & 3), what);
        }
    }

    /** Puts the cells of a block named by a mask ({@code (ly << 4) | (lz << 2) | lx}, as {@code LimbCubes} has them). */
    public void cubes(int x, int y, int z, long mask, byte what) {
        for (int i = 0; i < 64; i++) {
            if ((mask >> i & 1) != 0) {
                put(x * 4 + (i & 3), y * 4 + (i >> 4), z * 4 + ((i >> 2) & 3), what);
            }
        }
    }

    public void wax(List<double[]> boxes) {
        wax = boxes.toArray(double[][]::new);
        round = null;
        for (double[] b : wax) {
            if (round == null) {
                round = b.clone();
            }
            for (int i = 0; i < 3; i++) {
                round[i] = Math.min(round[i], b[i]);
                round[i + 3] = Math.max(round[i + 3], b[i + 3]);
            }
        }
    }

    byte cell(int qx, int qy, int qz) {
        if (qy < y0) {
            return GROUND;
        }
        int x = qx - x0, y = qy - y0, z = qz - z0;
        return x < 0 || z < 0 || x >= nx || y >= ny || z >= nz ? OPEN : cells[index(x, y, z)];
    }

    /** Wood or ground: what he stands on and grips. */
    boolean firm(int qx, int qy, int qz) {
        return (cell(qx, qy, qz) & 1) != 0;
    }

    /** Neither firm nor leaves. */
    boolean open(int qx, int qy, int qz) {
        return cell(qx, qy, qz) == OPEN;
    }

    boolean firmAt(double x, double y, double z) {
        return firm(floor4(x), floor4(y), floor4(z));
    }

    private static int floor4(double v) {
        return (int) Math.floor(v * 4);
    }

    private boolean inWax(double x, double y, double z) {
        for (double[] b : wax) {
            if (b[0] <= x && x <= b[3] && b[1] <= y && y <= b[4] && b[2] <= z && z <= b[5]) {
                return true;
            }
        }
        return false;
    }

    /** Whether a place is within a quarter block of the wax. */
    private boolean nearWax(double x, double y, double z) {
        return round != null && x > round[0] - 0.26 && x < round[3] + 0.26 && y > round[1] - 0.26 && y < round[4] + 0.26
                && z > round[2] - 0.26 && z < round[5] + 0.26;
    }

    /** The share of v's step to the next cell wall along d, from v (blocks): infinite where d stands still. */
    private static double wall(double v, double d) {
        if (d > 0) {
            return ((Math.floor(v * 4) + 1) / 4 - v) / d;
        }
        return d < 0 ? (Math.floor(v * 4) / 4 - v) / d : Double.POSITIVE_INFINITY;
    }

    /**
     * Steps from a place along d, so many steps of one length: the first step (from {@code from}) whose place is firm (or, for
     * {@code wanted} false, is not), or -1. A cell's inside is all one, so whole cells are passed at once.
     */
    private int first(double px, double py, double pz, double dx, double dy, double dz, double step, int from, int most, boolean wanted) {
        int i = from;
        while (i <= most) {
            double t = i * step, x = px + dx * t, y = py + dy * t, z = pz + dz * t;
            if (firmAt(x, y, z) == wanted) {
                return i;
            }
            double exit = Math.min(wall(x, dx), Math.min(wall(y, dy), wall(z, dz)));
            i += Math.max(1, (int) Math.min(most + 1, Math.floor(exit / step)));   // (tried too: the sums may be a hair off)
        }
        return -1;
    }

    /** The first firm cell from p along d (length 1) within reach (blocks), or null; null too from inside. */
    Hit cast(double[] p, double[] d, double reach) {
        if (firmAt(p[0], p[1], p[2])) {
            return null;
        }
        double step = 1.0 / 128;
        int i = first(p[0], p[1], p[2], d[0], d[1], d[2], step, 1, (int) (reach / step) + 1, true);
        if (i < 0) {
            return null;
        }
        double[] b = Space.add(p, d, i * step), a = Space.add(p, d, (i - 1) * step);
        for (int k = 0; k < 12; k++) {
            double[] mid = {(a[0] + b[0]) * 0.5, (a[1] + b[1]) * 0.5, (a[2] + b[2]) * 0.5};
            if (firmAt(mid[0], mid[1], mid[2])) {
                b = mid;
            } else {
                a = mid;
            }
        }
        int ax = -1, any = 0;
        for (int k = 0; k < 3; k++) {
            if (floor4(a[k]) != floor4(b[k]) && (ax < 0 || Math.abs(d[k]) > Math.abs(d[ax]))) {
                ax = k;
            }
            if (Math.abs(d[k]) > Math.abs(d[any])) {
                any = k;
            }
        }
        ax = ax < 0 ? any : ax;
        double[] normal = new double[3];
        normal[ax] = floor4(a[ax]) > floor4(b[ax]) ? 1.0 : -1.0;
        return new Hit(a, normal);
    }

    /** How deep a place lies in the wood along the way out n (px; 0 outside, 4 at most). */
    double depth(double x, double y, double z, double[] n) {
        if (!firmAt(x, y, z)) {
            return 0.0;
        }
        int i = first(x, y, z, n[0], n[1], n[2], 1.0 / 256, 1, 64, false);
        return i < 0 ? 4.0 : i / 16.0;
    }

    /** How far a place lies off the wood under it against n (px, 3 at most; minus its depth inside). */
    double height(double x, double y, double z, double[] n) {
        if (firmAt(x, y, z)) {
            return -depth(x, y, z, n);
        }
        int i = first(x, y, z, -n[0], -n[1], -n[2], 1.0 / 256, 1, 48, true);
        return i < 0 ? 3.0 : i / 16.0;
    }

    /**
     * The shortest way out of the wood (and the wax, if it counts) from a place, of the six straight ones: how many steps of a
     * sixteenth of a pixel, times eight, plus the way ({@link #way}); 0 outside, 64 steps and way 7 where none is within 4 px.
     */
    int out(double x, double y, double z, boolean withWax) {
        int qx = floor4(x), qy = floor4(y), qz = floor4(z);
        if (withWax && nearWax(x, y, z)) {
            return outBySteps(x, y, z);
        }
        if (!firm(qx, qy, qz)) {
            return 0;
        }
        int best = 64, way = 7;
        for (int w = 0; w < 6; w++) {
            int[] d = WAYS[w];
            if (firm(qx + d[0], qy + d[1], qz + d[2])) {
                continue;
            }
            double v = (w >> 1) == 0 ? x * 4 - qx : (w >> 1) == 1 ? y * 4 - qy : z * 4 - qz;   // the share of the cell passed
            int k = (w & 1) == 0 ? (int) Math.ceil((1.0 - v) * 64) : (int) Math.floor(v * 64) + 1;
            k = Math.max(k, 1);
            if (k < best) {
                best = k;
                way = w;
            }
        }
        return best << 3 | way;
    }

    /** {@link #out} where wax is near: step by step. */
    private int outBySteps(double x, double y, double z) {
        if (!firmAt(x, y, z) && !inWax(x, y, z)) {
            return 0;
        }
        int best = 64, way = 7;
        for (int w = 0; w < 6; w++) {
            int[] d = WAYS[w];
            for (int k = 1; k < best; k++) {
                double t = k / 256.0, px = x + d[0] * t, py = y + d[1] * t, pz = z + d[2] * t;
                if (!firmAt(px, py, pz) && !inWax(px, py, pz)) {
                    best = k;
                    way = w;
                    break;
                }
            }
        }
        return best << 3 | way;
    }

    /** {@link #out}'s depth in px. */
    static double deep(int out) {
        return (out >> 3) / 16.0;
    }

    /** {@link #out}'s way out, or null where there is none. */
    static double[] way(int out) {
        int w = out & 7;
        return w > 5 ? null : new double[] {WAYS[w][0], WAYS[w][1], WAYS[w][2]};
    }
}
