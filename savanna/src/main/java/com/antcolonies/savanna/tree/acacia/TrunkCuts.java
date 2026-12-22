package com.antcolonies.savanna.tree.acacia;

import java.util.Map;

import org.jetbrains.annotations.Nullable;

import com.antcolonies.savanna.block.AcaciaTrunkBlock;
import com.antcolonies.savanna.block.AcaciaTrunkBlockEntity;
import com.antcolonies.savanna.registry.AcaciaBlocks;
import com.antcolonies.savanna.tree.Forest;
import com.antcolonies.savanna.tree.TreeKind;
import com.antcolonies.savanna.tree.TreeLife;
import com.antcolonies.savanna.worldgen.TreePlacer;

import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/**
 * The trunk rings' memory (step 1 of {@code docs/plans/trunk-rings.md}): when a new acacia's trunk wood goes (a chop, a
 * blast, termites eating a dead block, the trunk above the stump falling), the trunk blocks of the same tree that it
 * touched are cut on those sides ({@link AcaciaTrunkBlock#CUT}), and a block cut the first time is given its rings: the
 * trunk's middle line from the tree book's own curve (the skeleton the shape is grown from, as the preview draws it),
 * the tree's ring count and heartwood share by its size and age, and its slice as it grew. A trunk the book does not
 * know (a dead log lying in new land, a test's) takes its slice's middle and a grown tree's heart.
 */
public final class TrunkCuts {
    /** Where a player is breaking a trunk block right now (its {@code playerWillDestroy}, then its removal, on one thread). */
    private static final ThreadLocal<BlockPos> PLAYER = new ThreadLocal<>();
    /** How deep in a hush this thread is: wood going cuts nothing (a fallen log landing, its shape says what broke). */
    private static final ThreadLocal<int[]> HUSH = ThreadLocal.withInitial(() -> new int[1]);

    private TrunkCuts() {
    }

    /** Wood going cuts nothing beside it until the hush ends (nested: each {@code true} ended by a {@code false}). */
    public static void hush(boolean on) {
        HUSH.get()[0] += on ? 1 : -1;
    }

    /** A trunk block's state, cut. */
    public static BlockState cut(BlockState state) {
        return state.hasProperty(AcaciaTrunkBlock.CUT) ? state.setValue(AcaciaTrunkBlock.CUT, true) : state;
    }

    /** A player is breaking the trunk block at {@code pos}: the cut it leaves is fresh. */
    public static void byPlayer(BlockPos pos) {
        PLAYER.set(pos.immutable());
    }

    /** The kind a block is a trunk or dead trunk of, null if neither. */
    public static @Nullable AcaciaBlocks.Kind kindOf(Block b) {
        for (AcaciaBlocks.Kind k : AcaciaBlocks.KINDS) {
            if (b == k.trunk().get() || b == k.deadTrunk().get()) {
                return k;
            }
        }
        return null;
    }

    /**
     * The trunk wood at {@code pos} has gone ({@code was} its block, {@code be} its block entity if it was cut itself): each
     * trunk block of the same block beside it (living beside living, dead beside dead: a dead log against a living trunk
     * never cuts it) is cut on the side that faced it, weathered unless a player made the cut.
     */
    public static void woodGone(ServerLevel level, BlockPos pos, BlockState was, @Nullable AcaciaTrunkBlockEntity be) {
        boolean byPlayer = pos.equals(PLAYER.get());
        PLAYER.remove();
        AcaciaBlocks.Kind kind = kindOf(was.getBlock());
        if (kind == null || HUSH.get()[0] > 0) {
            return;
        }
        for (Direction d : Direction.values()) {
            BlockPos n = pos.relative(d);
            if (!level.isLoaded(n)) {
                continue;
            }
            BlockState ns = level.getBlockState(n);
            if (ns.getBlock() != was.getBlock()) {
                continue;
            }
            if (!AcaciaTrunkBlock.isCut(ns)) {
                level.setBlock(n, ns.setValue(AcaciaTrunkBlock.CUT, true), Block.UPDATE_CLIENTS);
            }
            if (!(level.getBlockEntity(n) instanceof AcaciaTrunkBlockEntity cut)) {
                continue;
            }
            if (cut.rings() == null) {
                cut.setRings(rings(level, n, pos, be, was.getBlock(), kind, owner(level, n)));
            }
            cut.cut(d.getOpposite(), !byPlayer);
        }
    }

    /**
     * Whether trunk wood beside {@code pos} shows bark toward it (a gap the tree never grew into, a mound dug away), not
     * a cut: the tree book grows wood again only into such a gap (chops stay open).
     */
    public static boolean barkToward(LevelAccessor level, BlockPos pos) {
        for (Direction d : Direction.values()) {
            BlockPos n = pos.relative(d);
            BlockState ns = level.getBlockState(n);
            if (!(ns.getBlock() instanceof AcaciaTrunkBlock)) {
                continue;
            }
            if (!AcaciaTrunkBlock.isCut(ns) || !(level.getBlockEntity(n) instanceof AcaciaTrunkBlockEntity cut) || !cut.isCut(d.getOpposite())) {
                return true;
            }
        }
        return false;
    }

    /** A block as the tree's shape has it: a trunk's cut taken off (its shape never says cut). */
    public static BlockState uncut(BlockState state) {
        return AcaciaTrunkBlock.isCut(state) ? state.setValue(AcaciaTrunkBlock.CUT, false) : state;
    }

    /** {@code state}, the tree's new block where {@code there} stands: still cut if {@code there} is. */
    public static BlockState keep(BlockState there, BlockState state) {
        return AcaciaTrunkBlock.isCut(there) && state.hasProperty(AcaciaTrunkBlock.CUT) ? state.setValue(AcaciaTrunkBlock.CUT, true) : state;
    }

    // ---------------------------------------------------------------- the rings of a block

    /** A tree of the book the wood belongs to: its foot, its trunk's middle line, ring count, heartwood and standing trunk. */
    record Owner(BlockPos foot, double[][] axis, int count, double heart, LongOpenHashSet trunk) {
    }

    /** A shape's standing trunk (a fallen tree's stump only) and the rings it holds, worked out once a shape. */
    record Shape(double[][] axis, int count, LongOpenHashSet trunk) {
    }

    private static final Map<TreePlacer.Placed, Shape> SHAPES = java.util.Collections.synchronizedMap(new java.util.WeakHashMap<>());

    /** The new acacia of the tree book whose standing trunk holds {@code pos}, or null. */
    static @Nullable Owner owner(ServerLevel level, BlockPos pos) {
        for (Forest.Tree t : Forest.get(level).near(pos, 16)) {
            TreeKind k = TreePlacer.kind(t.kind);
            if (k == null || !k.isAcaciaV2() || t.placedAge < TreeLife.YOUNG) {
                continue;
            }
            TreePlacer.Placed p = t.placedShape();
            if (p == null) {
                continue;
            }
            Shape s = SHAPES.computeIfAbsent(p, q -> shape(q, AcaciaPlacer.umbrella(k), AcaciaPlacer.form(k, t.seed), AcaciaPlacer.pageSeed(t.seed)));
            if (s.trunk.contains(BlockPos.asLong(pos.getX() - t.foot.getX(), pos.getY() - t.foot.getY(), pos.getZ() - t.foot.getZ()))) {
                return new Owner(t.foot, s.axis, s.count, TrunkRings.heartShare(AcaciaPlacer.umbrella(k), t.placedAge), s.trunk);
            }
        }
        return null;
    }

    /** A shape's standing trunk blocks (foot relative) and its ring count (the preview's: its widest reach from the middle). */
    public static Shape shape(TreePlacer.Placed p, boolean umbrella, char form, int page) {
        double[][] axis = axis(umbrella, form, page);
        LongOpenHashSet trunk = new LongOpenHashSet();
        double maxR = 0;
        for (int i = 0; i < p.size(); i++) {
            if (!(p.states()[i].getBlock() instanceof AcaciaTrunkBlock) || p.lying() != null && p.lying().slice()[i] != TreePlacer.FIXED) {
                continue;
            }
            trunk.add(BlockPos.asLong(p.xs()[i], p.ys()[i], p.zs()[i]));
            maxR = Math.max(maxR, axisDist(axis, p.xs()[i] + 0.5, p.ys()[i] + 0.5, p.zs()[i] + 0.5) + 0.7);
        }
        return new Shape(axis, TrunkRings.ringCount(maxR), trunk);
    }

    /** A standing new acacia's trunk middle line, as the preview draws it: the skeleton's curve in 89 points (+0.5: a block's middle). */
    public static double[][] axis(boolean umbrella, char form, int page) {
        AcaciaSkeleton sk = AcaciaSkeleton.of(umbrella, form, page);
        double[][] pts = new double[89][];
        for (int i = 0; i <= 88; i++) {
            double[] pt = JsMath.bez3(sk.tP0, sk.tP1, sk.tP2, sk.tP3, i / 88.0);
            pts[i] = new double[] { pt[0] + 0.5, pt[1] + 0.5, pt[2] + 0.5 };
        }
        return pts;
    }

    /** Where the middle line passes at height {@code y} and its way there: {@code {point, way}} (the preview's {@code axisAt}). */
    static double[][] axisAt(double[][] pts, double y) {
        int i = 0;
        while (i < pts.length - 2 && pts[i + 1][1] < y) {
            i++;
        }
        double[] a = pts[i], b = pts[i + 1];
        double dy = b[1] - a[1];
        double t = Math.max(0, Math.min(1, (y - a[1]) / (dy == 0 ? 1 : dy)));
        double[] p = { a[0] + (b[0] - a[0]) * t, a[1] + (b[1] - a[1]) * t, a[2] + (b[2] - a[2]) * t };
        return new double[][] { p, TrunkRings.unit(new double[] { b[0] - a[0], b[1] - a[1], b[2] - a[2] }) };
    }

    /** How far a point is from the middle line, square to it. */
    static double axisDist(double[][] pts, double x, double y, double z) {
        double[][] at = axisAt(pts, y);
        double[] w = { x - at[0][0], y - at[0][1], z - at[0][2] };
        double along = TrunkRings.dot(w, at[1]);
        return Math.sqrt(Math.max(0, TrunkRings.dot(w, w) - along * along));
    }

    /**
     * The rings of a standing trunk block {@code x, y, z} from its tree's foot: the middle line at its mid height, block
     * relative, and the slice given.
     */
    public static AcaciaTrunkBlockEntity.Rings rings(double[][] axis, int count, double heart, int x, int y, int z, long[] slice) {
        double[][] at = axisAt(axis, y + 0.5);
        return new AcaciaTrunkBlockEntity.Rings((float) (at[0][0] - x), (float) (at[0][1] - y), (float) (at[0][2] - z),
                (float) at[1][0], (float) at[1][1], (float) at[1][2], count, (float) heart, slice[0], slice[1], slice[2], slice[3]);
    }

    /**
     * The rings of the trunk block at {@code at}, cut as the wood at {@code removed} (a block {@code block}) went: a
     * standing trunk's of the tree book, else lying wood's ({@link #lying}), else a standing trunk's of its slice's middle.
     */
    static AcaciaTrunkBlockEntity.Rings rings(ServerLevel level, BlockPos at, BlockPos removed, @Nullable AcaciaTrunkBlockEntity removedBe,
            Block block, AcaciaBlocks.Kind kind, @Nullable Owner owner) {
        if (owner == null && block == kind.deadTrunk().get()) {
            AcaciaTrunkBlockEntity.Rings lying = lying(level, at, removed, removedBe, block, kind);
            if (lying != null) {
                return lying;
            }
        }
        long[] slice = slice(level, at, removed, removedBe, kind, owner);
        if (owner != null) {
            return rings(owner.axis, owner.count, owner.heart, at.getX() - owner.foot.getX(), at.getY() - owner.foot.getY(),
                    at.getZ() - owner.foot.getZ(), slice);
        }
        // Not in the book: the slice's middle, straight up; a grown tree's heart (an ancient one's by its bark).
        AcaciaTrunkBlockEntity.Rings probe = new AcaciaTrunkBlockEntity.Rings(0, 0, 0, 0, 1, 0, 0, 0, slice[0], slice[1], slice[2], slice[3]);
        double sx = 0, sz = 0;
        int n = 0;
        int h = AcaciaTrunkBlockEntity.Rings.HALF;
        for (int dz = -h; dz < h; dz++) {
            for (int dx = -h; dx < h; dx++) {
                if (probe.in(dx, dz)) {
                    sx += dx + 0.5;
                    sz += dz + 0.5;
                    n++;
                }
            }
        }
        double cx = n > 0 ? sx / n : 0.5, cz = n > 0 ? sz / n : 0.5, maxR = 0;
        for (int dz = -h; dz < h; dz++) {
            for (int dx = -h; dx < h; dx++) {
                if (probe.in(dx, dz)) {
                    maxR = Math.max(maxR, Math.hypot(dx + 0.5 - cx, dz + 0.5 - cz) + 0.7);
                }
            }
        }
        BlockState s = level.getBlockState(at);
        double age = s.hasProperty(AcaciaTrunkBlock.BARK) && s.getValue(AcaciaTrunkBlock.BARK) == AcaciaTrunkBlock.Bark.ANCIENT ? 1.2 : 1.0;
        return new AcaciaTrunkBlockEntity.Rings((float) cx, 0.5f, (float) cz, 0, 1, 0, TrunkRings.ringCount(maxR),
                (float) TrunkRings.heartShare(kind.umbrella(), age), slice[0], slice[1], slice[2], slice[3]);
    }

    /** How far round a cut block the wood joined to it is searched for its piece's line (blocks, and at most how many). */
    private static final int REACH = 12, MOST = 600;

    /**
     * The rings of dead wood at {@code at} if it lies (step 3): the line of its piece as the nearest cut block of it along
     * the wood remembers it (a fallen tree's broken ends have theirs from the start), else the main way of the wood
     * joined to it ({@link LyingWood#line}); null if it stands. The box: the wood joined to it, the block just gone and
     * what the cut blocks of its piece remember.
     */
    static @Nullable AcaciaTrunkBlockEntity.Rings lying(ServerLevel level, BlockPos at, BlockPos removed, @Nullable AcaciaTrunkBlockEntity removedBe,
            Block block, AcaciaBlocks.Kind kind) {
        LongOpenHashSet wood = new LongOpenHashSet();
        java.util.List<BlockPos> cut = new java.util.ArrayList<>();
        java.util.List<AcaciaTrunkBlockEntity.Rings> cutRings = new java.util.ArrayList<>();
        if (removedBe != null && removedBe.rings() != null && removedBe.rings().lying()) {
            cut.add(removed);
            cutRings.add(removedBe.rings());
        }
        java.util.ArrayDeque<BlockPos> queue = new java.util.ArrayDeque<>();
        wood.add(at.asLong());
        queue.add(at);
        while (!queue.isEmpty() && wood.size() < MOST) {
            BlockPos c = queue.poll();
            if (!c.equals(removed) && level.getBlockEntity(c) instanceof AcaciaTrunkBlockEntity be && be.rings() != null && be.rings().lying()) {
                cut.add(c);
                cutRings.add(be.rings());
            }
            for (Direction d : Direction.values()) {
                BlockPos o = c.relative(d);
                if (Math.abs(o.getX() - at.getX()) > REACH || Math.abs(o.getY() - at.getY()) > REACH || Math.abs(o.getZ() - at.getZ()) > REACH
                        || wood.contains(o.asLong())) {
                    continue;
                }
                if (o.equals(removed) || level.isLoaded(o) && level.getBlockState(o).getBlock() == block) {
                    wood.add(o.asLong());
                    queue.add(o);
                }
            }
        }
        double x = at.getX() + 0.5, y = at.getY() + 0.5, z = at.getZ() + 0.5;
        LyingWood.Line line = null;
        double best = Double.MAX_VALUE;
        for (int i = 0; i < cut.size(); i++) {
            LyingWood.Line l = LyingWood.Line.of(cutRings.get(i), cut.get(i).getX(), cut.get(i).getY(), cut.get(i).getZ());
            double r = l.reach(x, y, z);
            if (r <= l.rad() + 1.0 && r / l.rad() < best) {
                best = r / l.rad();
                line = l;
            }
        }
        if (line == null) {
            java.util.List<double[]> mids = new java.util.ArrayList<>();
            for (long k : wood) {
                mids.add(new double[] { BlockPos.getX(k) + 0.5, BlockPos.getY(k) + 0.5, BlockPos.getZ(k) + 0.5 });
            }
            line = LyingWood.line(mids, TrunkRings.heartShare(kind.umbrella(), 1.0));
            if (line == null) {
                return null;
            }
        }
        line = settled(line, wood, at);
        LongOpenHashSet in = new LongOpenHashSet(wood);
        int b = AcaciaTrunkBlockEntity.Rings.BOX;
        for (int i = 0; i < cut.size(); i++) {
            BlockPos c = cut.get(i);
            AcaciaTrunkBlockEntity.Rings r = cutRings.get(i);
            if (!line.same(LyingWood.Line.of(r, c.getX(), c.getY(), c.getZ()))) {
                continue;
            }
            for (int dy = -b; dy < b; dy++) {
                for (int dz = -b; dz < b; dz++) {
                    for (int dx = -b; dx < b; dx++) {
                        if (r.in(dx, dy, dz)) {
                            in.add(BlockPos.asLong(c.getX() + dx, c.getY() + dy, c.getZ() + dz));
                        }
                    }
                }
            }
        }
        return line.rings(at.getX(), at.getY(), at.getZ(), LyingWood.box(in, at.getX(), at.getY(), at.getZ()));
    }

    /**
     * A lying line moved up or down by whole blocks onto the wood at {@code at}: a fallen log lies in slices a block long,
     * each settled onto the ground under it, so a line remembered in one slice may be a block off in the next. The column of
     * wood nearest the line there decides: its middle, against the line's height (the same slice: no move).
     */
    private static LyingWood.Line settled(LyingWood.Line l, LongOpenHashSet wood, BlockPos at) {
        double t = l.along(at.getX() + 0.5, at.getY() + 0.5, at.getZ() + 0.5);
        double tx = l.ax() + l.ux() * t, ty = l.ay() + l.uy() * t, tz = l.az() + l.uz() * t, near = Double.MAX_VALUE;
        int cx = 0, cz = 0;
        for (long k : wood) {
            double d = Math.hypot(BlockPos.getX(k) + 0.5 - tx, BlockPos.getZ(k) + 0.5 - tz);
            if (d < near) {
                near = d;
                cx = BlockPos.getX(k);
                cz = BlockPos.getZ(k);
            }
        }
        if (near > 1.5) {
            return l;
        }
        int lo = Integer.MAX_VALUE, hi = Integer.MIN_VALUE;
        for (long k : wood) {
            if (BlockPos.getX(k) == cx && BlockPos.getZ(k) == cz) {
                lo = Math.min(lo, BlockPos.getY(k));
                hi = Math.max(hi, BlockPos.getY(k));
            }
        }
        double shift = Math.round((lo + hi + 1) / 2.0 - ty);
        return shift == 0 ? l : new LyingWood.Line(l.ax(), l.ay() + shift, l.az(), l.ux(), l.uy(), l.uz(), l.a0(), l.a1(), l.rad(), l.count(), l.heart());
    }

    /**
     * The trunk's slice at {@code at}'s height as it grew, round {@code at}: the trunk blocks of its kind joined to it
     * side by side (within its tree's trunk, if the book knows it), the block just gone if level with it, and every block
     * the cut blocks met on the way remember (so a later chop never changes the rings, and a mound's dent stays out).
     */
    static long[] slice(ServerLevel level, BlockPos at, BlockPos removed, @Nullable AcaciaTrunkBlockEntity removedBe, AcaciaBlocks.Kind kind,
            @Nullable Owner owner) {
        int h = AcaciaTrunkBlockEntity.Rings.HALF;
        LongOpenHashSet remembered = new LongOpenHashSet();
        if (removed.getY() == at.getY()) {
            remembered.add(BlockPos.asLong(removed.getX(), at.getY(), removed.getZ()));
            remember(remembered, removed, removedBe);
        }
        LongOpenHashSet in = new LongOpenHashSet();
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (int pass = 0; pass < 4; pass++) {
            int before = remembered.size();
            in.clear();
            java.util.ArrayDeque<long[]> queue = new java.util.ArrayDeque<>();
            queue.add(new long[] { 0, 0 });
            in.add(at.asLong());
            while (!queue.isEmpty()) {
                long[] c = queue.poll();
                p.set(at.getX() + c[0], at.getY(), at.getZ() + c[1]);
                if (level.getBlockState(p).getBlock() instanceof AcaciaTrunkBlock && level.getBlockEntity(p) instanceof AcaciaTrunkBlockEntity be) {
                    remember(remembered, p, be);
                }
                for (Direction d : Direction.Plane.HORIZONTAL) {
                    long nx = c[0] + d.getStepX(), nz = c[1] + d.getStepZ();
                    if (nx < -h || nx >= h || nz < -h || nz >= h) {
                        continue;
                    }
                    long k = BlockPos.asLong(at.getX() + (int) nx, at.getY(), at.getZ() + (int) nz);
                    if (in.contains(k)) {
                        continue;
                    }
                    p.set(at.getX() + nx, at.getY(), at.getZ() + nz);
                    boolean wood = remembered.contains(k) || level.isLoaded(p) && kindOf(level.getBlockState(p).getBlock()) == kind
                            && (owner == null || owner.trunk.contains(BlockPos.asLong(p.getX() - owner.foot.getX(), p.getY() - owner.foot.getY(),
                                    p.getZ() - owner.foot.getZ())));
                    if (wood) {
                        in.add(k);
                        queue.add(new long[] { nx, nz });
                    }
                }
            }
            if (remembered.size() == before) {
                break;
            }
        }
        return AcaciaTrunkBlockEntity.Rings.mask((dx, dz) -> in.contains(BlockPos.asLong(at.getX() + dx, at.getY(), at.getZ() + dz)));
    }

    /** The slice a cut block remembers, put into {@code into} (world places). */
    private static void remember(LongOpenHashSet into, BlockPos pos, @Nullable AcaciaTrunkBlockEntity be) {
        AcaciaTrunkBlockEntity.Rings r = be == null ? null : be.rings();
        if (r == null) {
            return;
        }
        int h = AcaciaTrunkBlockEntity.Rings.HALF;
        for (int dz = -h; dz < h; dz++) {
            for (int dx = -h; dx < h; dx++) {
                if (r.in(dx, dz)) {
                    into.add(BlockPos.asLong(pos.getX() + dx, pos.getY(), pos.getZ() + dz));
                }
            }
        }
    }
}
