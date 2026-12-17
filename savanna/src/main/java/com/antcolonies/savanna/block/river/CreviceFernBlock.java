package com.antcolonies.savanna.block.river;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

import org.jetbrains.annotations.Nullable;

/**
 * The crevice fern ({@code docs/plans/highland.md}, step 7): Neon's fan of fronds rooted in the side of a rock and leaning out of it, by the
 * highland rivers' falls and on their gorges' walls; two sizes.
 */
public class CreviceFernBlock extends Block {
    /** The way it leans out; the rock is behind it. */
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    public static final IntegerProperty VARIANT = IntegerProperty.create("variant", 0, 1);
    private static final VoxelShape NORTH = box(2, 0, 6, 14, 12, 16), EAST = box(0, 0, 2, 10, 12, 14), SOUTH = box(2, 0, 0, 14, 12, 10), WEST = box(6, 0, 2, 16, 12, 14);

    public CreviceFernBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.SOUTH).setValue(VARIANT, 0));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, VARIANT);
    }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        Direction out = state.getValue(FACING);
        BlockPos behind = pos.relative(out.getOpposite());
        return level.getBlockState(behind).isFaceSturdy(level, behind, out);
    }

    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext context) {
        for (Direction look : context.getNearestLookingDirections()) {
            BlockState state = look.getAxis().isHorizontal() ? defaultBlockState().setValue(FACING, look.getOpposite()) : null;
            if (state != null && state.canSurvive(context.getLevel(), context.getClickedPos())) {
                return state.setValue(VARIANT, context.getLevel().getRandom().nextInt(2));
            }
        }
        return null;
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction side, BlockState other, LevelAccessor level, BlockPos pos, BlockPos otherPos) {
        return side == state.getValue(FACING).getOpposite() && !state.canSurvive(level, pos) ? Blocks.AIR.defaultBlockState() : state;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return switch (state.getValue(FACING)) {
            case NORTH -> NORTH;
            case EAST -> EAST;
            case WEST -> WEST;
            default -> SOUTH;
        };
    }

    @Override
    protected boolean propagatesSkylightDown(BlockState state, BlockGetter level, BlockPos pos) {
        return true;
    }
}
