package com.antcolonies.savanna.client;

import java.util.Random;

import org.joml.Quaternionf;
import org.joml.Vector3f;

import com.antcolonies.savanna.client.dust.LeafFall;
import com.antcolonies.savanna.worldgen.DrylandsWind;
import com.mojang.blaze3d.vertex.VertexConsumer;

import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * One mopane leaf coming down ({@code docs/plans/red-thornveld.md}, step 5; Neon's pictures and numbers): a flat leaf, not a card that turns with the eye. It rocks from side to side as
 * it sinks, checked a little at the end of each swing, drifts off with the land's wind, comes to lie flat on the litter and fades there. {@code client/dust/ThornveldAir} lets them go.
 */
public class MopaneLeafParticle extends TextureSheetParticle {
    /** Just over the litter, which lies on the ground as flat as it (blocks). */
    private static final double OVER = 0.035;

    private static SpriteSet sprites;

    private final LeafFall fall;
    private int lying;

    public MopaneLeafParticle(ClientLevel level, double x, double y, double z, int picture) {
        super(level, x, y, z);
        fall = new LeafFall(new Random(random.nextLong()));
        quadSize = fall.half;
        setSize(0.1F, 0.02F);
        lifetime = LeafFall.FALLS + LeafFall.LIES;
        if (sprites != null) {
            setSprite(sprites.get(picture, LeafFall.PICTURES - 1));
        }
    }

    /** Whether there are pictures for it yet. */
    public static boolean ready() {
        return sprites != null;
    }

    @Override
    public void tick() {
        xo = x;
        yo = y;
        zo = z;
        if (lying > 0) {
            fall.lies();
            alpha = 1 - (float) lying / LeafFall.LIES;
            if (++lying > LeafFall.LIES) {
                remove();
            }
            return;
        }
        if (++age > LeafFall.FALLS || !level.getFluidState(BlockPos.containing(x, y, z)).isEmpty()) { // (none lies on water)
            remove();
            return;
        }
        long time = level.getGameTime();
        fall.tick(age, DrylandsWind.x(time), DrylandsWind.z(time), DrylandsWind.gust(time, level.getDayTime()));
        xd = fall.dx;
        yd = fall.dy;
        zd = fall.dz;
        move(xd, yd, zd);
        if (onGround || y - yo > fall.dy * 0.5) { // (the ground, or a ledge, stopped it)
            lying = 1;
            fall.lands();
        }
    }

    @Override
    public void render(VertexConsumer buffer, Camera camera, float partial) {
        Vec3 eye = camera.getPosition();
        float px = (float) (Mth.lerp(partial, xo, x) - eye.x), py = (float) (Mth.lerp(partial, yo, y) - eye.y + (lying > 0 ? OVER : 0)), pz = (float) (Mth.lerp(partial, zo, z) - eye.z);
        Quaternionf turn = new Quaternionf().rotateY(Mth.lerp(partial, fall.yawWas, fall.yaw)).rotateX(Mth.lerp(partial, fall.pitchWas, fall.pitch));
        int light = getLightColor(partial);
        for (int side = -1; side <= 1; side += 2) { // (seen from both sides)
            corner(buffer, turn, px, py, pz, side, -1, getU1(), getV1(), light);
            corner(buffer, turn, px, py, pz, side, 1, getU1(), getV0(), light);
            corner(buffer, turn, px, py, pz, -side, 1, getU0(), getV0(), light);
            corner(buffer, turn, px, py, pz, -side, -1, getU0(), getV1(), light);
        }
    }

    private void corner(VertexConsumer buffer, Quaternionf turn, float px, float py, float pz, float right, float up, float u, float v, int light) {
        Vector3f at = new Vector3f(right * quadSize, up * quadSize, 0).rotate(turn).add(px, py, pz);
        buffer.addVertex(at.x(), at.y(), at.z()).setUv(u, v).setColor(rCol, gCol, bCol, alpha).setLight(light);
    }

    @Override
    public ParticleRenderType getRenderType() {
        return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT;
    }

    /** Keeps the pictures; one made by a command is a copper leaf. */
    public record Provider(SpriteSet pictures) implements ParticleProvider<SimpleParticleType> {
        public Provider {
            MopaneLeafParticle.sprites = pictures;
        }

        @Override
        public Particle createParticle(SimpleParticleType type, ClientLevel level, double x, double y, double z, double xd, double yd, double zd) {
            return new MopaneLeafParticle(level, x, y, z, 0);
        }
    }
}
