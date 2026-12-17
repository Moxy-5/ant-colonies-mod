package com.antcolonies.savanna.worldgen;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonParser;

import org.junit.jupiter.api.Test;

/** The climb to the highland ({@link Highland}) held to the page the user shaped ({@code node tools/drylands/highland/golden.js}). */
class HighlandTest {
    private static double climate(int x, int z) {
        return Highland.inside(0.25 + 0.5 * Highland.noise(x / 900.0, z / 900.0, 11), -0.35 + 0.5 * Highland.noise(x / 700.0, z / 700.0, 12),
                0.05 + 0.5 * Highland.noise(x / 800.0, z / 800.0, 13));
    }

    @Test
    void thePagesClimb() throws Exception {
        Highland.Grid grid = new Highland.Grid(HighlandTest::climate);
        int high = 0, ledges = 0;
        try (var in = new InputStreamReader(getClass().getResourceAsStream("/highland_climb_page.json"), StandardCharsets.UTF_8)) {
            for (JsonElement e : JsonParser.parseReader(in).getAsJsonArray()) {
                JsonArray spot = e.getAsJsonArray();
                int x = spot.get(0).getAsInt(), z = spot.get(1).getAsInt();
                double up = spot.get(2).getAsDouble(), step = spot.get(3).getAsDouble();
                assertEquals(up, grid.at(x, z), 0.01, "the rise at " + x + ", " + z);
                assertEquals(step, Highland.step(x, z, up, Highland.smooth(2, 6, up)), 0.01, "the ledges at " + x + ", " + z);
                high += up > 10 ? 1 : 0;
                ledges += Math.abs(step) > 1 ? 1 : 0;
            }
        }
        assertTrue(high > 300 && ledges > 100, high + " spots high up, " + ledges + " by a ledge");
    }

    /** A column that is a hill's ground: never more than half a ledge off the even climb, and no climb where there is no steppe. */
    @Test
    void aLedgeIsThreeHighAtMost() {
        for (int x = -300; x < 300; x++) {
            for (int z = -300; z < 300; z += 7) {
                assertTrue(Math.abs(Highland.step(x, z, 5 + (x + 300) / 25.0, 1)) <= Highland.LEDGE, "at " + x + ", " + z);
            }
        }
        assertEquals(0, new Highland.Grid((x, z) -> -0.2).at(1234, -777));
    }
}
