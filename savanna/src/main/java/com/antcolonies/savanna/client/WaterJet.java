package com.antcolonies.savanna.client;

import com.antcolonies.savanna.registry.SavannaParticles;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;

/**
 * Water an animal sucks up, squirts, dribbles or showers, between plain places in the world: it knows no animal. Only for each player's own computer
 * (never load it on a server). Call each once a client tick while the water runs; strengths and amounts go from 0 (nothing) to 1 (full).
 *
 * <p>What a call makes at most, at the Particles setting All: {@link #squirt} 3, {@link #dribble} 2, {@link #spray} 6, {@link #suck} 2. About half at
 * Decreased (the stream stays whole), nothing at Minimal or further than {@link #SEEN} blocks from the camera.
 */
public final class WaterJet {
    private static final double SEEN = 48.0;

    private WaterJet() {
    }

    /** An unbroken stream that bows from one place to the other and ends there (into a mouth: nothing falls past it; add a {@link #dribble} for that). */
    public static void squirt(ClientLevel level, Vec3 from, Vec3 to, float strength) {
        double share = share(from);
        if (share == 0 || strength <= 0) {
            return;
        }
        RandomSource random = level.random;
        float force = Math.min(1, strength), half = 0.04F + 0.03F * force;
        WaterArc arc = WaterArc.between(from, to, force);
        // (each a little longer than its share of the tick, so the stream stays whole while the ends move; light after dark, so it is seen to run)
        if (share < 1) {
            add(new WaterJetParticle.Piece(level, arc, 0, 1.1, uneven(random, half), random.nextBoolean()));
            return;
        }
        add(new WaterJetParticle.Piece(level, arc, 0, 0.55, uneven(random, half), true));
        add(new WaterJetParticle.Piece(level, arc, 0.5, 0.55, uneven(random, half), false));
        // (a thin thread beside it, on its own bow)
        WaterArc stray = WaterArc.between(from, to.add(about(random, 0.03 + 0.02 * from.distanceTo(to))), force * 0.8);
        add(new WaterJetParticle.Piece(level, stray, random.nextDouble() * 0.6, 0.4, half * 0.45F, true));
    }

    /** Drops falling from a mouth or a trunk's tip, each with a small splash where it lands. */
    public static void dribble(ClientLevel level, Vec3 at, float amount) {
        RandomSource random = level.random;
        for (int i = count(random, 2 * Mth.clamp(amount, 0, 1) * share(at)); i > 0; i--) {
            add(new WaterJetParticle.Bead(level, at.add(about(random, 0.06)), about(random, 0.02), uneven(random, 0.04F), true));
        }
    }

    /** A wide fan of drops thrown along {@code direction} (its length does not matter), as for a shower over the back; a third of them splash. */
    public static void spray(ClientLevel level, Vec3 from, Vec3 direction, float strength) {
        double share = share(from);
        if (share == 0 || strength <= 0 || direction.lengthSqr() < 1.0E-8) {
            return;
        }
        RandomSource random = level.random;
        float force = Math.min(1, strength);
        Vec3 way = direction.normalize();
        Vec3 side = way.cross(Math.abs(way.y) > 0.99 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0)).normalize(), up = side.cross(way);
        for (int i = count(random, (2 + 4 * force) * share); i > 0; i--) {
            double speed = (0.22 + 0.2 * force) * (0.75 + 0.5 * random.nextDouble());
            Vec3 thrown = way.add(side.scale((random.nextDouble() - 0.5) * 1.1)).add(up.scale((random.nextDouble() - 0.5) * 0.4)).scale(speed);
            add(new WaterJetParticle.Bead(level, from, thrown, uneven(random, 0.045F), random.nextInt(3) == 0));
        }
    }

    /** Rings and bubbles where a tip sucks at the water; {@code surface} is on the water's top. */
    public static void suck(ClientLevel level, Vec3 surface) {
        double share = share(surface);
        RandomSource random = level.random;
        if (random.nextDouble() < 0.25 * share) {
            Minecraft.getInstance().particleEngine.createParticle(SavannaParticles.KOPJE_POOL_RIPPLE.get(), surface.x, surface.y + 0.02, surface.z, 0, 0, 0);
        }
        if (random.nextDouble() < 0.6 * share) {
            Vec3 at = surface.add(about(random, 0.15));
            Minecraft.getInstance().particleEngine.createParticle(ParticleTypes.BUBBLE, at.x, surface.y - 0.12, at.z, 0, 0.1, 0);
        }
    }

    /** How much of the water is drawn: by the player's Particles setting, and none far from the camera. */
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

    /** A whole number of drops that comes to {@code wanted} on average. */
    private static int count(RandomSource random, double wanted) {
        return Mth.floor(wanted + random.nextDouble());
    }

    private static float uneven(RandomSource random, float half) {
        return half * (0.85F + random.nextFloat() * 0.3F);
    }

    /** Somewhere within so much of nothing, each way. */
    private static Vec3 about(RandomSource random, double reach) {
        return new Vec3((random.nextDouble() * 2 - 1) * reach, (random.nextDouble() * 2 - 1) * reach, (random.nextDouble() * 2 - 1) * reach);
    }

    private static void add(WaterJetParticle particle) {
        Minecraft.getInstance().particleEngine.add(particle);
    }
}
