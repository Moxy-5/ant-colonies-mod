package com.antcolonies.savanna.worldgen;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.image.BufferedImage;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Random;
import java.util.function.ToDoubleBiFunction;

import javax.imageio.ImageIO;

import com.antcolonies.savanna.worldgen.DryGround.Kind;
import com.antcolonies.savanna.worldgen.GrassFields.Plant;

import net.minecraft.util.KeyDispatchDataCodec;
import net.minecraft.world.level.biome.Climate;
import net.minecraft.world.level.levelgen.DensityFunction;
import net.minecraft.world.level.levelgen.DensityFunctions;

import org.junit.jupiter.api.Test;

/**
 * The deadwood flats' place, depth and fade ({@code docs/plans/deadwood-flats.md}, step 1) with no game running.
 *
 * <p>{@code references/drylands/flats_edge_map.png}: 480 by 300 blocks, 3 pixels a block, from 40 blocks outside the flats
 * at the left edge to 440 inside, the grounds and the plants in their own colours. Look at it after any change to the rule.
 */
class DeadwoodFlatsTest {
    private static final long[] SEEDS = {1, 7, 424242, 20261213, -3635740773639857461L};
    /** By {@link Kind}: straw turf, ochre, red, dust, hardpan, cracked, grit. */
    private static final int[] PAINT = {0xB98B42, 0xA5713B, 0x9F4D30, 0, 0, 0, 0, 0, /* (the thornveld's three, the steppe's two) */ 0xB48A57, 0xC6A779, 0xBB9C70, 0xAF9673};
    private static final int SHORT = 0xE4BA5A, TALL = 0xFCE5A0, CLIPPED = 0x8A5A1E;

    @Test
    void theFadeDrawnAsAMap() throws Exception {
        int w = 480, h = 300, scale = 3;
        BufferedImage map = new BufferedImage(w * scale, h * scale, BufferedImage.TYPE_INT_RGB);
        for (int x = 0; x < w; x++) {
            for (int z = 0; z < h; z++) {
                Kind kind = DryGround.kind(20261213L, x, z, 1, x - 40);
                Plant plant = kind == Kind.TURF ? GrassFields.plant(20261213L, x, z, 1, x - 40) : kind.flats() ? GrassFields.stubble(20261213L, x, z, x - 40) : Plant.NONE;
                for (int k = 0; k < scale * scale; k++) {
                    int px = k % scale, pz = k / scale;
                    boolean tuft = plant != Plant.NONE && px > 0 && pz > 0 && (plant == Plant.TALL || px < 2 && pz < 2);
                    map.setRGB(x * scale + px, z * scale + pz, !tuft ? PAINT[kind.ordinal()] : plant == Plant.TALL ? TALL : plant == Plant.CLIPPED ? CLIPPED : SHORT);
                }
            }
        }
        Path at = Path.of("").toAbsolutePath();
        while (!Files.exists(at.resolve("settings.gradle"))) {
            at = at.getParent();
        }
        Files.createDirectories(at.resolve("references/drylands"));
        ImageIO.write(map, "png", at.resolve("references/drylands/flats_edge_map.png").toFile());
    }

    /** Outside and on the border nothing changes; the turf and its grass thin out all the way; 46 blocks in there is none, only pan and dust, and in the open hardly a clipped tuft. */
    @Test
    void theGoldFadesOutOverFortyBlocks() {
        for (long seed : SEEDS) {
            for (int x = 0; x < 60; x++) {
                for (int z = 0; z < 60; z++) {
                    for (double out : new double[] {-30, 0}) {
                        assertEquals(DryGround.kind(seed, x, z, 1), DryGround.kind(seed, x, z, 1, out), "the plain's ground changed outside the flats");
                        assertEquals(GrassFields.plant(seed, x, z, 1), GrassFields.plant(seed, x, z, 1, out), "the plain's grass changed outside the flats");
                    }
                }
            }
        }
        double lastTurf = 1, lastGrass = 1;
        StringBuilder said = new StringBuilder("[deadwood flats] blocks in: turf / grass and tufts / tall / clipped, of all blocks\n");
        for (int in = 2; in <= 62; in += 10) {
            int all = 0, turf = 0, grass = 0, tall = 0, clipped = 0, earths = 0;
            int[] kinds = new int[Kind.values().length];
            for (long seed : SEEDS) {
                for (int x = 0; x < 160; x++) {
                    for (int z = 0; z < 160; z++) {
                        Kind kind = DryGround.kind(seed, x, z, 1, in);
                        Plant plant = kind == Kind.TURF ? GrassFields.plant(seed, x, z, 1, in) : kind.flats() ? GrassFields.stubble(seed, x, z, in) : Plant.NONE;
                        all++;
                        kinds[kind.ordinal()]++;
                        turf += kind == Kind.TURF ? 1 : 0;
                        earths += kind == Kind.RED || kind == Kind.OCHRE ? 1 : 0;
                        grass += plant != Plant.NONE ? 1 : 0;
                        tall += plant == Plant.TALL ? 1 : 0;
                        clipped += plant == Plant.CLIPPED ? 1 : 0;
                    }
                }
            }
            double n = all;
            said.append(String.format("  %2d: %4.1f%% / %4.1f%% / %4.2f%% / %4.1f%%   %s%n", in, 100 * turf / n, 100 * grass / n, 100 * tall / n, 100 * clipped / n,
                    java.util.Arrays.toString(kinds)));
            assertTrue(turf / n <= lastTurf + 0.01 && grass / n <= lastGrass + 0.01, "more turf or grass " + in + " blocks in than 10 nearer the border");
            lastTurf = turf / n;
            lastGrass = grass / n;
            if (in == 2) {
                assertTrue(turf / n > 0.8, "the border is no longer gold: " + turf / n);
            }
            if (in > 46) {
                assertEquals(0, turf + earths, "turf or the plain's red earth " + in + " blocks in");
                assertTrue(clipped / n > 0.001 && clipped / n < 0.004 && clipped == grass, "tufts on the pan " + in + " blocks in: " + clipped / n);
                assertTrue(kinds[Kind.HARDPAN.ordinal()] > 0.3 * n && kinds[Kind.CRACKED.ordinal()] > 0.1 * n && kinds[Kind.DUST.ordinal()] > 0.05 * n
                        && kinds[Kind.GRIT.ordinal()] > 0.01 * n, "the pan is not mostly hardpan with cracks, dust and grit: " + java.util.Arrays.toString(kinds));
            }
        }
        System.out.print(said);
    }

    /**
     * The tufts tucked in round what stands on the pan: thick beside it, thinner two blocks off, along a step only in stretches, none farther off;
     * and more to shelter a spot never takes its tuft away (or the grass would depend on which chunk was made first).
     */
    @Test
    void theLastGrassIsTuckedInRoundCover() {
        int all = 0, beside = 0, off = 0, step = 0, offStep = 0;
        for (long seed : SEEDS) {
            for (int x = 0; x < 300; x++) {
                for (int z = 0; z < 300; z++) {
                    boolean at = GrassFields.tucked(seed, x, z, 1, 3), by = GrassFields.tucked(seed, x, z, 2, 3), under = GrassFields.tucked(seed, x, z, 3, 1),
                            near = GrassFields.tucked(seed, x, z, 3, 2);
                    all++;
                    beside += at ? 1 : 0;
                    off += by ? 1 : 0;
                    step += under ? 1 : 0;
                    offStep += near ? 1 : 0;
                    assertTrue(!GrassFields.tucked(seed, x, z, 3, 3), "a tuft tucked in by nothing");
                    assertTrue((!by || at) && (!near || under), "a tuft goes when its shelter comes nearer");
                    assertTrue(GrassFields.tucked(seed, x, z, 1, 1) == (at || under) && GrassFields.tucked(seed, x, z, 2, 1) == (by || under), "shelters do not add up");
                }
            }
        }
        double n = all;
        System.out.printf("[deadwood flats] tufts tucked in: %.1f%% beside a rock or trunk, %.1f%% two off; %.1f%% under a step, %.1f%% two off%n", 100 * beside / n, 100 * off / n,
                100 * step / n, 100 * offStep / n);
        assertTrue(beside > 0.3 * n && beside < 0.5 * n && off > 0.1 * n && off < 0.3 * n && step > 0.04 * n && step < 0.15 * n && offStep < step / 2.0, "the shares are not those asked for");
    }

    /** A climate made of three sums, for the depth number. */
    private record Made(ToDoubleBiFunction<Integer, Integer> sum) implements DensityFunction.SimpleFunction {
        @Override
        public double compute(FunctionContext at) {
            return sum.applyAsDouble(at.blockX(), at.blockZ());
        }

        @Override
        public double minValue() {
            return -2;
        }

        @Override
        public double maxValue() {
            return 2;
        }

        @Override
        public KeyDispatchDataCodec<? extends DensityFunction> codec() {
            throw new UnsupportedOperationException();
        }
    }

    /** A climate made up for a test (the red thornveld's too). */
    static Climate.Sampler climate(ToDoubleBiFunction<Integer, Integer> temperature, ToDoubleBiFunction<Integer, Integer> humidity,
            ToDoubleBiFunction<Integer, Integer> inland) {
        return new Climate.Sampler(new Made(temperature), new Made(humidity), new Made(inland), DensityFunctions.zero(), DensityFunctions.zero(),
                DensityFunctions.zero(), List.of());
    }

    /** The depth is in blocks whether the climate changes fast or slowly, by the nearest of the three borders, and a small hollow is never deep. */
    @Test
    void theDepthIsCountedInBlocks() {
        for (double slope : new double[] {0.0004, 0.0015, 0.006}) {
            Climate.Sampler dry = climate((x, z) -> 0.3, (x, z) -> Drylands.FLATS_TO - slope * (0.8 * x + 0.6 * z), (x, z) -> 0.5);
            Climate.Sampler warm = climate((x, z) -> SavannaRegion.SHAPE.warmFrom() + Drylands.FLATS_EDGE + Math.min(slope, 0.003) * x, (x, z) -> -0.7, (x, z) -> 0.5);
            Climate.Sampler sea = climate((x, z) -> 0.3, (x, z) -> -0.7, (x, z) -> Drylands.FLATS_FROM + slope * z);
            for (int d = 0; d <= 60; d += 10) {
                assertEquals(Math.min(64, 1.4 * d), Drylands.intoFlats(dry, d, d), 1.5, "by the humidity, " + slope + " a block");
                assertEquals(d, Drylands.intoFlats(warm, d, 5), 1, "by the temperature, " + slope + " a block");
                assertEquals(d, Drylands.intoFlats(sea, 5, d), 1, "by the sea, " + slope + " a block");
            }
            assertTrue(Drylands.intoFlats(dry, -10, 0) < 0 && Drylands.intoFlats(warm, -10, 0) < 0 && Drylands.intoFlats(sea, 0, -10) < 0, "outside is inside");
        }
        for (int radius : new int[] {15, 30, 100}) {
            Climate.Sampler hollow = climate((x, z) -> 0.3, (x, z) -> Drylands.FLATS_TO - 1e-5 * (radius * radius - x * x - z * z), (x, z) -> 0.5);
            for (int r = 0; r <= radius; r++) {
                double into = Drylands.intoFlats(hollow, r, 0);
                assertTrue(into >= -0.01 && into <= 1.35 * (radius - r) + 1, "a hollow " + radius + " blocks round, " + (radius - r) + " blocks from its border: " + into);
            }
        }
    }

    /** The biome table names flats, and the red thornveld, exactly where their numbers say, and takes the dry savanna's land for them, nobody else's. */
    @Test
    void theBiomeLiesWhereTheDepthNumberSays() {
        var table = new Climate.ParameterList<>(SavannaRegion.table(SavannaRegion.SHAPE));
        Random random = new Random(7);
        int flats = 0, dry = 0, red = 0;
        for (int i = 0; i < 60000; i++) {
            float t = random.nextFloat() * 0.7F, h = -0.1F - random.nextFloat() * 0.9F, c = -0.3F + random.nextFloat() * 1.1F;
            var biome = table.findValue(Climate.target(t, h, c, -0.2F + random.nextFloat() * 0.9F, 0, -1 + 2 * random.nextFloat()));
            float in = Math.min(Math.min(Drylands.FLATS_TO - h, c - Drylands.FLATS_FROM),
                    Math.min(t - SavannaRegion.SHAPE.warmFrom() - Drylands.FLATS_EDGE, SavannaRegion.SHAPE.warmTo() - Drylands.FLATS_EDGE - t));
            float thorns = Math.min(t - Drylands.THORNS_HOT, Math.min(h - Drylands.THORNS_FROM, Drylands.DRY_TO - h));
            if (biome == Drylands.RED_THORNVELD) {
                red++;
                assertTrue(thorns > -0.001F && in < 0, "red thornveld at temperature " + t + ", humidity " + h + ", inland " + c);
            } else if (biome == Drylands.DEADWOOD_FLATS) {
                flats++;
                assertTrue(in > -0.001F, "flats at temperature " + t + ", humidity " + h + ", inland " + c);
            } else if (biome == Drylands.DRY_SAVANNA) {
                dry++;
                assertTrue(in < 0.001F, "dry savanna where the flats lie: temperature " + t + ", humidity " + h + ", inland " + c);
                assertTrue(thorns < 0.001F, "dry savanna where the red thornveld lies: temperature " + t + ", humidity " + h + ", inland " + c);
            }
        }
        assertTrue(flats > 2000 && dry > 2000 && red > 2000, flats + " looks found flats, " + dry + " dry savanna, " + red + " red thornveld");
    }
}
