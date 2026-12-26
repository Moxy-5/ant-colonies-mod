package com.antcolonies.cubes;

import org.jetbrains.annotations.Nullable;

import com.antcolonies.colony.Colony;
import com.antcolonies.colony.ColonyManager;
import com.antcolonies.colony.ColonyNews;
import com.antcolonies.colony.ColonyParts;
import com.antcolonies.colony.LandReady;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

/**
 * Digging by cubes: the one way soil goes, for an insect that bites and for the digging while the player is away (agreed
 * with Astra, {@code docs/reviews/half-tunnels-answer-to-astra.md}). Off for every species so far: only the command
 * {@code /antcolonies cubes} calls it.
 *
 * <p>What a caller must know:
 * <ul>
 * <li><b>The answer is the truth, the news is a help.</b> {@link ColonyNews#SHAPE_DUG} is told once, by the call that takes
 * the shape's last cube. If a blast or a player took it, or part of the shape was not loaded then, no call ever does: so
 * whoever hands out work asks {@link CubeJob#done} first and closes a finished job there.</li>
 * <li><b>A version that is out of date does not stop the digging</b> (ten ants in one nest would stop each other all the
 * time): the cubes still there go, and {@link Result#groundChanged} says that somebody else changed the ground of the job
 * since. Take over {@link Result#version} only when it did not; else look at the ground anew.</li>
 * <li>Sound, dust and the pellet in the jaws are the caller's, as before. So is asking whether water would come in.</li>
 * </ul>
 */
public final class CubeDig {
    /** For a caller that has not looked at the ground before. */
    public static final long NO_VERSION = -1;

    /** What came of it: cubes went; none of those asked for was left; that land is not loaded; it is nothing to dig in cubes. */
    public enum Outcome {
        DUG, NOTHING_LEFT, NOT_LOADED, NOT_SOIL
    }

    /**
     * @param removed       the cubes that really went ({@link CubeMask})
     * @param soil          the soil they were of, for the pellet's look; null when nothing went
     * @param pellets       whole pellets this made (the colony's points filled up)
     * @param pointsLeft    the colony's points left over, 0 to 63
     * @param shapeDone     whether the job's whole shape is gone now (false without a job)
     * @param groundChanged whether somebody else changed the job's ground since the version given
     * @param version       the ground's version now, after this dig
     */
    public record Result(Outcome outcome, long removed, @Nullable BlockState soil, int pellets, int pointsLeft, boolean shapeDone,
                         boolean groundChanged, long version) {
        /** How many cubes went. */
        public int cubes() {
            return CubeMask.count(removed);
        }
    }

    /** The ground as digging needs it: the world ({@link #dig}), or a pretend one in a test. */
    interface Ground extends CubeGround {
        boolean loaded(BlockPos block);

        /** Whether this is soil that may be dug in cubes, whole or cut already. */
        boolean mayCut(BlockPos block);

        @Nullable
        BlockState soil(BlockPos block);

        /** Takes those of the {@code cubes} that are there; gives back which went. */
        long take(BlockPos block, long cubes);

        long version(BoundingBox area);

        default long cubes(BlockPos block) {
            return cubes(block.getX(), block.getY(), block.getZ());
        }
    }

    /** Who hears of it. */
    interface Teller {
        void blockDug(BlockPos block);

        void shapeDug(CubeJob job);
    }

    private CubeDig() {
    }

    /**
     * Takes {@code cubes} out of {@code block}.
     *
     * @param colony  whose soil it is: its points are paid and its news told; null: dug for nobody (creative)
     * @param cubes   the cubes wanted; only those still there, and with a job only those of its shape, go
     * @param job     the shape being dug, or null for loose cubes
     * @param worker  who bites, or null for the digging while away
     * @param version the version of the job's ground (without a job: the block's) the caller planned by, {@link
     *                GroundVersions#version}, or {@link #NO_VERSION}
     */
    public static Result dig(ServerLevel level, @Nullable Colony colony, BlockPos block, long cubes, @Nullable CubeJob job,
            @Nullable LivingEntity worker, long version) {
        SoilPoints points = colony == null ? null : colony.part(ColonyParts.SOIL_POINTS).orElseThrow();
        Teller teller = new Teller() {
            @Override
            public void blockDug(BlockPos where) {
                level.gameEvent(worker, GameEvent.BLOCK_DESTROY, where);
                if (colony != null) {
                    colony.news().tell(level, ColonyNews.BLOCK_DUG, new ColonyNews.BlockDug(where));
                }
            }

            @Override
            public void shapeDug(CubeJob done) {
                if (colony != null) {
                    colony.news().tell(level, ColonyNews.SHAPE_DUG, new ColonyNews.ShapeDug(done.at(), done));
                }
            }
        };
        Result result = dig(new WorldGround(level), points, teller, block.immutable(), cubes, job, version);
        if (colony != null && result.removed() != 0) {
            ColonyManager.get(level).markChanged();
        }
        return result;
    }

    /** The digging itself: the ground first, then the points, then the news (whoever hears it may dig again). */
    static Result dig(Ground ground, @Nullable SoilPoints points, @Nullable Teller teller, BlockPos block, long cubes, @Nullable CubeJob job,
            long version) {
        BoundingBox area = job == null ? new BoundingBox(block) : job.box();
        long before = ground.version(area);
        boolean changed = version != NO_VERSION && version != before;
        int left = points == null ? 0 : points.left();
        if (!ground.loaded(block)) {
            return new Result(Outcome.NOT_LOADED, 0, null, 0, left, false, changed, before);
        }
        long there = ground.cubes(block);
        long wanted = job == null ? cubes : cubes & job.cubesAt(block);
        if ((there & wanted) == 0 || !ground.mayCut(block)) {
            boolean gone = (there & wanted) == 0;
            return new Result(gone ? Outcome.NOTHING_LEFT : Outcome.NOT_SOIL, 0, null, 0, left, job != null && job.done(ground), changed, before);
        }
        BlockState soil = ground.soil(block);
        long removed = ground.take(block, wanted);
        int pellets = points == null ? 0 : points.add(CubeMask.count(removed));
        boolean shapeDone = job != null && job.done(ground);
        Result result = new Result(removed == 0 ? Outcome.NOTHING_LEFT : Outcome.DUG, removed, soil, pellets, points == null ? 0 : points.left(),
                shapeDone, changed, ground.version(area));
        if (teller != null && removed != 0) {
            if (CubeMask.isEmpty(ground.cubes(block))) {
                teller.blockDug(block);
            }
            if (shapeDone) {
                teller.shapeDug(job);
            }
        }
        return result;
    }

    private record WorldGround(ServerLevel level) implements Ground {
        @Override
        public long cubes(int x, int y, int z) {
            return CutSoils.ground(level).cubes(x, y, z);
        }

        @Override
        public boolean loaded(BlockPos block) {
            return LandReady.at(level, block);
        }

        @Override
        public boolean mayCut(BlockPos block) {
            BlockState state = level.getBlockState(block);
            return state.getBlock() instanceof CutSoilBlock || CutSoils.mayCut(state);
        }

        @Override
        public BlockState soil(BlockPos block) {
            return CutSoils.soilAt(level, block);
        }

        @Override
        public long take(BlockPos block, long cubes) {
            return CutSoils.take(level, block, cubes);
        }

        @Override
        public long version(BoundingBox area) {
            return GroundVersions.version(level, area);
        }
    }
}
