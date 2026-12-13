package com.antcolonies.savanna.client.dust;

import java.util.Random;

import com.antcolonies.savanna.client.PlantWind;
import com.antcolonies.savanna.weather.DevilWind;

import net.minecraft.util.Mth;

/**
 * What is drawn of one dust devil, as plain numbers: its funnel of two sheaths spinning against each other, built up tier by tier from the ground, and
 * the dust it whirls up ({@link DustBits}). All of it by the code of Neon's approved page ({@code references/deadwood_flats/neon_wind_effects.html},
 * {@code rebuildDustDevilCoreMesh} and {@code stepSimulation}); Neon's exported model stays unused, as a model's clip cannot fade a ring. It knows no Minecraft drawing, so that
 * the same numbers are looked at offline ({@code DustDevilTest}); {@link DustDevils} keeps one for each on the screen.
 */
final class DustDevil implements PlantWind {
    /** The flats' colours on the page: its earthy skirt, its body, its sunlit crown. */
    static final float[] SKIRT = {0.64F, 0.48F, 0.31F}, CORE = {0.80F, 0.66F, 0.47F}, CROWN = {0.92F, 0.84F, 0.70F};
    /** Farther off than this its dust is drawn with half as many bits, each bigger. */
    static final double COARSE = 22;
    private static final float COARSER = 1.35F;
    private static final int SIDES = 10, TIERS = 7;
    /** The page's sun, for the light on the funnel's faces. */
    private static final float SUN_X = 0.46F, SUN_Y = 0.81F, SUN_Z = 0.36F;

    /** Takes a face of the funnel: its corners from the eye as {@link DustBits#card} gives them, its colour and how thick it is, 0 to 1. */
    interface Faces {
        void face(float[] corners, float red, float green, float blue, float thick);
    }

    double x, y, z, oldX, oldY, oldZ, vx, vz, oldVx, oldVz, phase, oldPhase, age, oldAge, life;
    double size = 1, mass = DevilWind.MASS, height = DevilWind.TALL;
    int light;
    private double due;
    /** The air its dust flies in and how much of that is wanted now, for the straws it tears loose; one a tick at most. */
    private DustBits air;
    private double wanted;
    private Random random;
    private boolean torn;

    DustDevil(double x, double y, double z, double size, double age) {
        this.x = oldX = x;
        this.y = oldY = y;
        this.z = oldZ = z;
        this.age = oldAge = age;
        this.size = size;
        mass = DevilWind.mass(size);
        height = DevilWind.height(size);
    }

    double build() {
        return DevilWind.build(age);
    }

    double fade() {
        return DevilWind.fade(age, life);
    }

    /** A tick on: where it is now, how old it is and how long it lives, in seconds. */
    void tick(float dt, double toX, double toY, double toZ, double nowAge, double nowLife) {
        oldX = x;
        oldY = y;
        oldZ = z;
        oldVx = vx;
        oldVz = vz;
        oldPhase = phase;
        oldAge = age;
        double soft = 1 - Math.exp(-3 * dt); // (its lean follows its way softly: places come from the server in little jerks)
        vx += ((toX - x) / dt - vx) * soft;
        vz += ((toZ - z) / dt - vz) * soft;
        x = toX;
        y = toY;
        z = toZ;
        age = nowAge;
        life = nowLife;
        phase += dt * DevilWind.spin(age);
    }

    /** How wide the dust whirls at a height (0 its foot, 1 its top), in blocks: {@code foot} is how wide it is at the ground. */
    private double wide(double ht, double foot) {
        return (ht < 0.14 ? Mth.lerp(ht / 0.14, foot, 0.48) : Mth.lerp(Math.pow((ht - 0.14) / 0.86, 1.25), 0.48, 1.85)) * Math.sqrt(mass);
    }

    // ---------------------------------------------------------------- its dust

    /** How many bits it wants in the air at its thickest. */
    int most(boolean coarse) {
        return (int) (297 * mass * (coarse ? 0.5 : 1));
    }

    /** New dust for a tick; {@code amount}: how much of it is wanted, 0 to 1; {@code coarse}: from far off. */
    void dust(float dt, DustBits bits, Random random, double amount, boolean coarse) {
        double build = build(), fade = fade();
        air = bits;
        wanted = amount;
        this.random = random;
        torn = false;
        due += dt * (48 + 275 * Math.pow(build, 1.2)) * mass * fade * amount * (coarse ? 0.5 : 1);
        float big = coarse ? COARSER : 1;
        for (; due >= 1; due--) {
            double kind = random.nextDouble();
            if (kind < (build < 0.35 ? 0.72 : 0.34)) {
                foot(bits, random, build, fade, big);
            } else if (kind < 0.86) {
                cloud(bits, random, build, fade, big);
            } else {
                scrap(bits, random, build, fade, kind < 0.93, big);
            }
        }
    }

    /** The boiling collar round its foot, a low eddy at first. */
    private void foot(DustBits bits, Random random, double build, double fade, float big) {
        double a = random.nextDouble() * 6.28, r = Mth.lerp(build, 0.55, 0.35) + random.nextDouble() * Mth.lerp(build, 0.55, 1.05), spin = Mth.lerp(build, 1.8, 4.1);
        int b = bits.addWhirling(this, x + Math.cos(a) * r * size, y + 0.10 + random.nextDouble() * Mth.lerp(build, 0.35, 0.78), z + Math.sin(a) * r * size);
        if (b < 0) {
            return;
        }
        bits.go(b, -Math.sin(a) * spin + Math.cos(a) * 0.9 + vx * 0.45, Mth.lerp(build, 0.4, 1.5) + random.nextDouble() * 0.9, Math.cos(a) * spin + Math.sin(a) * 0.9 + vz * 0.45,
                0.58 + random.nextDouble() * 0.42);
        bits.look(b, DustBits.PUFF + (random.nextDouble() < 0.7 ? 1 : 0), rgb(random.nextDouble() < 0.6 ? SKIRT : CORE), (float) Mth.lerp(build, 0.34, 0.64) * big, (float) Mth.lerp(build, 0.68, 1.34) * big,
                Mth.lerp(build, 0.45, 0.86) * fade, light);
        bits.spin[b] = (float) Mth.lerp(build, 3.0, 5.8);
        bits.roll[b] = random.nextFloat() * 6.28F;
        bits.falls[b] = -0.15F;
    }

    /** A cloud of the funnel, or a bright band whipping round it; no higher than it has grown. */
    private void cloud(DustBits bits, Random random, double build, double fade, float big) {
        double ht = Math.pow(random.nextDouble(), 1.12) * Math.max(0.18, build), r = wide(ht, 0.9) * Mth.lerp(build, 0.6, 1.0);
        double a = phase * (1.25 - ht * 0.42) + ht * 7.8 + (random.nextDouble() - 0.5) * 1.5, round = Mth.lerp(build, 2.6, 4.8) - ht * 1.6;
        int b = bits.addWhirling(this, x + leanX(ht, vx, phase, 1) + Math.cos(a) * r, y + 0.25 + ht * height, z + leanZ(ht, vz, phase, 1) + Math.sin(a) * r);
        if (b < 0) {
            return;
        }
        boolean band = random.nextDouble() < 0.24;
        bits.go(b, -Math.sin(a) * round + vx * 0.5, Mth.lerp(build, 1.3, 2.5) + ht * 1.2, Math.cos(a) * round + vz * 0.5, 0.68 + random.nextDouble() * 0.55);
        bits.look(b, band ? DustBits.BAND + random.nextInt(2) : DustBits.PUFF + (ht > 0.7 ? 2 : random.nextDouble() < 0.55 ? 0 : 1), rgb(ht < 0.25 ? SKIRT : ht > 0.65 ? CROWN : CORE),
                (float) (band ? Mth.lerp(ht, 0.70, 1.45) : Mth.lerp(ht, 0.52, 1.38)) * big, (float) (band ? Mth.lerp(ht, 1.10, 1.95) : Mth.lerp(ht, 0.88, 2.05)) * big,
                (band ? 0.62 : 0.72) * build * fade * (1 - ht * 0.26), light);
        bits.spin[b] = (float) (4.0 - ht * 1.4);
        bits.roll[b] = random.nextFloat() * 6.28F;
        bits.falls[b] = -0.3F;
    }

    /** Specks of grit, or straw and silver curls of bark, flung round and up. */
    private void scrap(DustBits bits, Random random, double build, double fade, boolean grit, float big) {
        double ht = random.nextDouble() * (grit ? 0.75 * Math.max(0.2, build) : 0.72 * Math.max(0.15, build)), r = grit ? Mth.lerp(ht, 0.7, 2.2) : Mth.lerp(ht, 0.55, 1.65);
        double a = random.nextDouble() * 6.28, round = grit ? Mth.lerp(build, 2.8, 5.8) : Mth.lerp(build, 2.4, 5.2);
        int b = bits.addWhirling(this, x + Math.cos(a) * r * size, y + (grit ? 0.25 + ht * height : 0.2 + ht * height * 0.85), z + Math.sin(a) * r * size);
        if (b < 0) {
            return;
        }
        bits.go(b, -Math.sin(a) * round, Mth.lerp(build, 1.2, grit ? 2.2 : 2.8) + random.nextDouble() * 1.4, Math.cos(a) * round,
                grit ? 0.72 + random.nextDouble() * 0.4 : 1.0 + random.nextDouble() * 0.6);
        if (grit) {
            bits.look(b, DustBits.SPECKS, rgb(SKIRT), 0.34F * big, 0.28F * big, 0.85 * build * fade, light);
        } else {
            bits.look(b, random.nextDouble() < 0.35 ? DustBits.SILVER_STRAW : DustBits.STRAW, 0xFFFFFF, 0.23F, 0.20F, 0.96 * fade, light);
        }
        bits.spin[b] = grit ? 9 : 10;
        bits.roll[b] = random.nextFloat() * 6.28F;
        bits.falls[b] = grit ? 0.5F : 0.6F;
    }

    // ---------------------------------------------------------------- what it does to the plants ({@link com.antcolonies.savanna.client.LilySway})

    @Override
    public double windX() {
        return x;
    }

    @Override
    public double windY() {
        return y;
    }

    @Override
    public double windZ() {
        return z;
    }

    @Override
    public double bendsWithin() {
        return DevilWind.strength(age, life, size) > 0.05 ? DevilWind.bendsWithin(age) : 0;
    }

    @Override
    public double[] bend(double atX, double atZ) {
        return DevilWind.bend(atX - x, atZ - z, atX, atZ, age, life, size);
    }

    /** Near its middle, once it is half built up: by the page five a second from each tuft, here no more than one a tick of all of them (thick grass would fill the air). */
    @Override
    public void mayTear(double atX, double atY, double atZ) {
        double dx = atX - x, dz = atZ - z, dist = Math.hypot(dx, dz), build = build();
        if (air == null || torn || build <= 0.5 || dist < 0.05 || Math.pow(1 - Math.min(1, dist / DevilWind.bendsWithin(age)), 1.25) <= 0.38
                || random.nextDouble() >= 0.05 * 5 * build * fade() * wanted) {
            return;
        }
        torn = true;
        int b = air.addWhirling(this, atX, atY, atZ);
        if (b >= 0) {
            air.go(b, -dz / dist * 2.6, 1.6, dx / dist * 2.6, 0.9);
            air.look(b, DustBits.STRAW, 0xFFFFFF, 0.18F, 0.15F, 0.9, light);
            air.spin[b] = 8;
            air.roll[b] = random.nextFloat() * 6.28F;
            air.falls[b] = 1.1F;
        }
    }

    /** One of its bits {@code dt} seconds on: carried round it, and drawn to as wide as the funnel is at that height. */
    void whirl(DustBits bits, int i, float dt) {
        float step = dt / 3; // (the page's drag is for its sixtieths of a second)
        for (int n = 0; n < 3; n++) {
            bits.vy[i] -= bits.falls[i] * step;
            double dx = bits.x[i] - x, dz = bits.z[i] - z, dist = Math.hypot(dx, dz) + 0.01, pull = (wide(Mth.clamp((bits.y[i] - y) / height, 0, 1), 0.95) - dist) * 3.0;
            bits.vx[i] = (float) ((bits.vx[i] + (-dz / dist * 5.6 + dx / dist * pull) * step) * 0.955);
            bits.vz[i] = (float) ((bits.vz[i] + (dx / dist * 5.6 + dz / dist * pull) * step) * 0.955);
            bits.x[i] += bits.vx[i] * step;
            bits.y[i] += bits.vy[i] * step;
            bits.z[i] += bits.vz[i] * step;
        }
        bits.y[i] = Math.max(bits.y[i], y + 0.05);
        bits.light[i] = light;
    }

    // ---------------------------------------------------------------- its funnel

    /** How far its middle leans at a height, the way it goes and swaying ({@code sway}: how much of that). */
    private static double leanX(double ht, double vx, double phase, double sway) {
        return vx * ht * 0.42 + Math.sin(phase * 0.34 + ht * 2.5) * 0.34 * ht * sway;
    }

    private static double leanZ(double ht, double vz, double phase, double sway) {
        return vz * ht * 0.42 + Math.cos(phase * 0.30 + ht * 2.2) * 0.34 * ht * sway;
    }

    /** Its faces as the page draws them, {@code partial} of a tick on: the inner sheath, then the outer one spinning the other way, each tier by itself as it rises or goes. */
    void funnel(float partial, double eyeX, double eyeY, double eyeZ, Faces out) {
        double now = Mth.lerp(partial, oldAge, age), build = DevilWind.build(now), fade = DevilWind.fade(now, life);
        if (build <= 0.14 || fade <= 0.04) {
            return;
        }
        double px = Mth.lerp(partial, oldX, x) - eyeX, py = Mth.lerp(partial, oldY, y) - eyeY, pz = Mth.lerp(partial, oldZ, z) - eyeZ;
        double gvx = Mth.lerp(partial, oldVx, vx), gvz = Mth.lerp(partial, oldVz, vz), turned = Mth.lerp(partial, oldPhase, phase), thick = Math.sqrt(mass);
        for (int sheath = 0; sheath < 2; sheath++) {
            boolean inner = sheath == 0;
            float[] low = inner ? SKIRT : CORE, high = inner ? CORE : CROWN;
            for (int tier = 0; tier < TIERS; tier++) {
                double start = (double) tier / TIERS * 0.68, rise = DustBits.smooth(start, start + 0.32, build);
                // dying, its foot goes first
                double left = fade < 0.99 ? DustBits.smooth(0, 0.45, fade - (1 - (double) tier / TIERS) * 0.25) : 1;
                double t0 = (double) tier / TIERS, t1 = (tier + 1.0) / TIERS, mid = (t0 + t1) / 2;
                float alpha = (float) ((inner ? 0.64 : 0.42) * fade * rise * left * DustBits.smooth(0, 0.08, mid) * (1 - DustBits.smooth(0.76, 1, mid)));
                if (rise <= 0.02 || left <= 0.02 || alpha < 0.004F) {
                    continue;
                }
                double up = height * 0.94 * Mth.lerp(rise, 0.28, 1), y0 = py + 0.12 + t0 * up, y1 = py + 0.12 + t1 * up;
                double wide = (inner ? 0.64 : 1.02) * thick * Mth.lerp(rise, 0.55, 1), r0 = profile(t0) * wide, r1 = profile(t1) * wide;
                double x0 = px + leanX(t0, gvx, turned, rise), z0 = pz + leanZ(t0, gvz, turned, rise), x1 = px + leanX(t1, gvx, turned, rise), z1 = pz + leanZ(t1, gvz, turned, rise);
                double spun = turned * (inner ? 1.45 : -1.05), a0 = spun + t0 * 3.8, a1 = spun + t1 * 3.8;
                float red = (float) Mth.lerp(mid, low[0], high[0]), green = (float) Mth.lerp(mid, low[1], high[1]), blue = (float) Mth.lerp(mid, low[2], high[2]);
                for (int s = 0; s < SIDES; s++) {
                    double from = s * Math.PI * 2 / SIDES, to = (s + 1) * Math.PI * 2 / SIDES;
                    double[] p = {x0 + Math.cos(a0 + from) * r0, z0 + Math.sin(a0 + from) * r0, x0 + Math.cos(a0 + to) * r0, z0 + Math.sin(a0 + to) * r0,
                            x1 + Math.cos(a1 + to) * r1, z1 + Math.sin(a1 + to) * r1, x1 + Math.cos(a1 + from) * r1, z1 + Math.sin(a1 + from) * r1};
                    double way = a0 + (from + to) / 2;
                    float lit = sun((float) Math.cos(way), 0.25F, (float) Math.sin(way)), dim = sun((float) -Math.cos(way), 0.15F, (float) -Math.sin(way));
                    // its outside, and its darker inside over it: both show through, as on the page
                    put(out, p[0], y0, p[1], p[2], y0, p[3], p[4], y1, p[5], p[6], y1, p[7], red * lit, green * lit, blue * lit, alpha);
                    put(out, p[2], y0, p[3], p[0], y0, p[1], p[6], y1, p[7], p[4], y1, p[5], red * 0.88F * dim, green * 0.86F * dim, blue * 0.84F * dim, alpha * 0.8F);
                }
            }
        }
    }

    private static double profile(double t) {
        return t < 0.14 ? Mth.lerp(t / 0.14, 0.95, 0.46) : Mth.lerp(Math.pow((t - 0.14) / 0.86, 1.28), 0.46, 1.72);
    }

    /** The page's light on a face looking this way. */
    private static float sun(float nx, float ny, float nz) {
        float l = Mth.sqrt(nx * nx + ny * ny + nz * nz);
        return 0.54F + 0.34F * Math.max((nx * SUN_X + ny * SUN_Y + nz * SUN_Z) / l, 0) + 0.14F * (0.5F + 0.5F * ny / l);
    }

    private final float[] corners = new float[12];

    private void put(Faces out, double... c) {
        for (int i = 0; i < 12; i++) {
            corners[i] = (float) c[i];
        }
        out.face(corners, (float) c[12], (float) c[13], (float) c[14], (float) c[15]);
    }

    /** How far off its far side is, from an eye: dust farther off than that lies behind it. */
    double farSide(double eyeX, double eyeY, double eyeZ) {
        double dy = eyeY - Mth.clamp(eyeY, y, y + height);
        return Math.sqrt(Mth.square(x - eyeX) + dy * dy + Mth.square(z - eyeZ)) + 2.6 * size;
    }

    /** Whether a spot is in the thick of it, so that its dust closes in over an eye there. */
    boolean holds(double atX, double atY, double atZ) {
        return build() * fade() > 0.3 && Math.hypot(atX - x, atZ - z) < 2.2 * size && atY > y - 0.5 && atY < y + height;
    }

    static int rgb(float[] c) {
        return Math.round(c[0] * 255) << 16 | Math.round(c[1] * 255) << 8 | Math.round(c[2] * 255);
    }
}
