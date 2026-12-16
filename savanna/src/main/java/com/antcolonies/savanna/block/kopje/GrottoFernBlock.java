package com.antcolonies.savanna.block.kopje;

import com.mojang.serialization.MapCodec;

import net.minecraft.core.BlockPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.BushBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Maidenhair fern by a grotto's seep pool ({@code docs/plans/rocky-steppe.md}, step 5; Neon's look): it grows only where shade and
 * water meet, on the grotto's mud floor or any soil or rock. It stays as it was laid.
 */
public class GrottoFernBlock extends BushBlock {
    public static final MapCodec<GrottoFernBlock> CODEC = simpleCodec(GrottoFernBlock::new);
    private static final VoxelShape SHAPE = Block.box(2, 0, 2, 14, 13, 14);

    public GrottoFernBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected MapCodec<? extends BushBlock> codec() {
        return CODEC;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    protected boolean mayPlaceOn(BlockState state, BlockGetter level, BlockPos pos) {
        return state.is(BlockTags.DIRT) || state.is(Blocks.PACKED_MUD) || state.is(Blocks.MUD) || state.is(BlockTags.BASE_STONE_OVERWORLD);
    }
}
