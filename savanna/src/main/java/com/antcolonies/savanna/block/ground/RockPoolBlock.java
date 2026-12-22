package com.antcolonies.savanna.block.ground;

import com.antcolonies.colony.LandReady;
import java.util.ArrayList;
import java.util.List;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;

/**
 * The floor of a gnamma, a rain pool worn into bare granite ({@code docs/plans/rocky-steppe.md}, step 2): real ones lie on every kopje and
 * hold the only water for miles. The pool is the hollow over it, one block deep. Rain falling into a dry one fills it with real water, and after
 * some days without rain it has dried up again, the whole pool at once (Minecraft's water fills itself in again from the blocks beside it). The one
 * rule for every rock pool, on a kopje's terrace or in the flat rock of the ground. The weather is asked of the world itself: it is no season.
 */
public class RockPoolBlock extends Block {
    /** The most floor blocks one pool is read to have. */
    private static final int MOST = 48;
    /** A block is ticked about every 1,365 ticks, so a full pool dries in about two and a half days without rain. My pick. */
    private static final int DRIES_ONE_IN = 44;

    public RockPoolBlock(BlockBehaviour.Properties properties) {
        super(properties);
    }

    @Override
    protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        BlockPos over = pos.above();
        BlockState in = level.getBlockState(over);
        boolean rain = level.isRainingAt(over.above());
        if (in.isAir() && rain) {
            fill(level, pos, true);
        } else if (in.getFluidState().isSourceOfType(Fluids.WATER) && !rain && random.nextInt(DRIES_ONE_IN) == 0
                && random.nextInt(floor(level, pos).size()) == 0) { // (a wide pool is ticked more often: it must not dry sooner)
            fill(level, pos, false);
        }
    }

    /** Fills the pool this floor is part of, or dries it up; how many blocks of it changed. */
    public static int fill(ServerLevel level, BlockPos pos, boolean wet) {
        int changed = 0;
        List<BlockPos> floor = floor(level, pos);
        for (BlockPos p : floor) {
            BlockPos over = p.above();
            BlockState in = level.getBlockState(over);
            if (wet ? in.isAir() || in.is(Blocks.WATER) && !in.getFluidState().isSource() : in.is(Blocks.WATER)) {
                level.setBlock(over, (wet ? Blocks.WATER : Blocks.AIR).defaultBlockState(), Block.UPDATE_CLIENTS);
                changed++;
            }
        }
        if (!wet) { // what floated on it (a lily pad, a lotus) is told, now that no water is left to run back in (review R21-59)
            for (BlockPos p : floor) {
                BlockPos on = p.above(2);
                BlockState was = level.getBlockState(on);
                Block.updateOrDestroy(was, was.updateShape(Direction.DOWN, level.getBlockState(p.above()), level, on, p.above()), level, on, Block.UPDATE_ALL);
            }
        }
        return changed;
    }

    /** All the floor blocks of the pool this one is part of, in loaded land. */
    public static List<BlockPos> floor(ServerLevel level, BlockPos pos) {
        List<BlockPos> out = new ArrayList<>(List.of(pos.immutable()));
        for (int i = 0; i < out.size() && out.size() < MOST; i++) {
            for (Direction way : Direction.Plane.HORIZONTAL) {
                BlockPos next = out.get(i).relative(way);
                if (!out.contains(next) && LandReady.at(level, next) && level.getBlockState(next).getBlock() instanceof RockPoolBlock) {
                    out.add(next);
                }
            }
        }
        return out;
    }
}
