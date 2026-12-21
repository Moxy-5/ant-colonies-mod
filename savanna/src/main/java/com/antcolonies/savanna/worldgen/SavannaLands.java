package com.antcolonies.savanna.worldgen;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.QuartPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BiomeTags;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.biome.Climate;

/**
 * Which land a spot is in ({@code docs/plans/animal-lands.md}, step 2): the one place that answers it, for the seven savanna
 * lands and the two rivers. Who lives in which is {@code animal/LandShares}, which asks here. A new land is added here and
 * gets its column there; nothing else has to know.
 */
public final class SavannaLands {
    /** The savanna's lands, in the order of the table's columns ({@code animal/LandShares}); {@link #NONE}: no land of ours. */
    public enum Land {
        /** Minecraft's own savanna, and any other biome of its savanna tag that is none of ours (its plateau, its windswept hills). */
        WOODLAND,
        OPEN_WOODLAND, FLOODPLAIN,
        /** The gold grass plains (the biome {@code dry_savanna}). */
        GOLD_PLAINS,
        DEADWOOD_FLATS, RED_THORNVELD, ROCKY_STEPPE, SAVANNA_RIVER, STEPPE_RIVER, NONE;

        /** Open savanna: neither a river nor the floodplain. */
        public boolean open() {
            return ordinal() <= ROCKY_STEPPE.ordinal() && this != FLOODPLAIN;
        }

        /** Open savanna something grows on: every open land but the bare deadwood flats. */
        public boolean grassy() {
            return open() && this != DEADWOOD_FLATS;
        }
    }

    private SavannaLands() {
    }

    /** The land a biome is. */
    public static Land of(Holder<Biome> biome) {
        if (biome.is(RiverZones.RIVER)) {
            return Land.SAVANNA_RIVER;
        }
        if (biome.is(Drylands.STEPPE_RIVER)) {
            return Land.STEPPE_RIVER;
        }
        if (!biome.is(BiomeTags.IS_SAVANNA)) {
            return Land.NONE;
        }
        return biome.is(Drylands.DRY_SAVANNA) ? Land.GOLD_PLAINS
                : biome.is(Drylands.OPEN_WOODLAND) ? Land.OPEN_WOODLAND
                : biome.is(Drylands.RED_THORNVELD) ? Land.RED_THORNVELD
                : biome.is(Drylands.ROCKY_STEPPE) ? Land.ROCKY_STEPPE
                : biome.is(Drylands.DEADWOOD_FLATS) ? Land.DEADWOOD_FLATS
                : biome.is(MudSites.FLOODPLAIN) ? Land.FLOODPLAIN : Land.WOODLAND;
    }

    /** The land over a place by the noise alone (no chunks), as new land's sites read it ({@link SiteBiomes}). */
    public static Land at(BiomeSource biomes, Climate.Sampler sampler, int x, int z) {
        return of(SiteBiomes.at(biomes, sampler, x, z));
    }

    /**
     * The land a piece of new land that spans chunks stands in (a tree's foot), from the noise at the spot itself, so every
     * chunk of the piece gets the same answer and none reads a chunk outside its region ({@link BigSavanna#livesInLand}).
     */
    public static Land inLand(ServerLevel level, BlockPos at) {
        return of(level.getChunkSource().getGenerator().getBiomeSource().getNoiseBiome(QuartPos.fromBlock(at.getX()), QuartPos.fromBlock(at.getY()),
                QuartPos.fromBlock(at.getZ()), level.getChunkSource().randomState().sampler()));
    }
}
