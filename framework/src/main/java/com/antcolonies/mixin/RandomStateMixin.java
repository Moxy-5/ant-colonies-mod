package com.antcolonies.mixin;

import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;

import com.antcolonies.worldgen.CornerColumns;
import com.antcolonies.worldgen.QuickNoise;
import com.antcolonies.worldgen.RoughSurface;

import net.minecraft.world.level.levelgen.NoiseRouter;
import net.minecraft.world.level.levelgen.NoiseSettings;
import net.minecraft.world.level.levelgen.RandomState;

/** A world's memory of its land's rough surface and the columns asked of it ({@link RoughSurface}, {@link CornerColumns}), kept as long as the world is. */
@Mixin(RandomState.class)
public abstract class RandomStateMixin implements RoughSurface.Holder {
    @Shadow @Final private NoiseRouter router;
    @Unique private volatile RoughSurface antcolonies$rough;
    @Unique private volatile Boolean antcolonies$nested;

    @Override
    public RoughSurface antcolonies$roughSurface(NoiseSettings settings) {
        if (!QuickNoise.ON) {
            return null;
        }
        RoughSurface rough = antcolonies$rough;
        if (rough == null) {
            synchronized (this) {
                rough = antcolonies$rough;
                if (rough == null) {
                    antcolonies$rough = rough = new RoughSurface(settings);
                }
            }
        }
        return rough.fits(settings) ? rough : null;
    }

    @Override
    public CornerColumns antcolonies$corners(NoiseSettings settings) {
        RoughSurface rough = antcolonies$roughSurface(settings);
        return rough == null ? null : rough.corners();
    }

    @Override
    public boolean antcolonies$nested() {
        Boolean nested = antcolonies$nested;
        if (nested == null) { // (two threads at once may both look: the same answer)
            antcolonies$nested = nested = QuickNoise.nested(router);
        }
        return nested;
    }
}
