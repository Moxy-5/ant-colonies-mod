package com.antcolonies.savanna.colony;

import java.util.List;
import java.util.UUID;

import com.antcolonies.colony.Colony;
import com.antcolonies.colony.ColonyManager;
import com.antcolonies.colony.LandReady;
import com.antcolonies.colony.NestPlan;
import com.antcolonies.entity.AbstractAntEntity;
import com.antcolonies.nav.AntPathFinder;
import com.antcolonies.nav.Foothold;
import com.antcolonies.nav.LevelCellMap;
import com.antcolonies.savanna.entity.TermiteKingEntity;
import com.antcolonies.savanna.entity.TermiteSoldierEntity;
import com.antcolonies.savanna.entity.TermiteWorkerEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import org.jetbrains.annotations.Nullable;

/**
 * Controlled 8A proof of two real approaches and reversible plugs. No autonomous callback, launch, alate, or
 * persisted flight work. The future arena must grant its own durable footprint before using any outlet in play.
 */
public final class Phase8FlankTrial {
    private static final int DISTANCE = 8;
    private static final int MAX_PATH = 600;

    public enum Side { WEST, EAST }
    public enum Status { UNOWNED, UNLOADED, ALTERED, WET, OCCUPIED, ROYALS, CARE, WEATHER, ALARM, BLOCKED, ARRIVAL, READY }

    public record Flank(List<BlockPos> approach, BlockPos plug, BlockPos worker, BlockPos guard) {}

    /** Prepared proof slots only, not ordinary foraging tunnels. */
    public static Flank flank(BlockPos entrance, Side side) {
        var route = NestPlan.foragingTunnels(entrance, Direction.NORTH, 2, DISTANCE).get(side.ordinal());
        return new Flank(route.tunnel(), route.hole(), route.end(), route.tunnel().get(DISTANCE - 3));
    }

    /** Cheap geometry filter before consulting the loaded scene's exact ownership authority. */
    public static boolean isCandidateCover(BlockPos entrance, BlockPos cell) {
        return cell.getY() == entrance.getY() - 1 && cell.getZ() == entrance.getZ()
                && Math.abs((long) cell.getX() - entrance.getX()) == DISTANCE;
    }

    private final ServerLevel level;
    private final UUID owner;
    private final BlockPos entrance;
    private final BlockState packed;
    private final boolean[] opened = new boolean[2];

    private Phase8FlankTrial(ServerLevel level, Colony c) {
        this.level = level;
        this.owner = c.getId();
        this.entrance = c.getCenter().immutable();
        this.packed = c.profile().nest().plugState();
    }

    /**
     * Called only by the controlled fixture immediately after it installed both plugged cells in its own arena.
     * No request/command/level tick calls this. A matching block alone is not a persisted ownership check.
     */
    public static Phase8FlankTrial bindPrepared(ServerLevel level, Colony c) {
        var proof = new Phase8FlankTrial(level, c);
        if (!proof.owns(c) || !LandReady.round(level, proof.entrance, MoundPlan.REACH + 1)) {
            throw new IllegalArgumentException("Phase 8 flank proof needs a loaded, exact opted-in Cathedral owner");
        }
        for (Side side : Side.values()) {
            var f = flank(proof.entrance, side);
            if (proof.blocks(c, f, proof.packed) != Status.READY) {
                throw new IllegalArgumentException("The exact prepared flank " + side + " is not available");
            }
        }
        return proof;
    }

    private boolean owns(Colony c) {
        return level.getServer() instanceof GameTestServer && level.getServer().isSameThread()
                && owner.equals(c.getId()) && entrance.equals(c.getCenter())
                && Phase8Trial.active(c) && c.nest().phase6Cathedral() && c.nest().phase6Seed() == 42
                && ColonyManager.get(level).getColony(owner) == c;
    }

    private Status blocks(Colony c, Flank f, BlockState expectedPlug) {
        BlockPos above = f.plug().above();
        if (!LandReady.round(level, f.plug(), 1) || !level.isInWorldBounds(above.above())) return Status.UNLOADED;
        if (level.getBlockEntity(f.plug()) != null || level.getBlockEntity(above) != null
                || Mound.partsOf(c, level).containsKey(f.plug()) || Mound.partsOf(c, level).containsKey(above)) {
            return Status.ALTERED;
        }
        if (!level.getFluidState(f.plug()).isEmpty() || !level.getFluidState(above).isEmpty()
                || !level.getFluidState(above.above()).isEmpty()) return Status.WET;
        for (var d : Direction.Plane.HORIZONTAL) {
            if (!level.getFluidState(f.plug().relative(d)).isEmpty()) return Status.WET;
        }
        if (!level.getBlockState(f.plug()).equals(expectedPlug) || !level.getBlockState(above).isAir()
                || !level.getBlockState(above.above()).isAir()) return Status.ALTERED;
        var clearance = new AABB(f.plug()).minmax(new AABB(above.above()));
        if (!level.getEntitiesOfClass(LivingEntity.class, clearance, LivingEntity::isAlive).isEmpty()) {
            return Status.OCCUPIED;
        }
        return Status.READY;
    }

    private boolean member(@Nullable AbstractAntEntity body) {
        return body != null && body.level() == level && owner.equals(body.getColonyId())
                && body.isAlive() && !body.isDowned() && !body.isPinned() && !body.isPassenger()
                && LandReady.at(level, body.blockPosition());
    }

    public static AntPathFinder.StepCosts keepUnderFlank(Flank f) {
        return (from, to, kind) -> f.approach().contains(to.cell())
                && AntPathFinder.passesThrough(from, to, kind).stream().allMatch(f.approach()::contains)
                ? 0.0 : Double.POSITIVE_INFINITY;
    }

    private boolean path(Flank f, AbstractAntEntity body, BlockPos goal) {
        if (!f.approach().contains(body.blockPosition())) return false;
        var map = new LevelCellMap(level, body);
        var start = Foothold.floor(body.blockPosition());
        return start.isValid(map) && Foothold.floor(goal).isValid(map)
                && AntPathFinder.find(map, List.of(start), goal, MAX_PATH, keepUnderFlank(f)) != null;
    }

    public Status readiness(Colony c, Side side, Phase8FlightClock clock, long sampleTick, boolean fedBroodControl,
            TermiteWorkerEntity worker, TermiteSoldierEntity guard) {
        if (!owns(c)) return Status.UNOWNED;
        var f = flank(entrance, side);
        if (!LandReady.round(level, entrance, MoundPlan.REACH + 1)) return Status.UNLOADED;
        if (c.royalLineage().filter(pair -> pair.hasLivingPair()
                && level.getEntity(pair.queen()) == c.getQueen(level) && member(c.getQueen(level))
                && level.getEntity(pair.king()) instanceof TermiteKingEntity king && member(king)).isEmpty()) {
            return Status.ROYALS;
        }
        long gameTick = level.getGameTime();
        if (!fedBroodControl || !recentMeal(c.queenCare().getQueenLastFed(), gameTick, c)
                || c.part(SavannaParts.KING_CARE).filter(k -> recentMeal(k.getLastFed(), gameTick, c)).isEmpty()) {
            return Status.CARE;
        }
        if (!clock.soakingRain(sampleTick)) return Status.WEATHER;
        if (c.isAlarmed(level, f.worker()) || c.isAlarmed(level, f.guard())
                || c.isAlarmed(level, f.plug()) || c.isAlarmed(level, f.plug().above())) return Status.ALARM;
        Status exposed = blocks(c, f, opened[side.ordinal()] ? Blocks.AIR.defaultBlockState() : packed);
        if (exposed != Status.READY) return exposed;
        if (!member(worker) || worker.hasFullMandibles() || !member(guard)) return Status.UNOWNED;
        var workerMap = new LevelCellMap(level, worker);
        if (!workerMap.isOpen(entrance.below(NestPlan.FORAGING_TUNNEL_DEPTH))
                || f.approach().stream().anyMatch(p -> !Foothold.floor(p).isValid(workerMap))
                || !path(f, worker, f.worker()) || !path(f, guard, f.guard())) return Status.BLOCKED;
        if (!f.worker().equals(worker.blockPosition()) || !f.guard().equals(guard.blockPosition())) return Status.ARRIVAL;
        return Status.READY;
    }

    private static boolean recentMeal(long ate, long now, Colony c) {
        return ate >= 0 && ate <= now && now - ate < c.profile().worker().mealIntervalTicks();
    }

    /** One exact provisional block per flank, no credit/departure. Never opens a new hole elsewhere. */
    public boolean openControlled(Colony c, Side side, Phase8FlightClock clock, long sampleTick, boolean fedBroodControl,
            TermiteWorkerEntity worker, TermiteSoldierEntity guard) {
        if (opened[side.ordinal()] || readiness(c, side, clock, sampleTick, fedBroodControl, worker, guard) != Status.READY) {
            return false;
        }
        return opened[side.ordinal()] = level.setBlockAndUpdate(flank(entrance, side).plug(), Blocks.AIR.defaultBlockState());
    }

    /** Cleanup is allowed after the rain or loss, but not over a changed block or nearby potentially stranded body. */
    public boolean restoreControlled(Colony c, Side side) {
        if (!owns(c) || !opened[side.ordinal()] || !LandReady.round(level, entrance, MoundPlan.REACH + 1)) {
            return false;
        }
        var f = flank(entrance, side);
        if (blocks(c, f, Blocks.AIR.defaultBlockState()) != Status.READY
                || !LandReady.round(level, f.plug(), 3)
                || !level.getEntitiesOfClass(LivingEntity.class,
                new AABB(f.plug().above()).inflate(3, 1, 3), body -> body.isAlive()
                        && body.getBoundingBox().maxY > f.plug().getY() + 1).isEmpty()) {
            return false;
        }
        if (!level.setBlockAndUpdate(f.plug(), packed)) return false;
        opened[side.ordinal()] = false;
        return true;
    }
}
