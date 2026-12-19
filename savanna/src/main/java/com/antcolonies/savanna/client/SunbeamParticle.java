package com.antcolonies.savanna.client;

import org.joml.Quaternionf;
import org.joml.Vector3f;

import com.antcolonies.savanna.client.dust.Sunbeam;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;

import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.renderer.texture.TextureManager;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.world.phys.AABB;

/**
 * One sunbeam falling into a grotto ({@code docs/plans/rocky-steppe.md}, "The grotto's sunbeams"), drawn as {@link Sunbeam} says: Neon's two crossed ribbons
 * of gold light and its rising specks, straight down its own block column. {@code client/dust/KopjeAir} makes one for each beam its air has found and ends it when the beam
 * is gone; it fades in and out over {@link #FADE} ticks. Drawn last of the particles and without marking what it covers, so neither its own two ribbons nor
 * the specks and the beams behind it are cut away by it ({@link #GLOW}).
 */
public class SunbeamParticle extends Particle {
    /** How many ticks it takes to come and to go. */
    static final int FADE = 30;

    /** Ordinary see-through drawing, but leaving what lies behind visible: nothing it covers is hidden by it. */
    public static final ParticleRenderType GLOW = new ParticleRenderType() {
        @Override
        public BufferBuilder begin(Tesselator tesselator, TextureManager textures) {
            RenderSystem.depthMask(false); // (the engine sets it back after its last kind of particle)
            RenderSystem.setShaderTexture(0, TextureAtlas.LOCATION_PARTICLES);
            RenderSystem.enableBlend();
            RenderSystem.defaultBlendFunc();
            return tesselator.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.PARTICLE);
        }

        @Override
        public boolean isTranslucent() {
            return true;
        }

        @Override
        public String toString() {
            return "antcolonies:sunbeam";
        }
    };

    private final TextureAtlasSprite ribbon, speck;
    private final double cx, cz;
    private final int seed;
    private double floor, top;
    private int ending = -1;
    private final float[] rgba = new float[4];
    private final double[] mote = new double[4];
    private final Vector3f corner = new Vector3f();

    SunbeamParticle(ClientLevel level, double x, double z, SpriteSet sprites) {
        super(level, x, 0, z);
        cx = x;
        cz = z;
        seed = (int) (Math.floorMod((long) Math.floor(x) * 31 + (long) Math.floor(z) * 17, 97));
        ribbon = sprites.get(0, 1);
        speck = sprites.get(1, 1);
        gravity = 0;
        hasPhysics = false;
        lifetime = Integer.MAX_VALUE;
    }

    /** Where it stands now: its floor and its top. */
    public void set(double floor, double top) {
        this.floor = floor;
        this.top = top;
        y = yo = floor;
    }

    /** Its beam is gone: it fades out and goes. */
    public void end() {
        if (ending < 0) {
            ending = 0;
        }
    }

    @Override
    public void tick() {
        age++;
        if (ending >= 0 && ++ending >= FADE) {
            remove();
        }
    }

    @Override
    public AABB getRenderBoundingBox(float partialTicks) {
        return new AABB(cx - 0.5, floor, cz - 0.5, cx + 0.5, top, cz + 0.5);
    }

    @Override
    public void render(VertexConsumer buffer, Camera camera, float partialTicks) {
        long day = level.getDayTime();
        Sunbeam.colour(day, rgba);
        float fade = Math.min(1, (age + partialTicks) / FADE) * (ending < 0 ? 1 : Math.max(0, 1 - (ending + partialTicks) / FADE));
        float a = rgba[3] * fade;
        if (a <= 0.002F) {
            return;
        }
        double cam0 = camera.getPosition().x, cam1 = camera.getPosition().y, cam2 = camera.getPosition().z;
        float x = (float) (cx - cam0), z = (float) (cz - cam2), lo = (float) (floor + Sunbeam.FOOT - cam1), hi = (float) (top - cam1), h = (float) Sunbeam.HALF;
        int light = LightTexture.FULL_BRIGHT;
        // straight down its own block column, as wide as it (the user's ask): two ribbons crossed at its middle
        ribbon(buffer, x - h, hi, z, x + h, hi, z, x + h, lo, z, x - h, lo, z, a, light);
        ribbon(buffer, x, hi, z - h, x, hi, z + h, x, lo, z + h, x, lo, z - h, a, light);
        // the specks, facing the eye, rising inside the column
        double seconds = (level.getGameTime() + partialTicks) / 20.0;
        Quaternionf facing = camera.rotation();
        float strength = (float) Sunbeam.strength(day) * fade;
        for (int m = Sunbeam.motes(top - floor) - 1; m >= 0; m--) {
            Sunbeam.mote(m, seed, seconds, floor, top, mote);
            float ma = (float) (Sunbeam.MOTE_ALPHA * mote[3]) * strength;
            if (ma > 0.01F) {
                speck(buffer, facing, (float) (cx + mote[0] - cam0), (float) (mote[1] - cam1), (float) (cz + mote[2] - cam2), ma, light);
            }
        }
    }

    /** A ribbon from its two top corners to its two foot corners, seen from both sides. */
    private void ribbon(VertexConsumer buffer, float x1, float y1, float z1, float x2, float y2, float z2, float x3, float y3, float z3, float x4, float y4, float z4,
            float a, int light) {
        float u0 = ribbon.getU0(), u1 = ribbon.getU1(), v0 = ribbon.getV0(), v1 = ribbon.getV1();
        vertex(buffer, x1, y1, z1, u0, v0, a, light);
        vertex(buffer, x2, y2, z2, u1, v0, a, light);
        vertex(buffer, x3, y3, z3, u1, v1, a, light);
        vertex(buffer, x4, y4, z4, u0, v1, a, light);
        vertex(buffer, x4, y4, z4, u0, v1, a, light);
        vertex(buffer, x3, y3, z3, u1, v1, a, light);
        vertex(buffer, x2, y2, z2, u1, v0, a, light);
        vertex(buffer, x1, y1, z1, u0, v0, a, light);
    }

    private void vertex(VertexConsumer buffer, float x, float y, float z, float u, float v, float a, int light) {
        buffer.addVertex(x, y, z).setUv(u, v).setColor(rgba[0], rgba[1], rgba[2], a).setLight(light);
    }

    private void speck(VertexConsumer buffer, Quaternionf facing, float x, float y, float z, float a, int light) {
        float h = (float) Sunbeam.MOTE_HALF, u0 = speck.getU0(), u1 = speck.getU1(), v0 = speck.getV0(), v1 = speck.getV1();
        float[][] at = {{-1, -1, u1, v1}, {-1, 1, u1, v0}, {1, 1, u0, v0}, {1, -1, u0, v1}};
        for (float[] c : at) {
            corner.set(c[0], c[1], 0).rotate(facing).mul(h).add(x, y, z);
            buffer.addVertex(corner.x(), corner.y(), corner.z()).setUv(c[2], c[3])
                    .setColor(Sunbeam.MOTE[0], Sunbeam.MOTE[1], Sunbeam.MOTE[2], a).setLight(light);
        }
    }

    @Override
    public ParticleRenderType getRenderType() {
        return GLOW;
    }

    /** Made by {@code client/dust/KopjeAir} at a beam's column middle (x and z; y is set by {@link #set}). */
    public record Provider(SpriteSet sprites) implements ParticleProvider<SimpleParticleType> {
        @Override
        public Particle createParticle(SimpleParticleType type, ClientLevel level, double x, double y, double z, double xd, double yd, double zd) {
            return new SunbeamParticle(level, x, z, sprites);
        }
    }
}
