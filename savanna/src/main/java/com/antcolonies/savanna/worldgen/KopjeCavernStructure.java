package com.antcolonies.savanna.worldgen;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

import org.jetbrains.annotations.Nullable;

import com.antcolonies.savanna.SavannaMod;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement;

import com.antcolonies.debug.Perf;
import com.antcolonies.savanna.registry.SavannaStructures;
import com.antcolonies.savanna.worldgen.kopje.KopjeCavernPlacer;
import com.antcolonies.savanna.worldgen.kopje.KopjeCavernShape;
import com.mojang.serialization.MapCodec;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.LegacyRandomSource;
import net.minecraft.world.level.levelgen.WorldgenRandom;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureType;

/**
 * Shallow Kopje Caverns in new land ({@code data/antcolonies/worldgen/structure_set/kopje_caverns.json},
 * Step 7): up to three shallow granite cavern networks to a whole rocky steppe, one of each kind, apart ({@link #chosen}), piercing cleanly
 * through the surface with granite-rimmed Sun-Shaft Sinkholes &amp; walkable ramps even though vanilla
 * caves/ravines remain roofed by {@link CaveRoof}.
 */
public class KopjeCavernStructure extends Structure {
    public static final MapCodec<KopjeCavernStructure> CODEC = simpleCodec(KopjeCavernStructure::new);
    /** Minimum distance inside the Rocky Steppe so caverns never cut across biome borders. */
    private static final double MIN_INTO_STEPPE = 45.0;
    /** Maximum terrain slope across the skylight/entry footprint. */
    private static final int MAX_UNEVEN = 5;
    /** How far a hero kopje's and a tor's rock reaches from its middle, and the ground kept free between it and a cavern. */
    private static final int HERO_ROCK = 11, TOR_ROCK = 8, CLEAR = 6;

    public KopjeCavernStructure(StructureSettings settings) {
        super(settings);
    }

    @Override
    public StructureType<?> type() {
        return SavannaStructures.KOPJE_CAVERN.get();
    }

    /** A whole steppe has so many caverns (docs/plans/whole-steppes.md, step 4; the page's rule, tools/drylands/steppe_land/openings.js), so far apart, so far from its big caves. */
    public static final int A_STEPPE = 3, APART = 170, FROM_CAVE = 110;
    private static final KopjeCavernShape.Archetype[] KINDS = {KopjeCavernShape.Archetype.SUN_CASCADE_SYSTEM, KopjeCavernShape.Archetype.TWIN_SINKHOLE_CROSSING,
            KopjeCavernShape.Archetype.GROTTO_DEEP_SANCTUARY};

    /** One of a steppe's caverns: the chunk of the grid it is planned from, and what is set there. */
    record Chosen(ChunkPos chunk, KopjeCavernPiece piece) {
    }

    /** The steppe a spot lies so far inside, or null. */
    private static Steppes.@Nullable Steppe steppe(Steppes all, int x, int z) {
        for (Steppes.Steppe s : all.near(x, z)) {
            if (-s.outside(x, z) >= MIN_INTO_STEPPE) {
                return s;
            }
        }
        return null;
    }

    /**
     * A steppe's caverns: of the grid's chunks inside it, taken in an order of their own, the first three where one fits that lie apart and
     * off its big caves, one of each kind. Worked out once for a steppe.
     */
    private static List<Chosen> chosen(GenerationContext context, Steppes.Steppe s) {
        HighlandCaves caves = Highland.caves(context.randomState());
        var set = context.registryAccess().registryOrThrow(Registries.STRUCTURE_SET).get(ResourceLocation.fromNamespaceAndPath(SavannaMod.MODID, "kopje_caverns"));
        if (caves == null || set == null || !(set.placement() instanceof RandomSpreadStructurePlacement grid)) {
            return List.of();
        }
        List<Chosen> kept = caves.caverns.get(s);
        if (kept == null) {
            synchronized (caves.caverns) {
                kept = caves.caverns.get(s);
                if (kept == null) {
                    int wide = 16 * grid.spacing(), far = (int) (s.r * 1.35) + 40;
                    List<ChunkPos> places = new ArrayList<>();
                    for (int gx = Math.floorDiv(s.x - far, wide); gx <= Math.floorDiv(s.x + far, wide); gx++) {
                        for (int gz = Math.floorDiv(s.z - far, wide); gz <= Math.floorDiv(s.z + far, wide); gz++) {
                            ChunkPos chunk = grid.getPotentialStructureChunk(context.seed(), gx * grid.spacing(), gz * grid.spacing());
                            if (-s.outside(chunk.getMiddleBlockX(), chunk.getMiddleBlockZ()) >= MIN_INTO_STEPPE) {
                                places.add(chunk);
                            }
                        }
                    }
                    places.sort(Comparator.comparingDouble((ChunkPos c) -> Highland.hash(c.x, c.z, 603)).thenComparingInt(c -> c.x).thenComparingInt(c -> c.z));
                    List<HighlandCaves.Cave> big = HighlandCaveStructure.of(context.registryAccess(), context.biomeSource(), context.randomState(), context.seed(), s);
                    int first = (int) (Highland.hash(s.x, s.z, 602) * 3);
                    List<Chosen> made = new ArrayList<>();
                    for (ChunkPos chunk : places) {
                        if (made.size() >= A_STEPPE) {
                            break;
                        }
                        int x = chunk.getMiddleBlockX(), z = chunk.getMiddleBlockZ();
                        if (made.stream().anyMatch(o -> Math.hypot(o.chunk.getMiddleBlockX() - x, o.chunk.getMiddleBlockZ() - z) < APART)
                                || big.stream().anyMatch(b -> Math.hypot(b.x() - x, b.z() - z) < FROM_CAVE)) {
                            continue;
                        }
                        KopjeCavernPiece piece = plan(context, chunk, KINDS[(first + made.size()) % 3]);
                        if (piece != null) {
                            made.add(new Chosen(chunk, piece));
                        }
                    }
                    caves.caverns.put(s, kept = List.copyOf(made));
                }
            }
        }
        return kept;
    }

    /** Whether one of the caverns lies under a spot, or in the 8 blocks round it its box counts (a baobab stands on none, review R17-5). */
    static boolean under(GenerationContext context, int x, int z) {
        Steppes all = Steppes.of(context.randomState().sampler());
        if (all != null) {
            for (Steppes.Steppe s : all.near(x, z)) {
                for (Chosen c : s.outside(x, z) < 0 ? chosen(context, s) : List.<Chosen>of()) { // (they lie well inside)
                    BoundingBox box = c.piece.getBoundingBox();
                    if (x >= box.minX() && x <= box.maxX() && z >= box.minZ() && z <= box.maxZ()) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    @Override
    protected Optional<GenerationStub> findGenerationPoint(GenerationContext context) {
        long start = System.nanoTime();
        try {
            ChunkPos chunk = context.chunkPos();
            Steppes all = Steppes.of(context.randomState().sampler());
            Steppes.Steppe s = all == null ? null : steppe(all, chunk.getMiddleBlockX(), chunk.getMiddleBlockZ());
            if (s == null) {
                return Optional.empty();
            }
            for (Chosen c : chosen(context, s)) {
                if (c.chunk.equals(chunk)) {
                    BlockPos at = c.piece.getBoundingBox().getCenter();
                    return Optional.of(new GenerationStub(new BlockPos(chunk.getMiddleBlockX(), at.getY(), chunk.getMiddleBlockZ()), builder -> builder.addPiece(c.piece)));
                }
            }
            return Optional.empty();
        } finally {
            Perf.newLand(Perf.NewLand.PLANNING, System.nanoTime() - start);
        }
    }

    /** The cavern a chunk of the grid would take, the land looked at; null: none fits there. */
    private static @Nullable KopjeCavernPiece plan(GenerationContext context, ChunkPos chunk, KopjeCavernShape.Archetype archetype) {
        {
            int cx = chunk.getMiddleBlockX();
            int cz = chunk.getMiddleBlockZ();
            var sampler = context.randomState().sampler();
            if (Drylands.intoSteppe(sampler, cx, cz) < MIN_INTO_STEPPE || Highland.riverWithin(context.randomState(), cx, cz, 28 + 14)) {
                return null; // (not under a river either)
            }
            if (HighlandCaveStructure.under(context.registryAccess(), context.biomeSource(), context.randomState(), context.seed(), cx, cz, 28, 60)) {
                return null; // (nor into one of the highland's own caves)
            }

            // Confirm biome stays rocky_steppe across the cavern footprint and avoids pans/water
            for (int dx = -16; dx <= 16; dx += 16) {
                for (int dz = -16; dz <= 16; dz += 16) {
                    if (!SiteBiomes.at(context.biomeSource(), sampler, cx + dx, cz + dz).is(Drylands.ROCKY_STEPPE)) {
                        return null;
                    }
                }
            }
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    if (PanSites.site(context.biomeSource(), sampler, context.seed(), chunk.x + dx, chunk.z + dz)) {
                        return null;
                    }
                }
            }

            WorldgenRandom rng = new WorldgenRandom(new LegacyRandomSource(0L));
            rng.setLargeFeatureSeed(context.seed() ^ 0x4B4F504A45L, chunk.x, chunk.z);
            int cavernSeed = rng.nextInt(1_000_000) + 1;
            int turn = rng.nextInt(4);

            // Anchor cavern centered on chunk middle
            int halfX = (turn & 1) == 0 ? KopjeCavernShape.SX / 2 : KopjeCavernShape.SZ / 2;
            int halfZ = (turn & 1) == 0 ? KopjeCavernShape.SZ / 2 : KopjeCavernShape.SX / 2;
            int ox = cx - halfX;
            int oz = cz - halfZ;

            // No kopje's rock over any part of it (the page's rule, openings.js: 6 blocks clear of it; review R17-5)
            for (var kp : KopjeStructure.near(context.registryAccess(), context.seed(), context.randomState(), cx, cz, KopjeCavernShape.SX / 2 + HERO_ROCK + CLEAR)) {
                if (Math.hypot(Math.max(0, Math.abs(kp.x() - cx) - halfX), Math.max(0, Math.abs(kp.z() - cz) - halfZ)) < (kp.pick().kind().hero ? HERO_ROCK : TOR_ROCK) + CLEAR) {
                    return null;
                }
            }

            // Measure surface ground across footprint & reject water or steep cliffs
            int[] xs = {cx, ox + 6, ox + halfX * 2 - 6, ox + 6, ox + halfX * 2 - 6};
            int[] zs = {cz, oz + 6, oz + 6, oz + halfZ * 2 - 6, oz + halfZ * 2 - 6};
            GroundHeights.warm(context.chunkGenerator(), context.heightAccessor(), context.randomState(), xs, zs);
            int low = Integer.MAX_VALUE, high = Integer.MIN_VALUE;
            for (int i = 0; i < xs.length; i++) {
                int surf = GroundHeights.at(context.chunkGenerator(), xs[i], zs[i], Heightmap.Types.WORLD_SURFACE_WG, context.heightAccessor(), context.randomState());
                int floor = GroundHeights.at(context.chunkGenerator(), xs[i], zs[i], Heightmap.Types.OCEAN_FLOOR_WG, context.heightAccessor(), context.randomState());
                if (surf != floor || surf < context.chunkGenerator().getSeaLevel() - 1) {
                    return null;
                }
                low = Math.min(low, surf);
                high = Math.max(high, surf);
            }
            if (high - low > MAX_UNEVEN) {
                return null;
            }

            // Anchor SURF_Y right at ground level (low - 1 so skylight rim hugs the terrain cleanly!)
            BlockPos origin = new BlockPos(ox, low - 1, oz);
            return new KopjeCavernPiece(archetype, cavernSeed, turn, origin);
        }
    }
}
