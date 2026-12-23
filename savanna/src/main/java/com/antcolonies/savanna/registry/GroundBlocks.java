package com.antcolonies.savanna.registry;

import static com.antcolonies.savanna.registry.SavannaBlocks.BLOCKS;

import com.antcolonies.block.SoilRampBlock;
import com.antcolonies.block.SoilRamps;
import com.antcolonies.savanna.block.ground.BedrockPavementBlock;
import com.antcolonies.savanna.block.ground.DustDriftBlock;
import com.antcolonies.savanna.block.ground.PanTracksBlock;
import com.antcolonies.savanna.block.ground.RockPoolBlock;
import com.antcolonies.savanna.block.ground.StrawTurfBlock;

import java.util.List;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.neoforge.registries.DeferredBlock;

/**
 * The dry savanna's ground (the drylands, step 2, {@code docs/plans/dry-savanna.md}; the looks the user approved on
 * the page "The Drylands: the New Blocks"): the straw turf and three bare earths; and the deadwood flats' four
 * ({@code docs/plans/deadwood-flats.md}; Neon's pictures): dusty earth, hard flat pan, cracked pan, pebble grit; and their dried pans' pale
 * clay; and the red thornveld's ({@code docs/plans/red-thornveld.md}): pebbly red earth and the fine red dust of its hollows; and the rocky steppe's gravelly earth
 * and flat granite. All but the granite are soil: in
 * {@code minecraft:dirt} (plants root, animals walk and lie on them as on dirt), dug by the colonies
 * ({@code colonyframework:diggable}) and with a shovel. Their files are written by {@code python tools/drylands_game.py
 * ground}; where one ground meets a lower-ranked one level with it, its ragged edge is drawn over the lower one
 * ({@code client/GroundEdgeModel}).
 */
public final class GroundBlocks {
    /** The dry savanna's grass block, straw gold (see {@link StrawTurfBlock}). Breaks to dirt. */
    public static final DeferredBlock<StrawTurfBlock> STRAW_TURF = BLOCKS.registerBlock("straw_turf", StrawTurfBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.SAND).randomTicks().strength(0.6F).sound(SoundType.GRASS));
    /** The rocky steppe's grass block, a pale silver straw (the user's approved look, 2026-12-17; {@code docs/plans/whole-steppes.md}). Lives as the straw turf does. */
    public static final DeferredBlock<StrawTurfBlock> STEPPE_TURF = BLOCKS.registerBlock("steppe_turf", StrawTurfBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.QUARTZ).randomTicks().strength(0.6F).sound(SoundType.GRASS));
    /** Bare red earth: the hard red soil of the openings in the turf. */
    public static final DeferredBlock<Block> RED_EARTH = BLOCKS.registerSimpleBlock("red_earth",
            BlockBehaviour.Properties.of().mapColor(MapColor.TERRACOTTA_ORANGE).strength(0.6F).sound(SoundType.GRAVEL));
    /** Worn ochre earth: the trodden rim where turf thins out into bare ground. */
    public static final DeferredBlock<Block> OCHRE_EARTH = BLOCKS.registerSimpleBlock("ochre_earth",
            BlockBehaviour.Properties.of().mapColor(MapColor.TERRACOTTA_YELLOW).strength(0.5F).sound(SoundType.GRAVEL));
    /** Stony earth: thin soil full of small stones, a little harder to dig. New land lays none (the user, 2026-12-13); a block to build with. */
    public static final DeferredBlock<Block> STONY_EARTH = BLOCKS.registerSimpleBlock("stony_earth",
            BlockBehaviour.Properties.of().mapColor(MapColor.DIRT).strength(0.8F).sound(SoundType.GRAVEL));
    /** The red thornveld's red earth full of small stones, in with the plain red. */
    public static final DeferredBlock<Block> RED_EARTH_PEBBLE = BLOCKS.registerSimpleBlock("red_earth_pebble", red());
    /** The fine red dust of the thornveld's hollows, where the animals roll ({@code DryGround.hollow}), plain and with their tracks in it. */
    public static final DeferredBlock<Block> RED_DUST_EARTH = BLOCKS.registerSimpleBlock("red_dust_earth", red().strength(0.5F).sound(SoundType.SAND));
    public static final DeferredBlock<Block> RED_DUST_TRACKS = BLOCKS.registerSimpleBlock("red_dust_tracks", red().strength(0.5F).sound(SoundType.SAND));
    /** The same dust kicked up round a hollow's rim, lying on the ground as the flats' dust piles do. */
    public static final DeferredBlock<DustDriftBlock> RED_DUST_DRIFT = BLOCKS.registerBlock("red_dust_drift", DustDriftBlock::new, drift(MapColor.TERRACOTTA_ORANGE));
    /** The flats' dusty earth: what is left between the last islands of turf, and in patches on the pan. */
    public static final DeferredBlock<Block> DUST_EARTH = BLOCKS.registerSimpleBlock("dust_earth",
            BlockBehaviour.Properties.of().mapColor(MapColor.DIRT).strength(0.5F).sound(SoundType.GRAVEL));
    /** The flats' hard pan: clay baked flat, a little harder to dig than the earths. */
    public static final DeferredBlock<Block> HARDPAN_FLAT = BLOCKS.registerSimpleBlock("hardpan_flat", pan());
    /** The same pan where the drying clay has split. */
    public static final DeferredBlock<Block> HARDPAN_CRACKED = BLOCKS.registerSimpleBlock("hardpan_cracked", pan());
    /** Small stones and grit the wind has left on the pan. */
    public static final DeferredBlock<Block> PEBBLE_GRIT = BLOCKS.registerSimpleBlock("pebble_grit", pan());

    /** The rocky steppe's earth: warm, gravelly, thin over the granite ({@code docs/plans/rocky-steppe.md}; Neon's). */
    public static final DeferredBlock<Block> STEPPE_GRIT = BLOCKS.registerSimpleBlock("steppe_grit", pan());
    /** The granite itself where it comes through flush with the ground: rock, not soil, the one ground here that is. */
    public static final DeferredBlock<BedrockPavementBlock> BEDROCK_PAVEMENT = BLOCKS.registerBlock("bedrock_pavement", BedrockPavementBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.STONE).requiresCorrectToolForDrops().strength(1.5F, 6.0F).sound(SoundType.STONE));

    /** The highland's rivers (Neon's): the granite the water keeps wet, at the falls and the rocks in the stream, and the gravel of the bed. */
    public static final DeferredBlock<Block> WET_GRANITE = BLOCKS.registerSimpleBlock("wet_granite",
            BlockBehaviour.Properties.of().mapColor(MapColor.STONE).requiresCorrectToolForDrops().strength(1.5F, 6.0F).sound(SoundType.STONE));
    public static final DeferredBlock<Block> STEPPE_RIVERBED = BLOCKS.registerSimpleBlock("steppe_riverbed", pan());

    /** The floor of a rain pool worn into granite, on a kopje or in the flat rock; the rain fills it (see {@link RockPoolBlock}). Looks as the wet rock round it, Minecraft's tuff. */
    public static final DeferredBlock<RockPoolBlock> ROCK_POOL = BLOCKS.registerBlock("rock_pool", RockPoolBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.TERRACOTTA_GRAY).requiresCorrectToolForDrops().randomTicks().strength(1.5F, 6.0F).sound(SoundType.TUFF));

    /** A dried pan's floor: pale, salt-crusted clay, split as it dried ({@code worldgen/DriedPan}). */
    public static final DeferredBlock<Block> ALKALI_PAN_CLAY = BLOCKS.registerSimpleBlock("alkali_pan_clay", pan());
    /** The same clay with a buffalo's or a lion's prints baked into it. */
    public static final DeferredBlock<PanTracksBlock> ALKALI_PAN_TRACKS_HOOF = BLOCKS.registerBlock("alkali_pan_tracks_hoof", PanTracksBlock::new, pan());
    public static final DeferredBlock<PanTracksBlock> ALKALI_PAN_TRACKS_PAW = BLOCKS.registerBlock("alkali_pan_tracks_paw", PanTracksBlock::new, pan());

    /** Blown dust lying still behind a rock, a trunk or a step (see {@link DustDriftBlock}; {@code worldgen/DustDrifts}). Not ground: it lies on it. */
    public static final DeferredBlock<DustDriftBlock> DUST_DRIFT = BLOCKS.registerBlock("dust_drift", DustDriftBlock::new, drift(MapColor.DIRT));

    private static BlockBehaviour.Properties drift(MapColor colour) {
        return BlockBehaviour.Properties.of().mapColor(colour).strength(0.1F).sound(SoundType.SAND).noCollission().replaceable().pushReaction(PushReaction.DESTROY);
    }

    private static BlockBehaviour.Properties red() {
        return BlockBehaviour.Properties.of().mapColor(MapColor.TERRACOTTA_ORANGE).strength(0.6F).sound(SoundType.GRAVEL);
    }

    private static BlockBehaviour.Properties pan() {
        return BlockBehaviour.Properties.of().mapColor(MapColor.SAND).strength(0.8F).sound(SoundType.GRAVEL);
    }

    /** The earths' carved slopes (the framework's soil ramps, in each earth's paint). */
    public static final DeferredBlock<SoilRampBlock> RED_EARTH_RAMP = ramp("red_earth_ramp", RED_EARTH);
    public static final DeferredBlock<SoilRampBlock> OCHRE_EARTH_RAMP = ramp("ochre_earth_ramp", OCHRE_EARTH);
    public static final DeferredBlock<SoilRampBlock> STONY_EARTH_RAMP = ramp("stony_earth_ramp", STONY_EARTH);
    public static final DeferredBlock<SoilRampBlock> DUST_EARTH_RAMP = ramp("dust_earth_ramp", DUST_EARTH);
    public static final DeferredBlock<SoilRampBlock> HARDPAN_FLAT_RAMP = ramp("hardpan_flat_ramp", HARDPAN_FLAT);
    public static final DeferredBlock<SoilRampBlock> HARDPAN_CRACKED_RAMP = ramp("hardpan_cracked_ramp", HARDPAN_CRACKED);
    public static final DeferredBlock<SoilRampBlock> PEBBLE_GRIT_RAMP = ramp("pebble_grit_ramp", PEBBLE_GRIT);
    public static final DeferredBlock<SoilRampBlock> STEPPE_GRIT_RAMP = BLOCKS.registerBlock("steppe_grit_ramp", SoilRampBlock::new, pan());
    public static final DeferredBlock<SoilRampBlock> ALKALI_PAN_CLAY_RAMP = ramp("alkali_pan_clay_ramp", ALKALI_PAN_CLAY);
    public static final DeferredBlock<SoilRampBlock> RED_EARTH_PEBBLE_RAMP = BLOCKS.registerBlock("red_earth_pebble_ramp", SoilRampBlock::new, red());
    public static final DeferredBlock<SoilRampBlock> RED_DUST_EARTH_RAMP = BLOCKS.registerBlock("red_dust_earth_ramp", SoilRampBlock::new, red().strength(0.5F).sound(SoundType.SAND));

    /**
     * The grounds from the one lying uppermost down (turf over ochre over stony, dust over pan over red earth, the steppe's
     * gravel over its small stones over its granite, as the pages drew them): where two meet level, the earlier one's ragged
     * edge lies over the later one's top. Only the first six have an edge picture of their own. A dried pan's clay is not among them: it lies a block lower than what is round
     * it, and whoever lays or looks for the lands' open ground ({@code worldgen/DryGroundFeature}) leaves it alone.
     */
    public static List<Block> ranked() {
        return List.of(STRAW_TURF.get(), OCHRE_EARTH.get(), STONY_EARTH.get(), DUST_EARTH.get(), HARDPAN_FLAT.get(), STEPPE_GRIT.get(),
                HARDPAN_CRACKED.get(), PEBBLE_GRIT.get(), RED_EARTH.get(), RED_EARTH_PEBBLE.get(), RED_DUST_EARTH.get(), RED_DUST_TRACKS.get(), BEDROCK_PAVEMENT.get());
    }

    /** Whether this is one of the deadwood flats' own bare grounds. */
    public static boolean onFlats(BlockState state) {
        return state.is(DUST_EARTH.get()) || state.is(HARDPAN_FLAT.get()) || state.is(HARDPAN_CRACKED.get()) || state.is(PEBBLE_GRIT.get());
    }

    /** Whether this is bare ground of the red thornveld that its plume grass takes root in (its hollows' dust is trodden too often). */
    public static boolean openRed(BlockState state) {
        return state.is(RED_EARTH.get()) || state.is(RED_EARTH_PEBBLE.get()) || state.is(OCHRE_EARTH.get());
    }

    /** Whether this is the ground the red thornveld's dust gets up from: its pebbly trails and its hollows (no other land has these blocks). */
    public static boolean redDusty(BlockState state) {
        return state.is(RED_EARTH_PEBBLE.get()) || state.is(RED_DUST_EARTH.get()) || state.is(RED_DUST_TRACKS.get());
    }

    /** Whether this is the thornveld's red clay, which steams in the sun after rain. */
    public static boolean redClay(BlockState state) {
        return redDusty(state) || state.is(RED_EARTH.get());
    }

    /** Whether this is the floor of a dried pan, printed or not. */
    public static boolean driedPan(BlockState state) {
        return state.is(ALKALI_PAN_CLAY.get()) || state.getBlock() instanceof PanTracksBlock;
    }

    private GroundBlocks() {
    }

    private static DeferredBlock<SoilRampBlock> ramp(String name, DeferredBlock<Block> soil) {
        // Its soil's strength and sound, read when the blocks are made (the soil is signed up just above).
        return BLOCKS.registerBlock(name, SoilRampBlock::new, soil == HARDPAN_FLAT || soil == HARDPAN_CRACKED || soil == PEBBLE_GRIT || soil == ALKALI_PAN_CLAY ? pan()
                : soil == STONY_EARTH
                ? BlockBehaviour.Properties.of().mapColor(MapColor.DIRT).strength(0.8F).sound(SoundType.GRAVEL)
                : BlockBehaviour.Properties.of().mapColor(soil == RED_EARTH ? MapColor.TERRACOTTA_ORANGE : MapColor.TERRACOTTA_YELLOW)
                        .strength(soil == RED_EARTH ? 0.6F : 0.5F).sound(SoundType.GRAVEL));
    }

    /** Which ramp each ground is carved into; called once the blocks exist (the mod's common setup). */
    public static void signUpRamps() {
        SoilRamps.signUp(STRAW_TURF.get(), SoilRamps.DIRT); // a carved slope shows the soil under the turf, as grass does
        SoilRamps.signUp(STEPPE_TURF.get(), SoilRamps.DIRT);
        SoilRamps.signUp(RED_EARTH.get(), RED_EARTH_RAMP);
        SoilRamps.signUp(RED_EARTH_PEBBLE.get(), RED_EARTH_PEBBLE_RAMP);
        SoilRamps.signUp(RED_DUST_EARTH.get(), RED_DUST_EARTH_RAMP);
        SoilRamps.signUp(RED_DUST_TRACKS.get(), RED_DUST_EARTH_RAMP);
        SoilRamps.signUp(OCHRE_EARTH.get(), OCHRE_EARTH_RAMP);
        SoilRamps.signUp(STONY_EARTH.get(), STONY_EARTH_RAMP);
        SoilRamps.signUp(DUST_EARTH.get(), DUST_EARTH_RAMP);
        SoilRamps.signUp(HARDPAN_FLAT.get(), HARDPAN_FLAT_RAMP);
        SoilRamps.signUp(HARDPAN_CRACKED.get(), HARDPAN_CRACKED_RAMP);
        SoilRamps.signUp(PEBBLE_GRIT.get(), PEBBLE_GRIT_RAMP);
        SoilRamps.signUp(STEPPE_GRIT.get(), STEPPE_GRIT_RAMP);
        SoilRamps.signUp(ALKALI_PAN_CLAY.get(), ALKALI_PAN_CLAY_RAMP);
        SoilRamps.signUp(ALKALI_PAN_TRACKS_HOOF.get(), ALKALI_PAN_CLAY_RAMP);
        SoilRamps.signUp(ALKALI_PAN_TRACKS_PAW.get(), ALKALI_PAN_CLAY_RAMP);
        RootBlocks.signUpRamps();
    }

    /** Loads the class, so the blocks above are signed up with the rest. */
    static void init() {
    }
}
