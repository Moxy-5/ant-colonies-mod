package com.antcolonies.savanna.block.ground;

import com.antcolonies.savanna.block.LitterBlock;

import org.jetbrains.annotations.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * A still pile of blown dust (Neon's {@code dust_drift}, {@code docs/plans/drylands-wind.md}, part 1), one to four layers of 2 pixels.
 * Everything wades through it (no collision), so to routes and to whoever reads the ground it is a small plant's equal: not
 * ground, not in the way, and anything set down takes its place. It lies on any firm top and goes when that does. Where it
 * lies is {@code worldgen/DustDrifts}' to say; {@code client/DustAtFootModel} draws it on into the blocks of a rock or trunk it lies
 * against.
 */
public class DustDriftBlock extends LitterBlock {
    public static final IntegerProperty LAYERS = IntegerProperty.create("layers", 1, 4);
    /** A layer's thickness, in pixels. */
    public static final int THICK = 2;
    private static final VoxelShape[] SHAPES = {Shapes.empty(), Block.box(0, 0, 0, 16, 2, 16), Block.box(0, 0, 0, 16, 4, 16), Block.box(0, 0, 0, 16, 6, 16),
            Block.box(0, 0, 0, 16, 8, 16)};

    public DustDriftBlock(Properties properties) {
        super(properties, SHAPES[1]);
        registerDefaultState(stateDefinition.any().setValue(LAYERS, 1));
    }

    /** How many layers deep this is: 0 if it is no dust pile. */
    public static int layers(BlockState state) {
        return state.getBlock() instanceof DustDriftBlock ? state.getValue(LAYERS) : 0;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(LAYERS);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPES[state.getValue(LAYERS)];
    }

    /** More of it in the hand piles up, till it is full; anything else takes its place. */
    @Override
    protected boolean canBeReplaced(BlockState state, BlockPlaceContext context) {
        return !context.getItemInHand().is(asItem()) || state.getValue(LAYERS) < 4 && (!context.replacingClickedOnBlock() || context.getClickedFace().getAxis().isVertical());
    }

    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockState there = context.getLevel().getBlockState(context.getClickedPos());
        BlockState state = defaultBlockState().setValue(LAYERS, Math.min(4, layers(there) + 1));
        return state.canSurvive(context.getLevel(), context.getClickedPos()) ? state : null;
    }
}
