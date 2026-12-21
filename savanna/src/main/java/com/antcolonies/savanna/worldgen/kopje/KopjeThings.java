package com.antcolonies.savanna.worldgen.kopje;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.minecraft.core.BlockPos;

/**
 * What a kopje holds besides its rock and its trees ({@code docs/plans/rocky-steppe.md}, step 5), worked out from its numbers alone, so every
 * chunk of new land it crosses gets the same: its grotto's floor and walls ({@link Grotto}), the paintings on a sheltered wall and a rock gong
 * on a terrace. Numbers only; {@code KopjePlacer} puts them in. How many of each are my picks.
 *
 * <p>Real: San and older paintings (eland most of all, elephant, giraffe, and patterns) are on the walls of dry shelters lit from their mouths,
 * at a standing person's height, in Matobo by the thousand; rock gongs are slabs on kopje tops struck for centuries, their ringing spots
 * worn into cups (the Moru gong in the Serengeti). In the grotto: moss where the seep keeps it wet, maidenhair ferns in its light, a salt
 * crust where water dries on the shaded walls, and the roots of a fig above coming down through the roof to the water.
 */
public final class KopjeThings {
    /** The share of kopjes with paintings, and with a gong (of every size: a steppe of about 12 kopjes has 4 and 3). */
    static final double ART = 1.0 / 3, GONG = 0.25;
    /** The light a painting's wall has (sheltered, but lit by day from its mouth), the darkest a salt crust's, the least a fern needs. */
    private static final int ART_DIM = 9, ART_BRIGHT = 13, SALT_LIGHT = 11, FERN_LIGHT = 9;
    /** The most panels in a frieze, and the most roots under a fig. */
    private static final int PANELS = 3, ROOTS = 3;

    public enum Kind {
        /** Seep moss on the grotto's floor. */
        MOSS,
        /** A maidenhair fern on it. */
        FERN,
        /** A salt crust on its walls; {@code way}: the sides with a wall, one bit each of {@link KopjeShape#WAYS}. */
        SALT,
        /** A fig's root hanging from its roof; {@code which}: 0 its top, 1 the middle, 2 its tip. */
        ROOT,
        /** A painting; {@code way}: the side it faces (its wall behind it); {@code which}: eland, elephant, giraffe, spiral. */
        ART,
        /** A rock gong; {@code way}: the side it faces; {@code which}: low, middle, high. */
        GONG
    }

    /** One thing, at a cell counted from the kopje's foot. */
    public record Thing(Kind kind, int x, int y, int z, int way, int which) {
    }

    private KopjeThings() {
    }

    static List<Thing> of(Kopje k) {
        List<Thing> out = new ArrayList<>();
        LongOpenHashSet taken = new LongOpenHashSet();
        int[] light = Grotto.light(k, null);
        if (k.grotto != null) {
            grotto(k, k.grotto, light, out, taken);
        }
        art(k, light, out, taken);
        gong(k, out, taken);
        return List.copyOf(out);
    }

    private static void add(List<Thing> out, LongOpenHashSet taken, Thing t) {
        out.add(t);
        taken.add(BlockPos.asLong(t.x(), t.y(), t.z()));
    }

    // ---------------------------------------------------------------- the grotto

    private static void grotto(Kopje k, Grotto g, int[] light, List<Thing> out, LongOpenHashSet taken) {
        int seed = k.pick.seed();
        // the roots of a fig standing over it, down from its roof under the trunk
        for (KopjeTrees.Planted fig : k.trees()) {
            if (!fig.fig()) {
                continue;
            }
            List<long[]> under = new ArrayList<>();
            for (long f : g.floor()) {
                int x = BlockPos.getX(f), z = BlockPos.getZ(f), far = Math.max(Math.abs(x - fig.x()), Math.abs(z - fig.z()));
                if (far <= 2 && k.at(x, 0, z) == KopjeShape.AIR && !g.shaft(x, z) && roof(k, x, z) > 1 && roof(k, x, z) < k.tall) { // (no rock over it: nothing to hang from)
                    under.add(new long[] {f, far * 10 + (long) (9 * KopjeShape.hash2(x, z, seed + 601))});
                }
            }
            under.sort(Comparator.comparingLong(a -> a[1]));
            for (int i = 0; i < Math.min(ROOTS, under.size()); i++) {
                int x = BlockPos.getX(under.get(i)[0]), z = BlockPos.getZ(under.get(i)[0]), top = roof(k, x, z) - 1;
                int bottom = g.pool(x, z) || KopjeShape.hash2(x, z, seed + 602) < 0.5 ? 0 : 1;
                for (int y = top; y >= bottom; y--) {
                    add(out, taken, new Thing(Kind.ROOT, x, y, z, 0, y == top ? 0 : y == bottom ? 2 : 1));
                }
            }
        }
        // moss round the pool and in damp shade, ferns in its light
        for (long f : g.floor()) {
            int x = BlockPos.getX(f), z = BlockPos.getZ(f);
            if (g.pool(x, z) || k.at(x, 0, z) != KopjeShape.AIR || g.mouth.contains(f) || taken.contains(BlockPos.asLong(x, 0, z))) {
                continue;
            }
            int near = 99;
            for (long p : g.pool) {
                near = Math.min(near, Math.max(Math.abs(BlockPos.getX(p) - x), Math.abs(BlockPos.getZ(p) - z)));
            }
            int lit = Grotto.at(k, light, x, 0, z);
            double roll = KopjeShape.hash2(x, z, seed + 603);
            if (near == 1 || lit <= SALT_LIGHT && roll < 0.22) {
                add(out, taken, new Thing(Kind.MOSS, x, 0, z, 0, 0));
            } else if (near == 2 && lit >= FERN_LIGHT && roll < 0.45 && g.in(x, z) > 1) {
                add(out, taken, new Thing(Kind.FERN, x, 0, z, 0, 0));
            }
        }
        // salt where the seep dries on the shaded walls
        for (long c : g.hollow) {
            int x = BlockPos.getX(c), y = BlockPos.getY(c), z = BlockPos.getZ(c);
            if (y < 1 || y > 2 || k.at(x, y, z) != KopjeShape.AIR || g.shaft(x, z) || taken.contains(c) || Grotto.at(k, light, x, y, z) > SALT_LIGHT
                    || KopjeShape.fbm2(x * 0.5 + y * 0.7, z * 0.5 - y * 0.4, seed + 604) < 0.56) {
                continue;
            }
            int sides = 0;
            for (int w = 0; w < 4; w++) {
                sides |= k.at(x + KopjeShape.WAYS[w][0], y, z + KopjeShape.WAYS[w][1]) == KopjeShape.FULL ? 1 << w : 0;
            }
            if (sides != 0) {
                add(out, taken, new Thing(Kind.SALT, x, y, z, sides, 0));
            }
        }
    }

    /** The first cell of rock over a floor column (its roof), or the kopje's height where there is none. */
    private static int roof(Kopje k, int x, int z) {
        int y = 0;
        while (y < k.tall && k.at(x, y, z) == KopjeShape.AIR) {
            y++;
        }
        return y;
    }

    // ---------------------------------------------------------------- the paintings

    private static void art(Kopje k, int[] light, List<Thing> out, LongOpenHashSet taken) {
        int seed = k.pick.seed();
        if (KopjeShape.hash2(8, 605, seed) >= ART) {
            return;
        }
        // a wall at a standing person's height, sheltered by rock over it, lit from outside, dry
        List<int[]> walls = new ArrayList<>();
        for (int x = -k.half; x < k.half; x++) {
            for (int z = -k.half; z < k.half; z++) {
                for (int y = 1; y <= 2; y++) {
                    int w = wall(k, light, taken, x, y, z);
                    if (w >= 0) {
                        double good = -Math.abs(Grotto.at(k, light, x, y, z) - 11) + (y == 1 ? 1.5 : 0) + KopjeShape.hash2(x * 3 + y, z, seed + 606);
                        walls.add(new int[] {x, y, z, w, (int) (100 * good)});
                    }
                }
            }
        }
        if (walls.isEmpty()) {
            return;
        }
        walls.sort(Comparator.comparingInt((int[] a) -> -a[4]).thenComparingInt(a -> a[0]).thenComparingInt(a -> a[2]).thenComparingInt(a -> a[1]));
        int[] first = walls.get(0);
        int faces = first[3], ax = -KopjeShape.WAYS[faces][1], az = KopjeShape.WAYS[faces][0]; // (along the wall)
        add(out, taken, new Thing(Kind.ART, first[0], first[1], first[2], faces, motif(first[0], first[1], first[2], seed)));
        int panels = 1;
        for (int side : new int[] {1, -1}) {
            for (int step = 1; step < PANELS && panels < PANELS; step++) {
                int x = first[0] + side * step * ax, z = first[2] + side * step * az;
                if (wall(k, light, taken, x, first[1], z) != faces || KopjeShape.hash2(x, z, seed + 607) > 0.6) {
                    break;
                }
                add(out, taken, new Thing(Kind.ART, x, first[1], z, faces, motif(x, first[1], z, seed)));
                panels++;
            }
        }
    }

    /** Eland most of all, as in the real shelters. */
    private static int motif(int x, int y, int z, int seed) {
        double roll = KopjeShape.hash3(x, y, z, seed + 608);
        return roll < 0.4 ? 0 : roll < 0.6 ? 1 : roll < 0.8 ? 2 : 3;
    }

    /** The side a painting at a cell would face (its wall behind it), or -1 where none goes. */
    private static int wall(Kopje k, int[] light, LongOpenHashSet taken, int x, int y, int z) {
        if (k.at(x, y, z) != KopjeShape.AIR || k.top(x, z) <= y || taken.contains(BlockPos.asLong(x, y, z))) {
            return -1;
        }
        int lit = Grotto.at(k, light, x, y, z);
        if (lit < ART_DIM || lit > ART_BRIGHT) {
            return -1;
        }
        Grotto g = k.grotto;
        if (g != null && (g.shaft(x, z) || g.pool(x, z))) {
            return -1;
        }
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                for (int dy = -1; dy <= 1; dy++) {
                    if (k.at(x + dx, y + dy, z + dz) == KopjeShape.WATER) {
                        return -1; // (dry walls only)
                    }
                }
            }
        }
        for (int w = 0; w < 4; w++) {
            int bx = x - KopjeShape.WAYS[w][0], bz = z - KopjeShape.WAYS[w][1];
            if (k.at(bx, y, bz) == KopjeShape.FULL && k.at(x + KopjeShape.WAYS[w][0], y, z + KopjeShape.WAYS[w][1]) == KopjeShape.AIR) {
                return w;
            }
        }
        return -1;
    }

    // ---------------------------------------------------------------- the gong

    private static void gong(Kopje k, List<Thing> out, LongOpenHashSet taken) {
        int seed = k.pick.seed();
        if (KopjeShape.hash2(9, 609, seed) >= GONG) {
            return;
        }
        LongOpenHashSet wood = new LongOpenHashSet();
        for (KopjeTrees.Planted t : k.trees()) {
            if (t.fig()) {
                KopjeTrees.wood(wood, t.pick(), t.x(), t.y(), t.z());
                t.soil().forEach(p -> wood.add(p.asLong()));
            }
        }
        List<int[]> spots = k.standing(wood);
        LongOpenHashSet at = new LongOpenHashSet();
        spots.forEach(s -> at.add(BlockPos.asLong(s[0], s[1], s[2])));
        int[] best = null;
        double good = -1;
        for (int[] s : spots) {
            int x = s[0], y = s[1] / 2, z = s[2];
            if (s[1] % 2 != 0 || k.top(x, z) != y - 1 || k.at(x, y - 1, z) != KopjeShape.FULL || taken.contains(BlockPos.asLong(x, y, z))
                    || wood.contains(BlockPos.asLong(x, y, z)) || wood.contains(BlockPos.asLong(x, y + 1, z))) {
                continue;
            }
            int level = 0;
            for (int[] d : KopjeShape.WAYS) {
                level += at.contains(BlockPos.asLong(x + d[0], s[1], z + d[1])) ? 1 : 0;
            }
            if (level < 3) {
                continue; // (a terrace, not a lip)
            }
            double g = y + 4 * KopjeShape.hash2(x, z, seed + 610);
            if (g > good) {
                good = g;
                best = new int[] {x, y, z};
            }
        }
        if (best != null) {
            add(out, taken, new Thing(Kind.GONG, best[0], best[1], best[2], (int) (4 * KopjeShape.hash2(1, 611, seed)), (int) (3 * KopjeShape.hash2(2, 611, seed))));
        }
    }
}
