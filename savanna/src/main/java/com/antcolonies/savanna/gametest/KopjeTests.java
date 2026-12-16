package com.antcolonies.savanna.gametest;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.block.ground.RockPoolBlock;
import com.antcolonies.savanna.registry.GroundBlocks;
import com.antcolonies.savanna.worldgen.DryGroundFeature;
import com.antcolonies.savanna.worldgen.Drylands;
import com.antcolonies.savanna.worldgen.KopjePiece;
import com.antcolonies.savanna.worldgen.KopjeStructure;
import com.antcolonies.savanna.worldgen.kopje.Kopje;
import com.antcolonies.savanna.worldgen.kopje.KopjePlacer;
import com.antcolonies.savanna.worldgen.kopje.KopjeShape;
import com.antcolonies.savanna.worldgen.kopje.Kopjes;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.QuartPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.biome.Climate;
import net.minecraft.world.level.biome.MultiNoiseBiomeSource;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The rocky steppe's kopjes ({@code docs/plans/rocky-steppe.md}, step 2) in a world: put up as their shape says, whole whichever chunk is made
 * first; their rain pools; and where they stand in new land. (The shapes against Neon's page and the ways up: {@code KopjeShapeTest}, {@code KopjeTest}.)
 */
@GameTestHolder(SavannaMod.MODID)
@PrefixGameTestTemplate(false)
public class KopjeTests {
    private static final int GRASS = WarthogBurrowTests.GRASS;

    /**
     * Every shape, put up chunk by chunk in two orders from its saved piece: the same blocks come out, every cell what its shape says, rock under all
     * of its foot (the ground falls a step there), its pools full and staying where they are, flat granite at its foot. How dark its dens are is
     * written down: darker than 8 by day a monster could stay in one.
     */
    @GameTest(template = "arena", timeoutTicks = 400, skyAccess = true)
    public static void aKopjeStandsWholeWhicheverChunkIsFirst(GameTestHelper helper) {
        next(helper, 0, new StringBuilder());
    }

    private static void next(GameTestHelper helper, int n, StringBuilder dark) {
        KopjeShape.Kind[] kinds = KopjeShape.Kind.values();
        if (n == kinds.length) {
            SavannaMod.LOGGER.info("[kopjes] the sky's light in the dens: {}", dark);
            helper.succeed();
            return;
        }
        ServerLevel level = helper.getLevel();
        BlockPos middle = helper.absolutePos(new BlockPos(32, GRASS + 1, 32));
        int y = middle.getY() - 1; // (the lower ground's first free height)
        Kopje.Pick pick = KopjeStructure.numbered(kinds[n], 12 + n);
        Kopje k = Kopje.of(pick);
        KopjePiece made = new KopjePiece(pick, new BlockPos(middle.getX(), y, middle.getZ()), true);
        CompoundTag saved = made.createTag(StructurePieceSerializationContext.fromLevel(level));
        KopjePiece piece = new KopjePiece(saved);
        helper.assertTrue(piece.pick().equals(pick) && piece.foot().equals(made.foot()) && piece.wet() && piece.getBoundingBox().equals(made.getBoundingBox()),
                "a kopje's piece comes back from the save as " + piece.pick() + " at " + piece.foot());
        BoundingBox box = KopjePlacer.box(k, piece.foot());
        List<Map<BlockPos, BlockState>> came = new ArrayList<>();
        for (int turn = 0; turn < 2; turn++) {
            for (BlockPos p : BlockPos.betweenClosed(box.minX() - 1, y - 9, box.minZ() - 1, box.maxX() + 1, y + k.tall + 1, box.maxZ() + 1)) {
                int top = p.getX() < middle.getX() ? y : y - 1; // half of it a block higher
                level.setBlock(p, (p.getY() > top ? Blocks.AIR : p.getY() == top ? Blocks.GRASS_BLOCK : p.getY() > y - 4 ? Blocks.DIRT : Blocks.STONE).defaultBlockState(), 2 | 16);
            }
            List<int[]> chunks = new ArrayList<>();
            for (int cx = box.minX() >> 4; cx <= box.maxX() >> 4; cx++) {
                for (int cz = box.minZ() >> 4; cz <= box.maxZ() >> 4; cz++) {
                    chunks.add(new int[] {cx, cz});
                }
            }
            if (turn == 1) {
                java.util.Collections.reverse(chunks);
            }
            for (int[] c : chunks) {
                BoundingBox part = new BoundingBox(c[0] << 4, level.getMinBuildHeight(), c[1] << 4, (c[0] << 4) + 15, level.getMaxBuildHeight() - 1, (c[1] << 4) + 15);
                piece.postProcess(NewLandView.of(level, (c[0] - 1) << 4, (c[1] - 1) << 4), level.structureManager(), level.getChunkSource().getGenerator(), level.random, part,
                        new net.minecraft.world.level.ChunkPos(c[0], c[1]), piece.foot());
            }
            Map<BlockPos, BlockState> now = new HashMap<>();
            for (BlockPos p : BlockPos.betweenClosed(box.minX(), y - 8, box.minZ(), box.maxX(), y + k.tall, box.maxZ())) {
                now.put(p.immutable(), level.getBlockState(p));
            }
            came.add(now);
        }
        for (Map.Entry<BlockPos, BlockState> e : came.get(0).entrySet()) {
            helper.assertTrue(e.getValue() == came.get(1).get(e.getKey()), kinds[n] + ": " + e.getValue() + " or " + came.get(1).get(e.getKey()) + " by which chunk is first");
        }
        Set<BlockPos> water = new HashSet<>();
        int granite = 0;
        for (int x = -k.half; x < k.half; x++) {
            for (int z = -k.half; z < k.half; z++) {
                for (int up = 0; up < k.tall; up++) {
                    BlockPos p = new BlockPos(middle.getX() + x, y + up, middle.getZ() + z);
                    BlockState there = level.getBlockState(p);
                    byte want = k.at(x, up, z);
                    if (want == KopjeShape.WATER) {
                        water.add(p);
                        helper.assertTrue(there.getFluidState().isSource() && level.getBlockState(p.below()).is(GroundBlocks.ROCK_POOL.get()), kinds[n] + ": a pool of " + there);
                    } else if (want != KopjeShape.AIR) {
                        helper.assertTrue(!there.isAir() && there.getFluidState().isEmpty() && (want != KopjeShape.FULL || there.isSolidRender(level, p)), kinds[n] + ": " + there + " for cell " + want);
                    } else if (up > 0) {
                        helper.assertTrue(there.isAir() || there.is(com.antcolonies.savanna.registry.SteppeTreeBlocks.ROCK_FIG.limb().get()), kinds[n] + ": " + there + " where its shape has air, " + up + " up");
                    }
                }
                BlockPos under = new BlockPos(middle.getX() + x, y - 1, middle.getZ() + z);
                if (k.at(x, 0, z) != KopjeShape.AIR) {
                    helper.assertTrue(level.getBlockState(under).is(Blocks.DRIPSTONE_BLOCK), kinds[n] + " stands on " + level.getBlockState(under));
                } else {
                    granite += level.getBlockState(under).is(GroundBlocks.BEDROCK_PAVEMENT.get()) || level.getBlockState(under.above()).is(GroundBlocks.BEDROCK_PAVEMENT.get()) ? 1 : 0;
                }
            }
        }
        helper.assertTrue(granite > 20, kinds[n] + ": only " + granite + " blocks of flat granite round its foot");
        for (BlockPos p : water) { // (a tick for each, as a neighbour's change gives one)
            level.scheduleTick(p, net.minecraft.world.level.material.Fluids.WATER, 1);
        }
        helper.runAfterDelay(30, () -> {
            int cells = 0, dim = 0, least = 15;
            for (int x = -k.half; x < k.half; x++) {
                for (int z = -k.half; z < k.half; z++) {
                    for (int up = 0; up < k.tall; up++) {
                        BlockPos p = new BlockPos(middle.getX() + x, y + up, middle.getZ() + z);
                        BlockState there = level.getBlockState(p);
                        helper.assertTrue(there.getFluidState().isEmpty() || water.contains(p), kinds[n] + ": water ran out of a pool to " + p.toShortString());
                        if (there.isAir() && up < k.top(x, z) && level.getBlockState(p.above()).isAir() && level.getBlockState(p.below()).isFaceSturdy(level, p.below(), Direction.UP)) {
                            int sky = level.getBrightness(LightLayer.SKY, p);
                            cells++;
                            dim += sky < 8 ? 1 : 0;
                            least = Math.min(least, sky);
                        }
                    }
                }
            }
            dark.append(String.format("%s: %d floors under rock, the darkest %d, %d under 8; ", kinds[n], cells, least, dim));
            for (BlockPos p : BlockPos.betweenClosed(box.minX() - 1, y - 9, box.minZ() - 1, box.maxX() + 1, y + k.tall + 1, box.maxZ() + 1)) {
                level.setBlock(p, (p.getY() < y ? Blocks.DIRT : Blocks.AIR).defaultBlockState(), 2 | 16);
            }
            next(helper, n + 1, dark);
        });
    }

    /**
     * The rocky steppe's flat granite has small pools worn in it, whole granite all round each, and laid again on the same ground nothing
     * more changes; a pool fills and dries as one, and no water runs out.
     */
    @GameTest(template = "arena", timeoutTicks = 200, skyAccess = true)
    public static void rainPoolsLieInTheFlatGranite(GameTestHelper helper) {
        WarthogBurrowTests.deepField(helper, 0, 0, 48, 48, 4);
        ServerLevel level = helper.getLevel();
        BlockPos a = helper.absolutePos(new BlockPos(0, GRASS, 0)), b = helper.absolutePos(new BlockPos(47, GRASS, 47));
        int x0 = (Math.min(a.getX(), b.getX()) + 15) & ~15, z0 = (Math.min(a.getZ(), b.getZ()) + 15) & ~15, y = a.getY(), tried = 0;
        Drylands.Corners none = Drylands.Corners.all(0), driest = Drylands.Corners.all(1), deep = Drylands.Corners.all(60);
        List<BlockPos> beds = List.of();
        for (long seed = 1; beds.size() < 4 && seed < 400; seed++, tried++) {
            for (BlockPos p : BlockPos.betweenClosed(x0, y - 3, z0, x0 + 15, y + 1, z0 + 15)) {
                level.setBlock(p, (p.getY() > y ? Blocks.AIR : p.getY() == y ? Blocks.GRASS_BLOCK : Blocks.DIRT).defaultBlockState(), 2);
            }
            DryGroundFeature.lay(level, x0, z0, seed, driest, none, none, deep, true);
            for (BlockPos p : BlockPos.betweenClosed(x0, y - 1, z0, x0 + 15, y - 1, z0 + 15)) {
                if (level.getBlockState(p).is(GroundBlocks.ROCK_POOL.get())) {
                    beds = RockPoolBlock.floor(level, p);
                }
            }
        }
        helper.assertTrue(beds.size() >= 4, "no pool of 4 blocks in " + tried + " chunks of flat granite");
        for (BlockPos bed : beds) {
            for (Direction way : Direction.Plane.HORIZONTAL) {
                BlockPos side = bed.relative(way).above();
                helper.assertTrue(beds.contains(side.below()) || level.getBlockState(side).is(GroundBlocks.BEDROCK_PAVEMENT.get()), "a pool's side is " + level.getBlockState(side));
            }
        }
        List<BlockPos> pool = beds;
        RockPoolBlock.fill(level, pool.get(0), true);
        helper.assertTrue(RockPoolBlock.fill(level, pool.get(0), false) == pool.size(), "a pool does not dry up as one");
        helper.assertTrue(RockPoolBlock.fill(level, pool.get(0), true) == pool.size(), "a pool does not fill as one");
        pool.forEach(p -> level.scheduleTick(p.above(), net.minecraft.world.level.material.Fluids.WATER, 1));
        helper.runAfterDelay(40, () -> {
            for (BlockPos p : BlockPos.betweenClosed(x0 - 1, y, z0 - 1, x0 + 16, y + 1, z0 + 16)) {
                helper.assertTrue(level.getBlockState(p).getFluidState().isEmpty() || pool.contains(p.below()) || level.getBlockState(p.below()).is(GroundBlocks.ROCK_POOL.get()),
                        "water ran out of a pool");
            }
            RockPoolBlock.fill(level, pool.get(0), false);
            for (BlockPos p : pool) {
                helper.assertTrue(level.getBlockState(p.above()).isAir(), "a dried pool holds " + level.getBlockState(p.above()));
            }
            helper.succeed();
        });
    }

    /**
     * The kopjes planned as world generation plans them, at the structure set's own places in the rocky steppe of the survey seeds: none nearer its
     * neighbour than "far apart" lets it, nearly all of those well inside their land standing; how many of each kind, why a place stays empty, how far it is to the
     * nearest one, and what the planning costs.
     */
    @GameTest(template = "arena", timeoutTicks = 800, batch = "savanna_maps")
    public static void kopjesStandFarApartInTheRockySteppe(GameTestHelper helper) {
        var level = helper.getLevel();
        var registries = level.registryAccess();
        var set = registries.registryOrThrow(Registries.STRUCTURE_SET).get(ResourceLocation.fromNamespaceAndPath(SavannaMod.MODID, "kopjes"));
        helper.assertTrue(set != null, "no structure set for the kopjes");
        var structure = set.structures().get(0).structure().value();
        var grid = (RandomSpreadStructurePlacement) set.placement();
        int s = grid.spacing(), places = 0, groups = 0, planned = 0, heroes = 0, stand = 0;
        double closest = 1e9, farthest = 0;
        long nanos = 0, slowest = 0;
        Map<String, Integer> kinds = new TreeMap<>(), fates = new TreeMap<>(), trees = new TreeMap<>();
        for (long seed : SavannaWorldTests.GROUND_SEEDS) {
            Climate.Sampler sampler = BiomeMaps.sampler(registries, seed);
            MultiNoiseBiomeSource source = BiomeMaps.bigSavannaSource(registries, seed);
            BiomeMaps.Ground ground = BiomeMaps.ground(registries, source, seed, level);
            List<BlockPos> feet = new ArrayList<>();
            int here = 0, wide = BiomeMaps.HALF / (16 * s);
            for (int gx = -wide; gx <= wide && here < 60; gx++) {
                for (int gz = -wide; gz <= wide && here < 60; gz++) {
                    var chunk = grid.getPotentialStructureChunk(seed, gx * s, gz * s);
                    if (!source.getNoiseBiome(QuartPos.fromSection(chunk.x) + 2, QuartPos.fromBlock(com.antcolonies.savanna.worldgen.SavannaSpawn.SAMPLE_Y),
                            QuartPos.fromSection(chunk.z) + 2, sampler).is(Drylands.ROCKY_STEPPE)) {
                        continue;
                    }
                    here++;
                    for (Kopjes.Place place : KopjeStructure.group(seed, chunk)) {
                        planned++;
                        fates.merge(KopjeStructure.fate(place, source, ground.generator(), level, ground.random(), seed), 1, Integer::sum);
                    }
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
                    groups++;
                    for (var piece : stub.get().getPiecesBuilder().build().pieces()) {
                        BoundingBox box = piece.getBoundingBox();
                        farthest = Math.max(farthest, Math.max(Math.max((box.maxX() >> 4) - chunk.x, chunk.x - (box.minX() >> 4)), Math.max((box.maxZ() >> 4) - chunk.z, chunk.z - (box.minZ() >> 4))));
                        if (piece instanceof com.antcolonies.savanna.worldgen.GiantTreePiece tree) {
                            trees.merge(tree.pick().kind(), 1, Integer::sum);
                            continue;
                        }
                        KopjePiece kopje = (KopjePiece) piece;
                        BlockPos foot = kopje.foot();
                        for (BlockPos other : feet) {
                            closest = Math.min(closest, Math.hypot(foot.getX() - other.getX(), foot.getZ() - other.getZ()));
                        }
                        feet.add(foot);
                        stand++;
                        heroes += kopje.pick().kind().hero ? 1 : 0;
                        kinds.merge(kopje.pick().kind().name().toLowerCase(java.util.Locale.ROOT), 1, Integer::sum);
                    }
                }
            }
            places += here;
        }
        double km2 = places * Math.pow(16 * s, 2) / 1e6;
        String report = String.format("%d places in the rocky steppe (%.1f km2): %d groups; %d kopjes of %d planned (%.0f a km2), %d heroes, %s; what became of them: %s; their trees %s; the nearest two %.1f apart, "
                + "the farthest block %.0f chunks from its start; %.1f ms a place, %.0f at most", places, km2, groups, stand, planned, stand / km2, heroes, kinds,
                fates, trees, closest, farthest, nanos / 1e6 / Math.max(1, places), slowest / 1e6);
        SavannaMod.LOGGER.info("[biome maps] kopjes: {}", report);
        helper.assertTrue(trees.getOrDefault("rock_fig", 0) * 4 > stand && trees.getOrDefault("corkwood", 0) * 2 > stand, "too few trees at the kopjes: " + report);
        helper.assertTrue(places >= 40, "too little rocky steppe on the survey maps to judge: " + report);
        helper.assertTrue(closest >= 18 && farthest <= 8, "kopjes too near each other, or too far from their start: " + report);
        helper.assertTrue(stand == fates.getOrDefault("stands", 0) && stand * 100 >= (planned - fates.getOrDefault("outside", 0) - fates.getOrDefault("edge", 0)) * 90, "too few of the kopjes well inside their land stand: " + report);
        helper.assertTrue(heroes * 100 > stand * 25 && heroes * 100 < stand * 55 && kinds.size() == 6, "the shapes' shares are off: " + report);
        helper.succeed();
    }

    /** The steppe's lone baobabs planned as world generation plans them on the same maps: how many stand, none within reach of a kopje, every one on the flat granite. */
    @GameTest(template = "arena", timeoutTicks = 800, batch = "savanna_maps")
    public static void baobabsStandAloneOnTheSteppesFlatRock(GameTestHelper helper) {
        var level = helper.getLevel();
        var registries = level.registryAccess();
        var sets = registries.registryOrThrow(Registries.STRUCTURE_SET);
        var set = sets.get(ResourceLocation.fromNamespaceAndPath(SavannaMod.MODID, "steppe_baobabs"));
        var kopjes = (RandomSpreadStructurePlacement) sets.get(ResourceLocation.fromNamespaceAndPath(SavannaMod.MODID, "kopjes")).placement();
        var structure = set.structures().get(0).structure().value();
        var grid = (RandomSpreadStructurePlacement) set.placement();
        int s = grid.spacing(), places = 0, stand = 0;
        double nearest = 1e9;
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
                    var tree = (com.antcolonies.savanna.worldgen.GiantTreePiece) stub.get().getPiecesBuilder().build().pieces().get(0);
                    BlockPos foot = tree.foot();
                    helper.assertTrue(tree.pick().kind().equals("baobab") && com.antcolonies.savanna.worldgen.DryGround.steppe(seed, foot.getX(), foot.getZ(), 1, 60)
                            == com.antcolonies.savanna.worldgen.DryGround.Kind.PAVEMENT, "a " + tree.pick().kind() + " off the flat rock at " + foot.toShortString());
                    int ks = kopjes.spacing();
                    for (int kx = -2; kx <= 2; kx++) {
                        for (int kz = -2; kz <= 2; kz++) {
                            for (Kopjes.Place k : KopjeStructure.group(seed, kopjes.getPotentialStructureChunk(seed, (foot.getX() >> 4) + kx * ks, (foot.getZ() >> 4) + kz * ks))) {
                                nearest = Math.min(nearest, Math.hypot(k.x() - foot.getX(), k.z() - foot.getZ()));
                            }
                        }
                    }
                }
            }
            places += here;
        }
        String report = String.format("%d places in the rocky steppe (%.1f km2): %d baobabs, one to %.0f blocks square; the nearest kopje %.0f off; %.1f ms a place, %.0f at most", places,
                places * Math.pow(16 * s, 2) / 1e6, stand, 16 * s * Math.sqrt(places / (double) Math.max(1, stand)), nearest, nanos / 1e6 / Math.max(1, places), slowest / 1e6);
        SavannaMod.LOGGER.info("[biome maps] the steppe's baobabs: {}", report);
        helper.assertTrue(stand * 4 > places && nearest >= 28, "baobabs too rare, or too near a kopje: " + report);
        helper.succeed();
    }
}
