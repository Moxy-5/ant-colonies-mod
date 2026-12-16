package com.antcolonies.savanna.block.kopje;

import com.antcolonies.savanna.registry.KopjeBlocks;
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
 * Low glistening emerald water-edge leaf mat with tiny ivory mineral blossoms
 * ({@code antcolonies:seep_cress}) hugging the wet outer rims of Kopje Caverns Travertine Rimstone Pools.
 */
public class SeepCressBlock extends BushBlock {
    public static final MapCodec<SeepCressBlock> CODEC = simpleCodec(SeepCressBlock::new);
    private static final VoxelShape SHAPE = Block.box(1, 0, 1, 15, 5, 15);

    public SeepCressBlock(Properties properties) {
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
        return state.is(KopjeBlocks.TRAVERTINE_RIMSTONE.get())
                || state.is(KopjeBlocks.WET_TRAVERTINE.get())
                || state.is(Blocks.CALCITE)
                || state.is(Blocks.PACKED_MUD)
                || state.is(Blocks.MUD)
                || state.is(BlockTags.DIRT)
                || state.is(BlockTags.BASE_STONE_OVERWORLD);
    }
}
