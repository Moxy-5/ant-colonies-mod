package com.antcolonies.mixin;

import java.util.Collection;
import java.util.Map;

import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.antcolonies.entity.body.SteadyController;

import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.keyframe.BoneAnimationQueue;
import software.bernie.geckolib.cache.object.GeoBone;

/**
 * GeckoLib makes nine empty lists for every bone of every animal each frame, to hand each bone its numbers through, and
 * throws them away after. An animal's player ({@link SteadyController}) keeps its lists while it is drawn on the same
 * bones: GeckoLib's processor takes out of each list the one number put in, so each frame finds them empty. Not
 * required: without it they are made each frame as before.
 */
@Mixin(value = AnimationController.class, remap = false)
public abstract class ClipQueueMixin {
    @Shadow
    @Final
    protected Map<String, BoneAnimationQueue> boneAnimationQueues;
    @Unique
    private GeoBone[] antcolonies$bones;

    @Inject(method = "createInitialQueues", at = @At("HEAD"), cancellable = true, require = 0)
    private void antcolonies$keepLists(Collection<GeoBone> bones, CallbackInfo callback) {
        if (!((Object) this instanceof SteadyController<?>)) {
            return;
        }
        GeoBone[] kept = antcolonies$bones;
        if (kept != null && kept.length == bones.size() && boneAnimationQueues.size() == kept.length) {
            int i = 0;
            for (GeoBone bone : bones) {
                if (kept[i] != bone) {
                    break;
                }
                i++;
            }
            if (i == kept.length) {
                callback.cancel();
                return;
            }
        }
        antcolonies$bones = bones.toArray(new GeoBone[0]);
    }
}
