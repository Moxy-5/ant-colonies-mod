package com.antcolonies.savanna.command;

import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.worldgen.BoulderFeature;
import com.antcolonies.savanna.worldgen.BoulderShape;
import com.antcolonies.savanna.worldgen.DryGroundFeature;
import com.antcolonies.savanna.worldgen.GrassFieldsFeature;
import com.mojang.brigadier.arguments.IntegerArgumentType;

import java.util.Locale;

import org.jetbrains.annotations.Nullable;

import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/**
 * {@code /antcolonies land dry <chunks>}: the dry savanna's ground and grass fields laid by new land's own two rules
 * ({@link DryGroundFeature#lay}, {@link GrassFieldsFeature#lay}) on the grass blocks round the runner, as in the driest
 * land: to look at them without a new world, for the film and for measuring. {@code land bare <chunks>}: the ground
 * alone. The same place in the same world always gets the same trails. {@code land boulder [dome|balancing|whaleback]}:
 * a boulder 6 blocks in front of the runner on grass or bare earth, one of Neon's three at their own size, or any as new
 * land makes them.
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
        var boulder = Commands.literal("boulder").executes(c -> boulder(c.getSource(), null));
        for (BoulderShape.Kind kind : BoulderShape.Kind.values()) {
            boulder.then(Commands.literal(kind.name().toLowerCase(Locale.ROOT)).executes(c -> boulder(c.getSource(), kind)));
        }
        event.getDispatcher().register(Commands.literal("antcolonies").requires(source -> source.hasPermission(2)).then(Commands.literal("land").then(boulder)));
    }

    private static int boulder(CommandSourceStack source, @Nullable BoulderShape.Kind kind) {
        ServerLevel level = source.getLevel();
        double way = Math.toRadians(source.getRotation().y);
        int x = Mth.floor(source.getPosition().x - 6 * Math.sin(way)), z = Mth.floor(source.getPosition().z + 6 * Math.cos(way));
        BoulderShape shape = kind == null ? BoulderFeature.any(level.getRandom()) : new BoulderShape(kind, level.getRandom().nextInt(4), false, 1, kind.sink);
        BlockPos at = BoulderFeature.fits(level, shape, x, z, (cx, cz) -> true, true);
        if (at == null) {
            source.sendFailure(Component.literal("No room for a boulder there: it wants grass or bare earth, nearly level, with nothing on it."));
            return 0;
        }
        int set = BoulderFeature.lay(level, shape, at);
        source.sendSuccess(() -> Component.literal("A boulder of " + set + " blocks at " + at.toShortString() + "."), true);
        return set;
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
