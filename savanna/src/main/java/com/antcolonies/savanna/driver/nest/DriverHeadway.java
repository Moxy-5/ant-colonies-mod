package com.antcolonies.savanna.driver.nest;

import com.antcolonies.nav.Route;
import com.antcolonies.savanna.entity.DriverAntEntity;

/**
 * Whether a walk still gets anywhere. A walk has no fixed time: from the room to the second hole it goes out by the first and right
 * over the soil heap, and a small one needs over a thousand ticks for that. (Cut off after 900 she turned back just before the hole,
 * the next one too, and the nest was never dug further, measured 2026-12-25.) So she gives up only when she comes no nearer.
 */
final class DriverHeadway {
    private int left, since;

    void begins() {
        left = Integer.MAX_VALUE;
        since = 0;
    }

    /** Asked once a tick: whether for more than so many ticks she has not come nearer to the end of her way than she was before. */
    boolean isLost(DriverAntEntity ant, int most) {
        Route way = ant.getNavigator().getPlannedRoute();
        int now = way == null ? left : way.steps().size() - ant.getNavigator().getNextWaypoint();
        if (now < left) {
            left = now;
            since = 0;
        }
        return ++since > most;
    }
}
