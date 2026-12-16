package com.antcolonies.savanna.registry;

import static com.antcolonies.savanna.registry.SavannaBlocks.BLOCKS;

import com.antcolonies.savanna.block.steppe.BerryShrubBlock;
import com.antcolonies.savanna.block.steppe.GraniteLichenBlock;
import com.antcolonies.savanna.block.steppe.RainPlantBlock;
import com.antcolonies.savanna.block.steppe.SilverBushmanGrassBlock;

import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.neoforge.registries.DeferredBlock;

/**
 * The rocky steppe's plants ({@code docs/plans/rocky-steppe.md}, step 3; Neon's {@code docs/handoff/rocky_steppe_biome.md}), but for its aloe and
 * its sansevieria, which are rows of {@code block/flats/FlatsPlant}. New land lays them with {@code worldgen/SteppeFloraFeature}.
 */
public final class SteppeFloraBlocks {
    public static final DeferredBlock<RainPlantBlock.ResurrectionBush> RESURRECTION_BUSH = BLOCKS.registerBlock("resurrection_bush", RainPlantBlock.ResurrectionBush::new,
            plant().randomTicks().noLootTable());
    public static final DeferredBlock<RainPlantBlock.RainLily> RAIN_LILY = BLOCKS.registerBlock("kopje_rain_lily", RainPlantBlock.RainLily::new,
            plant().randomTicks().noLootTable());
    public static final DeferredBlock<BerryShrubBlock> BERRY_SHRUB = BLOCKS.registerBlock("kopje_berry_shrub", BerryShrubBlock::new,
            plant().randomTicks().noLootTable());
    public static final DeferredBlock<GraniteLichenBlock> GRANITE_LICHEN = BLOCKS.registerBlock("granite_lichen", GraniteLichenBlock::new,
            plant().sound(SoundType.GLOW_LICHEN).replaceable().noLootTable());
    public static final DeferredBlock<SilverBushmanGrassBlock> SILVER_BUSHMAN_GRASS = BLOCKS.registerBlock("silver_bushman_grass", SilverBushmanGrassBlock::new,
            plant().replaceable());

    private static BlockBehaviour.Properties plant() {
        return BlockBehaviour.Properties.of().mapColor(MapColor.PLANT).instabreak().sound(SoundType.GRASS).noCollission().noOcclusion()
                .pushReaction(PushReaction.DESTROY).isSuffocating((s, l, p) -> false).isViewBlocking((s, l, p) -> false);
    }

    private SteppeFloraBlocks() {
    }

    /** Loads the class, so the blocks above are signed up with the rest. */
    static void init() {
    }
}
