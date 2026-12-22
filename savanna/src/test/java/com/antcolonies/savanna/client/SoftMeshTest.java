package com.antcolonies.savanna.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;

import org.junit.jupiter.api.Test;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;

import com.antcolonies.client.BoneMesh;
import com.antcolonies.entity.body.BodyPlans;
import com.antcolonies.savanna.SavannaMod;

import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.loading.json.raw.Model;
import software.bernie.geckolib.loading.json.typeadapter.KeyFramesAdapter;
import software.bernie.geckolib.loading.object.BakedModelFactory;
import software.bernie.geckolib.loading.object.GeometryTree;
import software.bernie.geckolib.util.RenderUtil;

/**
 * Soft joints drawn by the game (2026-12-12, {@code docs/plans/soft-spine.md}, step 5): every animal whose body plan names some is
 * drawn by the game's own code ({@link BoneMesh}, its {@code SoftMesh}) in the poses {@code tools/soft_joints_game.py golden} chose, and
 * every corner must land where the offline rule puts it; at rest it is drawn as before, and slices left out because they face away
 * from the eye really do.
 * What was drawn is written to {@code savanna/build/soft_joints/} for {@code soft_joints_game.py look}.
 */
class SoftMeshTest {
    private static final String ASSETS = "/assets/antcolonies/";
    /** The worst a corner may be off the offline rule (model pixels; a pixel is a 16th of a block). */
    private static final double CLOSE = 0.003;

    /** What would go to the graphics card, kept. */
    private static final class Kept implements VertexConsumer {
        final List<double[]> corners = new ArrayList<>();

        @Override
        public void addVertex(float x, float y, float z, int colour, float u, float v, int overlay, int light, float nx, float ny, float nz) {
            corners.add(new double[] {-x * 16.0, y * 16.0, z * 16.0, u, v, -nx, ny, nz});
        }

        @Override
        public VertexConsumer addVertex(float x, float y, float z) {
            throw new UnsupportedOperationException();
        }

        @Override
        public VertexConsumer setColor(int r, int g, int b, int a) {
            return this;
        }

        @Override
        public VertexConsumer setUv(float u, float v) {
            return this;
        }

        @Override
        public VertexConsumer setUv1(int u, int v) {
            return this;
        }

        @Override
        public VertexConsumer setUv2(int u, int v) {
            return this;
        }

        @Override
        public VertexConsumer setNormal(float x, float y, float z) {
            return this;
        }
    }

    private static JsonObject json(String path) throws Exception {
        try (InputStream in = SoftMeshTest.class.getResourceAsStream(path)) {
            assertNotNull(in, "no file " + path + " (python tools/soft_joints_game.py golden)");
            return JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
        }
    }

    private static BakedGeoModel model(String animal) throws Exception {
        Model raw = KeyFramesAdapter.GEO_GSON.fromJson(json(ASSETS + "geo/entity/" + animal + ".geo.json"), Model.class);
        return BakedModelFactory.DEFAULT_FACTORY.constructGeoModel(GeometryTree.fromModel(raw));
    }

    /** Turns the bones as a clip does: file degrees and pixels (a bone the pose does not name as the model has it). */
    private static void pose(GeoBone bone, JsonObject pose, Map<GeoBone, float[]> rest) {
        float[] r = rest.computeIfAbsent(bone, b -> new float[] {b.getRotX(), b.getRotY(), b.getRotZ()});
        double[] turn = new double[3], move = new double[3];
        if (pose != null && pose.has(bone.getName())) {
            JsonObject p = pose.getAsJsonObject(bone.getName());
            for (int i = 0; i < 3; i++) {
                turn[i] = p.getAsJsonArray("rotation").get(i).getAsDouble();
                move[i] = p.getAsJsonArray("position").get(i).getAsDouble();
            }
        }
        bone.updateRotation(r[0] - (float) Math.toRadians(turn[0]), r[1] - (float) Math.toRadians(turn[1]), r[2] + (float) Math.toRadians(turn[2]));
        bone.updatePosition((float) move[0], (float) move[1], (float) move[2]);
        bone.getChildBones().forEach(c -> pose(c, pose, rest));
    }

    /** Draws the model as GeckoLib walks it, each bone's corners kept apart. */
    private static void draw(PoseStack stack, GeoBone bone, boolean eye, Map<String, Float> soft, Map<String, List<double[]>> out) {
        stack.pushPose();
        RenderUtil.prepMatrixForBone(stack, bone);
        Kept kept = new Kept();
        BoneMesh.draw(stack.last(), bone, kept, 0, 0, -1, eye, () -> soft);
        out.put(bone.getName(), kept.corners);
        bone.getChildBones().forEach(c -> draw(stack, c, eye, soft, out));
        stack.popPose();
    }

    private static Map<String, List<double[]>> drawn(BakedGeoModel model, JsonObject pose, Map<GeoBone, float[]> rest, Map<String, Float> soft) {
        Map<String, List<double[]>> out = new HashMap<>();
        for (GeoBone top : model.topLevelBones()) {
            pose(top, pose, rest);
            draw(new PoseStack(), top, false, soft, out);
        }
        return out;
    }

    private static double[] point(JsonElement e) {
        JsonArray a = e.getAsJsonArray();
        return new double[] {a.get(0).getAsDouble(), a.get(1).getAsDouble(), a.get(2).getAsDouble()};
    }

    private static double apart(double[] a, double[] b) {
        return Math.sqrt((a[0] - b[0]) * (a[0] - b[0]) + (a[1] - b[1]) * (a[1] - b[1]) + (a[2] - b[2]) * (a[2] - b[2]));
    }

    /** The animals with soft joints, from the plans the game reads. */
    private static Map<String, Map<String, Float>> animals() throws Exception {
        BodyPlans.signUp(SavannaMod.class, ASSETS + "body_plans/");
        Map<String, Map<String, Float>> out = new java.util.TreeMap<>();
        for (JsonElement e : json(ASSETS + "body_plans/index.json").getAsJsonArray("plans")) {
            BodyPlans.Plan plan = BodyPlans.of(e.getAsString());
            if (plan != null && !plan.soft().isEmpty()) {
                out.put(plan.model(), plan.soft());
            }
        }
        return out;
    }

    @Test
    void theGameBendsABackAsTheOfflineRuleDoes() throws Exception {
        Map<String, Map<String, Float>> animals = animals();
        assertEquals(Map.of("chest", 1.2F, "hips", 1.2F, "neck", 1.2F), animals.get("honey_badger"), "the badger's soft joints");
        for (String animal : animals.keySet()) {
            Map<String, Float> soft = animals.get(animal);
            JsonObject golden = json("/soft_joints/" + animal + ".json");
            BakedGeoModel model = model(animal), firmModel = model(animal);
            Map<GeoBone, float[]> rests = new java.util.IdentityHashMap<>();
            Map<String, List<double[]>> rest = drawn(model, null, rests, soft), firmRest = drawn(firmModel, null, rests, Map.of());
            // each drawn corner's place in the offline list
            Map<String, int[]> which = new HashMap<>();
            for (String bone : golden.getAsJsonObject("rest").keySet()) {
                JsonArray places = golden.getAsJsonObject("rest").getAsJsonArray(bone);
                List<double[]> at = new ArrayList<>();
                places.forEach(p -> at.add(point(p)));
                int[] of = new int[rest.get(bone).size()];
                for (int i = 0; i < of.length; i++) {
                    double[] c = rest.get(bone).get(i);
                    int best = 0;
                    for (int k = 1; k < at.size(); k++) {
                        best = apart(at.get(k), c) < apart(at.get(best), c) ? k : best;
                    }
                    assertTrue(apart(at.get(best), c) < CLOSE, animal + " at rest: " + bone + "'s corner at " + java.util.Arrays.toString(c)
                            + " is " + apart(at.get(best), c) + " px from the nearest the offline rule cuts (a changed model: python tools/soft_joints_game.py golden)");
                    of[i] = best;
                }
                which.put(bone, of);
                // at rest the same surface as before: every piece's paint area, summed, is the firm faces' (less the slices buried)
                double soften = paint(rest.get(bone)), firm = paint(firmRest.get(bone));
                assertTrue(soften <= firm * 1.0001 && soften > firm * 0.5, animal + ": " + bone + " shows " + soften + " of paint, firm " + firm);
            }
            double worst = 0.0, moved = 0.0;
            String worstAt = "";
            StringBuilder softOut = new StringBuilder("{\"rest\":").append(text(rest)), firmOut = new StringBuilder("{\"rest\":").append(text(firmRest));
            for (JsonElement e : golden.getAsJsonArray("poses")) {
                JsonObject pose = e.getAsJsonObject();
                String name = pose.get("name").getAsString();
                Map<String, List<double[]>> now = drawn(model, pose.getAsJsonObject("bones"), rests, soft);
                Map<String, List<double[]>> firm = drawn(firmModel, pose.getAsJsonObject("bones"), rests, Map.of());
                softOut.append(",\"").append(name).append("\":").append(text(now));
                firmOut.append(",\"").append(name).append("\":").append(text(firm));
                for (String bone : which.keySet()) {
                    JsonArray placed = pose.getAsJsonObject("placed").getAsJsonArray(bone);
                    for (int i = 0; i < which.get(bone).length; i++) {
                        double[] c = now.get(bone).get(i);
                        double off = apart(point(placed.get(which.get(bone)[i])), c);
                        moved = Math.max(moved, apart(rest.get(bone).get(i), c));
                        if (off > worst) {
                            worst = off;
                            worstAt = name + ", " + bone + " at " + java.util.Arrays.toString(rest.get(bone).get(i));
                        }
                        assertEquals(1.0, Math.sqrt(c[5] * c[5] + c[6] * c[6] + c[7] * c[7]), 1.0E-3, "a normal's length in " + name);
                    }
                }
                // a bone with no soft joint is drawn as ever
                for (String bone : now.keySet()) {
                    if (!which.containsKey(bone)) {
                        for (int i = 0; i < now.get(bone).size(); i++) {
                            assertTrue(apart(now.get(bone).get(i), firm.get(bone).get(i)) < 1.0E-4, name + ": " + bone + " moved");
                        }
                    }
                }
            }
            assertTrue(moved > 3.0, animal + ": the poses hardly move it (" + moved + " px)");
            assertTrue(worst < CLOSE, animal + ": a corner is drawn " + worst + " px off the offline rule: " + worstAt);
            Path dir = Path.of(System.getProperty("user.dir")).resolve(out());
            Files.createDirectories(dir);
            Files.writeString(dir.resolve(animal + "_soft.json"), softOut.append('}'));
            Files.writeString(dir.resolve(animal + "_hinged.json"), firmOut.append('}'));
            System.out.println("[soft joints] " + animal + ": " + new TreeSet<>(which.keySet()) + ", worst " + worst + " px off the offline rule; "
                    + which.keySet().stream().mapToInt(b -> rest.get(b).size() / 4).sum() + " faces where "
                    + which.keySet().stream().mapToInt(b -> firmRest.get(b).size() / 4).sum() + " were");
        }
    }

    /**
     * Slices turned away from the eye are left out, and only those: seen from all round in every pose, each one left out shows its
     * back by the way its own corners lie.
     */
    @Test
    void onlySlicesTurnedAwayAreLeftOut() throws Exception {
        Map<String, Map<String, Float>> animals = animals();
        for (String animal : animals.keySet()) {
            BakedGeoModel model = model(animal);
            Map<GeoBone, float[]> rests = new java.util.IdentityHashMap<>();
            int left = 0, all = 0;
            for (JsonElement e : json("/soft_joints/" + animal + ".json").getAsJsonArray("poses")) {
                for (int turn = 0; turn < 8; turn++) {
                    for (GeoBone top : model.topLevelBones()) {
                        pose(top, e.getAsJsonObject().getAsJsonObject("bones"), rests);
                        Map<String, List<double[]>> every = new HashMap<>(), seen = new HashMap<>();
                        for (boolean eye : new boolean[] {false, true}) {
                            PoseStack stack = new PoseStack();
                            stack.translate(0.0, -0.6 + 0.3 * (turn % 3), -3.0);    // the eye 3 blocks off, over and under it
                            stack.mulPose(com.mojang.math.Axis.YP.rotationDegrees(turn * 45.0F + 10.0F));
                            draw(stack, top, eye, animals.get(animal), eye ? seen : every);
                        }
                        for (String bone : List.of("chest", "waist", "hips", "neck")) {
                            List<double[]> a = every.get(bone), s = seen.get(bone);
                            int at = 0;
                            for (int f = 0; f < a.size(); f += 4) {
                                all++;
                                if (at < s.size() && apart(a.get(f), s.get(at)) < 1.0E-6 && apart(a.get(f + 2), s.get(at + 2)) < 1.0E-6
                                        && apart(a.get(f + 1), s.get(at + 1)) < 1.0E-6) {
                                    at += 4;
                                    continue;
                                }
                                left++;
                                double[] p = a.get(f), n = a.get(f), q = a.get(f + 1), r = a.get(f + 2), t = a.get(f + 3);
                                double[] u = {r[0] - p[0], r[1] - p[1], r[2] - p[2]}, w = {t[0] - q[0], t[1] - q[1], t[2] - q[2]};
                                double[] g = {u[1] * w[2] - u[2] * w[1], u[2] * w[0] - u[0] * w[2], u[0] * w[1] - u[1] * w[0]};
                                double sign = Math.signum(g[0] * n[5] + g[1] * n[6] + g[2] * n[7]);
                                assertTrue(sign * (g[0] * p[0] + g[1] * p[1] + g[2] * p[2]) > 0.0, bone + ": a slice facing the eye is left out");
                            }
                            assertEquals(s.size(), at, bone + ": a slice drawn that was not there");
                        }
                    }
                }
            }
            assertTrue(left > all * 0.3 && left < all * 0.6, animal + ": " + left + " of " + all + " slices left out, not about half");
        }
    }

    /** Where {@code soft_joints_game.py look} finds what was drawn, from wherever the tests are run. */
    private static String out() {
        Path here = Path.of(System.getProperty("user.dir")).toAbsolutePath();
        while (here != null && !Files.isDirectory(here.resolve("savanna/src/main"))) {
            here = here.getParent();
        }
        return here == null ? "build/soft_joints" : here.resolve("savanna/build/soft_joints").toString();
    }

    private static double paint(List<double[]> corners) {
        double sum = 0.0;
        for (int f = 0; f < corners.size(); f += 4) {
            for (int[] t : new int[][] {{0, 1, 2}, {0, 2, 3}}) {
                double[] a = corners.get(f + t[0]), b = corners.get(f + t[1]), c = corners.get(f + t[2]);
                sum += Math.abs((b[3] - a[3]) * (c[4] - a[4]) - (c[3] - a[3]) * (b[4] - a[4])) / 2.0;
            }
        }
        return sum;
    }

    private static StringBuilder text(Map<String, List<double[]>> bones) {
        StringBuilder s = new StringBuilder("[");
        for (List<double[]> corners : bones.values()) {
            for (int f = 0; f < corners.size(); f += 4) {
                s.append(s.length() > 1 ? ",[" : "[");
                for (int c = 0; c < 4; c++) {
                    double[] p = corners.get(f + c);
                    s.append(c > 0 ? ",[" : "[");
                    for (int k = 0; k < 5; k++) {
                        s.append(k > 0 ? "," : "").append(Math.round(p[k] * 1.0E4) / 1.0E4);
                    }
                    s.append(']');
                }
                s.append(']');
            }
        }
        return s.append(']');
    }
}
