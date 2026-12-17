package com.antcolonies.savanna.block.river;

import com.antcolonies.savanna.block.SwayingPlant;
import com.antcolonies.savanna.registry.SavannaTags;
import com.mojang.serialization.MapCodec;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.BushBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * The restio reed ({@code docs/plans/highland.md}, step 7): Neon's few stiff stems, green at the foot and brown at the tip, along the
 * highland rivers' banks; three sizes. No termite food.
 */
public class RestioReedBlock extends BushBlock implements SwayingPlant {
    public static final MapCodec<RestioReedBlock> CODEC = simpleCodec(RestioReedBlock::new);
    public static final IntegerProperty VARIANT = IntegerProperty.create("variant", 0, 2);
    private static final VoxelShape SHAPE = Block.box(3, 0, 3, 13, 16, 13);

    public RestioReedBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(VARIANT, 0));
    }

    @Override
    protected MapCodec<? extends BushBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(VARIANT);
    }

    @Override
    protected boolean mayPlaceOn(BlockState state, BlockGetter level, BlockPos pos) {
        return state.is(SavannaTags.RIVER_PLANTS_ROOT_IN);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(VARIANT, context.getLevel().getRandom().nextInt(3));
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    public Feel feel() {
        return Feel.SOFT;
    }

    @Override
    public double swayTop(BlockState state) {
        return 1.2 + state.getValue(VARIANT) * 0.26;
    }

    @Override
    public double swaySpread(BlockState state) {
        return 0.4;
    }

    @Override
    public int getFlammability(BlockState state, BlockGetter level, BlockPos pos, Direction direction) {
        return 100;
    }

    @Override
    public int getFireSpreadSpeed(BlockState state, BlockGetter level, BlockPos pos, Direction direction) {
        return 60;
    }
}
