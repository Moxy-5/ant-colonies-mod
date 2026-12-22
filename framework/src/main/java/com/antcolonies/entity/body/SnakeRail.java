package com.antcolonies.entity.body;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;

/**
 * The body only: a long legless body (a snake's) as one rail laid in the world behind its head (2026-12-02,
 * {@code docs/plans/python-rail.md}). The head leads; behind it one line is laid through the world and every piece of the
 * body is set on that line by how far back from the nose it is. The line is worked out as a whole, never joint by joint:
 * <ol>
 * <li><b>The track:</b> the way the head's box went over the ground, a point every model pixel (1/16 block).</li>
 * <li><b>Sideways:</b> the track made smooth as a stiff rope (east-west and north-south apart, never further than the level
 * room beside the track), and the slither's wave laid square to that line, fixed in the world, squeezed where there is no
 * room for it.</li>
 * <li><b>Height:</b> a heavy stiff rope between the floor and the roof, their block edges rounded: it sags into dips,
 * bridges a small gap, rounds over an edge, and presses flatter under a low roof. Worked out near the head only; a little
 * behind the head the line is firm.</li>
 * <li><b>The body:</b> its joints set along the line from the nose back, each piece its own length along the line.</li>
 * </ol>
 * The drawn line moves at a walking pace at most, so what the head's box does suddenly (a hop up a block) is eased.
 * <p>
 * This is {@code tools/snake_rail.js} line for line (the offline page and its stress test judge that file); the test
 * {@code SnakeRailTest} replays cases written by {@code tools/snake_rail_golden.js} and must match it joint for joint. A
 * change here is made there first. Species-neutral, and knows nothing of Minecraft: the blocks come through {@link World}.
 */
public final class SnakeRail {
    /** A track point every this far (blocks). */
    public static final double DS = 1.0 / 16.0;
    private static final double INF = Double.POSITIVE_INFINITY;

    /** The blocks, as the rail asks about them. */
    public interface World {
        /**
         * What a body at height {@code yRef} rests on in this column: the top of the highest solid span no more than a
         * block over it; +infinity where the column is a wall there; -infinity over nothing.
         */
        double ground(double x, double z, double yRef);

        /** The underside of the lowest solid span over height {@code y} in this column; +infinity under open sky. */
        double ceiling(double x, double z, double y);

        /** The water's surface in this column; NaN where there is none. */
        double waterTop(double x, double z);
    }

    /**
     * The body's joints from the nose back in model pixels (each piece from one joint to the next: along the model and
     * over its belly), its greatest width and thickness, and how far the nose's tip lies ahead of the head's box's middle.
     */
    public record Body(double[] jz, double[] jy, double widePx, double thickPx, double nosePx) {
        public int joints() {
            return jz.length;
        }
    }

    /** A gait's wave: its half width and its length (blocks at size 1). */
    public static final class Gait {
        final double amp, wave;
        final double[] shape;

        public Gait(double amp, double wave) {
            this.amp = amp;
            this.wave = wave;
            this.shape = waveShape(amp / wave);
        }
    }

    /** The rules' numbers (the offline page's sliders; my picks from the stress test). */
    public static final class Rules {
        /** The rope's stiffness up and down as a length (blocks at size 1). */
        public double stiff = 0.7;
        /** How far along the track the body may round a corner of it sideways (blocks at size 1). */
        public double sideStiff = 1.0;
        /** How much of the gait's wave. */
        public double waveAmount = 1.0;
        /** How fast the wave grows or shrinks along the track (blocks of half width a block gone). */
        public double waveEase = 0.3;
        /** How far past the head the ground is read (blocks). */
        public double ahead = 3.0;
        /** How far behind the head the rope may still settle (blocks at size 1). */
        public double soft = 1.5;
        /** The body rounds a block's edge no tighter than this (blocks at size 1). */
        public double round = 0.6;
        /** How far behind the head's box the line has its full room to the sides (blocks at size 1). */
        public double neck = 0.5;
        /** The fastest the drawn line itself may move (blocks a tick at size 1). */
        public double catchUp = 0.2;
        /** How flat it presses itself under a roof too low for it (a share of its thickness). */
        public double flat = 0.6;
        /** Afloat, its belly this far under the water's surface (blocks at size 1). */
        public double floatUnder = 0.09;
        public double scale = 1.0;
    }

    // the track's points' numbers, one array each
    private static final int X = 0, Z = 1, YR = 2, PH = 3, AM = 4, TX = 5, TZ = 6, RU = 7, RD = 8, UP = 9, DN = 10, DX = 11,
            DZ = 12, RX = 13, RZ = 14, BX = 15, BZ = 16, UX = 17, UZ = 18, RM = 19, RE = 20, WA = 21, G = 22, GR = 23, C = 24,
            CR = 25, H = 26, SQR = 27, SQ = 28, HS = 29, EX = 30, EZ = 31, SX = 32, SZ = 33, VX = 34, VZ = 35, FIELDS = 36;
    private final double[][] f = new double[FIELDS][];
    private int[] sh = new int[0];
    private final List<double[]> shapes = new ArrayList<>();

    private World world;
    private final Body body;
    private final Rules o;
    private final double wide, thick;
    private int cap, n, laid, firm, born, shownN, readTo = -1, actStart;
    private double headS, lastX = Double.NaN, lastZ;
    private byte[] actH, actX, actZ;
    private double[] jf;
    /** How many times the rope's sums did not settle (then the best found is used); the most a point behind the head moved at the last update. */
    public int fallbacks;
    public double wobble;
    private final Rope rope = new Rope();
    private double[] ry = new double[0], rlo = ry, rhi = ry, rq = ry;

    public SnakeRail(World world, Body body, Rules rules) {
        this.world = world;
        this.body = body;
        this.o = rules;
        this.wide = body.widePx / 16.0 * o.scale;
        this.thick = body.thickPx / 16.0 * o.scale;
        grow(1024);
    }

    public Rules rules() {
        return o;
    }

    public void world(World world) {
        this.world = world;
    }

    private void grow(int size) {
        for (int k = 0; k < FIELDS; k++) {
            f[k] = f[k] == null ? new double[size] : Arrays.copyOf(f[k], size);
        }
        sh = Arrays.copyOf(sh, size);
        cap = size;
    }

    private void push(double x, double z, double yr, double ph, double am, int shape) {
        if (n >= cap) {
            grow(cap * 2);
        }
        int i = n++;
        f[X][i] = x;
        f[Z][i] = z;
        f[YR][i] = yr;
        f[PH][i] = ph;
        f[AM][i] = am;
        sh[i] = shape;
        f[H][i] = Double.NaN;
        f[DX][i] = 0;
        f[DZ][i] = 0;
        f[G][i] = Double.NaN;
    }

    private int shapeOf(Gait gait) {
        int s = shapes.indexOf(gait.shape);
        if (s < 0) {
            s = shapes.size();
            shapes.add(gait.shape);
        }
        return s;
    }

    /**
     * Lays the first track straight back from the head, {@code length} blocks; with a gait, in that gait's wave (a body
     * that has not crawled yet lies in a snake's curves, not as a stick), without one, straight.
     */
    public void start(double hx, double hy, double hz, double dirX, double dirZ, double length, Gait gait) {
        n = 0;
        int count = (int) Math.ceil(length / DS);
        double am = gait != null ? gait.amp * o.waveAmount * o.scale : 0, step = gait != null ? 2 * Math.PI * DS / (gait.wave * o.scale) : 0;
        int shape = gait != null ? shapeOf(gait) : 0;
        if (gait == null && shapes.isEmpty()) {
            shapes.add(new double[129]);
        }
        for (int i = count; i >= 0; i--) {
            push(hx - dirX * DS * i, hz - dirZ * DS * i, hy, (count - i) * step, am, shape);
        }
        laid = n;
        firm = 0;
        headS = n - 1;
        born = n - 1;
        shownN = 0;
        lastX = Double.NaN;
        actH = null;
        actX = null;
        actZ = null;
        readTo = -1;
    }

    /** Whether a first track has been laid. */
    public boolean started() {
        return laid > 0;
    }

    /**
     * The head's box is now here, in this gait (null: no wave laid); {@code guess} is its way on from here ({@code
     * guessed} points, x y z each, any spacing). Lays new track behind the head, reads the ground, and lays the rope.
     */
    public void update(double hx, double hy, double hz, Gait gait, double[] guess, int guessed) {
        final double[] x = f[X], z = f[Z];
        n = laid;
        final double want0 = gait != null ? gait.amp * o.waveAmount * o.scale : 0, wave = gait != null ? gait.wave * o.scale : 1;
        final int shape = gait != null ? shapeOf(gait) : 0;
        if (shapes.isEmpty()) {
            shapes.add(new double[129]);
        }
        // only going on lays track: going back over it takes it back off (no more of it than the head has gone since)
        int back = Double.isNaN(lastX) ? 1 : (int) Math.ceil(Math.hypot(hx - lastX, hz - lastZ) / DS) + 1;
        while (laid > 8 && back-- > 0) {
            int i = laid - 1;
            if ((x[i] - x[i - 1]) * (hx - x[i]) + (z[i] - z[i - 1]) * (hz - z[i]) >= 0) {
                break;
            }
            laid--;
        }
        lastX = hx;
        lastZ = hz;
        n = laid;
        if (firm > laid) {
            firm = laid;
        }
        if (readTo >= 0 && readTo > laid) {
            readTo = laid;
        }
        // new points from the last laid one toward the head, one every DS
        double lx = x[laid - 1], lz = z[laid - 1];
        double dx = hx - lx, dz = hz - lz, dist = Math.hypot(dx, dz);
        while (dist >= DS) {
            lx += dx / dist * DS;
            lz += dz / dist * DS;
            next(lx, lz, hy, want0, wave, shape);
            dx = hx - lx;
            dz = hz - lz;
            dist = Math.hypot(dx, dz);
        }
        laid = n;
        headS = laid - 1 + dist / DS;
        // the way ahead: on from the last laid point through the head and along the guess, a point every DS
        final double want = dist + o.ahead * Math.max(1, o.scale) + body.nosePx / 16.0 * o.scale;
        double px = lx, pz = lz, gone = 0, need = DS;
        double dirX = f[X][laid - 1] - f[X][Math.max(0, laid - 5)], dirZ = f[Z][laid - 1] - f[Z][Math.max(0, laid - 5)];
        double py = hy;
        for (int k = -1; k < guessed && gone < want; k++) {
            double gx = k < 0 ? hx : guess[3 * k], gy = k < 0 ? hy : guess[3 * k + 1], gz = k < 0 ? hz : guess[3 * k + 2];
            double sx = gx - px, sz = gz - pz, sl = Math.hypot(sx, sz);
            if (sl > 1e-6) {
                dirX = sx;
                dirZ = sz;
            }
            while (sl >= need && gone < want) {
                px += sx / sl * need;
                pz += sz / sl * need;
                next(px, pz, gy, want0, wave, shape);
                gone += DS;
                need = DS;
                sx = gx - px;
                sz = gz - pz;
                sl = Math.hypot(sx, sz);
            }
            need -= sl;
            px = gx;
            pz = gz;
        }
        if (guessed > 0) {
            py = guess[3 * (guessed - 1) + 1];
        }
        double dl = Math.hypot(dirX, dirZ);
        if (dl < 1e-9) {
            dirX = 0;
            dirZ = 1;
        } else {
            dirX /= dl;
            dirZ /= dl;
        }
        while (gone < want) {              // (the guess ran out: straight on)
            px += dirX * need;
            pz += dirZ * need;
            next(px, pz, py, want0, wave, shape);
            gone += DS;
            need = DS;
        }
        lay();
    }

    private void next(double x, double z, double y, double want0, double wave, int shape) {
        int last = n - 1;
        // the wave grows or shrinks only as it crosses its middle line, never at a crest (changed evenly it left a kink
        // where the change began and ended, which then went down the whole body)
        double at = shapeAt(shapes.get(sh[last]), f[PH][last]), ease = o.waveEase * DS * (1 - at * at);
        double am = f[AM][last] + Math.max(-ease, Math.min(ease, want0 - f[AM][last]));
        push(x, z, y, f[PH][last] + 2 * Math.PI * DS / wave, am, shape);
    }

    /** The floor and the ceiling under the body's own width at a point of its line (the wave not counted). */
    private void under(int i) {
        final World w = world;
        final double half = wide / 2;
        final double x = f[BX][i], z = f[BZ][i], yr = f[YR][i], nx = f[UZ][i], nz = -f[UX][i], tx = f[UX][i], tz = f[UZ][i];
        double g = -INF, c = INF;
        for (int a = -1; a <= 1; a++) {
            for (int e = -4; e <= 4; e++) {
                double d = e / 4.0 * (half - 0.03);
                double px = x + nx * d + tx * a * DS / 2, pz = z + nz * d + tz * a * DS / 2;
                double h = w.ground(px, pz, yr);
                if (h == INF) {
                    continue;
                }
                double wt = w.waterTop(px, pz);
                if (!Double.isNaN(wt)) {
                    h = Math.max(h, wt - o.floatUnder * o.scale);
                }
                if (h > g) {
                    g = h;
                }
            }
        }
        if (Double.isInfinite(g) || Double.isNaN(g)) {
            g = Double.isInfinite(yr) || Double.isNaN(yr) ? 0 : yr;      // (all wall, the way ahead guessed into one: level with the head)
        }
        for (int a = -1; a <= 1; a++) {
            for (int e = -4; e <= 4; e++) {
                double d = e / 4.0 * (half - 0.03);
                c = Math.min(c, w.ceiling(x + nx * d + tx * a * DS / 2, z + nz * d + tz * a * DS / 2, g));
            }
        }
        f[G][i] = g;
        f[C][i] = c;
    }

    private boolean level(double x, double z, double yr, double nx, double nz, double e, double g0, boolean afloat) {
        final World w = world;
        double px = x + nx * e, pz = z + nz * e, t = w.waterTop(px, pz), gr = w.ground(px, pz, yr);
        if (afloat) {
            return !Double.isNaN(t) && gr < t;
        }
        if (!Double.isNaN(t) && t - o.floatUnder * o.scale > g0) {
            return false;
        }
        return Math.abs(gr - g0) < 0.01 && w.ceiling(px, pz, g0) >= g0 + thick;
    }

    private double edge(double x, double z, double yr, double nx, double nz, double sign, double g0, boolean afloat, double reach) {
        final double step = 1.0 / 16.0;
        double e = 0;
        while (e < reach && level(x, z, yr, nx, nz, sign * (e + step), g0, afloat)) {
            e += step;
        }
        if (e >= reach) {
            return e;
        }
        double a2 = e, b2 = e + step;
        for (int k = 0; k < 4; k++) {
            double mid = (a2 + b2) / 2;
            if (level(x, z, yr, nx, nz, sign * mid, g0, afloat)) {
                a2 = mid;
            } else {
                b2 = mid;
            }
        }
        return a2;
    }

    private byte[] carry(byte[] old, int fill, int m, int start) {
        byte[] st = new byte[m];
        if (fill != 0) {
            Arrays.fill(st, (byte) fill);
        }
        if (old != null) {
            for (int i = 0; i < m; i++) {
                int j = i + start - actStart;
                if (j >= 0 && j < old.length && old[j] != 3) {
                    st[i] = old[j];
                }
            }
        }
        return st;
    }

    /** Parts 2 and 3: the room to each point's sides, the body's lie sideways, the wave's room, and its height. */
    private void lay() {
        final World w = world;
        final double half = wide / 2;
        final double[] x = f[X], z = f[Z], yrs = f[YR], tx = f[TX], tz = f[TZ], ru = f[RU], rd = f[RD], up = f[UP], dn = f[DN],
                bx = f[BX], bz = f[BZ], ux = f[UX], uz = f[UZ], rm = f[RM], re = f[RE], wa = f[WA], g = f[G], gr = f[GR],
                c = f[C], cr = f[CR], hh = f[H], sqr = f[SQR], sq = f[SQ], hs = f[HS], ex = f[EX], ez = f[EZ], sx = f[SX],
                sz = f[SZ], vx = f[VX], vz = f[VZ], rx = f[RX], rz = f[RZ];
        // only the newest points' own reading can still change (their direction waits for the points after them)
        final int K = 4;
        final int from = readTo < 0 ? 0 : Math.max(0, Math.min(readTo, laid) - K - 1);
        for (int i = Math.max(0, from - K); i < n; i++) {
            int a = Math.max(0, i - K), b = Math.min(n - 1, i + K);
            double ax = x[b] - x[a], az = z[b] - z[a];
            double l = Math.hypot(ax, az);
            if (l < 1e-9) {
                ax = i > 0 ? tx[i - 1] : 0;
                az = i > 0 ? tz[i - 1] : 1;
            } else {
                ax /= l;
                az /= l;
            }
            tx[i] = ax;
            tz[i] = az;
        }
        // the room to each side: how far the body's middle may lie off the track and still be on ground level with it
        final double reach = half + 0.75 * o.scale + 0.1;
        for (int i = from; i < n; i++) {
            double px = x[i], pz = z[i], yr = yrs[i], nx = tz[i], nz = -tx[i];
            double g0 = w.ground(px, pz, yr);
            if (Double.isInfinite(g0) || Double.isNaN(g0)) {
                g0 = yr;
            }
            double wt = w.waterTop(px, pz);
            boolean afloat = !Double.isNaN(wt) && wt - o.floatUnder * o.scale > g0;
            ru[i] = Math.max(0, edge(px, pz, yr, nx, nz, 1, g0, afloat, reach) - half);
            rd[i] = Math.min(0, -(edge(px, pz, yr, nx, nz, -1, g0, afloat, reach) - half));
            g[i] = Double.NaN;
        }
        // a point's room is the least within half a body's width along the track
        final int WR = (int) Math.ceil((half + 0.05) / DS);
        for (int i = Math.max(0, from - WR); i < n; i++) {
            double u = INF, d = -INF;
            for (int j = Math.max(0, i - WR); j <= Math.min(n - 1, i + WR); j++) {
                if (ru[j] < u) {
                    u = ru[j];
                }
                if (rd[j] > d) {
                    d = rd[j];
                }
            }
            up[i] = u;
            dn[i] = d;
        }
        // what may still settle: from a little behind the head on; the two points before it hold the rope's lie there
        int firmNow = firm;
        if (Double.isNaN(hh[0])) {
            firmNow = 0;
        }
        final int start = Math.max(0, firmNow - 2), held = firmNow - start >= 2 ? 2 : 0, m = n - start;
        if (ry.length < m) {
            ry = new double[m + 64];
            rlo = new double[m + 64];
            rhi = new double[m + 64];
            rq = new double[m + 64];
        }
        final double[] y = ry, lo = rlo, hi = rhi, q = rq;
        final int head = (int) Math.floor(headS);
        double wob = 0;
        // sideways: the body's line without its wave is the track itself made smooth, as a stiff rope lying along it
        final double side = o.sideStiff * o.scale, softN = Math.max(1, o.neck * o.scale / DS);
        if (side > 0) {
            for (int axis = 0; axis < 2; axis++) {
                final double[] p = axis == 1 ? z : x, d = axis == 1 ? f[DZ] : f[DX], t = axis == 1 ? tx : tz;
                final double sgn = axis == 1 ? -1 : 1;
                for (int i = 0; i < m; i++) {
                    int j = start + i;
                    double ramp = j >= head ? 0 : Math.min(1, (head - j) / softN);
                    double nrm = sgn * t[j];                 // the track's left here, its share along this axis
                    double a2 = dn[j] * ramp * nrm, b2 = up[j] * ramp * nrm;
                    lo[i] = Math.min(a2, b2);
                    hi[i] = Math.max(a2, b2);
                    q[i] = j >= 1 && j < n - 1 ? p[j - 1] - 2 * p[j] + p[j + 1] : 0;
                    y[i] = i < held ? d[j] : 0;
                }
                byte[] st = carry(axis == 1 ? actZ : actX, 0, m, start);
                int r = rope.lie(y, lo, hi, m, held, 0, q, Math.pow(DS / side, 4), st);
                if (r < 0) {
                    fallbacks++;
                }
                if (axis == 1) {
                    actZ = st;
                } else {
                    actX = st;
                }
                for (int i = held; i < m; i++) {
                    int j = start + i;
                    if (j <= head && j < laid) {
                        wob = Math.max(wob, Math.abs(d[j] - y[i]));
                    }
                    d[j] = y[i];
                }
            }
        }
        final double[] ddx = f[DX], ddz = f[DZ];
        // that line, and its own direction (the wave is laid square to it)
        final int b0 = Math.max(0, Math.min(from, start) - 2 * K);
        for (int i = b0; i < n; i++) {
            bx[i] = x[i] + ddx[i];
            bz[i] = z[i] + ddz[i];
        }
        for (int i = b0; i < n; i++) {
            int a = Math.max(0, i - K), b = Math.min(n - 1, i + K);
            double ax = bx[b] - bx[a], az = bz[b] - bz[a];
            double l = Math.hypot(ax, az);
            if (l < 1e-9) {
                ax = tx[i];
                az = tz[i];
            } else {
                ax /= l;
                az /= l;
            }
            ux[i] = ax;
            uz[i] = az;
        }
        // the wave's room: what is left to both sides, and no more than half the line's own radius where it turns
        final int redo = Math.max(0, Math.min(from, start) - (int) Math.ceil(8 * Math.max(1, o.scale) / DS));
        final int W = Math.max(2, (int) Math.round(0.5 * o.scale / DS));
        final double k = o.waveEase * DS;
        for (int i = redo; i < n; i++) {
            double off = ddx[i] * tz[i] - ddz[i] * tx[i];       // how far the line lies to the track's left
            double room = Math.max(0, Math.min(up[i] - off, off - dn[i]));
            int a = Math.max(0, i - K), b = Math.min(n - 1, i + K);
            double turn = Math.abs(ux[a] * uz[b] - uz[a] * ux[b]);
            if (turn > 1e-6) {
                room = Math.min(room, 0.5 * Math.hypot(bx[b] - bx[a], bz[b] - bz[a]) / turn);
            }
            rm[i] = i > 0 ? Math.min(room, rm[i - 1] + k) : room;
        }
        for (int i = n - 2; i >= redo; i--) {
            rm[i] = Math.min(rm[i], rm[i + 1] + k);
        }
        for (int i = redo; i < n; i++) {
            double v = INF;
            for (int j = Math.max(0, i - W); j <= Math.min(n - 1, i + W); j++) {
                v = Math.min(v, rm[j]);
            }
            re[i] = v;
        }
        for (int i = redo; i < n; i++) {
            double v = 0;
            int cnt = 0;
            for (int j = Math.max(0, i - W); j <= Math.min(n - 1, i + W); j++) {
                v += re[j];
                cnt++;
            }
            wa[i] = v / cnt;
        }
        // up and down: the heavy stiff rope on the floor under the body, under any ceiling
        for (int i = Math.min(from, start); i < n; i++) {
            if (Double.isNaN(g[i]) || Math.abs(rx[i] - bx[i]) + Math.abs(rz[i] - bz[i]) > 1e-4) {
                under(i);
                rx[i] = bx[i];
                rz[i] = bz[i];
            }
        }
        // the floor and the roof with their edges rounded (a ball rolled along under the floor's edges and over the roof's)
        final double R = o.round * o.scale;
        final int reachR = (int) Math.floor(R / DS), first = Math.max(0, Math.min(from, start) - reachR);
        final double low = thick * o.flat;          // (its thickness pressed as flat as it goes)
        for (int i = first; i < n; i++) {
            double top = Math.max(g[i], c[i] - low);
            double v = g[i], u = top;
            for (int j = Math.max(0, i - reachR); j <= Math.min(n - 1, i + reachR); j++) {
                double d = (j - i) * DS, dip = R - Math.sqrt(Math.max(0, R * R - d * d));
                if (g[j] - dip > v) {
                    v = g[j] - dip;
                }
                if (c[j] - low + dip < u) {
                    u = c[j] - low + dip;
                }
            }
            if (v > u) {
                v = u = (v + u) / 2;
            }
            gr[i] = Math.max(g[i], Math.min(v, top));
            cr[i] = Math.max(gr[i], Math.min(u, top));
        }
        for (int i = 0; i < m; i++) {
            lo[i] = gr[start + i];
            hi[i] = cr[start + i];
            y[i] = i < held ? hh[start + i] : lo[i];
        }
        final double stiff = o.stiff * o.scale;
        byte[] st = carry(actH, 1, m, start);
        int r = rope.lie(y, lo, hi, m, held, Math.pow(DS, 4) / Math.pow(stiff, 3), null, 0, st);
        if (r < 0) {
            fallbacks++;
        }
        actH = st;
        actStart = start;
        for (int i = held; i < m; i++) {
            int j = start + i;
            if (j <= head && j < laid && !Double.isNaN(hh[j])) {
                wob = Math.max(wob, Math.abs(hh[j] - y[i]));
            }
            hh[j] = y[i];
        }
        // how flat it is pressed: where the roof over it is nearer than it is thick, by that much, eased along the body
        final int WS = Math.max(2, (int) Math.round(0.5 * o.scale / DS)), s0 = Math.max(0, Math.min(from, start) - 2 * WS);
        for (int i = s0; i < n; i++) {
            double sl = slope(i), need = thick * Math.sqrt(1 + sl * sl), room = c[i] - hh[i];
            sqr[i] = room >= need ? 1 : Math.max(o.flat, room / need);
        }
        for (int i = s0; i < n; i++) {
            double v = 1;
            for (int j = Math.max(0, i - WS); j <= Math.min(n - 1, i + WS); j++) {
                if (sqr[j] < v) {
                    v = sqr[j];
                }
            }
            sq[i] = v;
        }
        final double ease = DS / (0.5 * o.scale) * (1 - o.flat);
        for (int pass = 0; pass < 2; pass++) {
            for (int i = s0 + 1; i < n; i++) {
                sq[i] = Math.min(sq[i], sq[i - 1] + ease);
            }
            for (int i = n - 2; i >= s0; i--) {
                sq[i] = Math.min(sq[i], sq[i + 1] + ease);
            }
        }
        // the line as it is drawn: the line worked out above, but moving no faster than `catchUp`
        final double V = o.catchUp * o.scale;
        final int known = shownN;
        for (int i = 0; i < n; i++) {
            if (i < known && !Double.isNaN(hs[i])) {
                hs[i] += Math.max(-V, Math.min(V, hh[i] - hs[i]));
                ex[i] += Math.max(-V, Math.min(V, ddx[i] - ex[i]));
                ez[i] += Math.max(-V, Math.min(V, ddz[i] - ez[i]));
            } else {
                hs[i] = hh[i];
                ex[i] = ddx[i];
                ez[i] = ddz[i];
            }
            sx[i] = x[i] + ex[i];
            sz[i] = z[i] + ez[i];
        }
        for (int i = 0; i < n; i++) {
            int a = Math.max(0, i - K), b = Math.min(n - 1, i + K);
            double ax = sx[b] - sx[a], az = sz[b] - sz[a];
            double l = Math.hypot(ax, az);
            if (l < 1e-9) {
                ax = tx[i];
                az = tz[i];
            } else {
                ax /= l;
                az /= l;
            }
            vx[i] = ax;
            vz[i] = az;
        }
        shownN = n;
        wobble = wob;
        firm = Math.max(firmNow, Math.min(laid, (int) Math.floor(headS - o.soft * o.scale / DS)));
        readTo = laid;
    }

    /**
     * How far the head may swing to its left (true) or its right at the head's box before a body's half width would meet
     * a block, a drop or a step there (blocks): the level room beside the track there, less how far the line itself lies
     * to that side. For what turns the head on top of the rail (looking at something).
     */
    public double roomAtHead(boolean left) {
        if (n == 0) {
            return 0;
        }
        int i = Math.max(0, Math.min(n - 1, (int) Math.round(headS)));
        double nx = f[TZ][i], nz = -f[TX][i];              // (the track's left: Minecraft's east going south)
        double lies = (f[SX][i] - f[X][i]) * nx + (f[SZ][i] - f[Z][i]) * nz;
        return Math.max(0, left ? f[UP][i] - lies : lies - f[DN][i]);
    }

    /** Forgets the track farther behind the head than this (blocks along it). */
    public void trim(double keep) {
        int drop = (int) Math.floor(headS - keep / DS) - 8;
        if (drop < 256) {
            return;
        }
        for (int k = 0; k < FIELDS; k++) {
            System.arraycopy(f[k], drop, f[k], 0, n - drop);
        }
        System.arraycopy(sh, drop, sh, 0, n - drop);
        n -= drop;
        laid -= drop;
        firm = Math.max(0, firm - drop);
        headS -= drop;
        if (readTo >= 0) {
            readTo = Math.max(0, readTo - drop);
        }
        actStart -= drop;
        born -= drop;
        shownN = Math.max(0, shownN - drop);
    }

    /** The slope of the rope round a point (rise a block along the track), over half a block. */
    private double slope(int i) {
        int a = Math.max(0, i - 4), b = Math.min(n - 1, i + 4);
        return b > a ? (f[H][b] - f[H][a]) / ((b - a) * DS) : 0;
    }

    /** The same for the line as it is drawn. */
    private double shownSlope(int i) {
        int a = Math.max(0, i - 4), b = Math.min(n - 1, i + 4);
        double l = Math.hypot(f[SX][b] - f[SX][a], f[SZ][b] - f[SZ][a]);
        return b > a ? (f[HS][b] - f[HS][a]) / Math.max(l, (b - a) * DS * 0.25) : 0;
    }

    private static double shapeAt(double[] table, double phase) {
        double u = phase / (2 * Math.PI);
        u = (u - Math.floor(u)) * 128;
        int i = (int) Math.floor(u);
        return table[i] + (table[i + 1] - table[i]) * (u - i);
    }

    /** Where the middle of a body part lies at track point i: {@code h} its middle over its belly, {@code env} its share of the wave. */
    private void point(int i, double h, double env, double[] out) {
        double nx = f[VZ][i], nz = -f[VX][i];
        double off = 0;
        if (env > 0 && f[AM][i] > 0) {
            double am = Math.min(env * f[AM][i], f[WA][i]);
            off = am * shapeAt(shapes.get(sh[i]), f[PH][i]);
        }
        double sl = Math.max(-3.5, Math.min(3.5, shownSlope(i)));
        out[0] = f[SX][i] + nx * off;
        out[1] = f[HS][i] + h * f[SQ][i] * Math.sqrt(1 + sl * sl);
        out[2] = f[SZ][i] + nz * off;
        out[3] = f[SQ][i];
    }

    private final double[] pa = new double[4], pb = new double[4], pp = new double[4];

    private void at(double fr, double h, double env, double[] o3) {
        int i = Math.max(0, Math.min(n - 2, (int) Math.floor(fr)));
        double t = Math.max(0, Math.min(1, fr - i));
        point(i, h, env, pa);
        point(i + 1, h, env, pb);
        for (int k = 0; k < 4; k++) {
            o3[k] = pa[k] + (pb[k] - pa[k]) * t;
        }
    }

    /**
     * How much of the wave a part this far behind the nose has (blocks at size 1): the head goes straight and the wave
     * comes in over the first blocks of the body.
     */
    public static double envelope(double d) {
        double t = Math.max(0, Math.min(1, (d - 0.3) / 3.2));
        return t * t * (3 - 2 * t);
    }

    /**
     * Part 4: the body's joints from the nose back, every piece its own length along the line. {@code out} gets x, y, z a
     * joint, then (from {@code 3 * joints}) how flat each joint is pressed (1: not).
     */
    public double[] joints(double[] out) {
        final double s = o.scale, per = s / 16.0;
        final int count = body.jz.length;
        if (out == null || out.length < count * 4) {
            out = new double[count * 4];
        }
        final double[] p = pp;
        double fr = Math.min(n - 1.001, headS + (body.nosePx * per) / DS);
        double dist = 0;
        at(fr, body.jy[0] * per, 0, p);
        out[0] = p[0];
        out[1] = p[1];
        out[2] = p[2];
        out[3 * count] = p[3];
        if (jf == null || jf.length != count) {
            jf = new double[count];
        }
        jf[0] = fr;
        for (int j = 1; j < count; j++) {
            double len = (body.jz[j] - body.jz[j - 1]) * per;
            dist += len;
            double env = envelope(dist / s), h = body.jy[j] * per;
            // back along the line its own length, measured along the line
            double left = len, gg = fr;
            at(gg, h, env, p);
            double qx = p[0], qy = p[1], qz = p[2], qs = p[3];
            boolean done = false;
            while (gg > 0) {
                double g2 = Math.max(0, Math.floor(gg) == gg ? gg - 1 : Math.floor(gg));
                at(g2, h, env, p);
                double seg = Math.sqrt((p[0] - qx) * (p[0] - qx) + (p[1] - qy) * (p[1] - qy) + (p[2] - qz) * (p[2] - qz));
                if (seg >= left) {
                    double t = seg < 1e-12 ? 0 : left / seg;
                    p[0] = qx + (p[0] - qx) * t;
                    p[1] = qy + (p[1] - qy) * t;
                    p[2] = qz + (p[2] - qz) * t;
                    p[3] = qs + (p[3] - qs) * t;
                    fr = gg + (g2 - gg) * t;
                    done = true;
                    break;
                }
                left -= seg;
                gg = g2;
                qx = p[0];
                qy = p[1];
                qz = p[2];
                qs = p[3];
            }
            if (!done) {
                // (off the track's old end: straight on back from it)
                p[0] = qx - f[TX][0] * left;
                p[1] = qy;
                p[2] = qz - f[TZ][0] * left;
                p[3] = qs;
                fr = 0;
            }
            out[3 * j] = p[0];
            out[3 * j + 1] = p[1];
            out[3 * j + 2] = p[2];
            out[3 * count + j] = p[3];
            jf[j] = fr;
        }
        return out;
    }

    /**
     * The wave's shape over one wave, as a real snake's body lies (its heading swinging evenly from side to side, so the
     * bend is spread along the body and not gathered at the crests as a plain sine's is): 129 values, -1 to 1, for a wave
     * whose half width is {@code ratio} of its length.
     */
    static double[] waveShape(double ratio) {
        final int K = 512;
        double a = 0, b = 1.5;
        double[] xs = new double[K + 1], ys = new double[K + 1];
        double top = 0;
        for (int it = 0; it <= 40; it++) {
            double swing = (a + b) / 2;
            double x = 0, y = 0;
            top = 0;
            xs[0] = 0;
            ys[0] = 0;
            for (int k = 0; k < K; k++) {
                double ang = swing * Math.cos(2 * Math.PI * (k + 0.5) / K);
                x += Math.cos(ang);
                y += Math.sin(ang);
                xs[k + 1] = x;
                ys[k + 1] = y;
                if (y > top) {
                    top = y;
                }
            }
            if (it == 40) {
                break;                    // (the 41st curve is the answer's own)
            }
            if (top / xs[K] < ratio) {
                a = swing;
            } else {
                b = swing;
            }
        }
        double[] out = new double[129];
        int k = 0;
        for (int i = 0; i <= 128; i++) {
            double x = xs[K] * i / 128;
            while (k < K - 1 && xs[k + 1] < x) {
                k++;
            }
            double d = xs[k + 1] - xs[k];
            double t = (x - xs[k]) / (d == 0 ? 1 : d);
            out[i] = (ys[k] + (ys[k + 1] - ys[k]) * t) / top;
        }
        return out;
    }

    /**
     * The lie of a stiff rope between two bounds: the values y that make
     * 1/2 sum (y[i-1] - 2 y[i] + y[i+1] + q[i])^2 + 1/2 eps sum y[i]^2 + sum w y[i] least with lo[i] <= y[i] <= hi[i]; the
     * first {@code held} values are given and stay. An active set method (each round one banded solve); when it goes
     * round in circles, the slow sure way from the answer that broke its bounds least.
     */
    static final class Rope {
        private double[] d0 = new double[0], d1 = d0, d2 = d0, l1 = d0, l2 = d0, rhs = d0, f = d0, sol = d0, best = d0;
        private int n, held;
        private double eps;
        private double[] y, lo, hi;
        private byte[] act;

        private double diag(int i) {
            return (i >= 1 && i <= n - 2 ? 4 : 0) + (i >= 2 ? 1 : 0) + (i <= n - 3 ? 1 : 0) + eps;
        }

        private double off1(int i) {          // A[i][i+1]
            return (i >= 1 && i <= n - 2 ? -2 : 0) + (i + 1 >= 1 && i + 1 <= n - 2 ? -2 : 0);
        }

        private double off2(int i) {          // A[i][i+2]
            return i + 1 >= 1 && i + 1 <= n - 2 ? 1 : 0;
        }

        private double ay(double[] v, int i) {
            double t = diag(i) * v[i];
            if (i + 1 < n) {
                t += off1(i) * v[i + 1];
            }
            if (i + 2 < n) {
                t += off2(i) * v[i + 2];
            }
            if (i >= 1) {
                t += off1(i - 1) * v[i - 1];
            }
            if (i >= 2) {
                t += off2(i - 2) * v[i - 2];
            }
            return t;
        }

        private double fixed(int j) {
            return act[j] == 1 ? lo[j] : act[j] == 2 ? hi[j] : y[j];
        }

        /** The answer with the values on their bounds kept there: {@code sol}. */
        private void solve() {
            for (int i = 0; i < n; i++) {
                if (act[i] != 0) {
                    d0[i] = 1;
                    d1[i] = 0;
                    d2[i] = 0;
                    rhs[i] = fixed(i);
                } else {
                    d0[i] = diag(i);
                    d1[i] = i + 1 < n && act[i + 1] == 0 ? off1(i) : 0;
                    d2[i] = i + 2 < n && act[i + 2] == 0 ? off2(i) : 0;
                    double r = -f[i];
                    if (i + 1 < n && act[i + 1] != 0) {
                        r -= off1(i) * fixed(i + 1);
                    }
                    if (i + 2 < n && act[i + 2] != 0) {
                        r -= off2(i) * fixed(i + 2);
                    }
                    if (i >= 1 && act[i - 1] != 0) {
                        r -= off1(i - 1) * fixed(i - 1);
                    }
                    if (i >= 2 && act[i - 2] != 0) {
                        r -= off2(i - 2) * fixed(i - 2);
                    }
                    rhs[i] = r;
                }
            }
            // LDL' of the five bands
            for (int i = 0; i < n; i++) {
                double d = d0[i];
                if (i >= 1) {
                    d -= l1[i - 1] * l1[i - 1] * d0[i - 1];
                }
                if (i >= 2) {
                    d -= l2[i - 2] * l2[i - 2] * d0[i - 2];
                }
                if (d < 1e-13) {
                    d = 1e-13;
                }
                double e1 = d1[i];
                if (i >= 1) {
                    e1 -= l1[i - 1] * d0[i - 1] * l2[i - 1];
                }
                d0[i] = d;
                l1[i] = e1 / d;
                l2[i] = d2[i] / d;
            }
            for (int i = 0; i < n; i++) {
                double v = rhs[i];
                if (i >= 1) {
                    v -= l1[i - 1] * rhs[i - 1];
                }
                if (i >= 2) {
                    v -= l2[i - 2] * rhs[i - 2];
                }
                rhs[i] = v;
            }
            for (int i = 0; i < n; i++) {
                rhs[i] /= d0[i];
            }
            for (int i = n - 1; i >= 0; i--) {
                double v = rhs[i];
                if (i + 1 < n) {
                    v -= l1[i] * rhs[i + 1];
                }
                if (i + 2 < n) {
                    v -= l2[i] * rhs[i + 2];
                }
                rhs[i] = v;
            }
            for (int i = 0; i < n; i++) {
                sol[i] = i < held ? y[i] : rhs[i];
            }
        }

        /** Returns how many rounds it took; 1000 and more by the slow sure way; negative when it did not settle. */
        int lie(double[] y, double[] lo, double[] hi, int n, int held, double w, double[] q, double eps, byte[] act) {
            this.n = n;
            this.held = held;
            this.eps = eps;
            this.y = y;
            this.lo = lo;
            this.hi = hi;
            this.act = act;
            if (d0.length < n) {
                int size = n + 64;
                d0 = new double[size];
                d1 = new double[size];
                d2 = new double[size];
                l1 = new double[size];
                l2 = new double[size];
                rhs = new double[size];
                f = new double[size];
                sol = new double[size];
                best = new double[size];
            }
            // the pull on each value: its weight, and D'q
            for (int i = 0; i < n; i++) {
                double t = w;
                if (q != null) {
                    if (i >= 1 && i <= n - 2) {
                        t -= 2 * q[i];
                    }
                    if (i + 1 <= n - 2) {
                        t += q[i + 1];
                    }
                    if (i - 1 >= 1) {
                        t += q[i - 1];
                    }
                }
                f[i] = t;
            }
            for (int i = 0; i < held; i++) {
                act[i] = 3;
            }
            // (a value remembered as lying on a bound that is no longer there, a roof it has come out from under, is free)
            for (int i = held; i < n; i++) {
                if (act[i] == 2 && hi[i] == INF || act[i] == 1 && lo[i] == -INF) {
                    act[i] = 0;
                }
            }
            boolean haveBest = false;
            double bestBad = INF;
            HashMap<Integer, Integer> seen = null;
            for (int rounds = 1; rounds <= 400; rounds++) {
                solve();
                // which must change: a free one past a bound goes onto it, one on a bound that is pulled off it goes free
                int changed = 0, hash = 0;
                double bad = 0;
                for (int i = held; i < n; i++) {
                    int want = act[i];
                    if (act[i] == 0) {
                        if (sol[i] < lo[i] - 1e-10) {
                            want = 1;
                            bad += lo[i] - sol[i];
                        } else if (sol[i] > hi[i] + 1e-10) {
                            want = 2;
                            bad += sol[i] - hi[i];
                        }
                    } else {
                        double lam = ay(sol, i) + f[i];
                        if (act[i] == 1 && lam < -1e-13) {
                            want = hi[i] - lo[i] < 1e-9 ? 1 : 0;
                        } else if (act[i] == 2 && lam > 1e-13) {
                            want = hi[i] - lo[i] < 1e-9 ? 2 : 0;
                        }
                    }
                    if (want != act[i]) {
                        changed++;
                    }
                    act[i] = (byte) want;
                    hash = hash * 31 + want + 1;
                }
                if (changed == 0) {
                    System.arraycopy(sol, held, y, held, n - held);
                    return rounds;
                }
                if (bad < bestBad) {
                    bestBad = bad;
                    System.arraycopy(sol, 0, best, 0, n);
                    haveBest = true;
                }
                if (seen == null) {
                    seen = new HashMap<>();
                }
                int times = seen.merge(hash, 1, Integer::sum);
                if (times >= 2 || rounds >= 80) {
                    break;
                }
            }
            // the slow sure way: from a lie inside the bounds, toward each answer only as far as the first bound in the way
            double[] from = haveBest ? best : sol;
            for (int i = held; i < n; i++) {
                y[i] = Math.min(hi[i], Math.max(lo[i], from[i]));
                act[i] = (byte) (y[i] <= lo[i] + 1e-12 ? 1 : y[i] >= hi[i] - 1e-12 ? 2 : 0);
            }
            for (int it = 0; it < 8 * n + 50; it++) {
                solve();
                double alpha = 1;
                int block = -1, side = 0;
                for (int i = held; i < n; i++) {
                    if (act[i] != 0) {
                        continue;
                    }
                    double step = sol[i] - y[i];
                    if (sol[i] < lo[i] - 1e-12 && step < 0) {
                        double t = (lo[i] - y[i]) / step;
                        if (t < alpha) {
                            alpha = t;
                            block = i;
                            side = 1;
                        }
                    } else if (sol[i] > hi[i] + 1e-12 && step > 0) {
                        double t = (hi[i] - y[i]) / step;
                        if (t < alpha) {
                            alpha = t;
                            block = i;
                            side = 2;
                        }
                    }
                }
                alpha = Math.max(0, alpha);
                for (int i = held; i < n; i++) {
                    if (act[i] == 0) {
                        y[i] += alpha * (sol[i] - y[i]);
                    }
                }
                if (block >= 0) {
                    act[block] = (byte) side;
                    y[block] = side == 1 ? lo[block] : hi[block];
                    continue;
                }
                double worst = 0;
                int wi = -1;
                for (int i = held; i < n; i++) {
                    if (act[i] == 0 || hi[i] - lo[i] < 1e-9) {
                        continue;
                    }
                    double lam = ay(y, i) + f[i];
                    if (act[i] == 1 && -lam > worst) {
                        worst = -lam;
                        wi = i;
                    } else if (act[i] == 2 && lam > worst) {
                        worst = lam;
                        wi = i;
                    }
                }
                if (wi < 0 || worst < 1e-12) {
                    return 1000 + it;
                }
                act[wi] = 0;
            }
            return -1;
        }
    }
}
