package com.antcolonies.animal;

import javax.annotation.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;

/**
 * Whether an animal gets anywhere on its way to a place or to somebody it keeps with (the warthog's, 2026-12-19, shared
 * 2026-12-21, review R20-29 to R20-31). Minecraft plans a way to a place out of reach to the nearest point it can get to,
 * and there the way counts as walked out: a goal that only asks "is the way done?" looks for a new one for ever at a fence.
 * <ul>
 * <li>{@link #notFor}: how long since it last came a block nearer.</li>
 * <li>{@link #lookAgain}: when to look for a way anew, without a search every turn at the obstacle.</li>
 * <li>{@link #givesUp} and {@link #aside}: keeping with somebody it cannot get to, it steps aside for a while and lives its
 * own day where it is, then tries again.</li>
 * </ul>
 * One for each thing it keeps to; {@link #reset} when it sets off and whenever it is there.
 */
public final class Nearing {
    /** No nearer for this long (ticks: 10 s) it steps aside from whom it keeps with, for so long (a minute). My picks. */
    public static final int NO_NEARER = 200, ASIDE = 1200;
    /** The place gone this far (blocks) since it last came nearer: somebody walking on, the count begins anew. */
    private static final double WALKED_ON = 6.0;
    private static final int LONG_AGO = -1_000_000;

    private double nearest = Double.MAX_VALUE;
    private int since, searchedAt = LONG_AGO, asideUntil;
    @Nullable
    private Vec3 place;
    @Nullable
    private BlockPos searchedFrom;

    /** It sets off, or it is there: the count begins anew (stepped aside, it stays so). */
    public void reset() {
        nearest = Double.MAX_VALUE;
        place = null;
        searchedAt = LONG_AGO;
        searchedFrom = null;
    }

    /** Ticks since it last came a block nearer to {@code to} than ever on this way. */
    public int notFor(Entity walker, Vec3 to) {
        double off = walker.position().distanceTo(to);
        if (off < nearest - 1.0 || place == null || place.distanceTo(to) > WALKED_ON) {
            nearest = off;
            place = to;
            since = walker.tickCount;
        }
        return walker.tickCount - since;
    }

    /**
     * Whether to look for a way anew now: every so many ticks (behind somebody who walks), or at once when its way is
     * walked out, but never again so soon from the block it last looked from (at a fence every way ends where it stands).
     */
    public boolean lookAgain(Mob walker, int every) {
        if (walker.tickCount - searchedAt < every
                && (!walker.getNavigation().isDone() || walker.blockPosition().equals(searchedFrom))) {
            return false;
        }
        searchedAt = walker.tickCount;
        searchedFrom = walker.blockPosition();
        return true;
    }

    /** On its way to whom it keeps with (asked each turn it is not there): true when it steps aside, no nearer for {@link #NO_NEARER}. */
    public boolean givesUp(Entity walker, Vec3 to) {
        if (notFor(walker, to) <= NO_NEARER) {
            return false;
        }
        asideUntil = walker.tickCount + ASIDE;
        reset();
        return true;
    }

    /** Whether it has stepped aside now: whom it keeps with is out of its reach, it does as one on its own. */
    public boolean aside(Entity walker) {
        return walker.tickCount < asideUntil;
    }
}
