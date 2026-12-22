package com.antcolonies.mixin;

import java.util.Set;

import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

import com.antcolonies.speed.SpawnWork;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;

import it.unimi.dsi.fastutil.objects.ObjectArraySet;
import net.minecraft.server.level.ChunkMap;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

/** The question "is a player near", asked for every chunk, goes through a plain list made once a tick ({@link SpawnWork}). */
@Mixin(ChunkMap.class)
public abstract class NearPlayersMixin {
    @Shadow
    @Final
    ServerLevel level;
    @Unique
    private Set<ServerPlayer> antcolonies$players;
    @Unique
    private int antcolonies$playersAt = -1;

    @ModifyExpressionValue(method = "anyPlayerCloseEnoughForSpawning", require = 0, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/server/level/PlayerMap;getAllPlayers()Ljava/util/Set;"))
    private Set<ServerPlayer> antcolonies$plainList(Set<ServerPlayer> all) {
        if (!SpawnWork.on) {
            return all;
        }
        int now = level.getServer().getTickCount();
        if (now != antcolonies$playersAt || antcolonies$players.size() != all.size()) {
            antcolonies$players = new ObjectArraySet<>(all);
            antcolonies$playersAt = now;
        }
        return antcolonies$players;
    }
}
