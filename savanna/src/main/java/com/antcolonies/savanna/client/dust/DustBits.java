package com.antcolonies.savanna.client.dust;

import org.joml.Vector3f;

import net.minecraft.util.Mth;

/**
 * Every bit of dust in the air near a player, as plain numbers: where it is, how it moves, its picture and colour, and the card it is
 * drawn as. The motion and the looks are those of Neon's approved dust page ({@code references/deadwood_flats/neon_dust_drifts.html},
 * option F), seconds and blocks as there. It knows no Minecraft drawing, so that the same numbers are looked at offline
 * ({@code BlowingDustTest}, {@code tools/block_shot.js}); {@link DustClouds} draws them in the game, {@link BlowingDust} lets them fly. Those a
 * {@link DustDevil} whirls round go by its wind instead.
 */
final class DustBits {
    /** No more than this many at once, whatever blows. */
    static final int MOST = 2000;
    /** So many of them are kept for feet, so that a step raises its puff in the fullest gust too. */
    static final int FOR_FEET = 60;
    /** The pictures by number: a streamer's two, a banner's two, fine grains, crumbs, grit, a foot's puffs, a tumbleweed's straw and twigs, and a dust devil's specks, bright bands and its funnel's sheath; the sun specks of a mopane grove and the steam off red clay ({@link GroveAir}). */
    static final String[] PICTURES = {"drift_0", "drift_1", "drift_2", "drift_3", "pellet_0", "pellet_1", "pellet_2", "pellet_3", "grit_0", "puff_0", "puff_1", "puff_2",
        "debris_0", "debris_1", "debris_4", "puff_3", "arc_0", "arc_1", "sheath",
        "mopane_sun_mote_0", "mopane_sun_mote_1", "red_earth_steam_0", "red_earth_steam_1"};
    static final int STREAM = 0, BANNER = 2, GRAIN = 4, CRUMB = 6, GRIT = 8, PUFF = 9, STRAW = 12, SILVER_STRAW = 13, TWIG = 14, SPECKS = 15, BAND = 16, SHEATH = 18, MOTE = 19, STEAM = 21;
    /**
     * How it goes: a ribbon lies along its way (else it faces the eye), keeps close over the ground, or hops over it. A sun speck or a wisp of steam floats: it asks nothing of
     * the ground, keeps the light it came with and swings ({@code over} blocks a second, {@code spin} times a second in radians, {@code roll} where it began); a speck twinkles, a wisp is taller than wide.
     */
    static final int RIBBON = 1, HUG = 2, HOP = 4, FLOAT = 8, TWINKLE = 16, TALL = 32;
    /** A wall of ground this much higher stops a hopping grain, and this much a ribbon (which climbs a block). */
    private static final double GRAIN_WALL = 0.7, RIBBON_WALL = 1.4;
    /** Nearer to the eye than this it has faded away, so that no ribbon fills the screen. */
    private static final double EYE_FROM = 0.5, EYE_TO = 1.8;

    final double[] x = new double[MOST], y = new double[MOST], z = new double[MOST];
    final double[] oldX = new double[MOST], oldY = new double[MOST], oldZ = new double[MOST];
    final float[] vx = new float[MOST], vy = new float[MOST], vz = new float[MOST], age = new float[MOST], life = new float[MOST];
    final float[] size0 = new float[MOST], size1 = new float[MOST], alpha = new float[MOST], roll = new float[MOST], spin = new float[MOST];
    final float[] falls = new float[MOST], over = new float[MOST];
    final int[] colour = new int[MOST], light = new int[MOST];
    final byte[] picture = new byte[MOST], way = new byte[MOST];
    /** The dust devil that has hold of it, if one has. */
    final DustDevil[] devil = new DustDevil[MOST];
    /** So many are kept for the dust devils near, so that a full gust does not leave them bare. */
    int forDevils;
    private int n;
    private float step = 0.05F;

    int count() {
        return n;
    }

    /** A picture's name among Minecraft's particle pictures. */
    static String file(int picture) {
        return picture < MOTE ? "drylands_dust_" + PICTURES[picture] : PICTURES[picture];
    }

    /** How many of them have one of these pictures. */
    int countOf(int first, int last) {
        int found = 0;
        for (int i = 0; i < n; i++) {
            found += picture[i] >= first && picture[i] <= last ? 1 : 0;
        }
        return found;
    }

    void clear() {
        n = 0;
        java.util.Arrays.fill(devil, null);
    }

    /** A new bit, at rest and without looks yet, or -1 if the air is full. */
    int add(double px, double py, double pz) {
        return n >= MOST - FOR_FEET - forDevils ? -1 : addTo(px, py, pz);
    }

    /** The same for one of a dust devil's, which whirls it round from now on. */
    int addWhirling(DustDevil by, double px, double py, double pz) {
        int i = n >= MOST - FOR_FEET ? -1 : addTo(px, py, pz);
        if (i >= 0) {
            devil[i] = by;
        }
        return i;
    }

    /** The same for a foot's or a tumbleweed's. */
    int addTo(double px, double py, double pz) {
        if (n == MOST) {
            return -1;
        }
        int i = n++;
        x[i] = oldX[i] = px;
        y[i] = oldY[i] = py;
        z[i] = oldZ[i] = pz;
        age[i] = 0;
        roll[i] = spin[i] = falls[i] = 0;
        over[i] = 0.16F;
        way[i] = 0;
        devil[i] = null;
        return i;
    }

    /** How it flies: blocks a second, and how long it lives (seconds). */
    void go(int b, double toX, double toY, double toZ, double lives) {
        vx[b] = (float) toX;
        vy[b] = (float) toY;
        vz[b] = (float) toZ;
        life[b] = (float) lives;
    }

    /** What it looks like: its picture and colour, how big it is at first and at last, how thick, and the light on it. */
    void look(int b, int pictured, int coloured, float from, float to, double thick, int lit) {
        picture[b] = (byte) pictured;
        colour[b] = coloured;
        size0[b] = from;
        size1[b] = to;
        alpha[b] = (float) thick;
        light[b] = lit;
    }

    /** All of them {@code dt} seconds on, over this ground. */
    void step(float dt, DustGround ground) {
        step = dt;
        double near = 1 - Math.exp(-6.5 * dt);
        for (int i = n - 1; i >= 0; i--) {
            age[i] += dt;
            oldX[i] = x[i];
            oldY[i] = y[i];
            oldZ[i] = z[i];
            if (devil[i] != null) {
                if (age[i] >= life[i]) {
                    remove(i);
                } else {
                    devil[i].whirl(this, i, dt);
                    roll[i] += spin[i] * dt;
                }
                continue;
            }
            if ((way[i] & FLOAT) != 0) {
                if (age[i] >= life[i]) {
                    remove(i);
                    continue;
                }
                double swing = age[i] * spin[i] + roll[i];
                x[i] += (vx[i] + Math.sin(swing) * over[i]) * dt;
                y[i] += (vy[i] + Math.cos(swing * 0.7) * falls[i]) * dt;
                z[i] += (vz[i] + Math.sin(swing * 0.6) * over[i]) * dt;
                continue;
            }
            vy[i] -= falls[i] * dt;
            x[i] += vx[i] * dt;
            y[i] += vy[i] * dt;
            z[i] += vz[i] * dt;
            DustGround.Column c = ground.at(Mth.floor(x[i]), Mth.floor(z[i]));
            boolean hops = (way[i] & HOP) != 0;
            if (age[i] >= life[i] || !c.known() || c.top - oldY[i] > (hops ? GRAIN_WALL : RIBBON_WALL)) {
                remove(i);
                continue;
            }
            light[i] = c.light;
            if (!c.dusty && !c.open) {
                age[i] += dt; // (off the bare ground it settles twice as soon)
            }
            if ((way[i] & HUG) != 0) {
                y[i] += (c.top + over[i] - y[i]) * near;
            } else if (hops && y[i] < c.top + 0.06) {
                y[i] = c.top + 0.06;
                vy[i] = Math.abs(vy[i]) * 0.48F + 0.35F;
            } else if (y[i] < c.top + 0.05) {
                y[i] = c.top + 0.05;
                vy[i] = Math.max(0, vy[i]);
            }
            roll[i] += spin[i] * dt;
        }
    }

    void remove(int i) {
        int last = --n;
        devil[i] = devil[last];
        devil[last] = null;
        if (i == last) {
            return;
        }
        x[i] = x[last];
        y[i] = y[last];
        z[i] = z[last];
        oldX[i] = oldX[last];
        oldY[i] = oldY[last];
        oldZ[i] = oldZ[last];
        vx[i] = vx[last];
        vy[i] = vy[last];
        vz[i] = vz[last];
        age[i] = age[last];
        life[i] = life[last];
        size0[i] = size0[last];
        size1[i] = size1[last];
        alpha[i] = alpha[last];
        roll[i] = roll[last];
        spin[i] = spin[last];
        falls[i] = falls[last];
        over[i] = over[last];
        colour[i] = colour[last];
        light[i] = light[last];
        picture[i] = picture[last];
        way[i] = way[last];
    }

    /**
     * The card a bit is drawn as, {@code partial} of a step on: its corners from the eye into {@code out} (x, y, z of the picture's lower
     * left, lower right, upper right and upper left); how thick it is there, 0 to 1 (0: not to be drawn). {@code right} and {@code up}:
     * the eye's own.
     */
    float card(int i, float partial, double eyeX, double eyeY, double eyeZ, Vector3f right, Vector3f up, float[] out) {
        float px = (float) (Mth.lerp(partial, oldX[i], x[i]) - eyeX), py = (float) (Mth.lerp(partial, oldY[i], y[i]) - eyeY), pz = (float) (Mth.lerp(partial, oldZ[i], z[i]) - eyeZ);
        float t = Mth.clamp((age[i] - (1 - partial) * step) / life[i], 0, 1);
        boolean whirled = devil[i] != null; // (that page's dust comes and goes a little sooner)
        float thick = (float) (alpha[i] * smooth(0, whirled ? 0.12 : 0.16, t) * (1 - smooth(whirled ? 0.58 : 0.55, 1, t)) * smooth(EYE_FROM, EYE_TO, Math.sqrt(px * px + py * py + pz * pz)));
        if (thick < 0.012F) {
            return 0;
        }
        float size = Mth.lerp(t, size0[i], size1[i]) * 0.5F, rx, ry, rz, ux, uy, uz;
        if ((way[i] & RIBBON) != 0) { // along its way, tilted so that it shows from the ground and from above
            float v = Math.max(1.0E-4F, (float) Math.hypot(vx[i], vz[i])), fx = vx[i] / v, fz = vz[i] / v;
            rx = fx * size * 2.25F;
            ry = 0;
            rz = fz * size * 2.25F;
            ux = -fz * size * 0.48F;
            uy = size * 0.54F;
            uz = fx * size * 0.48F;
        } else if ((way[i] & FLOAT) != 0) {
            float tall = size;
            if ((way[i] & TALL) != 0) {
                tall *= 1.35F;
            } else if ((way[i] & TWINKLE) != 0) {
                thick *= 0.55F + 0.45F * Mth.sin((age[i] - (1 - partial) * step) * 1.8F + roll[i]);
            }
            rx = right.x * size;
            ry = right.y * size;
            rz = right.z * size;
            ux = up.x * tall;
            uy = up.y * tall;
            uz = up.z * tall;
        } else {
            float turned = roll[i] - (1 - partial) * step * spin[i], c = Mth.cos(turned) * size, s = Mth.sin(turned) * size;
            rx = right.x * c + up.x * s;
            ry = right.y * c + up.y * s;
            rz = right.z * c + up.z * s;
            ux = up.x * c - right.x * s;
            uy = up.y * c - right.y * s;
            uz = up.z * c - right.z * s;
        }
        corner(out, 0, px - rx - ux, py - ry - uy, pz - rz - uz);
        corner(out, 3, px + rx - ux, py + ry - uy, pz + rz - uz);
        corner(out, 6, px + rx + ux, py + ry + uy, pz + rz + uz);
        corner(out, 9, px - rx + ux, py - ry + uy, pz - rz + uz);
        return thick;
    }

    private static void corner(float[] out, int at, float cx, float cy, float cz) {
        out[at] = cx;
        out[at + 1] = cy;
        out[at + 2] = cz;
    }

    static double smooth(double from, double to, double v) {
        double t = Mth.clamp((v - from) / (to - from), 0, 1);
        return t * t * (3 - 2 * t);
    }
}
