package com.antcolonies.savanna.worldgen;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.PriorityQueue;

import javax.annotation.Nullable;

import org.junit.jupiter.api.Test;

import com.antcolonies.savanna.block.AcaciaLeavesBlock;
import com.antcolonies.savanna.block.AcaciaLimbBlock;
import com.antcolonies.savanna.block.TreeLeavesBlock;
import com.antcolonies.savanna.block.hive.HiveStage;
import com.antcolonies.savanna.registry.TreeBlocks;
import com.antcolonies.savanna.tree.TreeHoles;
import com.antcolonies.savanna.tree.acacia.LimbCubes;

import it.unimi.dsi.fastutil.ints.IntArrayList;
import it.unimi.dsi.fastutil.longs.Long2ObjectMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

/**
 * The honey badger's hive raid, step 0 (the user, 2026-12-10: "lets measure the trees first than we can make a proper
 * plan"): where new land's hanging combs really hang and whether a climbing badger can get to one. Nothing in the game
 * changes; this only measures.
 *
 * <p>New land's own big trees (its dice, {@link GiantTreeStructure#pick}) and grown figs; each comb put where new land puts
 * it ({@link WildHives#site}; trees with a hole take a hollow instead and are left out: the first raid is on a hanging
 * comb). Each tree is read at quarter-block size (the new acacias' limbs are quarter-block cubes), and a badger is a point
 * on the wood's surface with half a block clear off the bark for his body ({@link #ROOM} quarters): on top of wood or the
 * ground, or clinging to a side of it, never hanging under it; he moves a quarter block at a time (diagonals too). How
 * near he gets to the comb's blocks is measured two ways: <b>on top</b> of wood (the user's picture: out on the branch,
 * leaning off the side) and <b>clinging</b> beside it; each with leaves stopping him (they are solid in the game) and
 * with leaves no bar (as if a clip carried him through and they showed through him).
 * <b>Whether his paw reaches the wax</b> (step 1, 2026-12-11, after posing him on the real trees: his front leg with its
 * paw is only about half a block long, {@link #PAW}): from every spot he can get to, the comb's wax as one box
 * ({@link Scene#fromWax}), reached <b>leaning</b> from on top (his shoulder pushed up to {@link #LEAN} out from just over
 * the spot), <b>hanging</b> over the side by his hind claws (the shoulder anywhere down to {@link #HANG} below the spot,
 * {@link #LEAN} out) or <b>clinging</b> beside it (the shoulder {@link #LEAN} about the spot). My estimates of his reach,
 * not a posed check: the key poses page (tools/badger_raid_poses.py) poses him for real on the sample trees.
 * Written to {@code build/badger_hive_reach.txt}, and some trees with their combs and ways up to
 * {@code build/badger_hive_samples.json} for a picture page (both in the JUnit game folder).
 */
public class BadgerHiveReachTest {
    static final String[] KINDS = {"umbrella_thorn_v2", "camel_thorn_v2", "baobab"};
    /** Blocks of air round the tree's box searched. */
    static final int PAD = 3;
    /** Quarter blocks clear off the bark for his body (half a block). */
    static final int ROOM = 2;
    /** He sets off from the ground within this many blocks of the tree's foot. */
    static final int START = 5;
    static final byte OPEN = 0, WOOD = 1, LEAF = 2, COMB = 3, GROUND = 4;
    /** His front leg and paw from the shoulder (5 px of leg, 3 of paw: half a block). */
    static final double PAW = 0.5;
    /** How far his shoulder goes out from where he stands or clings when he leans (blocks). */
    static final double LEAN = 0.3;
    /** How far below the spot his shoulder gets hanging over the side by his hind claws (hips to shoulders 0.6). */
    static final double HANG = 0.9;

    /** One tree with its comb, read at quarter-block size. */
    static final class Scene {
        final String kind;
        final double age;
        final long seed;
        final Long2ObjectMap<BlockState> at;
        final Long2ObjectMap<LimbCubes> cubes;
        final WildHives.Site site;
        final BlockPos upper, lower, holder;
        final int x0, y0, z0, nx, ny, nz;   // the grid's corner in blocks, its size in quarters
        final byte[] v;
        final IntArrayList supports = new IntArrayList();

        Scene(String kind, double age, long seed, Long2ObjectMap<BlockState> at, Long2ObjectMap<LimbCubes> cubes, WildHives.Site site) {
            this.kind = kind;
            this.age = age;
            this.seed = seed;
            this.at = at;
            this.cubes = cubes;
            this.site = site;
            this.upper = site.at();
            this.lower = site.stage().twoBlocks() ? upper.below() : upper;
            this.holder = upper.above();
            int ax = Integer.MAX_VALUE, az = Integer.MAX_VALUE, bx = Integer.MIN_VALUE, by = Integer.MIN_VALUE, bz = Integer.MIN_VALUE;
            for (long k : at.keySet()) {
                ax = Math.min(ax, BlockPos.getX(k));
                az = Math.min(az, BlockPos.getZ(k));
                bx = Math.max(bx, BlockPos.getX(k));
                by = Math.max(by, BlockPos.getY(k));
                bz = Math.max(bz, BlockPos.getZ(k));
            }
            x0 = ax - PAD;
            y0 = -1;
            z0 = az - PAD;
            nx = (bx + PAD - x0 + 1) * 4;
            ny = (by + 2 - y0 + 1) * 4;
            nz = (bz + PAD - z0 + 1) * 4;
            v = new byte[nx * ny * nz];
            fill();
        }

        int idx(int qx, int qy, int qz) {
            return (qy * nz + qz) * nx + qx;
        }

        boolean in(int qx, int qy, int qz) {
            return qx >= 0 && qy >= 0 && qz >= 0 && qx < nx && qy < ny && qz < nz;
        }

        private void put(int bx, int by, int bz, int lx, int ly, int lz, byte what) {
            int qx = (bx - x0) * 4 + lx, qy = (by - y0) * 4 + ly, qz = (bz - z0) * 4 + lz;
            if (in(qx, qy, qz)) {
                int i = idx(qx, qy, qz);
                if (v[i] == OPEN || what == WOOD) {
                    v[i] = what;
                }
            }
        }

        private void fill() {
            // the ground: a flat block under the tree (its top quarter what he stands on)
            for (int qz = 0; qz < nz; qz++) {
                for (int qx = 0; qx < nx; qx++) {
                    for (int qy = 0; qy < 4; qy++) {
                        v[idx(qx, qy, qz)] = GROUND;
                    }
                }
            }
            for (Long2ObjectMap.Entry<BlockState> e : at.long2ObjectEntrySet()) {
                long k = e.getLongKey();
                int x = BlockPos.getX(k), y = BlockPos.getY(k), z = BlockPos.getZ(k);
                if (y < 0) {
                    continue;
                }
                BlockState s = e.getValue();
                LimbCubes c = cubes.get(k);
                if (s.getBlock() instanceof AcaciaLimbBlock) {
                    if (c != null) {
                        for (int b = 0; b < 64; b++) {
                            if ((c.all() & (1L << b)) != 0) {
                                put(x, y, z, b & 3, b >> 4, (b >> 2) & 3, WOOD);
                            }
                        }
                    } else {
                        put(x, y, z, 1, 1, 1, WOOD);
                    }
                    AcaciaLimbBlock.Leaf leaf = s.getValue(AcaciaLimbBlock.LEAF);
                    if (leaf != AcaciaLimbBlock.Leaf.NONE) {
                        cell(x, y, z, LEAF, leaf.rim() ? 2 : 0);
                    }
                } else if (WildHives.passable(s)) {
                    continue;
                } else if (leafy(s)) {
                    cell(x, y, z, LEAF, 0);
                } else if (EagleNests.fullWood(s)) {
                    cell(x, y, z, WOOD, 0);
                } else {
                    // a branch or another part-block of wood: its collision boxes
                    for (AABB box : s.getCollisionShape(EmptyBlockGetter.INSTANCE, BlockPos.ZERO).toAabbs()) {
                        for (int ly = 0; ly < 4; ly++) {
                            for (int lz = 0; lz < 4; lz++) {
                                for (int lx = 0; lx < 4; lx++) {
                                    double cx = (lx + 0.5) / 4, cy = (ly + 0.5) / 4, cz = (lz + 0.5) / 4;
                                    if (cx > box.minX && cx < box.maxX && cy > box.minY && cy < box.maxY && cz > box.minZ && cz < box.maxZ) {
                                        put(x, y, z, lx, ly, lz, EagleNests.wood(s) ? WOOD : LEAF);
                                    }
                                }
                            }
                        }
                    }
                }
            }
            for (int y = lower.getY(); y <= upper.getY(); y++) {
                cell(upper.getX(), y, upper.getZ(), COMB, 0);
            }
            for (int i = 0; i < v.length; i++) {
                if (v[i] == WOOD) {
                    supports.add(i);
                }
            }
            // the ground he may set off from: its top quarter within START blocks of the foot
            int qy = 3;
            for (int qz = 0; qz < nz; qz++) {
                for (int qx = 0; qx < nx; qx++) {
                    double x = x0 + (qx + 0.5) / 4, z = z0 + (qz + 0.5) / 4;
                    if (x * x + z * z <= START * START) {
                        supports.add(idx(qx, qy, qz));
                    }
                }
            }
        }

        /** Fills a cell's quarters from layer {@code fromLy} up (keeping wood already there). */
        private void cell(int x, int y, int z, byte what, int fromLy) {
            for (int ly = fromLy; ly < 4; ly++) {
                for (int lz = 0; lz < 4; lz++) {
                    for (int lx = 0; lx < 4; lx++) {
                        put(x, y, z, lx, ly, lz, what);
                    }
                }
            }
        }

        boolean open(int qx, int qy, int qz, boolean leavesOpen) {
            if (!in(qx, qy, qz)) {
                return false;
            }
            byte b = v[idx(qx, qy, qz)];
            return b == OPEN || leavesOpen && b == LEAF;
        }

        /** The block-space middle of a quarter. */
        double bx(int qx) {
            return x0 + (qx + 0.5) / 4;
        }

        double by(int qy) {
            return y0 + (qy + 0.5) / 4;
        }

        double bz(int qz) {
            return z0 + (qz + 0.5) / 4;
        }

        /** How far a point is from the comb's blocks. */
        double fromComb(double x, double y, double z) {
            double dx = Math.max(0, Math.max(upper.getX() - x, x - (upper.getX() + 1)));
            double dy = Math.max(0, Math.max(lower.getY() - y, y - (upper.getY() + 1)));
            double dz = Math.max(0, Math.max(upper.getZ() - z, z - (upper.getZ() + 1)));
            return Math.sqrt(dx * dx + dy * dy + dz * dz);
        }

        /** How far a point is from the comb's wax: its sheets fill the block across but for a rim (0.02 at stages 5 and 6,
         * 0.12 younger), from its foot (measured on the block models: a quarter of the lower block up at stage 6 and
         * abandoned, 0.44 at stage 5, 0.6 at stage 4, 0.84 at stage 3; a one-block comb from 0.1) to the upper block's top.
         * A box round a rounded comb: a little near at its corners. */
        double fromWax(double x, double y, double z) {
            String stage = site.stage().getSerializedName();
            double rim = stage.equals("stage_5") || stage.equals("stage_6") || stage.equals("abandoned") ? 0.02 : 0.12;
            double foot = !lower.equals(upper) ? switch (stage) {
                case "stage_5" -> 0.44;
                case "stage_4" -> 0.6;
                case "stage_3" -> 0.84;
                default -> 0.26;
            } : 0.1;
            double x0w = upper.getX() + rim, x1w = upper.getX() + 1 - rim;
            double z0w = upper.getZ() + rim, z1w = upper.getZ() + 1 - rim;
            double y0w = lower.getY() + foot, y1w = upper.getY() + 1;
            double dx = Math.max(0, Math.max(x0w - x, x - x1w));
            double dy = Math.max(0, Math.max(y0w - y, y - y1w));
            double dz = Math.max(0, Math.max(z0w - z, z - z1w));
            return Math.sqrt(dx * dx + dy * dy + dz * dz);
        }

        /** How high the wood the comb hangs from reaches over the comb's top, in blocks. */
        double thickness() {
            int bx = holder.getX(), bz = holder.getZ();
            double top = 0;
            for (int y = holder.getY(); y <= holder.getY() + 2; y++) {
                boolean any = false;
                for (int ly = 0; ly < 4; ly++) {
                    for (int lz = 1; lz <= 2; lz++) {
                        for (int lx = 1; lx <= 2; lx++) {
                            int qx = (bx - x0) * 4 + lx, qy = (y - y0) * 4 + ly, qz = (bz - z0) * 4 + lz;
                            if (in(qx, qy, qz) && v[idx(qx, qy, qz)] == WOOD) {
                                top = y - holder.getY() + (ly + 1) / 4.0;
                                any = true;
                            }
                        }
                    }
                }
                if (!any) {
                    break;
                }
            }
            return top;
        }

        /** What fills the block over the wood the comb hangs from: open, wood, leaf. */
        String overHolder() {
            int wood = 0, leaf = 0;
            BlockPos o = holder.above();
            for (int ly = 0; ly < 4; ly++) {
                for (int lz = 0; lz < 4; lz++) {
                    for (int lx = 0; lx < 4; lx++) {
                        int qx = (o.getX() - x0) * 4 + lx, qy = (o.getY() - y0) * 4 + ly, qz = (o.getZ() - z0) * 4 + lz;
                        if (in(qx, qy, qz)) {
                            wood += v[idx(qx, qy, qz)] == WOOD ? 1 : 0;
                            leaf += v[idx(qx, qy, qz)] == LEAF ? 1 : 0;
                        }
                    }
                }
            }
            return leaf >= 32 ? "leaves" : wood >= 32 ? "wood" : wood + leaf >= 8 ? "some" : "open";
        }
    }

    /** One way of counting's answer for one comb. */
    static final class Way {
        /** How near (blocks) to the comb's blocks he gets standing on wood, and clinging beside it (99: not within 1.5). */
        double topNear = 99, clingNear = 99;
        int topAt = -1, clingAt = -1, topMoves, clingMoves;
        /** The way taken (to the spot on top if it is within 1 block, else the nearer), quarter middles in blocks. */
        double[][] path = new double[0][];
        boolean pathOnTop;
        /** The way's makeup: quarters climbing (clinging) and walking (on wood or ground), the longest climb (blocks), and
         * the thinnest wood walked on (wood quarters of the 3 by 3 under his feet, 9 a broad limb, 1 or 2 a twig). */
        int climbing, walking, thinnest = 9;
        double longestClimb, length;
        /** Standing on the wood nearest the comb: how far his feet are over the comb's top (blocks), and how far out
         * to the side of the comb's block (0: right over it). */
        double drop = Double.NaN, side = Double.NaN;
        /** The last stretch walked (after his last climb): its slope in degrees (up positive) and length in blocks. */
        double walkSlope = Double.NaN, walkLength;
        /** How far his reach falls short of the wax at best (blocks, 0 or less: he reaches it), leaning from on top,
         * hanging over the side, clinging beside. */
        double leanShort = 99, hangShort = 99, clingShort = 99;

        double near() {
            return Math.min(topNear, clingNear);
        }
    }

    /** The surface he can be on, and the search over it from the ground. */
    static Way search(Scene s, boolean leavesOpen, boolean room) {
        int n = s.v.length;
        boolean[] surf = new boolean[n];
        int[][] dirs = {{0, 1, 0}, {1, 0, 0}, {-1, 0, 0}, {0, 0, 1}, {0, 0, -1}};   // on top or beside wood, never under it
        IntArrayList start = new IntArrayList();
        int groundTop = 3;
        for (int si = 0; si < s.supports.size(); si++) {
            int i = s.supports.getInt(si);
            int qx = i % s.nx, qz = (i / s.nx) % s.nz, qy = i / (s.nx * s.nz);
            for (int[] d : dirs) {
                int px = qx + d[0], py = qy + d[1], pz = qz + d[2];
                if (!s.open(px, py, pz, leavesOpen)) {
                    continue;
                }
                if (room) {
                    boolean clear = true;
                    for (int r = 1; r <= ROOM && clear; r++) {
                        clear = s.open(px + d[0] * r, py + d[1] * r, pz + d[2] * r, leavesOpen);
                    }
                    if (!clear) {
                        continue;
                    }
                }
                int p = s.idx(px, py, pz);
                if (!surf[p]) {
                    surf[p] = true;
                    if (qy == groundTop && s.v[i] == GROUND) {
                        start.add(p);
                    }
                }
            }
        }
        // the cheapest way, not the fewest moves: a quarter walked on wood costs its length, one clinging twice that (a badger
        // walks a limb's top where he can and climbs only where he must; the fewest moves hugged a limb's side for nothing)
        Way w = new Way();
        int[] dist = new int[n];
        Arrays.fill(dist, Integer.MAX_VALUE);
        int[] from = new int[n];
        PriorityQueue<long[]> queue = new PriorityQueue<>((a, b) -> Long.compare(a[0], b[0]));
        for (int i = 0; i < start.size(); i++) {
            int p = start.getInt(i);
            if (dist[p] != 0) {
                dist[p] = 0;
                from[p] = -1;
                queue.add(new long[] {0, p});
            }
        }
        while (!queue.isEmpty()) {
            long[] top = queue.poll();
            int p = (int) top[1];
            if (top[0] > dist[p]) {
                continue;
            }
            int qx = p % s.nx, qz = (p / s.nx) % s.nz, qy = p / (s.nx * s.nz);
            double d = s.fromComb(s.bx(qx), s.by(qy), s.bz(qz));
            if (d <= 2.0) {
                double x = s.bx(qx), y = s.by(qy), z = s.bz(qz);
                if (onWood(s, qx, qy, qz)) {
                    w.leanShort = Math.min(w.leanShort, s.fromWax(x, y + 0.1, z) - LEAN - PAW);
                    for (double k = 0; k <= HANG + 1e-9; k += 0.125) {
                        w.hangShort = Math.min(w.hangShort, s.fromWax(x, y - k, z) - LEAN - PAW);
                    }
                } else {
                    w.clingShort = Math.min(w.clingShort, s.fromWax(x, y, z) - LEAN - PAW);
                }
            }
            if (d <= 1.5) {
                if (onWood(s, qx, qy, qz)) {
                    if (d < w.topNear - 1e-9) {
                        w.topNear = d;
                        w.topAt = p;
                        w.topMoves = dist[p];
                    }
                } else if (d < w.clingNear - 1e-9) {
                    w.clingNear = d;
                    w.clingAt = p;
                    w.clingMoves = dist[p];
                }
            }
            for (int dy = -1; dy <= 1; dy++) {
                for (int dz = -1; dz <= 1; dz++) {
                    for (int dx = -1; dx <= 1; dx++) {
                        int px = qx + dx, py = qy + dy, pz = qz + dz;
                        if ((dx | dy | dz) == 0 || !s.in(px, py, pz)) {
                            continue;
                        }
                        int q = s.idx(px, py, pz);
                        if (!surf[q]) {
                            continue;
                        }
                        int axes = (dx != 0 ? 1 : 0) + (dy != 0 ? 1 : 0) + (dz != 0 ? 1 : 0);
                        int cost = (axes == 1 ? 10 : axes == 2 ? 14 : 17) * (onWood(s, px, py, pz) ? 1 : 2);
                        if (dist[p] + cost < dist[q]) {
                            dist[q] = dist[p] + cost;
                            from[q] = p;
                            queue.add(new long[] {dist[q], q});
                        }
                    }
                }
            }
        }
        int end = w.topNear <= 1.0 || w.topNear <= w.clingNear ? w.topAt : w.clingAt;
        w.pathOnTop = end >= 0 && end == w.topAt;
        if (end >= 0) {
            List<double[]> path = new ArrayList<>();
            List<Boolean> walked = new ArrayList<>();
            double run = 0;
            int lastY = -1;
            for (int p = end; p >= 0; p = from[p]) {
                int qx = p % s.nx, qz = (p / s.nx) % s.nz, qy = p / (s.nx * s.nz);
                path.add(0, new double[] {s.bx(qx), s.by(qy), s.bz(qz)});
                walked.add(0, onWood(s, qx, qy, qz));
                if (onWood(s, qx, qy, qz)) {
                    w.walking++;
                    if (qy > 0 && s.v[s.idx(qx, qy - 1, qz)] == WOOD) {
                        int under = 0;
                        for (int dz = -1; dz <= 1; dz++) {
                            for (int dx = -1; dx <= 1; dx++) {
                                under += s.in(qx + dx, qy - 1, qz + dz) && s.v[s.idx(qx + dx, qy - 1, qz + dz)] == WOOD ? 1 : 0;
                            }
                        }
                        w.thinnest = Math.min(w.thinnest, under);
                    }
                    run = 0;
                } else {
                    w.climbing++;
                    // (walked backwards from the spot: a climb up is y falling here)
                    run = lastY > qy ? run + 0.25 : 0;
                    w.longestClimb = Math.max(w.longestClimb, run);
                }
                lastY = qy;
            }
            w.path = path.toArray(new double[0][]);
            for (int i = 1; i < w.path.length; i++) {
                double[] a = w.path[i - 1], b = w.path[i];
                w.length += Math.sqrt((a[0] - b[0]) * (a[0] - b[0]) + (a[1] - b[1]) * (a[1] - b[1]) + (a[2] - b[2]) * (a[2] - b[2]));
            }
            int first = w.path.length;
            while (first > 0 && walked.get(first - 1)) {
                first--;
            }
            if (first < w.path.length - 1 && first > 0) {
                double[] a = w.path[first], b = w.path[w.path.length - 1];
                double runH = Math.hypot(b[0] - a[0], b[2] - a[2]);
                w.walkSlope = Math.toDegrees(Math.atan2(b[1] - a[1], runH));
                w.walkLength = Math.hypot(runH, b[1] - a[1]);
            }
        }
        if (w.topAt >= 0) {
            int qx = w.topAt % s.nx, qz = (w.topAt / s.nx) % s.nz, qy = w.topAt / (s.nx * s.nz);
            w.drop = s.y0 + qy / 4.0 - (s.upper.getY() + 1);
            double dx = Math.max(0, Math.abs(s.bx(qx) - (s.upper.getX() + 0.5)) - 0.5);
            double dz = Math.max(0, Math.abs(s.bz(qz) - (s.upper.getZ() + 0.5)) - 0.5);
            w.side = Math.hypot(dx, dz);
        }
        return w;
    }

    /** Whether the quarter stands on wood or the ground (else he clings to a side). */
    static boolean onWood(Scene s, int qx, int qy, int qz) {
        if (qy == 0) {
            return true;
        }
        byte under = s.v[s.idx(qx, qy - 1, qz)];
        return under == WOOD || under == GROUND;
    }

    /** What one comb's measures came to. */
    static final class Found {
        String holder, over;
        double thickness, fromFoot;
        int height;
        Way roomy, roomyLeaves;
    }

    static Found measure(Scene s) {
        Found f = new Found();
        BlockPos h = s.holder;
        BlockState hs = s.at.get(h.asLong());
        f.holder = hs != null && EagleNests.fullWood(hs) ? "trunk" : s.cubes.containsKey(h.asLong()) ? "limb" : "branch";
        f.over = s.overHolder();
        f.thickness = s.thickness();
        f.height = s.upper.getY() + 1;
        f.fromFoot = Math.sqrt(s.upper.getX() * (double) s.upper.getX() + s.upper.getZ() * (double) s.upper.getZ());
        f.roomy = search(s, false, true);
        f.roomyLeaves = search(s, true, true);
        return f;
    }

    static boolean leafy(BlockState s) {
        return s.getBlock() instanceof TreeLeavesBlock || s.getBlock() instanceof AcaciaLeavesBlock || s.is(BlockTags.LEAVES)
                || s.is(TreeBlocks.TREE_LEAVES);
    }

    // ---------------------------------------------------------------- the trees

    @Nullable
    static Scene bigTree(GiantTreeStructure.Pick pick, BlockPos foot) {
        TreePlacer.Placed tree = TreePlacer.placed(pick.kind(), pick.seed(), pick.age(), pick.stage());
        if (!WildHives.mayHold(pick, tree) || !TreeHoles.newLand(pick, tree).isEmpty()) {
            return null;
        }
        WildHives.Site site = WildHives.site(tree, pick.kind(), pick.age(), foot);
        if (site == null || site.kind() != WildHives.Kind.HANGING) {
            return null;
        }
        Long2ObjectOpenHashMap<BlockState> at = new Long2ObjectOpenHashMap<>(tree.size());
        Long2ObjectOpenHashMap<LimbCubes> cubes = new Long2ObjectOpenHashMap<>();
        for (int i = 0; i < tree.size(); i++) {
            long k = BlockPos.asLong(tree.xs()[i], tree.ys()[i], tree.zs()[i]);
            at.put(k, tree.states()[i]);
            if (tree.cubesAt(i) != null) {
                cubes.put(k, tree.cubesAt(i));
            }
        }
        return new Scene(pick.kind(), pick.age(), pick.seed(), at, cubes, site);
    }

    @Nullable
    static Scene fig(int seed, String age) {
        BlockPos foot = new BlockPos(seed * 97, 0, seed * 31);
        FloodplainTreePiece.Shape shape = FloodplainTreePiece.shape(new FloodplainTreeStructure.Tree("fig", seed, age, foot));
        Long2ObjectOpenHashMap<BlockState> at = new Long2ObjectOpenHashMap<>(shape.blocks());
        WildHives.Site site = WildHives.site(at, new Long2ObjectOpenHashMap<>(), foot);
        return site == null ? null : new Scene("fig_" + age, 0, seed, at, new Long2ObjectOpenHashMap<>(), site);
    }

    // ---------------------------------------------------------------- the report

    /** A group's totals. */
    static final class Tally {
        final String name;
        final List<Found> all = new ArrayList<>();

        Tally(String name) {
            this.name = name;
        }

        String line() {
            int n = all.size();
            if (n == 0) {
                return String.format(Locale.ROOT, "  %s: no combs%n", name);
            }
            int trunk = 0, limb = 0, branch = 0, overOpen = 0, overWood = 0, overLeaves = 0, overSome = 0;
            double thick = 0, height = 0, out = 0;
            int hMin = 99, hMax = 0;
            for (Found f : all) {
                trunk += f.holder.equals("trunk") ? 1 : 0;
                limb += f.holder.equals("limb") ? 1 : 0;
                branch += f.holder.equals("branch") ? 1 : 0;
                overOpen += f.over.equals("open") ? 1 : 0;
                overWood += f.over.equals("wood") ? 1 : 0;
                overLeaves += f.over.equals("leaves") ? 1 : 0;
                overSome += f.over.equals("some") ? 1 : 0;
                thick += f.thickness;
                height += f.height;
                hMin = Math.min(hMin, f.height);
                hMax = Math.max(hMax, f.height);
                out += f.fromFoot;
            }
            StringBuilder b = new StringBuilder();
            b.append(String.format(Locale.ROOT, "  %s: %d combs, top %.1f blocks up (%d to %d), %.1f out from the foot%n", name, n, height / n, hMin, hMax, out / n));
            b.append(String.format(Locale.ROOT, "    hung from: trunk %d, acacia limb %d, other branch %d; its wood %.2f blocks thick over the comb%n",
                    trunk, limb, branch, thick / n));
            b.append(String.format(Locale.ROOT, "    the block over that wood: open %d, partly filled %d, wood %d, leaves %d%n", overOpen, overSome, overWood, overLeaves));
            b.append(way("leaves stop him", n, f -> f.roomy));
            b.append(way("through leaves", n, f -> f.roomyLeaves));
            return b.toString();
        }

        private String way(String label, int n, java.util.function.Function<Found, Way> pick) {
            double[] reach = {0.5, 0.75, 1.0, 1.5};
            int[] top = new int[reach.length], cling = new int[reach.length], either = new int[reach.length];
            int paths = 0, twig = 0;
            double blocks = 0, climbShare = 0, longest = 0;
            for (Found f : all) {
                Way w = pick.apply(f);
                for (int r = 0; r < reach.length; r++) {
                    top[r] += w.topNear <= reach[r] ? 1 : 0;
                    cling[r] += w.clingNear <= reach[r] ? 1 : 0;
                    either[r] += w.near() <= reach[r] ? 1 : 0;
                }
                if (w.path.length > 0 && w.near() <= 1.0) {
                    paths++;
                    blocks += w.length;
                    climbShare += (double) w.climbing / Math.max(1, w.climbing + w.walking);
                    longest += w.longestClimb;
                    twig += w.thinnest <= 2 ? 1 : 0;
                }
            }
            StringBuilder b = new StringBuilder(String.format(Locale.ROOT, "    %s (room for his body):%n", label));
            b.append(row("on top of wood, the comb within", top, reach, n));
            b.append(row("clinging beside, the comb within", cling, reach, n));
            b.append(row("either, the comb within", either, reach, n));
            int lean = 0, hang = 0, clingR = 0, leanOrCling = 0, any = 0;
            for (Found f : all) {
                Way w = pick.apply(f);
                lean += w.leanShort <= 0 ? 1 : 0;
                hang += w.hangShort <= 0 ? 1 : 0;
                clingR += w.clingShort <= 0 ? 1 : 0;
                leanOrCling += w.leanShort <= 0 || w.clingShort <= 0 ? 1 : 0;
                any += w.leanShort <= 0 || w.hangShort <= 0 || w.clingShort <= 0 ? 1 : 0;
            }
            b.append(String.format(Locale.ROOT, "      his paw reaches the wax (my estimate of his reach): leaning from on top %3.0f%%, hanging over the side by his hind claws %3.0f%%, clinging beside %3.0f%%; leaning or clinging %3.0f%%, any %3.0f%%%n",
                    100.0 * lean / n, 100.0 * hang / n, 100.0 * clingR / n, 100.0 * leanOrCling / n, 100.0 * any / n));
            b.append(String.format(Locale.ROOT, "      the way to a spot within 1 block: %.1f blocks, %.0f%% of it clinging (climbing), longest straight climb %.1f blocks; over a twig (half a block or less) %d of %d%n",
                    paths == 0 ? 0 : blocks / paths, paths == 0 ? 0 : 100 * climbShare / paths, paths == 0 ? 0 : longest / paths, twig, paths));
            // standing on the wood within 1 block of the comb: how far down to the comb's top, and how far out to its side
            int[] drops = new int[6];
            int stands = 0, overIt = 0;
            for (Found f : all) {
                Way w = pick.apply(f);
                if (w.topNear <= 1.0 && !Double.isNaN(w.drop)) {
                    stands++;
                    double d = w.drop;
                    drops[d <= 0.25 ? 0 : d <= 0.5 ? 1 : d <= 0.75 ? 2 : d <= 1.0 ? 3 : d <= 1.25 ? 4 : 5]++;
                    overIt += w.side < 0.01 ? 1 : 0;
                }
            }
            b.append(String.format(Locale.ROOT, "      standing within 1 block (%d): his feet over the comb's top by 0.25 or less %d, 0.5 %d, 0.75 %d, 1.0 %d, 1.25 %d, more %d; right over the comb %d, out to its side %d%n",
                    stands, drops[0], drops[1], drops[2], drops[3], drops[4], drops[5], overIt, stands - overIt));
            // the last stretch walked to the comb (out along the limb): its slope and length
            int[] slopes = new int[5];
            int walks = 0;
            double walkLen = 0;
            for (Found f : all) {
                Way w = pick.apply(f);
                if (w.near() <= 1.0 && !Double.isNaN(w.walkSlope) && w.walkLength >= 1) {
                    walks++;
                    walkLen += w.walkLength;
                    double a = w.walkSlope;
                    slopes[a < -15 ? 0 : a <= 15 ? 1 : a <= 30 ? 2 : a <= 45 ? 3 : 4]++;
                }
            }
            b.append(String.format(Locale.ROOT, "      the last walk to it (%d ways, %.1f blocks): downhill %d, level (within 15 degrees) %d, up 15 to 30 %d, up 30 to 45 %d, steeper %d%n",
                    walks, walks == 0 ? 0 : walkLen / walks, slopes[0], slopes[1], slopes[2], slopes[3], slopes[4]));
            return b.toString();
        }

        private static String row(String label, int[] counts, double[] reach, int n) {
            StringBuilder b = new StringBuilder(String.format(Locale.ROOT, "      %-34s", label));
            for (int r = 0; r < reach.length; r++) {
                b.append(String.format(Locale.ROOT, " %.2f: %3d%%", reach[r], 100 * counts[r] / n));
            }
            return b.append('\n').toString();
        }
    }

    @Test
    void whereCombsHangAndHowABadgerGetsThere() throws java.io.IOException {
        StringBuilder out = new StringBuilder("The honey badger's hive raid, step 0: new land's hanging combs and the way up\n");
        out.append("(a badger as a point on the wood's surface at quarter-block size, on top or beside wood, never under it;\n");
        out.append(" with half a block clear off the bark; 'within' is how near his point gets to the comb's blocks)\n\n");
        List<Scene> samples = new ArrayList<>();
        List<Found> sampleFinds = new ArrayList<>();

        // New land's big trees by its own dice: the trees with no hole are the ones that hang a comb
        RandomSource random = RandomSource.create(20261210L);
        Tally[] byKind = {new Tally(KINDS[0]), new Tally(KINDS[1]), new Tally(KINDS[2])};
        Tally allBig = new Tally("every big tree");
        int picks = 1000, combs = 0;
        int[] shown = new int[5];
        long t0 = System.nanoTime();
        for (int i = 0; i < picks; i++) {
            GiantTreeStructure.Pick pick = GiantTreeStructure.pick("big", random);
            Scene s = bigTree(pick, new BlockPos(i * 97, 64, i * 31));
            if (s == null) {
                continue;
            }
            combs++;
            Found f = measure(s);
            byKind[List.of(KINDS).indexOf(pick.kind())].all.add(f);
            allBig.all.add(f);
            // a few of each case for the picture page: above, beside only, through leaves only, not at all
            int c = f.roomy.topNear <= 0.75 ? 0 : f.roomy.clingNear <= 0.75 ? 1 : f.roomyLeaves.near() <= 0.75 ? 2 : 3;
            if (shown[c] < 4) {
                shown[c]++;
                samples.add(s);
                sampleFinds.add(f);
            }
        }
        out.append(String.format(Locale.ROOT, "New land's big trees: %d picked by its dice, %d living ones with no hole and a place for a comb (%.0f ms a tree)%n",
                picks, combs, (System.nanoTime() - t0) / 1e6 / Math.max(1, combs)));
        for (Tally t : byKind) {
            out.append(t.line());
        }
        out.append(allBig.line());

        // the grown figs of the floodplain
        out.append("\nGrown figs (the floodplain):\n");
        Tally figs = new Tally("figs");
        for (String age : new String[] {"mature", "grown"}) {
            Tally t = new Tally("fig " + age);
            for (int seed = 1; seed <= 40; seed++) {
                Scene s = fig(seed, age);
                if (s == null) {
                    continue;
                }
                Found f = measure(s);
                t.all.add(f);
                figs.all.add(f);
                if (shown[4] < 4 && f.roomy.near() <= 1.0) {
                    shown[4]++;
                    samples.add(s);
                    sampleFinds.add(f);
                }
            }
            out.append(t.line());
        }
        out.append(figs.line());

        Files.createDirectories(Path.of("build"));
        Files.writeString(Path.of("build/badger_hive_reach.txt"), out.toString());
        Files.writeString(Path.of("build/badger_hive_samples.json"), samplesJson(samples, sampleFinds));
        System.out.println(out);
    }

    /** The picture page's trees: every cell of each tree (a limb with its cube mask), its comb, and the ways up. */
    static String samplesJson(List<Scene> scenes, List<Found> finds) {
        StringBuilder b = new StringBuilder("[");
        for (int i = 0; i < scenes.size(); i++) {
            Scene s = scenes.get(i);
            Found f = finds.get(i);
            b.append(i == 0 ? "\n" : ",\n").append("{\"kind\":\"").append(s.kind).append("\",\"age\":").append(s.age)
                    .append(",\"seed\":").append(s.seed).append(",\"stage\":\"").append(s.site.stage().getSerializedName())
                    .append("\",\"facing\":\"").append(s.site.facing().getName()).append("\",\"holder\":\"").append(f.holder)
                    .append("\",\"over\":\"").append(f.over).append("\",\"thickness\":").append(f.thickness)
                    .append(",\"comb\":[").append(xyz(s.upper)).append(',').append(xyz(s.lower)).append(']');
            way(b, s, "roomy", f.roomy);
            way(b, s, "roomyLeaves", f.roomyLeaves);
            b.append(",\"cells\":[");
            boolean first = true;
            for (Long2ObjectMap.Entry<BlockState> e : s.at.long2ObjectEntrySet()) {
                long k = e.getLongKey();
                int x = BlockPos.getX(k), y = BlockPos.getY(k), z = BlockPos.getZ(k);
                BlockState st = e.getValue();
                if (y < 0 || WildHives.passable(st)) {
                    continue;
                }
                LimbCubes c = s.cubes.get(k);
                boolean limb = st.getBlock() instanceof AcaciaLimbBlock;
                int kind = limb ? (st.getValue(AcaciaLimbBlock.LEAF) != AcaciaLimbBlock.Leaf.NONE ? 4 : 2)
                        : leafy(st) ? 3 : EagleNests.fullWood(st) ? 1 : 5;
                b.append(first ? "" : ",").append('[').append(x).append(',').append(y).append(',').append(z).append(',').append(kind);
                if (c != null) {
                    b.append(",\"").append(Long.toHexString(c.all())).append('"');
                }
                b.append(']');
                first = false;
            }
            b.append("]}");
        }
        return b.append("\n]\n").toString();
    }

    /** A way's answer and its path (quarter middles in blocks), or null. */
    static void way(StringBuilder b, Scene s, String name, Way w) {
        b.append(",\"").append(name).append("\":");
        if (w.path.length == 0) {
            b.append("null");
            return;
        }
        b.append(String.format(Locale.ROOT, "{\"onTop\":%s,\"topNear\":%.2f,\"clingNear\":%.2f,\"leanShort\":%.2f,\"hangShort\":%.2f,\"clingShort\":%.2f,\"path\":[",
                w.pathOnTop, w.topNear, w.clingNear, w.leanShort, w.hangShort, w.clingShort));
        for (int i = 0; i < w.path.length; i++) {
            double[] q = w.path[i];
            b.append(i == 0 ? "" : ",").append(String.format(Locale.ROOT, "[%.3f,%.3f,%.3f]", q[0], q[1], q[2]));
        }
        b.append("]}");
    }

    static String xyz(BlockPos p) {
        return p.getX() + "," + p.getY() + "," + p.getZ();
    }
}
