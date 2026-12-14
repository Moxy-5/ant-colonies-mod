package com.antcolonies.savanna.registry;

import static com.antcolonies.savanna.registry.SavannaBlocks.BLOCKS;

import java.util.LinkedHashMap;
import java.util.Map;

import com.antcolonies.savanna.block.thornveld.CreepingPlant;
import com.antcolonies.savanna.block.thornveld.CreepingPlantBlock;
import com.antcolonies.savanna.block.thornveld.TruffleBlock;

import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.neoforge.registries.DeferredBlock;

/**
 * The red thornveld's small finds ({@code docs/plans/red-thornveld.md}, step 4): the tsamma melon and the devil's claw
 * ({@link CreepingPlant}) and the places truffles come up. New land lays them with {@code worldgen/ThornveldFindsFeature}.
 */
public final class ThornveldFindBlocks {
    private static final Map<String, DeferredBlock<CreepingPlantBlock>> PLANTS = new LinkedHashMap<>();

    static {
        for (CreepingPlant plant : CreepingPlant.ALL) {
            PLANTS.put(plant.id(), BLOCKS.registerBlock(plant.id(), p -> new CreepingPlantBlock(plant, p),
                    BlockBehaviour.Properties.of().mapColor(MapColor.PLANT).instabreak().sound(SoundType.GRASS).noCollission().noOcclusion().randomTicks()
                            .pushReaction(PushReaction.DESTROY).noLootTable()));
        }
    }

    public static final DeferredBlock<TruffleBlock> TRUFFLE = BLOCKS.registerBlock("kalahari_truffle_blister", TruffleBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.TERRACOTTA_ORANGE).strength(0.5F).sound(SoundType.ROOTED_DIRT).noCollission().noOcclusion().randomTicks()
                    .pushReaction(PushReaction.DESTROY).noLootTable());

    public static DeferredBlock<CreepingPlantBlock> of(CreepingPlant plant) {
        return PLANTS.get(plant.id());
    }

    private ThornveldFindBlocks() {
    }

    /** Loads the class, so the blocks above are signed up with the rest. */
    static void init() {
    }
}
