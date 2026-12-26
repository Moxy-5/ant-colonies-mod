package com.antcolonies.savanna.registry;

import java.util.stream.Stream;
import java.util.ArrayList;
import java.util.List;

import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.block.plant.WoodlandPlant;
import com.antcolonies.savanna.block.flats.FlatsPlant;
import com.antcolonies.savanna.block.thornveld.CreepingPlant;
import com.antcolonies.savanna.block.plant.WoodlandSeedItem;

import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.entity.vehicle.Boat;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.BoatItem;
import net.minecraft.world.item.HangingSignItem;
import net.minecraft.world.item.SignItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.common.DeferredSpawnEggItem;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/** The savanna's items: its blocks', forage, fungus nodules, the mushrooms and the termites' spawn eggs (the split, step S4). */
public class SavannaItems {
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(SavannaMod.MODID);

    public static final DeferredItem<BlockItem> FORAGE_PILE = ITEMS.registerSimpleBlockItem(SavannaBlocks.FORAGE_PILE);

    public static final DeferredItem<BlockItem> FUNGUS_COMB = ITEMS.registerSimpleBlockItem(SavannaBlocks.FUNGUS_COMB);
    public static final DeferredItem<BlockItem> DEAD_COMB = ITEMS.registerSimpleBlockItem(SavannaBlocks.DEAD_COMB);

    public static final DeferredItem<BlockItem> PREY_PILE = ITEMS.registerSimpleBlockItem(SavannaBlocks.PREY_PILE);
    public static final DeferredItem<BlockItem> TERMITE_REMAINS = ITEMS.registerSimpleBlockItem(SavannaBlocks.TERMITE_REMAINS);
    public static final DeferredItem<BlockItem> TERMITE_MOUND = ITEMS.registerSimpleBlockItem(SavannaBlocks.TERMITE_MOUND);

    public static final DeferredItem<BlockItem> TERMITE_HOLE = ITEMS.registerSimpleBlockItem(SavannaBlocks.TERMITE_HOLE);

    public static final DeferredItem<BlockItem> TERMITE_SPIRE = ITEMS.registerSimpleBlockItem(SavannaBlocks.TERMITE_SPIRE);

    public static final DeferredItem<BlockItem> TERMITE_MOUTH = ITEMS.registerSimpleBlockItem(SavannaBlocks.TERMITE_MOUTH);

    public static final DeferredItem<BlockItem> TERMITE_RAMP = ITEMS.registerSimpleBlockItem(SavannaBlocks.TERMITE_RAMP);

    public static final DeferredItem<BlockItem> TERMITE_TUNNEL = ITEMS.registerSimpleBlockItem(SavannaBlocks.TERMITE_TUNNEL);

    public static final DeferredItem<BlockItem> DRY_GRASS = ITEMS.registerSimpleBlockItem(SavannaBlocks.DRY_GRASS);

    public static final DeferredItem<BlockItem> TALL_DRY_GRASS = ITEMS.registerSimpleBlockItem(SavannaBlocks.TALL_DRY_GRASS);

    public static final DeferredItem<BlockItem> FALLEN_BRANCH = ITEMS.registerSimpleBlockItem(SavannaBlocks.FALLEN_BRANCH);

    public static final DeferredItem<BlockItem> DEAD_WOOD = ITEMS.registerSimpleBlockItem(SavannaBlocks.DEAD_WOOD);

    public static final DeferredItem<BlockItem> MUD_CRUST = ITEMS.registerSimpleBlockItem(SavannaBlocks.MUD_CRUST);

    public static final DeferredItem<BlockItem> SILT = ITEMS.registerSimpleBlockItem(SavannaBlocks.SILT);
    public static final DeferredItem<BlockItem> WET_SILT = ITEMS.registerSimpleBlockItem(SavannaBlocks.WET_SILT);
    public static final DeferredItem<BlockItem> RIVER_MUD = ITEMS.registerSimpleBlockItem(SavannaBlocks.RIVER_MUD);
    /** The honey bees' hives (docs/plans/honey-bees-game.md, stage 1), for putting down by hand in creative. */
    public static final DeferredItem<BlockItem> SAVANNA_ROOTED_DIRT = ITEMS.registerSimpleBlockItem(RootBlocks.ROOTED_DIRT);
    public static final DeferredItem<BlockItem> ROOTED_RED_EARTH = ITEMS.registerSimpleBlockItem(RootBlocks.ROOTED_RED_EARTH);
    public static final DeferredItem<BlockItem> TREE_ROOTS = ITEMS.registerSimpleBlockItem(RootBlocks.TREE_ROOTS);
    public static final DeferredItem<BlockItem> CLEAR_GLASS = ITEMS.registerSimpleBlockItem(CurtainBlocks.CLEAR_GLASS);
    public static final DeferredItem<BlockItem> HANGING_HIVE = ITEMS.registerSimpleBlockItem(HiveBlocks.HANGING_HIVE);
    public static final DeferredItem<BlockItem> ACACIA_CAVITY_HIVE = ITEMS.registerSimpleBlockItem(HiveBlocks.ACACIA_CAVITY_HIVE);
    public static final DeferredItem<BlockItem> BAOBAB_CAVITY_HIVE = ITEMS.registerSimpleBlockItem(HiveBlocks.BAOBAB_CAVITY_HIVE);
    public static final DeferredItem<BlockItem> SAVANNA_MUD = ITEMS.registerSimpleBlockItem(SavannaBlocks.SAVANNA_MUD);
    /** The dry savanna's ground (docs/plans/dry-savanna.md, step 2). */
    public static final DeferredItem<BlockItem> STRAW_TURF = ITEMS.registerSimpleBlockItem(GroundBlocks.STRAW_TURF);
    public static final DeferredItem<BlockItem> STEPPE_TURF = ITEMS.registerSimpleBlockItem(GroundBlocks.STEPPE_TURF);
    public static final DeferredItem<BlockItem> OCHRE_EARTH = ITEMS.registerSimpleBlockItem(GroundBlocks.OCHRE_EARTH);
    public static final DeferredItem<BlockItem> STONY_EARTH = ITEMS.registerSimpleBlockItem(GroundBlocks.STONY_EARTH);
    public static final DeferredItem<BlockItem> RED_EARTH = ITEMS.registerSimpleBlockItem(GroundBlocks.RED_EARTH);
    /** The red thornveld's ground and its pink grass (docs/plans/red-thornveld.md). */
    public static final DeferredItem<BlockItem> RED_EARTH_PEBBLE = ITEMS.registerSimpleBlockItem(GroundBlocks.RED_EARTH_PEBBLE);
    public static final DeferredItem<BlockItem> RED_DUST_EARTH = ITEMS.registerSimpleBlockItem(GroundBlocks.RED_DUST_EARTH);
    public static final DeferredItem<BlockItem> RED_DUST_TRACKS = ITEMS.registerSimpleBlockItem(GroundBlocks.RED_DUST_TRACKS);
    public static final DeferredItem<BlockItem> RED_DUST_DRIFT = ITEMS.registerSimpleBlockItem(GroundBlocks.RED_DUST_DRIFT);
    public static final DeferredItem<BlockItem> ROSE_PLUME_GRASS = ITEMS.registerSimpleBlockItem(SavannaBlocks.ROSE_PLUME_GRASS);
    public static final DeferredItem<BlockItem> TALL_ROSE_PLUME_GRASS = ITEMS.registerSimpleBlockItem(SavannaBlocks.TALL_ROSE_PLUME_GRASS);
    public static final DeferredItem<BlockItem> WINE_GRASS = ITEMS.registerSimpleBlockItem(SavannaBlocks.WINE_GRASS);
    /** The deadwood flats' ground (docs/plans/deadwood-flats.md). */
    public static final DeferredItem<BlockItem> DUST_EARTH = ITEMS.registerSimpleBlockItem(GroundBlocks.DUST_EARTH);
    public static final DeferredItem<BlockItem> HARDPAN_FLAT = ITEMS.registerSimpleBlockItem(GroundBlocks.HARDPAN_FLAT);
    public static final DeferredItem<BlockItem> HARDPAN_CRACKED = ITEMS.registerSimpleBlockItem(GroundBlocks.HARDPAN_CRACKED);
    public static final DeferredItem<BlockItem> PEBBLE_GRIT = ITEMS.registerSimpleBlockItem(GroundBlocks.PEBBLE_GRIT);
    /** The rocky steppe's ground (docs/plans/rocky-steppe.md). */
    public static final DeferredItem<BlockItem> STEPPE_GRIT = ITEMS.registerSimpleBlockItem(GroundBlocks.STEPPE_GRIT);
    public static final DeferredItem<BlockItem> ROCK_POOL = ITEMS.registerSimpleBlockItem(GroundBlocks.ROCK_POOL);
    public static final DeferredItem<BlockItem> BEDROCK_PAVEMENT = ITEMS.registerSimpleBlockItem(GroundBlocks.BEDROCK_PAVEMENT);
    /** The highland's rivers (docs/plans/highland.md, step 3). */
    public static final DeferredItem<BlockItem> WET_GRANITE = ITEMS.registerSimpleBlockItem(GroundBlocks.WET_GRANITE);
    public static final DeferredItem<BlockItem> STEPPE_RIVERBED = ITEMS.registerSimpleBlockItem(GroundBlocks.STEPPE_RIVERBED);
    /** The flats' still dust piles (docs/plans/drylands-wind.md, part 1). */
    public static final DeferredItem<BlockItem> DUST_DRIFT = ITEMS.registerSimpleBlockItem(GroundBlocks.DUST_DRIFT);
    /** Its dried pans' clay, plain and with prints, and its bones (step 3). */
    public static final DeferredItem<BlockItem> ALKALI_PAN_CLAY = ITEMS.registerSimpleBlockItem(GroundBlocks.ALKALI_PAN_CLAY);
    public static final DeferredItem<BlockItem> ALKALI_PAN_TRACKS_HOOF = ITEMS.registerSimpleBlockItem(GroundBlocks.ALKALI_PAN_TRACKS_HOOF);
    public static final DeferredItem<BlockItem> ALKALI_PAN_TRACKS_PAW = ITEMS.registerSimpleBlockItem(GroundBlocks.ALKALI_PAN_TRACKS_PAW);
    public static final DeferredItem<BlockItem> BUFFALO_SKULL = ITEMS.registerSimpleBlockItem(BoneBlocks.BUFFALO_SKULL);
    public static final DeferredItem<BlockItem> BUFFALO_RIBCAGE = ITEMS.registerSimpleBlockItem(BoneBlocks.BUFFALO_RIBCAGE);
    public static final DeferredItem<BlockItem> SAVANNA_BONES_SCATTER = ITEMS.registerSimpleBlockItem(BoneBlocks.SAVANNA_BONES_SCATTER);
    /** The dry savanna's stone (docs/plans/dry-savanna.md, "The boulders"); a boulder's own pieces have no item. */
    public static final DeferredItem<BlockItem> SAVANNA_STONE = ITEMS.registerSimpleBlockItem(StoneBlocks.SAVANNA_STONE);
    public static final DeferredItem<BlockItem> SAVANNA_STONE_SLAB = ITEMS.registerSimpleBlockItem(StoneBlocks.SAVANNA_STONE_SLAB);
    public static final DeferredItem<BlockItem> SAVANNA_COBBLES = ITEMS.registerSimpleBlockItem(StoneBlocks.SAVANNA_COBBLES);
    /** The dead leadwoods of the deadwood flats (docs/plans/deadwood-flats.md, step 2); a tree's own cubes have no item. */
    public static final DeferredItem<BlockItem> LEADWOOD_DEAD_WOOD = ITEMS.registerSimpleBlockItem(LeadwoodBlocks.DEAD_WOOD);
    public static final DeferredItem<BlockItem> LEADWOOD_DEAD_STUMP = ITEMS.registerSimpleBlockItem(LeadwoodBlocks.DEAD_STUMP);
    public static final DeferredItem<BlockItem> LEADWOOD_BARK_CURLS = ITEMS.registerSimpleBlockItem(LeadwoodBlocks.BARK_CURLS);
    public static final DeferredItem<BlockItem> LEADWOOD_BROKEN_BOUGH = ITEMS.registerSimpleBlockItem(LeadwoodBlocks.BROKEN_BOUGH);
    public static final DeferredItem<BlockItem> SILVER_HOLLOW_LOG = ITEMS.registerSimpleBlockItem(LeadwoodBlocks.HOLLOW_LOG);
    /*
     * The deadwood flats' plants and pan finds (Neon's docs/handoff/deadwood_flats_flora_and_logs.md). A plant's own block item
     * sets it down grown (the creative list's); its seed, or the samphire's sprig, plants a sprout.
     */
    public static final DeferredItem<BlockItem> CARRION_STARFISH = ITEMS.registerSimpleBlockItem(FlatsFloraBlocks.of(FlatsPlant.CARRION_STARFISH));
    public static final DeferredItem<BlockItem> ALKALI_SAMPHIRE = ITEMS.registerSimpleBlockItem(FlatsFloraBlocks.of(FlatsPlant.ALKALI_SAMPHIRE));
    public static final DeferredItem<BlockItem> BALLOON_MILKWEED = ITEMS.registerSimpleBlockItem(FlatsFloraBlocks.of(FlatsPlant.BALLOON_MILKWEED));
    public static final DeferredItem<Item> CARRION_STARFISH_SEEDS = flatsSeed("carrion_starfish_seeds", FlatsPlant.CARRION_STARFISH);
    public static final DeferredItem<Item> ALKALI_SAMPHIRE_SPRIG = flatsSeed("alkali_samphire_sprig", FlatsPlant.ALKALI_SAMPHIRE);
    public static final DeferredItem<Item> BALLOON_MILKWEED_SEEDS = flatsSeed("balloon_milkweed_seeds", FlatsPlant.BALLOON_MILKWEED);
    public static final DeferredItem<Item> MILKWEED_SILK = ITEMS.registerSimpleItem("milkweed_silk");
    public static final DeferredItem<BlockItem> ALKALI_SALT_LICK = ITEMS.registerSimpleBlockItem(FlatsFloraBlocks.ALKALI_SALT_LICK);
    public static final DeferredItem<Item> PAN_SALT_CHUNK = ITEMS.registerSimpleItem("pan_salt_chunk");
    public static final DeferredItem<BlockItem> MUD_CRUST_PLATES = ITEMS.registerSimpleBlockItem(FlatsFloraBlocks.MUD_CRUST_PLATES);
    public static final DeferredItem<BlockItem> DESERT_ROSE = ITEMS.registerSimpleBlockItem(FlatsFloraBlocks.DESERT_ROSE);
    public static final DeferredItem<Item> DESERT_ROSE_CRYSTAL = ITEMS.registerSimpleItem("desert_rose_crystal");

    /*
     * The red thornveld's small finds (docs/plans/red-thornveld.md, step 4; foods my picks): the tsamma melon is cut into slices as the
     * horned melon, a slice into its seed; the devil's claw's pod holds two seeds; a truffle is eaten raw, roasted (the best of the three),
     * or sliced, two from one, each eaten fast.
     */
    public static final DeferredItem<Item> TSAMMA_MELON = ITEMS.registerSimpleItem("tsamma_melon");
    public static final DeferredItem<Item> TSAMMA_MELON_SLICE = food("tsamma_melon_slice", new FoodProperties.Builder().nutrition(2).saturationModifier(0.3F).fast());
    public static final DeferredItem<Item> TSAMMA_MELON_SEEDS = creeperSeed("tsamma_melon_seeds", CreepingPlant.TSAMMA_MELON);
    public static final DeferredItem<Item> DEVILS_CLAW_POD = ITEMS.registerSimpleItem("devils_claw_pod");
    public static final DeferredItem<Item> DEVILS_CLAW_SEEDS = creeperSeed("devils_claw_seeds", CreepingPlant.DEVILS_CLAW);
    public static final DeferredItem<Item> KALAHARI_TRUFFLE = food("kalahari_truffle", new FoodProperties.Builder().nutrition(3).saturationModifier(0.3F));
    public static final DeferredItem<Item> ROASTED_KALAHARI_TRUFFLE = food("roasted_kalahari_truffle", new FoodProperties.Builder().nutrition(7).saturationModifier(0.8F));
    public static final DeferredItem<Item> SLICED_KALAHARI_TRUFFLE = food("sliced_kalahari_truffle", new FoodProperties.Builder().nutrition(2).saturationModifier(0.6F).fast());

    /*
     * The rocky steppe's plants (docs/plans/rocky-steppe.md, step 3). An aloe and a sansevieria set down are grown; the bush and the lily's
     * bulb asleep till it rains.
     */
    public static final DeferredItem<BlockItem> SAVANNA_ALOE = ITEMS.registerSimpleBlockItem(FlatsFloraBlocks.of(FlatsPlant.SAVANNA_ALOE));
    public static final DeferredItem<BlockItem> SANSEVIERIA = ITEMS.registerSimpleBlockItem(FlatsFloraBlocks.of(FlatsPlant.SANSEVIERIA));
    public static final DeferredItem<BlockItem> RESURRECTION_BUSH = ITEMS.registerSimpleBlockItem(SteppeFloraBlocks.RESURRECTION_BUSH);
    public static final DeferredItem<Item> KOPJE_RAIN_LILY_BULB = ITEMS.registerItem("kopje_rain_lily_bulb",
            p -> new net.minecraft.world.item.ItemNameBlockItem(SteppeFloraBlocks.RAIN_LILY.get(), p));
    public static final DeferredItem<BlockItem> KOPJE_BERRY_SHRUB = ITEMS.registerSimpleBlockItem(SteppeFloraBlocks.BERRY_SHRUB);
    public static final DeferredItem<Item> KOPJE_BERRY = food("kopje_berry", new FoodProperties.Builder().nutrition(2).saturationModifier(0.3F).fast());
    public static final DeferredItem<BlockItem> SILVER_BUSHMAN_GRASS = ITEMS.registerSimpleBlockItem(SteppeFloraBlocks.SILVER_BUSHMAN_GRASS);
    public static final DeferredItem<BlockItem> GRANITE_LICHEN = ITEMS.registerSimpleBlockItem(SteppeFloraBlocks.GRANITE_LICHEN);

    private static DeferredItem<Item> food(String name, FoodProperties.Builder food) {
        return ITEMS.registerSimpleItem(name, new Item.Properties().food(food.build()));
    }

    private static DeferredItem<Item> creeperSeed(String name, CreepingPlant plant) {
        return ITEMS.registerItem(name, p -> new net.minecraft.world.item.ItemNameBlockItem(ThornveldFindBlocks.of(plant).get(), p));
    }

    private static DeferredItem<Item> flatsSeed(String name, FlatsPlant plant) {
        return ITEMS.registerItem(name, p -> new net.minecraft.world.item.ItemNameBlockItem(FlatsFloraBlocks.of(plant).get(), p));
    }

    /** The shepherd's tree of the gold grass plains (docs/plans/dry-savanna.md, "The shepherd's tree"); a tree's own cubes have no item. */
    public static final DeferredItem<BlockItem> SHEPHERDS_TREE_SEEDLING = ITEMS.registerSimpleBlockItem(ShepherdBlocks.SEEDLING);
    public static final DeferredItem<BlockItem> SHEPHERDS_TREE_LOG = ITEMS.registerSimpleBlockItem(ShepherdBlocks.LOG);
    public static final DeferredItem<BlockItem> SHEPHERDS_TREE_DEAD_WOOD = ITEMS.registerSimpleBlockItem(ShepherdBlocks.DEAD_WOOD);
    public static final DeferredItem<BlockItem> SHEPHERDS_TREE_PLANKS = ITEMS.registerSimpleBlockItem(ShepherdBlocks.PLANKS);
    public static final DeferredItem<BlockItem> SHEPHERDS_TREE_LEAVES = ITEMS.registerSimpleBlockItem(ShepherdBlocks.LEAVES);
    public static final DeferredItem<BlockItem> SHEPHERDS_TREE_FALLEN_BRANCH = ITEMS.registerSimpleBlockItem(ShepherdBlocks.FALLEN_BRANCH);
    /** The rocky steppe's two trees (docs/plans/rocky-steppe.md, step 4), and the rock fig's little figs. */
    public static final DeferredItem<BlockItem> CORKWOOD_SEEDLING = ITEMS.registerSimpleBlockItem(SteppeTreeBlocks.CORKWOOD.seedling());
    public static final DeferredItem<BlockItem> CORKWOOD_LOG = ITEMS.registerSimpleBlockItem(SteppeTreeBlocks.CORKWOOD.log());
    public static final DeferredItem<BlockItem> CORKWOOD_DEAD_WOOD = ITEMS.registerSimpleBlockItem(SteppeTreeBlocks.CORKWOOD.deadWood());
    public static final DeferredItem<BlockItem> CORKWOOD_PLANKS = ITEMS.registerSimpleBlockItem(SteppeTreeBlocks.CORKWOOD.planks());
    public static final DeferredItem<BlockItem> CORKWOOD_LEAVES = ITEMS.registerSimpleBlockItem(SteppeTreeBlocks.CORKWOOD.leaves());
    public static final DeferredItem<BlockItem> CORKWOOD_FALLEN_BRANCH = ITEMS.registerSimpleBlockItem(SteppeTreeBlocks.CORKWOOD.fallenBranch());
    public static final DeferredItem<BlockItem> ROCK_FIG_SEEDLING = ITEMS.registerSimpleBlockItem(SteppeTreeBlocks.ROCK_FIG.seedling());
    public static final DeferredItem<BlockItem> ROCK_FIG_LOG = ITEMS.registerSimpleBlockItem(SteppeTreeBlocks.ROCK_FIG.log());
    public static final DeferredItem<BlockItem> ROCK_FIG_DEAD_WOOD = ITEMS.registerSimpleBlockItem(SteppeTreeBlocks.ROCK_FIG.deadWood());
    public static final DeferredItem<BlockItem> ROCK_FIG_PLANKS = ITEMS.registerSimpleBlockItem(SteppeTreeBlocks.ROCK_FIG.planks());
    public static final DeferredItem<BlockItem> ROCK_FIG_LEAVES = ITEMS.registerSimpleBlockItem(SteppeTreeBlocks.ROCK_FIG.leaves());
    public static final DeferredItem<BlockItem> ROCK_FIG_FALLEN_BRANCH = ITEMS.registerSimpleBlockItem(SteppeTreeBlocks.ROCK_FIG.fallenBranch());
    public static final DeferredItem<Item> ROCK_FIG_FRUIT = food("rock_fig_fruit", new FoodProperties.Builder().nutrition(3).saturationModifier(0.4F).fast());
    /** The highland rivers' five trees (docs/plans/highland.md, step 5): each its seedling, log, dead wood, planks, leaves and branch; and the waterberry's berries. */
    public static final List<DeferredItem<BlockItem>> RIVER_TREES = RiverTreeBlocks.ALL.stream().flatMap(k -> Stream.of(k.seedling(), k.log(), k.deadWood(), k.planks(), k.leaves(), k.fallenBranch()))
            .map(block -> ITEMS.registerSimpleBlockItem(block)).toList();
    public static final DeferredItem<Item> WATERBERRY = food("waterberry", new FoodProperties.Builder().nutrition(2).saturationModifier(0.3F).fast());
    /** The kopjes' shelters (docs/plans/rocky-steppe.md, step 5): the grotto's kit, the rock paintings and the gong. */
    public static final DeferredItem<BlockItem> KOPJE_ROCK_ART = ITEMS.registerSimpleBlockItem(KopjeBlocks.ROCK_ART);
    public static final DeferredItem<BlockItem> KOPJE_ROCK_GONG = ITEMS.registerSimpleBlockItem(KopjeBlocks.ROCK_GONG);
    public static final DeferredItem<BlockItem> ROCK_FIG_CAVE_ROOT = ITEMS.registerSimpleBlockItem(KopjeBlocks.CAVE_ROOT);
    public static final DeferredItem<BlockItem> GROTTO_FERN = ITEMS.registerSimpleBlockItem(KopjeBlocks.GROTTO_FERN);
    public static final DeferredItem<BlockItem> GROTTO_MOSS = ITEMS.registerSimpleBlockItem(KopjeBlocks.GROTTO_MOSS);
    public static final DeferredItem<BlockItem> KOPJE_SALT_VEIN = ITEMS.registerSimpleBlockItem(KopjeBlocks.SALT_VEIN);
    public static final DeferredItem<Item> KOPJE_MINERAL_SALT = ITEMS.registerSimpleItem("kopje_mineral_salt");
    /** Shallow Kopje Caverns signature blocks (docs/plans/rocky-steppe.md, step 7). */
    public static final DeferredItem<BlockItem> TRAVERTINE_RIMSTONE = ITEMS.registerSimpleBlockItem(KopjeBlocks.TRAVERTINE_RIMSTONE);
    public static final DeferredItem<BlockItem> TRAVERTINE_RIMSTONE_SLAB = ITEMS.registerSimpleBlockItem(KopjeBlocks.TRAVERTINE_RIMSTONE_SLAB);
    public static final DeferredItem<BlockItem> WET_TRAVERTINE = ITEMS.registerSimpleBlockItem(KopjeBlocks.WET_TRAVERTINE);
    public static final DeferredItem<BlockItem> KOPJE_SALT_PILLAR = ITEMS.registerSimpleBlockItem(KopjeBlocks.SALT_PILLAR);
    public static final DeferredItem<BlockItem> KOPJE_SALT_CRUST = ITEMS.registerSimpleBlockItem(KopjeBlocks.SALT_CRUST);
    public static final DeferredItem<BlockItem> CAVE_SEEP_CURTAIN = ITEMS.registerSimpleBlockItem(KopjeBlocks.CAVE_SEEP_CURTAIN);
    public static final DeferredItem<BlockItem> SEEP_CRESS = ITEMS.registerSimpleBlockItem(KopjeBlocks.SEEP_CRESS);
    /** The mopane of the red thornveld and what lies under it and grows on it (docs/plans/red-thornveld.md, step 2). */
    public static final DeferredItem<BlockItem> MOPANE_SEEDLING = ITEMS.registerSimpleBlockItem(MopaneBlocks.SEEDLING);
    public static final DeferredItem<BlockItem> MOPANE_LOG = ITEMS.registerSimpleBlockItem(MopaneBlocks.LOG);
    public static final DeferredItem<BlockItem> MOPANE_WOOD = ITEMS.registerSimpleBlockItem(MopaneBlocks.WOOD);
    public static final DeferredItem<BlockItem> MOPANE_LOG_RUBBED = ITEMS.registerSimpleBlockItem(MopaneBlocks.LOG_RUBBED);
    public static final DeferredItem<BlockItem> MOPANE_DEAD_WOOD = ITEMS.registerSimpleBlockItem(MopaneBlocks.DEAD_WOOD);
    public static final DeferredItem<BlockItem> MOPANE_PLANKS = ITEMS.registerSimpleBlockItem(MopaneBlocks.PLANKS);
    public static final DeferredItem<BlockItem> MOPANE_LEAVES = ITEMS.registerSimpleBlockItem(MopaneBlocks.LEAVES);
    public static final DeferredItem<BlockItem> MOPANE_FALLEN_BRANCH = ITEMS.registerSimpleBlockItem(MopaneBlocks.FALLEN_BRANCH);
    public static final DeferredItem<BlockItem> MOPANE_LEAF_LITTER = ITEMS.registerSimpleBlockItem(MopaneBlocks.LEAF_LITTER);
    public static final DeferredItem<BlockItem> THORNVELD_TWIGS = ITEMS.registerSimpleBlockItem(MopaneBlocks.TWIGS);
    public static final DeferredItem<BlockItem> MATCHSTICK_MISTLETOE = ITEMS.registerSimpleBlockItem(MopaneBlocks.MISTLETOE);
    public static final DeferredItem<BlockItem> ALGAE = ITEMS.registerSimpleBlockItem(SavannaBlocks.ALGAE);
    public static final DeferredItem<BlockItem> REEDS = ITEMS.registerSimpleBlockItem(SavannaBlocks.REEDS);
    /** Placed on water like a lily pad. */
    public static final DeferredItem<BlockItem> HIPPO_GRASS = ITEMS.<BlockItem>register("hippo_grass",
            () -> new net.minecraft.world.item.PlaceOnWaterBlockItem(SavannaBlocks.HIPPO_GRASS.get(), new Item.Properties()));
    public static final DeferredItem<BlockItem> HIPPO_GRASS_CLUMP = ITEMS.registerSimpleBlockItem(SavannaBlocks.HIPPO_GRASS_CLUMP);
    public static final DeferredItem<BlockItem> SCRAPS = ITEMS.registerSimpleBlockItem(SavannaBlocks.SCRAPS);
    public static final DeferredItem<BlockItem> CROC_DROPPINGS = ITEMS.registerSimpleBlockItem(SavannaBlocks.CROC_DROPPINGS);
    public static final DeferredItem<BlockItem> CRAB_SHELL = ITEMS.registerSimpleBlockItem(SavannaBlocks.CRAB_SHELL);
    public static final DeferredItem<BlockItem> TILAPIA_NEST = ITEMS.registerSimpleBlockItem(SavannaBlocks.TILAPIA_NEST);
    public static final DeferredItem<BlockItem> SNAIL_EGGS = ITEMS.registerSimpleBlockItem(SavannaBlocks.SNAIL_EGGS);
    public static final DeferredItem<BlockItem> CATFISH_EGGS = ITEMS.registerSimpleBlockItem(SavannaBlocks.CATFISH_EGGS);
    public static final DeferredItem<BlockItem> FROG_EGGS = ITEMS.registerSimpleBlockItem(SavannaBlocks.FROG_EGGS);
    public static final DeferredItem<BlockItem> CROCODILE_NEST = ITEMS.registerSimpleBlockItem(SavannaBlocks.CROCODILE_NEST);
    public static final DeferredItem<BlockItem> EAGLE_EYRIE = ITEMS.registerSimpleBlockItem(SavannaBlocks.EAGLE_EYRIE);
    public static final DeferredItem<BlockItem> EAGLE_EGG = ITEMS.registerSimpleBlockItem(SavannaBlocks.EAGLE_EGG);
    public static final DeferredItem<BlockItem> EAGLE_STICK = ITEMS.registerSimpleBlockItem(SavannaBlocks.EAGLE_STICK);
    /** River sand in its three tones (dry, wet, rippled, crocodile slide each) and river pebbles (sand banks, 2026-11-16). */
    public static final java.util.List<DeferredItem<BlockItem>> RIVER_SAND = java.util.stream.Stream.of(
                    SavannaBlocks.RED_SAND, SavannaBlocks.GOLDEN_SAND, SavannaBlocks.PALE_SAND)
            .flatMap(tone -> tone.all().stream()).map(b -> ITEMS.registerSimpleBlockItem(b)).toList();
    public static final DeferredItem<BlockItem> RIVER_PEBBLES = ITEMS.registerSimpleBlockItem(SavannaBlocks.RIVER_PEBBLES);

    /**
     * A piece of forage: dead plant material a termite cut off a plant (dry grass, a dead bush, dying leaves, a hay
     * bale). What termites carry home to their food store, and what a broken forage pile drops.
     */
    public static final DeferredItem<Item> FORAGE = ITEMS.registerSimpleItem("forage");

    /** A stung, paralysed termite, a piece of the Matabele prey pile (M8 step 1e): what a nurse carries to the queen or a larva. */
    public static final DeferredItem<Item> PARALYSED_TERMITE = ITEMS.registerSimpleItem("paralysed_termite");

    /**
     * A fungus nodule: a small white ball of fungus that grows on the termites' fungus comb. What the nurses feed the
     * termite queen and the nymphs, and what a broken comb with nodules drops.
     */
    public static final DeferredItem<Item> FUNGUS_NODULE = ITEMS.registerSimpleItem("fungus_nodule");

    /**
     * A Termitomyces mushroom, picked round a termite mound after rain: a little food raw (1 drumstick, my pick), a good
     * meal cooked. Not a block item: it is never planted (the mushrooms only come from the termites' gardens).
     */
    public static final DeferredItem<Item> TERMITOMYCES = ITEMS.registerSimpleItem("termitomyces",
            new Item.Properties().food(new FoodProperties.Builder().nutrition(2).saturationModifier(0.3F).build()));

    /** A cooked Termitomyces (furnace, smoker or campfire): 3 drumsticks, about as good as cooked fish (my pick). */
    public static final DeferredItem<Item> COOKED_TERMITOMYCES = ITEMS.registerSimpleItem("cooked_termitomyces",
            new Item.Properties().food(new FoodProperties.Builder().nutrition(6).saturationModifier(0.6F).build()));
    /*
     * The floodplain trees' fruit (steps 4b and 6b, 2026-11-14, my picks). A ripe sycamore fig: small and soft, a little
     * food eaten fast. A ripe doum nut: a hard fruit with a sweet gingerbread-tasting fibrous rind round a stone, more
     * food, chewed slowly. The green ones fall from an unripe bunch broken off: not food.
     */
    public static final DeferredItem<Item> FIG = ITEMS.registerSimpleItem("fig",
            new Item.Properties().food(new FoodProperties.Builder().nutrition(2).saturationModifier(0.3F).fast().build()));
    public static final DeferredItem<Item> GREEN_FIG = ITEMS.registerSimpleItem("green_fig");
    /*
     * The raisin bush's fruit (docs/plans/raisin-bush.md, step 2, my picks): its ripe berries, small and sweet, eaten fast
     * like sweet berries, and planted like them (a sprout on soil, review R21-64); its raisins (the berries dried on the
     * bush), a little more food and more filling.
     */
    public static final DeferredItem<Item> RAISIN_BERRIES = ITEMS.registerItem("raisin_berries",
            p -> new net.minecraft.world.item.ItemNameBlockItem(RaisinBushBlocks.RAISIN_BUSH_SPROUT.get(), p), new Item.Properties().food(new FoodProperties.Builder().nutrition(2).saturationModifier(0.3F).fast().build()));
    public static final DeferredItem<Item> RAISINS = ITEMS.registerSimpleItem("raisins",
            new Item.Properties().food(new FoodProperties.Builder().nutrition(3).saturationModifier(0.5F).fast().build()));
    /*
     * The savanna lilies' planting items (docs/plans/lilies-and-moth.md, step 2): the river lily's corm (broken from a
     * grown one) plants a young one by water; the impala lily's seed plants a seedling on dry ground. Not food: both
     * plants are poisonous.
     */
    public static final DeferredItem<Item> RIVER_LILY_CORM = ITEMS.registerItem("river_lily_corm",
            p -> new com.antcolonies.savanna.block.lily.LilyPlantItem(true, p));
    public static final DeferredItem<Item> IMPALA_LILY_SEED = ITEMS.registerItem("impala_lily_seed",
            p -> new com.antcolonies.savanna.block.lily.LilyPlantItem(false, p));
    /*
     * Neon's woodland plants (docs/plans/woodland-color.md, step 2, my picks): the natal plum's plums, small and sweet,
     * eaten fast as the raisin berries; the kei apple's tart golden fruit, a little more; the sodom apple's yellow apples,
     * poisonous (a little food and a few seconds of poison). Each plant's seed or rhizome plants its sprout.
     */
    public static final DeferredItem<Item> NATAL_PLUM = ITEMS.registerSimpleItem("natal_plum",
            new Item.Properties().food(new FoodProperties.Builder().nutrition(2).saturationModifier(0.3F).fast().build()));
    public static final DeferredItem<Item> KEI_APPLE = ITEMS.registerSimpleItem("kei_apple",
            new Item.Properties().food(new FoodProperties.Builder().nutrition(3).saturationModifier(0.4F).build()));
    public static final DeferredItem<Item> SODOM_APPLE = ITEMS.registerSimpleItem("sodom_apple",
            new Item.Properties().food(new FoodProperties.Builder().nutrition(1).saturationModifier(0.1F)
                    .effect(() -> new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.POISON, 100, 0), 1.0F)
                    .build()));
    public static final DeferredItem<Item> SODOM_APPLE_SEEDS = woodlandSeed("sodom_apple_seeds", WoodlandPlant.SODOM_APPLE);
    public static final DeferredItem<Item> LIONS_EAR_SEEDS = woodlandSeed("lions_ear_seeds", WoodlandPlant.LIONS_EAR);
    public static final DeferredItem<Item> SUN_DAISY_SEEDS = woodlandSeed("sun_daisy_seeds", WoodlandPlant.SUN_DAISY);
    public static final DeferredItem<Item> AFRICAN_LILY_RHIZOME = woodlandSeed("african_lily_rhizome", WoodlandPlant.AFRICAN_LILY);
    public static final DeferredItem<Item> WOODLAND_BUSH_SEEDS = woodlandSeed("woodland_bush_seeds", WoodlandPlant.WOODLAND_BUSH);
    public static final DeferredItem<Item> NATAL_PLUM_SEEDS = woodlandSeed("natal_plum_seeds", WoodlandPlant.NATAL_PLUM);
    public static final DeferredItem<Item> KEI_APPLE_SEEDS = woodlandSeed("kei_apple_seeds", WoodlandPlant.KEI_APPLE);
    public static final DeferredItem<Item> POPCORN_CASSIA_SEEDS = woodlandSeed("popcorn_cassia_seeds", WoodlandPlant.POPCORN_CASSIA);
    /** The red thornveld's (docs/plans/red-thornveld.md, step 3). */
    public static final DeferredItem<Item> BLACK_THORN_SEEDS = woodlandSeed("black_thorn_seeds", WoodlandPlant.BLACK_THORN);
    public static final DeferredItem<Item> SICKLE_BUSH_SEEDS = woodlandSeed("sickle_bush_seeds", WoodlandPlant.SICKLE_BUSH);
    public static final DeferredItem<Item> FLAME_LILY_TUBER = woodlandSeed("flame_lily_tuber", WoodlandPlant.FLAME_LILY);

    /*
     * The two odd ones (docs/plans/woodland-color.md, step 4, my picks): the lotus's rhizome put on still water as a lily
     * pad; the horned melon not eaten whole (spiky rind) but cut into slices (crafting), each a little food eaten fast,
     * a slice into its seeds, as Minecraft's melon.
     */
    public static final DeferredItem<Item> BLUE_NILE_LOTUS_RHIZOME = ITEMS.registerItem("blue_nile_lotus_rhizome",
            p -> new net.minecraft.world.item.PlaceOnWaterBlockItem(WoodlandPlantBlocks.LOTUS.get(), p));
    public static final DeferredItem<Item> HORNED_MELON = ITEMS.registerSimpleItem("horned_melon");
    public static final DeferredItem<Item> HORNED_MELON_SLICE = ITEMS.registerSimpleItem("horned_melon_slice",
            new Item.Properties().food(new FoodProperties.Builder().nutrition(2).saturationModifier(0.3F).fast().build()));
    public static final DeferredItem<Item> HORNED_MELON_SEEDS = ITEMS.registerItem("horned_melon_seeds",
            p -> new WoodlandSeedItem(WoodlandPlantBlocks.MELON, p));

    private static DeferredItem<Item> woodlandSeed(String name, WoodlandPlant plant) {
        return ITEMS.registerItem(name, p -> new WoodlandSeedItem(() -> WoodlandPlantBlocks.of(plant).grown().get(), p));
    }

    public static final DeferredItem<Item> DOUM_NUT = ITEMS.registerSimpleItem("doum_nut",
            new Item.Properties().food(new FoodProperties(4, 2.4F, false, 2.4F, java.util.Optional.empty(), java.util.List.of())));
    public static final DeferredItem<Item> GREEN_DOUM_NUT = ITEMS.registerSimpleItem("green_doum_nut");

    // Slate grey and dusty umber (the African savanna elephant).
    public static final DeferredItem<DeferredSpawnEggItem> AFRICAN_ELEPHANT_SPAWN_EGG =
            ITEMS.register("african_elephant_spawn_egg",
                    () -> new DeferredSpawnEggItem(SavannaEntities.AFRICAN_ELEPHANT, 0x77706A, 0x4E443C, new Item.Properties()));

    /*
     * The Nile tilapia (M9 river life, 2026-11-14, my picks): raw a little food like a cod, cooked a good meal; a bucket
     * carries a living fish (its age, sex, look and size kept).
     */
    public static final DeferredItem<Item> TILAPIA = ITEMS.registerSimpleItem("tilapia",
            new Item.Properties().food(new FoodProperties.Builder().nutrition(2).saturationModifier(0.1F).build()));
    public static final DeferredItem<Item> COOKED_TILAPIA = ITEMS.registerSimpleItem("cooked_tilapia",
            new Item.Properties().food(new FoodProperties.Builder().nutrition(5).saturationModifier(0.6F).build()));
    public static final DeferredItem<Item> TILAPIA_BUCKET = ITEMS.register("tilapia_bucket",
            () -> new net.minecraft.world.item.MobBucketItem(SavannaEntities.TILAPIA.get(), net.minecraft.world.level.material.Fluids.WATER,
                    net.minecraft.sounds.SoundEvents.BUCKET_EMPTY_FISH, new Item.Properties().stacksTo(1)
                            .component(net.minecraft.core.component.DataComponents.BUCKET_ENTITY_DATA, net.minecraft.world.item.component.CustomData.EMPTY)));
    /* The river catfish (M9 river life, 2026-11-14, my picks): a bigger meal than the tilapia; no bucket (too big). */
    public static final DeferredItem<Item> CATFISH = ITEMS.registerSimpleItem("catfish",
            new Item.Properties().food(new FoodProperties.Builder().nutrition(3).saturationModifier(0.2F).build()));
    public static final DeferredItem<Item> COOKED_CATFISH = ITEMS.registerSimpleItem("cooked_catfish",
            new Item.Properties().food(new FoodProperties.Builder().nutrition(7).saturationModifier(0.7F).build()));
    // Grey-brown with a cream belly (look A), my pick.
    public static final DeferredItem<DeferredSpawnEggItem> CATFISH_SPAWN_EGG =
            ITEMS.register("catfish_spawn_egg",
                    () -> new DeferredSpawnEggItem(SavannaEntities.CATFISH, 0x423C34, 0xE2D6BA, new Item.Properties()));
    // Dark olive with tan spots (the crocodile's back and side stripe), my pick.
    // Charcoal with yellow spots (the monitor's back and spot rows), my pick.
    public static final DeferredItem<DeferredSpawnEggItem> MONITOR_SPAWN_EGG =
            ITEMS.register("monitor_spawn_egg",
                    () -> new DeferredSpawnEggItem(SavannaEntities.MONITOR, 0x34332B, 0xD6B03A, new Item.Properties()));
    // Warm chocolate brown with a cream bib (the otter's coat and its pale throat), my pick.
    // Grizzled grey-brown with a white belly (the scrub hare's coat), my pick.
    public static final DeferredItem<DeferredSpawnEggItem> SCRUB_HARE_SPAWN_EGG =
            ITEMS.register("scrub_hare_spawn_egg",
                    () -> new DeferredSpawnEggItem(SavannaEntities.SCRUB_HARE, 0x8A7A66, 0xEDE6D8, new Item.Properties()));
    // Warm olive-khaki with espresso saddles (Neon's savanna adult look), my pick.
    public static final DeferredItem<DeferredSpawnEggItem> ROCK_PYTHON_SPAWN_EGG =
            ITEMS.register("african_rock_python_spawn_egg",
                    () -> new DeferredSpawnEggItem(SavannaEntities.ROCK_PYTHON, 0x8C8250, 0x3B2A1A, new Item.Properties()));
    // Slate grey with a tawny mane (the warthog's bare hide and its long mane), my pick.
    public static final DeferredItem<DeferredSpawnEggItem> WARTHOG_SPAWN_EGG =
            ITEMS.register("warthog_spawn_egg",
                    () -> new DeferredSpawnEggItem(SavannaEntities.WARTHOG, 0x5E5650, 0xB08A5A, new Item.Properties()));
    // Chocolate brown with gold (the leopard tortoise's mosaic shell), my pick.
    public static final DeferredItem<DeferredSpawnEggItem> LEOPARD_TORTOISE_SPAWN_EGG =
            ITEMS.register("leopard_tortoise_spawn_egg",
                    () -> new DeferredSpawnEggItem(SavannaEntities.LEOPARD_TORTOISE, 0x4A3220, 0xD8A548, new Item.Properties()));
    // Black with silver (the honey badger's coat and its pale back), my pick.
    public static final DeferredItem<DeferredSpawnEggItem> HONEY_BADGER_SPAWN_EGG =
            ITEMS.register("honey_badger_spawn_egg",
                    () -> new DeferredSpawnEggItem(SavannaEntities.HONEY_BADGER, 0x1C1918, 0xD9D5CC, new Item.Properties()));
    // Red-brown with cream (the impala's saddle and its pale belly), my pick.
    public static final DeferredItem<DeferredSpawnEggItem> IMPALA_SPAWN_EGG =
            ITEMS.register("impala_spawn_egg",
                    () -> new DeferredSpawnEggItem(SavannaEntities.IMPALA, 0xA65A2A, 0xF1E4C8, new Item.Properties()));
    // Warm fawn-tan with jet-black facial mask and flank stripe (the gemsbok).
    public static final DeferredItem<DeferredSpawnEggItem> GEMSBOK_SPAWN_EGG =
            ITEMS.register("gemsbok_spawn_egg",
                    () -> new DeferredSpawnEggItem(SavannaEntities.GEMSBOK, 0xB89B7A, 0x1E1B18, new Item.Properties()));
    // Gold with black spots (the cheetah).
    public static final DeferredItem<DeferredSpawnEggItem> CHEETAH_SPAWN_EGG =
            ITEMS.register("cheetah_spawn_egg",
                    () -> new DeferredSpawnEggItem(SavannaEntities.CHEETAH, 0xE0A94F, 0x1C1712, new Item.Properties()));
    // Dark brown wings with the crimson bare head (the vulture).
    public static final DeferredItem<DeferredSpawnEggItem> VULTURE_SPAWN_EGG =
            ITEMS.register("vulture_spawn_egg",
                    () -> new DeferredSpawnEggItem(SavannaEntities.VULTURE, 0x3A281C, 0x8E3532, new Item.Properties()));
    // Sandy ochre with dark brown spots (the spotted hyena).
    public static final DeferredItem<DeferredSpawnEggItem> SPOTTED_HYENA_SPAWN_EGG =
            ITEMS.register("spotted_hyena_spawn_egg",
                    () -> new DeferredSpawnEggItem(SavannaEntities.SPOTTED_HYENA, 0xC49A5E, 0x2B211A, new Item.Properties()));
    // Near-black velvet with rust-orange (the King Baboon spider's legs and body), my pick.
    public static final DeferredItem<DeferredSpawnEggItem> KING_BABOON_SPIDER_SPAWN_EGG =
            ITEMS.register("king_baboon_spider_spawn_egg",
                    () -> new DeferredSpawnEggItem(SavannaEntities.KING_BABOON_SPIDER, 0x8A4A22, 0x2A1E16, new Item.Properties()));
    // Olive-tan armour with green spines (the armored ground cricket), my pick.
    public static final DeferredItem<DeferredSpawnEggItem> ARMORED_GROUND_CRICKET_SPAWN_EGG =
            ITEMS.register("armored_ground_cricket_spawn_egg",
                    () -> new DeferredSpawnEggItem(SavannaEntities.ARMORED_GROUND_CRICKET, 0x8C8A4E, 0x4E6A2E, new Item.Properties()));
    // Saffron with black rings (the Picasso shield bug's common coat), my pick.
    public static final DeferredItem<DeferredSpawnEggItem> PICASSO_SHIELD_BUG_SPAWN_EGG =
            ITEMS.register("picasso_shield_bug_spawn_egg",
                    () -> new DeferredSpawnEggItem(SavannaEntities.PICASSO_SHIELD_BUG, 0xE0A92E, 0x1C1A3A, new Item.Properties()));
    // Leaf green with golden edges (the sun beetle's elytra), my pick.
    public static final DeferredItem<DeferredSpawnEggItem> SUN_BEETLE_SPAWN_EGG =
            ITEMS.register("sun_beetle_spawn_egg",
                    () -> new DeferredSpawnEggItem(SavannaEntities.SUN_BEETLE, 0x5A8A2A, 0xE8C040, new Item.Properties()));
    // Grass green with coral shins (the solitary locust's body and hind legs), my pick.
    public static final DeferredItem<DeferredSpawnEggItem> SAVANNA_LOCUST_SPAWN_EGG =
            ITEMS.register("savanna_locust_spawn_egg",
                    () -> new DeferredSpawnEggItem(SavannaEntities.SAVANNA_LOCUST, 0x6E9A34, 0xD8704A, new Item.Properties()));
    // Oxblood mahogany with golden setae (the beetle's wing cases and its fringe), my pick.
    public static final DeferredItem<DeferredSpawnEggItem> RHINOCEROS_BEETLE_SPAWN_EGG =
            ITEMS.register("rhinoceros_beetle_spawn_egg",
                    () -> new DeferredSpawnEggItem(SavannaEntities.RHINOCEROS_BEETLE, 0x5E1E16, 0xD9A441, new Item.Properties()));
    // The Blue Emperor's cerulean with its lime face (my pick).
    public static final DeferredItem<DeferredSpawnEggItem> DRAGONFLY_SPAWN_EGG =
            ITEMS.register("dragonfly_spawn_egg",
                    () -> new DeferredSpawnEggItem(SavannaEntities.DRAGONFLY, 0x2F8FC4, 0xA6D94A, new Item.Properties()));
    // The moth's marbled brown forewings with its saffron hind wings (my pick).
    public static final DeferredItem<DeferredSpawnEggItem> DEATHS_HEAD_HAWK_MOTH_SPAWN_EGG =
            ITEMS.register("deaths_head_hawk_moth_spawn_egg",
                    () -> new DeferredSpawnEggItem(SavannaEntities.DEATHS_HEAD_HAWK_MOTH, 0x4A3526, 0xE8B23A, new Item.Properties()));
    // The cicada's bark grey-brown with its amber (my pick).
    public static final DeferredItem<DeferredSpawnEggItem> CICADA_SPAWN_EGG =
            ITEMS.register("cicada_spawn_egg",
                    () -> new DeferredSpawnEggItem(SavannaEntities.CICADA, 0x6B5B45, 0xD9963A, new Item.Properties()));
    // The field cricket's near-black body with its two yellow wing spots (my pick).
    public static final DeferredItem<DeferredSpawnEggItem> FIELD_CRICKET_SPAWN_EGG =
            ITEMS.register("field_cricket_spawn_egg",
                    () -> new DeferredSpawnEggItem(SavannaEntities.FIELD_CRICKET, 0x2E1E14, 0xE0B040, new Item.Properties()));
    // The olive-tan dead leaf with its amber beak tip and back (the giant water bug's), my pick.
    public static final DeferredItem<DeferredSpawnEggItem> GIANT_WATER_BUG_SPAWN_EGG =
            ITEMS.register("giant_water_bug_spawn_egg",
                    () -> new DeferredSpawnEggItem(SavannaEntities.GIANT_WATER_BUG, 0x6B6539, 0xC98A2E, new Item.Properties()));
    // Dark chocolate with a white, black-spotted belly (the martial eagle's back and breast), my pick.
    public static final DeferredItem<DeferredSpawnEggItem> MARTIAL_EAGLE_SPAWN_EGG =
            ITEMS.register("martial_eagle_spawn_egg",
                    () -> new DeferredSpawnEggItem(SavannaEntities.MARTIAL_EAGLE, 0x3B2E26, 0xEFEBE2, new Item.Properties()));
    // White down with a pink gape (the hatchling), my pick.
    public static final DeferredItem<DeferredSpawnEggItem> MARTIAL_EAGLE_CHICK_SPAWN_EGG =
            ITEMS.register("martial_eagle_chick_spawn_egg",
                    () -> new DeferredSpawnEggItem(SavannaEntities.MARTIAL_EAGLE_CHICK, 0xF2EFE8, 0xD98C8C, new Item.Properties()));
    public static final DeferredItem<DeferredSpawnEggItem> OTTER_SPAWN_EGG =
            ITEMS.register("otter_spawn_egg",
                    () -> new DeferredSpawnEggItem(SavannaEntities.OTTER, 0x5A4030, 0xE3D3B0, new Item.Properties()));
    // Grey-purple with a pink belly (the hippo's back and its dusty-pink underside), my pick.
    public static final DeferredItem<DeferredSpawnEggItem> HIPPO_SPAWN_EGG =
            ITEMS.register("hippo_spawn_egg",
                    () -> new DeferredSpawnEggItem(SavannaEntities.HIPPO, 0x4E3E44, 0xC48A8E, new Item.Properties()));
    // Dark grey-black with a brown belly (the buffalo's coat and its dusty underside), my pick.
    public static final DeferredItem<DeferredSpawnEggItem> BUFFALO_SPAWN_EGG =
            ITEMS.register("buffalo_spawn_egg",
                    () -> new DeferredSpawnEggItem(SavannaEntities.BUFFALO, 0x2B2623, 0x5A4A3A, new Item.Properties()));
    // Tawny with a dark mane (the male), tawny with cream (the lioness), cream with brown spots (the cub); my picks.
    public static final DeferredItem<DeferredSpawnEggItem> LION_SPAWN_EGG =
            ITEMS.register("lion_spawn_egg",
                    () -> new DeferredSpawnEggItem(SavannaEntities.LION, 0xC08A44, 0x4A2E1A, new Item.Properties()));
    public static final DeferredItem<DeferredSpawnEggItem> LIONESS_SPAWN_EGG =
            ITEMS.register("lioness_spawn_egg",
                    () -> new DeferredSpawnEggItem(SavannaEntities.LIONESS, 0xC49A5E, 0xEAD7B0, new Item.Properties()));
    public static final DeferredItem<DeferredSpawnEggItem> LION_CUB_SPAWN_EGG =
            ITEMS.register("lion_cub_spawn_egg",
                    () -> new DeferredSpawnEggItem(SavannaEntities.LION_CUB, 0xD8BC88, 0x7A5634, new Item.Properties()));
    public static final DeferredItem<DeferredSpawnEggItem> CROCODILE_SPAWN_EGG =
            ITEMS.register("crocodile_spawn_egg",
                    () -> new DeferredSpawnEggItem(SavannaEntities.CROCODILE, 0x4A4E26, 0xC8B070, new Item.Properties()));
    // Slate grey with a pale belly (the bull shark's back and underside), my pick.
    public static final DeferredItem<DeferredSpawnEggItem> BULL_SHARK_SPAWN_EGG =
            ITEMS.register("bull_shark_spawn_egg",
                    () -> new DeferredSpawnEggItem(SavannaEntities.BULL_SHARK, 0x5E6670, 0xD8D4C8, new Item.Properties()));
    // Mottled brown shell with cream claw tips (the user's picture), my pick.
    public static final DeferredItem<DeferredSpawnEggItem> CRAB_SPAWN_EGG =
            ITEMS.register("crab_spawn_egg",
                    () -> new DeferredSpawnEggItem(SavannaEntities.CRAB, 0x5A4632, 0xE6D8B8, new Item.Properties()));
    // Warm brown spiral shell with a cream body (the Garden spiral), my pick.
    public static final DeferredItem<DeferredSpawnEggItem> SNAIL_SPAWN_EGG =
            ITEMS.register("snail_spawn_egg",
                    () -> new DeferredSpawnEggItem(SavannaEntities.SNAIL, 0x8A5A36, 0xE8D8B8, new Item.Properties()));
    // Silver with an orange-red tail tip (the barb's), my pick.
    // Near black with a pale grey fin (the tadpole's), my pick.
    public static final DeferredItem<DeferredSpawnEggItem> TADPOLE_SPAWN_EGG =
            ITEMS.register("tadpole_spawn_egg",
                    () -> new DeferredSpawnEggItem(SavannaEntities.TADPOLE, 0x2C2E22, 0x8A9284, new Item.Properties()));
    public static final DeferredItem<DeferredSpawnEggItem> BARB_SPAWN_EGG =
            ITEMS.register("barb_spawn_egg",
                    () -> new DeferredSpawnEggItem(SavannaEntities.BARB, 0xC8CCC4, 0xD8602A, new Item.Properties()));
    // Peach-gold with slate bands (the distichodus's flank and bands), my pick.
    public static final DeferredItem<DeferredSpawnEggItem> DISTICHODUS_SPAWN_EGG =
            ITEMS.register("distichodus_spawn_egg",
                    () -> new DeferredSpawnEggItem(SavannaEntities.DISTICHODUS, 0xE2A86A, 0x3C4450, new Item.Properties()));
    // Metallic green with grey (the bottle fly and the house fly), my pick.
    public static final DeferredItem<DeferredSpawnEggItem> FLY_CLOUD_SPAWN_EGG =
            ITEMS.register("fly_cloud_spawn_egg",
                    () -> new DeferredSpawnEggItem(SavannaEntities.FLY_CLOUD, 0x2E6A3A, 0x8A8A86, new Item.Properties()));
    // Olive green with a yellow belly (the bullfrog's), my pick.
    public static final DeferredItem<DeferredSpawnEggItem> BULLFROG_SPAWN_EGG =
            ITEMS.register("bullfrog_spawn_egg",
                    () -> new DeferredSpawnEggItem(SavannaEntities.BULLFROG, 0x4E5E2A, 0xE0BC4A, new Item.Properties()));
    // Olive grey with a red throat (the breeding male's), my pick.
    public static final DeferredItem<DeferredSpawnEggItem> TILAPIA_SPAWN_EGG =
            ITEMS.register("tilapia_spawn_egg",
                    () -> new DeferredSpawnEggItem(SavannaEntities.TILAPIA, 0x5E6450, 0xB04A3A, new Item.Properties()));

    public static final DeferredItem<DeferredSpawnEggItem> TERMITE_KING_SPAWN_EGG =
            ITEMS.register("termite_king_spawn_egg",
                    () -> new DeferredSpawnEggItem(SavannaEntities.TERMITE_KING, 0x42210F, 0xC4923F, new Item.Properties()));

    public static final DeferredItem<DeferredSpawnEggItem> TERMITE_QUEEN_SPAWN_EGG =
            ITEMS.register("termite_queen_spawn_egg",
                    () -> new DeferredSpawnEggItem(SavannaEntities.TERMITE_QUEEN, 0xEEE2C4, 0x42210F, new Item.Properties()));

    public static final DeferredItem<DeferredSpawnEggItem> TERMITE_WORKER_SPAWN_EGG =
            ITEMS.register("termite_worker_spawn_egg",
                    () -> new DeferredSpawnEggItem(SavannaEntities.TERMITE_WORKER, 0xECE2C8, 0xD4AC60, new Item.Properties()));

    public static final DeferredItem<DeferredSpawnEggItem> TERMITE_MINOR_SOLDIER_SPAWN_EGG =
            ITEMS.register("termite_minor_soldier_spawn_egg",
                    () -> new DeferredSpawnEggItem(SavannaEntities.TERMITE_MINOR_SOLDIER, 0xECE2C8, 0xB25E24, new Item.Properties()));

    public static final DeferredItem<DeferredSpawnEggItem> TERMITE_MAJOR_SOLDIER_SPAWN_EGG =
            ITEMS.register("termite_major_soldier_spawn_egg",
                    () -> new DeferredSpawnEggItem(SavannaEntities.TERMITE_MAJOR_SOLDIER, 0xB25E24, 0x18100B, new Item.Properties()));

    // The Matabele ants (2026-10-23, the user's colours): the major dark black with dark grey spots, the minor black with grey.
    public static final DeferredItem<DeferredSpawnEggItem> MATABELE_MAJOR_SPAWN_EGG =
            ITEMS.register("matabele_major_spawn_egg",
                    () -> new DeferredSpawnEggItem(SavannaEntities.MATABELE_MAJOR, 0x0B0B0B, 0x2E2E2E, new Item.Properties()));

    public static final DeferredItem<DeferredSpawnEggItem> MATABELE_MINOR_SPAWN_EGG =
            ITEMS.register("matabele_minor_spawn_egg",
                    () -> new DeferredSpawnEggItem(SavannaEntities.MATABELE_MINOR, 0x1C1C1C, 0x787878, new Item.Properties()));

    // The queen (2026-10-24): black with a deep red spot, my pick, to tell her egg from the workers'.
    public static final DeferredItem<DeferredSpawnEggItem> MATABELE_QUEEN_SPAWN_EGG =
            ITEMS.register("matabele_queen_spawn_egg",
                    () -> new DeferredSpawnEggItem(SavannaEntities.MATABELE_QUEEN, 0x050505, 0x050505, new Item.Properties()));

    // The driver ants (docs/plans/driver-ants-game, part 1), in their models' browns.
    public static final DeferredItem<DeferredSpawnEggItem> DRIVER_ANT_SMALL_SPAWN_EGG =
            ITEMS.register("driver_ant_small_spawn_egg",
                    () -> new DeferredSpawnEggItem(SavannaEntities.DRIVER_ANT_SMALL, 0x3B1518, 0xE07A3C, new Item.Properties()));

    public static final DeferredItem<DeferredSpawnEggItem> DRIVER_ANT_MEDIUM_SPAWN_EGG =
            ITEMS.register("driver_ant_medium_spawn_egg",
                    () -> new DeferredSpawnEggItem(SavannaEntities.DRIVER_ANT_MEDIUM, 0x211C24, 0xA83A2A, new Item.Properties()));

    public static final DeferredItem<DeferredSpawnEggItem> DRIVER_ANT_SOLDIER_SPAWN_EGG =
            ITEMS.register("driver_ant_soldier_spawn_egg",
                    () -> new DeferredSpawnEggItem(SavannaEntities.DRIVER_ANT_SOLDIER, 0x1A171F, 0xC2562B, new Item.Properties()));

    public static final DeferredItem<DeferredSpawnEggItem> DRIVER_ANT_QUEEN_SPAWN_EGG =
            ITEMS.register("driver_ant_queen_spawn_egg",
                    () -> new DeferredSpawnEggItem(SavannaEntities.DRIVER_ANT_QUEEN, 0x1A171F, 0xE8C9A0, new Item.Properties()));

    /** The items of the giant savanna trees' blocks (M7.5), in creative tab order. */
    public static final List<DeferredItem<BlockItem>> TREE_ITEMS = new ArrayList<>();

    static {
        for (DeferredBlock<? extends Block> block : TreeBlocks.ALL) {
            TREE_ITEMS.add(ITEMS.registerSimpleBlockItem(block));
        }
    }

    /** A wood's signs and boats, the items that are not simply a block's (the user, 2026-11-11). */
    public record WoodItems(DeferredItem<SignItem> sign, DeferredItem<HangingSignItem> hangingSign,
                            DeferredItem<BoatItem> boat, DeferredItem<BoatItem> chestBoat) {
        public List<DeferredItem<? extends Item>> all() {
            return List.of(sign, hangingSign, boat, chestBoat);
        }
    }

    public static final WoodItems CAMEL_THORN_ITEMS = woodItems(TreeBlocks.CAMEL_THORN_SET, () -> SavannaBoats.CAMEL_THORN.getValue());
    public static final WoodItems BAOBAB_ITEMS = woodItems(TreeBlocks.BAOBAB_SET, () -> SavannaBoats.BAOBAB.getValue());
    public static final List<WoodItems> WOOD_ITEMS = List.of(CAMEL_THORN_ITEMS, BAOBAB_ITEMS);

    /** A dispenser sets the mod's boats on the water and lets its bucketed fish swim, as Minecraft's own (called once, at start; review R21-63). */
    public static void signUpDispensers() {
        boatsFromDispensers(CAMEL_THORN_ITEMS, SavannaBoats.CAMEL_THORN.getValue());
        boatsFromDispensers(BAOBAB_ITEMS, SavannaBoats.BAOBAB.getValue());
        net.minecraft.world.level.block.DispenserBlock.registerBehavior(TILAPIA_BUCKET,
                net.minecraft.world.level.block.DispenserBlock.DISPENSER_REGISTRY.get(net.minecraft.world.item.Items.COD_BUCKET));
    }

    private static void boatsFromDispensers(WoodItems wood, Boat.Type type) {
        net.minecraft.world.level.block.DispenserBlock.registerBehavior(wood.boat(), new net.minecraft.core.dispenser.BoatDispenseItemBehavior(type));
        net.minecraft.world.level.block.DispenserBlock.registerBehavior(wood.chestBoat(), new net.minecraft.core.dispenser.BoatDispenseItemBehavior(type, true));
    }

    private static WoodItems woodItems(TreeBlocks.WoodSet set, java.util.function.Supplier<Boat.Type> boatType) {
        String name = set.name();
        var sign = ITEMS.registerItem(name + "_sign",
                p -> new SignItem(p, set.sign().get(), set.wallSign().get()), new Item.Properties().stacksTo(16));
        var hanging = ITEMS.registerItem(name + "_hanging_sign",
                p -> new HangingSignItem(set.hangingSign().get(), set.wallHangingSign().get(), p), new Item.Properties().stacksTo(16));
        var boat = ITEMS.registerItem(name + "_boat", p -> new BoatItem(false, boatType.get(), p), new Item.Properties().stacksTo(1));
        var chestBoat = ITEMS.registerItem(name + "_chest_boat", p -> new BoatItem(true, boatType.get(), p), new Item.Properties().stacksTo(1));
        return new WoodItems(sign, hanging, boat, chestBoat);
    }
}
