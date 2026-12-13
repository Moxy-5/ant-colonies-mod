package com.antcolonies.savanna.tree.leadwood;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import it.unimi.dsi.fastutil.longs.LongArrayList;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;

/**
 * The dead leadwoods of the deadwood flats as quarter-block cubes (Neon's page {@code
 * references/deadwood_flats/neon_intro_and_trees.html}, its {@code addDeadLimb} and the three trees built of it): a
 * standing sentinel, a broken stag and a fallen trunk, each a handful of limbs, each limb a curve of cubes joined face to
 * face. {@link #page} is the page's own tree, held to it cube for cube by the build's check; {@link #grown} is a tree of
 * the game's, the same limbs bent, leaned, stretched, mirrored and snapped by its seed, so no two in a grove are alike.
 *
 * <p>A cell is a quarter of a block, its place counted from the corner of the foot's block ({@link BlockPos#asLong}); the
 * page's few cubes of an odd size lie an eighth off that grid and are moved onto it, always the same way. Plain code, no
 * game in it.
 */
public final class LeadwoodShape {
    /** The page's three trees: standing whole, snapped off short, lying. */
    public enum Form {
        SENTINEL, STAG, TRUNK
    }

    /**
     * One limb: a curve from {@code from} to {@code to} pulled toward {@code bend}, its half thickness from {@code thick}
     * to {@code thin}, laid in so many steps. {@code on}: the limb it grows out of (-1: the trunk or a root, always
     * there) and how far along that one (0 to 1).
     */
    private record Limb(double[] from, double[] bend, double[] to, double thick, double thin, int steps, int on, double along) {
    }

    private static Limb limb(double x0, double y0, double z0, double x1, double y1, double z1, double x2, double y2, double z2,
                             double thick, double thin, int steps, int on, double along) {
        return new Limb(new double[] {x0, y0, z0}, new double[] {x1, y1, z1}, new double[] {x2, y2, z2}, thick, thin, steps, on, along);
    }

    /** The trunk or a root: never snapped. */
    private static final int WHOLE = -1;
    /** A bough out of the trunk. */
    private static final int BOUGH = -2;

    private static final List<Limb> SENTINEL = List.of(
            limb(-1.3, 0.15, -0.3, -0.6, 0.35, -0.1, 0, 0.9, 0, 0.22, 0.45, 9, WHOLE, 0),
            limb(1.1, 0.15, 0.6, 0.5, 0.35, 0.3, 0, 0.9, 0, 0.20, 0.42, 9, WHOLE, 0),
            limb(0.1, 0.15, -1.2, 0, 0.4, -0.5, 0, 0.9, 0, 0.20, 0.42, 9, WHOLE, 0),
            limb(0, 0.25, 0, 0.35, 2.0, -0.2, -0.1, 3.8, 0.15, 0.56, 0.42, 18, WHOLE, 0),
            limb(-0.1, 3.6, 0.15, -1.6, 5.4, -0.6, -2.7, 7.6, -1.1, 0.34, 0.13, 24, BOUGH, 0),
            limb(-1.5, 5.3, -0.55, -2.2, 6.1, 0.5, -2.9, 6.7, 1.3, 0.22, 0.11, 14, 4, 0.45),
            limb(-1.9, 6.2, -0.8, -1.2, 7.2, -1.4, -0.7, 8.2, -1.7, 0.18, 0.10, 12, 4, 0.67),
            limb(-0.1, 3.7, 0.15, 1.5, 5.0, 0.8, 3.2, 6.6, 1.2, 0.32, 0.12, 24, BOUGH, 0),
            limb(1.6, 5.1, 0.8, 2.4, 6.4, -0.2, 2.9, 7.8, -0.8, 0.22, 0.10, 16, 7, 0.52),
            limb(2.3, 5.8, 1.0, 3.4, 5.7, 1.8, 4.1, 5.9, 2.2, 0.16, 0.10, 10, 7, 0.74),
            limb(0, 3.3, 0, 0.5, 4.7, -1.5, 1.1, 6.1, -2.5, 0.28, 0.12, 18, BOUGH, 0),
            limb(0.6, 4.8, -1.5, -0.4, 5.7, -2.2, -0.9, 6.5, -2.5, 0.17, 0.10, 10, 10, 0.55));

    private static final List<Limb> STAG = List.of(
            limb(-0.9, 0.15, 0.2, -0.4, 0.35, 0.1, 0, 0.7, 0, 0.18, 0.36, 7, WHOLE, 0),
            limb(0.8, 0.15, -0.4, 0.3, 0.35, -0.2, 0, 0.7, 0, 0.18, 0.36, 7, WHOLE, 0),
            limb(0, 0.25, 0, -0.25, 1.5, 0.1, 0.15, 2.7, -0.15, 0.44, 0.34, 14, WHOLE, 0),
            limb(0.15, 2.6, -0.15, 1.4, 3.6, 0.5, 2.6, 4.7, 0.9, 0.26, 0.11, 18, BOUGH, 0),
            limb(1.2, 3.5, 0.4, 0.9, 4.4, -0.4, 0.7, 5.1, -0.8, 0.18, 0.10, 10, 3, 0.45),
            limb(0.05, 2.4, -0.1, -0.8, 3.0, -0.6, -1.2, 3.5, -0.9, 0.24, 0.16, 9, BOUGH, 0));

    private static final List<Limb> TRUNK = List.of(
            limb(-2.8, 0.34, 0, 0, 0.30, 0.26, 2.9, 0.22, -0.12, 0.44, 0.24, 24, WHOLE, 0),
            limb(-2.7, 0.38, 0, -3.3, 1.05, 0.5, -3.7, 1.60, 0.75, 0.24, 0.11, 11, BOUGH, 0),
            limb(-2.7, 0.38, 0, -3.2, 0.85, -0.6, -3.6, 1.30, -1.0, 0.22, 0.11, 10, BOUGH, 0),
            limb(1.5, 0.28, 0.05, 2.3, 0.82, 0.8, 3.0, 1.35, 1.3, 0.18, 0.10, 12, BOUGH, 0),
            limb(2.4, 0.24, -0.05, 3.2, 0.28, -0.7, 3.9, 0.22, -1.1, 0.16, 0.10, 10, BOUGH, 0));

    private static List<Limb> limbs(Form form) {
        return switch (form) {
            case SENTINEL -> SENTINEL;
            case STAG -> STAG;
            case TRUNK -> TRUNK;
        };
    }

    /** Moves a point of the page's tree (from the foot's middle, in blocks) to where it is in this one. */
    private interface Bend {
        double[] at(double[] p);
    }

    private LeadwoodShape() {
    }

    /** The page's tree as it stands there: turned {@code yaw} degrees, {@code scale} times as big (its wood as thick). */
    public static LongOpenHashSet page(Form form, double yaw, double scale) {
        double ca = Math.cos(yaw * Math.PI / 180), sa = Math.sin(yaw * Math.PI / 180);
        LongOpenHashSet cells = new LongOpenHashSet();
        for (Limb limb : limbs(form)) {
            lay(cells, limb, 1, p -> new double[] {0.5 + (p[0] * ca - p[2] * sa) * scale, p[1] * scale, 0.5 + (p[0] * sa + p[2] * ca) * scale});
        }
        return cells;
    }

    /** The size of a game's tree by the page's (the page's own five: 0.88 to 1.08), and how much taller or lower it is drawn than wide. */
    static final double SMALLEST = 0.86, BIGGEST = 1.16, LOWEST = 0.92, TALLEST = 1.1;
    /** How far a standing one leans, at most: blocks out for each up. */
    static final double LEAN = 0.09;
    /** How far its wood wanders from the page's line, at most, in blocks, and over how many blocks it swings back. */
    static final double SWAY = 0.3, SWAY_OVER = 5.5;
    /** The chance that a limb has snapped, and how much of it is then left. */
    static final double SNAPPED = 0.3, SNAP_FROM = 0.35, SNAP_TO = 0.85;

    /** Which of the page's standing trees a seed is: 7 in 11 whole, the others snapped short (a lying one is put by new land itself). */
    public static Form standing(long seed) {
        return dice(seed, 1).nextInt(11) < 7 ? Form.SENTINEL : Form.STAG;
    }

    /**
     * A tree of the game's, by its seed: the page's limbs mirrored or not, stretched, leaning a little, their line
     * wandering, turned any way, some of the boughs snapped short with what grew beyond the break gone (real: a leadwood
     * stands dead for centuries, its wood too hard to rot, and loses a limb to the wind now and then).
     */
    public static LongOpenHashSet grown(Form form, long seed) {
        return grown(form, seed, null);
    }

    /** {@link #grown}; {@code trunk} (if any) is given the cells of its trunk alone, the roots and boughs left out. */
    private static LongOpenHashSet grown(Form form, long seed, LongOpenHashSet trunk) {
        Random r = dice(seed, 2);
        double scale = SMALLEST + (BIGGEST - SMALLEST) * r.nextDouble(), tall = LOWEST + (TALLEST - LOWEST) * r.nextDouble();
        double yaw = r.nextDouble() * 2 * Math.PI, ca = Math.cos(yaw), sa = Math.sin(yaw), mirror = r.nextBoolean() ? 1 : -1;
        double leaning = r.nextDouble() * 2 * Math.PI, lean = form == Form.TRUNK ? 0 : LEAN * r.nextDouble();
        double lx = Math.cos(leaning) * lean, lz = Math.sin(leaning) * lean;
        double a = r.nextDouble() * 2 * Math.PI, b = r.nextDouble() * 2 * Math.PI, sway = SWAY * r.nextDouble();
        boolean lies = form == Form.TRUNK;
        Bend bend = p -> {
            double x = p[0], y = p[1], z = p[2] * mirror;
            // how far along the wood this is: up a standing tree, from the middle of a lying one; nothing wanders at the foot
            double far = lies ? x : y, part = sway * Math.min(1, Math.abs(far) / 3);
            double sx = lies ? 0 : part * Math.sin(far * 2 * Math.PI / SWAY_OVER + a), sz = part * Math.sin(far * 2 * Math.PI / SWAY_OVER + b);
            x += sx + lx * y;
            z += sz + lz * y;
            return new double[] {0.5 + (x * ca - z * sa) * scale, y * scale * (lies ? 1 : tall), 0.5 + (x * sa + z * ca) * scale};
        };
        List<Limb> limbs = limbs(form);
        double[] left = new double[limbs.size()];
        for (int i = 0; i < left.length; i++) {
            Limb limb = limbs.get(i);
            double roll = r.nextDouble(), snap = SNAP_FROM + (SNAP_TO - SNAP_FROM) * r.nextDouble();
            left[i] = limb.on() == WHOLE ? 1 : limb.on() >= 0 && left[limb.on()] < limb.along() + 0.05 ? 0 : roll < SNAPPED ? snap : 1;
        }
        LongOpenHashSet cells = new LongOpenHashSet();
        for (int i = 0; i < left.length; i++) {
            if (left[i] > 0) {
                lay(cells, limbs.get(i), left[i], bend);
            }
        }
        if (trunk != null) {
            lay(trunk, limbs.get(trunk(form)), 1, bend);
        }
        return joined(cells);
    }

    /** Which of a form's limbs is the trunk: the last one that is never snapped. */
    private static int trunk(Form form) {
        int at = 0;
        while (limbs(form).get(at + 1).on() == WHOLE) {
            at++;
        }
        return at;
    }

    /** How high up its trunk a standing tree must be joined to the ground to stand (of the trunk's height, my pick: cut higher, it loses its crown). */
    static final double HOLDS = 0.62;

    /** The trunk's cells of a standing tree at {@link #HOLDS} of its height: cut off from the ground, it falls. */
    public static LongOpenHashSet held(long seed) {
        LongOpenHashSet trunk = new LongOpenHashSet(), out = new LongOpenHashSet();
        grown(standing(seed), seed, trunk);
        int top = 0;
        for (long c : trunk) {
            top = Math.max(top, BlockPos.getY(c));
        }
        for (long c : trunk) {
            if (BlockPos.getY(c) == (int) (top * HOLDS)) {
                out.add(c);
            }
        }
        return out;
    }

    /** A standing tree cut down: its stump where it stood, and the rest of it lying {@code way}. */
    public record Fallen(LongOpenHashSet stump, LongOpenHashSet log, Direction way) {
    }

    /** The stump left standing, in quarters of a block: so high, its broken edge up to so much higher. */
    private static final int STUMP = 4, JAGGED = 3;

    /**
     * The standing tree of this seed fallen: broken off a block or so up, turned over toward its heavier side (of the four
     * ways along the blocks, so its cubes stay whole), its trunk lying on the ground, its butt at the stump; the boughs
     * under it smashed, the others standing up from it.
     */
    public static Fallen fallen(long seed) {
        LongOpenHashSet trunk = new LongOpenHashSet(), all = grown(standing(seed), seed, trunk);
        double mx = 0, mz = 0;
        for (long c : all) {
            mx += BlockPos.getX(c) - 1.5;
            mz += BlockPos.getZ(c) - 1.5;
        }
        Direction way = Math.abs(mx) > Math.abs(mz) ? mx > 0 ? Direction.EAST : Direction.WEST : mz > 0 ? Direction.SOUTH : Direction.NORTH;
        int low = Integer.MIN_VALUE; // the trunk's farthest side that way: what it lies on
        for (long c : trunk) {
            if (!stands(seed, c)) {
                low = Math.max(low, along(c, way));
            }
        }
        LongOpenHashSet stump = new LongOpenHashSet(), log = new LongOpenHashSet();
        for (long c : all) {
            if (stands(seed, c)) {
                stump.add(c);
                continue;
            }
            int up = low - along(c, way), out = BlockPos.getY(c) + 3; // (clear of the stump)
            if (up >= 0) {
                int side = way.getAxis() == Direction.Axis.X ? BlockPos.getZ(c) : BlockPos.getX(c);
                int on = way.getAxisDirection() == Direction.AxisDirection.POSITIVE ? out : 3 - out;
                log.add(way.getAxis() == Direction.Axis.X ? BlockPos.asLong(on, up, side) : BlockPos.asLong(side, up, on));
            }
        }
        stump = joined(stump);
        log.removeAll(stump); // (a low bough come down on the stump breaks)
        return new Fallen(stump, joined(log), way);
    }

    /** How far a cell lies {@code way} of the foot's block's near side. */
    private static int along(long c, Direction way) {
        int on = way.getAxis() == Direction.Axis.X ? BlockPos.getX(c) : BlockPos.getZ(c);
        return way.getAxisDirection() == Direction.AxisDirection.POSITIVE ? on : 3 - on;
    }

    /** Whether a cell is the stump's when the tree has come down: under the break, jagged column by column. */
    private static boolean stands(long seed, long c) {
        long h = (BlockPos.getX(c) * 73428767L ^ BlockPos.getZ(c) * 912931L ^ seed * 0x9E3779B97F4A7C15L) * 0xBF58476D1CE4E5B9L;
        return BlockPos.getY(c) < STUMP + Math.floorMod(h >>> 40, JAGGED + 1);
    }

    /** Which way a lying trunk of new land lies, from its root end to its top ({@link Form#TRUNK}), as an angle. */
    public static double lies(long seed) {
        Random r = dice(seed, 2);
        r.nextDouble();
        r.nextDouble();
        return r.nextDouble() * 2 * Math.PI;
    }

    private static Random dice(long seed, long salt) {
        return new Random(seed * 0x9E3779B97F4A7C15L + salt * 0xC2B2AE3D27D4EB4FL);
    }

    /**
     * The page's {@code addDeadLimb}: a cube at each step of the curve, its middle on the quarter grid, as thick as the
     * limb is there; where a step goes more than one way at once, the cubes between, so the wood is joined face to face.
     * {@code left}: how much of the limb there is.
     */
    private static void lay(LongOpenHashSet cells, Limb limb, double left, Bend bend) {
        double[] p0 = bend.at(limb.from()), p1 = bend.at(limb.bend()), p2 = bend.at(limb.to());
        int[] last = null;
        for (int i = 0; i <= limb.steps(); i++) {
            double t = i / (double) limb.steps(), o = 1 - t;
            if (t > left) {
                return;
            }
            int[] at = new int[3];
            for (int k = 0; k < 3; k++) {
                at[k] = (int) Math.floor((o * o * p0[k] + 2 * o * t * p1[k] + t * t * p2[k]) * 4 + 0.5);
            }
            int n = Math.max(1, (int) Math.floor((limb.thick() + (limb.thin() - limb.thick()) * t) * 2 / 0.25 + 0.5));
            if (last != null) {
                int dx = at[0] - last[0], dy = at[1] - last[1], dz = at[2] - last[2];
                if ((dx != 0 ? 1 : 0) + (dy != 0 ? 1 : 0) + (dz != 0 ? 1 : 0) >= 2) {
                    cube(cells, last[0] + dx, last[1], last[2], n);
                    if (dy != 0 && dz != 0) {
                        cube(cells, last[0] + dx, last[1] + dy, last[2], n);
                    }
                }
            }
            cube(cells, at[0], at[1], at[2], n);
            last = at;
        }
    }

    /** The cells of a cube {@code n} quarters wide round a grid point, those under the ground left out. */
    private static void cube(LongOpenHashSet cells, int x, int y, int z, int n) {
        int x0 = x - n / 2, y0 = y - n / 2, z0 = z - n / 2;
        for (int i = 0; i < n; i++) {
            for (int j = Math.max(0, -y0); j < n; j++) {
                for (int k = 0; k < n; k++) {
                    cells.add(BlockPos.asLong(x0 + i, y0 + j, z0 + k));
                }
            }
        }
    }

    /** The biggest piece of wood joined face to face (a fork whose bough wandered away from under it is left out). */
    static LongOpenHashSet joined(LongOpenHashSet cells) {
        LongOpenHashSet left = new LongOpenHashSet(cells), best = new LongOpenHashSet();
        for (long start : new ArrayList<>(cells)) {
            if (!left.remove(start)) {
                continue;
            }
            LongOpenHashSet piece = new LongOpenHashSet();
            LongArrayList todo = new LongArrayList();
            todo.add(start);
            while (!todo.isEmpty()) {
                long c = todo.removeLong(todo.size() - 1);
                piece.add(c);
                for (Direction d : Direction.values()) {
                    long n = BlockPos.offset(c, d);
                    if (left.remove(n)) {
                        todo.add(n);
                    }
                }
            }
            if (piece.size() > best.size()) {
                best = piece;
            }
            if (left.size() <= best.size()) {
                break;
            }
        }
        return best;
    }
}
