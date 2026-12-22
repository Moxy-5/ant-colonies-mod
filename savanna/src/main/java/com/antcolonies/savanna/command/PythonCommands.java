package com.antcolonies.savanna.command;

import java.util.Comparator;
import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.animal.RockPythonEntity;
import com.mojang.brigadier.arguments.DoubleArgumentType;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.AABB;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/**
 * The rock python's commands (2026-12-10, its hunt, {@code docs/plans/python-hunt.md}), under the shared
 * {@code /antcolonies} name.
 * <ul>
 * <li>{@code /antcolonies python hunt}: the nearest python is hungry at once and hunts now, at any time of day: it looks
 * for a warthog family's burrow within 48 blocks with a young one it can take out, lies in wait on their way home and
 * takes the first young of its size that comes by (till the family is in).</li>
 * <li>{@code /antcolonies python full <days>}: the nearest python is full for that many days (0: hungry).</li>
 * <li>{@code /antcolonies python info}: the nearest python's hunt.</li>
 * </ul>
 */
@EventBusSubscriber(modid = SavannaMod.MODID)
public class PythonCommands {
    /** The nearest python is looked for this far round (blocks). */
    static final int REACH = 64;

    @SubscribeEvent
    public static void onRegisterCommands(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("antcolonies")
                .requires(source -> source.hasPermission(2))
                .then(Commands.literal("python")
                        .then(Commands.literal("hunt").executes(c -> hunt(c.getSource())))
                        .then(Commands.literal("info").executes(c -> info(c.getSource())))
                        .then(Commands.literal("full")
                                .then(Commands.argument("days", DoubleArgumentType.doubleArg(0.0, 30.0))
                                        .executes(c -> full(c.getSource(), DoubleArgumentType.getDouble(c, "days")))))));
    }

    private static RockPythonEntity nearest(CommandSourceStack source) {
        net.minecraft.world.phys.Vec3 at = source.getPosition();
        return source.getLevel().getEntitiesOfClass(RockPythonEntity.class, new AABB(BlockPos.containing(at)).inflate(REACH),
                        RockPythonEntity::isAlive).stream()
                .min(Comparator.comparingDouble(p -> p.distanceToSqr(at))).orElse(null);
    }

    private static int hunt(CommandSourceStack source) {
        RockPythonEntity p = nearest(source);
        if (p == null) {
            source.sendFailure(Component.literal("No python within " + REACH + " blocks."));
            return 0;
        }
        p.huntNow();
        source.sendSuccess(() -> Component.literal("The python at " + p.blockPosition().toShortString()
                + " is hungry and hunts now: it lies in wait on the way home of a warthog family within 48 blocks that has a young one out of its size."), true);
        return 1;
    }

    private static int full(CommandSourceStack source, double days) {
        RockPythonEntity p = nearest(source);
        if (p == null) {
            source.sendFailure(Component.literal("No python within " + REACH + " blocks."));
            return 0;
        }
        p.setFullDays(days);
        source.sendSuccess(() -> Component.literal("The python at " + p.blockPosition().toShortString() + ": " + p.huntAbout() + "."), true);
        return 1;
    }

    private static int info(CommandSourceStack source) {
        RockPythonEntity p = nearest(source);
        if (p == null) {
            source.sendFailure(Component.literal("No python within " + REACH + " blocks."));
            return 0;
        }
        source.sendSuccess(() -> Component.literal("The python at " + p.blockPosition().toShortString() + " (size "
                + String.format("%.2f", p.getScale()) + "): " + p.huntAbout() + "."), false);
        return 1;
    }
}
