package com.antcolonies.savanna.client;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.Reader;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

/**
 * Every part of every model built of parts ({@code "loader": "neoforge:composite"}: the raisin bush, the lilies, the
 * woodland flowers and bushes, the lotus, the melon) says itself how it is drawn ({@code render_type}). A composite model
 * draws each part with the part's own render type; the root's is not passed down, so a part without one is drawn solid
 * and the see-through pixels of its pictures are filled in: every leaf spray and petal card a flat sheet (2026-12-08, the
 * user's in-game pictures of all ten plants; Neon's tools wrote the mark on the root only, and its viewer cuts the
 * pictures out whatever the files say). And every such model switches Minecraft's corner shading off at its root
 * ({@code "ambientocclusion": false}): it is shaded as its root says (the parts' own setting is not read), and the shading,
 * worked out for one block, goes nearly black on parts reaching a block or two past it (the same pictures: the bushes' and
 * the lion's ear's black tops). The game tests never load models, so only this check or the user's eye finds them.
 */
class CompositePartsTest {
    private static final String MODELS = "/assets/antcolonies/models/";

    private static JsonObject read(Path file) throws Exception {
        try (Reader in = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
            return JsonParser.parseReader(in).getAsJsonObject();
        }
    }

    /** The render type a model sets, itself or through its parents in this mod; null if none does. */
    private static String renderType(Path models, String parent) throws Exception {
        for (int depth = 0; parent != null && depth < 16; depth++) {
            if (!parent.startsWith("antcolonies:")) {
                return null;                                    // Minecraft's own parents set none
            }
            Path file = models.resolve(parent.substring("antcolonies:".length()) + ".json");
            assertTrue(Files.exists(file), "no part model " + parent);
            JsonObject model = read(file);
            if (model.has("render_type")) {
                return model.get("render_type").getAsString();
            }
            parent = model.has("parent") ? model.get("parent").getAsString() : null;
        }
        return null;
    }

    @Test
    void everyCompositeModelIsDrawnSeeThroughWithoutCornerShading() throws Exception {
        URL url = CompositePartsTest.class.getResource(MODELS);
        assertNotNull(url, "no models folder");
        Path models = Path.of(url.toURI());
        List<Path> files;
        try (Stream<Path> walk = Files.walk(models)) {
            files = walk.filter(p -> p.toString().endsWith(".json")).toList();
        }
        int composites = 0, parts = 0;
        List<String> unmarked = new ArrayList<>(), shaded = new ArrayList<>();
        for (Path file : files) {
            JsonObject model = read(file);
            if (!model.has("loader") || !"neoforge:composite".equals(model.get("loader").getAsString())) {
                continue;
            }
            composites++;
            if (!model.has("ambientocclusion") || model.get("ambientocclusion").getAsBoolean()) {
                shaded.add(models.relativize(file).toString());
            }
            for (Map.Entry<String, JsonElement> child : model.getAsJsonObject("children").entrySet()) {
                JsonObject part = child.getValue().getAsJsonObject();
                parts++;
                String type = part.has("render_type") ? part.get("render_type").getAsString()
                        : renderType(models, part.has("parent") ? part.get("parent").getAsString() : null);
                if (type == null) {
                    unmarked.add(models.relativize(file) + " " + child.getKey());
                }
            }
        }
        assertTrue(composites > 0, "no composite models found");
        assertTrue(shaded.isEmpty(), shaded.size() + " of " + composites + " models built of parts keep Minecraft's corner shading"
                + " (no \"ambientocclusion\": false at the root), e.g. " + shaded.subList(0, Math.min(5, shaded.size())));
        assertTrue(unmarked.isEmpty(), unmarked.size() + " of " + parts + " parts would be drawn solid (no render_type), e.g. "
                + unmarked.subList(0, Math.min(5, unmarked.size())));
    }
}
