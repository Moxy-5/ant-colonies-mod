package com.antcolonies.entity.body;

/**
 * The body only: a long animal's way on from where its head is, as its move control would steer it along its route's
 * next points (2026-12-02, {@code docs/plans/python-rail.md}: the rail lays its line ahead of the head along this, so
 * the neck is already turning and rising before the head's box gets there). The same sums as the move control's
 * ({@link Turns#steerTurn}, {@link Turns#tightest}; at its route's end the plain turn toward the point, slowed), with no
 * bumping into blocks and no falling: the ground is followed as it comes. Worked out on each screen from the route's
 * next points the server sends. Species-neutral.
 */
public final class SnakeWay {
    /** A route's point this near (blocks, each way) is passed, as Minecraft passes them for a narrow box. */
    private static final double AT = 0.45;

    private SnakeWay() {
    }

    /**
     * @param yaw      the head's heading (Minecraft's yaw, degrees)
     * @param nodes    the route's next points, x and z each ({@code count} of them)
     * @param reach    how far on its route it steers for (blocks)
     * @param walked   how far it goes a tick (blocks)
     * @param lastTurn the most it turns a tick on its route's last stretch (degrees)
     * @param blocks   how far on the way is wanted
     * @param straight this far it goes straight on first (its stiff head: the nose's reach ahead of the box)
     * @param under    in water its belly lies this far under the surface (blocks)
     * @param out      gets x, y, z a point, one a tick
     * @return how many points were written (none without a route: straight on is the rail's own guess then)
     */
    public static int guess(SnakeRail.World world, double x, double y, double z, float yaw, double[] nodes, int count, double reach,
            double walked, float lastTurn, double blocks, double straight, double under, double[] out) {
        if (count <= 0 || walked <= 1.0E-6) {
            return 0;
        }
        int k = 0, made = 0, most = out.length / 3;
        double gone = 0.0, heading = yaw;
        double lastX = nodes[2 * (count - 1)], lastZ = nodes[2 * (count - 1) + 1];
        for (int t = 0; t < 400 && gone < blocks && made < most; t++) {
            double r = Math.toRadians(heading), fx = -Math.sin(r), fz = Math.cos(r);
            // points at its head, or behind it within its reach, are passed (never the last)
            while (k < count - 1) {
                double nx = nodes[2 * k] - x, nz = nodes[2 * k + 1] - z;
                boolean at = Math.abs(nx) < AT && Math.abs(nz) < AT;
                boolean behind = nx * fx + nz * fz < 0.0 && nx * nx + nz * nz <= reach * reach;
                if (!at && !behind) {
                    break;
                }
                k++;
            }
            double slow = 1.0;
            if (straight <= 0.0) {
                // the point of its route `reach` on, along the route from here
                double px = x, pz = z, left = reach, ax = Double.NaN, az = Double.NaN;
                for (int i = k; i < count; i++) {
                    double nx = nodes[2 * i], nz = nodes[2 * i + 1], d = Math.hypot(nx - px, nz - pz);
                    if (Double.isNaN(ax) && d >= left) {
                        ax = px + (nx - px) * left / d;
                        az = pz + (nz - pz) * left / d;
                    }
                    left -= d;
                    px = nx;
                    pz = nz;
                }
                boolean end = Double.isNaN(ax);
                if (end) {
                    ax = px;
                    az = pz;
                }
                double dx = ax - x, dz = az - z, chord = Math.hypot(dx, dz);
                if (chord >= 0.01) {
                    double off = Turns.offOf((float) heading, dx, dz);
                    double turn = Turns.steerTurn(off, chord, reach, walked);
                    if (Double.isNaN(turn)) {
                        if (end) {
                            turn = Math.copySign(Math.min(Math.abs(off), lastTurn), off);
                            slow = Math.max(0.3, Math.min(1.0, Math.cos(Math.toRadians(Math.min(Math.abs(off), 90.0)))));
                        } else {
                            turn = Turns.tightest(off, reach, walked);
                        }
                    }
                    heading -= turn;
                    r = Math.toRadians(heading);
                    fx = -Math.sin(r);
                    fz = Math.cos(r);
                }
            }
            double step = walked * slow;
            x += fx * step;
            z += fz * step;
            straight -= step;
            gone += step;
            double g = world.ground(x, z, y), w = world.waterTop(x, z);
            if (!Double.isNaN(w) && w - under > (Double.isInfinite(g) ? Double.NEGATIVE_INFINITY : g)) {
                g = w - under;
            }
            if (!Double.isInfinite(g) && !Double.isNaN(g)) {
                y = g;
            }
            out[3 * made] = x;
            out[3 * made + 1] = y;
            out[3 * made + 2] = z;
            made++;
            if (k >= count - 1 && Math.hypot(lastX - x, lastZ - z) < 0.25) {
                break;                                   // there (on its last stretch only: a route may cross over its
                                                         // own end): past its route the rail goes straight on
            }
        }
        return made;
    }
}
