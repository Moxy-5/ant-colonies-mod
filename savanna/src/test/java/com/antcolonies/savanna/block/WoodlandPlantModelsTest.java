package com.antcolonies.savanna.block;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.image.BufferedImage;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

import javax.imageio.ImageIO;

import org.junit.jupiter.api.Test;

import com.antcolonies.savanna.block.bush.RaisinBushShape;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import net.minecraft.core.Direction;

/**
 * Neon's two woodland plant packs ({@code docs/handoff/woodland_flowers.md}, {@code docs/handoff/woodland_plants.md};
 * {@code docs/plans/woodland-color.md}, step 1) and the red thornveld's three ({@code docs/plans/red-thornveld.md}, step 3;
 * the thorn bushes' parts are .obj models, {@code tools/thorn_bushes.js}) as the game reads them: every block state names a model of its form and
 * stage, turned by its facing as the data is ({@link RaisinBushShape#quarters}); every model, part and sheet is there and
 * every element is one Minecraft takes; every form's outlines lie in the blocks its guards hold (so nothing put beside it
 * cuts into it), its perches by its outline; every item has its model and picture. The game tests never load models.
 */
class WoodlandPlantModelsTest {
    private static final String ASSETS = "/assets/antcolonies/";
    private static final String DATA = "/data/antcolonies/";
    private static final Set<Double> ANGLES = Set.of(-45.0, -22.5, 0.0, 22.5, 45.0);
    /** How far (pixels) a leaf tip may reach past the blocks its plant holds: a pixel, as the young lilies' leaf tips. */
    private static final double SLACK = 1.0;

    /**
     * A plant of the packs: its forms, its stages (those with open flowers marked), its young looks. A low spreading
     * plant's outline (the lotus's, the melon's) is one box round a round plant, so its corners may reach the blocks
     * diagonally beside its root with no guard there: the game cuts its outline to its own blocks (the plan's step 4).
     */
    record Plant(String id, int forms, List<String> stages, Set<String> open, boolean nectar, List<String> small,
            boolean roundOutline) {
        Plant(String id, int forms, List<String> stages, Set<String> open, boolean nectar, List<String> small) {
            this(id, forms, stages, open, nectar, small, false);
        }
    }

    static final List<Plant> PLANTS = List.of(
            new Plant("sodom_apple", 5, List.of("leafy", "buds", "flowering", "fruiting"), Set.of("flowering", "fruiting"), true,
                    List.of("young", "sprout")),
            new Plant("lions_ear", 5, List.of("leafy", "buds", "early", "full", "seed"), Set.of("early", "full"), true,
                    List.of("young", "sprout")),
            new Plant("sun_daisy", 5, List.of("leafy", "buds", "flowering", "seed"), Set.of("flowering"), true,
                    List.of("young", "sprout")),
            new Plant("african_lily", 5, List.of("leafy", "buds", "flowering", "pods"), Set.of("flowering"), true,
                    List.of("young", "sprout")),
            new Plant("woodland_bush", 3, List.of("leafy", "flowers", "burned"), Set.of("flowers"), false,
                    List.of("young", "sprout")),
            new Plant("natal_plum", 3, List.of("leafy", "flowers", "green", "ripe", "ripe_half", "burned"), Set.of("flowers"),
                    false, List.of("young", "sprout")),
            new Plant("kei_apple", 3, List.of("leafy", "flowers", "green", "ripe", "ripe_half", "burned"), Set.of("flowers"),
                    false, List.of("young", "sprout")),
            new Plant("popcorn_cassia", 3, List.of("leafy", "buds", "flowering", "pods", "burned"), Set.of("flowering"), false,
                    List.of("young", "sprout")),
            new Plant("black_thorn", 3, List.of("leafy", "flowering", "burned"), Set.of("flowering"), false, List.of("young", "sprout")),
            new Plant("sickle_bush", 3, List.of("leafy", "flowering", "pods", "burned"), Set.of("flowering"), false,
                    List.of("young", "sprout")),
            new Plant("flame_lily", 5, List.of("leafy", "buds", "flowering", "pods"), Set.of("flowering"), true,
                    List.of("young", "sprout")),
            new Plant("blue_nile_lotus", 3, List.of("pad", "bud", "open"), Set.of("open"), false, List.of(), true),
            new Plant("horned_melon", 3, List.of("sprout", "vine", "flowering", "unripe", "ripe"), Set.of("flowering"), false,
                    List.of(), true));

    static final List<String> ITEMS = List.of("sodom_apple", "sodom_apple_seeds", "lions_ear_seeds", "sun_daisy_seeds",
            "african_lily_rhizome", "natal_plum", "natal_plum_seeds", "kei_apple", "kei_apple_seeds", "horned_melon",
            "horned_melon_slice", "horned_melon_seeds", "woodland_bush_seeds", "popcorn_cassia_seeds", "blue_nile_lotus_rhizome",
            "black_thorn_seeds", "sickle_bush_seeds", "flame_lily_tuber");

    private static JsonObject json(String path) throws Exception {
        try (InputStream in = WoodlandPlantModelsTest.class.getResourceAsStream(path)) {
            assertNotNull(in, "no file " + path);
            return JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
        }
    }

    private static BufferedImage png(String path) throws Exception {
        try (InputStream in = WoodlandPlantModelsTest.class.getResourceAsStream(path)) {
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

    private static void turnedByFacing(JsonObject v, String variant) {
        int y = v.has("y") ? v.get("y").getAsInt() : 0;
        assertEquals(90 * RaisinBushShape.quarters(Direction.byName(key(variant).get("facing"))), y, variant);
    }

    @Test
    void everyStateShowsItsFormAndStageTurnedByItsFacing() throws Exception {
        for (Plant p : PLANTS) {
            JsonObject grown = json(ASSETS + "blockstates/" + p.id() + ".json").getAsJsonObject("variants");
            int nectar = p.nectar() ? 4 : 1;
            assertEquals(p.forms() * 4 * p.stages().size() * nectar, grown.size(), p.id() + ": one variant for every state");
            Set<String> stages = new HashSet<>();
            for (Map.Entry<String, JsonElement> e : grown.entrySet()) {
                Map<String, String> k = key(e.getKey());
                stages.add(k.get("stage"));
                assertEquals(p.nectar(), k.containsKey("nectar"), e.getKey());
                JsonObject v = e.getValue().getAsJsonObject();
                assertEquals("antcolonies:block/" + p.id() + "/grown_" + k.get("shape") + "_" + k.get("stage"),
                        v.get("model").getAsString(), p.id() + " " + e.getKey());
                turnedByFacing(v, e.getKey());
            }
            assertEquals(new TreeSet<>(p.stages()), new TreeSet<>(stages), p.id() + ": its stages");
            for (String size : p.small()) {
                JsonObject variants = json(ASSETS + "blockstates/" + p.id() + "_" + size + ".json").getAsJsonObject("variants");
                assertEquals(p.forms() * 4, variants.size(), p.id() + "_" + size);
                for (Map.Entry<String, JsonElement> e : variants.entrySet()) {
                    JsonObject v = e.getValue().getAsJsonObject();
                    assertEquals("antcolonies:block/" + p.id() + "/" + size + "_" + key(e.getKey()).get("shape"),
                            v.get("model").getAsString(), p.id() + " " + e.getKey());
                    turnedByFacing(v, e.getKey());
                }
            }
            JsonObject guard = json(ASSETS + "blockstates/" + p.id() + "_guard.json").getAsJsonObject("variants");
            String guardModel = guard.getAsJsonObject("").get("model").getAsString();
            JsonObject model = json(ASSETS + "models/block/" + guardModel.substring("antcolonies:block/".length()) + ".json");
            assertFalse(model.has("elements"), p.id() + ": its guard is drawn as nothing");
        }
    }

    @Test
    void everyModelPartAndSheetIsThereAndEveryElementIsOneMinecraftTakes() throws Exception {
        for (Plant p : PLANTS) {
            List<String> blocks = new ArrayList<>(List.of(p.id()));
            p.small().forEach(s -> blocks.add(p.id() + "_" + s));
            Set<String> names = new TreeSet<>();
            for (String block : blocks) {
                JsonObject variants = json(ASSETS + "blockstates/" + block + ".json").getAsJsonObject("variants");
                variants.entrySet().forEach(e -> names.add(e.getValue().getAsJsonObject().get("model").getAsString()));
            }
            assertEquals(p.forms() * (p.stages().size() + p.small().size()), names.size(),
                    p.id() + ": a model for every form's stage and young look");
            Set<String> parts = new HashSet<>();
            for (String name : names) {
                assertTrue(name.startsWith("antcolonies:block/" + p.id() + "/"), name);
                JsonObject model = json(ASSETS + "models/block/" + name.substring("antcolonies:block/".length()) + ".json");
                assertEquals("neoforge:composite", model.get("loader").getAsString(), name);
                // cutout, as the raisin bush and Minecraft's own flowers; every part says it too (CompositePartsTest, 2026-12-08)
                assertEquals("minecraft:cutout", model.get("render_type").getAsString(), name);
                String particle = model.getAsJsonObject("textures").get("particle").getAsString();
                png(ASSETS + "textures/block/" + particle.substring("antcolonies:block/".length()) + ".png");
                assertFalse(model.getAsJsonObject("children").isEmpty(), name);
                for (Map.Entry<String, JsonElement> c : model.getAsJsonObject("children").entrySet()) {
                    JsonObject child = c.getValue().getAsJsonObject();
                    for (Map.Entry<String, JsonElement> t : child.getAsJsonObject("textures").entrySet()) {
                        String sheet = t.getValue().getAsString();
                        BufferedImage img = png(ASSETS + "textures/block/" + sheet.substring("antcolonies:block/".length()) + ".png");
                        assertTrue(img.getWidth() % 16 == 0 && img.getHeight() % 16 == 0, sheet + " is " + img.getWidth()
                                + " by " + img.getHeight() + " (sides a multiple of 16 keep the atlas's mipmaps)");
                    }
                    if (child.has("transform")) {
                        JsonObject tr = child.getAsJsonObject("transform");
                        assertEquals("center", tr.get("origin").getAsString(), name + " " + c.getKey());
                        JsonObject r = tr.getAsJsonObject("rotation");
                        assertTrue(r.has("y") && r.size() == 1, name + " " + c.getKey() + " turns about the upright only");
                    }
                    if (child.has("loader")) {
                        assertEquals("neoforge:obj", child.get("loader").getAsString(), name + " " + c.getKey());
                        checkObj(name, child);
                        continue;
                    }
                    String parent = child.get("parent").getAsString();
                    if (parts.add(parent)) {
                        JsonObject part = json(ASSETS + "models/block/" + parent.substring("antcolonies:block/".length()) + ".json");
                        assertFalse(part.getAsJsonArray("elements").isEmpty(), parent);
                        for (JsonElement el : part.getAsJsonArray("elements")) {
                            checkElement(parent, el.getAsJsonObject());
                        }
                    }
                }
            }
        }
        for (String item : ITEMS) {
            json(ASSETS + "models/item/" + item + ".json");
            png(ASSETS + "textures/item/" + item + ".png");
        }
    }

    private static List<String> lines(String path) throws Exception {
        try (InputStream in = WoodlandPlantModelsTest.class.getResourceAsStream(path)) {
            assertNotNull(in, "no file " + path);
            return new String(in.readAllBytes(), StandardCharsets.UTF_8).lines().toList();
        }
    }

    /** An .obj part: its .mtl there, every material's picture bound in the part, its points and picture corners ones it has, in reach. */
    private static void checkObj(String name, JsonObject child) throws Exception {
        String file = child.get("model").getAsString(), path = ASSETS + file.substring("antcolonies:".length());
        Map<String, String> pictures = new HashMap<>();
        String material = null;
        int points = 0, corners = 0, faces = 0;
        for (String line : lines(path)) {
            String[] w = line.trim().split("\\s+");
            switch (w[0]) {
                case "mtllib" -> {
                    for (String m : lines(path.substring(0, path.lastIndexOf('/') + 1) + w[1])) {
                        String[] k = m.trim().split("\\s+");
                        if (k[0].equals("newmtl")) {
                            material = k[1];
                        } else if (k[0].equals("map_Kd")) {
                            pictures.put(material, k[1]);
                        }
                    }
                }
                case "v" -> {
                    points++;
                    for (int i = 1; i <= 3; i++) {
                        double d = Double.parseDouble(w[i]);
                        assertTrue(d > -1.6 && d < 2.6, file + ": a point at " + d + " (its guards hold a block and a half round it)");
                    }
                }
                case "vt" -> corners++;
                case "usemtl" -> {
                    String picture = pictures.get(w[1]);
                    assertTrue(picture != null && picture.startsWith("#") && child.getAsJsonObject("textures").has(picture.substring(1)),
                            name + ": " + file + "'s material " + w[1] + " shows " + picture + ", which the model does not bind");
                }
                case "f" -> {
                    faces++;
                    assertTrue(w.length == 4 || w.length == 5, file + ": a face of " + (w.length - 1) + " corners");
                    for (int i = 1; i < w.length; i++) {
                        String[] at = w[i].split("/");
                        assertTrue(Integer.parseInt(at[0]) >= 1 && Integer.parseInt(at[0]) <= points && Integer.parseInt(at[1]) >= 1
                                && Integer.parseInt(at[1]) <= corners, file + ": a face's corner " + w[i] + " it does not have");
                    }
                }
                default -> {
                }
            }
        }
        assertTrue(faces > 0 && faces <= 400, name + ": " + file + " has " + faces + " faces (the raisin bush has 568 to 617)");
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

    /** The guards' cells (and the root's), as block offsets. */
    private static Set<List<Integer>> cells(JsonObject shape) {
        Set<List<Integer>> out = new HashSet<>();
        out.add(List.of(0, 0, 0));
        for (JsonElement g : shape.getAsJsonArray("guards")) {
            JsonArray a = g.getAsJsonArray();
            out.add(List.of(a.get(0).getAsInt(), a.get(1).getAsInt(), a.get(2).getAsInt()));
        }
        return out;
    }

    /** Whether the box (pixels round the root block's foot, x and z from its middle) lies in the cells, give or take SLACK. */
    private static String outside(double[] b, Set<List<Integer>> cells, boolean round) {
        int x0 = (int) Math.floor((b[0] + SLACK + 8) / 16), x1 = (int) Math.floor((b[3] - SLACK + 8) / 16);
        int y0 = (int) Math.floor((b[1] + SLACK) / 16), y1 = (int) Math.floor((b[4] - SLACK) / 16);
        int z0 = (int) Math.floor((b[2] + SLACK + 8) / 16), z1 = (int) Math.floor((b[5] - SLACK + 8) / 16);
        for (int x = x0; x <= x1; x++) {
            for (int y = Math.max(0, y0); y <= y1; y++) {
                for (int z = z0; z <= z1; z++) {
                    if (!cells.contains(List.of(x, y, z)) && !(round && x != 0 && z != 0)) {
                        return x + " " + y + " " + z;
                    }
                }
            }
        }
        return null;
    }

    private static double[] box(JsonElement e) {
        JsonArray a = e.getAsJsonArray();
        double[] out = new double[6];
        for (int i = 0; i < 6; i++) {
            out[i] = a.get(i).getAsDouble();
        }
        return out;
    }

    @Test
    void everyFormKeepsToTheBlocksItsGuardsHoldAndItsPerchesLieByIt() throws Exception {
        for (Plant p : PLANTS) {
            for (int n = 0; n < p.forms(); n++) {
                JsonObject shape = json(DATA + p.id() + "/grown_" + n + ".json");
                Set<List<Integer>> cells = cells(shape);
                for (List<Integer> c : cells) {
                    assertTrue(Math.abs(c.get(0)) <= 1 && Math.abs(c.get(2)) <= 1 && c.get(1) >= 0 && c.get(1) <= 1,
                            p.id() + " " + n + ": a guard at " + c);
                }
                JsonObject outlines = shape.getAsJsonObject("outlines");
                assertEquals(new TreeSet<>(p.stages()), new TreeSet<>(outlines.keySet()), p.id() + " " + n + ": outlines");
                for (String stage : p.stages()) {
                    double[] all = {99, 99, 99, -99, -99, -99};
                    for (JsonElement b : outlines.getAsJsonArray(stage)) {
                        double[] bx = box(b);
                        String cell = outside(bx, cells, p.roundOutline());
                        assertTrue(cell == null, p.id() + " " + n + " " + stage + ": its outline reaches block " + cell
                                + " with no guard there");
                        for (int i = 0; i < 3; i++) {
                            all[i] = Math.min(all[i], bx[i]);
                            all[i + 3] = Math.max(all[i + 3], bx[i + 3]);
                        }
                    }
                    String perchKey = shape.has("flower_perches") ? "flower_perches" : "perches";
                    JsonArray perches = shape.getAsJsonObject(perchKey).getAsJsonArray(stage);
                    if (p.open().contains(stage)) {
                        assertTrue(perches.size() >= 1, p.id() + " " + n + " " + stage + ": no flower perches");
                    }
                    for (JsonElement e : perches) {
                        // a flower's perch is {at, face, flower} (the lilies' layout) or a bare point (the bushes')
                        Map<String, JsonArray> points = new HashMap<>();
                        if (e.isJsonArray()) {
                            points.put("point", e.getAsJsonArray());
                        } else {
                            JsonObject o = e.getAsJsonObject();
                            points.put("at", o.getAsJsonArray("at"));
                            points.put("flower", o.getAsJsonArray("flower"));
                        }
                        for (Map.Entry<String, JsonArray> pt : points.entrySet()) {
                            String k = pt.getKey();
                            double[] v = box(pad(pt.getValue()));
                            boolean near = v[0] >= all[0] - 5 && v[0] <= all[3] + 5 && v[1] >= all[1] - 5 && v[1] <= all[4] + 5
                                    && v[2] >= all[2] - 5 && v[2] <= all[5] + 5;
                            assertTrue(near, p.id() + " " + n + " " + stage + ": a perch's " + k + " " + pt.getValue()
                                    + " away from its outline");
                        }
                    }
                }
            }
            for (String size : p.small()) {
                for (int n = 0; n < p.forms(); n++) {
                    JsonObject shape = json(DATA + p.id() + "/" + size + "_" + n + ".json");
                    for (Map.Entry<String, JsonElement> e : shape.getAsJsonObject("outlines").entrySet()) {
                        for (JsonElement b : e.getValue().getAsJsonArray()) {
                            String cell = outside(box(b), cells(shape), false);
                            assertTrue(cell == null, p.id() + " " + size + " " + n + ": its outline reaches block " + cell);
                        }
                    }
                }
            }
        }
    }

    private static JsonArray pad(JsonArray xyz) {
        JsonArray out = xyz.deepCopy();
        for (int i = 0; i < 3; i++) {
            out.add(xyz.get(i));
        }
        return out;
    }
}
