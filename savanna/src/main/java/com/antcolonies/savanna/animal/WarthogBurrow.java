package com.antcolonies.savanna.animal;

import com.antcolonies.colony.GroundTop;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.jetbrains.annotations.Nullable;

import com.antcolonies.block.DeepSoil;
import com.antcolonies.colony.LandReady;
import com.antcolonies.registry.ModTags;
import com.antcolonies.savanna.block.SavannaMudBlock;
import com.antcolonies.savanna.block.burrow.BurrowAirBlock;
import com.antcolonies.savanna.block.burrow.SpoilBlock;
import com.antcolonies.savanna.registry.BurrowBlocks;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FallingBlock;
import net.minecraft.world.level.block.state.BlockState;

/**
 * A warthog burrow's shape (step 2, {@code docs/plans/warthog-game.md}), copied from the approved preview
 * ({@code references/warthog_burrow_preview.html}, the user: "this looks perfect", 2026-12-03): its {@code rampTop},
 * {@code tunTop}, {@code TRENCH}, {@code PIECES}, {@code KICKS}, {@code CAPS}, {@code SIM} and {@code DEN}.
 *
 * <p>The burrow's own frame: {@code x} across, {@code z} along it (the grass end of the trench at 0, into the ground
 * toward +z), {@code y} the block layer (the grass block at -1, its top the ground at 0, so a bank block stands at 0). The
 * trench and tunnel are the one block at x 0: the trench a trodden half ramp at z 0 to 3 (2 blocks down over 4) and level
 * at z 4; the mouth at z 5 under the turf lip; the tunnel's floor sloping on the same way to z 8, 2 more blocks down; the
 * chamber x 0 to 2, z 9 to 11, 2 tall with 2 blocks of earth over it. A {@link Site} turns the frame to the world: +z its
 * facing, +x its facing's counter-clockwise side (a turn, never a mirror, so it lies as the preview draws it).
 */
public final class WarthogBurrow {
    /** One piece of the tunnel or chamber, in digging order, with how much of a block digging it takes out. */
    public record Piece(int x, int y, int z, Kind kind, double volume) {
    }

    /** What a piece is once dug. */
    public enum Kind {
        /** Shadow air. */
        AIR,
        /** The turf lip over the mouth (the grass block's lower half dug). */
        LIP,
        /** A trodden half ramp, the block's top half (a quarter of a block dug). */
        RAMP_HIGH,
        /** A trodden half ramp, the block's bottom half (three quarters dug). */
        RAMP_LOW
    }

    /** Where a plume of earth lands on the bank: the cell in the burrow's frame and the layers it then holds. */
    public record Landing(int x, int z, int layers) {
    }

    /**
     * One warthog's sleeping place in the chamber: where in the frame (blocks, x and z) and its heading in the frame as
     * Minecraft counts a yaw (0 along +z, 90 toward -x). The preview counts the other way (its heading h faces (sin h, cos h)),
     * so a heading of the preview's is its negative here.
     */
    public record Bed(double x, double z, float frameYaw) {
    }

    /** The trench: its 5 cells' z, dug from the grass end. */
    public static final int TRENCH_LENGTH = 5;
    /** The trench's layers each bite takes out (8 a block): the half ramps, then the level foot. */
    public static final int[] TRENCH_LAYERS = {2, 6, 10, 14, 16};
    /** The tunnel's and chamber's pieces in digging order (from the mouth in, each a layer top down; the chamber left to right). */
    public static final List<Piece> PIECES;
    /** Kicks of earth (a quarter block, 2 of the dug earth's 8 layers) each piece's earth makes: the chamber's none. */
    public static final int[] KICKS;
    /** Layers each side of the bank holds: half the trench's 48 and half the tunnel's kicks. */
    public static final int PER_SIDE;
    /** The bank's final heights in layers, by cell "x,z" in the frame, in the preview's order (it breaks the landing ties). */
    public static final Map<Long, Integer> CAPS;
    /** Where each trench bite's plumes land, bite by bite, left and right in turn. */
    public static final List<List<Landing>> TRENCH_PLUMES;
    /** Where each piece's kicks land. */
    public static final List<List<Landing>> PIECE_KICKS;
    /** The chamber's floor cells (a trodden block under each), y -5. */
    public static final int CHAMBER_FLOOR_Y = -5;
    /** The sleeping places (the preview's DEN): the sow in the doorway facing out, the piglets tucked to the side. */
    public static final Bed SOW_BED = new Bed(0.5, 10.15, 180.0F);
    public static final List<Bed> PIGLET_BEDS = List.of(new Bed(1.45, 11.25, -95.0F), new Bed(1.5, 10.35, -170.0F),
            new Bed(2.45, 11.1, -260.0F));
    /** Not on the floodplain's lowest ground (the mounds' rule: the feet at most this far over the sea level). */
    static final int LOW_GROUND = 2;

    static {
        List<Piece> pieces = new ArrayList<>();
        Object[][][] tunnel = {
                {{-1, Kind.LIP, .5}, {-2, Kind.AIR, 1.0}, {-3, Kind.RAMP_HIGH, .25}},
                {{-2, Kind.AIR, 1.0}, {-3, Kind.RAMP_LOW, .75}},
                {{-2, Kind.AIR, 1.0}, {-3, Kind.AIR, 1.0}, {-4, Kind.RAMP_HIGH, .25}},
                {{-2, Kind.AIR, 1.0}, {-3, Kind.AIR, 1.0}, {-4, Kind.RAMP_LOW, .75}}};
        for (int i = 0; i < tunnel.length; i++) {
            for (Object[] lv : tunnel[i]) {
                pieces.add(new Piece(0, (Integer) lv[0], 5 + i, (Kind) lv[1], (Double) lv[2]));
            }
        }
        for (int z = 9; z <= 11; z++) {
            for (int y : new int[] {-3, -4}) {
                for (int x = 0; x <= 2; x++) {
                    pieces.add(new Piece(x, y, z, Kind.AIR, 1.0));
                }
            }
        }
        PIECES = List.copyOf(pieces);
        KICKS = new int[PIECES.size()];
        int kicks = 0;
        for (int i = 0; i < KICKS.length; i++) {
            Piece p = PIECES.get(i);
            KICKS[i] = p.z() < 9 ? (int) Math.floor(p.volume() * 4 + 0.5) : 0;
            kicks += KICKS[i];
        }
        PER_SIDE = 24 + kicks;

        Map<Long, Integer> left = new LinkedHashMap<>();
        int[][] rim = {{-1, 4}, {0, 6}, {1, 8}, {2, 8}, {3, 8}, {4, 8}, {5, 6}};
        for (int[] c : rim) {
            left.put(key(-1, c[0]), c[1]);
        }
        int rest = PER_SIDE - left.values().stream().mapToInt(Integer::intValue).sum();
        for (int[] c : new int[][] {{-2, 3}, {-2, 2}, {-2, 4}, {-2, 1}, {-2, 0}, {-2, 5}, {-1, -2}}) {
            if (rest <= 0) {
                break;
            }
            left.put(key(c[0], c[1]), 2);
            rest -= 2;
        }
        Map<Long, Integer> caps = new LinkedHashMap<>();
        for (Map.Entry<Long, Integer> e : left.entrySet()) {
            caps.put(e.getKey(), e.getValue());
            caps.put(key(-keyX(e.getKey()), keyZ(e.getKey())), e.getValue());
        }
        CAPS = java.util.Collections.unmodifiableMap(caps);

        // where every plume lands (the preview's SIM): where the bank is furthest below its final height, nearest first
        Map<Long, Integer> cur = new LinkedHashMap<>();
        CAPS.keySet().forEach(k -> cur.put(k, 0));
        List<List<Landing>> trench = new ArrayList<>();
        int at = 0, done = 0, acc = 0;
        for (int z = 0; z < TRENCH_LENGTH; z++) {
            acc += TRENCH_LAYERS[z];
            int want = (int) Math.floor(acc / 48.0 * 24 + 0.5), n = want - done;
            done = want;
            List<Landing> bite = new ArrayList<>();
            for (int j = 0; j < n; j++) {
                bite.add(land(cur, (at++) % 2, 0.5, z + 0.5));
            }
            trench.add(List.copyOf(bite));
        }
        TRENCH_PLUMES = List.copyOf(trench);
        List<List<Landing>> pk = new ArrayList<>();
        int alt = 0;
        for (int i = 0; i < PIECES.size(); i++) {
            List<Landing> o = new ArrayList<>();
            for (int j = 0; j < KICKS[i]; j++) {
                o.add(land(cur, (alt++) % 2, 0.5, -1.16));
            }
            pk.add(List.copyOf(o));
        }
        PIECE_KICKS = List.copyOf(pk);
    }

    private WarthogBurrow() {
    }

    static long key(int x, int z) {
        return ((long) x << 32) | (z & 0xFFFFFFFFL);
    }

    static int keyX(long k) {
        return (int) (k >> 32);
    }

    static int keyZ(long k) {
        return (int) k;
    }

    private static int side(long k) {
        int x = keyX(k);
        return x < 0 ? 0 : x > 0 ? 1 : 2;
    }

    private static Long pick(Map<Long, Integer> cur, int side, double fx, double fz) {
        Long best = null;
        double bestScore = 0;
        for (Map.Entry<Long, Integer> e : CAPS.entrySet()) {
            long k = e.getKey();
            int sd = side(k), cap = e.getValue();
            if ((sd != side && sd != 2) || cur.get(k) + 2 > cap) {
                continue;
            }
            double score = cur.get(k) / (double) cap * 10 + Math.hypot(keyX(k) + 0.5 - fx, keyZ(k) + 0.5 - fz);
            if (best == null || score < bestScore) {
                best = k;
                bestScore = score;
            }
        }
        return best;
    }

    private static Landing land(Map<Long, Integer> cur, int side, double fx, double fz) {
        Long k = pick(cur, side, fx, fz);
        if (k == null) {
            k = pick(cur, 1 - side, fx, fz);
        }
        cur.put(k, cur.get(k) + 2);
        return new Landing(keyX(k), keyZ(k), cur.get(k));
    }

    /** The trench's floor at {@code z} in the frame (blocks over the ground, 0 to -2): the preview's {@code rampTop}. */
    public static double rampTop(double z) {
        return z <= 0 ? 0 : z >= 4 ? -2 : -Math.floor(z * 8) / 16;
    }

    /** The tunnel's floor at {@code z} (the same slope, 2 more blocks down): the preview's {@code tunTop}. */
    public static double tunTop(double z) {
        return z <= 5 ? -2 : z >= 9 ? -4 : -2 - Math.floor((z - 5) * 8) / 16;
    }

    /** The floor's height at (x, z) in the frame, the burrow fully dug (the preview's {@code profile}). */
    public static double floor(double x, double z) {
        int cx = (int) Math.floor(x);
        if (cx == 0 && z >= 0 && z < 5) {
            return rampTop(z);
        }
        if (cx == 0 && z >= 5 && z < 9) {
            return tunTop(z);
        }
        if (cx >= 0 && cx <= 2 && z >= 9 && z < 12) {
            return -4;
        }
        return 0;
    }

    /**
     * A burrow in the world: {@code origin} the frame's (0, 0, 0) (the feet cell over the trench's grass end, the grass
     * block under it), {@code facing} the frame's +z (the way in).
     */
    public record Site(BlockPos origin, Direction facing) {
        /** The world block at frame cell (x, y, z). */
        public BlockPos at(int x, int y, int z) {
            Direction side = facing.getCounterClockWise();
            return origin.offset(facing.getStepX() * z + side.getStepX() * x, y, facing.getStepZ() * z + side.getStepZ() * x);
        }

        /** The world point at frame point (x, y, z) in blocks (the frame's cell corner at its (0, 0, 0)). */
        public net.minecraft.world.phys.Vec3 point(double x, double y, double z) {
            Direction side = facing.getCounterClockWise();
            // the frame cell (0, 0) spans [0, 1) both ways; in the world its corner depends on the turn
            double ox = origin.getX() + 0.5, oz = origin.getZ() + 0.5;
            double fx = x - 0.5, fz = z - 0.5;
            return new net.minecraft.world.phys.Vec3(ox + facing.getStepX() * fz + side.getStepX() * fx, origin.getY() + y,
                    oz + facing.getStepZ() * fz + side.getStepZ() * fx);
        }

        /** A world yaw (degrees, Minecraft's) from a heading in the frame (0 along +z, 90 toward -x, as Minecraft's own). */
        public float yaw(float frameYaw) {
            return frameYaw + facing.toYRot();
        }

        /** The top of the burrow, the family's home: the grass cell before the trench. */
        public BlockPos top() {
            return at(0, 0, -1);
        }

        public CompoundTag save() {
            CompoundTag tag = new CompoundTag();
            tag.put("Origin", NbtUtils.writeBlockPos(origin));
            tag.putString("Facing", facing.getSerializedName());
            return tag;
        }

        @Nullable
        public static Site load(CompoundTag tag) {
            BlockPos o = NbtUtils.readBlockPos(tag, "Origin").orElse(null);
            Direction f = Direction.byName(tag.getString("Facing"));
            return o == null || f == null || f.getAxis().isVertical() ? null : new Site(o, f);
        }
    }

    // --- The dug shape, cell by cell ---

    /** The block a trench cell is once dug ({@code y} -1 to -3 at its {@code z}); null for a cell the trench leaves. */
    @Nullable
    static BlockState trenchCell(Site site, int y, int z) {
        Direction high = site.facing().getOpposite();
        return switch (z) {
            case 0 -> y == -1 ? BurrowBlocks.TRODDEN_RAMP.get().facing(high, true) : null;
            case 1 -> y == -1 ? BurrowBlocks.TRODDEN_RAMP.get().facing(high, false) : null;
            case 2 -> y == -1 ? Blocks.AIR.defaultBlockState() : y == -2 ? BurrowBlocks.TRODDEN_RAMP.get().facing(high, true) : null;
            case 3 -> y == -1 ? Blocks.AIR.defaultBlockState() : y == -2 ? BurrowBlocks.TRODDEN_RAMP.get().facing(high, false) : null;
            case 4 -> y >= -2 ? Blocks.AIR.defaultBlockState() : y == -3 ? BurrowBlocks.TRODDEN_EARTH.get().defaultBlockState() : null;
            default -> null;
        };
    }

    /** The blocks a trench bite makes (its cells top down), in the world. */
    public static Map<BlockPos, BlockState> trenchBite(Site site, int z) {
        Map<BlockPos, BlockState> out = new LinkedHashMap<>();
        for (int y = -1; y >= -3; y--) {
            BlockState s = trenchCell(site, y, z);
            if (s != null) {
                out.put(site.at(0, y, z), s);
            }
        }
        return out;
    }

    /** The block a piece is once dug (the shadow air without its trims: they are worked out where it stands). */
    public static BlockState pieceState(Site site, Piece piece) {
        Direction high = site.facing().getOpposite();
        return switch (piece.kind()) {
            case AIR -> BurrowBlocks.BURROW_AIR.get().defaultBlockState();
            case LIP -> BurrowBlocks.TURF_LIP.get().defaultBlockState().setValue(com.antcolonies.savanna.block.burrow.TurfLipBlock.FACING, high);
            case RAMP_HIGH -> BurrowBlocks.TRODDEN_RAMP.get().facing(high, true);
            case RAMP_LOW -> BurrowBlocks.TRODDEN_RAMP.get().facing(high, false);
        };
    }

    /** Whether a block is already a piece's dug shape (one judge: read from the world, nothing remembered). */
    public static boolean dug(Site site, Piece piece, BlockState there) {
        return switch (piece.kind()) {
            case AIR -> there.getBlock() instanceof BurrowAirBlock;
            default -> there.getBlock() == pieceState(site, piece).getBlock();
        };
    }

    /** Whether a trench bite is already dug: each of its cells its dug block (plain air counts as air). */
    public static boolean dug(LevelAccessor level, Site site, int z) {
        for (Map.Entry<BlockPos, BlockState> e : trenchBite(site, z).entrySet()) {
            BlockState there = level.getBlockState(e.getKey());
            if (e.getValue().isAir() ? !there.isAir() : there.getBlock() != e.getValue().getBlock()) {
                return false;
            }
        }
        return true;
    }

    /** Every cell of the dug shape (trench and pieces), in the world. */
    public static List<BlockPos> cells(Site site) {
        List<BlockPos> out = new ArrayList<>();
        for (int z = 0; z < TRENCH_LENGTH; z++) {
            out.addAll(trenchBite(site, z).keySet());
        }
        for (Piece p : PIECES) {
            out.add(site.at(p.x(), p.y(), p.z()));
        }
        return out;
    }

    /** The shadow air's cells, in the world. */
    public static List<BlockPos> inside(Site site) {
        return PIECES.stream().filter(p -> p.kind() == Kind.AIR).map(p -> site.at(p.x(), p.y(), p.z())).toList();
    }

    // --- Where one fits ---

    /** Ground a burrow is dug in (and its walls may be): soil, or stone it lines with soil. */
    static boolean diggable(BlockState state) {
        return state.is(BlockTags.DIRT) && !state.is(Blocks.MUD) || state.is(ModTags.DIGGABLE) || state.is(DeepSoil.BLOCK.get())
                || state.is(BlockTags.BASE_STONE_OVERWORLD);
    }

    /** The ground's top (the first open cell) at a column of the frame. */
    static int ground(LevelAccessor level, Site site, int x, int z) {
        BlockPos at = site.at(x, 0, z);
        return GroundTop.y(level, at.getX(), at.getZ());
    }

    /** The columns whose ground must lie exactly level with the top: the trench, its mouth and the way in. */
    private static final int[][] LEVEL = levelColumns();
    /** The columns whose ground may lie level or a block higher: the bank and the roof over the tunnel and chamber. */
    private static final int[][] NEAR_LEVEL = nearLevelColumns();

    private static int[][] levelColumns() {
        List<int[]> out = new ArrayList<>();
        for (int z = -3; z <= 5; z++) {
            out.add(new int[] {0, z});
        }
        for (int z = -3; z <= -1; z++) {
            out.add(new int[] {-1, z});
            out.add(new int[] {1, z});
        }
        return out.toArray(new int[0][]);
    }

    private static int[][] nearLevelColumns() {
        List<int[]> out = new ArrayList<>();
        for (long k : CAPS.keySet()) {
            if (!(keyX(k) == 0 && keyZ(k) >= -3 && keyZ(k) <= 5)) {
                out.add(new int[] {keyX(k), keyZ(k)});
            }
        }
        for (int x = -1; x <= 3; x++) {
            for (int z = 6; z <= 12; z++) {
                out.add(new int[] {x, z});
            }
        }
        return out.toArray(new int[0][]);
    }

    /**
     * Why a burrow cannot be dug at {@code site}, or null when it can: the trench and the way in on level ground of grass
     * or soil, the bank and the roof level or a block higher, no crown hanging down onto them, every cell of the shape and
     * each block round it soil or stone (no cave, no water), no sand or gravel over the dug cells (a firm roof), not on the
     * floodplain's lowest ground.
     */
    @Nullable
    public static String unfit(LevelAccessor level, Site site, int seaLevel) {
        int g = site.origin().getY();
        if (g - seaLevel <= LOW_GROUND) {
            return "on the floodplain's lowest ground";
        }
        for (int[] c : LEVEL) {
            if (ground(level, site, c[0], c[1]) != g) {
                return "the ground is not level along the trench";
            }
            BlockState top = level.getBlockState(site.at(c[0], -1, c[1]));
            if (!(top.is(BlockTags.DIRT) && !top.is(Blocks.MUD)) || top.getBlock() instanceof SavannaMudBlock) {
                return "no grass or soil along the trench";
            }
            if (leaves(level, site.at(c[0], 0, c[1])) || leaves(level, site.at(c[0], 1, c[1]))) {
                return "a crown's leaves hang low over the way in";
            }
        }
        for (int[] c : NEAR_LEVEL) {
            int h = ground(level, site, c[0], c[1]);
            if (h < g || h > g + 1) {
                return "the ground round it is not level";
            }
            if (leaves(level, site.at(c[0], h - g, c[1]))) {
                return "a crown's leaves lie where the bank goes";
            }
        }
        List<BlockPos> cells = cells(site);
        java.util.Set<BlockPos> shape = new java.util.HashSet<>(cells);
        for (BlockPos cell : cells) {
            if (!diggable(level.getBlockState(cell)) || !level.getFluidState(cell).isEmpty()) {
                return "not soil all the way down";
            }
            for (Direction d : Direction.values()) {
                BlockPos n = cell.relative(d);
                if (shape.contains(n) || n.getY() >= g) {
                    continue;
                }
                BlockState s = level.getBlockState(n);
                if (!diggable(s) || !level.getFluidState(n).isEmpty()) {
                    return "a cave, water or rock beside it";
                }
            }
            BlockState above = level.getBlockState(cell.above());
            if (above.getBlock() instanceof FallingBlock && !shape.contains(cell.above())) {
                return "sand or gravel over it";
            }
        }
        return null;
    }

    /** (The ground is read through a crown, {@link GroundTop}, so one that hangs to the ground is asked for.) */
    private static boolean leaves(LevelAccessor level, BlockPos pos) {
        return level.getBlockState(pos).is(BlockTags.LEAVES);
    }

    /** How uneven the ground over a site is (the sum of the bank's and roof's steps up): the flattest facing wins. */
    static int unevenness(LevelAccessor level, Site site) {
        int g = site.origin().getY(), sum = 0;
        for (int[] c : NEAR_LEVEL) {
            sum += Math.abs(ground(level, site, c[0], c[1]) - g);
        }
        return sum;
    }

    /** The fitting burrow with its top at {@code origin}, facing where the ground lies flattest; null when none fits. */
    @Nullable
    public static Site best(LevelAccessor level, BlockPos origin, int seaLevel, net.minecraft.util.RandomSource random) {
        Site best = null;
        int bestScore = Integer.MAX_VALUE;
        List<Direction> ways = new ArrayList<>(Direction.Plane.HORIZONTAL.stream().toList());
        java.util.Collections.shuffle(ways, new java.util.Random(random.nextLong()));
        for (Direction d : ways) {
            Site s = new Site(origin, d);
            if (unfit(level, s, seaLevel) == null) {
                int score = unevenness(level, s);
                if (score < bestScore) {
                    best = s;
                    bestScore = score;
                }
            }
        }
        return best;
    }

    // --- Digging one whole (new land, the command) ---

    /**
     * Digs the whole burrow at {@code site}: the trench, the tunnel and chamber in shadow air under the turf lip, the
     * trodden floors, a soil lining where it meets stone, the grass's tufts cleared off the way in, and the bank of dug
     * earth at its final heights. Flags {@link Block#UPDATE_CLIENTS} (world generation's way: no neighbour updates).
     */
    public static void digWhole(LevelAccessor level, Site site) {
        int flags = Block.UPDATE_CLIENTS;
        List<BlockPos> cells = cells(site);
        java.util.Set<BlockPos> shape = new java.util.HashSet<>(cells);
        for (BlockPos cell : cells) {                    // the soil lining where the burrow meets stone
            for (BlockPos n : BlockPos.betweenClosed(cell.offset(-1, -1, -1), cell.offset(1, 1, 1))) {
                if (!shape.contains(n) && level.getBlockState(n).is(BlockTags.BASE_STONE_OVERWORLD)) {
                    level.setBlock(n.immutable(), DeepSoil.BLOCK.get().defaultBlockState(), flags);
                }
            }
        }
        for (int z = 0; z < TRENCH_LENGTH; z++) {
            for (Map.Entry<BlockPos, BlockState> e : trenchBite(site, z).entrySet()) {
                level.setBlock(e.getKey(), e.getValue(), flags);
            }
        }
        for (Piece p : PIECES) {
            level.setBlock(site.at(p.x(), p.y(), p.z()), pieceState(site, p), flags);
        }
        for (int x = 0; x <= 2; x++) {
            for (int z = 9; z <= 11; z++) {
                level.setBlock(site.at(x, CHAMBER_FLOOR_Y, z), BurrowBlocks.TRODDEN_EARTH.get().defaultBlockState(), flags);
            }
        }
        trimAll(level, site, flags);
        clearTufts(level, site, flags);
        for (Map.Entry<Long, Integer> e : CAPS.entrySet()) {
            setBank(level, site, keyX(e.getKey()), keyZ(e.getKey()), e.getValue(), flags);
        }
    }

    /** Works out every shadow air block's trims from the blocks round it. */
    static void trimAll(LevelAccessor level, Site site, int flags) {
        for (BlockPos p : inside(site)) {
            BlockState s = level.getBlockState(p);
            if (s.getBlock() instanceof BurrowAirBlock air) {
                level.setBlock(p, air.trimmed(s, level, p), flags);
            }
        }
    }

    /** The cells where no grass grows: the trench, the bank, over the lip and the trodden way in. */
    static List<BlockPos> bare(Site site) {
        List<BlockPos> out = new ArrayList<>();
        for (int z = -3; z <= 5; z++) {
            out.add(site.at(0, 0, z));
        }
        for (int z = -3; z <= -1; z++) {
            out.add(site.at(-1, 0, z));
            out.add(site.at(1, 0, z));
        }
        for (long k : CAPS.keySet()) {
            out.add(site.at(keyX(k), 0, keyZ(k)));
        }
        return out;
    }

    static void clearTufts(LevelAccessor level, Site site, int flags) {
        for (BlockPos p : bare(site)) {
            for (int dy = 0; dy <= 2; dy++) {
                BlockPos q = p.above(dy);
                BlockState s = level.getBlockState(q);
                if (!s.isAir() && s.canBeReplaced() && s.getFluidState().isEmpty() && !(s.getBlock() instanceof SpoilBlock)) {
                    level.setBlock(q, Blocks.AIR.defaultBlockState(), flags);
                }
            }
        }
    }

    /**
     * Sets the bank at a frame column to so many layers of dug earth (0 clears it): it stands on the column's ground, which
     * may lie a block over the top. A column is never more than 8 layers.
     */
    public static void setBank(LevelAccessor level, Site site, int x, int z, int layers, int flags) {
        BlockPos base = bankCell(level, site, x, z);
        BlockState s = layers <= 0 ? Blocks.AIR.defaultBlockState()
                : ((SpoilBlock) BurrowBlocks.SPOIL.get()).layers(Math.min(SpoilBlock.MAX_LAYERS, layers));
        level.setBlock(base, s, flags);
    }

    /** The cell a bank column's dug earth stands in: the first cell over its ground (or the earth already there). */
    public static BlockPos bankCell(BlockGetter level, Site site, int x, int z) {
        BlockPos p = site.at(x, 0, z);
        BlockState s = level.getBlockState(p);
        return !(s.getBlock() instanceof SpoilBlock) && s.isCollisionShapeFullBlock(level, p) ? p.above() : p;
    }

    /** How many layers the bank holds at a frame column now. */
    public static int bankAt(BlockGetter level, Site site, int x, int z) {
        return SpoilBlock.layersAt(level.getBlockState(bankCell(level, site, x, z)));
    }

    /** Whether the land the burrow lies in is made and loaded now (from two blocks before its trench's top, as {@link #open} looks, to the chamber's far corner). */
    static boolean ready(LevelAccessor level, Site site) {
        BlockPos a = site.at(0, 0, -2), b = site.at(2, 0, 11);
        return LandReady.box(level, a.getX(), a.getZ(), b.getX(), b.getZ());
    }

    /** Whether its way in is open: nothing solid over the trench or on the two blocks before its top (a floor laid over it, a fence). */
    static boolean open(LevelAccessor level, Site site) {
        for (int z = -2; z < TRENCH_LENGTH; z++) {
            BlockPos at = site.at(0, 0, z);
            BlockState s = level.getBlockState(at);
            if (!s.is(BlockTags.LEAVES) && !s.getCollisionShape(level, at).isEmpty()) {
                return false;
            }
        }
        return true;
    }

    /**
     * Whether a line out runs into something at frame point (x, z) on the grass: a fence, a wall, a trunk (over a block high; a
     * step of one it is lifted onto at its line's end, {@link WarthogEntity#standOnGround}). Leaves count for nothing, as in {@link #open}.
     */
    static boolean barred(LevelAccessor level, Site site, double x, double z) {
        BlockPos at = site.at((int) Math.floor(x), 0, (int) Math.floor(z));
        if (level.getBlockState(at).is(BlockTags.LEAVES)) {
            return false;
        }
        var shape = level.getBlockState(at).getCollisionShape(level, at);
        return !shape.isEmpty() && (shape.max(Direction.Axis.Y) > 1.0
                || !level.getBlockState(at.above()).getCollisionShape(level, at.above()).isEmpty());
    }

    /** Whether the burrow stands whole: every piece and trench cell dug, the shadow air in place (a broken roof turns it to air). */
    public static boolean whole(LevelAccessor level, Site site) {
        for (int z = 0; z < TRENCH_LENGTH; z++) {
            if (!dug(level, site, z)) {
                return false;
            }
        }
        for (Piece p : PIECES) {
            if (!dug(site, p, level.getBlockState(site.at(p.x(), p.y(), p.z())))) {
                return false;
            }
        }
        return true;
    }
}
