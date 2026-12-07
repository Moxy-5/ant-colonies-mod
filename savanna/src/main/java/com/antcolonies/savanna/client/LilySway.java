package com.antcolonies.savanna.client;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

import org.joml.Vector3f;

import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.block.PlantPush;
import com.antcolonies.savanna.block.bush.PlantGuardBlock;
import com.antcolonies.savanna.block.lily.GrownLilyBlock;
import com.antcolonies.savanna.block.lily.LilyShape;
import com.antcolonies.savanna.block.lily.RiverLilyBlock;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.ModelBlockRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.ChunkRenderTypeSet;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.model.BakedModelWrapper;
import net.neoforged.neoforge.client.model.data.ModelData;
import net.neoforged.neoforge.client.model.data.ModelProperty;

/**
 * The savanna lilies sway (Neon's card part 3A, {@code docs/handoff/savanna_lilies.md}; the user, 2026-12-07, "Yes, build
 * them"): pushed aside when a player or a big animal goes through them and springing back, and moving in a light breeze,
 * near the camera only. The river lily is soft and whippy (up to {@link #RIVER_MOST} over, swinging three or four times
 * as it settles in about two seconds), the woody impala lily stiff (up to {@link #IMPALA_MOST}, a short shudder settling
 * in about a second and a quarter); a push puffs a little pollen from a river lily in flower and shakes petals from an
 * impala lily in flower.
 *
 * <p>How it is drawn: a lily is a block, drawn once into its chunk's mesh, and a block model cannot move. So the grown
 * lilies within {@link #NEAR} blocks of the camera are "live": their chunk mesh leaves them out (their model's
 * {@link Model}, asked by the chunk builder, hides them) and this draws each one every frame, its own model as the chunk
 * draws it (recorded once, {@link Mesh}) bent from its foot the way the reeds bend ({@link PlantPushClient.Bend}: a point
 * moves by the lean times the square of its share of the plant's height). Past {@link #FAR} blocks a lily goes back into
 * its chunk's mesh, still and costing nothing; going live and back each redraw its chunk section once. A live lily out of
 * the camera's sight is not drawn. The chunk builder
 * also tells this where the lilies are ({@link #KNOWN}), so no search is needed.
 *
 * <p>Who pushes is the reeds' rule ({@link PlantPush#pusher}: a player or an animal at least 0.6 wide). A box over a
 * lily's root or one of its guards leans it, a still body straight away from its middle, a moving one forward and out
 * of its way (never back while pushed), the more the deeper the box goes into its leaves (fully when it reaches the
 * lily's middle; {@link Lily#spread}): a buffalo walking over a river lily lays it right over, one brushing past an
 * impala lily's trunk leans it most of its way, an impala passing a block off only stirs its leaf tips. The spring is
 * the reeds' ({@link PlantPushClient.Sway}) with each lily's own pull and
 * damping. The breeze (my picks): a wave rolling across the land from the east-south-east, its gusts leaning a river lily
 * up to {@link #RIVER_BREEZE} and an impala lily {@link #IMPALA_BREEZE}, faded in and out over a second as a lily goes
 * live or back.
 */
@EventBusSubscriber(modid = SavannaMod.MODID, value = Dist.CLIENT)
public final class LilySway {
    /** How near the camera a lily goes live, and how far it goes back into its chunk (blocks; my picks, Neon's 16). */
    static final double NEAR = 16, FAR = 20;
    /** The most lilies live at once (the nearest come first as the camera nears them). */
    static final int MOST_LIVE = 48;
    /** The river lily's spring (per tick): swings about 3.6 times, under a twentieth in 44 ticks (2.2 s; Neon's feel). */
    static final float RIVER_PULL = 0.25F, RIVER_DAMP = 0.13F;
    /** The impala lily's: stiffer, quicker, under a twentieth in about 26 ticks (1.3 s). */
    static final float IMPALA_PULL = 0.35F, IMPALA_DAMP = 0.21F;
    /**
     * How far over a push leans each at most (radians: 20 and 8.6 degrees). The spring carries a lily a little past a
     * quick push (an animal walking through, its push built up in about 5 ticks), so it peaks near 30 and 12 degrees,
     * inside Neon's 22 to 30 and 8 to 14 ({@code LilySpringTest}); the first picks, 29 and 12, peaked at 43 and 17.
     */
    static final float RIVER_MOST = 0.35F, IMPALA_MOST = 0.15F;
    /** The breeze's biggest lean (radians: 4 and 1.5 degrees, Neon's 2 to 4 and 1 to 2). */
    static final float RIVER_BREEZE = 0.07F, IMPALA_BREEZE = 0.026F;
    /** The way the breeze leans them (from the east-south-east, my pick), unit. */
    static final float WIND_X = -0.94F, WIND_Z = -0.342F;
    /** The breeze's wave: radians a second, and across the land per block (Neon's). */
    static final double GUST_RATE = 1.4, GUST_X = 0.35, GUST_Z = 0.25;
    /** Ticks to fade the breeze in or out, ticks a lily is still drawn here after its chunk has it again, ticks between recordings. */
    static final int RAMP = 20, GRACE = 20, RECORD_AGAIN = 100;
    /** Ticks between two puffs of one lily. */
    static final int PUFF_AGAIN = 30;

    /** Every grown lily's root block the chunk builder has drawn or hidden (thread safe: it builds off the main thread). */
    static final Set<Long> KNOWN = ConcurrentHashMap.newKeySet();
    /** The lilies the chunk builder leaves out (drawn here). */
    static final Set<Long> HIDDEN = ConcurrentHashMap.newKeySet();
    /** The live lilies, by root block. */
    private static final Map<Long, Lily> LIVE = new HashMap<>();
    private static ClientLevel liveIn;
    private static long ticks;

    private static final ModelProperty<Boolean> HIDE = new ModelProperty<>();
    private static final DustParticleOptions POLLEN = new DustParticleOptions(new Vector3f(0.95F, 0.78F, 0.25F), 0.55F);
    private static final DustParticleOptions SCARLET = new DustParticleOptions(new Vector3f(0.86F, 0.12F, 0.08F), 0.5F);

    /** One live lily. */
    static final class Lily {
        final BlockPos pos;
        final boolean river;
        final PlantPushClient.Sway spring = new PlantPushClient.Sway(true);
        float fade, oldFade;
        boolean leaving, touched, touchedBefore;
        long backAt = -1;
        int puffWait;
        Mesh mesh;
        private BlockState spreadOf;
        private float spread = 0.5F;      // (its leaves' reach, read again when its state changes)

        Lily(BlockPos pos, boolean river) {
            this.pos = pos;
            this.river = river;
        }

        /** How far its leaves reach out from its root block's middle (blocks; its stage's outline, {@link LilyShape#reach}). */
        float spread(ClientLevel level) {
            BlockState state = level.getBlockState(pos);
            if (state != spreadOf && state.getBlock() instanceof GrownLilyBlock grown) {
                spread = (float) Math.max(0.25, grown.shapeOf(state).reach(grown.stageName(state)));
                spreadOf = state;
            }
            return spread;
        }

        float pull() {
            return river ? RIVER_PULL : IMPALA_PULL;
        }

        float damp() {
            return river ? RIVER_DAMP : IMPALA_DAMP;
        }

        float most() {
            return river ? RIVER_MOST : IMPALA_MOST;
        }
    }

    private LilySway() {
    }

    // ---------------------------------------------------------------- the chunk builder's side

    /** A grown lily's model: as baked, but left out of its chunk while the lily is live. */
    static final class Model extends BakedModelWrapper<BakedModel> {
        Model(BakedModel baked) {
            super(baked);
        }

        @Override
        public ModelData getModelData(BlockAndTintGetter level, BlockPos pos, BlockState state, ModelData data) {
            long at = pos.asLong();
            KNOWN.add(at);
            data = super.getModelData(level, pos, state, data);
            return HIDDEN.contains(at) ? data.derive().with(HIDE, true).build() : data;
        }

        @Override
        public List<net.minecraft.client.renderer.block.model.BakedQuad> getQuads(BlockState state, Direction side, RandomSource rand,
                ModelData data, RenderType type) {
            return Boolean.TRUE.equals(data.get(HIDE)) ? List.of() : super.getQuads(state, side, rand, data, type);
        }

        @Override
        public ChunkRenderTypeSet getRenderTypes(BlockState state, RandomSource rand, ModelData data) {
            return Boolean.TRUE.equals(data.get(HIDE)) ? ChunkRenderTypeSet.none() : super.getRenderTypes(state, rand, data);
        }
    }

    @SubscribeEvent
    public static void onModelsBaked(ModelEvent.ModifyBakingResult event) {
        ResourceLocation river = ResourceLocation.fromNamespaceAndPath(SavannaMod.MODID, "river_lily");
        ResourceLocation impala = ResourceLocation.fromNamespaceAndPath(SavannaMod.MODID, "impala_lily");
        for (Map.Entry<ModelResourceLocation, BakedModel> e : event.getModels().entrySet()) {
            ModelResourceLocation at = e.getKey();
            if ((at.id().equals(river) || at.id().equals(impala)) && !at.variant().equals("inventory")) {
                e.setValue(new Model(e.getValue()));
            }
        }
    }

    // ---------------------------------------------------------------- a tick

    @SubscribeEvent
    public static void onTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        if (level != liveIn) {
            LIVE.clear();
            HIDDEN.clear();
            KNOWN.clear();
            liveIn = level;
        }
        if (level == null || mc.isPaused() || !level.tickRateManager().runsNormally()) {
            return;                                            // (frozen with the game, as the reeds)
        }
        ticks++;
        Vec3 cam = mc.gameRenderer.getMainCamera().getPosition();
        for (Iterator<Long> it = KNOWN.iterator(); it.hasNext(); ) {
            long at = it.next();
            BlockPos pos = BlockPos.of(at);
            Lily lily = LIVE.get(at);
            double d2 = pos.distToCenterSqr(cam);
            if (lily == null) {
                if (d2 <= NEAR * NEAR && LIVE.size() < MOST_LIVE) {
                    BlockState state = level.getBlockState(pos);
                    if (state.getBlock() instanceof GrownLilyBlock) {
                        lily = new Lily(pos, state.getBlock() instanceof RiverLilyBlock);
                        LIVE.put(at, lily);
                        HIDDEN.add(at);
                        redraw(mc, pos);
                    } else {
                        it.remove();                           // (the builder tells again if one grows here)
                    }
                } else if (Math.floorMod(ticks + at, 100L) == 0 && !level.isLoaded(pos)) {
                    it.remove();
                }
            } else {
                boolean leave = d2 > FAR * FAR;
                if (!leave && lily.leaving && lily.backAt >= 0) {
                    HIDDEN.add(at);                            // came near again before it was let go
                    redraw(mc, pos);
                    lily.backAt = -1;
                }
                lily.leaving = leave;
            }
        }
        for (Lily lily : LIVE.values()) {
            lily.spring.wantX = 0;
            lily.spring.wantZ = 0;
            lily.touched = false;
        }
        if (!LIVE.isEmpty()) {
            double reach = (FAR + 4) * (FAR + 4);
            for (Entity entity : level.entitiesForRendering()) {
                if (PlantPush.pusher(entity) && entity.distanceToSqr(cam) < reach) {
                    feel(level, entity);
                }
            }
        }
        for (Iterator<Map.Entry<Long, Lily>> it = LIVE.entrySet().iterator(); it.hasNext(); ) {
            Map.Entry<Long, Lily> e = it.next();
            Lily lily = e.getValue();
            BlockState state = level.getBlockState(lily.pos);
            if (!(state.getBlock() instanceof GrownLilyBlock grown)) {
                HIDDEN.remove(e.getKey());                     // gone: its chunk is drawn again anyway
                it.remove();
                continue;
            }
            PlantPushClient.Sway s = lily.spring;
            float len = Mth.sqrt(s.wantX * s.wantX + s.wantZ * s.wantZ);
            if (len > lily.most()) {
                s.wantX *= lily.most() / len;
                s.wantZ *= lily.most() / len;
            }
            s.step(lily.pull(), lily.damp());
            if (lily.touched && !lily.touchedBefore && lily.puffWait <= 0) {
                puff(level, lily, state, grown);
                lily.puffWait = PUFF_AGAIN;
            }
            lily.touchedBefore = lily.touched;
            lily.puffWait--;
            lily.oldFade = lily.fade;
            lily.fade = lily.leaving ? Math.max(0, lily.fade - 1F / RAMP) : Math.min(1, lily.fade + 1F / RAMP);
            if (lily.leaving && lily.fade == 0 && s.settled()) {
                if (lily.backAt < 0) {
                    HIDDEN.remove(e.getKey());                 // back into its chunk, drawn here a little longer
                    redraw(Minecraft.getInstance(), lily.pos);
                    lily.backAt = ticks;
                } else if (ticks - lily.backAt > GRACE) {
                    it.remove();
                }
            }
        }
    }

    /** Its chunk section built again (it hides or shows the lily). */
    private static void redraw(Minecraft mc, BlockPos pos) {
        mc.levelRenderer.setSectionDirty(net.minecraft.core.SectionPos.blockToSectionCoord(pos.getX()),
                net.minecraft.core.SectionPos.blockToSectionCoord(pos.getY()), net.minecraft.core.SectionPos.blockToSectionCoord(pos.getZ()));
    }

    /**
     * What {@code entity} does to the live lilies under its boxes: each lily whose root or guard block a box overlaps
     * leans, the deeper the box is in its leaves the more; a still body leans it straight away from its middle, a moving
     * one forward and out of its way (the reeds' rule, away from the middle and a little along the way, flipped a lily
     * from forward to back in one tick as a body's middle passed it, and the whippy spring then swung it 70 degrees, flat
     * on the ground: the first film, 2026-12-07).
     */
    private static void feel(ClientLevel level, Entity entity) {
        double mx = entity.getX() - entity.xo, mz = entity.getZ() - entity.zo, ml = Math.sqrt(mx * mx + mz * mz);
        boolean moving = ml > 0.03;
        if (ml > 1.0E-3) {
            mx /= ml;
            mz /= ml;
        } else {
            mx = 0;
            mz = 0;
        }
        Map<Long, double[]> pushes = new HashMap<>();             // root -> {lean x, lean z, closeness}
        for (AABB box : PlantPush.body(entity)) {
            Vec3 mid = box.getCenter();
            double wantX = mx, wantZ = mz;
            PlantPush.eachBlock(box, at -> {
                BlockState state = level.getBlockState(at);
                BlockPos root;
                if (state.getBlock() instanceof GrownLilyBlock) {
                    root = at.immutable();
                } else if (state.getBlock() instanceof PlantGuardBlock) {
                    root = PlantGuardBlock.root(at, state);
                } else {
                    return;
                }
                Lily lily = LIVE.get(root.asLong());
                if (lily == null) {
                    return;
                }
                double px = root.getX() + 0.5, pz = root.getZ() + 0.5;
                double dx = px - mid.x, dz = pz - mid.z, d = Math.sqrt(dx * dx + dz * dz);
                double spread = lily.spread(level);
                double close = Mth.clamp((spread + box.getXsize() / 2 - d) / spread, 0, 1);   // how deep into its leaves
                double[] had = pushes.get(root.asLong());
                if (had != null && had[2] >= close) {
                    return;
                }
                double wx = dx, wz = dz;
                if (wantX != 0 || wantZ != 0) {
                    // a body on the move pushes a lily forward and out of its way, never back: the part of the lily's way
                    // from its middle across the body's way, and forward its half width (straight on along its middle
                    // line, at 45 degrees from its flank); back only by the spring once it has gone
                    double along = dx * wantX + dz * wantZ, half = box.getXsize() / 2;
                    wx = dx - along * wantX + half * wantX;
                    wz = dz - along * wantZ + half * wantZ;
                }
                double wl = Math.sqrt(wx * wx + wz * wz);
                pushes.put(root.asLong(), wl >= 1.0E-3 ? new double[] {wx / wl, wz / wl, close} : new double[] {0, 0, 0});
                if (moving) {
                    lily.touched = true;
                }
            });
        }
        pushes.forEach((root, p) -> {
            Lily lily = LIVE.get(root);
            lily.spring.wantX += (float) (p[0] * lily.most() * p[2]);
            lily.spring.wantZ += (float) (p[1] * lily.most() * p[2]);
        });
    }

    /** A push's puff: one or two motes of pollen from a river lily's open flowers, two or three petals from an impala lily's. */
    private static void puff(ClientLevel level, Lily lily, BlockState state, GrownLilyBlock grown) {
        List<LilyShape.Perch> flowers = grown.shapeOf(state).perches(grown.stageName(state), GrownLilyBlock.quarters(state));
        if (flowers.isEmpty()) {
            return;
        }
        RandomSource random = level.random;
        int n = lily.river ? 1 + random.nextInt(2) : 2 + random.nextInt(2);
        for (int i = 0; i < n; i++) {
            Vec3 f = flowers.get(random.nextInt(flowers.size())).flower();
            double x = lily.pos.getX() + f.x, y = lily.pos.getY() + f.y, z = lily.pos.getZ() + f.z;
            if (lily.river) {
                level.addParticle(i == 0 ? POLLEN : SCARLET, x, y, z, 0, 0.01, 0);
            } else {
                level.addParticle(ParticleTypes.CHERRY_LEAVES, x, y, z, 0, 0, 0);
            }
        }
    }

    // ---------------------------------------------------------------- a frame

    private static final boolean COST = Boolean.getBoolean("antcolonies.lilyCost");
    private static long costNanos, costFrames, costLilies, costDrawn;

    @SubscribeEvent
    public static void onRender(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_ENTITIES || LIVE.isEmpty() || event.getPoseStack() == null) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        if (level == null || level != liveIn) {
            return;
        }
        long start = COST ? System.nanoTime() : 0;
        float partial = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        Vec3 cam = event.getCamera().getPosition();
        double seconds = (level.getGameTime() + partial) / 20.0;
        MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();
        List<RenderType> used = new ArrayList<>(2);
        boolean recording = false;
        net.minecraft.client.renderer.culling.Frustum frustum = event.getFrustum();
        int drawn = 0;
        for (Lily lily : LIVE.values()) {
            BlockState state = level.getBlockState(lily.pos);
            if (!(state.getBlock() instanceof GrownLilyBlock grown)) {
                continue;
            }
            if (frustum != null && !frustum.isVisible(new AABB(lily.pos).inflate(1.0, 0.0, 1.0).expandTowards(0.0, 1.0, 0.0))) {
                continue;                                      // out of sight (its leaves within a block round, as tall as two)
            }
            drawn++;
            if (lily.mesh == null || lily.mesh.state != state || ticks - lily.mesh.at > RECORD_AGAIN) {
                if (!recording) {
                    ModelBlockRenderer.enableCaching();        // (the chunk builder's light cache, for the recording)
                    recording = true;
                }
                lily.mesh = Mesh.record(mc, level, lily.pos, state);
            }
            BlockPos pos = lily.pos;
            float fade = Mth.lerp(partial, lily.oldFade, lily.fade);
            float gust = (float) Math.sin(seconds * GUST_RATE + pos.getX() * GUST_X + pos.getZ() * GUST_Z);
            float breeze = (lily.river ? RIVER_BREEZE : IMPALA_BREEZE) * fade * (0.35F + 0.65F * gust);
            PlantPushClient.Sway s = lily.spring;
            float leanX = Mth.lerp(partial, s.oldX, s.x) + WIND_X * breeze, leanZ = Mth.lerp(partial, s.oldZ, s.z) + WIND_Z * breeze;
            float top = (float) grown.shapeOf(state).top(grown.stageName(state));
            float ox = (float) (pos.getX() - cam.x), oy = (float) (pos.getY() - cam.y), oz = (float) (pos.getZ() - cam.z);
            for (Mesh.Part part : lily.mesh.parts) {
                VertexConsumer out = buffers.getBuffer(part.type);
                if (!used.contains(part.type)) {
                    used.add(part.type);
                }
                part.replay(new PlantPushClient.Bend(out, ox + 0.5F, oy, oz + 0.5F, top, leanX, leanZ, 0, 0), ox, oy, oz);
            }
        }
        if (recording) {
            ModelBlockRenderer.clearCache();
        }
        for (RenderType type : used) {
            buffers.endBatch(type);
        }
        if (COST) {
            costNanos += System.nanoTime() - start;
            costLilies += LIVE.size();
            costDrawn += drawn;
            if (++costFrames == 600) {
                SavannaMod.LOGGER.info("[lily sway] {} live and {} in sight on average, {} ms a frame drawing them ({} frames)",
                        String.format("%.1f", costLilies / 600.0), String.format("%.1f", costDrawn / 600.0),
                        String.format("%.3f", costNanos / 600.0 / 1.0E6), costFrames);
                costNanos = costFrames = costLilies = costDrawn = 0;
            }
        }
    }

    /**
     * A lily's model as its chunk draws it (its corner shading and light from the world round it), recorded once in its
     * block's own coordinates, then given out each frame moved to the camera's.
     */
    static final class Mesh {
        final BlockState state;
        final long at;
        final List<Part> parts;

        private Mesh(BlockState state, long at, List<Part> parts) {
            this.state = state;
            this.at = at;
            this.parts = parts;
        }

        static Mesh record(Minecraft mc, ClientLevel level, BlockPos pos, BlockState state) {
            BakedModel model = mc.getBlockRenderer().getBlockModel(state);
            RandomSource random = RandomSource.create();
            long seed = state.getSeed(pos);
            random.setSeed(seed);
            List<Part> parts = new ArrayList<>();
            for (RenderType type : model.getRenderTypes(state, random, ModelData.EMPTY)) {
                Part part = new Part(type);
                mc.getBlockRenderer().getModelRenderer().tesselateBlock(level, model, state, pos, new PoseStack(), part, true, random,
                        seed, OverlayTexture.NO_OVERLAY, ModelData.EMPTY, type);
                parts.add(part);
            }
            return new Mesh(state, ticks, parts);
        }

        /** One render type's vertices: where (in its block), colour, picture place, overlay, light and normal. */
        static final class Part implements VertexConsumer {
            final RenderType type;
            private float[] xyzuv = new float[5 * 256];
            private int[] col = new int[4 * 256];               // colour, overlay, light, packed normal
            private int n;

            Part(RenderType type) {
                this.type = type;
            }

            private void grow() {
                if ((n + 1) * 5 > xyzuv.length) {
                    xyzuv = java.util.Arrays.copyOf(xyzuv, xyzuv.length * 2);
                    col = java.util.Arrays.copyOf(col, col.length * 2);
                }
            }

            @Override
            public void addVertex(float x, float y, float z, int color, float u, float v, int overlay, int light, float nx, float ny, float nz) {
                grow();
                int f = n * 5, i = n * 4;
                xyzuv[f] = x;
                xyzuv[f + 1] = y;
                xyzuv[f + 2] = z;
                xyzuv[f + 3] = u;
                xyzuv[f + 4] = v;
                col[i] = color;
                col[i + 1] = overlay;
                col[i + 2] = light;
                col[i + 3] = pack(nx, ny, nz);
                n++;
            }

            @Override
            public VertexConsumer addVertex(float x, float y, float z) {
                addVertex(x, y, z, -1, 0, 0, OverlayTexture.NO_OVERLAY, 0, 0, 1, 0);
                return this;
            }

            @Override
            public VertexConsumer setColor(int red, int green, int blue, int alpha) {
                col[(n - 1) * 4] = (alpha & 255) << 24 | (red & 255) << 16 | (green & 255) << 8 | blue & 255;
                return this;
            }

            @Override
            public VertexConsumer setUv(float u, float v) {
                xyzuv[(n - 1) * 5 + 3] = u;
                xyzuv[(n - 1) * 5 + 4] = v;
                return this;
            }

            @Override
            public VertexConsumer setUv1(int u, int v) {
                col[(n - 1) * 4 + 1] = u & 65535 | (v & 65535) << 16;
                return this;
            }

            @Override
            public VertexConsumer setUv2(int u, int v) {
                col[(n - 1) * 4 + 2] = u & 65535 | (v & 65535) << 16;
                return this;
            }

            @Override
            public VertexConsumer setNormal(float x, float y, float z) {
                col[(n - 1) * 4 + 3] = pack(x, y, z);
                return this;
            }

            private static int pack(float x, float y, float z) {
                return (Math.round(Mth.clamp(x, -1, 1) * 127) & 255) | (Math.round(Mth.clamp(y, -1, 1) * 127) & 255) << 8
                        | (Math.round(Mth.clamp(z, -1, 1) * 127) & 255) << 16;
            }

            private static float unpack(int packed, int shift) {
                return (byte) (packed >> shift) / 127F;
            }

            /** Every vertex into {@code out}, moved by (ox, oy, oz) from its block's coordinates. */
            void replay(VertexConsumer out, float ox, float oy, float oz) {
                for (int k = 0; k < n; k++) {
                    int f = k * 5, i = k * 4, nrm = col[i + 3];
                    out.addVertex(ox + xyzuv[f], oy + xyzuv[f + 1], oz + xyzuv[f + 2], col[i], xyzuv[f + 3], xyzuv[f + 4], col[i + 1],
                            col[i + 2], unpack(nrm, 0), unpack(nrm, 8), unpack(nrm, 16));
                }
            }
        }
    }
}
