package com.antcolonies.savanna.client;

import com.antcolonies.client.*;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;

import org.junit.jupiter.api.Test;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import com.antcolonies.entity.body.AntAnimationController;

import software.bernie.geckolib.animation.Animation;
import software.bernie.geckolib.loading.json.typeadapter.KeyFramesAdapter;
import software.bernie.geckolib.loading.object.BakedAnimations;

/**
 * The model and animation files the game window loads (the game tests never load them): every model drawn by
 * AntRenderer has the empty "carry" bone in its head, where CarriedLoadLayer draws a carried load, and the termites'
 * animations read the way GeckoLib reads them and only move bones their models have (the worker ant's: the desert mod's
 * HarvesterModelFilesTest, since the split, step S7).
 */
class ModelFilesTest {
    private static final String ASSETS = "/assets/antcolonies/";

    private static JsonObject json(String path) throws Exception {
        try (InputStream in = ModelFilesTest.class.getResourceAsStream(ASSETS + path)) {
            assertNotNull(in, "no file " + path);
            return JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
        }
    }

    /** Bone name to parent name ("" for a bone without a parent). */
    private static Map<String, String> bones(String model) throws Exception {
        Map<String, String> bones = new HashMap<>();
        JsonObject geometry = json("geo/entity/" + model + ".geo.json").getAsJsonArray("minecraft:geometry").get(0).getAsJsonObject();
        for (JsonElement element : geometry.getAsJsonArray("bones")) {
            JsonObject bone = element.getAsJsonObject();
            bones.put(bone.get("name").getAsString(), bone.has("parent") ? bone.get("parent").getAsString() : "");
        }
        return bones;
    }

    /**
     * Every model file under {@code geo/} reads the way GeckoLib reads it as the game window opens (BUGS 562, 2026-12-04:
     * the impala's three models gave {@code visible_bounds_offset} as a number, not a list, and one such file stops the
     * whole mod loading: the window sits on the error screen; the game tests never load a model, so only a film found it).
     */
    @Test
    void everyModelReadsAsGeckoLibReadsIt() throws Exception {
        java.net.URL root = ModelFilesTest.class.getResource(ASSETS + "geo");
        assertNotNull(root, "no geo folder");
        java.nio.file.Path dir = java.nio.file.Path.of(root.toURI());
        java.util.List<String> bad = new java.util.ArrayList<>();
        int read = 0;
        try (var files = java.nio.file.Files.walk(dir)) {
            for (java.nio.file.Path file : (Iterable<java.nio.file.Path>) files.filter(p -> p.toString().endsWith(".json"))::iterator) {
                String name = dir.relativize(file).toString().replace('\\', '/');
                try (var in = java.nio.file.Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
                    software.bernie.geckolib.loading.json.raw.Model model = KeyFramesAdapter.GEO_GSON.fromJson(
                            JsonParser.parseReader(in), software.bernie.geckolib.loading.json.raw.Model.class);
                    software.bernie.geckolib.loading.object.GeometryTree.fromModel(model);
                    read++;
                } catch (RuntimeException e) {
                    bad.add(name + ": " + e.getMessage());
                }
            }
        }
        assertTrue(bad.isEmpty(), "model files GeckoLib cannot read (the mod would not load): " + bad);
        assertTrue(read > 20, "only " + read + " model files found");
    }

    @Test
    void everyModelHoldsItsLoadInItsHead() throws Exception {
        // (the worker ant's in the desert mod since the split, step S7: HarvesterModelFilesTest)
        for (String model : new String[] {"termite_king", "termite_queen", "termite_worker", "termite_minor_soldier",
                "termite_major_soldier"}) {
            assertEquals("head", bones(model).get("carry"), model + " has no carry bone in its head");
        }
    }

    /**
     * Every termite's own animation file (2026-10-18, tools/termite_models.py): its walks for each speed and its turns
     * on the spot read the way GeckoLib reads them, move only bones its model has, and carry the notes the game plays
     * them by (stride and speeds; turn and reach); the soldiers' also have the head bang (looping) and the bite.
     */
    @Test
    void everyTermiteHasItsOwnWalksAndTurns() throws Exception {
        for (String model : new String[] {"termite_worker", "termite_king", "termite_queen", "termite_minor_soldier",
                "termite_major_soldier"}) {
            BakedAnimations animations = KeyFramesAdapter.GEO_GSON.fromJson(
                    json("animations/entity/" + model + ".animation.json").getAsJsonObject("animations"), BakedAnimations.class);
            Map<String, String> bones = bones(model);
            assertEquals("forebody", bones.get("head"), model + ": the head must hang on the forebody");
            boolean soldier = model.endsWith("soldier");
            String[] clips = soldier
                    ? new String[] {"idle", "walk_slow", "walk", "walk_fast", "turn_r", "turn_l", "head_bang", "bite"}
                    : new String[] {"idle", "walk_slow", "walk", "walk_fast", "turn_r", "turn_l", "peek", "freeze"};
            for (String name : clips) {
                Animation animation = animations.getAnimation(name);
                assertNotNull(animation, model + " has no " + name + " animation");
                for (var bone : animation.boneAnimations()) {
                    assertTrue(bones.containsKey(bone.boneName()), name + " moves a bone " + model + " does not have: " + bone.boneName());
                }
                if (name.startsWith("walk")) {
                    assertTrue(AntAnimationController.strideOf(animation) > 0.0, model + " " + name + " has no stride note");
                    assertNotNull(AntAnimationController.notesOf(animation, "speeds"), model + " " + name + " has no speeds note");
                } else if (name.startsWith("turn")) {
                    assertTrue(AntAnimationController.noteOf(animation, "reach") > 0.0, model + " " + name + " has no reach note");
                    assertTrue(Math.abs(AntAnimationController.noteOf(animation, "turn")) > 0.0, model + " " + name + " has no turn note");
                }
            }
            if (soldier) {
                assertTrue(animations.getAnimation("head_bang").loopType() == Animation.LoopType.LOOP,
                        "the head bang must loop while the soldier drums");
            }
        }
    }
}
