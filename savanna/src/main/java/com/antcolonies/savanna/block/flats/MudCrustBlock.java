package com.antcolonies.savanna.block.flats;

import com.antcolonies.savanna.block.LitterBlock;

import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;

/**
 * Curled plates of dried mud on a dried pan's floor (Neon's {@code docs/handoff/deadwood_flats_flora_and_logs.md}): the last skin
 * of mud, cracked and curled up at its edges, rimmed white with salt. Three looks, walked over as all that lies loose
 * ({@link LitterBlock}).
 */
public class MudCrustBlock extends LitterBlock {
    public static final IntegerProperty VARIANT = IntegerProperty.create("variant", 0, 2);

    public MudCrustBlock(Properties properties) {
        super(properties, Block.box(1, 0, 1, 15, 1, 15));
        registerDefaultState(stateDefinition.any().setValue(VARIANT, 0));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(VARIANT);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(VARIANT, context.getLevel().getRandom().nextInt(3));
    }
}
