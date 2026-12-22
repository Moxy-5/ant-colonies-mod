package com.antcolonies.savanna.command;

import java.util.ArrayList;
import java.util.List;

import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.bee.FlowerSurvey;
import com.antcolonies.savanna.bee.Hive;
import com.antcolonies.savanna.bee.HiveBook;
import com.antcolonies.savanna.bee.HiveLife;
import com.antcolonies.savanna.block.hive.HiveBlock;
import com.antcolonies.savanna.block.hive.HiveStage;
import com.antcolonies.savanna.block.hive.HiveWall;
import com.antcolonies.savanna.registry.HiveBlocks;
import com.mojang.brigadier.arguments.DoubleArgumentType;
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
 * <li>{@code /antcolonies hive wild}: the big living tree nearest you (within 48 blocks) gets the wild hive new land
 * would give it (stage 7, {@code worldgen/WildHives}; its dice for having one left out): a hollow or a comb under a limb,
 * its page as new land's, or an empty old comb when a living hive is within 100 blocks.</li>
 * <li>{@code /antcolonies hive near}: the five hives nearest you (living or empty) and where they are.</li>
 * <li>{@code /antcolonies hive info}: the numbers of the hive you look at (stage 2, the hive book; stage 5: smoked, and
 * how many times it was taken from).</li>
 * <li>{@code /antcolonies hive cut comb|bottle}: take comb or honey from the hive you look at, as with shears or a bottle
 * (stage 5; a spectator angers nothing).</li>
 * <li>{@code /antcolonies hive days <days>}: the hive you look at lives that many days at once (the same sums as time
 * away), then its block shows them.</li>
 * <li>{@code /antcolonies hive cups}, {@code /antcolonies hive swarm} and {@code /antcolonies hive leave}: the hive you look
 * at raises queen cups now (a mature comb shows {@code stage_7}); sends its swarm out now, whatever the hour (a cluster
 * sets off for its home); leaves whole now (stage 6; seen, as real swarms).</li>
 * <li>{@code /antcolonies hive anger [target]} and {@code /antcolonies hive warn [target]}: the hive you look at erupts
 * at a creature (you if left out), or gives it the warning first (stage 4; the films' targets are still mobs, as the
 * film camera is a spectator).</li>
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
                        .then(Commands.literal("info").executes(c -> info(c.getSource())))
                        .then(Commands.literal("wild").executes(c -> wild(c.getSource())))
                        .then(Commands.literal("near").executes(c -> near(c.getSource())))
                        .then(Commands.literal("cut")
                                .then(Commands.literal("comb").executes(c -> cut(c.getSource(), com.antcolonies.savanna.bee.HiveHarvest.Take.COMB)))
                                .then(Commands.literal("bottle").executes(c -> cut(c.getSource(), com.antcolonies.savanna.bee.HiveHarvest.Take.BOTTLE))))
                        .then(Commands.literal("days").then(Commands.argument("days", DoubleArgumentType.doubleArg(0.01, 1000))
                                .executes(c -> days(c.getSource(), DoubleArgumentType.getDouble(c, "days")))))
                        .then(Commands.literal("cups").executes(c -> swarm(c.getSource(), 0, null))
                                .then(Commands.argument("at", net.minecraft.commands.arguments.coordinates.BlockPosArgument.blockPos())
                                        .executes(c -> swarm(c.getSource(), 0, net.minecraft.commands.arguments.coordinates.BlockPosArgument.getLoadedBlockPos(c, "at")))))
                        .then(Commands.literal("swarm").executes(c -> swarm(c.getSource(), 1, null))
                                .then(Commands.argument("at", net.minecraft.commands.arguments.coordinates.BlockPosArgument.blockPos())
                                        .executes(c -> swarm(c.getSource(), 1, net.minecraft.commands.arguments.coordinates.BlockPosArgument.getLoadedBlockPos(c, "at")))))
                        .then(Commands.literal("leave").executes(c -> swarm(c.getSource(), 2, null))
                                .then(Commands.argument("at", net.minecraft.commands.arguments.coordinates.BlockPosArgument.blockPos())
                                        .executes(c -> swarm(c.getSource(), 2, net.minecraft.commands.arguments.coordinates.BlockPosArgument.getLoadedBlockPos(c, "at")))))
                        .then(Commands.literal("anger").executes(c -> anger(c.getSource(), null, false))
                                .then(Commands.argument("target", net.minecraft.commands.arguments.EntityArgument.entity())
                                        .executes(c -> anger(c.getSource(), net.minecraft.commands.arguments.EntityArgument.getEntity(c, "target"), false))))
                        .then(Commands.literal("warn").executes(c -> anger(c.getSource(), null, true))
                                .then(Commands.argument("target", net.minecraft.commands.arguments.EntityArgument.entity())
                                        .executes(c -> anger(c.getSource(), net.minecraft.commands.arguments.EntityArgument.getEntity(c, "target"), true))))));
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

    /** The hive you look at (its upper block, from either half), or null with the reason sent. */
    private static Hive hiveAt(CommandSourceStack source, BlockPos at) {
        var state = source.getLevel().getBlockState(at);
        Hive h = state.getBlock() instanceof HiveBlock ? HiveBook.get(source.getLevel()).at(HiveBlock.upper(state) ? at : at.above()) : null;
        if (h == null) {
            source.sendFailure(Component.literal("No bees live in a hive there."));
        }
        return h;
    }

    private static Hive lookedAt(CommandSourceStack source) {
        Entity runner = source.getEntity();
        HitResult hit = runner == null ? null : runner.pick(64, 0, false);
        if (!(hit instanceof BlockHitResult block) || hit.getType() != HitResult.Type.BLOCK) {
            source.sendFailure(Component.literal("Look at a hive."));
            return null;
        }
        BlockPos at = block.getBlockPos();
        var state = source.getLevel().getBlockState(at);
        if (!(state.getBlock() instanceof HiveBlock)) {
            source.sendFailure(Component.literal("That is not a hive."));
            return null;
        }
        BlockPos upper = HiveBlock.upper(state) ? at : at.above();
        Hive h = HiveBook.get(source.getLevel()).at(upper);
        if (h == null) {
            source.sendFailure(Component.literal("No bees live in that hive (empty or raided)."));
        }
        return h;
    }

    private static int wild(CommandSourceStack source) {
        net.minecraft.server.level.ServerLevel level = source.getLevel();
        BlockPos me = BlockPos.containing(source.getPosition());
        com.antcolonies.savanna.tree.Forest.Tree best = null;
        double bestD = 48 * 48;
        for (com.antcolonies.savanna.tree.Forest.Tree t : com.antcolonies.savanna.tree.Forest.get(level).all()) {
            double d = t.foot.distSqr(me);
            if (d < bestD && t.living() && t.placedAge >= com.antcolonies.savanna.tree.TreeLife.YOUNG_END) {
                best = t;
                bestD = d;
            }
        }
        if (best == null) {
            source.sendFailure(Component.literal("No big living tree within 48 blocks."));
            return 0;
        }
        com.antcolonies.savanna.worldgen.TreePlacer.Placed shape = best.placedShape();
        // in the tree's first empty hole if it has one (the tree holes' step 4), else under a limb
        java.util.List<com.antcolonies.savanna.tree.TreeHoles.Place> holes = com.antcolonies.savanna.tree.TreeHoles.listed(level, best.foot, shape);
        com.antcolonies.savanna.worldgen.WildHives.Site site = com.antcolonies.savanna.worldgen.WildHives.site(shape, best.kind, best.placedAge, best.foot, holes);
        if (site == null) {
            source.sendFailure(Component.literal("The " + best.kind + " at " + best.foot.toShortString() + " has no place for a hive."));
            return 0;
        }
        BlockPos upper = best.foot.offset(site.at());
        net.minecraft.world.level.levelgen.structure.BoundingBox all = net.minecraft.world.level.levelgen.structure.BoundingBox.fromCorners(upper.below(2), upper.above(2));
        if (!com.antcolonies.savanna.worldgen.WildHives.put(level, site, best.foot, all, false)) {
            source.sendFailure(Component.literal("The " + best.kind + "'s place for a hive at " + upper.toShortString() + " is taken or its wood gone."));
            return 0;
        }
        HiveBook.get(level).unbook(upper);          // (put into loaded land it got a page at once; new land's hives get theirs here)
        HiveBook.takeIn(level, upper, site.settledDaysAgo());
        var state = level.getBlockState(upper);
        String stage = state.getBlock() instanceof HiveBlock hive ? hive.stage(state).getSerializedName() : "?";
        String said = "A wild hive (" + site.kind().name().toLowerCase(java.util.Locale.ROOT) + ", " + stage + ") in the " + best.kind
                + " at " + best.foot.toShortString() + ": its upper block at " + upper.toShortString() + ", facing " + site.facing().getName()
                + (!(state.getBlock() instanceof HiveBlock) ? " was taken away again (a hollow leaves its hole empty): a living hive is within 100 blocks"
                : HiveBook.get(level).at(upper) == null ? " (an empty old comb)" : "");
        source.sendSuccess(() -> Component.literal(said), true);
        return 1;
    }

    private static int near(CommandSourceStack source) {
        net.minecraft.server.level.ServerLevel level = source.getLevel();
        BlockPos me = BlockPos.containing(source.getPosition());
        HiveBook book = HiveBook.get(level);
        List<Object[]> all = new ArrayList<>();
        for (Hive h : book.all()) {
            all.add(new Object[] {h.pos, "living, comb " + h.comb});
        }
        for (BlockPos p : book.emptyHomes()) {
            all.add(new Object[] {p, "empty old comb"});
        }
        all.sort(java.util.Comparator.comparingDouble(o -> ((BlockPos) o[0]).distSqr(me)));
        if (all.isEmpty()) {
            source.sendFailure(Component.literal("No hives known in this world yet."));
            return 0;
        }
        StringBuilder b = new StringBuilder("Hives nearest you:");
        for (int i = 0; i < Math.min(5, all.size()); i++) {
            BlockPos p = (BlockPos) all.get(i)[0];
            b.append(String.format(java.util.Locale.ROOT, "%n  %s at %s, %.0f blocks", all.get(i)[1], p.toShortString(), Math.sqrt(p.distSqr(me))));
        }
        String said = b.toString();
        source.sendSuccess(() -> Component.literal(said), false);
        return all.size();
    }

    private static int info(CommandSourceStack source) {
        Hive h = lookedAt(source);
        if (h == null) {
            return 0;
        }
        var state = source.getLevel().getBlockState(h.pos);
        String stage = state.getBlock() instanceof HiveBlock hive ? hive.stage(state).getSerializedName() + ", wall "
                + state.getValue(HiveBlock.WALL).getSerializedName() : "?";
        String flowers = h.flowers < 0 ? "not looked round its land yet"
                : h.flowers + " flower points within " + FlowerSurvey.REACH + " blocks (" + h.spots.size() + " plants remembered)";
        String said = String.format(java.util.Locale.ROOT,
                "Hive at %s: %s, comb %d of %d (the next %.0f%% built); %,.0f bees of the %,.0f its comb holds; %.1f of %.1f kg honey; %s;"
                        + " a day %.2f kg brought in, %.2f eaten: %s.",
                h.pos.toShortString(), stage, h.comb, HiveLife.MATURE, h.building * 100, h.bees, HiveLife.room(h), h.honey,
                HiveLife.store(h), flowers, h.flowers < 0 ? 0 : HiveLife.income(h, h.flowers), HiveLife.upkeep(h), HiveLife.doing(h))
                + (com.antcolonies.savanna.bee.HiveSmoke.smoked(source.getLevel(), h.pos) ? " Smoked." : "")
                + " Taken from " + h.cuts + (h.cuts == 1 ? " time" : " times") + String.format(java.util.Locale.ROOT,
                        " (robbed %.1f of %.0f before it leaves).", h.robbed, HiveLife.ROBBED)
                + swarming(source.getLevel(), h);
        source.sendSuccess(() -> Component.literal(said), false);
        return 1;
    }

    /**
     * Takes comb or honey from the hive looked at as its runner would with shears or a bottle (stage 5): the honeycomb
     * drops at the comb, the honey bottle goes to the runner (or drops). A spectator (the film camera) takes it with no
     * anger, as the spectator never angers a hive; anyone else angers it unless it is smoked.
     */
    private static int cut(CommandSourceStack source, com.antcolonies.savanna.bee.HiveHarvest.Take take) {
        Entity runner = source.getEntity();
        HitResult hit = runner == null ? null : runner.pick(64, 0, false);
        if (!(hit instanceof BlockHitResult block) || hit.getType() != HitResult.Type.BLOCK
                || !(source.getLevel().getBlockState(block.getBlockPos()).getBlock() instanceof HiveBlock)) {
            source.sendFailure(Component.literal("Look at a hive."));
            return 0;
        }
        net.minecraft.world.entity.player.Player by = runner instanceof net.minecraft.world.entity.player.Player p && !p.isSpectator() ? p : null;
        net.minecraft.world.item.ItemStack got = com.antcolonies.savanna.bee.HiveHarvest.take(source.getLevel(), block.getBlockPos(), take, by);
        if (got == null) {
            source.sendFailure(Component.literal("Nothing came: its comb is out of reach (a closed hollow), too little honey in it, or dry old wax for a bottle."));
            return 0;
        }
        if (take == com.antcolonies.savanna.bee.HiveHarvest.Take.BOTTLE && runner instanceof net.minecraft.world.entity.player.Player p
                && p.getInventory().add(got)) {
            source.sendSuccess(() -> Component.literal("Took a honey bottle."), true);
            return 1;
        }
        net.minecraft.world.level.block.Block.popResource(source.getLevel(), block.getBlockPos(), got);
        source.sendSuccess(() -> Component.literal("Took " + got.getCount() + " " + got.getHoverName().getString() + "."), true);
        return 1;
    }

    /** Its swarming, for {@code info} (stage 6). */
    private static String swarming(net.minecraft.server.level.ServerLevel level, Hive h) {
        long now = HiveBook.get(level).at(h.pos) == null ? h.time : com.antcolonies.colony.Colony.dayTimeAt(level, h.pos);
        if (h.bivouac) {
            return String.format(java.util.Locale.ROOT, " A swarm's cluster: it sets off for its new home in %.1f game hours.",
                    Math.max(0, h.leaveAt - now) / 1000.0);
        }
        if (h.cupsSince != Long.MIN_VALUE) {
            return String.format(java.util.Locale.ROOT, " Queen cups for %.1f days: it swarms at %.0f days, between 9:00 and 15:00.",
                    (now - h.cupsSince) / 24000.0, HiveLife.CUPS_DAYS);
        }
        double since = h.settledAt == Long.MIN_VALUE ? 1.0E9 : (now - h.settledAt) / 24000.0;
        return String.format(java.util.Locale.ROOT, " Swarmed %d times; %s", h.swarms,
                since < HiveLife.SWARM_GAP ? String.format(java.util.Locale.ROOT, "it may raise queen cups in %.1f days (a full, fed, mature hive in the rains).",
                        HiveLife.SWARM_GAP - since)
                        : "it raises queen cups once mature, crowded, fed and its store 80% full, in the rains.");
    }

    /** {@code cups} (0), {@code swarm} (1), {@code leave} (2) for the hive looked at. */
    /** Cups, a swarm or a leaving now, for the hive looked at or the hive at {@code at} (its either block; the films). */
    private static int swarm(CommandSourceStack source, int what, @javax.annotation.Nullable BlockPos at) {
        Hive h = at == null ? lookedAt(source) : hiveAt(source, at);
        if (h == null) {
            return 0;
        }
        var level = source.getLevel();
        HiveBook book = HiveBook.get(level);
        switch (what) {
            case 0 -> {
                if (h.bivouac) {
                    source.sendFailure(Component.literal("A cluster has no comb to raise queen cups on."));
                    return 0;
                }
                h.cupsSince = h.time;
                book.setDirty();
                book.show(level, h);
                source.sendSuccess(() -> Component.literal("It raises queen cups" + (h.comb == HiveLife.MATURE ? " (stage 7)." : " (on a mature comb they show).")), true);
            }
            case 1 -> {
                com.antcolonies.savanna.bee.HiveSwarming.go(level, h, h.bivouac ? com.antcolonies.savanna.bee.HiveSwarming.Why.CLUSTER
                        : com.antcolonies.savanna.bee.HiveSwarming.Why.SWARM, true);
                source.sendSuccess(() -> Component.literal(h.bivouac ? "The cluster sets off for its new home." : "The hive swarms."), true);
            }
            default -> {
                com.antcolonies.savanna.bee.HiveSwarming.go(level, h, com.antcolonies.savanna.bee.HiveSwarming.Why.LEAVE, true);
                source.sendSuccess(() -> Component.literal("The bees leave the hive."), true);
            }
        }
        return 1;
    }

    private static int anger(CommandSourceStack source, @javax.annotation.Nullable Entity target, boolean warn) {
        Hive h = lookedAt(source);
        if (h == null) {
            return 0;
        }
        Entity at = target != null ? target : source.getEntity();
        if (!(at instanceof net.minecraft.world.entity.LivingEntity living) || living.isSpectator()) {
            source.sendFailure(Component.literal("The bees need a living target that is not a spectator."));
            return 0;
        }
        com.antcolonies.savanna.bee.HiveDefence.provoke(source.getLevel(), h.pos, living, warn);
        source.sendSuccess(() -> Component.literal((warn ? "The hive warns " : "The hive erupts at ") + living.getName().getString() + "."), true);
        return 1;
    }

    private static int days(CommandSourceStack source, double days) {
        Hive h = lookedAt(source);
        if (h == null) {
            return 0;
        }
        HiveBook.get(source.getLevel()).days(source.getLevel(), h, days);
        if (HiveBook.get(source.getLevel()).at(h.pos) == null) {
            source.sendSuccess(() -> Component.literal("The hive lived " + days + " days and died out."), true);
            return 1;
        }
        source.sendSuccess(() -> Component.literal("The hive lived " + days + " days."), true);
        return info(source);
    }
}
