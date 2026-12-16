package com.antcolonies.savanna.client.dust;

import java.util.Random;

import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;

/**
 * The air of the rocky steppe's kopjes ({@code docs/plans/rocky-steppe.md}, step 6), by Neon's card ({@code wonders_and_ambience_spec.json}):
 * the heat shimmering off sunlit rock at midday, ripples on the rock pools and midges dancing over them at dusk, the sunbeams falling into a
 * grotto (kept as a list of their columns, each drawn as {@link Sunbeam} says), and slow drips off its shaded roof (off any overhang for a while after rain). As {@link GroveAir}: a few block columns are
 * tried round the eye each tick, each thing as thick as wanted near it and gone by {@link #FAR}; it asks the blocks ({@link Land}), never the
 * biome, and draws nothing itself, so it is counted offline ({@code SteppeAirTest}). How many of each, how long and when are my picks.
 *
 * <p>Real: heat shimmer is light bent by the hot air rising off sun-baked rock, strongest at midday on dark stone; gnammas hold rainwater
 * for weeks and their surface stirs with every breath of wind and every water strider; non-biting midges swarm in columns over still water
 * at dusk; a shaft of sun in a cave shows every speck of dust in it; water seeping through the rock's joints drips from a shelter's roof.
 */
final class SteppeAir {
    /** Nothing farther off than this. */
    static final double FAR = 28;
    /** So many columns are tried in a tick. */
    static final int TRIES = 16;
    /** How near each is as thick as wanted. */
    private static final double SHIMMER_FULL = 12, POOL_FULL = 10, DRIP_FULL = 9;
    /** How many come up in a second over one column: shimmer over sunlit rock; ripples on a pool, calm and in a full gust; midge swarms; drips off a roof. */
    static final double SHIMMER = 0.035, RIPPLE_CALM = 0.04, RIPPLE_GUST = 0.22, SWARMS = 0.012, DRIPS = 0.02, DRIPS_AFTER_RAIN = 0.05;
    /** The most of each at once (a swarm counts its midges), and the most sunbeams kept. */
    static final int MOST_SHIMMER = 60, MOST_RIPPLES = 24, MOST_MIDGES = 60, MOST_BEAMS = 32;
    /** So many known sunbeams are looked at again each tick (each again about every second or two with a full list). */
    static final int RECHECK = 2;
    /** The midges in one swarm, at least and at most. */
    static final int SWARM_LEAST = 6, SWARM_MOST = 11;
    /** A roof drips where the air under it has no more than this daylight (a grotto's, a den's), or any roof this long after rain (ticks). */
    static final int SHADED = 10, WET_FOR = 2400;

    /** The land as it asks for it, a block column at a time ({@link LevelSteppe} in the game). */
    interface Land {
        Column at(int x, int z);
    }

    /** What a column holds. Good till the next tick. */
    static class Column {
        /** The top of its ground (under a roof, the floor there), or not a number where the land is not there. */
        double ground = Double.NaN;
        /** The top of the column, open to the sky (over a roof, the roof's top). */
        double top = Double.NaN;
        /** Its top is a kopje's rock in full sun. */
        boolean hotRock;
        /** Its top is a pool of rainwater in the rock (or a grotto's seep pool), its surface at {@link #top}. */
        boolean pool;
        /** The sun falls on its floor beside a grotto's shade: a sunbeam stands from {@link #ground} to here; not a number elsewhere. */
        double beamTop = Double.NaN;
        /** The underside of a kopje's rock roof over open air, not a number where none; and the daylight under it. */
        double roof = Double.NaN;
        int underRoof;
        /** Its ground is of the steppe for certain (kopje rock, flat granite, its grit or pools): no other land has these blocks. */
        boolean ours;
    }

    /** What it lets go; the game makes particles of them. */
    interface Out {
        void shimmer(double x, double y, double z);

        void ripple(double x, double y, double z);

        /** One midge of a swarm hanging round there. */
        void midge(double x, double y, double z);

        void drip(double x, double y, double z);
    }

    /** How many of each are up now. */
    static final class Up {
        int shimmer, ripples, midges;
    }

    /** A sunbeam found: its column, its floor and its top. */
    static final class Beam {
        final int x, z;
        double floor, top;

        Beam(int x, int z, double floor, double top) {
            this.x = x;
            this.z = z;
            this.floor = floor;
            this.top = top;
        }
    }

    private final Random random;
    private final it.unimi.dsi.fastutil.longs.Long2ObjectLinkedOpenHashMap<Beam> beams = new it.unimi.dsi.fastutil.longs.Long2ObjectLinkedOpenHashMap<>();
    /** For how many ticks more the steppe counts as near. */
    private int met;

    SteppeAir(Random random) {
        this.random = random;
    }

    /** Whether the steppe was met round the eye in the last 5 seconds. */
    boolean near() {
        return met > 0;
    }

    /**
     * One tick round an eye. {@code shimmer}, {@code midges}, {@code drips}, 0 to 1: how much of each is wanted now (the hour, the rain, the Particles
     * setting); {@code sunbeams}: whether they are kept at all (the Particles setting); {@code wet}: 1 just after rain, falling to 0 over {@link #WET_FOR} ticks; {@code gust} 0 to 1; {@code wx, wz} the wind's way.
     */
    void tick(Land land, Out out, Up up, double eyeX, double eyeY, double eyeZ, double wx, double wz, double gust,
            double shimmer, double ripples, double midges, boolean sunbeams, double drips, double wet) {
        met--;
        recheck(land, eyeX, eyeZ, sunbeams);
        double share = Math.PI * FAR * FAR / (TRIES * 20.0); // (a column's turn comes once in so many seconds)
        for (int n = 0; n < TRIES; n++) {
            double r = FAR * Math.sqrt(random.nextDouble()), a = random.nextDouble() * Math.PI * 2, x = eyeX + r * Math.cos(a), z = eyeZ + r * Math.sin(a);
            Column c = land.at(Mth.floor(x), Mth.floor(z));
            if (c.ground != c.ground) {
                continue;
            }
            met = c.ours ? 100 : met;
            if (met <= 0) { // (kopje rock and pools are the steppe's only once its own ground is near)
                continue;
            }
            double off = Math.hypot(r, c.ground - eyeY);
            if (c.hotRock && up.shimmer < MOST_SHIMMER * shimmer) {
                for (int k = count(share * SHIMMER * shimmer * GroveAir.near(off, SHIMMER_FULL)); k > 0; k--, up.shimmer++) {
                    out.shimmer(Mth.floor(x) + random.nextDouble(), c.top + 0.15 + 0.3 * random.nextDouble(), Mth.floor(z) + random.nextDouble());
                }
            }
            if (c.pool) { // (on its top: a pool may lie on a roof)
                double still = GroveAir.near(Math.hypot(r, c.top - eyeY), POOL_FULL);
                if (up.ripples < MOST_RIPPLES * ripples && count(share * Mth.lerp(gust, RIPPLE_CALM, RIPPLE_GUST) * ripples * still) > 0) {
                    out.ripple(Mth.floor(x) + 0.2 + 0.6 * random.nextDouble(), c.top, Mth.floor(z) + 0.2 + 0.6 * random.nextDouble());
                    up.ripples++;
                }
                if (up.midges < MOST_MIDGES * midges && count(share * SWARMS * midges * still) > 0) {
                    int many = SWARM_LEAST + random.nextInt(SWARM_MOST - SWARM_LEAST + 1);
                    double sx = Mth.floor(x) + random.nextDouble(), sy = c.top + 0.9 + 0.7 * random.nextDouble(), sz = Mth.floor(z) + random.nextDouble();
                    for (int k = 0; k < many; k++, up.midges++) {
                        out.midge(sx + 0.3 * random.nextGaussian(), sy + 0.25 * random.nextGaussian(), sz + 0.3 * random.nextGaussian());
                    }
                }
            }
            if (c.beamTop == c.beamTop && sunbeams) {
                found(land, Mth.floor(x), Mth.floor(z), c);
            }
            if (c.roof == c.roof) {
                double rate = c.underRoof <= SHADED ? DRIPS : DRIPS_AFTER_RAIN * wet;
                for (int k = count(share * rate * drips * GroveAir.near(off, DRIP_FULL)); k > 0; k--) {
                    out.drip(Mth.floor(x) + 0.2 + 0.6 * random.nextDouble(), c.roof - 0.05, Mth.floor(z) + 0.2 + 0.6 * random.nextDouble());
                }
            }
        }
    }

    /** The sunbeams found and still there, in the order found. */
    java.util.Collection<Beam> beams() {
        return beams.values();
    }

    /** A sunbeam found at a column: kept, and its neighbours looked at at once (an opening wider than a block lights up together). */
    private void found(Land land, int x, int z, Column c) {
        if (keep(x, z, c)) {
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    long key = BlockPos.asLong(x + dx, 0, z + dz);
                    if (!beams.containsKey(key)) {
                        Column n = land.at(x + dx, z + dz);
                        if (n.beamTop == n.beamTop) {
                            keep(x + dx, z + dz, n);
                        }
                    }
                }
            }
        }
    }

    /** Whether it was new. */
    private boolean keep(int x, int z, Column c) {
        Beam was = beams.get(BlockPos.asLong(x, 0, z));
        if (was != null) {
            was.floor = c.ground;
            was.top = c.beamTop;
            return false;
        }
        if (beams.size() >= MOST_BEAMS) {
            return false;
        }
        beams.put(BlockPos.asLong(x, 0, z), new Beam(x, z, c.ground, c.beamTop));
        return true;
    }

    /** Looks again at the sunbeams kept longest: one gone (a block put over its opening, or too far now) is dropped. */
    private void recheck(Land land, double eyeX, double eyeZ, boolean sunbeams) {
        if (!sunbeams) {
            beams.clear();
            return;
        }
        for (int n = 0; n < Math.min(RECHECK, beams.size()); n++) {
            long key = beams.firstLongKey();
            Beam b = beams.removeFirst();
            Column c = Mth.square(b.x + 0.5 - eyeX) + Mth.square(b.z + 0.5 - eyeZ) > Mth.square(FAR + 4) ? null : land.at(b.x, b.z);
            if (c == null || c.beamTop != c.beamTop) {
                continue;
            }
            b.floor = c.ground;
            b.top = c.beamTop;
            beams.putAndMoveToLast(key, b);
        }
    }

    /** A whole number as many on average as asked. */
    private int count(double many) {
        int whole = (int) many;
        return whole + (random.nextDouble() < many - whole ? 1 : 0);
    }

    // ---------------------------------------------------------------- when

    /** How strong the shimmer is at a time of day, 0 to 1: Neon's window, 10:00 to 15:00, at its height from 11:00 to 14:00. */
    static double shimmer(long dayTime) {
        double t = Math.floorMod(dayTime, 24000L);
        return DustBits.smooth(4000, 5000, t) * (1 - DustBits.smooth(8000, 9000, t));
    }

    /** How many midges dance, 0 to 1: Neon's dusk, 17:30 to 20:30, most at sunset. */
    static double midges(long dayTime) {
        double t = Math.floorMod(dayTime, 24000L);
        return DustBits.smooth(11500, 12300, t) * (1 - DustBits.smooth(13600, 14500, t));
    }

    /** How wet the roofs still are so many ticks after the rain stopped (0 long after). */
    static double wet(int sinceRain) {
        return 1 - DustBits.smooth(0, WET_FOR, sinceRain);
    }
}
