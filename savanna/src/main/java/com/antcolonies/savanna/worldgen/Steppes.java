package com.antcolonies.savanna.worldgen;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.IntStream;

import com.mojang.serialization.codecs.RecordCodecBuilder;

import net.minecraft.util.KeyDispatchDataCodec;
import net.minecraft.world.level.biome.Climate;
import net.minecraft.world.level.levelgen.DensityFunction;
import net.minecraft.world.level.levelgen.DensityFunctions;

import org.jetbrains.annotations.Nullable;

/**
 * Whole steppes (the user, 2026-12-17: "its own rocky biome with its own river"; {@code docs/plans/whole-steppes.md}): each
 * rocky steppe is one place chosen for it, a round land with bays and points about 750 blocks across, about one to a big
 * savanna. The world is cut in squares {@link #SQUARE} wide; each looks for the best place in it where a whole steppe fits in
 * savanna, the drier the better, with Minecraft's river line running through it for its own river; a square with no such
 * place has none. So any chunk finds the very same steppes from the climate alone.
 *
 * <p>Why a chosen place and not a cut of the climate (what it was till now): the dry land comes in patches mostly 500 to 700
 * blocks wide, so a steppe cut out of it came in scraps with its hill spread over other lands.
 *
 * <p>This is the one place that says where the steppes are: how far inside one a spot lies ({@link #into}), and how high its
 * hill stands there ({@link #hill}). The biome ({@link Mark}), the rivers' end ({@link Drylands.RiversEnd}), the climb
 * ({@link Highland.Rise}) and {@link Drylands#intoSteppe} all ask it.
 *
 * <p>The rule is the page's ({@code tools/drylands/highland/steppes.js} the places, {@code tools/drylands/steppe_land/steppe.js}
 * the hill; change it there first, then {@code node tools/drylands/steppe_land/golden.js}; {@code SteppesTest} holds this to it).
 */
public final class Steppes {
    /** A land's climate at one point of the {@link #GRID}: temperature, humidity, how far inland, Minecraft's river noise as it was. */
    public interface Land {
        double[] at(int i, int j);
    }

    static final int GRID = 16;
    /** The squares; a steppe's radius, from and to. */
    static final int SQUARE = 2048, SMALL = 370, LARGE = 520;
    /** The longest way a river runs on outside its steppe; between two steppes' middles; the least and the most river in one. */
    private static final int FAR = 1000, APART = 1500, RIVER_IN = 420, RIVER_MOST = 1800;
    /** Humidity from which the savanna's own river has its water. */
    private static final double WET = 0.05;
    /** How much a place loses for standing on the deadwood flats. */
    private static final double FLATS = 2.5;
    /** The first climb: so high, begun this far out in the land before the steppe and done this far inside it; the top. */
    static final double FOOT_UP = 12, LEAN = 200, BROW = 80, TOP = 32;
    /** The top's flat middle; how far along its way in the steppe the river is born, from and to. */
    private static final double FLAT_TOP = 45, BORN_FROM = 0.15, BORN_TO = 0.45;
    /** The climb away from the savanna's river or the sea: from this far off, no steeper than this. */
    private static final double FOOT = 24, CLIMB = 1.0 / 11;
    /** The hill is kept on a grid this wide, this far round the steppe's middle. */
    private static final int CELL = 16, WIDE = 1120;
    /** How far off a steppe's edge a spot is still told how far ({@link #into} answers no less than this, negative). */
    public static final double REACH = 400;
    /** The points of the climate kept before all are let go. */
    private static final int KEPT = 1 << 20;

    /** The running world's seed (its low half picks the places tried in a square); set before any land is made. */
    private static volatile long worldSeed;

    static void setSeed(long seed) {
        worldSeed = seed;
    }

    /** One steppe. */
    public static final class Steppe {
        public final int x, z;
        final double r;
        final int salt;
        double score;
        /** Its river's line, a point about every 8 blocks, from the far side of its source to where it meets the savanna's or dies out. */
        double[][] river;
        boolean met;
        int inside, beyond;
        /** Which point of {@link #river} it is born at ({@link Steppes#born}). */
        int born;
        private float @Nullable [] hill;
        private double @Nullable [] top;

        Steppe(int x, int z, double r, int salt) {
            this.x = x;
            this.z = z;
            this.r = r;
            this.salt = salt;
        }

        /** How many blocks outside its edge a spot lies (under 0: inside): a round land with bays and points. */
        public double outside(double px, double pz) {
            double a = Highland.fbm(px * 0.0042, pz * 0.0042, salt) - 0.5, b = Highland.noise(px * 0.019, pz * 0.019, salt + 7) - 0.5;
            return Math.hypot(px - x, pz - z) - r * (1 + a * 0.62) - b * 34;
        }
    }

    private final Land land;
    private final int seed;
    private final Map<Long, double[]> points = new ConcurrentHashMap<>();
    private final Map<Long, Optional<Steppe>> found = new ConcurrentHashMap<>(), kept = new ConcurrentHashMap<>();

    public Steppes(Land land, long seed) {
        this.land = land;
        this.seed = (int) seed;
    }

    /**
     * One number for a pair, every pair its own (the odd factor only spreads them): a table sorts such a number by its two halves
     * laid over each other, and unspread, whole diagonals of the grid fell on one place in it and were searched one by one.
     */
    static long key(int i, int j) {
        return ((long) i << 32 | j & 0xFFFFFFFFL) * 0x9E3779B97F4A7C15L;
    }

    // ---------------------------------------------------------------- the climate, kept on a grid

    private double[] point(int i, int j) {
        long key = key(i, j);
        double[] v = points.get(key);
        if (v == null) {
            if (points.size() > KEPT) {
                points.clear();
            }
            points.put(key, v = land.at(i, j));
        }
        return v;
    }

    /** The climate at the grid's point nearest a spot. */
    private double[] at(double x, double z) {
        return point((int) Math.floor(x / GRID + 0.5), (int) Math.floor(z / GRID + 0.5));
    }

    /** One of the climate's four numbers drawn straight between the grid's points. */
    private double soft(double x, double z, int which) {
        int i = (int) Math.floor(x / GRID), j = (int) Math.floor(z / GRID);
        double p = x / GRID - i, q = z / GRID - j;
        return (point(i, j)[which] * (1 - p) + point(i + 1, j)[which] * p) * (1 - q) + (point(i, j + 1)[which] * (1 - p) + point(i + 1, j + 1)[which] * p) * q;
    }

    /** Minecraft's river noise as it was, drawn straight between the grid's points. */
    double w(double x, double z) {
        return soft(x, z, 3);
    }

    private static final int T = 0, H = 1, C = 2, W = 3;
    private static final double[] SLICE = {-0.19, -0.11, 0.03, 0.12, 0.21, 0.30}, RIVER = {0.05, 0.15, 0.17, 0.125, 0.10, 0.07, 0.05},
            FLOOD = {0.15, 0.24, 0.26, 0.22, 0.19, 0.165, 0.15};

    private static boolean savanna(double[] v) {
        return v[T] > 0.05 && v[T] < 0.6 && v[H] < 0.3 && v[C] > -0.05;
    }

    /** The land's name without any steppe: 0 other land, 1 sea, 2 woodland, 3 open woodland, 4 gold plain, 5 thornveld, 6 flats, 7 floodplain, 8 the savanna's river. */
    private static int name(double[] v) {
        if (v[C] < -0.19) {
            return 1;
        }
        if (!(v[T] > 0.05 && v[T] < 0.6 && v[H] < 0.3)) {
            return 0;
        }
        double g = 1 - Highland.smooth(-0.02, 0.12, v[H]), a = Math.abs(v[W]), w = a >= 1.0 / 3 ? a : a + g * (1.0 / 3 - a);
        int k = 0;
        while (k < 6 && v[C] >= SLICE[k]) {
            k++;
        }
        if (w < RIVER[k]) {
            return 8;
        } else if (w < FLOOD[k]) {
            return 7;
        } else if (v[H] > 0.14) {
            return 2;
        } else if (v[H] > 0.02) {
            return 3;
        } else if (v[T] > 0.30 && v[H] > -0.24 && v[H] < 0.02) {
            return 5;
        } else if (v[H] < -0.32 && v[T] > 0.09 && v[T] < 0.56 && v[C] > -0.08) {
            return 6;
        }
        return 4;
    }

    // ---------------------------------------------------------------- the river line through a place

    private interface Stop {
        boolean at(double x, double z);
    }

    private record Line(List<double[]> p, boolean round, boolean met, int in) {
    }

    private static double clamp(double v, double a, double b) {
        return v < a ? a : v > b ? b : v;
    }

    /** Minecraft's river line from a point on it, one way, a point every 8 blocks, till stop says so; whether it came round. */
    private boolean follow(double x, double z, int side, Stop stop, List<double[]> out) {
        double hx = 0, hz = 0;
        for (int n = 0; n < 700; n++) {
            double gx = (w(x + 6, z) - w(x - 6, z)) / 12, gz = (w(x, z + 6) - w(x, z - 6)) / 12, g = Math.hypot(gx, gz);
            g = g == 0 ? 1e-9 : g;
            double dx = -gz / g * side, dz = gx / g * side;
            if (n > 0 && dx * hx + dz * hz < -0.5) {
                return true;
            }
            hx = dx;
            hz = dz;
            x += dx * 8;
            z += dz * 8;
            for (int k = 0; k < 3; k++) {
                double sx = (w(x + 6, z) - w(x - 6, z)) / 12, sz = (w(x, z + 6) - w(x, z - 6)) / 12, q = sx * sx + sz * sz;
                q = q == 0 ? 1e-9 : q;
                double o = clamp(w(x, z) / Math.sqrt(q), -6, 6) / Math.sqrt(q);
                x -= sx * o;
                z -= sz * o;
            }
            out.add(new double[] {x, z});
            if (n > 30 && Math.hypot(x - out.get(0)[0], z - out.get(0)[1]) < 10) {
                return true;
            }
            if (stop.at(x, z)) {
                break;
            }
        }
        return false;
    }

    private Line way(Steppe s, double[] from, int side) {
        double[] gone = {0};
        boolean[] met = {false};
        List<double[]> p = new ArrayList<>();
        boolean round = follow(from[0], from[1], side, (x, z) -> {
            gone[0] = s.outside(x, z) > 0 ? gone[0] + 8 : 0;
            met[0] = gone[0] > 0 && at(x, z)[H] > WET;
            return met[0] || gone[0] > FAR;
        }, p);
        int n = p.size();
        while (n > 0 && !round && s.outside(p.get(n - 1)[0], p.get(n - 1)[1]) > 0) {
            n--;
        }
        return new Line(p, round, met[0], n);
    }

    /** The steppe's one river: born inside it by one edge, through it, out, and on as itself till it meets the savanna's river or dies out. False: none. */
    private boolean river(Steppe s) {
        double[] best = null;
        for (double a = -0.5; a <= 0.5; a += 0.125) {
            for (int way = 0; way < 2; way++) {
                double[] was = null;
                for (double k = -0.5; k <= 0.5; k += 0.03) {
                    double x = s.x + (way != 0 ? a : k) * s.r, z = s.z + (way != 0 ? k : a) * s.r, v = w(x, z);
                    if (was != null && was[2] > 0 != v > 0) {
                        double d = Math.hypot(x - s.x, z - s.z);
                        if (best == null || d < best[2]) {
                            best = new double[] {x, z, d};
                        }
                    }
                    was = new double[] {x, z, v};
                }
            }
        }
        if (best == null) {
            return false;
        }
        Line a = way(s, best, 1), b = way(s, best, -1);
        if (a.round || b.round) {
            return false;
        }
        Line down = a, up = b;
        if (b.met && (!a.met || b.p.size() - b.in < a.p.size() - a.in)) {
            down = b;
            up = a;
        }
        int inside = (up.in + down.in) * 8;
        if (inside < RIVER_IN || inside > RIVER_MOST) {
            return false;
        }
        // its source stands a little inside the far edge; with no river to run to it dies out on the plain in a pool
        List<double[]> p = new ArrayList<>(up.p.subList(0, Math.min(up.p.size(), Math.max(4, up.in - 8))));
        Collections.reverse(p);
        p.add(new double[] {best[0], best[1]});
        p.addAll(down.met ? down.p : down.p.subList(0, Math.min(down.p.size(), down.in + 40 + (int) Math.floor(Highland.hash(s.x, s.z, 5) * 40))));
        s.river = p.toArray(new double[0][]);
        s.met = down.met;
        s.inside = inside;
        s.beyond = (down.met ? down.p.size() - down.in : Math.min(down.p.size() - down.in, 60)) * 8;
        return true;
    }

    // ---------------------------------------------------------------- the places

    /** The best place of one square, or none. */
    private Optional<Steppe> find(int a, int b) {
        List<Steppe> list = new ArrayList<>();
        for (int i = 0; i < 10; i++) {
            for (int j = 0; j < 10; j++) {
                int x = (int) Math.floor((a + (i + Highland.hash(a * 31 + i, b * 17 + j, seed)) / 10) * SQUARE + 0.5),
                        z = (int) Math.floor((b + (j + Highland.hash(a * 13 + i, b * 29 + j, seed + 1)) / 10) * SQUARE + 0.5);
                if (!savanna(at(x, z))) {
                    continue;
                }
                Steppe s = new Steppe(x, z, SMALL + (LARGE - SMALL) * Highland.hash(x, z, seed + 2), (int) (Highland.hash(x, z, seed + 3) * 1e6));
                int n = 0, bad = 0, wet = 0, water = 0, round = 0, pan = 0;
                for (int q = 0; q < 24; q++) {
                    for (double f : new double[] {0.45, 0.85, 1.15}) {
                        double[] v = at(x + StrictMath.cos(q * 0.2618) * s.r * f, z + StrictMath.sin(q * 0.2618) * s.r * f);
                        int k = name(v);
                        n++;
                        if (!savanna(v)) {
                            bad++;
                        } else if (k > 6 && k < 9) {
                            water++;
                        }
                        wet += v[H] > 0.02 ? 1 : 0;
                        pan += k == 6 ? 1 : 0;
                    }
                }
                if (bad / (double) n > 0.05 || water / (double) n > 0.12) {
                    continue;
                }
                for (int q = 0; q < 24; q++) {
                    int k = name(at(x + StrictMath.cos(q * 0.2618) * (s.r + 260), z + StrictMath.sin(q * 0.2618) * (s.r + 260)));
                    round += k == 1 || k == 7 || k == 8 ? 1 : 0;
                }
                s.score = 1 - 2.0 * bad / n - 0.5 * wet / n - FLATS * pan / n - 2.0 * water / n - 0.6 * round / 24 + 0.1 * Highland.hash(x, z, seed + 4);
                list.add(s);
            }
        }
        list.sort((p, q) -> Double.compare(q.score, p.score));
        Steppe best = null; // of the dozen best places the one whose river also runs a good way on through the other lands and reaches the savanna's
        for (Steppe s : list.subList(0, Math.min(12, list.size()))) {
            if (river(s)) {
                s.score += s.met ? 0.3 * Highland.smooth(40, 320, s.beyond) : -0.1;
                if (best == null || s.score > best.score) {
                    best = s;
                }
            }
        }
        return Optional.ofNullable(best);
    }

    private @Nullable Steppe found(int a, int b) {
        long key = key(a, b);
        Optional<Steppe> s = found.get(key);
        // (one thread looks a square over, any other that wants it waits: at a world's start they all want the same few)
        return (s != null ? s : found.computeIfAbsent(key, k -> find(a, b))).orElse(null);
    }

    /** A square's steppe, if it stays: of two too near each other the better place does. */
    private @Nullable Steppe kept(int a, int b) {
        long key = key(a, b);
        Optional<Steppe> known = kept.get(key);
        if (known != null) {
            return known.orElse(null);
        }
        Steppe s = found(a, b);
        if (s != null) {
            for (int i = -1; i <= 1 && s != null; i++) {
                for (int j = -1; j <= 1; j++) {
                    Steppe o = i != 0 || j != 0 ? found(a + i, b + j) : null;
                    if (o != null && Math.hypot(o.x - s.x, o.z - s.z) < APART
                            && (o.score > s.score || o.score == s.score && (o.x != s.x ? o.x - s.x : o.z - s.z) < 0)) {
                        s = null;
                        break;
                    }
                }
            }
            if (s != null) {
                Optional<Steppe> was = kept.putIfAbsent(key, Optional.of(s));
                return was != null ? was.orElse(null) : s;
            }
        }
        kept.putIfAbsent(key, Optional.empty());
        return null;
    }

    /** The steppes of a square and the eight round it, in the order they are always asked in. */
    private record Round(int a, int b, Steppe[] steppes) {
    }

    /** The last such nine asked for: land is made in one place at a time, so nearly every spot asked lies in the same square. */
    private volatile @Nullable Round last;

    private Steppe[] round(int a, int b) {
        Round r = last;
        if (r == null || r.a != a || r.b != b) {
            List<Steppe> out = new ArrayList<>(2);
            for (int i = -1; i <= 1; i++) {
                for (int j = -1; j <= 1; j++) {
                    Steppe s = kept(a + i, b + j);
                    if (s != null) {
                        out.add(s);
                    }
                }
            }
            last = r = new Round(a, b, out.toArray(new Steppe[0]));
        }
        return r.steppes;
    }

    /** Every steppe whose land may reach a spot. */
    public List<Steppe> near(int x, int z) {
        int a = Math.floorDiv(x, SQUARE), b = Math.floorDiv(z, SQUARE);
        List<Steppe> out = new ArrayList<>(2);
        for (Steppe s : round(a, b)) {
            if (Math.abs(s.x - x) <= WIDE && Math.abs(s.z - z) <= WIDE) {
                out.add(s);
            }
        }
        return out;
    }

    /** How many blocks inside a steppe a spot lies: over 0 in one, under 0 outside, no less than -{@link #REACH}. */
    public double into(int x, int z) {
        double into = -REACH;
        int a = Math.floorDiv(x, SQUARE), b = Math.floorDiv(z, SQUARE);
        for (Steppe s : round(a, b)) {
            if (Math.abs(s.x - x) <= WIDE && Math.abs(s.z - z) <= WIDE) {
                into = Math.max(into, -s.outside(x, z));
            }
        }
        return into;
    }

    // ---------------------------------------------------------------- the hill

    /** The savanna's own river valley at a spot outside a steppe: 0 plain, to -7 at the water's edge, to -12 in its bed. */
    double valley(Steppe s, double x, double z) {
        double out = s.outside(x, z);
        if (out < 0) {
            return 0;
        }
        double c = soft(x, z, C), h = soft(x, z, H), t = soft(x, z, T);
        if (c < -0.17) {
            return -12 * Highland.smooth(-0.15, -0.22, c) * Highland.smooth(0, 60, out); // (the sea, near enough)
        }
        if (!(t > 0.03 && t < 0.62)) {
            return 0;
        }
        double a = Math.abs(w(x, z)), dry = 1 - Highland.smooth(-0.02, 0.12, h), w = a >= 1.0 / 3 ? a : a + dry * (1.0 / 3 - a);
        int k = 0;
        while (k < 6 && c >= SLICE[k]) {
            k++;
        }
        double river = RIVER[k], flood = FLOOD[k] * 1.25, v = w < river ? -7.6 - 4.4 * (1 - w / river) : -7.6 * Highland.smooth(flood, river, w);
        return v * Highland.smooth(0, 60, out);
    }

    private static final int N = 2 * WIDE / CELL + 1;

    /** One steppe's hill on its grid, worked out once: as high as its place in it says, never steeper than {@link #CLIMB} away from water. */
    private float[] hill(Steppe s) {
        synchronized (s) {
            if (s.hill != null) {
                return s.hill;
            }
            double[][] p = s.river;
            int first = 0;
            for (int k = 0; k < p.length; k++) {
                if (s.outside(p[k][0], p[k][1]) < -60) {
                    first = k;
                    break;
                }
            }
            List<Integer> along = new ArrayList<>();
            for (int k = first; k < p.length && s.outside(p[k][0], p[k][1]) < 0; k++) {
                along.add(k);
            }
            int born = along.isEmpty() ? first : along.get(0);
            double deep = -1e9;
            for (int k = (int) Math.floor(along.size() * BORN_FROM); k < along.size() * BORN_TO; k++) {
                double e = -s.outside(p[along.get(k)][0], p[along.get(k)][1]) - 60.0 * k / along.size();
                if (e > deep) {
                    deep = e;
                    born = along.get(k);
                }
            }
            double[] top = p[born];
            // how far every spot lies from the savanna's water outside the steppe
            int n = N;
            float[] d = new float[n * n], v = new float[n * n];
            java.util.Arrays.fill(d, 1e9F);
            // (by far the longest part, some 20,000 looks at the climate; each spot is its own, so the spare threads share the rows: a
            // new world's very first look at its land waits for this)
            IntStream.range(0, n).parallel().forEach(i -> {
                for (int j = 0; j < n; j++) {
                    if (valley(s, s.x - WIDE + i * CELL, s.z - WIDE + j * CELL) < -6) {
                        d[i * n + j] = 0;
                    }
                }
            });
            int[][] ways = {{-1, 0}, {0, -1}, {-1, -1}, {-1, 1}};
            double[] far = {1, 1, 1.414, 1.414};
            for (int way = 1; way >= -1; way -= 2) {
                for (int a = 0; a < n * n; a++) {
                    int k = way > 0 ? a : n * n - 1 - a, i = k / n, j = k % n;
                    for (int q = 0; q < 4; q++) {
                        int oi = i + ways[q][0] * way, oj = j + ways[q][1] * way;
                        if (oi >= 0 && oj >= 0 && oi < n && oj < n) {
                            d[k] = (float) Math.min(d[k], d[oi * n + oj] + far[q] * CELL);
                        }
                    }
                }
            }
            for (int i = 0; i < n; i++) {
                for (int j = 0; j < n; j++) {
                    double x = s.x - WIDE + i * CELL, z = s.z - WIDE + j * CELL, out = s.outside(x, z), own = FOOT_UP * Highland.smooth(LEAN, -BROW, out);
                    if (out <= 0) {
                        double off = Math.max(0, Math.hypot(x - top[0], z - top[1]) - FLAT_TOP), t = -out / (-out + off);
                        own += (TOP - FOOT_UP) * (0.6 * t + 0.4 * Highland.smooth(0, 1, t));
                    }
                    double most = Math.max(0, d[i * n + j] - FOOT) * CLIMB, both = own * most / Math.pow(Math.pow(own, 4) + Math.pow(most, 4), 0.25);
                    v[i * n + j] = Double.isNaN(both) ? 0 : (float) both;
                }
            }
            for (int pass = 0; pass < 2; pass++) {
                float[] was = v.clone();
                for (int i = 1; i < n - 1; i++) {
                    for (int j = 1; j < n - 1; j++) {
                        double t = 0;
                        for (int a = -1; a <= 1; a++) {
                            for (int b = -1; b <= 1; b++) {
                                t += was[(i + a) * n + j + b] * (2 - Math.abs(a)) * (2 - Math.abs(b));
                            }
                        }
                        v[i * n + j] = (float) (t / 16);
                    }
                }
            }
            s.top = top;
            s.born = born;
            return s.hill = v;
        }
    }

    private static double curve(int k, double t) {
        return switch (k) {
            case 0 -> (-t + 2 * t * t - t * t * t) / 2;
            case 1 -> (2 - 5 * t * t + 3 * t * t * t) / 2;
            case 2 -> (t + 4 * t * t - 3 * t * t * t) / 2;
            default -> (t * t * t - t * t) / 2;
        };
    }

    private double hill(Steppe s, double x, double z) {
        double a = (x - s.x + WIDE) / CELL, b = (z - s.z + WIDE) / CELL;
        if (a < 1 || b < 1 || a > N - 2 || b > N - 2) {
            return 0;
        }
        float[] v = hill(s);
        int i = (int) Math.floor(a), j = (int) Math.floor(b);
        double fx = a - i, fz = b - j, sum = 0;
        for (int p = 0; p < 4; p++) {
            for (int q = 0; q < 4; q++) {
                sum += curve(p, fx) * curve(q, fz) * v[Math.max(0, Math.min(N - 1, i + p - 1)) * N + Math.max(0, Math.min(N - 1, j + q - 1))];
            }
        }
        return Math.max(0, sum);
    }

    /** How many blocks the land stands over the plain at a spot: the steppes' hills, and the lean up to them. */
    public double hill(int x, int z) {
        double up = 0;
        int a = Math.floorDiv(x, SQUARE), b = Math.floorDiv(z, SQUARE);
        for (Steppe s : round(a, b)) {
            if (Math.abs(s.x - x) <= WIDE && Math.abs(s.z - z) <= WIDE && s.outside(x, z) < LEAN + 100) {
                up = Math.max(up, hill(s, x, z));
            }
        }
        return up;
    }

    /** The land over the plain as one steppe's page has it: its hill, and the savanna's own valleys outside it. */
    double up(Steppe s, double x, double z) {
        return hill(s, x, z) + valley(s, x, z);
    }

    /** Which point of a steppe's river line it is born at. */
    int born(Steppe s) {
        hill(s);
        return s.born;
    }

    /** Every steppe whose middle lies within so many blocks of a spot each way (no more than a {@link #SQUARE}). */
    public List<Steppe> within(int x, int z, int far) {
        int a = Math.floorDiv(x, SQUARE), b = Math.floorDiv(z, SQUARE);
        List<Steppe> out = new ArrayList<>(2);
        for (Steppe s : round(a, b)) {
            if (Math.abs(s.x - x) <= far && Math.abs(s.z - z) <= far) {
                out.add(s);
            }
        }
        return out;
    }

    /** The steppes of the squares just so many squares off a spot's own (0: its own), for a search that starts near and goes out. */
    List<Steppe> ring(int x, int z, int out) {
        int a = Math.floorDiv(x, SQUARE), b = Math.floorDiv(z, SQUARE);
        List<Steppe> found = new ArrayList<>(2);
        for (int i = -out; i <= out; i++) {
            for (int j = -out; j <= out; j++) {
                Steppe s = Math.max(Math.abs(i), Math.abs(j)) == out ? kept(a + i, b + j) : null;
                if (s != null) {
                    found.add(s);
                }
            }
        }
        return found;
    }

    /** Where a steppe's river is born: the top of its hill. */
    public double[] top(Steppe s) {
        hill(s);
        return s.top;
    }

    // ---------------------------------------------------------------- in the land's data

    private static DensityFunction.FunctionContext spot(int x, int z) {
        return new DensityFunction.SinglePointContext(x, 0, z);
    }

    /** No steppes in a single-biome savanna world (its biome is fixed) nor in an Amplified one (its land is another recipe). */
    private static boolean off() {
        return FlatSavanna.wholeWorld() || Highland.off();
    }

    /** The running world's steppes, found through its climate; null where it has none. */
    public static @Nullable Steppes of(Climate.Sampler sampler) {
        return off() ? null : of(sampler.weirdness());
    }

    static @Nullable Steppes of(DensityFunction f) {
        for (int depth = 0; depth < 12; depth++) {
            if (f instanceof Source source) {
                return source.world;
            } else if (f instanceof Mark mark) {
                f = mark.here();
            } else if (f instanceof FlatSavanna.Shared shared) {
                f = shared.argument();
            } else if (f instanceof FlatSavanna.Kept kept) {
                f = kept.argument();
            } else if (f instanceof DensityFunctions.MarkerOrMarked marked) {
                f = marked.wrapped();
            } else if (f instanceof DensityFunctions.HolderHolder named) {
                f = named.function().value();
            } else {
                break;
            }
        }
        return null;
    }

    /**
     * {@code antcolonies:steppes}: how many blocks inside a steppe a spot lies ({@link Steppes#into}), over the running world's
     * climate. Wired once, with the world's noises; every chunk's own wiring after that is handed this same one, and what it found.
     */
    public static final class Source implements DensityFunction.SimpleFunction {
        static final KeyDispatchDataCodec<Source> CODEC = KeyDispatchDataCodec.of(RecordCodecBuilder.mapCodec(i -> i.group(
                DensityFunction.HOLDER_HELPER_CODEC.fieldOf("temperature").forGetter(s -> s.temperature),
                DensityFunction.HOLDER_HELPER_CODEC.fieldOf("humidity").forGetter(s -> s.humidity),
                DensityFunction.HOLDER_HELPER_CODEC.fieldOf("continentalness").forGetter(s -> s.inland),
                DensityFunction.HOLDER_HELPER_CODEC.fieldOf("ridges").forGetter(s -> s.ridges))
                .apply(i, (t, h, c, w) -> new Source(t, h, c, w, false))));

        private final DensityFunction temperature, humidity, inland, ridges;
        final @Nullable Steppes world;

        private Source(DensityFunction temperature, DensityFunction humidity, DensityFunction inland, DensityFunction ridges, boolean wired) {
            this.temperature = temperature;
            this.humidity = humidity;
            this.inland = inland;
            this.ridges = ridges;
            this.world = !wired ? null : new Steppes((i, j) -> {
                DensityFunction.FunctionContext at = spot(i * GRID, j * GRID);
                return new double[] {temperature.compute(at), humidity.compute(at), inland.compute(at), ridges.compute(at)};
            }, worldSeed);
        }

        @Override
        public double compute(FunctionContext context) {
            return world == null || off() ? -REACH : world.into(context.blockX(), context.blockZ());
        }

        @Override
        public DensityFunction mapAll(Visitor visitor) {
            return world != null ? visitor.apply(this)
                    : visitor.apply(new Source(temperature.mapAll(visitor), humidity.mapAll(visitor), inland.mapAll(visitor), ridges.mapAll(visitor), true));
        }

        @Override
        public double minValue() {
            return -REACH;
        }

        @Override
        public double maxValue() {
            return LARGE * 1.5;
        }

        @Override
        public KeyDispatchDataCodec<? extends DensityFunction> codec() {
            return CODEC;
        }
    }

    /** The weirdness a steppe's land is given, which no other land has: by it the biome table ({@link SavannaRegion}) knows a steppe. */
    public static final float MARKED = 3.0F;

    /**
     * {@code antcolonies:steppe_mark}: Minecraft's weirdness as the biomes read it, {@link #MARKED} inside a steppe. Minecraft
     * gives a biome by climate and never by place; the weirdness is already our own function, so a steppe's place is told
     * through it. The land's own shape reads the weirdness without the mark ({@code antcolonies:overworld/land_ridges}).
     */
    public record Mark(DensityFunction ridges, DensityFunction steppes, DensityFunction steppesLarge) implements DensityFunction {
        static final KeyDispatchDataCodec<Mark> CODEC = KeyDispatchDataCodec.of(RecordCodecBuilder.mapCodec(i -> i.group(
                DensityFunction.HOLDER_HELPER_CODEC.fieldOf("ridges").forGetter(Mark::ridges),
                DensityFunction.HOLDER_HELPER_CODEC.fieldOf("steppes").forGetter(Mark::steppes),
                DensityFunction.HOLDER_HELPER_CODEC.fieldOf("steppes_large").forGetter(Mark::steppesLarge))
                .apply(i, Mark::new)));

        DensityFunction here() {
            return Drylands.largeWorld() ? steppesLarge : steppes;
        }

        @Override
        public double compute(FunctionContext context) {
            return here().compute(context) > 0 ? MARKED : ridges.compute(context);
        }

        @Override
        public void fillArray(double[] array, ContextProvider provider) {
            provider.fillAllDirectly(array, this);
        }

        /** Wired with the running world's size alone (as {@link Drylands.RiversEnd}). */
        @Override
        public DensityFunction mapAll(Visitor visitor) {
            DensityFunction in = here().mapAll(visitor);
            return visitor.apply(new Mark(ridges.mapAll(visitor), in, in));
        }

        @Override
        public double minValue() {
            return ridges.minValue();
        }

        @Override
        public double maxValue() {
            return Math.max(ridges.maxValue(), MARKED);
        }

        @Override
        public KeyDispatchDataCodec<? extends DensityFunction> codec() {
            return CODEC;
        }
    }
}
