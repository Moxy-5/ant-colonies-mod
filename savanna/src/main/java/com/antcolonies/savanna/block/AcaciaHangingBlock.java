package com.antcolonies.savanna.block;

import com.mojang.serialization.MapCodec;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * A wisp of leaves, thorns or pods hanging in the cell under a new acacia's leaf (Neon's V2, the remake's step 4): two
 * crossed planes, as the page draws them; looks only for now.
 */
public class AcaciaHangingBlock extends Block {
    public static final MapCodec<AcaciaHangingBlock> CODEC = simpleCodec(AcaciaHangingBlock::new);
    private static final VoxelShape SHAPE = box(2, 1, 2, 14, 16, 14);

    public AcaciaHangingBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected MapCodec<? extends Block> codec() {
        return CODEC;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }
}
