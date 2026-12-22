package com.antcolonies.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.antcolonies.speed.HeldLand;

import net.minecraft.server.level.ChunkHolder;
import net.minecraft.server.level.ServerChunkCache;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.status.ChunkStatus;

/** Finished land a player's ticket holds is handed over without a ticket of its own ({@link HeldLand}). */
@Mixin(ServerChunkCache.class)
public abstract class HeldLandMixin {
    @Shadow
    private ChunkHolder getVisibleChunkIfPresent(long at) {
        throw new AssertionError();
    }

    @Shadow
    private void storeInCache(long at, ChunkAccess chunk, ChunkStatus status) {
        throw new AssertionError();
    }

    @Inject(method = "getChunk(IILnet/minecraft/world/level/chunk/status/ChunkStatus;Z)Lnet/minecraft/world/level/chunk/ChunkAccess;", require = 0, cancellable = true,
            at = @At(value = "INVOKE", target = "Lnet/minecraft/server/level/ServerChunkCache;getChunkFutureMainThread(IILnet/minecraft/world/level/chunk/status/ChunkStatus;Z)Ljava/util/concurrent/CompletableFuture;"))
    private void antcolonies$atOnce(int x, int z, ChunkStatus status, boolean must, CallbackInfoReturnable<ChunkAccess> callback) {
        if (HeldLand.on) {
            long at = ChunkPos.asLong(x, z);
            ChunkHolder holder = getVisibleChunkIfPresent(at);
            if (holder != null && holder.getTicketLevel() < HeldLand.TOUCH) {
                ChunkAccess chunk = holder.getChunkIfPresent(status);
                if (chunk != null) {
                    storeInCache(at, chunk, status);
                    callback.setReturnValue(chunk);
                }
            }
        }
    }
}
