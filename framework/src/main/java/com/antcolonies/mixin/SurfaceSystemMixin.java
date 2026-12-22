package com.antcolonies.mixin;

import java.util.function.Function;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

import com.antcolonies.worldgen.SurfaceBiomes;
import com.llamalad7.mixinextras.sugar.Local;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeManager;
import net.minecraft.world.level.levelgen.SurfaceSystem;

/** The surface of new land asks each block's land of {@link SurfaceBiomes}: the same answers, most of them without the weighing. */
@Mixin(SurfaceSystem.class)
public abstract class SurfaceSystemMixin {
    @ModifyArg(method = "buildSurface", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/levelgen/SurfaceRules$Context;<init>(Lnet/minecraft/world/level/levelgen/SurfaceSystem;Lnet/minecraft/world/level/levelgen/RandomState;Lnet/minecraft/world/level/chunk/ChunkAccess;Lnet/minecraft/world/level/levelgen/NoiseChunk;Ljava/util/function/Function;Lnet/minecraft/core/Registry;Lnet/minecraft/world/level/levelgen/WorldGenerationContext;)V"),
            index = 4, require = 0)
    private Function<BlockPos, Holder<Biome>> antcolonies$lands(Function<BlockPos, Holder<Biome>> weighed, @Local(argsOnly = true) BiomeManager lands) {
        return new SurfaceBiomes(lands);
    }
}
