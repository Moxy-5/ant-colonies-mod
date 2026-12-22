package com.antcolonies.savanna.gametest;

import java.util.ArrayList;
import java.util.List;

import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.registry.SavannaBlocks;
import com.antcolonies.savanna.worldgen.MoundPlaces;
import com.antcolonies.savanna.worldgen.PanFeature;
import com.antcolonies.savanna.worldgen.OxbowFeature;
import com.antcolonies.savanna.worldgen.FloodplainTreePiece;
import com.antcolonies.savanna.worldgen.FloodplainTreeStructure;
import com.antcolonies.savanna.worldgen.MinecraftZones;
import com.antcolonies.savanna.worldgen.RiverBankFeature;
import com.antcolonies.savanna.worldgen.SavannaRegion;
import com.antcolonies.savanna.worldgen.SavannaSpawn;
import com.mojang.datafixers.util.Pair;

import net.minecraft.core.BlockPos;
import net.minecraft.core.QuartPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.tags.BiomeTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.biome.Climate;
import net.minecraft.world.level.biome.MultiNoiseBiomeSource;
import net.minecraft.world.level.biome.MultiNoiseBiomeSourceParameterLists;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Big savannas in normal worlds (the user, 2026-11-06; {@code docs/DESIGN.md}, "Big savannas in normal worlds with
 * TerraBlender"): the overworld's biomes for a few seeds, read from the noise with TerraBlender's regions and ours,
 * measured against the user's target, and drawn ({@code biome-maps/} in the test server's folder: Minecraft's own map
 * on the left, with big savannas on the right, 16,384 blocks square, savanna in gold).
 */
@GameTestHolder(SavannaMod.MODID)
@PrefixGameTestTemplate(false)
public class SavannaWorldTests {
    static final long[] SEEDS = {-3635740773639857461L, 1L, 20261106L, 424242L};

    /**
     * "No ravines or caves in the savanna" (the user, 2026-11-07) holds for its waters too (review R8-18: the savanna's
     * river was left out of the rule, and a ravine or cave started in a river chunk runs on into the plain): as the game
     * sees them, after every biome modifier, no savanna biome and neither of its water biomes starts a carver.
     */
    @GameTest(template = "arena", timeoutTicks = 40)
    public static void noRavinesOrCavesStartInTheSavannaOrItsWaters(GameTestHelper helper) {
        var biomes = helper.getLevel().registryAccess().registryOrThrow(Registries.BIOME);
        List<String> carved = new ArrayList<>();
        List<String> seen = new ArrayList<>();
        for (var biome : biomes.getTagOrEmpty(RiverBankFeature.WATERS)) {
            String name = biome.unwrapKey().map(k -> k.location().toString()).orElse("?");
            seen.add(name);
            for (var step : net.minecraft.world.level.levelgen.GenerationStep.Carving.values()) {
                for (var carver : biome.value().getGenerationSettings().getCarvers(step)) {
                    if (carver.unwrapKey().map(k -> k.location().toString()).orElse("").equals("antcolonies:steppe_river")) {
                        continue; // the highland's rivers, cut at the same stage, and only in their own columns
                    }
                    carved.add(name + ": " + carver.unwrapKey().map(k -> k.location().getPath()).orElse("?"));
                }
            }
        }
        helper.assertTrue(seen.contains("antcolonies:savanna_river") && seen.contains("antcolonies:savanna_floodplain")
                && seen.contains("minecraft:savanna") && seen.contains("antcolonies:dry_savanna") && seen.contains("antcolonies:deadwood_flats") && seen.contains("antcolonies:red_thornveld") && seen.contains("antcolonies:rocky_steppe")
                && seen.contains("antcolonies:open_woodland"), "the savanna and its waters are not all in the tag: " + seen);
        helper.assertTrue(carved.isEmpty(), "ravines or caves can still start in " + carved);
        helper.succeed();
    }

    /**
     * The target, agreed by the user 2026-11-06: a typical savanna about 2,000 blocks across, the biggest about 4,000,
     * about as easy to find as a desert (a big one every 2,000 to 3,000 blocks flown). The band the maps must land in
     * (my pick, a little wider than the target, as each seed differs): typical 1,300 to 3,000 across, the biggest at
     * least 3,000, a big savanna (1,000 or more across) in every 4,500 blocks square of land or less, and savanna no
     * more than 30 percent of the land.
     *
     * <p>The drylands (the user, 2026-12-12, "i do want 3200"; {@code docs/plans/dry-savanna.md}, "Step 1, as built"): a
     * typical savanna about 3,200 across. The savanna's outline did not move for it: the rivers end in the dry savanna
     * ({@link com.antcolonies.savanna.worldgen.Drylands}), their water became land and pieces a river parted are one,
     * so the same savannas measure 3,140 typical (seeds 2,690 to 4,260) and 30.5 percent of the land, where with their
     * rivers they measured 2,630 and 25.3 (Astra's catch; savanna with its rivers was and is 32.5 percent). So the
     * typical band's top is 3,600 and the share's 31 percent (the user's yes).
     */
    static final int TYPICAL_LEAST = 1500, TYPICAL_MOST = 3600, BIGGEST_LEAST = 3000, SPACING_MOST = 4500;
    static final double COVERAGE_MOST = 0.31;

    /**
     * No small savannas (2026-11-16, {@code docs/plans/big-savannas-big-rivers.md}, steps 2 and 2a): every zone has the
     * big savannas' table (one recipe everywhere), so no zone edge cuts a savanna; what is left are thin climate slivers
     * and ragged edges. Measured on the 4 maps: 637 savannas under {@link BiomeMaps#SMALL} blocks across, 5.2 percent of
     * the savanna's area (919 and 14.7 while Minecraft's zones had their own table); 327 of them "lonely" (no big savanna
     * within {@link BiomeMaps#NEAR_BIG} cells), 3.6 percent of the area (584 and 10.9). The bands sit a little above that
     * (my pick), to catch a change that makes more. {@link #OLD_SHARE}: our share of the zones until then, with no other
     * biome mod (weight 30 against Minecraft's 10), for the pretend maps of before.
     */
    static final int SMALL_MOST = 720;
    static final double SMALL_SHARE_MOST = 0.07;
    static final double LONELY_SHARE_MOST = 0.05;
    static final double OLD_SHARE = 0.75;
    /** The gate's own check: savannas under this many blocks across (well under the room the gate asks for). */
    static final int TINY = 500;

    /**
     * The real thing: TerraBlender's layout with our region for each seed, measured and drawn beside Minecraft's own; then
     * the spawn search (spawn in the savanna) from the middle of each map finds a place well inside a savanna.
     * Its own batch: it holds the server some seconds reading the noise.
     */
    @GameTest(template = "arena", timeoutTicks = 100, batch = "savanna_maps")
    public static void bigSavannasHaveTheAgreedSizeAndRarity(GameTestHelper helper) {
        var registries = helper.getLevel().registryAccess();
        MultiNoiseBiomeSource vanillaSource = MultiNoiseBiomeSource.createFromPreset(registries.lookupOrThrow(
                Registries.MULTI_NOISE_BIOME_SOURCE_PARAMETER_LIST).getOrThrow(MultiNoiseBiomeSourceParameterLists.OVERWORLD));
        // no small savannas (2026-11-16): Minecraft's zones replaced by its table without savannas, at the right index
        List<String> indexProblems = MinecraftZones.indexProblems();
        helper.assertTrue(indexProblems.isEmpty(), "TerraBlender's regions: " + indexProblems + " (" + MinecraftZones.describe() + ")");
        List<Integer> typical = new ArrayList<>();
        int biggest = 0, big = 0, tooFar = 0, small = 0, smallPatches = 0, smallBefore = 0;
        double smallShare = 0, lonelyShare = 0;
        int lonely = 0, lonelyBefore = 0, lonelyAfterPretend = 0;
        int[] otherKinds = new int[BiomeMaps.PLAINS + 1];
        // the gate (worldgen/BigSavanna): savanna cells in big patches and in small ones, and how many of each are quiet
        long bigCells = 0, bigQuiet = 0, smallCells = 0, smallQuiet = 0, tinyCells = 0, tinyQuiet = 0, gateNanos = 0;
        double landShare = 0;
        int land = 0;
        StringBuilder report = new StringBuilder();
        for (long seed : SEEDS) {
            Climate.Sampler sampler = BiomeMaps.sampler(registries, seed);
            MultiNoiseBiomeSource source = BiomeMaps.bigSavannaSource(registries, seed);
            byte[] ours = BiomeMaps.map(source, sampler);
            Climate.TargetPoint[] climates = BiomeMaps.climates(sampler);
            byte[] vanilla = BiomeMaps.pretendMap(registries, seed, climates, 0, SavannaRegion.Shape.VANILLA);
            // how it was before 2026-11-16 (a pretend layout: our share of the zones, Minecraft's own table in the rest)
            byte[] lastWeek = BiomeMaps.pretendMap(registries, seed, climates, OLD_SHARE, SavannaRegion.SHAPE, false);
            BiomeMaps.Patches savanna = BiomeMaps.patches(ours, BiomeMaps.SAVANNA);
            BiomeMaps.Patches before = BiomeMaps.patches(vanilla, BiomeMaps.SAVANNA);
            BiomeMaps.Patches beforeNoSmall = BiomeMaps.patches(lastWeek, BiomeMaps.SAVANNA);
            // the same pretend layout with Minecraft's zones swapped (a fair before and after: the same zones)
            BiomeMaps.Patches afterPretend = BiomeMaps.patches(
                    BiomeMaps.pretendMap(registries, seed, climates, OLD_SHARE, SavannaRegion.SHAPE, true), BiomeMaps.SAVANNA);
            BiomeMaps.Patches desert = BiomeMaps.patches(ours, BiomeMaps.DESERT);
            report.append(String.format("%n  seed %d: savanna %s%n    (Minecraft's own: %s; desert now: %s)", seed, savanna, before, desert));
            report.append(String.format("%n    small savannas: now %d (%.2f%% of area), %d lonely (%.2f%%) %s;"
                    + " pretend layout before %d / %d lonely (%.2f%%), after %d / %d lonely (%.2f%%)",
                    savanna.small(), 100 * savanna.smallShare(), savanna.lonely(), 100 * savanna.lonelyShare(), savanna.lonelySizes(),
                    beforeNoSmall.small(), beforeNoSmall.lonely(), 100 * beforeNoSmall.lonelyShare(),
                    afterPretend.small(), afterPretend.lonely(), 100 * afterPretend.lonelyShare()));
            smallPatches += savanna.small();
            smallBefore += beforeNoSmall.small();
            smallShare += savanna.smallShare();
            lonely += savanna.lonely();
            lonelyBefore += beforeNoSmall.lonely();
            lonelyAfterPretend += afterPretend.lonely();
            lonelyShare += savanna.lonelyShare();
            for (byte b : ours) {
                otherKinds[b]++;
            }
            typical.add(savanna.typical());
            biggest = Math.max(biggest, savanna.biggest());
            big += savanna.bigOnes();
            for (byte b : ours) {
                if (b != BiomeMaps.OCEAN) {
                    land++;
                }
            }
            landShare += savanna.coverage();
            byte[] gated = ours.clone();
            int[] across = BiomeMaps.acrossOfCells(ours, BiomeMaps.SAVANNA);
            long gateStart = System.nanoTime();
            for (int c = 0; c < ours.length; c++) {
                if (ours[c] != BiomeMaps.SAVANNA) {
                    continue;
                }
                boolean lives = com.antcolonies.savanna.worldgen.BigSavanna.livesAt(source, sampler,
                        -BiomeMaps.HALF + (c / BiomeMaps.SIDE) * BiomeMaps.STEP, -BiomeMaps.HALF + (c % BiomeMaps.SIDE) * BiomeMaps.STEP);
                if (!lives) {
                    gated[c] = BiomeMaps.QUIET;
                }
                if (across[c] >= BiomeMaps.SMALL) {
                    bigCells++;
                    bigQuiet += lives ? 0 : 1;
                } else {
                    smallCells++;
                    smallQuiet += lives ? 0 : 1;
                    if (across[c] < TINY) {
                        tinyCells++;
                        tinyQuiet += lives ? 0 : 1;
                    }
                }
            }
            gateNanos += System.nanoTime() - gateStart;
            try {
                BiomeMaps.draw(FMLPaths.GAMEDIR.get().resolve("biome-maps").resolve("seed_" + seed + ".png"), vanilla, ours);
                BiomeMaps.draw(FMLPaths.GAMEDIR.get().resolve("biome-maps").resolve("gate_seed_" + seed + ".png"), gated);
            } catch (java.io.IOException e) {
                SavannaMod.LOGGER.warn("[biome maps] could not draw seed {}: {}", seed, e.toString());
            }
            // the spawn search from the map's middle (Minecraft's spawn is near 0, 0)
            var found = source.findBiomeHorizontal(0, SavannaSpawn.SAMPLE_Y, 0, 6400, 32, b -> b.is(BiomeTags.IS_SAVANNA),
                    RandomSource.create(seed), true, sampler);
            if (found == null) {
                tooFar++;
                report.append("\n    spawn: no savanna within 6,400 blocks");
            } else {
                BlockPos inside = SavannaSpawn.spawnPlace(source, sampler, BlockPos.ZERO, found.getFirst(), 6400);
                int depth = SavannaSpawn.depth(source, sampler, inside);
                // BUGS 209: the spawn's savanna must be a big one (the nearest was often one of Minecraft's small patches)
                boolean isBig = SavannaSpawn.bigSavanna(source, sampler, BlockPos.ZERO, 6400) != null;
                small += isBig ? 0 : 1;
                report.append(isBig ? "" : "\n    spawn: NO big savanna within 6,400 blocks");
                int dist = (int) Math.sqrt(inside.distSqr(BlockPos.ZERO.atY(inside.getY())));
                report.append(String.format("%n    spawn: nearest savanna %d blocks out, the spawn %d blocks out, %d blocks in from the edge",
                        (int) Math.sqrt(found.getFirst().distSqr(BlockPos.ZERO.atY(found.getFirst().getY()))), dist, depth));
                if (depth < SavannaSpawn.WANT_INSIDE / 2) {
                    tooFar++;
                }
            }
        }
        double area = land * (double) BiomeMaps.STEP * BiomeMaps.STEP;
        int spacing = big == 0 ? Integer.MAX_VALUE : (int) Math.sqrt(area / big);
        double coverage = landShare / SEEDS.length;
        typical.sort(Integer::compare);
        int middle = (typical.get(typical.size() / 2 - 1) + typical.get(typical.size() / 2)) / 2;
        String all = String.format("typical %d blocks across (seeds %s), biggest %d, a big one per %d blocks square, %.1f%% of land savanna%s",
                middle, typical, biggest, spacing, 100 * coverage, report);
        SavannaMod.LOGGER.info("[biome maps] big savannas: {}", all);
        helper.assertTrue(middle >= TYPICAL_LEAST && middle <= TYPICAL_MOST, "typical savanna size outside the band: " + all);
        helper.assertTrue(biggest >= BIGGEST_LEAST, "no savanna big enough: " + all);
        helper.assertTrue(spacing <= SPACING_MOST, "big savannas too rare: " + all);
        helper.assertTrue(coverage <= COVERAGE_MOST, "too much savanna: " + all);
        helper.assertTrue(small == 0, "the spawn is not in a big savanna for " + small + " seeds: " + all);
        // no small savannas: few small patches left (only our own savannas cut at a zone's edge and thin climate slivers)
        smallShare /= SEEDS.length;
        lonelyShare /= SEEDS.length;
        String smallLine = String.format("small savannas (under %d across) on %d maps: %d, %.2f%% of savanna area (before 2026-11-16, pretend: %d);"
                + " lonely (no big savanna within %d blocks): %d, %.2f%% of savanna area (pretend layout: %d before, %d after)",
                BiomeMaps.SMALL, SEEDS.length, smallPatches, 100 * smallShare, smallBefore, BiomeMaps.NEAR_BIG * BiomeMaps.STEP,
                lonely, 100 * lonelyShare, lonelyBefore, lonelyAfterPretend);
        SavannaMod.LOGGER.info("[biome maps] {}", smallLine);
        helper.assertTrue(smallPatches <= SMALL_MOST && smallShare <= SMALL_SHARE_MOST && lonelyShare <= LONELY_SHARE_MOST,
                "too many small savannas: " + smallLine + all);
        // the gate: nearly all of a big savanna lives, most small-savanna ground is quiet
        String gateLine = String.format("the gate: quiet %.2f%% of big savannas' ground (%d of %d cells), %.2f%% of small savannas' (%d of %d),"
                        + " %.2f%% of savannas under %d across (%d of %d); %d ms for %d maps",
                100.0 * bigQuiet / Math.max(1, bigCells), bigQuiet, bigCells, 100.0 * smallQuiet / Math.max(1, smallCells), smallQuiet, smallCells,
                100.0 * tinyQuiet / Math.max(1, tinyCells), TINY, tinyQuiet, tinyCells, gateNanos / 1_000_000, SEEDS.length);
        SavannaMod.LOGGER.info("[biome maps] {}", gateLine);
        // measured 2026-11-16: 6.8 percent of big savannas' ground quiet (thin tips), 81 percent of savannas under 500 across
        // (the rest are frayed bits beside a big savanna, which live on purpose); bands my picks, a little wider
        helper.assertTrue(bigQuiet <= 0.10 * bigCells, "the gate silences too much of the big savannas: " + gateLine);
        helper.assertTrue(tinyQuiet >= 0.70 * tinyCells, "the gate lets too many small savannas live: " + gateLine);
        // and the rest of the world still turns up
        int cells = SEEDS.length * BiomeMaps.SIDE * BiomeMaps.SIDE;
        StringBuilder kinds = new StringBuilder();
        for (byte k : new byte[] {BiomeMaps.DESERT, BiomeMaps.JUNGLE, BiomeMaps.PLAINS, BiomeMaps.BADLANDS, BiomeMaps.FOREST, BiomeMaps.COLD}) {
            kinds.append(String.format(" %d:%.2f%%", k, 100.0 * otherKinds[k] / cells));
        }
        SavannaMod.LOGGER.info("[biome maps] other ground (desert 4, jungle 6, plains 10, badlands 9, forest 5, cold 7):{}", kinds);
        for (byte k : new byte[] {BiomeMaps.DESERT, BiomeMaps.JUNGLE, BiomeMaps.PLAINS, BiomeMaps.BADLANDS, BiomeMaps.FOREST, BiomeMaps.COLD}) {
            helper.assertTrue(otherKinds[k] >= cells / 1000, "ground kind " + k + " (almost) gone:" + kinds);
        }
        helper.assertTrue(tooFar == 0, "the spawn search found no place well inside a savanna for every seed: " + all);
        helper.succeed();
    }

    /**
     * How steep savanna ground is (the user, 2026-11-07: "the savanna has so many hills and climbs"), read straight from
     * the noise on {@link #GROUND_SEEDS}: at {@link #GROUND_SPOTS} random dry savanna spots of each seed, the climb over 8
     * blocks (the steeper of east and south) and the relief over 64 blocks (highest minus lowest of 9 spots 32 apart).
     * Real savanna rises about 1 block in 20 to 50 (a catena from crest to drainage line; kopjes and river banks the
     * exceptions), so over 8 blocks mostly 0 or 1. A picture of the ground round the spawn search's savanna spot goes to
     * {@code biome-maps/ground_seed_<seed>.png} (1,024 blocks square, hill-shaded, a darker line every 5 blocks of height),
     * the first seed's only, and one of a single-biome savanna world ({@code ground_single_biome_seed_1.png}); before and
     * after pictures in {@code references/flat_savannas/}. The flattening itself: {@code worldgen/FlatSavanna}.
     */
    @GameTest(template = "arena", timeoutTicks = 400, batch = "savanna_maps")
    public static void savannaGroundIsGentle(GameTestHelper helper) {
        var registries = helper.getLevel().registryAccess();
        List<Integer> climbs = new ArrayList<>();
        List<Integer> reliefs = new ArrayList<>();
        StringBuilder report = new StringBuilder();
        int hollow = 0, deep = 0;
        for (long seed : GROUND_SEEDS) {
            Climate.Sampler sampler = BiomeMaps.sampler(registries, seed);
            MultiNoiseBiomeSource source = BiomeMaps.bigSavannaSource(registries, seed);
            BiomeMaps.Ground ground = BiomeMaps.ground(registries, source, seed, helper.getLevel());
            byte[] map = BiomeMaps.map(source, sampler);
            // the spots in one fixed order for the seed, whatever the map (BUGS 181: shuffling only the savanna cells let a
            // change of the biome map swing which spots were read, 5 or 16 caves out of the same land)
            List<Integer> cells = new ArrayList<>();
            for (int c = 0; c < map.length; c++) {
                cells.add(c);
            }
            java.util.Collections.shuffle(cells, new java.util.Random(seed));
            List<Integer> seedClimbs = new ArrayList<>();
            List<Integer> seedReliefs = new ArrayList<>();
            int[] seedHollow = {0, 0};
            for (int c : cells) {
                if (seedClimbs.size() >= GROUND_SPOTS) {
                    break;
                }
                if (map[c] != BiomeMaps.SAVANNA) {
                    continue;
                }
                int x = -BiomeMaps.HALF + (c / BiomeMaps.SIDE) * BiomeMaps.STEP;
                int z = -BiomeMaps.HALF + (c % BiomeMaps.SIDE) * BiomeMaps.STEP;
                int h = ground.height(x, z);
                if (h <= SEA_TOP) {
                    continue; // a pond or river in the savanna
                }
                seedClimbs.add(Math.max(Math.abs(ground.height(x + 8, z) - h), Math.abs(ground.height(x, z + 8) - h)));
                int low = h, high = h;
                for (int dx = -32; dx <= 32; dx += 32) {
                    for (int dz = -32; dz <= 32; dz += 32) {
                        int k = ground.height(x + dx, z + dz);
                        low = Math.min(low, k);
                        high = Math.max(high, k);
                    }
                }
                seedReliefs.add(high - low);
                int air = ground.airUnder(x, z, DEEP_CAVE_LOOK);
                if (air > 0 && air <= HOLLOW_DEPTH) {
                    seedHollow[0]++;
                } else if (air > 0) {
                    seedHollow[1]++;
                }
            }
            report.append(String.format("%n  seed %d: %s, %d with a cave or pit within %d blocks under the ground, %d with a closed cave's roof %d to %d under",
                    seed, groundLine(seedClimbs, seedReliefs), seedHollow[0], HOLLOW_DEPTH, seedHollow[1], HOLLOW_DEPTH + 1, DEEP_CAVE_LOOK));
            hollow += seedHollow[0];
            deep += seedHollow[1];
            climbs.addAll(seedClimbs);
            reliefs.addAll(seedReliefs);
            var found = seed != GROUND_SEEDS[0] ? null : source.findBiomeHorizontal(0, SavannaSpawn.SAMPLE_Y, 0, 6400, 32,
                    b -> b.is(BiomeTags.IS_SAVANNA), RandomSource.create(seed), true, sampler);
            if (found != null) { // one picture, the first seed's (each takes about two minutes)
                try {
                    drawGround(FMLPaths.GAMEDIR.get().resolve("biome-maps").resolve("ground_seed_" + seed + ".png"), ground,
                            SavannaSpawn.deepInside(source, sampler, found.getFirst()));
                } catch (java.io.IOException e) {
                    SavannaMod.LOGGER.warn("[biome maps] could not draw the ground of seed {}: {}", seed, e.toString());
                }
            }
        }
        // a single-biome savanna world (the user's test worlds) is flattened everywhere: its picture round the middle
        com.antcolonies.savanna.worldgen.FlatSavanna.setWholeWorld(true);
        try {
            net.minecraft.world.level.biome.BiomeSource single = new net.minecraft.world.level.biome.FixedBiomeSource(
                    registries.lookupOrThrow(Registries.BIOME).getOrThrow(net.minecraft.world.level.biome.Biomes.SAVANNA));
            drawGround(FMLPaths.GAMEDIR.get().resolve("biome-maps").resolve("ground_single_biome_seed_1.png"),
                    BiomeMaps.ground(registries, single, 1L, helper.getLevel()), BlockPos.ZERO);
        } catch (java.io.IOException e) {
            SavannaMod.LOGGER.warn("[biome maps] could not draw the single-biome ground: {}", e.toString());
        } finally {
            com.antcolonies.savanna.worldgen.FlatSavanna.setWholeWorld(false);
        }
        String all = groundLine(climbs, reliefs) + String.format(", %d with a cave or pit within %d blocks under, %d with a closed cave's roof %d to %d under",
                hollow, HOLLOW_DEPTH, deep, HOLLOW_DEPTH + 1, DEEP_CAVE_LOOK) + report;
        SavannaMod.LOGGER.info("[biome maps] savanna ground: {}", all);
        double steep = share(climbs, STEEP_CLIMB);
        double rugged = share(reliefs, RUGGED_RELIEF);
        helper.assertTrue(steep <= STEEP_MOST, "too much steep savanna ground: " + all);
        helper.assertTrue(rugged <= RUGGED_MOST, "too much rugged savanna ground: " + all);
        // the user, 2026-11-07: "random dips in the ground and ravines and caves, I want to get rid of all of that"
        helper.assertTrue(hollow <= HOLLOW_MOST * climbs.size(), "caves or pits under the savanna's ground: " + all);
        helper.succeed();
    }

    /**
     * Savanna rivers (the user, 2026-11-07, {@code docs/plans/savanna-rivers.md}: "a river right up to the savannah ... like
     * the nile river ... no drop off at all"): read from the noise on {@link #GROUND_SEEDS}, river spots with savanna round
     * them, and from each the ground walked out from the water's edge in the four directions that end in savanna: the
     * height above the water at each distance, how many banks drop more than {@link #BANK_DROP} blocks within 4 of the
     * water, ponds met on the floodplain, and the river's depth. The real thing: big savanna rivers run through a wide flat
     * floodplain a block or two above the dry-season water (the Nile, the Okavango, the Luangwa). The step down to the
     * low strip by the water ({@code docs/plans/savanna-rivers.md}, 4 blocks back) is cut later in real chunks
     * ({@code worldgen/RiverBankFeature}), not in the noise, so here the floodplain should lie 1 block above the water.
     */
    @GameTest(template = "arena", timeoutTicks = 400, batch = "savanna_maps")
    public static void savannaRiversRunThroughFlatLand(GameTestHelper helper) {
        var registries = helper.getLevel().registryAccess();
        int[] offsets = RIVER_OFFSETS;
        List<List<Integer>> above = new ArrayList<>();
        for (int o : offsets) {
            above.add(new ArrayList<>());
        }
        List<Integer> depths = new ArrayList<>();
        int banks = 0, drops = 0, ponds = 0;
        StringBuilder report = new StringBuilder();
        for (long seed : GROUND_SEEDS) {
            Climate.Sampler sampler = BiomeMaps.sampler(registries, seed);
            MultiNoiseBiomeSource source = BiomeMaps.bigSavannaSource(registries, seed);
            BiomeMaps.Ground ground = BiomeMaps.ground(registries, source, seed, helper.getLevel());
            byte[] map = BiomeMaps.map(source, sampler);
            List<Integer> cells = new ArrayList<>();
            for (int c = 0; c < map.length; c++) {
                int i = c / BiomeMaps.SIDE, j = c % BiomeMaps.SIDE;
                if (map[c] == BiomeMaps.RIVER && i > 0 && j > 0 && i < BiomeMaps.SIDE - 1 && j < BiomeMaps.SIDE - 1
                        && BiomeMaps.riverBeside(map, c, BiomeMaps.SAVANNA)) {
                    cells.add(c);
                }
            }
            java.util.Collections.shuffle(cells, new java.util.Random(seed));
            int seedBanks = 0;
            for (int c : cells) {
                if (seedBanks >= RIVER_BANKS) {
                    break;
                }
                int x = -BiomeMaps.HALF + (c / BiomeMaps.SIDE) * BiomeMaps.STEP;
                int z = -BiomeMaps.HALF + (c % BiomeMaps.SIDE) * BiomeMaps.STEP;
                if (ground.height(x, z) > SEA_TOP) {
                    continue; // the river's own biome is a little wider than its water
                }
                for (int[] d : new int[][] {{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
                    int edge = -1, deepest = SEA_TOP;
                    for (int k = 0; k <= 48; k++) {
                        int h = ground.height(x + d[0] * k, z + d[1] * k);
                        if (h > SEA_TOP) {
                            edge = k;
                            break;
                        }
                        deepest = Math.min(deepest, h);
                    }
                    int far = edge + offsets[offsets.length - 1];
                    if (edge < 0 || !source.getNoiseBiome(QuartPos.fromBlock(x + d[0] * far), QuartPos.fromBlock(SavannaSpawn.SAMPLE_Y),
                            QuartPos.fromBlock(z + d[1] * far), sampler).is(BiomeTags.IS_SAVANNA)) {
                        continue;
                    }
                    seedBanks++;
                    depths.add(SEA_TOP + 1 - deepest);
                    boolean drop = false, pond = false;
                    for (int n = 0; n < offsets.length; n++) {
                        int k = edge + offsets[n];
                        int a = ground.height(x + d[0] * k, z + d[1] * k) - (SEA_TOP + 1);
                        above.get(n).add(a);
                        drop |= offsets[n] <= 4 && a > BANK_DROP;
                        pond |= offsets[n] >= 2 && a < 0;
                    }
                    drops += drop ? 1 : 0;
                    ponds += pond ? 1 : 0;
                }
            }
            banks += seedBanks;
            report.append(String.format("%n  seed %d: %d banks", seed, seedBanks));
        }
        StringBuilder profile = new StringBuilder();
        for (int n = 0; n < offsets.length; n++) {
            profile.append(String.format(" %d:%d(%d)", offsets[n], middle(above.get(n), 0.5), middle(above.get(n), 0.9)));
        }
        String all = String.format("%d banks; height above the water by distance from its edge, median (90%% at most):%s; "
                + "%.0f%% drop more than %d within 4 of the water; %.0f%% meet a pond on the floodplain; river depth median %d, 10%% at most %d%s",
                banks, profile, banks == 0 ? 0 : 100.0 * drops / banks, BANK_DROP, banks == 0 ? 0 : 100.0 * ponds / banks,
                middle(depths, 0.5), middle(depths, 0.1), report);
        SavannaMod.LOGGER.info("[biome maps] savanna rivers: {}", all);
        helper.assertTrue(banks >= 30, "too few savanna river banks found to measure: " + all);
        helper.assertTrue(drops <= RIVER_DROPS_MOST * banks, "savanna rivers still sit in sloped valleys: " + all);
        helper.assertTrue(ponds <= RIVER_PONDS_MOST * banks, "ponds on the savanna's floodplain: " + all);
        helper.assertTrue(middle(depths, 0.5) >= RIVER_DEPTH_LEAST, "savanna rivers too shallow: " + all);
        for (int n = 0; n < offsets.length; n++) {
            if (offsets[n] >= 2 && offsets[n] <= FLOODPLAIN_OUT) {
                helper.assertTrue(middle(above.get(n), 0.5) <= 1 && middle(above.get(n), 0.9) <= 2,
                        "the floodplain is not a block above the water " + offsets[n] + " blocks out: " + all);
            }
        }
        helper.succeed();
    }

    /** Distances out from the water's edge the ground is measured at, banks measured a seed, and the limits. */
    static final int[] RIVER_OFFSETS = {0, 1, 2, 3, 4, 6, 8, 12, 16, 24, 32};
    /** How far out the floodplain must lie a block above the water (median 1, nine in ten at most 2). */
    static final int RIVER_BANKS = 80, BANK_DROP = 2, RIVER_DEPTH_LEAST = 3, FLOODPLAIN_OUT = 12;
    /**
     * How much floodplain the savanna rivers have (floodplain trees, step 1, 2026-11-13, {@code docs/plans/floodplain-trees.md}),
     * read from the noise on {@link #GROUND_SEEDS}, so the trees' spacing fits the real land: from river banks with
     * savanna behind them, how far the floodplain biome ({@link SavannaRegion#SAVANNA_FLOODPLAIN}) reaches out from the
     * water's edge (read every 4 blocks, the biome's own grain), and how much of that is low ground (2 blocks or less over
     * the water, where mounds keep off); on the map, the floodplain's share of the savanna, how many blocks of it a block
     * of savanna river has, and how much lies far from any river (a dry valley).
     */
    @GameTest(template = "arena", timeoutTicks = 400, batch = "savanna_maps")
    public static void floodplainWidthIsMeasured(GameTestHelper helper) {
        var registries = helper.getLevel().registryAccess();
        List<Integer> widths = new ArrayList<>(), lows = new ArrayList<>(), riverBiomeOver = new ArrayList<>();
        int banks = 0, none = 0;
        long floodCells = 0, savannaCells = 0, riverCells = 0, farCells = 0;
        StringBuilder report = new StringBuilder();
        for (long seed : GROUND_SEEDS) {
            Climate.Sampler sampler = BiomeMaps.sampler(registries, seed);
            MultiNoiseBiomeSource source = BiomeMaps.bigSavannaSource(registries, seed);
            BiomeMaps.Ground ground = BiomeMaps.ground(registries, source, seed, helper.getLevel());
            byte[] map = BiomeMaps.map(source, sampler);
            int side = BiomeMaps.SIDE;
            boolean[] flood = new boolean[map.length];
            for (int c = 0; c < map.length; c++) {
                if (map[c] != BiomeMaps.SAVANNA) {
                    continue;
                }
                savannaCells++;
                int x = -BiomeMaps.HALF + (c / side) * BiomeMaps.STEP, z = -BiomeMaps.HALF + (c % side) * BiomeMaps.STEP;
                flood[c] = floodplain(source, sampler, x, z);
                floodCells += flood[c] ? 1 : 0;
            }
            List<Integer> cells = new ArrayList<>();
            for (int c = 0; c < map.length; c++) {
                int i = c / side, j = c % side;
                if (map[c] != BiomeMaps.RIVER || i == 0 || j == 0 || i == side - 1 || j == side - 1) {
                    continue;
                }
                boolean bySavanna = BiomeMaps.riverBeside(map, c, BiomeMaps.SAVANNA);
                if (bySavanna) {
                    riverCells++;
                    cells.add(c);
                }
            }
            for (int c = 0; c < map.length; c++) {
                if (!flood[c]) {
                    continue;
                }
                boolean near = false;
                int i = c / side, j = c % side;
                for (int di = -8; di <= 8 && !near; di++) {
                    for (int dj = -8; dj <= 8 && !near; dj++) {
                        int a = i + di, b = j + dj;
                        near = a >= 0 && b >= 0 && a < side && b < side && map[a * side + b] == BiomeMaps.RIVER;
                    }
                }
                farCells += near ? 0 : 1;
            }
            java.util.Collections.shuffle(cells, new java.util.Random(seed));
            int seedBanks = 0;
            for (int c : cells) {
                if (seedBanks >= RIVER_BANKS) {
                    break;
                }
                int x = -BiomeMaps.HALF + (c / side) * BiomeMaps.STEP, z = -BiomeMaps.HALF + (c % side) * BiomeMaps.STEP;
                if (ground.height(x, z) > SEA_TOP) {
                    continue;
                }
                for (int[] d : new int[][] {{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
                    int edge = -1;
                    for (int k = 0; k <= 48; k++) {
                        if (ground.height(x + d[0] * k, z + d[1] * k) > SEA_TOP) {
                            edge = k;
                            break;
                        }
                    }
                    if (edge < 0 || !source.getNoiseBiome(QuartPos.fromBlock(x + d[0] * (edge + 300)), QuartPos.fromBlock(SavannaSpawn.SAMPLE_Y),
                            QuartPos.fromBlock(z + d[1] * (edge + 300)), sampler).is(BiomeTags.IS_SAVANNA)) {
                        continue; // only banks with savanna behind them
                    }
                    seedBanks++;
                    int width = 0, low = 0, start = 0;
                    while (start < 64 && source.getNoiseBiome(QuartPos.fromBlock(x + d[0] * (edge + start)), QuartPos.fromBlock(SavannaSpawn.SAMPLE_Y),
                            QuartPos.fromBlock(z + d[1] * (edge + start)), sampler).is(BiomeTags.IS_RIVER)) {
                        start += 4; // the river's biome reaches a little past its water
                    }
                    riverBiomeOver.add(start);
                    for (int k = start; k <= FLOOD_LOOK; k += 4) {
                        int bx = x + d[0] * (edge + k), bz = z + d[1] * (edge + k);
                        if (!floodplain(source, sampler, bx, bz)) {
                            break;
                        }
                        width = k + 4;
                        if (ground.height(bx, bz) - (SEA_TOP + 1) <= 1) {
                            low = k + 4; // the ground's top block 2 or less over the water's top
                        }
                    }
                    widths.add(width);
                    lows.add(low);
                    none += width == 0 ? 1 : 0;
                }
            }
            banks += seedBanks;
            report.append(String.format("%n  seed %d: %d banks", seed, seedBanks));
        }
        String all = String.format("%d banks; floodplain width from the water's edge median %d, 10%% %d, 90%% %d (none on %.0f%%, %d or more on %.0f%%); "
                + "low ground (2 or less over the water) median %d, 90%% %d; the floodplain %.1f%% of the savanna, %.0f blocks of it a block of "
                + "savanna river, %.0f%% of it more than 256 blocks from a river; the river's biome reaches past its water median %d, 90%% %d%s",
                banks, middle(widths, 0.5), middle(widths, 0.1), middle(widths, 0.9), banks == 0 ? 0 : 100.0 * none / banks,
                FLOOD_LOOK, banks == 0 ? 0 : 100.0 * widths.stream().filter(w -> w > FLOOD_LOOK).count() / banks,
                middle(lows, 0.5), middle(lows, 0.9), savannaCells == 0 ? 0 : 100.0 * floodCells / savannaCells,
                riverCells == 0 ? 0 : (double) floodCells * BiomeMaps.STEP / riverCells, floodCells == 0 ? 0 : 100.0 * farCells / floodCells,
                middle(riverBiomeOver, 0.5), middle(riverBiomeOver, 0.9), report);
        SavannaMod.LOGGER.info("[biome maps] floodplain: {}", all);
        helper.assertTrue(banks >= 30, "too few savanna river banks found to measure: " + all);
        helper.assertTrue(middle(widths, 0.5) >= FLOOD_WIDTH_LEAST && none <= FLOOD_NONE_MOST * banks,
                "the floodplain too narrow for its trees: " + all);
        double share = savannaCells == 0 ? 0 : (double) floodCells / savannaCells;
        helper.assertTrue(share >= FLOOD_SHARE[0] && share <= FLOOD_SHARE[1], "the floodplain's share of the savanna out of its band: " + all);
        helper.succeed();
    }

    /**
     * How wide the savanna rivers' water is (the user, 2026-11-14: rivers to be made bigger before the river animals;
     * measure first), read from the noise on {@link #GROUND_SEEDS}: at river spots with savanna beside them and water
     * there, the run of water through the spot along four lines (east-west, north-south and the two diagonals, a
     * diagonal step counted as 1.41 blocks); the shortest of the four is the river's width across. Only measures: no limit
     * but enough spots found.
     */
    @GameTest(template = "arena", timeoutTicks = 400, batch = "savanna_maps")
    public static void riverWidthIsMeasured(GameTestHelper helper) {
        var registries = helper.getLevel().registryAccess();
        List<Integer> widths = new ArrayList<>();
        List<List<Integer>> byBand = new ArrayList<>();
        for (int b = 0; b < INLAND_NAMES.length; b++) {
            byBand.add(new ArrayList<>());
        }
        long[] savannaCells = new long[INLAND_NAMES.length], riverCells = new long[INLAND_NAMES.length];
        List<List<Integer>> depthByBand = new ArrayList<>(), shallowByBand = new ArrayList<>();
        for (int b = 0; b < INLAND_NAMES.length; b++) {
            depthByBand.add(new ArrayList<>());
            shallowByBand.add(new ArrayList<>());
        }
        int spots = 0;
        StringBuilder report = new StringBuilder();
        int[][] lines = {{1, 0}, {0, 1}, {1, 1}, {1, -1}};
        int qy = QuartPos.fromBlock(SavannaSpawn.SAMPLE_Y);
        for (long seed : GROUND_SEEDS) {
            Climate.Sampler sampler = BiomeMaps.sampler(registries, seed);
            MultiNoiseBiomeSource source = BiomeMaps.bigSavannaSource(registries, seed);
            BiomeMaps.Ground ground = BiomeMaps.ground(registries, source, seed, helper.getLevel());
            byte[] map = BiomeMaps.map(source, sampler);
            int side = BiomeMaps.SIDE;
            List<Integer> cells = new ArrayList<>();
            for (int c = 0; c < map.length; c++) {
                int i = c / side, j = c % side;
                if (map[c] == BiomeMaps.SAVANNA) {
                    savannaCells[inlandBand(sampler, -BiomeMaps.HALF + i * BiomeMaps.STEP, qy, -BiomeMaps.HALF + j * BiomeMaps.STEP)]++;
                }
                if (map[c] != BiomeMaps.RIVER || i == 0 || j == 0 || i == side - 1 || j == side - 1) {
                    continue;
                }
                // the valley's own line only (Minecraft's river band of weirdness), as before the river's biome widened:
                // a wide stretch is met more often than a narrow one, the yardstick the widths were agreed by
                int px = -BiomeMaps.HALF + i * BiomeMaps.STEP, pz = -BiomeMaps.HALF + j * BiomeMaps.STEP;
                float weird = Climate.unquantizeCoord(sampler.sample(QuartPos.fromBlock(px), qy, QuartPos.fromBlock(pz)).weirdness());
                if (Math.abs(weird) < 0.05F && BiomeMaps.riverBeside(map, c, BiomeMaps.SAVANNA)) {
                    cells.add(c);
                    riverCells[inlandBand(sampler, -BiomeMaps.HALF + i * BiomeMaps.STEP, qy, -BiomeMaps.HALF + j * BiomeMaps.STEP)]++;
                }
            }
            java.util.Collections.shuffle(cells, new java.util.Random(seed));
            List<Integer> seedWidths = new ArrayList<>();
            for (int c : cells) {
                if (seedWidths.size() >= RIVER_WIDTH_SPOTS) {
                    break;
                }
                int x = -BiomeMaps.HALF + (c / side) * BiomeMaps.STEP, z = -BiomeMaps.HALF + (c % side) * BiomeMaps.STEP;
                if (ground.height(x, z) > SEA_TOP) {
                    continue; // the river's biome over dry ground
                }
                double across = Double.MAX_VALUE;
                int deepest = 0, shallow = 0, wet = 1;
                for (int[] d : lines) {
                    int run = 1, deep = SEA_TOP + 1 - ground.height(x, z), low = deep <= 3 ? 1 : 0;
                    for (int sign : new int[] {1, -1}) {
                        for (int k = 1; k <= WIDTH_LOOK; k++) {
                            int h = ground.height(x + sign * d[0] * k, z + sign * d[1] * k);
                            if (h > SEA_TOP) {
                                break;
                            }
                            run++;
                            deep = Math.max(deep, SEA_TOP + 1 - h);
                            low += SEA_TOP + 1 - h <= 3 ? 1 : 0;
                        }
                    }
                    double length = run * (d[0] != 0 && d[1] != 0 ? Math.sqrt(2) : 1);
                    if (length < across) {
                        across = length;
                        deepest = deep;
                        shallow = low;
                        wet = run;
                    }
                }
                seedWidths.add((int) Math.round(across));
                int band = inlandBand(sampler, x, qy, z);
                byBand.get(band).add((int) Math.round(across));
                depthByBand.get(band).add(deepest);
                shallowByBand.get(band).add((int) Math.round(100.0 * shallow / wet));
            }
            spots += seedWidths.size();
            widths.addAll(seedWidths);
            report.append(String.format("%n  seed %d: %d spots, median %d, 10%% %d, 90%% %d, widest %d", seed, seedWidths.size(),
                    middle(seedWidths, 0.5), middle(seedWidths, 0.1), middle(seedWidths, 0.9), middle(seedWidths, 1.0)));
        }
        String all = String.format("%d spots; river water width across median %d, 10%% at most %d, 25%% %d, 75%% %d, 90%% %d, widest %d%s",
                spots, middle(widths, 0.5), middle(widths, 0.1), middle(widths, 0.25), middle(widths, 0.75), middle(widths, 0.9),
                middle(widths, 1.0), report);
        StringBuilder bands = new StringBuilder();
        long allSavanna = java.util.Arrays.stream(savannaCells).sum(), allRiver = java.util.Arrays.stream(riverCells).sum();
        for (int b = 0; b < INLAND_NAMES.length; b++) {
            List<Integer> w = byBand.get(b);
            bands.append(String.format("%n  %s: savanna %.0f%%, river beside savanna %.0f%%, %d spots, width median %d, 25%% %d, 75%% %d, 90%% %d, deepest across median %d (25%% %d, 90%% %d), shallows (3 deep or less) %d%% of the way across",
                    INLAND_NAMES[b], allSavanna == 0 ? 0 : 100.0 * savannaCells[b] / allSavanna, allRiver == 0 ? 0 : 100.0 * riverCells[b] / allRiver,
                    w.size(), middle(w, 0.5), middle(w, 0.25), middle(w, 0.75), middle(w, 0.9),
                    middle(depthByBand.get(b), 0.5), middle(depthByBand.get(b), 0.25), middle(depthByBand.get(b), 0.9),
                    middle(shallowByBand.get(b), 0.5)));
        }
        all += String.format("%n by how far inland (Minecraft's continentalness bands):%s", bands);
        SavannaMod.LOGGER.info("[biome maps] river width: {}", all);
        helper.assertTrue(spots >= 30, "too few savanna river spots found to measure: " + all);
        helper.succeed();
    }

    /** Oxbows and pans rework, step 1: river banks per seed, dry spots per seed, floodplain spots per seed. */
    static final int POOL_BANKS = 60, PAN_SPOTS = 100, POOL_TRIES = 80;
    static final int[] POOL_FLOOD = {32, 48, 64, 96, 128};
    static final int[] PAN_RADII = {10, 20, 30, 40};

    /**
     * Oxbows and pans rework, step 1 (the user, 2026-11-18: "there more like tiny ponds", "start measuring"; plan
     * {@code docs/plans/oxbows-and-pans.md}), read from the noise on {@link #GROUND_SEEDS}. Only measures, no limit but
     * enough spots:
     * <ul>
     * <li><b>room for oxbows</b>: from savanna river banks, by how far inland, how far the floodplain biome reaches out
     * from the water's edge, and how far from the edge the ground stays within one block (flat enough for a lake);</li>
     * <li><b>room for pans</b>: at dry savanna spots off the floodplain, how often the ground within 10, 20, 30, 40 blocks
     * stays within 1, 2, 3 blocks of height, how often no termite mound place ({@link MoundPlaces}) lies that near, and
     * how far the nearest river is;</li>
     * <li><b>today's pools</b>: at floodplain spots, how often today's oxbow and pan (sizes and rules of
     * {@code FloodplainPoolFeature}, a square of their usual size) would fit: level within a block, above the water, no
     * water within 8 blocks.</li>
     * </ul>
     */
    @GameTest(template = "arena", timeoutTicks = 400, batch = "savanna_maps")
    public static void oxbowAndPanRoomIsMeasured(GameTestHelper helper) {
        var registries = helper.getLevel().registryAccess();
        int bands = INLAND_NAMES.length, qy = QuartPos.fromBlock(SavannaSpawn.SAMPLE_Y);
        List<List<Integer>> floodBy = new ArrayList<>(), flatBy = new ArrayList<>();
        for (int b = 0; b < bands; b++) {
            floodBy.add(new ArrayList<>());
            flatBy.add(new ArrayList<>());
        }
        int panSpots = 0;
        int[][] panRelief = new int[PAN_RADII.length][4]; // within 1, 2, 3 blocks; clear of mound places
        int[] panFlatAndClear = new int[PAN_RADII.length];
        List<Integer> riverFar = new ArrayList<>();
        int tries = 0, oxbowFits = 0, panFits = 0, oxbowLevel = 0, panLevel = 0;
        for (long seed : GROUND_SEEDS) {
            Climate.Sampler sampler = BiomeMaps.sampler(registries, seed);
            MultiNoiseBiomeSource source = BiomeMaps.bigSavannaSource(registries, seed);
            BiomeMaps.Ground ground = BiomeMaps.ground(registries, source, seed, helper.getLevel());
            byte[] map = BiomeMaps.map(source, sampler);
            int side = BiomeMaps.SIDE;
            List<Integer> rivers = new ArrayList<>(), dry = new ArrayList<>(), flood = new ArrayList<>();
            for (int c = 0; c < map.length; c++) {
                int i = c / side, j = c % side;
                if (i < 2 || j < 2 || i >= side - 2 || j >= side - 2) {
                    continue;
                }
                int x = -BiomeMaps.HALF + i * BiomeMaps.STEP, z = -BiomeMaps.HALF + j * BiomeMaps.STEP;
                if (map[c] == BiomeMaps.RIVER && BiomeMaps.riverBeside(map, c, BiomeMaps.SAVANNA)) {
                    rivers.add(c);
                } else if (map[c] == BiomeMaps.SAVANNA) {
                    (floodplain(source, sampler, x, z) ? flood : dry).add(c);
                }
            }
            java.util.Random dice = new java.util.Random(seed);
            java.util.Collections.shuffle(rivers, dice);
            java.util.Collections.shuffle(dry, dice);
            java.util.Collections.shuffle(flood, dice);
            // room for oxbows
            int seedBanks = 0;
            for (int c : rivers) {
                if (seedBanks >= POOL_BANKS) {
                    break;
                }
                int x = -BiomeMaps.HALF + (c / side) * BiomeMaps.STEP, z = -BiomeMaps.HALF + (c % side) * BiomeMaps.STEP;
                if (ground.height(x, z) > SEA_TOP) {
                    continue;
                }
                int band = inlandBand(sampler, x, qy, z);
                for (int[] d : new int[][] {{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
                    int edge = -1;
                    for (int k = 0; k <= 64; k++) {
                        if (ground.height(x + d[0] * k, z + d[1] * k) > SEA_TOP) {
                            edge = k;
                            break;
                        }
                    }
                    if (edge < 0 || !source.getNoiseBiome(QuartPos.fromBlock(x + d[0] * (edge + 300)), qy,
                            QuartPos.fromBlock(z + d[1] * (edge + 300)), sampler).is(BiomeTags.IS_SAVANNA)) {
                        continue;
                    }
                    seedBanks++;
                    int start = 0, width = 0;
                    while (start < 64 && source.getNoiseBiome(QuartPos.fromBlock(x + d[0] * (edge + start)), qy,
                            QuartPos.fromBlock(z + d[1] * (edge + start)), sampler).is(BiomeTags.IS_RIVER)) {
                        start += 4;
                    }
                    for (int k = start; k <= FLOOD_LOOK; k += 4) {
                        if (!floodplain(source, sampler, x + d[0] * (edge + k), z + d[1] * (edge + k))) {
                            break;
                        }
                        width = k + 4;
                    }
                    // how far out the ground stays within a block (and dry)
                    int first = ground.height(x + d[0] * edge, z + d[1] * edge), lo = first, hi = first, flat = 0;
                    for (int k = 2; k <= 160; k += 2) {
                        int h = ground.height(x + d[0] * (edge + k), z + d[1] * (edge + k));
                        lo = Math.min(lo, h);
                        hi = Math.max(hi, h);
                        if (hi - lo > 1 || h <= SEA_TOP) {
                            break;
                        }
                        flat = k;
                    }
                    floodBy.get(band).add(width);
                    flatBy.get(band).add(flat);
                }
            }
            // room for pans
            int seedPans = 0;
            for (int c : dry) {
                if (seedPans >= PAN_SPOTS) {
                    break;
                }
                int i = c / side, j = c % side;
                int x = -BiomeMaps.HALF + i * BiomeMaps.STEP, z = -BiomeMaps.HALF + j * BiomeMaps.STEP;
                int mid = ground.height(x, z);
                if (mid <= SEA_TOP + 2) {
                    continue;
                }
                seedPans++;
                int[] lo = new int[PAN_RADII.length], hi = new int[PAN_RADII.length];
                java.util.Arrays.fill(lo, mid);
                java.util.Arrays.fill(hi, mid);
                int far = PAN_RADII[PAN_RADII.length - 1];
                for (int dx = -far; dx <= far; dx += 5) {
                    for (int dz = -far; dz <= far; dz += 5) {
                        double r = Math.sqrt(dx * dx + dz * dz);
                        if (r > far) {
                            continue;
                        }
                        int h = ground.height(x + dx, z + dz);
                        for (int k = 0; k < PAN_RADII.length; k++) {
                            if (r <= PAN_RADII[k]) {
                                lo[k] = Math.min(lo[k], h);
                                hi[k] = Math.max(hi[k], h);
                            }
                        }
                    }
                }
                List<MoundPlaces.Place> mounds = MoundPlaces.near(seed, x, z, far + 24, MoundPlaces.Numbers.DEFAULT);
                for (int k = 0; k < PAN_RADII.length; k++) {
                    int relief = hi[k] - lo[k];
                    for (int t = 1; t <= 3; t++) {
                        panRelief[k][t - 1] += relief <= t ? 1 : 0;
                    }
                    final int reach = PAN_RADII[k] + 8;
                    boolean clear = mounds.stream()
                            .noneMatch(p -> Math.hypot(p.middle().getX() - x, p.middle().getZ() - z) <= reach);
                    panRelief[k][3] += clear ? 1 : 0;
                    panFlatAndClear[k] += clear && relief <= 2 ? 1 : 0;
                }
                int near = -1;
                for (int r = 0; r <= 40 && near < 0; r++) {
                    for (int a = -r; a <= r && near < 0; a++) {
                        for (int b : new int[] {-r, r}) {
                            int[][] cells = {{i + a, j + b}, {i + b, j + a}};
                            for (int[] q : cells) {
                                if (q[0] >= 0 && q[1] >= 0 && q[0] < side && q[1] < side && map[q[0] * side + q[1]] == BiomeMaps.RIVER) {
                                    near = r * BiomeMaps.STEP;
                                }
                            }
                        }
                    }
                }
                riverFar.add(near < 0 ? 9999 : near);
            }
            panSpots += seedPans;
            // today's pools
            int seedTries = 0;
            for (int c : flood) {
                if (seedTries >= POOL_TRIES) {
                    break;
                }
                seedTries++;
                int x = -BiomeMaps.HALF + (c / side) * BiomeMaps.STEP, z = -BiomeMaps.HALF + (c % side) * BiomeMaps.STEP;
                boolean oxLevel = todayLevel(ground, x, z, 20), pLevel = todayLevel(ground, x, z, 9);
                oxbowLevel += oxLevel ? 1 : 0;
                panLevel += pLevel ? 1 : 0;
                oxbowFits += oxLevel && todayDry(ground, x, z, 20) ? 1 : 0;
                panFits += pLevel && todayDry(ground, x, z, 9) ? 1 : 0;
            }
            tries += seedTries;
        }
        StringBuilder out = new StringBuilder("room for oxbows (floodplain width from the water's edge, and how far the ground stays within a block):");
        for (int b = 0; b < bands; b++) {
            List<Integer> w = floodBy.get(b), f = flatBy.get(b);
            out.append(String.format("%n  %s: %d banks, floodplain median %d (25%% %d, 75%% %d, 90%% %d), none %.0f%%;", INLAND_NAMES[b], w.size(),
                    middle(w, 0.5), middle(w, 0.25), middle(w, 0.75), middle(w, 0.9), 100.0 * (1 - share(w, 4))));
            for (int t : POOL_FLOOD) {
                out.append(String.format(" %d+ %.0f%%", t, 100.0 * share(w, t)));
            }
            out.append(String.format("; flat median %d (75%% %d, 90%% %d)", middle(f, 0.5), middle(f, 0.75), middle(f, 0.9)));
        }
        out.append(String.format("%nroom for pans (%d dry savanna spots off the floodplain; ground within r stays within 1 / 2 / 3 blocks; "
                + "no mound place within r+8; both within 2 and clear):", panSpots));
        for (int k = 0; k < PAN_RADII.length; k++) {
            out.append(String.format("%n  r %d: %.0f%% / %.0f%% / %.0f%%; clear of mounds %.0f%%; flat and clear %.0f%%", PAN_RADII[k],
                    pct(panRelief[k][0], panSpots), pct(panRelief[k][1], panSpots), pct(panRelief[k][2], panSpots),
                    pct(panRelief[k][3], panSpots), pct(panFlatAndClear[k], panSpots)));
        }
        out.append(String.format("%n  nearest river (on the 32-block map) median %d, 25%% %d, 75%% %d", middle(riverFar, 0.5),
                middle(riverFar, 0.25), middle(riverFar, 0.75)));
        out.append(String.format("%ntoday's pools at %d floodplain spots: an oxbow (20 square) level %.0f%%, fits %.0f%%; a pan (9 square) level %.0f%%, fits %.0f%%",
                tries, pct(oxbowLevel, tries), pct(oxbowFits, tries), pct(panLevel, tries), pct(panFits, tries)));
        SavannaMod.LOGGER.info("[biome maps] oxbow and pan room: {}", out);
        helper.assertTrue(floodBy.stream().mapToInt(List::size).sum() >= 30 && panSpots >= 30, "too few spots found to measure: " + out);
        helper.succeed();
    }

    private static double pct(int part, int all) {
        return all == 0 ? 0 : 100.0 * part / all;
    }

    /** Today's pool rule: the ground over a square of {@code size} within a block, above the river's water, at most 4 over it. */
    private static boolean todayLevel(BiomeMaps.Ground ground, int x, int z, int size) {
        int lo = Integer.MAX_VALUE, hi = Integer.MIN_VALUE;
        for (int dx = -size / 2 - 1; dx <= size / 2 + 1; dx += 3) {
            for (int dz = -size / 2 - 1; dz <= size / 2 + 1; dz += 3) {
                int h = ground.height(x + dx, z + dz);
                lo = Math.min(lo, h);
                hi = Math.max(hi, h);
            }
        }
        return hi - lo <= 1 && lo > SEA_TOP && lo <= SEA_TOP + 4;
    }

    /** Today's pool rule: no water within 8 blocks of the square (read every 4 blocks). */
    private static boolean todayDry(BiomeMaps.Ground ground, int x, int z, int size) {
        int reach = size / 2 + 1 + 8;
        for (int dx = -reach; dx <= reach; dx += 4) {
            for (int dz = -reach; dz <= reach; dz += 4) {
                if (ground.height(x + dx, z + dz) <= SEA_TOP) {
                    return false;
                }
            }
        }
        return true;
    }

    /**
     * Sand banks step 1 (2026-11-16, {@code docs/plans/sand-banks.md}): how the savanna rivers bend, on {@link #GROUND_SEEDS}.
     * From river spots beside savanna, the river's middle line (weirdness 0) is walked both ways in {@link #BEND_STEP}-block
     * steps while it stays in savanna or its river. The real bend at a step is the walked line's turn over a window either
     * side ({@link #BEND_WINDOWS}, blocks each way); the report gives, for each window and radius limit, how often a bend
     * comes, by how far inland; and how often the noise read at one point ({@link com.antcolonies.savanna.worldgen.RiverBends},
     * slopes {@link #BEND_SPANS} apart) puts the inside on the same side as the walked line. The noise only (no ground
     * heights: an earlier version that also asked the water took 11 minutes). Only measures.
     */
    @GameTest(template = "arena", timeoutTicks = 400, batch = "savanna_maps")
    public static void riverBendsAreMeasured(GameTestHelper helper) {
        var registries = helper.getLevel().registryAccess();
        int[] limits = {40, 60, 80, 110, 150};
        int[] windows = BEND_WINDOWS, spans = BEND_SPANS;
        int bands = INLAND_NAMES.length;
        double[] length = new double[bands];
        int[][][] bends = new int[windows.length][limits.length][bands];
        List<List<List<Integer>>> bendLengths = new ArrayList<>();
        for (int w = 0; w < windows.length; w++) {
            bendLengths.add(new ArrayList<>());
            for (int L = 0; L < limits.length; L++) {
                bendLengths.get(w).add(new ArrayList<>());
            }
        }
        // agreement of the point reading with the walked turn (when the walked radius is under 120), and of the water
        int[][] pointSame = new int[windows.length][spans.length], pointAll = new int[windows.length][spans.length];
        int walks = 0;
        // sand banks ({@code worldgen/SandBanks}): runs of steps where a bank 12 blocks off the middle line is sand
        int[] sandBanks = new int[bands];
        List<Integer> sandLengths = new ArrayList<>();
        long start = System.nanoTime();
        int qy = QuartPos.fromBlock(SavannaSpawn.SAMPLE_Y);
        for (long seed : GROUND_SEEDS) {
            Climate.Sampler sampler = BiomeMaps.sampler(registries, seed);
            MultiNoiseBiomeSource source = BiomeMaps.bigSavannaSource(registries, seed);
            // (Minecraft's own weirdness, whose zero is the river's middle line; the world's is moved off it where rivers end)
            var weird = com.antcolonies.savanna.worldgen.RiverBends.weirdness(sampler);
            byte[] map = BiomeMaps.map(source, sampler);
            int side = BiomeMaps.SIDE;
            List<Integer> starts = new ArrayList<>();
            for (int c = 0; c < map.length; c++) {
                int i = c / side, j = c % side;
                if (map[c] == BiomeMaps.RIVER && i > 0 && j > 0 && i < side - 1 && j < side - 1 && BiomeMaps.riverBeside(map, c, BiomeMaps.SAVANNA)) {
                    starts.add(c);
                }
            }
            java.util.Collections.shuffle(starts, new java.util.Random(seed));
            java.util.Set<Long> walked = new java.util.HashSet<>();
            int seedWalks = 0;
            for (int c : starts) {
                if (seedWalks >= BEND_WALKS) {
                    break;
                }
                double[] p = {-BiomeMaps.HALF + (c / side) * BiomeMaps.STEP, -BiomeMaps.HALF + (c % side) * BiomeMaps.STEP};
                if (!toMiddle(weird, p) || walked.contains(cellKey(p))) {
                    continue;
                }
                walks++;
                seedWalks++;
                java.util.Set<Long> mine = new java.util.HashSet<>();
                // the walked line, both ways joined: x, z, band, then the point reading's curvature for each span
                java.util.ArrayDeque<double[]> line = new java.util.ArrayDeque<>();
                for (int dir : new int[] {1, -1}) {
                    double[] q = p.clone();
                    for (int s = 0; s < BEND_WALK / BEND_STEP; s++) {
                        int ci = (int) Math.floor((q[0] + BiomeMaps.HALF) / BiomeMaps.STEP + 0.5), cj = (int) Math.floor((q[1] + BiomeMaps.HALF) / BiomeMaps.STEP + 0.5);
                        if (ci < 0 || cj < 0 || ci >= side || cj >= side) {
                            break;
                        }
                        int cc = ci * side + cj;
                        if (map[cc] != BiomeMaps.SAVANNA && !(map[cc] == BiomeMaps.RIVER && BiomeMaps.riverBeside(map, cc, BiomeMaps.SAVANNA))) {
                            break;
                        }
                        if (!riverAt(source, sampler, q)) {
                            break; // the river has ended here (the drylands)
                        }
                        long key = cellKey(q);
                        if (walked.contains(key) && !mine.contains(key)) {
                            break; // another walk's river
                        }
                        mine.add(key);
                        int x = (int) Math.floor(q[0]), z = (int) Math.floor(q[1]);
                        double[] row = new double[6 + spans.length];
                        row[0] = q[0];
                        row[1] = q[1];
                        row[2] = inlandBand(sampler, x, qy, z);
                        var r = com.antcolonies.savanna.worldgen.RiverBends.read(weird, x, z);
                        double g = Math.hypot(r.gx(), r.gz());
                        row[3] = g < 1e-12 ? 0 : r.gx() / g;
                        row[4] = g < 1e-12 ? 0 : r.gz() / g;
                        for (int h = 0; h < spans.length; h++) {
                            row[5 + h] = com.antcolonies.savanna.worldgen.RiverBends.read(weird, x, z, spans[h]).curvature();
                        }
                        row[5 + spans.length] = sandSide(sampler, seed, x, z, row[3], row[4]);
                        if (s > 0 || dir == 1) {
                            if (dir == 1) {
                                line.addLast(row);
                            } else {
                                line.addFirst(row);
                            }
                        }
                        double tx = -r.gz() * dir, tz = r.gx() * dir, tl = Math.hypot(tx, tz);
                        if (tl < 1e-12) {
                            break;
                        }
                        q[0] += BEND_STEP * tx / tl;
                        q[1] += BEND_STEP * tz / tl;
                        if (!toMiddle(weird, q)) {
                            break;
                        }
                    }
                }
                walked.addAll(mine);
                double[][] pts = line.toArray(new double[0][]);
                int n = pts.length;
                for (double[] pt : pts) {
                    length[(int) pt[2]] += BEND_STEP;
                }
                if (n < 3) {
                    continue;
                }
                int sandRun = 0, sandSide = 0;
                for (int i = 0; i <= n; i++) {
                    int here = i < n ? (int) pts[i][5 + spans.length] : 0;
                    if (here != 0 && here == sandSide) {
                        sandRun++;
                        continue;
                    }
                    if (sandSide != 0) {
                        sandLengths.add(sandRun * BEND_STEP);
                    }
                    sandSide = here;
                    sandRun = here != 0 ? 1 : 0;
                    if (here != 0) {
                        sandBanks[(int) pts[i][2]]++;
                    }
                }
                // the walked direction at each step
                double[][] dirs = new double[n][2];
                for (int i = 0; i < n; i++) {
                    int a = Math.max(0, i - 1), b = Math.min(n - 1, i + 1);
                    double dx = pts[b][0] - pts[a][0], dz = pts[b][1] - pts[a][1], dl = Math.hypot(dx, dz);
                    dirs[i][0] = dl < 1e-9 ? 0 : dx / dl;
                    dirs[i][1] = dl < 1e-9 ? 0 : dz / dl;
                }
                for (int w = 0; w < windows.length; w++) {
                    int m = windows[w] / BEND_STEP;
                    // each step's walked bend: radius and the inside's weirdness side (+1: the positive side)
                    double[] radius = new double[n];
                    int[] inside = new int[n];
                    for (int i = 0; i < n; i++) {
                        int a = i - m, b = i + m;
                        if (a < 0 || b >= n) {
                            radius[i] = Double.MAX_VALUE;
                            continue;
                        }
                        double ddx = dirs[b][0] - dirs[a][0], ddz = dirs[b][1] - dirs[a][1], d = Math.hypot(ddx, ddz);
                        double turn = 2 * Math.asin(Math.min(1, d / 2));
                        radius[i] = turn < 1e-6 ? Double.MAX_VALUE : 2.0 * m * BEND_STEP / turn;
                        inside[i] = ddx * pts[i][3] + ddz * pts[i][4] > 0 ? 1 : -1;
                        if (radius[i] < 120) {
                            for (int h = 0; h < spans.length; h++) {
                                double k = pts[i][5 + h];
                                if (Math.abs(k) > 1.0 / 400) {
                                    pointAll[w][h]++;
                                    pointSame[w][h] += (k > 0 ? -1 : 1) == inside[i] ? 1 : 0;
                                }
                            }
                        }
                    }
                    for (int L = 0; L < limits.length; L++) {
                        int run = 0, runSide = 0;
                        for (int i = 0; i <= n; i++) {
                            boolean holds = i < n && radius[i] < limits[L];
                            if (holds && (runSide == 0 || runSide == inside[i])) {
                                if (runSide == 0) {
                                    bends[w][L][(int) pts[i][2]]++;
                                }
                                runSide = inside[i];
                                run++;
                            } else {
                                if (runSide != 0) {
                                    bendLengths.get(w).get(L).add(run * BEND_STEP);
                                }
                                runSide = holds ? inside[i] : 0;
                                run = holds ? 1 : 0;
                                if (holds) {
                                    bends[w][L][(int) pts[i][2]]++;
                                }
                            }
                        }
                    }
                }
            }
        }
        double all = java.util.Arrays.stream(length).sum();
        StringBuilder report = new StringBuilder(String.format("%d walks, %.0f blocks of river; %d ms", walks, all, (System.nanoTime() - start) / 1_000_000));
        for (int h = 0; h < spans.length; h++) {
            report.append(String.format("%n point reading, slopes %d apart:", spans[h]));
            for (int w = 0; w < windows.length; w++) {
                report.append(String.format(" the walked line over %d agrees in %d of %d;", windows[w], pointSame[w][h], pointAll[w][h]));
            }
        }
        for (int w = 0; w < windows.length; w++) {
            report.append(String.format("%n walked line, turn over %d blocks each way:", windows[w]));
            for (int L = 0; L < limits.length; L++) {
                int nb = java.util.Arrays.stream(bends[w][L]).sum();
                report.append(String.format("%n  radius under %d: a bend every %.0f blocks of river (bends %d, length median %d, 90%% %d);",
                        limits[L], nb == 0 ? 0 : all / nb, nb, middle(bendLengths.get(w).get(L), 0.5), middle(bendLengths.get(w).get(L), 0.9)));
                for (int b = 0; b < bands; b++) {
                    report.append(String.format(" %s %s", INLAND_NAMES[b], bends[w][L][b] == 0 ? "-" : String.format("%.0f", length[b] / bends[w][L][b])));
                }
            }
        }
        for (int b = 0; b < bands; b++) {
            report.append(String.format("%n  %s: %.0f blocks walked", INLAND_NAMES[b], length[b]));
        }
        int banks = java.util.Arrays.stream(sandBanks).sum();
        double sandEvery = banks == 0 ? Double.MAX_VALUE : all / banks;
        report.append(String.format("%n sand banks: one every %.0f blocks of river (%d banks, length along the river median %d, 90%% %d);",
                sandEvery, banks, middle(sandLengths, 0.5), middle(sandLengths, 0.9)));
        for (int b = 0; b < bands; b++) {
            report.append(String.format(" %s %s", INLAND_NAMES[b], sandBanks[b] == 0 ? "-" : String.format("%.0f", length[b] / sandBanks[b])));
        }
        SavannaMod.LOGGER.info("[biome maps] river bends: {}", report);
        helper.assertTrue(walks >= 20 && all > 5000, "too little savanna river walked to measure: " + report);
        helper.assertTrue(sandEvery >= SAND_EVERY[0] && sandEvery <= SAND_EVERY[1], "sand banks do not come about every 80 to 120 blocks: " + report);
        helper.succeed();
    }

    /** How often a sand bank must come along the savanna's rivers, in blocks of river (the plan's 80 to 120, with room for chance). */
    static final double[] SAND_EVERY = {70, 140};

    /**
     * Which bank of the river is sand at a point on its middle line: +1 the bank on the side of positive weirdness, -1 the
     * other, 0 neither ({@code worldgen/SandBanks}, read 12 blocks out each way along the slope {@code nx, nz}).
     */
    private static int sandSide(Climate.Sampler sampler, long seed, int x, int z, double nx, double nz) {
        for (int sign : new int[] {1, -1}) {
            int bx = (int) Math.floor(x + sign * 12 * nx), bz = (int) Math.floor(z + sign * 12 * nz);
            var chooser = com.antcolonies.savanna.worldgen.SandBanks.over(com.antcolonies.savanna.worldgen.RiverBends.weirdness(sampler), sampler.continentalness(), seed, bx & ~15, bz & ~15);
            if (chooser.at(bx, bz).strength() > 0.5) {
                return sign;
            }
        }
        return 0;
    }

    /** Walks along a river's middle line a seed and how far each walk goes each way, in blocks; the step. */
    static final int BEND_WALKS = 25, BEND_WALK = 2400, BEND_STEP = 4;
    /** How far each way along the walked line its turn is measured, in blocks. */
    static final int[] BEND_WINDOWS = {32, 64};
    /** The slope spacings the point reading is tried at. */
    static final int[] BEND_SPANS = {16, 32, 64};

    /**
     * World eggs step 1 (2026-11-20, {@code docs/plans/world-eggs.md}): crocodile nest sites
     * ({@link com.antcolonies.savanna.worldgen.NestSites}) come about every 250 to 350 blocks of savanna river (the user's
     * numbers), never two close together. On {@link #GROUND_SEEDS} the rivers' middle lines are walked as the bend survey
     * walks them (from river spots beside savanna, both ways, {@link #BEND_STEP}-block steps while in savanna or its
     * river); every site chunk within two chunks of the line (wide rivers' far banks) is met once; reported: blocks of river per site and the gaps
     * between one site and the next along a walk. Fails when a site comes on average less than every 230 or more than
     * every 400 blocks, or two sites met stand nearer than {@code NestSites.APART} (150) in a straight line. (The gaps
     * along a walk are only reported since 2026-12-13: a site is met from up to two chunks off, before it or past it, so
     * a gap there reads up to some 80 blocks short, and the few a map holds failed a limit of one in 10 by luck.)
     */
    @GameTest(template = "arena", timeoutTicks = 600, batch = "savanna_maps")
    public static void crocodileNestSitesComeEvery250To350BlocksOfRiver(GameTestHelper helper) {
        List<Integer> gaps = new ArrayList<>();
        java.util.Map<Long, java.util.Set<net.minecraft.world.level.ChunkPos>> met = new java.util.HashMap<>();
        double[] r = walkSites(helper, (source, sampler, seed, cx, cz) -> com.antcolonies.savanna.worldgen.NestSites.site(source, sampler, seed, cx, cz)
                && (met.computeIfAbsent(seed, s -> new java.util.HashSet<>()).add(new net.minecraft.world.level.ChunkPos(cx, cz)) || true), (source, sampler, x, z) -> true, gaps);
        double length = r[0], every = r[1] == 0 ? Double.MAX_VALUE : length / r[1];
        int shortGaps = (int) gaps.stream().filter(g -> g < 130).count();
        SavannaMod.LOGGER.info("[nest sites] {} blocks of river walked, {} sites: one every {} blocks; gaps along a walk (n {}): 10% {}, 25% {}, middle {}, 75% {}, 90% {}; under 130: {} ({} s)",
                (int) length, (int) r[1], String.format("%.0f", every), gaps.size(), pct(gaps, 10), pct(gaps, 25), pct(gaps, 50), pct(gaps, 75), pct(gaps, 90),
                shortGaps, String.format("%.0f", r[2]));
        helper.assertTrue(every >= 230 && every <= 400, String.format("a crocodile nest site every %.0f blocks of river (250 to 350 wanted)", every));
        for (var sites : met.values()) {
            for (var a : sites) {
                for (var b : sites) {
                    helper.assertTrue(a.equals(b) || 16 * Math.hypot(a.x - b.x, a.z - b.z) > com.antcolonies.savanna.worldgen.NestSites.APART,
                            "two crocodile nest sites nearer than " + com.antcolonies.savanna.worldgen.NestSites.APART + " blocks: chunks " + a + " and " + b);
                }
            }
        }
        helper.succeed();
    }

    /**
     * Hippo pod sites ({@link com.antcolonies.savanna.worldgen.PodSites}, 2026-11-21) come about every 250 blocks of the
     * near and mid-inland rivers (my pick: a bull's stretch), walked as the nest sites are and counted along the hippos'
     * stretches only. Fails when a site comes on average less than every 180 or more than every 380 blocks of those
     * rivers, or one gap in 10 is under 120.
     */
    @GameTest(template = "arena", timeoutTicks = 600, batch = "savanna_maps")
    public static void hippoPodSitesComeAbout250BlocksApartOnTheirRivers(GameTestHelper helper) {
        List<Integer> gaps = new ArrayList<>();
        double[] r = walkSites(helper, com.antcolonies.savanna.worldgen.PodSites::site, com.antcolonies.savanna.worldgen.PodSites::hippoRiver, gaps);
        double length = r[0], every = r[1] == 0 ? Double.MAX_VALUE : length / r[1];
        int shortGaps = (int) gaps.stream().filter(g -> g < 120).count();
        SavannaMod.LOGGER.info("[pod sites] {} blocks of hippo river walked, {} sites: one every {} blocks; gaps along a walk (n {}): 10% {}, 25% {}, middle {}, 75% {}, 90% {}; under 120: {} ({} s)",
                (int) length, (int) r[1], String.format("%.0f", every), gaps.size(), pct(gaps, 10), pct(gaps, 25), pct(gaps, 50), pct(gaps, 75), pct(gaps, 90),
                shortGaps, String.format("%.0f", r[2]));
        helper.assertTrue(every >= 180 && every <= 380, String.format("a hippo pod site every %.0f blocks of their river (about 250 wanted)", every));
        helper.assertTrue(shortGaps * 10 <= gaps.size(), shortGaps + " of " + gaps.size() + " gaps between pod sites under 120 blocks");
        helper.succeed();
    }

    /**
     * River mud sites ({@link com.antcolonies.savanna.worldgen.MudSites#river}, savanna mud step 3, 2026-11-21) come about
     * every 60 blocks of savanna river (the user, 2026-11-23, "more mud areas"; was about 120), its own sites and the
     * hippo pods' together, walked as the pod sites are. Fails when a site comes on average less than every 40 or more
     * than every 90 blocks of river.
     */
    @GameTest(template = "arena", timeoutTicks = 600, batch = "savanna_maps")
    public static void riverMudSitesComeAbout60BlocksApartAlongTheRivers(GameTestHelper helper) {
        List<Integer> gaps = new ArrayList<>();
        double[] r = walkSites(helper, com.antcolonies.savanna.worldgen.MudSites::river, (source, sampler, x, z) -> true, gaps);
        double length = r[0], every = r[1] == 0 ? Double.MAX_VALUE : length / r[1];
        SavannaMod.LOGGER.info("[mud sites] {} blocks of savanna river walked, {} river mud sites: one every {} blocks; gaps (n {}): 10% {}, 25% {}, middle {}, 75% {}, 90% {} ({} s)",
                (int) length, (int) r[1], String.format("%.0f", every), gaps.size(), pct(gaps, 10), pct(gaps, 25), pct(gaps, 50), pct(gaps, 75), pct(gaps, 90),
                String.format("%.0f", r[2]));
        helper.assertTrue(every >= 40 && every <= 90, String.format("a river mud site every %.0f blocks of river (about 60 wanted)", every));
        helper.succeed();
    }

    /**
     * Dry wallow sites ({@link com.antcolonies.savanna.worldgen.MudSites#dry}, savanna mud step 3) on open savanna land, by
     * the noise on {@link #GROUND_SEEDS}: one site for every so much open savanna, read as the side of the square each site
     * has to itself. Fails outside 110 to 220 blocks (about 150 wanted, my pick; the ground then leaves some sites empty).
     */
    @GameTest(template = "arena", timeoutTicks = 600, batch = "savanna_maps")
    public static void dryWallowSitesComeAbout150BlocksApartOnOpenSavanna(GameTestHelper helper) {
        var registries = helper.getLevel().registryAccess();
        long land = 0, sites = 0;
        int half = 1536;
        for (long seed : GROUND_SEEDS) {
            Climate.Sampler sampler = BiomeMaps.sampler(registries, seed);
            MultiNoiseBiomeSource source = BiomeMaps.bigSavannaSource(registries, seed);
            for (int cx = -half / 16; cx < half / 16; cx++) {
                for (int cz = -half / 16; cz < half / 16; cz++) {
                    if (com.antcolonies.savanna.worldgen.MudSites.grassLandAt(source, sampler, cx * 16 + 8, cz * 16 + 8)) {
                        land++;
                        if (com.antcolonies.savanna.worldgen.MudSites.dry(source, sampler, seed, cx, cz)) {
                            sites++;
                        }
                    }
                }
            }
        }
        double side = sites == 0 ? Double.MAX_VALUE : Math.sqrt(land * 256.0 / sites);
        SavannaMod.LOGGER.info("[mud sites] {} chunks of open savanna, {} dry wallow sites: one site to a square {} blocks on a side",
                land, sites, String.format("%.0f", side));
        helper.assertTrue(land > 1000, "the seeds should hold open savanna to measure, " + land + " chunks");
        helper.assertTrue(side >= 110 && side <= 220, String.format("a dry wallow site to a square %.0f blocks on a side (about 150 wanted)", side));
        helper.succeed();
    }

    /**
     * Warthog sites ({@link com.antcolonies.savanna.worldgen.WarthogFamilyFeature#site}, 2026-12-03) on savanna land in big
     * savannas, by the noise on {@link #GROUND_SEEDS}: one site for every so much savanna land, read as the side of the
     * square each site has to itself (about 110 to 150 wanted: sites keep 110 apart, and land with no mud near holds none),
     * every site with mud near (a river mud site, a pan or a dry wallow within 3 chunks) and no pan within 2; and few
     * sites (a quarter at most) with a termite mound place within the burrow's keep-off (16 blocks) of their middle.
     */
    @GameTest(template = "arena", timeoutTicks = 1200, batch = "savanna_maps")
    public static void warthogSitesComeAbout110BlocksApartNearMud(GameTestHelper helper) {
        var registries = helper.getLevel().registryAccess();
        double land = 0;
        long sites = 0, kept = 0;
        int half = 768, near = com.antcolonies.savanna.worldgen.WarthogFamilyFeature.MUD_CHUNKS,
                pans = com.antcolonies.savanna.worldgen.WarthogFamilyFeature.PAN_CHUNKS;
        long started = System.nanoTime();
        for (long seed : GROUND_SEEDS) {
            Climate.Sampler sampler = BiomeMaps.sampler(registries, seed);
            MultiNoiseBiomeSource source = BiomeMaps.bigSavannaSource(registries, seed);
            for (int cx = -half / 16; cx < half / 16; cx++) {
                for (int cz = -half / 16; cz < half / 16; cz++) {
                    int x = cx * 16 + 8, z = cz * 16 + 8;
                    if (!com.antcolonies.savanna.worldgen.WarthogFamilyFeature.land(source.getNoiseBiome(QuartPos.fromBlock(x),
                            QuartPos.fromBlock(SavannaSpawn.SAMPLE_Y), QuartPos.fromBlock(z), sampler))
                            || !com.antcolonies.savanna.worldgen.BigSavanna.livesAt(source, sampler, x, z)) {
                        continue;
                    }
                    land += com.antcolonies.savanna.animal.LandShares.share(com.antcolonies.savanna.registry.SavannaEntities.WARTHOG.get(),
                            com.antcolonies.savanna.worldgen.SavannaLands.at(source, sampler, x, z)); // (a land with half of them counts for half)
                    if (!com.antcolonies.savanna.worldgen.WarthogFamilyFeature.site(source, sampler, seed, cx, cz)) {
                        continue;
                    }
                    sites++;
                    boolean mud = false;
                    for (int dx = -near; dx <= near; dx++) {
                        for (int dz = -near; dz <= near; dz++) {
                            boolean pan = com.antcolonies.savanna.worldgen.PanSites.wet(source, sampler, seed, cx + dx, cz + dz);
                            helper.assertTrue(!pan || Math.max(Math.abs(dx), Math.abs(dz)) > pans, "a warthog site beside a pan at chunk " + cx + " " + cz);
                            mud |= pan || com.antcolonies.savanna.worldgen.MudSites.river(source, sampler, seed, cx + dx, cz + dz)
                                    || com.antcolonies.savanna.worldgen.MudSites.dry(source, sampler, seed, cx + dx, cz + dz);
                        }
                    }
                    helper.assertTrue(mud, "a warthog site with no mud near at chunk " + cx + " " + cz);
                    // the burrow's keep-off from mounds (step 2, part A): a site loses its burrow when every spot of
                    // its chunk lies within the keep-off of a mound place (the chunk's middle within keep-off less 8)
                    int keep = com.antcolonies.savanna.worldgen.WarthogFamilyFeature.FROM_MOUNDS;
                    kept += MoundPlaces.near(seed, x, z, keep, MoundPlaces.Numbers.DEFAULT).isEmpty() ? 0 : 1;
                }
            }
        }
        double side = sites == 0 ? Double.MAX_VALUE : Math.sqrt(land * 256.0 / sites);
        SavannaMod.LOGGER.info("[warthog sites] {} chunks of savanna land, {} warthog sites: one site to a square {} blocks on a side ({} s)",
                Math.round(land), sites, String.format("%.0f", side), String.format("%.1f", (System.nanoTime() - started) / 1e9));
        helper.assertTrue(land > 500, "the seeds should hold savanna land to measure, " + Math.round(land) + " chunks");
        helper.assertTrue(side >= 100 && side <= 190, String.format("a warthog site to a square %.0f blocks on a side (110 to 150 wanted)", side));
        SavannaMod.LOGGER.info("[warthog sites] {} of {} sites ({}) have a mound place within {} of their middle (part of their chunk kept off)",
                kept, sites, String.format("%.0f%%", 100.0 * kept / Math.max(1, sites)), com.antcolonies.savanna.worldgen.WarthogFamilyFeature.FROM_MOUNDS);
        helper.assertTrue(kept <= sites / 4, "the mounds' keep-off should cost few burrows, " + kept + " of " + sites + " sites near one");
        helper.succeed();
    }

    /**
     * Impala sites ({@link com.antcolonies.savanna.worldgen.ImpalaHerds#site}, 2026-12-06, the impala's step 2 part A) on
     * savanna land in big savannas, by the noise on {@link #GROUND_SEEDS}: one site for every so much savanna land, read as
     * the side of the square each site has to itself (about 160 to 230 wanted: sites keep 160 apart), every site with water
     * near (a river chunk, an oxbow or a pan within 4 chunks), no pan within 2, no warthog site's chunk beside, never a
     * spider's or a dry wallow's chunk; and the impala and warthog homes together, against the land plan's budget. The
     * deadwood flats, where most pans are dry and so herds far fewer, are counted apart and only logged.
     */
    @GameTest(template = "arena", timeoutTicks = 1200, batch = "savanna_maps")
    public static void impalaSitesComeAbout160BlocksApartNearWater(GameTestHelper helper) {
        var registries = helper.getLevel().registryAccess();
        double land = 0;
        long sites = 0, warthogs = 0, flats = 0, flatsSites = 0;
        int half = 768, near = com.antcolonies.savanna.worldgen.ImpalaHerds.WATER_CHUNKS,
                pans = com.antcolonies.savanna.worldgen.ImpalaHerds.PAN_CHUNKS, hogs = com.antcolonies.savanna.worldgen.ImpalaHerds.WARTHOG_CHUNKS;
        long started = System.nanoTime();
        for (long seed : GROUND_SEEDS) {
            Climate.Sampler sampler = BiomeMaps.sampler(registries, seed);
            MultiNoiseBiomeSource source = BiomeMaps.bigSavannaSource(registries, seed);
            for (int cx = -half / 16; cx < half / 16; cx++) {
                for (int cz = -half / 16; cz < half / 16; cz++) {
                    int x = cx * 16 + 8, z = cz * 16 + 8;
                    if (!com.antcolonies.savanna.worldgen.ImpalaHerds.land(source.getNoiseBiome(QuartPos.fromBlock(x),
                            QuartPos.fromBlock(SavannaSpawn.SAMPLE_Y), QuartPos.fromBlock(z), sampler))
                            || !com.antcolonies.savanna.worldgen.BigSavanna.livesAt(source, sampler, x, z)) {
                        continue;
                    }
                    var its = com.antcolonies.savanna.worldgen.SavannaLands.at(source, sampler, x, z);
                    boolean flat = its == com.antcolonies.savanna.worldgen.SavannaLands.Land.DEADWOOD_FLATS;
                    if (flat) {
                        flats++;
                    } else {
                        land += com.antcolonies.savanna.animal.LandShares.share(com.antcolonies.savanna.registry.SavannaEntities.IMPALA.get(), its); // (a land with half of them counts for half)
                    }
                    warthogs += com.antcolonies.savanna.worldgen.WarthogFamilyFeature.site(source, sampler, seed, cx, cz) ? 1 : 0;
                    if (!com.antcolonies.savanna.worldgen.ImpalaHerds.site(source, sampler, seed, cx, cz)) {
                        continue;
                    }
                    sites += flat ? 0 : 1;
                    flatsSites += flat ? 1 : 0;
                    helper.assertFalse(com.antcolonies.savanna.worldgen.SpiderBurrowFeature.site(source, sampler, seed, cx, cz)
                            || com.antcolonies.savanna.worldgen.MudSites.dry(source, sampler, seed, cx, cz),
                            "an impala site on a spider's or a dry wallow's chunk at " + cx + " " + cz);
                    boolean water = false;
                    for (int dx = -near; dx <= near; dx++) {
                        for (int dz = -near; dz <= near; dz++) {
                            int ring = Math.max(Math.abs(dx), Math.abs(dz));
                            boolean pan = com.antcolonies.savanna.worldgen.PanSites.wet(source, sampler, seed, cx + dx, cz + dz);
                            helper.assertTrue(!pan || ring > pans, "an impala site beside a pan at chunk " + cx + " " + cz);
                            helper.assertTrue(ring > hogs || !com.antcolonies.savanna.worldgen.WarthogFamilyFeature.site(source, sampler, seed, cx + dx, cz + dz),
                                    "an impala site beside a warthog site at chunk " + cx + " " + cz);
                            water |= pan || com.antcolonies.savanna.worldgen.OxbowSites.site(source, sampler, seed, cx + dx, cz + dz)
                                    || com.antcolonies.savanna.worldgen.MudSites.riverAt(source, sampler, (cx + dx) * 16 + 8, (cz + dz) * 16 + 8);
                        }
                    }
                    helper.assertTrue(water, "an impala site with no water near at chunk " + cx + " " + cz);
                }
            }
        }
        SavannaMod.LOGGER.info("[impala sites] on the deadwood flats: {} chunks, {} sites", flats, flatsSites);
        double side = sites == 0 ? Double.MAX_VALUE : Math.sqrt(land * 256.0 / sites);
        double both = sites + warthogs == 0 ? Double.MAX_VALUE : Math.sqrt(land * 256.0 / (sites + warthogs));
        SavannaMod.LOGGER.info("[impala sites] {} chunks of savanna land, {} impala sites: one site to a square {} blocks on a side; with {} warthog sites one home to a square {} ({} s)",
                Math.round(land), sites, String.format("%.0f", side), warthogs, String.format("%.0f", both),
                String.format("%.1f", (System.nanoTime() - started) / 1e9));
        helper.assertTrue(land > 500, "the seeds should hold savanna land to measure, " + Math.round(land) + " chunks");
        helper.assertTrue(side >= 150 && side <= 260, String.format("an impala site to a square %.0f blocks on a side (160 to 230 wanted)", side));
        helper.succeed();
    }

    /**
     * Spider burrow sites ({@link com.antcolonies.savanna.worldgen.SpiderBurrowFeature#site}, 2026-12-05,
     * {@code docs/plans/spiders-in-the-world.md} step 2) on open savanna in big savannas, by the noise on
     * {@link #GROUND_SEEDS}: one site for every so much open savanna, read as the side of the square each has to itself
     * (about 64 to 90 wanted: sites keep 64 apart), none on the floodplain or a warthog site's chunk; and the share of sites
     * with a termite mound place within the keep-off (16 blocks) of their middle logged (a burrow tries other spots).
     */
    @GameTest(template = "arena", timeoutTicks = 1200, batch = "savanna_maps")
    public static void spiderBurrowSitesComeAbout64BlocksApart(GameTestHelper helper) {
        var registries = helper.getLevel().registryAccess();
        double land = 0;
        long sites = 0, near = 0;
        int half = 768;
        long started = System.nanoTime();
        for (long seed : GROUND_SEEDS) {
            Climate.Sampler sampler = BiomeMaps.sampler(registries, seed);
            MultiNoiseBiomeSource source = BiomeMaps.bigSavannaSource(registries, seed);
            for (int cx = -half / 16; cx < half / 16; cx++) {
                for (int cz = -half / 16; cz < half / 16; cz++) {
                    int x = cx * 16 + 8, z = cz * 16 + 8;
                    if (!com.antcolonies.savanna.worldgen.SpiderBurrowFeature.land(com.antcolonies.savanna.worldgen.SiteBiomes.at(source, sampler, x, z))
                            || !com.antcolonies.savanna.worldgen.BigSavanna.livesAt(source, sampler, x, z)) {
                        helper.assertFalse(com.antcolonies.savanna.worldgen.SpiderBurrowFeature.site(source, sampler, seed, cx, cz),
                                "a spider site off open savanna at chunk " + cx + " " + cz);
                        continue;
                    }
                    land += com.antcolonies.savanna.animal.LandShares.share(com.antcolonies.savanna.registry.SavannaEntities.KING_BABOON_SPIDER.get(),
                            com.antcolonies.savanna.worldgen.SavannaLands.at(source, sampler, x, z)); // (a land with half of them counts for half)
                    if (!com.antcolonies.savanna.worldgen.SpiderBurrowFeature.site(source, sampler, seed, cx, cz)) {
                        continue;
                    }
                    sites++;
                    helper.assertFalse(com.antcolonies.savanna.worldgen.WarthogFamilyFeature.site(source, sampler, seed, cx, cz),
                            "a spider site on a warthog site's chunk at " + cx + " " + cz);
                    near += MoundPlaces.near(seed, x, z, com.antcolonies.savanna.worldgen.SpiderBurrowFeature.FROM_MOUNDS,
                            MoundPlaces.Numbers.DEFAULT).isEmpty() ? 0 : 1;
                }
            }
        }
        double side = sites == 0 ? Double.MAX_VALUE : Math.sqrt(land * 256.0 / sites);
        SavannaMod.LOGGER.info("[spider sites] {} chunks of open savanna, {} spider burrow sites: one site to a square {} blocks on a side; {} ({}) with a mound place within {} of their middle ({} s)",
                Math.round(land), sites, String.format("%.0f", side), near, String.format("%.0f%%", 100.0 * near / Math.max(1, sites)),
                com.antcolonies.savanna.worldgen.SpiderBurrowFeature.FROM_MOUNDS, String.format("%.1f", (System.nanoTime() - started) / 1e9));
        helper.assertTrue(land > 1000, "the seeds should hold open savanna to measure, " + Math.round(land) + " chunks");
        helper.assertTrue(side >= 56 && side <= 110, String.format("a spider site to a square %.0f blocks on a side (64 to 90 wanted)", side));
        helper.succeed();
    }

    /** A kind of river site's test of a chunk, and the stretches of river its sites are counted along. */
    private interface SiteTest {
        boolean site(MultiNoiseBiomeSource source, Climate.Sampler sampler, long seed, int cx, int cz);
    }

    private interface Stretch {
        boolean counts(MultiNoiseBiomeSource source, Climate.Sampler sampler, int x, int z);
    }

    /**
     * Walks the rivers' middle lines on {@link #GROUND_SEEDS} (as the bend survey walks them) and meets every site chunk
     * within two chunks of the line once; returns the blocks of river walked where {@code stretch} counts and the sites
     * met, and fills {@code gaps} with the blocks along a walk from one site to the next (sorted).
     */
    private static double[] walkSites(GameTestHelper helper, SiteTest test, Stretch stretch, List<Integer> gaps) {
        var registries = helper.getLevel().registryAccess();
        double length = 0;
        int sites = 0;
        long start = System.nanoTime();
        for (long seed : GROUND_SEEDS) {
            Climate.Sampler sampler = BiomeMaps.sampler(registries, seed);
            MultiNoiseBiomeSource source = BiomeMaps.bigSavannaSource(registries, seed);
            // (Minecraft's own weirdness, whose zero is the river's middle line; the world's is moved off it where rivers end)
            var weird = com.antcolonies.savanna.worldgen.RiverBends.weirdness(sampler);
            byte[] map = BiomeMaps.map(source, sampler);
            int side = BiomeMaps.SIDE;
            List<Integer> starts = new ArrayList<>();
            for (int c = 0; c < map.length; c++) {
                int i = c / side, j = c % side;
                if (map[c] == BiomeMaps.RIVER && i > 0 && j > 0 && i < side - 1 && j < side - 1 && BiomeMaps.riverBeside(map, c, BiomeMaps.SAVANNA)) {
                    starts.add(c);
                }
            }
            // Each river spot has a rank of its own, so a map with one river cell more or less walks the same rivers. (A
            // shuffled list walked wholly others: a cell on two climates' border goes either way when any land is added.)
            starts.sort(java.util.Comparator.comparingLong(c -> new java.util.SplittableRandom(seed + c * 0x9E3779B97F4A7C15L).nextLong()));
            java.util.Set<Long> walked = new java.util.HashSet<>(), met = new java.util.HashSet<>();
            int seedWalks = 0;
            for (int c : starts) {
                if (seedWalks >= BEND_WALKS) {
                    break;
                }
                double[] p = {-BiomeMaps.HALF + (c / side) * BiomeMaps.STEP, -BiomeMaps.HALF + (c % side) * BiomeMaps.STEP};
                if (!toMiddle(weird, p) || walked.contains(cellKey(p))) {
                    continue;
                }
                seedWalks++;
                java.util.Set<Long> mine = new java.util.HashSet<>();
                for (int dir : new int[] {1, -1}) {
                    double[] q = p.clone();
                    double along = 0, lastSite = -1;
                    for (int s = 0; s < BEND_WALK / BEND_STEP; s++) {
                        int ci = (int) Math.floor((q[0] + BiomeMaps.HALF) / BiomeMaps.STEP + 0.5), cj = (int) Math.floor((q[1] + BiomeMaps.HALF) / BiomeMaps.STEP + 0.5);
                        if (ci < 0 || cj < 0 || ci >= side || cj >= side) {
                            break;
                        }
                        int cc = ci * side + cj;
                        if (map[cc] != BiomeMaps.SAVANNA && !(map[cc] == BiomeMaps.RIVER && BiomeMaps.riverBeside(map, cc, BiomeMaps.SAVANNA))) {
                            break;
                        }
                        if (!riverAt(source, sampler, q)) {
                            break;      // the river has ended here (the drylands)
                        }
                        long key = cellKey(q);
                        if (walked.contains(key) && !mine.contains(key)) {
                            break;      // another walk's river
                        }
                        mine.add(key);
                        if ((s > 0 || dir == 1) && stretch.counts(source, sampler, (int) Math.floor(q[0]), (int) Math.floor(q[1]))) {
                            length += BEND_STEP;
                        }
                        int cx = Math.floorDiv((int) Math.floor(q[0]), 16), cz = Math.floorDiv((int) Math.floor(q[1]), 16);
                        for (int dx = -2; dx <= 2; dx++) {
                            for (int dz = -2; dz <= 2; dz++) {
                                long site = ((long) (cx + dx) << 32) ^ ((cz + dz) & 0xffffffffL);
                                if (!met.contains(site) && test.site(source, sampler, seed, cx + dx, cz + dz)) {
                                    met.add(site);
                                    sites++;
                                    if (lastSite >= 0) {
                                        gaps.add((int) (along - lastSite));
                                    }
                                    lastSite = along;
                                }
                            }
                        }
                        along += BEND_STEP;
                        var r = com.antcolonies.savanna.worldgen.RiverBends.read(weird, (int) Math.floor(q[0]), (int) Math.floor(q[1]));
                        double tx = -r.gz() * dir, tz = r.gx() * dir, tl = Math.hypot(tx, tz);
                        if (tl < 1e-12) {
                            break;
                        }
                        q[0] += BEND_STEP * tx / tl;
                        q[1] += BEND_STEP * tz / tl;
                        if (!toMiddle(weird, q)) {
                            break;
                        }
                    }
                }
                walked.addAll(mine);
            }
        }
        java.util.Collections.sort(gaps);
        return new double[] {length, sites, (System.nanoTime() - start) / 1e9};
    }

    private static int pct(List<Integer> sorted, int p) {
        return sorted.isEmpty() ? -1 : sorted.get(Math.min(sorted.size() - 1, sorted.size() * p / 100));
    }

    /** Moves the point onto the weirdness' zero line (a few Newton steps); false if it found none near. */
    private static boolean toMiddle(net.minecraft.world.level.levelgen.DensityFunction weird, double[] p) {
        for (int k = 0; k < 6; k++) {
            var r = com.antcolonies.savanna.worldgen.RiverBends.read(weird, (int) Math.floor(p[0]), (int) Math.floor(p[1]));
            double g2 = r.gx() * r.gx() + r.gz() * r.gz();
            if (g2 < 1e-18) {
                return false;
            }
            double sx = r.w() * r.gx() / g2, sz = r.w() * r.gz() / g2;
            if (Math.hypot(sx, sz) > 64) {
                return false;
            }
            p[0] -= sx;
            p[1] -= sz;
            if (Math.hypot(sx, sz) < 1) {
                return true;
            }
        }
        return Math.abs(com.antcolonies.savanna.worldgen.RiverBends.read(weird, (int) Math.floor(p[0]), (int) Math.floor(p[1])).offset()) < 3;
    }

    /**
     * Whether a river still runs at a spot on its old middle line: the biome there is a river's. In the drylands
     * (2026-12-12) a river narrows and ends inside the savanna, and its old line goes on through dry land.
     */
    private static boolean riverAt(MultiNoiseBiomeSource source, Climate.Sampler sampler, double[] p) {
        return BiomeMaps.kind(source.getNoiseBiome(QuartPos.fromBlock((int) Math.floor(p[0])), QuartPos.fromBlock(SavannaSpawn.SAMPLE_Y),
                QuartPos.fromBlock((int) Math.floor(p[1])), sampler)) == BiomeMaps.RIVER;
    }

    private static long cellKey(double[] p) {
        return ((long) Math.floor(p[0] / 16) << 32) ^ ((long) Math.floor(p[1] / 16) & 0xffffffffL);
    }

    /** How many blocks of water from a spot along a direction (at most 80). */
    private static int waterRun(BiomeMaps.Ground ground, int x, int z, double dx, double dz) {
        for (int k = 1; k <= 80; k++) {
            if (ground.height((int) Math.floor(x + 0.5 + dx * k), (int) Math.floor(z + 0.5 + dz * k)) > SEA_TOP) {
                return k - 1;
            }
        }
        return 80;
    }

    /** How far each way along a line the river's water is followed, in blocks. */
    static final int WIDTH_LOOK = 120;
    /** River spots measured a seed (more than {@link #RIVER_BANKS}, so each inland band gets enough). */
    static final int RIVER_WIDTH_SPOTS = 300;

    /**
     * How far inland a spot is (big savannas, big rivers, step 1, 2026-11-16, {@code docs/plans/big-savannas-big-rivers.md}):
     * Minecraft's own continentalness bands ({@code OverworldBiomeBuilder}): the ocean and the coast together (rivers
     * reach the sea there), near inland, mid inland, far inland.
     */
    static final String[] INLAND_NAMES = {"coast", "near inland", "mid inland", "far inland"};
    static final float[] INLAND_FROM = {-0.11F, 0.03F, 0.3F};

    static int inlandBand(Climate.Sampler sampler, int x, int qy, int z) {
        float c = Climate.unquantizeCoord(sampler.sample(QuartPos.fromBlock(x), qy, QuartPos.fromBlock(z)).continentalness());
        int band = 0;
        while (band < INLAND_FROM.length && c >= INLAND_FROM[band]) {
            band++;
        }
        return band;
    }

    /** How far out from the water the floodplain is followed, in blocks. */
    static final int FLOOD_LOOK = 400;
    /**
     * Measured 2026-11-13 on {@link #GROUND_SEEDS}: width median 20 (10 in 100 banks 0, 90 in 100 at most 76), none on
     * 19 percent of banks, the floodplain 22.4 percent of the savanna; the floodplain trees' spacing was picked for it, so
     * these limits flag a change in the land that would leave them no room (or the dry trees too little). The drylands
     * (2026-12-12): rivers end in dry land, so a river keeps its floodplain (width median 32, none on 13 percent of
     * banks) but the floodplain is 8.0 percent of a savanna, most of which now has no river; the share's low end with it.
     */
    static final int FLOOD_WIDTH_LEAST = 12;
    static final double FLOOD_NONE_MOST = 0.35;
    static final double[] FLOOD_SHARE = {0.05, 0.35};

    private static boolean floodplain(MultiNoiseBiomeSource source, Climate.Sampler sampler, int x, int z) {
        return source.getNoiseBiome(QuartPos.fromBlock(x), QuartPos.fromBlock(SavannaSpawn.SAMPLE_Y), QuartPos.fromBlock(z), sampler)
                .is(SavannaRegion.SAVANNA_FLOODPLAIN);
    }

    /** Chunks of each kind (floodplain, woodland, drylands) the dry trees test plans its trees in, per seed. */
    static final int DRY_TREE_CHUNKS = 120;

    /**
     * Floodplain trees step 2 (the user, 2026-11-13: "dry savanna trees no longer can grow on the greener dirt"): new land's
     * two giant tree structures, planned as world generation plans them (no chunks made) in chunks on the floodplain and in
     * the woodland on the survey seeds, never put a dry tree's foot on floodplain ground, and still put trees in the
     * woodland. Nor on the drylands (the user, 2026-12-13): the flats have none, the gold grass plains only their lone trees
     * ({@link #loneTreesStandFarApartOnTheGoldPlains}).
     */
    @GameTest(template = "arena", timeoutTicks = 400, batch = "savanna_maps")
    public static void noDryTreeStandsOnTheFloodplain(GameTestHelper helper) {
        var level = helper.getLevel();
        var registries = level.registryAccess();
        var structures = registries.registryOrThrow(Registries.STRUCTURE);
        List<net.minecraft.world.level.levelgen.structure.Structure> trees = new ArrayList<>();
        for (String name : new String[] {"big_savanna_tree", "young_savanna_tree"}) {
            var structure = structures.get(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(SavannaMod.MODID, name));
            if (structure == null) {
                throw new GameTestAssertException("no structure " + name);
            }
            trees.add(structure);
        }
        int floodChunks = 0, dryChunks = 0, plainChunks = 0, floodTrees = 0, dryTrees = 0, plainTrees = 0, onFlood = 0, onPlain = 0;
        String first = "";
        long start = System.nanoTime();
        for (long seed : GROUND_SEEDS) {
            Climate.Sampler sampler = BiomeMaps.sampler(registries, seed);
            MultiNoiseBiomeSource source = BiomeMaps.bigSavannaSource(registries, seed);
            BiomeMaps.Ground ground = BiomeMaps.ground(registries, source, seed, level);
            byte[] map = BiomeMaps.map(source, sampler);
            List<net.minecraft.world.level.ChunkPos> flood = new ArrayList<>(), dry = new ArrayList<>(), plain = new ArrayList<>();
            for (int c = 0; c < map.length; c++) {
                if (map[c] != BiomeMaps.SAVANNA) {
                    continue;
                }
                int x = -BiomeMaps.HALF + (c / BiomeMaps.SIDE) * BiomeMaps.STEP, z = -BiomeMaps.HALF + (c % BiomeMaps.SIDE) * BiomeMaps.STEP;
                (floodplain(source, sampler, x, z) ? flood : drylands(source, sampler, x, z) ? plain : dry).add(new net.minecraft.world.level.ChunkPos(x >> 4, z >> 4));
            }
            for (int kind = 0; kind < 3; kind++) {
                List<net.minecraft.world.level.ChunkPos> chunks = kind == 0 ? flood : kind == 1 ? dry : plain;
                int every = Math.max(1, chunks.size() / DRY_TREE_CHUNKS); // spread over the whole map
                for (int i = 0; i < chunks.size(); i += every) {
                    if (kind == 0) {
                        floodChunks++;
                    } else if (kind == 1) {
                        dryChunks++;
                    } else {
                        plainChunks++;
                    }
                    for (var structure : trees) {
                        var context = new net.minecraft.world.level.levelgen.structure.Structure.GenerationContext(registries, ground.generator(),
                                source, ground.random(), level.getStructureManager(), seed, chunks.get(i), level, structure.biomes()::contains);
                        var stub = structure.findValidGenerationPoint(context);
                        if (stub.isEmpty()) {
                            continue;
                        }
                        BlockPos foot = stub.get().position();
                        if (kind == 0) {
                            floodTrees++;
                        } else if (kind == 1) {
                            dryTrees++;
                        } else {
                            plainTrees++;
                        }
                        var land = source.getNoiseBiome(QuartPos.fromBlock(foot.getX()), QuartPos.fromBlock(foot.getY()), QuartPos.fromBlock(foot.getZ()), ground.random().sampler());
                        if (land.is(SavannaRegion.SAVANNA_FLOODPLAIN) && onFlood++ == 0 || land.is(com.antcolonies.savanna.worldgen.Drylands.DRYLANDS) && onPlain++ == 0) {
                            first = "seed " + seed + " at " + foot.toShortString();
                        }
                    }
                }
            }
        }
        String report = String.format("%d floodplain chunks planned %d dry trees (moved off it), %d drylands chunks %d (moved off them), %d woodland chunks %d trees; %d feet"
                + " on the floodplain, %d on the drylands%s; %d ms", floodChunks, floodTrees, plainChunks, plainTrees, dryChunks, dryTrees, onFlood, onPlain, first.isEmpty() ? "" : ", the first " + first,
                (System.nanoTime() - start) / 1_000_000);
        SavannaMod.LOGGER.info("[biome maps] dry trees and the floodplain: {}", report);
        helper.assertTrue(onFlood == 0, "dry trees stand on the floodplain: " + report);
        helper.assertTrue(onPlain == 0 && plainChunks > 0, "the woodland's trees stand on the drylands: " + report);
        helper.assertTrue(dryTrees >= dryChunks / 4, "too few trees in the woodland: " + report);
        helper.succeed();
    }

    private static boolean drylands(MultiNoiseBiomeSource source, Climate.Sampler sampler, int x, int z) {
        return source.getNoiseBiome(QuartPos.fromBlock(x), QuartPos.fromBlock(SavannaSpawn.SAMPLE_Y), QuartPos.fromBlock(z), sampler)
                .is(com.antcolonies.savanna.worldgen.Drylands.DRYLANDS);
    }

    /** Grid places of the lone trees planned per seed. */
    static final int LONE_TREE_PLACES = 150;

    /**
     * The gold grass plains' lone trees (the user, 2026-12-13: "make them rare in the golden grass plains so 1 really sticks
     * out in a big field"), planned as world generation plans them at the structure set's own places on the survey seeds:
     * every foot on the plains (none on the flats, in the woodland or on the floodplain), each grown or ancient and
     * standing, no two within 80 blocks, the next one a long way off, the camel thorn the commonest and no kind missing.
     */
    @GameTest(template = "arena", timeoutTicks = 400, batch = "savanna_maps")
    public static void loneTreesStandFarApartOnTheGoldPlains(GameTestHelper helper) {
        var level = helper.getLevel();
        var registries = level.registryAccess();
        var set = registries.registryOrThrow(Registries.STRUCTURE_SET).get(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(SavannaMod.MODID, "lone_savanna_trees"));
        helper.assertTrue(set != null, "no structure set for the lone trees");
        var structure = set.structures().get(0).structure().value();
        var grid = (net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement) set.placement();
        int s = grid.spacing(), places = 0, trees = 0, elsewhere = 0, small = 0, dead = 0, ancient = 0;
        java.util.Map<String, Integer> kinds = new java.util.TreeMap<>();
        double closest = 1e9, toNext = 0;
        String worst = "";
        for (long seed : GROUND_SEEDS) {
            Climate.Sampler sampler = BiomeMaps.sampler(registries, seed);
            MultiNoiseBiomeSource source = BiomeMaps.bigSavannaSource(registries, seed);
            BiomeMaps.Ground ground = BiomeMaps.ground(registries, source, seed, level);
            List<BlockPos> feet = new ArrayList<>();
            int here = 0, wide = BiomeMaps.HALF / (16 * s);
            for (int gx = -wide; gx <= wide && here < LONE_TREE_PLACES; gx++) {
                for (int gz = -wide; gz <= wide && here < LONE_TREE_PLACES; gz++) {
                    var chunk = grid.getPotentialStructureChunk(seed, gx * s, gz * s);
                    if (!source.getNoiseBiome(QuartPos.fromSection(chunk.x) + 2, QuartPos.fromBlock(SavannaSpawn.SAMPLE_Y), QuartPos.fromSection(chunk.z) + 2, sampler)
                            .is(com.antcolonies.savanna.worldgen.Drylands.DRY_SAVANNA)) {
                        continue;
                    }
                    here++;
                    var stub = structure.findValidGenerationPoint(new net.minecraft.world.level.levelgen.structure.Structure.GenerationContext(registries,
                            ground.generator(), source, ground.random(), level.getStructureManager(), seed, chunk, level, structure.biomes()::contains));
                    if (stub.isEmpty()) {
                        continue;
                    }
                    var pick = ((com.antcolonies.savanna.worldgen.GiantTreePiece) stub.get().getPiecesBuilder().build().pieces().get(0)).pick();
                    BlockPos foot = stub.get().position();
                    trees++;
                    kinds.merge(pick.kind(), 1, Integer::sum);
                    elsewhere += source.getNoiseBiome(QuartPos.fromBlock(foot.getX()), QuartPos.fromBlock(foot.getY()), QuartPos.fromBlock(foot.getZ()), sampler)
                            .is(com.antcolonies.savanna.worldgen.Drylands.DRY_SAVANNA) ? 0 : 1;
                    boolean living = pick.stage() == com.antcolonies.savanna.tree.TreeStage.LIVING;
                    dead += living ? 0 : 1;
                    ancient += living && pick.age() > 1 ? 1 : 0;
                    small += pick.age() < 0.8 || pick.stage() == com.antcolonies.savanna.tree.TreeStage.FALLEN ? 1 : 0;
                    for (BlockPos other : feet) {
                        double apart = Math.hypot(foot.getX() - other.getX(), foot.getZ() - other.getZ());
                        if (apart < closest) {
                            closest = apart;
                            worst = "seed " + seed + " at " + foot.toShortString() + " and " + other.toShortString();
                        }
                    }
                    feet.add(foot);
                }
            }
            for (BlockPos foot : feet) {
                toNext += feet.stream().filter(o -> o != foot).mapToDouble(o -> Math.hypot(foot.getX() - o.getX(), foot.getZ() - o.getZ())).min().orElse(0);
            }
            places += here;
        }
        double km2 = places * Math.pow(16 * s, 2) / 1e6;
        String report = String.format("%d places on the plains (%.1f km2): %d trees, %.1f a km2 (one to %.0f by %.0f blocks), %s; %d ancient, %d dead; the next one %.0f blocks off "
                + "on average, the nearest two %.0f (%s)", places, km2, trees, trees / km2, Math.sqrt(1e6 * km2 / Math.max(1, trees)), Math.sqrt(1e6 * km2 / Math.max(1, trees)), kinds,
                ancient, dead, toNext / Math.max(1, trees), closest, worst);
        SavannaMod.LOGGER.info("[biome maps] lone trees: {}", report);
        helper.assertTrue(elsewhere == 0, elsewhere + " lone trees stand off the plains: " + report);
        helper.assertTrue(small == 0, small + " lone trees are young or lie down: " + report);
        helper.assertTrue(trees * 2 >= places, "too few lone trees: " + report);
        helper.assertTrue(closest >= 80 && toNext / trees >= 150, "the lone trees stand too near each other: " + report);
        helper.assertTrue(kinds.size() == 3 && kinds.values().stream().max(Integer::compare).get().equals(kinds.get("camel_thorn_v2")), "the kinds' shares are off: " + report);
        helper.succeed();
    }

    /** Grid places of the shepherd's trees planned per seed. */
    static final int SHEPHERD_PLACES = 200;

    /**
     * The gold grass plains' shepherd's trees ({@code docs/plans/dry-savanna.md}, "The shepherd's tree"), planned as world
     * generation plans them at the structure set's own places on the survey seeds, those too near a lone giant's place left
     * out as the set leaves them out: every foot on the plains, all its trunk's ground level and dry, about one in eight a dead
     * snag, every form among them, none close to another or to a lone giant; about how many a square kilometre. Near some of the
     * green ones a little one, on the plains and the level too, that will grow into a green tree.
     */
    @GameTest(template = "arena", timeoutTicks = 400, batch = "savanna_maps")
    public static void shepherdsTreesStandOverTheGoldPlains(GameTestHelper helper) {
        var level = helper.getLevel();
        var registries = level.registryAccess();
        var sets = registries.registryOrThrow(Registries.STRUCTURE_SET);
        var set = sets.get(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(SavannaMod.MODID, "shepherds_trees"));
        var lone = sets.get(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(SavannaMod.MODID, "lone_savanna_trees"));
        helper.assertTrue(set != null && lone != null, "no structure set for the shepherd's trees");
        var structure = set.structures().get(0).structure().value();
        var giants = lone.structures().get(0).structure().value();
        var grid = (net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement) set.placement();
        var giantGrid = (net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement) lone.placement();
        int s = grid.spacing(), off = 3, places = 0, kept = 0, trees = 0, elsewhere = 0, uneven = 0, wrong = 0, wind = 0, old = 0, dead = 0, littles = 0, seedlings = 0, young = 0;
        double closest = 1e9, toNext = 0, toGiant = 1e9;
        long start = System.nanoTime();
        for (long seed : GROUND_SEEDS) {
            Climate.Sampler sampler = BiomeMaps.sampler(registries, seed);
            MultiNoiseBiomeSource source = BiomeMaps.bigSavannaSource(registries, seed);
            BiomeMaps.Ground ground = BiomeMaps.ground(registries, source, seed, level);
            java.util.function.BiFunction<net.minecraft.world.level.levelgen.structure.Structure, net.minecraft.world.level.ChunkPos, BlockPos> foot = (what, chunk) ->
                    what.findValidGenerationPoint(new net.minecraft.world.level.levelgen.structure.Structure.GenerationContext(registries, ground.generator(), source,
                            ground.random(), level.getStructureManager(), seed, chunk, level, what.biomes()::contains)).map(stub -> stub.position()).orElse(null);
            List<BlockPos> feet = new ArrayList<>();
            int here = 0, wide = BiomeMaps.HALF / (16 * s);
            for (int gx = -wide; gx <= wide && here < SHEPHERD_PLACES; gx++) {
                for (int gz = -wide; gz <= wide && here < SHEPHERD_PLACES; gz++) {
                    var chunk = grid.getPotentialStructureChunk(seed, gx * s, gz * s);
                    if (!source.getNoiseBiome(QuartPos.fromSection(chunk.x) + 2, QuartPos.fromBlock(SavannaSpawn.SAMPLE_Y), QuartPos.fromSection(chunk.z) + 2, sampler)
                            .is(com.antcolonies.savanna.worldgen.Drylands.DRY_SAVANNA)) {
                        continue;
                    }
                    here++;
                    net.minecraft.world.level.ChunkPos giant = null;
                    boolean shut = false;
                    for (int dx = -1; dx <= 1; dx++) {
                        for (int dz = -1; dz <= 1; dz++) {
                            var other = giantGrid.getPotentialStructureChunk(seed, chunk.x + dx * giantGrid.spacing(), chunk.z + dz * giantGrid.spacing());
                            shut |= other.getChessboardDistance(chunk) <= off;
                            giant = giant == null || other.distanceSquared(chunk) < giant.distanceSquared(chunk) ? other : giant;
                        }
                    }
                    if (shut) {
                        continue;
                    }
                    kept++;
                    var stub = structure.findValidGenerationPoint(new net.minecraft.world.level.levelgen.structure.Structure.GenerationContext(registries,
                            ground.generator(), source, ground.random(), level.getStructureManager(), seed, chunk, level, structure.biomes()::contains));
                    if (stub.isEmpty()) {
                        continue;
                    }
                    var pieces = stub.get().getPiecesBuilder().build().pieces();
                    var pick = ((com.antcolonies.savanna.worldgen.GiantTreePiece) pieces.get(0)).pick();
                    BlockPos at = stub.get().position();
                    trees++;
                    if (pieces.size() > 1) {
                        var little = (com.antcolonies.savanna.worldgen.GiantTreePiece) pieces.get(1);
                        BlockPos l = little.foot();
                        littles++;
                        seedlings += little.pick().age() < com.antcolonies.savanna.tree.TreeLife.YOUNG ? 1 : 0;
                        young += little.pick().age() >= com.antcolonies.savanna.tree.TreeLife.YOUNG && little.pick().age() < com.antcolonies.savanna.tree.TreeLife.YOUNG_END ? 1 : 0;
                        double far = Math.hypot(l.getX() - at.getX(), l.getZ() - at.getZ());
                        wrong += pieces.size() == 2 && pick.stage() == com.antcolonies.savanna.tree.TreeStage.LIVING && far >= 11 && far <= 21 && little.pick().age() < 1
                                && com.antcolonies.savanna.tree.shepherd.ShepherdShape.growing(little.pick().seed()) == little.pick().seed() ? 0 : 1;
                        elsewhere += source.getNoiseBiome(QuartPos.fromBlock(l.getX()), QuartPos.fromBlock(l.getY()), QuartPos.fromBlock(l.getZ()), sampler)
                                .is(com.antcolonies.savanna.worldgen.Drylands.DRY_SAVANNA) ? 0 : 1;
                        uneven += com.antcolonies.savanna.worldgen.GroundHeights.at(ground.generator(), l.getX(), l.getZ(), net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE_WG, level, ground.random()) == l.getY() ? 0 : 1;
                    }
                    wrong += pick.kind().equals("shepherds_tree") && pick.stage() == com.antcolonies.savanna.tree.shepherd.ShepherdPlacer.stands(pick.seed()) ? 0 : 1;
                    var form = com.antcolonies.savanna.tree.shepherd.ShepherdShape.form(pick.seed());
                    wind += form == com.antcolonies.savanna.tree.shepherd.ShepherdShape.Form.WIND ? 1 : 0;
                    old += form == com.antcolonies.savanna.tree.shepherd.ShepherdShape.Form.ANCIENT ? 1 : 0;
                    dead += pick.stage() == com.antcolonies.savanna.tree.TreeStage.LIVING ? 0 : 1;
                    elsewhere += source.getNoiseBiome(QuartPos.fromBlock(at.getX()), QuartPos.fromBlock(at.getY()), QuartPos.fromBlock(at.getZ()), sampler)
                            .is(com.antcolonies.savanna.worldgen.Drylands.DRY_SAVANNA) ? 0 : 1;
                    var shape = com.antcolonies.savanna.worldgen.TreePlacer.placed(pick.kind(), pick.seed(), pick.age(), pick.stage());
                    boolean level0 = true;
                    for (int i = 0; i < shape.size(); i++) {
                        if (shape.ys()[i] == 0) {
                            level0 &= com.antcolonies.savanna.worldgen.GroundHeights.at(ground.generator(), at.getX() + shape.xs()[i], at.getZ() + shape.zs()[i],
                                    net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE_WG, level, ground.random()) == at.getY();
                        }
                    }
                    uneven += level0 ? 0 : 1;
                    BlockPos big = foot.apply(giants, giant);
                    if (big != null) {
                        toGiant = Math.min(toGiant, Math.hypot(at.getX() - big.getX(), at.getZ() - big.getZ()));
                    }
                    for (BlockPos other : feet) {
                        closest = Math.min(closest, Math.hypot(at.getX() - other.getX(), at.getZ() - other.getZ()));
                    }
                    feet.add(at);
                }
            }
            for (BlockPos at : feet) {
                toNext += feet.stream().filter(o -> o != at).mapToDouble(o -> Math.hypot(at.getX() - o.getX(), at.getZ() - o.getZ())).min().orElse(0);
            }
            places += here;
        }
        double km2 = places * Math.pow(16 * s, 2) / 1e6;
        String report = String.format("%d places on the plains (%.1f km2), %d clear of the lone giants: %d trees, %.1f a km2 (one to %.0f by %.0f blocks), %d wind-swept, %d old giants, %d dead; %d with a little one (%d seedlings, %d young, the rest older); the next one %.0f "
                + "blocks off on average, the nearest two %.0f, the nearest to a giant %.0f; %d ms", places, km2, kept, trees, trees / km2, Math.sqrt(1e6 * km2 / Math.max(1, trees)),
                Math.sqrt(1e6 * km2 / Math.max(1, trees)), wind, old, dead, littles, seedlings, young, toNext / Math.max(1, trees), closest, toGiant, (System.nanoTime() - start) / 1_000_000);
        SavannaMod.LOGGER.info("[biome maps] shepherd's trees: {}", report);
        helper.assertTrue(elsewhere == 0 && wrong == 0, elsewhere + " shepherd's trees stand off the plains, " + wrong + " are something else: " + report);
        helper.assertTrue(uneven == 0, uneven + " shepherd's trees have their trunk or roots off the ground's level: " + report);
        helper.assertTrue(trees * 2 >= kept, "too few shepherd's trees: " + report);
        helper.assertTrue(closest >= 20 && toGiant >= 24, "the shepherd's trees stand too near something: " + report);
        double wide = Math.sqrt(1e6 * km2 / trees);
        helper.assertTrue(wide > 80 && wide < 105, "they do not stand about one to 90 by 90 blocks: " + report);
        helper.assertTrue(littles > trees / 5 && littles < trees / 2 && seedlings > 0 && young > seedlings, "the little ones' shares are off: " + report);
        helper.assertTrue(wind > trees / 5 && wind < trees / 2, "the forms' shares are off: " + report);
        helper.succeed();
    }

    /** Grid places of the mopane groves planned per seed. */
    static final int MOPANE_PLACES = 260;

    /**
     * The red thornveld's mopane groves (its plan, step 2), planned as world generation plans them (no chunks made) at the structure set's own places
     * in the thornveld of the survey seeds: every foot in the red land, off the trails and the dust hollows, no two trees in each other, nor on a mound's
     * place; most groves of three trees or more; some trees dead, some little; trunks rubbed only beside a hollow.
     */
    @GameTest(template = "arena", timeoutTicks = 400, batch = "savanna_maps")
    public static void mopaneGrovesStandInTheRedLand(GameTestHelper helper) {
        var level = helper.getLevel();
        var registries = level.registryAccess();
        var set = registries.registryOrThrow(Registries.STRUCTURE_SET).get(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(SavannaMod.MODID, "mopane_groves"));
        helper.assertTrue(set != null, "no structure set for the mopane groves");
        var structure = set.structures().get(0).structure().value();
        var grid = (net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement) set.placement();
        int s = grid.spacing(), places = 0, groves = 0, full = 0, trees = 0, dead = 0, little = 0, scrub = 0, rubbed = 0, wrong = 0;
        double closest = 1e9, farthest = 0;
        long nanos = 0, slowest = 0;
        for (long seed : GROUND_SEEDS) {
            Climate.Sampler sampler = BiomeMaps.sampler(registries, seed);
            MultiNoiseBiomeSource source = BiomeMaps.bigSavannaSource(registries, seed);
            BiomeMaps.Ground ground = BiomeMaps.ground(registries, source, seed, level);
            List<BlockPos> feet = new ArrayList<>();
            int here = 0, wide = BiomeMaps.HALF / (16 * s);
            for (int gx = -wide; gx <= wide && here < MOPANE_PLACES; gx++) {
                for (int gz = -wide; gz <= wide && here < MOPANE_PLACES; gz++) {
                    var chunk = grid.getPotentialStructureChunk(seed, gx * s, gz * s);
                    if (!source.getNoiseBiome(QuartPos.fromSection(chunk.x) + 2, QuartPos.fromBlock(SavannaSpawn.SAMPLE_Y), QuartPos.fromSection(chunk.z) + 2, sampler)
                            .is(com.antcolonies.savanna.worldgen.Drylands.RED_THORNVELD)) {
                        continue;
                    }
                    here++;
                    var context = new net.minecraft.world.level.levelgen.structure.Structure.GenerationContext(registries, ground.generator(),
                            source, ground.random(), level.getStructureManager(), seed, chunk, level, structure.biomes()::contains);
                    long start = System.nanoTime();
                    var stub = structure.findValidGenerationPoint(context);
                    long took = System.nanoTime() - start;
                    nanos += took;
                    slowest = Math.max(slowest, took);
                    if (stub.isEmpty()) {
                        continue;
                    }
                    var pieces = stub.get().getPiecesBuilder().build().pieces();
                    groves++;
                    full += pieces.size() >= 3 ? 1 : 0;
                    for (var piece : pieces) {
                        var tree = (com.antcolonies.savanna.worldgen.GiantTreePiece) piece;
                        BlockPos foot = tree.foot();
                        for (BlockPos other : feet) {
                            closest = Math.min(closest, Math.hypot(foot.getX() - other.getX(), foot.getZ() - other.getZ()));
                        }
                        feet.add(foot);
                        farthest = Math.max(farthest, Math.max(Math.abs((foot.getX() >> 4) - chunk.x), Math.abs((foot.getZ() >> 4) - chunk.z)));
                        long dice = tree.pick().seed();
                        boolean young = tree.pick().age() < 1;
                        trees++;
                        dead += com.antcolonies.savanna.tree.mopane.MopaneShape.dead(dice) ? 1 : 0;
                        little += young ? 1 : 0;
                        scrub += !young && com.antcolonies.savanna.tree.mopane.MopaneShape.form(dice) == com.antcolonies.savanna.tree.mopane.MopaneShape.Form.SCRUB ? 1 : 0;
                        rubbed += com.antcolonies.savanna.tree.mopane.MopaneShape.isRubbed(dice) ? 1 : 0;
                        wrong += tree.pick().kind().equals("mopane")
                                && com.antcolonies.savanna.worldgen.Drylands.intoThornveld(sampler, foot.getX(), foot.getZ()) >= com.antcolonies.savanna.worldgen.MopaneGroves.FIRST ? 0 : 1;
                    }
                }
            }
            places += here;
        }
        double km2 = places * Math.pow(16 * s, 2) / 1e6;
        String report = String.format("%d places in the red thornveld (%.1f km2): %d groves, %d of them of 3 trees or more; %d trees (%.1f a grove, %.0f a km2): %d dead, %d little, %d browsed low, "
                + "%d rubbed red; the nearest two feet %.1f apart, the farthest foot %.0f chunks from its start; %.1f ms a place, %.0f at most", places, km2, groves, full, trees,
                trees / (double) Math.max(1, groves), trees / km2, dead, little, scrub, rubbed, closest, farthest, nanos / 1e6 / Math.max(1, places), slowest / 1e6);
        SavannaMod.LOGGER.info("[biome maps] mopane groves: {}", report);
        helper.assertTrue(wrong == 0, wrong + " mopanes stand too near the thornveld's edge: " + report);
        helper.assertTrue(closest >= 4.4 && farthest <= 7, "mopanes stand in each other, or too far from their start: " + report);
        helper.assertTrue(groves * 2 > places && full * 3 > groves * 2, "too few groves, or thin ones: " + report);
        helper.assertTrue(dead > trees / 30 && dead < trees / 6 && little > 0 && little < trees / 5 && scrub > trees / 10 && rubbed > 0 && rubbed < trees / 4, "the trees' shares are off: " + report);
        helper.succeed();
    }

    /** Grid places of the red thornveld's lone giants planned per seed. */
    static final int THORNVELD_GIANT_PLACES = 60;

    /**
     * The red thornveld's lone giants (its plan, step 4), planned as world generation plans them at the structure set's own places in the thornveld of the
     * survey seeds: camel thorns and here and there a baobab, every foot deep in the red land, none near another, and every mopane of the groves round
     * them planned clear of their trunks.
     */
    @GameTest(template = "arena", timeoutTicks = 400, batch = "savanna_maps")
    public static void loneGiantsStandOverTheRedThornveld(GameTestHelper helper) {
        var level = helper.getLevel();
        var registries = level.registryAccess();
        var sets = registries.registryOrThrow(Registries.STRUCTURE_SET);
        var set = sets.get(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(SavannaMod.MODID, "thornveld_trees"));
        var groves = sets.get(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(SavannaMod.MODID, "mopane_groves"));
        helper.assertTrue(set != null && groves != null, "no structure set for the thornveld's giants");
        var structure = set.structures().get(0).structure().value();
        var grove = groves.structures().get(0).structure().value();
        var grid = (net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement) set.placement();
        var groveGrid = (net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement) groves.placement();
        int s = grid.spacing(), places = 0, trees = 0, dead = 0, ancient = 0, wrong = 0, mopanes = 0;
        java.util.Map<String, Integer> kinds = new java.util.TreeMap<>();
        double closest = 1e9, mopane = 1e9;
        long nanos = 0;
        for (long seed : GROUND_SEEDS) {
            Climate.Sampler sampler = BiomeMaps.sampler(registries, seed);
            MultiNoiseBiomeSource source = BiomeMaps.bigSavannaSource(registries, seed);
            BiomeMaps.Ground ground = BiomeMaps.ground(registries, source, seed, level);
            java.util.function.BiFunction<net.minecraft.world.level.levelgen.structure.Structure, net.minecraft.world.level.ChunkPos, List<com.antcolonies.savanna.worldgen.GiantTreePiece>> plan =
                    (what, chunk) -> what.findValidGenerationPoint(new net.minecraft.world.level.levelgen.structure.Structure.GenerationContext(registries, ground.generator(), source,
                            ground.random(), level.getStructureManager(), seed, chunk, level, what.biomes()::contains)).map(stub -> stub.getPiecesBuilder().build().pieces().stream()
                                    .map(p -> (com.antcolonies.savanna.worldgen.GiantTreePiece) p).toList()).orElse(List.of());
            List<BlockPos> feet = new ArrayList<>();
            int here = 0, wide = BiomeMaps.HALF / (16 * s);
            for (int gx = -wide; gx <= wide && here < THORNVELD_GIANT_PLACES; gx++) {
                for (int gz = -wide; gz <= wide && here < THORNVELD_GIANT_PLACES; gz++) {
                    var chunk = grid.getPotentialStructureChunk(seed, gx * s, gz * s);
                    if (!source.getNoiseBiome(QuartPos.fromSection(chunk.x) + 2, QuartPos.fromBlock(SavannaSpawn.SAMPLE_Y), QuartPos.fromSection(chunk.z) + 2, sampler)
                            .is(com.antcolonies.savanna.worldgen.Drylands.RED_THORNVELD)) {
                        continue;
                    }
                    here++;
                    long start = System.nanoTime();
                    var pieces = plan.apply(structure, chunk);
                    nanos += System.nanoTime() - start;
                    if (pieces.isEmpty()) {
                        continue;
                    }
                    var pick = pieces.get(0).pick();
                    BlockPos foot = pieces.get(0).foot();
                    boolean living = pick.stage() == com.antcolonies.savanna.tree.TreeStage.LIVING;
                    trees++;
                    kinds.merge(pick.kind(), 1, Integer::sum);
                    dead += living ? 0 : 1;
                    ancient += living && pick.age() > 1 ? 1 : 0;
                    wrong += pieces.size() == 1 && pick.age() >= 0.8 && pick.stage() != com.antcolonies.savanna.tree.TreeStage.FALLEN
                            && com.antcolonies.savanna.worldgen.Drylands.intoThornveld(sampler, foot.getX(), foot.getZ()) >= com.antcolonies.savanna.worldgen.ThornveldTrees.DEEP ? 0 : 1;
                    for (BlockPos other : feet) {
                        closest = Math.min(closest, Math.hypot(foot.getX() - other.getX(), foot.getZ() - other.getZ()));
                    }
                    feet.add(foot);
                    for (int g = 0; g < 9 && trees % 3 == 0; g++) { // (the groves round every third)
                        int gs = groveGrid.spacing();
                        for (var m : plan.apply(grove, groveGrid.getPotentialStructureChunk(seed, (foot.getX() >> 4) + (g % 3 - 1) * gs, (foot.getZ() >> 4) + (g / 3 - 1) * gs))) {
                            double off = Math.hypot(m.foot().getX() - foot.getX(), m.foot().getZ() - foot.getZ());
                            mopanes++;
                            mopane = Math.min(mopane, off);
                            wrong += off < (pick.kind().equals("baobab") ? 15 : 10) ? 1 : 0;
                        }
                    }
                }
            }
            places += here;
        }
        double km2 = places * Math.pow(16 * s, 2) / 1e6, each = Math.sqrt(1e6 * km2 / Math.max(1, trees));
        String report = String.format("%d places in the red thornveld (%.1f km2): %d giants, one to %.0f by %.0f blocks, %s; %d ancient, %d dead; the nearest two %.0f apart, the nearest of %d mopanes "
                + "%.0f off a trunk; %.1f ms a place", places, km2, trees, each, each, kinds, ancient, dead, closest, mopanes, mopane, nanos / 1e6 / Math.max(1, places));
        SavannaMod.LOGGER.info("[biome maps] the thornveld's giants: {}", report);
        helper.assertTrue(wrong == 0, wrong + " giants or mopanes stand wrong: " + report);
        helper.assertTrue(trees * 100 > places * 45 && closest >= 33, "too few giants, or too near each other: " + report);
        helper.assertTrue(mopanes > trees && kinds.size() == 2 && kinds.get("camel_thorn_v2") > 4 * kinds.get("baobab"), "the kinds' shares are off: " + report);
        helper.succeed();
    }

    /**
     * The deadwood flats' dried pans (their plan, step 3), worked out as world generation does (no chunks made) over the
     * flats of the survey seeds: about three pan sites in four are dry; nearly every dry one well inside the flats has a pan;
     * each lies in the flats on every side; on the land's own heights none of its sides is more than two blocks high.
     */
    @GameTest(template = "arena", timeoutTicks = 400, batch = "savanna_maps")
    public static void driedPansLieOnTheDeadwoodFlats(GameTestHelper helper) {
        var level = helper.getLevel();
        var registries = level.registryAccess();
        int chunks = 0, sites = 0, wet = 0, pans = 0, saucers = 0, shallow = 0, uneven = 0, skeletons = 0, steep = 0, looked = 0;
        long nanos = 0;
        for (long seed : GROUND_SEEDS) {
            Climate.Sampler sampler = BiomeMaps.sampler(registries, seed);
            MultiNoiseBiomeSource source = BiomeMaps.bigSavannaSource(registries, seed);
            BiomeMaps.Ground ground = BiomeMaps.ground(registries, source, seed, level);
            int here = 0, wide = BiomeMaps.HALF / 16;
            for (int cx = -wide; cx < wide && here < 3000; cx++) {
                for (int cz = -wide; cz < wide && here < 3000; cz++) {
                    // (a square of 8 by 8 chunks is passed over by its middle)
                    if (!com.antcolonies.savanna.worldgen.SiteBiomes.at(source, sampler, (cx & ~7) * 16 + 64, (cz & ~7) * 16 + 64)
                            .is(com.antcolonies.savanna.worldgen.Drylands.DEADWOOD_FLATS)
                            || !com.antcolonies.savanna.worldgen.SiteBiomes.at(source, sampler, cx * 16 + 8, cz * 16 + 8)
                                    .is(com.antcolonies.savanna.worldgen.Drylands.DEADWOOD_FLATS)) {
                        continue;
                    }
                    here++;
                    boolean site = com.antcolonies.savanna.worldgen.PanSites.site(source, sampler, seed, cx, cz);
                    if (site) {
                        sites++;
                        if (com.antcolonies.savanna.worldgen.PanSites.wet(source, sampler, seed, cx, cz)) {
                            wet++;
                            continue;
                        }
                    }
                    long start = System.nanoTime();
                    var pan = com.antcolonies.savanna.worldgen.DriedPan.site(ground.generator(), ground.random(), level, seed, cx, cz);
                    nanos += System.nanoTime() - start;
                    if (pan == null && !site) {
                        continue;
                    }
                    if (pan == null) {
                        boolean edge = com.antcolonies.savanna.worldgen.Drylands.intoFlats(sampler, cx * 16 + 8, cz * 16 + 8) < 34;
                        shallow += edge ? 1 : 0;
                        uneven += edge ? 0 : 1;
                        continue;
                    }
                    helper.assertTrue(pan.saucer() != site, "a saucer on a pan's site, or a pan off one: seed " + seed + " at " + pan.middle().toShortString());
                    if (pan.saucer()) {
                        saucers++;
                        for (int i = 0; i < 25; i++) {
                            helper.assertTrue(!com.antcolonies.savanna.worldgen.PanSites.site(source, sampler, seed, cx + i % 5 - 2, cz + i / 5 - 2),
                                    "a saucer beside a pan: seed " + seed + " at " + pan.middle().toShortString());
                        }
                    } else {
                        pans++;
                    }
                    skeletons += pan.skeleton() ? 1 : 0;
                    for (long column : pan.floor().keySet()) {
                        helper.assertTrue(com.antcolonies.savanna.worldgen.Drylands.intoFlats(sampler, BlockPos.getX(column), BlockPos.getZ(column)) > 0,
                                "a dried pan lies over the flats' border: seed " + seed + " at " + pan.middle().toShortString());
                    }
                    if (looked++ % 10 == 0) { // (a column's height is slow to work out)
                        java.util.function.ToIntFunction<Long> top = column -> {
                            int g = com.antcolonies.savanna.worldgen.GroundHeights.at(ground.generator(), BlockPos.getX(column), BlockPos.getZ(column),
                                    net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE_WG, level, ground.random()) - 1;
                            return pan.floor().containsKey(column) ? pan.top(g, column) : g;
                        };
                        for (long column : pan.floor().keySet()) {
                            int y = top.applyAsInt(column);
                            for (var side : net.minecraft.core.Direction.Plane.HORIZONTAL) {
                                long beside = BlockPos.asLong(BlockPos.getX(column) + side.getStepX(), 0, BlockPos.getZ(column) + side.getStepZ());
                                steep = Math.max(steep, Math.abs(top.applyAsInt(beside) - y));
                            }
                        }
                    }
                }
            }
            chunks += here;
        }
        double km2 = chunks * 256 / 1e6;
        String report = String.format("%d chunks of flats (%.1f km2): %d pan sites, %d wet, %d dried pans (one to %.0f by %.0f blocks), %d with a whole skeleton; %d saucers (one to %.0f by %.0f); %d sites too near the "
                + "edge, %d too uneven; the highest side %d blocks; %.1f ms a pan", chunks, km2, sites, wet, pans, Math.sqrt(1e6 * km2 / Math.max(1, pans)),
                Math.sqrt(1e6 * km2 / Math.max(1, pans)), skeletons, saucers, Math.sqrt(1e6 * km2 / Math.max(1, saucers)), Math.sqrt(1e6 * km2 / Math.max(1, saucers)),
                shallow, uneven, steep, nanos / 1e6 / Math.max(1, sites - wet + saucers));
        SavannaMod.LOGGER.info("[biome maps] dried pans: {}", report);
        helper.assertTrue(sites > 40 && wet * 8 > sites && wet * 2.5 < sites, "not about one pan in four wet: " + report);
        helper.assertTrue(pans * 2 > sites - wet && uneven * 8 < sites, "too few dried pans: " + report);
        double between = Math.sqrt(1e6 * km2 / Math.max(1, pans + saucers));
        helper.assertTrue(between > 80 && between < 125, "not a dried pan to about every hundred blocks: " + report);
        helper.assertTrue(steep <= 2, "a dried pan's side is a wall: " + report);
        helper.succeed();
    }

    /** Floodplain chunks per seed the floodplain trees test plans its trees round. */
    static final int FLOODPLAIN_TREE_CHUNKS = 150;

    /**
     * Floodplain trees step 7 (the user, 2026-11-14: "put the trees into new land so they naturally spawn in"): the
     * sycamore figs and doum groves, planned as world generation plans them (no chunks made) round floodplain chunks of
     * the survey seeds, stand only on the floodplain, on dry ground a block or more over the water (never in it), a grove's
     * palms 8 or more apart; about 1 in 8 dead; never two big figs (mature, grown or dead) within 40 (every fig place
     * round each big one planned too); and figs and groves both turn up.
     */
    @GameTest(template = "arena", timeoutTicks = 400, batch = "savanna_maps")
    public static void floodplainTreesStandOnTheFloodplainAndKeepApart(GameTestHelper helper) {
        var level = helper.getLevel();
        var registries = level.registryAccess();
        var structures = registries.registryOrThrow(Registries.STRUCTURE);
        var sets = registries.registryOrThrow(Registries.STRUCTURE_SET);
        String[] kinds = {"fig", "doum"};
        net.minecraft.world.level.levelgen.structure.Structure[] structure = new net.minecraft.world.level.levelgen.structure.Structure[2];
        net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement[] grid =
                new net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement[2];
        for (int k = 0; k < 2; k++) {
            structure[k] = structures.get(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(SavannaMod.MODID, "floodplain_" + kinds[k]));
            var set = sets.get(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(SavannaMod.MODID, "floodplain_" + kinds[k] + "s"));
            if (structure[k] == null || set == null) {
                throw new GameTestAssertException("no structure or set for " + kinds[k]);
            }
            grid[k] = (net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement) set.placement();
        }
        int figs = 0, bigFigs = 0, groves = 0, palms = 0, dead = 0, wrong = 0, closeFigs = 0, closePalms = 0;
        String firstWrong = "", firstClose = "";
        long start = System.nanoTime();
        for (long seed : GROUND_SEEDS) {
            Climate.Sampler sampler = BiomeMaps.sampler(registries, seed);
            MultiNoiseBiomeSource source = BiomeMaps.bigSavannaSource(registries, seed);
            BiomeMaps.Ground ground = BiomeMaps.ground(registries, source, seed, level);
            byte[] map = BiomeMaps.map(source, sampler);
            List<net.minecraft.world.level.ChunkPos> flood = new ArrayList<>();
            for (int c = 0; c < map.length; c++) {
                int x = -BiomeMaps.HALF + (c / BiomeMaps.SIDE) * BiomeMaps.STEP, z = -BiomeMaps.HALF + (c % BiomeMaps.SIDE) * BiomeMaps.STEP;
                if (map[c] == BiomeMaps.SAVANNA && floodplain(source, sampler, x, z)) {
                    flood.add(new net.minecraft.world.level.ChunkPos(x >> 4, z >> 4));
                }
            }
            int every = Math.max(1, flood.size() / FLOODPLAIN_TREE_CHUNKS);
            for (int k = 0; k < 2; k++) {
                java.util.Set<Long> seen = new java.util.HashSet<>();
                for (int i = 0; i < flood.size(); i += every) {
                    int s = grid[k].spacing();
                    var chunk = grid[k].getPotentialStructureChunk(seed, Math.floorDiv(flood.get(i).x, s) * s, Math.floorDiv(flood.get(i).z, s) * s);
                    if (!seen.add(chunk.toLong())) {
                        continue;
                    }
                    List<FloodplainTreeStructure.Tree> trees = planned(structure[k], registries, ground, source, level, seed, chunk);
                    if (trees.isEmpty()) {
                        continue;
                    }
                    if (k == 0) {
                        figs++;
                    } else {
                        groves++;
                        palms += trees.size();
                    }
                    for (int t = 0; t < trees.size(); t++) {
                        var tree = trees.get(t);
                        if (tree.age().startsWith("dead")) {
                            dead++;
                        }
                        String why = badGround(tree.foot(), source, ground, level);
                        if (why != null && wrong++ == 0) {
                            firstWrong = kinds[k] + " seed " + seed + " at " + tree.foot().toShortString() + ": " + why;
                        }
                        for (int u = 0; u < t; u++) {
                            if (flat(tree.foot(), trees.get(u).foot()) < FloodplainTreeStructure.PALM_APART && closePalms++ == 0 && firstClose.isEmpty()) {
                                firstClose = "palms at " + tree.foot().toShortString() + " and " + trees.get(u).foot().toShortString();
                            }
                        }
                    }
                    if (k == 0 && bigFig(trees.get(0))) {
                        bigFigs++;
                        // every fig place round it, planned too: none may be another big fig within 40
                        BlockPos foot = trees.get(0).foot();
                        int fs = grid[0].spacing();
                        int rx = Math.floorDiv(foot.getX() >> 4, fs), rz = Math.floorDiv(foot.getZ() >> 4, fs);
                        for (int dx = -1; dx <= 1; dx++) {
                            for (int dz = -1; dz <= 1; dz++) {
                                var other = grid[0].getPotentialStructureChunk(seed, (rx + dx) * fs, (rz + dz) * fs);
                                if (other.equals(chunk)) {
                                    continue;
                                }
                                for (var near : planned(structure[0], registries, ground, source, level, seed, other)) {
                                    if (bigFig(near) && flat(near.foot(), foot) < FloodplainTreeStructure.BIG_FIG_APART && closeFigs++ == 0) {
                                        firstClose = "big figs at " + foot.toShortString() + " and " + near.foot().toShortString();
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        int trees = figs + palms;
        String report = String.format("%d figs (%d big), %d groves of %d palms; %d dead (1 in %.1f); %d on wrong ground%s;"
                + " %d big figs within %d, %d palms within %d%s; %d ms", figs, bigFigs, groves, palms, dead,
                dead == 0 ? 0.0 : trees / (double) dead, wrong, firstWrong.isEmpty() ? "" : ", the first " + firstWrong,
                closeFigs / 2, FloodplainTreeStructure.BIG_FIG_APART, closePalms, FloodplainTreeStructure.PALM_APART,
                firstClose.isEmpty() ? "" : ", " + firstClose, (System.nanoTime() - start) / 1_000_000);
        SavannaMod.LOGGER.info("[biome maps] floodplain trees: {}", report);
        helper.assertTrue(wrong == 0, "floodplain trees off the floodplain or in water: " + report);
        helper.assertTrue(closeFigs == 0 && closePalms == 0, "floodplain trees too close: " + report);
        helper.assertTrue(figs >= 20 && groves >= 20, "too few floodplain trees: " + report);
        // 1 in 8 by the dice; over 100+ trees 1 in 14 to 1 in 5 leaves room for chance
        helper.assertTrue(dead * 14 >= trees && dead * 5 <= trees, "the dead share is off 1 in 8: " + report);
        helper.succeed();
    }

    /** The trees a floodplain tree structure plans in a chunk (none if it plans nothing there). */
    private static List<FloodplainTreeStructure.Tree> planned(net.minecraft.world.level.levelgen.structure.Structure structure,
            net.minecraft.core.RegistryAccess registries, BiomeMaps.Ground ground, MultiNoiseBiomeSource source,
            net.minecraft.server.level.ServerLevel level, long seed, net.minecraft.world.level.ChunkPos chunk) {
        var context = new net.minecraft.world.level.levelgen.structure.Structure.GenerationContext(registries, ground.generator(),
                source, ground.random(), level.getStructureManager(), seed, chunk, level, structure.biomes()::contains);
        List<FloodplainTreeStructure.Tree> out = new ArrayList<>();
        structure.findValidGenerationPoint(context).ifPresent(stub -> {
            for (var piece : stub.getPiecesBuilder().build().pieces()) {
                out.add(((FloodplainTreePiece) piece).tree());
            }
        });
        return out;
    }

    private static boolean bigFig(FloodplainTreeStructure.Tree tree) {
        return tree.kind().equals("fig") && com.antcolonies.savanna.tree.FigShape.Age.byId(tree.age()).ordinal()
                >= com.antcolonies.savanna.tree.FigShape.Age.MATURE.ordinal();
    }

    /** Why a floodplain tree's foot is on the wrong ground (off the floodplain, in water, on the strip flush with it), or null. */
    private static String badGround(BlockPos foot, MultiNoiseBiomeSource source, BiomeMaps.Ground ground, net.minecraft.server.level.ServerLevel level) {
        if (!source.getNoiseBiome(QuartPos.fromBlock(foot.getX()), QuartPos.fromBlock(foot.getY()), QuartPos.fromBlock(foot.getZ()),
                ground.random().sampler()).is(SavannaRegion.SAVANNA_FLOODPLAIN)) {
            return "not floodplain";
        }
        int surface = com.antcolonies.savanna.worldgen.GroundHeights.at(ground.generator(), foot.getX(), foot.getZ(),
                net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE_WG, level, ground.random());
        int floor = com.antcolonies.savanna.worldgen.GroundHeights.at(ground.generator(), foot.getX(), foot.getZ(),
                net.minecraft.world.level.levelgen.Heightmap.Types.OCEAN_FLOOR_WG, level, ground.random());
        if (surface != floor) {
            return "in water";
        }
        return surface <= ground.generator().getSeaLevel() ? "flush with the water" : null;
    }

    private static double flat(BlockPos a, BlockPos b) {
        return Math.sqrt((double) (a.getX() - b.getX()) * (a.getX() - b.getX()) + (double) (a.getZ() - b.getZ()) * (a.getZ() - b.getZ()));
    }

    /**
     * Before the floodplain (2026-11-07) the land rose 3 to 7 blocks within 16 of the water and banks dropped; after it
     * none dropped and 4 to 6 percent met a pond (a low dip of the lumps), so the limits leave room for chance.
     */
    static final double RIVER_DROPS_MOST = 0.03, RIVER_PONDS_MOST = 0.12;

    /**
     * The banks and pools as the game's own decoration makes them ({@code worldgen/RiverBankFeature},
     * {@code worldgen/OxbowFeature}, {@code worldgen/PanFeature}), on a river built in the arena: a plain a block over the water, the river
     * winding through it. The land test above reads only the noise; this checks the user's picks: the low strip flush with
     * the water 4 blocks back, the plain behind it untouched, silt and mud far more on the inside of the bends than the
     * outside, the bed silt, a pan and an oxbow up on the plain holding their water, and no pool beside the river.
     */
    @GameTest(template = "arena", timeoutTicks = 100, batch = "savanna_rivers")
    public static void riverBanksGetTheirStripSiltAndMud(GameTestHelper helper) {
        var level = helper.getLevel();
        int plain = 6, water = plain - 1;
        java.util.function.IntUnaryOperator mid = x -> (int) Math.round(50 + 5 * Math.sin(x / 7.0));
        for (int x = 1; x < 64; x++) {
            for (int z = 1; z < 64; z++) {
                boolean river = Math.abs(z - mid.applyAsInt(x)) <= 3; // 7 wide, 3 deep
                for (int y = 1; y <= plain; y++) {
                    Block b = river && y >= water - 2 ? (y <= water ? Blocks.WATER : Blocks.AIR) : y == plain ? Blocks.GRASS_BLOCK : Blocks.DIRT;
                    helper.setBlock(x, y, z, b);
                }
            }
        }
        BlockPos a = helper.absolutePos(new BlockPos(1, water, 1));
        int changed = RiverBankFeature.shape(level, a.getX(), a.getZ(), 63, 63, a.getY(), p -> true);
        int flush = 0, near = 0, farTouched = 0, inner = 0, outer = 0, mud = 0, bedSilt = 0, bed = 0;
        for (int x = 14; x < 50; x++) { // away from the arena's ends, where the river stops
            int m = mid.applyAsInt(x);
            // the inside of the bend is the side the river curves round (z'' = -5/49 sin(x/7))
            double curve = -Math.sin(x / 7.0);
            for (int z = 30; z < 64; z++) {
                int out = Math.abs(z - m) - 3;
                if (out <= 0) {
                    bed++;
                    bedSilt += helper.getBlockState(new BlockPos(x, water - 3, z)).is(SavannaBlocks.SILT.get()) ? 1 : 0;
                    continue;
                }
                boolean open = helper.getBlockState(new BlockPos(x, plain, z)).isAir();
                BlockState top = helper.getBlockState(new BlockPos(x, water, z));
                if (out <= 3) {
                    near++;
                    flush += open ? 1 : 0;
                    if (!top.is(Blocks.GRASS_BLOCK) && top.getFluidState().isEmpty() && Math.abs(curve) > 0.5) {
                        if (Math.signum(z - m) == Math.signum(curve)) {
                            inner++;
                        } else {
                            outer++;
                        }
                    }
                    mud += top.is(SavannaBlocks.RIVER_MUD.get()) ? 1 : 0;
                } else if (out >= 7 && (open || !helper.getBlockState(new BlockPos(x, plain, z)).is(Blocks.GRASS_BLOCK))) {
                    farTouched++;
                }
            }
        }
        String report = String.format("%d columns changed; %d of %d within 3 of the water flush, %d far columns changed, silt or mud"
                + " on %d inside bends and %d outside, %d mud, %d of %d bed columns silt", changed, flush, near, farTouched, inner, outer,
                mud, bedSilt, bed);
        SavannaMod.LOGGER.info("[river banks] {}", report);
        helper.assertTrue(flush >= near * 0.95, "the low strip is not flush with the water: " + report);
        helper.assertTrue(farTouched == 0, "the plain behind the strip was changed: " + report);
        helper.assertTrue(inner >= 2 * outer + 10, "the silt bars are not on the inside of the bends: " + report);
        helper.assertTrue(mud >= 5, "no trampled mud by the water: " + report);
        helper.assertTrue(bedSilt >= bed * 0.9, "the river bed is not silt: " + report);
        // the pools: an oxbow beside the river facing it (OxbowFeature, 16 to 32 across); no pan beside the river (pans on
        // open ground have their own tests, panInArena)
        RandomSource random = RandomSource.create(7);
        boolean oxbow = false;
        BlockPos o0 = helper.absolutePos(new BlockPos(20, 0, 1)), o1 = helper.absolutePos(new BlockPos(63, 0, 63));
        int[] bounds = {Math.min(o0.getX(), o1.getX()), Math.min(o0.getZ(), o1.getZ()), Math.max(o0.getX(), o1.getX()), Math.max(o0.getZ(), o1.getZ())};
        for (int t = 0; t < 16 && !oxbow; t++) {
            oxbow = OxbowFeature.lay(level, random, bounds, a.getY(), OxbowFeature.ACROSS_MIN, OxbowFeature.Age.FRESH, com.antcolonies.savanna.worldgen.OxbowFeature.Keepout.NONE) != null;
        }
        BlockPos q0 = helper.absolutePos(new BlockPos(1, 0, 1)), q1 = helper.absolutePos(new BlockPos(63, 0, 63)), byRiver = helper.absolutePos(new BlockPos(30, plain, 34));
        int[] all = {Math.min(q0.getX(), q1.getX()), Math.min(q0.getZ(), q1.getZ()), Math.max(q0.getX(), q1.getX()), Math.max(q0.getZ(), q1.getZ())};
        boolean beside = PanFeature.lay(level, random, byRiver.getX(), byRiver.getZ(), all, a.getY(), byRiver.getY() + 6, PanFeature.ACROSS_MIN, com.antcolonies.savanna.block.SavannaMudBlock.Tone.RED, com.antcolonies.savanna.worldgen.OxbowFeature.Keepout.NONE) != null;
        helper.assertTrue(oxbow, "an oxbow did not fit beside the river");
        helper.assertFalse(beside, "a pool was put beside the river");
        int poolWater = poolWater(helper, plain);
        helper.assertTrue(poolWater >= 15, "the pools hold only " + poolWater + " blocks of water");
        helper.runAfterDelay(60, () -> {
            int spilled = 0;
            for (int x = 1; x < 64; x++) {
                for (int z = 1; z < 36; z++) {
                    var f = helper.getBlockState(new BlockPos(x, plain, z)).getFluidState();
                    spilled += (!f.isEmpty() && !f.isSource()) || !helper.getBlockState(new BlockPos(x, plain + 1, z)).getFluidState().isEmpty() ? 1 : 0;
                }
            }
            int still = poolWater(helper, plain);
            helper.assertTrue(spilled == 0 && still == poolWater, "the pools spilled: " + spilled + " flowing, " + still + " of " + poolWater + " still");
            helper.succeed();
        });
    }

    /** Still water blocks at the plain's top in the arena's northern part, where the test puts its pools. */
    /** Oxbow lakes 16 to 32 across, one per age (the user, 2026-11-22; {@code worldgen/OxbowFeature}). */
    @GameTest(template = "arena", timeoutTicks = 100, batch = "savanna_oxbows")
    public static void freshOxbowIs32AcrossAndFourDeep(GameTestHelper helper) {
        oxbowInArena(helper, 32, OxbowFeature.Age.FRESH, 4);
    }

    @GameTest(template = "arena", timeoutTicks = 100, batch = "savanna_oxbows")
    public static void siltingOxbowIs24AcrossAndThreeDeep(GameTestHelper helper) {
        oxbowInArena(helper, 24, OxbowFeature.Age.SILTING, 3);
    }

    @GameTest(template = "arena", timeoutTicks = 100, batch = "savanna_oxbows")
    public static void oldOxbowIs16AcrossAndShallow(GameTestHelper helper) {
        oxbowInArena(helper, 16, OxbowFeature.Age.OLD, 2);
    }

    @GameTest(template = "arena", timeoutTicks = 100, batch = "savanna_oxbows")
    public static void oxbowScarHoldsNoWater(GameTestHelper helper) {
        oxbowInArena(helper, 20, OxbowFeature.Age.SCAR, 0);
    }

    /**
     * Lays an oxbow of this size and age on a plain a block over a straight river 7 wide (its near edge at z 51) and checks
     * the user's size (its longest side within 2 of the size asked), the age's depth, its open side to the river (its
     * water {@link OxbowFeature#NECK_MIN} to {@link OxbowFeature#NECK_MAX} and a few blocks off it, past the low strip),
     * and that its water stays put.
     */
    private static void oxbowInArena(GameTestHelper helper, int across, OxbowFeature.Age age, int deepest) {
        var level = helper.getLevel();
        int plain = 6, water = plain - 1, edge = 51;
        for (int x = 1; x < 64; x++) {
            for (int z = 1; z < 64; z++) {
                boolean river = z > edge && z <= edge + 7;
                for (int y = 1; y <= plain; y++) {
                    Block b = river && y >= water - 2 ? (y <= water ? Blocks.WATER : Blocks.AIR) : y == plain ? Blocks.GRASS_BLOCK : Blocks.DIRT;
                    helper.setBlock(x, y, z, b);
                }
            }
        }
        BlockPos a = helper.absolutePos(new BlockPos(1, water, 1)), b = helper.absolutePos(new BlockPos(63, water, 63));
        int[] bounds = {Math.min(a.getX(), b.getX()), Math.min(a.getZ(), b.getZ()), Math.max(a.getX(), b.getX()), Math.max(a.getZ(), b.getZ())};
        RandomSource random = RandomSource.create(across * 31L + age.ordinal());
        OxbowFeature.Laid laid = null;
        for (int t = 0; t < 24 && laid == null; t++) {
            laid = OxbowFeature.lay(level, random, bounds, a.getY(), across, age, com.antcolonies.savanna.worldgen.OxbowFeature.Keepout.NONE);
        }
        helper.assertTrue(laid != null, "a " + age + " oxbow " + across + " across did not fit beside the river");
        OxbowFeature.Laid it = laid;
        int minX = 99, maxX = -1, minZ = 99, maxZ = -1, nearest = 99, sources = 0;
        for (int x = 1; x < 64; x++) {
            for (int z = 1; z <= edge; z++) {
                for (int y = 1; y <= plain; y++) {
                    BlockState here = helper.getBlockState(new BlockPos(x, y, z));
                    if (here.getFluidState().isSource()) {
                        sources++;
                        minX = Math.min(minX, x); maxX = Math.max(maxX, x); minZ = Math.min(minZ, z); maxZ = Math.max(maxZ, z);
                    }
                    // the oxbow's nearest part to the river: its water or its bank and dried ends (mud, silt)
                    if (y == plain && (here.getFluidState().isSource() || here.is(SavannaBlocks.RIVER_MUD.get())
                            || here.is(SavannaBlocks.WET_SILT.get()) || here.is(SavannaBlocks.SILT.get()))) {
                        nearest = Math.min(nearest, edge + 1 - z);
                    }
                }
            }
        }
        String report = String.format("%s oxbow asked %d across: laid %d across, %d deep, neck %d; water %d blocks over x %d..%d z %d..%d, its nearest part %d from the river",
                age, across, it.across(), it.deepest(), it.neck(), sources, minX, maxX, minZ, maxZ, nearest);
        SavannaMod.LOGGER.info("[oxbows] {}", report);
        helper.assertTrue(Math.abs(it.across() - across) <= 2, "not the size asked: " + report);
        helper.assertTrue(it.deepest() == deepest, "not the age's depth: " + report);
        if (age == OxbowFeature.Age.SCAR) {
            helper.assertTrue(sources == 0, "a scar holds water: " + report);
        } else {
            helper.assertTrue(sources >= across, "too little water: " + report);
            helper.assertTrue(nearest >= OxbowFeature.NECK_MIN && nearest <= OxbowFeature.NECK_MAX + 4, "not beside the river: " + report);
        }
        int before = sources;
        helper.runAfterDelay(60, () -> {
            int still = 0, flowing = 0;
            for (int x = 1; x < 64; x++) {
                for (int z = 1; z <= edge; z++) {
                    for (int y = 1; y <= plain + 1; y++) {
                        var f = helper.getBlockState(new BlockPos(x, y, z)).getFluidState();
                        still += f.isSource() ? 1 : 0;
                        flowing += !f.isEmpty() && !f.isSource() ? 1 : 0;
                    }
                }
            }
            helper.assertTrue(flowing == 0 && still == before, "the oxbow spilled: " + flowing + " flowing, " + still + " of " + before + " still");
            helper.succeed();
        });
    }

    /** Pans on the open savanna, 16 to 32 across (oxbows and pans step 4, 2026-11-22; {@code worldgen/PanFeature}). */
    @GameTest(template = "arena", timeoutTicks = 100, batch = "savanna_pans")
    public static void aBigPanIs3DeepOnSlopingGroundAndHolds(GameTestHelper helper) {
        panInArena(helper, 32, 3, true);
    }

    @GameTest(template = "arena", timeoutTicks = 100, batch = "savanna_pans")
    public static void aSmallPanIs2DeepWithItsTrampledRing(GameTestHelper helper) {
        panInArena(helper, 16, 2, false);
    }

    /**
     * Lays a pan of this size on open ground (sloping up 3 blocks across the arena if {@code slope}, its grass with tall
     * grass on it) and checks the depth, a size near the one asked (a second bowl may make it longer), the wet mud shore
     * and wallow, the bare trampled ring, the grass grazed short past it, and that its water stays put.
     */
    private static void panInArena(GameTestHelper helper, int across, int deepest, boolean slope) {
        var level = helper.getLevel();
        for (int x = 1; x < 64; x++) {
            int top = 6 + (slope ? x * 3 / 64 : 0);
            for (int z = 1; z < 64; z++) {
                for (int y = 1; y <= top + 2; y++) {
                    helper.setBlock(x, y, z, y < top ? Blocks.DIRT : y == top ? Blocks.GRASS_BLOCK : y == top + 1 ? Blocks.SHORT_GRASS : Blocks.AIR);
                }
            }
        }
        BlockPos a = helper.absolutePos(new BlockPos(1, 0, 1)), b = helper.absolutePos(new BlockPos(63, 0, 63)), mid = helper.absolutePos(new BlockPos(32, 0, 32));
        int[] bounds = {Math.min(a.getX(), b.getX()), Math.min(a.getZ(), b.getZ()), Math.max(a.getX(), b.getX()), Math.max(a.getZ(), b.getZ())};
        RandomSource random = RandomSource.create(across * 17L + (slope ? 1 : 0));
        PanFeature.Laid laid = null;
        for (int t = 0; t < 16 && laid == null; t++) {
            laid = PanFeature.lay(level, random, mid.getX(), mid.getZ(), bounds, a.getY(), a.getY() + 16, across, com.antcolonies.savanna.block.SavannaMudBlock.Tone.GOLDEN, com.antcolonies.savanna.worldgen.OxbowFeature.Keepout.NONE);
        }
        helper.assertTrue(laid != null, "a pan " + across + " across did not fit: " + PanFeature.lastWhy());
        PanFeature.Laid it = laid;
        int minX = 99, maxX = -1, minZ = 99, maxZ = -1, sources = 0, mud = 0, trampled = 0, tufts = 0;
        for (int x = 1; x < 64; x++) {
            for (int z = 1; z < 64; z++) {
                for (int y = 1; y <= 12; y++) {
                    BlockState here = helper.getBlockState(new BlockPos(x, y, z));
                    if (here.getFluidState().isSource()) {
                        sources++;
                        minX = Math.min(minX, x); maxX = Math.max(maxX, x); minZ = Math.min(minZ, z); maxZ = Math.max(maxZ, z);
                    }
                    mud += here.getBlock() instanceof com.antcolonies.savanna.block.SavannaMudBlock ? 1 : 0;
                    trampled += here.is(Blocks.COARSE_DIRT) ? 1 : 0;
                    tufts += here.is(Blocks.SHORT_GRASS) ? 1 : 0;
                }
            }
        }
        int longest = Math.max(maxX - minX, maxZ - minZ) + 1;
        String report = String.format("pan asked %d across: %d across%s, %d deep, ring %d; water %d blocks, %d long; %d mud, %d coarse dirt, %d tufts of grass left",
                across, it.across(), it.twoBowls() ? " (two bowls)" : "", it.deepest(), it.ring(), sources, longest, mud, trampled, tufts);
        SavannaMod.LOGGER.info("[pans] {}", report);
        helper.assertTrue(it.deepest() == deepest, "not the depth for its size: " + report);
        helper.assertTrue(longest >= across * 0.75 && longest <= across * 2.2, "not near the size asked: " + report);
        helper.assertTrue(mud >= 10 && trampled >= 10, "no wet shore or trampled ring: " + report);
        int before = sources;
        helper.runAfterDelay(60, () -> {
            int still = 0, flowing = 0;
            for (int x = 1; x < 64; x++) {
                for (int z = 1; z < 64; z++) {
                    for (int y = 1; y <= 12; y++) {
                        var f = helper.getBlockState(new BlockPos(x, y, z)).getFluidState();
                        still += f.isSource() ? 1 : 0;
                        flowing += !f.isEmpty() && !f.isSource() ? 1 : 0;
                    }
                }
            }
            helper.assertTrue(flowing == 0 && still == before, "the pan spilled: " + flowing + " flowing, " + still + " of " + before + " still");
            helper.succeed();
        });
    }

    /**
     * A pan leaves the ground at a planned tree's foot as it is, past its trampled ring too (review R22-38): the slope there
     * was cut two blocks down under trees still to come, and each such tree was left out but for the slice of its crown a
     * chunk made before had put in. In a hollow with land 3 blocks over the water round it the same pan is laid twice: once
     * with nothing to keep off, to find a column of that slope it cuts two blocks down, then with a tree's foot planned there.
     */
    @GameTest(template = "arena", timeoutTicks = 100, batch = "savanna_pans")
    public static void aPanLeavesTheGroundAtAPlannedTreesFoot(GameTestHelper helper) {
        layPanInHollow(helper, OxbowFeature.Keepout.NONE);
        List<BlockPos> cut = new ArrayList<>();                  // (the ring as low as this is bare earth and mud, never turf)
        for (int x = 5; x < 60; x++) {
            for (int z = 5; z < 60; z++) {
                if (cutToTurf(helper, x, z)) {
                    cut.add(new BlockPos(x, 0, z));
                }
            }
        }
        helper.assertFalse(cut.isEmpty(), "the pan cut no slope past its ring, the test proves nothing");
        BlockPos foot = cut.get(cut.size() / 2), at = helper.absolutePos(foot);
        int clear = 3;                                           // (OxbowFeature.TREE_CLEAR)
        layPanInHollow(helper, (x, z) -> Math.abs(x - at.getX()) <= clear && Math.abs(z - at.getZ()) <= clear);
        for (int x = foot.getX() - clear; x <= foot.getX() + clear; x++) {
            for (int z = foot.getZ() - clear; z <= foot.getZ() + clear; z++) {
                for (int y = 1; y <= HOLLOW_LAND + 3; y++) {
                    BlockState here = helper.getBlockState(new BlockPos(x, y, z));
                    helper.assertTrue(here.is(hollowGround(x, y, z)), "the pan changed the ground by a planned tree's foot at "
                            + foot.toShortString() + ": " + here + " at " + x + "," + y + "," + z);
                }
            }
        }
        int elsewhere = 0, left = 0;
        for (BlockPos c : cut) {
            if (Math.abs(c.getX() - foot.getX()) > clear || Math.abs(c.getZ() - foot.getZ()) > clear) {
                elsewhere++;
                left += helper.getBlockState(new BlockPos(c.getX(), HOLLOW + 2, c.getZ())).isAir() ? 0 : 1;
            }
        }
        helper.assertTrue(elsewhere >= 10 && left == 0, "the rest of the slope was not cut as before: " + left + " of " + elsewhere + " columns left");
        helper.succeed();
    }

    /** The hollow's bottom (the pan's water stands there) and the land round it, 3 over it. */
    private static final int HOLLOW = 6, HOLLOW_LAND = HOLLOW + 3;

    /** The ground of {@link #layPanInHollow}: grass on dirt, a hollow 4 blocks round the arena's middle. */
    private static Block hollowGround(int x, int y, int z) {
        int top = (x - 32) * (x - 32) + (z - 32) * (z - 32) <= 16 ? HOLLOW : HOLLOW_LAND;
        return y < top ? Blocks.DIRT : y == top ? Blocks.GRASS_BLOCK : Blocks.AIR;
    }

    /** Whether this column of the hollow's land was cut two blocks down, to a block over the water, and has turf on it. */
    private static boolean cutToTurf(GameTestHelper helper, int x, int z) {
        return com.antcolonies.savanna.block.ground.Turf.is(helper.getBlockState(new BlockPos(x, HOLLOW + 1, z)))
                && helper.getBlockState(new BlockPos(x, HOLLOW + 2, z)).isAir();
    }

    /** Makes the hollow's ground anew over the whole arena and lays a small pan in it, always the same one but for what it keeps off. */
    private static void layPanInHollow(GameTestHelper helper, OxbowFeature.Keepout keepout) {
        for (int x = 1; x < 64; x++) {
            for (int z = 1; z < 64; z++) {
                for (int y = 1; y <= HOLLOW_LAND + 3; y++) {
                    helper.setBlock(x, y, z, hollowGround(x, y, z));
                }
            }
        }
        BlockPos a = helper.absolutePos(new BlockPos(1, 0, 1)), b = helper.absolutePos(new BlockPos(63, 0, 63)), mid = helper.absolutePos(new BlockPos(32, HOLLOW, 32));
        int[] bounds = {Math.min(a.getX(), b.getX()), Math.min(a.getZ(), b.getZ()), Math.max(a.getX(), b.getX()), Math.max(a.getZ(), b.getZ())};
        PanFeature.Laid laid = PanFeature.lay(helper.getLevel(), RandomSource.create(2238), mid.getX(), mid.getZ(), bounds, a.getY(), mid.getY() + 7,
                PanFeature.ACROSS_MIN, com.antcolonies.savanna.block.SavannaMudBlock.Tone.GOLDEN, keepout);
        helper.assertTrue(laid != null, "no pan in the hollow: " + PanFeature.lastWhy());
    }

    /**
     * Trim, don't refuse (the user, 2026-11-22, "it's okay if it's on a step or if it's misshapen"): on a plain with a
     * tree trunk every 8 blocks and a hill 5 high at one end, an oxbow beside the river and a pan on the open land are both
     * laid, the water going round the trunks (each left standing, dry at its foot) and stopping at the hill, most of each
     * kept, and nothing spills.
     */
    @GameTest(template = "arena", timeoutTicks = 100, batch = "savanna_pans")
    public static void oxbowsAndPansGoRoundWhatIsInTheirWay(GameTestHelper helper) {
        var level = helper.getLevel();
        int plain = 6, water = plain - 1, edge = 55;
        for (int x = 1; x < 64; x++) {
            for (int z = 1; z < 64; z++) {
                boolean river = z > edge;
                int top = x >= 58 ? plain + 5 : plain;                                   // a hill at the east end
                for (int y = 1; y <= top + 4; y++) {
                    Block b = river && y >= water - 2 ? (y <= water ? Blocks.WATER : Blocks.AIR) : y < top ? Blocks.DIRT : y == top ? Blocks.GRASS_BLOCK : Blocks.AIR;
                    helper.setBlock(x, y, z, b);
                }
                if (!river && x % 8 == 4 && z % 8 == 4 && x < 58) {
                    for (int y = top + 1; y <= top + 3; y++) {
                        helper.setBlock(x, y, z, Blocks.OAK_LOG);                         // a tree trunk
                    }
                }
            }
        }
        BlockPos a = helper.absolutePos(new BlockPos(1, water, 1)), b = helper.absolutePos(new BlockPos(63, water, 63));
        int[] bounds = {Math.min(a.getX(), b.getX()), Math.min(a.getZ(), b.getZ()), Math.max(a.getX(), b.getX()), Math.max(a.getZ(), b.getZ())};
        RandomSource random = RandomSource.create(5);
        OxbowFeature.Laid oxbow = null;
        for (int t = 0; t < 24 && oxbow == null; t++) {
            oxbow = OxbowFeature.lay(level, random, bounds, a.getY(), 24, OxbowFeature.Age.FRESH, OxbowFeature.Keepout.NONE);
        }
        helper.assertTrue(oxbow != null, "no oxbow round the trunks");
        // the pan on the land the oxbow left, away from the river
        PanFeature.Laid pan = null;
        for (int t = 0; t < 24 && pan == null; t++) {
            BlockPos at = helper.absolutePos(new BlockPos(16 + random.nextInt(30), plain, 14 + random.nextInt(8)));
            int[] panBounds = {Math.max(bounds[0], at.getX() - 24), Math.max(bounds[1], at.getZ() - 24), Math.min(bounds[2], at.getX() + 23),
                    Math.min(bounds[3], at.getZ() + 23)};
            pan = PanFeature.lay(level, random, at.getX(), at.getZ(), panBounds, a.getY(), at.getY() + 8, 20,
                    com.antcolonies.savanna.block.SavannaMudBlock.Tone.RED, OxbowFeature.Keepout.NONE);
        }
        int trunks = 0, wetFeet = 0, sources = 0;
        for (int x = 1; x < 64; x++) {
            for (int z = 1; z <= edge; z++) {
                if (x % 8 == 4 && z % 8 == 4 && x < 58) {
                    trunks += helper.getBlockState(new BlockPos(x, plain + 2, z)).is(Blocks.OAK_LOG) ? 1 : 0;
                    wetFeet += helper.getBlockState(new BlockPos(x, plain, z)).getFluidState().isEmpty() ? 0 : 1;
                }
                for (int y = 1; y <= plain + 6; y++) {
                    sources += helper.getBlockState(new BlockPos(x, y, z)).getFluidState().isSource() ? 1 : 0;
                }
            }
        }
        String report = String.format("oxbow %s; pan %s; %d trunks standing, %d with water at their foot, %d water blocks", oxbow, pan, trunks, wetFeet, sources);
        SavannaMod.LOGGER.info("[trim] {}", report);
        helper.assertTrue(pan != null, "no pan round the trunks: " + PanFeature.lastWhy() + "; " + report);
        helper.assertTrue(oxbow.kept() < 100 || pan.kept() < 100, "nothing was in the way (the test's trunks missed both): " + report);
        helper.assertTrue(oxbow.kept() >= 60 && pan.kept() >= 60, "kept less than the most: " + report);
        helper.assertTrue(trunks == 49 && wetFeet == 0, "a trunk was taken or stands in water: " + report);
        int before = sources;
        helper.runAfterDelay(60, () -> {
            int still = 0, flowing = 0;
            for (int x = 1; x < 64; x++) {
                for (int z = 1; z <= edge; z++) {
                    for (int y = 1; y <= plain + 6; y++) {
                        var f = helper.getBlockState(new BlockPos(x, y, z)).getFluidState();
                        still += f.isSource() ? 1 : 0;
                        flowing += !f.isEmpty() && !f.isSource() ? 1 : 0;
                    }
                }
            }
            helper.assertTrue(flowing == 0 && still == before, "spilled: " + flowing + " flowing, " + still + " of " + before + " still");
            helper.succeed();
        });
    }

    private static int poolWater(GameTestHelper helper, int plain) {
        int n = 0;
        for (int x = 1; x < 64; x++) {
            for (int z = 1; z < 36; z++) {
                n += helper.getBlockState(new BlockPos(x, plain, z)).getFluidState().isSource() ? 1 : 0;
            }
        }
        return n;
    }

    static final long[] GROUND_SEEDS = {SEEDS[0], SEEDS[1], SEEDS[2]};
    static final int GROUND_SPOTS = 200;
    /** The top of the sea: ground at or below it is under water. */
    static final int SEA_TOP = 62;
    /** A hillside: a climb of 3 or more over 8 blocks (about 1 in 2.7, 20 degrees). */
    static final int STEEP_CLIMB = 3;
    /** Rugged: 16 or more blocks between the highest and lowest of 64 blocks of ground. */
    static final int RUGGED_RELIEF = 16;
    /**
     * The most savanna allowed on a hillside or rugged (flat savannas, 2026-11-07; measured on 3 seeds, 600 spots): Minecraft's
     * own savanna land was 40 percent hillside and 61 percent rugged, the flat savannas 21 and 20 (what is left is mostly
     * river banks and coasts). The limits fail the old land by far and leave the new room for chance.
     */
    static final double STEEP_MOST = 0.30, RUGGED_MOST = 0.30;
    /**
     * Caves and pits: how deep under the ground is looked at, and the most spots allowed one (the user, 2026-11-07: no
     * dips, ravines or caves in the savanna). The edges of the climate mask may keep a few. 8 blocks, not 16 (BUGS 181):
     * what is left under the plain is Minecraft's deep cheese caves (big round caverns), whose roofs lie 14 to 16 blocks
     * under the grass, below the sea, closed over by solid ground; they only begin where the ground's noise is deep enough
     * (about 13 blocks down on the flat plain), so they cannot come up to the grass. A dip, pit or cave a player would see
     * from the savanna, or meet in a shallow dig, starts within 8. The deeper roofs are counted in the report, not limited.
     */
    static final int HOLLOW_DEPTH = 8;
    static final double HOLLOW_MOST = 0.01;
    /** How far down the report looks for a closed cave's roof (counted only). */
    static final int DEEP_CAVE_LOOK = 16;

    private static double share(List<Integer> values, int atLeast) {
        return values.isEmpty() ? 0 : values.stream().filter(v -> v >= atLeast).count() / (double) values.size();
    }

    private static int middle(List<Integer> values, double at) {
        if (values.isEmpty()) {
            return -1;
        }
        List<Integer> sorted = new ArrayList<>(values);
        sorted.sort(Integer::compare);
        return sorted.get(Math.min(sorted.size() - 1, (int) (at * sorted.size())));
    }

    private static String groundLine(List<Integer> climbs, List<Integer> reliefs) {
        return String.format("%d spots; climb over 8 blocks: median %d, 90%% at most %d, %.0f%% hillside (%d+); relief over 64 blocks: median %d, 90%% at most %d, %.0f%% rugged (%d+)",
                climbs.size(), middle(climbs, 0.5), middle(climbs, 0.9), 100 * share(climbs, STEEP_CLIMB), STEEP_CLIMB,
                middle(reliefs, 0.5), middle(reliefs, 0.9), 100 * share(reliefs, RUGGED_RELIEF), RUGGED_RELIEF);
    }

    /** A hill-shaded picture of the ground, 1,024 blocks square round a spot, a pixel every 4 blocks. */
    private static void drawGround(java.nio.file.Path file, BiomeMaps.Ground ground, BlockPos middle) throws java.io.IOException {
        int side = 256, step = 4;
        int[][] h = new int[side][side];
        for (int i = 0; i < side; i++) {
            for (int j = 0; j < side; j++) {
                h[i][j] = ground.height(middle.getX() + (i - side / 2) * step, middle.getZ() + (j - side / 2) * step);
            }
        }
        java.awt.image.BufferedImage image = new java.awt.image.BufferedImage(side, side, java.awt.image.BufferedImage.TYPE_INT_RGB);
        for (int i = 0; i < side; i++) {
            for (int j = 0; j < side; j++) {
                int here = h[i][j];
                if (here <= SEA_TOP) {
                    image.setRGB(i, j, 0x2f5fa8);
                    continue;
                }
                int west = h[Math.max(0, i - 1)][j], north = h[i][Math.max(0, j - 1)];
                double light = Math.max(0.35, Math.min(1.25, 0.85 + 0.09 * (west - here) + 0.09 * (north - here)));
                boolean contour = (here / 5) != (west / 5) || (here / 5) != (north / 5);
                double l = contour ? light * 0.8 : light;
                int r = (int) Math.min(255, 0xc8 * l), g = (int) Math.min(255, 0xae * l), b = (int) Math.min(255, 0x5a * l);
                image.setRGB(i, j, (r << 16) | (g << 8) | b);
            }
        }
        for (int x = 8; x < 8 + 100 / step; x++) { // a 100-block scale bar
            image.setRGB(x, side - 8, 0);
            image.setRGB(x, side - 9, 0);
        }
        java.nio.file.Files.createDirectories(file.getParent());
        javax.imageio.ImageIO.write(image, "png", file.toFile());
    }

    /**
     * Tuning (only when named: {@code ANTCOLONIES_TESTS=stresssavannashapes}): pretend layouts for several region shares and
     * table shapes, measured on the same seeds, to pick {@link SavannaRegion#WEIGHT} and {@link SavannaRegion#SHAPE}.
     * The share is ours of all zones: vanilla's weight is 10, so weight 30 alone is 0.75; Biomes O' Plenty's regions
     * (about 20 more) bring it to about 0.5.
     */
    @GameTest(template = "arena", timeoutTicks = 100, batch = "savanna_maps")
    public static void stressSavannaShapes(GameTestHelper helper) {
        var registries = helper.getLevel().registryAccess();
        double[] shares = {0.5, 0.67, 0.75, 0.86, 1.0};
        List<SavannaRegion.Shape> shapes = List.of(SavannaRegion.Shape.VANILLA, new SavannaRegion.Shape(0.2F, 0.55F, 0.1F),
                new SavannaRegion.Shape(0.1F, 0.6F, 0.15F), new SavannaRegion.Shape(0.05F, 0.6F, 0.3F), new SavannaRegion.Shape(0.15F, 0.6F, 0.2F),
                new SavannaRegion.Shape(0.0F, 0.65F, 0.3F));
        List<Pair<Long, Climate.TargetPoint[]>> climates = new ArrayList<>();
        for (long seed : SEEDS) {
            climates.add(Pair.of(seed, BiomeMaps.climates(BiomeMaps.sampler(registries, seed))));
        }
        StringBuilder out = new StringBuilder("\nshare  shape(warmFrom,warmTo,dryTo)  typical/seed  biggest  bigOnes  spacing  coverage  desert-typical");
        for (SavannaRegion.Shape shape : shapes) {
            for (double share : shares) {
                List<Integer> typical = new ArrayList<>();
                List<Integer> desertTypical = new ArrayList<>();
                int biggest = 0, big = 0;
                double coverage = 0;
                long land = 0;
                for (Pair<Long, Climate.TargetPoint[]> c : climates) {
                    byte[] map = BiomeMaps.pretendMap(registries, c.getFirst(), c.getSecond(), share, shape);
                    BiomeMaps.Patches p = BiomeMaps.patches(map, BiomeMaps.SAVANNA);
                    typical.add(p.typical());
                    desertTypical.add(BiomeMaps.patches(map, BiomeMaps.DESERT).typical());
                    biggest = Math.max(biggest, p.biggest());
                    big += p.bigOnes();
                    coverage += p.coverage();
                    for (byte b : map) {
                        if (b != BiomeMaps.OCEAN) {
                            land++;
                        }
                    }
                }
                int spacing = big == 0 ? -1 : (int) Math.sqrt(land * (double) BiomeMaps.STEP * BiomeMaps.STEP / big);
                out.append(String.format("%n%.2f  (%.2f,%.2f,%.2f)  %s  %d  %d  %d  %.1f%%  %s", share, shape.warmFrom(), shape.warmTo(),
                        shape.dryTo(), typical, biggest, big, spacing, 100 * coverage / climates.size(), desertTypical));
            }
        }
        SavannaMod.LOGGER.info("[biome maps] tuning:{}", out);
        // pictures of a few, for the eye
        try {
            long seed = SEEDS[0];
            Climate.TargetPoint[] c = climates.get(0).getSecond();
            BiomeMaps.draw(FMLPaths.GAMEDIR.get().resolve("biome-maps").resolve("tuning_seed_" + seed + ".png"),
                    BiomeMaps.pretendMap(registries, seed, c, 0, SavannaRegion.Shape.VANILLA),
                    BiomeMaps.pretendMap(registries, seed, c, 0.75, new SavannaRegion.Shape(0.1F, 0.6F, 0.15F)),
                    BiomeMaps.pretendMap(registries, seed, c, 0.75, new SavannaRegion.Shape(0.05F, 0.6F, 0.3F)));
        } catch (java.io.IOException e) {
            throw new GameTestAssertException("could not draw: " + e);
        }
        helper.succeed();
    }

    /**
     * The drylands' tuning dump (only when named, {@code ANTCOLONIES_TESTS==stressDrylandsClimateDump};
     * {@code docs/plans/dry-savanna.md}, step 1): for every map seed the climate at every cell of the biome map and, for a
     * row of table shapes, which biome the cell is, written to {@code biome-maps/drylands_seed_<seed>.bin} so the split of
     * a savanna into woodland, open woodland and dry savanna can be tuned offline in seconds
     * ({@code tools/drylands/tune.js}). The file: an int side, an int step, an int count of shapes, each shape's three
     * floats; then five float arrays (temperature, humidity, continentalness, erosion, weirdness), then one byte array a
     * shape: 1 savanna, 2 savanna plateau, 3 windswept savanna, 4 floodplain, 5 savanna river, 6 open woodland, 7 dry
     * savanna, else 16 + the map's kind.
     *
     * <p>Since the rivers end in the dry savanna (2026-12-12) the weirdness written is the land's own, already moved, and
     * the biomes are the game's: the tuner reads such a dump with {@code ends <shape> built=1}. Its rules that end the
     * rivers themselves ({@code ends}, {@code split}) need a dump from before (the tests at commit {@code 69e0f3c5}).
     */
    @GameTest(template = "arena", timeoutTicks = 100, batch = "savanna_maps")
    public static void stressDrylandsClimateDump(GameTestHelper helper) {
        var registries = helper.getLevel().registryAccess();
        var biomes = registries.registryOrThrow(Registries.BIOME);
        List<SavannaRegion.Shape> shapes = new ArrayList<>();
        shapes.add(SavannaRegion.SHAPE);
        for (float warmFrom : new float[] {0.05F, 0F, -0.05F}) {
            for (float warmTo : new float[] {0.6F, 0.65F}) {
                for (float dryTo : new float[] {0.3F, 0.35F, 0.4F, 0.45F}) {
                    SavannaRegion.Shape shape = new SavannaRegion.Shape(warmFrom, warmTo, dryTo);
                    if (!shape.equals(SavannaRegion.SHAPE)) {
                        shapes.add(shape);
                    }
                }
            }
        }
        int cells = BiomeMaps.SIDE * BiomeMaps.SIDE;
        try {
            for (long seed : SEEDS) {
                Climate.TargetPoint[] climates = BiomeMaps.climates(BiomeMaps.sampler(registries, seed));
                java.nio.file.Path file = FMLPaths.GAMEDIR.get().resolve("biome-maps").resolve("drylands_seed_" + seed + ".bin");
                java.nio.file.Files.createDirectories(file.getParent());
                try (var out = new java.io.DataOutputStream(new java.io.BufferedOutputStream(java.nio.file.Files.newOutputStream(file)))) {
                    out.writeInt(BiomeMaps.SIDE);
                    out.writeInt(BiomeMaps.STEP);
                    out.writeInt(shapes.size());
                    for (SavannaRegion.Shape shape : shapes) {
                        out.writeFloat(shape.warmFrom());
                        out.writeFloat(shape.warmTo());
                        out.writeFloat(shape.dryTo());
                    }
                    for (int part = 0; part < 5; part++) {
                        for (int c = 0; c < cells; c++) {
                            Climate.TargetPoint t = climates[c];
                            long v = part == 0 ? t.temperature() : part == 1 ? t.humidity() : part == 2 ? t.continentalness()
                                    : part == 3 ? t.erosion() : t.weirdness();
                            out.writeFloat(Climate.unquantizeCoord(v));
                        }
                    }
                    for (SavannaRegion.Shape shape : shapes) {
                        Climate.ParameterList<net.minecraft.core.Holder<net.minecraft.world.level.biome.Biome>> table = new Climate.ParameterList<>(
                                SavannaRegion.table(shape).stream()
                                        .map(p -> p.mapSecond(key -> (net.minecraft.core.Holder<net.minecraft.world.level.biome.Biome>) biomes.getHolderOrThrow(key)))
                                        .toList());
                        byte[] codes = new byte[cells];
                        for (int c = 0; c < cells; c++) {
                            var biome = table.findValue(climates[c]);
                            codes[c] = biome.is(net.minecraft.world.level.biome.Biomes.SAVANNA) ? 1
                                    : biome.is(net.minecraft.world.level.biome.Biomes.SAVANNA_PLATEAU) ? 2
                                    : biome.is(net.minecraft.world.level.biome.Biomes.WINDSWEPT_SAVANNA) ? 3
                                    : biome.is(SavannaRegion.SAVANNA_FLOODPLAIN) ? 4
                                    : biome.is(SavannaRegion.SAVANNA_RIVER) ? 5
                                    : biome.is(com.antcolonies.savanna.worldgen.Drylands.OPEN_WOODLAND) ? 6
                                    : biome.is(com.antcolonies.savanna.worldgen.Drylands.DRY_SAVANNA) ? 7
                                    : biome.is(com.antcolonies.savanna.worldgen.Drylands.DEADWOOD_FLATS) ? 8
                                    : biome.is(com.antcolonies.savanna.worldgen.Drylands.RED_THORNVELD) ? 9
                                    : biome.is(com.antcolonies.savanna.worldgen.Drylands.ROCKY_STEPPE) ? 10 : (byte) (16 + BiomeMaps.kind(biome));
                        }
                        out.write(codes);
                    }
                }
                SavannaMod.LOGGER.info("[biome maps] drylands dump: {}", file);
            }
        } catch (java.io.IOException e) {
            throw new GameTestAssertException("could not write the drylands dump: " + e);
        }
        helper.succeed();
    }

    /** The sea beside a savanna: ocean cells with savanna within this many map cells (32 blocks each), and far: none within this many. */
    static final int SEA_NEAR_CELLS = 4, SEA_FAR_CELLS = 12;
    /** How many ocean cells of each kind are read a seed. */
    static final int SEA_SPOTS = 400;

    /**
     * BUGS 616 (the user's report 2026-12-08, "sea structures also spawn on the edges of the savannah with drowned"): the
     * savanna's shaping of the land (the lift and the floodplain's pull, {@code tools/flat_savannas/flat_offset.py}) is
     * masked by the climate alone, and it reached out over the warm sea beside a savanna, pulling its floor up to the
     * floodplain a block over the water: wide flats of dry "lukewarm ocean" land, with ocean ruins on the grass and the
     * drowned walking out of the water onto them. Read from the noise on {@link #GROUND_SEEDS}: ocean within 128 blocks of
     * a savanna is dry ground no more often than ocean far from any savanna (where the land is Minecraft's own), give or
     * take 2 in 100.
     */
    @GameTest(template = "arena", timeoutTicks = 400, batch = "savanna_maps")
    public static void theSeaBesideASavannaStaysSea(GameTestHelper helper) {
        var registries = helper.getLevel().registryAccess();
        int side = BiomeMaps.SIDE;
        long nearDry = 0, nearAll = 0, farDry = 0, farAll = 0;
        StringBuilder report = new StringBuilder();
        for (long seed : GROUND_SEEDS) {
            Climate.Sampler sampler = BiomeMaps.sampler(registries, seed);
            MultiNoiseBiomeSource source = BiomeMaps.bigSavannaSource(registries, seed);
            BiomeMaps.Ground ground = BiomeMaps.ground(registries, source, seed, helper.getLevel());
            byte[] map = BiomeMaps.map(source, sampler);
            List<Integer> cells = new ArrayList<>();
            for (int c = 0; c < map.length; c++) {
                cells.add(c);
            }
            java.util.Collections.shuffle(cells, new java.util.Random(seed));
            int near = 0, far = 0, nearWet = 0, farWet = 0;
            for (int c : cells) {
                if (near >= SEA_SPOTS && far >= SEA_SPOTS) {
                    break;
                }
                if (map[c] != BiomeMaps.OCEAN) {
                    continue;
                }
                int i = c / side, j = c % side;
                int savannaAt = Integer.MAX_VALUE; // (cells to the nearest savanna, by the square ring, up to SEA_FAR_CELLS)
                for (int r = 1; r <= SEA_FAR_CELLS && savannaAt == Integer.MAX_VALUE; r++) {
                    for (int di = -r; di <= r && savannaAt == Integer.MAX_VALUE; di++) {
                        for (int dj = -r; dj <= r; dj++) {
                            if (Math.max(Math.abs(di), Math.abs(dj)) != r) {
                                continue;
                            }
                            int a = i + di, b = j + dj;
                            if (a >= 0 && b >= 0 && a < side && b < side && map[a * side + b] == BiomeMaps.SAVANNA) {
                                savannaAt = r;
                                break;
                            }
                        }
                    }
                }
                boolean isNear = savannaAt <= SEA_NEAR_CELLS;
                boolean isFar = savannaAt == Integer.MAX_VALUE;
                if (isNear ? near >= SEA_SPOTS : !isFar || far >= SEA_SPOTS) {
                    continue;
                }
                int x = -BiomeMaps.HALF + i * BiomeMaps.STEP, z = -BiomeMaps.HALF + j * BiomeMaps.STEP;
                boolean dry = ground.height(x, z) > SEA_TOP + 1; // (the ground's first free cell over the water's top)
                if (isNear) {
                    near++;
                    nearDry += dry ? 1 : 0;
                    nearWet += dry ? 0 : 1;
                } else {
                    far++;
                    farDry += dry ? 1 : 0;
                    farWet += dry ? 0 : 1;
                }
            }
            nearAll += near;
            farAll += far;
            report.append(String.format("%n  seed %d: ocean beside a savanna %d of %d dry; far from any %d of %d dry", seed, near - nearWet, near,
                    far - farWet, far));
        }
        double nearShare = nearAll == 0 ? 0 : nearDry / (double) nearAll;
        double farShare = farAll == 0 ? 0 : farDry / (double) farAll;
        SavannaMod.LOGGER.info("[biome maps] the sea beside savannas: {} of {} dry ({}%), far from savannas {} of {} ({}%){}", nearDry, nearAll,
                Math.round(nearShare * 1000) / 10.0, farDry, farAll, Math.round(farShare * 1000) / 10.0, report);
        helper.assertTrue(nearAll >= SEA_SPOTS && farAll >= SEA_SPOTS, "too few ocean cells read: " + nearAll + " beside, " + farAll + " far" + report);
        helper.assertTrue(nearShare <= farShare + 0.02, String.format("the sea beside a savanna is dry ground at %.1f%% of its spots, far from"
                + " savannas %.1f%%: the savanna's shaping lifts the sea%s", 100 * nearShare, 100 * farShare, report));
        helper.succeed();
    }

    /**
     * The drylands' map (2026-12-12, {@code docs/plans/dry-savanna.md}, "Step 1, as built"; target 60 dry, 30 woodland,
     * 10 river and floodplain). The bands the four maps must land in (my picks, a little wider than the measure: dry
     * 60.5 percent of a savanna with its rivers, woodland with open woodland 25.9, river and floodplain 13.4).
     */
    static final double[] DRY_SHARE = {0.52, 0.68}, WOODLAND_SHARE = {0.18, 0.36}, WATERS_SHARE = {0.07, 0.19};
    /** The deadwood flats' share of that dry savanna ({@code docs/plans/deadwood-flats.md}: 14 percent, Neon asked for 12 to 15). */
    static final double[] FLATS_SHARE = {0.10, 0.18};
    /** The rocky steppe's share of it ({@code docs/plans/rocky-steppe.md}: 13 percent). */
    static final double[] STEPPE_SHARE = {0.08, 0.18};
    /**
     * Spots read a seed on the land: old river lines deep in the dry savanna, as many spots of the same land that never
     * were a valley (weirdness {@link #NEVER_VALLEY} from zero, to compare: the sea's edge and low coast are under water
     * on any land), and cells of the river's biome.
     */
    static final int DRY_LINE_SPOTS = 150, RIVER_SPOTS = 150;
    static final double[] NEVER_VALLEY = {0.38, 0.62};
    /** How much more of the old river lines may be under water than of the land beside them (a share of the spots). */
    static final double LINE_WET_OVER = 0.02;
    /** Just inside the shore (continentalness; the land's shore mask is whole from -0.17, {@code flat_offset.py}). */
    static final double SHORE_INSIDE = -0.16;
    /** An old river line: Minecraft's own weirdness this near zero (a river's middle is zero; its narrowest half 0.05). */
    static final double OLD_LINE = 0.03;
    /** The least of the river biome's cells that must be under water (the rest: banks, bars, the last shallow reach). */
    static final double RIVER_WET_LEAST = 0.75;

    /**
     * The dry savanna is the bigger half of a savanna and its rivers end: on the four maps the savanna's land is split
     * into dry savanna (the deadwood flats, its bare heart, counted in it and by themselves), open woodland and woodland
     * in the agreed shares; the flats' depth number is over 0 in their biome and under 0 outside it; no river or floodplain biome lies where the
     * humidity says the rivers are gone; where a river ran through what is now deep dry savanna the ground is dry land
     * (no dip left, and under water no more often than the dry savanna that never was a valley: its low coast); and the river's biome still lies on water where rivers remain (the water and its biome
     * are cut by one noise, {@link com.antcolonies.savanna.worldgen.Drylands.RiversEnd}).
     */
    @GameTest(template = "arena", timeoutTicks = 400, batch = "savanna_maps")
    public static void theDrySavannaIsTheBiggerHalfAndItsRiversEnd(GameTestHelper helper) {
        var registries = helper.getLevel().registryAccess();
        int side = BiomeMaps.SIDE, qy = net.minecraft.core.QuartPos.fromBlock(SavannaSpawn.SAMPLE_Y);
        long[] all = new long[6]; // river, floodplain, woodland, open woodland, dry savanna, high ground
        long[] edge = new long[2]; // at the savanna's two temperature edges: river and floodplain cells, land cells
        long flats = 0, flatsHere = 0, flatsDeep = 0, flatsDisagree = 0, steppe = 0, steppeDisagree = 0;
        long[] byDryness = new long[21]; // the dry savanna's cells by their dryness number, in steps of 0.05 (what the ground and the grass read)
        long wrongRivers = 0, lineSpots = 0, lineWet = 0, lineLow = 0, riverSpots = 0, riverWet = 0, besideSpots = 0, besideWet = 0;
        StringBuilder report = new StringBuilder();
        for (long seed : SEEDS) {
            Climate.Sampler sampler = BiomeMaps.sampler(registries, seed);
            MultiNoiseBiomeSource source = BiomeMaps.bigSavannaSource(registries, seed);
            BiomeMaps.Ground ground = BiomeMaps.ground(registries, source, seed, helper.getLevel());
            var raw = com.antcolonies.savanna.worldgen.Drylands.rawWeirdness(sampler.weirdness());
            helper.assertTrue(raw != sampler.weirdness(), "the world's weirdness is not the rivers-end function: the rivers cannot end");
            long[] here = new long[6];
            List<Integer> oldLines = new ArrayList<>(), rivers = new ArrayList<>(), never = new ArrayList<>();
            for (int c = 0; c < side * side; c++) {
                int x = -BiomeMaps.HALF + (c / side) * BiomeMaps.STEP, z = -BiomeMaps.HALF + (c % side) * BiomeMaps.STEP;
                var biome = source.getNoiseBiome(net.minecraft.core.QuartPos.fromBlock(x), qy, net.minecraft.core.QuartPos.fromBlock(z), sampler);
                int kind = biome.is(SavannaRegion.SAVANNA_RIVER) ? 0 : biome.is(SavannaRegion.SAVANNA_FLOODPLAIN) ? 1
                        : biome.is(net.minecraft.world.level.biome.Biomes.SAVANNA) ? 2
                        : biome.is(com.antcolonies.savanna.worldgen.Drylands.OPEN_WOODLAND) ? 3
                        : biome.is(com.antcolonies.savanna.worldgen.Drylands.DRYLANDS) ? 4
                        : biome.is(BiomeTags.IS_SAVANNA) ? 5 : -1;
                if (kind < 0) {
                    continue;
                }
                here[kind]++;
                var spot = new net.minecraft.world.level.levelgen.DensityFunction.SinglePointContext(x, 0, z);
                double humidity = sampler.humidity().compute(spot);
                if (kind == 4) {
                    boolean bare = biome.is(com.antcolonies.savanna.worldgen.Drylands.DEADWOOD_FLATS);
                    double into = com.antcolonies.savanna.worldgen.Drylands.intoFlats(sampler, x, z);
                    flatsHere += bare ? 1 : 0;
                    flatsDeep += bare && into >= com.antcolonies.savanna.worldgen.DryGround.FADE ? 1 : 0;
                    // (a block or two either way: the biomes read the climate in whole ten-thousandths)
                    flatsDisagree += bare ? into < -2 ? 1 : 0 : into > 2 ? 1 : 0;
                    boolean stony = biome.is(com.antcolonies.savanna.worldgen.Drylands.ROCKY_STEPPE);
                    double inSteppe = com.antcolonies.savanna.worldgen.Drylands.intoSteppe(sampler, x, z);
                    steppe += stony ? 1 : 0;
                    steppeDisagree += stony ? inSteppe < -2 ? 1 : 0 : inSteppe > 2 ? 1 : 0;
                    byDryness[(int) (20 * com.antcolonies.savanna.worldgen.Drylands.dryness(humidity))]++;
                }
                // (well inside the savanna: at its two temperature edges the rivers come in whole and end a little way in,
                // and at the sea's edge, where the sea keeps Minecraft's own weirdness, an ended river leaves its mouth)
                double temperature = sampler.temperature().compute(spot);
                boolean inside = temperature > SavannaRegion.SHAPE.warmFrom() + com.antcolonies.savanna.worldgen.Drylands.EDGE + 0.01
                        && temperature < SavannaRegion.SHAPE.warmTo() - com.antcolonies.savanna.worldgen.Drylands.EDGE - 0.01
                        && sampler.continentalness().compute(spot) > SHORE_INSIDE;
                if (!inside) {
                    edge[kind <= 1 ? 0 : 1]++;
                } else if (kind <= 1 && humidity < com.antcolonies.savanna.worldgen.Drylands.RIVERS_END - 0.01) {
                    wrongRivers++;
                }
                if (kind == 0) {
                    rivers.add(c);
                } else if (kind == 4 && inside && humidity < com.antcolonies.savanna.worldgen.Drylands.RIVERS_END - 0.05) {
                    double w = Math.abs(raw.compute(spot));
                    if (w < OLD_LINE) {
                        oldLines.add(c);
                    } else if (w >= NEVER_VALLEY[0] && w <= NEVER_VALLEY[1]) {
                        never.add(c);
                    }
                }
            }
            long savanna = java.util.Arrays.stream(here).sum();
            report.append(String.format("%n  seed %d: deadwood flats %.1f%% of the dry savanna", seed, 100.0 * flatsHere / Math.max(1, here[4])));
            flats += flatsHere;
            flatsHere = 0;
            report.append(String.format("; river %.1f%%, floodplain %.1f%%, woodland %.1f%%, open woodland %.1f%%, dry savanna %.1f%%,"
                    + " high ground %.1f%%", 100.0 * here[0] / savanna, 100.0 * here[1] / savanna, 100.0 * here[2] / savanna,
                    100.0 * here[3] / savanna, 100.0 * here[4] / savanna, 100.0 * here[5] / savanna));
            for (int k = 0; k < 6; k++) {
                all[k] += here[k];
            }
            java.util.Collections.shuffle(oldLines, new java.util.Random(seed));
            java.util.Collections.shuffle(rivers, new java.util.Random(seed));
            int wet = 0, low = 0, n = Math.min(DRY_LINE_SPOTS, oldLines.size());
            for (int c : oldLines.subList(0, n)) {
                int x = -BiomeMaps.HALF + (c / side) * BiomeMaps.STEP, z = -BiomeMaps.HALF + (c % side) * BiomeMaps.STEP;
                int h = ground.height(x, z);
                wet += h <= SEA_TOP + 1 ? 1 : 0;
                // no dip left: the old line no lower than the ground 96 blocks to either side, give or take the small lumps
                int beside = Math.min(Math.min(ground.height(x + 96, z), ground.height(x - 96, z)), Math.min(ground.height(x, z + 96), ground.height(x, z - 96)));
                low += h < beside - 3 ? 1 : 0;
            }
            java.util.Collections.shuffle(never, new java.util.Random(seed));
            int neverWet = 0, nn = Math.min(DRY_LINE_SPOTS, never.size());
            for (int c : never.subList(0, nn)) {
                neverWet += ground.height(-BiomeMaps.HALF + (c / side) * BiomeMaps.STEP, -BiomeMaps.HALF + (c % side) * BiomeMaps.STEP) <= SEA_TOP + 1 ? 1 : 0;
            }
            besideSpots += nn;
            besideWet += neverWet;
            int under = 0, m = Math.min(RIVER_SPOTS, rivers.size());
            for (int c : rivers.subList(0, m)) {
                under += ground.height(-BiomeMaps.HALF + (c / side) * BiomeMaps.STEP, -BiomeMaps.HALF + (c % side) * BiomeMaps.STEP) <= SEA_TOP + 1 ? 1 : 0;
            }
            report.append(String.format("%n    old river lines in deep dry savanna: %d read, %d under water, %d in a dip (land that never was a valley:"
                    + " %d read, %d under water); river biome cells: %d read, %d under water", n, wet, low, nn, neverWet, m, under));
            lineSpots += n;
            lineWet += wet;
            lineLow += low;
            riverSpots += m;
            riverWet += under;
        }
        double savanna = java.util.Arrays.stream(all).sum();
        double dry = all[4] / savanna, woodland = (all[2] + all[3]) / savanna, waters = (all[0] + all[1]) / savanna;
        String line = String.format("dry savanna %.1f%% of a savanna, woodland %.1f%% (open woodland %.1f%% of it), river and floodplain %.1f%%,"
                + " high ground %.1f%%; rivers where they are gone: %d cells (at the savannas' temperature edges and the shore, %.1f%% of a savanna, %.1f%% is"
                + " river or floodplain)%s", 100 * dry, 100 * woodland, 100.0 * all[3] / savanna, 100 * waters, 100.0 * all[5] / savanna,
                wrongRivers, 100.0 * (edge[0] + edge[1]) / savanna, 100.0 * edge[0] / Math.max(1, edge[0] + edge[1]), report);
        SavannaMod.LOGGER.info("[biome maps] the drylands: {}", line);
        double bare = flats / (double) Math.max(1, all[4]);
        String flat = String.format("deadwood flats %.1f%% of the dry savanna, %.1f%% of them %.0f blocks or more inside; the depth number and the biome disagree at %d cells",
                100 * bare, 100.0 * flatsDeep / Math.max(1, flats), com.antcolonies.savanna.worldgen.DryGround.FADE, flatsDisagree);
        SavannaMod.LOGGER.info("[biome maps] {}", flat);
        helper.assertTrue(bare >= FLATS_SHARE[0] && bare <= FLATS_SHARE[1], "the flats' share is outside its band: " + flat + line);
        helper.assertTrue(flatsDisagree <= flats / 200, flat);
        double stones = steppe / (double) Math.max(1, all[4]);
        String rocky = String.format("rocky steppe %.1f%% of the dry savanna; its depth number and the biome disagree at %d of its %d cells", 100 * stones, steppeDisagree, steppe);
        SavannaMod.LOGGER.info("[biome maps] {}", rocky);
        helper.assertTrue(stones >= STEPPE_SHARE[0] && stones <= STEPPE_SHARE[1] && steppeDisagree <= steppe / 200, rocky);
        StringBuilder steps = new StringBuilder();
        for (int k = 0; k < byDryness.length; k++) {
            steps.append(byDryness[k] == 0 ? "" : String.format(" %.2f: %.1f%%", k / 20.0, 100.0 * byDryness[k] / all[4]));
        }
        SavannaMod.LOGGER.info("[biome maps] the dry savanna by its dryness number, from:{}", steps);
        helper.assertTrue(dry >= DRY_SHARE[0] && dry <= DRY_SHARE[1], "the dry savanna's share is outside its band: " + line);
        helper.assertTrue(woodland >= WOODLAND_SHARE[0] && woodland <= WOODLAND_SHARE[1], "the woodland's share is outside its band: " + line);
        helper.assertTrue(waters >= WATERS_SHARE[0] && waters <= WATERS_SHARE[1], "the rivers' share is outside its band: " + line);
        helper.assertTrue(wrongRivers == 0, "river or floodplain biome where the rivers are gone: " + line);
        helper.assertTrue(lineSpots >= DRY_LINE_SPOTS, "too few old river lines read: " + line);
        helper.assertTrue(besideSpots >= DRY_LINE_SPOTS, "too little land beside the old river lines read: " + line);
        helper.assertTrue(lineWet / (double) lineSpots <= besideWet / (double) besideSpots + LINE_WET_OVER,
                "more water where rivers ended in the dry savanna than on the land beside: " + line);
        helper.assertTrue(lineLow <= lineSpots / 20, "the ended rivers left dips in the dry savanna: " + line);
        helper.assertTrue(riverWet >= RIVER_WET_LEAST * riverSpots, "the river's biome lies on dry ground: " + line);
        helper.succeed();
    }

    /**
     * No vanilla mobs in the savanna (the user, 2026-11-21): the savanna's biomes and its own river and floodplain list no
     * Minecraft mob in any spawn group (chickens and armadillos out too since 2026-12-22, for now); plains keep their cows; no
     * savanna village grows there, no patrol comes and no pillager outpost grows (plains keep theirs).
     */
    @GameTest(template = "arena", timeoutTicks = 20)
    public static void savannaHasNoVanillaMobs(GameTestHelper helper) {
        var biomes = helper.getLevel().registryAccess().registryOrThrow(Registries.BIOME);
        StringBuilder wrong = new StringBuilder();
        for (String id : List.of("minecraft:savanna", "minecraft:savanna_plateau", "minecraft:windswept_savanna", "antcolonies:savanna_river",
                "antcolonies:savanna_floodplain", "antcolonies:dry_savanna", "antcolonies:deadwood_flats", "antcolonies:red_thornveld", "antcolonies:rocky_steppe",
                "antcolonies:open_woodland")) {
            var biome = biomes.getHolderOrThrow(net.minecraft.resources.ResourceKey.create(Registries.BIOME, net.minecraft.resources.ResourceLocation.parse(id)));
            for (net.minecraft.world.entity.MobCategory group : net.minecraft.world.entity.MobCategory.values()) {
                for (var spawn : biome.value().getMobSettings().getMobs(group).unwrap()) {
                    String kind = net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(spawn.type).toString();
                    if (kind.startsWith("minecraft:")) {
                        wrong.append(" ").append(id).append(" ").append(kind);
                    }
                }
            }
            if (biome.is(BiomeTags.HAS_VILLAGE_SAVANNA)) {
                wrong.append(" ").append(id).append(" still grows villages");
            }
            if (!biome.is(BiomeTags.WITHOUT_PATROL_SPAWNS)) {
                wrong.append(" ").append(id).append(" still gets patrols");
            }
            // BUGS 554: an outpost's pillagers were the only monster left to spawn, so they took the whole monster cap
            if (biome.is(BiomeTags.HAS_PILLAGER_OUTPOST)) {
                wrong.append(" ").append(id).append(" still grows pillager outposts");
            }
        }
        if (!biomes.getHolderOrThrow(net.minecraft.world.level.biome.Biomes.PLAINS).is(BiomeTags.HAS_PILLAGER_OUTPOST)) {
            wrong.append(" plains lost their pillager outposts (only the savanna should change)");
        }
        if (biomes.getHolderOrThrow(net.minecraft.world.level.biome.Biomes.PLAINS).value().getMobSettings().getMobs(net.minecraft.world.entity.MobCategory.CREATURE).unwrap()
                .stream().noneMatch(s -> s.type == net.minecraft.world.entity.EntityType.COW)) {
            wrong.append(" plains lost their cows (only the savanna should change)");
        }
        if (!wrong.isEmpty()) {
            throw new GameTestAssertException("vanilla mobs left in the savanna:" + wrong);
        }
        helper.succeed();
    }
}
