package com.antcolonies.savanna.registry;

import static com.antcolonies.savanna.registry.SavannaBlocks.BLOCKS;

import com.antcolonies.savanna.block.bush.RaisinBushBlock;
import com.antcolonies.savanna.block.bush.RaisinBushGuardBlock;
import com.antcolonies.savanna.block.bush.RaisinBushShape;
import com.antcolonies.savanna.block.bush.RaisinBushYoungBlock;

import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.neoforge.registries.DeferredBlock;

/**
 * The raisin bush (velvet raisin, Grewia flava; {@code docs/plans/raisin-bush.md}, step 2): the grown bush with its
 * guards, the young bush and the sprout. Their models, sheets and data are written by {@code tools/raisin_bush.py game}.
 * No items: {@code /antcolonies bush raisin <stage>} puts one down; its fruit are items ({@link SavannaItems#RAISIN_BERRIES},
 * {@link SavannaItems#RAISINS}).
 */
public final class RaisinBushBlocks {
    /** The grown bush's root block, drawing the whole bush. Breaks in a moment (a stick or two and its fruit). */
    public static final DeferredBlock<RaisinBushBlock> RAISIN_BUSH = BLOCKS.registerBlock("raisin_bush", RaisinBushBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.PLANT).strength(0.3F).sound(SoundType.SWEET_BERRY_BUSH)
                    .noCollission().noOcclusion().randomTicks().pushReaction(PushReaction.DESTROY)
                    .isSuffocating((s, l, p) -> false).isViewBlocking((s, l, p) -> false));
    /** Its 17 guards: as hard as the bush (breaking one breaks the bush), invisible, breaking to nothing themselves. */
    public static final DeferredBlock<RaisinBushGuardBlock> RAISIN_BUSH_GUARD = BLOCKS.registerBlock("raisin_bush_guard",
            RaisinBushGuardBlock::new, BlockBehaviour.Properties.of().mapColor(MapColor.PLANT).strength(0.3F)
                    .sound(SoundType.SWEET_BERRY_BUSH).noCollission().noOcclusion().noLootTable()
                    .pushReaction(PushReaction.DESTROY).isSuffocating((s, l, p) -> false).isViewBlocking((s, l, p) -> false));
    /** A young bush: one block, knee high, walked through; breaks at once to nothing. */
    public static final DeferredBlock<RaisinBushYoungBlock> RAISIN_BUSH_YOUNG = BLOCKS.registerBlock("raisin_bush_young",
            p -> new RaisinBushYoungBlock(RaisinBushShape.Kind.YOUNG, p), BlockBehaviour.Properties.of().mapColor(MapColor.PLANT)
                    .instabreak().sound(SoundType.SWEET_BERRY_BUSH).noCollission().noOcclusion().randomTicks().noLootTable()
                    .pushReaction(PushReaction.DESTROY).isSuffocating((s, l, p) -> false).isViewBlocking((s, l, p) -> false));
    /** A sprout: a few leaves. */
    public static final DeferredBlock<RaisinBushYoungBlock> RAISIN_BUSH_SPROUT = BLOCKS.registerBlock("raisin_bush_sprout",
            p -> new RaisinBushYoungBlock(RaisinBushShape.Kind.SPROUT, p), BlockBehaviour.Properties.of().mapColor(MapColor.PLANT)
                    .instabreak().sound(SoundType.SWEET_BERRY_BUSH).noCollission().noOcclusion().randomTicks().noLootTable()
                    .pushReaction(PushReaction.DESTROY).isSuffocating((s, l, p) -> false).isViewBlocking((s, l, p) -> false));

    private RaisinBushBlocks() {
    }

    /** Loads the class, so the blocks above are signed up with the rest. */
    static void init() {
    }
}
