package com.antcolonies.savanna.worldgen;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

import com.antcolonies.savanna.tree.leadwood.LeadwoodShape;
import com.antcolonies.savanna.tree.leadwood.LeadwoodShape.Form;

import org.junit.jupiter.api.Test;

/** The dead forest's rule alone, with no game running ({@code docs/plans/deadwood-flats.md}, "The dead forest"): how many trees a chunk has, which, and how far apart. */
class DeadForestTest {
    private record Stands(long tree, int x, int z) {
        private Form form() {
            return LeadwoodShape.form(tree);
        }

        private double reach() {
            return form() == Form.TRUNK ? 3.2 : LeadwoodShape.reach(form(), tree);
        }
    }

    private static int plant(long seed, int cx, int cz, double into, List<Stands> trees) {
        return DeadForest.plant(seed, cx, cz, new DeadForest.Site() {
            @Override
            public double into(int x, int z) {
                return into;
            }

            @Override
            public boolean stand(long tree, int x, int z) {
                return trees.add(new Stands(tree, x, z));
            }
        });
    }

    /** 1 to 3 in every chunk (the user, 2026-12-14: "1-3 is perfect"), each number alike often, thick and thin places wider than a chunk. */
    @Test
    void everyChunkHasOneToThreeTrees() {
        for (long seed : new long[] {1, 424242, -77123456789L}) {
            int[] chunks = new int[4];
            int alike = 0, side = 200;
            for (int cx = -side / 2; cx < side / 2; cx++) {
                for (int cz = -side / 2; cz < side / 2; cz++) {
                    chunks[DeadForest.number(seed, cx, cz)]++;
                    alike += DeadForest.number(seed, cx, cz) == DeadForest.number(seed, cx + 1, cz) ? 1 : 0;
                }
            }
            assertEquals(0, chunks[0]);
            for (int n = DeadForest.FEWEST; n <= DeadForest.MOST; n++) {
                assertTrue(Math.abs(chunks[n] / (double) (side * side) - 1 / 3.0) < 0.05, "chunks of " + n + " trees: " + chunks[n] + " of " + side * side);
            }
            assertTrue(alike > 0.45 * side * side, "no thick stands and thin places: " + alike + " chunks as the one beside them");
        }
    }

    /** On open ground every tree finds its place, in its own chunk, each size its share, none in another's crown but where their boughs cross. */
    @Test
    void theTreesStandApart() {
        long seed = 424242;
        int side = 60, wanted = 0;
        List<Stands> trees = new ArrayList<>();
        for (int cx = 0; cx < side; cx++) {
            for (int cz = 0; cz < side; cz++) {
                int before = trees.size();
                wanted += DeadForest.number(seed, cx, cz);
                int planted = plant(seed, cx, cz, 64, trees);
                assertEquals(trees.size() - before, planted);
                for (Stands t : trees.subList(before, trees.size())) {
                    assertTrue(t.x >> 4 == cx && t.z >> 4 == cz, "a tree in another chunk");
                }
            }
        }
        assertTrue(trees.size() >= wanted * 0.99, trees.size() + " of " + wanted + " trees found a place");
        Map<Form, Integer> forms = new EnumMap<>(Form.class);
        int close = 0;
        double nearest = 99;
        for (int i = 0; i < trees.size(); i++) {
            Stands a = trees.get(i);
            forms.merge(a.form(), 1, Integer::sum);
            for (int k = i + 1; k < trees.size() && (trees.get(k).x >> 4) - (a.x >> 4) < 2; k++) {
                Stands b = trees.get(k);
                double apart = Math.hypot(a.x - b.x, a.z - b.z);
                nearest = Math.min(nearest, apart);
                close += apart < 0.5 * (a.reach() + b.reach()) ? 1 : 0;
            }
        }
        System.out.println("[dead forest] " + trees.size() + " trees of " + wanted + " on " + side * side + " chunks: " + forms + ", the nearest two " + nearest + " blocks apart, " + close + " pairs close");
        assertTrue(nearest > 1.5 && close < trees.size() / 25, "trees stand in each other: " + close + " pairs, the nearest " + nearest + " blocks");
        double all = trees.size();
        assertTrue(forms.get(Form.GIANT) / all > 0.05 && forms.get(Form.GIANT) / all < 0.11, "old giants: " + forms);
        assertTrue(forms.get(Form.POLE) / all > 0.12 && forms.get(Form.POLE) / all < 0.25, "slim poles: " + forms);
        assertTrue(forms.get(Form.SENTINEL) / all > 0.35 && forms.get(Form.STAG) / all > 0.14 && forms.get(Form.TRUNK) / all > 0.09, "the others: " + forms);
    }

    /** Of the places round the dead wood about a quarter gather dust, a quarter grass, half of them nothing, never both; each a few blocks wide. */
    @Test
    void dustOrGrassOrNothingAtATrunksFoot() {
        double dust = 0, grass = 0, changes = 0;
        int side = 600;
        for (int x = 0; x < side; x++) {
            for (int z = 0; z < side; z++) {
                boolean green = DeadForest.grassy(424242, x, z);
                double dusty = DeadForest.dusty(424242, x, z);
                assertTrue(!green || dusty == 0, "dust in the grass");
                dust += dusty;
                grass += green ? 1 : 0;
                changes += green != DeadForest.grassy(424242, x + 1, z) ? 1 : 0;
            }
        }
        double all = side * side;
        assertTrue(dust / all > 0.18 && dust / all < 0.32 && grass / all > 0.18 && grass / all < 0.32, "dust " + dust / all + ", grass " + grass / all);
        assertTrue(changes / all < 0.12, "the places are too small: an edge every " + all / changes + " blocks");
    }

    /** By the flats' edge the forest begins tree by tree, the snapped and lying ones first, and is whole where the gold grass ends. */
    @Test
    void theForestBeginsTreeByTree() {
        double before = -1;
        for (int into = 0; into <= 44; into += 4) {
            List<Stands> trees = new ArrayList<>();
            for (int cx = 0; cx < 30; cx++) {
                for (int cz = 0; cz < 30; cz++) {
                    plant(7, cx, cz, into, trees);
                }
            }
            long whole = trees.stream().filter(t -> t.form() == Form.SENTINEL || t.form() == Form.GIANT).count();
            assertTrue(into > DeadForest.FIRST || trees.isEmpty(), trees.size() + " trees " + into + " blocks in");
            assertTrue(into >= DeadForest.WHOLE || whole == 0, whole + " whole ones " + into + " blocks in");
            assertTrue(trees.size() >= before, "fewer trees farther in");
            before = trees.size();
        }
        assertTrue(before > 1600, "the forest 44 blocks in: " + before + " trees on 900 chunks");
    }
}
