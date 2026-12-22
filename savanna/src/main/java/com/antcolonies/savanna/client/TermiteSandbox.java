package com.antcolonies.savanna.client;

import java.nio.file.Files;

import com.antcolonies.savanna.SavannaMod;
import com.mojang.logging.LogUtils;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.Difficulty;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.level.DataPackConfig;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;

/** Only the sandbox launch opens a world. Save and Quit must still return to the title. */
@EventBusSubscriber(modid = SavannaMod.MODID, value = Dist.CLIENT)
public final class TermiteSandbox {
    private static final String WORLD = "Termite Sandbox";
    private static final String MODE = System.getProperty("antcolonies.sandbox", "");
    private static boolean started;
    private static boolean resume;
    private static boolean welcomed;

    @SubscribeEvent
    public static void onTitle(ScreenEvent.Init.Post event) {
        if (FMLEnvironment.production || started || !(event.getScreen() instanceof TitleScreen title)
                || !(MODE.equals("play") || MODE.equals("smoke"))) return;
        var mc = Minecraft.getInstance();
        var folder = mc.gameDirectory.toPath().toAbsolutePath().normalize().getFileName();
        if (!folder.toString().equals(MODE.equals("play") ? "run-termite-sandbox" : "sandbox-smoke")) return;
        started = true;
        var flows = mc.createWorldOpenFlows();
        // Even an incomplete save belongs to the player. Let vanilla handle recovery.
        resume = !Files.notExists(mc.getLevelSource().getLevelPath(WORLD));
        if (resume) {
            flows.openWorld(WORLD, () -> mc.setScreen(title));
            return;
        }
        var rules = new GameRules();
        rules.getRule(GameRules.RULE_DAYLIGHT).set(false, null);
        rules.getRule(GameRules.RULE_DOMOBSPAWNING).set(false, null);
        rules.getRule(GameRules.RULE_WEATHER_CYCLE).set(false, null);
        var settings = new LevelSettings(WORLD, GameType.CREATIVE, false, Difficulty.PEACEFUL, true, rules,
                new WorldDataConfiguration(DataPackConfig.DEFAULT, FeatureFlags.DEFAULT_FLAGS));
        flows.createFreshLevel(WORLD, settings, new WorldOptions(0L, false, false),
                registries -> registries.registryOrThrow(Registries.WORLD_PRESET).getHolderOrThrow(WorldPresets.FLAT)
                        .value().createWorldDimensions(), title);
    }

    @SubscribeEvent
    public static void showInstructions(ClientTickEvent.Post event) {
        if (!started || welcomed || !MODE.equals("play")) return;
        var mc = Minecraft.getInstance();
        var server = mc.getSingleplayerServer();
        if (mc.player == null || server == null || !WORLD.equals(server.getWorldData().getLevelName())) return;
        if (Boolean.getBoolean("antcolonies.defenseSandbox")) {
            if (mc.player.tickCount < 60 || mc.getConnection() == null) return;
            welcomed = true;
            if (!resume) mc.getConnection().sendCommand("termites trial defense");
            mc.player.displayClientMessage(Component.literal(
                    "Defense sandbox • /termites trial view raid • /termites trial time day for 07:00"), false);
            return;
        }
        welcomed = true;
        mc.player.displayClientMessage(Component.literal(
                "Termites 2.0: use /termites trial founding or /termites trial fork. See /termites help for controls."), false);
    }

    @SubscribeEvent
    public static void smokeTest(ClientTickEvent.Post event) {
        if (!started || !MODE.equals("smoke")) return;
        var mc = Minecraft.getInstance();
        if (mc.player == null || mc.player.tickCount < 60 || mc.getSingleplayerServer() == null) return;
        LogUtils.getLogger().info("Termite sandbox {} creative={} world={} time={}", resume ? "resumed" : "created",
                mc.player.isCreative(), mc.getSingleplayerServer().getWorldData().getLevelName(), mc.level.getGameTime());
        mc.stop();
    }
}
