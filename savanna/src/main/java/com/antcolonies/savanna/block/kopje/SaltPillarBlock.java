package com.antcolonies.savanna.block.kopje;

import com.mojang.serialization.MapCodec;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Kitum-style sculpted mineral salt-lick column ({@code antcolonies:kopje_salt_pillar}):
 * connects vertically into flared {@code base}, fluted {@code mid}, and ceiling {@code top}
 * segments, plus a broken tusk-scoured {@code stump} variant placed in Kitum Salt Galleries.
 */
public class SaltPillarBlock extends Block {
    public static final MapCodec<SaltPillarBlock> CODEC = simpleCodec(SaltPillarBlock::new);

    public enum Part implements StringRepresentable {
        BASE("base"), MID("mid"), TOP("top"), STUMP("stump");

        private final String name;

        Part(String name) {
            this.name = name;
        }

        @Override
        public String getSerializedName() {
            return name;
        }
    }

    public static final EnumProperty<Part> PART = EnumProperty.create("part", Part.class);
    private static final VoxelShape FULL_ENDS = Block.box(1, 0, 1, 15, 16, 15);
    private static final VoxelShape MID_SHAFT = Block.box(2, 0, 2, 14, 16, 14);
    private static final VoxelShape STUMP_SHAPE = Block.box(1, 0, 1, 15, 14, 15);

    public SaltPillarBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(PART, Part.MID));
    }

    @Override
    protected MapCodec<? extends Block> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(PART);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return switch (state.getValue(PART)) {
            case MID -> MID_SHAFT;
            case STUMP -> STUMP_SHAPE;
            case BASE, TOP -> FULL_ENDS;
        };
    }

    private Part shapeFor(LevelReader level, BlockPos pos) {
        boolean below = level.getBlockState(pos.below()).is(this);
        boolean above = level.getBlockState(pos.above()).is(this);
        if (!below && above) {
            return Part.BASE;
        }
        if (below && !above) {
            return Part.TOP;
        }
        return Part.MID;
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(PART, shapeFor(context.getLevel(), context.getClickedPos()));
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction direction, BlockState neighbour, LevelAccessor level, BlockPos pos, BlockPos neighbourPos) {
        if (direction.getAxis() != Direction.Axis.Y || state.getValue(PART) == Part.STUMP) {
            return state;
        }
        return state.setValue(PART, shapeFor(level, pos));
    }
}
