package com.antcolonies.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.antcolonies.client.ClipKeys;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import software.bernie.geckolib.loading.FileLoader;
import software.bernie.geckolib.loading.object.BakedAnimations;

/**
 * GeckoLib has read a clip file (on a spare thread, as the game starts or its files are read again): a signed-up one's
 * clips are held lighter ({@link ClipKeys}, where the why is). Not required: without it GeckoLib plays as it did.
 */
@Mixin(value = FileLoader.class, remap = false)
public abstract class ClipFileMixin {
    @Inject(method = "loadAnimationsFile", at = @At("RETURN"), cancellable = true, require = 0)
    private static void antcolonies$lighten(ResourceLocation file, ResourceManager manager, CallbackInfoReturnable<BakedAnimations> callback) {
        if (callback.getReturnValue() != null && ClipKeys.wanted(file)) {
            callback.setReturnValue(ClipKeys.lighten(callback.getReturnValue()));
        }
    }
}
