package com.antcolonies.savanna.tree.acacia;

import java.util.ArrayList;
import java.util.List;

import org.jetbrains.annotations.Nullable;

import com.antcolonies.savanna.block.AcaciaTrunkBlock;
import com.antcolonies.savanna.block.AcaciaTrunkBlockEntity;
import com.antcolonies.savanna.block.AcaciaTrunkBlockEntity.Laid;
import com.antcolonies.savanna.block.AcaciaTrunkBlockEntity.Rings;
import com.antcolonies.savanna.worldgen.TreePlacer;

import it.unimi.dsi.fastutil.longs.LongArrayList;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;

/**
 * The trunk rings of lying wood (step 3 of {@code docs/plans/trunk-rings.md}): a fallen new acacia's log and stubs and
 * the dead logs lying round new land. Each piece has one straight middle line, decided when it is laid (a fallen tree's
 * from the page's own pieces, {@link AcaciaTree#fallen}; a dead log's from the way its wood runs) and remembered by its
 * cut blocks; its broken ends come with its shape ({@link Laid}): the stump's top, the log's foot and the stubs' tips (the
 * approved preview's rule), a dead log's end toward the tree it broke from.
 */
public final class LyingWood {
    private LyingWood() {
    }

    /**
     * A piece of lying wood's middle line (block places, a block's middle at +0.5): a point {@code a} on it, its way
     * {@code u}, where the piece ends along it ({@code a0}, {@code a1}: how far from {@code a} across the ground, as the
     * wood was laid: a block whose middle is within 0.35 past an end is still the piece's), its radius, rings and heart.
     */
    public record Line(double ax, double ay, double az, double ux, double uy, double uz, double a0, double a1, double rad, int count,
                       double heart) {

        private double flat() {
            return Math.max(1e-6, Math.hypot(ux, uz));
        }

        /** How far along the line a point is from {@code a}, along its way. */
        double along(double x, double y, double z) {
            return (x - ax) * ux + (y - ay) * uy + (z - az) * uz;
        }

        /** How far along the line a point is from {@code a} across the ground (as {@code a0}, {@code a1}). */
        double across(double x, double z) {
            return ((x - ax) * ux + (z - az) * uz) / flat();
        }

        /**
         * Whether a block's middle is past the piece's end beyond {@code a0} (or {@code a1}): wood there would have been
         * the piece's own, so a side facing it is a broken end, not bark (the one rule {@code TrunkRings.skin3} keeps).
         */
        public boolean pastStart(double x, double z) {
            return across(x, z) < a0 - 0.35;
        }

        public boolean pastEnd(double x, double z) {
            return across(x, z) > a1 + 0.35;
        }

        /** How far a point is from the piece: from the line between its ends. */
        public double reach(double x, double y, double z) {
            double f = flat();
            double h = ((x - ax) * ux + (z - az) * uz) / f;
            double t = Math.max(a0, Math.min(a1, h)) / f;
            return Math.sqrt(sq(x - ax - ux * t) + sq(y - ay - uy * t) + sq(z - az - uz * t));
        }

        /** How far a point is from the line, square to it. */
        double perp(double x, double y, double z) {
            double t = along(x, y, z);
            return Math.sqrt(sq(x - ax - ux * t) + sq(y - ay - uy * t) + sq(z - az - uz * t));
        }

        /** The rings of the block at {@code x, y, z} on this line ({@code box}: the wood round it, {@link Rings#box}). */
        public Rings rings(int x, int y, int z, long[] box) {
            double t = along(x + 0.5, y + 0.5, z + 0.5), shift = t * flat();
            return Rings.lying((float) (ax + ux * t - x), (float) (ay + uy * t - y), (float) (az + uz * t - z), (float) ux, (float) uy,
                    (float) uz, count, (float) heart, (float) (a0 - shift), (float) (a1 - shift), (float) rad, box);
        }

        /** The line a block's lying rings hold (the block at {@code x, y, z}). */
        public static Line of(Rings r, int x, int y, int z) {
            // in double: a block number of millions plus a float would lose the fraction
            return new Line(x + (double) r.ax(), y + (double) r.ay(), z + (double) r.az(), r.ux(), r.uy(), r.uz(), r.a0(), r.a1(), r.rad(), r.count(),
                    r.heart());
        }

        /** Whether another line is this one (two blocks of one piece remember it). */
        public boolean same(Line o) {
            return Math.abs(ux * o.ux + uy * o.uy + uz * o.uz) > 0.999 && perp(o.ax, o.ay, o.az) < 0.02;
        }
    }

    // ---------------------------------------------------------------- a fallen new acacia

    /**
     * A fallen new acacia's shape ({@code p}, as {@code AcaciaPlacer.lie} gives it: the stump fixed, the rest lying) with
     * what each of its blocks is laid with: every block of the log and stubs (its broken ends cut, with the rings of its
     * piece), and the stump's top blocks (cut on top, the standing trunk's rings, as a cut stump in play gets them). The
     * rest null.
     */
    public static Laid[] fallen(TreePlacer.Placed p, boolean umbrella, char form, int page, double age) {
        AcaciaTree.Fallen f = AcaciaTree.fallen(AcaciaSkeleton.of(umbrella, form, page), age);
        double heart = TrunkRings.heartShare(umbrella, age);
        int n = p.size();
        LongOpenHashSet wood = new LongOpenHashSet();
        for (int i = 0; i < n; i++) {
            if (p.states()[i].getBlock() instanceof AcaciaTrunkBlock) {
                wood.add(BlockPos.asLong(p.xs()[i], p.ys()[i], p.zs()[i]));
            }
        }
        // each lying piece's line (its middle as laySolidLog lays it) and which blocks are its
        List<AcaciaTree.Piece> pieces = f.lying();
        int k = pieces.size();
        double[][] a = new double[k][], b = new double[k][];
        int[] of = new int[n];
        java.util.Arrays.fill(of, -1);
        double[] maxR = new double[k];
        Line[] raw = new Line[k];
        for (int j = 0; j < k; j++) {
            AcaciaTree.Piece pc = pieces.get(j);
            a[j] = new double[] { pc.ax() + 0.5, AcaciaTree.Piece.middle(pc.ra()) + 0.5, pc.az() + 0.5 };
            b[j] = new double[] { pc.bx() + 0.5, AcaciaTree.Piece.middle(pc.rb()) + 0.5, pc.bz() + 0.5 };
            double[] u = TrunkRings.unit(new double[] { b[j][0] - a[j][0], b[j][1] - a[j][1], b[j][2] - a[j][2] });
            raw[j] = new Line(a[j][0], a[j][1], a[j][2], u[0], u[1], u[2], 0, Math.hypot(b[j][0] - a[j][0], b[j][2] - a[j][2]),
                    Math.max(pc.ra(), pc.rb()), 3, heart);
        }
        for (int i = 0; i < n; i++) {
            if (!(p.states()[i].getBlock() instanceof AcaciaTrunkBlock) || fixed(p, i)) {
                continue;
            }
            double x = p.xs()[i] + 0.5, y = p.ys()[i] + 0.5, z = p.zs()[i] + 0.5, best = Double.MAX_VALUE;
            for (int j = 0; j < k; j++) {
                double d = raw[j].reach(x, y, z) / raw[j].rad();
                if (d < best) {
                    best = d;
                    of[i] = j;
                }
            }
            if (of[i] >= 0) {
                maxR[of[i]] = Math.max(maxR[of[i]], raw[of[i]].perp(x, y, z) + 0.7);
            }
        }
        Line[] lines = new Line[k];
        for (int j = 0; j < k; j++) {
            Line r = raw[j];
            lines[j] = new Line(r.ax, r.ay, r.az, r.ux, r.uy, r.uz, r.a0, r.a1, r.rad, TrunkRings.ringCount(maxR[j]), heart);
        }
        TrunkCuts.Shape stump = TrunkCuts.shape(p, umbrella, form, page);
        Laid[] out = new Laid[n];
        for (int i = 0; i < n; i++) {
            if (!(p.states()[i].getBlock() instanceof AcaciaTrunkBlock)) {
                continue;
            }
            int x = p.xs()[i], y = p.ys()[i], z = p.zs()[i];
            if (fixed(p, i)) {
                // the stump's top, where the trunk broke off (the preview: its top blocks within its radius and a bit)
                if (!wood.contains(BlockPos.asLong(x, y + 1, z)) && Math.hypot(x, z) <= f.rMid() + 0.35) {
                    long[] slice = Rings.mask((dx, dz) -> stump.trunk().contains(BlockPos.asLong(x + dx, y, z + dz)));
                    out[i] = new Laid(1 << Direction.UP.get3DDataValue(), TrunkCuts.rings(stump.axis(), stump.count(), heart, x, y, z, slice),
                            false);
                }
                continue;
            }
            int j = of[i];
            if (j < 0) {
                out[i] = Laid.LYING;
                continue;
            }
            Line l = lines[j];
            boolean stub = pieces.get(j).stub();
            int faces = 0;
            for (Direction d : Direction.values()) {
                int nx = x + d.getStepX(), nz = z + d.getStepZ();
                if (wood.contains(BlockPos.asLong(nx, y + d.getStepY(), nz))) {
                    continue;
                }
                // the log's foot, where it broke from the stump; a stub's tip, where it broke from the crown (the preview's
                // ends; the log's top runs into its stubs)
                if (stub ? l.pastEnd(nx + 0.5, nz + 0.5) : l.pastStart(nx + 0.5, nz + 0.5)) {
                    faces |= 1 << d.get3DDataValue();
                }
            }
            out[i] = faces == 0 ? Laid.LYING : new Laid(faces, l.rings(x, y, z, box(wood, x, y, z)), true);
        }
        return out;
    }

    private static boolean fixed(TreePlacer.Placed p, int i) {
        return p.lying() == null || p.lying().slice()[i] == TreePlacer.FIXED;
    }

    /** The wood round a block as a lying piece's box ({@link Rings#box}). */
    static long[] box(LongOpenHashSet wood, int x, int y, int z) {
        return Rings.box((dx, dy, dz) -> wood.contains(BlockPos.asLong(x + dx, y + dy, z + dz)));
    }

    // ---------------------------------------------------------------- a dead log lying round new land

    /**
     * Dead logs lying loose round a tree of new land ({@code TreePlacer.litter} of a new acacia: a giant limb broken off
     * a living tree, a fallen young tree's root plate), each piece of its dead trunk wood (its blocks touching at a side,
     * an edge or a corner) with its line from the way it
     * runs ({@link #line}), and its end toward the tree's foot broken (my pick: where it broke off; its far end runs out
     * into branches). Null where nothing is laid.
     */
    public static Laid[] litter(TreePlacer.Placed p, boolean umbrella) {
        int n = p.size();
        LongOpenHashSet wood = new LongOpenHashSet();
        it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap index = new it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap();
        for (int i = 0; i < n; i++) {
            if (p.states()[i].getBlock() instanceof AcaciaTrunkBlock) {
                long key = BlockPos.asLong(p.xs()[i], p.ys()[i], p.zs()[i]);
                wood.add(key);
                index.put(key, i);
            }
        }
        Laid[] out = new Laid[n];
        double heart = TrunkRings.heartShare(umbrella, 1.0);
        LongOpenHashSet seen = new LongOpenHashSet();
        for (long start : wood) {
            if (!seen.add(start)) {
                continue;
            }
            LongArrayList piece = new LongArrayList();
            java.util.ArrayDeque<Long> q = new java.util.ArrayDeque<>();
            q.add(start);
            while (!q.isEmpty()) {
                long c = q.poll();
                piece.add(c);
                // touching at a side, an edge or a corner: a limb drawn on a slant steps diagonally
                for (int dx = -1; dx <= 1; dx++) {
                    for (int dy = -1; dy <= 1; dy++) {
                        for (int dz = -1; dz <= 1; dz++) {
                            long o = BlockPos.offset(c, dx, dy, dz);
                            if (wood.contains(o) && seen.add(o)) {
                                q.add(o);
                            }
                        }
                    }
                }
            }
            List<double[]> mids = new ArrayList<>();
            for (long c : piece) {
                mids.add(new double[] { BlockPos.getX(c) + 0.5, BlockPos.getY(c) + 0.5, BlockPos.getZ(c) + 0.5 });
            }
            Line l = line(mids, heart);
            if (l == null) {
                continue;
            }
            double f = Math.hypot(l.ux, l.uz);
            double[] e0 = { l.ax + l.ux * l.a0 / f, l.az + l.uz * l.a0 / f }, e1 = { l.ax + l.ux * l.a1 / f, l.az + l.uz * l.a1 / f };
            boolean nearStart = Math.hypot(e0[0] - 0.5, e0[1] - 0.5) <= Math.hypot(e1[0] - 0.5, e1[1] - 0.5);
            for (long c : piece) {
                int x = BlockPos.getX(c), y = BlockPos.getY(c), z = BlockPos.getZ(c);
                int faces = 0;
                for (Direction d : Direction.values()) {
                    double nx = x + d.getStepX() + 0.5, nz = z + d.getStepZ() + 0.5;
                    if (!wood.contains(BlockPos.offset(c, d)) && (nearStart ? l.pastStart(nx, nz) : l.pastEnd(nx, nz))) {
                        faces |= 1 << d.get3DDataValue();
                    }
                }
                out[index.get(c)] = faces == 0 ? Laid.LYING : new Laid(faces, l.rings(x, y, z, box(wood, x, y, z)), true);
            }
        }
        return out;
    }

    /**
     * The middle line of a piece of wood from the way its blocks run ({@code mids}: their middles): the main way of the
     * blocks (it runs at least half again as far that way as any other) if it lies more across than up, null if it
     * stands or is too round to tell (fewer than 3 blocks).
     */
    public static @Nullable Line line(List<double[]> mids, double heart) {
        int n = mids.size();
        if (n < 3) {
            return null;
        }
        double cx = 0, cy = 0, cz = 0;
        for (double[] m : mids) {
            cx += m[0];
            cy += m[1];
            cz += m[2];
        }
        cx /= n;
        cy /= n;
        cz /= n;
        double[][] c = new double[3][3];
        for (double[] m : mids) {
            double[] d = { m[0] - cx, m[1] - cy, m[2] - cz };
            for (int r = 0; r < 3; r++) {
                for (int s = 0; s < 3; s++) {
                    c[r][s] += d[r] * d[s] / n;
                }
            }
        }
        double[] u = main(c, new double[] { 0.8, 0.3, 0.5 });
        double l1 = quad(c, u);
        double[][] rest = new double[3][3];
        for (int r = 0; r < 3; r++) {
            for (int s = 0; s < 3; s++) {
                rest[r][s] = c[r][s] - l1 * u[r] * u[s];
            }
        }
        double l2 = quad(rest, main(rest, new double[] { -u[2] + 0.1, 0.7, u[0] + 0.2 }));
        if (l1 < 2.25 * l2 || Math.abs(u[1]) > 0.7) {
            return null;                                     // too round to tell, or it stands
        }
        double f = Math.hypot(u[0], u[2]), a0 = Double.MAX_VALUE, a1 = -Double.MAX_VALUE, maxP = 0;
        Line probe = new Line(cx, cy, cz, u[0], u[1], u[2], 0, 0, 1, 3, heart);
        for (double[] m : mids) {
            double h = ((m[0] - cx) * u[0] + (m[2] - cz) * u[2]) / f;
            a0 = Math.min(a0, h);
            a1 = Math.max(a1, h);
            maxP = Math.max(maxP, probe.perp(m[0], m[1], m[2]));
        }
        return new Line(cx, cy, cz, u[0], u[1], u[2], a0, a1, maxP + 0.5, TrunkRings.ringCount(maxP + 0.7), heart);
    }

    /** The main way of a spread (its largest eigenvector, by repeated multiplying). */
    private static double[] main(double[][] c, double[] start) {
        double[] v = TrunkRings.unit(start);
        for (int it = 0; it < 60; it++) {
            double[] w = { c[0][0] * v[0] + c[0][1] * v[1] + c[0][2] * v[2], c[1][0] * v[0] + c[1][1] * v[1] + c[1][2] * v[2],
                    c[2][0] * v[0] + c[2][1] * v[1] + c[2][2] * v[2] };
            double len = Math.sqrt(w[0] * w[0] + w[1] * w[1] + w[2] * w[2]);
            if (len < 1e-12) {
                return v;
            }
            v = new double[] { w[0] / len, w[1] / len, w[2] / len };
        }
        return v;
    }

    private static double quad(double[][] c, double[] v) {
        double s = 0;
        for (int r = 0; r < 3; r++) {
            for (int t = 0; t < 3; t++) {
                s += v[r] * c[r][t] * v[t];
            }
        }
        return s;
    }

    private static double sq(double v) {
        return v * v;
    }
}
