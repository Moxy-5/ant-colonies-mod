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
 * eight bits of 2 pixels, looking just the same ({@link WallLook}). Stroke by stroke they come loose, lowest and nearest first;
 * what has lost its hold under it hangs on for a stroke at most and drops, now and then a few bits in one lump. On the ground
 * a bit breaks into its own eight crumbs, and those are swept low under her onto the heap. No soil comes from anywhere else.
 *
 * <p>Sums only (this game knows nothing of the server's side): everything is worked out when the bite begins, from one seed.
 */
public final class SwipeBits {
    /** A bit and a crumb (blocks). */
    public static final float BIT = 0.125F, CRUMB = 0.0625F;
    /** How quickly things fall: a little slower than Minecraft's own falling, so that the eye follows (blocks a tick, a tick). */
    private static final double FALL = 0.045;
    /** A bit tips over for so long before it lets go; crumbs that nobody sweeps lie so long (ticks). */
    private static final float TIPS = 1.6F, LIES = 45.0F;
    private static final float NEVER = 1.0E9F;
    /** So far before the place she stands on no soil comes to rest (blocks): her head is there. */
    private static final double HEAD = 0.13;

    /** One crumb: an eighth of a bit. */
    public static final class Crumb {
        /** Where it comes to rest on the ground, and where on the heap it lands. */
        Vec3 rest, heap;
        /** Where it goes through under her, null: over the rim, straight (she digs in the floor). */
        @Nullable
        Vec3 under;
        float rests, sweeps, lands, arch, size, spin;
        /** Nobody swept it: from here on it sinks away into the heap ({@link #NEVER}: it was swept). */
        float fades = NEVER;

        /** Its way from the ground to the heap, {@code u} 0 to 1: flat under her belly, and only behind her up onto the heap. */
        Vec3 swept(float u) {
            if (under == null) {
                return rest.lerp(heap, u).add(0, arch * 4 * u * (1 - u), 0);
            }
            double a = (1 - u) * (1 - 2 * u), b = 4 * u * (1 - u), c = u * (2 * u - 1); // (a curve through all three)
            double y = u < 0.6F ? Mth.lerp(Math.min(1.0F, u * 4), rest.y, under.y) : Mth.lerp((u - 0.6F) / 0.4F, under.y, heap.y) + arch * 25 * (u - 0.6F) * (1 - u);
            return new Vec3(rest.x * a + under.x * b + heap.x * c, y, rest.z * a + under.z * b + heap.z * c);
        }
    }

    /** One bit of 2 pixels. */
    public static final class Bit {
        public final BlockPos block;
        /** Its place in the block, 0 to 7 each way. */
        public final int x, y, z;
        public final int cube;
        /** For each side ({@link Direction}): the bit that lies there, -1: soil that stays, -2: nothing. */
        public final int[] beside = {-2, -2, -2, -2, -2, -2};
        public final Crumb[] crumbs = new Crumb[8];
        final Vec3 middle;
        /** The lump it is in: the middle it turns about; which way it tips, and how far it has when it lands (radians). */
        Vec3 pivot, to = Vec3.ZERO;
        public float axisX, axisZ, turns;
        public float loose = NEVER, falls, hits = NEVER;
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

        public boolean broken(float now) {
            return now >= hits;
        }

        /** How far it has tipped, 0 to 1. */
        public float tipped(float now) {
            if (now <= loose) {
                return 0.0F;
            }
            float tip = Math.min(1.0F, (now - loose) / TIPS), fall = Mth.clamp((now - falls) / Math.max(0.01F, hits - falls), 0.0F, 1.0F);
            return 0.22F * tip * tip + 0.78F * fall;
        }

        /** Where the middle of its lump has gone, and its own middle seen from there before it is turned. */
        public Vec3 lump(float now) {
            float u = Mth.clamp((now - falls) / Math.max(0.01F, hits - falls), 0.0F, 1.0F), out = Math.min(1.0F, u * 1.6F);
            return new Vec3(pivot.x + to.x * out, pivot.y + to.y * u * u, pivot.z + to.z * out);
        }

        public Vec3 inLump() {
            return middle.subtract(pivot);
        }
    }

    /** A speck of dust where a foot strikes. */
    public record Speck(Vec3 from, Vec3 to, float starts, float lands, float size) {
    }

    private final List<Bit> bits = new ArrayList<>();
    private final Map<Long, Integer> at = new HashMap<>();
    private final List<Speck> dust = new ArrayList<>();
    private final RandomSource random;
    private final Vec3 stand, ahead, heap;
    private final double floor;
    private final float yaw;
    private final boolean down;
    private final float swap;
    private final float[] sweeps;
    /** Which bite of the pile's this is. */
    final int number;
    /** The blocks whose look is wanted before the cubes go. */
    public final List<BlockPos> blocks;
    /** Told by the server that they went, and which. */
    private boolean told;
    private float over = NEVER;
    /** When the first cube was seen to be gone. */
    private float goneSince = NEVER;
    /** The server was behind: so much later than told all of it comes (ticks). */
    private int late;

    /**
     * @param cubes  what she strikes at
     * @param along  what loses its hold with it
     * @param blocks every block that may lose something in this swipe
     * @param starts now, on the clock all the times here are told in
     * @param heap   the middle of the heap behind her, on the ground
     * @param number of this bite, as the server counts
     */
    SwipeBits(Level level, List<DriverPlan.Part> cubes, List<DriverPlan.Part> along, List<BlockPos> blocks, DriverSwipe swipe, float starts, Vec3 stand, double floor, float yaw, boolean down,
            Vec3 heap, int number, long seed) {
        this.number = number;
        this.blocks = blocks;
        this.stand = stand;
        this.floor = floor;
        this.yaw = yaw;
        this.down = down;
        this.heap = heap;
        random = RandomSource.create(seed);
        ahead = Vec3.directionFromRotation(0, yaw);
        swap = starts + swipe.swap();
        sweeps = moved(swipe.sweeps(), starts);
        float[] strokes = moved(swipe.loosens(), starts);
        List<Bit> struck = add(cubes), hanging = add(along);
        meet(level);
        strikes(struck, strokes);
        float gives = starts + swipe.gives();
        drops(hanging, gives);
        for (Bit bit : bits) {
            breaks(bit);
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
        double high = down ? 0 : Math.max(0, low - floor), turn = random.nextDouble() * Math.PI * 2;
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

    /** The rest of a bit's way: down, in pieces, and onto the heap. */
    private void breaks(Bit bit) {
        bit.falls = bit.loose + TIPS;
        bit.hits = bit.falls + (bit.to.y < 0 ? (float) Math.sqrt(-2.0 * bit.to.y / FALL) : 0.0F) + 0.3F;
        Vec3 there = bit.lump(bit.hits).add(bit.inLump());
        for (int i = 0; i < 8; i++) {
            Crumb crumb = bit.crumbs[i] == null ? bit.crumbs[i] = new Crumb() : bit.crumbs[i];
            Vec3 from = there.add(((i & 1) - 0.5) * CRUMB, ((i >> 1 & 1) - 0.5) * CRUMB, ((i >> 2) - 0.5) * CRUMB);
            crumb.size = CRUMB * (0.5F + 0.4F * random.nextFloat());
            crumb.spin = random.nextFloat() * 5 - 2.5F;
            double wide = down ? 0.02 : 0.07;
            crumb.rest = new Vec3(from.x + (random.nextDouble() - 0.5) * wide - ahead.x * 0.02, down ? from.y : floor + crumb.size * (0.4 + 0.5 * random.nextDouble() * (i >> 1 & 1)),
                    from.z + (random.nextDouble() - 0.5) * wide - ahead.z * 0.02);
            // (not onto her head: before her feet)
            double near = HEAD - crumb.rest.subtract(stand).dot(ahead);
            if (!down && near > 0) {
                crumb.rest = crumb.rest.add(ahead.scale(near + 0.04 * random.nextDouble()));
            }
            crumb.rests = bit.hits + (down ? 0.3F : 1.8F + 2.0F * random.nextFloat());
            // (one of the strokes still to come, so that it goes under her in a thin stream and not all at once)
            int first = 0;
            while (first < sweeps.length && sweeps[first] < crumb.rests) {
                first++;
            }
            float when = first == sweeps.length ? NEVER : sweeps[first + random.nextInt(sweeps.length - first)];
            crumb.sweeps = (when == NEVER ? Math.max(sweeps[sweeps.length - 1], crumb.rests) + 2 * random.nextFloat() : when) + 1.5F * random.nextFloat();
            crumb.lands = crumb.sweeps + 5.0F + 3.5F * random.nextFloat();
            crumb.arch = (float) (0.02 + 0.03 * random.nextDouble() + (down ? Math.max(0, floor - crumb.rest.y) * 0.8 : 0));
            double r = Math.sqrt(random.nextDouble()) * 0.07, a = random.nextDouble() * Math.PI * 2;
            crumb.heap = heap.add(r * Math.cos(a), 0.02 + 0.02 * random.nextDouble(), r * Math.sin(a));
            crumb.under = down ? null : new Vec3(stand.x, floor + 0.006 + 0.012 * random.nextDouble(), stand.z).add(left().scale((random.nextDouble() - 0.5) * 0.09));
        }
    }

    // ---------------------------------------------------------------- what the server tells

    /** These cubes really went; the others stay where they are. */
    void went(List<DriverPlan.Part> gone, float now) {
        told = true;
        late = now > swap + 1 ? Math.round(now - swap) : 0;
        for (Bit bit : bits) {
            bit.out &= has(gone, bit);
        }
        bits.stream().filter(b -> !has(gone, b)).forEach(b -> b.loose = b.falls = b.hits = -NEVER);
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
    void comesDown(Level level, List<DriverPlan.Part> gone, float now) {
        List<Bit> more = add(gone);
        meet(level);
        lumps(more, now);
        more.forEach(b -> {
            b.out = true;
            breaks(b);
        });
        if (over < NEVER) {
            more.forEach(b -> nobodySweeps(b, now));
        }
    }

    /** She has stopped: what is loose crumbles down and lies there, nobody sweeps it. */
    void crumbles(float now) {
        over = now;
        for (Bit bit : bits) {
            if (bit.loose > now + 6 && bit.loose < NEVER) {
                bit.loose = now + random.nextFloat() * 6;
                breaks(bit);
            }
            nobodySweeps(bit, now);
        }
    }

    private void nobodySweeps(Bit bit, float now) {
        for (Crumb crumb : bit.crumbs) {
            if (crumb != null && crumb.sweeps > now) {
                crumb.sweeps = NEVER;
                crumb.fades = Math.max(now, crumb.rests) + LIES * (0.7F + 0.6F * random.nextFloat());
                crumb.lands = crumb.fades + 8;
            }
        }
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
        return now >= swap - 3 && untouched();
    }

    /** No cube of it has gone yet. */
    boolean untouched() {
        return !told && goneSince == NEVER;
    }

    public boolean isOver(float now) {
        return told && bits.stream().allMatch(b -> b.hits < 0 || b.crumbs[0] == null || java.util.Arrays.stream(b.crumbs).allMatch(c -> c.lands + 4 < now)) || bits.isEmpty();
    }

    /** How much of it is not on the heap yet (cubes). */
    float onItsWay(float now) {
        int n = 0;
        for (Bit bit : bits) {
            for (Crumb crumb : bit.crumbs) {
                n += bit.out && crumb != null && crumb.lands > now ? 1 : 0;
            }
        }
        return n / 64.0F;
    }

    public List<Bit> bits() {
        return bits;
    }

    public List<Speck> dust() {
        return told ? dust : List.of();
    }
}
