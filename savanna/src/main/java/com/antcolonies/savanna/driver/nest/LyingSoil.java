package com.antcolonies.savanna.driver.nest;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;

import com.antcolonies.cubes.CubeMask;
import com.antcolonies.cubes.CutSoilBlock;
import com.antcolonies.cubes.CutSoils;

import it.unimi.dsi.fastutil.ints.IntArrayList;
import it.unimi.dsi.fastutil.ints.IntOpenHashSet;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;

import org.jetbrains.annotations.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * The loose soil of one digger as it lies about: little blocks of 2 pixels, square to the ground's own pixels, eight for every
 * cube she dug. They lie along the wall on her own side and behind her, in low uneven steps, and stay where they are: she digs
 * on and leaves them. Only what loses its hold drops straight down. Nothing of it is solid.
 *
 * <p>Sums only: the server keeps it and says where each comes to lie; the way there is each player's game's ({@link SwipeBits}).
 * All places are told in steps of 2 pixels (an eighth of a block).
 */
final class LyingSoil {
    /** More of them than this are not shown (they count all the same); no stack gets higher; nothing lies farther behind her. */
    private static final int MOST = 400, HIGHEST = 9, FAR = 26;
    /** So far to each side of her half's outer edge it may lie: outwards where there is no wall, inwards. */
    private static final int OUT = 5, IN = 5;

    /** Whether the ground fills this place (steps of 2 pixels, of the world). */
    interface Ground {
        boolean full(int x, int y, int z);

        static Ground of(Level level) {
            return new Blocks(level);
        }
    }

    /** The land as it is now: every block it is asked for is looked at once. */
    private static final class Blocks implements Ground {
        private static final long[] NOTHING = new long[8], ALL = {-1, -1, -1, -1, -1, -1, -1, -1};
        private final Level level;
        private final Long2ObjectOpenHashMap<long[]> known = new Long2ObjectOpenHashMap<>();
        private long last = Long.MIN_VALUE;
        private long[] there = NOTHING;

        Blocks(Level level) {
            this.level = level;
        }

        @Override
        public boolean full(int x, int y, int z) {
            long at = BlockPos.asLong(x >> 3, y >> 3, z >> 3);
            if (at != last) {
                last = at;
                there = known.computeIfAbsent(at, a -> look(BlockPos.of(a)));
            }
            return (there[y & 7] >> ((z & 7) << 3 | x & 7) & 1) != 0;
        }

        /** Layer by layer, a bit for each place. */
        private long[] look(BlockPos at) {
            BlockState state = level.getBlockState(at);
            if (state.isAir()) {
                return NOTHING;
            }
            boolean cut = state.getBlock() instanceof CutSoilBlock;
            if (!cut && state.isCollisionShapeFullBlock(level, at)) {
                return ALL;
            }
            long cubes = cut ? CutSoils.remaining(level, at) : 0;
            VoxelShape shape = cut ? null : state.getCollisionShape(level, at);
            long[] all = new long[8];
            for (int i = 0; i < 64; i++) {
                int x = i & 7, z = i >> 3;
                // (a slope's top rises from step to step; its shape is asked by z, then by x)
                double top = cut ? 0 : shape.max(Direction.Axis.Y, (z + 0.5) / 8, (x + 0.5) / 8);
                for (int y = 0; y < 8; y++) {
                    if (cut ? (cubes & CubeMask.bit(x >> 1, y >> 1, z >> 1)) != 0 : top >= (y + 0.5) / 8) {
                        all[y] |= 1L << i;
                    }
                }
            }
            return all;
        }
    }

    /**
     * Where one digs, for her soil to find its place.
     *
     * @param block the block she digs at
     * @param half  0: its left half as she faces it, 1: the right one
     * @param stand where her middle is, on the floor
     * @param back  so far behind that the nearest of it lies (steps)
     * @param ramp  the block becomes a slope: none on it, nor close before it
     * @param shut  where none may lie (the queen's place)
     */
    record Lane(BlockPos block, Direction ahead, int half, Vec3 stand, float back, boolean ramp, Predicate<Vec3> shut) {
        /** How far behind her middle (steps). */
        double behind(double x, double z) {
            return -((x - stand.x) * ahead.getStepX() + (z - stand.z) * ahead.getStepZ()) * 8;
        }

        /** Which column it is from the outer edge of her half, 0: along her wall, below 0: beyond that. */
        int column(double x, double z) {
            Direction right = ahead.getClockWise();
            int c = Mth.floor(((x - block.getX() - 0.5) * right.getStepX() + (z - block.getZ() - 0.5) * right.getStepZ() + 0.5) * 8);
            return half == 0 ? c : 7 - c;
        }

        /** How far before the block's near side (steps; below 0: in it). */
        double before(double x, double z) {
            return -((x - block.getX() - 0.5) * ahead.getStepX() + (z - block.getZ() - 0.5) * ahead.getStepZ()) * 8 - 4;
        }
    }

    /** One column of 2 by 2 pixels where some may lie: its place, its floor, how much lies there, what it costs to go there. */
    private static final class Column {
        final int x, z, floor;
        final double cost;
        final int steep;
        int thick;
        final List<Column> beside = new ArrayList<>(4);

        Column(int x, int z, int floor, double cost, int steep) {
            this.x = x;
            this.z = z;
            this.floor = floor;
            this.cost = cost;
            this.steep = steep;
        }

        double now() {
            int low = Integer.MAX_VALUE;
            for (Column by : beside) {
                low = Math.min(low, by.floor + by.thick);
            }
            return thick + 2.0 * Math.max(0, thick - 4) + cost + (low == Integer.MAX_VALUE ? 0 : 2.5 * Math.max(0, floor + thick + 1 - low - steep));
        }
    }

    private BlockPos base = BlockPos.ZERO;
    /** Each place from the base, one number ({@link #at}), in the order they came. */
    private final IntArrayList lies = new IntArrayList();
    /** So many of the last ones came last: they may be on their way still, and are taken off last. */
    private int fresh;
    /** Goes up whenever something lies otherwise than before. */
    private int version;
    /** Somebody scoops here: what goes, goes from there. Null: from the top, where most lies. */
    @Nullable
    private Vec3 scoop;

    void takeFrom(@Nullable Vec3 there) {
        scoop = there;
    }

    BlockPos base() {
        return base;
    }

    int version() {
        return version;
    }

    int[] all() {
        return lies.toIntArray();
    }

    private static int at(int x, int y, int z) {
        return x + 128 | y + 128 << 8 | z + 128 << 16;
    }

    static int x(int at) {
        return (at & 255) - 128;
    }

    static int y(int at) {
        return (at >> 8 & 255) - 128;
    }

    static int z(int at) {
        return (at >> 16 & 255) - 128;
    }

    /** The one beside it, on that side. */
    static int beside(int at, Direction side) {
        return at + side.getStepX() + side.getStepY() * 256 + side.getStepZ() * 65536;
    }

    /** The middle of a place in the world. */
    static Vec3 middle(BlockPos base, int at) {
        return new Vec3(base.getX() + (x(at) + 0.5) / 8, base.getY() + (y(at) + 0.5) / 8, base.getZ() + (z(at) + 0.5) / 8);
    }

    /**
     * Makes it as much as {@code cubes} are: what has lost its hold drops, what is too much goes from the top, what is missing
     * comes to lie. The places of those that came, each after the one it lies on; fewer than asked for if there is no room.
     */
    int[] fit(Ground ground, Lane lane, Iterable<LyingSoil> everybodys, int cubes) {
        if (lies.isEmpty()) {
            base = BlockPos.containing(lane.stand());
        }
        IntOpenHashSet taken = new IntOpenHashSet();
        for (LyingSoil other : everybodys) {
            if (other != this) {
                other.lies.forEach(e -> {
                    int x = x(e) + (other.base.getX() - base.getX()) * 8, y = y(e) + (other.base.getY() - base.getY()) * 8, z = z(e) + (other.base.getZ() - base.getZ()) * 8;
                    if (Math.max(Math.abs(x), Math.max(Math.abs(y), Math.abs(z))) < 128) {
                        taken.add(at(x, y, z));
                    }
                });
            }
        }
        int[] before = all();
        drops(ground, taken);
        int want = Math.min(cubes * 8, MOST);
        while (lies.size() > want) {
            taken.remove(takesOne(lane, taken));
        }
        int[] came = lies.size() < want ? comes(ground, lane, taken, want - lies.size()) : new int[0];
        fresh = came.length > 0 ? came.length : Math.min(fresh, lies.size());
        version += java.util.Arrays.equals(before, all()) ? 0 : 1;
        return came;
    }

    /** What has nothing under it any more drops straight down; what stands in the ground now, or has no floor near, is gone from here. */
    private void drops(Ground ground, IntOpenHashSet taken) {
        int bx = base.getX() * 8, by = base.getY() * 8, bz = base.getZ() * 8;
        List<Integer> order = new ArrayList<>();
        for (int i = 0; i < lies.size(); i++) {
            order.add(i);
        }
        order.sort(Comparator.comparingInt(i -> y(lies.getInt(i))));
        IntArrayList gone = new IntArrayList();
        for (int i : order) {
            int e = lies.getInt(i), x = x(e), y = y(e), z = z(e), fell = 0;
            boolean held = !ground.full(bx + x, by + y, bz + z);
            while (held && !ground.full(bx + x, by + y - 1, bz + z) && !taken.contains(at(x, y - 1, z))) {
                y--;
                held = ++fell < 16 && y > -127;
            }
            if (held && taken.add(at(x, y, z))) {
                lies.set(i, at(x, y, z));
            } else {
                gone.add(i);
            }
        }
        gone.sort((a, b) -> b - a);
        gone.forEach(i -> lies.removeInt(i));
    }

    /** One is taken off: from the top where most lies, and rather far behind her; or nearest to who scoops. Which it was. */
    private int takesOne(Lane lane, IntOpenHashSet taken) {
        int best = -1;
        double most = -Double.MAX_VALUE;
        for (int i = 0; i < lies.size(); i++) {
            int e = lies.getInt(i);
            if (taken.contains(beside(e, Direction.UP))) {
                continue;
            }
            Vec3 middle = middle(base, e);
            double much = (scoop != null ? 0.7 * y(e) - 8 * Math.hypot(middle.x - scoop.x, middle.z - scoop.z) : y(e) + 0.15 * lane.behind(middle.x, middle.z)) - (i >= lies.size() - fresh ? 1000 : 0);
            if (much > most) {
                most = much;
                best = i;
            }
        }
        best = best < 0 ? lies.size() - 1 : best;
        fresh -= best >= lies.size() - fresh ? 1 : 0;
        return lies.removeInt(best);
    }

    private int[] comes(Ground ground, Lane lane, IntOpenHashSet taken, int many) {
        int bx = base.getX() * 8, by = base.getY() * 8, bz = base.getZ() * 8;
        List<Column> columns = columns(ground, lane);
        for (Column c : columns) {
            while (taken.contains(at(c.x - bx, c.floor + c.thick - by, c.z - bz))) {
                c.thick++;
            }
        }
        IntArrayList came = new IntArrayList();
        while (came.size() < many) {
            Column best = null;
            double least = Double.MAX_VALUE;
            for (Column c : columns) {
                double cost = c.now();
                if (cost < least && c.thick < HIGHEST && !ground.full(c.x, c.floor + c.thick, c.z)) {
                    least = cost;
                    best = c;
                }
            }
            if (best == null) {
                break;                              // (no room: it is counted, not seen)
            }
            came.add(at(best.x - bx, best.floor + best.thick - by, best.z - bz));
            best.thick++;
        }
        lies.addAll(came);
        return came.toIntArray();
    }

    /** Where hers may lie, and how gladly: near behind her, along her own wall, uneven by a die of each place's own. */
    private List<Column> columns(Ground ground, Lane lane) {
        List<Column> all = new ArrayList<>();
        Map<Long, Column> byPlace = new HashMap<>();
        int sx = Mth.floor(lane.stand().x * 8), sz = Mth.floor(lane.stand().z * 8), floor = Mth.floor(lane.stand().y * 8 + 0.5);
        for (int x = sx - FAR; x <= sx + FAR; x++) {
            for (int z = sz - FAR; z <= sz + FAR; z++) {
                double px = (x + 0.5) / 8, pz = (z + 0.5) / 8, behind = lane.behind(px, pz);
                int d = lane.column(px, pz);
                if (behind < lane.back() || behind > FAR || d < -OUT || d > IN || lane.ramp() && lane.before(px, pz) < 3
                        || Math.max(Math.abs(x - base.getX() * 8), Math.abs(z - base.getZ() * 8)) > 120) {
                    continue;
                }
                int y = floorBy(ground, lane, sx, floor, sz, x, z);
                if (y == Integer.MIN_VALUE || Math.abs(y - base.getY() * 8) > 110) {
                    continue;
                }
                long dice = Mth.getSeed(x, 0, z);
                double cost = 0.17 * Math.abs(behind - lane.back() - 0.5) + Math.max(0, behind - 18) + 2.6 * ((dice & 255) / 255.0)
                        + (d < 0 ? 2 - 1.2 * d : 1.5 * d + (d > 2 ? 2.5 : 0) + (d > 3 ? 8 : 0));
                Column c = new Column(x, z, y, cost, (dice >> 8 & 255) < 90 ? 2 : 1);
                all.add(c);
                byPlace.put(key(x, z), c);
            }
        }
        for (Column c : all) {
            for (Direction side : Direction.Plane.HORIZONTAL) {
                Column by = byPlace.get(key(c.x + side.getStepX(), c.z + side.getStepZ()));
                if (by != null) {
                    c.beside.add(by);
                }
            }
        }
        return all;
    }

    private static long key(int x, int z) {
        return (long) x << 32 | z & 0xFFFFFFFFL;
    }

    /** The floor of a column as one comes to it straight from where she stands; none if a wall or a pit lies between, or the place is shut. */
    private static int floorBy(Ground ground, Lane lane, int sx, int y, int sz, int tx, int tz) {
        int steps = 2 * Math.max(Math.abs(tx - sx), Math.abs(tz - sz)), x = sx, z = sz;
        for (int i = 1; i <= steps; i++) {
            int nx = Mth.floor(sx + 0.5 + (tx - sx) * (double) i / steps), nz = Mth.floor(sz + 0.5 + (tz - sz) * (double) i / steps);
            if (nx == x && nz == z) {
                continue;
            }
            x = nx;
            z = nz;
            for (int up = 0; ground.full(x, y, z); y++) {
                if (++up > 2) {
                    return Integer.MIN_VALUE;
                }
            }
            for (int down = 0; !ground.full(x, y - 1, z); y--) {
                if (++down > 2) {
                    return Integer.MIN_VALUE;
                }
            }
        }
        // (on the way there it may pass such a place: she stands half in the queen's herself at times)
        return lane.shut().test(new Vec3((tx + 0.5) / 8, y / 8.0, (tz + 0.5) / 8)) ? Integer.MIN_VALUE : y;
    }

    void save(CompoundTag tag) {
        tag.putLong("LiesFrom", base.asLong());
        tag.putIntArray("Lies", lies.toIntArray());
    }

    void load(CompoundTag tag) {
        version++;
        base = BlockPos.of(tag.getLong("LiesFrom"));
        lies.clear();
        for (int e : tag.getIntArray("Lies")) {
            if (lies.size() < MOST) {
                lies.add(e & 0xFFFFFF);
            }
        }
    }
}
