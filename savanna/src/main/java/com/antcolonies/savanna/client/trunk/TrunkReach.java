package com.antcolonies.savanna.client.trunk;

/**
 * An elephant's trunk that reaches a real place: one smooth curve from the face to the tip, its seven bones laid along it, so
 * the tip is on its mark. The same sums as {@code tools/trunk_kit.py}, which says why each is so; {@code TrunkReachTest} holds
 * the two together. Only arithmetic: the head's own frame, in the model file's pixels and its degrees.
 */
public final class TrunkReach {
    public static final int BONES = 7;
    /** Numbers a pose has: each bone's turn (3, degrees) and shift (3, pixels), face to tip. */
    public static final int POSE = BONES * 6;
    private static final double MOST = 1.30;
    private static final double[] SHARE = {0.6, 0.8, 1.0, 1.1, 1.15, 1.1};
    private static final int STEPS = 40;

    /** Its face end, each bone's way at rest, and how long each is (the last to between the fingers). */
    final double[] base;
    private final double[][] bind = new double[BONES][];
    private final double[] len = new double[BONES];
    public final double length;

    /** From the seven bones' pivots (model file pixels). */
    public TrunkReach(double[][] pivots) {
        base = pivots[0].clone();
        double k = norm(sub(pivots[6], pivots[0])) / 40.9, sum = 0;
        double[] end = {0.0, pivots[6][1] - 2.4 * k, pivots[6][2] + 5.6 * k};
        for (int i = 0; i < BONES; i++) {
            bind[i] = sub(i == 6 ? end : pivots[i + 1], pivots[i]);
            len[i] = norm(bind[i]);
            sum += len[i];
        }
        length = sum;
    }

    /** The pose whose tip is at {@code target}, pointing along {@code tipWay}, the trunk leaving the face along {@code leave}. */
    public double[] reach(double[] target, double[] tipWay, double[] leave, double stretch, double belly) {
        return lay(curve(target, unit(tipWay), unit(leave), stretch, belly));
    }

    private double[][] curve(double[] target, double[] d1, double[] d0, double stretch, double belly) {
        double want = length * Math.min(MOST, Math.max(0.85, stretch));
        double[] way = sub(target, base);
        double gap = norm(way);
        double ahead = Math.max(0.0, Math.min(1.0, (dot(unit(way), d1) - 0.25) / 0.5));
        want += (Math.min(want, Math.max(0.80 * length, 1.07 * gap)) - want) * ahead;
        double soft = 0.04 * length, least = Math.min(gap * 1.01, length * MOST), x = (want - least) / soft;
        want = Math.min(least + soft * (x > 30 ? x : Math.log1p(Math.exp(x))), length * MOST * 1.01);
        if (gap > length * MOST * 0.985) {
            target = along(base, way, length * MOST * 0.985 / gap);
        }
        double lo = 0.26 * norm(sub(target, base)), hi = length * 3.0;
        double[][] pts = new double[STEPS + 1][3];
        for (int i = 0; i < 20; i++) {
            double h = 0.5 * (lo + hi);
            bezier(pts, base, along(base, d0, h * 2 * (1 - belly)), along(target, d1, -h * 2 * belly), target);
            double total = 0;
            for (int k = 1; k <= STEPS; k++) {
                total += norm(sub(pts[k], pts[k - 1]));
            }
            if (total < want) {
                lo = h;
            } else {
                hi = h;
            }
        }
        return pts;
    }

    private static void bezier(double[][] pts, double[] p0, double[] p1, double[] p2, double[] p3) {
        for (int k = 0; k <= STEPS; k++) {
            double t = k / (double) STEPS, u = 1 - t, a = u * u * u, b = 3 * t * u * u, c = 3 * t * t * u, d = t * t * t;
            for (int i = 0; i < 3; i++) {
                pts[k][i] = a * p0[i] + b * p1[i] + c * p2[i] + d * p3[i];
            }
        }
    }

    private double[] lay(double[][] pts) {
        double[] s = new double[pts.length], end = pts[pts.length - 1];
        for (int k = 1; k < pts.length; k++) {
            s[k] = s[k - 1] + norm(sub(pts[k], pts[k - 1]));
        }
        int j = pts.length - 1;
        while (j > 1 && norm(sub(pts[j - 1], end)) < len[6]) {
            j--;
        }
        double near = norm(sub(pts[j], end)), far = norm(sub(pts[j - 1], end));
        double f = Math.max(0.0, Math.min(1.0, (len[6] - near) / Math.max(1.0E-9, far - near)));
        double last = s[j] + (s[j - 1] - s[j]) * f, rest = length - len[6], grow = last / rest - 1.0, mean = 0;
        for (int i = 0; i < 6; i++) {
            mean += SHARE[i] * len[i] / rest;
        }
        double[][] joints = new double[BONES + 1][];
        joints[0] = pts[0];
        joints[BONES] = end;
        double at = 0;
        j = 0;
        for (int i = 0; i < 6; i++) {
            at += len[i] * (1.0 + grow * SHARE[i] / mean);
            while (j < s.length - 2 && s[j + 1] < at) {
                j++;
            }
            joints[i + 1] = along(pts[j], sub(pts[j + 1], pts[j]), (at - s[j]) / Math.max(1.0E-9, s[j + 1] - s[j]));
        }
        double[] pose = new double[POSE], slide = new double[3];
        double[][] turned = one();
        for (int i = 0; i < BONES; i++) {
            double[] d = sub(joints[i + 1], joints[i]);
            double[][] now = mul(aim(mul(turned, bind[i]), d), turned);
            degrees(mul(transpose(turned), now), pose, 6 * i);
            System.arraycopy(slide, 0, pose, 6 * i + 3, 3);
            double grown = norm(d) / len[i] - 1.0;
            for (int c = 0; c < 3; c++) {
                slide[c] = bind[i][c] * grown;
            }
            turned = now;
        }
        return pose;
    }

    /** Where the tip is in a pose, and the way it blows (a unit way). */
    public double[][] tip(double[] pose) {
        double[] p = base;
        double[][] r = one();
        for (int i = 0; i < BONES; i++) {
            if (i > 0) {
                p = along(p, mul(r, along(bind[i - 1], new double[] {pose[6 * i + 3], pose[6 * i + 4], pose[6 * i + 5]}, 1)), 1);
            }
            r = mul(r, turn(pose[6 * i], pose[6 * i + 1], pose[6 * i + 2]));
        }
        double[] tip = mul(r, bind[6]);
        return new double[][] {along(p, tip, 1), unit(tip)};
    }

    // --- small sums (tools/model_parts.py's) ---------------------------------------------------------------------------

    static double[] sub(double[] a, double[] b) {
        return new double[] {a[0] - b[0], a[1] - b[1], a[2] - b[2]};
    }

    /** {@code a} and so many times {@code way}. */
    static double[] along(double[] a, double[] way, double by) {
        return new double[] {a[0] + way[0] * by, a[1] + way[1] * by, a[2] + way[2] * by};
    }

    static double dot(double[] a, double[] b) {
        return a[0] * b[0] + a[1] * b[1] + a[2] * b[2];
    }

    static double norm(double[] a) {
        return Math.sqrt(dot(a, a));
    }

    static double[] unit(double[] a) {
        double n = norm(a);
        return new double[] {a[0] / n, a[1] / n, a[2] / n};
    }

    static double[][] one() {
        return new double[][] {{1, 0, 0}, {0, 1, 0}, {0, 0, 1}};
    }

    static double[][] mul(double[][] a, double[][] b) {
        double[][] out = new double[3][3];
        for (int i = 0; i < 3; i++) {
            for (int j = 0; j < 3; j++) {
                out[i][j] = a[i][0] * b[0][j] + a[i][1] * b[1][j] + a[i][2] * b[2][j];
            }
        }
        return out;
    }

    static double[] mul(double[][] m, double[] v) {
        return new double[] {dot(m[0], v), dot(m[1], v), dot(m[2], v)};
    }

    static double[][] transpose(double[][] m) {
        return new double[][] {{m[0][0], m[1][0], m[2][0]}, {m[0][1], m[1][1], m[2][1]}, {m[0][2], m[1][2], m[2][2]}};
    }

    /** The smallest turn taking one way onto another. */
    private static double[][] aim(double[] from, double[] to) {
        double[] a = unit(from), b = unit(to), v = {a[1] * b[2] - a[2] * b[1], a[2] * b[0] - a[0] * b[2], a[0] * b[1] - a[1] * b[0]};
        double c = Math.max(-0.999999, dot(a, b));
        double[][] k = {{0, -v[2], v[1]}, {v[2], 0, -v[0]}, {-v[1], v[0], 0}}, k2 = mul(k, k), out = one();
        for (int i = 0; i < 3; i++) {
            for (int j = 0; j < 3; j++) {
                out[i][j] += k[i][j] + k2[i][j] / (1 + c);
            }
        }
        return out;
    }

    /** A turn matrix as a bone's degrees in the model file. */
    private static void degrees(double[][] m, double[] out, int at) {
        out[at] = -Math.toDegrees(Math.atan2(m[2][1], m[2][2]));
        out[at + 1] = Math.toDegrees(Math.asin(Math.max(-1.0, Math.min(1.0, -m[2][0]))));
        out[at + 2] = -Math.toDegrees(Math.atan2(m[1][0], m[0][0]));
    }

    /** A bone's degrees in the model file as a turn matrix. */
    static double[][] turn(double x, double y, double z) {
        double a = Math.toRadians(-x), b = Math.toRadians(y), c = Math.toRadians(-z);
        double ca = Math.cos(a), sa = Math.sin(a), cb = Math.cos(b), sb = Math.sin(b), cc = Math.cos(c), sc = Math.sin(c);
        return new double[][] {{cc * cb, cc * sb * sa - sc * ca, cc * sb * ca + sc * sa},
                {sc * cb, sc * sb * sa + cc * ca, sc * sb * ca - cc * sa}, {-sb, cb * sa, cb * ca}};
    }
}
