package com.antcolonies.savanna.worldgen;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import org.junit.jupiter.api.Test;

/** The whole steppes' places and hills ({@link Steppes}) held to the page ({@code node tools/drylands/steppe_land/golden.js}). */
class SteppesTest {
    /** The made-up climate, as the golden file's. */
    static double[] climate(int i, int j) {
        double x = i * 16, z = j * 16;
        return new double[] {0.3 + 0.1 * (Highland.noise(x / 1300, z / 1300, 20) - 0.5), -0.12 + 0.62 * (Highland.noise(x / 1100, z / 1100, 21) - 0.5),
                0.2 + 0.3 * (Highland.noise(x / 1500, z / 1500, 22) - 0.5),
                Highland.noise(x / 620, z / 620, 23) - 0.5 + 0.3 * (Highland.noise(x / 190, z / 190, 24) - 0.5)};
    }

    /** Each steppe's one river as the page has it: as long, its great falls as high, the same levels stretch by stretch, as wide. */
    @Test
    void thePagesRivers() throws Exception {
        JsonObject page;
        try (var in = new InputStreamReader(getClass().getResourceAsStream("/steppes_page.json"), StandardCharsets.UTF_8)) {
            page = JsonParser.parseReader(in).getAsJsonObject();
        }
        Steppes world = new Steppes(SteppesTest::climate, page.get("seed").getAsLong());
        JsonArray steppes = page.getAsJsonArray("steppes"), rivers = page.getAsJsonArray("rivers");
        int falls = 0;
        for (int q = 0; q < steppes.size(); q++) {
            JsonArray place = steppes.get(q).getAsJsonArray(), want = rivers.get(q).getAsJsonArray();
            int x = place.get(0).getAsInt(), z = place.get(1).getAsInt();
            String at = " of the river of the steppe at " + x + ", " + z;
            Steppes.Steppe s = world.near(x, z).stream().filter(o -> o.x == x && o.z == z).findFirst().orElseThrow();
            HighlandRivers.River river = HighlandRivers.own(world, s, null);
            int n = river.x.length;
            assertEquals(want.get(0).getAsInt(), n, "the length" + at);
            assertEquals(want.get(1).getAsInt(), river.big, "the great falls' height" + at);
            assertEquals(want.get(2).getAsDouble(), river.x[n - 1], 0.02, "the end" + at);
            assertEquals(want.get(3).getAsDouble(), river.z[n - 1], 0.02, "the end" + at);
            JsonArray runs = want.get(4).getAsJsonArray(), half = want.get(5).getAsJsonArray();
            for (int r = 0, k = 0; r < runs.size(); r += 2) {
                for (int end = k + runs.get(r + 1).getAsInt(); k < end; k++) {
                    assertEquals(runs.get(r).getAsInt(), river.level[k], "the level at point " + k + at);
                }
                falls += r > 0 && runs.get(r - 2).getAsInt() - runs.get(r).getAsInt() >= 4 ? 1 : 0;
                assertTrue(r == 0 || runs.get(r).getAsInt() < runs.get(r - 2).getAsInt(), "it runs up" + at);
            }
            for (int k = 0; k < half.size(); k++) {
                assertEquals(half.get(k).getAsDouble(), river.half[k * 25], 0.002, "the width at point " + k * 25 + at);
            }
        }
        assertTrue(falls >= steppes.size(), falls + " great falls on " + steppes.size() + " rivers");
    }

    @Test
    void thePagesSteppes() throws Exception {
        JsonObject page;
        try (var in = new InputStreamReader(getClass().getResourceAsStream("/steppes_page.json"), StandardCharsets.UTF_8)) {
            page = JsonParser.parseReader(in).getAsJsonObject();
        }
        Steppes world = new Steppes(SteppesTest::climate, page.get("seed").getAsLong());
        JsonArray steppes = page.getAsJsonArray("steppes");
        assertTrue(steppes.size() >= 4, steppes.size() + " steppes on the page");
        for (JsonElement e : steppes) {
            JsonArray want = e.getAsJsonArray();
            int x = want.get(0).getAsInt(), z = want.get(1).getAsInt();
            Steppes.Steppe s = world.near(x, z).stream().filter(o -> o.x == x && o.z == z).findFirst().orElse(null);
            assertNotNull(s, "the steppe at " + x + ", " + z);
            assertEquals(want.get(2).getAsDouble(), s.r, 0.001, "its size");
            assertEquals(want.get(3).getAsInt(), s.salt, "its edge's shape");
            assertEquals(want.get(4).getAsInt(), s.river.length, "its river's length, at " + x + ", " + z);
            assertEquals(want.get(5).getAsInt() != 0, s.met, "whether its river meets the savanna's");
            assertEquals(want.get(6).getAsInt(), s.inside);
            assertEquals(want.get(7).getAsInt(), s.beyond);
            assertEquals(want.get(8).getAsDouble(), world.top(s)[0], 0.02, "where its river is born");
            assertEquals(want.get(9).getAsDouble(), world.top(s)[1], 0.02);
        }
        int inside = 0, high = 0;
        for (JsonElement e : page.getAsJsonArray("spots")) {
            JsonArray spot = e.getAsJsonArray();
            int x = spot.get(0).getAsInt(), z = spot.get(1).getAsInt();
            double into = spot.get(2).getAsDouble(), hill = spot.get(3).getAsDouble();
            if (into > -300) { // (farther out another steppe may be the nearer one)
                assertEquals(into, world.into(x, z), 0.01, "how far inside, at " + x + ", " + z);
            }
            assertTrue(world.hill(x, z) >= hill - 0.01, "the hill at " + x + ", " + z + ": " + world.hill(x, z) + ", the page " + hill);
            if (into > -150) {
                assertEquals(hill, world.hill(x, z), 0.01, "the hill at " + x + ", " + z);
            }
            inside += into > 0 ? 1 : 0;
            high += hill > 20 ? 1 : 0;
        }
        assertTrue(inside > 200 && high > 60, inside + " spots inside, " + high + " high up");
    }

    /** The climb is gentle: hardly seen where it begins in the land before the steppe, and never a wall. */
    @Test
    void theClimbIsGentle() {
        Steppes world = new Steppes(SteppesTest::climate, 77);
        double steepest = 0, outside = 0;
        String where = "";
        int far = 0;
        for (int x = -2400; x < 2400; x += 8) {
            for (int z = -2400; z < 2400; z += 8) {
                double here = world.hill(x, z);
                double slope = Math.max(Math.abs(world.hill(x + 8, z) - here), Math.abs(world.hill(x, z + 8) - here)) / 8;
                steepest = Math.max(steepest, slope);
                if (world.into(x, z) < -8 && world.into(x + 8, z) < 0 && world.into(x, z + 8) < 0 && slope > outside) {
                    outside = slope;
                    where = x + ", " + z + ": " + world.into(x, z) + " inside, the hill " + here + ", then " + world.hill(x + 8, z) + " and " + world.hill(x, z + 8);
                }
                if (world.into(x, z) < -Steppes.LEAN - 110) {
                    assertEquals(0, here, 0.05, "no hill far from any steppe, at " + x + ", " + z);
                    far++;
                }
            }
        }
        System.out.printf("[steppes] the steepest climb: a block in %.1f outside a steppe, a block in %.1f inside%n", 1 / outside, 1 / steepest);
        assertTrue(outside < 1.0 / 6, "the climb before a steppe (steepest where it comes down to a river of the savanna), a block in " + 1 / outside + " at " + where);
        assertTrue(steepest < 1.0 / 4, "the steepest climb, a block in " + 1 / steepest);
        assertTrue(far > 1000, far + " spots far from any steppe");
    }
}
