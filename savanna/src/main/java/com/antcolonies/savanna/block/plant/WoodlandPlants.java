package com.antcolonies.savanna.block.plant;

import com.antcolonies.savanna.block.bush.PlantGuardBlock;
import com.antcolonies.savanna.block.lily.LilyYoungBlock;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/** What happens to the woodland plants ({@link WoodlandPlant}) that is not one block's own: fire. */
public final class WoodlandPlants {
    private WoodlandPlants() {
    }

    /**
     * A block just changed at pos ({@code SavannaEvents}' neighbour notice): if it is a fire, every woodland plant it
     * touches burns at once. A bush is top-killed ({@link WoodlandBushBlock#burn}: burned, sprouting again); a flower,
     * grown or young, is burned to a sprout of its form (as the river lily), and so is a horned melon's vine. Their blocks never burn nor pass the fire on
     * (my pick, as the raisin bush and the lilies).
     */
    public static void fireBeside(Level level, BlockPos pos, BlockState state) {
        if (!(state.getBlock() instanceof BaseFireBlock)) {
            return;
        }
        for (Direction d : Direction.values()) {
            BlockPos p = pos.relative(d);
            BlockState there = level.getBlockState(p);
            if (there.getBlock() instanceof PlantGuardBlock) {
                p = PlantGuardBlock.root(p, there);
                there = level.getBlockState(p);
            }
            if (there.getBlock() instanceof HornedMelonBlock melon) {
                melon.burn(level, p, there);
            } else if (there.getBlock() instanceof WoodlandBushBlock bush) {
                bush.burn(level, p, there);
            } else if (there.getBlock() instanceof WoodlandFlowerBlock flower) {
                backToSprout(level, p, there, flower.smallBlock());
            } else if (there.getBlock() instanceof LilyYoungBlock young && young.grown() instanceof WoodlandFlowerBlock flower
                    && young != flower.smallBlock()) {
                backToSprout(level, p, there, flower.smallBlock());
            }
        }
    }

    /** A flower, grown or young, gone back to the sprout of its form: burned, or the dry season's. */
    static void backToSprout(Level level, BlockPos pos, BlockState state, Block sprout) {
        int form = state.getValue(LilyYoungBlock.SHAPE);
        level.setBlock(pos, sprout.defaultBlockState().setValue(LilyYoungBlock.SHAPE, form)
                .setValue(LilyYoungBlock.FACING, state.getValue(LilyYoungBlock.FACING)), Block.UPDATE_ALL);
    }
}
