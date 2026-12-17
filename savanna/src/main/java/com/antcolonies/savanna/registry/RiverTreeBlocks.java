package com.antcolonies.savanna.registry;

import static com.antcolonies.savanna.registry.SavannaBlocks.BLOCKS;

import java.util.List;

import com.antcolonies.savanna.block.WaterberryLeavesBlock;
import com.antcolonies.savanna.block.WillowDrapeBlock;

import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.neoforge.registries.DeferredBlock;

/**
 * The blocks of the highland rivers' five trees ({@code docs/plans/highland.md}, step 5; Neon's {@code
 * docs/handoff/rocky_steppe_river_groves.md}), made as the corkwood's ({@link SteppeTreeBlocks}). No termite food.
 */
public final class RiverTreeBlocks {
    public static final SteppeTreeBlocks.Kind RIVER_WILLOW = SteppeTreeBlocks.kind("river_willow", MapColor.TERRACOTTA_GRAY, MapColor.TERRACOTTA_LIGHT_GREEN, false, null);
    public static final SteppeTreeBlocks.Kind WATERBERRY = SteppeTreeBlocks.kind("waterberry", MapColor.STONE, MapColor.PLANT, false, WaterberryLeavesBlock::new);
    public static final SteppeTreeBlocks.Kind WILD_OLIVE = SteppeTreeBlocks.kind("wild_olive", MapColor.TERRACOTTA_LIGHT_GRAY, MapColor.TERRACOTTA_GREEN, false, null);
    public static final SteppeTreeBlocks.Kind RIVER_BUSHWILLOW = SteppeTreeBlocks.kind("river_bushwillow", MapColor.COLOR_LIGHT_GRAY, MapColor.GOLD, false, null);
    public static final SteppeTreeBlocks.Kind FEVER_TREE = SteppeTreeBlocks.kind("fever_tree", MapColor.COLOR_YELLOW, MapColor.PLANT, false, null);
    public static final List<SteppeTreeBlocks.Kind> ALL = List.of(RIVER_WILLOW, WATERBERRY, WILD_OLIVE, RIVER_BUSHWILLOW, FEVER_TREE);
    /** The leaves hanging in strings under a willow's crown. */
    public static final DeferredBlock<WillowDrapeBlock> RIVER_WILLOW_DRAPE = BLOCKS.registerBlock("river_willow_drape", WillowDrapeBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.PLANT).instabreak().noCollission().noOcclusion().sound(SoundType.GRASS).ignitedByLava()
                    .pushReaction(PushReaction.DESTROY).noLootTable());

    private RiverTreeBlocks() {
    }

    /** Loads the class, so the blocks above are signed up with the rest. */
    static void init() {
    }
}
