package com.antcolonies.savanna.client.dust;

import java.util.Random;

import com.antcolonies.savanna.block.MopaneLeavesBlock.Coat;

import net.minecraft.util.Mth;

/**
 * The air of the red thornveld's mopane groves ({@code docs/plans/red-thornveld.md}, step 5), by the numbers of Neon's approved page
 * ({@code references/red_thornveld/red_thornveld_ambience_pass2_studio.html}): leaves rocking down out of the crowns, more in a gust; specks of dust lit by the sun
 * in the shade; steam off the red clay in the sun after rain. Each comes up out of a few block columns tried round one eye each tick: as thick as on the page near it, gone by
 * {@link #FAR} blocks. It asks the land's blocks, never the biome, as the blowing dust does: no grove, no leaves. Looks only, and no Minecraft drawing in it, so it is
 * counted offline ({@code GroveAirTest}); the leaves are Minecraft particles ({@code MopaneLeafParticle}), as their edges are hard, the rest goes into {@link DustBits}' one batch.
 */
final class GroveAir {
    /** Nothing farther off than this (Neon's). */
    static final double FAR = 28;
    /** How near the leaves, the specks and the steam are as thick as on the page. */
    private static final double LEAVES_FULL = 11, MOTES_FULL = 9, STEAM_FULL = 9;
    /** So many columns are tried in a tick. */
    static final int TRIES = 16;
    /** The most in the air at once. Neon's page, 16 blocks wide, has 48, 46 and 26 over four small trees; a whole grove and all the open clay round the eye have more room, so they may hold more (my pick). */
    static final int MOST_LEAVES = 120, MOST_MOTES = 80, MOST_STEAM = 80;
    /** How many leaves a block of crown drops in a second in still air and in a full gust: the page's 18 and 42 in the air over its 60 blocks of crown, each up for about 10 seconds. */
    static final double LEAF_CALM = 0.030, LEAF_GUST = 0.070;
    /** A green crown lets this share of them go. */
    private static final double OLIVE = 0.28;
    /** A second over a shaded block: specks that come up (each lives {@link #MOTE_LIFE}), and over a block of open clay wisps of steam. */
    private static final double MOTES = 0.145, STEAM = 0.038;
    private static final double MOTE_LIFE = 6;

    /** The land as it asks for it, a block column at a time ({@link LevelCanopy} in the game). */
    interface Canopy {
        Column at(int x, int z);
    }

    /** One block column. Good till the next tick. */
    static class Column {
        /** The crown of living mopane leaves over it, or null. */
        public Coat crown;
        /** The crown's underside, and the ground (the top of it); not a number if the land is not there. */
        public double under, ground = Double.NaN;
        /** Whether it is red clay open to the sky, where rain falls. */
        public boolean clay;
        /** Whether it is of the red thornveld for certain: a mopane's crown, or ground no other land has. Red earth lies on the gold plain too. */
        public boolean ours;
        /** The light over the ground, packed as Minecraft's drawing wants it. */
        public int light;
    }

    /** Lets a leaf go. */
    interface Leaf {
        /** {@code picture}: its place in the particle's list. */
        void falls(double x, double y, double z, int picture);
    }

    private final Random random;
    /** How many specks and wisps are up, counted each tick. */
    private int motes, steam;
    /** For how many ticks more the thornveld counts as near. */
    private int met;

    GroveAir(Random random) {
        this.random = random;
    }

    /**
     * One tick round an eye. {@code leaves}, {@code specks} and {@code wisps}, 0 to 1: how much of each is wanted (the hour, the rain, the Particles setting);
     * {@code falling}: how many leaves are in the air.
     */
    void tick(Canopy land, DustBits bits, Leaf leaf, int falling, double eyeX, double eyeY, double eyeZ, double wx, double wz, double gust, double leaves, double specks, double wisps) {
        motes = bits.countOf(DustBits.MOTE, DustBits.MOTE + 1);
        steam = bits.countOf(DustBits.STEAM, DustBits.STEAM + 1);
        if (leaves <= 0 && specks <= 0 && wisps <= 0) {
            return;
        }
        met--;
        double share = Math.PI * FAR * FAR / (TRIES * 20.0); // (a column's turn comes once in so many seconds)
        for (int n = 0; n < TRIES; n++) {
            double r = FAR * Math.sqrt(random.nextDouble()), a = random.nextDouble() * Math.PI * 2, x = eyeX + r * Math.cos(a), z = eyeZ + r * Math.sin(a);
            Column c = land.at(Mth.floor(x), Mth.floor(z));
            if (c.ground != c.ground) {
                continue;
            }
            met = c.ours || c.crown != null ? 100 : met;
            if (c.crown != null) {
                double off = far(r, c.under - eyeY), low = far(r, c.ground - eyeY);
                double drops = share * Mth.lerp(gust, LEAF_CALM, LEAF_GUST) * leaves * near(off, LEAVES_FULL) * (c.crown == Coat.OLIVE ? OLIVE : 1);
                if (falling < MOST_LEAVES * Math.min(1, leaves) && random.nextDouble() < drops) {
                    leaf.falls(x, c.under - 0.1, z, picture(c.crown));
                    falling++;
                }
                if (motes < MOST_MOTES * specks && random.nextDouble() < share * MOTES * specks * near(low, MOTES_FULL)) {
                    mote(bits, c, x, z, wx, wz, gust, specks);
                }
            } else if (c.clay && met > 0 && steam < MOST_STEAM * wisps && random.nextDouble() < share * STEAM * wisps * near(far(r, c.ground - eyeY), STEAM_FULL)) {
                wisp(bits, c, x, z, wx, wz, gust, wisps);
            }
        }
    }

    private static double far(double r, double up) {
        return Math.hypot(r, up);
    }

    /** 1 within {@code full} blocks, 0 from {@link #FAR} on. */
    static double near(double off, double full) {
        double left = Mth.clamp((FAR - off) / (FAR - full), 0, 1);
        return left * left;
    }

    /** Which leaf a crown drops, as on the page: a copper one its bright or its dark, a golden one now and then a copper. */
    private int picture(Coat crown) {
        double pick = random.nextDouble();
        return switch (crown) {
            case COPPER -> pick < 0.62 ? 0 : 1;
            case OCHRE -> pick < 0.36 ? 2 : pick < 0.72 ? 3 : 0;
            case OLIVE -> 4;
        };
    }

    private void mote(DustBits bits, Column c, double x, double z, double wx, double wz, double gust, double bright) {
        double room = Math.min(3.85, c.under - c.ground) - 0.55;
        int b = room <= 0 ? -1 : bits.add(x, c.ground + 0.55 + random.nextDouble() * room, z);
        if (b < 0) {
            return;
        }
        motes++;
        double drift = 0.12 + 0.28 * gust;
        bits.go(b, wx * drift, 0, wz * drift, MOTE_LIFE * (0.8 + 0.4 * random.nextDouble()));
        float size = 0.08F + random.nextFloat() * 0.07F;
        bits.look(b, DustBits.MOTE + (random.nextInt(3) == 0 ? 1 : 0), 0xFFFFFF, size, size, bright, SUNLIT);
        swings(bits, b, DustBits.TWINKLE, 0.10F, 0.08F, 0.4F + random.nextFloat() * 0.6F);
    }

    private void wisp(DustBits bits, Column c, double x, double z, double wx, double wz, double gust, double thick) {
        int b = bits.add(x, c.ground + 0.12, z);
        if (b < 0) {
            return;
        }
        steam++;
        double drift = 0.18 + 0.55 * gust;
        bits.go(b, wx * drift, 0.32 + random.nextDouble() * 0.26, wz * drift, 2.8 + random.nextDouble() * 1.8);
        float size = 0.48F + random.nextFloat() * 0.38F;
        bits.look(b, DustBits.STEAM + random.nextInt(2), 0xFFFFFF, size * 0.65F, size * 1.5F, 0.72 * Math.min(1, 0.4 + 0.6 * thick), c.light);
        swings(bits, b, DustBits.TALL, 0.14F, 0, 1.8F);
    }

    /** It floats, swinging so far aside and up (blocks a second) so fast, from anywhere in its swing. */
    private void swings(DustBits bits, int b, int how, float aside, float up, float fast) {
        bits.way[b] = (byte) (DustBits.FLOAT | how);
        bits.over[b] = aside;
        bits.falls[b] = up;
        bits.spin[b] = fast;
        bits.roll[b] = random.nextFloat() * Mth.TWO_PI;
    }

    /** A speck shines in a sunbeam whatever shade it hangs in: the open sky's light. */
    private static final int SUNLIT = 15 << 20;

    // ---------------------------------------------------------------- when

    /** How bright the sun specks are at a time of day, 0 to 1: Neon's, all day long at two thirds, best in the golden hour from 15:30 to 18:30. */
    static double specks(long dayTime) {
        double t = Math.floorMod(dayTime, 24000L), day = DustBits.smooth(0, 600, t) * (1 - DustBits.smooth(12300, 12900, t));
        return day * (0.65 + 0.35 * DustBits.smooth(8700, 9500, t));
    }

    /** How long the clay steams after the rain, in ticks (Neon's two minutes), and how long it must have rained for that. */
    static final int STEAMS = 2400, SOAKS = 200;

    /** How loud the cicadas are, 0 to 1: they strike up from 9:00 in the heat, are loudest at noon and fall silent by 17:30. */
    static double cicadas(long dayTime) {
        double t = Math.floorMod(dayTime, 24000L);
        return DustBits.smooth(3000, 5500, t) * (1 - DustBits.smooth(9500, 11500, t));
    }

    /** How loud the crickets are: from 17:45 on, loudest through the dusk, fewer voices' worth in the small hours, silent by sunrise. */
    static double crickets(long dayTime) {
        double t = Math.floorMod(dayTime, 24000L);
        return DustBits.smooth(11750, 13000, t) * (1 - 0.45 * DustBits.smooth(15500, 18000, t)) * (1 - DustBits.smooth(22000, 23300, t));
    }

    /**
     * The wind in the groves, in three parts (the user, 2026-12-14: today's "just sounds far away and it just gets louder while still being far away"): the deep air round both ears,
     * the leaves overhead round both ears, near trees only, and the nearest tree in its own place. A gust swells the air a little and the leaves a lot, as in the real recordings
     * (about 7 decibels and 15): that is what makes it sound near. The tree is as loud as makes the ear turned away from it hear {@link #FAR_EAR} of the one turned to it.
     */
    static final class Wind {
        /** What the ear turned away from the tree hears of the other (the user's ask: "should still be able to hear 65% of it"). */
        static final double FAR_EAR = 0.65;
        /** How loud the air and the leaves are close by in a full gust (fitted so that a full gust by a tree is as loud as the user found it, 2026-12-14). */
        private static final double AIR = 0.23, LEAVES = 0.145;
        /** How far off the leaves are no longer heard. */
        private static final double LEAVES_GONE = 18;
        /** How much louder the air and the leaves sound than the tree at one volume (their files' loudness as the ear weighs it, measured: 1.2 and 4.1 decibels). */
        private static final double AIR_KEEN = 1.318, LEAVES_KEEN = 2.57;
        /** The volumes: the air and the leaves round the head, and the tree's before Minecraft takes its distance off. */
        double air, leaves, tree;

        /** For a wind so strong (0 to 1, the gust and the night's calm counted) and the nearest crown so far off. */
        Wind set(double gust, double far) {
            double near = Math.max(0, 1 - far / FAR);
            air = AIR * near * (0.25 + 0.75 * gust);
            leaves = LEAVES * DustBits.smooth(LEAVES_GONE, 0, far) * (0.03 + 0.97 * gust * gust);
            double around = Math.sqrt(AIR_KEEN * air * air + LEAVES_KEEN * leaves * leaves); // (as the ear weighs the two together)
            tree = near <= 0 ? 0 : Math.sqrt(1 / (FAR_EAR * FAR_EAR) - 1) * around / near;
            return this;
        }

        /** How loud the air is in open land in a full gust, against {@link #AIR} beside trees (my pick: the rocky steppe's bare rock and grass, a little less). */
        private static final double OPEN = 0.8;

        /** In open land with no trees ({@code share} of it round the player, 0 to 1): the air round both ears all the same, the tree's own sound left as {@link #set} made it. */
        Wind open(double gust, double share) {
            air = Math.max(air, AIR * OPEN * share * (0.25 + 0.75 * gust));
            return this;
        }
    }

    /** How thick the steam is so many ticks after the rain, 0 to 1, with the sun so high (its time of day). */
    static double steam(int sinceRain, long dayTime) {
        double t = Math.floorMod(dayTime, 24000L), sun = DustBits.smooth(0, 800, t) * (1 - DustBits.smooth(11500, 12500, t));
        return sun * DustBits.smooth(0, 100, sinceRain) * (1 - DustBits.smooth(STEAMS - 600, STEAMS, sinceRain));
    }
}
