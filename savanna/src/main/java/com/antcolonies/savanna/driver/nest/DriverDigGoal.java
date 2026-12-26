package com.antcolonies.savanna.driver.nest;

import java.util.EnumSet;

import com.antcolonies.colony.ColonyManager;
import com.antcolonies.colony.Colony;
import com.antcolonies.savanna.driver.DriverClips;
import com.antcolonies.savanna.driver.life.DriverRules;
import com.antcolonies.savanna.entity.DriverAntEntity;

import org.jetbrains.annotations.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.phys.Vec3;

/**
 * A driver ant at a wall of soil: she stands on real ground with her feet against it, bites, strikes with her front legs,
 * and stroke by stroke the soil comes out of the wall and flies back under her; then she steps aside to her other column, and
 * when both are gone a cube forward ({@code docs/plans/driver-ants-ten/swipe.md}). When too much loose soil lies
 * behind her she stops, rears up and calls: the nearest come and clear it ({@link DriverScoop}). If nobody comes she carries a
 * load of it out herself ({@link DriverHaulGoal}).
 */
public final class DriverDigGoal extends Goal {
    private enum Do {
        WALK, STEP, STRIKE, ASIDE, CALL, OUT
    }

    /** Ticks she may walk without coming nearer ({@link DriverHeadway}), and ticks a few steps may take, before she gives this place up. */
    private static final int WALK_MOST = 300, STEP_MOST = 160;
    /** Side steps as in the film (blocks a tick), a cube forward, and backing out. */
    private static final double ASIDE = 0.0047, FORWARD = 0.018, OUT = 0.03;
    /** One look in so many she asks for a place to dig; a small one more seldom, for they are the ones who clear the soil away. */
    private static final int ONE_IN = 8, SMALL_ONE_IN = 32;
    /** One time in this many she shakes a clod off her head, when soil came down from over her. */
    private static final int SHAKES_ONE_IN = 9;

    private final DriverAntEntity ant;
    private final DriverHeadway headway = new DriverHeadway();
    @Nullable
    private DriverHome home;
    @Nullable
    private DriverHome.Place place;
    @Nullable
    private DriverFace.Strike strike;
    private Do now = Do.WALK;
    @Nullable
    private DriverSwipe swipe;
    private int ticks, endsAt, heardAt;
    /** The cubes have left the wall; the soil has given. */
    private boolean swapped, struck, over;
    private SoundType sound = SoundType.GRAVEL;

    public DriverDigGoal(DriverAntEntity ant) {
        this.ant = ant;
        setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    @Nullable
    static DriverHome homeOf(DriverAntEntity ant) {
        if (ant.getColonyId() == null || !(ant.level() instanceof ServerLevel level)) {
            return null;
        }
        Colony colony = ColonyManager.get(level).getColony(ant.getColonyId());
        return colony == null ? null : DriverHome.of(colony).orElse(null);
    }

    @Override
    public boolean canUse() {
        if (ant.hasFullMandibles() || ant.isClimbing() || ant.isActing() || ant.getRandom().nextInt(ant.build() == DriverAntEntity.Build.SMALL ? SMALL_ONE_IN : ONE_IN) != 0 || !DriverRules.mayDig(ant)) {
            return false;
        }
        home = homeOf(ant);
        place = home == null ? null : home.takePlace((ServerLevel) ant.level(), ant);
        return place != null;
    }

    @Override
    public boolean canContinueToUse() {
        return !over && home != null && place != null && home.keeps(place) && ant.hurtTime == 0;
    }

    @Override
    public boolean requiresUpdateEveryTick() {
        return true;
    }

    @Override
    public void start() {
        over = false;
        strike = null;
        go(Do.WALK);
        walkUp();
    }

    @Override
    public void stop() {
        if (home != null && place != null) {
            home.leave((ServerLevel) ant.level(), place);
        }
        ant.getNavigator().stop();
        if (ant.hurtTime == 0 && (now == Do.STRIKE || now == Do.ASIDE || now == Do.CALL)) { // (hurt: she flinches now)
            ant.stopActing();
        }
        home = null;
        place = null;
        strike = null;
    }

    private void go(Do next) {
        now = next;
        ticks = 0;
        headway.begins();
    }

    private void walkUp() {
        BlockPos cell = DriverFace.approach(home.plan(), home.job(place.job));
        if (!ant.getNavigator().moveTo(cell, 1.0)) {
            over = !near(cell);
            if (over) {
                home.noWay((ServerLevel) ant.level(), place);
            }
        }
    }

    private boolean near(BlockPos cell) {
        return Math.abs(ant.getX() - cell.getX() - 0.5) < 0.75 && Math.abs(ant.getZ() - cell.getZ() - 0.5) < 0.75 && Math.abs(ant.getY() - cell.getY()) < 1.1;
    }

    @Override
    public void tick() {
        if (home == null || place == null || !(ant.level() instanceof ServerLevel level)) {
            return;
        }
        ticks++;
        home.stays(level, place);
        switch (now) {
            case WALK -> {
                BlockPos cell = DriverFace.approach(home.plan(), home.job(place.job));
                if (near(cell) && DriverStep.rests(ant) && !ant.isClimbing() && (ant.getNavigator().isDone() || Math.hypot(ant.getX() - cell.getX() - 0.5, ant.getZ() - cell.getZ() - 0.5) < 0.35)) {
                    ant.getNavigator().stop();
                    next(level);
                } else if (headway.isLost(ant, WALK_MOST)) {
                    over = true;
                } else if (ant.getNavigator().isDone() && ticks % 20 == 0) {
                    walkUp();
                }
            }
            case STEP -> {
                if (DriverStep.walk(ant, strike.stand(), strike.yaw(), FORWARD * 1.4, false)) {
                    begin(level);
                } else if (ticks > STEP_MOST) {
                    go(Do.OUT);
                }
            }
            case STRIKE -> {
                DriverStep.toward(ant, strike.stand(), 0.004);
                DriverStep.turn(ant, strike.yaw(), 6.0F);
                if (!swapped && ticks >= swipe.swap()) {
                    swapped = true;
                    if (home.breaks(level, ant, place, strike) == 0) {
                        struck = true;              // (somebody else has taken it)
                    }
                } else if (swapped && !struck && ticks >= swipe.gives()) {
                    struck = true;
                    home.settles(level, place);
                    crack(level, 0.32F, 0.75F);
                } else if (!struck) {
                    for (float stroke : swipe.loosens()) {
                        if (ticks == Math.round(stroke)) {
                            crack(level, 0.07F, 1.5F);
                        }
                    }
                }
                home.strikes(place, ticks >= endsAt);
                if (ticks >= endsAt) {
                    boolean fromOver = strike.cubes().stream().anyMatch(p -> p.block().getY() > strike.stand().y + 0.9) || strike.hit().y > strike.stand().y + 0.6;
                    if (struck && fromOver && !strike.down() && ant.getRandom().nextInt(SHAKES_ONE_IN) == 0) {
                        int shakes = ant.act("dig_shake");
                        if (shakes > 0) {
                            endsAt = ticks + shakes;
                            strike = null;
                            go(Do.ASIDE);
                            return;
                        }
                    }
                    next(level);
                }
            }
            case ASIDE -> {
                if (strike == null) {               // she shakes her head
                    if (!ant.isActing()) {
                        next(level);
                    }
                    return;
                }
                Vec3 to = strike.stand();
                boolean there = DriverStep.isAt(ant, to, DriverStep.THERE * 1.5);
                if (there || ticks > STEP_MOST) {
                    ant.stopActing();
                    begin(level);
                } else {
                    // (her left is where x grows as she looks along z)
                    double yaw = Math.toRadians(strike.yaw());
                    boolean left = (to.x - ant.getX()) * Math.cos(yaw) + (to.z - ant.getZ()) * Math.sin(yaw) > 0;
                    ant.act(left ? "side_l" : "side_r");
                    DriverStep.turn(ant, strike.yaw(), 6.0F);
                    DriverStep.toward(ant, to, ASIDE * home.stepPace());
                }
            }
            case CALL -> {
                if (ticks == heardAt) {
                    DriverHome.Pile pile = home.pileAt(place.job, place.half);
                    if (pile != null) {
                        home.calls(level, ant, pile);
                    }
                }
                if (ticks >= Math.max(endsAt, heardAt + 1)) {
                    next(level);
                }
            }
            case OUT -> {
                BlockPos cell = DriverFace.approach(home.plan(), home.job(place.job));
                Vec3 back = Vec3.atBottomCenterOf(cell);
                if (DriverStep.walk(ant, back, ant.yBodyRot, OUT, true) || ticks > STEP_MOST || near(cell) && ant.blockPosition().equals(cell)) {
                    over = true;
                }
            }
        }
    }

    /** What she does now: the next strike at her half, or out. */
    private void next(ServerLevel level) {
        DriverHome.Pile pile = home.pileAt(place.job, place.half);
        if (pile != null && pile.free() >= DriverScoop.CALLS_AT && pile.comers.size() < DriverScoop.MOST_AT_ONE && pile.calledUntil < level.getGameTime()) {
            ant.stopActing();
            endsAt = ant.act(DriverClips.or(ant, "call", "look"));
            heardAt = DriverClips.at(ant, DriverClips.Moment.CALL_HEARD);
            go(Do.CALL);
            return;
        }
        if (pile != null && pile.cubes >= DriverHome.PILE_FULL && pile.comers.isEmpty() && !ant.hasFullMandibles()) {
            home.comes(level, ant, pile, false);    // it is in her way, and nobody comes: she clears it herself
            go(Do.OUT);
            return;
        }
        if (pile != null && pile.cubes >= DriverHome.PILE_FULL * 2) {
            go(Do.OUT);
            return;
        }
        DriverFace.Strike was = strike;
        strike = home.strike(level, ant, place.job, place.half, place.side);
        if (strike == null) {
            go(Do.OUT);
            return;
        }
        Vec3 to = strike.stand();
        double far = Math.hypot(to.x - ant.getX(), to.z - ant.getZ());
        if (far < DriverStep.THERE * 1.5 && Mth.degreesDifferenceAbs(ant.yBodyRot, strike.yaw()) < 4.0F) {
            begin(level);
        } else if (was != null && was.front() == strike.front() && far < 0.14) {
            go(Do.ASIDE);
        } else {
            go(Do.STEP);
        }
    }

    private void begin(ServerLevel level) {
        String clip = DriverClips.or(ant, strike.down() ? "dig_down" : "dig", "dig");
        ant.stopActing();
        int takes = ant.act(clip);
        swipe = DriverSwipe.of(ant.build(), DriverClips.at(ant, strike.down() ? DriverClips.Moment.DIG_DOWN_BREAK : DriverClips.Moment.DIG_BREAK)).hurried(DriverHome.pace);
        endsAt = Math.max(takes / Math.max(1, DriverHome.pace), swipe.gives() + 1);
        swapped = false;
        struck = false;
        sound = level.getBlockState(strike.cubes().get(0).block()).getSoundType(level, strike.cubes().get(0).block(), ant);
        go(Do.STRIKE);
        home.bites(level, place, strike, swipe);
    }

    private void crack(ServerLevel level, float loud, float high) {
        level.playSound(null, strike.hit().x, strike.hit().y, strike.hit().z, sound.getHitSound(), SoundSource.BLOCKS, loud * 0.6F, high + 0.15F * level.random.nextFloat());
    }
}
