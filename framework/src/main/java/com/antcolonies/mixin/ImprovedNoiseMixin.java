package com.antcolonies.mixin;

import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Overwrite;
import org.spongepowered.asm.mixin.Shadow;

import com.antcolonies.worldgen.QuickPerlin;

import net.minecraft.world.level.levelgen.synth.ImprovedNoise;

/** One layer of noise, worked out by {@link QuickPerlin}: the same number, sooner. */
@Mixin(ImprovedNoise.class)
public abstract class ImprovedNoiseMixin implements QuickPerlin.Layer {
    @Shadow @Final private byte[] p;

    /**
     * @author Ant and Termite Colonies
     * @reason the same sum without a look through four objects for each corner
     */
    @Overwrite
    private double sampleAndLerp(int gridX, int gridY, int gridZ, double deltaX, double weirdDeltaY, double deltaZ, double deltaY) {
        return QuickPerlin.layer(p, gridX, gridY, gridZ, deltaX, weirdDeltaY, deltaZ, QuickPerlin.eased(deltaY));
    }

    @Override
    public byte[] antcolonies$shuffled() {
        return p;
    }
}
