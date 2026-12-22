package com.antcolonies.mixin;

import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

import com.antcolonies.worldgen.LandTree;

import net.minecraft.world.level.biome.Climate;

/** Opens the ranges of the tree of lands to {@link LandTree}. Changes nothing. */
@Mixin(targets = "net.minecraft.world.level.biome.Climate$RTree$Node")
public abstract class LandNodeMixin implements LandTree.Node {
    @Shadow @Final protected Climate.Parameter[] parameterSpace;

    @Override
    public Climate.Parameter[] antcolonies$ranges() {
        return parameterSpace;
    }
}
