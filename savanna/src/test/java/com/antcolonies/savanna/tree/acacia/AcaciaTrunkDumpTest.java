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

import com.antcolonies.savanna.block.AcaciaLimbBlock;
import com.antcolonies.savanna.block.AcaciaRootBlock;
import com.antcolonies.savanna.block.AcaciaTrunkBlock;
import com.antcolonies.savanna.worldgen.TreePlacer;

import it.unimi.dsi.fastutil.longs.Long2ObjectLinkedOpenHashMap;

import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;

/**
 * Real new-acacia trees for the trunk rings preview (tools/trunk_rings_viewer.py, 2026-12-03, the user's ask after a
 * Hytale picture): umbrella and camel thorns, forms A and B (seed 1), as the tree book grows them from 0.06 to 1.25
 * (every trunk block, root step and limb cube with its story), each with its stem's middle line (the pith a ring
 * pattern is centred on), and a fallen dead umbrella thorn's stump, log and stubs with each piece's middle line, worked
 * out as {@link AcaciaTree}'s fallen tree lays them. Writes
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

    /** A story: the age steps (0 for 0.06) at which a thing changed, each with what it became (-1: gone). */
    private static void event(Long2ObjectLinkedOpenHashMap<JsonArray> stories, long k, int step, int value) {
        JsonArray story = stories.computeIfAbsent(k, x -> new JsonArray());
        int last = story.isEmpty() ? -1 : story.get(story.size() - 1).getAsJsonArray().get(1).getAsInt();
        if (last != value) {
            JsonArray e = new JsonArray();
            e.add(step);
            e.add(value);
            story.add(e);
        }
    }

    /**
     * A living tree as the tree book grows it (the trunk rings preview's every stage, the user, 2026-12-03): the game's
     * blocks ({@link AcaciaPlacer#shape}) at every shape age 0.06 to 1.25 by 0.01, each trunk block, root step and limb
     * cube with its story: trunk blocks their bark (0 live_0, 1 live_2, 2 rib, 3 ancient), root steps their step, cubes
     * their tile; -1 when gone.
     */
    private static JsonObject growing(boolean umbrella, char form, int seed) {
        AcaciaSkeleton sk = AcaciaSkeleton.of(umbrella, form, seed);
        Long2ObjectLinkedOpenHashMap<JsonArray> trunk = new Long2ObjectLinkedOpenHashMap<>(), roots = new Long2ObjectLinkedOpenHashMap<>(),
                cubes = new Long2ObjectLinkedOpenHashMap<>();
        for (int a = 6; a <= 125; a++) {
            int step = a - 6;
            double age = a / 100.0;
            TreePlacer.Placed p = AcaciaPlacer.shape(umbrella, AcaciaTree.living(umbrella, form, seed, age), AcaciaTree.Dead.NONE, age);
            it.unimi.dsi.fastutil.longs.LongOpenHashSet seenT = new it.unimi.dsi.fastutil.longs.LongOpenHashSet(),
                    seenR = new it.unimi.dsi.fastutil.longs.LongOpenHashSet(), seenC = new it.unimi.dsi.fastutil.longs.LongOpenHashSet();
            for (int i = 0; i < p.size(); i++) {
                int x = p.xs()[i], y = p.ys()[i], z = p.zs()[i];
                var st = p.states()[i];
                if (st.getBlock() instanceof AcaciaTrunkBlock) {
                    long k = AcaciaTree.key(x, y, z);
                    seenT.add(k);
                    event(trunk, k, step, st.getValue(AcaciaTrunkBlock.BARK).ordinal());
                } else if (st.getBlock() instanceof AcaciaRootBlock) {
                    long k = AcaciaTree.key(x, y, z);
                    seenR.add(k);
                    event(roots, k, step, st.getValue(AcaciaRootBlock.STEP));
                } else if (st.getBlock() instanceof AcaciaLimbBlock && p.cubesAt(i) != null) {
                    LimbCubes lc = p.cubesAt(i);
                    for (int lx = 0; lx < 4; lx++) {
                        for (int ly = 0; ly < 4; ly++) {
                            for (int lz = 0; lz < 4; lz++) {
                                int b = LimbCubes.bit(lx, ly, lz);
                                if ((lc.all() & (1L << b)) != 0) {
                                    long k = AcaciaTree.key(x * 4 + lx, y * 4 + ly, z * 4 + lz);
                                    seenC.add(k);
                                    event(cubes, k, step, lc.tileAt(b));
                                }
                            }
                        }
                    }
                }
            }
            for (var m : java.util.List.of(java.util.Map.entry(trunk, seenT), java.util.Map.entry(roots, seenR), java.util.Map.entry(cubes, seenC))) {
                for (long k : m.getKey().keySet()) {
                    if (!m.getValue().contains(k)) {
                        event(m.getKey(), k, step, -1);
                    }
                }
            }
        }
        JsonObject o = new JsonObject();
        o.addProperty("kind", umbrella ? "umbrella" : "camel");
        o.addProperty("form", String.valueOf(form));
        o.addProperty("seed", seed);
        o.add("trunk", stories(trunk));
        o.add("roots", stories(roots));
        o.add("cubes", stories(cubes));
        JsonArray axis = new JsonArray();
        for (int i = 0; i <= 88; i++) {
            double[] pt = bez3(sk.tP0, sk.tP1, sk.tP2, sk.tP3, i / 88.0);
            axis.add(point(pt[0] + 0.5, pt[1] + 0.5, pt[2] + 0.5));
        }
        o.add("axis", axis);
        return o;
    }

    /** Each thing as [x, y, z, step, value, step, value, ...]. */
    private static JsonArray stories(Long2ObjectLinkedOpenHashMap<JsonArray> stories) {
        JsonArray out = new JsonArray();
        stories.forEach((k, story) -> {
            JsonArray a = new JsonArray();
            a.add(AcaciaPlacer.unX(k));
            a.add(AcaciaPlacer.unY(k));
            a.add(AcaciaPlacer.unZ(k));
            story.forEach(e -> {
                a.add(e.getAsJsonArray().get(0));
                a.add(e.getAsJsonArray().get(1));
            });
            out.add(a);
        });
        return out;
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
        JsonArray growing = new JsonArray();
        for (boolean umbrella : new boolean[] { true, false }) {
            for (char form : new char[] { 'A', 'B' }) {
                growing.add(growing(umbrella, form, 1));
            }
        }
        out.add("growing", growing);
        out.add("fallen", fallen(true, 'A', 1));
        assertFalse(growing.get(0).getAsJsonObject().getAsJsonArray("trunk").isEmpty());
        Path file = Path.of("build/acacia_trunks.json");
        Files.createDirectories(file.getParent());
        Files.writeString(file, new GsonBuilder().create().toJson(out), StandardCharsets.UTF_8);
    }
}
