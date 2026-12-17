package com.antcolonies.savanna.command;

import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.block.river.QuiverAloeBlock;
import com.antcolonies.savanna.block.thornveld.CreepingPlant;
import com.antcolonies.savanna.block.thornveld.TruffleBlock;
import com.antcolonies.savanna.registry.GroundBlocks;
import com.antcolonies.savanna.registry.RiverPlantBlocks;
import com.antcolonies.savanna.registry.SavannaBlocks;
import com.antcolonies.savanna.registry.ThornveldFindBlocks;
import com.antcolonies.savanna.tree.Forest;
import com.antcolonies.savanna.tree.TreeStage;
import com.antcolonies.savanna.tree.leadwood.LeadwoodShape;
import com.antcolonies.savanna.tree.mopane.MopanePlacer;
import com.antcolonies.savanna.tree.mopane.MopaneShape;
import com.antcolonies.savanna.tree.shepherd.ShepherdPlacer;
import com.antcolonies.savanna.tree.shepherd.ShepherdShape;
import com.antcolonies.savanna.worldgen.BonesFeature;
import com.antcolonies.savanna.worldgen.BoulderFeature;
import com.antcolonies.savanna.worldgen.BoulderShape;
import com.antcolonies.savanna.worldgen.DeadForest;
import com.antcolonies.savanna.worldgen.DeadForestFeature;
import com.antcolonies.savanna.worldgen.DriedPan;
import com.antcolonies.savanna.worldgen.DryGroundFeature;
import com.antcolonies.savanna.worldgen.DustDriftFeature;
import com.antcolonies.savanna.worldgen.Drylands;
import com.antcolonies.savanna.worldgen.GiantTreePiece;
import com.antcolonies.savanna.worldgen.GiantTreeStructure;
import com.antcolonies.savanna.worldgen.GrassFieldsFeature;
import com.antcolonies.savanna.worldgen.MopaneGroveStructure;
import com.antcolonies.savanna.worldgen.MopaneGroves;
import com.antcolonies.savanna.worldgen.RaisinBushFeature;
import com.antcolonies.savanna.worldgen.KopjeStructure;
import com.antcolonies.savanna.worldgen.HighlandPlantFeature;
import com.antcolonies.savanna.worldgen.SteppeFloraFeature;
import com.antcolonies.savanna.worldgen.ThornThicketFeature;
import com.antcolonies.savanna.worldgen.kopje.KopjeCavernPlacer;
import com.antcolonies.savanna.worldgen.kopje.KopjeCavernShape;
import com.antcolonies.savanna.worldgen.kopje.KopjeShape;
import com.antcolonies.savanna.worldgen.kopje.Kopjes;
import com.antcolonies.savanna.worldgen.ThornThickets;
import com.antcolonies.savanna.weather.TumbleweedEntity;
import com.antcolonies.savanna.worldgen.ThornveldFindsFeature;
import com.antcolonies.savanna.worldgen.ThornveldTrees;
import com.antcolonies.savanna.tree.cube.CubeKind;
import com.antcolonies.savanna.tree.river.RiverTreePlacer;
import com.antcolonies.savanna.tree.river.RiverTreeShape;
import com.antcolonies.savanna.tree.steppe.SteppeTreePlacer;
import com.antcolonies.savanna.tree.steppe.SteppeTreeShape;
import com.antcolonies.savanna.worldgen.TreePlacer;
import com.mojang.brigadier.arguments.IntegerArgumentType;

import java.util.List;
import java.util.Locale;

import org.jetbrains.annotations.Nullable;

import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/**
 * {@code /antcolonies land dry <chunks>}: the dry savanna's ground and grass fields laid by new land's own two rules
 * ({@link DryGroundFeature#lay}, {@link GrassFieldsFeature#lay}) on the grass blocks round the runner, as in the driest
 * land: to look at them without a new world, for the film and for measuring. {@code land bare <chunks>}: the ground
 * alone. {@code land flats <chunks>} (5 at least: smaller ones would be all edge): the deadwood flats, bare pan in the middle,
 * the gold grass coming in over their own 40 blocks, then 2 chunks of gold plain round them, with their dead forest (a vanished
 * river's bed winding open through it from west to east), small dried pans, boulders, bones, stumps and the dust
 * piles ({@code open} after the number: the ground, the boulders and the dust alone, for the older film scenes; on the same ground again: the trees and what came with them stay, the ground and the grass are laid anew). The old savanna tufts come
 * off first each time. {@code land thornveld <chunks>} (5 at least): the red thornveld the same way, its red ground, its wide trails
 * with their dust hollows and pink grass, its mopane groves, lone giants, thorn thickets and small finds, the gold plain round it.
 * {@code land steppe <chunks>} (5 at least): the rocky steppe the same way, its gravel, flat granite, loose stones and its kopjes, far apart as new land's (8 or more to meet a few);
 * {@code land corkwood [form_a|form_b|ancient|dead|seedling|young] [number]} and {@code land rock_fig [cliff_hugger|ancient_fig|seedling|young] [number]}: one of
 * the steppe's two trees (a fig goes on top of what stands four blocks in front of the runner: at an edge its roots pour over it);
 * {@code land river_willow|waterberry|wild_olive|river_bushwillow|fever_tree [form_a|form_b|ancient|dead|seedling|young] [number]}: one of the highland
 * rivers' trees (a waterberry as a fig, at an edge);
 * {@code land kopje [shape] [number]}: one kopje in front of the runner (an even number: its rain pools full); {@code land grotto|rock_art|gong [number]}: the first from that number on with a grotto (its mouth towards the runner), paintings or a rock gong. The same place in the same world always gets the same trails. {@code land boulder [dome|balancing|whaleback]}:
 * a boulder 6 blocks in front of the runner on grass or bare earth, one of Neon's three at their own size, or any as new
 * land makes them. {@code land leadwood [sentinel|stag|trunk|giant|pole]}: a dead leadwood 8 blocks in front of the runner, as new land's. {@code land shepherd [fork|wind|ancient|dead]}: a shepherd's tree 10 blocks in
 * front of the runner, in the tree book as new land's (green but with {@code dead}; with none named, any as new land's);
 * {@code land mopane [scrub|bushveld|cathedral|dead|rubbed|seedling|young|grove] [number]}: a mopane of the red thornveld, or a grove of them.
 * {@code shepherd seedling} and {@code shepherd young [number] [how grown, 0 to 99]}: one still growing up.
 * {@code land thicket [number]}: one of the thornveld's thickets of thorn bushes, a flame lily climbing it.
 * {@code land find <melon|claw|truffle>}: a ripe one of the thornveld's small finds three blocks in front of the runner; {@code land giant
 * [camel_thorn|baobab] [number]}: one of its lone giants.
 * {@code land pan}: one of the flats' dried pans in front of the runner, dug into the ground that is there.
 * {@code land tumbleweed [silver|copper]}: one sets off ten blocks upwind of the player. {@code land devil}: a dust devil rises
 * upwind of the player and comes for them.
 * A number after a tree or a pan gives the same one again (for the film).
 */
@EventBusSubscriber(modid = SavannaMod.MODID)
public class DryLandCommands {
    /** What new land lays, in its order. */
    private enum Step {
        GROUND, SAUCERS, BOULDERS, TREES, OLD_REMAINS, DUST, FLORA, GRASS, THICKETS, FINDS, ROCK_FLORA
    }

    @SubscribeEvent
    public static void onRegisterCommands(RegisterCommandsEvent event) {
        for (boolean grass : new boolean[] {true, false}) {
            event.getDispatcher().register(Commands.literal("antcolonies").requires(source -> source.hasPermission(2))
                    .then(Commands.literal("land").then(Commands.literal(grass ? "dry" : "bare")
                            .then(Commands.argument("chunks", IntegerArgumentType.integer(0, 16))
                                    .executes(c -> lay(c.getSource(), IntegerArgumentType.getInteger(c, "chunks"), grass))))));
        }
        event.getDispatcher().register(Commands.literal("antcolonies").requires(source -> source.hasPermission(2))
                .then(Commands.literal("land").then(Commands.literal("flats").then(Commands.argument("chunks", IntegerArgumentType.integer(5, 16))
                        .executes(c -> flats(c.getSource(), IntegerArgumentType.getInteger(c, "chunks"), false))
                        .then(Commands.literal("open").executes(c -> flats(c.getSource(), IntegerArgumentType.getInteger(c, "chunks"), true)))))));
        event.getDispatcher().register(Commands.literal("antcolonies").requires(source -> source.hasPermission(2))
                .then(Commands.literal("land").then(Commands.literal("thornveld").then(Commands.argument("chunks", IntegerArgumentType.integer(5, 16))
                        .executes(c -> thornveld(c.getSource(), IntegerArgumentType.getInteger(c, "chunks")))))));
        event.getDispatcher().register(Commands.literal("antcolonies").requires(source -> source.hasPermission(2))
                .then(Commands.literal("land").then(Commands.literal("steppe").then(Commands.argument("chunks", IntegerArgumentType.integer(5, 16))
                        .executes(c -> steppe(c.getSource(), IntegerArgumentType.getInteger(c, "chunks")))))));
        var boulder = Commands.literal("boulder").executes(c -> boulder(c.getSource(), null));
        for (BoulderShape.Kind kind : BoulderShape.Kind.values()) {
            boulder.then(Commands.literal(kind.name().toLowerCase(Locale.ROOT)).executes(c -> boulder(c.getSource(), kind)));
        }
        event.getDispatcher().register(Commands.literal("antcolonies").requires(source -> source.hasPermission(2)).then(Commands.literal("land").then(boulder)));
        event.getDispatcher().register(Commands.literal("antcolonies").requires(source -> source.hasPermission(2)).then(Commands.literal("land").then(Commands.literal("cave")
                .executes(c -> cave(c.getSource())))));
        var kopje = Commands.literal("kopje").executes(c -> kopje(c.getSource(), null, anySeed(c.getSource())));
        for (KopjeShape.Kind kind : KopjeShape.Kind.values()) {
            kopje.then(Commands.literal(kind.name().toLowerCase(Locale.ROOT)).executes(c -> kopje(c.getSource(), kind, anySeed(c.getSource())))
                    .then(Commands.argument("number", IntegerArgumentType.integer(0)).executes(c -> kopje(c.getSource(), kind, IntegerArgumentType.getInteger(c, "number")))));
        }
        event.getDispatcher().register(Commands.literal("antcolonies").requires(source -> source.hasPermission(2)).then(Commands.literal("land").then(kopje)));
        for (String what : new String[] {"grotto", "rock_art", "gong"}) {
            event.getDispatcher().register(Commands.literal("antcolonies").requires(source -> source.hasPermission(2)).then(Commands.literal("land")
                    .then(Commands.literal(what).executes(c -> shelter(c.getSource(), what, anySeed(c.getSource())))
                            .then(Commands.argument("number", IntegerArgumentType.integer(0)).executes(c -> shelter(c.getSource(), what, IntegerArgumentType.getInteger(c, "number")))))));
        }
        var cavern = Commands.literal("cavern").executes(c -> cavern(c.getSource(), KopjeCavernShape.Archetype.SUN_CASCADE_SYSTEM, anySeed(c.getSource())));
        for (KopjeCavernShape.Archetype arch : KopjeCavernShape.Archetype.values()) {
            String shortName = arch == KopjeCavernShape.Archetype.SUN_CASCADE_SYSTEM ? "sun_cascade"
                    : arch == KopjeCavernShape.Archetype.TWIN_SINKHOLE_CROSSING ? "twin_sinkhole" : "grotto_deep";
            cavern.then(Commands.literal(shortName).executes(c -> cavern(c.getSource(), arch, anySeed(c.getSource())))
                    .then(Commands.argument("seed", IntegerArgumentType.integer(1)).executes(c -> cavern(c.getSource(), arch, IntegerArgumentType.getInteger(c, "seed")))));
        }
        event.getDispatcher().register(Commands.literal("antcolonies").requires(source -> source.hasPermission(2)).then(Commands.literal("land").then(cavern)));
        var leadwood = Commands.literal("leadwood").executes(c -> leadwood(c.getSource(), null, anySeed(c.getSource())));
        for (LeadwoodShape.Form form : LeadwoodShape.Form.values()) {
            leadwood.then(Commands.literal(form.name().toLowerCase(Locale.ROOT)).executes(c -> leadwood(c.getSource(), form, anySeed(c.getSource())))
                    .then(Commands.argument("seed", IntegerArgumentType.integer(0)).executes(c -> leadwood(c.getSource(), form, IntegerArgumentType.getInteger(c, "seed")))));
        }
        var shepherd = Commands.literal("shepherd").executes(c -> shepherd(c.getSource(), null, false, anySeed(c.getSource())));
        for (int i = 0; i <= ShepherdShape.Form.values().length; i++) {
            boolean dead = i == ShepherdShape.Form.values().length;
            ShepherdShape.Form form = dead ? null : ShepherdShape.Form.values()[i];
            shepherd.then(Commands.literal(dead ? "dead" : form.name().toLowerCase(Locale.ROOT)).executes(c -> shepherd(c.getSource(), form, dead, anySeed(c.getSource())))
                    .then(Commands.argument("seed", IntegerArgumentType.integer(0)).executes(c -> shepherd(c.getSource(), form, dead, IntegerArgumentType.getInteger(c, "seed")))));
        }
        for (boolean seedling : new boolean[] {true, false}) { // (their age in hundredths: 25 is Neon's young tree, 100 the grown one)
            double age = seedling ? 0 : 0.25;
            shepherd.then(Commands.literal(seedling ? "seedling" : "young").executes(c -> little(c.getSource(), age, anySeed(c.getSource())))
                    .then(Commands.argument("seed", IntegerArgumentType.integer(0)).executes(c -> little(c.getSource(), age, IntegerArgumentType.getInteger(c, "seed")))
                            .then(Commands.argument("age", IntegerArgumentType.integer(0, 99)).executes(c -> little(c.getSource(), IntegerArgumentType.getInteger(c, "age") / 100.0,
                                    IntegerArgumentType.getInteger(c, "seed"))))));
        }
        var aloe = Commands.literal("quiver_aloe").executes(c -> quiverAloe(c.getSource(), QuiverAloeBlock.Size.OLD));
        for (QuiverAloeBlock.Size size : QuiverAloeBlock.Size.values()) {
            aloe.then(Commands.literal(size.getSerializedName()).executes(c -> quiverAloe(c.getSource(), size)));
        }
        event.getDispatcher().register(Commands.literal("antcolonies").requires(source -> source.hasPermission(2)).then(Commands.literal("land").then(aloe)));
        event.getDispatcher().register(Commands.literal("antcolonies").requires(source -> source.hasPermission(2)).then(Commands.literal("land").then(Commands.literal("river_plants")
                .executes(c -> riverPlants(c.getSource())))));
        var steppeTrees = Commands.literal("antcolonies").requires(source -> source.hasPermission(2));
        for (CubeKind kind : List.of(SteppeTreePlacer.CORKWOOD, SteppeTreePlacer.ROCK_FIG, RiverTreePlacer.WILLOW, RiverTreePlacer.WATERBERRY, RiverTreePlacer.OLIVE,
                RiverTreePlacer.BUSHWILLOW, RiverTreePlacer.FEVER_TREE)) {
            var tree = Commands.literal(kind.name()).executes(c -> steppeTree(c.getSource(), kind, null, anySeed(c.getSource())));
            for (String what : steppeLooks(kind)) {
                tree.then(Commands.literal(what).executes(c -> steppeTree(c.getSource(), kind, what, anySeed(c.getSource())))
                        .then(Commands.argument("seed", IntegerArgumentType.integer(0)).executes(c -> steppeTree(c.getSource(), kind, what, IntegerArgumentType.getInteger(c, "seed")))));
            }
            steppeTrees.then(Commands.literal("land").then(tree));
        }
        event.getDispatcher().register(steppeTrees);
        var mopane = Commands.literal("mopane").executes(c -> mopane(c.getSource(), null, anySeed(c.getSource())));
        for (String what : MOPANES) {
            mopane.then(Commands.literal(what).executes(c -> mopane(c.getSource(), what, anySeed(c.getSource())))
                    .then(Commands.argument("seed", IntegerArgumentType.integer(0)).executes(c -> mopane(c.getSource(), what, IntegerArgumentType.getInteger(c, "seed")))));
        }
        event.getDispatcher().register(Commands.literal("antcolonies").requires(source -> source.hasPermission(2)).then(Commands.literal("land").then(leadwood).then(shepherd).then(mopane)
                .then(Commands.literal("pan").executes(c -> pan(c.getSource(), anySeed(c.getSource())))
                        .then(Commands.argument("seed", IntegerArgumentType.integer(0)).executes(c -> pan(c.getSource(), IntegerArgumentType.getInteger(c, "seed")))))
                .then(Commands.literal("thicket").executes(c -> thicket(c.getSource(), anySeed(c.getSource())))
                        .then(Commands.argument("seed", IntegerArgumentType.integer(0)).executes(c -> thicket(c.getSource(), IntegerArgumentType.getInteger(c, "seed")))))
                .then(find()).then(giant())
                .then(Commands.literal("tumbleweed").executes(c -> tumbleweed(c.getSource(), TumbleweedEntity.Colour.GOLD))
                        .then(Commands.literal("silver").executes(c -> tumbleweed(c.getSource(), TumbleweedEntity.Colour.SILVER)))
                        .then(Commands.literal("copper").executes(c -> tumbleweed(c.getSource(), TumbleweedEntity.Colour.COPPER))))
                .then(Commands.literal("devil").executes(c -> devil(c.getSource())))));
    }

    private static com.mojang.brigadier.builder.LiteralArgumentBuilder<CommandSourceStack> find() {
        return Commands.literal("find").then(Commands.literal("melon").executes(c -> find(c.getSource(), ThornveldFindBlocks.of(CreepingPlant.TSAMMA_MELON).get().at(CreepingPlant.TSAMMA_MELON.fruit()))))
                .then(Commands.literal("claw").executes(c -> find(c.getSource(), ThornveldFindBlocks.of(CreepingPlant.DEVILS_CLAW).get().at(CreepingPlant.DEVILS_CLAW.fruit()))))
                .then(Commands.literal("truffle").executes(c -> find(c.getSource(), ThornveldFindBlocks.TRUFFLE.get().defaultBlockState()
                        .setValue(TruffleBlock.STAGE, TruffleBlock.Stage.EXPOSED))));
    }

    /** One of the red thornveld's small finds, ripe, three blocks in front of the runner. */
    private static int find(CommandSourceStack source, BlockState what) {
        ServerLevel level = source.getLevel();
        BlockPos at = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, ahead(source, 3));
        if (!level.getBlockState(at).canBeReplaced() || !what.canSurvive(level, at)) {
            source.sendFailure(Component.literal("No room there: it wants grass, dirt or red earth with nothing on it."));
            return 0;
        }
        level.setBlock(at, what, Block.UPDATE_ALL);
        source.sendSuccess(() -> Component.literal(what.getBlock().getName().getString() + " at " + at.toShortString() + ", ripe."), true);
        return 1;
    }

    private static com.mojang.brigadier.builder.LiteralArgumentBuilder<CommandSourceStack> giant() {
        var out = Commands.literal("giant").executes(c -> giant(c.getSource(), null, anySeed(c.getSource())));
        for (String kind : List.of("camel_thorn", "baobab")) {
            String book = Forest.seedlingKind(kind);
            out.then(Commands.literal(kind).executes(c -> giant(c.getSource(), book, anySeed(c.getSource())))
                    .then(Commands.argument("seed", IntegerArgumentType.integer(0)).executes(c -> giant(c.getSource(), book, IntegerArgumentType.getInteger(c, "seed")))));
        }
        return out;
    }

    /** One of the red thornveld's lone giants in front of the runner, through the tree book, a baobab on its bare apron. */
    private static int giant(CommandSourceStack source, @Nullable String kind, int number) {
        ServerLevel level = source.getLevel();
        GiantTreeStructure.Pick pick = ThornveldTrees.pick(RandomSource.create(number), kind);
        BlockPos foot = ThornveldTrees.stand(level, pick, ahead(source, 20));
        if (foot == null) {
            source.sendFailure(Component.literal("No room for a giant there: it wants dry ground with no tree near."));
            return 0;
        }
        ThornveldTrees.aprons(level, foot, 1);
        source.sendSuccess(() -> Component.literal("A " + (pick.stage() == TreeStage.LIVING ? "" : "dead ") + (pick.kind().equals("baobab") ? "baobab" : "camel thorn") + " (number " + number + ") at "
                + foot.toShortString() + "."), true);
        return 1;
    }

    /** A dust devil rises {@link #DEVIL_FROM} blocks upwind of the player, on any ground at any hour, and comes for them. */
    private static int devil(CommandSourceStack source) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        if (source.getLevel().getRainLevel(1) > 0) {
            source.sendFailure(Component.literal("It is raining: no dust devil rises. Try /weather clear."));
            return 0;
        }
        if (com.antcolonies.savanna.weather.DrylandsWeather.sendDevilNow(source.getLevel(), source.getPlayerOrException(), DEVIL_FROM) == null) {
            source.sendFailure(Component.literal("No land for a dust devil upwind (east) of you."));
            return 0;
        }
        source.sendSuccess(() -> Component.literal("A dust devil rises " + DEVIL_FROM + " blocks upwind (east) of you and comes your way."), true);
        return 1;
    }

    private static final int DEVIL_FROM = 14;

    /** A tumbleweed sets off ten blocks upwind of the player, on any ground. */
    private static int tumbleweed(CommandSourceStack source, TumbleweedEntity.Colour colour) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        if (com.antcolonies.savanna.weather.DrylandsWeather.sendNow(source.getLevel(), source.getPlayerOrException(), colour) == null) {
            source.sendFailure(Component.literal("No room for a tumbleweed ten blocks upwind (east) of you."));
            return 0;
        }
        source.sendSuccess(() -> Component.literal("A tumbleweed sets off ten blocks upwind (east) of you."), true);
        return 1;
    }

    private static int anySeed(CommandSourceStack source) {
        return source.getLevel().getRandom().nextInt(1_000_000);
    }

    /** The column so many blocks in front of the runner. */
    private static BlockPos ahead(CommandSourceStack source, int blocks) {
        double way = Math.toRadians(source.getRotation().y);
        return BlockPos.containing(source.getPosition().x - blocks * Math.sin(way), source.getPosition().y, source.getPosition().z + blocks * Math.cos(way));
    }

    private static int leadwood(CommandSourceStack source, @Nullable LeadwoodShape.Form form, int seed) {
        ServerLevel level = source.getLevel();
        RandomSource random = RandomSource.create(seed);
        BlockPos at = ahead(source, 8);
        LeadwoodShape.Form f = form != null ? form : LeadwoodShape.Form.values()[random.nextInt(LeadwoodShape.Form.values().length)];
        long tree = LeadwoodShape.seed(f, random.nextLong());
        BlockPos foot = DeadForestFeature.stand(level, tree, at.getX(), at.getZ());
        if (foot == null) {
            source.sendFailure(Component.literal("No room for a leadwood there: it wants nearly level, dry ground."));
            return 0;
        }
        dustRound(level, foot, LeadwoodShape.reach(f, tree));
        source.sendSuccess(() -> Component.literal("A dead leadwood (" + f.name().toLowerCase(Locale.ROOT) + ", number " + seed + ") at "
                + foot.toShortString() + "."), true);
        return 1;
    }

    private static int shepherd(CommandSourceStack source, @Nullable ShepherdShape.Form form, boolean dead, int number) {
        ServerLevel level = source.getLevel();
        RandomSource random = RandomSource.create(number);
        BlockPos at = ahead(source, 10);
        BlockPos foot = GiantTreeStructure.levelFoot(dryTop(level), at.getX(), at.getZ());
        if (foot == null) {
            source.sendFailure(Component.literal("No room for a shepherd's tree there: it wants level, dry ground."));
            return 0;
        }
        GiantTreeStructure.Pick pick;
        do {
            pick = GiantTreeStructure.pick("shepherd", random);
        } while (dead ? !ShepherdShape.dead(pick.seed()) : form != null && (ShepherdShape.form(pick.seed()) != form || ShepherdShape.dead(pick.seed())));
        GiantTreePiece.put(level, pick, foot);
        ShepherdPlacer.ring(level, foot, new net.minecraft.world.level.levelgen.structure.BoundingBox(foot).inflatedBy(ShepherdPlacer.RING_REACH), net.minecraft.world.level.block.Block.UPDATE_ALL);
        String said = "A " + (ShepherdShape.dead(pick.seed()) ? "dead " : "") + "shepherd's tree (" + ShepherdShape.form(pick.seed()).name().toLowerCase(Locale.ROOT) + ", number " + number + ") at " + foot.toShortString() + ".";
        source.sendSuccess(() -> Component.literal(said), true);
        return 1;
    }

    /** A little shepherd's tree of this age, in the tree book: it grows up from here. */
    private static int little(CommandSourceStack source, double age, int number) {
        ServerLevel level = source.getLevel();
        BlockPos at = ahead(source, 6);
        BlockPos foot = GiantTreeStructure.levelFoot(dryTop(level), at.getX(), at.getZ());
        if (foot == null) {
            source.sendFailure(Component.literal("No room for a shepherd's tree there: it wants level, dry ground."));
            return 0;
        }
        GiantTreeStructure.Pick pick = new GiantTreeStructure.Pick(ShepherdPlacer.KIND, ShepherdShape.growing(number), age, TreeStage.LIVING);
        GiantTreePiece.put(level, pick, foot);
        source.sendSuccess(() -> Component.literal("A shepherd's tree " + (age < com.antcolonies.savanna.tree.TreeLife.YOUNG ? "seedling" : "growing up, " + Math.round(age * 100) + " of 100,")
                + " (number " + number + ") at " + foot.toShortString() + "."), true);
        return 1;
    }

    /** What {@code land corkwood}, {@code land rock_fig} and the five river trees can put down: the kind's grown forms, a dead one (no fig), and one still growing up. */
    private static List<String> steppeLooks(CubeKind kind) {
        return kind != SteppeTreePlacer.ROCK_FIG ? List.of("form_a", "form_b", "ancient", "dead", "seedling", "young") : List.of("cliff_hugger", "ancient_fig", "seedling", "young");
    }

    /** Which of those the grown tree of this number is. */
    private static String steppeLook(CubeKind kind, long seed) {
        Enum<?> form = kind instanceof SteppeTreePlacer steppe ? SteppeTreeShape.dead(steppe.tree(), seed) ? null : SteppeTreeShape.form(steppe.tree(), seed) : RiverTreeShape.form(seed);
        return form == null ? "dead" : form.name().toLowerCase(Locale.ROOT);
    }

    /**
     * A corkwood or a river tree nine blocks in front of the runner on level ground, or a rock fig or a waterberry on the top of whatever stands four
     * blocks in front of them, its roots down the rock if there is a drop beside it; in the tree book as new land's ({@code what} null: any grown one).
     */
    private static int steppeTree(CommandSourceStack source, CubeKind kind, @Nullable String what, int number) {
        ServerLevel level = source.getLevel();
        boolean fig = kind == SteppeTreePlacer.ROCK_FIG || kind == RiverTreePlacer.WATERBERRY, little = "seedling".equals(what) || "young".equals(what);
        String named = kind.name().replace('_', ' ');
        BlockPos at = ahead(source, fig ? 4 : 9);
        int top = dryTop(level).applyAsInt(at.getX(), at.getZ());
        BlockPos foot = !fig ? GiantTreeStructure.levelFoot(dryTop(level), at.getX(), at.getZ()) : top == Integer.MIN_VALUE ? null : at.atY(top);
        if (foot == null || Forest.get(level).near(foot, 3).stream().anyMatch(t -> t.foot.distSqr(foot) < 9)) {
            source.sendFailure(Component.literal("No room for a " + named + " there: it wants " + (fig ? "dry ground or rock" : "level, dry ground") + " with no tree on it."));
            return 0;
        }
        RandomSource random = RandomSource.create(number);
        long seed;
        do {
            seed = random.nextLong() & 0xFFFFFFFFL;
        } while (!little && what != null && !steppeLook(kind, seed).equals(what));
        GiantTreeStructure.Pick pick = little ? new GiantTreeStructure.Pick(kind.name(), kind.growing(seed), "seedling".equals(what) ? 0 : 0.4, TreeStage.LIVING)
                : new GiantTreeStructure.Pick(kind.name(), seed, 1, kind.stands(seed));
        GiantTreePiece.put(level, pick, foot);
        kind.grown(level, foot, pick.seed(), pick.age());
        String said = "A " + (pick.stage() == TreeStage.LIVING ? "" : "dead ") + named + " (" + (little ? what : steppeLook(kind, pick.seed()))
                + ", number " + number + ") at " + foot.toShortString() + ".";
        source.sendSuccess(() -> Component.literal(said), true);
        return 1;
    }

    /** A quiver aloe in front of the runner. */
    private static int quiverAloe(CommandSourceStack source, QuiverAloeBlock.Size size) {
        BlockPos at = ahead(source, size == QuiverAloeBlock.Size.OLD ? 7 : 4);
        BlockPos foot = source.getLevel().getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, at);
        QuiverAloeBlock aloe = RiverPlantBlocks.QUIVER_ALOE.get();
        if (!aloe.fits(source.getLevel(), foot, size)) {
            source.sendFailure(Component.literal("No room for a quiver aloe at " + foot.toShortString() + ": it wants earth, gravel or rock under it and " + size.blocks + " free blocks."));
            return 0;
        }
        aloe.stand(source.getLevel(), foot, size, Direction.fromYRot(source.getRotation().y).getOpposite());
        source.sendSuccess(() -> Component.literal("A " + size.getSerializedName() + " quiver aloe at " + foot.toShortString() + "."), true);
        return 1;
    }

    /** How many chunks each way {@code land river_plants} lays. */
    private static final int PLANTS_ROUND = 5;

    /** The small plants new land would have along a highland river, laid round the runner (for land made before they were). */
    private static int riverPlants(CommandSourceStack source) {
        ChunkPos middle = new ChunkPos(BlockPos.containing(source.getPosition()));
        HighlandPlantFeature.Laid laid = HighlandPlantFeature.Laid.NONE;
        for (int cx = middle.x - PLANTS_ROUND; cx <= middle.x + PLANTS_ROUND; cx++) {
            for (int cz = middle.z - PLANTS_ROUND; cz <= middle.z + PLANTS_ROUND; cz++) {
                laid = laid.and(HighlandPlantFeature.inWorld(source.getLevel(), cx, cz));
            }
        }
        HighlandPlantFeature.Laid all = laid;
        if (all.total() == 0) {
            source.sendFailure(Component.literal("Nothing to lay: no river of the highland here, or its plants stand already."));
            return 0;
        }
        source.sendSuccess(() -> Component.literal("Laid along the river: " + all.ferns() + " crevice ferns, " + all.reeds() + " restio reeds, " + all.torches() + " spear torches, "
                + all.quivers() + " quiver aloes."), true);
        return all.total();
    }

    /** What {@code land mopane} can put down: Neon's three forms, a dead one, one beside a dust hollow (its bark rubbed red), one still growing up, and a whole grove. */
    private static final List<String> MOPANES = List.of("scrub", "bushveld", "cathedral", "dead", "rubbed", "seedling", "young", "grove");

    /** A mopane in front of the runner, through the tree book ({@code what} null: any grown one). */
    private static int mopane(CommandSourceStack source, @Nullable String what, int number) {
        ServerLevel level = source.getLevel();
        RandomSource random = RandomSource.create(number);
        boolean grove = "grove".equals(what);
        BlockPos at = ahead(source, grove ? 22 : 9);
        MopaneGroves.Land land = MopaneGroveStructure.here(level, at, (x, z) -> Drylands.DEEP);
        List<MopaneGroves.Planned> trees;
        if (grove) {
            trees = MopaneGroves.plan(new MopaneGroves.Place(new ChunkPos(at), at.getX(), at.getZ(), MopaneGroves.FEWEST + random.nextInt(MopaneGroves.MOST - MopaneGroves.FEWEST + 1), random),
                    level.getSeed(), land, List.of());
        } else {
            BlockPos foot = MopaneGroves.foot(land, at.getX(), at.getZ());
            boolean little = "seedling".equals(what) || "young".equals(what);
            long seed;
            do {
                seed = random.nextLong() & 0xFFFFFFFFL;
            } while ("dead".equals(what) ? !MopaneShape.dead(seed) : what != null && MopaneShape.dead(seed) || "rubbed".equals(what) && MopaneShape.form(seed) == MopaneShape.Form.SCRUB
                    || what != null && !little && !"rubbed".equals(what) && MopaneShape.form(seed) != MopaneShape.Form.valueOf(what.toUpperCase(Locale.ROOT)));
            double age = !little ? 1 : "seedling".equals(what) ? 0 : 0.3;
            trees = foot == null ? List.of() : List.of(MopaneGroves.standing(new GiantTreeStructure.Pick(MopanePlacer.KIND, "rubbed".equals(what) ? MopaneShape.rubbed(seed) : seed, age,
                    little ? TreeStage.LIVING : MopanePlacer.stands(seed)), foot));
        }
        if (trees.isEmpty()) {
            source.sendFailure(Component.literal("No room for a mopane there: it wants nearly level, dry ground."));
            return 0;
        }
        trees.forEach(t -> GiantTreePiece.put(level, t.pick(), t.foot()));
        String said = trees.stream().map(t -> (t.pick().age() < 1 ? "a little one" : MopaneShape.dead(t.pick().seed()) ? "a dead one" : MopaneShape.form(t.pick().seed()).name().toLowerCase(Locale.ROOT)
                + " " + MopaneShape.coat(t.pick().seed()).name().toLowerCase(Locale.ROOT)) + " at " + t.foot().toShortString()).collect(java.util.stream.Collectors.joining(", "));
        SavannaMod.LOGGER.info("[dry land] Mopane number {}: {}", number, said);
        source.sendSuccess(() -> Component.literal((trees.size() == 1 ? "A mopane" : trees.size() + " mopanes") + " (number " + number + "): " + said + "."), true);
        return trees.size();
    }

    /** The first free block over the ground of each column, {@link Integer#MIN_VALUE} in water. */
    private static java.util.function.IntBinaryOperator dryTop(ServerLevel level) {
        return (x, z) -> {
            int free = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
            return level.getFluidState(new BlockPos(x, free - 1, z)).isEmpty() ? free : Integer.MIN_VALUE;
        };
    }

    /** The dust behind something just put down, if it stands on the flats' ground. */
    private static void dustRound(ServerLevel level, BlockPos at, double far) {
        int reach = Mth.ceil(far);
        for (int cx = at.getX() - reach >> 4; cx <= at.getX() + reach >> 4; cx++) {
            for (int cz = at.getZ() - reach >> 4; cz <= at.getZ() + reach >> 4; cz++) {
                DustDriftFeature.lay(level, cx << 4, cz << 4);
            }
        }
    }

    /** A dried pan in front of the runner, its nearer edge a few blocks off. */
    private static int pan(CommandSourceStack source, int seed) {
        ServerLevel level = source.getLevel();
        BlockPos at = ahead(source, 16);
        DriedPan.Plan plan = DriedPan.plan(RandomSource.create(seed), at.getX(), at.getZ(), TreePlacer.ground(level, at)::freeY);
        int laid = 0;
        for (int dx = -1; plan != null && dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                laid += DriedPan.lay(level, plan, ((at.getX() >> 4) + dx) << 4, ((at.getZ() >> 4) + dz) << 4);
            }
        }
        if (laid == 0) {
            source.sendFailure(Component.literal("No room for a pan there: it wants grass or bare earth, nearly level."));
            return 0;
        }
        String said = "Dried pan number " + seed + " at " + plan.middle().toShortString() + ": " + plan.words() + ".";
        SavannaMod.LOGGER.info("[dry land] {} Bones: {}", said, plan.bones());
        source.sendSuccess(() -> Component.literal(said), true);
        return laid;
    }

    /** A thicket of the red thornveld's thorn bushes in front of the runner, a flame lily on one of them. */
    private static int thicket(CommandSourceStack source, int number) {
        ServerLevel level = source.getLevel();
        BlockPos at = ahead(source, 9);
        RandomSource random = RandomSource.create(number);
        int[] laid = new int[ThornThickets.Kind.values().length];
        for (ThornThickets.Plant p : ThornThickets.one(number)) {
            int x = at.getX() + p.x(), z = at.getZ() + p.z();
            if (ThornThicketFeature.put(level, random, new BlockPos(x, level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z), z), p.kind())) {
                laid[p.kind().ordinal()]++;
            }
        }
        if (laid[0] + laid[1] == 0) {
            source.sendFailure(Component.literal("No room for a thicket there: it wants level grass, dirt or red earth."));
            return 0;
        }
        String said = "Thicket number " + number + " at " + at.toShortString() + ": " + laid[0] + " black thorns, " + laid[1] + " sickle bushes, " + laid[2] + " flame lilies.";
        SavannaMod.LOGGER.info("[dry land] {}", said);
        source.sendSuccess(() -> Component.literal(said), true);
        return laid[0] + laid[1] + laid[2];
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
        dustRound(level, at, shape.reach());
        source.sendSuccess(() -> Component.literal("A boulder of " + set + " blocks at " + at.toShortString() + "."), true);
        return set;
    }

    private static int lay(CommandSourceStack source, int chunks, boolean grass) {
        return lay(source, chunks, grass, false, false, NONE, NONE, NONE);
    }

    private static int flats(CommandSourceStack source, int chunks, boolean open) {
        return lay(source, chunks, true, true, !open, inside(source, chunks), NONE, NONE);
    }

    private static int thornveld(CommandSourceStack source, int chunks) {
        return lay(source, chunks, true, false, false, NONE, inside(source, chunks), NONE);
    }

    /** How far round the player a big cave of the highland is looked for. */
    private static final int CAVES_WITHIN = 3000;

    /** Says where the highland's nearest big cave lies (its door in the gorge, the middle of its hall); digs nothing. */
    private static int cave(CommandSourceStack source) {
        BlockPos[] at = com.antcolonies.savanna.worldgen.HighlandCaveStructure.nearest(source.getLevel(), BlockPos.containing(source.getPosition()), CAVES_WITHIN);
        if (at == null) {
            source.sendFailure(Component.literal("No big cave of the highland within " + CAVES_WITHIN + " blocks. Go to a rocky steppe first: /locate biome antcolonies:rocky_steppe"));
            return 0;
        }
        source.sendSuccess(() -> Component.literal("The nearest big cave: its door in the gorge is at " + at[0].toShortString() + ", its hall and lake at " + at[1].toShortString() + " (in new land only)."), false);
        return 1;
    }

    private static int kopje(CommandSourceStack source, @Nullable KopjeShape.Kind named, int number) {
        KopjeShape.Kind kind = named != null ? named : KopjeShape.Kind.values()[number % KopjeShape.Kind.values().length];
        BlockPos at = ahead(source, kind.hero ? 26 : 16);
        BlockPos foot = KopjeStructure.put(source.getLevel(), new Kopjes.Place(KopjeStructure.numbered(kind, number), at.getX(), at.getZ()), at.getY(), number % 2 == 0);
        int out = kind.hero ? 26 : 18;
        for (int cx = foot.getX() - out >> 4; cx <= foot.getX() + out >> 4; cx++) {
            for (int cz = foot.getZ() - out >> 4; cz <= foot.getZ() + out >> 4; cz++) {
                SteppeFloraFeature.byCommand(source.getLevel(), cx, cz, Drylands.Corners.all(60));
            }
        }
        var trees = com.antcolonies.savanna.worldgen.kopje.Kopje.of(KopjeStructure.numbered(kind, number)).trees();
        long figs = trees.stream().filter(com.antcolonies.savanna.worldgen.kopje.KopjeTrees.Planted::fig).count();
        String said = "A kopje (" + kind.name().toLowerCase(Locale.ROOT) + ", number " + number + ") at " + foot.toShortString() + ", with " + figs + " rock figs and up to " + (trees.size() - figs) + " corkwoods"
                + shelters(com.antcolonies.savanna.worldgen.kopje.Kopje.of(KopjeStructure.numbered(kind, number)), foot) + ".";
        SavannaMod.LOGGER.info("[dry land] {}", said);
        source.sendSuccess(() -> Component.literal(said), true);
        return 1;
    }

    /** What shelters a kopje has, for the command's answer: its grotto (and where its mouth is), its paintings, its gong. */
    private static String shelters(com.antcolonies.savanna.worldgen.kopje.Kopje k, BlockPos foot) {
        StringBuilder out = new StringBuilder();
        if (k.grotto != null) {
            int[] w = KopjeShape.WAYS[k.grotto.way];
            out.append(", a grotto ").append(k.grotto.deep).append(" blocks deep opening ").append(w[0] > 0 ? "east" : w[0] < 0 ? "west" : w[1] > 0 ? "south" : "north");
        }
        long art = k.things().stream().filter(t -> t.kind() == com.antcolonies.savanna.worldgen.kopje.KopjeThings.Kind.ART).count();
        if (art > 0) {
            out.append(", ").append(art).append(art == 1 ? " painting" : " paintings");
        }
        k.things().stream().filter(t -> t.kind() == com.antcolonies.savanna.worldgen.kopje.KopjeThings.Kind.GONG).findFirst()
                .ifPresent(g -> out.append(", a rock gong at ").append(foot.offset(g.x(), g.y(), g.z()).toShortString()));
        return out.toString();
    }

    /** How many numbers {@link #shelter} looks through for a kopje with what it wants. */
    private static final int LOOKS = 120;

    /**
     * {@code land grotto|rock_art|gong [number]}: the first hero kopje from that number on with a grotto (its mouth the way the runner looks
     * back from it, or the nearest way), or with paintings, or with a gong (any kopje), stood in front of the runner as {@code land kopje}.
     */
    private static int shelter(CommandSourceStack source, String what, int number) {
        double look = Math.toRadians(source.getRotation().y);
        double backX = Math.sin(look), backZ = -Math.cos(look); // (from the kopje back to the runner)
        int best = -1;
        KopjeShape.Kind bestKind = null;
        double good = -2;
        for (int n = number; n < number + LOOKS; n++) {
            KopjeShape.Kind kind = KopjeShape.Kind.values()[n % KopjeShape.Kind.values().length];
            if (!kind.hero && !what.equals("gong")) {
                continue;
            }
            var k = com.antcolonies.savanna.worldgen.kopje.Kopje.of(KopjeStructure.numbered(kind, n));
            double g = switch (what) {
                case "grotto" -> k.grotto == null ? -2 : KopjeShape.WAYS[k.grotto.way][0] * backX + KopjeShape.WAYS[k.grotto.way][1] * backZ;
                case "rock_art" -> k.things().stream().anyMatch(t -> t.kind() == com.antcolonies.savanna.worldgen.kopje.KopjeThings.Kind.ART) ? 1 : -2;
                default -> k.things().stream().anyMatch(t -> t.kind() == com.antcolonies.savanna.worldgen.kopje.KopjeThings.Kind.GONG) ? 1 : -2;
            };
            if (g > good) {
                good = g;
                best = n;
                bestKind = kind;
            }
            if (g > 0.7) {
                break;
            }
        }
        if (bestKind == null) {
            source.sendFailure(Component.literal("No kopje with a " + what.replace('_', ' ') + " among the " + LOOKS + " numbers from " + number + "."));
            return 0;
        }
        return kopje(source, bestKind, best);
    }

    private static int steppe(CommandSourceStack source, int chunks) {
        return lay(source, chunks, true, false, false, NONE, NONE, inside(source, chunks));
    }

    private static final Drylands.Corners.Into NONE = (x, z) -> 0;

    /** A land laid round the runner: its border runs {@link #MARGIN} blocks inside the laid square, its corners rounded. */
    private static Drylands.Corners.Into inside(CommandSourceStack source, int chunks) {
        BlockPos at = BlockPos.containing(source.getPosition());
        int mx = (at.getX() & ~15) + 8, mz = (at.getZ() & ~15) + 8;
        double half = 8 + 16 * chunks - MARGIN;
        return (x, z) -> half - Math.pow(Math.pow(Math.abs(x - mx), 4) + Math.pow(Math.abs(z - mz), 4), 0.25);
    }

    /** Plain gold grass left round the land the command lays, in blocks: enough to walk from it into the fade. */
    private static final int MARGIN = 32;

    /** Takes the savanna tufts off a chunk's ground, so what is laid after is the rule's own look, not it over an older one. */
    private static void clearTufts(ServerLevel level, int x0, int z0) {
        for (BlockPos column : BlockPos.betweenClosed(x0, 0, z0, x0 + 15, 0, z0 + 15)) {
            BlockPos top = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, column);
            for (BlockPos at : new BlockPos[] {top.above(), top}) {
                BlockState state = level.getBlockState(at);
                if (state.is(SavannaBlocks.DRY_GRASS.get()) || state.is(SavannaBlocks.TALL_DRY_GRASS.get()) || state.is(SavannaBlocks.ROSE_PLUME_GRASS.get())
                        || state.is(SavannaBlocks.TALL_ROSE_PLUME_GRASS.get()) || state.is(GroundBlocks.RED_DUST_DRIFT.get()) || SteppeFloraFeature.its(state) || state.is(com.antcolonies.savanna.registry.StoneBlocks.SAVANNA_COBBLES.get())) {
                    level.setBlock(at, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
                }
            }
        }
    }

    private static Drylands.Corners corners(Drylands.Corners.Into into, int x0, int z0) {
        return new Drylands.Corners(into.at(x0, z0), into.at(x0 + 16, z0), into.at(x0, z0 + 16), into.at(x0 + 16, z0 + 16));
    }

    /** The old river of the command's flats: how many blocks off its line a column lies, {@code x} and {@code z} from their middle. */
    private static double offRiver(double x, double z) {
        double bend = 26 * Math.sin(x / 36), slope = 26.0 / 36 * Math.cos(x / 36);
        return (z - bend) / Math.hypot(1, slope);
    }

    /** {@code flats}: with the flats' boulders and dust; {@code full}: and all else that stands and lies there, as new land has it (where it stands already from before, no more). */
    private static int lay(CommandSourceStack source, int chunks, boolean grass, boolean flats, boolean full, Drylands.Corners.Into intoFlats,
            Drylands.Corners.Into intoThornveld, Drylands.Corners.Into intoSteppe) {
        ServerLevel level = source.getLevel();
        BlockPos at = BlockPos.containing(source.getPosition());
        int ground = 0, plants = 0, boulders = 0, dust = 0, saucers = 0, remains = 0, trees = 0, flora = 0, thorns = 0, finds = 0, stones = 0, kopjes = 0, rockFlora = 0, baobabs = 0;
        int mopanes = intoThornveld == NONE ? 0 : MopaneGroveStructure.byCommand(level, at, 16 * chunks, intoThornveld); // (first: the ground is worn under them)
        int giants = intoThornveld == NONE ? 0 : ThornveldTrees.byCommand(level, at, 16 * chunks, intoThornveld);
        RaisinBushFeature.Area offTheTrees = (x, z) -> Forest.get(level).near(new BlockPos(x, 0, z), 12).stream()
                .allMatch(t -> Math.hypot(x - t.foot.getX(), z - t.foot.getZ()) >= ThornveldTrees.bare(t.kind));
        boolean bare = full && !DeadForestFeature.woodNear(level, at, 16 * chunks);
        Drylands.Corners driest = Drylands.Corners.all(1);
        for (Step step : Step.values()) { // each over all the land before the next: dust lies over a chunk's edge from its rock
            for (int cx = (at.getX() >> 4) - chunks; cx <= (at.getX() >> 4) + chunks; cx++) {
                for (int cz = (at.getZ() >> 4) - chunks; cz <= (at.getZ() >> 4) + chunks; cz++) {
                    int x0 = cx << 4, z0 = cz << 4;
                    Drylands.Corners into = corners(intoFlats, x0, z0), red = corners(intoThornveld, x0, z0), stony = corners(intoSteppe, x0, z0);
                    switch (step) {
                        case GROUND -> {
                            clearTufts(level, x0, z0);
                            ground += DryGroundFeature.lay(level, x0, z0, level.getSeed(), driest, into, red, stony, true);
                        }
                        case SAUCERS -> saucers += full && DriedPan.byCommand(level, cx, cz, intoFlats) > 0 ? 1 : 0;
                        case TREES -> trees += bare ? DeadForestFeature.byCommand(level, cx, cz,
                                (x, z) -> Math.abs(offRiver(x - at.getX(), z - at.getZ())) < DeadForest.BED ? 0 : intoFlats.at(x, z)) : 0;
                        case OLD_REMAINS -> remains += bare && BonesFeature.byCommand(level, cx, cz, into) ? 1 : 0;
                        case BOULDERS -> {
                            stones += BoulderFeature.stones(level, x0, z0, level.getSeed(), stony, true);
                            boulders += flats && into.at(8, 8) > 0 && BoulderFeature.byCommand(level, cx, cz, into.at(8, 8)) ? 1 : 0;
                        }
                        case DUST -> dust += flats ? DustDriftFeature.lay(level, x0, z0) : 0;
                        case FLORA -> flora += full ? com.antcolonies.savanna.worldgen.FlatsFloraFeature.byCommand(level, cx, cz, into).total() : 0;
                        case GRASS -> plants += grass ? GrassFieldsFeature.lay(level, x0, z0, level.getSeed(), driest, into, red, stony, true) : 0;
                        case THICKETS -> thorns += red.most() > 0 ? ThornThicketFeature.lay(level, RandomSource.create(level.getSeed() ^ ChunkPos.asLong(cx, cz)), level.getSeed(), x0, z0, intoThornveld,
                                offTheTrees, true) : 0;
                        case ROCK_FLORA -> rockFlora += stony.most() > 0 ? SteppeFloraFeature.byCommand(level, cx, cz, stony).total() : 0;
                        case FINDS -> finds += red.most() > 0 ? ThornveldFindsFeature.byCommand(level, cx, cz, intoThornveld, offTheTrees).total() : 0;
                    }
                }
            }
            if (step == Step.GROUND && intoThornveld != NONE) {
                ThornveldTrees.aprons(level, at, 16 * chunks);
            }
            if (step == Step.GROUND && intoSteppe != NONE) {
                kopjes = KopjeStructure.byCommand(level, at, 16 * chunks, intoSteppe); // (with their own ground and trees round them)
                baobabs = com.antcolonies.savanna.worldgen.SteppeBaobabs.byCommand(level, at, 16 * chunks, intoSteppe);
            }
        }
        String said = ground + " blocks of dry ground" + (flats ? ", " + trees + " dead trees, " + saucers + " small dried pans, " + boulders + " boulders, bones or old wood in " + remains
                + " chunks, " + dust + " blocks of piled dust, " + flora + " plants and pan finds" : mopanes + thorns > 0 ? ", " + giants + " big trees, " + mopanes + " mopanes, " + thorns
                + " thorn bushes and flame lilies, " + finds + " melons, devil's claws and truffles" : stones > 0 ? ", " + kopjes + " kopjes with their trees, " + baobabs + " baobabs, " + stones + " loose stones, " + rockFlora + " of its plants and lichens" : "") + " and " + plants
                + " grass tufts laid over " + (2 * chunks + 1) * (2 * chunks + 1) + " chunks.";
        SavannaMod.LOGGER.info("[dry land] {} Round {}", said, at.toShortString());
        source.sendSuccess(() -> Component.literal(said), true);
        return ground + plants;
    }

    /** {@code /antcolonies land cavern [sun_cascade|twin_sinkhole|grotto_deep] [seed]}: places a full shallow Kopje Cavern anchored at surface height. */
    private static int cavern(CommandSourceStack source, KopjeCavernShape.Archetype arch, int seed) {
        ServerLevel level = source.getLevel();
        BlockPos player = BlockPos.containing(source.getPosition());
        int cx = player.getX() + 14;
        int cz = player.getZ();
        int surfY = level.getHeight(Heightmap.Types.OCEAN_FLOOR, cx, cz) - 1;
        BlockPos origin = new BlockPos(cx - KopjeCavernShape.SX / 2, surfY, cz - KopjeCavernShape.SZ / 2);
        KopjeCavernShape shape = KopjeCavernShape.generate(arch, seed);
        KopjeCavernPlacer.put(level, shape, origin, 0, KopjeCavernPlacer.box(origin, 0), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        var sk = shape.skylights.get(0);
        int skX = origin.getX() + (int) Math.round(sk.cx());
        int skZ = origin.getZ() + (int) Math.round(sk.cz());
        String msg = "Placed Kopje Cavern (" + arch.name().toLowerCase(Locale.ROOT) + ", seed " + seed + ", "
                + shape.rooms.size() + " rooms, " + shape.saltPillars.size() + " salt pillars) — skylight at " + skX + ", " + surfY + ", " + skZ;
        source.sendSuccess(() -> Component.literal(msg), true);
        return 1;
    }
}
