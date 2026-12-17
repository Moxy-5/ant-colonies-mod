package com.antcolonies.savanna.block.river;

import java.util.List;

import com.antcolonies.savanna.block.SwayingPlant;
import com.antcolonies.savanna.block.plant.Blooming;
import com.antcolonies.savanna.registry.SavannaTags;
import com.mojang.serialization.MapCodec;

import net.minecraft.core.BlockPos;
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
import net.minecraft.world.phys.Vec3;

import org.jetbrains.annotations.Nullable;

/**
 * The spear torch (a red hot poker, <i>Kniphofia</i>; {@code docs/plans/highland.md}, step 7): Neon's fan of teal leaves with one tall
 * flower, orange turning red at its tip. Two blocks, two sizes; it shudders when a body brushes it, and the bees drink at it.
 */
public class SpearTorchBlock extends DoublePlantBlock implements SwayingPlant, Blooming {
    public static final MapCodec<SpearTorchBlock> CODEC = simpleCodec(SpearTorchBlock::new);
    public static final IntegerProperty VARIANT = IntegerProperty.create("variant", 0, 1);

    public SpearTorchBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(HALF, DoubleBlockHalf.LOWER).setValue(VARIANT, 0));
    }

    @Override
    public MapCodec<? extends DoublePlantBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(VARIANT);
    }

    @Override
    protected boolean mayPlaceOn(BlockState state, BlockGetter level, BlockPos pos) {
        return state.is(SavannaTags.RIVER_PLANTS_ROOT_IN);
    }

    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockState state = super.getStateForPlacement(context);
        return state == null ? null : state.setValue(VARIANT, context.getLevel().getRandom().nextInt(2));
    }

    /** Its upper half is of the size its lower half was placed with. */
    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        level.setBlock(pos.above(), state.setValue(HALF, DoubleBlockHalf.UPPER), Block.UPDATE_ALL);
    }

    @Override
    public Feel feel() {
        return Feel.STIFF;
    }

    @Override
    public double swayTop(BlockState state) {
        return state.getValue(VARIANT) == 0 ? 2.06 : 2.58;
    }

    @Override
    public double swaySpread(BlockState state) {
        return 0.5;
    }

    @Override
    public int blooms(BlockState state) {
        return state.getValue(HALF) == DoubleBlockHalf.LOWER ? FLOWER : 0;
    }

    @Override
    public List<Vec3> flowers(BlockState state) {
        return blooms(state) == 0 ? List.of() : List.of(new Vec3(0.5, state.getValue(VARIANT) == 0 ? 1.71 : 2.14, 0.5));
    }
}
