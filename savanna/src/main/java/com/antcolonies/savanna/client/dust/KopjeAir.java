package com.antcolonies.savanna.client.dust;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import com.antcolonies.savanna.registry.SavannaParticles;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.phys.Vec3;

/**
 * The rocky steppe's air in the game ({@code docs/plans/rocky-steppe.md}, step 6): {@link SteppeAir} moved on each tick round this player with the
 * hour, the rain and the Particles setting, what it lets go made into Minecraft's particles (Neon's, and Minecraft's own water drip, which hangs,
 * falls and splashes), and a {@link SunbeamParticle} kept up for each sunbeam it has found. {@link ThornveldAir} ticks it, and its voices hear the steppe through {@link #land()} and {@link #open()}.
 */
final class KopjeAir {
    private static final SteppeAir AIR = new SteppeAir(new Random());
    private static final LevelSteppe LAND = new LevelSteppe();
    private static final List<Particle> SHIMMER = new ArrayList<>(), RIPPLES = new ArrayList<>(), MIDGES = new ArrayList<>();
    private static final SteppeAir.Up UP = new SteppeAir.Up();
    /** Ticks since the rain stopped (long ago to begin with). */
    private static int sinceRain = SteppeAir.WET_FOR;

    private KopjeAir() {
    }

    static void clear() {
        LAND.begin(null); // (or the world left stays in memory)
        SHIMMER.clear();
        RIPPLES.clear();
        MIDGES.clear();
        sinceRain = SteppeAir.WET_FOR;
    }

    static LevelSteppe land() {
        return LAND;
    }

    /** Minecraft threw its particles away (a resource reload): those kept here will never die by themselves. */
    static void forget() {
        SHIMMER.clear();
        RIPPLES.clear();
        MIDGES.clear();
    }

    /**
     * How much of the steppe is round the player for its sounds: 1 on the land, while it was met in the last 5 seconds; down
     * in a cavern or a grotto less and less with the daylight that reaches there (the same by night), none where none does
     * (before, the plain's wind blew as loud in the deepest cave under it, review R19-1).
     */
    static double open(ClientLevel level, Vec3 eye) {
        return AIR.near() ? Math.min(1, level.getBrightness(net.minecraft.world.level.LightLayer.SKY, net.minecraft.core.BlockPos.containing(eye)) / 10.0) : 0;
    }

    /** {@code wanted}: by the Particles setting, 1 for All, half for Decreased, 0 for Minimal. */
    static void tick(ClientLevel level, Vec3 eye, double wx, double wz, double gust, double wanted) {
        double rain = level.getRainLevel(1), dry = 1 - rain;
        sinceRain = rain > 0.4 ? 0 : Math.min(sinceRain + 1, SteppeAir.WET_FOR);
        UP.shimmer = alive(SHIMMER);
        UP.ripples = alive(RIPPLES);
        UP.midges = alive(MIDGES);
        long day = level.getDayTime();
        LAND.begin(level);
        double clear = rain > 0.05 || level.isThundering() ? 0 : 1;
        AIR.tick(LAND, new Out(level), UP, eye.x, eye.y, eye.z, wx, wz, gust, wanted * clear * SteppeAir.shimmer(day), wanted,
                wanted * dry * dry * SteppeAir.midges(day), wanted > 0, wanted, SteppeAir.wet(sinceRain));
    }

    private static int alive(List<Particle> up) {
        up.removeIf(p -> !p.isAlive());
        return up.size();
    }

    private record Out(ClientLevel level) implements SteppeAir.Out {
        @Override
        public void shimmer(double x, double y, double z) {
            let(SHIMMER, SavannaParticles.KOPJE_HEAT_SHIMMER.get(), x, y, z, 0, 0);
        }

        @Override
        public void ripple(double x, double y, double z) {
            let(RIPPLES, SavannaParticles.KOPJE_POOL_RIPPLE.get(), x, y + 0.01, z, 0, 0);
        }

        @Override
        public void midge(double x, double y, double z) {
            let(MIDGES, SavannaParticles.KOPJE_POOL_MIDGE.get(), x, y, z, 0, 0);
        }

        @Override
        public void drip(double x, double y, double z) {
            let(null, ParticleTypes.DRIPPING_DRIPSTONE_WATER, x, y, z, 0, 0);
        }
    }

    private static void let(List<Particle> up, ParticleOptions type, double x, double y, double z, double vx, double vz) {
        Particle p = Minecraft.getInstance().particleEngine.createParticle(type, x, y, z, vx, 0, vz);
        if (p != null && up != null) {
            up.add(p);
        }
    }
}
