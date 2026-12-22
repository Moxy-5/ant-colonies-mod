package com.antcolonies.speed;

import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;

import net.minecraft.core.registries.Registries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;

/**
 * Three pieces of the spawner's work whose answer is known beforehand, and one asked in a cheaper order. What spawns, where and how
 * often is Minecraft's own.
 *
 * <ul>
 * <li>Counting the animals each tick, Minecraft looks up the biome under every one of them for the "price" that biome puts on its
 * kind. Only a few kinds have one anywhere (skeletons, ghasts, endermen and striders in two lands of the Nether): the others
 * are counted without the look.</li>
 * <li>A spot drawn for a kind is asked first whether the kind could stand there at all (a fish in air: no), one look at the block, and
 * only then whether the land's list has the kind, the dear one. Both must say yes and neither changes anything, so their order does not show.</li>
 * <li>Whether a player is near is asked for every chunk; the players are gone through in a plain list instead of a hash table.</li>
 * </ul>
 *
 * <p>Switched in by {@code mixin/SpawnWorkMixin} and {@code mixin/NearPlayersMixin}.
 */
public final class SpawnWork {
    /** Whether the short ways are taken (false: Minecraft's own). */
    public static boolean on = !Boolean.getBoolean("antcolonies.spawnWorkOff");

    private static final Map<MinecraftServer, Set<EntityType<?>>> PRICED = new WeakHashMap<>();
    private static MinecraftServer lastServer;
    private static Set<EntityType<?>> last;

    private SpawnWork() {
    }

    /** Whether some biome puts a price on this kind. */
    public static boolean priced(ServerLevel level, EntityType<?> kind) {
        if (level.getServer() != lastServer) {
            last = PRICED.computeIfAbsent(level.getServer(), server -> {
                Set<EntityType<?>> priced = new java.util.HashSet<>();
                server.registryAccess().registryOrThrow(Registries.BIOME).forEach(biome -> priced.addAll(biome.getMobSettings().getEntityTypes()));
                return priced;
            });
            lastServer = level.getServer();
        }
        return last.contains(kind);
    }

    /** The server has stopped. */
    public static void forget() {
        PRICED.clear();
        lastServer = null;
        last = null;
    }
}
