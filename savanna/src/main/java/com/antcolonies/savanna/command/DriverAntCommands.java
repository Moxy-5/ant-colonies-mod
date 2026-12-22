package com.antcolonies.savanna.command;

import com.antcolonies.savanna.SavannaMod;
import com.mojang.brigadier.arguments.IntegerArgumentType;

import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/**
 * The driver ants' drawn carpet to look at (step 1 of {@code docs/plans/driver-ants.md}, a throwaway test):
 * {@code /antcolonies driver_carpet [ants]} sets a swarm out from where the player stands, the way they look;
 * {@code /antcolonies driver_carpet off} takes every one away. The swarm is one unseen armor stand whose name holds its
 * numbers; the player's own game draws the ants ({@code client/driver}). They cannot be touched and do nothing.
 */
@EventBusSubscriber(modid = SavannaMod.MODID)
public final class DriverAntCommands {
    private static final String NAME = "driver carpet ";
    /** The front starts this far out, so there is a swarm to see at once (blocks). */
    private static final int FRONT = 22;

    private DriverAntCommands() {
    }

    public static boolean isCarpet(ArmorStand stand) {
        // (a marker stand cannot be made by hand, so no player's own stand is ever taken for one)
        return stand.isMarker() && stand.getCustomName() != null && stand.getCustomName().getString().matches(NAME + "\\d{1,4} \\d{1,2} \\d{1,18}");
    }

    @SubscribeEvent
    public static void onRegisterCommands(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("antcolonies")
                .requires(source -> source.hasPermission(2))
                .then(Commands.literal("driver_carpet")
                        .executes(context -> lay(context.getSource(), 600))
                        .then(Commands.literal("off").executes(context -> clear(context.getSource())))
                        .then(Commands.argument("ants", IntegerArgumentType.integer(1, 5000))
                                .executes(context -> lay(context.getSource(), IntegerArgumentType.getInteger(context, "ants"))))));
    }

    private static int lay(CommandSourceStack source, int ants) {
        ServerLevel level = source.getLevel();
        Vec3 at = source.getPosition();
        while (at.y > level.getMinBuildHeight() + 1 && level.getBlockState(BlockPos.containing(at).below())
                .getCollisionShape(level, BlockPos.containing(at).below()).isEmpty()) {
            at = at.subtract(0, 1, 0);                                          // set out while flying: down to the ground
        }
        ArmorStand stand = new ArmorStand(level, at.x, at.y, at.z);
        CompoundTag tag = new CompoundTag();
        tag.putBoolean("Marker", true);
        tag.putBoolean("Invisible", true);
        stand.readAdditionalSaveData(tag);
        stand.setNoGravity(true);
        stand.setInvulnerable(true);
        stand.setYRot(source.getRotation().y);
        stand.setCustomName(Component.literal(NAME + ants + " " + FRONT + " " + level.getGameTime()));
        level.addFreshEntity(stand);
        source.sendSuccess(() -> Component.literal("Driver ants: " + ants + " drawn ants set out the way you look. Take them away with"
                + " /antcolonies driver_carpet off"), false);
        return ants;
    }

    private static int clear(CommandSourceStack source) {
        var stands = source.getLevel().getEntities(EntityType.ARMOR_STAND, DriverAntCommands::isCarpet);
        stands.forEach(ArmorStand::discard);
        source.sendSuccess(() -> Component.literal("Driver ants: " + stands.size() + " drawn swarm(s) near here taken away"), false);
        return stands.size();
    }
}
