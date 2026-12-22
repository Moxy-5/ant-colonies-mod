package com.antcolonies.savanna.climb;

import java.util.ArrayList;
import java.util.List;

/**
 * A smooth line laid on the wood along a way: at each length along it a place on the wood's surface, the way out of the
 * wood there (his back) and the way along (his head). The offline {@code Rail} of {@code tools/badger_climb.py}: the way's steps
 * smoothed, sampled every half pixel, then moved sideways or out just as far as keeps his body, as a tube along it, out of the
 * wood.
 */
final class Rail {
    private static final double STEP = Space.PX / 2;
    /** What the tube asks: whether a place is solid (a tree, or the plain shapes the clips were made on). */
    interface Solid {
        boolean at(double x, double y, double z);
    }

    /** A place on the line: the surface, his back, his head's way. */
    record Spot(double[] at, double[] back, double[] head) {
        /** Its ways across, out and along. */
        double[] turn() {
            return Space.axes(Space.cross(head, back), back, head);
        }
    }

    final double[][] pts, backs;
    final double[] along;
    final double length;

    /** pts and backs: the way's places on the surface and his back there; lead-in points already put before them. */
    Rail(Moves moves, Solid solid, List<double[]> way, List<double[]> ways) {
        double[][] dense = resample(gauss(way.toArray(double[][]::new), 2.5, false));
        double[][] near = new double[dense.length][];
        for (int i = 0; i < dense.length; i++) {
            int best = 0;
            double least = Double.MAX_VALUE;
            for (int k = 0; k < way.size(); k++) {
                double d = square(way.get(k), dense[i]);
                if (d < least) {
                    least = d;
                    best = k;
                }
            }
            near[i] = ways.get(best);
        }
        backs = gauss(near, 14, true);
        pts = dense;
        along = new double[pts.length];
        measure();
        clear(moves, solid);
        measure();
        length = along[along.length - 1];
    }

    private static double square(double[] a, double[] b) {
        double x = a[0] - b[0], y = a[1] - b[1], z = a[2] - b[2];
        return x * x + y * y + z * z;
    }

    private void measure() {
        for (int i = 1; i < pts.length; i++) {
            along[i] = along[i - 1] + Space.apart(pts[i], pts[i - 1]);
        }
    }

    private static double[][] gauss(double[][] pts, double sigma, boolean unit) {
        int k = (int) (3 * sigma) + 1, n = pts.length;
        double[][] out = new double[n][];
        for (int i = 0; i < n; i++) {
            double x = 0, y = 0, z = 0, all = 0;
            for (int j = Math.max(0, i - k); j <= Math.min(n - 1, i + k); j++) {
                double q = (j - i) / sigma, w = Math.exp(-0.5 * q * q);
                x += pts[j][0] * w;
                y += pts[j][1] * w;
                z += pts[j][2] * w;
                all += w;
            }
            out[i] = Space.scale(Space.v(x, y, z), 1.0 / all);
            if (unit) {
                out[i] = Space.unit(out[i]);
            }
        }
        if (!unit) {   // the ends held where the way starts and stops
            out[0] = pts[0].clone();
            out[n - 1] = pts[n - 1].clone();
        }
        return out;
    }

    private static double[][] resample(double[][] pts) {
        List<double[]> out = new ArrayList<>();
        out.add(pts[0]);
        double carry = 0.0;
        for (int i = 1; i < pts.length; i++) {
            double seg = Space.apart(pts[i], pts[i - 1]), d = STEP - carry;
            while (d <= seg) {
                out.add(Space.lerp(pts[i - 1], pts[i], d / seg));
                d += STEP;
            }
            carry = seg - (d - STEP);
        }
        if (Space.apart(out.get(out.size() - 1), pts[pts.length - 1]) > 1e-6) {
            out.add(pts[pts.length - 1]);
        }
        return out.toArray(double[][]::new);
    }

    /** The moves tried to clear a place, px sideways and out: the least first (out counts double). */
    private static final double[][] TRIES = tries();

    private static double[][] tries() {
        List<double[]> t = new ArrayList<>();
        for (int a = -8; a <= 8; a++) {
            for (int b = 0; b <= 6; b++) {
                t.add(new double[] {a * 0.5, b * 0.5});
            }
        }
        t.sort(java.util.Comparator.comparingDouble(m -> Math.abs(m[0]) + 2 * m[1]));
        return t.toArray(double[][]::new);
    }

    private void clear(Moves moves, Solid solid) {
        double all = along[along.length - 1];
        double[][] shift = new double[pts.length][];
        for (int i = 0; i < pts.length; i++) {
            Spot s = at(along[i], all);
            double[] side = Space.cross(s.head, s.back);
            double h = moves.clingHeight + (moves.standHeight - moves.clingHeight) * stand(s);
            double lo = moves.belly + h, hi = moves.back + h;
            double[] got = {0, 0};
            for (double[] t : TRIES) {
                if (!pokes(solid, pts[i], side, s.back, moves.halfWide, lo, hi, t)) {
                    got = t;
                    break;
                }
            }
            shift[i] = Space.add(Space.scale(side, got[0] * Space.PX), s.back, got[1] * Space.PX);
        }
        shift = gauss(shift, 8, false);
        for (int i = 1; i < pts.length - 1; i++) {
            pts[i] = Space.add(pts[i], shift[i]);
        }
    }

    private static boolean pokes(Solid solid, double[] p, double[] side, double[] back, double half, double lo, double hi, double[] t) {
        for (int x = -3; x <= 3; x++) {
            for (int y = 0; y < 6; y++) {
                double a = (x * half / 3 + t[0]) * Space.PX, b = (lo + (hi - lo) * y / 5 + t[1]) * Space.PX;
                if (solid.at(p[0] + side[0] * a + back[0] * b, p[1] + side[1] * a + back[1] * b, p[2] + side[2] * a + back[2] * b)) {
                    return true;
                }
            }
        }
        return false;
    }

    /** How much he stands rather than clings: 0 on the bark (his back level), 1 on top of the wood. */
    private static double stand(Spot s) {
        return Space.smoothstep(0.35, 0.75, s.back[1]);
    }

    Spot at(double s) {
        return at(s, length);
    }

    private Spot at(double s, double all) {
        s = Math.max(0.0, Math.min(all, s));
        int n = pts.length, i = Math.min((int) (s / STEP), n - 2);
        while (i > 0 && along[i] > s) {
            i--;
        }
        while (i < n - 2 && along[i + 1] < s) {
            i++;
        }
        double f = (s - along[i]) / Math.max(along[i + 1] - along[i], 1e-9);
        double[] p = Space.lerp(pts[i], pts[i + 1], f), back = Space.unit(Space.lerp(backs[i], backs[i + 1], f));
        double[] head = Space.unit(Space.sub(pts[Math.min(n - 1, i + 5)], pts[Math.max(0, i - 4)]));
        return new Spot(p, Space.unit(Space.add(back, head, -Space.dot(back, head))), head);
    }

    /** The length along the line of its place nearest p. */
    double locate(double[] p) {
        int n = pts.length, i = 0;
        for (int j = 0; j < n; j += 8) {
            if (square(pts[j], p) < square(pts[i], p)) {
                i = j;
            }
        }
        for (int j = Math.max(0, i - 8), end = Math.min(n, i + 9), mid = i; j < end; j++) {
            if (j == Math.max(0, mid - 8) || square(pts[j], p) < square(pts[i], p)) {
                i = j;
            }
        }
        double best = square(pts[i], p), at = along[i];
        for (int j = Math.max(0, i - 1); j <= Math.min(i, n - 2); j++) {
            double[] ab = Space.sub(pts[j + 1], pts[j]);
            double l2 = Space.dot(ab, ab);
            if (l2 < 1e-12) {
                continue;
            }
            double u = Math.max(0.0, Math.min(1.0, Space.dot(Space.sub(p, pts[j]), ab) / l2));
            double d = square(Space.add(pts[j], ab, u), p);
            if (d < best) {
                best = d;
                at = along[j] + u * (along[j + 1] - along[j]);
            }
        }
        return at;
    }
}
