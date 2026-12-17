package com.antcolonies.savanna.registry;

import static com.antcolonies.savanna.registry.SavannaBlocks.BLOCKS;

import java.util.List;
import java.util.function.Function;

import org.jetbrains.annotations.Nullable;

import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.block.AcaciaLeavesBlock;
import com.antcolonies.savanna.block.GrownLimbBlock;
import com.antcolonies.savanna.block.HangingLeafBlock;
import com.antcolonies.savanna.block.LitterBlock;
import com.antcolonies.savanna.block.RockSeedlingBlock;
import com.antcolonies.savanna.block.TreeSeedlingBlock;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FireBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.neoforge.registries.DeferredBlock;

/**
 * The blocks of the rocky steppe's two trees ({@code docs/plans/rocky-steppe.md}, step 4), the corkwood (<i>Commiphora</i>)
 * and the red-leaved rock fig (<i>Ficus ingens</i>): each tree's wood whole of quarter-block cubes, its leaves, and what they
 * give. No termite food (no source found; the termites are not touched).
 */
public final class SteppeTreeBlocks {
    /** One tree's blocks. */
    public record Kind(DeferredBlock<GrownLimbBlock> limb, DeferredBlock<? extends AcaciaLeavesBlock> leaves, DeferredBlock<? extends TreeSeedlingBlock> seedling,
                       DeferredBlock<RotatedPillarBlock> log, DeferredBlock<RotatedPillarBlock> deadWood, DeferredBlock<Block> planks,
                       DeferredBlock<LitterBlock> fallenBranch) {
    }

    /** What a rock fig's seedling grows on besides soil: the stone of the kopjes (real: figs take root in the cracks of rock). */
    public static final TagKey<Block> ROOTS_IN_ROCK = TagKey.create(Registries.BLOCK, ResourceLocation.fromNamespaceAndPath(SavannaMod.MODID, "rock_fig_roots_in"));

    public static final Kind CORKWOOD = kind("corkwood", MapColor.TERRACOTTA_ORANGE, MapColor.TERRACOTTA_GREEN, false, null);
    public static final Kind ROCK_FIG = kind("rock_fig", MapColor.TERRACOTTA_WHITE, MapColor.PLANT, true, null);
    /** The leaves hanging singly under a rock fig's crown. */
    public static final DeferredBlock<HangingLeafBlock> ROCK_FIG_DRAPE = BLOCKS.registerBlock("rock_fig_drape", HangingLeafBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.PLANT).instabreak().noCollission().noOcclusion().sound(SoundType.GRASS).ignitedByLava()
                    .pushReaction(PushReaction.DESTROY).noLootTable());

    private SteppeTreeBlocks() {
    }

    /** {@code leaves}: how its leaf block is made, where it is one of its own (null: the plain one). */
    static Kind kind(String name, MapColor bark, MapColor leaf, boolean onRock, @Nullable Function<BlockBehaviour.Properties, ? extends AcaciaLeavesBlock> leaves) {
        BlockBehaviour.Properties seedling = BlockBehaviour.Properties.of().mapColor(MapColor.PLANT).noCollission().instabreak().sound(SoundType.GRASS).pushReaction(PushReaction.DESTROY);
        return new Kind(
                BLOCKS.registerBlock(name + "_limb", GrownLimbBlock::new, wood(bark, 1.5F).noOcclusion().dynamicShape().forceSolidOn()
                        .isSuffocating((s, l, p) -> false).isViewBlocking((s, l, p) -> false).isRedstoneConductor((s, l, p) -> false).pushReaction(PushReaction.BLOCK)),
                BLOCKS.registerBlock(name + "_leaves", leaves != null ? leaves : p -> new AcaciaLeavesBlock(false, p), AcaciaBlocks.leaves(leaf)),
                onRock ? BLOCKS.registerBlock(name + "_seedling", RockSeedlingBlock::new, seedling) : BLOCKS.registerBlock(name + "_seedling", TreeSeedlingBlock::new, seedling),
                BLOCKS.registerBlock(name + "_log", RotatedPillarBlock::new, wood(bark, 2.0F)),
                BLOCKS.registerBlock(name + "_dead_wood", RotatedPillarBlock::new, wood(MapColor.COLOR_LIGHT_GRAY, 2.0F)),
                BLOCKS.registerBlock(name + "_planks", Block::new, wood(bark, 2.0F).strength(2.0F, 3.0F)),
                BLOCKS.registerBlock(name + "_fallen_branch", p -> new LitterBlock(p, Block.box(1, 0, 2, 15, 4, 14)),
                        wood(MapColor.COLOR_LIGHT_GRAY, 0.2F).noCollission().noOcclusion().pushReaction(PushReaction.DESTROY)));
    }

    private static BlockBehaviour.Properties wood(MapColor colour, float hardness) {
        return BlockBehaviour.Properties.of().mapColor(colour).strength(hardness).sound(SoundType.WOOD).ignitedByLava();
    }

    /** As the shepherd's tree: a standing tree passes a fire on but never burns away. */
    static void setFlammable() {
        FireBlock fire = (FireBlock) Blocks.FIRE;
        List<Kind> kinds = new java.util.ArrayList<>(List.of(CORKWOOD, ROCK_FIG));
        kinds.addAll(RiverTreeBlocks.ALL);
        for (Kind kind : kinds) {
            fire.setFlammable(kind.limb().get(), 5, 0);
            fire.setFlammable(kind.leaves().get(), 30, 0);
            fire.setFlammable(kind.log().get(), 5, 5);
            fire.setFlammable(kind.deadWood().get(), 5, 5);
            fire.setFlammable(kind.planks().get(), 5, 20);
            fire.setFlammable(kind.fallenBranch().get(), 30, 60);
        }
    }

    /** Loads the class, so the blocks above are signed up with the rest. */
    static void init() {
    }
}
