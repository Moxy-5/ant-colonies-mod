package com.antcolonies.savanna.tree.river;

import java.io.IOException;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

import com.antcolonies.savanna.tree.TreeLife;
import com.antcolonies.savanna.tree.TreeShapes;
import com.antcolonies.savanna.tree.acacia.JsMath;
import com.antcolonies.savanna.tree.cube.CubeBrush;
import com.antcolonies.savanna.tree.cube.CubeTree;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongArrayList;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;

/**
 * The shapes of the highland rivers' five trees as Neon's approved page grows them ({@code
 * references/rocky_steppe/river_groves_pass2_studio.html}, {@code buildTree}; {@code docs/plans/highland.md}, step 5). What the page
 * lays for each form (whole blocks, boughs along bent lines, balls of leaves) is read from {@code trees/river_trees.json}, which
 * {@code node tools/river_trees_golden.js} takes out of the page; this lays it as the page does. {@link #page} is the page's own
 * tree at any turn, held to it cell for cell by the build's check; {@link #at} a tree of the game's: one of those by its seed, its
 * leaves ragged in its own way. Plain code, no game in it.
 *
 * <p>Growing up (the way between is my pick, as the corkwood's): the page's sapling, its young tree, then its grown one growing out
 * of its trunk, its boughs longer and its crown wider to the end.
 */
public final class RiverTreeShape {
    /** The five trees. */
    public enum Tree {
        RIVER_WILLOW("river_willow"), WATERBERRY("waterberry"), WILD_OLIVE("wild_olive"), RIVER_BUSHWILLOW("river_bushwillow"), FEVER_TREE("fever_tree");

        /** Its name in the tree book and on its blocks. */
        public final String kind;

        Tree(String kind) {
            this.kind = kind;
        }
    }

    /** The page's forms; {@code DEAD} is the first grown form bare, its top snapped. */
    public enum Form {
        SAPLING, YOUNG, FORM_A, FORM_B, ANCIENT, DEAD
    }

    /** The page's leaves: a crown's own, its underside, and the odd ones among them (a waterberry's fruiting, a bushwillow's russet). */
    public enum Leaf {
        MAIN, SHADE, ODD
    }

    /**
     * One tree standing: its wood in quarters of a block from its foot block's corner, its leaves in blocks, a willow's leaves hanging
     * under them, and the wood of its trunk alone.
     */
    public record Shape(Form form, LongOpenHashSet wood, Long2ObjectOpenHashMap<Leaf> leaves, LongOpenHashSet hanging, LongOpenHashSet trunk) {
        public boolean dead() {
            return form == Form.DEAD;
        }
    }

    /** One tree in this many stands dead, one in this many is an old one (as the page stands them by its rivers). */
    private static final int DEAD_ONE_IN = 22, OLD_ONE_IN = 7;
    /** The ages at which the sapling and the young tree end, and how big the grown form is when it takes over. */
    static final double SAPLING_END = 0.25, YOUNG_TO = 0.55, FROM_SIZE = 0.6;
    /** A growing tree as big as this has its roots and its whole trunk. */
    private static final double WHOLE_TRUNK = 0.8;
    /** How high a felled one's stump stands at least, in quarters. */
    private static final int STUMP = 3;

    private static final Map<Tree, Map<Form, JsonArray>> LAID = read();

    private static Map<Tree, Map<Form, JsonArray>> read() {
        try (var in = new InputStreamReader(RiverTreeShape.class.getResourceAsStream("/assets/antcolonies/trees/river_trees.json"), StandardCharsets.UTF_8)) {
            JsonObject all = JsonParser.parseReader(in).getAsJsonObject();
            Map<Tree, Map<Form, JsonArray>> out = new EnumMap<>(Tree.class);
            for (Tree tree : Tree.values()) {
                Map<Form, JsonArray> forms = new EnumMap<>(Form.class);
                for (Form form : Form.values()) {
                    forms.put(form, all.getAsJsonObject(tree.kind).getAsJsonArray(form.name().toLowerCase(java.util.Locale.ROOT)));
                }
                out.put(tree, forms);
            }
            return out;
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private final double cos, sin;
    /** Added to the numbers the leaves are rolled by (0: the page's own). */
    private final int ragged;
    /** How big the form is drawn (1: the page's), how high its whole trunk is, and how much lower it stands now. */
    private double size = 1;
    private int top, lower;
    private final Long2IntOpenHashMap cells = new Long2IntOpenHashMap();
    private final LongOpenHashSet trunk = new LongOpenHashSet(), hanging = new LongOpenHashSet();
    private final Long2ObjectOpenHashMap<Leaf> leaves = new Long2ObjectOpenHashMap<>();

    private RiverTreeShape(double yaw, int ragged) {
        cos = JsMath.cos(yaw);
        sin = JsMath.sin(yaw);
        this.ragged = ragged;
    }

    /** The page's own tree, turned by {@code yaw} as the page turns it. */
    public static Shape page(Tree tree, Form form, double yaw) {
        RiverTreeShape s = new RiverTreeShape(yaw, 0);
        s.lay(tree, form);
        return s.done(form);
    }

    private Shape done(Form form) {
        hanging.removeAll(leaves.keySet());
        return new Shape(form, new LongOpenHashSet(cells.keySet()), leaves, hanging, trunk.isEmpty() ? new LongOpenHashSet(cells.keySet()) : trunk);
    }

    // ---------------------------------------------------------------- the game's trees

    /** What the tree of this number is when grown. */
    public static Form form(long seed) {
        Random r = TreeLife.dice(seed, -521);
        boolean dead = r.nextInt(DEAD_ONE_IN) == 0, old = r.nextInt(OLD_ONE_IN) == 0;
        return dead ? Form.DEAD : old ? Form.ANCIENT : r.nextBoolean() ? Form.FORM_A : Form.FORM_B;
    }

    /** A number like this one whose tree can grow up from a seedling: no old and no dead one (as the shepherd's tree). */
    public static long growing(long seed) {
        long s = seed;
        while (form(s) == Form.DEAD || form(s) == Form.ANCIENT) {
            s = s * 1103515245L + 12345 & 0xFFFFFFFFL;
        }
        return s;
    }

    /** How a tree of this number stands round: the page's turn, then quarter turns and maybe a mirror. */
    private record Stand(double yaw, int ragged, boolean mirrored, int turns) {
        static Stand of(long seed) {
            Random r = TreeLife.dice(seed, -522);
            return new Stand((r.nextDouble() - 0.5) * Math.PI / 2, 1 + r.nextInt(1 << 20), r.nextBoolean(), r.nextInt(4));
        }
    }

    /** Which way a tree of this number reaches out farthest (a willow's long boughs), as an angle from east toward south. */
    public static double lean(long seed) {
        Stand s = Stand.of(seed);
        return (s.mirrored() ? -s.yaw() : s.yaw()) + s.turns() * Math.PI / 2;
    }

    /** The tree of this number at an age past the seedling's ({@link TreeLife#YOUNG}). What the page roots under its foot is left out: over an edge its roots follow the rock that is there ({@code RockRoots}). */
    public static Shape at(Tree tree, long seed, double age) {
        Stand stand = Stand.of(seed);
        RiverTreeShape s = new RiverTreeShape(stand.yaw(), stand.ragged());
        Form form = age < SAPLING_END ? Form.SAPLING : age < YOUNG_TO ? Form.YOUNG : form(seed);
        if (form == Form.DEAD && age < TreeShapes.GROWN) {
            form = Form.FORM_A;
        }
        if (age >= YOUNG_TO) {
            s.size = Math.min(1, FROM_SIZE + (1 - FROM_SIZE) * Math.round(20 * Math.min(1, (age - YOUNG_TO) / (TreeShapes.GROWN - YOUNG_TO))) / 20.0);
        }
        s.lay(tree, form);
        Shape page = s.done(form);
        LongOpenHashSet wood = new LongOpenHashSet(), trunk = new LongOpenHashSet(), hanging = new LongOpenHashSet(), all = new LongOpenHashSet(), inWood = new LongOpenHashSet();
        page.wood().forEach((long c) -> {
            if (BlockPos.getY(c) >= 0) {
                wood.add(CubeTree.turned(c, stand.turns(), stand.mirrored(), 3));
            }
        });
        page.trunk().forEach((long c) -> trunk.add(CubeTree.turned(c, stand.turns(), stand.mirrored(), 3)));
        Long2ObjectOpenHashMap<Leaf> leaves = new Long2ObjectOpenHashMap<>();
        page.leaves().long2ObjectEntrySet().forEach(e -> leaves.put(CubeTree.turned(e.getLongKey(), stand.turns(), stand.mirrored(), 0), e.getValue()));
        wood.forEach((long c) -> inWood.add(BlockPos.asLong(BlockPos.getX(c) >> 2, BlockPos.getY(c) >> 2, BlockPos.getZ(c) >> 2)));
        all.addAll(leaves.keySet());
        all.addAll(inWood);
        leaves.keySet().retainAll(CubeTree.reached(all, inWood)); // (a leaf of a ragged edge off by itself hangs on nothing)
        LongArrayList down = new LongArrayList();
        page.hanging().forEach((long c) -> down.add(CubeTree.turned(c, stand.turns(), stand.mirrored(), 0)));
        down.sort(Comparator.comparingInt((Long c) -> -BlockPos.getY(c)));
        for (long c : down) { // (from the top: each hangs from a leaf or from the one over it)
            long over = BlockPos.offset(c, Direction.UP);
            if ((leaves.containsKey(over) || hanging.contains(over)) && !leaves.containsKey(c) && !inWood.contains(c)) {
                hanging.add(c);
            }
        }
        return new Shape(form, wood, leaves, hanging, trunk);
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

    // ---------------------------------------------------------------- what the page lays, in its order

    private void lay(Tree tree, Form form) {
        JsonArray laid = LAID.get(tree).get(form);
        for (JsonElement e : laid) {
            JsonArray a = e.getAsJsonArray();
            if (a.get(0).getAsString().equals("block") && a.get(1).getAsInt() == 0 && a.get(3).getAsInt() == 0) {
                top = Math.max(top, a.get(2).getAsInt() + 1);
            }
        }
        lower = size >= WHOLE_TRUNK ? 0 : Math.max(0, Math.min(1, top - 2));
        for (JsonElement e : laid) {
            JsonArray a = e.getAsJsonArray();
            switch (a.get(0).getAsString()) {
                case "block" -> whole(a.get(1).getAsInt(), a.get(2).getAsInt(), a.get(3).getAsInt());
                case "brush" -> {
                    int quarters = a.get(4).getAsInt();
                    CubeBrush.brush(cells, a.get(1).getAsDouble(), top == 0 ? a.get(2).getAsDouble() : height(a.get(2).getAsDouble()), a.get(3).getAsDouble(), quarters, quarters == 3 ? 12 : 8);
                }
                case "bough" -> bough(a.get(1).getAsJsonArray(), a.get(2).getAsInt(), a.get(3).getAsInt(), a.get(4).getAsDouble());
                case "leaves" -> ball(a);
                case "drapes" -> drapes(a.get(1).getAsInt(), a.get(2).getAsInt());
                default -> throw new IllegalStateException(a.toString());
            }
        }
    }

    private void whole(int x, int y, int z) {
        boolean post = x == 0 && z == 0;
        if (post && y >= top - lower) {
            return;
        }
        for (int i = 0; i < 64; i++) {
            long c = BlockPos.asLong(4 * x + (i & 3), 4 * y + (i >> 4), 4 * z + (i >> 2 & 3));
            cells.put(c, 16);
            if (post) {
                trunk.add(c);
            }
        }
    }

    private double height(double y) {
        return size == 1 ? y : top - lower + (y - top) * size;
    }

    private double[] turned(double x, double y, double z) {
        return new double[] {x * cos - z * sin + 0.5, y, x * sin + z * cos + 0.5};
    }

    private void bough(JsonArray at, int thick, int thin, double split) {
        List<double[]> line = new ArrayList<>();
        boolean foot = false;
        for (JsonElement e : at) {
            JsonArray p = e.getAsJsonArray();
            foot |= p.get(1).getAsDouble() < 0.45;
        }
        if (foot && size < WHOLE_TRUNK) {
            return; // (a growing tree gets the roots of its foot last)
        }
        for (JsonElement e : at) {
            JsonArray p = e.getAsJsonArray();
            double x = p.get(0).getAsDouble(), y = p.get(1).getAsDouble(), z = p.get(2).getAsDouble();
            line.add(foot || size == 1 ? turned(x, y, z) : turned(x * size, height(y), z * size));
        }
        CubeBrush.taper(cells, line, thick, thin, split);
    }

    /** The page's {@code dome}. A growing crown's balls shrink less than its boughs, so it stays leafy. */
    private void ball(JsonArray a) {
        double grown = size == 1 ? 1 : 0.35 + 0.65 * size;
        double[] c = turned(a.get(1).getAsDouble() * size, 0, a.get(3).getAsDouble() * size);
        double cy = height(a.get(2).getAsDouble()), rx = a.get(4).getAsDouble() * grown, ry = a.get(5).getAsDouble() * grown, rz = a.get(6).getAsDouble() * grown;
        Leaf upper = Leaf.valueOf(a.get(7).getAsString()), under = Leaf.valueOf(a.get(8).getAsString()), odd = Leaf.valueOf(a.get(11).getAsString());
        int seed = a.get(9).getAsInt() + ragged;
        boolean flat = a.get(10).getAsInt() == 1;
        double odds = a.get(12).getAsDouble(), air = a.get(13).getAsDouble();
        for (int dy = -(int) Math.ceil(ry); dy <= Math.ceil(ry); dy++) {
            if (flat && dy < -Math.floor(ry * 0.55)) {
                continue;
            }
            for (int dz = -(int) Math.ceil(rz); dz <= Math.ceil(rz); dz++) {
                for (int dx = -(int) Math.ceil(rx); dx <= Math.ceil(rx); dx++) {
                    double d = JsMath.hypot(dx / rx, dy / ry, dz / rz);
                    double jitter = (CubeBrush.hash(dx + JsMath.round(c[0]), dy + JsMath.round(cy), dz + JsMath.round(c[2]), seed) - 0.5) * air;
                    if (d + jitter > 1) {
                        continue;
                    }
                    int lx = (int) Math.floor(c[0] + dx), ly = (int) Math.floor(cy + dy), lz = (int) Math.floor(c[2] + dz);
                    if (dy < 0 && d > 0.72 && CubeBrush.hash(lx, ly, lz, seed + 17) > 0.55) {
                        continue;
                    }
                    leaves.put(BlockPos.asLong(lx, ly, lz), dy < 0 ? under : CubeBrush.hash(lx, ly, lz, seed + 41) < odds ? odd : upper);
                }
            }
        }
    }

    /** The page's {@code addWillowDrapes}: from the edge of the crown's underside leaves hang one to three blocks, never lower than {@code least}. */
    private void drapes(int least, int number) {
        for (long c : leaves.keySet()) {
            int x = BlockPos.getX(c), y = BlockPos.getY(c), z = BlockPos.getZ(c), beside = 0;
            if (leaves.containsKey(BlockPos.offset(c, Direction.DOWN))) {
                continue;
            }
            for (Direction d : Direction.Plane.HORIZONTAL) {
                beside += leaves.containsKey(BlockPos.offset(c, d)) ? 1 : 0;
            }
            double r = CubeBrush.hash(x, y, z, number + ragged);
            if (beside >= 4 || r <= 0.42 || y < least + 1) {
                continue;
            }
            for (int d = 1; d <= (r > 0.8 ? 3 : r > 0.58 ? 2 : 1) && y - d >= least; d++) {
                hanging.add(BlockPos.asLong(x, y - d, z));
            }
        }
    }
}
