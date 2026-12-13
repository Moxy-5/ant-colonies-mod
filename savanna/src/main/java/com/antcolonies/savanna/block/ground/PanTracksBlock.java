package com.antcolonies.savanna.block.ground;

import com.mojang.serialization.MapCodec;

import org.jetbrains.annotations.Nullable;

import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;

/**
 * A dried pan's clay with an animal's prints baked into it (Neon's pictures), pointing the way the animal went
 * ({@link #FACING}): a line of them is a trail. Dug up, the prints are gone and it gives plain clay.
 */
public class PanTracksBlock extends HorizontalDirectionalBlock {
    public static final MapCodec<PanTracksBlock> CODEC = simpleCodec(PanTracksBlock::new);

    public PanTracksBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH));
    }

    @Override
    protected MapCodec<PanTracksBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection());
    }
}
