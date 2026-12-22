package com.antcolonies.savanna.worldgen.kopje;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Deterministic procedural multi-chamber Shallow Kopje Cavern network generator
 * ({@code antcolonies:kopje_caverns}, Step 7). Exact 1:1 port of {@code tools/kopje_caverns_shape.js}
 * verified bit-for-bit against {@code data/antcolonies/rocky_steppe/kopje_caverns_layouts.json}.
 *
 * <p>Generates 3 distinct shallow interconnected African granite cavern networks ({@code 46 x 24 x 32},
 * {@code SURF_Y = 17}, chambers sitting shallow at {@code y = surface - 14 .. surface - 2}) with
 * walkable sinkhole spiral terraces or sloped grotto entry tunnels, stepped Travertine Rimstone
 * pools, Kitum-style Salt-Lick Galleries, hanging Rock Fig roots &amp; seep curtains, and ochre cave art.
 */
public final class KopjeCavernShape {
    public static final int SX = 46, SY = 24, SZ = 32, SURF_Y = 17;

    // Exact block palette codes matching tools/kopje_caverns_shape.js (B.*)
    public static final byte AIR = 0;
    public static final byte TUFF = 1;
    public static final byte DRIPSTONE = 2;
    public static final byte ANDESITE = 3;
    public static final byte CALCITE = 4;
    public static final byte PACKED_MUD = 5;
    public static final byte COBBLESTONE = 6;
    public static final byte ROOTED_DIRT = 7;
    public static final byte WATER = 8;
    public static final byte TUFF_SLAB = 9;
    public static final byte TUFF_SLAB_TOP = 10;
    public static final byte ANDESITE_SLAB = 11;
    public static final byte STEPPE_GRIT = 12;
    public static final byte BEDROCK_PAVEMENT = 13;
    public static final byte KOPJE_BERRY_SHRUB = 14;
    public static final byte TRAVERTINE = 15;
    public static final byte TRAVERTINE_SLAB = 16;
    public static final byte WET_TRAVERTINE = 17;
    public static final byte SALT_PILLAR_BASE = 18;
    public static final byte SALT_PILLAR_MID = 19;
    public static final byte SALT_PILLAR_TOP = 20;
    public static final byte SALT_PILLAR_STUMP = 21;
    public static final byte SALT_CRUST_THIN = 22;
    public static final byte SALT_CRUST_THICK = 23;
    public static final byte SALT_CRUST_CLUSTER = 24;
    public static final byte SEEP_CURTAIN_BODY = 25;
    public static final byte SEEP_CURTAIN_TIP = 26;
    public static final byte SEEP_CRESS = 27;
    public static final byte CAVE_ROOT_TOP = 28;
    public static final byte CAVE_ROOT_MID = 29;
    public static final byte CAVE_ROOT_TIP = 30;
    public static final byte GROTTO_FERN = 31;
    public static final byte GROTTO_MOSS = 32;
    public static final byte SALT_VEIN = 33;
    public static final byte ROCK_ART_ELAND = 34;
    public static final byte ROCK_ART_ELEPHANT = 35;
    public static final byte ROCK_ART_GIRAFFE = 36;
    public static final byte LICHEN_GOLD = 37;
    public static final byte FIG_BARK = 38;
    public static final byte FIG_LEAF_SHADE = 39;
    public static final byte FIG_LEAF_SUN = 40;

    public enum Archetype {
        SUN_CASCADE_SYSTEM,
        TWIN_SINKHOLE_CROSSING,
        GROTTO_DEEP_SANCTUARY
    }

    public record Room(String kind, double cx, double cz, double rx, double rz, int floorY, int ceilY) {}
    public record Tunnel(Room a, Room b, double w, double h) {}
    public record Skylight(double cx, double cz, double r, int floorY, boolean isMain) {}
    public record RimstoneSpec(double cx, double cz, double startX, double endX, int topY, int botY) {}
    public record EntryRamp(double x0, double z0, double x1, double z1, int yTop, int yBot) {}
    public record SaltPillar(int x, int y, int z, int height, boolean stump) {}
    public record Mural(int x, int y, int z, byte motif) {}

    public final Archetype archetype;
    public final int seed;
    public final byte[] grid;
    public final byte[] carvedShell;
    public final List<Room> rooms;
    public final List<Skylight> skylights;
    public final List<SaltPillar> saltPillars;
    public final List<Mural> murals;
    public final Set<Long> skylightOpenMask;
    public final EntryRamp entryRamp;
    public final int reachableTiles;
    public final int roomsReached;

    private KopjeCavernShape(Archetype archetype, int seed, byte[] grid, byte[] carvedShell,
                             List<Room> rooms, List<Skylight> skylights, List<SaltPillar> saltPillars,
                             List<Mural> murals, Set<Long> skylightOpenMask, EntryRamp entryRamp,
                             int reachableTiles, int roomsReached) {
        this.archetype = archetype;
        this.seed = seed;
        this.grid = grid;
        this.carvedShell = carvedShell;
        this.rooms = rooms;
        this.skylights = skylights;
        this.saltPillars = saltPillars;
        this.murals = murals;
        this.skylightOpenMask = skylightOpenMask;
        this.entryRamp = entryRamp;
        this.reachableTiles = reachableTiles;
        this.roomsReached = roomsReached;
    }

    public byte at(int x, int y, int z) {
        if (x < 0 || x >= SX || y < 0 || y >= SY || z < 0 || z >= SZ) {
            return AIR;
        }
        return grid[(y * SZ + z) * SX + x];
    }

    public boolean inShell(int x, int y, int z) {
        if (x < 0 || x >= SX || y < 0 || y >= SY || z < 0 || z >= SZ) {
            return false;
        }
        return carvedShell[(y * SZ + z) * SX + x] != 0;
    }

    public boolean isSkylightColumn(int x, int z) {
        return skylightOpenMask.contains(colKey(x, z));
    }

    public boolean walkable() {
        return roomsReached == rooms.size();
    }

    /** Exact FNV-1a 32-bit fingerprint of the full 3D block grid for parity testing against JS golden JSON. */
    public String gridFnv1a() {
        int fp = (int) 2166136261L;
        for (byte b : grid) {
            fp ^= (b & 0xFF);
            fp *= 16777619;
        }
        return String.format("%08x", fp);
    }

    private static long colKey(int x, int z) {
        return (((long) x) << 32) | (z & 0xFFFFFFFFL);
    }

    // =========================================================================
    // Deterministic PRNG & Value Noise (Exact JS Math.imul / >>> 0 Parity)
    // =========================================================================
    private static double hash3(int x, int y, int z, int seed) {
        int h = (x * 374761393)
                ^ (y * 668265263)
                ^ (z * 2147483647)
                ^ (seed * 1442695041);
        h = (h ^ (h >>> 13)) * 1274126177;
        return Integer.toUnsignedLong(h ^ (h >>> 16)) / 4294967296.0;
    }

    private static double hash2(int x, int z, int seed) {
        return hash3(x, 0, z, seed);
    }

    private static double vnoise2(double x, double z, int seed) {
        int ix = (int) Math.floor(x);
        int iz = (int) Math.floor(z);
        double fx = x - ix;
        double fz = z - iz;
        double ux = fx * fx * (3.0 - 2.0 * fx);
        double uz = fz * fz * (3.0 - 2.0 * fz);
        double a = hash2(ix, iz, seed);
        double b = hash2(ix + 1, iz, seed);
        double c = hash2(ix, iz + 1, seed);
        double d = hash2(ix + 1, iz + 1, seed);
        return (a + (b - a) * ux) * (1.0 - uz) + (c + (d - c) * ux) * uz;
    }

    private static double fbm2(double x, double z, int seed) {
        return vnoise2(x, z, seed) * 0.65 + vnoise2(x * 2.13, z * 2.13, seed + 79) * 0.35;
    }

    private static double clamp(double v, double lo, double hi) {
        return v < lo ? lo : (v > hi ? hi : v);
    }

    /** JavaScript Math.round(x) parity: floor(x + 0.5). */
    private static int jsRound(double x) {
        return (int) Math.floor(x + 0.5);
    }

    public static boolean isSolidBlock(byte b) {
        return b != AIR && b != WATER && b != CAVE_ROOT_TOP && b != CAVE_ROOT_MID && b != CAVE_ROOT_TIP
                && b != SEEP_CURTAIN_BODY && b != SEEP_CURTAIN_TIP && b != GROTTO_FERN && b != GROTTO_MOSS
                && b != SEEP_CRESS && b != ROCK_ART_ELAND && b != ROCK_ART_ELEPHANT && b != ROCK_ART_GIRAFFE
                && b != LICHEN_GOLD && b != KOPJE_BERRY_SHRUB && b != SALT_CRUST_THIN && b != SALT_CRUST_THICK
                && b != SALT_CRUST_CLUSTER;
    }

    private static boolean isPassable(byte b) {
        return !isSolidBlock(b) && b != SALT_PILLAR_BASE && b != SALT_PILLAR_MID && b != SALT_PILLAR_TOP && b != SALT_PILLAR_STUMP;
    }

    private static boolean isStandable(byte b) {
        return isSolidBlock(b) || b == WATER || b == SALT_CRUST_THIN || b == SALT_CRUST_THICK;
    }

    public static KopjeCavernShape generate(Archetype archetype, int seed) {
        byte[] grid = new byte[SX * SY * SZ];
        byte[] carvedShell = new byte[SX * SY * SZ];

        boolean mirrorZ = hash2(99, 13, seed) > 0.5;
        List<Room> rooms = new ArrayList<>();
        List<Tunnel> tunnels = new ArrayList<>();
        List<Skylight> skylights = new ArrayList<>();
        List<RimstoneSpec> rimstoneSpecs = new ArrayList<>();
        List<Room> saltRooms = new ArrayList<>();
        EntryRamp entryRamp = null;

        // 1. Plan room graph per archetype
        if (archetype == Archetype.SUN_CASCADE_SYSTEM) {
            Room r0 = new Room("sinkhole", 11 + jx(1, 1, seed), mapZ(15 + jz(1, 2, seed), mirrorZ), 7.2, 6.8, 7, 16);
            Room r1 = new Room("rimstone", 23 + jx(2, 1, seed), mapZ(16 + jz(2, 2, seed), mirrorZ), 7.5, 6.4, 4, 14);
            Room r2 = new Room("salt",     35 + jx(3, 1, seed), mapZ(14 + jz(3, 2, seed), mirrorZ), 6.8, 6.5, 3, 13);
            Room r3 = new Room("alcove",   24 + jx(4, 1, seed), mapZ(7 + jz(4, 1, seed), mirrorZ),  4.5, 4.2, 6, 14);
            rooms.add(r0); rooms.add(r1); rooms.add(r2); rooms.add(r3);
            tunnels.add(new Tunnel(r0, r1, 3.4, 5.5));
            tunnels.add(new Tunnel(r1, r2, 3.0, 5.0));
            tunnels.add(new Tunnel(r1, r3, 2.6, 4.5));
            skylights.add(new Skylight(r0.cx, r0.cz, 3.3, r0.floorY, true));
            skylights.add(new Skylight(r3.cx, r3.cz, 1.5, r3.floorY, false));
            rimstoneSpecs.add(new RimstoneSpec(r1.cx, r1.cz, r0.cx + 3, r2.cx - 4, r0.floorY, r2.floorY));
            saltRooms.add(r2);
        } else if (archetype == Archetype.TWIN_SINKHOLE_CROSSING) {
            Room r0 = new Room("sinkhole", 10 + jx(1, 1, seed), mapZ(15 + jz(1, 2, seed), mirrorZ), 7.0, 6.8, 7, 16);
            Room r1 = new Room("rimstone", 22 + jx(2, 1, seed), mapZ(16 + jz(2, 2, seed), mirrorZ), 7.2, 6.5, 4, 14);
            Room r2 = new Room("sinkhole", 35 + jx(3, 1, seed), mapZ(19 + jz(3, 1, seed), mirrorZ), 6.0, 5.8, 5, 16);
            Room r3 = new Room("salt",     29 + jx(4, 1, seed), mapZ(8 + jz(4, 1, seed), mirrorZ),  6.5, 5.5, 3, 13);
            rooms.add(r0); rooms.add(r1); rooms.add(r2); rooms.add(r3);
            tunnels.add(new Tunnel(r0, r1, 3.5, 5.5));
            tunnels.add(new Tunnel(r1, r2, 3.2, 5.2));
            tunnels.add(new Tunnel(r1, r3, 2.9, 5.0));
            skylights.add(new Skylight(r0.cx, r0.cz, 3.3, r0.floorY, true));
            skylights.add(new Skylight(r2.cx, r2.cz, 2.7, r2.floorY, true));
            rimstoneSpecs.add(new RimstoneSpec(r1.cx, r1.cz, r0.cx + 3, r1.cx + 5, r0.floorY, r1.floorY));
            saltRooms.add(r3);
        } else {
            Room r0 = new Room("rimstone", 16 + jx(1, 1, seed), mapZ(15 + jz(1, 2, seed), mirrorZ), 7.0, 6.2, 6, 14);
            Room r1 = new Room("sinkhole", 27 + jx(2, 1, seed), mapZ(16 + jz(2, 2, seed), mirrorZ), 7.4, 7.0, 5, 16);
            Room r2 = new Room("salt",     37 + jx(3, 1, seed), mapZ(12 + jz(3, 2, seed), mirrorZ), 6.5, 6.2, 3, 13);
            rooms.add(r0); rooms.add(r1); rooms.add(r2);
            tunnels.add(new Tunnel(r0, r1, 3.4, 5.5));
            tunnels.add(new Tunnel(r1, r2, 3.0, 5.0));
            skylights.add(new Skylight(r1.cx, r1.cz, 3.4, r1.floorY, true));
            rimstoneSpecs.add(new RimstoneSpec(r0.cx, r0.cz, r0.cx - 4, r1.cx - 4, r0.floorY + 2, r1.floorY));
            saltRooms.add(r2);
            entryRamp = new EntryRamp(3, r0.cz, r0.cx - 4, r0.cz, SURF_Y, r0.floorY + 2);
        }

        // 2. Fill bedrock & cavern shell volume
        for (int x = 0; x < SX; x++) {
            for (int z = 0; z < SZ; z++) {
                double minDist = 999.0;
                for (Room r : rooms) {
                    double d = Math.hypot((x - r.cx) / (r.rx + 3.2), (z - r.cz) / (r.rz + 3.2));
                    if (d < minDist) minDist = d;
                }
                if (entryRamp != null) {
                    double dx = entryRamp.x1 - entryRamp.x0;
                    double dz = entryRamp.z1 - entryRamp.z0;
                    double denom = Math.max(1.0, dx * dx + dz * dz);
                    double t = clamp(((x - entryRamp.x0) * dx + (z - entryRamp.z0) * dz) / denom, 0.0, 1.0);
                    double px = entryRamp.x0 + t * dx;
                    double pz = entryRamp.z0 + t * dz;
                    double d = Math.hypot(x - px, z - pz) / 5.5;
                    if (d < minDist) minDist = d;
                }
                if (minDist > 1.05) continue;

                for (int y = 0; y <= SURF_Y; y++) {
                    byte mat = TUFF;
                    if (y == SURF_Y) {
                        mat = fbm2(x * 0.16, z * 0.16, seed + 5) > 0.56 ? BEDROCK_PAVEMENT : STEPPE_GRIT;
                    } else if (y >= SURF_Y - 3) {
                        mat = ((x * 2 + z + y) % 5 == 0) ? ANDESITE : DRIPSTONE;
                    } else if (((x * 3 + y * 5 + z) % 7) == 0) {
                        mat = DRIPSTONE;
                    }
                    set(grid, carvedShell, x, y, z, mat);
                }
            }
        }

        // 3. Carve vaulted chambers & connecting tuff arch tunnels
        for (Room r : rooms) {
            int x0 = Math.max(2, (int) Math.floor(r.cx - r.rx - 2));
            int x1 = Math.min(SX - 3, (int) Math.ceil(r.cx + r.rx + 2));
            int z0 = Math.max(2, (int) Math.floor(r.cz - r.rz - 2));
            int z1 = Math.min(SZ - 3, (int) Math.ceil(r.cz + r.rz + 2));
            for (int x = x0; x <= x1; x++) {
                for (int z = z0; z <= z1; z++) {
                    double n = (fbm2(x * 0.22, z * 0.22, seed + 101) - 0.5) * 0.28;
                    double d = Math.hypot((x - r.cx) / r.rx, (z - r.cz) / r.rz) + n;
                    if (d >= 1.0) continue;
                    double dome = Math.sqrt(Math.max(0.0, 1.0 - d * d));
                    int hCeil = Math.min(SURF_Y - 2, jsRound(r.floorY + 2.6 + (r.ceilY - r.floorY - 2.2) * Math.pow(dome, 0.72)));
                    for (int y = r.floorY; y <= hCeil; y++) {
                        set(grid, carvedShell, x, y, z, AIR);
                    }
                    if ("salt".equals(r.kind)) {
                        set(grid, carvedShell, x, r.floorY - 1, z, ((x + z) % 3 == 0) ? PACKED_MUD : TUFF);
                    } else {
                        set(grid, carvedShell, x, r.floorY - 1, z, ((x + z) % 4 == 0) ? PACKED_MUD : TUFF);
                    }
                }
            }
        }

        for (Tunnel tun : tunnels) {
            int steps = 28;
            for (int s = 0; s <= steps; s++) {
                double f = s / (double) steps;
                double bend = Math.sin(f * Math.PI) * ((hash2(jsRound(tun.a.cx), jsRound(tun.b.cz), seed + 211) - 0.5) * 3.0);
                double dx = tun.b.cx - tun.a.cx, dz = tun.b.cz - tun.a.cz;
                double len = Math.hypot(dx, dz);
                if (len == 0) len = 1.0;
                double px = tun.a.cx + dx * f - (dz / len) * bend;
                double pz = tun.a.cz + dz * f + (dx / len) * bend;
                int fy = jsRound(tun.a.floorY + (tun.b.floorY - tun.a.floorY) * f);
                int rad = (int) Math.ceil(tun.w);
                for (int ox = -rad; ox <= rad; ox++) {
                    for (int oz = -rad; oz <= rad; oz++) {
                        double d = Math.hypot(ox, oz) / tun.w;
                        if (d >= 1.0) continue;
                        int arch = jsRound(tun.h * Math.sqrt(Math.max(0.0, 1.0 - d * d)));
                        int gx = jsRound(px + ox), gz = jsRound(pz + oz);
                        for (int y = fy; y <= Math.min(SURF_Y - 2, fy + Math.max(3, arch)); y++) {
                            set(grid, carvedShell, gx, y, gz, AIR);
                        }
                        if (get(grid, gx, fy - 1, gz) == AIR) {
                            set(grid, carvedShell, gx, fy - 1, gz, TUFF);
                        }
                    }
                }
            }
        }

        if (entryRamp != null) {
            int steps = 24;
            for (int s = 0; s <= steps; s++) {
                double f = s / (double) steps;
                int px = jsRound(entryRamp.x0 + (entryRamp.x1 - entryRamp.x0) * f);
                int pz = jsRound(entryRamp.z0 + (entryRamp.z1 - entryRamp.z0) * f);
                int fy = jsRound(entryRamp.yTop + (entryRamp.yBot - entryRamp.yTop) * f);
                for (int dz = -2; dz <= 2; dz++) {
                    double wFactor = 1.0 - Math.abs(dz) / 2.6;
                    int head = Math.max(3, jsRound(4.4 * wFactor));
                    for (int y = fy; y <= Math.min(SURF_Y + 3, fy + head); y++) {
                        set(grid, carvedShell, px, y, pz + dz, AIR);
                    }
                    set(grid, carvedShell, px, fy - 1, pz + dz, Math.abs(dz) <= 1 ? PACKED_MUD : TUFF);
                }
            }
            for (int dz = -3; dz <= 3; dz++) {
                for (int y = SURF_Y; y <= SURF_Y + 3; y++) {
                    if (Math.abs(dz) >= 2 || y >= SURF_Y + 3) {
                        set(grid, carvedShell, (int) entryRamp.x0 + 1, y, (int) entryRamp.z0 + dz, y >= SURF_Y + 2 ? ANDESITE : DRIPSTONE);
                        set(grid, carvedShell, (int) entryRamp.x0 + 2, y, (int) entryRamp.z0 + dz, DRIPSTONE);
                    }
                }
            }
        }

        // 4. Punch open Sun-Shaft Skylights + Walkable Spiral Terrace + Surface Granite Collar + Perched Fig
        Set<Long> skylightOpenMask = new HashSet<>();
        for (int si = 0; si < skylights.size(); si++) {
            Skylight sk = skylights.get(si);
            int rOuter = (int) Math.ceil(sk.r + 3);
            for (int ox = -rOuter; ox <= rOuter; ox++) {
                for (int oz = -rOuter; oz <= rOuter; oz++) {
                    int x = jsRound(sk.cx + ox), z = jsRound(sk.cz + oz);
                    double n = (fbm2(x * 0.31, z * 0.31, seed + 307 + si * 19) - 0.5) * 0.8;
                    double dist = Math.hypot(ox, oz) + n;
                    if (dist <= sk.r) {
                        for (int y = sk.floorY; y < SY; y++) set(grid, carvedShell, x, y, z, AIR);
                        skylightOpenMask.add(colKey(x, z));
                    } else if (sk.isMain && dist <= sk.r + 2.3) {
                        int rimH = dist < sk.r + 1.2
                                ? (hash2(x, z, seed + 401) > 0.38 ? 2 : 1)
                                : (hash2(x, z, seed + 409) > 0.55 ? 1 : 0);
                        for (int h = 1; h <= rimH; h++) {
                            set(grid, carvedShell, x, SURF_Y + h, z, h == 2 ? ANDESITE : DRIPSTONE);
                        }
                        if (rimH == 2 && hash2(x, z, seed + 419) > 0.65) {
                            set(grid, carvedShell, x, SURF_Y + 3, z, LICHEN_GOLD);
                        } else if (rimH == 0 && hash2(x, z, seed + 421) > 0.82) {
                            set(grid, carvedShell, x, SURF_Y + 1, z, KOPJE_BERRY_SHRUB);
                        }
                    }
                }
            }

            if (sk.isMain) {
                for (int ox = -5; ox <= 5; ox++) {
                    for (int oz = -5; oz <= 5; oz++) {
                        int x = jsRound(sk.cx + ox), z = jsRound(sk.cz + oz);
                        if (get(grid, x, sk.floorY, z) != AIR) continue;
                        double d = Math.hypot(ox, oz);
                        if (d < 1.95) {
                            set(grid, carvedShell, x, sk.floorY - 1, z, ROOTED_DIRT);
                            set(grid, carvedShell, x, sk.floorY, z, GROTTO_MOSS);
                            if (d > 0.6 && hash2(x, z, seed + 503) > 0.52) set(grid, carvedShell, x, sk.floorY, z, GROTTO_FERN);
                        } else if (d < 4.5) {
                            set(grid, carvedShell, x, sk.floorY - 2, z, WET_TRAVERTINE);
                            set(grid, carvedShell, x, sk.floorY - 1, z, WATER);
                        } else if (d < 5.4) {
                            set(grid, carvedShell, x, sk.floorY - 1, z, ((x + z) % 2 == 0) ? TRAVERTINE : CALCITE);
                        }
                    }
                }

                int drop = SURF_Y - sk.floorY;
                double startAng = hash2(si, 555, seed) * Math.PI * 2.0;
                double rampRad = sk.r + 1.3;
                int totalSteps = drop * 3;
                for (int st = 0; st <= totalSteps; st++) {
                    double frac = st / (double) totalSteps;
                    double ang = startAng + frac * Math.PI * 1.35;
                    int ry = jsRound(SURF_Y - frac * drop);
                    int rx = jsRound(sk.cx + Math.cos(ang) * rampRad);
                    int rz = jsRound(sk.cz + Math.sin(ang) * rampRad);
                    for (int dx = -1; dx <= 0; dx++) {
                        for (int dz = -1; dz <= 0; dz++) {
                            int gx = rx + dx, gz = rz + dz;
                            if (skylightOpenMask.contains(colKey(gx, gz)) && ry > sk.floorY + 1) continue;
                            set(grid, carvedShell, gx, ry - 1, gz, (ry > SURF_Y - 3) ? ANDESITE : DRIPSTONE);
                            for (int hy = 0; hy <= 3; hy++) {
                                if (ry + hy < SY) set(grid, carvedShell, gx, ry + hy, gz, AIR);
                            }
                        }
                    }
                }

                // The collar is open where the path comes up: a boulder two blocks high there shut some caverns for good
                int hx = jsRound(sk.cx + Math.cos(startAng) * rampRad), hz = jsRound(sk.cz + Math.sin(startAng) * rampRad);
                for (int dx = -2; dx <= 1; dx++) {
                    for (int dz = -2; dz <= 1; dz++) {
                        for (int y = SURF_Y + 1; y <= SURF_Y + 3; y++) set(grid, carvedShell, hx + dx, y, hz + dz, AIR);
                    }
                }

                double figAng = startAng + Math.PI;
                int fx = jsRound(sk.cx + Math.cos(figAng) * (sk.r + 1.2));
                int fz = jsRound(sk.cz + Math.sin(figAng) * (sk.r + 1.2));
                int fy = SURF_Y + 2;
                if (inB(fx, fy + 4, fz)) {
                    set(grid, carvedShell, fx, SURF_Y + 1, fz, DRIPSTONE);
                    set(grid, carvedShell, fx, fy, fz, FIG_BARK);
                    set(grid, carvedShell, fx, fy + 1, fz, FIG_BARK);
                    for (int dx = -2; dx <= 2; dx++) {
                        for (int dz = -2; dz <= 2; dz++) {
                            if (Math.abs(dx) + Math.abs(dz) <= 3 && !skylightOpenMask.contains(colKey(fx + dx, fz + dz))) {
                                set(grid, carvedShell, fx + dx, fy + 2, fz + dz, FIG_LEAF_SHADE);
                            }
                            if (Math.abs(dx) + Math.abs(dz) <= 2 && !skylightOpenMask.contains(colKey(fx + dx, fz + dz))) {
                                set(grid, carvedShell, fx + dx, fy + 3, fz + dz, FIG_LEAF_SUN);
                            }
                        }
                    }
                }
            }

            // Hanging Rock Fig Cave Roots & Travertine Seep Curtains
            double rootRingR = sk.r + 0.85;
            int rootSlots = sk.isMain ? 10 : 4;
            for (int k = 0; k < rootSlots; k++) {
                double ang = (k / (double) rootSlots) * Math.PI * 2.0 + hash2(k, si, seed + 601) * 0.4;
                int rx = jsRound(sk.cx + Math.cos(ang) * rootRingR);
                int rz = jsRound(sk.cz + Math.sin(ang) * rootRingR);
                int ceilY = -1;
                for (int y = SURF_Y - 1; y >= sk.floorY + 3; y--) {
                    if (isSolidBlock(get(grid, rx, y, rz)) && get(grid, rx, y - 1, rz) == AIR) {
                        ceilY = y;
                        break;
                    }
                }
                if (ceilY < 0) continue;
                boolean isRoot = (k % 3 != 2);
                int maxLen = isRoot ? (4 + (int) Math.floor(hash2(rx, rz, seed + 613) * 4))
                        : (1 + (int) Math.floor(hash2(rx, rz, seed + 619) * 2));
                int actualLen = 0;
                for (int i = 1; i <= maxLen; i++) {
                    if (get(grid, rx, ceilY - i, rz) != AIR) break;
                    if (ceilY - i <= sk.floorY + 1) break;
                    actualLen = i;
                }
                if (actualLen == 0) continue;
                for (int i = 1; i <= actualLen; i++) {
                    byte b;
                    if (isRoot) b = (i == 1) ? CAVE_ROOT_TOP : (i == actualLen ? CAVE_ROOT_TIP : CAVE_ROOT_MID);
                    else b = (i == actualLen) ? SEEP_CURTAIN_TIP : SEEP_CURTAIN_BODY;
                    set(grid, carvedShell, rx, ceilY - i, rz, b);
                }
            }
        }

        // 5. Stepped Calcite & Travertine Rimstone Pools + Seep-Cress
        for (RimstoneSpec rs : rimstoneSpecs) {
            int tiers = Math.max(3, Math.min(4, rs.topY - rs.botY + 1));
            for (int t = 0; t < tiers; t++) {
                double f = t / (double) Math.max(1, tiers - 1);
                int tcx = jsRound(rs.startX + (rs.endX - rs.startX) * f);
                int tcz = jsRound(rs.cz + Math.sin(f * Math.PI) * 1.4);
                int ty = rs.topY - t;
                double rad = 3.2 - t * 0.15;

                for (int ox = -4; ox <= 4; ox++) {
                    for (int oz = -4; oz <= 4; oz++) {
                        int x = tcx + ox, z = tcz + oz;
                        double d = Math.hypot(ox, oz);
                        if (d > rad + 1.1) continue;
                        if (get(grid, x, ty + 2, z) != AIR && get(grid, x, ty + 1, z) != AIR) continue;

                        if (d < rad - 0.55) {
                            set(grid, carvedShell, x, ty - 1, z, WET_TRAVERTINE);
                            set(grid, carvedShell, x, ty, z, WATER);
                            for (int hy = 1; hy <= 3; hy++) {
                                byte cur = get(grid, x, ty + hy, z);
                                if (cur == WATER || cur == TRAVERTINE || cur == TRAVERTINE_SLAB) {
                                    set(grid, carvedShell, x, ty + hy, z, AIR);
                                }
                            }
                        } else if (d <= rad + 0.55) {
                            if (get(grid, x, ty, z) != WATER) {
                                set(grid, carvedShell, x, ty - 1, z, TRAVERTINE);
                                byte rim = ((x + z) % 3 == 0) ? CALCITE : (((x + z) % 2 == 0) ? TRAVERTINE_SLAB : TRAVERTINE);
                                set(grid, carvedShell, x, ty, z, rim);
                                if (rim == TRAVERTINE && get(grid, x, ty + 1, z) == AIR && hash2(x, z, seed + 709) > 0.72) {
                                    set(grid, carvedShell, x, ty + 1, z, SEEP_CRESS);
                                }
                            }
                        }
                    }
                }
            }
        }

        steps(grid, carvedShell);

        // 6. Kitum-Style Salt-Lick Galleries (Salt Veins, Pillars, Stumps, Crusts & Cave Art)
        List<SaltPillar> saltPillars = new ArrayList<>();
        List<Mural> murals = new ArrayList<>();
        int[][] pillarOffsets = {{-2, -2, 0}, {2, -1, 0}, {1, 2, 0}, {-1, 2, 1}};
        byte[] muralMotifs = {ROCK_ART_ELAND, ROCK_ART_ELEPHANT, ROCK_ART_GIRAFFE};

        for (int sri = 0; sri < saltRooms.size(); sri++) {
            Room sr = saltRooms.get(sri);
            for (int x = (int) Math.floor(sr.cx - sr.rx - 2); x <= (int) Math.ceil(sr.cx + sr.rx + 2); x++) {
                for (int z = (int) Math.floor(sr.cz - sr.rz - 2); z <= (int) Math.ceil(sr.cz + sr.rz + 2); z++) {
                    for (int y = sr.floorY; y <= sr.ceilY; y++) {
                        if (get(grid, x, y, z) != TUFF) continue;
                        boolean adjAir = get(grid, x + 1, y, z) == AIR || get(grid, x - 1, y, z) == AIR
                                || get(grid, x, y, z + 1) == AIR || get(grid, x, y, z - 1) == AIR;
                        if (adjAir && hash3(x, y, z, seed + 809) > 0.74) {
                            set(grid, carvedShell, x, y, z, SALT_VEIN);
                        }
                    }
                }
            }

            for (int[] po : pillarOffsets) {
                int px = jsRound(sr.cx + po[0]), pz = jsRound(sr.cz + po[1]);
                boolean stump = po[2] != 0;
                if (get(grid, px, sr.floorY, pz) != AIR || !isSolidBlock(get(grid, px, sr.floorY - 1, pz))) continue;
                if (stump) {
                    set(grid, carvedShell, px, sr.floorY, pz, SALT_PILLAR_STUMP);
                    saltPillars.add(new SaltPillar(px, sr.floorY, pz, 1, true));
                } else {
                    int ceilY = -1;
                    for (int y = sr.floorY + 3; y <= sr.ceilY + 1; y++) {
                        if (isSolidBlock(get(grid, px, y, pz))) { ceilY = y; break; }
                    }
                    if (ceilY < sr.floorY + 3) continue;
                    set(grid, carvedShell, px, sr.floorY, pz, SALT_PILLAR_BASE);
                    for (int y = sr.floorY + 1; y < ceilY - 1; y++) set(grid, carvedShell, px, y, pz, SALT_PILLAR_MID);
                    set(grid, carvedShell, px, ceilY - 1, pz, SALT_PILLAR_TOP);
                    saltPillars.add(new SaltPillar(px, sr.floorY, pz, ceilY - sr.floorY, false));
                }

                for (int dx = -1; dx <= 1; dx++) {
                    for (int dz = -1; dz <= 1; dz++) {
                        if (dx == 0 && dz == 0) continue;
                        int cx = px + dx, cz = pz + dz;
                        if (get(grid, cx, sr.floorY, cz) == AIR && isSolidBlock(get(grid, cx, sr.floorY - 1, cz))
                                && hash2(cx, cz, seed + 823) > 0.42) {
                            double r = hash2(cx, cz, seed + 829);
                            set(grid, carvedShell, cx, sr.floorY, cz,
                                    r > 0.68 ? SALT_CRUST_CLUSTER : (r > 0.35 ? SALT_CRUST_THICK : SALT_CRUST_THIN));
                        }
                    }
                }
            }

            byte motif = muralMotifs[(int) Math.floor(hash2(sri, 881, seed) * muralMotifs.length)];
            boolean placedMural = false;
            for (int z = Math.max(2, (int) Math.floor(sr.cz - sr.rz)); z <= (int) Math.floor(sr.cz - 2) && !placedMural; z++) {
                int mx = jsRound(sr.cx);
                int my = sr.floorY + 2;
                if (get(grid, mx, my, z) == AIR && isSolidBlock(get(grid, mx, my, z - 1))) {
                    set(grid, carvedShell, mx, my, z, motif);
                    murals.add(new Mural(mx, my, z, motif));
                    placedMural = true;
                }
            }
        }

        // 7. Walkability BFS check
        int[] startNode = null;
        if (entryRamp != null) {
            startNode = new int[]{(int) entryRamp.x0, entryRamp.yTop, (int) entryRamp.z0};
        } else {
            Skylight sk0 = skylights.get(0);
            outer:
            for (int rad = (int) Math.ceil(sk0.r); rad <= (int) Math.ceil(sk0.r + 3); rad++) {
                for (int ox = -rad; ox <= rad; ox++) {
                    for (int oz = -rad; oz <= rad; oz++) {
                        int x = jsRound(sk0.cx + ox), z = jsRound(sk0.cz + oz);
                        for (int y = SURF_Y; y >= sk0.floorY; y--) {
                            if (isPassable(get(grid, x, y, z)) && isPassable(get(grid, x, y + 1, z)) && isStandable(get(grid, x, y - 1, z))) {
                                startNode = new int[]{x, y, z};
                                break outer;
                            }
                        }
                    }
                }
            }
        }

        boolean[] visited = new boolean[SX * SY * SZ];
        int reachable = 0;
        if (startNode != null) {
            ArrayDeque<int[]> q = new ArrayDeque<>();
            int sk = (startNode[1] * SZ + startNode[2]) * SX + startNode[0];
            visited[sk] = true;
            reachable = 1;
            q.add(startNode);
            int[][] dirs = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
            int[] dys = {1, 0, -1, -2};
            while (!q.isEmpty()) {
                int[] cur = q.poll();
                for (int[] dir : dirs) {
                    int nx = cur[0] + dir[0], nz = cur[2] + dir[1];
                    if (nx < 1 || nx >= SX - 1 || nz < 1 || nz >= SZ - 1) continue;
                    for (int dy : dys) {
                        int ny = cur[1] + dy;
                        if (ny < 1 || ny >= SY - 2) continue;
                        int k = (ny * SZ + nz) * SX + nx;
                        if (visited[k]) continue;
                        if (isPassable(get(grid, nx, ny, nz)) && isPassable(get(grid, nx, ny + 1, nz)) && isStandable(get(grid, nx, ny - 1, nz))) {
                            visited[k] = true;
                            reachable++;
                            q.add(new int[]{nx, ny, nz});
                            break;
                        }
                    }
                }
            }
        }

        int roomsReached = 0;
        for (Room r : rooms) {
            boolean hit = false;
            for (int ox = -3; ox <= 3 && !hit; ox++) {
                for (int oz = -3; oz <= 3 && !hit; oz++) {
                    for (int dy = -1; dy <= 3 && !hit; dy++) {
                        int x = jsRound(r.cx + ox), y = r.floorY + dy, z = jsRound(r.cz + oz);
                        if (inB(x, y, z) && visited[(y * SZ + z) * SX + x]) hit = true;
                    }
                }
            }
            if (hit) roomsReached++;
        }

        return new KopjeCavernShape(archetype, seed, grid, carvedShell, rooms, skylights, saltPillars, murals,
                skylightOpenMask, entryRamp, reachable, roomsReached);
    }

    /**
     * Whatever one walks down can be walked up again (review R21-15): a step of travertine wherever a ledge, a pool's rim or the
     * path stands two blocks over the floor beside it, one more under a step that itself ends two over the floor, two blocks high in
     * a narrow nook three deep; in a pool a stepping stone under the path, and here and there under a rim.
     */
    private static void steps(byte[] grid, byte[] carvedShell) {
        int[][] sides = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
        for (int y = SURF_Y - 3; y >= 2; y--) {
            for (int x = 1; x < SX - 1; x++) {
                for (int z = 1; z < SZ - 1; z++) {
                    byte here = get(grid, x, y, z);
                    if (here != AIR && here != WATER || get(grid, x, y + 1, z) != AIR || get(grid, x, y + 2, z) != AIR) continue;
                    boolean ledge = false, path = false;
                    int walls = 0;
                    for (int[] d : sides) {
                        byte b = get(grid, x + d[0], y + 1, z + d[1]);
                        if (isSolidBlock(get(grid, x + d[0], y, z + d[1]))) walls++;
                        if (isSolidBlock(b) && isPassable(get(grid, x + d[0], y + 2, z + d[1])) && isPassable(get(grid, x + d[0], y + 3, z + d[1]))) {
                            ledge = true;
                            path = path || b == DRIPSTONE || b == ANDESITE;
                        }
                    }
                    if (!ledge || here == WATER && !path && (x + z) % 3 != 0) continue;
                    boolean nook = walls >= 3 && get(grid, x, y - 1, z) == AIR && isSolidBlock(get(grid, x, y - 2, z));
                    if (nook) set(grid, carvedShell, x, y - 1, z, TRAVERTINE);
                    if (nook || isSolidBlock(get(grid, x, y - 1, z))) set(grid, carvedShell, x, y, z, TRAVERTINE);
                }
            }
        }
    }

    private static int jx(int k, int amp, int seed) {
        return jsRound((hash2(k, 11, seed) - 0.5) * 2.0 * amp);
    }

    private static int jz(int k, int amp, int seed) {
        return jsRound((hash2(k, 37, seed) - 0.5) * 2.0 * amp);
    }

    private static double mapZ(double z, boolean mirrorZ) {
        return mirrorZ ? (SZ - 1 - z) : z;
    }

    private static boolean inB(int x, int y, int z) {
        return x >= 0 && x < SX && y >= 0 && y < SY && z >= 0 && z < SZ;
    }

    private static byte get(byte[] grid, int x, int y, int z) {
        return inB(x, y, z) ? grid[(y * SZ + z) * SX + x] : AIR;
    }

    private static void set(byte[] grid, byte[] carvedShell, int x, int y, int z, byte v) {
        if (!inB(x, y, z)) return;
        int i = (y * SZ + z) * SX + x;
        grid[i] = v;
        carvedShell[i] = 1;
    }
}
