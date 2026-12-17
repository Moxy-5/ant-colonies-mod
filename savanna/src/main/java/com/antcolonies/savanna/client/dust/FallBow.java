package com.antcolonies.savanna.client.dust;

import java.util.List;

import net.minecraft.util.Mth;

/**
 * The rainbow in a fall's mist ({@code docs/plans/highland.md}, step 6), by the rule of the real one: every drop sends the sun's red back at 42 degrees and a
 * little from the point straight opposite the sun, its violet at 40, so the bow is a ring round that point, as wide for everyone, and shows
 * only where mist hangs in it. So it is seen with the sun at one's back, goes along as one walks, and stands low at midday, from the brink. On clear nights round
 * the full moon there is a pale moonbow, as at the Victoria Falls. Numbers only: {@link Falls} draws it.
 */
final class FallBow {
    /** So many steps round the ring. */
    static final int STEPS = 120;
    /** The ring's inner and outer edge, in degrees (a little wider than the real two and a half, to be seen in big pixels). */
    static final double INNER = 39.4, OUTER = 42.8;
    /** The colours from the inside out, violet to red. */
    static final float[][] COLOURS = {{0.45F, 0.15F, 0.75F}, {0.2F, 0.35F, 1}, {0.1F, 0.75F, 0.75F}, {0.2F, 0.9F, 0.25F}, {1, 0.95F, 0.2F}, {1, 0.55F, 0.1F}, {0.95F, 0.12F, 0.1F}};
    /** Not more than so many clouds of mist are looked at, none nearer than this, none farther than that. */
    private static final int CLOUDS = 48;
    private static final double NEAREST = 3, FULL = 50, FAR = 80;

    /** How bright each step is, 0 to 1, and how far off its mist hangs; and as bright as it was a tick ago. */
    final double[] bright = new double[STEPS], far = new double[STEPS], was = new double[STEPS];
    /** The way to the sun or the moon, and how pale its bow is (the moon's). */
    double sunX, sunY = 1, pale;

    /** The way to a step of the ring, {@code angle} degrees from its middle (the sun goes over in the plane of x and y). */
    double[] way(int step, double angle, double[] to) {
        double a = Math.toRadians(angle), turn = step * 2 * Math.PI / STEPS, c = Math.cos(a), s = Math.sin(a), u = s * Math.sin(turn), v = s * Math.cos(turn);
        to[0] = -sunX * c - sunY * u;
        to[1] = -sunY * c + sunX * u;
        to[2] = v;
        return to;
    }

    /**
     * A tick: {@code day} the sun's turn from noon ({@code Level.getTimeOfDay}, 0 to 1), {@code clear} 0 to 1 (no rain), {@code moon} how full the moon is,
     * {@code wanted} the Particles setting. Whether there is anything to see.
     */
    boolean tick(List<FallsAir.Foot> feet, double ex, double ey, double ez, double day, double clear, double moon, double wanted) {
        double sx = -Math.sin(day * 2 * Math.PI), sy = Math.cos(day * 2 * Math.PI), light = DustBits.smooth(0.03, 0.15, sy) * clear;
        boolean night = sy < 0;
        if (night) {
            sx = -sx;
            sy = -sy;
            light = 0.35 * DustBits.smooth(0.12, 0.3, sy) * DustBits.smooth(0.6, 1, moon) * clear;
        }
        sunX = sx;
        sunY = sy;
        pale = night ? 0.75 : 0;
        int great = 0;
        for (FallsAir.Foot f : feet) {
            great += f.drop() >= FallsAir.GREAT && f.open() ? 1 : 0;
        }
        double[] sum = new double[STEPS], off = new double[STEPS], way = new double[3];
        if (light * wanted > 0 && great > 0) {
            int every = (great + CLOUDS - 1) / CLOUDS, i = 0;
            for (FallsAir.Foot f : feet) {
                if (f.drop() < FallsAir.GREAT || !f.open() || i++ % every != 0) {
                    continue;
                }
                double size = 1.5 + 0.4 * f.drop(), x = f.x() + 0.5 + f.wayX() * 1.5 - ex, y = f.low() + 0.35 * f.drop() - ey, z = f.z() + 0.5 + f.wayZ() * 1.5 - ez;
                double d = Math.sqrt(x * x + y * y + z * z), thick = every * f.drop() / 10.0 * (1 - DustBits.smooth(FULL, FAR, d));
                if (d < NEAREST || thick <= 0) {
                    continue;
                }
                for (int k = 0; k < STEPS; k++) {
                    way(k, (INNER + OUTER) / 2, way);
                    double t = x * way[0] + y * way[1] + z * way[2], aside = d * d - t * t;
                    if (t > NEAREST && aside < 6 * size * size) {
                        double g = thick * Math.exp(-aside / (size * size));
                        sum[k] += g;
                        off[k] += g * t;
                    }
                }
            }
        }
        boolean any = false;
        for (int k = 0; k < STEPS; k++) {
            was[k] = bright[k];
            double to = (1 - Math.exp(-0.35 * sum[k])) * light * Math.min(1, wanted * 1.5);
            bright[k] += Mth.clamp(to - bright[k], -0.04, 0.04);
            if (sum[k] > 1.0E-3) {
                double t = off[k] / sum[k];
                far[k] = was[k] < 0.01 ? t : far[k] + (t - far[k]) * 0.2;
            }
            any |= bright[k] > 0.004;
        }
        return any;
    }
}
