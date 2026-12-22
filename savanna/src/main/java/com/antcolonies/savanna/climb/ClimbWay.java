package com.antcolonies.savanna.climb;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;

import javax.annotation.Nullable;

import it.unimi.dsi.fastutil.longs.Long2ByteOpenHashMap;
import it.unimi.dsi.fastutil.longs.Long2DoubleOpenHashMap;
import it.unimi.dsi.fastutil.longs.Long2LongOpenHashMap;

/**
 * A climber's way up a tree: from flat ground, up the bark of one face (round a corner of it where he must), and either all the
 * way up the bark or over one edge and out along a limb's top. The offline {@code Way} of {@code tools/badger_climb.py} and
 * {@code real_way} of {@code badger_lay.py}: the cheapest way over the tree's quarter-block cells, each with firm wood under
 * him or on one side and half a block clear behind his back, never in leaves.
 */
public final class ClimbWay {
    /** Which side the wood is on, in the tools' spelling's order (their ties fall the same way). */
    static final int EAST = 0, SOUTH = 1, WEST = 2, NORTH = 3, TOP = 4;
    private static final int[][] WOOD_WAY = {{1, 0, 0}, {0, 0, 1}, {-1, 0, 0}, {0, 0, -1}, {0, -1, 0}};
    /** Going round a corner of the bark, his back turning a quarter: as much as so many quarters walked. */
    private static final double CORNER = 6.0;
    /** A haul over an edge comes straight up the face under it this many quarters. */
    private static final int APPROACH = 4;
    /** Flat ground before the face (blocks): he stands there and lands there. */
    static final double LEAD = 1.25;
    /** He may set off from the ground this many blocks round the way's start. */
    private static final int FOOT = 3;

    /** A cell on the way and the side its wood is on. */
    record Node(int x, int y, int z, int side) {
        private long key() {
            return ((long) (x + 2048) << 40 | (long) (y + 2048) << 28 | (z + 2048) << 16 | side);
        }

        private static Node of(long k) {
            return new Node((int) (k >> 40) - 2048, (int) (k >> 28 & 4095) - 2048, (int) (k >> 16 & 4095) - 2048, (int) (k & 15));
        }

        private Node with(int[] d, int k) {
            return new Node(x + d[0] * k, y + d[1] * k, z + d[2] * k, side);
        }
    }

    /** The line he climbs, where the face starts on it (its foot), and the edge he hauls over (null: the bark all the way). */
    record Route(Rail rail, double[] foot, @Nullable double[] edge, int face, int top, List<Node> nodes, List<Integer> overs) {
    }

    private record Step(double total, double cost, int x, int y, int z, int side) {
    }

    private final Moves moves;
    private final Wood wood;
    private final Map<Long, double[]> edges = new HashMap<>();
    /** What being in a cell costs, as worked out (-1: he cannot be there; -2: not worked out yet). */
    private final Long2ByteOpenHashMap costs = new Long2ByteOpenHashMap();
    /** Why there is no way, in a few words (null: there is one). */
    @Nullable
    String why;

    ClimbWay(Moves moves, Wood wood) {
        this.moves = moves;
        this.wood = wood;
        costs.defaultReturnValue((byte) -2);
    }

    /** His way from near start to within a quarter of goal (blocks), or null ({@link #why} says why not). */
    @Nullable
    Route find(double[] start, double[] goal) {
        List<Integer> overs = new ArrayList<>();
        List<Node> nodes = search(cell(start), cell(goal), overs);
        if (nodes.isEmpty()) {
            return no("no way up");
        }
        int k = 0;
        while (k < nodes.size() && onGround(nodes.get(k))) {
            k++;
        }
        k = k == nodes.size() ? 0 : k;
        List<double[]> pts = new ArrayList<>(), ways = new ArrayList<>();
        for (Node n : nodes) {
            int[] d = WOOD_WAY[n.side];
            double[] out = Space.v(-d[0], -d[1], -d[2]);
            pts.add(Space.add(Space.v((n.x + 0.5) / 4, (n.y + 0.5) / 4, (n.z + 0.5) / 4), out, -0.125));
            ways.add(out);
        }
        int i = overs.isEmpty() ? nodes.size() - 1 : overs.get(0), j = i + 1;
        for (int a = k; a <= i; a++) {
            if (nodes.get(a).side == TOP) {
                return no(overs.isEmpty() ? "a ledge on the way up the bark" : "a ledge on the way up the face");
            }
        }
        if (!overs.isEmpty()) {
            while (j < nodes.size() && nodes.get(j).side == TOP) {
                j++;
            }
            if (j - (i + 1) < 8) {
                return no("the top over the edge is under two blocks long");
            }
        }
        if (k == 0 || !onGround(nodes.get(k - 1))) {
            return no("his way does not start on the ground at the face's foot");
        }
        List<double[]> way = new ArrayList<>(pts.subList(k - 1, j)), backs = new ArrayList<>(ways.subList(k - 1, j));
        leadIn(way, backs);
        Rail rail = new Rail(moves, wood::firmAt, way, backs);
        if (rail.at(0.0).back()[1] < 0.7) {
            return no("no flat ground at the face's foot");
        }
        return new Route(rail, pts.get(k), overs.isEmpty() ? null : edge(nodes.get(i)), i + 1 - k, j - i - 1, nodes, overs);
    }

    @Nullable
    private Route no(String reason) {
        why = reason;
        return null;
    }

    private static int[] cell(double[] p) {
        return new int[] {(int) Math.floor(p[0] * 4), (int) Math.floor(p[1] * 4), (int) Math.floor(p[2] * 4)};
    }

    // ---------------------------------------------------------------- the search

    private List<Node> search(int[] from, int[] goal, List<Integer> overs) {
        Long2DoubleOpenHashMap best = new Long2DoubleOpenHashMap();
        best.defaultReturnValue(1e18);
        Long2LongOpenHashMap back = new Long2LongOpenHashMap();
        back.defaultReturnValue(-1L);
        Map<Long, Node> hauls = new HashMap<>();   // a top reached by a haul: the face cell it came from
        PriorityQueue<Step> open = new PriorityQueue<>((a, b) -> {
            int c = Double.compare(a.total, b.total);
            c = c != 0 ? c : Double.compare(a.cost, b.cost);
            c = c != 0 ? c : Integer.compare(a.x, b.x);
            c = c != 0 ? c : Integer.compare(a.y, b.y);
            c = c != 0 ? c : Integer.compare(a.z, b.z);
            return c != 0 ? c : Integer.compare(a.side, b.side);
        });
        for (int dx = -4 * FOOT; dx <= 4 * FOOT; dx++) {
            for (int dz = -4 * FOOT; dz <= 4 * FOOT; dz++) {
                for (int dy = -4; dy < 5; dy++) {
                    Node n = new Node(from[0] + dx, from[1] + dy, from[2] + dz, TOP);
                    int pen = onGround(n) ? cost(n) : -1;
                    if (pen >= 0) {
                        best.put(n.key(), pen);
                        open.add(new Step(pen + far(n, goal), pen, n.x, n.y, n.z, TOP));
                    }
                }
            }
        }
        Node end = null;
        while (!open.isEmpty()) {
            Step s = open.poll();
            Node n = new Node(s.x, s.y, s.z, s.side);
            long key = n.key();
            if (s.cost > best.get(key)) {
                continue;
            }
            if (Math.abs(n.x - goal[0]) <= 1 && Math.abs(n.y - goal[1]) <= 1 && Math.abs(n.z - goal[2]) <= 1) {
                end = n;
                break;
            }
            if (n.side != TOP) {   // the haul: straight up this face to an edge where its key pose fits, onto the top
                double sum = 0;
                for (int j = 1; j <= APPROACH && sum >= 0; j++) {
                    int pen = cost(new Node(n.x, n.y + j, n.z, n.side));
                    sum = pen < 0 ? -1 : sum + 2.0 + pen;
                }
                int[] w = WOOD_WAY[n.side];
                Node face = new Node(n.x, n.y + APPROACH, n.z, n.side), top = new Node(n.x + w[0], face.y + 1, n.z + w[2], TOP);
                int pen = sum < 0 ? -1 : cost(top);
                if (pen >= 0 && edge(face) != null) {
                    double c = s.cost + sum + 1.5 + CORNER + pen;
                    if (c < best.get(top.key())) {
                        best.put(top.key(), c);
                        back.put(top.key(), key);
                        hauls.put(top.key(), n);
                        open.add(new Step(c + far(top, goal), c, top.x, top.y, top.z, TOP));
                    }
                }
            }
            int[] w = WOOD_WAY[n.side];
            for (int d = 0; d < 27; d++) {
                int dx = d / 9 - 1, dy = d / 3 % 3 - 1, dz = d % 3 - 1;
                double len = Math.sqrt(dx * dx + dy * dy + dz * dz);
                for (int side = 0; side < 5; side++) {
                    if (side == n.side && len == 0) {
                        continue;
                    }
                    Node to = new Node(n.x + dx, n.y + dy, n.z + dz, side);
                    if (side == TOP && !onGround(to) && (n.side != TOP || onGround(n))) {   // onto a top in the tree only by the haul:
                        // not off a face, nor scrambling up a root step from the ground
                        continue;
                    }
                    int pen = cost(to);
                    if (pen < 0) {
                        continue;
                    }
                    double c = side != n.side ? Math.max(len, 1.0) * 1.5 + CORNER
                            : len * (side == TOP ? 1.0 : 2.0) + (side != TOP && dx * w[0] + dy * w[1] + dz * w[2] != 0 ? 1.0 : 0.0);
                    c = s.cost + c + pen;
                    long k = to.key();
                    if (c < best.get(k)) {
                        best.put(k, c);
                        back.put(k, key);
                        hauls.remove(k);
                        open.add(new Step(c + far(to, goal), c, to.x, to.y, to.z, side));
                    }
                }
            }
        }
        List<Node> nodes = new ArrayList<>();
        List<Node> under = new ArrayList<>();   // the face cell right under each edge hauled over, the last first
        for (Node n = end; n != null;) {
            nodes.add(n);
            Node face = hauls.get(n.key());
            if (face != null) {
                for (int j = APPROACH; j >= 1; j--) {
                    nodes.add(new Node(face.x, face.y + j, face.z, face.side));
                }
                under.add(new Node(face.x, face.y + APPROACH, face.z, face.side));
            }
            long b = back.get(n.key());
            n = b < 0 ? null : Node.of(b);
        }
        Collections.reverse(nodes);
        int j = 0;   // the walk over the ground is the game's: the way starts at his last step on it
        while (j < nodes.size() && onGround(nodes.get(j))) {
            j++;
        }
        j = j == nodes.size() ? 0 : j;
        nodes = new ArrayList<>(nodes.subList(Math.max(0, j - 1), nodes.size()));
        Collections.reverse(under);
        for (Node n : under) {
            int at = nodes.indexOf(n);
            if (at >= 0) {
                overs.add(at);
            }
        }
        return nodes;
    }

    /** Standing on the ground, not on the tree. */
    private boolean onGround(Node n) {
        return n.side == TOP && wood.cell(n.x, n.y - 1, n.z) == Wood.GROUND;
    }

    private static double far(Node n, int[] g) {
        double x = n.x - g[0], y = n.y - g[1], z = n.z - g[2];
        return Math.sqrt(x * x + y * y + z * z);
    }

    /** What being there costs (the bark not reaching his paws' lanes), or -1 where he cannot be. */
    private int cost(Node n) {
        long k = n.key();
        byte c = costs.get(k);
        if (c == -2) {
            c = (byte) work(n);
            costs.put(k, c);
        }
        return c;
    }

    private int work(Node n) {
        int[] w = WOOD_WAY[n.side];
        int x = n.x, y = n.y, z = n.z;
        if (!wood.within(x, z) || !wood.open(x, y, z) || !wood.firm(x + w[0], y + w[1], z + w[2])
                || !wood.open(x - w[0], y - w[1], z - w[2])
                || !wood.open(x - 2 * w[0], y - 2 * w[1], z - 2 * w[2])) {
            return -1;
        }
        if (n.side == TOP) {
            int a = (wood.firm(x - 1, y - 1, z) ? 0 : 1) + (wood.firm(x + 1, y - 1, z) ? 0 : 1);
            int b = (wood.firm(x, y - 1, z - 1) ? 0 : 1) + (wood.firm(x, y - 1, z + 1) ? 0 : 1);
            return 2 * Math.min(a, b);
        }
        int lx = w[2], lz = -w[0], out = 0;
        for (int k : new int[] {1, -1, 2, -2}) {
            if (!wood.firm(x + w[0] + k * lx, y, z + w[2] + k * lz)) {
                out += Math.abs(k) == 1 ? 4 : 1;
            }
        }
        for (int k = -1; k <= 1; k += 2) {   // his body is half a block wide
            if (!wood.open(x + k * lx, y, z + k * lz) || !wood.open(x + k * lx - w[0], y, z + k * lz - w[2])) {
                return -1;
            }
        }
        return out;
    }

    /** The edge over a face cell (a point on it, blocks) if the haul's key pose fits there with no fault, or null. */
    @Nullable
    private double[] edge(Node n) {
        long k = n.key();
        if (!edges.containsKey(k)) {
            int[] w = WOOD_WAY[n.side];
            double[] at = {w[0] == 0 ? (n.x + 0.5) / 4 : (n.x + (w[0] > 0 ? 1 : 0)) / 4.0, (n.y + 1) / 4.0,
                    w[2] == 0 ? (n.z + 0.5) / 4 : (n.z + (w[2] > 0 ? 1 : 0)) / 4.0};
            edges.put(k, fits(at, Space.v(-w[0], 0, -w[2])) ? at : null);
        }
        return edges.get(k);
    }

    private boolean fits(double[] edge, double[] out) {
        Moves.Over key = moves.over;
        double[] up = Space.v(0, 1, 0), along = Space.cross(out, up);
        Stance at = Stance.of(Space.add(edge, put(key.at(), out, up, along)), put(key.head(), out, up, along),
                put(key.back(), out, up, along));
        double[] turns = key.turns().clone();
        Posture body = new Posture(moves, turns, new double[turns.length]);
        LegReach leg = new LegReach(moves);
        double[][] wrist = new double[4][], n = new double[4][];
        for (int t = 0; t < 4; t++) {
            Moves.Grip g = key.paws()[t];
            Moves.Leg l = moves.legs[t];
            double[] down = Space.unit(at.toWorld(g.onto()));
            Wood.Hit hit = wood.cast(at.world(Space.add(g.at(), at.toModel(down), -4.0)), down, g.reach());
            if (hit == null) {
                return false;
            }
            n[t] = hit.normal();
            double[] nm = at.toModel(n[t]), toe = Space.unit(Space.add(g.toe(), nm, -Space.dot(g.toe(), nm)));
            double[] z = Space.scale(toe, -1.0);
            double[] turn = Space.mul(Space.mul(Space.axes(Space.cross(nm, z), nm, z), about(l.side() * g.splay())),
                    Space.euler(g.hook(), 0, 0));
            wrist[t] = new Paw(moves, t).seat(wood, hit.at(), Space.mul(at.turn(), turn), n[t], false, 12).wrist();
            leg.solve(body, t, at.model(wrist[t]), turn, g.pole());
            leg.into(turns, t);
        }
        return new ClimbCheck(moves, wood).faults(new Posture(moves, turns, new double[turns.length]), at, wrist, n,
                new boolean[] {true, true, true, true}, false, true) == 0;
    }

    /** The turn about the model's own up axis (file degrees the plain way round). */
    private static double[] about(double deg) {
        double c = Math.cos(Math.toRadians(deg)), s = Math.sin(Math.toRadians(deg));
        return new double[] {c, 0, s, 0, 1, 0, -s, 0, c};
    }

    private static double[] put(double[] v, double[] out, double[] up, double[] along) {
        return Space.add(Space.add(Space.scale(out, v[0]), up, v[1]), along, v[2]);
    }

    /** The walk in: over flat ground, from as near out from the bark he first clings to as it lets. */
    private void leadIn(List<double[]> way, List<double[]> backs) {
        double[] want = null;
        for (double[] n : backs) {
            if (Math.abs(n[1]) < 0.7) {
                want = Space.unit(Space.v(n[0], 0, n[2]));
                break;
            }
        }
        if (want == null) {
            want = Space.unit(Space.v(way.get(0)[0] - way.get(1)[0], 0, way.get(0)[2] - way.get(1)[2]));
        }
        double[] p0 = way.get(0);
        List<double[]> best = null;
        double nearest = 0;
        for (int k = 0; k < 8; k++) {
            double[] out = Space.v(Math.cos(k * Math.PI / 4), 0.0, Math.sin(k * Math.PI / 4));
            List<double[]> ground = new ArrayList<>();
            boolean flat = true;
            for (int j = 8; j > 0 && flat; j--) {   // out to half a block past the walk in, for his hind feet
                double far = (LEAD + 0.5) * j / 8;
                Wood.Hit hit = wood.cast(Space.v(p0[0] + out[0] * far, p0[1] + 0.4, p0[2] + out[2] * far), Space.v(0, -1, 0), 0.8);
                flat = hit != null && Math.abs(hit.at()[1] - p0[1]) < 0.05;
                if (flat && far <= LEAD) {
                    ground.add(hit.at());
                }
            }
            if (flat && (best == null || Space.dot(out, want) > nearest)) {
                nearest = Space.dot(out, want);
                best = ground;
            }
        }
        if (best != null) {
            way.addAll(0, best);
            for (int j = 0; j < best.size(); j++) {
                backs.add(0, Space.v(0, 1, 0));
            }
        }
    }
}
