package com.antcolonies.savanna.worldgen;

import java.util.Optional;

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
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureType;

/**
 * Shallow Kopje Caverns in new land ({@code data/antcolonies/worldgen/structure_set/kopje_caverns.json},
 * Step 7): spawns 3 to 5 interconnected shallow granite cavern networks per Rocky Steppe, piercing cleanly
 * through the surface with granite-rimmed Sun-Shaft Sinkholes &amp; walkable ramps even though vanilla
 * caves/ravines remain roofed by {@link CaveRoof}.
 */
public class KopjeCavernStructure extends Structure {
    public static final MapCodec<KopjeCavernStructure> CODEC = simpleCodec(KopjeCavernStructure::new);
    /** Minimum distance inside the Rocky Steppe so caverns never cut across biome borders. */
    private static final double MIN_INTO_STEPPE = 24.0;
    /** Maximum terrain slope across the skylight/entry footprint. */
    private static final int MAX_UNEVEN = 5;

    public KopjeCavernStructure(StructureSettings settings) {
        super(settings);
    }

    @Override
    public StructureType<?> type() {
        return SavannaStructures.KOPJE_CAVERN.get();
    }

    @Override
    protected Optional<GenerationStub> findGenerationPoint(GenerationContext context) {
        long start = System.nanoTime();
        try {
            ChunkPos chunk = context.chunkPos();
            int cx = chunk.getMiddleBlockX();
            int cz = chunk.getMiddleBlockZ();
            var sampler = context.randomState().sampler();
            if (Drylands.intoSteppe(sampler, cx, cz) < MIN_INTO_STEPPE || Highland.riverWithin(context.randomState(), cx, cz, 28 + 14)) {
                return Optional.empty(); // (not under a river either)
            }
            if (HighlandCaveStructure.under(context.registryAccess(), context.biomeSource(), context.randomState(), context.seed(), cx, cz, 28, 60)) {
                return Optional.empty(); // (nor into one of the highland's own caves)
            }

            // Confirm biome stays rocky_steppe across the cavern footprint and avoids pans/water
            for (int dx = -16; dx <= 16; dx += 16) {
                for (int dz = -16; dz <= 16; dz += 16) {
                    if (!SiteBiomes.at(context.biomeSource(), sampler, cx + dx, cz + dz).is(Drylands.ROCKY_STEPPE)) {
                        return Optional.empty();
                    }
                }
            }
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    if (PanSites.site(context.biomeSource(), sampler, context.seed(), chunk.x + dx, chunk.z + dz)) {
                        return Optional.empty();
                    }
                }
            }

            WorldgenRandom rng = new WorldgenRandom(new LegacyRandomSource(0L));
            rng.setLargeFeatureSeed(context.seed() ^ 0x4B4F504A45L, chunk.x, chunk.z);
            int cavernSeed = rng.nextInt(1_000_000) + 1;
            int turn = rng.nextInt(4);

            // Avoid colliding directly with a Kopje's boulder footprint (< 18b), and pick Grotto Deep Sanctuary when near one (18..40b)
            double closestKopje = Double.POSITIVE_INFINITY;
            for (var kp : KopjeStructure.near(context.registryAccess(), context.seed(), context.randomState(), cx, cz, 40)) {
                closestKopje = Math.min(closestKopje, Math.hypot(kp.x() - cx, kp.z() - cz));
            }
            if (closestKopje < 18.0) {
                return Optional.empty();
            }
            KopjeCavernShape.Archetype archetype = closestKopje <= 40.0
                    ? KopjeCavernShape.Archetype.GROTTO_DEEP_SANCTUARY
                    : (rng.nextDouble() < 0.60 ? KopjeCavernShape.Archetype.SUN_CASCADE_SYSTEM : KopjeCavernShape.Archetype.TWIN_SINKHOLE_CROSSING);

            // Anchor cavern centered on chunk middle
            int halfX = (turn & 1) == 0 ? KopjeCavernShape.SX / 2 : KopjeCavernShape.SZ / 2;
            int halfZ = (turn & 1) == 0 ? KopjeCavernShape.SZ / 2 : KopjeCavernShape.SX / 2;
            int ox = cx - halfX;
            int oz = cz - halfZ;

            // Measure surface ground across footprint & reject water or steep cliffs
            int[] xs = {cx, ox + 6, ox + halfX * 2 - 6, ox + 6, ox + halfX * 2 - 6};
            int[] zs = {cz, oz + 6, oz + 6, oz + halfZ * 2 - 6, oz + halfZ * 2 - 6};
            GroundHeights.warm(context.chunkGenerator(), context.heightAccessor(), context.randomState(), xs, zs);
            int low = Integer.MAX_VALUE, high = Integer.MIN_VALUE;
            for (int i = 0; i < xs.length; i++) {
                int surf = GroundHeights.at(context.chunkGenerator(), xs[i], zs[i], Heightmap.Types.WORLD_SURFACE_WG, context.heightAccessor(), context.randomState());
                int floor = GroundHeights.at(context.chunkGenerator(), xs[i], zs[i], Heightmap.Types.OCEAN_FLOOR_WG, context.heightAccessor(), context.randomState());
                if (surf != floor || surf < context.chunkGenerator().getSeaLevel() - 1) {
                    return Optional.empty();
                }
                low = Math.min(low, surf);
                high = Math.max(high, surf);
            }
            if (high - low > MAX_UNEVEN) {
                return Optional.empty();
            }

            // Anchor SURF_Y right at ground level (low - 1 so skylight rim hugs the terrain cleanly!)
            BlockPos origin = new BlockPos(ox, low - 1, oz);
            KopjeCavernPiece piece = new KopjeCavernPiece(archetype, cavernSeed, turn, origin);
            return Optional.of(new GenerationStub(new BlockPos(cx, low, cz), builder -> builder.addPiece(piece)));
        } finally {
            Perf.newLand(Perf.NewLand.PLANNING, System.nanoTime() - start);
        }
    }
}
