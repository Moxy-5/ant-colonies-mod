package com.antcolonies.savanna.worldgen;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import com.antcolonies.debug.Perf;
import com.antcolonies.savanna.registry.SavannaStructures;
import com.mojang.serialization.MapCodec;

import net.minecraft.core.BlockPos;
import net.minecraft.core.RegistryAccess;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureType;

/**
 * The highland rivers' trees in new land ({@link RiverGroves}, {@code data/antcolonies/worldgen/structure_set/river_groves.json}): every
 * chunk by a river is asked and stands its own, each a giant tree piece. None by a kopje or a pan, over a cave's
 * thin roof or its way in, or in a stream.
 */
public class RiverGroveStructure extends Structure {
    public static final MapCodec<RiverGroveStructure> CODEC = simpleCodec(RiverGroveStructure::new);
    /** How far a trunk keeps off a cave less than so deep under it, and off a stream. */
    private static final int OFF_CAVE = 2, ROOF = 5, OFF_STREAM = 2;

    public RiverGroveStructure(StructureSettings settings) {
        super(settings);
    }

    @Override
    public StructureType<?> type() {
        return SavannaStructures.RIVER_GROVE.get();
    }

    /** The trees one chunk of new land stands. */
    public static List<RiverGroves.Spot> in(RegistryAccess registries, BiomeSource biomes, ChunkGenerator generator, LevelHeightAccessor heights, RandomState random, long seed, ChunkPos chunk) {
        HighlandRivers rivers = Highland.rivers(random);
        if (rivers == null || rivers.chunk(chunk.x, chunk.z) == null) {
            return List.of();
        }
        List<RiverGroves.Spot> out = new ArrayList<>(new RiverGroves(rivers, seed).in(chunk.x, chunk.z));
        if (out.isEmpty()) {
            return out;
        }
        int x = chunk.getMiddleBlockX(), z = chunk.getMiddleBlockZ();
        HighlandCaves.Taken taken = HighlandCaveStructure.around(registries, biomes, random, seed).of(x, z);
        List<KopjeSpring.Spring> streams = new ArrayList<>(KopjeStructure.springs(registries, biomes, generator, heights, random, seed, x, z));
        streams.addAll(HighlandCaveStructure.streams(registries, biomes, random, seed, x, z));
        out.removeIf(t -> taken.at(t.x(), t.z()) || streams.stream().anyMatch(s -> by(s, t.x(), t.z()))
                || HighlandCaveStructure.under(registries, biomes, random, seed, t.x(), t.z(), OFF_CAVE, ROOF));
        return out;
    }

    private static boolean by(KopjeSpring.Spring stream, int x, int z) {
        int[] c = stream.columns();
        for (int i = 0; i < c.length; i += KopjeSpring.EACH) {
            if (Math.abs(c[i] - x) <= OFF_STREAM && Math.abs(c[i + 1] - z) <= OFF_STREAM) {
                return true;
            }
        }
        return false;
    }

    @Override
    protected Optional<GenerationStub> findGenerationPoint(GenerationContext context) {
        long start = System.nanoTime();
        try {
            List<RiverGroves.Spot> trees = in(context.registryAccess(), context.biomeSource(), context.chunkGenerator(), context.heightAccessor(), context.randomState(), context.seed(), context.chunkPos());
            if (trees.isEmpty()) {
                return Optional.empty();
            }
            TreePlacer.Ground ground = GroundHeights.ground(context.chunkGenerator(), context.heightAccessor(), context.randomState());
            return Optional.of(new GenerationStub(new BlockPos(trees.get(0).x(), SavannaSpawn.SAMPLE_Y, trees.get(0).z()), builder -> {
                for (RiverGroves.Spot tree : trees) {
                    BlockPos foot = new BlockPos(tree.x(), ground.freeY(tree.x(), tree.z()), tree.z());
                    BoundingBox box = TreePlacer.placed(tree.pick().kind(), tree.pick().seed(), tree.pick().age(), tree.pick().stage()).box(foot);
                    TreePlacer.Placed litter = GiantTreePiece.newLandLitter(tree.pick(), foot, ground);
                    box = litter.size() > 0 ? box.encapsulate(litter.box(foot)) : box;
                    builder.addPiece(new GiantTreePiece(tree.pick(), foot, box.encapsulate(new BoundingBox(foot.below()))));
                }
            }));
        } finally {
            Perf.newLand(Perf.NewLand.PLANNING, System.nanoTime() - start);
        }
    }
}
