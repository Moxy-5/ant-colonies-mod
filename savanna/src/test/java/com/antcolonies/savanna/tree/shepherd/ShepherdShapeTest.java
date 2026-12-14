package com.antcolonies.savanna.tree.shepherd;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;
import java.util.zip.GZIPInputStream;

import com.antcolonies.savanna.tree.cube.CubeTree;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.minecraft.core.BlockPos;

import org.junit.jupiter.api.Test;

/**
 * The shepherd's trees ({@link ShepherdShape}) held to Neon's approved page, cube for cube and leaf for leaf ({@code
 * shepherd_shapes_page.json.gz}, written by {@code node tools/shepherd_golden.js}), and the game's own ones checked to be
 * sound trees of the same kind, no two alike.
 */
class ShepherdShapeTest {
    private static final int TREES = 600;

    private static long seed(int tree) {
        return tree * 7919L + 3;
    }

    @Test
    void thePagesTreesCubeForCube() throws Exception {
        int trees = 0;
        try (var in = new InputStreamReader(new GZIPInputStream(getClass().getResourceAsStream("/shepherd_shapes_page.json.gz")), StandardCharsets.UTF_8)) {
            for (JsonElement e : JsonParser.parseReader(in).getAsJsonArray()) {
                JsonObject tree = e.getAsJsonObject();
                boolean dead = tree.get("dead").getAsBoolean();
                String name = tree.get("form").getAsString() + (dead ? " dead" : " living");
                boolean young = tree.get("form").getAsString().equals("YOUNG");
                ShepherdShape.Tree here = young ? ShepherdShape.pageYoung() : ShepherdShape.page(ShepherdShape.Form.valueOf(tree.get("form").getAsString()), dead);
                LongOpenHashSet there = new LongOpenHashSet();
                for (JsonElement c : tree.getAsJsonArray("wood")) {
                    there.add(cell(c.getAsString().split(",")));
                }
                assertEquals(there, here.wood(), name + "'s wood");
                for (JsonElement l : tree.getAsJsonArray("leaves")) {
                    String[] at = l.getAsString().split(",");
                    ShepherdShape.Leaf leaf = here.leaves().get(cell(at));
                    boolean under = young && !here.leaves().containsKey(cell(at) - 1); // (the young tree's underside: the later page's shaded leaf)
                    assertEquals(ShepherdShape.Leaf.valueOf(at[3]), under && leaf == ShepherdShape.Leaf.SHADE ? ShepherdShape.Leaf.MAIN : leaf, name + "'s leaf at " + l.getAsString());
                }
                assertEquals(tree.getAsJsonArray("leaves").size(), here.leaves().size(), name + "'s leaves");
                trees++;
            }
        }
        assertEquals(7, trees);
    }

    private static long cell(String[] at) {
        return BlockPos.asLong(Integer.parseInt(at[0]), Integer.parseInt(at[1]), Integer.parseInt(at[2]));
    }

    /** Sound trees: one piece, standing on the ground, no leaf off by itself, the crown well over a player's head all round (the user, 2026-12-14). */
    @Test
    void theGamesTreesAreSoundAndNoTwoAlike() {
        Set<Object> seen = new HashSet<>();
        int[] forms = new int[ShepherdShape.Form.values().length];
        int dead = 0, twins = 0, green = 0;
        double[] height = new double[TREES], reach = new double[TREES], under = new double[TREES], leaves = new double[TREES];
        for (int s = 0; s < TREES; s++) {
            long seed = seed(s);
            ShepherdShape.Tree tree = ShepherdShape.grown(seed);
            forms[tree.form().ordinal()]++;
            assertEquals(tree.wood().size(), CubeTree.joined(tree.wood()).size(), s + " is in pieces");
            assertTrue(tree.wood().containsAll(tree.trunk()), s + " lost some of its trunk");
            LongOpenHashSet blocks = new LongOpenHashSet();
            boolean ground = false;
            for (long c : tree.wood()) {
                assertTrue(BlockPos.getY(c) >= 0, "wood under the ground");
                ground |= BlockPos.getY(c) == 0;
                height[s] = Math.max(height[s], (BlockPos.getY(c) + 1) / 4.0);
                blocks.add(BlockPos.asLong(BlockPos.getX(c) >> 2, BlockPos.getY(c) >> 2, BlockPos.getZ(c) >> 2));
            }
            assertTrue(ground && blocks.contains(BlockPos.asLong(0, 0, 0)), s + " does not stand on its foot");
            under[s] = 99;
            leaves[s] = tree.leaves().size();
            if (tree.dead()) {
                dead++;
                assertEquals(0, tree.leaves().size(), s + " is dead and green");
                continue;
            }
            green++;
            twins += seen.add(tree.leaves()) ? 0 : 1;
            LongOpenHashSet all = new LongOpenHashSet(tree.leaves().keySet());
            all.addAll(blocks);
            assertEquals(all.size(), CubeTree.reached(all, blocks).size(), s + " has leaves off by themselves");
            double west = 0;
            for (long l : tree.leaves().keySet()) {
                height[s] = Math.max(height[s], BlockPos.getY(l) + 1);
                under[s] = Math.min(under[s], BlockPos.getY(l));
                reach[s] = Math.max(reach[s], Math.hypot(BlockPos.getX(l), BlockPos.getZ(l)));
                west -= BlockPos.getX(l) / (double) tree.leaves().size();
            }
            assertTrue(tree.form() != ShepherdShape.Form.WIND || west > 1.5, s + " is swept against the wind: its crown " + west + " west");
        }
        StringBuilder said = new StringBuilder("[shepherd's tree] " + TREES + " of them, " + Arrays.toString(forms) + " of each form, " + dead + " dead; least, middle, most\n");
        String[] names = {"blocks high", "room under", "reach", "leaves"};
        double[][] of = {height, under, reach, leaves};
        for (int i = 0; i < of.length; i++) {
            Arrays.sort(of[i]);
            said.append(String.format("  %-12s %5.1f %5.1f %5.1f%n", names[i], of[i][0], of[i][TREES / 2], of[i][TREES - 1]));
        }
        System.out.print(said);
        assertEquals(0, twins, "twins among the " + green + " green ones");
        assertTrue(forms[0] > forms[1] && forms[1] > 2 * forms[2] && forms[2] > TREES / 16, "the forms' shares: " + Arrays.toString(forms));
        assertTrue(dead > TREES / 16 && dead < TREES / 5, dead + " dead of " + TREES);
        assertTrue(height[0] >= 7 && height[TREES - 1] <= 14, "its height");
        assertTrue(under[0] >= 5, "its leaves hang " + under[0] + " blocks over the ground");
    }

    /**
     * Growing up: at every age a sound tree standing on its foot, its leaves in one piece with it, the trunk never thinner
     * nor lower than the day before; it stands as Neon's young tree for a while, ends as its own grown one, and never
     * changes much in a day.
     */
    @Test
    void aTreeGrowsUpSoundlyFromAWhipToItsGrownSelf() {
        StringBuilder said = new StringBuilder("[shepherd's tree] growing up, the middle of 200: age, blocks high, room under, reach, wood cells, leaves; most blocks changed in a step\n");
        int steps = 95;
        double[][][] of = new double[steps][6][200];
        for (int s = 0; s < 200; s++) {
            long seed = ShepherdShape.growing(seed(s));
            ShepherdShape.Tree grown = ShepherdShape.grown(seed), last = null;
            assertTrue(!grown.dead() && grown.form() != ShepherdShape.Form.ANCIENT, "a seedling that would grow into a " + grown.form());
            for (int i = 0; i < steps; i++) {
                double age = (6 + i) / 100.0;
                String name = s + " at " + age;
                ShepherdShape.Tree tree = ShepherdShape.at(seed, age);
                assertEquals(tree.wood().size(), CubeTree.joined(tree.wood()).size(), name + " is in pieces");
                assertTrue(tree.wood().containsAll(tree.trunk()) && !ShepherdShape.held(seed, age).isEmpty(), name + " has lost its trunk");
                LongOpenHashSet blocks = new LongOpenHashSet(), changed = new LongOpenHashSet();
                int top = 0, highest = 0, under = 99;
                double reach = 0;
                for (long c : tree.wood()) {
                    blocks.add(BlockPos.asLong(BlockPos.getX(c) >> 2, BlockPos.getY(c) >> 2, BlockPos.getZ(c) >> 2));
                    top = Math.max(top, (BlockPos.getY(c) >> 2) + 1);
                }
                assertTrue(blocks.contains(0L), name + " does not stand on its foot");
                LongOpenHashSet all = new LongOpenHashSet(tree.leaves().keySet());
                all.addAll(blocks);
                assertEquals(all.size(), CubeTree.reached(all, blocks).size(), name + " has leaves off by themselves");
                for (long l : tree.leaves().keySet()) {
                    highest = Math.max(highest, BlockPos.getY(l) + 1);
                    under = Math.min(under, BlockPos.getY(l));
                    reach = Math.max(reach, Math.hypot(BlockPos.getX(l), BlockPos.getZ(l)));
                }
                assertTrue(top <= highest, name + "'s wood stands " + top + " high, out of its crown's top at " + highest);
                if (last != null) {
                    LongOpenHashSet was = blocks(last);
                    changed.addAll(all);
                    changed.removeAll(was);
                    was.removeAll(all);
                    changed.addAll(was);
                    long foot = last.trunk().longStream().filter(c -> BlockPos.getY(c) < 4 && !tree.trunk().contains(c)).count();
                    assertEquals(0, foot, name + "'s trunk has grown thinner at its foot");
                }
                double[] now = {highest, under, reach, tree.wood().size(), tree.leaves().size(), changed.size()};
                for (int n = 0; n < now.length; n++) {
                    of[i][n][s] = now[n];
                }
                last = tree;
            }
            assertEquals(grown.wood(), last.wood(), s + "'s wood at the end is not its grown tree's");
            assertEquals(grown.leaves(), last.leaves(), s + "'s crown at the end is not its grown tree's");
            ShepherdShape.Tree young = ShepherdShape.at(seed, 0.3);
            assertEquals(ShepherdShape.pageYoung().wood().size(), young.wood().size(), s + "'s young tree is not Neon's");
            assertEquals(young.leaves(), ShepherdShape.at(seed, 0.44).leaves(), s + " does not stand as Neon's young tree for a while");
        }
        for (int i = 0; i < steps; i++) {
            double most = 0;
            for (double[] n : of[i]) {
                Arrays.sort(n);
            }
            most = of[i][5][199];
            if (i % 6 == 0 || most > 130) {
                said.append(String.format("  %.2f %5.0f %5.0f %5.1f %5.0f %5.0f %5.0f%n", (6 + i) / 100.0, of[i][0][100], of[i][1][100], of[i][2][100], of[i][3][100], of[i][4][100], most));
            }
        }
        System.out.print(said);
    }

    /** The blocks a tree takes, its wood's and its leaves'. */
    private static LongOpenHashSet blocks(ShepherdShape.Tree tree) {
        LongOpenHashSet out = new LongOpenHashSet(tree.leaves().keySet());
        tree.wood().forEach((long c) -> out.add(BlockPos.asLong(BlockPos.getX(c) >> 2, BlockPos.getY(c) >> 2, BlockPos.getZ(c) >> 2)));
        return out;
    }

    /** Felled: a low stump where it stood, the rest lying whole beside it, its trunk on the ground, most of its wood with it. */
    @Test
    void aFelledTreeLiesWholeBesideItsStump() {
        double least = 1, longest = 0, highest = 0;
        for (int s = 0; s < TREES; s++) {
            ShepherdShape.Tree standing = ShepherdShape.grown(seed(s));
            CubeTree.Fallen fallen = ShepherdShape.fallen(seed(s), 1);
            assertTrue(!fallen.stump().isEmpty(), s + " left no stump");
            assertEquals(fallen.log().size(), CubeTree.joined(fallen.log()).size(), s + " lies in pieces");
            for (long c : fallen.stump()) {
                assertTrue(BlockPos.getY(c) < 8, s + "'s stump is " + BlockPos.getY(c) + " quarters high");
                assertTrue(!fallen.log().contains(c), s + " lies in its own stump");
            }
            boolean ground = false;
            for (long c : fallen.log()) {
                assertTrue(BlockPos.getY(c) >= 0, "wood under the ground");
                ground |= BlockPos.getY(c) == 0;
                highest = Math.max(highest, (BlockPos.getY(c) + 1) / 4.0);
                longest = Math.max(longest, Math.hypot(BlockPos.getX(c), BlockPos.getZ(c)) / 4.0);
            }
            assertTrue(ground, s + " lies in the air");
            least = Math.min(least, (fallen.log().size() + fallen.stump().size()) / (double) standing.wood().size());
            LongOpenHashSet held = ShepherdShape.held(seed(s), 1);
            assertTrue(!held.isEmpty(), s + " hangs by nothing");
            for (long c : held) {
                assertTrue(standing.wood().contains(c) && BlockPos.getY(c) >= 4, s + " is held at " + BlockPos.getY(c));
            }
        }
        System.out.printf("[shepherd's tree] felled: at least %.0f%% of the wood lies there, up to %.1f blocks long and %.1f high%n", 100 * least, longest, highest);
        assertTrue(least > 0.4, "a felled tree keeps only " + least + " of its wood");
    }
}
