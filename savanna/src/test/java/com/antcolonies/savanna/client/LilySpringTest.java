package com.antcolonies.savanna.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.mojang.blaze3d.vertex.VertexConsumer;

/**
 * The lilies' springs and bend (Neon's card part 3A, 2026-12-07; no breeze since 2026-12-08): the river lily whippy, swinging several times and
 * settling in about two seconds, the impala lily stiff and quick; the bend leaves the foot where it is and swings the
 * top round its lean; the reeds' own spring unchanged by the lilies' (it shares the code).
 */
class LilySpringTest {
    /** Ticks until the lean stays under a twentieth of where it started, and how often it swung across upright till then. */
    private static int[] settle(float pull, float damp, float start) {
        PlantPushClient.Sway s = new PlantPushClient.Sway(true);
        s.x = start;                                                   // let go from a push
        int crossings = 0, last = 0;
        for (int t = 1; t <= 200; t++) {
            float before = s.x;
            s.step(pull, damp);
            if (Math.signum(before) != Math.signum(s.x) && Math.max(Math.abs(before), Math.abs(s.x)) >= start / 20) {
                crossings++;
            }
            if (Math.abs(s.x) >= start / 20) {
                last = t;
            }
        }
        return new int[] {last + 1, crossings};
    }

    @Test
    void theRiverLilyIsWhippyAndTheImpalaLilyStiff() {
        int[] river = settle(LilySway.RIVER_PULL, LilySway.RIVER_DAMP, LilySway.RIVER_MOST);
        int[] impala = settle(LilySway.IMPALA_PULL, LilySway.IMPALA_DAMP, LilySway.IMPALA_MOST);
        assertTrue(river[0] >= 35 && river[0] <= 50, "the river lily settles in about two seconds, took " + river[0] + " ticks");
        assertTrue(river[1] >= 5, "the river lily swings over and back a few times, crossed " + river[1]);
        assertTrue(impala[0] >= 18 && impala[0] <= 32, "the impala lily settles in about a second and a quarter, took " + impala[0]);
        assertTrue(impala[1] < river[1], "the impala lily shudders less than the river lily swings");
        assertTrue(LilySway.RIVER_MOST > 2 * LilySway.IMPALA_MOST, "a push leans the soft river lily much further over");
    }

    /** The furthest over a lily swings (degrees) while a walking body's push builds up in 5 ticks, holds and lets go. */
    private static double peak(float pull, float damp, float most) {
        PlantPushClient.Sway s = new PlantPushClient.Sway(true);
        double peak = 0;
        for (int t = 0; t < 100; t++) {
            s.wantX = t < 5 ? most * (t + 1) / 5 : t < 15 ? most : t < 20 ? most * (19 - t) / 5 : 0;
            s.step(pull, damp);
            peak = Math.max(peak, Math.abs(s.x));
        }
        return Math.toDegrees(peak);
    }

    @Test
    void aWalkingPushPeaksInsideNeonsRanges() {
        double river = peak(LilySway.RIVER_PULL, LilySway.RIVER_DAMP, LilySway.RIVER_MOST);
        double impala = peak(LilySway.IMPALA_PULL, LilySway.IMPALA_DAMP, LilySway.IMPALA_MOST);
        assertTrue(river >= 22 && river <= 32, "the river lily peaks at 22 to 30 degrees (the card), " + river);
        assertTrue(impala >= 8 && impala <= 14, "the impala lily peaks at 8 to 14 degrees (the card), " + impala);
    }

    @Test
    void theReedsSpringIsUnchanged() {
        PlantPushClient.Sway a = new PlantPushClient.Sway(true), b = new PlantPushClient.Sway(true);
        a.x = b.x = 0.5F;
        for (int t = 0; t < 30; t++) {
            a.step();
            b.step(PlantPushClient.PULL, PlantPushClient.DAMP);
            assertEquals(a.x, b.x, 0.0);
        }
        assertTrue(Math.abs(a.x) < 0.01F, "the reeds are back in about a second and a half");
    }

    /**
     * A plant goes live only while something moves it (no gusts of the land's on the plants for now: the user, 2026-12-08 and 13), and back into its
     * chunk's mesh once nothing pushes it, no wind is near and its spring has settled, never while a body is still in it.
     */
    @Test
    void aPushedPlantGoesBackIntoItsChunkOnlyOnceStill() {
        LilySway.Plant lily = new LilySway.Plant(net.minecraft.core.BlockPos.ZERO, com.antcolonies.savanna.block.SwayingPlant.Feel.SOFT);
        for (int t = 0; t < 40; t++) {
            lily.spring.wantX = LilySway.RIVER_MOST;
            lily.pushed = true;
            lily.spring.step(lily.pull(), lily.damp());
            assertTrue(!lily.still(0), "a plant a body stands in stays live");
        }
        int t = 0;
        lily.pushed = false;
        lily.spring.wantX = 0;
        while (!lily.still(0) && t < 400) {
            lily.spring.step(lily.pull(), lily.damp());
            t++;
        }
        assertTrue(t >= 30 && t <= 120, "let go, it swings back and is still again in a few seconds, took " + t + " ticks");
        lily.near = 10;
        assertTrue(!lily.still(10) && lily.still(11), "with a wind near it stays live, upright");
    }

    /** The vertices a bend gives out. */
    private static class Catch implements VertexConsumer {
        final List<float[]> at = new ArrayList<>();

        @Override
        public VertexConsumer addVertex(float x, float y, float z) {
            at.add(new float[] {x, y, z});
            return this;
        }

        @Override
        public VertexConsumer setColor(int r, int g, int b, int a) {
            return this;
        }

        @Override
        public VertexConsumer setUv(float u, float v) {
            return this;
        }

        @Override
        public VertexConsumer setUv1(int u, int v) {
            return this;
        }

        @Override
        public VertexConsumer setUv2(int u, int v) {
            return this;
        }

        @Override
        public VertexConsumer setNormal(float x, float y, float z) {
            return this;
        }
    }

    /** The dust devil's wind (the wind page's) going over a flower: well over, never past Neon's ranges for it by more than a hand, and upright again soon after. */
    @Test
    void aDustDevilBendsTheFlowersAsFarAsTheyGo() {
        for (com.antcolonies.savanna.block.SwayingPlant.Feel feel : new com.antcolonies.savanna.block.SwayingPlant.Feel[] {
                com.antcolonies.savanna.block.SwayingPlant.Feel.SOFT, com.antcolonies.savanna.block.SwayingPlant.Feel.STIFF}) {
            LilySway.Plant plant = new LilySway.Plant(net.minecraft.core.BlockPos.ZERO, feel);
            double most = 0;
            int settled = 0;
            for (int t = 0; t < 20 * 20; t++) {
                double middle = -14 + t * 0.11, age = 5 + t * 0.05;                 // (full grown, going by a block to the side)
                plant.calm();
                plant.within(plant.most());
                plant.blow(new PlantWind() {
                    @Override
                    public double windX() {
                        return middle;
                    }

                    @Override
                    public double windY() {
                        return 0;
                    }

                    @Override
                    public double windZ() {
                        return 1.5;
                    }

                    @Override
                    public double bendsWithin() {
                        return com.antcolonies.savanna.weather.DevilWind.bendsWithin(age);
                    }

                    @Override
                    public double[] bend(double x, double z) {
                        return com.antcolonies.savanna.weather.DevilWind.bend(x - middle, z - 1.5, x, z, age, 60, 1);
                    }

                    @Override
                    public void mayTear(double x, double y, double z) {
                    }
                }, 1);
                plant.within(plant.flat());
                plant.step();
                double lean = Math.toDegrees(Math.hypot(plant.spring.x, plant.spring.z));
                most = Math.max(most, lean);
                settled = plant.spring.settled() ? settled : t;
            }
            boolean soft = feel == com.antcolonies.savanna.block.SwayingPlant.Feel.SOFT;
            System.out.printf("a dust devil over the %s flower: %.1f degrees, still %.1f s after its middle%n", soft ? "soft" : "stiff", most, settled * 0.05 - 14.5 / 2.2);
            assertTrue(soft ? most > 18 && most < 33 : most > 7 && most < 15, feel + " goes " + most + " degrees over");
            assertTrue(settled * 0.05 - 14.5 / 2.2 < 8, feel + " still moves " + settled * 0.05);
        }
    }

    /** A tuft's face cut in two so that it bows: standing it is the same face, its back and front as before, and bent its middle goes a quarter of the way. */
    @Test
    void aCutFaceIsTheSameFaceTillItBends() {
        for (int turned = 0; turned < 4; turned++) {
            float[][] corners = {{0, 1, 0, 0, 0}, {0, 0, 0, 0, 16}, {1, 0, 0, 16, 16}, {1, 1, 0, 16, 0}};
            LilySway.Mesh.Part part = new LilySway.Mesh.Part(null, 4);
            for (int i = 0; i < 4; i++) {
                float[] c = corners[(i + turned) % 4];
                part.addVertex(c[0], c[1], c[2], 0xFF336699, c[3], c[4], 7, 9, 0, 1, 0);
            }
            List<float[]> got = new ArrayList<>();
            part.halved().replay(new Catch() {
                @Override
                public void addVertex(float x, float y, float z, int color, float u, float v, int overlay, int light, float nx, float ny, float nz) {
                    assertEquals(0xFF336699, color);
                    assertEquals(7, overlay);
                    assertEquals(9, light);
                    assertEquals(x * 16, u, 1.0E-5);
                    assertEquals((1 - y) * 16, v, 1.0E-5);
                    got.add(new float[] {x, y});
                }
            }, 0, 0, 0);
            assertEquals(8, got.size());
            double all = 0;
            for (int q = 0; q < 8; q += 4) {
                double area = 0;
                for (int i = 0; i < 4; i++) {
                    float[] a = got.get(q + i), b = got.get(q + (i + 1) % 4);
                    area += (a[0] * b[1] - b[0] * a[1]) / 2;
                }
                assertEquals(0.5, area, 1.0E-5, "turned " + turned + ": a half the right way round and half as big");
                all += area;
            }
            assertEquals(1, all, 1.0E-5);
            assertEquals(4, got.stream().filter(c -> c[1] == 0.5F).count(), "cut halfway up");
        }
    }

    @Test
    void theBendKeepsTheFootAndSwingsTheTopRound() {
        Catch got = new Catch();
        float lean = 0.5F, height = 1.6F;
        PlantPushClient.Bend bend = new PlantPushClient.Bend(got, 10.5F, 64F, -3.5F, height, lean, 0, 0, 0);
        bend.addVertex(10.5F, 64F, -3.5F, -1, 0, 0, 0, 0, 0, 1, 0);           // the foot
        bend.addVertex(10.5F, 64F + height, -3.5F, -1, 0, 0, 0, 0, 0, 1, 0);  // the top
        bend.addVertex(10.5F, 64F + height / 2, -3.5F, -1, 0, 0, 0, 0, 0, 1, 0);
        float[] foot = got.at.get(0), top = got.at.get(1), half = got.at.get(2);
        assertEquals(10.5F, foot[0], 1.0E-5);
        assertEquals(64F, foot[1], 1.0E-5);
        assertEquals(10.5F + height * (float) Math.sin(lean), top[0], 1.0E-4);
        assertEquals(64F + height * (float) Math.cos(lean), top[1], 1.0E-4);
        assertEquals(-3.5F, top[2], 1.0E-5);
        // bowed: the middle moves a quarter of the top's way out (the square of its share)
        assertEquals(10.5F + height / 4 * (float) Math.sin(lean), half[0], 1.0E-4);
    }
}
