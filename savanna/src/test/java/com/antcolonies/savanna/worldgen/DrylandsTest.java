package com.antcolonies.savanna.worldgen;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

/**
 * The drylands' sums ({@link Drylands}, 2026-12-12): how the weirdness is moved where rivers end, and that the land's
 * data files ({@code tools/flat_savannas/flat_json.py}) hold the same numbers as the code that names the biomes.
 */
class DrylandsTest {
    /** A data file of the mod, as the game finds it. */
    private static String data(String path) throws Exception {
        try (var in = DrylandsTest.class.getResourceAsStream("/data/" + path)) {
            assertTrue(in != null, "no data file " + path);
            return new String(in.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8);
        }
    }

    /** A river's valley depth, Minecraft's "peaks and valleys" inside a valley: 3 times the distance from zero, less 1. */
    /** The noise under a climate the river dryness reads by the name of its part ({@code antcolonies:<size>/temperature}). */
    private static String noise(String size, String part, JsonObject spline) throws Exception {
        assertEquals("antcolonies:" + size + "/" + part, spline.get("coordinate").getAsString());
        JsonObject flat = JsonParser.parseString(data("antcolonies/worldgen/density_function/" + size + "/" + part + ".json")).getAsJsonObject().getAsJsonObject("argument");
        assertEquals("minecraft:flat_cache", flat.get("type").getAsString());
        return flat.getAsJsonObject("argument").get("noise").getAsString();
    }

    private static double valley(double weirdness) {
        return 3 * Math.abs(weirdness) - 1;
    }

    @Test
    void wetLandKeepsItsRiversAndDryLandHasNone() {
        for (double w = -0.6; w <= 0.6; w += 0.01) {
            assertEquals(w, Drylands.moved(w, 0), 0, "wet land: the weirdness itself");
            double dry = Drylands.moved(w, 1);
            assertTrue(Math.abs(dry) >= Drylands.VALLEY - 1e-9, "dry land: no valley left at " + w);
            assertTrue(Math.abs(w) < 1e-9 || Math.signum(dry) == Math.signum(w), "the side of the old line is kept at " + w);
        }
    }

    @Test
    void theValleyShallowsEvenlyAndTheLandBesideItIsUntouched() {
        for (double dry = 0; dry <= 1.0001; dry += 0.05) {
            for (double w = -0.33; w <= 0.33; w += 0.01) {
                assertEquals(valley(w) * (1 - Math.min(1, dry)), valley(Drylands.moved(w, dry)), 1e-9, "valley depth at " + w + ", dryness " + dry);
            }
            for (double w : new double[] {-0.9, -0.5, -0.34, 0.34, 0.5, 0.9}) {
                assertEquals(w, Drylands.moved(w, dry), 0, "outside a valley at " + w);
            }
            // no jump where the valley meets the land beside it
            assertEquals(Drylands.VALLEY, Math.abs(Drylands.moved(Drylands.VALLEY - 1e-7, dry)), 1e-6);
        }
    }

    @Test
    void aRiversEdgeNarrowsToNothing() {
        for (float half : new float[] {0.05F, 0.10F, 0.15F, 0.26F}) {
            assertEquals(half, Drylands.narrowed(half, 0), 1e-9);
            double last = half;
            for (double dry = 0.02; dry <= 1.0; dry += 0.02) {
                double edge = Drylands.narrowed(half, dry);
                assertTrue(edge <= last + 1e-12, "a band never widens as the land dries");
                if (edge > 0) {
                    // the spot at the narrowed edge is moved to the band's edge: the biome's cut and the water agree
                    assertEquals(half, Drylands.moved(edge, dry), 1e-9, "edge " + half + " at dryness " + dry);
                }
                last = edge;
            }
            assertEquals(0, Drylands.narrowed(half, 3 * half + 0.001), 1e-9, "gone once the old line itself is moved past the band's edge");
            assertTrue(Drylands.narrowed(half, 3 * half - 0.01) > 0, "there until then");
        }
    }

    @Test
    void theNumbersAreInOrder() {
        assertEquals(1, Drylands.riverDryness(Drylands.RIVERS_END), 1e-9);
        assertEquals(0, Drylands.riverDryness(Drylands.RIVERS_FULL), 1e-9);
        assertEquals(0.5, Drylands.riverDryness((Drylands.RIVERS_END + Drylands.RIVERS_FULL) / 2), 1e-6);
        assertEquals(1, Drylands.dryness(Drylands.DRIEST - 0.1), 1e-9);
        assertEquals(0, Drylands.dryness(Drylands.WETTEST + 0.1), 1e-9);
        // the trees' fade is longer than the rivers' step and lies over it
        assertTrue(Drylands.DRIEST < Drylands.RIVERS_END && Drylands.RIVERS_FULL < Drylands.WETTEST);
        // the lands' names change inside the fade; the woodland ends below the savanna's wet edge
        assertTrue(Drylands.DRIEST < Drylands.DRY_TO && Drylands.DRY_TO < Drylands.WOOD_FROM && Drylands.WOOD_FROM < SavannaRegion.SHAPE.dryTo());
        // the dry savanna is never a land with a whole river: its rivers are at least half gone
        assertTrue(Drylands.riverDryness(Drylands.DRY_TO) > 0.5);
    }

    /**
     * The land's data: the river dryness of both world sizes is a step from RIVERS_END to RIVERS_FULL on the humidity,
     * inside the savanna's own warm band (whole EDGE inside its two edges, nothing outside it) and on land only.
     */
    @Test
    void theLandsDataHoldsTheSameNumbers() throws Exception {
        for (String size : new String[] {"overworld", "overworld_large_biomes"}) {
            JsonObject file = JsonParser.parseString(data("antcolonies/worldgen/density_function/" + size + "/river_dryness.json")).getAsJsonObject();
            JsonObject mul = file.getAsJsonObject("argument");
            assertEquals("minecraft:mul", mul.get("type").getAsString());
            JsonObject band = mul.getAsJsonObject("argument1");
            assertEquals("antcolonies:whole_savanna", band.get("type").getAsString(), "a single-biome savanna world is savanna everywhere");
            JsonObject warm = band.getAsJsonObject("argument").getAsJsonObject("spline");
            assertEquals(size.equals("overworld") ? "minecraft:temperature" : "minecraft:temperature_large",
                    noise(size, "temperature", warm));
            float[] at = {SavannaRegion.SHAPE.warmFrom(), SavannaRegion.SHAPE.warmFrom() + Drylands.EDGE,
                    SavannaRegion.SHAPE.warmTo() - Drylands.EDGE, SavannaRegion.SHAPE.warmTo()};
            double[] value = {0, 1, 1, 0};
            assertEquals(4, warm.getAsJsonArray("points").size());
            for (int k = 0; k < 4; k++) {
                JsonObject point = warm.getAsJsonArray("points").get(k).getAsJsonObject();
                assertEquals(at[k], point.get("location").getAsFloat(), 1e-6F, "the warm band's point " + k);
                assertEquals(value[k], point.get("value").getAsDouble(), 0);
            }
            JsonObject onLand = mul.getAsJsonObject("argument2");
            assertEquals("antcolonies:" + size + "/shore", onLand.get("argument1").getAsString(), "the sea keeps Minecraft's own weirdness");
            JsonObject spline = onLand.getAsJsonObject("argument2").getAsJsonObject("spline");
            assertEquals(size.equals("overworld") ? "minecraft:vegetation" : "minecraft:vegetation_large",
                    noise(size, "humidity", spline));
            JsonArray points = spline.getAsJsonArray("points");
            assertEquals(2, points.size());
            assertEquals(Drylands.RIVERS_END, points.get(0).getAsJsonObject().get("location").getAsFloat(), 1e-6F);
            assertEquals(1.0, points.get(0).getAsJsonObject().get("value").getAsDouble(), 0);
            assertEquals(Drylands.RIVERS_FULL, points.get(1).getAsJsonObject().get("location").getAsFloat(), 1e-6F);
            assertEquals(0.0, points.get(1).getAsJsonObject().get("value").getAsDouble(), 0);
        }
        String ridges = data("minecraft/worldgen/density_function/overworld/ridges.json");
        assertTrue(ridges.contains("\"antcolonies:steppe_mark\"") && ridges.contains("\"antcolonies:overworld/land_ridges\""), "Minecraft's weirdness is not the steppes' mark over the land's own");
        String land = data("antcolonies/worldgen/density_function/overworld/land_ridges.json");
        assertTrue(land.contains("\"antcolonies:rivers_end\"") && land.contains("\"antcolonies:overworld/raw_ridges\"")
                && land.contains("\"antcolonies:overworld_large_biomes/river_dryness\""), "the land's weirdness is not the rivers-end function");
        for (String part : new String[] {"overworld/factor", "overworld/jaggedness", "overworld_large_biomes/factor", "overworld_large_biomes/jaggedness"}) {
            assertTrue(!data("minecraft/worldgen/density_function/" + part + ".json").contains("\"minecraft:overworld/ridges\""), part + " shapes the land by the steppes' mark");
        }
    }

    /** The new lands are in every tag the savanna's own biome is in, so what grows and lives in savannas follows them. */
    @Test
    void theNewLandsAreInTheSavannasTags() throws Exception {
        for (String tag : new String[] {"minecraft/tags/worldgen/biome/is_savanna.json", "minecraft/tags/worldgen/biome/is_overworld.json",
                "minecraft/tags/worldgen/biome/snow_golem_melts.json", "minecraft/tags/worldgen/biome/stronghold_biased_to.json",
                "minecraft/tags/worldgen/biome/has_structure/trial_chambers.json", "minecraft/tags/worldgen/biome/has_structure/mineshaft.json",
                "minecraft/tags/worldgen/biome/has_structure/ruined_portal_standard.json", "c/tags/worldgen/biome/is_dry/overworld.json",
                "c/tags/worldgen/biome/is_hot/overworld.json", "c/tags/worldgen/biome/is_sparse_vegetation/overworld.json"}) {
            String text = data(tag);
            for (var biome : new net.minecraft.resources.ResourceKey<?>[] {Drylands.DRY_SAVANNA, Drylands.DEADWOOD_FLATS, Drylands.RED_THORNVELD,
                    Drylands.ROCKY_STEPPE, Drylands.OPEN_WOODLAND}) {
                assertTrue(text.contains("\"" + biome.location() + "\""), biome.location() + " is not in " + tag);
                assertTrue(data("antcolonies/worldgen/biome/" + biome.location().getPath() + ".json").contains("\"effects\""));
            }
        }
    }
}
