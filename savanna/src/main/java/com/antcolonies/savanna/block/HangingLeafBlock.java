package com.antcolonies.savanna.block;

import com.mojang.serialization.MapCodec;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/** Leaves hanging singly from the crown over them, gone with it (a rock fig's). */
public class HangingLeafBlock extends AcaciaHangingBlock {
    public static final MapCodec<HangingLeafBlock> CODEC = simpleCodec(HangingLeafBlock::new);

    public HangingLeafBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected MapCodec<? extends Block> codec() {
        return CODEC;
    }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        BlockState over = level.getBlockState(pos.above());
        return over.is(BlockTags.LEAVES) || over.getBlock() instanceof GrownLimbBlock;
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction side, BlockState beside, LevelAccessor level, BlockPos pos, BlockPos besidePos) {
        return side == Direction.UP && !canSurvive(state, level, pos) ? Blocks.AIR.defaultBlockState() : super.updateShape(state, side, beside, level, pos, besidePos);
    }
}
