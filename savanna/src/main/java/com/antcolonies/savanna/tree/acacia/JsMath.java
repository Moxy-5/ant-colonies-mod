package com.antcolonies.savanna.tree.acacia;

/**
 * The maths of Neon's acacia page (V2, {@code references/workshop/acacias/acacia_9_stages_viewer.html}), bit for bit
 * as the browser makes it, so the game's trees are the page's cube for cube (the acacias remake, step 3).
 *
 * <p>What was measured (the first remake, 2026-11-30, {@code tools/acacia_reference/MathCheck.java}): Java's
 * {@code StrictMath} matches the page's {@code sin}, {@code cos}, {@code exp}, {@code atan2} and {@code sqrt} exactly;
 * {@code hypot} needs V8's own sum (below, 400,000 of 400,000 matched); {@code pow} can differ in its last digit, so a
 * cube on a knife edge could differ (the port test says if one does). Every expression in the port keeps the page's
 * order of operations, since a different order rounds differently.
 */
public final class JsMath {
    private JsMath() {
    }

    public static final double PI = Math.PI;

    public static double clamp(double v, double lo, double hi) {
        return v < lo ? lo : v > hi ? hi : v;
    }

    public static double lerp(double a, double b, double t) {
        return a + (b - a) * t;
    }

    /** The page's {@code sm}: the smooth step of a fraction. */
    public static double sm(double t) {
        return t * t * (3 - 2 * t);
    }

    public static double smoothStep(double a, double b, double x) {
        double t = clamp((x - a) / (b - a), 0, 1);
        return t * t * (3 - 2 * t);
    }

    /** JavaScript's {@code Math.round}: to the nearest whole number, halves up (Java's own rule is the same). */
    public static int round(double v) {
        return (int) Math.round(v);
    }

    public static int floor(double v) {
        return (int) Math.floor(v);
    }

    public static int ceil(double v) {
        return (int) Math.ceil(v);
    }

    public static double sin(double v) {
        return StrictMath.sin(v);
    }

    public static double cos(double v) {
        return StrictMath.cos(v);
    }

    public static double atan2(double y, double x) {
        return StrictMath.atan2(y, x);
    }

    public static double exp(double v) {
        return StrictMath.exp(v);
    }

    public static double pow(double x, double y) {
        return y == 2.0 ? x * x : StrictMath.pow(x, y);
    }

    /** V8's {@code Math.hypot} of two numbers: scaled by the larger, summed with Kahan's compensation. */
    public static double hypot(double a, double b) {
        double x = Math.abs(a), y = Math.abs(b);
        double max = Math.max(x, y);
        if (max == 0) {
            return 0;
        }
        double sum = 0, comp = 0;
        double n = x / max, s = n * n - comp, p = sum + s;
        comp = (p - sum) - s;
        sum = p;
        n = y / max;
        s = n * n - comp;
        p = sum + s;
        sum = p;
        return Math.sqrt(sum) * max;
    }

    /** V8's {@code Math.hypot} of three numbers. */
    public static double hypot(double a, double b, double c) {
        double x = Math.abs(a), y = Math.abs(b), z = Math.abs(c);
        double max = 0;
        if (x > max) {
            max = x;
        }
        if (y > max) {
            max = y;
        }
        if (z > max) {
            max = z;
        }
        if (max == 0) {
            return 0;
        }
        double sum = 0, comp = 0;
        double n = x / max, s = n * n - comp, p = sum + s;
        comp = (p - sum) - s;
        sum = p;
        n = y / max;
        s = n * n - comp;
        p = sum + s;
        comp = (p - sum) - s;
        sum = p;
        n = z / max;
        s = n * n - comp;
        p = sum + s;
        sum = p;
        return Math.sqrt(sum) * max;
    }

    /** The page's {@code hash3}: a number from 0 to 1 for a whole-number cell and a salt. */
    public static double hash3(int x, int y, int z, int s) {
        int h = x * 374761393 ^ y * 668265263 ^ z * 2147483647 ^ s * 1274126177;
        h = (h ^ (h >>> 13)) * 1274126177;
        return ((h ^ (h >>> 16)) & 0xFFFFFFFFL) / 4294967296.0;
    }

    /** The page's {@code vnoise3}: smooth value noise from 0 to 1. */
    public static double vnoise3(double x, double y, double z, int s) {
        int xi = floor(x), yi = floor(y), zi = floor(z);
        double fx = sm(x - xi), fy = sm(y - yi), fz = sm(z - zi);
        double v = 0;
        for (int i = 0; i < 8; i++) {
            int dx = i & 1, dy = (i >> 1) & 1, dz = (i >> 2) & 1;
            v += hash3(xi + dx, yi + dy, zi + dz, s) * (dx != 0 ? fx : 1 - fx) * (dy != 0 ? fy : 1 - fy)
                    * (dz != 0 ? fz : 1 - fz);
        }
        return v;
    }

    /** A point on the cubic Bezier curve {@code p0 .. p3} at {@code t}. */
    public static double[] bez3(double[] p0, double[] p1, double[] p2, double[] p3, double t) {
        double u = 1 - t;
        double w0 = u * u * u, w1 = 3 * u * u * t, w2 = 3 * u * t * t, w3 = t * t * t;
        return new double[] {
                w0 * p0[0] + w1 * p1[0] + w2 * p2[0] + w3 * p3[0],
                w0 * p0[1] + w1 * p1[1] + w2 * p2[1] + w3 * p3[1],
                w0 * p0[2] + w1 * p1[2] + w2 * p2[2] + w3 * p3[2] };
    }

    /** The page's {@code mulberry32}: its dice, one number from 0 to 1 a roll. */
    public static final class Mulberry32 {
        private int a;

        public Mulberry32(int seed) {
            this.a = seed;
        }

        public double next() {
            a = a + 0x6D2B79F5;
            int t = (a ^ (a >>> 15)) * (1 | a);
            t = (t + (t ^ (t >>> 7)) * (61 | t)) ^ t;
            return ((t ^ (t >>> 14)) & 0xFFFFFFFFL) / 4294967296.0;
        }
    }
}
