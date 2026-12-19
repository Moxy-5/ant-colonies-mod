package com.antcolonies.savanna.client.dust;

import java.util.List;
import java.util.Random;

import net.minecraft.util.Mth;

/**
 * The highland's falls alive ({@code docs/plans/highland.md}, step 6, rebuilt 2026-12-18), as plain numbers: what stands at the foot of each column of falling water,
 * by Neon's own page ({@code references/rocky_steppe/rocky_steppe_river_studio.html} on {@code neon/studio}, {@code buildCascadeFX}): how many of each {@link Part} are
 * up at once at one foot of a cascade and how long each lives are that page's numbers; a greater fall has more ({@link Foot#power}, my pick: the page knows only
 * drops of 2). And how loud the falls are: a low rumble first, from far, then the roar. It draws nothing itself ({@link Falls} and {@code client/FallParticle} do),
 * so it is counted offline ({@code FallsAirTest}). How far each reaches and how loud it is are my picks.
 *
 * <p>Real: a fall's high hiss dies in the air and behind the land within a short way, its deep thunder carries for miles, so it is heard before it is seen.
 */
public final class FallsAir {
    /** Foam and spray as thick as the page's this near, gone by there; the small parts (droplets, streaks, froth, rings, the lip). */
    static final double FULL = 26, FAR = 72, FINE_FULL = 16, FINE_FAR = 44;
    /** The roar is whole this near and gone by there; the rumble. */
    static final double ROAR_FULL = 18, ROAR_FAR = 50, RUMBLE_FULL = 70, RUMBLE_FAR = 96;
    /** The most of everything together at once. */
    static final int MOST = 1500;
    /** How high a fall drops to count at all, and to have a mist a rainbow shows in. */
    static final int LEAST = 2, GREAT = 5;

    /**
     * What stands at a foot (the page's five, and the streaks its falling water is painted with): {@code each} up at once at a cascade's foot,
     * each living {@code least} to {@code most} ticks; {@code grows}: more of it at a greater fall; {@code pool}: on water only; {@code fine}: seen only near by.
     */
    public enum Part {
        /** The bank of foam boiling out of the foot. */
        FOAM(8, 19, 28, true, false, false),
        /** The mist rising behind it. */
        SPRAY(3, 43, 63, true, false, false),
        /** Drops of water and froth hopping out. */
        DROP(5, 10, 16, true, false, true),
        /** A light streak running down the falling water (as many as it is high). */
        STREAK(0.9, 14, 14, false, false, true),
        /** The froth where the water curls over the lip, one beat of it. */
        LIP(1, 28, 28, false, false, true),
        /** Lacy froth drifting off over the pool. */
        FROTH(3, 34, 48, true, true, true),
        /** A ring spreading on the pool before the foam. */
        RING(2, 29, 29, false, true, true);

        public final double each;
        public final int least, most;
        final boolean grows, pool, fine;

        Part(double each, int least, int most, boolean grows, boolean pool, boolean fine) {
            this.each = each;
            this.least = least;
            this.most = most;
            this.grows = grows;
            this.pool = pool;
            this.fine = fine;
        }

        /** How many are up at once at this foot, near by. */
        double up(Foot f) {
            return this == STREAK ? Math.min(10, each * f.drop()) : each * (grows ? Math.min(1.5, f.power()) : 1);
        }

        /** Ticks one lives there, the shortest and the longest. */
        int least(Foot f) {
            return this == STREAK ? f.streak() : least;
        }

        int most(Foot f) {
            return this == STREAK ? f.streak() : most;
        }
    }

    private static final Part[] PARTS = Part.values();

    /**
     * The foot of one column of falling water: where it meets the pool, how far it fell, the way it leaps out, whether on water, whether under the open sky,
     * and {@code edge}: 1 in the middle of a wide fall, less at its sides and for a single thread (the page's {@code edgeFactor}).
     */
    public record Foot(int x, double low, int z, int drop, int wayX, int wayZ, boolean pool, boolean open, double edge) {
        double far(double ex, double ey, double ez) {
            return Math.sqrt(Mth.square(x + 0.5 - ex) + Mth.square(Mth.clamp(ey, low, low + drop) - ey) + Mth.square(z + 0.5 - ez));
        }

        /** How strong it is: 1 at a cascade of 2 (the page's own), about 2.2 at a fall of 10. Its foam leaps and its mist rises so much more. */
        public double power() {
            return Mth.clamp(Math.sqrt(drop / 2.0), 1, 2.3);
        }

        /** Ticks a streak takes down it: the page's 1.45 blocks a second, faster on a greater fall. */
        int streak() {
            return (int) Math.max(10, Math.round((drop - 1) / (1.45 * power()) * 20));
        }
    }

    /** What it lets go; the game makes a particle of it, living {@code life} ticks. */
    interface Out {
        void let(Part part, Foot foot, int life);
    }

    private final Random random;

    FallsAir(Random random) {
        this.random = random;
    }

    private static double near(double off, double full, double far) {
        return 1 - DustBits.smooth(full, far, off);
    }

    /** One tick round an eye: {@code up} of everything are there already; {@code wanted} by the Particles setting. */
    void tick(List<Foot> feet, Out out, int up, double ex, double ey, double ez, double wanted) {
        if (feet.isEmpty() || wanted <= 0) {
            return;
        }
        for (int n = feet.size(), from = random.nextInt(n), k = 0; k < n && up < MOST; k++) { // (from another one each time: none goes short where there are too many)
            Foot f = feet.get((from + k) % n);
            double off = f.far(ex, ey, ez), near = near(off, FULL, FAR) * wanted, fine = near(off, FINE_FULL, FINE_FAR) * wanted;
            if (near <= 0) {
                continue;
            }
            for (Part part : PARTS) {
                double share = part.fine ? fine : near;
                if (share <= 0 || part.pool && !f.pool()) {
                    continue;
                }
                int least = part.least(f), most = part.most(f);
                double born = part.up(f) * share * 2 / (least + most); // (so many a tick keep that many up)
                for (int go = (int) born + (random.nextDouble() < born - (int) born ? 1 : 0); go > 0 && up < MOST; go--, up++) {
                    out.let(part, f, least + random.nextInt(most - least + 1));
                }
            }
        }
    }

    /** What is heard at an eye, each 0 to 1: the far rumble, the roar in its place, the roar all round one who stands by it; and whence. */
    static final class Heard {
        double rumble, roar, round, x, y, z;
    }

    static Heard heard(List<Foot> feet, double ex, double ey, double ez, Heard to) {
        double deep = 0, loud = 0, sum = 0, x = 0, y = 0, z = 0, nearest = 999;
        for (Foot f : feet) {
            double off = f.far(ex, ey, ez), w = f.drop() / Math.max(9, off * off);
            deep += w * f.drop() / 10 * near(off, RUMBLE_FULL, RUMBLE_FAR);
            loud += w * near(off, ROAR_FULL, ROAR_FAR);
            sum += w;
            x += w * (f.x() + 0.5);
            y += w * (f.low() + 1);
            z += w * (f.z() + 0.5);
            nearest = Math.min(nearest, off);
        }
        to.rumble = Math.min(1, 0.85 * Math.pow(deep, 0.3));
        to.roar = Math.min(1, 0.8 * Math.pow(loud, 0.4));
        to.round = to.roar * (1 - DustBits.smooth(4, 18, nearest));
        if (sum > 0) { // (the last one's place is kept while it dies away)
            to.x = x / sum;
            to.y = y / sum;
            to.z = z / sum;
        }
        return to;
    }
}
