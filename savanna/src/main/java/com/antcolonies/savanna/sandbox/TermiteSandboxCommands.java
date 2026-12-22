package com.antcolonies.savanna.sandbox;

import java.nio.file.Path;
import java.util.function.ToIntFunction;

import com.antcolonies.colony.RoyalLineage;
import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.sandbox.TermiteSandboxSession.Kind;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.storage.LevelResource;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/** Player-facing controls for the isolated development save, never normal gameplay. */
@EventBusSubscriber(modid = SavannaMod.MODID)
public final class TermiteSandboxCommands {
    private static final String WORLD = "Termite Sandbox";
    private static final String PLAY_DIR = "run-termite-sandbox";
    private static final String SMOKE_DIR = "sandbox-smoke";

    private TermiteSandboxCommands() {}

    @SubscribeEvent
    public static void onRegister(RegisterCommandsEvent event) {
        var root = Commands.literal("termites").requires(TermiteSandboxCommands::allowed)
                .executes(ctx -> help(ctx.getSource()))
                .then(Commands.literal("help").executes(ctx -> help(ctx.getSource())));
        var trial = Commands.literal("trial")
                .then(start(Kind.FORK))
                .then(start(Kind.FOUNDING))
                .then(start(Kind.SHORTAGE))
                .then(start(Kind.GROWTH_CONTROL)).then(start(Kind.GROWTH_CATHEDRAL))
                .then(start(Kind.DEFENSE)).then(start(Kind.DEFENSE_SINGLE)).then(start(Kind.DEFENSE_EMPTY))
                .then(start(Kind.LINEAGE)).then(start(Kind.LINEAGE_PAIR))
                .then(start(Kind.LINEAGE_FLIGHT)).then(start(Kind.LINEAGE_FLIGHT_PAIR))
                .then(Commands.literal("lookout")
                        .then(defenseLookout("east")).then(defenseLookout("west")).then(defenseLookout("home"))
                        .then(lineageLookout("parent")).then(lineageLookout("second")).then(lineageLookout("plots"))
                        .then(lineageLookout("plot-west")).then(lineageLookout("plot-east")))
                .then(Commands.literal("lineage-loss").then(lineageLoss("parent", false)).then(lineageLoss("second", true)))
                .then(Commands.literal("lineage-prepare").then(lineagePrepare("parent", false)).then(lineagePrepare("second", true)))
                .then(Commands.literal("lineage-flight-weather").then(Commands.literal("confirm")
                        .executes(ctx -> guarded(ctx.getSource(), source -> {
                            var level = source.getLevel();
                            return say(source, TermiteSandboxSession.get(level).prepareFlightWeather(level));
                        }))))
                .then(Commands.literal("ring").executes(ctx -> guarded(ctx.getSource(), TermiteSandboxCommands::ring)))
                .then(Commands.literal("view")
                        .then(observe("press")).then(observe("link")).then(observe("return")).then(observe("tip"))
                        .then(observe("defense")).then(observe("carriers")).then(observe("raid")))
                .then(Commands.literal("status").executes(ctx -> guarded(ctx.getSource(), TermiteSandboxCommands::status)))
                .then(Commands.literal("visit").executes(ctx -> guarded(ctx.getSource(), TermiteSandboxCommands::visit)))
                .then(Commands.literal("reset")
                        .executes(ctx -> say(ctx.getSource(),
                                "Reset erases the active colony and rebuilds its plot. Use /termites trial reset confirm"
                                        + " to repeat it, or add the exact scene name from /termites help to switch."))
                        .then(Commands.literal("confirm")
                                .executes(ctx -> guarded(ctx.getSource(), s -> reset(s, null)))
                                .then(switchTo(Kind.FORK)).then(switchTo(Kind.FOUNDING)).then(switchTo(Kind.SHORTAGE))
                                .then(switchTo(Kind.GROWTH_CONTROL)).then(switchTo(Kind.GROWTH_CATHEDRAL))
                                .then(switchTo(Kind.DEFENSE)).then(switchTo(Kind.DEFENSE_SINGLE)).then(switchTo(Kind.DEFENSE_EMPTY))
                                .then(switchTo(Kind.LINEAGE)).then(switchTo(Kind.LINEAGE_PAIR))
                                .then(switchTo(Kind.LINEAGE_FLIGHT)).then(switchTo(Kind.LINEAGE_FLIGHT_PAIR))))
                .then(Commands.literal("route").then(route("left", true)).then(route("right", false)))
                .then(Commands.literal("food").then(food("left", true)).then(food("right", false)))
                .then(Commands.literal("alarm").then(alarm("left", true)).then(alarm("right", false)))
                .then(Commands.literal("time")
                        .then(Commands.literal("day").executes(ctx -> guarded(ctx.getSource(), s -> clock(s, false))))
                        .then(Commands.literal("night").executes(ctx -> guarded(ctx.getSource(), s -> clock(s, true)))));
        root.then(trial);
        TermiteSandboxControls.register(root, level -> {
            var colony = TermiteSandboxSession.get(level).colony(level);
            return colony == null ? null : colony.getId();
        });
        event.getDispatcher().register(root);
    }

    static boolean allowed(CommandSourceStack source) {
        var player = source.getPlayer();
        return source.hasPermission(2) && player != null && player.serverLevel() == source.getLevel()
                && isSandbox(source.getLevel())
                && source.getServer().isSingleplayerOwner(player.getGameProfile());
    }

    static boolean isSandbox(ServerLevel level) {
        var server = level.getServer();
        if (FMLEnvironment.production || level.dimension() != Level.OVERWORLD || !server.isSingleplayer()) return false;
        String mode = System.getProperty("antcolonies.sandbox", "");
        String directory = switch (mode) {
            case "play" -> PLAY_DIR;
            case "smoke" -> SMOKE_DIR;
            default -> "";
        };
        if (directory.isEmpty() || !WORLD.equals(server.getWorldData().getLevelName())) return false;
        Path path = server.getWorldPath(LevelResource.ROOT).toAbsolutePath().normalize();
        return path.endsWith(Path.of(directory, "saves", WORLD));
    }

    private static int help(CommandSourceStack source) {
        return say(source, """
                Termites 2.0 Testing Sandbox
                /termites trial founding • two founders, 21 dry tufts
                /termites trial shortage • two founders, one dry tuft
                /termites trial fork • start or revisit the fork
                /termites trial growth-control • prepared original mound and nest
                /termites trial growth-cathedral • same inputs on the experimental layout
                /termites trial ring • move to the south ring lookout and read the visible soil
                /termites trial view <press|link|return|tip> • inspect current growth checkpoints without moving
                /termites trial defense • watch two covered food routes and Matabele
                /termites trial defense-single • same colony and food, one route open
                /termites trial defense-empty • both feeding mouths closed
                /termites trial lookout <east|west|home> • move only the player in a defense scene
                /termites trial view <defense|carriers|raid> • read the defense plot without moving
                /termites trial time <day|night> • fork, defense and 8A only; changes sandbox time (defense day is 07:00)
                /termites trial lineage / lineage-pair • prepare one or two Phase 8A households (no departures)
                /termites trial lineage-flight / lineage-flight-pair • opt in to the distinct 8B arena
                /termites trial lineage-flight-weather confirm • explicitly enable prepared eligibility (does not change weather)
                /termites trial lookout <parent|second|plots|plot-west|plot-east> • view the lineage arena
                /termites trial lineage-prepare <parent|second> confirm • seed two retained adults, controlled route only
                /termites trial lineage-loss <parent|second> <queen|king> confirm • force a real test loss
                /termites trial status • scene and colony identity
                /termites trial visit • return to the observation point
                Fork only:
                /termites trial route <left|right> <open|close>
                /termites trial food <left|right> remove
                /termites trial alarm <left|right>
                All scenes:
                /termites inspect • /termites overlay <on|off>
                /termites speed <0.25|0.5|1|2|5|normal>
                /termites trial reset confirm [scene] • erase and rebuild or switch""");
    }

    private static LiteralArgumentBuilder<CommandSourceStack> start(Kind kind) {
        return Commands.literal(kind.name).executes(ctx -> guarded(ctx.getSource(), s -> start(s, kind)));
    }

    private static LiteralArgumentBuilder<CommandSourceStack> switchTo(Kind kind) {
        return Commands.literal(kind.name).executes(ctx -> guarded(ctx.getSource(), s -> reset(s, kind)));
    }

    private static int start(CommandSourceStack source, Kind kind) {
        var level = source.getLevel();
        var session = TermiteSandboxSession.get(level);
        if (session.scene() != null) return look(source, session.visit(level, kind));
        BlockPos spawn = level.getSharedSpawnPos();
        int x = spawn.getX(), z = spawn.getZ() + 40;
        int surface = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
        BlockPos origin = new BlockPos(x, surface + 13, z);
        var scene = kind.lineage() ? session.startLineage(level, origin, kind) : session.build(level, origin, kind);
        if (!kind.lineage()) level.setDayTime(18000);
        teleport(source, scene.observation(), pitch(kind));
        if (kind.lineage()) return say(source, session.status(level));
        if (kind.defense()) return say(source, "Prepared " + kind.name
                + " comparison. Let the termites find food at night, then try /termites trial time day at 07:00."
                + " Nothing has been sent to raid. Use /termites trial view raid to observe.");
        if (kind.growth()) return say(source, "Prepared seed-42 comparison. Watch a builder at the open shaft."
                + " Use /termites trial ring for the south lookout. No mound was installed.");
        return say(source, kind != Kind.FORK
                ? "Watch the pair dig under the window. Try /termites trial status and /termites speed 5 for longer waits."
                : "The fork is ready. The workers use their normal trial AI; use /termites help for controls.");
    }

    private static int status(CommandSourceStack source) {
        return say(source, TermiteSandboxSession.get(source.getLevel()).status(source.getLevel()));
    }

    private static int visit(CommandSourceStack source) {
        var session = TermiteSandboxSession.get(source.getLevel());
        return look(source, session.visit(source.getLevel(), session.current().kind()));
    }

    private static int look(CommandSourceStack source, TermiteSandboxSession.Scene scene) {
        var dest = scene.observation();
        requireLookout(source.getLevel(), dest);
        teleport(source, dest, pitch(scene.kind()));
        return say(source, "Returned to the existing " + scene.kind().name + " scene. It was not reset.");
    }

    private static int ring(CommandSourceStack source) {
        var level = source.getLevel();
        var session = TermiteSandboxSession.get(level);
        Kind kind = session.current().kind();
        if (!kind.growth()) throw new IllegalStateException("The ring lookout is only in the two growth scenes.");
        var scene = session.visit(level, kind);
        var dest = TermiteGrowthScene.ringView(scene.origin());
        requireLookout(level, dest);
        teleport(source, dest, 180, 24);
        return say(source, TermiteGrowthScene.ringStatus(level, scene.origin()) + " (observed, not advanced).");
    }

    private static LiteralArgumentBuilder<CommandSourceStack> defenseLookout(String which) {
        return Commands.literal(which).executes(ctx -> guarded(ctx.getSource(), source -> {
            var level = source.getLevel();
            var session = TermiteSandboxSession.get(level);
            Kind kind = session.current().kind();
            if (!kind.defense()) throw new IllegalStateException("That lookout is only in the defense scenes.");
            var scene = session.visit(level, kind);
            var dest = TermiteDefenseScene.lookout(scene.origin(), which);
            requireLookout(level, dest);
            teleport(source, dest, which.equals("east") ? 28 : which.equals("west") ? -28 : 0, 30);
            return say(source, "At the " + which + " defense lookout. Only you moved.");
        }));
    }

    private static LiteralArgumentBuilder<CommandSourceStack> lineageLookout(String which) {
        return Commands.literal(which).executes(ctx -> guarded(ctx.getSource(), source -> {
            var level = source.getLevel();
            var session = TermiteSandboxSession.get(level);
            var scene = session.current();
            if (!scene.kind().lineage() || "second".equals(which) && !scene.kind().twoParents())
                throw new IllegalStateException("That lookout requires the matching lineage arena.");
            BlockPos at = switch (which) {
                case "parent" -> Phase8Arena.parent(scene.origin(), false).north(9);
                case "second" -> Phase8Arena.parent(scene.origin(), true).north(9);
                case "plot-west" -> Phase8Arena.plot(scene.origin(), 0).north(9);
                case "plot-east" -> Phase8Arena.plot(scene.origin(), 2).north(9);
                default -> Phase8Arena.plot(scene.origin(), 1).north(9);
            };
            requireLookout(level, at);
            teleport(source, at, 0, 25);
            return say(source, "At the lineage " + which + " lookout. Only you moved.");
        }));
    }

    private static LiteralArgumentBuilder<CommandSourceStack> lineagePrepare(String label, boolean second) {
        return Commands.literal(label).then(Commands.literal("confirm")
                .executes(ctx -> guarded(ctx.getSource(), source -> {
                    var level = source.getLevel();
                    return say(source, TermiteSandboxSession.get(level).prepareRetainedPair(level, second));
                })));
    }

    private static LiteralArgumentBuilder<CommandSourceStack> lineageLoss(String label, boolean second) {
        var command = Commands.literal(label);
        for (var role : RoyalLineage.Role.values()) {
            command.then(Commands.literal(role.name().toLowerCase(java.util.Locale.ROOT))
                    .then(Commands.literal("confirm").executes(ctx -> guarded(ctx.getSource(), source -> {
                        var level = source.getLevel();
                        return say(source, TermiteSandboxSession.get(level).challengeRoyalLoss(level, second, role));
                    }))));
        }
        return command;
    }

    private static LiteralArgumentBuilder<CommandSourceStack> observe(String checkpoint) {
        return Commands.literal(checkpoint).executes(ctx -> guarded(ctx.getSource(), s -> observation(s, checkpoint)));
    }

    private static int observation(CommandSourceStack source, String checkpoint) {
        var level = source.getLevel();
        var session = TermiteSandboxSession.get(level);
        Kind kind = session.current().kind();
        if ("defense".equals(checkpoint) || "carriers".equals(checkpoint) || "raid".equals(checkpoint)) {
            if (!kind.defense()) throw new IllegalStateException("That view requires a defense scene.");
            var scene = session.visit(level, kind);
            var ants = session.matabele(level);
            if (ants == null) throw new IllegalStateException("The paired Matabele colony is unavailable.");
            return say(source, TermiteDefenseScene.observe(level, scene, session.colony(level), ants, checkpoint));
        }
        if (!kind.growth()) throw new IllegalStateException("Growth checkpoint views require one of the two growth scenes.");
        var scene = session.visit(level, kind);
        var colony = session.colony(level);
        return say(source, TermiteGrowthScene.observe(level, scene.origin(), colony, checkpoint)
                + " | game tick " + level.getGameTime() + " | colony " + scene.colonyId());
    }

    private static void requireLookout(ServerLevel level, BlockPos dest) {
        if (!level.isInWorldBounds(dest.above()) || !level.getWorldBorder().isWithinBounds(dest)
                || !level.isEmptyBlock(dest) || !level.isEmptyBlock(dest.above())
                || !level.getBlockState(dest.below()).isCollisionShapeFullBlock(level, dest.below()))
            throw new IllegalStateException("The lookout is obstructed or missing. Clear it before visiting.");
    }

    private static float pitch(Kind kind) {
        return kind.growth() ? 24 : kind == Kind.FORK || kind.defense() || kind.lineage() ? 25 : 40;
    }

    private static int reset(CommandSourceStack source, Kind target) {
        ServerLevel level = source.getLevel();
        var session = TermiteSandboxSession.get(level);
        var oldScene = session.validateReset(level, source.getPlayer());
        Kind kind = target == null ? oldScene.kind() : target;
        session.validateReplacement(level, oldScene, kind, source.getPlayer());
        var replacement = new TermiteSandboxSession.Scene(oldScene.colonyId(), oldScene.origin(), kind);
        if (source.getPlayer() != null && (oldScene.bounds().intersects(source.getPlayer().getBoundingBox())
                || replacement.bounds().intersects(source.getPlayer().getBoundingBox()))) {
            BlockPos lookout = oldScene.observation();
            BlockPos above = new BlockPos(lookout.getX(), Math.max(oldScene.max().getY(), replacement.max().getY()) + 2,
                    lookout.getZ());
            if (!level.isInWorldBounds(above.above()) || !level.isEmptyBlock(above) || !level.isEmptyBlock(above.above()))
                throw new IllegalStateException("Fly clear of the plot before resetting.");
            teleport(source, above, 25);
        }
        BlockPos origin = session.clearForReset(level);
        TermiteSandboxControls.reset(source.getServer());
        var scene = kind.lineage() ? session.startLineage(level, origin, kind) : session.build(level, origin, kind);
        if (!kind.lineage()) level.setDayTime(18000);
        teleport(source, scene.observation(), pitch(kind));
        return say(source, "New " + kind.name + " scene. Speed and labels are back to their defaults.");
    }

    private static LiteralArgumentBuilder<CommandSourceStack> route(String side, boolean left) {
        return Commands.literal(side)
                .then(Commands.literal("open").executes(ctx -> guarded(ctx.getSource(), s -> {
                    TermiteSandboxExperiments.route(s.getLevel(), left, false);
                    return say(s, "Opened the " + side + " route.");
                })))
                .then(Commands.literal("close").executes(ctx -> guarded(ctx.getSource(), s -> {
                    TermiteSandboxExperiments.route(s.getLevel(), left, true);
                    return say(s, "Closed the " + side + " route.");
                })));
    }

    private static LiteralArgumentBuilder<CommandSourceStack> food(String side, boolean left) {
        return Commands.literal(side).then(Commands.literal("remove")
                .executes(ctx -> guarded(ctx.getSource(), s -> {
                    TermiteSandboxExperiments.removeFood(s.getLevel(), left);
                    return say(s, "Removed the " + side + " food patch. Carried pieces still belong to their workers.");
                })));
    }

    private static LiteralArgumentBuilder<CommandSourceStack> alarm(String side, boolean left) {
        return Commands.literal(side).executes(ctx -> guarded(ctx.getSource(), s -> {
            TermiteSandboxExperiments.alarm(s.getLevel(), left);
            return say(s, "Triggered a local alarm on the " + side + " branch.");
        }));
    }

    private static int clock(CommandSourceStack source, boolean night) {
        var level = source.getLevel();
        var session = TermiteSandboxSession.get(level);
        Kind kind = session.current().kind();
        if (kind.defense()) {
            session.visit(level, kind);
            level.setDayTime(night ? TermiteDefenseScene.NIGHT : TermiteDefenseScene.MORNING);
            return say(source, night ? "Set fixed night for normal foraging and recovery. Existing timers still apply."
                    : "Set fixed morning (07:00). Scouts and raids use normal rules; no raid was ordered.");
        }
        if (kind.flight())
            throw new IllegalStateException("8B uses a private sky; the world clock has not changed.");
        if (kind == Kind.LINEAGE || kind == Kind.LINEAGE_PAIR) {
            // This command is already restricted to the single-player owner in the named dev sandbox.
            // The fresh launch freezes clear daylight. Never change that clock on status, visit or start.
            session.visit(level, kind);
            var first = session.lineageColony(level, false);
            var second = kind.twoParents() ? session.lineageColony(level, true) : null;
            if (first == null || !session.matchesParent(level, first)
                    || kind.twoParents() && (second == null || !session.matchesParent(level, second)))
                throw new IllegalStateException("No exact living 8A household. Sandbox time is unchanged.");
            level.setDayTime(night ? 18000 : 6000);
            return say(source, night ? "8A: set sandbox time to midnight. Foraging is possible, not ordered."
                    : "8A: set sandbox time to noon. Clear daytime closes normal foraging.");
        }
        session.visit(level, Kind.FORK);
        level.setDayTime(night ? 18000 : 6000);
        return say(source, night ? "Set fixed night for foraging." : "Set fixed day; observe workers returning inside.");
    }

    private static void teleport(CommandSourceStack source, BlockPos dest, float pitch) {
        teleport(source, dest, 0, pitch);
    }

    private static void teleport(CommandSourceStack source, BlockPos dest, float yaw, float pitch) {
        var player = source.getPlayer();
        if (player != null) player.teleportTo(source.getLevel(), dest.getX() + 0.5, dest.getY(),
                dest.getZ() + 0.5, yaw, pitch);
    }

    private static int guarded(CommandSourceStack source, ToIntFunction<CommandSourceStack> action) {
        try {
            return action.applyAsInt(source);
        } catch (IllegalStateException e) {
            source.sendFailure(Component.literal(e.getMessage() == null ? "The sandbox action could not finish." : e.getMessage()));
            return 0;
        }
    }

    private static int say(CommandSourceStack source, String message) {
        source.sendSuccess(() -> Component.literal(message), false);
        return 1;
    }
}
