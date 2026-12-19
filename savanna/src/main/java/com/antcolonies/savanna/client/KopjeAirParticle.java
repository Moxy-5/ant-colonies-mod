package com.antcolonies.savanna.client;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.util.Mth;

/**
 * The kopjes' small air ({@code docs/plans/rocky-steppe.md}, step 6; Neon's pictures), let go by {@code client/dust/SteppeAir} on each player's
 * own computer: a wisp of heat shimmer rising off sunlit rock, a midge dancing over a pool at dusk, a speck of dust shining in a grotto's sunbeam.
 * Each faces the eye; how big, how long and how they move are my picks.
 */
public class KopjeAirParticle extends TextureSheetParticle {
    enum Kind {
        /** Rises slowly, swaying, clear at both ends. */
        SHIMMER,
        /** Darts about the spot it was let go at, the swarm's middle. */
        MIDGE,
        /** Drifts on the cave's air, twinkling, lit by the sun whatever shade it is in. */
        MOTE
    }

    /** The sun's own light, for a speck in its beam. */
    private static final int SUNLIT = 15 << 20 | 15 << 4;

    private final Kind kind;
    private final double homeX, homeY, homeZ;
    private final float most, phase;

    KopjeAirParticle(ClientLevel level, double x, double y, double z, double vx, double vz, SpriteSet sprites, Kind kind) {
        super(level, x, y, z);
        this.kind = kind;
        homeX = x;
        homeY = y;
        homeZ = z;
        gravity = 0.0F;
        hasPhysics = false;
        friction = 1.0F;
        pickSprite(sprites);
        rCol = gCol = bCol = 1.0F;
        alpha = 0.0F;
        phase = random.nextFloat() * Mth.TWO_PI;
        switch (kind) {
            case SHIMMER -> {
                quadSize = 0.28F + random.nextFloat() * 0.22F;
                lifetime = 40 + random.nextInt(30);
                xd = zd = 0;
                yd = 0.025 + random.nextFloat() * 0.02;
                most = 0.32F;
            }
            case MIDGE -> {
                quadSize = 0.035F + random.nextFloat() * 0.01F;
                lifetime = 80 + random.nextInt(80);
                xd = yd = zd = 0;
                most = 0.9F;
            }
            default -> {
                quadSize = 0.035F + random.nextFloat() * 0.03F;
                lifetime = 100 + random.nextInt(80);
                xd = vx / 20;
                zd = vz / 20;
                yd = (random.nextFloat() - 0.4F) * 0.004F;
                most = 0.85F;
            }
        }
    }

    @Override
    public void tick() {
        super.tick();
        if (removed) {
            return;
        }
        float k = (float) age / lifetime, t = age + phase * 20;
        switch (kind) {
            case SHIMMER -> {
                xd = 0.012 * Mth.sin(t * 0.21F);
                zd = 0.012 * Mth.cos(t * 0.17F);
                alpha = most * fade(k, 0.3F, 0.4F);
            }
            case MIDGE -> { // (a pull back to its middle and a kick each tick: the swarm's jittering dance)
                xd += (homeX - x) * 0.02 + (random.nextFloat() - 0.5F) * 0.03;
                yd += (homeY - y) * 0.02 + (random.nextFloat() - 0.5F) * 0.03;
                zd += (homeZ - z) * 0.02 + (random.nextFloat() - 0.5F) * 0.03;
                xd *= 0.85;
                yd *= 0.85;
                zd *= 0.85;
                alpha = most * fade(k, 0.1F, 0.2F);
            }
            default -> alpha = most * fade(k, 0.2F, 0.3F) * (0.65F + 0.35F * Mth.sin(t * 0.35F));
        }
    }

    /** 0 to 1 over the first {@code in} of its life, 1 to 0 over the last {@code out}. */
    private static float fade(float k, float in, float out) {
        return Math.min(1, Math.min(k / in, (1 - k) / out));
    }

    @Override
    protected int getLightColor(float partialTick) {
        return kind == Kind.MOTE ? SUNLIT : super.getLightColor(partialTick);
    }

    @Override
    public ParticleRenderType getRenderType() {
        return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT;
    }

    public record Shimmer(SpriteSet sprites) implements ParticleProvider<SimpleParticleType> {
        @Override
        public Particle createParticle(SimpleParticleType type, ClientLevel level, double x, double y, double z, double xd, double yd, double zd) {
            return new KopjeAirParticle(level, x, y, z, 0, 0, sprites, Kind.SHIMMER);
        }
    }

    public record Midge(SpriteSet sprites) implements ParticleProvider<SimpleParticleType> {
        @Override
        public Particle createParticle(SimpleParticleType type, ClientLevel level, double x, double y, double z, double xd, double yd, double zd) {
            return new KopjeAirParticle(level, x, y, z, 0, 0, sprites, Kind.MIDGE);
        }
    }

    /** Its x and z speeds: the cave air's drift, blocks a second. */
    public record Mote(SpriteSet sprites) implements ParticleProvider<SimpleParticleType> {
        @Override
        public Particle createParticle(SimpleParticleType type, ClientLevel level, double x, double y, double z, double xd, double yd, double zd) {
            return new KopjeAirParticle(level, x, y, z, xd, zd, sprites, Kind.MOTE);
        }
    }
}
