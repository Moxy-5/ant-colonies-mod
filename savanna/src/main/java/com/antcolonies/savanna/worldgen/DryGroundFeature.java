package com.antcolonies.savanna.worldgen;

import com.antcolonies.savanna.registry.GroundBlocks;
import com.mojang.serialization.Codec;

import net.minecraft.core.BlockPos;
import net.minecraft.tags.BiomeTags;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.biome.Climate;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;

/**
 * New land's dry ground (the drylands, step 2, {@code docs/plans/dry-savanna.md}): once for each chunk of savanna, after
 * everything that shapes the ground (pans, banks, mounds, the big trees) and before the plants, every grass block on
 * top of the ground is given what {@link DryGround} says for its place: straw turf, a bare earth, or left as it is.
 * Only Minecraft's grass block is ever changed (never sand, mud, a mound or a bed under water), and only in savanna
 * land; a floodplain keeps its green.
 *
 * <p>The dryness number is read at the chunk's four corners and slid between them (it changes over hundreds of
 * blocks), so a chunk costs four reads of the humidity, not 256. Turf where the ground steps two blocks or more turns
 * stony. A small plant already standing on a spot that turns bare (grass a neighbouring chunk laid) is taken away.
 */
public class DryGroundFeature extends Feature<NoneFeatureConfiguration> {
    /** How far down from the top of a column the ground is looked for (under a big tree's crown). */
    static final int DOWN = 48;
    /** Turf turns stony where the ground beside it lies this many blocks higher or lower. */
    static final int STEP = 2;

    public DryGroundFeature(Codec<NoneFeatureConfiguration> codec) {
        super(codec);
    }

    @Override
    public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> context) {
        WorldGenLevel level = context.level();
        int x0 = context.origin().getX() & ~15, z0 = context.origin().getZ() & ~15;
        Climate.Sampler sampler = level.getLevel().getChunkSource().randomState().sampler();
        return lay(level, x0, z0, level.getSeed(), Drylands.dryness(sampler, x0, z0), Drylands.dryness(sampler, x0 + 16, z0),
                Drylands.dryness(sampler, x0, z0 + 16), Drylands.dryness(sampler, x0 + 16, z0 + 16), false) > 0;
    }

    /**
     * Lays the dry ground on the 16 by 16 columns from {@code x0, z0}, the dryness number at its four corners given
     * ({@code d10}: at x0 + 16; {@code d01}: at z0 + 16); how many blocks it changed. {@code anyLand}: not only in savanna
     * biomes (the game tests' way in, whose land has no savanna).
     */
    public static int lay(WorldGenLevel level, int x0, int z0, long seed, double d00, double d10, double d01, double d11, boolean anyLand) {
        if (Math.max(Math.max(d00, d10), Math.max(d01, d11)) <= DryGround.STRAW_FROM) {
            return 0; // woodland: nothing to do
        }
        // the grass ground's height in every column of the chunk and one block round it (none: Integer.MIN_VALUE)
        int[] ground = new int[18 * 18];
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
        for (int i = 0; i < 18; i++) {
            for (int j = 0; j < 18; j++) {
                ground[i * 18 + j] = grassTop(level, at, x0 + i - 1, z0 + j - 1);
            }
        }
        int laid = 0;
        for (int dx = 0; dx < 16; dx++) {
            for (int dz = 0; dz < 16; dz++) {
                int y = ground[(dx + 1) * 18 + dz + 1];
                if (y == Integer.MIN_VALUE) {
                    continue;
                }
                double dry = between(d00, d10, d01, d11, dx, dz);
                int x = x0 + dx, z = z0 + dz;
                if (dry <= DryGround.STRAW_FROM || !anyLand && !level.getBiome(at.set(x, y, z)).is(BiomeTags.IS_SAVANNA)) {
                    continue;
                }
                at.set(x, y, z);
                DryGround.Kind kind = DryGround.kind(seed, x, z, dry);
                if (kind == DryGround.Kind.TURF && dry > DryGround.OPEN_FROM && steps(ground, dx + 1, dz + 1, y)) {
                    kind = DryGround.Kind.STONY;
                }
                if (kind == DryGround.Kind.TURF) {
                    if (DryGround.straw(seed, x, z, dry)) {
                        level.setBlock(at, GroundBlocks.STRAW_TURF.get().defaultBlockState(), Block.UPDATE_CLIENTS);
                        laid++;
                    }
                    continue;
                }
                level.setBlock(at, earth(kind), Block.UPDATE_CLIENTS);
                laid++;
                BlockState over = level.getBlockState(at.set(x, y + 1, z));
                if (!over.isAir() && over.canBeReplaced() && over.getFluidState().isEmpty()) {
                    level.setBlock(at, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
                    if (level.getBlockState(at.set(x, y + 2, z)).is(over.getBlock())) {
                        level.setBlock(at, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS); // a tall plant's upper half
                    }
                }
            }
        }
        return laid;
    }

    /** The dryness number inside a chunk, slid between its four corners' (it changes over hundreds of blocks). */
    static double between(double d00, double d10, double d01, double d11, int dx, int dz) {
        double tx = dx / 16.0, tz = dz / 16.0;
        return (d00 * (1 - tx) + d10 * tx) * (1 - tz) + (d01 * (1 - tx) + d11 * tx) * tz;
    }

    /** The bare earth's block. */
    public static BlockState earth(DryGround.Kind kind) {
        return (kind == DryGround.Kind.RED ? GroundBlocks.RED_EARTH : kind == DryGround.Kind.STONY ? GroundBlocks.STONY_EARTH
                : GroundBlocks.OCHRE_EARTH).get().defaultBlockState();
    }

    /**
     * The height of the grass block (or a dry ground laid already) on top of the ground in a column: the first one met going down from the column's top
     * through air, leaves and plants (a crown may hang over it); none ({@link Integer#MIN_VALUE}) if soil, stone, water or
     * anything else solid comes first.
     */
    static int grassTop(WorldGenLevel level, BlockPos.MutableBlockPos at, int x, int z) {
        int top = level.getHeight(Heightmap.Types.WORLD_SURFACE_WG, x, z) - 1;
        for (int y = top; y > top - DOWN; y--) {
            BlockState state = level.getBlockState(at.set(x, y, z));
            if (state.is(Blocks.GRASS_BLOCK) || laid(state)) {
                return y; // laid already: the chunk beside this one (its height still counts for a step), or a bank's turf
            }
            if (state.isAir() || state.is(BlockTags.LEAVES) || state.canBeReplaced() && state.getFluidState().isEmpty()) {
                continue;
            }
            if (!state.getFluidState().isEmpty() || state.is(BlockTags.DIRT) || state.is(BlockTags.SAND)
                    || state.is(BlockTags.BASE_STONE_OVERWORLD)) {
                break;
            }
            // wood, a mound, a nest: on down, the ground may lie under it (a limb over open grass)
        }
        return Integer.MIN_VALUE;
    }

    /** Whether this is one of the dry grounds (straw turf or a bare earth). */
    private static boolean laid(BlockState state) {
        return state.is(GroundBlocks.STRAW_TURF.get()) || state.is(GroundBlocks.RED_EARTH.get()) || state.is(GroundBlocks.OCHRE_EARTH.get())
                || state.is(GroundBlocks.STONY_EARTH.get());
    }

    /** Whether the grass ground of a column beside this one lies {@link #STEP} blocks or more higher or lower. */
    static boolean steps(int[] ground, int i, int j, int y) {
        for (int k = 0; k < 4; k++) {
            int beside = ground[(i + (k == 0 ? 1 : k == 1 ? -1 : 0)) * 18 + j + (k == 2 ? 1 : k == 3 ? -1 : 0)];
            if (beside != Integer.MIN_VALUE && Math.abs(beside - y) >= STEP) {
                return true;
            }
        }
        return false;
    }
}
