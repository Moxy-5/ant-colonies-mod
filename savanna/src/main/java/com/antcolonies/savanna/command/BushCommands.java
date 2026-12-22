package com.antcolonies.savanna.command;

import java.util.List;

import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.block.bush.RaisinBushBlock;
import com.antcolonies.savanna.block.bush.RaisinBushGuardBlock;
import com.antcolonies.savanna.block.bush.RaisinBushShape;
import com.antcolonies.savanna.block.bush.RaisinBushYoungBlock;
import com.antcolonies.savanna.block.bush.PlantGuardBlock;
import com.antcolonies.savanna.block.bush.RaisinStage;
import com.antcolonies.savanna.block.lily.GrownLilyBlock;
import com.antcolonies.savanna.block.lily.ImpalaLilyBlock;
import com.antcolonies.savanna.block.lily.ImpalaLilyStage;
import com.antcolonies.savanna.block.lily.LilyRoom;
import com.antcolonies.savanna.block.lily.LilyShape;
import com.antcolonies.savanna.block.lily.LilyYoungBlock;
import com.antcolonies.savanna.block.lily.RiverLilyBlock;
import com.antcolonies.savanna.block.lily.RiverLilyStage;
import com.antcolonies.savanna.block.plant.BlueNileLotusBlock;
import com.antcolonies.savanna.block.plant.HornedMelonBlock;
import com.antcolonies.savanna.block.plant.WoodlandBushBlock;
import com.antcolonies.savanna.block.plant.WoodlandFlowerBlock;
import com.antcolonies.savanna.block.plant.WoodlandPlant;
import com.antcolonies.savanna.registry.LilyBlocks;
import com.antcolonies.savanna.registry.WoodlandPlantBlocks;
import com.antcolonies.savanna.registry.RaisinBushBlocks;
import com.antcolonies.savanna.worldgen.RaisinBushFeature;
import com.antcolonies.savanna.worldgen.WoodlandPlantFeature;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;

import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/**
 * {@code /antcolonies bush river_lily <stage> [form] [facing]} and {@code bush impala_lily ...}: a savanna lily put down
 * the same way ({@code docs/plans/lilies-and-moth.md}, step 2), and {@code bush <woodland plant> <stage> [form] [facing]}
 * for Neon's woodland flowers and bushes ({@code docs/plans/woodland-color.md}, step 2: {@code sodom_apple},
 * {@code lions_ear}, {@code sun_daisy}, {@code african_lily}, {@code woodland_bush}, {@code natal_plum},
 * {@code kei_apple}, {@code popcorn_cassia}; stages {@code sprout}, {@code young} and the plant's own), and the two odd
 * ones (step 4): {@code bush blue_nile_lotus <pad|bud|open>} on still water, {@code bush horned_melon
 * <sprout|vine|flowering|unripe|ripe>}, form 1 to 3.
 * {@code /antcolonies bush raisin <stage> [shape] [facing]}: a raisin bush put down where the command is run (its root
 * block at the runner's feet; {@code execute positioned ...} for a place), the plan's step 2 ({@code docs/plans/raisin-bush.md}).
 * Stages: {@code sprout}, {@code young}, the grown bush's {@code leafy}, {@code flowers}, {@code green}, {@code ripe},
 * {@code raisins}, their half-eaten {@code ripe_half} and {@code raisins_half} (6 bites left), {@code picked} (leafy
 * after picking) and {@code burned} (top-killed by a fire, the plan's step 3). {@code /antcolonies bush raisin field
 * <chunks>} lays new land's bushes round the runner (for measuring). Shape 1 to 3 (random if left out), facing north, east, south or west (random if left out). A bush
 * already there is replaced; anything else in the way that does not give way (plants do) stops it.
 */
@EventBusSubscriber(modid = SavannaMod.MODID)
public class BushCommands {
    private static final List<String> STAGES = List.of("sprout", "young", "leafy", "flowers", "green", "ripe", "ripe_half",
            "raisins", "raisins_half", "picked", "burned");

    @SubscribeEvent
    public static void onRegisterCommands(RegisterCommandsEvent event) {
        RequiredArgumentBuilder<CommandSourceStack, String> stage = Commands.argument("stage", StringArgumentType.word())
                .suggests((c, b) -> SharedSuggestionProvider.suggest(STAGES, b))
                .executes(c -> put(c.getSource(), StringArgumentType.getString(c, "stage"), -1, null))
                .then(Commands.argument("shape", IntegerArgumentType.integer(1, RaisinBushShape.SHAPES))
                        .executes(c -> put(c.getSource(), StringArgumentType.getString(c, "stage"),
                                IntegerArgumentType.getInteger(c, "shape") - 1, null))
                        .then(Commands.argument("facing", StringArgumentType.word())
                                .suggests((c, b) -> SharedSuggestionProvider.suggest(List.of("north", "east", "south", "west"), b))
                                .executes(c -> put(c.getSource(), StringArgumentType.getString(c, "stage"),
                                        IntegerArgumentType.getInteger(c, "shape") - 1,
                                        Direction.byName(StringArgumentType.getString(c, "facing"))))));
        event.getDispatcher().register(Commands.literal("antcolonies")
                .requires(source -> source.hasPermission(2))
                .then(Commands.literal("bush").then(Commands.literal("raisin")
                        .then(Commands.literal("field").then(Commands.argument("chunks", IntegerArgumentType.integer(1, 16))
                                .executes(c -> field(c.getSource(), IntegerArgumentType.getInteger(c, "chunks")))))
                        .then(stage))
                        .then(Commands.literal("river_lily").then(lilyStage(true)))
                        .then(Commands.literal("impala_lily").then(lilyStage(false)))));
        event.getDispatcher().register(Commands.literal("antcolonies").requires(source -> source.hasPermission(2))
                .then(Commands.literal("bush").then(Commands.literal("woodland").then(Commands.literal("field")
                        .then(Commands.argument("chunks", IntegerArgumentType.integer(1, 16))
                                .executes(c -> woodlandField(c.getSource(), IntegerArgumentType.getInteger(c, "chunks"))))))));
        for (WoodlandPlant plant : WoodlandPlant.ALL) {
            event.getDispatcher().register(Commands.literal("antcolonies").requires(source -> source.hasPermission(2))
                    .then(Commands.literal("bush").then(Commands.literal(plant.id()).then(woodlandStage(plant)))));
        }
        for (GrownLilyBlock odd : List.<GrownLilyBlock>of(WoodlandPlantBlocks.LOTUS.get(), WoodlandPlantBlocks.MELON.get())) {
            event.getDispatcher().register(Commands.literal("antcolonies").requires(source -> source.hasPermission(2))
                    .then(Commands.literal("bush").then(Commands.literal(odd.species()).then(oddStage(odd)))));
        }
    }

    // ---- Neon's woodland flowers and bushes (docs/plans/woodland-color.md, step 2) ----

    /**
     * {@code woodland field <chunks>}: new land's woodland plants and lilies laid by their own rule ({@link
     * WoodlandPlantFeature#lay}, every column counting as woodland and open savanna) in the chunks round the runner, for
     * measuring and the film (the plan's step 3).
     */
    private static int woodlandField(CommandSourceStack source, int chunks) {
        ServerLevel level = source.getLevel();
        BlockPos at = BlockPos.containing(source.getPosition());
        int cx = at.getX() >> 4, cz = at.getZ() >> 4, plants = 0;
        for (int dx = -chunks; dx <= chunks; dx++) {
            for (int dz = -chunks; dz <= chunks; dz++) {
                plants += WoodlandPlantFeature.lay(level, level.random, (cx + dx) << 4, (cz + dz) << 4, true);
            }
        }
        int n = plants, squares = (2 * chunks + 1) * (2 * chunks + 1);
        SavannaMod.LOGGER.info("[woodland plants] field: {} plants laid over {} chunks round {}", n, squares, at.toShortString());
        source.sendSuccess(() -> Component.literal(n + " woodland plants and lilies laid over " + squares + " chunks."), true);
        return n;
    }

    /** A woodland plant's stages for the command: its sprout, its young look, then its grown stages. */
    private static List<String> woodlandStages(WoodlandPlant plant) {
        List<String> out = new java.util.ArrayList<>(List.of("sprout", "young"));
        out.addAll(plant.stages());
        return out;
    }

    /** {@code <stage> [form] [facing]} for a woodland plant: form 1 to 5 for a flower, 1 to 3 for a bush (random if left out). */
    private static RequiredArgumentBuilder<CommandSourceStack, String> woodlandStage(WoodlandPlant plant) {
        List<String> stages = woodlandStages(plant);
        int forms = plant.bush() ? 3 : LilyShape.FORMS;
        return Commands.argument("stage", StringArgumentType.word())
                .suggests((c, b) -> SharedSuggestionProvider.suggest(stages, b))
                .executes(c -> putWoodland(c.getSource(), plant, StringArgumentType.getString(c, "stage"), -1, null))
                .then(Commands.argument("form", IntegerArgumentType.integer(1, forms))
                        .executes(c -> putWoodland(c.getSource(), plant, StringArgumentType.getString(c, "stage"),
                                IntegerArgumentType.getInteger(c, "form") - 1, null))
                        .then(Commands.argument("facing", StringArgumentType.word())
                                .suggests((c, b) -> SharedSuggestionProvider.suggest(List.of("north", "east", "south", "west"), b))
                                .executes(c -> putWoodland(c.getSource(), plant, StringArgumentType.getString(c, "stage"),
                                        IntegerArgumentType.getInteger(c, "form") - 1,
                                        Direction.byName(StringArgumentType.getString(c, "facing"))))));
    }

    /**
     * A woodland flower or bush put down where the command is run, as a lily is ({@link #putLily}): its sprout, its young
     * look, or grown at a stage (a flower in flower full of nectar). With no form and no turn given a flower is chosen as a
     * planted one is (by a wall, leaning away from it), a bush at random.
     */
    private static int putWoodland(CommandSourceStack source, WoodlandPlant plant, String stage, int form, Direction facing) {
        List<String> stages = woodlandStages(plant);
        String name = plant.id().replace('_', ' ');
        if (!stages.contains(stage)) {
            source.sendFailure(Component.literal("Stage must be one of " + String.join(", ", stages) + "."));
            return 0;
        }
        if (facing != null && facing.getAxis().isVertical()) {
            source.sendFailure(Component.literal("Facing must be north, east, south or west."));
            return 0;
        }
        ServerLevel level = source.getLevel();
        BlockPos pos = BlockPos.containing(source.getPosition());
        clearLily(level, pos);
        WoodlandPlantBlocks.PlantBlocks blocks = WoodlandPlantBlocks.of(plant);
        GrownLilyBlock grown = blocks.grown().get();
        if (form < 0 && facing == null && grown.leansFromWalls()) {
            LilyRoom.Choice c = LilyRoom.chooseNew(level, pos, grown, level.random);
            form = c.form();
            facing = c.facing();
        }
        if (form < 0) {
            form = level.random.nextInt(grown.forms());
        }
        if (facing == null) {
            facing = Direction.from2DDataValue(level.random.nextInt(4));
        }
        if (!grown.soilUnder(level, pos)) {
            source.sendFailure(Component.literal("A " + name + " grows on grass or dirt: none under " + pos.toShortString() + "."));
            return 0;
        }
        String what;
        if (stage.equals("sprout") || stage.equals("young")) {
            if (!RaisinBushBlock.free(level.getBlockState(pos))) {
                source.sendFailure(Component.literal("Something is in the way at " + pos.toShortString() + "."));
                return 0;
            }
            LilyYoungBlock block = stage.equals("young") ? blocks.young().get() : blocks.sprout().get();
            level.setBlock(pos, block.defaultBlockState().setValue(block.shapeProperty(), form).setValue(LilyYoungBlock.FACING, facing),
                    Block.UPDATE_ALL);
            what = "A " + name + " " + stage;
        } else {
            BlockState state = grown.defaultBlockState().setValue(grown.shapeProperty(), form).setValue(GrownLilyBlock.FACING, facing);
            state = grown instanceof WoodlandBushBlock bush ? bush.at(state, stage) : ((WoodlandFlowerBlock) grown).at(state, stage);
            String why = grown.unfit(level, pos, state);
            if (why != null) {
                source.sendFailure(Component.literal("No grown " + name + " fits here: " + why + "."));
                return 0;
            }
            grown.plant(level, pos, state, Block.UPDATE_ALL);
            what = "A grown " + name + ", " + stage.replace('_', ' ') + ",";
        }
        int n = form + 1;
        String way = facing.getSerializedName();
        source.sendSuccess(() -> Component.literal(what + " form " + n + " turned " + way + ", its root at " + pos.toShortString() + "."), true);
        return 1;
    }

    // ---- the lotus and the melon (docs/plans/woodland-color.md, step 4) ----

    /** A lotus's or melon's stages (its own block's). */
    private static List<String> oddStages(GrownLilyBlock odd) {
        return odd instanceof BlueNileLotusBlock ? BlueNileLotusBlock.STAGE.names() : HornedMelonBlock.STAGE.names();
    }

    /** {@code <stage> [form] [facing]} for the lotus or the melon: form 1 to 3 (random if left out). */
    private static RequiredArgumentBuilder<CommandSourceStack, String> oddStage(GrownLilyBlock odd) {
        List<String> stages = oddStages(odd);
        return Commands.argument("stage", StringArgumentType.word())
                .suggests((c, b) -> SharedSuggestionProvider.suggest(stages, b))
                .executes(c -> putOdd(c.getSource(), odd, StringArgumentType.getString(c, "stage"), -1, null))
                .then(Commands.argument("form", IntegerArgumentType.integer(1, 3))
                        .executes(c -> putOdd(c.getSource(), odd, StringArgumentType.getString(c, "stage"),
                                IntegerArgumentType.getInteger(c, "form") - 1, null))
                        .then(Commands.argument("facing", StringArgumentType.word())
                                .suggests((c, b) -> SharedSuggestionProvider.suggest(List.of("north", "east", "south", "west"), b))
                                .executes(c -> putOdd(c.getSource(), odd, StringArgumentType.getString(c, "stage"),
                                        IntegerArgumentType.getInteger(c, "form") - 1,
                                        Direction.byName(StringArgumentType.getString(c, "facing"))))));
    }

    /**
     * A blue Nile lotus or horned melon put down where the command is run (a lotus on the water's top: run from in the
     * water or over it), at a stage, in a form and turn (random if left out). A lotus in bud or open opens or shuts by
     * the clock within a tick.
     */
    private static int putOdd(CommandSourceStack source, GrownLilyBlock odd, String stage, int form, Direction facing) {
        List<String> stages = oddStages(odd);
        String name = odd instanceof BlueNileLotusBlock ? "blue Nile lotus" : "horned melon";
        if (!stages.contains(stage)) {
            source.sendFailure(Component.literal("Stage must be one of " + String.join(", ", stages) + "."));
            return 0;
        }
        if (facing != null && facing.getAxis().isVertical()) {
            source.sendFailure(Component.literal("Facing must be north, east, south or west."));
            return 0;
        }
        ServerLevel level = source.getLevel();
        BlockPos pos = BlockPos.containing(source.getPosition());
        if (odd instanceof BlueNileLotusBlock) {
            for (int up = 0; up < 8 && !level.getFluidState(pos).isEmpty(); up++) {
                pos = pos.above();                          // up out of the water, onto its top
            }
        }
        clearLily(level, pos);
        if (form < 0) {
            form = level.random.nextInt(odd.forms());
        }
        if (facing == null) {
            facing = Direction.from2DDataValue(level.random.nextInt(4));
        }
        if (!odd.soilUnder(level, pos)) {
            source.sendFailure(Component.literal(odd instanceof BlueNileLotusBlock
                    ? "A blue Nile lotus floats on still water: none under " + pos.toShortString() + "."
                    : "A horned melon grows on grass or dirt: none under " + pos.toShortString() + "."));
            return 0;
        }
        BlockState state = odd.defaultBlockState().setValue(odd.shapeProperty(), form).setValue(GrownLilyBlock.FACING, facing);
        state = odd instanceof BlueNileLotusBlock lotus ? lotus.at(state, stage) : ((HornedMelonBlock) odd).at(state, stage);
        String why = odd.unfit(level, pos, state);
        if (why != null) {
            source.sendFailure(Component.literal("No " + name + " fits here: " + why + "."));
            return 0;
        }
        odd.plant(level, pos, state, Block.UPDATE_ALL);
        int n = form + 1;
        String way = facing.getSerializedName();
        BlockPos at = pos;
        source.sendSuccess(() -> Component.literal("A " + name + ", " + stage + ", form " + n + " turned " + way + ", its root at "
                + at.toShortString() + "."), true);
        return 1;
    }

    // ---- the savanna lilies (docs/plans/lilies-and-moth.md, step 2) ----

    private static final List<String> RIVER_STAGES = List.of("sprout", "young", "leafy", "buds", "early", "full", "late", "seed");
    private static final List<String> IMPALA_STAGES = List.of("seedling", "young", "leafy", "buds", "flowering", "pods");

    /** {@code <stage> [form] [facing]} for a lily: form 1 to 5 (random if left out), facing (a one-sided river lily by water leans over it if left out). */
    private static RequiredArgumentBuilder<CommandSourceStack, String> lilyStage(boolean river) {
        List<String> stages = river ? RIVER_STAGES : IMPALA_STAGES;
        return Commands.argument("stage", StringArgumentType.word())
                .suggests((c, b) -> SharedSuggestionProvider.suggest(stages, b))
                .executes(c -> putLily(c.getSource(), river, StringArgumentType.getString(c, "stage"), -1, null))
                .then(Commands.argument("form", IntegerArgumentType.integer(1, LilyShape.FORMS))
                        .executes(c -> putLily(c.getSource(), river, StringArgumentType.getString(c, "stage"),
                                IntegerArgumentType.getInteger(c, "form") - 1, null))
                        .then(Commands.argument("facing", StringArgumentType.word())
                                .suggests((c, b) -> SharedSuggestionProvider.suggest(List.of("north", "east", "south", "west"), b))
                                .executes(c -> putLily(c.getSource(), river, StringArgumentType.getString(c, "stage"),
                                        IntegerArgumentType.getInteger(c, "form") - 1,
                                        Direction.byName(StringArgumentType.getString(c, "facing"))))));
    }

    /**
     * A river lily or impala lily put down where the command is run (its root block at the runner's feet; with no form
     * and no turn given, chosen as a planted one is, {@link LilyRoom}, so by a wall it leans away from it): a sprout,
     * seedling or young one, or a grown one at a stage of its round (a river lily in flower full of nectar). A lily
     * already there is replaced; anything else in the way that does not give way (plants do) stops it.
     */
    private static int putLily(CommandSourceStack source, boolean river, String stage, int form, Direction facing) {
        List<String> stages = river ? RIVER_STAGES : IMPALA_STAGES;
        String name = river ? "river lily" : "impala lily";
        if (!stages.contains(stage)) {
            source.sendFailure(Component.literal("Stage must be one of " + String.join(", ", stages) + "."));
            return 0;
        }
        if (facing != null && facing.getAxis().isVertical()) {
            source.sendFailure(Component.literal("Facing must be north, east, south or west."));
            return 0;
        }
        ServerLevel level = source.getLevel();
        BlockPos pos = BlockPos.containing(source.getPosition());
        clearLily(level, pos);
        GrownLilyBlock grown = river ? LilyBlocks.RIVER_LILY.get() : LilyBlocks.IMPALA_LILY.get();
        if (form < 0 && facing == null) {                   // neither given: as a planted one, leaning away from a wall
            LilyRoom.Choice c = LilyRoom.chooseNew(level, pos, grown, level.random);
            form = c.form();
            facing = c.facing();
        }
        if (form < 0) {
            form = level.random.nextInt(LilyShape.FORMS);
        }
        if (facing == null) {
            facing = river ? RiverLilyBlock.facingToward(level, pos, form, level.random) : Direction.from2DDataValue(level.random.nextInt(4));
        }
        if (!grown.soilUnder(level, pos)) {
            source.sendFailure(Component.literal("A" + (river ? " river lily grows on grass or dirt" : "n impala lily grows on dirt or sand")
                    + ": none under " + pos.toShortString() + "."));
            return 0;
        }
        String what;
        if (stage.equals("sprout") || stage.equals("seedling") || stage.equals("young")) {
            if (!RaisinBushBlock.free(level.getBlockState(pos))) {
                source.sendFailure(Component.literal("Something is in the way at " + pos.toShortString() + "."));
                return 0;
            }
            Block block = stage.equals("young") ? (river ? LilyBlocks.RIVER_LILY_YOUNG.get() : LilyBlocks.IMPALA_LILY_YOUNG.get())
                    : river ? LilyBlocks.RIVER_LILY_SPROUT.get() : LilyBlocks.IMPALA_LILY_SEEDLING.get();
            level.setBlock(pos, block.defaultBlockState().setValue(LilyYoungBlock.SHAPE, form).setValue(LilyYoungBlock.FACING, facing),
                    Block.UPDATE_ALL);
            what = "A " + name + " " + stage;
        } else {
            BlockState state = grown.defaultBlockState().setValue(GrownLilyBlock.SHAPE, form).setValue(GrownLilyBlock.FACING, facing);
            if (river) {
                RiverLilyStage s = RiverLilyStage.byName(stage);
                state = state.setValue(RiverLilyBlock.STAGE, s).setValue(RiverLilyBlock.NECTAR, s.open() ? RiverLilyBlock.FULL : 0);
            } else {
                state = state.setValue(ImpalaLilyBlock.STAGE, ImpalaLilyStage.byName(stage));
            }
            String why = grown.unfit(level, pos, state);
            if (why != null) {
                source.sendFailure(Component.literal("No grown " + name + " fits here: " + why + "."));
                return 0;
            }
            grown.plant(level, pos, state, Block.UPDATE_ALL);
            what = "A grown " + name + ", " + stage + ",";
        }
        int n = form + 1;
        String way = facing.getSerializedName();
        source.sendSuccess(() -> Component.literal(what + " form " + n + " turned " + way + ", its root at " + pos.toShortString() + "."), true);
        return 1;
    }

    /** Takes away a lily already there (its root at pos, or pos one of a lily's guards). */
    private static void clearLily(ServerLevel level, BlockPos pos) {
        BlockState here = level.getBlockState(pos);
        if (here.getBlock() instanceof PlantGuardBlock && !(here.getBlock() instanceof RaisinBushGuardBlock)) {
            BlockPos root = PlantGuardBlock.root(pos, here);
            if (level.getBlockState(root).getBlock() instanceof GrownLilyBlock) {
                level.setBlock(root, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
            }
        }
        if (here.getBlock() instanceof GrownLilyBlock || here.getBlock() instanceof LilyYoungBlock) {
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        }
    }

    /**
     * {@code field <chunks>}: new land's raisin bushes laid by its own rule ({@link RaisinBushFeature#lay}, every column
     * taken as open savanna) over the chunks within so many of the runner's, for measuring a savanna's worth of them on
     * the film's flat land (the plan's step 3, {@code tools/film/raisin_bush_field.film}).
     */
    private static int field(CommandSourceStack source, int chunks) {
        ServerLevel level = source.getLevel();
        BlockPos at = BlockPos.containing(source.getPosition());
        int cx = at.getX() >> 4, cz = at.getZ() >> 4, bushes = 0;
        for (int dx = -chunks; dx <= chunks; dx++) {
            for (int dz = -chunks; dz <= chunks; dz++) {
                bushes += RaisinBushFeature.lay(level, level.random, (cx + dx) << 4, (cz + dz) << 4, true);
            }
        }
        int n = bushes, squares = (2 * chunks + 1) * (2 * chunks + 1);
        SavannaMod.LOGGER.info("[raisin bushes] field: {} bushes laid over {} chunks round {}", n, squares, at.toShortString());
        source.sendSuccess(() -> Component.literal(n + " raisin bushes laid over " + squares + " chunks."), true);
        return n;
    }

    private static int put(CommandSourceStack source, String stage, int shape, Direction facing) {
        if (!STAGES.contains(stage)) {
            source.sendFailure(Component.literal("Stage must be one of " + String.join(", ", STAGES) + "."));
            return 0;
        }
        ServerLevel level = source.getLevel();
        if (facing == null) {
            facing = Direction.from2DDataValue(level.random.nextInt(4));
        } else if (facing.getAxis().isVertical()) {
            source.sendFailure(Component.literal("Facing must be north, east, south or west."));
            return 0;
        }
        if (shape < 0) {
            shape = level.random.nextInt(RaisinBushShape.SHAPES);
        }
        BlockPos pos = BlockPos.containing(source.getPosition());
        clear(level, pos);
        if (!RaisinBushBlock.soilUnder(level, pos)) {
            source.sendFailure(Component.literal("A raisin bush grows only on soil (grass, dirt and the like): none under "
                    + pos.toShortString() + "."));
            return 0;
        }
        String what;
        if (stage.equals("sprout") || stage.equals("young")) {
            if (!RaisinBushBlock.free(level.getBlockState(pos))) {
                source.sendFailure(Component.literal("Something is in the way at " + pos.toShortString() + "."));
                return 0;
            }
            var block = stage.equals("sprout") ? RaisinBushBlocks.RAISIN_BUSH_SPROUT.get() : RaisinBushBlocks.RAISIN_BUSH_YOUNG.get();
            level.setBlock(pos, block.defaultBlockState().setValue(RaisinBushYoungBlock.SHAPE, shape)
                    .setValue(RaisinBushYoungBlock.FACING, facing), Block.UPDATE_ALL);
            what = "A raisin bush " + stage;
        } else {
            String why = RaisinBushBlock.unfit(level, pos);
            if (why != null) {
                source.sendFailure(Component.literal("No grown raisin bush fits here: " + why + "."));
                return 0;
            }
            boolean half = stage.endsWith("_half");
            RaisinStage s = stage.equals("picked") ? RaisinStage.LEAFY : RaisinStage.byName(half ? stage.substring(0, stage.length() - 5) : stage);
            int bites = s.fruiting() ? (half ? RaisinStage.FULL / 2 : RaisinStage.FULL) : 0;
            RaisinBushBlock.plant(level, pos, RaisinBushBlocks.RAISIN_BUSH.get().defaultBlockState().setValue(RaisinBushBlock.SHAPE, shape)
                    .setValue(RaisinBushBlock.FACING, facing).setValue(RaisinBushBlock.STAGE, s).setValue(RaisinBushBlock.BITES, bites));
            what = "A grown raisin bush, " + stage.replace('_', ' ') + (s.fruiting() ? " (" + bites + " bites of fruit)" : "") + ",";
        }
        int n = shape + 1;
        String way = facing.getSerializedName();
        source.sendSuccess(() -> Component.literal(what + " shape " + n + " turned " + way + ", its root at " + pos.toShortString() + "."), true);
        return 1;
    }

    /** Takes away a bush already there (its root at pos, or pos one of a bush's guards). */
    private static void clear(ServerLevel level, BlockPos pos) {
        BlockState here = level.getBlockState(pos);
        if (here.getBlock() instanceof RaisinBushGuardBlock) {
            BlockPos root = RaisinBushGuardBlock.root(pos, here);
            if (level.getBlockState(root).getBlock() instanceof RaisinBushBlock) {
                level.setBlock(root, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
            }
        }
        if (here.getBlock() instanceof RaisinBushBlock || here.getBlock() instanceof RaisinBushYoungBlock) {
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        }
    }
}
