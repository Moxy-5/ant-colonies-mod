package com.antcolonies.savanna.block.ground;

import com.antcolonies.savanna.worldgen.DryGround;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;

/**
 * The rocky steppe's flat granite ({@code docs/plans/rocky-steppe.md}): the top of the rock under the land, worn level with
 * the ground, with patches of orange and grey-green lichen on some of it ({@link DryGround#lichen}). Real ones lie round
 * every kopje. Nothing roots in it and no colony digs it.
 */
public class BedrockPavementBlock extends Block {
    public static final BooleanProperty LICHEN = BooleanProperty.create("lichen");

    public BedrockPavementBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(LICHEN, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(LICHEN);
    }
}
