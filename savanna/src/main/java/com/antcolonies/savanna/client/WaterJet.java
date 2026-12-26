package com.antcolonies.savanna.client;

import javax.annotation.Nullable;

import com.antcolonies.savanna.client.WaterJetParticle.Kind;
import com.antcolonies.savanna.registry.SavannaParticles;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;

/**
 * Water (or mud, {@link Stuff}) blown out of a trunk at speed: it bursts from two nostrils as a cone, thick ropes lead and tear into drops, a white
 * veil of mist hangs behind, and where it lands it splashes. The look, and most of the numbers, are the films'
 * ({@code tools/water_spray.py}); the game makes about half as many bits. It knows no animal. Only for each
 * player's own computer. Call it once a client tick while the water runs.
 */
public final class WaterJet {
    /** Under this strength it does not blow, it only drips. */
    public static final float DRIPS = 0.1F;
    private static final double SEEN = 64.0;
    /** Bits a tick at full strength and the Particles setting All (half at Decreased, none at Minimal). */
    private static final double ROPES = 12, DROPS = 30, MIST = 14;

    private WaterJet() {
    }

    /**
     * What is blown: water, or mud in the colour of its soil (top, sides, underside; null: water's own). Mud goes in clods and
     * spatter, wider and slower, with no mist, and what it lands on it sticks to.
     */
    public record Stuff(@Nullable int[] tones) {
        public static final Stuff WATER = new Stuff(null);

        public static Stuff mud(int rgb) {
            return new Stuff(new int[] {shade(rgb, 1.1F), shade(rgb, 0.85F), shade(rgb, 0.6F)});
        }

        public boolean mud() {
            return tones != null;
        }

        private static int shade(int rgb, float by) {
            int r = Math.min(255, (int) ((rgb >> 16 & 255) * by)), g = Math.min(255, (int) ((rgb >> 8 & 255) * by)), b = Math.min(255, (int) ((rgb & 255) * by));
            return r << 16 | g << 8 | b;
        }
    }

    /**
     * The back the water lands on: an animal's, standing at a place and facing a way. All in blocks: how high it is, half its
     * width, and how far it goes ahead of its middle and behind.
     */
    public record Back(Vec3 at, float yaw, double high, double half, double ahead, double behind) {
        /** Whether a place is in it, no deeper than a little under its top. */
        boolean holds(Vec3 p) {
            double over = p.y - at.y - high;
            if (over > 0 || over < -0.7) {
                return false;
            }
            double sin = Math.sin(yaw * Mth.DEG_TO_RAD), cos = Math.cos(yaw * Mth.DEG_TO_RAD), dx = p.x - at.x, dz = p.z - at.z;
            double forward = -dx * sin + dz * cos;
            return Math.abs(dx * cos + dz * sin) < half && forward < ahead && forward > -behind;
        }
    }

    /**
     * One tick of it.
     *
     * @param was   where the tip was a tick ago (the water leaves all along the way from there)
     * @param speed blocks a tick at full strength
     * @param tight 1 the full cone, less a narrower one
     * @param size  the animal's size: 1 a bull elephant
     * @param stuff water or mud
     * @param mouth a mouth that drinks it, or none
     * @param back  a back it splashes on, or none
     */
    public static void blow(ClientLevel level, Vec3 was, Vec3 tip, Vec3 way, float hard, double speed, double tight, double size, Stuff stuff, @Nullable Vec3 mouth, @Nullable Back back) {
        double share = share(tip);
        if (share == 0) {
            return;
        }
        RandomSource r = level.random;
        Vec3 side = way.cross(Math.abs(way.y) > 0.97 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0)).normalize(), up = side.cross(way);
        boolean drips = hard < DRIPS;
        // the breath surges and the stream whips: fast water runs into slow and bunches into clumps
        double t = level.getGameTime() / 20.0;
        for (Kind kind : Kind.values()) {
            if ((drips || stuff.mud()) && kind == Kind.MIST) {
                continue;
            }
            double many = switch (kind) {
                case ROPE -> ROPES;
                case DROP -> DROPS;
                case MIST -> MIST;
            };
            for (int i = Mth.floor(many * hard * share * (drips ? 1.6 : 1) + r.nextDouble()); i > 0; i--) {
                double part = r.nextDouble(), s = t + part / 20.0;
                double surge = 1 + 0.13 * Math.sin(s * 47) + 0.09 * Math.sin(s * 83 + 1);
                int nostril = r.nextBoolean() ? 1 : -1;
                double wide = tight * (!stuff.mud() ? kind.spread : kind == Kind.ROPE ? 0.15 : 0.26);
                double a = 0.05 * Math.sin(s * 31) + 0.03 * Math.sin(s * 71) + wide * r.nextGaussian() + nostril * 0.035;
                double b = 0.05 * Math.sin(s * 37 + 2) + 0.03 * Math.sin(s * 59) + wide * r.nextGaussian();
                double fast = speed * (drips ? 0.05 : 0.55 + 0.45 * hard) * surge * Mth.lerp(r.nextDouble(), stuff.mud() ? 0.45 : kind.slow, kind.quick);
                Vec3 v = way.add(side.scale(a)).add(up.scale(b)).normalize().scale(fast).add(tip.subtract(was).scale(0.5));
                // (part of a tick on its way already, so a tick's water is a stream and not a clump)
                Vec3 at = was.lerp(tip, 1 - part).add(side.scale(nostril * 0.056 * size)).add(v.scale(part));
                double half = size * Mth.lerp(Math.pow(r.nextDouble(), 2.2), kind.small, kind.large) * (stuff.mud() ? 1.9 : 1);
                add(new WaterJetParticle(level, at, v, (float) half, kind, size, stuff, mouth, back, false));
            }
        }
    }

    /** Rings and bubbles where a tip sucks at the water. */
    public static void suck(ClientLevel level, Vec3 surface) {
        double share = share(surface);
        RandomSource random = level.random;
        if (random.nextDouble() < 0.25 * share) {
            Minecraft.getInstance().particleEngine.createParticle(SavannaParticles.KOPJE_POOL_RIPPLE.get(), surface.x, surface.y + 0.02, surface.z, 0, 0, 0);
        }
        if (random.nextDouble() < 0.6 * share) {
            Minecraft.getInstance().particleEngine.createParticle(ParticleTypes.BUBBLE, surface.x + (random.nextDouble() - 0.5) * 0.3, surface.y - 0.15,
                    surface.z + (random.nextDouble() - 0.5) * 0.3, 0, 0.1, 0);
        }
    }

    /** A slow ring on the water where something rests on it or drinks from it. */
    public static void ring(ClientLevel level, Vec3 surface) {
        if (level.random.nextDouble() < 0.16 * share(surface)) {
            Minecraft.getInstance().particleEngine.createParticle(SavannaParticles.KOPJE_POOL_RIPPLE.get(), surface.x, surface.y + 0.02, surface.z, 0, 0, 0);
        }
    }

    /** About so many loose drops this tick from a place that moves so fast (blocks a tick). */
    public static void drip(ClientLevel level, Vec3 at, Vec3 moves, double many, double size) {
        RandomSource r = level.random;
        for (int i = Mth.floor(many * share(at) + r.nextDouble()); i > 0; i--) {
            Vec3 from = at.add(r.nextGaussian() * 0.06 * size, 0, r.nextGaussian() * 0.06 * size);
            Vec3 v = moves.scale(0.8).add(r.nextGaussian() * 0.045 * size, r.nextGaussian() * 0.03 * size, r.nextGaussian() * 0.045 * size);
            add(new WaterJetParticle(level, from, v, (float) (size * Mth.lerp(r.nextDouble(), 0.03, 0.07)), Kind.DROP, size, Stuff.WATER, null, null, true));
        }
    }

    /** A lump of mud in a trunk's tip: it goes with it till {@code tip} says it is thrown (null). */
    public static void lump(ClientLevel level, Vec3 at, java.util.function.Supplier<Vec3> tip, double size, Stuff stuff) {
        RandomSource r = level.random;
        for (int i = Mth.floor(9 * share(at) + r.nextDouble()); i > 0; i--) {
            Vec3 on = new Vec3(r.nextGaussian() * 0.075 * size, r.nextGaussian() * 0.075 * size, r.nextGaussian() * 0.075 * size);
            add(new WaterJetParticle(level, at, Vec3.ZERO, (float) (size * Mth.lerp(r.nextDouble(), 0.06, 0.14)), Kind.ROPE, size, stuff, null, null, true).held(tip, on));
        }
    }

    /** How much of the water is made: by the player's Particles setting, and none far from the camera. */
    private static double share(Vec3 at) {
        Minecraft mc = Minecraft.getInstance();
        if (!WaterJetParticle.ready() || mc.gameRenderer.getMainCamera().getPosition().distanceToSqr(at) > SEEN * SEEN) {
            return 0;
        }
        return switch (mc.options.particles().get()) {
            case ALL -> 1;
            case DECREASED -> 0.5;
            case MINIMAL -> 0;
        };
    }

    static void add(WaterJetParticle particle) {
        Minecraft.getInstance().particleEngine.add(particle);
    }
}
