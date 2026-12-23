package com.antcolonies.savanna.registry;

import static com.antcolonies.savanna.registry.SavannaBlocks.BLOCKS;

import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.TransparentBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.neoforged.neoforge.registries.DeferredBlock;

/** The driver ants' living curtain's own block ({@code docs/plans/driver-ants-game/curtain-game.md}). */
public final class CurtainBlocks {
    /** Glass without Minecraft's white frame, which would run right across the nest behind it. Otherwise glass in every way. */
    public static final DeferredBlock<TransparentBlock> CLEAR_GLASS = BLOCKS.registerBlock("clear_glass", TransparentBlock::new,
            BlockBehaviour.Properties.ofFullCopy(Blocks.GLASS));

    private CurtainBlocks() {
    }

    /** Loads the class, so the block above is signed up with the rest. */
    static void init() {
    }
}
