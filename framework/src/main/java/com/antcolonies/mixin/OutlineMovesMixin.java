package com.antcolonies.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.antcolonies.speed.Outlines;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;

/** A hit box that moves makes its animal's outline be drawn again ({@link Outlines}). Every move of a box goes through here. */
@Mixin(Entity.class)
public abstract class OutlineMovesMixin {
    @Inject(method = "setBoundingBox", at = @At("HEAD"), require = 1)
    private void antcolonies$moved(AABB box, CallbackInfo callback) {
        if (this instanceof Outlines.Outlined part && part.antcolonies$outline() != null) {
            part.antcolonies$outline().moved = true;
        }
    }
}
