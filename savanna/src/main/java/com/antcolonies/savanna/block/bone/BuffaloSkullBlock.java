package com.antcolonies.savanna.block.bone;

import com.mojang.serialization.MapCodec;

import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * A Cape buffalo's skull, horns and all; {@link #JAW}: its lower jaw lies loose beside the snout. Put down, it looks at
 * whoever puts it there. Broken, it comes whole (a trophy).
 */
public class BuffaloSkullBlock extends CarcassBlock {
    public static final MapCodec<BuffaloSkullBlock> CODEC = simpleCodec(BuffaloSkullBlock::new);
    public static final BooleanProperty JAW = BooleanProperty.create("jaw");
    private static final VoxelShape[] SHAPES = turned(1, 0, 0, 15, 8, 16);

    public BuffaloSkullBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(JAW, false));
    }

    @Override
    protected MapCodec<? extends Block> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(JAW);
    }

    @Override
    protected VoxelShape[] shapes(BlockState state) {
        return SHAPES;
    }

    /** The skull whose nose points this way. */
    public static BlockState looking(BlockState skull, Direction nose) {
        return skull.setValue(FACING, nose.getOpposite());
    }
}
