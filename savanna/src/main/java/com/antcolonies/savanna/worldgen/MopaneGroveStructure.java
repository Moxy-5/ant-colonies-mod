package com.antcolonies.savanna.worldgen;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import org.jetbrains.annotations.Nullable;

import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.registry.SavannaStructures;
import com.antcolonies.savanna.tree.Forest;
import com.antcolonies.savanna.tree.mopane.MopanePlacer;
import com.mojang.serialization.MapCodec;

import net.minecraft.core.BlockPos;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.biome.Climate;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.LegacyRandomSource;
import net.minecraft.world.level.levelgen.WorldgenRandom;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureSet;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement;

/**
 * The red thornveld's mopane groves in new land ({@link MopaneGroves} says which trees): a place for one in every 48 by 48 blocks
 * ({@code data/antcolonies/worldgen/structure_set/mopane_groves.json}). None on a pan or a mound's place. Each tree is a giant tree's piece
 * ({@link GiantTreePiece}), so the herds, the bushes and whatever else asks for the trees of new land keep off it.
 */
public class MopaneGroveStructure extends Structure {
    public static final MapCodec<MopaneGroveStructure> CODEC = simpleCodec(MopaneGroveStructure::new);
    static final ResourceKey<StructureSet> SET = ResourceKey.create(Registries.STRUCTURE_SET,
            ResourceLocation.fromNamespaceAndPath(SavannaMod.MODID, "mopane_groves"));

    public MopaneGroveStructure(StructureSettings settings) {
        super(settings);
    }

    @Override
    public StructureType<?> type() {
        return SavannaStructures.MOPANE_GROVE.get();
    }

    static MopaneGroves.Place place(long seed, ChunkPos chunk) {
        WorldgenRandom random = new WorldgenRandom(new LegacyRandomSource(0L));
        random.setLargeFeatureSeed(seed, chunk.x, chunk.z);
        return MopaneGroves.place(random, chunk);
    }

    @Override
    protected Optional<GenerationStub> findGenerationPoint(GenerationContext context) {
        long start = System.nanoTime();
        try {
            return plan(context);
        } finally {
            com.antcolonies.debug.Perf.newLand(com.antcolonies.debug.Perf.NewLand.PLANNING, System.nanoTime() - start);
        }
    }

    private Optional<GenerationStub> plan(GenerationContext context) {
        Climate.Sampler sampler = context.randomState().sampler();
        MopaneGroves.Place place = place(context.seed(), context.chunkPos());
        if (place.trees() == 0 || Drylands.intoThornveld(sampler, place.x(), place.z()) < MopaneGroves.FIRST - MopaneGroves.SPREAD) {
            return Optional.empty(); // (nearly everywhere: two noise reads)
        }
        List<MopaneGroves.Planned> trees = MopaneGroves.plan(place, context.seed(), land(context, sampler, place), MopaneGroves.others(place, round(context.registryAccess(), context.seed(), place)));
        if (trees.isEmpty()) {
            return Optional.empty();
        }
        return Optional.of(new GenerationStub(trees.get(0).foot(), builder -> {
            for (MopaneGroves.Planned t : trees) {
                builder.addPiece(new GiantTreePiece(t.pick(), t.foot(), t.box()));
            }
        }));
    }

    /**
     * The command's way in: stands the groves of the grid within {@code reach} blocks of a middle (a square), as new land would on ground
     * that is there; how many trees, 0 where a mopane of the tree book stands already.
     */
    public static int byCommand(ServerLevel level, BlockPos middle, int reach, Drylands.Corners.Into into) {
        RandomSpreadStructurePlacement grid = grid(level.registryAccess());
        if (grid == null || Forest.get(level).near(middle, reach).stream().anyMatch(t -> t.kind.equals(MopanePlacer.KIND))) {
            return 0;
        }
        List<MopaneGroves.Planned> trees = new ArrayList<>();
        int cells = reach / (16 * grid.spacing()) + 1;
        for (int i = -cells; i <= cells; i++) {
            for (int k = -cells; k <= cells; k++) {
                MopaneGroves.Place place = place(level.getSeed(), grid.getPotentialStructureChunk(level.getSeed(), (middle.getX() >> 4) + i * grid.spacing(),
                        (middle.getZ() >> 4) + k * grid.spacing()));
                if (place.trees() > 0 && into.at(place.x(), place.z()) >= MopaneGroves.FIRST - MopaneGroves.SPREAD) {
                    Drylands.Corners.Into open = ThornveldTrees.outOfTheWay(ThornveldTrees.near(level.registryAccess(), level.getSeed(), place.x(), place.z(), GIANTS, into), into);
                    trees.addAll(MopaneGroves.plan(place, level.getSeed(), here(level, new BlockPos(place.x(), middle.getY(), place.z()), open),
                            MopaneGroves.others(place, round(level.registryAccess(), level.getSeed(), place))));
                }
            }
        }
        trees.forEach(t -> GiantTreePiece.put(level, t.pick(), t.foot())); // (all planned first: one put down would be the next one's ground)
        return trees.size();
    }

    /** The land as it is now round a spot, as far inside the thornveld as {@code into} says. */
    public static MopaneGroves.Land here(ServerLevel level, BlockPos about, Drylands.Corners.Into into) {
        TreePlacer.Ground ground = TreePlacer.ground(level, about);
        return new MopaneGroves.Land() {
            @Override
            public int free(int x, int z) {
                int free = ground.freeY(x, z);
                return level.getFluidState(new BlockPos(x, free - 1, z)).isEmpty() ? free : Integer.MIN_VALUE;
            }

            @Override
            public double into(int x, int z) {
                return into.at(x, z);
            }

            @Override
            public boolean open(BoundingBox box) {
                return true;
            }
        };
    }

    /** How many blocks inside the thornveld a column of new land lies where trees may stand on it; 0 nearer its border than any does, and round a pan. */
    static Drylands.Corners.Into into(BiomeSource biomes, Climate.Sampler sampler, long seed) {
        return (x, z) -> {
            double into = SiteBiomes.at(biomes, sampler, x, z).is(Drylands.RED_THORNVELD) ? Drylands.intoThornveld(sampler, x, z) : 0;
            if (into < MopaneGroves.FIRST) {
                return 0;
            }
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    if (PanSites.site(biomes, sampler, seed, (x >> 4) + dx, (z >> 4) + dz)) {
                        return 0; // a pan: its clay and its rim stay open
                    }
                }
            }
            return into;
        };
    }

    /** How far from a grove's middle a lone giant still has a say in where its trees stand. */
    private static final int GIANTS = MopaneGroves.SPREAD + 16;

    private static MopaneGroves.Land land(GenerationContext context, Climate.Sampler sampler, MopaneGroves.Place place) {
        Drylands.Corners.Into open = into(context.biomeSource(), sampler, context.seed());
        Drylands.Corners.Into into = ThornveldTrees.outOfTheWay(ThornveldTrees.near(context.registryAccess(), context.seed(), place.x(), place.z(), GIANTS, open), open);
        return new MopaneGroves.Land() {
            @Override
            public int free(int x, int z) {
                int surface = GroundHeights.at(context.chunkGenerator(), x, z, Heightmap.Types.WORLD_SURFACE_WG, context.heightAccessor(), context.randomState());
                return surface == GroundHeights.at(context.chunkGenerator(), x, z, Heightmap.Types.OCEAN_FLOOR_WG, context.heightAccessor(), context.randomState())
                        ? surface : Integer.MIN_VALUE;
            }

            @Override
            public double into(int x, int z) {
                return into.at(x, z);
            }

            @Override
            public boolean open(BoundingBox box) {
                return !TermiteMoundStructure.crowds(context, box);
            }

            @Override
            public void warm(int[] xs, int[] zs) {
                GroundHeights.warm(context.chunkGenerator(), context.heightAccessor(), context.randomState(), xs, zs);
            }
        };
    }

    /** The grid's places near one, itself among them. */
    private static List<MopaneGroves.Place> round(RegistryAccess registries, long seed, MopaneGroves.Place place) {
        List<MopaneGroves.Place> out = new ArrayList<>();
        RandomSpreadStructurePlacement grid = grid(registries);
        for (int dx = -1; grid != null && dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                out.add(place(seed, grid.getPotentialStructureChunk(seed, place.from().x + dx * grid.spacing(), place.from().z + dz * grid.spacing())));
            }
        }
        return out;
    }

    private static @Nullable RandomSpreadStructurePlacement grid(RegistryAccess registries) {
        StructureSet set = registries.registryOrThrow(Registries.STRUCTURE_SET).get(SET);
        return set != null && set.placement() instanceof RandomSpreadStructurePlacement grid ? grid : null;
    }
}
