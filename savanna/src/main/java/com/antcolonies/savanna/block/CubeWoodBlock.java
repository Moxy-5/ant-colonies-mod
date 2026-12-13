package com.antcolonies.savanna.block;

import org.jetbrains.annotations.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Wood made of quarter-block cubes: a new acacia's limbs ({@link AcaciaLimbBlock}) and the whole of a dead leadwood
 * ({@link LeadwoodLimbBlock}). The cubes are kept in its block entity ({@link AcaciaLimbBlockEntity}, one 64-bit mask per
 * bark tile) and drawn from there ({@code client/AcaciaLimbModel}), since a tree holds hundreds of different ones. It is
 * not whole wood: what asks for a trunk block passes it by.
 */
public abstract class CubeWoodBlock extends Block implements EntityBlock {
    private static final VoxelShape FALLBACK = box(6, 6, 6, 10, 10, 10);

    protected CubeWoodBlock(Properties properties) {
        super(properties);
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new AcaciaLimbBlockEntity(pos, state);
    }

    /** The cubes. */
    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return level.getBlockEntity(pos) instanceof AcaciaLimbBlockEntity be && !be.cubes().isEmpty() ? be.shape() : FALLBACK;
    }

    @Override
    protected VoxelShape getVisualShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return Shapes.empty();
    }

    @Override
    protected float getShadeBrightness(BlockState state, BlockGetter level, BlockPos pos) {
        return 1.0F;
    }

    @Override
    protected boolean propagatesSkylightDown(BlockState state, BlockGetter level, BlockPos pos) {
        return true;
    }
}
