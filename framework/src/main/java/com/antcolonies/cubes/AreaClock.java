package com.antcolonies.cubes;

import it.unimi.dsi.fastutil.longs.Long2LongOpenHashMap;

/**
 * When each area of 16 by 16 by 16 blocks last changed, by one clock that only goes forward ({@link GroundVersions} keeps
 * one a world). Plain numbers, no world: tested by itself.
 *
 * <p>An area that is not remembered answers {@link #floor}: the newest change of everything forgotten. So an answer
 * never goes back, and land that was forgotten never looks unchanged when it did change (at worst it looks changed when
 * it did not, and somebody looks again for nothing).
 */
final class AreaClock {
    private final Long2LongOpenHashMap changed = new Long2LongOpenHashMap();
    private long now;
    private long floor;

    AreaClock() {
        changed.defaultReturnValue(-1);
    }

    void mark(long area) {
        changed.put(area, ++now);
    }

    long version(long area) {
        long at = changed.get(area);
        return at < 0 ? floor : at;
    }

    /** The area's land is gone from memory: its own entry is not kept. */
    void forget(long area) {
        floor = Math.max(floor, changed.remove(area));
    }

    int remembered() {
        return changed.size();
    }
}
