package com.antcolonies.savanna.registry;

import static com.antcolonies.savanna.registry.SavannaBlocks.BLOCKS;

import com.antcolonies.savanna.block.LeadwoodLimbBlock;
import com.antcolonies.savanna.block.HollowLogBlock;
import com.antcolonies.savanna.block.LitterBlock;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.neoforge.registries.DeferredBlock;

/**
 * The dead leadwoods of the deadwood flats (Neon's kit, {@code docs/handoff/deadwood_flats_biome.md}; {@code
 * docs/plans/deadwood-flats.md}, step 2): the trees' own wood in quarter-block cubes, a whole block of it to build with,
 * and the stumps and bark lying round them. The hardest wood of the savanna and no insect's food, so it is in no tag or
 * list of what termites eat; fire does not take it (my pick: the flats hold nothing to burn).
 */
public final class LeadwoodBlocks {
    /** A tree's wood (see {@link LeadwoodLimbBlock}); as the acacias' limbs, "forced solid": the height maps stop on it. */
    public static final DeferredBlock<LeadwoodLimbBlock> LIMB = BLOCKS.registerBlock("leadwood_limb", LeadwoodLimbBlock::new,
            wood(3.0F).noOcclusion().dynamicShape().forceSolidOn().isSuffocating((s, l, p) -> false).isViewBlocking((s, l, p) -> false)
                    .isRedstoneConductor((s, l, p) -> false).pushReaction(PushReaction.BLOCK));
    /** A block of leadwood: what a thick piece of a tree gives, to build with and to burn (a very long fire, as the real wood's). */
    public static final DeferredBlock<RotatedPillarBlock> DEAD_WOOD = BLOCKS.registerBlock("leadwood_dead_wood", RotatedPillarBlock::new, wood(4.0F));
    public static final DeferredBlock<LitterBlock> DEAD_STUMP = BLOCKS.registerBlock("leadwood_dead_stump",
            p -> new LitterBlock(p, Block.box(2, 0, 2, 14, 14, 14)), wood(3.0F).noOcclusion().pushReaction(PushReaction.DESTROY));
    public static final DeferredBlock<LitterBlock> BARK_CURLS = BLOCKS.registerBlock("leadwood_bark_curls",
            p -> new LitterBlock(p, Block.box(1, 0, 2, 15, 2, 14)), BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_LIGHT_GRAY).strength(0.1F)
                    .sound(SoundType.WOOD).noCollission().noOcclusion().pushReaction(PushReaction.DESTROY));

    /** A short bough broken off a dead tree, lying in quarter cubes of the tree's own bark; everything walks over it. */
    public static final DeferredBlock<LitterBlock> BROKEN_BOUGH = BLOCKS.registerBlock("leadwood_broken_bough",
            p -> new LitterBlock(p, Block.box(1, 0, 1, 15, 4, 15)), BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_LIGHT_GRAY).strength(0.4F)
                    .sound(SoundType.WOOD).noCollission().noOcclusion().pushReaction(PushReaction.DESTROY));
    /** Neon's slender hollow silver log, five blocks long. Rotten through: a falling tree crushes it. */
    public static final DeferredBlock<HollowLogBlock> HOLLOW_LOG = BLOCKS.registerBlock("silver_hollow_log", HollowLogBlock::new,
            wood(1.2F).noOcclusion().isSuffocating((s, l, p) -> false).isViewBlocking((s, l, p) -> false).isRedstoneConductor((s, l, p) -> false)
                    .pushReaction(PushReaction.DESTROY));

    private LeadwoodBlocks() {
    }

    private static BlockBehaviour.Properties wood(float hardness) {
        return BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_LIGHT_GRAY).strength(hardness).sound(SoundType.WOOD);
    }

    /** Loads the class, so the blocks above are signed up with the rest. */
    static void init() {
    }
}
