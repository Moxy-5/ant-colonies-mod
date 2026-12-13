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

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

/**
 * Which dead trees stand where on the deadwood flats ({@code docs/plans/deadwood-flats.md}, step 2), asked of any land: new
 * land as the world's shape makes it ({@link DeadGroveStructure}) or the ground round a player ({@code /antcolonies land
 * grove}). The trees are leadwoods, whole, broken short or lying ({@code tree/leadwood}), which no insect eats, and here
 * and there a dead camel thorn, termite food. Real: leadwoods and camel thorns lined the rivers that no longer reach the
 * pans, died when the water stayed away and have stood there for centuries since, too dry to rot. The numbers are my picks.
 */
public final class DeadGroves {
    /** A grove's trees: from, to. */
    public static final int FEWEST = 3, MOST = 7;
    /** How far a grove runs along its old river, either way of its middle, and how far off its line. */
    static final int ALONG = 34, ACROSS = 13;
    /** How deep in the flats (blocks, {@link Drylands#intoFlats}) the first lying and broken trees are found, and the whole ones (Neon's edge: one thing after another, 0 to 40). */
    public static final int FIRST = 12, WHOLE = 26;
    /** Of a grove's trees: the share that is a dead camel thorn, and a lying leadwood; the others stand. */
    static final double CAMEL = 0.28, LYING = 0.2;
    /** At most this many dead camel thorns in one grove (their crowns are wide). */
    static final int MOST_CAMELS = 2;
    /** Their size: young big trees, so the leadwoods are not lost among them. */
    static final double CAMEL_FROM = 0.5, CAMEL_TO = 0.78;
    /** How uneven the ground may be under a standing foot, and under what lies. */
    static final int UNEVEN = 1;
    private static final int TRIES = 10;
    /** No tree reaches less far than this, so nearer than that to another's reach there is no room. */
    private static final double LEAST_REACH = 2;

    private DeadGroves() {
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
     * The trees of one grove round ({@code mx, mz}), its first near the middle, the others along the old river ({@code
     * alongX, alongZ}: its way there), none reaching into another; {@code count} 1: a tree standing alone. Fewer where the
     * land has no room.
     */
    public static List<Planned> plan(RandomSource random, int mx, int mz, double alongX, double alongZ, int count, Land land) {
        List<Planned> out = new ArrayList<>();
        int camels = 0;
        for (int i = 0; i < count; i++) {
            double roll = random.nextDouble();
            boolean camel = roll < CAMEL && camels < MOST_CAMELS, lies = !camel && roll < CAMEL + LYING;
            for (int tries = 0; tries < TRIES; tries++) {
                double along = i == 0 ? random.nextInt(5) - 2 : random.nextInt(2 * ALONG + 1) - ALONG, across = i == 0 ? 0 : random.nextInt(2 * ACROSS + 1) - ACROSS;
                int x = mx + (int) Math.round(along * alongX - across * alongZ), z = mz + (int) Math.round(along * alongZ + across * alongX);
                double into = land.into(x, z);
                if (into < FIRST) {
                    continue;
                }
                if (out.stream().anyMatch(o -> Math.hypot(o.foot().getX() - x, o.foot().getZ() - z) < o.reach() + LEAST_REACH)) {
                    continue; // (asked before the ground is worked out, which costs the most)
                }
                Planned tree = tree(camel ? camel(random) : leadwood(random, lies, into >= WHOLE), x, z, land);
                if (tree != null && out.stream().allMatch(o -> apart(o, tree)) && land.open(tree.box())) {
                    out.add(withLitter(tree, land));
                    camels += camel ? 1 : 0;
                    break;
                }
            }
        }
        return out;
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

    /** A dead camel thorn: standing with its boughs, half of them broken off, or down. */
    private static GiantTreeStructure.Pick camel(RandomSource random) {
        double age = Math.round((CAMEL_FROM + (CAMEL_TO - CAMEL_FROM) * random.nextDouble()) * 100) / 100.0;
        TreeStage stage = new TreeStage[] {TreeStage.SNAG, TreeStage.SHED, TreeStage.FALLEN}[random.nextInt(3)];
        return new GiantTreeStructure.Pick("camel_thorn_v2", random.nextLong() & 0xFFFFFFFFL, age, stage);
    }

    /** The tree with its foot at a column, on the lowest ground round its trunk, or null: water, or ground too uneven for it. */
    private static Planned tree(GiantTreeStructure.Pick pick, int x, int z, Land land) {
        boolean trunk = GiantTreePiece.fallenYoung(pick);
        int round = pick.kind().equals(LeadwoodPlacer.KIND) ? 1 : 3, lowest = Integer.MAX_VALUE, highest = Integer.MIN_VALUE;
        int[] xs = {x, x + round, x - round, x, x}, zs = {z, z, z, z + round, z - round};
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
        TreePlacer.Placed tree = trunk ? LeadwoodPlacer.trunk(pick.seed()) : TreePlacer.placed(pick.kind(), pick.seed(), pick.age(), pick.stage());
        if (tree.lying() != null && !level(tree, foot, trunk ? 0 : UNEVEN, land)) {
            return null;
        }
        double reach = Math.max(Math.max(-tree.minX(), tree.maxX()), Math.max(-tree.minZ(), tree.maxZ()));
        // (a lying one is as wide as its wood on one side only: half its length is room enough round its middle)
        return new Planned(pick, foot, tree.box(foot), trunk ? 4.5 : Math.min(reach, 12));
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
            t.onFlats = true;
            TreePlacer.placed(pick.kind(), pick.seed(), TreeLife.shapeAge(pick.age()), pick.stage()); // (worked out now, so the book puts it at once)
            forest.update(level, t, today);
        }
    }

    /** One leadwood of a form at a spot, as {@link #plan} would stand it there; null where the ground will not have it. */
    public static Planned one(RandomSource random, LeadwoodShape.Form form, BlockPos at, Land land) {
        long seed;
        do {
            seed = random.nextLong() & 0xFFFFFFFFL;
        } while (form != LeadwoodShape.Form.TRUNK && LeadwoodShape.standing(seed) != form);
        return tree(form == LeadwoodShape.Form.TRUNK ? new GiantTreeStructure.Pick(LeadwoodPlacer.KIND, seed, 0.3, TreeStage.FALLEN)
                : new GiantTreeStructure.Pick(LeadwoodPlacer.KIND, seed, 1, TreeStage.SHED), at.getX(), at.getZ(), land); // (its box without what lies round it)
    }

    /** Whether the land under what lies is within {@code uneven} of its foot's, every second column of it. */
    private static boolean level(TreePlacer.Placed tree, BlockPos foot, int uneven, Land land) {
        int[] under = IntStream.range(0, tree.size()).filter(i -> tree.lying().slice()[i] >= 0 && tree.ys()[i] == 0 && (tree.xs()[i] + tree.zs()[i] & 1) == 0).toArray();
        land.ground().warm(Arrays.stream(under).map(i -> foot.getX() + tree.xs()[i]).toArray(), Arrays.stream(under).map(i -> foot.getZ() + tree.zs()[i]).toArray());
        for (int i : under) {
            int free = land.free(foot.getX() + tree.xs()[i], foot.getZ() + tree.zs()[i]);
            if (free == Integer.MIN_VALUE || Math.abs(free - foot.getY()) > uneven) {
                return false;
            }
        }
        return true;
    }
}
