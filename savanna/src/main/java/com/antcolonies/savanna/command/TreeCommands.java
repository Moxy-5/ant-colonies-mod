package com.antcolonies.savanna.command;

import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.tree.DoumShape;
import com.antcolonies.savanna.tree.FigShape;
import com.antcolonies.savanna.tree.Forest;
import com.antcolonies.savanna.tree.HeartRot;
import com.antcolonies.savanna.tree.TreeLife;
import com.antcolonies.savanna.tree.TreeShapes;
import com.antcolonies.savanna.tree.TreeStage;

import java.util.Comparator;

import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/**
 * The giant savanna trees' debug commands (the split, step S3: moved out of the shared {@link ColonyCommands}, with the
 * trees in the savanna), under the same {@code /antcolonies} name: the game joins them into one command.
 */
@EventBusSubscriber(modid = SavannaMod.MODID)
public class TreeCommands {
    @SubscribeEvent
    public static void onRegisterCommands(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("antcolonies")
                .requires(source -> source.hasPermission(2))
                // The giant savanna trees in the tree book (M7.5 step 4): how many, and the nearest little ones with their
                // place and age, to find a new seedling after rain or watch a young tree grow.
                // Step 5, for testing: "kill" (the nearest grown tree dies now) and "fell" (the nearest acacia sheds and falls now).
                .then(Commands.literal("trees").executes(context -> trees(context.getSource()))
                        .then(Commands.literal("kill").executes(context -> treeDeath(context.getSource(), false)))
                        .then(Commands.literal("fell").executes(context -> treeDeath(context.getSource(), true)))
                        // The tree holes' plan, step 1, for testing: a hole in the trunk looked at, facing the way given (else
                        // out of the side looked at), where the holes' rule fits ("force": anyway).
                        .then(Commands.literal("hole").executes(context -> hole(context.getSource(), null, false))
                                .then(Commands.literal("force").executes(context -> hole(context.getSource(), null, true)))
                                .then(Commands.argument("facing", StringArgumentType.word())
                                        .suggests((c, b) -> SharedSuggestionProvider.suggest(java.util.List.of("north", "east", "south", "west"), b))
                                        .executes(c -> hole(c.getSource(), StringArgumentType.getString(c, "facing"), false))
                                        .then(Commands.literal("force")
                                                .executes(c -> hole(c.getSource(), StringArgumentType.getString(c, "facing"), true)))))
                        // The tree holes' plan, step 2: the holes near and who is in them; "open": the nearest tree due a
                        // hole opens it now, in sight (the tree book opens them only out of sight).
                        .then(Commands.literal("holes").executes(context -> holes(context.getSource()))
                                .then(Commands.literal("open").executes(context -> openHole(context.getSource()))))
                        // Dead wood for the raids, part 4, for testing: heart rot in the nearest grown acacia, got in so many
                        // days ago (0 hidden, 6 brackets, 16 hollow).
                        .then(Commands.literal("rot").executes(context -> rot(context.getSource(), (int) HeartRot.HOLLOW_FROM))
                                .then(Commands.argument("days", IntegerArgumentType.integer(0, 1000))
                                        .executes(context -> rot(context.getSource(), IntegerArgumentType.getInteger(context, "days")))))
                        // Floodplain trees step 4, for looking: a sycamore fig at an age or dead stage (seed, sapling,
                        // young, mature, grown, dead1, dead2, dead3) where you stand, as the model viewer draws it; a seed
                        // picks the tree (the viewer's seed), else one at random.
                        .then(Commands.literal("fig").then(Commands.argument("age", StringArgumentType.word())
                                .suggests((context, builder) -> SharedSuggestionProvider.suggest(
                                        java.util.Arrays.stream(FigShape.Age.values()).map(a -> a.id), builder))
                                .executes(context -> fig(context.getSource(), StringArgumentType.getString(context, "age"), -1))
                                .then(Commands.argument("seed", IntegerArgumentType.integer(1, 1_000_000))
                                        .executes(context -> fig(context.getSource(), StringArgumentType.getString(context, "age"),
                                                IntegerArgumentType.getInteger(context, "seed"))))))
                        // Floodplain trees step 6, for looking: a doum palm at an age or dead stage (seed, rosette, stem,
                        // fork, clump, grown, dead1, dead2, dead3) where you stand, as the model viewer draws it.
                        .then(Commands.literal("doum").then(Commands.argument("age", StringArgumentType.word())
                                .suggests((context, builder) -> SharedSuggestionProvider.suggest(
                                        java.util.Arrays.stream(DoumShape.Age.values()).map(a -> a.id), builder))
                                .executes(context -> doum(context.getSource(), StringArgumentType.getString(context, "age"), -1))
                                .then(Commands.argument("seed", IntegerArgumentType.integer(1, 1_000_000))
                                        .executes(context -> doum(context.getSource(), StringArgumentType.getString(context, "age"),
                                                IntegerArgumentType.getInteger(context, "seed"))))))
                        // Neon's new acacias (V2), for looking (the remake's step 4, 2026-12-01): one where you stand, of a kind
                        // (umbrella, camel), form (A, B) and stage (seedling, sapling, young, mature, grown, ancient; snag, shed,
                        // fallen, as dead at the page's 1.15; or an age, 0 to 1.25), seed 1 if none; the new acacias within 30
                        // blocks taken away first. A living one goes into the tree book and grows day by day as today's trees
                        // do (step 5; of the page tree's game seeds, one that lives to be grown); a dead one is only its
                        // blocks (its death comes in step 6). "clear" takes them away. For measuring (step 4, "The goal"): "grove new"
                        // plants 30 grown acacias (or so many) 64 apart round you ("grove old", today's, went with today's
                        // acacias at the remake's step 8); "weigh" measures the chunks the last grove touched (save and network
                        // size, block entities).
                        .then(Commands.literal("acacia")
                                .then(Commands.literal("clear").executes(context -> acaciaClear(context.getSource())))
                                .then(Commands.literal("grove").then(Commands.literal("new")
                                        .executes(context -> grove(context.getSource(), 30))
                                        .then(Commands.argument("count", IntegerArgumentType.integer(1, 100))
                                                .executes(context -> grove(context.getSource(), IntegerArgumentType.getInteger(context, "count"))))))
                                .then(Commands.literal("weigh").executes(context -> weigh(context.getSource())))
                                .then(Commands.argument("kind", StringArgumentType.word())
                                        .suggests((context, builder) -> SharedSuggestionProvider.suggest(new String[] {"umbrella", "camel"}, builder))
                                        .then(Commands.argument("form", StringArgumentType.word())
                                                .suggests((context, builder) -> SharedSuggestionProvider.suggest(new String[] {"A", "B"}, builder))
                                                .then(Commands.argument("stage", StringArgumentType.word())
                                                        .suggests((context, builder) -> SharedSuggestionProvider.suggest(ACACIA_STAGES, builder))
                                                        .executes(context -> acacia(context.getSource(), StringArgumentType.getString(context, "kind"),
                                                                StringArgumentType.getString(context, "form"), StringArgumentType.getString(context, "stage"), 1))
                                                        .then(Commands.argument("seed", IntegerArgumentType.integer(1, 1_000_000))
                                                                .executes(context -> acacia(context.getSource(), StringArgumentType.getString(context, "kind"),
                                                                        StringArgumentType.getString(context, "form"), StringArgumentType.getString(context, "stage"),
                                                                        IntegerArgumentType.getInteger(context, "seed"))))))))
                        // The eagle's nest, for looking (2026-11-30): a grown umbrella thorn where you stand with an
                        // empty eagle nest built this far (1 to 32: 28 lined, 32 old) in its fork, where the world would
                        // put it; a seed picks the tree (3, the game tests' tree, if none).
                        .then(Commands.literal("eyrie").then(Commands.argument("build", IntegerArgumentType.integer(1, 32))
                                .executes(context -> eyrie(context.getSource(), IntegerArgumentType.getInteger(context, "build"), 3))
                                .then(Commands.argument("seed", IntegerArgumentType.integer(1, 1_000_000))
                                        .executes(context -> eyrie(context.getSource(), IntegerArgumentType.getInteger(context, "build"),
                                                IntegerArgumentType.getInteger(context, "seed"))))))));
    }

    private static final String[] ACACIA_STAGES = {"seedling", "sapling", "young", "mature", "grown", "ancient", "snag", "shed", "fallen"};

    /** The acacias remake, step 4: one of Neon's new acacias where the player stands (the page's stage ages). */
    private static int acacia(CommandSourceStack source, String kindName, String form, String stage, int seed) {
        boolean umbrella;
        if (kindName.equals("umbrella")) {
            umbrella = true;
        } else if (kindName.equals("camel")) {
            umbrella = false;
        } else {
            source.sendFailure(Component.literal("No acacia " + kindName + ": umbrella or camel."));
            return 0;
        }
        if (!form.equals("A") && !form.equals("B")) {
            source.sendFailure(Component.literal("No form " + form + ": A or B."));
            return 0;
        }
        com.antcolonies.savanna.tree.acacia.AcaciaTree.Dead how = com.antcolonies.savanna.tree.acacia.AcaciaTree.Dead.NONE;
        double age;
        switch (stage) {
            case "seedling" -> age = 0;
            case "sapling" -> age = 0.16;
            case "young" -> age = 0.44;
            case "mature" -> age = 0.74;
            case "grown" -> age = 1.0;
            case "ancient" -> age = 1.25;
            case "snag", "shed", "fallen" -> {
                age = 1.15;
                how = com.antcolonies.savanna.tree.acacia.AcaciaTree.Dead.valueOf(stage.toUpperCase(java.util.Locale.ROOT));
            }
            default -> {
                try {
                    age = Double.parseDouble(stage);
                } catch (NumberFormatException e) {
                    source.sendFailure(Component.literal("No stage " + stage + ": " + String.join(", ", ACACIA_STAGES) + ", or an age 0 to 1.25."));
                    return 0;
                }
                if (age < 0 || age > 1.25) {
                    source.sendFailure(Component.literal("An age from 0 (a seedling; a sapling from 0.06) to 1.25 (ancient)."));
                    return 0;
                }
            }
        }
        ServerLevel level = source.getLevel();
        BlockPos foot = BlockPos.containing(source.getPosition());
        int cleared = clearAcacias(level, foot);
        long t0 = System.nanoTime();
        com.antcolonies.savanna.worldgen.TreePlacer.Placed shape;
        // Into the tree book: its shape worked out now (so the book puts it at once), then brought up to date (a dead
        // one, the acacias remake's step 6, died some days ago inside its stage, as a dead tree of new land).
        String bookKind = umbrella ? "umbrella_thorn_v2" : "camel_thorn_v2";
        Forest forest = Forest.get(level);
        if (forest.at(foot) != null) {
            source.sendFailure(Component.literal("A tree of the tree book stands here already."));
            return 0;
        }
        TreeStage bookStage = switch (how) {
            case NONE -> TreeStage.LIVING;
            case SNAG -> TreeStage.SNAG;
            case SHED -> TreeStage.SHED;
            case FALLEN -> TreeStage.FALLEN;
        };
        // (a living one: a seed of this page tree that lives to be grown, so one planted to watch it grow does grow)
        long today = Forest.today(level);
        var bookTreeKind = com.antcolonies.savanna.worldgen.TreePlacer.kind(bookKind);
        long gameSeed = how == com.antcolonies.savanna.tree.acacia.AcaciaTree.Dead.NONE
                ? com.antcolonies.savanna.tree.acacia.AcaciaPlacer.gameSeed(bookTreeKind, form.charAt(0), seed, age, today)
                : com.antcolonies.savanna.tree.acacia.AcaciaPlacer.gameSeed(bookTreeKind, form.charAt(0), seed);
        shape = com.antcolonies.savanna.worldgen.TreePlacer.placed(bookKind, gameSeed, TreeLife.shapeAge(age), bookStage);
        Forest.Tree t = forest.add(new Forest.Tree(bookKind, foot, gameSeed, age, bookStage, -1, today));
        forest.update(level, t, today);
        String book = "; in the tree book (seed " + gameSeed + ")" + (how == com.antcolonies.savanna.tree.acacia.AcaciaTree.Dead.NONE
                ? ", growing a day at a time" : ", dead and going on through its dead stages");
        double ms = (System.nanoTime() - t0) / 1e6;
        var put = com.antcolonies.savanna.tree.acacia.AcaciaPlacer.count(shape);
        String name = (umbrella ? "Umbrella thorn " : "Camel thorn ") + form + ", seed " + seed + ", " + stage
                + (how == com.antcolonies.savanna.tree.acacia.AcaciaTree.Dead.NONE ? " (age " + age + ")" : "");
        String said = put.trunk() + put.limbBlocks() + put.leaves() + put.roots() + put.hanging() == 0 ? "a seedling" : put.trunk() + " trunk blocks, "
                + put.limbBlocks() + " limb blocks (" + put.cubes() + " cubes), " + put.leaves() + " leaf cells (" + put.rims() + " rims, "
                + put.leafLimbs() + " on limbs), " + put.roots() + " root steps, " + put.hanging() + " hanging";
        String done = book;
        source.sendSuccess(() -> Component.literal(name + ": " + said + "; shaped and put in " + String.format("%.1f", ms) + " ms" + done
                + (cleared > 0 ? "; " + cleared + " blocks of new acacias cleared first" : "") + "."), false);
        return 1;
    }

    /**
     * Takes away the new acacias within 30 blocks: those of the tree book out of it, then every new acacia block. Returns
     * how many blocks went.
     */
    private static int clearAcacias(ServerLevel level, BlockPos foot) {
        Forest forest = Forest.get(level);
        for (Forest.Tree t : forest.near(foot, 30)) {
            if (com.antcolonies.savanna.worldgen.TreePlacer.kind(t.kind).isAcaciaV2()) {
                forest.remove(t);
            }
        }
        return com.antcolonies.savanna.tree.acacia.AcaciaPlacer.clear(level, foot, 30, 3, 34, net.minecraft.world.level.block.Block.UPDATE_CLIENTS);
    }

    /** Step 4's measuring: a grove of grown acacias (see {@code AcaciaGrove}). */
    private static int grove(CommandSourceStack source, int count) {
        String said = com.antcolonies.savanna.tree.acacia.AcaciaGrove.plant(source.getLevel(), BlockPos.containing(source.getPosition()), count);
        com.mojang.logging.LogUtils.getLogger().info("Acacia grove: {}", said);
        source.sendSuccess(() -> Component.literal(said), false);
        return 1;
    }

    private static int weigh(CommandSourceStack source) {
        try {
            String said = com.antcolonies.savanna.tree.acacia.AcaciaGrove.weigh(source.getLevel());
            com.mojang.logging.LogUtils.getLogger().info("Acacia grove: {}", said);
            source.sendSuccess(() -> Component.literal(said), false);
            return 1;
        } catch (java.io.IOException e) {
            source.sendFailure(Component.literal("Could not weigh the grove: " + e));
            return 0;
        }
    }

    private static int acaciaClear(CommandSourceStack source) {
        int n = clearAcacias(source.getLevel(), BlockPos.containing(source.getPosition()));
        source.sendSuccess(() -> Component.literal(n + " blocks of new acacias taken away."), false);
        return 1;
    }

    /** A grown umbrella thorn of this seed where the player stands, with an empty eagle nest built this far in its fork. */
    private static int eyrie(CommandSourceStack source, int build, int seed) {
        ServerLevel level = source.getLevel();
        BlockPos foot = BlockPos.containing(source.getPosition());
        var tree = com.antcolonies.savanna.worldgen.TreePlacer.placed("umbrella_thorn_v2", seed, 1.0, TreeStage.LIVING);
        com.antcolonies.savanna.worldgen.TreePlacer.place(level, tree, foot, tree.box(foot), net.minecraft.world.level.block.Block.UPDATE_CLIENTS);
        BlockPos nest = com.antcolonies.savanna.worldgen.EagleNests.putEmpty(level, tree, foot, build);
        if (nest == null) {
            source.sendFailure(Component.literal("An umbrella thorn, seed " + seed + ", with no place for a nest: try another seed."));
            return 0;
        }
        source.sendSuccess(() -> Component.literal("An umbrella thorn, seed " + seed + ", its nest (build " + build + " of 32) at "
                + nest.getX() + " " + nest.getY() + " " + nest.getZ() + "."), false);
        return 1;
    }

    /** Floodplain trees step 4: a fig of this age (the viewer's names) and seed (-1 at random) set down where the player stands. */
    private static int fig(CommandSourceStack source, String ageId, int seed) {
        FigShape.Age age = FigShape.Age.byId(ageId);
        if (age == null) {
            source.sendFailure(Component.literal("No fig age " + ageId + ": seed, sapling, young, mature, grown, dead1, dead2 or dead3."));
            return 0;
        }
        int s = seed > 0 ? seed : 1 + source.getLevel().getRandom().nextInt(10_000);
        BlockPos foot = BlockPos.containing(source.getPosition());
        ServerLevel level = source.getLevel();
        var states = FigShape.make(s, age).states();
        for (var e : states.long2ObjectEntrySet()) {
            level.setBlock(foot.offset(BlockPos.of(e.getLongKey())), e.getValue(), net.minecraft.world.level.block.Block.UPDATE_CLIENTS);
        }
        com.antcolonies.savanna.tree.RootedGround.under(level, states, foot, net.minecraft.world.level.levelgen.structure.BoundingBox.infinite(), net.minecraft.world.level.block.Block.UPDATE_CLIENTS);
        for (var e : states.long2ObjectEntrySet()) {
            com.antcolonies.savanna.block.HangingFruit.litter(level, foot.offset(BlockPos.of(e.getLongKey())), e.getValue(),
                    net.minecraft.world.level.block.Block.UPDATE_CLIENTS);
        }
        source.sendSuccess(() -> Component.literal("A sycamore fig, " + age.id + ", seed " + s + ": " + states.size() + " blocks."), false);
        return 1;
    }

    /** Floodplain trees step 6: a doum palm of this age (the viewer's names) and seed (-1 at random) set down where the player stands. */
    private static int doum(CommandSourceStack source, String ageId, int seed) {
        DoumShape.Age age = DoumShape.Age.byId(ageId);
        if (age == null) {
            source.sendFailure(Component.literal("No doum age " + ageId + ": seed, rosette, stem, fork, clump, grown, dead1, dead2 or dead3."));
            return 0;
        }
        int s = seed > 0 ? seed : 1 + source.getLevel().getRandom().nextInt(10_000);
        var placed = DoumShape.make(s, age).placed();
        int set = placed.setDown(source.getLevel(), BlockPos.containing(source.getPosition()));
        com.antcolonies.savanna.tree.RootedGround.under(source.getLevel(), placed.blocks(), BlockPos.containing(source.getPosition()),
                net.minecraft.world.level.levelgen.structure.BoundingBox.infinite(), net.minecraft.world.level.block.Block.UPDATE_CLIENTS);
        source.sendSuccess(() -> Component.literal("A doum palm, " + age.id + ", seed " + s + ": " + set + " blocks."), false);
        return 1;
    }

    /** Step 5, for testing: the nearest grown tree within 32 blocks dies now, or (fell) an acacia sheds and falls now. */
    private static int treeDeath(CommandSourceStack source, boolean fell) {
        ServerLevel level = source.getLevel();
        Forest forest = Forest.get(level);
        BlockPos at = BlockPos.containing(source.getPosition());
        if (fell) {
            com.antcolonies.savanna.worldgen.DeadForestFeature.wakeNearest(level, at, 32); // (the dead forest's trees are in no book till then)
        }
        java.util.List<Forest.Tree> near = forest.near(at, 32);
        near.sort(Comparator.comparingDouble(t -> t.foot.distSqr(at)));
        for (Forest.Tree t : near) {
            if (t.age < TreeLife.YOUNG_END || t.placedAge < 0 || (fell ? !forest.fellNow(level, t) : !forest.killNow(level, t))) {
                continue;
            }
            String what = t.kind.replace('_', ' ') + " at " + t.foot.getX() + " " + t.foot.getY() + " " + t.foot.getZ();
            source.sendSuccess(() -> Component.literal(fell ? "The " + what + " creaks and falls." : "The " + what + " dies now: watch its leaves wither."), false);
            return 1;
        }
        source.sendFailure(Component.literal(fell ? "No standing grown acacia within 32 blocks." : "No living grown tree within 32 blocks."));
        return 0;
    }

    /** Part 4, for testing: heart rot got into the nearest living grown acacia within 32 blocks {@code days} days ago. */
    /**
     * The tree holes' plan, step 1, for testing: a tree hole in the trunk block looked at (as its upper block, else as its
     * lower), facing {@code facing} (else out of the side looked at), where {@link com.antcolonies.savanna.tree.TreeHoles#fits}
     * says it fits; with {@code force} wherever looked.
     */
    private static int hole(CommandSourceStack source, String facingName, boolean force) {
        ServerLevel level = source.getLevel();
        net.minecraft.world.entity.Entity runner = source.getEntity();
        net.minecraft.world.phys.HitResult hit = runner == null ? null : runner.pick(64, 0, false);
        if (!(hit instanceof net.minecraft.world.phys.BlockHitResult block) || hit.getType() != net.minecraft.world.phys.HitResult.Type.BLOCK) {
            source.sendFailure(Component.literal("Look at a tree's trunk."));
            return 0;
        }
        net.minecraft.core.Direction facing;
        if (facingName != null) {
            facing = net.minecraft.core.Direction.byName(facingName);
            if (facing == null || !facing.getAxis().isHorizontal()) {
                source.sendFailure(Component.literal("north, east, south or west, not " + facingName));
                return 0;
            }
        } else {
            facing = block.getDirection().getAxis().isHorizontal() ? block.getDirection() : runner.getDirection().getOpposite();
        }
        BlockPos at = block.getBlockPos();
        com.antcolonies.savanna.tree.TreeHoles.Cells cells = com.antcolonies.savanna.tree.TreeHoles.world(level);
        BlockPos upper = null;
        for (BlockPos u : new BlockPos[] {at, at.above()}) {
            if (com.antcolonies.savanna.tree.TreeHoles.fits(cells, u.getX(), u.getY(), u.getZ(), facing)) {
                upper = u;
                break;
            }
        }
        if (upper == null && force) {
            upper = at;
        }
        if (upper == null) {
            source.sendFailure(Component.literal("No room for a hole there facing " + facing.getName() + ": it needs whole trunk over,"
                    + " under and on both sides of its two blocks and " + com.antcolonies.savanna.tree.TreeHoles.FRONT
                    + " open blocks in front (add force to put it anyway)."));
            return 0;
        }
        com.antcolonies.savanna.tree.TreeHoles.put(level, upper, facing);
        BlockPos u = upper;
        source.sendSuccess(() -> Component.literal("A tree hole at " + u.getX() + " " + (u.getY() - 1) + " " + u.getZ()
                + " (its foot), facing " + facing.getName() + "."), true);
        return 1;
    }

    private static int holes(CommandSourceStack source) {
        ServerLevel level = source.getLevel();
        BlockPos at = BlockPos.containing(source.getPosition());
        com.antcolonies.savanna.tree.TreeHoles list = com.antcolonies.savanna.tree.TreeHoles.get(level);
        java.util.List<BlockPos> near = list.near(at, 64);
        near.sort(Comparator.comparingDouble(p -> p.distSqr(at)));
        StringBuilder out = new StringBuilder(String.format("%d tree holes within 64 blocks (%d on the list in all, %d of new land waiting for their land):",
                near.size(), list.size(), list.pendingCount()));
        for (int i = 0; i < near.size() && i < 10; i++) {
            BlockPos p = near.get(i);
            out.append(String.format("%n  %d %d %d facing %s, %d blocks away: empty", p.getX(), p.getY() - 1, p.getZ(), list.at(p).getName(),
                    (int) Math.sqrt(p.distSqr(at))));
        }
        // the holes bees live in (step 4): a bee hollow is a hole with combs in it, off the list while they do
        com.antcolonies.savanna.bee.HiveBook book = com.antcolonies.savanna.bee.HiveBook.get(level);
        java.util.List<Object[]> bees = new java.util.ArrayList<>();
        for (com.antcolonies.savanna.bee.Hive h : book.all()) {
            bees.add(new Object[] {h.pos, h.bivouac ? null : "bees (comb " + h.comb + ")"});
        }
        for (BlockPos p : book.emptyHomes()) {
            bees.add(new Object[] {p, "an empty old comb"});
        }
        bees.removeIf(b -> b[1] == null || ((BlockPos) b[0]).distSqr(at) > 64 * 64
                || !(level.getBlockState((BlockPos) b[0]).getBlock() instanceof com.antcolonies.savanna.block.hive.CavityHiveBlock));
        bees.sort(Comparator.comparingDouble(b -> ((BlockPos) b[0]).distSqr(at)));
        out.append(String.format("%n%d holes with bee comb in them within 64 blocks:", bees.size()));
        for (int i = 0; i < bees.size() && i < 5; i++) {
            BlockPos p = (BlockPos) bees.get(i)[0];
            out.append(String.format("%n  %d %d %d, %d blocks away: %s", p.getX(), p.getY() - 1, p.getZ(), (int) Math.sqrt(p.distSqr(at)), bees.get(i)[1]));
        }
        Forest forest = Forest.get(level);
        java.util.List<Forest.Tree> trees = forest.near(at, 32);
        trees.sort(Comparator.comparingDouble(t -> t.foot.distSqr(at)));
        for (Forest.Tree t : trees) {
            if (t.age >= TreeLife.YOUNG_END && t.placedAge >= 0) {
                out.append(String.format("%nThe nearest big tree, a %s %s at %d %d %d: %d holes opened, %d due (%s).", t.living() ? "living" : "dead",
                        t.kind.replace('_', ' '), t.foot.getX(), t.foot.getY(), t.foot.getZ(), t.holes, Forest.holesWanted(t),
                        t.living() ? "heart rot: " + HeartRot.stageName(t, Forest.today(level)) : "a dead tree keeps its holes"));
                break;
            }
        }
        source.sendSuccess(() -> Component.literal(out.toString()), false);
        return near.size();
    }

    private static int openHole(CommandSourceStack source) {
        ServerLevel level = source.getLevel();
        Forest forest = Forest.get(level);
        BlockPos at = BlockPos.containing(source.getPosition());
        java.util.List<Forest.Tree> near = forest.near(at, 32);
        near.sort(Comparator.comparingDouble(t -> t.foot.distSqr(at)));
        for (Forest.Tree t : near) {
            if (!t.living() || t.placedAge < 0 || Forest.holesWanted(t) <= t.holes) {
                continue;
            }
            String what = t.kind.replace('_', ' ') + " at " + t.foot.getX() + " " + t.foot.getY() + " " + t.foot.getZ();
            if (!com.antcolonies.savanna.tree.TreeHoles.open(level, t.foot, t.placedShape(), t.seed, t.holes)) {
                source.sendFailure(Component.literal("The " + what + " is due a hole but no place in its trunk fits one."));
                return 0;
            }
            t.holes++;
            forest.setDirty();
            source.sendSuccess(() -> Component.literal("The " + what + " opened a hole (" + t.holes + " now)."), true);
            return 1;
        }
        source.sendFailure(Component.literal("No living tree within 32 blocks is due a hole (an acacia from heart rot day "
                + (int) HeartRot.HOLLOW_FROM + ": /antcolonies trees rot; a baobab from age 1.1)."));
        return 0;
    }

    private static int rot(CommandSourceStack source, int days) {
        ServerLevel level = source.getLevel();
        Forest forest = Forest.get(level);
        BlockPos at = BlockPos.containing(source.getPosition());
        java.util.List<Forest.Tree> near = forest.near(at, 32);
        near.sort(Comparator.comparingDouble(t -> t.foot.distSqr(at)));
        for (Forest.Tree t : near) {
            if (!t.living() || !HeartRot.canRot(t) || t.placedAge < 0) {
                continue;
            }
            long today = Forest.today(level);
            forest.update(level, t, today); // any days owed first
            t.rotFrom = today - days;
            forest.setDirty();
            forest.update(level, t, today);
            String what = t.kind.replace('_', ' ') + " at " + t.foot.getX() + " " + t.foot.getY() + " " + t.foot.getZ();
            String stage = HeartRot.stageName(t, today);
            source.sendSuccess(() -> Component.literal("Heart rot in the " + what + ", " + days + " days in: " + stage
                    + " (brackets from day " + (int) HeartRot.BRACKETS_FROM + ", hollow from day " + (int) HeartRot.HOLLOW_FROM + ")."), false);
            return 1;
        }
        source.sendFailure(Component.literal("No living grown acacia within 32 blocks."));
        return 0;
    }

    private static int trees(CommandSourceStack source) {
        ServerLevel level = source.getLevel();
        Forest forest = Forest.get(level);
        BlockPos at = BlockPos.containing(source.getPosition());
        java.util.List<Forest.Tree> near = forest.near(at, 128);
        near.sort(Comparator.comparingDouble(t -> t.foot.distSqr(at)));
        StringBuilder out = new StringBuilder(String.format("Tree book: %d trees (day %d; so far %d growth steps, %d little trees died, %d seedlings came up, %d grown trees died)",
                forest.size(), Forest.today(level), forest.grownSteps, forest.deaths, forest.sprouted, forest.killed));
        int shown = 0;
        for (Forest.Tree t : near) {
            if (!t.living() || t.age >= TreeShapes.GROWN || shown >= 8) {
                continue;
            }
            String what = t.age < TreeLife.YOUNG ? "seedling" : "young";
            out.append(String.format("\n  %s %s at %d %d %d, age %.2f%s", t.kind.replace('_', ' '), what, t.foot.getX(), t.foot.getY(), t.foot.getZ(),
                    t.age, t.placedAge < 0 ? " (not come up yet)" : ""));
            shown++;
        }
        if (shown == 0) {
            out.append("\n  no seedlings or young trees within 128 blocks");
        }
        // Step 5: the nearest dead trees, their stage and what killed them.
        int dead = 0;
        long today = Forest.today(level);
        for (Forest.Tree t : near) {
            if (!t.dead() || dead >= 6) {
                continue;
            }
            String since = t.died == Forest.DIED_UNKNOWN ? "dead in new land" : "died " + (today - t.died) + " days ago";
            String cause = t.cause.isEmpty() ? "" : " (" + (t.cause.equals("age") ? "old age" : t.cause.equals("rot") ? "heart rot" : t.cause)
                    + (t.rotFrom != HeartRot.NONE && !t.cause.equals("rot") ? ", heart rot" : "")
                    + (t.crumbled > 0 ? ", crumbling to pulp" : "") + ")";
            String stage = t.stage == TreeStage.LIVING ? "withering" : t.stage.id;
            out.append(String.format("\n  dead %s at %d %d %d: %s, %s%s", t.kind.replace('_', ' '), t.foot.getX(), t.foot.getY(), t.foot.getZ(),
                    stage, since, cause));
            dead++;
        }
        // Part 4: the nearest living trees with heart rot, and how far along.
        int rotting = 0;
        for (Forest.Tree t : near) {
            if (!t.living() || t.rotFrom == HeartRot.NONE || rotting >= 6) {
                continue;
            }
            out.append(String.format("\n  heart rot in %s at %d %d %d: %s, day %d", t.kind.replace('_', ' '), t.foot.getX(), t.foot.getY(), t.foot.getZ(),
                    HeartRot.stageName(t, today), today - t.rotFrom));
            rotting++;
        }
        source.sendSuccess(() -> Component.literal(out.toString()), false);
        return 1;
    }
}
