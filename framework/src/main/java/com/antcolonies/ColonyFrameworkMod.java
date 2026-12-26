package com.antcolonies;

import org.slf4j.Logger;

import com.antcolonies.block.SoilRamps;
import com.antcolonies.gametest.TestFilter;
import com.antcolonies.entity.load.FrameworkLoads;
import com.antcolonies.registry.ModDataSerializers;
import com.antcolonies.registry.ModEntities;
import com.antcolonies.species.SpeciesProfiles;
import com.mojang.logging.LogUtils;

import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.AddReloadListenerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerAboutToStartEvent;

/**
 * The colony framework's start (its own mod since the split, step S6, {@code docs/plans/mod-split.md}): the shared
 * egg, the test filter and the species files. Each species mod signs up its own blocks, items, creatures, land and
 * tests in its own start; the framework knows none of them.
 */
// The value here must match the mod id in gradle.properties / neoforge.mods.toml
@Mod(ColonyFrameworkMod.MODID)
public class ColonyFrameworkMod {
    public static final String MODID = "colonyframework";
    public static final Logger LOGGER = LogUtils.getLogger();

    public ColonyFrameworkMod(IEventBus modEventBus) {
        ModEntities.ENTITY_TYPES.register(modEventBus);
        // The soil ramps, the floors of sloping burrows (docs/plans/soil-ramp.md).
        SoilRamps.BLOCKS.register(modEventBus);
        // Deep Soil, the soft ground under the dirt that every digging species needs (shared since the harvester left).
        com.antcolonies.block.DeepSoil.signUp(modEventBus);
        // Soil dug cube by cube (docs/plans/half-tunnels.md): off for every species, only the command digs this way.
        com.antcolonies.cubes.CutSoils.signUp(modEventBus);
        // The one synced slot for what an insect carries, and the framework's rows of the load list (Apex part 3, T3).
        ModDataSerializers.SERIALIZERS.register(modEventBus);
        FrameworkLoads.signUp();
        // The fight numbers of the species files (M8 step 2a), signed up before they load.
        com.antcolonies.fight.FightNumbers.signUp();
        // M8 step 2e: how a colony defends its nest against a player, and the pain of a sting.
        com.antcolonies.fight.DefenceNumbers.signUp();
        com.antcolonies.registry.ModEffects.EFFECTS.register(modEventBus);
        // Mud on a body (savanna mud step 4): the one-byte coat, its rules and the message that tells players about it.
        com.antcolonies.coat.MudCoat.ATTACHMENTS.register(modEventBus);
        modEventBus.addListener(com.antcolonies.coat.MudCoat::registerPayloads);
        NeoForge.EVENT_BUS.addListener(com.antcolonies.coat.MudCoat::tick);
        // Every animal's life clock (growing up, the wait before breeding again), counted in one place.
        NeoForge.EVENT_BUS.addListener(com.antcolonies.animal.AnimalLife::tickEvery);
        NeoForge.EVENT_BUS.addListener(com.antcolonies.coat.MudCoat::startTracking);
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerLoggedInEvent event) -> com.antcolonies.coat.MudCoat.arrived(event));
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerRespawnEvent event) -> com.antcolonies.coat.MudCoat.arrived(event));
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerChangedDimensionEvent event) -> com.antcolonies.coat.MudCoat.arrived(event));
        // The raid test bench, B1: the rules every colony shares (docs/plans/raid-test-bench.md).
        com.antcolonies.watch.GeneralRules.signUp();
        // Only some game tests when ANTCOLONIES_TESTS is set (quick checks while working).
        NeoForge.EVENT_BUS.addListener((ServerAboutToStartEvent event) -> TestFilter.apply(event.getServer()));
        // Species profiles (data/<namespace>/species/*.json), loaded with the world's data and on /reload.
        NeoForge.EVENT_BUS.addListener((AddReloadListenerEvent event) -> event.addListener(SpeciesProfiles.INSTANCE));
        // Animal life files (data/<namespace>/animal_life/*.json): sexes, sizes, growing up, breeding (the animal life kit).
        NeoForge.EVENT_BUS.addListener((AddReloadListenerEvent event) -> event.addListener(com.antcolonies.animal.AnimalLives.INSTANCE));
        LOGGER.info("Colony Framework loaded");
    }
}
