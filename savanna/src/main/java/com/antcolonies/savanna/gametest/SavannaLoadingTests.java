package com.antcolonies.savanna.gametest;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Random;

import com.antcolonies.savanna.SavannaConfig;
import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.worldgen.SavannaSpawn;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.QuartPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.tags.BiomeTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Climate;
import net.minecraft.world.level.biome.MultiNoiseBiomeSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.fml.ModList;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Savanna loading, round 2 ({@code docs/plans/savanna-loading-2.md}): how long the land takes to work out, and that a
 * speed-up never changes it.
 *
 * <p>Before a chunk is made, Minecraft works out a single column's height (our giant trees and mound places ask that
 * hundreds of times a second) or a single biome sample (the spawn search, structures) straight from the world's shape
 * maths, with none of the keeping it does while it builds a whole chunk. This test times exactly those questions on the
 * real world builder for {@link SavannaWorldTests#GROUND_SEEDS}, in savanna and outside it, and the spawn search, and
 * writes the land's fingerprint ({@code land-check/seed_<seed>.txt} in the test server's folder): at {@link #COLUMNS}
 * columns a seed the ground's height, the biome and the climate numbers at three heights, and for every fourth column
 * every block of it, from the bottom of the world to the top. If the mod holds a saved fingerprint
 * ({@code data/antcolonies/land_check/}), every column must match it exactly: the land must not move.
 */
@GameTestHolder(SavannaMod.MODID)
@PrefixGameTestTemplate(false)
public class SavannaLoadingTests {
    /** Columns a seed, spread at random over this many blocks round the middle. */
    static final int COLUMNS = 2000, SPREAD = 3000;
    /** Every n-th column is checked block for block too (the whole column is slow to make). */
    static final int WHOLE_EVERY = 4;
    /** The heights the climate is read at (the deep, the surface and the hills). */
    static final int[] CLIMATE_Y = {-40, SavannaSpawn.SAMPLE_Y, 160};
    static final String CHECK_FOLDER = "land_check";
    /** How many of the 128 strongholds are checked in the short look (two rings of them). */
    static final int RINGS = 9;

    /**
     * New land's surface step is done on the world builder's spare threads (the framework's {@code worldgen/SurfaceAside}, BUGS 685):
     * the one change to Minecraft's own code is switched in, and a chunk made that way comes out whole. Minecraft's own way had the
     * surface on its one-at-a-time lane, 47% of that lane's work; were the change to drop out without a word (a new Minecraft, another
     * mod remaking the step), new land would be a third slower again and nothing else would say so.
     */
    @GameTest(template = "arena", timeoutTicks = 200, batch = "savanna_loading")
    public static void newLandsSurfaceIsBuiltOnTheSpareThreads(GameTestHelper helper) {
        if (!com.antcolonies.worldgen.SurfaceAside.ON) {
            helper.succeed(); // (switched off for a measurement)
            return;
        }
        long before = com.antcolonies.worldgen.SurfaceAside.built();
        net.minecraft.core.BlockPos here = helper.absolutePos(net.minecraft.core.BlockPos.ZERO);
        // a chunk no test stands near and none has made: far off, at a spot of its own each run
        int cx = (here.getX() >> 4) + 3000 + helper.getLevel().getRandom().nextInt(2000), cz = (here.getZ() >> 4) - 3000 - helper.getLevel().getRandom().nextInt(2000);
        net.minecraft.world.level.chunk.ChunkAccess chunk = helper.getLevel().getChunkSource().getChunk(cx, cz, net.minecraft.world.level.chunk.status.ChunkStatus.SURFACE, true);
        if (chunk == null || chunk.getPersistedStatus().isBefore(net.minecraft.world.level.chunk.status.ChunkStatus.SURFACE)) {
            helper.fail("the chunk " + cx + ", " + cz + " was not made as far as its surface: " + (chunk == null ? "none" : chunk.getPersistedStatus()));
        }
        long built = com.antcolonies.worldgen.SurfaceAside.built() - before;
        if (built < 1) {
            helper.fail("a chunk's surface was made, but not on the spare threads: the change to Minecraft's surface step (mixin/SurfaceAsideMixin) is not switched in");
        }
        helper.succeed();
    }

    /**
     * The strongholds are found one by one (the framework's {@code worldgen/RingPlaces}): every one must stand where Minecraft's
     * own search puts it, and a chunk must be told rightly whether it holds one, or the ones in every world made before would move.
     * Minecraft's own rolls and search are written out here, as its {@code generateRingPositions} has them. The first
     * {@link #RINGS} of the 128 on one seed; all of them on three seeds with {@code -Dantcolonies.allStrongholds=true}.
     */
    @GameTest(template = "arena", timeoutTicks = 200, batch = "savanna_loading")
    public static void strongholdsStandWhereMinecraftPutsThem(GameTestHelper helper) {
        boolean all = Boolean.getBoolean("antcolonies.allStrongholds");
        var registries = helper.getLevel().registryAccess();
        var set = registries.lookupOrThrow(net.minecraft.core.registries.Registries.STRUCTURE_SET).getOrThrow(net.minecraft.world.level.levelgen.structure.BuiltinStructureSets.STRONGHOLDS);
        var placement = (net.minecraft.world.level.levelgen.structure.placement.ConcentricRingsStructurePlacement) set.value().placement();
        for (long seed : all ? new long[] {8675309L, 1234L, 777L} : new long[] {8675309L}) {
            MultiNoiseBiomeSource source = BiomeMaps.bigSavannaSource(registries, seed);
            BiomeMaps.Ground ground = BiomeMaps.ground(registries, source, seed, helper.getLevel());
            var state = net.minecraft.world.level.chunk.ChunkGeneratorStructureState.createForNormal(ground.random(), seed, source,
                    registries.lookupOrThrow(net.minecraft.core.registries.Registries.STRUCTURE_SET));
            if (!(state instanceof com.antcolonies.worldgen.RingPlaces.Holder)) {
                helper.fail("the change to how strongholds are found (mixin/RingPlacesMixin) is not switched in");
            }
            RandomSource random = RandomSource.create();
            random.setSeed(seed);
            double angle = random.nextDouble() * Math.PI * 2.0;
            int spread = placement.spread(), inRing = 0, ring = 0, far = placement.distance(), count = placement.count();
            List<net.minecraft.world.level.ChunkPos> places = new ArrayList<>();
            for (int i = 0; i < (all ? count : RINGS); i++) {
                double out = (double) (4 * far + far * ring * 6) + (random.nextDouble() - 0.5) * (double) far * 2.5;
                int cx = (int) Math.round(Math.cos(angle) * out), cz = (int) Math.round(Math.sin(angle) * out);
                var found = source.findBiomeHorizontal(cx * 16 + 8, 0, cz * 16 + 8, 112, placement.preferredBiomes()::contains, random.fork(), ground.random().sampler());
                places.add(found == null ? new net.minecraft.world.level.ChunkPos(cx, cz) : new net.minecraft.world.level.ChunkPos(found.getFirst()));
                angle += Math.PI * 2 / spread;
                if (++inRing == spread) {
                    ring++;
                    inRing = 0;
                    spread += 2 * spread / (ring + 1);
                    spread = Math.min(spread, count - i);
                    angle += random.nextDouble() * Math.PI * 2.0;
                }
            }
            for (var at : places) {
                for (int dx = -17; dx <= 17; dx++) {
                    for (int dz = -17; dz <= 17; dz++) {
                        boolean told = placement.isStructureChunk(state, at.x + dx, at.z + dz), is = places.contains(new net.minecraft.world.level.ChunkPos(at.x + dx, at.z + dz));
                        if (told != is) {
                            helper.fail("seed " + seed + ": chunk " + (at.x + dx) + ", " + (at.z + dz) + (told ? " is told it holds a stronghold and Minecraft puts none there" : " holds one of Minecraft's strongholds and is told it does not"));
                        }
                    }
                }
            }
            if (all) {
                helper.assertTrue(places.equals(state.getRingPositionsFor(placement)), "seed " + seed + ": the whole list of strongholds is not Minecraft's");
                SavannaMod.LOGGER.info("[strongholds] seed {}: all {} stand where Minecraft puts them, in its order", seed, places.size());
            }
        }
        helper.succeed();
    }

    @GameTest(template = "arena", timeoutTicks = 100, batch = "savanna_loading")
    public static void theLandIsQuickToWorkOutAndNeverMoves(GameTestHelper helper) {
        var registries = helper.getLevel().registryAccess();
        warmUp(helper);
        StringBuilder report = new StringBuilder();
        report.append(whereTheTimeGoes(helper));
        List<String> mismatches = new ArrayList<>();
        boolean anySaved = false;
        double[] allHeight = new double[2];
        int[] allCount = new int[2];
        for (long seed : SavannaWorldTests.GROUND_SEEDS) {
            Climate.Sampler sampler = BiomeMaps.sampler(registries, seed);
            if (!(sampler.erosion() instanceof com.antcolonies.savanna.worldgen.FlatSavanna.Shared land && land.argument() instanceof com.antcolonies.savanna.worldgen.FlatSavanna.Kept)) {
                helper.fail("a biome read works out the same climate noises dozens of times over again: the land's parts are not kept (FlatSavanna.Kept)");
            }
            MultiNoiseBiomeSource source = BiomeMaps.bigSavannaSource(registries, seed);
            BiomeMaps.Ground ground = BiomeMaps.ground(registries, source, seed, helper.getLevel());
            Random dice = new Random(seed);
            List<String> lines = new ArrayList<>();
            long[] heightNanos = new long[2];
            int[] heightCount = new int[2];
            long biomeNanos = 0;
            long wholeNanos = 0;
            int wholeCount = 0;
            int qy = QuartPos.fromBlock(SavannaSpawn.SAMPLE_Y);
            for (int i = 0; i < COLUMNS; i++) {
                int x = dice.nextInt(2 * SPREAD + 1) - SPREAD;
                int z = dice.nextInt(2 * SPREAD + 1) - SPREAD;
                long t0 = System.nanoTime();
                Holder<Biome> biome = source.getNoiseBiome(QuartPos.fromBlock(x), qy, QuartPos.fromBlock(z), sampler);
                long t1 = System.nanoTime();
                int height = ground.generator().getBaseHeight(x, z, Heightmap.Types.WORLD_SURFACE_WG, ground.level(), ground.random());
                long t2 = System.nanoTime();
                var rivers = com.antcolonies.savanna.worldgen.Highland.rivers(ground.random());
                if ((rivers == null || rivers.chunk(x >> 4, z >> 4) == null)) { // (the highland's rivers are cut after Minecraft's own answer)
                    // Loading time, 2026-11-10: the remembered ground heights (both kinds from one look down the column)
                    // must be exactly Minecraft's own answers.
                    int keptTop = com.antcolonies.savanna.worldgen.GroundHeights.at(ground.generator(), x, z, Heightmap.Types.WORLD_SURFACE_WG, ground.level(), ground.random());
                    int keptBed = com.antcolonies.savanna.worldgen.GroundHeights.at(ground.generator(), x, z, Heightmap.Types.OCEAN_FLOOR_WG, ground.level(), ground.random());
                    int bed = ground.generator().getBaseHeight(x, z, Heightmap.Types.OCEAN_FLOOR_WG, ground.level(), ground.random());
                    if ((keptTop != height || keptBed != bed) && mismatches.size() < 8) {
                        mismatches.add("seed " + seed + " column " + x + ", " + z + ": the remembered heights " + keptTop + " and " + keptBed
                                + " are not Minecraft's " + height + " and " + bed);
                    }
                }
                // BUGS 685: the tree planners ask whether a place is their land overhead, before its ground is worked out. That
                // holds only while the biome at the ground is the one overhead or one of Minecraft's cave biomes (overhead gives
                // no answer where it cannot tell: a steppe up there, which wins over land it does not hold).
                Holder<Biome> atGround = source.getNoiseBiome(QuartPos.fromBlock(x), QuartPos.fromBlock(height), QuartPos.fromBlock(z), sampler);
                Holder<Biome> overhead = com.antcolonies.savanna.worldgen.SiteBiomes.overhead(source, sampler, ground.level(), x, z);
                if (overhead != null && atGround != overhead && !atGround.is(net.minecraft.world.level.biome.Biomes.LUSH_CAVES) && !atGround.is(net.minecraft.world.level.biome.Biomes.DRIPSTONE_CAVES)
                        && !atGround.is(net.minecraft.world.level.biome.Biomes.DEEP_DARK) && mismatches.size() < 8) {
                    mismatches.add("seed " + seed + " column " + x + ", " + z + ": the biome at the ground (" + height + ") is " + atGround.unwrapKey().map(k -> k.location().toString()).orElse("?")
                            + ", overhead " + overhead.unwrapKey().map(k -> k.location().toString()).orElse("?"));
                }
                int kind = biome.is(BiomeTags.IS_SAVANNA) ? 1 : 0;
                biomeNanos += t1 - t0;
                heightNanos[kind] += t2 - t1;
                heightCount[kind]++;
                long climate = 17;
                for (int y : CLIMATE_Y) {
                    Climate.TargetPoint p = sampler.sample(QuartPos.fromBlock(x), QuartPos.fromBlock(y), QuartPos.fromBlock(z));
                    climate = climate * 31 + Arrays.hashCode(new long[] {p.temperature(), p.humidity(), p.continentalness(), p.erosion(), p.depth(), p.weirdness()});
                }
                String whole = "-";
                if (i % WHOLE_EVERY == 0) {
                    long t3 = System.nanoTime();
                    var column = ground.generator().getBaseColumn(x, z, ground.level(), ground.random());
                    wholeNanos += System.nanoTime() - t3;
                    wholeCount++;
                    long hash = 17;
                    for (int y = ground.level().getMinBuildHeight(); y < ground.level().getMaxBuildHeight(); y++) {
                        BlockState state = column.getBlock(y);
                        hash = hash * 31 + Block.getId(state);
                    }
                    whole = Long.toHexString(hash);
                }
                String name = biome.unwrapKey().map(k -> k.location().getPath()).orElse("?");
                lines.add(x + " " + z + " " + height + " " + name + " " + Long.toHexString(climate) + " " + whole);
            }
            write(seed, lines);
            List<String> saved = saved(seed);
            if (saved != null) {
                anySaved = true;
                int wrong = 0;
                for (int i = 0; i < lines.size(); i++) {
                    String was = i < saved.size() ? saved.get(i) : "(none)";
                    if (!was.equals(lines.get(i))) {
                        if (wrong++ < 5) {
                            mismatches.add("seed " + seed + " column " + i + ": was [" + was + "], now [" + lines.get(i) + "]");
                        }
                    }
                }
                if (wrong > 5) {
                    mismatches.add("seed " + seed + ": " + wrong + " columns differ in all");
                }
            }
            long spawnStart = System.nanoTime();
            BlockPos vanilla = sampler.findSpawnPosition();
            long vanillaDone = System.nanoTime();
            var found = source.findBiomeHorizontal(vanilla.getX(), SavannaSpawn.SAMPLE_Y, vanilla.getZ(), SavannaConfig.SPAWN_SEARCH_RADIUS.getDefault(), 32,
                    b -> b.is(BiomeTags.IS_SAVANNA), RandomSource.create(seed), true, sampler);
            long foundDone = System.nanoTime();
            if (found != null) {
                SavannaSpawn.deepInside(source, sampler, found.getFirst());
            }
            long spawnDone = System.nanoTime();
            report.append(String.format("%n  seed %d: a ground height %.2f ms in savanna (%d), %.2f ms outside (%d); a biome sample %.3f ms;"
                            + " a whole column %.2f ms; the spawn search %.1f s (Minecraft's spawn %.1f, the nearest savanna %.1f, its deep inside %.1f)",
                    seed, ms(heightNanos[1]) / Math.max(1, heightCount[1]), heightCount[1], ms(heightNanos[0]) / Math.max(1, heightCount[0]),
                    heightCount[0], ms(biomeNanos) / COLUMNS, ms(wholeNanos) / Math.max(1, wholeCount), (spawnDone - spawnStart) / 1e9,
                    (vanillaDone - spawnStart) / 1e9, (foundDone - vanillaDone) / 1e9, (spawnDone - foundDone) / 1e9));
            for (int k = 0; k < 2; k++) {
                allHeight[k] += ms(heightNanos[k]);
                allCount[k] += heightCount[k];
            }
        }
        String all = String.format("a ground height %.2f ms in savanna, %.2f ms outside%s%s",
                allHeight[1] / Math.max(1, allCount[1]), allHeight[0] / Math.max(1, allCount[0]), report,
                anySaved ? (mismatches.isEmpty() ? "\n  the land matches the saved fingerprint exactly" : "") : "\n  no saved fingerprint in the mod: nothing compared");
        SavannaMod.LOGGER.info("[land speed] {}", all);
        helper.assertTrue(mismatches.isEmpty(), "the land moved: " + String.join("; ", mismatches) + "\n" + all);
        helper.succeed();
    }

    /** A few hundred columns of another seed first, so Java has compiled the shape maths before the clock runs. */
    private static void warmUp(GameTestHelper helper) {
        var registries = helper.getLevel().registryAccess();
        Climate.Sampler sampler = BiomeMaps.sampler(registries, 99L);
        MultiNoiseBiomeSource source = BiomeMaps.bigSavannaSource(registries, 99L);
        BiomeMaps.Ground ground = BiomeMaps.ground(registries, source, 99L, helper.getLevel());
        Random dice = new Random(99L);
        for (int i = 0; i < 300; i++) {
            int x = dice.nextInt(2 * SPREAD + 1) - SPREAD;
            int z = dice.nextInt(2 * SPREAD + 1) - SPREAD;
            source.getNoiseBiome(QuartPos.fromBlock(x), QuartPos.fromBlock(SavannaSpawn.SAMPLE_Y), QuartPos.fromBlock(z), sampler);
            ground.height(x, z);
        }
    }

    /**
     * Where a ground height's time goes (step L1): 300 heights of another seed while a watcher thread looks at what this
     * thread is doing every half millisecond; the methods seen most (counted once a look, wherever in the call chain),
     * as a share of the looks. A poor man's profiler, but it needs nothing outside the game.
     */
    private static String whereTheTimeGoes(GameTestHelper helper) {
        var registries = helper.getLevel().registryAccess();
        MultiNoiseBiomeSource source = BiomeMaps.bigSavannaSource(registries, 7L);
        BiomeMaps.Ground ground = BiomeMaps.ground(registries, source, 7L, helper.getLevel());
        Thread me = Thread.currentThread();
        java.util.Map<String, Integer> seen = new java.util.HashMap<>();
        int[] looks = {0};
        java.util.concurrent.atomic.AtomicBoolean done = new java.util.concurrent.atomic.AtomicBoolean();
        Thread watcher = new Thread(() -> {
            while (!done.get()) {
                StackTraceElement[] stack = me.getStackTrace();
                java.util.Set<String> once = new java.util.HashSet<>();
                for (StackTraceElement e : stack) {
                    String c = e.getClassName();
                    once.add(c.substring(c.lastIndexOf('.') + 1) + "." + e.getMethodName());
                }
                synchronized (seen) {
                    looks[0]++;
                    for (String s : once) {
                        seen.merge(s, 1, Integer::sum);
                    }
                }
                java.util.concurrent.locks.LockSupport.parkNanos(500_000);
            }
        }, "land speed watcher");
        watcher.setDaemon(true);
        Random dice = new Random(7L);
        long start = System.nanoTime();
        watcher.start();
        for (int i = 0; i < 300; i++) {
            ground.height(dice.nextInt(2 * SPREAD + 1) - SPREAD, dice.nextInt(2 * SPREAD + 1) - SPREAD);
        }
        done.set(true);
        long took = System.nanoTime() - start;
        try {
            watcher.join();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        StringBuilder out = new StringBuilder(String.format("%n  where a height's time goes (%.2f ms each, %d looks):", ms(took) / 300, looks[0]));
        synchronized (seen) {
            seen.entrySet().stream().sorted((a, b) -> b.getValue() - a.getValue()).limit(45)
                    .forEach(e -> out.append(String.format("%n    %3.0f%% %s", 100.0 * e.getValue() / Math.max(1, looks[0]), e.getKey())));
        }
        return out.toString();
    }

    private static double ms(long nanos) {
        return nanos / 1e6;
    }

    private static void write(long seed, List<String> lines) {
        try {
            Path folder = FMLPaths.GAMEDIR.get().resolve("land-check");
            Files.createDirectories(folder);
            Files.write(folder.resolve("seed_" + seed + ".txt"), lines, StandardCharsets.UTF_8);
        } catch (IOException e) {
            SavannaMod.LOGGER.warn("[land speed] could not write the fingerprint of seed {}: {}", seed, e.toString());
        }
    }

    /** The fingerprint kept in the mod ({@code data/antcolonies/land_check/seed_<seed>.txt}), or null if none. */
    private static List<String> saved(long seed) {
        try {
            Path file = ModList.get().getModFileById(SavannaMod.MODID).getFile()
                    .findResource("data", SavannaMod.MODID, CHECK_FOLDER, "seed_" + seed + ".txt");
            return file != null && Files.exists(file) ? Files.readAllLines(file, StandardCharsets.UTF_8) : null;
        } catch (IOException | RuntimeException e) {
            return null;
        }
    }
}
