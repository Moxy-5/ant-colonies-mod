package com.antcolonies.cubes;

import static org.junit.jupiter.api.Assertions.*;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import net.minecraft.core.Direction;
import org.joml.Vector3d;
import org.junit.jupiter.api.Test;

/** The smooth line and the way the back points on it, on the tunnels of {@link SpotsTest}, there and back. Lengths in blocks. */
class SpotLineTest {
    private static final Vector3d UP = new Vector3d(0, 1, 0);
    private static final double PIXEL = 1 / 16.0, STEP = PIXEL / 4;

    /** One walk through a tunnel: the middles of its spots and the line through them. */
    private record Walk(String name, SpotsTest.Tunnel tunnel, List<Vector3d> points, SpotLine line) {
    }

    /** Every tunnel whose name starts so, walked both ways. */
    private static List<Walk> walks(String kind) {
        List<Walk> all = new ArrayList<>();
        for (SpotsTest.Tunnel t : SpotsTest.tunnels()) if (t.name.startsWith(kind)) {
            List<SpotPath.Stretch> route = new ArrayList<>(t.route().stream().map(SpotsTest.Node::stretch).toList());
            for (int back = 0; back < 2; back++, Collections.reverse(route)) {
                List<Vector3d> points = SpotPath.find(route, at(back == 0 ? t.first : t.last), at(back == 0 ? t.last : t.first)).stream()
                        .map(s -> middle(s.x(), s.y(), s.z())).toList();
                all.add(new Walk(t.name + (back == 0 ? "" : ", back"), t, points, line(points, heading(points), UP)));
            }
        }
        assertFalse(all.isEmpty());
        return all;
    }

    private static SpotPath.EndCost at(int[] spot) {
        return (x, y, z) -> x == spot[0] && y == spot[1] && z == spot[2] ? 0 : Double.POSITIVE_INFINITY;
    }

    private static Vector3d middle(int x, int y, int z) {
        return new Vector3d(x + 1, y + 1, z + 1).div(4);
    }

    private static Vector3d heading(List<Vector3d> points) {
        return new Vector3d(points.get(1)).sub(points.get(0)).normalize();
    }

    private static SpotLine line(List<Vector3d> points, Vector3d forward, Vector3d startUp) {
        return new SpotLine(points.stream().map(p -> new SpotLine.Point(p, null)).toList(), forward, startUp);
    }

    /** From a place, so many cubes on in each direction. */
    private static List<Vector3d> points(int[]... runs) {
        List<Vector3d> all = new ArrayList<>(List.of(new Vector3d()));
        for (int[] r : runs) for (int i = 0; i < r[3]; i++) all.add(new Vector3d(r[0], r[1], r[2]).div(4).add(all.get(all.size() - 1)));
        return all;
    }

    private static Vector3d tangent(SpotLine l, double s) {
        return l.at(s + 1e-4).sub(l.at(s - 1e-4)).normalize();
    }

    /** No numbers gone wrong, no jumps, and the back one long and square to the line. */
    private static void smooth(SpotLine l, String what) {
        for (double s = -0.25; s < l.length() + 0.25; s += STEP) {
            Vector3d a = l.at(s), u = l.up(s);
            String here = what + " at " + s;
            assertTrue(a.isFinite() && u.isFinite(), here);
            assertEquals(1, u.length(), 1e-9, here);
            double moved = l.at(s + STEP).distance(a);
            assertTrue(moved <= STEP + 1e-9 && moved > 0.8 * STEP, here + " moves " + moved);
            assertTrue(Math.toDegrees(u.angle(l.up(s + STEP))) < 7, here + ": the back jumps");
            if (s > 0 && s < l.length()) assertEquals(90, Math.toDegrees(u.angle(tangent(l, s))), 8, here + ": the back leans");
        }
    }

    /** How far (pixels) from this place to the nearest soil. */
    private static double room(CubeRulesTest.Soil g, Vector3d at) {
        int x = (int) Math.floor(4 * at.x), y = (int) Math.floor(4 * at.y), z = (int) Math.floor(4 * at.z);
        double least = 9;
        for (int a = x - 1; a <= x + 1; a++) for (int b = y - 1; b <= y + 1; b++) for (int c = z - 1; c <= z + 1; c++) if (g.soil(a, b, c)) {
            Vector3d p = new Vector3d(at).mul(4);
            least = Math.min(least, 4 * p.distance(Math.clamp(p.x, a, a + 1.0), Math.clamp(p.y, b, b + 1.0), Math.clamp(p.z, c, c + 1.0)));
        }
        return least;
    }

    @Test
    void everyTunnelSmoothAndClearOfSoil() {
        for (Walk w : walks("")) {
            smooth(w.line, w.name);
            for (int i = 1; i < w.points.size(); i++) assertTrue(w.line.mark(i) > w.line.mark(i - 1), w.name);
            assertEquals(0, w.line.at(0).distance(w.points.get(0)), 1e-9);
            assertEquals(0, w.line.at(w.line.length()).distance(w.points.get(w.points.size() - 1)), 1e-9);
            for (double s = 0; s < w.line.length(); s += STEP) assertTrue(room(w.tunnel.soil, w.line.at(s)) >= 2, w.name + " at " + s);
            assertTrue(w.line.up(w.line.length()).distance(UP) < 1e-6, w.name + ": not upright at the end");
        }
    }

    @Test
    void uprightWhereItIsLevel() {
        for (String kind : new String[] {"straight", "bend"}) for (Walk w : walks(kind)) {
            for (double s = 0; s < w.line.length(); s += STEP) assertEquals(0, w.line.up(s).distance(UP), 1e-9, w.name);
        }
    }

    @Test
    void aGentleSlopeIsAStraightLine() {
        for (Walk w : walks("slope 3")) {
            double from = w.line.length() / 2 - 1, to = from + 2;                   // the slope is 3 blocks and a bit, in the middle
            Vector3d a = w.line.at(from), along = w.line.at(to).sub(a).normalize();
            assertEquals(0.5 / Math.sqrt(1.25), Math.abs(along.y), 0.01, w.name);
            for (double s = from; s < to; s += STEP) {
                Vector3d p = w.line.at(s).sub(a);
                assertTrue(p.sub(new Vector3d(along).mul(p.dot(along))).length() <= PIXEL / 2, w.name + " at " + s);
            }
        }
    }

    /** The most the line leaves the middle of two level tunnels that meet at {@code corner}, in pixels along the worse axis. */
    private static double cut(SpotLine l, Vector3d corner) {
        double most = 0;
        for (double s = 0; s < l.length(); s += STEP) {
            Vector3d p = l.at(s).sub(corner);
            most = Math.max(most, Math.min(Math.abs(p.x), Math.abs(p.z)) / PIXEL);
        }
        return most;
    }

    @Test
    void aBendCutsLittleIfItsCornerSpotIsAPoint() {
        List<Vector3d> p = points(new int[] {1, 0, 0, 8}, new int[] {0, 0, 1, 8});
        assertEquals(1.25, cut(line(p, heading(p), UP), p.get(8)), 0.05);
    }

    /** The same through {@link SpotPath}, as an insect walks it. */
    @Test
    void aBendCutsLittle() {
        for (Walk w : walks("bend")) {
            Vector3d a = w.points.get(0), b = w.points.get(w.points.size() - 1);
            Vector3d corner = heading(w.points).x != 0 ? new Vector3d(b.x, a.y, a.z) : new Vector3d(a.x, a.y, b.z);
            double cut = cut(w.line, corner);
            assertTrue(cut <= 1.4, w.name + ": the line leaves the middle by " + cut + " pixels");
        }
    }

    @Test
    void inAShaftTheBackIsAwayFromTheWallUnderTheUpperTunnel() {
        for (Walk w : walks("shaft")) {
            boolean upward = w.points.get(0).y < w.points.get(w.points.size() - 1).y;
            Vector3d in = heading(w.points), out = tangent(w.line, w.line.length() - 0.1);
            Vector3d low = upward ? in : new Vector3d(out).negate(), high = upward ? out : new Vector3d(in).negate();
            if (low.dot(high) < 0.9) continue;                                      // (only foot and head on opposite sides)
            int steep = 0;
            for (double s = 0; s < w.line.length(); s += STEP) if (Math.abs(tangent(w.line, s).y) > 0.95) {
                steep++;
                assertTrue(w.line.up(s).dot(high) < -0.9, w.name + " at " + s + ": " + w.line.up(s));
            }
            assertTrue(steep > 0 || w.name.startsWith("shaft 1"), w.name);
        }
    }

    @Test
    void whereTheEndsOfAShaftDisagreeItTurnsOneWayAllAlong() {
        int[] up = {0, 1, 0, 12};
        for (int[] out : new int[][] {{-1, 0, 0, 8}, {0, 0, 1, 8}, {0, 0, -1, 8}}) {
            List<Vector3d> p = points(new int[] {1, 0, 0, 8}, up, out);
            SpotLine l = line(p, heading(p), UP);
            smooth(l, "shaft");
            double turned = 0, before = 0;
            for (double s = l.mark(10); s < l.mark(18); s += STEP) {
                double angle = l.up(l.mark(10)).angle(l.up(s));
                assertTrue(angle >= before - 1e-6);
                turned = before = angle;
            }
            assertTrue(Math.toDegrees(turned) > (out[0] != 0 ? 90 : 45), "turned only " + Math.toDegrees(turned));
        }
    }

    @Test
    void fromAWallOrCeilingItComesUpright() {
        List<List<Vector3d>> ways = List.of(points(new int[] {1, 0, 0, 8}), points(new int[] {1, 0, 0, 4}, new int[] {0, 0, 1, 8}));
        for (List<Vector3d> p : ways) for (Vector3d start : List.of(new Vector3d(0, 0, 1), new Vector3d(0, 0, -1), new Vector3d(0, -1, 0))) {
            SpotLine l = line(p, heading(p), start);
            smooth(l, "from " + start);
            assertEquals(0, l.up(0).distance(start), 1e-6);
            for (double s = 1; s < l.length(); s += STEP) assertEquals(0, l.up(s).distance(UP), 1e-6, "from " + start + " at " + s);
        }
    }

    /** She stands on a floor or wall with the hole right under her: the nose goes in, so the back comes to point where she looked. */
    @Test
    void intoAHoleUnderHerFeetTheNoseGoesFirst() {
        List<Vector3d> down = points(new int[] {0, -1, 0, 8}), wall = points(new int[] {1, 0, 0, 8});
        Vector3d east = new Vector3d(1, 0, 0), west = new Vector3d(-1, 0, 0);
        assertEquals(0, line(down, east, UP).up(0).distance(east), 1e-6, "a hole in the floor, looking east: " + line(down, east, UP).up(0));
        assertEquals(0, line(wall, UP, west).up(0).distance(UP), 1e-6, "a hole in a wall, climbing: " + line(wall, UP, west).up(0));
    }
}
