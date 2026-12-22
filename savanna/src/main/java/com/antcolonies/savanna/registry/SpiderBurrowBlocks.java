package com.antcolonies.savanna.registry;

import static com.antcolonies.savanna.registry.SavannaBlocks.BLOCKS;

import com.antcolonies.savanna.block.burrow.SpiderBurrowGuardBlock;
import com.antcolonies.savanna.block.burrow.SpiderBurrowMouthBlock;
import com.antcolonies.savanna.block.burrow.SpiderBurrowShaftBlock;
import com.antcolonies.savanna.block.burrow.SpiderDigBlock;
import com.antcolonies.savanna.block.burrow.SpiderSilkBlock;
import com.antcolonies.savanna.block.burrow.SpiderSpoilBlock;

import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.neoforge.registries.DeferredBlock;

/**
 * The king baboon spider's burrow (the hunt plan's part A1, {@code docs/plans/spider-hunt.md}; the look the user approved
 * on its page, 2026-12-03): the mouth with its opening, the shaft under it, the silk threads round it and the invisible
 * guard over the opening; the chamber is the warthogs' shadow air ({@link BurrowBlocks#BURROW_AIR}). No items:
 * {@code /antcolonies spider burrow} lays one, {@code /antcolonies spider dig} one being dug.
 */
public final class SpiderBurrowBlocks {
    /** The grass layer's block with the opening through it. As hard as a grass block; breaks to dirt. */
    public static final DeferredBlock<SpiderBurrowMouthBlock> SPIDER_BURROW_MOUTH = BLOCKS.registerBlock("spider_burrow_mouth",
            SpiderBurrowMouthBlock::new, BlockBehaviour.Properties.of().mapColor(MapColor.GRASS).strength(0.6F)
                    .sound(SoundType.GRASS).noOcclusion().isSuffocating((s, l, p) -> false).isViewBlocking((s, l, p) -> false));
    /** The block under it, open into the chamber. As hard as dirt; breaks to dirt. */
    public static final DeferredBlock<SpiderBurrowShaftBlock> SPIDER_BURROW_SHAFT = BLOCKS.registerBlock("spider_burrow_shaft",
            SpiderBurrowShaftBlock::new, BlockBehaviour.Properties.of().mapColor(MapColor.DIRT).strength(0.5F)
                    .sound(SoundType.GRAVEL).noOcclusion().isSuffocating((s, l, p) -> false).isViewBlocking((s, l, p) -> false));
    /** The threads round the mouth: nothing to bump into, gives way to anything, breaks to nothing. */
    public static final DeferredBlock<SpiderSilkBlock> SPIDER_SILK = BLOCKS.registerBlock("spider_silk", SpiderSilkBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.WOOL).replaceable().noCollission().noOcclusion().strength(0.2F)
                    .sound(SoundType.WOOL).noLootTable().pushReaction(PushReaction.DESTROY)
                    .isSuffocating((s, l, p) -> false).isViewBlocking((s, l, p) -> false));
    /** The guard over the opening: invisible, a wall to route planning only. */
    public static final DeferredBlock<SpiderBurrowGuardBlock> SPIDER_BURROW_GUARD = BLOCKS.registerBlock("spider_burrow_guard",
            SpiderBurrowGuardBlock::new, BlockBehaviour.Properties.of().replaceable().noCollission().noOcclusion().noLootTable()
                    .instabreak().noTerrainParticles().pushReaction(PushReaction.DESTROY)
                    .isSuffocating((s, l, p) -> false).isViewBlocking((s, l, p) -> false));

    /**
     * A burrow being dug (the dig plan's step 4, {@code docs/plans/spider-dig.md}): the mouth's grass, the shaft's earth or
     * the chamber's earth part dug. As hard as dirt; breaks to dirt (and fills the rest of the dig back).
     */
    public static final DeferredBlock<SpiderDigBlock> SPIDER_DIG = BLOCKS.registerBlock("spider_dig", SpiderDigBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.DIRT).strength(0.5F).sound(SoundType.GRAVEL).noOcclusion()
                    .isSuffocating((s, l, p) -> false).isViewBlocking((s, l, p) -> false));
    /** The balls of soil flicked out of a dig: nothing to bump into, gives way to anything, crumbles; breaks to nothing. */
    public static final DeferredBlock<SpiderSpoilBlock> SPIDER_SPOIL = BLOCKS.registerBlock("spider_spoil", SpiderSpoilBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.DIRT).replaceable().noCollission().noOcclusion().strength(0.1F)
                    .sound(SoundType.GRAVEL).noLootTable().pushReaction(PushReaction.DESTROY).randomTicks()
                    .isSuffocating((s, l, p) -> false).isViewBlocking((s, l, p) -> false));

    private SpiderBurrowBlocks() {
    }

    /** Loads the class, so the blocks above are signed up with the rest. */
    static void init() {
    }
}
