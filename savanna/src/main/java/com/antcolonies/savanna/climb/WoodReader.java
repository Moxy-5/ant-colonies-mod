package com.antcolonies.savanna.climb;

import java.util.ArrayList;
import java.util.List;

import javax.annotation.Nullable;

import com.antcolonies.savanna.block.AcaciaLeavesBlock;
import com.antcolonies.savanna.block.AcaciaLimbBlock;
import com.antcolonies.savanna.block.AcaciaLimbBlockEntity;
import com.antcolonies.savanna.block.AcaciaRootBlock;
import com.antcolonies.savanna.block.DoumRootBlock;
import com.antcolonies.savanna.block.FigRootBlock;
import com.antcolonies.savanna.block.TreeLeavesBlock;
import com.antcolonies.savanna.block.hive.CavityHiveBlock;
import com.antcolonies.savanna.block.hive.HiveBlock;
import com.antcolonies.savanna.registry.TreeBlocks;
import com.antcolonies.savanna.tree.acacia.LimbCubes;
import com.antcolonies.savanna.worldgen.EagleNests;

import net.minecraft.core.BlockPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

/**
 * A tree's blocks read at quarter-block size for a climber: what he can grip, what is only in his way, and the ground. The one
 * place that says so, for the game and for the tree survey (its test {@code BadgerHiveReachTest}).
 */
public final class WoodReader {
    private WoodReader() {
    }

    /** A block's quarters, a bit each ({@link LimbCubes#bit}): wood to grip, what is in the way (leaves), ground to stand on. */
    public record Quarters(long wood, long inWay, long ground) {
        static final Quarters NOTHING = new Quarters(0, 0, 0), WOOD = new Quarters(-1L, 0, 0), LEAVES = new Quarters(0, -1L, 0);
    }

    /** What a block of the world is to him; {@code cubes} a new acacia's limb's own quarters (null: not known). */
    public static Quarters of(BlockGetter level, BlockPos pos, BlockState s, @Nullable LimbCubes cubes) {
        if (s.isAir()) {
            return Quarters.NOTHING;
        }
        if (s.getBlock() instanceof AcaciaLimbBlock) {
            long wood = cubes != null ? cubes.all() : 1L << LimbCubes.bit(1, 1, 1);
            AcaciaLimbBlock.Leaf leaf = s.getValue(AcaciaLimbBlock.LEAF);
            long leaves = leaf == AcaciaLimbBlock.Leaf.NONE ? 0 : leaf.rim() ? -1L << 32 : -1L;   // a rim's leaves: its upper half
            return new Quarters(wood, leaves & ~wood, 0);
        }
        if (s.getBlock() instanceof HiveBlock) {   // a hollow is its trunk; a hanging comb's wax is read by itself
            return s.getBlock() instanceof CavityHiveBlock ? Quarters.WOOD : Quarters.NOTHING;
        }
        boolean leafy = s.getBlock() instanceof TreeLeavesBlock || s.getBlock() instanceof AcaciaLeavesBlock || s.is(BlockTags.LEAVES)
                || s.is(TreeBlocks.TREE_LEAVES);
        List<AABB> boxes = s.getCollisionShape(level, pos).toAabbs();
        if (boxes.isEmpty()) {   // (a tuft, a wisp, a fruit: nothing bumps into it)
            return Quarters.NOTHING;
        }
        if (leafy) {
            return Quarters.LEAVES;
        }
        boolean root = s.getBlock() instanceof AcaciaRootBlock || s.getBlock() instanceof FigRootBlock
                || s.getBlock() instanceof DoumRootBlock;
        if (EagleNests.fullWood(s) && !root) {
            return Quarters.WOOD;
        }
        long full = 0;
        for (AABB box : boxes) {   // a branch, a root step, the ground's ramps: its collision boxes
            for (int b = 0; b < 64; b++) {
                double x = ((b & 3) + 0.5) / 4, y = ((b >> 4) + 0.5) / 4, z = ((b >> 2 & 3) + 0.5) / 4;
                if (x > box.minX && x < box.maxX && y > box.minY && y < box.maxY && z > box.minZ && z < box.maxZ) {
                    full |= 1L << b;
                }
            }
        }
        return root || EagleNests.wood(s) ? new Quarters(full, 0, 0) : new Quarters(0, 0, full);
    }

    /** The land round a tree, from one block to another (both in), in blocks from its foot; on the game's own thread. */
    public static Wood read(BlockGetter level, BlockPos foot, BlockPos from, BlockPos to) {
        Wood wood = new Wood((from.getX() - foot.getX()) * 4, (from.getY() - foot.getY()) * 4, (from.getZ() - foot.getZ()) * 4,
                (to.getX() - from.getX() + 1) * 4, (to.getY() - from.getY() + 1) * 4, (to.getZ() - from.getZ() + 1) * 4);
        List<double[]> wax = new ArrayList<>();
        for (BlockPos p : BlockPos.betweenClosed(from, to)) {
            BlockState s = level.getBlockState(p);
            if (s.isAir()) {
                continue;
            }
            int x = p.getX() - foot.getX(), y = p.getY() - foot.getY(), z = p.getZ() - foot.getZ();
            put(wood, x, y, z, of(level, p, s, s.getBlock() instanceof AcaciaLimbBlock
                    && level.getBlockEntity(p) instanceof AcaciaLimbBlockEntity be ? be.cubes() : null));
            if (s.getBlock() instanceof HiveBlock && !(s.getBlock() instanceof CavityHiveBlock)) {
                for (AABB b : s.getShape(level, p).toAabbs()) {
                    wax.add(new double[] {x + b.minX, y + b.minY, z + b.minZ, x + b.maxX, y + b.maxY, z + b.maxZ});
                }
            }
        }
        wood.wax(wax);
        return wood;
    }

    /** Puts a block's quarters into a copy. */
    public static void put(Wood wood, int x, int y, int z, Quarters q) {
        wood.cubes(x, y, z, q.wood, Wood.WOOD);
        wood.cubes(x, y, z, q.ground, Wood.GROUND);
        wood.cubes(x, y, z, q.inWay, Wood.LEAF);
    }
}
