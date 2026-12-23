package com.antcolonies.savanna.driver.nest;

import java.util.List;

import com.antcolonies.block.SoilRampBlock;
import com.antcolonies.block.SoilRamps;
import com.antcolonies.cubes.CubeDig;
import com.antcolonies.cubes.CubeMask;
import com.antcolonies.cubes.CutSoils;
import com.antcolonies.savanna.registry.GroundBlocks;

import org.jetbrains.annotations.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/** What the ground of a driver ants' nest says about a job, and changing it. The ground is the truth: nothing here is remembered. */
final class DriverSoil {
    private DriverSoil() {
    }

    /** What stands in the way of a part, as the ground is now. */
    enum State {
        /** Nothing of it is left to dig. */
        DONE,
        /** There is soil to dig. */
        OPEN,
        /** Something they cannot dig lies there: a stone, planks, water. */
        BLOCKED,
        /** That land is not loaded. */
        UNKNOWN
    }

    static State state(ServerLevel level, DriverPlan.Job job) {
        boolean open = false;
        for (int i = 0; i < job.parts().size(); i++) {
            DriverPlan.Part part = job.parts().get(i);
            if (!com.antcolonies.colony.LandReady.at(level, part.block())) {
                return State.UNKNOWN;
            }
            BlockState there = level.getBlockState(part.block());
            boolean slope = i == 0 && job.high() != null;
            if (slope && there.getBlock() instanceof SoilRampBlock) {
                continue;
            }
            if (!slope && (CutSoils.remaining(level, part.block()) & part.cubes()) == 0 && there.getFluidState().isEmpty()) {
                continue;
            }
            if (!DriverSite.isSoil(there)) {
                return State.BLOCKED;
            }
            open = true;
        }
        return open ? State.OPEN : State.DONE;
    }

    /** Digs all of it at once. How many cubes went. */
    static int finish(ServerLevel level, DriverPlan.Job job) {
        if (state(level, job) != State.OPEN) {
            return 0;
        }
        int cubes = 0;
        for (int i = job.high() == null ? 0 : 1; i < job.parts().size(); i++) {
            cubes += take(level, job.parts().get(i));
        }
        if (job.high() != null) {
            cubes += carve(level, job);
        }
        return cubes + crumble(level, job.edges());
    }

    /** A hole in the ground right under what they have dug (a player's, a blast's) is stopped up again after a while, when nobody
     * digs there any more: the way would lead into it. Asked once a second. */
    static void stopUp(ServerLevel level, DriverPlan.Job job) {
        BlockPos under = job.parts().get(0).block().below();
        BlockState there = level.getBlockState(under);
        if (job.kind() == DriverPlan.Kind.BITES || !there.isAir() && !(there.canBeReplaced() && there.getFluidState().isEmpty())
                || level.random.nextInt(30) != 0 || level.hasNearbyAlivePlayer(under.getX() + 0.5, under.getY() + 0.5, under.getZ() + 0.5, 4.0)) {
            return;
        }
        BlockState soil = Blocks.DIRT.defaultBlockState();
        for (Direction side : Direction.values()) {
            BlockPos by = under.relative(side);
            if (side != Direction.UP && DriverSite.isSoil(level.getBlockState(by))) {
                soil = loose(CutSoils.soilAt(level, by));
                break;
            }
        }
        level.setBlock(under, soil, Block.UPDATE_ALL);
        com.antcolonies.cubes.GroundVersions.mark(level, under);
    }

    /** A slope that is broken away (a player, a blast) is trodden up again, if the ground under it is sound: only in empty air
     * (never over a torch or a sign), and not while a player is by or anybody stands in it. */
    static boolean mend(ServerLevel level, DriverPlan.Job job) {
        BlockPos at = job.parts().get(0).block(), under = at.below();
        if (job.high() == null || !level.getBlockState(at).isAir() || !DriverSite.isFree(level, at.above())
                || !level.getBlockState(under).isCollisionShapeFullBlock(level, under)
                || level.hasNearbyAlivePlayer(at.getX() + 0.5, at.getY() + 0.5, at.getZ() + 0.5, 4.0)
                || !level.getEntitiesOfClass(net.minecraft.world.entity.LivingEntity.class, new net.minecraft.world.phys.AABB(at)).isEmpty()) {
            return false;
        }
        level.setBlock(at, ramp(DriverSite.isSoil(level.getBlockState(under)) ? loose(CutSoils.soilAt(level, under)) : Blocks.DIRT.defaultBlockState(), job.high()), Block.UPDATE_ALL);
        com.antcolonies.cubes.GroundVersions.mark(level, at);
        return true;
    }

    static int take(ServerLevel level, DriverPlan.Part part) {
        return CubeDig.dig(level, null, part.block(), part.cubes(), null, null, CubeDig.NO_VERSION).cubes();
    }

    static int crumble(ServerLevel level, List<DriverPlan.Part> edges) {
        int cubes = 0;
        for (DriverPlan.Part part : edges) {
            if (DriverSite.isSoil(level.getBlockState(part.block()))) {
                cubes += take(level, part);
            }
        }
        return cubes;
    }

    /** The slope's block is trodden smooth: what is left of its steps caves in and it becomes a ramp. The cubes that went. */
    static int carve(ServerLevel level, DriverPlan.Job job) {
        DriverPlan.Part part = job.parts().get(0);
        BlockState there = level.getBlockState(part.block());
        if (there.getBlock() instanceof SoilRampBlock || !DriverSite.isSoil(there)) {
            return 0;
        }
        int left = CubeMask.count(CutSoils.remaining(level, part.block()) & part.cubes());
        BlockState soil = CutSoils.soilAt(level, part.block());
        level.setBlock(part.block(), ramp(soil, job.high()), Block.UPDATE_ALL);
        com.antcolonies.cubes.GroundVersions.mark(level, part.block());
        return left;
    }

    /** The smooth slope of this soil. One without a slope of its own takes the dirt one. */
    static BlockState ramp(BlockState soil, Direction high) {
        BlockState ramp = SoilRamps.carved(soil, high);
        return ramp != null ? ramp : SoilRamps.carved(Blocks.DIRT.defaultBlockState(), high);
    }

    /** The soil as it lies on the heap: turf is turned earth there, and what cannot be laid in cubes is dirt. */
    static BlockState loose(@Nullable BlockState soil) {
        soil = soil == null ? null : com.antcolonies.savanna.registry.RootBlocks.plain(soil); // (the roots stay behind)
        if (soil == null || soil.is(Blocks.GRASS_BLOCK) || soil.is(GroundBlocks.STRAW_TURF.get()) || soil.is(GroundBlocks.STEPPE_TURF.get()) || !CutSoils.mayCut(soil)) {
            return Blocks.DIRT.defaultBlockState();
        }
        return soil;
    }
}
