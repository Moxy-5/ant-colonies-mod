package com.antcolonies.savanna.worldgen;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.jetbrains.annotations.Nullable;

import net.minecraft.util.RandomSource;

/**
 * Where the red thornveld's thorn bushes stand ({@code docs/plans/red-thornveld.md}, step 3): the one rule, worked out from the world's
 * seed and the place alone, as {@link DryGround} and {@link GrassFields} are, so the ways between the thickets can be counted with no game
 * running ({@code ThornThicketsTest} draws them into {@code references/drylands/thornveld_map.png}).
 *
 * <p>One place for a thicket in each square of {@link #CELL} blocks, beside a game trail wherever one runs through the square, so a trail
 * winds between thickets on both sides as in Neon's panorama. A thicket is {@link #FEWEST} to {@link #MOST} bushes, their crowns touching:
 * black thorns, with a sickle bush at the fringe of many, and here and there a flame lily climbing the side that shows best from the trail.
 * To an animal's route a bush is a wall three blocks wide, so: no bush on a trail or in a dust hollow, and two thickets always
 * {@link #APART} blocks apart from root to root, four clear blocks between them. The numbers are my picks.
 */
public final class ThornThickets {
    /** The grid: one place for a thicket in each square of this many blocks. */
    static final int CELL = 15;
    /** How much of a square its place may lie in, along either side: so neighbours seldom crowd each other out. */
    private static final double INSIDE = 0.7;
    /** A thicket's bushes. */
    public static final int FEWEST = 2, MOST = 5;
    /** Two bushes of different thickets stand at least this far apart along x or along z, root to root: a lane four blocks wide between them. */
    public static final int APART = 7;
    /** A thicket's next bush stands this far from one before it: crowns touching, or a step between them. */
    private static final double TOUCH_FROM = 3.0, TOUCH_TO = 4.2;
    /** No bush stands farther than this from its thicket's middle, along either side. */
    static final int REACH = 7;
    /** How deep in the thornveld ({@link Drylands#intoThornveld}) the first stand, two or three together, and from where on all of them. */
    public static final int FIRST = 12, WHOLE = 26;
    /** How far off a trail's edge a thicket's middle is looked for, and no nearer than this any bush's root (its leaves reach a block and a half). */
    private static final double BESIDE_FROM = 2.0, BESIDE_TO = 5.5, OFF_TRAIL = 1.9;
    /** How far off a dust hollow's middle a root keeps, in hollows' half widths (1 is its edge). */
    private static final double OFF_HOLLOW = 2.4;
    /** The thorns stand thick in some stretches and leave others open: a slow noise (this many blocks across), no thicket under the first number, every one over the second. */
    private static final double STRETCH = 34, OPEN = 0.28, THICK = 0.45;
    /** The share of the thickets with a sickle bush at their fringe, and with a flame lily. */
    private static final double FRINGE = 0.55, LILY = 0.45;
    private static final int SPOTS = 6, TRIES = 48;

    private ThornThickets() {
    }

    /** A bush's root, or a flame lily's (its {@link Kind}). */
    public record Plant(int x, int z, Kind kind) {
    }

    public enum Kind {
        BLACK_THORN, SICKLE_BUSH, FLAME_LILY
    }

    /** A square's place for a thicket; {@code beside}: by a trail. */
    private record Middle(int x, int z, boolean beside, double first) {
        /** How far off a column is, along x or z, whichever is more. */
        int to(int x, int z) {
            return Math.max(Math.abs(x - this.x), Math.abs(z - this.z));
        }
    }

    /** Every bush and flame lily whose root is in the 16 by 16 columns from {@code x0, z0}, a thicket's bushes together, its lilies after them. */
    public static List<Plant> in(long seed, int x0, int z0, Drylands.Corners.Into into) {
        return round(seed, x0, z0, 0, into);
    }

    /** The same with those up to {@code round} blocks outside the 16 by 16 columns. */
    static List<Plant> round(long seed, int x0, int z0, int round, Drylands.Corners.Into into) {
        List<Plant> out = new ArrayList<>();
        Middles middles = new Middles(seed);
        for (int cx = Math.floorDiv(x0 - round - REACH, CELL); cx <= Math.floorDiv(x0 + 15 + round + REACH, CELL); cx++) {
            for (int cz = Math.floorDiv(z0 - round - REACH, CELL); cz <= Math.floorDiv(z0 + 15 + round + REACH, CELL); cz++) {
                for (Plant p : thicket(middles, cx, cz, into)) {
                    if (p.x >= x0 - round && p.x < x0 + 16 + round && p.z >= z0 - round && p.z < z0 + 16 + round) {
                        out.add(p);
                    }
                }
            }
        }
        return out;
    }

    /** The thicket of one square of the grid: its bushes, then its flame lilies; empty where none stands. */
    static List<Plant> thicket(Middles middles, int cx, int cz, Drylands.Corners.Into into) {
        long seed = middles.seed;
        Middle middle = middles.of(cx, cz);
        if (middle == null) {
            return List.of();
        }
        double thick = (DryGround.noise(seed, middle.x, middle.z, STRETCH, 701) - OPEN) / (THICK - OPEN), in = thick <= 0 ? 0 : into.at(middle.x, middle.z);
        if (in < FIRST || DryGround.hash(seed, cx, cz, 702) >= DryGround.smooth((in - FIRST + 4) / (WHOLE - FIRST)) * DryGround.smooth(thick)) {
            return List.of();
        }
        List<Middle> others = new ArrayList<>();
        for (int ox = cx - 2; ox <= cx + 2; ox++) {
            for (int oz = cz - 2; oz <= cz + 2; oz++) {
                Middle o = ox == cx && oz == cz ? null : middles.of(ox, oz);
                if (o != null && o.to(middle.x, middle.z) <= APART) {
                    if (o.first > middle.first) {
                        return List.of();       // (no room for both)
                    }
                } else if (o != null) {
                    others.add(o);
                }
            }
        }
        RandomSource random = RandomSource.create(Double.doubleToLongBits(DryGround.hash(seed, cx, cz, 703)));
        int want = Math.min(in < WHOLE ? 3 : MOST, FEWEST + random.nextInt(MOST - FEWEST + 1) + (thick > 1.2 ? 1 : 0));
        List<Plant> bushes = new ArrayList<>();
        for (int tries = 0; tries < TRIES && bushes.size() < want; tries++) {
            int x = middle.x, z = middle.z;
            if (!bushes.isEmpty()) {
                Plant by = bushes.get(random.nextInt(bushes.size()));
                double way = random.nextDouble() * 2 * Math.PI, off = TOUCH_FROM + random.nextDouble() * (TOUCH_TO - TOUCH_FROM);
                x = by.x + (int) Math.round(off * Math.cos(way));
                z = by.z + (int) Math.round(off * Math.sin(way));
            } else if (tries > 0) {
                x += random.nextInt(5) - 2;
                z += random.nextInt(5) - 2;
            }
            if (stands(seed, x, z, middle, others, bushes)) {
                bushes.add(new Plant(x, z, Kind.BLACK_THORN));
            }
        }
        if (bushes.size() < FEWEST) {
            return List.of();
        }
        List<Plant> out = new ArrayList<>(bushes);
        if (random.nextDouble() < FRINGE) {     // the last to come stands at the fringe
            Plant last = bushes.getLast();
            out.set(out.size() - 1, new Plant(last.x, last.z, Kind.SICKLE_BUSH));
        }
        if (random.nextDouble() < LILY) {
            Plant lily = lily(seed, bushes, random);
            if (lily != null) {
                out.add(lily);
            }
        }
        return out;
    }

    /** A thicket as the rule makes them, three bushes or more with a flame lily, moved so its first bush is at 0, 0: the command's, the same one for a number. */
    public static List<Plant> one(long number) {
        Middles middles = new Middles(number);
        for (int cx = 0;; cx++) {
            List<Plant> t = thicket(middles, cx, 0, (x, z) -> Drylands.DEEP);
            if (t.size() > 3 && t.getLast().kind == Kind.FLAME_LILY) {
                Plant first = t.getFirst();
                return t.stream().map(p -> new Plant(p.x - first.x, p.z - first.z, p.kind)).toList();
            }
        }
    }

    /** The squares' places, each worked out once. */
    static final class Middles {
        private final long seed;
        private final Map<Long, Optional<Middle>> known = new HashMap<>();

        Middles(long seed) {
            this.seed = seed;
        }

        private @Nullable Middle of(int cx, int cz) {
            return known.computeIfAbsent((long) cx << 32 | cz & 0xFFFFFFFFL, k -> Optional.ofNullable(middle(seed, cx, cz))).orElse(null);
        }
    }

    /** A square's place: the first spot by a trail of the few looked at, else the first on open ground; null where neither is. */
    private static @Nullable Middle middle(long seed, int cx, int cz) {
        Middle open = null;
        for (int k = 0; k < SPOTS; k++) {
            int x = place(cx, DryGround.hash(seed, cx, cz, 710 + k)), z = place(cz, DryGround.hash(seed, cx, cz, 720 + k));
            double trail = GrassFields.fromTrail(seed, x, z, 1);
            if (trail >= BESIDE_FROM && (trail <= BESIDE_TO || open == null) && DryGround.hollow(seed, x, z) >= OFF_HOLLOW) {
                Middle m = new Middle(x, z, trail <= BESIDE_TO, DryGround.hash(seed, cx, cz, 704));
                if (m.beside) {
                    return m;
                }
                open = m;
            }
        }
        return open;
    }

    private static int place(int square, double roll) {
        return (int) Math.floor((square + 0.5 + INSIDE * (roll - 0.5)) * CELL);
    }

    /** Whether a bush's root may be here: its nine columns whole in one chunk, off the others of its thicket, the trails and the hollows, and well clear of every other thicket's. */
    private static boolean stands(long seed, int x, int z, Middle middle, List<Middle> others, List<Plant> bushes) {
        if ((x & 15) == 0 || (x & 15) == 15 || (z & 15) == 0 || (z & 15) == 15 || Math.max(Math.abs(x - middle.x), Math.abs(z - middle.z)) > REACH) {
            return false;
        }
        for (Plant b : bushes) {
            if (Math.max(Math.abs(b.x - x), Math.abs(b.z - z)) < 3) {
                return false;
            }
        }
        for (Middle o : others) {
            if (o.to(x, z) - middle.to(x, z) < APART) {   // (nearer its own middle by that much: so any two thickets' bushes are that far apart)
                return false;
            }
        }
        if (GrassFields.fromTrail(seed, x, z, 1) < OFF_TRAIL || DryGround.hollow(seed, x, z) < OFF_HOLLOW) {
            return false;
        }
        for (int corner = 0; corner < 4; corner++) {    // (a trail bends: none of its leaves over one either)
            if (GrassFields.fromTrail(seed, x - 1 + 2 * (corner & 1), z - 1 + (corner & 2), 1) < 0) {
                return false;
            }
        }
        return true;
    }

    /** A flame lily's root: right beside a bush's leaves, in its chunk, where it shows best from the trail. */
    private static @Nullable Plant lily(long seed, List<Plant> bushes, RandomSource random) {
        Plant best = null;
        double nearest = 99;
        for (Plant b : bushes) {
            for (int side = 0; side < 4; side++) {
                int along = random.nextInt(3) - 1, out = side < 2 ? 2 : -2, x = b.x + (side % 2 == 0 ? out : along), z = b.z + (side % 2 == 0 ? along : out);
                if (x >> 4 != b.x >> 4 || z >> 4 != b.z >> 4 || bushes.stream().anyMatch(o -> Math.max(Math.abs(o.x - x), Math.abs(o.z - z)) < 2)) {
                    continue;
                }
                double trail = GrassFields.fromTrail(seed, x, z, 1), score = trail + random.nextDouble();
                if (trail > 0.3 && score < nearest) {
                    nearest = score;
                    best = new Plant(x, z, Kind.FLAME_LILY);
                }
            }
        }
        return best;
    }
}
