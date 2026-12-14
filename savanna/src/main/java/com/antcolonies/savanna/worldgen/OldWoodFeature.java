package com.antcolonies.savanna.worldgen;

import com.antcolonies.savanna.registry.LeadwoodBlocks;
import com.mojang.serialization.Codec;

import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;

/**
 * What is left of the trees that stood out on the deadwood flats long before the last ones ({@code docs/plans/deadwood-flats.md},
 * "Fuller flats"; the user, 2026-12-13): a lone stump in one chunk of {@link #STUMP_ONE_IN}, a curl or two of bark by it, and bark
 * curls on their own in one chunk of {@link #CURLS_ONE_IN}. (The dead trees that still stand have their own round them, {@code
 * tree/leadwood/LeadwoodPlacer#litter}.) Single blocks on the flats' own bare ground, from the depth where the first dead trunks lie.
 */
public class OldWoodFeature extends Feature<NoneFeatureConfiguration> {
    /** My picks: a stump to about 65 by 65 blocks, loose bark to about 60 by 60. */
    static final int STUMP_ONE_IN = 16, CURLS_ONE_IN = 14;
    private static final int TRIES = 8;

    public OldWoodFeature(Codec<NoneFeatureConfiguration> codec) {
        super(codec);
    }

    @Override
    public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> context) {
        WorldGenLevel level = context.level();
        int x0 = context.origin().getX() & ~15, z0 = context.origin().getZ() & ~15;
        return lay(level, context.random(), x0, z0, Drylands.Corners.intoFlats(level.getLevel().getChunkSource().randomState().sampler(), x0, z0)) > 0;
    }

    /** Lays one chunk's old wood (the command's and the tests' way in too); how many pieces. */
    public static int lay(WorldGenLevel level, RandomSource random, int x0, int z0, Drylands.Corners intoFlats) {
        boolean stump = random.nextInt(STUMP_ONE_IN) == 0, curls = random.nextInt(CURLS_ONE_IN) == 0;
        if (!stump && !curls || intoFlats.most() < DeadGroves.FIRST) {
            return 0;
        }
        int set = 0;
        Cover cover = Cover.read(level, x0, z0, 0);
        for (int i = 0; stump && i < TRIES; i++) {
            int x = x0 + random.nextInt(16), z = z0 + random.nextInt(16);
            if (cover.off(x, z, 3) > 3 && put(level, x, z, LeadwoodBlocks.DEAD_STUMP.get().defaultBlockState(), x0, z0, intoFlats)) {
                set += 1 + strewn(level, random, x, z, random.nextInt(3), 3, x0, z0, intoFlats);
                stump = false;
            }
        }
        return curls ? set + strewn(level, random, x0 + random.nextInt(16), z0 + random.nextInt(16), 1 + random.nextInt(3), 4, x0, z0, intoFlats) : set;
    }

    /** Bark curls up to so far round a spot; how many found a place. */
    private static int strewn(WorldGenLevel level, RandomSource random, int x, int z, int count, int far, int x0, int z0, Drylands.Corners intoFlats) {
        int set = 0;
        for (int i = 0; i < 3 * count && set < count; i++) {
            set += put(level, x + Mth.nextInt(random, -far, far), z + Mth.nextInt(random, -far, far), LeadwoodBlocks.BARK_CURLS.get().defaultBlockState(), x0, z0, intoFlats) ? 1 : 0;
        }
        return set;
    }

    private static boolean put(WorldGenLevel level, int x, int z, BlockState wood, int x0, int z0, Drylands.Corners intoFlats) {
        if (x >> 4 != x0 >> 4 || z >> 4 != z0 >> 4 || intoFlats.at(x - x0, z - z0) < DeadGroves.FIRST) {
            return false;
        }
        int ground = BonesFeature.bare(level, x, z);
        return ground != Integer.MIN_VALUE && level.setBlock(new BlockPos(x, ground + 1, z), wood, Block.UPDATE_CLIENTS);
    }
}
