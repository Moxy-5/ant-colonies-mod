package com.antcolonies.mixin;

import java.util.OptionalInt;
import java.util.function.Predicate;

import org.apache.commons.lang3.mutable.MutableObject;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

import com.antcolonies.worldgen.LandColumn;

import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.NoiseColumn;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.RandomState;

/** Opens Minecraft's walk down one column of land not made yet to {@link LandColumn}. Changes nothing. */
@Mixin(NoiseBasedChunkGenerator.class)
public interface ColumnMixin {
    @Invoker("iterateNoiseColumn")
    OptionalInt antcolonies$walkDown(LevelHeightAccessor level, RandomState random, int x, int z, MutableObject<NoiseColumn> column, Predicate<BlockState> stop);
}
