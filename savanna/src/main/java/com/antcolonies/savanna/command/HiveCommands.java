package com.antcolonies.savanna.command;

import java.util.ArrayList;
import java.util.List;

import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.block.hive.HiveBlock;
import com.antcolonies.savanna.block.hive.HiveLooks;
import com.antcolonies.savanna.block.hive.HiveStage;
import com.antcolonies.savanna.block.hive.HiveWall;
import com.antcolonies.savanna.registry.HiveBlocks;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;

import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/**
 * The honey bees' hives put down by hand (the bees' plan {@code docs/plans/honey-bees-game.md}, stage 1):
 * <ul>
 * <li>{@code /antcolonies hive hanging <stage> [facing] [full|thinned|parted]}: a hanging comb under the block you look
 * at (it must hold one: wood or rock reaching down to its underside at the middle, not leaves); stages {@code stage_0}
 * to {@code stage_7}, {@code raided}, {@code abandoned}.</li>
 * <li>{@code /antcolonies hive acacia|baobab <stage> [closed|opened] [facing] [full|thinned|parted]}: a hollow-tree hive
 * in place of the block you look at (its upper block) and the one under it; stages {@code stage_1}, {@code stage_3},
 * {@code stage_5} to {@code stage_7}, {@code raided}, {@code abandoned}.</li>
 * <li>{@code /antcolonies hive wings <hard|seethrough>}: the wall bees' wings cut out or see-through (for the user's
 * pick; one game only).</li>
 * </ul>
 * The facing is the way the hive's front looks: toward you if left out (a hollow hive: out of the face you look at).
 * A hive already there is replaced.
 */
@EventBusSubscriber(modid = SavannaMod.MODID)
public final class HiveCommands {
    private static final List<String> FACINGS = List.of("north", "east", "south", "west");
    private static final List<String> WALLS = List.of("full", "thinned", "parted");

    private HiveCommands() {
    }

    @SubscribeEvent
    public static void onRegisterCommands(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("antcolonies").requires(source -> source.hasPermission(2))
                .then(Commands.literal("hive")
                        .then(Commands.literal("hanging").then(stage("hanging", false)))
                        .then(Commands.literal("acacia").then(stage("acacia", true)))
                        .then(Commands.literal("baobab").then(stage("baobab", true)))
                        .then(Commands.literal("wings")
                                .then(Commands.literal("hard").executes(c -> wings(c.getSource(), false)))
                                .then(Commands.literal("seethrough").executes(c -> wings(c.getSource(), true))))));
    }

    private static List<String> stages(boolean cavity) {
        List<String> out = new ArrayList<>();
        for (HiveStage s : cavity ? HiveStage.CAVITY : List.of(HiveStage.values())) {
            out.add(s.getSerializedName());
        }
        return out;
    }

    private static RequiredArgumentBuilder<CommandSourceStack, String> stage(String kind, boolean cavity) {
        RequiredArgumentBuilder<CommandSourceStack, String> wall = Commands.argument("wall", StringArgumentType.word())
                .suggests((c, b) -> SharedSuggestionProvider.suggest(WALLS, b))
                .executes(c -> put(c, kind, true, true));
        RequiredArgumentBuilder<CommandSourceStack, String> facing = Commands.argument("facing", StringArgumentType.word())
                .suggests((c, b) -> SharedSuggestionProvider.suggest(FACINGS, b))
                .executes(c -> put(c, kind, true, false)).then(wall);
        RequiredArgumentBuilder<CommandSourceStack, String> stage = Commands.argument("stage", StringArgumentType.word())
                .suggests((c, b) -> SharedSuggestionProvider.suggest(stages(cavity), b))
                .executes(c -> put(c, kind, false, false));
        if (cavity) {
            stage.then(Commands.argument("opening", StringArgumentType.word())
                    .suggests((c, b) -> SharedSuggestionProvider.suggest(List.of("closed", "opened"), b))
                    .executes(c -> put(c, kind, false, false)).then(facing));
        } else {
            stage.then(facing);
        }
        return stage;
    }

    private static String arg(CommandContext<CommandSourceStack> c, String name) {
        try {
            return StringArgumentType.getString(c, name);
        } catch (IllegalArgumentException missing) {
            return null;
        }
    }

    private static int put(CommandContext<CommandSourceStack> c, String kind, boolean facingGiven, boolean wallGiven) {
        CommandSourceStack source = c.getSource();
        boolean cavity = !kind.equals("hanging");
        HiveBlock hive = switch (kind) {
            case "acacia" -> HiveBlocks.ACACIA_CAVITY_HIVE.get();
            case "baobab" -> HiveBlocks.BAOBAB_CAVITY_HIVE.get();
            default -> HiveBlocks.HANGING_HIVE.get();
        };
        HiveStage stage = HiveStage.named(arg(c, "stage"));
        if (stage == null || !stages(cavity).contains(stage.getSerializedName())) {
            source.sendFailure(Component.literal("No " + kind + " hive stage " + arg(c, "stage") + "; one of " + stages(cavity)));
            return 0;
        }
        String opening = arg(c, "opening");
        if (opening != null && !opening.equals("closed") && !opening.equals("opened")) {
            source.sendFailure(Component.literal("closed or opened, not " + opening));
            return 0;
        }
        HiveWall wall = HiveWall.FULL;
        if (wallGiven) {
            String w = arg(c, "wall");
            if (!WALLS.contains(w)) {
                source.sendFailure(Component.literal("full, thinned or parted, not " + w));
                return 0;
            }
            wall = HiveWall.valueOf(w.toUpperCase(java.util.Locale.ROOT));
        }
        Entity runner = source.getEntity();
        HitResult hit = runner == null ? null : runner.pick(64, 0, false);
        if (!(hit instanceof BlockHitResult block) || hit.getType() != HitResult.Type.BLOCK) {
            source.sendFailure(Component.literal("Look at the block to hang the comb under (or the trunk block to hollow)."));
            return 0;
        }
        BlockPos upper = cavity ? block.getBlockPos() : block.getBlockPos().below();
        Direction facing = runner.getDirection().getOpposite();
        if (cavity && block.getDirection().getAxis().isHorizontal()) {
            facing = block.getDirection();
        }
        if (facingGiven) {
            facing = Direction.byName(arg(c, "facing"));
            if (facing == null || !facing.getAxis().isHorizontal()) {
                source.sendFailure(Component.literal("north, east, south or west, not " + arg(c, "facing")));
                return 0;
            }
        }
        String why = hive.put(source.getLevel(), upper, stage, facing, wall, "opened".equals(opening));
        if (why != null) {
            source.sendFailure(Component.literal("No hive: " + why + "."));
            return 0;
        }
        String said = kind + " hive " + stage.getSerializedName() + (cavity ? " " + (opening == null ? "closed" : opening) : "")
                + " facing " + facing.getName() + ", wall " + wall.getSerializedName() + ", upper block at " + upper.toShortString()
                + (hive.twoBlocks(source.getLevel().getBlockState(upper)) ? " (two blocks)" : " (one block)");
        source.sendSuccess(() -> Component.literal("Put a " + said + "."), true);
        return 1;
    }

    private static int wings(CommandSourceStack source, boolean seeThrough) {
        HiveLooks.seeThroughWings(seeThrough);
        source.sendSuccess(() -> Component.literal("Wall bees' wings now " + (seeThrough ? "see-through" : "hard-edged (cut out)")
                + "; the chunks are drawn again."), true);
        return 1;
    }
}
