package com.antcolonies.savanna.worldgen;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.antcolonies.savanna.worldgen.DryGround.Kind;
import com.antcolonies.savanna.worldgen.GrassFields.Plant;

import java.awt.image.BufferedImage;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Random;

import javax.imageio.ImageIO;

import net.minecraft.world.level.biome.Climate;

import org.junit.jupiter.api.Test;

/**
 * The rocky steppe's ground and grass ({@link DryGround#steppe}, {@link GrassFields#steppe}; {@code
 * docs/plans/rocky-steppe.md}, step 1) drawn and counted, with no game running.
 *
 * <p>{@code references/drylands/steppe_map.png}: 400 by 260 blocks, three pixels a block, the land's border 40 blocks from
 * the left edge, gold plain before it. Look at it after any change to the rule.
 */
class RockySteppeTest {
    private static final long SEED = 20261215L;

    private static Path root() {
        Path at = Path.of("").toAbsolutePath();
        while (at != null && !Files.exists(at.resolve("settings.gradle"))) {
            at = at.getParent();
        }
        return at == null ? Path.of("").toAbsolutePath() : at;
    }

    private static Plant plant(long seed, int x, int z, double into, Kind kind) {
        return kind != Kind.TURF ? Plant.NONE : GrassFields.steppe(seed, x, z, 1, into);
    }

    private static boolean stones(int x, int z, double into, Kind kind) {
        return (kind == Kind.STEPPE || kind == Kind.GRIT) && DryGround.stones(SEED, x, z, into);
    }

    @Test
    void theRuleDrawnAsAMap() throws Exception {
        int w = 400, h = 260, big = 3;
        BufferedImage map = new BufferedImage(w * big, h * big, BufferedImage.TYPE_INT_RGB);
        for (int x = 0; x < w; x++) {
            for (int z = 0; z < h; z++) {
                double into = x - 40;
                Kind kind = DryGround.steppe(SEED, x, z, 1, into);
                int ground = switch (kind) {
                    case TURF -> 0xB98B42;
                    case OCHRE -> 0xA5713B;
                    case RED -> 0xA04E31;
                    case STEPPE -> 0xA5845B;
                    case GRIT -> 0xAF9673;
                    case PAVEMENT -> DryGround.lichen(SEED, x, z) ? 0x9A8A62 : 0x8C857C;
                    default -> 0xFF00FF;
                };
                Plant plant = plant(SEED, x, z, into, kind);
                int on = stones(x, z, into, kind) ? 0x5F5850 : plant == Plant.SHORT ? 0xE3B85C : plant == Plant.TALL ? 0xF6DC8C : ground;
                for (int px = 0; px < big; px++) {
                    for (int pz = 0; pz < big; pz++) {
                        map.setRGB(x * big + px, z * big + pz, px == 1 && pz == 1 || plant == Plant.TALL && px > 0 && pz > 0 ? on : ground);
                    }
                }
            }
        }
        Path out = root().resolve("references/drylands");
        Files.createDirectories(out);
        ImageIO.write(map, "png", out.resolve("steppe_map.png").toFile());
    }

    /**
     * A piece of the land written out for {@code tools/block_shot.js}, to look at with no game running: {@code
     * savanna/build/steppe_scene.json}, 120 by 120 blocks, the border 10 blocks from its west edge; its ground at y 0.
     * (The ragged edges between the grounds are drawn by the game's own code and are not in it.)
     */
    @Test
    void aPieceOfItWrittenOutToLookAt() throws Exception {
        StringBuilder blocks = new StringBuilder("{\"blocks\":[");
        Random dice = new Random(5);
        for (int x = 0; x < 120; x++) {
            for (int z = 0; z < 120; z++) {
                double into = x - 10;
                int wx = 30 + x, wz = 60 + z;
                Kind kind = DryGround.steppe(SEED, wx, wz, 1, into);
                put(blocks, x, 0, z, switch (kind) {
                    case TURF -> "straw_turf";
                    case OCHRE -> "ochre_earth";
                    case STEPPE -> "steppe_grit";
                    case GRIT -> "pebble_grit";
                    case PAVEMENT -> DryGround.lichen(SEED, wx, wz) ? "bedrock_pavement_lichen" : "bedrock_pavement";
                    default -> "red_earth";
                }, 90 * dice.nextInt(4));
                int turn = 90 * dice.nextInt(4), shape = dice.nextInt(4);
                if (stones(wx, wz, into, kind)) {
                    put(blocks, x, 1, z, "savanna_cobbles_" + dice.nextInt(3), turn);
                    continue;
                }
                String growth = new String[] {"green", "drying", "dry"}[GrassFields.dried(SEED, wx, wz, false)];
                switch (plant(SEED, wx, wz, into, kind)) {
                    case SHORT -> put(blocks, x, 1, z, "dry_grass_" + growth + (shape == 0 ? "" : "_" + shape), turn);
                    case TALL -> {
                        String which = growth + (shape % 3 == 0 ? "" : "_" + shape % 3);
                        put(blocks, x, 1, z, "tall_dry_grass_bottom_" + which, turn);
                        put(blocks, x, 2, z, "tall_dry_grass_top_" + which, turn);
                    }
                    default -> { }
                }
            }
        }
        blocks.setCharAt(blocks.length() - 1, ']');
        Path out = root().resolve("savanna/build");
        Files.createDirectories(out);
        Files.writeString(out.resolve("steppe_scene.json"), blocks.append('}'));
    }

    private static void put(StringBuilder to, int x, int y, int z, String model, int turn) {
        to.append('[').append(x).append(',').append(y).append(',').append(z).append(",\"antcolonies:block/").append(model).append("\",").append(turn).append("],");
    }

    /** The depth is in blocks by the nearest border, whichever it is, and round the corner of the flats and of the thornveld the farther of their two. */
    @Test
    void theDepthIsCountedInBlocks() {
        float cool = 0.27F, mild = (Drylands.FLATS_TO + Drylands.DRY_TO) / 2, thorny = -0.1F;
        for (double slope : new double[] {0.0004, 0.0015}) {
            var sea = DeadwoodFlatsTest.climate((x, z) -> cool, (x, z) -> mild, (x, z) -> Drylands.STEPPE_INLAND + slope * x);
            var wood = DeadwoodFlatsTest.climate((x, z) -> 0.25, (x, z) -> Drylands.DRY_TO - slope * z, (x, z) -> 0.8);
            var flats = DeadwoodFlatsTest.climate((x, z) -> cool, (x, z) -> Drylands.FLATS_TO + slope * z, (x, z) -> 0.8);
            var thorns = DeadwoodFlatsTest.climate((x, z) -> Drylands.THORNS_HOT - slope * x, (x, z) -> thorny, (x, z) -> 0.8);
            for (int d = -60; d <= 60; d += 10) {
                assertEquals(d, Drylands.intoSteppe(sea, d, 5), 1.5, "by the way inland, " + slope + " a block");
                assertEquals(d, Drylands.intoSteppe(wood, 5, d), 1.5, "by the woodland, " + slope + " a block");
                assertEquals(d, Drylands.intoSteppe(flats, 5, d), 1.5, "by the flats, " + slope + " a block");
                assertEquals(d, Drylands.intoSteppe(thorns, d, 5), 1.5, "by the thornveld, " + slope + " a block");
            }
        }
        var coast = DeadwoodFlatsTest.climate((x, z) -> cool, (x, z) -> mild, (x, z) -> 0.1);
        assertEquals(-Drylands.DEEP, Drylands.intoSteppe(coast, 0, 0), "steppe near the sea");
    }

    /** The biome table names steppe exactly where its number says, over the whole climate of the dry savanna. */
    @Test
    void theBiomeLiesWhereTheDepthNumberSays() {
        var table = new Climate.ParameterList<>(SavannaRegion.table(SavannaRegion.SHAPE));
        Random random = new Random(11);
        int steppe = 0, gold = 0;
        for (int i = 0; i < 60000; i++) {
            float t = random.nextFloat() * 0.7F, h = 0.1F - random.nextFloat() * 0.9F, c = 0.1F + random.nextFloat() * 0.8F;
            if (Math.min(Math.min(Math.abs(t - SavannaRegion.SHAPE.warmTo()), Math.abs(t - SavannaRegion.SHAPE.warmFrom())), Math.abs(c - Drylands.STEPPE_INLAND)) < 0.001F
                    || Math.min(Math.abs(t - Drylands.THORNS_HOT), Math.min(Math.abs(h - Drylands.THORNS_FROM), Math.abs(h - Drylands.DRY_TO))) < 0.001F
                    || Math.min(Math.abs(h - Drylands.FLATS_TO), Math.min(Math.abs(t - SavannaRegion.SHAPE.warmFrom() - Drylands.FLATS_EDGE),
                            Math.abs(t - SavannaRegion.SHAPE.warmTo() + Drylands.FLATS_EDGE))) < 0.001F) {
                continue; // (on a border: the table reads the climate in whole ten-thousandths)
            }
            var biome = table.findValue(Climate.target(t, h, c, -0.2F + random.nextFloat() * 0.9F, 0, -1 + 2 * random.nextFloat()));
            double in = Drylands.intoSteppe(DeadwoodFlatsTest.climate((x, z) -> t, (x, z) -> h, (x, z) -> c), 0, 0); // (flat climate: far in or far out)
            if (biome == Drylands.ROCKY_STEPPE) {
                steppe++;
                assertTrue(in > 0, "steppe at temperature " + t + ", humidity " + h + ", inland " + c);
            } else if (biome == Drylands.DRY_SAVANNA || biome == Drylands.DEADWOOD_FLATS || biome == Drylands.RED_THORNVELD || biome == Drylands.OPEN_WOODLAND) {
                gold += biome == Drylands.DRY_SAVANNA ? 1 : 0;
                assertTrue(in <= 0, biome.location() + " where the steppe lies: temperature " + t + ", humidity " + h + ", inland " + c);
            }
        }
        assertTrue(steppe > 2000 && gold > 1000, steppe + " looks found steppe, " + gold + " dry savanna");
    }

    /** Outside the land nothing changes. */
    @Test
    void thePlainIsUntouchedUpToTheBorder() {
        for (long seed : new long[] {1, 7, SEED}) {
            for (int x = -150; x < 150; x++) {
                for (int z = -150; z < 150; z++) {
                    for (double into : new double[] {0, -5}) {
                        assertEquals(DryGround.kind(seed, x, z, 0.9), DryGround.steppe(seed, x, z, 0.9, into), "the plain's ground changed");
                        assertEquals(GrassFields.plant(seed, x, z, 0.9), GrassFields.steppe(seed, x, z, 0.9, into), "the plain's grass changed");
                        assertTrue(!DryGround.stones(seed, x, z, into), "the steppe's stones on the plain");
                    }
                }
            }
        }
    }

    /** The ground's shares by how far in: turf goes softly over the fade, the granite comes last, always in its gravel. */
    @Test
    void itFadesOverFortyBlocksIntoGravelAndGranite() {
        int bands = 12;
        double[] turf = new double[bands], rock = new double[bands];
        long[] deep = new long[Kind.values().length];
        long all = 0, lichen = 0, grass = 0, stones = 0, rockByTurf = 0, rocks = 0;
        for (long seed : new long[] {1, 7, SEED}) {
            for (int band = 0; band < bands; band++) {
                double into = band == bands - 1 ? 60 : band * 4;
                for (int x = 0; x < 320; x++) {
                    for (int z = 0; z < 320; z++) {
                        Kind kind = DryGround.steppe(seed, x, z, 1, into);
                        turf[band] += (kind == Kind.TURF || kind == Kind.OCHRE || kind == Kind.RED) ? 1 / 307200.0 : 0;
                        rock[band] += kind == Kind.PAVEMENT ? 1 / 307200.0 : 0;
                        if (band == bands - 1) {
                            all++;
                            deep[kind.ordinal()]++;
                            grass += plant(seed, x, z, into, kind) != Plant.NONE ? 1 : 0;
                            stones += kind != Kind.TURF && kind != Kind.PAVEMENT && DryGround.stones(seed, x, z, into) ? 1 : 0;
                            if (kind == Kind.PAVEMENT) {
                                rocks++;
                                lichen += DryGround.lichen(seed, x, z) ? 1 : 0;
                                rockByTurf += DryGround.steppe(seed, x + 1, z, 1, into) == Kind.TURF || DryGround.steppe(seed, x, z + 1, 1, into) == Kind.TURF ? 1 : 0;
                            }
                        }
                    }
                }
            }
        }
        StringBuilder said = new StringBuilder("[rocky steppe] every 4 blocks in, the plain's own ground / granite:");
        for (int b = 0; b < bands; b++) {
            said.append(String.format(" %.0f/%.0f", 100 * turf[b], 100 * rock[b]));
        }
        double pave = deep[Kind.PAVEMENT.ordinal()] / (double) all, gravel = deep[Kind.STEPPE.ordinal()] / (double) all, small = deep[Kind.GRIT.ordinal()] / (double) all;
        said.append(String.format("; deep in: granite %.1f%% (lichen on %.0f%% of it), gravel %.1f%%, small stones %.1f%%, turf %.1f%%, grass on %.1f%%, loose stones on %.1f%%",
                100 * pave, 100.0 * lichen / rocks, 100 * gravel, 100 * small, 100 * turf[bands - 1], 100.0 * grass / all, 100.0 * stones / all));
        System.out.println(said);
        for (int b = 1; b < bands; b++) {
            assertTrue(turf[b] <= turf[b - 1] + 0.01 && turf[b - 1] - turf[b] < 0.2, "the turf does not go softly: " + said);
        }
        assertTrue(rock[1] < 0.005 && rock[bands - 1] > 0.18 && rock[bands - 1] < 0.36, "the granite: " + said);
        assertTrue(gravel > 0.4 && small > 0.06 && small < 0.25 && turf[bands - 1] > 0.02 && turf[bands - 1] < 0.15, "the deep land: " + said);
        assertTrue(lichen > 0.25 * rocks && lichen < 0.55 * rocks, "the lichen: " + said);
        assertTrue(rockByTurf < rocks / 200, rockByTurf + " of " + rocks + " granite blocks lie against turf");
    }

    /** What the rule costs a chunk of new land, beside the gold plain's own (said, not judged: the machine may be busy). */
    @Test
    void theRuleIsQuick() {
        long[] took = new long[2];
        int seen = 0;
        for (int round = 0; round < 6; round++) {
            for (int which = 0; which < 2; which++) {
                long from = System.nanoTime();
                for (int x = 0; x < 320; x++) {
                    for (int z = 0; z < 320; z++) {
                        double into = which == 0 ? 0 : 60;
                        Kind kind = DryGround.steppe(round, x, z, 1, into);
                        seen += plant(round, x, z, into, kind).ordinal() + (DryGround.stones(round, x, z, into) ? 1 : 0);
                    }
                }
                took[which] = System.nanoTime() - from;
            }
        }
        System.out.printf("[rocky steppe] the ground and grass rules for a chunk: the plain %.3f ms, the steppe %.3f ms (%d)%n", took[0] / 400e6, took[1] / 400e6, seen);
    }
}
