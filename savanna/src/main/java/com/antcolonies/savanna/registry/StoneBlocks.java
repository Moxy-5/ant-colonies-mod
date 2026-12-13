package com.antcolonies.savanna.registry;

import static com.antcolonies.savanna.registry.SavannaBlocks.BLOCKS;

import com.antcolonies.savanna.block.LitterBlock;
import com.antcolonies.savanna.block.stone.BoulderBlock;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.neoforge.registries.DeferredBlock;

/**
 * The drylands' stone (Neon's kit, {@code docs/handoff/deadwood_flats_biome.md} 2B; the user, 2026-12-13: "add neons
 * rocks and boulders to the drylands"): the warm savanna stone and its slab to build with, the pieces boulders are made
 * of, and the loose cobbles. New land lays them in the dry savanna ({@code worldgen/BoulderFeature}). Rock, not soil:
 * a pickaxe's, and no colony digs it.
 */
public final class StoneBlocks {
    /** Savanna stone: what a boulder is inside and under the ground. */
    public static final DeferredBlock<Block> SAVANNA_STONE = BLOCKS.registerSimpleBlock("savanna_stone", stone());
    public static final DeferredBlock<SlabBlock> SAVANNA_STONE_SLAB = BLOCKS.registerBlock("savanna_stone_slab", SlabBlock::new, stone());
    /** A piece of a boulder over the ground (see {@link BoulderBlock}). */
    public static final DeferredBlock<BoulderBlock> SAVANNA_BOULDER = BLOCKS.registerBlock("savanna_boulder", BoulderBlock::new, stone());
    /** Loose stones on the ground (three pictures turned four ways by the place), which everything walks over. */
    public static final DeferredBlock<LitterBlock> SAVANNA_COBBLES = BLOCKS.registerBlock("savanna_cobbles", p -> new LitterBlock(p, Block.box(1, 0, 1, 15, 5, 15)),
            BlockBehaviour.Properties.of().mapColor(MapColor.STONE).strength(0.3F).sound(SoundType.STONE).noCollission().noOcclusion()
                    .pushReaction(PushReaction.DESTROY));

    private StoneBlocks() {
    }

    private static BlockBehaviour.Properties stone() {
        return BlockBehaviour.Properties.of().mapColor(MapColor.STONE).requiresCorrectToolForDrops().strength(1.5F, 6.0F).sound(SoundType.STONE);
    }

    /** Loads the class, so the blocks above are signed up with the rest. */
    static void init() {
    }
}
