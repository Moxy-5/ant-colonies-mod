package com.antcolonies.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.antcolonies.speed.Outlines;
import com.antcolonies.speed.SolidOnes;

import net.minecraft.world.entity.Entity;

/** What comes into and goes out of a world's reach is told to {@link SolidOnes} and {@link Outlines}: from here on it can be found, and stand in the way. */
@Mixin(targets = "net.minecraft.server.level.ServerLevel$EntityCallbacks")
public abstract class SolidOnesTrackMixin {
    @Inject(method = "onTrackingStart(Lnet/minecraft/world/entity/Entity;)V", at = @At("HEAD"), require = 0)
    private void antcolonies$in(Entity entity, CallbackInfo callback) {
        SolidOnes.in(entity.level(), entity);
        Outlines.in(entity.level(), entity);
    }

    @Inject(method = "onTrackingEnd(Lnet/minecraft/world/entity/Entity;)V", at = @At("HEAD"), require = 0)
    private void antcolonies$out(Entity entity, CallbackInfo callback) {
        SolidOnes.out(entity.level(), entity);
        Outlines.out(entity.level(), entity);
    }
}
