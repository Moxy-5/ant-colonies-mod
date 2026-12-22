package com.antcolonies.savanna.client.driver;

import org.joml.Vector3f;

import com.mojang.blaze3d.vertex.VertexConsumer;

import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * One drawn-only swarm of driver ants (step 1 of {@code docs/plans/driver-ants.md}, a throwaway test): a front 12 blocks
 * wide, columns behind it, one trail home. No ant thinks or is kept from frame to frame: its place is worked out from the
 * clock, as a distance behind the front on one of {@link #LANES} lanes. A lane is a line laid over the ground, up and
 * down the faces of the blocks it meets, laid again a few times a second as the front moves on.
 *
 * <p>An ant is left out when it is off the screen, or when its patch of the swarm (4 lanes wide, 2 blocks long) was
 * behind solid blocks at the last few looks.
 */
final class DriverCarpet {
    private static final int LANES = 40, LAID_A_FRAME = 4, PATCH_LANES = 4;
    private static final int PATCHES = LANES / PATCH_LANES * 20, LOOKS_A_FRAME = 12;
    /** How far the swarm can go from its home, and the step a lane is laid in (blocks). */
    static final float FAR = 62.0F;
    private static final float STEP = 0.125F;
    private static final int GRID = (int) (FAR / STEP) + 16;
    /** Claude's picks: the front's advance, about a real raid's 20 m an hour, and an ant's run (blocks a second). */
    private static final float ADVANCE = 0.2F, RUN = 1.2F;

    final int count;
    private final Vec3 home;
    private final float fx, fz;
    private final Lane[] lanes = new Lane[LANES];
    private final boolean[] hidden = new boolean[PATCHES];
    private final byte[] missed = new byte[PATCHES];
    private int nextLane, nextPatch;
    private float front;
    // an ant's own numbers, fixed for good
    private final short[] lane;
    private final float[] side, nearest, range, run, offset, length;

    /** What the last frame did, for the meter. */
    int drawn, offScreen, behindGround, faces;
    /** Its own clock, in ticks since it set out: the game's is set back by the server when that runs behind. */
    long ticks;

    DriverCarpet(int count, Vec3 home, float yaw) {
        this.count = count;
        this.home = home;
        fx = -Mth.sin(yaw * Mth.DEG_TO_RAD);
        fz = Mth.cos(yaw * Mth.DEG_TO_RAD);
        lane = new short[count];
        side = new float[count];
        nearest = new float[count];
        range = new float[count];
        run = new float[count];
        offset = new float[count];
        length = new float[count];
        java.util.Random dice = new java.util.Random(7);
        for (int i = 0; i < count; i++) {
            lane[i] = (short) dice.nextInt(LANES);
            side[i] = (dice.nextFloat() - 0.5F) * 0.3F;
            float kind = dice.nextFloat(), a = dice.nextFloat(), b = dice.nextFloat();
            nearest[i] = kind < 0.6F ? 1.2F * a : kind < 0.8F ? 1 + 4 * a : 4 + 10 * a;             // front, columns, trail
            range[i] = (kind < 0.6F ? 2 + 5 * b : kind < 0.8F ? 10 + 8 * b : 22 + 14 * b) - nearest[i];
            run[i] = RUN * (0.85F + 0.3F * dice.nextFloat());
            offset[i] = dice.nextFloat();
            float size = dice.nextFloat();
            length[i] = size < 0.06F ? 0.4F : 0.12F + 0.18F * size * size;
        }
    }

    // ---------------------------------------------------------------- the lanes over the ground

    /** A line over the ground: its points (from the swarm's home), each with the way out of the ground after it. */
    private static final class Lane {
        float[] x = new float[GRID * 2], y = new float[GRID * 2], z = new float[GRID * 2], arc = new float[GRID * 2];
        float[] nx = new float[GRID * 2], ny = new float[GRID * 2], nz = new float[GRID * 2];
        int[] light = new int[GRID * 2];
        int points;
        /** By how far from home (level, in steps): the length walked there, climbs shared out over the steps beside them. */
        final float[] walked = new float[GRID];
        private final float[] raw = new float[GRID];
        int steps;

        void add(float px, float py, float pz, int packed) {
            if (points == x.length) {
                int more = points * 2;
                x = java.util.Arrays.copyOf(x, more);
                y = java.util.Arrays.copyOf(y, more);
                z = java.util.Arrays.copyOf(z, more);
                arc = java.util.Arrays.copyOf(arc, more);
                nx = java.util.Arrays.copyOf(nx, more);
                ny = java.util.Arrays.copyOf(ny, more);
                nz = java.util.Arrays.copyOf(nz, more);
                light = java.util.Arrays.copyOf(light, more);
            }
            int p = points++;
            x[p] = px;
            y[p] = py;
            z[p] = pz;
            light[p] = packed;
            nx[p] = 0;
            ny[p] = 1;
            nz[p] = 0;
            if (p == 0) {
                arc[0] = 0;
                return;
            }
            float dx = px - x[p - 1], dy = py - y[p - 1], dz = pz - z[p - 1];
            float d = Mth.sqrt(dx * dx + dy * dy + dz * dz);
            arc[p] = arc[p - 1] + d;
            if (d > 1.0E-5F && dy != 0 && dx * dx + dz * dz > 1.0E-8F) {        // a ramp: square to it
                float k = dy / (d * d), ax = -dx * k, ay = 1 - dy * k, az = -dz * k, n = Mth.sqrt(ax * ax + ay * ay + az * az);
                nx[p - 1] = ax / n;
                ny[p - 1] = ay / n;
                nz[p - 1] = az / n;
            }
        }

        /** The length walked at each step, smoothed, so a climb is spread over the ground beside it. */
        void smooth() {
            final int half = 5;
            for (int i = 0; i < steps; i++) {
                float sum = 0;
                for (int k = -half; k <= half; k++) {
                    sum += raw[Mth.clamp(i + k, 0, steps - 1)];
                }
                walked[i] = sum / (2 * half + 1);
            }
        }

        float walkedAt(float level) {
            float g = Mth.clamp(level / STEP, 0, steps - 1.001F);
            int i = (int) g;
            return walked[i] + (walked[i + 1] - walked[i]) * (g - i);
        }

        int find(float along) {
            int lo = 0, hi = points - 2;
            while (lo < hi) {
                int mid = (lo + hi + 1) >>> 1;
                if (arc[mid] <= along) {
                    lo = mid;
                } else {
                    hi = mid - 1;
                }
            }
            return lo;
        }
    }

    /** How far to the side lane {@code l} (-1 to 1) runs, {@code behind} the front and {@code level} blocks from home. */
    private static float aside(float l, float behind, float level) {
        float wide = 6.0F * l + 0.3F * Mth.sin(level * 0.9F + l * 13);
        float middle = Math.round(l * 2) * 2.0F;
        float column = middle + (l * 2 - Math.round(l * 2)) * 0.7F + 0.35F * Mth.sin(level * 0.45F + middle);
        float trail = 0.3F * l + 0.5F * Mth.sin(level * 0.3F);
        float a = smooth((behind - 3) / 6), b = smooth((behind - 9) / 9);
        return Mth.lerp(b, Mth.lerp(a, wide, column), trail) * smooth(level / 5);
    }

    private static float smooth(float t) {
        t = Mth.clamp(t, 0, 1);
        return t * t * (3 - 2 * t);
    }

    private final BlockPos.MutableBlockPos cell = new BlockPos.MutableBlockPos();
    private int cellX, cellZ;
    private float cellTop;
    private int cellBase;
    private VoxelShape cellShape;
    private int cellLight;

    /** The ground's height (world) under a place, looked for from {@code from} (its last height). */
    private float ground(ClientLevel level, double wx, double wz, float from) {
        int bx = Mth.floor(wx), bz = Mth.floor(wz);
        if (bx != cellX || bz != cellZ || cellTop == Float.MIN_VALUE) {
            cellX = bx;
            cellZ = bz;
            int by = Mth.floor(from + 0.01F);
            cellShape = null;
            cellTop = from;
            for (int up = 0; up < 64 && !shape(level, bx, by, bz).isEmpty(); up++) {
                by++;
            }
            for (int down = 0; down < 64; down++) {
                VoxelShape s = shape(level, bx, by - 1, bz);
                if (!s.isEmpty()) {
                    cellTop = by - 1 + (float) s.max(Direction.Axis.Y);
                    cellBase = by - 1;
                    cellShape = s.toAabbs().size() > 1 ? s : null;
                    break;
                }
                by--;
            }
            cellLight = LevelRenderer.getLightColor(level, cell.set(bx, Mth.floor(cellTop + 0.05F), bz));
        }
        if (cellShape != null) {
            double top = cellShape.max(Direction.Axis.Y, wz - bz, wx - bx);
            return cellBase + (float) Math.max(0, top);
        }
        return cellTop;
    }

    private VoxelShape shape(ClientLevel level, int x, int y, int z) {
        cell.set(x, y, z);
        return level.getBlockState(cell).getCollisionShape(level, cell);
    }

    private void lay(ClientLevel level, int index) {
        Lane out = lanes[index] == null ? lanes[index] = new Lane() : lanes[index];
        float l = index * 2.0F / (LANES - 1) - 1;
        out.points = 0;
        out.steps = Math.min(GRID, (int) ((front + 2) / STEP));
        cellTop = Float.MIN_VALUE;
        double lastX = 0, lastZ = 0;
        float last = (float) home.y;
        for (int i = 0; i < out.steps; i++) {
            float h = i * STEP, aside = aside(l, front - h, h);
            double wx = home.x + fx * h - fz * aside, wz = home.z + fz * h + fx * aside;
            float top = ground(level, wx, wz, last);
            int light = cellLight;
            if (i > 0 && Math.abs(top - last) > 0.3F) {
                double ax = lastX, az = lastZ, bx = wx, bz = wz;                // where between the two the step is
                for (int k = 0; k < 5; k++) {
                    double mx = (ax + bx) / 2, mz = (az + bz) / 2;
                    if (Math.abs(ground(level, mx, mz, last) - last) > 0.3F) {
                        bx = mx;
                        bz = mz;
                    } else {
                        ax = mx;
                        az = mz;
                    }
                }
                boolean sameX = Mth.floor(lastX) == Mth.floor(wx), sameZ = Mth.floor(lastZ) == Mth.floor(wz);
                boolean alongX = sameX == sameZ ? Math.abs(wx - lastX) > Math.abs(wz - lastZ) : !sameX;
                float up = top > last ? -1 : 1;
                float ex = (float) (bx - home.x), ez = (float) (bz - home.z);
                out.add(ex, last - (float) home.y, ez, light);
                out.nx[out.points - 1] = alongX ? up * (float) Math.signum(wx - lastX) : 0;
                out.ny[out.points - 1] = 0;
                out.nz[out.points - 1] = alongX ? 0 : up * (float) Math.signum(wz - lastZ);
                out.add(ex, top - (float) home.y, ez, light);
            }
            out.add((float) (wx - home.x), top - (float) home.y, (float) (wz - home.z), light);
            out.raw[i] = out.arc[out.points - 1];
            last = top;
            lastX = wx;
            lastZ = wz;
        }
        out.smooth();
    }

    // ---------------------------------------------------------------- what the ground hides

    private static int patch(int lane, float behind) {
        return lane / PATCH_LANES * 20 + Mth.clamp((int) (behind / 2), 0, 19);
    }

    /** Looks whether some patches can be seen; one is hidden after two looks in a row met solid blocks everywhere. */
    private void look(ClientLevel level, Vec3 eye) {
        for (int n = 0; n < LOOKS_A_FRAME; n++) {
            int p = nextPatch;
            nextPatch = (nextPatch + 7) % PATCHES;                              // (7 and the count share no divisor)
            int first = p / 20 * PATCH_LANES;
            float behind = p % 20 * 2;
            boolean seen = false;
            for (int k = 0; k < 6 && !seen; k++) {
                Lane l = lanes[first + (k % 2) * (PATCH_LANES - 1)];
                float at = front - behind - k / 2;
                if (at < 0) {
                    break;
                }
                int i = l.find(l.walkedAt(at));
                seen = clear(level, eye, home.x + l.x[i] + l.nx[i] * 0.2, home.y + l.y[i] + 0.2 + l.ny[i] * 0.05, home.z + l.z[i] + l.nz[i] * 0.2);
            }
            missed[p] = seen ? 0 : (byte) Math.min(2, missed[p] + 1);
            hidden[p] = missed[p] >= 2;
        }
    }

    private boolean clear(ClientLevel level, Vec3 eye, double x, double y, double z) {
        return net.minecraft.world.level.BlockGetter.traverseBlocks(eye, new Vec3(x, y, z), level, (lvl, pos) -> {
            BlockState s = lvl.getBlockState(pos);
            return s.isSolidRender(lvl, pos) ? Boolean.FALSE : null;
        }, lvl -> Boolean.TRUE);
    }

    // ---------------------------------------------------------------- the ants

    private final Vector3f ahead = new Vector3f(), up = new Vector3f(), left = new Vector3f();

    /** Writes the frame's ants. {@code time}: seconds since the swarm set out; {@code start}: its front then (blocks). */
    void draw(ClientLevel level, Camera camera, float across, float down, int height, double time, float start, VertexConsumer buffer) {
        front = (float) Math.min(FAR - 4, start + time * ADVANCE);
        boolean first = lanes[0] == null;
        for (int n = 0; n < (first ? LANES : LAID_A_FRAME); n++) {
            lay(level, nextLane);
            nextLane = (nextLane + 1) % LANES;
        }
        Vec3 eye = camera.getPosition();
        look(level, eye);
        ahead.set(camera.getLookVector());
        up.set(camera.getUpVector());
        left.set(camera.getLeftVector());
        float reach = down * height / 2;
        float ox = (float) (home.x - eye.x), oy = (float) (home.y - eye.y), oz = (float) (home.z - eye.z);
        drawn = offScreen = behindGround = faces = 0;
        for (int i = 0; i < count; i++) {
            // where on its round: out to the front and back
            float out = range[i] / (run[i] - ADVANCE), back = range[i] / (run[i] + ADVANCE), round = out + back;
            float at = (float) ((time / round + offset[i]) % 1.0) * round;
            float behind = nearest[i] + (at < out ? range[i] - at * (run[i] - ADVANCE) : (at - out) * (run[i] + ADVANCE));
            // it turns about in 0.4 seconds at either end
            float turn = at > round - 0.2F ? 1 + smooth((at - round + 0.2F) / 0.4F) : at < 0.2F ? 1 + smooth((at + 0.2F) / 0.4F)
                    : smooth((at - out + 0.2F) / 0.4F);
            int li = lane[i];
            float l = li * 2.0F / (LANES - 1) - 1;
            float far = front - behind - 1.5F * l * l - 0.4F * Mth.sin(li * 1.7F);
            if (far < 0.3F) {
                continue;                                                       // in the nest
            }
            if (hidden[patch(li, front - far)]) {
                behindGround++;
                continue;
            }
            Lane line = lanes[li];
            float size = length[i], along = line.walkedAt(far);
            int a = line.find(along - size * 0.35F), b = line.find(along + size * 0.35F);
            float ka = part(line, a, along - size * 0.35F), kb = part(line, b, along + size * 0.35F);
            float ax = Mth.lerp(ka, line.x[a], line.x[a + 1]), ay = Mth.lerp(ka, line.y[a], line.y[a + 1]), az = Mth.lerp(ka, line.z[a], line.z[a + 1]);
            float bx = Mth.lerp(kb, line.x[b], line.x[b + 1]), by = Mth.lerp(kb, line.y[b], line.y[b + 1]), bz = Mth.lerp(kb, line.z[b], line.z[b + 1]);
            float px = (ax + bx) / 2 + ox, py = (ay + by) / 2 + oy, pz = (az + bz) / 2 + oz;
            float depth = px * ahead.x + py * ahead.y + pz * ahead.z;
            float room = (depth + 0.5F) * 1.15F;
            if (depth < -0.5F || Math.abs(px * left.x + py * left.y + pz * left.z) > room / across + 0.5F
                    || Math.abs(px * up.x + py * up.y + pz * up.z) > room / down + 0.5F) {
                offScreen++;
                continue;
            }
            // its own three ways: z along the lane, y out of the ground, x across
            float zx = bx - ax, zy = by - ay, zz = bz - az, n = Mth.invSqrt(zx * zx + zy * zy + zz * zz + 1.0E-9F);
            zx *= n;
            zy *= n;
            zz *= n;
            float yx = line.nx[a] + line.nx[b], yy = line.ny[a] + line.ny[b], yz = line.nz[a] + line.nz[b];
            float dot = yx * zx + yy * zy + yz * zz;
            yx -= dot * zx;
            yy -= dot * zy;
            yz -= dot * zz;
            n = Mth.invSqrt(yx * yx + yy * yy + yz * yz + 1.0E-9F);
            yx *= n;
            yy *= n;
            yz *= n;
            float xx = yy * zz - yz * zy, xy = yz * zx - yx * zz, xz = yx * zy - yy * zx;
            px += xx * side[i];
            py += xy * side[i];
            pz += xz * side[i];
            float way = 1;
            if (turn != 0) {
                float c = Mth.cos(turn * Mth.PI), s = Mth.sin(turn * Mth.PI);
                way = turn < 0.5F || turn > 1.5F ? 1 : -1;
                float hx = zx * c + xx * s, hy = zy * c + xy * s, hz = zz * c + xz * s;
                xx = xx * c - zx * s;
                xy = xy * c - zy * s;
                xz = xz * c - zz * s;
                zx = hx;
                zy = hy;
                zz = hz;
            }
            int pose = Mth.floor((way * along / (DriverAntFaces.STRIDE * size) + offset[i] * 7) * DriverAntFaces.POSES) & DriverAntFaces.POSES - 1;
            DriverAntFaces ant = (size >= 0.4F ? DriverAntFaces.SOLDIER : DriverAntFaces.WORKER)[pose];
            write(ant.mesh, ant.shown(Math.max(depth, 0) / (reach * size)), size, xx, xy, xz, yx, yy, yz, zx, zy, zz, px, py, pz, line.light[a], buffer);
            drawn++;
        }
    }

    private static float part(Lane line, int i, float along) {
        float d = line.arc[i + 1] - line.arc[i];
        return d < 1.0E-6F ? 0 : Mth.clamp((along - line.arc[i]) / d, 0, 1);
    }

    private void write(float[] mesh, int end, float size, float xx, float xy, float xz, float yx, float yy, float yz, float zx, float zy, float zz,
            float px, float py, float pz, int light, VertexConsumer buffer) {
        for (int f = 0; f < end; f += DriverAntFaces.FACE) {
            float a = mesh[f], b = mesh[f + 1], c = mesh[f + 2];
            float nx = xx * a + yx * b + zx * c, ny = xy * a + yy * b + zy * c, nz = xz * a + yz * b + zz * c;
            a = mesh[f + 4] * size;
            b = mesh[f + 5] * size;
            c = mesh[f + 6] * size;
            float vx = xx * a + yx * b + zx * c + px, vy = xy * a + yy * b + zy * c + py, vz = xz * a + yz * b + zz * c + pz;
            if (nx * vx + ny * vy + nz * vz > 0.02F) {
                continue;                                                       // turned away from the eye
            }
            int colour = Float.floatToRawIntBits(mesh[f + 3]);
            buffer.addVertex(vx, vy, vz, colour, 0.5F, 0.5F, OverlayTexture.NO_OVERLAY, light, nx, ny, nz);
            for (int v = f + 7; v < f + DriverAntFaces.FACE; v += 3) {
                a = mesh[v] * size;
                b = mesh[v + 1] * size;
                c = mesh[v + 2] * size;
                buffer.addVertex(xx * a + yx * b + zx * c + px, xy * a + yy * b + zy * c + py, xz * a + yz * b + zz * c + pz, colour, 0.5F, 0.5F,
                        OverlayTexture.NO_OVERLAY, light, nx, ny, nz);
            }
            faces++;
        }
    }
}
