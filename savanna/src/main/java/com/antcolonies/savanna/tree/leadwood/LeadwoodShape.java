package com.antcolonies.savanna.tree.leadwood;

import java.util.List;
import java.util.Random;

import com.antcolonies.savanna.tree.cube.CubeTree;

import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.minecraft.core.BlockPos;

/**
 * The dead leadwoods of the deadwood flats as quarter-block cubes (Neon's page {@code
 * references/deadwood_flats/neon_intro_and_trees.html}, its {@code addDeadLimb} and the three trees built of it): a
 * standing sentinel, a broken stag and a fallen trunk, each a handful of limbs, each limb a curve of cubes joined face to
 * face. Two more came with the dead forest (the user, 2026-12-14, from the page {@code node tools/dead_forest_look.js} writes): an old
 * giant, the sentinel half as big again, and a slim pole. {@link #page} is a page's own tree, held to it cube for cube by the build's
 * check; {@link #grown} is a tree of the game's, the same limbs bent, leaned, stretched, mirrored and snapped by its seed, so no two are alike.
 *
 * <p>A cell is a quarter of a block, its place counted from the corner of the foot's block ({@link BlockPos#asLong}); the
 * page's few cubes of an odd size lie an eighth off that grid and are moved onto it, always the same way. Plain code, no
 * game in it.
 */
public final class LeadwoodShape {
    /**
     * The pages' trees: standing whole, snapped off short, lying; an old giant and a slim pole (a young tree that died among the
     * others). Their order is kept in the seeds of worlds that are there ({@link #seed}): new ones go at the end.
     */
    public enum Form {
        SENTINEL(1, 1, 1), STAG(1, 1, 1), TRUNK(1, 1, 1), GIANT(1.62, 1.5, 1.62 * 1.6), POLE(1, 1, 1.6);

        /** By its list of limbs: how many times as big, its wood as thick, and laid in how many times the steps. */
        final double big, thick, fine;

        Form(double big, double thick, double fine) {
            this.big = big;
            this.thick = thick;
            this.fine = fine;
        }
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

    private static final List<Limb> POLE = List.of(
            limb(-0.5, 0.12, 0.2, -0.2, 0.25, 0.1, 0, 0.5, 0, 0.12, 0.24, 5, WHOLE, 0),
            limb(0.5, 0.12, -0.1, 0.2, 0.25, 0, 0, 0.5, 0, 0.12, 0.24, 5, WHOLE, 0),
            limb(0, 0.2, 0, 0.3, 2.9, -0.15, -0.1, 5.6, 0.2, 0.27, 0.12, 26, WHOLE, 0),
            limb(0.1, 3.1, 0, 0.7, 3.7, 0.3, 1.1, 4.5, 0.4, 0.14, 0.10, 8, BOUGH, 0),
            limb(0, 4.2, 0.1, -0.5, 4.7, -0.3, -0.8, 5.3, -0.5, 0.13, 0.10, 7, BOUGH, 0));

    private static List<Limb> limbs(Form form) {
        return switch (form) {
            case SENTINEL, GIANT -> SENTINEL;
            case STAG -> STAG;
            case TRUNK -> TRUNK;
            case POLE -> POLE;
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
        double ca = Math.cos(yaw * Math.PI / 180), sa = Math.sin(yaw * Math.PI / 180), big = scale * form.big;
        LongOpenHashSet cells = new LongOpenHashSet();
        for (Limb limb : limbs(form)) {
            lay(cells, form, limb, 1, p -> new double[] {0.5 + (p[0] * ca - p[2] * sa) * big, p[1] * big, 0.5 + (p[0] * sa + p[2] * ca) * big});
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

    /** The seed of a tree of this form, its looks by 32 bits of dice: the form stands over them, so the tree book and a tree's foot keep it with the seed. */
    public static long seed(Form form, long dice) {
        return form.ordinal() + 1L << 32 | dice & 0xFFFFFFFFL;
    }

    /** The form of a tree by its seed ({@link #seed}); one of no form told is a tree from before the dead forest: 7 in 11 whole, the others snapped short. */
    public static Form form(long seed) {
        int told = (int) (seed >>> 32);
        return told > 0 && told <= Form.values().length ? Form.values()[told - 1] : dice(seed, 1).nextInt(11) < 7 ? Form.SENTINEL : Form.STAG;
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
        Drawn drawn = drawn(form, seed);
        List<Limb> limbs = limbs(form);
        LongOpenHashSet cells = new LongOpenHashSet();
        for (int i = 0; i < limbs.size(); i++) {
            if (drawn.left[i] > 0) {
                lay(cells, form, limbs.get(i), drawn.left[i], drawn.bend);
            }
        }
        if (trunk != null) {
            lay(trunk, form, limbs.get(trunk(form)), 1, drawn.bend);
        }
        return CubeTree.joined(cells);
    }

    /** How far a tree of this seed reaches from its foot's middle, along the blocks, in blocks: its limbs' ends, with no cube laid. */
    public static double reach(Form form, long seed) {
        Drawn drawn = drawn(form, seed);
        List<Limb> limbs = limbs(form);
        double most = 0;
        for (int i = 0; i < limbs.size(); i++) {
            for (double t = drawn.left[i]; t > 0.3; t -= 0.3) {
                double[] at = along(limbs.get(i), drawn.bend, t);
                most = Math.max(most, Math.max(Math.abs(at[0] - 0.5), Math.abs(at[2] - 0.5)));
            }
        }
        return most;
    }

    /** What a seed makes of a form's limbs: how they are bent, and how much of each is left. */
    private record Drawn(Bend bend, double[] left) {
    }

    private static Drawn drawn(Form form, long seed) {
        Random r = dice(seed, 2);
        double scale = (SMALLEST + (BIGGEST - SMALLEST) * r.nextDouble()) * form.big, tall = LOWEST + (TALLEST - LOWEST) * r.nextDouble();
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
        return new Drawn(bend, left);
    }

    /** Which of a form's limbs is the trunk: the last one that is never snapped. */
    private static int trunk(Form form) {
        int at = 0;
        while (limbs(form).get(at + 1).on() == WHOLE) {
            at++;
        }
        return at;
    }

    /** The trunk's cells a standing tree hangs by: cut off from the ground, it falls ({@link CubeTree#held}). */
    public static LongOpenHashSet held(long seed) {
        LongOpenHashSet trunk = new LongOpenHashSet();
        grown(form(seed), seed, trunk);
        return CubeTree.held(trunk);
    }

    /** How high a felled one's stump stands, in quarters. */
    private static final int STUMP = 4;

    /** The standing tree of this seed fallen ({@link CubeTree#fallen}). */
    public static CubeTree.Fallen fallen(long seed) {
        LongOpenHashSet trunk = new LongOpenHashSet(), all = grown(form(seed), seed, trunk);
        return CubeTree.fallen(all, trunk, seed, STUMP, 3);
    }

    /** Which way a lying trunk of new land lies, from its root end to its top ({@link Form#TRUNK}), as an angle. */
    public static double lies(long seed) {
        Random r = dice(seed, 2);
        r.nextDouble();
        r.nextDouble();
        return r.nextDouble() * 2 * Math.PI;
    }

    private static Random dice(long seed, long salt) {
        return new Random((seed & 0xFFFFFFFFL) * 0x9E3779B97F4A7C15L + salt * 0xC2B2AE3D27D4EB4FL);
    }

    /**
     * The page's {@code addDeadLimb}: a cube at each step of the curve, its middle on the quarter grid, as thick as the
     * limb is there; where a step goes more than one way at once, the cubes between, so the wood is joined face to face.
     * {@code left}: how much of the limb there is.
     */
    private static void lay(LongOpenHashSet cells, Form form, Limb limb, double left, Bend bend) {
        int steps = (int) Math.ceil(limb.steps() * form.fine);
        double[] p0 = bend.at(limb.from()), p1 = bend.at(limb.bend()), p2 = bend.at(limb.to());
        int[] last = null;
        for (int i = 0; i <= steps; i++) {
            double t = i / (double) steps, o = 1 - t;
            if (t > left) {
                return;
            }
            int[] at = new int[3];
            for (int k = 0; k < 3; k++) {
                at[k] = (int) Math.floor((o * o * p0[k] + 2 * o * t * p1[k] + t * t * p2[k]) * 4 + 0.5);
            }
            int n = Math.max(1, (int) Math.floor((limb.thick() + (limb.thin() - limb.thick()) * t) * form.thick * 2 / 0.25 + 0.5));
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

    /** The spot of a limb's line so far along it. */
    private static double[] along(Limb limb, Bend bend, double t) {
        double[] p0 = bend.at(limb.from()), p1 = bend.at(limb.bend()), p2 = bend.at(limb.to()), at = new double[3];
        for (int k = 0; k < 3; k++) {
            at[k] = (1 - t) * (1 - t) * p0[k] + 2 * (1 - t) * t * p1[k] + t * t * p2[k];
        }
        return at;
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
}
