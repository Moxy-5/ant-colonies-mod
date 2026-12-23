package com.antcolonies.command;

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
import com.antcolonies.nav.StepKind;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * A bank of soil with a tunnel dug by cubes through it, to watch a small insect walk ({@code /antcolonies cubes bank}) and
 * for the game tests. {@code front} is the cell on the ground two blocks before the bank, where the walk begins.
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

    /** Insects going to and fro through a bank (weak: a removed one is forgotten). */
    private static final Map<AbstractAntEntity, TunnelBank> WALKERS = new WeakHashMap<>();
    /** The way to walk to have it go through: over and round the bank is a way too, but each step outside costs as much as four. */
    public static final AntPathFinder.StepCosts THROUGH = (from, to, kind) -> kind == StepKind.CLIMB_UP || kind == StepKind.WALK ? 3.0 : 0.0;

    /** Sends the insect through the tunnel, and back, and again, until it dies or is unloaded. */
    public static void sendThrough(AbstractAntEntity insect, TunnelBank bank) {
        WALKERS.put(insect, bank);
    }

    @SubscribeEvent
    static void onServerTick(ServerTickEvent.Post event) {
        if (WALKERS.isEmpty() || event.getServer().getTickCount() % 20 != 0) {
            return;
        }
        WALKERS.keySet().removeIf(AbstractAntEntity::isRemoved);
        WALKERS.forEach((insect, bank) -> {
            if (insect.getNavigator().isDone()) {
                BlockPos goal = insect.blockPosition().distSqr(bank.end) < insect.blockPosition().distSqr(bank.front) ? bank.front : bank.end;
                insect.getNavigator().moveTo(goal, 1.0, THROUGH);
            }
        });
    }
}
