package com.antcolonies.savanna.block;

import com.mojang.serialization.MapCodec;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;

/** A river willow's leaves hanging in strings, one to three blocks, each from the one over it, the last thin out ({@code tip}); cut one and those under it go. */
public class WillowDrapeBlock extends HangingLeafBlock {
    public static final MapCodec<WillowDrapeBlock> CODEC = simpleCodec(WillowDrapeBlock::new);
    public static final BooleanProperty TIP = BooleanProperty.create("tip");

    public WillowDrapeBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(TIP, true));
    }

    @Override
    protected MapCodec<? extends Block> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(TIP);
    }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        return level.getBlockState(pos.above()).is(this) || super.canSurvive(state, level, pos);
    }
}
