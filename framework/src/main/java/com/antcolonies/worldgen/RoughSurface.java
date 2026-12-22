package com.antcolonies.worldgen;

import java.util.concurrent.atomic.AtomicLongArray;

import net.minecraft.world.level.levelgen.NoiseSettings;

/**
 * The land's rough surface, remembered for the whole world (night of 2026-12-22). To place underground water Minecraft asks
 * how high the ground roughly is at some hundred places round every chunk, up to three chunks away, and round every single
 * ground height asked for land not made yet: about 5% of the world builder's work, most of it the same places again and
 * again. The answer comes from the world's seed and the place alone (land beside chunks of an older version of the game,
 * where Minecraft blends the two, is not remembered here), so each place is worked out once and kept.
 *
 * <p>One table for each world ({@link Holder}, on its {@code RandomState}), read and written by every world-making thread without a lock: an entry is
 * one number holding both the place and its height, so it is there whole or not at all, and a newer place simply takes an
 * older one's room.
 */
public final class RoughSurface {
    /** No answer kept for this place. */
    public static final int UNKNOWN = Integer.MIN_VALUE;
    /** 262,144 places, 2 MB: about 1,000 chunks' worth, more than a player's view holds. */
    private static final int SIZE = 1 << 18;
    /** Kept in place of {@code Integer.MAX_VALUE}, Minecraft's answer where there is no ground at all. */
    private static final int NO_GROUND = 0xFFFF;

    /** {@code mixin/RandomStateMixin}: a world's own table. */
    public interface Holder {
        /** This world's table, or null for land of another height than the table was made for. */
        RoughSurface antcolonies$roughSurface(NoiseSettings settings);

        /** This world's {@link CornerColumns}, or null likewise. */
        CornerColumns antcolonies$corners(NoiseSettings settings);

        /** {@link QuickNoise#nested}, worked out once for the world. */
        boolean antcolonies$nested();
    }

    private final NoiseSettings settings;
    private final CornerColumns corners;
    private final AtomicLongArray kept = new AtomicLongArray(SIZE);

    public RoughSurface(NoiseSettings settings) {
        this.settings = settings;
        this.corners = new CornerColumns(settings);
    }

    public CornerColumns corners() {
        return corners;
    }

    public boolean fits(NoiseSettings settings) {
        return this.settings.equals(settings);
    }

    /** 48 bits: the place in steps of 4 blocks, 24 for each way (the world ends at 7.5 million steps). */
    private static long key(int x, int z) {
        return (long) (x >> 2 & 0xFFFFFF) << 24 | z >> 2 & 0xFFFFFF;
    }

    private static int room(long key) {
        long mixed = key * 0x9E3779B97F4A7C15L;
        return (int) (mixed >>> 46);
    }

    /** The rough surface kept for (x, z), both whole steps of 4 blocks, or {@link #UNKNOWN}. */
    public int get(int x, int z) {
        long key = key(x, z), entry = kept.getOpaque(room(key));
        if (entry == 0 || entry >>> 16 != key) {
            return UNKNOWN;
        }
        int level = (int) (entry & 0xFFFF);
        return level == NO_GROUND ? Integer.MAX_VALUE : level - 0x8000;
    }

    public void put(int x, int z, int level) {
        int small = level == Integer.MAX_VALUE ? NO_GROUND : level + 0x8000;
        if (small > 0 && small <= NO_GROUND && (small != NO_GROUND || level == Integer.MAX_VALUE)) {
            long key = key(x, z);
            kept.setOpaque(room(key), key << 16 | small);
        }
    }
}
