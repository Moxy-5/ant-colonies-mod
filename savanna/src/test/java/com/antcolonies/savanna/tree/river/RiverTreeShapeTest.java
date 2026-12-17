package com.antcolonies.savanna.tree.river;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;
import java.util.zip.GZIPInputStream;

import com.antcolonies.savanna.tree.cube.CubeTree;
import com.antcolonies.savanna.tree.river.RiverTreeShape.Form;
import com.antcolonies.savanna.tree.river.RiverTreeShape.Leaf;
import com.antcolonies.savanna.tree.river.RiverTreeShape.Shape;
import com.antcolonies.savanna.tree.river.RiverTreeShape.Tree;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;

import org.junit.jupiter.api.Test;

/**
 * The highland rivers' five trees ({@link RiverTreeShape}) held to Neon's approved page, cube for cube and leaf for leaf ({@code
 * river_trees_page.json.gz}, written by {@code node tools/river_trees_golden.js}), and the game's own ones checked to be sound trees
 * at every age.
 */
class RiverTreeShapeTest {
    private static final int TREES = 300;

    private static long seed(int tree) {
        return tree * 7919L + 3;
    }

    private static long cell(String[] at) {
        return BlockPos.asLong(Integer.parseInt(at[0]), Integer.parseInt(at[1]), Integer.parseInt(at[2]));
    }

    private static LongOpenHashSet cells(JsonObject tree, String what) {
        LongOpenHashSet out = new LongOpenHashSet();
        for (JsonElement c : tree.getAsJsonArray(what)) {
            out.add(cell(c.getAsString().split(",")));
        }
        return out;
    }

    @Test
    void thePagesTreesCubeForCube() throws Exception {
        int trees = 0;
        try (var in = new InputStreamReader(new GZIPInputStream(getClass().getResourceAsStream("/river_trees_page.json.gz")), StandardCharsets.UTF_8)) {
            for (JsonElement e : JsonParser.parseReader(in).getAsJsonArray()) {
                JsonObject tree = e.getAsJsonObject();
                Tree kind = Tree.valueOf(tree.get("tree").getAsString().toUpperCase(Locale.ROOT));
                Form form = Form.valueOf(tree.get("form").getAsString().toUpperCase(Locale.ROOT));
                double yaw = tree.get("yaw").getAsDouble();
                Shape here = RiverTreeShape.page(kind, form, yaw);
                String name = kind + " " + form + " turned " + yaw;
                assertEquals(cells(tree, "wood"), here.wood(), name + "'s wood");
                Long2ObjectOpenHashMap<Leaf> leaves = new Long2ObjectOpenHashMap<>();
                for (JsonElement l : tree.getAsJsonArray("leaves")) {
                    String[] at = l.getAsString().split(",");
                    leaves.put(cell(at), Leaf.valueOf(at[3]));
                }
                assertEquals(leaves, here.leaves(), name + "'s leaves");
                assertEquals(cells(tree, "drapes"), here.hanging(), name + "'s hanging leaves");
                trees++;
            }
        }
        assertEquals(240, trees);
    }

    /** At every age in one piece on its foot, no leaf off by itself, a willow's strings each from a leaf and two blocks clear of the ground when grown. */
    @Test
    void treesGrowUpSoundlyAndNoTwoAreAlike() {
        for (Tree kind : Tree.values()) {
            Set<Object> seen = new HashSet<>();
            int[] forms = new int[Form.values().length], most = new int[2];
            double[] height = new double[TREES], reach = new double[TREES];
            for (int s = 0; s < TREES; s++) {
                long seed = s < TREES / 2 ? seed(s) : RiverTreeShape.growing(seed(s));
                LongOpenHashSet before = null;
                for (int i = 6; i <= 100; i += i < 100 && s % 10 != 0 ? 47 : 1) {
                    double age = i / 100.0;
                    Shape tree = RiverTreeShape.at(kind, seed, age);
                    String name = kind + " " + seed + " (" + tree.form() + ") at " + age;
                    assertEquals(tree.wood().size(), CubeTree.joined(tree.wood()).size(), name + " is in pieces");
                    assertTrue(tree.wood().containsAll(tree.trunk()) && !RiverTreeShape.held(kind, seed, age).isEmpty(), name + " hangs by nothing");
                    LongOpenHashSet blocks = new LongOpenHashSet();
                    for (long c : tree.wood()) {
                        assertTrue(BlockPos.getY(c) >= 0, name + " has wood under the ground");
                        blocks.add(BlockPos.asLong(BlockPos.getX(c) >> 2, BlockPos.getY(c) >> 2, BlockPos.getZ(c) >> 2));
                    }
                    assertTrue(blocks.contains(0L), name + " does not stand on its foot");
                    LongOpenHashSet all = new LongOpenHashSet(tree.leaves().keySet());
                    all.addAll(blocks);
                    assertEquals(all.size(), CubeTree.reached(all, blocks).size(), name + " has leaves off by themselves");
                    for (long c : tree.hanging()) {
                        long over = BlockPos.offset(c, Direction.UP);
                        assertTrue(!all.contains(c) && (tree.hanging().contains(over) || tree.leaves().containsKey(over)), name + " has a string hanging from nothing");
                        assertTrue(i < 100 || BlockPos.getY(c) >= 2, name + " has a string in the way at " + BlockPos.getY(c));
                    }
                    assertTrue(kind == Tree.RIVER_WILLOW || tree.hanging().isEmpty(), name);
                    if (before != null) {
                        LongOpenHashSet now = new LongOpenHashSet(all);
                        now.removeAll(before);
                        before.removeAll(all);
                        if (now.size() + before.size() > most[0]) {
                            most = new int[] {now.size() + before.size(), i};
                        }
                    }
                    before = all;
                    if (i == 100) {
                        forms[tree.form().ordinal()]++;
                        assertEquals(tree.dead(), tree.leaves().isEmpty(), name);
                        assertTrue(tree.dead() || seen.add(tree.leaves()), name + " has a twin");
                        assertTrue(s < TREES / 2 || !tree.dead() && tree.form() != Form.ANCIENT, name + " grew up from a seedling");
                        for (long l : all) {
                            height[s] = Math.max(height[s], BlockPos.getY(l) + 1);
                            reach[s] = Math.max(reach[s], Math.hypot(BlockPos.getX(l), BlockPos.getZ(l)));
                        }
                    }
                }
            }
            StringBuilder said = new StringBuilder("[" + kind + "] grown up: most blocks changed at once " + most[0] + " at " + most[1] + "%, forms " + Arrays.toString(forms));
            for (double[] of : new double[][] {height, reach}) {
                Arrays.sort(of);
                said.append(String.format("; least, middle, most: %.1f %.1f %.1f", of[0], of[TREES / 2], of[TREES - 1]));
            }
            System.out.println(said);
        }
    }

    /** Where a willow's leaves hang farthest out is the way its number says (so the groves can turn it over the water). */
    @Test
    void aWillowReachesOutTheWayItSays() {
        int far = 0, seen = 0;
        for (int s = 0; s < TREES; s++) {
            Form form = RiverTreeShape.form(seed(s));
            if (form == Form.DEAD) {
                continue;
            }
            double x = 0, z = 0;
            for (long c : RiverTreeShape.at(Tree.RIVER_WILLOW, seed(s), 1).leaves().keySet()) {
                x += BlockPos.getX(c);
                z += BlockPos.getZ(c);
            }
            seen++;
            far += Math.cos(Math.atan2(z, x) - RiverTreeShape.lean(seed(s))) < 0.5 ? 1 : 0;
        }
        assertTrue(far < seen / 10, far + " of " + seen + " reach out another way");
    }

    @Test
    void aFelledTreeLiesWholeBesideItsStump() {
        for (Tree kind : Tree.values()) {
            for (int s = 0; s < TREES / 4; s++) {
                CubeTree.Fallen fallen = RiverTreeShape.fallen(kind, seed(s), 1);
                assertTrue(!fallen.stump().isEmpty() && fallen.log().longStream().anyMatch(c -> BlockPos.getY(c) == 0), kind + " " + s + " lies in the air");
                assertEquals(fallen.log().size(), CubeTree.joined(fallen.log()).size(), kind + " " + s + " lies in pieces");
                int all = RiverTreeShape.at(kind, seed(s), 1).wood().size();
                assertTrue(fallen.log().size() + fallen.stump().size() > 0.4 * all, kind + " " + s + " keeps only " + fallen.log().size() + " of " + all);
            }
        }
    }
}
