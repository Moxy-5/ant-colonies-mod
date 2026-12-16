package com.antcolonies.savanna.block.plant;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

/** A plant whose ripe fruit the animals eat ({@code animal/Grazing#fruit}): the tsamma melon, the kopje's berry shrub. The fruit goes, the plant stays. */
public interface FruitPlant {
    /** Whether a grazer finds ripe fruit on it now. */
    boolean feeds(BlockState state);

    /** Its fruit is gone (picked, or eaten): leaves again. */
    void bare(Level level, BlockPos pos);
}
