package com.antcolonies.savanna.worldgen;

import com.antcolonies.savanna.block.ground.Turf;
import java.util.ArrayList;
import java.util.List;

import javax.annotation.Nullable;

import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.animal.KingBaboonSpiderEntity;
import com.antcolonies.savanna.animal.LandShares;
import com.antcolonies.savanna.animal.SpiderBurrow;
import com.antcolonies.savanna.registry.SavannaEntities;
import com.mojang.serialization.Codec;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.biome.Climate;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;

/**
 * New land's king baboon spiders (2026-12-05, {@code docs/plans/spiders-in-the-world.md} step 2): a burrow dug whole with a
 * grown spider resting in its chamber, laid with the land and kept for good (as the warthogs, buffalo, lions and eagles
 * are), never from the world's spawner. A site is a chunk of open savanna (not the floodplain, which floods, nor the river)
 * in a big savanna, about one to every {@link #APART} blocks (the shared site spacing, {@link RiverSites}), never a warthog
 * site's chunk (their burrows are dug in the same step). On a site: up to {@link #TRIES} spots in the chunk, each a grass
 * block with flat ground round it (the mouth and its 8 neighbours at one height, so the silk ring lies whole, as on the
 * approved page), at least {@link #FROM_MOUNDS} blocks from where a termite mound will stand, where the burrow fits
 * ({@link SpiderBurrow#unfit}: solid earth round the shaft and chamber); the chamber's way the first of the four, from a
 * random start, that fits. Laid at night, the spider comes up and sits at once (its den's own clock). Numbers my picks.
 */
public class SpiderBurrowFeature extends Feature<NoneFeatureConfiguration> {
    /** No two sites nearer than this (blocks): about one burrow to a square 64 on a side. */
    public static final int APART = 64;
    /** A site tries this many spots in its chunk at most. */
    static final int TRIES = 24;
    /** Spots keep this far inside the chunk (blocks): the silk ring and the chamber reach 1 block round the mouth. */
    static final int EDGE = 2;
    /** A burrow keeps this far from where a termite mound will stand (blocks; the warthogs' keep-off: a mound would bury it). */
    public static final int FROM_MOUNDS = WarthogFamilyFeature.FROM_MOUNDS;

    private static final RiverSites SITES = new RiverSites(APART, 0x7370696465727321L, SpiderBurrowFeature::candidate);

    public SpiderBurrowFeature(Codec<NoneFeatureConfiguration> codec) {
        super(codec);
    }

    /** Whether the chunk {@code cx, cz} is a spider burrow site (its land's share of them, {@link LandShares}). */
    public static boolean site(BiomeSource biomes, Climate.Sampler sampler, long seed, int cx, int cz) {
        return SITES.site(biomes, sampler, seed, cx, cz) && LandShares.lays(SavannaEntities.KING_BABOON_SPIDER.get(),
                SavannaLands.at(biomes, sampler, cx * 16 + 8, cz * 16 + 8), seed, cx, cz);
    }

    /** Whether a chunk may hold a site, by the noise alone: its middle open savanna in a big savanna, not a warthog site. */
    static boolean candidate(BiomeSource biomes, Climate.Sampler sampler, long seed, int cx, int cz) {
        int x = cx * 16 + 8, z = cz * 16 + 8;
        return land(SiteBiomes.at(biomes, sampler, x, z)) && BigSavanna.livesAt(biomes, sampler, x, z)
                && !WarthogFamilyFeature.site(biomes, sampler, seed, cx, cz);
    }

    /** Land these spiders live on, by the lands' table. */
    public static boolean land(Holder<Biome> biome) {
        return LandShares.lives(SavannaEntities.KING_BABOON_SPIDER.get(), biome);
    }

    @Override
    public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> context) {
        WorldGenLevel level = context.level();
        int x0 = context.origin().getX() & ~15, z0 = context.origin().getZ() & ~15;
        Holder<Biome> here = level.getBiome(new BlockPos(x0 + 8, level.getSeaLevel(), z0 + 8));
        if (!land(here) || !BigSavanna.lives(level.getLevel(), here, x0 + 8, z0 + 8)) {
            return false;
        }
        var source = level.getLevel().getChunkSource();
        if (!site(source.getGenerator().getBiomeSource(), source.randomState().sampler(), level.getSeed(), x0 >> 4, z0 >> 4)) {
            return false;
        }
        KingBaboonSpiderEntity spider = lay(level, context.random(), x0, z0);
        SavannaMod.LOGGER.info("[world animals] spider burrow site at {} {}: {}", x0 + 8, z0 + 8,
                spider == null ? "no spot fits" : "laid at " + spider.blockPosition().toShortString());
        return spider != null;
    }

    /**
     * Digs a burrow on the first spot that fits in the chunk whose corner is {@code x0, z0} and lays its spider; the spider,
     * or null when no spot fits. Also the game tests' way in.
     */
    @Nullable
    public static KingBaboonSpiderEntity lay(WorldGenLevel level, RandomSource random, int x0, int z0) {
        List<int[]> spots = new ArrayList<>();
        for (int x = x0 + EDGE; x <= x0 + 15 - EDGE; x++) {
            for (int z = z0 + EDGE; z <= z0 + 15 - EDGE; z++) {
                spots.add(new int[] {x, z});
            }
        }
        java.util.Collections.shuffle(spots, new java.util.Random(random.nextLong()));
        int tried = 0;
        for (int[] spot : spots) {
            if (tried >= TRIES) {
                break;
            }
            if (WarthogFamilyFeature.nearMound(level, spot[0], spot[1])) {
                continue;                                // (kept off a mound place: not a try, so a site half by one still finds a spot)
            }
            tried++;
            SpiderBurrow.Site site = fits(level, random, spot[0], spot[1]);
            if (site != null) {
                SpiderBurrow.lay(level, site, Block.UPDATE_CLIENTS);
                return KingBaboonSpiderEntity.inBurrow(level, site, MobSpawnType.CHUNK_GENERATION);
            }
        }
        return null;
    }

    /**
     * The burrow whose mouth is the ground at a column, if one fits there: a grass block with the ground round it flat, the
     * chamber's way the first of the four that fits; else null. (The mounds' keep-off is asked first, by {@link #lay}.)
     */
    @Nullable
    static SpiderBurrow.Site fits(WorldGenLevel level, RandomSource random, int x, int z) {
        int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
        BlockPos feet = new BlockPos(x, y, z);
        if (!Turf.is(level.getBlockState(feet.below()))) {
            return null;
        }
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                if (level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x + dx, z + dz) != y) {
                    return null;                         // not flat: the silk ring would not lie whole
                }
            }
        }
        int first = random.nextInt(4);
        for (int k = 0; k < 4; k++) {
            SpiderBurrow.Site site = SpiderBurrow.Site.under(feet, Direction.from2DDataValue((first + k) % 4));
            if (SpiderBurrow.unfit(level, site) == null) {
                return site;
            }
        }
        return null;
    }
}
