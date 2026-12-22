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
     * The review's R12-93: a turn is turned (steered from then on) the first tick its clip's heading is whole, not at its
     * arc's last row: a clip that walks on straight after its turn no longer holds the walker off its route.
     */
    @Test
    void aTurnIsTurnedOnceItsHeadingIsWhole() {
        float[] heading = {0.0F, 20.0F, 70.0F, 89.995F, 90.0F, 90.0F, 90.0F, 90.0F};
        assertEquals(3, Turns.wholeAt(heading), "within a hundredth of a degree of its end");
        assertEquals(0, Turns.wholeAt(new float[] {0.0F, 0.0F}), "a clip that does not turn is whole at once");
        Turns.Move m = new Turns.Move(0.0F, 90.0, heading, 12, 0);
        m.step(1.0);
        m.step(1.0);
        assertFalse(m.turned());
        m.step(1.0);
        assertTrue(m.turned(), "whole at row 3 of 8");
        assertFalse(m.over());
        assertEquals(-90.0F, m.yaw(), 0.01F);
    }

    /**
     * The review's R12-91: the points of a route a walker has passed are dropped, and only those (Minecraft took a point
     * only within half a wide body's width of it, so a walker steered past one was drawn back round it). Points x, y, z.
     */
    @Test
    void aRoutesPassedPointsAreDroppedAndOnlyThose() {
        double[][] beside = {{1, 0, 0}, {1, 0, 1}, {1, 0, 2}, {1, 0, 3}};
        assertEquals(1, Turns.keptUpTo(0.0, 0.0, 0.5, beside, 0, 2.5), "a new route's first point beside it, its way on past it");
        double[][] ahead = {{0, 0, 1}, {0, 0, 2}, {0, 0, 3}};
        assertEquals(0, Turns.keptUpTo(0.0, 0.0, 0.0, ahead, 0, 2.5), "its first point still ahead: kept");
        double[][] corner = {{0, 0, 0}, {0, 0, 1}, {0, 0, 2}, {1, 0, 2}, {2, 0, 2}};
        assertEquals(2, Turns.keptUpTo(0.0, 0.0, 1.5, corner, 2, 2.5), "before the corner: the corner kept");
        assertEquals(3, Turns.keptUpTo(0.4, 0.0, 1.7, corner, 2, 2.5), "cutting it, on the stretch after: dropped");
        double[][] hairpin = {{0, 0, 0}, {0, 0, 1}, {0, 0, 2}, {0, 0, 3}, {1, 0, 3}, {1, 0, 2}, {1, 0, 1}, {1, 0, 0}};
        assertEquals(2, Turns.keptUpTo(0.0, 0.0, 1.5, hairpin, 2, 6.0), "the near leg of a hairpin stays nearer than the far");
        assertEquals(3, Turns.keptUpTo(0.0, 0.0, 3.0, hairpin, 3, 6.0));
        double[][] stair = {{0, 0, 0}, {0, 0, 1}, {1, 1, 1}, {1, 2, 0}, {0, 3, 0}, {0, 3, 1}};
        assertEquals(1, Turns.keptUpTo(0.0, 0.0, 0.8, stair, 1, 6.0), "the stretch above it on a stair's turn is not skipped to");
        assertEquals(5, Turns.keptUpTo(0.0, 0.0, 0.0, new double[][] {{0, 0, 0}, {0, 0, 1}}, 5, 2.5), "past the end: as it was");
    }

    /** A route: the walker's place, then straight legs each {@code way} degrees right of east (Minecraft: + z is to its right), each this long. */
    private static double[] route(double x, double z, double[][] legs) {
        double[] line = new double[2 * (legs.length + 1)];
        line[0] = x;
        line[1] = z;
        for (int i = 0; i < legs.length; i++) {
            double way = Math.toRadians(legs[i][0]);
            x += Math.cos(way) * legs[i][1];
            z += Math.sin(way) * legs[i][1];
            line[2 * i + 2] = x;
            line[2 * i + 3] = z;
        }
        return line;
    }

    /**
     * BUGS 528: the route's own way within the clip's reach says when to turn, its way once turned says how far. A wide
     * animal's new route starts on its block's corner, a little ahead and to the side: a 110 degree change read 58 from
     * where it stood; read along the route it is the whole 110. A right angle ahead reads whole once a curve of the clip's
     * would meet it. Facing east (Minecraft's yaw -90), a right turn reads negative.
     */
    @Test
    void aRoutesTurnIsReadFromTheRoutesOwnWay() {
        float east = -90.0F;
        double[] wide = route(0.0, 0.0, new double[][] {{35.5, 0.86}, {110.0, 6.0}});
        double[] w = Turns.routeTurn(wide, east, 2.0, 2.0);
        assertEquals(-110.0, w[0], 0.5, "a new route from the block's corner: its turn whole");
        assertEquals(-110.0, w[1], 0.5);
        double[] corner = route(1.7, 0.0, new double[][] {{0.0, 1.3}, {90.0, 6.0}});
        double[] c = Turns.routeTurn(corner, east, 2.0, 2.0);
        assertEquals(-66.8, c[0], 0.5, "a right angle 1.3 ahead: time to turn (at 60 or more)");
        assertEquals(-90.0, c[1], 0.5, "and the whole right angle, once turned");
        double[] far = Turns.routeTurn(route(0.0, 0.0, new double[][] {{0.0, 3.0}, {90.0, 6.0}}), east, 2.0, 2.0);
        assertEquals(0.0, far[0], 1e-6, "a corner 3 ahead: not yet");
        double[] gentle = Turns.routeTurn(route(0.0, 0.0, new double[][] {{0.0, 0.5}, {-30.0, 6.0}}), east, 2.0, 2.0);
        assertEquals(30.0, gentle[0], 0.5, "a gentle left bend reads gentle (it is steered)");
        double[] s = Turns.routeTurn(route(0.0, 0.0, new double[][] {{0.0, 0.3}, {70.0, 1.9}, {0.0, 6.0}}), east, 2.0, 2.0);
        assertEquals(-70.0, s[0], 0.5);
        assertEquals(-70.0, s[1], 0.5, "the way on straightens again: the turn is the window's own, never less");
        assertNull(Turns.routeTurn(route(0.0, 0.0, new double[][] {{90.0, 1.5}}), east, 2.0, 2.0), "less route than the clip needs");
        assertTrue(Double.isNaN(Turns.routeTurn(route(0.0, 0.0, new double[][] {{90.0, 0.8}}), east, 2.0, 0.5)[0]),
                "the window past the route's end: no turn");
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
