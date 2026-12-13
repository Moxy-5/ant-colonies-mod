package com.antcolonies.savanna.block;

import java.util.List;

import com.antcolonies.savanna.registry.LeadwoodBlocks;
import com.mojang.serialization.MapCodec;

import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;

/**
 * The wood of a dead leadwood of the deadwood flats, trunk, roots and boughs alike: quarter-block cubes
 * ({@link CubeWoodBlock}; the trees: {@code tree/leadwood}). Chopped it gives a block of leadwood where at least half the
 * block is wood, else sticks (my pick). Nothing eats it: real leadwood is so hard and heavy that termites leave it alone,
 * which is why the dead trees stand for centuries.
 */
public class LeadwoodLimbBlock extends CubeWoodBlock {
    public static final MapCodec<LeadwoodLimbBlock> CODEC = simpleCodec(LeadwoodLimbBlock::new);
    /** Cubes (of a block's 64) for a whole block of wood, and for each stick of a thinner piece. */
    static final int A_BLOCK = 32, A_STICK = 8;

    public LeadwoodLimbBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected MapCodec<? extends Block> codec() {
        return CODEC;
    }

    @Override
    protected List<ItemStack> getDrops(BlockState state, LootParams.Builder params) {
        int cubes = params.getOptionalParameter(LootContextParams.BLOCK_ENTITY) instanceof AcaciaLimbBlockEntity be ? be.cubes().count() : 0;
        return cubes >= A_BLOCK ? List.of(new ItemStack(LeadwoodBlocks.DEAD_WOOD))
                : cubes >= A_STICK ? List.of(new ItemStack(Items.STICK, cubes / A_STICK)) : List.of();
    }
}
