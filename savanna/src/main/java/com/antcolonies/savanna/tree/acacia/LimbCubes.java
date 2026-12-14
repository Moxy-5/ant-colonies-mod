package com.antcolonies.savanna.tree.acacia;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import net.minecraft.nbt.CompoundTag;

/**
 * The quarter-block cubes of one acacia limb block (the acacias remake, step 4): up to 64 cubes, each with its bark tile
 * (the page's tile numbers, {@link AcaciaTiles}), kept as one 64-bit mask per tile. A cube's bit is
 * {@code (ly << 4) | (lz << 2) | lx}, its place in the block in quarters, as the page's {@code QuarterGrid} numbers it.
 *
 * <p>{@link #faces} builds the faces the block draws the way the page does ({@code QuarterGrid.emit}): a cube face is
 * left out where another cube touches it (in this block or, through {@code covered}, the next one), and the faces left
 * on one slice of the block are merged into rectangles of one tile. It is plain code, so the tests count faces without
 * the game.
 */
public final class LimbCubes {
    /** No cubes. */
    public static final LimbCubes EMPTY = new LimbCubes(new int[0], new long[0]);

    private final int[] tiles;
    private final long[] masks;
    private final long all;

    private LimbCubes(int[] tiles, long[] masks) {
        this.tiles = tiles;
        this.masks = masks;
        long a = 0;
        for (long m : masks) {
            a |= m;
        }
        this.all = a;
    }

    /** The cube bit of a place in the block (each 0 to 3). */
    public static int bit(int lx, int ly, int lz) {
        return (ly << 4) | (lz << 2) | lx;
    }

    /** Builds cubes one at a time; a cube put twice keeps its first tile. */
    public static final class Builder {
        private final int[] tileAt = new int[64];
        private long set;

        public Builder() {
            Arrays.fill(tileAt, -1);
        }

        public Builder put(int lx, int ly, int lz, int tile) {
            int b = bit(lx, ly, lz);
            if ((set & (1L << b)) == 0) {
                set |= 1L << b;
                tileAt[b] = tile;
            }
            return this;
        }

        public LimbCubes build() {
            List<Integer> order = new ArrayList<>();
            for (int b = 0; b < 64; b++) {
                if (tileAt[b] >= 0 && !order.contains(tileAt[b])) {
                    order.add(tileAt[b]);
                }
            }
            int[] tiles = new int[order.size()];
            long[] masks = new long[order.size()];
            for (int i = 0; i < tiles.length; i++) {
                tiles[i] = order.get(i);
                for (int b = 0; b < 64; b++) {
                    if (tileAt[b] == tiles[i]) {
                        masks[i] |= 1L << b;
                    }
                }
            }
            return new LimbCubes(tiles, masks);
        }
    }

    /** These cubes and another block's together; where both have one, this one's tile. */
    public LimbCubes with(LimbCubes more) {
        Builder both = new Builder();
        for (LimbCubes of : new LimbCubes[] {this, more}) {
            for (int b = 0; b < 64; b++) {
                if ((of.all >>> b & 1) != 0) {
                    both.put(b & 3, b >> 4, b >> 2 & 3, of.tileAt(b));
                }
            }
        }
        return both.build();
    }

    /** What is left of these cubes without another block's, whatever their tile; null when nothing is. */
    public @org.jetbrains.annotations.Nullable LimbCubes without(LimbCubes gone) {
        if ((all & ~gone.all) == 0) {
            return null;
        }
        Builder left = new Builder();
        for (int b = 0; b < 64; b++) {
            if (((all & ~gone.all) >>> b & 1) != 0) {
                left.put(b & 3, b >> 4, b >> 2 & 3, tileAt(b));
            }
        }
        return left.build();
    }

    /** Every cube, whatever its tile. */
    public long all() {
        return all;
    }

    public boolean isEmpty() {
        return all == 0;
    }

    public int count() {
        return Long.bitCount(all);
    }

    /** The tile of the cube at this bit, or -1 for none. */
    public int tileAt(int b) {
        for (int i = 0; i < masks.length; i++) {
            if ((masks[i] & (1L << b)) != 0) {
                return tiles[i];
            }
        }
        return -1;
    }

    /** The tiles used, in the order first put. */
    public int[] tiles() {
        return tiles.clone();
    }

    /** True when any cube has one of these tiles. */
    public boolean hasTile(int tile) {
        for (int t : tiles) {
            if (t == tile) {
                return true;
            }
        }
        return false;
    }

    /**
     * Which of this block's cubes sit on its face toward {@code dir} (0 +x, 1 -x, 2 +y, 3 -y, 4 +z, 5 -z), as the 16-bit
     * pattern a neighbour on that side reads: bit {@code (v << 2) | u} with u, v the face's own way across and up as
     * {@link #faces} lays them ({@code x} faces: u = z, v = y; {@code y} faces: u = x, v = z; {@code z} faces: u = x,
     * v = y).
     */
    public int sidePattern(int dir) {
        int axis = dir >> 1;
        int layer = (dir & 1) == 0 ? 3 : 0;
        int p = 0;
        for (int v = 0; v < 4; v++) {
            for (int u = 0; u < 4; u++) {
                int lx, ly, lz;
                if (axis == 0) {
                    lx = layer; ly = v; lz = u;
                } else if (axis == 1) {
                    lx = u; ly = layer; lz = v;
                } else {
                    lx = u; ly = v; lz = layer;
                }
                if ((all & (1L << bit(lx, ly, lz))) != 0) {
                    p |= 1 << ((v << 2) | u);
                }
            }
        }
        return p;
    }

    /**
     * One merged face: on side {@code dir} (as {@link #sidePattern}), at slice {@code slice} (0 to 3 along the side's
     * axis), covering quarters {@code u .. u + w} across and {@code v .. v + h} up, in one tile.
     */
    public record Face(int dir, int slice, int u, int v, int w, int h, int tile) {
    }

    /**
     * The faces this block draws. {@code covered[dir]} is what touches the block from outside on each side, as the
     * neighbour's {@link #sidePattern} of the opposite side (0xFFFF for a whole solid block, 0 for air or leaves).
     */
    public List<Face> faces(int[] covered) {
        List<Face> out = new ArrayList<>();
        int[] grid = new int[64];
        Arrays.fill(grid, -1);
        for (int i = 0; i < masks.length; i++) {
            long m = masks[i];
            while (m != 0) {
                int b = Long.numberOfTrailingZeros(m);
                m &= m - 1;
                grid[b] = tiles[i];
            }
        }
        int[] face = new int[16];
        boolean[] used = new boolean[16];
        for (int dir = 0; dir < 6; dir++) {
            int axis = dir >> 1;
            int step = (dir & 1) == 0 ? 1 : -1;
            for (int sl = 0; sl < 4; sl++) {
                boolean any = false;
                for (int v = 0; v < 4; v++) {
                    for (int u = 0; u < 4; u++) {
                        int lx, ly, lz;
                        if (axis == 0) {
                            lx = sl; ly = v; lz = u;
                        } else if (axis == 1) {
                            lx = u; ly = sl; lz = v;
                        } else {
                            lx = u; ly = v; lz = sl;
                        }
                        int idx = (v << 2) | u;
                        face[idx] = -1;
                        int tile = grid[bit(lx, ly, lz)];
                        if (tile < 0) {
                            continue;
                        }
                        int next = sl + step;
                        boolean hidden;
                        if (next < 0 || next > 3) {
                            hidden = (covered[dir] & (1 << idx)) != 0;
                        } else {
                            int nx = axis == 0 ? next : lx, ny = axis == 1 ? next : ly, nz = axis == 2 ? next : lz;
                            hidden = grid[bit(nx, ny, nz)] >= 0;
                        }
                        if (!hidden) {
                            face[idx] = tile;
                            any = true;
                        }
                    }
                }
                if (!any) {
                    continue;
                }
                Arrays.fill(used, false);
                for (int v = 0; v < 4; v++) {
                    for (int u = 0; u < 4; u++) {
                        int idx = (v << 2) | u;
                        if (used[idx] || face[idx] < 0) {
                            continue;
                        }
                        int tile = face[idx];
                        int w = 1;
                        while (u + w < 4 && !used[(v << 2) | (u + w)] && face[(v << 2) | (u + w)] == tile) {
                            w++;
                        }
                        int h = 1;
                        outer:
                        while (v + h < 4) {
                            for (int k = 0; k < w; k++) {
                                int ti = ((v + h) << 2) | (u + k);
                                if (used[ti] || face[ti] != tile) {
                                    break outer;
                                }
                            }
                            h++;
                        }
                        for (int dv = 0; dv < h; dv++) {
                            for (int du = 0; du < w; du++) {
                                used[((v + dv) << 2) | (u + du)] = true;
                            }
                        }
                        out.add(new Face(dir, sl, u, v, w, h, tile));
                    }
                }
            }
        }
        return out;
    }

    public CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        tag.putIntArray("tiles", tiles);
        tag.putLongArray("masks", masks);
        return tag;
    }

    public static LimbCubes load(CompoundTag tag) {
        int[] t = tag.getIntArray("tiles");
        long[] m = tag.getLongArray("masks");
        if (t.length != m.length || t.length == 0) {
            return EMPTY;
        }
        return new LimbCubes(t, m);
    }

    @Override
    public boolean equals(Object o) {
        return o instanceof LimbCubes c && Arrays.equals(tiles, c.tiles) && Arrays.equals(masks, c.masks);
    }

    @Override
    public int hashCode() {
        return 31 * Arrays.hashCode(tiles) + Arrays.hashCode(masks);
    }
}
