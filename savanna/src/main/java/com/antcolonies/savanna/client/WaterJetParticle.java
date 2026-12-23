package com.antcolonies.savanna.client;

import com.antcolonies.savanna.registry.SavannaParticles;
import com.mojang.blaze3d.vertex.VertexConsumer;

import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.client.renderer.BiomeColors;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.Vec3;

/**
 * Water thrown through the air, drawn as solid little boxes lying along their flight: a {@link Piece} of a stream or a loose {@link Bead}. Made by
 * {@link WaterJet}. The picture is grey; the colour is the biome's water, paled towards white as thin water is.
 */
abstract class WaterJetParticle extends TextureSheetParticle {
    /** How far the biome's water colour is paled (0 its own, 1 white), for the darker and the lighter bits (my picks). */
    private static final float PALE = 0.45F, PALER = 0.75F;
    private static final Vec3 UP = new Vec3(0, 1, 0), EAST = new Vec3(1, 0, 0);
    private static SpriteSet sprites;

    final float half;

    private WaterJetParticle(ClientLevel level, Vec3 at, float half, boolean light) {
        super(level, at.x, at.y, at.z);
        this.half = half;
        setSize(half * 2, half * 2);
        pickSprite(sprites);
        int water = BiomeColors.getAverageWaterColor(level, BlockPos.containing(at));
        float pale = light ? PALER : PALE;
        setColor(Mth.lerp(pale, (water >> 16 & 255) / 255F, 1), Mth.lerp(pale, (water >> 8 & 255) / 255F, 1), Mth.lerp(pale, (water & 255) / 255F, 1));
        alpha = 0.9F;
    }

    /** The pictures are loaded (they are signed up with the particle type before any world is). */
    static boolean ready() {
        return sprites != null;
    }

    /** Signs up the picture; the {@code /particle} command gives a loose drop. */
    static ParticleProvider<SimpleParticleType> pictures(SpriteSet set) {
        sprites = set;
        return (type, level, x, y, z, xd, yd, zd) -> new Bead(level, new Vec3(x, y, z), new Vec3(xd, yd, zd), 0.045F, true);
    }

    @Override
    public ParticleRenderType getRenderType() {
        return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT;
    }

    /** A box from {@code tail} to {@code head}. */
    final void box(VertexConsumer buffer, Camera camera, Vec3 tail, Vec3 head, float partialTicks) {
        Vec3 middle = tail.add(head).scale(0.5).subtract(camera.getPosition()), way = head.subtract(tail);
        double length = way.length();
        if (length < 1.0E-4) {
            return;
        }
        Vec3 d = way.scale(1 / length), side = d.cross(Math.abs(d.y) > 0.99 ? EAST : UP).normalize(), up = side.cross(d);
        Vec3 l = d.scale(length / 2), s = side.scale(half), u = up.scale(half);
        int light = getLightColor(partialTicks);
        face(buffer, middle, s, l, u, side.y, light);
        face(buffer, middle, s.reverse(), l.reverse(), u, -side.y, light);
        face(buffer, middle, u, l, s.reverse(), up.y, light);
        face(buffer, middle, u.reverse(), l, s, -up.y, light);
        face(buffer, middle, l, u, s, d.y, light);
        face(buffer, middle, l.reverse(), s, u, -d.y, light);
    }

    /** One side of the box, {@code out} from its middle; {@code a} cross {@code b} points out. The more it looks up, the lighter. */
    private void face(VertexConsumer buffer, Vec3 middle, Vec3 out, Vec3 a, Vec3 b, double upward, int light) {
        float shade = (float) (0.85 + 0.15 * upward);
        Vec3 m = middle.add(out);
        corner(buffer, m.subtract(a).subtract(b), getU0(), getV1(), shade, light);
        corner(buffer, m.add(a).subtract(b), getU1(), getV1(), shade, light);
        corner(buffer, m.add(a).add(b), getU1(), getV0(), shade, light);
        corner(buffer, m.subtract(a).add(b), getU0(), getV0(), shade, light);
    }

    private void corner(VertexConsumer buffer, Vec3 at, float u, float v, float shade, int light) {
        buffer.addVertex((float) at.x, (float) at.y, (float) at.z).setUv(u, v).setColor(rCol * shade, gCol * shade, bCol * shade, alpha).setLight(light);
    }

    /**
     * A length of a stream: the water that left within a part of a tick. The next one follows on where it ends, so a squirt called every tick is one
     * unbroken stream. It comes out of the start and goes into the end: nothing of it is ever drawn before the one or past the other.
     */
    static final class Piece extends WaterJetParticle {
        private final WaterArc arc;
        private final double lead, length;

        /** It leaves {@code lead} ticks from now and is {@code length} ticks of flight long. */
        Piece(ClientLevel level, WaterArc arc, double lead, double length, float half, boolean light) {
            super(level, arc.from(), half, light);
            this.arc = arc;
            this.lead = lead;
            this.length = length;
            hasPhysics = false;
            lifetime = Mth.ceil(arc.ticks() + lead + length);
        }

        @Override
        public void tick() {
            if (++age >= lifetime) {
                remove();
                return;
            }
            Vec3 at = arc.at(Mth.clamp(age - lead - length / 2, 0, arc.ticks()));
            setPos(at.x, at.y, at.z);
        }

        @Override
        public void render(VertexConsumer buffer, Camera camera, float partialTicks) {
            double head = age + partialTicks - lead, tail = head - length;
            if (head > 0 && tail < arc.ticks()) {
                box(buffer, camera, arc.at(Math.max(0, tail)), arc.at(Math.min(arc.ticks(), head)), partialTicks);
            }
        }
    }

    /** A loose drop: it flies and falls, and where it lands it may splash: two crumbs hop off the ground, a ring spreads on water. */
    static final class Bead extends WaterJetParticle {
        private final boolean splashes;

        Bead(ClientLevel level, Vec3 at, Vec3 speed, float half, boolean splashes) {
            super(level, at, half, level.random.nextFloat() < 0.4F);
            this.splashes = splashes;
            setParticleSpeed(speed.x, speed.y, speed.z);
            gravity = (float) (WaterArc.PULL / 0.04);
            lifetime = 60;
        }

        @Override
        public void tick() {
            super.tick();
            if (removed) {
                return;
            }
            BlockPos here = BlockPos.containing(x, y, z);
            FluidState fluid = level.getFluidState(here);
            double top = here.getY() + fluid.getHeight(level, here);
            if (!fluid.isEmpty() && y <= top) {
                remove();
                if (splashes && fluid.is(FluidTags.WATER)) {
                    Minecraft.getInstance().particleEngine.createParticle(SavannaParticles.KOPJE_POOL_RIPPLE.get(), x, top + 0.02, z, 0, 0, 0);
                }
            } else if (onGround) {
                remove();
                for (int i = 0; splashes && i < 2; i++) {
                    Vec3 hop = new Vec3((random.nextDouble() - 0.5) * 0.12, 0.08 + random.nextDouble() * 0.06, (random.nextDouble() - 0.5) * 0.12);
                    Minecraft.getInstance().particleEngine.add(new Bead(level, new Vec3(x, y + 0.02, z), hop, half * 0.55F, false));
                }
            }
        }

        @Override
        public void render(VertexConsumer buffer, Camera camera, float partialTicks) {
            Vec3 head = new Vec3(Mth.lerp(partialTicks, xo, x), Mth.lerp(partialTicks, yo, y) + half, Mth.lerp(partialTicks, zo, z));
            Vec3 speed = new Vec3(xd, yd, zd);
            double fast = speed.length(), stretch = Math.max(half * 2, fast * 0.5);
            box(buffer, camera, head.subtract(fast < 1.0E-3 ? UP.scale(stretch) : speed.scale(stretch / fast)), head, partialTicks);
        }
    }
}
