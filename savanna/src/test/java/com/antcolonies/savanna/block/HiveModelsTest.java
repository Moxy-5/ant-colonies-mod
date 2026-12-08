package com.antcolonies.savanna.block;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

import com.antcolonies.savanna.block.hive.HiveModels;
import com.antcolonies.savanna.block.hive.HiveStage;
import com.antcolonies.savanna.client.bee.BeeWall;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import net.minecraft.client.resources.model.BlockModelRotation;

/**
 * Neon's hive files against the hive blocks (the bees' plan, stage 1; the game tests never load models): every state
 * of the three blocks has its one line in its state file, every model and picture named is there, a hanging hive takes
 * its lower block from stage 3 on in the state file and the slot file alike, each block draws its own share of the wall
 * once, and the wall's bees and the outline turn the way Minecraft turns the comb's model.
 */
class HiveModelsTest {
    private static final String ASSETS = "/assets/antcolonies/";
    private static final String[] FACINGS = {"north", "east", "south", "west"};

    private static JsonObject json(String path) throws Exception {
        try (InputStream in = HiveModelsTest.class.getResourceAsStream(ASSETS + path)) {
            assertNotNull(in, "no file " + path);
            return JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
        }
    }

    private static boolean exists(String path) throws Exception {
        try (InputStream in = HiveModelsTest.class.getResourceAsStream(ASSETS + path)) {
            return in != null;
        }
    }

    /** Every state of a hive block as its property values (the wall is drawn by the code, not the state file). */
    private static List<Map<String, String>> states(boolean cavity) {
        List<Map<String, String>> out = new ArrayList<>();
        for (String facing : FACINGS) {
            for (String half : new String[] {"upper", "lower"}) {
                for (HiveStage stage : cavity ? HiveStage.CAVITY : List.of(HiveStage.values())) {
                    for (String opened : cavity ? new String[] {"false", "true"} : new String[] {null}) {
                        Map<String, String> s = new HashMap<>(Map.of("facing", facing, "half", half, "stage", stage.getSerializedName()));
                        if (opened != null) {
                            s.put("opened", opened);
                        }
                        out.add(s);
                    }
                }
            }
        }
        return out;
    }

    private static HiveModels.Variant line(String block, Map<String, String> state) {
        HiveModels.Variant found = null;
        int fits = 0;
        for (HiveModels.Variant v : HiveModels.variants(block)) {
            boolean ok = true;
            for (Map.Entry<String, String> w : v.when().entrySet()) {
                ok &= w.getValue().equals(state.get(w.getKey()));
            }
            if (ok) {
                fits++;
                found = v;
            }
        }
        assertEquals(1, fits, block + " " + state + " fits " + fits + " lines of its state file");
        return found;
    }

    @Test
    void everyStateHasOneLineAndItsModelAndPicturesAreThere() throws Exception {
        for (String block : new String[] {"hanging_beehive", "cavity_beehive_acacia", "cavity_beehive_baobab"}) {
            boolean cavity = block.startsWith("cavity");
            List<Map<String, String>> states = states(cavity);
            assertEquals(states.size(), HiveModels.variants(block).size(), block + ": lines in the state file");
            for (Map<String, String> state : states) {
                HiveModels.Variant v = line(block, state);
                assertTrue(v.y() % 90 == 0 && v.y() >= 0 && v.y() < 360, block + " " + state + ": a turn of " + v.y());
                JsonObject model = json("models/" + v.model() + ".json");
                if (model.has("textures")) {
                    for (Map.Entry<String, JsonElement> t : model.getAsJsonObject("textures").entrySet()) {
                        String tex = t.getValue().getAsString();
                        if (tex.startsWith("antcolonies:")) {
                            assertTrue(exists("textures/" + tex.substring(12) + ".png"), v.model() + ": no picture " + tex);
                        }
                    }
                }
            }
            assertTrue(exists("models/item/" + block + ".json"), block + ": no item model");
        }
    }

    @Test
    void aHangingHiveTakesItsLowerBlockFromStageThreeOn() throws Exception {
        JsonObject slots = json("beehive/curtain_slots.json").getAsJsonObject("hanging");
        for (HiveStage stage : HiveStage.values()) {
            Map<String, String> lower = Map.of("facing", "north", "half", "lower", "stage", stage.getSerializedName());
            boolean empty = line("hanging_beehive", lower).model().equals("block/beehive_empty");
            assertEquals(!stage.twoBlocks(), empty, stage + ": the state file's lower block");
            assertEquals(stage.twoBlocks(), slots.getAsJsonObject(stage.getSerializedName()).get("uses_lower_block").getAsBoolean(),
                    stage + ": the slot file's uses_lower_block");
            if (!stage.twoBlocks()) {
                assertEquals(0, com.antcolonies.savanna.bee.HiveSlots.half(com.antcolonies.savanna.bee.HiveSlots.slots("hanging", stage.getSerializedName()), true).length,
                        stage + ": a one-block hive has bees below its block");
            }
        }
    }

    @Test
    void eachBlockDrawsItsOwnShareOfTheWallOnce() {
        List<float[][]> walls = new ArrayList<>();
        for (HiveStage stage : HiveStage.values()) {
            walls.add(com.antcolonies.savanna.bee.HiveSlots.slots("hanging", stage.getSerializedName()));
        }
        for (HiveStage stage : HiveStage.CAVITY) {
            walls.add(com.antcolonies.savanna.bee.HiveSlots.cavity(stage.getSerializedName(), false));
            walls.add(com.antcolonies.savanna.bee.HiveSlots.cavity(stage.getSerializedName(), true));
        }
        for (float[][] wall : walls) {
            float[][] up = com.antcolonies.savanna.bee.HiveSlots.half(wall, false), down = com.antcolonies.savanna.bee.HiveSlots.half(wall, true);
            assertEquals(wall.length, up.length + down.length, "the two halves share the wall");
            for (float[] s : down) {
                assertTrue(s[1] >= 0 && s[1] < 1, "a lower bee lifted to " + s[1]);
            }
            for (float[] s : up) {
                assertTrue(s[1] >= 0 && s[1] < 1.5, "an upper bee at " + s[1]);
            }
        }
        assertEquals(12, com.antcolonies.savanna.bee.HiveSlots.cavity("stage_6", false).length, "the mature hollow's guards on its apron");
        // 12 guards and 110 nurses, less the 30 nurses on the queen's patch (her court, stage 5) so she shows
        assertEquals(92, com.antcolonies.savanna.bee.HiveSlots.cavity("stage_6", true).length, "the mature hollow opened");
    }

    /** Minecraft turns a model's point about the block's middle by its state file's turn. */
    private static Vector3f minecraft(int y, Vector3f fromMiddle) {
        Matrix4f m = BlockModelRotation.by(0, y).getRotation().getMatrix();
        return m.transformPosition(new Vector3f(fromMiddle));
    }

    @Test
    void theWallAndTheOutlineTurnAsMinecraftTurnsTheComb() {
        Vector3f p = new Vector3f(0.31F, 0.12F, -0.27F);
        for (int y = 0; y < 360; y += 90) {
            Vector3f want = minecraft(y, p);
            Vector3f wall = new Vector3f(p).rotateY((float) (Math.PI / 2) * HiveModels.quarterTurns(y));
            assertTrue(want.distance(wall) < 1.0E-5F, "y " + y + ": the comb's point goes to " + want + ", the wall's to " + wall);
            // the outline's ground plan: a box from x 2 to 5 and z 1 to 12 pixels, its corners turned by Minecraft
            double[] plan = HiveModels.turned(new double[] {2, 1, 5, 12}, y);
            float minX = 99, minZ = 99, maxX = -99, maxZ = -99;
            for (float[] c : new float[][] {{2, 1}, {5, 1}, {2, 12}, {5, 12}}) {
                Vector3f t = minecraft(y, new Vector3f(c[0] / 16 - 0.5F, 0, c[1] / 16 - 0.5F));
                minX = Math.min(minX, (t.x() + 0.5F) * 16);
                maxX = Math.max(maxX, (t.x() + 0.5F) * 16);
                minZ = Math.min(minZ, (t.z() + 0.5F) * 16);
                maxZ = Math.max(maxZ, (t.z() + 0.5F) * 16);
            }
            assertEquals(minX, plan[0], 1.0E-4, "y " + y + ": x from");
            assertEquals(minZ, plan[1], 1.0E-4, "y " + y + ": z from");
            assertEquals(maxX, plan[2], 1.0E-4, "y " + y + ": x to");
            assertEquals(maxZ, plan[3], 1.0E-4, "y " + y + ": z to");
        }
    }
}
