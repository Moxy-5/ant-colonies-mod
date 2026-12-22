package com.antcolonies.savanna.block.hive;

import com.mojang.serialization.MapCodec;

import net.minecraft.core.BlockPos;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.EnumProperty;

/**
 * Neon's flagship hive (its Type A): open parallel combs hanging under a limb or an overhang, wrapped in a curtain of
 * bees (the real East African bee builds in the open like this far more often than European bees). Stages 0 to 2 are
 * one block, from 3 on the hive takes the block under it too. It hangs from the block above its upper block
 * ({@link HiveBlock#holds}); take that away and the hive falls.
 */
public class HangingHiveBlock extends HiveBlock {
    public static final MapCodec<HangingHiveBlock> CODEC = simpleCodec(HangingHiveBlock::new);
    public static final EnumProperty<HiveStage> STAGE = EnumProperty.create("stage", HiveStage.class);

    public HangingHiveBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(STAGE, HiveStage.STAGE_6).setValue(WALL, HiveWall.FULL)
                .setValue(HALF, DoubleBlockHalf.UPPER).setValue(FACING, net.minecraft.core.Direction.NORTH));
    }

    @Override
    protected MapCodec<? extends Block> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, HALF, STAGE, WALL);
    }

    @Override
    public EnumProperty<HiveStage> stageProperty() {
        return STAGE;
    }

    @Override
    public boolean twoBlocks(BlockState upper) {
        return upper.getValue(STAGE).twoBlocks();
    }

    @Override
    public boolean standsAt(BlockGetter level, BlockPos upper) {
        return holds(level, upper.above());
    }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        if (upper(state)) {
            return standsAt(level, pos);
        }
        BlockState above = level.getBlockState(pos.above());
        return above.is(this) && upper(above);
    }

    /**
     * Put by hand under something that holds it (the hand's block item, creative): the mature hive if the block under it
     * is free, else the one-block stage 2; facing the player.
     */
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockPos pos = context.getClickedPos();
        if (!standsAt(context.getLevel(), pos)) {
            return null;
        }
        HiveStage stage = placedStage();
        if (!context.getLevel().getBlockState(pos.below()).canBeReplaced(context)) {
            stage = HiveStage.STAGE_2;
        }
        return upperState(stage, context.getHorizontalDirection().getOpposite(), HiveWall.FULL);
    }
}
