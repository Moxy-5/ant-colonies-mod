package com.antcolonies.mixin;

import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

import com.antcolonies.worldgen.LandTree;

/** Opens the leaves of the tree of lands to {@link LandTree}. Changes nothing. */
@Mixin(targets = "net.minecraft.world.level.biome.Climate$RTree$Leaf")
public abstract class LandLeafMixin implements LandTree.Node {
    @Shadow @Final Object value;

    @Override
    public Object antcolonies$land() {
        return value;
    }
}
