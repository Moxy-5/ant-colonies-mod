package com.antcolonies.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import com.antcolonies.speed.SpawnReach;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.level.NaturalSpawner;
import net.minecraft.world.level.chunk.LevelChunk;

/**
 * The spawner's round of a chunk goes over the groups that could spawn there ({@link SpawnReach}, where the why and the
 * measurements are). Not required: where it cannot be put in, every group is tried as before.
 */
@Mixin(NaturalSpawner.class)
public abstract class SpawnReachMixin {
    @ModifyExpressionValue(method = "spawnForChunk", require = 0, at = @At(value = "FIELD",
            target = "Lnet/minecraft/world/level/NaturalSpawner;SPAWNING_CATEGORIES:[Lnet/minecraft/world/entity/MobCategory;"))
    private static MobCategory[] antcolonies$thoseThatCould(MobCategory[] all, @Local(argsOnly = true) ServerLevel level, @Local(argsOnly = true) LevelChunk chunk) {
        return SpawnReach.of(level, chunk, all);
    }
}
