package com.antcolonies.savanna.worldgen.kopje;

import java.util.Arrays;
import java.util.List;

/**
 * Neon's six kopjes, block for block as the approved page builds them ({@code references/rocky_steppe/neon_kopjes_v2_studio.html},
 * {@code generateKopjeBlocks}; {@code docs/plans/rocky-steppe.md}, step 2): big soft lumps of rock with hollows taken out of them, cut into
 * whole blocks, slabs, stairs and walls, each given its rock by how it has weathered. Numbers only, no Minecraft in it.
 *
 * <p>Change a shape on the page first, then here, then {@code node tools/kopje_golden.js}: {@code KopjeShapeTest} holds the two together.
 */
public final class KopjeShape {
    /** What fills a cell: the page's numbers. A stair's facing is the side it rises to. */
    public static final byte AIR = 0, FULL = 1, SLAB = 2, TOP_SLAB = 3, STAIR = 4, TOP_STAIR = 5, WALL = 6, WATER = 7, SOIL = 8;
    /** Which rock it is: the page's tiles. */
    public static final byte GRIT = 0, MAIN = 7, WARM = 8, CROWN = 9, DARK = 10, STREAK = 11, BASE = 12, ACCENT = 13, WET = 14, POOL = 15;
    /** The four ways (x, z): north, south, east, west; and each one's opposite. */
    public static final int[][] WAYS = {{0, -1}, {0, 1}, {1, 0}, {-1, 0}};
    static final int[] BACK = {1, 0, 3, 2};

    /** One lump of rock, or one hollow: an egg with squared sides, leaning ({@code tx}), its top flattened, its foot pinched in. */
    record Lump(double x, double y, double z, double rx, double ry, double rz, double sq, boolean undercut, double tx, double flatTop, double rough) {
    }

    /** A pool's or a soil pocket's round. */
    record Basin(double x, double y, double z, double rx, double rz) {
    }

    private static Lump lump(double x, double y, double z, double rx, double ry, double rz, double sq, boolean undercut, double tx, double flatTop, double rough) {
        return new Lump(x, y, z, rx, ry, rz, sq, undercut, tx, flatTop, rough);
    }

    /** The six: three mid-size tors (7 and 8 blocks tall), three hero kopjes (11 to 15). */
    public enum Kind {
        BALANCING_TOR(false, 7, 7, 10, List.of(
                lump(0, 1.4, 0, 4.5, 2.2, 3.8, 2.35, false, 0, 0.3, 0.14),
                lump(-0.3, 3.8, 0.1, 2.4, 2, 2.1, 2.25, true, -0.1, 0, 0.13),
                lump(0.9, 6.4, -0.1, 3.8, 1.9, 2.9, 2.55, true, 0.18, 0.38, 0.12),
                lump(-3.8, 1.4, 1.7, 2.1, 1.8, 1.9, 2.3, true, 0, 0, 0.14),
                lump(3.6, 1, -1.8, 2, 1.4, 1.7, 2.35, false, 0, 0.25, 0.13)),
                List.of(lump(3, 4, 0.2, 1.8, 1.3, 2.4, 2.1, false, 0, 0, 0)),
                List.of(),
                List.of(new Basin(-2.4, 3, -1, 1.2, 1.1))),
        SPLIT_CLEFT_TOR(false, 8, 7, 9, List.of(
                lump(-3.2, 3, -0.3, 2.8, 4.2, 3.3, 2.5, true, 0.12, 0.3, 0.13),
                lump(3.3, 2.5, 0.3, 2.7, 3.6, 3.1, 2.45, true, -0.1, 0.34, 0.13),
                lump(0.1, 5.8, -0.4, 2.3, 1.35, 1.8, 2.3, true, 0, 0, 0.1),
                lump(0.4, 0.8, 3.4, 4, 1.2, 2, 2.5, false, 0, 0.42, 0.11)),
                List.of(lump(0.05, 2, 0.1, 1.35, 3, 5.5, 3, false, 0, 0, 0)),
                List.of(),
                List.of(new Basin(-3.2, 6, -0.3, 1.1, 1.1), new Basin(0, 0, 0.2, 1.1, 2.6))),
        TERRACE_OVERHANG(false, 8, 7, 10, List.of(
                lump(-3.4, 1.2, 0.4, 3.5, 1.8, 3.5, 2.55, false, 0, 0.48, 0.12),
                lump(-0.5, 2.8, 0.1, 3.7, 2.5, 3.4, 2.55, false, 0, 0.48, 0.11),
                lump(2.3, 6, -0.2, 3.6, 2.4, 3.1, 2.5, true, 0.24, 0.38, 0.13),
                lump(0.9, 3, -1.7, 2.5, 3.2, 2.1, 2.4, false, 0, 0, 0.13)),
                List.of(lump(3.8, 1.8, 1, 2.5, 2.5, 2.7, 2.4, false, 0, 0, 0)),
                List.of(new Basin(-0.6, 4.5, 0.2, 2.1, 1.8)),
                List.of(new Basin(-3.8, 2.5, -1, 1.2, 1.1))),
        CASTLE_KOPJE(true, 12, 11, 17, List.of(
                lump(0, 1.6, 0.5, 9.6, 2.8, 8.2, 2.45, false, 0, 0.38, 0.14),
                lump(-4.8, 3.8, 3, 4.4, 2.7, 3.9, 2.55, false, 0, 0.48, 0.12),
                lump(-2.2, 7, -0.9, 4.4, 5.4, 4.2, 2.45, true, 0.08, 0.34, 0.14),
                lump(3.8, 5.6, -0.5, 3.9, 4.7, 3.9, 2.45, true, -0.06, 0.32, 0.14),
                lump(-1, 12.6, -1, 3.9, 2.5, 3.1, 2.55, true, 0.16, 0.4, 0.12),
                lump(4.2, 10.2, -1.2, 2.6, 2, 2.3, 2.35, true, -0.1, 0, 0.13),
                lump(3.5, 5.2, 3.8, 4, 1.9, 3.1, 2.6, true, 0.12, 0.44, 0.12),
                lump(-6.6, 2.5, -3.8, 3.2, 2.7, 2.8, 2.35, true, 0, 0, 0.14)),
                List.of(lump(3.8, 1.9, 4.6, 3, 2.5, 3.2, 2.5, false, 0, 0, 0),
                        lump(1.1, 6.4, -0.7, 1.15, 3.8, 4.2, 2.8, false, 0, 0, 0)),
                List.of(new Basin(-4.8, 5.5, 2.9, 2, 1.6)),
                List.of(new Basin(3.6, 6.5, 3.5, 1.5, 1.2), new Basin(-6.2, 4.5, -3.2, 1.4, 1.3))),
        SENTINEL_PROMONTORY(true, 12, 9, 16, List.of(
                lump(-6.6, 1.8, 0.2, 4.2, 2.5, 3.7, 2.5, false, 0, 0.44, 0.13),
                lump(-2.5, 4.9, 0, 4.8, 4, 4.1, 2.55, false, 0.22, 0.38, 0.13),
                lump(2.8, 9.6, -0.1, 6.2, 3.7, 4, 2.65, true, 0.44, 0.5, 0.12),
                lump(-0.2, 3.8, -2.5, 4.2, 4.5, 2.8, 2.45, false, 0, 0, 0.14),
                lump(-3, 2.7, -4.4, 3.1, 3.1, 2.4, 2.35, true, 0, 0, 0.14),
                lump(-1.6, 2.1, 4.3, 3, 2.5, 2.3, 2.4, true, 0, 0.36, 0.14),
                lump(-1.4, 11, -1.6, 2.4, 2.2, 2.1, 2.3, true, 0, 0, 0.13)),
                List.of(lump(5, 2.8, 0.4, 4.2, 3.9, 3.7, 2.35, false, 0, 0, 0)),
                List.of(new Basin(-2.7, 8, 0.6, 1.7, 1.4)),
                List.of(new Basin(-6.2, 3.5, 0.9, 1.4, 1.2), new Basin(-2.8, 5, -3.9, 1.3, 1.1))),
        WHALEBACK_CROWN(true, 13, 11, 14, List.of(
                lump(0, 2, 0, 11.4, 5.1, 9.2, 2.35, false, 0, 0.4, 0.11),
                lump(5.4, 1.6, 2, 5.8, 3.3, 4.9, 2.4, false, 0, 0.42, 0.12),
                lump(-2.7, 8.2, -1.6, 3.5, 3.2, 3, 2.45, true, -0.1, 0.28, 0.13),
                lump(1.8, 7.7, -2, 2.7, 2.5, 2.4, 2.35, true, 0.14, 0, 0.13),
                lump(-4.8, 6.3, 2.5, 2.6, 1.7, 2.2, 2.5, true, 0, 0.44, 0.12)),
                List.of(lump(-0.2, 7.4, -1.8, 1, 2.3, 3, 2.6, false, 0, 0, 0)),
                List.of(new Basin(1.8, 5.8, 2, 2.3, 1.8), new Basin(5.8, 4, 2.4, 1.6, 1.3)),
                List.of(new Basin(-1.4, 5.8, 3, 1.5, 1.2)));

        public final boolean hero;
        /** Half its grid each way, and the grid's height. */
        final int rx, rz, tall;
        final List<Lump> lumps, hollows;
        final List<Basin> pools, pockets;

        Kind(boolean hero, int rx, int rz, int tall, List<Lump> lumps, List<Lump> hollows, List<Basin> pools, List<Basin> pockets) {
            this.hero = hero;
            this.rx = rx;
            this.rz = rz;
            this.tall = tall;
            this.lumps = lumps;
            this.hollows = hollows;
            this.pools = pools;
            this.pockets = pockets;
        }
    }

    final Kind kind;
    final int rx, rz, wide, deep, tall;
    final byte[] shape, facing, rock;
    private final int seed;

    private KopjeShape(Kind kind, int seed) {
        this.kind = kind;
        this.seed = seed;
        rx = kind.rx;
        rz = kind.rz;
        wide = 2 * rx;
        deep = 2 * rz;
        tall = kind.tall;
        shape = new byte[wide * deep * tall];
        facing = new byte[shape.length];
        rock = new byte[shape.length];
    }

    /** A kopje as the page builds it from this seed, standing on flat ground at y 0, its middle at 0, 0. */
    static KopjeShape of(Kind kind, int seed) {
        KopjeShape k = new KopjeShape(kind, seed);
        k.lumps();
        k.crumbs();
        kind.pools.forEach(k::pool);
        kind.pockets.forEach(k::pocket);
        k.dress();
        k.weather();
        return k;
    }

    int index(int x, int y, int z) {
        return (y * deep + (z + rz)) * wide + (x + rx);
    }

    boolean inside(int x, int y, int z) {
        return x >= -rx && x < rx && z >= -rz && z < rz && y >= 0 && y < tall;
    }

    byte at(int x, int y, int z) {
        return inside(x, y, z) ? shape[index(x, y, z)] : AIR;
    }

    // ---------------------------------------------------------------- the rock

    private void lumps() {
        for (int y = 0; y < tall; y++) {
            for (int z = -rz; z < rz; z++) {
                for (int x = -rx; x < rx; x++) {
                    boolean foot = solid(x + 0.5, y + 0.25, z + 0.5), head = solid(x + 0.5, y + 0.75, z + 0.5);
                    shape[index(x, y, z)] = foot && head ? FULL : foot ? SLAB : head ? TOP_SLAB : AIR;
                }
            }
        }
    }

    private boolean solid(double x, double y, double z) {
        double n = Double.NaN;
        boolean hit = false;
        for (Lump l : kind.lumps) {
            double reach = reach(l, x, y, z);
            if (reach > 1 + l.rough) {
                continue; // (however rough, not this far out)
            }
            if (Double.isNaN(n)) {
                n = (noise3(x * 0.36 + seed * 0.1, y * 0.42, z * 0.36 - seed * 0.1, seed) - 0.5) * 2.0;
            }
            if (reach <= 1.0 + n * l.rough) {
                hit = true;
                break;
            }
        }
        if (hit) {
            for (Lump h : kind.hollows) {
                if (reach(h, x, y, z) <= 1.0) {
                    return false;
                }
            }
        }
        return hit;
    }

    /** How far out of a lump's middle a point lies: up to 1 is in it. */
    private static double reach(Lump l, double x, double y, double z) {
        double ly = y - l.y, dx = (x - l.x - ly * l.tx) / l.rx, dy = ly / l.ry, dz = (z - l.z) / l.rz;
        if (l.flatTop > 0 && dy > 1.0 - l.flatTop) {
            dy = (1.0 - l.flatTop) + (dy - (1.0 - l.flatTop)) * 2.1;
        }
        if (l.undercut && dy < -0.15) {
            double pinch = 1.0 + (-dy - 0.15) * 0.42;
            dx *= pinch;
            dz *= pinch;
        }
        return Math.pow(Math.abs(dx), l.sq) + Math.pow(Math.abs(dy), l.sq) + Math.pow(Math.abs(dz), l.sq);
    }

    private boolean isRock(int x, int y, int z) {
        byte s = inside(x, y, z) ? shape[index(x, y, z)] : AIR;
        return inside(x, y, z) ? s != AIR && s != WATER : y < 0;
    }

    private boolean isFull(int x, int y, int z) {
        return full(shape, x, y, z);
    }

    private boolean full(byte[] in, int x, int y, int z) {
        return inside(x, y, z) ? in[index(x, y, z)] == FULL || in[index(x, y, z)] == SOIL : y < 0;
    }

    private boolean air(byte[] in, int x, int y, int z) {
        return inside(x, y, z) ? in[index(x, y, z)] == AIR : y >= 0;
    }

    /** Crumbs held by fewer than two neighbours are taken off, one after the other as the page does. */
    private void crumbs() {
        for (int y = 0; y < tall; y++) {
            for (int z = -rz; z < rz; z++) {
                for (int x = -rx; x < rx; x++) {
                    if (shape[index(x, y, z)] == AIR) {
                        continue;
                    }
                    int held = (isRock(x, y + 1, z) ? 1 : 0) + (isRock(x, y - 1, z) ? 1 : 0);
                    for (int[] way : WAYS) {
                        held += isRock(x + way[0], y, z + way[1]) ? 1 : 0;
                    }
                    if (held < 2) {
                        shape[index(x, y, z)] = AIR;
                    }
                }
            }
        }
    }

    /** A rain pool worn one block into a flat top, every side of it whole rock. */
    private void pool(Basin p) {
        int cx = (int) Math.round(p.x), cz = (int) Math.round(p.z), y = tall - 1;
        while (y >= 2 && !(inside(cx, y, cz) && isRock(cx, y, cz))) {
            y--;
        }
        if (y < 2) {
            return;
        }
        int x0 = (int) Math.floor(p.x - p.rx), x1 = (int) Math.ceil(p.x + p.rx), z0 = (int) Math.floor(p.z - p.rz), z1 = (int) Math.ceil(p.z + p.rz);
        for (int z = z0; z <= z1; z++) {
            for (int x = x0; x <= x1; x++) {
                if (inside(x, y, z) && Math.hypot((x + 0.5 - p.x) / p.rx, (z + 0.5 - p.z) / p.rz) <= 0.88 && isFull(x, y - 1, z)) {
                    for (int up = y + 1; up < tall; up++) {
                        shape[index(x, up, z)] = AIR;
                    }
                    shape[index(x, y, z)] = WATER;
                }
            }
        }
        for (int pass = 0; pass < 2; pass++) {
            for (int z = z0 - 1; z <= z1 + 1; z++) {
                for (int x = x0 - 1; x <= x1 + 1; x++) {
                    if (at(x, y, z) == WATER) {
                        seal(x, y, z);
                    }
                }
            }
        }
    }

    private void seal(int x, int y, int z) {
        for (int w : new int[] {2, 3, 1, 0}) { // (the page goes round east, west, south, north)
            int bx = x + WAYS[w][0], bz = z + WAYS[w][1];
            if (!inside(bx, y, bz)) {
                shape[index(x, y, z)] = FULL;
                break;
            }
            byte s = shape[index(bx, y, bz)];
            if (s == SLAB || (s == AIR || s == TOP_SLAB || s == WALL) && isFull(bx, y - 1, bz)) {
                shape[index(bx, y, bz)] = FULL;
            } else if (s == AIR || s == TOP_SLAB || s == WALL) {
                shape[index(x, y, z)] = FULL;
            }
        }
    }

    /** Grit gathered in a hollow of a ledge, where a fig or an aloe can root. */
    private void pocket(Basin p) {
        for (int z = (int) Math.floor(p.z - p.rz); z <= Math.ceil(p.z + p.rz); z++) {
            for (int x = (int) Math.floor(p.x - p.rx); x <= Math.ceil(p.x + p.rx); x++) {
                if (Math.hypot((x + 0.5 - p.x) / p.rx, (z + 0.5 - p.z) / p.rz) > 1.0) {
                    continue;
                }
                for (int y = Math.min(tall - 2, (int) Math.round(p.y) + 2); y >= 0; y--) {
                    if (inside(x, y, z) && shape[index(x, y, z)] == FULL && shape[index(x, y + 1, z)] == AIR) {
                        shape[index(x, y, z)] = SOIL;
                        break;
                    }
                }
            }
        }
    }

    // ---------------------------------------------------------------- its edges

    /** Stairs, stairs on their heads and walls where the rock's edges are. */
    private void dress() {
        byte[] was = shape.clone();
        for (int y = 0; y < tall; y++) {
            for (int z = -rz; z < rz; z++) {
                for (int x = -rx; x < rx; x++) {
                    int i = index(x, y, z);
                    byte s = was[i];
                    if (s == SLAB && air(was, x, y + 1, z) && full(was, x, y - 1, z)) {
                        // a slab at a cliff's foot: a stair up to it
                        int to = -1, walls = 0;
                        for (int w = 0; w < 4; w++) {
                            if (full(was, x + WAYS[w][0], y, z + WAYS[w][1])) {
                                walls++;
                                to = openBehind(was, x, y, z, w) ? w : to;
                            }
                        }
                        if (to >= 0 && walls <= 2) {
                            set(i, STAIR, to);
                        }
                    } else if (s == TOP_SLAB && air(was, x, y - 1, z)) {
                        // an overhang's belly: a stair on its head
                        for (int w = 0; w < 4; w++) {
                            if (full(was, x + WAYS[w][0], y, z + WAYS[w][1]) && openBehind(was, x, y, z, w)) {
                                set(i, TOP_STAIR, w);
                                break;
                            }
                        }
                    } else if (s == FULL && y >= 1 && air(was, x, y + 1, z) && full(was, x, y - 1, z)) {
                        // a corner sticking out of a shoulder: worn to a stair, here and there to a rib
                        if (!byWater(was, x, y, z)) {
                            int only = onlyWall(was, x, y, z);
                            double roll = only < 0 ? 0 : hash3(x, y, z, seed + 77);
                            if (roll > 0.84 && y <= tall - 3) {
                                shape[i] = WALL;
                            } else if (roll > 0.34) {
                                set(i, STAIR, only);
                            }
                        }
                    } else if (s == FULL && y >= 2 && air(was, x, y - 1, z) && full(was, x, y + 1, z)) {
                        int only = onlyWall(was, x, y, z);
                        if (only >= 0 && hash3(x, y, z, seed + 88) > 0.25) {
                            set(i, TOP_STAIR, only);
                        }
                    } else if (s == AIR && y >= 1 && y <= tall - 3 && full(was, x, y - 1, z) && full(was, x, y + 1, z)) {
                        int walls = 0;
                        for (int[] way : WAYS) {
                            walls += full(was, x + way[0], y, z + way[1]) ? 1 : 0;
                        }
                        if (walls >= 2 && hash3(x, y, z, seed + 99) > 0.72) {
                            shape[i] = WALL;
                        }
                    }
                }
            }
        }
    }

    private void set(int i, byte what, int way) {
        shape[i] = what;
        facing[i] = (byte) way;
    }

    private boolean openBehind(byte[] was, int x, int y, int z, int way) {
        int[] back = WAYS[BACK[way]];
        return air(was, x + back[0], y, z + back[1]);
    }

    private boolean byWater(byte[] was, int x, int y, int z) {
        for (int[] way : WAYS) {
            if (inside(x + way[0], y, z + way[1]) && was[index(x + way[0], y, z + way[1])] == WATER) {
                return true;
            }
        }
        return false;
    }

    /** The one way there is whole rock beside a cell, or -1 if there is none or more. */
    private int onlyWall(byte[] was, int x, int y, int z) {
        int only = -1;
        for (int w = 0; w < 4; w++) {
            if (full(was, x + WAYS[w][0], y, z + WAYS[w][1])) {
                if (only >= 0) {
                    return -1;
                }
                only = w;
            }
        }
        return only;
    }

    // ---------------------------------------------------------------- its colours

    /** Which rock each cell is: mud dust at the foot, dark where it is shaded or rain runs down, bleached on top. */
    private void weather() {
        int[] top = new int[wide * deep];
        Arrays.fill(top, -1);
        for (int i = 0; i < shape.length; i++) {
            if (shape[i] != AIR) {
                top[i % (wide * deep)] = i / (wide * deep);
            }
        }
        for (int y = 0; y < tall; y++) {
            for (int z = -rz; z < rz; z++) {
                for (int x = -rx; x < rx; x++) {
                    int i = index(x, y, z);
                    byte s = shape[i];
                    if (s != AIR) {
                        rock[i] = s == WATER ? POOL : s == SOIL ? GRIT : rock(x, y, z, s, top[i % (wide * deep)]);
                    }
                }
            }
        }
    }

    private byte rock(int x, int y, int z, byte s, int top) {
        for (int dz = -1; dz <= 1; dz++) {
            for (int dx = -1; dx <= 1; dx++) {
                if (at(x + dx, y, z + dz) == WATER) {
                    return WET;
                }
            }
        }
        double broad = fbm2(x * 0.22 + 3.1, z * 0.22 - 1.9, seed + 11), streak = fbm2((x + z) * 0.26, (x - z) * 0.08, seed + 23), fine = hash3(x, y, z, seed + 37);
        if (top > y + 1 || s == TOP_STAIR || s == TOP_SLAB) {
            return fine > 0.78 ? MAIN : DARK;
        }
        if (y == 0 || y == 1 && broad < 0.45) {
            return fine > 0.72 ? MAIN : BASE;
        }
        if (y == top && y >= 3) {
            return broad > 0.62 ? CROWN : broad < 0.34 ? ACCENT : WARM;
        }
        if (streak > 0.58 && y >= 2) {
            return STREAK;
        }
        return broad + y * 0.03 > 0.54 ? WARM : MAIN;
    }

    // ---------------------------------------------------------------- the page's noise

    static double hash2(int x, int z, int seed) {
        return mixed(x * 374761393 ^ z * 668265263 ^ seed * 1442695041);
    }

    static double hash3(int x, int y, int z, int seed) {
        return mixed(x * 374761393 ^ y * (int) 2654435761L ^ z * 668265263 ^ seed * 1442695041);
    }

    private static double mixed(int h) {
        h = (h ^ h >>> 13) * 1274126177;
        return ((h ^ h >>> 16) & 0xFFFFFFFFL) / 4294967295.0;
    }

    private static double noise2(double x, double z, int seed) {
        int ix = (int) Math.floor(x), iz = (int) Math.floor(z);
        double fx = x - ix, fz = z - iz, ux = fx * fx * (3 - 2 * fx), uz = fz * fz * (3 - 2 * fz);
        double a = hash2(ix, iz, seed), b = hash2(ix + 1, iz, seed), c = hash2(ix, iz + 1, seed), d = hash2(ix + 1, iz + 1, seed);
        return (a + (b - a) * ux) * (1 - uz) + (c + (d - c) * ux) * uz;
    }

    private static double noise3(double x, double y, double z, int seed) {
        int ix = (int) Math.floor(x), iy = (int) Math.floor(y), iz = (int) Math.floor(z);
        double fx = x - ix, fy = y - iy, fz = z - iz;
        double ux = fx * fx * (3 - 2 * fx), uy = fy * fy * (3 - 2 * fy), uz = fz * fz * (3 - 2 * fz);
        double near = edge(ix, iy, iz, ux, seed), nearUp = edge(ix, iy + 1, iz, ux, seed), far = edge(ix, iy, iz + 1, ux, seed), farUp = edge(ix, iy + 1, iz + 1, ux, seed);
        return (near + (nearUp - near) * uy) * (1 - uz) + (far + (farUp - far) * uy) * uz;
    }

    private static double edge(int ix, int iy, int iz, double ux, int seed) {
        double a = hash3(ix, iy, iz, seed);
        return a + (hash3(ix + 1, iy, iz, seed) - a) * ux;
    }

    static double fbm2(double x, double z, int seed) {
        return noise2(x, z, seed) * 0.62 + noise2(x * 2.1 + 7.3, z * 2.1 - 4.1, seed + 19) * 0.28 + noise2(x * 4.2 - 2.7, z * 4.2 + 5.9, seed + 37) * 0.10;
    }
}
