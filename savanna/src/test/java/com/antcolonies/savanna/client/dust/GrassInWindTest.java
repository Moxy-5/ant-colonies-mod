package com.antcolonies.savanna.client.dust;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.Random;

import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

import com.antcolonies.savanna.client.BentField;
import com.antcolonies.savanna.weather.DevilWind;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexFormat;

import net.minecraft.world.phys.AABB;

/**
 * The grass a dust devil passes over, and a tumbleweed ({@code docs/plans/drylands-wind.md}, part 5), with no game running: it whips round with the devil's wind, the harder the
 * nearer, lies nearly flat at its middle and never further, stands again a few seconds after, and what a tumbleweed rolls over bows forward and gets up behind it. And
 * pictures: {@code savanna/build/grass_*.json}, for {@code node tools/block_shot.js}.
 */
class GrassInWindTest {
    private static final long SEED = 77;
    private static final double LIFE = 22;
    private static final int HALF = 16;

    private static final DustGround FLAT = (x, z) -> {
        DustGround.Column c = new DustGround.Column();
        c.top = BentField.GROUND;
        return c;
    };

    /** A devil of the page's size that goes east through the field's middle, with its dust. */
    private static final class Pass {
        final DustBits bits = new DustBits();
        final DustDevil devil;
        final Random random = new Random(5);
        double x, v, age;

        Pass(double from, double z) {
            x = from;
            devil = new DustDevil(from, BentField.GROUND, z, 1, 0);
        }

        void tick(BentField field) {
            age += 0.05;
            v += (DevilWind.speed(age) - v) * 0.08;
            x += v * 0.05;
            if (age < LIFE) {
                bits.step(0.05F, FLAT);
                devil.tick(0.05F, x, BentField.GROUND, devil.z, age, LIFE);
                devil.dust(0.05F, bits, random, 1, false);
                field.tick(List.of(devil), null, 0, 0);
            } else {
                field.tick(List.of(), null, 0, 0);
            }
        }
    }

    @Test
    void itsWindGoesRoundItAndALittleOutward() {
        double full = 8;
        for (double turn = 0; turn < 6.28; turn += 0.3) {
            for (double far : new double[] {0.5, 3, 6, 8.8}) {
                double ux = Math.cos(turn), uz = Math.sin(turn);
                double[] to = DevilWind.bend(ux * far, uz * far, 5, 9, full, LIFE, 1);
                double out = to[0] * ux + to[1] * uz, round = -to[0] * uz + to[1] * ux;
                assertTrue(round > 0 && out > 0 && round > 1.4 * out, "at " + far + " off it bends " + out + " outward and " + round + " round");
            }
        }
        double near = 0, mid = 0, rim = 0, young = 0;
        for (double t = 0; t < 1; t += 0.05) { // (over its whipping)
            near += Math.hypot(DevilWind.bend(0.6, 0, 0, 0, full + t, LIFE, 1)[0], DevilWind.bend(0.6, 0, 0, 0, full + t, LIFE, 1)[1]) / 20;
            mid += Math.hypot(DevilWind.bend(4.5, 0, 0, 0, full + t, LIFE, 1)[0], DevilWind.bend(4.5, 0, 0, 0, full + t, LIFE, 1)[1]) / 20;
            rim += Math.hypot(DevilWind.bend(8.5, 0, 0, 0, full + t, LIFE, 1)[0], DevilWind.bend(8.5, 0, 0, 0, full + t, LIFE, 1)[1]) / 20;
            young += Math.hypot(DevilWind.bend(0.6, 0, 0, 0, 1 + t * 0.4, LIFE, 1)[0], DevilWind.bend(0.6, 0, 0, 0, 1 + t * 0.4, LIFE, 1)[1]) / 20;
        }
        assertTrue(near > 0.9 && near < 1.6 && mid < 0.55 * near && rim < 0.08 * near, "near " + near + ", halfway " + mid + ", at its rim " + rim);
        assertTrue(young < 0.35 * near, "still an eddy it bends " + young);
        assertTrue(DevilWind.bend(9.1, 0, 0, 0, full, LIFE, 1)[0] == 0 && DevilWind.bend(1, 0, 0, 0, LIFE, LIFE, 1)[0] == 0, "it bends what it does not reach, or once it is gone");
    }

    @Test
    void aPassingDevilLaysTheGrassAndItStandsAgain() throws IOException {
        BentField field = new BentField(SEED, HALF);
        Pass pass = new Pass(-14, 0.5);
        double most = 0, farOff = 0, torn = 0;
        int moving = 0;
        double[] peak = new double[field.tufts.size()];
        int[] back = new int[field.tufts.size()];
        for (int t = 1; t <= (LIFE + 8) * 20; t++) {
            pass.tick(field);
            int now = 0;
            for (int i = 0; i < field.tufts.size(); i++) {
                BentField.Tuft tuft = field.tufts.get(i);
                peak[i] = Math.max(peak[i], tuft.lean());
                now += tuft.lean() > 2 ? 1 : 0;
                if (!tuft.still() && tuft.lean() > 0.12) {
                    back[i] = t;
                }
                if (Math.hypot(tuft.x() - pass.x, tuft.z() - 0.5) > 12 && t < LIFE * 20) {
                    farOff = Math.max(farOff, tuft.x() > pass.x ? tuft.lean() : 0);
                }
            }
            moving = Math.max(moving, now);
            for (int b = 0; b < pass.bits.count(); b++) {
                torn += pass.bits.picture[b] == DustBits.STRAW && pass.bits.age[b] == 0 && pass.bits.life[b] == 0.9F ? 1 : 0;
            }
        }
        double near = 0;
        int nearOnes = 0;
        for (int i = 0; i < field.tufts.size(); i++) {
            BentField.Tuft tuft = field.tufts.get(i);
            most = Math.max(most, peak[i]);
            if (Math.abs(tuft.z() - 0.5) < 1.5 && Math.abs(tuft.x()) < 10) {
                near += peak[i];
                nearOnes++;
            }
            assertTrue(tuft.lean() < 0.2, "one still leans " + tuft.lean() + " degrees eight seconds after it has gone");
        }
        near /= nearOnes;
        int last = java.util.Arrays.stream(back).max().orElse(0);
        System.out.printf(Locale.ROOT, "grass in a dust devil: %d tufts (%d each way), %d moving at once at most, the furthest over %.0f degrees, those in its way %.0f, ahead of it %.2f, "
                + "the last still %.1f s after it died, %.0f straws torn loose%n", field.tufts.size(), HALF, moving, most, near, farOff, last / 20.0 - LIFE, torn);
        assertTrue(field.tufts.size() > 300, "only " + field.tufts.size() + " tufts");
        assertTrue(near > 45 && most <= Math.toDegrees(1.121), "those in its way go " + near + " degrees over, the furthest " + most);
        assertTrue(farOff < 0.5, "grass 12 blocks ahead of it leans " + farOff);
        assertTrue(last / 20.0 - LIFE < 4, "the last is still only " + (last / 20.0 - LIFE) + " s after it has gone");
        assertTrue(torn > 20 && torn < 400, torn + " straws");
    }

    @Test
    void aTumbleweedRollsOverTheGrass() throws IOException {
        BentField field = new BentField(SEED, HALF);
        double v = 3 / 20.0, forward = 0, backward = 0, most = 0, beside = 0;
        int under = 0;
        for (double x = 14; x > -14; x -= v) { // (west, with the wind)
            field.tick(List.of(), new AABB(x - 0.43, BentField.GROUND, 0.07, x + 0.43, BentField.GROUND + 0.86, 0.93), -1, 0);
            for (BentField.Tuft tuft : field.tufts) {
                double off = Math.abs(tuft.z() - 0.5);
                most = Math.max(most, tuft.lean());
                if (off < 0.3 && Math.abs(tuft.x() - x) < 0.3) {
                    under++;
                    forward += tuft.leanX() < 0 ? 1 : 0;
                }
                beside = Math.max(beside, off > 1 ? tuft.lean() : 0);
                backward = Math.max(backward, off < 0.3 ? tuft.leanX() : 0);
            }
        }
        for (int t = 0; t < 100; t++) {
            field.tick(List.of(), null, 0, 0);
        }
        double left = field.tufts.stream().mapToDouble(BentField.Tuft::lean).max().orElse(0);
        System.out.printf(Locale.ROOT, "grass under a tumbleweed: the furthest over %.0f degrees, swinging back %.0f past upright, beside its way %.1f%n", most, Math.toDegrees(backward), beside);
        assertTrue(under > 20 && forward == under, "under it " + forward + " of " + under + " lean its way");
        assertTrue(most > 12 && most < 40, "it lays the grass " + most + " degrees over");
        assertTrue(beside == 0 && left < 0.2, "grass beside its way leans " + beside + ", and " + left + " five seconds later");
    }

    /** What it costs to draw them bent, every frame: the thickest ring of grass a devil can stand in, into a buffer like the game's. */
    @Test
    void aFieldOfThemIsCheapToDraw() throws IOException {
        BentField field = new BentField(SEED, 9);
        Pass pass = new Pass(-8, 0.5);
        for (int t = 0; t < 120; t++) {
            pass.tick(field);
        }
        long best = Long.MAX_VALUE;
        int corners = 0;
        try (ByteBufferBuilder memory = new ByteBufferBuilder(1 << 22)) {
            for (int n = 0; n < 400; n++) {
                long start = System.nanoTime();
                BufferBuilder out = new BufferBuilder(memory, VertexFormat.Mode.QUADS, DefaultVertexFormat.BLOCK);
                corners = field.draw(out, 12, 66, 12) * 2; // (a face and its back)
                field.draw(out, 12, 66, 12);
                out.buildOrThrow().close();
                best = Math.min(best, System.nanoTime() - start);
            }
        }
        System.out.printf(Locale.ROOT, "grass drawn bent: %d tufts, %d corners, %.3f ms a frame%n", field.tufts.size(), corners, best / 1e6);
        assertTrue(best / 1e6 < 3, "it takes " + best / 1e6 + " ms");
    }

    @Test
    void momentsToLookAt() throws IOException {
        Path build = BentField.root().resolve("savanna/build");
        BentField field = new BentField(SEED, HALF);
        Pass pass = new Pass(-14, 0.5);
        double[] eye = {9, 69.5, 17}, to = {0, 65.2, 0};
        for (int t = 1; t <= 26 * 20; t++) {
            pass.tick(field);
            if (t == 60 || t == 140 || t == 190 || t == 480) {
                JsonArray cards = new JsonArray();
                if (pass.age < LIFE) {
                    dust(cards, pass, eye, to);
                }
                JsonObject scene = field.scene(cards);
                scene.add("from", list(eye));
                scene.add("at", list(to));
                scene.addProperty("fov", 50);
                Files.writeString(build.resolve("grass_devil_" + t + ".json"), scene.toString());
            }
        }
        BentField rolled = new BentField(SEED, HALF);
        for (double x = 14; x > 0; x -= 0.15) {
            rolled.tick(List.of(), new AABB(x - 0.43, BentField.GROUND, 0.07, x + 0.43, BentField.GROUND + 0.86, 0.93), -1, 0);
        }
        JsonObject scene = rolled.scene(new JsonArray());
        scene.add("from", list(1.5, 66.4, 6));
        scene.add("at", list(1, 64.3, 0.5));
        scene.addProperty("fov", 50);
        Files.writeString(build.resolve("grass_tumbleweed.json"), scene.toString());
    }

    private static void dust(JsonArray cards, Pass pass, double[] eye, double[] to) {
        Vector3f ahead = new Vector3f((float) (to[0] - eye[0]), (float) (to[1] - eye[1]), (float) (to[2] - eye[2])).normalize(), right = new Vector3f(ahead).cross(0, 1, 0).normalize(),
                up = new Vector3f(right).cross(ahead);
        float[] corners = new float[12];
        pass.devil.funnel(1, eye[0], eye[1], eye[2], (c, r, g, b, thick) -> cards.add(card(c, eye, "sheath", r, g, b, thick)));
        for (int i = 0; i < pass.bits.count(); i++) {
            float thick = pass.bits.card(i, 1, eye[0], eye[1], eye[2], right, up, corners);
            if (thick > 0) {
                int colour = pass.bits.colour[i];
                cards.add(card(corners, eye, DustBits.PICTURES[pass.bits.picture[i]], (colour >> 16 & 255) / 255F, (colour >> 8 & 255) / 255F, (colour & 255) / 255F, thick));
            }
        }
    }

    private static JsonArray card(float[] c, double[] eye, String picture, float r, float g, float b, float thick) {
        JsonArray card = new JsonArray(), where = new JsonArray();
        for (int k = 0; k < 12; k++) {
            where.add((float) (c[k] + eye[k % 3]));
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
