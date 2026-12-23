package com.antcolonies.savanna.driver.life;

import java.util.Set;
import java.util.List;
import java.util.ArrayList;
import java.util.EnumSet;

import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

import com.antcolonies.colony.Colony;
import com.antcolonies.colony.ColonyManager;
import com.antcolonies.nav.Route;
import com.antcolonies.savanna.driver.DriverClips;
import com.antcolonies.savanna.driver.nest.DriverHome;
import com.antcolonies.savanna.driver.nest.DriverPlan;
import com.antcolonies.savanna.driver.nest.DriverStep;
import com.antcolonies.savanna.driver.nest.SoilPile;
import com.antcolonies.savanna.entity.DriverAntEntity;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/**
 * One ant's part of the hunt at dusk ({@link DriverHunt}): out along the trail, a look round where they search, a pull at
 * something in the litter, home the same way with a crumb in her jaws, and the crumb laid down beside the young. Then out again.
 */
public class DriverTrailGoal extends Goal {
    private enum Leg { OUT, SEEK, LOOK, PULL, HOME, TO_YOUNG, DROP }

    /** The longest she takes over one leg (ticks), and how often a walk may fail before she goes home by herself. */
    private static final int LEG_MOST = 2400, FAILS = 3;
    /** A crumb laid down lies there this long (ticks), then it is eaten and counts. */
    private static final int LIES = 100;
    /** A crumb of prey, for the pile that draws it: a few bits of a termite, no heap (its size, 0 to 1). */
    private static final float CRUMB = 0.006F;
    /**
     * The grubs in the room, as the curtain counts it (the queen's middle is 0, she lies along x): crumbs are laid along the
     * edge of their heap, from here to there. The heap itself is drawn by {@code client/curtain/BroodHeap}: change both.
     */
    private static final double GRUBS_FROM = 0.28, GRUBS_TO = 0.80, GRUBS_EDGE = 0.70;
    /** Her last little way to them (blocks a tick), and the longest she takes over it (ticks). */
    private static final double STEP = 0.03;
    private static final int STEPS = 80;

    private final DriverAntEntity ant;
    @Nullable
    private DriverHunt hunt;
    @Nullable
    private Colony colony;
    private Leg leg = Leg.OUT;
    private int hole, ticks, fails, clip, moment;
    private boolean done, walking;
    @Nullable
    private BlockPos goal;
    /** Where she stands to lay the crumb down beside the grubs, and the way she faces. */
    @Nullable
    private Vec3 stand;
    private float faces;
    private int steps;

    public DriverTrailGoal(DriverAntEntity ant) {
        this.ant = ant;
        setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    @Override
    public boolean canUse() {
        if (ant.getRandom().nextInt(10) != 0 || ant.isActing() || ant.hasFullMandibles() || !ant.onGround() && !ant.isClimbing()
                || !(ant.level() instanceof ServerLevel level)) {
            return false;
        }
        colony = ant.getColony();
        hunt = colony == null ? null : DriverHunt.of(colony).orElse(null);
        if (hunt == null || !hunt.goesOut() || DriverHome.of(colony).map(home -> home.isWorking(ant.getUUID())).orElse(true)
                || !colony.nest().isInside(level, ant.blockPosition())) {
            return false;
        }
        hole = hunt.setOut(level, ant, DriverHome.of(colony).orElseThrow());
        return hole >= 0;
    }

    @Override
    public void start() {
        done = false;
        fails = 0;
        go(Leg.OUT);
    }

    private void go(Leg next) {
        leg = next;
        ticks = 0;
        fails = 0;
        walking = false;
        clip = 0;
    }

    @Override
    public boolean canContinueToUse() {
        return !done && hunt != null && colony != null;
    }

    @Override
    public void stop() {
        if (hunt != null) {
            hunt.isHome(ant);
        }
        if (clip > 0) {
            ant.stopActing();
        }
        ant.getNavigator().stop();
        if (ant.isCarryingBread() && done && colony != null) { // (given up inside or on the way: it is not lost)
            ant.setCarriedSeed(ItemStack.EMPTY);
            brought();
        }
    }

    private void brought() {
        hunt.brought();
        DriverFood.of(colony).ifPresent(food -> food.add(1));
        if (ant.level() instanceof ServerLevel level) {
            ColonyManager.get(level).markChanged();
        }
    }

    @Override
    public boolean requiresUpdateEveryTick() {
        return true;
    }

    @Override
    public void tick() {
        if (!(ant.level() instanceof ServerLevel level)) {
            return;
        }
        hunt.heard(ant);
        if (++ticks > LEG_MOST) {
            done = true;
            return;
        }
        if (!hunt.goesOut() && (leg == Leg.OUT || leg == Leg.SEEK || leg == Leg.LOOK)) {
            ant.stopActing();
            ant.getNavigator().stop();
            goHome();
            return;
        }
        switch (leg) {
            case OUT -> {
                DriverHunt.Ways ways = hunt.ways(hole);
                if (along(ways == null ? null : ways.out())) {
                    go(Leg.SEEK);
                }
            }
            case SEEK -> seek();
            case LOOK -> {
                if (played("look", 0)) {
                    go(Leg.PULL);
                }
            }
            case PULL -> {
                String clip = DriverClips.or(ant, "pick_up", "pull");
                if (this.clip == 0 && ant.level() instanceof ServerLevel here) { // (she has found something: a crumb of prey before her jaws)
                    SoilPile.put(here, ahead(), Blocks.PACKED_MUD.defaultBlockState(), CRUMB, DriverClips.at(ant, DriverClips.Moment.PICK_UP));
                }
                if (played(clip, DriverClips.at(ant, DriverClips.Moment.PICK_UP))) {
                    goHome();
                }
            }
            case HOME -> {
                DriverHunt.Ways ways = hunt.ways(hole);
                if (along(ways == null ? null : ways.home())) {
                    go(Leg.TO_YOUNG);
                }
            }
            case TO_YOUNG -> toYoung(level);
            case DROP -> {
                if (played(DriverClips.or(ant, "lay_down", "drop"), DriverClips.at(ant, DriverClips.Moment.LAY_DOWN))) {
                    hole = hunt.nextHole();
                    if (hunt.goesOut() && hole >= 0 && ant.getRandom().nextInt(4) != 0) {
                        go(Leg.OUT);
                    } else {
                        done = true;
                    }
                }
            }
        }
    }

    private void goHome() {
        int nearest = hunt.homeHole();
        hole = nearest >= 0 ? nearest : hole;
        go(Leg.HOME);
    }

    /** Along the trail; true at its end. A walk that fails is tried again, then she is out of the hunt and goes home by herself. */
    private boolean along(@Nullable Route route) {
        if (route == null) {
            done = true;
            return false;
        }
        if (walking && ant.getNavigator().isDone()) {
            if (ant.blockPosition().distManhattan(route.end().cell()) <= 2) {
                return true;
            }
            walking = false;
            fails++;
        }
        if (!walking) {
            if (fails >= FAILS) {
                done = true;
                return false;
            }
            if (ticks % 10 == 1) {
                walking = ant.getNavigator().follow(route, 1.0);
                fails += walking ? 0 : 1;
            }
        }
        return false;
    }

    /** To a spot of her own round the trail's end. */
    private void seek() {
        BlockPos end = hunt.search();
        if (end == null) {
            goHome();
            return;
        }
        if (walking) {
            if (ant.getNavigator().isDone()) {
                go(Leg.LOOK);
            }
            return;
        }
        for (int i = 0; i < 4 && !walking; i++) {
            BlockPos at = end.offset(Mth.nextInt(ant.getRandom(), -DriverHunt.SEARCH, DriverHunt.SEARCH), 0, Mth.nextInt(ant.getRandom(), -DriverHunt.SEARCH, DriverHunt.SEARCH));
            BlockPos ground = DriverHunt.groundAt(ant.level(), at);
            walking = ground != null && ant.getNavigator().moveTo(ground, 1.0);
        }
        if (!walking) {
            go(Leg.LOOK);
        }
    }

    /** Plays a clip once, standing; at {@code when} (ticks) its moment comes. True when it is over. */
    private boolean played(String name, int when) {
        if (clip == 0) {
            ant.getNavigator().stop();
            clip = Math.max(20, ant.act(name));
            moment = when;
            return false;
        }
        clip--;
        if (--moment == 0 && ant.level() instanceof ServerLevel level) {
            if (leg == Leg.PULL) {
                ant.setCarriedSeed(DriverFood.of(colony).orElseThrow().piece());
            } else if (leg == Leg.DROP) {
                layDown(level);
            }
        }
        if (clip == 1) {
            clip = 0;
            return true;
        }
        return false;
    }

    /** Down in the room: to the floor beside the young. */
    private void toYoung(ServerLevel level) {
        DriverPlan plan = DriverHome.of(colony).map(DriverHome::plan).orElse(null);
        if (plan == null) {
            done = true;
            return;
        }
        if (!walking && beside(level)) {
            walking = ant.getNavigator().moveTo(BlockPos.containing(stand.x, stand.y + 0.1, stand.z), 1.0);
            if (walking) {
                return;
            }
        }
        if (!walking) {
            stand = null;
            // (not to a cell the queen lies in: her own point is near her front, her body goes on behind it)
            Vec3 at = plan.queenPlace().add(0.0, 0.1, 0.0), back = Vec3.directionFromRotation(0.0F, plan.queenYaw()).scale(-0.6);
            Set<BlockPos> hers = Set.of(BlockPos.containing(at), BlockPos.containing(at.add(back)).equals(BlockPos.containing(at)) ? plan.ground() : BlockPos.containing(at.add(back)));
            List<BlockPos> cells = new ArrayList<>(colony.nest().getNurseryCells(level));
            cells.removeAll(hers);
            if (cells.isEmpty()) {
                cells.addAll(colony.nest().getAllRoomCells(level));
                cells.removeAll(hers);
            }
            goal = cells.stream()
                    .min(java.util.Comparator.comparingDouble(cell -> cell.distSqr(plan.cell(0, DriverPlan.FLOOR, 0)) + ant.getRandom().nextDouble() * 3.0)).orElse(null);
            walking = goal != null && ant.getNavigator().moveTo(goal, 1.0);
            if (!walking) {
                go(Leg.DROP);
            }
        } else if (ant.getNavigator().isDone() && (stand == null || upToThem())) {
            go(Leg.DROP);
        }
    }

    /** Picks a place at the edge of the grubs' heap; false while no curtain says where the room's middle is. */
    private boolean beside(ServerLevel level) {
        var curtain = DriverLife.of(colony).map(life -> life.curtain(level)).orElse(null);
        steps = 0;
        if (curtain == null) {
            stand = null;
            return false;
        }
        Vector3f at = new Vector3f((float) Mth.nextDouble(ant.getRandom(), GRUBS_FROM, GRUBS_TO), 0.0F, (float) (GRUBS_EDGE + reach())).rotateY(curtain.roomTurn());
        Vector3f way = new Vector3f(0.0F, 0.0F, -1.0F).rotateY(curtain.roomTurn());
        stand = curtain.position().add(at.x, at.y, at.z);
        faces = (float) Math.toDegrees(Math.atan2(-way.x, way.z));
        return true;
    }

    /** The last little way on her own feet, then she turns to them. True when she stands there, or has tried long enough. */
    private boolean upToThem() {
        if (++steps > STEPS) {
            return true;
        }
        Vec3 way = stand.subtract(ant.position());
        double far = way.horizontalDistance();
        if (far > 0.02) {
            DriverStep.toward(ant, stand, STEP);
            turn(far > 0.1 ? (float) Math.toDegrees(Math.atan2(-way.x, way.z)) : faces);
            return false;
        }
        ant.getNavigator().stepToward(ant.position(), 1.0); // (as one closed in: nobody shuffles her aside)
        return turn(faces);
    }

    private boolean turn(float to) {
        float now = Mth.approachDegrees(ant.yBodyRot, to, 15.0F);
        ant.setYRot(now);
        ant.setYBodyRot(now);
        ant.setYHeadRot(now);
        return Mth.degreesDifferenceAbs(now, to) < 2.0F;
    }

    /** Where her jaws take up and lay down (clips.md, section 3). */
    private Vec3 ahead() {
        return ant.position().add(Vec3.directionFromRotation(0.0F, ant.yBodyRot).scale(reach()));
    }

    private double reach() {
        double far = switch (ant.build()) {
            case SMALL -> 0.06;
            case MEDIUM -> 0.10;
            case SOLDIER -> 0.20;
        };
        return far * ant.getLengthMm() / ant.build().commonest;
    }

    private void layDown(ServerLevel level) {
        if (!ant.isCarryingBread()) {
            return;
        }
        ant.setCarriedSeed(ItemStack.EMPTY);
        SoilPile.put(level, ahead(), Blocks.PACKED_MUD.defaultBlockState(), CRUMB, LIES);
        brought();
    }
}
