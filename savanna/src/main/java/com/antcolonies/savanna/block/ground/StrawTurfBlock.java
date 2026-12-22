package com.antcolonies.savanna.block.ground;

import com.mojang.serialization.MapCodec;

import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SpreadingSnowyDirtBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.ItemAbilities;
import net.neoforged.neoforge.common.ItemAbility;

import org.jetbrains.annotations.Nullable;

/**
 * Straw turf (the drylands, step 2, {@code docs/plans/dry-savanna.md}): the dry savanna's grass block, its top painted
 * straw gold (Minecraft tints its own grass block's grey top by the biome, and no tint reaches the gold: the looks
 * page's finding). It lives as Minecraft's grass block does, by the same code: it creeps onto dirt beside it in the
 * light and dies back to dirt under a block that shuts the light out; a hoe tills it, a shovel treads a path.
 * The rest of the game tells "grass ground" by {@link Turf}, never by naming a block.
 */
public class StrawTurfBlock extends SpreadingSnowyDirtBlock {
    public static final MapCodec<StrawTurfBlock> CODEC = simpleCodec(StrawTurfBlock::new);

    public StrawTurfBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected MapCodec<? extends SpreadingSnowyDirtBlock> codec() {
        return CODEC;
    }

    @Override
    @Nullable
    public BlockState getToolModifiedState(BlockState state, UseOnContext context, ItemAbility ability, boolean simulate) {
        boolean open = context.getLevel().getBlockState(context.getClickedPos().above()).isAir();
        if (ability == ItemAbilities.SHOVEL_FLATTEN && open) {
            return Blocks.DIRT_PATH.defaultBlockState();
        }
        if (ability == ItemAbilities.HOE_TILL && open) {
            return Blocks.FARMLAND.defaultBlockState();
        }
        return super.getToolModifiedState(state, context, ability, simulate);
    }
}
