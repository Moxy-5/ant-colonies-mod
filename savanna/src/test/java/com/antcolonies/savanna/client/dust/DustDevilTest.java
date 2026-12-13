package com.antcolonies.savanna.client.dust;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Random;

import javax.imageio.ImageIO;

import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

import com.antcolonies.savanna.weather.DevilWind;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;

/**
 * A dust devil as it is drawn ({@link DustDevil}, {@link DustScreen}) and its pull on a player ({@link DevilWind#tug}), with no game running: four seconds to its
 * full height, dying from the bottom up, its dust within the most there may be and kept round it, the dust over the screen past the edges of every window, and a player who can
 * always walk out. And pictures: {@code savanna/build/dust_devil_<moment>.json}, for {@code node tools/block_shot.js}, standing as Neon's page does.
 */
class DustDevilTest {
    private static final double LIFE = 22;

    private static final DustGround FLAT = (x, z) -> {
        DustGround.Column c = new DustGround.Column();
        c.top = 64;
        c.dusty = true;
        return c;
    };

    /** One going east, {@code age} seconds old, with the dust it has whirled up in its last three; its foot is at x 0.5, z 0.5 in the end. */
    private static DustDevil at(double age, double size, DustBits bits, boolean coarse) {
        double from = Math.max(0, Math.floor((age - 3) * 20) / 20);
        int ticks = (int) Math.round((age - from) * 20);
        double[] way = new double[ticks + 1];
        double v = from > 0 ? 2.15 : 0;
        for (int i = 1; i <= ticks; i++) {
            v += (DevilWind.speed(from + i * 0.05) - v) * 0.08;
            way[i] = way[i - 1] + v * 0.05;
        }
        DustDevil devil = new DustDevil(0.5 - way[ticks], 64, 0.5, size, from);
        devil.vx = devil.oldVx = from > 0 ? 2.15 : 0;
        Random random = new Random(5);
        for (int i = 1; i <= ticks; i++) {
            bits.step(0.05F, FLAT);
            devil.tick(0.05F, 0.5 - way[ticks] + way[i], 64, 0.5, from + i * 0.05, LIFE);
            devil.dust(0.05F, bits, random, 1, coarse);
        }
        return devil;
    }

    private record Face(double y, double high, float thick) {
    }

    private static List<Face> funnel(double age) {
        List<Face> faces = new ArrayList<>();
        at(age, 1, new DustBits(), false).funnel(1, 0, 64, 0, (c, r, g, b, thick) -> faces.add(new Face(c[1], c[7], thick)));
        return faces;
    }

    @Test
    void itTakesFourSecondsToItsFullHeight() {
        double last = 0, thickness = 0;
        for (double age : new double[] {1.2, 1.6, 2, 2.5, 3, 4}) {
            double top = funnel(age).stream().filter(f -> f.thick > 0.03).mapToDouble(Face::high).max().orElse(0), all = funnel(age).stream().mapToDouble(Face::thick).sum();
            assertTrue(top >= last && all > thickness, "at " + age + " seconds it is " + top + " blocks high and " + all + " thick, before " + last + " and " + thickness);
            assertTrue(age > 1.7 || top < 4, "at " + age + " seconds it is " + top + " blocks high already");
            last = top;
            thickness = all;
        }
        assertTrue(funnel(0.8).isEmpty(), "a funnel before there is one");
        assertEquals(280, funnel(4).size(), "faces of a full one");
        double full = funnel(12).stream().mapToDouble(Face::high).max().orElse(0);
        assertEquals(full, funnel(4).stream().mapToDouble(Face::high).max().orElse(0), 0.05);
        assertEquals(8, full, 0.2);
        assertEquals(1, DevilWind.build(4));
        assertTrue(DevilWind.build(3) < 0.95);
    }

    @Test
    void itDiesFromTheBottomUp() {
        double before = 99, gone = 0;
        for (double left : new double[] {3, 1.3, 1.1, 0.9, 0.7}) {
            List<Face> faces = funnel(LIFE - left);
            double low = faces.stream().filter(f -> f.y < 2).mapToDouble(Face::thick).sum(), high = faces.stream().filter(f -> f.y > 3.5).mapToDouble(Face::thick).sum();
            assertTrue(low / high < before, left + " seconds before its end its foot is " + low + " thick, its top " + high);
            before = low / high;
            gone = faces.stream().mapToDouble(Face::y).min().orElse(0);
        }
        assertTrue(gone > 1, "its foot stays to the last: " + gone);
        assertTrue(funnel(LIFE).isEmpty(), "it is gone, and still drawn");
    }

    /** Two of the biggest by the eye in the fullest gust: never more than the most, and each with nearly all of its own. */
    @Test
    void itsDustStaysUnderTheMostAndRoundIt() {
        BlowingDust dust = new BlowingDust(new Random(7));
        Random random = new Random(8);
        DustDevil[] two = {new DustDevil(4, 64, 0, DevilWind.BIGGEST, 0), new DustDevil(-6, 64, 5, DevilWind.BIGGEST, 0)};
        int most = 0;
        for (int t = 1; t <= 400; t++) {
            dust.tick(0.05F, FLAT, 0.5, 65.62, 0.5, -1, 0, 1, 1);
            int wanted = 0;
            for (DustDevil devil : two) {
                devil.tick(0.05F, devil.x, 64, devil.z, t * 0.05, LIFE);
                devil.dust(0.05F, dust.bits, random, 1, false);
                wanted += devil.most(false);
            }
            dust.bits.forDevils = Math.min(wanted, DustBits.MOST / 2);
            most = Math.max(most, dust.bits.count());
        }
        assertTrue(most <= DustBits.MOST, most + " bits");
        for (DustDevil devil : two) {
            int own = 0;
            for (int i = 0; i < dust.bits.count(); i++) {
                if (dust.bits.devil[i] == devil) {
                    own++;
                    double r = Math.hypot(dust.bits.x[i] - devil.x, dust.bits.z[i] - devil.z), up = dust.bits.y[i] - 64;
                    assertTrue(r < 5 && up >= 0.05 && up < devil.height * 1.7, "a bit " + r + " from its middle and " + up + " up");
                }
            }
            assertTrue(own > devil.most(false) * 0.8 && own < devil.most(false) * 1.2, own + " bits of its own, not about " + devil.most(false));
        }
        long began = System.nanoTime();
        double[] sum = {0};
        for (int n = 0; n < 3000; n++) {
            for (DustDevil devil : two) {
                devil.funnel(0.5F, 1, 65, 1, (c, r, g, b, thick) -> sum[0] += c[0] * thick);
            }
        }
        double funnels = (System.nanoTime() - began) / 3000 / 1e6;
        began = System.nanoTime();
        for (int n = 0; n < 1000; n++) {
            dust.bits.step(0.0001F, FLAT);
        }
        System.out.printf(Locale.ROOT, "dust devil cost: two funnels %.3f ms a frame, %d bits moved in %.3f ms%n", funnels, dust.bits.count(), (System.nanoTime() - began) / 1000 / 1e6);
        DustBits bits = new DustBits();
        DustDevil dying = at(LIFE - 0.05, 1, bits, false);
        for (int t = 0; t < 40; t++) {
            bits.step(0.05F, FLAT);
        }
        assertEquals(0, bits.count(), "dust left two seconds after " + dying.age);
    }

    /** Every shape of window there is, and some there are not, at every thickness and any time: the rim's picture reaches past all four sides. */
    @Test
    void theDustOverTheScreenReachesPastEveryWindow() {
        float[][] windows = {{427, 240}, {320, 240}, {640, 360}, {960, 540}, {854, 480}, {1280, 360}, {1720, 360}, {240, 427}, {300, 900}, {1, 1}, {2560, 200}, {200, 2000}};
        for (float[] w : windows) {
            for (double thick = 0.01; thick <= 1.0001; thick += 0.01) {
                for (double seconds = 0; seconds < 12; seconds += 0.13) {
                    for (boolean second : new boolean[] {false, true}) {
                        float[] at = DustScreen.rim(second, w[0], w[1], Math.min(thick, 1), seconds, w[1] / 950);
                        if (at == null) {
                            assertTrue(second && thick <= 0.46, "no rim at " + thick);
                            continue;
                        }
                        assertTrue(at[0] < 0 && at[1] < 0 && at[0] + at[2] > w[0] && at[1] + at[3] > w[1],
                                "at " + thick + " the rim ends inside a window of " + w[0] + " by " + w[1] + ": " + at[0] + ", " + at[1] + ", " + at[2] + " by " + at[3]);
                    }
                }
            }
        }
        assertNull(DustScreen.rim(true, 640, 360, 0.4, 1, 1));
        double thick = 0;
        int in = 0, out = 0;
        for (; thick < 1; in++) {
            thick = DustScreen.next(thick, true);
        }
        for (; thick > 0; out++) {
            thick = DustScreen.next(thick, false);
        }
        assertEquals(70, in, 1, "ticks till it is at its thickest");
        assertEquals(50, out, 1, "ticks till it has cleared");
    }

    /** A player standing in one drifts, gently; walking he always gets out; a jump in the middle floats higher than another, comes down, and never hangs in the air. */
    @Test
    void itsPullIsGentle() {
        double strength = DevilWind.strength(10, LIFE, DevilWind.BIGGEST);
        double vx = 0, vz = 0, x = 1, z = 0, most = 0;
        for (int t = 0; t < 200; t++) {
            double[] tug = DevilWind.tug(x, 0, z, strength, DevilWind.BIGGEST, true);
            vx += tug[0];
            vz += tug[2];
            x += vx;
            z += vz;
            most = Math.max(most, Math.hypot(vx, vz) * 20);
            vx *= 0.546;
            vz *= 0.546;
            assertEquals(0, tug[1], "lifted off the ground");
        }
        assertTrue(most > 0.8 && most < 2, "it carries one who stands at " + most + " blocks a second");
        vx = vz = 0;
        x = 0.3;
        z = 0;
        int ticks = 0;
        for (; Math.hypot(x, z) < DevilWind.REACH && ticks < 100; ticks++) {
            double[] tug = DevilWind.tug(x, 0, z, strength, DevilWind.BIGGEST, true);
            vx += tug[0] + 0.098; // (a walk)
            vz += tug[2];
            x += vx;
            z += vz;
            vx *= 0.546;
            vz *= 0.546;
        }
        assertTrue(ticks < 40, "it takes one " + ticks + " ticks to walk out");
        double y = 0, vy = 0.42, highest = 0;
        int up = 0, hangs = 0;
        do {
            y += vy;
            highest = Math.max(highest, y);
            hangs = vy >= -0.03125 ? hangs + 1 : hangs;
            vy = (vy - 0.08) * 0.98 + DevilWind.tug(0.5, y, 0, strength, DevilWind.BIGGEST, false)[1];
        } while (y > 0 && ++up < 400);
        assertTrue(highest > 1.6 && highest < 3, "a jump goes " + highest + " blocks high");
        assertTrue(up < 60 && hangs < 40, "a jump lasts " + up + " ticks, " + hangs + " of them without falling");
        assertArrayEquals(new double[3], DevilWind.tug(DevilWind.REACH + 0.1, 0, 0, strength, 1, true), "felt beyond its reach");
    }

    // ---------------------------------------------------------------- pictures

    /** The moments {@code docs/plans/drylands-wind.md} compares with Neon's page: the same camera, floor and place, a grey figure of a player's size beside it. */
    @Test
    void momentsToLookAt() throws IOException {
        Path root = Path.of("").toAbsolutePath();
        while (!Files.exists(root.resolve("settings.gradle"))) {
            root = root.getParent();
        }
        for (double age : new double[] {1, 2, 3, 4.5, 12, 20.6, 21.2}) {
            moment(root, String.format(Locale.ROOT, "%.1f", age), age, 15, false);
        }
        moment(root, "far_fine", 12, 40, false);
        moment(root, "far", 12, 40, true);
        // as a player sees it: from inside, at its edge looking out of it, and looking up at it from its foot
        moment(root, "inside", 12, new double[] {0.5, 65.62, 0.5}, new double[] {10, 66, 3}, 70, false);
        moment(root, "edge", 12, new double[] {2.6, 65.62, 0.9}, new double[] {0.5, 66.2, 0.5}, 70, false);
        moment(root, "foot", 12, new double[] {6, 65.62, 4}, new double[] {1, 69, 0.5}, 70, false);
    }

    /** The dust over the screen at three thicknesses and in a wide and a tall window, on a plain sky and ground. */
    @Test
    void screensToLookAt() throws IOException {
        Path root = Path.of("").toAbsolutePath();
        while (!Files.exists(root.resolve("settings.gradle"))) {
            root = root.getParent();
        }
        BufferedImage rim = ImageIO.read(root.resolve("savanna/src/main/resources/assets/antcolonies/textures/misc/dust_devil_overlay.png").toFile());
        for (int[] size : new int[][] {{900, 800}, {1600, 450}, {450, 800}}) {
            for (double thick : new double[] {0.3, 0.6, 1}) {
                BufferedImage image = new BufferedImage(size[0], size[1], BufferedImage.TYPE_INT_RGB);
                Graphics2D g = image.createGraphics();
                g.setColor(new Color(0xA6C6EC));
                g.fillRect(0, 0, size[0], size[1] / 2);
                g.setColor(new Color(0xC0A070));
                g.fillRect(0, size[1] / 2, size[0], size[1]);
                g.setColor(new Color(DustScreen.argb(thick * 0.36, DustDevil.CROWN), true));
                g.fillRect(0, 0, size[0], size[1]);
                float unit = size[1] / DustScreen.PAGE_HIGH;
                for (boolean second : new boolean[] {false, true}) {
                    float[] at = DustScreen.rim(second, size[0], size[1], thick, 2.3, unit);
                    for (int y = 0; at != null && y < size[1]; y++) {
                        for (int x = 0; x < size[0]; x++) {
                            int dot = rim.getRGB((int) ((x + 0.5 - at[0]) / at[2] * rim.getWidth()), (int) ((y + 0.5 - at[1]) / at[3] * rim.getHeight())), under = image.getRGB(x, y), over = 0;
                            double a = (dot >>> 24) / 255.0 * DustScreen.rimThick(second, thick);
                            for (int c = 0; c < 3; c++) {
                                over = over << 8 | (int) ((dot >> 16 - 8 * c & 255) * DustDevil.CORE[c] * a + (under >> 16 - 8 * c & 255) * (1 - a));
                            }
                            image.setRGB(x, y, over);
                        }
                    }
                }
                g.scale(unit, unit);
                DustScreen.streaks(size[0] / unit, thick, 0, (left, top, right, bottom, argb) -> {
                    g.setColor(new Color(argb, true));
                    g.fillRect(left, top, right - left, bottom - top);
                });
                g.dispose();
                ImageIO.write(image, "png", root.resolve(String.format(Locale.ROOT, "savanna/build/dust_screen_%dx%d_%.1f.png", size[0], size[1], thick)).toFile());
            }
        }
    }

    private static void moment(Path root, String name, double age, double off, boolean coarse) throws IOException {
        double yaw = 0.45, pitch = 0.15;
        moment(root, name, age, new double[] {0.5 + Math.sin(yaw) * Math.cos(pitch) * off, 67.6 + Math.sin(pitch) * off, 0.5 + Math.cos(yaw) * Math.cos(pitch) * off}, new double[] {0.5, 67.6, 0.5}, 45, coarse);
    }

    private static void moment(Path root, String name, double age, double[] eye, double[] to, int fov, boolean coarse) throws IOException {
        DustBits bits = new DustBits();
        DustDevil devil = at(age, 1, bits, coarse);
        double ex = eye[0], ey = eye[1], ez = eye[2];
        Vector3f ahead = new Vector3f((float) (to[0] - ex), (float) (to[1] - ey), (float) (to[2] - ez)).normalize(), right = new Vector3f(ahead).cross(0, 1, 0).normalize(), up = new Vector3f(right).cross(ahead);
        // the order of the game (DustClouds): far to near, the funnel when all that lies behind it is there
        List<Integer> order = new ArrayList<>();
        for (int i = 0; i < bits.count(); i++) {
            order.add(i);
        }
        java.util.function.ToDoubleFunction<Integer> far = i -> i < 0 ? devil.farSide(ex, ey, ez) : Math.sqrt(Math.pow(bits.x[i] - ex, 2) + Math.pow(bits.y[i] - ey, 2) + Math.pow(bits.z[i] - ez, 2));
        order.add(-1);
        order.sort((a, b) -> Double.compare(far.applyAsDouble(b), far.applyAsDouble(a)));
        JsonArray cards = new JsonArray();
        float[] corners = new float[12];
        for (int i : order) {
            if (i < 0) {
                devil.funnel(1, ex, ey, ez, (c, r, g, b, thick) -> cards.add(card(c, ex, ey, ez, "sheath", r, g, b, thick)));
                continue;
            }
            float thick = bits.card(i, 1, ex, ey, ez, right, up, corners);
            if (thick > 0) {
                int colour = bits.colour[i];
                cards.add(card(corners, ex, ey, ez, DustBits.PICTURES[bits.picture[i]], (colour >> 16 & 255) / 255F, (colour >> 8 & 255) / 255F, (colour & 255) / 255F, thick));
            }
        }
        JsonObject scene = new JsonObject();
        JsonArray blocks = new JsonArray(), boxes = new JsonArray();
        for (int x = -16; x < 16; x++) {
            for (int z = -16; z < 16; z++) {
                JsonArray block = new JsonArray();
                block.add(x);
                block.add(63);
                block.add(z);
                block.add("antcolonies:block/hardpan_flat");
                blocks.add(block);
            }
        }
        for (double[] b : new double[][] {{3.15, 64, 1.38, 3.65, 65, 1.62}, {3.15, 65, 1.38, 3.65, 65.8, 1.62}}) {
            JsonArray box = new JsonArray();
            for (double v : b) {
                box.add(v);
            }
            box.add("antcolonies:block/savanna_stone");
            boxes.add(box);
        }
        scene.add("blocks", blocks);
        scene.add("boxes", boxes);
        scene.add("cards", cards);
        scene.addProperty("ordered", true);
        scene.add("from", list(ex, ey, ez));
        scene.add("at", list(to));
        scene.addProperty("fov", fov);
        Files.writeString(root.resolve("savanna/build/dust_devil_" + name + ".json"), scene.toString());
        System.out.printf(Locale.ROOT, "dust devil %s: %d bits%n", name, bits.count());
    }

    private static JsonArray card(float[] c, double ex, double ey, double ez, String picture, float r, float g, float b, float thick) {
        JsonArray card = new JsonArray(), where = new JsonArray();
        for (int k = 0; k < 12; k++) {
            where.add((float) (c[k] + (k % 3 == 0 ? ex : k % 3 == 1 ? ey : ez)));
        }
        card.add(where);
        card.add("antcolonies:particle/drylands_dust_" + picture);
        card.add(r);
        card.add(g);
        card.add(b);
        card.add(thick);
        return card;
    }

    private static JsonArray list(double... v) {
        JsonArray list = new JsonArray();
        for (double d : v) {
            list.add(d);
        }
        return list;
    }
}
