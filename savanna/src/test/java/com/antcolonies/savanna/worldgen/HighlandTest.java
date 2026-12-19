package com.antcolonies.savanna.worldgen;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonParser;

import org.junit.jupiter.api.Test;

/** A steppe's granite shelves ({@link Highland#shelves}) held to the page the user approved ({@code node tools/drylands/steppe_land/golden.js}), and its ground as it is cut. */
class HighlandTest {
    @Test
    void thePagesShelves() throws Exception {
        int shelved = 0, inside = 0;
        try (var in = new InputStreamReader(getClass().getResourceAsStream("/steppes_page.json"), StandardCharsets.UTF_8)) {
            for (JsonElement e : JsonParser.parseReader(in).getAsJsonObject().getAsJsonArray("spots")) {
                JsonArray spot = e.getAsJsonArray();
                int x = spot.get(0).getAsInt(), z = spot.get(1).getAsInt();
                double into = spot.get(2).getAsDouble(), hill = spot.get(3).getAsDouble(), shelf = spot.get(4).getAsDouble();
                if (into < 0) {
                    assertEquals(0, shelf, 0.001, "a shelf outside a steppe on the page, at " + x + ", " + z);
                    continue;
                }
                inside++;
                assertEquals(shelf, Highland.shelves(x, z, hill, into), 0.01, "the shelf at " + x + ", " + z);
                assertTrue(shelf <= Highland.LEDGE + 0.001, "a shelf " + shelf + " over its hill at " + x + ", " + z);
                shelved += Math.abs(shelf) > 0.6 ? 1 : 0;
            }
        }
        assertTrue(inside > 300 && shelved > 60, inside + " spots inside a steppe, " + shelved + " on a shelf");
    }

    /** A steppe's hill as a made-up land for the cut: an even slope, all of it the steppe's, {@code into} blocks inside. */
    private static Highland.Corners slope(double climb, double into) {
        return new Highland.Corners() {
            @Override
            public double[] at(int cx, int cz) {
                double up = 4 + cx * 4 * climb;
                return new double[] {100 + up + Highland.LEDGE, up, 1, into};
            }

            @Override
            public double there(int cx, int cz) {
                return 1;
            }
        };
    }

    /** As it is cut, the ground never steps more than a block from one column to the next, on a gentle hill or a steep one, and its shelves are there. */
    @Test
    void theCutGroundStepsOneBlockAtATime() {
        for (double climb : new double[] {1 / 21.0, 1 / 11.0, 1 / 5.0}) {
            Highland.Corners land = slope(climb, 120);
            int side = 240, flat = 0;
            int[] tops = new int[side * side];
            for (int cx = 0; cx < side / 4; cx++) {
                for (int cz = 0; cz < side / 4; cz++) {
                    double[] cell = Highland.tops(land, cx, cz);
                    for (int i = 0; i < 16; i++) {
                        tops[(cx * 4 + i / 4) * side + cz * 4 + i % 4] = (int) Math.floor(cell[i]);
                    }
                }
            }
            for (int x = 1; x < side; x++) {
                for (int z = 1; z < side; z++) {
                    int here = tops[x * side + z];
                    assertTrue(Math.abs(here - tops[(x - 1) * side + z]) <= 1 && Math.abs(here - tops[x * side + z - 1]) <= 1,
                            "a step of more than a block at " + x + ", " + z + " on a climb of " + climb);
                    flat += here == tops[(x - 1) * side + z] ? 1 : 0;
                }
            }
            assertTrue(flat > side * side * (climb > 0.15 ? 0.6 : 0.8), "only " + flat + " columns level with the one before on a climb of " + climb);
        }
        assertEquals(64, Highland.tops(new Highland.Corners() {
            @Override
            public double[] at(int cx, int cz) {
                return new double[] {100, 0, 0, -50};
            }

            @Override
            public double there(int cx, int cz) {
                return 0;
            }
        }, 3, 3)[5], "a cut where there is no steppe");
    }
}
