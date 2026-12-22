package com.antcolonies.savanna.registry;

import static com.antcolonies.savanna.registry.SavannaBlocks.BLOCKS;

import com.antcolonies.savanna.block.bush.PlantGuardBlock;
import com.antcolonies.savanna.block.lily.ImpalaLilyBlock;
import com.antcolonies.savanna.block.lily.LilyYoungBlock;
import com.antcolonies.savanna.block.lily.RiverLilyBlock;

import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.neoforge.registries.DeferredBlock;

/**
 * The savanna lilies ({@code docs/plans/lilies-and-moth.md}, step 2): the river lily (the crimson flag) and the impala
 * lily, each grown with its guards, young, and sprout or seedling. Their models, sheets and data are written by
 * {@code tools/savanna_lilies.py game}. No block items: {@code /antcolonies bush river_lily | impala_lily <stage>} puts
 * one down, the corm and the seed plant them ({@link SavannaItems#RIVER_LILY_CORM}, {@link SavannaItems#IMPALA_LILY_SEED}).
 */
public final class LilyBlocks {
    private static BlockBehaviour.Properties soft(SoundType sound) {
        return BlockBehaviour.Properties.of().mapColor(MapColor.PLANT).instabreak().sound(sound).noCollission().noOcclusion()
                .pushReaction(PushReaction.DESTROY).isSuffocating((s, l, p) -> false).isViewBlocking((s, l, p) -> false);
    }

    /** The grown river lily's root block, drawing the whole clump: broken at once, walked through. */
    public static final DeferredBlock<RiverLilyBlock> RIVER_LILY = BLOCKS.registerBlock("river_lily", RiverLilyBlock::new,
            soft(SoundType.GRASS).randomTicks());
    /** Its guard over it (where its spikes reach). */
    public static final DeferredBlock<PlantGuardBlock> RIVER_LILY_GUARD = BLOCKS.registerBlock("river_lily_guard",
            p -> new PlantGuardBlock(p, false), soft(SoundType.GRASS).noLootTable());
    public static final DeferredBlock<LilyYoungBlock> RIVER_LILY_YOUNG = BLOCKS.registerBlock("river_lily_young",
            p -> new LilyYoungBlock(RIVER_LILY, "young", p), soft(SoundType.GRASS).randomTicks().noLootTable());
    public static final DeferredBlock<LilyYoungBlock> RIVER_LILY_SPROUT = BLOCKS.registerBlock("river_lily_sprout",
            p -> new LilyYoungBlock(RIVER_LILY, "sprout", p), soft(SoundType.GRASS).randomTicks().noLootTable());

    /** The grown impala lily's root block, drawing the whole plant: its trunk a post (the block's collision), woody. */
    public static final DeferredBlock<ImpalaLilyBlock> IMPALA_LILY = BLOCKS.registerBlock("impala_lily", ImpalaLilyBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.PLANT).strength(0.5F).sound(SoundType.AZALEA).noOcclusion()
                    .randomTicks().pushReaction(PushReaction.DESTROY).isSuffocating((s, l, p) -> false)
                    .isViewBlocking((s, l, p) -> false));
    /** Its guards in the blocks its crown reaches (as hard as the plant: breaking one breaks the plant). */
    public static final DeferredBlock<PlantGuardBlock> IMPALA_LILY_GUARD = BLOCKS.registerBlock("impala_lily_guard",
            p -> new PlantGuardBlock(p, false), BlockBehaviour.Properties.of().mapColor(MapColor.PLANT).strength(0.5F)
                    .sound(SoundType.AZALEA).noCollission().noOcclusion().noLootTable().pushReaction(PushReaction.DESTROY)
                    .isSuffocating((s, l, p) -> false).isViewBlocking((s, l, p) -> false));
    public static final DeferredBlock<LilyYoungBlock> IMPALA_LILY_YOUNG = BLOCKS.registerBlock("impala_lily_young",
            p -> new LilyYoungBlock(IMPALA_LILY, "young", p), soft(SoundType.AZALEA).randomTicks().noLootTable());
    public static final DeferredBlock<LilyYoungBlock> IMPALA_LILY_SEEDLING = BLOCKS.registerBlock("impala_lily_seedling",
            p -> new LilyYoungBlock(IMPALA_LILY, "seedling", p), soft(SoundType.GRASS).randomTicks().noLootTable());

    private LilyBlocks() {
    }

    /** Loads the class, so the blocks above are signed up with the rest. */
    static void init() {
    }
}
