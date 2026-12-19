package com.antcolonies.savanna.client.dust;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.material.FlowingFluid;
import net.minecraft.world.level.material.FluidState;

/**
 * Finds the feet of falling water in a chunk, from its blocks alone: a section of 16 blocks that holds none is passed over at a glance. Nothing of the drawing
 * side of Minecraft in it, so a game test can ask it.
 */
public final class LevelFalls {
    private LevelFalls() {
    }

    private static boolean falls(BlockState state) {
        FluidState fluid = state.getFluidState();
        return fluid.is(FluidTags.WATER) && fluid.hasProperty(FlowingFluid.FALLING) && fluid.getValue(FlowingFluid.FALLING);
    }

    /** Every foot of water falling {@link FallsAir#LEAST} blocks or more in a chunk. */
    public static List<FallsAir.Foot> read(Level level, LevelChunk chunk) {
        List<FallsAir.Foot> out = new ArrayList<>();
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
        LevelChunkSection[] sections = chunk.getSections();
        for (int s = 0; s < sections.length; s++) {
            if (sections[s].hasOnlyAir() || !sections[s].maybeHas(LevelFalls::falls)) {
                continue;
            }
            int bottom = chunk.getSectionYFromSectionIndex(s) << 4;
            for (int i = 0; i < 4096; i++) {
                int dx = i & 15, dz = i >> 4 & 15, dy = i >> 8;
                if (!falls(sections[s].getBlockState(dx, dy, dz))) {
                    continue;
                }
                int x = chunk.getPos().getMinBlockX() + dx, y = bottom + dy, z = chunk.getPos().getMinBlockZ() + dz;
                BlockState under = chunk.getBlockState(at.set(x, y - 1, z));
                if (falls(under)) {
                    continue;
                }
                int drop = 1;
                while (drop < 64 && falls(chunk.getBlockState(at.set(x, y + drop, z)))) {
                    drop++;
                }
                if (drop < FallsAir.LEAST) {
                    continue;
                }
                int wayX = 0, wayZ = 0, beside = 0;
                for (Direction d : Direction.Plane.HORIZONTAL) { // (away from the rock it comes down)
                    at.set(x + d.getStepX(), y + drop - 2, z + d.getStepZ());
                    if (level.getBlockState(at).blocksMotion()) {
                        wayX -= d.getStepX();
                        wayZ -= d.getStepZ();
                    }
                    if (falls(level.getBlockState(at.set(x + d.getStepX(), y, z + d.getStepZ())))) {
                        beside++;
                    }
                }
                boolean pool = under.getFluidState().is(FluidTags.WATER);
                double edge = beside >= 2 ? 1 : beside == 1 ? 0.7 : 0.5; // (a wide fall is strongest in its middle)
                out.add(new FallsAir.Foot(x, pool ? y - 0.11 : y, z, drop, wayX, wayZ, pool, level.canSeeSky(at.set(x, y + drop + 1, z)), edge)); // (over the water that runs out over the lip)
            }
        }
        return out;
    }
}
