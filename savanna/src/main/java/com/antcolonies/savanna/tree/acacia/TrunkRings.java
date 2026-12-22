package com.antcolonies.savanna.tree.acacia;

import java.util.ArrayList;
import java.util.List;

import com.antcolonies.savanna.block.AcaciaTrunkBlockEntity;

/**
 * The colours of a cut new acacia trunk (the trunk rings, {@code docs/plans/trunk-rings.md}), the approved preview's rule
 * ({@code tools/trunk_rings_viewer.template.html}, {@code woodPixel}) in Java, one copy for the game's model and the
 * offline pictures. A pixel's ring comes from how far it lies from the trunk's middle line and from the bark of its
 * slice as it grew ({@code s = dPith / (dPith + dBark)}): the rings follow the bark outside and round off inside,
 * uneven as wet and dry years, a 1 px dark late-wood line at each ring's outer edge, pale sapwood round the heartwood the
 * tree has at its age, the reddish inner bark and the bark rim at the skin (the rim drawn from the bark's own texture).
 * Dead wood is paler with drying cracks out from the middle, weathered grey where nobody cut it; charred wood a black
 * rim. Long cuts show the rings as streaks along the grain.
 */
public final class TrunkRings {
    /** A pixel of the bark rim: drawn from the bark texture under it, not a colour. */
    public static final int BARK = -1;

    /** A kind's wood colours and its heartwood share at grown and at ancient (the preview's palettes). */
    public record Palette(int sap, int sapLate, int heart, int heartLate, int pith, int inner, double heart0, double heart1) {
    }

    public static final Palette UMBRELLA = new Palette(0xab7c54, 0x8f633e, 0x824733, 0x5e3024, 0x4a2a20, 0xa8603f, 0.50, 0.58);
    public static final Palette CAMEL = new Palette(0xa06a4c, 0x83533a, 0x622f26, 0x43201a, 0x331813, 0x93503a, 0.56, 0.64);

    private TrunkRings() {
    }

    public static Palette palette(boolean umbrella) {
        return umbrella ? UMBRELLA : CAMEL;
    }

    /** The heartwood's share of the radius at an age: none while young, growing as the tree matures, more when ancient. */
    public static double heartShare(boolean umbrella, double age) {
        Palette p = palette(umbrella);
        return age < 1 ? p.heart0 * smooth(0.3, 1.0, age) : p.heart0 + (p.heart1 - p.heart0) * smooth(1.0, 1.25, age);
    }

    /** How many rings a trunk this thick holds (about 3.4 px a year). */
    public static int ringCount(double maxR) {
        return Math.max(3, (int) Math.round(maxR * 16 / 3.4));
    }

    /**
     * A tree's years: the ring bounds (0 at the middle, 1 at the bark; the same uneven years from the middle out at
     * every age, the kind's own), the ring the heartwood reaches (0: none) and the drying cracks' angles.
     */
    public record Years(double[] bounds, int heartK, double[] cracks) {
    }

    public static Years years(boolean umbrella, int count, double heartS) {
        Mulberry rng = new Mulberry(umbrella ? 101 : 409);
        int n = Math.max(1, count);
        double[] w = new double[n];
        double sum = 0;
        for (int i = 0; i < n; i++) {
            w[i] = 0.5 + rng.next() * 1.2;
            sum += w[i];
        }
        double[] b = new double[n + 1];
        for (int i = 0; i < n; i++) {
            b[i + 1] = b[i] + w[i] / sum;
        }
        int hk = 0;
        double hd = 9;
        for (int i = 0; i <= n; i++) {
            if (Math.abs(b[i] - heartS) < hd) {
                hd = Math.abs(b[i] - heartS);
                hk = i;
            }
        }
        int nc = 4 + (int) Math.floor(rng.next() * 2);
        double[] cracks = new double[nc];
        for (int i = 0; i < nc; i++) {
            cracks[i] = (i + 0.2 + rng.next() * 0.6) / nc * Math.PI * 2;
        }
        return new Years(b, heartS < 0.08 ? 0 : hk, cracks);
    }

    /** A side's outward normal (by {@code Direction.get3DDataValue}: down, up, north, south, west, east). */
    static final int[][] NORMAL = { { 0, -1, 0 }, { 0, 1, 0 }, { 0, 0, -1 }, { 0, 0, 1 }, { -1, 0, 0 }, { 1, 0, 0 } };

    /** The point on side {@code dir} (block relative) at the texture's {@code u}, {@code v} (Minecraft's placing for a cube's side). */
    public static double[] point(int dir, double u, double v) {
        return switch (dir) {
            case 0 -> new double[] { u, 0, 1 - v };
            case 1 -> new double[] { u, 1, v };
            case 2 -> new double[] { 1 - u, 1 - v, 0 };
            case 3 -> new double[] { u, 1 - v, 1 };
            case 4 -> new double[] { 0, 1 - v, u };
            default -> new double[] { 1, 1 - v, 1 - u };
        };
    }

    /**
     * One cut side's 16 x 16 pixels, {@code v * 16 + u} (u across, v down, as its texture lies), each its colour
     * {@code 0xRRGGBB} or {@link #BARK}. {@code bx, by, bz}: the block's place (the grain is laid by world pixel).
     */
    public static int[] face(int dir, int bx, int by, int bz, AcaciaTrunkBlockEntity.Rings r, boolean umbrella, boolean dead,
            boolean charred, boolean weathered) {
        Palette pal = palette(umbrella);
        Years years = years(umbrella, r.count(), r.heart());
        double[] u = unit(new double[] { r.ux(), r.uy(), r.uz() });
        boolean lying = r.lying();
        double[][] skin = lying ? skin3(r, u) : skin(r);
        int[] n = NORMAL[dir];
        boolean lengthwise = Math.abs(n[0] * u[0] + n[1] * u[1] + n[2] * u[2]) < 0.5;
        int[] out = new int[256];
        for (int pv = 0; pv < 16; pv++) {
            for (int pu = 0; pu < 16; pu++) {
                double[] p = point(dir, (pu + 0.5) / 16, (pv + 0.5) / 16);
                double[] w = { p[0] - r.ax(), p[1] - r.ay(), p[2] - r.az() };
                double along = w[0] * u[0] + w[1] * u[1] + w[2] * u[2];
                double[] v = { w[0] - u[0] * along, w[1] - u[1] * along, w[2] - u[2] * along };
                double dP = Math.sqrt(v[0] * v[0] + v[1] * v[1] + v[2] * v[2]);
                double dB = lying ? barkDist3(skin, p, u) : barkDist(skin, p[0], p[2]);
                out[pv * 16 + pu] = pixel(pal, years, dead, charred, weathered, lengthwise, n, u, v, dP, dB, pu, pv,
                        bx + p[0], by + p[1], bz + p[2]);
            }
        }
        return out;
    }

    private static int pixel(Palette pal, Years years, boolean dead, boolean charred, boolean weathered, boolean lengthwise, int[] n,
            double[] u, double[] v, double dP, double dB, int i, int j, double px, double py, double pz) {
        double R = dP + dB, s = R > 0 ? dP / R : 0;
        double dBpx = dB * 16, dPpx = dP * 16;
        double[] col;
        if (charred && dBpx < 3.2) {
            return rgb(shade(rgb(0x1d1a18), 0.85 + hash(i, j, 7) * 0.3));
        } else if (charred && dBpx < 4.6) {
            col = rgb(0x3b2a20);
        } else if (dBpx < 1.6) {
            return BARK;
        } else if (!dead && dBpx < 2.5) {
            col = rgb(pal.inner);
        } else if (dPpx < 1.1) {
            col = dead ? (weathered ? new double[] { 70, 64, 58 } : new double[] { 80, 52, 40 }) : rgb(pal.pith);
        } else {
            double[] b = years.bounds;
            int k = 0;
            while (k < b.length - 2 && b[k + 1] <= s) {
                k++;
            }
            double ringPx = (b[k + 1] - b[k]) * R * 16, inRing = (s - b[k]) * R * 16;
            boolean late = ringPx - inRing < 1.0, heart = k < years.heartK;
            col = rgb(heart ? (late ? pal.heartLate : pal.heart) : (late ? pal.sapLate : pal.sap));
            if (dead) {
                // dead wood dries paler; a side left out for years goes silver-grey
                col = mix(col, new double[] { 170, 140, 108 }, 0.12);
                if (weathered) {
                    double g = (col[0] + col[1] + col[2]) / 3;
                    col = mix(col, new double[] { g * 1.04, g * 0.98, g * 0.9 }, 0.62);
                }
                // drying cracks from the bark in toward the middle, widest at the bark
                if (s > 0.22) {
                    double[] e1 = unit(Math.abs(u[1]) > 0.9 ? cross(u, new double[] { 1, 0, 0 }) : cross(u, new double[] { 0, 1, 0 }));
                    double[] e2 = cross(u, e1);
                    double th = Math.atan2(dot(v, e2), dot(v, e1));
                    double wd = (weathered ? 0.45 : 0.3) + 1.2 * (s - 0.22) / 0.78;
                    for (double ck : years.cracks) {
                        double a = Math.abs(th - ck) % (Math.PI * 2);
                        if (a > Math.PI) {
                            a = Math.PI * 2 - a;
                        }
                        if (a * dPpx < wd) {
                            col = weathered ? new double[] { 62, 55, 50 } : new double[] { 58, 36, 26 };
                            break;
                        }
                    }
                }
            }
        }
        // The grain, in few steps so a row of one colour is one face (my pick; the preview's grain is finer): streaks along
        // the wood on a long cut, a scattering of flecks on an end.
        int wx = (int) Math.floor(px * 16 - n[0] * 0.5), wy = (int) Math.floor(py * 16 - n[1] * 0.5), wz = (int) Math.floor(pz * 16 - n[2] * 0.5);
        double f;
        if (lengthwise) {
            double[] side = unit(cross(new double[] { n[0], n[1], n[2] }, u));
            int across = (int) Math.floor((px * side[0] + py * side[1] + pz * side[2]) * 16 + 0.001);
            f = 0.955 + 0.03 * Math.floor(hash(across, 0, 3) * 4);
        } else {
            double h = hash(wx, wy, wz);
            f = h < 0.18 ? 0.96 : h > 0.9 ? 1.03 : 1.0;
        }
        return rgb(shade(col, f));
    }

    /**
     * The slice's skin: each side of its blocks that faced out as it grew (a block beside it not in the slice), as a
     * segment across the slice ({@code x0, z0, x1, z1}, block relative).
     */
    static double[][] skin(AcaciaTrunkBlockEntity.Rings r) {
        List<double[]> out = new ArrayList<>();
        int h = AcaciaTrunkBlockEntity.Rings.HALF;
        for (int dz = -h; dz < h; dz++) {
            for (int dx = -h; dx < h; dx++) {
                if (!r.in(dx, dz)) {
                    continue;
                }
                if (!r.in(dx + 1, dz)) {
                    out.add(new double[] { dx + 1, dz, dx + 1, dz + 1 });
                }
                if (!r.in(dx - 1, dz)) {
                    out.add(new double[] { dx, dz, dx, dz + 1 });
                }
                if (!r.in(dx, dz + 1)) {
                    out.add(new double[] { dx, dz + 1, dx + 1, dz + 1 });
                }
                if (!r.in(dx, dz - 1)) {
                    out.add(new double[] { dx, dz, dx + 1, dz });
                }
            }
        }
        return out.toArray(double[][]::new);
    }

    /** How far a point is from the slice's skin, across the wood (the preview's {@code barkDist} of a standing trunk). */
    static double barkDist(double[][] skin, double x, double z) {
        double best = 9;
        for (double[] f : skin) {
            double qx = Math.max(f[0], Math.min(f[2], x)), qz = Math.max(f[1], Math.min(f[3], z));
            double d = Math.hypot(qx - x, qz - z);
            if (d < best) {
                best = d;
            }
        }
        return best;
    }

    /**
     * A piece of lying wood's skin round this block (step 3, the preview's lying {@code barkDist}): each side of the wood
     * in its box that faces out ({@code lox, loy, loz, hix, hiy, hiz}, block relative), only those of this block's
     * cross-section (their middles within 0.6 of this block's middle along the wood); a side is not bark where the wood
     * beyond it is the piece's own broken end (past its line's ends, as the wood was laid: {@code laySolidLog} lays a cell
     * whose middle is within 0.35 past them) or where the box ends.
     */
    static double[][] skin3(AcaciaTrunkBlockEntity.Rings r, double[] u) {
        List<double[]> out = new ArrayList<>();
        int b = AcaciaTrunkBlockEntity.Rings.BOX;
        double hl = Math.hypot(u[0], u[2]);
        double hx = hl > 1e-6 ? u[0] / hl : 1, hz = hl > 1e-6 ? u[2] / hl : 0;
        for (int dy = -b; dy < b; dy++) {
            for (int dz = -b; dz < b; dz++) {
                for (int dx = -b; dx < b; dx++) {
                    if (!r.in(dx, dy, dz)) {
                        continue;
                    }
                    for (int[] n : NORMAL) {
                        int nx = dx + n[0], ny = dy + n[1], nz = dz + n[2];
                        if (nx < -b || nx >= b || ny < -b || ny >= b || nz < -b || nz >= b || r.in(nx, ny, nz)) {
                            continue;
                        }
                        double along = (nx + 0.5 - r.ax()) * hx + (nz + 0.5 - r.az()) * hz;
                        if (along < r.a0() - 0.35 || along > r.a1() + 0.35) {
                            continue;                       // the piece's broken end, not bark
                        }
                        double[] lo = { dx, dy, dz }, hi = { dx + 1, dy + 1, dz + 1 };
                        int ax = n[0] != 0 ? 0 : n[1] != 0 ? 1 : 2;
                        lo[ax] = hi[ax] = (n[ax] > 0 ? lo[ax] + 1 : lo[ax]);
                        double[] mid = { (lo[0] + hi[0]) / 2 - 0.5, (lo[1] + hi[1]) / 2 - 0.5, (lo[2] + hi[2]) / 2 - 0.5 };
                        if (Math.abs(dot(mid, u)) > 0.6 || dot(mid, mid) >= 36) {
                            continue;
                        }
                        out.add(new double[] { lo[0], lo[1], lo[2], hi[0], hi[1], hi[2] });
                    }
                }
            }
        }
        return out.toArray(double[][]::new);
    }

    /** How far a point is from a lying piece's skin, square to the wood's way (the preview's lying {@code barkDist}). */
    static double barkDist3(double[][] skin, double[] p, double[] u) {
        double best = 9;
        for (double[] f : skin) {
            double wx = Math.max(f[0], Math.min(f[3], p[0])) - p[0];
            double wy = Math.max(f[1], Math.min(f[4], p[1])) - p[1];
            double wz = Math.max(f[2], Math.min(f[5], p[2])) - p[2];
            double a = wx * u[0] + wy * u[1] + wz * u[2];
            double d = Math.sqrt(Math.max(0, wx * wx + wy * wy + wz * wz - a * a));
            if (d < best) {
                best = d;
            }
        }
        return best;
    }

    /** A rectangle of one colour on a side, in pixels: {@code u, v, w, h, colour} (or {@link #BARK}). */
    public record Rect(int u, int v, int w, int h, int colour) {
    }

    /** A side's pixels joined into rectangles of one colour (each grown along its row, then down while the rows match). */
    public static List<Rect> rects(int[] px) {
        boolean[] done = new boolean[256];
        List<Rect> out = new ArrayList<>();
        for (int v = 0; v < 16; v++) {
            for (int u = 0; u < 16; u++) {
                if (done[v * 16 + u]) {
                    continue;
                }
                int c = px[v * 16 + u];
                int w = 1;
                while (u + w < 16 && !done[v * 16 + u + w] && px[v * 16 + u + w] == c) {
                    w++;
                }
                int h = 1;
                grow:
                while (v + h < 16) {
                    for (int k = 0; k < w; k++) {
                        int i = (v + h) * 16 + u + k;
                        if (done[i] || px[i] != c) {
                            break grow;
                        }
                    }
                    h++;
                }
                for (int dv = 0; dv < h; dv++) {
                    for (int k = 0; k < w; k++) {
                        done[(v + dv) * 16 + u + k] = true;
                    }
                }
                out.add(new Rect(u, v, w, h, c));
            }
        }
        return out;
    }

    // ---------------------------------------------------------------- the preview's little helpers, as it works them

    static double smooth(double a, double b, double x) {
        double t = Math.max(0, Math.min(1, (x - a) / (b - a)));
        return t * t * (3 - 2 * t);
    }

    /** The preview's {@code hash}: JavaScript's number sums turned to 32-bit integers, as it does. */
    static double hash(int a, int b, int c) {
        int h = toInt32((double) a * 374761393 + (double) b * 668265263 + (double) c * 2147483647);
        h = toInt32((double) (h ^ (h >>> 13)) * 1274126177);
        return ((h ^ (h >>> 16)) & 0xFFFFFFFFL) / 4294967296.0;
    }

    private static int toInt32(double d) {
        return (int) (long) d;
    }

    /** The preview's {@code mulberry} (mulberry32). */
    static final class Mulberry {
        private int seed;

        Mulberry(int seed) {
            this.seed = seed;
        }

        double next() {
            seed = seed + 0x6D2B79F5;
            int t = (seed ^ (seed >>> 15)) * (1 | seed);
            t = (t + (t ^ (t >>> 7)) * (61 | t)) ^ t;
            return ((t ^ (t >>> 14)) & 0xFFFFFFFFL) / 4294967296.0;
        }
    }

    private static double[] rgb(int c) {
        return new double[] { (c >> 16) & 255, (c >> 8) & 255, c & 255 };
    }

    private static int rgb(double[] c) {
        int r = (int) Math.max(0, Math.min(255, Math.round(c[0])));
        int g = (int) Math.max(0, Math.min(255, Math.round(c[1])));
        int b = (int) Math.max(0, Math.min(255, Math.round(c[2])));
        return (r << 16) | (g << 8) | b;
    }

    private static double[] shade(double[] c, double f) {
        return new double[] { c[0] * f, c[1] * f, c[2] * f };
    }

    private static double[] mix(double[] a, double[] b, double t) {
        return new double[] { a[0] + (b[0] - a[0]) * t, a[1] + (b[1] - a[1]) * t, a[2] + (b[2] - a[2]) * t };
    }

    static double dot(double[] a, double[] b) {
        return a[0] * b[0] + a[1] * b[1] + a[2] * b[2];
    }

    static double[] cross(double[] a, double[] b) {
        return new double[] { a[1] * b[2] - a[2] * b[1], a[2] * b[0] - a[0] * b[2], a[0] * b[1] - a[1] * b[0] };
    }

    static double[] unit(double[] a) {
        double l = Math.sqrt(dot(a, a));
        if (l == 0) {
            l = 1;
        }
        return new double[] { a[0] / l, a[1] / l, a[2] / l };
    }
}
