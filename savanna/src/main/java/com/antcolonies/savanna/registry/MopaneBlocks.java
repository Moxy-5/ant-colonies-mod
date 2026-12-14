package com.antcolonies.savanna.registry;

import static com.antcolonies.savanna.registry.SavannaBlocks.BLOCKS;

import com.antcolonies.savanna.block.LeafLitterBlock;
import com.antcolonies.savanna.block.LitterBlock;
import com.antcolonies.savanna.block.MistletoeBlock;
import com.antcolonies.savanna.block.MopaneLeavesBlock;
import com.antcolonies.savanna.block.MopaneWoodBlock;
import com.antcolonies.savanna.block.RubbedLogBlock;
import com.antcolonies.savanna.block.TreeSeedlingBlock;
import com.antcolonies.savanna.block.TwigsBlock;

import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FireBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.neoforge.common.util.DeferredSoundType;
import net.neoforged.neoforge.registries.DeferredBlock;

/**
 * The mopane of the red thornveld and what lies and grows on it ({@code docs/plans/red-thornveld.md}, step 2; its looks Neon's,
 * {@code docs/handoff/red_thornveld_biome.md} on {@code neon/studio}): whole blocks, as Minecraft's own trees. Its leaves'
 * models and its data are written by {@code python tools/drylands_game.py mopane}. None of it is termite food: mopane is among the
 * woods termites leave alone, and nothing here is in their food tags.
 */
public final class MopaneBlocks {
    /** Its trunk, with rings on a cut end. */
    public static final DeferredBlock<RotatedPillarBlock> LOG = BLOCKS.registerBlock("mopane_log", RotatedPillarBlock::new, wood(2.0F, MapColor.COLOR_BROWN));
    /** Its boughs, bark all round; also its burnt wood. */
    public static final DeferredBlock<MopaneWoodBlock> WOOD = BLOCKS.registerBlock("mopane_wood", MopaneWoodBlock::new, wood(2.0F, MapColor.COLOR_BROWN));
    /**
     * What the dry leaves and the twigs on the ground sound like: whoever walks over them crunches (with the tag {@code minecraft:inside_step_sound_blocks}, or the bare earth under
     * them would be heard), players and animals alike.
     */
    private static final SoundType DRY_LEAVES = new DeferredSoundType(1, 1, SavannaSounds.LITTER_BREAK, SavannaSounds.LITTER_STEP, SavannaSounds.LITTER_BREAK, SavannaSounds.LITTER_STEP, SavannaSounds.LITTER_BREAK),
            DRY_TWIGS = new DeferredSoundType(1, 1, () -> SoundEvents.WOOD_BREAK, SavannaSounds.LITTER_STEP, () -> SoundEvents.WOOD_PLACE, () -> SoundEvents.WOOD_HIT, SavannaSounds.LITTER_BREAK);
    /** The two lowest blocks of a trunk beside a dust hollow. */
    public static final DeferredBlock<RubbedLogBlock> LOG_RUBBED = BLOCKS.registerBlock("mopane_log_rubbed", RubbedLogBlock::new, wood(2.0F, MapColor.TERRACOTTA_ORANGE));
    public static final DeferredBlock<RotatedPillarBlock> DEAD_WOOD = BLOCKS.registerBlock("mopane_dead_wood", RotatedPillarBlock::new, wood(2.0F, MapColor.STONE));
    public static final DeferredBlock<Block> PLANKS = BLOCKS.registerBlock("mopane_planks", Block::new, wood(2.0F, MapColor.TERRACOTTA_ORANGE).strength(2.0F, 3.0F));
    public static final DeferredBlock<MopaneLeavesBlock> LEAVES = BLOCKS.registerBlock("mopane_leaves", MopaneLeavesBlock::new, AcaciaBlocks.leaves(MapColor.COLOR_ORANGE).randomTicks());
    /** Its seedling: planted, it goes into the tree book and grows up ({@link TreeSeedlingBlock}). */
    public static final DeferredBlock<TreeSeedlingBlock> SEEDLING = BLOCKS.registerBlock("mopane_seedling", TreeSeedlingBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.PLANT).noCollission().instabreak().sound(SoundType.GRASS).pushReaction(PushReaction.DESTROY));
    /** A grey branch lying round a dead one. */
    public static final DeferredBlock<LitterBlock> FALLEN_BRANCH = BLOCKS.registerBlock("mopane_fallen_branch",
            p -> new LitterBlock(p, Block.box(1, 0, 2, 15, 4, 14)), wood(0.2F, MapColor.STONE).noCollission().noOcclusion().pushReaction(PushReaction.DESTROY));
    /** The carpet of fallen leaves under a grove; built over as grass is. */
    public static final DeferredBlock<LeafLitterBlock> LEAF_LITTER = BLOCKS.registerBlock("mopane_leaf_litter", LeafLitterBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_ORANGE).replaceable().noCollission().instabreak().sound(DRY_LEAVES).ignitedByLava().pushReaction(PushReaction.DESTROY));
    /** Twigs lying on the thornveld's ground. */
    public static final DeferredBlock<TwigsBlock> TWIGS = BLOCKS.registerBlock("thornveld_twigs", TwigsBlock::new,
            wood(0.1F, MapColor.COLOR_BROWN).sound(DRY_TWIGS).noCollission().noOcclusion().pushReaction(PushReaction.DESTROY));
    public static final DeferredBlock<MistletoeBlock> MISTLETOE = BLOCKS.registerBlock("matchstick_mistletoe", MistletoeBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.PLANT).noCollission().noOcclusion().instabreak().randomTicks().sound(SoundType.AZALEA_LEAVES).ignitedByLava()
                    .pushReaction(PushReaction.DESTROY));

    private MopaneBlocks() {
    }

    private static BlockBehaviour.Properties wood(float hardness, MapColor colour) {
        return BlockBehaviour.Properties.of().mapColor(colour).strength(hardness).sound(SoundType.WOOD).ignitedByLava();
    }

    /** Whether a block is a standing or lying mopane's wood, living, dead or burnt. */
    public static boolean isWood(BlockState state) {
        return state.is(LOG.get()) || state.is(WOOD.get()) || state.is(LOG_RUBBED.get()) || state.is(DEAD_WOOD.get());
    }

    /** Whether a block turns into burnt mopane wood beside a fire (the burnt wood itself only changes its look). */
    public static boolean chars(Block block) {
        return block == LOG.get() || block == LOG_RUBBED.get() || block == DEAD_WOOD.get();
    }

    /** As the acacias: a tree's wood and leaves catch a fire and pass it on but never burn away (they char and scorch, {@code tree/TreeFire}). */
    static void setFlammable() {
        FireBlock fire = (FireBlock) Blocks.FIRE;
        fire.setFlammable(LOG.get(), 5, 0);
        fire.setFlammable(WOOD.get(), 5, 0);
        fire.setFlammable(LOG_RUBBED.get(), 5, 0);
        fire.setFlammable(DEAD_WOOD.get(), 5, 0);
        fire.setFlammable(LEAVES.get(), 30, 0);
        fire.setFlammable(PLANKS.get(), 5, 20);
        fire.setFlammable(FALLEN_BRANCH.get(), 30, 60);
        fire.setFlammable(LEAF_LITTER.get(), 60, 100);
        fire.setFlammable(TWIGS.get(), 60, 60);
        fire.setFlammable(MISTLETOE.get(), 15, 60);
    }

    /** Loads the class, so the blocks above are signed up with the rest. */
    static void init() {
    }
}
