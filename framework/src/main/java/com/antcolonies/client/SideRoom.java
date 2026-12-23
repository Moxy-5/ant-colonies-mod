package com.antcolonies.client;

import org.joml.Matrix4f;
import org.joml.Vector3f;

import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Client: how much room there is to the left and the right of an insect at a place along its body: the solid boxes near
 * it ({@link #gather}, once a tick), and a line cast to each side of the body, wherever its feet are (a floor, a
 * wall, a ceiling). (Nothing in it is the client's alone, so a game test can ask it about real blocks.)
 */
public final class SideRoom {
    /** Foot room kept from an edge or a corner (blocks: half a pixel): a foot is never set down right beside one. */
    private static final double SKIN = 0.5 / 16.0;

    private double[] boxes = new double[36];
    private int count;
    /** The room found to the left and to the right by {@link #look} (blocks from the middle line, at most what was asked). */
    public double left;
    public double right;
    private final Vector3f from = new Vector3f();
    private final Vector3f toRight = new Vector3f();
    private final BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();

    void clear() {
        count = 0;
    }

    boolean isEmpty() {
        return count == 0;
    }

    public void add(double x0, double y0, double z0, double x1, double y1, double z1) {
        if (count + 6 > boxes.length) {
            boxes = java.util.Arrays.copyOf(boxes, boxes.length * 2);
        }
        boxes[count++] = x0;
        boxes[count++] = y0;
        boxes[count++] = z0;
        boxes[count++] = x1;
        boxes[count++] = y1;
        boxes[count++] = z1;
    }

    void add(VoxelShape shape, int x, int y, int z) {
        shape.forAllBoxes((x0, y0, z0, x1, y1, z1) -> add(x + x0, y + y0, z + z0, x + x1, y + y1, z + z1));
    }

    /**
     * Gathers the solid boxes that lines to the sides can meet: those of the blocks the body's own level piece of space
     * touches, {@code ahead} before its middle and behind it, {@code aside} to each side, {@code up} above its feet (model
     * blocks). A body on a floor touches 4 to 9 blocks. All places are counted from the block {@code from}.
     */
    public void gather(BlockGetter level, Entity insect, BlockPos from, Matrix4f body, double up, double ahead, double aside) {
        clear();
        float x0 = Float.MAX_VALUE;
        float y0 = Float.MAX_VALUE;
        float z0 = Float.MAX_VALUE;
        float x1 = -Float.MAX_VALUE;
        float y1 = -Float.MAX_VALUE;
        float z1 = -Float.MAX_VALUE;
        for (int corner = 0; corner < 4; corner++) {
            body.transformPosition(this.from.set((float) ((corner & 1) == 0 ? -aside : aside), (float) up, (float) ((corner & 2) == 0 ? -ahead : ahead)));
            x0 = Math.min(x0, this.from.x);
            y0 = Math.min(y0, this.from.y);
            z0 = Math.min(z0, this.from.z);
            x1 = Math.max(x1, this.from.x);
            y1 = Math.max(y1, this.from.y);
            z1 = Math.max(z1, this.from.z);
        }
        CollisionContext context = null;
        for (int x = Mth.floor(x0); x <= Mth.floor(x1); x++) {
            for (int z = Mth.floor(z0); z <= Mth.floor(z1); z++) {
                for (int y = Mth.floor(y0); y <= Mth.floor(y1); y++) {
                    BlockState state = level.getBlockState(at.set(from.getX() + x, from.getY() + y, from.getZ() + z));
                    if (state.isAir()) {
                        continue;
                    }
                    if (context == null) {
                        context = CollisionContext.of(insect);
                    }
                    add(state.getCollisionShape(level, at, context), x, y, z);
                }
            }
        }
    }

    /**
     * Looks to both sides from the body's middle line, {@code up} above its feet and {@code back} behind its middle (model
     * blocks), as far as {@code reach} (blocks): {@link #left} and {@link #right}. False if that place is inside a block
     * or right up against one ahead (round a bend the body's line runs into the wall), so nothing can be said.
     */
    public boolean look(Matrix4f body, double up, double back, double reach) {
        left = reach;
        right = reach;
        body.transformPosition(from.set(0.0F, (float) up, (float) back));
        body.transformDirection(toRight.set(1.0F, 0.0F, 0.0F)).normalize();
        for (int i = 0; i < count; i += 6) {
            double in = Double.NEGATIVE_INFINITY;
            double out = Double.POSITIVE_INFINITY;
            boolean inside = true;
            for (int axis = 0; axis < 3; axis++) {
                double p = from.get(axis);
                double v = toRight.get(axis);
                double lo = boxes[i + axis];
                double hi = boxes[i + 3 + axis];
                lo -= SKIN;
                hi += SKIN;
                inside &= p > lo && p < hi;
                if (Math.abs(v) < 1.0E-6) {
                    if (p <= lo || p >= hi) {
                        out = Double.NEGATIVE_INFINITY; // beside it all the way: never met
                    }
                    continue;
                }
                double a = (lo - p) / v;
                double b = (hi - p) / v;
                in = Math.max(in, Math.min(a, b));
                out = Math.min(out, Math.max(a, b));
            }
            if (inside) {
                return false;
            }
            if (in >= out) {
                continue;
            }
            if (in >= 0.0) {
                right = Math.min(right, in + SKIN);
            } else {
                left = Math.min(left, SKIN - out);
            }
        }
        return true;
    }
}
