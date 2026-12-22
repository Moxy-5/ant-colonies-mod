package com.antcolonies.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.antcolonies.worldgen.LandTree;

import net.minecraft.world.level.biome.Climate;

/** The search for a spot's land goes through {@link LandTree}: the same land, found quicker. */
@Mixin(targets = "net.minecraft.world.level.biome.Climate$RTree")
public abstract class LandTreeMixin {
    @Unique private LandTree antcolonies$tree;

    @Inject(method = "<init>", at = @At("RETURN"), require = 0)
    private void antcolonies$lay(@Coerce Object root, CallbackInfo callback) {
        if (root instanceof LandTree.Node node) {
            antcolonies$tree = new LandTree(node);
        }
    }

    @Inject(method = "search", at = @At("HEAD"), cancellable = true, require = 0)
    private void antcolonies$search(Climate.TargetPoint climate, @Coerce Object distance, CallbackInfoReturnable<Object> callback) {
        if (antcolonies$tree != null) {
            callback.setReturnValue(antcolonies$tree.search(new long[] {climate.temperature(), climate.humidity(), climate.continentalness(), climate.erosion(),
                    climate.depth(), climate.weirdness(), 0}));
        }
    }
}
