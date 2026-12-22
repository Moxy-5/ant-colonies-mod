package com.antcolonies.savanna.registry;

import static com.antcolonies.savanna.registry.SavannaBlocks.BLOCKS;

import com.antcolonies.savanna.block.burrow.BurrowAirBlock;
import com.antcolonies.savanna.block.burrow.SpoilBlock;
import com.antcolonies.savanna.block.burrow.TroddenRampBlock;
import com.antcolonies.savanna.block.burrow.TurfLipBlock;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.neoforge.registries.DeferredBlock;

/**
 * The warthog burrow's blocks (step 2, part A, {@code docs/plans/warthog-game.md}; the look the user approved in the
 * preview, 2026-12-03): the trodden ramps and floor, the turf lip over the mouth, the shadow air inside and the bank's dug
 * earth. No items: new land and the warthogs make them ({@code /antcolonies warthog burrow} to look at one).
 */
public final class BurrowBlocks {
    /** The trench's and tunnel's floor: half-block ramps of trodden, packed earth. As hard as dirt; breaks to dirt. */
    public static final DeferredBlock<TroddenRampBlock> TRODDEN_RAMP = BLOCKS.registerBlock("trodden_ramp", TroddenRampBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.DIRT).strength(0.6F).sound(SoundType.ROOTED_DIRT));
    /** The level floors (the trench's foot, the chamber): a full block of the same packed earth. */
    public static final DeferredBlock<Block> TRODDEN_EARTH = BLOCKS.registerSimpleBlock("trodden_earth",
            BlockBehaviour.Properties.of().mapColor(MapColor.DIRT).strength(0.6F).sound(SoundType.ROOTED_DIRT));
    /** The turf over the mouth: the top half of a grass block. Breaks to dirt. */
    public static final DeferredBlock<TurfLipBlock> TURF_LIP = BLOCKS.registerBlock("turf_lip", TurfLipBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.GRASS).strength(0.6F).sound(SoundType.GRASS).noOcclusion());
    /** The shadow air in the tunnel and chamber. */
    public static final DeferredBlock<BurrowAirBlock> BURROW_AIR = BLOCKS.registerBlock("burrow_air", BurrowAirBlock::new,
            BlockBehaviour.Properties.of().replaceable().noCollission().noOcclusion().noLootTable().instabreak()
                    .isSuffocating((s, l, p) -> false).isViewBlocking((s, l, p) -> false).pushReaction(PushReaction.DESTROY));
    /** The bank's dug earth, in 8 layers. Breaks to nothing (loose earth). */
    public static final DeferredBlock<SpoilBlock> SPOIL = BLOCKS.registerBlock("spoil", SpoilBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.DIRT).strength(0.3F).sound(SoundType.GRAVEL).noOcclusion()
                    .randomTicks().noLootTable().isSuffocating((s, l, p) -> false).isViewBlocking((s, l, p) -> false)
                    .pushReaction(PushReaction.DESTROY));

    private BurrowBlocks() {
    }

    /** Loads the class, so the blocks above are signed up with the rest. */
    static void init() {
    }
}
