package com.antcolonies.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.antcolonies.worldgen.RingPlaces;

import net.minecraft.world.level.chunk.ChunkGeneratorStructureState;
import net.minecraft.world.level.levelgen.structure.placement.ConcentricRingsStructurePlacement;

/**
 * "Does this chunk hold a stronghold?" is asked of {@link RingPlaces}, which looks for no more of them than the answer takes.
 * Not required: where it cannot be put in, Minecraft reads the whole list, which waits until all are found, as it did.
 */
@Mixin(ConcentricRingsStructurePlacement.class)
public abstract class RingPlacementMixin {
    @Inject(method = "isPlacementChunk", at = @At("HEAD"), cancellable = true, require = 0)
    private void antcolonies$askThatOneAlone(ChunkGeneratorStructureState state, int x, int z, CallbackInfoReturnable<Boolean> callback) {
        if (state instanceof RingPlaces.Holder holder) {
            RingPlaces places = holder.antcolonies$places((ConcentricRingsStructurePlacement) (Object) this);
            if (places != null) {
                callback.setReturnValue(places.in(x, z));
            }
        }
    }
}
