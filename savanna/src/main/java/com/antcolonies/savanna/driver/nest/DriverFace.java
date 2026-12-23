package com.antcolonies.savanna.driver.nest;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.ToLongFunction;

import com.antcolonies.cubes.CubeMask;

import org.jetbrains.annotations.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;

/**
 * One digger's half of a job, as she sees it: which cubes her next bite loosens and where she stands for it. Two dig side by
 * side at a block, each on her own two columns of cubes. Plain sums on the ground's cubes, so it can be tried without a world.
 *
 * <p>At a wall she strikes at the foot and goes in under it: the foot is always a little ahead of what hangs above, which comes
 * down as she goes on. So she always stands right before soil. A slope's block she digs from above, its far end first, stepping back.
 */
final class DriverFace {
    /** Her middle is this much to the side of her half's middle, towards the column she digs (blocks): one step of the side clip, halved. */
    static final double LEAN = 0.047;

    /**
     * @param cubes the cubes that go, by block
     * @param stand where her middle is while she strikes (on the floor)
     * @param hit   the middle of the cubes that go
     * @param front how deep the wall's front stands now (cubes, 0 at the near side of the block)
     * @param side  0: her left column, 1: her right one
     * @param down  she strikes at the ground before her, not at a wall
     */
    record Strike(List<DriverPlan.Part> cubes, Vec3 stand, Vec3 hit, float yaw, int front, int side, boolean down) {
        int count() {
            int n = 0;
            for (DriverPlan.Part part : cubes) {
                n += CubeMask.count(part.cubes());
            }
            return n;
        }
    }

    /** The rows at the foot of a wall that go in even, and how much later each row above them goes (cubes of depth). */
    private static final int FOOT = 2;
    private static final double HANGS = 0.3;

    /** One cube: its block and bit, how far along (0 to 3, from the near side), which column (0 to 3 from her left), its row over the floor. */
    private record Cube(BlockPos block, long bit, int depth, int column, int row, Vec3 middle) {
        /** When its turn comes at a wall, the lowest first. */
        double turn() {
            return depth + HANGS * Math.max(0, row - FOOT + 1);
        }
    }

    private DriverFace() {
    }

    static Direction facing(DriverPlan.Job job) {
        return job.from().getOpposite();
    }

    /** The floor she stands on at this job: the bottom of the lowest block she digs into from the side. */
    static int floorY(DriverPlan plan, DriverPlan.Job job) {
        return job.kind() == DriverPlan.Kind.RAMP ? job.parts().get(1).block().getY() : plan.ground().getY() + DriverPlan.FLOOR;
    }

    /** The finished cell she comes to this job from. */
    static BlockPos approach(DriverPlan plan, DriverPlan.Job job) {
        BlockPos block = job.parts().get(0).block();
        return new BlockPos(block.getX(), floorY(plan, job), block.getZ()).relative(job.from());
    }

    /**
     * Her next strike, or null when nothing of her half is left.
     *
     * @param left  the cubes that are there of a block
     * @param half  0: the left one as she faces it, 1: the right one
     * @param many  how many cubes she loosens
     * @param reach from the wall to her middle while she strikes
     * @param reachDown the same from the cubes in the ground before her
     * @param last  the side she struck last (0, 1), -1: none yet
     */
    @Nullable
    static Strike next(ToLongFunction<BlockPos> left, DriverPlan plan, DriverPlan.Job job, int half, int many, double reach, double reachDown, int last) {
        List<Cube> wall = new ArrayList<>(), floor = new ArrayList<>();
        int floorY = floorY(plan, job);
        for (int i = 0; i < job.parts().size(); i++) {
            DriverPlan.Part part = job.parts().get(i);
            boolean slope = job.kind() == DriverPlan.Kind.RAMP && i == 0;
            add(slope ? floor : wall, part.block(), left.applyAsLong(part.block()) & part.cubes(), facing(job), half, floorY);
        }
        if (!wall.isEmpty()) {
            // (all of the foot gone: she stands before the next block's)
            int foot = wall.stream().filter(c -> c.row() < FOOT).mapToInt(Cube::depth).min().orElse(4);
            return strike(plan, job, wall, half, many, reach, last, job.kind() == DriverPlan.Kind.BITES ? 0 : foot, false);
        }
        if (!floor.isEmpty()) {
            int far = floor.stream().mapToInt(Cube::depth).max().orElse(3);
            floor.removeIf(c -> c.depth() != far);
            return strike(plan, job, floor, half, many, reachDown, last, far, true);
        }
        return null;
    }

    private static Strike strike(DriverPlan plan, DriverPlan.Job job, List<Cube> layer, int half, int many, double reach, int last, int front, boolean down) {
        // the one farthest along of her two columns waits
        double[] next = {Double.MAX_VALUE, Double.MAX_VALUE};
        for (Cube c : layer) {
            int side = c.column() & 1;
            next[side] = Math.min(next[side], down ? -c.row() : c.turn());
        }
        int side = next[0] == next[1] ? last == 0 ? 1 : 0 : next[0] < next[1] ? 0 : 1;
        List<Cube> go = new ArrayList<>(layer);
        if (many < 4) {
            go.removeIf(c -> (c.column() & 1) != side);
        }
        go.sort(Comparator.comparingDouble((Cube c) -> down ? -c.row() : c.turn()).thenComparingInt(c -> (c.column() & 1) == side ? 0 : 1));
        Map<BlockPos, Long> cubes = new LinkedHashMap<>();
        Vec3 hit = Vec3.ZERO;
        int n = Math.min(many, go.size());
        for (Cube c : go.subList(0, n)) {
            cubes.merge(c.block(), c.bit(), (a, b) -> a | b);
            hit = hit.add(c.middle().scale(1.0 / n));
        }
        List<DriverPlan.Part> parts = new ArrayList<>();
        cubes.forEach((block, bits) -> parts.add(new DriverPlan.Part(block, bits)));
        return new Strike(List.copyOf(parts), stand(plan, job, half, many < 4 ? side : -1, front, reach), hit, facing(job).toYRot(), front, side, down);
    }

    /** How far behind her the soil goes. Digging down she backs away a cube at a time: it goes behind the last place she will stand at. */
    static double behind(Strike strike) {
        return DriverHome.BEHIND + (strike.down() ? Math.max(0, strike.front() - 1) / 4.0 : 0.0);
    }

    /** Whether loose soil at {@code pile} lies where she stands for this strike, or before her there. */
    static boolean covers(Vec3 pile, Strike strike) {
        Vec3 ahead = Vec3.directionFromRotation(0, strike.yaw()), d = pile.subtract(strike.stand());
        return d.x * ahead.x + d.z * ahead.z > -0.2 && Math.abs(d.x * ahead.z - d.z * ahead.x) < 0.3;
    }

    /** Where the pile of one who digs here lies: behind her, but never on the queen. */
    static Vec3 pile(DriverPlan plan, Vec3 stand, float yaw, double back) {
        Vec3 ahead = Vec3.directionFromRotation(0, yaw), at = stand.subtract(ahead.scale(back));
        for (int i = 0; i < 12 && plan.inQueen(at); i++) {
            at = at.add(ahead.scale(0.02));
        }
        return at;
    }

    /** Where one stands who loads from a pile, and how she faces. */
    record Loading(Vec3 stand, float yaw) {
    }

    /** She loads from behind it, facing the wall; from its outer side if she would stand in the queen there. */
    static Loading loading(DriverPlan plan, Vec3 pile, int half, float yaw, double from) {
        Vec3 behind = pile.subtract(Vec3.directionFromRotation(0, yaw).scale(from));
        if (!plan.inQueen(behind)) {
            return new Loading(behind, yaw);
        }
        float across = net.minecraft.util.Mth.wrapDegrees(yaw + ((half & 1) == 0 ? 90.0F : -90.0F));
        return new Loading(pile.subtract(Vec3.directionFromRotation(0, across).scale(from)), across);
    }

    /** Where she stands: {@code side} -1 for the middle of her half. */
    static Vec3 stand(DriverPlan plan, DriverPlan.Job job, int half, int side, int front, double reach) {
        BlockPos block = job.parts().get(0).block();
        Direction ahead = facing(job), right = ahead.getClockWise();
        double along = front / 4.0 - 0.5 - reach, across = (half == 0 ? -0.25 : 0.25) + (side < 0 ? 0.0 : side == 0 ? -LEAN : LEAN);
        return new Vec3(block.getX() + 0.5 + ahead.getStepX() * along + right.getStepX() * across, floorY(plan, job),
                block.getZ() + 0.5 + ahead.getStepZ() * along + right.getStepZ() * across);
    }

    private static void add(List<Cube> into, BlockPos block, long cubes, Direction ahead, int half, int floorY) {
        Direction right = ahead.getClockWise();
        for (long left = cubes; left != 0; left &= left - 1) {
            int cube = Long.numberOfTrailingZeros(left);
            double x = (CubeMask.x(cube) + 0.5) / 4.0, y = (CubeMask.y(cube) + 0.5) / 4.0, z = (CubeMask.z(cube) + 0.5) / 4.0;
            int depth = (int) Math.floor(((x - 0.5) * ahead.getStepX() + (z - 0.5) * ahead.getStepZ() + 0.5) * 4.0);
            int column = (int) Math.floor(((x - 0.5) * right.getStepX() + (z - 0.5) * right.getStepZ() + 0.5) * 4.0);
            if (column >> 1 == half) {
                into.add(new Cube(block, 1L << cube, depth, column, (block.getY() - floorY) * 4 + CubeMask.y(cube), new Vec3(block.getX() + x, block.getY() + y, block.getZ() + z)));
            }
        }
    }
}
