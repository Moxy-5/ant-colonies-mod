package com.antcolonies.savanna.climb;

import java.util.Arrays;

/**
 * A paw set on the wood: its points (its pads' and claws' corners and middles), all of them or a thinned few for trying grips
 * quickly, as the offline tools thin them.
 */
final class Paw {
    /** Where the wrist ends (blocks), and how far the paw was lifted off uneven wood to get there (px). */
    record Seat(double[] wrist, double lifted) {
    }

    private final double[] all, few;
    private final boolean[] allClaw, fewClaw;
    /** A ball round all its points: its middle (blocks, from the wrist) and radius (px). */
    final double[] middle = new double[3];
    final double radius;

    Paw(Moves moves, int t) {
        int b = moves.legs[t].paw(), n = moves.kinds[b].length, m = 0;
        double[] pts = moves.points[b], piv = moves.pivot[b];
        all = new double[n * 3];
        allClaw = new boolean[n];
        double[] f = new double[n * 3];
        boolean[] fc = new boolean[n];
        for (int k = 0; k < n; k++) {
            allClaw[k] = moves.kinds[b][k] == Moves.CLAW;
            for (int i = 0; i < 3; i++) {
                all[k * 3 + i] = (pts[k * 3 + i] - piv[i]) * Space.PX;
            }
            if (k % 4 == 0 || allClaw[k] && k % 2 == 0) {
                System.arraycopy(all, k * 3, f, m * 3, 3);
                fc[m++] = allClaw[k];
            }
        }
        for (int i = 0; i < 3; i++) {
            double lo = Double.MAX_VALUE, hi = -Double.MAX_VALUE;
            for (int k = i; k < all.length; k += 3) {
                lo = Math.min(lo, all[k]);
                hi = Math.max(hi, all[k]);
            }
            middle[i] = (lo + hi) / 2;
        }
        double far = 0;
        for (int k = 0; k < all.length; k += 3) {
            far = Math.max(far, Space.apart(middle, Space.v(all[k], all[k + 1], all[k + 2])));
        }
        radius = far / Space.PX + 0.01;
        few = Arrays.copyOf(f, m * 3);
        fewClaw = Arrays.copyOf(fc, m);
    }

    /** The points turned (blocks, from the wrist). */
    double[] turned(double[] turn, boolean thin) {
        double[] from = thin ? few : all, out = new double[from.length];
        for (int k = 0; k < from.length; k += 3) {
            double x = from[k], y = from[k + 1], z = from[k + 2];
            out[k] = turn[0] * x + turn[1] * y + turn[2] * z;
            out[k + 1] = turn[3] * x + turn[4] * y + turn[5] * z;
            out[k + 2] = turn[6] * x + turn[7] * y + turn[8] * z;
        }
        return out;
    }

    /**
     * The paw turned so, set on the wood at a point, its sole square to n: its lowest pad on the point's plane, then lifted
     * till no pad is in the wood and no claw deeper than 0.6 px (given up past 3 px of lift, or after so many rounds).
     */
    Seat seat(Wood wood, double[] at, double[] turn, double[] n, boolean thin, int rounds) {
        double[] rel = turned(turn, thin);
        boolean[] claws = thin ? fewClaw : allClaw;
        double pad = Double.MAX_VALUE, claw = Double.MAX_VALUE;
        for (int k = 0; k < claws.length; k++) {
            double h = (rel[k * 3] * n[0] + rel[k * 3 + 1] * n[1] + rel[k * 3 + 2] * n[2]) / Space.PX;
            if (claws[k]) {
                claw = Math.min(claw, h);
            } else {
                pad = Math.min(pad, h);
            }
        }
        double[] wrist = Space.add(at, n, Math.max(-pad, -Math.min(claw, pad) - 0.6) * Space.PX);
        double lifted = 0.0;
        for (int r = 0; r < rounds; r++) {
            double lift = 0.0;
            for (int k = 0; k < claws.length; k++) {
                double d = wood.depth(wrist[0] + rel[k * 3], wrist[1] + rel[k * 3 + 1], wrist[2] + rel[k * 3 + 2], n);
                lift = Math.max(lift, d - (claws[k] ? 0.6 : 0.05));
            }
            if (lift <= 0.0 || lifted > 3.0) {
                break;
            }
            wrist = Space.add(wrist, n, (lift + 0.02) * Space.PX);
            lifted += lift + 0.02;
        }
        return new Seat(wrist, lifted);
    }

    /** How far a seated paw's nearest point is off the wood along n (px, 3 at most; 0 or less: it touches). */
    double gap(Wood wood, double[] wrist, double[] turn, double[] n) {
        double[] rel = turned(turn, true);
        double best = 3.0;
        for (int k = 0; k < rel.length && best > 0.0; k += 3) {
            best = Math.min(best, wood.height(wrist[0] + rel[k], wrist[1] + rel[k + 1], wrist[2] + rel[k + 2], n));
        }
        return best;
    }

    /** How far a swinging paw must be lifted along n to be out of the wood (0.2 px), px (4 at most). */
    double needLift(Wood wood, double[] wrist, double[] turn, double[] n) {
        double[] rel = turned(turn, true);
        double lift = 0.0;
        while (lift < 4.0 && deepest(wood, wrist, rel, n, lift * Space.PX) > 0.2) {
            lift += 0.25;
        }
        return lift;
    }

    private static double deepest(Wood wood, double[] wrist, double[] rel, double[] n, double up) {
        double deep = 0.0;
        for (int k = 0; k < rel.length; k += 3) {
            deep = Math.max(deep, Wood.deep(wood.out(wrist[0] + rel[k] + n[0] * up, wrist[1] + rel[k + 1] + n[1] * up,
                    wrist[2] + rel[k + 2] + n[2] * up, false)));
        }
        return deep;
    }
}
