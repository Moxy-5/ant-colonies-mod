package com.antcolonies.savanna.climb;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

/**
 * A climber's ready-made moves and what the climb's rule needs of his body, from {@code assets/<mod>/climbs/<animal>.json}
 * (written by {@code python tools/badger_climb_game.py moves}, never by hand): his bones, the points of his boxes the checks
 * judge, his legs, each clip tick by tick against its own shape (a face, an edge, a limb), the key pose of the haul over an
 * edge. Read from the mod's own files, so a server has it too.
 */
public final class Moves {
    /** The ready-made clips' names in the file. */
    static final String REAR = "stand_to_rear", START = "trunk_start", UP = "trunk_up", HAUL = "haul", LIMB = "limb_up",
            TURN = "trunk_turn", DOWN = "trunk_down", HOP = "hop_off";
    static final byte BODY = 0, PAD = 1, CLAW = 2;

    /** A box of a bone (px, at rest), turned about its own pivot or not (its turn undone, or null). */
    record Box(double[] from, double[] size, double[] pivot, double[] turnBack) {
    }

    /** A leg: its three bones, the bone it hangs from, its two lengths and their ways at rest, and which half it is in. */
    record Leg(String name, int upper, int lower, int paw, int parent, double l0, double l1, double[] way0, double[] way1,
            double side, int half) {
    }

    /** A joint his body bends at, with the legs that go with it. */
    record Half(int joint, int[] legs) {
    }

    /** One tick of a clip: his body and each paw's hold against the clip's shape (blocks), his bones (degrees). */
    record Tick(Stance body, double[] turns, double[] shifts, boolean[] holds, boolean[] loose, double[][] wrist,
            double[][] paw, double[][] out, double[][] pole, boolean air) {
    }

    /** A clip: its shape on the plain tree it was made on; how its shape moves on in a loop; where the way down starts. */
    record Clip(Stance shape, Stance advance, Stance downFrom, Tick[] ticks) {
    }

    /** A paw of the haul's key pose. */
    record Grip(double[] at, double[] onto, double[] toe, double hook, double splay, double reach, double[] pole) {
    }

    /** The haul's key pose: his bones, and his body against the edge (out of the face, up, along it). */
    record Over(double[] turns, double[] at, double[] head, double[] back, Grip[] paws) {
    }

    final int bones;
    final String[] names;
    final int[] parent;
    final double[][] pivot;
    /** Each bone's points (x, y, z by threes, px at rest), what each is (body, pad, claw). */
    final double[][] points;
    final byte[][] kinds;
    /** A bone by a soft joint: each point's joint (its child bone), the child's share, the parent (or the one bone, 1, -1). */
    final int[][] child, under;
    final double[][] share;
    /** The boxes of the bones his own paws must stay out of, and round each bone's all (from, to). */
    /** The bones the clips turn. */
    final int[] posed;
    final int[] torso;
    final Box[][] boxes;
    final double[][] round;
    final Leg[] legs = new Leg[4];
    final int middle;
    final Half[] halves = new Half[2];
    /** The bones kept out of the wood, and which half each bends with (-1: his middle). */
    final int[] keep, keepHalf;
    final int[] tail;
    final double[] tailShare;
    final double halfWide, belly, back, clingHeight, standHeight;
    final Over over;
    final double height, angle, wide, thick, upStart, limbStart, haulStart;
    final Map<String, Clip> clips = new HashMap<>();

    private static final Map<String, Moves> READ = new ConcurrentHashMap<>();

    /** The moves of an animal, read once (a class of its own mod, whose files are read). */
    public static Moves of(Class<?> owner, String modId, String animal) {
        return READ.computeIfAbsent(modId + ":" + animal, k -> {
            String path = "/assets/" + modId + "/climbs/" + animal + ".json";
            try (InputStream in = owner.getResourceAsStream(path)) {
                if (in == null) {
                    throw new IllegalStateException("no climbing moves at " + path);
                }
                return new Moves(JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject());
            } catch (IOException e) {
                throw new IllegalStateException("cannot read " + path, e);
            }
        });
    }

    private Moves(JsonObject j) {
        JsonArray bs = j.getAsJsonArray("bones");
        bones = bs.size();
        names = new String[bones];
        parent = new int[bones];
        pivot = new double[bones][];
        points = new double[bones][];
        kinds = new byte[bones][];
        child = new int[bones][];
        under = new int[bones][];
        share = new double[bones][];
        boxes = new Box[bones][];
        round = new double[bones][];
        for (int b = 0; b < bones; b++) {
            JsonObject o = bs.get(b).getAsJsonObject();
            names[b] = o.get("name").getAsString();
            parent[b] = o.get("parent").getAsInt();
            if (parent[b] >= b) {
                throw new IllegalStateException("a bone before its parent: " + names[b]);
            }
            pivot[b] = numbers(o.get("pivot"));
            points[b] = o.has("points") ? numbers(o.get("points")) : new double[0];
            kinds[b] = new byte[points[b].length / 3];
            for (int k = 0; k < kinds[b].length; k++) {
                kinds[b][k] = (byte) (o.get("kinds").getAsString().charAt(k) - '0');
            }
            if (o.has("shares")) {
                JsonArray s = o.getAsJsonArray("shares");
                child[b] = new int[s.size()];
                under[b] = new int[s.size()];
                share[b] = new double[s.size()];
                for (int k = 0; k < s.size(); k++) {
                    double[] w = numbers(s.get(k));
                    child[b][k] = (int) w[0];
                    share[b][k] = w[1];
                    under[b][k] = (int) w[2];
                }
            }
            if (o.has("boxes")) {
                JsonArray s = o.getAsJsonArray("boxes");
                boxes[b] = new Box[s.size()];
                for (int k = 0; k < s.size(); k++) {
                    JsonObject c = s.get(k).getAsJsonObject();
                    double[] t = c.has("turn") ? numbers(c.get("turn")) : null;
                    boxes[b][k] = new Box(numbers(c.get("from")), numbers(c.get("size")), t == null ? null : numbers(c.get("pivot")),
                            t == null ? null : Space.mulBack(Space.euler(t[0], t[1], t[2]), Space.still()));
                }
                round[b] = round(boxes[b]);
            }
        }
        torso = bones(j.get("torso"));
        middle = bone(j.get("middle").getAsString());
        JsonArray hs = j.getAsJsonArray("halves");
        int[] halfOf = new int[4];
        keep = bones(j.get("keep"));
        keepHalf = new int[keep.length];
        Arrays.fill(keepHalf, -1);
        for (int h = 0; h < 2; h++) {
            JsonObject o = hs.get(h).getAsJsonObject();
            double[] l = numbers(o.get("legs"));
            halves[h] = new Half(bone(o.get("joint").getAsString()), new int[] {(int) l[0], (int) l[1]});
            halfOf[(int) l[0]] = halfOf[(int) l[1]] = h;
            for (int b : bones(o.get("keep"))) {
                for (int k = 0; k < keep.length; k++) {
                    if (keep[k] == b) {
                        keepHalf[k] = h;
                    }
                }
            }
        }
        JsonArray ls = j.getAsJsonArray("legs");
        for (int t = 0; t < 4; t++) {
            JsonObject o = ls.get(t).getAsJsonObject();
            int[] b = bones(o.get("bones"));
            legs[t] = new Leg(o.get("name").getAsString(), b[0], b[1], b[2], parent[b[0]], o.get("upper").getAsDouble(),
                    o.get("lower").getAsDouble(), numbers(o.get("upper_way")), numbers(o.get("lower_way")),
                    o.get("side").getAsDouble(), halfOf[t]);
        }
        JsonArray ts = j.getAsJsonArray("tail");
        tail = new int[ts.size()];
        tailShare = new double[ts.size()];
        for (int k = 0; k < tail.length; k++) {
            tail[k] = bone(ts.get(k).getAsJsonArray().get(0).getAsString());
            tailShare[k] = ts.get(k).getAsJsonArray().get(1).getAsDouble();
        }
        JsonObject body = j.getAsJsonObject("body");
        halfWide = body.get("half").getAsDouble();
        belly = body.get("belly").getAsDouble();
        back = body.get("back").getAsDouble();
        clingHeight = body.get("cling").getAsDouble();
        standHeight = body.get("stand").getAsDouble();
        posed = bones(j.get("posed"));
        int[] shifted = bones(j.get("shifted"));
        JsonObject ov = j.getAsJsonObject("over");
        Grip[] grips = new Grip[4];
        for (int t = 0; t < 4; t++) {
            JsonObject g = ov.getAsJsonArray("paws").get(t).getAsJsonObject();
            grips[t] = new Grip(numbers(g.get("at")), numbers(g.get("onto")), numbers(g.get("toe")), g.get("hook").getAsDouble(),
                    g.get("splay").getAsDouble(), g.get("reach").getAsDouble(), numbers(g.get("pole")));
        }
        over = new Over(spread(numbers(ov.get("bones")), posed), numbers(ov.get("at")), numbers(ov.get("head")),
                numbers(ov.get("back")), grips);
        JsonObject s = j.getAsJsonObject("standard");
        height = s.get("height").getAsDouble();
        angle = s.get("angle").getAsDouble();
        wide = s.get("width").getAsDouble();
        thick = s.get("thick").getAsDouble();
        upStart = s.get("up_start").getAsDouble();
        limbStart = s.get("limb_start").getAsDouble();
        haulStart = s.get("haul_start").getAsDouble();
        for (Map.Entry<String, JsonElement> e : j.getAsJsonObject("clips").entrySet()) {
            JsonObject c = e.getValue().getAsJsonObject();
            JsonArray list = c.getAsJsonArray("ticks");
            Tick[] ticks = new Tick[list.size()];
            for (int i = 0; i < ticks.length; i++) {
                ticks[i] = tick(list.get(i).getAsJsonObject(), posed, shifted);
            }
            clips.put(e.getKey(), new Clip(stance(c.get("shape")), stance(c.get("advance")), stance(c.get("down_from")), ticks));
        }
        for (String n : List.of(REAR, START, UP, HAUL, LIMB, TURN, DOWN, HOP)) {
            if (!clips.containsKey(n)) {
                throw new IllegalStateException("no climbing clip " + n);
            }
        }
    }

    private Tick tick(JsonObject o, int[] posed, int[] shifted) {
        double[] h = numbers(o.get("holds")), l = o.has("loose") ? numbers(o.get("loose")) : new double[4];
        double[] p = numbers(o.get("paws")), q = numbers(o.get("poles"));
        boolean[] holds = new boolean[4], loose = new boolean[4];
        double[][] wrist = new double[4][], paw = new double[4][], out = new double[4][], pole = new double[4][];
        for (int t = 0; t < 4; t++) {
            holds[t] = h[t] != 0;
            loose[t] = l[t] != 0;
            wrist[t] = part(p, t * 15, 3);
            paw[t] = part(p, t * 15 + 3, 9);
            out[t] = part(p, t * 15 + 12, 3);
            pole[t] = part(q, t * 3, 3);
        }
        return new Tick(stance(o.get("body")), spread(numbers(o.get("bones")), posed), spread(numbers(o.get("shifts")), shifted),
                holds, loose, wrist, paw, out, pole, o.has("air"));
    }

    private static double[] part(double[] v, int from, int n) {
        return Arrays.copyOfRange(v, from, from + n);
    }

    /** Three numbers a listed bone, spread to three a bone. */
    private double[] spread(double[] v, int[] which) {
        double[] out = new double[bones * 3];
        for (int k = 0; k < which.length; k++) {
            System.arraycopy(v, k * 3, out, which[k] * 3, 3);
        }
        return out;
    }

    private static Stance stance(JsonElement e) {
        if (e == null) {
            return null;
        }
        double[] v = numbers(e);
        return new Stance(part(v, 0, 3), part(v, 3, 9));
    }

    static double[] numbers(JsonElement e) {
        JsonArray a = e.getAsJsonArray();
        double[] out = new double[a.size()];
        for (int i = 0; i < out.length; i++) {
            out[i] = a.get(i).getAsDouble();
        }
        return out;
    }

    private int bone(String name) {
        for (int b = 0; b < bones; b++) {
            if (names[b].equals(name)) {
                return b;
            }
        }
        throw new IllegalStateException("no bone " + name);
    }

    private int[] bones(JsonElement e) {
        JsonArray a = e.getAsJsonArray();
        int[] out = new int[a.size()];
        for (int i = 0; i < out.length; i++) {
            out[i] = bone(a.get(i).getAsString());
        }
        return out;
    }

    /** A box round a bone's boxes (a turned one anywhere within its corners' reach of its pivot). */
    private static double[] round(Box[] of) {
        double[] out = {1e9, 1e9, 1e9, -1e9, -1e9, -1e9};
        for (Box b : of) {
            double r = 0;
            if (b.turnBack != null) {
                for (int c = 0; c < 8; c++) {
                    r = Math.max(r, Space.len(Space.sub(Space.v(b.from[0] + b.size[0] * (c & 1), b.from[1] + b.size[1] * (c >> 1 & 1),
                            b.from[2] + b.size[2] * (c >> 2)), b.pivot)));
                }
            }
            for (int i = 0; i < 3; i++) {
                out[i] = Math.min(out[i], b.turnBack == null ? b.from[i] : b.pivot[i] - r);
                out[i + 3] = Math.max(out[i + 3], b.turnBack == null ? b.from[i] + b.size[i] : b.pivot[i] + r);
            }
        }
        return out;
    }
}
