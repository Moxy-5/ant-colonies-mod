package com.antcolonies.savanna.tree.leadwood;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.Set;
import java.util.zip.GZIPInputStream;

import com.antcolonies.savanna.tree.acacia.LimbCubes;
import com.antcolonies.savanna.tree.cube.CubeTree;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.minecraft.core.BlockPos;

import org.junit.jupiter.api.Test;

/**
 * The dead leadwoods ({@link LeadwoodShape}) held to Neon's approved page, cube for cube ({@code
 * leadwood_shapes_page.json.gz}, written by {@code node tools/leadwood_golden.js} from the page's own code; the old giant and
 * the slim pole to the dead forest's, the same way), and the game's own ones checked to be sound trees of the same kind, no two alike.
 */
class LeadwoodShapeTest {
    @Test
    void thePagesTreesCubeForCube() throws Exception {
        int trees = 0;
        try (var in = new InputStreamReader(new GZIPInputStream(getClass().getResourceAsStream("/leadwood_shapes_page.json.gz")), StandardCharsets.UTF_8)) {
            for (JsonElement e : JsonParser.parseReader(in).getAsJsonArray()) {
                JsonObject tree = e.getAsJsonObject();
                LeadwoodShape.Form form = LeadwoodShape.Form.valueOf(tree.get("form").getAsString());
                Set<String> page = new HashSet<>(), here = new HashSet<>();
                tree.getAsJsonArray("cells").forEach(c -> page.add(c.getAsString()));
                for (long c : LeadwoodShape.page(form, tree.get("yaw").getAsDouble(), tree.get("scale").getAsDouble())) {
                    here.add(BlockPos.getX(c) + "," + BlockPos.getY(c) + "," + BlockPos.getZ(c));
                }
                assertEquals(page, here, form + " turned " + tree.get("yaw") + ", " + tree.get("scale") + " times as big");
                trees++;
            }
        }
        assertEquals(20, trees);
    }

    @Test
    void theGamesTreesAreSoundAndNoTwoAlike() {
        StringBuilder said = new StringBuilder("[leadwood] 400 of each: cubes, blocks over the ground, reach from the foot (least, middle, most)\n");
        for (LeadwoodShape.Form form : LeadwoodShape.Form.values()) {
            Set<LongOpenHashSet> seen = new HashSet<>();
            double[] cubes = new double[400], height = new double[400], reach = new double[400];
            int shorter = 0;
            for (int s = 0; s < 400; s++) {
                LongOpenHashSet cells = LeadwoodShape.grown(form, s * 7919L + 3);
                assertTrue(seen.add(cells), form + " " + s + " is another's twin");
                assertEquals(cells.size(), CubeTree.joined(cells).size(), form + " " + s + " is in pieces");
                boolean ground = false;
                for (long c : cells) {
                    assertTrue(BlockPos.getY(c) >= 0, "wood under the ground");
                    ground |= BlockPos.getY(c) == 0;
                    height[s] = Math.max(height[s], (BlockPos.getY(c) + 1) / 4.0);
                    reach[s] = Math.max(reach[s], Math.hypot((BlockPos.getX(c) + 0.5) / 4.0 - 0.5, (BlockPos.getZ(c) + 0.5) / 4.0 - 0.5));
                }
                assertTrue(ground, form + " " + s + " does not touch the ground");
                cubes[s] = cells.size();
                double told = LeadwoodShape.reach(form, s * 7919L + 3), along = 0;
                for (long c : cells) {
                    along = Math.max(along, Math.max(Math.abs((BlockPos.getX(c) + 0.5) / 4.0 - 0.5), Math.abs((BlockPos.getZ(c) + 0.5) / 4.0 - 0.5)));
                }
                assertTrue(told > along - 0.9, form + " " + s + " reaches " + along + " blocks, told as " + told);
                shorter += told > along + 0.9 ? 1 : 0; // (a twig that hung by a corner is left out of the tree)
            }
            assertTrue(shorter < 20, shorter + " " + form + " reach less far than told");
            for (double[] of : new double[][] {cubes, height, reach}) {
                java.util.Arrays.sort(of);
            }
            said.append(String.format("  %-8s %4.0f %4.0f %4.0f    %4.1f %4.1f %4.1f    %4.1f %4.1f %4.1f%n", form, cubes[0], cubes[200], cubes[399],
                    height[0], height[200], height[399], reach[0], reach[200], reach[399]));
            switch (form) {
                case SENTINEL -> assertTrue(height[0] > 4 && height[200] > 7 && height[399] < 12, "a sentinel's height");
                case STAG -> assertTrue(height[0] > 2.5 && height[399] < 8, "a stag's height");
                case TRUNK -> assertTrue(height[399] < 3 && reach[0] > 2.5 && reach[399] < 6, "a fallen trunk's size");
                case GIANT -> assertTrue(height[0] > 7 && height[200] > 11 && height[399] < 19 && reach[399] < 12, "an old giant's size");
                case POLE -> assertTrue(height[0] > 4 && height[200] > 5 && height[399] < 8 && reach[399] < 3, "a slim pole's size");
            }
        }
        System.out.print(said);
    }

    /**
     * A standing tree cut down: a stump about a block high where it stood, the rest lying one way in one piece, its trunk
     * on the ground, most of its wood with it; and the cells it hangs by are of its trunk, well above the stump.
     */
    @Test
    void aFelledTreeLiesWholeBesideItsStump() {
        double least = 1, longest = 0, highest = 0;
        LeadwoodShape.Form[] told = {LeadwoodShape.Form.GIANT, LeadwoodShape.Form.POLE, LeadwoodShape.Form.STAG, LeadwoodShape.Form.SENTINEL};
        for (int s = 0; s < 800; s++) { // (the first half as before the dead forest, their form by the dice)
            long seed = s < 400 ? s * 7919L + 3 : LeadwoodShape.seed(told[s & 3], s * 7919L + 3);
            assertTrue(s < 400 || LeadwoodShape.form(seed) == told[s & 3], "a seed of another form");
            LongOpenHashSet standing = LeadwoodShape.grown(LeadwoodShape.form(seed), seed);
            CubeTree.Fallen fallen = LeadwoodShape.fallen(seed);
            assertTrue(!fallen.stump().isEmpty(), s + " left no stump");
            assertEquals(fallen.log().size(), CubeTree.joined(fallen.log()).size(), s + " lies in pieces");
            for (long c : fallen.stump()) {
                assertTrue(BlockPos.getY(c) < 7, s + "'s stump is " + BlockPos.getY(c) + " quarters high");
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
            least = Math.min(least, (fallen.log().size() + fallen.stump().size()) / (double) standing.size());
            LongOpenHashSet held = LeadwoodShape.held(seed);
            assertTrue(!held.isEmpty(), s + " hangs by nothing");
            for (long c : held) {
                assertTrue(standing.contains(c) && BlockPos.getY(c) >= 5, s + " is held at " + BlockPos.getY(c));
            }
        }
        System.out.printf("[leadwood] felled: at least %.0f%% of the wood lies there, up to %.1f blocks long and %.1f high%n", 100 * least, longest, highest);
        assertTrue(least > 0.4, "a felled tree keeps only " + least + " of its wood");
    }

    /** What a tree costs to draw, in faces (a grown acacia draws 7,000 to 9,500, {@code AcaciaFacesTest}): a whole grove stays under one. */
    @Test
    void aGroveDrawsLessThanOneAcacia() {
        StringBuilder said = new StringBuilder("[leadwood] faces drawn and blocks of wood, the middle and the most of 200 trees\n");
        for (LeadwoodShape.Form form : LeadwoodShape.Form.values()) {
            int[] faces = new int[200], blocks = new int[200];
            for (int s = 0; s < 200; s++) {
                var at = new it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap<LimbCubes.Builder>();
                for (long c : LeadwoodShape.grown(form, s * 7919L + 3)) {
                    int x = BlockPos.getX(c), y = BlockPos.getY(c), z = BlockPos.getZ(c);
                    at.computeIfAbsent(BlockPos.asLong(x >> 2, y >> 2, z >> 2), k -> new LimbCubes.Builder()).put(x & 3, y & 3, z & 3, 0);
                }
                var wood = new it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap<LimbCubes>();
                at.forEach((k, b) -> wood.put((long) k, b.build()));
                int[][] to = { { 1, 0, 0 }, { -1, 0, 0 }, { 0, 1, 0 }, { 0, -1, 0 }, { 0, 0, 1 }, { 0, 0, -1 } };
                for (var e : wood.long2ObjectEntrySet()) {
                    int[] covered = new int[6];
                    for (int d = 0; d < 6; d++) {
                        LimbCubes n = wood.get(BlockPos.offset(e.getLongKey(), to[d][0], to[d][1], to[d][2]));
                        covered[d] = n != null ? n.sidePattern(d ^ 1) : d == 3 && BlockPos.getY(e.getLongKey()) == 0 ? 0xFFFF : 0;
                    }
                    faces[s] += e.getValue().faces(covered).size();
                }
                blocks[s] = wood.size();
            }
            java.util.Arrays.sort(faces);
            java.util.Arrays.sort(blocks);
            said.append(String.format("  %-8s faces %4d %4d   blocks %3d %3d%n", form, faces[100], faces[199], blocks[100], blocks[199]));
            assertTrue(faces[100] < 1400, form + " draws " + faces[100] + " faces");
        }
        System.out.print(said);
    }
}
