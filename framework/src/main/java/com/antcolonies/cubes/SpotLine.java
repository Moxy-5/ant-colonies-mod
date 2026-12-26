package com.antcolonies.cubes;

import java.util.List;

import org.jetbrains.annotations.Nullable;
import org.joml.Quaterniond;
import org.joml.Vector3d;

/**
 * The smooth line an insect follows through a tunnel ({@code docs/plans/half-tunnels-walking.md}, section 3): through the
 * middles of its spots, with round corners, and for every place on it which way its back points. Its whole body lies on
 * this one line, so the place the server moves and the body the player sees cannot part. In blocks, world axes.
 *
 * <p>The corners: each point is first averaged with its two neighbours (1, 2, 1), which makes the steps of a gentle slope a
 * straight line, then a curve is laid through the middles between them. A right angle is cut by 1.25 pixels.
 *
 * <p>The back: up wherever the line is not steep. Up and down a shaft it turns with the body, over the edge as it came, and
 * where the two ends of the shaft do not agree the turn from one to the other is spread over the shaft's length.
 */
public final class SpotLine {
    /** Pieces the curve between two points is cut into. */
    private static final int CUTS = 4;
    /** The line counts as steep where it rises more than this for one along it: there "up" does not say where the back is. */
    private static final double STEEP = 0.8;
    /** A back that must turn more than this at the start (its cosine) turns bit by bit over {@link #START_TURN}. */
    private static final double START_AGREES = 0.9;
    private static final double START_TURN = 0.75;
    private static final double ROLL = 0.2;

    /** A point to go through, and which way the back points there (null: up, or as it comes in a shaft). */
    public record Point(Vector3d at, @Nullable Vector3d up) {
    }

    private final Vector3d[] at;
    private final Vector3d[] up;
    private final double[] walked;
    /** The length walked where the curve is nearest each of the points it was made from. */
    private final double[] marks;
    private final Vector3d before;
    private final Vector3d after;

    /**
     * @param points  the points, about a cube apart, two at least
     * @param forward which way the body looks at the start: the line is taken to have come from behind it
     * @param startUp which way its back points at the start
     */
    public SpotLine(List<Point> points, Vector3d forward, Vector3d startUp) {
        int n = points.size();
        if (n < 2) {
            throw new IllegalArgumentException("a line needs two points");
        }
        Vector3d[] p = new Vector3d[n];
        for (int i = 0; i < n; i++) {
            Vector3d here = points.get(i).at();
            p[i] = i == 0 || i == n - 1 ? new Vector3d(here)
                    : new Vector3d(here).mul(2).add(points.get(i - 1).at()).add(points.get(i + 1).at()).div(4);
        }
        int samples = (n - 1) * CUTS + 1;
        at = new Vector3d[samples];
        Vector3d[] hint = new Vector3d[samples];
        // The curve starts at the first point, goes through the middle of every inner stretch and ends at the last point;
        // sample k lies (k / CUTS) points along, so point i is sample i * CUTS.
        for (int k = 0; k < samples; k++) {
            double u = (double) k / CUTS;
            int i = Math.min(n - 1, (int) Math.floor(u + 0.5));
            at[k] = i == 0 ? mix(p[0], p[1], u) : i == n - 1 ? mix(p[n - 2], p[n - 1], u - (n - 2)) : corner(p[i - 1], p[i], p[i + 1], u - i + 0.5);
            hint[k] = points.get(i).up();
        }
        walked = new double[samples];
        for (int k = 1; k < samples; k++) {
            walked[k] = walked[k - 1] + at[k].distance(at[k - 1]);
        }
        marks = new double[n];
        for (int i = 0; i < n; i++) {
            marks[i] = walked[i * CUTS];
        }
        before = new Vector3d(forward).normalize();
        after = tangent(samples - 1);
        up = backs(hint, startUp);
    }

    private static Vector3d mix(Vector3d a, Vector3d b, double u) {
        return new Vector3d(a).lerp(b, u);
    }

    /** The round corner at b: from the middle of a and b (u = 0) to the middle of b and c (u = 1). */
    private static Vector3d corner(Vector3d a, Vector3d b, Vector3d c, double u) {
        double x = 0.5 * (1 - u) * (1 - u), z = 0.5 * u * u, y = 1 - x - z;
        return new Vector3d(a).mul(x).add(b.x * y + c.x * z, b.y * y + c.y * z, b.z * y + c.z * z);
    }

    private Vector3d tangent(int k) {
        Vector3d t = new Vector3d(at[Math.min(at.length - 1, k + 1)]).sub(at[Math.max(0, k - 1)]);
        return t.lengthSquared() < 1.0E-12 ? new Vector3d(before) : t.normalize();
    }

    private Vector3d[] backs(Vector3d[] hint, Vector3d startUp) {
        int n = at.length;
        Vector3d[] t = new Vector3d[n], u = new Vector3d[n];
        for (int k = 0; k < n; k++) {
            t[k] = tangent(k);
            Vector3d want = hint[k] != null ? hint[k] : Math.abs(t[k].y) < STEEP ? new Vector3d(0, 1, 0) : null;
            u[k] = want == null ? null : across(want, t[k]);
        }
        // The back at the start: turned as the body is, from where it looks to where the line goes (nose first into a hole
        // under its feet). Straight back the way it came there is no such turn: the back stays.
        Vector3d first = across(before.dot(t[0]) < -0.99 ? startUp : new Quaterniond().rotationTo(before, t[0]).transform(new Vector3d(startUp)), t[0]);
        if (first == null) {
            first = across(Math.abs(t[0].y) < STEEP ? new Vector3d(0, 1, 0) : new Vector3d(1, 0, 0), t[0]);
        }
        if (u[0] != null && u[0].dot(first) < START_AGREES) {
            // (On a short line, out of a hole in a floor, it is all there is; but the end stays as it was asked for.)
            int last = walked[n - 1] > ROLL ? n - 1 : n;
            for (int k = 1; k < last && walked[k] < START_TURN; k++) {
                u[k] = null;
            }
        }
        u[0] = first;
        for (int k = 1; k < n; k++) {
            if (u[k] != null) {
                continue;
            }
            int from = k - 1, to = k;
            while (to < n && u[to] == null) {
                u[to] = carry(u[to - 1], t[to]);
                to++;
            }
            if (to < n) {
                Vector3d came = carry(u[to - 1], t[to]);
                double turn = turn(came, u[to], t[to]);
                double length = Math.max(1.0E-9, walked[to] - walked[from]);
                for (int j = from + 1; j < to; j++) {
                    u[j].rotateAxis(turn * (walked[j] - walked[from]) / length, t[j].x, t[j].y, t[j].z);
                }
            }
            k = to;
        }
        return smooth(u, t);
    }

    /** Rolls over (from a wall into a hole beside it) spread over {@link #ROLL} to each side, less near the two ends, which stay. */
    private Vector3d[] smooth(Vector3d[] u, Vector3d[] t) {
        int n = u.length;
        Vector3d[] still = new Vector3d[n];                         // the back without any roll of its own
        double[] roll = new double[n];
        still[0] = u[0];
        for (int k = 1; k < n; k++) {
            still[k] = carry(still[k - 1], t[k]);
            double angle = turn(still[k], u[k], t[k]);
            roll[k] = angle + 2 * Math.PI * Math.round((roll[k - 1] - angle) / (2 * Math.PI));
        }
        Vector3d[] out = new Vector3d[n];
        for (int k = 0; k < n; k++) {
            double reach = Math.min(ROLL, Math.min(walked[k], walked[n - 1] - walked[k])), sum = 0;
            int count = 0;
            for (int j = k; j >= 0 && walked[k] - walked[j] <= reach; j--) {
                sum += roll[j];
                count++;
            }
            for (int j = k + 1; j < n && walked[j] - walked[k] <= reach; j++) {
                sum += roll[j];
                count++;
            }
            out[k] = new Vector3d(still[k]).rotateAxis(sum / count, t[k].x, t[k].y, t[k].z).normalize();
        }
        return out;
    }

    /** The angle from {@code a} to {@code b} round {@code axis}, both at right angles to it. */
    private static double turn(Vector3d a, Vector3d b, Vector3d axis) {
        return Math.atan2(new Vector3d(a).cross(b).dot(axis), a.dot(b));
    }

    /** The back carried on to where the line runs along {@code t}. */
    private static Vector3d carry(Vector3d u, Vector3d t) {
        Vector3d on = across(u, t);
        return on != null ? on : new Vector3d(u);
    }

    /** The part of {@code v} at right angles to {@code t}, one long; null if there is next to none. */
    @Nullable
    private static Vector3d across(Vector3d v, Vector3d t) {
        Vector3d a = new Vector3d(t).mul(-v.dot(t)).add(v);
        return a.lengthSquared() < 1.0E-4 * v.lengthSquared() ? null : a.normalize();
    }

    // --- asking it -------------------------------------------------------------------------------------------------------

    /** How long the line is (blocks). */
    public double length() {
        return walked[walked.length - 1];
    }

    /** How far along the line its point number {@code i} is. */
    public double mark(int i) {
        return marks[i];
    }

    /** The place {@code s} blocks along; before the start straight back, past the end straight on. */
    public Vector3d at(double s) {
        if (s <= 0) {
            return new Vector3d(before).mul(s).add(at[0]);
        }
        if (s >= length()) {
            return new Vector3d(after).mul(s - length()).add(at[at.length - 1]);
        }
        int k = piece(s);
        return mix(at[k], at[k + 1], (s - walked[k]) / (walked[k + 1] - walked[k]));
    }

    /** Which way the back points {@code s} blocks along (one long). */
    public Vector3d up(double s) {
        if (s <= 0) {
            return new Vector3d(up[0]);
        }
        if (s >= length()) {
            return new Vector3d(up[up.length - 1]);
        }
        int k = piece(s);
        Vector3d u = mix(up[k], up[k + 1], (s - walked[k]) / (walked[k + 1] - walked[k]));
        return u.lengthSquared() < 1.0E-6 ? new Vector3d(up[k]) : u.normalize();
    }

    /** The piece {@code s} lies in, never one of no length. */
    private int piece(double s) {
        int low = 0, high = walked.length - 1;                      // walked[low] <= s < walked[high]
        while (high - low > 1) {
            int mid = low + high >>> 1;
            if (walked[mid] <= s) {
                low = mid;
            } else {
                high = mid;
            }
        }
        return low;
    }
}
