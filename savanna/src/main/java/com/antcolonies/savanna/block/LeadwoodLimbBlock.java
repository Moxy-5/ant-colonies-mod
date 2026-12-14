package com.antcolonies.savanna.block;

import java.util.List;

import com.antcolonies.savanna.registry.LeadwoodBlocks;
import com.mojang.serialization.MapCodec;

import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.LootParams;

/**
 * The wood of a dead leadwood of the deadwood flats, trunk, roots and boughs alike: quarter-block cubes
 * ({@link CubeWoodBlock}; the trees: {@code tree/leadwood}). Chopped it gives a block of leadwood where at least half the
 * block is wood, else sticks (my pick). Nothing eats it: real leadwood is so hard and heavy that termites leave it alone,
 * which is why the dead trees stand for centuries.
 */
public class LeadwoodLimbBlock extends CubeWoodBlock {
    public static final MapCodec<LeadwoodLimbBlock> CODEC = simpleCodec(LeadwoodLimbBlock::new);

    public LeadwoodLimbBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected MapCodec<? extends Block> codec() {
        return CODEC;
    }

    @Override
    protected List<ItemStack> getDrops(BlockState state, LootParams.Builder params) {
        return woodOrSticks(params, LeadwoodBlocks.DEAD_WOOD);
    }
}
