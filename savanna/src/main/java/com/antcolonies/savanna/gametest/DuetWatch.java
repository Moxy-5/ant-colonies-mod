package com.antcolonies.savanna.gametest;

import com.antcolonies.entity.body.Duets;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.Mob;

/**
 * Watches two animals' duet in a game test, each tick (Neon's play-duets plan, step 4, 2026-11-28): when it started, how
 * far into its clips it got, whether it was cut, how far either stood from the spot its duet puts it on (the server's
 * {@link com.antcolonies.entity.body.Placement}: none at all, after the lead's ease), and whether either was ever in a
 * block. Shared by the otters' and the cubs' tests.
 */
final class DuetWatch<A extends Mob & Duets.Dancer, B extends Mob & Duets.Dancer> {
    final A a;
    final B b;
    long startedAt = -1, endedAt = -1;
    String name = "none";
    int furthest = -1, ticks = -1;
    double worstOff;
    String inBlock = "";
    /** How many duets they started (a duet ends, and the next round may start another). */
    int duets;

    DuetWatch(A a, B b) {
        this.a = a;
        this.b = b;
    }

    void tick(GameTestHelper helper) {
        boolean on = a.duet().on() && b.duet().on();
        if (on && startedAt < 0) {
            startedAt = helper.getTick();
            endedAt = -1;
            duets++;
            Duets.Duet d = a.duet().duet();
            name = d == null ? "?" : d.name();
            ticks = d == null ? -1 : d.ticks();
            furthest = -1;
        }
        if (on) {
            furthest = Math.max(furthest, a.duet().clipTick());
            long now = helper.getLevel().getGameTime();
            for (Mob m : new Mob[] {a, b}) {
                double[] at = ((Duets.Dancer) m).duet().placeAt(now);
                Duets.Duet d = ((Duets.Dancer) m).duet().duet();
                if (at != null && d != null && ((Duets.Dancer) m).duet().clipTick() > 0) {
                    double dx = m.getX() - at[0], dz = m.getZ() - at[1];
                    worstOff = Math.max(worstOff, Math.sqrt(dx * dx + dz * dz));
                }
            }
        }
        if (!on && startedAt >= 0 && endedAt < 0 && !a.duet().on() && !b.duet().on()) {
            endedAt = helper.getTick();
        }
        for (Mob m : new Mob[] {a, b}) {
            if (inBlock.isEmpty() && m.isAlive() && !m.level().noBlockCollision(m, m.getBoundingBox().deflate(0.05))) {
                inBlock = (m == a ? "A" : "B") + " at t" + helper.getTick() + " " + m.blockPosition();
            }
        }
    }

    /** It started, and has ended since. */
    boolean over() {
        return startedAt >= 0 && endedAt >= 0;
    }

    /** It played to its last tick (not cut). */
    boolean playedOut() {
        return ticks > 0 && furthest >= ticks;
    }

    /** Starts watching for the next duet (a later round's). */
    void next() {
        startedAt = -1;
        endedAt = -1;
    }

    @Override
    public String toString() {
        return String.format("%s: %d duet(s), started t%d, ended t%d, its clips to tick %d of %d, worst off its spot %.3f%s", name, duets,
                startedAt, endedAt, furthest, ticks, worstOff, inBlock.isEmpty() ? "" : ", in a block: " + inBlock);
    }
}
