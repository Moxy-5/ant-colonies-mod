package com.antcolonies.savanna.block;

import com.mojang.serialization.MapCodec;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;

/** Mopane wood with its bark all round: a tree's boughs; burnt black where a fire has been ({@link AcaciaTrunkBlock#CHARRED}), and then its trunk too. */
public class MopaneWoodBlock extends RotatedPillarBlock {
    public static final MapCodec<MopaneWoodBlock> CODEC = simpleCodec(MopaneWoodBlock::new);

    public MopaneWoodBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(AcaciaTrunkBlock.CHARRED, false));
    }

    @Override
    public MapCodec<? extends RotatedPillarBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(AcaciaTrunkBlock.CHARRED);
    }
}
