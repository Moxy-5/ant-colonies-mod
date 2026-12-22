package com.antcolonies.savanna.block.hive;

import com.mojang.serialization.MapCodec;

import net.minecraft.core.BlockPos;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.EnumProperty;

/**
 * Neon's hollow-tree hive (its Type B), two blocks of a trunk: closed, the tree's bark with a propolis knot round a dark
 * entrance slit and a worn wax landing apron with the guards on it; opened (broken into), the hollow with five combs
 * and the queen's place. One block for acacia bark, one for baobab bark (hollow baobabs are the classic bee trees). The
 * lower block stands on its own; the upper sits on it.
 */
public class CavityHiveBlock extends HiveBlock {
    public static final EnumProperty<HiveStage> STAGE = EnumProperty.create("stage", HiveStage.class, HiveStage.CAVITY);
    public static final BooleanProperty OPENED = BooleanProperty.create("opened");

    public CavityHiveBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(STAGE, HiveStage.STAGE_6).setValue(OPENED, false)
                .setValue(WALL, HiveWall.FULL).setValue(HALF, DoubleBlockHalf.LOWER).setValue(FACING, net.minecraft.core.Direction.NORTH));
    }

    public static final MapCodec<CavityHiveBlock> CODEC = simpleCodec(CavityHiveBlock::new);

    @Override
    protected MapCodec<? extends Block> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, HALF, OPENED, STAGE, WALL);
    }

    @Override
    public EnumProperty<HiveStage> stageProperty() {
        return STAGE;
    }

    @Override
    public boolean twoBlocks(BlockState upper) {
        return true;
    }

    @Override
    public boolean standsAt(BlockGetter level, BlockPos upper) {
        return true;
    }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        if (!upper(state)) {
            return true;
        }
        BlockState below = level.getBlockState(pos.below());
        return below.is(this) && !upper(below);
    }

    /** Put by hand (creative): the lower block where clicked, the upper above it if free, the entrance toward the player. */
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockPos pos = context.getClickedPos();
        if (pos.getY() >= context.getLevel().getMaxBuildHeight() - 1
                || !context.getLevel().getBlockState(pos.above()).canBeReplaced(context)) {
            return null;
        }
        return upperState(placedStage(), context.getHorizontalDirection().getOpposite(), HiveWall.FULL)
                .setValue(HALF, DoubleBlockHalf.LOWER);
    }
}
