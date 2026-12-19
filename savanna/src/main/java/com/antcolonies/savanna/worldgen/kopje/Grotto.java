package com.antcolonies.savanna.worldgen.kopje;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;

import org.jetbrains.annotations.Nullable;

import it.unimi.dsi.fastutil.longs.Long2ByteOpenHashMap;
import it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongArrayList;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongSet;
import net.minecraft.core.BlockPos;

/**
 * A grotto in a hero kopje ({@code docs/plans/rocky-steppe.md}, step 5; Neon's card: a vaulted chamber 6 to 12 deep, 1 or 2 skylight
 * cracks, a seep pool). Numbers only, on the kopje's own grid. Neon gave its shape only in words, so it is made the kopje's own way:
 * one more hollow, an egg with squared sides as the page's lumps are, its floor the kopje's foot, sunk into the rock from one side so
 * that only its front breaks out of the face. Where it breaks out is its mouth.
 *
 * <p>Real: the shelters of Matobo and the Serengeti kopjes are hollows weathered into the granite under its domes, lit from their mouths,
 * with water seeping out of the joints; figs root above them for that water. The rest is the game's: a skylight always, straight down onto the
 * pool (Neon's sunbeam, and a player falling through it lands in water), and a second one only where the floor would be dark enough for a
 * monster to spawn by day ({@link #LIT}).
 */
public final class Grotto {
    /**
     * The share of hero kopjes picked for one (Neon's card: about one in two have one). A sentinel's foot is thin rock round the den under its prow
     * and few fit, so a little over a half are picked.
     */
    static final double SHARE = 0.65;
    /** The sky light a floor needs by day so no monster spawns on it: Minecraft spawns one only where it is 7 or less. */
    public static final int LIT = 8;
    /**
     * The egg: its length, half its width, its height (blocks), and how square its sides are (the page's lumps: 2.3 to 2.6). Wide and high since
     * whole steppes ({@code docs/plans/whole-steppes.md}, step 4; {@code tools/drylands/steppe_land/openings.js}): a dark mouth 6 to 9 across,
     * seen from the plain.
     */
    private static final double[] LENGTH = {9, 11, 13}, WIDTH = {3.1, 3.8, 4.6}, HIGH = {5.4, 4.6};
    private static final double SQUARE = 2.4, ROUGH = 0.12;
    /** How many of the smallest sizes are tried where its own does not fit. */
    private static final int SMALL = 4;
    /** How much of a floor must lie under rock, how far in it must reach on foot, how many holes off its mouth it may have. */
    private static final int ROOFED = 20, DEEP = 5, LEAKS = 10;
    /** How much of its mouth must show from the plain before it: the open lines, of 13 across and 5 high, from 7 blocks out to 2 blocks in. */
    private static final int SEEN = 9;
    /** The most skylights, and the longest one through the rock. */
    private static final int SHAFTS = 2, SHAFT_MOST = 12;

    /** The side its mouth opens to ({@link KopjeShape#WAYS}). */
    public final int way;
    /** The cells carved out of the rock, its skylights' shafts too. */
    final LongOpenHashSet hollow;
    /** Its floor: the columns (y 0) of its open cells at the kopje's foot, each with how far it lies in from the mouth on foot. */
    final Long2IntOpenHashMap floor;
    /** The floor cells a player walks in by. */
    final LongOpenHashSet mouth;
    /** Its pool's columns (sunk one block into the floor) and its skylights' columns. */
    final LongOpenHashSet pool, shafts;
    /** How far in it reaches on foot, in blocks. */
    public final int deep;

    private Grotto(int way, LongOpenHashSet hollow, Long2IntOpenHashMap floor, LongOpenHashSet mouth, int deep) {
        this.way = way;
        this.hollow = hollow;
        this.floor = floor;
        this.mouth = mouth;
        this.deep = deep;
        pool = new LongOpenHashSet();
        shafts = new LongOpenHashSet();
    }

    public boolean hollow(int x, int y, int z) {
        return hollow.contains(BlockPos.asLong(x, y, z));
    }

    public boolean floor(int x, int z) {
        return floor.containsKey(BlockPos.asLong(x, 0, z));
    }

    public boolean pool(int x, int z) {
        return pool.contains(BlockPos.asLong(x, 0, z));
    }

    public boolean shaft(int x, int z) {
        return shafts.contains(BlockPos.asLong(x, 0, z));
    }

    /** The floor columns at its mouth (y 0). */
    public LongSet mouth() {
        return mouth;
    }

    /** How far in from its mouth a floor cell lies on foot (0 at the mouth), or -1. */
    public int in(int x, int z) {
        return floor.getOrDefault(BlockPos.asLong(x, 0, z), -1);
    }

    /** The columns of its floor ({@code BlockPos.asLong(x, 0, z)}). */
    public LongSet floor() {
        return floor.keySet();
    }

    /**
     * Where a column lies before its mouth: how far out from its outermost mouth column (0: the first outside) and how far to the side of
     * the mouth's middle; null well behind the mouth's line.
     */
    public int @Nullable [] before(int x, int z) {
        int[] out = KopjeShape.WAYS[way];
        if (front == Integer.MIN_VALUE) {
            long across = 0;
            for (long m : mouth) {
                front = Math.max(front, BlockPos.getX(m) * out[0] + BlockPos.getZ(m) * out[1]);
                across += BlockPos.getX(m) * out[1] - BlockPos.getZ(m) * out[0];
            }
            middle = (int) Math.round((double) across / mouth.size());
        }
        int e = x * out[0] + z * out[1] - front - 1;
        // (a ragged face: a mouth column may lie a little behind the outermost one, and the land before it is levelled as well)
        return e < -BEHIND ? null : new int[] {Math.max(0, e), x * out[1] - z * out[0] - middle};
    }

    private int front = Integer.MIN_VALUE, middle;
    private static final int BEHIND = 6;

    // ---------------------------------------------------------------- where it goes

    /** A try: the cells it would change (to air, or to a slab of rock on its head) and how good it is. */
    private record Try(int way, Long2ByteOpenHashMap carved, Long2IntOpenHashMap floor, LongOpenHashSet mouth, int deep, double good) {
    }

    /** Carves a grotto into a kopje, if its seed gives it one and one fits; null if not. */
    static @Nullable Grotto carve(Kopje k) {
        int seed = k.pick.seed();
        if (!k.pick.kind().hero || KopjeShape.hash2(5, 501, seed) >= SHARE) {
            return null;
        }
        // its own size first, then the smallest few: the first that fits anywhere
        List<double[]> sizes = new ArrayList<>();
        for (double high : HIGH) {
            for (double len : LENGTH) {
                for (double wide : WIDTH) {
                    sizes.add(new double[] {len, wide, high});
                }
            }
        }
        double[] own = sizes.remove((int) (sizes.size() / 2 * KopjeShape.hash2(6, 501, seed))); // (one of the taller ones)
        sizes.sort(java.util.Comparator.comparingDouble((double[] a) -> a[0] * a[1] * a[2]));
        sizes = new ArrayList<>(sizes.subList(0, SMALL));
        sizes.add(0, own);
        int[] before = light(k, null);
        Try best = null;
        for (int i = 0; i < sizes.size() && best == null; i++) {
            double[] size = sizes.get(i);
            for (int w = 0; w < 4; w++) {
                for (int s = -6; s <= 6; s++) {
                    Try t = attempt(k, before, w, s, size[0], size[1], size[2]);
                    if (t != null && (best == null || t.good() > best.good())) {
                        best = t;
                    }
                }
            }
        }
        if (best == null) {
            return null;
        }
        LongOpenHashSet hollow = new LongOpenHashSet();
        for (var c : best.carved().long2ByteEntrySet()) {
            long at = c.getLongKey();
            int x = BlockPos.getX(at), y = BlockPos.getY(at), z = BlockPos.getZ(at);
            k.carve(x, y, z, c.getByteValue(), KopjeShape.DARK);
            if (c.getByteValue() == KopjeShape.AIR) {
                hollow.add(at);
            }
        }
        return new Grotto(best.way(), hollow, best.floor(), best.mouth(), best.deep());
    }

    /** For measuring only: why tries fail. */
    static java.util.Map<String, Integer> why;

    private static <T> T no(String reason) {
        if (why != null) {
            why.merge(reason, 1, Integer::sum);
        }
        return null;
    }

    private static @Nullable Try attempt(Kopje k, int[] before, int w, int s, double len, double wide, double high) {
        int ix = -KopjeShape.WAYS[w][0], iz = -KopjeShape.WAYS[w][1], lx = -iz, lz = ix; // in, and across
        // the face: walking in along the line, the first column of whole rock two blocks high
        double face = Double.NaN;
        for (int u = -k.half; u < k.half; u++) {
            int x = s * lx + u * ix, z = s * lz + u * iz;
            if (k.at(x, 0, z) == KopjeShape.FULL && k.at(x, 1, z) == KopjeShape.FULL) {
                face = (x + 0.5) * ix + (z + 0.5) * iz;
                break;
            }
        }
        if (Double.isNaN(face)) {
            return no("no face");
        }
        int seed = k.pick.seed();
        double a = len / 2, middle = face - 1.5 + a, across = s + 0.5 * (lx + lz);
        Long2ByteOpenHashMap carved = new Long2ByteOpenHashMap();
        int reach = (int) Math.ceil(a + wide) + 2;
        double cx = middle * ix + across * lx, cz = middle * iz + across * lz; // (the egg's middle; the axes are the grid's own)
        int x0 = Math.max(-k.half, (int) Math.floor(cx - reach)), x1 = Math.min(k.half - 1, (int) Math.ceil(cx + reach));
        int z0 = Math.max(-k.half, (int) Math.floor(cz - reach)), z1 = Math.min(k.half - 1, (int) Math.ceil(cz + reach));
        for (int x = x0; x <= x1; x++) {
            for (int z = z0; z <= z1; z++) {
                double u = (x + 0.5) * ix + (z + 0.5) * iz - middle, v = (x + 0.5) * lx + (z + 0.5) * lz - across;
                if (Math.abs(u) > reach || Math.abs(v) > reach) {
                    continue;
                }
                if (!inside(u, v, 0.25, a, wide, high, 1 + ROUGH)) {
                    continue; // (however rough, not this far out)
                }
                for (int y = 0; y < k.tall; y++) {
                    double rough = 1 + ROUGH * 2 * (KopjeShape.fbm2(x * 0.45 + y * 0.31, z * 0.45 - y * 0.23, seed + 505) - 0.5);
                    boolean foot = inside(u, v, y + 0.25, a, wide, high, rough), head = inside(u, v, y + 0.75, a, wide, high, rough);
                    if (!foot) {
                        break; // (the egg narrows upward)
                    }
                    byte was = k.at(x, y, z);
                    if (was == KopjeShape.SOIL || was == KopjeShape.WATER || k.at(x, y + 1, z) == KopjeShape.WATER || k.at(x, y + 1, z) == KopjeShape.SOIL) { // (nor is a pocket's soil left hanging as a roof)
                        return no("pocket or pool"); // a pocket or a pool is never broken into
                    }
                    if (was == KopjeShape.AIR) {
                        continue;
                    }
                    carved.put(BlockPos.asLong(x, y, z), head || was != KopjeShape.FULL ? KopjeShape.AIR : KopjeShape.TOP_SLAB);
                }
            }
        }
        // its floor and its mouth
        Long2IntOpenHashMap floor = new Long2IntOpenHashMap();
        LongOpenHashSet mouth = new LongOpenHashSet();
        ArrayDeque<long[]> next = new ArrayDeque<>();
        for (var c : carved.long2ByteEntrySet()) {
            long at = c.getLongKey();
            int x = BlockPos.getX(at), z = BlockPos.getZ(at);
            if (BlockPos.getY(at) != 0 || c.getByteValue() != KopjeShape.AIR || !open(k, carved, x, 1, z)) {
                continue;
            }
            for (int[] d : KopjeShape.WAYS) {
                int nx = x + d[0], nz = z + d[1];
                long n = BlockPos.asLong(nx, 0, nz);
                if (!carved.containsKey(n) && k.at(nx, 0, nz) == KopjeShape.AIR && k.at(nx, 1, nz) == KopjeShape.AIR && at(k, before, nx, 0, nz) > 0) {
                    mouth.add(at);
                    break;
                }
            }
        }
        if (mouth.isEmpty()) {
            return no("no mouth");
        }
        mouth.forEach((long m) -> next.add(new long[] {m, 0}));
        mouth.forEach((long m) -> floor.put(m, 0));
        int deep = 0;
        while (!next.isEmpty()) {
            long[] at = next.poll();
            int x = BlockPos.getX(at[0]), z = BlockPos.getZ(at[0]);
            deep = Math.max(deep, (int) at[1]);
            for (int[] d : KopjeShape.WAYS) {
                long n = BlockPos.asLong(x + d[0], 0, z + d[1]);
                if (!floor.containsKey(n) && carved.get(n) == KopjeShape.AIR && carved.containsKey(n) && open(k, carved, x + d[0], 1, z + d[1])) {
                    floor.put(n, (int) at[1] + 1);
                    next.add(new long[] {n, at[1] + 1});
                }
            }
        }
        // how much lies under rock, and holes out of it anywhere but its mouth
        int roofed = 0, leaks = 0;
        for (long f : floor.keySet()) {
            int x = BlockPos.getX(f), z = BlockPos.getZ(f);
            for (int y = 1; y < k.tall; y++) {
                if (!open(k, carved, x, y, z)) {
                    roofed++;
                    break;
                }
            }
        }
        for (var c : carved.long2ByteEntrySet()) {
            if (c.getByteValue() != KopjeShape.AIR) {
                continue;
            }
            long at = c.getLongKey();
            int x = BlockPos.getX(at), y = BlockPos.getY(at), z = BlockPos.getZ(at);
            double u = (x + 0.5) * ix + (z + 0.5) * iz - face;
            if (u <= 1.0) {
                continue; // (its mouth)
            }
            int[][] round = {{1, 0, 0}, {-1, 0, 0}, {0, 0, 1}, {0, 0, -1}, {0, 1, 0}};
            for (int[] d : round) {
                int nx = x + d[0], ny = y + d[1], nz = z + d[2];
                if (ny >= k.tall || !carved.containsKey(BlockPos.asLong(nx, ny, nz)) && k.at(nx, ny, nz) == KopjeShape.AIR && at(k, before, nx, ny, nz) > 0) {
                    leaks++;
                }
            }
        }
        if (roofed < ROOFED || deep < DEEP || leaks > LEAKS) {
            return no(leaks > LEAKS ? "leaks" : roofed < ROOFED ? "roofed" : "deep");
        }
        // what of it shows from the plain before it
        int seen = 0, u0 = (int) Math.round(face - .5 * (ix + iz));
        for (int v = -6; v <= 6; v++) {
            for (int y = 0; y < 5; y++) {
                boolean clear = true;
                for (int o = 2; o > -8 && clear; o--) {
                    clear = open(k, carved, (s + v) * lx + (u0 + o) * ix, y, (s + v) * lz + (u0 + o) * iz);
                }
                seen += clear ? 1 : 0;
            }
        }
        if (seen < SEEN) {
            return no("hidden");
        }
        double good = roofed + 4 * Math.min(deep, 10) + 3 * seen - 5 * leaks + 4 * KopjeShape.hash2(w * 31 + s, 502, seed);
        return new Try(w, carved, floor, mouth, deep, good);
    }

    private static boolean inside(double u, double v, double y, double a, double wide, double high, double rough) {
        return Math.pow(Math.abs(u / a), SQUARE) + Math.pow(Math.abs(v / wide), SQUARE) + Math.pow(y / high, SQUARE) <= rough;
    }

    /** Air with the carving made. */
    private static boolean open(Kopje k, Long2ByteOpenHashMap carved, int x, int y, int z) {
        long at = BlockPos.asLong(x, y, z);
        return carved.containsKey(at) ? carved.get(at) == KopjeShape.AIR : k.at(x, y, z) == KopjeShape.AIR;
    }

    // ---------------------------------------------------------------- its light

    /**
     * Sky light by day through a kopje's grid, as Minecraft spreads it: full straight down every open column, one less a step every other way.
     * Every piece of rock stops it, slabs and stairs too (Minecraft lets a little past those, so the game's is never darker); {@code open}: cells taken as open
     * besides the grid's own air.
     */
    static int[] light(Kopje k, @Nullable LongSet open) {
        int wide = 2 * k.half;
        int[] out = new int[wide * wide * k.tall];
        ArrayDeque<Integer> next = new ArrayDeque<>();
        for (int x = -k.half; x < k.half; x++) {
            for (int z = -k.half; z < k.half; z++) {
                for (int y = k.tall - 1; y >= 0 && clear(k, open, x, y, z); y--) {
                    out[cell(k, x, y, z)] = 15;
                    next.add(cell(k, x, y, z));
                }
            }
        }
        int[][] round = {{1, 0, 0}, {-1, 0, 0}, {0, 0, 1}, {0, 0, -1}, {0, 1, 0}, {0, -1, 0}};
        while (!next.isEmpty()) {
            int i = next.poll(), x = i % wide - k.half, z = i / wide % wide - k.half, y = i / (wide * wide);
            for (int[] d : round) {
                int nx = x + d[0], ny = y + d[1], nz = z + d[2];
                if (nx < -k.half || nx >= k.half || nz < -k.half || nz >= k.half || ny < 0 || ny >= k.tall || !clear(k, open, nx, ny, nz)) {
                    continue;
                }
                int n = cell(k, nx, ny, nz);
                if (out[n] < out[i] - 1) {
                    out[n] = out[i] - 1;
                    next.add(n);
                }
            }
        }
        return out;
    }

    private static boolean clear(Kopje k, @Nullable LongSet open, int x, int y, int z) {
        byte s = k.at(x, y, z);
        return s == KopjeShape.AIR || s == KopjeShape.WATER || open != null && open.contains(BlockPos.asLong(x, y, z));
    }

    static int cell(Kopje k, int x, int y, int z) {
        int wide = 2 * k.half;
        return (y * wide + (z + k.half)) * wide + (x + k.half);
    }

    /** The light by day at a cell of the kopje's grid (15 outside it). */
    static int at(Kopje k, int[] light, int x, int y, int z) {
        return x < -k.half || x >= k.half || z < -k.half || z >= k.half || y >= k.tall ? 15 : y < 0 ? 0 : light[cell(k, x, y, z)];
    }

    // ---------------------------------------------------------------- its skylights and its pool

    /** The cells of a skylight's shaft over a floor column, from its roof up through the top; null where none can be. */
    private @Nullable LongArrayList shaft(Kopje k, int x, int z) {
        LongArrayList out = new LongArrayList();
        int y = 1;
        while (y < k.tall && k.at(x, y, z) == KopjeShape.AIR) {
            y++;
        }
        for (; y < k.tall; y++) {
            byte s = k.at(x, y, z);
            if (s == KopjeShape.AIR) {
                return out.isEmpty() || out.size() > SHAFT_MOST ? null : out;
            }
            if (s == KopjeShape.SOIL || s == KopjeShape.WATER || k.at(x, y + 1, z) == KopjeShape.WATER || k.fell.contains(BlockPos.asLong(x, y, z))) {
                return null; // (and never through a fallen block of its way up)
            }
            for (int[] d : KopjeShape.WAYS) {
                if (k.at(x + d[0], y, z + d[1]) == KopjeShape.WATER) {
                    return null; // (a rain pool's side)
                }
            }
            out.add(BlockPos.asLong(x, y, z));
        }
        return out.isEmpty() || out.size() > SHAFT_MOST ? null : out;
    }

    /** Whether a floor column has floor all round it, none of it the mouth: a pool may lie there. */
    private boolean within(int x, int z) {
        if (!floor(x, z) || mouth.contains(BlockPos.asLong(x, 0, z))) {
            return false;
        }
        for (int[] d : KopjeShape.WAYS) {
            long n = BlockPos.asLong(x + d[0], 0, z + d[1]);
            if (!floor.containsKey(n) || mouth.contains(n)) {
                return false;
            }
        }
        return true;
    }

    /** Opens its skylights and lays its pool, once all else of the kopje is laid. */
    void skylights(Kopje k) {
        int seed = k.pick.seed();
        // the first over the pool, at the back half of the floor, as deep in as it goes
        long first = Long.MIN_VALUE;
        double best = -1;
        for (var f : floor.long2IntEntrySet()) {
            int x = BlockPos.getX(f.getLongKey()), z = BlockPos.getZ(f.getLongKey()), in = f.getIntValue();
            if (in > 0.8 * deep || in < Math.min(3, deep - 1) || !within(x, z) || shaft(k, x, z) == null) {
                continue;
            }
            double good = in + KopjeShape.hash2(x, z, seed + 503);
            if (good > best) {
                best = good;
                first = f.getLongKey();
            }
        }
        if (first != Long.MIN_VALUE) {
            open(k, first);
            int px = BlockPos.getX(first), pz = BlockPos.getZ(first);
            double rx = 1.2 + 0.6 * KopjeShape.hash2(1, 504, seed), rz = 1.2 + 0.6 * KopjeShape.hash2(2, 504, seed);
            for (int x = px - 2; x <= px + 2; x++) {
                for (int z = pz - 2; z <= pz + 2; z++) {
                    if (Math.pow((x - px) / rx, 2) + Math.pow((z - pz) / rz, 2) <= 1 && within(x, z)) {
                        pool.add(BlockPos.asLong(x, 0, z));
                    }
                }
            }
        }
        // then where the floor is still dark, the one that lights the most of it
        for (int more = shafts.size(); more < SHAFTS; more++) {
            if (dark(k, null) == 0) {
                break;
            }
            long pick = Long.MIN_VALUE;
            int least = dark(k, null);
            for (long f : floor.keySet()) {
                int x = BlockPos.getX(f), z = BlockPos.getZ(f);
                LongArrayList cells = shafts.contains(f) || !within(x, z) ? null : shaft(k, x, z);
                if (cells == null) {
                    continue;
                }
                int left = dark(k, new LongOpenHashSet(cells));
                if (left < least) {
                    least = left;
                    pick = f;
                }
            }
            if (pick == Long.MIN_VALUE) {
                break;
            }
            open(k, pick);
            pool.add(pick); // (a fall through it lands in water)
        }
        // what is still dark gets a step of rock, which no monster spawns on
        int[] light = light(k, null);
        for (long f : new LongArrayList(floor.keySet())) {
            int x = BlockPos.getX(f), z = BlockPos.getZ(f);
            if (!pool.contains(f) && at(k, light, x, 0, z) < LIT) {
                k.carve(x, 0, z, KopjeShape.SLAB, KopjeShape.DARK);
                hollow.remove(BlockPos.asLong(x, 0, z));
            }
        }
    }

    private void open(Kopje k, long column) {
        int x = BlockPos.getX(column), z = BlockPos.getZ(column);
        for (long c : shaft(k, x, z)) {
            k.carve(BlockPos.getX(c), BlockPos.getY(c), BlockPos.getZ(c), KopjeShape.AIR, KopjeShape.DARK);
            hollow.add(c);
        }
        shafts.add(column);
    }

    /** How many of its floor cells are too dark by day. */
    private int dark(Kopje k, @Nullable LongSet open) {
        int[] light = light(k, open);
        int n = 0;
        for (long f : floor.keySet()) {
            n += at(k, light, BlockPos.getX(f), 0, BlockPos.getZ(f)) < LIT ? 1 : 0;
        }
        return n;
    }

    /** For the tests and the page: the cells of its floor as a list. */
    List<long[]> floorCells() {
        List<long[]> out = new ArrayList<>();
        floor.long2IntEntrySet().forEach(e -> out.add(new long[] {e.getLongKey(), e.getIntValue()}));
        return out;
    }
}
