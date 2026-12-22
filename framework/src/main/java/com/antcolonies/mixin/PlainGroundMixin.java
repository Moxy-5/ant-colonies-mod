package com.antcolonies.mixin;

import java.util.function.BiFunction;

import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.antcolonies.speed.PlainGround;

import net.minecraft.core.Cursor3D;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.BlockCollisions;
import net.minecraft.world.level.CollisionGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;

/** The search for blocks in the way leaves out the ring round the box where nothing in it could count ({@link PlainGround}). */
@Mixin(BlockCollisions.class)
public abstract class PlainGroundMixin {
    @Shadow
    @Final
    @Mutable
    private Cursor3D cursor;

    @Inject(method = "<init>", at = @At("TAIL"), require = 0)
    private void antcolonies$boxAlone(CollisionGetter getter, Entity entity, AABB box, boolean onlySuffocating, BiFunction<?, ?, ?> result, CallbackInfo callback) {
        if (PlainGround.on && getter instanceof Level level) {
            Cursor3D inside = PlainGround.inside(level, box);
            if (inside != null) {
                cursor = inside;
            }
        }
    }
}
