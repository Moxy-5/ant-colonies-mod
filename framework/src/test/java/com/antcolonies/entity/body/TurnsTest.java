package com.antcolonies.entity.body;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

/**
 * Turns that carry themselves (the Motion Studio phase 3, part C step 5, 2026-11-28): the plan's turns read, the clip a
 * screen enters from where its drawn stride is, and the heading the server hands tick by tick.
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
        assertTrue(left.justTurned(), "handed this step");
        assertFalse(left.over(), "the clip still walks on to its end");
        left.step(1.0);
        assertFalse(left.justTurned(), "only the once");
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

    /** The way ahead is judged as far on as the clip goes while it turns: to where all but a hundredth is turned. */
    @Test
    void aTurnIsJudgedOverItsOwnTurningDistance() {
        float[] heading = {0.0F, 0.0F, 10.0F, 45.0F, 80.0F, 89.5F, 90.0F, 90.0F, 90.0F};
        assertEquals(5 * 0.06, Turns.turnsOver(heading, 0.06), 1e-9);
        float[] right = {0.0F, -30.0F, -60.0F, -90.0F, -90.0F};
        assertEquals(3 * 0.1, Turns.turnsOver(right, 0.1), 1e-9);
    }
}
