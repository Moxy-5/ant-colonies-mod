package com.antcolonies.savanna.driver.nest;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import com.antcolonies.savanna.driver.DriverClips;
import com.antcolonies.savanna.driver.life.DriverRules;
import com.antcolonies.savanna.entity.DriverAntEntity;

import org.jetbrains.annotations.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * A driver ant that carries the dug soil out: she scoops a load together from the soil behind a digger, hug by hug, takes it in
 * her jaws ({@link DriverScoop}), backs off, turns, takes it up the slope and lets it go at the foot of the heap round the tree, where it is lowest. One that is
 * met with a load in her jaws (a reload, a fright) goes on with it.
 */
public final class DriverHaulGoal extends Goal {
    private enum Do {
        WALK, STEP, PACK, DUCK, BACK, CARRY, EDGE, DROP, LEAVE
    }

    /** Ticks she may walk without coming nearer ({@link DriverHeadway}), and ticks a few steps may take. */
    private static final int WALK_MOST = 300, STEP_MOST = 160;
    /** No place at the heap: she asks again after so many ticks, so many times. */
    private static final int ASK_AGAIN = 40, ASKS = 6;
    /** Her steps (blocks a tick), and how much quicker than others one comes who was called. */
    private static final double STEP = 0.028, HURRIES = 1.3;

    private final DriverAntEntity ant;
    private final DriverHeadway headway = new DriverHeadway();
    @Nullable
    private DriverHome home;
    @Nullable
    private DriverHome.Pile pile;
    @Nullable
    private BlockPos heapAt;
    private final Set<BlockPos> noWay = new HashSet<>();
    /** Where she stood before she went up to the heap's foot. */
    @Nullable
    private BlockPos cameFrom;
    private Do now = Do.WALK;
    private int asked, ticks, momentAt, endsAt;
    private int[] hugs = {};
    private boolean done, over, called;
    private Vec3 stand = Vec3.ZERO;
    private float yaw;

    public DriverHaulGoal(DriverAntEntity ant) {
        this.ant = ant;
        setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    @Override
    public boolean canUse() {
        if (ant.isClimbing() || ant.isActing()) {
            return false;
        }
        boolean loaded = ant.getCarriedBlock() != null;
        if (!loaded && (ant.hasFullMandibles() || ant.getRandom().nextInt(6) != 0 && !isHers() || !DriverRules.mayDig(ant))) {
            return false;
        }
        home = DriverDigGoal.homeOf(ant);
        if (home == null || home.plan() == null) {
            ant.setCarriedBlock(null);              // (she has no home to carry it for any more)
            return false;
        }
        if (loaded) {
            if (home.loadOf(ant) > 0) {
                return true;
            }
            ant.setCarriedBlock(null);              // (that soil was brought to the heap while she was away)
            return false;
        }
        if (home.isAtPlace(ant.getUUID())) {
            return false;                           // (she digs; when the pile is in her way she says so herself)
        }
        pile = home.takePile((ServerLevel) ant.level(), ant);
        return pile != null;
    }

    private boolean isHers() {
        DriverHome of = DriverDigGoal.homeOf(ant);
        return of != null && of.isComingForAPile(ant.getUUID());
    }

    @Override
    public boolean canContinueToUse() {
        return !over && home != null && ant.hurtTime == 0;
    }

    @Override
    public boolean requiresUpdateEveryTick() {
        return true;
    }

    @Override
    public void start() {
        over = false;
        done = false;
        noWay.clear();
        asked = 0;
        if (ant.getCarriedBlock() != null) {
            toHeap((ServerLevel) ant.level());
        } else {
            go(Do.WALK);
            DriverScoop.Comer hers = pile.comer(ant.getUUID());
            called = hers != null && hers.called;
            toPile();
        }
    }

    @Override
    public void stop() {
        ant.getNavigator().stop();
        if (home != null) {
            if (pile != null) {
                home.givesUp((ServerLevel) ant.level(), pile, ant);
            }
            if (ant.getCarriedBlock() == null) {
                home.carriesNoMore(ant);
            }
        }
        if (ant.hurtTime == 0 && (now == Do.PACK || now == Do.DROP || now == Do.DUCK)) { // (hurt: she flinches now)
            ant.stopActing();
        }
        pile = null;
        heapAt = null;
        home = null;
    }

    private void go(Do next) {
        now = next;
        ticks = 0;
        headway.begins();
    }

    /** The finished cell she comes to a pile from: the pile's own, or the one before the half dug block it lies in. */
    private BlockPos cellOf(DriverHome.Pile of) {
        return DriverFace.approach(home.plan(), home.job(of.job));
    }

    private void toPile() {
        BlockPos cell = cellOf(pile);
        if (!ant.getNavigator().moveTo(cell, called ? HURRIES : 1.0) && !near(cell)) {
            home.outOfReach((ServerLevel) ant.level(), ant, pile);
            over = true;
        }
    }

    private boolean near(BlockPos cell) {
        return Math.abs(ant.getX() - cell.getX() - 0.5) < 0.75 && Math.abs(ant.getZ() - cell.getZ() - 0.5) < 0.75 && Math.abs(ant.getY() - cell.getY()) < 1.1;
    }

    @Override
    public void tick() {
        if (home == null || !(ant.level() instanceof ServerLevel level)) {
            return;
        }
        ticks++;
        if (pile != null && now.ordinal() < Do.DUCK.ordinal() && !done && !home.isFor(pile, ant)) {
            over = true;
            return;
        }
        switch (now) {
            case WALK -> {
                BlockPos cell = cellOf(pile);
                if (near(cell) && DriverStep.rests(ant) && !ant.isClimbing() && (ant.getNavigator().isDone() || ant.blockPosition().equals(cell))) {
                    ant.getNavigator().stop();
                    go(Do.STEP);
                } else if (headway.isLost(ant, WALK_MOST)) {
                    over = true;
                } else if (ticks % 20 == 0) {
                    if (ant.getNavigator().isDone()) {
                        toPile();
                    } else {
                        home.stillComing(level, pile, ant);
                    }
                }
            }
            case STEP -> {
                DriverScoop.Comer hers = pile.comer(ant.getUUID());
                if (hers.stand == null) {
                    float wall = DriverScoop.wall(home.job(pile.job));
                    DriverFace.Loading loading = DriverScoop.spot(level, home.plan(), pile.dirt, ant, wall, home.inTheWay(level, pile, ant));
                    loading = loading == null ? DriverFace.loading(home.plan(), pile.at, pile.half, wall, DriverScoop.from(ant)) : loading;
                    hers.stand = stand = loading.stand();
                    yaw = loading.yaw();
                }
                if (pile.lying() <= 0) {
                    over = true;
                } else if (DriverStep.walk(ant, stand, yaw, STEP, false)) {
                    endsAt = Math.max(1, ant.act(DriverScoop.clip(ant)));
                    momentAt = DriverScoop.liftsAt(ant);
                    hugs = DriverScoop.hugs(ant);
                    done = false;
                    home.stillComing(level, pile, ant);
                    go(Do.PACK);
                } else if (ticks > STEP_MOST) {
                    over = true;
                }
            }
            case PACK -> {
                DriverStep.toward(ant, stand, 0.004);
                for (int i = 0; i < hugs.length && !done; i++) {
                    if (ticks == hugs[i]) {
                        int load = pile.comer(ant.getUUID()).load;
                        Vec3 before = stand.add(Vec3.directionFromRotation(0, yaw).scale(DriverScoop.from(ant)));
                        if (home.scoops(level, pile, ant, Math.round((i + 1.0F) * load / hugs.length), before)) {
                            level.playSound(null, before.x, before.y, before.z, pile.soil.getSoundType().getHitSound(), SoundSource.BLOCKS, 0.05F, 1.5F + 0.2F * ant.getRandom().nextFloat());
                        }
                    }
                }
                if (!done && ticks >= momentAt) {
                    done = true;
                    BlockState soil = pile.soil;
                    if (home.lift(level, pile, ant) <= 0) {
                        over = true;
                        return;
                    }
                    ant.setCarriedBlock(soil);
                }
                if (ticks >= endsAt) {
                    boolean shower = pile.shown != null && pile.shown.throwsNow() && ant.getRandom().nextInt(3) == 0;
                    if (shower && ant.act("duck") > 0) {
                        go(Do.DUCK);
                    } else {
                        go(Do.BACK);
                    }
                }
            }
            case DUCK -> {
                if (!ant.isActing()) {
                    go(Do.BACK);
                }
            }
            case BACK -> {
                // back off the pile first, then she may turn round
                Vec3 behind = stand.subtract(Vec3.directionFromRotation(0, yaw).scale(0.12));
                BlockPos cell = cellOf(pile);
                boolean backed = ticks > 6 && DriverStep.isAt(ant, behind, 0.03) || ticks > 24;
                if (!backed) {
                    DriverStep.toward(ant, behind, STEP * 0.5);
                } else if (ant.blockPosition().equals(cell) || near(cell) && ticks > STEP_MOST || ticks > 2 * STEP_MOST) {
                    pile = null;
                    toHeap(level);
                } else {
                    DriverStep.walk(ant, Vec3.atBottomCenterOf(cell), ant.yBodyRot, STEP, false);
                }
            }
            case CARRY -> {
                if (heapAt == null) {               // (every place is taken, or no way there just now)
                    ant.getNavigator().stop();
                    if (ticks >= ASK_AGAIN) {
                        if (++asked > ASKS) {
                            dropHere(level);
                        } else {
                            noWay.clear();
                            toHeap(level);
                        }
                    }
                } else if (ant.getNavigator().isDone() && DriverStep.rests(ant)) {
                    // (her way may have ended on the loose soil beside it: near enough)
                    if (Math.abs(ant.getY() - heapAt.getY()) < 1.3 && Math.hypot(ant.getX() - heapAt.getX() - 0.5, ant.getZ() - heapAt.getZ() - 0.5) < 1.4
                            || stands(level).stream().anyMatch(s -> ant.blockPosition().equals(s) || near(s) && ant.blockPosition().distManhattan(s) < 2)) {
                        cameFrom = stands(level).stream().min(java.util.Comparator.comparingDouble(s -> s.distToCenterSqr(ant.position()))).orElse(null);
                        go(Do.EDGE);
                    } else if (ticks > 40) {
                        noWay.add(heapAt);
                        toHeap(level);
                    }
                } else if (headway.isLost(ant, WALK_MOST)) {
                    noWay.add(heapAt);
                    toHeap(level);
                }
            }
            case EDGE -> {
                // up to the heap's foot: her middle at the edge of its block, or as near as the soil that lies there lets her
                Vec3 middle = Vec3.atBottomCenterOf(heapAt);
                yaw = DriverStep.yawTo(ant, middle);
                Vec3 ahead = middle.subtract(ant.position());
                double far = Math.hypot(ahead.x, ahead.z);
                boolean stuck = false;
                if (far > 0.5) {
                    double x = ant.getX(), z = ant.getZ();
                    DriverStep.walk(ant, middle, yaw, STEP, false);
                    stuck = ticks > 15 && Math.hypot(ant.getX() - x, ant.getZ() - z) < STEP * 0.2 && DriverStep.turn(ant, yaw, 1.0F);
                }
                if (far <= 0.5 || stuck || ticks > STEP_MOST) {
                    endsAt = Math.max(2, ant.act("drop"));
                    momentAt = DriverClips.at(ant, DriverClips.Moment.DROP_GO);
                    done = false;
                    go(Do.DROP);
                }
            }
            case DROP -> {
                if (!done && ticks >= momentAt) {
                    done = true;
                    letGo(level, ant.position().add(Vec3.directionFromRotation(0, ant.yBodyRot).scale(0.2)));
                }
                if (ticks >= endsAt) {
                    go(Do.LEAVE);
                }
            }
            case LEAVE -> {
                // off the loose soil again, to where the shared legs know the ground
                if (cameFrom == null || ticks > STEP_MOST / 2 || DriverStep.isAt(ant, Vec3.atBottomCenterOf(cameFrom), 0.3)) {
                    over = true;
                } else {
                    DriverStep.walk(ant, Vec3.atBottomCenterOf(cameFrom), ant.yBodyRot, STEP, false);
                }
            }
        }
    }

    private List<BlockPos> stands(ServerLevel level) {
        return heapAt == null ? List.of() : home.heap().stands(level, heapAt);
    }

    /** On to the heap, to where it is lowest for what it should bear. */
    private void toHeap(ServerLevel level) {
        go(Do.CARRY);
        home.carries(level, ant);
        for (int tries = 0; tries < 4;) {
            heapAt = home.heap().next(level, home.plan().mouth(home.nearerHole(ant.position())), b -> !noWay.contains(b) && home.sharesHeap(ant.getUUID(), b));
            if (heapAt == null) {
                return;
            }
            List<BlockPos> stands = new ArrayList<>(stands(level));
            if (!stands.isEmpty()) {                // (in the midst of the loose soil nobody can stand: on to the next)
                tries++;
                if (ant.getNavigator().moveTo(stands, 1.0)) {
                    home.heapFor(ant.getUUID(), heapAt);
                    return;
                }
            }
            noWay.add(heapAt);
        }
        heapAt = null;
    }

    private void letGo(ServerLevel level, Vec3 at) {
        BlockState soil = ant.getCarriedBlock();
        ant.setCarriedBlock(null);
        int load = home.takeLoad(ant);
        if (soil != null && load > 0 && heapAt != null) {
            home.pour(level, heapAt, at, soil, load);
            level.playSound(null, at.x, at.y, at.z, soil.getSoundType().getStepSound(), SoundSource.BLOCKS, 0.12F, 1.5F);
        }
    }

    /** No way to the heap at all: she lets it go where she stands, and it is counted to the heap (rather than lying in everybody's way). */
    private void dropHere(ServerLevel level) {
        BlockState soil = ant.getCarriedBlock();
        ant.setCarriedBlock(null);
        home.leaves(level, soil, home.takeLoad(ant));
        over = true;
    }
}
