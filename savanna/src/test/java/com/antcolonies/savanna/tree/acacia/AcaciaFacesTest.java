package com.antcolonies.savanna.tree.acacia;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.zip.GZIPInputStream;

import org.junit.jupiter.api.Test;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.minecraft.nbt.NbtIo;

/**
 * The new acacias' blocks draw no more than Neon's page (the remake's step 4, docs/plans/acacia-remake.md: "measured
 * against today's trees"): for the 12 reference trees grown and ancient, the faces the game's blocks draw, counted with
 * the game's rules (a whole block's side against another whole block or the ground left out, a limb block's faces as
 * {@link LimbCubes#faces} with its neighbours' cubes and whole blocks covering it, a buried limb hidden, a whole leaf's
 * side against a whole leaf or a trunk block, a rim's sides against any leaf; each leaf face drawn both ways and a
 * hanging cross four faces, as the page draws its leaves and crosses with no face culling), against what the page draws
 * of the same tree (its own count, {@code acacia_v2_reference.json.gz}, {@code faces}: trunk and limbs once, the leaves
 * and crosses twice). Also the limb blocks a tree holds and the bytes their cubes take saved. Writes
 * {@code build/acacia_faces.txt}.
 */
class AcaciaFacesTest {
    private static final int[][] D = { { 1, 0, 0 }, { -1, 0, 0 }, { 0, 1, 0 }, { 0, -1, 0 }, { 0, 0, 1 }, { 0, 0, -1 } };

    record Count(int trunk, int roots, int limbs, int leaves, int hanging, int limbBlocks, int buried, int bytes) {
        /** Every face drawn: a leaf face both ways, a cross four. */
        int drawn() {
            return trunk + roots + limbs + 2 * leaves + hanging;
        }
    }

    static Count count(AcaciaTree t, boolean living) throws Exception {
        LongOpenHashSet trunk = new LongOpenHashSet();
        for (AcaciaTree.Wood w : t.trunk) {
            trunk.add(AcaciaTree.key(w.x(), w.y(), w.z()));
        }
        Long2ObjectOpenHashMap<LimbCubes.Builder> b = new Long2ObjectOpenHashMap<>();
        for (AcaciaTree.Cube c : t.limbs) {
            int bx = Math.floorDiv(c.ix(), 4), by = Math.floorDiv(c.iy(), 4), bz = Math.floorDiv(c.iz(), 4);
            b.computeIfAbsent(AcaciaTree.key(bx, by, bz), k -> new LimbCubes.Builder()).put(c.ix() - bx * 4, c.iy() - by * 4,
                    c.iz() - bz * 4, c.tile());
        }
        Long2ObjectOpenHashMap<LimbCubes> limbs = new Long2ObjectOpenHashMap<>();
        b.forEach((k, v) -> limbs.put((long) k, v.build()));
        Long2IntOpenHashMap leaf = new Long2IntOpenHashMap(); // 1 whole, 2 rim
        for (AcaciaTree.Leaf lf : t.leaves) {
            leaf.put(AcaciaTree.key(lf.x(), lf.y(), lf.z()), lf.rim() ? 2 : 1);
        }

        int trunkFaces = 0;
        for (AcaciaTree.Wood w : t.trunk) {
            for (int d = 0; d < 6; d++) {
                if (d == 3 && w.y() == 0) {
                    continue; // on the ground
                }
                if (!trunk.contains(AcaciaTree.key(w.x() + D[d][0], w.y() + D[d][1], w.z() + D[d][2]))) {
                    trunkFaces++;
                }
            }
        }
        int limbFaces = 0, buried = 0, bytes = 0;
        for (var e : limbs.long2ObjectEntrySet()) {
            long k = e.getLongKey();
            int x = AcaciaPlacer.unX(k), y = AcaciaPlacer.unY(k), z = AcaciaPlacer.unZ(k);
            ByteArrayOutputStream bo = new ByteArrayOutputStream();
            NbtIo.write(e.getValue().save(), new DataOutputStream(bo));
            bytes += bo.size();
            if (living && leaf.get(k) == 1 && leaf.get(AcaciaTree.key(x, y - 1, z)) != 0) {
                buried++;
                continue;
            }
            int[] covered = new int[6];
            for (int d = 0; d < 6; d++) {
                long n = AcaciaTree.key(x + D[d][0], y + D[d][1], z + D[d][2]);
                LimbCubes nc = limbs.get(n);
                covered[d] = nc != null ? nc.sidePattern(d ^ 1) : trunk.contains(n) || (d == 3 && y == 0) ? 0xFFFF : 0;
            }
            limbFaces += e.getValue().faces(covered).size();
        }
        int leafFaces = 0;
        for (AcaciaTree.Leaf lf : t.leaves) {
            for (int d = 0; d < 6; d++) {
                long n = AcaciaTree.key(lf.x() + D[d][0], lf.y() + D[d][1], lf.z() + D[d][2]);
                int other = leaf.get(n);
                boolean solid = trunk.contains(n);
                if (lf.rim()) {
                    if (d == 2 || d == 3 || (other == 0 && !solid)) {
                        leafFaces++;
                    }
                } else if (other != 1 && !solid) {
                    leafFaces++;
                }
            }
        }
        // A root step: its top and four sides (Neon's model); a hanging cross: two planes drawn both ways.
        return new Count(trunkFaces, t.roots.size() * 5, limbFaces, leafFaces, t.hanging.size() * 4, limbs.size(), buried, bytes);
    }

    @Test
    void theBlocksDrawNoMoreThanThePage() throws Exception {
        JsonObject faces;
        try (InputStream in = AcaciaFacesTest.class.getResourceAsStream("/acacia_v2_reference.json.gz")) {
            assertNotNull(in, "acacia_v2_reference.json.gz missing: run node tools/acacia_reference/v2/dump.js");
            faces = JsonParser.parseReader(new InputStreamReader(new GZIPInputStream(in), StandardCharsets.UTF_8))
                    .getAsJsonObject().getAsJsonObject("faces");
        }
        assertNotNull(faces, "the reference has no page face counts: run node tools/acacia_reference/v2/dump.js");
        StringBuilder sb = new StringBuilder("New acacias, faces the game's blocks draw against the page's (leaves and crosses drawn both ways on both)\n");
        List<String> over = new ArrayList<>();
        for (String name : faces.keySet()) {
            String[] p = name.split("_");
            boolean umbrella = p[0].equals("umbrella");
            char form = p[1].charAt(0);
            int seed = Integer.parseInt(p[2].substring(1));
            for (String stage : new String[] { "grown", "ancient" }) {
                JsonObject pf = faces.getAsJsonObject(name).getAsJsonObject(stage);
                double age = pf.get("age").getAsDouble();
                Count c = count(AcaciaTree.living(umbrella, form, seed, age), true);
                int page = pf.get("trunk").getAsInt() + pf.get("limbs").getAsInt() + 2 * pf.get("canopy").getAsInt();
                sb.append(String.format("%-14s %-8s game %5d (trunk %d, roots %d, limbs %d, leaves %d x 2, hanging %d) | page %5d"
                        + " | %d limb blocks (%d buried), %d bytes of cubes%n", name, stage, c.drawn(), c.trunk, c.roots, c.limbs,
                        c.leaves, c.hanging, page, c.limbBlocks, c.buried, c.bytes));
                if (c.drawn() > page) {
                    over.add(name + " " + stage + ": game " + c.drawn() + ", page " + page);
                }
            }
        }
        Files.createDirectories(Path.of("build"));
        Files.writeString(Path.of("build", "acacia_faces.txt"), sb.toString());
        assertTrue(over.isEmpty(), "the game's blocks draw more than the page:\n  " + String.join("\n  ", over));
    }
}
