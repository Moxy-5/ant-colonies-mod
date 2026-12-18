package com.antcolonies.savanna.worldgen.kopje;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import org.jetbrains.annotations.Nullable;

import com.antcolonies.savanna.tree.TreeShapes;
import com.antcolonies.savanna.tree.TreeStage;
import com.antcolonies.savanna.tree.cube.RockRoots;
import com.antcolonies.savanna.tree.steppe.FigRoots;
import com.antcolonies.savanna.tree.steppe.SteppeTreeShape;
import com.antcolonies.savanna.tree.steppe.SteppeTreeShape.Form;
import com.antcolonies.savanna.tree.steppe.SteppeTreeShape.Shape;
import com.antcolonies.savanna.tree.steppe.SteppeTreeShape.Tree;
import com.antcolonies.savanna.worldgen.GiantTreeStructure;

import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.minecraft.core.BlockPos;

/**
 * The trees of a kopje ({@code docs/plans/rocky-steppe.md}, step 4), worked out from its numbers alone, so every chunk of new
 * land it crosses gets the same: rock figs up on its ledges, in a pocket of grit with their roots poured down the face,
 * and corkwoods on the soil at its foot, a leaning one leaning off the rock. How many of each are my picks.
 */
public final class KopjeTrees {
    /** The share of heroes with a fig, of those with a second one, and of tors with a small one. */
    private static final double HERO_FIG = 0.7, SECOND_FIG = 0.3, TOR_FIG = 0.35;
    /** A fig's ledge: how high over the kopje's foot at least, how many of the eight columns round its trunk lie level with it. */
    private static final int LEAST_HIGH = 2, LEDGE = 4;
    /** How far apart two figs of a kopje stand, how far a corkwood keeps off a fig and off another, how far off the rock it stands. */
    private static final double FIGS_APART = 9, OFF_FIG = 6, CORKWOODS_APART = 6.5, FROM_ROCK = 2.5, TO_ROCK = 6.5;
    /** How much of a fig's crown, and of its boughs, may be lost in the rock beside it (it presses up to a wall); a corkwood stands clear. */
    private static final double LOST = 0.35, LOST_WOOD = 0.12;
    /** How many places, and how many trees at each, are tried. */
    private static final int PLACES = 10, TRIES = 6, CORKWOOD_PLACES = 40;
    /** The share of the spots a player gets to on a kopje that its figs must leave open to them. */
    private static final double PASSABLE = 0.85;
    /** How far round a corkwood's foot its grit reaches. */
    private static final double GRIT = 1.7;
    /** How much better a ledge over a grotto suits a fig. */
    private static final int OVER_GROTTO = 30;
    /** No corkwood stands this near the line straight out of a grotto's mouth. */
    private static final int BEFORE_MOUTH = 7;
    private static final int[][] RING = {{1, 0}, {1, 1}, {0, 1}, {-1, 1}, {-1, 0}, {-1, -1}, {0, -1}, {1, -1}};

    private KopjeTrees() {
    }

    /**
     * One of its trees, its foot counted from the kopje's: a fig's {@code y} is where its trunk starts, its {@code roots} lie
     * over the rock (quarters from its own foot) and its {@code soil} is the grit under it; a corkwood's {@code y} is the land's own to say.
     */
    public record Planted(GiantTreeStructure.Pick pick, int x, int y, int z, LongOpenHashSet roots, List<BlockPos> soil) {
        public boolean fig() {
            return pick.kind().equals(Tree.ROCK_FIG.kind);
        }
    }

    /** Whether the land at a column is a corkwood's grit. */
    static boolean grit(Kopje k, int x, int z) {
        for (Planted t : k.trees()) {
            if (!t.fig() && Math.hypot(t.x() - x, t.z() - z) < GRIT) {
                return true;
            }
        }
        return false;
    }

    static List<Planted> of(Kopje k) {
        int seed = k.pick.seed();
        boolean hero = k.pick.kind().hero;
        List<Planted> out = new ArrayList<>();
        int figs = KopjeShape.hash2(1, 901, seed) >= (hero ? HERO_FIG : TOR_FIG) ? 0 : hero && KopjeShape.hash2(2, 901, seed) < SECOND_FIG ? 2 : 1;
        if (figs > 0) {
            List<int[]> ledges = ledges(k);
            for (int i = 0; i < figs; i++) {
                Planted fig = fig(k, ledges, out, i);
                if (fig == null) {
                    break;
                }
                out.add(fig);
            }
        }
        int corkwoods = (hero ? 1 : 0) + (int) (3 * KopjeShape.hash2(3, 901, seed));
        for (int i = 0, tries = 0; i < corkwoods && tries < CORKWOOD_PLACES; tries++) {
            Planted tree = corkwood(k, out, tries);
            if (tree != null) {
                out.add(tree);
                i++;
            }
        }
        return List.copyOf(out);
    }

    // ---------------------------------------------------------------- the figs

    private static boolean floor(Kopje k, int x, int y, int z) {
        byte s = k.at(x, y, z);
        return (s == KopjeShape.FULL || s == KopjeShape.SOIL) && k.at(x, y + 1, z) == KopjeShape.AIR;
    }

    /** The ledges a trunk may stand on ({x, its foot's y, z, how well it suits}), the best first: under open sky, a drop beside it, room to pass round it. */
    private static List<int[]> ledges(Kopje k) {
        List<int[]> out = new ArrayList<>();
        for (int x = -k.half; x < k.half; x++) {
            for (int z = -k.half; z < k.half; z++) {
                int y = k.top(x, z);
                if (y < LEAST_HIGH || !floor(k, x, y, z)) {
                    continue;
                }
                // round the trunk: the columns level with it, all joined to each other round it
                int level = 0, runs = 0, wall = 0;
                for (int i = 0; i < 8; i++) {
                    boolean here = floor(k, x + RING[i][0], y, z + RING[i][1]), before = floor(k, x + RING[(i + 7) % 8][0], y, z + RING[(i + 7) % 8][1]);
                    level += here ? 1 : 0;
                    runs += here && !before ? 1 : 0;
                    wall += k.top(x + RING[i][0], z + RING[i][1]) > y ? 1 : 0;
                }
                boolean pocket = k.at(x, y, z) == KopjeShape.SOIL; // (Neon's own place for one, narrow as it may be)
                if (level < (pocket ? 1 : LEDGE) || runs > 1 || wall > (pocket ? 5 : 3)) {
                    continue;
                }
                int drop = 0;
                for (int[] way : KopjeShape.WAYS) {
                    for (int d = 1; d <= 3; d++) {
                        int top = k.top(x + d * way[0], z + d * way[1]);
                        if (top <= y - 3) {
                            drop += Math.min(8, y - top) * (4 - d);
                            break;
                        }
                        if (top > y) {
                            break;
                        }
                    }
                }
                if (drop > 0) {
                    out.add(new int[] {x, y + 1, z, drop + (pocket ? 24 : 0) + (overGrotto(k, x, z) ? OVER_GROTTO : 0) + (int) (12 * KopjeShape.hash2(x * 7 + y, z * 11, k.pick.seed() + 902))});
                }
            }
        }
        out.sort(Comparator.comparingInt((int[] a) -> -a[3]).thenComparingInt(a -> a[0]).thenComparingInt(a -> a[2]));
        return out;
    }

    /**
     * Whether a ledge stands over a kopje's grotto: a fig takes such a place first (step 5; real: figs root where water seeps through the
     * rock's joints, and send their roots down through them to it).
     */
    private static boolean overGrotto(Kopje k, int x, int z) {
        if (k.grotto == null) {
            return false;
        }
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                if (k.grotto.floor(x + dx, z + dz)) {
                    return true;
                }
            }
        }
        return false;
    }

    /** A fig that would do, where, and how well. */
    private record Spot(GiantTreeStructure.Pick pick, int[] at, double good) {
    }

    /** The blocks a tree's wood takes up, counted from the kopje's foot. */
    static void wood(LongOpenHashSet to, GiantTreeStructure.Pick pick, int x, int y, int z) {
        for (long c : SteppeTreeShape.at(Tree.ROCK_FIG, pick.seed(), pick.age()).wood()) {
            to.add(BlockPos.asLong(x + (BlockPos.getX(c) >> 2), y + (BlockPos.getY(c) >> 2), z + (BlockPos.getZ(c) >> 2)));
        }
    }

    /** Whether a player still climbs as high, and to nearly as much of it, with its figs ({@link Kopje#climbed}). */
    static boolean passable(int[] free, int[] now) {
        return now[2] >= free[2] && now[1] >= PASSABLE * free[1];
    }

    private static @Nullable Planted fig(Kopje k, List<int[]> ledges, List<Planted> others, int which) {
        boolean hero = k.pick.kind().hero;
        double age = hero ? TreeShapes.GROWN : 0.4 + 0.05 * (int) (7 * KopjeShape.hash2(4 + which, 901, k.pick.seed()));
        List<Spot> spots = new ArrayList<>();
        List<int[]> tried = new ArrayList<>();
        for (int[] at : ledges) {
            if (tried.size() >= PLACES) {
                break;
            }
            if (tried.stream().anyMatch(t -> Math.hypot(t[0] - at[0], t[2] - at[2]) < 2.5) || others.stream().anyMatch(t -> Math.hypot(t.x() - at[0], t.z() - at[2]) < FIGS_APART)) {
                continue;
            }
            tried.add(at);
            RockRoots.Rock rock = rock(k, at);
            for (int i = 0; i < TRIES; i++) {
                long number = number(k, 100 * which + 10 * tried.size() + i);
                long seed = hero ? number : SteppeTreeShape.growing(Tree.ROCK_FIG, number);
                int down = FigRoots.ROOTS.down(seed, age, rock);
                double lost = down == 0 ? 1 : lost(k, SteppeTreeShape.at(Tree.ROCK_FIG, seed, age), at[0], at[1], at[2], LOST_WOOD);
                double good = lost > LOST || shades(k, SteppeTreeShape.at(Tree.ROCK_FIG, seed, age), at[0], at[1], at[2]) ? 0 : down + at[3] / 8.0 - 20 * lost;
                if (good > 0) {
                    spots.add(new Spot(new GiantTreeStructure.Pick(Tree.ROCK_FIG.kind, seed, age, TreeStage.LIVING), at, good));
                }
            }
        }
        spots.sort(Comparator.comparingDouble((Spot s) -> -s.good())); // (as good: the one tried first)
        Spot spot = null;
        LongOpenHashSet stood = new LongOpenHashSet();
        others.forEach(t -> wood(stood, t.pick(), t.x(), t.y(), t.z()));
        int[] free = spots.isEmpty() ? null : k.climbed();
        for (Spot s : spots) {
            LongOpenHashSet wood = new LongOpenHashSet(stood);
            wood(wood, s.pick(), s.at()[0], s.at()[1], s.at()[2]);
            if (passable(free, k.climbed(wood))) {
                spot = s;
                break;
            }
        }
        if (spot == null) {
            return null;
        }
        GiantTreeStructure.Pick best = spot.pick();
        int[] on = spot.at();
        // its pocket: the grit under its trunk and its flares
        LongOpenHashSet under = new LongOpenHashSet();
        SteppeTreeShape.at(Tree.ROCK_FIG, best.seed(), age).wood().forEach((long c) -> {
            if (BlockPos.getY(c) == 0) {
                under.add(BlockPos.asLong(BlockPos.getX(c) >> 2, -1, BlockPos.getZ(c) >> 2));
            }
        });
        List<BlockPos> soil = new ArrayList<>();
        for (long c : under) {
            BlockPos at = new BlockPos(on[0] + BlockPos.getX(c), on[1] - 1, on[2] + BlockPos.getZ(c));
            if (k.at(at.getX(), at.getY(), at.getZ()) == KopjeShape.FULL) {
                soil.add(at);
            }
        }
        return new Planted(best, on[0], on[1], on[2], FigRoots.ROOTS.cells(best.seed(), age, rock(k, on)), soil);
    }

    /** A kopje's rock as the roots of a fig standing there meet it. */
    private static RockRoots.Rock rock(Kopje k, int[] foot) {
        return new RockRoots.Rock() {
            @Override
            public boolean open(int x, int y, int z) {
                return foot[1] + y >= 0 && k.at(foot[0] + x, foot[1] + y, foot[2] + z) == KopjeShape.AIR
                        && (k.grotto == null || !k.grotto.shaft(foot[0] + x, foot[2] + z)); // (never down a grotto's skylight)
            }

            @Override
            public boolean whole(int x, int y, int z) {
                byte s = k.at(foot[0] + x, foot[1] + y, foot[2] + z);
                return foot[1] + y < 0 || s == KopjeShape.FULL || s == KopjeShape.SOIL;
            }
        };
    }

    /**
     * Whether any of a tree's wood or leaves would stand over a grotto's skylight ({@link Grotto}): its sunbeam must come down whole, for
     * daylight weakens a step a block once anything has dimmed it, and the grotto's floor would be dark enough for monsters.
     */
    private static boolean shades(Kopje k, Shape shape, int x, int y, int z) {
        if (k.grotto == null || k.grotto.shafts.isEmpty()) {
            return false;
        }
        for (long c : shape.wood()) {
            if (k.grotto.shaft(x + (BlockPos.getX(c) >> 2), z + (BlockPos.getZ(c) >> 2))) {
                return true;
            }
        }
        for (long l : shape.leaves().keySet()) {
            if (k.grotto.shaft(x + BlockPos.getX(l), z + BlockPos.getZ(l))) {
                return true;
            }
        }
        for (long l : shape.hanging()) {
            if (k.grotto.shaft(x + BlockPos.getX(l), z + BlockPos.getZ(l))) {
                return true;
            }
        }
        return false;
    }

    /** The share of a tree's leaves with no room in the rock; all of it where its trunk has none, or more than {@code most} of its wood. */
    private static double lost(Kopje k, Shape shape, int x, int y, int z, double most) {
        int lost = 0;
        for (long c : shape.wood()) {
            if (k.at(x + (BlockPos.getX(c) >> 2), y + (BlockPos.getY(c) >> 2), z + (BlockPos.getZ(c) >> 2)) != KopjeShape.AIR) {
                lost++;
                if (lost > most * shape.wood().size() || BlockPos.getY(c) < 8 || shape.trunk().contains(c)) {
                    return 1;
                }
            }
        }
        lost = 0;
        for (long l : shape.leaves().keySet()) {
            lost += k.at(x + BlockPos.getX(l), y + BlockPos.getY(l), z + BlockPos.getZ(l)) != KopjeShape.AIR ? 1 : 0;
        }
        return lost / (double) Math.max(1, shape.leaves().size());
    }

    private static long number(Kopje k, int which) {
        return (k.pick.seed() * 7919L + k.pick.kind().ordinal() * 104729L + which * 15485863L) & 0xFFFFFFFFL;
    }

    // ---------------------------------------------------------------- the corkwoods

    private static @Nullable Planted corkwood(Kopje k, List<Planted> others, int tries) {
        int seed = k.pick.seed();
        double way = 2 * Math.PI * KopjeShape.hash2(tries, 911, seed), far = k.half * (0.25 + 0.75 * KopjeShape.hash2(tries, 912, seed));
        int x = (int) Math.floor(far * Math.cos(way)), z = (int) Math.floor(far * Math.sin(way));
        double off = k.off(x, z);
        if (Math.max(Math.abs(x), Math.abs(z)) > k.half - 2 || off < FROM_ROCK || off > TO_ROCK || k.top(x, z) >= 0
                || others.stream().anyMatch(t -> Math.hypot(t.x() - x, t.z() - z) < (t.fig() ? OFF_FIG : CORKWOODS_APART))) {
            return null;
        }
        int[] before = k.grotto == null ? null : k.grotto.before(x, z);
        if (before != null && Math.abs(before[1]) <= BEFORE_MOUTH) {
            return null; // (never before its mouth: it is to be seen from the plain, and the land there is levelled)
        }
        boolean little = KopjeShape.hash2(tries, 913, seed) < 0.25; // (one in four still growing up)
        double age = little ? 0.1 + 0.05 * (int) (9 * KopjeShape.hash2(tries, 914, seed)) : TreeShapes.GROWN;
        double awayX = k.off(x + 1, z) - k.off(x - 1, z), awayZ = k.off(x, z + 1) - k.off(x, z - 1);
        for (int i = 0; i < 8; i++) {
            long number = number(k, 1000 + 10 * tries + i), tree = little ? SteppeTreeShape.growing(Tree.CORKWOOD, number) : number;
            if (SteppeTreeShape.form(Tree.CORKWOOD, tree) == Form.FORM_B) {
                double lean = SteppeTreeShape.lean(tree);
                if (Math.cos(lean) * awayX + Math.sin(lean) * awayZ < 0.75 * Math.hypot(awayX, awayZ)) {
                    continue; // it would lean in over the rock
                }
            }
            Shape shape = SteppeTreeShape.at(Tree.CORKWOOD, tree, age);
            if (lost(k, shape, x, 0, z, 0) < 0.1 && lost(k, shape, x, 2, z, 0) < 0.1 && !shades(k, shape, x, 0, z) && !shades(k, shape, x, 2, z)) { // (the land may lie a little over the kopje's foot)
                TreeStage stage = !little && SteppeTreeShape.dead(Tree.CORKWOOD, tree) ? TreeStage.SHED : TreeStage.LIVING;
                return new Planted(new GiantTreeStructure.Pick(Tree.CORKWOOD.kind, tree, age, stage), x, 0, z, new LongOpenHashSet(), List.of());
            }
        }
        return null;
    }
}
