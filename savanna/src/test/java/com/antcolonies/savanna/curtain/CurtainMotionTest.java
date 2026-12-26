package com.antcolonies.savanna.curtain;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

import java.io.StringReader;
import java.util.BitSet;

import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

import com.antcolonies.savanna.curtain.CurtainMotion.Gait;
import com.antcolonies.savanna.curtain.CurtainMotion.Spot;

/** The living curtain's sums: the shipped plan reads, a broken one is refused in words, and no ant ever jumps or leaves the room. */
class CurtainMotionTest {
    private static final CurtainPlan PLAN = CurtainPlan.current();

    @Test
    void theShippedPlanReadsAndItsFirstAntsAreAlwaysAWholeCurtain() {
        assertNull(PLAN.problem);
        assertTrue(PLAN.slots.size() >= 1000, "only " + PLAN.slots.size() + " places");
        for (CurtainPlan.Slot s : PLAN.slots) {
            for (int h : s.holds()) {
                assertTrue(h < s.index(), s.index() + " hangs on a later one, " + h);
            }
        }
        for (int real : new int[] {0, 1, 25, 150}) {
            BitSet own = PLAN.real(500, real);
            assertEquals(real, own.cardinality());
            assertTrue(own.length() <= 500);
        }
    }

    @Test
    void aBrokenPlanIsRefusedInWords() {
        for (String bad : new String[] {"", "{}", "{\"poses\":{},\"slots\":[{}]}",
                "{\"poses\":{\"small\":{\"a\":{\"frames\":[{}]}}},\"slots\":[{\"size\":\"small\",\"pose\":\"a\",\"at\":[0,1,0],\"turn\":[0,0,0,0]}]}",
                "{\"poses\":{\"small\":{\"a\":{\"frames\":[{}]}}},\"slots\":[{\"size\":\"small\",\"pose\":\"a\",\"at\":[0,1,0],\"turn\":[0,0,0,1],\"holds\":[7]}]}"}) {
            assertThrows(RuntimeException.class, () -> CurtainPlan.read(new StringReader(bad)), bad);
        }
    }

    @Test
    void nobodyJumpsWhenTheCurtainFills() {
        follow(new CurtainState(100, 1000, 0, CurtainState.NEVER, new Vector3f(), 0, 0, CurtainState.whole(), CurtainState.NEVER), 30 * 20, "filling");
    }

    /** The great one: down onto the queen's back and up again. */
    @Test
    void nobodyJumpsInTheGreatOne() {
        int all = PLAN.slots.size(), night = Math.round(all * 0.35F);
        follow(new CurtainState(night, all, 0, CurtainState.NEVER, new Vector3f(), 0, 0, CurtainState.whole(), CurtainState.NEVER), 30 * 20, "the great one filling");
        follow(new CurtainState(all, night, 0, CurtainState.NEVER, new Vector3f(), 0, 0, CurtainState.whole(), CurtainState.NEVER), 30 * 20, "the great one thinning");
        follow(new CurtainState(all, all, 0, 40, new Vector3f(0, 1, 2), 0, 0, CurtainState.whole(), CurtainState.NEVER), 40 + (int) (CurtainMotion.DROP_OVER * 20), "the great one's fright");
        CurtainMotion motion = new CurtainMotion(PLAN, new CurtainState(all, all, 0, 40, new Vector3f(0, 1, 2), 0, 0, CurtainState.whole(), CurtainState.NEVER));
        Spot spot = new Spot();
        for (int k = 0; k < all; k++) {
            motion.place(k, 40 + CurtainMotion.DROP_OVER * 20.0, spot);
            assertEquals(Gait.HANG, spot.gait, "ant " + k + " of the great one is not home, at " + spot.at);
        }
    }

    @Test
    void nobodyJumpsWhenItThinsOut() {
        follow(new CurtainState(1000, 350, 0, CurtainState.NEVER, new Vector3f(), 0, 0, CurtainState.whole(), CurtainState.NEVER), 30 * 20, "thinning");
    }

    @Test
    void nobodyJumpsInAFrightAndAllAreHomeAfterIt() {
        CurtainState state = new CurtainState(1000, 1000, 0, 40, new Vector3f(0, 1, 2), 0, 0, CurtainState.whole(), CurtainState.NEVER);
        follow(state, 40 + (int) (CurtainMotion.DROP_OVER * 20), "fright");
        CurtainMotion motion = new CurtainMotion(PLAN, state);
        Spot spot = new Spot();
        for (int k = 0; k < 1000; k++) {
            motion.place(k, 40 + CurtainMotion.DROP_OVER * 20.0, spot);
            assertEquals(Gait.HANG, spot.gait, "ant " + k + " is not home when the curtain goes back to its usual ways, at " + spot.at);
        }
    }

    /** Digging on through the roof during a fright, or mending it: nobody on the floor may notice before it is time to go home. */
    @Test
    void anotherHoleDuringAFrightMovesNobody() {
        Vector3f from = new Vector3f(0, 2, 0);
        CurtainMotion one = new CurtainMotion(PLAN, new CurtainState(1000, 1000, 0, 40, from, 1 << 5, 0, CurtainState.whole(), CurtainState.NEVER));
        CurtainMotion two = new CurtainMotion(PLAN, new CurtainState(1000, 1000, 0, 40, from, 1 << 5 | 1 << 6, 0, CurtainState.whole(), CurtainState.NEVER));
        Spot a = new Spot(), b = new Spot();
        for (int k = 0; k < 1000; k++) {
            for (int t = 40; t < 40 + CurtainMotion.CALM * 20; t += 7) {
                one.place(k, t, a);
                two.place(k, t, b);
                assertTrue(a.gait != Gait.GONE && a.gait == b.gait && a.at.distance(b.at) < 1.0E-4F, "ant " + k + " at tick " + t + ": " + a.at + " and " + b.at);
            }
        }
    }

    /** Blocks of the roof are gone: who comes home, visits or goes out walks round them, never upside down on air. */
    @Test
    void nobodyWalksOnTheAirOfAHole() {
        for (int gaps : new int[] {1 << 4, 1 << 7, 1 << 5 | 1 << 1, 1 << 4 | 1 << 7}) {
            CurtainMotion motion = new CurtainMotion(PLAN, new CurtainState(100, 1000, 0, CurtainState.NEVER, new Vector3f(), gaps, 0, CurtainState.whole(), CurtainState.NEVER));
            Spot spot = new Spot();
            for (int k = 0; k < 1000; k++) {
                for (int t = 0; t < 26 * 20; t += 3) {
                    motion.place(k, t, spot);
                    boolean over = spot.gait == Gait.WALK && spot.onMass == 0 && spot.at.y > 1.9F && Math.abs(spot.at.x) < 1.9F;
                    // (a hand's breadth into the hole at its corners passes)
                    assertFalse(over && (gaps >> CurtainState.roofCell(spot.at.x + 0.12F, spot.at.z) & gaps >> CurtainState.roofCell(spot.at.x - 0.12F, spot.at.z)
                            & gaps >> CurtainState.roofCell(spot.at.x, spot.at.z + 0.12F) & gaps >> CurtainState.roofCell(spot.at.x, spot.at.z - 0.12F) & 1) != 0,
                            "ant " + k + " at tick " + t + " under the hole " + gaps + " at " + spot.at);
                }
            }
        }
    }

    /** Dusk soon after dawn: who comes and goes in the first change's time neither blinks in nor out at the second's start. */
    @Test
    void aSecondChangeSoonAfterTheFirstMovesNobody() {
        for (int[] change : new int[][] {{350, 1000, 350}, {1000, 350, 1000}}) {
            CurtainMotion first = new CurtainMotion(PLAN, new CurtainState(change[0], change[1], 0, CurtainState.NEVER, new Vector3f(), 0, 0, CurtainState.whole(), CurtainState.NEVER));
            int at = 0;
            while (!first.settled(at)) {
                at++;
            }
            CurtainMotion second = new CurtainMotion(PLAN, new CurtainState(change[1], change[2], at, CurtainState.NEVER, new Vector3f(), 0, 0, CurtainState.whole(), CurtainState.NEVER, change[0], 0));
            Spot a = new Spot(), b = new Spot();
            for (int i = 0; i < 1000 / CurtainMotion.PASSING; i++) {
                first.passing(i, at, a);
                second.passing(i, at, b);
                assertTrue(a.gait == b.gait && (a.gait == Gait.GONE || a.at.distance(b.at) < 1.0E-4F), "passer " + i + ": " + a.gait + a.at + " and " + b.gait + b.at);
            }
        }
    }

    /** The queen's court walk to and fro and turn about, never at a jump. */
    @Test
    void theCourtNeverJumps() {
        CurtainMotion motion = new CurtainMotion(PLAN, CurtainState.still(1000));
        Spot spot = new Spot();
        for (int i = 0; i < CurtainMotion.COURT.length; i++) {
            Vector3f last = null, ahead = new Vector3f();
            for (int t = 0; t < 1200; t++) {
                motion.court(i, t, spot);
                Vector3f now = spot.turn.transform(new Vector3f(0, 0, -1));
                assertTrue(last == null || last.distance(spot.at) < 0.06F && now.dot(ahead) > 0.75F, "nurse " + i + " at tick " + t + ": " + last + " to " + spot.at + ", " + ahead + " to " + now);
                last = new Vector3f(spot.at);
                ahead = now;
            }
        }
    }

    /** A mended roof block: its ants come in from the burrows, the others hang on, and at the end all are there. */
    @Test
    void aMendedRoofFillsAgain() {
        long[] mended = CurtainState.whole();
        mended[5] = 0;
        mended[6] = 100;
        follow(new CurtainState(1000, 1000, 0, CurtainState.NEVER, new Vector3f(), 0, 0, mended, CurtainState.NEVER), 22 * 20, "mending");
    }

    /** A nest's own room, small and with one hole at first, then whole: nobody jumps, blinks or walks in the soil, and all come home. */
    @Test
    void nobodyLeavesANestsRoom() {
        CurtainSpace small = new CurtainSpace(-2, 1, -1.5F, 0.5F, true, false, false), one = new CurtainSpace(-2, 2, -1.5F, 1.5F, false, true, false),
                both = new CurtainSpace(-2, 2, -1.5F, 1.5F, true, true, false);
        follow(new CurtainState(0, 300, 0, CurtainState.NEVER, new Vector3f(), 0, 0, CurtainState.whole(), CurtainState.NEVER), 30 * 20, "a young nest filling", small);
        follow(new CurtainState(300, 300, 0, 40, new Vector3f(0, 1, 2), 0, 0, CurtainState.whole(), CurtainState.NEVER), 40 + (int) (CurtainMotion.DROP_OVER * 20), "a young nest's fright", small);
        for (CurtainSpace space : new CurtainSpace[] {one, both}) {
            follow(new CurtainState(1300, 455, 0, CurtainState.NEVER, new Vector3f(), 0, 0, CurtainState.whole(), CurtainState.NEVER), 30 * 20, "a nest thinning", space);
            CurtainState fright = new CurtainState(1300, 1300, 0, 40, new Vector3f(0, 1, 2), 0, 0, CurtainState.whole(), CurtainState.NEVER);
            follow(fright, 40 + (int) (CurtainMotion.DROP_OVER * 20), "a nest's fright", space);
            CurtainMotion motion = new CurtainMotion(PLAN, fright, null, space);
            Spot spot = new Spot();
            for (int k = 0; k < 1300; k++) {
                motion.place(k, 40 + CurtainMotion.DROP_OVER * 20.0, spot);
                assertEquals(Gait.HANG, spot.gait, "ant " + k + " is not home in a nest, at " + spot.at);
            }
        }
    }

    /** Every ant, tick by tick: a number, in the room or a burrow, no further from the last tick than she can run or fall. */
    private static void follow(CurtainState state, int ticks, String what) {
        follow(state, ticks, what, CurtainSpace.USUAL);
    }

    private static void follow(CurtainState state, int ticks, String what, CurtainSpace space) {
        CurtainMotion motion = new CurtainMotion(PLAN, state, null, space);
        Spot spot = new Spot();
        int passing = motion.most(0) / CurtainMotion.PASSING;
        for (int k = -1080; k < motion.most(0); k++) {          // (under 0: who comes and goes; under -1000: who climbs about)
            if (k < -passing && k >= -1000) {
                continue;
            }
            Vector3f last = null;
            for (int t = 0; t <= ticks; t++) {          // (the words are put together only when something is wrong: they are slow)
                if (k < -1000) {
                    if (motion.climber(-k - 1001, t, spot) == null) {
                        spot.gait = Gait.GONE;
                    }
                } else if (k < 0) {
                    motion.passing(-k - 1, t, spot);
                } else {
                    motion.place(k, t, spot);
                }
                if (spot.gait == Gait.GONE) {
                    if (!(last == null || beyond(space, last, -0.29F) || k < -1000 && spot.out < 0.1F)) {
                        fail(what + ": ant " + k + " blinks out at tick " + t + " at " + last);
                    }
                    last = null;
                    continue;
                }
                if (!(spot.at.isFinite() && Float.isFinite(spot.turn.lengthSquared()))) {
                    fail(what + ": ant " + k + " at tick " + t + " is " + spot.at);
                }
                if (!(!beyond(space, spot.at, 0.41F) && spot.at.y > -0.05F && spot.at.y < 2.05F && spot.at.z > space.back() - 0.1F && spot.at.z < space.front() + 0.1F
                        && (space.own() || !beyond(space, spot.at, 0.1F) || spot.at.z < space.back() + 1.0F && spot.at.y > 1.5F))) {
                    fail(what + ": ant " + k + " at tick " + t + " is outside, " + spot.at);
                }
                if (Math.abs(spot.turn.lengthSquared() - 1.0F) > 0.01F) {
                    fail(what + ": ant " + k + "'s turn at tick " + t);
                }
                if (!(last != null || t == 0 || beyond(space, spot.at, -0.29F) || k < -1000 && spot.out < 0.1F)) {
                    fail(what + ": ant " + k + " appears at tick " + t + " at " + spot.at);
                }
                if (last != null) {
                    float way = last.distance(spot.at);
                    if (way > 0.26F) {
                        fail(what + ": ant " + k + " jumped " + way + " blocks at tick " + t + " (" + spot.gait + ") from " + last + " to " + spot.at);
                    }
                }
                last = new Vector3f(spot.at);
            }
        }
    }

    /** Whether a place is so far out past a side wall. */
    private static boolean beyond(CurtainSpace space, Vector3f at, float by) {
        return at.x < space.left() - by || at.x > space.right() + by;
    }
}
