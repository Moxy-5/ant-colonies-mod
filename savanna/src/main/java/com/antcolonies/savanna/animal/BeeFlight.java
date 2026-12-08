package com.antcolonies.savanna.animal;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;

import javax.annotation.Nullable;

import com.antcolonies.savanna.block.hive.HiveBlock;

import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * A honey bee's flight (the bees' plan {@code docs/plans/honey-bees-game.md}, stage 3): a route through the open air
 * from where it is to a point, and the bee flown along it as one smooth curve. A hive hangs under a limb or sits in a
 * trunk under a crown, so the route is planned through the air cells round the tree (a search over the cells a bee's
 * body fits in, its corners then pulled straight wherever a straight line is clear), never as the sun beetle's one climb,
 * level and descent ({@link BeetleFlight}), which wants open sky over both ends. Most flights out from under a crown to
 * the flowers are one straight line.
 *
 * <p>Flown at {@link #CRUISE} (4 blocks a second, my pick: a little slower than a player walks, so a bee can be followed
 * to its flowers), its heading turning smoothly toward each next corner and slowing to a hover as it comes to its point.
 * It flies through nothing solid (water, leaves, logs and blocks are walls; plants are not); a hive's own blocks are
 * passed through, as it leaves and comes to its comb.
 */
public final class BeeFlight {
    /** Its speed between corners and its slowest coming in (blocks a tick). */
    public static final double CRUISE = 0.2, SLOWEST = 0.03;
    /** How fast its velocity turns toward where it should go (a share a tick). */
    static final double STEER = 0.4;
    /** A corner is passed once this near (blocks), and the end reached once this near. */
    static final double PASSED = 0.45, THERE = 0.04;
    /** Half its body's width and its height (blocks; a little more than the bee, so it never brushes a leaf). */
    static final double HALF = 0.16, TALL = 0.22;
    /** The most cells looked at planning one route, and how far beyond its two ends a route may go (blocks). */
    static final int MOST_CELLS = 4000, ROOM = 12;

    private final List<Vec3> corners;
    private int next;
    private Vec3 velocity;
    private int ticks;
    private final int mostTicks;

    private BeeFlight(List<Vec3> corners, Vec3 velocity) {
        this.corners = corners;
        this.velocity = velocity;
        double length = 0;
        for (int i = 1; i < corners.size(); i++) {
            length += corners.get(i).distanceTo(corners.get(i - 1));
        }
        mostTicks = (int) (length / SLOWEST) + 100;
    }

    /**
     * A route from {@code from} to {@code to} (both the bee's feet), or null when there is none in reach. {@code velocity}
     * is how it is moving now (a bee in the air turns from its way; one just off a flower starts still).
     */
    @Nullable
    public static BeeFlight plan(Level level, Vec3 from, Vec3 to, Vec3 velocity) {
        List<Vec3> corners = new ArrayList<>();
        corners.add(from);
        if (clear(level, from, to)) {
            corners.add(to);
            return new BeeFlight(corners, velocity);
        }
        List<Vec3> cells = search(level, from, to);
        if (cells == null) {
            return null;
        }
        cells.set(cells.size() - 1, to);
        // the corners pulled straight: from each corner to the farthest cell a straight line clears
        Vec3 at = from;
        int i = 0;
        while (i < cells.size()) {
            int far = i;
            for (int j = cells.size() - 1; j > i; j--) {
                if (clear(level, at, cells.get(j))) {
                    far = j;
                    break;
                }
            }
            at = cells.get(far);
            corners.add(at);
            i = far + 1;
        }
        return new BeeFlight(corners, velocity);
    }

    /** Where it is going: the end of its route. */
    public Vec3 end() {
        return corners.get(corners.size() - 1);
    }

    /** How it is moving (blocks a tick). */
    public Vec3 velocity() {
        return velocity;
    }

    /** True once its time is up (a route it could not keep to: something put in its way). */
    public boolean late() {
        return ticks > mostTicks;
    }

    /** The bee flown a tick along it from {@code at}: its new place; the flight is over when {@link #there} says so. */
    public Vec3 step(Vec3 at) {
        ticks++;
        while (next < corners.size() - 1 && at.distanceTo(corners.get(next)) < PASSED) {
            next++;
        }
        Vec3 aim = corners.get(next);
        Vec3 end = end();
        double toEnd = at.distanceTo(aim);
        for (int i = next; i < corners.size() - 1; i++) {
            toEnd += corners.get(i).distanceTo(corners.get(i + 1));
        }
        double speed = Mth.clamp(toEnd * 0.22, SLOWEST, CRUISE);
        Vec3 way = aim.subtract(at);
        double far = way.length();
        if (far < 1.0E-6) {
            velocity = Vec3.ZERO;
            return aim;
        }
        Vec3 wanted = way.scale(Math.min(speed, far) / far);
        velocity = velocity.add(wanted.subtract(velocity).scale(STEER));
        Vec3 to = at.add(velocity);
        if (next == corners.size() - 1 && to.distanceTo(end) < THERE) {
            velocity = Vec3.ZERO;
            return end;
        }
        return to;
    }

    /** Whether it has come to the end of its route. */
    public boolean there(Vec3 at) {
        return next == corners.size() - 1 && at.distanceTo(end()) < 1.0E-3;
    }

    // ---------------------------------------------------------------- the air it may fly through

    /** Its body at a place (its feet at {@code at}). */
    static AABB body(Vec3 at) {
        return new AABB(at.x - HALF, at.y, at.z - HALF, at.x + HALF, at.y + TALL, at.z + HALF);
    }

    /** Whether its body fits here: nothing solid and no water in it (a hive's own blocks and plants let it by). */
    public static boolean fits(Level level, AABB box) {
        int x0 = Mth.floor(box.minX), y0 = Mth.floor(box.minY), z0 = Mth.floor(box.minZ);
        int x1 = Mth.floor(box.maxX), y1 = Mth.floor(box.maxY), z1 = Mth.floor(box.maxZ);
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (int x = x0; x <= x1; x++) {
            for (int y = y0; y <= y1; y++) {
                for (int z = z0; z <= z1; z++) {
                    p.set(x, y, z);
                    if (!level.hasChunkAt(p)) {
                        return false;
                    }
                    BlockState s = level.getBlockState(p);
                    if (s.getBlock() instanceof HiveBlock) {
                        continue;
                    }
                    if (!s.getFluidState().isEmpty()) {
                        return false;
                    }
                    VoxelShape shape = s.getCollisionShape(level, p);
                    if (!shape.isEmpty() && shape.bounds().move(p).intersects(box)) {
                        for (AABB part : shape.toAabbs()) {
                            if (part.move(p).intersects(box)) {
                                return false;
                            }
                        }
                    }
                }
            }
        }
        return true;
    }

    /** Whether the straight line between two places is clear for its body (looked at every 0.2 blocks). */
    public static boolean clear(Level level, Vec3 a, Vec3 b) {
        double length = a.distanceTo(b);
        int steps = Math.max(1, (int) Math.ceil(length / 0.2));
        for (int i = 0; i <= steps; i++) {
            if (!fits(level, body(a.lerp(b, (double) i / steps)))) {
                return false;
            }
        }
        return true;
    }

    /** Whether a cell is open air for it (the cell's own middle, low in it). */
    private static boolean open(Level level, BlockPos cell, Map<Long, Boolean> known) {
        return known.computeIfAbsent(cell.asLong(),
                c -> fits(level, body(new Vec3(cell.getX() + 0.5, cell.getY() + 0.35, cell.getZ() + 0.5))));
    }

    private record Node(BlockPos cell, double cost, double guess, @Nullable Node from) {
    }

    /**
     * The cells from {@code from}'s to {@code to}'s, as places for its feet (each cell's middle, low in it), through open
     * cells only, a step to any of the 26 cells round each whose corner cells are open too; null when there is none
     * within {@link #ROOM} blocks of the two ends or in {@link #MOST_CELLS} cells.
     */
    @Nullable
    static List<Vec3> search(Level level, Vec3 from, Vec3 to) {
        BlockPos start = BlockPos.containing(from), goal = BlockPos.containing(to);
        int x0 = Math.min(start.getX(), goal.getX()) - ROOM, x1 = Math.max(start.getX(), goal.getX()) + ROOM;
        int y0 = Math.max(level.getMinBuildHeight(), Math.min(start.getY(), goal.getY()) - ROOM);
        int y1 = Math.min(level.getMaxBuildHeight() - 1, Math.max(start.getY(), goal.getY()) + ROOM);
        int z0 = Math.min(start.getZ(), goal.getZ()) - ROOM, z1 = Math.max(start.getZ(), goal.getZ()) + ROOM;
        Map<Long, Boolean> known = new HashMap<>();
        known.put(start.asLong(), true);
        known.put(goal.asLong(), true);
        Map<Long, Double> best = new HashMap<>();
        PriorityQueue<Node> open = new PriorityQueue<>((a, b) -> Double.compare(a.cost + a.guess, b.cost + b.guess));
        open.add(new Node(start, 0, Math.sqrt(start.distSqr(goal)), null));
        best.put(start.asLong(), 0.0);
        int looked = 0;
        while (!open.isEmpty() && looked++ < MOST_CELLS) {
            Node n = open.poll();
            if (n.cell.equals(goal)) {
                List<Vec3> out = new ArrayList<>();
                for (Node m = n; m != null; m = m.from) {
                    out.add(0, new Vec3(m.cell.getX() + 0.5, m.cell.getY() + 0.35, m.cell.getZ() + 0.5));
                }
                return out;
            }
            if (n.cost > best.getOrDefault(n.cell.asLong(), Double.MAX_VALUE)) {
                continue;
            }
            for (int dx = -1; dx <= 1; dx++) {
                for (int dy = -1; dy <= 1; dy++) {
                    for (int dz = -1; dz <= 1; dz++) {
                        if (dx == 0 && dy == 0 && dz == 0) {
                            continue;
                        }
                        BlockPos c = n.cell.offset(dx, dy, dz);
                        if (c.getX() < x0 || c.getX() > x1 || c.getY() < y0 || c.getY() > y1 || c.getZ() < z0 || c.getZ() > z1) {
                            continue;
                        }
                        if (!cornersOpen(level, n.cell, dx, dy, dz, known)) {
                            continue;
                        }
                        double cost = n.cost + Math.sqrt(dx * dx + dy * dy + dz * dz);
                        if (cost < best.getOrDefault(c.asLong(), Double.MAX_VALUE)) {
                            best.put(c.asLong(), cost);
                            open.add(new Node(c, cost, Math.sqrt(c.distSqr(goal)), n));
                        }
                    }
                }
            }
        }
        return null;
    }

    /** Whether every cell a step from {@code cell} by (dx, dy, dz) brushes is open (the step's own cell and its corners). */
    private static boolean cornersOpen(Level level, BlockPos cell, int dx, int dy, int dz, Map<Long, Boolean> known) {
        for (int ax = Math.min(0, dx); ax <= Math.max(0, dx); ax++) {
            for (int ay = Math.min(0, dy); ay <= Math.max(0, dy); ay++) {
                for (int az = Math.min(0, dz); az <= Math.max(0, dz); az++) {
                    if ((ax != 0 || ay != 0 || az != 0) && !open(level, cell.offset(ax, ay, az), known)) {
                        return false;
                    }
                }
            }
        }
        return true;
    }
}
