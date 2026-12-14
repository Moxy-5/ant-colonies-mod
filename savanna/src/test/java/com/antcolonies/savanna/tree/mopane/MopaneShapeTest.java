package com.antcolonies.savanna.tree.mopane;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import it.unimi.dsi.fastutil.longs.LongArrayList;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;

import org.junit.jupiter.api.Test;

/**
 * The mopanes ({@link MopaneShape}) held to Neon's approved page, block for block ({@code mopane_shapes_page.json}, written by
 * {@code node tools/mopane_golden.js}), and the game's own ones checked to be sound trees of the same kind.
 */
class MopaneShapeTest {
    private static final int TREES = 2000;

    private static long seed(int tree) {
        return tree * 7919L + 3;
    }

    private static LongOpenHashSet cells(JsonArray from) {
        LongOpenHashSet out = new LongOpenHashSet();
        for (JsonElement c : from) {
            String[] at = c.getAsString().split(",");
            out.add(BlockPos.asLong(Integer.parseInt(at[0]), Integer.parseInt(at[1]), Integer.parseInt(at[2])));
        }
        return out;
    }

    @Test
    void thePagesTreesBlockForBlock() throws Exception {
        int trees = 0;
        try (var in = new InputStreamReader(getClass().getResourceAsStream("/mopane_shapes_page.json"), StandardCharsets.UTF_8)) {
            for (JsonElement e : JsonParser.parseReader(in).getAsJsonArray()) {
                JsonObject tree = e.getAsJsonObject();
                boolean dead = tree.get("dead").getAsBoolean();
                MopaneShape.Form form = MopaneShape.Form.valueOf(tree.get("form").getAsString());
                MopaneShape.Tree here = MopaneShape.page(form, MopaneShape.Coat.COPPER, dead);
                assertEquals(cells(tree.getAsJsonArray("wood")), here.wood(), form + "'s wood, dead " + dead);
                assertEquals(cells(tree.getAsJsonArray("leaves")), here.leaves(), form + "'s leaves, dead " + dead);
                trees++;
            }
        }
        assertEquals(6, trees);
    }

    /** Every block of {@code all} reached from {@code from}, over sides only or over edges and corners too. */
    private static LongOpenHashSet reached(LongOpenHashSet all, LongOpenHashSet from, boolean corners) {
        LongOpenHashSet out = new LongOpenHashSet(from);
        LongArrayList todo = new LongArrayList(from);
        while (!todo.isEmpty()) {
            long c = todo.removeLong(todo.size() - 1);
            for (int dx = -1; dx <= 1; dx++) {
                for (int dy = -1; dy <= 1; dy++) {
                    for (int dz = -1; dz <= 1; dz++) {
                        long n = BlockPos.offset(c, dx, dy, dz);
                        if ((corners || Math.abs(dx) + Math.abs(dy) + Math.abs(dz) == 1) && all.contains(n) && out.add(n)) {
                            todo.add(n);
                        }
                    }
                }
            }
        }
        return out;
    }

    @Test
    void theGamesTreesAreSoundAtEveryAge() {
        Map<MopaneShape.Form, Integer> forms = new EnumMap<>(MopaneShape.Form.class);
        Map<MopaneShape.Coat, Integer> coats = new EnumMap<>(MopaneShape.Coat.class);
        Set<Set<Long>> looks = new HashSet<>();
        int dead = 0, sprigs = 0;
        for (int i = 0; i < TREES; i++) {
            long seed = seed(i);
            forms.merge(MopaneShape.form(seed), 1, Integer::sum);
            coats.merge(MopaneShape.coat(seed), 1, Integer::sum);
            for (double age : new double[] {0.1, 0.3, 0.6, 1}) {
                MopaneShape.Tree tree = MopaneShape.at(seed, age);
                String name = "tree " + seed + " at " + age;
                LongOpenHashSet foot = LongOpenHashSet.of(BlockPos.asLong(0, 0, 0));
                assertTrue(tree.wood().containsAll(foot), name + " has no foot");
                assertEquals(tree.wood(), reached(tree.wood(), foot, true), name + "'s wood is not in one piece");
                LongOpenHashSet all = new LongOpenHashSet(tree.wood());
                all.addAll(tree.leaves());
                assertEquals(all, reached(all, tree.wood(), false), name + " has leaves in the air");
                for (long c : all) {
                    assertTrue(BlockPos.getY(c) >= 0 && (BlockPos.getY(c) > 0 || c == 0), name + " lies on the ground");
                }
                assertTrue(tree.reach() <= 4, name + " reaches " + tree.reach());
            }
            MopaneShape.Tree grown = MopaneShape.grown(seed);
            dead += MopaneShape.dead(seed) ? 1 : 0;
            assertEquals(MopaneShape.dead(seed), grown.leaves().isEmpty());
            assertEquals(grown, MopaneShape.grown(MopaneShape.rubbed(seed)), "the rubbed tree is another one");
            looks.add(new HashSet<>(grown.leaves()));
            for (long c : grown.wood()) { // (a dead one's bare boughs: each block beside another or on its edge, none by a corner alone)
                boolean held = !grown.dead();
                for (int d = 0; d < 27 && !held; d++) {
                    int dx = d % 3 - 1, dy = d / 3 % 3 - 1, dz = d / 9 - 1;
                    held = Math.abs(dx) + Math.abs(dy) + Math.abs(dz) - 1 >>> 1 == 0 && grown.wood().contains(BlockPos.offset(c, dx, dy, dz));
                }
                assertTrue(held, "tree " + seed + " has wood hanging by a corner at " + BlockPos.of(c).toShortString());
            }
            List<MopaneShape.Sprig> mistletoe = MopaneShape.mistletoe(seed, grown);
            sprigs += mistletoe.isEmpty() ? 0 : 1;
            for (MopaneShape.Sprig s : mistletoe) {
                long on = s.trunk() == null ? BlockPos.offset(s.at(), Direction.UP) : BlockPos.offset(s.at(), s.trunk());
                assertTrue(s.trunk() == null ? grown.leaves().contains(on) || grown.wood().contains(on) : grown.wood().contains(on), "mistletoe on nothing");
                assertTrue(!grown.leaves().contains(s.at()) && !grown.wood().contains(s.at()), "mistletoe inside the tree");
            }
            MopaneShape.Fallen fallen = MopaneShape.fallen(grown);
            assertEquals(grown.trunk() - 1, fallen.trunk().size(), "the trunk lies short");
            for (long c : fallen.trunk()) {
                assertTrue(BlockPos.getY(c) == 0 && c != 0, "the trunk does not lie on the ground");
            }
        }
        System.out.println("mopanes: " + forms + " " + coats + " dead " + dead + " with mistletoe " + sprigs + " different crowns " + looks.size());
        assertEquals(0.2, forms.get(MopaneShape.Form.SCRUB) / (double) TREES, 0.04);
        assertEquals(0.5, forms.get(MopaneShape.Form.BUSHVELD) / (double) TREES, 0.04);
        assertEquals(0.3, coats.get(MopaneShape.Coat.OLIVE) / (double) TREES, 0.04);
        assertTrue(dead > TREES * 0.05 && dead < TREES * 0.1 && sprigs > TREES * 0.08);
        assertTrue(looks.size() > TREES / 2, "too many look alike: " + looks.size());
    }
}
