package com.antcolonies.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Overwrite;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;

import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.status.ChunkStatus;

/**
 * What is laid on new land asks for its blocks and heights one at a time, and each asks for its chunk first; the last chunk
 * found is remembered, as nearly every ask is for the same one again (an ore vein alone looks at up to 600 heights).
 */
@Mixin(WorldGenRegion.class)
public abstract class WorldGenRegionMixin {
    @Unique private ChunkAccess antcolonies$last;

    @Shadow
    public abstract ChunkAccess getChunk(int x, int z, ChunkStatus status, boolean required);

    /**
     * @author Ant and Termite Colonies
     * @reason the same chunk as Minecraft's, without looking for it again
     */
    @Overwrite
    public ChunkAccess getChunk(int chunkX, int chunkZ) {
        ChunkAccess last = antcolonies$last;
        if (last != null) {
            ChunkPos pos = last.getPos();
            if (pos.x == chunkX && pos.z == chunkZ) {
                return last;
            }
        }
        last = getChunk(chunkX, chunkZ, ChunkStatus.EMPTY, true);
        antcolonies$last = last;
        return last;
    }
}
