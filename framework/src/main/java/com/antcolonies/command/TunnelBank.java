package com.antcolonies.command;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

import com.antcolonies.ColonyFrameworkMod;
import com.antcolonies.cubes.CubeDig;
import com.antcolonies.cubes.CubeJob;
import com.antcolonies.cubes.CubeMask;
import com.antcolonies.cubes.CubeShape;
import com.antcolonies.cubes.CutSoils;
import com.antcolonies.entity.AbstractAntEntity;
import com.antcolonies.nav.AntPathFinder;
import com.antcolonies.nav.Foothold;
import com.antcolonies.nav.StepKind;

import org.jetbrains.annotations.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * A bank of soil with a tunnel dug by cubes through it, to watch a small insect walk ({@code /antcolonies cubes bank}), or many
 * at once ({@code busy}), and for the game tests. {@code front} is the cell on the ground two blocks before the bank, where the walk begins.
 */
@EventBusSubscriber(modid = ColonyFrameworkMod.MODID)
public final class TunnelBank {
    /** Where the walk ends: the cell on the ground behind the tunnel's far door. */
    private final BlockPos end;
    private final ServerLevel level;
    private final BlockPos front;
    private final Direction way, right;

    private TunnelBank(ServerLevel level, BlockPos front, Direction way, BlockPos end) {
        this.level = level;
        this.front = front.immutable();
        this.way = way;
        this.right = way.getClockWise();
        this.end = end;
    }

    private TunnelBank endingAt(int ahead, int aside) {
        return new TunnelBank(level, front, way, at(ahead, aside, 0));
    }

    /** The cell so many blocks ahead of the start, to the right and up. */
    public BlockPos at(int ahead, int aside, int up) {
        return front.relative(way, ahead).relative(right, aside).above(up);
    }

    public BlockPos end() {
        return end;
    }

    /** How many blocks ahead of the start this cell is. */
    public int ahead(BlockPos cell) {
        return (cell.getX() - front.getX()) * way.getStepX() + (cell.getZ() - front.getZ()) * way.getStepZ();
    }

    private int aside(BlockPos cell) {
        return (cell.getX() - front.getX()) * right.getStepX() + (cell.getZ() - front.getZ()) * right.getStepZ();
    }

    /** A low bank: a level tunnel, a bend to the right, and out on that side. */
    public static TunnelBank bend(ServerLevel level, BlockPos front, Direction way) {
        TunnelBank b = new TunnelBank(level, front, way, front);
        b.soil(2, 5, -1, 3, 0, 1);
        b.dig(2, 0, 0, CubeShape.straight(way, 0));
        b.dig(3, 0, 0, CubeShape.straight(way, 0));
        b.dig(4, 0, 0, CubeShape.bend(way.getOpposite(), b.right, 0));
        for (int r = 1; r <= 3; r++) {
            b.dig(4, r, 0, CubeShape.straight(b.right, 0));
        }
        return b.endingAt(4, 5);
    }

    /** A bank five blocks high: level, a bend right and one left, a gentle slope, a shaft two blocks up, and out high in the far face. */
    public static TunnelBank everything(ServerLevel level, BlockPos front, Direction way) {
        TunnelBank b = new TunnelBank(level, front, way, front);
        b.soil(2, 10, -1, 3, 0, 4);
        b.dig(2, 0, 0, CubeShape.straight(way, 0));
        b.dig(3, 0, 0, CubeShape.straight(way, 0));
        b.dig(4, 0, 0, CubeShape.bend(way.getOpposite(), b.right, 0));
        b.dig(4, 1, 0, CubeShape.straight(b.right, 0));
        b.dig(4, 2, 0, CubeShape.bend(b.right.getOpposite(), way, 0));
        b.dig(5, 2, 0, CubeShape.slope(way, 0, 2));
        b.dig(7, 2, 1, CubeShape.straight(way, 0));
        b.dig(8, 2, 1, CubeShape.shaft(way.getOpposite(), way, 0, 2));
        b.dig(9, 2, 3, CubeShape.straight(way, 0));
        b.dig(10, 2, 3, CubeShape.straight(way, 0));
        return b.endingAt(12, 2);
    }

    private void soil(int ahead0, int ahead1, int aside0, int aside1, int up0, int up1) {
        for (BlockPos p : BlockPos.betweenClosed(at(ahead0, aside0, up0), at(ahead1, aside1, up1))) {
            level.setBlock(p, Blocks.DIRT.defaultBlockState(), Block.UPDATE_ALL);
        }
    }

    private void dig(int ahead, int aside, int up, CubeShape shape) {
        CubeJob job = new CubeJob(at(ahead, aside, up), shape);
        for (int i = 0; i < shape.blocks(); i++) {
            CubeDig.dig(level, null, job.block(i), CubeMask.FULL, job, null, CubeDig.NO_VERSION);
        }
    }

    // --- to watch ----------------------------------------------------------------------------------------------------------

    /**
     * For {@link #everything}: the tunnel laid open to look into, on the left of its first leg and on the right of its
     * second. Barriers close it there, blocks that cannot be seen (glass has a frame, and it hides an ant's legs).
     */
    public void openWindows() {
        open(2, 4, 0, 0, 0, right.getOpposite());
        open(4, 10, 2, 0, 4, right);
    }

    private void open(int ahead0, int ahead1, int aside, int up0, int up1, Direction side) {
        for (BlockPos p : BlockPos.betweenClosed(at(ahead0, aside, up0), at(ahead1, aside, up1))) {
            long left = CutSoils.remaining(level, p), wall = 0;
            for (int cube = 0; cube < 64; cube++) {
                int x = CubeMask.x(cube) + side.getStepX(), z = CubeMask.z(cube) + side.getStepZ();
                boolean outermost = x < 0 || x > 3 || z < 0 || z > 3;
                int inward = cube - side.getStepX() - 4 * side.getStepZ();
                if (outermost && (left >>> inward & 1) == 0) {
                    wall |= 1L << cube;
                }
            }
            if (wall != 0) {
                CubeDig.dig(level, null, p, wall, null, null, CubeDig.NO_VERSION);
                level.setBlock(p.relative(side), Blocks.BARRIER.defaultBlockState(), Block.UPDATE_ALL);
            }
        }
    }

    /** The two cells an insect goes to and fro between, and the costs of its way. */
    private record Walk(BlockPos near, BlockPos far, AntPathFinder.StepCosts costs) {
    }

    /** Insects going to and fro through a bank (weak: a removed one is forgotten). */
    private static final Map<AbstractAntEntity, Walk> WALKERS = new WeakHashMap<>();
    /** The way to walk to have it go through: over and round the bank is a way too, but each step outside costs as much as four. */
    public static final AntPathFinder.StepCosts THROUGH = (from, to, kind) -> kind == StepKind.CLIMB_UP || kind == StepKind.WALK ? 3.0 : 0.0;
    /** What each step over or beside the bank costs more for a crowd: enough that also one that stands far to the side goes through. */
    private static final double ROUND_IT = 10.0;
    /** The most insects {@link #sendAll} finds room for. */
    public static final int MOST = 60;
    /** Where a crowd stands at each end: so many rows, so many cells to each side of the lane kept free to the door. */
    private static final int ROWS = 6, BESIDE = 5;

    /** Sends the insect through the tunnel, and back, and again, until it dies or is unloaded. */
    public static void sendThrough(AbstractAntEntity insect, TunnelBank bank) {
        WALKERS.put(insect, new Walk(bank.front, bank.end, THROUGH));
    }

    /**
     * For {@link #everything}: puts every second insect at the start and the others at the far end, one to a cell, and sends them all to
     * and fro through the tunnel. Each has a cell of its own at both ends. How many it had room for (the first of the list).
     */
    public int sendAll(List<? extends AbstractAntEntity> insects) {
        List<BlockPos> near = places(0, -1, 0), far = places(ahead(end), 1, aside(end));
        int many = Math.min(insects.size(), Math.min(near.size(), far.size()));
        for (int i = 0; i < many; i++) {
            AbstractAntEntity insect = insects.get(i);
            place(insect, (i % 2 == 0 ? near : far).get(i));
            WALKERS.put(insect, new Walk(near.get(i), far.get(i), this::roundIt));
        }
        return many;
    }

    /** Nobody is sent on any more; a walk under way is walked to its end. */
    static void sendNobody() {
        WALKERS.clear();
    }

    /** Puts an insect on this cell's floor, with no mind of its own and holding on to nothing. */
    static void place(AbstractAntEntity insect, BlockPos cell) {
        insect.removeFreeWill();
        insect.keepOutOfColonies();
        insect.getNavigator().stop();
        insect.getNavigator().letGo();
        insect.moveTo(cell.getBottomCenter());
    }

    /** Cells to stand on at one end, the nearest to the door first; the lane straight to the door stays free. */
    private List<BlockPos> places(int ahead, int away, int door) {
        List<BlockPos> found = new ArrayList<>();
        for (int row = 0; row < ROWS; row++) {
            for (int beside = 1; beside <= BESIDE; beside++) {
                for (int side = -1; side <= 1; side += 2) {
                    BlockPos floor = floorNear(at(ahead + row * away, door + side * beside, 0));
                    if (floor != null) {
                        found.add(floor);
                    }
                }
            }
        }
        return found;
    }

    /** The open cell with ground under it at this place, up to three blocks higher or lower; null if there is none. */
    @Nullable
    private BlockPos floorNear(BlockPos cell) {
        for (int off = 0; off <= 3; off++) {
            for (int up = -off; up <= off; up += Math.max(1, 2 * off)) {
                BlockPos at = cell.above(up), under = at.below();
                BlockState state = level.getBlockState(at);
                if (state.getCollisionShape(level, at).isEmpty() && state.getFluidState().isEmpty()
                        && level.getBlockState(under).isFaceSturdy(level, under, Direction.UP)) {
                    return at;
                }
            }
        }
        return null;
    }

    private double roundIt(Foothold from, Foothold to, StepKind kind) {
        int ahead = ahead(to.cell());
        return !to.isWay() && ahead > 1 && ahead < ahead(end) - 1 ? ROUND_IT : 0.0;
    }

    @SubscribeEvent
    static void onServerTick(ServerTickEvent.Post event) {
        if (WALKERS.isEmpty()) {
            return;
        }
        WALKERS.keySet().removeIf(insect -> !insect.isAlive());
        int now = event.getServer().getTickCount();
        WALKERS.forEach((insect, walk) -> {
            // (Each looks once a second, on a tick of its own: a crowd does not search its ways all in one tick.)
            if ((now + insect.getId()) % 20 == 0 && insect.getNavigator().isDone()) {
                BlockPos here = insect.blockPosition();
                insect.getNavigator().moveTo(here.distSqr(walk.far) < here.distSqr(walk.near) ? walk.near : walk.far, 1.0, walk.costs);
            }
        });
    }
}
