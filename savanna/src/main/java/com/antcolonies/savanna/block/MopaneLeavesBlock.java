package com.antcolonies.savanna.block;

import com.antcolonies.savanna.tree.mopane.MopaneShape;
import com.mojang.serialization.MapCodec;

import net.minecraft.util.StringRepresentable;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;

/**
 * A mopane's leaves, in one of its three colours; {@link #SHADE}: none under it, so its sides are drawn in the shaded leaf (its
 * underside always is), as Neon's page does. Like every tree's of the mod they never decay, and a fire only scorches them for some days.
 */
public class MopaneLeavesBlock extends TreeLeavesBlock {
    public static final MapCodec<MopaneLeavesBlock> CODEC = simpleCodec(MopaneLeavesBlock::new);

    public enum Coat implements StringRepresentable {
        OLIVE("olive"), OCHRE("ochre"), COPPER("copper");

        private final String name;

        Coat(String name) {
            this.name = name;
        }

        public static Coat of(MopaneShape.Coat coat) {
            return values()[coat.ordinal()];
        }

        @Override
        public String getSerializedName() {
            return name;
        }
    }

    public static final EnumProperty<Coat> COAT = EnumProperty.create("coat", Coat.class);
    public static final BooleanProperty SHADE = BooleanProperty.create("shade");

    public MopaneLeavesBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(COAT, Coat.COPPER).setValue(SHADE, false));
    }

    @Override
    protected MapCodec<? extends Block> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder); // (scorched)
        builder.add(COAT, SHADE);
    }
}
