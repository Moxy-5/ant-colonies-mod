package com.antcolonies.savanna.block;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Set;

import org.junit.jupiter.api.Test;

import com.antcolonies.savanna.block.burrow.SpiderBurrowRing;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import net.minecraft.core.Direction;

/**
 * The spider burrow's model files (written by tools/spider_burrow_blocks.py, the page's own maker) are the shapes the game
 * gives its blocks ({@link SpiderBurrowRing}): the ring's earth pixel for pixel, the shaft turned its chamber's way by
 * its block state as its shape is, and each silk block's threads turned to the mouth (the game tests never load models).
 */
class SpiderBurrowModelsTest {
    private static final String ASSETS = "/assets/antcolonies/";

    private static JsonObject json(String path) throws Exception {
        try (InputStream in = SpiderBurrowModelsTest.class.getResourceAsStream(ASSETS + path)) {
            assertNotNull(in, "no file " + path);
            return JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
        }
    }

    private static double[] numbers(JsonObject o, String key) {
        var a = o.getAsJsonArray(key);
        return new double[] {a.get(0).getAsDouble(), a.get(1).getAsDouble(), a.get(2).getAsDouble()};
    }

    /** A variant's quarter turns (its y over 90). */
    private static int turns(JsonObject states, String variant) {
        JsonObject v = states.getAsJsonObject("variants").getAsJsonObject(variant);
        assertNotNull(v, "no variant " + variant);
        return v.has("y") ? v.get("y").getAsInt() / 90 : 0;
    }

    private static Direction turned(Direction d, int quarters) {
        for (int i = 0; i < quarters; i++) {
            d = d.getClockWise();
        }
        return d;
    }

    @Test
    void theRingsModelsCoverTheRingsEarthPixelForPixel() throws Exception {
        for (boolean lower : new boolean[] {false, true}) {
            String name = lower ? "spider_burrow_shaft" : "spider_burrow_mouth";
            JsonObject model = json("models/block/" + name + ".json");
            int[][] cover = new int[16][16];
            for (JsonElement e : model.getAsJsonArray("elements")) {
                JsonObject el = e.getAsJsonObject();
                double[] from = numbers(el, "from"), to = numbers(el, "to");
                if (from[1] != 0 || to[1] != 16 || to[0] <= from[0] || to[2] <= from[2]) {
                    continue;                       // a flat overlay, not the earth
                }
                for (int x = (int) from[0]; x < (int) to[0]; x++) {
                    for (int z = (int) from[2]; z < (int) to[2]; z++) {
                        cover[x][z]++;
                    }
                }
            }
            for (int x = 0; x < 16; x++) {
                for (int z = 0; z < 16; z++) {
                    int want = SpiderBurrowRing.opening(x, z, lower) ? 0 : 1;
                    assertEquals(want, cover[x][z], name + ": pixel " + x + " " + z + " covered " + cover[x][z] + " times");
                    assertEquals(want == 1, SpiderBurrowRing.solid(x, z, lower, Direction.EAST), name + ": the model's own way is east");
                }
            }
        }
    }

    @Test
    void theShaftTurnsItsOpenSideToTheChamberAsItsShapeDoes() throws Exception {
        JsonObject states = json("blockstates/spider_burrow_shaft.json");
        for (Direction d : Direction.Plane.HORIZONTAL) {
            assertEquals(d, turned(Direction.EAST, turns(states, "facing=" + d.getSerializedName())), "the model opens east, turned to " + d);
            // the middle of the side toward the chamber is open, the middle of the far side earth
            int[] near = edge(d), far = edge(d.getOpposite());
            assertFalse(SpiderBurrowRing.solid(near[0], near[1], true, d), d + ": the side toward the chamber should be open");
            assertTrue(SpiderBurrowRing.solid(far[0], far[1], true, d), d + ": the far side should be earth");
            // and the stepped corners turn with it: the shape is the model turned pixel for pixel
            for (int x = 0; x < 16; x++) {
                for (int z = 0; z < 16; z++) {
                    int[] m = {x, z};
                    for (int i = 0; i < turns(states, "facing=" + d.getSerializedName()); i++) {
                        m = new int[] {m[1], 15 - m[0]};
                    }
                    assertEquals(!SpiderBurrowRing.opening(m[0], m[1], true), SpiderBurrowRing.solid(x, z, true, d),
                            d + ": pixel " + x + " " + z);
                }
            }
        }
    }

    /** The pixel at the middle of a block's side. */
    private static int[] edge(Direction d) {
        return new int[] {7 + d.getStepX() * 8 + (d.getStepX() < 0 ? 1 : 0), 7 + d.getStepZ() * 8 + (d.getStepZ() < 0 ? 1 : 0)};
    }

    @Test
    void eachSilkBlocksThreadsComeFromTheMouth() throws Exception {
        JsonObject states = json("blockstates/spider_silk.json");
        assertEquals(8, states.getAsJsonObject("variants").size(), "a variant for each way, side and corner");
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                if (dx == 0 && dz == 0) {
                    continue;
                }
                boolean corner = dx != 0 && dz != 0;
                Direction facing = SpiderBurrowRing.silkFacing(dx, dz);
                String key = "corner=" + corner + ",facing=" + facing.getSerializedName();
                int q = turns(states, key);
                String model = states.getAsJsonObject("variants").getAsJsonObject(key).get("model").getAsString();
                assertEquals(corner ? "antcolonies:block/spider_silk_corner" : "antcolonies:block/spider_silk_side", model, key);
                // the side texture's rim is its north edge; the corner's its north-west corner (north and west)
                Set<Direction> mouth = corner ? Set.of(Direction.fromDelta(-dx, 0, 0), Direction.fromDelta(0, 0, -dz))
                        : Set.of(Direction.fromDelta(-dx, 0, -dz));
                Set<Direction> rim = corner ? Set.of(turned(Direction.NORTH, q), turned(Direction.WEST, q)) : Set.of(turned(Direction.NORTH, q));
                assertEquals(mouth, rim, "the silk at " + dx + " " + dz + " (" + key + ") should have its rim toward the mouth");
            }
        }
    }
}
