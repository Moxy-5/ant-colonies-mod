package com.antcolonies.savanna.climb;

/**
 * Numbers over the climb's ticks as smooth curves (cubic B-splines, a knot every {@link #KNOT} ticks), fitted to what every
 * tick asks at once (least squares, one banded system). The offline {@code solve_curve} of {@code tools/badger_lay.py}.
 */
final class Curve {
    /** Ticks between the curves' knots (a hitch up the trunk takes about 16, a limb step about 14). */
    static final int KNOT = 8;
    private static final double SMOOTH = 1e-5;

    /** The ticks, the numbers a tick, and what each tick asks: x' h x - 2 g' x least. */
    final int n, size;
    final double[][] h, g;

    Curve(int n, int size) {
        this.n = n;
        this.size = size;
        this.h = new double[n][size * size];
        this.g = new double[n][size];
    }

    /** Into tick i's sums: a place v that a small turn (and, for six numbers, a shift) should carry by e, so hard. */
    void point(int i, double[] v, double[] e, double w, boolean turnOnly) {
        double[] hh = h[i], gg = g[i];
        double vv = Space.dot(v, v);
        for (int a = 0; a < 3; a++) {
            for (int b = 0; b < 3; b++) {
                hh[a * size + b] += w * ((a == b ? vv : 0.0) - v[a] * v[b]);
            }
        }
        gg[0] += w * (v[1] * e[2] - v[2] * e[1]);
        gg[1] += w * (v[2] * e[0] - v[0] * e[2]);
        gg[2] += w * (v[0] * e[1] - v[1] * e[0]);
        if (turnOnly) {
            return;
        }
        double[] sk = {0.0, -v[2], v[1], v[2], 0.0, -v[0], -v[1], v[0], 0.0};
        for (int a = 0; a < 3; a++) {
            for (int b = 0; b < 3; b++) {
                hh[a * size + 3 + b] += w * sk[a * 3 + b];
                hh[(3 + a) * size + b] -= w * sk[a * 3 + b];
            }
            hh[(3 + a) * size + 3 + a] += w;
            gg[3 + a] += w * e[a];
        }
    }

    /** Into tick i's sums: number d kept near v, so hard. */
    void keep(int i, int d, double v, double w) {
        h[i][d * size + d] += w;
        g[i][d] += w * v;
    }

    private static double[] weights(int i) {
        double f = (double) (i % KNOT) / KNOT;
        return new double[] {(1 - f) * (1 - f) * (1 - f) / 6, (3 * f * f * f - 6 * f * f + 4) / 6,
                (-3 * f * f * f + 3 * f * f + 3 * f + 1) / 6, f * f * f / 6};
    }

    /** Each tick's numbers on the curves that best meet what the ticks ask. */
    double[][] solve() {
        int m = (n - 1) / KNOT + 4, rows = m * size, wide = 4 * size;   // row r keeps its places r to r + wide - 1
        double[] a = new double[rows * wide], y = new double[rows];
        for (int i = 0; i < n; i++) {
            int k = i / KNOT;
            double[] bs = weights(i);
            for (int p = 0; p < 4; p++) {
                int rp = (k + p) * size;
                for (int d = 0; d < size; d++) {
                    y[rp + d] += bs[p] * g[i][d];
                }
                for (int c = p; c < 4; c++) {
                    double w = bs[p] * bs[c];
                    int off = (c - p) * size;
                    for (int d = 0; d < size; d++) {
                        int row = (rp + d) * wide - d + off;
                        for (int e = c > p ? 0 : d; e < size; e++) {
                            a[row + e] += w * h[i][d * size + e];
                        }
                    }
                }
            }
        }
        double[] second = {1.0, -2.0, 1.0};
        for (int j = 1; j < m - 1; j++) {   // kept from bending sharply where no tick asks
            for (int d = 0; d < size; d++) {
                for (int p = 0; p < 3; p++) {
                    for (int q = p; q < 3; q++) {
                        a[((j - 1 + p) * size + d) * wide + (q - p) * size] += SMOOTH * second[p] * second[q];
                    }
                }
            }
        }
        for (int r = 0; r < rows; r++) {
            a[r * wide] += 1e-9;
        }
        for (int r = 0; r < rows; r++) {
            int row = r * wide;
            double root = Math.sqrt(Math.max(a[row], 1e-15));
            a[row] = root;
            for (int j = 1; j < wide; j++) {
                a[row + j] /= root;
            }
            for (int j = 1; j < wide && r + j < rows; j++) {
                double v = a[row + j];
                if (v != 0.0) {
                    int to = (r + j) * wide - j;
                    for (int l = j; l < wide; l++) {
                        a[to + l] -= v * a[row + l];
                    }
                }
            }
        }
        for (int r = 0; r < rows; r++) {
            y[r] /= a[r * wide];
            for (int j = 1; j < wide && r + j < rows; j++) {
                y[r + j] -= a[r * wide + j] * y[r];
            }
        }
        for (int r = rows - 1; r >= 0; r--) {
            double sum = y[r];
            for (int j = 1; j < wide && r + j < rows; j++) {
                sum -= a[r * wide + j] * y[r + j];
            }
            y[r] = sum / a[r * wide];
        }
        double[][] out = new double[n][size];
        for (int i = 0; i < n; i++) {
            double[] bs = weights(i);
            for (int p = 0; p < 4; p++) {
                for (int d = 0; d < size; d++) {
                    out[i][d] += bs[p] * y[(i / KNOT + p) * size + d];
                }
            }
        }
        return out;
    }
}
