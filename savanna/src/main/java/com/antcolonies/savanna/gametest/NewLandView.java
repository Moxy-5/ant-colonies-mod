package com.antcolonies.savanna.gametest;

import java.lang.reflect.InvocationHandler;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Proxy;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.WorldGenLevel;

/**
 * The world as a feature of new land sees it, for a test on land that is already there: only the 3 by 3 chunks round its own
 * are made so far. Asking for a biome past them stops the world's making with "Requested chunk unavailable during world
 * generation", a crash no test on finished land can meet (BUGS 656); here it throws the same, and so does a block set past
 * them. A biome asked for with {@code getBiome} is looked for up to 2 blocks off, so it may lie past them too.
 */
public final class NewLandView {
    private NewLandView() {
    }

    /** {@code level} with only the 48 by 48 blocks from {@code x0, z0} (a chunk's corner) made. */
    public static WorldGenLevel of(ServerLevel level, int x0, int z0) {
        InvocationHandler seen = (view, method, args) -> {
            String name = method.getName();
            if (name.equals("getNoiseBiome")) {
                within((int) args[0] >> 2, (int) args[2] >> 2, x0, z0, "a biome was asked for");
            } else if (name.equals("setBlock")) {
                BlockPos at = (BlockPos) args[0];
                within(at.getX() >> 4, at.getZ() >> 4, x0, z0, "a block was set");
            } else if (name.equals("getBiome")) {
                return InvocationHandler.invokeDefault(view, method, args); // (by way of getNoiseBiome, above)
            } else if (name.equals("getBiomeManager")) {
                return level.getBiomeManager().withDifferentSource((x, y, z) -> {
                    within(x >> 2, z >> 2, x0, z0, "a biome was asked for");
                    return level.getNoiseBiome(x, y, z);
                });
            }
            try {
                return method.invoke(level, args);
            } catch (InvocationTargetException e) {
                throw e.getCause();
            }
        };
        return (WorldGenLevel) Proxy.newProxyInstance(WorldGenLevel.class.getClassLoader(), new Class<?>[] {WorldGenLevel.class}, seen);
    }

    private static void within(int cx, int cz, int x0, int z0, String what) {
        if (cx < x0 >> 4 || cx > (x0 >> 4) + 2 || cz < z0 >> 4 || cz > (z0 >> 4) + 2) {
            throw new IllegalStateException(what + " in chunk " + cx + " " + cz + ", past the 3 by 3 chunks from " + (x0 >> 4) + " " + (z0 >> 4));
        }
    }
}
