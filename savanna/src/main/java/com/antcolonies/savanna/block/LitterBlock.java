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
 * What lies loose on the dry lands' ground (Neon's kits: the savanna's cobbles, the dead leadwoods' stumps and shed bark,
 * old bones), each a few pictures turned by its place. It lies on any firm top and drops when that goes. Whether it is in
 * the way is its properties' to say ({@code noCollission}: everything walks over it, so no insect or animal gets stuck on
 * one). A growing tree takes its place ({@code worldgen/TreePlacer}).
 */
public class LitterBlock extends Block {
    public static final MapCodec<LitterBlock> CODEC = simpleCodec(p -> new LitterBlock(p, Block.box(1, 0, 1, 15, 2, 15)));

    private final VoxelShape shape;

    public LitterBlock(Properties properties, VoxelShape shape) {
        super(properties);
        this.shape = shape;
    }

    @Override
    protected MapCodec<? extends Block> codec() {
        return CODEC;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return shape;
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
