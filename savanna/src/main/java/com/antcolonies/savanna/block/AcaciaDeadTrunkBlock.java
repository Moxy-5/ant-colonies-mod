package com.antcolonies.savanna.block;

import com.antcolonies.block.EatenInStages;
import com.mojang.serialization.MapCodec;

import net.minecraft.util.StringRepresentable;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;

/**
 * A whole block of a dead new acacia's trunk, stump or fallen log (the remake's step 7): the page's silver dead wood or
 * its peeling bark (the furrowed rib's columns on a standing snag), or burnt black ({@link AcaciaTrunkBlock#CHARRED}, a
 * tree killed by fire). Termites eat it as today's bleached logs: from below or from a gallery beside it, under mud, in
 * the four {@link DeadWoodBlock#EATEN} stages (Neon's {@code acacia_dead_*_eaten_1..3}: chewed galleries, ochre mud
 * spreading over the wood); a block they have started is theirs, the tree book leaves it alone. Charred wood is not
 * their food (as today's charred logs), and mud-cased wood they have started does not char.
 */
public class AcaciaDeadTrunkBlock extends AcaciaTrunkBlock implements EatenInStages {
    public static final MapCodec<AcaciaDeadTrunkBlock> CODEC = simpleCodec(AcaciaDeadTrunkBlock::new);

    public enum Dead implements StringRepresentable {
        SILVER("silver"), PEEL("peel");

        private final String name;

        Dead(String name) {
            this.name = name;
        }

        @Override
        public String getSerializedName() {
            return name;
        }
    }

    public static final EnumProperty<Dead> DEAD_BARK = EnumProperty.create("bark", Dead.class);

    public AcaciaDeadTrunkBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(DEAD_BARK, Dead.SILVER).setValue(CHARRED, false).setValue(DeadWoodBlock.EATEN, 0)
                .setValue(CUT, false));
    }

    @Override
    protected MapCodec<? extends Block> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(DEAD_BARK, CHARRED, DeadWoodBlock.EATEN, CUT);
    }

    @Override
    public BlockState eatenTo(BlockState state, int cut, int pieces) {
        return DeadTreeWoodBlock.stage(state, cut, pieces);
    }

    @Override
    public int eatenAlready(BlockState state, int pieces) {
        return DeadTreeWoodBlock.already(state, pieces);
    }
}
