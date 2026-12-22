package com.antcolonies.worldgen;

import java.util.concurrent.CompletableFuture;

import net.minecraft.Util;
import net.minecraft.server.level.GenerationChunkHolder;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.util.StaticCache2D;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ProtoChunk;
import net.minecraft.world.level.chunk.status.ChunkStep;
import net.minecraft.world.level.chunk.status.WorldGenContext;
import net.minecraft.world.level.levelgen.GenerationStep;
import net.minecraft.world.level.levelgen.blending.Blender;

/**
 * New land's surface step done on the world builder's spare threads (BUGS 685; the user, 2026-12-18: chunks load slowly).
 *
 * <p>Minecraft makes a chunk in steps. Two of them, the biomes and the land's shape, it hands to its spare threads, many
 * chunks side by side; the rest (the structures' plans, the surface, the caves, the features) it does on one lane, one
 * chunk at a time, and on a fast PC that lane sets the pace of new land while most cores stand idle. Measured
 * (2026-12-18, flights at view 16): the surface step, which turns the top of the raw stone into grass, sand and the
 * deepslate below, is 47% of the lane's work, about 10 ms a chunk, all of it Minecraft's own.
 *
 * <p>The surface step reads and writes only its own chunk's blocks (its neighbours it asks only for their biomes, long
 * made; a steppe river may still be writing its own in, but no surface rule names that land), and no other step may touch that chunk until it is done: the same footing the land's
 * shape stands on, which is why Minecraft can do that one aside. So it is handed to the spare threads the same way
 * ({@code NoiseBasedChunkGenerator.fillFromNoise} is the pattern), and the lane goes on with other chunks meanwhile.
 * The very same code runs with the very same inputs: the land does not change by a block.
 *
 * <p>The next step, the caves and the highland's rivers cut into the land, stands on the same footing and goes the same way
 * (night of 2026-12-22): each chunk digs in its own blocks alone with its own dice, asking its neighbours only which kinds
 * of cave their land starts. It was a tenth of what the lane had left.
 *
 * <p>Switched in by {@code mixin/SurfaceAsideMixin}; {@code -Dantcolonies.surfaceOnLane=true} leaves Minecraft's own way
 * (for measuring one against the other, {@code FLIGHT_SURFACE=lane} in {@code tools/flight.sh}).
 */
public final class SurfaceAside {
    /** Whether the surface step is handed to the spare threads (false: Minecraft's own way, on the lane). */
    public static final boolean ON = !Boolean.getBoolean("antcolonies.surfaceOnLane");

    private static final java.util.concurrent.atomic.AtomicLong BUILT = new java.util.concurrent.atomic.AtomicLong();

    private SurfaceAside() {
    }

    /** How many chunks' surfaces were built aside in this sitting (the proof that the change is switched in: a test and the flight read it). */
    public static long built() {
        return BUILT.get();
    }

    /** Minecraft's {@code ChunkStatusTasks.generateSurface}, on a spare thread: done when the chunk's surface is built. */
    public static CompletableFuture<ChunkAccess> surface(WorldGenContext context, ChunkStep step, StaticCache2D<GenerationChunkHolder> cache, ChunkAccess chunk) {
        return CompletableFuture.supplyAsync(Util.wrapThreadWithTaskName("wgen_surface", () -> {
            ServerLevel level = context.level();
            WorldGenRegion region = new WorldGenRegion(level, cache, step, chunk);
            context.generator().buildSurface(region, level.structureManager().forWorldGenRegion(region), level.getChunkSource().randomState(), chunk);
            BUILT.incrementAndGet();
            return chunk;
        }), Util.backgroundExecutor());
    }

    /** Minecraft's {@code ChunkStatusTasks.generateCarvers}, on a spare thread: done when the chunk's caves are dug. */
    public static CompletableFuture<ChunkAccess> carvers(WorldGenContext context, ChunkStep step, StaticCache2D<GenerationChunkHolder> cache, ChunkAccess chunk) {
        return CompletableFuture.supplyAsync(Util.wrapThreadWithTaskName("wgen_carvers", () -> {
            ServerLevel level = context.level();
            WorldGenRegion region = new WorldGenRegion(level, cache, step, chunk);
            if (chunk instanceof ProtoChunk made) {
                Blender.addAroundOldChunksCarvingMaskFilter(region, made);
            }
            context.generator().applyCarvers(region, level.getSeed(), level.getChunkSource().randomState(), level.getBiomeManager(),
                    level.structureManager().forWorldGenRegion(region), chunk, GenerationStep.Carving.AIR);
            return chunk;
        }), Util.backgroundExecutor());
    }
}
