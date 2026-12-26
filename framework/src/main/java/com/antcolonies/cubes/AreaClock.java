package com.antcolonies.cubes;

import java.util.Arrays;

import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;

/**
 * When each area of 16 by 16 by 16 blocks last changed, by one clock that only goes forward ({@link GroundVersions} keeps
 * one a world). Plain numbers, no world: tested by itself.
 *
 * <p>Only columns somebody has asked about are remembered. The first answer about a column is always a new number, and
 * land that is not loaded gives a new number every time and is never remembered: so an answer worked out while part of
 * the land was missing (which reads as solid) never counts as still true once that land is there.
 */
final class AreaClock {
    /** By column of sections (a chunk): each section's last change. */
    private final Long2ObjectOpenHashMap<long[]> asked = new Long2ObjectOpenHashMap<>();
    private long now;

    /** Something in this section changed. */
    void mark(long column, int section) {
        long[] sections = asked.get(column);
        if (sections != null && section >= 0 && section < sections.length) {
            sections[section] = ++now;
        }
    }

    /** The section's version; {@code sections}: how many a column has; {@code loaded}: whether its land is there now. */
    long version(long column, int section, int sections, boolean loaded) {
        if (!loaded) {
            return ++now;
        }
        long[] stamps = asked.get(column);
        if (stamps == null) {
            stamps = new long[sections];
            Arrays.fill(stamps, ++now);
            asked.put(column, stamps);
        }
        return stamps[Math.clamp(section, 0, sections - 1)];
    }

    /** The column's land goes out of memory. */
    void forget(long column) {
        asked.remove(column);
    }

    int remembered() {
        return asked.size();
    }
}
