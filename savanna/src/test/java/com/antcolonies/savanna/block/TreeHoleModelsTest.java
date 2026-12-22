package com.antcolonies.savanna.block;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.TreeSet;

import org.junit.jupiter.api.Test;

import com.antcolonies.savanna.client.TrunkLook;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

/**
 * The tree hole's files ({@code tools/tree_hole.py game}) against its block and its drawing (the tree holes' plan, step 1;
 * the game tests never load models): every state has its line in the state file, turned so its front faces its way;
 * every face's picture is named in its model and there; the paint the models carry is the umbrella thorn's folder; and
 * every look the drawing swaps to ({@link TrunkLook.Look}) has a picture for every part of the paint.
 */
class TreeHoleModelsTest {
    private static final String ASSETS = "/assets/antcolonies/";
    /** The model's front faces south: the turn for each facing. */
    private static final Map<String, Integer> TURNS = Map.of("south", 0, "west", 90, "north", 180, "east", 270);
    private static final String PAINT = "antcolonies:block/tree_hole/umbrella/";

    private static JsonObject json(String path) throws Exception {
        try (InputStream in = TreeHoleModelsTest.class.getResourceAsStream(ASSETS + path)) {
            assertNotNull(in, "no file " + path);
            return JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
        }
    }

    private static boolean exists(String path) throws Exception {
        try (InputStream in = TreeHoleModelsTest.class.getResourceAsStream(ASSETS + path)) {
            return in != null;
        }
    }

    /** {@code antcolonies:block/x} as its picture's path. */
    private static String picture(String name) {
        assertTrue(name.startsWith("antcolonies:"), "a picture from outside the mod: " + name);
        return "textures/" + name.substring("antcolonies:".length()) + ".png";
    }

    @Test
    void everyStateHasItsModelTurnedItsWay() throws Exception {
        JsonObject variants = json("blockstates/tree_hole.json").getAsJsonObject("variants");
        assertEquals(8, variants.size(), "facing and half: 8 states");
        for (Map.Entry<String, Integer> turn : TURNS.entrySet()) {
            for (String half : new String[] {"lower", "upper"}) {
                String key = "facing=" + turn.getKey() + ",half=" + half;
                JsonObject v = variants.getAsJsonObject(key);
                assertNotNull(v, "no line for " + key);
                assertEquals("antcolonies:block/tree_hole_" + half, v.get("model").getAsString(), key);
                assertEquals(turn.getValue().intValue(), v.has("y") ? v.get("y").getAsInt() : 0, key + "'s turn");
            }
        }
    }

    @Test
    void everyFacesPictureIsThereAndEveryLookHasItsPaint() throws Exception {
        TreeSet<String> parts = new TreeSet<>();
        for (String half : new String[] {"lower", "upper"}) {
            JsonObject model = json("models/block/tree_hole_" + half + ".json");
            assertEquals("minecraft:cutout", model.get("render_type").getAsString(), half + ": the stain's pixels are cut out");
            JsonObject textures = model.getAsJsonObject("textures");
            for (Map.Entry<String, JsonElement> t : textures.entrySet()) {
                String name = t.getValue().getAsString();
                if (name.startsWith("#")) {
                    assertTrue(textures.has(name.substring(1)), half + ": " + t.getKey() + " names " + name + ", not in the model");
                    continue;
                }
                assertTrue(exists(picture(name)), half + ": no picture " + name);
                if (!t.getKey().equals("bark")) {
                    assertTrue(name.startsWith(PAINT), half + ": the paint " + t.getKey() + " is not the umbrella thorn's (the drawing swaps"
                            + " that folder for the trunk's look): " + name);
                    parts.add(name.substring(PAINT.length()));
                }
            }
            assertEquals("antcolonies:block/umbrella_thorn_bark_live_0", textures.get("bark").getAsString(),
                    half + ": the bark the drawing swaps for the trunk's");
            for (JsonElement e : model.getAsJsonArray("elements")) {
                for (Map.Entry<String, JsonElement> f : e.getAsJsonObject().getAsJsonObject("faces").entrySet()) {
                    String ref = f.getValue().getAsJsonObject().get("texture").getAsString();
                    assertTrue(ref.startsWith("#") && textures.has(ref.substring(1)), half + ": a face names " + ref + ", not in the model");
                }
            }
        }
        assertEquals(12, parts.size(), "the paint's parts: " + parts);
        for (TrunkLook.Look look : TrunkLook.Look.values()) {
            for (String part : parts) {
                String path = "textures/block/tree_hole/" + look.folder() + "/" + part + ".png";
                assertTrue(exists(path), look + " has no " + part + " (" + path + ")");
            }
        }
    }
}
