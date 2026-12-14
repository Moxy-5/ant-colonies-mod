package com.antcolonies.savanna.block;

import static com.antcolonies.savanna.block.RosePlumeGrassBlock.STAGE;

import com.mojang.serialization.MapCodec;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.DoublePlantBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.IntegerProperty;

import org.jetbrains.annotations.Nullable;

/** {@link RosePlumeGrassBlock} grown to its full height, two blocks, its plumes hanging over at the top. */
public class TallRosePlumeGrassBlock extends DoublePlantBlock implements SwayingPlant {
    public static final MapCodec<TallRosePlumeGrassBlock> CODEC = simpleCodec(TallRosePlumeGrassBlock::new);
    public static final IntegerProperty VARIANT = IntegerProperty.create("variant", 0, 1);

    public TallRosePlumeGrassBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(HALF, DoubleBlockHalf.LOWER).setValue(STAGE, RosePlumeGrassBlock.Stage.FRESH).setValue(VARIANT, 0));
    }

    @Override
    public MapCodec<? extends DoublePlantBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(STAGE, VARIANT);
    }

    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockState state = super.getStateForPlacement(context);
        return state == null ? null : state.setValue(VARIANT, context.getLevel().getRandom().nextInt(2));
    }

    // The top half is the same plant as the bottom half it was placed with (vanilla would place a default top half).
    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        BlockPos above = pos.above();
        level.setBlock(above, copyWaterloggedFrom(level, above, state.setValue(HALF, DoubleBlockHalf.UPPER)), 3);
    }

    @Override
    public Feel feel() {
        return Feel.GRASS;
    }

    @Override
    public double swayTop(BlockState state) {
        return 2;
    }

    @Override
    public double swaySpread(BlockState state) {
        return 0.5;
    }

    @Override
    public int getFlammability(BlockState state, BlockGetter level, BlockPos pos, Direction direction) {
        return RosePlumeGrassBlock.flammability(state);
    }

    @Override
    public int getFireSpreadSpeed(BlockState state, BlockGetter level, BlockPos pos, Direction direction) {
        return RosePlumeGrassBlock.fireSpread(state);
    }
}
