package com.antcolonies.savanna.block;

import com.mojang.serialization.MapCodec;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * A wisp of leaves, thorns or pods hanging in the cell under a new acacia's leaf (Neon's V2, the remake's step 4): two
 * crossed planes, as the page draws them; gone with the leaf over it (review R18-9: it hung on in the air).
 */
public class AcaciaHangingBlock extends Block {
    public static final MapCodec<AcaciaHangingBlock> CODEC = simpleCodec(AcaciaHangingBlock::new);
    private static final VoxelShape SHAPE = box(2, 1, 2, 14, 16, 14);

    public AcaciaHangingBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected MapCodec<? extends Block> codec() {
        return CODEC;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        BlockState over = level.getBlockState(pos.above());
        return over.is(BlockTags.LEAVES) || over.getBlock() instanceof AcaciaLeavesBlock || over.getBlock() instanceof AcaciaLimbBlock;
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction side, BlockState beside, LevelAccessor level, BlockPos pos, BlockPos besidePos) {
        return side == Direction.UP && !canSurvive(state, level, pos) ? Blocks.AIR.defaultBlockState() : super.updateShape(state, side, beside, level, pos, besidePos);
    }
}
