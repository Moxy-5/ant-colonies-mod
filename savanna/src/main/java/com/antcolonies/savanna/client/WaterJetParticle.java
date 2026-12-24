package com.antcolonies.savanna.client;

import java.util.function.Supplier;

import javax.annotation.Nullable;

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
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * One bit of blown water, or mud ({@link WaterJet}): a little box lying along its flight. A rope tears into drops, a drop falls and
 * splashes where it lands, mist hangs and fades. Its colours are the films', with a little of the biome's water in them.
 */
final class WaterJetParticle extends TextureSheetParticle {
    /** Its spread, half its size (blocks, for a bull) and its pace (a share of the water's), from least to most. */
    enum Kind {
        ROPE(0.06, 0.03, 0.072, 0.88, 1.06), DROP(0.18, 0.011, 0.036, 0.5, 1.08), MIST(0.19, 0.06, 0.22, 0.35, 0.98);

        final double spread, small, large, slow, quick;

        Kind(double spread, double small, double large, double slow, double quick) {
            this.spread = spread;
            this.small = small;
            this.large = large;
            this.slow = slow;
            this.quick = quick;
        }
    }

    /** The fall's pull (blocks a tick, each tick). */
    private static final double PULL = 0.034;
    /** The films' three waters, each its top, its sides and its underside; and how much of the biome's water is in them (my pick). */
    private static final int[][] TONES = {{0xFFFFFF, 0xEAF6FF, 0xC4E2F5}, {0xF2FBFF, 0xD2ECFB, 0xA3D0EC}, {0xDFF3FF, 0xB4DCF3, 0x86BFE2}};
    private static final float BIOME = 0.12F;
    private static final Vec3 UP = new Vec3(0, 1, 0), EAST = new Vec3(1, 0, 0);
    private static SpriteSet sprites;

    private Kind kind;
    private final int[] tone;
    private final WaterJet.Stuff stuff;
    /** Part of a lump that is carried: where the trunk's tip is in the frame drawn now (null: the lump is thrown), and its place on it. */
    @Nullable
    private Supplier<Vec3> tip;
    private Vec3 onTip;
    private final int water;
    private float half;
    private final double size, tears;
    @Nullable
    private final Vec3 mouth;
    @Nullable
    private final WaterJet.Back back;
    /** Thrown up by another bit: it does not splash again. */
    private final boolean second;

    WaterJetParticle(ClientLevel level, Vec3 at, Vec3 speed, float half, Kind kind, double size, WaterJet.Stuff stuff, @Nullable Vec3 mouth, @Nullable WaterJet.Back back, boolean second) {
        super(level, at.x, at.y, at.z);
        this.half = half;
        this.kind = kind;
        this.size = size;
        this.stuff = stuff;
        this.mouth = mouth;
        this.back = back;
        this.second = second;
        hasPhysics = false;                                  // (its own small check of what it lands on: Minecraft's costs ten times that)
        setSize(half * 2, half * 2);
        setParticleSpeed(speed.x, speed.y, speed.z);
        pickSprite(sprites);
        water = BiomeColors.getAverageWaterColor(level, BlockPos.containing(at));
        tone = stuff.mud() ? stuff.tones() : TONES[kind == Kind.MIST ? 0 : random.nextInt(TONES.length)];
        alpha = kind == Kind.MIST ? 0.2F : stuff.mud() ? 1.0F : 0.92F;
        lifetime = kind == Kind.MIST ? 7 + random.nextInt(9) : 70;
        tears = 1.4 + random.nextDouble() * 3.4;
    }

    WaterJetParticle held(Supplier<Vec3> tip, Vec3 onTip) {
        this.tip = tip;
        this.onTip = onTip;
        return this;
    }

    /** The pictures are loaded (they are signed up with the particle type before any world is). */
    static boolean ready() {
        return sprites != null;
    }

    /** Signs up the picture; the {@code /particle} command gives a loose drop. */
    static ParticleProvider<SimpleParticleType> pictures(SpriteSet set) {
        sprites = set;
        return (type, level, x, y, z, xd, yd, zd) -> new WaterJetParticle(level, new Vec3(x, y, z), new Vec3(xd, yd, zd), 0.045F, Kind.DROP, 1, WaterJet.Stuff.WATER, null, null, false);
    }

    @Override
    public ParticleRenderType getRenderType() {
        return kind == Kind.MIST ? SunbeamParticle.GLOW : ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT;     // (mist hides nothing behind it)
    }

    @Override
    public void tick() {
        xo = x;
        yo = y;
        zo = z;
        if (++age >= lifetime) {
            remove();
            return;
        }
        if (tip != null) {
            Vec3 now = tip.get();
            if (now == null) {
                remove();
            } else {
                setPos(now.x, now.y, now.z);
            }
            return;
        }
        boolean mist = kind == Kind.MIST;
        double fast = Math.sqrt(xd * xd + yd * yd + zd * zd), wide = Math.max(0.0125, half / size);
        double keeps = mist ? 0.83 : Math.max(0.6, 1 - 0.00151 / wide * fast);        // small and fast it is slowed most
        xd *= keeps;
        yd = yd * keeps - PULL * size * (mist ? 0.22 : 1);
        zd *= keeps;
        Vec3 from = new Vec3(x, y, z), to = from.add(xd, yd, zd);
        if (kind == Kind.ROPE && age > tears) {
            bits(from, 2, 0.62F, 0.04, new Vec3(xd, yd, zd), false);
            kind = Kind.DROP;
            half *= 0.75F;
        }
        if (mouth != null && drunk(from, to)) {
            return;
        }
        if (back != null && back.holds(to)) {
            splash(new Vec3(to.x, back.at().y + back.high() + 0.02, to.z));
            return;
        }
        setPos(to.x, to.y, to.z);
        land(to);
    }

    /** Into the mouth: most goes down, some spatters off the tongue; what misses it bursts on the lips and cheeks. */
    private boolean drunk(Vec3 from, Vec3 to) {
        Vec3 step = to.subtract(from);
        double along = Mth.clamp(mouth.subtract(from).dot(step) / Math.max(1.0E-9, step.lengthSqr()), 0, 1);
        double near = from.add(step.scale(along)).distanceTo(mouth), reach = 0.225 * size;
        boolean in = near < reach, missed = !in && !second && to.y > mouth.y + 0.1 * size && to.distanceTo(mouth) < size;
        if (!in && !missed) {
            return false;
        }
        remove();
        if (kind != Kind.MIST && !second && random.nextFloat() < (in ? 0.3F : 0.6F)) {
            bits(in ? mouth : new Vec3(to.x, mouth.y, to.z), 2, 0.7F, 0.08, new Vec3(0, -0.035 * size, 0), true);
        }
        return true;
    }

    private void land(Vec3 at) {
        BlockPos here = BlockPos.containing(at);
        BlockState state = level.getBlockState(here);
        if (state.isAir()) {
            return;
        }
        FluidState fluid = state.getFluidState();
        if (!fluid.isEmpty()) {
            double top = here.getY() + fluid.getHeight(level, here);
            if (at.y <= top) {
                remove();
                if (fluid.is(FluidTags.WATER) && kind != Kind.MIST && random.nextInt(4) == 0) {
                    Minecraft.getInstance().particleEngine.createParticle(SavannaParticles.KOPJE_POOL_RIPPLE.get(), at.x, top + 0.02, at.z, 0, 0, 0);
                }
            }
            return;
        }
        VoxelShape shape = state.getCollisionShape(level, here);
        if (!shape.isEmpty() && at.y <= here.getY() + shape.max(net.minecraft.core.Direction.Axis.Y)) {
            splash(new Vec3(at.x, here.getY() + shape.max(net.minecraft.core.Direction.Axis.Y) + 0.02, at.z));
        }
    }

    private void splash(Vec3 at) {
        remove();
        if (!second && kind != Kind.MIST && half > 0.016 * size && random.nextFloat() < (stuff.mud() ? 0.12F : 0.45F)) {     // (mud sticks)
            bits(at, 1 + random.nextInt(2), 0.6F, 0.045, new Vec3(xd * 0.22, (0.06 + random.nextDouble() * 0.09) * size, zd * 0.22), true);
        }
    }

    private void bits(Vec3 at, int many, float share, double thrown, Vec3 way, boolean last) {
        double by = thrown * size;
        for (int i = 0; i < many; i++) {
            Vec3 v = way.add(random.nextGaussian() * by, random.nextGaussian() * by, random.nextGaussian() * by);
            WaterJet.add(new WaterJetParticle(level, at, v, Math.max(0.012F, half * share * (0.7F + random.nextFloat() * 0.5F)), Kind.DROP, size, stuff, last ? null : mouth, last ? null : back, last));
        }
    }

    @Override
    public void render(VertexConsumer buffer, Camera camera, float partialTicks) {
        Vec3 at = new Vec3(Mth.lerp(partialTicks, xo, x), Mth.lerp(partialTicks, yo, y), Mth.lerp(partialTicks, zo, z));
        if (tip != null) {
            at = tip.get();
            if (at == null) {
                return;
            }
            at = at.add(onTip);
        }
        double thick = half, longer = 0;
        Vec3 way = UP;
        if (kind == Kind.MIST) {
            double f = Math.min(1, (age + partialTicks) / lifetime);
            thick = half * Math.min(1, 0.35 + 3 * f) * Math.pow(1 - f, 0.6);
        } else {
            Vec3 speed = new Vec3(xd, yd, zd);
            double fast = speed.length();
            if (fast > 1.0E-3) {
                way = speed.scale(1 / fast);
                longer = fast * (kind == Kind.ROPE ? 0.28 : 0.1);         // drawn out along its flight, thinner as it is longer
            }
            thick *= 0.85;
        }
        Vec3 l = way.scale(half * (kind == Kind.MIST ? thick / half : 1) + longer);
        box(buffer, camera, at.subtract(l), at.add(l), thick, partialTicks);
    }

    /** A box from {@code tail} to {@code head}. */
    private void box(VertexConsumer buffer, Camera camera, Vec3 tail, Vec3 head, double thick, float partialTicks) {
        Vec3 middle = tail.add(head).scale(0.5).subtract(camera.getPosition()), way = head.subtract(tail);
        double length = way.length();
        if (length < 1.0E-4) {
            return;
        }
        Vec3 d = way.scale(1 / length), side = d.cross(Math.abs(d.y) > 0.99 ? EAST : UP).normalize(), up = side.cross(d);
        Vec3 l = d.scale(length / 2), s = side.scale(thick), u = up.scale(thick);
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
        int c = tone[upward > 0.35 ? 0 : upward < -0.35 ? 2 : 1];
        float r = part(c, 16), g = part(c, 8), bl = part(c, 0);
        Vec3 m = middle.add(out);
        corner(buffer, m.subtract(a).subtract(b), getU0(), getV1(), r, g, bl, light);
        corner(buffer, m.add(a).subtract(b), getU1(), getV1(), r, g, bl, light);
        corner(buffer, m.add(a).add(b), getU1(), getV0(), r, g, bl, light);
        corner(buffer, m.subtract(a).add(b), getU0(), getV0(), r, g, bl, light);
    }

    /** A tone's red, green or blue with a little of the biome's water in it. */
    private float part(int c, int shift) {
        return stuff.mud() ? (c >> shift & 255) / 255F : Mth.lerp(BIOME, (c >> shift & 255) / 255F, (water >> shift & 255) / 255F);
    }

    private void corner(VertexConsumer buffer, Vec3 at, float u, float v, float r, float g, float b, int light) {
        buffer.addVertex((float) at.x, (float) at.y, (float) at.z).setUv(u, v).setColor(r, g, b, alpha).setLight(light);
    }
}
