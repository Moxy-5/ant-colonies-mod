package com.antcolonies.savanna.registry;

import static com.antcolonies.savanna.registry.SavannaBlocks.BLOCKS;

import com.antcolonies.savanna.block.hole.TreeHoleBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.neoforge.registries.DeferredBlock;

/**
 * The tree hole (the tree holes' plan {@code docs/plans/tree-holes.md}, step 1): a hole in a tree's trunk, two blocks.
 * Put by {@code /antcolonies trees hole} for now (the trees open their own in step 2); no item. Wood to break (an axe's,
 * the trunk's hardness), giving nothing.
 */
public final class TreeHoleBlocks {
    public static final DeferredBlock<TreeHoleBlock> TREE_HOLE = BLOCKS.registerBlock("tree_hole", TreeHoleBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).strength(2.0F).sound(SoundType.WOOD).noOcclusion()
                    .noLootTable().pushReaction(PushReaction.BLOCK));

    private TreeHoleBlocks() {
    }

    /** Loads the class, so the block above is signed up with the rest. */
    static void init() {
    }
}
