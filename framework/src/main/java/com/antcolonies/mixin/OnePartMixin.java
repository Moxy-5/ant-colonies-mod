package com.antcolonies.mixin;

import org.spongepowered.asm.mixin.Mixin;

import com.antcolonies.worldgen.QuickNoise;

/** Lets {@link QuickNoise} read Minecraft's one-part recipe steps, which only its own package can see. Changes nothing. */
@Mixin(targets = {"net.minecraft.world.level.levelgen.DensityFunctions$Mapped", "net.minecraft.world.level.levelgen.DensityFunctions$MulOrAdd"})
public abstract class OnePartMixin implements QuickNoise.OnePart {
}
