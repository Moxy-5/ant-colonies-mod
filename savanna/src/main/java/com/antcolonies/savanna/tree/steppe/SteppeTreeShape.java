package com.antcolonies.savanna.tree.steppe;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import com.antcolonies.savanna.tree.TreeLife;
import com.antcolonies.savanna.tree.TreeShapes;
import com.antcolonies.savanna.tree.acacia.JsMath;
import com.antcolonies.savanna.tree.cube.CubeTree;

import it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.minecraft.core.BlockPos;

/**
 * The shapes of the rocky steppe's two trees, the corkwood and the red-leaved rock fig, as Neon's approved page grows them
 * ({@code references/rocky_steppe/neon_trees_v2_studio.html}: {@code TreeVoxelGrid}, {@code addCorkwood}, {@code addRockFig};
 * {@code docs/plans/rocky-steppe.md}, step 4): a trunk of whole blocks, boughs three then two quarter cubes thick along bent
 * lines, tufts of leaf blocks. {@link #page} is the page's own tree at any turn, held to it cube for cube by the build's
 * check; {@link #at} is a tree of the game's: one of those by its seed, its leaves ragged in its own way. A fig's roots over
 * the rock follow the rock it stands on and are no part of its shape ({@link FigRoots}). Plain code, no game in it.
 *
 * <p>Growing up: the page's sapling, then its young tree (a fig has none on the page: its grown one small), then its grown
 * one growing out of its trunk, its boughs longer and its crown wider to the end. The way between is my pick.
 */
public final class SteppeTreeShape {
    /** The two trees. */
    public enum Tree {
        CORKWOOD("corkwood"), ROCK_FIG("rock_fig");

        /** Its name in the tree book. */
        public final String kind;

        Tree(String kind) {
            this.kind = kind;
        }
    }

    /** The page's forms; a dead corkwood is its bottle fork bare. */
    public enum Form {
        SAPLING(Tree.CORKWOOD), YOUNG(Tree.CORKWOOD), FORM_A(Tree.CORKWOOD), FORM_B(Tree.CORKWOOD), ANCIENT(Tree.CORKWOOD),
        FIG_SAPLING(Tree.ROCK_FIG), CLIFF_HUGGER(Tree.ROCK_FIG), ANCIENT_FIG(Tree.ROCK_FIG);

        public final Tree tree;

        Form(Tree tree) {
            this.tree = tree;
        }

        public boolean old() {
            return this == ANCIENT || this == ANCIENT_FIG;
        }
    }

    /** The page's leaves: the fig's red young tips, the crown, its shaded underside. */
    public enum Leaf {
        FLUSH, MAIN, SHADE
    }

    /**
     * One tree standing: its wood in quarters of a block from its foot block's corner, its leaves in blocks, a fig's single
     * leaves hanging under them, and the wood of its trunk alone.
     */
    public record Shape(Form form, boolean dead, LongOpenHashSet wood, Long2ObjectOpenHashMap<Leaf> leaves, LongOpenHashSet hanging, LongOpenHashSet trunk) {
    }

    /** One corkwood in this many stands dead, one corkwood in this many is an old one (my picks); of the others this share are bottle forks, the rest lean (Neon's card). */
    private static final int DEAD_ONE_IN = 8, OLD_ONE_IN = 8;
    private static final double BOTTLE_FORKS = 0.55;
    /** The share of the figs of new land that are old crown figs (Neon's card). */
    private static final double OLD_FIGS = 0.4;
    /** The ages at which the page's sapling and its young tree end, and how big the grown form is when it takes over. */
    static final double SAPLING_END = 0.25, YOUNG_TO = 0.55, FROM_SIZE = 0.6, FIG_FROM_SIZE = 0.45;
    /** How high a felled one's stump stands at least, in quarters. */
    private static final int STUMP = 3;

    private final double cos, sin;
    /** Added to the numbers the leaves are rolled by (0: the page's own). */
    private final int ragged;
    /** How big the form is drawn (1: the page's), how high its whole trunk is, and how much lower it stands now. */
    private double size = 1;
    private int top, lower;
    private final Long2IntOpenHashMap cells = new Long2IntOpenHashMap();
    private final LongOpenHashSet trunk = new LongOpenHashSet();
    private final Long2ObjectOpenHashMap<Leaf> leaves = new Long2ObjectOpenHashMap<>();
    private final LongOpenHashSet hanging = new LongOpenHashSet();

    private SteppeTreeShape(double yaw, int ragged) {
        cos = JsMath.cos(yaw);
        sin = JsMath.sin(yaw);
        this.ragged = ragged;
    }

    /** The page's own tree, turned by {@code yaw} as the page turns it. */
    public static Shape page(Form form, boolean dead, double yaw) {
        SteppeTreeShape s = new SteppeTreeShape(yaw, 0);
        s.grow(form);
        return s.done(form, dead);
    }

    private Shape done(Form form, boolean dead) {
        if (dead) {
            leaves.clear();
        }
        hanging.removeAll(leaves.keySet());
        return new Shape(form, dead, new LongOpenHashSet(cells.keySet()), leaves, hanging, trunk.isEmpty() ? new LongOpenHashSet(cells.keySet()) : trunk);
    }

    // ---------------------------------------------------------------- the game's trees

    /** What the tree of this number is when grown. */
    public static Form form(Tree tree, long seed) {
        Random r = TreeLife.dice(seed, -501);
        if (tree == Tree.ROCK_FIG) {
            return r.nextDouble() < OLD_FIGS ? Form.ANCIENT_FIG : Form.CLIFF_HUGGER;
        }
        boolean old = r.nextInt(OLD_ONE_IN) == 0;
        boolean fork = r.nextDouble() < BOTTLE_FORKS;
        return dead(tree, seed) ? Form.FORM_A : old ? Form.ANCIENT : fork ? Form.FORM_A : Form.FORM_B;
    }

    /** Whether the tree of this number stands dead for good (only corkwoods: Neon has no dead fig). */
    public static boolean dead(Tree tree, long seed) {
        return tree == Tree.CORKWOOD && TreeLife.dice(seed, -503).nextInt(DEAD_ONE_IN) == 0;
    }

    /** A number like this one whose tree can grow up from a seedling: no old and no dead one (as the shepherd's tree). */
    public static long growing(Tree tree, long seed) {
        long s = seed;
        while (dead(tree, s) || form(tree, s).old()) {
            s = s * 1103515245L + 12345 & 0xFFFFFFFFL;
        }
        return s;
    }

    /** How a tree of this number stands round: the page's turn, then quarter turns and maybe a mirror. */
    private record Stand(double yaw, int ragged, boolean mirrored, int turns) {
        static Stand of(long seed) {
            Random r = TreeLife.dice(seed, -502);
            return new Stand((r.nextDouble() - 0.5) * Math.PI / 2, 1 + r.nextInt(1 << 20), r.nextBoolean(), r.nextInt(4));
        }
    }

    /** Which way a leaning corkwood of this number leans, as an angle from east toward south. */
    public static double lean(long seed) {
        Stand s = Stand.of(seed);
        return (s.mirrored() ? -s.yaw() : s.yaw()) + s.turns() * Math.PI / 2;
    }

    /** The tree of this number at an age past the seedling's ({@link TreeLife#YOUNG}). */
    public static Shape at(Tree tree, long seed, double age) {
        Stand stand = Stand.of(seed);
        SteppeTreeShape s = new SteppeTreeShape(stand.yaw(), stand.ragged());
        boolean dead = age >= TreeShapes.GROWN && dead(tree, seed), cork = tree == Tree.CORKWOOD;
        Form form = age < SAPLING_END ? cork ? Form.SAPLING : Form.FIG_SAPLING : age < YOUNG_TO && cork ? Form.YOUNG : form(tree, seed);
        if (age >= (cork ? YOUNG_TO : SAPLING_END)) {
            double from = cork ? YOUNG_TO : SAPLING_END, least = cork ? FROM_SIZE : FIG_FROM_SIZE;
            s.size = Math.min(1, least + (1 - least) * Math.round(20 * Math.min(1, (age - from) / (TreeShapes.GROWN - from))) / 20.0);
        }
        s.grow(form);
        Shape page = s.done(form, dead);
        LongOpenHashSet wood = new LongOpenHashSet(), trunk = new LongOpenHashSet(), hanging = new LongOpenHashSet(), all = new LongOpenHashSet(), inWood = new LongOpenHashSet();
        page.wood().forEach((long c) -> wood.add(CubeTree.turned(c, stand.turns(), stand.mirrored(), 3)));
        page.trunk().forEach((long c) -> trunk.add(CubeTree.turned(c, stand.turns(), stand.mirrored(), 3)));
        Long2ObjectOpenHashMap<Leaf> leaves = new Long2ObjectOpenHashMap<>();
        page.leaves().long2ObjectEntrySet().forEach(e -> leaves.put(CubeTree.turned(e.getLongKey(), stand.turns(), stand.mirrored(), 0), e.getValue()));
        wood.forEach((long c) -> inWood.add(BlockPos.asLong(BlockPos.getX(c) >> 2, BlockPos.getY(c) >> 2, BlockPos.getZ(c) >> 2)));
        all.addAll(leaves.keySet());
        all.addAll(inWood);
        leaves.keySet().retainAll(CubeTree.reached(all, inWood)); // (a leaf of a ragged edge off by itself hangs on nothing)
        page.hanging().forEach((long c) -> {
            long at = CubeTree.turned(c, stand.turns(), stand.mirrored(), 0);
            if (leaves.containsKey(BlockPos.offset(at, net.minecraft.core.Direction.UP)) && !leaves.containsKey(at) && !inWood.contains(at)) {
                hanging.add(at);
            }
        });
        return new Shape(form, dead, wood, leaves, hanging, trunk);
    }

    /** The trunk's cells the tree hangs by at this age ({@link CubeTree#held}). */
    public static LongOpenHashSet held(Tree tree, long seed, double age) {
        return CubeTree.held(at(tree, seed, age).trunk());
    }

    /** The tree felled at this age ({@link CubeTree#fallen}), its leaves gone. */
    public static CubeTree.Fallen fallen(Tree tree, long seed, double age) {
        Shape s = at(tree, seed, age);
        return CubeTree.fallen(s.wood(), s.trunk(), seed, STUMP, 3);
    }

    // ---------------------------------------------------------------- the page's trees, line for line

    private void grow(Form form) {
        switch (form) {
            case SAPLING -> {
                brush(0.5, 0.375, 0.5, 3, 12);
                bough(2, 2, 0.0, 0, 0.4, 0, 0.15, 1.5, 0.05, 0.55, 2.0, 0.2);
                tuft(0.35, 2.3, 0.1, 1.1, 0.85, 1.1, 11);
            }
            case YOUNG -> {
                post(2);
                brush(0.5, 2.125, 0.5, 3, 12);
                bough(3, 2, 0.40, 0, 1.9, 0, 0.5, 2.6, 0.2, 1.6, 3.8, 0.5);
                bough(3, 2, 0.40, 0, 1.9, 0, -0.4, 2.5, -0.2, -1.3, 3.6, -0.5);
                tuft(1.6, 4.3, 0.5, 1.7, 1.25, 1.6, 21);
                tuft(-1.3, 4.0, -0.5, 1.5, 1.15, 1.4, 29);
            }
            case FORM_A -> {
                post(3);
                flare(2, 3, -0.7, 0.25, 0.35, 0, 0.6, 0);
                flare(2, 3, 0.75, 0.25, -0.35, 0, 0.6, 0);
                flare(2, 3, 0.15, 0.25, 0.72, 0, 0.6, 0);
                bough(3, 2, 0.42, 0, 2.5, 0, 0.85, 3.3, 0.35, 2.4, 4.5, 0.9, 3.4, 5.7, 1.3);
                bough(2, 2, 0.0, 1.7, 4.0, 0.65, 2.1, 5.3, -0.85);
                bough(3, 2, 0.42, 0, 2.6, 0, -0.75, 3.4, -0.25, -2.0, 4.8, -0.7, -3.0, 6.2, -1.0);
                bough(2, 2, 0.0, -1.4, 4.4, -0.5, -1.6, 5.9, 1.0);
                bough(3, 2, 0.38, 0, 2.7, 0, 0.15, 3.8, -0.75, 0.45, 5.5, -1.9, 0.8, 6.7, -2.5);
                tuft(3.2, 6.0, 1.1, 2.1, 1.45, 1.9, 41);
                tuft(2.1, 5.7, -0.9, 1.6, 1.25, 1.5, 47);
                tuft(-2.8, 6.5, -0.8, 2.2, 1.55, 2.0, 53);
                tuft(-1.5, 6.3, 0.9, 1.6, 1.25, 1.6, 59);
                tuft(0.7, 7.1, -2.3, 2.0, 1.45, 1.8, 67);
            }
            case FORM_B -> {
                post(2);
                flare(2, 3, -0.8, 0.25, -0.35, 0, 0.7, 0);
                bough(3, 2, 0.46, 0, 1.6, 0, 0.85, 2.5, 0.15, 1.9, 3.5, 0.35, 3.5, 4.8, 0.7, 4.5, 5.7, 0.9);
                bough(2, 2, 0.0, 2.1, 3.7, 0.4, 2.6, 5.4, -1.3);
                bough(3, 2, 0.35, 0.6, 2.3, 0.1, -0.4, 3.5, 0.8, -1.3, 5.2, 1.5);
                tuft(4.3, 6.0, 0.8, 2.2, 1.45, 2.0, 71);
                tuft(2.5, 5.8, -1.2, 1.9, 1.35, 1.7, 79);
                tuft(-1.2, 5.7, 1.4, 1.8, 1.35, 1.7, 83);
            }
            case ANCIENT -> {
                whole(1, 0, 0);
                whole(0, 0, 1);
                post(4);
                flare(3, 3, 1.1, 0.3, 0.2, 0.3, 1.6, 0.1);
                flare(3, 3, 0.1, 0.3, 1.1, 0.1, 1.6, 0.2);
                flare(2, 3, -0.85, 0.25, -0.5, 0, 1.2, 0);
                bough(3, 2, 0.44, 0, 3.4, 0, 1.1, 4.3, 0.4, 3.0, 5.7, 1.1, 4.2, 7.1, 1.6);
                bough(3, 2, 0.44, 0, 3.5, 0, -0.9, 4.4, -0.35, -2.5, 5.8, -0.9, -3.7, 7.3, -1.4);
                bough(3, 2, 0.40, 0, 3.5, 0, 0.1, 4.7, -1.0, 0.4, 6.4, -2.4, 0.7, 7.9, -3.1);
                bough(3, 2, 0.40, 0, 3.4, 0, -0.2, 4.5, 1.0, -0.5, 6.0, 2.3, -0.8, 7.2, 3.1);
                tuft(4.0, 7.4, 1.5, 2.4, 1.65, 2.2, 101);
                tuft(-3.5, 7.7, -1.3, 2.5, 1.70, 2.2, 107);
                tuft(0.7, 8.3, -2.9, 2.3, 1.60, 2.1, 113);
                tuft(-0.8, 7.7, 3.0, 2.1, 1.50, 2.0, 127);
                tuft(0.4, 8.0, 0.0, 2.0, 1.55, 2.0, 131);
            }
            case FIG_SAPLING -> {
                brush(0.5, 0.375, 0.5, 3, 12);
                bough(2, 2, 0.0, 0, 0.4, 0, 0.2, 1.6, 0.1);
                canopy(0.2, 2.1, 0.1, 1.3, 1.0, 1.3, 201);
            }
            case CLIFF_HUGGER -> {
                post(3);
                bough(3, 2, 0.45, 0, 2.4, 0, 0.85, 3.0, 0.3, 2.4, 3.8, 0.8);
                bough(3, 2, 0.45, 0, 2.4, 0, -0.8, 3.0, -0.3, -2.1, 3.7, -0.7);
                bough(3, 2, 0.45, 0, 2.5, 0, 0.1, 3.1, -0.8, 0.2, 3.9, -2.1);
                bough(3, 2, 0.45, 0, 2.3, 0, 0.2, 2.9, 0.8, 0.6, 3.6, 2.2);
                canopy(2.3, 4.3, 0.8, 2.4, 1.5, 2.2, 211);
                canopy(-1.9, 4.2, -0.7, 2.2, 1.4, 2.1, 223);
                canopy(0.2, 4.6, -1.9, 2.1, 1.4, 2.0, 229);
                canopy(0.5, 4.1, 2.0, 2.1, 1.3, 1.9, 233);
                canopy(0.3, 5.1, 0.1, 2.5, 1.4, 2.3, 241);
            }
            case ANCIENT_FIG -> {
                whole(1, 0, 0);
                whole(0, 0, 1);
                post(4);
                flare(3, 3, 1.0, 0.5, 0.0, 0.25, 1.8, 0.0);
                flare(3, 3, 0.0, 0.5, 1.0, 0.0, 1.8, 0.25);
                bough(3, 2, 0.45, 0, 3.3, 0, 1.1, 4.0, 0.35, 3.2, 4.8, 1.0);
                bough(3, 2, 0.45, 0, 3.4, 0, -1.0, 4.1, -0.35, -3.0, 4.9, -1.0);
                bough(3, 2, 0.45, 0, 3.4, 0, 0.15, 4.2, -1.0, 0.4, 5.0, -3.0);
                bough(3, 2, 0.45, 0, 3.2, 0, -0.2, 3.9, 1.0, -0.5, 4.7, 3.0);
                canopy(3.2, 5.4, 1.0, 2.9, 1.7, 2.6, 251);
                canopy(-2.9, 5.5, -0.9, 2.8, 1.7, 2.5, 257);
                canopy(0.4, 5.7, -2.8, 2.6, 1.6, 2.4, 263);
                canopy(-0.5, 5.2, 2.8, 2.6, 1.6, 2.4, 269);
                canopy(0.2, 6.4, 0.0, 3.2, 1.7, 3.0, 271);
            }
        }
    }

    /** The whole blocks of the trunk over its foot, so many high (a growing one is lower first). */
    private void post(int high) {
        top = high;
        lower = size >= 0.8 ? 0 : Math.min(1, high - 2);
        for (int y = 0; y < high - lower; y++) {
            whole(0, y, 0);
            for (int i = 0; i < 64; i++) {
                trunk.add(BlockPos.asLong(i & 3, 4 * y + (i >> 4), i >> 2 & 3));
            }
        }
    }

    private void whole(int x, int y, int z) {
        for (int i = 0; i < 64; i++) {
            cells.put(BlockPos.asLong(4 * x + (i & 3), 4 * y + (i >> 4), 4 * z + (i >> 2 & 3)), 16);
        }
    }

    private void brush(double x, double y, double z, int quarters, int tier) {
        brush(cells, x, y, z, quarters, tier);
    }

    /** The page's {@code stampBrush}: a cube so many quarters wide round a place, a thicker piece already there kept. */
    private static void brush(Long2IntOpenHashMap cells, double x, double y, double z, int quarters, int tier) {
        int x0 = JsMath.round(x * 4 - quarters * 0.5), y0 = JsMath.round(y * 4 - quarters * 0.5), z0 = JsMath.round(z * 4 - quarters * 0.5);
        for (int dy = 0; dy < quarters; dy++) {
            for (int dz = 0; dz < quarters; dz++) {
                for (int dx = 0; dx < quarters; dx++) {
                    long c = BlockPos.asLong(x0 + dx, y0 + dy, z0 + dz);
                    if (cells.get(c) < tier) {
                        cells.put(c, tier);
                    }
                }
            }
        }
    }

    /** The page's {@code taperPath}: brushes along bent lines, thick up to {@code split} of the way, then thin. */
    static void taper(Long2IntOpenHashMap cells, List<double[]> at, int thick, int thin, double split) {
        double whole = 0, done = 0;
        double[] long_ = new double[at.size() - 1];
        for (int i = 0; i < long_.length; i++) {
            double[] a = at.get(i), b = at.get(i + 1);
            whole += long_[i] = JsMath.hypot(b[0] - a[0], b[1] - a[1], b[2] - a[2]);
        }
        if (whole < 0.01) {
            return;
        }
        for (int i = 0; i < long_.length; i++) {
            double[] a = at.get(i), b = at.get(i + 1);
            int steps = Math.max(3, (int) Math.ceil(long_[i] * 8));
            for (int s = 0; s <= steps; s++) {
                double u = s / (double) steps;
                int quarters = (done + long_[i] * u) / whole <= split ? thick : thin;
                brush(cells, a[0] + (b[0] - a[0]) * u, a[1] + (b[1] - a[1]) * u, a[2] + (b[2] - a[2]) * u, quarters, quarters >= 4 ? 16 : quarters == 3 ? 12 : 8);
            }
            done += long_[i];
        }
    }

    private double[] turned(double x, double y, double z) {
        return new double[] {x * cos - z * sin + 0.5, y, x * sin + z * cos + 0.5};
    }

    /** A place of the crown on a growing tree: nearer its trunk's top, and down with it. */
    private double[] drawn(double x, double y, double z) {
        return size == 1 ? new double[] {x, y, z} : new double[] {x * size, top - lower + (y - top) * size, z * size};
    }

    private void bough(int thick, int thin, double split, double... at) {
        List<double[]> line = new ArrayList<>();
        for (int i = 0; i < at.length; i += 3) {
            double[] p = drawn(at[i], at[i + 1], at[i + 2]);
            line.add(turned(p[0], p[1], p[2]));
        }
        taper(cells, line, thick, thin, split);
    }

    /** A flare of the trunk's foot (a growing tree gets them last). */
    private void flare(int thick, int thin, double x, double y, double z, double tx, double ty, double tz) {
        if (size >= 0.8) {
            taper(cells, List.of(turned(x, y, z), turned(tx, ty, tz)), thick, thin, 0.5);
        }
    }

    /** The page's {@code addTuft}. */
    private void tuft(double x, double y, double z, double wide, double high, double deep, int number) {
        ball(x, y, z, wide, high, deep, number, false);
    }

    /** The page's {@code addCanopy}. */
    private void canopy(double x, double y, double z, double wide, double high, double deep, int number) {
        ball(x, y, z, wide, high, deep, number, true);
    }

    private void ball(double x, double y, double z, double wide, double high, double deep, int number, boolean fig) {
        double[] p = drawn(x, y, z);
        double[] c = turned(p[0], p[1], p[2]);
        double rx = wide * grown(), ry = high * grown(), rz = deep * grown(), cy = p[1];
        int seed = number + ragged;
        for (int dy = -(int) Math.ceil(ry); dy <= Math.ceil(ry); dy++) {
            for (int dz = -(int) Math.ceil(rz); dz <= Math.ceil(rz); dz++) {
                for (int dx = -(int) Math.ceil(rx); dx <= Math.ceil(rx); dx++) {
                    double d = JsMath.hypot(dx / rx, dy / ry, dz / rz);
                    double jitter = (hash(dx + JsMath.round(c[0]), dy + JsMath.round(cy), dz + JsMath.round(c[2]), seed) - 0.5) * (fig ? 0.28 : 0.34);
                    if (d + jitter > 1) {
                        continue;
                    }
                    int lx = (int) Math.floor(c[0] + dx), ly = (int) Math.floor(cy + dy), lz = (int) Math.floor(c[2] + dz);
                    if (!fig && dy < 0 && d > 0.72 && hash(lx, ly, lz, seed + 17) > 0.52) {
                        continue;
                    }
                    leaves.put(BlockPos.asLong(lx, ly, lz), dy < 0 ? Leaf.SHADE
                            : fig && dy >= Math.floor(ry) - 0.5 && hash(lx, ly, lz, seed + 31) > 0.36 ? Leaf.FLUSH : Leaf.MAIN);
                    if (fig && dy == -(int) Math.floor(ry) && d > 0.58 && hash(lx, ly, lz, seed + 53) > 0.64) {
                        hanging.add(BlockPos.asLong(lx, ly - 1, lz));
                    }
                }
            }
        }
    }

    /** A growing crown's balls shrink less than its boughs, so it stays leafy. */
    private double grown() {
        return size == 1 ? 1 : 0.35 + 0.65 * size;
    }

    /** The page's own {@code hash3}: a number from 0 to 1 for a place. */
    static double hash(int x, int y, int z, int seed) {
        int h = x * 374761393 ^ y * (int) 2654435761L ^ z * 668265263 ^ seed * 1442695041;
        h = (h ^ h >>> 13) * 1274126177;
        return Integer.toUnsignedLong(h ^ h >>> 16) / 4294967295.0;
    }
}
