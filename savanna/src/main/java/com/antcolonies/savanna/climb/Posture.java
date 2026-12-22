package com.antcolonies.savanna.climb;

import java.util.Arrays;

/**
 * A body posed: every bone's place (its pivot, px) and turn in the model's own frame, from its bones' degrees, and where the
 * points the checks judge lie on it (a point near a soft joint moved part way with the joint, {@code tools/soft_joints.py}'s
 * rule, as {@code client/SoftMesh} draws it).
 */
final class Posture {
    final Moves moves;
    /** The bones' degrees and shifts, three a bone. */
    final double[] turns, shifts;
    private final double[] place, turn;
    /** A soft joint by its child bone: the joint's axis, angle, and its pivot on the parent at rest and as posed. */
    private final double[][] joint;

    Posture(Moves moves, double[] turns, double[] shifts) {
        this.moves = moves;
        this.turns = turns;
        this.shifts = shifts;
        this.place = new double[moves.bones * 3];
        this.turn = new double[moves.bones * 9];
        this.joint = new double[moves.bones][];
        for (int b = 0; b < moves.bones; b++) {
            set(b);
        }
    }

    /** Works out a bone from its parent and its degrees. */
    void set(int b) {
        int p = moves.parent[b];
        double[] at = moves.pivot[b], from = p < 0 ? null : moves.pivot[p];
        double dx = at[0] + shifts[b * 3], dy = at[1] + shifts[b * 3 + 1], dz = at[2] + shifts[b * 3 + 2];
        if (p < 0) {
            place[b * 3] = dx;
            place[b * 3 + 1] = dy;
            place[b * 3 + 2] = dz;
            Space.euler(turns[b * 3], turns[b * 3 + 1], turns[b * 3 + 2], turn, b * 9);
        } else {
            dx -= from[0];
            dy -= from[1];
            dz -= from[2];
            for (int i = 0; i < 3; i++) {
                int r = p * 9 + i * 3;
                place[b * 3 + i] = place[p * 3 + i] + turn[r] * dx + turn[r + 1] * dy + turn[r + 2] * dz;
            }
            double[] own = new double[9];
            Space.euler(turns[b * 3], turns[b * 3 + 1], turns[b * 3 + 2], own, 0);
            Space.mul(turn, p * 9, own, 0, turn, b * 9);
        }
        joint[b] = null;
    }

    double[] place(int b) {
        return new double[] {place[b * 3], place[b * 3 + 1], place[b * 3 + 2]};
    }

    double[] turn(int b) {
        return Arrays.copyOfRange(turn, b * 9, b * 9 + 9);
    }

    /** Where a bone's k-th point is (px, the model's frame), into out. */
    void point(int bone, int k, double[] out) {
        double[] pts = moves.points[bone];
        double x = pts[k * 3], y = pts[k * 3 + 1], z = pts[k * 3 + 2];
        int on = bone;
        if (moves.child[bone] != null) {
            on = moves.child[bone][k];
            if (moves.under[bone][k] >= 0) {
                between(on, moves.under[bone][k], moves.share[bone][k], x, y, z, out);
                return;
            }
        }
        double[] piv = moves.pivot[on];
        carry(on, x - piv[0], y - piv[1], z - piv[2], out);
    }

    private void carry(int b, double x, double y, double z, double[] out) {
        for (int i = 0; i < 3; i++) {
            int r = b * 9 + i * 3;
            out[i] = place[b * 3 + i] + turn[r] * x + turn[r + 1] * y + turn[r + 2] * z;
        }
    }

    /** A point between a joint's two bones: the joint's own turn taken part way (w), on the parent. */
    private void between(int c, int p, double w, double x, double y, double z, double[] out) {
        double[] j = joint[c];
        if (j == null) {
            j = joint[c] = joint(c, p);
        }
        double[] piv = moves.pivot[c];
        double vx = x - piv[0], vy = y - piv[1], vz = z - piv[2];
        if (j[3] < 0) {
            carry(c, vx, vy, vz, out);
            return;
        }
        if (j[3] > 1e-9) {
            double a = w * j[3], ca = Math.cos(a), sa = Math.sin(a), k = j[0] * vx + j[1] * vy + j[2] * vz;
            double cx = j[1] * vz - j[2] * vy, cy = j[2] * vx - j[0] * vz, cz = j[0] * vy - j[1] * vx;
            vx = vx * ca + cx * sa + j[0] * k * (1.0 - ca);
            vy = vy * ca + cy * sa + j[1] * k * (1.0 - ca);
            vz = vz * ca + cz * sa + j[2] * k * (1.0 - ca);
        }
        carry(p, j[4] + w * (j[7] - j[4]) + vx, j[5] + w * (j[8] - j[5]) + vy, j[6] + w * (j[9] - j[6]) + vz, out);
    }

    /** A joint as posed: its turn's axis and angle (minus: a half turn, no way between), its pivot at rest and now. */
    private double[] joint(int c, int p) {
        double[] rp = turn(p), rel = Space.mulBack(rp, turn(c));
        double[] rest = Space.sub(moves.pivot[c], moves.pivot[p]), now = Space.turnBack(rp, Space.sub(place(c), place(p)));
        double ang = Math.acos(Math.max(-1.0, Math.min(1.0, (rel[0] + rel[4] + rel[8] - 1.0) / 2.0)));
        double[] ax = {rel[7] - rel[5], rel[2] - rel[6], rel[3] - rel[1]};
        if (ang > 1e-9) {
            double n = Space.len(ax);
            if (n < 1e-12) {
                ang = -1;
            } else {
                ax = Space.scale(ax, 1.0 / n);
            }
        }
        return new double[] {ax[0], ax[1], ax[2], ang, rest[0], rest[1], rest[2], now[0], now[1], now[2]};
    }

    /** Whether a ball (px, the model's frame) may touch his body or head: if not, nothing in it is inside himself. */
    boolean nearHimself(double x, double y, double z, double radius) {
        for (int b : moves.torso) {
            double[] piv = moves.pivot[b], round = moves.round[b];
            double dx = x - place[b * 3], dy = y - place[b * 3 + 1], dz = z - place[b * 3 + 2];
            int r = b * 9;
            double qx = piv[0] + turn[r] * dx + turn[r + 3] * dy + turn[r + 6] * dz;
            double qy = piv[1] + turn[r + 1] * dx + turn[r + 4] * dy + turn[r + 7] * dz;
            double qz = piv[2] + turn[r + 2] * dx + turn[r + 5] * dy + turn[r + 8] * dz;
            if (round[0] - radius < qx && qx < round[3] + radius && round[1] - radius < qy && qy < round[4] + radius
                    && round[2] - radius < qz && qz < round[5] + radius) {
                return true;
            }
        }
        return false;
    }

    /** Whether a point (px, the model's frame) lies inside a box of his body or head shrunk by so much on every side. */
    boolean insideHimself(double x, double y, double z, double shrink) {
        for (int b : moves.torso) {
            double[] piv = moves.pivot[b], round = moves.round[b];
            double dx = x - place[b * 3], dy = y - place[b * 3 + 1], dz = z - place[b * 3 + 2];
            int r = b * 9;
            double qx = piv[0] + turn[r] * dx + turn[r + 3] * dy + turn[r + 6] * dz;
            double qy = piv[1] + turn[r + 1] * dx + turn[r + 4] * dy + turn[r + 7] * dz;
            double qz = piv[2] + turn[r + 2] * dx + turn[r + 5] * dy + turn[r + 8] * dz;
            if (!(round[0] + shrink < qx && qx < round[3] - shrink && round[1] + shrink < qy && qy < round[4] - shrink
                    && round[2] + shrink < qz && qz < round[5] - shrink)) {
                continue;
            }
            for (Moves.Box c : moves.boxes[b]) {
                double ux = qx, uy = qy, uz = qz;
                if (c.turnBack() != null) {
                    double[] t = c.turnBack(), cp = c.pivot();
                    double ex = qx - cp[0], ey = qy - cp[1], ez = qz - cp[2];
                    ux = cp[0] + t[0] * ex + t[1] * ey + t[2] * ez;
                    uy = cp[1] + t[3] * ex + t[4] * ey + t[5] * ez;
                    uz = cp[2] + t[6] * ex + t[7] * ey + t[8] * ez;
                }
                double[] o = c.from(), s = c.size();
                if (o[0] + shrink < ux && ux < o[0] + s[0] - shrink && o[1] + shrink < uy && uy < o[1] + s[1] - shrink
                        && o[2] + shrink < uz && uz < o[2] + s[2] - shrink) {
                    return true;
                }
            }
        }
        return false;
    }
}
