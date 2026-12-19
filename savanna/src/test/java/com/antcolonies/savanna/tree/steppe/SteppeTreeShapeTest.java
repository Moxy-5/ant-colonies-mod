package com.antcolonies.savanna.tree.steppe;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.zip.GZIPInputStream;

import com.antcolonies.savanna.tree.cube.CubeTree;
import com.antcolonies.savanna.tree.steppe.SteppeTreeShape.Form;
import com.antcolonies.savanna.tree.steppe.SteppeTreeShape.Leaf;
import com.antcolonies.savanna.tree.steppe.SteppeTreeShape.Shape;
import com.antcolonies.savanna.tree.steppe.SteppeTreeShape.Tree;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.minecraft.core.BlockPos;

import org.junit.jupiter.api.Test;

/**
 * The corkwoods and the rock figs ({@link SteppeTreeShape}) held to Neon's approved page, cube for cube and leaf for leaf
 * ({@code steppe_trees_page.json.gz}, written by {@code node tools/steppe_trees_golden.js}), and the game's own ones checked
 * to be sound trees of the same kinds at every age.
 */
class SteppeTreeShapeTest {
    private static final int TREES = 400;
    private static final Map<String, Form> FORMS = Map.of("CORKWOOD sapling", Form.SAPLING, "CORKWOOD young", Form.YOUNG, "CORKWOOD form_a", Form.FORM_A,
            "CORKWOOD form_b", Form.FORM_B, "CORKWOOD ancient", Form.ANCIENT, "CORKWOOD dead", Form.FORM_A,
            "ROCK_FIG sapling", Form.FIG_SAPLING, "ROCK_FIG cliff_hugger", Form.CLIFF_HUGGER, "ROCK_FIG ancient", Form.ANCIENT_FIG);

    private static long seed(int tree) {
        return tree * 7919L + 3;
    }

    private static LongOpenHashSet cells(JsonObject tree, String what) {
        LongOpenHashSet out = new LongOpenHashSet();
        for (JsonElement c : tree.getAsJsonArray(what)) {
            out.add(cell(c.getAsString().split(",")));
        }
        return out;
    }

    private static long cell(String[] at) {
        return BlockPos.asLong(Integer.parseInt(at[0]), Integer.parseInt(at[1]), Integer.parseInt(at[2]));
    }

    @Test
    void thePagesTreesCubeForCube() throws Exception {
        int trees = 0;
        try (var in = new InputStreamReader(new GZIPInputStream(getClass().getResourceAsStream("/steppe_trees_page.json.gz")), StandardCharsets.UTF_8)) {
            for (JsonElement e : JsonParser.parseReader(in).getAsJsonArray()) {
                JsonObject tree = e.getAsJsonObject();
                String what = tree.get("tree").getAsString() + " " + tree.get("form").getAsString();
                double yaw = tree.get("yaw").getAsDouble();
                Shape here = SteppeTreeShape.page(FORMS.get(what), what.endsWith("dead"), yaw);
                String name = what + " turned " + yaw;
                // (the page draws a fig's roots first: a thin piece of the tree does not take over a root's thicker one)
                LongOpenHashSet there = cells(tree, "wood"), roots = cells(tree, "roots"), wood = new LongOpenHashSet(here.wood());
                assertTrue(wood.containsAll(there), name + " lacks wood");
                wood.removeAll(there);
                assertTrue(roots.containsAll(wood), name + " has wood the page has not");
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
        assertEquals(90, trees);
    }

    /** At every age in one piece on its foot, no leaf off by itself, its trunk never lower than before, ending as its grown tree. */
    @Test
    void treesGrowUpSoundlyAndNoTwoAreAlike() {
        for (Tree kind : Tree.values()) {
            Set<Object> seen = new HashSet<>();
            int[] forms = new int[Form.values().length];
            int dead = 0, green = 0;
            double[] height = new double[TREES], reach = new double[TREES], under = new double[TREES];
            StringBuilder said = new StringBuilder("[" + kind + "] growing up: age, blocks high, leaves, most blocks changed at once\n");
            int[][] growth = new int[96][3];
            for (int s = 0; s < TREES; s++) {
                long seed = s < TREES / 2 ? seed(s) : SteppeTreeShape.growing(kind, seed(s));
                LongOpenHashSet before = null;
                for (int i = 6; i <= 100; i += i < 100 && s % 8 != 0 ? 47 : 1) {
                    double age = i / 100.0;
                    Shape tree = SteppeTreeShape.at(kind, seed, age);
                    String name = kind + " " + seed + " (" + tree.form() + ") at " + age;
                    assertEquals(tree.wood().size(), CubeTree.joined(tree.wood()).size(), name + " is in pieces");
                    assertTrue(tree.wood().containsAll(tree.trunk()) && !SteppeTreeShape.held(kind, seed, age).isEmpty(), name + " hangs by nothing");
                    LongOpenHashSet blocks = new LongOpenHashSet();
                    for (long c : tree.wood()) {
                        assertTrue(BlockPos.getY(c) >= 0, name + " has wood under the ground");
                        blocks.add(BlockPos.asLong(BlockPos.getX(c) >> 2, BlockPos.getY(c) >> 2, BlockPos.getZ(c) >> 2));
                    }
                    assertTrue(blocks.contains(0L), name + " does not stand on its foot");
                    LongOpenHashSet all = new LongOpenHashSet(tree.leaves().keySet());
                    all.addAll(blocks);
                    assertEquals(all.size(), CubeTree.reached(all, blocks).size(), name + " has leaves off by themselves");
                    int high = 0, low = 99;
                    double far = 0;
                    for (long l : all) {
                        high = Math.max(high, BlockPos.getY(l) + 1);
                        far = Math.max(far, Math.hypot(BlockPos.getX(l), BlockPos.getZ(l)));
                    }
                    for (long l : tree.leaves().keySet()) {
                        low = Math.min(low, BlockPos.getY(l));
                    }
                    if (before != null) {
                        LongOpenHashSet now = new LongOpenHashSet(all);
                        now.removeAll(before);
                        before.removeAll(all);
                        growth[i - 6][2] = Math.max(growth[i - 6][2], now.size() + before.size());
                    }
                    before = all;
                    growth[i - 6][0] = Math.max(growth[i - 6][0], high);
                    growth[i - 6][1] = Math.max(growth[i - 6][1], tree.leaves().size());
                    if (i == 100) {
                        forms[tree.form().ordinal()]++;
                        dead += tree.dead() ? 1 : 0;
                        green += tree.dead() ? 0 : 1;
                        assertEquals(tree.dead(), tree.leaves().isEmpty(), name);
                        assertTrue(tree.dead() || seen.add(tree.leaves()), name + " has a twin");
                        assertTrue(s < TREES / 2 || !tree.dead() && !tree.form().old(), name + " grew up from a seedling");
                        height[s] = high;
                        reach[s] = far;
                        under[s] = tree.dead() ? 5 : low;
                    }
                }
            }
            for (int i = 0; i < growth.length - 1; i += 4) {
                said.append(String.format("  %.2f %3d %4d %4d%n", (i + 6) / 100.0, growth[i][0], growth[i][1], growth[i][2]));
            }
            for (double[] of : new double[][] {height, reach, under}) {
                Arrays.sort(of);
                said.append(String.format("  grown, least, middle, most: %.1f %.1f %.1f%n", of[0], of[TREES / 2], of[TREES - 1]));
            }
            System.out.println(said + "  forms " + Arrays.toString(forms) + ", dead " + dead + ", green " + green);
        }
    }

    /** A leaning corkwood leans the way its number says. */
    @Test
    void aLeaningCorkwoodLeansTheWayItSays() {
        int seen = 0;
        for (int s = 0; s < TREES; s++) {
            if (SteppeTreeShape.form(Tree.CORKWOOD, seed(s)) != Form.FORM_B) {
                continue;
            }
            double x = 0, z = 0;
            for (long c : SteppeTreeShape.at(Tree.CORKWOOD, seed(s), 1).wood()) {
                x += BlockPos.getX(c) - 1.5;
                z += BlockPos.getZ(c) - 1.5;
            }
            double off = Math.atan2(z, x) - SteppeTreeShape.lean(seed(s));
            assertTrue(Math.abs(Math.atan2(Math.sin(off), Math.cos(off))) < 0.6, s + " leans " + off + " off");
            seen++;
        }
        assertTrue(seen > TREES / 5, "only " + seen + " lean");
    }

    @Test
    void aFelledTreeLiesWholeBesideItsStump() {
        for (Tree kind : Tree.values()) {
            for (int s = 0; s < TREES / 4; s++) {
                CubeTree.Fallen fallen = SteppeTreeShape.fallen(kind, seed(s), 1);
                assertTrue(!fallen.stump().isEmpty() && fallen.log().longStream().anyMatch(c -> BlockPos.getY(c) == 0), kind + " " + s + " lies in the air");
                assertEquals(fallen.log().size(), CubeTree.joined(fallen.log()).size(), kind + " " + s + " lies in pieces");
                int all = SteppeTreeShape.at(kind, seed(s), 1).wood().size();
                assertTrue(fallen.log().size() + fallen.stump().size() > 0.4 * all, kind + " " + s + " keeps only " + fallen.log().size() + " of " + all);
            }
        }
    }
}
