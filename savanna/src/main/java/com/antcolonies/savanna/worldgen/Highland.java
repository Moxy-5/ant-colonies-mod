package com.antcolonies.savanna.worldgen;

import com.mojang.serialization.codecs.RecordCodecBuilder;

import java.util.Map;
import java.util.WeakHashMap;
import java.util.concurrent.ConcurrentHashMap;

import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;

import net.minecraft.util.KeyDispatchDataCodec;
import net.minecraft.world.level.biome.Climate;
import net.minecraft.world.level.levelgen.DensityFunction;
import net.minecraft.world.level.levelgen.RandomState;

import org.jetbrains.annotations.Nullable;

/**
 * The highland (the user, 2026-12-17: "gradually raise it higher"; {@code docs/plans/highland.md}, step 2): the land climbs
 * toward each rocky steppe, about a block in 21, in gold benches with broken granite ledges through them.
 *
 * <p>The rule is the page's the user shaped ({@code tools/drylands/highland/highland.js}; change it there first, then
 * {@code node tools/drylands/highland/golden.js}; {@code HighlandTest} holds this to it):
 * <ul>
 * <li><b>The rise</b> ({@link Grid}): how much steppe lies round a spot, a soft disc {@link #DISC} blocks in radius, so each
 *     steppe is the top of its own hill and the climb begins well outside it.</li>
 * <li><b>The ledges</b> ({@link #step}): benches and ledges about 3 high, giving out every so often into an easy ramp.</li>
 * </ul>
 *
 * <p>In the land's data ({@code tools/flat_savannas/flat_highland.py}) it is three of Minecraft's land functions, so
 * everything that asks for the ground before a chunk is made (kopjes, trees, herds) is told the true height:
 * {@link Rise}; {@link Raise}, which lifts the land; and {@link Cut}, which cuts the ledges into it block by block.
 * All of it is worked out from the world's climate and the place alone, so it is the same whichever chunk comes first.
 */
public final class Highland {
    /** How high a typical big steppe stands, in blocks (the user looked at 32 on the page). */
    public static final double UP = 32;
    /** The disc's radius; the rise is worked out every {@link #WIDE} blocks and drawn smooth between. */
    static final int DISC = 576, WIDE = 32;
    /** How soon a steppe counts as big, and a typical big one's share of the most there is ({@code lift.js}). */
    private static final double HALF = 0.45, TYPICAL = 0.70;
    /** No land stands higher than this over the plain (a steppe without end would come to 41). */
    static final double MOST = 48;
    /** Half a ledge: the land is lifted by it, then cut down by up to twice as much. */
    static final double LEDGE = 1.5;
    /** The rise between one ledge and the next. */
    private static final double BENCH = 6;
    /** The land's shape is blurred by Minecraft between points this far apart. */
    private static final int CELL = 4;

    /** True while the running world is Amplified: its land is another recipe, which this leaves alone. */
    private static volatile boolean off;

    private Highland() {
    }

    static void setOff(boolean amplified) {
        off = amplified;
    }

    // ---------------------------------------------------------------- the rule, as the page has it

    static double smooth(double a, double b, double x) {
        double t = Math.max(0, Math.min(1, (x - a) / (b - a)));
        return t * t * (3 - 2 * t);
    }

    static double hash(int x, int z, int salt) {
        int n = x * 374761393 + z * 668265263 + salt * 1442695041;
        n = (n ^ n >>> 13) * 1274126177;
        return ((n ^ n >>> 16) & 0xFFFFFFFFL) / 4294967295.0;
    }

    static double noise(double x, double z, int salt) {
        int i = (int) Math.floor(x), j = (int) Math.floor(z);
        double f = x - i, g = z - j, u = f * f * (3 - 2 * f), v = g * g * (3 - 2 * g);
        double a = hash(i, j, salt), b = hash(i + 1, j, salt), c = hash(i, j + 1, salt), d = hash(i + 1, j + 1, salt);
        return (a + (b - a) * u) * (1 - v) + (c + (d - c) * u) * v;
    }

    static double fbm(double x, double z, int salt) {
        return noise(x, z, salt) * 0.55 + noise(x * 2.03, z * 2.03, salt + 1) * 0.3 + noise(x * 4.1, z * 4.1, salt + 2) * 0.15;
    }

    /** How far inside the rocky steppe a climate lies (over 0 in it), as {@link Drylands} cuts it. */
    static double inside(double inland, double humidity, double temperature) {
        double thorns = Math.min(temperature - 0.30, humidity + 0.24), flats = Math.min(-0.32 - humidity, Math.min(temperature - 0.09, 0.56 - temperature));
        return Math.min(Math.min((inland - 0.40) * 0.8, 0.02 - humidity), Math.min(Math.min(-thorns, -flats), Math.min(temperature - 0.05, 0.6 - temperature)));
    }

    /** The gentle roll of the land up here, in blocks. */
    static double swell(double x, double z) {
        return (fbm(x * 0.012, z * 0.012, 29) - 0.5) * 4.4 + (noise(x * 0.035, z * 0.035, 43) - 0.5) * 1.5;
    }

    /**
     * How far a spot stands over (or under) the even climb, in blocks, {@link #LEDGE} at most either way: the land climbs less
     * than it should along a bench, then makes it up in one ledge. {@code up}: the even climb there; {@code ledged}: 0 to 1.
     */
    static double step(int x, int z, double up, double ledged) {
        if (ledged <= 0 || up > UP * 1.2) {
            return 0;
        }
        double v = up + (noise(x * 0.13, z * 0.13, 141) - 0.5) * 1.3 + (noise(x * 0.03, z * 0.03, 142) - 0.5) * 4, f = v / BENCH - Math.floor(v / BENCH);
        double there = smooth(0.40, 0.56, noise(x * 0.021, z * 0.021, 143)) * ledged * smooth(1.2, 1, up / UP) * 0.9;
        return there * 2 * LEDGE * (f > 0.5 ? 1 - f : -f);
    }

    /** How much rockier than the gold plain the ground is at this height, 0 to 1 (the page's "broken ledges"). */
    static double rocky(double up) {
        return 0.8 * smooth(0.15, 0.9, up / UP);
    }

    /** How high the land stands over the plain, kept in squares of {@link #SIDE} by {@link #SIDE} points as they are asked for. */
    static final class Grid {
        private static final int SIDE = 16, R = DISC / WIDE;
        /** The disc's points: how far off in x and z, and how much each counts (together 1). */
        private static final int[] DX, DZ;
        private static final float[] WEIGHT;

        static {
            int n = 0;
            int[] dx = new int[(2 * R + 1) * (2 * R + 1)], dz = new int[dx.length];
            double[] weight = new double[dx.length];
            double sum = 0;
            for (int a = -R; a <= R; a++) {
                for (int b = -R; b <= R; b++) {
                    double q = (a * a + b * b) / (double) (R * R);
                    if (q < 1) {
                        dx[n] = a;
                        dz[n] = b;
                        sum += weight[n++] = (1 - q) * (1 - q);
                    }
                }
            }
            DX = java.util.Arrays.copyOf(dx, n);
            DZ = java.util.Arrays.copyOf(dz, n);
            WEIGHT = new float[n];
            for (int i = 0; i < n; i++) {
                WEIGHT[i] = (float) (weight[i] / sum);
            }
        }

        /** How far inside the steppe ({@link Highland#inside}) the land is at a spot. */
        interface Steppe {
            double inside(int x, int z);
        }

        private final Steppe land;
        private final Map<Long, float[]> steppe = new ConcurrentHashMap<>(), risen = new ConcurrentHashMap<>();

        Grid(Steppe land) {
            this.land = land;
        }

        private static long key(int i, int j) {
            return (long) i << 32 | j & 0xFFFFFFFFL;
        }

        private float[] steppe(int si, int sj) {
            return steppe.computeIfAbsent(key(si, sj), k -> {
                float[] out = new float[SIDE * SIDE];
                for (int n = 0; n < out.length; n++) {
                    out[n] = (float) smooth(0, 1, 0.5 + land.inside((si * SIDE + n / SIDE) * WIDE, (sj * SIDE + n % SIDE) * WIDE) / 0.06);
                }
                return out;
            });
        }

        private float[] risen(int si, int sj) {
            return risen.computeIfAbsent(key(si, sj), k -> {
                int wide = SIDE + 2 * R, i0 = si * SIDE - R, j0 = sj * SIDE - R;
                float[] all = new float[wide * wide], out = new float[SIDE * SIDE];
                boolean any = false;
                for (int n = 0; n < all.length; n++) {
                    int a = i0 + n / wide, b = j0 + n % wide;
                    all[n] = steppe(Math.floorDiv(a, SIDE), Math.floorDiv(b, SIDE))[Math.floorMod(a, SIDE) * SIDE + Math.floorMod(b, SIDE)];
                    any |= all[n] > 0;
                }
                for (int n = 0; any && n < out.length; n++) {
                    int at = (n / SIDE + R) * wide + n % SIDE + R;
                    double v = 0;
                    for (int d = 0; d < WEIGHT.length; d++) {
                        v += all[at + DX[d] * wide + DZ[d]] * WEIGHT[d];
                    }
                    out[n] = (float) (UP * (1 - Math.exp(-v / HALF)) / TYPICAL);
                }
                return out;
            });
        }

        private double point(int i, int j) {
            return risen(Math.floorDiv(i, SIDE), Math.floorDiv(j, SIDE))[Math.floorMod(i, SIDE) * SIDE + Math.floorMod(j, SIDE)];
        }

        /** How many blocks the land stands over the plain at a spot. */
        double at(int x, int z) {
            int i = Math.floorDiv(x, WIDE), j = Math.floorDiv(z, WIDE);
            double fx = Math.floorMod(x, WIDE) / (double) WIDE, fz = Math.floorMod(z, WIDE) / (double) WIDE, sum = 0;
            for (int a = 0; a < 4; a++) {
                double wx = curve(a, fx);
                for (int b = 0; wx != 0 && b < 4; b++) {
                    double wz = curve(b, fz);
                    sum += wz == 0 ? 0 : wx * wz * point(i + a - 1, j + b - 1);
                }
            }
            return Math.max(0, Math.min(MOST, sum));
        }

        /** How much each of four points in a row counts between the middle two (a Catmull-Rom curve). */
        private static double curve(int k, double t) {
            return switch (k) {
                case 0 -> (-t + 2 * t * t - t * t * t) / 2;
                case 1 -> (2 - 5 * t * t + 3 * t * t * t) / 2;
                case 2 -> (t + 4 * t * t - 3 * t * t * t) / 2;
                default -> (t * t * t - t * t) / 2;
            };
        }
    }

    // ---------------------------------------------------------------- the land's functions

    private static DensityFunction.FunctionContext spot(int x, int z) {
        return new DensityFunction.SinglePointContext(x, 0, z);
    }

    /** {@code antcolonies:highland_rise}: {@link Grid} over the running world's climate, in blocks. None in a single-biome savanna world. */
    public static final class Rise implements DensityFunction.SimpleFunction {
        static final KeyDispatchDataCodec<Rise> CODEC = KeyDispatchDataCodec.of(RecordCodecBuilder.mapCodec(i -> i.group(
                DensityFunction.HOLDER_HELPER_CODEC.fieldOf("continentalness").forGetter(r -> r.inland),
                DensityFunction.HOLDER_HELPER_CODEC.fieldOf("humidity").forGetter(r -> r.humidity),
                DensityFunction.HOLDER_HELPER_CODEC.fieldOf("temperature").forGetter(r -> r.temperature))
                .apply(i, (inland, humidity, temperature) -> new Rise(inland, humidity, temperature, false))));

        private final DensityFunction inland, humidity, temperature;
        /** The world's points, once it has its noises; null in the data as read. */
        private final @Nullable Grid grid;

        private Rise(DensityFunction inland, DensityFunction humidity, DensityFunction temperature, boolean wired) {
            this.inland = inland;
            this.humidity = humidity;
            this.temperature = temperature;
            this.grid = !wired ? null : new Grid((x, z) -> inside(inland.compute(spot(x, z)), humidity.compute(spot(x, z)), temperature.compute(spot(x, z))));
        }

        @Override
        public double compute(FunctionContext context) {
            return grid == null || FlatSavanna.wholeWorld() ? 0 : grid.at(context.blockX(), context.blockZ());
        }

        /** Wired once, with the world's noises; every chunk's own wiring after that is handed this same one, and its points. */
        @Override
        public DensityFunction mapAll(Visitor visitor) {
            return grid != null ? visitor.apply(this) : visitor.apply(new Rise(inland.mapAll(visitor), humidity.mapAll(visitor), temperature.mapAll(visitor), true));
        }

        @Override
        public double minValue() {
            return 0;
        }

        @Override
        public double maxValue() {
            return MOST;
        }

        @Override
        public KeyDispatchDataCodec<? extends DensityFunction> codec() {
            return CODEC;
        }
    }

    /** {@code antcolonies:highland_raise}: what the highland adds to the land's height, in Minecraft's unit for it (a block is 1/128). */
    public record Raise(DensityFunction up, DensityFunction ledged) implements DensityFunction.SimpleFunction {
        static final KeyDispatchDataCodec<Raise> CODEC = KeyDispatchDataCodec.of(RecordCodecBuilder.mapCodec(i -> i.group(
                DensityFunction.HOLDER_HELPER_CODEC.fieldOf("up").forGetter(Raise::up),
                DensityFunction.HOLDER_HELPER_CODEC.fieldOf("ledged").forGetter(Raise::ledged)).apply(i, Raise::new)));

        @Override
        public double compute(FunctionContext context) {
            double rise = up.compute(context);
            if (rise <= 0) {
                return 0;
            }
            double there = ledged.compute(context);
            return (rise + (there <= 0 ? 0 : there * (LEDGE + swell(context.blockX(), context.blockZ())))) / 128;
        }

        @Override
        public DensityFunction mapAll(Visitor visitor) {
            return visitor.apply(new Raise(up.mapAll(visitor), ledged.mapAll(visitor)));
        }

        @Override
        public double minValue() {
            return -2.0 / 128;
        }

        @Override
        public double maxValue() {
            return (MOST + LEDGE + 3) / 128;
        }

        @Override
        public KeyDispatchDataCodec<? extends DensityFunction> codec() {
            return CODEC;
        }
    }

    /**
     * {@code antcolonies:highland_cut}: under 0 (air) over the highland's ground, so its ledges are cut sharp. The ground is
     * worked out from the land's own height, so it goes wherever that goes; where the ledges begin the cut comes down from
     * above over the same stretch, so no seam shows. Anywhere else it never cuts.
     */
    public static final class Cut implements DensityFunction.SimpleFunction {
        static final KeyDispatchDataCodec<Cut> CODEC = KeyDispatchDataCodec.of(RecordCodecBuilder.mapCodec(i -> i.group(
                DensityFunction.HOLDER_HELPER_CODEC.fieldOf("offset").forGetter(c -> c.offset),
                DensityFunction.HOLDER_HELPER_CODEC.fieldOf("up").forGetter(c -> c.up),
                DensityFunction.HOLDER_HELPER_CODEC.fieldOf("ledged").forGetter(c -> c.ledged),
                DensityFunction.HOLDER_HELPER_CODEC.fieldOf("offset_large").forGetter(c -> c.offsetLarge),
                DensityFunction.HOLDER_HELPER_CODEC.fieldOf("up_large").forGetter(c -> c.upLarge),
                DensityFunction.HOLDER_HELPER_CODEC.fieldOf("ledged_large").forGetter(c -> c.ledgedLarge))
                .apply(i, (o, u, l, ol, ul, ll) -> new Cut(o, u, l, ol, ul, ll, 0))));
        /** No ground to cut here: more than any part of the land's shape comes to. */
        private static final double OPEN = 64;
        /** How far over the land the cut still lies where the ledges have only begun. */
        private static final double BEGINS = 8;
        /** How fast the land turns from rock to air, about as Minecraft's own does, so a structure's ground still fits itself to it. */
        private static final double STEEP = 0.1;

        private final DensityFunction offset, up, ledged, offsetLarge, upLarge, ledgedLarge;
        /** 0 as read from the data, 1 with a world's noises, 2 wired into one chunk's making (one thread's own: it remembers). */
        private final int wired;
        private final @Nullable Long2ObjectOpenHashMap<double[]> cells;
        private long lastKey = Long.MIN_VALUE;
        private double @Nullable [] last;

        private Cut(DensityFunction offset, DensityFunction up, DensityFunction ledged, DensityFunction offsetLarge, DensityFunction upLarge, DensityFunction ledgedLarge, int wired) {
            this.offset = offset;
            this.up = up;
            this.ledged = ledged;
            this.offsetLarge = offsetLarge;
            this.upLarge = upLarge;
            this.ledgedLarge = ledgedLarge;
            this.wired = wired;
            this.cells = wired == 2 ? new Long2ObjectOpenHashMap<>() : null;
        }

        @Override
        public double compute(FunctionContext context) {
            if (off || wired == 0) {
                return OPEN;
            }
            int x = context.blockX(), z = context.blockZ(), cx = Math.floorDiv(x, CELL), cz = Math.floorDiv(z, CELL);
            double[] tops;
            if (cells == null) {
                tops = tops(cx, cz);
            } else {
                long key = (long) cx << 32 | cz & 0xFFFFFFFFL;
                if (key != lastKey || last == null) {
                    last = cells.get(key);
                    if (last == null) {
                        cells.put(key, last = tops(cx, cz));
                    }
                    lastKey = key;
                }
                tops = last;
            }
            double top = tops[(x - cx * CELL) * CELL + z - cz * CELL];
            return top == OPEN ? OPEN : Math.min(OPEN, (top - context.blockY()) * STEEP);
        }

        /** The ground's height over the 16 columns of one of Minecraft's cells; {@link #OPEN} where nothing is cut. */
        private double[] tops(int cx, int cz) {
            double[] out = new double[CELL * CELL], o = new double[4], u = new double[4], l = new double[4];
            java.util.Arrays.fill(out, OPEN);
            boolean any = false;
            for (int i = 0; i < 4; i++) {
                l[i] = ledged.compute(spot((cx + (i >> 1)) * CELL, (cz + (i & 1)) * CELL));
                any |= l[i] > 0;
            }
            if (!any) {
                return out;
            }
            for (int i = 0; i < 4; i++) {
                FunctionContext at = spot((cx + (i >> 1)) * CELL, (cz + (i & 1)) * CELL);
                o[i] = offset.compute(at);
                u[i] = up.compute(at);
            }
            for (int i = 0; i < out.length; i++) {
                double fx = (i / CELL) / (double) CELL, fz = (i % CELL) / (double) CELL, there = between(l, fx, fz);
                if (there > 0) {
                    out[i] = 128 + 128 * between(o, fx, fz) - LEDGE * there + BEGINS * (1 - there)
                            + step(cx * CELL + i / CELL, cz * CELL + i % CELL, between(u, fx, fz), there);
                }
            }
            return out;
        }

        /** Between a cell's corners: {@code c} in the order near, on in z, on in x, on in both. */
        static double between(double[] c, double fx, double fz) {
            return (c[0] * (1 - fx) + c[2] * fx) * (1 - fz) + (c[1] * (1 - fx) + c[3] * fx) * fz;
        }

        /** Wired with the running world's size alone (as {@link Drylands.RiversEnd}). */
        @Override
        public DensityFunction mapAll(Visitor visitor) {
            boolean large = wired == 0 && Drylands.largeWorld();
            DensityFunction o = (large ? offsetLarge : offset).mapAll(visitor), u = (large ? upLarge : up).mapAll(visitor), l = (large ? ledgedLarge : ledged).mapAll(visitor);
            return visitor.apply(new Cut(o, u, l, o, u, l, Math.min(2, wired + 1)));
        }

        @Override
        public double minValue() {
            return -OPEN;
        }

        @Override
        public double maxValue() {
            return OPEN;
        }

        @Override
        public KeyDispatchDataCodec<? extends DensityFunction> codec() {
            return CODEC;
        }
    }

    // ---------------------------------------------------------------- for what is laid on the land

    /** A world's climb and its rivers; null where it has none. */
    private record World(@Nullable Cut cut, @Nullable HighlandRivers rivers, @Nullable HighlandCaves caves) {
    }

    /** Each world's, found in its land recipe once. */
    private static final Map<RandomState, World> WORLDS = new WeakHashMap<>();

    private static World of(RandomState random) {
        synchronized (WORLDS) {
            return WORLDS.computeIfAbsent(random, r -> {
                Cut[] cuts = {null};
                Rise[] rises = {null};
                Drylands.RiversEnd[] ends = {null};
                r.router().finalDensity().mapAll(f -> {
                    if (f instanceof Cut cut) {
                        cuts[0] = new Cut(cut.offset, cut.up, cut.ledged, cut.offset, cut.up, cut.ledged, 1); // (asked by many threads: it remembers nothing)
                    } else if (f instanceof Rise rise) {
                        rises[0] = rise;
                    } else if (f instanceof Drylands.RiversEnd end) {
                        ends[0] = end;
                    }
                    return f;
                });
                if (cuts[0] == null || rises[0] == null || ends[0] == null) {
                    return new World(cuts[0], null, null);
                }
                Running land = new Running(cuts[0], rises[0], ends[0].ridges(), ends[0].dryness(), r.sampler());
                HighlandRivers rivers = new HighlandRivers(land);
                return new World(cuts[0], rivers, new HighlandCaves(rivers, land));
            });
        }
    }

    /** The running world's rivers; null where the land has no highland. */
    public static @Nullable HighlandRivers rivers(RandomState random) {
        return off || FlatSavanna.wholeWorld() ? null : of(random).rivers;
    }

    /** The running world's caves; null where the land has no highland. */
    static @Nullable HighlandCaves caves(RandomState random) {
        return off || FlatSavanna.wholeWorld() ? null : of(random).caves;
    }

    /** Whether a river or lake of the highland lies within so many blocks of a spot of new land ({@link HighlandRivers#REACH} at most, from its middle). */
    static boolean riverWithin(RandomState random, int x, int z, double blocks) {
        HighlandRivers rivers = rivers(random);
        return rivers != null && rivers.away(x, z) < blocks;
    }

    /** What the highland's rivers read of the running world. */
    private static final class Running implements HighlandRivers.Land {
        /** Corners of Minecraft's cells kept before all are let go. */
        private static final int CORNERS = 1 << 16;
        private final Cut cut;
        private final Rise rise;
        private final DensityFunction river, dryness;
        private final Climate.Sampler climate;
        /** By a cell's corner: the land over 70, the roll on it, how far it stands in ledges, the even climb. */
        private final Map<Long, double[]> corners = new ConcurrentHashMap<>();

        Running(Cut cut, Rise rise, DensityFunction river, DensityFunction dryness, Climate.Sampler climate) {
            this.cut = cut;
            this.rise = rise;
            this.river = river;
            this.dryness = dryness;
            this.climate = climate;
        }

        private double[] corner(int cx, int cz) {
            long key = (long) cx << 32 | cz & 0xFFFFFFFFL;
            double[] kept = corners.get(key);
            if (kept == null) {
                DensityFunction.FunctionContext at = spot(cx * CELL, cz * CELL);
                double up = cut.up.compute(at), there = up <= 0 ? 0 : cut.ledged.compute(at), roll = there <= 0 ? 0 : there * swell(cx * CELL, cz * CELL);
                kept = new double[] {128 + 128 * cut.offset.compute(at) - 70 - Math.max(0, there) * LEDGE - roll, roll, Math.max(0, there), up};
                if (corners.size() > CORNERS) {
                    corners.clear();
                }
                corners.put(key, kept);
            }
            return kept;
        }

        @Override
        public double river(int x, int z) {
            return river.compute(spot(x, z));
        }

        @Override
        public double over(int x, int z) {
            return corner(Math.floorDiv(x, CELL), Math.floorDiv(z, CELL))[0];
        }

        @Override
        public boolean here(double x, double z) {
            DensityFunction.FunctionContext at = spot((int) Math.floor(x), (int) Math.floor(z));
            double warm = climate.temperature().compute(at);
            return rise.compute(at) > 1 && warm > SavannaRegion.SHAPE.warmFrom() && warm < SavannaRegion.SHAPE.warmTo()
                    && climate.humidity().compute(at) < SavannaRegion.SHAPE.dryTo();
        }

        @Override
        public boolean valley(double x, double z) {
            return dryness.compute(spot((int) Math.floor(x), (int) Math.floor(z))) < 0.9;
        }

        @Override
        public boolean any(int x0, int z0, int side) {
            for (int dx = 0; dx <= side; dx += WIDE) {
                for (int dz = 0; dz <= side; dz += WIDE) {
                    if (rise.compute(spot(x0 + dx, z0 + dz)) > 0.5) {
                        return true;
                    }
                }
            }
            return false;
        }

        private double read(int which, int x, int z) {
            int cx = Math.floorDiv(x, CELL), cz = Math.floorDiv(z, CELL);
            return Cut.between(new double[] {corner(cx, cz)[which], corner(cx, cz + 1)[which], corner(cx + 1, cz)[which], corner(cx + 1, cz + 1)[which]},
                    Math.floorMod(x, CELL) / (double) CELL, Math.floorMod(z, CELL) / (double) CELL);
        }

        /** As {@link Cut} leaves the land; half a block less, as its top block's middle lies under its top. */
        @Override
        public double high(int x, int z) {
            double there = read(2, x, z);
            double ledge = there <= 0 ? 0 : Math.min(LEDGE * there, Cut.BEGINS * (1 - there) + step(x, z, read(3, x, z), there));
            return 70 + read(0, x, z) + ledge - 0.5;
        }

        @Override
        public double roll(int x, int z) {
            return read(1, x, z);
        }

        @Override
        public boolean steppe(double x, double z) {
            return Drylands.intoSteppe(climate, (int) Math.floor(x), (int) Math.floor(z)) > 0;
        }
    }

    /** The climb over one chunk and a block round it. */
    public static final class Columns {
        /** No climb here. */
        public static final Columns NONE = new Columns(0, 0);
        private static final int POINTS = 7;
        private final int x0, z0;
        private final double[] up = new double[POINTS * POINTS], ledged = new double[POINTS * POINTS];
        private boolean any;

        private Columns(int x0, int z0) {
            this.x0 = x0 - CELL;
            this.z0 = z0 - CELL;
        }

        /** Over the chunk whose first block is {@code x0, z0}. */
        public static Columns of(RandomState random, int x0, int z0) {
            Cut cut = off || FlatSavanna.wholeWorld() ? null : Highland.of(random).cut;
            if (cut == null) {
                return NONE;
            }
            Columns out = new Columns(x0, z0);
            for (int i = 0; i < POINTS * POINTS; i++) {
                DensityFunction.FunctionContext at = spot(out.x0 + i / POINTS * CELL, out.z0 + i % POINTS * CELL);
                out.up[i] = cut.up.compute(at);
                out.ledged[i] = out.up[i] <= 0 ? 0 : cut.ledged.compute(at);
                out.any |= out.up[i] > 0;
            }
            return out.any ? out : NONE;
        }

        private double read(double[] from, int x, int z) {
            int dx = x - x0, dz = z - z0, i = dx / CELL * POINTS + dz / CELL;
            return Cut.between(new double[] {from[i], from[i + 1], from[i + POINTS], from[i + POINTS + 1]}, dx % CELL / (double) CELL, dz % CELL / (double) CELL);
        }

        /** How many blocks the land stands over the plain here, its ledges left out. */
        public double up(int x, int z) {
            return any ? read(up, x, z) : 0;
        }

        private double step(int x, int z) {
            return Highland.step(x, z, read(up, x, z), read(ledged, x, z));
        }

        /** Whether a spot of the chunk is a ledge's lip: the land drops more than a block and a half beside it. */
        public boolean lip(int x, int z) {
            if (!any) {
                return false;
            }
            double here = step(x, z);
            return here > 0 && here - Math.min(Math.min(step(x + 1, z), step(x - 1, z)), Math.min(step(x, z + 1), step(x, z - 1))) > LEDGE;
        }
    }
}
