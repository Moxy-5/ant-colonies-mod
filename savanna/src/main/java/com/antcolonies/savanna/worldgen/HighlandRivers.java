package com.antcolonies.savanna.worldgen;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.concurrent.ConcurrentHashMap;

import it.unimi.dsi.fastutil.longs.Long2DoubleOpenHashMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongArrayList;

import org.jetbrains.annotations.Nullable;

/**
 * The highland's rivers (the user, 2026-12-17: "full waterfalls", "turn the river loops into lakes"; {@code
 * docs/plans/highland.md}, step 3). They run where Minecraft's own rivers would, had the dry land not ended them: along the
 * line where its river noise crosses zero. Each holds its level, drops whole at a granite ledge and cuts a gorge that grows
 * shallow till the next; it ends in a broad pool in dry land, or runs down into the savanna's own river; where the line
 * closes into a ring a lake stands in it instead.
 *
 * <p>Any chunk must find the very same river, whichever is made first. So a river is traced whole from wherever it is first
 * met ({@link #trace}), from an end both ways would agree on, and kept; its land is then worked out a square at a time
 * ({@link #square}), looking a few blocks past the square's edge for its banks.
 *
 * <p>The rule is the page's ({@code tools/drylands/highland/highland.js}: {@code Rivers}, {@code run}, {@code pond}, {@code
 * block}; change it there first, then {@code node tools/drylands/highland/golden.js}; {@code HighlandRiversTest} holds this to it).
 */
public final class HighlandRivers {
    /** What the rivers read of a world, in blocks. */
    interface Land {
        /** The river noise, asked only at every {@link #GRID}th block. */
        double river(int x, int z);

        /** How high the land stands over 70 before any river, its ledges and its roll left out; asked as {@link #river}. */
        double over(int x, int z);

        /** Whether a river of the highland may run here at all. */
        boolean here(double x, double z);

        /** Whether Minecraft's own river still has a valley here to run down into. */
        boolean valley(double x, double z);

        /** Whether any of a square of the land may hold one (a quick look). */
        boolean any(int x0, int z0, int side);

        /** The land's own ground (its top block, unrounded), its ledges in it, its roll left out. */
        double high(int x, int z);

        /** The gentle roll on top of that. */
        double roll(int x, int z);

        /** Whether a spot lies inside the rocky steppe itself (the big caves' land). */
        boolean steppe(double x, double z);

        /**
         * The whole steppes of this land, each with its one river ({@link #own}): then no other river runs, and the line's rings
         * deep in a steppe are its lakes. Null (the page's made-up land of {@code highland/golden.js}): rivers run wherever the line does.
         */
        default @Nullable Steppes steppes() {
            return null;
        }
    }

    /** How high a land stands over the plain at a spot. */
    interface Lie {
        double at(double x, double z);
    }

    /** One river, a point every {@link #STEP} blocks, or (one point) a lake. */
    public static final class River {
        final double[] x, z;
        /** The land along it, smoothed; how wide it is to either side; how near the foot of a big fall, 0 to 1. */
        final double[] land, half, pool;
        /** The level of its water over 69. */
        final int[] level;
        final boolean lake;
        /** How high its great falls are. */
        final int big;
        /** Its first crossing: what orders the rivers the same for everyone. */
        long key;

        River(double[] x, double[] z, double[] land, int[] level, double[] half, double[] pool, boolean lake) {
            this(x, z, land, level, half, pool, lake, BIG);
        }

        River(double[] x, double[] z, double[] land, int[] level, double[] half, double[] pool, boolean lake, int big) {
            this.big = big;
            this.x = x;
            this.z = z;
            this.land = land;
            this.level = level;
            this.half = half;
            this.pool = pool;
            this.lake = lake;
        }
    }

    /** What a column is. */
    public static final byte LAND = 0, WATER = 1, ROCK = 2, BANK = 3;

    /**
     * A square of the land with its rivers in it; arrays by {@code x * side + z}: the top block of the ground, of the water (0:
     * none), the level of the river by it (0: none near), how far outside the water's edge, what it is, how near the foot of a big fall, and the
     * ground as it was.
     */
    public record Square(int x0, int z0, int side, short[] ground, short[] water, short[] level, float[] away, byte[] kind, float[] pool, short[] was) {
        public int at(int x, int z) {
            return (x - x0) * side + z - z0;
        }

        /** The top block of a column's ground once the river has been cut, from what it was in the world ({@code top}). */
        int top(int i, int top) {
            return switch (kind[i]) {
                case WATER -> water[i] <= SEA ? Math.min(top, ground[i]) : ground[i]; // (the savanna's own river keeps its bed)
                case LAND -> ground[i] < was[i] ? Math.min(top, bank(i, top)) : ground[i] > was[i] ? Math.max(top, ground[i]) : top;
                default -> ground[i];
            };
        }

        /**
         * A soft bank's height where the world's ground stands higher than this square took it for (where no shelf is cut Minecraft's
         * land lies up to two and a half blocks over its own measure): the same share of the way up from the water, to the ground as
         * it really is, so the bank runs out into it with no step.
         */
        private int bank(int i, int top) {
            int foot = level[i] + 1;
            return top > was[i] && was[i] > foot && ground[i] >= foot ? foot + (int) Math.round((ground[i] - foot) * (double) (top - foot) / (was[i] - foot)) : ground[i];
        }

        /** Whether a column is the river's own: its water, the rocks in it, its banks and its gorge. */
        boolean river(int x, int z) {
            return kind[at(x, z)] != LAND;
        }
    }

    /** The noise is read every so many blocks and drawn straight between; a river is a point every {@link #STEP}. */
    static final int GRID = 4, STEP = 2;
    /** A whole fall, a small step, and a typical river's width, in blocks. */
    private static final int BIG = 10, SMALL = 2;
    private static final double WIDTH = 11;
    /** The longest ring that is a lake; the longest dry gap a river runs over; the shortest river. */
    private static final double RING = 1600, GAP = 80, SHORT = 200;
    private static final int TILE = 256;
    /** How far from its middle a river shapes the land; how far round a column its banks look. */
    static final int REACH = 64;
    private static final int SEE = 4;
    /** The water of the savanna's own rivers, and the sea. */
    public static final int SEA = 62;
    /** The biggest lake, from its middle. */
    private static final double LAKE = 44;

    private final Land land;
    private final Map<Long, List<River>> tiles = new ConcurrentHashMap<>();
    private final Long2ObjectOpenHashMap<River> known = new Long2ObjectOpenHashMap<>();
    private final Long2DoubleOpenHashMap rivers = new Long2DoubleOpenHashMap(), heights = new Long2DoubleOpenHashMap();

    /** The kopjes' groups by the chunk of their grid, each moved aside for these rivers ({@link KopjeStructure#group}), so they are worked out once a world. */
    final Map<Long, List<com.antcolonies.savanna.worldgen.kopje.Kopjes.Place>> kopjes = new ConcurrentHashMap<>();

    /** The streams born at those groups, the same way ({@link KopjeStructure#springs}). */
    final Map<Long, List<KopjeSpring.Spring>> springs = new ConcurrentHashMap<>();

    HighlandRivers(Land land) {
        this.land = land;
        rivers.defaultReturnValue(Double.NaN);
        heights.defaultReturnValue(Double.NaN);
    }

    // ---------------------------------------------------------------- crossings: where the river noise changes sides between two points of the grid

    private static final int MIDDLE = 1 << 28;

    /** The crossing between point (i, j) and the next in x ({@code way} 0) or z (1); in order of i, then j, then way. */
    private static long crossing(int i, int j, int way) {
        return (long) (i + MIDDLE) << 32 | (long) (j + MIDDLE) << 1 | way;
    }

    private static int i(long crossing) {
        return (int) (crossing >> 32) - MIDDLE;
    }

    private static int j(long crossing) {
        return (int) ((crossing & 0xFFFFFFFFL) >> 1) - MIDDLE;
    }

    private static int way(long crossing) {
        return (int) (crossing & 1);
    }

    private double river(int i, int j) {
        long key = (long) i << 32 | j & 0xFFFFFFFFL;
        double v = rivers.get(key);
        if (Double.isNaN(v)) {
            rivers.put(key, v = land.river(i * GRID, j * GRID));
        }
        return v;
    }

    private double over(int i, int j) {
        long key = (long) i << 32 | j & 0xFFFFFFFFL;
        double v = heights.get(key);
        if (Double.isNaN(v)) {
            heights.put(key, v = land.over(i * GRID, j * GRID));
        }
        return v;
    }

    private double over(double x, double z) {
        int i = (int) Math.floor(x / GRID), j = (int) Math.floor(z / GRID);
        double p = x / GRID - i, q = z / GRID - j;
        return (over(i, j) * (1 - p) + over(i + 1, j) * p) * (1 - q) + (over(i, j + 1) * (1 - p) + over(i + 1, j + 1) * p) * q;
    }

    private boolean crosses(int i, int j, int way) {
        return river(i, j) > 0 != river(i + 1 - way, j + way) > 0;
    }

    private double[] spot(long e) {
        int i = i(e), j = j(e), way = way(e);
        double a = river(i, j), b = river(i + 1 - way, j + way), t = a / (a - b);
        return new double[] {(i + (way != 0 ? 0 : t)) * GRID, (j + (way != 0 ? t : 0)) * GRID};
    }

    /** Whether a river of the highland runs here: up on it, or still on its way down a valley to the savanna's own. */
    private boolean runs(double[] p) {
        if (!land.here(p[0], p[1])) {
            return false;
        }
        double l = over(p[0], p[1]);
        return l > 2.6 || l > -8.5 && land.valley(p[0], p[1]);
    }

    /** Out of cell (i, j), come into by the crossing e: the crossing the line leaves by. */
    private long through(int i, int j, long e) {
        long[] c = new long[4];
        int n = 0, at = 0;
        for (int side = 0; side < 4; side++) {
            int a = side == 1 ? i + 1 : i, b = side == 2 ? j + 1 : j, way = side & 1;
            if (crosses(a, b, way)) {
                c[n] = crossing(a, b, way);
                at = c[n] == e ? n : at;
                n++;
            }
        }
        if (n == 2) {
            return c[1 - at];
        }
        boolean mid = river(i, j) + river(i + 1, j) + river(i, j + 1) + river(i + 1, j + 1) > 0 == river(i, j) > 0;
        return c[mid ? at ^ 1 : 3 - at];
    }

    private interface Stop {
        boolean at(double[] spot, double gone);
    }

    /** The line from a crossing, one way, into {@code out} (itself left out), till {@code stop} says so; whether it came round first. */
    private boolean follow(long from, boolean on, Stop stop, LongArrayList out) {
        long e = from;
        int ci = i(e), cj = j(e);
        if (!on) {
            ci -= way(e);
            cj -= 1 - way(e);
        }
        double[] was = spot(e);
        while (true) {
            e = through(ci, cj, e);
            if (e == from) {
                return true;
            }
            double[] p = spot(e);
            double gone = Math.hypot(p[0] - was[0], p[1] - was[1]);
            was = p;
            if (stop.at(p, gone)) {
                return false;
            }
            out.add(e);
            if (way(e) != 0) {
                ci = ci == i(e) ? i(e) - 1 : i(e);
            } else {
                cj = cj == j(e) ? j(e) - 1 : j(e);
            }
        }
    }

    /** A way along the line from a crossing, as far as a river runs, short dry gaps and all; whether it came round. */
    private boolean along(long from, boolean on, LongArrayList out) {
        double[] dry = {0};
        int[] n = {0, 0};
        boolean[] met = {false};
        boolean round = follow(from, on, (p, gone) -> {
            boolean runs = runs(p);
            dry[0] = runs ? 0 : dry[0] + gone;
            if (dry[0] > GAP) {
                return true; // (this spot is never put in the line, so it must not be counted: a line made longer than it is ends a billion blocks off)
            }
            n[0]++;
            if (runs || !met[0] && over(p[0], p[1]) < -7) { // its end, or the first spot past it where the savanna's (or a forest's) own river runs: into that
                n[1] = n[0];
                met[0] = !runs;
            }
            return false;
        }, out);
        if (!round) {
            out.size(n[1]);
        }
        return round;
    }

    private @Nullable River found(@Nullable River river, LongArrayList line) {
        for (int k = 0; k < line.size(); k++) {
            known.put(line.getLong(k), river);
        }
        return river;
    }

    /** Works out the river (or the lake of a ring) a crossing belongs to, or that none comes of it. */
    private void trace(long e) {
        LongArrayList on = new LongArrayList();
        double[] gone = {0};
        if (follow(e, true, (p, d) -> (gone[0] += d) > RING, on)) {
            lake(e, on);
            return;
        }
        on.clear();
        if (along(e, true, on)) {
            lake(e, on);
            return;
        }
        LongArrayList back = new LongArrayList();
        if (land.steppes() != null) { // (a whole steppe has its one river, and the line's rings are its lakes: nothing else runs)
            found(null, on);
            known.put(e, null);
            return;
        }
        along(e, false, back);
        Collections.reverse(back);
        back.add(e);
        back.addAll(on);
        if (back.getLong(0) > back.getLong(back.size() - 1)) {
            Collections.reverse(back);
        }
        double[][] p = even(back, false);
        int n = p.length;
        double[] raw = new double[n];
        double most = Double.NEGATIVE_INFINITY;
        for (int k = 0; k < n; k++) {
            raw[k] = over(p[k][0], p[k][1]);
            most = Math.max(most, raw[k]);
        }
        if (n * STEP < SHORT || most < 5) {
            found(null, back);
            return;
        }
        River river = run(p, raw, raw[0] >= -7, raw[n - 1] >= -7);
        river.key = back.getLong(0);
        found(river, back);
    }

    private void lake(long e, LongArrayList round) {
        // begun at the ring's first crossing, on toward the lesser of the two beside it
        int n = round.size() + 1, first = 0;
        long[] all = new long[n];
        all[0] = e;
        for (int k = 1; k < n; k++) {
            all[k] = round.getLong(k - 1);
            first = all[k] < all[first] ? k : first;
        }
        int way = all[(first + 1) % n] > all[(first + n - 1) % n] ? -1 : 1;
        LongArrayList ring = new LongArrayList(n);
        for (int k = 0; k < n; k++) {
            ring.add(all[Math.floorMod(first + way * k, n)]);
        }
        River lake = pond(even(ring, true));
        Steppes steppes = land.steppes();
        if (lake != null && steppes != null) { // deep in a steppe, and clear of its river
            int x = (int) Math.floor(lake.x[0]), z = (int) Math.floor(lake.z[0]);
            boolean clear = steppes.into(x, z) > 70;
            for (Steppes.Steppe s : clear ? steppes.near(x, z) : List.<Steppes.Steppe>of()) {
                River river = own(s);
                for (int k = 0; k < river.x.length && clear; k++) {
                    clear = Math.hypot(river.x[k] - lake.x[0], river.z[k] - lake.z[0]) > lake.half[0] * 1.4 + 40;
                }
            }
            lake = clear ? lake : null;
        }
        if (lake != null) {
            lake.key = ring.getLong(0);
        }
        found(lake, ring);
    }

    /** A line of crossings as points {@link #STEP} blocks apart. */
    private double[][] even(LongArrayList line, boolean closed) {
        List<double[]> out = new ArrayList<>();
        double[] a = spot(line.getLong(0));
        out.add(a);
        double left = STEP;
        for (int q = 1; q < line.size() + (closed ? 1 : 0); q++) {
            double ax = a[0], az = a[1];
            double[] b = spot(line.getLong(q % line.size()));
            double d = Math.hypot(b[0] - ax, b[1] - az);
            while (d >= left) {
                double f = left / d;
                ax += (b[0] - ax) * f;
                az += (b[1] - az) * f;
                out.add(new double[] {ax, az});
                d -= left;
                left = STEP;
            }
            left -= d;
            a = b;
        }
        return out.toArray(double[][]::new);
    }

    // ---------------------------------------------------------------- a river's level and width

    /** The level over 69 where the land along a river's middle stands {@code l} up: the sawtooth that makes falls and gorges. */
    static int level(double l) {
        return level(l, BIG);
    }

    /** That, for a river whose great falls are {@code big} high. */
    static int level(double l, int big) {
        if (l < 0) {
            return l < -5 ? SEA - 69 : l < -3 ? -5 : -3; // (down through the lower land, and level with the savanna's own rivers)
        }
        int t = big + 2 * SMALL, k = (int) Math.floor(l / t);
        double r = l - k * t;
        return k * t + 2 * (int) Math.min(SMALL, Math.floor(r / (t / (SMALL + 1.0))));
    }

    /** The levels along a river: short bumps and dips taken out, so its falls stand apart. */
    private static int[] levels(double[] l, int big) {
        int n = l.length;
        int[] v = new int[n];
        for (int i = 0; i < n; i++) {
            v[i] = level(l[i], big);
        }
        for (int pass = 0; pass < 40; pass++) {
            boolean done = true;
            int a = end(v, 0);
            while (done && a < n) {
                int b = end(v, a);
                if (b >= n) {
                    break;
                }
                int len = (b - a) * STEP, p = v[a - 1], q = v[b], here = v[a];
                if (here > p && here > q && len < 90) { // a short hump
                    Arrays.fill(v, a, b, Math.max(p, q));
                    done = false;
                } else if (here < p && here < q && len < 40) { // a short dip made a pool
                    int g = (int) Math.ceil((40 - len) / (double) STEP / 2);
                    Arrays.fill(v, Math.max(0, a - g), Math.min(n, b + g), here);
                    done = false;
                } else if (here > p != here > q && Math.abs(p - q) <= big + 3 * SMALL && len < (Math.abs(p - q) > 4 ? 22 : 14)) { // two falls on each other's heels made one
                    Arrays.fill(v, a, b, Math.min(p, q));
                    done = false;
                }
                a = b;
            }
            if (done) {
                break;
            }
        }
        return v;
    }

    /** Where the stretch of one level that begins at {@code a} ends. */
    private static int end(int[] v, int a) {
        int b = a;
        while (b < v.length && v[b] == v[a]) {
            b++;
        }
        return b;
    }

    /** One stretch of river from the land along it. {@code poolFirst}, {@code poolLast}: which of its ends die out in an oasis. */
    private static River run(double[][] p, double[] raw, boolean poolFirst, boolean poolLast) {
        return run(p, raw, poolFirst, poolLast, BIG);
    }

    private static River run(double[][] p, double[] raw, boolean poolFirst, boolean poolLast, int big) {
        int m = p.length;
        double[] l = new double[m], body = new double[m], half = new double[m], pool = new double[m], x = new double[m], z = new double[m];
        for (int i = 0; i < m; i++) {
            double s = 0, w = 0;
            for (int k = -14; k <= 14; k++) {
                int g = 15 - Math.abs(k);
                s += raw[Math.max(0, Math.min(m - 1, i + k))] * g;
                w += g;
            }
            l[i] = s / w;
            x[i] = p[i][0];
            z[i] = p[i][1];
        }
        int[] v = levels(l, big);
        for (int k = 1; k < m; k++) {
            if (Math.abs(v[k] - v[k - 1]) >= Math.max(4, big - 1)) {
                int down = v[k] < v[k - 1] ? 1 : -1;
                for (int a = 0; a < 14; a++) {
                    int b = (down > 0 ? k : k - 1) + down * a;
                    if (b >= 0 && b < m) {
                        pool[b] = Math.max(pool[b], Highland.smooth(14, 3, a));
                    }
                }
            }
        }
        for (int k = 0; k < m; k++) {
            double slope = Math.abs(l[Math.min(m - 1, k + 20)] - l[Math.max(0, k - 20)]) / (STEP * 40), last = Math.min(poolFirst ? k : 999, poolLast ? m - 1 - k : 999) * STEP;
            body[k] = WIDTH / 2 + (Highland.noise(x[k] * .05, z[k] * .05, 61) - .5) * 2.4 + 8 * Highland.smooth(.020, .004, slope) * Highland.smooth(1, 5, l[k])
                    + pool[k] * big * .55 + Highland.smooth(44, 12, last) * 11;
        }
        for (int k = 0; k < m; k++) {
            double s = 0;
            int w = 0;
            for (int a = Math.max(0, k - 4); a <= Math.min(m - 1, k + 4); a++) {
                s += body[a];
                w++;
            }
            half[k] = s / w;
        }
        return new River(x, z, l, v, half, pool, false, big);
    }

    // ---------------------------------------------------------------- a whole steppe's one river

    /** No point of a steppe's river lies farther from its middle than this, each way (a river that would is ended in a pool there). */
    static final int OWN_REACH = 2000;

    /**
     * A whole steppe's one river (the page's {@code steppe_land/steppe.js}, {@code whole}): born at the top of its hill, down
     * through it and out, on as itself to where the savanna's river is whole, the land along it never rising again; its two
     * great falls as high as its spring needs, narrower beyond the edge. {@code real}: the world's own land where there is one,
     * so the river never stands over it.
     */
    static River own(Steppes all, Steppes.Steppe s, @Nullable Lie real) {
        double[][] line = s.river;
        List<double[]> way = new ArrayList<>(Arrays.asList(line).subList(all.born(s), line.length));
        double[] last = way.get(way.size() - 1);
        if (s.met && all.valley(s, last[0], last[1]) > -8) { // on to where the savanna's river is whole
            double[] dir = way.size() > 1 ? way.get(way.size() - 2) : last;
            double x = last[0], z = last[1], hx = x - dir[0], hz = z - dir[1];
            for (int k = 0; k < 60 && all.valley(s, x, z) > -9; k++) {
                double gx = all.w(x + 6, z) - all.w(x - 6, z), gz = all.w(x, z + 6) - all.w(x, z - 6), g = Math.hypot(gx, gz);
                g = g == 0 ? 1e-9 : g;
                int f = -gz * hx + gx * hz < 0 ? -1 : 1;
                hx = -gz / g * 8 * f;
                hz = gx / g * 8 * f;
                x += hx;
                z += hz;
                double m = Math.max(-4, Math.min(4, all.w(x, z) / (g / 12)));
                x -= gx / g * m;
                z -= gz / g * m;
                way.add(new double[] {x, z});
            }
        }
        List<double[]> raw = new ArrayList<>();
        raw.add(way.get(0));
        double left = STEP;
        boolean cut = false;
        for (int q = 1; q < way.size() && !cut; q++) {
            double ax = way.get(q - 1)[0], az = way.get(q - 1)[1], bx = way.get(q)[0], bz = way.get(q)[1], e = Math.hypot(bx - ax, bz - az);
            while (e >= left) {
                double f = left / e;
                ax += (bx - ax) * f;
                az += (bz - az) * f;
                if (Math.abs(ax - s.x) > OWN_REACH - 8 || Math.abs(az - s.z) > OWN_REACH - 8) {
                    cut = true;
                    break;
                }
                raw.add(new double[] {ax, az});
                e -= left;
                left = STEP;
            }
            left -= e;
        }
        int n = raw.size();
        double[][] p = raw.toArray(double[][]::new);
        double[] low = new double[n];
        double least = 1e9;
        for (int k = 0; k < n; k++) {
            double l = all.up(s, p[k][0], p[k][1]);
            least = Math.min(least, real == null ? l : Math.min(l, real.at(p[k][0], p[k][1])));
            low[k] = least;
        }
        for (int k = n - 2; k >= 0; k--) { // down into the savanna's valley by small steps, not one fall; and beyond the edge no faster than 1 in 17, so every great fall stands inside
            boolean out = s.outside(p[k][0], p[k][1]) > 0;
            if (low[k] < 4 || out) {
                low[k] = Math.min(low[k], Math.max(low[k + 1], -7.5) + (out ? .12 : .2));
            }
        }
        int big = Math.max(4, Math.min(11, (int) Math.floor(low[Math.min(14, n - 1)] / 2) - 4)); // two great falls, so high that it is born level with its land
        River river = run(p, low, true, !s.met || cut, big);
        for (int k = 0; k < n; k++) {
            river.half[k] = Math.min(river.half[k], 9 - 4.5 * Highland.smooth(0, 70, s.outside(p[k][0], p[k][1]))) + (k < 22 ? 1.5 : 0);
        }
        river.key = (long) s.x << 32 ^ s.z & 0xFFFFFFFFL; // (far under every crossing's)
        return river;
    }

    private final Map<Steppes.Steppe, River> owned = new ConcurrentHashMap<>();

    /** A steppe's one river, kept. */
    River own(Steppes.Steppe s) {
        River river = owned.get(s);
        if (river == null) {
            River made = own(land.steppes(), s, this::over), was = owned.putIfAbsent(s, made);
            river = was != null ? was : made;
        }
        return river;
    }

    /**
     * A steppe's one river in numbers (the tests'): how long in blocks, the level of its spring and of its end (as {@link River#level}),
     * its great falls (4 or more), how many of them outside the steppe, whether it ever rises, whether it runs on into the savanna's
     * river, and where it ends.
     */
    public record Own(int blocks, int spring, int end, int falls, int fallsOutside, boolean rises, boolean met, int endX, int endZ) {
    }

    /** A steppe's one river, for the caves. */
    synchronized River ownRiver(Steppes.Steppe s) {
        return own(s);
    }

    /** What the rivers read of the land. */
    Land land() {
        return land;
    }

    public synchronized Own ownOf(Steppes.Steppe s) {
        River r = own(s);
        int n = r.x.length, falls = 0, outside = 0;
        boolean rises = false;
        for (int k = 1; k < n; k++) {
            rises |= r.level[k] > r.level[k - 1];
            if (r.level[k - 1] - r.level[k] >= 4) {
                falls++;
                outside += s.outside(r.x[k], r.z[k]) > 0 ? 1 : 0;
            }
        }
        return new Own(n * STEP, r.level[0], r.level[n - 1], falls, outside, rises, s.met, (int) Math.floor(r.x[n - 1]), (int) Math.floor(r.z[n - 1]));
    }

    /** The lake that stands where a river would run in a ring: in the ring's roomiest place, as big as it has room for; null where the land is low and dry. */
    private @Nullable River pond(double[][] p) {
        double x0 = Double.MAX_VALUE, x1 = -Double.MAX_VALUE, z0 = x0, z1 = x1;
        for (double[] q : p) {
            x0 = Math.min(x0, q[0]);
            x1 = Math.max(x1, q[0]);
            z0 = Math.min(z0, q[1]);
            z1 = Math.max(z1, q[1]);
        }
        int n = p.length;
        if (n * STEP < 60) {
            return null;
        }
        double step = Math.max(2, (x1 - x0 + z1 - z0) / 40), room = 0, mx = 0, mz = 0;
        for (double x = x0; x <= x1; x += step) {
            for (double z = z0; z <= z1; z += step) {
                boolean in = false;
                double d = 1e9;
                for (int i = 0, j = n - 1; i < n; j = i++) {
                    double ax = p[i][0], az = p[i][1], bx = p[j][0], bz = p[j][1];
                    if (az > z != bz > z && x < (bx - ax) * (z - az) / (bz - az) + ax) {
                        in = !in;
                    }
                    d = Math.min(d, (ax - x) * (ax - x) + (az - z) * (az - z));
                }
                if (in && d > room) {
                    room = d;
                    mx = x;
                    mz = z;
                }
            }
        }
        double half = Math.max(9, Math.min(LAKE, Math.sqrt(room) * .8)), low = 1e9;
        for (int a = 0; a < 24; a++) {
            for (double r = 6; r <= half * 1.25 + 4; r += 6) {
                low = Math.min(low, over(mx + Math.cos(a * .2618) * r, mz + Math.sin(a * .2618) * r));
            }
        }
        return low <= 4 ? null
                : new River(new double[] {mx}, new double[] {mz}, new double[] {low}, new int[] {(int) Math.floor(low) - 1}, new double[] {half}, new double[1], true);
    }

    /** How far a lake reaches from its middle on one side: bays and points, never a plain round. */
    private static double shore(River lake, double dx, double dz) {
        double d = Math.hypot(dx, dz);
        d = d == 0 ? 1 : d;
        return lake.half[0] * (.72 + .62 * Highland.noise(dx / d * 1.5 + lake.x[0] * .37 + 9, dz / d * 1.5 + lake.z[0] * .37 + 9, 63));
    }

    // ---------------------------------------------------------------- the rivers near a square of the land

    /** The rivers whose line crosses one tile of the land. */
    private List<River> tile(int a, int b) {
        long key = (long) a << 32 | b & 0xFFFFFFFFL;
        List<River> out = tiles.get(key);
        if (out != null) {
            return out;
        }
        Steppes steppes = land.steppes();
        List<Steppes.Steppe> reach = steppes == null ? List.of() : steppes.within(a * TILE + TILE / 2, b * TILE + TILE / 2, OWN_REACH + TILE / 2);
        if (steppes == null ? !land.any(a * TILE, b * TILE, TILE) : reach.isEmpty()) {
            tiles.put(key, List.of());
            return List.of();
        }
        synchronized (this) {
            out = tiles.get(key);
            if (out != null) {
                return out;
            }
            Set<River> all = Collections.newSetFromMap(new java.util.IdentityHashMap<>());
            for (Steppes.Steppe s : reach) {
                River river = own(s);
                for (int k = 0; k < river.x.length; k++) {
                    if (Math.floorDiv((int) Math.floor(river.x[k]), TILE) == a && Math.floorDiv((int) Math.floor(river.z[k]), TILE) == b) {
                        all.add(river);
                        break;
                    }
                }
            }
            int n = TILE / GRID;
            for (int i = a * n; i < a * n + n; i++) {
                for (int j = b * n; j < b * n + n; j++) {
                    for (int way = 0; way < 2; way++) {
                        long e = crossing(i, j, way);
                        if (!crosses(i, j, way) || !runs(spot(e))) {
                            continue;
                        }
                        if (!known.containsKey(e)) {
                            trace(e);
                        }
                        River river = known.get(e);
                        if (river != null) {
                            all.add(river);
                        }
                    }
                }
            }
            rivers.clear(); // (a river is kept; what it was read from would only pile up as a player travels)
            heights.clear();
            tiles.put(key, out = List.copyOf(all));
            return out;
        }
    }

    /** Every river and lake that may touch a box, in one order for all. */
    List<River> near(int x0, int z0, int x1, int z1) {
        Set<River> all = new TreeSet<>(Comparator.comparingLong((River r) -> r.key));
        for (int a = Math.floorDiv(x0, TILE) - 1; a <= Math.floorDiv(x1, TILE) + 1; a++) {
            for (int b = Math.floorDiv(z0, TILE) - 1; b <= Math.floorDiv(z1, TILE) + 1; b++) {
                all.addAll(tile(a, b));
            }
        }
        return List.copyOf(all);
    }

    // ---------------------------------------------------------------- the land with its rivers in it

    /** One square of the land with its rivers cut into it, the same whatever square a column is worked out in; null: no river within reach of it. */
    @Nullable Square square(int x0, int z0, int side) {
        List<River> rivers = near(x0, z0, x0 + side - 1, z0 + side - 1);
        if (rivers.isEmpty()) {
            return null;
        }
        int n = side + 2 * SEE, bx = x0 - SEE, bz = z0 - SEE;
        double[] far = new double[n * n];
        Arrays.fill(far, 1e9);
        River[] who = new River[n * n];
        int[] point = new int[n * n];
        boolean any = false;
        for (River r : rivers) {
            for (int k = 0; k < r.x.length; k++) {
                double px = r.x[k], pz = r.z[k], reach = r.lake ? r.half[k] + 60 : REACH;
                if (px + reach <= bx || px - reach >= bx + n || pz + reach <= bz || pz - reach >= bz + n) {
                    continue;
                }
                for (int x = Math.max(0, (int) Math.ceil(px - reach - bx)); x < Math.min(n, px + reach - bx); x++) {
                    for (int z = Math.max(0, (int) Math.ceil(pz - reach - bz)); z < Math.min(n, pz + reach - bz); z++) {
                        double dx = x + bx - px, dz = z + bz - pz, q = dx * dx + dz * dz;
                        if (r.lake) {
                            q = Math.max(0, Math.hypot(dx, dz) - shore(r, dx, dz) + 6);
                            q *= q;
                        }
                        int i = x * n + z;
                        if (q < far[i]) {
                            far[i] = q;
                            who[i] = r;
                            point[i] = k;
                            any = true;
                        }
                    }
                }
            }
        }
        if (!any) {
            return null;
        }
        short[] ground = new short[n * n], water = new short[n * n], level = new short[n * n], was = new short[n * n];
        float[] away = new float[n * n], pool = new float[n * n];
        byte[] kind = new byte[n * n];
        Arrays.fill(away, 999);
        for (int i = 0; i < n * n; i++) {
            column(i / n + bx, i % n + bz, i, who[i], point[i], far[i], ground, water, level, away, kind, pool, was);
        }
        ribs(n, bx, bz, who, point, ground, water, away, kind);
        for (int x = 3; x < n - 3; x++) {
            for (int z = 3; z < n - 3; z++) {
                int i = x * n + z;
                for (int way : new int[] {n, -n, 1, -1}) {
                    // a fall's lip is rock, the water one deep over it: still water at a lip any deeper would creep over the pool below
                    if (water[i + way] != 0 && water[i + way] < water[i]) {
                        ground[i] = (short) (water[i] - 1);
                    }
                }
            }
        }
        for (int x = 3; x < n - 3; x++) { // no water without a bank
            for (int z = 3; z < n - 3; z++) {
                int i = x * n + z, hi = Math.max(Math.max(water[i + n], water[i - n]), Math.max(water[i + 1], water[i - 1]));
                if (water[i] == 0 && hi > SEA) {
                    ground[i] = (short) Math.max(ground[i], hi);
                    kind[i] = kind[i] == LAND ? BANK : kind[i]; // (plain land keeps the world's own height, which may be a block lower)
                }
            }
        }
        Square out = new Square(x0, z0, side, new short[side * side], new short[side * side], new short[side * side], new float[side * side], new byte[side * side], new float[side * side],
                new short[side * side]);
        for (int x = 0; x < side; x++) {
            int from = (x + SEE) * n + SEE;
            System.arraycopy(ground, from, out.ground, x * side, side);
            System.arraycopy(water, from, out.water, x * side, side);
            System.arraycopy(level, from, out.level, x * side, side);
            System.arraycopy(away, from, out.away, x * side, side);
            System.arraycopy(kind, from, out.kind, x * side, side);
            System.arraycopy(pool, from, out.pool, x * side, side);
            System.arraycopy(was, from, out.was, x * side, side);
        }
        return out;
    }

    /** How far a river's or lake's water reaches from its point {@code k}, toward a column. */
    private static double half(River r, int k, int x, int z) {
        return (r.lake ? shore(r, x - r.x[0], z - r.z[0]) : r.half[k]) + (Highland.noise(x * .23, z * .23, 62) - .5) * 1.2;
    }

    /** {@link Square#away} of one column by itself, the land not worked out: how far its nearest water's edge is (999: no river within {@link #REACH}). */
    double away(int x, int z) {
        double far = 1e9;
        River who = null;
        int point = 0;
        for (River r : near(x, z, x, z)) {
            for (int k = 0; k < r.x.length; k++) {
                double dx = x - r.x[k], dz = z - r.z[k], reach = r.lake ? r.half[k] + 60 : REACH;
                if (dx < -reach || dx >= reach || dz < -reach || dz >= reach) {
                    continue;
                }
                double q = dx * dx + dz * dz;
                if (r.lake) {
                    q = Math.max(0, Math.hypot(dx, dz) - shore(r, dx, dz) + 6);
                    q *= q;
                }
                if (q < far) {
                    far = q;
                    who = r;
                    point = k;
                }
            }
        }
        return who == null ? 999 : (float) ((who.lake ? Math.hypot(x - who.x[0], z - who.z[0]) : Math.sqrt(far)) - half(who, point, x, z));
    }

    /** Whether the land stands this high over the plain, read at the nearest of its points. */
    boolean raised(int x, int z, double up) {
        return land.over(Math.floorDiv(x, GRID) * GRID, Math.floorDiv(z, GRID) * GRID) >= up;
    }

    /** The top block of the land's own ground, no river cut into it. */
    public int top(int x, int z) {
        return (int) Math.round(land.high(x, z) + land.roll(x, z));
    }

    /** No river near this chunk. */
    private static final Object NONE = new Object();
    /** Chunks kept before all are let go (about 4 KB each with a river in it). */
    private static final int CHUNKS = 4096;
    private final Map<Long, Object> chunks = new ConcurrentHashMap<>();

    /** The square of one chunk and a block round it, kept; null: no river within reach. */
    public @Nullable Square chunk(int cx, int cz) {
        long key = (long) cx << 32 | cz & 0xFFFFFFFFL;
        Object kept = chunks.get(key);
        if (kept == null) {
            Square worked = square(cx * 16 - 1, cz * 16 - 1, 18);
            kept = worked == null ? NONE : worked;
            if (chunks.size() > CHUNKS) {
                chunks.clear();
            }
            chunks.put(key, kept);
        }
        return kept == NONE ? null : (Square) kept;
    }

    private void column(int x, int z, int i, @Nullable River r, int k, double far, short[] ground, short[] water, short[] level, float[] away, byte[] kind,
            float[] pool, short[] was) {
        double high = land.high(x, z), roll = land.roll(x, z);
        was[i] = ground[i] = (short) Math.round(high + roll);
        if (r == null) {
            return;
        }
        int n = r.x.length;
        double a = r.lake ? Math.hypot(x - r.x[0], z - r.z[0]) : Math.sqrt(far);
        double half = half(r, k, x, z), e = a - half;
        int up = r.land[Math.min(n - 1, k + 8)] < r.land[Math.max(0, k - 8)] ? -1 : 1;
        away[i] = (float) e;
        pool[i] = (float) r.pool[k];
        level[i] = (short) (69 + r.level[k]);
        if (e < 0) {
            double bow = 1.6 * (1 - Math.min(1, (a / half) * (a / half))) + (Highland.noise(x * .5, z * .5, 71) - .5) * 1.4, rock = Highland.noise(x * .21, z * .21, 83);
            int w = 69 + r.level[(int) Math.max(0, Math.min(n - 1, Math.round(k - up * bow)))];
            if (r.pool[k] < .05 && !r.lake && rock > .83 && a > half * .25) {
                ground[i] = (short) (w + (rock > .9 ? 1 : 0));
                kind[i] = ROCK;
                return;
            }
            water[i] = (short) w;
            ground[i] = (short) (w - Math.max(1, Math.round((2 + r.pool[k] * 3 + (r.lake ? 3 * Highland.smooth(4, 20, -e) : 0)) * Math.min(1, -e / 2.2 + .35))));
            kind[i] = WATER;
            return;
        }
        // the gorge: a ledge to walk by the water, then walls in benches, steeper the deeper it is
        int w = 69 + r.level[k];
        double top = high + roll * Highland.smooth(6, 34, e), depth = top - (w + 1), y;
        if (depth > 1.2) {
            double apron = 1.6 + 2.2 * Highland.noise(x * .08, z * .08, 91), bench = 4 + 2 * Highland.noise(x * .02, z * .02, 97);
            double wide = 2.4 + 2.6 * Highland.noise(x * .045, z * .045, 99) + (3 - Math.min(3, depth / 4)), s = Math.max(0, e - apron) / wide;
            double stair = Math.floor(s) + Math.min(1, (s - Math.floor(s)) * 4);
            y = w + 1 + Math.min(depth, stair * bench * (depth > 5 ? 1 : .5));
        } else {
            y = w + 1 + (top - w - 1) * Highland.smooth(1.5, 16, e);
        }
        if (e < 1.35) {
            y = Math.min(y, w); // the water's edge is level with it, so anyone can wade out and drink
        }
        if (w <= SEA) {
            ground[i] = (short) Math.min(Math.round(y), Math.round(high + roll)); // (by the savanna's own river its own banks stay as they are)
            return;
        }
        ground[i] = (short) Math.round(y);
        kind[i] = e < 5 || depth > 1.2 && y < top - .6 ? BANK : LAND;
    }

    /** Where two arms of a river lie side by side at different heights, rock stands between them. */
    private static void ribs(int n, int bx, int bz, River[] who, int[] point, short[] ground, short[] water, float[] away, byte[] kind) {
        short[] rib = new short[n * n];
        for (int x = 2; x < n - 2; x++) {
            for (int z = 2; z < n - 2; z++) {
                int i = x * n + z, hi = 0;
                for (int d = 0; water[i] != 0 && d < 25; d++) {
                    int k = i + (d / 5 - 2) * n + d % 5 - 2;
                    if (water[k] != 0 && water[k] != water[i] && (who[k] != who[i] || Math.abs(point[k] - point[i]) > 24)) {
                        hi = Math.max(hi, Math.max(water[k], water[i]));
                    }
                }
                if (hi > 0) {
                    rib[i] = (short) (hi + 1 + (Highland.hash(x + bx, z + bz, 92) > .6 ? 1 : 0));
                }
            }
        }
        for (int i = 0; i < rib.length; i++) {
            if (rib[i] != 0) {
                ground[i] = rib[i];
                water[i] = 0;
                kind[i] = BANK;
                away[i] = 1;
            }
        }
    }
}
