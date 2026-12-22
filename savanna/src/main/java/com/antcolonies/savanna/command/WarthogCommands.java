package com.antcolonies.savanna.command;

import java.util.Comparator;
import java.util.List;

import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.animal.WarthogBurrow;
import com.antcolonies.savanna.animal.WarthogEntity;

import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.coordinates.BlockPosArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.AABB;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/**
 * The warthogs' commands (step 2, part A), under the shared {@code /antcolonies} name.
 * <ul>
 * <li>{@code /antcolonies warthog burrow}: digs a whole burrow with its top where you stand, the way you face (or, if
 * that way does not fit, the flattest way that does), and gives it to the nearest family without one; says why not when
 * none fits. {@code force} digs it the way you face whatever the ground (to look at it).</li>
 * <li>{@code /antcolonies warthog burrow <pos> <north|east|south|west> [force]}: the same at a place and facing (the
 * films' way in).</li>
 * <li>{@code /antcolonies warthog due}: the nearest grown sow's litter is due now (step 3, births): she gives birth the
 * next time she lies down for the night, in her burrow's chamber (or at home with no burrow).</li>
 * <li>{@code /antcolonies warthog ready}: the nearest grown sow is ready for a boar at once (her wait since her last
 * litter over); a grown boar within 160 blocks visits her on an afternoon (14:00 to 17:30).</li>
 * </ul>
 */
@EventBusSubscriber(modid = SavannaMod.MODID)
public class WarthogCommands {
    /** A family without a burrow is looked for this far round (blocks). */
    static final int FAMILY_REACH = 64;

    @SubscribeEvent
    public static void onRegisterCommands(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("antcolonies")
                .requires(source -> source.hasPermission(2))
                .then(Commands.literal("warthog")
                        .then(Commands.literal("due").executes(c -> due(c.getSource())))
                        .then(Commands.literal("ready").executes(c -> ready(c.getSource())))
                        .then(Commands.literal("burrow")
                        .executes(c -> burrow(c.getSource(), BlockPos.containing(c.getSource().getPosition()), facing(c.getSource()), false, true))
                        .then(Commands.literal("force")
                                .executes(c -> burrow(c.getSource(), BlockPos.containing(c.getSource().getPosition()), facing(c.getSource()), true, false)))
                        .then(Commands.argument("pos", BlockPosArgument.blockPos())
                                .then(Commands.argument("facing", com.mojang.brigadier.arguments.StringArgumentType.word())
                                        .suggests((c, b) -> net.minecraft.commands.SharedSuggestionProvider.suggest(
                                                List.of("north", "east", "south", "west"), b))
                                        .executes(c -> burrow(c.getSource(), BlockPosArgument.getLoadedBlockPos(c, "pos"),
                                                Direction.byName(com.mojang.brigadier.arguments.StringArgumentType.getString(c, "facing")), false, false))
                                        .then(Commands.literal("force").executes(c -> burrow(c.getSource(), BlockPosArgument.getLoadedBlockPos(c, "pos"),
                                                Direction.byName(com.mojang.brigadier.arguments.StringArgumentType.getString(c, "facing")), true, false))))))));
    }

    /** The nearest grown sow within {@link #FAMILY_REACH} of the command's place (null: none). */
    private static WarthogEntity nearestSow(CommandSourceStack source) {
        net.minecraft.world.phys.Vec3 at = source.getPosition();
        return source.getLevel().getEntitiesOfClass(WarthogEntity.class, new AABB(BlockPos.containing(at)).inflate(FAMILY_REACH),
                        w -> w.isAlive() && w.grownUp() && !w.life().isMale()).stream()
                .min(Comparator.comparingDouble(w -> w.distanceToSqr(at))).orElse(null);
    }

    private static int due(CommandSourceStack source) {
        WarthogEntity sow = nearestSow(source);
        if (sow == null) {
            source.sendFailure(Component.literal("No grown sow within " + FAMILY_REACH + " blocks."));
            return 0;
        }
        sow.setCarrying(0);
        String who = sow.breeder() ? "" : " (not her family's leading sow, so she will not breed again by herself)";
        source.sendSuccess(() -> Component.literal("The sow at " + sow.blockPosition().toShortString()
                + "'s litter is due: born when she next lies down for the night" + (sow.burrow() != null ? " in her burrow" : " at home") + who + "."), true);
        return 1;
    }

    private static int ready(CommandSourceStack source) {
        WarthogEntity sow = nearestSow(source);
        if (sow == null) {
            source.sendFailure(Component.literal("No grown sow within " + FAMILY_REACH + " blocks."));
            return 0;
        }
        sow.life().setRestLeft(0);
        sow.setCarrying(-1);
        String who = sow.breeder() ? "" : " She is not her family's leading sow (her mother leads), so no boar will come.";
        source.sendSuccess(() -> Component.literal("The sow at " + sow.blockPosition().toShortString()
                + " is ready: a grown boar within 160 blocks will visit her between 14:00 and 17:30." + who), true);
        return 1;
    }

    private static Direction facing(CommandSourceStack source) {
        return Direction.fromYRot(source.getRotation().y);
    }

    private static int burrow(CommandSourceStack source, BlockPos at, Direction facing, boolean force, boolean anyWay) {
        if (facing == null || facing.getAxis().isVertical()) {
            source.sendFailure(Component.literal("Facing must be north, east, south or west."));
            return 0;
        }
        ServerLevel level = source.getLevel();
        WarthogBurrow.Site site = new WarthogBurrow.Site(at, facing);
        String why = WarthogBurrow.unfit(level, site, level.getSeaLevel());
        if (why != null && !force && anyWay) {
            WarthogBurrow.Site other = WarthogBurrow.best(level, at, level.getSeaLevel(), level.getRandom());
            if (other != null) {
                site = other;
                why = null;
            }
        }
        if (why != null && !force) {
            source.sendFailure(Component.literal("No burrow fits here: " + why + ". Add 'force' to dig it anyway."));
            return 0;
        }
        final WarthogBurrow.Site dug = site;
        WarthogBurrow.digWhole(level, dug);
        WarthogEntity owner = level.getEntitiesOfClass(WarthogEntity.class, new AABB(at).inflate(FAMILY_REACH),
                        w -> w.burrow() == null && w.grownUp()).stream()
                .min(Comparator.comparingDouble(w -> w.distanceToSqr(at.getX() + 0.5, at.getY(), at.getZ() + 0.5))).orElse(null);
        int given = 0;
        if (owner != null) {
            for (WarthogEntity w : owner.family().isEmpty() ? List.of(owner) : owner.family()) {
                w.setBurrow(dug);
                given++;
            }
            if (!owner.family().contains(owner)) {
                owner.setBurrow(dug);
                given++;
            }
        }
        BlockPos top = dug.top();
        String to = given == 0 ? "no family without a burrow nearby" : "given to " + given + " warthog" + (given == 1 ? "" : "s");
        source.sendSuccess(() -> Component.literal("Dug a warthog burrow facing " + dug.facing().getSerializedName() + ", its top at "
                + top.toShortString() + "; " + to + "."), true);
        return 1;
    }
}
