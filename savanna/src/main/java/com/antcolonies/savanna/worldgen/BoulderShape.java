package com.antcolonies.savanna.worldgen;

/**
 * The shape of a sunken boulder (Neon's rule, approved by the user on the page of {@code docs/handoff/deadwood_flats_biome.md}
 * 2B): one to three rounded stone lumps sunk 25 to 50 in 100 into the ground, cut into half-block cells over the ground
 * and whole blocks of stone under it. The page's own three rocks, kept number for number ({@code BoulderShapeTest} holds
 * them to it cell for cell), turned by quarters, mirrored and made smaller or bigger for variety.
 *
 * <p>Measured from the rock's middle, a corner between blocks, at the level of the ground's top. Pure arithmetic.
 */
public final class BoulderShape {
    /** Neon's three rocks: how far each is sunk (a share of its first lump's height) and its lumps. */
    public enum Kind {
        /** A round rock with a smaller one against it, about 4 blocks across and 1.5 high. */
        DOME(0.46, new Lump(0, 1.4, 0, 2.0, 1.5, 1.75, 2.25, true), new Lump(1.4, 0.9, 0.6, 1.1, 0.9, 1.0, 2.2, true)),
        /** A rock with another balanced on top, 2.5 high. */
        BALANCING(0.38, new Lump(0, 1.35, 0, 1.9, 1.45, 1.65, 2.25, true), new Lump(0.35, 2.85, -0.1, 1.15, 0.85, 1.0, 2.15, true),
                new Lump(-1.7, 0.75, 0.8, 0.85, 0.65, 0.75, 2.2, true)),
        /** A long low back of rock, 5 by 4 blocks and 1 high. */
        WHALEBACK(0.48, new Lump(0, 1.1, 0, 2.8, 1.25, 2.1, 2.35, false));

        public final double sink;
        private final Lump[] lumps;

        Kind(double sink, Lump... lumps) {
            this.sink = sink;
            this.lumps = lumps;
        }
    }

    /** One rounded lump: its middle, its half sizes, how square it is (2: round), and whether it narrows below its middle. */
    private record Lump(double x, double y, double z, double rx, double ry, double rz, double square, boolean undercut) {
    }

    /** A rock goes at most this many whole blocks down into the ground. */
    public static final int DEEP = 2;

    /** A top layer of fewer cells than this is left off: a small cap on a wide rock looks like a button. */
    private static final int CAP = 6;

    private final Kind kind;
    private final int turns, reach, top;
    private final boolean mirrored;
    private final double scale, down;
    /** The cells from a block under the ground's top up, by half blocks: layer, row, place (see {@link #cell}). */
    private final boolean[] cells;

    /** {@code turns}: quarter turns; {@code scale}: 1 as the page; {@code sink}: the share under the ground ({@link Kind#sink} the page's). */
    public BoulderShape(Kind kind, int turns, boolean mirrored, double scale, double sink) {
        this.kind = kind;
        this.turns = turns & 3;
        this.mirrored = mirrored;
        this.scale = scale;
        this.down = kind.lumps[0].ry * 2 * sink;
        double far = 0, high = 0;
        for (Lump l : kind.lumps) {
            far = Math.max(far, Math.max(Math.abs(l.x) + l.rx, Math.abs(l.z) + l.rz));
            high = Math.max(high, l.y - down + l.ry);
        }
        this.reach = (int) Math.ceil(far * scale - 0.25);
        int wide = 4 * reach, layers = 2 + 2 * (int) Math.ceil(high * scale - 0.25);
        this.cells = new boolean[layers * wide * wide];
        for (int i = 0; i < cells.length; i++) {
            cells[i] = rock((i % wide - 2 * reach) * 0.5 + 0.25, (i / (wide * wide) - 2) * 0.5 + 0.25, (i / wide % wide - 2 * reach) * 0.5 + 0.25);
        }
        int full = layers;
        while (full > 3 && count(full - 1, wide * wide) < CAP) {
            full--;
            java.util.Arrays.fill(cells, full * wide * wide, (full + 1) * wide * wide, false);
        }
        this.top = (full - 1) / 2;
    }

    private int count(int layer, int size) {
        int n = 0;
        for (int i = layer * size; i < (layer + 1) * size; i++) {
            n += cells[i] ? 1 : 0;
        }
        return n;
    }

    /** No part of it lies further than this from its middle, along either way. */
    public int reach() {
        return reach;
    }

    /** The first whole block over the ground with nothing of it. */
    public int top() {
        return top;
    }

    /** Whether there is rock at a point. */
    private boolean inside(double x, double y, double z) {
        double a = x / scale, b = z / scale, h = y / scale + down;
        for (int i = 0; i < turns; i++) {
            double was = a;
            a = b;
            b = -was;
        }
        a = mirrored ? -a : a;
        for (Lump l : kind.lumps) {
            double dx = (a - l.x) / l.rx, dy = (h - l.y) / l.ry, dz = (b - l.z) / l.rz;
            if (l.undercut && dy < -0.15) {
                double in = 1 + (-dy - 0.15) * 0.40;
                dx *= in;
                dz *= in;
            }
            if (Math.pow(Math.abs(dx), l.square) + Math.pow(Math.abs(dy), l.square) + Math.pow(Math.abs(dz), l.square) <= 1) {
                return true;
            }
        }
        return false;
    }

    /** Whether a cell is rock by its middle, with rock on two sides of it at least (a lone one would stick out of the rock's face like a peg). */
    private boolean rock(double x, double y, double z) {
        return inside(x, y, z) && (inside(x + 0.5, y, z) ? 1 : 0) + (inside(x - 0.5, y, z) ? 1 : 0) + (inside(x, y - 0.5, z) ? 1 : 0)
                + (inside(x, y + 0.5, z) ? 1 : 0) + (inside(x, y, z + 0.5) ? 1 : 0) + (inside(x, y, z - 0.5) ? 1 : 0) > 1;
    }

    /** Whether there is rock in a half-block cell, counted from the middle and the ground's top. */
    private boolean cell(int x, int y, int z) {
        int wide = 4 * reach, i = x + 2 * reach, k = z + 2 * reach, layer = y + 2;
        int at = (layer * wide + k) * wide + i;
        return i >= 0 && i < wide && k >= 0 && k < wide && layer >= 0 && at < cells.length && cells[at];
    }

    /**
     * The rock's half-block cells in a block over the ground (or, where the ground lies a block lower, beside it), a bit each
     * (1 for east, 2 for south, 4 for up, as {@code BoulderBlock}).
     */
    public int cells(int x, int y, int z) {
        int found = 0;
        for (int i = 0; i < 8; i++) {
            found |= cell(2 * x + (i & 1), 2 * y + (i >> 2), 2 * z + (i >> 1 & 1)) ? 1 << i : 0;
        }
        return found;
    }

    /** Whether a block of the ground is rock: the rock reaches its upper half, or stands on the ground's top ({@code surface}) over it. */
    public boolean stone(int x, int y, int z, int surface) {
        return y >= surface - DEEP && y < surface && (inside(x + 0.5, y + 0.75, z + 0.5) || inside(x + 0.5, surface + 0.25, z + 0.5));
    }
}
