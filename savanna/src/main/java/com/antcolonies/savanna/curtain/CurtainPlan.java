package com.antcolonies.savanna.curtain;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.BitSet;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;

import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.slf4j.Logger;

import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.species.InsectSizes;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.logging.LogUtils;

/**
 * Where every driver ant of the living curtain hangs and in which pose ({@code docs/plans/driver-ants-game/curtain-game.md}):
 * {@code assets/antcolonies/driver_ants/curtain.json}, made by the curtain's look session, read from the mod's own jar by the
 * server (its real ants) and the player's game (its drawing) alike. A missing or broken file gives {@link #EMPTY}, with
 * {@link #problem} in plain words: a curtain without ants, never a crash.
 *
 * <p>Blocks, y up, origin the middle of the room's floor, the player's side +z. An ant's place is her model's own 0 0 0
 * (between her feet); her head looks to -z before {@code turn}.
 */
public final class CurtainPlan {
    public static final String FILE = "/assets/" + SavannaMod.MODID + "/driver_ants/curtain.json";
    /** The room the curtain hangs in (blocks): half its width and depth, and its roof over the floor. */
    public static final float HALF_WIDTH = 2.0F, HALF_DEPTH = 1.5F, ROOF = 2.0F;
    private static final Logger LOG = LogUtils.getLogger();

    /** The three builds and the grubs held among them, with the blocks one model pixel is drawn at and the walk's stride and seconds (its clip's notes). */
    public enum Size {
        SMALL("driver_ant_small", InsectSizes.DRIVER_ANT_SMALL.length() / 15.01F, 5.6F, 0.65F, 2.4F),
        MEDIUM("driver_ant_medium", InsectSizes.DRIVER_ANT_MEDIUM.length() / 18.74F, 7.3F, 0.90F, 3.0F),
        SOLDIER("driver_ant_soldier", InsectSizes.DRIVER_ANT_SOLDIER.length() / 21.69F, 6.2F, 0.75F, 3.0F),
        /** A grub does not walk: a medium one carries her. */
        GRUB("driver_ant_grub", 0.012568F, 7.3F, 0.90F, 1.6F);

        /** One round of the legs over the others' backs (the climb pose's own, model pixels). */
        private static final float CLIMB = 5.16F;
        public final String model;
        /** Blocks a model pixel. */
        public final float scale;
        /** Blocks a round of the legs. */
        public final float stride;
        /** Blocks a round of the legs while she climbs over the others. */
        public final float climb;
        /** Blocks a second ({@code entity/DriverAnts}). */
        public final float pace;
        /** The middle of her body over her feet (blocks). */
        public final float middle;

        Size(String model, float scale, float stride, float pace, float middle) {
            this.model = model;
            this.scale = scale;
            this.stride = stride * scale;
            climb = CLIMB * scale;
            this.pace = pace;
            this.middle = middle * scale;
        }
    }

    public enum Layer { CORE, SKIN, FRINGE }

    /** A pose's frames: each bone's turn (degrees) and shift (pixels) as in a clip, looped over {@code seconds} or ending on the last. */
    public record Pose(String name, float seconds, boolean loop, List<Map<String, float[]>> frames) {
    }

    /** One ant's place. {@code out}: straight away from the mass (level). {@code up}: the ant she hangs from, -1 the roof.
     * {@code open}: how much light gets in to her (0 to 1) with each of {@link #counts} ants hanging.
     * {@code alone}: her pose while no more than {@code aloneTo} ants hang, the last of her chain; or null. */
    public record Slot(int index, Size size, String pose, Vector3f at, Quaternionf turn, int[] holds, Layer layer, float phase,
            Vector3f out, int up, int depth, float[] open, String alone, int aloneTo) {
        /** Her own back's way. */
        public Vector3f back() {
            return turn.transform(new Vector3f(0, 1, 0));
        }
    }

    /** A piece of a root the ants hold, from the roof down, and how thick it is (blocks). */
    public record Root(Vector3f from, Vector3f to, float thick) {
    }

    /** One who climbs about over the others all the time: her closed way (eight numbers a point: place, turn and the rounds of
     * her legs up to there), and rounds of her legs on all of it. */
    public record Climber(Size size, String pose, float seconds, float steps, float[][] path) {
        /** Where she is at {@code round} (whole numbers are full rounds). */
        public void at(double round, Vector3f place, Quaternionf turn) {
            float u = (float) (round - Math.floor(round)) * path.length;
            int i = Math.min((int) u, path.length - 1);
            float[] a = path[i], b = path[(i + 1) % path.length];
            float t = u - i;
            place.set(a[0] + (b[0] - a[0]) * t, a[1] + (b[1] - a[1]) * t, a[2] + (b[2] - a[2]) * t);
            turn.set(a[3], a[4], a[5], a[6]).slerp(new Quaternionf(b[3], b[4], b[5], b[6]), t);
        }

        /** The rounds of her legs in this round of her way: she slows down and stops now and then, and so do they. */
        public float step(double round) {
            float u = (float) (round - Math.floor(round)) * path.length;
            int i = Math.min((int) u, path.length - 1);
            float a = path[i][7], b = i + 1 < path.length ? path[i + 1][7] : steps;
            return a + (b - a) * (u - i);
        }
    }

    /** The numbers of the mass's movement ({@code docs/plans/driver-ants-game/curtain.md}, "How it moves"; blocks and seconds). */
    public record Motion(float swayX, float swayZ, float secondsX, float secondsZ, float breath, float breathSeconds, float shiverSpeed, float shiverSeconds,
            float shiverReach, float shiverFar, float shiverTurn, float shiverHertz, float slow, float up, float in, Stare stare,
            float standsLow, float standsHigh) {
        static final Motion USUAL = new Motion(0.055F, 0.034F, 11.0F, 7.3F, 0.06F, 7.0F, 1.6F, 0.7F, 3.0F, 0.007F, 0.1F, 11.0F, 3.2F, 0.1F, 0.1F,
                new Stare(1.5F, 0.2F, 0.22F, 2.8F, 0.9F), 0.25F, 0.55F);

        /** 1 where all hang free, 0 on the queen's back and on the floor: who stands on something does not sway. */
        public float free(float y) {
            float k = Math.clamp((y - standsLow) / (standsHigh - standsLow), 0.0F, 1.0F);
            return k * k * (3.0F - 2.0F * k);
        }
    }

    /** Soldiers within {@code reach} of where a shiver began look up with open jaws ({@link #STARE} poses): from {@code after} seconds after it came to them. */
    public record Stare(float reach, float after, float in, float seconds, float out) {
    }

    /** The end of the name of a pose's staring twin. */
    public static final String STARE = "_stare";

    public static final CurtainPlan EMPTY = new CurtainPlan(List.of(), Map.of(), List.of(), new TreeMap<>(), Motion.USUAL, new int[] {1000}, null);
    private static volatile CurtainPlan current;

    public final List<Slot> slots;
    public final Map<Size, Map<String, Pose>> poses;
    public final List<Root> roots;
    /** Those who climb about, by the number of ants hanging. */
    public final TreeMap<Integer, List<Climber>> climbers;
    public final Motion motion;
    /** The numbers of ants {@link Slot#open} is given for, rising. */
    public final int[] counts;
    /** What is wrong with the file, or null. */
    public final String problem;

    private CurtainPlan(List<Slot> slots, Map<Size, Map<String, Pose>> poses, List<Root> roots, TreeMap<Integer, List<Climber>> climbers, Motion motion,
            int[] counts, String problem) {
        this.slots = slots;
        this.poses = poses;
        this.roots = roots;
        this.climbers = climbers;
        this.motion = motion;
        this.counts = counts;
        this.problem = problem;
    }

    /** The mod's own plan, read once. */
    public static CurtainPlan current() {
        CurtainPlan plan = current;
        if (plan == null) {
            synchronized (CurtainPlan.class) {
                plan = current;
                if (plan == null) {
                    current = plan = load();
                }
            }
        }
        return plan;
    }

    private static CurtainPlan load() {
        try (InputStream in = CurtainPlan.class.getResourceAsStream(FILE)) {
            if (in == null) {
                return broken("the file " + FILE + " is not in the mod");
            }
            return read(new InputStreamReader(in, StandardCharsets.UTF_8));
        } catch (IOException | RuntimeException e) {
            LOG.error("Living curtain: cannot read {}", FILE, e);
            return broken(String.valueOf(e.getMessage()));
        }
    }

    private static CurtainPlan broken(String why) {
        LOG.error("Living curtain: no ants to hang: {}", why);
        return new CurtainPlan(List.of(), Map.of(), List.of(), new TreeMap<>(), Motion.USUAL, new int[] {1000}, why);
    }

    /** Reads a plan; throws a RuntimeException with the reason on anything the drawing could trip over. */
    static CurtainPlan read(Reader in) {
        JsonObject json = JsonParser.parseReader(in).getAsJsonObject();
        Map<Size, Map<String, Pose>> poses = new EnumMap<>(Size.class);
        for (Map.Entry<String, JsonElement> of : json.getAsJsonObject("poses").entrySet()) {
            Map<String, Pose> own = new LinkedHashMap<>();
            for (Map.Entry<String, JsonElement> e : of.getValue().getAsJsonObject().entrySet()) {
                own.put(e.getKey(), pose(e.getKey(), e.getValue().getAsJsonObject()));
            }
            poses.put(size(of.getKey()), own);
        }
        int[] counts = {1000};
        if (json.has("counts")) {
            JsonArray c = json.getAsJsonArray("counts");
            counts = new int[c.size()];
            for (int i = 0; i < counts.length; i++) {
                counts[i] = c.get(i).getAsInt();
                need(counts[i] > (i == 0 ? 0 : counts[i - 1]), "counts must rise");
            }
            need(counts.length > 0, "counts is empty");
        }
        JsonArray list = json.getAsJsonArray("slots");
        int n = list.size();
        List<JsonObject> raw = new ArrayList<>(n);
        Vector3f[] at = new Vector3f[n];
        int[][] holds = new int[n][];
        for (int i = 0; i < n; i++) {
            JsonObject slot = list.get(i).getAsJsonObject();
            raw.add(slot);
            at[i] = vector(slot, "at", i);
            JsonArray h = slot.has("holds") ? slot.getAsJsonArray("holds") : new JsonArray();
            holds[i] = new int[h.size()];
            for (int k = 0; k < holds[i].length; k++) {
                holds[i][k] = h.get(k).getAsInt();
                need(holds[i][k] >= 0 && holds[i][k] < n && holds[i][k] != i, "slot " + i + " holds " + holds[i][k]);
            }
        }
        int[] depth = new int[n], up = ways(at, holds, depth);
        List<Slot> slots = new ArrayList<>(n);
        for (int i = 0; i < n; i++) {
            JsonObject slot = raw.get(i);
            Size size = size(slot.get("size").getAsString());
            String pose = slot.get("pose").getAsString();
            need(poses.containsKey(size) && poses.get(size).containsKey(pose), "slot " + i + ": no pose " + pose + " for " + size);
            JsonArray t = slot.getAsJsonArray("turn");
            need(t.size() == 4, "slot " + i + ": turn needs 4 numbers");
            Quaternionf turn = new Quaternionf(t.get(0).getAsFloat(), t.get(1).getAsFloat(), t.get(2).getAsFloat(), t.get(3).getAsFloat());
            float length = turn.lengthSquared();
            need(length > 0.5F && length < 2.0F, "slot " + i + ": turn is no rotation");
            turn.normalize();
            Layer layer = slot.has("layer") ? Layer.valueOf(slot.get("layer").getAsString().toUpperCase(Locale.ROOT)) : Layer.SKIN;
            float phase = slot.has("phase") ? slot.get("phase").getAsFloat() : 0.0F;
            need(Float.isFinite(phase), "slot " + i + ": phase");
            String alone = null;
            int aloneTo = 0;
            if (slot.has("alone")) {
                alone = slot.getAsJsonArray("alone").get(0).getAsString();
                aloneTo = slot.getAsJsonArray("alone").get(1).getAsInt();
                need(poses.get(size).containsKey(alone), "slot " + i + ": no pose " + alone + " for " + size);
            }
            slots.add(new Slot(i, size, pose, at[i], turn, holds[i], layer, phase, new Vector3f(), up[i], depth[i], open(slot, counts.length), alone, aloneTo));
        }
        outward(slots);
        List<Root> roots = new ArrayList<>();
        if (json.has("roots")) {
            JsonArray r = json.getAsJsonArray("roots");
            for (int i = 0; i < r.size(); i++) {
                JsonObject root = r.get(i).getAsJsonObject();
                float thick = root.has("thick") ? root.get("thick").getAsFloat() : 0.03F;
                need(thick > 0 && thick < 1, "root " + i + ": thick");
                roots.add(new Root(vector(root, "from", i), vector(root, "to", i), thick));
            }
        }
        return new CurtainPlan(List.copyOf(slots), poses, List.copyOf(roots), climbers(json, poses), motion(json), counts, null);
    }

    /** The light that gets in to her for each count; where the file has none yet (null), the next count's. */
    private static float[] open(JsonObject slot, int counts) {
        float[] out = new float[counts];
        JsonArray a = slot.has("open") ? slot.getAsJsonArray("open") : new JsonArray();
        float last = 0.6F;
        for (int i = counts - 1; i >= 0; i--) {
            if (i < a.size() && !a.get(i).isJsonNull()) {
                last = Math.clamp(a.get(i).getAsFloat(), 0.0F, 1.0F);
            }
            out[i] = last;
        }
        return out;
    }

    private static TreeMap<Integer, List<Climber>> climbers(JsonObject json, Map<Size, Map<String, Pose>> poses) {
        TreeMap<Integer, List<Climber>> out = new TreeMap<>();
        if (!json.has("walks")) {
            return out;
        }
        for (Map.Entry<String, JsonElement> e : json.getAsJsonObject("walks").entrySet()) {
            List<Climber> own = new ArrayList<>();
            for (JsonElement w : e.getValue().getAsJsonArray()) {
                JsonObject walk = w.getAsJsonObject();
                Size size = size(walk.get("size").getAsString());
                String pose = walk.get("pose").getAsString(), who = "a climber of " + e.getKey();
                need(poses.containsKey(size) && poses.get(size).containsKey(pose), who + ": no pose " + pose);
                JsonArray p = walk.getAsJsonArray("path");
                float[][] path = new float[p.size()][8];
                float steps = walk.get("steps").getAsFloat();
                for (int i = 0; i < path.length; i++) {
                    JsonArray point = p.get(i).getAsJsonArray();
                    for (int k = 0; k < 7; k++) {
                        path[i][k] = point.get(k).getAsFloat();
                        need(Math.abs(path[i][k]) < 64.0F, who + ": her way");
                    }
                    path[i][7] = point.size() > 7 ? point.get(7).getAsFloat() : steps * i / path.length;
                }
                float seconds = walk.get("seconds").getAsFloat();
                need(path.length > 1 && seconds > 0.1F, who + ": her way");
                own.add(new Climber(size, pose, seconds, steps, path));
            }
            out.put(Integer.parseInt(e.getKey()), List.copyOf(own));
        }
        return out;
    }

    /** A number the file has not is the usual one. */
    private static Motion motion(JsonObject json) {
        JsonObject m = json.has("motion") ? json.getAsJsonObject("motion") : new JsonObject();
        Motion u = Motion.USUAL;
        Motion out = new Motion(number(m, "sway", "far", 0, u.swayX), number(m, "sway", "far", 1, u.swayZ), number(m, "sway", "seconds", 0, u.secondsX),
                number(m, "sway", "seconds", 1, u.secondsZ), number(m, "breathe", "out", 0, u.breath), number(m, "breathe", "seconds", 0, u.breathSeconds),
                number(m, "shiver", "speed", 0, u.shiverSpeed), number(m, "shiver", "seconds", 0, u.shiverSeconds), number(m, "shiver", "reach", 0, u.shiverReach),
                number(m, "shiver", "far", 0, u.shiverFar), number(m, "shiver", "turn", 0, u.shiverTurn), number(m, "shiver", "hertz", 0, u.shiverHertz),
                number(m, "shiver", "slow", 0, u.slow), number(m, "shiver", "up", 0, u.up), number(m, "shiver", "in_", 0, u.in), stare(m), stands(m, 0, u.standsLow), stands(m, 1, u.standsHigh));
        need(out.standsHigh - out.standsLow > 0.01F, "motion: stands");
        need(out.secondsX > 0.1F && out.secondsZ > 0.1F && out.breathSeconds > 0.1F && out.shiverSpeed > 0.01F && out.shiverSeconds > 0.01F
                && out.shiverReach > 0.01F && out.slow > 0.01F, "motion: " + out);
        return out;
    }

    private static float stands(JsonObject motion, int i, float usual) {
        return motion.has("stands") ? motion.getAsJsonArray("stands").get(i).getAsFloat() : usual;
    }

    private static Stare stare(JsonObject motion) {
        JsonObject shiver = motion.has("shiver") ? motion.getAsJsonObject("shiver") : motion;
        Stare u = Motion.USUAL.stare;
        Stare out = new Stare(number(shiver, "stare", "reach", 0, u.reach), number(shiver, "stare", "after", 0, u.after), number(shiver, "stare", "in", 0, u.in),
                number(shiver, "stare", "seconds", 0, u.seconds), number(shiver, "stare", "out", 0, u.out));
        need(out.in > 0.01F && out.seconds > 0.01F && out.out > 0.01F, "stare: " + out);
        return out;
    }

    private static float number(JsonObject motion, String part, String key, int i, float usual) {
        JsonElement e = motion.has(part) ? motion.getAsJsonObject(part).get(key) : null;
        float v = e == null ? usual : e.isJsonArray() ? e.getAsJsonArray().get(i).getAsFloat() : e.getAsFloat();
        need(Float.isFinite(v), "motion: " + part + " " + key);
        return v;
    }

    private static void need(boolean right, String what) {
        if (!right) {
            throw new IllegalArgumentException(what);
        }
    }

    private static Size size(String name) {
        return Size.valueOf(name.toUpperCase(Locale.ROOT).replace("DRIVER_ANT_", ""));
    }

    private static Vector3f vector(JsonObject of, String key, int i) {
        JsonArray a = of.getAsJsonArray(key);
        need(a != null && a.size() == 3, key + " of " + i + " needs 3 numbers");
        Vector3f v = new Vector3f(a.get(0).getAsFloat(), a.get(1).getAsFloat(), a.get(2).getAsFloat());
        need(v.isFinite() && v.length() < 64.0F, key + " of " + i + " is " + v);
        return v;
    }

    private static Pose pose(String name, JsonObject json) {
        List<Map<String, float[]>> frames = new ArrayList<>();
        for (JsonElement f : json.getAsJsonArray("frames")) {
            Map<String, float[]> frame = new HashMap<>();
            for (Map.Entry<String, JsonElement> bone : f.getAsJsonObject().entrySet()) {
                JsonArray a = bone.getValue().getAsJsonArray();
                need(a.size() == 3 || a.size() == 6, "pose " + name + ", bone " + bone.getKey() + ": 3 or 6 numbers");
                float[] v = new float[6];
                for (int i = 0; i < a.size(); i++) {
                    v[i] = a.get(i).getAsFloat();
                    need(Float.isFinite(v[i]), "pose " + name + ", bone " + bone.getKey());
                }
                frame.put(bone.getKey(), v);
            }
            frames.add(frame);
        }
        need(!frames.isEmpty(), "pose " + name + " has no frame");
        float seconds = json.has("seconds") ? json.get("seconds").getAsFloat() : 1.0F;
        return new Pose(name, Float.isFinite(seconds) && seconds > 0.05F ? seconds : 1.0F, !json.has("loop") || json.get("loop").getAsBoolean(), List.copyOf(frames));
    }

    /** The shortest way of holds from each ant to the roof: whom she goes to next (-1: the roof itself) and how many are over her. */
    private static int[] ways(Vector3f[] at, int[][] holds, int[] depth) {
        int n = at.length;
        int[] up = new int[n];
        List<List<Integer>> heldBy = new ArrayList<>(n);
        for (int i = 0; i < n; i++) {
            heldBy.add(new ArrayList<>());
        }
        ArrayDeque<Integer> next = new ArrayDeque<>();
        boolean[] known = new boolean[n];
        for (int i = 0; i < n; i++) {
            for (int h : holds[i]) {
                heldBy.get(h).add(i);
            }
            int over = holds[i].length == 0 && at[i].y < 0.5F ? over(at, i) : -1;
            if (over >= 0) {
                heldBy.get(over).add(i);        // she stands on the queen's back: up from there along the nearest chain
            } else if (holds[i].length == 0) {
                known[i] = true;
                up[i] = -1;
                next.add(i);
            }
        }
        while (!next.isEmpty()) {
            int i = next.poll();
            for (int below : heldBy.get(i)) {
                if (!known[below]) {
                    known[below] = true;
                    up[below] = i;
                    depth[below] = depth[i] + 1;
                    next.add(below);
                }
            }
        }
        for (int i = 0; i < n; i++) {
            if (!known[i]) {                    // holds that go round in a ring: straight up to the roof
                up[i] = -1;
            }
        }
        return up;
    }

    /** The nearest of the earlier ones who is higher than {@code i}, or -1. */
    private static int over(Vector3f[] at, int i) {
        int best = -1;
        for (int k = 0; k < i; k++) {
            if (at[k].y > at[i].y + 0.03F && (best < 0 || at[k].distanceSquared(at[i]) < at[best].distanceSquared(at[i]))) {
                best = k;
            }
        }
        return best;
    }

    /** Away from the mass, level: from the middle of the ants about as high as she is. */
    private static void outward(List<Slot> slots) {
        int bands = 24;
        float[] x = new float[bands], z = new float[bands], w = new float[bands];
        for (Slot s : slots) {
            int b = band(s.at.y, bands);
            for (int k = Math.max(0, b - 1); k <= Math.min(bands - 1, b + 1); k++) {
                x[k] += s.at.x;
                z[k] += s.at.z;
                w[k]++;
            }
        }
        for (Slot s : slots) {
            int b = band(s.at.y, bands);
            s.out.set(s.at.x - x[b] / w[b], 0, s.at.z - z[b] / w[b]);
            if (s.out.lengthSquared() < 1.0E-6F) {
                s.out.set(0, 0, 1);
            }
            s.out.normalize();
        }
    }

    private static int band(float y, int bands) {
        return Math.max(0, Math.min(bands - 1, (int) (y / ROOF * bands)));
    }

    /**
     * Which of the first {@code drawn} places are real ants' when {@code real} of them shall be: spread evenly over the
     * outer ones, where a player can see and reach them, the inner ones only when those are used up.
     */
    public BitSet real(int drawn, int real) {
        BitSet out = new BitSet();
        int n = Math.min(drawn, slots.size());
        List<Integer> outer = new ArrayList<>(), inner = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            if (slots.get(i).size == Size.GRUB) {
                continue;                       // young ones are only drawn
            }
            (slots.get(i).layer == Layer.CORE ? inner : outer).add(i);
        }
        int first = Math.min(real, outer.size());
        for (int i = 0; i < first; i++) {
            out.set(outer.get((int) ((long) i * outer.size() / first)));
        }
        int second = Math.min(real - first, inner.size());
        for (int i = 0; i < second; i++) {
            out.set(inner.get((int) ((long) i * inner.size() / second)));
        }
        return out;
    }
}
