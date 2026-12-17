package com.antcolonies.savanna.client.dust;

import java.util.List;
import java.util.Random;

import net.minecraft.util.Mth;

/**
 * The highland's falls alive ({@code docs/plans/highland.md}, step 6), as plain numbers: foam boiling and spray rising at the foot of each, by the
 * rule of the page the user approved ({@code tools/drylands/highland/page.template.html}, "Neon's foam and spray"), froth drifting off over the pool,
 * and how loud they are: a low rumble first, from far, then the roar. It draws nothing itself ({@link Falls} does), so it is counted offline ({@code FallsAirTest}).
 * How far each reaches and how loud it is are my picks.
 *
 * <p>Real: a fall's high hiss dies in the air and behind the land within a short way, its deep thunder carries for miles, so it is heard before it is seen.
 */
public final class FallsAir {
    /** Foam and spray as thick as wanted this near, gone by there; froth and rings on the pool. */
    static final double FULL = 26, FAR = 72, FROTH_FULL = 16, FROTH_FAR = 44;
    /** The roar is whole this near and gone by there; the rumble. */
    static final double ROAR_FULL = 18, ROAR_FAR = 50, RUMBLE_FULL = 70, RUMBLE_FAR = 96;
    /** The most of foam and spray together, and of froth and rings, at once. */
    static final int MOST = 480, MOST_FROTH = 160;
    /** How high a fall drops to count at all, and to have a mist a rainbow shows in. */
    static final int LEAST = 2, GREAT = 5;

    /** The foot of one column of falling water: where it meets the pool, how far it fell, the way it leaps out, whether on water, whether under the open sky. */
    public record Foot(int x, double low, int z, int drop, int wayX, int wayZ, boolean pool, boolean open) {
        double far(double ex, double ey, double ez) {
            return Math.sqrt(Mth.square(x + 0.5 - ex) + Mth.square(Mth.clamp(ey, low, low + drop) - ey) + Mth.square(z + 0.5 - ez));
        }

        /** How big its foam is: the page's. */
        double big() {
            return Mth.clamp(drop / 10.0, 0.15, 1.6);
        }
    }

    /** What it lets go; the game makes particles of them. {@code big}: how high the fall; {@code wayX, wayZ}: the way it leaps. */
    interface Out {
        void foam(double x, double y, double z, double wayX, double wayZ, double big);

        void spray(double x, double y, double z, double wayX, double wayZ, double big);

        void froth(double x, double y, double z, double wayX, double wayZ);

        void ring(double x, double y, double z);
    }

    private final Random random;

    FallsAir(Random random) {
        this.random = random;
    }

    /** Ticks a puff lives at a fall so big (the page's). */
    static int lives(double big) {
        return (int) Math.round(20 / (0.55 - 0.16 * big));
    }

    /** How far from its foot a fall's froth lies (the page's). */
    static double reach(int drop) {
        return Math.min(9, 2 + drop * 0.7);
    }

    private static double near(double off, double full, double far) {
        return 1 - DustBits.smooth(full, far, off);
    }

    /** One tick round an eye: {@code up} puffs and {@code froth} are there already; {@code wanted} by the Particles setting. */
    void tick(List<Foot> feet, Out out, int up, int froth, double ex, double ey, double ez, double wanted) {
        if (feet.isEmpty() || wanted <= 0) {
            return;
        }
        for (int n = feet.size(), from = random.nextInt(n), k = 0; k < n; k++) { // (from another one each time: none goes short where there are too many)
            Foot f = feet.get((from + k) % n);
            double off = f.far(ex, ey, ez), near = near(off, FULL, FAR) * wanted, big = f.big();
            if (near <= 0) {
                continue;
            }
            if (up < MOST && random.nextDouble() < Math.min(4, 0.6 + f.drop() * 0.32) * near / lives(big)) {
                up++;
                double x = f.x() + 0.5 + f.wayX() * (0.5 + random.nextDouble()) + random.nextDouble() - 0.5;
                double z = f.z() + 0.5 + f.wayZ() * (0.5 + random.nextDouble()) + random.nextDouble() - 0.5;
                if (random.nextDouble() < 0.55 || !f.pool()) {
                    out.spray(x, f.low(), z, f.wayX(), f.wayZ(), big);
                } else {
                    out.foam(x, f.low(), z, f.wayX(), f.wayZ(), big);
                }
            }
            double still = f.pool() ? near(off, FROTH_FULL, FROTH_FAR) * wanted : 0;
            if (froth < MOST_FROTH && random.nextDouble() < 0.02 * still) {
                double r = reach(f.drop()) * Math.pow(random.nextDouble(), 0.8), a = random.nextDouble() * Math.PI * 2;
                double x = f.x() + 0.5 + f.wayX() + r * Math.cos(a), z = f.z() + 0.5 + f.wayZ() + r * Math.sin(a);
                froth++;
                if (random.nextInt(6) == 0) {
                    out.ring(x, f.low(), z);
                } else {
                    out.froth(x, f.low(), z, f.wayX(), f.wayZ());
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
