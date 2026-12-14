package com.antcolonies.savanna.block;

import com.mojang.serialization.MapCodec;

import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;

/** The thornveld's twigs (Neon's four): a forked stick, a black thorn's, a mopane's with dry leaves still on, a bundle of bleached sticks. */
public class TwigsBlock extends LitterBlock {
    public static final MapCodec<TwigsBlock> CODEC = simpleCodec(TwigsBlock::new);
    public static final IntegerProperty VARIANT = IntegerProperty.create("variant", 0, 3);
    public static final int FORK = 0, THORN = 1, MOPANE = 2, BLEACHED = 3;

    public TwigsBlock(Properties properties) {
        super(properties, Block.box(1, 0, 1, 15, 2, 15));
        registerDefaultState(defaultBlockState().setValue(VARIANT, FORK));
    }

    @Override
    protected MapCodec<? extends Block> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(VARIANT);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(VARIANT, context.getLevel().getRandom().nextInt(4));
    }
}
