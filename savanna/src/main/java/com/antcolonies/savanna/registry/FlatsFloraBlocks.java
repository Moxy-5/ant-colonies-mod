package com.antcolonies.savanna.registry;

import static com.antcolonies.savanna.registry.SavannaBlocks.BLOCKS;

import java.util.LinkedHashMap;
import java.util.Map;

import com.antcolonies.savanna.block.flats.DesertRoseBlock;
import com.antcolonies.savanna.block.flats.FlatsPlant;
import com.antcolonies.savanna.block.flats.FlatsPlantBlock;
import com.antcolonies.savanna.block.flats.MudCrustBlock;
import com.antcolonies.savanna.block.flats.SaltLickBlock;

import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.neoforge.registries.DeferredBlock;

/**
 * The deadwood flats' plants and pan finds (Neon's pack, {@code docs/handoff/deadwood_flats_flora_and_logs.md};
 * {@code docs/plans/deadwood-flats.md}, "The flats' plants and pan finds"): the three plants of {@link FlatsPlant}, the salt lick,
 * the curled mud plates and the desert rose. New land lays them with {@code worldgen/FlatsFloraFeature}.
 */
public final class FlatsFloraBlocks {
    private static final Map<String, DeferredBlock<FlatsPlantBlock>> PLANTS = new LinkedHashMap<>();

    static {
        for (FlatsPlant plant : FlatsPlant.ALL) {
            PLANTS.put(plant.id(), BLOCKS.registerBlock(plant.id(), p -> new FlatsPlantBlock(plant, p),
                    BlockBehaviour.Properties.of().mapColor(MapColor.PLANT).instabreak().sound(SoundType.GRASS).noCollission().noOcclusion().randomTicks()
                            .pushReaction(PushReaction.DESTROY).isSuffocating((s, l, p) -> false).isViewBlocking((s, l, p) -> false).noLootTable()));
        }
    }

    public static final DeferredBlock<SaltLickBlock> ALKALI_SALT_LICK = BLOCKS.registerBlock("alkali_salt_lick", SaltLickBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.QUARTZ).strength(1.0F).sound(SoundType.CALCITE).noOcclusion().pushReaction(PushReaction.DESTROY));
    public static final DeferredBlock<MudCrustBlock> MUD_CRUST_PLATES = BLOCKS.registerBlock("mud_crust_plates", MudCrustBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.SAND).instabreak().sound(SoundType.DECORATED_POT).noCollission().noOcclusion()
                    .pushReaction(PushReaction.DESTROY));
    public static final DeferredBlock<DesertRoseBlock> DESERT_ROSE = BLOCKS.registerBlock("desert_rose", DesertRoseBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.TERRACOTTA_WHITE).strength(1.0F).sound(SoundType.AMETHYST_CLUSTER).noOcclusion()
                    .pushReaction(PushReaction.DESTROY));

    public static DeferredBlock<FlatsPlantBlock> of(FlatsPlant plant) {
        return PLANTS.get(plant.id());
    }

    private FlatsFloraBlocks() {
    }

    /** Loads the class, so the blocks above are signed up with the rest. */
    static void init() {
    }
}
