package com.antcolonies.savanna.block;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;

import org.junit.jupiter.api.Test;

import com.antcolonies.savanna.block.burrow.SpiderBurrowRing;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import net.minecraft.core.Direction;

/**
 * The spider dig's model files (written by {@code tools/spider_burrow_blocks.py}, {@code dig_models}; the look the user approved on its page,
 * 2026-12-05) are the shapes the game gives its blocks ({@link SpiderBurrowRing#dugHeight}): each pixel column's earth as
 * high as the shape's, and a side cut turned to its open side by its block state as its shape is (the game tests never
 * load models).
 */
class SpiderDigModelsTest {
    private static final String ASSETS = "/assets/antcolonies/";

    private static JsonObject json(String path) throws Exception {
        try (InputStream in = SpiderDigModelsTest.class.getResourceAsStream(ASSETS + path)) {
            assertNotNull(in, "no file " + path);
            return JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
        }
    }

    /** Each pixel column's earth height in a model (its elements all stand on the block's floor), -1 where covered twice. */
    private static int[][] heights(String model) throws Exception {
        int[][] h = new int[16][16];
        for (JsonElement e : json("models/block/" + model + ".json").getAsJsonArray("elements")) {
            JsonObject el = e.getAsJsonObject();
            var from = el.getAsJsonArray("from");
            var to = el.getAsJsonArray("to");
            assertEquals(0.0, from.get(1).getAsDouble(), model + ": an element off the floor");
            for (int x = (int) from.get(0).getAsDouble(); x < (int) to.get(0).getAsDouble(); x++) {
                for (int z = (int) from.get(2).getAsDouble(); z < (int) to.get(2).getAsDouble(); z++) {
                    h[x][z] = h[x][z] == 0 ? (int) to.get(1).getAsDouble() : -1;
                }
            }
        }
        return h;
    }

    @Test
    void theTopCutsModelsAreTheirShapes() throws Exception {
        for (String cut : new String[] {"top_grass", "top"}) {
            for (int d = 1; d <= 4; d++) {
                int[][] h = heights("spider_dig_" + cut + "_" + d);
                for (int x = 0; x < 16; x++) {
                    for (int z = 0; z < 16; z++) {
                        assertEquals(SpiderBurrowRing.dugHeight(x, z, false, d, Direction.WEST), h[x][z],
                                cut + " " + d + ": pixel " + x + " " + z);
                    }
                }
            }
        }
    }

    @Test
    void theSideCutTurnsItsOpenSideAsItsShapeDoes() throws Exception {
        JsonObject states = json("blockstates/spider_dig.json").getAsJsonObject("variants");
        for (int d = 1; d <= 4; d++) {
            int[][] h = heights("spider_dig_side_" + d);
            assertEquals(0, h[0][7], "side " + d + ": the model should be dug in from its west side");
            assertEquals(d < 4 ? 16 : 0, h[15][7], "side " + d + ": its east side " + (d < 4 ? "earth" : "dug through"));
            for (Direction f : Direction.Plane.HORIZONTAL) {
                JsonObject v = states.getAsJsonObject("cut=side,depth=" + d + ",facing=" + f.getSerializedName());
                assertNotNull(v, "no variant for a side cut " + d + " open " + f);
                assertEquals("antcolonies:block/spider_dig_side_" + d, v.get("model").getAsString());
                int quarters = v.has("y") ? v.get("y").getAsInt() / 90 : 0;
                Direction turned = Direction.WEST;
                for (int i = 0; i < quarters; i++) {
                    turned = turned.getClockWise();
                }
                assertEquals(f, turned, "the model opens west, turned to " + f);
                for (int x = 0; x < 16; x++) {
                    for (int z = 0; z < 16; z++) {
                        int[] m = {x, z};
                        for (int i = 0; i < quarters; i++) {
                            m = new int[] {m[1], 15 - m[0]};
                        }
                        assertEquals(h[m[0]][m[1]], SpiderBurrowRing.dugHeight(x, z, true, d, f),
                                "side " + d + " open " + f + ": pixel " + x + " " + z);
                    }
                }
            }
        }
        for (int d = 1; d <= 4; d++) {
            assertNotNull(states.getAsJsonObject("cut=top_grass,depth=" + d));
            assertNotNull(states.getAsJsonObject("cut=top,depth=" + d));
        }
    }
}
