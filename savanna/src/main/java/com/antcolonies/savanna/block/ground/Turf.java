package com.antcolonies.savanna.block.ground;

import com.antcolonies.registry.ModTags;
import com.antcolonies.savanna.registry.GroundBlocks;
import com.antcolonies.savanna.worldgen.DryGround;
import com.antcolonies.savanna.worldgen.DryGroundFeature;
import com.antcolonies.savanna.worldgen.Drylands;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.QuartPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BiomeTags;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.biome.Biome;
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
     * Wears the turf of one column down to bare earth, what grows on it gone with it: the topmost turf from {@code off} blocks over
     * {@code at} to twice as many under it. Nothing where there is none.
     */
    public static void wear(LevelAccessor level, BlockPos at, int off, BlockState earth, int flags) {
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (int y = at.getY() + off; y >= at.getY() - 2 * off; y--) {
            if (!is(level.getBlockState(p.set(at.getX(), y, at.getZ())))) {
                continue;
            }
            for (int up = 2; up >= 1; up--) { // (the tuft on it, its upper half first)
                BlockState over = level.getBlockState(p.set(at.getX(), y + up, at.getZ()));
                if (!over.isAir() && over.canBeReplaced() && over.getFluidState().isEmpty()) {
                    level.setBlock(p, Blocks.AIR.defaultBlockState(), flags);
                }
            }
            level.setBlock(p.set(at.getX(), y, at.getZ()), earth, flags);
            return;
        }
    }

    /**
     * The turf that grows at {@code pos}: straw turf where new land lays it (savanna land dry enough, by the one rule,
     * {@link DryGround#straw}), Minecraft's grass block everywhere else. On the deadwood flats, in the red thornveld and on the rocky steppe, where
     * most ground has no turf, the bare ground that lies there ({@link DryGround#kind}, {@link DryGround#thornveld}, {@link DryGround#steppe}).
     */
    public static BlockState of(LevelReader level, BlockPos pos) {
        if (!(level instanceof ServerLevelAccessor world)) {
            return Blocks.GRASS_BLOCK.defaultBlockState();
        }
        // A land's name is looked for up to 2 blocks off. While new land is made those may lie in a chunk that is not made yet,
        // which stops the game (BUGS 656: a pan's grazed edge at the last blocks it may touch): there, the spot's own chunk says.
        Holder<Biome> land = level instanceof ServerLevel ? level.getBiome(pos)
                : level.getNoiseBiome(QuartPos.fromBlock(pos.getX()), QuartPos.fromBlock(pos.getY()), QuartPos.fromBlock(pos.getZ()));
        if (land.is(BiomeTags.IS_SAVANNA)) {
            ServerLevel server = world.getLevel();
            if (land.is(Drylands.DEADWOOD_FLATS)) {
                DryGround.Kind kind = DryGround.kind(server.getSeed(), pos.getX(), pos.getZ(), 1, Drylands.intoFlats(server, pos));
                if (kind.flats()) {
                    return DryGroundFeature.earth(kind);
                }
            }
            if (land.is(Drylands.RED_THORNVELD)) {
                DryGround.Kind kind = DryGround.thornveld(server.getSeed(), pos.getX(), pos.getZ(), 1, Drylands.intoThornveld(server, pos));
                if (kind != DryGround.Kind.TURF) {
                    return DryGroundFeature.earth(kind);
                }
            }
            if (land.is(Drylands.ROCKY_STEPPE)) {
                DryGround.Kind kind = DryGround.steppe(server.getSeed(), pos.getX(), pos.getZ(), 1, Drylands.intoSteppe(server, pos));
                return kind == DryGround.Kind.TURF ? GroundBlocks.STEPPE_TURF.get().defaultBlockState()
                        : DryGroundFeature.earth(kind == DryGround.Kind.PAVEMENT ? DryGround.Kind.STEPPE : kind); // (soil is asked for, not rock)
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
