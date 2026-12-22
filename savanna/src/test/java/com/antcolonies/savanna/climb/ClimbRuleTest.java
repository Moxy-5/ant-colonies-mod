package com.antcolonies.savanna.climb;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.zip.GZIPInputStream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import com.antcolonies.savanna.SavannaMod;

/**
 * The climb up a real tree worked out in the game's own code must be the one approved on the page "The Badger Climbs Real
 * Trees" (2026-12-12, {@code docs/plans/honey-badger-climb-game.md}, step A): three of its trees (7 short and straight up, 2
 * round a corner of the bark, 8 over the edge and along a limb), the offline tools' answers written stage by stage by
 * {@code python tools/badger_climb_game.py golden}. Each stage is fed the offline answers of the one before, so the first stage
 * that differs is the one at fault. The rule is changed offline first, looked at on the page, then copied here.
 */
class ClimbRuleTest {
    /** The most any part of him may be off the offline climb (px; a pixel is a 16th of a block). */
    private static final double CLOSE = 0.05;

    private static JsonObject golden(int tree) throws IOException {
        try (InputStream in = ClimbRuleTest.class.getResourceAsStream("/climb/tree" + tree + ".json.gz")) {
            assertNotNull(in, "run: python tools/badger_climb_game.py golden");
            return JsonParser.parseReader(new InputStreamReader(new GZIPInputStream(in), StandardCharsets.UTF_8)).getAsJsonObject();
        }
    }

    /** A survey tree's wood: its blocks [x, y, z, kind, the limb's quarters], and all under y 0 the ground. */
    static Wood wood(JsonArray cells, JsonArray wax) {
        int[] lo = {Integer.MAX_VALUE, 0, Integer.MAX_VALUE}, hi = {Integer.MIN_VALUE, 0, Integer.MIN_VALUE};
        for (JsonElement e : cells) {
            for (int i = 0; i < 3; i++) {
                lo[i] = Math.min(lo[i], e.getAsJsonArray().get(i).getAsInt());
                hi[i] = Math.max(hi[i], e.getAsJsonArray().get(i).getAsInt());
            }
        }
        Wood wood = new Wood((lo[0] - 3) * 4, lo[1] * 4, (lo[2] - 3) * 4, (hi[0] - lo[0] + 7) * 4, (hi[1] - lo[1] + 3) * 4,
                (hi[2] - lo[2] + 7) * 4);
        for (JsonElement e : cells) {
            JsonArray c = e.getAsJsonArray();
            int x = c.get(0).getAsInt(), y = c.get(1).getAsInt(), z = c.get(2).getAsInt(), kind = c.get(3).getAsInt();
            if (kind == 1 || kind == 5) {
                wood.block(x, y, z, Wood.WOOD);
                continue;
            }
            if (kind == 3 || kind == 4) {
                wood.block(x, y, z, Wood.LEAF);
            }
            if (kind == 2 || kind == 4) {
                wood.cubes(x, y, z, c.size() > 4 ? Long.parseUnsignedLong(c.get(4).getAsString(), 16) : 1L << (16 + 4 + 1), Wood.WOOD);
            }
        }
        List<double[]> boxes = new ArrayList<>();
        for (JsonElement e : wax) {
            boxes.add(Moves.numbers(e));
        }
        wood.wax(boxes);
        return wood;
    }

    private static Stance stance(double[] v) {
        return new Stance(Arrays.copyOf(v, 3), Arrays.copyOfRange(v, 3, 12));
    }

    /** The farthest two sets of numbers are apart, three at a time. */
    private static double apart(double[] a, double[] b) {
        assertEquals(a.length, b.length);
        double worst = 0;
        for (int i = 0; i < a.length; i += 3) {
            worst = Math.max(worst, Math.sqrt(Math.pow(a[i] - b[i], 2) + Math.pow(a[i + 1] - b[i + 1], 2) + Math.pow(a[i + 2] - b[i + 2], 2)));
        }
        return worst;
    }

    /** The farthest any point of his body is between two stands (px). */
    private static double apart(Moves moves, Stance a, double[] turnsA, Stance b, double[] turnsB, double[] shifts) {
        Posture pa = new Posture(moves, turnsA, shifts), pb = new Posture(moves, turnsB, shifts);
        double[] p = new double[3];
        double worst = 0;
        for (int bone = 0; bone < moves.bones; bone++) {
            for (int k = 0; k < moves.kinds[bone].length; k++) {
                pa.point(bone, k, p);
                double[] wa = a.world(p);
                pb.point(bone, k, p);
                worst = Math.max(worst, Space.apart(wa, b.world(p)) * 16.0);
            }
        }
        return worst;
    }

    private static ClimbLayer.Grip grip(JsonElement e) {
        JsonObject o = e.getAsJsonObject();
        double[] v = Moves.numbers(o.get("at"));
        return new ClimbLayer.Grip(Arrays.copyOf(v, 3), Arrays.copyOfRange(v, 3, 12), Arrays.copyOfRange(v, 12, 15),
                o.get("lifted").getAsDouble(), o.get("moved").getAsDouble(), o.has("none"));
    }

    /**
     * Compares the grips with the offline ones, then takes those; says how many holds differ. Two spots as good as each other
     * (the same way moved and lifted: one each side of the stride's) may fall either way on the sums' last digit.
     */
    private static int grips(ClimbLayer layer, JsonArray want, String what, StringBuilder said) {
        int other = 0;
        for (int t = 0; t < 4; t++) {
            JsonArray leg = want.get(t).getAsJsonArray();
            assertEquals(leg.size(), layer.grips[t].length, what + ": holds of leg " + t);
            for (int k = 0; k < leg.size(); k++) {
                ClimbLayer.Grip a = layer.grips[t][k], b = grip(leg.get(k));
                double off = Space.apart(a.wrist(), b.wrist()) * 16.0;
                if (off > 0.001 || a.none() != b.none()) {
                    boolean tie = Math.abs(a.moved() - b.moved()) < 1e-6 && Math.abs(a.lifted() - b.lifted()) < 1e-6 && !a.none() && !b.none();
                    other += tie ? 0 : 1;
                    said.append(String.format("  %s, %s hold %d: %.3f px off%s (theirs moved %.3f lifted %.3f, mine moved %.3f lifted %.3f)%n",
                            what, layer.moves.legs[t].name(), k, off, tie ? ", as good" : "", b.moved(), b.lifted(), a.moved(), a.lifted()));
                }
                layer.grips[t][k] = b;
            }
        }
        return other;
    }

    @ParameterizedTest
    @ValueSource(ints = {7, 2, 8})
    void theClimbIsTheApprovedOne(int tree) throws IOException {
        JsonObject g = golden(tree);
        Moves moves = Moves.of(SavannaMod.class, "antcolonies", "honey_badger");
        Wood wood = wood(g.getAsJsonArray("cells"), g.getAsJsonArray("wax"));
        StringBuilder said = new StringBuilder();

        // the way up, cell by cell
        ClimbWay search = new ClimbWay(moves, wood);
        ClimbWay.Route way = search.find(Moves.numbers(g.get("start")), Moves.numbers(g.get("goal")));
        assertNotNull(way, () -> "no way up: " + search.why);
        JsonArray nodes = g.getAsJsonArray("way");
        assertEquals(nodes.size(), way.nodes().size(), "the way's steps");
        for (int i = 0; i < nodes.size(); i++) {
            double[] n = Moves.numbers(nodes.get(i));
            ClimbWay.Node m = way.nodes().get(i);
            assertEquals(Arrays.toString(n), Arrays.toString(new double[] {m.x(), m.y(), m.z(), m.side()}), "the way's step " + i);
        }

        // the line along it, and the clips laid on the plain tree
        PlainClimb plain = PlainClimb.on(moves, way, 20);
        for (String line : new String[] {"line", "plain"}) {
            JsonObject want = g.getAsJsonObject(line);
            Rail rail = line.equals("line") ? plain.real : plain.plain;
            assertTrue(Math.abs(want.get("length").getAsDouble() - rail.length) < 1e-6, line + "'s length " + rail.length);
            assertTrue(apart(Moves.numbers(want.get("pts")), flat(rail.pts)) < 1e-6, line + "'s places");
            assertTrue(apart(Moves.numbers(want.get("backs")), flat(rail.backs)) < 1e-6, line + "'s backs");
        }
        double[] marks = Moves.numbers(g.get("marks"));
        for (int i = 0; i < marks.length; i++) {
            assertEquals(marks[i], plain.marks[i / 2][i % 2], 1e-6, "mark " + i);
        }
        assertEquals(g.get("ticks").getAsInt(), plain.steps.size(), "ticks");
        int every = g.get("every").getAsInt();
        ClimbLayer layer = new ClimbLayer(moves, wood, plain);
        for (int j = 0; j * every < layer.n; j++) {
            PlainClimb.Step s = plain.steps.get(j * every);
            double[] turns = s.tick().turns(), shifts = s.tick().shifts();
            double off = apart(moves, s.body(), turns, stance(Moves.numbers(g.getAsJsonArray("plain_bodies").get(j))), turns, shifts);
            assertTrue(off < 1e-3, "tick " + j * every + " on the plain tree is " + off + " px off");
            off = apart(moves, layer.guide[j * every], turns, stance(Moves.numbers(g.getAsJsonArray("guide").get(j))), turns, shifts);
            assertTrue(off < 1e-3, "tick " + j * every + " bent onto the real tree is " + off + " px off");
        }

        // each round's grips, then his body fitted to the offline tools' own grips
        JsonArray rounds = g.getAsJsonArray("rounds");
        double worst = 0;
        int other = 0;
        for (int r = 0; r < rounds.size(); r++) {
            layer.pickGrips(r == ClimbLayer.ROUNDS);
            other += grips(layer, rounds.get(r).getAsJsonObject().getAsJsonArray("grips"), "round " + (r + 1), said);
            layer.fitBody();
            double most = 0;
            JsonArray bodies = rounds.get(r).getAsJsonObject().getAsJsonArray("body");
            for (int j = 0; j < bodies.size(); j++) {
                JsonObject b = bodies.get(j).getAsJsonObject();
                int i = j * every;
                most = Math.max(most, apart(moves, layer.middle[i], plain.steps.get(i).tick().turns(), stance(Moves.numbers(b.get("at"))),
                        plain.steps.get(i).tick().turns(), plain.steps.get(i).tick().shifts()));
                for (int h = 0; h < 2; h++) {
                    double bent = Space.angle(Space.mulByBack(layer.bend[h][i], Moves.numbers(b.get(h == 0 ? "front" : "hind"))));
                    most = Math.max(most, Math.toRadians(bent) * 10.0);   // about ten px from his joint to his paws
                }
            }
            said.append(String.format("  round %d: his body %.6f px off at most%n", r + 1, most));
            worst = Math.max(worst, most);
        }
        layer.lastGrips();
        other += grips(layer, g.getAsJsonArray("last"), "last look", said);

        // the laid climb and what the checks find on it
        List<ClimbLayer.Laid> laid = layer.laid();
        JsonArray want = g.getAsJsonArray("laid");
        int[] posed = moves.posed;
        for (int j = 0; j < want.size(); j++) {
            int i = j * every;
            double[] bones = Moves.numbers(want.get(j).getAsJsonObject().get("bones")), turns = new double[moves.bones * 3];
            for (int k = 0; k < posed.length; k++) {
                System.arraycopy(bones, k * 3, turns, posed[k] * 3, 3);
            }
            double off = apart(moves, laid.get(i).body(), laid.get(i).turns(), stance(Moves.numbers(want.get(j).getAsJsonObject().get("at"))),
                    turns, plain.steps.get(i).tick().shifts());
            if (off > CLOSE) {
                said.append(String.format("  tick %d (%s) laid %.4f px off%n", i, plain.steps.get(i).clip(), off));
            }
            worst = Math.max(worst, off);
        }
        int[] faults = layer.faults(laid, new double[laid.size()]);
        List<Integer> faulty = new ArrayList<>(), theirs = new ArrayList<>();
        for (int i = 0; i < faults.length; i++) {
            if (faults[i] != 0) {
                faulty.add(i);
            }
        }
        g.getAsJsonArray("faulty").forEach(e -> theirs.add(e.getAsInt()));
        System.out.printf("tree %d: %d ticks, %d grips differ, worst %.4f px off, %d faulty (theirs %d)%n%s", tree, layer.n, other, worst,
                faulty.size(), theirs.size(), said);
        assertEquals(0, other, "grips differ:\n" + said);
        assertTrue(worst < CLOSE, "he is " + worst + " px off the approved climb:\n" + said);
        assertEquals(theirs, faulty, "the ticks with a fault");
    }

    /**
     * Whole climbs for {@code python tools/badger_climb_game.py look}, worked out as the game works them out (nothing fed): the
     * trees of the file it names, their climbs written beside it.
     */
    @Test
    @EnabledIfEnvironmentVariable(named = "ANTCOLONIES_CLIMB_TREES", matches = ".+")
    void theGamesOwnClimbs() throws IOException {
        Path in = Path.of(System.getenv("ANTCOLONIES_CLIMB_TREES"));
        Moves moves = Moves.of(SavannaMod.class, "antcolonies", "honey_badger");
        JsonArray out = new JsonArray();
        for (int pass = 0; pass < 2; pass++) {   // the second time through is timed as the game runs it, warmed up
            out = new JsonArray();
            for (JsonElement e : JsonParser.parseString(Files.readString(in)).getAsJsonArray()) {
                JsonObject t = e.getAsJsonObject(), o = new JsonObject();
                Wood wood = wood(t.getAsJsonArray("cells"), t.getAsJsonArray("wax"));
                long t0 = System.nanoTime();
                TreeClimb c = TreeClimb.plan(moves, wood, Moves.numbers(t.get("start")), Moves.numbers(t.get("goal")));
                o.addProperty("seconds", (System.nanoTime() - t0) / 1e9);
                o.add("name", t.get("name"));
                o.addProperty("why", c.why);
                JsonArray ticks = new JsonArray();
                for (int i = 0; i < c.ticks(); i++) {
                    ClimbLayer.Laid l = c.laid.get(i);
                    JsonObject k = new JsonObject();
                    k.addProperty("clip", c.steps.get(i).clip());
                    k.add("at", numbers(l.body().at()));
                    k.add("m", numbers(l.body().turn()));
                    k.add("bones", numbers(l.turns()));
                    k.add("wrists", numbers(flat(l.wrist())));
                    JsonArray holds = new JsonArray();
                    for (boolean h : l.holds()) {
                        holds.add(h);
                    }
                    k.add("holds", holds);
                    k.addProperty("bad", ClimbCheck.said(c.faults[i]));
                    k.addProperty("off", c.off[i]);
                    ticks.add(k);
                }
                o.add("ticks", ticks);
                out.add(o);
            }
        }
        Files.writeString(Path.of(in + ".climbs.json"), out.toString());
    }

    private static JsonArray numbers(double[] v) {
        JsonArray a = new JsonArray(v.length);
        for (double d : v) {
            a.add(d);
        }
        return a;
    }

    private static double[] flat(double[][] v) {
        double[] out = new double[v.length * 3];
        for (int i = 0; i < v.length; i++) {
            System.arraycopy(v[i], 0, out, i * 3, 3);
        }
        return out;
    }
}
