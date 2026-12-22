package com.antcolonies.savanna.tree.acacia;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.zip.GZIPInputStream;

import org.junit.jupiter.api.Test;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

/**
 * The game's new acacias are Neon's page's (docs/plans/acacia-remake.md, step 3): the 12 reference trees on every game
 * day (3 to 130) and every way of dying (snag, shedding at five points, fallen; died at five ages), every trunk block,
 * limb cube, leaf cell, root step, hanging wisp, dropped cube and the nest anchor the same as the page makes them
 * ({@code node tools/acacia_reference/v2/dump.js} writes the page's fingerprints into
 * {@code acacia_v2_reference.json.gz}). On a difference it writes the first differing shape in full to
 * {@code build/acacia_port_diff.txt}, to compare with {@code dump.js --show <tree> <case>}. It also times the shapes
 * ({@code build/acacia_port_speed.txt}).
 */
class AcaciaPortTest {
    private static final String[] PARTS = { "trunk", "limbs", "leaves", "roots", "hanging", "dropped" };

    @Test
    void acaciasMatchThePageCubeForCube() throws Exception {
        JsonObject doc;
        try (InputStream in = AcaciaPortTest.class.getResourceAsStream("/acacia_v2_reference.json.gz")) {
            assertNotNull(in, "acacia_v2_reference.json.gz missing: run node tools/acacia_reference/v2/dump.js");
            doc = JsonParser.parseReader(new InputStreamReader(new GZIPInputStream(in), StandardCharsets.UTF_8))
                    .getAsJsonObject();
        }
        JsonObject trees = doc.getAsJsonObject("trees");
        List<String> problems = new ArrayList<>();
        String firstDiff = null;
        int shapes = 0;
        long[] grownNanos = new long[0];
        List<Long> slowAges = new ArrayList<>();
        for (String name : trees.keySet()) {
            String[] p = name.split("_");
            boolean umbrella = p[0].equals("umbrella");
            char form = p[1].charAt(0);
            int seed = Integer.parseInt(p[2].substring(1));
            JsonArray cases = trees.getAsJsonArray(name);
            for (int i = 0; i < cases.size(); i++) {
                JsonObject c = cases.get(i).getAsJsonObject();
                AcaciaTree t = shapeOf(umbrella, form, seed, c);
                Map<String, List<int[]>> rows = rows(t);
                JsonObject n = c.getAsJsonObject("n"), h = c.getAsJsonObject("h");
                List<String> bad = new ArrayList<>();
                for (String part : PARTS) {
                    List<int[]> list = rows.get(part);
                    if (list.size() != n.get(part).getAsInt() || fnv(list) != h.get(part).getAsLong()) {
                        bad.add(part + " (game " + list.size() + ", page " + n.get(part).getAsInt() + ")");
                    }
                }
                JsonElement nest = c.get("nest");
                int[] wantNest = nest == null || nest.isJsonNull() ? null
                        : new int[] { nest.getAsJsonArray().get(0).getAsInt(), nest.getAsJsonArray().get(1).getAsInt(),
                                nest.getAsJsonArray().get(2).getAsInt() };
                int[] gotNest = t.nestAnchor == null ? null
                        : new int[] { (int) Math.round(t.nestAnchor[0] * 2), (int) Math.round(t.nestAnchor[1] * 2),
                                (int) Math.round(t.nestAnchor[2] * 2) };
                if (!Arrays.equals(wantNest, gotNest)) {
                    bad.add("nest (game " + Arrays.toString(gotNest) + ", page " + Arrays.toString(wantNest) + ")");
                }
                if (!bad.isEmpty()) {
                    problems.add(name + " case " + i + " " + describe(c) + ": " + String.join(", ", bad));
                    if (firstDiff == null) {
                        firstDiff = name + " " + i + "\n" + c + "\n" + show(rows);
                    }
                }
                shapes++;
            }
        }
        if (firstDiff != null) {
            Files.createDirectories(Path.of("build"));
            Files.writeString(Path.of("build", "acacia_port_diff.txt"), firstDiff);
        }
        writeSpeed();
        assertTrue(shapes >= 12 * 160, "only " + shapes + " shapes in the reference");
        List<String> shown = problems.subList(0, Math.min(25, problems.size()));
        assertTrue(problems.isEmpty(), () -> problems.size() + " of the page's shapes differ, the first:\n  "
                + String.join("\n  ", shown) + "\n(the first in full: build/acacia_port_diff.txt)");
    }

    private static AcaciaTree shapeOf(boolean umbrella, char form, int seed, JsonObject c) {
        String dead = c.get("dead").getAsString();
        double age = c.get("age").getAsDouble();
        if (dead.equals("none")) {
            return AcaciaTree.living(umbrella, form, seed, age);
        }
        AcaciaTree.Dead how = AcaciaTree.Dead.valueOf(dead.toUpperCase());
        double shedT = c.has("shedT") ? c.get("shedT").getAsDouble() : Double.NaN;
        return AcaciaTree.dead(umbrella, form, seed, how, c.get("deadAt").getAsDouble(), shedT);
    }

    private static String describe(JsonObject c) {
        return c.has("day") ? "day " + c.get("day").getAsInt() + " (age " + c.get("age").getAsDouble() + ")"
                : c.get("dead").getAsString() + " died at " + c.get("deadAt").getAsDouble()
                        + (c.has("shedT") ? " shed " + c.get("shedT").getAsDouble() : "");
    }

    static Map<String, List<int[]>> rows(AcaciaTree t) {
        Map<String, List<int[]>> m = new LinkedHashMap<>();
        m.put("trunk", sorted(t.trunk.stream().map(c -> new int[] { c.x(), c.y(), c.z(), c.tile() }).toList()));
        m.put("limbs", sorted(t.limbs.stream().map(c -> new int[] { c.ix(), c.iy(), c.iz(), c.tier(), c.tile() }).toList()));
        m.put("leaves",
                sorted(t.leaves.stream().map(c -> new int[] { c.x(), c.y(), c.z(), c.rim() ? 1 : 0, c.tile() }).toList()));
        m.put("roots", sorted(t.roots.stream().map(c -> new int[] { c.x(), c.z(), c.step() }).toList()));
        m.put("hanging", sorted(t.hanging.stream().map(c -> new int[] { c.x(), c.y(), c.z(), c.kind().ordinal() }).toList()));
        m.put("dropped", sorted(t.dropped.stream().map(c -> new int[] { c.ix(), c.iy(), c.iz() }).toList()));
        return m;
    }

    private static List<int[]> sorted(List<int[]> l) {
        List<int[]> s = new ArrayList<>(l);
        s.sort(Arrays::compare);
        return s;
    }

    /** The page's fingerprint: FNV-1a over every whole number's four bytes, low byte first. */
    static long fnv(List<int[]> list) {
        int h = 0x811c9dc5;
        for (int[] row : list) {
            for (int v : row) {
                for (int b = 0; b < 4; b++) {
                    h ^= (v >>> (8 * b)) & 255;
                    h *= 16777619;
                }
            }
        }
        return h & 0xFFFFFFFFL;
    }

    static String show(Map<String, List<int[]>> rows) {
        StringBuilder sb = new StringBuilder();
        for (var e : rows.entrySet()) {
            sb.append(e.getKey()).append(' ').append(e.getValue().size()).append('\n');
            for (int[] r : e.getValue()) {
                sb.append("  ");
                for (int i = 0; i < r.length; i++) {
                    sb.append(i == 0 ? "" : " ").append(r[i]);
                }
                sb.append('\n');
            }
        }
        return sb.toString();
    }

    /** Times a grown and an ancient shape of every reference tree, warm, skeleton cached as in the game. */
    private static void writeSpeed() throws Exception {
        StringBuilder sb = new StringBuilder("AcaciaTree shape times (ms, warm, skeleton cached; the game's 18 ms at most):\n");
        for (int round = 0; round < 3; round++) {
            List<Double> times = new ArrayList<>();
            for (boolean umb : new boolean[] { true, false }) {
                for (char form : new char[] { 'A', 'B' }) {
                    for (int seed = 1; seed <= 3; seed++) {
                        for (double age : new double[] { 1.0, 1.25 }) {
                            long t0 = System.nanoTime();
                            AcaciaTree.living(umb, form, seed, age);
                            times.add((System.nanoTime() - t0) / 1e6);
                        }
                    }
                }
            }
            times.sort(Comparator.naturalOrder());
            sb.append(String.format("round %d: median %.2f, max %.2f%n", round + 1, times.get(times.size() / 2),
                    times.get(times.size() - 1)));
        }
        long t0 = System.nanoTime();
        AcaciaSkeleton.of(true, 'A', 987654);
        sb.append(String.format("a new skeleton (not cached): %.2f ms%n", (System.nanoTime() - t0) / 1e6));
        Files.createDirectories(Path.of("build"));
        Files.writeString(Path.of("build", "acacia_port_speed.txt"), sb.toString());
    }
}
