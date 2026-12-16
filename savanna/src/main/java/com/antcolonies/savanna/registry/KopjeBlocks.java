package com.antcolonies.savanna.registry;

import static com.antcolonies.savanna.registry.SavannaBlocks.BLOCKS;

import com.antcolonies.savanna.block.kopje.CaveRootBlock;
import com.antcolonies.savanna.block.kopje.CaveSeepCurtainBlock;
import com.antcolonies.savanna.block.kopje.GrottoFernBlock;
import com.antcolonies.savanna.block.kopje.RockArtBlock;
import com.antcolonies.savanna.block.kopje.RockGongBlock;
import com.antcolonies.savanna.block.kopje.SaltCrustBlock;
import com.antcolonies.savanna.block.kopje.SaltPillarBlock;
import com.antcolonies.savanna.block.kopje.SaltVeinBlock;
import com.antcolonies.savanna.block.kopje.SeepCressBlock;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.CarpetBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.properties.NoteBlockInstrument;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.neoforge.registries.DeferredBlock;

/**
 * The kopjes' shelters and shallow Kopje Caverns ({@code docs/plans/rocky-steppe.md}, steps 5 and 7;
 * Neon's grotto kit, wonders, and cavern blocks).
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

    /** Step 7: Shallow Kopje Caverns signature blocks (Neon's Pass 4 + Seep-Cress). */
    public static final DeferredBlock<Block> TRAVERTINE_RIMSTONE = BLOCKS.registerBlock("travertine_rimstone", Block::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.SAND).instrument(NoteBlockInstrument.BASEDRUM).requiresCorrectToolForDrops()
                    .strength(1.25F, 4.5F).sound(SoundType.CALCITE));
    public static final DeferredBlock<SlabBlock> TRAVERTINE_RIMSTONE_SLAB = BLOCKS.registerBlock("travertine_rimstone_slab", SlabBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.SAND).instrument(NoteBlockInstrument.BASEDRUM).requiresCorrectToolForDrops()
                    .strength(1.25F, 4.5F).sound(SoundType.CALCITE));
    public static final DeferredBlock<Block> WET_TRAVERTINE = BLOCKS.registerBlock("wet_travertine", Block::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.TERRACOTTA_LIGHT_GRAY).instrument(NoteBlockInstrument.BASEDRUM).requiresCorrectToolForDrops()
                    .strength(1.25F, 4.5F).sound(SoundType.CALCITE));
    public static final DeferredBlock<SaltPillarBlock> SALT_PILLAR = BLOCKS.registerBlock("kopje_salt_pillar", SaltPillarBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.TERRACOTTA_WHITE).instrument(NoteBlockInstrument.BASEDRUM).requiresCorrectToolForDrops()
                    .strength(1.0F, 3.0F).sound(SoundType.CALCITE).noOcclusion());
    public static final DeferredBlock<SaltCrustBlock> SALT_CRUST = BLOCKS.registerBlock("kopje_salt_crust", SaltCrustBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.TERRACOTTA_WHITE).requiresCorrectToolForDrops()
                    .strength(0.5F, 1.5F).sound(SoundType.CALCITE).noOcclusion().pushReaction(PushReaction.DESTROY));
    public static final DeferredBlock<CaveSeepCurtainBlock> CAVE_SEEP_CURTAIN = BLOCKS.registerBlock("cave_seep_curtain", CaveSeepCurtainBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.SAND).noCollission().noOcclusion().strength(0.3F).sound(SoundType.CALCITE)
                    .pushReaction(PushReaction.DESTROY));
    public static final DeferredBlock<SeepCressBlock> SEEP_CRESS = BLOCKS.registerBlock("seep_cress", SeepCressBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.PLANT).instabreak().sound(SoundType.GRASS).noCollission().noOcclusion().replaceable()
                    .pushReaction(PushReaction.DESTROY));

    private KopjeBlocks() {
    }

    /** Loads the class, so the blocks above are signed up with the rest. */
    static void init() {
    }
}
