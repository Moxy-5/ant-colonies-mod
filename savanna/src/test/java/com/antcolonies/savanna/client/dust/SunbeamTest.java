package com.antcolonies.savanna.client.dust;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;

import javax.imageio.ImageIO;

import org.junit.jupiter.api.Test;

import net.minecraft.util.Mth;

/**
 * Offline verification of the volumetric cave sunbeam & moonbeam system ({@link Sunbeam} and {@link CaveBeamVolume}):
 * day/night colour & tilt transitions, smooth weather attenuation, unified skylight detection (1×1 grotto crack up to
 * 5×5 cavern sinkhole dome), rejection of open plains/overhangs/wood roofs/pits, strict zero-clip air carving across
 * morning, noon, afternoon and midnight, mote air containment, and a visual check sheet at {@code references/rocky_steppe/sunbeam_check.png}.
 */
class SunbeamTest {
    private static final long SIX = 0, EIGHT = 2000, TEN = 4000, NOON = 6000, TWO = 8000, FOUR_HALF = 10500, MIDNIGHT = 18000;

    @Test
    void itShinesByDayWarmsAtDuskAndGlowsSilverBlueAtNight() {
        assertEquals(0, Sunbeam.sun(NOON), 1e-6, "sun overhead at noon");
        assertEquals(0, Sunbeam.moon(MIDNIGHT), 1e-6, "moon overhead at midnight");
        assertTrue(Sunbeam.sun(EIGHT) < 0 && Sunbeam.sun(TWO) > 0, "east in morning, west in afternoon");
        assertEquals(1, Sunbeam.strength(NOON), 1e-9);
        assertEquals(1, Sunbeam.strength(TEN), 1e-9);
        assertEquals(0, Sunbeam.strength(MIDNIGHT), 1e-9, "sun off at midnight");
        assertTrue(Sunbeam.strength(FOUR_HALF) > 0.1 && Sunbeam.strength(FOUR_HALF) < 1, "soft afternoon fade: " + Sunbeam.strength(FOUR_HALF));

        // Clear night silver-blue moonbeam
        assertTrue(Sunbeam.isMoon(MIDNIGHT, 1.0F), "midnight is moonbeam");
        assertFalse(Sunbeam.isMoon(NOON, 1.0F), "noon is sunbeam");
        assertTrue(Sunbeam.moonStrength(MIDNIGHT, 1.0F) > 0.99, "full moon peak at midnight");
        assertTrue(Sunbeam.moonStrength(MIDNIGHT, 0.0F) > 0.5, "new moon still softly visible on clear night");
        assertTrue(Sunbeam.moonStrength(MIDNIGHT, 1.0F) > Sunbeam.moonStrength(MIDNIGHT, 0.0F), "full moon brighter than new moon");

        float[] dayC = new float[4], duskC = new float[4], moonC = new float[4], rainC = new float[4];
        Sunbeam.colour(NOON, 1.0F, 0, 0, dayC);
        Sunbeam.colour(FOUR_HALF, 1.0F, 0, 0, duskC);
        Sunbeam.colour(MIDNIGHT, 1.0F, 0, 0, moonC);
        Sunbeam.colour(NOON, 1.0F, 0.8, 0, rainC);
        assertTrue(duskC[2] < dayC[2], "late afternoon warms toward amber");
        assertTrue(moonC[2] > moonC[0] && moonC[3] > 0.05F && moonC[3] < dayC[3], "midnight is cool silver-blue and softer than midday");
        assertEquals(0.0F, rainC[3], 1e-5F, "heavy rain smoothly dims beam to zero");
        assertTrue(Sunbeam.weatherClear(0.3, 0) > 0.2 && Sunbeam.weatherClear(0.3, 0) < 0.8, "light rain attenuates smoothly");

        // Gentle sun tilt: morning -> west (-X), noon -> ~0, afternoon -> east (+X)
        double[] tMorn = new double[2], tNoon = new double[2], tAft = new double[2];
        Sunbeam.tilt(EIGHT, 1.0F, tMorn);
        Sunbeam.tilt(NOON, 1.0F, tNoon);
        Sunbeam.tilt(FOUR_HALF, 1.0F, tAft);
        assertTrue(tMorn[0] < -0.05 && tMorn[0] > -Sunbeam.MAX_TILT, "morning tilts gently west: " + tMorn[0]);
        assertEquals(0.0, tNoon[0], 1e-6, "noon straight on X");
        assertTrue(tAft[0] > 0.05 && tAft[0] <= Sunbeam.MAX_TILT, "afternoon tilts gently east: " + tAft[0]);

        // Natural outward spread below ceiling throat
        assertTrue(Sunbeam.haloRadius(0.5, 5.0) > Sunbeam.coreRadius(0.5, 5.0), "outer halo wider than core");
        assertTrue(Sunbeam.haloRadius(0.5, 5.0) > 1.5, "1x1 grotto beam spreads naturally over 5 blocks");
        assertTrue(Sunbeam.coreRadius(0.5, 0.0) < 0.5, "core hugs inside throat");
    }

    @Test
    void legacyMotesStillStayInSingleColumn() {
        double[] m = new double[4];
        for (int k = 0; k < 100; k++) {
            double floor = 60 + k % 5, top = floor + 5 + k % 10;
            for (double s = 0; s < 30; s += 0.5) {
                for (int i = 0; i < Sunbeam.motes(top - floor); i++) {
                    Sunbeam.mote(i, k, s, floor, top, m);
                    assertTrue(Math.abs(m[0]) + Sunbeam.MOTE_REACH < 0.5 && Math.abs(m[2]) + Sunbeam.MOTE_REACH < 0.5);
                    assertTrue(m[1] - Sunbeam.MOTE_REACH >= floor + Sunbeam.FOOT - 1e-9 && m[1] + Sunbeam.MOTE_REACH <= top + 1e-9);
                }
            }
        }
    }

    // ---------------------------------------------------------------- offline voxel world for CaveBeamVolume

    private static final class BoxWorld implements CaveBeamVolume.World {
        final int minX, maxX, minY, maxY, minZ, maxZ;
        // 0 = air, 1 = cave rock, 2 = water, 3 = wood/leaves (not cave roof)
        final byte[][][] cells;

        BoxWorld(int half, int height) {
            this.minX = -half;
            this.maxX = half;
            this.minZ = -half;
            this.maxZ = half;
            this.minY = 0;
            this.maxY = height;
            this.cells = new byte[2 * half + 1][height + 1][2 * half + 1];
        }

        void set(int x, int y, int z, byte v) {
            if (x >= minX && x <= maxX && y >= minY && y <= maxY && z >= minZ && z <= maxZ) {
                cells[x - minX][y][z - minZ] = v;
            }
        }

        void fill(int x0, int y0, int z0, int x1, int y1, int z1, byte v) {
            for (int x = x0; x <= x1; x++) {
                for (int y = y0; y <= y1; y++) {
                    for (int z = z0; z <= z1; z++) {
                        set(x, y, z, v);
                    }
                }
            }
        }

        byte get(int x, int y, int z) {
            if (x < minX || x > maxX || z < minZ || z > maxZ || y < minY || y > maxY) {
                return y < minY ? (byte) 1 : (byte) 0;
            }
            return cells[x - minX][y][z - minZ];
        }

        @Override
        public boolean open(int x, int y, int z) {
            return get(x, y, z) == 0;
        }

        @Override
        public boolean caveRoof(int x, int y, int z) {
            return get(x, y, z) == 1;
        }

        @Override
        public boolean water(int x, int y, int z) {
            return get(x, y, z) == 2;
        }

        @Override
        public int surfaceY(int x, int z) {
            for (int y = maxY; y >= minY; y--) {
                byte b = get(x, y, z);
                if (b == 1 || b == 2) {
                    return y;
                }
            }
            return Integer.MIN_VALUE;
        }

        @Override
        public double surfaceTop(int x, int y, int z) {
            return get(x, y, z) == 2 ? y + 0.88 : y + 1.0;
        }

        @Override
        public boolean skyOpenAbove(int x, int y, int z) {
            for (int yy = y; yy <= maxY; yy++) {
                if (get(x, yy, z) != 0) {
                    return false;
                }
            }
            return true;
        }

        @Override
        public int minY() {
            return minY;
        }

        @Override
        public int maxY() {
            return maxY;
        }
    }

    @Test
    void grottoAndCavernSinkholesAreDetectedGroupedAndCarvedWithZeroClipping() {
        // 1. 1x1 Kopje Grotto crack opening into a 9x7 chamber with a sunken seep pool
        BoxWorld grotto = new BoxWorld(14, 24);
        grotto.fill(-14, 0, -14, 14, 15, 14, (byte) 1); // solid kopje
        grotto.fill(-4, 5, -3, 4, 10, 3, (byte) 0);     // vaulted grotto chamber (floor y=4, ceiling y=11)
        grotto.fill(-1, 4, -1, 1, 4, 1, (byte) 2);      // seep pool at y=4
        grotto.fill(0, 11, 0, 0, 15, 0, (byte) 0);      // 1x1 skylight shaft straight up

        CaveBeamVolume.Aperture gAp = CaveBeamVolume.findAperture(grotto, 0, 0);
        assertNotNull(gAp, "1x1 grotto skylight must be detected");
        assertEquals(1, gAp.area, "1x1 aperture area");
        assertTrue(gAp.throatBottom >= 10.5 && gAp.throatBottom <= 11.5, "ceiling lip at y=11: " + gAp.throatBottom);

        double[] tilt = new double[2];
        double[] mState = new double[4], mPos = new double[3];
        for (long time : new long[] {EIGHT, TEN, NOON, TWO, FOUR_HALF, MIDNIGHT}) {
            Sunbeam.tilt(time, 1.0F, tilt);
            CaveBeamVolume.Carved carved = CaveBeamVolume.carve(grotto, gAp, tilt[0], tilt[1]);
            assertNull(carved.verifyNoBlockClip(grotto), "zero block clipping at tick " + time);
            if (time == NOON || time == MIDNIGHT) {
                assertTrue(carved.poolWater, "overhead grotto beam lands directly on seep pool water");
            }
            // Verify beam actually spreads wider inside the chamber than inside the 1x1 rock throat
            double topSpan = carved.airRadius[0];
            double botSpan = carved.airRadius[(carved.rings - 1) * CaveBeamVolume.SEGS];
            assertTrue(botSpan > topSpan + 0.5, "grotto beam spreads inside chamber: top=" + topSpan + " bot=" + botSpan);
            // Verify drifting motes stay strictly inside open air
            for (double s = 0; s < 30; s += 1.5) {
                for (int m = 0; m < Sunbeam.motes(gAp.avgRadius, carved.topY - carved.botY); m++) {
                    Sunbeam.volumeMote(m, gAp.seed, s, mState);
                    carved.sampleMote(mState[0], mState[1], mState[2], mPos);
                    assertTrue(grotto.open(Mth.floor(mPos[0]), Mth.floor(mPos[1]), Mth.floor(mPos[2])), "mote strictly in open air");
                }
            }
        }

        // 2. 5x5 Kopje Cavern Sinkhole Dome (14 blocks tall) with an internal stone pillar near the wall
        BoxWorld cavern = new BoxWorld(16, 30);
        cavern.fill(-16, 0, -16, 16, 22, 16, (byte) 1); // underground rock
        cavern.fill(-9, 4, -9, 9, 17, 9, (byte) 0);     // huge cavern dome (floor y=3, ceiling y=18)
        cavern.fill(-2, 18, -2, 2, 22, 2, (byte) 0);    // 5x5 sinkhole open to the sky!
        cavern.fill(3, 4, 0, 3, 17, 0, (byte) 1);       // internal rock pillar the spreading beam must wrap around without clipping!

        CaveBeamVolume.Aperture cAp1 = CaveBeamVolume.findAperture(cavern, 0, 0);
        CaveBeamVolume.Aperture cAp2 = CaveBeamVolume.findAperture(cavern, -2, 2);
        assertNotNull(cAp1, "5x5 cavern sinkhole detected from center");
        assertNotNull(cAp2, "5x5 cavern sinkhole detected from corner");
        assertEquals(cAp1.key, cAp2.key, "all 25 sinkhole columns unify into ONE canonical skylight");
        assertEquals(25, cAp1.area, "unified 5x5 sinkhole area");

        for (long time : new long[] {EIGHT, NOON, FOUR_HALF, MIDNIGHT}) {
            Sunbeam.tilt(time, 1.0F, tilt);
            CaveBeamVolume.Carved carved = CaveBeamVolume.carve(cavern, cAp1, tilt[0], tilt[1]);
            assertNull(carved.verifyNoBlockClip(cavern), "zero block clipping around cavern pillar at tick " + time);
        }
    }

    @Test
    void openPlainsOverhangsWoodRoofsAndDeadEndPitsAreRejected() {
        // Open flat plain
        BoxWorld plain = new BoxWorld(12, 16);
        plain.fill(-12, 0, -12, 12, 5, 12, (byte) 1);
        assertNull(CaveBeamVolume.findAperture(plain, 0, 0), "open plain rejected");

        // Overhang nose beside open plain
        BoxWorld overhang = new BoxWorld(12, 16);
        overhang.fill(-12, 0, -12, 12, 5, 12, (byte) 1);
        overhang.fill(-6, 9, -6, -1, 12, 6, (byte) 1); // rock roof only on west side
        assertNull(CaveBeamVolume.findAperture(overhang, 0, 0), "open overhang nose rejected");

        // Wooden house roof (material 3, not cave rock)
        BoxWorld house = new BoxWorld(10, 16);
        house.fill(-10, 0, -10, 10, 4, 10, (byte) 1);
        house.fill(-4, 9, -4, 4, 9, 4, (byte) 3); // wooden ceiling
        house.set(0, 9, 0, (byte) 0);             // 1x1 hole in wooden roof
        assertNull(CaveBeamVolume.findAperture(house, 0, 0), "wooden roof rejected");

        // 1x1 vertical dead-end pit in solid rock with NO cave chamber around it
        BoxWorld pit = new BoxWorld(10, 16);
        pit.fill(-10, 0, -10, 10, 12, 10, (byte) 1);
        pit.fill(0, 5, 0, 0, 12, 0, (byte) 0);
        assertNull(CaveBeamVolume.findAperture(pit, 0, 0), "1x1 pit with no cave room rejected");
    }

    // ---------------------------------------------------------------- visual check sheet

    private static final int PX = 24, W = 13 * PX, H = 14 * PX;
    private static final double LEFT = -6, BOTTOM = 62, FLOOR = 64, ROOF = 69, ROCK = 74;

    @Test
    void aPictureOfSpreadingVolumetricBeamsAcrossDayAndNight() throws IOException {
        String[] names = {"8:00 (Morning)", "Noon (Midday)", "16:30 (Golden)", "Midnight (Moon)"};
        long[] times = {EIGHT, NOON, FOUR_HALF, MIDNIGHT};
        BufferedImage sheet = new BufferedImage(W * names.length, H + 26, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = sheet.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 14));
        for (int p = 0; p < names.length; p++) {
            g.drawImage(renderPanel(times[p]), p * W, 26, null);
            g.setColor(Color.WHITE);
            g.drawString(names[p], p * W + 8, 18);
        }
        g.dispose();
        Path out = root().resolve("references/rocky_steppe/sunbeam_check.png");
        Files.createDirectories(out.getParent());
        ImageIO.write(sheet, "png", out.toFile());
        System.out.println("wrote " + out);
    }

    private static BufferedImage renderPanel(long day) {
        BufferedImage img = new BufferedImage(W, H, BufferedImage.TYPE_INT_RGB);
        boolean night = Sunbeam.isMoon(day, 1.0F);
        float[] rgba = new float[4], moteCol = new float[3];
        Sunbeam.colour(day, 1.0F, 0.0, 0.0, rgba);
        Sunbeam.moteColour(day, 1.0F, moteCol);
        double[] tilt = new double[2];
        Sunbeam.tilt(day, 1.0F, tilt);

        double topY = ROOF + 1.8, botY = FLOOR;
        double span = topY - botY;
        double cx0 = 0.5;

        for (int py = 0; py < H; py++) {
            for (int px = 0; px < W; px++) {
                double x = LEFT + (px + 0.5) / PX, y = BOTTOM + (H - py - 0.5) / PX;
                double[] c = caveBg(x, y, night);
                boolean inAir = (y >= FLOOR && y < ROOF && x >= -5 && x < 6) || (y >= ROOF && y < ROCK && x >= 0 && x < 1);
                if (inAir && y <= topY) {
                    double vFrac = (topY - y) / span;
                    double drop = Math.max(0.0, ROOF - y);
                    double spineX = Math.max(-4.5, Math.min(5.5, cx0 + tilt[0] * drop));
                    double maxR = y >= ROOF ? 0.44 : Math.min(5.4 - spineX, spineX + 4.9);
                    double rCore = Math.min(Sunbeam.coreRadius(0.45, drop), maxR);
                    double rHalo = Math.min(Sunbeam.haloRadius(0.45, drop), maxR);
                    double dx = Math.abs(x - spineX);
                    double topRamp = Sunbeam.smooth(0.0, 0.18, vFrac);
                    double botRamp = 1.0 - Sunbeam.smooth(0.76, 1.0, vFrac);
                    double depthEase = 1.0 - 0.34 * vFrac;

                    // Additive Outer Halo with Fresnel-like cosine profile
                    if (dx < rHalo) {
                        double ndotv = Math.sqrt(Math.max(0, 1.0 - (dx / rHalo) * (dx / rHalo)));
                        double aHalo = rgba[3] * 0.48 * topRamp * (1.0 - Sunbeam.smooth(0.82, 1.0, vFrac)) * depthEase * Math.pow(ndotv, 1.85);
                        addLight(c, rgba, aHalo);
                    }
                    // Additive Inner Core
                    if (dx < rCore) {
                        double ndotv = Math.sqrt(Math.max(0, 1.0 - (dx / rCore) * (dx / rCore)));
                        double aCore = rgba[3] * 0.88 * topRamp * botRamp * depthEase * Math.pow(ndotv, 1.45);
                        addLight(c, rgba, aCore);
                    }
                }
                // Soft floor light bloom
                if (y >= FLOOR - 0.25 && y <= FLOOR + 0.35 && x >= -5 && x < 6) {
                    double spineBot = cx0 + tilt[0] * (ROOF - FLOOR);
                    double rPool = Sunbeam.haloRadius(0.45, ROOF - FLOOR);
                    double dx = Math.abs(x - spineBot);
                    if (dx < rPool) {
                        double radial = 1.0 - Sunbeam.smooth(0.0, rPool, dx);
                        double vert = 1.0 - Math.abs(y - FLOOR) / 0.35;
                        addLight(c, rgba, rgba[3] * 0.65 * radial * Math.max(0, vert));
                    }
                }
                img.setRGB(px, py, rgb(c));
            }
        }

        // Drifting volumetric motes
        double[] ms = new double[4];
        double str = Sunbeam.activeStrength(day, 1.0F, 0, 0);
        for (int m = 0; m < 12; m++) {
            Sunbeam.volumeMote(m, 5, 4.2, ms);
            double my = Mth.lerp(ms[0], topY, botY + 0.2);
            double drop = Math.max(0.0, ROOF - my);
            double rMax = my >= ROOF ? 0.35 : Sunbeam.haloRadius(0.45, drop) * 0.8;
            double mx = cx0 + tilt[0] * drop + Math.cos(ms[1]) * rMax * ms[2];
            double a = Sunbeam.MOTE_ALPHA * ms[3] * str;
            int px = (int) ((mx - LEFT) * PX), py = (int) (H - (my - BOTTOM) * PX);
            for (int ox = -2; ox <= 2; ox++) {
                for (int oy = -2; oy <= 2; oy++) {
                    double d = Math.hypot(ox, oy);
                    if (d <= 2.1 && px + ox >= 0 && px + ox < W && py + oy >= 0 && py + oy < H) {
                        Color was = new Color(img.getRGB(px + ox, py + oy));
                        double[] c = {was.getRed() / 255.0, was.getGreen() / 255.0, was.getBlue() / 255.0};
                        addLight(c, moteCol, a * Math.max(0, 1.0 - d / 2.2));
                        img.setRGB(px + ox, py + oy, rgb(c));
                    }
                }
            }
        }
        return img;
    }

    private static void addLight(double[] c, float[] rgb, double a) {
        for (int i = 0; i < 3; i++) {
            c[i] = Math.min(1.0, c[i] + rgb[i] * a);
        }
    }

    private static double[] caveBg(double x, double y, boolean night) {
        boolean shaft = x >= 0 && x < 1;
        if (y >= ROCK) {
            return night ? new double[] {0.07, 0.10, 0.18} : new double[] {0.50, 0.70, 0.92};
        }
        if (y >= ROOF && !shaft || x < -5 || x >= 6) {
            return night ? new double[] {0.20, 0.21, 0.24} : new double[] {0.40, 0.38, 0.35};
        }
        if (y < FLOOR) {
            double lit = shaft ? (night ? 0.30 : 0.65) : (night ? 0.12 : 0.22);
            return new double[] {0.42 * lit, 0.34 * lit, 0.26 * lit};
        }
        double dim = night ? 0.06 : 0.11;
        return new double[] {dim, dim * 0.96, dim * 0.92};
    }

    private static int rgb(double[] c) {
        return (int) Math.round(Math.min(1, c[0]) * 255) << 16
                | (int) Math.round(Math.min(1, c[1]) * 255) << 8
                | (int) Math.round(Math.min(1, c[2]) * 255);
    }

    private static Path root() {
        Path root = Path.of("").toAbsolutePath();
        while (!Files.exists(root.resolve("settings.gradle"))) {
            root = root.getParent();
        }
        return root;
    }
}
