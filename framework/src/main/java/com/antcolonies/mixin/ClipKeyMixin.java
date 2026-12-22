package com.antcolonies.mixin;

import java.util.List;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

import com.antcolonies.client.ClipKeys;

import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.keyframe.Keyframe;
import software.bernie.geckolib.animation.keyframe.KeyframeLocation;
import software.bernie.geckolib.loading.math.MathValue;

/**
 * GeckoLib looks for the key of the moment: keys that carry their times ({@link ClipKeys.Timed}) are found by halving,
 * all others by GeckoLib's own walk from the clip's start. Not required: without it the walk finds the same key.
 */
@Mixin(value = AnimationController.class, remap = false)
public abstract class ClipKeyMixin {
    @Shadow
    private KeyframeLocation<Keyframe<MathValue>> getCurrentKeyFrameLocation(List<Keyframe<MathValue>> frames, double ageInTicks) {
        throw new AssertionError();
    }

    @Redirect(method = "getAnimationPointAtTick", require = 0, at = @At(value = "INVOKE",
            target = "Lsoftware/bernie/geckolib/animation/AnimationController;getCurrentKeyFrameLocation(Ljava/util/List;D)Lsoftware/bernie/geckolib/animation/keyframe/KeyframeLocation;"))
    private KeyframeLocation<Keyframe<MathValue>> antcolonies$byTime(AnimationController<?> controller, List<Keyframe<MathValue>> frames, double tick) {
        return frames instanceof ClipKeys.Timed timed ? timed.at(tick) : getCurrentKeyFrameLocation(frames, tick);
    }
}
