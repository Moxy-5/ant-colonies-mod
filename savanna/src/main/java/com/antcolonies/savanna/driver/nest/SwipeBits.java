package com.antcolonies.savanna.driver.nest;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.antcolonies.cubes.CubeMask;
import com.antcolonies.cubes.CutSoils;

import org.jetbrains.annotations.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * The soil of one swipe, as each player's game shows it: when the cubes leave their block, every one stands there still as
 * eight little blocks of 2 pixels, looking just the same ({@link WallLook}). Stroke by stroke they come loose, lowest and nearest
 * first; what has lost its hold under it hangs on for a stroke at most and drops, now and then a few in one lump. They lie at her
 * feet until a stroke sweeps them low past her, and each comes to lie where the server says ({@link LyingSoil}). What breaks out
 * is what lies there: none is made, none is lost.
 *
 * <p>Sums only (this game knows nothing of the server's side): the die is thrown from one seed.
 */
public final class SwipeBits {
    /** How big one is (blocks). */
    public static final float BIT = 0.125F;
    /** How quickly things fall: a little slower than Minecraft's own falling, so that the eye follows (blocks a tick, a tick). */
    private static final double FALL = 0.045;
    /** A bit tips over for so long before it lets go, and lies flat so long after it has hit the ground (ticks). */
    private static final float TIPS = 1.6F, FLAT = 2.0F;
    private static final float NEVER = 1.0E9F;
    /** So small it is pressed as it goes past her. */
    private static final float SQUEEZED = 0.55F;

    /** One bit of 2 pixels. */
    public static final class Bit {
        public final BlockPos block;
        /** Its place in the block, 0 to 7 each way. */
        public final int x, y, z;
        public final int cube;
        /** For each side ({@link Direction}): the bit that lies there, -1: soil that stays, -2: nothing. */
        public final int[] beside = {-2, -2, -2, -2, -2, -2};
        final Vec3 middle;
        /** The lump it is in: the middle it turns about; which way it tips, and how far it has when it lands (radians). */
        Vec3 pivot, to = Vec3.ZERO;
        public float axisX, axisZ, turns;
        public float loose = NEVER, falls, hits = NEVER;
        /** Where it lies at her feet, where it goes past her, where behind her, and where it comes to lie (null: no room was left for it). */
        private Vec3 rest = Vec3.ZERO, past = Vec3.ZERO, behind = Vec3.ZERO;
        @Nullable
        private Vec3 home;
        /** That place, as the server tells it; and when it sets out and is there. */
        int place = -1;
        float goes = NEVER, lands = NEVER;
        /** Somebody has carried its place off meanwhile: from now on it dwindles. */
        private float lost = NEVER;
        /** The cubes have left the block: from now on the bit is drawn. */
        public boolean out;
        /** What it looks like; made by who draws it. */
        @Nullable
        public Object look;

        Bit(BlockPos block, int x, int y, int z) {
            this.block = block;
            this.x = x;
            this.y = y;
            this.z = z;
            cube = CubeMask.index(x >> 1, y >> 1, z >> 1);
            middle = new Vec3(block.getX() + (x + 0.5) * BIT, block.getY() + (y + 0.5) * BIT, block.getZ() + (z + 0.5) * BIT);
            pivot = middle;
        }

        public boolean loose(float now) {
            return now >= loose;
        }

        /** It has come to lie: from now on it is one of those that lie there. */
        boolean lies(float now) {
            return now >= lands;
        }

        /** How far it is tipped, 0 to 1: more and more as it falls, and flat again on the ground. */
        public float tipped(float now) {
            if (now <= loose) {
                return 0.0F;
            }
            float tip = Math.min(1.0F, (now - loose) / TIPS);
            if (to.y > -0.02) {                     // (it stood on the ground already: loose, it leans there till a foot takes it)
                return 0.6F * tip * (2 - tip) * (1.0F - Math.min(1.0F, way(now) * 1.6F));
            }
            if (now >= hits) {
                return Math.max(0.0F, 1.0F - (now - hits) / FLAT);
            }
            float fall = Mth.clamp((now - falls) / Math.max(0.01F, hits - falls), 0.0F, 1.0F);
            return 0.22F * tip * tip + 0.78F * fall;
        }

        /** Where the middle of its lump has gone, and its own middle seen from there before it is turned. */
        Vec3 lump(float now) {
            float u = Mth.clamp((now - falls) / Math.max(0.01F, hits - falls), 0.0F, 1.0F), out = Math.min(1.0F, u * 1.6F);
            return new Vec3(pivot.x + to.x * out, pivot.y + to.y * u * u, pivot.z + to.z * out);
        }

        Vec3 inLump() {
            return middle.subtract(pivot);
        }

        /** How far it is on its way from her feet to its place, 0 to 1. */
        float way(float now) {
            return Mth.clamp((now - goes) / Math.max(0.01F, lands - goes), 0.0F, 1.0F);
        }

        /** Once it has hit the ground: its middle. {@code fell}: where it was then. */
        Vec3 along(float now, Vec3 fell) {
            if (now < goes) {
                return fell.lerp(rest, Mth.clamp((now - hits) / FLAT, 0.0F, 1.0F));
            }
            float u = way(now), size = size(now) * BIT / 2;
            if (home == null) {
                return rest.lerp(behind, u);
            }
            // flat along the ground past her and out behind her (a curve through all four), then a hop up onto what lies there
            Vec3 at = curve(rest, past, behind, home, u);
            float turn = rolled(now), up = Mth.clamp((u - 0.62F) / 0.38F, 0.0F, 1.0F);
            double ground = u < 0.4F ? Mth.lerp(u / 0.4F, rest.y - BIT / 2, past.y) : Mth.lerp(Math.min(1.0F, (u - 0.4F) / 0.3F), past.y, behind.y);
            // (out of the pit she digs in the slope: over its rim)
            ground += Math.max(0, past.y - rest.y) * 0.7 * Mth.sin(Mth.PI * Math.min(1.0F, u / 0.5F));
            double rolls = ground + size * (Math.abs(Mth.cos(turn)) + Math.abs(Mth.sin(turn)));
            return new Vec3(at.x, Mth.lerp(up * up * (3 - 2 * up), rolls, home.y) + 0.22 * up * (1 - up) * Math.min(1.0, 0.5 + Math.max(0, home.y - behind.y) * 4), at.z);
        }

        /** It rolls over once on its way, so that it lies square again (radians). */
        float rolled(float now) {
            float u = Math.min(1.0F, way(now) / 0.86F);
            return Mth.TWO_PI * u * u * (3 - 2 * u);
        }

        float size(float now) {
            float u = way(now);
            return home == null ? 1.0F - u : (1.0F - (1.0F - SQUEEZED) * Mth.sin(Mth.PI * Mth.clamp(u / 0.75F, 0.0F, 1.0F))) * Mth.clamp(1.0F - (now - lost) / 5, 0.0F, 1.0F);
        }
    }

    /** At {@code u} 0 to 1 on a soft way through four points (Catmull and Rom's), the middle two at 0.4 and 0.7. */
    private static Vec3 curve(Vec3 a, Vec3 b, Vec3 c, Vec3 d, float u) {
        return u < 0.4F ? part(a, a, b, c, u / 0.4F) : u < 0.7F ? part(a, b, c, d, (u - 0.4F) / 0.3F) : part(b, c, d, d, (u - 0.7F) / 0.3F);
    }

    private static Vec3 part(Vec3 a, Vec3 b, Vec3 c, Vec3 d, float t) {
        return new Vec3(part(a.x, b.x, c.x, d.x, t), 0, part(a.z, b.z, c.z, d.z, t));
    }

    private static double part(double a, double b, double c, double d, double t) {
        return 0.5 * (2 * b + (c - a) * t + (2 * a - 5 * b + 4 * c - d) * t * t + (3 * b - a - 3 * c + d) * t * t * t);
    }

    /** A speck of dust where a foot strikes. */
    public record Speck(Vec3 from, Vec3 to, float starts, float lands, float size) {
    }

    private final List<Bit> bits = new ArrayList<>();
    private final Map<Long, Integer> at = new HashMap<>();
    private final List<Speck> dust = new ArrayList<>();
    private final RandomSource random;
    private final Map<Integer, Bit> places = new HashMap<>();
    private final Vec3 stand, ahead;
    private final double floor;
    private final float yaw;
    private final boolean down;
    private final float swap, back;
    private float[] sweeps;
    /** What the places of these are counted from. */
    private BlockPos base = BlockPos.ZERO;
    /** Which bite of the pile's this is. */
    final int number;
    /** The blocks whose look is wanted before the cubes go. */
    public final List<BlockPos> blocks;
    /** Told by the server that they went, and which. */
    private boolean told;
    /** When the first cube was seen to be gone. */
    private float goneSince = NEVER;
    /** The server was behind: so much later than told all of it comes (ticks). */
    private int late;

    /**
     * @param cubes  what she strikes at
     * @param along  what loses its hold with it
     * @param blocks every block that may lose something in this swipe
     * @param starts now, on the clock all the times here are told in
     * @param number of this bite, as the server counts
     */
    SwipeBits(Level level, List<DriverPlan.Part> cubes, List<DriverPlan.Part> along, List<BlockPos> blocks, DriverSwipe swipe, float starts, Vec3 stand, double floor, float yaw, boolean down,
            int number, long seed) {
        this.number = number;
        this.blocks = blocks;
        this.stand = stand;
        this.floor = floor;
        this.yaw = yaw;
        this.down = down;
        random = RandomSource.create(seed);
        ahead = Vec3.directionFromRotation(0, yaw);
        swap = starts + swipe.swap();
        back = swipe.back() / 8;
        sweeps = moved(swipe.sweeps(), starts);
        float[] strokes = moved(swipe.loosens(), starts);
        List<Bit> struck = add(cubes), hanging = add(along);
        meet(level);
        strikes(struck, strokes);
        float gives = starts + swipe.gives();
        drops(hanging, gives);
        for (Bit bit : bits) {
            falls(bit);
        }
        for (float stroke : strokes) {
            for (int i = 0; i < 4; i++) {
                Vec3 from = stand.add(ahead.scale(0.06 + 0.02 * random.nextDouble())).add(left().scale((random.nextDouble() - 0.5) * 0.1)).add(0, down ? 0 : 0.02 + 0.05 * random.nextDouble(), 0);
                Vec3 to = new Vec3(from.x, floor, from.z).subtract(ahead.scale(0.03 * random.nextDouble()));
                float at = stroke + random.nextFloat() * 1.5F;
                dust.add(new Speck(from, to, at, at + 2.5F + 2.0F * random.nextFloat(), 0.007F + 0.006F * random.nextFloat()));
            }
        }
    }

    private static float[] moved(float[] times, float by) {
        float[] all = times.clone();
        for (int i = 0; i < all.length; i++) {
            all[i] += by;
        }
        return all;
    }

    /** Her left, as she looks at the wall. */
    private Vec3 left() {
        return new Vec3(ahead.z, 0, -ahead.x);
    }

    private static long key(BlockPos block, int x, int y, int z) {
        return BlockPos.asLong(block.getX() * 8 + x, block.getY() * 8 + y, block.getZ() * 8 + z);
    }

    private List<Bit> add(List<DriverPlan.Part> cubes) {
        List<Bit> all = new ArrayList<>();
        for (DriverPlan.Part part : cubes) {
            for (long left = part.cubes(); left != 0; left &= left - 1) {
                int c = Long.numberOfTrailingZeros(left);
                for (int i = 0; i < 8; i++) {
                    Bit bit = new Bit(part.block(), CubeMask.x(c) * 2 + (i & 1), CubeMask.y(c) * 2 + (i >> 1 & 1), CubeMask.z(c) * 2 + (i >> 2));
                    if (at.putIfAbsent(key(bit.block, bit.x, bit.y, bit.z), bits.size()) == null) {
                        bits.add(bit);
                        all.add(bit);
                    }
                }
            }
        }
        return all;
    }

    /** Which bits lie side by side. */
    private void meet(Level level) {
        for (Bit bit : bits) {
            for (Direction side : Direction.values()) {
                bit.beside[side.ordinal()] = at.getOrDefault(key(bit.block, bit.x + side.getStepX(), bit.y + side.getStepY(), bit.z + side.getStepZ()), -1);
            }
        }
        ground(level, NEVER);
    }

    /** What of the ground that is no bit lies beside them now. */
    private void ground(Level level, float now) {
        Map<BlockPos, Long> ground = new HashMap<>();
        for (Bit bit : bits) {
            for (Direction side : Direction.values()) {
                if (bit.beside[side.ordinal()] < 0 && (now == NEVER || !bit.loose(now))) {
                    int x = bit.x + side.getStepX(), y = bit.y + side.getStepY(), z = bit.z + side.getStepZ();
                    BlockPos by = bit.block.offset(x >> 3, y >> 3, z >> 3);
                    long left = ground.computeIfAbsent(by, b -> soil(level, b));
                    bit.beside[side.ordinal()] = (left & CubeMask.bit((x & 7) >> 1, (y & 7) >> 1, (z & 7) >> 1)) != 0 ? -1 : -2;
                }
            }
        }
    }

    // ---------------------------------------------------------------- what comes loose when

    private void strikes(List<Bit> struck, float[] strokes) {
        int lowest = struck.stream().mapToInt(b -> b.block.getY() * 8 + b.y).min().orElse(0), highest = struck.stream().mapToInt(b -> b.block.getY() * 8 + b.y).max().orElse(0);
        double nearest = struck.stream().mapToDouble(b -> b.middle.subtract(stand).dot(ahead)).min().orElse(0);
        Map<Bit, Double> dice = new HashMap<>();
        struck.forEach(b -> dice.put(b, random.nextDouble()));
        List<Bit> there = new ArrayList<>(struck);
        for (int k = 0; k < strokes.length && !there.isEmpty(); k++) {
            List<Bit> go = new ArrayList<>();
            // what has nothing under it any more since an earlier stroke has hung on long enough
            for (Bit bit : there) {
                Bit under = struckBeside(bit, Direction.DOWN);
                if (!down && under != null && under.loose < strokes[k] - 0.5F) {
                    go.add(bit);
                }
            }
            lumps(go, strokes[k]);
            there.removeAll(go);
            boolean last = k == strokes.length - 1;
            int many = last ? there.size() : k == 0 ? 1 + struck.size() / 16 : Math.max(1, Math.round(there.size() / (float) (strokes.length - k) * (0.6F + 0.7F * random.nextFloat())) - go.size());
            double side = k % 2 == 0 ? 1 : -1;      // (her left foot strikes first)
            for (int n = 0; n < many; n++) {
                Bit best = null;
                double least = Double.MAX_VALUE;
                for (Bit bit : there) {
                    Bit first = struckBeside(bit, down ? Direction.UP : Direction.DOWN);
                    if (first != null && first.loose == NEVER) {
                        continue;                   // (something lies before it that must go first)
                    }
                    Vec3 off = bit.middle.subtract(stand);
                    int row = bit.block.getY() * 8 + bit.y;
                    double cost = (down ? highest - row : row - lowest) + 0.9 * (off.dot(ahead) - nearest) / BIT + (off.dot(left()) * side > 0 ? 0 : 0.8) + 0.9 * dice.get(bit);
                    if (cost < least) {
                        least = cost;
                        best = bit;
                    }
                }
                if (best == null) {
                    break;
                }
                lets(List.of(best), strokes[k] + random.nextFloat() * 1.2F);
                there.remove(best);
            }
            List<Bit> free = unheld(there);
            lumps(free, strokes[k]);
            there.removeAll(free);
        }
        if (!there.isEmpty()) {
            lumps(there, strokes[strokes.length - 1]);
        }
    }

    @Nullable
    private Bit struckBeside(Bit bit, Direction side) {
        int by = bit.beside[side.ordinal()];
        return by < 0 ? null : bits.get(by);
    }

    /** Those that no longer hang together with the soil that stays. */
    private List<Bit> unheld(List<Bit> there) {
        List<Bit> free = new ArrayList<>(there), held = new ArrayList<>();
        for (Bit bit : there) {
            for (int by : bit.beside) {
                if (by == -1) {
                    held.add(bit);
                    break;
                }
            }
        }
        free.removeAll(held);
        for (int i = 0; i < held.size() && !free.isEmpty(); i++) {
            for (Direction side : Direction.values()) {
                Bit by = struckBeside(held.get(i), side);
                if (by != null && free.remove(by)) {
                    held.add(by);
                }
            }
        }
        return free;
    }

    /** They drop a moment after the stroke, some of them as one lump. */
    private void lumps(List<Bit> go, float stroke) {
        List<Bit> left = new ArrayList<>(go);
        while (!left.isEmpty()) {
            List<Bit> lump = new ArrayList<>(List.of(left.remove(0)));
            int most = random.nextInt(5) < 3 ? 2 + random.nextInt(3) : 1;
            for (int i = 0; i < lump.size(); i++) {
                for (Direction side : Direction.values()) {
                    Bit by = struckBeside(lump.get(i), side);
                    if (by != null && lump.size() < most && left.remove(by)) {
                        lump.add(by);
                    }
                }
            }
            lets(lump, stroke + 0.8F + random.nextFloat() * 1.8F);
        }
    }

    /** What hangs above and at the sides comes down with it, in lumps. */
    private void drops(List<Bit> hanging, float after) {
        lumps(hanging, after);
        for (Bit bit : hanging) {
            bit.loose += 1.0F;
        }
    }

    /** These come loose together, now or at any time to come. */
    private void lets(List<Bit> lump, float when) {
        Vec3 middle = Vec3.ZERO;
        double low = Double.MAX_VALUE;
        for (Bit bit : lump) {
            middle = middle.add(bit.middle.scale(1.0 / lump.size()));
            low = Math.min(low, bit.middle.y - BIT / 2);
        }
        double high = down && low < floor - 0.01 ? 0 : Math.max(0, low - floor), turn = random.nextDouble() * Math.PI * 2;
        Vec3 slide = Vec3.ZERO;
        for (Bit bit : lump) {
            if (high > 0.02 && bit.beside[Direction.DOWN.ordinal()] == -1) { // (soil under it: it rolls out before the wall)
                double far = bit.middle.subtract(stand).dot(ahead) - 0.10;
                for (Direction side : Direction.Plane.HORIZONTAL) {
                    if (bit.beside[side.ordinal()] != -1 && side != Direction.fromYRot(yaw)) {
                        slide = far > 0 && side == Direction.fromYRot(yaw).getOpposite() ? ahead.scale(-far) : new Vec3(side.getStepX() * 0.2, 0, side.getStepZ() * 0.2);
                        break;
                    }
                }
            }
        }
        Vec3 to = slide.add(0, -high, 0);
        float angle = (0.15F + 0.45F * random.nextFloat()) * (lump.size() > 1 ? 0.6F : 1.0F);
        for (Bit bit : lump) {
            bit.pivot = middle;
            bit.to = to;
            bit.axisX = (float) Math.cos(turn);
            bit.axisZ = (float) Math.sin(turn);
            bit.turns = angle;
            bit.loose = when;
        }
    }

    /** When a bit lets go and hits the ground. */
    private static void falls(Bit bit) {
        bit.falls = bit.loose + TIPS;
        bit.hits = bit.falls + (bit.to.y < 0 ? (float) Math.sqrt(-2.0 * bit.to.y / FALL) : 0.0F) + 0.3F;
    }

    // ---------------------------------------------------------------- from her feet to where it lies

    /**
     * The way of these, each to a place of its own: the first to be swept takes the first place, as each place lies on those told
     * before it.
     *
     * @param to places, as the server counts them from {@code base}
     */
    private void ways(Level level, List<Bit> all, BlockPos base, int[] to) {
        this.base = base;
        List<Bit> order = new ArrayList<>(all);
        order.sort(java.util.Comparator.comparingDouble(b -> b.hits));
        LyingSoil.Ground ground = LyingSoil.Ground.of(level);
        int[] load = new int[sweeps.length];
        int most = Mth.ceil(order.size() / (float) sweeps.length);
        for (Bit bit : order) {                     // (a few with each stroke, none before it lies there)
            int k = 0;
            while (k < sweeps.length - 1 && (sweeps[k] < bit.hits + FLAT || load[k] >= most)) {
                k++;
            }
            load[k]++;
            bit.goes = Math.max(sweeps[k], bit.hits + FLAT) + random.nextFloat() * 1.2F;
            double side = (k & 1) == 0 ? -1 : 1;    // (the foot that strikes: her left one first, and the first sweep is the second stroke)
            Vec3 end = bit.lump(bit.hits).add(bit.inLump());
            int under = 0;
            for (Bit other : order) {
                under += other != bit && other.hits < bit.hits && other.goes > bit.hits && Math.max(Math.abs(other.rest.x - end.x), Math.abs(other.rest.z - end.z)) < BIT * 0.7 ? 1 : 0;
            }
            if (bit.rest == Vec3.ZERO) {
                bit.rest = new Vec3(end.x, down && end.y < floor ? end.y : floor + BIT * (0.5 + Math.min(2, under)), end.z);
            }
            Vec3 past = stand.add(left().scale(side * back * (0.38 + 0.12 * random.nextDouble()))), behind = stand.subtract(ahead.scale(back * 0.85)).add(left().scale(side * back * 0.2));
            bit.past = new Vec3(past.x, floorBy(ground, past), past.z);
            bit.behind = new Vec3(behind.x, floorBy(ground, behind), behind.z);
        }
        order.sort(java.util.Comparator.comparingDouble(b -> b.goes));
        for (int i = 0; i < order.size(); i++) {
            Bit bit = order.get(i);
            bit.home = i < to.length ? LyingSoil.middle(base, to[i]) : null;
            bit.place = i < to.length ? to[i] : -1;
            double far = bit.home == null ? 0 : Math.hypot(bit.home.x - bit.rest.x, bit.home.z - bit.rest.z);
            bit.lands = bit.goes + Math.min(11.0F, 5.0F + 5.0F * (float) far);
            if (bit.home != null) {
                Bit below = places.get(LyingSoil.beside(bit.place, Direction.DOWN));
                bit.lands = below == null ? bit.lands : Math.max(bit.lands, below.lands + 1);
                places.put(bit.place, bit);
            }
        }
    }

    private static double floorBy(LyingSoil.Ground ground, Vec3 at) {
        int x = Mth.floor(at.x * 8), y = Mth.floor(at.y * 8 + 0.5), z = Mth.floor(at.z * 8);
        for (int up = 0; up < 3 && ground.full(x, y, z); up++) {
            y++;
        }
        for (int down = 0; down < 3 && !ground.full(x, y - 1, z); down++) {
            y--;
        }
        return y / 8.0;
    }

    /** So the soil lies now: a bit whose place is not there any more has nowhere to go. */
    void lies(int[] places, float now) {
        java.util.Set<Integer> there = new java.util.HashSet<>();
        for (int place : places) {
            there.add(place);
        }
        this.places.forEach((place, bit) -> {
            if (!there.contains(place) && bit.lost == NEVER) {
                bit.lost = Math.max(now, Math.min(bit.goes, bit.lands - 5));
            }
        });
    }

    /** It rolls the way it goes, backwards past her: the axis it turns about. */
    float rollX() {
        return (float) -ahead.z;
    }

    float rollZ() {
        return (float) ahead.x;
    }

    /** Is one still on its way to this place? */
    boolean isComing(int place, float now) {
        Bit bit = places.get(place);
        return bit != null && bit.hits > 0 && !bit.lies(now);
    }

    // ---------------------------------------------------------------- what the server tells

    /** These cubes really went, and there their soil comes to lie; the others stay where they are. */
    void went(Level level, List<DriverPlan.Part> gone, BlockPos base, int[] to, float now) {
        told = true;
        late = now > swap + 1 ? Math.round(now - swap) : 0;
        List<Bit> going = new ArrayList<>();
        for (Bit bit : bits) {
            if (has(gone, bit)) {
                going.add(bit);
            } else {
                bit.out = false;
                bit.loose = bit.falls = bit.hits = -NEVER;
            }
        }
        ways(level, going, base, to);
    }

    private static boolean has(List<DriverPlan.Part> parts, Bit bit) {
        for (DriverPlan.Part part : parts) {
            if (part.block().equals(bit.block) && (part.cubes() & 1L << bit.cube) != 0) {
                return true;
            }
        }
        return false;
    }

    /** More comes down, right now: the last ragged edges when a piece is done. */
    void comesDown(Level level, List<DriverPlan.Part> gone, BlockPos base, int[] to, float now) {
        List<Bit> more = add(gone);
        meet(level);
        lumps(more, now);
        more.forEach(b -> {
            b.out = true;
            falls(b);
        });
        ways(level, more, base, to);
    }

    /** She has stopped: what is loose comes down at once and tumbles to where it is to lie, nobody sweeps it. */
    void crumbles(Level level, float now) {
        List<Bit> left = new ArrayList<>();
        for (Bit bit : bits) {
            if (bit.hits > 0 && bit.goes > now) {
                if (bit.loose > now) {
                    bit.loose = now + random.nextFloat() * 6;
                    falls(bit);
                    bit.rest = Vec3.ZERO;
                }
                left.add(bit);
            }
        }
        left.sort(java.util.Comparator.comparingDouble(b -> b.goes));
        sweeps = new float[] {now + 6, now + 8, now + 10, now + 12, now + 14, now + 16};
        ways(level, left, base, left.stream().filter(b -> b.home != null).mapToInt(b -> b.place).toArray());
    }

    // ---------------------------------------------------------------- once a frame and once a tick

    int late() {
        return late;
    }

    /** Has the ground let go of its cubes? From that very picture on their bits are drawn. */
    void look(Level level, float now) {
        BlockPos last = null;
        long left = 0;
        for (Bit bit : bits) {
            if (bit.out || bit.hits < 0) {
                continue;
            }
            if (!bit.block.equals(last)) {
                last = bit.block;
                left = CutSoils.remaining(level, last);
            }
            if ((left & 1L << bit.cube) == 0) {
                bit.out = true;                     // (even if it is early: this game's clock may be behind)
                goneSince = Math.min(goneSince, now);
            }
        }
    }

    /** What lies beside each bit in the ground now; and what was never told of is forgotten (somebody else took it, or she left before). */
    void tick(Level level, float now) {
        if (!told && (now > goneSince + 3 || now > swap + 200)) {
            bits.clear();
            return;
        }
        ground(level, now);
    }

    /** The cubes of a block that hide what lies behind them. */
    private static long soil(Level level, BlockPos block) {
        return level.getBlockState(block).getBlock() instanceof com.antcolonies.cubes.CutSoilBlock ? CutSoils.remaining(level, block)
                : level.getBlockState(block).isSolidRender(level, block) ? CubeMask.FULL : CubeMask.EMPTY;
    }

    /** The side of a bit is seen: nothing lies there, or it lies there no more. */
    public boolean seen(Bit bit, Direction side, float now) {
        int by = bit.beside[side.ordinal()];
        return bit.loose(now) || by == -2 || by >= 0 && (!bits.get(by).out || bits.get(by).loose(now));
    }

    /** Whether the look of the blocks is still to be taken: the cubes will go in a moment. */
    public boolean waits(float now) {
        return now >= swap - 3 && now < swap + 20 && untouched();
    }

    boolean told() {
        return told;
    }

    /** No cube of it has gone yet. */
    boolean untouched() {
        return !told && goneSince == NEVER;
    }

    public boolean isOver(float now) {
        return told && bits.stream().allMatch(b -> b.hits < 0 || b.lies(now)) || bits.isEmpty();
    }

    /** A number that changes whenever one has come to lie. */
    int lying(float now) {
        int n = 0;
        for (Bit bit : bits) {
            n += bit.lies(now) ? 1 : 0;
        }
        return n;
    }

    public List<Bit> bits() {
        return bits;
    }

    public List<Speck> dust() {
        return told ? dust : List.of();
    }
}
