package com.antcolonies.savanna.block.flats;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.StringRepresentable;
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
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * A salt lick on a dried pan's floor (Neon's {@code docs/handoff/deadwood_flats_flora_and_logs.md}): benches of rose-cream salt
 * crystals where the last water dried, fresh, licked into a hollow, or worn nearly flat by the tongues of herds long gone. New land
 * lays them as they are and they stay so: no herd comes to the flats to lick one yet. Mined, it gives pan salt, the more the less
 * worn it is (its loot table).
 */
public class SaltLickBlock extends Block {
    public enum Wear implements StringRepresentable {
        FRESH("fresh", 12), LICKED("licked", 9), WORN("worn", 4);

        private final String name;
        private final VoxelShape shape;

        Wear(String name, int tall) {
            this.name = name;
            this.shape = Block.box(1, 0, 1, 15, tall, 15);
        }

        @Override
        public String getSerializedName() {
            return name;
        }
    }

    public static final EnumProperty<Wear> STAGE = EnumProperty.create("stage", Wear.class);
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;

    public SaltLickBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(STAGE, Wear.FRESH).setValue(FACING, Direction.EAST));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(STAGE, FACING);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return state.getValue(STAGE).shape;
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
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
