package com.antcolonies.savanna.worldgen;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.registry.SavannaStructures;
import com.antcolonies.savanna.tree.Forest;
import com.antcolonies.savanna.tree.leadwood.LeadwoodPlacer;
import com.mojang.serialization.MapCodec;

import org.jetbrains.annotations.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.biome.Climate;
import net.minecraft.world.level.levelgen.DensityFunction;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.LegacyRandomSource;
import net.minecraft.world.level.levelgen.WorldgenRandom;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureSet;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement;

/**
 * The dead trees of the deadwood flats in new land ({@link DeadGroves} says which trees): a place in every 64 by 64 blocks
 * ({@code data/antcolonies/worldgen/structure_set/dead_groves.json}). One near the line of an old river, where
 * Minecraft's own weirdness crosses zero though the land has no river there any more ({@link RiverBends}), is a grove
 * along it; any other is a tree or a few on the open pan, or nothing. None on a pan, a mound's place or within
 * {@link DeadGroves#FIRST} blocks of the flats' edge.
 */
public class DeadGroveStructure extends Structure {
    public static final MapCodec<DeadGroveStructure> CODEC = simpleCodec(DeadGroveStructure::new);
    static final ResourceKey<StructureSet> SET = ResourceKey.create(Registries.STRUCTURE_SET,
            ResourceLocation.fromNamespaceAndPath(SavannaMod.MODID, "dead_groves"));

    public DeadGroveStructure(StructureSettings settings) {
        super(settings);
    }

    @Override
    public StructureType<?> type() {
        return SavannaStructures.DEAD_GROVE.get();
    }

    static DeadGroves.Place place(long seed, ChunkPos chunk, DeadGroves.OldRiver rivers) {
        WorldgenRandom random = new WorldgenRandom(new LegacyRandomSource(0L));
        random.setLargeFeatureSeed(seed, chunk.x, chunk.z);
        return DeadGroves.place(random, chunk, rivers);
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

    /**
     * The command's way in: stands the dead trees of every place of the grid within {@code reach} blocks of a middle (a square), as new land
     * would on ground that is there, by an old river made up; how many, 0 where a leadwood of the tree book stands already.
     */
    public static int byCommand(ServerLevel level, BlockPos middle, int reach, DeadGroves.OldRiver rivers, Drylands.Corners.Into into) {
        RandomSpreadStructurePlacement grid = grid(level.registryAccess());
        if (grid == null || Forest.get(level).near(middle, reach).stream().anyMatch(t -> t.kind.equals(LeadwoodPlacer.KIND))) {
            return 0;
        }
        List<DeadGroves.Planned> trees = new ArrayList<>();
        int cells = reach / (16 * grid.spacing()) + 1;
        for (int i = -cells; i <= cells; i++) {
            for (int k = -cells; k <= cells; k++) {
                DeadGroves.Place place = place(level.getSeed(), grid.getPotentialStructureChunk(level.getSeed(), (middle.getX() >> 4) + i * grid.spacing(),
                        (middle.getZ() >> 4) + k * grid.spacing()), rivers);
                List<DeadGroves.Place> others = place.trees() == 0 ? null : DeadGroves.others(place, round(level.registryAccess(), level.getSeed(), place, rivers, into));
                if (others != null && into.at(place.x(), place.z()) >= DeadGroves.FIRST - DeadGroves.GROVE_SPREAD) {
                    DeadGroves.Land here = DeadGroves.here(level, new BlockPos(place.x(), middle.getY(), place.z()));
                    trees.addAll(DeadGroves.plan(place, rivers, new DeadGroves.Land() {
                        @Override
                        public int free(int x, int z) {
                            return here.free(x, z);
                        }

                        @Override
                        public double into(int x, int z) {
                            return DriedPan.saucerNear(level.getSeed(), x, z, (cx, cz) -> DriedPan.saucerByCommand(level.getSeed(), cx, cz, into)) ? 0 : into.at(x, z);
                        }

                        @Override
                        public boolean open(BoundingBox box) {
                            return true;
                        }

                        @Override
                        public TreePlacer.Ground ground() {
                            return here.ground();
                        }
                    }, others));
                }
            }
        }
        trees.forEach(t -> DeadGroves.put(level, t)); // (all planned first: one put down would be the next one's ground)
        return trees.size();
    }

    private Optional<GenerationStub> plan(GenerationContext context) {
        Climate.Sampler sampler = context.randomState().sampler();
        int x0 = context.chunkPos().getMiddleBlockX(), z0 = context.chunkPos().getMiddleBlockZ();
        if (Drylands.intoFlats(sampler, x0, z0) < DeadGroves.FIRST - DeadGroves.BY_RIVER) {
            return Optional.empty(); // (nearly everywhere: one noise read)
        }
        DensityFunction weirdness = RiverBends.weirdness(sampler);
        DeadGroves.OldRiver rivers = (x, z) -> RiverBends.read(weirdness, x, z, 16);
        DeadGroves.Place place = place(context.seed(), context.chunkPos(), rivers);
        List<DeadGroves.Place> others = place.trees() == 0 ? null : DeadGroves.others(place,
                round(context.registryAccess(), context.seed(), place, rivers, (x, z) -> Drylands.intoFlats(sampler, x, z)));
        if (others == null) {
            return Optional.empty();
        }
        List<DeadGroves.Planned> trees = DeadGroves.plan(place, rivers, land(context, sampler), others);
        if (trees.isEmpty()) {
            return Optional.empty();
        }
        return Optional.of(new GenerationStub(trees.get(0).foot(), builder -> {
            for (DeadGroves.Planned t : trees) {
                builder.addPiece(new GiantTreePiece(t.pick(), t.foot(), t.box()));
            }
        }));
    }

    private static DeadGroves.Land land(GenerationContext context, Climate.Sampler sampler) {
        TreePlacer.Ground ground = GroundHeights.ground(context.chunkGenerator(), context.heightAccessor(), context.randomState());
        return new DeadGroves.Land() {
            @Override
            public int free(int x, int z) {
                int surface = GroundHeights.at(context.chunkGenerator(), x, z, Heightmap.Types.WORLD_SURFACE_WG, context.heightAccessor(), context.randomState());
                return surface == GroundHeights.at(context.chunkGenerator(), x, z, Heightmap.Types.OCEAN_FLOOR_WG, context.heightAccessor(), context.randomState())
                        ? surface : Integer.MIN_VALUE;
            }

            @Override
            public double into(int x, int z) {
                double into = SiteBiomes.at(context.biomeSource(), sampler, x, z).is(Drylands.DEADWOOD_FLATS) ? Drylands.intoFlats(sampler, x, z) : 0;
                if (into < DeadGroves.FIRST) {
                    return 0;
                }
                for (int dx = -1; dx <= 1; dx++) {
                    for (int dz = -1; dz <= 1; dz++) {
                        if (PanSites.site(context.biomeSource(), sampler, context.seed(), (x >> 4) + dx, (z >> 4) + dz)) {
                            return 0; // a pan, wet or dry: its clay stays open
                        }
                    }
                }
                return DriedPan.saucerNear(context.seed(), x, z, (cx, cz) -> DriedPan.saucer(context.biomeSource(), sampler, context.seed(), cx, cz)) ? 0 : into;
            }

            @Override
            public boolean open(BoundingBox box) {
                return !TermiteMoundStructure.crowds(context, box);
            }

            @Override
            public TreePlacer.Ground ground() {
                return ground;
            }
        };
    }

    /** The grid's places near enough to have a tree in the way of one of this place's, itself among them; those whose trees would all stand outside the flats left out. */
    private static List<DeadGroves.Place> round(RegistryAccess registries, long seed, DeadGroves.Place place, DeadGroves.OldRiver rivers, Drylands.Corners.Into into) {
        List<DeadGroves.Place> out = new ArrayList<>();
        RandomSpreadStructurePlacement grid = grid(registries);
        if (grid == null) {
            return out;
        }
        double reach = place.reach() + DeadGroves.BY_RIVER + 12; // (a grove's middle lies off its chunk's, on its river)
        int s = grid.spacing(), cx = place.from().x, cz = place.from().z, look = 1 + (int) (reach + DeadGroves.BY_RIVER) / (16 * s);
        for (int dx = -look; dx <= look; dx++) {
            for (int dz = -look; dz <= look; dz++) {
                ChunkPos from = grid.getPotentialStructureChunk(seed, cx + dx * s, cz + dz * s);
                if (Math.hypot(from.getMiddleBlockX() - place.x(), from.getMiddleBlockZ() - place.z()) > reach) {
                    continue;
                }
                DeadGroves.Place o = place(seed, from, rivers);
                if (o.trees() > 0 && into.at(o.x(), o.z()) >= DeadGroves.FIRST - DeadGroves.GROVE_SPREAD) {
                    out.add(o);
                }
            }
        }
        return out;
    }

    private static @Nullable RandomSpreadStructurePlacement grid(RegistryAccess registries) {
        StructureSet set = registries.registryOrThrow(Registries.STRUCTURE_SET).get(SET);
        return set != null && set.placement() instanceof RandomSpreadStructurePlacement grid ? grid : null;
    }
}
