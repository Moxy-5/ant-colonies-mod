package com.antcolonies.savanna.tree;

/**
 * The drawing tools of the tree shape maker (M7.5), the same as the tree viewer's (tools/tree_viewer.template.html):
 * points are {x, y, z} in blocks, a round piece of wood is bark outside and wood inside, and a narrow one is a thin
 * line of branch blocks, every step along one axis so the pieces always join face to face. Used by the baobab and the
 * dead wood laid round trees ({@link Litter}); today's acacias' growing limbs and the limb looks on trial went with their
 * shape makers at the acacias remake's step 8 (2026-12-01).
 */
final class TreeDraw {
    static final TreePart[] LIVE = {TreePart.BARK, TreePart.INNER, TreePart.THIN, TreePart.LIMB};
    static final TreePart[] DEAD = {TreePart.DEAD_BARK, TreePart.DEAD_INNER, TreePart.DEAD_THIN, TreePart.DEAD_LIMB};

    private TreeDraw() {
    }

    static double clamp(double v, double a, double b) {
        return Math.max(a, Math.min(b, v));
    }

    static double lerp(double a, double b, double t) {
        return a + (b - a) * t;
    }

    static double smooth(double a, double b, double x) {
        double t = clamp((x - a) / (b - a), 0, 1);
        return t * t * (3 - 2 * t);
    }

    static double[] add(double[] a, double[] b) {
        return new double[] {a[0] + b[0], a[1] + b[1], a[2] + b[2]};
    }

    static double[] sub(double[] a, double[] b) {
        return new double[] {a[0] - b[0], a[1] - b[1], a[2] - b[2]};
    }

    static double[] mul(double[] a, double s) {
        return new double[] {a[0] * s, a[1] * s, a[2] * s};
    }

    static double[] mix(double[] a, double[] b, double t) {
        return add(a, mul(sub(b, a), t));
    }

    static double len(double[] a) {
        return Math.sqrt(a[0] * a[0] + a[1] * a[1] + a[2] * a[2]);
    }

    static double[] dir(double az, double el) {
        return new double[] {Math.cos(az) * Math.cos(el), Math.sin(el), Math.sin(az) * Math.cos(el)};
    }

    private static void put(TreeVoxels v, int x, int y, int z, TreePart part, boolean fillOnly) {
        if (fillOnly) {
            if (v.get(x, y, z) == null) {
                v.put(x, y, z, part);
            }
        } else {
            v.put(x, y, z, part);
        }
    }

    /** A thin branch from a to b, one block wide. With fillOnly it only fills empty blocks (a core line inside wood). */
    static void thinLine(TreeVoxels v, double[] a, double[] b, TreePart part, boolean fillOnly) {
        thinLine(v, a, b, 1, part, fillOnly);
    }

    /**
     * The first {@code upto} (0 to 1) of the one-block line from a to b: the same blocks as the whole line up to there, so
     * a branch growing out or broken off is always part of its whole line (wood never moves, step 5).
     */
    static void thinLine(TreeVoxels v, double[] a, double[] b, double upto, TreePart part, boolean fillOnly) {
        int[] p = {(int) Math.round(a[0]), (int) Math.round(a[1]), (int) Math.round(a[2])};
        put(v, p[0], p[1], p[2], part, fillOnly);
        double[] ab = sub(b, a);
        int n = (int) Math.ceil(len(ab) * 3) + 1;
        for (int i = 1; i <= n; i++) {
            double f = (double) i / n;
            if (f > upto + 1e-9) {
                break;
            }
            int[] q = {(int) Math.round(a[0] + ab[0] * f), (int) Math.round(a[1] + ab[1] * f), (int) Math.round(a[2] + ab[2] * f)};
            while (p[0] != q[0] || p[1] != q[1] || p[2] != q[2]) {
                int axis = 0, best = -1;
                for (int j = 0; j < 3; j++) {
                    int d = Math.abs(q[j] - p[j]);
                    if (d > best) {
                        best = d;
                        axis = j;
                    }
                }
                p[axis] += Integer.signum(q[axis] - p[axis]);
                put(v, p[0], p[1], p[2], part, fillOnly);
            }
        }
    }

    static void thinLine(TreeVoxels v, double[] a, double[] b, TreePart part) {
        thinLine(v, a, b, part, false);
    }

    /**
     * A round piece of wood from a to b, radius ra to rb: bark outside, wood inside; a thin line when narrow. flat: flat
     * (broken) ends instead of round joints; hollow: the share of the radius rotted out (lined with rotten wood). A solid
     * piece also gets a one-block core line along its axis (filling only empty blocks), so a piece narrowing to a point
     * never leaves bits of wood joined to the rest only by an edge.
     */
    static void seg(TreeVoxels v, double[] a, double[] b, double ra, double rb, TreePart[] blocks, boolean flat, double hollow) {
        TreePart outer = blocks[0], inner = blocks[1], thin = blocks[2];
        if (Math.max(ra, rb) < 0.8) {
            thinLine(v, a, b, thin);
            return;
        }
        double[] ab = sub(b, a);
        double l2 = Math.max(1e-6, ab[0] * ab[0] + ab[1] * ab[1] + ab[2] * ab[2]);
        double reach = Math.max(ra, rb) + 1;
        int[] lo = new int[3], hi = new int[3];
        for (int i = 0; i < 3; i++) {
            lo[i] = (int) Math.floor(Math.min(a[i], b[i]) - reach);
            hi[i] = (int) Math.ceil(Math.max(a[i], b[i]) + reach);
        }
        for (int x = lo[0]; x <= hi[0]; x++) {
            for (int y = Math.max(-1, lo[1]); y <= hi[1]; y++) {
                for (int z = lo[2]; z <= hi[2]; z++) {
                    double raw = ((x - a[0]) * ab[0] + (y - a[1]) * ab[1] + (z - a[2]) * ab[2]) / l2;
                    if (flat && (raw < 0 || raw > 1)) {
                        continue;
                    }
                    double t = clamp(raw, 0, 1);
                    double dx = x - (a[0] + ab[0] * t), dy = y - (a[1] + ab[1] * t), dz = z - (a[2] + ab[2] * t);
                    double d = Math.sqrt(dx * dx + dy * dy + dz * dz), r = lerp(ra, rb, t);
                    if (d > r) {
                        continue;
                    }
                    if (hollow > 0 && d < r * hollow) {
                        if (y >= 0) {
                            v.carve(x, y, z);
                        }
                        continue;
                    }
                    if (d > r - 1.15) {
                        v.put(x, y, z, outer);
                        continue;
                    }
                    v.put(x, y, z, hollow > 0 && d < r * hollow + 1.15 ? TreePart.ROTTEN : inner);
                }
            }
        }
        if (hollow <= 0) {
            thinLine(v, a, b, thin, true);
        }
    }

    static void seg(TreeVoxels v, double[] a, double[] b, double ra, double rb, TreePart[] blocks) {
        seg(v, a, b, ra, rb, blocks, false, 0);
    }
}
