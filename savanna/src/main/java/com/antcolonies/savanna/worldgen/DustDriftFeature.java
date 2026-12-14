package com.antcolonies.savanna.worldgen;

import com.antcolonies.savanna.block.CubeWoodBlock;
import com.antcolonies.savanna.block.HollowLogBlock;
import com.antcolonies.savanna.block.ground.DustDriftBlock;
import com.antcolonies.savanna.block.stone.BoulderBlock;
import com.antcolonies.savanna.registry.GroundBlocks;
import com.mojang.serialization.Codec;

import java.util.concurrent.atomic.AtomicInteger;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;

/**
 * Lays the deadwood flats' still dust piles by the one rule ({@link DustDrifts}), once per chunk: after the ground, the bones and
 * the boulders, before the last grass. Only on the flats' own bare ground, so they thin out by themselves where the gold grass
 * begins, and none lies in a dried pan.
 *
 * <p>A pile may lie over a chunk's edge from its rock. The chunk looks upwind into its neighbours for its own columns, and at the
 * {@link DustDrifts#REACH} blocks downwind of it as well: a neighbour made earlier looked before this chunk's rocks were there.
 * A neighbour not made yet still has plain grass for ground and is left for its own turn. So the dust comes out the same
 * whichever chunk is first.
 */
public class DustDriftFeature extends Feature<NoneFeatureConfiguration> {
    /** Columns with dust, counted as new land is made, for the checks. */
    public static final AtomicInteger LAID = new AtomicInteger();

    public DustDriftFeature(Codec<NoneFeatureConfiguration> codec) {
        super(codec);
    }

    @Override
    public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> context) {
        return lay(context.level(), context.origin().getX() & ~15, context.origin().getZ() & ~15) > 0;
    }

    /** Lays the dust of the chunk whose corner is {@code x0, z0} and of its rocks over its edge; how many columns it changed. */
    public static int lay(WorldGenLevel level, int x0, int z0) {
        Direction lee = DrylandsWind.LEE, side = lee.getClockWise();
        int alongX = Math.abs(side.getStepX()), alongZ = Math.abs(side.getStepZ()), laid = 0; // (one block to either side: what stands aslant upwind counts too)
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos(), look = new BlockPos.MutableBlockPos();
        DustDrifts.Land land = (x, y, z) -> stops(level.getBlockState(look.set(x, y, z)));
        for (int x = x0 + Math.min(0, DustDrifts.REACH * lee.getStepX()) - alongX; x < x0 + 16 + Math.max(0, DustDrifts.REACH * lee.getStepX()) + alongX; x++) {
            for (int z = z0 + Math.min(0, DustDrifts.REACH * lee.getStepZ()) - alongZ; z < z0 + 16 + Math.max(0, DustDrifts.REACH * lee.getStepZ()) + alongZ; z++) {
                int y = DryGroundFeature.grassTop(level, at, x, z) + 1;
                if (y == Integer.MIN_VALUE + 1 || !GroundBlocks.onFlats(level.getBlockState(at.set(x, y - 1, z)))) {
                    continue;
                }
                BlockState there = level.getBlockState(at.set(x, y, z));
                int layers = DriedPan.open(there) ? DustDrifts.layers(level.getSeed(), x, y, z, land) : 0;
                if (layers > DustDriftBlock.layers(there)) {
                    level.setBlock(at, GroundBlocks.DUST_DRIFT.get().defaultBlockState().setValue(DustDriftBlock.LAYERS, layers), Block.UPDATE_CLIENTS);
                    if (!there.isAir() && level.getBlockState(at.set(x, y + 1, z)).is(there.getBlock())) {
                        level.setBlock(at, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS); // a tall plant's upper half
                    }
                    laid++;
                }
            }
        }
        LAID.addAndGet(laid);
        return laid;
    }

    /** Boulders and dead wood stop the wind, and the ground where it stands a block higher; bones, litter, plants and leaves do not. */
    static DustDrifts.Stops stops(BlockState state) {
        if (state.isAir()) {
            return DustDrifts.Stops.NOTHING;
        }
        return state.getBlock() instanceof BoulderBlock ? DustDrifts.Stops.ROCK
                : state.getBlock() instanceof CubeWoodBlock || state.getBlock() instanceof HollowLogBlock || state.is(BlockTags.LOGS) ? DustDrifts.Stops.WOOD
                : state.is(BlockTags.DIRT) || state.is(BlockTags.SAND) || state.is(BlockTags.BASE_STONE_OVERWORLD) ? DustDrifts.Stops.GROUND
                : DustDrifts.Stops.NOTHING;
    }
}
