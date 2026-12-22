package com.antcolonies.savanna.block.burrow;

import org.jetbrains.annotations.Nullable;

import com.antcolonies.savanna.animal.SpiderBurrow;
import com.antcolonies.savanna.animal.SpiderDig;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * The spider burrow's shaft below its mouth (the hunt plan's part A1): the same ring of plain earth, open through one side
 * ({@link #FACING}) into the chamber, its light as the mouth's. Broken, it ends the burrow. Breaks to dirt.
 */
public class SpiderBurrowShaftBlock extends Block {
    /** The chamber's way: its open side. */
    public static final DirectionProperty FACING = HorizontalDirectionalBlock.FACING;

    public SpiderBurrowShaftBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.EAST));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SpiderBurrowRing.shaft(state.getValue(FACING));
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        if (!state.is(newState.getBlock())) {
            if (!SpiderDig.digMouth(level.getBlockState(pos.above()))) {
                SpiderBurrow.endFromShaft(level, pos, state.getValue(FACING));
            } else if (!SpiderDig.partOfADig(newState)) {
                SpiderDig.spoiled(level, pos, state);    // a dig's shaft, its mouth not yet lined
            }
        }
        super.onRemove(state, level, pos, newState, movedByPiston);
    }

    @Override
    protected int getLightBlock(BlockState state, BlockGetter level, BlockPos pos) {
        return BurrowAirBlock.LIGHT_BLOCK;
    }

    @Override
    protected boolean propagatesSkylightDown(BlockState state, BlockGetter level, BlockPos pos) {
        return false;
    }

    @Override
    protected boolean isPathfindable(BlockState state, PathComputationType type) {
        return false;
    }

    @Override
    public @Nullable PathType getBlockPathType(BlockState state, BlockGetter level, BlockPos pos, @Nullable Mob mob) {
        return PathType.BLOCKED;
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return state.rotate(mirror.getRotation(state.getValue(FACING)));
    }
}
