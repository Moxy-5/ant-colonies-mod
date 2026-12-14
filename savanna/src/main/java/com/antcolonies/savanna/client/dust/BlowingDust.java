package com.antcolonies.savanna.client.dust;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import com.antcolonies.savanna.weather.TumbleweedEntity;
import com.antcolonies.savanna.worldgen.DrylandsWind;

import net.minecraft.util.Mth;

/**
 * The dust the wind blows over the deadwood flats ({@code docs/plans/drylands-wind.md}, part 2), by the numbers of Neon's approved page
 * (option F): streamers winding along the ground and over its steps, banners off the tops of rocks, trunks, steps and still piles, grains and crumbs hopping
 * between them, fine grit, and a puff behind each step of somebody big. It lies on the land round one eye: as thick as on the page within
 * {@link #FULL} blocks, then thinner, streamers alone to {@link #FAR}. Looks only; the server knows nothing of it.
 */
final class BlowingDust {
    /** How far the page's full thickness reaches, and how far the last streamers. */
    static final double FULL = 16, FAR = 40;
    /** The same for what is too small to see from far: banners, then grains. */
    static final double CREST_FULL = 14, CREST_FAR = 28, GRAIN_FULL = 12, GRAIN_FAR = 22;
    /** Streamers farther off than this are drawn with half as many ribbons, each bigger. */
    static final double COARSE = 12;
    private static final double COARSER = 1.35;
    /** The page's land, in blocks: its streamers came up on so many, its grains on so many. */
    private static final double PAGE_STREAMERS = 480, PAGE_GRAINS = 625;
    /** Seconds between a streamer's ribbons. */
    private static final double GAP = 0.095;
    /** The red thornveld's dust is seen no farther than this (Neon's, {@code docs/handoff/red_thornveld_extras.md}). */
    static final double RED_FAR = 28;
    /** The page's colours of the flats: the dust, its sunny side, its dark grains, the grit. */
    static final int MAIN = rgb(0.89, 0.80, 0.65), HIGH = rgb(0.97, 0.91, 0.80), DARK = rgb(0.74, 0.61, 0.44), GRIT = rgb(0.94, 0.87, 0.72);
    /** The same for the thornveld's red dust: Neon's tint and haze. */
    static final int RED = rgb(0.74, 0.39, 0.24), RED_HIGH = rgb(0.88, 0.59, 0.42), RED_DARK = rgb(0.60, 0.30, 0.18);
    /** A copper tumbleweed's straw: the golden one's, redder. */
    private static final int COPPER = rgb(0.92, 0.60, 0.46);

    /** A streamer's head: what is seen of it are the ribbons it leaves. */
    private static final class Streamer {
        double x, y, z, speed, age, life, phase, weave, next, over;
        boolean red;
    }

    final DustBits bits = new DustBits();
    private final List<Streamer> streamers = new ArrayList<>();
    private final Random random;
    private double streams, crests, grains, grit;
    /** Whether any bare ground was met lately (ticks left): without it the land is only felt for now and then. */
    private int found;

    BlowingDust(Random random) {
        this.random = random;
    }

    void clear() {
        bits.clear();
        streamers.clear();
        found = 0;
    }

    /** Whether bare ground was met lately. */
    boolean met() {
        return found > 0;
    }

    int streamers() {
        return streamers.size();
    }

    /**
     * {@code dt} seconds on, round an eye: the wind's way ({@code wx}, {@code wz}, of length 1) and strength ({@code gust}, 0 to 1), and how much of the
     * dust is wanted ({@code amount}, 0 to 1: the Particles setting, the rain).
     */
    void tick(float dt, DustGround ground, double eyeX, double eyeY, double eyeZ, double wx, double wz, double gust, double amount) {
        bits.step(dt, ground);
        for (int i = bits.count() - 1; i >= 0; i--) { // (red grains a gust has blown on past where red dust is seen)
            if (Mth.square(bits.x[i] - eyeX) + Mth.square(bits.y[i] - eyeY) + Mth.square(bits.z[i] - eyeZ) > RED_FAR * RED_FAR
                    && (bits.colour[i] == RED || bits.colour[i] == RED_HIGH || bits.colour[i] == RED_DARK)) {
                bits.remove(i);
            }
        }
        runStreamers(dt, ground, eyeX, eyeY, eyeZ, wx, wz, gust);
        if (amount <= 0) {
            return;
        }
        if (--found <= 0) {
            for (int i = 0; i < 8; i++) {
                double r = FAR * Math.sqrt(random.nextDouble()), a = random.nextDouble() * Math.PI * 2;
                if (ground.at(Mth.floor(eyeX + r * Math.cos(a)), Mth.floor(eyeZ + r * Math.sin(a))).dusty) {
                    found = 200;
                }
            }
            if (found <= 0) {
                return; // no flats here
            }
        }
        double disc = Math.PI * dt * amount;
        streams += disc * FAR * FAR * (4.5 + 16 * gust) / PAGE_STREAMERS;
        for (; streams >= 1; streams--) {
            streamer(ground, eyeX, eyeY, eyeZ, wx, wz, gust);
        }
        crests += disc * CREST_FAR * CREST_FAR * (0.47 + 1.73 * gust);
        for (; crests >= 1; crests--) {
            crest(ground, eyeX, eyeY, eyeZ, wx, wz, gust);
        }
        grains += disc * GRAIN_FAR * GRAIN_FAR * (48 + 168 * gust) / PAGE_GRAINS;
        for (; grains >= 1; grains--) {
            grain(ground, eyeX, eyeY, eyeZ, wx, wz, gust);
        }
        grit += disc * GRAIN_FAR * GRAIN_FAR * (10 + 55 * gust * gust) / PAGE_GRAINS;
        for (; grit >= 1; grit--) {
            grit(ground, eyeX, eyeY, eyeZ, wx, wz, gust);
        }
    }

    // ---------------------------------------------------------------- a spot for each

    private double spotX, spotZ;

    /** A spot anywhere within {@code far} of the eye, kept the more often the nearer: always within {@code full}, never at {@code far}. */
    private DustGround.Column spot(DustGround ground, double eyeX, double eyeY, double eyeZ, double full, double far, boolean steep, double upwindX, double upwindZ) {
        double r = far * Math.sqrt(random.nextDouble()), a = random.nextDouble() * Math.PI * 2, left = 1 - (r - full) / (far - full);
        double kept = random.nextDouble();
        if (r > full && kept > (steep ? left * left : left)) {
            return null;
        }
        spotX = eyeX + r * Math.cos(a) - upwindX;
        spotZ = eyeZ + r * Math.sin(a) - upwindZ;
        DustGround.Column c = ground.at(Mth.floor(spotX), Mth.floor(spotZ));
        if (!c.known() || Math.abs(c.top - eyeY) > far) {
            return null;
        }
        double off = Math.hypot(r, c.top - eyeY); // (from up in the air the land under it is far too)
        left = 1 - (off - full) / (far - full);
        return off > full && kept > (steep ? left * left : left) ? null : c;
    }

    // ---------------------------------------------------------------- streamers

    private void streamer(DustGround ground, double eyeX, double eyeY, double eyeZ, double wx, double wz, double gust) {
        Streamer s = new Streamer();
        s.speed = (2.8 + 5.6 * gust) * (0.85 + random.nextDouble() * 0.3);
        s.life = 1.6 + random.nextDouble() * 1.4;
        double half = s.speed * s.life / 2; // (it comes up upwind of the spot it is seen at)
        DustGround.Column c = spot(ground, eyeX, eyeY, eyeZ, FULL, FAR, true, wx * half, wz * half);
        if (c == null || !c.dusty) {
            return;
        }
        if (c.red) {
            double far = Math.sqrt(Mth.square(spotX + wx * half - eyeX) + Mth.square(spotZ + wz * half - eyeZ) + Mth.square(c.top - eyeY));
            double kept = Mth.clamp((RED_FAR - far) / (RED_FAR - FULL), 0, 1) / Mth.clamp((FAR - far) / (FAR - FULL), 0.01, 1); // (the flats' thinning has been done)
            if (random.nextDouble() >= kept * kept) {
                return;
            }
            s.red = true;
        }
        s.x = spotX;
        s.z = spotZ;
        s.y = c.top + 0.09 + random.nextDouble() * 0.19;
        s.over = 0.08 + random.nextDouble() * 0.245;
        s.phase = random.nextDouble() * 6.28;
        s.weave = 0.45 + random.nextDouble() * 0.85;
        streamers.add(s);
        found = 200;
    }

    private void runStreamers(float dt, DustGround ground, double eyeX, double eyeY, double eyeZ, double wx, double wz, double gust) {
        double near = 1 - Math.exp(-7.5 * dt);
        for (int i = streamers.size() - 1; i >= 0; i--) {
            Streamer s = streamers.get(i);
            s.age += dt;
            double weave = Math.sin(s.age * 3.4 + s.phase) * s.weave, vx = wx * s.speed - wz * weave, vz = wz * s.speed + wx * weave;
            s.x += vx * dt;
            s.z += vz * dt;
            DustGround.Column c = ground.at(Mth.floor(s.x), Mth.floor(s.z));
            double jump = c.top + s.over - s.y;
            if (s.age >= s.life || !c.known() || jump > 1.4 || jump < -3) { // (it climbs a block and pours off three)
                streamers.set(i, streamers.get(streamers.size() - 1));
                streamers.remove(streamers.size() - 1);
                continue;
            }
            if (!c.dusty && !c.open) {
                s.age += 2 * dt; // (it dies out over grass)
            }
            s.y += jump * near;
            s.next += dt;
            double far = Mth.square(s.x - eyeX) + Mth.square(s.y - eyeY) + Mth.square(s.z - eyeZ);
            if (s.red && Math.max(far, Mth.square(s.x + vx - eyeX) + Mth.square(s.y - eyeY) + Mth.square(s.z + vz - eyeZ)) > RED_FAR * RED_FAR) { // (nor where its ribbon would blow to: about a second on)
                s.age = s.life;
                continue;
            }
            boolean coarse = far > COARSE * COARSE;
            double gap = coarse ? 2 * GAP : GAP;
            if (s.next < gap) {
                continue;
            }
            s.next = Math.min(s.next - gap, gap);
            double t = s.age / s.life, env = DustBits.smooth(0, 0.25, t) * (1 - DustBits.smooth(0.68, 1, t));
            int b = bits.add(s.x, s.y, s.z);
            if (b < 0) {
                continue;
            }
            float big = coarse ? (float) COARSER : 1;
            go(b, vx * 0.72, 0.03 + random.nextDouble() * 0.08, vz * 0.72, 0.85 + random.nextDouble() * 0.55);
            look(b, DustBits.STREAM + (random.nextDouble() < 0.55 ? 0 : 1), random.nextDouble() < 0.35 ? high(s.red) : main(s.red), (0.62F + random.nextFloat() * 0.35F) * big,
                    (1.45F + random.nextFloat() * 0.45F) * big, (0.20 + 0.26 * gust) * env * 0.94, c.light);
            bits.way[b] = DustBits.RIBBON | DustBits.HUG;
            bits.over[b] = (float) s.over;
        }
    }

    // ---------------------------------------------------------------- banners, grains, grit

    /** What the wind tears banners off, and how many a block of it gives of one of the page's springs (two to a rock, one to a trunk or a pile, one to two blocks of a step). */
    enum Crest {
        ROCK(0.5), WOOD(0.25), STEP(0.5), PILE(0.25);

        final double share;

        Crest(double share) {
            this.share = share;
        }
    }

    /** What this column is to the wind: the edge of a rock's top on its far side, a lying trunk, the lip of a step down, a still pile, or nothing. */
    static Crest crestOf(DustGround ground, DustGround.Column c, int x, int z) {
        if (c.stands == DustGround.Stands.WOOD) {
            return Crest.WOOD;
        }
        DustGround.Column lee = ground.at(x + DrylandsWind.LEE.getStepX(), z + DrylandsWind.LEE.getStepZ());
        double drop = lee.known() ? c.top - lee.top : 0;
        if (c.stands == DustGround.Stands.ROCK) {
            return drop >= 0.45 ? Crest.ROCK : null;
        }
        return !c.dusty ? null : drop >= 0.9 && drop <= 3.1 ? Crest.STEP : c.pile >= 2 ? Crest.PILE : null;
    }

    private void crest(DustGround ground, double eyeX, double eyeY, double eyeZ, double wx, double wz, double gust) {
        DustGround.Column c = spot(ground, eyeX, eyeY, eyeZ, CREST_FULL, CREST_FAR, false, 0, 0);
        Crest crest = c == null ? null : crestOf(ground, c, Mth.floor(spotX), Mth.floor(spotZ));
        if (crest == null || random.nextDouble() >= crest.share) {
            return;
        }
        boolean rock = crest == Crest.ROCK, step = crest == Crest.STEP;
        double speed = (2.4 + 4.8 * gust) * (rock ? 1.15 : 0.92), top = c.top;
        int light = c.light;
        boolean red = c.red;
        int b = bits.add(spotX, top + (random.nextDouble() - 0.3) * 0.14, spotZ);
        if (b >= 0) {
            go(b, wx * speed + (random.nextDouble() - 0.5) * 0.4, (step ? -0.18 : 0.24 + random.nextDouble() * 0.28) * (0.6 + 0.6 * gust),
                    wz * speed + (random.nextDouble() - 0.5) * 0.4, 0.95 + random.nextDouble() * 0.75);
            look(b, DustBits.BANNER + (random.nextDouble() < 0.65 ? 0 : 1), rock ? HIGH : main(red), 0.54F, 1.42F, (0.24 + 0.30 * gust) * 0.94 * (rock ? 1.15 : 0.95), light);
            bits.way[b] = (byte) (DustBits.RIBBON | (crest == Crest.PILE ? DustBits.HUG : 0));
            bits.falls[b] = rock ? 0.35F : 0.18F;
        }
        if (random.nextDouble() < 0.65) {
            boolean crumb = random.nextDouble() < 0.48;
            b = bits.add(spotX, top + 0.04, spotZ);
            if (b >= 0) {
                go(b, wx * speed * 1.12 + (random.nextDouble() - 0.5) * 0.85, (step ? 0.3 : 0.68 + random.nextDouble() * 0.85) * (0.5 + 0.6 * gust),
                        wz * speed * 1.12 + (random.nextDouble() - 0.5) * 0.85, 0.95 + random.nextDouble() * 0.55);
                hop(b, crumb, crumb ? 0.14F + random.nextFloat() * 0.09F : 0.15F + random.nextFloat() * 0.08F, 0.13F, crumb ? 6.2F : 4.2F, light, red);
            }
        }
    }

    private void grain(DustGround ground, double eyeX, double eyeY, double eyeZ, double wx, double wz, double gust) {
        DustGround.Column c = spot(ground, eyeX, eyeY, eyeZ, GRAIN_FULL, GRAIN_FAR, false, 0, 0);
        int b = c == null || !c.dusty ? -1 : bits.add(spotX, c.top + 0.06 + random.nextDouble() * 0.32, spotZ);
        if (b < 0) {
            return;
        }
        boolean crumb = random.nextDouble() < 0.38;
        double speed = crumb ? 2.4 + 4.4 * gust : 3.6 + 6.4 * gust, aside = (random.nextDouble() - 0.5) * 0.9;
        go(b, wx * speed - wz * aside, (crumb ? 0.85 + random.nextDouble() * 1.25 : 0.55 + random.nextDouble() * 0.95) * (0.45 + 0.65 * gust), wz * speed + wx * aside,
                crumb ? 0.95 + random.nextDouble() * 0.65 : 0.75 + random.nextDouble() * 0.55);
        hop(b, crumb, crumb ? 0.14F + random.nextFloat() * 0.10F : 0.16F + random.nextFloat() * 0.09F, crumb ? 0.13F : 0.14F, crumb ? 6.6F : 4.4F, c.light, c.red);
    }

    private void grit(DustGround ground, double eyeX, double eyeY, double eyeZ, double wx, double wz, double gust) {
        DustGround.Column c = spot(ground, eyeX, eyeY, eyeZ, GRAIN_FULL, GRAIN_FAR, false, 0, 0);
        int b = c == null || !c.dusty ? -1 : bits.add(spotX, c.top + 0.08 + random.nextDouble() * 0.22, spotZ);
        if (b < 0) {
            return;
        }
        double speed = 4.2 + 6.5 * gust;
        go(b, wx * speed, 0.6 + random.nextDouble() * 0.9, wz * speed, 0.55 + random.nextDouble() * 0.4);
        look(b, DustBits.GRIT, c.red ? RED_HIGH : GRIT, 0.22F, 0.18F, 0.45 + 0.45 * gust, c.light);
        bits.way[b] = DustBits.HOP;
        bits.falls[b] = 3.4F;
        bits.spin[b] = 6;
        bits.roll[b] = random.nextFloat() * 6.28F;
    }

    // ---------------------------------------------------------------- feet

    /** A foot coming down on bare ground: two puffs and three grains, carried off by the wind; {@code big}: how big the one it belongs to is (a player: 1). */
    void foot(DustGround ground, double x, double z, double y, float big, double wx, double wz, double gust) {
        DustGround.Column c = ground.at(Mth.floor(x), Mth.floor(z));
        if (!c.dusty || Math.abs(c.top - y) > 1) {
            return;
        }
        double speed = 1.2 + 2.8 * gust, round = 0.3 * big;
        for (int k = 0; k < 5; k++) {
            boolean grain = k < 3;
            int b = bits.addTo(x + (random.nextDouble() - 0.5) * round, c.top + 0.08, z + (random.nextDouble() - 0.5) * round);
            if (b < 0) {
                return;
            }
            go(b, wx * speed + (random.nextDouble() - 0.5) * 0.9, grain ? 0.9 + random.nextDouble() * 0.9 : 0.45 + random.nextDouble() * 0.45, wz * speed + (random.nextDouble() - 0.5) * 0.9,
                    0.65 + random.nextDouble() * 0.35);
            look(b, grain ? DustBits.GRAIN : DustBits.PUFF + random.nextInt(3), dark(c.red), grain ? 0.16F : 0.24F * big, grain ? 0.13F : 0.62F * big, grain ? 0.95 : 0.55, c.light);
            bits.way[b] = (byte) (grain ? DustBits.HOP : 0);
            bits.falls[b] = grain ? 5.8F : 0.55F;
            bits.spin[b] = (random.nextFloat() - 0.5F) * (grain ? 12 : 3);
            bits.roll[b] = random.nextFloat() * 6.28F;
        }
    }

    // ---------------------------------------------------------------- tumbleweeds

    /** Puffs of dust out of a tumbleweed on bare ground, as Neon's page has them: {@code n} of them, flying {@code fast} blocks a second. */
    void puffs(DustGround ground, double x, double y, double z, int n, double fast) {
        DustGround.Column c = ground.at(Mth.floor(x), Mth.floor(z));
        for (int k = 0; k < n && c.dusty; k++) {
            int b = bits.addTo(x, y, z);
            if (b < 0) {
                return;
            }
            double a = random.nextDouble() * Math.PI * 2, out = fast * (0.5 + random.nextDouble());
            go(b, Math.cos(a) * out, fast * (0.45 + 0.8 * random.nextDouble()), Math.sin(a) * out, 0.6 + random.nextDouble() * 0.35);
            look(b, DustBits.PUFF + random.nextInt(3), dark(c.red), 0.22F, 0.52F, 0.72, c.light);
            bits.falls[b] = 1.2F;
            bits.spin[b] = (random.nextFloat() - 0.5F) * 4;
            bits.roll[b] = random.nextFloat() * 6.28F;
        }
    }

    /** Straw (a copper one's is red, a silver one's is curls of bark) and snapped twigs burst out of a tumbleweed, {@code n} of them. */
    void straw(DustGround ground, double x, double y, double z, int n, TumbleweedEntity.Colour colour) {
        DustGround.Column c = ground.at(Mth.floor(x), Mth.floor(z));
        for (int k = 0; k < n && c.known(); k++) {
            int b = bits.addTo(x, y, z);
            if (b < 0) {
                return;
            }
            double a = random.nextDouble() * Math.PI * 2, out = 1.1 + random.nextDouble() * 2;
            go(b, Math.cos(a) * out, 1.5 + random.nextDouble() * 1.8, Math.sin(a) * out, 0.8 + random.nextDouble() * 0.35);
            look(b, k % 2 == 0 ? DustBits.TWIG : colour == TumbleweedEntity.Colour.SILVER ? DustBits.SILVER_STRAW : DustBits.STRAW, colour == TumbleweedEntity.Colour.COPPER ? COPPER : 0xFFFFFF, 0.22F, 0.15F, 0.95, c.light);
            bits.falls[b] = 5.2F;
            bits.spin[b] = (random.nextFloat() - 0.5F) * 10;
            bits.roll[b] = random.nextFloat() * 6.28F;
        }
    }

    // ----------------------------------------------------------------

    private void go(int b, double vx, double vy, double vz, double life) {
        bits.go(b, vx, vy, vz, life);
    }

    private void look(int b, int picture, int colour, float size0, float size1, double alpha, int light) {
        bits.look(b, picture, colour, size0, size1, alpha, light);
    }

    /** A fine grain or a crumb, hopping. */
    private void hop(int b, boolean crumb, float size0, float size1, float falls, int light, boolean red) {
        double dark = random.nextDouble();
        int picture = crumb ? DustBits.CRUMB + (random.nextDouble() < 0.62 ? 0 : 1) : DustBits.GRAIN + (random.nextDouble() < 0.55 ? 0 : 1);
        look(b, picture, dark < 0.35 ? dark(red) : dark < 0.71 ? main(red) : high(red), size0, size1, 0.96, light);
        bits.way[b] = DustBits.HOP;
        bits.falls[b] = falls;
        bits.spin[b] = (random.nextFloat() - 0.5F) * (crumb ? 14 : 7);
        bits.roll[b] = random.nextFloat() * 6.28F;
    }

    private static int main(boolean red) {
        return red ? RED : MAIN;
    }

    private static int high(boolean red) {
        return red ? RED_HIGH : HIGH;
    }

    private static int dark(boolean red) {
        return red ? RED_DARK : DARK;
    }

    private static int rgb(double r, double g, double b) {
        return (int) Math.round(r * 255) << 16 | (int) Math.round(g * 255) << 8 | (int) Math.round(b * 255);
    }
}
