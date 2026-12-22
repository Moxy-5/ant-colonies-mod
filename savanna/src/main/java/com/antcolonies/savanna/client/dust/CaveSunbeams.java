package com.antcolonies.savanna.client.dust;

import java.util.Random;

import org.joml.Quaternionf;
import org.joml.Vector3f;

import com.antcolonies.savanna.SavannaMod;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;

import it.unimi.dsi.fastutil.longs.Long2ObjectLinkedOpenHashMap;
import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Natural volumetric cave sunbeams and moonbeams for Kopje grottos, Kopje caverns, and all Overworld cave skylights.
 *
 * <p>Scans around the player on each client tick using {@link CaveBeamVolume} to group connected skylight columns into unified
 * apertures and carve zero-clip spreading volumes. Draws all visible beams in two batched additive passes (volumetric shafts +
 * terrain-hugging floor/water pools, then drifting dust motes) with view-angle Fresnel edge fade, zero particle alpha-cutoff,
 * camera walk-through dissolve, and smooth day/night/weather transitions.
 */
final class CaveSunbeams {
    private static final ResourceLocation MOTE_TEX = ResourceLocation.fromNamespaceAndPath(SavannaMod.MODID, "textures/particle/kopje_sunbeam_mote.png");

    /** Scan radius around the player (blocks), fade-out distance, and drop distance. */
    private static final double SCAN_FAR = 40.0, FADE_START = 30.0, FADE_END = 44.0, DROP_DIST = 48.0;
    /** Deterministic outward spiral sweep radius and columns checked per tick (guarantees 1×1 skylights within 12b are found in < 0.7s). */
    private static final int SWEEP_RADIUS = 22, SWEEP_PER_TICK = 36, FAR_PROBES = 10;
    private static final int[][] SPIRAL = buildSpiral(SWEEP_RADIUS);
    private static int sweepIdx;
    /** Active beams re-verified per tick (rebuilds when blocks change or sun/moon tilts). */
    private static final int RECHECK = 2;
    /** Maximum unified skylight apertures kept simultaneously. */
    private static final int MAX_BEAMS = 24;
    /** Fade-in and fade-out duration in ticks (1.5 seconds). */
    private static final int FADE_TICKS = 30;
    /** Minimum tilt change before re-carving a beam's air-clamped geometry (~every 5-8 seconds of real time). */
    private static final double TILT_REBUILD_EPS = 0.022;

    /** Additive layer opacity scales (tuned for 2-wall additive cylinders: lush glow without white washout). */
    private static final float HALO_SCALE = 0.24F;
    private static final float CORE_SCALE = 0.44F;
    private static final float BRAID_SCALE = 0.16F;
    private static final float POOL_ROCK_SCALE = 0.62F;
    private static final float POOL_WATER_SCALE = 0.84F;

    private static final LevelCaveWorld WORLD = new LevelCaveWorld();
    private static final Random RANDOM = new Random();
    private static final Long2ObjectLinkedOpenHashMap<Entry> BEAMS = new Long2ObjectLinkedOpenHashMap<>();

    private static final float[] RGBA = new float[4];
    private static final float[] MOTE_RGB = new float[3];
    private static final double[] TILT = new double[2];
    private static final double[] MOTE_STATE = new double[4];
    private static final double[] MOTE_POS = new double[3];
    private static final Vector3f CORNER = new Vector3f();

    private static final class Entry {
        CaveBeamVolume.Carved carved;
        int age;
        int dying = -1;

        Entry(CaveBeamVolume.Carved carved) {
            this.carved = carved;
        }

        float fade(float partial) {
            float in = Math.min(1.0F, (age + partial) / FADE_TICKS);
            float out = dying < 0 ? 1.0F : Math.max(0.0F, 1.0F - (dying + partial) / FADE_TICKS);
            return in * out;
        }
    }

    private CaveSunbeams() {
    }

    static void clear() {
        WORLD.begin(null); // (or the world left stays in memory)
        BEAMS.clear();
        sweepIdx = 0;
    }

    /** Precomputes integer (dx, dz) offsets sorted by distance from the player for fast outward spiral scanning. */
    private static int[][] buildSpiral(int radius) {
        int side = radius * 2 + 1;
        int[][] pts = new int[side * side][2];
        int k = 0;
        for (int dx = -radius; dx <= radius; dx++) {
            for (int dz = -radius; dz <= radius; dz++) {
                if (dx * dx + dz * dz <= radius * radius) {
                    pts[k][0] = dx;
                    pts[k][1] = dz;
                    k++;
                }
            }
        }
        int[][] out = java.util.Arrays.copyOf(pts, k);
        java.util.Arrays.sort(out, java.util.Comparator.comparingInt(p -> p[0] * p[0] + p[1] * p[1]));
        return out;
    }

    /** Ticked once per client tick from {@link DustClouds#onTick}. {@code wanted}: 1 All, 0.5 Decreased, 0 Minimal. */
    static void tick(ClientLevel level, Vec3 eye, double wanted) {
        if (wanted <= 0 || !level.dimensionType().hasSkyLight()) {
            for (Entry e : BEAMS.values()) {
                if (e.dying < 0) {
                    e.dying = 0;
                }
            }
            tickLifetimes();
            return;
        }

        WORLD.begin(level);
        Sunbeam.tilt(level.getDayTime(), level.getMoonBrightness(), TILT);
        double tiltX = TILT[0], tiltZ = TILT[1];

        // 1. Re-check oldest active entries (detect plugged holes, broken walls, tilt updates, or out-of-range)
        int checks = Math.min(RECHECK, BEAMS.size());
        for (int n = 0; n < checks; n++) {
            long key = BEAMS.firstLongKey();
            Entry e = BEAMS.removeFirst();
            if (e.dying >= 0) {
                BEAMS.putAndMoveToLast(key, e);
                continue;
            }
            CaveBeamVolume.Aperture ap = e.carved.aperture;
            double d2 = Mth.square(ap.cx - eye.x) + Mth.square(ap.cz - eye.z);
            if (d2 > DROP_DIST * DROP_DIST) {
                e.dying = 0;
                BEAMS.putAndMoveToLast(key, e);
                continue;
            }
            int kx = BlockPos.getX(key), kz = BlockPos.getZ(key);
            CaveBeamVolume.Aperture fresh = CaveBeamVolume.findAperture(WORLD, kx, kz);
            if (fresh == null) {
                // Also try centroid in case the minimum corner block changed while the skylight still exists
                fresh = CaveBeamVolume.findAperture(WORLD, Mth.floor(ap.cx), Mth.floor(ap.cz));
            }
            if (fresh == null || fresh.key != key) {
                e.dying = 0;
                BEAMS.putAndMoveToLast(key, e);
                if (fresh != null && !BEAMS.containsKey(fresh.key) && BEAMS.size() < MAX_BEAMS) {
                    BEAMS.putAndMoveToLast(fresh.key, new Entry(CaveBeamVolume.carve(WORLD, fresh, tiltX, tiltZ)));
                }
                continue;
            }
            boolean tiltChanged = Math.abs(e.carved.tiltX - tiltX) + Math.abs(e.carved.tiltZ - tiltZ) > TILT_REBUILD_EPS;
            boolean shapeChanged = fresh.area != ap.area || Math.abs(fresh.avgFloorY - ap.avgFloorY) > 0.1
                    || Math.abs(fresh.throatBottom - ap.throatBottom) > 0.1;
            if (tiltChanged || shapeChanged || e.age % 60 == 0) {
                e.carved = CaveBeamVolume.carve(WORLD, fresh, tiltX, tiltZ);
            }
            BEAMS.putAndMoveToLast(key, e);
        }

        // 2. Scan nearby columns: deterministic outward spiral (finds 1x1 grotto cracks in < 0.7s) + wide random probes out to 40b
        if (BEAMS.size() < MAX_BEAMS) {
            int px = Mth.floor(eye.x), pz = Mth.floor(eye.z);
            for (int n = 0; n < SWEEP_PER_TICK && BEAMS.size() < MAX_BEAMS; n++) {
                int[] off = SPIRAL[sweepIdx];
                sweepIdx = (sweepIdx + 1) % SPIRAL.length;
                probeColumn(px + off[0], pz + off[1], tiltX, tiltZ);
            }
            for (int n = 0; n < FAR_PROBES && BEAMS.size() < MAX_BEAMS; n++) {
                double r = SCAN_FAR * Math.sqrt(RANDOM.nextDouble());
                double a = RANDOM.nextDouble() * Math.PI * 2.0;
                probeColumn(Mth.floor(eye.x + r * Math.cos(a)), Mth.floor(eye.z + r * Math.sin(a)), tiltX, tiltZ);
            }
        }

        tickLifetimes();
    }

    private static void probeColumn(int x, int z, double tiltX, double tiltZ) {
        // Quick skip if column already belongs to an active skylight aperture
        for (Entry e : BEAMS.values()) {
            if (e.dying < 0 && e.carved.aperture.contains(x, z)) {
                return;
            }
        }
        CaveBeamVolume.Aperture ap = CaveBeamVolume.findAperture(WORLD, x, z);
        if (ap == null) {
            return;
        }
        Entry existing = BEAMS.get(ap.key);
        if (existing != null) {
            if (existing.dying >= 0) {
                existing.dying = -1;
                existing.carved = CaveBeamVolume.carve(WORLD, ap, tiltX, tiltZ);
            }
            return;
        }
        BEAMS.put(ap.key, new Entry(CaveBeamVolume.carve(WORLD, ap, tiltX, tiltZ)));
    }

    private static void tickLifetimes() {
        var it = BEAMS.values().iterator();
        while (it.hasNext()) {
            Entry e = it.next();
            e.age++;
            if (e.dying >= 0 && ++e.dying >= FADE_TICKS) {
                it.remove();
            }
        }
    }

    // ---------------------------------------------------------------- volumetric additive rendering

    /** Renders all visible cave sunbeams, moonbeams, floor/water pools, and drifting motes. Called in AFTER_PARTICLES. */
    static void render(ClientLevel level, Camera camera, Frustum frustum, float partialTick, double wanted) {
        if (BEAMS.isEmpty()) {
            return;
        }
        long dayTime = level.getDayTime();
        float moonBright = level.getMoonBrightness();
        double rain = level.getRainLevel(partialTick);
        double thunder = level.getThunderLevel(partialTick);

        Sunbeam.colour(dayTime, moonBright, rain, thunder, RGBA);
        float baseAlpha = RGBA[3];
        if (baseAlpha <= 0.002F) {
            return;
        }
        float cr = RGBA[0], cg = RGBA[1], cb = RGBA[2];
        double activeStr = Sunbeam.activeStrength(dayTime, moonBright, rain, thunder);
        Sunbeam.moteColour(dayTime, moonBright, MOTE_RGB);

        Vec3 eye = camera.getPosition();
        double ex = eye.x, ey = eye.y, ez = eye.z;
        double seconds = (level.getGameTime() + partialTick) / 20.0;
        float time = (float) seconds;

        // Pass 1: Volumetric Halo + Core + Braided Cavern Rays + Floor/Water Light Pools (one additive draw call)
        BufferBuilder shafts = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
        boolean anyShaft = false;

        for (Entry e : BEAMS.values()) {
            CaveBeamVolume.Carved c = e.carved;
            if (!frustum.isVisible(new AABB(c.minX, c.minY, c.minZ, c.maxX, c.maxY, c.maxZ))) {
                continue;
            }
            float lifeFade = e.fade(partialTick);
            if (lifeFade <= 0.004F) {
                continue;
            }
            double camDist = Math.hypot(c.aperture.cx - eye.x, c.aperture.cz - eye.z);
            float distFade = (float) (1.0 - Sunbeam.smooth(FADE_START, FADE_END, camDist));
            if (distFade <= 0.004F) {
                continue;
            }
            float masterAlpha = baseAlpha * lifeFade * distFade;
            float phase = c.aperture.seed * 0.37F;

            // Smooth camera walk-through dissolve so stepping into the shaft never shows popping polygon walls
            float camHaloFade = 1.0F, camCoreFade = 1.0F;
            if (eye.y >= c.botY - 1.5 && eye.y <= c.topY + 1.5) {
                double spineDist = spineHorizontalDistance(c, eye.x, eye.y, eye.z);
                double approxOuter = c.aperture.avgRadius + 1.6;
                double approxCore = c.aperture.avgRadius + 0.7;
                camHaloFade = (float) Sunbeam.smooth(0.25, approxOuter + 0.85, spineDist);
                camCoreFade = (float) Sunbeam.smooth(0.15, approxCore + 0.65, spineDist);
            }

            // 1a. Outer atmospheric scatter halo (wide soft spread into cave shadows)
            if (camHaloFade > 0.004F) {
                emitShell(shafts, c, c.haloX, c.haloZ, c.haloFade, c.haloWall,
                        cr, cg, cb, masterAlpha * HALO_SCALE * camHaloFade, 1.85F, false, phase, time, ex, ey, ez);
                anyShaft = true;
            }

            // 1b. Luminous inner core shaft (rich golden/silver light with gentle drifting god-ray streaks)
            if (camCoreFade > 0.004F) {
                emitShell(shafts, c, c.coreX, c.coreZ, c.coreFade, c.coreWall,
                        cr, cg, cb, masterAlpha * CORE_SCALE * camCoreFade, 1.45F, true, phase, time, ex, ey, ez);
                anyShaft = true;
            }

            // 1c. Wide cavern sinkhole domes (2x2+ or 4-7 block holes): subtle braided internal god-ray sub-shafts
            if (c.aperture.avgRadius > 0.85 && camCoreFade > 0.01F) {
                emitBraidedRays(shafts, c, cr, cg, cb, masterAlpha * BRAID_SCALE * camCoreFade, phase, time, ex, ey, ez);
            }

            // 1d. Terrain-hugging floor / water light pool (soft bloom where beam meets ground or seep pool)
            emitFloorPool(shafts, c, cr, cg, cb, masterAlpha, phase, time, ex, ey, ez);
            anyShaft = true;
        }

        if (anyShaft) {
            MeshData mesh = shafts.build();
            if (mesh != null) {
                RenderSystem.setShader(GameRenderer::getPositionColorShader);
                RenderSystem.enableDepthTest();
                RenderSystem.depthMask(false);
                RenderSystem.enableBlend();
                RenderSystem.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE);
                RenderSystem.disableCull();
                BufferUploader.drawWithShader(mesh);
                RenderSystem.enableCull();
                RenderSystem.defaultBlendFunc();
                RenderSystem.disableBlend();
                RenderSystem.depthMask(true);
            }
        }

        // Pass 2: Drifting Sun/Moon Dust Motes strictly inside the carved air volume
        if (wanted > 0 && activeStr > 0.01) {
            BufferBuilder motes = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
            boolean anyMote = false;
            Quaternionf facing = camera.rotation();
            float mr = MOTE_RGB[0], mg = MOTE_RGB[1], mb = MOTE_RGB[2];

            for (Entry e : BEAMS.values()) {
                CaveBeamVolume.Carved c = e.carved;
                if (!frustum.isVisible(new AABB(c.minX, c.minY, c.minZ, c.maxX, c.maxY, c.maxZ))) {
                    continue;
                }
                float lifeFade = e.fade(partialTick);
                double camDist = Math.hypot(c.aperture.cx - eye.x, c.aperture.cz - eye.z);
                float distFade = (float) (1.0 - Sunbeam.smooth(FADE_START * 0.85, FADE_END * 0.9, camDist));
                float moteBase = (float) (Sunbeam.MOTE_ALPHA * activeStr) * lifeFade * distFade;
                if (moteBase <= 0.01F) {
                    continue;
                }
                int count = Math.max(3, (int) Math.round(Sunbeam.motes(c.aperture.avgRadius, c.topY - c.botY) * wanted));
                for (int m = 0; m < count; m++) {
                    Sunbeam.volumeMote(m, c.aperture.seed, seconds, MOTE_STATE);
                    float coreBoost = c.sampleMote(MOTE_STATE[0], MOTE_STATE[1], MOTE_STATE[2], MOTE_POS);
                    float ma = moteBase * (float) MOTE_STATE[3] * coreBoost;
                    if (ma <= 0.012F) {
                        continue;
                    }
                    // Subtle mote size variation
                    float half = (float) (Sunbeam.MOTE_HALF * (0.78 + 0.42 * ((m * 37) % 10) / 10.0));
                    emitMote(motes, facing, (float) (MOTE_POS[0] - eye.x), (float) (MOTE_POS[1] - eye.y), (float) (MOTE_POS[2] - eye.z),
                            half, mr, mg, mb, ma);
                    anyMote = true;
                }
            }

            if (anyMote) {
                MeshData mesh = motes.build();
                if (mesh != null) {
                    RenderSystem.setShader(GameRenderer::getPositionTexColorShader);
                    RenderSystem.setShaderTexture(0, MOTE_TEX);
                    RenderSystem.enableDepthTest();
                    RenderSystem.depthMask(false);
                    RenderSystem.enableBlend();
                    RenderSystem.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE);
                    RenderSystem.disableCull();
                    BufferUploader.drawWithShader(mesh);
                    RenderSystem.enableCull();
                    RenderSystem.defaultBlendFunc();
                    RenderSystem.disableBlend();
                    RenderSystem.depthMask(true);
                }
            }
        }
    }

    /** Emits a smooth multi-ring volumetric tube with per-vertex Fresnel edge fade and optional drifting internal light streaks. */
    private static void emitShell(BufferBuilder out, CaveBeamVolume.Carved c,
            double[] rx, double[] rz, float[] vFade, float[] wallFade,
            float cr, float cg, float cb, float alphaScale, float fresnelPow, boolean streaks,
            float phase, float time, double ex, double ey, double ez) {
        int rings = c.rings;
        int segs = CaveBeamVolume.SEGS;
        // Precompute per-angle animated god-ray streak factor
        float[] streak = new float[segs];
        for (int i = 0; i < segs; i++) {
            if (streaks) {
                float a = (float) (i * (Math.PI * 2.0 / segs));
                streak[i] = 0.78F
                        + 0.14F * Mth.sin(a * 3.0F + phase + time * 0.24F)
                        + 0.08F * Mth.sin(a * 5.0F - phase * 1.6F - time * 0.17F);
            } else {
                streak[i] = 1.0F;
            }
        }

        for (int r = 0; r < rings - 1; r++) {
            float y0 = (float) (c.sy[r] - ey);
            float y1 = (float) (c.sy[r + 1] - ey);
            int row0 = r * segs;
            int row1 = (r + 1) * segs;

            for (int i = 0; i < segs; i++) {
                int j = (i + 1) % segs;
                int i0 = row0 + i, j0 = row0 + j;
                int i1 = row1 + i, j1 = row1 + j;

                float x00 = (float) (rx[i0] - ex), z00 = (float) (rz[i0] - ez);
                float x10 = (float) (rx[j0] - ex), z10 = (float) (rz[j0] - ez);
                float x11 = (float) (rx[j1] - ex), z11 = (float) (rz[j1] - ez);
                float x01 = (float) (rx[i1] - ex), z01 = (float) (rz[i1] - ez);

                float a00 = alphaScale * vFade[i0] * wallFade[i0] * streak[i] * fresnel(x00, y0, z00, c.normX[i0], c.normZ[i0], fresnelPow);
                float a10 = alphaScale * vFade[j0] * wallFade[j0] * streak[j] * fresnel(x10, y0, z10, c.normX[j0], c.normZ[j0], fresnelPow);
                float a11 = alphaScale * vFade[j1] * wallFade[j1] * streak[j] * fresnel(x11, y1, z11, c.normX[j1], c.normZ[j1], fresnelPow);
                float a01 = alphaScale * vFade[i1] * wallFade[i1] * streak[i] * fresnel(x01, y1, z01, c.normX[i1], c.normZ[i1], fresnelPow);

                if (a00 <= 0.001F && a10 <= 0.001F && a11 <= 0.001F && a01 <= 0.001F) {
                    continue;
                }
                out.addVertex(x00, y0, z00).setColor(cr, cg, cb, a00);
                out.addVertex(x10, y0, z10).setColor(cr, cg, cb, a10);
                out.addVertex(x11, y1, z11).setColor(cr, cg, cb, a11);
                out.addVertex(x01, y1, z01).setColor(cr, cg, cb, a01);
            }
        }
    }

    /**
     * For wide cavern skylights (sinkhole domes & multi-block openings), emits 2 subtle overlapping braided sub-shafts
     * strictly inside the carved core so light reads as layered dappled cathedral god-rays rather than a single hollow tube.
     */
    private static void emitBraidedRays(BufferBuilder out, CaveBeamVolume.Carved c,
            float cr, float cg, float cb, float alphaScale, float phase, float time, double ex, double ey, double ez) {
        int rings = c.rings;
        int segs = CaveBeamVolume.SEGS;
        for (int b = 0; b < 2; b++) {
            float ang = phase + b * 2.25F + 0.12F * Mth.sin(time * 0.18F + b * 1.9F);
            float offFrac = 0.28F;
            float subFrac = 0.56F;
            float oxDir = Mth.cos(ang), ozDir = Mth.sin(ang);
            float breath = 0.80F + 0.20F * Mth.sin(time * 0.31F + phase + b * 2.4F);
            float bScale = alphaScale * breath;

            for (int r = 0; r < rings - 1; r++) {
                float y0 = (float) (c.sy[r] - ey);
                float y1 = (float) (c.sy[r + 1] - ey);
                double cx0 = c.sx[r], cz0 = c.sz[r];
                double cx1 = c.sx[r + 1], cz1 = c.sz[r + 1];
                int row0 = r * segs, row1 = (r + 1) * segs;

                for (int i = 0; i < segs; i += 2) {
                    int j = (i + 2) % segs;
                    int i0 = row0 + i, j0 = row0 + j, i1 = row1 + i, j1 = row1 + j;

                    // Interpolate strictly inside the already air-clamped core vertices (guaranteed zero clip!)
                    float x00 = (float) (Mth.lerp(subFrac, cx0 + (c.coreX[i0] - cx0) * offFrac * oxDir, c.coreX[i0]) - ex);
                    float z00 = (float) (Mth.lerp(subFrac, cz0 + (c.coreZ[i0] - cz0) * offFrac * ozDir, c.coreZ[i0]) - ez);
                    float x10 = (float) (Mth.lerp(subFrac, cx0 + (c.coreX[j0] - cx0) * offFrac * oxDir, c.coreX[j0]) - ex);
                    float z10 = (float) (Mth.lerp(subFrac, cz0 + (c.coreZ[j0] - cz0) * offFrac * ozDir, c.coreZ[j0]) - ez);
                    float x11 = (float) (Mth.lerp(subFrac, cx1 + (c.coreX[j1] - cx1) * offFrac * oxDir, c.coreX[j1]) - ex);
                    float z11 = (float) (Mth.lerp(subFrac, cz1 + (c.coreZ[j1] - cz1) * offFrac * ozDir, c.coreZ[j1]) - ez);
                    float x01 = (float) (Mth.lerp(subFrac, cx1 + (c.coreX[i1] - cx1) * offFrac * oxDir, c.coreX[i1]) - ex);
                    float z01 = (float) (Mth.lerp(subFrac, cz1 + (c.coreZ[i1] - cz1) * offFrac * ozDir, c.coreZ[i1]) - ez);

                    float a00 = bScale * c.coreFade[i0] * fresnel(x00, y0, z00, c.normX[i0], c.normZ[i0], 1.7F);
                    float a10 = bScale * c.coreFade[j0] * fresnel(x10, y0, z10, c.normX[j0], c.normZ[j0], 1.7F);
                    float a11 = bScale * c.coreFade[j1] * fresnel(x11, y1, z11, c.normX[j1], c.normZ[j1], 1.7F);
                    float a01 = bScale * c.coreFade[i1] * fresnel(x01, y1, z01, c.normX[i1], c.normZ[i1], 1.7F);

                    if (a00 <= 0.001F && a10 <= 0.001F && a11 <= 0.001F && a01 <= 0.001F) {
                        continue;
                    }
                    out.addVertex(x00, y0, z00).setColor(cr, cg, cb, a00);
                    out.addVertex(x10, y0, z10).setColor(cr, cg, cb, a10);
                    out.addVertex(x11, y1, z11).setColor(cr, cg, cb, a11);
                    out.addVertex(x01, y1, z01).setColor(cr, cg, cb, a01);
                }
            }
        }
    }

    /** Emits a soft, terrain-hugging additive light bloom where the sunbeam meets the cave floor or seep pool. */
    private static void emitFloorPool(BufferBuilder out, CaveBeamVolume.Carved c,
            float cr, float cg, float cb, float masterAlpha, float phase, float time, double ex, double ey, double ez) {
        int segs = CaveBeamVolume.SEGS;
        float cx = (float) (c.poolCx - ex), cy = (float) (c.poolCy - ey), cz = (float) (c.poolCz - ez);
        float poolBase = masterAlpha * (c.poolWater ? POOL_WATER_SCALE : POOL_ROCK_SCALE);
        float centerShimmer = c.poolWater ? (0.88F + 0.12F * Mth.sin(time * 1.55F + phase)) : 1.0F;
        float aCenter = poolBase * centerShimmer;
        if (aCenter <= 0.002F) {
            return;
        }

        for (int i = 0; i < segs; i++) {
            int j = (i + 1) % segs;
            float shimmerI = c.poolWater ? (0.84F + 0.16F * Mth.sin(time * 1.35F + phase + i * 0.85F)) : 1.0F;
            float shimmerJ = c.poolWater ? (0.84F + 0.16F * Mth.sin(time * 1.35F + phase + j * 0.85F)) : 1.0F;

            float mxI = (float) (c.poolMidX[i] - ex), myI = (float) (c.poolMidY[i] - ey), mzI = (float) (c.poolMidZ[i] - ez);
            float mxJ = (float) (c.poolMidX[j] - ex), myJ = (float) (c.poolMidY[j] - ey), mzJ = (float) (c.poolMidZ[j] - ez);
            float oxI = (float) (c.poolOutX[i] - ex), oyI = (float) (c.poolOutY[i] - ey), ozI = (float) (c.poolOutZ[i] - ez);
            float oxJ = (float) (c.poolOutX[j] - ex), oyJ = (float) (c.poolOutY[j] - ey), ozJ = (float) (c.poolOutZ[j] - ez);

            float aMidI = poolBase * 0.42F * c.poolMidAlpha[i] * shimmerI;
            float aMidJ = poolBase * 0.42F * c.poolMidAlpha[j] * shimmerJ;

            // Inner wedge (degenerate-top quad from center -> mid ring)
            out.addVertex(cx, cy, cz).setColor(cr, cg, cb, aCenter);
            out.addVertex(cx, cy, cz).setColor(cr, cg, cb, aCenter);
            out.addVertex(mxJ, myJ, mzJ).setColor(cr, cg, cb, aMidJ);
            out.addVertex(mxI, myI, mzI).setColor(cr, cg, cb, aMidI);

            // Outer feathered ring (mid ring -> 0.0 at outer rim)
            out.addVertex(mxI, myI, mzI).setColor(cr, cg, cb, aMidI);
            out.addVertex(mxJ, myJ, mzJ).setColor(cr, cg, cb, aMidJ);
            out.addVertex(oxJ, oyJ, ozJ).setColor(cr, cg, cb, 0.0F);
            out.addVertex(oxI, oyI, ozI).setColor(cr, cg, cb, 0.0F);
        }
    }

    /** Camera-facing soft glowing dust mote quad. */
    private static void emitMote(BufferBuilder out, Quaternionf facing,
            float x, float y, float z, float half, float r, float g, float b, float a) {
        CORNER.set(-1, -1, 0).rotate(facing).mul(half).add(x, y, z);
        out.addVertex(CORNER.x, CORNER.y, CORNER.z).setUv(0, 1).setColor(r, g, b, a);
        CORNER.set(1, -1, 0).rotate(facing).mul(half).add(x, y, z);
        out.addVertex(CORNER.x, CORNER.y, CORNER.z).setUv(1, 1).setColor(r, g, b, a);
        CORNER.set(1, 1, 0).rotate(facing).mul(half).add(x, y, z);
        out.addVertex(CORNER.x, CORNER.y, CORNER.z).setUv(1, 0).setColor(r, g, b, a);
        CORNER.set(-1, 1, 0).rotate(facing).mul(half).add(x, y, z);
        out.addVertex(CORNER.x, CORNER.y, CORNER.z).setUv(0, 0).setColor(r, g, b, a);
    }

    /**
     * View-dependent Fresnel edge fade: 1.0 facing the camera, dissolving smoothly to 0.0 at grazing silhouette edges so
     * volumetric cylinders never show hard outlines from any viewing angle.
     */
    private static float fresnel(float relX, float relY, float relZ, float nx, float nz, float power) {
        // View vector from vertex to camera is (-relX, -relY, -relZ)
        float hLen = Mth.sqrt(relX * relX + relZ * relZ);
        float len3 = Mth.sqrt(relX * relX + relY * relY + relZ * relZ);
        if (hLen < 1e-4F || len3 < 1e-4F) {
            return 0.0F;
        }
        float hDot = Math.abs((nx * relX + nz * relZ) / hLen);
        float pitchEase = 0.55F + 0.45F * (hLen / len3);
        return (float) Math.pow(hDot, power) * pitchEase;
    }

    /** Horizontal distance from (ex, ey, ez) to the carved beam spine interpolated at height ey. */
    private static double spineHorizontalDistance(CaveBeamVolume.Carved c, double ex, double ey, double ez) {
        double best = Double.POSITIVE_INFINITY;
        for (int r = 0; r < c.rings - 1; r++) {
            double y0 = c.sy[r], y1 = c.sy[r + 1];
            if (ey <= y0 + 0.01 && ey >= y1 - 0.01) {
                double t = y0 == y1 ? 0 : (y0 - ey) / (y0 - y1);
                double sx = Mth.lerp(t, c.sx[r], c.sx[r + 1]);
                double sz = Mth.lerp(t, c.sz[r], c.sz[r + 1]);
                return Math.hypot(ex - sx, ez - sz);
            }
            double d = Math.hypot(ex - c.sx[r], ez - c.sz[r]);
            if (d < best) {
                best = d;
            }
        }
        return best;
    }
}
