package com.antcolonies.savanna.client.dust;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Random;

import org.joml.Vector3f;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

/**
 * The blowing dust ({@link BlowingDust}) over pretend land: as thick as on Neon's page close by, thinner far off and never more than its most;
 * it keeps to the ground, climbs a step, stops at a wall and stays off the grass; none is asked for in the rain. And a picture: if
 * {@code savanna/build/dust_drifts.json} is there (part 1's scene, or any other in {@code DUST_SCENE}), the same land with its dust in the air at a lull and
 * in a gust, {@code blowing_dust_lull.json} and {@code _gust.json} beside it, for {@code node tools/block_shot.js}.
 */
class BlowingDustTest {
    private static final double LULL = 0.14, GUST = 1;

    @FunctionalInterface
    private interface Land {
        /** The height, and whether it is bare. */
        void read(int x, int z, DustGround.Column into);
    }

    private static DustGround ground(Land land) {
        Map<Long, DustGround.Column> kept = new HashMap<>();
        return (x, z) -> kept.computeIfAbsent((long) x << 32 | z & 0xFFFFFFFFL, k -> {
            DustGround.Column c = new DustGround.Column();
            land.read(x, z, c);
            return c;
        });
    }

    private static final Land FLAT = (x, z, c) -> {
        c.top = 64;
        c.dusty = true;
    };

    private static BlowingDust blown(DustGround ground, double gust, double amount, double seconds) {
        BlowingDust dust = new BlowingDust(new Random(7));
        blow(dust, ground, gust, amount, seconds);
        return dust;
    }

    private static void blow(BlowingDust dust, DustGround ground, double gust, double amount, double seconds) {
        for (int i = 0; i < seconds * 20; i++) {
            dust.tick(0.05F, ground, 0.5, 65.62, 0.5, -1, 0, gust, amount);
        }
    }

    /** How many bits of these pictures there are a block of ground between two distances, on average over half a minute. */
    private static double thick(BlowingDust dust, DustGround ground, double gust, double from, double to, int first, int last) {
        double sum = 0;
        for (int t = 0; t < 60; t++) {
            blow(dust, ground, gust, 1, 0.5);
            for (int i = 0; i < dust.bits.count(); i++) {
                double r = Math.hypot(dust.bits.x[i] - 0.5, dust.bits.z[i] - 0.5);
                sum += r >= from && r < to && dust.bits.picture[i] >= first && dust.bits.picture[i] <= last ? 1 : 0;
            }
        }
        return sum / 60 / (Math.PI * (to * to - from * from));
    }

    @Test
    void itIsAsThickAsOnThePageCloseByAndThinsOut() {
        DustGround ground = ground(FLAT);
        for (double gust : new double[] {LULL, GUST}) {
            BlowingDust dust = blown(ground, gust, 1, 6);
            // the page: (48 + 168 g) grains a second over 625 blocks, each living 1.3 s (the crumbs) or 1.0 (the fine ones)
            double page = (48 + 168 * gust) / 625 * (0.38 * 1.275 + 0.62 * 1.025), near = thick(dust, ground, gust, 0, 10, DustBits.GRAIN, DustBits.CRUMB + 1);
            assertEquals(page, near, page * 0.12, "grains a block at gust " + gust);
            // (4.5 + 16 g) streamers a second over 480 blocks, each leaving a ribbon every 0.1 s (a tick over, with ours) that lives 1.1 s
            page = (4.5 + 16 * gust) / 480 * 2.3 * 10 * 1.125;
            near = thick(dust, ground, gust, 0, 8, DustBits.STREAM, DustBits.STREAM + 1);
            assertEquals(page, near, page * 0.25, "ribbons a block at gust " + gust);
            double far = thick(dust, ground, gust, 30, 40, 0, DustBits.PICTURES.length - 1), middle = thick(dust, ground, gust, 18, 26, 0, DustBits.PICTURES.length - 1);
            near = thick(dust, ground, gust, 0, 10, 0, DustBits.PICTURES.length - 1);
            assertTrue(near > 2 * middle && middle > 2 * far && far > 0, "bits a block near, in the middle and far at gust " + gust + ": " + near + " " + middle + " " + far);
            System.out.printf(Locale.ROOT, "gust %.2f: %d bits, %d streamers%n", gust, dust.bits.count(), dust.streamers());
        }
    }

    @Test
    void thereIsAMost() {
        // the worst land there could be: every block of it the edge of a rock
        DustGround ground = ground((x, z, c) -> {
            c.top = 64 + Math.floorMod(x, 2);
            c.dusty = true;
            c.stands = DustGround.Stands.ROCK;
        });
        BlowingDust dust = new BlowingDust(new Random(3));
        int most = 0;
        for (int i = 0; i < 400; i++) {
            blow(dust, ground, GUST, 1, 0.05);
            for (int k = 0; k < 20; k++) {
                dust.foot(ground, 0.5, 0.5, 64, 2, -1, 0, GUST);
            }
            most = Math.max(most, dust.bits.count());
        }
        assertEquals(DustBits.MOST, most);
    }

    @Test
    void itKeepsToTheGroundAndClimbsAStep() {
        // a block up at x = -6 with the wind, a wall four high at x = -20; grass south of z = 12
        DustGround ground = ground((x, z, c) -> {
            c.top = x < -20 ? 69 : x < -6 ? 65 : 64;
            c.dusty = z < 12;
        });
        BlowingDust dust = new BlowingDust(new Random(11));
        int upTheStep = 0, all = 0, high = 0, pastTheWall = 0, onGrass = 0;
        for (int t = 0; t < 1200; t++) {
            blow(dust, ground, 0.8, 1, 0.05);
            for (int i = 0; i < dust.bits.count(); i++) {
                double x = dust.bits.x[i], z = dust.bits.z[i], over = dust.bits.y[i] - (x < -20 ? 69 : x < -6 ? 65 : 64);
                all++;
                high += over > 1.3 ? 1 : 0;
                onGrass += z > 15 ? 1 : 0;
                assertTrue(over > -0.9, "a bit " + over + " under the ground at " + x);
                upTheStep += x < -6 && x > -10 && dust.bits.picture[i] <= 1 && over > 0 && over < 0.6 ? 1 : 0;
                pastTheWall += x < -20 && x > -21 && over < 0 ? 1 : 0;
            }
        }
        assertTrue(upTheStep > 1200, "ribbons on the step: " + upTheStep);
        assertTrue(high < all / 50, high + " of " + all + " bits fly higher than 1.3 blocks");
        assertEquals(0, pastTheWall, "bits inside the wall");
        assertTrue(onGrass < all / 100, onGrass + " of " + all + " bits over the grass");
    }

    @Test
    void noneInTheRainAndNoneOffTheFlats() {
        assertEquals(0, blown(ground(FLAT), GUST, 0, 5).bits.count());
        assertEquals(0, blown(ground((x, z, c) -> c.top = 64), GUST, 1, 5).bits.count());
        assertEquals(0, blown(ground((x, z, c) -> { }), GUST, 1, 5).bits.count());
        BlowingDust dust = blown(ground(FLAT), GUST, 1, 5);
        blow(dust, ground(FLAT), GUST, 0, 5); // (a streamer's 3 seconds and its last ribbon's 1.4)
        assertEquals(0, dust.bits.count(), "the rain has begun and dust still blows");
    }

    /**
     * The red thornveld's dust: gets up only from its dusty ground, in its own colours, as thick near the eye as the flats' and gone by 28 blocks; it blows on over the
     * bare red earth beside it, where over grass it dies out.
     */
    @Test
    void theThornveldsDustIsRedAndGoneByTwentyEightBlocks() {
        DustGround red = ground((x, z, c) -> {
            c.top = 64;
            c.dusty = c.red = c.open = true;
        });
        java.util.Set<Integer> colours = java.util.Set.of(BlowingDust.RED, BlowingDust.RED_HIGH, BlowingDust.RED_DARK);
        BlowingDust dust = blown(red, GUST, 1, 6);
        assertTrue(dust.bits.count() > 300, "only " + dust.bits.count() + " bits");
        for (int t = 0; t < 200; t++) {
            blow(dust, red, GUST, 1, 0.05);
            for (int i = 0; i < dust.bits.count(); i++) {
                assertTrue(colours.contains(dust.bits.colour[i]), "a bit of another colour: " + Integer.toHexString(dust.bits.colour[i]));
                double far = Math.hypot(dust.bits.x[i] - 0.5, dust.bits.z[i] - 0.5);
                assertTrue(far < BlowingDust.RED_FAR + 0.5, "red dust " + far + " blocks off");
            }
        }
        double near = thick(dust, red, GUST, 0, 10, 0, DustBits.STREAM + 1), flats = thick(blown(ground(FLAT), GUST, 1, 6), ground(FLAT), GUST, 0, 10, 0, DustBits.STREAM + 1);
        assertEquals(flats, near, flats * 0.2, "as thick near the eye as on the flats");
        double[] beyond = new double[2];
        for (int open = 0; open < 2; open++) { // dust west of x = 2 comes only from the dusty strip east of it
            boolean bare = open == 1;
            DustGround strip = ground((x, z, c) -> {
                c.top = 64;
                c.dusty = c.red = x >= 2 && x < 8;
                c.open = c.dusty || bare;
            });
            BlowingDust blowing = blown(strip, GUST, 1, 6);
            for (int t = 0; t < 300; t++) {
                blow(blowing, strip, GUST, 1, 0.05);
                for (int i = 0; i < blowing.bits.count(); i++) {
                    beyond[open] += blowing.bits.x[i] < -2 ? 1 : 0;
                }
            }
        }
        assertTrue(beyond[1] > 1.4 * beyond[0] && beyond[0] > 0, "over bare red earth " + beyond[1] + ", over grass " + beyond[0]);
    }

    @Test
    void aFootRaisesAPuffOnlyOnBareGround() {
        BlowingDust dust = new BlowingDust(new Random(1));
        DustGround ground = ground((x, z, c) -> {
            c.top = 64;
            c.dusty = x >= 0;
        });
        dust.foot(ground, -3, 0, 64, 1, -1, 0, 0.5);
        assertEquals(0, dust.bits.count());
        dust.foot(ground, 3, 0, 70, 1, -1, 0, 0.5); // (up on a roof)
        assertEquals(0, dust.bits.count());
        dust.foot(ground, 3, 0, 64, 1, -1, 0, 0.5);
        assertEquals(5, dust.bits.count());
    }

    /** A card faces the eye or lies along the wind, is thin at both ends of its life, and never hangs before the eye. */
    @Test
    void aCardIsSeenAndFadesAtTheEye() {
        DustGround ground = ground(FLAT);
        BlowingDust dust = blown(ground, GUST, 1, 4);
        DustBits bits = dust.bits;
        Vector3f right = new Vector3f(1, 0, 0), up = new Vector3f(0, 1, 0);
        float[] c = new float[12];
        for (int i = 0; i < bits.count(); i++) {
            float thick = bits.card(i, 0.5F, 0.5, 65.62, 8.5, right, up, c);
            assertTrue(thick >= 0 && thick <= 1, "thickness " + thick);
            if (thick > 0) {
                double wide = Math.hypot(Math.hypot(c[3] - c[0], c[4] - c[1]), c[5] - c[2]), high = Math.hypot(Math.hypot(c[9] - c[0], c[10] - c[1]), c[11] - c[2]);
                boolean ribbon = (bits.way[i] & DustBits.RIBBON) != 0;
                assertTrue(ribbon ? wide > 1 && wide < 6 && high < wide / 2 : Math.abs(wide - high) < 1.0E-4 && wide < 0.3, "a card " + wide + " wide and " + high + " high");
            }
            assertEquals(0, bits.card(i, 1, bits.x[i] + 0.3, bits.y[i], bits.z[i], right, up, c), "dust right before the eye");
        }
    }

    // ---------------------------------------------------------------- a picture

    @Test
    void aSceneToLookAt() throws IOException {
        Path root = Path.of("").toAbsolutePath();
        while (!Files.exists(root.resolve("settings.gradle"))) {
            root = root.getParent();
        }
        String asked = System.getenv("DUST_SCENE");
        Path file = root.resolve(asked == null ? "savanna/build/dust_drifts.json" : asked);
        Assumptions.assumeTrue(Files.exists(file), "no scene to blow dust over");
        JsonObject scene = JsonParser.parseString(Files.readString(file)).getAsJsonObject();
        DustGround ground = sceneGround(scene);
        JsonArray from = scene.getAsJsonArray("from"), at = scene.getAsJsonArray("at");
        double ex = from.get(0).getAsDouble(), ey = from.get(1).getAsDouble(), ez = from.get(2).getAsDouble();
        Vector3f ahead = new Vector3f((float) (at.get(0).getAsDouble() - ex), (float) (at.get(1).getAsDouble() - ey), (float) (at.get(2).getAsDouble() - ez)).normalize();
        Vector3f right = new Vector3f(ahead).cross(0, 1, 0).normalize(), up = new Vector3f(right).cross(ahead);
        for (double gust : new double[] {LULL, 0.9}) {
            BlowingDust dust = new BlowingDust(new Random(5));
            for (int i = 0; i < 200; i++) {
                dust.tick(0.05F, ground, ex, ey, ez, -0.97, 0.24, gust, 1);
                if (i % 5 == 0) { // somebody walking across, six blocks ahead
                    double x = ex + ahead.x * 6 + right.x * (i - 200) * 0.2, z = ez + ahead.z * 6 + right.z * (i - 200) * 0.2;
                    DustGround.Column c = ground.at((int) Math.floor(x), (int) Math.floor(z));
                    dust.foot(ground, x, z, c.known() ? c.top : 0, 1, -0.97, 0.24, gust);
                }
            }
            JsonArray cards = new JsonArray();
            float[] corners = new float[12];
            for (int i = 0; i < dust.bits.count(); i++) {
                float thick = dust.bits.card(i, 1, ex, ey, ez, right, up, corners);
                if (thick <= 0) {
                    continue;
                }
                JsonArray card = new JsonArray(), where = new JsonArray();
                for (int k = 0; k < 12; k++) {
                    where.add((float) (corners[k] + (k % 3 == 0 ? ex : k % 3 == 1 ? ey : ez)));
                }
                card.add(where);
                card.add("antcolonies:particle/drylands_dust_" + DustBits.PICTURES[dust.bits.picture[i]]);
                for (int shift = 16; shift >= 0; shift -= 8) {
                    card.add((dust.bits.colour[i] >> shift & 255) / 255F);
                }
                card.add(thick);
                cards.add(card);
            }
            scene.add("cards", cards);
            Files.writeString(root.resolve("savanna/build/blowing_dust_" + (gust == LULL ? "lull" : "gust") + ".json"), scene.toString());
            System.out.printf(Locale.ROOT, "scene at gust %.2f: %d bits%n", gust, dust.bits.count());
        }
    }

    /** A drawn scene's land as the dust would find it: its blocks and boxes by their names. */
    private static DustGround sceneGround(JsonObject scene) {
        Map<Long, DustGround.Column> columns = new HashMap<>();
        DustGround.Column none = new DustGround.Column();
        for (JsonElement e : scene.getAsJsonArray("blocks")) {
            JsonArray b = e.getAsJsonArray();
            String name = b.get(3).getAsString().replaceFirst(".*/", "");
            DustGround.Column c = columns.computeIfAbsent(key(b.get(0).getAsInt(), b.get(2).getAsInt()), k -> new DustGround.Column());
            boolean bare = name.startsWith("hardpan") || name.startsWith("dust_earth") || name.startsWith("pebble_grit") || name.startsWith("alkali_pan");
            double y = b.get(1).getAsInt();
            if (name.startsWith("dust_drift_height_")) {
                int px = Integer.parseInt(name.substring("dust_drift_height_".length()));
                c.pile = px / 2;
                raise(c, y + px / 16.0);
            } else if (bare || !name.contains("grass") && !name.contains("twig") && !name.contains("cobble") && !name.contains("bone") && !name.contains("skull")) {
                if (!c.known() || y + 1 > c.top) {
                    c.dusty = bare;
                }
                raise(c, y + 1);
            }
        }
        for (JsonElement e : scene.getAsJsonArray("boxes")) {
            JsonArray b = e.getAsJsonArray();
            String name = b.get(6).getAsString();
            DustGround.Column c = columns.get(key((int) Math.floor(b.get(0).getAsDouble() + 1e-6), (int) Math.floor(b.get(2).getAsDouble() + 1e-6)));
            if (c == null || name.contains("dust_earth")) {
                continue;
            }
            if (name.contains("stone")) {
                c.stands = DustGround.Stands.ROCK;
            } else if (b.get(1).getAsDouble() > c.top + 0.3) {
                continue; // (a bough overhead)
            } else {
                c.stands = DustGround.Stands.WOOD;
            }
            c.dusty = false;
            raise(c, b.get(4).getAsDouble());
        }
        return (x, z) -> columns.getOrDefault(key(x, z), none);
    }

    private static void raise(DustGround.Column c, double top) {
        c.top = c.known() ? Math.max(c.top, top) : top;
    }

    private static long key(int x, int z) {
        return (long) x << 32 | z & 0xFFFFFFFFL;
    }
}
