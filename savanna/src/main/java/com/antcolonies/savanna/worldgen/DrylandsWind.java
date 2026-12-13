package com.antcolonies.savanna.worldgen;

import net.minecraft.core.Direction;
import net.minecraft.util.Mth;

/**
 * The one wind of the drylands ({@code docs/plans/drylands-wind.md}; Neon's wind pages, approved by the user 2026-12-13). It is
 * worked out from the game's clock alone, so the server and every player's screen have the same wind with nothing sent.
 * Whatever the wind moves or lays asks here: the still dust piles ({@link DustDrifts}) today; the blowing dust, the
 * tumbleweeds and the dust devils next; plants and leaves if they are ever to sway in it.
 *
 * <p>It blows from the east, as the steady winds over the real Kalahari do, and wanders no more than {@link #WANDER} either
 * way over some minutes: the piles lie on one side of a rock for good, so it must keep its side. Its gusts are the pages'
 * own: lulls of 8 to 14 seconds and gusts of 6 to 12.
 */
public final class DrylandsWind {
    /** The way it blows, taking all its wandering together: the side of a rock its dust lies on. */
    public static final Direction LEE = Direction.WEST;
    /** How far it turns from that either way, in radians (35 degrees). */
    public static final double WANDER = Math.toRadians(35);
    /** The weakest lull and the fullest gust. */
    public static final double LULL = 0.14, FULL = 1.0;
    /** How strong it blows at midnight, of what it would be by day. */
    public static final double NIGHT = 0.5;

    private DrylandsWind() {
    }

    /** How far the wind has turned from {@link #LEE}, in radians (to its right, seen from above), at a time ({@code getGameTime}, with the part of a tick). */
    public static double turned(double ticks) {
        double s = ticks / 20;
        return WANDER * (0.62 * Math.sin(s * 2 * Math.PI / 262) + 0.38 * Math.sin(s * 2 * Math.PI / 97 + 1.3));
    }

    /** How far east it blows, of 1 (under 0: west). */
    public static double x(double ticks) {
        double a = turned(ticks);
        return LEE.getStepX() * Math.cos(a) - LEE.getStepZ() * Math.sin(a);
    }

    /** How far south it blows, of 1 (under 0: north). */
    public static double z(double ticks) {
        double a = turned(ticks);
        return LEE.getStepZ() * Math.cos(a) + LEE.getStepX() * Math.sin(a);
    }

    /** How strong it blows by day, {@link #LULL} to {@link #FULL}. */
    public static double gust(double ticks) {
        double s = ticks / 20, wave = 0.5 + 0.5 * Math.sin(0.44 * s) + 0.20 * Math.sin(1.12 * s);
        return Mth.clamp(0.18 + 0.74 * wave, LULL, FULL);
    }

    /** How strong it blows, the night's calm counted ({@code dayTime}: the world's own time of day). */
    public static double gust(double ticks, long dayTime) {
        double sun = Math.sin(Math.floorMod(dayTime, 24000L) * 2 * Math.PI / 24000); // 1 at noon, 0 at sunrise and dusk
        return gust(ticks) * (NIGHT + (1 - NIGHT) * Mth.clamp(0.5 + 1.5 * sun, 0, 1));
    }
}
