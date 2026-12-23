package com.antcolonies.savanna.colony;

import java.util.EnumSet;
import java.util.UUID;
import java.util.function.Predicate;

import com.antcolonies.colony.Colony;
import com.antcolonies.colony.ColonyRole;
import com.antcolonies.colony.LandReady;
import com.antcolonies.entity.AbstractAntEntity;
import com.antcolonies.nav.AntPathFinder;
import com.antcolonies.nav.Foothold;
import com.antcolonies.savanna.entity.TermiteSoldierEntity;
import com.antcolonies.savanna.entity.TermiteWorkerEntity;
import com.antcolonies.savanna.entity.goal.FoundingCareGoal;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * A temporary goal, installed only on a member chosen by the active arena, after the level tick.
 * MOVE arbitration leaves the worker's alarm, food, loads and current care and the soldier's feeding
 * and defence ahead of the post. Lost observations end the task; duties and searches are not saved.
 */
final class Phase8FlankDuty extends Goal {
    private static final int SHIFT = 1_800, STALL = 240, RETRY = 20;
    final AbstractAntEntity actor;
    final BlockPos target;
    private final UUID colony;
    private final Predicate<AABB> bounds;
    private final long assigned;
    private long checked, retry, improved;
    private double nearest = Double.MAX_VALUE;
    private int misses;
    private boolean active;
    private boolean ownsWalk;

    Phase8FlankDuty(AbstractAntEntity actor, BlockPos target, Predicate<AABB> bounds) {
        this.actor = actor;
        this.target = target;
        this.colony = actor.getColonyId();
        this.bounds = bounds;
        assigned = checked = improved = actor.level().getGameTime();
        setFlags(EnumSet.of(Flag.MOVE));
        // Added last among equals: never interrupt an ongoing care/plug/defence job.
        actor.goalSelector.addGoal(actor instanceof TermiteWorkerEntity ? 2 : 4, this);
    }

    static boolean available(ServerLevel level, Colony parent, AbstractAntEntity actor) {
        if (actor.level() != level || !parent.getId().equals(actor.getColonyId()) || actor.isNoAi()
                || level.getEntity(actor.getUUID()) != actor || !LandReady.at(level, actor.blockPosition())
                || !level.isPositionEntityTicking(actor.blockPosition()) || actor.holdsStill() || actor.getTarget() != null
                || !actor.mayBeCalledAway(AbstractAntEntity.Call.ERRAND)
                || parent.isAlarmed(level, actor.blockPosition())) return false;
        if (actor instanceof TermiteWorkerEntity w) {
            return w.hasRole(ColonyRole.BUILDER) && !w.runsGoal(FoundingCareGoal.class)
                    && !parent.foodMap().needsToReport(w);
        }
        return actor instanceof TermiteSoldierEntity s && !s.isDrumming()
                && !(s.wantsFood() && s.hasFeeder(level.getGameTime()));
    }

    boolean retain(ServerLevel level, Colony parent) {
        long now = level.getGameTime();
        if (now - checked > 1 || now - assigned >= SHIFT || misses >= 3
                || !colony.equals(parent.getId()) || !available(level, parent, actor)
                || !bounds.test(actor.getBoundingBox()) || target.distSqr(actor.blockPosition()) > 20 * 20) return false;
        double d = actor.distanceToSqr(Vec3.atBottomCenterOf(target));
        if (d + .05 < nearest || present()) {
            improved = now;
            nearest = d;
        }
        checked = now;
        return now - improved < STALL;
    }

    boolean present() {
        return active && actor.blockPosition().equals(target) && actor.onGround() && !actor.isClimbing();
    }

    void release() {
        checked = -10;
        actor.goalSelector.removeGoal(this);
    }

    @Override public boolean canUse() {
        if (!(actor.level() instanceof ServerLevel level) || level.getGameTime() - checked > 1
                || !colony.equals(actor.getColonyId()) || !LandReady.at(level, target)) return false;
        var parent = actor.getColony();
        return Phase8Trial.active(parent) && available(level, parent, actor) && !parent.isAlarmed(level, target);
    }

    @Override public void start() { active = true; }

    @Override public void stop() {
        var nav = actor.getNavigator();
        if (ownsWalk && target.equals(nav.getGoal())) nav.stop();
        ownsWalk = active = false;
    }

    @Override public void tick() {
        var nav = actor.getNavigator();
        if (!canUse() || present() || !nav.isDone() || actor.level().getGameTime() < retry) return;
        retry = actor.level().getGameTime() + RETRY;
        var box = actor.getBoundingBox();
        var here = actor.position();
        AntPathFinder.StepCosts owned = (from, to, kind) ->
                (!target.equals(to.cell()) || to.equals(Foothold.floor(target)))
                        && bounds.test(box.move(Vec3.atBottomCenterOf(to.cell()).subtract(here)))
                        && AntPathFinder.passesThrough(from, to, kind).stream()
                        .allMatch(cell -> bounds.test(box.move(Vec3.atBottomCenterOf(cell).subtract(here))))
                        ? 0 : Double.POSITIVE_INFINITY;
        ownsWalk = nav.moveTo(target, .85, owned);
        misses = ownsWalk ? 0 : misses + 1;
    }
}
