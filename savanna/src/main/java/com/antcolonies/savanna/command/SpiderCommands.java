package com.antcolonies.savanna.command;

import java.util.List;

import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.animal.SpiderBurrow;
import com.antcolonies.savanna.animal.SpiderDig;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;

import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.coordinates.BlockPosArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/**
 * The king baboon spider's commands (the hunt plan's part A1), under the shared {@code /antcolonies} name.
 * <ul>
 * <li>{@code /antcolonies spider burrow}: lays a burrow with its mouth in the ground under your feet, its chamber the way
 * you face; says why not when the ground will not hold one (not solid ground all round the shaft and chamber).
 * {@code force} lays it whatever the ground (to look at it).</li>
 * <li>{@code /antcolonies spider burrow <pos> <north|east|south|west> [force]}: the same with the feet at a place (the
 * mouth under it) and the chamber that way (the films' way in).</li>
 * <li>{@code /antcolonies spider dig}: a burrow being dug (the dig plan's step 4, {@code docs/plans/spider-dig.md}) under
 * your feet, its chamber the way you face, one stage on from the one there (so stepping through the dig is the same
 * command again and again, facing the same way); {@code dig <0..15>} lays that stage (0 the plain spot again, 15 the
 * finished burrow); {@code force} as the burrow's; {@code dig <pos> <facing> <stage> [force]} the same at a place. No
 * spider is put in.</li>
 * <li>{@code /antcolonies spider dig start}: a grown spider put at the spot under your feet (its chamber the way you
 * face) to dig the burrow there itself, trip by trip, from the stage the blocks show (the plain spot, or a dig laid by
 * the command above), at any hour (part B, 2026-12-05; my pick); {@code force} on ground that will not hold a burrow;
 * {@code dig <pos> <facing> start [force]} the same at a place (the films' way in).</li>
 * </ul>
 * A grown spider is put in its chamber, to live there (part A2, {@code animal/SpiderDen}).
 */
@EventBusSubscriber(modid = SavannaMod.MODID)
public class SpiderCommands {
    @SubscribeEvent
    public static void onRegisterCommands(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("antcolonies")
                .requires(source -> source.hasPermission(2))
                .then(Commands.literal("spider").then(Commands.literal("burrow")
                        .executes(c -> burrow(c.getSource(), BlockPos.containing(c.getSource().getPosition()), facing(c.getSource()), false))
                        .then(Commands.literal("force")
                                .executes(c -> burrow(c.getSource(), BlockPos.containing(c.getSource().getPosition()), facing(c.getSource()), true)))
                        .then(Commands.argument("pos", BlockPosArgument.blockPos())
                                .then(Commands.argument("facing", StringArgumentType.word())
                                        .suggests((c, b) -> SharedSuggestionProvider.suggest(List.of("north", "east", "south", "west"), b))
                                        .executes(c -> burrow(c.getSource(), BlockPosArgument.getLoadedBlockPos(c, "pos"),
                                                Direction.byName(StringArgumentType.getString(c, "facing")), false))
                                        .then(Commands.literal("force").executes(c -> burrow(c.getSource(), BlockPosArgument.getLoadedBlockPos(c, "pos"),
                                                Direction.byName(StringArgumentType.getString(c, "facing")), true)))))))
                .then(Commands.literal("spider").then(Commands.literal("dig")
                        .executes(c -> dig(c.getSource(), here(c.getSource()), facing(c.getSource()), -1, false))
                        .then(Commands.literal("force")
                                .executes(c -> dig(c.getSource(), here(c.getSource()), facing(c.getSource()), -1, true)))
                        .then(Commands.literal("start")
                                .executes(c -> start(c.getSource(), here(c.getSource()), facing(c.getSource()), false))
                                .then(Commands.literal("force")
                                        .executes(c -> start(c.getSource(), here(c.getSource()), facing(c.getSource()), true))))
                        .then(Commands.argument("stage", IntegerArgumentType.integer(0, SpiderDig.DONE))
                                .executes(c -> dig(c.getSource(), here(c.getSource()), facing(c.getSource()),
                                        IntegerArgumentType.getInteger(c, "stage"), false))
                                .then(Commands.literal("force").executes(c -> dig(c.getSource(), here(c.getSource()),
                                        facing(c.getSource()), IntegerArgumentType.getInteger(c, "stage"), true))))
                        .then(Commands.argument("pos", BlockPosArgument.blockPos())
                                .then(Commands.argument("facing", StringArgumentType.word())
                                        .suggests((c, b) -> SharedSuggestionProvider.suggest(List.of("north", "east", "south", "west"), b))
                                        .then(Commands.literal("start")
                                                .executes(c -> start(c.getSource(), BlockPosArgument.getLoadedBlockPos(c, "pos"),
                                                        Direction.byName(StringArgumentType.getString(c, "facing")), false))
                                                .then(Commands.literal("force").executes(c -> start(c.getSource(),
                                                        BlockPosArgument.getLoadedBlockPos(c, "pos"),
                                                        Direction.byName(StringArgumentType.getString(c, "facing")), true))))
                                        .then(Commands.argument("stage", IntegerArgumentType.integer(0, SpiderDig.DONE))
                                                .executes(c -> dig(c.getSource(), BlockPosArgument.getLoadedBlockPos(c, "pos"),
                                                        Direction.byName(StringArgumentType.getString(c, "facing")),
                                                        IntegerArgumentType.getInteger(c, "stage"), false))
                                                .then(Commands.literal("force").executes(c -> dig(c.getSource(),
                                                        BlockPosArgument.getLoadedBlockPos(c, "pos"),
                                                        Direction.byName(StringArgumentType.getString(c, "facing")),
                                                        IntegerArgumentType.getInteger(c, "stage"), true)))))))));
    }

    private static BlockPos here(CommandSourceStack source) {
        return BlockPos.containing(source.getPosition());
    }

    /** What each stage of the dig shows (the trips' names from the clips, {@code tools/spider_dig_clips.py}). */
    private static final String[] STAGES = {"the plain spot", "trip 1: the mouth's grass dug a quarter down",
            "trip 2: the mouth half dug", "trip 3: the mouth three quarters dug", "trip 4: through the grass",
            "trip 5: the shaft a quarter down", "trip 6: the shaft half down", "trip 7: the shaft three quarters down",
            "trip 8: the shaft's floor reached", "trip 9: the shaft opened toward the chamber",
            "trip 10: the chamber dug a quarter in", "trip 11: the chamber half dug", "trip 12: the chamber three quarters dug",
            "trip 13: the chamber hollowed", "the mouth lined with silk", "the threads laid round it: the finished burrow"};

    private static int dig(CommandSourceStack source, BlockPos feet, Direction facing, int stage, boolean force) {
        if (facing == null || facing.getAxis().isVertical()) {
            source.sendFailure(Component.literal("Facing must be north, east, south or west."));
            return 0;
        }
        ServerLevel level = source.getLevel();
        SpiderBurrow.Site site = SpiderBurrow.Site.under(feet, facing);
        int now = SpiderDig.stage(level, site);
        int to = stage >= 0 ? stage : Math.min(SpiderDig.DONE, now + 1);
        if (now == 0 && to > 0) {
            String why = SpiderBurrow.unfit(level, site);
            if (why != null && !force) {
                source.sendFailure(Component.literal("No spider burrow can be dug here: " + why + ". Add 'force' to dig it anyway."));
                return 0;
            }
        }
        SpiderDig.lay(level, site, to, Block.UPDATE_CLIENTS);
        int done = to;
        source.sendSuccess(() -> Component.literal("Spider dig at stage " + done + " of " + SpiderDig.DONE + " (" + STAGES[done]
                + "), its mouth at " + site.mouth().toShortString() + ", its chamber " + facing.getSerializedName() + "."), true);
        return 1;
    }

    /** A spider put at the spot to dig its burrow itself, from the stage the blocks show. */
    private static int start(CommandSourceStack source, BlockPos feet, Direction facing, boolean force) {
        if (facing == null || facing.getAxis().isVertical()) {
            source.sendFailure(Component.literal("Facing must be north, east, south or west."));
            return 0;
        }
        ServerLevel level = source.getLevel();
        SpiderBurrow.Site site = SpiderBurrow.Site.under(feet, facing);
        int now = SpiderDig.stage(level, site);
        if (now >= SpiderDig.DONE) {
            source.sendFailure(Component.literal("The burrow here is finished: nothing left to dig. Use 'spider burrow' for a spider in it,"
                    + " or 'spider dig 0' for the plain spot again."));
            return 0;
        }
        if (now == 0) {
            String why = SpiderBurrow.unfit(level, site);
            if (why != null && !force) {
                source.sendFailure(Component.literal("No spider burrow can be dug here: " + why + ". Add 'force' to dig it anyway."));
                return 0;
            }
        }
        var spider = com.antcolonies.savanna.animal.KingBaboonSpiderEntity.digging(level, site, 1.0F);
        if (spider == null) {
            source.sendFailure(Component.literal("No spider could be put here to dig."));
            return 0;
        }
        source.sendSuccess(() -> Component.literal("A spider digs its burrow from stage " + now + " of " + SpiderDig.DONE + " (" + STAGES[now]
                + "), its mouth at " + site.mouth().toShortString() + ", its chamber " + facing.getSerializedName()
                + ": about " + Math.max(1, Math.round((SpiderDig.DONE - now) * 7.0F / SpiderDig.DONE)) + " minutes to the finished burrow."), true);
        return 1;
    }

    private static Direction facing(CommandSourceStack source) {
        return Direction.fromYRot(source.getRotation().y);
    }

    private static int burrow(CommandSourceStack source, BlockPos feet, Direction facing, boolean force) {
        if (facing == null || facing.getAxis().isVertical()) {
            source.sendFailure(Component.literal("Facing must be north, east, south or west."));
            return 0;
        }
        ServerLevel level = source.getLevel();
        SpiderBurrow.Site site = SpiderBurrow.Site.under(feet, facing);
        String why = SpiderBurrow.unfit(level, site);
        if (why != null && !force) {
            source.sendFailure(Component.literal("No spider burrow fits here: " + why + ". Add 'force' to lay it anyway."));
            return 0;
        }
        SpiderBurrow.lay(level, site, Block.UPDATE_CLIENTS);
        com.antcolonies.savanna.animal.KingBaboonSpiderEntity.inBurrow(level, site);
        source.sendSuccess(() -> Component.literal("Laid a spider burrow, its mouth at " + site.mouth().toShortString()
                + ", its chamber " + facing.getSerializedName() + " off the shaft's foot, a spider in it (up at 18:00, out at 19:00,"
                + " down at 5:30)."), true);
        return 1;
    }
}
