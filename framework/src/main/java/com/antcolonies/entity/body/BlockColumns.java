package com.antcolonies.entity.body;

import java.util.List;

import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * The body only: Minecraft's blocks as {@link SnakeRail} asks about them (2026-12-02, {@code docs/plans/python-rail.md}):
 * each column's solid spans from the blocks' own collision shapes (slabs, stairs, snow and paths at their real heights;
 * grass and flowers are not there), and its water's surface. Read once a column and kept until {@link #around} is called
 * again (once a tick): the rail asks about the same few columns thousands of times a tick. Species-neutral.
 */
public final class BlockColumns implements SnakeRail.World {
    private static final double EPS = 1.0E-6;
    /** How far under and over the height named in {@link #around} the columns are read (blocks). */
    private static final int DOWN = 14, UP = 6;

    private static final class Column {
        /** Whole blocks only: its solid spans, bottom and top each, lowest first. */
        double[] spans;
        /** Else every box of its blocks' shapes: min x y z, max x y z (x and z inside the block, y in the world). */
        double[] boxes;
        /** Its waters' surfaces, highest first. */
        double[] waters;
    }

    private BlockGetter level;
    private final Long2ObjectOpenHashMap<Column> columns = new Long2ObjectOpenHashMap<>();
    private int low, high;
    private double near;
    private final BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
    private double[] scratch = new double[64];

    public BlockColumns(BlockGetter level) {
        this.level = level;
    }

    /** Forgets what was read; the columns are read anew round this height (the head's). */
    public void around(BlockGetter level, double y) {
        this.level = level;
        columns.clear();
        low = (int) Math.floor(y) - DOWN;
        high = (int) Math.floor(y) + UP;
        near = y;
    }

    private Column column(int ix, int iz) {
        long key = BlockPos.asLong(ix, 0, iz);
        Column c = columns.get(key);
        if (c != null) {
            return c;
        }
        c = new Column();
        double[] s = new double[2 * (high - low + 1)], b = null, w = null;
        int sn = 0, bn = 0, wn = 0;
        boolean whole = true;
        for (int y = low; y <= high; y++) {
            at.set(ix, y, iz);
            BlockState state = level.getBlockState(at);
            FluidState fluid = state.getFluidState();
            if (fluid.is(FluidTags.WATER)) {
                at.set(ix, y + 1, iz);
                if (!level.getFluidState(at).is(FluidTags.WATER)) {
                    at.set(ix, y, iz);
                    if (w == null) {
                        w = new double[4];
                    } else if (wn >= w.length) {
                        w = java.util.Arrays.copyOf(w, wn * 2);
                    }
                    w[wn++] = y + fluid.getHeight(level, at);
                }
                at.set(ix, y, iz);
            }
            if (state.isAir()) {
                continue;
            }
            VoxelShape shape = state.getCollisionShape(level, at);
            if (shape.isEmpty()) {
                continue;
            }
            List<AABB> boxes = shape.toAabbs();
            boolean full = boxes.size() == 1 && boxes.get(0).minX <= EPS && boxes.get(0).minZ <= EPS && boxes.get(0).maxX >= 1 - EPS
                    && boxes.get(0).maxZ >= 1 - EPS;
            if (full && whole) {
                double y0 = y + boxes.get(0).minY, y1 = y + boxes.get(0).maxY;
                if (sn > 0 && y0 <= s[sn - 1] + EPS) {
                    s[sn - 1] = Math.max(s[sn - 1], y1);
                } else {
                    s[sn++] = y0;
                    s[sn++] = y1;
                }
                continue;
            }
            if (whole) {
                // the first block that is not whole: the spans so far become boxes too
                whole = false;
                b = new double[6 * (sn / 2 + boxes.size() + 4)];
                for (int i = 0; i < sn; i += 2) {
                    b[bn++] = 0;
                    b[bn++] = s[i];
                    b[bn++] = 0;
                    b[bn++] = 1;
                    b[bn++] = s[i + 1];
                    b[bn++] = 1;
                }
            }
            for (AABB box : boxes) {
                if (bn + 6 > b.length) {
                    b = java.util.Arrays.copyOf(b, b.length * 2);
                }
                b[bn++] = box.minX;
                b[bn++] = y + box.minY;
                b[bn++] = box.minZ;
                b[bn++] = box.maxX;
                b[bn++] = y + box.maxY;
                b[bn++] = box.maxZ;
            }
        }
        if (whole) {
            c.spans = java.util.Arrays.copyOf(s, sn);
        } else {
            c.boxes = java.util.Arrays.copyOf(b, bn);
        }
        if (wn > 0) {
            c.waters = java.util.Arrays.copyOf(w, wn);
        }
        columns.put(key, c);
        return c;
    }

    /** The column's solid spans at this place in it (lowest first; {@code count[0]} numbers of the array returned). */
    private double[] spans(double x, double z, int[] count) {
        int ix = (int) Math.floor(x), iz = (int) Math.floor(z);
        Column c = column(ix, iz);
        if (c.spans != null) {
            count[0] = c.spans.length;
            return c.spans;
        }
        double fx = x - ix, fz = z - iz;
        double[] b = c.boxes, s = scratch;
        int n = 0;
        for (int i = 0; i < b.length; i += 6) {
            if (fx < b[i] - EPS || fx > b[i + 3] + EPS || fz < b[i + 2] - EPS || fz > b[i + 5] + EPS) {
                continue;
            }
            if (n + 2 > s.length) {
                s = scratch = java.util.Arrays.copyOf(s, s.length * 2);
            }
            // kept in order of their bottoms (a shape's boxes come in no order)
            int k = n;
            while (k > 0 && s[k - 2] > b[i + 1]) {
                s[k] = s[k - 2];
                s[k + 1] = s[k - 1];
                k -= 2;
            }
            s[k] = b[i + 1];
            s[k + 1] = b[i + 4];
            n += 2;
        }
        int m = 0;
        for (int i = 0; i < n; i += 2) {
            if (m > 0 && s[i] <= s[m - 1] + EPS) {
                s[m - 1] = Math.max(s[m - 1], s[i + 1]);
            } else {
                s[m++] = s[i];
                s[m++] = s[i + 1];
            }
        }
        count[0] = m;
        return s;
    }

    private final int[] count = new int[1];

    @Override
    public double ground(double x, double z, double yRef) {
        double[] s = spans(x, z, count);
        double best = Double.NEGATIVE_INFINITY;
        for (int i = 0; i < count[0]; i += 2) {
            double top = s[i + 1];
            if (top <= yRef + 1.0 + EPS) {
                best = top;
            } else {
                if (s[i] < yRef + 0.4) {
                    return Double.POSITIVE_INFINITY;
                }
                break;
            }
        }
        return best;
    }

    @Override
    public double ceiling(double x, double z, double y) {
        double[] s = spans(x, z, count);
        for (int i = 0; i < count[0]; i += 2) {
            if (s[i] >= y + 0.01) {
                return s[i];
            }
        }
        return Double.POSITIVE_INFINITY;
    }

    /** The water's surface in this column nearest the height named in {@link #around}; NaN where there is none. */
    @Override
    public double waterTop(double x, double z) {
        double[] w = column((int) Math.floor(x), (int) Math.floor(z)).waters;
        if (w == null) {
            return Double.NaN;
        }
        double best = w[0];
        for (int i = 1; i < w.length; i++) {
            if (Math.abs(w[i] - near) < Math.abs(best - near)) {
                best = w[i];
            }
        }
        return best;
    }
}
