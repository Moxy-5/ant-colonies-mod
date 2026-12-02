package com.antcolonies.savanna.block;

import com.mojang.serialization.MapCodec;

import net.minecraft.util.StringRepresentable;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;

/**
 * A whole block of a new acacia's trunk, roots, stump or fallen log (Neon's V2 acacias, the remake's step 4): bark on
 * every side, as the page draws it. Its bark is one of the page's trunk tiles: two living barks, the furrowed rib Neon
 * paints on some trunk columns, the ancient tree's grey patches, and a dead tree's silver and peeling wood.
 */
public class AcaciaTrunkBlock extends Block {
    public static final MapCodec<AcaciaTrunkBlock> CODEC = simpleCodec(AcaciaTrunkBlock::new);

    public enum Bark implements StringRepresentable {
        LIVE_0("live_0"), LIVE_2("live_2"), RIB("rib"), ANCIENT("ancient"), DEAD_SILVER("dead_silver"), DEAD_PEEL("dead_peel");

        private final String name;

        Bark(String name) {
            this.name = name;
        }

        @Override
        public String getSerializedName() {
            return name;
        }

        public boolean dead() {
            return this == DEAD_SILVER || this == DEAD_PEEL;
        }
    }

    public static final EnumProperty<Bark> BARK = EnumProperty.create("bark", Bark.class);

    public AcaciaTrunkBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(BARK, Bark.LIVE_0));
    }

    @Override
    protected MapCodec<? extends Block> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(BARK);
    }
}
