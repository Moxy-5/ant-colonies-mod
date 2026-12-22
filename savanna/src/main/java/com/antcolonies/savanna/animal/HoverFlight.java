package com.antcolonies.savanna.animal;

import com.antcolonies.colony.LandReady;
import java.util.ArrayList;
import java.util.List;
import java.util.PriorityQueue;

import javax.annotation.Nullable;

import com.antcolonies.savanna.block.hive.HiveBlock;
import com.antcolonies.savanna.block.hole.TreeHoleBlock;

import it.unimi.dsi.fastutil.longs.Long2ByteOpenHashMap;
import it.unimi.dsi.fastutil.longs.Long2DoubleOpenHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * A hovering flier's flight (the honey bees' plan {@code docs/plans/honey-bees-game.md}, stage 3, written for the bees as
 * {@code BeeFlight}; made shared 2026-12-09 for the dragonfly, {@code docs/plans/prey-batch-2-game.md} step 3, never a
 * copy): a route through the open air from where it is to a point, and the flier flown along it as one smooth curve. A
 * hive hangs under a limb or sits in a trunk under a crown, so the route is planned through the air cells round the tree (a
 * search over the cells the flier's body fits in, its corners then pulled straight wherever a straight line is clear),
 * never as the sun beetle's one climb, level and descent ({@link BeetleFlight}), which wants open sky over both ends. Most
 * flights (a bee out to the flowers, a dragonfly's beat over its water) are one straight line.
 *
 * <p>Each kind says its body ({@link Wings}: the air it needs) and the speed it flies a route at (a bee 4 blocks a second, a
 * little slower than a player walks, so a bee can be followed to its flowers); its heading turns smoothly toward each next
 * corner and it slows to a hover as it comes to its point. It flies through nothing solid (water, leaves, logs and blocks
 * are walls; plants are not); a hive's own blocks are passed through, as a bee leaves and comes to its comb, and a tree
 * hole's, which a moth roosts in.
 *
 * <p>A swimmer (the giant water bug, 2026-12-10, {@code docs/plans/giant-water-bug-game.md} step 1) is moved the same way
 * through water: its route keeps to water, under the surface, round anything solid ({@link Wings#swims}).
 */
public final class HoverFlight {
    /**
     * A flier's body for the air it needs, half its width and its height (blocks; a little more than its box, so it never
     * brushes a leaf), the speed it flies a route at unless told (blocks a tick), and whether it swims: its body then
     * needs water, not air ({@link #inWater}).
     */
    public record Wings(double half, double tall, double cruise, boolean swims) {
        /** A flier's. */
        public Wings(double half, double tall, double cruise) {
            this(half, tall, cruise, false);
        }

        /** Its body at a place (its feet at {@code at}). */
        public AABB body(Vec3 at) {
            return new AABB(at.x - half, at.y, at.z - half, at.x + half, at.y + tall, at.z + half);
        }

        /** Whether its body fits in this box: the open air for a flier ({@link #fits}), the water for a swimmer ({@link #inWater}). */
        public boolean room(Level level, AABB box) {
            return swims ? inWater(level, box) : fits(level, box);
        }

        /** Whether the straight line between two places is clear for its body (looked at every 0.2 blocks). */
        public boolean clear(Level level, Vec3 a, Vec3 b) {
            double length = a.distanceTo(b);
            int steps = Math.max(1, (int) Math.ceil(length / 0.2));
            for (int i = 0; i <= steps; i++) {
                if (!room(level, body(a.lerp(b, (double) i / steps)))) {
                    return false;
                }
            }
            return true;
        }
    }

    /** The honey bee's (stage 3): 4 blocks a second. */
    public static final Wings BEE = new Wings(0.16, 0.22, 0.2);
    /** Its slowest coming in (blocks a tick), unless it goes slower than that all the way (a water bug stalking its prey). */
    public static final double SLOWEST = 0.03;
    /** How fast its velocity turns toward where it should go (a share a tick). */
    static final double STEER = 0.4;
    /** And by no more than this (blocks a tick, each tick): a dart that shot past its rival turned about on the spot. Slower fliers never get there. */
    static final double STEER_MOST = 0.18;
    /** A corner is passed once this near (blocks), and the end reached once this near. */
    static final double PASSED = 0.45, THERE = 0.04;
    /** The most cells looked at planning one route, and how far beyond its two ends a route may go (blocks). */
    static final int MOST_CELLS = 4000, ROOM = 12;

    private final List<Vec3> corners;
    /** Its speed between corners (blocks a tick), and how near a corner counts as passed (more at a dart's speed). */
    private final double cruise, passed;
    private int next;
    private Vec3 velocity;
    private int ticks;
    private final int mostTicks;
    /** Its slowest coming in (blocks a tick): {@link #SLOWEST}, or its whole route's speed when that is slower. */
    private final double slowest;

    private HoverFlight(List<Vec3> corners, Vec3 velocity, double cruise) {
        this.corners = corners;
        this.velocity = velocity;
        this.cruise = cruise;
        this.passed = Math.max(PASSED, cruise * 1.2);
        this.slowest = Math.min(SLOWEST, cruise);
        double length = 0;
        for (int i = 1; i < corners.size(); i++) {
            length += corners.get(i).distanceTo(corners.get(i - 1));
        }
        mostTicks = (int) (length / slowest) + 100;
    }

    /**
     * A route from {@code from} to {@code to} (both the flier's feet) for a body, flown at {@code cruise} (blocks a tick),
     * or null when there is none in reach. {@code velocity} is how it is moving now (a flier in the air turns from its way;
     * one just off a flower starts still).
     */
    @Nullable
    public static HoverFlight plan(Level level, Wings wings, Vec3 from, Vec3 to, Vec3 velocity, double cruise) {
        List<Vec3> corners = new ArrayList<>();
        corners.add(from);
        if (wings.clear(level, from, to)) {
            corners.add(to);
            return new HoverFlight(corners, velocity, cruise);
        }
        List<Vec3> cells = search(level, wings, from, to);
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
                if (wings.clear(level, at, cells.get(j))) {
                    far = j;
                    break;
                }
            }
            at = cells.get(far);
            corners.add(at);
            i = far + 1;
        }
        return new HoverFlight(corners, velocity, cruise);
    }

    /**
     * A route through these points in turn (a moth's climb, cruise and descent on a long flight, its loops round a light;
     * {@code docs/plans/prey-batch-2-game.md} step 4), flown as one smooth curve that slows only at its last, or null when
     * a straight leg between two of them is not clear for its body.
     */
    @Nullable
    public static HoverFlight through(Level level, Wings wings, Vec3 from, List<Vec3> points, Vec3 velocity, double cruise) {
        List<Vec3> corners = new ArrayList<>();
        corners.add(from);
        Vec3 at = from;
        for (Vec3 p : points) {
            if (!wings.clear(level, at, p)) {
                return null;
            }
            corners.add(p);
            at = p;
        }
        return corners.size() < 2 ? null : new HoverFlight(corners, velocity, cruise);
    }

    /**
     * A flight that may be long (the moth's, made shared 2026-12-10 for the giant water bug's night flights, never a copy):
     * longer than {@code longFrom} blocks it goes up to {@code up} over the highest ground under it, along and down
     * ({@link #cruiseWay}) when that way is clear, else the route search ({@link #plan}); null when there is no way.
     */
    @Nullable
    public static HoverFlight cruise(Level level, Wings wings, Vec3 from, Vec3 to, Vec3 velocity, double speed, double longFrom, double up) {
        if (new Vec3(to.x - from.x, 0, to.z - from.z).length() > longFrom) {
            HoverFlight f = through(level, wings, from, cruiseWay(level, from, to, up), velocity, speed);
            if (f != null) {
                return f;
            }
        }
        return plan(level, wings, from, to, velocity, speed);
    }

    /** A long flight's way: up to {@code up} over the highest ground under it, along, down and in. */
    public static List<Vec3> cruiseWay(LevelReader level, Vec3 from, Vec3 to, double up) {
        Vec3 flat = new Vec3(to.x - from.x, 0, to.z - from.z);
        double far = flat.length();
        Vec3 way = flat.scale(1.0 / far);
        double edge = Math.min(4.0, far / 3.0);
        double high = Math.max(from.y, to.y);
        for (int i = 1; i <= 4; i++) {
            Vec3 p = from.add(flat.scale(i / 5.0));
            high = Math.max(high, ground(level, p.x, p.z, from.y) + up);
        }
        Vec3 rise = new Vec3(from.x + way.x * edge, high, from.z + way.z * edge);
        Vec3 down = new Vec3(to.x - way.x * edge, high, to.z - way.z * edge);
        return List.of(rise, down, to);
    }

    /**
     * What a flight has to clear in a column: the first free height over the ground, or over the crown of one of our trees
     * where one stands (BUGS 639), water counted as ground; {@code otherwise} where the land is not loaded. The real ground
     * under a crown is {@link com.antcolonies.colony.GroundTop}'s.
     */
    public static double ground(LevelReader level, double x, double z, double otherwise) {
        int bx = Mth.floor(x), bz = Mth.floor(z);
        if (!LandReady.chunk(level, bx >> 4, bz >> 4)) {
            return otherwise;
        }
        return level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, bx, bz);
    }

    /** Where it is going: the end of its route. */
    public Vec3 end() {
        return corners.get(corners.size() - 1);
    }

    /**
     * How far it has left to fly from {@code at} along its route (blocks): a flier going round and round (the moth at a
     * light) plans its next loop before this one's end, so it never slows to a hover between them.
     */
    public double left(Vec3 at) {
        double d = at.distanceTo(corners.get(next));
        for (int i = next; i < corners.size() - 1; i++) {
            d += corners.get(i).distanceTo(corners.get(i + 1));
        }
        return d;
    }

    /** How it is moving (blocks a tick). */
    public Vec3 velocity() {
        return velocity;
    }

    /** True once its time is up (a route it could not keep to: something put in its way). */
    public boolean late() {
        return ticks > mostTicks;
    }

    /** The flier flown a tick along it from {@code at}: its new place; the flight is over when {@link #there} says so. */
    public Vec3 step(Vec3 at) {
        ticks++;
        while (next < corners.size() - 1 && at.distanceTo(corners.get(next)) < passed) {
            next++;
        }
        Vec3 aim = corners.get(next);
        Vec3 end = end();
        double toEnd = at.distanceTo(aim);
        for (int i = next; i < corners.size() - 1; i++) {
            toEnd += corners.get(i).distanceTo(corners.get(i + 1));
        }
        double speed = Mth.clamp(toEnd * 0.22, slowest, cruise);
        Vec3 way = aim.subtract(at);
        double far = way.length();
        if (far < 1.0E-6) {
            velocity = Vec3.ZERO;
            return aim;
        }
        Vec3 wanted = way.scale(Math.min(speed, far) / far);
        Vec3 change = wanted.subtract(velocity).scale(STEER);
        double much = change.length();
        velocity = velocity.add(much > STEER_MOST ? change.scale(STEER_MOST / much) : change);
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

    /**
     * Whether its body fits here: nothing solid and no water in it (a hive's own blocks, a tree hole's and plants let it
     * by: a moth roosts inside a hole, the tree holes' plan step 5).
     */
    public static boolean fits(Level level, AABB box) {
        int x0 = Mth.floor(box.minX), y0 = Mth.floor(box.minY), z0 = Mth.floor(box.minZ);
        int x1 = Mth.floor(box.maxX), y1 = Mth.floor(box.maxY), z1 = Mth.floor(box.maxZ);
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (int x = x0; x <= x1; x++) {
            for (int y = y0; y <= y1; y++) {
                for (int z = z0; z <= z1; z++) {
                    p.set(x, y, z);
                    if (!LandReady.at(level, p)) {
                        return false;
                    }
                    BlockState s = level.getBlockState(p);
                    if (s.getBlock() instanceof HiveBlock || s.getBlock() instanceof TreeHoleBlock) {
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

    /** A swimmer's body may reach this far over the water's surface (blocks): its back breaking the surface film. */
    static final double SURFACE_SLACK = 0.05;

    /**
     * Whether a swimmer's body fits here: water in every block of it (a waterlogged plant's too), nothing solid in it, and
     * none of it more than {@link #SURFACE_SLACK} over the water's surface.
     */
    public static boolean inWater(Level level, AABB box) {
        int x0 = Mth.floor(box.minX), y0 = Mth.floor(box.minY), z0 = Mth.floor(box.minZ);
        int x1 = Mth.floor(box.maxX), y1 = Mth.floor(box.maxY), z1 = Mth.floor(box.maxZ);
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (int x = x0; x <= x1; x++) {
            for (int y = y0; y <= y1; y++) {
                for (int z = z0; z <= z1; z++) {
                    p.set(x, y, z);
                    if (!LandReady.at(level, p)) {
                        return false;
                    }
                    FluidState f = level.getFluidState(p);
                    if (!f.is(FluidTags.WATER)) {
                        return false;
                    }
                    if (box.maxY < y + 1.0 && box.maxY > y + f.getHeight(level, p) + SURFACE_SLACK) {
                        return false;                    // its top over the surface (a block with water over it is full)
                    }
                    BlockState s = level.getBlockState(p);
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

    /** Whether a cell is open for its body, air or water as it needs (the cell's own middle, low in it). */
    private static boolean open(Level level, Wings wings, int x, int y, int z, Long2ByteOpenHashMap known) {
        long cell = BlockPos.asLong(x, y, z);
        byte k = known.get(cell);
        if (k == 0) {                                    // (not looked at yet)
            k = wings.room(level, wings.body(new Vec3(x + 0.5, y + 0.35, z + 0.5))) ? OPEN : SHUT;
            known.put(cell, k);
        }
        return k == OPEN;
    }

    private static final byte OPEN = 1, SHUT = 2;

    private record Node(BlockPos cell, double cost, double guess, @Nullable Node from) {
    }

    /**
     * The cells from {@code from}'s to {@code to}'s, as places for its feet (each cell's middle, low in it), through open
     * cells only, a step to any of the 26 cells round each whose corner cells are open too; null when there is none
     * within {@link #ROOM} blocks of the two ends or in {@link #MOST_CELLS} cells.
     */
    @Nullable
    static List<Vec3> search(Level level, Wings wings, Vec3 from, Vec3 to) {
        BlockPos start = BlockPos.containing(from), goal = BlockPos.containing(to);
        int x0 = Math.min(start.getX(), goal.getX()) - ROOM, x1 = Math.max(start.getX(), goal.getX()) + ROOM;
        int y0 = Math.max(level.getMinBuildHeight(), Math.min(start.getY(), goal.getY()) - ROOM);
        int y1 = Math.min(level.getMaxBuildHeight() - 1, Math.max(start.getY(), goal.getY()) + ROOM);
        int z0 = Math.min(start.getZ(), goal.getZ()) - ROOM, z1 = Math.max(start.getZ(), goal.getZ()) + ROOM;
        // (plain number maps, and a cell's corners looked at only when the step to it is a shorter one: a search that finds
        // no way looks at every cell it may, and cost 48 ms in the server's tick, R16-4)
        Long2ByteOpenHashMap known = new Long2ByteOpenHashMap();
        known.put(start.asLong(), OPEN);
        known.put(goal.asLong(), OPEN);
        Long2DoubleOpenHashMap best = new Long2DoubleOpenHashMap();
        best.defaultReturnValue(Double.MAX_VALUE);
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
            if (n.cost > best.get(n.cell.asLong())) {
                continue;
            }
            for (int dx = -1; dx <= 1; dx++) {
                for (int dy = -1; dy <= 1; dy++) {
                    for (int dz = -1; dz <= 1; dz++) {
                        if (dx == 0 && dy == 0 && dz == 0) {
                            continue;
                        }
                        int x = n.cell.getX() + dx, y = n.cell.getY() + dy, z = n.cell.getZ() + dz;
                        if (x < x0 || x > x1 || y < y0 || y > y1 || z < z0 || z > z1) {
                            continue;
                        }
                        double cost = n.cost + Math.sqrt(dx * dx + dy * dy + dz * dz);
                        if (cost < best.get(BlockPos.asLong(x, y, z)) && cornersOpen(level, wings, n.cell, dx, dy, dz, known)) {
                            BlockPos c = new BlockPos(x, y, z);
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
    private static boolean cornersOpen(Level level, Wings wings, BlockPos cell, int dx, int dy, int dz, Long2ByteOpenHashMap known) {
        for (int ax = Math.min(0, dx); ax <= Math.max(0, dx); ax++) {
            for (int ay = Math.min(0, dy); ay <= Math.max(0, dy); ay++) {
                for (int az = Math.min(0, dz); az <= Math.max(0, dz); az++) {
                    if ((ax != 0 || ay != 0 || az != 0) && !open(level, wings, cell.getX() + ax, cell.getY() + ay, cell.getZ() + az, known)) {
                        return false;
                    }
                }
            }
        }
        return true;
    }
}
