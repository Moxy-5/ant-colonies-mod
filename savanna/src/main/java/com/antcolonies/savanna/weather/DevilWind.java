package com.antcolonies.savanna.weather;

import net.minecraft.util.Mth;

/**
 * The life and the wind of a dust devil as plain numbers ({@code docs/plans/drylands-wind.md}, part 4), by those of Neon's approved page
 * ({@code references/deadwood_flats/neon_wind_effects.html}), seconds and blocks as there. The server pushes things by them ({@link DustDevilEntity}), each
 * player's computer draws and tugs by the same ones ({@code client/dust}), so nothing but a devil's place, age and size is sent.
 */
public final class DevilWind {
    /** Seconds it takes to build up from the ground, and to die away from the bottom up. */
    public static final double BUILDS = 4.0, DIES = 2.2;
    /** How far from its middle its wind is felt (blocks). */
    public static final double REACH = 4.4;
    /** How tall the page's own is, and how much dust it holds (what its thickness goes by, too). */
    public static final double TALL = 8.4, MASS = 1.25;
    /** The smallest and the biggest, of the page's. */
    public static final double SMALLEST = 0.8, BIGGEST = 1.25;
    /** A player is carried round no faster than this, drawn in and let out no faster than that (blocks a second; a walk is 4.3), and lifted by so much of his weight. */
    static final double ROUND = 1.7, IN = 0.5, LIFT = 0.55;

    private DevilWind() {
    }

    /** How far it has built up, 0 to 1. */
    public static double build(double age) {
        return smooth(0, BUILDS, age);
    }

    /** How much of it is still there, 1 until its last seconds, then down to 0. */
    public static double fade(double age, double life) {
        return 1 - smooth(life - DIES, life, age);
    }

    public static double mass(double size) {
        return MASS * size * size;
    }

    public static double height(double size) {
        return TALL * size;
    }

    /** How strong its wind is: soft while it forms, about 1.5 for a full one of the page's size. */
    public static double strength(double age, double life, double size) {
        return fade(age, life) * (0.12 + 1.13 * Math.pow(build(age), 2.2)) * Math.min(1.5, mass(size));
    }

    /** How fast it goes over the land (blocks a second). */
    public static double speed(double age) {
        return Mth.lerp(build(age), 1.15, 2.15);
    }

    /** How fast it spins (radians a second). */
    public static double spin(double age) {
        return Mth.lerp(build(age), 3.8, 8.6);
    }

    /**
     * Its pull on a player, to be added to how he moves (blocks a tick): {@code dx}, {@code dz} from its middle to him, {@code dy} from its foot to his. He is carried
     * round and a little inward, so slowly that he can always walk out; a jump near the middle floats, and never hangs in the air.
     */
    public static double[] tug(double dx, double dy, double dz, double strength, double size, boolean onGround) {
        double dist = Math.hypot(dx, dz);
        if (dist >= REACH || dy < -1 || dy > height(size) || strength <= 0) {
            return new double[3];
        }
        double full = Math.min(1, strength / 1.5), close = 1 - dist / REACH, ux = dist > 0.05 ? dx / dist : 0, uz = dist > 0.05 ? dz / dist : 0;
        double round = ROUND * full * Math.min(1, close * 1.5), in = IN * full * close * Math.min(1, dist);
        double give = (onGround ? 1 - 0.546 : 1 - 0.91) / 20; // (what the ground or the air takes off his pace each tick)
        double up = onGround || dist > 1.6 * size ? 0 : 0.08 * LIFT * full;
        return new double[] {(-uz * round - ux * in) * give, up, (ux * round - uz * in) * give};
    }

    /** How far off a plant still bends in it (blocks): the page's, wider the more it has built up. */
    public static double bendsWithin(double age) {
        return Mth.lerp(build(age), 3.4, 9.0);
    }

    /**
     * How it bends a plant, by the page: the way and how hard, toward x and toward z, 1 a full gust (a full one's middle goes to about 1.5). It carries the plant round it and
     * a little outward, whipping quickly. {@code dx}, {@code dz} from its middle to the plant, which stands at {@code x}, {@code z}.
     */
    public static double[] bend(double dx, double dz, double x, double z, double age, double life, double size) {
        double strength = strength(age, life, size), within = bendsWithin(age), dist = Math.hypot(dx, dz);
        if (strength <= 0.05 || dist >= within) {
            return new double[2];
        }
        double ux = dist > 0.05 ? dx / dist : 1, uz = dist > 0.05 ? dz / dist : 0;
        double hard = Math.pow(1 - dist / within, 1.25) * strength * (0.78 + 0.22 * Math.sin(age * 18 + x * 2.1 + z * 1.7));
        return new double[] {(-uz * 0.85 + ux * 0.52) * hard, (ux * 0.85 + uz * 0.52) * hard};
    }

    static double smooth(double from, double to, double v) {
        double t = Mth.clamp((v - from) / (to - from), 0, 1);
        return t * t * (3 - 2 * t);
    }
}
