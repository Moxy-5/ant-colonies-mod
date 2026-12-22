package com.antcolonies.mixin;

import java.util.stream.Stream;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.antcolonies.speed.OwnCells;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

/** Whether a head is stuck in a block and whether a body stands in fire: no, where the cells it is in hold neither ({@link OwnCells}). */
@Mixin(Entity.class)
public abstract class OwnCellsMixin {
    @Shadow
    private EntityDimensions dimensions;

    @Shadow
    public abstract Level level();

    @Shadow
    public abstract double getX();

    @Shadow
    public abstract double getEyeY();

    @Shadow
    public abstract double getZ();

    @Inject(method = "isInWall", at = @At("HEAD"), require = 0, cancellable = true)
    private void antcolonies$inAir(CallbackInfoReturnable<Boolean> callback) {
        if (OwnCells.on && OwnCells.inAir(level(), getX(), getEyeY(), getZ(), dimensions.width() * 0.8F)) {
            callback.setReturnValue(false);
        }
    }

    /** Minecraft only asks whether none of these is fire or lava: of no blocks at all, none is. */
    @WrapOperation(method = "move", require = 0, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/Level;getBlockStatesIfLoaded(Lnet/minecraft/world/phys/AABB;)Ljava/util/stream/Stream;"))
    private Stream<BlockState> antcolonies$noFire(Level level, AABB box, Operation<Stream<BlockState>> cells) {
        return OwnCells.on && OwnCells.noFire(level, box) ? Stream.empty() : cells.call(level, box);
    }
}
