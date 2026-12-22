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
        assertEquals(11, com.antcolonies.savanna.bee.HiveSlots.cavity("stage_6", false).length,
                "the mature hollow closed: 8 bees round its hole and 3 on the combs seen through it");
        // 12 guards and 110 nurses, less the 30 nurses on the queen's patch (her court, stage 5) so she shows
        assertEquals(92, com.antcolonies.savanna.bee.HiveSlots.cavity("stage_6", true).length, "the mature hollow opened");
    }

    /**
     * A closed hollow is the tree hole with Neon's combs inside (the tree holes' plan, step 3): its bees sit round the open
     * hole ({@code beehive/hole_slots.json}, from {@code tools/tree_hole.py game}): so many a stage, the guards standing
     * on the sill (the opening's foot, 8 px up the lower block) looking out, the lip's bees on its crest round the opening,
     * the beard on the bark under the hole at stage 7 only, the comb bees inside the trunk; in launch order (the beard and
     * the lip fly first, the mouth's and the combs' are kept when smoked); its state lines draw the hole's models.
     */
    @Test
    void aClosedHollowsBeesSitRoundItsHole() throws Exception {
        Map<String, Integer> outside = Map.of("stage_1", 4, "stage_3", 6, "stage_5", 7, "stage_6", 8, "stage_7", 21, "raided", 6, "abandoned", 0);
        List<String> order = List.of("beard", "lip", "sill", "mouth", "comb");
        JsonObject file = json("beehive/hole_slots.json");
        for (HiveStage stage : HiveStage.CAVITY) {
            String name = stage.getSerializedName();
            float[][] all = com.antcolonies.savanna.bee.HiveSlots.hole(name);
            float[][] round = com.antcolonies.savanna.bee.HiveSlots.hole(name, "sill", "lip", "mouth", "beard");
            assertEquals((int) outside.get(name), round.length, name + ": bees round the hole");
            assertEquals(all.length, com.antcolonies.savanna.bee.HiveSlots.cavity(name, false).length, name + ": the closed wall is the hole's bees");
            assertEquals(name.equals("stage_7") ? 13 : 0, com.antcolonies.savanna.bee.HiveSlots.hole(name, "beard").length, name + ": a beard only about to swarm");
            int last = -1;
            for (JsonElement e : file.getAsJsonObject("stages").getAsJsonObject(name).getAsJsonArray("slots")) {
                int at = order.indexOf(e.getAsJsonObject().get("where").getAsString());
                assertTrue(at >= last, name + ": the slots are in launch order");
                last = at;
            }
            for (float[] s : com.antcolonies.savanna.bee.HiveSlots.hole(name, "sill")) {
                assertEquals(-0.5F, s[1], 1.0E-4F, name + ": a guard stands on the sill");
                assertEquals(1.0F, s[4], 1.0E-4F, name + ": standing up on it");
                assertTrue(s[2] > 0.5F && s[2] < 0.6F && Math.abs(s[0]) < 0.125F, name + ": on the sill outside the bark, within the opening");
            }
            for (float[] s : com.antcolonies.savanna.bee.HiveSlots.hole(name, "lip")) {
                assertEquals(0.59375F, s[2], 1.0E-4F, name + ": a bee on the lip's crest (1.5 px out of the bark)");
            }
            for (float[] s : com.antcolonies.savanna.bee.HiveSlots.hole(name, "beard")) {
                assertTrue(s[1] >= -1 && s[1] < -0.5F && s[2] >= 0.5F, name + ": the beard hangs on the bark under the sill");
            }
            for (float[] s : com.antcolonies.savanna.bee.HiveSlots.hole(name, "comb", "mouth")) {
                assertTrue(s[2] < 0.5F, name + ": a bee of the mouth or the combs is inside the bark");
            }
            for (String wood : new String[] {"acacia", "baobab"}) {
                for (String half : new String[] {"lower", "upper"}) {
                    Map<String, String> state = Map.of("facing", "south", "half", half, "opened", "false", "stage", name);
                    assertEquals("block/cavity_beehive_" + wood + "_hole_" + name + "_" + half, line("cavity_beehive_" + wood, state).model());
                }
            }
        }
        float[] mouth = com.antcolonies.savanna.bee.HiveSlots.mouth();
        assertTrue(mouth[0] == 0 && mouth[1] == 0.0625F && mouth[2] == 0.5F, "the mouth's middle on the bark");
        float[][] way = com.antcolonies.savanna.bee.HiveSlots.wayIn("stage_6", false);
        assertTrue(way.length == 2 && way[0][2] > 0.5F && way[1][2] < 0.5F && way[1][1] > way[0][1], "the way in: the sill's front, then in");
        assertEquals(0, com.antcolonies.savanna.bee.HiveSlots.wayIn("abandoned", false).length, "no way in where no bees live");
        // (BUGS 611) a place sits as exactly round a hive 12 million blocks out as round one at the world's middle
        net.minecraft.core.BlockPos near = new net.minecraft.core.BlockPos(3, 64, -7), far = near.offset(12_258_643, 0, -12_258_601);
        for (int turns = 0; turns < 4; turns++) {
            for (float[] at : new float[][] {mouth, way[0], way[1]}) {
                net.minecraft.world.phys.Vec3 a = com.antcolonies.savanna.bee.HiveSlots.place(near, at, turns),
                        b = com.antcolonies.savanna.bee.HiveSlots.place(far, at, turns);
                assertTrue(b.subtract(a).subtract(12_258_643, 0, -12_258_601).length() < 1.0E-6, "a place far out is rounded: " + a + " / " + b);
            }
            float[] slot = com.antcolonies.savanna.bee.HiveSlots.hole("stage_6", "sill")[0];
            net.minecraft.world.phys.Vec3 a = com.antcolonies.savanna.bee.HiveSlots.spot(near, slot, turns, 0.05).at(),
                    b = com.antcolonies.savanna.bee.HiveSlots.spot(far, slot, turns, 0.05).at();
            assertTrue(b.subtract(a).subtract(12_258_643, 0, -12_258_601).length() < 1.0E-6, "a bee's spot far out is rounded: " + a + " / " + b);
        }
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
