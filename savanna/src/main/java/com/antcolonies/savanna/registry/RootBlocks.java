package com.antcolonies.savanna.registry;

import static com.antcolonies.savanna.registry.SavannaBlocks.BLOCKS;

import com.antcolonies.block.SoilRamps;
import com.antcolonies.savanna.block.TreeRootsBlock;
import com.antcolonies.savanna.block.ground.RootedSoilBlock;

import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.neoforge.registries.DeferredBlock;

import org.jetbrains.annotations.Nullable;

/** The soil under our trees and the thin roots it leaves when it is dug (the user's idea, 2026-12-23; {@code docs/plans/tree-roots.md}). */
public final class RootBlocks {
    public static final DeferredBlock<RootedSoilBlock> ROOTED_DIRT = BLOCKS.registerBlock("savanna_rooted_dirt", RootedSoilBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.DIRT).strength(0.5F).sound(SoundType.ROOTED_DIRT));
    public static final DeferredBlock<RootedSoilBlock> ROOTED_RED_EARTH = BLOCKS.registerBlock("rooted_red_earth", RootedSoilBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.TERRACOTTA_ORANGE).strength(0.6F).sound(SoundType.ROOTED_DIRT));
    public static final DeferredBlock<TreeRootsBlock> TREE_ROOTS = BLOCKS.registerBlock("tree_roots", TreeRootsBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).instabreak().noCollission().noOcclusion().noTerrainParticles().replaceable().ignitedByLava()
                    .sound(SoundType.HANGING_ROOTS).pushReaction(PushReaction.DESTROY));

    private RootBlocks() {
    }

    /** This soil with roots in it; null for what gets none (turf, sand, the flats' hard pans, rock). */
    public static @Nullable BlockState rooted(BlockState soil) {
        if (soil.is(GroundBlocks.RED_EARTH.get()) || soil.is(GroundBlocks.RED_EARTH_PEBBLE.get()) || soil.is(GroundBlocks.RED_DUST_EARTH.get())) {
            return ROOTED_RED_EARTH.get().defaultBlockState();
        }
        return soil.is(Blocks.DIRT) || soil.is(Blocks.COARSE_DIRT) || soil.is(Blocks.ROOTED_DIRT) ? ROOTED_DIRT.get().defaultBlockState() : null;
    }

    /** The same soil turned over, its roots out of it. Any other stays as it is. */
    public static BlockState plain(BlockState soil) {
        return soil.is(ROOTED_RED_EARTH.get()) ? GroundBlocks.RED_EARTH.get().defaultBlockState() : soil.is(ROOTED_DIRT.get()) ? Blocks.DIRT.defaultBlockState() : soil;
    }

    /** Which slope each is carved into ({@link GroundBlocks#signUpRamps}). */
    static void signUpRamps() {
        SoilRamps.signUp(ROOTED_DIRT.get(), SoilRamps.ROOTED_DIRT);
        SoilRamps.signUp(ROOTED_RED_EARTH.get(), GroundBlocks.RED_EARTH_RAMP);
    }

    /** Loads the class, so the blocks above are signed up with the rest. */
    static void init() {
    }
}
