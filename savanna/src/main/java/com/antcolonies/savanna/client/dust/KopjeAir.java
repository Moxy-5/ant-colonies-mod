package com.antcolonies.savanna.client.dust;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import com.antcolonies.savanna.client.SunbeamParticle;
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
    private static final it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap<SunbeamParticle> BEAMS = new it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap<>();
    private static final SteppeAir.Up UP = new SteppeAir.Up();
    /** Ticks since the rain stopped (long ago to begin with). */
    private static int sinceRain = SteppeAir.WET_FOR;

    private KopjeAir() {
    }

    static void clear() {
        SHIMMER.clear();
        RIPPLES.clear();
        MIDGES.clear();
        BEAMS.values().forEach(SunbeamParticle::end);
        BEAMS.clear();
        sinceRain = SteppeAir.WET_FOR;
    }

    static LevelSteppe land() {
        return LAND;
    }

    /** How much of the steppe is round the player for its sounds: 1 while it was met in the last 5 seconds. */
    static double open() {
        return AIR.near() ? 1 : 0;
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
        beams(level);
    }

    /** One sunbeam particle for each sunbeam kept, set where it stands now; one whose beam is gone fades out. */
    private static void beams(ClientLevel level) {
        it.unimi.dsi.fastutil.longs.LongOpenHashSet now = new it.unimi.dsi.fastutil.longs.LongOpenHashSet();
        for (SteppeAir.Beam b : AIR.beams()) {
            long key = net.minecraft.core.BlockPos.asLong(b.x, 0, b.z);
            now.add(key);
            SunbeamParticle p = BEAMS.get(key);
            if (p == null || !p.isAlive()) {
                p = (SunbeamParticle) Minecraft.getInstance().particleEngine.createParticle(SavannaParticles.KOPJE_SUNBEAM.get(), b.x + 0.5, b.floor, b.z + 0.5, 0, 0, 0);
                if (p == null) {
                    continue;
                }
                BEAMS.put(key, p);
            }
            p.set(b.floor, b.top);
        }
        BEAMS.long2ObjectEntrySet().removeIf(e -> {
            if (now.contains(e.getLongKey())) {
                return false;
            }
            e.getValue().end();
            return true;
        });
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
