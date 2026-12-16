package com.antcolonies.savanna.client;

import com.mojang.blaze3d.vertex.VertexConsumer;

import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.world.phys.Vec3;

/**
 * A ring of sound off a struck rock gong ({@code block/kopje/RockGongBlock}; Neon's {@code kopje_gong_wave} picture): lying flat over the
 * slab, it spreads from a third of a block to {@link #REACH} blocks across in {@link #LIFE} ticks, fading as it goes (my picks). The
 * server sends two or three, each told by its x speed how many ticks to wait first, so they follow one another out like the note's beats.
 */
public class GongWaveParticle extends TextureSheetParticle {
    static final int LIFE = 26;
    static final float START = 0.35F, REACH = 2.6F, ALPHA = 0.7F;

    private final int wait;

    GongWaveParticle(ClientLevel level, double x, double y, double z, int wait, SpriteSet sprites) {
        super(level, x, y, z);
        xd = yd = zd = 0.0;
        gravity = 0.0F;
        hasPhysics = false;
        this.wait = wait;
        lifetime = LIFE + wait;
        quadSize = REACH;
        pickSprite(sprites);
        rCol = gCol = bCol = 1.0F;
        alpha = 0.0F;
    }

    @Override
    public void tick() {
        xo = x;
        yo = y;
        zo = z;
        if (age++ >= lifetime) {
            remove();
        }
    }

    @Override
    public void render(VertexConsumer buffer, Camera camera, float partialTicks) {
        float k = (age + partialTicks - wait) / LIFE;
        if (k <= 0 || k >= 1) {
            return;
        }
        float half = START + (REACH - START) * (1 - (1 - k) * (1 - k));
        float a = ALPHA * (1 - k);
        Vec3 c = camera.getPosition();
        float px = (float) (x - c.x()), py = (float) (y - c.y()), pz = (float) (z - c.z());
        int light = getLightColor(partialTicks);
        // flat, seen from above and below
        corner(buffer, px - half, py, pz - half, getU0(), getV0(), a, light);
        corner(buffer, px - half, py, pz + half, getU0(), getV1(), a, light);
        corner(buffer, px + half, py, pz + half, getU1(), getV1(), a, light);
        corner(buffer, px + half, py, pz - half, getU1(), getV0(), a, light);
        corner(buffer, px + half, py, pz - half, getU1(), getV0(), a, light);
        corner(buffer, px + half, py, pz + half, getU1(), getV1(), a, light);
        corner(buffer, px - half, py, pz + half, getU0(), getV1(), a, light);
        corner(buffer, px - half, py, pz - half, getU0(), getV0(), a, light);
    }

    private void corner(VertexConsumer buffer, float x, float y, float z, float u, float v, float a, int light) {
        buffer.addVertex(x, y, z).setUv(u, v).setColor(rCol, gCol, bCol, a).setLight(light);
    }

    @Override
    public ParticleRenderType getRenderType() {
        return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT;
    }

    public record Provider(SpriteSet sprites) implements ParticleProvider<SimpleParticleType> {
        @Override
        public Particle createParticle(SimpleParticleType type, ClientLevel level, double x, double y, double z, double xd, double yd, double zd) {
            return new GongWaveParticle(level, x, y, z, (int) Math.max(0, Math.round(xd)), sprites);
        }
    }
}
