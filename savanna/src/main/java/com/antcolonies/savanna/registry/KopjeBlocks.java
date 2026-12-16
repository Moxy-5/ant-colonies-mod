package com.antcolonies.savanna.registry;

import static com.antcolonies.savanna.registry.SavannaBlocks.BLOCKS;

import com.antcolonies.savanna.block.kopje.CaveRootBlock;
import com.antcolonies.savanna.block.kopje.GrottoFernBlock;
import com.antcolonies.savanna.block.kopje.RockArtBlock;
import com.antcolonies.savanna.block.kopje.RockGongBlock;
import com.antcolonies.savanna.block.kopje.SaltVeinBlock;

import net.minecraft.world.level.block.CarpetBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.properties.NoteBlockInstrument;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.neoforge.registries.DeferredBlock;

/**
 * The kopjes' shelters ({@code docs/plans/rocky-steppe.md}, step 5; Neon's grotto kit and wonders): the grotto's fig roots, fern, moss and
 * salt, the old rock paintings and the rock gong. New land lays them with each kopje ({@code worldgen/kopje/KopjeThings}).
 */
public final class KopjeBlocks {
    public static final DeferredBlock<RockArtBlock> ROCK_ART = BLOCKS.registerBlock("kopje_rock_art", RockArtBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.TERRACOTTA_RED).noCollission().noOcclusion().strength(0.5F).sound(SoundType.TUFF)
                    .pushReaction(PushReaction.DESTROY).noLootTable());
    public static final DeferredBlock<RockGongBlock> ROCK_GONG = BLOCKS.registerBlock("kopje_rock_gong", RockGongBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.TERRACOTTA_LIGHT_GRAY).instrument(NoteBlockInstrument.BASEDRUM).requiresCorrectToolForDrops()
                    .strength(1.5F, 6.0F).sound(SoundType.STONE).noOcclusion().pushReaction(PushReaction.BLOCK));
    public static final DeferredBlock<CaveRootBlock> CAVE_ROOT = BLOCKS.registerBlock("rock_fig_cave_root", CaveRootBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.TERRACOTTA_WHITE).noCollission().noOcclusion().strength(0.4F).sound(SoundType.ROOTS)
                    .pushReaction(PushReaction.DESTROY));
    public static final DeferredBlock<GrottoFernBlock> GROTTO_FERN = BLOCKS.registerBlock("grotto_fern", GrottoFernBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.PLANT).instabreak().sound(SoundType.GRASS).noCollission().noOcclusion().replaceable()
                    .offsetType(BlockBehaviour.OffsetType.XZ).pushReaction(PushReaction.DESTROY));
    public static final DeferredBlock<CarpetBlock> GROTTO_MOSS = BLOCKS.registerBlock("grotto_moss", CarpetBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_GREEN).strength(0.1F).sound(SoundType.MOSS_CARPET).pushReaction(PushReaction.DESTROY));
    public static final DeferredBlock<SaltVeinBlock> SALT_VEIN = BLOCKS.registerBlock("kopje_salt_vein", SaltVeinBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.TERRACOTTA_WHITE).noCollission().noOcclusion().strength(0.6F).sound(SoundType.CALCITE)
                    .pushReaction(PushReaction.DESTROY).noLootTable());

    private KopjeBlocks() {
    }

    /** Loads the class, so the blocks above are signed up with the rest. */
    static void init() {
    }
}
