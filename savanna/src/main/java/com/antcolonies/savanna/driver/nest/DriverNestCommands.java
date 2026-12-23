package com.antcolonies.savanna.driver.nest;

import java.util.Map;
import java.util.WeakHashMap;

import com.antcolonies.colony.Colony;
import com.antcolonies.colony.ColonyManager;
import com.antcolonies.colony.GroundTop;
import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.SavannaSpecies;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.LongArgumentType;

import org.jetbrains.annotations.Nullable;

import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/**
 * The driver ants' nest by command: {@code /antcolonies driver show [ants]} (the whole thing on flat ground; {@code show 0}:
 * they dig it before one's eyes), {@code nest <ants>} (that nest is cut under the nearest tree, nobody in it),
 * {@code window} (glass in front of the nearest nest), {@code hurry} (what is being dug is finished now), {@code digging}
 * (how it goes, in words).
 */
@EventBusSubscriber(modid = SavannaMod.MODID)
public final class DriverNestCommands {
    private static final int REACH = 64;
    /** The empty nest cut last in each land, for {@code window}. */
    private static final Map<ServerLevel, DriverHome> EMPTY = new WeakHashMap<>();

    private DriverNestCommands() {
    }

    public static void clear() {
        EMPTY.clear();
    }

    @SubscribeEvent
    public static void onRegisterCommands(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("antcolonies").requires(source -> source.hasPermission(2))
                .then(Commands.literal("driver")
                        .then(Commands.literal("show").executes(c -> show(c.getSource(), 150, c.getSource().getLevel().random.nextLong(), false))
                                .then(Commands.argument("ants", IntegerArgumentType.integer(0, 150))
                                        .executes(c -> show(c.getSource(), IntegerArgumentType.getInteger(c, "ants"), c.getSource().getLevel().random.nextLong(), false))
                                        .then(Commands.argument("seed", LongArgumentType.longArg())
                                                .executes(c -> show(c.getSource(), IntegerArgumentType.getInteger(c, "ants"), LongArgumentType.getLong(c, "seed"), false))
                                                .then(Commands.literal("empty").executes(c -> show(c.getSource(), Math.max(1, IntegerArgumentType.getInteger(c, "ants")),
                                                        LongArgumentType.getLong(c, "seed"), true))))))
                        .then(Commands.literal("nest").then(Commands.argument("ants", IntegerArgumentType.integer(1, 150))
                                .executes(c -> nest(c.getSource(), IntegerArgumentType.getInteger(c, "ants")))))
                        .then(Commands.literal("window").executes(c -> window(c.getSource())))
                        .then(Commands.literal("hurry").executes(c -> hurry(c.getSource())))
                        .then(Commands.literal("digging").executes(c -> digging(c.getSource())))
                        .then(Commands.literal("point").executes(c -> point(c.getSource())))));
    }

    private static int show(CommandSourceStack source, int ants, long seed, boolean empty) {
        ServerLevel level = source.getLevel();
        Direction ahead = Direction.fromYRot(source.getRotation().y);
        // (level with the player's own ground: where one stands already the new one takes its place)
        BlockPos feet = BlockPos.containing(source.getPosition()), before = feet.relative(ahead, 6);
        BlockPos foot = new BlockPos(before.getX(), Mth.floor(GroundTop.y(level, feet.getX(), feet.getZ())), before.getZ());
        for (Colony old : java.util.List.copyOf(ColonyManager.get(level).getColonies())) {
            if (old.getSpecies().equals(SavannaSpecies.DORYLUS) && old.getCenter().closerThan(foot, 24)) {
                ColonyManager.get(level).kill(level, old);
            }
        }
        DriverShow.Shown shown = DriverShow.build(level, foot, ahead.getOpposite(), empty ? -1 : ants, seed);
        if (shown.home() == null) {
            source.sendFailure(Component.literal("Driver ants: " + shown.why()));
            return 0;
        }
        if (empty) {
            shown.home().cutNow(level, ants);
            shown.home().glaze(level);
            EMPTY.put(level, shown.home());
            source.sendSuccess(() -> Component.literal("Driver ants: an empty nest for " + ants + " behind the glass before you."), true);
            return 1;
        }
        source.sendSuccess(() -> Component.literal(ants == 0 ? "Driver ants: a queen and twenty workers dig their nest in the bank before you. The ground over the glass is where they start."
                : "Driver ants: a nest of " + ants + " behind the glass before you."), true);
        return 1;
    }

    private static int nest(CommandSourceStack source, int ants) {
        ServerLevel level = source.getLevel();
        DriverSite.Found found = DriverSite.near(level, BlockPos.containing(source.getPosition()), level.random.nextLong());
        if (found.plan() == null) {
            source.sendFailure(Component.literal("Driver ants: " + found.why()));
            return 0;
        }
        DriverHome home = new DriverHome(null);
        home.begin(level, found.plan());
        home.cutNow(level, ants);
        EMPTY.put(level, home);
        source.sendSuccess(() -> Component.literal("Driver ants: an empty nest for " + ants + " under the tree at " + found.plan().ground().toShortString()
                + ". Its holes: " + found.plan().mouth(DriverPlan.LEFT).toShortString() + (ants >= 70 ? " and " : " (later), ") + found.plan().mouth(DriverPlan.RIGHT).toShortString()), true);
        return 1;
    }

    /** The nearest nest: a colony's, or the empty one. */
    @Nullable
    private static DriverHome nearest(CommandSourceStack source) {
        BlockPos at = BlockPos.containing(source.getPosition());
        Colony colony = ColonyManager.get(source.getLevel()).getColonies().stream() // (one without a queen too)
                .filter(one -> one.getSpecies().equals(SavannaSpecies.DORYLUS) && one.getCenter().closerThan(at, REACH))
                .min(java.util.Comparator.comparingDouble(one -> one.getCenter().distSqr(at))).orElse(null);
        DriverHome home = colony == null ? null : DriverHome.of(colony).orElse(null), empty = EMPTY.get(source.getLevel());
        home = home != null && home.plan() == null ? null : home;
        if (empty != null && empty.plan() != null && empty.plan().ground().closerThan(at, REACH)
                && (home == null || empty.plan().ground().distSqr(at) < home.plan().ground().distSqr(at))) {
            return empty;
        }
        return home;
    }

    private static int none(CommandSourceStack source) {
        source.sendFailure(Component.literal("No driver ant nest within " + REACH + " blocks. Make one with /antcolonies driver show"));
        return 0;
    }

    private static int window(CommandSourceStack source) {
        DriverHome home = nearest(source);
        if (home == null) {
            return none(source);
        }
        DriverWindow.open(source.getLevel(), home);
        BlockPos before = home.plan().cell(0, DriverPlan.FLOOR, DriverPlan.GLASS_Z + 3);
        source.sendSuccess(() -> Component.literal("Driver ants: a window, look in from " + before.toShortString()), true);
        return 1;
    }

    private static int hurry(CommandSourceStack source) {
        DriverHome home = nearest(source);
        if (home == null) {
            return none(source);
        }
        int done = home.hurry(source.getLevel());
        source.sendSuccess(() -> Component.literal("Driver ants: " + done + " pieces finished; " + home.describe(source.getLevel())), true);
        return 1;
    }

    private static int digging(CommandSourceStack source) {
        DriverHome home = nearest(source);
        if (home == null) {
            return none(source);
        }
        source.sendSuccess(() -> Component.literal("Driver ants: " + home.describe(source.getLevel())), false);
        return 1;
    }

    /** Names one who digs "Digger" and one who carries "Carrier", for a film camera to follow, and says where they are. */
    private static int point(CommandSourceStack source) {
        DriverHome home = nearest(source);
        if (home == null) {
            return none(source);
        }
        String[] names = {"Digger", "Carrier"};
        StringBuilder where = new StringBuilder("Driver ants:");
        java.util.List<java.util.UUID> who = home.atWork();
        for (net.minecraft.world.entity.Entity e : source.getLevel().getAllEntities()) {
            for (int i = 0; i < 2; i++) {
                if (e.getUUID().equals(who.get(i))) {
                    e.setCustomName(Component.literal(names[i]));
                    where.append(String.format(java.util.Locale.ROOT, " %s %.2f %.2f %.2f", names[i], e.getX(), e.getY(), e.getZ()));
                } else if (e.getCustomName() != null && names[i].equals(e.getCustomName().getString())) {
                    e.setCustomName(null);
                }
            }
        }
        source.sendSuccess(() -> Component.literal(where.toString()), false);
        return 1;
    }
}
