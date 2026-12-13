package com.antcolonies.savanna.block;

import com.mojang.serialization.MapCodec;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * What lies round the dead leadwoods (Neon's {@code leadwood_dead_stump} and {@code leadwood_bark_curls}, each two
 * pictures turned four ways by the place): the stub of a tree long gone, which is in the way, and curls of shed bark,
 * which everything walks over. They stand on any firm top and drop when it goes.
 */
public class LeadwoodLitterBlock extends Block {
    public static final MapCodec<LeadwoodLitterBlock> CODEC = simpleCodec(p -> new LeadwoodLitterBlock(p, true));
    private static final VoxelShape STUMP = Block.box(2, 0, 2, 14, 14, 14), CURLS = Block.box(1, 0, 2, 15, 2, 14);

    private final boolean stump;

    public LeadwoodLitterBlock(Properties properties, boolean stump) {
        super(properties);
        this.stump = stump;
    }

    @Override
    protected MapCodec<? extends Block> codec() {
        return CODEC;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return stump ? STUMP : CURLS;
    }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        return level.getBlockState(pos.below()).isFaceSturdy(level, pos.below(), Direction.UP);
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction direction, BlockState neighbor, LevelAccessor level, BlockPos pos, BlockPos neighborPos) {
        return direction == Direction.DOWN && !canSurvive(state, level, pos) ? Blocks.AIR.defaultBlockState()
                : super.updateShape(state, direction, neighbor, level, pos, neighborPos);
    }
}
