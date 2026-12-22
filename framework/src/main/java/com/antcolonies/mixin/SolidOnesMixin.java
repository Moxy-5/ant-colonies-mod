package com.antcolonies.mixin;

import java.util.List;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import com.antcolonies.speed.SolidOnes;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.VoxelShape;

/** A move asks the list of things that stand in the way first ({@link SolidOnes}). Not required: without it Minecraft's own search runs. */
@Mixin(Entity.class)
public abstract class SolidOnesMixin {
    @WrapOperation(method = "collide", require = 0, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/Level;getEntityCollisions(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/phys/AABB;)Ljava/util/List;"))
    private List<VoxelShape> antcolonies$noneInTheWay(Level level, Entity mover, AABB box, Operation<List<VoxelShape>> look) {
        return SolidOnes.none(level, mover, box) ? List.of() : look.call(level, mover, box);
    }
}
