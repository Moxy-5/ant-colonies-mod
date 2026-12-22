package com.antcolonies.entity.body;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonParser;
import java.util.Random;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

/**
 * The duets' stage in the world (Neon's play-duets plan, step 4, 2026-11-28): the same sums as the offline tools
 * ({@code motion_kit.stage_to_world}, x the stage's left, -z its forward, a heading + left), a stage set between two
 * animals where they stand, and a partner eased from where it stood onto its first spot.
 */
class DuetsTest {
    /** Two face to face 44 px apart (as the otters' rear spar), A stepping 8.5 px in over the clips' 10 ticks. */
    private static Duets.Duet faceToFace() {
        StringBuilder a = new StringBuilder(), b = new StringBuilder();
        for (int t = 0; t <= 10; t++) {
            a.append(t == 0 ? "" : ",").append("[0.0,").append(22.0 - 0.85 * t).append(",0.0]");
            b.append(t == 0 ? "" : ",").append("[0.0,-22.0,180.0]");
        }
        return duet("{\"partner\":\"x\",\"clip_a\":\"duet_a\",\"clip_b\":\"duet_b\",\"size_a\":1.0,\"size_b\":1.0,\"ticks\":10,"
                + "\"blend_a\":4,\"blend_b\":3,\"arena_radius\":46.0,\"water_ok\":true,\"start_gap\":44.0,\"end_gap\":35.5,"
                + "\"a\":[" + a + "],\"b\":[" + b + "],\"beats\":[{\"tick\":5,\"name\":\"poke\"}]}");
    }

    /** B side on facing the stage's +x (as the otters' roll and tangle), A behind its shoulder. */
    private static Duets.Duet sideOn() {
        return duet("{\"partner\":\"x\",\"clip_a\":\"a\",\"clip_b\":\"b\",\"size_a\":1.0,\"size_b\":1.0,\"ticks\":1,"
                + "\"blend_a\":4,\"blend_b\":4,\"arena_radius\":40.0,\"water_ok\":false,\"start_gap\":35.3,\"end_gap\":35.3,"
                + "\"a\":[[8.0,13.2,0.0],[8.0,13.2,0.0]],\"b\":[[-4.0,-20.0,90.0],[-4.0,-20.0,90.0]],\"beats\":[]}");
    }

    private static Duets.Duet duet(String json) {
        return new Duets.Duet(0, "test", JsonParser.parseString(json).getAsJsonObject());
    }

    @Test
    void theTableIsReadAsWritten() {
        Duets.Duet d = faceToFace();
        assertEquals("duet_a", d.clip(false));
        assertEquals("duet_b", d.clip(true));
        assertEquals(10, d.ticks());
        assertEquals(4, d.lead(), "the longer of the two blends");
        assertEquals(14, d.length());
        assertEquals("poke", d.beat(5).name());
        assertEquals(null, d.beat(4));
        assertArrayEquals(new float[] {0.0F, 22.0F - 0.85F * 3.5F, 0.0F}, d.at(false, 3.5), 1.0E-4F, "between two rows: on the line");
    }

    /** The stage's sums are the offline tools': x to its left, -z its forward, turned by its heading. */
    @Test
    void stagePointsLandWhereTheToolsPutThem() {
        Duets.Stage st = new Duets.Stage(0.0, 64.0, 0.0, 0.0F, 1.0);
        Vec3 p = st.at(-4.0, -20.0);                       // 20 px forward (south, Minecraft's yaw 0), 4 to the right (west)
        assertEquals(-0.25, p.x, 1.0E-9);
        assertEquals(1.25, p.z, 1.0E-9);
        assertEquals(-90.0F, st.facing(90.0), 1.0E-4F, "a heading 90 to the stage's left faces east");
        Duets.Stage turned = new Duets.Stage(5.0, 64.0, 7.0, 90.0F, 2.0);   // facing west, twice the size
        Vec3 q = turned.at(0.0, -16.0);
        assertEquals(5.0 - 2.0, q.x, 1.0E-6, "16 px forward at size 2: two blocks west");
        assertEquals(7.0, q.z, 1.0E-6, "(a heading is a float)");
        // the same as motion_kit.stage_to_world for a point at stage yaw y (degrees + left), size s
        Random r = new Random(5);
        for (int i = 0; i < 50; i++) {
            float yaw = (float) (r.nextDouble() * 360 - 180);
            double s = 0.5 + r.nextDouble(), px = r.nextDouble() * 40 - 20, pz = r.nextDouble() * 40 - 20;
            Vec3 w = new Duets.Stage(0, 0, 0, yaw, s).at(px, pz);
            double rad = Math.toRadians(yaw);
            double ahead = -pz * s / 16.0, side = px * s / 16.0;
            assertEquals(-Math.sin(rad) * ahead + Math.cos(rad) * side, w.x, 1.0E-6);   // (a float heading, as Spots.world's)
            assertEquals(Math.cos(rad) * ahead + Math.sin(rad) * side, w.z, 1.0E-6);
        }
    }

    /** Set between two where they stand: each spot on the line between them, round their middle, facing each other. */
    @Test
    void aStageBetweenTwoPutsEachOnTheLineBetweenThem() {
        Duets.Duet d = faceToFace();
        Vec3 a = new Vec3(10.0, 64.0, 10.0), b = new Vec3(10.0, 64.0, 12.75);
        Duets.Stage st = Duets.Stage.between(d, a, b, 1.0);
        assertEquals(0.0F, st.yaw(), 1.0E-4F);
        assertTrue(st.spot(d, false).distanceTo(a) < 1.0E-9, "44 px apart already: A is on its spot");
        assertTrue(st.spot(d, true).distanceTo(b) < 1.0E-9);
        assertEquals(0.0F, st.firstFacing(d, false), 1.0E-4F, "A faces south, at B");
        assertEquals(180.0F, Math.abs(st.firstFacing(d, true)), 1.0E-4F, "B faces north, at A");
        Random r = new Random(11);
        for (int i = 0; i < 50; i++) {
            Vec3 p = new Vec3(r.nextDouble() * 20, 64, r.nextDouble() * 20), q = new Vec3(r.nextDouble() * 20, 64, r.nextDouble() * 20);
            double size = 0.5 + r.nextDouble();
            Duets.Stage s = Duets.Stage.between(d, p, q, size);
            Vec3 sa = s.spot(d, false), sb = s.spot(d, true), mid = p.add(q).scale(0.5);
            assertTrue(sa.add(sb).scale(0.5).distanceTo(mid) < 1.0E-9, "round their middle");
            assertEquals(44.0 * size / 16.0, sa.distanceTo(sb), 1.0E-9, "the start gap at their size");
            Vec3 line = q.subtract(p).normalize(), spots = sb.subtract(sa).normalize();
            assertTrue(line.dot(spots) > 1.0 - 1.0E-9, "A's spot toward A, B's toward B");
            float atB = (float) Math.toDegrees(Math.atan2(sb.z - sa.z, sb.x - sa.x)) - 90.0F;
            assertEquals(0.0F, Mth.wrapDegrees(s.firstFacing(d, false) - atB), 1.0E-3F, "A faces B");
        }
    }

    /** Side on: B's flank toward A, as on the stage, whichever way the two stand. */
    @Test
    void aSideOnDuetTurnsBsFlankToA() {
        Duets.Duet d = sideOn();
        Vec3 a = new Vec3(0.0, 64.0, 0.0), b = new Vec3(3.0, 64.0, -1.0);
        Duets.Stage st = Duets.Stage.between(d, a, b, 1.0);
        Vec3 sa = st.spot(d, false), sb = st.spot(d, true);
        float bYaw = st.firstFacing(d, true) * Mth.DEG_TO_RAD;
        Vec3 bAhead = new Vec3(-Math.sin(bYaw), 0.0, Math.cos(bYaw)), toA = sa.subtract(sb).normalize();
        // on the stage A stands 12 px to the stage's left of B and 33 px behind; B faces the stage's left: A is off B's
        // left flank and behind its head, so B's heading and the way to A are about 70 degrees apart
        double apart = Math.toDegrees(Math.acos(bAhead.dot(toA)));
        assertEquals(Math.toDegrees(Math.atan2(33.2, 12.0)), apart, 1.0E-6);
        float aYaw = st.firstFacing(d, false) * Mth.DEG_TO_RAD;
        Vec3 aAhead = new Vec3(-Math.sin(aYaw), 0.0, Math.cos(aYaw));
        assertTrue(aAhead.dot(sb.subtract(sa)) > 0.0, "A faces toward B");
    }

    /** Eased from where it stood onto its first spot over the lead, then on its rows; a broken stage never moves it. */
    @Test
    void aPartnerIsEasedOntoItsFirstSpotThenFollowsItsRows() {
        Duets.Duet d = faceToFace();
        Duets.Stage st = new Duets.Stage(0.0, 64.0, 0.0, 0.0F, 1.0);
        Duets.Show show = new Duets.Show(0, false, st, 100L, 0.2, 64.0, -1.5, 20.0F, 7);
        double[] at0 = show.pose(d, 0.0), atLead = show.pose(d, d.lead()), half = show.pose(d, d.lead() * 0.5);
        assertArrayEquals(new double[] {0.2, -1.5, 20.0}, java.util.Arrays.copyOf(at0, 3), 1.0E-6, "where it stood");
        assertTrue(Double.isNaN(at0[3]), "its height the game's own");
        Vec3 first = st.at(0.0, 22.0);
        assertArrayEquals(new double[] {first.x, first.z, 0.0}, java.util.Arrays.copyOf(atLead, 3), 1.0E-6, "on its first spot");
        assertEquals(0.5 * (0.2 + first.x), half[0], 1.0E-6, "half way at half the lead (an eased start and end)");
        Vec3 last = st.at(0.0, 22.0 - 8.5);
        double[] end = show.pose(d, d.length() + 30.0);
        assertEquals(last.z, end[1], 1.0E-5, "held on its last row after the end");
    }

    @Test
    void onlyPartnersInTheDuetsProportionPlayIt() {
        Duets.Duet d = faceToFace();
        assertTrue(d.fitsSizes(1.0, 1.0));
        assertTrue(d.fitsSizes(1.05, 0.97));
        assertTrue(d.fitsSizes(0.55, 0.56), "two pups");
        assertFalse(d.fitsSizes(1.0, 0.55), "a mother and her pup");
        assertEquals(0.555, d.stageSize(0.55, 0.56), 1.0E-9);
    }

    /** A show goes into the synced data and back unchanged, and knows its other half. */
    @Test
    void aShowIsSavedAndReadBackAndKnowsItsPartner() {
        Duets.Stage st = new Duets.Stage(1.5, 64.0, -3.25, 33.0F, 0.9);
        Duets.Show a = new Duets.Show(1, false, st, 500L, 1.0, 66.5, 2.0, 10.0F, 42), b = new Duets.Show(1, true, st, 500L, 3.0, 64.0, 4.0, 190.0F, 41);
        assertEquals(a, Duets.Show.of(a.save()));
        assertTrue(a.partOf(b, 42, 41));
        assertFalse(a.partOf(new Duets.Show(1, true, st, 501L, 3.0, 64.0, 4.0, 190.0F, 41), 42, 41), "another start: another duet");
        assertEquals(null, Duets.Show.of(new net.minecraft.nbt.CompoundTag()));
    }

    /**
     * A partner that flies in (2026-11-29, the martial eagle's stoop): A starts 44 px behind B and 30 px up (its clip's
     * root), stepping 1.6 px forward and its root 1.5 px down a tick, eight ticks' lead.
     */
    private static Duets.Duet flownIn() {
        StringBuilder a = new StringBuilder(), b = new StringBuilder();
        for (int t = 0; t <= 10; t++) {
            a.append(t == 0 ? "" : ",").append("[0.0,").append(44.0 - 1.6 * t).append(",0.0]");
            b.append(t == 0 ? "" : ",").append("[0.0,0.0,0.0]");
        }
        return duet("{\"partner\":\"x\",\"clip_a\":\"a\",\"clip_b\":\"b\",\"size_a\":0.5,\"size_b\":1.0,\"ticks\":10,"
                + "\"blend_a\":8,\"blend_b\":4,\"arena_radius\":60.0,\"water_ok\":false,\"start_gap\":44.0,\"end_gap\":28.0,"
                + "\"lift_a\":30.0,\"drop_a\":1.5,\"a\":[" + a + "],\"b\":[" + b + "],\"beats\":[]}");
    }

    /**
     * It begins at its fly-in point going the clips' own speed; over the lead it goes on at that even speed and its height
     * comes down evenly to the stage's, so with its clip player's root blended up evenly to the lift over the same ticks,
     * the bird drawn flies one straight line into the clips' first step.
     */
    @Test
    void aFlierFliesInOnOneStraightLine() {
        Duets.Duet d = flownIn();
        assertTrue(d.fliesIn(false));
        assertFalse(d.fliesIn(true));
        Duets.Stage st = new Duets.Stage(10.0, 64.0, -5.0, 30.0F, 1.0);
        Vec3 in = st.flyIn(d, false), v = st.flyInVelocity(d, false);
        Vec3 first = st.spot(d, false);
        assertEquals(1.6 / 16.0, Math.hypot(v.x, v.z), 1.0E-6, "the clips' first step a tick");
        assertEquals(-1.5 / 16.0, v.y, 1.0E-9, "the root's first drop a tick");
        assertEquals(64.0 + 30.0 / 16.0 + 8 * 1.5 / 16.0, in.y, 1.0E-9);
        Duets.Show show = new Duets.Show(0, false, st, 0L, in.x, in.y, in.z, st.firstFacing(d, false), 1);
        double lift = 30.0 / 16.0;
        for (int t = 0; t <= d.lead(); t++) {
            double[] p = show.pose(d, t);
            double root = lift * t / (double) d.lead();          // its clip player's root, blended up evenly
            assertEquals(in.x + v.x * t, p[0], 1.0E-6, "even speed over the ground at " + t);
            assertEquals(in.z + v.z * t, p[1], 1.0E-6);
            assertEquals(in.y + v.y * t, p[3] + root, 1.0E-6, "the bird drawn on its straight line at " + t);
        }
        double[] atLead = show.pose(d, d.lead());
        assertEquals(first.x, atLead[0], 1.0E-6);
        assertEquals(64.0, atLead[3], 1.0E-9, "on the stage at the lead's end");
        assertTrue(Double.isNaN(show.pose(d, d.lead() + 2)[3]), "then its height the game's own");
    }
    /**
     * An ambush where A lies in wait (2026-12-10, the rock python): B walks across A's snout and is eaten whole at clip
     * tick 6. A's root lies 34 px behind the stage's middle, facing its forward; B starts 39 px ahead of it, off to its
     * right, heading 108 degrees to its left (across A's face).
     */
    private static Duets.Duet eatsB() {
        StringBuilder a = new StringBuilder(), b = new StringBuilder();
        for (int t = 0; t <= 10; t++) {
            a.append(t == 0 ? "" : ",").append("[0.0,").append(34.0 - t).append(",0.0]");
            b.append(t == 0 ? "" : ",").append("[-15.2,-38.9,108.0]");
        }
        return duet("{\"partner\":\"x\",\"clip_a\":\"a\",\"clip_b\":\"b\",\"size_a\":1.0,\"size_b\":1.0,\"ticks\":10,"
                + "\"blend_a\":12,\"blend_b\":5,\"arena_radius\":104.0,\"water_ok\":false,\"start_gap\":74.5,\"end_gap\":47.5,"
                + "\"consume_b\":true,\"consume_tick\":6,\"a\":[" + a + "],\"b\":[" + b + "],\"beats\":[]}");
    }

    @Test
    void aDuetThatEatsBSaysSoAndOthersDoNot() {
        assertTrue(eatsB().consumesB());
        assertEquals(6, eatsB().consumeTick());
        assertFalse(faceToFace().consumesB(), "a table without the field: nobody eaten");
        assertEquals(-1, faceToFace().consumeTick());
    }

    /** Set on A where it lies: A on its first spot and heading, neither stepping nor turning; B's spot follows. */
    @Test
    void aStageSetOnAPutsAOnItsFirstSpot() {
        Duets.Duet d = eatsB();
        Random r = new Random(3);
        for (int i = 0; i < 50; i++) {
            Vec3 root = new Vec3(r.nextDouble() * 40, 64.0, r.nextDouble() * 40);
            float yaw = (float) (r.nextDouble() * 360 - 180);
            double size = 0.7 + r.nextDouble() * 0.8;
            Duets.Stage st = Duets.Stage.onA(d, root, yaw, size);
            assertTrue(st.spot(d, false).distanceTo(root) < 1.0E-6, "A where it lies");
            assertEquals(0.0F, Mth.wrapDegrees(st.firstFacing(d, false) - yaw), 1.0E-3F, "facing as it lies");
            assertEquals(64.0, st.y(), 1.0E-9, "the stage at A's height");
            assertEquals(Math.hypot(15.2, 38.9 + 34.0) * size / 16.0, st.spot(d, true).distanceTo(root), 1.0E-6, "B's spot at its size");
            assertEquals(-108.0F, Mth.wrapDegrees(st.firstFacing(d, true) - yaw), 1.0E-3F, "B heads across A's face");
        }
    }

    /** A box ahead of its root: moved along its heading and back again to the same place. */
    @Test
    void aBoxAheadOfItsRootLiesAlongItsHeading() {
        double[] south = Duets.ahead(1.0, 2.0, 0.0F, 3.7);
        assertArrayEquals(new double[] {1.0, 5.7}, south, 1.0E-6, "facing south (yaw 0): 3.7 blocks south");
        double[] east = Duets.ahead(1.0, 2.0, -90.0F, 2.0);
        assertArrayEquals(new double[] {3.0, 2.0}, east, 1.0E-6, "facing east (yaw -90)");
        double[] back = Duets.ahead(east[0], east[1], -90.0F, -2.0);
        assertArrayEquals(new double[] {1.0, 2.0}, back, 1.0E-6);
    }
}
