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

import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.vertex.PoseStack;

import com.antcolonies.client.BoneFrames;
import com.antcolonies.client.LegStance;
import com.antcolonies.client.LegsIn;
import com.antcolonies.client.SideRoom;
import com.antcolonies.entity.body.BodyPlans;
import com.antcolonies.savanna.SavannaMod;

import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.cache.object.GeoCube;
import software.bernie.geckolib.cache.object.GeoVertex;
import software.bernie.geckolib.loading.json.raw.Model;
import software.bernie.geckolib.loading.json.typeadapter.KeyFramesAdapter;
import software.bernie.geckolib.loading.object.BakedModelFactory;
import software.bernie.geckolib.loading.object.GeometryTree;
import software.bernie.geckolib.util.RenderUtil;

/**
 * The legs-in walk ({@code client/LegsIn}) with the game's own code, the Matabele's real model and her real walks: she walks
 * out of the open into a passage 8 pixels wide and out again. The poses are written to {@code savanna/build/minecraft-junit/build/legs_in/} for
 * {@code tools/legs_in_look.py}.
 */
class LegsInWalkTest {
    private static final String ASSETS = "/assets/antcolonies/";
    private static final String[] LEGS = {"l1", "r1", "l2", "r2", "l3", "r3"};
    /** How big a usual big one is drawn: her renderer's scale times her size (15 mm on 30 mm a block). */
    private static final double USUAL = 0.633 * 0.5 / 0.94114;
    /** The passage: from here to there along her way, and half its width (pixels). */
    private static final double IN = 24.0;
    private static final double OUT = 56.0;
    private static final double HALF = 4.0;

    @BeforeAll
    static void signUp() {
        BodyPlans.signUp(SavannaMod.class, "/assets/antcolonies/body_plans/");
    }

    private static JsonObject json(String path) throws Exception {
        try (InputStream in = LegsInWalkTest.class.getResourceAsStream(path)) {
            assertNotNull(in, path);
            return JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
        }
    }

    /** One insect: its model, its walk, and what the game keeps for it. */
    private static final class Ant {
        final double size;
        final Map<String, GeoBone> bones = new HashMap<>();
        final LegsIn legs;
        final LegStance stance = new LegStance();
        final SideRoom room = new SideRoom();
        final Matrix4f placed = new Matrix4f();
        final JsonObject clips;
        final Map<String, Vector3f> ends = new HashMap<>();

        Ant(String model, double size) throws Exception {
            this.size = size;
            Model raw = KeyFramesAdapter.GEO_GSON.fromJson(json(ASSETS + "geo/entity/" + model + ".geo.json"), Model.class);
            BakedGeoModel baked = BakedModelFactory.DEFAULT_FACTORY.constructGeoModel(GeometryTree.fromModel(raw));
            baked.topLevelBones().forEach(this::name);
            legs = LegsIn.of(BodyPlans.of(model), bones::get);
            assertNotNull(legs, model);
            clips = json(ASSETS + "animations/entity/" + model + ".animation.json").getAsJsonObject("animations");
            for (String leg : LEGS) {
                Vector3f low = corners(bones.get("leg_" + leg + "_foot"), true).stream()
                        .min((a, b) -> Float.compare(a.y, b.y)).orElseThrow();
                ends.put(leg, BoneFrames.chain(bones.get("leg_" + leg + "_foot"), true).invert().transformPosition(low));
            }
        }

        private void name(GeoBone bone) {
            bone.saveInitialSnapshot();
            bones.put(bone.getName(), bone);
            bone.getChildBones().forEach(this::name);
        }

        double stride(String clip) {
            return Double.parseDouble(clips.getAsJsonObject(clip).getAsJsonObject("timeline").get("0").getAsString().split(" ")[1]);
        }

        /** The bones as the clip has them at this part of it. */
        void pose(String clip, double part) {
            JsonObject c = clips.getAsJsonObject(clip);
            double t = (part - Math.floor(part)) * c.get("animation_length").getAsDouble();
            JsonObject moved = c.getAsJsonObject("bones");
            for (GeoBone bone : bones.values()) {
                JsonObject keys = moved.has(bone.getName()) ? moved.getAsJsonObject(bone.getName()) : new JsonObject();
                double[] turn = at(keys.get("rotation"), t);
                double[] move = at(keys.get("position"), t);
                var r = bone.getInitialSnapshot();
                bone.updateRotation(r.getRotX() - (float) Math.toRadians(turn[0]), r.getRotY() - (float) Math.toRadians(turn[1]),
                        r.getRotZ() + (float) Math.toRadians(turn[2]));
                bone.updatePosition((float) move[0], (float) move[1], (float) move[2]);
            }
        }

        private static double[] at(JsonElement keys, double t) {
            if (keys == null) {
                return new double[3];
            }
            if (keys.isJsonArray()) {
                return numbers(keys);
            }
            double t0 = Double.NEGATIVE_INFINITY;
            double t1 = Double.POSITIVE_INFINITY;
            double[] a = null;
            double[] b = null;
            for (Map.Entry<String, JsonElement> e : keys.getAsJsonObject().entrySet()) {
                double k = Double.parseDouble(e.getKey());
                JsonElement v = e.getValue().isJsonObject() ? e.getValue().getAsJsonObject().get("post") : e.getValue();
                if (k <= t && k > t0) {
                    t0 = k;
                    a = numbers(v);
                }
                if (k > t && k < t1) {
                    t1 = k;
                    b = numbers(v);
                }
            }
            if (a == null || b == null) {
                return a == null ? b : a;
            }
            for (int i = 0; i < 3; i++) {
                a[i] += (b[i] - a[i]) * (t - t0) / (t1 - t0);
            }
            return a;
        }

        private static double[] numbers(JsonElement e) {
            JsonArray a = e.getAsJsonArray();
            return new double[] {a.get(0).getAsDouble(), a.get(1).getAsDouble(), a.get(2).getAsDouble()};
        }

        /** Puts her this far along her way (pixels), walking toward -z in the middle of the passage, a little aside. */
        void place(double gone, double aside) {
            placed.translation((float) (aside / 16.0), 0.0F, (float) (-gone / 16.0)).scale((float) size);
        }

        /** The end of a foot in the world (pixels). */
        Vector3f end(String leg) {
            Vector3f p = BoneFrames.chain(bones.get("leg_" + leg + "_foot"), false).transformPosition(ends.get(leg), new Vector3f());
            return placed.transformPosition(p).mul(16.0F);
        }

        /** Her knee in the world (pixels). */
        Vector3f knee(String leg) {
            GeoBone shin = bones.get("leg_" + leg + "_lower");
            Vector3f p = new Vector3f(shin.getPivotX(), shin.getPivotY(), shin.getPivotZ()).div(16.0F);
            return placed.transformPosition(BoneFrames.chain(shin, false).transformPosition(p)).mul(16.0F);
        }

        /** Every corner of a bone's boxes in the model's frame. */
        List<Vector3f> corners(GeoBone bone, boolean rest) {
            Matrix4f frame = BoneFrames.chain(bone, rest);
            List<Vector3f> out = new ArrayList<>();
            for (GeoCube cube : bone.getCubes()) {
                PoseStack stack = new PoseStack();
                RenderUtil.translateToPivotPoint(stack, cube);
                RenderUtil.rotateMatrixAroundCube(stack, cube);
                RenderUtil.translateAwayFromPivotPoint(stack, cube);
                for (var quad : cube.quads()) {
                    if (quad != null) {
                        for (GeoVertex v : quad.vertices()) {
                            out.add(frame.transformPosition(stack.last().pose().transformPosition(v.position(), new Vector3f())));
                        }
                    }
                }
            }
            return out;
        }

        /** Left end, right end and top of her whole body but the feelers, in the world (pixels). */
        double[] bounds() {
            double[] b = {99, -99, -99};
            for (GeoBone bone : bones.values()) {
                if (!bone.getName().startsWith("antenna")) {
                    for (Vector3f p : corners(bone, false)) {
                        placed.transformPosition(p).mul(16.0F);
                        b[0] = Math.min(b[0], p.x);
                        b[1] = Math.max(b[1], p.x);
                        b[2] = Math.max(b[2], p.y);
                    }
                }
            }
            return b;
        }

        JsonObject saved() {
            JsonObject out = new JsonObject();
            for (GeoBone bone : bones.values()) {
                var r = bone.getInitialSnapshot();
                JsonArray a = new JsonArray();
                for (double v : new double[] {-Math.toDegrees(bone.getRotX() - r.getRotX()), -Math.toDegrees(bone.getRotY() - r.getRotY()),
                        Math.toDegrees(bone.getRotZ() - r.getRotZ()), bone.getPosX(), bone.getPosY(), bone.getPosZ()}) {
                    a.add(Math.round(v * 1000.0) / 1000.0);
                }
                out.add(bone.getName(), a);
            }
            return out;
        }
    }

    private static void passage(SideRoom room, double half) {
        room.add(half / 16.0, 0.0, -OUT / 16.0, 1.0, 1.0, -IN / 16.0);
        room.add(-1.0, 0.0, -OUT / 16.0, -half / 16.0, 1.0, -IN / 16.0);
        room.add(-1.0, -1.0, -8.0, 1.0, 0.0, 8.0);          // the floor
        room.add(-1.0, 0.5, -OUT / 16.0, 1.0, 1.0, -IN / 16.0); // the roof
    }

    private record Walked(double slide, double inWall, double widestInside, double stanceInside, double widestOutside, double[] opened, double knee, double setInWall) {
    }

    /** She walks through the passage; what matters is measured on every picture. */
    private static Walked walk(Ant ant, String clip, double pace, double fps, double aside, String save) throws Exception {
        return walk(ant, clip, pace, fps, aside, save, 0.0);
    }

    /** The same, from a stand at {@code start}, where she had just lifted every foot and put it down again. */
    private static Walked walk(Ant ant, String clip, double pace, double fps, double aside, String save, double start) throws Exception {
        double stride = ant.stride(clip);
        passage(ant.room, HALF);
        if (start > 0.0) {
            ant.place(start, aside);
            for (int i = 0; i < 3; i++) {
                ant.pose("walk", 0.0);
                for (GeoBone bone : ant.bones.values()) {
                    var r = bone.getInitialSnapshot();
                    bone.updateRotation(r.getRotX(), r.getRotY(), r.getRotZ());
                    bone.updatePosition(0.0F, 0.0F, 0.0F);
                }
                if (i == 1) {
                    GeoBone body = ant.bones.get("leg_l1").getParent();
                    body.updatePosition(0.0F, 6.0F, 0.0F);
                }
                ant.legs.frame(ant.stance, ant.room, ant.placed, ant.size, -1.0 + i * 0.3, Double.NaN, false, 0);
            }
        }
        double knee = 99.0;
        double setInWall = -99.0;
        // (from a stand the clip's first picture puts the feet elsewhere at once: a foot counts from its first step on)
        java.util.Set<String> stepped = new java.util.HashSet<>(start > 0.0 ? List.of() : List.of(LEGS));
        Map<String, Vector3f> set = new HashMap<>();
        double slide = 0.0;
        double inWall = -99.0;
        double widestInside = 0.0;
        double widestOutside = 0.0;
        double stanceInside = 0.0;
        double[] opened = {Double.NaN, Double.NaN, Double.NaN};
        JsonArray frames = new JsonArray();
        for (int i = 0; start + i / fps * pace < OUT + 24.0; i++) {
            double gone = start + i / fps * pace;
            ant.pose(clip, (gone - start) / ant.size / stride);
            ant.place(gone, aside);
            Map<String, Boolean> down = new HashMap<>();
            for (String leg : LEGS) {
                down.put(leg, ant.end(leg).y < 0.05);
            }
            ant.legs.frame(ant.stance, ant.room, ant.placed, ant.size, i / fps * 20.0, stride, false, 0);
            for (int l = 0; l < 6; l++) {
                Vector3f end = ant.end(LEGS[l]);
                if (down.get(LEGS[l])) {
                    Vector3f first = set.putIfAbsent(LEGS[l], end);
                    if (first != null && first.z - end.z > 1.0F) {
                        set.put(LEGS[l], end);              // a whole step between two pictures
                    } else if (first != null) {
                        slide = Math.max(slide, Math.max(Math.abs(end.x - first.x), Math.abs(end.z - first.z)));
                    }
                } else {
                    set.remove(LEGS[l]);
                    stepped.add(LEGS[l]);
                }
                if (stepped.contains(LEGS[l]) && -end.z > IN && -end.z < OUT) {
                    inWall = Math.max(inWall, Math.abs(end.x) - HALF);
                    if (down.get(LEGS[l])) {
                        setInWall = Math.max(setInWall, Math.abs(end.x) - HALF);
                    }
                }
                if (gone > (IN + OUT) / 2.0 && Double.isNaN(opened[l / 2]) && ant.stance.stance(l) > 0.99) {
                    opened[l / 2] = gone - OUT;
                }
            }
            double[] b = start > 0.0 ? new double[3] : ant.bounds();     // (slow, and the same as from the open)
            if (gone > IN + 14.0 && gone < OUT - 14.0) {
                widestInside = Math.max(widestInside, b[1] - b[0]);
                for (String leg : LEGS) {
                    knee = Math.min(knee, (leg.startsWith("l") ? -1.0 : 1.0) * (ant.knee(leg).x - aside));
                }
                stanceInside = Math.max(stanceInside, ant.stance.stance(2));
            } else if (gone < IN - 14.0) {
                widestOutside = Math.max(widestOutside, b[1] - b[0]);
            }
            if (save != null) {
                JsonObject f = new JsonObject();
                f.addProperty("gone", gone);
                f.add("pose", ant.saved());
                frames.add(f);
            }
        }
        if (save != null) {
            Path dir = Path.of("build", "legs_in");
            Files.createDirectories(dir);
            JsonObject file = new JsonObject();
            file.addProperty("size", ant.size);
            file.addProperty("fps", fps);
            file.addProperty("aside", aside);
            file.addProperty("in", IN);
            file.addProperty("out", OUT);
            file.add("frames", frames);
            Files.writeString(dir.resolve(save + ".json"), file.toString());
        }
        Walked w = new Walked(slide, inWall, widestInside, stanceInside, widestOutside, opened, knee, setInWall);
        System.out.printf("LEGS-IN %s x%.2f %s %.0f px/s %.0f fps: slide %.3f, in the wall %.3f, wide inside %.2f (stance %.3f), outside %.2f, opened after the edge at %.1f %.1f %.1f, knee from the middle %.2f, set down in the wall %.3f%n",
                clip, ant.size / USUAL, save, pace, fps, slide, inWall, widestInside, stanceInside, widestOutside, opened[0], opened[1], opened[2], knee, setInWall);
        return w;
    }

    /**
     * What a frame costs: the sums for one insect in the passage, every foot worked out ({@code nanoseconds}), and with
     * no block near (nothing to do but look). Printed, not judged: a busy PC would fail it.
     */
    @Test
    void whatItCosts() throws Exception {
        Ant ant = new Ant("matabele_major", USUAL);
        passage(ant.room, HALF);
        ant.pose("walk", 0.3);
        ant.place(40.0, 0.0);
        float[][] legs = new float[18][3];
        GeoBone[] bones = new GeoBone[18];
        for (int i = 0; i < 18; i++) {
            bones[i] = ant.bones.get("leg_" + LEGS[i / 3] + new String[] {"", "_lower", "_foot"}[i % 3]);
            legs[i] = new float[] {bones[i].getRotX(), bones[i].getRotY(), bones[i].getRotZ()};
        }
        double best = Double.MAX_VALUE;
        for (int round = 0; round < 30; round++) {
            long start = System.nanoTime();
            for (int i = 0; i < 5000; i++) {
                for (int b = 0; b < 18; b++) {
                    bones[b].updateRotation(legs[b][0], legs[b][1], legs[b][2]);
                }
                ant.legs.frame(ant.stance, ant.room, ant.placed, ant.size, round * 1667.0 + i / 3.0, 9.0, false, 0);
            }
            best = Math.min(best, (System.nanoTime() - start) / 5000.0);
        }
        System.out.printf("LEGS-IN cost: %.2f thousandths of a millisecond an insect a frame in the passage%n", best / 1000.0);
    }

    @Test
    void sheDrawsHerLegsInAndNoFootSlides() throws Exception {
        for (double[] one : new double[][] {{1.0, 0.55}, {1.2, 0.48}}) {
            String who = one[0] > 1.0 ? "biggest" : "usual";
            Walked slow = walk(new Ant("matabele_major", USUAL * one[0]), "walk_slow", 6.0, 60.0, 0.0, who);
            Walked walk = walk(new Ant("matabele_major", USUAL * one[0]), "walk", 16.0, 60.0, 0.0, null);
            Walked fast = walk(new Ant("matabele_major", USUAL * one[0]), "walk_fast", 40.0, 60.0, 0.0, null);
            Walked few = walk(new Ant("matabele_major", USUAL * one[0]), "walk_fast", 40.0, 20.0, 0.0, null);
            for (Walked w : List.of(slow, walk, fast, few)) {
                assertTrue(w.slide < 0.1, who + ": a foot on the ground slides " + w.slide);
                assertTrue(w.inWall <= 0.0, who + ": a foot in the wall " + w.inWall);
                assertEquals(one[1], w.stanceInside, 0.005, who);
                assertTrue(w.knee > 0.5, who + ": a knee tips over her back, " + w.knee);
                assertTrue(w.widestInside < 4.0, who + ": " + w.widestInside + " wide, two cannot pass");
                // (at 20 pictures a second two pairs may fall on the same picture)
                assertTrue(w.opened[0] < w.opened[2] && (w == few || w.opened[0] < w.opened[1] && w.opened[1] < w.opened[2]), who + ": not pair by pair");
            }
        }
    }

    @Test
    void besideOneWallOnlyTheLegsOnThatSideComeIn() throws Exception {
        for (int side : new int[] {-1, 1}) {
            Ant ant = new Ant("matabele_major", USUAL);
            double wall = 2.1;
            ant.room.add(side > 0 ? wall / 16.0 : -1.0, 0.0, -1.0, side > 0 ? 1.0 : -wall / 16.0, 1.0, 1.0);
            ant.pose("walk", 0.0);
            ant.place(0.0, 0.0);
            ant.legs.frame(ant.stance, ant.room, ant.placed, ant.size, 0.0, Double.NaN, false, 0);
            for (int l = 0; l < 6; l++) {
                boolean near = LEGS[l].startsWith("r") == side > 0;
                assertTrue(near ? ant.stance.stance(l) < 0.7 : ant.stance.stance(l) == 1.0, LEGS[l] + " " + ant.stance.stance(l));
                assertTrue(ant.end(LEGS[l]).x * side < wall, LEGS[l] + " in the wall");
            }
        }
    }

    /**
     * In her lane of the passage, and from a stand at any place before it: no foot is set down in the wall. (One that swings
     * round the corner on its way in may brush it.)
     */
    @Test
    void sheKeepsHerFeetOutOfTheWallAsideAndFromAStand() throws Exception {
        for (String clip : List.of("walk_slow", "walk", "walk_fast")) {
            double worst = -99.0;
            double brushed = -99.0;
            for (double start = IN - 12.0; start < IN; start += 1.0) {
                Walked w = walk(new Ant("matabele_major", USUAL), clip, 16.0, 60.0, 1.9, null, start);
                worst = Math.max(worst, w.setInWall);
                brushed = Math.max(brushed, w.inWall);
            }
            assertTrue(worst < 0.05, clip + ": a foot set down in the wall " + worst);
            assertTrue(brushed < 0.6, clip + ": a foot swung through the wall " + brushed);
        }
    }
}
