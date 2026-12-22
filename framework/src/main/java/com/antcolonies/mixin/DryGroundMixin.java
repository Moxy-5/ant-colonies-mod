package com.antcolonies.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.antcolonies.speed.DryGround;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;

/** The look for water round a body ends at once where the land holds none ({@link DryGround}); it only ever does anything where it finds some. */
@Mixin(Entity.class)
public abstract class DryGroundMixin {
    @Shadow
    private AABB bb;

    @Shadow
    public abstract Level level();

    @Inject(method = "updateFluidHeightAndDoFluidPushing()V", at = @At("HEAD"), require = 0, cancellable = true)
    private void antcolonies$dry(CallbackInfo callback) {
        if (DryGround.on && DryGround.dry(level(), bb)) {
            callback.cancel();
        }
    }
}
