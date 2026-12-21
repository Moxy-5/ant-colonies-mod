package com.antcolonies.savanna.gametest;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.client.dust.LevelSteppe;
import com.antcolonies.savanna.registry.GroundBlocks;
import com.antcolonies.savanna.registry.KopjeBlocks;
import com.antcolonies.savanna.worldgen.Drylands;
import com.antcolonies.savanna.worldgen.KopjeCavernPiece;
import com.antcolonies.savanna.worldgen.kopje.KopjeCavernPlacer;
import com.antcolonies.savanna.worldgen.kopje.KopjeCavernShape;

import net.minecraft.core.BlockPos;
import net.minecraft.core.QuartPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.biome.Climate;
import net.minecraft.world.level.biome.MultiNoiseBiomeSource;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Shallow Kopje Caverns (Step 7) in live worlds: chunk-order-independent placement, open Sun-Shaft Sinkholes,
 * Rimstone Pools, Kitum Salt Galleries, {@link LevelSteppe} roof detection, and natural Rocky Steppe worldgen.
 */
@GameTestHolder(SavannaMod.MODID)
@PrefixGameTestTemplate(false)
public class KopjeCavernTests {
    private static final int GRASS = WarthogBurrowTests.GRASS;

    /**
     * Shallow Kopje Caverns (Step 7) placed chunk by chunk in two orders from their saved piece:
     * identical blocks regardless of chunk order, open Sun-Shaft Sinkhole skylight, held Rimstone Pools,
     * Kitum Salt Gallery pillars/crusts/veins/murals, and {@link LevelSteppe} cavern roof &amp; pool detection.
     */
    @GameTest(template = "arena", timeoutTicks = 400, skyAccess = true)
    public static void aKopjeCavernStandsWholeWithSkylightRimstonePoolsAndSaltGallery(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos middle = helper.absolutePos(new BlockPos(32, GRASS + 1, 32));
        int surfaceY = middle.getY() + 18;
        KopjeCavernShape.Archetype[] archetypes = KopjeCavernShape.Archetype.values();
        StringBuilder summary = new StringBuilder();

        for (int idx = 0; idx < archetypes.length; idx++) {
            KopjeCavernShape.Archetype arch = archetypes[idx];
            int seed = 104729 + idx * 17;
            int turn = idx & 3;
            int halfX = (turn & 1) == 0 ? KopjeCavernShape.SX / 2 : KopjeCavernShape.SZ / 2;
            int halfZ = (turn & 1) == 0 ? KopjeCavernShape.SZ / 2 : KopjeCavernShape.SX / 2;
            BlockPos origin = new BlockPos(middle.getX() - halfX, surfaceY, middle.getZ() - halfZ);

            KopjeCavernPiece made = new KopjeCavernPiece(arch, seed, turn, origin);
            CompoundTag saved = made.createTag(StructurePieceSerializationContext.fromLevel(level));
            KopjeCavernPiece piece = new KopjeCavernPiece(saved);
            helper.assertTrue(piece.archetype() == arch && piece.seed() == seed && piece.turn() == turn && piece.origin().equals(origin),
                    arch + ": round-trip NBT mismatch");

            BoundingBox box = KopjeCavernPlacer.box(origin, turn);
            List<Map<BlockPos, BlockState>> runs = new ArrayList<>();
            for (int order = 0; order < 2; order++) {
                for (BlockPos p : BlockPos.betweenClosed(box.minX() - 1, box.minY() - 1, box.minZ() - 1, box.maxX() + 1, surfaceY + 4, box.maxZ() + 1)) {
                    // (on a slope: the land rises 4 blocks along it, as it may where one is set, review R17-2)
                    int land = surfaceY + Math.min(4, (p.getZ() - box.minZ() + 1) / 8);
                    BlockState fill = p.getY() > land ? Blocks.AIR.defaultBlockState()
                            : p.getY() == land ? GroundBlocks.STEPPE_GRIT.get().defaultBlockState()
                            : Blocks.STONE.defaultBlockState();
                    level.setBlock(p, fill, 2 | 16);
                }
                List<int[]> chunks = new ArrayList<>();
                for (int cx = box.minX() >> 4; cx <= box.maxX() >> 4; cx++) {
                    for (int cz = box.minZ() >> 4; cz <= box.maxZ() >> 4; cz++) {
                        chunks.add(new int[] {cx, cz});
                    }
                }
                if (order == 1) {
                    java.util.Collections.reverse(chunks);
                }
                for (int[] c : chunks) {
                    BoundingBox part = new BoundingBox(c[0] << 4, level.getMinBuildHeight(), c[1] << 4, (c[0] << 4) + 15, level.getMaxBuildHeight() - 1, (c[1] << 4) + 15);
                    piece.postProcess(NewLandView.of(level, (c[0] - 1) << 4, (c[1] - 1) << 4), level.structureManager(),
                            level.getChunkSource().getGenerator(), level.random, part, new net.minecraft.world.level.ChunkPos(c[0], c[1]), origin);
                }
                Map<BlockPos, BlockState> snap = new HashMap<>();
                for (BlockPos p : BlockPos.betweenClosed(box.minX(), box.minY(), box.minZ(), box.maxX(), surfaceY + 4, box.maxZ())) {
                    snap.put(p.immutable(), level.getBlockState(p));
                }
                runs.add(snap);
            }
            for (Map.Entry<BlockPos, BlockState> e : runs.get(0).entrySet()) {
                helper.assertTrue(e.getValue() == runs.get(1).get(e.getKey()),
                        arch + ": chunk order mismatch at " + e.getKey().toShortString() + " (" + e.getValue() + " vs " + runs.get(1).get(e.getKey()) + ")");
            }

            int travertine = 0, wetTravertine = 0, waterOnWet = 0, saltPillars = 0, saltCrusts = 0, saltVeins = 0, murals = 0, seepCurtains = 0, seepCress = 0;
            for (BlockPos p : BlockPos.betweenClosed(box.minX(), box.minY(), box.minZ(), box.maxX(), surfaceY + 4, box.maxZ())) {
                BlockState s = level.getBlockState(p);
                if (s.is(KopjeBlocks.TRAVERTINE_RIMSTONE.get()) || s.is(KopjeBlocks.TRAVERTINE_RIMSTONE_SLAB.get())) travertine++;
                if (s.is(KopjeBlocks.WET_TRAVERTINE.get())) {
                    wetTravertine++;
                    if (level.getBlockState(p.above()).getFluidState().isSource()) waterOnWet++;
                }
                if (s.is(KopjeBlocks.SALT_PILLAR.get())) saltPillars++;
                if (s.is(KopjeBlocks.SALT_CRUST.get())) saltCrusts++;
                if (s.is(KopjeBlocks.SALT_VEIN.get())) saltVeins++;
                if (s.is(KopjeBlocks.ROCK_ART.get())) murals++;
                if (s.is(KopjeBlocks.CAVE_SEEP_CURTAIN.get())) seepCurtains++;
                if (s.is(KopjeBlocks.SEEP_CRESS.get())) seepCress++;
            }
            helper.assertTrue(travertine > 10 && wetTravertine > 4 && waterOnWet > 4,
                    arch + ": missing rimstone pools (travertine=" + travertine + ", wet=" + wetTravertine + ", water=" + waterOnWet + ")");
            helper.assertTrue(saltPillars > 2 && saltCrusts > 0 && saltVeins > 0 && murals >= 1,
                    arch + ": missing salt gallery/murals (pillars=" + saltPillars + ", crusts=" + saltCrusts + ", veins=" + saltVeins + ", murals=" + murals + ")");
            helper.assertTrue(seepCurtains > 0 && seepCress > 0,
                    arch + ": missing wet flora/seep curtains (curtains=" + seepCurtains + ", cress=" + seepCress + ")");

            KopjeCavernShape shape = KopjeCavernShape.generate(arch, seed);
            int openSkyCols = 0, roofCols = 0;
            LevelSteppe air = new LevelSteppe();
            air.begin(level);
            for (int gz = 0; gz < KopjeCavernShape.SZ; gz++) {
                for (int gx = 0; gx < KopjeCavernShape.SX; gx++) {
                    int wx = KopjeCavernPlacer.worldX(origin, gx, gz, turn);
                    int wz = KopjeCavernPlacer.worldZ(origin, gx, gz, turn);
                    if (shape.inShell(gx, KopjeCavernShape.SURF_Y, gz) && shape.at(gx, KopjeCavernShape.SURF_Y, gz) == KopjeCavernShape.AIR) {
                        for (BlockPos p : BlockPos.betweenClosed(wx - 1, surfaceY + 1, wz - 1, wx + 1, surfaceY + 4, wz + 1)) {
                            helper.assertTrue(!level.getBlockState(p).is(GroundBlocks.STEPPE_GRIT.get()), arch + ": the land stands over its opening at " + p.toShortString());
                        }
                    }
                    if (shape.isSkylightColumn(gx, gz)) {
                        boolean clear = true;
                        for (int wy = surfaceY; wy <= surfaceY + 4; wy++) {
                            if (level.getBlockState(new BlockPos(wx, wy, wz)).blocksMotion()) {
                                clear = false;
                                break;
                            }
                        }
                        if (clear) openSkyCols++;
                    }
                    if (air.read(wx, wz).roof()) {
                        roofCols++;
                    }
                }
            }
            helper.assertTrue(openSkyCols >= 5, arch + ": skylight not open (" + openSkyCols + " clear columns)");
            helper.assertTrue(roofCols >= 20, arch + ": LevelSteppe missed cavern roofs (" + roofCols + " roof columns)");
            summary.append(String.format("%s[sky=%d,roof=%d,pool=%d,pillars=%d,murals=%d] ", arch.name(), openSkyCols, roofCols, waterOnWet, saltPillars, murals));
        }

        for (BlockPos p : BlockPos.betweenClosed(middle.getX() - 32, middle.getY() - 2, middle.getZ() - 32, middle.getX() + 32, surfaceY + 5, middle.getZ() + 32)) {
            level.setBlock(p, (p.getY() < middle.getY() ? Blocks.DIRT : Blocks.AIR).defaultBlockState(), 2 | 16);
        }
        SavannaMod.LOGGER.info("[kopje caverns] placed cleanly: {}", summary);
        helper.succeed();
    }

    /** Shallow Kopje Caverns planned on the real survey maps: every Rocky Steppe spawns natural caverns without colliding with kopjes. */
    @GameTest(template = "arena", timeoutTicks = 800, batch = "savanna_maps")
    public static void kopjeCavernsSpawnAcrossTheRockySteppeOnTheSurveyMaps(GameTestHelper helper) {
        var level = helper.getLevel();
        var registries = level.registryAccess();
        var sets = registries.registryOrThrow(Registries.STRUCTURE_SET);
        var set = sets.get(ResourceLocation.fromNamespaceAndPath(SavannaMod.MODID, "kopje_caverns"));
        helper.assertTrue(set != null, "missing structure_set antcolonies:kopje_caverns");
        var structure = set.structures().get(0).structure().value();
        var grid = (RandomSpreadStructurePlacement) set.placement();
        int s = grid.spacing(), places = 0, stand = 0;
        Map<String, Integer> archetypes = new TreeMap<>();
        long nanos = 0, slowest = 0;
        for (long seed : SavannaWorldTests.GROUND_SEEDS) {
            Climate.Sampler sampler = BiomeMaps.sampler(registries, seed);
            MultiNoiseBiomeSource source = BiomeMaps.bigSavannaSource(registries, seed);
            BiomeMaps.Ground ground = BiomeMaps.ground(registries, source, seed, level);
            int here = 0, wide = BiomeMaps.HALF / (16 * s);
            for (int gx = -wide; gx <= wide && here < 40; gx++) {
                for (int gz = -wide; gz <= wide && here < 40; gz++) {
                    var chunk = grid.getPotentialStructureChunk(seed, gx * s, gz * s);
                    if (!source.getNoiseBiome(QuartPos.fromSection(chunk.x) + 2, QuartPos.fromBlock(com.antcolonies.savanna.worldgen.SavannaSpawn.SAMPLE_Y),
                            QuartPos.fromSection(chunk.z) + 2, sampler).is(Drylands.ROCKY_STEPPE)) {
                        continue;
                    }
                    here++;
                    var context = new Structure.GenerationContext(registries, ground.generator(), source, ground.random(), level.getStructureManager(), seed, chunk, level,
                            structure.biomes()::contains);
                    long start = System.nanoTime();
                    var stub = structure.findValidGenerationPoint(context);
                    long took = System.nanoTime() - start;
                    nanos += took;
                    slowest = Math.max(slowest, took);
                    if (stub.isEmpty()) {
                        continue;
                    }
                    stand++;
                    var piece = (KopjeCavernPiece) stub.get().getPiecesBuilder().build().pieces().get(0);
                    archetypes.merge(piece.archetype().name().toLowerCase(java.util.Locale.ROOT), 1, Integer::sum);
                }
            }
            places += here;
        }
        double km2 = places * Math.pow(16 * s, 2) / 1e6;
        double per500 = (stand / Math.max(0.01, km2)) * 0.25;
        String report = String.format("%d places in the rocky steppe (%.1f km2): %d caverns (%.1f per 500x500 steppe), archetypes=%s; %.1f ms a place, %.0f at most",
                places, km2, stand, per500, archetypes, nanos / 1e6 / Math.max(1, places), slowest / 1e6);
        SavannaMod.LOGGER.info("[biome maps] kopje caverns: {}", report);
        // (three to a whole steppe since whole steppes, step 4: HighlandTests.everySteppeHasItsWaysIn counts them steppe by steppe)
        helper.assertTrue(places >= 20 && stand >= 3, "too few kopje caverns spawned in rocky steppe: " + report);
        helper.assertTrue(archetypes.size() >= 2, "missing cavern archetype variety: " + report);
        helper.succeed();
    }
}
