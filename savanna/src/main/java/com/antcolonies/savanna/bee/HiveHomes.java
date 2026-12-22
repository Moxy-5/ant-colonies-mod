package com.antcolonies.savanna.bee;

import javax.annotation.Nullable;

import com.antcolonies.savanna.block.hive.CavityHiveBlock;
import com.antcolonies.savanna.block.hive.HiveBlock;
import com.antcolonies.savanna.block.hive.HiveStage;
import com.antcolonies.savanna.block.hive.HiveWall;
import com.antcolonies.savanna.block.hole.TreeHoleBlock;
import com.antcolonies.savanna.registry.HiveBlocks;
import com.antcolonies.savanna.registry.TreeBlocks;
import com.antcolonies.savanna.tree.TreeHoles;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;

/**
 * Where a swarm goes (the bees' plan {@code docs/plans/honey-bees-game.md}, stage 6, part C; every number my pick):
 * <ul>
 * <li>its <b>cluster spot</b>, within {@link #CLUSTER_NEAR} to {@link #CLUSTER_FAR} blocks of the hive it left: any
 * block that holds a comb (stage 1's rule, {@link HiveBlock#holds}) with air under it, where it hangs a day as Neon's
 * bivouac;</li>
 * <li>its <b>new home</b>, {@link #HOME_NEAR} to {@link #HOME_FAR} blocks from where it sets out and at least
 * {@link #SPACING} from every living hive (two hives' chases, 50 blocks each, never overlap: the plan's stage 7 spacing),
 * in loaded land only: an empty old comb first (the real swarm's favourite; the hive book keeps them), then an empty tree
 * hole (the tree holes' step 4: scout bees choose a closed cavity; the holes' own list, {@code tree/TreeHoles}, kept by
 * the holes themselves, so nothing is searched in the world), else a free limb in a tree's crown ({@link #freeLimb}).</li>
 * </ul>
 */
public final class HiveHomes {
    public static final int CLUSTER_NEAR = 4, CLUSTER_FAR = 16;
    public static final int HOME_NEAR = 40, HOME_FAR = 120, SPACING = 100;
    /** Columns looked at a try. */
    static final int TRIES = 48;
    /** A free limb has this much air under it, and leaves within this many blocks over it. */
    public static final int AIR_UNDER = 3, LEAVES_OVER = 6;
    /** A hole this much over or under where a swarm sets out is still found by its distance across. */
    static final int HOLE_ABOVE = 40;

    private HiveHomes() {
    }

    /**
     * A cluster spot near the hive at {@code from} (its upper block), or null when there is none: every column of the ring
     * looked at in a random order (a few thousand blocks, once a swarm), the first spot found taken.
     */
    @Nullable
    public static BlockPos cluster(ServerLevel level, BlockPos from, RandomSource random) {
        java.util.List<int[]> ring = new java.util.ArrayList<>();
        for (int dx = -CLUSTER_FAR; dx <= CLUSTER_FAR; dx++) {
            for (int dz = -CLUSTER_FAR; dz <= CLUSTER_FAR; dz++) {
                double r = Math.sqrt(dx * dx + dz * dz);
                if (r >= CLUSTER_NEAR && r <= CLUSTER_FAR) {
                    ring.add(new int[] {dx, dz});
                }
            }
        }
        for (int i = ring.size() - 1; i > 0; i--) {
            java.util.Collections.swap(ring, i, random.nextInt(i + 1));
        }
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (int[] d : ring) {
            int x = from.getX() + d[0], z = from.getZ() + d[1];
            p.set(x, from.getY(), z);
            if (!HiveBook.landReady(level, p)) {
                continue;
            }
            for (int y = from.getY() + 6; y >= from.getY() - 6; y--) {
                p.set(x, y, z);
                if (free(level, p) && HiveBlock.holds(level, p.above())) {
                    return p.immutable();
                }
            }
        }
        return null;
    }

    /** A new home for a swarm setting out from {@code from} (the plan's numbers), or null when there is none. */
    @Nullable
    public static BlockPos home(ServerLevel level, BlockPos from, RandomSource random) {
        return home(level, from, HOME_NEAR, HOME_FAR, SPACING, random);
    }

    /**
     * A new home {@code near} to {@code far} blocks across from {@code from}, at least {@code spacing} from every living
     * hive (the tests give smaller numbers): the nearest empty old comb, else the nearest empty tree hole, else a free limb
     * found in {@link #TRIES} random columns; or null.
     */
    @Nullable
    public static BlockPos home(ServerLevel level, BlockPos from, int near, int far, int spacing, RandomSource random) {
        HiveBook book = HiveBook.get(level);
        BlockPos best = null;
        double bestD = Double.MAX_VALUE;
        for (BlockPos old : book.emptyHomes()) {
            double d = across(from, old);
            if (d >= near && d <= far && d < bestD && HiveBook.landReady(level, old) && emptyComb(level, old) && spaced(book, old, spacing)) {
                best = old;
                bestD = d;
            }
        }
        if (best != null) {
            return best;
        }
        // (the list finds holes by straight line: a hole up to HOLE_ABOVE over or under counts by its distance across)
        for (BlockPos hole : TreeHoles.get(level).near(from, far + HOLE_ABOVE)) {
            double d = across(from, hole);
            if (d >= near && d <= far && d < bestD && HiveBook.landReady(level, hole) && emptyHole(level, hole) && spaced(book, hole, spacing)) {
                best = hole;
                bestD = d;
            }
        }
        if (best != null) {
            return best;
        }
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (int t = 0; t < TRIES; t++) {
            double angle = random.nextDouble() * Math.PI * 2, r = near + random.nextDouble() * (far - near);
            int x = from.getX() + (int) Math.round(Math.cos(angle) * r), z = from.getZ() + (int) Math.round(Math.sin(angle) * r);
            p.set(x, from.getY(), z);
            if (!HiveBook.landReady(level, p)) {
                continue;
            }
            int top = level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z);
            for (int y = top; y >= Math.max(level.getMinBuildHeight() + AIR_UNDER, top - 30); y--) {
                p.set(x, y, z);
                if (freeLimb(level, p)) {
                    if (spaced(book, p, spacing)) {
                        return p.immutable();
                    }
                    break;
                }
            }
        }
        return null;
    }

    /** Whether an empty tree hole (its upper block, on the holes' list) stands at {@code upper}: a home for a swarm. */
    public static boolean emptyHole(ServerLevel level, BlockPos upper) {
        BlockState s = level.getBlockState(upper);
        return TreeHoleBlock.is(s) && TreeHoleBlock.upper(s) && TreeHoles.get(level).at(upper) != null;
    }

    /**
     * The young hollow ({@code stage_1}, no comb yet) a swarm makes of the tree hole whose upper block is at {@code upper},
     * its upper block's state: a baobab's in a baobab's trunk, else an acacia's, facing out as the hole does.
     */
    public static BlockState hollowIn(BlockGetter level, BlockPos upper, HiveWall wall) {
        BlockState trunk = TreeHoles.trunk(level, upper);
        boolean baobab = trunk != null && BuiltInRegistries.BLOCK.getKey(trunk.getBlock()).getPath().startsWith("baobab");
        CavityHiveBlock hollow = baobab ? HiveBlocks.BAOBAB_CAVITY_HIVE.get() : HiveBlocks.ACACIA_CAVITY_HIVE.get();
        return hollow.upperState(HiveLife.stageFor(0, true), level.getBlockState(upper).getValue(TreeHoleBlock.FACING), wall);
    }

    /** Whether an old comb left empty (abandoned) still stands at {@code upper}. */
    static boolean emptyComb(ServerLevel level, BlockPos upper) {
        BlockState s = level.getBlockState(upper);
        return s.getBlock() instanceof HiveBlock hive && HiveBlock.upper(s) && hive.stage(s) == HiveStage.ABANDONED
                && HiveBook.get(level).at(upper) == null;
    }

    /**
     * A free limb in a crown at {@code p} (a hanging comb's upper block): tree wood above it that holds a comb, with
     * {@link #AIR_UNDER} blocks of air under it (room to grow and hang clear of the ground) and leaves within
     * {@link #LEAVES_OVER} blocks over it (in a crown, out of the sun and rain: not bare wood).
     */
    public static boolean freeLimb(ServerLevel level, BlockPos p) {
        BlockPos above = p.above();
        BlockState wood = level.getBlockState(above);
        if (!(wood.is(BlockTags.LOGS) || wood.is(TreeBlocks.TREE_WOOD)) || !HiveBlock.holds(level, above)) {
            return false;
        }
        for (int i = 0; i < AIR_UNDER; i++) {
            if (!free(level, p.below(i))) {
                return false;
            }
        }
        BlockPos.MutableBlockPos q = new BlockPos.MutableBlockPos();
        for (int dy = 1; dy <= LEAVES_OVER; dy++) {
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    q.set(above.getX() + dx, above.getY() + dy, above.getZ() + dz);
                    BlockState s = level.getBlockState(q);
                    if (s.is(BlockTags.LEAVES) || s.is(TreeBlocks.TREE_LEAVES)) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    /** Air (or a plant that gives way), no water. */
    public static boolean free(net.minecraft.world.level.BlockGetter level, BlockPos p) {
        BlockState s = level.getBlockState(p);
        return s.canBeReplaced() && s.getFluidState().isEmpty() && !(s.getBlock() instanceof HiveBlock);
    }

    /** Whether {@code p} is at least {@code spacing} blocks across from every living hive (a cluster on its way too). */
    static boolean spaced(HiveBook book, BlockPos p, int spacing) {
        for (Hive h : book.all()) {
            if (across(p, h.pos) < spacing) {
                return false;
            }
        }
        return true;
    }

    static double across(BlockPos a, BlockPos b) {
        double dx = a.getX() - b.getX(), dz = a.getZ() - b.getZ();
        return Math.sqrt(dx * dx + dz * dz);
    }
}
