package com.antcolonies.savanna.sandbox;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;

import org.jetbrains.annotations.Nullable;

import com.antcolonies.colony.Colony;
import com.antcolonies.colony.ColonyManager;
import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.SavannaSpecies;
import com.antcolonies.savanna.colony.SavannaParts;
import com.antcolonies.savanna.entity.TermiteWorkerEntity;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;

import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** Controls below the sandbox-only command gate. Never attaches data to an entity or save. */
@EventBusSubscriber(modid = SavannaMod.MODID)
public final class TermiteSandboxControls {
    private static final int NORMAL_TPS = 20;
    private static final int MAX_LABELS = 32;
    private static final double RANGE = TermiteSandboxInspection.REACH;

    /** Accessed only by the integrated server thread. */
    private record Watch(ServerLevel level, UUID owner, UUID colony, Function<ServerLevel, UUID> sceneId) {}
    @Nullable private static Watch watch;

    /** Only immutable snapshots cross threads. The server reference is an identity token, not a client data source. */
    private record Labels(MinecraftServer server, ResourceKey<Level> dimension, UUID owner, Map<UUID, Component> text) {}
    @Nullable private static volatile Labels labels;

    private TermiteSandboxControls() {}

    public static void register(LiteralArgumentBuilder<CommandSourceStack> root, Function<ServerLevel, UUID> sceneId) {
        root.then(Commands.literal("inspect").executes(ctx -> inspect(ctx.getSource(), sceneId)));
        root.then(Commands.literal("overlay")
                .executes(ctx -> overlay(ctx.getSource(), sceneId, watch == null))
                .then(Commands.literal("on").executes(ctx -> overlay(ctx.getSource(), sceneId, true)))
                .then(Commands.literal("off").executes(ctx -> overlay(ctx.getSource(), sceneId, false))));
        var speed = Commands.literal("speed").executes(ctx -> speed(ctx.getSource(), 0));
        for (String choice : new String[]{"0.25", "0.5", "1", "2", "5", "normal"}) {
            float multiplier = choice.equals("normal") ? 1 : Float.parseFloat(choice);
            speed.then(Commands.literal(choice).executes(ctx -> speed(ctx.getSource(), NORMAL_TPS * multiplier)));
        }
        root.then(speed);
    }

    @Nullable
    private static Colony active(ServerLevel level, UUID id) {
        if (id == null) return null;
        Colony colony = ColonyManager.get(level).getColony(id);
        return colony != null && colony.version() == SavannaParts.TERMITE_TRIAL
                && SavannaSpecies.MACROTERMES.equals(colony.getSpecies()) ? colony : null;
    }

    private static int inspect(CommandSourceStack source, Function<ServerLevel, UUID> sceneId) {
        var level = source.getLevel();
        var colony = active(level, sceneId.apply(level));
        if (colony == null) return noColony(source);
        if (!(source.getEntity() instanceof ServerPlayer player)) return 0;
        var worker = TermiteSandboxInspection.target(player, colony.getId());
        if (worker == null) {
            source.sendFailure(Component.literal("Aim at a trial worker within 24 blocks. Try /termites overlay on or /termites speed 0.25."));
            return 0;
        }
        source.sendSuccess(() -> TermiteSandboxInspection.detail(level, colony, worker), false);
        return 1;
    }

    private static int noColony(CommandSourceStack source) {
        source.sendFailure(Component.literal("No active trial colony. Check /termites trial status or /termites help."));
        return 0;
    }

    private static int overlay(CommandSourceStack source, Function<ServerLevel, UUID> sceneId, boolean enable) {
        if (enable) {
            var level = source.getLevel();
            var colony = active(level, sceneId.apply(level));
            if (colony == null) return noColony(source);
            if (!(source.getEntity() instanceof ServerPlayer player)) return 0;
            watch = new Watch(level, player.getUUID(), colony.getId(), sceneId);
            publish(level, player, colony);
        } else {
            clear();
        }
        source.sendSuccess(() -> Component.literal(enable
                ? "Worker labels on within 24 blocks. Aqua: minor. Gold: major. Use /termites overlay off to hide."
                : "Worker labels off."), false);
        return 1;
    }

    private static int speed(CommandSourceStack source, float target) {
        var server = source.getServer();
        var ticks = server.tickRateManager();
        if (target > 0) ticks.setTickRate(target);
        float requested = ticks.tickrate();
        source.sendSuccess(() -> Component.literal(String.format(Locale.ROOT,
                "Whole sandbox target: %sx (%.0f ticks/s), not measured speed. Recent server work: %.1f ms/tick. Restore: /termites speed normal",
                Float.toString(requested / NORMAL_TPS), requested, server.getAverageTickTimeNanos() / 1_000_000.0)), false);
        return 1;
    }

    /** The scene owner calls this at reset, including when a replacement cannot be built. */
    public static void reset(MinecraftServer server) {
        clear();
        server.tickRateManager().setTickRate(NORMAL_TPS);
    }

    @SubscribeEvent
    public static void stopping(ServerStoppingEvent event) {
        if (watch != null && watch.level().getServer() == event.getServer()) clear();
    }

    private static void clear() {
        watch = null;
        labels = null;
    }

    @SubscribeEvent
    public static void tick(ServerTickEvent.Post event) {
        var current = watch;
        if (current == null || current.level().getServer() != event.getServer() || event.getServer().getTickCount() % 4 != 0) return;
        var level = current.level();
        var player = event.getServer().getPlayerList().getPlayer(current.owner());
        if (player == null || player.serverLevel() != level || !current.colony().equals(current.sceneId().apply(level))) {
            clear();
            return;
        }
        var colony = active(level, current.colony());
        if (colony == null) {
            clear();
            return;
        }
        publish(level, player, colony);
    }

    private static void publish(ServerLevel level, ServerPlayer player, Colony colony) {
        Map<UUID, Component> nearby = new HashMap<>();
        for (var worker : level.getEntitiesOfClass(TermiteWorkerEntity.class, player.getBoundingBox().inflate(RANGE),
                w -> w.isAlive() && colony.getId().equals(w.getColonyId()) && w.distanceToSqr(player) <= RANGE * RANGE)) {
            nearby.put(worker.getUUID(), TermiteSandboxInspection.label(level, colony, worker));
            if (nearby.size() == MAX_LABELS) break;
        }
        labels = new Labels(level.getServer(), level.dimension(), player.getUUID(), Map.copyOf(nearby));
    }

    /** Called by the client renderer. Never queries the integrated server's mutable world. */
    @Nullable
    public static Component label(@Nullable MinecraftServer server, ResourceKey<Level> dimension, UUID owner, UUID worker) {
        var snapshot = labels;
        return snapshot != null && snapshot.server() == server && snapshot.dimension().equals(dimension)
                && snapshot.owner().equals(owner) ? snapshot.text().get(worker) : null;
    }
}
