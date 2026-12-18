package com.antcolonies.savanna.gametest;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;

import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.worldgen.Drylands;
import com.antcolonies.savanna.worldgen.Highland;
import com.antcolonies.savanna.worldgen.HighlandCaves;
import com.antcolonies.savanna.worldgen.HighlandRivers;
import com.antcolonies.savanna.worldgen.SiteBiomes;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.biome.Climate;
import net.minecraft.world.level.biome.MultiNoiseBiomeSource;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** The highland's land ({@link Highland}, {@code docs/plans/highland.md}, step 2) on real seeds, read as world generation works it out. */
@GameTestHolder(SavannaMod.MODID)
@PrefixGameTestTemplate(false)
public class HighlandTests {
    /** A looked-at square's side in blocks. */
    private static final int SIDE = 112;

    /**
     * On each survey seed the rocky steppes stand well over the plain, the highest about as high as the page's; and on a square
     * of the way up inside one, column by column: no hole and no water, and all of it can be walked, never more than a block up
     * or down at a time (whole steppes: the shelves are stairs). Pictures of the squares go to {@code biome-maps/}.
     */
    @GameTest(template = "arena", timeoutTicks = 400, batch = "savanna_maps")
    public static void theLandClimbsToTheRockySteppe(GameTestHelper helper) {
        var level = helper.getLevel();
        var registries = level.registryAccess();
        StringBuilder report = new StringBuilder("[highland]");
        List<String> wrong = new ArrayList<>();
        int squares = 0, ledges = 0;
        for (long seed : SavannaWorldTests.GROUND_SEEDS) {
            MultiNoiseBiomeSource source = BiomeMaps.bigSavannaSource(registries, seed);
            BiomeMaps.Ground ground = BiomeMaps.ground(registries, source, seed, level);
            Climate.Sampler sampler = ground.random().sampler();
            List<Double> ups = new ArrayList<>(), plain = new ArrayList<>();
            List<BlockPos> climbs = new ArrayList<>();
            BlockPos top = null;
            double most = 0;
            for (int x = -BiomeMaps.HALF; x < BiomeMaps.HALF; x += 128) {
                for (int z = -BiomeMaps.HALF; z < BiomeMaps.HALF; z += 128) {
                    var land = SiteBiomes.at(source, sampler, x, z);
                    if (!land.is(Drylands.DRYLANDS)) {
                        continue;
                    }
                    double up = Highland.Columns.of(ground.random(), x, z).up(x, z);
                    if (land.is(Drylands.ROCKY_STEPPE)) {
                        ups.add(up);
                        if (up > most) {
                            most = up;
                            top = new BlockPos(x, 0, z);
                        }
                        if (up > 16 && up < 24) {
                            climbs.add(new BlockPos(x, 0, z)); // (whole steppes: the shelves are inside it)
                        }
                    } else if (up == 0) {
                        plain.add((double) ground.height(x, z));
                    }
                }
            }
            if (top == null || climbs.isEmpty()) {
                report.append(String.format("%n  seed %d: %d steppe spots, %d on the way up", seed, ups.size(), climbs.size()));
                continue;
            }
            ups.sort(null);
            plain.sort(null);
            BlockPos on = climbs.get(climbs.size() / 2);
            report.append(String.format("%n  seed %d: %d steppe spots up %.0f, middle %.0f, most %.0f (height %d at %s; the plain about %.0f)", seed, ups.size(),
                    ups.get(0), ups.get(ups.size() / 2), most, ground.height(top.getX(), top.getZ()), top.toShortString(), plain.isEmpty() ? 0 : plain.get(plain.size() / 2)));
            if (!plain.isEmpty() && Math.abs(ground.height(top.getX(), top.getZ()) - plain.get(plain.size() / 2) - most) > 9) {
                wrong.add("seed " + seed + ": the top does not stand as high as the rule says");
            }
            ledges += square(ground, seed, "climb", on, report, wrong);
            squares++;
        }
        SavannaMod.LOGGER.info(report.toString());
        helper.assertTrue(squares >= 2, "too few highlands: " + report);
        helper.assertTrue(ledges == 0, "the shelves step two blocks or more at once (they are stairs, a block at a time): " + report);
        helper.assertTrue(wrong.isEmpty(), wrong + " " + report);
        helper.succeed();
    }

    private static int square(BiomeMaps.Ground ground, long seed, String name, BlockPos middle, StringBuilder report, List<String> wrong) {
        int x0 = middle.getX() - SIDE / 2, z0 = middle.getZ() - SIDE / 2, wet = 0, steep = 0, stepped = 0, low = 999, high = -999;
        int[][] h = new int[SIDE][SIDE];
        long start = System.nanoTime();
        for (int i = 0; i < SIDE; i++) {
            for (int j = 0; j < SIDE; j++) {
                h[i][j] = ground.height(x0 + i, z0 + j);
                low = Math.min(low, h[i][j]);
                high = Math.max(high, h[i][j]);
                if ((i & 7) == 0 && (j & 7) == 0) {
                    wet += ground.generator().getBaseHeight(x0 + i, z0 + j, Heightmap.Types.WORLD_SURFACE_WG, ground.level(), ground.random()) != h[i][j] ? 1 : 0;
                }
            }
        }
        double ms = (System.nanoTime() - start) / 1e6 / SIDE / SIDE;
        int[] drops = new int[8];
        for (int i = 1; i < SIDE; i++) {
            for (int j = 1; j < SIDE; j++) {
                int d = Math.max(Math.abs(h[i][j] - h[i - 1][j]), Math.abs(h[i][j] - h[i][j - 1]));
                drops[Math.min(7, d)]++;
                steep = Math.max(steep, d);
                stepped += d >= 2 ? 1 : 0;
            }
        }
        // walked from its middle and its edges, a block up or down at a time: what is left is shut in by ledges
        boolean[][] seen = new boolean[SIDE][SIDE];
        ArrayDeque<int[]> queue = new ArrayDeque<>();
        for (int i = 0; i < SIDE; i++) {
            for (int[] from : new int[][] {{SIDE / 2, i}, {0, i}, {SIDE - 1, i}, {i, 0}, {i, SIDE - 1}}) {
                if (!seen[from[0]][from[1]]) {
                    seen[from[0]][from[1]] = true;
                    queue.add(from);
                }
            }
        }
        int walked = 0;
        while (!queue.isEmpty()) {
            int[] at = queue.poll();
            walked++;
            for (int[] to : new int[][] {{at[0] + 1, at[1]}, {at[0] - 1, at[1]}, {at[0], at[1] + 1}, {at[0], at[1] - 1}}) {
                if (to[0] >= 0 && to[1] >= 0 && to[0] < SIDE && to[1] < SIDE && !seen[to[0]][to[1]] && Math.abs(h[to[0]][to[1]] - h[at[0]][at[1]]) <= 1) {
                    seen[to[0]][to[1]] = true;
                    queue.add(to);
                }
            }
        }
        String line = String.format("%s at %s: heights %d to %d, steps %s, %d columns under a ledge, walked %.1f%%, %d wet, %.2f ms a column", name,
                middle.toShortString(), low, high, java.util.Arrays.toString(drops), stepped, 100.0 * walked / SIDE / SIDE, wet, ms);
        report.append("\n    ").append(line);
        if (steep > 4 || wet > 0 || walked < 0.99 * SIDE * SIDE) {
            wrong.add("seed " + seed + " " + line);
        }
        int big = 4;
        var image = new java.awt.image.BufferedImage(SIDE * big, SIDE * big, java.awt.image.BufferedImage.TYPE_INT_RGB);
        for (int i = 0; i < SIDE; i++) {
            for (int j = 0; j < SIDE; j++) {
                int slope = h[Math.max(0, i - 1)][j] + h[i][Math.max(0, j - 1)] - 2 * h[i][j];
                double light = Math.max(0.3, Math.min(1.3, 0.75 + 0.02 * (h[i][j] - (low + high) / 2.0) - 0.16 * slope));
                int rgb = (int) Math.min(255, 0xc0 * light) << 16 | (int) Math.min(255, 0x9c * light) << 8 | (int) (0x58 * light);
                for (int k = 0; k < big * big; k++) {
                    image.setRGB(i * big + k % big, j * big + k / big, rgb);
                }
            }
        }
        try {
            var folder = FMLPaths.GAMEDIR.get().resolve("biome-maps");
            java.nio.file.Files.createDirectories(folder);
            javax.imageio.ImageIO.write(image, "png", folder.resolve("highland_" + name + "_" + seed + ".png").toFile());
        } catch (java.io.IOException e) {
            SavannaMod.LOGGER.warn("[highland] no picture: {}", e.toString());
        }
        return stepped;
    }

    /** A looked-at stretch of river: so many chunks to each side of its middle one. */
    private static final int CHUNKS = 3;

    /**
     * Whole steppes, step 3: on each survey seed every rocky steppe has its one river, born high on its hill, always down, its
     * great falls inside the steppe; one that runs on to the savanna's river comes down to its water (level with it, where the
     * world's own land lies low), the others end in a pool. Nearly all: a fall just past the edge and an end on higher land are counted and told.
     */
    @GameTest(template = "arena", timeoutTicks = 400, batch = "savanna_maps")
    public static void everySteppeHasItsOneRiver(GameTestHelper helper) {
        var level = helper.getLevel();
        var registries = level.registryAccess();
        StringBuilder report = new StringBuilder("[steppe rivers]");
        List<String> wrong = new ArrayList<>();
        int all = 0, met = 0, low = 0, outside = 0, falls = 0;
        for (long seed : SavannaWorldTests.GROUND_SEEDS) {
            MultiNoiseBiomeSource source = BiomeMaps.bigSavannaSource(registries, seed);
            BiomeMaps.Ground ground = BiomeMaps.ground(registries, source, seed, level);
            HighlandRivers rivers = Highland.rivers(ground.random());
            com.antcolonies.savanna.worldgen.Steppes steppes = com.antcolonies.savanna.worldgen.Steppes.of(ground.random().sampler());
            helper.assertTrue(rivers != null && steppes != null, "no steppes in this world at all");
            java.util.Set<com.antcolonies.savanna.worldgen.Steppes.Steppe> found = new java.util.LinkedHashSet<>();
            for (int x = -BiomeMaps.HALF; x <= BiomeMaps.HALF; x += 1024) {
                for (int z = -BiomeMaps.HALF; z <= BiomeMaps.HALF; z += 1024) {
                    found.addAll(steppes.within(x, z, 1024));
                }
            }
            for (var s : found) {
                HighlandRivers.Own own = rivers.ownOf(s);
                String name = "the river of the steppe at " + s.x + " " + s.z + " of seed " + seed;
                int landAtEnd = rivers.top(own.endX(), own.endZ());
                all++;
                falls += own.falls();
                outside += own.fallsOutside();
                if (own.rises()) {
                    wrong.add(name + " runs up");
                }
                if (own.spring() < 15 || own.falls() < 2) {
                    wrong.add(name + " is born at " + own.spring() + " over the plain and has " + own.falls() + " great falls");
                }
                if (own.met()) {
                    met++;
                    low += own.end() == HighlandRivers.SEA - 69 ? 1 : 0;
                }
                report.append(String.format("%n  seed %d steppe %d %d: %d blocks, from %d down to %d, %d great falls (%d outside), %s, the land at its end %d", seed, s.x, s.z,
                        own.blocks(), 69 + own.spring(), 69 + own.end(), own.falls(), own.fallsOutside(), own.met() ? "meets the savanna's river" : "ends in a pool", landAtEnd));
            }
        }
        report.append(String.format("%n  %d steppes, %d rivers meet the savanna's (%d of them down at its water), %d great falls, %d outside a steppe", all, met, low, falls, outside));
        SavannaMod.LOGGER.info(report.toString());
        helper.assertTrue(all >= 6, "too few steppes: " + report);
        helper.assertTrue(wrong.isEmpty(), wrong + " " + report);
        helper.assertTrue(low >= met * 0.8 && outside <= Math.max(1, falls / 20), "rivers that do not come down to the savanna's, or falls outside the steppes: " + report);
        helper.succeed();
    }

    /**
     * The highland's rivers on real seeds (step 3): found by looking over the steppes; round a big fall, a lake and a river's mouth real
     * chunks are made as the world makes them, each cut by itself, and looked at block by block: the water stands where it was
     * put (no still water beside air or over it, also where chunks meet), a fall comes down into water, and the pools hold
     * different levels. How long the rivers take is in the log; a picture of each goes to {@code biome-maps/}.
     */
    @GameTest(template = "arena", timeoutTicks = 400, batch = "savanna_maps")
    public static void theHighlandsRiversHoldTheirWater(GameTestHelper helper) {
        var level = helper.getLevel();
        var registries = level.registryAccess();
        StringBuilder report = new StringBuilder("[highland rivers]");
        List<String> wrong = new ArrayList<>();
        int rivers = 0, falls = 0;
        for (long seed : SavannaWorldTests.GROUND_SEEDS) {
            MultiNoiseBiomeSource source = BiomeMaps.bigSavannaSource(registries, seed);
            BiomeMaps.Ground ground = BiomeMaps.ground(registries, source, seed, level);
            HighlandRivers all = Highland.rivers(ground.random());
            helper.assertTrue(all != null, "no rivers in this world at all");
            net.minecraft.world.level.ChunkPos fall = null, calm = null, mouth = null;
            int asked = 0, wet = 0, most = 0;
            long start = System.nanoTime(), longest = 0;
            for (int cx = -BiomeMaps.HALF / 16; cx < BiomeMaps.HALF / 16; cx += 4) {
                for (int cz = -BiomeMaps.HALF / 16; cz < BiomeMaps.HALF / 16; cz += 4) {
                    long from = System.nanoTime();
                    HighlandRivers.Square square = all.chunk(cx, cz);
                    longest = Math.max(longest, System.nanoTime() - from);
                    asked++;
                    if (square == null) {
                        continue;
                    }
                    int low = 999, high = 0, count = 0;
                    boolean sea = false;
                    for (short w : square.water()) {
                        sea |= w == HighlandRivers.SEA;
                        if (w > HighlandRivers.SEA) {
                            low = Math.min(low, w);
                            high = Math.max(high, w);
                            count++;
                        }
                    }
                    wet += count > 0 ? 1 : 0;
                    if (sea && count > 20) {
                        mouth = new net.minecraft.world.level.ChunkPos(cx, cz); // (where it comes down into the savanna's own river)
                    }
                    if (count > 0 && high - low > most) {
                        most = high - low;
                        fall = new net.minecraft.world.level.ChunkPos(cx, cz);
                    } else if (count > 250 && high == low) {
                        calm = new net.minecraft.world.level.ChunkPos(cx, cz);
                    }
                }
            }
            report.append(String.format("%n  seed %d: %d of %d chunks looked at have water over the sea, the biggest drop %d; %.2f ms a chunk, the longest %.0f ms", seed, wet, asked, most,
                    (System.nanoTime() - start) / 1e6 / asked, longest / 1e6));
            rivers += wet > 0 ? 1 : 0;
            falls += most >= 8 ? 1 : 0;
            for (var at : new net.minecraft.world.level.ChunkPos[] {fall, calm, mouth}) {
                if (at != null) {
                    stretch(registries, ground, all, level, seed, at, at == fall ? "fall" : at == calm ? "pool" : "mouth", report, wrong);
                }
            }
        }
        SavannaMod.LOGGER.info(report.toString());
        helper.assertTrue(rivers >= 2 && falls >= 1, "too few rivers or no big fall: " + report);
        helper.assertTrue(wrong.isEmpty(), wrong + " " + report);
        helper.succeed();
    }

    private static void stretch(net.minecraft.core.RegistryAccess registries, BiomeMaps.Ground ground, HighlandRivers rivers, net.minecraft.server.level.ServerLevel level, long seed,
            net.minecraft.world.level.ChunkPos middle, String name, StringBuilder report, List<String> wrong) {
        int n = 2 * CHUNKS + 1, side = n * 16, x0 = (middle.x - CHUNKS) * 16, z0 = (middle.z - CHUNKS) * 16;
        var chunks = new net.minecraft.world.level.chunk.ProtoChunk[n][n];
        var settings = ground.generator().generatorSettings().value();
        var lava = new net.minecraft.world.level.levelgen.Aquifer.FluidStatus(-54, net.minecraft.world.level.block.Blocks.LAVA.defaultBlockState());
        var sea = new net.minecraft.world.level.levelgen.Aquifer.FluidStatus(settings.seaLevel(), settings.defaultFluid());
        double cutting = 0;
        for (int i = 0; i < n; i++) {
            for (int j = 0; j < n; j++) {
                var chunk = new net.minecraft.world.level.chunk.ProtoChunk(new net.minecraft.world.level.ChunkPos(middle.x - CHUNKS + i, middle.z - CHUNKS + j),
                        net.minecraft.world.level.chunk.UpgradeData.EMPTY, level, registries.registryOrThrow(net.minecraft.core.registries.Registries.BIOME), null);
                // (no structures: the land alone)
                chunk.getOrCreateNoiseChunk(c -> net.minecraft.world.level.levelgen.NoiseChunk.forChunk(c, ground.random(),
                        new net.minecraft.world.level.levelgen.Beardifier(new it.unimi.dsi.fastutil.objects.ObjectArrayList<net.minecraft.world.level.levelgen.Beardifier.Rigid>().iterator(), new it.unimi.dsi.fastutil.objects.ObjectArrayList<net.minecraft.world.level.levelgen.structure.pools.JigsawJunction>().iterator()),
                        settings, (x, y, z) -> y < -54 ? lava : sea, net.minecraft.world.level.levelgen.blending.Blender.empty()));
                ground.generator().fillFromNoise(net.minecraft.world.level.levelgen.blending.Blender.empty(), ground.random(), level.structureManager(), chunk).join();
                long start = System.nanoTime();
                HighlandRivers.Square square = rivers.chunk(chunk.getPos().x, chunk.getPos().z);
                if (square != null) {
                    com.antcolonies.savanna.worldgen.SteppeRiverCarver.cut(chunk, square);
                }
                cutting += (System.nanoTime() - start) / 1e6;
                chunks[i][j] = chunk;
            }
        }
        int still = 0, falling = 0, leaks = 0, low = 999, high = 0;
        String where = "";
        int[][] tops = new int[side][side];
        boolean[][] wets = new boolean[side][side];
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
        for (int x = 1; x < side - 1; x++) {
            for (int z = 1; z < side - 1; z++) {
                int y = chunks[x >> 4][z >> 4].getHeight(Heightmap.Types.WORLD_SURFACE_WG, x0 + x, z0 + z);
                tops[x][z] = y;
                wets[x][z] = !chunks[x >> 4][z >> 4].getFluidState(at.set(x0 + x, y, z0 + z)).isEmpty();
                for (; y > HighlandRivers.SEA; y--) {
                    var fluid = chunks[x >> 4][z >> 4].getFluidState(at.set(x0 + x, y, z0 + z));
                    if (fluid.isEmpty()) {
                        break;
                    }
                    boolean open = chunks[x >> 4][z >> 4].getBlockState(at.set(x0 + x, y - 1, z0 + z)).isAir();
                    if (fluid.isSource()) {
                        still++;
                        low = Math.min(low, y);
                        high = Math.max(high, y);
                        for (int[] way : new int[][] {{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
                            int nx = x + way[0], nz = z + way[1];
                            open |= chunks[nx >> 4][nz >> 4].getBlockState(at.set(x0 + nx, y, z0 + nz)).isAir();
                        }
                    } else {
                        falling++;
                    }
                    if (open) {
                        leaks++;
                        where = (x0 + x) + " " + y + " " + (z0 + z);
                    }
                }
            }
        }
        String line = String.format("%s at %d %d: %d still water blocks between %d and %d, %d falling, %d leaks %s, cut in %.1f ms a chunk", name, middle.getMiddleBlockX(), middle.getMiddleBlockZ(),
                still, low, high, falling, leaks, where, cutting / n / n);
        report.append("\n    ").append(line);
        if (leaks > 0 || still == 0 || name.equals("fall") && high - low >= 8 && falling == 0) {
            wrong.add("seed " + seed + " " + line);
        }
        int big = 6;
        var image = new java.awt.image.BufferedImage(side * big, side * big, java.awt.image.BufferedImage.TYPE_INT_RGB);
        for (int x = 1; x < side - 1; x++) {
            for (int z = 1; z < side - 1; z++) {
                double light = Math.max(0.25, Math.min(1.3, 0.7 + 0.02 * (tops[x][z] - 85) - 0.12 * (tops[x - 1][z] + tops[x][z - 1] - 2 * tops[x][z])));
                int[] c = wets[x][z] ? new int[] {0x32, 0x9a, 0xc6} : new int[] {0xc0, 0x9c, 0x58};
                int rgb = (int) Math.min(255, c[0] * light) << 16 | (int) Math.min(255, c[1] * light) << 8 | (int) Math.min(255, c[2] * light);
                for (int k = 0; k < big * big; k++) {
                    image.setRGB(x * big + k % big, z * big + k / big, rgb);
                }
            }
        }
        try {
            var folder = FMLPaths.GAMEDIR.get().resolve("biome-maps");
            java.nio.file.Files.createDirectories(folder);
            javax.imageio.ImageIO.write(image, "png", folder.resolve("highland_river_" + name + "_" + seed + ".png").toFile());
        } catch (java.io.IOException e) {
            SavannaMod.LOGGER.warn("[highland] no picture: {}", e.toString());
        }
    }

    /**
     * The highland rivers' trees on real seeds (step 5), as they are planned before any chunk is made, by a river's biggest fall: every
     * kind has its place, each stands dry on its own ground beside water, none too near another, and a chunk gives the same trees
     * whichever was asked first. How many, and how long it takes, is in the log; a picture goes to {@code biome-maps/}.
     */
    @GameTest(template = "arena", timeoutTicks = 400, batch = "savanna_maps")
    public static void theHighlandsRiversHaveTheirTrees(GameTestHelper helper) {
        var level = helper.getLevel();
        var registries = level.registryAccess();
        StringBuilder report = new StringBuilder("[highland trees]");
        List<String> wrong = new ArrayList<>();
        java.util.Map<String, Integer> all = new java.util.TreeMap<>();
        for (long seed : SavannaWorldTests.GROUND_SEEDS) {
            MultiNoiseBiomeSource source = BiomeMaps.bigSavannaSource(registries, seed);
            BiomeMaps.Ground ground = BiomeMaps.ground(registries, source, seed, level);
            HighlandRivers rivers = Highland.rivers(ground.random());
            helper.assertTrue(rivers != null, "no rivers in this world at all");
            net.minecraft.world.level.ChunkPos fall = null;
            int most = 0;
            for (int cx = -BiomeMaps.HALF / 16; cx < BiomeMaps.HALF / 16; cx += 4) {
                for (int cz = -BiomeMaps.HALF / 16; cz < BiomeMaps.HALF / 16; cz += 4) {
                    HighlandRivers.Square square = rivers.chunk(cx, cz);
                    int low = 999, high = 0;
                    for (int i = 0; square != null && i < square.water().length; i++) {
                        int w = square.water()[i];
                        low = w > HighlandRivers.SEA ? Math.min(low, w) : low;
                        high = Math.max(high, w);
                    }
                    if (high - low > most) {
                        most = high - low;
                        fall = new net.minecraft.world.level.ChunkPos(cx, cz);
                    }
                }
            }
            if (fall == null) {
                report.append(String.format("%n  seed %d: no fall", seed));
                continue;
            }
            int wet = 0, asked = 0;
            long longest = 0, start = System.nanoTime();
            java.util.Map<String, Integer> kinds = new java.util.TreeMap<>();
            List<com.antcolonies.savanna.worldgen.RiverGroves.Spot> trees = new ArrayList<>();
            for (int dx = -ROUND; dx <= ROUND; dx++) {
                for (int dz = -ROUND; dz <= ROUND; dz++) {
                    var chunk = new net.minecraft.world.level.ChunkPos(fall.x + dx, fall.z + dz);
                    long from = System.nanoTime();
                    var found = com.antcolonies.savanna.worldgen.RiverGroveStructure.in(registries, source, ground.generator(), level, ground.random(), seed, chunk);
                    longest = Math.max(longest, System.nanoTime() - from);
                    asked++;
                    trees.addAll(found);
                    HighlandRivers.Square square = rivers.chunk(chunk.x, chunk.z);
                    for (int i = 0; square != null && i < square.water().length; i++) {
                        if (square.water()[i] > 0) {
                            wet++;
                            break;
                        }
                    }
                }
            }
            double ms = (System.nanoTime() - start) / 1e6 / asked;
            var land = com.antcolonies.savanna.worldgen.GroundHeights.ground(ground.generator(), level, ground.random());
            var backwards = new com.antcolonies.savanna.worldgen.RiverGroves(rivers, seed);
            for (int i = trees.size() - 1; i >= 0; i--) {
                var t = trees.get(i);
                String name = t.kind().name() + " at " + t.x() + " " + t.z() + " of seed " + seed;
                kinds.merge(t.kind().name(), 1, Integer::sum);
                all.merge(t.kind().name(), 1, Integer::sum);
                // (outside a steppe no shelf is cut, and Minecraft's land lies up to two and a half blocks over its own measure, which is all the groves know of it: the tree is set on the ground as it is)
                int off = land.freeY(t.x(), t.z()) - t.ground() - 1, loose = com.antcolonies.savanna.worldgen.Drylands.intoSteppe(ground.random().sampler(), t.x(), t.z()) > 0 ? 0 : 3;
                if (off < 0 || off > loose || land.wet(t.x(), t.z())) {
                    wrong.add(name + " does not stand on its ground: " + land.freeY(t.x(), t.z()) + " for " + (t.ground() + 1));
                }
                if (!backwards.in(t.x() >> 4, t.z() >> 4).contains(t)) {
                    wrong.add(name + " is not there when the chunks are asked the other way round");
                }
                for (int k = 0; k < i; k++) {
                    if (Math.hypot(trees.get(k).x() - t.x(), trees.get(k).z() - t.z()) < 9) {
                        wrong.add(name + " crowds another");
                    }
                }
            }
            report.append(String.format("%n  seed %d round %d %d: %s, %d chunks with water; %.2f ms a chunk, the longest %.0f ms", seed, fall.getMiddleBlockX(), fall.getMiddleBlockZ(), kinds, wet, ms, longest / 1e6));
            picture(rivers, trees, fall, seed);
        }
        SavannaMod.LOGGER.info(report.toString());
        helper.assertTrue(wrong.isEmpty(), wrong.subList(0, Math.min(8, wrong.size())) + " (" + wrong.size() + ") " + report);
        helper.assertTrue(all.size() == 5, "not all five kinds: " + report);
        helper.succeed();
    }

    /** Seen from above: the water by its height, the banks, a disc to each tree in its kind's colour. */
    private static void picture(HighlandRivers rivers, List<com.antcolonies.savanna.worldgen.RiverGroves.Spot> trees, net.minecraft.world.level.ChunkPos middle, long seed) {
        int side = (2 * ROUND + 1) * 16, x0 = (middle.x - ROUND) * 16, z0 = (middle.z - ROUND) * 16;
        var image = new java.awt.image.BufferedImage(side * 2, side * 2, java.awt.image.BufferedImage.TYPE_INT_RGB);
        var draw = image.createGraphics();
        for (int x = 0; x < side; x++) {
            for (int z = 0; z < side; z++) {
                HighlandRivers.Square s = rivers.chunk(x0 + x >> 4, z0 + z >> 4);
                int i = s == null ? 0 : s.at(x0 + x, z0 + z), y = s == null ? rivers.top(x0 + x, z0 + z) : s.water()[i] > 0 ? s.water()[i] : s.ground()[i];
                int light = Math.max(0, Math.min(255, 60 + (y - 60) * 4));
                draw.setColor(s != null && s.water()[i] > 0 ? new java.awt.Color(20, light / 2 + 40, light / 2 + 120) : new java.awt.Color(light * 9 / 10, light * 8 / 10, light * 5 / 10));
                draw.fillRect(x * 2, z * 2, 2, 2);
            }
        }
        java.util.Map<String, java.awt.Color> colours = java.util.Map.of("waterberry", java.awt.Color.MAGENTA, "fever_tree", java.awt.Color.YELLOW, "river_willow", java.awt.Color.GREEN,
                "river_bushwillow", java.awt.Color.ORANGE, "wild_olive", java.awt.Color.WHITE);
        for (var t : trees) {
            draw.setColor(colours.get(t.kind().name()));
            draw.fillOval((t.x() - x0) * 2 - 5, (t.z() - z0) * 2 - 5, 10, 10);
        }
        try {
            var folder = FMLPaths.GAMEDIR.get().resolve("biome-maps");
            java.nio.file.Files.createDirectories(folder);
            javax.imageio.ImageIO.write(image, "png", folder.resolve("highland_trees_" + seed + ".png").toFile());
        } catch (java.io.IOException e) {
            SavannaMod.LOGGER.warn("[highland] no picture: {}", e.toString());
        }
    }

    /** How far round each big cave the hollows are counted, in chunks. */
    private static final int ROUND = 20;

    /**
     * The ways in, counted to a steppe (docs/plans/whole-steppes.md, step 4): on the survey maps every whole steppe within 3,000 blocks has a big
     * cave whose skylight is a sinkhole with a fig by it, two or three of Neon's caverns apart from each other and from the big caves, and
     * kopjes with a wide mouth at their foot.
     */
    @GameTest(template = "arena", timeoutTicks = 1200, batch = "savanna_maps")
    public static void everySteppeHasItsWaysIn(GameTestHelper helper) {
        var level = helper.getLevel();
        var registries = level.registryAccess();
        var sets = registries.registryOrThrow(net.minecraft.core.registries.Registries.STRUCTURE_SET);
        StringBuilder report = new StringBuilder("[steppe openings]");
        List<String> wrong = new ArrayList<>();
        int all = 0, noCave = 0, fewCaverns = 0, noMouth = 0, caves = 0, figs = 0, caverns = 0, mouths = 0, heroes = 0;
        java.util.Map<String, Integer> kinds = new java.util.TreeMap<>();
        for (long seed : SavannaWorldTests.GROUND_SEEDS) {
            MultiNoiseBiomeSource source = BiomeMaps.bigSavannaSource(registries, seed);
            BiomeMaps.Ground ground = BiomeMaps.ground(registries, source, seed, level);
            com.antcolonies.savanna.worldgen.Steppes whole = com.antcolonies.savanna.worldgen.Steppes.of(ground.random().sampler());
            helper.assertTrue(whole != null, "no steppes in this world at all");
            java.util.Set<com.antcolonies.savanna.worldgen.Steppes.Steppe> steppes = new java.util.LinkedHashSet<>();
            for (int x = -3072; x <= 3072; x += 1024) {
                for (int z = -3072; z <= 3072; z += 1024) {
                    steppes.addAll(whole.within(x, z, 1024));
                }
            }
            for (var s : steppes) {
                all++;
                long from = System.nanoTime();
                var big = com.antcolonies.savanna.worldgen.HighlandCaveStructure.of(registries, source, ground.random(), seed, s);
                double first = (System.nanoTime() - from) / 1e6;
                long longest = 0, sum = 0;
                int asked = 0;
                int withFig = 0;
                for (HighlandCaves.Cave cave : big) {
                    withFig += cave.fig() != null ? 1 : 0;
                    if (cave.sky() == null) {
                        wrong.add("a big cave with no skylight at " + cave.x() + " " + cave.z());
                    }
                    if (!com.antcolonies.savanna.worldgen.HighlandCaveStructure.in(registries, source, ground.random(), seed, new net.minecraft.world.level.ChunkPos(cave.x() >> 4, cave.z() >> 4))
                            .contains(cave)) {
                        wrong.add("new land would not make the big cave at " + cave.x() + " " + cave.z());
                    }
                }
                int[] counts = new int[3]; // caverns, kopjes with a mouth, hero kopjes
                List<int[]> at = new ArrayList<>();
                for (String name : new String[] {"kopje_caverns", "kopjes"}) {
                    var set = sets.get(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(SavannaMod.MODID, name));
                    var structure = set.structures().get(0).structure().value();
                    var grid = (net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement) set.placement();
                    int wide = 16 * grid.spacing(), far = 760;
                    for (int gx = Math.floorDiv(s.x - far, wide); gx <= Math.floorDiv(s.x + far, wide); gx++) {
                        for (int gz = Math.floorDiv(s.z - far, wide); gz <= Math.floorDiv(s.z + far, wide); gz++) {
                            var chunk = grid.getPotentialStructureChunk(seed, gx * grid.spacing(), gz * grid.spacing());
                            if (s.outside(chunk.getMiddleBlockX(), chunk.getMiddleBlockZ()) > 40) {
                                continue;
                            }
                            long began = System.nanoTime();
                            var stub = structure.findValidGenerationPoint(new net.minecraft.world.level.levelgen.structure.Structure.GenerationContext(registries, ground.generator(), source,
                                    ground.random(), level.getStructureManager(), seed, chunk, level, structure.biomes()::contains));
                            long took = System.nanoTime() - began;
                            sum += took;
                            longest = Math.max(longest, took);
                            asked++;
                            if (stub.isEmpty()) {
                                continue;
                            }
                            for (var piece : stub.get().getPiecesBuilder().build().pieces()) {
                                if (piece instanceof com.antcolonies.savanna.worldgen.KopjeCavernPiece cavern) {
                                    counts[0]++;
                                    kinds.merge(cavern.archetype().name().toLowerCase(java.util.Locale.ROOT), 1, Integer::sum);
                                    int x = chunk.getMiddleBlockX(), z = chunk.getMiddleBlockZ();
                                    for (int[] o : at) {
                                        if (Math.hypot(o[0] - x, o[1] - z) < com.antcolonies.savanna.worldgen.KopjeCavernStructure.APART) {
                                            wrong.add("two caverns " + (int) Math.hypot(o[0] - x, o[1] - z) + " apart at " + x + " " + z);
                                        }
                                    }
                                    for (HighlandCaves.Cave cave : big) {
                                        if (Math.hypot(cave.x() - x, cave.z() - z) < com.antcolonies.savanna.worldgen.KopjeCavernStructure.FROM_CAVE) {
                                            wrong.add("a cavern by a big cave at " + x + " " + z);
                                        }
                                    }
                                    at.add(new int[] {x, z});
                                } else if (piece instanceof com.antcolonies.savanna.worldgen.KopjePiece kopje && kopje.pick().kind().hero) {
                                    counts[2]++;
                                    counts[1] += com.antcolonies.savanna.worldgen.kopje.Kopje.of(kopje.pick()).grotto != null ? 1 : 0;
                                }
                            }
                        }
                    }
                }
                report.append(String.format("%n  seed %d steppe %d %d: %d big caves (%d with a fig), %d caverns, %d of %d hero kopjes with a mouth; its big caves found in %.0f ms, its %d kopje and cavern places %.1f ms each, the longest %.0f ms",
                        seed, s.x, s.z, big.size(), withFig, counts[0], counts[1], counts[2], first, asked, sum / 1e6 / Math.max(1, asked), longest / 1e6));
                caves += big.size();
                figs += withFig;
                caverns += counts[0];
                mouths += counts[1];
                heroes += counts[2];
                noCave += big.isEmpty() ? 1 : 0;
                fewCaverns += counts[0] < 2 ? 1 : 0;
                noMouth += counts[1] == 0 ? 1 : 0;
                if (counts[0] > com.antcolonies.savanna.worldgen.KopjeCavernStructure.A_STEPPE) {
                    wrong.add(counts[0] + " caverns in the steppe at " + s.x + " " + s.z);
                }
            }
        }
        report.append(String.format("%n  %d steppes: %d big caves (%d with a fig), %d caverns %s, %d of %d hero kopjes with a mouth; %d steppes with no big cave, %d with under 2 caverns, %d with no mouth",
                all, caves, figs, caverns, kinds, mouths, heroes, noCave, fewCaverns, noMouth));
        SavannaMod.LOGGER.info(report.toString());
        helper.assertTrue(wrong.isEmpty(), wrong + " " + report);
        helper.assertTrue(all >= 6 && noCave <= all / 6 && fewCaverns <= all / 6 && noMouth <= all / 6 && figs >= caves * 3 / 4 && kinds.size() == 3, report.toString());
        helper.succeed();
    }

    /**
     * The highland's caves on real seeds (step 4), as they are planned before any chunk is made: every chunk of a steppe is asked as
     * the world asks it. No still water beside or over air; from a big cave's door in the gorge a player can walk to its hall, its
     * rooms and its way out on top; none opens into a kopje. How many there are and how long they take is in the log.
     */
    @GameTest(template = "arena", timeoutTicks = 400, batch = "savanna_maps")
    public static void theHighlandsCavesHoldTogether(GameTestHelper helper) {
        var level = helper.getLevel();
        var registries = level.registryAccess();
        StringBuilder report = new StringBuilder("[highland caves]");
        List<String> wrong = new ArrayList<>();
        int big = 0, hollows = 0, behind = 0, streams = 0, all = 0, none = 0;
        for (long seed : SavannaWorldTests.GROUND_SEEDS) {
            MultiNoiseBiomeSource source = BiomeMaps.bigSavannaSource(registries, seed);
            BiomeMaps.Ground ground = BiomeMaps.ground(registries, source, seed, level);
            HighlandRivers rivers = Highland.rivers(ground.random());
            helper.assertTrue(rivers != null, "no rivers in this world at all");
            long start = System.nanoTime(), longest = 0;
            int asked = 0;
            List<HighlandCaves.Cave> caves = new ArrayList<>();
            com.antcolonies.savanna.worldgen.Steppes whole = com.antcolonies.savanna.worldgen.Steppes.of(ground.random().sampler());
            java.util.Set<com.antcolonies.savanna.worldgen.Steppes.Steppe> steppes = new java.util.LinkedHashSet<>();
            for (int x = -3072; x <= 3072; x += 1024) {
                for (int z = -3072; z <= 3072; z += 1024) {
                    steppes.addAll(whole.within(x, z, 1024));
                }
            }
            for (var s : steppes) { // whole steppes: up to two a steppe, by its one river
                var its = com.antcolonies.savanna.worldgen.HighlandCaveStructure.of(registries, source, ground.random(), seed, s);
                caves.addAll(its);
                none += its.isEmpty() ? 1 : 0;
                report.append(String.format("%n  seed %d steppe %d %d: %d big caves", seed, s.x, s.z, its.size()));
            }
            all += steppes.size();
            double finding = (System.nanoTime() - start) / 1e6;
            report.append(String.format("%n  seed %d: %d big caves in the steppes within 3,000 blocks, %.0f ms to find", seed, caves.size(), finding));
            big += caves.size();
            for (HighlandCaves.Cave cave : caves) {
                streams += cave.out() != null ? 1 : 0;
                look(rivers, cave, seed, report, wrong);
            }
            if (caves.isEmpty()) {
                continue;
            }
            int cx = caves.get(0).x() >> 4, cz = caves.get(0).z() >> 4, here = 0, falls = 0;
            start = System.nanoTime();
            for (int dx = -ROUND; dx <= ROUND; dx++) {
                for (int dz = -ROUND; dz <= ROUND; dz++) {
                    long from = System.nanoTime();
                    var found = com.antcolonies.savanna.worldgen.HighlandCaveStructure.in(registries, source, ground.random(), seed, new net.minecraft.world.level.ChunkPos(cx + dx, cz + dz));
                    longest = Math.max(longest, System.nanoTime() - from);
                    asked++;
                    for (HighlandCaves.Cave cave : found) {
                        here += cave.kind() == HighlandCaves.Kind.HOLLOW ? 1 : 0;
                        falls += cave.kind() == HighlandCaves.Kind.BEHIND ? 1 : 0;
                        if (cave.kind() != HighlandCaves.Kind.BIG) {
                            look(rivers, cave, seed, report, wrong);
                        }
                    }
                }
            }
            hollows += here;
            behind += falls;
            report.append(String.format("%n    round the first, %d chunks: %d hollows, %d behind falls; %.2f ms a chunk, the longest %.0f ms", asked, here, falls, (System.nanoTime() - start) / 1e6 / asked, longest / 1e6));
        }
        SavannaMod.LOGGER.info(report.toString());
        report.append(String.format("%n  %d steppes, %d with no big cave", all, none));
        helper.assertTrue(none <= all / 6, "steppes with no big cave: " + report);
        // (hollows: 20 till whole steppes, each with its one river)
        helper.assertTrue(big >= 3 && hollows >= 10 && streams >= 1, big + " big caves, " + hollows + " hollows, " + behind + " behind falls, " + streams + " streams: " + report);
        helper.assertTrue(wrong.isEmpty(), wrong + " " + report);
        helper.succeed();
    }

    /** One cave looked over: its water, and the way through a big one. */
    private static void look(HighlandRivers rivers, HighlandCaves.Cave cave, long seed, StringBuilder report, List<String> wrong) {
        java.util.Map<BlockPos, Integer> cut = new java.util.HashMap<>();
        int[] r = cave.runs();
        for (int i = 0; i < r.length; i += HighlandCaves.EACH) {
            for (int y = r[i + 2]; r[i + 4] != HighlandCaves.SKIN && r[i + 4] != HighlandCaves.SPILL && y <= r[i + 3]; y++) {
                cut.put(new BlockPos(r[i], y, r[i + 1]), r[i + 4] == HighlandCaves.OPEN ? HighlandCaves.AIR : r[i + 4]);
            }
        }
        java.util.function.ToIntFunction<BlockPos> top = at -> {
            HighlandRivers.Square square = rivers.chunk(at.getX() >> 4, at.getZ() >> 4);
            return square == null ? rivers.top(at.getX(), at.getZ()) : square.ground()[square.at(at.getX(), at.getZ())];
        };
        int leaks = 0;
        for (var e : cut.entrySet()) {
            if (e.getValue() == HighlandCaves.WATER) {
                leaks += cut.getOrDefault(e.getKey().below(), 0) == HighlandCaves.AIR ? 1 : 0;
                for (var way : net.minecraft.core.Direction.Plane.HORIZONTAL) {
                    leaks += cut.getOrDefault(e.getKey().relative(way), 0) == HighlandCaves.AIR ? 1 : 0;
                }
            }
        }
        String name = cave.kind() + " at " + cave.x() + " " + cave.floor() + " " + cave.z();
        if (leaks > 0) {
            wrong.add("seed " + seed + " " + name + ": " + leaks + " leaks");
        }
        if (cave.kind() != HighlandCaves.Kind.BIG) {
            return;
        }
        java.util.function.Predicate<BlockPos> free = at -> cut.containsKey(at) || at.getY() > top.applyAsInt(at);
        java.util.Set<BlockPos> seen = new java.util.HashSet<>();
        java.util.ArrayDeque<BlockPos> queue = new java.util.ArrayDeque<>();
        int dx = (int) Math.round(cave.door().x() - cave.door().nx()), dz = (int) Math.round(cave.door().z() - cave.door().nz());
        for (int y = cave.door().level(); y < cave.door().level() + 6; y++) {
            BlockPos at = new BlockPos(dx, y, dz);
            if (free.test(at) && !free.test(at.below())) {
                queue.add(at);
            }
        }
        boolean hall = false, out = cave.exit() == null;
        boolean[] rooms = new boolean[cave.rooms().size()];
        while (!queue.isEmpty()) {
            BlockPos at = queue.poll();
            if (!seen.add(at) || Math.hypot(at.getX() - cave.x(), at.getZ() - cave.z()) > 112) {
                continue;
            }
            hall |= Math.hypot(at.getX() - cave.x(), at.getZ() - cave.z()) < 12 && at.getY() < cave.floor() + 4;
            out |= cave.exit() != null && Math.hypot(at.getX() - cave.exit().x(), at.getZ() - cave.exit().z()) < 4 && at.getY() >= top.applyAsInt(at);
            for (int i = 0; i < rooms.length; i++) {
                rooms[i] |= Math.hypot(at.getX() - cave.rooms().get(i).x(), at.getZ() - cave.rooms().get(i).z()) < 5 && Math.abs(at.getY() - cave.rooms().get(i).y()) < 5;
            }
            for (var way : net.minecraft.core.Direction.Plane.HORIZONTAL) {
                for (int up : new int[] {0, 1, -1, -2}) {
                    BlockPos to = at.relative(way).above(up);
                    if (free.test(to) && free.test(to.above()) && (!free.test(to.below()) || cut.getOrDefault(to.below(), 0) > HighlandCaves.AIR) && (up < 1 || free.test(at.above(2))) && (up >= 0 || free.test(at.relative(way).above()))) {
                        queue.add(to);
                        break;
                    }
                }
            }
        }
        boolean all = hall && out;
        for (boolean room : rooms) {
            all &= room;
        }
        String line = String.format("%s: door %d %d %d, %s, %d rooms, %s, %d blocks cut, %d numbers kept%s", name, cave.door().x(), cave.door().level() + 2, cave.door().z(),
                cave.exit() == null ? "no way out on top" : "out at " + (int) cave.exit().x() + " " + (int) cave.exit().y() + " " + (int) cave.exit().z(), rooms.length,
                cave.out() == null ? "no stream" : "its stream out at " + cave.out().x() + " " + cave.out().z(), cut.size(), r.length, all ? "" : " NOT WALKED THROUGH: hall " + hall + ", out " + out + ", rooms " + java.util.Arrays.toString(rooms));
        report.append("\n    ").append(line);
        if (!all) {
            wrong.add("seed " + seed + " " + line);
        }
    }
}
