package com.antcolonies.savanna.worldgen.kopje;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;

import it.unimi.dsi.fastutil.longs.LongSet;
import net.minecraft.core.BlockPos;

/**
 * One kopje as it stands in the land ({@code docs/plans/rocky-steppe.md}, step 2): one of Neon's shapes ({@link KopjeShape}), turned by quarters and
 * maybe mirrored, with what has come down off it: a few blocks on its ledges that make a way up, and low heaps of rubble round its foot.
 * Numbers only; {@link KopjePlacer} puts it into a world. Its foot is y 0, its middle the corner of the four middle columns.
 *
 * <p><b>The way up</b> is the game's own, not on Neon's page: its ledges lie 1.5 to 3 blocks over each other, and a player jumps one. So
 * where a ledge worth standing on cannot be got at, the fewest fallen blocks that make it so are laid ({@link #wayUp}).
 */
public final class Kopje {
    /** Room round the shape for its rubble and its ground. */
    static final int ROUND = 8;
    /** A ledge of at least so many spots is worth a way up to it, in a hero and in a tor. */
    private static final int LEDGE = 8, TOR_LEDGE = 5;
    /** What a way up may cost (one block on a floor 1, two 3, three 5), and the most laid on one floor: a tor keeps its boulder balancing, with no stair to its head. */
    private static final int COST = 9, TOR_COST = 4, HIGH = 3, TOR_HIGH = 2;

    /** What makes a kopje: which shape, the seed that roughens it, how often turned by a quarter, mirrored or not. */
    public record Pick(KopjeShape.Kind kind, int seed, int turn, boolean mirror) {
    }

    public final Pick pick;
    /** Half its square, round and all. */
    public final int half;
    public final int tall;
    private final int wide;
    private final byte[] shape, facing, rock;
    /** How far each column lies from the nearest rock standing on the ground (0: it is one). */
    private final float[] off;
    /** How many fallen blocks make its way up. */
    final int fallen;
    /** How far out the shape reaches, but for its last few blocks. */
    public final double reach;
    /** Its grotto ({@link Grotto}), or null: a hero kopje in two has one. */
    public final @org.jetbrains.annotations.Nullable Grotto grotto;

    private Kopje(Pick pick) {
        this.pick = pick;
        KopjeShape page = KopjeShape.of(pick.kind(), pick.seed());
        half = Math.max(page.rx, page.rz) + ROUND;
        wide = 2 * half;
        tall = page.tall + 1; // (a fallen block may lie on the topmost)
        shape = new byte[wide * wide * tall];
        facing = new byte[shape.length];
        rock = new byte[shape.length];
        for (int x = -page.rx; x < page.rx; x++) {
            for (int z = -page.rz; z < page.rz; z++) {
                int tx = pick.mirror() ? -x - 1 : x, tz = z;
                for (int t = 0; t < pick.turn(); t++) {
                    int was = tx;
                    tx = -tz - 1;
                    tz = was;
                }
                for (int y = 0; y < page.tall; y++) {
                    int from = page.index(x, y, z), to = index(tx, y, tz);
                    shape[to] = page.shape[from];
                    rock[to] = page.rock[from];
                    facing[to] = page.shape[from] == KopjeShape.STAIR || page.shape[from] == KopjeShape.TOP_STAIR ? turned(page.facing[from]) : 0;
                }
            }
        }
        List<Double> out = new ArrayList<>();
        for (int x = -half; x < half; x++) {
            for (int z = -half; z < half; z++) {
                if (top(x, z) >= 0) {
                    out.add(Math.hypot(x + 0.5, z + 0.5));
                }
            }
        }
        Collections.sort(out);
        reach = out.get(out.size() * 97 / 100);
        grotto = Grotto.carve(this); // (before its way up, which may take a way through it)
        fallen = wayUp();
        rubble();
        if (grotto != null) {
            grotto.skylights(this); // (last: what is laid round it may shade it)
        }
        off = offRock();
    }

    private byte turned(byte way) {
        int x = KopjeShape.WAYS[way][0] * (pick.mirror() ? -1 : 1), z = KopjeShape.WAYS[way][1];
        for (int t = 0; t < pick.turn(); t++) {
            int was = x;
            x = -z;
            z = was;
        }
        return (byte) (z < 0 ? 0 : z > 0 ? 1 : x > 0 ? 2 : 3);
    }

    private static final Map<Pick, Kopje> KEPT = Collections.synchronizedMap(new LinkedHashMap<>(64, 0.75F, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<Pick, Kopje> eldest) {
            return size() > 32;
        }
    });

    /** The kopje of this pick (the same in every world), kept while its chunks are made. */
    public static Kopje of(Pick pick) {
        Kopje k = KEPT.get(pick);
        if (k == null) {
            k = new Kopje(pick);
            KEPT.put(pick, k);
        }
        return k;
    }

    private int index(int x, int y, int z) {
        return (y * wide + (z + half)) * wide + (x + half);
    }

    private boolean inside(int x, int y, int z) {
        return x >= -half && x < half && z >= -half && z < half && y >= 0 && y < tall;
    }

    /** What fills a cell ({@link KopjeShape}'s numbers); air outside it. */
    public byte at(int x, int y, int z) {
        return inside(x, y, z) ? shape[index(x, y, z)] : KopjeShape.AIR;
    }

    public byte facing(int x, int y, int z) {
        return facing[index(x, y, z)];
    }

    public byte rock(int x, int y, int z) {
        return rock[index(x, y, z)];
    }

    /** The highest cell of a column that is not air, or -1. */
    public int top(int x, int z) {
        for (int y = tall - 1; y >= 0; y--) {
            if (at(x, y, z) != KopjeShape.AIR) {
                return y;
            }
        }
        return -1;
    }

    private volatile List<KopjeTrees.Planted> trees;
    private volatile List<KopjeThings.Thing> things;

    /** What else is on it and in its grotto ({@link KopjeThings}): paintings, a gong, the grotto's moss, ferns, salt and the figs' roots; worked out once. */
    public List<KopjeThings.Thing> things() {
        List<KopjeThings.Thing> its = things;
        if (its == null) {
            things = its = KopjeThings.of(this);
        }
        return its;
    }

    /** The trees that stand on it and round its foot ({@link KopjeTrees}), worked out once. */
    public List<KopjeTrees.Planted> trees() {
        List<KopjeTrees.Planted> its = trees;
        if (its == null) {
            trees = its = KopjeTrees.of(this);
        }
        return its;
    }

    /** How far a column lies from the nearest rock standing on the ground, in blocks. */
    public float off(int x, int z) {
        return x >= -half && x < half && z >= -half && z < half ? off[(z + half) * wide + x + half] : half;
    }

    /** For its grotto: a cell carved out, or the rock left round it. */
    void carve(int x, int y, int z, byte what, byte which) {
        put(x, y, z, what, which);
    }

    private void put(int x, int y, int z, byte what, byte which) {
        int i = index(x, y, z);
        shape[i] = what;
        rock[i] = which;
        facing[i] = 0;
    }

    // ---------------------------------------------------------------- the way up

    /** A place to stand: a column and how high its floor is, in half blocks, with {@code laid} blocks fallen on it. */
    private record Spot(int x, int z, int high, int laid) {
        int feet() {
            return high + 2 * laid;
        }
    }

    private record Step(Spot at, Step from, int cost) {
    }

    /** Where the cell's rock starts and ends, in half blocks over the kopje's foot; a wall stands half a block over its own. */
    private static int under(byte s, int y) {
        return 2 * y + (s == KopjeShape.TOP_SLAB ? 1 : 0);
    }

    private static int over(byte s, int y) {
        return 2 * y + (s == KopjeShape.SLAB ? 1 : s == KopjeShape.WALL ? 3 : 2);
    }

    private boolean open(int x, int z, int from, int to, LongSet wood) {
        for (int y = Math.max(0, from / 2 - 1); y < tall && 2 * y < to; y++) {
            byte s = at(x, y, z);
            if (s != KopjeShape.AIR && s != KopjeShape.WATER && under(s, y) < to && over(s, y) > from || !wood.isEmpty() && wood.contains(BlockPos.asLong(x, y, z)) && 2 * y < to && 2 * y + 2 > from) {
                return false;
            }
        }
        return true;
    }

    /** The floors of a column with room over them for a player (the ground is one). */
    private List<Integer> floors(int x, int z, LongSet wood) {
        List<Integer> out = new ArrayList<>();
        if (open(x, z, 0, 4, wood)) {
            out.add(0);
        }
        for (int y = 0; y < tall; y++) {
            byte s = at(x, y, z);
            if (s != KopjeShape.AIR && s != KopjeShape.WATER && open(x, z, over(s, y), over(s, y) + 4, wood)) {
                out.add(over(s, y));
            }
        }
        return out;
    }

    /**
     * How every floor is got at from the open ground, jumping a block at most and laying fallen blocks where that is not
     * enough: the fewest for each; {@code wood}: the blocks trees take up on it.
     */
    private Map<Spot, Step> ways(LongSet wood) {
        int round = half - ROUND + 2;
        Map<Spot, Step> best = new java.util.HashMap<>();
        PriorityQueue<Step> next = new PriorityQueue<>((a, b) -> Integer.compare(a.cost(), b.cost()));
        List<List<Integer>> floors = new ArrayList<>();
        for (int x = -round; x < round; x++) {
            for (int z = -round; z < round; z++) {
                floors.add(floors(x, z, wood));
                if (x == -round || x == round - 1 || z == -round || z == round - 1) {
                    next.add(new Step(new Spot(x, z, 0, 0), null, 0));
                }
            }
        }
        while (!next.isEmpty()) {
            Step step = next.poll();
            if (best.putIfAbsent(step.at(), step) != null) {
                continue;
            }
            Spot a = step.at();
            for (int[] way : KopjeShape.WAYS) {
                int x = a.x() + way[0], z = a.z() + way[1];
                if (x < -round || x >= round || z < -round || z >= round) {
                    continue;
                }
                for (int high : floors.get((x + round) * 2 * round + z + round)) {
                    for (int laid = 0; laid <= (pick.kind().hero ? HIGH : TOR_HIGH); laid++) {
                        Spot b = new Spot(x, z, high, laid);
                        int from = a.feet(), to = b.feet();
                        if (to - from > 2 || from - to > 6 || best.containsKey(b) || laid > 0 && !holds(x, z, high, to, wood)
                                || !open(a.x(), a.z(), from, Math.max(from, to) + 4, wood) || !open(x, z, to, Math.max(from, to) + 4, wood)) {
                            continue;
                        }
                        next.add(new Step(b, step, step.cost() + (laid == 0 ? 0 : 2 * laid - 1)));
                    }
                }
            }
        }
        return best;
    }

    /** Whether blocks may lie on a floor: whole rock or the ground under them, no pool or soil. */
    private boolean holds(int x, int z, int high, int to, LongSet wood) {
        return (high == 0 || high % 2 == 0 && at(x, high / 2 - 1, z) == KopjeShape.FULL) && to / 2 < tall && open(x, z, high, to + 4, wood)
                && (grotto == null || !grotto.hollow(x, high / 2, z)); // (nothing fallen in its grotto)
    }

    /** Lays the fallen blocks; how many. */
    /** The cells of its fallen blocks (its way up), which a grotto's skylight never cuts through. */
    final it.unimi.dsi.fastutil.longs.LongOpenHashSet fell = new it.unimi.dsi.fastutil.longs.LongOpenHashSet();

    private int wayUp() {
        int laid = 0;
        for (int round = 0; round < 8; round++) {
            Map<Spot, Step> ways = ways(LongSet.of());
            Step to = null;
            for (Map.Entry<Spot, Step> way : ways.entrySet()) {
                Spot s = way.getKey();
                int cost = way.getValue().cost();
                if (s.laid() == 0 && cost > 0 && cost <= (pick.kind().hero ? COST : TOR_COST) && (to == null || cost < to.cost() || cost == to.cost() && before(s, to.at()))
                        && ledge(s, ways) >= (pick.kind().hero ? LEDGE : TOR_LEDGE)) {
                    to = way.getValue();
                }
            }
            if (to == null) {
                break;
            }
            for (Step step = to; step != null; step = step.from()) {
                Spot s = step.at();
                for (int up = 0; up < s.laid(); up++) {
                    int y = s.high() / 2 + up;
                    byte on = y > 0 ? rock(s.x(), y - 1, s.z()) : KopjeShape.MAIN;
                    put(s.x(), y, s.z(), KopjeShape.FULL, on == KopjeShape.BASE ? KopjeShape.MAIN : on);
                    fell.add(net.minecraft.core.BlockPos.asLong(s.x(), y, s.z()));
                    laid++;
                }
            }
        }
        return laid;
    }

    /** (The same pick of two as good, whatever order they were met in.) */
    private static boolean before(Spot a, Spot b) {
        return a.high() != b.high() ? a.high() > b.high() : a.x() != b.x() ? a.x() < b.x() : a.z() < b.z();
    }

    /** How many spots one can walk and jump to from a spot, both ways, without coming to the ground (as many as matter). */
    private static int ledge(Spot from, Map<Spot, Step> ways) {
        java.util.Set<Spot> seen = new java.util.HashSet<>(List.of(from));
        java.util.ArrayDeque<Spot> next = new java.util.ArrayDeque<>(seen);
        while (!next.isEmpty() && seen.size() < LEDGE) {
            Spot a = next.poll();
            for (int[] way : KopjeShape.WAYS) {
                for (int d = -2; d <= 2; d++) {
                    Spot b = new Spot(a.x() + way[0], a.z() + way[1], a.high() + d, 0);
                    if (b.high() > 0 && ways.containsKey(b) && seen.add(b)) {
                        next.add(b);
                    }
                }
            }
        }
        return seen.size();
    }

    /** The spots on the rock a player gets to with nothing laid ({x, its floor in half blocks, z}), with trees standing whose blocks of wood are these. */
    List<int[]> standing(LongSet wood) {
        List<int[]> out = new ArrayList<>();
        for (Map.Entry<Spot, Step> way : ways(wood).entrySet()) {
            Spot s = way.getKey();
            if (s.laid() == 0 && s.high() > 0 && way.getValue().cost() == 0) {
                out.add(new int[] {s.x(), s.high(), s.z()});
            }
        }
        out.sort(java.util.Comparator.comparingInt((int[] a) -> a[0]).thenComparingInt(a -> a[2]).thenComparingInt(a -> a[1]));
        return out;
    }

    /** For the tests: how many spots on the rock there are, how many a player gets to, and the highest of those in half blocks. */
    int[] climbed() {
        return climbed(LongSet.of());
    }

    /** The same with trees standing on it, whose blocks of wood are these. */
    int[] climbed(LongSet wood) {
        int all = 0, got = 0, high = 0;
        for (Map.Entry<Spot, Step> way : ways(wood).entrySet()) {
            if (way.getKey().laid() == 0 && way.getKey().high() > 0) {
                all++;
                if (way.getValue().cost() == 0) {
                    got++;
                    high = Math.max(high, way.getKey().high());
                }
            }
        }
        return new int[] {all, got, high};
    }

    // ---------------------------------------------------------------- its foot

    /** The page's low heaps: a block, a slab on two sides of it, sometimes one on top; two or three round a hero, one or two round a tor. */
    private void rubble() {
        float[] far = offRock();
        int seed = pick.seed(), heaps = (pick.kind().hero ? 2 : 1) + (KopjeShape.hash2(1, 5, seed) > 0.5 ? 1 : 0);
        for (int n = 0, tries = 0; n < heaps && tries < 60; tries++) {
            double way = KopjeShape.hash2(tries, 11, seed) * 2 * Math.PI, at = reach + 1 + 4 * KopjeShape.hash2(tries, 12, seed);
            int x = (int) Math.floor(at * Math.cos(way)), z = (int) Math.floor(at * Math.sin(way));
            int sx = KopjeShape.hash2(tries, 13, seed) < 0.5 ? 1 : -1, sz = KopjeShape.hash2(tries, 14, seed) < 0.5 ? 1 : -1;
            if (Math.max(Math.abs(x), Math.abs(z)) > half - 3 || near(far, x, z) || near(far, x + sx, z) || near(far, x, z + sz)) {
                continue;
            }
            put(x, 0, z, KopjeShape.FULL, KopjeShape.MAIN);
            put(x + sx, 0, z, KopjeShape.SLAB, KopjeShape.MAIN);
            put(x, 0, z + sz, KopjeShape.SLAB, KopjeShape.MAIN);
            if (KopjeShape.hash2(tries, 15, seed) > 0.45) {
                put(x, 1, z, KopjeShape.SLAB, KopjeShape.WARM);
            }
            n++;
            far = offRock();
        }
    }

    /** Too near other rock: there is a way past, two blocks wide, round everything. */
    private boolean near(float[] far, int x, int z) {
        return far[(z + half) * wide + x + half] < 3.2F || top(x, z) >= 0;
    }

    private float[] offRock() {
        List<int[]> feet = new ArrayList<>();
        for (int x = -half; x < half; x++) {
            for (int z = -half; z < half; z++) {
                if (at(x, 0, z) != KopjeShape.AIR) {
                    feet.add(new int[] {x, z});
                }
            }
        }
        float[] out = new float[wide * wide];
        for (int i = 0; i < out.length; i++) {
            int x = i % wide - half, z = i / wide - half;
            int least = Integer.MAX_VALUE;
            for (int[] f : feet) {
                least = Math.min(least, (f[0] - x) * (f[0] - x) + (f[1] - z) * (f[1] - z));
            }
            out[i] = (float) Math.sqrt(least);
        }
        return out;
    }
}
