package com.antcolonies.savanna.command;

import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.worldgen.DryGroundFeature;
import com.antcolonies.savanna.worldgen.GrassFieldsFeature;
import com.mojang.brigadier.arguments.IntegerArgumentType;

import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/**
 * {@code /antcolonies land dry <chunks>}: the dry savanna's ground and grass fields laid by new land's own two rules
 * ({@link DryGroundFeature#lay}, {@link GrassFieldsFeature#lay}) on the grass blocks round the runner, as in the driest
 * land: to look at them without a new world, for the film and for measuring. {@code land bare <chunks>}: the ground
 * alone. The same place in the same world always gets the same trails.
 */
@EventBusSubscriber(modid = SavannaMod.MODID)
public class DryLandCommands {
    @SubscribeEvent
    public static void onRegisterCommands(RegisterCommandsEvent event) {
        for (boolean grass : new boolean[] {true, false}) {
            event.getDispatcher().register(Commands.literal("antcolonies").requires(source -> source.hasPermission(2))
                    .then(Commands.literal("land").then(Commands.literal(grass ? "dry" : "bare")
                            .then(Commands.argument("chunks", IntegerArgumentType.integer(0, 16))
                                    .executes(c -> lay(c.getSource(), IntegerArgumentType.getInteger(c, "chunks"), grass))))));
        }
    }

    private static int lay(CommandSourceStack source, int chunks, boolean grass) {
        ServerLevel level = source.getLevel();
        BlockPos at = BlockPos.containing(source.getPosition());
        int cx = at.getX() >> 4, cz = at.getZ() >> 4, ground = 0, plants = 0;
        for (int dx = -chunks; dx <= chunks; dx++) {
            for (int dz = -chunks; dz <= chunks; dz++) {
                int x0 = (cx + dx) << 4, z0 = (cz + dz) << 4;
                ground += DryGroundFeature.lay(level, x0, z0, level.getSeed(), 1, 1, 1, 1, true);
                plants += grass ? GrassFieldsFeature.lay(level, x0, z0, level.getSeed(), 1, 1, 1, 1, true) : 0;
            }
        }
        String said = ground + " blocks of dry ground and " + plants + " grass tufts laid over " + (2 * chunks + 1) * (2 * chunks + 1) + " chunks.";
        SavannaMod.LOGGER.info("[dry land] {} Round {}", said, at.toShortString());
        source.sendSuccess(() -> Component.literal(said), true);
        return ground + plants;
    }
}
