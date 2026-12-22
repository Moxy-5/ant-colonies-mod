package com.antcolonies.savanna.block.burrow;

import com.antcolonies.nav.Slope;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * A half-block ramp of trodden, packed earth (the warthog burrow, {@code docs/plans/warthog-game.md} step 2, part A): the
 * floor of the burrow's trench and tunnel, sloping down 2 blocks over 4 (about 27 degrees) in 8 steps of one pixel a block,
 * as the approved preview draws it. {@link #HALF} {@code top} is the upper half of a block (the surface from 16 down to 9
 * pixels), {@code bottom} the lower (8 down to 1); {@link #FACING} is the high side. Two of them, a top and a bottom one
 * after it, make one block of fall. Walked on as a slope ({@link Slope}).
 */
public class TroddenRampBlock extends Block implements Slope {
    public static final DirectionProperty FACING = HorizontalDirectionalBlock.FACING;
    public static final EnumProperty<Half> HALF = BlockStateProperties.HALF;
    private static final int STEPS = 8;
    private static final VoxelShape[] SHAPES = new VoxelShape[8];

    static {
        for (Direction facing : Direction.Plane.HORIZONTAL) {
            for (Half half : Half.values()) {
                VoxelShape shape = Shapes.empty();
                for (int s = 0; s < STEPS; s++) {   // s: the step's place counted from the low side, each 2 pixels deep
                    int top = height(half, s);
                    double a = s * 2, b = a + 2;
                    shape = Shapes.or(shape, switch (facing) {
                        case EAST -> Block.box(a, 0, 0, b, top, 16);
                        case WEST -> Block.box(16 - b, 0, 0, 16 - a, top, 16);
                        case SOUTH -> Block.box(0, 0, a, 16, top, b);
                        default -> Block.box(0, 0, 16 - b, 16, top, 16 - a);
                    });
                }
                SHAPES[index(facing, half)] = shape.optimize();
            }
        }
    }

    public TroddenRampBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(HALF, Half.TOP));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, HALF);
    }

    private static int index(Direction facing, Half half) {
        return facing.get2DDataValue() * 2 + half.ordinal();
    }

    /** The surface's height in pixels over step {@code s} (0 at the low side, 7 at the high side). */
    public static int height(Half half, int s) {
        return (half == Half.TOP ? 9 : 1) + s;
    }

    /** The ramp rising toward {@code highSide}, the upper or lower half of the block. */
    public BlockState facing(Direction highSide, boolean top) {
        return defaultBlockState().setValue(FACING, highSide).setValue(HALF, top ? Half.TOP : Half.BOTTOM);
    }

    @Override
    public int surfaceHeight(BlockState state, int u, int w) {
        int s = switch (state.getValue(FACING)) {
            case EAST -> u;
            case WEST -> STEPS - 1 - u;
            case SOUTH -> w;
            default -> STEPS - 1 - w;
        };
        return height(state.getValue(HALF), s);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPES[index(state.getValue(FACING), state.getValue(HALF))];
    }

    @Override
    protected boolean useShapeForLightOcclusion(BlockState state) {
        return true;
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
