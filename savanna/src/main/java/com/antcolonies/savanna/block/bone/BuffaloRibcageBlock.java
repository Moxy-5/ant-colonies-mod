package com.antcolonies.savanna.block.bone;

import com.mojang.serialization.MapCodec;

import org.jetbrains.annotations.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * A buffalo's carcass lying on its side, two blocks long: the rib cage ({@link Part#FRONT}) and behind it the loins, hips
 * and hind leg ({@link Part#REAR}); its skull ({@link BuffaloSkullBlock}) lies at the front's head end. {@link Part#BURIED}:
 * an older one's ribs, alone, half gone into the dust. Put down at a front's tail end, it is that one's rear.
 */
public class BuffaloRibcageBlock extends CarcassBlock {
    public static final MapCodec<BuffaloRibcageBlock> CODEC = simpleCodec(BuffaloRibcageBlock::new);

    public enum Part implements StringRepresentable {
        FRONT("front", turned(0, 0, 1, 16, 13, 14)), REAR("rear", turned(0, 0, 2, 16, 7, 14)), BURIED("buried", turned(0, 0, 1, 13, 10, 14));

        private final String id;
        private final VoxelShape[] shapes;

        Part(String id, VoxelShape[] shapes) {
            this.id = id;
            this.shapes = shapes;
        }

        @Override
        public String getSerializedName() {
            return id;
        }
    }

    public static final EnumProperty<Part> PART = EnumProperty.create("part", Part.class);

    public BuffaloRibcageBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(PART, Part.FRONT));
    }

    @Override
    protected MapCodec<? extends Block> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(PART);
    }

    @Override
    protected VoxelShape[] shapes(BlockState state) {
        return state.getValue(PART).shapes;
    }

    /** The way its head end lies (the skull's side of a front). */
    public static Direction head(BlockState ribs) {
        return ribs.getValue(FACING).getCounterClockWise();
    }

    /** This part of a carcass whose head lies this way. */
    public static BlockState lying(BlockState ribs, Part part, Direction head) {
        return ribs.setValue(PART, part).setValue(FACING, head.getClockWise());
    }

    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockState state = super.getStateForPlacement(context);
        if (state != null) {
            for (Direction side : Direction.Plane.HORIZONTAL) {
                BlockPos beside = context.getClickedPos().relative(side);
                BlockState other = context.getLevel().getBlockState(beside);
                if (other.is(this) && other.getValue(PART) == Part.FRONT && head(other) == side) {
                    return lying(state, Part.REAR, side);
                }
            }
        }
        return state;
    }
}
