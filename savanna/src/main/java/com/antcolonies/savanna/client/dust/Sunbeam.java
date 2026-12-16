package com.antcolonies.savanna.client.dust;

/**
 * A grotto's sunbeam as numbers ({@code docs/plans/rocky-steppe.md}, "The grotto's sunbeams"; the user, 2026-12-16: "that sounds perfect"): Neon's look from
 * its grotto page ({@code references/rocky_steppe/wonders_and_grotto_studio.html} on {@code neon/studio}, its part 5), two crossed see-through ribbons of
 * gold light with specks of dust rising slowly through them, but standing straight down in its own block column and as wide as it (the user: "it goes
 * straight down with the block"): that column is open air from the floor to where the light comes in, so the beam never shows inside a block. Strong while
 * the sun stands high, fading and warming as it gets low, none at night. Drawn by {@code client/SunbeamParticle}; pictured offline by {@code SunbeamTest}.
 */
public final class Sunbeam {
    /** Half its width: its block's, a hair inside (my pick, after the user's ask; Neon's narrowed at the top and widened to 0.92 at the floor). */
    public static final double HALF = 0.49;
    /** Its ribbons start this far over the floor (Neon's). */
    public static final double FOOT = 0.15;
    /** Its colour and how clear: by day, and with the sun low (Neon's dry midday and dusk). */
    public static final float[] DAY = {1.0F, 0.96F, 0.80F}, WARM = {1.0F, 0.82F, 0.56F};
    public static final double DAY_ALPHA = 0.17, WARM_ALPHA = 0.14;
    /**
     * Neon's ribbons are flat, edge to edge; ours fade out to their sides and ends (the picture {@code kopje_sunbeam}, which lets through about two thirds
     * as much in all), so they are drawn this much clearer, to give as much light in all as Neon's (my pick).
     */
    public static final double SOFT = 1.5;
    /** Neon's 8 specks to a beam 5.35 blocks deep; as many to the block in any beam, 4 to 16. */
    static final double MOTES_A_BLOCK = 8 / 5.35;
    static final int LEAST_MOTES = 4, MOST_MOTES = 16;
    /** A speck: half its size, how clear at most, how far it sways; its colour (Neon's). */
    public static final double MOTE_HALF = 0.048, MOTE_ALPHA = 0.82, SWAY = 0.35;
    public static final float[] MOTE = {1.0F, 0.94F, 0.72F};
    /** How far a speck's corners reach from its middle at most, whichever way it is turned to face the eye: with its sway, inside its column. */
    public static final double MOTE_REACH = MOTE_HALF * Math.sqrt(2);
    /** The sun's angle from overhead, degrees, at which the beam starts to fade, and is gone (my picks: low sun hardly gets down a shaft). */
    static final double FADES = 40, GONE = 65;

    private Sunbeam() {
    }

    /** The sun's angle from straight overhead in degrees at a time of day: below 0 in the morning (east), above 0 in the afternoon (west); Minecraft's own sky. */
    public static double sun(long dayTime) {
        double d = frac(dayTime / 24000.0 - 0.25), e = 0.5 - Math.cos(d * Math.PI) / 2.0, a = (d * 2.0 + e) / 3.0 * 360;
        return a > 180 ? a - 360 : a;
    }

    /** How strong the beam is, 0 to 1: full while the sun stands high, fading as it gets low, none at night. */
    public static double strength(long dayTime) {
        return 1 - smooth(FADES, GONE, Math.abs(sun(dayTime)));
    }

    /** How warm its colour is, 0 (Neon's midday) to 1 (Neon's dusk). */
    public static double warmth(long dayTime) {
        return smooth(20, 55, Math.abs(sun(dayTime)));
    }

    /** Its colour and clearness at a time of day, into {@code rgba}. */
    public static void colour(long dayTime, float[] rgba) {
        float w = (float) warmth(dayTime);
        for (int i = 0; i < 3; i++) {
            rgba[i] = DAY[i] + (WARM[i] - DAY[i]) * w;
        }
        rgba[3] = (float) ((DAY_ALPHA + (WARM_ALPHA - DAY_ALPHA) * w) * SOFT * strength(dayTime));
    }

    /** How many specks rise through a beam so deep. */
    public static int motes(double deep) {
        return Math.max(LEAST_MOTES, Math.min(MOST_MOTES, (int) Math.round(deep * MOTES_A_BLOCK)));
    }

    /**
     * Speck {@code m} of a beam ({@code seed} sets them apart) {@code seconds} on, as Neon's: it rises from the floor to the top and starts again, swaying
     * as it goes, clearest halfway. Into {@code out}: x and z off the beam's middle, its height, and how clear (0 to 1).
     */
    public static void mote(int m, int seed, double seconds, double floor, double top, double[] out) {
        double u = frac(seconds * 0.08 + m * 0.13 + seed * 0.4), low = floor + FOOT + MOTE_REACH, high = top - MOTE_REACH;
        out[0] = Math.sin(seconds * 0.9 + m * 2.1 + seed) * SWAY;
        out[1] = Math.max(low, Math.min(high, floor + 0.4 + u * (top - floor - 0.8)));
        out[2] = Math.cos(seconds * 0.7 + m * 1.7 + seed) * SWAY;
        out[3] = Math.sin(u * Math.PI);
    }

    private static double smooth(double from, double to, double v) {
        double t = Math.max(0, Math.min(1, (v - from) / (to - from)));
        return t * t * (3 - 2 * t);
    }

    private static double frac(double v) {
        return v - Math.floor(v);
    }
}
