package com.antcolonies.worldgen;

import java.util.ArrayList;
import java.util.List;

import it.unimi.dsi.fastutil.objects.ObjectListIterator;

import net.minecraft.world.level.levelgen.Beardifier;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.TerrainAdjustment;
import net.minecraft.world.level.levelgen.structure.pools.JigsawJunction;

/**
 * How far the buildings near a chunk bend its ground (Minecraft's {@code Beardifier}: a village's flattened ground, a trial
 * chamber's walls; night of 2026-12-22). Minecraft asks every building piece and every joint for every block from the
 * bottom of the world to its top. A piece's share is exactly 0 more than 12 blocks away from it, so each piece's reach is
 * noted once as a box: a block outside every box is answered at once, and in one only the pieces that reach it are asked,
 * in Minecraft's own order and with its own sums ({@code BeardReachTest} holds each against Minecraft's).
 */
public final class BeardReach {
    /** Minecraft's own sums, handed over by {@code mixin/BeardifierMixin}. */
    public interface Sums {
        double bury(double x, double y, double z);

        double beard(int x, int y, int z, int height);
    }

    private static final int REACH = 12;

    private final Beardifier.Rigid[] pieces;
    private final JigsawJunction[] joints;
    /** Six numbers each, the pieces' first: the box (its edges included) outside which this one's share is exactly 0. */
    private final int[] boxes;
    private int minX = Integer.MAX_VALUE, minY = Integer.MAX_VALUE, minZ = Integer.MAX_VALUE, maxX = Integer.MIN_VALUE, maxY = Integer.MIN_VALUE, maxZ = Integer.MIN_VALUE;

    /** Reads both lists through and leaves them as they were found: at their start. */
    public BeardReach(ObjectListIterator<Beardifier.Rigid> pieceIterator, ObjectListIterator<JigsawJunction> junctionIterator) {
        List<Beardifier.Rigid> pieces = new ArrayList<>();
        while (pieceIterator.hasNext()) {
            Beardifier.Rigid piece = pieceIterator.next();
            if (piece.terrainAdjustment() != TerrainAdjustment.NONE) { // (its share is 0 everywhere)
                pieces.add(piece);
            }
        }
        pieceIterator.back(Integer.MAX_VALUE);
        List<JigsawJunction> joints = new ArrayList<>();
        while (junctionIterator.hasNext()) {
            joints.add(junctionIterator.next());
        }
        junctionIterator.back(Integer.MAX_VALUE);
        this.pieces = pieces.toArray(Beardifier.Rigid[]::new);
        this.joints = joints.toArray(JigsawJunction[]::new);
        this.boxes = new int[(pieces.size() + joints.size()) * 6];
        int at = 0;
        for (Beardifier.Rigid piece : this.pieces) {
            BoundingBox box = piece.box();
            int ground = box.minY() + piece.groundLevelDelta();
            // Up and down: a beard and a bury go by the ground's height alone, a box beard from the ground to the piece's
            // top, a capsule from its bottom to its top.
            int low = switch (piece.terrainAdjustment()) {
                case ENCAPSULATE -> box.minY();
                default -> ground;
            };
            int high = switch (piece.terrainAdjustment()) {
                case BEARD_BOX -> Math.max(ground, box.maxY());
                case ENCAPSULATE -> box.maxY();
                default -> ground;
            };
            at = put(at, box.minX() - REACH, low - REACH, box.minZ() - REACH, box.maxX() + REACH, high + REACH, box.maxZ() + REACH);
        }
        for (JigsawJunction joint : this.joints) {
            at = put(at, joint.getSourceX() - REACH, joint.getSourceGroundY() - REACH, joint.getSourceZ() - REACH, joint.getSourceX() + REACH,
                    joint.getSourceGroundY() + REACH, joint.getSourceZ() + REACH);
        }
    }

    private int put(int at, int x0, int y0, int z0, int x1, int y1, int z1) {
        boxes[at] = x0;
        boxes[at + 1] = y0;
        boxes[at + 2] = z0;
        boxes[at + 3] = x1;
        boxes[at + 4] = y1;
        boxes[at + 5] = z1;
        minX = Math.min(minX, x0);
        minY = Math.min(minY, y0);
        minZ = Math.min(minZ, z0);
        maxX = Math.max(maxX, x1);
        maxY = Math.max(maxY, y1);
        maxZ = Math.max(maxZ, z1);
        return at + 6;
    }

    /** Whether nothing reaches into this box (its edges included). */
    public boolean clearOf(int x0, int y0, int z0, int x1, int y1, int z1) {
        if (x1 < minX || x0 > maxX || y1 < minY || y0 > maxY || z1 < minZ || z0 > maxZ) {
            return true;
        }
        for (int i = 0; i < boxes.length; i += 6) {
            if (x1 >= boxes[i] && y1 >= boxes[i + 1] && z1 >= boxes[i + 2] && x0 <= boxes[i + 3] && y0 <= boxes[i + 4] && z0 <= boxes[i + 5]) {
                return false;
            }
        }
        return true;
    }

    private boolean reaches(int at, int x, int y, int z) {
        return x >= boxes[at] && y >= boxes[at + 1] && z >= boxes[at + 2] && x <= boxes[at + 3] && y <= boxes[at + 4] && z <= boxes[at + 5];
    }

    /** {@code Beardifier.compute}: all the pieces' and joints' shares at this block. */
    public double share(int x, int y, int z, Sums sums) {
        if (x < minX || x > maxX || y < minY || y > maxY || z < minZ || z > maxZ) {
            return 0;
        }
        double share = 0;
        int at = 0;
        for (Beardifier.Rigid piece : pieces) {
            if (reaches(at, x, y, z)) {
                BoundingBox box = piece.box();
                int awayX = Math.max(0, Math.max(box.minX() - x, x - box.maxX())), awayZ = Math.max(0, Math.max(box.minZ() - z, z - box.maxZ()));
                int ground = box.minY() + piece.groundLevelDelta(), up = y - ground;
                share += switch (piece.terrainAdjustment()) {
                    case NONE -> 0.0;
                    case BURY -> sums.bury(awayX, up / 2.0, awayZ);
                    case BEARD_THIN -> sums.beard(awayX, up, awayZ, up) * 0.8;
                    case BEARD_BOX -> sums.beard(awayX, Math.max(0, Math.max(ground - y, y - box.maxY())), awayZ, up) * 0.8;
                    case ENCAPSULATE -> sums.bury(awayX / 2.0, Math.max(0, Math.max(box.minY() - y, y - box.maxY())) / 2.0, awayZ / 2.0) * 0.8;
                };
            }
            at += 6;
        }
        for (JigsawJunction joint : joints) {
            if (reaches(at, x, y, z)) {
                int up = y - joint.getSourceGroundY();
                share += sums.beard(x - joint.getSourceX(), up, z - joint.getSourceZ(), up) * 0.4;
            }
            at += 6;
        }
        return share;
    }
}
