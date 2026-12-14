package com.antcolonies.savanna.block;

import javax.annotation.Nullable;

import com.mojang.serialization.MapCodec;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * One block of a slender hollow silver log (Neon's, approved by the user 2026-12-14, {@code docs/handoff/deadwood_flats_flora_and_logs.md}
 * on {@code neon/studio}): five of them in a row, {@link #SEGMENT} 0 to 4 the way the first one faces, make a log of one of three looks. It is open from end to
 * end, so what is small enough walks through it. Put down by hand, the next one goes on with the log behind it. No termite food (nothing of the termites' changes before Termites 2.0).
 */
public class HollowLogBlock extends HorizontalDirectionalBlock {
    public static final MapCodec<HollowLogBlock> CODEC = simpleCodec(HollowLogBlock::new);

    /** The three looks: a knot hole and two branches; the top split open, sticks beside it; lichen, small mushrooms and pebbles. */
    public enum Look implements StringRepresentable {
        A, B, C;

        @Override
        public String getSerializedName() {
            return name().toLowerCase(java.util.Locale.ROOT);
        }
    }

    public static final EnumProperty<Look> LOOK = EnumProperty.create("variant", Look.class);
    public static final int LENGTH = 5;
    public static final IntegerProperty SEGMENT = IntegerProperty.create("segment", 0, LENGTH - 1);

    /** The hull, and its walls alone (floor, two sides, the top), lying along x and along z. */
    private static final VoxelShape HULL_X = box(0, 0, 1.8, 16, 12.4, 14.2), HULL_Z = box(1.8, 0, 0, 14.2, 12.4, 16);
    private static final VoxelShape OPEN_X = Shapes.or(box(0, 0, 1.8, 16, 2, 14.2), box(0, 2, 1.8, 16, 12.4, 3.8), box(0, 2, 12.2, 16, 12.4, 14.2));
    private static final VoxelShape OPEN_Z = Shapes.or(box(1.8, 0, 0, 14.2, 2, 16), box(1.8, 2, 0, 3.8, 12.4, 16), box(12.2, 2, 0, 14.2, 12.4, 16));
    private static final VoxelShape TUBE_X = Shapes.or(OPEN_X, box(0, 10.4, 3.8, 16, 12.4, 12.2)), TUBE_Z = Shapes.or(OPEN_Z, box(3.8, 10.4, 0, 12.2, 12.4, 16));

    public HollowLogBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.EAST).setValue(LOOK, Look.A).setValue(SEGMENT, 0));
    }

    @Override
    protected MapCodec<? extends HorizontalDirectionalBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, LOOK, SEGMENT);
    }

    private static boolean alongX(BlockState state) {
        return state.getValue(FACING).getAxis() == Direction.Axis.X;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return alongX(state) ? HULL_X : HULL_Z;
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        boolean split = state.getValue(LOOK) == Look.B && state.getValue(SEGMENT) == 2;
        return alongX(state) ? split ? OPEN_X : TUBE_X : split ? OPEN_Z : TUBE_Z;
    }

    /** Routes go round it or over it, not through. */
    @Override
    protected boolean isPathfindable(BlockState state, PathComputationType type) {
        return false;
    }

    /** A new log away from the one who puts it down, or the next block of the one it is put behind. */
    @Override
    @Nullable
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        Direction way = context.getHorizontalDirection();
        for (Direction along : new Direction[] {way, way.getOpposite(), way.getClockWise(), way.getCounterClockWise()}) {
            BlockState before = context.getLevel().getBlockState(context.getClickedPos().relative(along.getOpposite()));
            if (before.is(this) && before.getValue(FACING) == along && before.getValue(SEGMENT) < LENGTH - 1) {
                return before.setValue(SEGMENT, before.getValue(SEGMENT) + 1);
            }
        }
        return defaultBlockState().setValue(FACING, way).setValue(LOOK, Look.values()[context.getLevel().getRandom().nextInt(3)]);
    }
}
