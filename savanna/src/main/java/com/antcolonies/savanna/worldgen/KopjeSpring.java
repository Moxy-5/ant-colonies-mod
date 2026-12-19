package com.antcolonies.savanna.worldgen;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.Predicate;

import it.unimi.dsi.fastutil.ints.IntArrayList;
import it.unimi.dsi.fastutil.longs.Long2ObjectLinkedOpenHashMap;

import org.jetbrains.annotations.Nullable;

/**
 * A river born at a kopje (the user's yes, 2026-12-17; {@code docs/plans/highland.md}, step 3): a spring pool at the rock's foot and a
 * stream one block deep from it, always down, to the highest reach of a river of the highland close by. Worked out whole with its
 * kopje, before any chunk is made, so every chunk lays its own part of the same one ({@link KopjeSpringPiece}).
 *
 * <p>The rule is the page's ({@code tools/drylands/highland/highland.js}: {@code streams}, {@code stream}). Each high reach of a river
 * has one spring at most, at the kopje nearest it that stands.
 */
public final class KopjeSpring {
    /** How far off a kopje's rock the river may run. */
    static final int NEAR = 12, FAR = 130;
    /** A river's high reach: over this much (as {@link HighlandRivers.River#level}). */
    private static final int HIGH = 4;
    /** Half the stream's width, and how much wider its spring is. */
    private static final double HALF = 1.2, SPRING = 2.6;
    /** What a column of one is: the stream, its bank, or the river's water where the stream falls into it. */
    public static final int STREAM = 1, BANK = 2, INTO = 3;
    /** The numbers kept of each column: x, z, its top ground, its water (0: none), the top of the water falling in it (0: none), what it is. */
    public static final int EACH = 6;

    /** The farthest any rock keeps a stream off its middle. */
    public static final double ROCK = 48;

    /** A rock a stream keeps off, and how far from its middle (asked only when the stream comes within {@link #ROCK}: a kopje's whole shape is worked out for it). */
    record Rock(double x, double z, java.util.function.DoubleSupplier off) {
        boolean within(double px, double pz, double more) {
            double far = Math.hypot(x - px, z - pz);
            return far < ROCK + more && far < off.getAsDouble() + more;
        }
    }

    /** One spring: where it rises and its columns, {@link #EACH} numbers a column. */
    public record Spring(int x, int z, int[] columns) {
        public int count() {
            return columns.length / EACH;
        }
    }

    /** A column as it is being worked out. */
    private static final class Column {
        int ground, water;
        boolean own, river, bank;
    }

    private final HighlandRivers rivers;
    private final Long2ObjectLinkedOpenHashMap<Column> columns = new Long2ObjectLinkedOpenHashMap<>();

    private KopjeSpring(HighlandRivers rivers) {
        this.rivers = rivers;
    }

    private Column column(int x, int z) {
        return columns.computeIfAbsent((long) x << 32 | z & 0xFFFFFFFFL, key -> {
            Column c = new Column();
            HighlandRivers.Square square = rivers.chunk(x >> 4, z >> 4);
            if (square == null) {
                c.ground = rivers.top(x, z);
            } else {
                int i = square.at(x, z);
                c.ground = square.ground()[i];
                c.water = square.water()[i];
                c.river = c.water != 0;
            }
            return c;
        });
    }

    /**
     * The spring of the kopje at (kx, kz), or null.
     *
     * @param reach how far its rock reaches
     * @param nearer whether another kopje that stands lies nearer a spot of the river than this one (so many blocks off) and has it
     * @param rocks what the stream keeps off: the other kopjes, the caverns' openings
     * @param fits whether the land may be changed there (a piece of land reaches only so far from its start)
     */
    static @Nullable Spring of(HighlandRivers rivers, double kx, double kz, double reach, int number, Nearer nearer, List<Rock> rocks, Predicate<int[]> fits) {
        for (Way way : ways(rivers, kx, kz, reach)) {
            double f = (reach + 5) / way.far, x = kx + (way.x - kx) * f, z = kz + (way.z - kz) * f;
            if (rocks.stream().anyMatch(o -> o.within(x, z, 3)) || nearer.than(way.river.x, way.river.z, way.from, way.to, way.far)) {
                continue;
            }
            KopjeSpring spring = new KopjeSpring(rivers);
            if (spring.stream(x, z, way.x, way.z, number, 999, SPRING, rocks, fits)) {
                return spring.done((int) Math.round(x), (int) Math.round(z));
            }
        }
        return null;
    }

    /** The stream that bursts out of a cliff from a big cave ({@link HighlandCaves}): from the cliff's foot at (x, z), no higher than {@code top}, to the river; null: the land stands in its way. */
    static @Nullable Spring burst(HighlandRivers rivers, int x, int z, double toX, double toZ, int seed, int top, Predicate<int[]> fits) {
        KopjeSpring spring = new KopjeSpring(rivers);
        return spring.stream(x, z, toX, toZ, seed, top, .5, List.of(), fits) ? spring.done(x, z) : null;
    }

    /** A high reach of a river near a kopje, and the spot of it nearest the kopje. */
    private record Way(double far, double x, double z, HighlandRivers.River river, int from, int to) {
    }

    /** Whether any river near a kopje could be born there. */
    static boolean maybe(HighlandRivers rivers, double kx, double kz, double reach) {
        return !ways(rivers, kx, kz, reach).isEmpty();
    }

    /** The high reaches near a kopje, the nearest first. */
    private static List<Way> ways(HighlandRivers rivers, double kx, double kz, double reach) {
        List<Way> ways = new ArrayList<>();
        int window = (int) Math.ceil(FAR + reach);
        for (HighlandRivers.River r : rivers.near((int) kx - window, (int) kz - window, (int) kx + window, (int) kz + window)) {
            int n = r.x.length;
            for (int i = 0, j; !r.lake && i < n; i = j) {
                for (j = i; j < n && r.level[j] == r.level[i]; j++) {
                }
                if (r.level[i] <= HIGH || i > 0 && r.level[i - 1] > r.level[i] || j < n && r.level[j] > r.level[i]) {
                    continue; // not its highest reach round here
                }
                Way best = null;
                for (int q = i; q < j; q += 4) {
                    double far = Math.hypot(kx - r.x[q], kz - r.z[q]);
                    if (far - reach > NEAR && far - reach < FAR && (best == null || far < best.far)) {
                        best = new Way(far, r.x[q], r.z[q], r, i, j);
                    }
                }
                if (best != null) {
                    ways.add(best);
                }
            }
        }
        ways.sort(Comparator.comparingDouble(Way::far));
        return ways;
    }

    /** Asked of the other kopjes: whether one that stands has a river's reach (its points from..to) nearer than {@code far}. */
    interface Nearer {
        boolean than(double[] xs, double[] zs, int from, int to, double far);
    }

    /** A stream one deep from (x, z) to wherever it first meets water, always down; false if the land stands in its way. */
    private boolean stream(double x, double z, double toX, double toZ, int seed, int top, double wider, List<Rock> rocks, Predicate<int[]> fits) {
        int n = (int) Math.ceil(Math.hypot(toX - x, toZ - z)), y = top;
        double nx = -(toZ - z) / n, nz = (toX - x) / n;
        List<double[]> way = new ArrayList<>();
        boolean met = false;
        for (int k = 0; k <= n + 11 && !met; k++) {
            double t = k / (double) n, bend = (Highland.noise(k * .06, seed, 301) - .5) * 14 * Math.min(1, Math.min(t * 4, Math.max(0, 1 - t) * 4));
            double px = x + (toX - x) * t + nx * bend, pz = z + (toZ - z) * t + nz * bend, half = k < 5 ? HALF + wider * (1 - k / 6.0) : HALF;
            int bx = (int) Math.round(px), bz = (int) Math.round(pz);
            if (!fits.test(new int[] {bx, bz}) || rocks.stream().anyMatch(o -> o.within(px, pz, 0))) {
                return false;
            }
            if (column(bx, bz).water != 0) {
                met = true;
                break;
            }
            for (int a = -2; a <= 2; a++) {
                for (int b = -2; b <= 2; b++) {
                    if (Math.hypot(a, b) <= half + .6) {
                        y = Math.min(y, column(bx + a, bz + b).ground);
                    }
                }
            }
            if (column(bx, bz).ground - y > 3) {
                return false;
            }
            way.add(new double[] {px, pz, y, half});
        }
        if (!met || way.size() < 3) {
            return false;
        }
        for (double[] p : way) {
            int level = (int) p[2];
            for (int a = -5; a <= 5; a++) {
                for (int b = -5; b <= 5; b++) {
                    int cx = (int) Math.round(p[0]) + a, cz = (int) Math.round(p[1]) + b;
                    double far = Math.hypot(cx - p[0], cz - p[1]);
                    if (far > p[3] + 1.3) {
                        continue;
                    }
                    Column c = column(cx, cz);
                    if (c.river || c.water == 0 && c.ground - level > 4) {
                        continue;
                    }
                    if (far <= p[3]) {
                        c.water = c.own ? Math.min(c.water, level) : level;
                        c.own = true;
                        c.ground = c.water - 1;
                    } else if (c.water == 0) {
                        c.ground = Math.max(c.ground, level);
                        c.bank = true;
                    }
                }
            }
        }
        return true;
    }

    private static final int[][] WAYS = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};

    /** The stream's own water beside a column, the highest (0: none). */
    private int beside(int x, int z) {
        int high = 0;
        for (int[] way : WAYS) {
            Column c = columns.get((long) (x + way[0]) << 32 | z + way[1] & 0xFFFFFFFFL);
            high = c != null && c.own ? Math.max(high, c.water) : high;
        }
        return high;
    }

    private Spring done(int x, int z) {
        for (long key : columns.keySet().toLongArray()) { // what lies beside the water is in the list too
            if (columns.get(key).own) {
                for (int[] way : WAYS) {
                    column((int) (key >> 32) + way[0], (int) key + way[1]);
                }
            }
        }
        IntArrayList out = new IntArrayList();
        for (var e : columns.long2ObjectEntrySet()) {
            int cx = (int) (e.getLongKey() >> 32), cz = (int) e.getLongKey(), high = beside(cx, cz);
            Column c = e.getValue();
            if (c.water != 0 && (c.own || high > c.water)) {
                add(out, cx, cz, c.ground, c.water, high > c.water ? high : 0, c.own ? STREAM : INTO);
            } else if (c.water == 0 && (c.bank || high > 0)) {
                add(out, cx, cz, Math.max(c.ground, high), 0, 0, BANK); // no water without a bank
            }
        }
        return new Spring(x, z, out.toIntArray());
    }

    private static void add(IntArrayList out, int... numbers) {
        for (int n : numbers) {
            out.add(n);
        }
    }
}
