package com.antcolonies.savanna.block;

import com.antcolonies.savanna.registry.SteppeTreeBlocks;
import com.mojang.serialization.MapCodec;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.BushBlock;
import net.minecraft.world.level.block.state.BlockState;

/** A rock fig's seedling: it takes root in bare rock as well as in soil. */
public class RockSeedlingBlock extends TreeSeedlingBlock {
    public static final MapCodec<RockSeedlingBlock> CODEC = simpleCodec(RockSeedlingBlock::new);

    public RockSeedlingBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected MapCodec<? extends BushBlock> codec() {
        return CODEC;
    }

    @Override
    protected boolean mayPlaceOn(BlockState state, BlockGetter level, BlockPos pos) {
        return state.is(SteppeTreeBlocks.ROOTS_IN_ROCK) || super.mayPlaceOn(state, level, pos);
    }
}
