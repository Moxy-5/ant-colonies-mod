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
