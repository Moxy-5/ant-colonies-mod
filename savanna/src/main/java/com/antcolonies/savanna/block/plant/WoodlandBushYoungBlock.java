package com.antcolonies.savanna.block.plant;

import java.util.function.Supplier;

import com.antcolonies.savanna.block.lily.GrownLilyBlock;
import com.antcolonies.savanna.block.lily.LilyYoungBlock;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.BonemealableBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.IntegerProperty;

/**
 * A woodland bush's sprout or young bush ({@link LilyYoungBlock}, with the bushes' three forms). Bone meal grows it one look
 * on, as its own growing does ({@link #grow}); a grown bush takes none.
 */
public class WoodlandBushYoungBlock extends LilyYoungBlock implements BonemealableBlock {
    public WoodlandBushYoungBlock(Supplier<? extends GrownLilyBlock> grown, String size, Properties properties) {
        super(grown, size, properties);
    }

    @Override
    public IntegerProperty shapeProperty() {
        return WoodlandBushBlock.SHAPE3;
    }

    /** A sprout always; a young bush where the grown one of its form and turn has room (what {@link #grow} asks). */
    @Override
    public boolean isValidBonemealTarget(LevelReader level, BlockPos pos, BlockState state) {
        GrownLilyBlock grown = grown();
        return !state.is(grown.youngBlock()) || grown.unfit(level, pos, grown.defaultBlockState()
                .setValue(grown.shapeProperty(), state.getValue(shapeProperty())).setValue(GrownLilyBlock.FACING, state.getValue(FACING))) == null;
    }

    @Override
    public boolean isBonemealSuccess(Level level, RandomSource random, BlockPos pos, BlockState state) {
        return true;
    }

    @Override
    public void performBonemeal(ServerLevel level, RandomSource random, BlockPos pos, BlockState state) {
        grow(level, pos, state);
    }
}
