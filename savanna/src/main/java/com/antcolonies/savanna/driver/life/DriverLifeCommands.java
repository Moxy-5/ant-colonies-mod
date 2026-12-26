package com.antcolonies.savanna.driver.life;

import java.util.function.Consumer;

import org.jetbrains.annotations.Nullable;

import com.antcolonies.colony.Caste;
import com.antcolonies.colony.Colony;
import com.antcolonies.colony.ColonyManager;
import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.SavannaSpecies;
import com.antcolonies.savanna.animal.SmallCreature;
import com.antcolonies.savanna.driver.DriverGround;
import com.antcolonies.savanna.driver.nest.DriverHome;
import com.antcolonies.savanna.driver.nest.DriverPlan;
import com.antcolonies.savanna.driver.nest.DriverSite;
import com.antcolonies.savanna.driver.trail.PlainAnts;
import com.antcolonies.savanna.entity.DriverAntEntity;
import com.antcolonies.savanna.registry.SavannaEntities;
import com.mojang.brigadier.arguments.IntegerArgumentType;

import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/**
 * The driver ant colony by command: {@code /antcolonies driver colony} (20 arrive under the nearest tree and dig),
 * {@code driver colony 20..150} (that nest is cut and lived in), {@code add <n>}, {@code real <n>}, {@code look}; and
 * {@code driver plain [n]}: so many ants with no nest, who make a trail of smell from a spot before the player (0: they go);
 * {@code driver cricket}: a cricket right before the plain ant nearest to the player; {@code driver find}: where the nearest colony is, however far.
 */
@EventBusSubscriber(modid = SavannaMod.MODID)
public final class DriverLifeCommands {
    private static final int REACH = 64, ARRIVE = 20, FROM_AFAR = 6, PLAIN = 30;

    private DriverLifeCommands() {
    }

    @SubscribeEvent
    public static void onRegisterCommands(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("antcolonies").requires(source -> source.hasPermission(2))
                .then(Commands.literal("driver")
                        .then(Commands.literal("colony").executes(c -> colony(c.getSource(), 0))
                                .then(Commands.argument("ants", IntegerArgumentType.integer(1, 150)).executes(c -> colony(c.getSource(), IntegerArgumentType.getInteger(c, "ants")))))
                        .then(Commands.literal("add").then(Commands.argument("n", IntegerArgumentType.integer(1, 150)).executes(c -> tell(c.getSource(), colony -> {
                            int more = Math.min(IntegerArgumentType.getInteger(c, "n"), colony.profile().colony().maxWorkers() - colony.getCount(Caste.WORKER));
                            if (more > 0) {
                                colony.population().addNewMembers(Caste.WORKER, c.getSource().getLevel().getGameTime() - colony.profile().worker().nurseUntilTicks(), more);
                            }
                        }))))
                        .then(Commands.literal("real").then(Commands.argument("n", IntegerArgumentType.integer(0, 150)).executes(c -> tell(c.getSource(),
                                colony -> DriverLife.of(colony).ifPresent(life -> life.setRealAnts(IntegerArgumentType.getInteger(c, "n")))))))
                        .then(Commands.literal("plain").executes(c -> plain(c.getSource(), PLAIN))
                                .then(Commands.argument("ants", IntegerArgumentType.integer(0, 150)).executes(c -> plain(c.getSource(), IntegerArgumentType.getInteger(c, "ants")))))
                        .then(Commands.literal("cricket").executes(c -> bug(c.getSource(), "cricket", SavannaEntities.FIELD_CRICKET.get())))
                        .then(Commands.literal("locust").executes(c -> bug(c.getSource(), "locust", SavannaEntities.SAVANNA_LOCUST.get())))
                        .then(Commands.literal("armored_cricket").executes(c -> bug(c.getSource(), "armored cricket", SavannaEntities.ARMORED_GROUND_CRICKET.get())))
                        .then(Commands.literal("spider").executes(c -> bug(c.getSource(), "king baboon spider", SavannaEntities.KING_BABOON_SPIDER.get())))
                        .then(Commands.literal("beetle").executes(c -> bug(c.getSource(), "rhinoceros beetle", SavannaEntities.RHINOCEROS_BEETLE.get())))
                        .then(Commands.literal("find").executes(c -> find(c.getSource())))
                        .then(Commands.literal("look").executes(c -> tell(c.getSource(), colony -> { })))));
    }

    private static int colony(CommandSourceStack source, int ants) {
        ServerLevel level = source.getLevel();
        DriverSite.Found found = DriverSite.near(level, BlockPos.containing(source.getPosition()), level.random.nextLong());
        DriverPlan plan = found.plan();
        if (plan == null) {
            source.sendFailure(Component.literal("Driver ants: no place for a nest here. " + found.why()));
            return 0;
        }
        BlockPos from = plan.waitPlace().relative(plan.front(), FROM_AFAR);
        BlockPos ground = DriverGround.highest(level, from);
        Colony colony = DriverColonies.make(level, ground == null ? DriverColonies.comesFrom(level, plan) : Vec3.atBottomCenterOf(ground), plan, ants == 0 ? ARRIVE : ants, ants > 0);
        if (colony == null) {
            source.sendFailure(Component.literal("Driver ants: the queen could not be made."));
            return 0;
        }
        source.sendSuccess(() -> Component.literal(ants == 0
                ? "Driver ants: a queen and " + ARRIVE + " workers arrive at the tree at " + plan.ground().toShortString() + " and will dig their nest under it."
                : "Driver ants: a colony of " + ants + " lives under the tree at " + plan.ground().toShortString() + "."), true);
        return 1;
    }

    /** The nearest colony of the land made so far. */
    private static int find(CommandSourceStack source) {
        BlockPos at = BlockPos.containing(source.getPosition());
        Colony colony = ColonyManager.get(source.getLevel()).getColonies().stream().filter(one -> one.getSpecies().equals(SavannaSpecies.DORYLUS))
                .min(java.util.Comparator.comparingDouble(one -> one.getCenter().distSqr(at))).orElse(null);
        if (colony == null) {
            source.sendFailure(Component.literal("Driver ants: no colony in the land made so far. They live under big savanna trees; go on into new land."));
            return 0;
        }
        BlockPos nest = colony.getCenter();
        source.sendSuccess(() -> Component.literal("Driver ants: the nearest colony, " + colony.getCount(Caste.WORKER) + " ants, is " + (int) Math.sqrt(nest.distSqr(at)) + " blocks away. ")
                .append(Component.literal("[" + nest.toShortString() + "]").withStyle(style -> style.withColor(net.minecraft.ChatFormatting.GREEN)
                        .withClickEvent(new net.minecraft.network.chat.ClickEvent(net.minecraft.network.chat.ClickEvent.Action.SUGGEST_COMMAND, "/tp @s " + nest.getX() + " " + (nest.getY() + 1) + " " + nest.getZ())))), false);
        return 1;
    }

    private static int plain(CommandSourceStack source, int ants) {
        ServerLevel level = source.getLevel();
        int gone = PlainAnts.clear(level, source.getPosition(), REACH);
        if (ants == 0) {
            source.sendSuccess(() -> Component.literal("Driver ants: " + gone + " ants on their trail taken away."), true);
            return gone;
        }
        BlockPos home = DriverGround.nearest(level, BlockPos.containing(source.getPosition().add(Vec3.directionFromRotation(0.0F, source.getRotation().y).scale(3.0))));
        if (home == null) {
            source.sendFailure(Component.literal("Driver ants: there is no ground before you."));
            return 0;
        }
        PlainAnts.make(level, home, ants);
        source.sendSuccess(() -> Component.literal("Driver ants: " + ants + " ants begin a trail at " + home.toShortString() + "."), true);
        return ants;
    }

    /** One of the bugs they catch, before the ant nearest to the player. */
    private static int bug(CommandSourceStack source, String name, EntityType<? extends SmallCreature> kind) {
        ServerLevel level = source.getLevel();
        Vec3 at = source.getPosition();
        DriverAntEntity ant = level.getEntitiesOfClass(DriverAntEntity.class, AABB.ofSize(at, REACH, REACH, REACH), one -> one.trail() != null && one.isAlive()).stream()
                .min(java.util.Comparator.comparingDouble(one -> one.distanceToSqr(at))).orElse(null);
        if (ant == null) {
            source.sendFailure(Component.literal("Driver ants: no ants on a trail near you. First: /antcolonies driver plain"));
            return 0;
        }
        SmallCreature bug = kind.create(level);
        if (bug == null) {
            return 0;
        }
        Vec3 ahead = ant.position().add(Vec3.directionFromRotation(0.0F, ant.yBodyRot).scale(0.2 + kind.getWidth() / 2.0));
        bug.moveTo(ahead.x, ahead.y, ahead.z, ant.yBodyRot + 90.0F, 0.0F);
        if (!level.noCollision(bug)) {
            bug.moveTo(ant.getX(), ant.getY(), ant.getZ(), ant.yBodyRot + 90.0F, 0.0F);
        }
        bug.setPersistenceRequired();
        level.addFreshEntity(bug);
        source.sendSuccess(() -> Component.literal("Driver ants: a " + name + " before the ant at " + ant.blockPosition().toShortString() + "."), true);
        return 1;
    }

    @Nullable
    private static Colony nearest(CommandSourceStack source) {
        BlockPos at = BlockPos.containing(source.getPosition()); // (a colony without a queen too)
        return ColonyManager.get(source.getLevel()).getColonies().stream().filter(colony -> colony.getSpecies().equals(SavannaSpecies.DORYLUS) && colony.getCenter().closerThan(at, REACH))
                .min(java.util.Comparator.comparingDouble(colony -> colony.getCenter().distSqr(at))).orElse(null);
    }

    private static int tell(CommandSourceStack source, Consumer<Colony> what) {
        Colony colony = nearest(source);
        if (colony == null) {
            source.sendFailure(Component.literal("No driver ant colony within " + REACH + " blocks. Make one with /antcolonies driver colony"));
            return 0;
        }
        what.accept(colony);
        ColonyManager.get(source.getLevel()).markChanged();
        source.sendSuccess(() -> Component.literal(describe(source.getLevel(), colony)), false);
        return 1;
    }

    /** The colony in words. */
    static String describe(ServerLevel level, Colony colony) {
        int members = colony.getCount(Caste.WORKER), real = colony.population().realMembers(level).size();
        DriverHome home = DriverHome.of(colony).orElseThrow();
        var queen = colony.getQueen(level);
        return "Driver ants at " + colony.getCenter().toShortString() + ": " + members + " workers, " + real + " of them real; the room is "
                + (home.roomReady() ? "ready (stage " + home.stage() + ")" : "not dug yet") + "; "
                + (queen == null ? "no queen in sight" : home.roomReady() && home.plan() != null && queen instanceof com.antcolonies.savanna.entity.DriverAntQueenEntity one && DriverQueenGoal.liesAt(one, home.plan()) ? "the queen lies in her place" : "the queen is at " + queen.blockPosition().toShortString() + (queen instanceof com.antcolonies.savanna.entity.DriverAntQueenEntity one ? " (" + DriverQueenGoal.describe(one) + ")" : ""))
                + "; food " + DriverFood.of(colony).map(DriverFood::count).orElse(0) + "; " + colony.brood().countEggs(level) + " eggs, " + colony.brood().countLarvae(level) + " grubs; " + DriverNapGoal.asleep(level, colony) + " asleep; "
                + DriverRaid.of(colony).map(DriverRaid::describe).orElse("") + "; "
                + DriverLife.of(colony).map(life -> life.curtain(level)).map(curtain -> curtain.ants() + " ants in the curtain").orElse("no curtain");
    }
}
