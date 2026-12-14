package com.antcolonies.savanna.block;

import com.mojang.serialization.MapCodec;

import net.minecraft.util.StringRepresentable;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;

/**
 * Fallen leaves lying under a tree, a few or a thick carpet. Anything may be built in their place; a second one laid on a few
 * makes them thick.
 */
public class LeafLitterBlock extends LitterBlock {
    public static final MapCodec<LeafLitterBlock> CODEC = simpleCodec(LeafLitterBlock::new);

    public enum Density implements StringRepresentable {
        SPARSE("sparse"), THICK("thick");

        private final String name;

        Density(String name) {
            this.name = name;
        }

        @Override
        public String getSerializedName() {
            return name;
        }
    }

    public static final EnumProperty<Density> DENSITY = EnumProperty.create("density", Density.class);

    public LeafLitterBlock(Properties properties) {
        super(properties, Block.box(0, 0, 0, 16, 1, 16));
        registerDefaultState(defaultBlockState().setValue(DENSITY, Density.SPARSE));
    }

    @Override
    protected MapCodec<? extends Block> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(DENSITY);
    }

    /** Whether this is a thick carpet of leaves. */
    public static boolean isThick(BlockState state) {
        return state.getBlock() instanceof LeafLitterBlock && state.getValue(DENSITY) == Density.THICK;
    }

    @Override
    protected boolean canBeReplaced(BlockState state, BlockPlaceContext context) {
        return !context.getItemInHand().is(asItem()) || state.getValue(DENSITY) == Density.SPARSE && context.replacingClickedOnBlock();
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        boolean more = context.getLevel().getBlockState(context.getClickedPos()).is(this);
        return defaultBlockState().setValue(DENSITY, more ? Density.THICK : Density.SPARSE);
    }
}
