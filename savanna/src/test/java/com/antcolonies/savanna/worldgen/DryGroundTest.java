package com.antcolonies.savanna.worldgen;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.image.BufferedImage;
import java.nio.file.Files;
import java.nio.file.Path;

import javax.imageio.ImageIO;

import org.junit.jupiter.api.Test;

/**
 * The dry savanna's ground rule ({@link DryGround}; the drylands, step 2) drawn and counted, with no game running.
 *
 * <p>{@code references/drylands/ground_map.png}: 768 by 512 blocks, a pixel a block, the dryness number rising from
 * 0.45 at the left edge to 1 at the right (so the turf's turn to straw and the openings' start are both in it), in
 * the grounds' own colours. Look at it after any change to the rule. Counted: nothing bare in the woodland, all straw
 * in dry land, the gold plain mostly turf with small openings, thorn country about a fifth red, the rims and the stony part.
 */
class DryGroundTest {
    private static final long SEED = 20261212L;
    private static final int[] PAINT = {0xCCB060, 0xB68B50, 0xA87C54, 0xAE5838}; // straw turf, ochre, stony, red earth
    private static final int GRASS = 0x6E6931; // Minecraft's grass block in the savanna's colour

    private static Path root() {
        Path at = Path.of("").toAbsolutePath();
        while (at != null && !Files.exists(at.resolve("settings.gradle"))) {
            at = at.getParent();
        }
        return at == null ? Path.of("").toAbsolutePath() : at;
    }

    @Test
    void theRuleDrawnAsAMap() throws Exception {
        int w = 768, h = 512;
        BufferedImage map = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
        for (int x = 0; x < w; x++) {
            double dry = 0.45 + 0.55 * x / (w - 1);
            for (int z = 0; z < h; z++) {
                DryGround.Kind kind = DryGround.kind(SEED, x, z, dry);
                map.setRGB(x, z, kind != DryGround.Kind.TURF ? PAINT[kind.ordinal()]
                        : DryGround.straw(SEED, x, z, dry) ? PAINT[0] : GRASS);
            }
        }
        Path out = root().resolve("references/drylands");
        Files.createDirectories(out);
        ImageIO.write(map, "png", out.resolve("ground_map.png").toFile());
    }

    @Test
    void theWoodlandIsUntouchedAndDryLandIsAllStraw() {
        for (int x = -200; x < 200; x += 3) {
            for (int z = -200; z < 200; z += 3) {
                assertEquals(DryGround.Kind.TURF, DryGround.kind(SEED, x, z, DryGround.OPEN_FROM), "an opening where none begins");
                assertTrue(!DryGround.straw(SEED, x, z, DryGround.STRAW_FROM), "straw turf in the woodland");
                assertTrue(DryGround.straw(SEED, x, z, DryGround.STRAW_FULL), "Minecraft's grass in dry land");
            }
        }
    }

    @Test
    void theGoldPlainIsMostlyTurfAndThornCountryAFifthRed() {
        long[] plain = new long[4], thorn = new long[4];
        long plainAll = 0, thornAll = 0, all = 0;
        for (long seed : new long[] {1, 7, SEED}) {
            for (int x = 0; x < 1536; x++) {
                for (int z = 0; z < 1536; z++) {
                    double t = DryGround.thorn(seed, x, z);
                    all++;
                    if (t > 0 && t < 1) {
                        continue;
                    }
                    int kind = DryGround.kind(seed, x, z, 1.0).ordinal();
                    if (t == 0) {
                        plain[kind]++;
                        plainAll++;
                    } else {
                        thorn[kind]++;
                        thornAll++;
                    }
                }
            }
        }
        double plainBare = 1 - plain[0] / (double) plainAll, thornRed = thorn[3] / (double) thornAll;
        double thornShare = thornAll / (double) all, stony = (plain[2] + thorn[2]) / (double) (plain[2] + thorn[2] + plain[3] + thorn[3]);
        System.out.printf("[dry ground] gold plain: %.1f%% bare (red %.1f, ochre %.1f, stony %.1f); thorn country: red %.1f%%, ochre %.1f, stony %.1f,"
                + " turf %.1f; deep thorn country %.1f%% of dry land, gold plain %.1f%%; stony %.1f%% of the openings%n",
                100 * plainBare, 100.0 * plain[3] / plainAll, 100.0 * plain[1] / plainAll, 100.0 * plain[2] / plainAll,
                100 * thornRed, 100.0 * thorn[1] / thornAll, 100.0 * thorn[2] / thornAll, 100.0 * thorn[0] / thornAll,
                100 * thornShare, 100.0 * plainAll / all, 100 * stony);
        assertTrue(plainBare > 0.03 && plainBare < 0.15, "the gold plain's bare ground: " + plainBare);
        assertTrue(thornRed > 0.13 && thornRed < 0.28, "thorn country's red earth: " + thornRed);
        assertTrue(thornShare > 0.08 && thornShare < 0.35, "deep thorn country's share of dry land: " + thornShare);
        assertTrue(stony > 0.08 && stony < 0.3, "the stony part of the openings: " + stony);
    }
}
