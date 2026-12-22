package com.antcolonies.savanna.tree.acacia;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.image.BufferedImage;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import javax.imageio.ImageIO;

import org.junit.jupiter.api.Test;

import com.antcolonies.savanna.block.AcaciaTrunkBlockEntity;
import com.antcolonies.savanna.worldgen.TreePlacer;

import net.minecraft.core.BlockPos;

/**
 * The trunk rings drawn offline from the game's own code (step 2 of {@code docs/plans/trunk-rings.md}): the port's
 * random numbers match the preview's, and the four trees of the preview (umbrella and camel thorns, forms A and B) at
 * young, mature, grown and ancient are sawn through 2 blocks up and split along their middle, each cut side drawn as
 * the game's model draws it ({@link TrunkRings#face}, the bark rim from the bark texture), into
 * {@code references/trunk_rings/game/} (four times size) with a report of how many faces a cut side takes. Checked:
 * bark all round the cut's edge, no heartwood while young, heartwood when grown.
 */
class TrunkRingsTest {
    private static final double[] AGES = { 0.44, 0.74, 1.0, 1.25 };
    private static final String[] STAGES = { "young", "mature", "grown", "ancient" };
    private static final int SAW = 2, SCALE = 4;

    /** The preview's mulberry and hash, worked by node from the page's own code (2026-12-09). */
    @Test
    void theRandomNumbersAreThePreviews() {
        TrunkRings.Mulberry r = new TrunkRings.Mulberry(101);
        assertEquals(0.1356478596571833, r.next(), 1e-15);
        assertEquals(0.764801949961111, r.next(), 1e-15);
        assertEquals(0.5406083094421774, r.next(), 1e-15);
        TrunkRings.Mulberry q = new TrunkRings.Mulberry(409);
        assertEquals(0.5031224826816469, q.next(), 1e-15);
        assertEquals(0.7551073613576591, TrunkRings.hash(3, 5, 7), 1e-15);
        assertEquals(0.5475610075518489, TrunkRings.hash(-1234, 567, 89), 1e-15);
        assertEquals(0.5371368231717497, TrunkRings.hash(48000, -16, 33), 1e-15);
    }

    @Test
    void sawnTrunksShowOneRingPattern() throws Exception {
        Path out = root().resolve("references/trunk_rings/game");
        Files.createDirectories(out);
        StringBuilder report = new StringBuilder("The trunk rings drawn by the game's code (TrunkRingsTest)\n\n");
        int[] rects = new int[2];   // the most a side took, and the sides
        long total = 0;
        for (boolean umbrella : new boolean[] { true, false }) {
            String kind = umbrella ? "umbrella" : "camel";
            BufferedImage bark = ImageIO.read(root().resolve("savanna/src/main/resources/assets/antcolonies/textures/block/"
                    + kind + "_thorn_bark_live_0.png").toFile());
            for (char form : new char[] { 'A', 'B' }) {
                for (int a = 0; a < AGES.length; a++) {
                    double age = AGES[a];
                    TreePlacer.Placed p = AcaciaPlacer.shape(umbrella, AcaciaTree.living(umbrella, form, 1, age), AcaciaTree.Dead.NONE, age);
                    TrunkCuts.Shape s = TrunkCuts.shape(p, umbrella, form, 1);
                    double heart = TrunkRings.heartShare(umbrella, age);
                    String name = kind + "_" + form + "_" + STAGES[a];
                    int[] counts = new int[4];   // heart pixels, wood pixels, edge pixels not bark, sides
                    for (boolean dead : new boolean[] { false, true }) {
                        for (boolean charred : new boolean[] { false, true }) {
                            if ((dead || charred) && a != 2) {
                                continue;   // the dead and the charred only grown
                            }
                            String look = (dead ? "_dead" : "") + (charred ? "_charred" : "");
                            BufferedImage top = sawn(s, heart, umbrella, dead, charred, bark, dead || charred ? null : counts, rects);
                            if (top != null) {
                                ImageIO.write(scale(top), "png", out.resolve(name + look + "_top.png").toFile());
                            }
                            BufferedImage split = split(s, heart, umbrella, dead, charred, bark, rects);
                            if (split != null) {
                                ImageIO.write(scale(split), "png", out.resolve(name + look + "_split.png").toFile());
                            }
                        }
                    }
                    total += counts[3];
                    report.append(String.format("%-20s rings %2d, heart share %.2f: sawn %d blocks, %d of %d wood pixels heartwood, %d edge pixels not bark%n",
                            name, s.count(), heart, counts[3], counts[0], counts[1], counts[2]));
                    assertEquals(0, counts[2], name + ": the sawn top's edge is not all bark");
                    if (a == 0) {
                        assertEquals(0, counts[0], name + ": a young tree shows heartwood");
                    }
                    if (a >= 2) {
                        assertTrue(counts[0] > counts[1] / 10, name + ": a grown tree shows little heartwood (" + counts[0] + " of " + counts[1] + ")");
                    }
                }
            }
        }
        report.append(String.format("%nFaces a cut side takes (pixels of one colour joined): at most %d, %.1f on average over %d sides%n",
                rects[0], (double) rects[1] / Math.max(1, sides), sides));
        Files.writeString(out.resolve("report.txt"), report.toString(), StandardCharsets.UTF_8);
        assertTrue(rects[0] <= 256, "a side took more faces than it has pixels");
    }

    /**
     * Step 3: the preview's fallen trees (umbrella thorn A and camel thorn B, seed 1, dead grown) with their broken ends
     * as the shape lays them ({@link LyingWood#fallen}): the stump's top, the log's foot and both stubs' tips, each
     * seen as from a camera looking at it, the cut sides drawn by the game's code and the rest bark; and the log sawn
     * through its middle (the blocks beyond the saw on the log's own line, as {@code TrunkCuts.lying} takes it from a
     * broken end).
     * Checked: every end broke, the lying ends' rings run along the ground, and every broken side shows wood.
     */
    @Test
    void fallenLogsShowTheirBrokenEnds() throws Exception {
        Path out = root().resolve("references/trunk_rings/game");
        Files.createDirectories(out);
        StringBuilder report = new StringBuilder("The fallen trees' broken ends drawn by the game's code (TrunkRingsTest)\n\n");
        for (Object[] t : new Object[][] { { true, 'A' }, { false, 'B' } }) {
            boolean umbrella = (Boolean) t[0];
            char form = (Character) t[1];
            String kind = umbrella ? "umbrella" : "camel";
            BufferedImage bark = ImageIO.read(root().resolve("savanna/src/main/resources/assets/antcolonies/textures/block/"
                    + kind + "_thorn_bark_rib_dead.png").toFile());
            TreePlacer.Placed p = AcaciaPlacer.shape(umbrella, AcaciaTree.dead(umbrella, form, 1, AcaciaTree.Dead.FALLEN, 1.0, 1.0),
                    AcaciaTree.Dead.FALLEN, 1.0);
            AcaciaTrunkBlockEntity.Laid[] laid = LyingWood.fallen(p, umbrella, form, 1, 1.0);
            AcaciaTree.Fallen f = AcaciaTree.fallen(AcaciaSkeleton.of(umbrella, form, 1), 1.0);
            it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap<AcaciaTrunkBlockEntity.Laid> at = new it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap<>();
            it.unimi.dsi.fastutil.longs.LongOpenHashSet wood = new it.unimi.dsi.fastutil.longs.LongOpenHashSet(), stump = new it.unimi.dsi.fastutil.longs.LongOpenHashSet();
            int stumpTops = 0, ends = 0, lyingBlocks = 0;
            for (int i = 0; i < p.size(); i++) {
                if (!(p.states()[i].getBlock() instanceof com.antcolonies.savanna.block.AcaciaTrunkBlock)) {
                    continue;
                }
                long k = BlockPos.asLong(p.xs()[i], p.ys()[i], p.zs()[i]);
                wood.add(k);
                boolean fixed = p.lying().slice()[i] == TreePlacer.FIXED;
                if (fixed) {
                    stump.add(k);
                } else {
                    lyingBlocks++;
                    assertTrue(laid[i] != null && laid[i].lying(), kind + ": a block of its log is laid with nothing");
                }
                if (laid[i] != null && laid[i].faces() != 0) {
                    at.put(k, laid[i]);
                    // kept through a save and a load as it is (lying or standing)
                    assertEquals(laid[i].rings(), AcaciaTrunkBlockEntity.Rings.load(laid[i].rings().save()), kind + ": rings changed by a save");
                    if (fixed) {
                        stumpTops++;
                    } else {
                        ends++;
                        assertTrue(laid[i].rings().lying(), kind + ": a broken end's rings stand up");
                    }
                }
            }
            assertTrue(stumpTops > 0, kind + ": its stump's top did not break");
            String name = kind + "_" + form + "_fallen";
            int[] wooden = new int[2];
            // the stump's top from above
            write(out, name + "_stump_top", view(wood, at, stump, true, new double[] { 0, -1, 0 }, umbrella, bark, wooden));
            // each lying piece's broken end, looked at from beyond it
            for (int j = 0; j < f.lying().size(); j++) {
                AcaciaTree.Piece pc = f.lying().get(j);
                double[] u = TrunkRings.unit(new double[] { pc.bx() - pc.ax(), 0, pc.bz() - pc.az() });
                double[] look = pc.stub() ? TrunkRings.unit(new double[] { -u[0], -0.45, -u[2] }) : TrunkRings.unit(new double[] { u[0], -0.45, u[2] });
                write(out, name + (pc.stub() ? "_stub_" + j : "_log_foot"), view(wood, at, stump, false, look, umbrella, bark, wooden));
            }
            // the log sawn through its middle: the blocks left beyond the saw on the log's line, as TrunkCuts.lying takes it
            // from the nearest broken end
            AcaciaTree.Piece log = f.lying().get(0);
            double mx = (log.ax() + log.bx()) / 2 + 0.5, mz = (log.az() + log.bz()) / 2 + 0.5;
            LyingWood.Line line = null;
            for (var e : at.long2ObjectEntrySet()) {
                if (e.getValue().rings().lying()) {
                    LyingWood.Line l = LyingWood.Line.of(e.getValue().rings(), BlockPos.getX(e.getLongKey()), BlockPos.getY(e.getLongKey()),
                            BlockPos.getZ(e.getLongKey()));
                    if (line == null || l.reach(mx, 0.5, mz) < line.reach(mx, 0.5, mz)) {
                        line = l;
                    }
                }
            }
            double[] lu = TrunkRings.unit(new double[] { log.bx() - log.ax(), 0, log.bz() - log.az() });
            it.unimi.dsi.fastutil.longs.LongOpenHashSet left = new it.unimi.dsi.fastutil.longs.LongOpenHashSet();
            for (long k : wood) {
                double h = (BlockPos.getX(k) + 0.5 - mx) * lu[0] + (BlockPos.getZ(k) + 0.5 - mz) * lu[2];
                if (stump.contains(k) || h > 0) {
                    left.add(k);
                }
            }
            it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap<AcaciaTrunkBlockEntity.Laid> sawn = new it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap<>();
            int sawnBlocks = 0;
            for (long k : left) {
                if (stump.contains(k)) {
                    continue;
                }
                int faces = 0;
                for (net.minecraft.core.Direction d : net.minecraft.core.Direction.values()) {
                    long o = BlockPos.offset(k, d);
                    if (wood.contains(o) && !left.contains(o)) {
                        faces |= 1 << d.get3DDataValue();
                    }
                }
                if (faces != 0) {
                    int x = BlockPos.getX(k), y = BlockPos.getY(k), z = BlockPos.getZ(k);
                    sawn.put(k, new AcaciaTrunkBlockEntity.Laid(faces, line.rings(x, y, z, LyingWood.box(wood, x, y, z)), true));
                    sawnBlocks++;
                }
            }
            assertTrue(sawnBlocks >= 2, kind + ": the saw cut only " + sawnBlocks + " blocks");
            write(out, name + "_sawn", view(left, sawn, stump, false, TrunkRings.unit(new double[] { lu[0], -0.35, lu[2] }), umbrella, bark, wooden));
            report.append(String.format("%-22s %d lying blocks, %d broken ends, %d stump top blocks; the log's rings %d, its line %s; "
                    + "%d cut sides drawn, the least wood on one %d of 256 pixels%n", name, lyingBlocks, ends, stumpTops, line.count(),
                    java.util.Arrays.toString(new double[] { r2(line.ux()), r2(line.uy()), r2(line.uz()) }), wooden[0], wooden[1]));
            assertTrue(ends >= 3, kind + ": only " + ends + " broken end blocks on its log and stubs");
        }
        Files.writeString(out.resolve("fallen_report.txt"), report.toString(), StandardCharsets.UTF_8);
    }

    /**
     * Step 3: the dead logs of new land (a giant limb under an old umbrella thorn, {@code Litter.underTree}) are laid with
     * rings lying along them and their end toward the tree broken (umbrella and camel thorns by turns, each with its own
     * trunk's radius, as new land lays them): for the first 40 seeds that drop a limb, every block of
     * a limb is laid lying, a broken side faces back toward the tree's foot, and the rings' way runs along the limb.
     */
    @Test
    void deadLogsOfNewLandBreakTowardTheirTree() {
        int limbs = 0;
        for (long seed = 1; seed < 4000 && limbs < 40; seed++) {
            boolean umbrella = seed % 2 == 0;
            String kind = umbrella ? "umbrella_thorn_v2" : "camel_thorn_v2";
            // as new land lays it: the kind's own trunk radius (GiantTreePiece.litter)
            com.antcolonies.savanna.tree.TreeVoxels v = com.antcolonies.savanna.tree.Litter.underTree(seed, 1.25, 12,
                    TreePlacer.kind(kind).trunk().radius(), false);
            TreePlacer.Placed p = TreePlacer.litter(v, kind);
            int wood = 0, laidEnds = 0;
            double toward = 0;
            for (int i = 0; i < p.size(); i++) {
                if (!(p.states()[i].getBlock() instanceof com.antcolonies.savanna.block.AcaciaTrunkBlock)) {
                    continue;
                }
                wood++;
                AcaciaTrunkBlockEntity.Laid l = p.laidAt(i);
                if (l == null) {
                    StringBuilder all = new StringBuilder();
                    for (int j = 0; j < p.size(); j++) {
                        if (p.states()[j].getBlock() instanceof com.antcolonies.savanna.block.AcaciaTrunkBlock) {
                            all.append(p.xs()[j]).append(',').append(p.ys()[j]).append(',').append(p.zs()[j]).append(p.laidAt(j) == null ? "-" : "+").append(' ');
                        }
                    }
                    org.junit.jupiter.api.Assertions.fail("seed " + seed + ": a block of a dead log is laid with nothing (+ laid, - not): " + all);
                }
                if (l.faces() == 0) {
                    continue;
                }
                laidEnds++;
                assertTrue(l.rings().lying(), "seed " + seed + ": a dead log's broken end has standing rings");
                for (net.minecraft.core.Direction d : net.minecraft.core.Direction.values()) {
                    if ((l.faces() >> d.get3DDataValue() & 1) != 0) {
                        // the side's way against the way back to the foot
                        toward += -(d.getStepX() * (p.xs()[i] + 0.5) + d.getStepZ() * (p.zs()[i] + 0.5)) / Math.hypot(p.xs()[i] + 0.5, p.zs()[i] + 0.5);
                    }
                }
            }
            if (wood < 3) {
                continue;
            }
            limbs++;
            assertTrue(laidEnds > 0, "seed " + seed + ": a fallen limb of " + wood + " blocks has no broken end");
            assertTrue(toward > 0, "seed " + seed + ": a fallen limb broke at its end away from the tree");
        }
        assertTrue(limbs >= 20, "only " + limbs + " fallen limbs in 4000 seeds");
    }

    private static double r2(double v) {
        return Math.round(v * 100) / 100.0;
    }

    private static void write(Path out, String name, BufferedImage img) throws java.io.IOException {
        ImageIO.write(img, "png", out.resolve(name + ".png").toFile());
    }

    /**
     * The wood seen along {@code look} (looking down it), 24 px a block: every side facing the camera, a laid (cut) side
     * drawn by {@link TrunkRings#face} (dead, weathered), any other side bark; the stump left out unless {@code withStump}.
     * {@code wooden}: the cut sides drawn and the fewest wood pixels one showed (every one must show wood: an edge
     * block's shows the bark round it too).
     */
    private static BufferedImage view(it.unimi.dsi.fastutil.longs.LongOpenHashSet wood,
            it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap<AcaciaTrunkBlockEntity.Laid> laid, it.unimi.dsi.fastutil.longs.LongOpenHashSet stump,
            boolean withStump, double[] look, boolean umbrella, BufferedImage bark, int[] wooden) {
        double[] v = TrunkRings.unit(look);
        double[] e1 = TrunkRings.unit(Math.abs(v[1]) > 0.9 ? new double[] { 1, 0, 0 } : TrunkRings.cross(v, new double[] { 0, 1, 0 }));
        double[] e2 = TrunkRings.cross(e1, v);
        if (Math.abs(v[1]) > 0.9) {
            e2 = new double[] { 0, 0, 1 };
        }
        final int S = 24;
        java.util.List<double[]> pts = new java.util.ArrayList<>();   // x, y, depth, colour
        for (long k : wood) {
            if (!withStump && stump.contains(k)) {
                continue;
            }
            int x = BlockPos.getX(k), y = BlockPos.getY(k), z = BlockPos.getZ(k);
            AcaciaTrunkBlockEntity.Laid l = laid.get(k);
            for (int dir = 0; dir < 6; dir++) {
                int[] n = TrunkRings.NORMAL[dir];
                if (n[0] * v[0] + n[1] * v[1] + n[2] * v[2] >= -0.05 || wood.contains(BlockPos.asLong(x + n[0], y + n[1], z + n[2]))
                        && (withStump || !stump.contains(BlockPos.asLong(x + n[0], y + n[1], z + n[2])))) {
                    continue;
                }
                boolean cut = l != null && (l.faces() >> dir & 1) != 0;
                int[] px = cut ? TrunkRings.face(dir, x, y, z, l.rings(), umbrella, true, false, true) : null;
                if (cut) {
                    int w = 0;
                    for (int c : px) {
                        w += c == TrunkRings.BARK ? 0 : 1;
                    }
                    assertTrue(w > 0, "a broken side at " + x + " " + y + " " + z + " shows no wood");
                    wooden[0]++;
                    wooden[1] = wooden[0] == 1 ? w : Math.min(wooden[1], w);
                }
                for (int pv = 0; pv < 16; pv++) {
                    for (int pu = 0; pu < 16; pu++) {
                        double[] q = TrunkRings.point(dir, (pu + 0.5) / 16, (pv + 0.5) / 16);
                        double wx = x + q[0], wy = y + q[1], wz = z + q[2];
                        int c = cut && px[pv * 16 + pu] != TrunkRings.BARK ? 0xFF000000 | px[pv * 16 + pu] : bark.getRGB(pu, pv);
                        if (!cut) {
                            // the bark shaded by how it faces the camera, so the shape reads
                            double sh = 0.55 + 0.45 * -(n[0] * v[0] + n[1] * v[1] + n[2] * v[2]);
                            c = 0xFF000000 | (int) (((c >> 16) & 255) * sh) << 16 | (int) (((c >> 8) & 255) * sh) << 8 | (int) ((c & 255) * sh);
                        }
                        pts.add(new double[] { wx * e1[0] + wy * e1[1] + wz * e1[2], -(wx * e2[0] + wy * e2[1] + wz * e2[2]),
                                wx * v[0] + wy * v[1] + wz * v[2], c });
                    }
                }
            }
        }
        double minA = Double.MAX_VALUE, maxA = -Double.MAX_VALUE, minB = Double.MAX_VALUE, maxB = -Double.MAX_VALUE;
        for (double[] q : pts) {
            minA = Math.min(minA, q[0]);
            maxA = Math.max(maxA, q[0]);
            minB = Math.min(minB, q[1]);
            maxB = Math.max(maxB, q[1]);
        }
        int w = (int) Math.ceil((maxA - minA) * S) + 4, h = (int) Math.ceil((maxB - minB) * S) + 4;
        BufferedImage img = new BufferedImage(Math.max(1, w), Math.max(1, h), BufferedImage.TYPE_INT_ARGB);
        double[] depth = new double[img.getWidth() * img.getHeight()];
        java.util.Arrays.fill(depth, Double.MAX_VALUE);
        for (double[] q : pts) {
            int cx = (int) ((q[0] - minA) * S) + 2, cy = (int) ((q[1] - minB) * S) + 2;
            for (int dy = -1; dy <= 1; dy++) {
                for (int dx = -1; dx <= 1; dx++) {
                    int px = cx + dx, py = cy + dy;
                    if (px < 0 || py < 0 || px >= img.getWidth() || py >= img.getHeight()) {
                        continue;
                    }
                    int idx = py * img.getWidth() + px;
                    double d = q[2] + (dx == 0 && dy == 0 ? 0 : 0.02);
                    if (d < depth[idx]) {
                        depth[idx] = d;
                        img.setRGB(px, py, (int) (long) q[3]);
                    }
                }
            }
        }
        return img;
    }

    private static int sides;

    /** The trunk sawn through {@link #SAW} blocks up (lower if it is shorter): the tops of its blocks there. */
    private static BufferedImage sawn(TrunkCuts.Shape s, double heart, boolean umbrella, boolean dead, boolean charred, BufferedImage bark,
            int[] counts, int[] rects) {
        int y = SAW - 1;   // as the preview: everything from SAW up gone, the tops of the blocks under it
        int minX = Integer.MAX_VALUE, maxX = Integer.MIN_VALUE, minZ = Integer.MAX_VALUE, maxZ = Integer.MIN_VALUE;
        for (long k : s.trunk()) {
            if (BlockPos.getY(k) == y) {
                minX = Math.min(minX, BlockPos.getX(k));
                maxX = Math.max(maxX, BlockPos.getX(k));
                minZ = Math.min(minZ, BlockPos.getZ(k));
                maxZ = Math.max(maxZ, BlockPos.getZ(k));
            }
        }
        if (minX > maxX) {
            return null;
        }
        BufferedImage img = new BufferedImage((maxX - minX + 1) * 16, (maxZ - minZ + 1) * 16, BufferedImage.TYPE_INT_ARGB);
        TrunkRings.Palette pal = TrunkRings.palette(umbrella);
        for (long k : s.trunk()) {
            if (BlockPos.getY(k) != y) {
                continue;
            }
            int x = BlockPos.getX(k), z = BlockPos.getZ(k);
            AcaciaTrunkBlockEntity.Rings r = TrunkCuts.rings(s.axis(), s.count(), heart, x, y, z, slice(s, x, y, z));
            int[] px = TrunkRings.face(1, x, y, z, r, umbrella, dead, charred, false);
            count(px, rects);
            for (int v = 0; v < 16; v++) {
                for (int u = 0; u < 16; u++) {
                    int c = px[v * 16 + u];
                    img.setRGB((x - minX) * 16 + u, (z - minZ) * 16 + v, c == TrunkRings.BARK ? bark.getRGB(u, v) : 0xFF000000 | c);
                    if (counts == null) {
                        continue;
                    }
                    // the cut's edge: a pixel on a block side with no trunk beyond it
                    boolean edge = u == 0 && !s.trunk().contains(BlockPos.asLong(x - 1, y, z)) || u == 15 && !s.trunk().contains(BlockPos.asLong(x + 1, y, z))
                            || v == 0 && !s.trunk().contains(BlockPos.asLong(x, y, z - 1)) || v == 15 && !s.trunk().contains(BlockPos.asLong(x, y, z + 1));
                    if (edge && c != TrunkRings.BARK) {
                        counts[2]++;
                    }
                    if (c != TrunkRings.BARK) {
                        counts[1]++;
                        int near = nearest(c, pal);
                        counts[0] += near == pal.heart() || near == pal.heartLate() ? 1 : 0;
                    }
                }
            }
            if (counts != null) {
                counts[3]++;
            }
        }
        return img;
    }

    /**
     * The trunk split along its middle, seen from the east: the east side of every block in the column of blocks
     * through its foot's middle line (those east of it gone), every height.
     */
    private static BufferedImage split(TrunkCuts.Shape s, double heart, boolean umbrella, boolean dead, boolean charred, BufferedImage bark,
            int[] rects) {
        int x0 = (int) Math.floor(s.axis()[0][0]);
        int minZ = Integer.MAX_VALUE, maxZ = Integer.MIN_VALUE, maxY = Integer.MIN_VALUE;
        for (long k : s.trunk()) {
            if (BlockPos.getX(k) == x0) {
                minZ = Math.min(minZ, BlockPos.getZ(k));
                maxZ = Math.max(maxZ, BlockPos.getZ(k));
                maxY = Math.max(maxY, BlockPos.getY(k));
            }
        }
        if (minZ > maxZ) {
            return null;
        }
        BufferedImage img = new BufferedImage((maxZ - minZ + 1) * 16, (maxY + 1) * 16, BufferedImage.TYPE_INT_ARGB);
        for (long k : s.trunk()) {
            int x = BlockPos.getX(k), y = BlockPos.getY(k), z = BlockPos.getZ(k);
            if (x != x0 || y < 0) {
                continue;
            }
            AcaciaTrunkBlockEntity.Rings r = TrunkCuts.rings(s.axis(), s.count(), heart, x, y, z, slice(s, x, y, z));
            int[] px = TrunkRings.face(5, x, y, z, r, umbrella, dead, charred, false);
            count(px, rects);
            for (int v = 0; v < 16; v++) {
                for (int u = 0; u < 16; u++) {
                    int c = px[v * 16 + u];
                    // the east side seen from the east: u runs toward the north (smaller z), v down
                    img.setRGB((maxZ - z) * 16 + u, (maxY - y) * 16 + v, c == TrunkRings.BARK ? bark.getRGB(u, v) : 0xFF000000 | c);
                }
            }
        }
        return img;
    }

    private static void count(int[] px, int[] rects) {
        int n = TrunkRings.rects(px).size();
        rects[0] = Math.max(rects[0], n);
        rects[1] += n;
        sides++;
    }

    /** The slice of the trunk at {@code y} round block {@code x, z}, as the block entity keeps it. */
    private static long[] slice(TrunkCuts.Shape s, int x, int y, int z) {
        return AcaciaTrunkBlockEntity.Rings.mask((dx, dz) -> s.trunk().contains(BlockPos.asLong(x + dx, y, z + dz)));
    }

    /** The palette colour a shaded pixel is nearest. */
    private static int nearest(int c, TrunkRings.Palette p) {
        int best = 0;
        double bd = Double.MAX_VALUE;
        for (int q : List.of(p.sap(), p.sapLate(), p.heart(), p.heartLate(), p.pith(), p.inner())) {
            double d = Math.pow(((c >> 16) & 255) - ((q >> 16) & 255), 2) + Math.pow(((c >> 8) & 255) - ((q >> 8) & 255), 2)
                    + Math.pow((c & 255) - (q & 255), 2);
            if (d < bd) {
                bd = d;
                best = q;
            }
        }
        return best;
    }

    private static BufferedImage scale(BufferedImage img) {
        BufferedImage big = new BufferedImage(img.getWidth() * SCALE, img.getHeight() * SCALE, BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < big.getHeight(); y++) {
            for (int x = 0; x < big.getWidth(); x++) {
                big.setRGB(x, y, img.getRGB(x / SCALE, y / SCALE));
            }
        }
        return big;
    }

    /** The repository's top folder (the tests run in a folder under the build). */
    private static Path root() {
        Path p = Path.of("").toAbsolutePath();
        while (p != null && !Files.exists(p.resolve("settings.gradle"))) {
            p = p.getParent();
        }
        return p;
    }
}
