package com.antcolonies.savanna.climb;

/**
 * The plain sums of the climb's rule, as the offline tools do them ({@code tools/model_parts.py}, {@code badger_climb.py}): a
 * place or a way is three numbers; a turn is nine, row by row (its columns are where the x, y and z ways go). The order
 * and the rounding of the tools are kept, so both give the same answers.
 */
final class Space {
    static final double PX = 1.0 / 16.0;
    private static final double NEAR_LINE = 1e-6;

    private Space() {
    }

    static double[] v(double x, double y, double z) {
        return new double[] {x, y, z};
    }

    static double[] add(double[] a, double[] b) {
        return new double[] {a[0] + b[0], a[1] + b[1], a[2] + b[2]};
    }

    /** a + k b. */
    static double[] add(double[] a, double[] b, double k) {
        return new double[] {a[0] + k * b[0], a[1] + k * b[1], a[2] + k * b[2]};
    }

    static double[] sub(double[] a, double[] b) {
        return new double[] {a[0] - b[0], a[1] - b[1], a[2] - b[2]};
    }

    static double[] scale(double[] a, double k) {
        return new double[] {a[0] * k, a[1] * k, a[2] * k};
    }

    static double dot(double[] a, double[] b) {
        return a[0] * b[0] + a[1] * b[1] + a[2] * b[2];
    }

    static double len(double[] a) {
        return Math.sqrt(a[0] * a[0] + a[1] * a[1] + a[2] * a[2]);
    }

    static double apart(double[] a, double[] b) {
        double x = a[0] - b[0], y = a[1] - b[1], z = a[2] - b[2];
        return Math.sqrt(x * x + y * y + z * z);
    }

    static double[] unit(double[] a) {
        double n = len(a);
        return new double[] {a[0] / n, a[1] / n, a[2] / n};
    }

    static double[] cross(double[] a, double[] b) {
        return new double[] {a[1] * b[2] - a[2] * b[1], a[2] * b[0] - a[0] * b[2], a[0] * b[1] - a[1] * b[0]};
    }

    static double[] lerp(double[] a, double[] b, double t) {
        return new double[] {a[0] + (b[0] - a[0]) * t, a[1] + (b[1] - a[1]) * t, a[2] + (b[2] - a[2]) * t};
    }

    static double smoothstep(double a, double b, double x) {
        double t = Math.max(0.0, Math.min(1.0, (x - a) / (b - a)));
        return t * t * (3 - 2 * t);
    }

    // ---------------------------------------------------------------- turns

    static double[] still() {
        return new double[] {1, 0, 0, 0, 1, 0, 0, 0, 1};
    }

    /** A turn from where its three ways go. */
    static double[] axes(double[] x, double[] y, double[] z) {
        return new double[] {x[0], y[0], z[0], x[1], y[1], z[1], x[2], y[2], z[2]};
    }

    static double[] column(double[] m, int c) {
        return new double[] {m[c], m[3 + c], m[6 + c]};
    }

    static double[] mul(double[] a, double[] b) {
        double[] o = new double[9];
        mul(a, 0, b, 0, o, 0);
        return o;
    }

    /** The turn at {@code a[ai..]} after the one at {@code b[bi..]}, into {@code o[oi..]} (not one of the two). */
    static void mul(double[] a, int ai, double[] b, int bi, double[] o, int oi) {
        for (int i = 0; i < 3; i++) {
            double x = a[ai + i * 3], y = a[ai + i * 3 + 1], z = a[ai + i * 3 + 2];
            o[oi + i * 3] = x * b[bi] + y * b[bi + 3] + z * b[bi + 6];
            o[oi + i * 3 + 1] = x * b[bi + 1] + y * b[bi + 4] + z * b[bi + 7];
            o[oi + i * 3 + 2] = x * b[bi + 2] + y * b[bi + 5] + z * b[bi + 8];
        }
    }

    /** The undoing of a, after b. */
    static double[] mulBack(double[] a, double[] b) {
        double[] o = new double[9];
        for (int i = 0; i < 3; i++) {
            for (int j = 0; j < 3; j++) {
                o[i * 3 + j] = a[i] * b[j] + a[3 + i] * b[3 + j] + a[6 + i] * b[6 + j];
            }
        }
        return o;
    }

    /** a after the undoing of b. */
    static double[] mulByBack(double[] a, double[] b) {
        double[] o = new double[9];
        for (int i = 0; i < 3; i++) {
            for (int j = 0; j < 3; j++) {
                o[i * 3 + j] = a[i * 3] * b[j * 3] + a[i * 3 + 1] * b[j * 3 + 1] + a[i * 3 + 2] * b[j * 3 + 2];
            }
        }
        return o;
    }

    static double[] turn(double[] m, double[] v) {
        return new double[] {m[0] * v[0] + m[1] * v[1] + m[2] * v[2], m[3] * v[0] + m[4] * v[1] + m[5] * v[2],
                m[6] * v[0] + m[7] * v[1] + m[8] * v[2]};
    }

    /** The way v read in the turn's own axes (the undoing of the turn). */
    static double[] turnBack(double[] m, double[] v) {
        return new double[] {m[0] * v[0] + m[3] * v[1] + m[6] * v[2], m[1] * v[0] + m[4] * v[1] + m[7] * v[2],
                m[2] * v[0] + m[5] * v[1] + m[8] * v[2]};
    }

    /** A bone's turn in the model file's degrees as a turn, into {@code o[oi..]} (x and z the other way, Z then Y then X). */
    static void euler(double rx, double ry, double rz, double[] o, int oi) {
        if (Math.abs(rx) <= 1e-6 && Math.abs(ry) <= 1e-6 && Math.abs(rz) <= 1e-6) {
            o[oi] = o[oi + 4] = o[oi + 8] = 1.0;
            o[oi + 1] = o[oi + 2] = o[oi + 3] = o[oi + 5] = o[oi + 6] = o[oi + 7] = 0.0;
            return;
        }
        double a = Math.toRadians(-rx), b = Math.toRadians(ry), c = Math.toRadians(-rz);
        double ca = Math.cos(a), sa = Math.sin(a), cb = Math.cos(b), sb = Math.sin(b), cc = Math.cos(c), sc = Math.sin(c);
        o[oi] = cc * cb;
        o[oi + 1] = cc * sb * sa - sc * ca;
        o[oi + 2] = cc * sb * ca + sc * sa;
        o[oi + 3] = sc * cb;
        o[oi + 4] = sc * sb * sa + cc * ca;
        o[oi + 5] = sc * sb * ca - cc * sa;
        o[oi + 6] = -sb;
        o[oi + 7] = cb * sa;
        o[oi + 8] = cb * ca;
    }

    static double[] euler(double rx, double ry, double rz) {
        double[] o = new double[9];
        euler(rx, ry, rz, o, 0);
        return o;
    }

    /** A turn as a bone's degrees in the model file, to a thousandth, into {@code o[oi..]}. */
    static void degrees(double[] m, int mi, double[] o, int oi) {
        double ay = Math.asin(Math.max(-1.0, Math.min(1.0, -m[mi + 6])));
        double ax, az;
        if (Math.abs(m[mi + 6]) < 0.9999999) {
            ax = Math.atan2(m[mi + 7], m[mi + 8]);
            az = Math.atan2(m[mi + 3], m[mi]);
        } else {
            ax = 0.0;
            az = Math.atan2(-m[mi + 1], m[mi + 4]);
        }
        o[oi] = thousandth(-Math.toDegrees(ax));
        o[oi + 1] = thousandth(Math.toDegrees(ay));
        o[oi + 2] = thousandth(-Math.toDegrees(az));
    }

    private static double thousandth(double v) {
        return Math.rint(v * 1000.0) / 1000.0;
    }

    /** The turn of deg degrees about an axis. */
    static double[] about(double[] axis, double deg) {
        double a = Math.toRadians(deg);
        double[] k = unit(axis);
        double c = Math.cos(a), s = Math.sin(a), x = k[0], y = k[1], z = k[2];
        return new double[] {c + x * x * (1 - c), x * y * (1 - c) - z * s, x * z * (1 - c) + y * s,
                y * x * (1 - c) + z * s, c + y * y * (1 - c), y * z * (1 - c) - x * s,
                z * x * (1 - c) - y * s, z * y * (1 - c) + x * s, c + z * z * (1 - c)};
    }

    /** The least turn taking way a to way b (both of length 1). */
    static double[] least(double[] a, double[] b) {
        double[] c = cross(a, b);
        double s = len(c);
        return s < 1e-9 ? still() : about(c, Math.toDegrees(Math.atan2(s, dot(a, b))));
    }

    /** {@link #least} for a bone's aim (the rig's own: a half turn about a way square to a). */
    static void aim(double[] a, double[] b, double[] o) {
        double[] au = unit(a), bu = unit(b);
        double c = dot(au, bu);
        if (c > 0.999999) {
            euler(0, 0, 0, o, 0);
            return;
        }
        if (c < -0.999999) {
            double[] u = unit(cross(au, Math.abs(au[0]) < 0.9 ? v(1, 0, 0) : v(0, 1, 0)));
            for (int i = 0; i < 3; i++) {
                for (int j = 0; j < 3; j++) {
                    o[i * 3 + j] = 2.0 * u[i] * u[j] - (i == j ? 1.0 : 0.0);
                }
            }
            return;
        }
        double[] k = cross(au, bu);
        double s = 1.0 / (1.0 + c), x = k[0], y = k[1], z = k[2];
        o[0] = 1.0 - (z * z + y * y) * s;
        o[1] = -z + x * y * s;
        o[2] = y + x * z * s;
        o[3] = z + x * y * s;
        o[4] = 1.0 - (z * z + x * x) * s;
        o[5] = -x + y * z * s;
        o[6] = -y + x * z * s;
        o[7] = x + y * z * s;
        o[8] = 1.0 - (y * y + x * x) * s;
    }

    /** Which way a joint between two pieces bends: the pole, less its part along dh (the limb's line). */
    static double[] bendWay(double[] pole, double[] dh) {
        double k = dot(pole, dh);
        double[] square = add(pole, dh, -k);
        double size = len(square), whole = len(pole);
        if (size >= NEAR_LINE * whole) {
            return unit(square);
        }
        double ax = Math.abs(dh[0]), ay = Math.abs(dh[1]), az = Math.abs(dh[2]);
        double[] axis = ax <= ay && ax <= az ? v(1, 0, 0) : ay <= az ? v(0, 1, 0) : v(0, 0, 1);
        double[] second = unit(add(axis, dh, -dot(axis, dh)));
        double w = whole > 1e-12 ? size / (NEAR_LINE * whole) : 0.0;
        double[] mixed = add(scale(second, 1.0 - w), square, size > 1e-12 ? w / size : 0.0);
        return len(mixed) > 1e-6 ? unit(mixed) : second;
    }

    /** A turn's angle, degrees. */
    static double angle(double[] m) {
        return Math.toDegrees(Math.acos(Math.max(-1.0, Math.min(1.0, (m[0] + m[4] + m[8] - 1.0) / 2.0))));
    }

    /** A turn as its axis times its angle (radians). */
    static double[] asWay(double[] m) {
        double a = Math.toRadians(angle(m));
        double[] w = v(m[7] - m[5], m[2] - m[6], m[3] - m[1]);
        double s = len(w);
        return s < 1e-12 ? v(0, 0, 0) : scale(w, a / s);
    }

    /** The turn about a way by its length (radians). */
    static double[] ofWay(double x, double y, double z) {
        double[] w = v(x, y, z);
        double a = len(w);
        return a < 1e-12 ? still() : about(w, Math.toDegrees(a));
    }

    /** A turn cut back to at most so many degrees about its own axis. */
    static double[] atMost(double[] m, double most) {
        return angle(m) <= most ? m : about(v(m[7] - m[5], m[2] - m[6], m[3] - m[1]), most);
    }

    private static double[] quat(double[] m) {
        double tr = m[0] + m[4] + m[8];
        if (tr > 0) {
            double s = Math.sqrt(tr + 1.0) * 2;
            return new double[] {0.25 * s, (m[7] - m[5]) / s, (m[2] - m[6]) / s, (m[3] - m[1]) / s};
        }
        if (m[0] > m[4] && m[0] > m[8]) {
            double s = Math.sqrt(1.0 + m[0] - m[4] - m[8]) * 2;
            return new double[] {(m[7] - m[5]) / s, 0.25 * s, (m[1] + m[3]) / s, (m[2] + m[6]) / s};
        }
        if (m[4] > m[8]) {
            double s = Math.sqrt(1.0 + m[4] - m[0] - m[8]) * 2;
            return new double[] {(m[2] - m[6]) / s, (m[1] + m[3]) / s, 0.25 * s, (m[5] + m[7]) / s};
        }
        double s = Math.sqrt(1.0 + m[8] - m[0] - m[4]) * 2;
        return new double[] {(m[3] - m[1]) / s, (m[2] + m[6]) / s, (m[5] + m[7]) / s, 0.25 * s};
    }

    /** The turn part way (t, 0 to 1) from a to b, the short way round. */
    static double[] between(double[] a, double[] b, double t) {
        double[] p = quat(a), q = quat(b);
        double d = p[0] * q[0] + p[1] * q[1] + p[2] * q[2] + p[3] * q[3], sign = 1.0;
        if (d < 0) {
            sign = -1.0;
            d = -d;
        }
        double ka, kb;
        if (d > 0.9995) {
            ka = 1.0 - t;
            kb = t;
        } else {
            double th = Math.acos(d);
            ka = Math.sin((1 - t) * th) / Math.sin(th);
            kb = Math.sin(t * th) / Math.sin(th);
        }
        double w = p[0] * ka + sign * q[0] * kb, x = p[1] * ka + sign * q[1] * kb, y = p[2] * ka + sign * q[2] * kb,
                z = p[3] * ka + sign * q[3] * kb;
        double l = Math.sqrt(w * w + x * x + y * y + z * z);
        w /= l;
        x /= l;
        y /= l;
        z /= l;
        return new double[] {1 - 2 * (y * y + z * z), 2 * (x * y - w * z), 2 * (x * z + w * y),
                2 * (x * y + w * z), 1 - 2 * (x * x + z * z), 2 * (y * z - w * x),
                2 * (x * z - w * y), 2 * (y * z + w * x), 1 - 2 * (x * x + y * y)};
    }
}
