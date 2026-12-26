package com.antcolonies.savanna.driver.nest;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import com.antcolonies.cubes.CubeMask;

import org.jetbrains.annotations.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;

/**
 * A driver ants' nest on paper ({@code docs/plans/driver-ants-game/nest-plan.md}): one room under a tree, 4 blocks wide, 3
 * deep and 2 high, a sloping hole to each side of the trunk, and what the ants bite out of its walls. Sums only: it knows
 * no world, and the same numbers always give the same nest.
 *
 * <p><b>Directions</b>, the living curtain's own: x grows to the right as one looks in from the front, y up, z towards the
 * front. The room's cells are x -2 to 1, z -1 to 1; y 0 is the open cell on the ground under the tree, the room's floor
 * cells are y -4 and its upper ones y -3. The holes go off its back row: {@link #LEFT} from x -3 on, {@link #RIGHT} from x 2 on.
 *
 * @param ground    the cell x 0, y 0, z 0 (the trunk may stand in it)
 * @param front     the side one would look in from
 * @param leftFirst which hole is dug first
 * @param rampLeft  how many blocks the left slope goes down (4 on flat ground), and the right one
 * @param waitPlace    where the queen waits: an open cell at the trunk's foot, the colony's centre
 */
public record DriverPlan(BlockPos ground, Direction front, long seed, boolean leftFirst, int rampLeft, int rampRight, BlockPos waitPlace) {
    public static final int LEFT = 0, RIGHT = 1;
    /** The room's cells. */
    public static final int X0 = -2, X1 = 1, Z0 = -1, Z1 = 1, FLOOR = -4, UPPER = -3;
    /** The row the window stands in. */
    public static final int GLASS_Z = 2;
    public static final int LEAST_RAMP = 3, MOST_RAMP = 7;
    /** From how many ants on each stage is dug. */
    private static final int[] ANTS = {20, 70, 110, 150};
    /** How many of the 16 squares of one block's side may be bitten away: it must hold an insect still (LevelCellMap keeps 10). */
    private static final int MOST_BITTEN = 6;
    /** The cubes that go where a slope is carved: a step of a cube each, as {@code SoilRampBlock} lies. */
    public static final int RAMP_CUBES = 24;

    public enum Kind {
        RAMP, ROOM, BITES
    }

    /** These cubes of this block go ({@link CubeMask} bits). */
    public record Part(BlockPos block, long cubes) {
    }

    /**
     * One thing to dig. {@code parts}: from the lowest up. {@code edges}: cubes of the walls round it that crumble away with
     * it, so that no wall is ever cut straight. {@code from}: the side the digger stands on when she begins (the way she faces
     * is the opposite); {@code high}: a slope's high side, else null.
     */
    public record Job(int stage, Kind kind, List<Part> parts, List<Part> edges, Direction from, @Nullable Direction high) {
        public int cubes() {
            int n = 0;
            for (Part part : parts) {
                n += CubeMask.count(part.cubes());
            }
            for (Part part : edges) {
                n += CubeMask.count(part.cubes());
            }
            return n;
        }
    }

    public DriverPlan {
        if (front.getAxis().isVertical()) {
            throw new IllegalArgumentException("a nest looks to a side, not " + front);
        }
        ground = ground.immutable();
        waitPlace = waitPlace.immutable();
        rampLeft = Mth.clamp(rampLeft, LEAST_RAMP, MOST_RAMP);
        rampRight = Mth.clamp(rampRight, LEAST_RAMP, MOST_RAMP);
    }

    /** 0 to 3: the start, and with 70, 110 and 150 ants. */
    public static int stageFor(int ants) {
        int stage = 0;
        while (stage + 1 < ANTS.length && ants >= ANTS[stage + 1]) {
            stage++;
        }
        return stage;
    }

    // ---------------------------------------------------------------- where things are

    public Direction right() {
        return front.getCounterClockWise();
    }

    public BlockPos cell(int x, int y, int z) {
        return ground.relative(right(), x).above(y).relative(front, z);
    }

    /** A block's {x, y, z} in the nest's own cells. */
    public int[] local(BlockPos block) {
        BlockPos d = block.subtract(ground);
        Direction right = right();
        return new int[] {d.getX() * right.getStepX() + d.getZ() * right.getStepZ(), d.getY(), d.getX() * front.getStepX() + d.getZ() * front.getStepZ()};
    }

    /** The living curtain's coordinates: 0 0 0 is the middle of the room's floor. */
    public Vec3 point(double x, double y, double z) {
        Direction right = right();
        Vec3 middle = Vec3.atBottomCenterOf(cell(0, FLOOR, 0));
        return middle.add(right.getStepX() * (x - 0.5) + front.getStepX() * z, y, right.getStepZ() * (x - 0.5) + front.getStepZ() * z);
    }

    /** The same the other way round. */
    public Vec3 local(Vec3 at) {
        Vec3 d = at.subtract(point(0, 0, 0));
        Direction right = right();
        return new Vec3(d.x * right.getStepX() + d.z * right.getStepZ(), d.y, d.x * front.getStepX() + d.z * front.getStepZ());
    }

    /** She stands with her body along the room's middle, her head away from the first hole. */
    public Vec3 queenPlace() {
        return point(leftFirst ? 0.3 : -0.3, 0, 0);
    }

    /** Whether an ant whose middle is here stands in the queen as she lies in her place. */
    public boolean inQueen(Vec3 at) {
        Vec3 here = local(at);
        double along = leftFirst ? here.x - 0.3 : -here.x - 0.3;
        return Math.abs(here.y) < 0.5 && Math.abs(here.z) < 0.2 && along > -0.85 && along < 0.75;
    }

    public float queenYaw() {
        return (leftFirst ? right() : right().getOpposite()).toYRot();
    }

    public int firstHole() {
        return leftFirst ? LEFT : RIGHT;
    }

    /** The stage a hole is dug in. */
    public int holeStage(int hole) {
        return hole == firstHole() ? 0 : 1;
    }

    public int ramps(int hole) {
        return hole == LEFT ? rampLeft : rampRight;
    }

    /** The way a hole leads out of the room. */
    public Direction outward(int hole) {
        return hole == LEFT ? right().getOpposite() : right();
    }

    /** The cell of slope block {@code n} of a hole, 0 at the room, or with {@code n} = {@link #ramps} the mouth. */
    public BlockPos ramp(int hole, int n) {
        return cell(hole == LEFT ? X0 - 1 - n : X1 + 1 + n, FLOOR + n, Z0);
    }

    /** The open cell before the slope. */
    public BlockPos mouth(int hole) {
        return ramp(hole, ramps(hole));
    }

    /** The room's first cell inside the hole. */
    public BlockPos door(int hole) {
        return cell(hole == LEFT ? X0 : X1, FLOOR, Z0);
    }

    /** From the mouth down to the room's first cell, both included. */
    public List<BlockPos> holeWay(int hole) {
        List<BlockPos> way = new ArrayList<>();
        for (int n = ramps(hole); n >= 0; n--) {
            way.add(ramp(hole, n));
        }
        way.add(door(hole));
        return way;
    }

    /** The stage in which the column of the room at x, z is dug; -1 outside the room. */
    public int columnStage(int x, int z) {
        if (x < X0 || x > X1 || z < Z0 || z > Z1) {
            return -1;
        }
        if (z == Z1) {
            boolean left = x < 0;
            return left == leftFrontFirst() ? 2 : 3;
        }
        return x == (leftFirst ? X1 : X0) ? 1 : 0;
    }

    private boolean leftFrontFirst() {
        return (mix(seed, 5) & 1) == 0;
    }

    private static long mix(long seed, int salt) {
        long h = (seed + salt * 0x9E3779B97F4A7C15L) * 0xBF58476D1CE4E5B9L;
        h = (h ^ h >>> 27) * 0x94D049BB133111EBL;
        return h ^ h >>> 31;
    }

    // ---------------------------------------------------------------- cubes in the nest's own directions

    /** The bit of a cube, its place in its block told along x, up and along z. */
    private long bit(int x, int y, int z) {
        Direction right = right();
        int a = 2 * x - 3, b = 2 * z - 3;
        int wx = (a * right.getStepX() + b * front.getStepX() + 3) / 2, wz = (a * right.getStepZ() + b * front.getStepZ() + 3) / 2;
        return CubeMask.bit(wx, y, wz);
    }

    /** The cubes that go where a slope is carved, its high side to this side of the block: it keeps 1, 2, 3 and 4 cubes from its foot up. */
    public static long carved(Direction high) {
        long gone = 0;
        for (int u = 0; u < 4; u++) {
            int far = high.getAxisDirection() == Direction.AxisDirection.POSITIVE ? 3 - u : u; // (cubes from the high side)
            for (int w = 0; w < 4; w++) {
                for (int y = 4 - far; y < 4; y++) {
                    gone |= high.getAxis() == Direction.Axis.X ? CubeMask.bit(u, y, w) : CubeMask.bit(w, y, u);
                }
            }
        }
        return gone;
    }

    /** One upright strip of wall, a cell wide and the room's height: where it stands, and which side of it is open. */
    private record Strip(int x, int z, int openX, int openZ) {
        /** The cube {@code across} (0 to 3), {@code up} (0 to 7) and {@code in} (0: at the room): its place in the block. */
        int[] cube(int across, int up, int in) {
            int cx = openX > 0 ? 3 - in : openX < 0 ? in : across, cz = openZ > 0 ? 3 - in : openZ < 0 ? in : across;
            return new int[] {cx, up & 3, cz};
        }
    }

    /** The room's walls in a row, as one goes along them: left side, back, right side. The front has none: the window stands there. */
    private static List<Strip> strips() {
        List<Strip> all = new ArrayList<>();
        for (int z = Z1; z >= Z0; z--) {
            all.add(new Strip(X0 - 1, z, 1, 0));
        }
        for (int x = X0; x <= X1; x++) {
            all.add(new Strip(x, Z0 - 1, 0, 1));
        }
        for (int z = Z0; z <= Z1; z++) {
            all.add(new Strip(X1 + 1, z, -1, 0));
        }
        return all;
    }

    private int stage(Strip strip) {
        return columnStage(strip.x + strip.openX, strip.z + strip.openZ);
    }

    /** The way in is no wall. */
    private static boolean isHole(Strip strip) {
        return strip.openX != 0 && strip.z == Z0;
    }

    /** Whether a niche may lie here: not in a hole, nor beside one. */
    private static boolean mayHollow(Strip strip) {
        return strip.openX != 0 ? strip.z != Z0 : strip.x != X0 && strip.x != X1;
    }

    /** The cubes bitten out of the walls, by block: [0] the niches, [1] the ragged edges. Never more than a block's side can spare. */
    private List<Map<BlockPos, Long>> bites() {
        Map<BlockPos, Long> niches = new LinkedHashMap<>(), edges = new LinkedHashMap<>();
        Map<BlockPos, Integer> gone = new HashMap<>();
        List<Strip> strips = strips();
        RandomSource random = RandomSource.create(mix(seed, 11));
        // the niches: one for each part of the wall that is there from the start, the rest where the dice fall
        List<int[]> middles = new ArrayList<>(); // {number along the walls in cubes, height}
        int most = 3 + random.nextInt(3);
        int[][] places = {{leftFirst ? 1 : 8, 0}, {4, 5}, {leftFirst ? 8 : 1, 0}, {leftFirst ? 0 : 9, 0}, {leftFirst ? 9 : 0, 0}};
        for (int n = 0; n < most; n++) {
            int strip = n == 1 ? places[1][random.nextInt(2)] : places[n][0];
            middles.add(new int[] {strip * 4 + 1 + random.nextInt(3), 1 + random.nextInt(4), 2 + random.nextInt(2)});
        }
        for (int[] m : middles) {
            double wide = 1.3 + 1.1 * random.nextDouble(), high = 1.2 + 0.9 * random.nextDouble(), lean = (random.nextDouble() - 0.5) * 0.8;
            // from its middle outward, so that what a block's side can spare goes to the heart of it
            List<int[]> squares = new ArrayList<>();
            for (int a = m[0] - 4; a <= m[0] + 4; a++) {
                for (int up = 0; up < 8; up++) {
                    squares.add(new int[] {a, up});
                }
            }
            Map<Integer, Double> far = new HashMap<>();
            for (int[] s : squares) {
                double u = (s[0] - m[0] - lean * (s[1] - m[1])) / wide, v = (s[1] - m[1]) / high;
                far.put(s[0] * 8 + s[1], u * u + v * v + (random.nextDouble() - 0.5) * 0.7);
            }
            squares.sort(Comparator.comparingDouble(s -> far.get(s[0] * 8 + s[1])));
            for (int[] s : squares) {
                double d = far.get(s[0] * 8 + s[1]);
                int at = Math.floorDiv(s[0], 4);
                if (d > 1.0 || at < 0 || at >= strips.size() || !mayHollow(strips.get(at)) || strips.get(at).openX != strips.get(Math.floorDiv(m[0], 4)).openX) {
                    continue;
                }
                bite(niches, gone, strips.get(at), s[0] & 3, s[1], d < 0.55 ? 2 : 1);
            }
        }
        // the ragged edges: a cube here and there, most of them right under the roof
        for (Strip strip : strips) {
            if (isHole(strip)) {
                continue;
            }
            for (int across = 0; across < 4; across++) {
                for (int up = 7; up >= 3; up--) {
                    double much = up == 7 ? 0.5 : up == 6 ? 0.28 : 0.07;
                    if (random.nextDouble() < much) {
                        int[] c = strip.cube(across, up, 0);
                        BlockPos block = cell(strip.x, FLOOR + (up >> 2), strip.z);
                        if ((niches.getOrDefault(block, 0L) & bit(c[0], c[1], c[2])) == 0) {
                            bite(edges, gone, strip, across, up, 1);
                        }
                    }
                }
            }
        }
        // and along the slopes, high on both sides
        for (int hole = LEFT; hole <= RIGHT; hole++) {
            for (int n = 0; n < ramps(hole) - 1; n++) {
                int x = hole == LEFT ? X0 - 1 - n : X1 + 1 + n;
                for (int side = -1; side <= 1; side += 2) {
                    Strip strip = new Strip(x, Z0 + side, 0, -side);
                    if (side > 0 && n < 1) {
                        continue; // (that wall is the room's side wall too)
                    }
                    for (int across = 0; across < 4; across++) {
                        for (int up = 2; up < 4; up++) {
                            if (random.nextDouble() < (up == 3 ? 0.4 : 0.15)) {
                                int[] c = strip.cube(across, up, 0);
                                BlockPos block = cell(x, FLOOR + n + 1, Z0 + side);
                                if (gone.getOrDefault(block, 0) < 3) {
                                    gone.merge(block, 1, Integer::sum);
                                    edges.merge(block, bit(c[0], c[1], c[2]), (p, q) -> p | q);
                                }
                            }
                        }
                    }
                }
            }
        }
        return List.of(niches, edges);
    }

    private void bite(Map<BlockPos, Long> into, Map<BlockPos, Integer> gone, Strip strip, int across, int up, int deep) {
        BlockPos block = cell(strip.x, FLOOR + (up >> 2), strip.z);
        if (gone.getOrDefault(block, 0) >= MOST_BITTEN) {
            return;
        }
        gone.merge(block, 1, Integer::sum);
        for (int in = 0; in < deep; in++) {
            int[] c = strip.cube(across, up, in);
            into.merge(block, bit(c[0], c[1], c[2]), (p, q) -> p | q);
        }
    }

    // ---------------------------------------------------------------- what to dig

    /** Everything, all stages, in the order it is dug. */
    public List<Job> jobs() {
        List<Map<BlockPos, Long>> bites = bites();
        Map<BlockPos, Long> niches = bites.get(0), edges = new LinkedHashMap<>(bites.get(1));
        List<Job> jobs = new ArrayList<>();
        int first = firstHole(), second = 1 - first;
        for (int stage = 0; stage < ANTS.length; stage++) {
            if (stage == 0) {
                slope(jobs, 0, first, edges);
            }
            // the room, from the way in on: each column has a dug one beside it
            int inward = first == LEFT ? 1 : -1, start = first == LEFT ? X0 : X1;
            for (int i = 0; i < X1 - X0 + 1; i++) {
                int x = start + i * inward;
                for (int z = Z0; z <= Z1; z++) {
                    if (columnStage(x, z) == stage) {
                        // (she digs away from the hole in the back row, and towards the front in the others)
                        Direction from = z == Z0 ? outward(first) : front.getOpposite();
                        jobs.add(room(stage, x, z, from, edges));
                    }
                }
            }
            if (stage == 1) {
                slope(jobs, 1, second, edges);
            }
            for (Strip strip : strips()) {
                if (!isHole(strip) && stage(strip) == stage) {
                    List<Part> parts = new ArrayList<>();
                    for (int y = FLOOR; y <= UPPER; y++) {
                        BlockPos block = cell(strip.x, y, strip.z);
                        long cubes = niches.getOrDefault(block, 0L);
                        if (cubes != 0) {
                            parts.add(new Part(block, cubes));
                        }
                    }
                    if (!parts.isEmpty()) {
                        Direction from = strip.openX > 0 ? right() : strip.openX < 0 ? right().getOpposite() : front;
                        jobs.add(new Job(stage, Kind.BITES, List.copyOf(parts), List.of(), from, null));
                    }
                }
            }
        }
        return List.copyOf(jobs);
    }

    private void slope(List<Job> jobs, int stage, int hole, Map<BlockPos, Long> edges) {
        Direction out = outward(hole);
        for (int n = ramps(hole) - 1; n >= 0; n--) {
            BlockPos ramp = ramp(hole, n), over = ramp.above();
            List<Part> parts = new ArrayList<>(List.of(new Part(ramp, carved(out)), new Part(over, CubeMask.FULL)));
            List<Part> crumbs = new ArrayList<>();
            for (int side = -1; side <= 1; side += 2) {
                take(crumbs, edges, over.relative(front, side));
            }
            jobs.add(new Job(stage, Kind.RAMP, List.copyOf(parts), List.copyOf(crumbs), out, out));
        }
    }

    private Job room(int stage, int x, int z, Direction from, Map<BlockPos, Long> edges) {
        List<Part> parts = List.of(new Part(cell(x, FLOOR, z), CubeMask.FULL), new Part(cell(x, UPPER, z), ~vault(x, z)));
        List<Part> crumbs = new ArrayList<>();
        for (int y = FLOOR; y <= UPPER; y++) {
            for (Direction side : Direction.Plane.HORIZONTAL) {
                BlockPos block = cell(x, y, z).relative(side);
                int[] at = local(block);
                if (columnStage(at[0], at[2]) < 0) {
                    take(crumbs, edges, block);
                }
            }
        }
        return new Job(stage, Kind.ROOM, parts, List.copyOf(crumbs), from, null);
    }

    /**
     * The soil they leave under the roof all round the room: no straight edge between wall and roof, the corners rounded, as
     * a room is that was bitten out and not cut. Hardly any at the front, where one looks in and the curtain hangs. Nothing over the holes' own row at the sides, where they walk in.
     */
    private long vault(int x, int z) {
        BlockPos block = cell(x, UPPER, z);
        boolean way = z == Z0 && (x == X0 || x == X1);
        long stays = 0;
        for (int c = 0; c < 64; c++) {
            Vec3 at = local(new Vec3(block.getX() + CubeMask.x(c) / 4.0 + 0.125, block.getY() + CubeMask.y(c) / 4.0 + 0.125, block.getZ() + CubeMask.z(c) / 4.0 + 0.125));
            int down = (int) Math.floor((2.0 - at.y) * 4), side = (int) Math.floor((2.0 - Math.abs(at.x)) * 4), back = (int) Math.floor((at.z + 1.5) * 4),
                    ahead = (int) Math.floor((1.5 - at.z) * 4);
            if (!way && side + down < sag(at.z * 1.3, at.x < 0 ? 1 : 2) || back + down < sag(at.x * 1.3, 3) || ahead + down < sag(at.x * 1.3, 4) * 0.35
                    || !way && Math.min(back, ahead) + side + down / 2 < sag(at.x < 0 ? 0.3 : 0.7, at.z < 0 ? 5 : 6) + 1) {
                stays |= 1L << c;
            }
        }
        return stays;
    }

    /** How many cubes deep the soil hangs along one edge of the roof, 0 to 3, slowly changing on the way along it. */
    private double sag(double along, int edge) {
        int at = (int) Math.floor(along);
        double u = along - at;
        u = u * u * (3 - 2 * u);
        double a = RandomSource.create(seed * 31 + edge * 7919L + at * 104729L).nextDouble(), b = RandomSource.create(seed * 31 + edge * 7919L + (at + 1) * 104729L).nextDouble();
        return 3.4 * (a * (1 - u) + b * u) - 0.2;
    }

    private static void take(List<Part> into, Map<BlockPos, Long> edges, BlockPos block) {
        Long cubes = edges.remove(block);
        if (cubes != null) {
            into.add(new Part(block, cubes));
        }
    }

    /** Every block some cube of which goes, with all of its cubes that go: what the place must be made of soil for. */
    public Map<BlockPos, Long> dug() {
        Map<BlockPos, Long> all = new LinkedHashMap<>();
        for (Job job : jobs()) {
            for (Part part : job.parts()) {
                all.merge(part.block(), part.cubes(), (a, b) -> a | b);
            }
            for (Part part : job.edges()) {
                all.merge(part.block(), part.cubes(), (a, b) -> a | b);
            }
        }
        return all;
    }

    // ---------------------------------------------------------------- saving

    public CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        tag.putLong("Ground", ground.asLong());
        tag.putInt("Front", front.get2DDataValue());
        tag.putLong("Seed", seed);
        tag.putBoolean("LeftFirst", leftFirst);
        tag.putInt("RampLeft", rampLeft);
        tag.putInt("RampRight", rampRight);
        tag.putLong("Wait", waitPlace.asLong());
        return tag;
    }

    /** Never throws: something that is no plan gives none. */
    public static Optional<DriverPlan> load(CompoundTag tag) {
        if (!tag.contains("Ground") || !tag.contains("Front") || !tag.contains("Wait")) {
            return Optional.empty();
        }
        return Optional.of(new DriverPlan(BlockPos.of(tag.getLong("Ground")), Direction.from2DDataValue(tag.getInt("Front")), tag.getLong("Seed"),
                tag.getBoolean("LeftFirst"), tag.getInt("RampLeft"), tag.getInt("RampRight"), BlockPos.of(tag.getLong("Wait"))));
    }
}
