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

import javax.imageio.ImageIO;

import org.junit.jupiter.api.Test;

import com.antcolonies.savanna.block.bush.RaisinBushShape;
import com.antcolonies.savanna.block.bush.RaisinStage;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import net.minecraft.core.Direction;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * The raisin bush's files (written by {@code tools/raisin_bush.py game}, the page's own maker; the plan's step 2) are what
 * the game reads: every block state names the model its stage and fruit left call for ({@link RaisinStage#sheet}) turned
 * by its facing as the bush's data is ({@link RaisinBushShape#quarters}); every model, part and sheet is there; every
 * element is one Minecraft accepts (inside the model's reach, a legal turn); and the outline, perches and climbing lines
 * lie where the bush stands, whichever way it is turned (the game tests never load models).
 */
class RaisinBushModelsTest {
    private static final String ASSETS = "/assets/antcolonies/";
    private static final String PREFIX = "antcolonies:block/raisin_bush/";
    private static final Set<Double> ANGLES = Set.of(-45.0, -22.5, 0.0, 22.5, 45.0);

    private static JsonObject json(String path) throws Exception {
        try (InputStream in = RaisinBushModelsTest.class.getResourceAsStream(path)) {
            assertNotNull(in, "no file " + path);
            return JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
        }
    }

    private static BufferedImage png(String path) throws Exception {
        try (InputStream in = RaisinBushModelsTest.class.getResourceAsStream(path)) {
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

    @Test
    void everyGrownBushStateShowsItsStagesSheetTurnedByItsFacing() throws Exception {
        JsonObject variants = json(ASSETS + "blockstates/raisin_bush.json").getAsJsonObject("variants");
        assertEquals(RaisinBushShape.SHAPES * 4 * RaisinStage.values().length * (RaisinStage.FULL + 1), variants.size(),
                "one variant for every state");
        for (Map.Entry<String, JsonElement> e : variants.entrySet()) {
            Map<String, String> k = key(e.getKey());
            RaisinStage stage = RaisinStage.byName(k.get("stage"));
            assertNotNull(stage, e.getKey());
            int bites = Integer.parseInt(k.get("bites"));
            JsonObject v = e.getValue().getAsJsonObject();
            assertEquals(PREFIX + "grown_" + k.get("shape") + "_" + stage.sheet(bites), v.get("model").getAsString(), e.getKey());
            int y = v.has("y") ? v.get("y").getAsInt() : 0;
            assertEquals(90 * RaisinBushShape.quarters(Direction.byName(k.get("facing"))), y, e.getKey());
        }
    }

    @Test
    void everyModelPartAndSheetIsThereAndEveryElementIsOneMinecraftTakes() throws Exception {
        int models = 0;
        for (String block : List.of("raisin_bush", "raisin_bush_young", "raisin_bush_sprout")) {
            JsonObject variants = json(ASSETS + "blockstates/" + block + ".json").getAsJsonObject("variants");
            Set<String> names = new java.util.TreeSet<>();
            variants.entrySet().forEach(e -> names.add(e.getValue().getAsJsonObject().get("model").getAsString()));
            for (String name : names) {
                models++;
                JsonObject model = json(ASSETS + "models/block/" + name.substring("antcolonies:block/".length()) + ".json");
                assertEquals("neoforge:composite", model.get("loader").getAsString(), name);
                assertEquals("minecraft:cutout", model.get("render_type").getAsString(), name);
                for (Map.Entry<String, JsonElement> c : model.getAsJsonObject("children").entrySet()) {
                    JsonObject child = c.getValue().getAsJsonObject();
                    String sheet = child.getAsJsonObject("textures").get("sheet").getAsString();
                    BufferedImage img = png(ASSETS + "textures/block/" + sheet.substring("antcolonies:block/".length()) + ".png");
                    assertTrue(img.getWidth() % 16 == 0 && img.getHeight() % 16 == 0, sheet + " is " + img.getWidth() + " by "
                            + img.getHeight() + " (sides a multiple of 16 keep the atlas's mipmaps)");
                    if (child.has("transform")) {
                        JsonObject t = child.getAsJsonObject("transform");
                        assertEquals("center", t.get("origin").getAsString(), name + " " + c.getKey());
                        assertTrue(t.getAsJsonObject("rotation").has("y"), name + " " + c.getKey() + " turns about the upright only");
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
        assertEquals(RaisinBushShape.SHAPES * (8 + 1 + 1), models, "a composite model for every shape and sheet (7 of its round, burned)");
        for (String item : List.of("raisin_berries", "raisins")) {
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
    void theOutlinePerchesAndClimbsLieWhereTheBushStandsWhicheverWayItTurns() {
        AABB blocks = new AABB(-1, 0, -1, 2, 2, 2);
        for (RaisinBushShape.Kind kind : RaisinBushShape.Kind.values()) {
            for (int n = 0; n < RaisinBushShape.SHAPES; n++) {
                RaisinBushShape shape = RaisinBushShape.of(kind, n);
                for (int q = 0; q < 4; q++) {
                    AABB outline = shape.outline(q, 0, 0, 0).bounds();
                    assertTrue(blocks.contains(outline.getMinPosition()) && outline.maxX <= 2 && outline.maxY <= 2 && outline.maxZ <= 2,
                            kind + " " + n + " turned " + q + ": its outline " + outline);
                    if (kind != RaisinBushShape.Kind.GROWN) {
                        assertTrue(shape.perches(q).isEmpty(), kind + " has perches");
                        continue;
                    }
                    List<RaisinBushShape.Perch> perches = shape.perches(q);
                    assertTrue(perches.size() >= 40, kind + " " + n + ": only " + perches.size() + " perches");
                    List<List<Vec3>> climbs = shape.climbs(q);
                    for (RaisinBushShape.Perch p : perches) {
                        assertTrue(blocks.contains(p.at()) && blocks.contains(p.berry()), kind + " " + n + " turned " + q
                                + ": a perch at " + p.at() + " outside its blocks");
                        assertTrue(p.berry().y < p.at().y, "a berry over its perch at " + p.at());
                        assertTrue(p.climb() >= 0 && p.climb() < climbs.size(), "a perch's climbing line " + p.climb());
                    }
                    for (List<Vec3> line : climbs) {
                        Vec3 foot = line.get(0);
                        assertEquals(0.0, foot.y, 1e-6, "a climbing line starts on the ground");
                        assertTrue(Math.max(Math.abs(foot.x - 0.5), Math.abs(foot.z - 0.5)) > 1.5,
                                "a climbing line starts inside the bush's blocks, at " + foot);
                    }
                }
                // a quarter turn takes the east side south, as a block state's y of 90 turns its model
                Vec3 east = RaisinBushShape.inBlock(new Vec3(16, 0, 0), 1);
                assertEquals(0.5, east.x, 1e-9);
                assertEquals(1.5, east.z, 1e-9);
            }
        }
    }
}
