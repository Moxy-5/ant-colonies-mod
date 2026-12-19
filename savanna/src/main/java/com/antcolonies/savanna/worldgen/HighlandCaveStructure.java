package com.antcolonies.savanna.worldgen;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import com.antcolonies.debug.Perf;
import com.antcolonies.savanna.tree.TreeShapes;
import com.antcolonies.savanna.tree.TreeStage;
import com.antcolonies.savanna.tree.steppe.SteppeTreeShape;
import com.antcolonies.savanna.registry.SavannaStructures;
import com.antcolonies.savanna.worldgen.kopje.Kopje;
import com.antcolonies.savanna.worldgen.kopje.Kopjes;
import com.mojang.serialization.MapCodec;

import org.jetbrains.annotations.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.RegistryAccess;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureType;

/**
 * The highland's caves in new land ({@link HighlandCaves}, {@code data/antcolonies/worldgen/structure_set/highland_caves.json}). Every
 * chunk by a river is asked, and lays the hollows whose door lies in it and the big cave whose hall has its middle in it.
 */
public class HighlandCaveStructure extends Structure {
    public static final MapCodec<HighlandCaveStructure> CODEC = simpleCodec(HighlandCaveStructure::new);
    /** How far a cave's openings keep off a kopje's rock (its trees stand there). */
    private static final int OFF_KOPJE = 6;
    /** How far off a big cave its stream is looked for. */
    private static final int STREAM = 96;

    public HighlandCaveStructure(StructureSettings settings) {
        super(settings);
    }

    @Override
    public StructureType<?> type() {
        return SavannaStructures.HIGHLAND_CAVE.get();
    }

    /** What no cave may open into: the kopjes round it, the pans. */
    static HighlandCaves.Around around(RegistryAccess registries, BiomeSource biomes, RandomState random, long seed) {
        return (x, z) -> {
            List<Kopjes.Place> kopjes = KopjeStructure.near(registries, seed, random, x, z, 192);
            Map<Long, Boolean> pans = new HashMap<>();
            return (px, pz) -> {
                for (Kopjes.Place k : kopjes) {
                    double far = Math.hypot(k.x() - px, k.z() - pz);
                    if (far < KopjeSpring.ROCK + OFF_KOPJE && far < Kopje.of(k.pick()).reach + OFF_KOPJE) {
                        return true;
                    }
                }
                return pans.computeIfAbsent(ChunkPos.asLong(px >> 4, pz >> 4), key -> {
                    for (int a = -1; a <= 1; a++) {
                        for (int b = -1; b <= 1; b++) {
                            if (PanSites.site(biomes, random.sampler(), seed, (px >> 4) + a, (pz >> 4) + b)) {
                                return true;
                            }
                        }
                    }
                    return false;
                });
            };
        };
    }

    /** Whether a cave of new land lies within so many blocks of a spot (a square), less than so deep. */
    static boolean under(RegistryAccess registries, BiomeSource biomes, RandomState random, long seed, int x, int z, int within, int deep) {
        HighlandCaves caves = Highland.caves(random);
        return caves != null && caves.under(x, z, within, deep, around(registries, biomes, random, seed));
    }

    /** The streams that burst out of the big caves near a spot. */
    static List<KopjeSpring.Spring> streams(RegistryAccess registries, BiomeSource biomes, RandomState random, long seed, int x, int z) {
        HighlandCaves caves = Highland.caves(random);
        return caves == null ? List.of() : caves.bigs(x, z, STREAM, around(registries, biomes, random, seed)).stream().filter(c -> c.out() != null).map(HighlandCaves.Cave::out).toList();
    }

    /** For the tests: a whole steppe's big caves. */
    public static List<HighlandCaves.Cave> of(RegistryAccess registries, BiomeSource biomes, RandomState random, long seed, Steppes.Steppe steppe) {
        HighlandCaves caves = Highland.caves(random);
        return caves == null ? List.of() : caves.of(steppe, around(registries, biomes, random, seed));
    }

    /** The caves of one chunk: its hollows, and the big cave whose hall has its middle there. */
    public static List<HighlandCaves.Cave> in(RegistryAccess registries, BiomeSource biomes, RandomState random, long seed, ChunkPos chunk) {
        HighlandCaves caves = Highland.caves(random);
        HighlandRivers rivers = Highland.rivers(random);
        int x = chunk.getMinBlockX(), z = chunk.getMinBlockZ();
        if (caves == null || rivers == null || rivers.near(x, z, x + 15, z + 15).isEmpty()) {
            return List.of();
        }
        HighlandCaves.Around around = around(registries, biomes, random, seed);
        List<HighlandCaves.Cave> out = new ArrayList<>();
        for (HighlandCaves.Cave big : caves.bigs(x + 8, z + 8, 0, around)) {
            if (big.x() >> 4 == chunk.x && big.z() >> 4 == chunk.z) {
                out.add(big);
            }
        }
        out.addAll(caves.hollows(chunk.x, chunk.z, around));
        return out;
    }

    /** For the command: the big cave nearest a spot of the running world within so many blocks, its door and the middle of its hall; null: none. */
    public static BlockPos @Nullable [] nearest(ServerLevel level, BlockPos from, int within) {
        RandomState random = level.getChunkSource().randomState();
        HighlandCaves caves = Highland.caves(random);
        if (caves == null) {
            return null;
        }
        HighlandCaves.Cave best = null;
        for (HighlandCaves.Cave cave : caves.bigs(from.getX(), from.getZ(), within, around(level.registryAccess(), level.getChunkSource().getGenerator().getBiomeSource(), random, level.getSeed()))) {
            best = best == null || Math.hypot(cave.x() - from.getX(), cave.z() - from.getZ()) < Math.hypot(best.x() - from.getX(), best.z() - from.getZ()) ? cave : best;
        }
        return best == null ? null : new BlockPos[] {new BlockPos(best.door().x(), best.door().level() + 2, best.door().z()), new BlockPos(best.x(), best.floor(), best.z())};
    }

    /** The old rock fig leaning over a big cave's sinkhole. */
    private static GiantTreePiece fig(HighlandCaves.Cave cave) {
        long seed = (long) cave.x() * 341873128712L + cave.z() * 132897987541L & 0xFFFFFFFFL;
        while (SteppeTreeShape.form(SteppeTreeShape.Tree.ROCK_FIG, seed) != SteppeTreeShape.Form.ANCIENT_FIG) {
            seed = seed * 1103515245L + 12345 & 0xFFFFFFFFL;
        }
        GiantTreeStructure.Pick pick = new GiantTreeStructure.Pick(SteppeTreeShape.Tree.ROCK_FIG.kind, seed, TreeShapes.GROWN, TreeStage.LIVING);
        BlockPos at = BlockPos.containing(cave.fig().x(), cave.fig().y(), cave.fig().z());
        return new GiantTreePiece(pick, at, TreePlacer.placed(pick.kind(), pick.seed(), pick.age(), pick.stage()).box(at));
    }

    @Override
    protected Optional<GenerationStub> findGenerationPoint(GenerationContext context) {
        long start = System.nanoTime();
        try {
            List<HighlandCaves.Cave> caves = in(context.registryAccess(), context.biomeSource(), context.randomState(), context.seed(), context.chunkPos());
            if (caves.isEmpty()) {
                return Optional.empty();
            }
            HighlandCaves.Cave first = caves.get(0);
            return Optional.of(new GenerationStub(new BlockPos(first.x(), SavannaSpawn.SAMPLE_Y, first.z()), builder -> { // (at that height the land above is read, not Minecraft's cave biomes)
                for (HighlandCaves.Cave cave : caves) {
                    if (cave.out() != null) {
                        builder.addPiece(new KopjeSpringPiece(cave.out()));
                    }
                    builder.addPiece(new HighlandCavePiece(cave.runs()));
                    if (cave.fig() != null) {
                        builder.addPiece(fig(cave));
                    }
                }
            }));
        } finally {
            Perf.newLand(Perf.NewLand.PLANNING, System.nanoTime() - start);
        }
    }
}
