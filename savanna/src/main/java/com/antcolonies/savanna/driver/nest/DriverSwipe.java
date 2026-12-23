package com.antcolonies.savanna.driver.nest;

import com.antcolonies.savanna.entity.DriverAntEntity;

/**
 * When what happens in one swipe, in ticks from its beginning (the {@code dig} clips, {@code docs/plans/driver-ants-game/clips.md}).
 * Only the tick the soil gives is a mark in the clip; the strokes lie round it in the clip's own beat.
 *
 * @param swap    the cubes leave the block and loose bits stand in their place, just before the first stroke
 * @param gives   the stroke that brings most of it down
 * @param loosens the strokes (a soldier: the wrenches of her jaws) that knock bits off
 * @param sweeps  the strokes that throw what lies there back past her
 * @param back    so far behind her middle the nearest of it comes to lie (steps of 2 pixels): beyond her end
 */
record DriverSwipe(int swap, int gives, float[] loosens, float[] sweeps, float back) {
    /** So long before the first stroke, so that the land is drawn anew before the first bit moves (ticks). */
    private static final int AHEAD = 3;

    static DriverSwipe of(DriverAntEntity.Build build, int gives) {
        float beat = switch (build) {
            case SMALL -> 3.4F / 1.2F;
            case MEDIUM -> 3.4F;
            case SOLDIER -> 3.0F;
        };
        float[] loosens, sweeps;
        if (build == DriverAntEntity.Build.SOLDIER) {
            loosens = new float[] {gives - 30.6F, gives - 22.2F, gives - 13.4F, gives};
            sweeps = new float[6];
            for (int i = 0; i < sweeps.length; i++) {
                sweeps[i] = gives + 2 + i * beat;
            }
        } else {
            int before = build == DriverAntEntity.Build.SMALL ? 3 : 4, all = build == DriverAntEntity.Build.SMALL ? 8 : 11;
            loosens = new float[before + 2];
            sweeps = new float[all - 1];
            for (int k = 0; k < all; k++) {
                float at = gives + (k - before) * beat;
                if (k < loosens.length) {
                    loosens[k] = at;
                }
                if (k > 0) {
                    sweeps[k - 1] = at;
                }
            }
        }
        return new DriverSwipe(Math.max(1, (int) loosens[0] - AHEAD), gives, loosens, sweeps, back(build));
    }

    static float back(DriverAntEntity.Build build) {
        return switch (build) {
            case SMALL -> 2.1F;
            case MEDIUM -> 2.6F;
            case SOLDIER -> 3.6F;
        };
    }

    /** The same, so many times quicker (tests). */
    DriverSwipe hurried(int pace) {
        if (pace <= 1) {
            return this;
        }
        float[] a = loosens.clone(), b = sweeps.clone();
        for (int i = 0; i < a.length; i++) {
            a[i] /= pace;
        }
        for (int i = 0; i < b.length; i++) {
            b[i] /= pace;
        }
        int soon = Math.max(1, swap / pace);
        return new DriverSwipe(soon, Math.max(soon + 1, gives / pace), a, b, back);
    }
}
