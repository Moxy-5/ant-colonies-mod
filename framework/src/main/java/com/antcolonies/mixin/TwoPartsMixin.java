package com.antcolonies.mixin;

import org.spongepowered.asm.mixin.Mixin;

import com.antcolonies.worldgen.QuickNoise;

/** Lets {@link QuickNoise} read Minecraft's two-part recipe steps, which only its own package can see. Changes nothing. */
@Mixin(targets = "net.minecraft.world.level.levelgen.DensityFunctions$Ap2")
public abstract class TwoPartsMixin implements QuickNoise.TwoParts {
}
