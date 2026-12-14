package com.antcolonies.savanna.tree.leadwood;

import java.util.Arrays;

import com.antcolonies.savanna.registry.LeadwoodBlocks;
import com.antcolonies.savanna.tree.TreeStage;
import com.antcolonies.savanna.tree.acacia.LimbCubes;
import com.antcolonies.savanna.worldgen.TreePlacer;

import it.unimi.dsi.fastutil.longs.Long2ObjectRBTreeMap;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;

/** A dead leadwood's cubes ({@link LeadwoodShape}) as the game's blocks, for the tree book, new land and the command. */
public final class LeadwoodPlacer {
    /** The kind's name in the tree book ({@code data/antcolonies/tree_kind/leadwood.json}). */
    public static final String KIND = "leadwood";

    private LeadwoodPlacer() {
    }

    /** The tree of this seed as the tree book keeps it: standing at any stage but the fallen one. */
    public static TreePlacer.Placed placed(long seed, TreeStage stage) {
        if (stage != TreeStage.FALLEN) {
            return blocks(LeadwoodShape.grown(LeadwoodShape.standing(seed), seed), null, 0, 0);
        }
        LeadwoodShape.Fallen fallen = LeadwoodShape.fallen(seed);
        Direction way = fallen.way();
        return blocks(fallen.log(), fallen.stump(), way.getStepX(), way.getStepZ());
    }

    /** A trunk lying in new land, dead and down for centuries (it goes into no book: nothing ever happens to it). */
    public static TreePlacer.Placed trunk(long seed) {
        double az = LeadwoodShape.lies(seed);
        return blocks(LeadwoodShape.grown(LeadwoodShape.Form.TRUNK, seed), null, Math.cos(az), Math.sin(az));
    }

    /** How many curls of shed bark lie round a leadwood's foot at most, how far off, and the chance and place of an old stump (my picks, after Neon's page). */
    private static final int CURLS = 3, CURLS_OFF = 3, STUMP_FROM = 4, STUMP_TO = 8;
    private static final double STUMP_CHANCE = 0.3;

    /**
     * What lies round a leadwood of new land, on the land given: curls of its shed bark near the foot, at times the stump of
     * a tree long gone some blocks off; {@code lies}: the lying trunk itself too ({@link #trunk}, laid with what lies, as it
     * goes into no book).
     */
    public static TreePlacer.Placed litter(long seed, boolean lies, BlockPos foot, TreePlacer.Ground ground) {
        java.util.Random r = com.antcolonies.savanna.tree.TreeLife.dice(seed, -301);
        TreePlacer.Placed tree = lies ? trunk(seed) : null;
        LongOpenHashSet taken = new LongOpenHashSet();
        TreePlacer.Placed standing = lies ? tree : placed(seed, TreeStage.SHED);
        for (int i = 0; i < standing.size(); i++) {
            if (standing.ys()[i] == 0) {
                taken.add(BlockPos.asLong(standing.xs()[i], 0, standing.zs()[i]));
            }
        }
        java.util.List<int[]> at = new java.util.ArrayList<>();
        java.util.List<BlockState> what = new java.util.ArrayList<>();
        for (int i = 1 + r.nextInt(CURLS); i > 0; i--) {
            loose(at, what, taken, r, 1.5, CURLS_OFF, LeadwoodBlocks.BARK_CURLS.get().defaultBlockState());
        }
        if (r.nextDouble() < STUMP_CHANCE) {
            loose(at, what, taken, r, STUMP_FROM, STUMP_TO, LeadwoodBlocks.DEAD_STUMP.get().defaultBlockState());
        }
        int m = lies ? tree.size() : 0, n = m + at.size();
        int[] xs = new int[n], ys = new int[n], zs = new int[n], slice = new int[n];
        boolean[] core = new boolean[n];
        BlockState[] states = new BlockState[n];
        LimbCubes[] cubes = new LimbCubes[n];
        for (int i = 0; i < n; i++) {
            xs[i] = i < m ? tree.xs()[i] : at.get(i - m)[0];
            ys[i] = i < m ? tree.ys()[i] : 0;
            zs[i] = i < m ? tree.zs()[i] : at.get(i - m)[1];
            states[i] = i < m ? tree.states()[i] : what.get(i - m);
            cubes[i] = i < m ? tree.cubesAt(i) : null;
            slice[i] = i < m ? TreePlacer.FIXED : TreePlacer.LOOSE; // (the trunk one straight beam as it was planned: an end may hang over a step)
        }
        return TreePlacer.rest(new TreePlacer.Placed(xs, ys, zs, states, new boolean[n], least(xs), 0, least(zs), most(xs), most(ys), most(zs),
                new TreePlacer.Lying(slice, core, true), cubes), foot, ground);
    }

    /** One loose piece somewhere between {@code from} and {@code to} blocks off the foot, on a column nothing of it is on yet. */
    private static void loose(java.util.List<int[]> at, java.util.List<BlockState> what, LongOpenHashSet taken, java.util.Random r, double from, double to, BlockState state) {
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

    /**
     * Cells into blocks, every one with its cubes; {@code stump}: cells that stay where they stand. A way (dx, dz) other
     * than none: the cells lie along it, a slice for each block ({@link TreePlacer.Lying}, stiff).
     */
    private static TreePlacer.Placed blocks(LongOpenHashSet cells, LongOpenHashSet stump, double dx, double dz) {
        Long2ObjectRBTreeMap<LimbCubes.Builder> at = new Long2ObjectRBTreeMap<>();
        LongOpenHashSet stands = new LongOpenHashSet();
        if (stump != null) {
            stump.forEach((long c) -> stands.add(put(at, c)));
        }
        cells.forEach((long c) -> put(at, c));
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
        Arrays.fill(states, LeadwoodBlocks.LIMB.get().defaultBlockState());
        return new TreePlacer.Placed(xs, ys, zs, states, new boolean[n], least(xs), 0, least(zs), most(xs), most(ys), most(zs), lying, cubes);
    }

    /** One cell put into its block; returns the block. */
    private static long put(Long2ObjectRBTreeMap<LimbCubes.Builder> at, long c) {
        int x = BlockPos.getX(c), y = BlockPos.getY(c), z = BlockPos.getZ(c);
        long block = BlockPos.asLong(x >> 2, y >> 2, z >> 2);
        at.computeIfAbsent(block, k -> new LimbCubes.Builder()).put(x & 3, y & 3, z & 3, 0);
        return block;
    }

    private static int least(int[] of) {
        return Math.min(0, Arrays.stream(of).min().orElse(0));
    }

    private static int most(int[] of) {
        return Math.max(0, Arrays.stream(of).max().orElse(0));
    }
}
