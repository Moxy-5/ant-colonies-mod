package com.antcolonies.savanna.registry;

import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.block.CompactTermiteMouthBlock;
import com.antcolonies.savanna.block.DeadWoodBlock;
import com.antcolonies.savanna.block.DryGrassBlock;
import com.antcolonies.savanna.block.FallenBranchBlock;
import com.antcolonies.savanna.block.FungusCombBlock;
import com.antcolonies.savanna.block.MudCastBlock;
import com.antcolonies.savanna.block.MudCrustBlock;
import com.antcolonies.savanna.block.GiantTermitomycesBlock;
import com.antcolonies.block.SeedPileBlock;
import com.antcolonies.savanna.block.RosePlumeGrassBlock;
import com.antcolonies.savanna.block.TallDryGrassBlock;
import com.antcolonies.savanna.block.TallRosePlumeGrassBlock;
import com.antcolonies.savanna.block.WineGrassBlock;
import com.antcolonies.savanna.block.TermiteHoleBlock;
import com.antcolonies.savanna.block.TermiteMoundBlock;
import com.antcolonies.savanna.block.TermiteMouthBlock;
import com.antcolonies.savanna.block.TermiteRampBlock;
import com.antcolonies.savanna.block.TermiteSpireBlock;
import com.antcolonies.savanna.block.TermiteTunnelBlock;
import com.antcolonies.savanna.block.TermitomycesBlock;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredRegister;

/** The savanna's blocks: the termites' mound, garden and food, the dry grass and dead wood, and the giant trees (the split, step S4). */
public class SavannaBlocks {
    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(SavannaMod.MODID);

    /**
     * A heap of forage (pieces of dead grass, leaves and twigs) in the termites' food store: one layer per piece a
     * termite brings in. Same block as the seed pile, other look.
     */
    public static final DeferredBlock<SeedPileBlock> FORAGE_PILE = BLOCKS.registerBlock("forage_pile", SeedPileBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.SAND).strength(0.2F).sound(SoundType.GRASS)
                    .noCollission().noOcclusion().pushReaction(PushReaction.DESTROY));

    /**
     * Fungus comb in the termites' garden rooms: built up from forage, one layer per piece, with white fungus nodules
     * growing on it (see FungusCombBlock). Solid: termites walk on it.
     */
    public static final DeferredBlock<FungusCombBlock> FUNGUS_COMB = BLOCKS.registerBlock("fungus_comb", FungusCombBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.TERRACOTTA_WHITE).strength(0.3F).sound(SoundType.WART_BLOCK)
                    .noOcclusion().pushReaction(PushReaction.DESTROY));

    /**
     * A dead colony's fungus comb taken over by Xylaria (M8 step 1a, see DeadCombBlock): furred, black with stalks, then
     * rotting away. Solid: insects walk on it. Drops nothing.
     */
    public static final DeferredBlock<com.antcolonies.savanna.block.DeadCombBlock> DEAD_COMB = BLOCKS.registerBlock("dead_comb",
            com.antcolonies.savanna.block.DeadCombBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_BLACK).strength(0.2F).sound(SoundType.WART_BLOCK)
                    .noOcclusion().pushReaction(PushReaction.DESTROY));

    /**
     * The Matabele prey pile (M8 step 1e, see PreyPileBlock): stung, paralysed termites heaped in the queen's room, a
     * layer a bunch; fresh it twitches, then lies still and grey. Nothing collides with it.
     */
    public static final DeferredBlock<com.antcolonies.savanna.block.PreyPileBlock> PREY_PILE = BLOCKS.registerBlock("prey_pile",
            com.antcolonies.savanna.block.PreyPileBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.TERRACOTTA_YELLOW).strength(0.1F).sound(SoundType.SLIME_BLOCK)
                    .noCollission().noOcclusion().pushReaction(PushReaction.DESTROY));

    /** The termite leftovers heaped beside a Matabele nest's entrance (M8 step 1e, see TermiteRemainsBlock); weathers away. */
    public static final DeferredBlock<com.antcolonies.savanna.block.TermiteRemainsBlock> TERMITE_REMAINS = BLOCKS.registerBlock("termite_remains",
            com.antcolonies.savanna.block.TermiteRemainsBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.TERRACOTTA_BROWN).strength(0.1F).sound(SoundType.GRAVEL)
                    .noCollission().noOcclusion().pushReaction(PushReaction.DESTROY));

    /** Termite mound soil: built up in layers, then dries and hardens with age (see TermiteMoundBlock). */
    public static final DeferredBlock<TermiteMoundBlock> TERMITE_MOUND = BLOCKS.registerBlock("termite_mound", TermiteMoundBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.TERRACOTTA_ORANGE).strength(0.6F, 3.0F).sound(SoundType.MUD)
                    .randomTicks());

    /** The termites' chimney crown: solid for everyone but termites (see TermiteHoleBlock). */
    public static final DeferredBlock<TermiteHoleBlock> TERMITE_HOLE = BLOCKS.registerBlock("termite_hole", TermiteHoleBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.TERRACOTTA_ORANGE).strength(1.5F, 3.0F).sound(SoundType.MUD_BRICKS)
                    .noOcclusion().isSuffocating((state, level, pos) -> false).isViewBlocking((state, level, pos) -> false));

    /** A piece of a spire, in 5 thicknesses narrowing to a point (see TermiteSpireBlock). */
    public static final DeferredBlock<TermiteSpireBlock> TERMITE_SPIRE = BLOCKS.registerBlock("termite_spire", TermiteSpireBlock::new,
            pieceProperties());

    /** The chimney mouth at a spire's tip: solid for everyone but termites (see TermiteMouthBlock). */
    public static final DeferredBlock<TermiteMouthBlock> TERMITE_MOUTH = BLOCKS.registerBlock("termite_mouth", TermiteMouthBlock::new,
            pieceProperties().isSuffocating((state, level, pos) -> false).isViewBlocking((state, level, pos) -> false));

    /** Variant 6 chimney: the whole rendered tip and its connection fit in a single cell. */
    public static final DeferredBlock<CompactTermiteMouthBlock> TERMITE_COMPACT_MOUTH = BLOCKS.registerBlock("termite_compact_mouth",
            CompactTermiteMouthBlock::new,
            pieceProperties().isSuffocating((state, level, pos) -> false).isViewBlocking((state, level, pos) -> false));

    /** A ramp that hides the steps of the mound's sides, joining into corners like stairs (see TermiteRampBlock). */
    public static final DeferredBlock<TermiteRampBlock> TERMITE_RAMP = BLOCKS.registerBlock("termite_ramp", TermiteRampBlock::new,
            pieceProperties());

    /**
     * Mound soil with a termite-sized channel through it, joining up with the tunnel blocks beside it (see
     * TermiteTunnelBlock). Termite workers crawl inside it, so it must not suffocate them.
     */
    public static final DeferredBlock<TermiteTunnelBlock> TERMITE_TUNNEL = BLOCKS.registerBlock("termite_tunnel", TermiteTunnelBlock::new,
            pieceProperties().isSuffocating((state, level, pos) -> false));

    /** A Termitomyces mushroom that comes up round a termite mound after rain (see TermitomycesBlock). */
    public static final DeferredBlock<TermitomycesBlock> TERMITOMYCES = BLOCKS.registerBlock("termitomyces", TermitomycesBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.TERRACOTTA_WHITE).noCollission().instabreak().sound(SoundType.FUNGUS)
                    .replaceable().offsetType(BlockBehaviour.OffsetType.XZ).pushReaction(PushReaction.DESTROY).randomTicks());

    /** A rare giant Termitomyces, three blocks tall (see GiantTermitomycesBlock). */
    public static final DeferredBlock<GiantTermitomycesBlock> GIANT_TERMITOMYCES = BLOCKS.registerBlock("giant_termitomyces",
            GiantTermitomycesBlock::new, BlockBehaviour.Properties.of().mapColor(MapColor.TERRACOTTA_WHITE).strength(0.4F)
                    .sound(SoundType.FUNGUS).noOcclusion().pushReaction(PushReaction.DESTROY).randomTicks());

    /** A tuft of savanna grass that grows green, then dries; termites only eat it dry (see DryGrassBlock). */
    public static final DeferredBlock<DryGrassBlock> DRY_GRASS = BLOCKS.registerBlock("dry_grass", DryGrassBlock::new,
            grassProperties());

    /** Savanna grass two blocks tall with seed heads; dries like the short tuft (see TallDryGrassBlock). */
    public static final DeferredBlock<TallDryGrassBlock> TALL_DRY_GRASS = BLOCKS.registerBlock("tall_dry_grass", TallDryGrassBlock::new,
            grassProperties());

    /** Pink rose plume grass, short and two blocks tall, along the red thornveld's trails (see {@link RosePlumeGrassBlock}). */
    public static final DeferredBlock<RosePlumeGrassBlock> ROSE_PLUME_GRASS = BLOCKS.registerBlock("rose_plume_grass", RosePlumeGrassBlock::new,
            tuftProperties().mapColor(MapColor.COLOR_PINK));
    public static final DeferredBlock<TallRosePlumeGrassBlock> TALL_ROSE_PLUME_GRASS = BLOCKS.registerBlock("tall_rose_plume_grass", TallRosePlumeGrassBlock::new,
            tuftProperties().mapColor(MapColor.COLOR_PINK));
    /** Wine-red oat grass, in patches on the rocky steppe's silver turf (see {@link WineGrassBlock}). */
    public static final DeferredBlock<WineGrassBlock> WINE_GRASS = BLOCKS.registerBlock("wine_grass", WineGrassBlock::new,
            tuftProperties().mapColor(MapColor.COLOR_PINK));

    /** A block of a dead branch lying on the ground, eaten by termites in stages (see FallenBranchBlock). */
    public static final DeferredBlock<FallenBranchBlock> FALLEN_BRANCH = BLOCKS.registerBlock("fallen_branch", FallenBranchBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_GRAY).strength(0.5F).sound(SoundType.WOOD).noCollission()
                    .noOcclusion().ignitedByLava().pushReaction(PushReaction.DESTROY));

    /** Dead acacia wood: a fallen tree's trunk and stump, eaten by termites in stages (see DeadWoodBlock). */
    public static final DeferredBlock<DeadWoodBlock> DEAD_WOOD = BLOCKS.registerBlock("dead_wood", DeadWoodBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_LIGHT_GRAY).strength(1.5F).sound(SoundType.WOOD).ignitedByLava());

    /**
     * What is left of a block of dead wood the termites ate away: a tunnel block of mud where the wood was, crumbling
     * once the log is gone (see MudCastBlock).
     */
    public static final DeferredBlock<MudCastBlock> MUD_CAST = BLOCKS.registerBlock("mud_cast", MudCastBlock::new,
            pieceProperties().isSuffocating((state, level, pos) -> false));

    /** A thin crust of termite mud on any face of a block: gallery walls, coated wood, sheeting (see MudCrustBlock). */
    public static final DeferredBlock<MudCrustBlock> MUD_CRUST = BLOCKS.registerBlock("mud_crust", MudCrustBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.TERRACOTTA_ORANGE).strength(0.2F).sound(SoundType.MUD).noOcclusion()
                    .isSuffocating((state, level, pos) -> false).isViewBlocking((state, level, pos) -> false)
                    .pushReaction(PushReaction.DESTROY).randomTicks());

    /**
     * The savanna rivers' edges (2026-11-07, docs/plans/savanna-rivers.md): silt, the river's own fine soil left as bars on
     * the inside of bends where the current slows; wet silt by the water; river mud, the trampled wet silt at the waterline
     * and in the bars' hollows, where animals come down to drink. Firm blocks, not falling like sand (real silt holds together).
     */
    public static final DeferredBlock<Block> SILT = BLOCKS.registerSimpleBlock("silt",
            BlockBehaviour.Properties.of().mapColor(MapColor.TERRACOTTA_LIGHT_GRAY).strength(0.5F).sound(SoundType.SAND));
    public static final DeferredBlock<Block> WET_SILT = BLOCKS.registerSimpleBlock("wet_silt",
            BlockBehaviour.Properties.of().mapColor(MapColor.TERRACOTTA_GRAY).strength(0.5F).sound(SoundType.MUD));
    public static final DeferredBlock<Block> RIVER_MUD = BLOCKS.registerSimpleBlock("river_mud",
            BlockBehaviour.Properties.of().mapColor(MapColor.TERRACOTTA_BROWN).strength(0.5F).sound(SoundType.MUD));

    /**
     * Savanna mud (2026-11-21, {@code docs/plans/savanna-mud.md}, section 5; see SavannaMudBlock): the river mud areas
     * and the dry wallows, wet or dry, sinking by its depth when soupy, in the soil's own colour.
     */
    public static final DeferredBlock<com.antcolonies.savanna.block.SavannaMudBlock> SAVANNA_MUD = BLOCKS.registerBlock("savanna_mud",
            com.antcolonies.savanna.block.SavannaMudBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.TERRACOTTA_BROWN).strength(0.5F).sound(SoundType.MUD)
                    .randomTicks().dynamicShape().forceSolidOn().isSuffocating((state, level, pos) -> false).isViewBlocking((state, level, pos) -> false));

    /**
     * River algae (M9 river life, 2026-11-14): a thin green mat on river, pan and oxbow beds under water, food for the
     * grazing fish (block/AlgaeBlock). Holds water like seagrass; no collision; broken by hand at once.
     */
    public static final DeferredBlock<com.antcolonies.savanna.block.AlgaeBlock> ALGAE = BLOCKS.registerBlock("algae",
            com.antcolonies.savanna.block.AlgaeBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.WATER).replaceable().noCollission().instabreak()
                    .sound(SoundType.WET_GRASS).randomTicks().pushReaction(PushReaction.DESTROY));

    /**
     * Reeds (2026-11-22, docs/plans/papyrus-and-hippo-grass.md step 2; block/ReedBlock): thick beds of grassy stalks 2 or 3
     * blocks over shallow still and slow water, a column like sugar cane, plumes fresh turning pale. No collision; holds
     * water where it stands in it; each clump nudged a little off its block's middle, as grass is.
     */
    public static final DeferredBlock<com.antcolonies.savanna.block.ReedBlock> REEDS = BLOCKS.registerBlock("reeds",
            com.antcolonies.savanna.block.ReedBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.PLANT).noCollission().instabreak().sound(SoundType.WET_GRASS)
                    .randomTicks().offsetType(BlockBehaviour.OffsetType.XZ).pushReaction(PushReaction.DESTROY));

    /**
     * Hippo grass (2026-11-22, docs/plans/papyrus-and-hippo-grass.md step 2): the floating mat out over the water
     * (block/HippoGrassBlock) and the rooted clump at the bank it grows from (block/HippoGrassClumpBlock), going through
     * young, grown, flowering and dying back. No collision.
     */
    public static final DeferredBlock<com.antcolonies.savanna.block.HippoGrassBlock> HIPPO_GRASS = BLOCKS.registerBlock("hippo_grass",
            com.antcolonies.savanna.block.HippoGrassBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.PLANT).noCollission().instabreak().sound(SoundType.WET_GRASS)
                    .randomTicks().noOcclusion().pushReaction(PushReaction.DESTROY));
    public static final DeferredBlock<com.antcolonies.savanna.block.HippoGrassClumpBlock> HIPPO_GRASS_CLUMP = BLOCKS.registerBlock("hippo_grass_clump",
            com.antcolonies.savanna.block.HippoGrassClumpBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.PLANT).noCollission().instabreak().sound(SoundType.GRASS)
                    .randomTicks().offsetType(BlockBehaviour.OffsetType.XZ).pushReaction(PushReaction.DESTROY));

    /**
     * Scraps on the river bed (M9 river life, 2026-11-15): pale flecks of flesh and fish droppings left where a fish
     * was eaten, food for the crab, fading in about a day (block/ScrapsBlock). Holds water; drops nothing.
     */
    public static final DeferredBlock<com.antcolonies.savanna.block.ScrapsBlock> SCRAPS = BLOCKS.registerBlock("scraps",
            com.antcolonies.savanna.block.ScrapsBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.WATER).replaceable().noCollission().instabreak()
                    .sound(SoundType.WET_GRASS).randomTicks().pushReaction(PushReaction.DESTROY).noLootTable());

    /**
     * Crocodile droppings (M9 river life, 2026-11-15): a chalky crumbly patch where a crocodile basked on land,
     * crumbling away in about 3 days (block/CrocDroppingsBlock). Drops nothing.
     */
    public static final DeferredBlock<com.antcolonies.savanna.block.CrocDroppingsBlock> CROC_DROPPINGS = BLOCKS.registerBlock("croc_droppings",
            com.antcolonies.savanna.block.CrocDroppingsBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.QUARTZ).noCollission().instabreak().noOcclusion()
                    .sound(SoundType.SAND).randomTicks().pushReaction(PushReaction.DESTROY).noLootTable());
    /**
     * A broken snail shell left where a crab cracked and ate a snail (M9 river life, 2026-11-16), holding water or not,
     * bleaching and crumbling away in about 3 days (block/CrabShellBlock). Drops nothing.
     */
    public static final DeferredBlock<com.antcolonies.savanna.block.CrabShellBlock> CRAB_SHELL = BLOCKS.registerBlock("crab_shell",
            com.antcolonies.savanna.block.CrabShellBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.TERRACOTTA_BROWN).noCollission().instabreak().noOcclusion()
                    .sound(SoundType.BONE_BLOCK).randomTicks().pushReaction(PushReaction.DESTROY).noLootTable());

    /**
     * River sand in three tones by how far inland, and river pebbles (sand banks, 2026-11-16, docs/plans/sand-banks.md;
     * block/RiverSand, block/RiverPebblesBlock): the sand bars on the inside of sharp bends where the crocodiles bask.
     */
    public static final com.antcolonies.savanna.block.RiverSand.Tone RED_SAND = com.antcolonies.savanna.block.RiverSand.register(BLOCKS,
            "red", MapColor.TERRACOTTA_ORANGE, MapColor.TERRACOTTA_RED, 0xB4784E, 0x7E5436);
    public static final com.antcolonies.savanna.block.RiverSand.Tone GOLDEN_SAND = com.antcolonies.savanna.block.RiverSand.register(BLOCKS,
            "golden", MapColor.SAND, MapColor.TERRACOTTA_YELLOW, 0xD2B076, 0x937B52);
    public static final com.antcolonies.savanna.block.RiverSand.Tone PALE_SAND = com.antcolonies.savanna.block.RiverSand.register(BLOCKS,
            "pale", MapColor.QUARTZ, MapColor.TERRACOTTA_WHITE, 0xE0D4BA, 0x9D9482);
    public static final DeferredBlock<com.antcolonies.savanna.block.RiverPebblesBlock> RIVER_PEBBLES = BLOCKS.registerBlock("river_pebbles",
            com.antcolonies.savanna.block.RiverPebblesBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.STONE).noCollission().instabreak().noOcclusion()
                    .offsetType(BlockBehaviour.OffsetType.XZ).sound(SoundType.STONE).pushReaction(PushReaction.DESTROY));

    /**
     * The tilapia's nest pit and the river snail's eggs (M9, animal life cycle step 2, 2026-11-19; block/TilapiaNestBlock,
     * block/SnailEggsBlock): a breeding male's saucer in the bed, fading in about 3 days; a pearly clutch at the
     * waterline that hatches into baby snails. Both drop nothing.
     */
    public static final DeferredBlock<com.antcolonies.savanna.block.TilapiaNestBlock> TILAPIA_NEST = BLOCKS.registerBlock("tilapia_nest",
            com.antcolonies.savanna.block.TilapiaNestBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.WATER).replaceable().noCollission().instabreak().noOcclusion()
                    .sound(SoundType.SAND).randomTicks().pushReaction(PushReaction.DESTROY).noLootTable());
    public static final DeferredBlock<com.antcolonies.savanna.block.SnailEggsBlock> SNAIL_EGGS = BLOCKS.registerBlock("snail_eggs",
            com.antcolonies.savanna.block.SnailEggsBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.TERRACOTTA_PINK).noCollission().instabreak().noOcclusion()
                    .sound(SoundType.FROGSPAWN).randomTicks().pushReaction(PushReaction.DESTROY).noLootTable());
    /**
     * A river catfish's eggs on an algae mat (M9, animal life cycle step 3, 2026-11-19; block/CatfishEggsBlock): the mat
     * with pale-yellow eggs stuck to it, back to the mat when they hatch or are eaten. Drops nothing.
     */
    public static final DeferredBlock<com.antcolonies.savanna.block.CatfishEggsBlock> CATFISH_EGGS = BLOCKS.registerBlock("catfish_eggs",
            com.antcolonies.savanna.block.CatfishEggsBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.WATER).replaceable().noCollission().instabreak().noOcclusion()
                    .sound(SoundType.FROGSPAWN).randomTicks().pushReaction(PushReaction.DESTROY).noLootTable());
    /**
     * A bullfrog's eggs floating at the top of shallow water (the river tie-up part B, 2026-11-23; block/FrogEggsBlock):
     * a film of black eggs in jelly, plain water again when they hatch into tadpoles. Drops nothing.
     */
    public static final DeferredBlock<com.antcolonies.savanna.block.FrogEggsBlock> FROG_EGGS = BLOCKS.registerBlock("frog_eggs",
            com.antcolonies.savanna.block.FrogEggsBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.WATER).replaceable().noCollission().instabreak().noOcclusion()
                    .sound(SoundType.FROGSPAWN).randomTicks().pushReaction(PushReaction.DESTROY).noLootTable());
    /**
     * The Nile crocodile's nest on a sand bank (M9, animal life cycle step 4, 2026-11-20; block/CrocodileNestBlock): a low
     * heap of churned sand over her eggs, dug open when they hatch. Drops nothing.
     */
    /**
     * The martial eagle's nest in its tree's fork (2026-11-30, block/EagleNestBlock; Neon's look): sticks, in four
     * stages; drops sticks.
     */
    public static final DeferredBlock<com.antcolonies.savanna.block.EagleNestBlock> EAGLE_EYRIE = BLOCKS.registerBlock("eagle_eyrie",
            com.antcolonies.savanna.block.EagleNestBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_BROWN).strength(0.6F).sound(SoundType.WOOD).noOcclusion()
                    .ignitedByLava().pushReaction(PushReaction.DESTROY));
    /**
     * A martial eagle's egg in its nest (2026-11-30, block/EagleEggBlock; Neon's "Style A" egg): hatches into a chick.
     * Drops nothing.
     */
    public static final DeferredBlock<com.antcolonies.savanna.block.EagleEggBlock> EAGLE_EGG = BLOCKS.registerBlock("eagle_egg",
            com.antcolonies.savanna.block.EagleEggBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.TERRACOTTA_WHITE).noCollission().instabreak().noOcclusion()
                    .sound(SoundType.METAL).randomTicks().pushReaction(PushReaction.DESTROY).noLootTable());
    /**
     * A small dead stick on the ground under an acacia (2026-11-30 night, block/EagleStickBlock; Neon's four looks):
     * termite food and the martial eagles' nest sticks. Breaks at once, drops a stick.
     */
    public static final DeferredBlock<com.antcolonies.savanna.block.EagleStickBlock> EAGLE_STICK = BLOCKS.registerBlock("eagle_stick",
            com.antcolonies.savanna.block.EagleStickBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_BROWN).noCollission().instabreak().noOcclusion()
                    .sound(SoundType.WOOD).ignitedByLava().pushReaction(PushReaction.DESTROY));
    public static final DeferredBlock<com.antcolonies.savanna.block.CrocodileNestBlock> CROCODILE_NEST = BLOCKS.registerBlock("crocodile_nest",
            com.antcolonies.savanna.block.CrocodileNestBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.SAND).noCollission().instabreak().noOcclusion()
                    .sound(SoundType.SAND).randomTicks().pushReaction(PushReaction.DESTROY).noLootTable());

    static {
        TreeBlocks.init(); // the giant savanna trees' blocks (M7.5), registered with the rest
        AcaciaBlocks.init(); // Neon's new acacias (V2), only put by a test command for now
        BurrowBlocks.init(); // the warthog burrow (warthog step 2)
        SpiderBurrowBlocks.init(); // the king baboon spider's burrow (the hunt plan's part A1)
        RaisinBushBlocks.init(); // the raisin bush (docs/plans/raisin-bush.md, step 2)
        LilyBlocks.init(); // the river lily and the impala lily (docs/plans/lilies-and-moth.md, step 2)
        WoodlandPlantBlocks.init(); // Neon's woodland flowers and bushes (docs/plans/woodland-color.md, step 2)
        HiveBlocks.init(); // the honey bees' hives (docs/plans/honey-bees-game.md, stage 1)
        TreeHoleBlocks.init(); // the tree hole (docs/plans/tree-holes.md, step 1)
        GroundBlocks.init(); // the dry savanna's ground (docs/plans/dry-savanna.md, step 2)
        StoneBlocks.init(); // the dry savanna's boulders and loose stones (docs/plans/dry-savanna.md, "The boulders")
        LeadwoodBlocks.init(); // the dead leadwoods of the deadwood flats (docs/plans/deadwood-flats.md, step 2)
        ShepherdBlocks.init(); // the shepherd's tree of the gold grass plains (docs/plans/dry-savanna.md, "The shepherd's tree")
        RiverTreeBlocks.init(); // the highland rivers' five trees (docs/plans/highland.md, step 5)
        SteppeTreeBlocks.init(); // the rocky steppe's corkwoods and rock figs (docs/plans/rocky-steppe.md, step 4)
        MopaneBlocks.init(); // the mopane of the red thornveld (docs/plans/red-thornveld.md, step 2)
        SteppeFloraBlocks.init(); // the rocky steppe's plants (docs/plans/rocky-steppe.md, step 3)
        KopjeBlocks.init(); // the kopjes' grottos, rock paintings and gongs (docs/plans/rocky-steppe.md, step 5)
        FlatsFloraBlocks.init(); // the deadwood flats' plants and pan finds (Neon's flora pack, 2026-12-14)
        ThornveldFindBlocks.init(); // the red thornveld's melons, devil's claws and truffles (docs/plans/red-thornveld.md, step 4)
        BoneBlocks.init(); // the deadwood flats' old bones (docs/plans/deadwood-flats.md, step 3)
    }


    private static BlockBehaviour.Properties grassProperties() {
        return tuftProperties().randomTicks(); // (it dries)
    }

    private static BlockBehaviour.Properties tuftProperties() {
        return BlockBehaviour.Properties.of().mapColor(MapColor.SAND).replaceable().noCollission().instabreak().sound(SoundType.GRASS)
                .offsetType(BlockBehaviour.OffsetType.XZ).ignitedByLava().pushReaction(PushReaction.DESTROY);
    }

    private static BlockBehaviour.Properties pieceProperties() {
        return BlockBehaviour.Properties.of().mapColor(MapColor.TERRACOTTA_ORANGE).strength(0.6F, 3.0F).sound(SoundType.MUD)
                .randomTicks();
    }
}
