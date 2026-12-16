package com.antcolonies.savanna.client.dust;

import static org.junit.jupiter.api.Assertions.assertEquals;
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

/**
 * A grotto's sunbeam ({@link Sunbeam}): straight down its own block column and inside it, specks and all (the user: "it goes straight down with the
 * block", so it never shows in a block); strong while the sun is high, gone at night, warm as it gets low; and a picture of it beside Neon's (its grotto
 * page's part 5: leaning, tapering, hard edges) in one grotto with a skylight, from the front, at five hours: {@code references/rocky_steppe/sunbeam_check.png}.
 */
class SunbeamTest {
    private static final long SIX = 0, EIGHT = 2000, TEN = 4000, NOON = 6000, TWO = 8000, HALF_FOUR = 10500, MIDNIGHT = 18000;

    @Test
    void itStaysInItsOwnColumn() {
        assertTrue(Sunbeam.HALF < 0.5, "its ribbons inside its block");
        double[] m = new double[4];
        for (int k = 0; k < 500; k++) {
            double floor = 60 + k % 7 - (k % 3) * 0.12, top = Math.ceil(floor) + 2 + k % 20; // (on dry ground and on a pool's surface)
            for (double s = 0; s < 60; s += 0.37) {
                for (int i = 0; i < Sunbeam.motes(top - floor); i++) {
                    Sunbeam.mote(i, k, s, floor, top, m);
                    assertTrue(Math.abs(m[0]) + Sunbeam.MOTE_REACH < 0.5 && Math.abs(m[2]) + Sunbeam.MOTE_REACH < 0.5, "a speck inside its column");
                    assertTrue(m[1] - Sunbeam.MOTE_REACH >= floor + Sunbeam.FOOT - 1e-9 && m[1] + Sunbeam.MOTE_REACH <= top + 1e-9, "a speck inside its height");
                    assertTrue(m[3] >= 0 && m[3] <= 1);
                }
            }
        }
    }

    @Test
    void itShinesByDayAndWarmsAsTheSunGoesDown() {
        assertEquals(0, Sunbeam.sun(NOON), 1e-6, "the sun stands overhead at noon");
        assertTrue(Sunbeam.sun(EIGHT) < 0 && Sunbeam.sun(TWO) > 0, "east in the morning, west in the afternoon");
        assertEquals(1, Sunbeam.strength(NOON), 1e-9);
        assertEquals(1, Sunbeam.strength(TEN), 1e-9, "full at 10:00");
        assertEquals(0, Sunbeam.strength(MIDNIGHT), 1e-9, "none at night");
        assertEquals(0, Sunbeam.strength(SIX), 1e-9, "none as the sun rises");
        assertTrue(Sunbeam.strength(HALF_FOUR) > 0 && Sunbeam.strength(HALF_FOUR) < 1, "fading in the late afternoon: " + Sunbeam.strength(HALF_FOUR));
        assertEquals(0, Sunbeam.warmth(NOON), 1e-9);
        assertTrue(Sunbeam.warmth(HALF_FOUR) > 0.8, "warm in the late afternoon");
        assertEquals(8, Sunbeam.motes(5.35), "Neon's 8 specks to its beam");
        for (long t = 0; t < 13000; t += 500) {
            System.out.printf(Locale.ROOT, "%5.2f h: sun %6.1f deg, strength %.2f, warmth %.2f%n", 6 + t / 1000.0, Sunbeam.sun(t), Sunbeam.strength(t), Sunbeam.warmth(t));
        }
    }

    // ---------------------------------------------------------------- the picture

    /** Blocks to a picture's pixel, and the grotto: floor 64, vault to 69, rock to 74, a skylight over x 0 to 1. */
    private static final int PX = 24, W = 11 * PX, H = 13 * PX;
    private static final double LEFT = -5, BOTTOM = 62, FLOOR = 64, ROOF = 69, ROCK = 74;

    @Test
    void aPictureBesideNeons() throws IOException {
        BufferedImage ribbon = ImageIO.read(root().resolve("savanna/src/main/resources/assets/antcolonies/textures/particle/kopje_sunbeam.png").toFile());
        String[] names = {"Neon's page", "8:00", "10:00", "noon", "14:00", "16:30"};
        long[] times = {-1, EIGHT, TEN, NOON, TWO, HALF_FOUR};
        BufferedImage sheet = new BufferedImage(W * names.length, H + 24, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = sheet.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 14));
        for (int p = 0; p < names.length; p++) {
            g.drawImage(panel(times[p], ribbon), p * W, 24, null);
            g.setColor(Color.WHITE);
            g.drawString(names[p], p * W + 8, 17);
        }
        g.dispose();
        Path out = root().resolve("references/rocky_steppe/sunbeam_check.png");
        Files.createDirectories(out.getParent());
        ImageIO.write(sheet, "png", out.toFile());
        System.out.println("wrote " + out);
    }

    /** One grotto from the front at an hour ({@code -1}: Neon's own numbers: leaning 0.45 west, 0.42 to 0.92 half wide, hard edges, its day colour). */
    private static BufferedImage panel(long day, BufferedImage ribbon) {
        BufferedImage img = new BufferedImage(W, H, BufferedImage.TYPE_INT_RGB);
        boolean neon = day < 0;
        double top = ROOF, floor = FLOOR, cx = 0.5, foot = floor + Sunbeam.FOOT;
        double strength = neon ? 1 : Sunbeam.strength(day);
        float[] rgba = new float[4];
        if (neon) {
            rgba[0] = Sunbeam.DAY[0];
            rgba[1] = Sunbeam.DAY[1];
            rgba[2] = Sunbeam.DAY[2];
            rgba[3] = (float) Sunbeam.DAY_ALPHA;
        } else {
            Sunbeam.colour(day, rgba);
        }
        for (int py = 0; py < H; py++) {
            for (int px = 0; px < W; px++) {
                double x = LEFT + (px + 0.5) / PX, y = BOTTOM + (H - py - 0.5) / PX;
                double[] c = ground(x, y);
                if (y >= foot && y <= top) {
                    double v = (top - y) / (top - foot), mid = neon ? cx - 0.45 * v : cx, half = neon ? 0.42 + 0.5 * v : Sunbeam.HALF;
                    double u = (x - (mid - half)) / (2 * half);
                    if (u >= 0 && u <= 1) {
                        blend(c, rgba, rgba[3] * (neon ? 1 : texture(ribbon, u, v)));
                    }
                    if (Math.abs(x - mid) < 1.5 / PX) { // (the other ribbon, edge on)
                        blend(c, rgba, rgba[3] * (neon ? 1 : texture(ribbon, 0.5, v)));
                    }
                }
                img.setRGB(px, py, rgb(c));
            }
        }
        double[] m = new double[4];
        for (double s : new double[] {3, 7.5}) {
            for (int k = 0; k < Sunbeam.motes(top - floor); k++) {
                Sunbeam.mote(k, 5, s, floor, top, m);
                double a = Sunbeam.MOTE_ALPHA * m[3] * strength;
                int px = (int) ((cx + m[0] - LEFT) * PX), py = (int) (H - (m[1] - BOTTOM) * PX);
                for (int dx = -1; dx <= 1; dx++) {
                    for (int dy = -1; dy <= 1; dy++) {
                        if (px + dx >= 0 && px + dx < W && py + dy >= 0 && py + dy < H) {
                            Color was = new Color(img.getRGB(px + dx, py + dy));
                            double[] c = {was.getRed() / 255.0, was.getGreen() / 255.0, was.getBlue() / 255.0};
                            blend(c, Sunbeam.MOTE, a);
                            img.setRGB(px + dx, py + dy, rgb(c));
                        }
                    }
                }
            }
        }
        return img;
    }

    private static void blend(double[] c, float[] with, double a) {
        for (int i = 0; i < 3; i++) {
            c[i] = c[i] * (1 - a) + with[i] * a;
        }
    }

    /** The grotto as Minecraft lights it: sky over the rock, the rock, the dim vault, its floor bright straight under the skylight. */
    private static double[] ground(double x, double y) {
        boolean shaft = x >= 0 && x < 1;
        if (y >= ROCK) {
            return new double[] {0.55, 0.72, 0.92};
        }
        if (y >= ROOF && !shaft || x < -4 || x >= 5) {
            return new double[] {0.42, 0.40, 0.37};
        }
        if (y < FLOOR) {
            double lit = shaft ? 0.75 : 0.25 + 0.2 * Math.max(0, 1 - Math.abs(x - 0.5) / 4);
            return new double[] {0.47 * lit, 0.36 * lit, 0.27 * lit};
        }
        double dim = shaft ? 0.30 : 0.12 + 0.06 * Math.max(0, 1 - Math.abs(x - 0.5) / 4);
        return new double[] {dim, dim * 0.95, dim * 0.9};
    }

    private static double texture(BufferedImage t, double u, double v) {
        int x = Math.min(t.getWidth() - 1, (int) (u * t.getWidth())), y = Math.min(t.getHeight() - 1, (int) (v * t.getHeight()));
        return (t.getRGB(x, y) >>> 24) / 255.0;
    }

    private static int rgb(double[] c) {
        return (int) Math.round(Math.min(1, c[0]) * 255) << 16 | (int) Math.round(Math.min(1, c[1]) * 255) << 8 | (int) Math.round(Math.min(1, c[2]) * 255);
    }

    /** The project's folder. */
    private static Path root() {
        Path root = Path.of("").toAbsolutePath();
        while (!Files.exists(root.resolve("settings.gradle"))) {
            root = root.getParent();
        }
        return root;
    }
}
