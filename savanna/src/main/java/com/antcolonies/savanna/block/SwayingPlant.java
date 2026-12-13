package com.antcolonies.savanna.block;

import org.jetbrains.annotations.Nullable;

import com.antcolonies.savanna.block.bush.PlantGuardBlock;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;

/**
 * A plant that bends from its foot, as the client draws it ({@code client/LilySway}): the lilies and woodland flowers when a body
 * brushes them, our grass when a tumbleweed rolls through it, and all of them in a dust devil's wind ({@code client/PlantWind}). What
 * it answers here is only how it is built; when and how far it bends is the client's.
 */
public interface SwayingPlant {
    /** How it moves: the river lily's soft whip, the impala lily's stiff shudder, or a tuft of grass. */
    enum Feel {
        SOFT, STIFF, GRASS
    }

    Feel feel();

    /** Whether it bends at all. */
    default boolean sways() {
        return true;
    }

    /** How tall its leaves are drawn (blocks): so high a point moves the whole way, one at its foot not at all. */
    double swayTop(BlockState state);

    /** How far its leaves reach out from its foot (blocks). */
    double swaySpread(BlockState state);

    /** Whether the wind may tear a dry straw off it. */
    default boolean strawy(BlockState state) {
        return false;
    }

    /** The block a swaying plant stands in, its lowest, from any block of it (a guard's or a tall tuft's upper half too); null if none is there. */
    @Nullable
    static BlockPos foot(BlockPos at, BlockState state) {
        if (state.getBlock() instanceof PlantGuardBlock) {
            return PlantGuardBlock.root(at, state);
        }
        if (!(state.getBlock() instanceof SwayingPlant)) {
            return null;
        }
        return two(state) && state.getValue(BlockStateProperties.DOUBLE_BLOCK_HALF) == DoubleBlockHalf.UPPER ? at.below() : at.immutable();
    }

    /** Whether it is two blocks, each with a model of its own (tall grass). */
    static boolean two(BlockState state) {
        return state.hasProperty(BlockStateProperties.DOUBLE_BLOCK_HALF);
    }
}
