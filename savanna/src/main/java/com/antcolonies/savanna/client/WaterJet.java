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
 * Water blown out of a trunk at speed: it bursts from two nostrils as a cone, thick ropes lead and tear into drops, a white
 * veil of mist hangs behind, and where it lands it splashes. The look, and most of the numbers, are the films'
 * ({@code tools/water_spray.py}); the game makes about a third as many bits, a little bigger. It knows no animal. Only for each
 * player's own computer. Call it once a client tick while the water runs.
 */
public final class WaterJet {
    /** Under this strength it does not blow, it only drips. */
    public static final float DRIPS = 0.1F;
    private static final double SEEN = 64.0;
    /** Bits a tick at full strength and the Particles setting All (half at Decreased, none at Minimal). */
    private static final double ROPES = 9, DROPS = 20, MIST = 9;

    private WaterJet() {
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
     * @param mouth a mouth that drinks it, or none
     * @param back  a back it splashes on, or none
     */
    public static void blow(ClientLevel level, Vec3 was, Vec3 tip, Vec3 way, float hard, double speed, double tight, double size, @Nullable Vec3 mouth, @Nullable Back back) {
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
            if (drips && kind == Kind.MIST) {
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
                double a = 0.05 * Math.sin(s * 31) + 0.03 * Math.sin(s * 71) + tight * kind.spread * r.nextGaussian() + nostril * 0.035;
                double b = 0.05 * Math.sin(s * 37 + 2) + 0.03 * Math.sin(s * 59) + tight * kind.spread * r.nextGaussian();
                double fast = speed * (drips ? 0.05 : 0.55 + 0.45 * hard) * surge * Mth.lerp(r.nextDouble(), kind.slow, kind.quick);
                Vec3 v = way.add(side.scale(a)).add(up.scale(b)).normalize().scale(fast).add(tip.subtract(was).scale(0.5));
                // (part of a tick on its way already, so a tick's water is a stream and not a clump)
                Vec3 at = was.lerp(tip, 1 - part).add(side.scale(nostril * 0.056 * size)).add(v.scale(part));
                add(new WaterJetParticle(level, at, v, (float) (size * Mth.lerp(Math.pow(r.nextDouble(), 2.2), kind.small, kind.large)), kind, size, mouth, back, false));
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
