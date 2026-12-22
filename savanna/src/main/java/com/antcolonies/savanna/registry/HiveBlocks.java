package com.antcolonies.savanna.registry;

import static com.antcolonies.savanna.registry.SavannaBlocks.BLOCKS;

import com.antcolonies.savanna.block.hive.CavityHiveBlock;
import com.antcolonies.savanna.block.hive.HangingHiveBlock;

import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.neoforge.registries.DeferredBlock;

/**
 * The honey bees' hives (the bees' plan {@code docs/plans/honey-bees-game.md}, stage 1; Neon's models): the hanging comb
 * and the hollow-tree hive in acacia and in baobab bark. Put by {@code /antcolonies hive} and by hand (creative); nothing
 * drops from them yet (the harvest is the plan's stage 5). Their items are in {@link SavannaItems}.
 */
public final class HiveBlocks {
    /** The hanging comb: soft wax, as easy to break as a bee nest. */
    public static final DeferredBlock<HangingHiveBlock> HANGING_HIVE = BLOCKS.registerBlock("hanging_beehive",
            HangingHiveBlock::new, BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_ORANGE).strength(0.3F)
                    .sound(SoundType.HONEY_BLOCK).noOcclusion().noLootTable().pushReaction(PushReaction.DESTROY)
                    .isSuffocating((s, l, p) -> false).isViewBlocking((s, l, p) -> false));
    /** The hollow in an acacia's trunk: wood. */
    public static final DeferredBlock<CavityHiveBlock> ACACIA_CAVITY_HIVE = BLOCKS.registerBlock("cavity_beehive_acacia",
            CavityHiveBlock::new, BlockBehaviour.Properties.of().mapColor(MapColor.TERRACOTTA_GRAY).strength(2.0F)
                    .sound(SoundType.WOOD).noOcclusion().noLootTable().pushReaction(PushReaction.BLOCK));
    /** The hollow in a baobab's trunk: wood. */
    public static final DeferredBlock<CavityHiveBlock> BAOBAB_CAVITY_HIVE = BLOCKS.registerBlock("cavity_beehive_baobab",
            CavityHiveBlock::new, BlockBehaviour.Properties.of().mapColor(MapColor.TERRACOTTA_LIGHT_GRAY).strength(2.0F)
                    .sound(SoundType.WOOD).noOcclusion().noLootTable().pushReaction(PushReaction.BLOCK));

    private HiveBlocks() {
    }

    /** Loads the class, so the blocks above are signed up with the rest. */
    static void init() {
    }
}
