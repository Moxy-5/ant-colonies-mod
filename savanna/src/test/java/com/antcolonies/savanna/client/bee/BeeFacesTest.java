package com.antcolonies.savanna.client.bee;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;

import org.junit.jupiter.api.Test;

import com.google.gson.JsonParser;

import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.loading.json.raw.Model;
import software.bernie.geckolib.loading.json.typeadapter.KeyFramesAdapter;
import software.bernie.geckolib.loading.object.BakedModelFactory;
import software.bernie.geckolib.loading.object.GeometryTree;

/**
 * The honey bee worker's ready-made faces (2026-12-07): the whole calm bee is there, split into body, legs and wings,
 * and the legs go thinnest first exactly where they are under a pixel wide (the user's yes to leaving them out only
 * where they cannot be seen).
 */
class BeeFacesTest {
    private static final BakedGeoModel MODEL = model();

    private static BakedGeoModel model() {
        try (var in = BeeFacesTest.class.getResourceAsStream("/assets/antcolonies/geo/entity/honey_bee.geo.json")) {
            Model raw = KeyFramesAdapter.GEO_GSON.fromJson(JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)),
                    Model.class);
            return BakedModelFactory.getForNamespace("antcolonies").constructGeoModel(GeometryTree.fromModel(raw));
        } catch (java.io.IOException e) {
            throw new IllegalStateException(e);
        }
    }

    @Test
    void theCalmWorkerIsAllThere() {
        BeeFaces bee = BeeFaces.of(MODEL, BeeFaces.AS_MADE);
        assertEquals(156, bee.faces(), "the calm worker is 26 boxes (the sting and the pollen loads left out)");
        assertEquals(12 * 6, bee.legs.length / BeeFaces.FACE, "six legs of two boxes");
        assertEquals(2 * 6, bee.wings.length / BeeFaces.FACE, "two wings");
        assertEquals(bee.legs.length / BeeFaces.FACE, bee.legWidth.length);
        // flying wings are the same faces, only swung out
        assertEquals(bee.faces(), BeeFaces.of(MODEL, BeeFaces.wingsOut(40)).faces());
        BeeFaces far = BeeFaces.farLook(MODEL);
        assertEquals(0, far.legs.length + far.wings.length, "the far look has no legs and no wings");
        assertTrue(far.body.length > 0 && far.body.length < bee.body.length);
    }

    @Test
    void theWorkerIsItsCardsSize() {
        BeeFaces bee = BeeFaces.of(MODEL, BeeFaces.AS_MADE);
        float low = Float.MAX_VALUE, back = -Float.MAX_VALUE, front = Float.MAX_VALUE;
        for (float[] mesh : new float[][] {bee.body, bee.legs}) {
            for (int i = 0; i < mesh.length; i += BeeFaces.FACE) {
                for (int v = i + 4; v < i + BeeFaces.FACE; v += 5) {
                    low = Math.min(low, mesh[v + 1]);
                    front = Math.min(front, mesh[v + 2]);
                    back = Math.max(back, mesh[v + 2]);
                }
            }
        }
        assertEquals(0.0, low, 0.004, "its feet stand at 0");
        assertEquals(0.23, back - front, 0.03, "about 0.23 blocks long, antennae and all");
    }

    @Test
    void legsAreLeftOutThinnestFirstAndOnlyUnderAPixel() {
        BeeFaces bee = BeeFaces.of(MODEL, BeeFaces.AS_MADE);
        float[] width = bee.legWidth;
        for (int i = 1; i < width.length; i++) {
            assertTrue(width[i] <= width[i - 1], "the legs' boxes are kept thickest first");
        }
        float thickest = width[0], thinnest = width[width.length - 1];
        assertTrue(thinnest > 0.007F && thickest < 0.018F, "a leg is 0.008 to 0.016 blocks wide: " + thinnest + " to " + thickest);
        // Minecraft's normal view (70 degrees high) on a 1080p screen
        float reach = BeeBatch.reach((float) (1.0 / Math.tan(Math.toRadians(35))), 1080);
        assertEquals(bee.legs.length, bee.legsShown(3.0F / reach), "a swarm round the player keeps every leg");
        assertEquals(bee.legs.length, bee.legsShown(thinnest * 0.99F), "every leg at least a pixel wide is drawn");
        int some = bee.legsShown(9.0F / reach);
        assertTrue(some > 0 && some < bee.legs.length, "at 9 blocks the thin front legs are gone, the hind legs not");
        assertEquals(0, bee.legsShown(14.0F / reach), "past 13 blocks no leg is a pixel wide");
        // every box left out at a distance is under a pixel there
        for (double blocks = 1; blocks < 30; blocks += 0.5) {
            int shown = bee.legsShown((float) blocks / reach) / BeeFaces.FACE;
            for (int i = shown; i < width.length; i++) {
                assertTrue(width[i] * reach / blocks < 1.0, "a leg box " + width[i] + " wide left out at " + blocks + " blocks");
            }
        }
        // a spyglass (a tenth of the view) shows legs ten times as far
        float glass = BeeBatch.reach((float) (1.0 / Math.tan(Math.toRadians(3.5))), 1080);
        assertEquals(bee.legs.length, bee.legsShown(60.0F / glass), "through a spyglass legs show at 60 blocks");
    }

    @Test
    void theWallsSlotsAndTheCardsRules() {
        float[][] mature = com.antcolonies.savanna.bee.HiveSlots.slots("hanging", "stage_6");
        assertEquals(230, mature.length);
        assertEquals(95, com.antcolonies.savanna.bee.HiveSlots.slots("hanging", "stage_0").length);
        assertEquals(0, com.antcolonies.savanna.bee.HiveSlots.slots("hanging", "abandoned").length);
        assertEquals(119, com.antcolonies.savanna.bee.HiveSlots.launched(230), "52 in 100 of a mature wall fly");
        assertEquals(120, com.antcolonies.savanna.bee.HiveSlots.launched(265), "never more than 120");
        assertEquals(230 - 119, com.antcolonies.savanna.bee.HiveSlots.afterLaunch(mature, com.antcolonies.savanna.bee.HiveSlots.launched(230)).length);
        assertEquals(78, com.antcolonies.savanna.bee.HiveSlots.smoked(mature).length, "a smoked wall keeps 34 in 100");
        // a bee clings with its back along the slot's normal, whichever way the hive faces; four quarter turns are none
        for (float[] slot : mature) {
            for (int turns = 0; turns < 4; turns++) {
                org.joml.Vector3f back = com.antcolonies.savanna.bee.HiveSlots.cling(slot, turns).transformDirection(new org.joml.Vector3f(0, 1, 0));
                org.joml.Vector3f normal = new org.joml.Vector3f(slot[3], slot[4], slot[5]).normalize()
                        .rotateY((float) (Math.PI / 2) * turns);
                assertTrue(back.dot(normal) > 0.98F, "a wall bee's back is not out from the comb");
            }
            org.joml.Vector3f a = com.antcolonies.savanna.bee.HiveSlots.cling(slot, 0).transformPosition(new org.joml.Vector3f());
            org.joml.Vector3f b = com.antcolonies.savanna.bee.HiveSlots.cling(slot, 4).transformPosition(new org.joml.Vector3f());
            assertEquals(0.0, a.distance(b), 1.0E-4);
        }
    }

    /** The batch's off-screen rule never leaves out a bee whose feet are in the picture, and does leave out the rest. */
    @Test
    void noBeeInThePictureIsLeftOut() {
        BeeFaces bee = BeeFaces.of(MODEL, BeeFaces.AS_MADE);
        net.minecraft.client.Camera camera = new net.minecraft.client.Camera();     // looks along +z, up +y
        org.joml.Vector3f ahead = new org.joml.Vector3f(camera.getLookVector()), up = new org.joml.Vector3f(camera.getUpVector()),
                left = new org.joml.Vector3f(camera.getLeftVector());
        java.util.Random random = new java.util.Random(7);
        for (float fov : new float[] {70, 110, 30, 7}) {
            for (float aspect : new float[] {16 / 9F, 4 / 3F, 21 / 9F}) {
                org.joml.Matrix4f projection = new org.joml.Matrix4f().perspective((float) Math.toRadians(fov), aspect, 0.05F, 512);
                float high = (float) Math.tan(Math.toRadians(fov) / 2), wide = high * aspect;
                BeeBatch batch = new BeeBatch();
                int inPicture = 0, farOut = 0, keptFarOut = 0;
                for (int i = 0; i < 20000; i++) {
                    float x = (random.nextFloat() - 0.5F) * 30, y = (random.nextFloat() - 0.5F) * 30, z = (random.nextFloat() - 0.5F) * 30;
                    if (i % 2 == 0) {              // every other bee somewhere in the picture, however narrow the view
                        float deep = 0.05F + random.nextFloat() * 40;
                        org.joml.Vector3f at = new org.joml.Vector3f(ahead).mul(deep)
                                .add(new org.joml.Vector3f(left).mul((random.nextFloat() * 2 - 1) * deep * wide))
                                .add(new org.joml.Vector3f(up).mul((random.nextFloat() * 2 - 1) * deep * high));
                        x = at.x;
                        y = at.y;
                        z = at.z;
                    }
                    float depth = x * ahead.x + y * ahead.y + z * ahead.z, side = Math.abs(x * left.x + y * left.y + z * left.z),
                            rise = Math.abs(x * up.x + y * up.y + z * up.z);
                    boolean seen = depth > 0 && side <= depth * wide && rise <= depth * high;
                    // well outside: behind the eye, or over half as far again past the picture's edge and two blocks more
                    boolean out = depth < -1 || depth >= 0 && (side > depth * wide * 1.5F + 2 || rise > depth * high * 1.5F + 2);
                    batch.begin(camera, projection, 1080);
                    batch.add(new org.joml.Matrix4f().translation(x, y, z), bee, 0, -1);
                    if (seen) {
                        inPicture++;
                        assertEquals(1, batch.gathered(), "a bee in the picture was left out at " + x + " " + y + " " + z);
                    } else if (out) {
                        farOut++;
                        keptFarOut += batch.gathered();
                    }
                }
                assertTrue(inPicture > 9000 && farOut > 2000, "the test's own bees: " + inPicture + " in, " + farOut + " out");
                assertEquals(0, keptFarOut, "bees well off the screen were kept (view " + fov + ")");
            }
        }
    }
}
