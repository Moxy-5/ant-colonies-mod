package com.antcolonies.savanna.curtain;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import com.antcolonies.savanna.block.AcaciaLeavesBlock;
import com.antcolonies.savanna.block.AcaciaLimbBlock;
import com.antcolonies.savanna.block.AcaciaLimbBlockEntity;
import com.antcolonies.savanna.block.DryGrassBlock;
import com.antcolonies.savanna.block.ground.DustDriftBlock;
import com.antcolonies.savanna.block.kopje.CaveRootBlock;
import com.antcolonies.savanna.registry.CurtainBlocks;
import com.antcolonies.savanna.registry.GroundBlocks;
import com.antcolonies.savanna.registry.KopjeBlocks;
import com.antcolonies.savanna.registry.SavannaBlocks;
import com.antcolonies.savanna.registry.SteppeTreeBlocks;
import com.antcolonies.savanna.tree.acacia.JsMath;
import com.antcolonies.savanna.tree.acacia.LimbCubes;
import com.antcolonies.savanna.tree.cube.CubeBrush;

import it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectRBTreeMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Clearable;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.LightBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.Vec3;

/**
 * The room to look at the driver ants' living curtain in: a bank of red soil washed out at the front, an old rock fig on its
 * edge with its roots down the face, and under it the nest's hollow behind glass, its floor at the level of the feet. A
 * burrow mouth on each side of the tree runs down into the hollow's sides. Built up from the ground, as a flat world has
 * only three blocks of soil. The same everywhere: nothing in it is rolled, and nothing in it falls, spreads or decays.
 *
 * <p>Everything is first drawn in the room's own blocks (i to the right as the player sees it, j up from the floor, k
 * towards the player; the hollow is i -2..1, j 0..1, k -1..1, the glass k 2), then turned to the side asked for. The roots
 * are the rock fig's own wood, in quarters of a block.
 */
public final class CurtainRoom {
    /**
     * @param origin the middle of the hollow's floor (its top face)
     * @param front  the side with the glass, towards the player
     * @param holes  the outer mouth of each hole
     * @param roof   the blocks whose underside is the roof the ants hang from
     * @param glass  the window's blocks
     */
    public record Built(Vec3 origin, Direction front, List<BlockPos> holes, List<BlockPos> roof, List<BlockPos> glass) {
    }

    /** How far the room's ground reaches from its middle, sideways and to the front and back, and how high it is cleared. */
    private static final int WIDE = 15, DEEP = 14, HIGH = 18;
    /** The middle of the ground (k). */
    private static final int MIDDLE = 0;
    /** How far the ground is filled where it dips. */
    private static final int FILL = 4;
    /** The bank's top over the hollow, the row the glass and the cut face stand in. */
    private static final int TOP = 4, FACE = 2;
    /** Set without a word to the neighbours, so nothing drops while the room goes up. */
    private static final int QUIET = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS;
    /** The rock fig's barks in its limb's model. */
    private static final int BARK = 0, ROOT = 2;

    /** The hollow's cells beyond the free middle: niches at its sides and back corners ({i, j, k}). */
    private static final int[][] NICHES = {
            {-3, 0, -1}, {-3, 1, -1}, {-3, 0, 0}, {-3, 1, 0}, {-3, 0, 1}, {-3, 0, -2}, {-3, 1, -2}, {-2, 0, -2},
            {2, 0, -1}, {2, 1, -1}, {2, 0, 0}, {2, 1, 0}, {2, 1, 1}, {2, 0, 1}, {2, 0, -2}, {2, 1, -2}, {1, 1, -2}};
    /** The two burrows, from the mouth down to the hollow. */
    private static final int[][][] BURROWS = {
            {{-6, 1, 2}, {-6, 1, 1}, {-6, 1, 0}, {-5, 1, 0}, {-4, 1, 0}, {-4, 1, -1}, {-4, 0, -1}},
            {{5, 2, 2}, {5, 2, 1}, {5, 2, 0}, {4, 2, 0}, {4, 1, 0}, {3, 1, 0}, {3, 1, -1}}};
    private static final int[][] GLASS = {{-2, 0}, {-1, 0}, {0, 0}, {1, 0}, {-2, 1}, {-1, 1}, {0, 1}, {1, 1}, {-3, 0}, {2, 0}, {2, 1}};

    private final Long2ObjectRBTreeMap<BlockState> plan = new Long2ObjectRBTreeMap<>();
    /** Wood in quarters of a block. */
    private final Long2IntOpenHashMap bark = new Long2IntOpenHashMap(), roots = new Long2IntOpenHashMap();
    private final int[][] tops = new int[2 * WIDE][2 * DEEP + 1];

    private CurtainRoom() {
    }

    /**
     * Builds it.
     *
     * @param ground the block (air) standing on the flat ground where the middle of the window's foot will be
     * @param front  the way the window looks
     */
    public static Built build(ServerLevel level, BlockPos ground, Direction front) {
        if (front.getAxis().isVertical()) {
            throw new IllegalArgumentException("the window looks to a side, not " + front);
        }
        CurtainRoom room = new CurtainRoom();
        room.draw();
        Place at = new Place(ground.immutable(), front, front.getCounterClockWise());
        room.put(level, at);
        List<BlockPos> holes = new ArrayList<>(), roof = new ArrayList<>(), glass = new ArrayList<>();
        for (int[][] burrow : BURROWS) {
            holes.add(at.block(burrow[0][0], burrow[0][1], burrow[0][2]));
        }
        for (int k = -1; k <= 1; k++) {
            for (int i = -2; i <= 1; i++) {
                roof.add(at.block(i, 2, k));
            }
        }
        for (int[] g : GLASS) {
            glass.add(at.block(g[0], g[1], FACE));
        }
        Vec3 origin = Vec3.atBottomCenterOf(at.block(0, 0, 0)).subtract(Vec3.atLowerCornerOf(at.right().getNormal()).scale(0.5));
        return new Built(origin, front, List.copyOf(holes), List.copyOf(roof), List.copyOf(glass));
    }

    /** Where the room's own blocks are in the world. */
    private record Place(BlockPos ground, Direction front, Direction right) {
        BlockPos block(int i, int j, int k) {
            return ground.relative(right, i).above(j).relative(front, k - FACE);
        }

        Rotation turn() {
            return switch (front) {
                case WEST -> Rotation.CLOCKWISE_90;
                case NORTH -> Rotation.CLOCKWISE_180;
                case EAST -> Rotation.COUNTERCLOCKWISE_90;
                default -> Rotation.NONE;
            };
        }

        /** A quarter's place in its block, turned. */
        int quarter(int x, int y, int z) {
            int a = 2 * x - 3, b = 2 * z - 3;
            int wx = (a * right.getStepX() + b * front.getStepX() + 3) / 2, wz = (a * right.getStepZ() + b * front.getStepZ() + 3) / 2;
            return LimbCubes.bit(wx, y, wz);
        }
    }

    // ---------------------------------------------------------------- the drawing

    private void draw() {
        land();
        hollow();
        tree();
        roots();
        wood();
        plan.replaceAll((at, state) -> { // (turf with soil on it would die to dirt)
            BlockState over = plan.get(BlockPos.offset(at, Direction.UP));
            return state.is(GroundBlocks.STRAW_TURF.get()) && over != null && !gives(over) ? GroundBlocks.RED_EARTH.get().defaultBlockState() : state;
        });
        dress();
    }

    private static long key(int i, int j, int k) {
        return BlockPos.asLong(i, j, k);
    }

    private void set(int i, int j, int k, BlockState state) {
        plan.put(key(i, j, k), state);
    }

    private void air(int i, int j, int k) {
        plan.remove(key(i, j, k));
    }

    private boolean open(int i, int j, int k) {
        return !plan.containsKey(key(i, j, k));
    }

    private static double noise(double x, double y, double z, int salt) {
        return JsMath.vnoise3(x, y, z, salt);
    }

    private static double hash(int x, int y, int z, int salt) {
        return CubeBrush.hash(x, y, z, salt);
    }

    /** How far out a place is, 1 at the edge of the room's ground. */
    private static double out(int i, int k) {
        return JsMath.hypot((i + 0.5) / WIDE, (k - MIDDLE) / (double) DEEP);
    }

    private static boolean inside(int i, int k) {
        return out(i, k) < 1;
    }

    private int top(int i, int k) {
        return i < -WIDE || i >= WIDE || k < -DEEP || k > DEEP ? 0 : tops[i + WIDE][k + DEEP];
    }

    /** The bank's height, in blocks and parts of one: a rounded hillock, its front washed away. */
    private static double height(int i, int k) {
        double x = i + 0.5, z = k;
        double wobble = noise(x * 0.27, 0, z * 0.27, 7) - 0.5;
        double u = JsMath.hypot(x / (12.4 + 2.6 * wobble), (z + 0.6) / (z > 0 ? 8.2 : 11.4 + 2.4 * wobble));
        double h = 4.8 * (1 - JsMath.smoothStep(0.26, 1, u)) + (noise(x * 0.5, 3, z * 0.5, 11) - 0.5) * 0.9 * Math.min(1, 3 * (1 - u));
        double side = Math.abs(x);
        if (side < 4 && k > FACE) {
            return 0;
        }
        if (side < 4 && k == FACE && (i == -4 || i == 1)) {
            return TOP - 0.7; // the edge has crumbled
        }
        if (side < 4 && k > -3) {
            h = Math.max(h, TOP + 0.05 + Math.min(0.4, Math.max(0, h - TOP))); // over the hollow the roof is whole
        }
        if (side >= 4 && side < 7) { // the burrows open in the face, over a fan of what was carried out
            h = k > FACE ? Math.min(h + 0.6, 1.72 - 0.5 * (k - FACE) - 0.3 * Math.abs(side - 5.5)) : k > -1 ? Math.max(h, side < 6 ? 3.7 : x < 0 ? 2.3 : 3.3) : h;
        }
        return Math.max(0, h);
    }

    private void land() {
        for (int k = -DEEP; k <= DEEP; k++) {
            for (int i = -WIDE; i < WIDE; i++) {
                if (!inside(i, k)) {
                    continue;
                }
                double h = height(i, k);
                int top = tops[i + WIDE][k + DEEP] = (int) h;
                for (int j = 0; j < top; j++) {
                    set(i, j, k, soil(i, j, k));
                }
                BlockState floor = top > 0 ? soil(i, -1, k) : apron(i, k);
                if (floor != null) {
                    set(i, -1, k, floor);
                }
            }
        }
        for (int k = -DEEP; k <= DEEP; k++) {
            for (int i = -WIDE; i < WIDE; i++) {
                if (inside(i, k)) {
                    skin(i, k);
                }
            }
        }
    }

    /** The bank's soil: red, stony lower down, with an ochre bed in it. */
    private static BlockState soil(int i, int j, int k) {
        double n = noise(i * 0.45, j * 1.3, k * 0.45, 23), r = hash(i, j, k, 29);
        if (j <= 1 && n > 0.62 - 0.1 * j) {
            return GroundBlocks.OCHRE_EARTH.get().defaultBlockState();
        }
        return (r < (j <= 1 ? 0.3 : 0.12) ? GroundBlocks.RED_EARTH_PEBBLE : GroundBlocks.RED_EARTH).get().defaultBlockState();
    }

    /** The level ground round the bank: washed red soil, then ochre, then straw turf in ragged patches, then what was there (null). */
    private static BlockState apron(int i, int k) {
        double far = out(i, k), u = far + (noise(i * 0.3, 0, k * 0.3, 41) - 0.5) * 0.5 + (hash(i, 0, k, 43) - 0.5) * (far > 0.7 ? 0.24 : 0.12);
        if (Math.abs(i + 0.5) < 4 && k > 0) {
            u -= 0.16; // the wash out of the cut runs on to the front
        }
        return u < 0.55 ? (hash(i, 1, k, 47) < 0.2 ? GroundBlocks.RED_EARTH_PEBBLE : GroundBlocks.RED_EARTH).get().defaultBlockState()
                : u < 0.64 ? GroundBlocks.OCHRE_EARTH.get().defaultBlockState()
                : u < 0.84 ? GroundBlocks.STRAW_TURF.get().defaultBlockState() : null;
    }

    /** What lies on the bank: loose soil heaped round the tree and between its steps, turf farther off. */
    private void skin(int i, int k) {
        int top = top(i, k);
        double part = height(i, k) - top, x = i + 0.5;
        boolean cut = Math.abs(x) < 7 && k == FACE || Math.abs(x) < 4 && k > FACE, fan = Math.abs(x) < 7 && k > FACE;
        double heap = 1 - Math.abs(JsMath.hypot(x / 1.15, k - 0.2) - 3.3) / 1.7 + (noise(x * 0.8, 9, k * 0.8, 53) - 0.5) * 0.7;
        boolean loose = top >= 3 && heap > 0, bare = fan || noise(x * 0.22, 5, k * 0.22, 59) < 0.36;
        if (top > 0 && !loose && !bare) {
            set(i, top - 1, k, GroundBlocks.STRAW_TURF.get().defaultBlockState());
        } else if (loose) {
            set(i, top - 1, k, GroundBlocks.RED_DUST_EARTH.get().defaultBlockState());
        }
        if (cut) {
            return;
        }
        // the slope between two steps is loose soil, up to half a block of it
        int deep = loose ? (int) Math.ceil(heap * 5) : bare ? Math.min(top == 0 && !fan ? 2 : 4, JsMath.round(part * 5)) : 0;
        if (loose && deep > 5 && k < FACE - 1) { // the heap's crest
            set(i, top, k, GroundBlocks.RED_DUST_EARTH.get().defaultBlockState());
        } else if (deep > 0 && (top > 0 || part > (fan ? 0.12 : 0.3))) {
            drift(i, top, k, deep);
        }
    }

    private void drift(int i, int j, int k, int layers) {
        set(i, j, k, GroundBlocks.RED_DUST_DRIFT.get().defaultBlockState().setValue(DustDriftBlock.LAYERS, Math.max(1, Math.min(4, layers))));
    }

    private void hollow() {
        BlockState calm = GroundBlocks.HARDPAN_FLAT.get().defaultBlockState(), warm = GroundBlocks.DUST_EARTH.get().defaultBlockState(),
                ochre = GroundBlocks.OCHRE_EARTH.get().defaultBlockState(), dust = GroundBlocks.RED_DUST_EARTH.get().defaultBlockState(),
                red = GroundBlocks.RED_EARTH.get().defaultBlockState();
        // its walls, then the free room cut out of them
        for (int j = 0; j <= 1; j++) {
            for (int i = -4; i <= 3; i++) {
                for (int k = -3; k <= -2; k++) {
                    boolean mid = i >= -2 && i <= 1;
                    set(i, j, k, mid ? calm : k == -3 || hash(i, j, k, 71) < 0.5 ? warm : ochre);
                }
            }
            for (int k = -1; k <= 1; k++) {
                set(-4, j, k, hash(-4, j, k, 73) < 0.5 ? ochre : red);
                set(3, j, k, hash(3, j, k, 73) < 0.5 ? ochre : red);
            }
        }
        for (int k = -2; k <= 1; k++) {
            for (int i = -3; i <= 2; i++) {
                set(i, -1, k, dust);
                set(i, 2, k, red);
                if (k > -2 && i > -3 && i < 2) {
                    air(i, 0, k);
                    air(i, 1, k);
                }
            }
        }
        for (int[] n : NICHES) {
            air(n[0], n[1], n[2]);
        }
        for (int[][] burrow : BURROWS) {
            for (int[] b : burrow) {
                air(b[0], b[1], b[2]);
            }
            int[] mouth = burrow[0];
            for (int k = 0; k <= FACE; k++) { // soil over the way in, so the mouth is dark
                set(mouth[0], mouth[1] + 1, k, red);
            }
            for (int n = 1; n < 4; n++) { // and dark soil round it, farther in
                for (Direction d : Direction.values()) {
                    int i = burrow[n][0] + d.getStepX(), j = burrow[n][1] + d.getStepY(), k = burrow[n][2] + d.getStepZ();
                    if ((i < -4 || i > 3) && k < FACE && !open(i, j, k) && buried(i, j, k)) {
                        set(i, j, k, Blocks.BROWN_TERRACOTTA.defaultBlockState());
                    }
                }
            }
        }
        for (int i = -3; i <= 2; i++) {
            set(i, -1, FACE, red);
        }
        for (int[] g : GLASS) {
            set(g[0], g[1], FACE, CurtainBlocks.CLEAR_GLASS.get().defaultBlockState());
        }
        // roots hanging through the roof at the sides, clear of the middle
        hang(-3, 1, 0, 1);
        hang(2, 1, 1, 1);
        hang(1, 1, -2, 1);
        drift(-3, 0, 0, 2);
        drift(2, 0, 0, 1);
        // hidden light, low and warm
        BlockState glow = Blocks.LIGHT.defaultBlockState().setValue(LightBlock.LEVEL, 10);
        set(-3, 0, 1, glow);
        set(2, 0, -1, glow);
        set(-3, 0, -1, glow);
        // and over the front, so that the curtain is lit from the side one looks at it
        BlockState front = Blocks.LIGHT.defaultBlockState().setValue(LightBlock.LEVEL, 13);
        set(-1, 1, 1, front);
        set(0, 1, 1, front);
    }

    /** Whether a block touches no open air but a burrow's. */
    private boolean buried(int i, int j, int k) {
        for (Direction d : Direction.values()) {
            int[] by = {i + d.getStepX(), j + d.getStepY(), k + d.getStepZ()};
            if (by[1] >= 0 && open(by[0], by[1], by[2]) && Arrays.stream(BURROWS).flatMap(Arrays::stream).noneMatch(b -> Arrays.equals(b, by))) {
                return false;
            }
        }
        return true;
    }

    private void hang(int i, int j, int k, int length) {
        CaveRootBlock root = KopjeBlocks.CAVE_ROOT.get();
        for (int n = 0; n < length; n++) {
            set(i, j - n, k, root.defaultBlockState().setValue(CaveRootBlock.PART, root.part(n > 0, n < length - 1)));
        }
    }

    /** An old rock fig on the edge of the cut: a thick low trunk, boughs spreading from its fork, a wide flat crown. */
    private void tree() {
        for (int q = 0; q < 8 * 8 * 18; q++) { // two blocks thick, its corners worn off
            int x = q & 7, z = q >> 3 & 7, y = q >> 6;
            boolean corner = (x == 0 || x == 7) && (z == 0 || z == 7);
            if (!corner || y < 2) {
                bark.put(BlockPos.asLong(x - 4, 4 * TOP + y, z), 1);
            }
        }
        double[][] flares = {{-1.5, 0.3}, {-1.3, 2.1}, {1.4, 1.9}, {1.5, 0.2}, {0.3, -0.7}};
        for (double[] f : flares) {
            CubeBrush.taper(bark, List.of(new double[] {f[0], TOP + 0.3, f[1]}, new double[] {f[0] * 0.55, TOP + 1.8, 1 + (f[1] - 1) * 0.55}), 4, 3, 0.4);
        }
        // boughs: way (degrees from the right to the front), how far, how high its end
        double[][] boughs = {{20, 5.2, 10.6}, {75, 4.6, 10.2}, {130, 5.0, 10.9}, {185, 5.6, 10.4}, {245, 4.6, 10.8}, {305, 5.0, 10.3}};
        double y0 = TOP + 4.2;
        for (int n = 0; n < boughs.length; n++) {
            double a = Math.toRadians(boughs[n][0]), far = boughs[n][1], up = boughs[n][2], c = JsMath.cos(a), d = JsMath.sin(a), bend = n % 2 == 0 ? 0.5 : -0.5;
            double x = far * c, z = 1 + far * d;
            CubeBrush.taper(bark, List.of(new double[] {0.3 * c, y0, 1 + 0.3 * d}, new double[] {far * 0.35 * c - bend * d, y0 + 0.9, 1 + far * 0.35 * d + bend * c},
                    new double[] {far * 0.7 * c, up - 0.9, 1 + far * 0.7 * d}, new double[] {x, up, z}), n % 2 == 0 ? 4 : 3, 2, 0.45);
            CubeBrush.taper(bark, List.of(new double[] {far * 0.55 * c, up - 1.2, 1 + far * 0.55 * d},
                    new double[] {far * 0.75 * c + 1.6 * bend * d, up + 0.3, 1 + far * 0.75 * d - 1.6 * bend * c}), 2, 2, 1);
            leaves(x * 0.92, up + 0.3, 1 + (z - 1) * 0.92, 2.9, 1.5 + 0.2 * (n % 3), 2.8, 311 + 6 * n);
        }
        leaves(0.2, y0 + 3.3, 0.8, 4.2, 1.9, 4.0, 401);
    }

    /** A flat cushion of leaves: red young ones on top, dark ones and single hanging sprays under it. */
    private void leaves(double x, double y, double z, double wide, double high, double deep, int number) {
        for (int j = JsMath.floor(y - high) - 1; j <= y + high + 1; j++) {
            for (int k = JsMath.floor(z - deep) - 1; k <= z + deep + 1; k++) {
                for (int i = JsMath.floor(x - wide) - 1; i <= x + wide + 1; i++) {
                    double up = (j + 0.5 - y) / high, d = JsMath.hypot((i + 0.5 - x) / wide, up < 0 ? up * 1.5 : up, (k + 0.5 - z) / deep);
                    if (d + (hash(i, j, k, number) - 0.5) * 0.3 > 1) {
                        continue;
                    }
                    AcaciaLeavesBlock.Tone tone = up < -0.1 ? AcaciaLeavesBlock.Tone.SHADE : up > 0.55 && hash(i, j, k, number + 1) < 0.45 ? AcaciaLeavesBlock.Tone.TOP : AcaciaLeavesBlock.Tone.MID;
                    BlockState there = plan.get(key(i, j, k));
                    if (there == null || !(there.getBlock() instanceof AcaciaLeavesBlock) || there.getValue(AcaciaLeavesBlock.TONE) == AcaciaLeavesBlock.Tone.SHADE) {
                        set(i, j, k, SteppeTreeBlocks.ROCK_FIG.leaves().get().defaultBlockState().setValue(AcaciaLeavesBlock.TONE, tone));
                    }
                    if (up < 0 && d > 0.55 && open(i, j - 1, k) && hash(i, j, k, number + 2) < 0.3) {
                        set(i, j - 1, k, SteppeTreeBlocks.ROCK_FIG_DRAPE.get().defaultBlockState());
                    }
                }
            }
        }
    }

    /** Its bare roots: over the edge and down the face on both sides of the glass, over the bank, and into the hollow's back corners. */
    private void roots() {
        // the two great ones that frame the glass (x, y, z; z 3 is the face)
        root(3, 1, -0.5, 4.6, 1.3, -1.7, 4.3, 2.2, -2.7, 4.1, 3.1, -3.0, 3.2, 3.2, -2.9, 2.3, 3.2, -3.3, 1.3, 3.2, -3.3, 0.5, 3.3, -3.6, 0.2, 4.2, -3.3, 0.1, 5.4, -4.0, 0.1, 6.6);
        root(3, 1, 0.9, 4.6, 1.2, 1.9, 4.3, 2.2, 2.9, 4.0, 3.1, 3.4, 3.2, 3.2, 3.1, 2.3, 3.2, 3.5, 1.3, 3.2, 3.4, 0.5, 3.3, 3.8, 0.2, 4.2, 3.6, 0.1, 5.4);
        // thinner ones over the glass
        root(2, 1, 0.2, 4.4, 2.0, 0.5, 4.2, 3.1, 0.3, 3.4, 3.2, 0.9, 2.8, 3.2, 1.6, 2.4, 3.2, 2.6, 2.1, 3.2);
        root(2, 1, -0.6, 4.4, 2.0, -1.0, 4.2, 3.1, -1.2, 3.4, 3.2, -1.8, 2.8, 3.2, -2.0, 2.2, 3.2);
        root(1, 1, -1.1, 3.6, 3.15, -0.6, 3.0, 3.15, -0.5, 2.4, 3.15);
        root(1, 1, 2.0, 4.3, 2.6, 1.9, 3.7, 3.15, 2.2, 3.0, 3.15);
        // forks
        root(2, 1, -2.9, 3.6, 3.2, -3.9, 3.1, 3.2, -4.6, 2.7, 3.2, -5.3, 2.4, 3.15, -6.2, 2.3, 3.15, -6.4, 1.6, 3.15);
        root(2, 1, -3.3, 1.2, 3.2, -2.8, 0.6, 3.3, -2.7, 0.1, 3.6);
        root(2, 1, 3.4, 1.4, 3.2, 2.9, 0.7, 3.2, 2.8, 0.1, 3.5, 2.3, 0.1, 4.1);
        root(2, 1, 3.2, 3.8, 3.2, 4.3, 3.5, 3.2, 5.2, 3.2, 3.2, 6.1, 2.8, 3.15, 6.2, 1.9, 3.15);
        root(1, 1, 4.3, 3.4, 3.15, 4.6, 2.6, 3.15, 4.4, 1.9, 3.15);
        // over the bank
        creep(3, 1, -0.9, 0.7, -2.6, 0.4, -4.2, 0.3, -5.4, 0.9, -6.6, 0.4, -8.0, 1.2);
        creep(3, 1, 0.9, 0.5, 2.7, 0.2, 4.2, 0.6, 5.6, 0.2, 7.0, 0.8, 8.4, 0.2);
        creep(3, 1, 0.4, 0, 1.0, -1.8, 0.4, -3.4, 1.2, -5.2, 0.8, -7.0);
        creep(2, 1, -0.6, 0, -1.8, -1.7, -3.0, -3.0, -3.4, -4.6, -4.8, -5.6);
        creep(2, 1, 1.0, -1.8, 2.6, -2.8, 4.4, -3.2, 5.6, -4.6);
        // down the hollow's back corners
        root(2, 1, -2.4, 2.2, -1.4, -2.5, 1.4, -1.6, -2.8, 0.7, -1.5, -2.5, 0.1, -1.3);
        root(1, 1, -2.5, 1.4, -1.6, -2.3, 0.9, -1.8, -1.6, 0.5, -1.8);
        root(2, 1, 2.6, 2.2, -1.6, 2.7, 1.4, -1.6, 2.4, 0.7, -1.6, 2.7, 0.1, -1.3);
        root(1, 1, 2.6, 1.5, -1.6, 2.2, 1.7, -1.6, 1.3, 1.8, -1.7);
        root(1, 1, -2.8, 2.0, 0.7, -2.8, 1.3, 0.5, -2.9, 0.6, 0.7, -2.8, 0.1, 0.4);
    }

    /** A root along a bent line ({@code x, y, z} each), from so many quarters thick to so many. */
    private void root(int thick, int thin, double... at) {
        double whole = 0, done = 0;
        for (int n = 3; n < at.length; n += 3) {
            whole += JsMath.hypot(at[n] - at[n - 3], at[n + 1] - at[n - 2], at[n + 2] - at[n - 1]);
        }
        for (int n = 3; n < at.length; n += 3) {
            double part = JsMath.hypot(at[n] - at[n - 3], at[n + 1] - at[n - 2], at[n + 2] - at[n - 1]);
            int steps = Math.max(2, (int) Math.ceil(part * 8));
            for (int s = 0; s <= steps; s++) {
                double u = (double) s / steps;
                int quarters = JsMath.round(thick + (thin - thick) * Math.min(1, (done + part * u) / whole * 1.15));
                CubeBrush.brush(roots, at[n - 3] + (at[n] - at[n - 3]) * u, at[n - 2] + (at[n + 1] - at[n - 2]) * u, at[n - 1] + (at[n + 2] - at[n - 1]) * u, quarters, 8);
            }
            done += part;
        }
    }

    /** A root along the top of the bank ({@code x, z} pairs), lying on whatever height is there. */
    private void creep(int thick, int thin, double... at) {
        double[] line = new double[(at.length / 2 - 1) * 8 * 3];
        int m = 0;
        for (int n = 0; n + 3 < at.length; n += 2) {
            for (int s = 0; s < 8; s++) {
                double x = at[n] + (at[n + 2] - at[n]) * s / 8, z = at[n + 1] + (at[n + 3] - at[n + 1]) * s / 8;
                line[m++] = x;
                line[m++] = height(JsMath.floor(x), JsMath.floor(z)) + 0.2;
                line[m++] = z;
            }
        }
        root(thick, thin, line);
    }

    /** The wood that is not inside soil or glass, as limb blocks (their cubes are put with them). */
    private void wood() {
        for (Long2IntOpenHashMap of : List.of(bark, roots)) {
            of.keySet().removeIf((long c) -> {
                long at = cell(c);
                BlockState there = plan.get(at);
                return there != null && !gives(there);
            });
            of.keySet().forEach((long c) -> {
                BlockState there = plan.get(cell(c));
                if (there == null || !there.is(SteppeTreeBlocks.ROCK_FIG.limb().get())) {
                    AcaciaLimbBlock.Leaf leaf = there == null || !(there.getBlock() instanceof AcaciaLeavesBlock) ? AcaciaLimbBlock.Leaf.NONE
                            : switch (there.getValue(AcaciaLeavesBlock.TONE)) {
                                case TOP -> AcaciaLimbBlock.Leaf.TOP;
                                case SHADE -> AcaciaLimbBlock.Leaf.SHADE;
                                default -> AcaciaLimbBlock.Leaf.MID;
                            };
                    plan.put(cell(c), SteppeTreeBlocks.ROCK_FIG.limb().get().defaultBlockState().setValue(AcaciaLimbBlock.LEAF, leaf));
                }
            });
        }
    }

    private static long cell(long c) {
        return BlockPos.asLong(BlockPos.getX(c) >> 2, BlockPos.getY(c) >> 2, BlockPos.getZ(c) >> 2);
    }

    /** Whether wood takes this one's place: the crown's leaves, hanging things, loose soil, the hidden light. */
    private static boolean gives(BlockState state) {
        return state.getBlock() instanceof AcaciaLeavesBlock || state.getBlock() instanceof DustDriftBlock || state.getBlock() instanceof CaveRootBlock
                || state.is(SteppeTreeBlocks.ROCK_FIG_DRAPE.get()) || state.is(Blocks.LIGHT) || state.is(SteppeTreeBlocks.ROCK_FIG.limb().get());
    }

    /** Lanterns beside the glass, and dry grass where turf lies. */
    private void dress() {
        int crown = 4;
        while (crown < HIGH && !(plan.get(key(4, crown, 4)) instanceof BlockState s && s.getBlock() instanceof AcaciaLeavesBlock)) {
            crown++;
        }
        if (crown < HIGH) { // on a long chain from the crown
            for (int j = 4; j < crown; j++) {
                set(4, j, 4, Blocks.CHAIN.defaultBlockState());
            }
            set(4, 3, 4, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
        }
        set(-5, top(-5, 4), 4, Blocks.LANTERN.defaultBlockState());
        for (int k = -DEEP; k <= DEEP; k++) {
            for (int i = -WIDE; i < WIDE; i++) {
                int j = top(i, k);
                BlockState under = plan.get(key(i, j - 1, k));
                if (!inside(i, k) || under == null || !open(i, j, k) || Math.abs(i + 0.5) < 3 && k > FACE) {
                    continue;
                }
                double r = hash(i, 7, k, 83), thick = noise(i * 0.4, 2, k * 0.4, 89);
                boolean turf = under.is(GroundBlocks.STRAW_TURF.get());
                if (turf && r < thick * 0.3 && open(i, j + 1, k)) {
                    BlockState tall = SavannaBlocks.TALL_DRY_GRASS.get().defaultBlockState().setValue(DryGrassBlock.GROWTH, DryGrassBlock.Growth.DRY);
                    set(i, j, k, tall);
                    set(i, j + 1, k, tall.setValue(BlockStateProperties.DOUBLE_BLOCK_HALF, DoubleBlockHalf.UPPER));
                } else if (r < (turf ? 0.55 : 0.07)) {
                    set(i, j, k, SavannaBlocks.DRY_GRASS.get().defaultBlockState().setValue(DryGrassBlock.GROWTH, DryGrassBlock.Growth.DRY));
                }
            }
        }
    }

    // ---------------------------------------------------------------- into the world

    /** How far from the window's foot anything of it lies, at most (blocks). */
    public static final int REACH = 20;

    /** Every block of the world this takes the place of, the dips it would fill included. */
    public static List<BlockPos> takes(ServerLevel level, BlockPos ground, Direction front) {
        Place at = new Place(ground.immutable(), front, front.getCounterClockWise());
        List<BlockPos> all = new ArrayList<>();
        for (int k = -DEEP; k <= DEEP; k++) {
            for (int i = -WIDE; i < WIDE; i++) {
                for (int j = HIGH; j >= -FILL && inside(i, k); j--) {
                    BlockPos pos = at.block(i, j, k);
                    if (j < -1 && level.getBlockState(pos.above()).isCollisionShapeFullBlock(level, pos.above())) {
                        break;
                    }
                    all.add(pos);
                }
            }
        }
        return all;
    }

    private void put(ServerLevel level, Place at) {
        for (int k = -DEEP; k <= DEEP; k++) {
            for (int i = -WIDE; i < WIDE; i++) {
                if (!inside(i, k)) {
                    continue;
                }
                for (int j = HIGH; j >= 0; j--) {
                    BlockPos pos = at.block(i, j, k);
                    if (!level.getBlockState(pos).isAir()) {
                        Clearable.tryClear(level.getBlockEntity(pos));
                        level.setBlock(pos, Blocks.AIR.defaultBlockState(), QUIET);
                    }
                }
                for (int j = -1; j >= -FILL; j--) { // a dip in the ground
                    BlockPos pos = at.block(i, j, k);
                    if (level.getBlockState(pos).isCollisionShapeFullBlock(level, pos)) {
                        break;
                    }
                    level.setBlock(pos, soil(i, j, k), QUIET);
                }
            }
        }
        Long2ObjectRBTreeMap<LimbCubes.Builder> cubes = new Long2ObjectRBTreeMap<>();
        cubes(cubes, bark, BARK, at);
        cubes(cubes, roots, ROOT, at);
        Rotation turn = at.turn();
        List<BlockPos> put = new ArrayList<>();
        for (int j = -1; j <= HIGH; j++) { // from below, so everything has its ground
            for (Long2ObjectMap.Entry<BlockState> e : plan.long2ObjectEntrySet()) {
                long c = e.getLongKey();
                if (BlockPos.getY(c) != j) {
                    continue;
                }
                BlockPos pos = at.block(BlockPos.getX(c), j, BlockPos.getZ(c));
                level.setBlock(pos, e.getValue().rotate(turn), QUIET);
                put.add(pos);
                LimbCubes.Builder wood = cubes.get(c);
                if (wood != null && level.getBlockEntity(pos) instanceof AcaciaLimbBlockEntity limb) {
                    limb.setCubes(wood.build());
                }
            }
        }
        for (BlockPos pos : put) { // (nothing is left standing that the next block change beside it would drop)
            BlockState state = level.getBlockState(pos);
            if (!state.isAir() && !state.canSurvive(level, pos)) {
                level.setBlock(pos, Blocks.AIR.defaultBlockState(), QUIET);
            }
        }
    }

    private static void cubes(Long2ObjectRBTreeMap<LimbCubes.Builder> into, Long2IntOpenHashMap cells, int tile, Place at) {
        cells.keySet().forEach((long c) -> {
            int b = at.quarter(BlockPos.getX(c) & 3, BlockPos.getY(c) & 3, BlockPos.getZ(c) & 3);
            into.computeIfAbsent(cell(c), n -> new LimbCubes.Builder()).put(b & 3, b >> 4, b >> 2 & 3, tile);
        });
    }
}
