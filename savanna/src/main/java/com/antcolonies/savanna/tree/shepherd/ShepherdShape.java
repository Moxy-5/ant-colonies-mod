package com.antcolonies.savanna.tree.shepherd;

import java.util.Random;

import com.antcolonies.savanna.tree.TreeLife;
import com.antcolonies.savanna.tree.cube.CubeTree;
import com.antcolonies.savanna.worldgen.DrylandsWind;

import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;

/**
 * The shepherd's tree of the gold grass plains (<i>Boscia albitrunca</i>), as Neon's approved page grows it ({@code
 * references/shepherds_tree/neon_trunk_studio_v3.html}, {@code buildTreeGeometry}): a pale trunk one block thick, leaning
 * in half-block steps, forking at 3.5 blocks into half-block boughs that each sweep up in one plane, under one broad dome
 * of dark leaves with a flat underside 4 blocks up; its wood in half blocks (kept as quarter-block cubes, eight to each),
 * its leaves in whole blocks. {@link #page} is the page's own tree, held to it cube for cube and leaf for leaf by the
 * build's check; {@link #grown} is a tree of the game's: one of those, turned and mirrored, its crown's edge ragged in its
 * own way, by its seed. Plain code, no game in it.
 */
public final class ShepherdShape {
    /** Neon's forms: the broad Kalahari fork (A), the wind-swept one (B), the old giant of five boughs. */
    public enum Form {
        FORK, WIND, ANCIENT
    }

    /** The page's three leaves: sunlit young tips, the crown, its shaded underside. */
    public enum Leaf {
        FLUSH, MAIN, SHADE
    }

    /** A tree: its wood in quarters of a block from its foot block's corner, its leaves in blocks, and the wood of its trunk alone. */
    public record Tree(Form form, boolean dead, LongOpenHashSet wood, Long2ObjectOpenHashMap<Leaf> leaves, LongOpenHashSet trunk) {
    }

    /** One tree in this many stands dead, a bare bleached snag, and one in this many of any is an old giant (my picks). */
    private static final int DEAD_ONE_IN = 8, ANCIENT_ONE_IN = 8;
    /** Of the others this share are broad forks, the rest wind-swept (Neon's card). */
    private static final double FORKS = 0.6;
    /** Two of the old giant's root steps lie half a block clear of its trunk on the page: pulled in to it, in quarters (my pick). */
    private static final int PULLED_IN = 2;
    /** How high a felled one's stump stands at least, in quarters. */
    private static final int STUMP = 3;

    private final Form form;
    private final boolean dead;
    /** Half blocks, as the page counts them. */
    private final LongOpenHashSet halves = new LongOpenHashSet(), trunk = new LongOpenHashSet(), wood = new LongOpenHashSet();
    private final Long2ObjectOpenHashMap<Leaf> leaves = new Long2ObjectOpenHashMap<>();
    /** The trunk's top, where the boughs' places are counted from. */
    private int cx, cy, cz;

    private ShepherdShape(Form form, boolean dead) {
        this.form = form;
        this.dead = dead;
    }

    /** The page's own tree. */
    public static Tree page(Form form, boolean dead) {
        return new ShepherdShape(form, dead).grow(0, 0, 0);
    }

    public static Form form(long seed) {
        Random r = TreeLife.dice(seed, -401);
        return r.nextInt(ANCIENT_ONE_IN) == 0 ? Form.ANCIENT : r.nextDouble() < FORKS ? Form.FORK : Form.WIND;
    }

    /** Whether the tree of this seed stands dead: it was dead when its land was made, and is dead for good. */
    public static boolean dead(long seed) {
        return TreeLife.dice(seed, -403).nextInt(DEAD_ONE_IN) == 0;
    }

    /** The tree of this seed: the page's, turned any of the four ways and mirrored or not; a wind-swept one leans the way the drylands' wind blows. */
    public static Tree grown(long seed) {
        Form form = form(seed);
        boolean dead = dead(seed);
        Random r = TreeLife.dice(seed, -402);
        Tree tree = new ShepherdShape(form, dead).grow(r.nextInt(1 << 16), r.nextInt(1 << 16), PULLED_IN);
        boolean mirrored = r.nextBoolean();
        int turns = form == Form.WIND ? turnsTo(DrylandsWind.LEE) : r.nextInt(4);
        LongOpenHashSet wood = new LongOpenHashSet(), trunk = new LongOpenHashSet(), all = new LongOpenHashSet();
        tree.wood().forEach((long c) -> wood.add(turned(c, turns, mirrored, 3)));
        tree.trunk().forEach((long c) -> trunk.add(turned(c, turns, mirrored, 3)));
        Long2ObjectOpenHashMap<Leaf> leaves = new Long2ObjectOpenHashMap<>();
        tree.leaves().long2ObjectEntrySet().forEach(e -> leaves.put(turned(e.getLongKey(), turns, mirrored, 0), e.getValue()));
        LongOpenHashSet inWood = new LongOpenHashSet();
        wood.forEach((long c) -> inWood.add(BlockPos.asLong(BlockPos.getX(c) >> 2, BlockPos.getY(c) >> 2, BlockPos.getZ(c) >> 2)));
        all.addAll(leaves.keySet());
        all.addAll(inWood);
        leaves.keySet().retainAll(CubeTree.reached(all, inWood)); // (a leaf of a ragged edge off by itself hangs on nothing)
        return new Tree(form, dead, wood, leaves, trunk);
    }

    /** How many quarter turns bring the page's lean (east) round to a way. */
    private static int turnsTo(Direction way) {
        return way == Direction.EAST ? 0 : way == Direction.SOUTH ? 1 : way == Direction.WEST ? 2 : 3;
    }

    /** A cell turned about the middle of the foot's block; {@code far}: its last cell's number (3 in quarters, 0 in blocks). */
    private static long turned(long c, int turns, boolean mirrored, int far) {
        int x = BlockPos.getX(c), z = mirrored ? far - BlockPos.getZ(c) : BlockPos.getZ(c);
        for (int i = 0; i < turns; i++) {
            int was = x;
            x = far - z;
            z = was;
        }
        return BlockPos.asLong(x, BlockPos.getY(c), z);
    }

    /** The trunk's cells the tree hangs by ({@link CubeTree#held}). */
    public static LongOpenHashSet held(long seed) {
        return CubeTree.held(grown(seed).trunk());
    }

    /** The tree of this seed felled ({@link CubeTree#fallen}), its leaves gone. */
    public static CubeTree.Fallen fallen(long seed) {
        Tree tree = grown(seed);
        return CubeTree.fallen(tree.wood(), tree.trunk(), seed, STUMP, 3);
    }

    // ---------------------------------------------------------------- the page's maker, step for step

    /** {@code ragged}: added to the places the crown's edge is rolled by (0, 0: the page's own edge); {@code in}: the old giant's {@link #PULLED_IN}. */
    private Tree grow(int raggedX, int raggedZ, int in) {
        switch (form) {
            case FORK -> {
                post(0, 0, 3);
                post(1, 4, 6);
                collar(1, 6);
                bough(false, 0, 1, 0, -2, 4, 0, -5, 6, 0);                    // west
                bough(true, -3, 5, 0, -5, 7, -2);
                if (dead) {
                    bough(false, -4, 6, 0, -6, 8, 0);                         // its tip snapped
                } else {
                    bough(true, -4, 6, 0, -6, 8, 2);
                }
                bough(false, 1, 1, 1, 4, 4, 1, 6, 6, 1);                      // east
                bough(true, 4, 4, 1, 5, 7, 3);
                bough(true, 4, 5, 1, 6, 7, -1);
                bough(true, 1, 1, 0, 1, 5, -1, 1, 8, -2);                     // the crown's leader, north
                bough(false, 1, 6, -1, -1, 9, -1);
                if (dead) {
                    bough(false, 1, 8, -2, 2, 12, -2);                        // the split spire
                }
                bough(true, 0, 1, 1, 0, 4, 3, 0, 6, 5);                       // south
                if (!dead) {
                    bough(false, 0, 5, 4, -2, 7, 5);
                }
                roots();
                leaves(raggedX, raggedZ, 4, new double[][] {{0.4 + 0.5, 7.8, 0.2, 3.8, 2.45, 3.5}, {-2.4 + 0.5, 6.7, -0.4, 2.8, 1.85, 2.6},
                        {2.9 + 0.5, 6.9, 1.1, 2.8, 1.85, 2.6}, {-0.2 + 0.5, 6.6, 2.6, 2.4, 1.65, 2.2}});
            }
            case WIND -> {
                post(0, 0, 2);
                post(1, 3, 4);
                post(2, 5, 6);
                collar(2, 6);
                bough(false, 1, 1, 0, 3, 4, 0, 5, 7, 0);                      // the crown's leader, on with the trunk's lean
                bough(true, 3, 5, 0, 4, 8, -3);
                if (dead) {
                    bough(false, 5, 7, 0, 6, 11, -1);
                }
                bough(false, 1, 1, 1, 4, 3, 1, 7, 5, 1);                      // the long bough down the wind
                bough(true, 4, 3, 1, 6, 5, 3);
                if (!dead) {
                    bough(false, 5, 4, 1, 8, 6, 0);
                }
                bough(false, 0, 1, 0, -2, 4, 0, -4, 6, 0);                    // the short one into it
                bough(true, -2, 4, 0, -3, 6, 2);
                roots();
                leaves(raggedX, raggedZ, 4, new double[][] {{2.5, 7.6, 0.2, 3.6, 2.30, 3.1}, {4.5, 6.6, 1.0, 2.7, 1.75, 2.4}, {-0.4, 6.6, 0.2, 2.3, 1.65, 2.2}});
            }
            case ANCIENT -> {
                for (int y = 0; y <= 3; y++) {                                // a broad fluted foot, two blocks high
                    for (int x = -1; x <= 2; x++) {
                        for (int z = -1; z <= 2; z++) {
                            boolean outX = x == -1 || x == 2, outZ = z == -1 || z == 2;
                            if (!(outX && outZ && y >= 1 || (outX || outZ) && y >= 3)) {
                                halves.add(BlockPos.asLong(x, y, z));
                            }
                        }
                    }
                }
                post(0, 4, 7);
                collar(0, 7);
                bough(false, 0, 1, 0, -3, 4, 0);
                bough(false, -3, 4, 0, -7, 7, 0);
                bough(true, -4, 5, 0, -6, 8, -3);
                bough(false, 1, 1, 1, 4, 4, 1);
                bough(false, 4, 4, 1, 8, 7, 1);
                bough(true, 5, 5, 1, 7, 8, 3);
                bough(true, 0, 1, 1, 0, 4, 4);
                bough(true, 0, 4, 4, 0, 7, 7);
                bough(true, 1, 1, 0, 1, 4, -3);
                bough(true, 1, 4, -3, 1, 8, -6);
                bough(false, 1, 1, 0, 1, 6, 0, 2, 10, 0);
                if (dead) {
                    bough(true, 2, 10, 0, 2, 14, -1);
                }
                root(-4, 0, 2);
                root(8 - in, 0, 2);
                root(0, -4, 2);
                root(4, 8 - in, 2);
                leaves(raggedX, raggedZ, 5, new double[][] {{0.5, 9.4, 0.2, 4.2, 2.7, 3.9}, {-3.5, 7.9, -0.6, 3.2, 2.1, 3.0}, {4.0, 7.9, 1.0, 3.2, 2.1, 3.0},
                        {-0.2, 7.7, 3.4, 2.8, 1.9, 2.6}, {0.8, 8.2, -3.0, 2.8, 1.9, 2.6}});
            }
        }
        halves.forEach((long h) -> quarters(wood, h));
        return new Tree(form, dead, wood, leaves, trunk);
    }

    /** A half block's eight quarter cubes. */
    private static void quarters(LongOpenHashSet into, long half) {
        for (int i = 0; i < 8; i++) {
            into.add(BlockPos.asLong(2 * BlockPos.getX(half) + (i & 1), 2 * BlockPos.getY(half) + (i >> 1 & 1), 2 * BlockPos.getZ(half) + (i >> 2)));
        }
    }

    /** A length of the trunk, one block thick, from half-block height {@code y0} to {@code y1}. */
    private void post(int x, int y0, int y1) {
        for (int y = y0; y <= y1; y++) {
            for (int i = 0; i < 4; i++) {
                halves.add(BlockPos.asLong(x + (i & 1), y, i >> 1));
            }
        }
    }

    /** The trunk is done: its top, from which the boughs grow. */
    private void collar(int x, int y) {
        halves.forEach((long h) -> quarters(trunk, h));
        cx = x;
        cy = y;
        cz = 0;
    }

    /** The four root steps of a tree of one block's trunk. */
    private void roots() {
        root(-4, 0, 2);
        root(4, 0, 1);
        root(0, -4, 1);
        root(0, 4, 2);
    }

    /** A root: a step one block wide beside the trunk's foot, its corner and its height in quarters. */
    private void root(int x, int z, int high) {
        for (int i = 0; i < 4; i++) {
            for (int j = 0; j < high; j++) {
                for (int k = 0; k < 4; k++) {
                    wood.add(BlockPos.asLong(x + i, j, z + k));
                }
            }
        }
    }

    /** A bough of half blocks through places counted from the trunk's top (x, y, z each), joined face to face, each stretch in one plane then straight across. */
    private void bough(boolean across, int... at) {
        for (int i = 0; i + 5 < at.length; i += 3) {
            int x = cx + at[i], y = cy + at[i + 1], z = cz + at[i + 2], tx = cx + at[i + 3], ty = cy + at[i + 4], tz = cz + at[i + 5];
            halves.add(BlockPos.asLong(x, y, z));
            if (across || Math.abs(tx - x) < Math.abs(tz - z)) {
                climb(z, y, tz, ty, x, true);
                for (int s = x; s != tx;) {
                    halves.add(BlockPos.asLong(s += tx > s ? 1 : -1, ty, tz));
                }
            } else {
                climb(x, y, tx, ty, z, false);
                for (int s = z; s != tz;) {
                    halves.add(BlockPos.asLong(tx, ty, s += tz > s ? 1 : -1));
                }
            }
        }
    }

    /** A stair from (u, v) to (tu, tv) in one plane, {@code at} the third place. */
    private void climb(int u, int v, int tu, int tv, int at, boolean alongZ) {
        int u0 = u, v0 = v, du = Math.abs(tu - u), dv = Math.abs(tv - v), total = du + dv;
        for (int step = 1; step <= total; step++) {
            double f = step / (double) total;
            if (Math.abs(u - u0) < Math.round(f * du) && u != tu || !(Math.abs(v - v0) < Math.round(f * dv) && v != tv) && u != tu) {
                u += tu > u ? 1 : -1;
            } else if (v != tv) {
                v += tv > v ? 1 : -1;
            }
            halves.add(alongZ ? BlockPos.asLong(at, v, u) : BlockPos.asLong(u, v, at));
        }
    }

    /** The crown: squashed balls of leaf blocks ({@code x, y, z} and their three half widths), ragged at the edge, cut off flat at {@code floor}. */
    private void leaves(int raggedX, int raggedZ, int floor, double[][] lobes) {
        if (dead) {
            return;
        }
        for (double[] l : lobes) {
            for (int y = Math.max(floor, floor(l[1] - l[4])); y <= Math.ceil(l[1] + l[4]); y++) {
                for (int x = floor(l[0] - l[3]); x <= Math.ceil(l[0] + l[3]); x++) {
                    for (int z = floor(l[2] - l[5]); z <= Math.ceil(l[2] + l[5]); z++) {
                        double nx = (x + 0.5 - l[0]) / l[3], ny = (y + 0.5 - l[1]) / l[4], nz = (z + 0.5 - l[2]) / l[5];
                        double wobble = (hash(x * 13 + y * 7 + raggedX, z * 17 + y * 5 + raggedZ) - 0.5) * 0.28;
                        if (nx * nx + ny * ny + nz * nz + wobble <= 0.94) {
                            leaves.putIfAbsent(BlockPos.asLong(x, y, z), ny > 0.42 && hash(x * 19 + raggedX, z * 23 + y + raggedZ) > 0.35 ? Leaf.FLUSH
                                    : y <= floor + 1 || ny < -0.35 ? Leaf.SHADE : Leaf.MAIN);
                        }
                    }
                }
            }
        }
    }

    private static int floor(double v) {
        return (int) Math.floor(v);
    }

    /** The page's own number (0 to 1) for a place. */
    static double hash(int x, int y) {
        int h = x * 374761393 + y * 668265263 ^ 0x5bf03635;
        h = (h ^ h >>> 13) * 1274126177;
        return Integer.toUnsignedLong(h ^ h >>> 16) / 4294967296.0;
    }
}
