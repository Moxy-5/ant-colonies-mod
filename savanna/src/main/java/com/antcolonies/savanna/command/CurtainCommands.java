package com.antcolonies.savanna.command;

import java.util.Comparator;
import java.util.List;
import java.util.function.Consumer;

import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.curtain.CurtainPlan;
import com.antcolonies.savanna.curtain.CurtainRoom;
import com.antcolonies.savanna.curtain.LivingCurtain;
import com.antcolonies.savanna.entity.DriverAntQueenEntity;
import com.antcolonies.savanna.registry.SavannaEntities;
import com.mojang.brigadier.arguments.IntegerArgumentType;

import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/**
 * The driver ants' living curtain to look at ({@code docs/plans/driver-ants-game/curtain-game.md}):
 * <ul>
 * <li>{@code /antcolonies curtain room}: a tree on a bank of red soil in front of you, and in it, behind glass, the hollow with
 * the queen, her brood and the curtain. Stand on flat ground with about 12 blocks free ahead.</li>
 * <li>{@code /antcolonies curtain ants <n>}: how many ants the nearest curtain has; they climb in or out.</li>
 * <li>{@code /antcolonies curtain real <n>}: how many of those are real driver ants (0 to 150).</li>
 * <li>{@code /antcolonies curtain day} and {@code night}: everybody home, or most out hunting.</li>
 * <li>{@code /antcolonies curtain fright}: as if the glass were broken: they drop, run about and climb back up.</li>
 * <li>{@code /antcolonies curtain info}, and {@code /antcolonies curtain off}: the nearest curtain is taken away, the room stays.</li>
 * </ul>
 */
@EventBusSubscriber(modid = SavannaMod.MODID)
public final class CurtainCommands {
    /** How far from the player the window is put, and how far a curtain is looked for (blocks). */
    private static final int AHEAD = 5, REACH = 96;

    private CurtainCommands() {
    }

    @SubscribeEvent
    public static void onRegisterCommands(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("antcolonies")
                .requires(source -> source.hasPermission(2))
                .then(Commands.literal("curtain")
                        .then(Commands.literal("room").executes(c -> room(c.getSource())))
                        .then(Commands.literal("ants").then(Commands.argument("n", IntegerArgumentType.integer(0, LivingCurtain.MOST))
                                .executes(c -> tell(c.getSource(), curtain -> curtain.setAnts(IntegerArgumentType.getInteger(c, "n"))))))
                        .then(Commands.literal("real").then(Commands.argument("n", IntegerArgumentType.integer(0, LivingCurtain.MOST_REAL))
                                .executes(c -> tell(c.getSource(), curtain -> curtain.setReal(IntegerArgumentType.getInteger(c, "n"))))))
                        .then(Commands.literal("day").executes(c -> tell(c.getSource(), curtain -> curtain.setNight(false))))
                        .then(Commands.literal("night").executes(c -> tell(c.getSource(), curtain -> curtain.setNight(true))))
                        .then(Commands.literal("fright").executes(c -> tell(c.getSource(), curtain -> curtain.frighten(c.getSource().getPosition()))))
                        .then(Commands.literal("info").executes(c -> tell(c.getSource(), curtain -> { })))
                        .then(Commands.literal("off").executes(c -> off(c.getSource())))));
    }

    private static int room(CommandSourceStack source) {
        ServerLevel level = source.getLevel();
        Direction ahead = Direction.fromYRot(source.getRotation().y);
        BlockPos ground = BlockPos.containing(source.getPosition()).relative(ahead, AHEAD);
        while (ground.getY() > level.getMinBuildHeight() + 1 && level.getBlockState(ground.below()).getCollisionShape(level, ground.below()).isEmpty()) {
            ground = ground.below();
        }
        CurtainRoom.Built room = CurtainRoom.build(level, ground, ahead.getOpposite());
        AABB about = AABB.ofSize(room.origin(), 12, 8, 12);
        level.getEntitiesOfClass(LivingCurtain.class, about).forEach(LivingCurtain::discard);
        level.getEntitiesOfClass(DriverAntQueenEntity.class, about).forEach(DriverAntQueenEntity::discard);
        Direction front = room.front();
        LivingCurtain curtain = SavannaEntities.LIVING_CURTAIN.get().create(level);
        DriverAntQueenEntity queen = SavannaEntities.DRIVER_ANT_QUEEN.get().create(level);
        if (curtain == null || queen == null) {
            return 0;
        }
        Vec3 middle = room.origin();
        curtain.moveTo(middle.x, middle.y, middle.z, front.toYRot(), 0.0F);
        level.addFreshEntity(curtain);
        // she lies along the room, her head to the left as one looks in
        float along = front.getClockWise().toYRot();
        Vec3 forward = Vec3.atLowerCornerOf(front.getClockWise().getNormal()).scale(0.33);     // (her place is under her chest)
        queen.moveTo(middle.x + forward.x, middle.y, middle.z + forward.z, along, 0.0F);
        queen.setYBodyRot(along);
        queen.setYHeadRot(along);
        queen.setNoAi(true);
        queen.setPersistenceRequired();
        level.addFreshEntity(queen);
        say(source, "Driver ants: the room is " + AHEAD + " blocks ahead of you. " + about(curtain));
        return 1;
    }

    private static LivingCurtain nearest(CommandSourceStack source) {
        List<LivingCurtain> all = source.getLevel().getEntitiesOfClass(LivingCurtain.class, AABB.ofSize(source.getPosition(), REACH * 2, REACH * 2, REACH * 2));
        return all.stream().min(Comparator.comparingDouble(c -> c.distanceToSqr(source.getPosition()))).orElse(null);
    }

    private static int tell(CommandSourceStack source, Consumer<LivingCurtain> what) {
        LivingCurtain curtain = nearest(source);
        if (curtain == null) {
            source.sendFailure(Component.literal("No living curtain within " + REACH + " blocks. Make one with /antcolonies curtain room"));
            return 0;
        }
        what.accept(curtain);
        say(source, about(curtain));
        return 1;
    }

    private static int off(CommandSourceStack source) {
        LivingCurtain curtain = nearest(source);
        if (curtain == null) {
            source.sendFailure(Component.literal("No living curtain within " + REACH + " blocks."));
            return 0;
        }
        curtain.discard();
        say(source, "The curtain is gone; the room stays.");
        return 1;
    }

    private static String about(LivingCurtain curtain) {
        CurtainPlan plan = CurtainPlan.current();
        if (plan.problem != null) {
            return "The curtain has no ants: " + plan.problem;
        }
        return "The curtain has " + curtain.ants() + " ants (at most " + plan.slots.size() + "), " + curtain.real() + " of them real; it is "
                + (curtain.isNight() ? "night: about " + Math.round(curtain.ants() * LivingCurtain.NIGHT) + " hang, the others are out." : "day: all of them hang.");
    }

    private static void say(CommandSourceStack source, String text) {
        source.sendSuccess(() -> Component.literal(text), false);
    }
}
