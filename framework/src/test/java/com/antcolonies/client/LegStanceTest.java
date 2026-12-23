package com.antcolonies.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.joml.Matrix4f;
import org.junit.jupiter.api.Test;

import com.antcolonies.entity.body.BodyPlans;

/**
 * The legs-in walk's rules ({@link LegStance}, {@link SideRoom}) on a made-up insect whose feet stand 16 pixels apart, with
 * no model and no game. (With a real model and its real walk: the savanna mod's {@code LegsInWalkTest}.)
 */
class LegStanceTest {
    private static final double WIDTH = 16.0;
    private static final BodyPlans.LegsIn RULE = new BodyPlans.LegsIn(0.48, 0.98, 0.8);

    /** Its feet at rest: l1 r1 l2 r2 l3 r3. */
    private static double[] rest() {
        return new double[] {-8, 0, -10, 8, 0, -10, -8, 0, 0, 8, 0, 0, -8, 0, 10, 8, 0, 10};
    }

    @Test
    void theStanceFollowsTheRoomAndTheSize() {
        // in a passage 8 pixels wide: the usual big one (feet 5.49 apart) at 0.55, the biggest (6.59) at 0.48
        assertEquals(0.55, LegStance.forRoom(4, 4, true, 5.49, RULE), 0.005);
        assertEquals(0.48, LegStance.forRoom(4, 4, true, 6.59, RULE), 0.005);
        // a small one has room enough; and so has every one in a tunnel a whole block wide
        assertEquals(1.0, LegStance.forRoom(4, 4, true, 2.8, RULE), 0.0);
        assertEquals(1.0, LegStance.forRoom(8, 8, true, 6.59, RULE), 0.0);
        // beside one wall only the legs on that side come in
        assertTrue(LegStance.forRoom(2, 99, true, 5.49, RULE) < 0.7);
        assertEquals(1.0, LegStance.forRoom(2, 99, false, 5.49, RULE), 0.0);
    }

    @Test
    void aFootChangesOnlyInTheAirAndToThePlaceItComesDownAt() {
        LegStance stance = new LegStance();
        double[] rest = rest();
        double[] ends = rest();
        double[] room = {1.0};
        LegStance.Room look = (leg, back) -> room[0];
        stance.frame(0, WIDTH, 9, false, 0, ends, rest, look);
        room[0] = 0.5;
        double[] at = {-13, 1.4};                             // where the front left foot is, and how high in a step
        double t = 0;
        for (int step = 0; step < 3; step++) {
            for (int i = 0; i <= 10; i++) {                   // on the ground, carried back
                ends[2] = at[0] + 6 * i / 10.0;
                ends[1] = 0;
                double before = stance.stance(0);
                stance.frame(t += 0.3, WIDTH, 9, false, 0, ends, rest, look);
                if (i > 0) {
                    assertEquals(before, stance.stance(0), 0.0, "it slid on the ground");
                }
            }
            for (int i = 1; i <= 10; i++) {                   // swung forward
                ends[2] = at[0] + 6 - 6 * i / 10.0;
                ends[1] = at[1] * Math.sin(Math.PI * i / 10.0);
                stance.frame(t += 0.3, WIDTH, 9, false, 0, ends, rest, look);
            }
            assertEquals(0.5, stance.stance(0), 1.0E-6);
        }
    }

    @Test
    void standingStillOneFootAfterAnotherTakesALittleStep() {
        LegStance stance = new LegStance();
        double[] rest = rest();
        double[] room = {1.0};
        LegStance.Room look = (leg, back) -> room[0];
        stance.frame(0, WIDTH, Double.NaN, false, 0, rest, rest, look);
        room[0] = 0.5;
        for (double t = 0.3; t < 60; t += 0.3) {
            stance.frame(t, WIDTH, Double.NaN, false, 0, rest, rest, look);
            int lifted = 0;
            for (int leg = 0; leg < 6; leg++) {
                lifted += stance.hop(leg) > 0 ? 1 : 0;
            }
            assertTrue(lifted <= 1, "two feet at once");
        }
        for (int leg = 0; leg < 6; leg++) {
            assertEquals(0.5, stance.stance(leg), 0.0);
        }
    }

    @Test
    void theLegsGoOutForAFightAndStayOutAWhile() {
        LegStance stance = new LegStance();
        double[] rest = rest();
        LegStance.Room look = (leg, back) -> 0.5;
        stance.frame(0, WIDTH, Double.NaN, false, 0, rest, rest, look);
        assertEquals(0.5, stance.stance(3), 0.0);
        for (double t = 0.3; t < 20; t += 0.3) {
            stance.frame(t, WIDTH, Double.NaN, t < 4, 0, rest, rest, look);
        }
        for (int leg = 0; leg < 6; leg++) {
            assertEquals(1.0, stance.stance(leg), 0.0);
        }
    }

    @Test
    void theRoomIsMeasuredToBothSidesWhicheverWayItFacesAndStands() {
        SideRoom room = new SideRoom();
        room.add(0.25, 0, -2, 1, 1, 2);
        room.add(-1, 0, -2, -0.125, 1, 2);
        Matrix4f north = new Matrix4f();
        assertTrue(room.look(north, 0.1, 0, 0.9));
        assertEquals(0.25, room.right, 1.0E-5);
        assertEquals(0.125, room.left, 1.0E-5);
        assertTrue(room.look(new Matrix4f().rotateY((float) Math.PI), 0.1, 0, 0.9));   // walking back
        assertEquals(0.125, room.right, 1.0E-5);
        assertEquals(0.25, room.left, 1.0E-5);
        assertTrue(room.look(north, 0.1, 2.5, 0.9));                                   // behind the passage's end
        assertEquals(0.9, room.right, 0.0);
        assertEquals(0.9, room.left, 0.0);
        assertFalse(room.look(new Matrix4f().translation(0.5F, 0, 0), 0.1, 0, 0.9));   // in the wall: nothing to say
        // on a wall that rises toward the north, its back to the south: left and right are still the passage's
        assertTrue(room.look(new Matrix4f().rotateX((float) Math.PI / 2), 0.1, 0, 0.9));
        assertEquals(0.25, room.right, 1.0E-5);
    }
}
