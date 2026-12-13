package com.antcolonies.savanna.block.ground;

import com.antcolonies.registry.ModTags;
import com.antcolonies.savanna.registry.GroundBlocks;
import com.antcolonies.savanna.worldgen.DryGround;
import com.antcolonies.savanna.worldgen.DryGroundFeature;
import com.antcolonies.savanna.worldgen.Drylands;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BiomeTags;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/**
 * The one judge of "grass ground" (the drylands, step 2): soil with living grass on its top, which is Minecraft's grass
 * block in most lands and the {@link StrawTurfBlock straw turf} in the dry savanna (the framework's tag {@code colonyframework:turf}).
 * Every place that asks whether ground is grass, or puts grass ground back, asks here, so a land with a turf of its
 * own needs no rule of its own anywhere else.
 */
public final class Turf {
    private Turf() {
    }

    /** Grass ground of any land. */
    public static boolean is(BlockState state) {
        return state.is(ModTags.TURF);
    }

    /**
     * The turf that grows at {@code pos}: straw turf where new land lays it (savanna land dry enough, by the one rule,
     * {@link DryGround#straw}), Minecraft's grass block everywhere else. On the deadwood flats, where no turf grows, the
     * bare ground that lies there ({@link DryGround#kind}).
     */
    public static BlockState of(LevelReader level, BlockPos pos) {
        if (level instanceof ServerLevelAccessor world && level.getBiome(pos).is(BiomeTags.IS_SAVANNA)) {
            ServerLevel server = world.getLevel();
            if (level.getBiome(pos).is(Drylands.DEADWOOD_FLATS)) {
                DryGround.Kind kind = DryGround.kind(server.getSeed(), pos.getX(), pos.getZ(), 1, Drylands.intoFlats(server, pos));
                if (kind.flats()) {
                    return DryGroundFeature.earth(kind);
                }
            }
            if (DryGround.straw(server.getSeed(), pos.getX(), pos.getZ(), Drylands.dryness(server, pos))) {
                return GroundBlocks.STRAW_TURF.get().defaultBlockState();
            }
        }
        return Blocks.GRASS_BLOCK.defaultBlockState();
    }

    /** What is left of {@code state} with its grass gone (dug, trodden or shaded out): dirt under any turf; other ground as it is. */
    public static BlockState bare(BlockState state) {
        return is(state) ? Blocks.DIRT.defaultBlockState() : state;
    }
}
