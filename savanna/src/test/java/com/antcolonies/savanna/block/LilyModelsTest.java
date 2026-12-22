package com.antcolonies.savanna.block;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.image.BufferedImage;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

import javax.imageio.ImageIO;

import org.junit.jupiter.api.Test;

import com.antcolonies.savanna.block.bush.RaisinBushShape;
import com.antcolonies.savanna.block.lily.ImpalaLilyStage;
import com.antcolonies.savanna.block.lily.LilyShape;
import com.antcolonies.savanna.block.lily.RiverLilyBlock;
import com.antcolonies.savanna.block.lily.RiverLilyStage;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import net.minecraft.core.Direction;
import net.minecraft.core.Vec3i;
import net.minecraft.world.phys.AABB;

/**
 * The savanna lilies' files (written by {@code tools/savanna_lilies.py game}, the page's own maker; the plan's step 2,
 * {@code docs/plans/lilies-and-moth.md}) are what the game reads: every block state names the model of its form and stage
 * turned by its facing as the lily's data is ({@link RaisinBushShape#quarters}); every model, part and sheet is there;
 * every element is one Minecraft accepts (inside the model's reach, a legal turn); and the outlines, guards and perches lie
 * where the lily stands, whichever way it is turned (the game tests never load models).
 */
class LilyModelsTest {
    private static final String ASSETS = "/assets/antcolonies/";
    private static final Set<Double> ANGLES = Set.of(-45.0, -22.5, 0.0, 22.5, 45.0);
    private static final Map<String, List<String>> BLOCKS = Map.of(
            "river_lily", List.of("river_lily", "river_lily_young", "river_lily_sprout"),
            "impala_lily", List.of("impala_lily", "impala_lily_young", "impala_lily_seedling"));

    private static JsonObject json(String path) throws Exception {
        try (InputStream in = LilyModelsTest.class.getResourceAsStream(path)) {
            assertNotNull(in, "no file " + path);
            return JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
        }
    }

    private static BufferedImage png(String path) throws Exception {
        try (InputStream in = LilyModelsTest.class.getResourceAsStream(path)) {
            assertNotNull(in, "no picture " + path);
            return ImageIO.read(in);
        }
    }

    private static Map<String, String> key(String variant) {
        Map<String, String> out = new HashMap<>();
        for (String pair : variant.split(",")) {
            String[] kv = pair.split("=");
            out.put(kv[0], kv[1]);
        }
        return out;
    }

    private static int turn(JsonObject v, String variant) {
        int y = v.has("y") ? v.get("y").getAsInt() : 0;
        assertEquals(90 * RaisinBushShape.quarters(Direction.byName(key(variant).get("facing"))), y, variant);
        return y;
    }

    @Test
    void everyGrownLilyStateShowsItsFormAndStageTurnedByItsFacing() throws Exception {
        JsonObject river = json(ASSETS + "blockstates/river_lily.json").getAsJsonObject("variants");
        assertEquals(LilyShape.FORMS * 4 * RiverLilyStage.values().length * (RiverLilyBlock.FULL + 1), river.size(),
                "one variant for every river lily state");
        for (Map.Entry<String, JsonElement> e : river.entrySet()) {
            Map<String, String> k = key(e.getKey());
            assertNotNull(RiverLilyStage.byName(k.get("stage")), e.getKey());
            JsonObject v = e.getValue().getAsJsonObject();
            assertEquals("antcolonies:block/river_lily/grown_" + k.get("shape") + "_" + k.get("stage"), v.get("model").getAsString(),
                    e.getKey());
            turn(v, e.getKey());
        }
        JsonObject impala = json(ASSETS + "blockstates/impala_lily.json").getAsJsonObject("variants");
        assertEquals(LilyShape.FORMS * 4 * ImpalaLilyStage.values().length, impala.size(), "one variant for every impala lily state");
        for (Map.Entry<String, JsonElement> e : impala.entrySet()) {
            Map<String, String> k = key(e.getKey());
            assertNotNull(ImpalaLilyStage.byName(k.get("stage")), e.getKey());
            JsonObject v = e.getValue().getAsJsonObject();
            assertEquals("antcolonies:block/impala_lily/grown_" + k.get("shape") + "_" + k.get("stage"), v.get("model").getAsString(),
                    e.getKey());
            turn(v, e.getKey());
        }
        for (String young : List.of("river_lily_young", "river_lily_sprout", "impala_lily_young", "impala_lily_seedling")) {
            JsonObject variants = json(ASSETS + "blockstates/" + young + ".json").getAsJsonObject("variants");
            assertEquals(LilyShape.FORMS * 4, variants.size(), young);
            String species = young.startsWith("river") ? "river_lily" : "impala_lily";
            String size = young.substring(species.length() + 1);
            for (Map.Entry<String, JsonElement> e : variants.entrySet()) {
                JsonObject v = e.getValue().getAsJsonObject();
                assertEquals("antcolonies:block/" + species + "/" + size + "_" + key(e.getKey()).get("shape"), v.get("model").getAsString(),
                        e.getKey());
                turn(v, e.getKey());
            }
        }
    }

    @Test
    void everyModelPartAndSheetIsThereAndEveryElementIsOneMinecraftTakes() throws Exception {
        for (Map.Entry<String, List<String>> species : BLOCKS.entrySet()) {
            String prefix = "antcolonies:block/" + species.getKey() + "/";
            int models = 0;
            for (String block : species.getValue()) {
                JsonObject variants = json(ASSETS + "blockstates/" + block + ".json").getAsJsonObject("variants");
                Set<String> names = new TreeSet<>();
                variants.entrySet().forEach(e -> names.add(e.getValue().getAsJsonObject().get("model").getAsString()));
                for (String name : names) {
                    models++;
                    assertTrue(name.startsWith(prefix), name);
                    JsonObject model = json(ASSETS + "models/block/" + name.substring("antcolonies:block/".length()) + ".json");
                    assertEquals("neoforge:composite", model.get("loader").getAsString(), name);
                    // cutout, as the raisin bush and Minecraft's own flowers; every part says it too (CompositePartsTest, 2026-12-08)
                    assertEquals("minecraft:cutout", model.get("render_type").getAsString(), name);
                    String particle = model.getAsJsonObject("textures").get("particle").getAsString();
                    png(ASSETS + "textures/block/" + particle.substring("antcolonies:block/".length()) + ".png");
                    assertFalse(model.getAsJsonObject("children").isEmpty(), name);
                    for (Map.Entry<String, JsonElement> c : model.getAsJsonObject("children").entrySet()) {
                        JsonObject child = c.getValue().getAsJsonObject();
                        String sheet = child.getAsJsonObject("textures").get("sheet").getAsString();
                        BufferedImage img = png(ASSETS + "textures/block/" + sheet.substring("antcolonies:block/".length()) + ".png");
                        assertTrue(img.getWidth() % 16 == 0 && img.getHeight() % 16 == 0, sheet + " is " + img.getWidth() + " by "
                                + img.getHeight() + " (sides a multiple of 16 keep the atlas's mipmaps)");
                        if (child.has("transform")) {
                            JsonObject t = child.getAsJsonObject("transform");
                            assertEquals("center", t.get("origin").getAsString(), name + " " + c.getKey());
                            JsonObject r = t.getAsJsonObject("rotation");
                            assertTrue(r.has("y") && r.size() == 1, name + " " + c.getKey() + " turns about the upright only");
                        }
                        String parent = child.get("parent").getAsString();
                        JsonObject part = json(ASSETS + "models/block/" + parent.substring("antcolonies:block/".length()) + ".json");
                        assertFalse(part.getAsJsonArray("elements").isEmpty(), parent);
                        for (JsonElement el : part.getAsJsonArray("elements")) {
                            checkElement(parent, el.getAsJsonObject());
                        }
                    }
                }
            }
            int stages = species.getKey().equals("river_lily") ? RiverLilyStage.values().length : ImpalaLilyStage.values().length;
            assertEquals(LilyShape.FORMS * (stages + 2), models, species.getKey() + ": a model for every form's stage, young and small look");
            json(ASSETS + "blockstates/" + species.getKey() + "_guard.json");
        }
        for (String item : List.of("river_lily_corm", "impala_lily_seed")) {
            json(ASSETS + "models/item/" + item + ".json");
            png(ASSETS + "textures/item/" + item + ".png");
        }
    }

    private static void checkElement(String part, JsonObject el) {
        for (String side : List.of("from", "to")) {
            for (JsonElement v : el.getAsJsonArray(side)) {
                double d = v.getAsDouble();
                assertTrue(d >= -16 && d <= 32, part + ": an element's " + side + " at " + d + " (a block model reaches -16 to 32)");
            }
        }
        if (el.has("rotation")) {
            double angle = el.getAsJsonObject("rotation").get("angle").getAsDouble();
            assertTrue(ANGLES.contains(angle), part + ": a turn of " + angle + " degrees");
        }
        for (Map.Entry<String, JsonElement> f : el.getAsJsonObject("faces").entrySet()) {
            for (JsonElement v : f.getValue().getAsJsonObject().getAsJsonArray("uv")) {
                double d = v.getAsDouble();
                assertTrue(d >= -1e-6 && d <= 16 + 1e-6, part + ": a " + f.getKey() + " face's uv " + d);
            }
        }
    }

    @Test
    void theOutlinesGuardsAndPerchesLieWhereTheLilyStandsWhicheverWayItTurns() {
        AABB blocks = new AABB(-1, 0, -1, 2, 2, 2);
        for (String species : BLOCKS.keySet()) {
            boolean river = species.equals("river_lily");
            List<String> stages = river ? java.util.Arrays.stream(RiverLilyStage.values()).map(RiverLilyStage::getSerializedName).toList()
                    : java.util.Arrays.stream(ImpalaLilyStage.values()).map(ImpalaLilyStage::getSerializedName).toList();
            for (int n = 0; n < LilyShape.FORMS; n++) {
                LilyShape grown = LilyShape.of(species, "grown", n);
                for (int q = 0; q < 4; q++) {
                    List<Vec3i> guards = grown.guards(q);
                    assertTrue(guards.stream().allMatch(g -> Math.abs(g.getX()) <= 1 && Math.abs(g.getZ()) <= 1 && g.getY() >= 0
                            && g.getY() <= 1 && !(g.getX() == 0 && g.getY() == 0 && g.getZ() == 0)), species + " " + n + ": guards " + guards);
                    if (!river) {
                        assertTrue(guards.contains(new Vec3i(0, 1, 0)), species + " " + n + ": no guard over its trunk");
                    }
                    for (String stage : stages) {
                        AABB outline = grown.outline(stage, q, 0, 0, 0).bounds();
                        assertTrue(blocks.contains(outline.getMinPosition()) && outline.maxX <= 2 && outline.maxY <= 2 && outline.maxZ <= 2,
                                species + " " + n + " " + stage + " turned " + q + ": its outline " + outline);
                        // a perch at every flower drawn: some in every stage in flower, none with no flower out (a seeding
                        // river lily's last flower or two keep theirs, with no nectar left in them)
                        List<LilyShape.Perch> perches = grown.perches(stage, q);
                        boolean open = river ? RiverLilyStage.byName(stage).open() : stage.equals("flowering");
                        boolean none = stage.equals("leafy") || stage.equals("buds") || stage.equals("pods");
                        assertTrue(open ? perches.size() >= 2 : !none || perches.isEmpty(), species + " " + n + " " + stage + ": "
                                + perches.size() + " perches");
                        AABB near = outline.inflate(0.3);
                        for (LilyShape.Perch p : perches) {
                            assertTrue(near.contains(p.flower()) && near.contains(p.at()), species + " " + n + " " + stage + " turned " + q
                                    + ": a perch at " + p.at() + " for a flower at " + p.flower() + " away from its outline " + outline);
                            // the flower in one of its blocks (its root's or a guard's), so nothing put beside it hides it
                            Vec3i cell = new Vec3i((int) Math.floor(p.flower().x), (int) Math.floor(p.flower().y),
                                    (int) Math.floor(p.flower().z));
                            assertTrue(cell.equals(Vec3i.ZERO) || guards.contains(cell), species + " " + n + " " + stage + " turned " + q
                                    + ": a flower at " + p.flower() + " in a block with no guard");
                        }
                    }
                }
            }
            for (String size : river ? List.of("young", "sprout") : List.of("young", "seedling")) {
                for (int n = 0; n < LilyShape.FORMS; n++) {
                    AABB outline = LilyShape.of(species, size, n).outline("leafy", 0, 0, 0, 0).bounds();
                    // (a young one has no guards: it keeps to its block, its tallest leaf tips a pixel or two over it at most)
                    assertTrue(outline.minX >= 0 && outline.minZ >= 0 && outline.maxX <= 1 && outline.maxY <= 1.125 && outline.maxZ <= 1,
                            species + " " + size + " " + n + ": its outline " + outline + " leaves its block");
                }
            }
        }
    }
}
