package com.antcolonies.speed;

import java.util.NoSuchElementException;

import it.unimi.dsi.fastutil.objects.ObjectIterator;

/**
 * Minecraft's search for changed chunks to save, a tenth of the loaded land a tick.
 *
 * <p>Every tick Minecraft goes through every loaded chunk (about 3500 with a view of 16) to find those changed since they were
 * last saved, 20 at the most, and each of them again only after 10 seconds: measured (2026-12-22), 0.8 ms of a tick of 15.3,
 * nearly all of it finding nothing. Now a tick looks at the next tenth and the one after goes on from there: a changed chunk is
 * written to disk up to half a second later than it was (in fast flight over new land up to about 12 seconds), and the work of a tick is a tenth. What is saved is the same, and leaving
 * a world, pausing or {@code /save-all} still save everything at once (that is another way through Minecraft's code).
 *
 * <p>Switched in by {@code mixin/SaveRoundMixin}, one for each world.
 */
public final class SaveRound {
    /** Whether a tick looks at a part only (false: Minecraft's own way; {@code watch/Flight} sets it to measure). */
    public static boolean on = !Boolean.getBoolean("antcolonies.saveRoundOff");
    /** The round is made in this many ticks. */
    static final int TICKS = 10;

    /** How many chunks into the round the next tick starts. */
    private int from;

    /** The chunks this tick looks at: the next part of {@code all}, which are {@code size}. */
    public <T> ObjectIterator<T> part(ObjectIterator<T> all, int size) {
        if (!on) {
            return all;
        }
        if (from >= size) {
            from = 0;
        }
        for (int i = 0; i < from && all.hasNext(); i++) {
            all.next();
        }
        int most = size / TICKS + 1;
        return new ObjectIterator<>() {
            private int seen;

            @Override
            public boolean hasNext() {
                return seen < most && all.hasNext();
            }

            @Override
            public T next() {
                if (!hasNext()) {
                    throw new NoSuchElementException();
                }
                seen++;
                from++;
                return all.next();
            }
        };
    }
}
