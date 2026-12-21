package com.antcolonies.savanna.tree.cube;

import java.util.ArrayList;
import java.util.Arrays;

import com.antcolonies.savanna.tree.acacia.LimbCubes;
import com.antcolonies.savanna.worldgen.TreePlacer;

import it.unimi.dsi.fastutil.longs.Long2ObjectRBTreeMap;
import it.unimi.dsi.fastutil.longs.LongArrayList;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;

/**
 * What every tree made whole of quarter-block cubes shares (the leadwood, {@code tree/leadwood}; the shepherd's tree,
 * {@code tree/shepherd}): its wood joined in one piece, where it hangs by its trunk, how it lies once cut down, and its
 * cells as the game's blocks. A cell is a quarter of a block, its place counted from the corner of the foot's block
 * ({@link BlockPos#asLong}).
 */
public final class CubeTree {
    /** How high up its trunk a standing tree must be joined to the ground to stand (of the trunk's height, my pick: cut higher, it loses its crown). */
    static final double HOLDS = 0.62;
    /** How much higher than the rest a stump's broken edge stands at most, in quarters. */
    private static final int JAGGED = 3;

    private CubeTree() {
    }

    /** The biggest piece of wood joined face to face (a fork whose bough wandered away from under it is left out). */
    public static LongOpenHashSet joined(LongOpenHashSet cells) {
        LongOpenHashSet left = new LongOpenHashSet(cells), best = new LongOpenHashSet();
        for (long start : new ArrayList<>(cells)) {
            if (!left.contains(start)) {
                continue;
            }
            LongOpenHashSet piece = reached(left, LongOpenHashSet.of(start));
            left.removeAll(piece);
            if (piece.size() > best.size()) {
                best = piece;
            }
            if (left.size() <= best.size()) {
                break;
            }
        }
        return best;
    }

    /** Every one of {@code cells} joined face to face to one of {@code from}, those of {@code from} among them too. */
    public static LongOpenHashSet reached(LongOpenHashSet cells, LongOpenHashSet from) {
        LongOpenHashSet out = new LongOpenHashSet();
        LongArrayList todo = new LongArrayList();
        for (long c : from) {
            if (cells.contains(c) && out.add(c)) {
                todo.add(c);
            }
        }
        while (!todo.isEmpty()) {
            long c = todo.removeLong(todo.size() - 1);
            for (Direction d : Direction.values()) {
                long n = BlockPos.offset(c, d);
                if (cells.contains(n) && out.add(n)) {
                    todo.add(n);
                }
            }
        }
        return out;
    }

    /** A cell turned about the middle of the foot's block; {@code far}: its last cell's number (3 in quarters, 0 in blocks). */
    public static long turned(long c, int turns, boolean mirrored, int far) {
        int x = BlockPos.getX(c), z = mirrored ? far - BlockPos.getZ(c) : BlockPos.getZ(c);
        for (int i = 0; i < turns; i++) {
            int was = x;
            x = far - z;
            z = was;
        }
        return BlockPos.asLong(x, BlockPos.getY(c), z);
    }

    /** The trunk's cells at {@link #HOLDS} of its height: cut off from the ground, the tree falls ({@link CubeChop}). */
    public static LongOpenHashSet held(LongOpenHashSet trunk) {
        int top = 0;
        for (long c : trunk) {
            top = Math.max(top, BlockPos.getY(c));
        }
        LongOpenHashSet out = new LongOpenHashSet();
        for (long c : trunk) {
            if (BlockPos.getY(c) == (int) (top * HOLDS)) {
                out.add(c);
            }
        }
        return out;
    }

    /** A standing tree cut down: its stump where it stood, and the rest of it lying {@code way}. */
    public record Fallen(LongOpenHashSet stump, LongOpenHashSet log, Direction way) {
    }

    /**
     * A standing tree fallen: broken off {@code stump} quarters up or a little more, turned over toward its heavier side
     * (of the four ways along the blocks, so its cubes stay whole), its trunk lying on the ground, its butt at the stump;
     * the boughs under it smashed, the others standing up from it. {@code across}: the trunk's middle, its nearest cells'
     * numbers west and east of it added (3 in the middle of the foot's block, -1 on its corner).
     */
    public static Fallen fallen(LongOpenHashSet all, LongOpenHashSet trunk, long seed, int stump, int across) {
        double mx = 0, mz = 0;
        for (long c : all) {
            mx += BlockPos.getX(c) - across / 2.0;
            mz += BlockPos.getZ(c) - across / 2.0;
        }
        Direction way = Math.abs(mx) > Math.abs(mz) ? mx > 0 ? Direction.EAST : Direction.WEST : mz > 0 ? Direction.SOUTH : Direction.NORTH;
        int low = Integer.MIN_VALUE; // the trunk's farthest side that way: what it lies on
        for (long c : trunk) {
            if (!stands(seed, c, stump)) {
                low = Math.max(low, along(c, way, across));
            }
        }
        LongOpenHashSet stands = new LongOpenHashSet(), log = new LongOpenHashSet();
        for (long c : all) {
            if (stands(seed, c, stump)) {
                stands.add(c);
                continue;
            }
            int up = low - along(c, way, across), out = BlockPos.getY(c) + 3; // (clear of the stump)
            if (up >= 0) {
                int side = way.getAxis() == Direction.Axis.X ? BlockPos.getZ(c) : BlockPos.getX(c);
                int on = way.getAxisDirection() == Direction.AxisDirection.POSITIVE ? out : across - out;
                log.add(way.getAxis() == Direction.Axis.X ? BlockPos.asLong(on, up, side) : BlockPos.asLong(side, up, on));
            }
        }
        stands = joined(stands);
        log.removeAll(stands); // (a low bough come down on the stump breaks)
        return new Fallen(stands, joined(log), way);
    }

    /** Where a cell of the lying log stood ({@link #fallen} turned back; a trunk middle of 3): it fell {@code way}, onto its trunk's side {@code low}. */
    static long stood(long c, Direction way, int low) {
        boolean x = way.getAxis() == Direction.Axis.X, positive = way.getAxisDirection() == Direction.AxisDirection.POSITIVE;
        int on = x ? BlockPos.getX(c) : BlockPos.getZ(c), side = x ? BlockPos.getZ(c) : BlockPos.getX(c);
        int up = (positive ? on : 3 - on) - 3, along = low - BlockPos.getY(c), back = positive ? along : 3 - along;
        return x ? BlockPos.asLong(back, up, side) : BlockPos.asLong(side, up, back);
    }

    /** How far a cell lies {@code way} of the foot's near side. */
    private static int along(long c, Direction way, int across) {
        int on = way.getAxis() == Direction.Axis.X ? BlockPos.getX(c) : BlockPos.getZ(c);
        return way.getAxisDirection() == Direction.AxisDirection.POSITIVE ? on : across - on;
    }

    /** Whether a cell is the stump's when the tree has come down: under the break, jagged column by column. */
    private static boolean stands(long seed, long c, int stump) {
        long h = (BlockPos.getX(c) * 73428767L ^ BlockPos.getZ(c) * 912931L ^ seed * 0x9E3779B97F4A7C15L) * 0xBF58476D1CE4E5B9L;
        return BlockPos.getY(c) < stump + Math.floorMod(h >>> 40, JAGGED + 1);
    }

    /**
     * Cells into blocks of {@code limb}, every one with its cubes in the bark of {@code tile}; {@code stump}: cells that stay where they stand. A way
     * (dx, dz) other than none: the cells lie along it, a slice for each block ({@link TreePlacer.Lying}, stiff).
     */
    public static TreePlacer.Placed blocks(LongOpenHashSet cells, LongOpenHashSet stump, double dx, double dz, BlockState limb, int tile) {
        Long2ObjectRBTreeMap<LimbCubes.Builder> at = new Long2ObjectRBTreeMap<>();
        LongOpenHashSet stands = new LongOpenHashSet();
        if (stump != null) {
            stump.forEach((long c) -> stands.add(put(at, c, tile)));
        }
        cells.forEach((long c) -> put(at, c, tile));
        int n = at.size(), i = 0;
        int[] xs = new int[n], ys = new int[n], zs = new int[n];
        LimbCubes[] cubes = new LimbCubes[n];
        for (var e : at.long2ObjectEntrySet()) {
            xs[i] = BlockPos.getX(e.getLongKey());
            ys[i] = BlockPos.getY(e.getLongKey());
            zs[i] = BlockPos.getZ(e.getLongKey());
            cubes[i++] = e.getValue().build();
        }
        TreePlacer.Lying lying = null;
        if (dx != 0 || dz != 0) {
            int[] slice = new int[n];
            boolean[] core = new boolean[n];
            int first = Integer.MAX_VALUE;
            for (i = 0; i < n; i++) {
                slice[i] = (int) Math.floor(xs[i] * dx + zs[i] * dz + 0.5);
                core[i] = Math.abs(zs[i] * dx - xs[i] * dz) <= 1;
                first = Math.min(first, slice[i]);
            }
            for (i = 0; i < n; i++) {
                slice[i] = stands.contains(BlockPos.asLong(xs[i], ys[i], zs[i])) ? TreePlacer.FIXED : slice[i] - first;
            }
            lying = new TreePlacer.Lying(slice, core, true);
        }
        BlockState[] states = new BlockState[n];
        Arrays.fill(states, limb);
        return placed(xs, ys, zs, states, cubes, lying);
    }

    /** The most the ground may rise and fall under a lying trunk for it to lie there whole (my pick: over more it would bend like a rope). */
    private static final int UNEVEN = 2;

    /** Whether a felled tree ({@link #blocks}, lying) comes to lie whole on this land; off a cliff or against a rock it breaks up. */
    public static boolean liesWhole(TreePlacer.Placed lying, BlockPos foot, TreePlacer.Ground ground) {
        int low = 0, high = 0;
        for (int i = 0; i < lying.size(); i++) {
            if (lying.lying() != null && lying.lying().slice()[i] >= 0 && lying.ys()[i] == 0) {
                int free = ground.freeY(foot.getX() + lying.xs()[i], foot.getZ() + lying.zs()[i]) - foot.getY();
                low = Math.min(low, free);
                high = Math.max(high, free);
            }
        }
        return high - low <= UNEVEN;
    }

    /** One cell put into its block, in the bark of a tile; returns the block. */
    public static long put(Long2ObjectRBTreeMap<LimbCubes.Builder> at, long c, int tile) {
        int x = BlockPos.getX(c), y = BlockPos.getY(c), z = BlockPos.getZ(c);
        long block = BlockPos.asLong(x >> 2, y >> 2, z >> 2);
        at.computeIfAbsent(block, k -> new LimbCubes.Builder()).put(x & 3, y & 3, z & 3, tile);
        return block;
    }

    /** The loose things lying round a tree, gathered one by one: each on a column of its own, none under the tree's own foot. */
    public static final class Loose {
        private final LongOpenHashSet taken = new LongOpenHashSet();
        private final java.util.List<int[]> at = new ArrayList<>();
        private final java.util.List<BlockState> what = new ArrayList<>();

        public Loose(TreePlacer.Placed tree) {
            for (int i = 0; i < tree.size(); i++) {
                if (tree.ys()[i] == 0) {
                    taken.add(BlockPos.asLong(tree.xs()[i], 0, tree.zs()[i]));
                }
            }
        }

        /** One piece somewhere between {@code from} and {@code to} blocks off the foot (none if six throws find no free column). */
        public void drop(java.util.Random r, double from, double to, BlockState state) {
            for (int tries = 0; tries < 6; tries++) {
                double a = r.nextDouble() * 2 * Math.PI, d = from + (to - from) * r.nextDouble();
                int x = (int) Math.round(Math.cos(a) * d), z = (int) Math.round(Math.sin(a) * d);
                if (taken.add(BlockPos.asLong(x, 0, z))) {
                    at.add(new int[] {x, z});
                    what.add(state);
                    return;
                }
            }
        }

        /** One piece on this column, if it is free. */
        public void put(int x, int z, BlockState state) {
            if (taken.add(BlockPos.asLong(x, 0, z))) {
                at.add(new int[] {x, z});
                what.add(state);
            }
        }

        /** All of it on the land given, after {@code lies} (a whole trunk lying there, one straight beam as it was planned: an end may hang over a step; or null). */
        public TreePlacer.Placed lay(@org.jetbrains.annotations.Nullable TreePlacer.Placed lies, BlockPos foot, TreePlacer.Ground ground) {
            int m = lies == null ? 0 : lies.size(), n = m + at.size();
            int[] xs = new int[n], ys = new int[n], zs = new int[n], slice = new int[n];
            boolean[] core = new boolean[n];
            BlockState[] states = new BlockState[n];
            LimbCubes[] cubes = new LimbCubes[n];
            for (int i = 0; i < n; i++) {
                xs[i] = i < m ? lies.xs()[i] : at.get(i - m)[0];
                ys[i] = i < m ? lies.ys()[i] : 0;
                zs[i] = i < m ? lies.zs()[i] : at.get(i - m)[1];
                states[i] = i < m ? lies.states()[i] : what.get(i - m);
                cubes[i] = i < m ? lies.cubesAt(i) : null;
                slice[i] = i < m ? TreePlacer.FIXED : TreePlacer.LOOSE;
            }
            return TreePlacer.rest(placed(xs, ys, zs, states, cubes, new TreePlacer.Lying(slice, core, true)), foot, ground);
        }
    }

    /** Blocks and their cubes as the tree book's shape, its box the foot's block and all of them. */
    public static TreePlacer.Placed placed(int[] xs, int[] ys, int[] zs, BlockState[] states, LimbCubes[] cubes, TreePlacer.Lying lying) {
        return new TreePlacer.Placed(xs, ys, zs, states, new boolean[xs.length], least(xs), 0, least(zs), most(xs), most(ys), most(zs), lying, cubes);
    }

    private static int least(int[] of) {
        return Math.min(0, Arrays.stream(of).min().orElse(0));
    }

    private static int most(int[] of) {
        return Math.max(0, Arrays.stream(of).max().orElse(0));
    }
}
