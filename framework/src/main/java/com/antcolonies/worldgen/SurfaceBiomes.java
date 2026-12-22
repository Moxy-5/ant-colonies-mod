package com.antcolonies.worldgen;

import java.util.Arrays;
import java.util.function.Function;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeManager;

/**
 * The land each block of a chunk belongs to, for the laying of its surface (night of 2026-12-22). Minecraft keeps lands in
 * squares of 4 blocks and ruffles their borders: for each block it weighs the eight nearest squares by a wobbled distance and
 * takes the winner's land. Away from borders all eight are one land and the winner does not matter: that is seen once for
 * each 4 by 4 by 4 blocks here, and only the others are weighed. One for each chunk's making, one thread's own.
 */
public final class SurfaceBiomes implements Function<BlockPos, Holder<Biome>> {
    private static final int ROOMS = 1024;

    private final BiomeManager lands;
    private final int[] xs = new int[ROOMS], ys = new int[ROOMS], zs = new int[ROOMS];
    /** The one land round these blocks, or null where there are several. */
    private final Holder<Biome>[] only;

    @SuppressWarnings("unchecked")
    public SurfaceBiomes(BiomeManager lands) {
        this.lands = lands;
        this.only = new Holder[ROOMS];
        Arrays.fill(xs, Integer.MIN_VALUE);
    }

    @Override
    public Holder<Biome> apply(BlockPos pos) {
        // (the same eight squares as BiomeManager.getBiome)
        int x = pos.getX() - 2 >> 2, y = pos.getY() - 2 >> 2, z = pos.getZ() - 2 >> 2;
        int room = (y & 15) << 6 | (x & 7) << 3 | z & 7;
        if (xs[room] != x || ys[room] != y || zs[room] != z) {
            only[room] = one(x, y, z);
            xs[room] = x;
            ys[room] = y;
            zs[room] = z;
        }
        Holder<Biome> land = only[room];
        return land != null ? land : lands.getBiome(pos);
    }

    private Holder<Biome> one(int x, int y, int z) {
        Holder<Biome> first = lands.getNoiseBiomeAtQuart(x, y, z);
        for (int i = 1; i < 8; i++) {
            if (lands.getNoiseBiomeAtQuart(x + (i >> 2), y + (i >> 1 & 1), z + (i & 1)) != first) {
                return null;
            }
        }
        return first;
    }
}
