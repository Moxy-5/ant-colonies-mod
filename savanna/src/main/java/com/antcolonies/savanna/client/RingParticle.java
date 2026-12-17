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
 * A ring lying flat, spreading and fading: the ring of sound off a struck rock gong ({@code block/kopje/RockGongBlock}; Neon's
 * {@code kopje_gong_wave}) and a ripple on a kopje's rock pool ({@code client/dust/SteppeAir}; Neon's {@code kopje_pool_ripple}). It spreads
 * from {@link Look#start} to {@link Look#reach} blocks (half across) in {@link Look#life} ticks (my picks). The server sends a gong's two or
 * three, each told by its x speed how many ticks to wait first, so they follow one another out like the note's beats.
 */
public class RingParticle extends TextureSheetParticle {
    /** How a kind of ring spreads: from and to so many blocks half across, in so many ticks, starting so clear. */
    public record Look(float start, float reach, int life, float alpha) {
    }

    static final Look GONG = new Look(0.35F, 2.6F, 26, 0.7F), RIPPLE = new Look(0.06F, 0.45F, 22, 0.55F), PLUNGE = new Look(0.25F, 1.5F, 32, 0.5F);

    private final int wait;
    private final Look look;

    RingParticle(ClientLevel level, double x, double y, double z, int wait, SpriteSet sprites, Look look) {
        super(level, x, y, z);
        xd = yd = zd = 0.0;
        gravity = 0.0F;
        hasPhysics = false;
        this.wait = wait;
        this.look = look;
        lifetime = look.life() + wait;
        quadSize = look.reach();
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
        float k = (age + partialTicks - wait) / look.life();
        if (k <= 0 || k >= 1) {
            return;
        }
        float half = look.start() + (look.reach() - look.start()) * (1 - (1 - k) * (1 - k));
        float a = look.alpha() * (1 - k);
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

    /** A gong's ring (its x speed: the ticks it waits). */
    public record Gong(SpriteSet sprites) implements ParticleProvider<SimpleParticleType> {
        @Override
        public Particle createParticle(SimpleParticleType type, ClientLevel level, double x, double y, double z, double xd, double yd, double zd) {
            return new RingParticle(level, x, y, z, (int) Math.max(0, Math.round(xd)), sprites, GONG);
        }
    }

    /** A ring on the pool under a fall. */
    public record Plunge(SpriteSet sprites) implements ParticleProvider<SimpleParticleType> {
        @Override
        public Particle createParticle(SimpleParticleType type, ClientLevel level, double x, double y, double z, double xd, double yd, double zd) {
            return new RingParticle(level, x, y, z, 0, sprites, PLUNGE);
        }
    }

    /** A ripple on a pool. */
    public record Ripple(SpriteSet sprites) implements ParticleProvider<SimpleParticleType> {
        @Override
        public Particle createParticle(SimpleParticleType type, ClientLevel level, double x, double y, double z, double xd, double yd, double zd) {
            return new RingParticle(level, x, y, z, 0, sprites, RIPPLE);
        }
    }
}
