package com.antcolonies.savanna.command;

import java.util.List;

import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.animal.SpiderBurrow;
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
                                                Direction.byName(StringArgumentType.getString(c, "facing")), true))))))));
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
