package com.antcolonies.mixin;

import java.util.function.Consumer;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import com.antcolonies.speed.SpawnWork;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;

import it.unimi.dsi.fastutil.objects.Object2IntOpenHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.SpawnPlacements;
import net.minecraft.world.level.LocalMobCapCalculator;
import net.minecraft.world.level.NaturalSpawner;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.biome.MobSpawnSettings;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.chunk.LevelChunk;

/** The spawner's count and its look at a spot, without the work whose answer is known ({@link SpawnWork}). Not required, any of it. */
@Mixin(NaturalSpawner.class)
public abstract class SpawnWorkMixin {
    @WrapOperation(method = "createState", require = 0, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/NaturalSpawner$ChunkGetter;query(JLjava/util/function/Consumer;)V"))
    private static void antcolonies$count(NaturalSpawner.ChunkGetter chunks, long at, Consumer<LevelChunk> count, Operation<Void> query, @Local Entity entity,
            @Local MobCategory group, @Local Object2IntOpenHashMap<MobCategory> counts, @Local(argsOnly = true) LocalMobCapCalculator near) {
        if (SpawnWork.on && entity.level() instanceof ServerLevel level && !SpawnWork.priced(level, entity.getType())) {
            query.call(chunks, at, (Consumer<LevelChunk>) chunk -> {
                if (entity instanceof Mob) {
                    near.addMob(chunk.getPos(), group);
                }
                counts.addTo(group, 1);
            });
        } else {
            query.call(chunks, at, count);
        }
    }

    @WrapOperation(method = "isValidSpawnPostitionForType", require = 0, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/NaturalSpawner;canSpawnMobAt(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/level/StructureManager;Lnet/minecraft/world/level/chunk/ChunkGenerator;Lnet/minecraft/world/entity/MobCategory;Lnet/minecraft/world/level/biome/MobSpawnSettings$SpawnerData;Lnet/minecraft/core/BlockPos;)Z"))
    private static boolean antcolonies$standsThere(ServerLevel level, StructureManager structures, ChunkGenerator generator, MobCategory group,
            MobSpawnSettings.SpawnerData kind, BlockPos pos, Operation<Boolean> listed) {
        return (!SpawnWork.on || SpawnPlacements.isSpawnPositionOk(kind.type, level, pos)) && listed.call(level, structures, generator, group, kind, pos);
    }
}
