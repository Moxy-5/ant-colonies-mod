package com.antcolonies.savanna.animal;

import java.util.HashMap;
import java.util.Map;

import net.minecraft.core.BlockPos;

/**
 * What an animal gave up on, left out of its next choices for a while (review R20-83: it chose the same food out of its
 * reach again and passed over the food beside it). An animal or remains is known by its UUID, a block by its place. Not
 * saved. The times are its owner's own ticks ({@code tickCount}).
 */
final class GivenUp {
    /** Left out this long (ticks: 5 minutes). */
    static final int A_WHILE = 6000;
    /** Food this near a block given up on is left out with it (blocks): it lies behind the same wall, mostly. */
    private static final double BESIDE = 2.0;

    private final Map<Object, Integer> until = new HashMap<>();

    /** Gives this up from {@code now} on, for this long. */
    void leave(Object what, int now, int forTicks) {
        until.values().removeIf(t -> now >= t);
        until.put(what, now + forTicks);
    }

    /** Whether this very one is left out now. */
    boolean has(Object what, int now) {
        Integer t = until.get(what);
        return t != null && now < t;
    }

    /** Whether this block, or one right beside it, is left out now. */
    boolean near(BlockPos at, int now) {
        for (Map.Entry<Object, Integer> e : until.entrySet()) {
            if (now < e.getValue() && e.getKey() instanceof BlockPos p && p.distSqr(at) <= BESIDE * BESIDE) {
                return true;
            }
        }
        return false;
    }
}
