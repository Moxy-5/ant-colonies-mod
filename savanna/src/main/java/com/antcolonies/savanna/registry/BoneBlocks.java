package com.antcolonies.savanna.registry;

import static com.antcolonies.savanna.registry.SavannaBlocks.BLOCKS;

import com.antcolonies.savanna.block.LitterBlock;
import com.antcolonies.savanna.block.bone.BuffaloRibcageBlock;
import com.antcolonies.savanna.block.bone.BuffaloSkullBlock;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.neoforge.registries.DeferredBlock;

/**
 * The deadwood flats' sun-bleached bones (Neon's kit, {@code docs/handoff/deadwood_flats_biome.md} 2D;
 * {@code docs/plans/deadwood-flats.md}, step 3): what is left of the buffalo that walked to a pan and found it dry. New
 * land lays them by the dried pans and a few far between ({@code worldgen/BonesFeature}).
 */
public final class BoneBlocks {
    public static final DeferredBlock<BuffaloSkullBlock> BUFFALO_SKULL = BLOCKS.registerBlock("buffalo_skull", BuffaloSkullBlock::new, bone(1.0F));
    public static final DeferredBlock<BuffaloRibcageBlock> BUFFALO_RIBCAGE = BLOCKS.registerBlock("buffalo_ribcage", BuffaloRibcageBlock::new, bone(1.0F));
    /** Loose bones (three pictures, turned by the place), which everything walks over. */
    public static final DeferredBlock<LitterBlock> SAVANNA_BONES_SCATTER = BLOCKS.registerBlock("savanna_bones_scatter",
            p -> new LitterBlock(p, Block.box(1, 0, 1, 15, 4, 15)), bone(0.3F).noCollission());

    private BoneBlocks() {
    }

    private static BlockBehaviour.Properties bone(float hardness) {
        return BlockBehaviour.Properties.of().mapColor(MapColor.SAND).strength(hardness).sound(SoundType.BONE_BLOCK).noOcclusion()
                .pushReaction(PushReaction.DESTROY);
    }

    /** Loads the class, so the blocks above are signed up with the rest. */
    static void init() {
    }
}
