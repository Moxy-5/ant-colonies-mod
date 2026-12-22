package com.antcolonies.entity.body;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;

import org.junit.jupiter.api.Test;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

/**
 * The rail in Java against the offline rule it was copied from ({@code tools/snake_rail.js}, judged by the offline page and
 * its stress test): cases written by {@code node tools/snake_rail_golden.js} (grounds, the head's way tick by tick, and the
 * joints the offline rule gave) are replayed here and every joint must lie where the offline one does.
 */
class SnakeRailTest {
    /** The offline rule's world: solid spans in columns, a water surface in some. */
    private static final class Columns implements SnakeRail.World {
        final Map<Long, double[]> cols = new HashMap<>();
        final Map<Long, Double> water = new HashMap<>();

        static long key(int ix, int iz) {
            return (ix + 32768L) * 65536L + (iz + 32768L);
        }

        private double[] spans(double x, double z) {
            return cols.get(key((int) Math.floor(x), (int) Math.floor(z)));
        }

        @Override
        public double ground(double x, double z, double yRef) {
            double[] s = spans(x, z);
            if (s == null) {
                return Double.NEGATIVE_INFINITY;
            }
            double best = Double.NEGATIVE_INFINITY;
            for (int i = 0; i < s.length; i += 2) {
                double top = s[i + 1];
                if (top <= yRef + 1.0 + 1e-6) {
                    best = top;
                } else {
                    if (s[i] < yRef + 0.4) {
                        return Double.POSITIVE_INFINITY;
                    }
                    break;
                }
            }
            return best;
        }

        @Override
        public double ceiling(double x, double z, double y) {
            double[] s = spans(x, z);
            if (s == null) {
                return Double.POSITIVE_INFINITY;
            }
            for (int i = 0; i < s.length; i += 2) {
                if (s[i] >= y + 0.01) {
                    return s[i];
                }
            }
            return Double.POSITIVE_INFINITY;
        }

        @Override
        public double waterTop(double x, double z) {
            Double w = water.get(key((int) Math.floor(x), (int) Math.floor(z)));
            return w == null ? Double.NaN : w;
        }
    }

    private static double[] numbers(JsonArray a) {
        double[] out = new double[a.size()];
        for (int i = 0; i < out.length; i++) {
            out[i] = a.get(i).getAsDouble();
        }
        return out;
    }

    @Test
    void the_rail_lies_joint_for_joint_as_the_offline_rule_lays_it() throws Exception {
        InputStream in = SnakeRailTest.class.getResourceAsStream("/snake_rail/cases.json");
        assertNotNull(in, "the cases (node tools/snake_rail_golden.js writes them)");
        JsonObject all = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
        JsonObject b = all.getAsJsonObject("body");
        SnakeRail.Body body = new SnakeRail.Body(numbers(b.getAsJsonArray("jz")), numbers(b.getAsJsonArray("jy")),
                b.get("widePx").getAsDouble(), b.get("thickPx").getAsDouble(), b.get("nosePx").getAsDouble());
        int count = body.joints();
        for (JsonElement ce : all.getAsJsonArray("cases")) {
            JsonObject c = ce.getAsJsonObject();
            String id = c.get("id").getAsString();
            Columns world = new Columns();
            for (JsonElement col : c.getAsJsonArray("cols")) {
                double[] v = numbers(col.getAsJsonArray());
                world.cols.put(Columns.key((int) v[0], (int) v[1]), java.util.Arrays.copyOfRange(v, 2, v.length));
            }
            for (JsonElement w : c.getAsJsonArray("water")) {
                double[] v = numbers(w.getAsJsonArray());
                world.water.put(Columns.key((int) v[0], (int) v[1]), v[2]);
            }
            SnakeRail.Rules rules = new SnakeRail.Rules();
            rules.scale = c.get("scale").getAsDouble();
            rules.floatUnder = c.get("floatUnder").getAsDouble();
            SnakeRail.Gait gait = new SnakeRail.Gait(c.get("amp").getAsDouble(), c.get("wave").getAsDouble());
            SnakeRail rail = new SnakeRail(world, body, rules);
            double[] s = numbers(c.getAsJsonArray("start"));
            rail.start(s[0], s[1], s[2], s[3], s[4], s[5], c.get("wavy").getAsBoolean() ? gait : null);
            double keep = c.get("keep").getAsDouble(), worst = 0;
            int tick = 0, compared = 0;
            double[] joints = new double[count * 4];
            for (JsonElement te : c.getAsJsonArray("ticks")) {
                JsonObject t = te.getAsJsonObject();
                double[] h = numbers(t.getAsJsonArray("h")), g = numbers(t.getAsJsonArray("g"));
                rail.update(h[0], h[1], h[2], gait, g, g.length / 3);
                rail.trim(keep);
                if (t.has("j")) {
                    double[] want = numbers(t.getAsJsonArray("j"));
                    rail.joints(joints);
                    for (int k = 0; k < count * 4; k++) {
                        double off = Math.abs(want[k] - joints[k]);
                        worst = Math.max(worst, off);
                        assertTrue(off < 1e-5, id + ", tick " + tick + ", number " + k + " (joint " + (k < 3 * count ? k / 3 : k - 3 * count)
                                + "): offline " + want[k] + ", here " + joints[k]);
                    }
                    compared++;
                }
                tick++;
            }
            assertTrue(compared > 10, id + ": joints compared at " + compared + " ticks");
            assertEquals(c.get("fallbacks").getAsInt(), rail.fallbacks, id + ": times the rope's sums did not settle");
        }
    }

    @Test
    void the_rope_bridges_a_gap_and_sags_into_a_wide_dip() {
        // a floor at 0 with a gap a block wide (floor 1 lower) and a dip four blocks wide: the stiff rope stays up over
        // the first and lies down into the second
        int n = 400;
        double[] y = new double[n], lo = new double[n], hi = new double[n];
        for (int i = 0; i < n; i++) {
            double x = i * SnakeRail.DS;
            lo[i] = x >= 5 && x < 6 || x >= 14 && x < 18 ? -1 : 0;
            hi[i] = Double.POSITIVE_INFINITY;
            y[i] = lo[i];
        }
        byte[] act = new byte[n];
        java.util.Arrays.fill(act, (byte) 1);
        double stiff = 0.7;
        int rounds = new SnakeRail.Rope().lie(y, lo, hi, n, 0, Math.pow(SnakeRail.DS, 4) / Math.pow(stiff, 3), null, 0, act);
        assertTrue(rounds > 0, "the sums settle");
        double overGap = y[(int) (5.5 / SnakeRail.DS)], inDip = y[(int) (16 / SnakeRail.DS)];
        assertTrue(overGap > -0.15, "over a gap one block wide the rope hardly sags: " + overGap);
        assertTrue(inDip < -0.9, "in a dip four blocks wide it lies on the bottom: " + inDip);
        for (int i = 0; i < n; i++) {
            assertTrue(y[i] >= lo[i] - 1e-9, "never under the floor");
        }
    }
}
