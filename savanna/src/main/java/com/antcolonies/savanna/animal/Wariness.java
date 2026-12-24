package com.antcolonies.savanna.animal;

import java.util.HashMap;
import java.util.Map;

import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * How a singing insect takes a player (2026-12-15, {@code docs/plans/singing-insects.md}): one who keeps still where they
 * are is minded no more after {@link #STILL} ticks, till they move again, so whoever sits down beside a hushed singer hears
 * it strike up. (A player's own last move is no use for this on the server: it is read as none at all.)
 */
final class Wariness {
    /** Still this long (ticks), within this far of one spot (blocks), a player is no danger. */
    static final int STILL = 200;
    static final double SPOT = 0.3;

    private record Seen(Vec3 at, int since, int last) {
    }

    private final Map<Integer, Seen> seen = new HashMap<>();

    /** Whether a player it has gone on looking at has kept still so long. */
    boolean still(Player p, int now) {
        Seen s = seen.get(p.getId());
        return s != null && now - s.last <= 40 && now - s.since >= STILL && s.at.distanceToSqr(p.position()) < SPOT * SPOT;
    }

    /** Looks at a player (at each of its insect's watches, {@code now} its age): whether they are to be minded. */
    boolean minds(Player p, int now) {
        Seen s = seen.get(p.getId());
        boolean same = s != null && now - s.last <= 40 && s.at.distanceToSqr(p.position()) < SPOT * SPOT;
        Seen next = same ? new Seen(s.at, s.since, now) : new Seen(p.position(), now, now);
        seen.put(p.getId(), next);
        if (seen.size() > 8) {
            seen.values().removeIf(o -> now - o.last > 40);
        }
        return now - next.since < STILL;
    }
}
