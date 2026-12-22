package com.antcolonies.mixin;

import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.antcolonies.worldgen.RingPlaces;

import net.minecraft.core.Holder;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.chunk.ChunkGeneratorStructureState;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.structure.StructureSet;
import net.minecraft.world.level.levelgen.structure.placement.ConcentricRingsStructurePlacement;

/**
 * The strongholds are found one by one ({@link RingPlaces}, where the why is). Not required: where it cannot be put in,
 * Minecraft finds them all at once as it did.
 */
@Mixin(ChunkGeneratorStructureState.class)
public abstract class RingPlacesMixin implements RingPlaces.Holder {
    @Shadow @Final private RandomState randomState;
    @Shadow @Final private BiomeSource biomeSource;
    @Shadow @Final private long concentricRingsSeed;
    @Shadow @Final private Map<ConcentricRingsStructurePlacement, CompletableFuture<List<ChunkPos>>> ringPositions;

    @Shadow
    public abstract void ensureStructuresGenerated();

    @Override
    public RingPlaces antcolonies$places(ConcentricRingsStructurePlacement placement) {
        ensureStructuresGenerated();
        return ringPositions.get(placement) instanceof RingPlaces places ? places : null;
    }

    @Inject(method = "generateRingPositions", at = @At("HEAD"), cancellable = true, require = 0)
    private void antcolonies$oneByOne(Holder<StructureSet> set, ConcentricRingsStructurePlacement placement, CallbackInfoReturnable<CompletableFuture<List<ChunkPos>>> callback) {
        if (placement.count() > 0) {
            callback.setReturnValue(new RingPlaces(biomeSource, randomState.sampler(), placement, concentricRingsSeed).begin());
        }
    }
}
