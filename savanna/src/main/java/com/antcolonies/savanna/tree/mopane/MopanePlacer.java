package com.antcolonies.savanna.tree.mopane;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import com.antcolonies.savanna.block.LeafLitterBlock;
import com.antcolonies.savanna.block.MistletoeBlock;
import com.antcolonies.savanna.block.MopaneLeavesBlock;
import com.antcolonies.savanna.block.RubbedLogBlock;
import com.antcolonies.savanna.block.TwigsBlock;
import com.antcolonies.savanna.registry.MopaneBlocks;
import com.antcolonies.savanna.tree.TreeLife;
import com.antcolonies.savanna.tree.TreeShapes;
import com.antcolonies.savanna.tree.TreeStage;
import com.antcolonies.savanna.tree.cube.CubeTree;
import com.antcolonies.savanna.worldgen.TreePlacer;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.BlockState;

/** A mopane ({@link MopaneShape}) as the game's blocks, for the tree book, new land and the command. */
public final class MopanePlacer {
    /** The kind's name in the tree book ({@code data/antcolonies/tree_kind/mopane.json}). */
    public static final String KIND = "mopane";
    /** The leaf carpet under a grown tree: how far out it lies thick, and how far its last leaves have blown (my picks from Neon's grove scene). */
    static final double THICK_TO = 3.2, LEAVES_TO = 6.4;
    /** No leaf, twig or branch lies farther from a foot than this (blocks, either way). */
    public static final int LITTER_TO = (int) Math.ceil(LEAVES_TO);
    /** Round a dead one lie this many of its branches (Neon's card), so far off. */
    private static final int BRANCHES_LEAST = 1, BRANCHES_MOST = 3;

    private MopanePlacer() {
    }

    /** The stage the tree of this seed stands in, in new land and by the command. */
    public static TreeStage stands(long seed) {
        return MopaneShape.dead(seed) ? TreeStage.SHED : TreeStage.LIVING;
    }

    private static BlockState log(Direction.Axis along) {
        return MopaneBlocks.LOG.get().defaultBlockState().setValue(RotatedPillarBlock.AXIS, along);
    }

    private static BlockState deadWood(Direction.Axis along) {
        return MopaneBlocks.DEAD_WOOD.get().defaultBlockState().setValue(RotatedPillarBlock.AXIS, along);
    }

    /** The trunk block so many blocks up the standing tree of this seed. */
    private static BlockState trunk(long seed, boolean dead, int up) {
        return dead ? deadWood(Direction.Axis.Y) : MopaneShape.isRubbed(seed) && up < 2
                ? MopaneBlocks.LOG_RUBBED.get().defaultBlockState().setValue(RubbedLogBlock.PART, up == 0 ? RubbedLogBlock.Part.BOTTOM : RubbedLogBlock.Part.TOP)
                : log(Direction.Axis.Y);
    }

    /** The blocks of a shape, gathered one by one. */
    private static final class Blocks {
        private final List<BlockPos> at = new ArrayList<>();
        private final List<BlockState> what = new ArrayList<>();
        private final List<Integer> slice = new ArrayList<>();

        private void put(long at, BlockState state, int slice) {
            this.at.add(BlockPos.of(at));
            what.add(state);
            this.slice.add(slice);
        }

        /** {@code lies}: some of it lies on the ground, by its slices ({@link TreePlacer.Lying}); its foot is let down into a dip under it if not. */
        private TreePlacer.Placed placed(boolean lies) {
            int[] xs = at.stream().mapToInt(BlockPos::getX).toArray(), ys = at.stream().mapToInt(BlockPos::getY).toArray(), zs = at.stream().mapToInt(BlockPos::getZ).toArray();
            boolean[] core = new boolean[at.size()];
            java.util.Arrays.fill(core, true);
            TreePlacer.Placed out = CubeTree.placed(xs, ys, zs, what.toArray(BlockState[]::new), null,
                    lies ? new TreePlacer.Lying(slice.stream().mapToInt(Integer::intValue).toArray(), core, true) : null);
            for (int i = 0; i < xs.length; i++) {
                out.holds()[i] = xs[i] == 0 && zs[i] == 0 && ys[i] == 0 && !lies;
            }
            return out;
        }
    }

    /**
     * The tree of this seed as the tree book keeps it: a seedling, then standing as it looks at its age, green or (grown) bare
     * grey wood, at any stage but the fallen one, then lying: its stump, its trunk and what boughs did not break, in its own fallen leaves.
     */
    public static TreePlacer.Placed placed(long seed, double age, TreeStage stage) {
        Blocks out = new Blocks();
        if (age < TreeLife.YOUNG) {
            out.put(0, MopaneBlocks.SEEDLING.get().defaultBlockState(), TreePlacer.FIXED);
            return out.placed(false);
        }
        MopaneShape.Tree tree = MopaneShape.at(seed, age);
        if (stage == TreeStage.FALLEN) {
            return fallen(seed, tree, out);
        }
        for (long c : MopaneShape.sorted(tree.wood())) {
            boolean trunk = BlockPos.getX(c) == 0 && BlockPos.getZ(c) == 0;
            out.put(c, trunk ? trunk(seed, tree.dead(), BlockPos.getY(c)) : tree.dead() ? deadWood(Direction.Axis.Y) : MopaneBlocks.WOOD.get().defaultBlockState(), TreePlacer.FIXED);
        }
        BlockState leaf = MopaneBlocks.LEAVES.get().defaultBlockState().setValue(MopaneLeavesBlock.COAT, MopaneLeavesBlock.Coat.of(tree.coat()));
        for (long c : MopaneShape.sorted(tree.leaves())) {
            if (!tree.wood().contains(c)) {
                out.put(c, leaf.setValue(MopaneLeavesBlock.SHADE, tree.under(c)), TreePlacer.FIXED);
            }
        }
        if (age >= TreeShapes.GROWN) {
            Random r = TreeLife.dice(seed, -506);
            for (MopaneShape.Sprig s : MopaneShape.mistletoe(seed, tree)) {
                BlockState sprig = MopaneBlocks.MISTLETOE.get().defaultBlockState().setValue(MistletoeBlock.STAGE, MistletoeBlock.Stage.values()[r.nextInt(3)]);
                out.put(s.at(), s.trunk() == null ? sprig : sprig.setValue(MistletoeBlock.MOUNT, MistletoeBlock.Mount.SIDE).setValue(MistletoeBlock.FACING, s.trunk()), TreePlacer.FIXED);
            }
        }
        return out.placed(false);
    }

    private static TreePlacer.Placed fallen(long seed, MopaneShape.Tree tree, Blocks out) {
        MopaneShape.Fallen fallen = MopaneShape.fallen(tree);
        Direction way = fallen.way();
        out.put(0, trunk(seed, tree.dead(), 0), TreePlacer.FIXED);
        it.unimi.dsi.fastutil.longs.LongOpenHashSet lies = new it.unimi.dsi.fastutil.longs.LongOpenHashSet();
        lies.add(BlockPos.asLong(0, 0, 0));
        int top = 0;
        for (boolean trunk : new boolean[] {true, false}) {
            for (long c : MopaneShape.sorted(trunk ? fallen.trunk() : fallen.boughs())) {
                int along = BlockPos.getX(c) * way.getStepX() + BlockPos.getZ(c) * way.getStepZ();
                out.put(c, tree.dead() ? deadWood(way.getAxis()) : trunk ? log(way.getAxis()) : MopaneBlocks.WOOD.get().defaultBlockState(), along - 1);
                lies.add(BlockPos.asLong(BlockPos.getX(c), 0, BlockPos.getZ(c)));
                top = Math.max(top, along);
            }
        }
        if (!tree.dead()) { // (its crown's leaves, where it came down)
            int reach = tree.reach() + 1, mx = way.getStepX() * (top + 1), mz = way.getStepZ() * (top + 1);
            for (int dx = -reach; dx <= reach; dx++) {
                for (int dz = -reach; dz <= reach; dz++) {
                    double off = Math.hypot(dx, dz) / (reach + 0.5);
                    long at = BlockPos.asLong(mx + dx, 0, mz + dz);
                    if (off <= 1 && !lies.contains(at) && MopaneShape.hash(dx, dz, (int) seed) > 0.6 * off * off) {
                        out.put(at, leaves(off < 0.7), TreePlacer.LOOSE);
                    }
                }
            }
        }
        return out.placed(true);
    }

    private static BlockState leaves(boolean thick) {
        return MopaneBlocks.LEAF_LITTER.get().defaultBlockState().setValue(LeafLitterBlock.DENSITY, thick ? LeafLitterBlock.Density.THICK : LeafLitterBlock.Density.SPARSE);
    }

    /**
     * What lies round a grown one, on the land given: the carpet of its fallen leaves, thick under its crown and thinning out
     * past it, and a twig or two; round a dead one its grey branches and bleached sticks. A little one has dropped nothing yet.
     */
    public static TreePlacer.Placed litter(long seed, double age, BlockPos foot, TreePlacer.Ground ground) {
        MopaneShape.Tree tree = MopaneShape.at(seed, Math.max(age, TreeLife.YOUNG));
        CubeTree.Loose round = new CubeTree.Loose(placed(seed, Math.max(age, TreeLife.YOUNG), TreeStage.LIVING));
        if (age < TreeShapes.GROWN) {
            return round.lay(null, foot, ground);
        }
        Random r = TreeLife.dice(seed, -507);
        if (tree.dead()) {
            for (int i = BRANCHES_LEAST + r.nextInt(BRANCHES_MOST - BRANCHES_LEAST + 1); i > 0; i--) {
                round.drop(r, 1.5, 4.2, MopaneBlocks.FALLEN_BRANCH.get().defaultBlockState());
            }
            for (int i = 1 + r.nextInt(2); i > 0; i--) {
                round.drop(r, 1.5, 4.5, twigs(TwigsBlock.BLEACHED));
            }
            return round.lay(null, foot, ground);
        }
        for (int i = 1 + r.nextInt(2); i > 0; i--) {
            round.drop(r, 1.5, 4.5, twigs(r.nextInt(3) == 0 ? TwigsBlock.FORK : TwigsBlock.MOPANE));
        }
        double size = tree.form() == MopaneShape.Form.SCRUB ? 0.7 : 1; // (a browsed one drops less, nearer by)
        int reach = (int) Math.ceil(LEAVES_TO * size);
        for (int dx = -reach; dx <= reach; dx++) {
            for (int dz = -reach; dz <= reach; dz++) {
                double off = Math.hypot(dx, dz) / size;
                double lies = off <= THICK_TO ? 0.88 : 0.75 * (1 - (off - THICK_TO) / (LEAVES_TO - THICK_TO));
                double roll = MopaneShape.hash(foot.getX() + dx, foot.getZ() + dz, (int) seed);
                if (roll < lies) {
                    round.put(dx, dz, leaves(off <= THICK_TO && roll < 0.66));
                }
            }
        }
        return round.lay(null, foot, ground);
    }

    private static BlockState twigs(int variant) {
        return MopaneBlocks.TWIGS.get().defaultBlockState().setValue(TwigsBlock.VARIANT, variant);
    }
}
