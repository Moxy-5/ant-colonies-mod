package com.antcolonies.savanna.worldgen;

import java.util.List;
import java.util.Optional;

import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.registry.SavannaStructures;
import com.mojang.serialization.MapCodec;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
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
 * The dead trees of the deadwood flats in new land ({@link DeadGroves} says which trees): a place every 96 blocks or so
 * ({@code data/antcolonies/worldgen/structure_set/dead_groves.json}). One near the line of an old river, where
 * Minecraft's own weirdness crosses zero though the land has no river there any more ({@link RiverBends}), is a grove
 * along it, moved onto its bank; any other is a tree standing alone, or nothing. None on a pan, a mound's place or within
 * {@link DeadGroves#FIRST} blocks of the flats' edge.
 */
public class DeadGroveStructure extends Structure {
    public static final MapCodec<DeadGroveStructure> CODEC = simpleCodec(DeadGroveStructure::new);
    static final ResourceKey<StructureSet> SET = ResourceKey.create(Registries.STRUCTURE_SET,
            ResourceLocation.fromNamespaceAndPath(SavannaMod.MODID, "dead_groves"));
    /** A place this near an old river's line (blocks) is a grove, its middle moved to this far from the line at most. */
    static final int BY_RIVER = 44, BANK = 9;
    /** Two groves' middles stand at least this far apart (of two nearer, the one lower in the grid stands), and a tree alone this far from a grove's: none reaches into another's. */
    public static final int APART = 90, ALONE = 56;
    /** The chance of a tree standing alone at a place with no old river. */
    static final double LONE = 0.65;

    public DeadGroveStructure(StructureSettings settings) {
        super(settings);
    }

    @Override
    public StructureType<?> type() {
        return SavannaStructures.DEAD_GROVE.get();
    }

    /** A place by the dice and the old rivers alone: its middle, the river's way there (grove), and the dice that go on. */
    record Place(int x, int z, boolean grove, double alongX, double alongZ, RandomSource random) {
    }

    static Place place(long seed, ChunkPos chunk, Climate.Sampler sampler) {
        WorldgenRandom random = new WorldgenRandom(new LegacyRandomSource(0L));
        random.setLargeFeatureSeed(seed, chunk.x, chunk.z);
        int x = chunk.getMinBlockX() + random.nextInt(16), z = chunk.getMinBlockZ() + random.nextInt(16);
        double bank = (2 * random.nextDouble() - 1) * BANK;
        RiverBends.Reading river = RiverBends.read(RiverBends.weirdness(sampler), x, z, 16);
        double steep = Math.hypot(river.gx(), river.gz()), off = river.offset();
        if (steep < 1e-9 || Math.abs(off) > BY_RIVER) {
            double way = random.nextDouble() * 2 * Math.PI;
            return new Place(x, z, false, Math.cos(way), Math.sin(way), random);
        }
        double ux = river.gx() / steep, uz = river.gz() / steep; // straight off the river, toward higher weirdness
        return new Place((int) Math.round(x + ux * (bank - off)), (int) Math.round(z + uz * (bank - off)), true, -uz, ux, random);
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
        int x0 = context.chunkPos().getMiddleBlockX(), z0 = context.chunkPos().getMiddleBlockZ();
        if (Drylands.intoFlats(sampler, x0, z0) < DeadGroves.FIRST - BY_RIVER) {
            return Optional.empty(); // (nearly everywhere: one noise read)
        }
        Place place = place(context.seed(), context.chunkPos(), sampler);
        if (!place.grove() && place.random().nextDouble() >= LONE || groveNear(context, place, sampler)) {
            return Optional.empty();
        }
        int count = place.grove() ? DeadGroves.FEWEST + place.random().nextInt(DeadGroves.MOST - DeadGroves.FEWEST + 1) : 1;
        List<DeadGroves.Planned> trees = DeadGroves.plan(place.random(), place.x(), place.z(), place.alongX(), place.alongZ(), count, land(context, sampler));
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
                return into;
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

    /** Whether a grove's middle lies too near this place ({@link #APART}, {@link #ALONE}): another grove gives way only to one lower in the grid, a tree alone to any. */
    private static boolean groveNear(GenerationContext context, Place place, Climate.Sampler sampler) {
        StructureSet set = context.registryAccess().registryOrThrow(Registries.STRUCTURE_SET).get(SET);
        if (set == null || !(set.placement() instanceof RandomSpreadStructurePlacement grid)) {
            return false;
        }
        int s = grid.spacing(), cx = context.chunkPos().x, cz = context.chunkPos().z, look = (APART + 2 * BY_RIVER + 16 * s - 1) / (16 * s);
        for (int dx = -look; dx <= look; dx++) {
            for (int dz = -look; dz <= look; dz++) {
                ChunkPos other = grid.getPotentialStructureChunk(context.seed(), cx + dx * s, cz + dz * s);
                if (other.x == cx && other.z == cz || place.grove() && (other.x > cx || other.x == cx && other.z > cz)) {
                    continue;
                }
                Place o = place(context.seed(), other, sampler);
                if (o.grove() && Math.hypot(o.x() - place.x(), o.z() - place.z()) < (place.grove() ? APART : ALONE)
                        && Drylands.intoFlats(sampler, o.x(), o.z()) >= DeadGroves.FIRST - DeadGroves.ALONG) { // (it may have trees)
                    return true;
                }
            }
        }
        return false;
    }
}
