package com.antcolonies.savanna.block.burrow;

import java.util.EnumMap;
import java.util.Map;

import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * The ring of earth round the spider burrow's opening (the hunt plan's part A1, {@code docs/plans/spider-hunt.md}; the
 * look the user approved on its page, 2026-12-03): one rule for the mouth's and the shaft's shapes, the same rule
 * {@code tools/spider_burrow_blocks.py} draws their models and the page with ({@code opening}; its unit test reads the
 * models back). The opening is 8 pixels across with its corners stepped in a pixel, a little wider than the spider's body;
 * the shaft's lower block is open too from its middle out through one side, into the chamber (east in the model, turned
 * the chamber's way by its block state).
 */
public final class SpiderBurrowRing {
    /** The ring's width round the opening (pixels): the opening is 16 - 2 x {@code OPEN} across. */
    public static final int OPEN = 4;
    /** The opening's corner steps (pixels). */
    public static final int STEP = 1;

    /** The shapes, made on first use (so the rule above can be read without the game's blocks loaded: the unit test). */
    private static final class Built {
        static final VoxelShape MOUTH = build(false, Direction.EAST);
        static final Map<Direction, VoxelShape> SHAFT = new EnumMap<>(Direction.class);
        static final Map<Integer, VoxelShape> DUG = new java.util.concurrent.ConcurrentHashMap<>();

        static {
            for (Direction d : Direction.Plane.HORIZONTAL) {
                SHAFT.put(d, build(true, d));
            }
        }
    }

    private SpiderBurrowRing() {
    }

    /** Whether pixel x, z of the model (east its open side) is in the opening (the page's own rule). */
    public static boolean opening(int x, int z, boolean lower) {
        int lo = OPEN, hi = 15 - OPEN;
        if (lower && x >= 8 && z >= lo && z <= hi) {
            return true;
        }
        if (x < lo || x > hi || z < lo || z > hi) {
            return false;
        }
        return !(Math.min(x - lo, hi - x) < STEP && Math.min(z - lo, hi - z) < STEP);
    }

    /** Whether pixel x, z of a block turned to open toward {@code open} is earth (the model's own way is east). */
    public static boolean solid(int x, int z, boolean lower, Direction open) {
        // its block state turns the model a quarter clockwise (seen from above) for each step from east: back to the model
        int turns = switch (open) {
            case SOUTH -> 1;
            case WEST -> 2;
            case NORTH -> 3;
            default -> 0;
        };
        for (int i = 0; i < turns; i++) {
            int bx = z, bz = 15 - x;      // undoing one quarter turn: the model's (bx, bz) turned is (15 - bz, bx)
            x = bx;
            z = bz;
        }
        return !opening(x, z, lower);
    }

    /** The mouth's shape: the ring, a block tall. */
    public static VoxelShape mouth() {
        return Built.MOUTH;
    }

    /** The shaft's shape: the ring open toward the chamber. */
    public static VoxelShape shaft(Direction chamber) {
        return Built.SHAFT.getOrDefault(chamber, Built.SHAFT.get(Direction.EAST));
    }

    /**
     * The silk's way for the block at dx, dz from the mouth (each -1, 0 or 1, not both 0): beside the mouth, the mouth's
     * way from it; at a corner, the one of the mouth's two ways with the other counter-clockwise of it (north with west,
     * east with north, south with east, west with south), the corner model's own way being north and west.
     */
    public static Direction silkFacing(int dx, int dz) {
        if (dx != 0 && dz != 0) {
            Direction a = Direction.fromDelta(-dx, 0, 0), b = Direction.fromDelta(0, 0, -dz);
            return a.getCounterClockWise() == b ? a : b;
        }
        return Direction.fromDelta(-dx, 0, -dz);
    }

    /**
     * The dig's earth (the dig plan's step 4, {@code docs/plans/spider-dig.md}; the models {@code spider_dig_*} drawn by the
     * same rule): how tall the earth stands (pixels) over pixel x, z of a block being dug. Cut down from its top (the
     * mouth's grass block or the shaft's earth), the opening's shape is dug to {@code depth} x 4 pixels and the ring round
     * it stands whole; cut in from its side (the chamber's), a tunnel 8 pixels wide and the block's height goes in from
     * its {@code facing} side {@code depth} x 4 pixels (the model's own way west).
     */
    public static int dugHeight(int x, int z, boolean side, int depth, Direction facing) {
        if (!side) {
            return opening(x, z, false) ? 16 - 4 * depth : 16;
        }
        int turns = switch (facing) {      // the block state turns the model a quarter clockwise for each step from west
            case NORTH -> 1;
            case EAST -> 2;
            case SOUTH -> 3;
            default -> 0;
        };
        for (int i = 0; i < turns; i++) {
            int bx = z, bz = 15 - x;
            x = bx;
            z = bz;
        }
        return x < 4 * depth && z >= 4 && z < 12 ? 0 : 16;
    }

    /** The shape of a block being dug (cut from its top or its side, as {@link #dugHeight}). */
    public static VoxelShape dug(boolean side, int depth, Direction facing) {
        int key = (side ? 16 * facing.get2DDataValue() : 0) + depth + (side ? 4 : 0);
        return Built.DUG.computeIfAbsent(key, k -> {
            VoxelShape shape = Shapes.empty();
            for (int z = 0; z < 16; z++) {
                int x = 0;
                while (x < 16) {
                    int h = dugHeight(x, z, side, depth, facing);
                    int x0 = x;
                    while (x + 1 < 16 && dugHeight(x + 1, z, side, depth, facing) == h) {
                        x++;
                    }
                    if (h > 0) {
                        shape = Shapes.or(shape, Block.box(x0, 0, z, x + 1, h, z + 1));
                    }
                    x++;
                }
            }
            return shape.optimize();
        });
    }

    /** The ring as boxes, a run of earth along each row of pixels (rows alike merged by the shape's own optimising). */
    private static VoxelShape build(boolean lower, Direction open) {
        VoxelShape shape = Shapes.empty();
        for (int z = 0; z < 16; z++) {
            int x = 0;
            while (x < 16) {
                if (!solid(x, z, lower, open)) {
                    x++;
                    continue;
                }
                int x0 = x;
                while (x + 1 < 16 && solid(x + 1, z, lower, open)) {
                    x++;
                }
                shape = Shapes.or(shape, Block.box(x0, 0, z, x + 1, 16, z + 1));
                x++;
            }
        }
        return shape.optimize();
    }
}
