package com.antcolonies.savanna.block;

import com.mojang.serialization.MapCodec;

import net.minecraft.core.Direction;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;

/**
 * The two lowest blocks of a mopane beside a dust hollow, rubbed red by the animals that bathe there: the lower one polished with
 * clay, on the upper one the red fades out at shoulder height. Always upright; broken it gives a plain log.
 */
public class RubbedLogBlock extends RotatedPillarBlock {
    public static final MapCodec<RubbedLogBlock> CODEC = simpleCodec(RubbedLogBlock::new);

    public enum Part implements StringRepresentable {
        BOTTOM("bottom"), TOP("top");

        private final String name;

        Part(String name) {
            this.name = name;
        }

        @Override
        public String getSerializedName() {
            return name;
        }
    }

    public static final EnumProperty<Part> PART = EnumProperty.create("part", Part.class);

    public RubbedLogBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(PART, Part.BOTTOM));
    }

    @Override
    public MapCodec<? extends RotatedPillarBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(PART);
    }

    @Override
    public BlockState getStateForPlacement(net.minecraft.world.item.context.BlockPlaceContext context) {
        BlockState below = context.getLevel().getBlockState(context.getClickedPos().below());
        return defaultBlockState().setValue(AXIS, Direction.Axis.Y).setValue(PART, below.is(this) && below.getValue(PART) == Part.BOTTOM ? Part.TOP : Part.BOTTOM);
    }
}
