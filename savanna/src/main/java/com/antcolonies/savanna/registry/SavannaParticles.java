package com.antcolonies.savanna.registry;

import com.antcolonies.savanna.SavannaMod;

import net.minecraft.core.particles.ParticleType;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.core.registries.Registries;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * The savanna's own particles (2026-11-23): the red mist of a kill under water ({@code animal/BloodMist}) and the muddy
 * footprints a player leaves ({@code client/MudFootprints}). How they look is in {@code client/SavannaParticleLooks}.
 */
public final class SavannaParticles {
    public static final DeferredRegister<ParticleType<?>> PARTICLE_TYPES = DeferredRegister.create(Registries.PARTICLE_TYPE, SavannaMod.MODID);

    /** A puff of blood clouding the water round a kill (sent by the server). */
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> BLOOD_MIST = PARTICLE_TYPES.register("blood_mist",
            () -> new SimpleParticleType(false));
    /** A muddy footprint lying flat on the ground (made on each player's own computer). */
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> MUD_FOOTPRINT = PARTICLE_TYPES.register("mud_footprint",
            () -> new SimpleParticleType(true));
    /** A mopane leaf coming down in the red thornveld (made on each player's own computer, by its Particles setting). */
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> MOPANE_FALLING_LEAF = PARTICLE_TYPES.register("mopane_falling_leaf",
            () -> new SimpleParticleType(false));
    /** A ring of sound spreading flat from a struck rock gong (sent by the server; its x speed is how many ticks it waits). */
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> KOPJE_GONG_WAVE = PARTICLE_TYPES.register("kopje_gong_wave",
            () -> new SimpleParticleType(true));
    /** The kopjes' air (rocky steppe, step 6; made on each player's own computer by {@code client/dust/SteppeAir}): heat shimmer off sunlit rock at midday. */
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> KOPJE_HEAT_SHIMMER = PARTICLE_TYPES.register("kopje_heat_shimmer",
            () -> new SimpleParticleType(false));
    /** A ripple spreading on a rock pool. */
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> KOPJE_POOL_RIPPLE = PARTICLE_TYPES.register("kopje_pool_ripple",
            () -> new SimpleParticleType(false));
    /** A midge of a swarm dancing over a pool at dusk. */
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> KOPJE_POOL_MIDGE = PARTICLE_TYPES.register("kopje_pool_midge",
            () -> new SimpleParticleType(false));
    /** A speck of dust shining in a grotto's sunbeam (its x and z speeds: the drift, blocks a second). */
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> KOPJE_SUNBEAM_MOTE = PARTICLE_TYPES.register("kopje_sunbeam_mote",
            () -> new SimpleParticleType(false));

    /** A sunbeam falling into a kopje's grotto (rocky steppe, "The grotto's sunbeams"; made by {@code client/dust/KopjeAir}, which keeps it up while its beam is there). */
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> KOPJE_SUNBEAM = PARTICLE_TYPES.register("kopje_sunbeam",
            () -> new SimpleParticleType(true));

    /** The highland's falls (step 6; made on each player's own computer by {@code client/dust/FallsAir}): foam at a fall's foot (by command: its x and z speeds the way the water leaps). */
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> CASCADE_FOAM = PARTICLE_TYPES.register("cascade_foam",
            () -> new SimpleParticleType(false));
    /** The spray rising there. */
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> CASCADE_SPRAY = PARTICLE_TYPES.register("cascade_spray",
            () -> new SimpleParticleType(false));
    /** Froth drifting over the pool. */
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> CASCADE_SURFACE = PARTICLE_TYPES.register("cascade_surface",
            () -> new SimpleParticleType(false));
    /** A ring spreading on it. */
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> CASCADE_RING = PARTICLE_TYPES.register("cascade_ring",
            () -> new SimpleParticleType(false));
    /** A drop of water or froth hopping out of the foot (the falls rebuilt from Neon's page, 2026-12-18). */
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> CASCADE_DROPLET = PARTICLE_TYPES.register("cascade_droplet",
            () -> new SimpleParticleType(false));
    /** The froth where the water curls over the lip. */
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> CASCADE_LIP = PARTICLE_TYPES.register("cascade_lip",
            () -> new SimpleParticleType(false));
    /** A light streak running down the falling water. */
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> CASCADE_STREAK = PARTICLE_TYPES.register("cascade_streak",
            () -> new SimpleParticleType(false));

    /** Water an animal squirts, dribbles or showers (made on each player's own computer by {@code client/WaterJet}). */
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> WATER_JET = PARTICLE_TYPES.register("water_jet",
            () -> new SimpleParticleType(false));

    private SavannaParticles() {
    }
}
