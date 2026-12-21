package com.antcolonies.savanna.tree.cube;

import com.antcolonies.savanna.block.AcaciaLeavesBlock;
import com.antcolonies.savanna.block.AcaciaLimbBlockEntity;
import com.antcolonies.savanna.block.CubeWoodBlock;
import com.antcolonies.savanna.block.LeadwoodLimbBlock;
import com.antcolonies.savanna.tree.acacia.LimbCubes;
import com.antcolonies.savanna.worldgen.TreePlacer;

import org.jetbrains.annotations.Nullable;

import it.unimi.dsi.fastutil.longs.Long2LongOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongArrayList;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.state.BlockState;

/**
 * What a chop does to a standing tree of cubes ({@link CubeTree}): its wood is read cube by cube from the ground up, and
 * what is joined to the ground no more comes down. Cut through the trunk, the whole tree falls (the tree book's, {@code
 * Forest}); cut off higher up, the bough breaks to the ground under it, its leaves with it.
 */
public final class CubeChop {
    private CubeChop() {
    }

    /** Whether the trunk is cut through: the tree's hold on the ground ({@link CubeTree#held}) is gone. */
    public static boolean through(ServerLevel level, BlockPos foot, TreePlacer.Placed standing, LongOpenHashSet held) {
        LongOpenHashSet joined = joinedToGround(level, foot, standing);
        for (long c : held) {
            if (joined.contains(c)) {
                return false;
            }
        }
        return true;
    }

    /**
     * Breaks every block of the tree whose wood is joined to the ground no more (a bough sawn off), and the leaves that
     * grew on it: a leaf goes with the wood nearest it in the whole tree. Returns how many.
     */
    public static int bringDownLoose(ServerLevel level, BlockPos foot, TreePlacer.Placed standing) {
        LongOpenHashSet held = new LongOpenHashSet();
        for (long c : joinedToGround(level, foot, standing)) {
            held.add(BlockPos.asLong(BlockPos.getX(c) >> 2, BlockPos.getY(c) >> 2, BlockPos.getZ(c) >> 2));
        }
        Long2LongOpenHashMap bough = boughs(standing, i -> standing.cubesAt(i) != null);
        int broken = 0;
        for (int i = 0; i < standing.size(); i++) {
            BlockPos pos = foot.offset(standing.xs()[i], standing.ys()[i], standing.zs()[i]);
            long at = BlockPos.asLong(standing.xs()[i], standing.ys()[i], standing.zs()[i]);
            if (!held.contains(bough.getOrDefault(at, at)) && (standing.cubesAt(i) == null ? level.getBlockState(pos).getBlock() instanceof AcaciaLeavesBlock
                    : level.getBlockState(pos).getBlock() instanceof CubeWoodBlock)) {
                if (standing.cubesAt(i) == null || !leaveOthers(level, pos, standing.cubesAt(i), null)) {
                    level.destroyBlock(pos, true);
                }
                broken++;
            }
        }
        return broken;
    }

    /**
     * A block of a dead forest's tree goes (or only {@code stays} of its wood does not) where another tree's bough crosses it in the same
     * block: the other's wood stays. False, and nothing done, where the block is this tree's alone.
     */
    public static boolean leaveOthers(LevelAccessor level, BlockPos pos, LimbCubes its, @Nullable LimbCubes stays) {
        if (!(level.getBlockState(pos).getBlock() instanceof LeadwoodLimbBlock) || !(level.getBlockEntity(pos) instanceof AcaciaLimbBlockEntity be)) {
            return false;
        }
        LimbCubes others = be.cubes().without(its);
        if (others == null) {
            return false;
        }
        be.setCubes(stays == null ? others : others.with(stays));
        return true;
    }

    /** For every block of a standing tree (from its foot) the block of wood ({@code wood}, by its number) nearest it, stepping through the tree; a block of wood is its own. */
    public static Long2LongOpenHashMap boughs(TreePlacer.Placed standing, java.util.function.IntPredicate wood) {
        LongOpenHashSet all = new LongOpenHashSet();
        Long2LongOpenHashMap bough = new Long2LongOpenHashMap();
        LongArrayList todo = new LongArrayList();
        for (int i = 0; i < standing.size(); i++) {
            long at = BlockPos.asLong(standing.xs()[i], standing.ys()[i], standing.zs()[i]);
            all.add(at);
            if (wood.test(i)) {
                bough.put(at, at);
                todo.add(at);
            }
        }
        for (int i = 0; i < todo.size(); i++) {
            long c = todo.getLong(i);
            for (Direction d : Direction.values()) {
                long n = BlockPos.offset(c, d);
                if (all.contains(n) && !bough.containsKey(n)) {
                    bough.put(n, bough.get(c));
                    todo.add(n);
                }
            }
        }
        return bough;
    }

    /**
     * What a tree turns into ({@code next}: its next standing shape, or lying) without the wood no longer on it: the boughs
     * a player chopped off before it fell are not on its log (they were, so their wood came twice: review R18-7). The log is
     * the standing tree turned over ({@link CubeTree#fallen}), so each of its cubes is traced back to where it stood.
     */
    public static TreePlacer.Placed withoutChopped(ServerLevel level, BlockPos foot, TreePlacer.Placed standing, TreePlacer.Placed next) {
        LongOpenHashSet all = new LongOpenHashSet();
        for (int i = 0; i < standing.size(); i++) {
            if (standing.cubesAt(i) != null) {
                cells(standing, i, standing.cubesAt(i).all(), all);
            }
        }
        LongOpenHashSet there = there(level, foot, standing, null);
        if (there.size() == all.size()) {
            return next;
        }
        java.util.function.LongUnaryOperator stood = next.lying() == null ? c -> c : stood(all, next);
        if (stood == null) {
            return next; // (not this tree lying: never seen)
        }
        LongOpenHashSet stays = new LongOpenHashSet(), low = new LongOpenHashSet();
        for (int i = 0; i < next.size(); i++) {
            if (next.cubesAt(i) == null) {
                continue;
            }
            boolean stump = next.lying() != null && next.lying().slice()[i] == TreePlacer.FIXED;
            LongOpenHashSet here = new LongOpenHashSet();
            cells(next, i, next.cubesAt(i).all(), here);
            for (long c : here) {
                if (there.contains(stump && all.contains(c) ? c : stood.applyAsLong(c))) {
                    stays.add(c);
                    if (BlockPos.getY(c) == 0) {
                        low.add(c);
                    }
                }
            }
        }
        LongOpenHashSet kept = next.lying() == null ? stays : CubeTree.reached(stays, low); // (a log: and nothing left hanging over the gap; standing, its trunk is cut and it is about to fall)
        return next.only(i -> {
            if (next.cubesAt(i) == null) {
                return null;
            }
            LimbCubes.Builder left = new LimbCubes.Builder();
            int n = 0;
            for (int b = 0; b < 64; b++) {
                if ((next.cubesAt(i).all() >>> b & 1) != 0 && kept.contains(cell(next, i, b))) {
                    left.put(b & 3, b >> 4, b >> 2 & 3, next.cubesAt(i).tileAt(b));
                    n++;
                }
            }
            return n == 0 ? LimbCubes.EMPTY : left.build();
        });
    }

    /** From a cell of the lying log back to where it stood ({@link CubeTree#fallen}, turned back): the one way down and side to lie on by which every cell was the tree's; null: none. */
    private static java.util.function.@Nullable LongUnaryOperator stood(LongOpenHashSet all, TreePlacer.Placed log) {
        LongArrayList lies = new LongArrayList();
        for (int i = 0; i < log.size(); i++) {
            if (log.cubesAt(i) != null && log.lying().slice()[i] >= 0) {
                LongOpenHashSet here = new LongOpenHashSet();
                cells(log, i, log.cubesAt(i).all(), here);
                lies.addAll(here);
            }
        }
        for (Direction way : Direction.Plane.HORIZONTAL) {
            search:
            for (int low = -64; low <= 64; low++) {
                for (int i = 0; i < lies.size(); i++) {
                    if (!all.contains(CubeTree.stood(lies.getLong(i), way, low))) {
                        continue search;
                    }
                }
                int on = low;
                return c -> CubeTree.stood(c, way, on);
            }
        }
        return null;
    }

    /** The number of cube {@code b} of block {@code i} among the whole tree's cells. */
    private static long cell(TreePlacer.Placed tree, int i, int b) {
        return BlockPos.asLong(tree.xs()[i] * 4 + (b & 3), tree.ys()[i] * 4 + (b >> 4), tree.zs()[i] * 4 + (b >> 2 & 3));
    }

    private static void cells(TreePlacer.Placed tree, int i, long cubes, LongOpenHashSet out) {
        for (int b = 0; b < 64; b++) {
            if ((cubes >>> b & 1) != 0) {
                out.add(cell(tree, i, b));
            }
        }
    }

    /** The cells of the tree still there (a block of it under the soil counts) and joined face to face down to the ground. */
    private static LongOpenHashSet joinedToGround(ServerLevel level, BlockPos foot, TreePlacer.Placed standing) {
        LongOpenHashSet ground = new LongOpenHashSet();
        return CubeTree.reached(there(level, foot, standing, ground), ground);
    }

    /** The cells of the tree still there; {@code ground}, if given, takes those on or in the ground. */
    private static LongOpenHashSet there(ServerLevel level, BlockPos foot, TreePlacer.Placed standing, @Nullable LongOpenHashSet ground) {
        LongOpenHashSet there = new LongOpenHashSet();
        for (int i = 0; i < standing.size(); i++) {
            if (standing.cubesAt(i) == null) {
                continue;                                    // a leaf
            }
            BlockPos pos = foot.offset(standing.xs()[i], standing.ys()[i], standing.zs()[i]);
            BlockState state = level.getBlockState(pos);
            boolean own = state.getBlock() instanceof CubeWoodBlock, soil = !own && !TreePlacer.isOpen(state);
            if (!own && !soil) {
                continue;
            }
            long cubes = standing.cubesAt(i).all(); // (its own alone: another dead tree's bough may cross it in this block)
            cubes = own && level.getBlockEntity(pos) instanceof AcaciaLimbBlockEntity be ? cubes & be.cubes().all() : cubes;
            LongOpenHashSet here = new LongOpenHashSet();
            cells(standing, i, cubes, here);
            there.addAll(here);
            for (long c : here) {
                if (ground != null && (soil && standing.ys()[i] <= 1 || BlockPos.getY(c) == 0)) {
                    ground.add(c);
                }
            }
        }
        return there;
    }
}
