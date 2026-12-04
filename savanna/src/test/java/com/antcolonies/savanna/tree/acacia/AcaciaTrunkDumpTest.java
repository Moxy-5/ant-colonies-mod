package com.antcolonies.savanna.tree.acacia;

import static com.antcolonies.savanna.tree.acacia.JsMath.bez3;
import static com.antcolonies.savanna.tree.acacia.JsMath.ceil;
import static com.antcolonies.savanna.tree.acacia.JsMath.cos;
import static com.antcolonies.savanna.tree.acacia.JsMath.sin;
import static com.antcolonies.savanna.tree.acacia.JsMath.smoothStep;
import static org.junit.jupiter.api.Assertions.assertFalse;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;

import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;

/**
 * Real new-acacia trunks for the trunk rings preview (tools/trunk_rings_viewer.py, 2026-12-03, the user's ask after a
 * Hytale picture): the whole-block trunk cells of an umbrella thorn (form A) and a camel thorn (form B), grown and ancient, each with
 * its stem's middle line (the pith a ring pattern is centred on), and a fallen dead umbrella thorn's stump, log and
 * stubs with each piece's middle line, worked out as {@link AcaciaTree}'s fallen tree lays them. Writes
 * {@code build/acacia_trunks.json}; the preview keeps its own copy in {@code references/trunk_rings/}. Every point is
 * in world blocks from the trunk's foot block's corner (a cell's own point is its block's middle, as the shape's
 * maths uses it).
 */
class AcaciaTrunkDumpTest {
    private static JsonArray point(double x, double y, double z) {
        JsonArray a = new JsonArray();
        a.add(Math.round(x * 1000) / 1000.0);
        a.add(Math.round(y * 1000) / 1000.0);
        a.add(Math.round(z * 1000) / 1000.0);
        return a;
    }

    private static JsonArray cells(AcaciaTree t) {
        JsonArray cells = new JsonArray();
        for (AcaciaTree.Wood w : t.trunk) {
            JsonArray c = new JsonArray();
            c.add(w.x());
            c.add(w.y());
            c.add(w.z());
            c.add(w.tile());
            cells.add(c);
        }
        return cells;
    }

    private static JsonArray roots(AcaciaTree t) {
        JsonArray roots = new JsonArray();
        for (AcaciaTree.Root r : t.roots) {
            JsonArray c = new JsonArray();
            c.add(r.x());
            c.add(r.z());
            c.add(r.step());
            roots.add(c);
        }
        return roots;
    }

    private static JsonObject standing(boolean umbrella, char form, int seed, double age) {
        AcaciaTree t = AcaciaTree.living(umbrella, form, seed, age);
        AcaciaSkeleton sk = AcaciaSkeleton.of(umbrella, form, seed);
        JsonObject o = new JsonObject();
        o.addProperty("kind", umbrella ? "umbrella" : "camel");
        o.addProperty("form", String.valueOf(form));
        o.addProperty("seed", seed);
        o.addProperty("age", age);
        o.addProperty("forkTop", ceil(sk.forkY));
        o.add("cells", cells(t));
        o.add("roots", roots(t));
        JsonArray axis = new JsonArray();
        for (int i = 0; i <= 88; i++) {
            double[] p = bez3(sk.tP0, sk.tP1, sk.tP2, sk.tP3, i / 88.0);
            axis.add(point(p[0] + 0.5, p[1] + 0.5, p[2] + 0.5));
        }
        o.add("axis", axis);
        return o;
    }

    private static JsonObject piece(String kind, double ax, double ay, double az, double bx, double by, double bz,
            double ra, double rb) {
        JsonObject o = new JsonObject();
        o.addProperty("kind", kind);
        o.add("a", point(ax, ay, az));
        o.add("b", point(bx, by, bz));
        o.addProperty("ra", Math.round(ra * 1000) / 1000.0);
        o.addProperty("rb", Math.round(rb * 1000) / 1000.0);
        return o;
    }

    /** A lying piece laid by laySolidLog: its middle line at the height cy = max(0.45, rad - 0.30) over the cells. */
    private static JsonObject log(String kind, double ax, double az, double bx, double bz, double ra, double rb) {
        return piece(kind, ax + 0.5, Math.max(0.45, ra - 0.30) + 0.5, az + 0.5, bx + 0.5, Math.max(0.45, rb - 0.30) + 0.5,
                bz + 0.5, ra, rb);
    }

    private static JsonObject fallen(boolean umbrella, char form, int seed) {
        AcaciaTree t = AcaciaTree.dead(umbrella, form, seed, AcaciaTree.Dead.FALLEN, 1.0, Double.NaN);
        AcaciaSkeleton sk = AcaciaSkeleton.of(umbrella, form, seed);
        // as AcaciaTree.make lays a fallen tree that died grown (age 1: girth 1, old 0)
        double g = 1.0, girthF = AcaciaTree.girthAt(g, 0);
        double fAz = sk.fallAz, ca = cos(fAz), sa = sin(fAz);
        double[] topPt = bez3(sk.tP0, sk.tP1, sk.tP2, sk.tP3, AcaciaTree.trunkTopT(sk, 1.0));
        double standH = Math.max(2.0, topPt[1]);
        double rMidEff = Math.max(0.55, sk.rMid * girthF);
        double rTopEff = Math.max(0.55, sk.rTop * girthF);
        double rBaseEff = Math.max(0.65, (sk.rMid + (sk.rBase - sk.rMid) * smoothStep(0.35, 0.85, g)) * girthF);
        double stumpH = Math.min(2.2, standH * 0.30);
        double logLen = Math.max(2.5, standH - stumpH + 0.5);
        double logStart = Math.max(1.8, rBaseEff + 1.5);
        double tx0 = ca * logStart, tz0 = sa * logStart;
        double tx1 = ca * (logStart + logLen), tz1 = sa * (logStart + logLen);

        JsonObject o = new JsonObject();
        o.addProperty("kind", umbrella ? "umbrella" : "camel");
        o.addProperty("form", String.valueOf(form));
        o.addProperty("seed", seed);
        o.add("cells", cells(t));
        o.add("roots", roots(t));
        JsonArray pieces = new JsonArray();
        pieces.add(piece("stump", 0.5, 0, 0.5, 0.5, stumpH + 2.0, 0.5, rBaseEff, rMidEff));
        pieces.add(log("log", tx0, tz0, tx1, tz1, rMidEff * 0.96, rTopEff * 0.92));
        double lp = AcaciaTree.primReachAt(1.0);
        if (lp > 0.15) {
            double stubLen = Math.min(3.2, (umbrella ? 2.6 : 2.8) * lp);
            double stubR0 = Math.max(0.52, rTopEff * 0.62);
            double stubR1 = Math.max(0.42, rTopEff * 0.48);
            for (int side : new int[] { -1, 1 }) {
                double la = fAz + side * 0.55;
                pieces.add(log("stub", tx1, tz1, tx1 + cos(la) * stubLen, tz1 + sin(la) * stubLen, stubR0, stubR1));
            }
        }
        o.add("pieces", pieces);
        o.addProperty("fallAz", fAz);
        return o;
    }

    @Test
    void dumpTrunks() throws Exception {
        JsonObject out = new JsonObject();
        JsonArray standing = new JsonArray();
        standing.add(standing(true, 'A', 101, 1.0));
        standing.add(standing(true, 'A', 101, 1.25));
        standing.add(standing(false, 'B', 409, 1.0));
        standing.add(standing(false, 'B', 409, 1.25));
        out.add("standing", standing);
        out.add("fallen", fallen(true, 'A', 101));
        assertFalse(standing.get(0).getAsJsonObject().getAsJsonArray("cells").isEmpty());
        Path file = Path.of("build/acacia_trunks.json");
        Files.createDirectories(file.getParent());
        Files.writeString(file, new GsonBuilder().create().toJson(out), StandardCharsets.UTF_8);
    }
}
