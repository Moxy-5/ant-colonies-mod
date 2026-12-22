package com.antcolonies.savanna.registry;

import static com.antcolonies.savanna.registry.SavannaBlocks.BLOCKS;

import com.antcolonies.block.SoilRampBlock;
import com.antcolonies.block.SoilRamps;
import com.antcolonies.savanna.block.ground.StrawTurfBlock;

import java.util.List;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.neoforge.registries.DeferredBlock;

/**
 * The dry savanna's ground (the drylands, step 2, {@code docs/plans/dry-savanna.md}; the looks the user approved on
 * the page "The Drylands: the New Blocks"): the straw turf and three bare earths. All four are soil: in
 * {@code minecraft:dirt} (plants root, animals walk and lie on them as on dirt), dug by the colonies
 * ({@code colonyframework:diggable}) and with a shovel. Their files are written by {@code python tools/drylands_game.py
 * ground}; where one ground meets a lower-ranked one level with it, its ragged edge is drawn over the lower one
 * ({@code client/GroundEdgeModel}).
 */
public final class GroundBlocks {
    /** The dry savanna's grass block, straw gold (see {@link StrawTurfBlock}). Breaks to dirt. */
    public static final DeferredBlock<StrawTurfBlock> STRAW_TURF = BLOCKS.registerBlock("straw_turf", StrawTurfBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.SAND).randomTicks().strength(0.6F).sound(SoundType.GRASS));
    /** Bare red earth: the hard red soil of the openings in the turf. */
    public static final DeferredBlock<Block> RED_EARTH = BLOCKS.registerSimpleBlock("red_earth",
            BlockBehaviour.Properties.of().mapColor(MapColor.TERRACOTTA_ORANGE).strength(0.6F).sound(SoundType.GRAVEL));
    /** Worn ochre earth: the trodden rim where turf thins out into bare ground. */
    public static final DeferredBlock<Block> OCHRE_EARTH = BLOCKS.registerSimpleBlock("ochre_earth",
            BlockBehaviour.Properties.of().mapColor(MapColor.TERRACOTTA_YELLOW).strength(0.5F).sound(SoundType.GRAVEL));
    /** Stony earth: thin soil full of small stones, on rises and rock feet. A little harder to dig. */
    public static final DeferredBlock<Block> STONY_EARTH = BLOCKS.registerSimpleBlock("stony_earth",
            BlockBehaviour.Properties.of().mapColor(MapColor.DIRT).strength(0.8F).sound(SoundType.GRAVEL));

    /** The earths' carved slopes (the framework's soil ramps, in each earth's paint). */
    public static final DeferredBlock<SoilRampBlock> RED_EARTH_RAMP = ramp("red_earth_ramp", RED_EARTH);
    public static final DeferredBlock<SoilRampBlock> OCHRE_EARTH_RAMP = ramp("ochre_earth_ramp", OCHRE_EARTH);
    public static final DeferredBlock<SoilRampBlock> STONY_EARTH_RAMP = ramp("stony_earth_ramp", STONY_EARTH);

    /**
     * The grounds from the one lying uppermost down (turf over ochre over stony over red, as the page drew them): where
     * two meet level, the earlier one's ragged edge lies over the later one's top.
     */
    public static List<Block> ranked() {
        return List.of(STRAW_TURF.get(), OCHRE_EARTH.get(), STONY_EARTH.get(), RED_EARTH.get());
    }

    private GroundBlocks() {
    }

    private static DeferredBlock<SoilRampBlock> ramp(String name, DeferredBlock<Block> soil) {
        // Its soil's strength and sound, read when the blocks are made (the soil is signed up just above).
        return BLOCKS.registerBlock(name, SoilRampBlock::new, soil == STONY_EARTH
                ? BlockBehaviour.Properties.of().mapColor(MapColor.DIRT).strength(0.8F).sound(SoundType.GRAVEL)
                : BlockBehaviour.Properties.of().mapColor(soil == RED_EARTH ? MapColor.TERRACOTTA_ORANGE : MapColor.TERRACOTTA_YELLOW)
                        .strength(soil == RED_EARTH ? 0.6F : 0.5F).sound(SoundType.GRAVEL));
    }

    /** Which ramp each ground is carved into; called once the blocks exist (the mod's common setup). */
    public static void signUpRamps() {
        SoilRamps.signUp(STRAW_TURF.get(), SoilRamps.DIRT); // a carved slope shows the soil under the turf, as grass does
        SoilRamps.signUp(RED_EARTH.get(), RED_EARTH_RAMP);
        SoilRamps.signUp(OCHRE_EARTH.get(), OCHRE_EARTH_RAMP);
        SoilRamps.signUp(STONY_EARTH.get(), STONY_EARTH_RAMP);
    }

    /** Loads the class, so the blocks above are signed up with the rest. */
    static void init() {
    }
}
