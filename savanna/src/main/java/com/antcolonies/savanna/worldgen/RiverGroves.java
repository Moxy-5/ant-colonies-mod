package com.antcolonies.savanna.worldgen;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.jetbrains.annotations.Nullable;

import com.antcolonies.savanna.tree.river.RiverTreePlacer;
import com.antcolonies.savanna.tree.river.RiverTreeShape;
import com.antcolonies.savanna.tree.TreeStage;

/**
 * Where the highland rivers' five trees stand ({@code docs/plans/highland.md}, step 5), by the rule of the page the user approved ({@code
 * tools/drylands/highland/page.template.html}, "Neon's five trees in their places"): waterberry by the falls, fever trees by broad
 * water, willows over calm water, bushwillows on the banks, olives up on the gorge's rims. One try to every 5 by 5 blocks, each worked out
 * from the world's seed and the river's own numbers alone; of two too near each other the one with the better number stands, so
 * it is the same whichever chunk is made first. By Neon's order of rank a waterberry's number is always the best, then a fever tree's: they have few places.
 */
public final class RiverGroves {
    /** A tree's place: its column, the land's top block there, and its dice. {@code low}: down by the water. */
    public record Spot(RiverTreePlacer kind, int x, int z, int ground, boolean low, double roll, GiantTreeStructure.Pick pick) {
    }

    private static final int CELL = 5;
    /** How far from the water's edge they stand, and how far apart by the water and up on the rims. */
    private static final double NEAREST = 2, FARTHEST = 26, APART_LOW = 9, APART_HIGH = 14;
    /** How far out each way water is looked for, every other block. */
    private static final int LOOK = 10;
    /** How far out broad water is looked for, and how far from its edges its middle lies at least (a fever tree stands by it; the page looked only 10 out, where a tree on the bank never sees it). */
    private static final int LOOK_BROAD = 18;
    private static final double BROAD = 8;
    /** How high over the plain the land stands at least, in blocks. */
    private static final double UP = 2;
    /** One in so many is a young one, and how far grown (the page's). */
    private static final double YOUNG = 0.14, YOUNG_AGE = 0.4;
    /** The share of the tries by broad water that are fever trees, and how far from its edge at most (Neon: 3.8 to 7.5). */
    private static final double FEVER = 0.3, FEVER_AWAY = 7.5;
    private static final int[][] WAYS = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};

    private final HighlandRivers rivers;
    private final long seed;
    private final Map<Long, List<Spot>> tries = new HashMap<>();
    private final Map<Spot, Boolean> stands = new HashMap<>();

    /** For one chunk's question, or a few beside each other. */
    public RiverGroves(HighlandRivers rivers, long seed) {
        this.rivers = rivers;
        this.seed = seed;
    }

    private static long key(int cx, int cz) {
        return (long) cx << 32 | cz & 0xFFFFFFFFL;
    }

    /** The trees of one chunk. */
    public List<Spot> in(int cx, int cz) {
        List<Spot> out = new ArrayList<>();
        for (Spot spot : tries(cx, cz)) {
            if (stands(spot)) {
                out.add(spot);
            }
        }
        return out;
    }

    private static double apart(Spot spot) {
        return spot.low() ? APART_LOW : APART_HIGH;
    }

    /** No better one that stands is too near (each asks only better ones, so it comes to an end). */
    private boolean stands(Spot spot) {
        Boolean kept = stands.get(spot);
        if (kept != null) {
            return kept;
        }
        boolean free = true;
        for (int cx = spot.x() - 14 >> 4; cx <= spot.x() + 14 >> 4 && free; cx++) {
            for (int cz = spot.z() - 14 >> 4; cz <= spot.z() + 14 >> 4 && free; cz++) {
                for (Spot other : tries(cx, cz)) {
                    if (other.roll() < spot.roll() && Math.hypot(other.x() - spot.x(), other.z() - spot.z()) < Math.max(apart(spot), apart(other)) && stands(other)) {
                        free = false;
                        break;
                    }
                }
            }
        }
        stands.put(spot, free);
        return free;
    }

    private List<Spot> tries(int cx, int cz) {
        List<Spot> kept = tries.get(key(cx, cz));
        if (kept != null) {
            return kept;
        }
        List<Spot> out = new ArrayList<>();
        if (rivers.chunk(cx, cz) != null) {
            for (int a = Math.floorDiv(cx * 16, CELL); a * CELL < cx * 16 + 16; a++) {
                for (int b = Math.floorDiv(cz * 16, CELL); b * CELL < cz * 16 + 16; b++) {
                    int x = (int) Math.floor((a + roll(a, b, 71)) * CELL), z = (int) Math.floor((b + roll(a, b, 72)) * CELL);
                    Spot spot = x >> 4 == cx && z >> 4 == cz ? at(a, b, x, z) : null;
                    if (spot != null) {
                        out.add(spot);
                    }
                }
            }
        }
        tries.put(key(cx, cz), out);
        return out;
    }

    private double roll(int a, int b, int salt) {
        return DryGround.hash(seed, a, b, 5500 + salt);
    }

    private HighlandRivers.@Nullable Square square(int x, int z) {
        return rivers.chunk(x >> 4, z >> 4);
    }

    /** The water's level in a column, 0: none. */
    private int water(int x, int z) {
        HighlandRivers.Square s = square(x, z);
        return s == null ? 0 : s.water()[s.at(x, z)];
    }

    private @Nullable Spot at(int a, int b, int x, int z) {
        HighlandRivers.Square here = square(x, z);
        int i = here.at(x, z), ground = here.ground()[i];
        double away = here.away()[i], dice = roll(a, b, 73);
        if (away < NEAREST || away > FARTHEST || here.water()[i] != 0 || here.kind()[i] == HighlandRivers.ROCK || !rivers.raised(x, z, UP)) {
            return null;
        }
        int level = 0;
        boolean wild = false;
        double broad = 0, wx = 0, wz = 0;
        for (int q = 2; q <= LOOK_BROAD && (q <= LOOK || level > 0 && ground - level < 4 && !wild && dice < FEVER); q += 2) {
            for (int[] way : WAYS) {
                int px = x + way[0] * q, pz = z + way[1] * q, w = water(px, pz);
                if (w > 0) {
                    HighlandRivers.Square s = square(px, pz);
                    broad = Math.min(broad, s.away()[s.at(px, pz)]);
                    if (q > LOOK) {
                        continue;
                    }
                    level = level == 0 ? w : level;
                    wild |= foams(px, pz, w);
                    wx += way[0] / (double) q;
                    wz += way[1] / (double) q;
                }
            }
        }
        boolean low = level > 0 && ground - level < 4;
        RiverTreePlacer kind = low && wild ? RiverTreePlacer.WATERBERRY : low && broad < -BROAD && away < FEVER_AWAY && dice < FEVER ? RiverTreePlacer.FEVER_TREE
                : low && away < 5 && dice < 0.55 ? RiverTreePlacer.WILLOW : low && away < 9 ? RiverTreePlacer.BUSHWILLOW
                : away > 7 && dice < 0.22 ? RiverTreePlacer.OLIVE : null;
        if (kind == null || !firm(x, z, ground, kind == RiverTreePlacer.WATERBERRY)) {
            return null;
        }
        double form = roll(a, b, 74);
        long number = (long) (roll(a, b, 76) * 0xFFFFFFFFL);
        if (kind == RiverTreePlacer.WILLOW && (wx != 0 || wz != 0)) {
            number = over(number, Math.atan2(wz, wx));
        }
        GiantTreeStructure.Pick pick = form < YOUNG ? new GiantTreeStructure.Pick(kind.name(), kind.growing(number), YOUNG_AGE, TreeStage.LIVING)
                : new GiantTreeStructure.Pick(kind.name(), number, 1, kind.stands(number));
        return new Spot(kind, x, z, ground, low, roll(a, b, 77) + (kind == RiverTreePlacer.WATERBERRY ? 0 : kind == RiverTreePlacer.FEVER_TREE ? 1 : 2), pick);
    }

    /** A number like this one whose willow reaches out over the water (the best of eight). */
    private static long over(long number, double way) {
        long best = number, next = number;
        for (int i = 0; i < 8; i++) {
            if (Math.cos(RiverTreeShape.lean(next) - way) > Math.cos(RiverTreeShape.lean(best) - way)) {
                best = next;
            }
            next = next * 1103515245L + 12345 & 0xFFFFFFFFL;
        }
        return best;
    }

    /** Level ground a block out each way, dry; no drop right beside the trunk but for a waterberry, whose roots go down it. */
    private boolean firm(int x, int z, int ground, boolean drop) {
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                HighlandRivers.Square s = square(x + dx, z + dz);
                if (s == null || s.water()[s.at(x + dx, z + dz)] != 0) {
                    return false;
                }
                int step = s.ground()[s.at(x + dx, z + dz)] - ground;
                if (step > 1 || step < (drop ? -9 : dx == 0 || dz == 0 ? 0 : -1)) {
                    return false;
                }
            }
        }
        return true;
    }

    /** Whether a fall's spray reaches this column: foaming water within four blocks straight out (the page's, for its ferns). */
    boolean sprayed(int x, int z) {
        for (int[] way : WAYS) {
            for (int off = 1; off <= 4; off++) {
                int level = water(x + way[0] * off, z + way[1] * off);
                if (level > 0 && foams(x + way[0] * off, z + way[1] * off, level)) {
                    return true;
                }
            }
        }
        return false;
    }

    /** Whether water here is white with a fall's foam: higher water stands beside this pool's within a few blocks, the farther the higher it falls (the page's {@code finish}). */
    private boolean foams(int x, int z, int level) {
        for (int dx = -7; dx <= 7; dx++) {
            for (int dz = -7; dz <= 7; dz++) {
                if (water(x + dx, z + dz) != level) {
                    continue;
                }
                for (int[] way : WAYS) {
                    int drop = water(x + dx + way[0], z + dz + way[1]) - level;
                    int reach = (int) Math.min(9, 2 + drop * 0.7);
                    if (drop > 0 && Math.hypot(dx, dz) < (1 - 40 / 255.0) * (reach + 1)) {
                        return true;
                    }
                }
            }
        }
        return false;
    }
}
