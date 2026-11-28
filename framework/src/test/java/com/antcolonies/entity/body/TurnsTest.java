package com.antcolonies.entity.body;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Map;
import java.util.Set;

import org.junit.jupiter.api.Test;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

/**
 * Turns that carry themselves (the Motion Studio phase 3, part C step 5, 2026-11-28): the plan's turns read, the clip a
 * screen enters from where its drawn stride is, and the heading the server hands tick by tick; gentler turns steered as
 * curves no tighter than the clip turns, and the clips' bow drawn on the pieces no leg hangs from (part 3).
 */
class TurnsTest {
    private static final String PLAN = """
            {"turns": {"about": "a test", "from": 60,
              "walk": {"angle": 90,
                "left": {"turn_left_0": 0.0, "turn_left_25": 0.25, "turn_left_50": 0.5, "turn_left_75": 0.75},
                "right": {"turn_right_0": 0.0, "turn_right_50": 0.5}}}}""";

    private static Turns turns() {
        return Turns.read(JsonParser.parseString(PLAN).getAsJsonObject());
    }

    @Test
    void thePlansTurnsAreRead() {
        Turns t = turns();
        assertEquals(60.0, t.from());
        Turns.Gait walk = t.of("walk");
        assertEquals(90.0, walk.angle());
        assertEquals(4, walk.left().size());
        assertEquals(2, walk.right().size());
        assertNull(t.of("trot"));
        assertEquals(walk, t.ofClip("turn_right_50"));
        assertNull(t.ofClip("walk"));
        assertEquals(0.75, walk.phaseOf("turn_left_75"));
        assertEquals(-1.0, walk.phaseOf("walk"));
        assertNull(Turns.read(new JsonObject()), "a plan with no turns has none");
    }

    /** The clip whose start is nearest the stride's point, round the loop (a stride's end is next to its start). */
    @Test
    void theNearestStartIsEnteredRoundTheLoop() {
        Turns.Gait walk = turns().of("walk");
        assertEquals("turn_left_0", walk.nearest(true, 0.95).clip());
        assertEquals("turn_left_0", walk.nearest(true, 0.1).clip());
        assertEquals("turn_left_25", walk.nearest(true, 0.13).clip());
        assertEquals("turn_left_50", walk.nearest(true, 0.6).clip());
        assertEquals("turn_right_0", walk.nearest(false, 0.8).clip());
        assertEquals("turn_right_50", walk.nearest(false, 0.3).clip());
    }

    /**
     * The heading waits for the screens' blend into the clip, then follows the clip's own turn scaled to the turn wanted
     * (Minecraft's yaw goes down for a left turn), and the turn is over only once the whole clip has played.
     */
    @Test
    void theHeadingFollowsTheClipsShareOfItsTurn() {
        float[] heading = {0.0F, 0.0F, 10.0F, 45.0F, 80.0F, 90.0F};    // the clip's own turn, a tick a row (degrees)
        Turns.Move left = new Turns.Move(100.0F, 60.0, heading, 8, 2);
        assertTrue(left.toLeft());
        assertEquals(100.0F, left.step(1.0), 1e-4, "the blend's first tick: not turned");
        assertEquals(100.0F, left.step(1.0), 1e-4, "the blend over: the clip's first frame");
        assertEquals(100.0F, left.step(1.0), 1e-4);
        assertEquals(100.0F - 60.0F * 10.0F / 90.0F, left.step(1.0), 1e-4);
        assertEquals(100.0F - 60.0F * 27.5F / 90.0F, left.step(0.5), 1e-3, "half a tick between rows, at a slower play");
        assertFalse(left.turned());
        left.step(1.5);
        left.step(1.0);
        assertEquals(40.0F, left.yaw(), 1e-4, "the whole turn wanted, not the clip's 90");
        assertTrue(left.turned());
        assertFalse(left.over(), "the clip still walks on to its end");
        left.step(1.0);
        left.step(1.0);
        left.step(1.0);
        assertTrue(left.over());

        Turns.Move right = new Turns.Move(0.0F, -120.0, heading, 8, 0);
        assertFalse(right.toLeft());
        for (int i = 0; i < 6; i++) {
            right.step(1.0);
        }
        assertEquals(120.0F, right.yaw(), 1e-4, "a right turn: the yaw goes up");
    }

    /**
     * A turn is turned from the first tick its clip's heading is whole, not at its clip's end (the review's R12-93: the
     * lioness's clips walk on straight about a block after their turn, where the server held her off her route).
     */
    @Test
    void aTurnIsTurnedOnceItsHeadingIsWhole() {
        float[] heading = {0.0F, 0.0F, 10.0F, 45.0F, 90.0F, 90.0F, 90.0F, 90.0F};
        assertEquals(4, Turns.wholeAt(heading));
        Turns.Move m = new Turns.Move(0.0F, 90.0, heading, 10, 0);
        for (int i = 0; i < 3; i++) {
            m.step(1.0);
        }
        assertFalse(m.turned());
        assertEquals(-90.0F * 45.0F / 90.0F, m.yaw(), 1e-4);
        m.step(1.0);
        assertTrue(m.turned(), "whole at tick 4, three ticks before the clip's last row");
        assertEquals(-90.0F, m.yaw(), 1e-4);
        assertFalse(m.over());
    }

    /** Minecraft's yaw goes down for a left turn: a way to a walker's left reads +, to its right -, behind 180. */
    @Test
    void aWayToTheLeftReadsPlus() {
        assertEquals(90.0, Turns.offOf(0.0F, 1.0, 0.0), 1e-4, "facing south (+z), east (+x) is to its left");
        assertEquals(-90.0, Turns.offOf(0.0F, -1.0, 0.0), 1e-4);
        assertEquals(0.0, Turns.offOf(90.0F, -1.0, 0.0), 1e-4, "facing west (yaw 90)");
        assertEquals(180.0, Math.abs(Turns.offOf(0.0F, 0.0, -1.0)), 1e-4);
    }

    /**
     * The points of its route a walker has passed are dropped (the review's R12-91): a new route's first point beside
     * it, the point of a corner it cuts once it is on the stretch after it; but a point still ahead, or the far leg of a
     * hairpin a block over, never.
     */
    @Test
    void aPassedPointIsDroppedAndOnlyThat() {
        double[][] beside = {{1, 0}, {1, 1}, {1, 2}, {1, 3}};
        assertEquals(1, Turns.keptUpTo(0.0, 0.5, beside, 0, 2.5), "a new route's first point a block to its side");
        double[][] ahead = {{0, 1}, {0, 2}, {0, 3}};
        assertEquals(0, Turns.keptUpTo(0.0, 0.0, ahead, 0, 2.5), "its first point still ahead");
        double[][] corner = {{0, 0}, {0, 1}, {0, 2}, {1, 2}, {2, 2}};
        assertEquals(2, Turns.keptUpTo(0.0, 1.5, corner, 2, 2.5), "on the way to the corner");
        assertEquals(3, Turns.keptUpTo(0.4, 1.7, corner, 2, 2.5), "cutting the corner, on the stretch after it");
        double[][] hairpin = {{0, 0}, {0, 1}, {0, 2}, {0, 3}, {1, 3}, {1, 2}, {1, 1}, {1, 0}};
        assertEquals(2, Turns.keptUpTo(0.0, 1.5, hairpin, 2, 6.0), "the hairpin's far leg a block over stays later");
        assertEquals(3, Turns.keptUpTo(0.0, 3.0, hairpin, 3, 6.0), "at the hairpin's end, on its point");
    }

    /** A clip heading easing from 0 to 90 over 40 ticks, then walking on straight 10 (the test's turn clip). */
    private static float[] easedTurn() {
        float[] h = new float[51];
        for (int i = 0; i < h.length; i++) {
            double u = Math.min(1.0, i / 40.0);
            h[i] = (float) (90.0 * u * u * (3.0 - 2.0 * u));
        }
        return h;
    }

    /** A walker coming down a route along +z (yaw 0) to a corner at z = 8 turning {@code angle} to its left (+x first). */
    private static double[][] cornerRoute(double z, double angle) {
        java.util.List<double[]> line = new java.util.ArrayList<>();
        line.add(new double[] {0.0, z});
        for (int k = (int) Math.floor(z) + 1; k <= 8; k++) {
            line.add(new double[] {0.0, k});
        }
        double a = Math.toRadians(angle);
        for (int k = 1; k <= 8; k++) {
            line.add(new double[] {Math.sin(a) * k, 8.0 + Math.cos(a) * k});
        }
        return line.toArray(new double[0][]);
    }

    /**
     * A sharp corner is turned as the corner's own angle, the clip started where its curve comes out on the route's way
     * on (the review's R12-90: before, every corner of 105 to 150 degrees got a turn of about 60, the first reading over
     * {@code from}); a gentle bend never reads as sharp; a route straight behind is a turn now, at the most.
     */
    @Test
    void aCornerIsTurnedAsItsOwnAngleWhereTheCurveFitsIt() {
        float[] clip = easedTurn();
        double perTick = 0.06;
        for (double corner : new double[] {90.0, 120.0, 135.0}) {
            Turns.Bend first = null;
            double at = Double.NaN;
            for (double z = 0.0; z < 8.0 && first == null; z += perTick) {
                Turns.Bend b = Turns.bendOf(cornerRoute(z, corner), 0.0F, clip, perTick, 2, 135.0);
                if (b != null && b.now() && Math.abs(b.angle()) >= 60.0) {
                    first = b;
                    at = z;
                }
            }
            assertTrue(first != null, corner + ": a turn starts");
            assertEquals(Math.min(corner, 135.0), first.angle(), 2.0, corner + ": the corner's own angle, at " + at);
            // its curve's end on the way on's line: the corner (0, 8) and its way on (sin a, cos a)
            double[] end = Turns.curveEnd(0.0, at, 0.0F, first.angle(), clip, perTick, 2);
            double a = Math.toRadians(corner);
            double off = Math.sin(a) * (end[1] - 8.0) - Math.cos(a) * end[0];
            assertTrue(Math.abs(off) < 0.15, corner + ": the curve comes out " + off + " blocks off the way on");
        }
        for (double z = 0.0; z < 8.0; z += perTick) {
            Turns.Bend b = Turns.bendOf(cornerRoute(z, 30.0), 0.0F, clip, perTick, 2, 135.0);
            assertTrue(b == null || Math.abs(b.angle()) < 60.0, "a 30 degree bend read as " + (b == null ? null : b.angle()));
        }
        double[][] behind = {{0, 0}, {0, -1}, {0, -2}, {0, -3}, {0, -4}, {0, -5}, {0, -6}};
        Turns.Bend back = Turns.bendOf(behind, 0.0F, clip, perTick, 2, 135.0);
        assertEquals(135.0, Math.abs(back.angle()), 1e-6, "straight behind: the most");
        assertTrue(back.now(), "a new route behind it: a turn now");
        assertNull(Turns.bendOf(new double[][] {{0, 0}, {0, 0.3}}, 0.0F, clip, perTick, 2, 135.0), "too little route to read");
        double[] straight = Turns.curveEnd(0.0, 0.0, 0.0F, 0.0, clip, perTick, 2);
        assertEquals(0.0, straight[0], 1e-9);
        assertEquals((2 + Turns.wholeAt(clip)) * perTick, straight[1], 1e-9, "no turn: straight on, the blend and the turn");
    }

    /** The way ahead is judged as far on as the clip goes while it turns: to where all but a hundredth is turned. */
    @Test
    void aTurnIsJudgedOverItsOwnTurningDistance() {
        float[] heading = {0.0F, 0.0F, 10.0F, 45.0F, 80.0F, 89.5F, 90.0F, 90.0F, 90.0F};
        assertEquals(5 * 0.06, Turns.turnsOver(heading, 0.06), 1e-9);
        float[] right = {0.0F, -30.0F, -60.0F, -90.0F, -90.0F};
        assertEquals(3 * 0.1, Turns.turnsOver(right, 0.1), 1e-9);
    }

    /**
     * Aimed this far on, a curve at its tightest (the point straight to one side) turns as tight as the clip ever does: 2
     * sin(90) / reach radians a block = the clip's top change a tick over the blocks it goes a tick.
     */
    @Test
    void theSteeringReachMakesTheTightestCurveTheClipsOwn() {
        float[] heading = {0.0F, 0.5F, 2.0F, 4.88F, 7.0F, 8.0F};        // top change 2.88 a tick
        double perTick = 0.06;
        double reach = Turns.steerReach(heading, perTick);
        assertEquals(2.0 * perTick / Math.toRadians(2.88), reach, 1e-4);
        double tightest = Turns.steerTurn(90.0, reach, reach, perTick);
        assertEquals(2.88, tightest, 1e-3, "a tick walked at the tightest: the clip's own top change");
        assertTrue(Double.isNaN(Turns.steerReach(new float[] {5.0F, 5.0F}, perTick)), "a clip that does not turn");
        assertEquals(2.88 / (perTick * 16.0), Turns.sharpestPerPx(heading, perTick), 1e-4, "the same, degrees a model px");
    }

    /** The curve that reaches the point, its sign the point's side, never past the point's own way; too tight: none. */
    @Test
    void aGentleBendIsSteeredAsTheCurveThatReachesItsPoint() {
        double reach = 2.5;
        double turn = Turns.steerTurn(30.0, 2.5, reach, 0.06);
        assertEquals(Math.toDegrees(2.0 * Math.sin(Math.toRadians(30.0)) / 2.5 * 0.06), turn, 1e-9);
        assertEquals(-turn, Turns.steerTurn(-30.0, 2.5, reach, 0.06), 1e-9, "a right bend: the same, the other way");
        assertEquals(0.3, Turns.steerTurn(0.3, 2.5, reach, 10.0), 1e-9, "never turned past the point's way");
        assertEquals(0.0, Turns.steerTurn(20.0, 2.5, reach, 0.0), 1e-9, "standing: no turn (the move control's, as before)");
        assertTrue(Double.isNaN(Turns.steerTurn(60.0, 1.0, reach, 0.06)),
                "a point nearer than reach x sin(off) needs a curve tighter than the clip's: the move control turns it");
        assertEquals(Math.toDegrees(2.0 / 2.5 * 0.06), Turns.steerTurn(150.0, 2.5, reach, 0.06), 1e-9,
                "a point behind: the tightest");
        assertTrue(Double.isNaN(Turns.steerTurn(150.0, 2.0, reach, 0.06)), "behind and near: too tight");
        assertEquals(Math.toDegrees(2.0 / 2.5 * 0.06), Turns.tightest(60.0, reach, 0.06), 1e-9,
                "too tight mid-route: the clip's tightest");
        assertEquals(-0.5, Turns.tightest(-0.5, reach, 0.06), 1e-9, "never past the point's way");
    }

    /**
     * The bow read from the plan: each piece's look less its parent's as drawn, the pieces a leg hangs from kept straight
     * (the chain's parents toward the forebody: the head's the neck, the neck's the chest, the tail's the hips).
     */
    @Test
    void theBowIsDrawnOnThePiecesNoLegHangsFrom() {
        String plan = """
                {"chain": ["head", "neck", "chest", "waist", "hips", "tail_1", "tail_2"], "forebody": "chest",
                 "legs": {"l1": ["leg_fl_1", "leg_fl_paw"], "l2": ["leg_bl_1", "leg_bl_paw"]},
                 "turns": {"from": 60, "bow": {"about": "a test", "head": 6.0, "neck": 4.0, "chest": 2.5, "hips": -4.0,
                   "tail_1": -12.0, "tail_2": -20.0},
                  "walk": {"angle": 90, "left": {"l": 0.0}, "right": {"r": 0.0}}}}""";
        Turns.Bow bow = Turns.read(JsonParser.parseString(plan).getAsJsonObject()).bow();
        assertEquals(java.util.List.of("leg_fl_1", "leg_bl_1"), bow.legs());
        Set<String> carriers = Set.of("chest", "waist", "hips", "body", "root");
        Map<String, Double> gains = bow.gains(carriers::contains);
        assertEquals(Map.of("head", 2.0, "neck", 4.0, "tail_1", -12.0, "tail_2", -8.0), gains);
        assertNull(turns().bow(), "a plan with no bow draws none");
    }
}
