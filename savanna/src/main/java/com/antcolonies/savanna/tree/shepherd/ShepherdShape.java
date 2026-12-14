package com.antcolonies.savanna.tree.shepherd;

import java.util.Random;

import com.antcolonies.savanna.tree.TreeLife;
import com.antcolonies.savanna.tree.TreeShapes;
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
 *
 * <p>Growing up ({@link #at}, by the tree book's age): a slim whip with a tuft of leaves, gaining its forks and its crown
 * until it is Neon's young tree ({@link #pageYoung}, {@code neon_studio_v2.html}, 6.5 blocks high), which it stays for about a week;
 * then its own grown tree growing out: the trunk a block thick, leaning over half a block at a time, its boughs longer from
 * the trunk outward (no bough ever lost), its crown wider and higher, until it is {@link #grown}'s. The way from one of
 * Neon's two looks to the other is my pick.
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
    /** The age at which a little one has become Neon's young tree; from {@link TreeLife#YOUNG_END} on it grows into its grown one. */
    static final double YOUNG_WHOLE = 0.25;
    /** Neon's young crown: two balls of leaves (their middles and half widths, as {@link #leaves}); and the tuft a whip begins with, its middle so far over the whip's top. */
    private static final double[][] YOUNG_CROWN = {{0.5, 5.1, 0.5, 2.45, 1.65, 2.35}, {1.2, 4.8, 0.8, 1.65, 1.25, 1.75}};
    private static final double[] TUFT = {0.5, 0.7, 0.5, 1.15, 1.0, 1.15};
    /** The whip's height when it first stands over the seedling, and the young tree's trunk's, in quarters. */
    private static final int WHIP = 6, YOUNG_TRUNK = 12;
    /** How many half blocks out from the trunk the boughs reach as the tree begins to grow into its grown one. */
    private static final int FIRST_REACH = 5;
    /** How far on the way from its young look to its grown one its trunk is still slim. */
    private static final double SLIM = 0.2;

    private final Form form;
    private final boolean dead;
    /** Half blocks, as the page counts them. */
    private final LongOpenHashSet halves = new LongOpenHashSet(), trunk = new LongOpenHashSet(), wood = new LongOpenHashSet();
    private final Long2ObjectOpenHashMap<Leaf> leaves = new Long2ObjectOpenHashMap<>();
    /** The trunk's top, where the boughs' places are counted from. */
    private int cx, cy, cz;
    /** How far it has grown from the young tree (0) to the grown one (1), and how many half blocks its trunk leans over by now. */
    private double growth = 1;
    private int lean = Integer.MAX_VALUE;
    /** The trunk's half blocks. */
    private final LongOpenHashSet post = new LongOpenHashSet();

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

    /**
     * A number like this one whose tree can grow up from a seedling: one that stands green, a fork or a wind-swept one
     * (this one itself if it does). The old giants and the dead snags are the land's own: no game lasts long enough to
     * grow one (my pick).
     */
    public static long growing(long seed) {
        long s = seed;
        while (dead(s) || form(s) == Form.ANCIENT) {
            s = s * 1103515245L + 12345 & 0xFFFFFFFFL;
        }
        return s;
    }

    /** Neon's young tree as the page draws it (its wood at the nearest quarter of a block, its underside in the shaded leaf). */
    public static Tree pageYoung() {
        return new ShepherdShape(Form.FORK, false).young(0, 0, 1);
    }

    /** The tree of this seed, full grown. */
    public static Tree grown(long seed) {
        return at(seed, TreeShapes.GROWN);
    }

    /**
     * The tree of this seed at an age past the seedling's ({@link TreeLife#YOUNG}): the page's, turned any of the four ways
     * and mirrored or not; a wind-swept one leans the way the drylands' wind blows. It stands the same way round all its life.
     */
    public static Tree at(long seed, double age) {
        Form form = form(seed);
        boolean dead = age >= TreeShapes.GROWN && dead(seed);
        Random r = TreeLife.dice(seed, -402);
        int raggedX = r.nextInt(1 << 16), raggedZ = r.nextInt(1 << 16);
        ShepherdShape shape = new ShepherdShape(form, dead);
        Tree tree;
        if (age >= TreeLife.YOUNG_END) {
            shape.growth = Math.min(1, (age - TreeLife.YOUNG_END) / (TreeShapes.GROWN - TreeLife.YOUNG_END));
            shape.lean = shape.growth < 0.25 ? 0 : shape.growth < 0.55 ? 1 : Integer.MAX_VALUE;
            tree = shape.grow(raggedX, raggedZ, PULLED_IN);
        } else {
            tree = shape.young(raggedX, raggedZ, Math.max(0, Math.min(1, (age - TreeLife.YOUNG) / (YOUNG_WHOLE - TreeLife.YOUNG))));
        }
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

    /** The trunk's cells the tree hangs by at this age ({@link CubeTree#held}). */
    public static LongOpenHashSet held(long seed, double age) {
        return CubeTree.held(at(seed, age).trunk());
    }

    /** The tree of this seed felled at this age ({@link CubeTree#fallen}), its leaves gone. */
    public static CubeTree.Fallen fallen(long seed, double age) {
        Tree tree = at(seed, age);
        return CubeTree.fallen(tree.wood(), tree.trunk(), seed, STUMP, 3);
    }

    // ---------------------------------------------------------------- a little one

    /**
     * A little tree, {@code t} of the way (0 to 1) from the whip that stands over the seedling to Neon's young tree: its
     * trunk grows up and thickens at the foot, then its three boughs grow out of it, its tuft widening into the crown.
     */
    private Tree young(int raggedX, int raggedZ, double t) {
        double up = Math.min(1, t / 0.6), out = Math.max(0, (t - 0.6) / 0.4);
        int top = (int) Math.round(WHIP + (YOUNG_TRUNK - WHIP) * up);
        box(1, 0, 1, 2, top, 2);
        if (t >= 0.5) {
            box(1, 0, 1, 3, 6, 3);
        }
        trunk.addAll(wood);
        limb(out, 1, 11, 1, -3, 17, -1);
        limb(out, 2, 11, 2, 5, 18, 2);
        limb(out, 1, 12, 2, 0, 18, 4);
        double[][] crown = new double[t < 0.6 ? 1 : 2][];
        for (int i = 0; i < crown.length; i++) {
            double[] tuft = TUFT.clone();
            tuft[1] += top / 4.0;
            crown[i] = between(tuft, YOUNG_CROWN[i], t);
        }
        for (double[] l : crown) {
            for (int x = floor(l[0] - l[3] - 0.5); x <= Math.ceil(l[0] + l[3] + 0.5); x++) {
                for (int y = floor(l[1] - l[4] - 0.5); y <= Math.ceil(l[1] + l[4] + 0.5); y++) {
                    for (int z = floor(l[2] - l[5] - 0.5); z <= Math.ceil(l[2] + l[5] + 0.5); z++) {
                        double nx = (x + 0.5 - l[0]) / l[3], ny = (y + 0.5 - l[1]) / l[4], nz = (z + 0.5 - l[2]) / l[5];
                        double wobble = (hash(x * 17 + y * 31 + raggedX, z * 23 + y * 7 + raggedZ) - 0.5) * 0.26;
                        if (nx * nx + ny * ny + nz * nz + wobble + (ny < -0.58 ? 0.22 : 0) <= 1) {
                            leaves.put(BlockPos.asLong(x, y, z), Leaf.MAIN);
                        }
                    }
                }
            }
        }
        for (long l : leaves.keySet().toLongArray()) {
            int x = BlockPos.getX(l), y = BlockPos.getY(l), z = BlockPos.getZ(l);
            if (!leaves.containsKey(BlockPos.asLong(x, y + 1, z)) && hash(x * 19 + 5 + raggedX, z * 29 + 3 + raggedZ) > 0.42) {
                leaves.put(l, Leaf.FLUSH);
            } else if (!leaves.containsKey(BlockPos.asLong(x, y - 1, z))) {
                leaves.put(l, Leaf.SHADE);
            }
        }
        return new Tree(form, false, wood, leaves, trunk);
    }

    /** A box of cells from a corner, so many quarters wide, high and deep. */
    private void box(int x, int y, int z, int wide, int high, int deep) {
        for (int i = 0; i < wide; i++) {
            for (int j = 0; j < high; j++) {
                for (int k = 0; k < deep; k++) {
                    wood.add(BlockPos.asLong(x + i, y + j, z + k));
                }
            }
        }
    }

    /** The young tree's bough, a quarter of a block thick, from one cell toward another the page's way, {@code out} of it grown so far. */
    private void limb(double out, int x, int y, int z, int tx, int ty, int tz) {
        int whole = Math.abs(tx - x) + Math.abs(ty - y) + Math.abs(tz - z), grown = (int) Math.round(out * whole);
        for (int i = 0; i <= grown && out > 0; i++) {
            wood.add(BlockPos.asLong(x, y, z));
            int dx = tx - x, dy = ty - y, dz = tz - z;
            if (Math.abs(dy) >= Math.abs(dx) && Math.abs(dy) >= Math.abs(dz)) {
                y += Integer.signum(dy);
            } else if (Math.abs(dx) >= Math.abs(dz)) {
                x += Integer.signum(dx);
            } else {
                z += Integer.signum(dz);
            }
        }
    }

    private static double[] between(double[] from, double[] to, double t) {
        double[] out = new double[to.length];
        for (int i = 0; i < out.length; i++) {
            out[i] = t >= 1 ? to[i] : from[i] + (to[i] - from[i]) * t;
        }
        return out;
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
        if (growth < 1) {
            halves.retainAll(near(growth));
            halves.removeIf((long h) -> !post.contains(h) && !covered(BlockPos.getX(h) >> 1, BlockPos.getY(h) >> 1, BlockPos.getZ(h) >> 1));
            halves.retainAll(CubeTree.reached(halves, post));
        }
        halves.forEach((long h) -> quarters(wood, h));
        if (growth < SLIM) { // its trunk three quarters of a block thick up to its fork, as the young tree's foot was
            java.util.function.LongPredicate bark = c -> BlockPos.getY(c) < YOUNG_TRUNK && (BlockPos.getX(c) == 0 || BlockPos.getZ(c) == 0);
            wood.removeIf(bark);
            trunk.removeIf(bark);
        }
        return new Tree(form, dead, wood, leaves, trunk);
    }

    /** Whether a block is in the crown or under it, not out beside it or over it (where a growing tree's boughs end). */
    private boolean covered(int x, int y, int z) {
        for (int up = 0; up <= 4; up++) {
            if (leaves.containsKey(BlockPos.asLong(x, y + up, z))) {
                return true;
            }
        }
        return false;
    }

    /** The half blocks a growing tree has by now: those so many steps along the wood from its trunk, all of them at the end. */
    private LongOpenHashSet near(double growth) {
        java.util.List<LongOpenHashSet> steps = new java.util.ArrayList<>();
        LongOpenHashSet have = new LongOpenHashSet(post);
        for (LongOpenHashSet edge = post; !edge.isEmpty(); ) {
            LongOpenHashSet next = new LongOpenHashSet();
            for (long h : edge) {
                for (Direction d : Direction.values()) {
                    long n = BlockPos.offset(h, d);
                    if (halves.contains(n) && !have.contains(n)) {
                        have.add(n);
                        next.add(n);
                    }
                }
            }
            steps.add(next);
            edge = next;
        }
        LongOpenHashSet out = new LongOpenHashSet(post);
        long reach = Math.round(FIRST_REACH + (steps.size() - FIRST_REACH) * growth);
        for (int i = 0; i < Math.min(reach, steps.size()); i++) {
            out.addAll(steps.get(i));
        }
        return out;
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
                halves.add(BlockPos.asLong(Math.min(x, lean) + (i & 1), y, i >> 1));
            }
        }
    }

    /** The trunk is done: its top, from which the boughs grow. */
    private void collar(int x, int y) {
        halves.forEach((long h) -> quarters(trunk, h));
        post.addAll(halves);
        cx = Math.min(x, lean);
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

    /** A root: a step one block wide beside the trunk's foot, its corner and its height in quarters (a growing tree has none till it is half way). */
    private void root(int x, int z, int high) {
        for (int i = 0; i < 4 && growth >= 0.5; i++) {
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
        int shaded = floor + (growth < 0.5 ? 0 : 1); // (a young crown is only three blocks deep)
        for (int i = 0; i < lobes.length; i++) {
            double[] l = lobes[i];
            if (growth < 1) { // out of the young tree's crown, the balls it did not have out of its middle
                double[] from = YOUNG_CROWN[Math.min(i, 1)].clone();
                from[0] += cx / 2.0;
                l = between(from, l, growth);
            }
            for (int y = Math.max(floor, floor(l[1] - l[4])); y <= Math.ceil(l[1] + l[4]); y++) {
                for (int x = floor(l[0] - l[3]); x <= Math.ceil(l[0] + l[3]); x++) {
                    for (int z = floor(l[2] - l[5]); z <= Math.ceil(l[2] + l[5]); z++) {
                        double nx = (x + 0.5 - l[0]) / l[3], ny = (y + 0.5 - l[1]) / l[4], nz = (z + 0.5 - l[2]) / l[5];
                        double wobble = (hash(x * 13 + y * 7 + raggedX, z * 17 + y * 5 + raggedZ) - 0.5) * 0.28;
                        if (nx * nx + ny * ny + nz * nz + wobble <= 0.94) {
                            leaves.putIfAbsent(BlockPos.asLong(x, y, z), ny > 0.42 && hash(x * 19 + raggedX, z * 23 + y + raggedZ) > 0.35 ? Leaf.FLUSH
                                    : y <= shaded || ny < -0.35 ? Leaf.SHADE : Leaf.MAIN);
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
