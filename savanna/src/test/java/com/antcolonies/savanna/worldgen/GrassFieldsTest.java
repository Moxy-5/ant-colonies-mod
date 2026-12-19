package com.antcolonies.savanna.worldgen;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.image.BufferedImage;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;

import javax.imageio.ImageIO;

import com.antcolonies.savanna.worldgen.GrassFields.Plant;

import org.junit.jupiter.api.Test;

/**
 * The dry savanna's fields and trails ({@link GrassFields}; the drylands, step 2) drawn and counted, with no game
 * running.
 *
 * <p>{@code references/drylands/fields_map.png}: 768 by 512 blocks, a pixel a block, the dryness number rising from 0.56
 * at the left edge (the dry savanna begins at about 0.61) to 0.80 a third of the way across and on. Look at it after any
 * change to the rule. Counted over many places: how much of the turf is grass, how much of it tall and green, and that a
 * trail is always open and leads on.
 */
class GrassFieldsTest {
    private static final long[] SEEDS = {1, 7, 424242, 20261212, -3635740773639857461L};
    private static final int[] GROUND = {0xB98B42, 0xA5713B, 0xA04E31}; // straw turf, ochre, red earth
    private static final int[] SHORT = {0xA8BC4D, 0xD2AE4F, 0xE4BA5A}, TALL = {0xC2D164, 0xE8C669, 0xFCE5A0}; // green, drying, dry

    @Test
    void theRuleDrawnAsAMap() throws Exception {
        int w = 768, h = 512;
        BufferedImage map = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
        for (int x = 0; x < w; x++) {
            double dry = Math.min(0.80, 0.56 + 0.24 * x / (w / 3.0));
            for (int z = 0; z < h; z++) {
                DryGround.Kind kind = DryGround.kind(20261212L, x, z, dry);
                Plant plant = kind == DryGround.Kind.TURF ? GrassFields.plant(20261212L, x, z, dry) : Plant.NONE;
                map.setRGB(x, z, plant == Plant.NONE ? GROUND[kind.ordinal()]
                        : GrassFields.lasting(20261212L, x, z, false) ? (plant == Plant.TALL ? 0x9CA860 : 0x848F4E)
                        : (plant == Plant.TALL ? TALL : SHORT)[GrassFields.dried(20261212L, x, z, false)]);
            }
        }
        Path at = Path.of("").toAbsolutePath();
        while (!Files.exists(at.resolve("settings.gradle"))) {
            at = at.getParent();
        }
        Files.createDirectories(at.resolve("references/drylands"));
        ImageIO.write(map, "png", at.resolve("references/drylands/fields_map.png").toFile());
    }

    /** Grass on about two thirds of the turf (the look the user approved has 65 to 72%), mostly short, nearly all gold. */
    @Test
    void theFieldsCoverAboutTwoThirdsOfTheTurfNearlyAllOfItGold() {
        int n = 768;
        long turf = 0, shorts = 0, talls = 0, gold = 0, green = 0, shadeGreen = 0, all = 0, lasting = 0, shadeLasting = 0, tallLasting = 0;
        double leastGreen = 1, mostGreen = 0;
        double least = 1, most = 0;
        for (long seed : SEEDS) {
            for (int ox = 0; ox < n; ox += 64) {
                for (int oz = 0; oz < n; oz += 64) {
                    int here = 0, grass = 0, fresh = 0;
                    for (int x = ox; x < ox + 64; x++) {
                        for (int z = oz; z < oz + 64; z++) {
                            all++;
                            if (DryGround.kind(seed, x, z, 0.8) != DryGround.Kind.TURF) {
                                continue;
                            }
                            here++;
                            Plant plant = GrassFields.plant(seed, x, z, 0.8);
                            if (plant == Plant.NONE) {
                                continue;
                            }
                            grass++;
                            shorts += plant == Plant.SHORT ? 1 : 0;
                            talls += plant == Plant.TALL ? 1 : 0;
                            boolean stays = GrassFields.lasting(seed, x, z, false);
                            lasting += stays ? 1 : 0;
                            fresh += stays ? 1 : 0;
                            tallLasting += stays && plant == Plant.TALL ? 1 : 0;
                            shadeLasting += GrassFields.lasting(seed, x, z, true) ? 1 : 0;
                            int dried = GrassFields.dried(seed, x, z, false);
                            gold += !stays && dried == 2 ? 1 : 0;
                            green += dried == 0 ? 1 : 0;
                            shadeGreen += GrassFields.dried(seed, x, z, true) == 0 ? 1 : 0;
                        }
                    }
                    turf += here;
                    least = Math.min(least, grass / (double) here);
                    most = Math.max(most, grass / (double) here);
                    leastGreen = Math.min(leastGreen, fresh / (double) Math.max(1, grass));
                    mostGreen = Math.max(mostGreen, fresh / (double) Math.max(1, grass));
                }
            }
        }
        double plants = shorts + talls, cover = plants / turf, chunk = 256.0 / all;
        System.out.printf("[grass fields] grass on %.1f%% of the turf (64 block squares: %.0f to %.0f%%); a chunk: %.0f short, %.1f tall;"
                + " gold %.1f%%, green %.1f%% (in shade %.1f%%)%n", 100 * cover, 100 * least, 100 * most, shorts * chunk, talls * chunk,
                100 * gold / plants, 100 * green / plants, 100 * shadeGreen / plants);
        System.out.printf("[grass fields] lasting green %.1f%% of the grass (in shade %.1f%%; 64 block squares: %.0f to %.0f%%), %.1f tufts a chunk, %.1f of them tall%n",
                100 * lasting / plants, 100 * shadeLasting / plants, 100 * leastGreen, 100 * mostGreen, lasting * chunk, tallLasting * chunk);
        assertTrue(cover > 0.55 && cover < 0.75, "grass on this much of the turf: " + cover);
        assertTrue(least < 0.45 && most > 0.75, "no thin land or no sea of grass: 64 block squares from " + least + " to " + most);
        assertTrue(talls / plants > 0.04 && talls / plants < 0.15, "tall plants among the grass: " + talls / plants);
        assertTrue(gold / plants > 0.70 && gold / plants < 0.85, "gold among the grass: " + gold / plants);
        // the plains' lasting green, the grazers' food there: about a fifth of the grass, in patches (some squares nearly none, some a third and more)
        assertTrue(lasting / plants > 0.15 && lasting / plants < 0.25, "lasting green among the grass: " + lasting / plants);
        assertTrue(leastGreen < 0.05 && mostGreen > 0.33, "the lasting green is not in patches: 64 block squares from " + leastGreen + " to " + mostGreen);
        assertTrue(shadeLasting > 1.5 * lasting, "a tree's shade has no more lasting green");
        assertTrue(shadeGreen > 2 * green, "a tree's shade is not greener");
    }

    /**
     * Trails are there, open and go somewhere: none with a plant on it; one within a short walk of anywhere; and one can
     * walk the trails alone from one side of a square 256 blocks across to the opposite one, nearly always.
     */
    @Test
    void theTrailsAreOpenAndLeadOnAcrossTheLand() {
        int n = 256, squares = 0, crossed = 0;
        long trail = 0, all = 0, worn = 0;
        double away = 0;
        int farthest = 0;
        for (long seed : SEEDS) {
            for (int at = 0; at < 6; at++) {
                int ox = at * 1000, oz = at * -700;
                boolean[] open = new boolean[n * n];
                for (int i = 0; i < n * n; i++) {
                    int x = ox + i / n, z = oz + i % n;
                    open[i] = GrassFields.fromTrail(seed, x, z) < 0;
                    all++;
                    if (open[i]) {
                        trail++;
                        assertEquals(Plant.NONE, GrassFields.plant(seed, x, z, 0.8), "a plant stands on a trail");
                        worn += GrassFields.worn(seed, x, z, 0.8) ? 1 : 0;
                    }
                }
                squares++;
                crossed += crosses(open, n, true) || crosses(open, n, false) ? 1 : 0;
                for (int steps : fromTrails(open, n)) {
                    away += steps;
                    farthest = Math.max(farthest, steps);
                }
            }
        }
        System.out.printf("[grass fields] trails: %.1f%% of the land, %.1f%% of it worn to earth; a 256 block square crossed on trails alone"
                + " %d of %d; from a trail %.0f blocks on average, %d at most%n", 100.0 * trail / all, 100.0 * worn / trail, crossed, squares, away / all, farthest);
        assertTrue(trail > 0.06 * all && trail < 0.2 * all, "trails are this much of the land: " + trail / (double) all);
        assertTrue(crossed >= 0.8 * squares, "only " + crossed + " of " + squares + " squares can be crossed on trails");
        assertTrue(away / all < 20, "land " + away / all + " blocks from a trail on average");
    }

    /** At the dry savanna's edge the fields come in thin, and there are no worn trails yet. */
    @Test
    void theFieldsComeInThinAtTheDrySavannasEdge() {
        int edge = 0, full = 0;
        for (int x = 0; x < 600; x++) {
            for (int z = 0; z < 600; z++) {
                edge += GrassFields.plant(7, x, z, 0.60) != Plant.NONE ? 1 : 0;
                full += GrassFields.plant(7, x, z, GrassFields.FIELDS_FULL) != Plant.NONE ? 1 : 0;
                assertTrue(!GrassFields.worn(7, x, z, GrassFields.FIELDS_FROM), "a worn trail where no field is");
            }
        }
        assertTrue(edge < 0.6 * full && edge > 0.1 * full, "at the edge " + edge + " plants, in full fields " + full);
    }

    private static boolean crosses(boolean[] open, int n, boolean alongX) {
        int[] step = new int[n * n];
        java.util.Arrays.fill(step, -1);
        ArrayDeque<Integer> queue = new ArrayDeque<>();
        for (int k = 0; k < n; k++) {
            int i = alongX ? k : k * n;
            if (open[i]) {
                step[i] = 0;
                queue.add(i);
            }
        }
        spread(open, n, step, queue);
        for (int k = 0; k < n; k++) {
            if (step[alongX ? (n - 1) * n + k : k * n + n - 1] >= 0) {
                return true;
            }
        }
        return false;
    }

    /** Every place's distance from the nearest trail, in steps (the eight ways). */
    private static int[] fromTrails(boolean[] open, int n) {
        int[] step = new int[n * n];
        java.util.Arrays.fill(step, -1);
        ArrayDeque<Integer> queue = new ArrayDeque<>();
        for (int i = 0; i < n * n; i++) {
            if (open[i]) {
                step[i] = 0;
                queue.add(i);
            }
        }
        spread(null, n, step, queue);
        return step;
    }

    /** Walks on from the places in the queue, over the given cells only (null: over everything). */
    private static void spread(boolean[] cells, int n, int[] step, ArrayDeque<Integer> queue) {
        while (!queue.isEmpty()) {
            int i = queue.poll();
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    int x = i / n + dx, z = i % n + dz;
                    if (x < 0 || z < 0 || x >= n || z >= n || step[x * n + z] >= 0 || cells != null && !cells[x * n + z]) {
                        continue;
                    }
                    step[x * n + z] = step[i] + 1;
                    queue.add(x * n + z);
                }
            }
        }
    }
}
