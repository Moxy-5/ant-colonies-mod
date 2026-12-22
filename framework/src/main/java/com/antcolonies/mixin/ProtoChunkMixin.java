package com.antcolonies.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.chunk.ProtoChunk;

/**
 * A block laid in a chunk still being made is laid without the check that no second thread is laying one there (a lock and an
 * unlock for each block, which only ever stops the game with an error). Minecraft's own land filling leaves it out the same
 * way; the steps of a chunk's making come one after the other.
 */
@Mixin(ProtoChunk.class)
public abstract class ProtoChunkMixin {
    @Redirect(method = "setBlockState", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/chunk/LevelChunkSection;setBlockState(IIILnet/minecraft/world/level/block/state/BlockState;)Lnet/minecraft/world/level/block/state/BlockState;"), require = 0)
    private BlockState antcolonies$lay(LevelChunkSection section, int x, int y, int z, BlockState state) {
        return section.setBlockState(x, y, z, state, false);
    }
}
