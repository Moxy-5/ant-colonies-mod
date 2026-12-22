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
 * The highland (the user, 2026-12-17: "gradually raise it higher"; {@code docs/plans/highland.md}; made over for whole steppes,
 * {@code docs/plans/whole-steppes.md}, step 2): the land leans up to each rocky steppe from about 200 blocks out in the land
 * before it, hardly seen, and climbs on inside it in granite shelves to about 32 at its top.
 *
 * <p>Where the steppes are and how high their hills stand is {@link Steppes}'s to say. Here are the shelves ({@link #shelves};
 * the page's, {@code tools/drylands/steppe_land/steppe.js}, held to it by {@code HighlandTest}) and the three land functions of
 * the data ({@code tools/flat_savannas/flat_highland.py}), so everything that asks for the ground before a chunk is made
 * (kopjes, trees, herds) is told the true height: {@link Rise}; {@link Raise}, which lifts the land; and {@link Cut}, which
 * cuts the shelves into it block by block. All of it is worked out from the world's climate and the place alone, so it is the
 * same whichever chunk comes first.
 */
public final class Highland {
    /** How high a typical big steppe stands, in blocks (the user looked at 32 on the page). */
    public static final double UP = 32;
    /** No land stands higher than this over the plain. */
    static final double MOST = 48;
    /** How far the steppe's land is lifted over its hill, to cut the shelves from: they stand up to this far over it, and more below. */
    static final double LEDGE = 1.6;
    /** A shelf's height. */
    private static final double SHELF = 3;
    /** How much of the page's gentle roll the steppe's land has. */
    private static final double ROLL = 0.8;
    /** The land's shape is blurred by Minecraft between points this far apart. */
    private static final int CELL = 4;

    /** True while the running world is Amplified: its land is another recipe, which this leaves alone. */
    private static volatile boolean off;

    private Highland() {
    }

    static void setOff(boolean amplified) {
        off = amplified;
    }

    static boolean off() {
        return off;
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

    /** The gentle roll of the land up here, in blocks. */
    static double swell(double x, double z) {
        return (fbm(x * 0.012, z * 0.012, 29) - 0.5) * 4.4 + (noise(x * 0.035, z * 0.035, 43) - 0.5) * 1.5;
    }

    /**
     * How far a spot of a steppe stands over (or under) its even hill, in blocks: the climb comes in granite shelves three high,
     * and a first low shelf stands just inside the edge. {@code up}: the hill there; {@code into}: blocks inside the steppe.
     * Never more than {@link #LEDGE} over the hill.
     */
    static double shelves(int x, int z, double up, double into) {
        if (into < 0) {
            return 0;
        }
        double v = up + (noise(x * 0.05, z * 0.05, 141) - 0.5) * 5 + (noise(x * 0.016, z * 0.016, 142) - 0.5) * 5, k = Math.floor(v / SHELF), f = v / SHELF - k;
        double there = smooth(0.34, 0.50, noise(x * 0.019, z * 0.019, 143)) * smooth(4, 34, into);
        double rim = 1.4 * smooth(9, 15, into + (noise(x * 0.07, z * 0.07, 144) - 0.5) * 22) * smooth(60, 25, into); // the first low shelf, at the edge
        return there * (k * SHELF + SHELF * smooth(0.76, 1, f) - v) + rim;
    }

    /** Whether a spot of a steppe is the face of one of its shelves (where the granite shows). */
    static boolean face(int x, int z, double up, double into) {
        if (into < 4) {
            return false;
        }
        double v = up + (noise(x * 0.05, z * 0.05, 141) - 0.5) * 5 + (noise(x * 0.016, z * 0.016, 142) - 0.5) * 5, f = v / SHELF - Math.floor(v / SHELF);
        return f > 0.72 && smooth(0.34, 0.50, noise(x * 0.019, z * 0.019, 143)) * smooth(4, 34, into) > 0.35;
    }

    // ---------------------------------------------------------------- the land's functions

    private static DensityFunction.FunctionContext spot(int x, int z) {
        return new DensityFunction.SinglePointContext(x, 0, z);
    }

    /** {@code antcolonies:highland_rise}: how many blocks the steppes' hills stand over the plain ({@link Steppes#hill}). None in a single-biome savanna world. */
    public record Rise(DensityFunction steppes) implements DensityFunction.SimpleFunction {
        static final KeyDispatchDataCodec<Rise> CODEC = KeyDispatchDataCodec.of(
                DensityFunction.HOLDER_HELPER_CODEC.fieldOf("steppes").xmap(Rise::new, Rise::steppes));

        @Override
        public double compute(FunctionContext context) {
            Steppes world = FlatSavanna.wholeWorld() || off ? null : Steppes.of(steppes);
            return world == null ? 0 : Math.min(MOST, world.hill(context.blockX(), context.blockZ()));
        }

        @Override
        public DensityFunction mapAll(Visitor visitor) {
            return visitor.apply(new Rise(steppes.mapAll(visitor)));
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
            return (rise + (there <= 0 ? 0 : there * (LEDGE + ROLL * swell(context.blockX(), context.blockZ())))) / 128;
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

    /** What the shelves are cut from at one corner of Minecraft's cells: the land's top (blocks), the hill, how far it is the steppe's (0 to 1), blocks inside. */
    interface Corners {
        double[] at(int cx, int cz);

        /** Only how far it is the steppe's (the quick look: nearly all the world is not). */
        double there(int cx, int cz);
    }

    /** No ground to cut here: more than any part of the land's shape comes to. */
    private static final double OPEN = 64;
    /** How far over the land the cut still lies where the steppe has only begun. */
    private static final double BEGINS = 8;
    /** How far round a column its shelves are looked at, so the ground never steps more than a block at a time. */
    private static final int ROUND = 4;

    static double between(double[] c, double fx, double fz) {
        return (c[0] * (1 - fx) + c[2] * fx) * (1 - fz) + (c[1] * (1 - fx) + c[3] * fx) * fz;
    }

    /**
     * The ground's height over the 16 columns of one of Minecraft's cells, its shelves cut; {@link #OPEN} where nothing is cut.
     * A shelf's face is eased so no column stands more than a block over one beside it (the page's last pass): each is as high as
     * its shelf says, and no higher than any column near it plus the steps to it.
     */
    static double[] tops(Corners corners, int cx, int cz) {
        double[] out = new double[CELL * CELL];
        java.util.Arrays.fill(out, OPEN);
        double[][] own = cell(corners, cx, cz);
        if (own == null) {
            return out;
        }
        int wide = CELL + 2 * ROUND;
        double[] raw = new double[wide * wide];
        java.util.Arrays.fill(raw, OPEN);
        for (int a = -1; a <= 1; a++) {
            for (int b = -1; b <= 1; b++) {
                double[][] c = a == 0 && b == 0 ? own : cell(corners, cx + a, cz + b);
                if (c == null) {
                    continue;
                }
                for (int i = 0; i < CELL * CELL; i++) {
                    int dx = a * CELL + i / CELL, dz = b * CELL + i % CELL;
                    double fx = (i / CELL) / (double) CELL, fz = (i % CELL) / (double) CELL, there = between(c[2], fx, fz);
                    if (there > 0) {
                        raw[(dx + ROUND) * wide + dz + ROUND] = between(c[0], fx, fz) - LEDGE * there + BEGINS * (1 - there)
                                + shelves((cx + a) * CELL + i / CELL, (cz + b) * CELL + i % CELL, between(c[1], fx, fz), between(c[3], fx, fz));
                    }
                }
            }
        }
        for (int i = 0; i < out.length; i++) {
            int px = i / CELL + ROUND, pz = i % CELL + ROUND;
            double top = raw[px * wide + pz];
            for (int dx = -ROUND; top != OPEN && dx <= ROUND; dx++) {
                for (int dz = Math.abs(dx) - ROUND; dz <= ROUND - Math.abs(dx); dz++) {
                    double there = raw[(px + dx) * wide + pz + dz];
                    if (there != OPEN) {
                        top = Math.min(top, there + Math.abs(dx) + Math.abs(dz));
                    }
                }
            }
            out[i] = top;
        }
        return out;
    }

    /** A cell's four corners turned into its four numbers' corners; null where none of it is the steppe's. */
    private static double[] @Nullable [] cell(Corners corners, int cx, int cz) {
        boolean any = false;
        for (int i = 0; i < 4 && !any; i++) {
            any = corners.there(cx + (i >> 1), cz + (i & 1)) > 0;
        }
        if (!any) {
            return null;
        }
        double[][] c = new double[4][4];
        for (int i = 0; i < 4; i++) {
            double[] at = corners.at(cx + (i >> 1), cz + (i & 1));
            for (int k = 0; k < 4; k++) {
                c[k][i] = at[k];
            }
        }
        return c;
    }

    /**
     * {@code antcolonies:highland_cut}: under 0 (air) over the steppe's ground, so its shelves are cut sharp. The ground is
     * worked out from the land's own height, so it goes wherever that goes; where the steppe begins the cut comes down from
     * above over the same stretch, so no seam shows. Anywhere else it never cuts.
     */
    public static final class Cut implements DensityFunction.SimpleFunction {
        static final KeyDispatchDataCodec<Cut> CODEC = KeyDispatchDataCodec.of(RecordCodecBuilder.mapCodec(i -> i.group(
                DensityFunction.HOLDER_HELPER_CODEC.fieldOf("offset").forGetter(c -> c.offset),
                DensityFunction.HOLDER_HELPER_CODEC.fieldOf("up").forGetter(c -> c.up),
                DensityFunction.HOLDER_HELPER_CODEC.fieldOf("ledged").forGetter(c -> c.ledged),
                DensityFunction.HOLDER_HELPER_CODEC.fieldOf("steppes").forGetter(c -> c.into),
                DensityFunction.HOLDER_HELPER_CODEC.fieldOf("offset_large").forGetter(c -> c.offsetLarge),
                DensityFunction.HOLDER_HELPER_CODEC.fieldOf("up_large").forGetter(c -> c.upLarge),
                DensityFunction.HOLDER_HELPER_CODEC.fieldOf("ledged_large").forGetter(c -> c.ledgedLarge),
                DensityFunction.HOLDER_HELPER_CODEC.fieldOf("steppes_large").forGetter(c -> c.intoLarge))
                .apply(i, (o, u, l, s, ol, ul, ll, sl) -> new Cut(o, u, l, s, ol, ul, ll, sl, 0))));
        /** How fast the land turns from rock to air, about as Minecraft's own does, so a structure's ground still fits itself to it. */
        private static final double STEEP = 0.1;

        private final DensityFunction offset, up, ledged, into, offsetLarge, upLarge, ledgedLarge, intoLarge;
        /** 0 as read from the data, 1 with a world's noises, 2 wired into one chunk's making (one thread's own: it remembers). */
        private final int wired;
        private final @Nullable Long2ObjectOpenHashMap<double[]> cells, corners;
        private long lastKey = Long.MIN_VALUE;
        private double @Nullable [] last;
        private final Corners asked;
        private final ThreadLocal<Object[]> lastAsked = ThreadLocal.withInitial(() -> new Object[2]);

        private Cut(DensityFunction offset, DensityFunction up, DensityFunction ledged, DensityFunction into, DensityFunction offsetLarge, DensityFunction upLarge,
                DensityFunction ledgedLarge, DensityFunction intoLarge, int wired) {
            this.offset = offset;
            this.up = up;
            this.ledged = ledged;
            this.into = into;
            this.offsetLarge = offsetLarge;
            this.upLarge = upLarge;
            this.ledgedLarge = ledgedLarge;
            this.intoLarge = intoLarge;
            this.wired = wired;
            this.cells = wired == 2 ? new Long2ObjectOpenHashMap<>() : null;
            this.corners = wired == 2 ? new Long2ObjectOpenHashMap<>() : null;
            this.asked = asked();
        }

        /** This cut for many threads to ask: it remembers nothing. */
        Cut shared() {
            return new Cut(offset, up, ledged, into, offset, up, ledged, into, 1);
        }

        /** One corner's numbers, straight from the land ({@link Corners}). */
        private double[] corner(int cx, int cz) {
            FunctionContext at = spot(cx * CELL, cz * CELL);
            return new double[] {128 + 128 * offset.compute(at), up.compute(at), Math.max(0, ledged.compute(at)), into.compute(at)};
        }

        /** Asked afresh every time (many threads), or remembered for the one chunk being made. */
        private Corners asked() {
            return corners == null ? new Corners() {
                @Override
                public double[] at(int cx, int cz) {
                    return corner(cx, cz);
                }

                @Override
                public double there(int cx, int cz) {
                    return ledged.compute(spot(cx * CELL, cz * CELL));
                }
            } : new Corners() {
                @Override
                public double[] at(int cx, int cz) {
                    long key = (long) cx << 32 | cz & 0xFFFFFFFFL;
                    double[] c = corners.get(key);
                    if (c == null) {
                        corners.put(key, c = corner(cx, cz));
                    }
                    return c;
                }

                @Override
                public double there(int cx, int cz) {
                    double[] c = corners.get((long) cx << 32 | cz & 0xFFFFFFFFL);
                    return c != null ? c[2] : ledged.compute(spot(cx * CELL, cz * CELL));
                }
            };
        }

        @Override
        public double compute(FunctionContext context) {
            if (off || wired == 0) {
                return OPEN;
            }
            int x = context.blockX(), z = context.blockZ(), cx = Math.floorDiv(x, CELL), cz = Math.floorDiv(z, CELL);
            double[] tops;
            if (cells == null) { // (asked by many threads: each remembers the cell it asked last, as a column is asked block by block)
                long key = (long) cx << 32 | cz & 0xFFFFFFFFL;
                Object[] kept = lastAsked.get();
                if (kept[0] == null || (Long) kept[0] != key) {
                    kept[1] = tops(asked, cx, cz);
                    kept[0] = key;
                }
                tops = (double[]) kept[1];
            } else {
                long key = (long) cx << 32 | cz & 0xFFFFFFFFL;
                if (key != lastKey || last == null) {
                    last = cells.get(key);
                    if (last == null) {
                        cells.put(key, last = tops(asked, cx, cz));
                    }
                    lastKey = key;
                }
                tops = last;
            }
            double top = tops[(x - cx * CELL) * CELL + z - cz * CELL];
            return top == OPEN ? OPEN : Math.min(OPEN, (top - context.blockY()) * STEEP);
        }

        /** Wired with the running world's size alone (as {@link Drylands.RiversEnd}). */
        @Override
        public DensityFunction mapAll(Visitor visitor) {
            boolean large = wired == 0 && Drylands.largeWorld();
            DensityFunction o = (large ? offsetLarge : offset).mapAll(visitor), u = (large ? upLarge : up).mapAll(visitor), l = (large ? ledgedLarge : ledged).mapAll(visitor),
                    s = (large ? intoLarge : into).mapAll(visitor);
            return visitor.apply(new Cut(o, u, l, s, o, u, l, s, Math.min(2, wired + 1)));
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
                        cuts[0] = cut.shared();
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

    /**
     * One number for a square of the land, for the big memories by square: its bits well mixed, no two squares alike. (Plain,
     * Java files x and z together under x ^ z: a whole diagonal of squares in one drawer, 65,000 of them in some 500.)
     */
    static long key(int x, int z) {
        return it.unimi.dsi.fastutil.HashCommon.mix((long) x << 32 | z & 0xFFFFFFFFL);
    }

    /** What the highland's rivers read of the running world. */
    private static final class Running implements HighlandRivers.Land {
        /** Corners and cells of Minecraft's kept before all are let go. */
        private static final int CORNERS = 1 << 16;
        private final Cut cut;
        private final Rise rise;
        private final DensityFunction river, dryness;
        private final Climate.Sampler climate;
        private final @Nullable Steppes steppes;
        /** By a cell's corner: what the shelves are cut from ({@link Corners}). By a cell: its ground ({@link Highland#tops}). */
        private final Map<Long, double[]> corners = new ConcurrentHashMap<>(), cells = new ConcurrentHashMap<>();

        Running(Cut cut, Rise rise, DensityFunction river, DensityFunction dryness, Climate.Sampler climate) {
            this.cut = cut;
            this.rise = rise;
            this.river = river;
            this.dryness = dryness;
            this.climate = climate;
            this.steppes = Steppes.of(climate);
        }

        private final Corners asCorners = new Corners() {
            @Override
            public double[] at(int cx, int cz) {
                return corner(cx, cz);
            }

            @Override
            public double there(int cx, int cz) {
                return corner(cx, cz)[2];
            }
        };

        /** {@link Corners}, and after them the land's top whether or not it is the steppe's, and the roll in it. */
        private double[] corner(int cx, int cz) {
            long key = key(cx, cz);
            double[] kept = corners.get(key);
            if (kept == null) {
                DensityFunction.FunctionContext at = spot(cx * CELL, cz * CELL);
                double up = cut.up.compute(at), there = up <= 0 ? 0 : Math.max(0, cut.ledged.compute(at)), top = 128 + 128 * cut.offset.compute(at);
                kept = new double[] {top, up, there, there <= 0 ? 0 : cut.into.compute(at), top, there <= 0 ? 0 : there * ROLL * swell(cx * CELL, cz * CELL)};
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
            double[] c = corner(Math.floorDiv(x, CELL), Math.floorDiv(z, CELL));
            return c[4] - 70 - c[2] * LEDGE - c[5];
        }

        @Override
        public boolean here(double x, double z) { // (only the lakes are looked for along the line now: well inside a steppe)
            Steppes steppes = steppes();
            return steppes != null && steppes.into((int) Math.floor(x), (int) Math.floor(z)) > 40;
        }

        @Override
        public @Nullable Steppes steppes() {
            return steppes;
        }

        @Override
        public boolean valley(double x, double z) {
            return dryness.compute(spot((int) Math.floor(x), (int) Math.floor(z))) < 0.9;
        }

        @Override
        public boolean any(int x0, int z0, int side) {
            for (int dx = 0; dx <= side; dx += 32) {
                for (int dz = 0; dz <= side; dz += 32) {
                    if (rise.compute(spot(x0 + dx, z0 + dz)) > 0.5) {
                        return true;
                    }
                }
            }
            return false;
        }

        private double read(int which, int x, int z) {
            int cx = Math.floorDiv(x, CELL), cz = Math.floorDiv(z, CELL);
            return between(new double[] {corner(cx, cz)[which], corner(cx, cz + 1)[which], corner(cx + 1, cz)[which], corner(cx + 1, cz + 1)[which]},
                    Math.floorMod(x, CELL) / (double) CELL, Math.floorMod(z, CELL) / (double) CELL);
        }

        /** As {@link Cut} leaves the land; half a block less, as its top block's middle lies under its top. */
        @Override
        public double high(int x, int z) {
            int cx = Math.floorDiv(x, CELL), cz = Math.floorDiv(z, CELL);
            long key = key(cx, cz);
            double[] tops = cells.get(key);
            if (tops == null) {
                if (cells.size() > CORNERS) {
                    cells.clear();
                }
                cells.put(key, tops = tops(asCorners, cx, cz));
            }
            double top = tops[(x - cx * CELL) * CELL + z - cz * CELL], land = read(4, x, z);
            return (top == OPEN ? land : Math.min(land, top)) - read(5, x, z) - 0.5; // (OPEN: no shelf is cut here, the land is as it lies)
        }

        @Override
        public double roll(int x, int z) {
            return read(5, x, z);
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
        private final double[] up = new double[POINTS * POINTS], into = new double[POINTS * POINTS];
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
                out.into[i] = out.up[i] <= 0 ? -1 : cut.into.compute(at);
                out.any |= out.up[i] > 0;
            }
            return out.any ? out : NONE;
        }

        private double read(double[] from, int x, int z) {
            int dx = x - x0, dz = z - z0, i = dx / CELL * POINTS + dz / CELL;
            return between(new double[] {from[i], from[i + 1], from[i + POINTS], from[i + POINTS + 1]}, dx % CELL / (double) CELL, dz % CELL / (double) CELL);
        }

        /** How many blocks the land stands over the plain here, its shelves left out. */
        public double up(int x, int z) {
            return any ? read(up, x, z) : 0;
        }

        /** Whether a spot of the chunk is the face of a granite shelf. */
        public boolean lip(int x, int z) {
            return any && face(x, z, read(up, x, z), read(into, x, z));
        }
    }
}
