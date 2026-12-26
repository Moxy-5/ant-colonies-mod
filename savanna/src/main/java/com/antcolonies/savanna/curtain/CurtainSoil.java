package com.antcolonies.savanna.curtain;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import org.joml.Vector3f;

import it.unimi.dsi.fastutil.longs.LongHeapPriorityQueue;

/**
 * The soil that is really there round a nest's room, cube by cube (4 to a block's side), and the ways over it. The room is not a
 * box: soil hangs along the roof's edge, the walls are bitten into, a corner may not be dug yet. The ants of a curtain walk on the
 * faces of these cubes, from face to face, round every edge; so no way of theirs goes through soil or over air.
 *
 * <p>All in the room's own blocks, as {@link CurtainMotion}. Never changed once made: when somebody digs, a new one is made.
 */
public final class CurtainSoil {
    /** What it holds, in whole blocks: from the corner {@link #X0} {@link #Y0} {@link #Z0}, a block's own corner in the room. */
    public static final int WIDE = 8, HIGH = 4, DEEP = 7;
    public static final float X0 = -4.0F, Y0 = -1.0F, Z0 = -3.5F;
    private static final int NX = 4 * WIDE, NY = 4 * HIGH, NZ = 4 * DEEP;
    /** The six sides: down, up, north, south, west, east; the opposite one is {@code side ^ 1}. */
    private static final int[] DX = {0, 0, 0, 0, -1, 1}, DY = {-1, 1, 0, 0, 0, 0}, DZ = {0, 0, -1, 1, 0, 0};
    private static final int DOWN = 0, UP = 1;
    /** Ants do not all take the same way: so many different ones there are from each hole (a pick). */
    private static final int KINDS = 3;
    private static final float CUBE = 0.25F, HALF = 0.125F;
    /** Feet this far off the soil, and this far from an edge she begins to turn round it (blocks). */
    private static final float OFF = 0.005F, TURNS = 0.08F;
    /** The highest lump on the floor she steps over; what is higher is a wall (blocks). */
    static final float LUMP = 0.5F;

    /** Whether each cube is soil. */
    private final boolean[] soil;
    /** For each hole and kind: from every face of the soil the next one on the way to the hole; -1 none, itself at the hole. */
    private final int[][] home = new int[2 * KINDS][];
    private final CurtainSpace space;

    /** Whether the cube with its middle there (in the room's blocks) is soil. */
    @FunctionalInterface
    public interface Ground {
        boolean isSoil(float x, float y, float z);
    }

    public CurtainSoil(CurtainSpace space, Ground ground) {
        this.space = space;
        soil = new boolean[NX * NY * NZ];
        for (int y = 0; y < NY; y++) {
            for (int z = 0; z < NZ; z++) {
                for (int x = 0; x < NX; x++) {
                    soil[cube(x, y, z)] = ground.isSoil(X0 + x * CUBE + HALF, Y0 + y * CUBE + HALF, Z0 + z * CUBE + HALF);
                }
            }
        }
    }

    private static int cube(int x, int y, int z) {
        return (y * NZ + z) * NX + x;
    }

    /** What lies outside of what it holds counts as soil: nobody walks there. */
    private boolean at(int x, int y, int z) {
        return x < 0 || y < 0 || z < 0 || x >= NX || y >= NY || z >= NZ || soil[cube(x, y, z)];
    }

    public boolean isSoil(float x, float y, float z) {
        return at(floor((x - X0) * 4), floor((y - Y0) * 4), floor((z - Z0) * 4));
    }

    private static int floor(float v) {
        return (int) Math.floor(v);
    }

    /** How high the soil on the floor lies there (blocks); 2 where it goes up as a wall. */
    float top(float x, float z) {
        int ix = floor((x - X0) * 4), iz = floor((z - Z0) * 4), y = floor(-Y0 * 4);
        float high = 0.0F;
        while (high <= LUMP && at(ix, y, iz)) {
            y++;
            high += CUBE;
        }
        return high > LUMP ? 2.0F : high;
    }

    /** The same for somebody who runs over it: she goes up and down a lump's side within a few steps, not in one. */
    float floorAt(float x, float z) {
        float high = top(x, z);
        for (int i = 0; i < 16; i++) {
            float far = (i & 1) == 0 ? 0.05F : 0.11F, turn = (float) (Math.PI / 4) * (i >> 1);
            float lump = top(x + far * (float) Math.cos(turn), z + far * (float) Math.sin(turn));
            if (lump <= LUMP) {
                high = Math.max(high, lump * (1.0F - far / 0.16F));
            }
        }
        return high;
    }

    /** Keeps somebody who runs about on the floor out of what is not dug: on the straight way from the middle to there, up to the soil. */
    void inside(Vector3f at) {
        float length = (float) Math.sqrt(at.x * at.x + at.z * at.z), free = 0.0F, x = at.x, z = at.z;
        for (float far = 0.05F; free < length; far += 0.05F) {
            float to = Math.min(far, length);
            if (walls(x * to / length, z * to / length)) {
                for (float half = (to - free) / 2; half > 0.002F; half /= 2) {
                    free += walls(x * (free + half) / length, z * (free + half) / length) ? 0.0F : half;
                }
                at.x = x * free / length;
                at.z = z * free / length;
                return;
            }
            free = to;
        }
    }

    private boolean walls(float x, float z) {
        return top(x - 0.07F, z - 0.07F) > LUMP || top(x + 0.07F, z - 0.07F) > LUMP || top(x - 0.07F, z + 0.07F) > LUMP || top(x + 0.07F, z + 0.07F) > LUMP;
    }

    // ---------------------------------------------------------------- faces: an open cube and the side of it where soil is

    private boolean isFace(int x, int y, int z, int side) {
        return !at(x, y, z) && at(x + DX[side], y + DY[side], z + DZ[side]);
    }

    private static int face(int x, int y, int z, int side) {
        return cube(x, y, z) * 6 + side;
    }

    private static int x(int face) {
        return face / 6 % NX;
    }

    private static int z(int face) {
        return face / 6 / NX % NZ;
    }

    private static int y(int face) {
        return face / 6 / NX / NZ;
    }

    /** The face she comes to from {@code face} over its edge at the side {@code to}: on the same plane, up a corner or round an edge. */
    private int over(int face, int to) {
        int side = face % 6, x = x(face) + DX[to], y = y(face) + DY[to], z = z(face) + DZ[to];
        if (at(x, y, z)) {
            return face / 6 * 6 + to;
        }
        int bx = x + DX[side], by = y + DY[side], bz = z + DZ[side];
        return at(bx, by, bz) ? face(x, y, z, side) : face(bx, by, bz, to ^ 1);
    }

    /** The way home from everywhere, by the hole on that side ({@code right}); searched when first asked for. */
    private int[] home(boolean right, int kind) {
        int which = (right ? KINDS : 0) + kind;
        if (home[which] == null) {
            home[which] = search(right ? space.right() : -space.left(), right ? 1 : -1, kind);
        }
        return home[which];
    }

    /** A face and how far it is, as one number: the nearer first, and the same order on the server and in every game. */
    private static long reached(float far, int face) {
        return (long) Float.floatToIntBits(far) << 32 | face;
    }

    /** The column of cubes in a hole where ants come into sight and are gone. */
    private static int mouth(float wall, int side) {
        return floor((side * (wall + 0.3F) - X0) * 4);
    }

    private int[] search(float wall, int side, int kind) {
        int[] next = new int[NX * NY * NZ * 6];
        float[] far = new float[next.length];
        Arrays.fill(next, -1);
        Arrays.fill(far, Float.MAX_VALUE);
        LongHeapPriorityQueue open = new LongHeapPriorityQueue(1024);
        // One face to go to, a little way up the hole, so that all ways meet: along the roof if there is one.
        int middle = floor((space.holeZ() - Z0) * 4), roof = floor((CurtainPlan.ROOF - Y0) * 4), best = -1;
        float least = Float.MAX_VALUE;
        for (int deep = 3; deep >= 1 && best < 0; deep--) {
            int in = mouth(wall, side) + side * (deep - 1);
            for (int y = roof - 4; y < roof; y++) {
                for (int z = middle - 2; z < middle + 2; z++) {
                    for (int s = 0; s < 6; s++) {
                        float off = Math.abs(z - middle + 0.5F) + (s == UP ? 0 : 4);
                        if (off < least && isFace(in, y, z, s)) {
                            least = off;
                            best = face(in, y, z, s);
                        }
                    }
                }
            }
        }
        if (best >= 0) {
            far[best] = 0.0F;
            next[best] = best;
            open.enqueue(reached(0.0F, best));
        }
        while (!open.isEmpty()) {
            long first = open.dequeueLong();
            int face = (int) first;
            float here = Float.intBitsToFloat((int) (first >> 32));
            if (here > far[face]) {
                continue;
            }
            for (int to = 0; to < 6; to++) {
                if (to >> 1 == face % 6 >> 1) {
                    continue;
                }
                int f = over(face, to);
                float d = here + cost(f, kind);
                if (d < far[f]) {
                    far[f] = d;
                    next[f] = face;
                    open.enqueue(reached(d, f));
                }
            }
        }
        return next;
    }

    /** A little different for every face and kind, so the ways are not ruled lines; dear where it is tight, and among the hanging ants. */
    private float cost(int face, int kind) {
        int side = face % 6, x = x(face), y = y(face), z = z(face);
        float cost = CUBE * (1.0F + 0.7F * CurtainMotion.hash(face, 700 + kind));
        if (at(x - DX[side], y - DY[side], z - DZ[side])) {
            cost += 0.5F;
        }
        if (side == UP && Math.abs(X0 + x * CUBE + HALF) < 1.5F && Z0 + z * CUBE + HALF > -0.7F) {
            cost += 0.15F;
        }
        return cost;
    }

    // ---------------------------------------------------------------- ways over them

    /** The roof's face right over this place, or -1: no roof there, or soil hangs down to where she would hang. */
    private int roofFace(float x, float z) {
        int ix = floor((x - X0) * 4), iz = floor((z - Z0) * 4), y = floor((CurtainPlan.ROOF - Y0) * 4) - 1;
        return isFace(ix, y, iz, UP) ? face(ix, y, iz, UP) : -1;
    }

    private int floorFace(float x, float z) {
        float high = top(x, z);
        int ix = floor((x - X0) * 4), iz = floor((z - Z0) * 4), y = floor((high - Y0 + 0.01F) * 4);
        return high <= LUMP && isFace(ix, y, iz, DOWN) ? face(ix, y, iz, DOWN) : -1;
    }

    /** From the hole to a place on the roof or the floor, as points for {@link CurtainMotion.Way}; null where no way leads. */
    List<float[]> fromHole(boolean right, float x, float z, boolean roof, int dice) {
        int end = roof ? roofFace(x, z) : floorFace(x, z);
        List<Integer> faces = end < 0 ? null : toHole(end, home(right, kind(dice)), right);
        if (faces == null) {
            return null;
        }
        java.util.Collections.reverse(faces);
        return points(faces, null, new Vector3f(x, 0.0F, z), dice);
    }

    /** From a place on the floor out by the hole. */
    List<float[]> out(boolean right, float x, float z, int dice) {
        return out(right, floorFace(x, z), new Vector3f(x, 0.0F, z), dice);
    }

    /** From where she walks on the soil, her back towards {@code back}, out by the hole; null when there is no soil under her. */
    List<float[]> out(boolean right, Vector3f at, Vector3f back, int dice) {
        float x = Math.abs(back.x), y = Math.abs(back.y), z = Math.abs(back.z);
        int side = y >= x && y >= z ? back.y > 0 ? DOWN : UP : x > z ? back.x > 0 ? 4 : 5 : back.z > 0 ? 2 : 3;
        for (float off = 0.05F; off < 0.16F; off += 0.05F) {
            int ix = floor((at.x - DX[side] * off - X0) * 4), iy = floor((at.y - DY[side] * off - Y0) * 4), iz = floor((at.z - DZ[side] * off - Z0) * 4);
            if (isFace(ix, iy, iz, side)) {
                return out(right, face(ix, iy, iz, side), at, dice);
            }
        }
        return null;
    }

    private List<float[]> out(boolean right, int start, Vector3f at, int dice) {
        List<Integer> faces = start < 0 ? null : toHole(start, home(right, kind(dice)), right);
        return faces == null ? null : points(faces, at, null, dice);
    }

    /** From a place on the floor to one on the roof: towards the hole until the two ways meet. */
    List<float[]> up(boolean right, float x, float z, float roofX, float roofZ, int dice) {
        int start = floorFace(x, z), end = roofFace(roofX, roofZ);
        int[] home = home(right, kind(dice));
        List<Integer> faces = start < 0 || end < 0 ? null : toHole(start, home, null), down = faces == null ? null : toHole(end, home, null);
        if (down == null) {
            return null;
        }
        int met = -1;
        while (!faces.isEmpty() && !down.isEmpty() && faces.getLast().equals(down.getLast())) {
            met = faces.removeLast();
            down.removeLast();
        }
        faces.add(met);
        faces.addAll(down.reversed());
        return points(faces, new Vector3f(x, 0.0F, z), new Vector3f(roofX, 0.0F, roofZ), dice);
    }

    private static int kind(int dice) {
        return (int) (CurtainMotion.hash(dice, 710) * KINDS);
    }

    /** The faces from there on, to where she is out of sight in that hole; {@code right} null: all the way. */
    private List<Integer> toHole(int from, int[] home, @org.jetbrains.annotations.Nullable Boolean right) {
        if (home[from] < 0) {
            return null;
        }
        List<Integer> faces = new ArrayList<>();
        int mouth = right == null ? 0 : right ? mouth(space.right(), 1) : mouth(-space.left(), -1);
        for (int f = from;; f = home[f]) {
            faces.add(f);
            if (home[f] == f || right != null && (right ? x(f) >= mouth : x(f) <= mouth)) {
                return faces;
            }
        }
    }

    private static Vector3f middle(int face) {
        int side = face % 6;
        float in = HALF - OFF;
        return new Vector3f(X0 + x(face) * CUBE + HALF + DX[side] * in, Y0 + y(face) * CUBE + HALF + DY[side] * in, Z0 + z(face) * CUBE + HALF + DZ[side] * in);
    }

    /** This place, or none: the middle, on the plane of a face. */
    private static Vector3f on(int face, Vector3f place) {
        Vector3f on = middle(face);
        if (place != null) {
            on.set(DX[face % 6] == 0 ? place.x : on.x, DY[face % 6] == 0 ? place.y : on.y, DZ[face % 6] == 0 ? place.z : on.z);
        }
        return on;
    }

    private static Vector3f way(int side) {
        return new Vector3f(DX[side], DY[side], DZ[side]);
    }

    private static void add(List<float[]> points, Vector3f p, Vector3f back) {
        points.add(new float[] {p.x, p.y, p.z, back.x, back.y, back.z});
    }

    /** The faces as a line: straight over each plane as far as there is soil under it, a little round at every edge. */
    private List<float[]> points(List<Integer> faces, Vector3f start, Vector3f end, int dice) {
        List<float[]> points = new ArrayList<>();
        int first = 0;
        Vector3f at = on(faces.get(0), start);
        for (int i = 0; i < faces.size(); i++) {
            int face = faces.get(i), side = face % 6;
            Vector3f back = way(side ^ 1);
            if (i == faces.size() - 1) {
                plane(points, faces.subList(first, i + 1), at, on(face, end), back);
                break;
            }
            int next = faces.get(i + 1), to = -1;
            for (int s = 0; s < 6 && to < 0; s++) {
                to = s >> 1 != side >> 1 && over(face, s) == next ? s : -1;
            }
            if (to >= 0 && next % 6 == side && next / 6 != face / 6) {
                continue;                       // the same plane
            }
            if (to < 0) {
                throw new IllegalStateException("no neighbours: " + face + " " + next);
            }
            // over the edge: a corner before her, or the soil ends and she goes round it
            boolean corner = next / 6 == face / 6;
            Vector3f ahead = way(to), along = new Vector3f(ahead).cross(back);
            Vector3f edge = middle(face).fma(HALF - (corner ? OFF : -OFF), ahead).fma(0.14F * (CurtainMotion.hash(dice * 31 + i, 711) - 0.5F), along);
            plane(points, faces.subList(first, i + 1), at, new Vector3f(edge).fma(-TURNS, ahead), back);
            if (!corner) {
                add(points, new Vector3f(edge).fma(OFF, back), new Vector3f(back).add(ahead).normalize());
            }
            at = new Vector3f(edge).fma(corner ? TURNS : -TURNS, back);
            first = i + 1;
        }
        return points;
    }

    /** From {@code a} to {@code b} on one plane: each time to the farthest of its faces to which there is soil all the way. */
    private void plane(List<float[]> points, List<Integer> faces, Vector3f a, Vector3f b, Vector3f back) {
        add(points, a, back);
        int i = 0;
        while (!holds(a, b, back)) {
            int j = faces.size() - 1;
            while (j > i + 1 && !holds(a, middle(faces.get(j)), back)) {
                j--;
            }
            if (j <= i || j >= faces.size()) {
                break;
            }
            i = j;
            a = middle(faces.get(j));
            add(points, a, back);
        }
        add(points, b, back);
    }

    /** Whether the plane goes on as soil, with open air over it, on the straight way between the two and a little to both sides. */
    private boolean holds(Vector3f a, Vector3f b, Vector3f back) {
        Vector3f way = new Vector3f(b).sub(a);
        float length = way.length();
        if (length < 1.0E-4F) {
            return true;
        }
        way.div(length);
        Vector3f aside = new Vector3f(way).cross(back).mul(0.04F), p = new Vector3f();
        int steps = 1 + (int) (length / 0.05F);
        for (int i = 0; i <= steps; i++) {
            for (int s = -1; s <= 1; s += 2) {
                p.set(a).fma(length * i / steps, way).fma(s, aside);
                if (isSoil(p.x + back.x * 0.05F, p.y + back.y * 0.05F, p.z + back.z * 0.05F)
                        || !isSoil(p.x - back.x * 0.05F, p.y - back.y * 0.05F, p.z - back.z * 0.05F)) {
                    return false;
                }
            }
        }
        return true;
    }
}
