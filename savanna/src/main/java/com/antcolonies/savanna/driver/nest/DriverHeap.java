package com.antcolonies.savanna.driver.nest;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;

import com.antcolonies.colony.LandReady;
import com.antcolonies.cubes.CubeMask;
import com.antcolonies.cubes.CutSoilBlock;
import com.antcolonies.cubes.CutSoils;
import com.antcolonies.nav.AntPathFinder;
import com.antcolonies.nav.LevelCellMap;
import com.antcolonies.nav.Route;

import org.jetbrains.annotations.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

/**
 * The soil the driver ants carry out, in a low lumpy ring round the foot of their tree: the very cubes that were dug, of
 * the very soil. Each load is poured: a cube rolls down until none beside it lies lower by more than one. The ways in, the
 * ground before them, the queen's waiting place and the front of the tree stay free.
 *
 * <p>What lies there is read from the ground each time, so a player who digs some of it away leaves a dent that fills again.
 * Only where the heap may lie, and how high the ground was there, is remembered ({@link #bases}).
 */
final class DriverHeap {
    /** How high it may get in a column (cubes), and how far from the trunk's middle it lies (blocks). */
    private static final int HIGHEST = 5;
    private static final double INNER = 1.9, CREST = 4.0, OUTER = 8.4;

    private final DriverPlan plan;
    /** The lowest open cell of each block column the heap may lie on. */
    private final List<BlockPos> bases = new ArrayList<>();
    private final Map<Long, BlockPos> byColumn = new HashMap<>();
    /** How high each column of cubes may get: the heap runs out thin towards every free way, it never ends in a wall. */
    private final Map<Long, Double> limits = new HashMap<>();
    /** So many cubes higher everywhere, once it was full: soil always finds a place. */
    private int higher;
    private static final int HIGHER_MOST = 8 - HIGHEST;
    /** What each column should bear and how much fits on it, kept in the order of {@link #bases}: a whole nest's soil asks for them some 300 times over. */
    private double[] weights;
    private int[] rooms;
    private int roomsAt = -1;

    DriverHeap(DriverPlan plan, Collection<BlockPos> bases) {
        this.plan = plan;
        for (BlockPos base : bases) {
            this.bases.add(base.immutable());
            byColumn.put(column(base.getX(), base.getZ()), base.immutable());
        }
    }

    /** Looks where a heap can lie round this nest. */
    static DriverHeap round(ServerLevel level, DriverPlan plan) {
        List<BlockPos> bases = new ArrayList<>();
        Set<Long> way = queensWay(level, plan);
        Set<BlockPos> dug = new HashSet<>(plan.dug().keySet());     // (nothing on the slopes, however the land lies)
        for (int hole = DriverPlan.LEFT; hole <= DriverPlan.RIGHT; hole++) {
            for (int n = 0; n <= plan.ramps(hole); n++) {
                dug.add(plan.ramp(hole, n).above(2));
            }
        }
        int far = (int) Math.ceil(OUTER) + 1;
        for (int x = -far; x <= far; x++) {
            for (int z = -far; z <= far; z++) {
                if (weight(plan, x, z) <= 0.0) {
                    continue;
                }
                BlockPos at = plan.cell(x, 0, z);
                if (way.contains(column(at.getX(), at.getZ()))) {
                    continue;
                }
                for (int y = 3; y >= -3; y--) {
                    BlockPos cell = at.above(y), under = cell.below();
                    if (!LandReady.at(level, cell) || !DriverSite.isFree(level, cell)) {
                        break;
                    }
                    BlockState ground = level.getBlockState(under);
                    if (ground.isCollisionShapeFullBlock(level, under)) {
                        if (DriverSite.isLand(ground) && takesSoil(level.getBlockState(cell)) && !dug.contains(cell) && !dug.contains(cell.above())) {
                            bases.add(cell);
                        }
                        break;
                    }
                }
            }
        }
        return new DriverHeap(plan, bases);
    }

    /** The block columns she walks over from her waiting place to the first hole, and those beside: she climbs over no loose soil. */
    private static Set<Long> queensWay(ServerLevel level, DriverPlan plan) {
        Set<Long> way = new HashSet<>();
        Route route = AntPathFinder.find(new LevelCellMap(level), plan.waitPlace(), plan.mouth(plan.firstHole()), 3000);
        if (route != null) {
            for (BlockPos cell : route.cells()) {
                way.add(column(cell.getX(), cell.getZ()));
                for (Direction side : Direction.Plane.HORIZONTAL) {
                    way.add(column(cell.getX() + side.getStepX(), cell.getZ() + side.getStepZ()));
                }
            }
        }
        return way;
    }

    List<BlockPos> bases() {
        return Collections.unmodifiableList(bases);
    }

    /** How much of the heap belongs on this block column of the nest, 0 to about 1.3; 0: none may lie there. */
    private static double weight(DriverPlan plan, int x, int z) {
        double r = Math.hypot(x, z);                    // (the trunk stands over x 0, z 0, its middle within a block of it)
        if (r < INNER || r > OUTER) {
            return 0.0;
        }
        int[] waits = plan.local(plan.waitPlace());      // (she stands there, and walks from there round the tree)
        if (Math.abs(x - waits[0]) <= 2 && Math.abs(z - waits[2]) <= 2) {
            return 0.0;
        }
        // before the trunk: the queen's place, the way to it, and where they set out to hunt
        if (z >= 1 && x >= -3 && x <= 2) {
            return 0.0;
        }
        for (int hole = DriverPlan.LEFT; hole <= DriverPlan.RIGHT; hole++) {
            int out = hole == DriverPlan.LEFT ? DriverPlan.X0 - 1 - x : x - DriverPlan.X1 - 1; // blocks from the room outward
            int top = plan.ramps(hole);
            // the open trench, the ground before the mouth, and there a way round to the front too
            if (z == DriverPlan.Z0 && out >= top - 3 && out <= top + 3 || out >= top && out <= top + 3 && z >= DriverPlan.Z0 - 1) {
                return 0.0;
            }
        }
        double ring = r < CREST ? (r - INNER + 0.5) / (CREST - INNER + 0.5) : 1.0 - (r - CREST) / (OUTER - CREST);
        double lump = noise(plan.seed(), x * 0.55, z * 0.55);
        return Math.max(0.0, ring * (0.35 + 1.1 * lump));
    }

    /** Smooth noise, 0 to 1. */
    private static double noise(long seed, double x, double z) {
        int x0 = (int) Math.floor(x), z0 = (int) Math.floor(z);
        double u = x - x0, v = z - z0;
        u = u * u * (3 - 2 * u);
        v = v * v * (3 - 2 * v);
        return (dice(seed, x0, z0) * (1 - u) + dice(seed, x0 + 1, z0) * u) * (1 - v)
                + (dice(seed, x0, z0 + 1) * (1 - u) + dice(seed, x0 + 1, z0 + 1) * u) * v;
    }

    private static double dice(long seed, int x, int z) {
        return RandomSource.create(seed * 31 + x * 341873128712L + z * 132897987541L).nextDouble();
    }

    private static long column(int x, int z) {
        return (long) x << 32 | z & 0xffffffffL;
    }

    /** Whether this block belongs to the heap's ground. */
    boolean covers(BlockPos pos) {
        BlockPos base = byColumn.get(column(pos.getX(), pos.getZ()));
        return base != null && pos.getY() >= base.getY() && pos.getY() <= base.getY() + 1;
    }

    /** How many cubes lie on a block column. */
    private int cubesOn(ServerLevel level, BlockPos base) {
        return CubeMask.count(soilAt(level, base)) + CubeMask.count(soilAt(level, base.above()));
    }

    /** Only soil counts as heap: a block somebody set there makes the place full. */
    private static long soilAt(ServerLevel level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        return state.getBlock() instanceof CutSoilBlock ? CutSoils.remaining(level, pos) : takesSoil(state) ? CubeMask.EMPTY : CubeMask.FULL;
    }

    /** Air, or a plant that gives way: soil can lie there. A flower, a twig or a torch stays, and the heap goes round it. */
    private static boolean takesSoil(BlockState state) {
        return state.isAir() || state.canBeReplaced() && state.getFluidState().isEmpty();
    }

    /**
     * Where the next load belongs: the block column that is lowest for what it should bear, the nearer to {@code from} the
     * sooner. Null when nothing more fits (or nowhere {@code may} be used).
     */
    @Nullable
    BlockPos next(ServerLevel level, BlockPos from, Predicate<BlockPos> may) {
        BlockPos at = lowest(level, from, may);
        while (at == null && higher < HIGHER_MOST && lowest(level, from, b -> true) == null) {
            higher++;
            at = lowest(level, from, may);
        }
        return at;
    }

    @Nullable
    private BlockPos lowest(ServerLevel level, BlockPos from, Predicate<BlockPos> may) {
        if (weights == null) {
            weights = bases.stream().map(plan::local).mapToDouble(at -> weight(plan, at[0], at[2])).toArray();
        }
        if (roomsAt != higher) {
            rooms = bases.stream().mapToInt(this::room).toArray();
            roomsAt = higher;
        }
        BlockPos best = null;
        double least = Double.MAX_VALUE;
        for (int i = 0; i < bases.size(); i++) {
            BlockPos base = bases.get(i);
            if (!LandReady.at(level, base) || !may.test(base) || !DriverSite.isLand(level.getBlockState(base.below()))) { // (a path laid there since)
                continue;
            }
            int there = cubesOn(level, base);
            if (there >= rooms[i] - 6) {
                continue;
            }
            double score = (there + 8) / (16.0 * weights[i] + 1.0) + Math.sqrt(base.distSqr(from)) * 0.22;
            if (score < least) {
                least = score;
                best = base;
            }
        }
        return best;
    }

    /** How many cubes it holds without growing higher. */
    int holds() {
        return bases.stream().mapToInt(this::room).sum();
    }

    /** A heap on level open ground, on paper. */
    static DriverHeap onPaper(DriverPlan plan) {
        List<BlockPos> bases = new ArrayList<>();
        for (int x = -10; x <= 10; x++) {
            for (int z = -10; z <= 10; z++) {
                if (weight(plan, x, z) > 0.0) {
                    bases.add(plan.cell(x, 0, z));
                }
            }
        }
        return new DriverHeap(plan, bases);
    }

    /** How many cubes fit on a block column. */
    private int room(BlockPos base) {
        int all = 0;
        for (int c = 0; c < 16; c++) {
            all += limit(base.getX() * 4 + (c & 3), base.getZ() * 4 + (c >> 2));
        }
        return all;
    }

    private int limit(int cx, int cz) {
        double slope = limits.computeIfAbsent((long) cx << 32 | cz & 0xffffffffL, k -> {
            double near = 9.0;
            for (int bx = (cx >> 2) - 2; bx <= (cx >> 2) + 2; bx++) {
                for (int bz = (cz >> 2) - 2; bz <= (cz >> 2) + 2; bz++) {
                    int[] at = plan.local(new BlockPos(bx, plan.ground().getY(), bz));
                    if (!byColumn.containsKey(column(bx, bz)) && Math.hypot(at[0], at[2]) >= INNER) { // (it may lean on the trunk)
                        near = Math.min(near, Math.hypot(Math.max(0, Math.max(bx * 4 - cx, cx - bx * 4 - 3)), Math.max(0, Math.max(bz * 4 - cz, cz - bz * 4 - 3))));
                    }
                }
            }
            double lump = noise(plan.seed() + 7, cx * 0.4, cz * 0.4);
            return near * 0.9 + lump * 2.6 - 0.4;
        });
        return Mth.clamp((int) Math.floor(slope), 0, HIGHEST) + (slope >= 1.0 ? higher : 0);
    }

    /** Cells beside a column of the heap where a carrier can stand and let go: free, on whole ground. */
    List<BlockPos> stands(ServerLevel level, BlockPos base) {
        List<BlockPos> stands = new ArrayList<>();
        for (Direction side : Direction.Plane.HORIZONTAL) {
            for (int y = 1; y >= -1; y--) {
                BlockPos at = base.relative(side).above(y);
                if (DriverSite.isFree(level, at) && level.getBlockState(at.below()).isFaceSturdy(level, at.below(), Direction.UP)
                        && !DriverSite.isWood(level.getBlockState(at.below()))) {
                    stands.add(at);
                    break;
                }
            }
        }
        return stands;
    }

    /** Pours cubes out over a block column (beside {@code towards}, if given). How many found a place. */
    int pour(ServerLevel level, BlockPos base, @Nullable net.minecraft.world.phys.Vec3 towards, BlockState soil, int cubes, RandomSource random) {
        Map<Long, Integer> heights = new HashMap<>();
        int laid = 0;
        for (int n = 0; n < cubes; n++) {
            int cx = base.getX() * 4 + random.nextInt(4), cz = base.getZ() * 4 + random.nextInt(4);
            if (towards != null) { // (not thrown over the whole block: most of it lies where she let go)
                cx = (cx + net.minecraft.util.Mth.clamp((int) Math.floor(towards.x * 4), base.getX() * 4, base.getX() * 4 + 3)) >> 1;
                cz = (cz + net.minecraft.util.Mth.clamp((int) Math.floor(towards.z * 4), base.getZ() * 4, base.getZ() * 4 + 3)) >> 1;
            }
            for (int rolls = 0; rolls < 16; rolls++) {
                int here = height(level, heights, cx, cz), low = here, lx = cx, lz = cz, turn = random.nextInt(4);
                for (int s = 0; s < 4; s++) {
                    Direction d = Direction.from2DDataValue(s + turn);
                    int there = height(level, heights, cx + d.getStepX(), cz + d.getStepZ());
                    if (there < low - (low == here ? 1 : 0)) {
                        low = there;
                        lx = cx + d.getStepX();
                        lz = cz + d.getStepZ();
                    }
                }
                if (lx == cx && lz == cz) {
                    break;
                }
                cx = lx;
                cz = lz;
            }
            BlockPos on = byColumn.get(column(cx >> 2, cz >> 2));
            int y = height(level, heights, cx, cz) - on.getY() * 4;
            if (y >= limit(cx, cz)) {
                continue;
            }
            BlockPos block = on.above(y >> 2);
            if (standsIn(level, block, cx, cz, y & 3)) {
                continue;
            }
            if (CutSoils.lay(level, block, soil, CubeMask.bit(cx & 3, y & 3, cz & 3)) != 0) {
                heights.merge((long) cx << 32 | cz & 0xffffffffL, 1, Integer::sum);
                laid++;
            }
        }
        return laid;
    }

    /** Somebody stands just there (never bury an ant, nor a player's feet). */
    private static boolean standsIn(ServerLevel level, BlockPos block, int cx, int cz, int y) {
        AABB cube = new AABB(cx / 4.0, block.getY() + y / 4.0, cz / 4.0, cx / 4.0 + 0.25, block.getY() + y / 4.0 + 0.25, cz / 4.0 + 0.25);
        return !level.getEntitiesOfClass(LivingEntity.class, cube).isEmpty();
    }

    /** The height of the ground at a column of cubes, in cubes; out of the heap's ground nothing ever rolls. */
    private int height(ServerLevel level, Map<Long, Integer> known, int cx, int cz) {
        return known.computeIfAbsent((long) cx << 32 | cz & 0xffffffffL, k -> {
            BlockPos base = byColumn.get(column(cx >> 2, cz >> 2));
            if (base == null) {
                return Integer.MAX_VALUE;
            }
            long low = soilAt(level, base), high = soilAt(level, base.above());
            int top = 0;
            for (int y = 0; y < 4; y++) {
                top = CubeMask.has(low, cx & 3, y, cz & 3) ? y + 1 : top;
            }
            for (int y = 0; y < 4; y++) {
                top = CubeMask.has(high, cx & 3, y, cz & 3) ? y + 5 : top;
            }
            return base.getY() * 4 + top;
        });
    }

    /** All the soil of so many cubes at once, a load at a time, as the ants would have laid it. What found no place comes back. */
    int pourAll(ServerLevel level, BlockPos from, BlockState soil, int cubes, RandomSource random) {
        Set<BlockPos> full = new HashSet<>();
        while (cubes > 0) {
            BlockPos base = next(level, from, b -> !full.contains(b));
            if (base == null) {
                if (higher >= HIGHER_MOST) {
                    return cubes;
                }
                higher++;       // (no place left as high as it is: all of it may grow a cube)
                full.clear();
                continue;
            }
            int load = Math.min(8, cubes), laid = pour(level, base, null, soil, load, random);
            if (laid == 0) {
                full.add(base);
            }
            cubes -= laid;
        }
        return 0;
    }
}
