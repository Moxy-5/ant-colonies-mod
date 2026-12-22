package com.antcolonies.mixin;

import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.Overwrite;

import com.antcolonies.worldgen.QuickPerlin;

import it.unimi.dsi.fastutil.doubles.DoubleList;
import net.minecraft.world.level.levelgen.synth.ImprovedNoise;
import net.minecraft.world.level.levelgen.synth.PerlinNoise;

/** Minecraft's stack of noise layers is summed by {@link QuickPerlin}: the same number, sooner. */
@Mixin(PerlinNoise.class)
public abstract class PerlinNoiseMixin {
    @Shadow @Final private ImprovedNoise[] noiseLevels;
    @Shadow @Final private DoubleList amplitudes;
    @Shadow @Final private double lowestFreqValueFactor;
    @Shadow @Final private double lowestFreqInputFactor;

    @Unique private QuickPerlin antcolonies$quick;

    @Shadow
    @Deprecated
    public abstract double getValue(double x, double y, double z, double yScale, double yMax, boolean useFixedY);

    @Inject(method = "<init>", at = @At("RETURN"), require = 0)
    private void antcolonies$lay(CallbackInfo callback) {
        antcolonies$quick = QuickPerlin.of(noiseLevels, amplitudes, lowestFreqInputFactor, lowestFreqValueFactor);
    }

    /**
     * @author Ant and Termite Colonies
     * @reason the same sum on numbers laid side by side
     */
    @Overwrite
    public double getValue(double x, double y, double z) {
        QuickPerlin quick = antcolonies$quick;
        return quick != null ? quick.at(x, y, z) : getValue(x, y, z, 0.0, 0.0, false);
    }
}
