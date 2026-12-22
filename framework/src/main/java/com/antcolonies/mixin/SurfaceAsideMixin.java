package com.antcolonies.mixin;

import java.util.concurrent.CompletableFuture;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.antcolonies.worldgen.SurfaceAside;

import net.minecraft.server.level.GenerationChunkHolder;
import net.minecraft.util.StaticCache2D;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.status.ChunkStatusTasks;
import net.minecraft.world.level.chunk.status.ChunkStep;
import net.minecraft.world.level.chunk.status.WorldGenContext;

/**
 * One of the changes to Minecraft's own code in the framework: new land's surface step is handed to the spare threads
 * ({@link SurfaceAside}, where the why and the measurements are). Not required: where it cannot be put in (another mod
 * has remade this step), the game runs as it did.
 */
@Mixin(ChunkStatusTasks.class)
public abstract class SurfaceAsideMixin {
    @Inject(method = "generateSurface", at = @At("HEAD"), cancellable = true, require = 0)
    private static void antcolonies$surfaceAside(WorldGenContext context, ChunkStep step, StaticCache2D<GenerationChunkHolder> cache, ChunkAccess chunk,
            CallbackInfoReturnable<CompletableFuture<ChunkAccess>> callback) {
        if (SurfaceAside.ON) {
            callback.setReturnValue(SurfaceAside.surface(context, step, cache, chunk));
        }
    }

    @Inject(method = "generateCarvers", at = @At("HEAD"), cancellable = true, require = 0)
    private static void antcolonies$carversAside(WorldGenContext context, ChunkStep step, StaticCache2D<GenerationChunkHolder> cache, ChunkAccess chunk,
            CallbackInfoReturnable<CompletableFuture<ChunkAccess>> callback) {
        if (SurfaceAside.ON) {
            callback.setReturnValue(SurfaceAside.carvers(context, step, cache, chunk));
        }
    }
}
