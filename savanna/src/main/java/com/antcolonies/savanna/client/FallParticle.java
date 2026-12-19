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
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * The foam boiling at a fall's foot, the spray rising off it and the froth drifting over its pool (Neon's pictures), let go by {@code
 * client/dust/FallsAir}: each goes the way the page the user approved moves it ({@code tools/drylands/highland/page.template.html}).
 * Its speeds as it is made: x and z the way the water leaps, y how big the fall is.
 */
public class FallParticle extends TextureSheetParticle {
    enum Kind {
        FOAM, SPRAY, FROTH
    }

    private final Kind kind;
    private final SpriteSet sprites;
    private final double homeX, homeY, homeZ, wayX, wayZ;
    private final float big, dice;

    FallParticle(ClientLevel level, double x, double y, double z, double wayX, double big, double wayZ, SpriteSet sprites, Kind kind) {
        super(level, x, y, z);
        this.kind = kind;
        this.sprites = sprites;
        homeX = x;
        homeY = y;
        homeZ = z;
        this.wayX = wayX;
        this.wayZ = wayZ;
        this.big = (float) big;
        dice = random.nextFloat();
        gravity = 0;
        hasPhysics = false;
        xd = yd = zd = 0;
        rCol = gCol = bCol = 1;
        lifetime = kind == Kind.FROTH ? 50 + random.nextInt(40) : Math.round(20 / (0.55F - 0.16F * this.big));
        move(0);
        xo = this.x;
        yo = this.y;
        zo = this.z;
    }

    @Override
    public void tick() {
        xo = x;
        yo = y;
        zo = z;
        if (age++ >= lifetime) {
            remove();
            return;
        }
        move((float) age / lifetime);
    }

    private void move(float life) {
        if (kind == Kind.FROTH) {
            setPos(homeX + wayX * life * 1.2, homeY, homeZ + wayZ * life * 1.2);
            quadSize = 0.45F + 0.35F * life;
            alpha = 0.8F * Math.min(1, Math.min(life / 0.15F, (1 - life) / 0.5F));
            setSprite(sprites.get(Math.min(3, (int) (life * 4)), 3));
            return;
        }
        boolean up = kind == Kind.SPRAY;
        double out = life * (1.2 + 2.6 * big);
        setPos(homeX + wayX * out + Mth.sin(dice * 40) * 0.9 * life, homeY + 0.25 + (up ? life * (1 + 5.5 * big) : 0), homeZ + wayZ * out + Mth.cos(dice * 57) * 0.9 * life);
        quadSize = (up ? 1.1F + 2 * big * life : 0.8F + 0.8F * big) / 2;
        alpha = (up ? 0.5F : 0.92F) * (1 - life * life);
        int last = up ? 3 : 5;
        setSprite(sprites.get(Math.min(last, (int) (life * (last + 1))), last));
    }

    @Override
    public void render(VertexConsumer buffer, Camera camera, float partialTicks) {
        if (kind != Kind.FROTH) {
            super.render(buffer, camera, partialTicks);
            return;
        }
        Vec3 c = camera.getPosition(); // (flat on the water, seen from above)
        float px = (float) (Mth.lerp(partialTicks, xo, x) - c.x()), py = (float) (y - c.y()), pz = (float) (Mth.lerp(partialTicks, zo, z) - c.z());
        int light = getLightColor(partialTicks), turn = (int) (dice * 4);
        for (int i = 0; i < 4; i++) {
            int at = i + turn & 3;
            buffer.addVertex(px + (i < 2 ? -quadSize : quadSize), py, pz + (i == 1 || i == 2 ? quadSize : -quadSize))
                    .setUv(at < 2 ? getU0() : getU1(), at == 1 || at == 2 ? getV1() : getV0()).setColor(rCol, gCol, bCol, alpha).setLight(light);
        }
    }

    @Override
    public ParticleRenderType getRenderType() {
        return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT;
    }

    private record Provider(SpriteSet sprites, Kind kind) implements ParticleProvider<SimpleParticleType> {
        @Override
        public Particle createParticle(SimpleParticleType type, ClientLevel level, double x, double y, double z, double xd, double yd, double zd) {
            return new FallParticle(level, x, y, z, xd, yd, zd, sprites, kind);
        }
    }

    static ParticleProvider<SimpleParticleType> foam(SpriteSet sprites) {
        return new Provider(sprites, Kind.FOAM);
    }

    static ParticleProvider<SimpleParticleType> spray(SpriteSet sprites) {
        return new Provider(sprites, Kind.SPRAY);
    }

    static ParticleProvider<SimpleParticleType> froth(SpriteSet sprites) {
        return new Provider(sprites, Kind.FROTH);
    }
}
