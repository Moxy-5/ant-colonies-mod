package com.antcolonies.savanna.worldgen;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.stream.IntStream;

import com.antcolonies.savanna.tree.Forest;
import com.antcolonies.savanna.tree.TreeLife;
import com.antcolonies.savanna.tree.TreeStage;
import com.antcolonies.savanna.tree.leadwood.LeadwoodPlacer;
import com.antcolonies.savanna.tree.leadwood.LeadwoodShape;

import org.jetbrains.annotations.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

/**
 * Which dead trees stand where on the deadwood flats ({@code docs/plans/deadwood-flats.md}, step 2 and "Fuller flats"), asked of any
 * land: new land as the world's shape makes it ({@link DeadGroveStructure}) or the ground round a player ({@code
 * /antcolonies land grove}, {@code land flats}). The trees are leadwoods, whole, broken short or lying ({@code tree/leadwood}), which no
 * insect eats, and no other (the user, 2026-12-13: no umbrella or camel thorns on the flats).
 *
 * <p>There is one place for trees in each square of the structure set's grid ({@link #place}):
 * <ul>
 * <li><b>by an old river's line</b> it is a grove, its trees along both banks with the dry bed left open between them. The next
 * grove begins where this one ends, so from any of them the vanished river can be followed on (the user, 2026-12-13). Real:
 * leadwoods lined the rivers that no longer reach the pans, died when the water stayed away and have stood there for centuries
 * since, too dry to rot;</li>
 * <li><b>on the open pan</b> it is one tree alone, or two or three together, the first standing and the others mostly down, or
 * nothing.</li>
 * </ul>
 * Every tree stands nearer its own place's middle than any other's, by as much as it reaches ({@link #plan}), so no tree of one
 * place ever stands in one of another, with no place knowing what the others planned. The numbers are my picks.
 */
public final class DeadGroves {
    /** A grove's trees: from, to (fewer come to stand where the next grove begins or the land has no room). */
    public static final int FEWEST = 7, MOST = 10;
    /** A place this near an old river's line (blocks) is a grove, its middle moved onto the line. */
    static final int BY_RIVER = 44;
    /** How far a grove runs along its old river, either way of its middle, and how far off the line its banks' trees stand. */
    static final int ALONG = 40;
    public static final double BANK_FROM = 5, BANK_TO = 14;
    /** Of two groves with their middles nearer than this, the one lower in the grid stands. */
    static final int APART = 28;
    /** Of the places on the open pan: the share that holds anything, and of those the share with a single tree (the others two or three). */
    static final double OPEN = 0.45, ALONE = 0.5;
    /** How far off the first the others of two or three stand. */
    static final double BESIDE_FROM = 6, BESIDE_TO = 13;
    /** How deep in the flats (blocks, {@link Drylands#intoFlats}) the first lying and broken trees are found, and the whole ones (Neon's edge: one thing after another, 0 to 40). */
    public static final int FIRST = 12, WHOLE = 26;
    /** The share that lies: of a grove's trees and those alone, and of the others of two or three on the open pan. */
    static final double LYING = 0.28, LYING_BESIDE = 0.6;
    /** How uneven the ground may be under a standing foot. */
    static final int UNEVEN = 1;
    /** How much of a lying trunk the ground must hold: the rest of it may hang over ground one block lower. */
    static final double HELD = 0.6;
    private static final int TRIES = 16;
    /** Every tree counts as reaching at least this far, the slimmest broken one too: no two feet nearer than 6 blocks; and none reaches farther than this. */
    public static final double LEAST_REACH = 2.5, MOST_REACH = 7;
    /** No tree stands farther than this from its place's middle: a grove's, one on the open pan. */
    static final int GROVE_SPREAD = ALONG + 8, OPEN_SPREAD = 14;

    private DeadGroves() {
    }

    /** Where an old river ran: how far a column lies from its line and which way it bends ({@link RiverBends#read}). */
    @FunctionalInterface
    public interface OldRiver {
        RiverBends.Reading at(int x, int z);

        /** A river made up, for the command and the tests: {@code off} says how many blocks off its line a column lies. */
        static OldRiver of(java.util.function.ToDoubleBiFunction<Integer, Integer> off) {
            return (x, z) -> new RiverBends.Reading(off.applyAsDouble(x, z), (off.applyAsDouble(x + 4, z) - off.applyAsDouble(x - 4, z)) / 8,
                    (off.applyAsDouble(x, z + 4) - off.applyAsDouble(x, z - 4)) / 8, 0);
        }
    }

    /** The grid's place from a chunk: its middle (a grove's on its river's line), how many trees it wants, and the dice that go on. */
    public record Place(ChunkPos from, int x, int z, int trees, boolean grove, RandomSource random) {
        private boolean before(Place other) {
            return from.x < other.from.x || from.x == other.from.x && from.z < other.from.z;
        }

        private double to(int x, int z) {
            return Math.hypot(x - this.x, z - this.z);
        }

        private int spread() {
            return grove ? GROVE_SPREAD : OPEN_SPREAD;
        }

        /** Only a place with its middle nearer than this can have a tree in the way of one of this place's. */
        double reach() {
            return 2 * spread() + 2 * MOST_REACH + 1;
        }
    }

    /** The place from a chunk of the grid, by its dice and the old rivers alone. */
    public static Place place(RandomSource random, ChunkPos from, OldRiver rivers) {
        int x = from.getMinBlockX() + random.nextInt(16), z = from.getMinBlockZ() + random.nextInt(16);
        double[] line = onto(rivers, x, z);
        if (line == null) {
            int trees = random.nextDouble() >= OPEN ? 0 : random.nextDouble() < ALONE ? 1 : 2 + random.nextInt(2);
            return new Place(from, x, z, trees, false, random);
        }
        return new Place(from, (int) Math.round(line[0]), (int) Math.round(line[1]), FEWEST + random.nextInt(MOST - FEWEST + 1), true, random);
    }

    /** The spot of an old river's line nearest a column and the way straight off it ({x, z, ux, uz}); null with no line within {@link #BY_RIVER} blocks. */
    private static double @Nullable [] onto(OldRiver rivers, double x, double z) {
        double ux = 0, uz = 0, gone = 0;
        for (int step = 0; step < 2; step++) { // (the line bends: a second look from nearer by)
            RiverBends.Reading r = rivers.at((int) Math.round(x), (int) Math.round(z));
            double steep = Math.hypot(r.gx(), r.gz()), off = r.offset();
            if (steep < 1e-9 || (gone += Math.abs(off)) > BY_RIVER) {
                return null;
            }
            ux = r.gx() / steep;
            uz = r.gz() / steep;
            x -= ux * off;
            z -= uz * off;
        }
        return new double[] {x, z, ux, uz};
    }

    /** Of the places round this one ({@link Place#reach}), those that hold trees of their own; null where this one holds none or gives way to another. */
    public static @Nullable List<Place> others(Place place, List<Place> round) {
        if (place.trees() == 0 || givesWay(place, round)) {
            return null;
        }
        return round.stream().filter(o -> !o.from().equals(place.from()) && o.trees() > 0 && !givesWay(o, round)).toList();
    }

    private static boolean givesWay(Place place, List<Place> round) {
        return place.grove() && round.stream().anyMatch(o -> o.grove() && o.before(place) && o.to(place.x(), place.z()) < APART);
    }

    /** The land asked. */
    public interface Land {
        /** The first free block over the ground at a column; {@link Integer#MIN_VALUE} in water. */
        int free(int x, int z);

        /** How many blocks inside the flats a column lies, 0 or less where no dead tree may stand. */
        double into(int x, int z);

        /** Whether nothing else has this place (a termite mound). */
        boolean open(BoundingBox box);

        /** The land's height for fitting what lies on it. */
        TreePlacer.Ground ground();
    }

    /** A dead tree and where: its foot, its box (what lies round it too) and about how far it reaches. */
    public record Planned(GiantTreeStructure.Pick pick, BlockPos foot, BoundingBox box, double reach) {
    }

    /**
     * The trees of one place, none reaching into another; {@code others}: the places round it that hold trees ({@link #others}).
     * Fewer than it wants where the land has no room.
     *
     * <p>A tree that reaches {@code r} blocks stands {@code 2r + 1} blocks nearer this middle than any other. A tree of the other place
     * holds to the same, so the two feet are at least both their reaches and a block apart, whatever either place planned.
     */
    public static List<Planned> plan(Place place, OldRiver rivers, Land land, List<Place> others) {
        RandomSource random = place.random();
        List<Planned> out = new ArrayList<>();
        double[] line = place.grove() ? onto(rivers, place.x(), place.z()) : null;
        for (int i = 0; i < place.trees(); i++) {
            boolean beside = !place.grove() && place.trees() > 1, lies = random.nextDouble() < (beside ? i == 0 ? 0 : LYING_BESIDE : LYING);
            for (int tries = 0; tries < TRIES; tries++) {
                int[] at = line != null ? bank(random, rivers, place, line, i == 0 && tries < 4) : open(random, place, i == 0 ? tries : -1);
                if (at == null || place.to(at[0], at[1]) > place.spread()) {
                    continue;
                }
                int x = at[0], z = at[1];
                double into = land.into(x, z), room = others.stream().mapToDouble(o -> o.to(x, z) - place.to(x, z)).min().orElse(1e9);
                if (into < FIRST || room < 2 * LEAST_REACH + 1) {
                    continue;
                }
                if (out.stream().anyMatch(o -> Math.hypot(o.foot().getX() - x, o.foot().getZ() - z) < o.reach() + LEAST_REACH)) {
                    continue; // (asked before the ground is worked out, which costs the most)
                }
                Planned tree = tree(leadwood(random, lies, into >= WHOLE && !(beside && i > 0)), x, z, land);
                if (tree != null && room >= 2 * tree.reach() + 1 && out.stream().allMatch(o -> apart(o, tree)) && land.open(tree.box())) {
                    out.add(withLitter(tree, land));
                    break;
                }
            }
        }
        return out;
    }

    /** A spot on one of the two banks of a grove's river ({@code near}: by the grove's middle). */
    private static int @Nullable [] bank(RandomSource random, OldRiver rivers, Place place, double[] line, boolean near) {
        double along = near ? random.nextInt(5) - 2 : random.nextInt(2 * ALONG + 1) - ALONG;
        double off = (random.nextBoolean() ? 1 : -1) * (BANK_FROM + random.nextDouble() * (BANK_TO - BANK_FROM));
        double[] here = onto(rivers, place.x() - along * line[3], place.z() + along * line[2]);
        return here == null ? null : new int[] {(int) Math.round(here[0] + off * here[2]), (int) Math.round(here[1] + off * here[3])};
    }

    /** A spot on the open pan: by the place's middle for its first tree, farther off with each of its {@code tries}; round it for the others (-1). */
    private static int[] open(RandomSource random, Place place, int tries) {
        double way = random.nextDouble() * 2 * Math.PI, off = tries >= 0 ? 0.4 * tries * random.nextDouble() : BESIDE_FROM + random.nextDouble() * (BESIDE_TO - BESIDE_FROM);
        return new int[] {place.x() + (int) Math.round(off * Math.cos(way)), place.z() + (int) Math.round(off * Math.sin(way))};
    }

    private static boolean apart(Planned a, Planned b) {
        double dx = a.foot().getX() - b.foot().getX(), dz = a.foot().getZ() - b.foot().getZ();
        return dx * dx + dz * dz >= (a.reach() + b.reach() + 1) * (a.reach() + b.reach() + 1);
    }

    /** A leadwood by the dice: lying (into no tree book, so its pick is a dead young tree's, {@link GiantTreePiece#fallenYoung}) or standing; {@code whole}: a sentinel may stand here. */
    private static GiantTreeStructure.Pick leadwood(RandomSource random, boolean lies, boolean whole) {
        long seed = random.nextLong() & 0xFFFFFFFFL;
        while (!lies && !whole && LeadwoodShape.standing(seed) == LeadwoodShape.Form.SENTINEL) {
            seed = random.nextLong() & 0xFFFFFFFFL;
        }
        return lies ? new GiantTreeStructure.Pick(LeadwoodPlacer.KIND, seed, 0.3, TreeStage.FALLEN)
                : new GiantTreeStructure.Pick(LeadwoodPlacer.KIND, seed, 1, TreeStage.SHED);
    }

    /** The tree with its foot at a column, on the lowest ground round its trunk (a lying one on what holds it), or null: water, or ground too uneven for it. */
    private static @Nullable Planned tree(GiantTreeStructure.Pick pick, int x, int z, Land land) {
        if (GiantTreePiece.fallenYoung(pick)) {
            TreePlacer.Placed trunk = LeadwoodPlacer.trunk(pick.seed());
            int lies = lies(trunk, x, z, land);
            BlockPos foot = new BlockPos(x, lies, z);
            // (it is as wide as its wood on one side only: half its length is room enough round its middle)
            return lies == Integer.MIN_VALUE ? null : new Planned(pick, foot, trunk.box(foot), 4.5);
        }
        int lowest = Integer.MAX_VALUE, highest = Integer.MIN_VALUE;
        int[] xs = {x, x + 1, x - 1, x, x}, zs = {z, z, z, z + 1, z - 1};
        land.ground().warm(xs, zs);
        for (int i = 0; i < xs.length; i++) {
            int free = land.free(xs[i], zs[i]);
            if (free == Integer.MIN_VALUE) {
                return null;
            }
            lowest = Math.min(lowest, free);
            highest = Math.max(highest, free);
        }
        if (highest - lowest > UNEVEN) {
            return null;
        }
        BlockPos foot = new BlockPos(x, lowest, z);
        TreePlacer.Placed tree = TreePlacer.placed(pick.kind(), pick.seed(), pick.age(), pick.stage());
        double reach = Math.max(Math.max(-tree.minX(), tree.maxX()), Math.max(-tree.minZ(), tree.maxZ()));
        return new Planned(pick, foot, tree.box(foot), Math.clamp(reach, LEAST_REACH, MOST_REACH));
    }

    /** A tree that will stand, its box taking in what lies round it (asked last: it wants the ground under every piece). */
    private static Planned withLitter(Planned tree, Land land) {
        TreePlacer.Placed litter = GiantTreePiece.newLandLitter(tree.pick(), tree.foot(), land.ground());
        return litter.size() == 0 ? tree : new Planned(tree.pick(), tree.foot(), tree.box().encapsulate(litter.box(tree.foot())), tree.reach());
    }

    /** The land as it is now round a spot, for the command and the tests: flat out in the flats, nothing in the way. */
    public static Land here(ServerLevel level, BlockPos about) {
        TreePlacer.Ground ground = TreePlacer.ground(level, about);
        return new Land() {
            @Override
            public int free(int x, int z) {
                int free = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
                return level.getFluidState(new BlockPos(x, free - 1, z)).isEmpty() ? free : Integer.MIN_VALUE;
            }

            @Override
            public double into(int x, int z) {
                return Drylands.FLATS_DEEP;
            }

            @Override
            public boolean open(BoundingBox box) {
                return true;
            }

            @Override
            public TreePlacer.Ground ground() {
                return ground;
            }
        };
    }

    /** Puts a planned tree into a world that is there, as new land does: what lies round it, and the tree through the tree book. */
    public static void put(ServerLevel level, Planned tree) {
        GiantTreeStructure.Pick pick = tree.pick();
        TreePlacer.place(level, GiantTreePiece.litter(pick, tree.foot(), TreePlacer.ground(level, tree.foot())), tree.foot(), BoundingBox.infinite(), Block.UPDATE_CLIENTS);
        if (!GiantTreePiece.fallenYoung(pick)) {
            Forest forest = Forest.get(level);
            long today = Forest.today(level);
            Forest.Tree t = forest.add(new Forest.Tree(pick.kind(), tree.foot(), pick.seed(), pick.age(), pick.stage(), -1, today));
            TreePlacer.placed(pick.kind(), pick.seed(), TreeLife.shapeAge(pick.age()), pick.stage()); // (worked out now, so the book puts it at once)
            forest.update(level, t, today);
        }
    }

    /** One leadwood of a form at a spot, as {@link #plan} would stand it there; null where the ground will not have it. */
    public static @Nullable Planned one(RandomSource random, LeadwoodShape.Form form, BlockPos at, Land land) {
        long seed;
        do {
            seed = random.nextLong() & 0xFFFFFFFFL;
        } while (form != LeadwoodShape.Form.TRUNK && LeadwoodShape.standing(seed) != form);
        return tree(form == LeadwoodShape.Form.TRUNK ? new GiantTreeStructure.Pick(LeadwoodPlacer.KIND, seed, 0.3, TreeStage.FALLEN)
                : new GiantTreeStructure.Pick(LeadwoodPlacer.KIND, seed, 1, TreeStage.SHED), at.getX(), at.getZ(), land); // (its box without what lies round it)
    }

    /**
     * The height a lying trunk rests at with its middle over a column, or {@link Integer#MIN_VALUE} where it would not lie: it stays one
     * straight beam on the highest ground under it, held along {@link #HELD} of its length or more, so that with the rest an end
     * of it hangs over a step a block down, or its middle over a dip. No ground under it lower than that, none standing up into it.
     * (Until 2026-12-13 every block under it had to be level, and the flats' low steps turned most trunks away.)
     */
    private static int lies(TreePlacer.Placed trunk, int x, int z, Land land) {
        int[] under = IntStream.range(0, trunk.size()).filter(i -> trunk.ys()[i] == 0 && (trunk.xs()[i] + trunk.zs()[i] & 1) == 0).toArray();
        int[] xs = Arrays.stream(under).map(i -> x + trunk.xs()[i]).toArray(), zs = Arrays.stream(under).map(i -> z + trunk.zs()[i]).toArray();
        land.ground().warm(xs, zs);
        int high = Integer.MIN_VALUE, low = Integer.MAX_VALUE, held = 0;
        for (int i = 0; i < xs.length; i++) {
            int free = land.free(xs[i], zs[i]);
            held = free > high ? 1 : free == high ? held + 1 : held;
            high = Math.max(high, free);
            low = Math.min(low, free);
        }
        return low == Integer.MIN_VALUE || high - low > 1 || held < HELD * xs.length ? Integer.MIN_VALUE : high;
    }
}
