package com.antcolonies.savanna.colony;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.UUID;
import java.util.function.Predicate;

import org.jetbrains.annotations.Nullable;

import com.antcolonies.colony.Colony;
import com.antcolonies.colony.LandReady;
import com.antcolonies.nav.LevelCellMap;
import com.antcolonies.savanna.block.FungusCombBlock;
import com.antcolonies.savanna.colony.Phase8FlankTrial.Side;
import com.antcolonies.savanna.entity.TermiteAlateEntity;
import com.antcolonies.savanna.sandbox.TermiteSandboxSession;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * HOME-only floor walk. Four comb layers put the vanilla rounded start in the ceiling. Keep the
 * substrate cell instead, and use its actual top when checking the body. Only the connected natal
 * floor, the two authored half-step connections and the two flank tunnels belong to this graph.
 * No world edits or changes to anyone's global path attributes. A saved body must plan afresh.
 */
final class Phase8HomeRoute {
    private static final int MAX_STANDS = 160, MAX_PATH = 36;
    private static final double STEP = .11, EPS = 1.0e-5;

    private final UUID member;
    private final BlockPos destination;
    private final ArrayDeque<BlockPos> remaining;
    private final long until;

    private Phase8HomeRoute(TermiteAlateEntity body, ArrayDeque<BlockPos> cells, long now) {
        member = body.getUUID();
        destination = cells.getLast();
        remaining = cells;
        until = now + 500;
    }

    BlockPos destination() { return destination; }

    private record Node(BlockPos cell, int steps) {}

    /** A multi-tip bed is worth at most two extra steps; a full comb wins a tie. This is only
     * route scoring, never a source check or a reservation against ordinary feeding. */
    static int bedCost(ServerLevel level, BlockPos position) {
        var state = level.getBlockState(position);
        if (!(state.getBlock() instanceof FungusCombBlock)) return 0;
        return (state.getValue(FungusCombBlock.NODULES) > 1 ? 0 : 4)
                + (FungusCombBlock.layers(state) == FungusCombBlock.MAX_COMB_LAYERS ? 0 : 1);
    }

    /**
     * FlightScene authors a half-step, its headroom and two shelf cells per flank. Otherwise ordinary
     * wall repair sees the last shelf next to the gallery as a leak and fills it with a complete block.
     * Declare just that geometry as interior to the nest-cell query, never the digging list or the
     * aperture. This grants no write authority: a changed/old connector remains physically blocked.
     */
    static List<BlockPos> structureTunnels(Level world, Colony parent, List<BlockPos> ordinary) {
        if (!(world instanceof ServerLevel level) || !Phase8Trial.active(parent)) return ordinary;
        var center = parent.getCenter();
        if (!TermiteSandboxSession.currentFlightOutlet(level, parent, Phase8FlankTrial.flank(center, Side.WEST).plug()))
            return ordinary;
        var tunnels = new ArrayList<>(ordinary);
        for (Side side : Side.values()) {
            var ramp = connector(center, side);
            tunnels.addAll(ramp);
            tunnels.add(ramp.getFirst().above());
        }
        return tunnels;
    }

    private static List<BlockPos> connector(BlockPos center, Side side) {
        int d = side == Side.WEST ? -1 : 1;
        return List.of(center.offset(d, -3, -2), center.offset(d * 2, -2, -2), center.offset(d * 2, -2, -1));
    }

    static @Nullable Phase8HomeRoute plan(ServerLevel level, Colony parent, TermiteAlateEntity body,
            List<BlockPos> goals, Predicate<AABB> allowed) {
        if (goals.isEmpty() || !owned(level, parent, body) || !body.onGround()) return null;
        BlockPos center = parent.getCenter();
        var floor = new HashSet<>(parent.nest().phase6ReachableFloor(level));
        for (Side side : Side.values()) {
            floor.addAll(Phase8FlankTrial.flank(center, side).approach());
            floor.addAll(connector(center, side));
        }
        BlockPos start = body.blockPosition();
        // At a down-step the center can be over the lower slab while the body still rests on
        // the higher edge. Replanning must not mistake that half-tick of real support for a wall.
        if (!floor.contains(start) && floor.contains(start.below())) start = start.below();
        if (floor.size() > MAX_STANDS || !floor.contains(start) || !allowed.test(body.getBoundingBox())
                || !supported(level, body)) return null;
        var targets = new HashSet<BlockPos>();
        for (var p : goals) if (floor.contains(p) && start.distSqr(p) <= 22 * 22) targets.add(p);
        if (targets.isEmpty()) return null;

        var map = new LevelCellMap(level, body);
        var first = stand(level, body, map, start, allowed);
        if (first == null || Math.abs(first.y - body.getY()) > .5 + EPS) return null;
        var positions = new HashMap<BlockPos, Vec3>();
        var previous = new HashMap<BlockPos, BlockPos>();
        var queue = new ArrayDeque<Node>();
        positions.put(start, first);
        previous.put(start, start);
        queue.add(new Node(start, 0));
        BlockPos best = null;
        int bestCost = Integer.MAX_VALUE;
        while (!queue.isEmpty()) {
            var node = queue.remove();
            if (node.steps * 2 >= bestCost) break;
            var at = node.cell;
            if (targets.contains(at)) {
                int cost = node.steps * 2 + bedCost(level, at);
                if (cost < bestCost) {
                    bestCost = cost;
                    best = at;
                }
                if (targets.size() == 1 || bestCost == node.steps * 2) break;
            }
            if (node.steps >= MAX_PATH - 1) continue;
            for (Direction direction : Direction.Plane.HORIZONTAL) {
                var adjacent = at.relative(direction);
                for (int y = -3; y <= -2; y++) {
                    var next = adjacent.atY(center.getY() + y);
                    if (!floor.contains(next) || previous.containsKey(next)) continue;
                    if (!positions.containsKey(next)) positions.put(next, stand(level, body, map, next, allowed));
                    var pos = positions.get(next);
                    if (pos == null || !cross(level, body, positions.get(at), pos, allowed)) continue;
                    previous.put(next, at);
                    queue.add(new Node(next, node.steps + 1));
                }
            }
        }
        if (best == null) return null;
        var cells = new ArrayDeque<BlockPos>();
        for (var p = best; ; p = previous.get(p)) {
            cells.addFirst(p);
            if (p.equals(start)) return new Phase8HomeRoute(body, cells, level.getGameTime());
        }
    }

    enum Step { MOVING, ARRIVED, BLOCKED }

    /** One short walk input resolved by vanilla collisions/step-up and gravity. Never set the feet or vertical speed. */
    Step step(ServerLevel level, Colony parent, TermiteAlateEntity body, Predicate<AABB> allowed) {
        if (level.getGameTime() > until || !member.equals(body.getUUID()) || !owned(level, parent, body)
                || !allowed.test(body.getBoundingBox()) || !body.getNavigation().isDone()) return Step.BLOCKED;
        if (!body.onGround()) return Step.MOVING; // gravity is still resolving a real downward step
        var map = new LevelCellMap(level, body);
        while (!remaining.isEmpty()) {
            var end = stand(level, body, map, remaining.getFirst(), allowed);
            if (end == null) return Step.BLOCKED;
            Vec3 here = body.position();
            var delta = new Vec3(end.x - here.x, 0, end.z - here.z);
            double distance = delta.length();
            if (distance < .035 && Math.abs(end.y - here.y) < .025) {
                remaining.remove();
                continue;
            }
            if (distance < EPS || distance > 1.1 || !cross(level, body, here, end, allowed)
                    || !supported(level, body)) return Step.BLOCKED;
            body.setYRot((float) Math.toDegrees(Math.atan2(-delta.x, delta.z)));
            body.move(MoverType.SELF, delta.scale(Math.min(1, STEP / distance)));
            return body.position().distanceToSqr(here) > EPS * EPS ? Step.MOVING : Step.BLOCKED;
        }
        return Step.ARRIVED;
    }

    private static boolean owned(ServerLevel l, Colony c, TermiteAlateEntity a) {
        return l.getServer().isSameThread() && a.level() == l && !a.isPassenger() && !a.isNoAi()
                && LandReady.at(l, a.blockPosition()) && l.isPositionEntityTicking(a.blockPosition())
                && !Phase8Trial.isReservedHomeMember(c, a.getUUID()) && !c.isAlarmed(l, a.blockPosition())
                && Phase8Development.loadedHomeAdult(l, c, a.getUUID(), a.sex()) == a;
    }

    private static boolean supported(ServerLevel l, TermiteAlateEntity a) {
        var box = a.getBoundingBox();
        return LandReady.round(l, a.blockPosition(), 1)
                && l.getBlockCollisions(a, box.move(0, -.015, 0)).iterator().hasNext();
    }

    private static @Nullable Vec3 stand(ServerLevel l, TermiteAlateEntity a, LevelCellMap map, BlockPos p,
            Predicate<AABB> allowed) {
        if (!l.isInWorldBounds(p.below()) || !l.isInWorldBounds(p.above()) || !LandReady.round(l, p, 1)
                || !l.isPositionEntityTicking(p) || !l.getFluidState(p).isEmpty()
                || !l.getFluidState(p.below()).isEmpty() || !map.isSolidFace(p.below(), Direction.UP)) return null;
        var state = l.getBlockState(p);
        double h = 0;
        if (state.getBlock() instanceof FungusCombBlock) h = FungusCombBlock.topOf(state);
        else if (state.is(Blocks.MUD_BRICK_SLAB) && state == Blocks.MUD_BRICK_SLAB.defaultBlockState()) h = .5;
        else if (!map.isOpen(p)) return null;
        Vec3 stand = Vec3.atBottomCenterOf(p).add(0, h, 0);
        var box = a.getBoundingBox().move(stand.subtract(a.position()));
        return clear(l, a, box, allowed) ? stand : null;
    }

    private static boolean cross(ServerLevel l, TermiteAlateEntity a, Vec3 from, Vec3 to, Predicate<AABB> allowed) {
        if (Math.abs(to.y - from.y) > Math.min(.5, a.maxUpStep()) + EPS) return false;
        var start = a.getBoundingBox().move(from.subtract(a.position()));
        var end = a.getBoundingBox().move(to.subtract(a.position()));
        // A horizontal sweep at the higher floor plus the little vertical sweep at the lower end.
        double high = Math.max(from.y, to.y);
        var top = start.move(0, high - from.y, 0).expandTowards(to.x - from.x, 0, to.z - from.z);
        return clear(l, a, top, allowed) && clear(l, a, start.expandTowards(0, high - from.y, 0), allowed)
                && clear(l, a, end.expandTowards(0, high - to.y, 0), allowed);
    }

    private static boolean clear(ServerLevel l, TermiteAlateEntity a, AABB box, Predicate<AABB> allowed) {
        if (!allowed.test(box) || !l.getWorldBorder().isWithinBounds(box)) return false;
        var low = BlockPos.containing(box.minX + EPS, box.minY + EPS, box.minZ + EPS);
        var high = BlockPos.containing(box.maxX - EPS, box.maxY - EPS, box.maxZ - EPS);
        if (!l.isInWorldBounds(low) || !l.isInWorldBounds(high)
                || !LandReady.box(l, low.getX() - 1, low.getZ() - 1, high.getX() + 1, high.getZ() + 1)) return false;
        for (var p : BlockPos.betweenClosed(low, high)) if (!l.getFluidState(p).isEmpty()) return false;
        return !l.getBlockCollisions(a, box).iterator().hasNext();
    }
}
