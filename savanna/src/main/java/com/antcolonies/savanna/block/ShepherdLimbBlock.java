package com.antcolonies.savanna.block;

import java.util.List;

import com.antcolonies.savanna.registry.ShepherdBlocks;
import com.antcolonies.savanna.tree.acacia.AcaciaTiles;
import com.mojang.serialization.MapCodec;

import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;

/**
 * The wood of a shepherd's tree, trunk, roots and boughs alike: quarter-block cubes, its leaves grown round its thinner
 * boughs ({@link AcaciaLimbBlock}; the trees: {@code tree/shepherd}).
 */
public class ShepherdLimbBlock extends AcaciaLimbBlock {
    public static final MapCodec<ShepherdLimbBlock> CODEC = simpleCodec(ShepherdLimbBlock::new);

    public ShepherdLimbBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected MapCodec<? extends Block> codec() {
        return CODEC;
    }

    @Override
    protected List<ItemStack> getDrops(BlockState state, LootParams.Builder params) {
        boolean dead = params.getOptionalParameter(LootContextParams.BLOCK_ENTITY) instanceof AcaciaLimbBlockEntity be && be.cubes().hasTile(AcaciaTiles.DEAD_SILVER);
        return woodOrSticks(params, dead ? ShepherdBlocks.DEAD_WOOD : ShepherdBlocks.LOG);
    }
}
