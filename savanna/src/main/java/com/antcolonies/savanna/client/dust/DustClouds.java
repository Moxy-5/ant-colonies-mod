package com.antcolonies.savanna.client.dust;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.WeakHashMap;
import java.util.stream.IntStream;

import org.joml.Matrix4f;
import org.joml.Vector3f;

import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.weather.TumbleweedEntity;
import com.antcolonies.savanna.worldgen.DrylandsWind;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;

import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.ParticleStatus;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

/**
 * The drylands' dust in the game: {@link BlowingDust} moved on each tick round this player and drawn each frame, all of it in one batch, far to near
 * and without writing how far off it is (Minecraft's own particles do, and cut square holes in each other; nor does it show them past 32 blocks). Made on each
 * player's computer; every one of them has the same wind ({@link DrylandsWind}). The dust devils near ({@link DustDevils}) are drawn in it too: the funnel of each with what lies behind it
 * already there, then its dust over it, as on Neon's page. So are the sun specks and the steam of the red thornveld ({@link ThornveldAir}).
 *
 * <p>Minecraft's Particles setting has its say: Decreased is half the dust, Minimal none. None in the rain either. {@code -PdustCost}
 * prints what it costs in the log.
 */
@EventBusSubscriber(modid = SavannaMod.MODID, value = Dist.CLIENT)
public final class DustClouds {
    /** Feet raise dust this near the eye (blocks), and those of animals at least this wide. */
    private static final double FEET = 32;
    private static final float BIG = 0.85F;

    private static final BlowingDust DUST = new BlowingDust(new Random());
    private static final LevelDustGround GROUND = new LevelDustGround();
    private static final TextureAtlasSprite[] PICTURES = new TextureAtlasSprite[DustBits.PICTURES.length];
    /** How far each has walked since its last puff. */
    private static final Map<Entity, double[]> WALKED = new WeakHashMap<>();
    private static ClientLevel in;

    private DustClouds() {
    }

    /**
     * A resource reload (F3 + T, another resource pack) throws every particle away without ending it: the airs counted those
     * as still flying, and let no more go for the rest of the session (review R19-2).
     */
    @SubscribeEvent
    public static void onReloads(net.neoforged.neoforge.client.event.RegisterClientReloadListenersEvent event) {
        event.registerReloadListener((net.minecraft.server.packs.resources.ResourceManagerReloadListener) manager -> {
            ThornveldAir.forget();
            Falls.forget();
        });
    }

    // ---------------------------------------------------------------- a tick

    @SubscribeEvent
    public static void onTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        if (level != in) {
            in = level;
            DUST.clear();
            GROUND.clear();
            WALKED.clear();
            DustDevils.clear();
            ThornveldAir.clear();
            CaveSunbeams.clear();
            Falls.clear();
        }
        if (level == null || mc.isPaused() || !level.tickRateManager().runsNormally()) {
            return;
        }
        long start = COST ? System.nanoTime() : 0;
        ParticleStatus asked = mc.options.particles().get();
        double wanted = asked == ParticleStatus.ALL ? 1 : asked == ParticleStatus.DECREASED ? 0.5 : 0, amount = wanted * (1 - level.getRainLevel(1));
        long time = level.getGameTime();
        double wx = DrylandsWind.x(time), wz = DrylandsWind.z(time), gust = DrylandsWind.gust(time, level.getDayTime());
        Vec3 eye = mc.gameRenderer.getMainCamera().getPosition();
        GROUND.begin(level, time);
        DUST.tick(0.05F, GROUND, eye.x, eye.y, eye.z, wx, wz, gust, amount);
        if (amount > 0.2 && DUST.met()) {
            feet(level, eye, wx, wz, gust);
        }
        DustDevils.tick(level, GROUND, DUST.bits, eye, wanted);
        long then = COST ? System.nanoTime() : 0;
        ThornveldAir.tick(level, DUST.bits, eye, wx, wz, gust, wanted);
        CaveSunbeams.tick(level, eye, wanted);
        Falls.tick(level, eye, wanted);
        if (COST) {
            tickNanos += then - start;
            airNanos += System.nanoTime() - then;
            costLeaves += ThornveldAir.leaves();
            ticks++;
        }
    }

    /** A puff behind each step of a player or a big animal on the bare ground. */
    private static void feet(ClientLevel level, Vec3 eye, double wx, double wz, double gust) {
        for (Entity e : level.entitiesForRendering()) {
            if (!(e instanceof LivingEntity) || !(e instanceof Player) && e.getBbWidth() < BIG || !e.onGround() || e.isSpectator() || e.isPassenger() || e.isInvisible()
                    || e.distanceToSqr(eye) > FEET * FEET) {
                continue;
            }
            double dx = e.getX() - e.xo, dz = e.getZ() - e.zo, went = Math.sqrt(dx * dx + dz * dz);
            if (went < 0.02 || went > 2) { // (standing, or set down somewhere else)
                continue;
            }
            float wide = e.getBbWidth();
            double[] walked = WALKED.computeIfAbsent(e, k -> new double[2]);
            walked[0] += went;
            double stride = 0.8 + 0.8 * wide;
            if (walked[0] < stride) {
                continue;
            }
            walked[0] %= stride;
            walked[1] = 1 - walked[1];
            double side = (walked[1] == 0 ? -0.2 : 0.2) * wide; // (left and right by turns)
            DUST.foot(GROUND, e.getX() - dz / went * side, e.getZ() + dx / went * side, e.getY(), Mth.clamp((0.55F + 0.75F * wide) * (e.isSprinting() ? 1.35F : 1), 1, 2.5F), wx, wz, gust);
        }
    }

    /** A tumbleweed cracks open, gives what it holds, falls to pieces or lands ({@link TumbleweedEntity#onScreen}): its straw and dust fly. */
    public static void tumbleweed(TumbleweedEntity weed, int what) {
        Minecraft mc = Minecraft.getInstance();
        Vec3 eye = mc.gameRenderer.getMainCamera().getPosition();
        if (mc.level == null || mc.level != in || weed.level() != in || mc.options.particles().get() == ParticleStatus.MINIMAL || weed.distanceToSqr(eye) > 48 * 48) {
            return;
        }
        GROUND.begin(mc.level, mc.level.getGameTime());
        double x = weed.getX(), y = weed.getY(), z = weed.getZ();
        switch (what) {
            case TumbleweedEntity.CRACKLES -> DUST.puffs(GROUND, x, y + 0.38, z, 14, 1.5);
            case TumbleweedEntity.POPS -> DUST.straw(GROUND, x, y + 0.34, z, 18, weed.colour());
            case TumbleweedEntity.BREAKS -> {
                DUST.puffs(GROUND, x, y + 0.3, z, 8, 1.2);
                DUST.straw(GROUND, x, y + 0.4, z, 16, weed.colour());
            }
            default -> DUST.puffs(GROUND, x, y + 0.08, z, 3, 0.6);
        }
    }

    // ---------------------------------------------------------------- a frame

    private static final float[] CARD = new float[12];
    /** The bits on the screen, and the funnels of the dust devils as numbers from {@link DustBits#MOST} on. */
    private static final long[] ORDER = new long[DustBits.MOST + 16];
    private static final List<DustDevil> FUNNELS = new ArrayList<>();

    @SubscribeEvent
    public static void onRender(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES) {
            return;
        }
        if (COST) {
            costLine();
        }
        DustBits bits = DUST.bits;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.level != in) {
            return;
        }
        long start = COST ? System.nanoTime() : 0;
        Camera camera = event.getCamera();
        Vec3 eye = camera.getPosition();
        float partial = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        ParticleStatus asked = mc.options.particles().get();
        double wanted = asked == ParticleStatus.ALL ? 1 : asked == ParticleStatus.DECREASED ? 0.5 : 0;
        // (added onto the picture with no fog of their own, they shone through the black of these two: review R19-6)
        if (!(camera.getEntity() instanceof LivingEntity seer && (seer.hasEffect(MobEffects.BLINDNESS) || seer.hasEffect(MobEffects.DARKNESS)))) {
            CaveSunbeams.render(mc.level, camera, event.getFrustum(), partial, wanted);
            Falls.render(partial);
        }
        FUNNELS.clear();
        for (DustDevil devil : DustDevils.here()) {
            if (FUNNELS.size() < 16 && event.getFrustum().isVisible(new AABB(devil.x - 4, devil.y, devil.z - 4, devil.x + 4, devil.y + devil.height + 1, devil.z + 4))) {
                FUNNELS.add(devil);
            }
        }
        if (bits.count() == 0 && FUNNELS.isEmpty()) {
            return;
        }
        Vector3f ahead = camera.getLookVector(), up = camera.getUpVector(), right = new Vector3f(camera.getLeftVector()).negate();
        int seen = order(bits, eye, ahead, up, right, event.getProjectionMatrix());
        if (seen > 0) {
            pictures(mc);
            BufferBuilder out = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.BLOCK);
            for (int k = seen - 1; k >= 0; k--) {
                int i = (int) (ORDER[k] & 0xFFFF);
                if (i < DustBits.MOST) {
                    write(out, bits, i, partial, eye, right, up);
                } else {
                    funnel(out, FUNNELS.get(i - DustBits.MOST), partial, eye);
                }
            }
            MeshData mesh = out.build();
            if (mesh != null) {
                draw(mc, mesh);
            }
        }
        if (COST) {
            frameNanos += System.nanoTime() - start;
            costBits += bits.count();
            costSeen += seen;
            costStreamers += DUST.streamers();
        }
    }

    /** The bits on the screen into {@link #ORDER}, nearest first; how many. */
    private static int order(DustBits bits, Vec3 eye, Vector3f ahead, Vector3f up, Vector3f right, Matrix4f lens) {
        float across = Math.abs(lens.m00()), down = Math.abs(lens.m11());
        int seen = 0;
        for (int i = 0, n = bits.count(); i < n; i++) {
            float x = (float) (bits.x[i] - eye.x), y = (float) (bits.y[i] - eye.y), z = (float) (bits.z[i] - eye.z);
            float depth = x * ahead.x + y * ahead.y + z * ahead.z, room = 2.5F; // (a ribbon's half length, and the walking bob)
            if (depth < -room || Math.abs(x * right.x + y * right.y + z * right.z) * across > Math.max(depth, 0) * 1.2F + room * (1 + across)
                    || Math.abs(x * up.x + y * up.y + z * up.z) * down > Math.max(depth, 0) * 1.2F + room * (1 + down)) {
                continue;
            }
            ORDER[seen++] = (long) ((x * x + y * y + z * z) * 1024) << 16 | i;
        }
        for (int i = 0; i < FUNNELS.size(); i++) {
            ORDER[seen++] = (long) (Mth.square(FUNNELS.get(i).farSide(eye.x, eye.y, eye.z)) * 1024) << 16 | DustBits.MOST + i;
        }
        Arrays.sort(ORDER, 0, seen);
        return seen;
    }

    private static void write(BufferBuilder out, DustBits bits, int i, float partial, Vec3 eye, Vector3f right, Vector3f up) {
        float thick = bits.card(i, partial, eye.x, eye.y, eye.z, right, up, CARD);
        if (thick <= 0) {
            return;
        }
        card(out, CARD, PICTURES[bits.picture[i]], Mth.clamp((int) (thick * 255), 0, 255) << 24 | bits.colour[i], bits.light[i]);
    }

    private static void funnel(BufferBuilder out, DustDevil devil, float partial, Vec3 eye) {
        devil.funnel(partial, eye.x, eye.y, eye.z, (corners, red, green, blue, thick) -> card(out, corners, PICTURES[DustBits.SHEATH],
                Math.round(thick * 255) << 24 | Math.round(Math.min(red, 1) * 255) << 16 | Math.round(Math.min(green, 1) * 255) << 8 | Math.round(Math.min(blue, 1) * 255), devil.light));
    }

    private static void card(BufferBuilder out, float[] corners, TextureAtlasSprite picture, int colour, int light) {
        corner(out, corners, 0, picture.getU0(), picture.getV1(), colour, light);
        corner(out, corners, 3, picture.getU1(), picture.getV1(), colour, light);
        corner(out, corners, 6, picture.getU1(), picture.getV0(), colour, light);
        corner(out, corners, 9, picture.getU0(), picture.getV0(), colour, light);
    }

    private static void corner(BufferBuilder out, float[] corners, int at, float u, float v, int colour, int light) {
        out.addVertex(corners[at], corners[at + 1], corners[at + 2]).setColor(colour).setUv(u, v).setLight(light).setNormal(0, 1, 0);
    }

    /** With the shader of Minecraft's see-through blocks: unlike the particles' it keeps the thinnest edges, and it knows the fog and the light. */
    private static void draw(Minecraft mc, MeshData mesh) {
        mc.gameRenderer.lightTexture().turnOnLightLayer();
        RenderSystem.setShader(GameRenderer::getRendertypeTranslucentShader);
        RenderSystem.setShaderTexture(0, TextureAtlas.LOCATION_PARTICLES);
        RenderSystem.enableDepthTest();
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableCull();
        RenderSystem.depthMask(false);
        BufferUploader.drawWithShader(mesh);
        RenderSystem.depthMask(true);
        RenderSystem.enableCull();
        RenderSystem.disableBlend();
        mc.gameRenderer.lightTexture().turnOffLightLayer();
    }

    /** Where Neon's pictures lie on Minecraft's particle sheet (asked each frame: a resource reload moves them). */
    private static void pictures(Minecraft mc) {
        if (mc.getTextureManager().getTexture(TextureAtlas.LOCATION_PARTICLES) instanceof TextureAtlas sheet) {
            for (int i = 0; i < PICTURES.length; i++) {
                PICTURES[i] = sheet.getSprite(NAMES[i]);
            }
        }
    }

    private static final ResourceLocation[] NAMES = IntStream.range(0, DustBits.PICTURES.length)
            .mapToObj(i -> ResourceLocation.fromNamespaceAndPath(SavannaMod.MODID, DustBits.file(i))).toArray(ResourceLocation[]::new);

    // ---------------------------------------------------------------- what it costs

    private static final boolean COST = Boolean.getBoolean("antcolonies.dustCost");
    private static long frameNanos, tickNanos, costFrames, ticks, costBits, costSeen, costStreamers, airNanos, costLeaves;

    /** Every 600 frames with {@code -PdustCost}. */
    private static void costLine() {
        if (++costFrames < 600) {
            return;
        }
        SavannaMod.LOGGER.info("[blowing dust] {} bits ({} on the screen) and {} streamers on average; {} ms a frame drawing them, {} ms a tick moving them; the thornveld's air and sounds {} ms a tick, {} leaves falling",
                costBits / costFrames, costSeen / costFrames, costStreamers / costFrames, String.format("%.3f", frameNanos / 1.0E6 / costFrames),
                String.format("%.3f", tickNanos / 1.0E6 / Math.max(1, ticks)), String.format("%.3f", airNanos / 1.0E6 / Math.max(1, ticks)), costLeaves / Math.max(1, ticks));
        frameNanos = tickNanos = costFrames = ticks = costBits = costSeen = costStreamers = airNanos = costLeaves = 0;
    }
}
