package com.antcolonies.savanna.driver.life;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.jetbrains.annotations.Nullable;

import com.antcolonies.colony.Colony;
import com.antcolonies.colony.LandReady;
import com.antcolonies.nav.AntPathFinder;
import com.antcolonies.nav.LevelCellMap;
import com.antcolonies.nav.Route;
import com.antcolonies.savanna.driver.DriverGround;
import com.antcolonies.savanna.driver.nest.DriverHome;
import com.antcolonies.savanna.driver.nest.DriverPlan;
import com.antcolonies.savanna.entity.DriverAntEntity;
import com.antcolonies.savanna.entity.DriverAntQueenEntity;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.phys.Vec3;

/**
 * A soldier's wait while the first room is dug: she stands on guard a little way off her waiting queen, her back to her,
 * and the other soldiers take the other sides ({@code docs/plans/driver-ants-game/clips.md}, "On guard"). Real army ants
 * have such guards at the edge of the column, facing outward, most of them big ones, and the more the longer the queen is
 * held up (Rettenmeyer 1961, on Eciton). It ends when the queen's room is ready.
 */
public class DriverGuardGoal extends Goal {
    /** The same quiet stand three times, each a little different: those beside each other never move alike. */
    private static final String[] CLIPS = {"guard", "guard_b", "guard_c"};
    /** How far from the waiting place (blocks; no farther than 2 to a side: beyond that the soil heap may lie). */
    private static final double NEAREST = 1.4, FARTHEST = 2.3, BEST = 2.0;
    /** No two stand nearer to each other than this (blocks). */
    private static final double APART = 1.2;
    /** The queen may be so far from her waiting place when a watch begins, and (she is shuffled about, and walks back) while it lasts. */
    private static final double SETTLED = 1.6, STIRRED = 2.5;
    /** She stands so long (ticks, from and to), then stretches her legs and takes a place anew. My picks, as all numbers here. */
    private static final int FROM = 1200, TO = 3600;
    /** Her walk may take so long, after no way she asks again so much later, and so often she looks whether she is needed (ticks). */
    private static final int WALK = 300, RETRY = 200, LOOKS = 40;
    /** How fast she turns to face outward (degrees a tick), and how far off straight outward she may look. */
    private static final float TURN = 6.0F, ASKEW = 20.0F;

    private final DriverAntEntity ant;
    @Nullable
    private BlockPos post;
    private String clip = "";
    private int ticks, stays, left;
    private float askew;
    private boolean there, over;
    private long nextTry;

    public DriverGuardGoal(DriverAntEntity ant) {
        this.ant = ant;
        setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    /** The nest she waits for, or null: the queen does not wait at her place, or her room is ready. */
    @Nullable
    private DriverHome waitsFor(ServerLevel level, double within) {
        Colony colony = ant.getColony();
        DriverHome home = colony == null ? null : DriverHome.of(colony).orElse(null);
        return home != null && home.plan() != null && !home.roomReady() && colony.getQueen(level) instanceof DriverAntQueenEntity queen && queen.isAlive()
                && queen.position().distanceTo(Vec3.atBottomCenterOf(home.plan().waitPlace())) < within ? home : null;
    }

    /** There is soil to dig or carry, and every smaller ant is at it already: then a soldier helps too. */
    private boolean isNeeded(ServerLevel level, DriverHome home) {
        return ant.getColony().population().realMembers(level).stream().noneMatch(member -> member instanceof DriverAntEntity other
                && other.build() != DriverAntEntity.Build.SOLDIER && other.isAlive() && !home.isWorking(other.getUUID())) && home.hasWorkFor(ant);
    }

    @Override
    public boolean canUse() {
        if (ant.build() != DriverAntEntity.Build.SOLDIER || ant.getRandom().nextInt(5) != 0 || ant.isActing() || !ant.onGround() || ant.isClimbing()
                || ant.hasFullMandibles() || !(ant.level() instanceof ServerLevel level) || level.getGameTime() < nextTry) {
            return false;
        }
        DriverHome home = waitsFor(level, SETTLED);
        if (home == null || home.isWorking(ant.getUUID()) || !(ant.getColony().getQueen(level) instanceof DriverAntQueenEntity queen) || !queen.getNavigator().isDone()) {
            return false;
        }
        nextTry = level.getGameTime() + RETRY;
        return !isNeeded(level, home) && takePost(level, home.plan(), queen.position());
    }

    /** The other soldiers of hers who stand on guard, or are on their way to it. */
    private List<DriverGuardGoal> others(ServerLevel level) {
        List<DriverGuardGoal> all = new ArrayList<>();
        ant.getColony().population().realMembers(level).forEach(member -> {
            if (member != ant && member instanceof DriverAntEntity other) {
                other.goalSelector.getAvailableGoals().stream().filter(goal -> goal.isRunning() && goal.getGoal() instanceof DriverGuardGoal)
                        .forEach(goal -> all.add((DriverGuardGoal) goal.getGoal()));
            }
        });
        return all;
    }

    /** The free place that leaves the least of the queen's surroundings unwatched and that she can walk to. She sets off. */
    private boolean takePost(ServerLevel level, DriverPlan plan, Vec3 queen) {
        BlockPos middle = plan.waitPlace();
        List<DriverGuardGoal> others = others(level);
        Set<Long> free = keptFree(level, plan);
        record Spot(BlockPos cell, double worth) {
        }
        List<Spot> spots = new ArrayList<>();
        for (int x = -2; x <= 2; x++) {
            for (int z = -2; z <= 2; z++) {
                double far = Math.hypot(x, z);
                BlockPos at = middle.offset(x, 0, z);
                if (far < NEAREST || far > FARTHEST || free.contains(column(at)) || !LandReady.at(level, at)) {
                    continue;
                }
                BlockPos cell = DriverGround.highest(level, at);
                if (cell == null || Math.abs(cell.getY() - middle.getY()) > 1 || Vec3.atBottomCenterOf(cell).distanceTo(queen) < APART || others.stream().anyMatch(o -> o.post != null && Math.sqrt(o.post.distSqr(cell)) < APART)) {
                    continue;
                }
                double gap = 180.0;
                for (DriverGuardGoal other : others) {
                    gap = other.post == null ? gap : Math.min(gap, Mth.degreesDifferenceAbs(outward(middle, Vec3.atBottomCenterOf(other.post)), outward(middle, Vec3.atBottomCenterOf(cell))));
                }
                spots.add(new Spot(cell, gap - 25.0 * Math.abs(far - BEST) - 4.0 * Math.sqrt(cell.distSqr(ant.blockPosition())) + 10.0 * ant.getRandom().nextDouble()));
            }
        }
        spots.sort((a, b) -> Double.compare(b.worth, a.worth));
        for (Spot spot : spots.subList(0, Math.min(3, spots.size()))) {
            if (spot.cell.equals(ant.blockPosition()) || ant.getNavigator().moveTo(spot.cell, 1.0)) {
                post = spot.cell;
                clip = CLIPS[0];
                double least = Double.MAX_VALUE;
                for (String one : CLIPS) {      // (the one played the least, and the farthest away)
                    double same = others.stream().filter(o -> o.post != null && o.clip.equals(one)).mapToDouble(o -> 1.0 / Math.sqrt(o.post.distSqr(spot.cell))).sum();
                    if (same < least) {
                        least = same;
                        clip = one;
                    }
                }
                return true;
            }
        }
        return false;
    }

    /** The block columns nobody may stand in: the queen's way to the hole, the slopes, the mouth and the ground right round it, and the
     *  carriers' ways: straight out, and beside the mouth toward the tree, where the first soil is let go. */
    private static Set<Long> keptFree(ServerLevel level, DriverPlan plan) {
        Set<Long> free = new HashSet<>();
        for (int hole = DriverPlan.LEFT; hole <= DriverPlan.RIGHT; hole++) {
            for (int n = 0; n < plan.ramps(hole); n++) {
                free.add(column(plan.ramp(hole, n)));
            }
        }
        BlockPos mouth = plan.mouth(plan.firstHole());
        Direction out = plan.outward(plan.firstHole());
        for (int n = -3; n <= 3; n++) {
            for (int side = -3; side <= 3; side++) {
                if (n <= 0 || side == 0 || n == 1 && Math.abs(side) == 1) {
                    free.add(column(mouth.relative(out, n).relative(plan.front(), side)));
                }
            }
        }
        Route way = AntPathFinder.find(new LevelCellMap(level), plan.waitPlace(), mouth, 1500);
        if (way != null) {
            way.cells().forEach(cell -> free.add(column(cell)));
        }
        return free;
    }

    private static long column(BlockPos at) {
        return BlockPos.asLong(at.getX(), 0, at.getZ());
    }

    /** The way one faces who stands there with her back to the middle (degrees). */
    private static float outward(BlockPos middle, Vec3 at) {
        return (float) (Mth.atan2(-(at.x - middle.getX() - 0.5), at.z - middle.getZ() - 0.5) * Mth.RAD_TO_DEG);
    }

    @Override
    public void start() {
        ticks = 0;
        left = 0;
        there = false;
        over = false;
        stays = Mth.nextInt(ant.getRandom(), FROM, TO);
        askew = Mth.nextFloat(ant.getRandom(), -ASKEW, ASKEW);
        if (!ant.blockPosition().equals(post)) {
            ant.getNavigator().moveTo(post, 1.0);   // (again: the stroll this ends has stopped her legs since)
        }
    }

    /** Struck, she flinches, and that is another clip: then her watch is over at once. */
    @Override
    public boolean canContinueToUse() {
        if (over || ticks >= stays || ant.hurtTime > 0 || ant.isActing() && !ant.acts().equals(clip) || !(ant.level() instanceof ServerLevel level)) {
            return false;
        }
        DriverHome home = waitsFor(level, STIRRED);
        return home != null && (ticks % LOOKS > 1 || !isNeeded(level, home));
    }

    @Override
    public void tick() {
        ticks++;
        double off = Math.hypot(post.getX() + 0.5 - ant.getX(), post.getZ() + 0.5 - ant.getZ());
        if (!there) {
            if (ant.getNavigator().isDone()) {
                there = off < 0.7;
                over = !there;
            } else {
                over = ticks > WALK;
            }
            return;
        }
        if (off > 1.0 || !ant.onGround()) {         // (pushed off, or the ground is gone)
            over = true;
            return;
        }
        ant.getNavigator().stepToward(ant.position(), 1.0); // (as one closed in: nobody shuffles her aside)
        DriverHome home = DriverHome.of(ant.getColony()).orElse(null);
        float to = home == null || home.plan() == null ? ant.yBodyRot : outward(home.plan().waitPlace(), ant.position()) + askew;
        float now = Mth.approachDegrees(ant.yBodyRot, to, TURN);
        ant.setYRot(now);
        ant.setYBodyRot(now);
        ant.setYHeadRot(now);
        // (the loop is asked for again a tick before it would end: the same clip goes on, with no restart to be seen)
        if (--left <= 1 && Mth.degreesDifferenceAbs(now, to) < 2.0F) {
            left = ant.act(clip);
            over = left == 0;                       // (she has no such clip)
        }
    }

    @Override
    public void stop() {
        if (ant.acts().equals(clip)) {
            ant.stopActing();
        }
        ant.getNavigator().stop();
        post = null;
        nextTry = ant.level().getGameTime() + LOOKS;
    }

    @Override
    public boolean requiresUpdateEveryTick() {
        return true;
    }
}
