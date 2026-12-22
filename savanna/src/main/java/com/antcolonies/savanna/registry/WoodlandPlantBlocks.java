package com.antcolonies.savanna.registry;

import static com.antcolonies.savanna.registry.SavannaBlocks.BLOCKS;

import java.util.LinkedHashMap;
import java.util.Map;

import com.antcolonies.savanna.block.bush.PlantGuardBlock;
import com.antcolonies.savanna.block.lily.GrownLilyBlock;
import com.antcolonies.savanna.block.lily.LilyYoungBlock;
import com.antcolonies.savanna.block.plant.BlueNileLotusBlock;
import com.antcolonies.savanna.block.plant.HornedMelonBlock;
import com.antcolonies.savanna.block.plant.WoodlandBushBlock;
import com.antcolonies.savanna.block.plant.WoodlandBushYoungBlock;
import com.antcolonies.savanna.block.plant.WoodlandFlowerBlock;
import com.antcolonies.savanna.block.plant.WoodlandPlant;

import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.neoforge.registries.DeferredBlock;

/**
 * Neon's woodland plants ({@code docs/plans/woodland-color.md}, step 2), one set of blocks for each row of
 * {@link WoodlandPlant}: its grown block (drawing the whole plant), its guard, its young look and its sprout. Their
 * models, sheets and data are Neon's ({@code tools/woodland_flowers.js}, {@code tools/woodland_plants.js}). No block
 * items: {@code /antcolonies bush <plant> <stage>} puts one down, its seed plants it.
 */
public final class WoodlandPlantBlocks {
    /** A plant's blocks. */
    public record PlantBlocks(DeferredBlock<? extends GrownLilyBlock> grown, DeferredBlock<PlantGuardBlock> guard,
            DeferredBlock<? extends LilyYoungBlock> young, DeferredBlock<? extends LilyYoungBlock> sprout) {
    }

    private static final Map<String, PlantBlocks> ALL = new LinkedHashMap<>();

    private static BlockBehaviour.Properties flower() {
        return BlockBehaviour.Properties.of().mapColor(MapColor.PLANT).instabreak().sound(SoundType.GRASS).noCollission()
                .noOcclusion().pushReaction(PushReaction.DESTROY).isSuffocating((s, l, p) -> false).isViewBlocking((s, l, p) -> false);
    }

    /** As the raisin bush's: breaks in a moment, walked into (and slowed), its guards invisible. */
    private static BlockBehaviour.Properties bush() {
        return BlockBehaviour.Properties.of().mapColor(MapColor.PLANT).strength(0.3F).sound(SoundType.SWEET_BERRY_BUSH)
                .noCollission().noOcclusion().pushReaction(PushReaction.DESTROY).isSuffocating((s, l, p) -> false)
                .isViewBlocking((s, l, p) -> false);
    }

    static {
        for (WoodlandPlant plant : WoodlandPlant.ALL) {
            String id = plant.id();
            if (plant.bush()) {
                DeferredBlock<WoodlandBushBlock> grown = BLOCKS.registerBlock(id, p -> new WoodlandBushBlock(plant, p),
                        bush().randomTicks().noLootTable());
                ALL.put(id, new PlantBlocks(grown,
                        BLOCKS.registerBlock(id + "_guard", p -> new PlantGuardBlock(p, true), bush().noLootTable()),
                        BLOCKS.registerBlock(id + "_young", p -> new WoodlandBushYoungBlock(grown, "young", p),
                                bush().instabreak().randomTicks().noLootTable()),
                        BLOCKS.registerBlock(id + "_sprout", p -> new WoodlandBushYoungBlock(grown, "sprout", p),
                                bush().instabreak().randomTicks().noLootTable())));
            } else {
                DeferredBlock<WoodlandFlowerBlock> grown = BLOCKS.registerBlock(id, p -> new WoodlandFlowerBlock(plant, p),
                        flower().randomTicks().noLootTable());
                ALL.put(id, new PlantBlocks(grown,
                        BLOCKS.registerBlock(id + "_guard", p -> new PlantGuardBlock(p, false), flower().noLootTable()),
                        BLOCKS.registerBlock(id + "_young", p -> new LilyYoungBlock(grown, "young", p),
                                flower().randomTicks().noLootTable()),
                        BLOCKS.registerBlock(id + "_sprout", p -> new LilyYoungBlock(grown, "sprout", p),
                                flower().randomTicks().noLootTable())));
            }
        }
    }

    /*
     * The two odd ones (the plan's step 4), each its own block and guard: the blue Nile lotus on still water, the horned
     * melon's vine (its sprout a stage of its own block). Walked and swum through.
     */
    public static final DeferredBlock<BlueNileLotusBlock> LOTUS = BLOCKS.registerBlock(BlueNileLotusBlock.ID, BlueNileLotusBlock::new,
            flower().randomTicks().noLootTable());
    public static final DeferredBlock<PlantGuardBlock> LOTUS_GUARD = BLOCKS.registerBlock(BlueNileLotusBlock.ID + "_guard",
            p -> new PlantGuardBlock(p, false), flower().noLootTable());
    public static final DeferredBlock<HornedMelonBlock> MELON = BLOCKS.registerBlock(HornedMelonBlock.ID, HornedMelonBlock::new,
            flower().randomTicks().noLootTable());
    public static final DeferredBlock<PlantGuardBlock> MELON_GUARD = BLOCKS.registerBlock(HornedMelonBlock.ID + "_guard",
            p -> new PlantGuardBlock(p, false), flower().noLootTable());

    /** A plant's blocks. */
    public static PlantBlocks of(WoodlandPlant plant) {
        return ALL.get(plant.id());
    }

    /** Every plant's blocks, in the table's order. */
    public static Iterable<PlantBlocks> all() {
        return ALL.values();
    }

    private WoodlandPlantBlocks() {
    }

    /** Loads the class, so the blocks above are signed up with the rest. */
    static void init() {
    }
}
