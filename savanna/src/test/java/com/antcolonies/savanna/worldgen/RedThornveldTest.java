package com.antcolonies.savanna.worldgen;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.antcolonies.savanna.worldgen.DryGround.Kind;
import com.antcolonies.savanna.worldgen.GrassFields.Plant;

import java.awt.image.BufferedImage;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;

import javax.imageio.ImageIO;

import org.junit.jupiter.api.Test;

/**
 * The red thornveld's ground and grass ({@link DryGround#thornveld}, {@link GrassFields#thornveld}; {@code
 * docs/plans/red-thornveld.md}, step 1) drawn and counted, with no game running.
 *
 * <p>{@code references/drylands/thornveld_map.png}: 400 by 260 blocks, three pixels a block, the land's border 40 blocks from
 * the left edge, gold plain before it. Look at it after any change to the rule.
 */
class RedThornveldTest {
    private static final long SEED = 20261214L;
    private static final int[] GROUND = new int[Kind.values().length];

    static {
        GROUND[Kind.TURF.ordinal()] = 0xB98B42;
        GROUND[Kind.OCHRE.ordinal()] = 0xA5713B;
        GROUND[Kind.RED.ordinal()] = 0xA04E31;
        GROUND[Kind.PEBBLE.ordinal()] = 0x96492F;
        GROUND[Kind.RED_DUST.ordinal()] = 0xC2683F;
        GROUND[Kind.TRACKS.ordinal()] = 0xAE5A36;
    }

    private static Path root() {
        Path at = Path.of("").toAbsolutePath();
        while (at != null && !Files.exists(at.resolve("settings.gradle"))) {
            at = at.getParent();
        }
        return at == null ? Path.of("").toAbsolutePath() : at;
    }

    private static Plant plant(long seed, int x, int z, double into, Kind kind) {
        return kind == Kind.RED_DUST || kind == Kind.TRACKS ? Plant.NONE : GrassFields.thornveld(seed, x, z, 1, into, kind == Kind.TURF);
    }

    @Test
    void theRuleDrawnAsAMap() throws Exception {
        int w = 400, h = 260, big = 3;
        BufferedImage map = new BufferedImage(w * big, h * big, BufferedImage.TYPE_INT_RGB);
        for (int x = 0; x < w; x++) {
            for (int z = 0; z < h; z++) {
                double into = x - 40;
                Kind kind = DryGround.thornveld(SEED, x, z, 1, into);
                Plant plant = plant(SEED, x, z, into, kind);
                int drift = kind == Kind.RED_DUST || kind == Kind.TRACKS ? 0 : DryGround.redDrift(SEED, x, z, into);
                int ground = drift > 0 ? 0xCC7A50 : GROUND[kind.ordinal()];
                int[] plumes = {0xC25B78, 0xD39AA5, 0xDED2CC};
                int on = drift > 0 ? ground : switch (plant) {
                    case SHORT -> 0xE3B85C;
                    case TALL -> 0xF6DC8C;
                    case PLUME, TALL_PLUME -> plumes[GrassFields.plumeStage(SEED, x, z)];
                    default -> ground;
                };
                for (int px = 0; px < big; px++) {
                    for (int pz = 0; pz < big; pz++) {
                        boolean middle = px == 1 && pz == 1 || (plant == Plant.TALL || plant == Plant.TALL_PLUME) && px > 0 && pz > 0
                                || plant.plume() && px * pz == 0 && px + pz == 1;
                        map.setRGB(x * big + px, z * big + pz, middle ? on : ground);
                    }
                }
            }
        }
        for (int x0 = 0; x0 < w; x0 += 16) {
            for (int z0 = 0; z0 < h; z0 += 16) {
                for (ThornThickets.Plant p : ThornThickets.in(SEED, x0, z0, (x, z) -> x - 40)) {    // (its thickets: olive black thorns, greener sickle bushes, a red dot the flame lily)
                    boolean lily = p.kind() == ThornThickets.Kind.FLAME_LILY;
                    for (int px = lily ? 0 : -big; px < (lily ? big : 2 * big); px++) {
                        for (int pz = lily ? 0 : -big; pz < (lily ? big : 2 * big); pz++) {
                            int x = p.x() * big + px, z = p.z() * big + pz;
                            if (z < h * big) {
                                map.setRGB(x, z, lily ? 0xFF2010 : p.kind() == ThornThickets.Kind.SICKLE_BUSH ? 0x6F9A4A : 0x4C5A34);
                            }
                        }
                    }
                }
            }
        }
        Path out = root().resolve("references/drylands");
        Files.createDirectories(out);
        ImageIO.write(map, "png", out.resolve("thornveld_map.png").toFile());
    }

    /**
     * A piece of the land written out for {@code tools/block_shot.js}, to look at with no game running: {@code
     * savanna/build/thornveld_scene.json}, 120 by 120 blocks, the border 10 blocks from its west edge; its ground at y 0.
     * (The ragged edges between the grounds are drawn by the game's own code and are not in it.)
     */
    @Test
    void aPieceOfItWrittenOutToLookAt() throws Exception {
        StringBuilder blocks = new StringBuilder("{\"blocks\":[");
        java.util.Random dice = new java.util.Random(5);
        java.util.Set<Integer> under = new java.util.HashSet<>();           // the columns its thickets stand over
        java.util.List<ThornThickets.Plant> thorns = new java.util.ArrayList<>();
        for (int x0 = 16; x0 < 160; x0 += 16) {
            for (int z0 = 48; z0 < 192; z0 += 16) {
                for (ThornThickets.Plant p : ThornThickets.in(SEED, x0, z0, (x, z) -> x - 40)) {
                    int x = p.x() - 30, z = p.z() - 60;
                    if (x > 0 && z > 0 && x < 119 && z < 119) {
                        thorns.add(p);
                        for (int i = 0; i < 9; i++) {
                            if (p.kind() != ThornThickets.Kind.FLAME_LILY || i == 4) {
                                under.add((x - 1 + i % 3) * 120 + z - 1 + i / 3);
                            }
                        }
                    }
                }
            }
        }
        for (ThornThickets.Plant p : thorns) {
            String model = switch (p.kind()) {
                case BLACK_THORN -> "black_thorn/grown_" + dice.nextInt(3) + (dice.nextInt(3) == 0 ? "_flowering" : "_leafy");
                case SICKLE_BUSH -> "sickle_bush/grown_" + dice.nextInt(3) + new String[] {"_leafy", "_flowering", "_pods"}[dice.nextInt(3)];
                case FLAME_LILY -> "flame_lily/grown_4_flowering";
            };
            int turn = 90 * dice.nextInt(4);
            for (ThornThickets.Plant b : p.kind() == ThornThickets.Kind.FLAME_LILY ? thorns : java.util.List.<ThornThickets.Plant>of()) {
                int dx = b.x() - p.x(), dz = b.z() - p.z();
                if (b.kind() != ThornThickets.Kind.FLAME_LILY && Math.max(Math.abs(dx), Math.abs(dz)) == 2 && Math.abs(dx) + Math.abs(dz) <= 3) {
                    turn = Math.abs(dx) == 2 ? dx > 0 ? 90 : 270 : dz > 0 ? 180 : 0;    // (the climber leans north unturned)
                }
            }
            put(blocks, p.x() - 30, 1, p.z() - 60, model, turn);
        }
        for (int x = 0; x < 120; x++) {
            for (int z = 0; z < 120; z++) {
                double into = x - 10;
                Kind kind = DryGround.thornveld(SEED, 30 + x, 60 + z, 1, into);
                boolean hollow = kind == Kind.RED_DUST || kind == Kind.TRACKS;
                int pile = hollow ? 0 : DryGround.redDrift(SEED, 30 + x, 60 + z, into);
                put(blocks, x, 0, z, switch (kind) {
                    case TURF -> "straw_turf";
                    case OCHRE -> "ochre_earth";
                    case PEBBLE -> "red_earth_pebble";
                    case RED_DUST -> "red_dust_earth";
                    case TRACKS -> "red_dust_tracks";
                    default -> "red_earth";
                }, 0);
                if (under.contains(x * 120 + z)) {
                    continue;
                }
                if (pile > 0) {
                    put(blocks, x, 1, z, "red_dust_drift_height_" + 2 * pile, 0);
                    continue;
                }
                int turn = 90 * dice.nextInt(4), shape = dice.nextInt(4);
                String[] stages = {"fresh", "drying", "bleached"}, dry = {"green", "drying", "dry"};
                String stage = stages[GrassFields.plumeStage(SEED, 30 + x, 60 + z)], growth = dry[GrassFields.dried(SEED, 30 + x, 60 + z, false)];
                switch (plant(SEED, 30 + x, 60 + z, into, kind)) {
                    case SHORT, CLIPPED -> put(blocks, x, 1, z, "dry_grass_" + growth + (shape == 0 ? "" : "_" + shape), turn);
                    case TALL -> {
                        String which = growth + (shape % 3 == 0 ? "" : "_" + shape % 3);
                        put(blocks, x, 1, z, "tall_dry_grass_bottom_" + which, turn);
                        put(blocks, x, 2, z, "tall_dry_grass_top_" + which, turn);
                    }
                    case PLUME -> put(blocks, x, 1, z, "rose_plume_grass_" + stage + "_" + shape % 3, turn);
                    case TALL_PLUME -> {
                        put(blocks, x, 1, z, "tall_rose_plume_grass_lower_" + stage, turn);
                        put(blocks, x, 2, z, "tall_rose_plume_grass_upper_" + stage + "_" + shape % 2, turn);
                    }
                    case NONE -> { }
                }
            }
        }
        blocks.setCharAt(blocks.length() - 1, ']');
        Path out = root().resolve("savanna/build");
        Files.createDirectories(out);
        Files.writeString(out.resolve("thornveld_scene.json"), blocks.append('}'));
    }

    private static void put(StringBuilder to, int x, int y, int z, String model, int turn) {
        to.append('[').append(x).append(',').append(y).append(',').append(z).append(",\"antcolonies:block/").append(model).append("\",").append(turn).append("],");
    }

    /** What the rule costs a chunk of new land, beside the gold plain's own (said, not judged: the machine may be busy). */
    @Test
    void theRuleIsQuick() {
        long[] took = new long[2];
        int grown = 0;
        for (int round = 0; round < 6; round++) {
            for (int which = 0; which < 2; which++) {
                long from = System.nanoTime();
                for (int x = 0; x < 320; x++) {
                    for (int z = 0; z < 320; z++) {
                        double into = which == 0 ? 0 : 60;
                        Kind kind = DryGround.thornveld(round, x, z, 1, into);
                        grown += DryGround.redDrift(round, x, z, into) + plant(round, x, z, into, kind).ordinal();
                    }
                }
                took[which] = System.nanoTime() - from;
            }
        }
        System.out.printf("[red thornveld] the ground and grass rules for a chunk: the plain %.3f ms, the thornveld %.3f ms (%d)%n", took[0] / 400e6, took[1] / 400e6, grown);
    }

    /** The depth is in blocks by the nearest border, whichever it is: the hot side, the flats' side, the woodland's, the desert's. */
    @Test
    void theDepthIsCountedInBlocks() {
        float half = (Drylands.THORNS_FROM + Drylands.DRY_TO) / 2, hot = (Drylands.THORNS_HOT + SavannaRegion.SHAPE.warmTo()) / 2;
        for (double slope : new double[] {0.0003, 0.001}) {
            var cool = DeadwoodFlatsTest.climate((x, z) -> Drylands.THORNS_HOT + slope * x, (x, z) -> half, (x, z) -> 0.5);
            var desert = DeadwoodFlatsTest.climate((x, z) -> SavannaRegion.SHAPE.warmTo() - slope * z, (x, z) -> half, (x, z) -> 0.5);
            var dry = DeadwoodFlatsTest.climate((x, z) -> hot, (x, z) -> Drylands.THORNS_FROM + slope * (0.8 * x + 0.6 * z), (x, z) -> 0.5);
            var wood = DeadwoodFlatsTest.climate((x, z) -> hot, (x, z) -> Drylands.DRY_TO - slope * z, (x, z) -> 0.5);
            for (int d = -60; d <= 60; d += 10) {
                assertEquals(d, Drylands.intoThornveld(cool, d, 5), 1.5, "by the heat, " + slope + " a block");
                assertEquals(d, Drylands.intoThornveld(desert, 5, d), 1.5, "by the desert, " + slope + " a block");
                assertEquals(Math.max(-64, Math.min(64, 1.4 * d)), Drylands.intoThornveld(dry, d, d), 1.5, "by the flats' side, " + slope + " a block");
                assertEquals(d, Drylands.intoThornveld(wood, 5, d), 1.5, "by the woodland, " + slope + " a block");
            }
        }
    }

    /** Outside the land nothing changes, and the border itself cannot be seen. */
    @Test
    void thePlainIsUntouchedUpToTheBorder() {
        for (long seed : new long[] {1, 7, SEED}) {
            for (int x = -150; x < 150; x++) {
                for (int z = -150; z < 150; z++) {
                    Kind kind = DryGround.kind(seed, x, z, 0.9);
                    assertEquals(kind, DryGround.thornveld(seed, x, z, 0.9, 0), "the plain's ground changed");
                    assertEquals(kind, DryGround.thornveld(seed, x, z, 0.9, -5), "the plain's ground changed");
                    if (kind == Kind.TURF) {
                        assertEquals(GrassFields.plant(seed, x, z, 0.9), GrassFields.thornveld(seed, x, z, 0.9, 0, true), "the plain's grass changed");
                    }
                }
            }
        }
    }

    /** The ground's shares by how far in, the fade soft all the way, the deep land Neon's panorama. */
    @Test
    void itFadesOverFortyBlocksIntoNeonsMix() {
        int bands = 13;
        double[] turf = new double[bands], red = new double[bands], ochre = new double[bands];
        long plumes = 0, gold = 0, all = 0, dust = 0, tall = 0, trails = 0;
        double[] lies = new double[200_000];
        int n = 0;
        for (long seed : new long[] {1, 7, SEED}) {
            for (int band = 0; band < bands; band++) {
                double into = band == bands - 1 ? 60 : band * 4;
                for (int x = 0; x < 320; x++) {
                    for (int z = 0; z < 320; z++) {
                        Kind kind = DryGround.thornveld(seed, x, z, 1, into);
                        turf[band] += kind == Kind.TURF ? 1 : 0;
                        ochre[band] += kind == Kind.OCHRE ? 1 : 0;
                        red[band] += kind != Kind.TURF && kind != Kind.OCHRE ? 1 : 0;
                        if (band == bands - 1) {
                            Plant plant = plant(seed, x, z, into, kind);
                            all++;
                            plumes += plant.plume() ? 1 : 0;
                            gold += plant == Plant.SHORT || plant == Plant.TALL ? 1 : 0;
                            tall += plant == Plant.TALL ? 1 : 0;
                            dust += kind == Kind.RED_DUST || kind == Kind.TRACKS ? 1 : 0;
                            trails += GrassFields.fromTrail(seed, x, z, 1) < 0 ? 1 : 0;
                            if (n < lies.length && (x + z) % 2 == 0) {
                                lies[n++] = DryGround.lie(seed, x, z);
                            }
                        }
                    }
                }
            }
        }
        for (int band = 0; band < bands; band++) {
            double sum = turf[band] + red[band] + ochre[band];
            turf[band] /= sum;
            red[band] /= sum;
            ochre[band] /= sum;
            System.out.printf("[red thornveld] %s in: turf %.0f%%, ochre %.0f, red %.0f%n", band == bands - 1 ? "60" : band * 4, 100 * turf[band], 100 * ochre[band], 100 * red[band]);
        }
        Arrays.sort(lies, 0, n);
        System.out.printf("[red thornveld] deep in: trails %.1f%%, dust hollows %.2f%%, a chunk's gold tufts %.1f (%.1f tall), pink ones %.1f; the noise's shares 10 %.3f, 25 %.3f, 50 %.3f, 75 %.3f, 90 %.3f%n",
                100.0 * trails / all, 100.0 * dust / all, 256.0 * gold / all, 256.0 * tall / all, 256.0 * plumes / all,
                lies[n / 10], lies[n / 4], lies[n / 2], lies[n * 3 / 4], lies[n * 9 / 10]);
        int deep = bands - 1;
        assertTrue(Math.abs(red[deep] - 0.46) < 0.04 && Math.abs(ochre[deep] - 0.34) < 0.04 && Math.abs(turf[deep] - 0.20) < 0.04, "the deep land is not Neon's mix");
        for (int band = 1; band < deep; band++) {
            assertTrue(turf[band] < turf[band - 1] + 0.01 && turf[band - 1] - turf[band] < 0.14, "the turf goes in a step at " + band * 4 + " blocks in");
        }
    }

    /** Nothing grows on a trail, red meets turf only where the plain's own openings do, and each hollow lies whole, beside a trail. */
    @Test
    void trailsAreOpenAndHollowsLieBesideThem() {
        long hollows = 0, all = 0;
        for (long seed : new long[] {1, 7, SEED}) {
            for (int x = 0; x < 400; x++) {
                for (int z = 0; z < 400; z++) {
                    Kind kind = DryGround.thornveld(seed, x, z, 1, 64);
                    if (GrassFields.fromTrail(seed, x, z, 1) < 0) {
                        assertEquals(Plant.NONE, plant(seed, x, z, 64, kind), "a plant on a trail");
                        assertTrue(kind != Kind.TURF, "turf on a trail");
                    }
                    all++;
                    hollows += DryGround.hollow(seed, x, z) < 0.25 && DryGround.hollow(seed, x - 1, z) >= 0.25 && DryGround.hollow(seed, x, z - 1) >= 0.25 ? 1 : 0;
                }
            }
        }
        System.out.printf("[red thornveld] about one dust hollow to %.0f by %.0f blocks%n", Math.sqrt(all / (double) hollows), Math.sqrt(all / (double) hollows));
        assertTrue(hollows * 14400 > all && hollows * 3600 < all, hollows + " hollows over " + all + " blocks");
    }
}
