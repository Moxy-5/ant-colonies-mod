package com.antcolonies.savanna.client.dust;

import java.util.ArrayDeque;

import org.jetbrains.annotations.Nullable;

import it.unimi.dsi.fastutil.longs.LongArrayList;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;

/**
 * Unified cave skylight aperture detector and zero-clip air-carved volumetric light mesh builder.
 *
 * <p>Replaces isolated 1-block column detection with a bounded perimeter-enclosure skylight finder that handles everything
 * from 1×1 Kopje grotto cracks to 4–7 block Kopje cavern sinkhole domes and natural Overworld cave skylights, while rejecting
 * open plains, overhangs, tree canopies, and cave mouths.
 *
 * <p>For each skylight aperture, {@link #carve} constructs a smooth multi-ring volumetric shaft (inner core + wide spreading
 * outer halo + terrain-hugging floor/water light pool) where every spine point and radial vertex is ray-clamped against real
 * open air blocks with a safety margin, guaranteeing zero block clipping even while gently tilting with the sun or moon.
 */
public final class CaveBeamVolume {
    /** Radial slices around the shaft perimeter. */
    public static final int SEGS = 16;
    /** Maximum open-sky columns belonging to one cave skylight aperture (handles up to ~7×7 sinkhole domes; rejects open plains/ravines). */
    public static final int MAX_APERTURE = 48;
    /** Maximum horizontal BFS reach from the seed column when grouping an aperture. */
    private static final int MAX_REACH = 5;
    /** Minimum vertical clearance (blocks) between floor and cave ceiling lip for a light shaft. */
    private static final double MIN_DROP = 2.0;
    /** Maximum vertical height of a carved shaft (blocks). */
    private static final double MAX_SHAFT_HEIGHT = 28.0;
    /** Maximum distance upward to look for a cave ceiling above shaded air. */
    private static final int MAX_ROOF_SCAN = 26;
    /** Clearance margin kept away from every solid block face/corner so geometry never clips stone. */
    public static final double WALL_MARGIN = 0.08;
    /** Vertical spacing between rings (blocks). */
    private static final double RING_STEP = 0.65;
    /** Minimum and maximum vertical rings per shaft. */
    private static final int MIN_RINGS = 6, MAX_RINGS = 32;

    private static final int[][] CARDINAL = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
    public static final double[] COS = new double[SEGS];
    public static final double[] SIN = new double[SEGS];

    static {
        for (int i = 0; i < SEGS; i++) {
            double a = i * (Math.PI * 2.0 / SEGS);
            COS[i] = Math.cos(a);
            SIN[i] = Math.sin(a);
        }
    }

    private CaveBeamVolume() {
    }

    /** Minimal world view so detection and air-carving can be verified identically in offline unit tests and live Minecraft worlds. */
    public interface World {
        /** True if light passes freely through (x, y, z): no collision shape, not solid render, no fluid. */
        boolean open(int x, int y, int z);

        /** True if (x, y, z) is natural cave/kopje rock or earthen ceiling material (never air, leaves, logs, or wooden roofs). */
        boolean caveRoof(int x, int y, int z);

        /** True if (x, y, z) is water. */
        boolean water(int x, int y, int z);

        /** Highest solid-or-water block Y (ignoring leaves/non-colliding plants) in column (x, z), or {@link Integer#MIN_VALUE} if unloaded. */
        int surfaceY(int x, int z);

        /** Exact top Y of the floor or water block at (x, y, z) (e.g. y + 0.88 for water, y + 1.0 for full block, slab top for slab). */
        double surfaceTop(int x, int y, int z);

        /** True if (x, z) has open sky from {@code y} upward (no solid blocks and no tree leaves blocking direct sunlight). */
        boolean skyOpenAbove(int x, int y, int z);

        int minY();

        int maxY();
    }

    /** A unified cave skylight opening discovered in the world. */
    public static final class Aperture {
        /** Canonical deduplication key (minimum column packed via BlockPos.asLong(x, 0, z)). */
        public final long key;
        /** Aperture horizontal center in world coordinates. */
        public final double cx, cz;
        /** Average and lowest floor/water Y directly beneath the opening. */
        public final double avgFloorY, minFloorY;
        /** Where the ceiling throat opens out into the cave chamber, and the upper rim of the rock throat. */
        public final double throatBottom, throatTop;
        /** Number of open-sky columns in this skylight. */
        public final int area;
        /** Per-angle base radius of the open skylight aperture around (cx, cz). */
        public final double[] baseRadius;
        /** Average base radius across all angles. */
        public final double avgRadius;
        /** Deterministic seed from canonical key for shimmer & mote phases. */
        public final int seed;
        /** Columns belonging to this aperture (packed BlockPos.asLong(x, 0, z)). */
        public final long[] columns;

        Aperture(long key, double cx, double cz, double avgFloorY, double minFloorY, double throatBottom, double throatTop,
                int area, double[] baseRadius, double avgRadius, long[] columns) {
            this.key = key;
            this.cx = cx;
            this.cz = cz;
            this.avgFloorY = avgFloorY;
            this.minFloorY = minFloorY;
            this.throatBottom = throatBottom;
            this.throatTop = throatTop;
            this.area = area;
            this.baseRadius = baseRadius;
            this.avgRadius = avgRadius;
            this.columns = columns;
            int kx = BlockPos.getX(key), kz = BlockPos.getZ(key);
            this.seed = Math.floorMod(kx * 31 + kz * 17, 197);
        }

        /** Whether this aperture contains block column (x, z). */
        public boolean contains(int x, int z) {
            long k = BlockPos.asLong(x, 0, z);
            for (long c : columns) {
                if (c == k) {
                    return true;
                }
            }
            return false;
        }
    }

    /**
     * Air-carved volumetric light mesh for one skylight at a specific sun/moon tilt.
     * Rebuilt only when nearby blocks change or when sun/moon tilt shifts meaningfully.
     */
    public static final class Carved {
        public final Aperture aperture;
        public final double tiltX, tiltZ;
        public final int rings;
        public final double topY, botY;
        /** Spine center (sx[r], sy[r], sz[r]) for each vertical ring r = 0..rings-1 (top to bottom). */
        public final double[] sy, sx, sz;
        /**
         * Per-ring, per-angle [r * SEGS + i] world coordinates and fade factors for Outer Halo and Inner Core. The places are
         * doubles, the eye taken from them before they are drawn: as floats they trembled far from the world's middle (R21-68).
         */
        public final double[] haloX, haloZ, coreX, coreZ;
        public final float[] haloFade, haloWall, coreFade, coreWall;
        /** Per-ring, per-angle outward horizontal normal (nx, nz) and vertical fade (top + floor conformation). */
        public final float[] normX, normZ;
        /** Maximum safe air radius [r * SEGS + i] (for clamping drifting motes strictly inside air). */
        public final float[] airRadius;
        /** Floor / water light pool center and 2 concentric rings (mid & outer) for terrain-hugging glow. */
        public final double poolCx, poolCy, poolCz;
        public final boolean poolWater;
        public final double[] poolMidX, poolMidY, poolMidZ, poolOutX, poolOutY, poolOutZ;
        public final float[] poolMidAlpha;
        /** Tight world-space AABB for frustum culling. */
        public final double minX, minY, minZ, maxX, maxY, maxZ;

        Carved(Aperture aperture, double tiltX, double tiltZ, int rings, double topY, double botY,
                double[] sy, double[] sx, double[] sz,
                double[] haloX, double[] haloZ, float[] haloFade, float[] haloWall,
                double[] coreX, double[] coreZ, float[] coreFade, float[] coreWall,
                float[] normX, float[] normZ, float[] airRadius,
                double poolCx, double poolCy, double poolCz, boolean poolWater,
                double[] poolMidX, double[] poolMidY, double[] poolMidZ, float[] poolMidAlpha,
                double[] poolOutX, double[] poolOutY, double[] poolOutZ,
                double minX, double minY, double minZ, double maxX, double maxY, double maxZ) {
            this.aperture = aperture;
            this.tiltX = tiltX;
            this.tiltZ = tiltZ;
            this.rings = rings;
            this.topY = topY;
            this.botY = botY;
            this.sy = sy;
            this.sx = sx;
            this.sz = sz;
            this.haloX = haloX;
            this.haloZ = haloZ;
            this.haloFade = haloFade;
            this.haloWall = haloWall;
            this.coreX = coreX;
            this.coreZ = coreZ;
            this.coreFade = coreFade;
            this.coreWall = coreWall;
            this.normX = normX;
            this.normZ = normZ;
            this.airRadius = airRadius;
            this.poolCx = poolCx;
            this.poolCy = poolCy;
            this.poolCz = poolCz;
            this.poolWater = poolWater;
            this.poolMidX = poolMidX;
            this.poolMidY = poolMidY;
            this.poolMidZ = poolMidZ;
            this.poolMidAlpha = poolMidAlpha;
            this.poolOutX = poolOutX;
            this.poolOutY = poolOutY;
            this.poolOutZ = poolOutZ;
            this.minX = minX;
            this.minY = minY;
            this.minZ = minZ;
            this.maxX = maxX;
            this.maxY = maxY;
            this.maxZ = maxZ;
        }

        /**
         * Samples a safe, strictly air-clamped world position for a drifting dust mote at normalized height {@code vFrac} (0=top..1=bottom),
         * angle {@code angleRad}, and radial fraction {@code rFrac} (0..0.84). Returns core proximity (0..1) for brightness boost.
         */
        public float sampleMote(double vFrac, double angleRad, double rFrac, double[] outXYZ) {
            double rf = Math.max(0.0, Math.min(rings - 1.0001, vFrac * (rings - 1)));
            int r0 = (int) rf;
            int r1 = Math.min(rings - 1, r0 + 1);
            double rt = rf - r0;

            double cx = Mth.lerp(rt, sx[r0], sx[r1]);
            double cy = Mth.lerp(rt, sy[r0], sy[r1]);
            double cz = Mth.lerp(rt, sz[r0], sz[r1]);

            double normAng = angleRad - Math.floor(angleRad / (Math.PI * 2.0)) * (Math.PI * 2.0);
            double af = normAng / (Math.PI * 2.0) * SEGS;
            int a0 = ((int) af) % SEGS;
            int a1 = (a0 + 1) % SEGS;
            double at = af - Math.floor(af);

            double rA = Mth.lerp(at, airRadius[r0 * SEGS + a0], airRadius[r0 * SEGS + a1]);
            double rB = Mth.lerp(at, airRadius[r1 * SEGS + a0], airRadius[r1 * SEGS + a1]);
            double safeR = Math.max(0.0, Math.min(rA, rB) - Sunbeam.MOTE_REACH);
            double dist = safeR * rFrac;

            outXYZ[0] = cx + Math.cos(angleRad) * dist;
            outXYZ[1] = cy;
            outXYZ[2] = cz + Math.sin(angleRad) * dist;

            // Motes glow brighter inside the core than out in the faint haze
            return (float) (1.0 - 0.52 * Sunbeam.smooth(0.35, 0.85, rFrac));
        }

        /**
         * Verification helper (for offline tests & {@code KopjeTests}): returns null if every ring vertex of both shells
         * lies strictly inside open air, or a descriptive failure string otherwise.
         */
        public @Nullable String verifyNoBlockClip(World world) {
            for (int r = 0; r < rings; r++) {
                int y = Mth.floor(sy[r]);
                for (int i = 0; i < SEGS; i++) {
                    int idx = r * SEGS + i;
                    if (!world.open(Mth.floor(haloX[idx]), y, Mth.floor(haloZ[idx]))) {
                        return String.format("halo vertex (%.2f, %.2f, %.2f) in block", haloX[idx], sy[r], haloZ[idx]);
                    }
                    if (!world.open(Mth.floor(coreX[idx]), y, Mth.floor(coreZ[idx]))) {
                        return String.format("core vertex (%.2f, %.2f, %.2f) in block", coreX[idx], sy[r], coreZ[idx]);
                    }
                }
            }
            return null;
        }
    }

    // ---------------------------------------------------------------- skylight detection

    /**
     * Checks whether block column {@code (seedX, seedZ)} belongs to an enclosed cave skylight opening (1×1 crack up to
     * ~7×7 cavern sinkhole), returning the unified {@link Aperture} or {@code null} if it is outdoors, under trees, or not enclosed.
     */
    public static @Nullable Aperture findAperture(World world, int seedX, int seedZ) {
        int seedFloor = world.surfaceY(seedX, seedZ);
        if (seedFloor == Integer.MIN_VALUE || seedFloor < world.minY() + 1 || seedFloor >= world.maxY() - 2) {
            return null;
        }
        if (!world.skyOpenAbove(seedX, seedFloor + 1, seedZ)) {
            return null;
        }
        // Fast O(1) open-plains rejection: a cave skylight MUST have higher cave roof/rock within MAX_REACH+1 in at least 3 of 4 cardinal rays
        int enclosedRays = 0;
        for (int[] d : CARDINAL) {
            for (int step = 1; step <= MAX_REACH + 1; step++) {
                int nx = seedX + d[0] * step, nz = seedZ + d[1] * step;
                int nf = world.surfaceY(nx, nz);
                if (nf == Integer.MIN_VALUE) {
                    return null;
                }
                if (nf >= seedFloor + 2) {
                    enclosedRays++;
                    break;
                }
            }
        }
        if (enclosedRays < 3) {
            return null;
        }

        // Bounded flood-fill across connected sky-open floor columns
        LongOpenHashSet visited = new LongOpenHashSet(64);
        LongArrayList cells = new LongArrayList(32);
        ArrayDeque<long[]> queue = new ArrayDeque<>();
        long seedKey = BlockPos.asLong(seedX, 0, seedZ);
        visited.add(seedKey);
        queue.add(new long[] {seedX, seedZ, seedFloor});

        double sumX = 0, sumZ = 0, sumFloor = 0;
        double minFloor = Double.POSITIVE_INFINITY;
        long canonicalKey = Long.MAX_VALUE;
        int minColX = Integer.MAX_VALUE, minColZ = Integer.MAX_VALUE;

        while (!queue.isEmpty()) {
            long[] cur = queue.poll();
            int cx = (int) cur[0], cz = (int) cur[1], cf = (int) cur[2];
            long ck = BlockPos.asLong(cx, 0, cz);
            cells.add(ck);
            if (cx < minColX || (cx == minColX && cz < minColZ)) {
                minColX = cx;
                minColZ = cz;
                canonicalKey = ck;
            }
            double top = world.surfaceTop(cx, cf, cz);
            sumX += cx + 0.5;
            sumZ += cz + 0.5;
            sumFloor += top;
            if (top < minFloor) {
                minFloor = top;
            }
            if (cells.size() > MAX_APERTURE) {
                return null; // Open plains, wide ravine, or cave mouth spilling outside
            }

            for (int[] d : CARDINAL) {
                int nx = cx + d[0], nz = cz + d[1];
                if (Math.abs(nx - seedX) > MAX_REACH || Math.abs(nz - seedZ) > MAX_REACH) {
                    // Check if sky-open floor actually spills past our search box
                    int nf = world.surfaceY(nx, nz);
                    if (nf != Integer.MIN_VALUE && Math.abs(nf - seedFloor) <= 4 && world.skyOpenAbove(nx, nf + 1, nz)) {
                        return null;
                    }
                    continue;
                }
                long nk = BlockPos.asLong(nx, 0, nz);
                if (visited.contains(nk)) {
                    continue;
                }
                int nf = world.surfaceY(nx, nz);
                if (nf == Integer.MIN_VALUE) {
                    return null;
                }
                // Connected sky-open floor cell at cave floor level (not climbing up onto the roof surface above!)
                if (nf <= seedFloor + 3 && nf >= seedFloor - 6 && world.skyOpenAbove(nx, nf + 1, nz)) {
                    visited.add(nk);
                    queue.add(new long[] {nx, nz, nf});
                }
            }
        }

        int area = cells.size();
        if (area == 0) {
            return null;
        }
        double avgFloor = sumFloor / area;
        int refFloorY = Mth.floor(avgFloor);

        // Inspect perimeter columns around the flooded skylight opening
        LongOpenHashSet borderSeen = new LongOpenHashSet(64);
        int totalBorder = 0, enclosedBorder = 0, roofedAirBorder = 0;
        double sumThroatBottom = 0;
        int throatSamples = 0;
        int maxRoofTop = Integer.MIN_VALUE;

        for (int i = 0; i < area; i++) {
            long cell = cells.getLong(i);
            int cx = BlockPos.getX(cell), cz = BlockPos.getZ(cell);
            int cf = world.surfaceY(cx, cz);
            for (int[] d : CARDINAL) {
                int bx = cx + d[0], bz = cz + d[1];
                long bk = BlockPos.asLong(bx, 0, bz);
                if (visited.contains(bk) || !borderSeen.add(bk)) {
                    continue;
                }
                totalBorder++;
                int bSurf = world.surfaceY(bx, bz);
                if (bSurf == Integer.MIN_VALUE) {
                    return null;
                }
                // Probe at cave interior height (cf + 1, or cf + 2 if a pool curb/step sits at cf + 1)
                int probeY = -1;
                for (int dy = 1; dy <= 3; dy++) {
                    if (world.open(bx, cf + dy, bz)) {
                        probeY = cf + dy;
                        break;
                    }
                }
                if (probeY >= 0) {
                    // Check if there is a natural cave roof over this adjacent air column
                    int roofUnderside = findCaveRoofAbove(world, bx, probeY, bz);
                    if (roofUnderside != Integer.MIN_VALUE) {
                        roofedAirBorder++;
                        enclosedBorder++;
                        sumThroatBottom += roofUnderside;
                        throatSamples++;
                        maxRoofTop = Math.max(maxRoofTop, bSurf + 1);
                        continue;
                    }
                }
                // Otherwise check if this border column is a solid cave wall rising above the skylight floor
                if (bSurf >= cf + 2 && hasCaveRockColumn(world, bx, cf + 1, bSurf, bz)) {
                    enclosedBorder++;
                    maxRoofTop = Math.max(maxRoofTop, bSurf + 1);
                }
            }
        }

        if (totalBorder == 0 || roofedAirBorder < 2 || throatSamples == 0) {
            return null;
        }
        double enclosedRatio = (double) enclosedBorder / totalBorder;
        if (area == 1) {
            // Single-block crack: require at least 3 roofed cave sides, or 2 roofed sides + 2 solid rock walls (4/4 enclosed)
            if (roofedAirBorder < 3 && enclosedBorder < 4) {
                return null;
            }
        } else {
            if (enclosedRatio < 0.68) {
                return null;
            }
        }

        double throatBottom = sumThroatBottom / throatSamples;
        if (throatBottom - avgFloor < MIN_DROP) {
            return null;
        }
        double throatTop = Math.max(throatBottom + 1.0, Math.min(throatBottom + 12.0, maxRoofTop));

        double cx = sumX / area;
        double cz = sumZ / area;

        // Measure per-angle base radius from the actual skylight cell footprint so elongated cracks stay elongated
        double[] baseR = new double[SEGS];
        double sumBaseR = 0;
        for (int a = 0; a < SEGS; a++) {
            double dx = COS[a], dz = SIN[a];
            double furthest = 0.44;
            for (int i = 0; i < area; i++) {
                long cell = cells.getLong(i);
                double px = BlockPos.getX(cell) + 0.5 - cx;
                double pz = BlockPos.getZ(cell) + 0.5 - cz;
                double proj = px * dx + pz * dz;
                double perp = Math.abs(px * (-dz) + pz * dx);
                // Distance from center to the far edge of this cell along (dx, dz)
                if (perp < 0.72) {
                    double cellReach = proj + 0.46 / Math.max(Math.abs(dx), Math.abs(dz));
                    if (cellReach > furthest) {
                        furthest = cellReach;
                    }
                }
            }
            // Cap slightly inside the real air opening so chimney shafts start cleanly inside rock walls
            baseR[a] = Math.min(4.2, Math.max(0.42, furthest * 0.94));
            sumBaseR += baseR[a];
        }

        // Verify that the centroid (cx, cz) at refFloorY+1 is actually open; if an L-shaped hole has a solid centroid, snap to nearest aperture cell
        if (!world.open(Mth.floor(cx), refFloorY + 1, Mth.floor(cz))) {
            double bestDist = Double.POSITIVE_INFINITY;
            for (int i = 0; i < area; i++) {
                long cell = cells.getLong(i);
                double px = BlockPos.getX(cell) + 0.5;
                double pz = BlockPos.getZ(cell) + 0.5;
                double d2 = (px - cx) * (px - cx) + (pz - cz) * (pz - cz);
                if (d2 < bestDist) {
                    bestDist = d2;
                    cx = px;
                    cz = pz;
                }
            }
        }

        return new Aperture(canonicalKey, cx, cz, avgFloor, minFloor, throatBottom, throatTop, area, baseR, sumBaseR / SEGS, cells.toLongArray());
    }

    /** Scans upward from open cave air at (x, y, z) for the underside Y of a natural cave roof block; returns MIN_VALUE if open sky or non-cave roof. */
    private static int findCaveRoofAbove(World world, int x, int y, int z) {
        int limit = Math.min(world.maxY() - 1, y + MAX_ROOF_SCAN);
        for (int u = y + 1; u <= limit; u++) {
            if (!world.open(x, u, z)) {
                return world.caveRoof(x, u, z) ? u : Integer.MIN_VALUE;
            }
        }
        return Integer.MIN_VALUE;
    }

    /** True if the solid column between y0 and y1 contains natural cave/kopje rock (rejects wooden walls/trees). */
    private static boolean hasCaveRockColumn(World world, int x, int y0, int y1, int z) {
        int hi = Math.min(world.maxY() - 1, Math.min(y0 + 14, y1));
        for (int y = y0; y <= hi; y++) {
            if (world.caveRoof(x, y, z)) {
                return true;
            }
        }
        return false;
    }

    // ---------------------------------------------------------------- air-carved spreading volume

    /**
     * Carves a smooth, spreading, zero-clip volumetric shaft + floor/water light pool for {@code aperture} at the given sun/moon tilt.
     */
    public static Carved carve(World world, Aperture aperture, double tiltX, double tiltZ) {
        // Start slightly inside the skylight throat so light visibly pours down out of the ceiling opening, never poking above the roof
        double topY = Math.min(aperture.throatTop - 0.14, aperture.throatBottom + 2.0);
        // Clamp topY downward if the aperture center is somehow blocked at topY
        while (topY > aperture.throatBottom - 0.5 && !isClearPoint(world, aperture.cx, topY, aperture.cz)) {
            topY -= 0.35;
        }
        double botY = Math.max(aperture.throatBottom - MAX_SHAFT_HEIGHT, aperture.minFloorY + 0.04);
        if (topY - botY < 1.2) {
            topY = botY + 1.2;
        }

        int rings = Mth.clamp((int) Math.ceil((topY - botY) / RING_STEP) + 1, MIN_RINGS, MAX_RINGS);
        double[] sy = new double[rings];
        double[] sx = new double[rings];
        double[] sz = new double[rings];

        // 1. Build air-clamped spine from topY down to botY
        double prevX = aperture.cx, prevZ = aperture.cz;
        int validRings = rings;
        for (int r = 0; r < rings; r++) {
            double frac = (double) r / (rings - 1);
            double y = Mth.lerp(frac, topY, botY);
            sy[r] = y;
            double drop = Math.max(0.0, aperture.throatBottom - y);
            double desiredX = aperture.cx + tiltX * drop;
            double desiredZ = aperture.cz + tiltZ * drop;

            // March smoothly from previous ring spine toward desiredX/desiredZ, stopping short of any solid wall
            double[] clamped = marchOpen(world, prevX, y, prevZ, desiredX, desiredZ, 0.18);
            if (!isClearPoint(world, clamped[0], y, clamped[1])) {
                // Spine hit the floor or a low ledge; end the shaft cleanly right above it
                if (r >= 2) {
                    validRings = r;
                    break;
                }
                clamped[0] = prevX;
                clamped[1] = prevZ;
            }
            sx[r] = clamped[0];
            sz[r] = clamped[1];
            prevX = clamped[0];
            prevZ = clamped[1];
        }
        rings = validRings;
        double actualBotY = sy[rings - 1];

        // 2. Carve radial Outer Halo and Inner Core rings with strict air-clamping & smooth terrain/wall transitions
        int total = rings * SEGS;
        double[] haloX = new double[total], haloZ = new double[total], coreX = new double[total], coreZ = new double[total];
        float[] haloFade = new float[total], haloWall = new float[total], coreFade = new float[total], coreWall = new float[total];
        float[] normX = new float[total], normZ = new float[total], airR = new float[total];

        double minX = Double.POSITIVE_INFINITY, minZ = Double.POSITIVE_INFINITY;
        double maxX = Double.NEGATIVE_INFINITY, maxZ = Double.NEGATIVE_INFINITY;
        double minY = actualBotY - 0.5, maxY = topY + 0.5;
        double span = Math.max(1.0, topY - actualBotY);

        for (int r = 0; r < rings; r++) {
            double y = sy[r];
            double vFrac = (topY - y) / span; // 0 at top -> 1 at bottom
            double drop = Math.max(0.0, aperture.throatBottom - y);

            // Smooth vertical envelope: pours smoothly out of ceiling throat, fades cleanly into floor glow
            double topRamp = Sunbeam.smooth(0.0, 0.18, vFrac);
            double botRamp = 1.0 - Sunbeam.smooth(0.76, 1.0, vFrac);
            // Gentle atmospheric depth attenuation (brighter near ceiling opening, softer deep in cave)
            double depthEase = 1.0 - 0.34 * vFrac;
            double ringVertCore = topRamp * botRamp * depthEase;
            // Halo grows softer near ceiling throat and blossoms wider inside the chamber
            double chamberOpen = Sunbeam.smooth(-0.4, 1.4, drop);
            double ringVertHalo = topRamp * (1.0 - Sunbeam.smooth(0.80, 1.0, vFrac)) * (0.45 + 0.55 * chamberOpen) * depthEase;

            double cx = sx[r], cz = sz[r];

            for (int i = 0; i < SEGS; i++) {
                int idx = r * SEGS + i;
                double dx = COS[i], dz = SIN[i];
                double rCoreTarget = Sunbeam.coreRadius(aperture.baseRadius[i], drop);
                double rHaloTarget = Sunbeam.haloRadius(aperture.baseRadius[i], drop);

                // Ray-march outward through open air with safety margin
                double maxAir = rayAirDistance(world, cx, y, cz, dx, dz, rHaloTarget);
                airR[idx] = (float) maxAir;

                double rH = Math.min(rHaloTarget, maxAir);
                double rC = Math.min(rCoreTarget, Math.min(maxAir * 0.94, rH));

                double hx = cx + dx * rH, hz = cz + dz * rH;
                double kx = cx + dx * rC, kz = cz + dz * rC;

                // Soften light where it grazes stone walls (no harsh intersection crease)
                float hWall = rH < rHaloTarget - 0.06 ? (float) (0.38 + 0.42 * (rH / Math.max(0.1, rHaloTarget))) : 1.0F;
                float cWall = rC < rCoreTarget - 0.06 ? (float) (0.48 + 0.38 * (rC / Math.max(0.1, rCoreTarget))) : 1.0F;

                // Smooth local floor proximity fade so spreading light melts gently onto raised steps/ledges/water
                double hAbove = distanceAboveFloor(world, hx, y, hz, 1.6);
                double cAbove = distanceAboveFloor(world, kx, y, kz, 1.6);
                double hFloorFade = Sunbeam.smooth(0.0, 1.25, hAbove);
                double cFloorFade = Sunbeam.smooth(0.0, 1.15, cAbove);

                haloX[idx] = hx;
                haloZ[idx] = hz;
                haloFade[idx] = (float) (ringVertHalo * hFloorFade);
                haloWall[idx] = hWall;

                coreX[idx] = kx;
                coreZ[idx] = kz;
                coreFade[idx] = (float) (ringVertCore * cFloorFade);
                coreWall[idx] = cWall;

                normX[idx] = (float) dx;
                normZ[idx] = (float) dz;

                if (hx < minX) minX = hx;
                if (hx > maxX) maxX = hx;
                if (hz < minZ) minZ = hz;
                if (hz > maxZ) maxZ = hz;
            }
        }

        // 3. Build terrain-hugging floor / water light pool beneath the bottom spine
        double botCx = sx[rings - 1], botCz = sz[rings - 1];
        double probeY = actualBotY + 0.45;
        double[] centerHit = findFloorBelow(world, botCx, probeY, botCz, 4.0);
        double poolCx = botCx, poolCy = centerHit[0] + 0.035, poolCz = botCz;
        boolean poolWater = centerHit[1] > 0.5;
        minY = Math.min(minY, poolCy - 0.5);

        double[] poolMidX = new double[SEGS], poolMidY = new double[SEGS], poolMidZ = new double[SEGS];
        double[] poolOutX = new double[SEGS], poolOutY = new double[SEGS], poolOutZ = new double[SEGS];
        float[] poolMidAlpha = new float[SEGS];
        int lastRing = rings - 1;
        for (int i = 0; i < SEGS; i++) {
            double dx = COS[i], dz = SIN[i];
            double basePoolR = Math.max(0.45, airR[lastRing * SEGS + i]);
            double airPoolR = rayAirDistance(world, botCx, probeY, botCz, dx, dz, basePoolR);
            double rOut = Math.max(0.25, airPoolR);
            double rMid = rOut * 0.48;

            double mx = botCx + dx * rMid, mz = botCz + dz * rMid;
            double ox = botCx + dx * rOut, oz = botCz + dz * rOut;
            double[] midHit = findFloorBelow(world, mx, probeY + 0.4, mz, 3.0);
            double[] outHit = findFloorBelow(world, ox, probeY + 0.4, oz, 3.0);
            double my = midHit[0] + 0.035;
            double oy = outHit[0] + 0.035;

            // Fade smoothly if the ground steps steeply away so the pool never drapes across a cliff drop
            double midJump = Math.abs(my - poolCy);
            double outJump = Math.abs(oy - my);
            if (midJump > 0.85) {
                my = poolCy;
            }
            if (outJump > 0.85) {
                oy = my;
            }

            poolMidX[i] = mx;
            poolMidY[i] = my;
            poolMidZ[i] = mz;
            poolMidAlpha[i] = (float) (1.0 - Sunbeam.smooth(0.35, 0.90, midJump));

            poolOutX[i] = ox;
            poolOutY[i] = oy;
            poolOutZ[i] = oz;
        }

        return new Carved(aperture, tiltX, tiltZ, rings, topY, actualBotY, sy, sx, sz,
                haloX, haloZ, haloFade, haloWall, coreX, coreZ, coreFade, coreWall,
                normX, normZ, airR,
                poolCx, poolCy, poolCz, poolWater,
                poolMidX, poolMidY, poolMidZ, poolMidAlpha, poolOutX, poolOutY, poolOutZ,
                minX - 0.5, minY, minZ - 0.5, maxX + 0.5, maxY, maxZ + 0.5);
    }

    /** True if (x, y, z) and a small horizontal clearance box lie strictly inside open air. */
    private static boolean isClearPoint(World world, double x, double y, double z) {
        int by = Mth.floor(y);
        if (!world.open(Mth.floor(x), by, Mth.floor(z))) {
            return false;
        }
        double m = WALL_MARGIN;
        return world.open(Mth.floor(x - m), by, Mth.floor(z))
                && world.open(Mth.floor(x + m), by, Mth.floor(z))
                && world.open(Mth.floor(x), by, Mth.floor(z - m))
                && world.open(Mth.floor(x), by, Mth.floor(z + m));
    }

    /** Marches horizontally from (x0, y, z0) toward (x1, y, z1), stopping safely before any solid block. */
    private static double[] marchOpen(World world, double x0, double y, double z0, double x1, double z1, double margin) {
        double dx = x1 - x0, dz = z1 - z0;
        double dist = Math.hypot(dx, dz);
        if (dist < 1e-4) {
            return new double[] {x0, z0};
        }
        int steps = Math.max(1, (int) Math.ceil(dist / 0.16));
        double lastX = x0, lastZ = z0;
        int by = Mth.floor(y);
        for (int s = 1; s <= steps; s++) {
            double t = (double) s / steps;
            double px = x0 + dx * t, pz = z0 + dz * t;
            if (!world.open(Mth.floor(px), by, Mth.floor(pz))
                    || !world.open(Mth.floor(px - margin), by, Mth.floor(pz))
                    || !world.open(Mth.floor(px + margin), by, Mth.floor(pz))
                    || !world.open(Mth.floor(px), by, Mth.floor(pz - margin))
                    || !world.open(Mth.floor(px), by, Mth.floor(pz + margin))) {
                break;
            }
            lastX = px;
            lastZ = pz;
        }
        return new double[] {lastX, lastZ};
    }

    /** Ray-marches outward from (cx, y, cz) along unit direction (dx, dz) up to {@code maxDist}, stopping safely short of any wall or corner. */
    private static double rayAirDistance(World world, double cx, double y, double cz, double dx, double dz, double maxDist) {
        if (maxDist <= 0.0) {
            return 0.0;
        }
        int steps = Math.max(1, (int) Math.ceil(maxDist / 0.12));
        double lastOpen = 0.0;
        for (int s = 1; s <= steps; s++) {
            double testD = maxDist * s / steps;
            if (!isClearPoint(world, cx + dx * testD, y, cz + dz * testD)) {
                return lastOpen;
            }
            lastOpen = testD;
        }
        return lastOpen;
    }

    /** Distance from y down to the nearest non-open floor/water surface directly underneath (x, z), capped at {@code maxCheck}. */
    private static double distanceAboveFloor(World world, double x, double y, double z, double maxCheck) {
        int bx = Mth.floor(x), bz = Mth.floor(z);
        int startY = Mth.floor(y);
        int endY = Math.max(world.minY(), Mth.floor(y - maxCheck));
        for (int yy = startY; yy >= endY; yy--) {
            if (!world.open(bx, yy, bz)) {
                double top = world.surfaceTop(bx, yy, bz);
                return Math.max(0.0, y - top);
            }
        }
        return maxCheck;
    }

    /** Traces downward from (x, startY, z) up to {@code maxDrop} to find floor/water surface Y and whether it is water (1.0 vs 0.0). */
    private static double[] findFloorBelow(World world, double x, double startY, double z, double maxDrop) {
        int bx = Mth.floor(x), bz = Mth.floor(z);
        int sy = Mth.floor(startY);
        int ey = Math.max(world.minY(), Mth.floor(startY - maxDrop));
        for (int yy = sy; yy >= ey; yy--) {
            if (!world.open(bx, yy, bz)) {
                return new double[] {world.surfaceTop(bx, yy, bz), world.water(bx, yy, bz) ? 1.0 : 0.0};
            }
        }
        return new double[] {startY - 0.45, 0.0};
    }
}
