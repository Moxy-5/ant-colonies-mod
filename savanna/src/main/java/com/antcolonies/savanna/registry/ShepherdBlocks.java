package com.antcolonies.savanna.registry;

import static com.antcolonies.savanna.registry.SavannaBlocks.BLOCKS;

import com.antcolonies.savanna.block.AcaciaLeavesBlock;
import com.antcolonies.savanna.block.LitterBlock;
import com.antcolonies.savanna.block.ShepherdLimbBlock;
import com.antcolonies.savanna.block.TreeSeedlingBlock;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FireBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.neoforge.registries.DeferredBlock;

/**
 * The shepherd's tree of the gold grass plains ({@code docs/plans/dry-savanna.md}, "The shepherd's tree"; its looks
 * Neon's, {@code docs/handoff/shepherds_tree.md}): its wood in quarter-block cubes, its leaves as the new acacias', and
 * what its wood gives to build with. Its models and data are written by {@code python tools/drylands_game.py shepherd}.
 */
public final class ShepherdBlocks {
    /** A tree's wood; as the acacias' limbs, "forced solid": the height maps stop on it. */
    public static final DeferredBlock<ShepherdLimbBlock> LIMB = BLOCKS.registerBlock("shepherds_tree_limb", ShepherdLimbBlock::new,
            wood(1.5F).noOcclusion().dynamicShape().forceSolidOn().isSuffocating((s, l, p) -> false).isViewBlocking((s, l, p) -> false)
                    .isRedstoneConductor((s, l, p) -> false).pushReaction(PushReaction.BLOCK));
    public static final DeferredBlock<AcaciaLeavesBlock> LEAVES = BLOCKS.registerBlock("shepherds_tree_leaves", p -> new AcaciaLeavesBlock(false, p),
            AcaciaBlocks.leaves(MapColor.PLANT));
    /** Its seedling: planted, it goes into the tree book and grows up ({@link TreeSeedlingBlock}). */
    public static final DeferredBlock<TreeSeedlingBlock> SEEDLING = BLOCKS.registerBlock("shepherds_tree_seedling", TreeSeedlingBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.PLANT).noCollission().instabreak().sound(SoundType.GRASS).pushReaction(PushReaction.DESTROY));
    /** A log of it: what a thick piece of a living tree gives; and of a dead one, bleached and cracked. */
    public static final DeferredBlock<RotatedPillarBlock> LOG = BLOCKS.registerBlock("shepherds_tree_log", RotatedPillarBlock::new, wood(2.0F));
    public static final DeferredBlock<RotatedPillarBlock> DEAD_WOOD = BLOCKS.registerBlock("shepherds_tree_dead_wood", RotatedPillarBlock::new, wood(2.0F));
    public static final DeferredBlock<Block> PLANKS = BLOCKS.registerBlock("shepherds_tree_planks", Block::new, wood(2.0F).strength(2.0F, 3.0F));
    /** A bleached branch lying round a dead one. */
    public static final DeferredBlock<LitterBlock> FALLEN_BRANCH = BLOCKS.registerBlock("shepherds_tree_fallen_branch",
            p -> new LitterBlock(p, Block.box(1, 0, 2, 15, 4, 14)), wood(0.2F).noCollission().noOcclusion().pushReaction(PushReaction.DESTROY));

    private ShepherdBlocks() {
    }

    private static BlockBehaviour.Properties wood(float hardness) {
        return BlockBehaviour.Properties.of().mapColor(MapColor.SAND).strength(hardness).sound(SoundType.WOOD).ignitedByLava();
    }

    /** Whether a block is a growing shepherd's tree's, its wood or its leaves. */
    public static boolean ofTree(BlockState state) {
        return state.is(LEAVES.get()) || state.is(LIMB.get());
    }

    /** As the acacias: a tree's wood and leaves catch a fire and pass it on but never burn away (they char and scorch, {@code tree/TreeFire}). */
    static void setFlammable() {
        FireBlock fire = (FireBlock) Blocks.FIRE;
        fire.setFlammable(LIMB.get(), 5, 0);
        fire.setFlammable(LEAVES.get(), 30, 0);
        fire.setFlammable(LOG.get(), 5, 5);
        fire.setFlammable(DEAD_WOOD.get(), 5, 5);
        fire.setFlammable(PLANKS.get(), 5, 20);
        fire.setFlammable(FALLEN_BRANCH.get(), 30, 60);
    }

    /** Loads the class, so the blocks above are signed up with the rest. */
    static void init() {
    }
}
