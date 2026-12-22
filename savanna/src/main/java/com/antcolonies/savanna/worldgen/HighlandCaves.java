package com.antcolonies.savanna.worldgen;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.DoublePredicate;

import it.unimi.dsi.fastutil.ints.Int2ObjectLinkedOpenHashMap;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import it.unimi.dsi.fastutil.ints.IntLinkedOpenHashSet;
import it.unimi.dsi.fastutil.ints.IntOpenHashSet;

import org.jetbrains.annotations.Nullable;

/**
 * The highland's caves (the user, 2026-12-17: "a few big caves with small hollows in between"; {@code docs/plans/highland.md}, step 4):
 * small hollows in the gorges' walls, hollows behind great falls, and here and there a big cave: a door in the gorge, a way down to a
 * hall with a lake under a skylight, two side rooms, a way out on top and, where a cliff has room for it, a stream that bursts out of it.
 *
 * <p>Each is found from the river beside it alone and worked out whole before any chunk is made, so every chunk lays its own part of the
 * same one ({@link HighlandCaveStructure}). The rule is the page's ({@code tools/drylands/highland/caves.js}; change it there first, then
 * {@code node tools/drylands/highland/golden.js}; {@code HighlandCavesTest} holds this to it). Heights in here are the page's: a block at
 * {@code y} is the world's block at {@code y + 1}.
 */
public final class HighlandCaves {
    /** What a cut block is: air, still water, falling water; and (in {@link Cave#runs}) the rock round it, air open to the sky, water falling outside over a cliff's lip. */
    public static final int AIR = 1, WATER = 2, FALL = 3, SKIN = 4, OPEN = 5, SPILL = 6, RIM = 7;
    /** The numbers of one run of blocks: x, z, its lowest and highest block in the world, what it is. */
    public static final int EACH = 5;

    private static final int LOW = 20, TALL = 112, SLOT = 48, CELL = 640, EDGE = 110, TRIES = 24, WIDEST = 104, HALL = 15, HIGH = 14, ROOF = 8, PASSAGE_ROOF = 4;
    private static final double FALL_HOLLOW = .34;
    private static final int[][] WAYS = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
    /** Squares of 640 blocks, and hollows, kept before all are let go. */
    private static final int CELLS = 64, HOLLOWS = 4096;

    /** Whether a spot of the land is taken by something else (a kopje, a cavern, a pan). */
    interface Taken {
        boolean at(int x, int z);
    }

    /** What is taken round a spot, looked up once for each cave. */
    interface Around {
        Taken of(int x, int z);
    }

    public enum Kind {
        BIG, BEHIND, HOLLOW
    }

    /** A spot the caves' light, plants and tests ask for. */
    public record Spot(double x, double y, double z) {
    }

    /**
     * One cave, whole. {@code x, z}: the middle of a big one's hall, else its door; {@code floor}: the floor there; {@code out}: the stream it
     * ends in outside, if any; {@code keep}: the spots no hollow may open by; {@code runs}: its blocks as runs in the world ({@link #EACH}
     * numbers each), the rock round them last.
     */
    public record Cave(Kind kind, int x, int z, int floor, Door door, @Nullable Spot sky, @Nullable Spot exit, List<Spot> rooms, KopjeSpring.@Nullable Spring out, List<Spot> keep, int[] runs, @Nullable Spot fig) {
        /** Whether any of it lies within so many blocks of a spot (a square), less than so deep under a height. */
        boolean under(int px, int pz, int within, int above) {
            for (int i = 0; i < runs.length; i += EACH) {
                if (Math.abs(runs[i] - px) <= within && Math.abs(runs[i + 1] - pz) <= within && runs[i + 4] != SKIN && runs[i + 4] != RIM && runs[i + 3] > above) {
                    return true;
                }
            }
            return false;
        }
    }

    /** Where a gorge's wall stands up by the water: the way in (nx, nz), the water's level, how deep the rock is behind it. */
    public record Door(int x, int z, double nx, double nz, int level, int deep, HighlandRivers.River river, int k, int side) {
    }

    private final HighlandRivers rivers;
    private final HighlandRivers.Land land;
    private final Map<Long, Optional<Cave>> cells = new ConcurrentHashMap<>();

    /** Where a hollow may be: its river, its side (0: behind a fall) and its number along it. */
    private record Slot(long river, int side, int number) {
    }

    private final Map<Slot, Optional<Cave>> hollows = new ConcurrentHashMap<>();

    HighlandCaves(HighlandRivers rivers, HighlandRivers.Land land) {
        this.rivers = rivers;
        this.land = land;
    }

    private static double noise(double x, double z, int salt) {
        return Highland.noise(x, z, salt);
    }

    private static double hash(int x, int z, int salt) {
        return Highland.hash(x, z, salt);
    }

    private static int round(double v) {
        return (int) Math.round(v);
    }

    private static int floor(double v) {
        return (int) Math.floor(v);
    }

    /** An angle between minus and plus half a turn. */
    private static double turn(double a) {
        return Math.atan2(Math.sin(a), Math.cos(a));
    }

    // ---------------------------------------------------------------- the land round a cave, and what is cut out of it

    /** The land with its rivers round one cave, read a chunk at a time, and the blocks cut out of it. */
    final class Cut {
        private final int x0, z0, side;
        private final short[] ground, water;
        private final float[] away;
        private final boolean[] read;
        private final Taken taken;
        private final Int2ObjectLinkedOpenHashMap<byte[]> cells = new Int2ObjectLinkedOpenHashMap<>();
        /** Water falling outside, over the lip of a cliff: x, z, from, to (the page's heights, {@code to} left out). */
        private final IntArrayList outside = new IntArrayList();
        /** The rock set on the land round a sinkhole, as runs. */
        private final IntArrayList rims = new IntArrayList();

        Cut(int x, int z, int reach, Taken taken) {
            x0 = Math.floorDiv(x - reach, 16) * 16;
            z0 = Math.floorDiv(z - reach, 16) * 16;
            side = Math.floorDiv(2 * reach + 47, 16) * 16;
            ground = new short[side * side];
            water = new short[side * side];
            away = new float[side * side];
            read = new boolean[side / 16 * (side / 16)];
            this.taken = taken;
        }

        /** A column's place in the arrays, its chunk read; -1 past them. */
        private int at(int x, int z) {
            int a = x - x0, b = z - z0;
            if (a < 0 || b < 0 || a >= side || b >= side) {
                return -1;
            }
            int chunk = a / 16 * (side / 16) + b / 16;
            if (!read[chunk]) {
                read[chunk] = true;
                int cx = a / 16 * 16, cz = b / 16 * 16;
                HighlandRivers.Square square = rivers.chunk(x0 + cx >> 4, z0 + cz >> 4);
                for (int i = cx; i < cx + 16; i++) {
                    for (int j = cz; j < cz + 16; j++) {
                        int to = i * side + j;
                        if (square == null) {
                            ground[to] = (short) rivers.top(x0 + i, z0 + j);
                            away[to] = 999;
                        } else {
                            int from = square.at(x0 + i, z0 + j);
                            ground[to] = square.ground()[from];
                            water[to] = square.water()[from];
                            away[to] = square.away()[from];
                        }
                    }
                }
            }
            return a * side + b;
        }

        int ground(double x, double z) {
            int i = at(floor(x), floor(z));
            return i < 0 ? 0 : ground[i];
        }

        int water(double x, double z) {
            int i = at(floor(x), floor(z));
            return i < 0 ? 0 : water[i];
        }

        float away(double x, double z) {
            int i = at(floor(x), floor(z));
            return i < 0 ? 0 : away[i];
        }

        boolean taken(double x, double z) {
            return taken.at(floor(x), floor(z));
        }

        int get(int x, int y, int z) {
            if (y < LOW || y >= LOW + TALL) {
                return 0;
            }
            byte[] column = cells.get((x - x0) * side + z - z0);
            return column == null ? 0 : column[y - LOW];
        }

        private void put(int x, int y, int z, int what) {
            if (at(x, z) >= 0 && y >= LOW && y < LOW + TALL) {
                cells.computeIfAbsent((x - x0) * side + z - z0, k -> new byte[TALL])[y - LOW] = (byte) what;
            }
        }

        /** Cuts one block away if so much ground stays over it and no water could run in. */
        boolean carve(int x, int y, int z, int roof) {
            int i = at(x, z);
            if (i < 0 || y < LOW + 1 || y >= ground[i]) {
                return false;
            }
            if (y + Math.max(roof, water[i] != 0 ? 2 : 0) >= ground[i] && (roof > 0 || water[i] != 0) || roof <= 0 && taken(x, z)) {
                return false;
            }
            for (int a = -2; a <= 2; a++) {
                for (int b = -2; b <= 2; b++) {
                    int k = at(x + a, z + b);
                    if (k >= 0 && water[k] > y && ground[k] <= y + 1) {
                        return false;
                    }
                }
            }
            if (get(x, y, z) < 2) {
                put(x, y, z, AIR);
            }
            return true;
        }

        /** A winding passage through points, each {x, floor, z, half width, height, roof}: an arch over a level floor. */
        void passage(List<double[]> list, int seed) {
            for (double[] p : list) {
                double r = p[3];
                int from = -(int) Math.ceil(r + 1);
                for (int a = from; a <= r + 1; a++) {
                    for (int b = from; b <= r + 1; b++) {
                        int x = round(p[0]) + a, z = round(p[2]) + b;
                        double q = Math.hypot(x - p[0], z - p[2]) / (r * (.82 + .36 * noise(x * .3, z * .3, seed)));
                        if (q > 1) {
                            continue;
                        }
                        int up = Math.max(2, round(p[4] * Math.sqrt(1 - q * q * .7))), f = round(p[1]);
                        for (int k = 0; k < up; k++) {
                            carve(x, f + k, z, (int) p[5]);
                        }
                    }
                }
            }
        }

        /** A broken ring of rock round a sinkhole, a block or so high (the page's {@code rim}). */
        void rim(double sx, double sz, int r, int high) {
            for (int a = -r - 3; a <= r + 3; a++) {
                for (int b = -r - 3; b <= r + 3; b++) {
                    int x = round(sx) + a, z = round(sz) + b, i = at(x, z);
                    double d = Math.hypot(a, b) + (noise(x * .31, z * .31, 307) - .5) * 1.6;
                    if (i >= 0 && d > r + .2 && d < r + 2.4 && hash(x, z, 401) > .3 && !cells.containsKey(i)) {
                        for (int n : new int[] {x, z, ground[i] + 1, ground[i] + (d < r + 1.3 && hash(x, z, 402) > .5 ? high : 1), RIM}) {
                            rims.add(n);
                        }
                    }
                }
            }
        }

        /** The stream outside is part of the land from now on. */
        private void with(KopjeSpring.Spring stream) {
            int[] c = stream.columns();
            for (int i = 0; i < c.length; i += KopjeSpring.EACH) {
                int at = at(c[i], c[i + 1]);
                if (at >= 0 && c[i + 5] != KopjeSpring.INTO) {
                    ground[at] = (short) c[i + 2];
                    water[at] = (short) c[i + 3];
                }
            }
        }

        /** Every block cut, the water outside and then the rock to make sure of, in runs up the columns, in the world's heights. */
        int[] runs() {
            IntArrayList out = new IntArrayList();
            Int2ObjectLinkedOpenHashMap<byte[]> skin = new Int2ObjectLinkedOpenHashMap<>();
            for (var e : cells.int2ObjectEntrySet()) {
                int x = x0 + e.getIntKey() / side, z = z0 + e.getIntKey() % side;
                byte[] column = e.getValue();
                add(out, x, z, column, 0, ground[e.getIntKey()]);
                for (int y = LOW + 1; y < LOW + TALL - 1; y++) {
                    if (column[y - LOW] == 0) {
                        continue;
                    }
                    rock(skin, x, y - 1, z);
                    rock(skin, x, y + 1, z);
                    for (int[] way : WAYS) {
                        rock(skin, x + way[0], y, z + way[1]);
                    }
                }
            }
            for (int i = 0; i < outside.size(); i += 4) {
                int x = outside.getInt(i), z = outside.getInt(i + 1), from = outside.getInt(i + 2), to = outside.getInt(i + 3);
                for (int n : new int[] {x, z, from + 1, to, SPILL}) {
                    out.add(n);
                }
            }
            out.addAll(rims);
            for (var e : skin.int2ObjectEntrySet()) {
                add(out, x0 + e.getIntKey() / side, z0 + e.getIntKey() % side, e.getValue(), SKIN, 0);
            }
            return out.toIntArray();
        }

        private void rock(Int2ObjectLinkedOpenHashMap<byte[]> skin, int x, int y, int z) {
            int i = at(x, z);
            if (i >= 0 && y < ground[i] - 1 && get(x, y, z) == 0) { // (the land's own top stays as it is)
                skin.computeIfAbsent(i, k -> new byte[TALL])[y - LOW] = 1;
            }
        }

        private static void add(IntArrayList out, int x, int z, byte[] column, int as, int ground) {
            for (int y = 0; y < TALL; y++) {
                int from = y;
                while (y + 1 < TALL && column[y + 1] == column[from]) {
                    y++;
                }
                if (column[from] != 0) {
                    for (int n : new int[] {x, z, from + LOW + 1, y + LOW + 1, as != 0 ? as : column[from] == AIR && y + LOW + 1 == ground ? OPEN : column[from]}) {
                        out.add(n);
                    }
                }
            }
        }
    }

    /** A bending way from one spot to another: the points of a {@link Cut#passage}. */
    private static List<double[]> route(double x, double y, double z, double toX, double toY, double toZ, double bend, int seed, double r, double h, int roof) {
        int n = (int) Math.ceil(Math.hypot(toX - x, toZ - z));
        double nx = -(toZ - z) / n, nz = (toX - x) / n;
        List<double[]> out = new ArrayList<>();
        for (int k = 0; k <= n; k++) {
            double t = k / (double) n, b = Math.sin(t * Math.PI) * bend + (noise(k * .12, seed, 401) - .5) * 5 * Math.sin(t * Math.PI);
            out.add(new double[] {x + (toX - x) * t + nx * b, y + (toY - y) * t, z + (toZ - z) * t + nz * b, r * (.85 + .5 * noise(k * .15, seed, 402)),
                    h * (.85 + .4 * noise(k * .13, seed, 403)), roof});
        }
        return out;
    }

    /** The door there could be at a river's point, on one side; null: none. */
    private static @Nullable Door door(Cut c, HighlandRivers.River r, int k, int side) {
        if (r.lake || k < 6 || k >= r.x.length - 6 || r.level[k - 5] != r.level[k + 5]) {
            return null;
        }
        double ax = r.x[k - 4], az = r.z[k - 4], bx = r.x[k + 4], bz = r.z[k + 4], d = Math.hypot(bx - ax, bz - az);
        d = d == 0 ? 1 : d;
        double nx = -(bz - az) / d * side, nz = (bx - ax) / d * side;
        int level = 69 + r.level[k];
        for (double q = r.half[k]; q < r.half[k] + 11; q++) {
            int x = round(r.x[k] + nx * q), z = round(r.z[k] + nz * q);
            if (c.ground(x, z) >= level + 5 && c.water(x, z) == 0) {
                return new Door(x, z, nx, nz, level, c.ground(x + nx * 6, z + nz * 6) - level - 1, r, k, side);
            }
        }
        return null;
    }

    // ---------------------------------------------------------------- the big caves

    /** The big cave of the 640 by 640 blocks a spot lies in, or null. */
    @Nullable Cave big(int x, int z, Around around) {
        int a = Math.floorDiv(x, CELL), b = Math.floorDiv(z, CELL);
        long key = (long) a << 32 | b & 0xFFFFFFFFL;
        Optional<Cave> kept = cells.get(key);
        if (kept == null) {
            synchronized (cells) {
                kept = cells.get(key);
                if (kept == null) {
                    if (cells.size() > CELLS) {
                        cells.clear();
                    }
                    cells.put(key, kept = Optional.ofNullable(find(a, b, around)));
                }
            }
        }
        return kept.orElse(null);
    }

    private double high(int x, int z) {
        return land.high(x, z) + land.roll(x, z);
    }

    private record Try(HighlandRivers.River r, int k, int side, int x, int z, double score) {
    }

    /** The places a big cave might lie beside one river, the best first: in the box, or anywhere along it (null). */
    private List<Try> tries(HighlandRivers.River r, int @Nullable [] box) {
        List<Try> list = new ArrayList<>();
        for (int k = 8; !r.lake && k < r.x.length - 6; k += 8) {
            double px = r.x[k], pz = r.z[k];
            if (box != null && (px < box[0] - 80 || px > box[1] + 80 || pz < box[2] - 80 || pz > box[3] + 80) || r.level[k - 5] != r.level[k + 5] || !land.steppe(px, pz)) {
                continue;
            }
            for (int side = 1; side >= -1; side -= 2) {
                double ax = r.x[k - 4], az = r.z[k - 4], bx = r.x[k + 4], bz = r.z[k + 4], d = Math.hypot(bx - ax, bz - az);
                d = d == 0 ? 1 : d;
                double way = Math.atan2((bx - ax) / d * side, -(bz - az) / d * side), far = r.half[k] + 50 + 8 * hash(k, side, 411);
                int level = 69 + r.level[k];
                for (double turn : new double[] {0, .6, -.6, 1, -1}) {
                    int x = round(px + Math.cos(way + turn) * far), z = round(pz + Math.sin(way + turn) * far);
                    if (box != null && (x < box[0] || x >= box[1] || z < box[2] || z >= box[3])) {
                        continue;
                    }
                    double lo = Math.min(high(x, z), Math.min(Math.min(high(x + 16, z), high(x - 16, z)), Math.min(high(x, z + 16), high(x, z - 16))));
                    if (lo >= level + 8) {
                        list.add(new Try(r, k, side, x, z, Math.min(14, lo - level) + 2 * hash(x, z, 412)));
                    }
                }
            }
        }
        return list;
    }

    /** The cave at one such place, if its door, its roof and its room are there. */
    private @Nullable Cave at(Try t, Around around, int sink) {
        Cut c = new Cut(t.x, t.z, WIDEST + 24, around.of(t.x, t.z));
        Door d = door(c, t.r, t.k, t.side);
        if (d == null || d.deep < 7) {
            return null;
        }
        int lo = 999;
        boolean wet = false;
        for (int p = -20; p <= 20 && !wet; p += 4) {
            for (int q = -20; q <= 20; q += 4) {
                lo = Math.min(lo, c.ground(t.x + p, t.z + q));
                wet |= c.water(t.x + p, t.z + q) != 0 || c.away(t.x + p, t.z + q) < 8 || c.taken(t.x + p, t.z + q);
            }
        }
        return !wet && lo >= d.level + 7 ? new Hall(c, d, t.x, t.z, lo, sink).make() : null;
    }

    private static final Comparator<Try> BEST_FIRST = Comparator.comparingDouble((Try t) -> -t.score).thenComparingInt(t -> t.x).thenComparingInt(t -> t.z);

    private @Nullable Cave find(int a, int b, Around around) {
        List<Try> list = new ArrayList<>();
        int[] box = {a * CELL + EDGE, (a + 1) * CELL - EDGE, b * CELL + EDGE, (b + 1) * CELL - EDGE};
        for (HighlandRivers.River r : rivers.near(box[0] - 80, box[2] - 80, box[1] + 80, box[3] + 80)) {
            list.addAll(tries(r, box));
        }
        list.sort(BEST_FIRST);
        for (Try t : list.subList(0, Math.min(TRIES, list.size()))) {
            Cave cave = at(t, around, 0);
            if (cave != null) {
                return cave;
            }
        }
        return null;
    }

    // ---------------------------------------------------------------- a whole steppe's big caves

    /** A whole steppe has so many big caves at most, so far apart; the skylight of each is a sinkhole so far across at the top, from its middle, for one to find it walking. */
    static final int BEST = 2, APART = 240, SINK = 8;
    /** No big cave's middle lies farther from its steppe's than this. */
    private static final int STEPPE_REACH = 1000;
    private final Map<Steppes.Steppe, List<Cave>> steppes = new ConcurrentHashMap<>();
    /** Each steppe's caverns of Neon's ({@link KopjeCavernStructure}), kept here as this is the running world's. */
    final Map<Steppes.Steppe, List<KopjeCavernStructure.Chosen>> caverns = new ConcurrentHashMap<>();

    /** A whole steppe's big caves (the page's {@code w.best}): the best places beside its one river, apart. */
    public List<Cave> of(Steppes.Steppe s, Around around) {
        List<Cave> kept = steppes.get(s);
        if (kept == null) {
            synchronized (steppes) {
                kept = steppes.get(s);
                if (kept == null) {
                    List<Try> list = tries(rivers.ownRiver(s), null);
                    list.removeIf(t -> Math.abs(t.x - s.x) > STEPPE_REACH || Math.abs(t.z - s.z) > STEPPE_REACH);
                    list.sort(BEST_FIRST);
                    List<Cave> made = new ArrayList<>();
                    for (Try t : list) {
                        if (made.size() >= BEST) {
                            break;
                        }
                        if (made.stream().anyMatch(o -> Math.hypot(o.x - t.x, o.z - t.z) < APART)) {
                            continue;
                        }
                        Cave cave = at(t, around, SINK);
                        if (cave != null) {
                            made.add(cave);
                        }
                    }
                    steppes.put(s, kept = List.copyOf(made));
                }
            }
        }
        return kept;
    }

    /** One big cave as it is being cut. */
    private final class Hall {
        final Cut c;
        final Door d;
        final int cx, cz, seed, top, f;
        final double lx, lz;
        /** 0: a shaft over the lake; more: a sinkhole so far across at the top, from its middle. */
        final int sink;

        Hall(Cut c, Door d, int cx, int cz, int lo, int sink) {
            this.sink = sink;
            this.c = c;
            this.d = d;
            this.cx = cx;
            this.cz = cz;
            seed = cx * 31 + cz;
            top = Math.min(lo - ROOF - 1, d.level + 6);
            f = top - HIGH;
            double way = hash(cx, cz, 421) * 6.283;
            lx = cx + Math.cos(way) * 5;
            lz = cz + Math.sin(way) * 5;
        }

        double span(int x, int z) {
            double a = Math.atan2(z - cz, x - cx);
            return Math.hypot(x - cx, z - cz) / (HALL * (.86 + .34 * noise(Math.cos(a) * 1.6 + 9, Math.sin(a) * 1.6 + 9, seed)));
        }

        double lake(double x, double z) {
            return Math.hypot(x - lx, z - lz) / (8.2 + 3 * (noise(x * .18, z * .18, seed + 1) - .5));
        }

        /** The way out of the hall nearest a heading that is clear of the lake. */
        double gap(double heading, DoublePredicate clear) {
            for (int i = 0; i < 24; i++) {
                double a = heading + (i + 1 >> 1) * ((i & 1) != 0 ? .22 : -.22);
                if (lake(cx + Math.cos(a) * 11.5, cz + Math.sin(a) * 11.5) > 1.3 && clear.test(a)) {
                    return a;
                }
            }
            return heading;
        }

        @Nullable Cave make() {
            if (f < LOW + 8) {
                return null;
            }
            for (int a = -22; a <= 22; a++) {
                for (int b = -22; b <= 22; b++) {
                    int x = cx + a, z = cz + b;
                    double q = span(x, z);
                    if (q >= 1) {
                        continue;
                    }
                    double l = lake(x, z);
                    if (l > 1.25 && q < .82 && noise(x * .22, z * .22, seed + 2) > .86) {
                        continue; // a pillar
                    }
                    int rise = l < 1.15 ? 0 : q > .86 ? (int) (2 * noise(x * .4, z * .4, seed + 3)) : noise(x * .16, z * .16, seed + 4) > .66 ? 1 : 0;
                    int h = round(HIGH * Math.pow(1 - q * q, .42) * (.78 + .34 * noise(x * .11, z * .11, seed + 5)));
                    for (int y = f + rise; y < Math.min(top, f + Math.max(3, h)); y++) {
                        c.carve(x, y, z, ROOF);
                    }
                    for (int y = 1; l < 1 && y <= Math.ceil((1 - l) * 4); y++) {
                        c.put(x, f - y, z, WATER);
                    }
                }
            }
            // the way in: from the gorge's foot down to the hall
            double ia = Math.atan2(d.z - cz, d.x - cx), ea = gap(ia, a -> true);
            List<double[]> way = route(d.x + d.nx * 6, d.level + 1, d.z + d.nz * 6, cx + Math.cos(ea) * 11, f, cz + Math.sin(ea) * 11, 8 * (hash(cx, cz, 422) > .5 ? 1 : -1), seed, 2.6, 5,
                    PASSAGE_ROOF), mouth = new ArrayList<>();
            for (int k = -4; k <= 6; k++) {
                mouth.add(new double[] {d.x + d.nx * k, d.level + 1, d.z + d.nz * k, 2.7, 5, k < 2 ? 0 : 1});
            }
            c.passage(mouth, seed);
            c.passage(way, seed);
            // the light from above: a shaft over the lake; in a whole steppe a wide sinkhole, for one to find it walking
            for (int a = -sink - 2; sink > 0 && a <= sink + 2; a++) {
                for (int e = -sink - 2; e <= sink + 2; e++) {
                    int x = round(lx) + a, z = round(lz) + e, up = c.ground(x, z);
                    double far = Math.hypot(a, e), n = noise(x * .25, z * .25, seed + 6) - .5;
                    for (int y = f + 5; y < up; y++) {
                        if (far < 4.6 + (sink - 4.6) * Highland.smooth(up - 8, up - 1, y + n * 3) + n * 2.2) {
                            c.carve(x, y, z, -1);
                        }
                    }
                }
            }
            for (int a = -5; sink == 0 && a <= 5; a++) {
                for (int e = -5; e <= 5; e++) {
                    int x = round(lx) + a, z = round(lz) + e;
                    if (Math.hypot(a, e) / (3 + 1.6 * (noise(x * .4, z * .4, seed + 6) - .5)) < 1) {
                        for (int y = f + 5, up = c.ground(x, z); y < up; y++) {
                            c.carve(x, y, z, -1);
                        }
                    }
                }
            }
            List<Double> used = new ArrayList<>(List.of(ea));
            Spot exit = up(ia, used);
            List<Spot> rooms = rooms(ia, used), keep = new ArrayList<>(List.of(new Spot(lx, f, lz), new Spot(d.x, d.level, d.z)));
            KopjeSpring.Spring out = stream(ea, keep);
            if (exit != null) {
                keep.add(exit);
            }
            basins();
            Spot fig = null;
            if (sink > 0) { // a broken ring of rock round the sinkhole, and an old fig leaning over it
                c.rim(lx, lz, sink, 2);
                fig = fig();
            }
            return new Cave(Kind.BIG, cx, cz, f + 1, d, new Spot(lx, f, lz), exit, rooms, out, List.copyOf(keep), c.runs(), fig);
        }

        /** Where the sinkhole's fig stands: 12 blocks from its middle on whole ground, the first such place going round; its height is the world's (the block it stands in). */
        private @Nullable Spot fig() {
            for (int q = 0; q < 16; q++) {
                double a = hash(cx, cz, 91) * 6.283 + q * .393;
                int x = round(lx + Math.cos(a) * 12), z = round(lz + Math.sin(a) * 12), g = c.ground(x, z);
                boolean whole = c.water(x, z) == 0 && c.away(x, z) >= 6 && !c.taken(x, z);
                for (int k = 1; whole && k <= 5; k++) {
                    whole = c.get(x, g - k, z) == 0;
                }
                if (whole) {
                    return new Spot(x, g + 1, z);
                }
            }
            return null;
        }

        private boolean clear(List<Double> used, double q, double by) {
            return used.stream().allMatch(u -> Math.abs(turn(q - u)) > by);
        }

        /** The second way out: winding up to the top among the rocks. */
        private @Nullable Spot up(double ia, List<Double> used) {
            for (int i = 0; i < 16; i++) {
                double a = gap(ia + Math.PI + (i + 1 >> 1) * ((i & 1) != 0 ? .35 : -.35), q -> clear(used, q, .7)), x = cx + Math.cos(a) * 11, z = cz + Math.sin(a) * 11, y = f, h = a;
                List<double[]> list = new ArrayList<>();
                for (int k = 0; k < 110; k++) {
                    x += Math.cos(h);
                    z += Math.sin(h);
                    h += (noise(k * .07, seed + i, 431) - .5) * .12;
                    if (k > 4) {
                        y += .46;
                    }
                    int ground = c.ground(x, z);
                    if (Math.hypot(x - cx, z - cz) > WIDEST || c.away(x, z) < 8 || c.taken(x, z)) {
                        break;
                    }
                    list.add(new double[] {x, Math.min(y, ground), z, 2.1, 4, ground - y < 9 ? 0 : PASSAGE_ROOF});
                    if (y >= ground) {
                        used.add(a);
                        c.passage(list, seed + 8);
                        return new Spot(x, ground, z);
                    }
                }
            }
            return null;
        }

        /** The side galleries, each ending in a room of its own: one dry and dark, one with a still pool. */
        private List<Spot> rooms(double ia, List<Double> used) {
            List<Spot> out = new ArrayList<>();
            for (int i = 0; i < 2; i++) {
                double a = gap(ia + (i != 0 ? 1.7 : -1.7), q -> clear(used, q, .75));
                used.add(a);
                double n = 24 + 10 * hash(cx, cz, 441 + i), x = cx + Math.cos(a) * 11, z = cz + Math.sin(a) * 11;
                int rx = round(x + Math.cos(a) * n), rz = round(z + Math.sin(a) * n), ry = f + (i != 0 ? -3 : 3);
                if (c.ground(rx, rz) < ry + 12 || c.away(rx, rz) < 12) {
                    continue;
                }
                c.passage(route(x, f, z, rx, ry, rz, 7 * (i != 0 ? 1 : -1), seed + 20 + i, 1.9, 3.6, PASSAGE_ROOF), seed + 20 + i);
                for (int p = -7; p <= 7; p++) {
                    for (int q = -7; q <= 7; q++) {
                        double s = Math.hypot(p, q) / (5.2 + 2.4 * (noise((rx + p) * .25, (rz + q) * .25, seed + 30 + i) - .5));
                        if (s >= 1) {
                            continue;
                        }
                        int h = 2 + round(4 * Math.sqrt(1 - s * s));
                        for (int y = ry; y < ry + h; y++) {
                            c.carve(rx + p, y, rz + q, PASSAGE_ROOF);
                        }
                        if (i != 0 && s < .6) {
                            c.put(rx + p, ry - 1, rz + q, WATER);
                        }
                    }
                }
                out.add(new Spot(rx, ry, rz));
            }
            return out;
        }

        /** The stream: a spring high in the hall's wall, falling to the lake one way and bursting out of the cliff the other; null: no cliff has room. */
        private KopjeSpring.@Nullable Spring stream(double ea, List<Spot> keep) {
            List<Door> outs = new ArrayList<>();
            HighlandRivers.River r = d.river;
            for (int k = 6; k < r.x.length - 6; k += 3) {
                if (Math.hypot(r.x[k] - cx, r.z[k] - cz) < WIDEST) {
                    for (int side = 1; side >= -1; side -= 2) {
                        Door o = door(c, r, k, side);
                        if (o != null && Math.hypot(o.x - d.x, o.z - d.z) > 16 && Math.hypot(o.x - cx, o.z - cz) < 84 && o.deep >= 6) {
                            outs.add(o);
                        }
                    }
                }
            }
            outs.sort(Comparator.comparingDouble(o -> Math.hypot(o.x - cx, o.z - cz)));
            for (Door o : outs) {
                double a = Math.atan2(o.z - cz, o.x - cx), off = turn(a - ea);
                if (Math.abs(off) < .75) {
                    a = ea + (off < 0 ? -.75 : .75); // clear of the way in
                }
                int sx = round(cx + Math.cos(a) * 11), sz = round(cz + Math.sin(a) * 11), most = Math.min(Math.min(o.level + 8, o.level + o.deep - 2), c.ground(sx, sz) - 6);
                for (int y = most; y >= Math.max(o.level + 3, f + 5); y--) { // as high up the cliff as it can
                    KopjeSpring.Spring out = burst(o, a, sx, sz, y);
                    if (out != null) {
                        keep.add(new Spot(o.x, y, o.z));
                        return out;
                    }
                }
            }
            return null;
        }

        private KopjeSpring.@Nullable Spring burst(Door o, double a, int sx, int sz, int y) {
            int mx = o.x, mz = o.z;
            for (int k = 0; k < 9 && c.ground(mx, mz) < y + 2; k++) {
                mx = round(o.x + o.nx * k);
                mz = round(o.z + o.nz * k);
            }
            if (c.ground(mx, mz) < y + 2) {
                return null;
            }
            List<double[]> line = route(sx, y, sz, mx, y, mz, 4, seed + 40, 1.9, 4, 3);
            for (double[] p : line) {
                if (c.ground(p[0], p[2]) < y + (Math.hypot(p[0] - mx, p[2] - mz) < 9 ? 2 : 5) || c.away(p[0], p[2]) < 1) {
                    return null;
                }
            }
            // outside the cliff the water finds its own way down to the river
            int px = mx, pz = mz;
            for (int k = 1; k < 9; k++) {
                px = round(mx - o.nx * k);
                pz = round(mz - o.nz * k);
                if (c.ground(px, pz) < y) {
                    break;
                }
            }
            if (c.ground(px, pz) >= y || c.water(px, pz) != 0) {
                return null;
            }
            KopjeSpring.Spring run = KopjeSpring.burst(rivers, px, pz, o.river.x[o.k], o.river.z[o.k], seed, y - 2, at -> Math.abs(at[0] - cx) < WIDEST && Math.abs(at[1] - cz) < WIDEST);
            if (run == null) {
                return null;
            }
            c.with(run);
            c.passage(line, seed + 40);
            for (int k = 0; k < 10; k++) {
                int x = round(mx - o.nx * k), z = round(mz - o.nz * k);
                for (int s = -1; s <= 1; s++) {
                    for (int h = y - 1; h < y + 3; h++) {
                        c.carve(round(x - o.nz * s), h, round(z + o.nx * s), 0);
                    }
                }
                if (x == px && z == pz) {
                    break;
                }
            }
            for (int p = -3; p <= 3; p++) {
                for (int q = -3; q <= 3; q++) {
                    for (int h = f; Math.hypot(p, q) < 3.2 && h < y + 3; h++) {
                        c.carve(sx + p - round(Math.cos(a) * 3), h, sz + q - round(Math.sin(a) * 3), 6);
                    }
                }
            }
            List<double[]> wet = new ArrayList<>();
            for (double[] p : line) {
                wet.add(new double[] {p[0], p[2]});
            }
            for (int k = 0; k < 10; k++) {
                double x = mx - o.nx * k, z = mz - o.nz * k;
                if (c.ground(x, z) < y) {
                    break;
                }
                wet.add(new double[] {x, z});
            }
            IntLinkedOpenHashSet bed = new IntLinkedOpenHashSet();
            for (double[] p : wet) {
                bed(bed, round(p[0]), round(p[1]), y);
                for (int[] way : WAYS) {
                    bed(bed, round(p[0]) + way[0], round(p[1]) + way[1], y);
                }
            }
            for (int i : bed.toIntArray()) {
                for (int[] way : WAYS) {
                    int k = i + way[0] * c.side + way[1];
                    if (c.ground[k] < y && c.water[k] == 0) {
                        bed.remove(i); // no water where the cliff has no side to it
                        break;
                    }
                }
            }
            IntOpenHashSet over = new IntOpenHashSet();
            for (int i : bed) {
                int x = c.x0 + i / c.side, z = c.z0 + i % c.side;
                c.put(x, y - 1, z, WATER);
                for (int[] way : WAYS) {
                    int k = c.at(x + way[0], z + way[1]), low = c.water[k];
                    if (low != 0 && low < y && c.ground[k] < y && over.add(k)) { // and out over the lip
                        for (int n : new int[] {x + way[0], z + way[1], low, y}) {
                            c.outside.add(n);
                        }
                    }
                }
            }
            // its fall into the hall, and no water left hanging over a hole
            for (int i : bed) {
                int x = c.x0 + i / c.side, z = c.z0 + i % c.side;
                if (c.get(x, y - 2, z) == 0) {
                    continue;
                }
                if (Math.hypot(x - cx, z - cz) < 16) {
                    for (int h = y - 1; c.get(x, h, z) != 0 && h >= f - 5; h--) {
                        c.put(x, h, z, c.get(x, h, z) == WATER && h < f ? WATER : FALL);
                    }
                } else {
                    c.put(x, y - 2, z, 0);
                }
            }
            for (int i : bed) {
                int x = c.x0 + i / c.side, z = c.z0 + i % c.side;
                if (c.get(x, y - 1, z) != WATER) {
                    continue;
                }
                for (int[] way : WAYS) {
                    int nx = x + way[0], nz = z + way[1];
                    if (c.get(nx, y - 1, nz) != AIR) {
                        continue;
                    }
                    if (c.get(nx, y - 2, nz) == 0) {
                        c.put(nx, y - 1, nz, 0);
                        continue;
                    }
                    for (int h = y - 1; c.get(nx, h, nz) == AIR; h--) {
                        c.put(nx, h, nz, FALL);
                    }
                }
            }
            return run;
        }

        private void bed(IntLinkedOpenHashSet bed, int x, int z, int y) {
            int i = c.at(x, z);
            if (i >= 0 && c.ground[i] >= y && c.water[i] == 0) {
                bed.add(i);
            }
        }

        /** Where the fall comes down on the floor and not in the lake, it stands in a basin a block deep, or it would run over the floor. */
        private void basins() {
            for (var e : List.copyOf(c.cells.int2ObjectEntrySet())) {
                int x = c.x0 + e.getIntKey() / c.side, z = c.z0 + e.getIntKey() % c.side;
                for (int y = f - 1; y <= f + 4; y++) {
                    if (c.get(x, y, z) == FALL && c.get(x, y - 1, z) == 0) {
                        c.put(x, y - 1, z, WATER);
                    }
                }
            }
        }
    }

    // ---------------------------------------------------------------- the hollows

    /** The hollows whose door (or fall) lies in a chunk. */
    List<Cave> hollows(int cx, int cz, Around around) {
        List<Cave> out = new ArrayList<>();
        int x0 = cx * 16, z0 = cz * 16;
        for (HighlandRivers.River r : rivers.near(x0, z0, x0 + 15, z0 + 15)) {
            int n = r.x.length;
            for (int k = 6; !r.lake && k < n - 6; k++) {
                if (by(r, k, x0, z0, 24) && behindFall(r, k)) {
                    int at = k;
                    add(out, new Slot(r.key, 0, k), cx, cz, () -> behind(r, at, around));
                }
            }
            for (int side = 1; !r.lake && side >= -1; side -= 2) {
                for (int m = 0; m * SLOT < n; m++) {
                    int from = m * SLOT + (int) (hash(m, side, 461) * (SLOT - 20)), way = side;
                    if (from < n && (by(r, from, x0, z0, 48) || by(r, Math.min(n - 1, from + 20), x0, z0, 48))) {
                        add(out, new Slot(r.key, side, m), cx, cz, () -> hollow(r, from, way, around));
                    }
                }
            }
        }
        return out;
    }

    private static boolean by(HighlandRivers.River r, int k, int x0, int z0, int within) {
        return Math.abs(r.x[k] - x0 - 8) < within && Math.abs(r.z[k] - z0 - 8) < within;
    }

    private static boolean behindFall(HighlandRivers.River r, int k) {
        return Math.abs(r.level[k] - r.level[k - 1]) >= 8 && hash(k, r.x.length, 451) < FALL_HOLLOW;
    }

    private void add(List<Cave> out, Slot slot, int cx, int cz, java.util.function.Supplier<@Nullable Cave> make) {
        Optional<Cave> kept = hollows.get(slot);
        if (kept == null) {
            if (hollows.size() > HOLLOWS) {
                hollows.clear();
            }
            hollows.put(slot, kept = Optional.ofNullable(make.get()));
        }
        if (kept.isPresent() && kept.get().x >> 4 == cx && kept.get().z >> 4 == cz) {
            out.add(kept.get());
        }
    }

    /**
     * The big cave nearest a spot within so many blocks, for the command; null: none. The steppes are taken from the spot
     * outward and only as long as one could hold a nearer cave than the best so far: a steppe's caves cost a second or
     * two the first time they are asked for (review R17-4).
     */
    @Nullable Cave nearest(int x, int z, int within, Around around) {
        Steppes whole = land.steppes();
        Cave best = null;
        double far = within;
        if (whole == null) {
            for (Cave cave : bigs(x, z, within, around)) {
                if (Math.hypot(cave.x - x, cave.z - z) <= far) {
                    best = cave;
                    far = Math.hypot(cave.x - x, cave.z - z);
                }
            }
            return best;
        }
        for (int out = 0; (out - 1) * Steppes.SQUARE - STEPPE_REACH <= far; out++) {
            List<Steppes.Steppe> steppes = new ArrayList<>(whole.ring(x, z, out));
            steppes.sort(Comparator.comparingDouble(s -> Math.hypot(s.x - x, s.z - z)));
            for (Steppes.Steppe s : steppes) {
                if (Math.max(Math.abs(s.x - x), Math.abs(s.z - z)) - STEPPE_REACH > far) {
                    continue;
                }
                for (Cave cave : of(s, around)) {
                    if (Math.hypot(cave.x - x, cave.z - z) <= far) {
                        best = cave;
                        far = Math.hypot(cave.x - x, cave.z - z);
                    }
                }
            }
        }
        return best;
    }

    /** The big caves whose parts may lie within so many blocks of a spot. */
    List<Cave> bigs(int x, int z, int within, Around around) {
        List<Cave> out = new ArrayList<>();
        Steppes whole = land.steppes();
        if (whole != null) {
            for (Steppes.Steppe s : whole.within(x, z, within + WIDEST + 8 + STEPPE_REACH)) {
                for (Cave cave : of(s, around)) {
                    if (Math.abs(cave.x - x) <= within + WIDEST + 8 && Math.abs(cave.z - z) <= within + WIDEST + 8) {
                        out.add(cave);
                    }
                }
            }
            return out;
        }
        int far = Math.max(0, within + WIDEST + 8 - EDGE);
        for (int a = Math.floorDiv(x - far, CELL); a <= Math.floorDiv(x + far, CELL); a++) {
            for (int b = Math.floorDiv(z - far, CELL); b <= Math.floorDiv(z + far, CELL); b++) {
                Cave cave = big(a * CELL, b * CELL, around);
                if (cave != null && Math.abs(cave.x - x) <= within + WIDEST + 8 && Math.abs(cave.z - z) <= within + WIDEST + 8) {
                    out.add(cave);
                }
            }
        }
        return out;
    }

    /** Whether any cave lies within so many blocks of a spot (a square), less than so deep under the land there: what is set down or dug there would fall in or break its roof. */
    boolean under(int x, int z, int within, int deep, Around around) {
        int above = rivers.top(x, z) - deep;
        for (Cave cave : bigs(x, z, within, around)) {
            if (cave.under(x, z, within, above)) {
                return true;
            }
        }
        if (rivers.away(x, z) > within + 24) {
            return false; // (a hollow is never far from its river)
        }
        for (int cx = x - within - 16 >> 4; cx <= x + within + 16 >> 4; cx++) {
            for (int cz = z - within - 16 >> 4; cz <= z + within + 16 >> 4; cz++) {
                for (Cave cave : hollows(cx, cz, around)) {
                    if (cave.under(x, z, within, above)) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    /** A hollow behind a great fall: you walk in through the water. */
    private @Nullable Cave behind(HighlandRivers.River r, int k, Around around) {
        int n = r.x.length, hi = 69 + Math.max(r.level[k], r.level[k - 1]), lo = 69 + Math.min(r.level[k], r.level[k - 1]), up = r.level[k] > r.level[k - 1] ? 1 : -1;
        Cut c = new Cut(round(r.x[k]), round(r.z[k]), 40, around.of(round(r.x[k]), round(r.z[k])));
        double dx = r.x[k - 4 * up] - r.x[k + 4 * up], dz = r.z[k - 4 * up] - r.z[k + 4 * up], x = 0, z = 0;
        boolean lip = false;
        for (int a = -5; a <= 5 && !lip; a++) { // where its lip is
            int at = Math.max(0, Math.min(n - 1, k + a * up));
            x = r.x[at];
            z = r.z[at];
            lip = c.water(round(x), round(z)) == hi;
        }
        if (!lip) {
            return null;
        }
        for (Cave big : bigs(floor(x), floor(z), 0, around)) {
            if (Math.hypot(big.x - x, big.z - z) < 26) {
                return null;
            }
        }
        double d = Math.hypot(dx, dz);
        d = d == 0 ? 1 : d;
        double ux = -dx / d, uz = -dz / d, deep = 7 + 4 * hash(k, n, 452), half = Math.min(5.5, r.half[k] * .6);
        int f = lo + 1, high = Math.min(6, hi - lo - 5), cut = 0;
        for (int a = -14; a <= 14; a++) {
            for (int b = -14; b <= 14; b++) {
                int px = round(x) + a, pz = round(z) + b;
                double t = (px - x) * ux + (pz - z) * uz, s = Math.abs((px - x) * -uz + (pz - z) * ux), u = t / deep;
                double e = s / (half * (1 + .35 * Math.sin(Math.min(1, Math.max(0, u)) * 3) + .3 * (noise(px * .3, pz * .3, 453) - .5)));
                if (t < -4 || u > 1 || e > 1) {
                    continue;
                }
                int h = Math.max(2, round(high * Math.sqrt(1 - e * e * .6) * Math.sqrt(1 - Math.pow(Math.max(0, u), 3))));
                for (int y = f; y < f + h; y++) {
                    cut += c.carve(px, y, pz, 1) ? 1 : 0;
                }
            }
        }
        Door door = new Door(round(x), round(z), ux, uz, lo, (int) deep, r, k, 0);
        return cut > 60 ? new Cave(Kind.BEHIND, door.x, door.z, f + 1, door, null, null, List.of(), null, List.of(), c.runs(), null) : null;
    }

    /** A small hollow in a gorge's wall. */
    private @Nullable Cave hollow(HighlandRivers.River r, int from, int side, Around around) {
        Cut c = new Cut(round(r.x[from]), round(r.z[from]), 72, around.of(round(r.x[from]), round(r.z[from])));
        Door d = null;
        for (int t = 0; t < 6 && d == null; t++) {
            d = door(c, r, from + t * 4, side);
            d = d != null && d.deep < 5 ? null : d;
        }
        if (d == null) {
            return null;
        }
        for (Cave big : bigs(d.x, d.z, 18, around)) {
            for (Spot s : big.keep) {
                if (Math.hypot(s.x - d.x, s.z - d.z) < 18) {
                    return null;
                }
            }
        }
        for (int k = Math.max(6, d.k - 12); k < Math.min(r.x.length - 6, d.k + 12); k++) { // (nor beside one behind a fall)
            if (behindFall(r, k) && Math.hypot(r.x[k] - d.x, r.z[k] - d.z) < 18) {
                return null;
            }
        }
        double deep = 3 + 5 * hash(d.x, d.z, 463), half = 1.7 + 1.8 * hash(d.x, d.z, 464), high = Math.min(d.deep - 2, 2.6 + 2 * hash(d.x, d.z, 465));
        int f = d.level + 1, cut = 0;
        for (int i = 0; -4 + i * .5 <= deep; i++) {
            double t = -4 + i * .5, k = t / deep, q = half * (k < 0 ? 1 : Math.sqrt(1 - k * k * .9));
            for (int j = -10; j <= 10; j++) {
                double e = j / 10.0;
                int x = round(d.x + d.nx * t - d.nz * e * q), z = round(d.z + d.nz * t + d.nx * e * q), h = Math.max(t < 1 ? 3 : 2, round(high * Math.sqrt(1 - e * e * .7)));
                for (int y = f; y < f + h; y++) {
                    cut += c.carve(x, y, z, t < 1 ? 0 : 1) ? 1 : 0;
                }
            }
        }
        return cut > 20 ? new Cave(Kind.HOLLOW, d.x, d.z, f + 1, d, null, null, List.of(), null, List.of(), c.runs(), null) : null;
    }
}
