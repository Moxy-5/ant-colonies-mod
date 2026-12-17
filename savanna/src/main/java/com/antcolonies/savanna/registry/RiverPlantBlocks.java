package com.antcolonies.savanna.registry;

import static com.antcolonies.savanna.registry.SavannaBlocks.BLOCKS;

import com.antcolonies.savanna.block.river.CreviceFernBlock;
import com.antcolonies.savanna.block.river.QuiverAloeBlock;
import com.antcolonies.savanna.block.river.RestioReedBlock;
import com.antcolonies.savanna.block.river.SpearTorchBlock;

import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.neoforge.registries.DeferredBlock;

/**
 * The highland rivers' small plants ({@code docs/plans/highland.md}, step 7): Neon's quiver aloe, spear torch, restio reed and crevice fern;
 * their models, pictures and drops by {@code node tools/river_plants.js game}. New land lays them with {@code worldgen/HighlandPlantFeature}.
 * No termite food.
 */
public final class RiverPlantBlocks {
    public static final DeferredBlock<QuiverAloeBlock> QUIVER_ALOE = BLOCKS.registerBlock("quiver_aloe", QuiverAloeBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.SAND).strength(1.0F).sound(SoundType.WOOD).noOcclusion().randomTicks()
                    .pushReaction(PushReaction.DESTROY).isSuffocating((s, l, p) -> false).isViewBlocking((s, l, p) -> false));
    public static final DeferredBlock<SpearTorchBlock> SPEAR_TORCH = BLOCKS.registerBlock("spear_torch", SpearTorchBlock::new, plant());
    public static final DeferredBlock<RestioReedBlock> RESTIO_REED = BLOCKS.registerBlock("restio_reed", RestioReedBlock::new, plant());
    public static final DeferredBlock<CreviceFernBlock> CREVICE_FERN = BLOCKS.registerBlock("crevice_fern", CreviceFernBlock::new, plant());

    private static BlockBehaviour.Properties plant() {
        return BlockBehaviour.Properties.of().mapColor(MapColor.PLANT).instabreak().sound(SoundType.GRASS).noCollission().noOcclusion()
                .pushReaction(PushReaction.DESTROY).isSuffocating((s, l, p) -> false).isViewBlocking((s, l, p) -> false);
    }

    private RiverPlantBlocks() {
    }

    /** Loads the class, so the blocks above are signed up with the rest. */
    static void init() {
    }
}
