package com.antcolonies.worldgen;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Random;

import org.junit.jupiter.api.Test;

import it.unimi.dsi.fastutil.objects.ObjectArrayList;

import net.minecraft.world.level.levelgen.Beardifier;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.TerrainAdjustment;
import net.minecraft.world.level.levelgen.structure.pools.JigsawJunction;
import net.minecraft.world.level.levelgen.structure.pools.StructureTemplatePool;

/** {@link BeardReach} gives the very number Minecraft's own walk over every building piece and joint gives, at every block round them. */
class BeardReachTest {
    /** Minecraft's own sums (1.21.1's {@code Beardifier.compute}, step for step), and its two helpers opened. */
    private static final class Minecraft extends Beardifier implements BeardReach.Sums {
        Minecraft() {
            super(new ObjectArrayList<Rigid>().iterator(), new ObjectArrayList<JigsawJunction>().iterator());
        }

        @Override
        public double bury(double x, double y, double z) {
            return getBuryContribution(x, y, z);
        }

        @Override
        public double beard(int x, int y, int z, int height) {
            return getBeardContribution(x, y, z, height);
        }

        double all(Iterable<Rigid> pieces, Iterable<JigsawJunction> joints, int i, int j, int k) {
            double d0 = 0.0;
            for (Rigid rigid : pieces) {
                BoundingBox box = rigid.box();
                int l = rigid.groundLevelDelta();
                int i1 = Math.max(0, Math.max(box.minX() - i, i - box.maxX()));
                int j1 = Math.max(0, Math.max(box.minZ() - k, k - box.maxZ()));
                int k1 = box.minY() + l;
                int l1 = j - k1;
                int i2 = switch (rigid.terrainAdjustment()) {
                    case NONE -> 0;
                    case BURY, BEARD_THIN -> l1;
                    case BEARD_BOX -> Math.max(0, Math.max(k1 - j, j - box.maxY()));
                    case ENCAPSULATE -> Math.max(0, Math.max(box.minY() - j, j - box.maxY()));
                };
                d0 += switch (rigid.terrainAdjustment()) {
                    case NONE -> 0.0;
                    case BURY -> getBuryContribution(i1, i2 / 2.0, j1);
                    case BEARD_THIN, BEARD_BOX -> getBeardContribution(i1, i2, j1, l1) * 0.8;
                    case ENCAPSULATE -> getBuryContribution(i1 / 2.0, i2 / 2.0, j1 / 2.0) * 0.8;
                };
            }
            for (JigsawJunction joint : joints) {
                int k2 = j - joint.getSourceGroundY();
                d0 += getBeardContribution(i - joint.getSourceX(), k2, k - joint.getSourceZ(), k2) * 0.4;
            }
            return d0;
        }
    }

    @Test
    void everyBlockRoundEveryKindOfPieceGetsMinecraftsOwnNumber() {
        Minecraft minecraft = new Minecraft();
        Random dice = new Random(20261222);
        int touched = 0;
        for (int round = 0; round < 120; round++) {
            ObjectArrayList<Beardifier.Rigid> pieces = new ObjectArrayList<>();
            ObjectArrayList<JigsawJunction> joints = new ObjectArrayList<>();
            for (int i = dice.nextInt(4); i >= 0; i--) {
                int x = dice.nextInt(30) - 15, y = dice.nextInt(20) - 10, z = dice.nextInt(30) - 15;
                pieces.add(new Beardifier.Rigid(new BoundingBox(x, y, z, x + dice.nextInt(9), y + dice.nextInt(9), z + dice.nextInt(9)),
                        TerrainAdjustment.values()[(round + i) % TerrainAdjustment.values().length], dice.nextInt(12) - 1));
            }
            for (int i = dice.nextInt(4); i > 0; i--) {
                joints.add(new JigsawJunction(dice.nextInt(30) - 15, dice.nextInt(20) - 10, dice.nextInt(30) - 15, 0, StructureTemplatePool.Projection.RIGID));
            }
            var pieceWalk = pieces.iterator();
            var jointWalk = joints.iterator();
            BeardReach reach = new BeardReach(pieceWalk, jointWalk);
            assertEquals(0, pieceWalk.nextIndex(), "the pieces' list is left where it was found");
            assertEquals(0, jointWalk.nextIndex(), "the joints' list is left where it was found");
            for (int x = -34; x <= 40; x += 1 + round % 3) {
                for (int z = -34; z <= 40; z += 1 + round % 2) {
                    for (int y = -32; y <= 40; y++) {
                        double theirs = minecraft.all(pieces, joints, x, y, z);
                        assertEquals(Double.doubleToRawLongBits(theirs), Double.doubleToRawLongBits(reach.share(x, y, z, minecraft)));
                        if (theirs != 0) {
                            touched++;
                            assertTrue(!reach.clearOf(x - 1, y - 2, z - 1, x + 2, y + 5, z + 2), "a box holding a bent block is not clear");
                        }
                    }
                }
            }
        }
        assertTrue(touched > 100_000, "the test bent hardly any ground: " + touched);
    }
}
