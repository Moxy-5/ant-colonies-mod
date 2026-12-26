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
 * HarvesterModelFilesTest, since the split, step S7); and every animal's painted faces are turned for the game.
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

    /** Why a model's painted faces are not turned for the game, by model (its file's name). Nothing else may be so. */
    private static final Map<String, String> FACES_AS_PAINTED = new HashMap<>();

    private static void asPainted(String why, String... models) {
        for (String model : models) {
            FACES_AS_PAINTED.put(model, why);
        }
    }

    static {
        asPainted("made before the rule: its maker keeps the old faces (faces=False) until a film of it in the game has been "
                        + "compared with its approved version (BUGS 245)",
                "barb", "catfish", "catfish_plump", "crab", "crab_berried", "crab_female", "crab_male", "snail", "tilapia",
                "tilapia_brooding", "remains_catfish_1", "remains_catfish_2", "remains_catfish_3", "remains_catfish_4",
                "remains_catfish_torn_1", "remains_catfish_torn_2", "remains_catfish_torn_3", "remains_catfish_torn_4",
                "remains_tilapia_1", "remains_tilapia_2", "remains_tilapia_3", "remains_tilapia_4", "remains_tilapia_half_1",
                "remains_tilapia_half_2", "remains_tilapia_half_3", "remains_tilapia_half_4");
        asPainted("filmed both ways, and neither could be shown to match its approved version better (crocodile_models.py)",
                "crocodile", "crocodile_teen");
        asPainted("a cloud's flies never stand still for the film it would be compared by (fly_models.py)", "fly");
        asPainted("every box shows the same small picture on all six sides, so turning them changes nothing one can see",
                "martial_eagle_hatchling", "martial_eagle_brancher");
        asPainted("ants and termites: made by tools of their own, not by the animals' (Termites 2.0 is Astra's)",
                "matabele_major", "matabele_major_far", "matabele_minor", "matabele_minor_far", "matabele_queen",
                "termite_king", "termite_queen", "termite_worker", "termite_minor_soldier", "termite_major_soldier");
        asPainted("from Blockbench files, with the faces as Blockbench's own export for GeckoLib writes them; the turning here is for "
                        + "models drawn in our viewers (tools/driver_ant_models.py)",
                "driver_ant_small", "driver_ant_medium", "driver_ant_medium_far", "driver_ant_soldier", "driver_ant_soldier_far",
                "driver_ant_queen", "driver_ant_egg", "driver_ant_grub", "driver_ant_grub_hatchling", "driver_ant_grub_mature",
                "driver_ant_pupa", "driver_ant_pupa_small", "driver_ant_pupa_soldier");
        asPainted("not an animal: a ball of twigs, with no left or right", "tumbleweed");
    }

    /**
     * Every animal's painted faces are turned for the game, once (2026-12-21: the gemsbok's three models came straight from
     * the viewers' files, and in the game its black and white face mask was scrambled; nothing but a look at it told).
     * GeckoLib (4.9.3) draws a box's left paint on its right and each picture back to front; {@code game_faces} in
     * {@code tools/model_parts.py} makes up for it by handing each face the other side's picture read backwards. So in a
     * turned file every side face's picture has a width under 0, and every top and bottom a height under 0; in one not
     * turned, or turned twice, they are over 0. A face with no size is not drawn and says nothing.
     */
    @Test
    void everyAnimalsPaintedFacesAreTurnedForTheGame() throws Exception {
        java.net.URL root = ModelFilesTest.class.getResource(ASSETS + "geo/entity");
        assertNotNull(root, "no geo folder");
        java.util.List<String> wrong = new java.util.ArrayList<>();
        java.util.Set<String> unseen = new java.util.TreeSet<>(FACES_AS_PAINTED.keySet());
        try (var files = java.nio.file.Files.list(java.nio.file.Path.of(root.toURI()))) {
            for (java.nio.file.Path file : (Iterable<java.nio.file.Path>) files.filter(p -> p.toString().endsWith(".geo.json")).sorted()::iterator) {
                String model = file.getFileName().toString().replace(".geo.json", "");
                unseen.remove(model);
                int asPainted = facesAsPainted(model);
                if (asPainted > 0 && !FACES_AS_PAINTED.containsKey(model)) {
                    wrong.add(model + ": " + asPainted + " faces are not turned for the game, so its paint is drawn on the wrong"
                            + " side and back to front. Write it with write_assets in tools/model_parts.py (a file of Neon's: run"
                            + " tools/neon_turns.py on it once)");
                } else if (asPainted == 0 && FACES_AS_PAINTED.containsKey(model)) {
                    wrong.add(model + ": its faces are turned now, take it off FACES_AS_PAINTED here");
                }
            }
        }
        assertTrue(wrong.isEmpty(), String.join("\n", wrong));
        assertTrue(unseen.isEmpty(), "on FACES_AS_PAINTED here, but there is no such model any more: " + unseen);
    }

    /** How many of a model's faces still have their picture the way it was painted, not the way the game needs it. */
    private static int facesAsPainted(String model) throws Exception {
        int count = 0;
        for (JsonElement geometry : json("geo/entity/" + model + ".geo.json").getAsJsonArray("minecraft:geometry")) {
            for (JsonElement bone : geometry.getAsJsonObject().getAsJsonArray("bones")) {
                JsonElement cubes = bone.getAsJsonObject().get("cubes");
                if (cubes == null) {
                    continue;
                }
                for (JsonElement cube : cubes.getAsJsonArray()) {
                    JsonElement uv = cube.getAsJsonObject().get("uv");
                    assertTrue(uv != null && uv.isJsonObject(), model + ": a box without a picture for each of its faces");
                    for (Map.Entry<String, JsonElement> face : uv.getAsJsonObject().entrySet()) {
                        boolean flat = face.getKey().equals("up") || face.getKey().equals("down");
                        if (face.getValue().getAsJsonObject().getAsJsonArray("uv_size").get(flat ? 1 : 0).getAsDouble() > 0.0) {
                            count++;
                        }
                    }
                }
            }
        }
        return count;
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
