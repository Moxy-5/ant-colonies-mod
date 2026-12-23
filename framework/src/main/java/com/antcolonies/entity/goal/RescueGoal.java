package com.antcolonies.entity.goal;

import java.util.Comparator;
import java.util.EnumSet;
import java.util.List;

import org.jetbrains.annotations.Nullable;

import com.antcolonies.colony.Colony;
import com.antcolonies.entity.AbstractAntEntity;
import com.antcolonies.entity.Wounds;
import com.antcolonies.entity.body.Placement;
import com.antcolonies.entity.load.FrameworkLoads;
import com.antcolonies.fight.FightNumbers;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Rescue (M8 step 5, {@code docs/DESIGN.md} "Step 5, rescue and wound care"). Real (Frank et al. 2017, "Saving the
 * injured"): a Megaponera hurt in a fight calls for help with a smell from its head; a nestmate near it comes, pulls off
 * the termites clinging to it and carries it home in its jaws; at home it is set down and tended. Two jobs in one goal:
 * <ul>
 * <li>with a hurt nestmate in its jaws ({@link FrameworkLoads#HURT}) and nothing else leading it (a raid column takes its
 * raiders home itself), it walks it to the room the hurt rest in ({@code Nest.getHurtRoomCells}) and sets it down;</li>
 * <li>free, it hears a nestmate of its colony calling within its species' {@code rescue.help_reach}, walks to it, pulls a
 * clamped foe off ({@code field_pull_ticks}, a living one killed first) and, if it has legs gone, takes it up.</li>
 * </ul>
 * The legs walk it; this goal only says where.
 *
 * <p><b>"Still With Me?"</b> (2026-12-22): laid down in the hurt room, the nestmate is not simply left. The rescuer lets
 * go, steps back, walks round to its head, bends and touches it with the antennae, and waits; the hurt one lifts its head
 * a little and one antenna to meet them; two more touches, and the rescuer goes. About 10 seconds. Real: hurt Megaponera
 * fold their legs up to be carried, and in the nest their nestmates come to them and feel them over with the antennae
 * (Frank et al. 2017 and 2018). My picks: the hold (by the waist, on its back, head first) and the answer. Only when
 * nothing presses ({@link #pressed}); whatever breaks in on it, the rescuer is free at once and the hurt one gets up by
 * itself ({@link AbstractAntEntity#layOnItsBack}: it lies only as long as it is asked to). Nothing of it is saved.
 */
public class RescueGoal extends Goal {
    /** It gives up walking to a hurt nestmate after this long (ticks). */
    private static final int WALK_TICKS = 400;
    /** It gives up carrying one to the hurt room after this long (ticks), setting it down where it is. */
    private static final int CARRY_TICKS = 2400;

    private final AbstractAntEntity ant;
    @Nullable
    private AbstractAntEntity patient;
    private int walking;
    private int working;
    private int replan;
    @Nullable
    private BlockPos room;
    private final LeftAlone noWayTo = new LeftAlone();

    // The setting down in the hurt room and "Still With Me?". Lengths are shares of a body's length, the times ticks (the
    // clips', with the few ticks they blend in); the same numbers draw it offline (tools/rescue_look.py). My picks.
    private static final double HEAD_AHEAD = 0.44, BACK = 0.17, ROUND = 0.78, ASK_AHEAD = 0.82, LEAVE = 0.3;
    private static final int DOWN_TICKS = 21, ASK_TICKS = 111, ASK_ANSWER = 40, LIES_ON = 20;
    /** How far it steps in a tick, going round (a share of its length), and how fast it turns (degrees). */
    private static final double STEP = 0.034;
    private static final float TURN = 12.0F;
    /** A part of the scene that is not done after this long is given up (a step it cannot make). */
    private static final int PART_TICKS = 100;
    /** How far (blocks) it knows of other hurt nestmates still to be fetched. */
    private static final double OTHERS_REACH = 48.0;
    /** The headings it may turn to for room (degrees from the one it came in with). */
    private static final int[] TURNS = {0, 45, -45, 90, -90, 135, -135, 180};

    /** The parts of it, in order. */
    private enum Scene { NONE, TURN, LAY_DOWN, STEP_BACK, GO_ROUND, ASK, LEAVE }

    private Scene scene = Scene.NONE;
    private long since;
    private float heading;
    /** The way round to its head (empty: no room for it, or something presses: it is only laid down). */
    private List<Vec3> way = List.of();
    private int leg;
    /** Whether it goes round on the hurt one's left (which, on its back, is the right side of its heading). */
    private boolean onItsLeft;
    @Nullable
    private AbstractAntEntity laid;
    private Vec3 laidAt = Vec3.ZERO;

    public RescueGoal(AbstractAntEntity ant) {
        this.ant = ant;
        setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    /**
     * Whether this insect may help a hurt nestmate: fit and free to be called away to help (whole, no wound open, not
     * fighting, jaws empty, not carried; the one judge, review R6-7).
     */
    public static boolean mayHelp(AbstractAntEntity ant) {
        return ant.mayBeCalledAway(AbstractAntEntity.Call.HELP);
    }

    /**
     * The calling nestmates of its colony within its species' help reach that it can help, nearest first: never one
     * to be carried that is too big for it ({@link AbstractAntEntity#bigEnoughToCarry}, review R6-10), unless a living
     * foe clings to it (any nestmate can pull that off).
     */
    public static List<AbstractAntEntity> callers(ServerLevel level, AbstractAntEntity ant) {
        Colony colony = ant.getColony();
        FightNumbers.Rescue n = Wounds.numbers(ant);
        if (colony == null || n == null) {
            return List.of();
        }
        return level.getEntitiesOfClass(AbstractAntEntity.class, ant.getBoundingBox().inflate(n.helpReach()),
                        other -> other != ant && colony.getId().equals(other.getColonyId()) && other.isCallingForHelp()
                                && other.tender() == null && other.careTaker(AbstractAntEntity.CareJob.RESCUE) == null
                                && (other.clamp().isLiving() || !other.isCarriable() || ant.bigEnoughToCarry(other)))
                .stream().sorted(Comparator.comparingDouble(other -> other.distanceToSqr(ant))).toList();
    }

    @Override
    public boolean canUse() {
        if (!(ant.level() instanceof ServerLevel level)) {
            return false;
        }
        if (ant.isCarrying(FrameworkLoads.HURT)) {
            return ant.carriedNestmate() != null;
        }
        if ((ant.tickCount + ant.getId()) % 20 != 0) {
            return false;
        }
        // The nearest caller nobody is on the way to yet, claimed as it is picked (review R3-35: every free nestmate in
        // reach set off for the same hurt ant); never one it just found no way to (review R3-11).
        AbstractAntEntity caller = callerToGoTo(level);
        patient = caller != null && caller.claimCare(AbstractAntEntity.CareJob.RESCUE, ant.getUUID(),
                level.getGameTime() + AbstractAntEntity.CARE_CLAIM_TICKS) ? caller : null; // (none kept unclaimed: isGoingToACaller)
        return patient != null;
    }

    /**
     * The caller it would go to now, or null: it may help and answers calls, and the nearest caller in reach it can help
     * that it did not just find no way to. Also asked by a species' walk home, which stands aside for it (review R6-5).
     */
    @Nullable
    public AbstractAntEntity callerToGoTo(ServerLevel level) {
        if (!mayHelp(ant) || !ant.answersHelpCalls()) {
            return null;
        }
        return callers(level, ant).stream().filter(other -> !noWayTo.is(other)).findFirst().orElse(null);
    }

    /** Whether it is on its way to a hurt nestmate or working on one (not yet carrying it). */
    public boolean isGoingToACaller() {
        return patient != null && !ant.isCarrying(FrameworkLoads.HURT);
    }

    @Override
    public boolean requiresUpdateEveryTick() {
        return scene != Scene.NONE; // (small steps and clips to the tick; else every other tick, as any goal)
    }

    @Override
    public boolean canContinueToUse() {
        if (laid != null) {
            return scene != Scene.NONE && laid.isAlive() && laid.isLaid() && laid.getActivity() != AbstractAntEntity.ACTIVITY_GETS_UP
                    && laid.position().distanceToSqr(laidAt) < 0.1 * 0.1 && Placement.onFloor(laid)
                    && mayHelp(ant) && ant.getTarget() == null && Placement.onFloor(ant)
                    && ant.level().getGameTime() - since < Math.max(PART_TICKS, ASK_TICKS + 1);
        }
        if (ant.isCarrying(FrameworkLoads.HURT)) {
            return ant.carriedNestmate() != null && walking < CARRY_TICKS;
        }
        return patient != null && patient.isAlive() && patient.needsRescue() && mayHelp(ant) && walking < WALK_TICKS
                && (patient.tender() == null || patient.tender().equals(ant.getUUID()));
    }

    @Override
    public void start() {
        walking = 0;
        working = 0;
        replan = 0;
        room = null;
        endScene();
    }

    /** The scene is over, or broken off: the rescuer is free (the hurt one gets up when nobody asks it to lie on). */
    private void endScene() {
        if (scene != Scene.NONE) {
            ant.setActivity(AbstractAntEntity.ACTIVITY_NONE);
            com.antcolonies.ColonyFrameworkMod.LOGGER.debug("[rescue] {} at {} broken off in {} after {} ticks: may help {}, target {}, on the ground {}, "
                    + "the hurt one doing {}, goals {}", ant.getName().getString(), ant.position(), scene, ant.level().getGameTime() - since, mayHelp(ant),
                    ant.getTarget(), Placement.onFloor(ant), laid == null ? "-" : laid.getActivity(), ant.runningGoals());
        }
        scene = Scene.NONE;
        way = List.of();
        laid = null;
    }

    @Override
    public void stop() {
        endScene();
        ant.getNavigator().stop();
        if (ant.isCarrying(FrameworkLoads.HURT) && walking >= CARRY_TICKS && ant.level() instanceof ServerLevel level) {
            setDown(level); // it could not get it to the room: it sets it down where it is
        }
        if (patient != null) {
            patient.releaseCare(AbstractAntEntity.CareJob.RESCUE, ant.getUUID());
        }
        patient = null;
    }

    @Override
    public void tick() {
        if (!(ant.level() instanceof ServerLevel level)) {
            return;
        }
        if (scene != Scene.NONE) {
            playScene(level);
            return;
        }
        if (ant.isCarrying(FrameworkLoads.HURT)) {
            carryHome(level);
            return;
        }
        if (patient == null) {
            return;
        }
        patient.claimCare(AbstractAntEntity.CareJob.RESCUE, ant.getUUID(), level.getGameTime() + AbstractAntEntity.CARE_CLAIM_TICKS);
        double reach = (ant.getBbWidth() + patient.getBbWidth()) * 0.5 + 0.3;
        if (ant.distanceToSqr(patient) > reach * reach) {
            walking++;
            working = 0;
            if ((--replan <= 0 || ant.getNavigator().isDone()) && !ant.getNavigator().moveTo(patient.blockPosition(), 1.2)) { // it hurries to the call
                noWayTo.leave(patient); // no way to it: the job ends, and another caller is heard (review R3-11)
                walking = WALK_TICKS;
            } else if (replan <= 0) {
                replan = 20;
            }
            return;
        }
        ant.getNavigator().stop();
        face(patient.getX(), patient.getZ());
        ant.getLookControl().setLookAt(patient);
        FightNumbers.Rescue n = Wounds.numbers(patient);
        if (patient.clamp().isOn()) {
            // Pulling the clinging foe off: the hurt one holds still for it.
            patient.tendedBy(ant.getUUID(), level.getGameTime() + 40);
            if (++working >= (n != null ? n.fieldPullTicks() : 200)) {
                working = 0;
                patient.clamp().takeOff(level); // a living one is killed first, its head then pulled off
            }
            return;
        }
        if (patient.isCarriable() && ant.pickUpHurt(patient)) {
            walking = 0;
            patient = null;
            return;
        }
        if (patient.isCarriable() && !ant.bigEnoughToCarry(patient)) {
            // Review R6-10: the foe pulled off, but too big for it to carry: it leaves it calling for a bigger nestmate
            // (it is no caller of this one's any more, `callers`).
            patient.releaseCare(AbstractAntEntity.CareJob.RESCUE, ant.getUUID());
            patient = null;
            return;
        }
        patient.callForHelp(0); // free of the foe and fit to walk: it walks home itself
        patient = null;
    }

    /** Walks the nestmate it carries to the hurt room and sets it down there (anywhere in the nest if it has none). */
    private void carryHome(ServerLevel level) {
        walking++;
        Colony colony = ant.getColony();
        if (colony == null) {
            setDown(level);
            return;
        }
        if (room == null) {
            List<BlockPos> cells = colony.nest().getHurtRoomCells(level);
            room = cells.isEmpty() ? colony.nest().getEntrance() : cells.get(ant.getRandom().nextInt(cells.size()));
        }
        boolean inRoom = ant.blockPosition().distManhattan(room) <= 1
                || colony.nest().isInside(level, ant.blockPosition()) && ant.getNavigator().isDone() && ant.blockPosition().distManhattan(room) <= 3;
        if (inRoom) {
            ant.getNavigator().stop();
            beginScene(level);
            return;
        }
        if ((--replan <= 0 || ant.getNavigator().isDone()) && !ant.getNavigator().moveTo(room, 1.0)) {
            walking = CARRY_TICKS; // no way to the room: it sets its nestmate down here (review R3-11; before, it searched again and again for 4 minutes)
        } else if (replan <= 0) {
            replan = 40;
        }
    }

    /**
     * Sets the nestmate it carries down. Set down outside the nest (the room out of reach, or no room), it calls for help
     * no more for this wound (BUGS 175: else the next nestmate picked it up and the carry failed again, for ever): it
     * limps in by itself, or stays.
     */
    private void setDown(ServerLevel level) {
        AbstractAntEntity hurt = ant.carriedNestmate();
        ant.setDownHurt();
        Colony colony = ant.getColony();
        FightNumbers.Rescue n = hurt == null ? null : Wounds.numbers(hurt);
        if (hurt != null && n != null && (colony == null || !colony.nest().isInside(level, hurt.blockPosition()))) {
            hurt.holdHelpCalls(level.getGameTime() + n.healTicks());
        }
    }

    // --- laid down in the hurt room, and "Still With Me?" ---

    /** In the hurt room: it looks for room to lay its nestmate down in front of it, and to walk round to its head. */
    private void beginScene(ServerLevel level) {
        AbstractAntEntity hurt = ant.carriedNestmate();
        if (hurt == null || !ant.draws(hurt) || ant.bodyLength() <= 0.0 || ant.isClimbing() || !ant.onGround() || pressed(level, hurt)) {
            setDown(level);
            return;
        }
        // The least turn at which it can be laid down with room to go round it, if there is one with nobody in the way there
        // (the other hurt rest here too); else only laid down, at the least turn it can be.
        List<BlockPos> cells = ant.getColony().nest().getHurtRoomCells(level);
        int first = ant.getRandom().nextBoolean() ? 1 : -1;
        boolean found = false;
        boolean foundClear = false;
        for (int turn : TURNS) {
            float yaw = ant.yBodyRot + turn;
            Vec3 there = ahead(ant.position(), yaw, ant.heldAhead(hurt));
            if (!cells.contains(BlockPos.containing(there)) || !lies(level, hurt, yaw)) {
                continue;
            }
            boolean clear = clear(level, hurt, there);
            if (!found || clear && !foundClear) {
                found = true;
                foundClear = clear;
                heading = yaw;
            }
            for (int side : clear ? new int[] {first, -first} : new int[0]) {
                List<Vec3> round = wayRound(hurt, yaw, side);
                if (round.stream().allMatch(at -> stands(level, ant, at)) && clear(level, hurt, round.get(3))) {
                    heading = yaw;
                    way = round;
                    onItsLeft = side > 0;
                    begin(level, Scene.TURN);
                    return;
                }
            }
        }
        if (found) {
            begin(level, Scene.TURN);
        } else {
            setDown(level);
        }
    }

    /** Whether no other insect stands or lies in the way of a body there. */
    private boolean clear(ServerLevel level, AbstractAntEntity hurt, Vec3 at) {
        double reach = 0.4 * hurt.bodyLength();
        return level.getEntitiesOfClass(AbstractAntEntity.class, new AABB(at, at).inflate(reach, 0.3, reach),
                other -> other != ant && other != hurt).isEmpty();
    }

    private void begin(ServerLevel level, Scene part) {
        scene = part;
        since = level.getGameTime();
        ant.setActivity(switch (part) {
            case NONE -> AbstractAntEntity.ACTIVITY_NONE;
            case TURN, GO_ROUND, LEAVE -> AbstractAntEntity.ACTIVITY_GOES_ROUND;
            case LAY_DOWN -> AbstractAntEntity.ACTIVITY_LAYS_DOWN;
            case STEP_BACK -> AbstractAntEntity.ACTIVITY_BACKS;
            case ASK -> AbstractAntEntity.ACTIVITY_ASKS;
        });
    }

    private void playScene(ServerLevel level) {
        if (laid != null && !canContinueToUse()) {
            endScene(); // (it may be asked to go on once before it is asked whether to)
            return;
        }
        long now = level.getGameTime();
        int t = (int) (now - since);
        if (laid != null) {
            if ((now + ant.getId()) % 10 == 0 && pressed(level, laid)) {
                scene = Scene.NONE; // (ends with this tick: canContinueToUse)
                ant.setActivity(AbstractAntEntity.ACTIVITY_NONE);
                return;
            }
            if (scene != Scene.LEAVE) { // it lies there while its rescuer is with it; other carers wait
                laid.layOnItsBack(now + LIES_ON);
                laid.tendedBy(ant.getUUID(), now + LIES_ON);
            }
        }
        switch (scene) {
            case TURN -> {
                if (turnTo(heading) || t > PART_TICKS) {
                    begin(level, Scene.LAY_DOWN);
                }
            }
            case LAY_DOWN -> {
                if (t >= DOWN_TICKS) {
                    layDown(level);
                }
            }
            case STEP_BACK -> {
                if (stepTo(way.get(0), 0.7 * STEP)) {
                    leg = 1;
                    begin(level, Scene.GO_ROUND);
                }
            }
            case GO_ROUND -> {
                Vec3 to = way.get(leg);
                if (leg < 4) {
                    turnTo(yawTo(to));
                    if (stepTo(to, STEP)) {
                        leg++;
                    }
                } else if (turnTo(yawTo(to))) { // (the last point is the hurt one's head: it faces it)
                    begin(level, Scene.ASK);
                }
            }
            case ASK -> {
                if (t == ASK_ANSWER) {
                    laid.answerRescuer(onItsLeft);
                }
                if (t >= ASK_TICKS) {
                    begin(level, Scene.LEAVE);
                }
            }
            case LEAVE -> {
                if (stepTo(way.get(5), 0.7 * STEP) || t > LIES_ON / 2) {
                    scene = Scene.NONE;
                    ant.setActivity(AbstractAntEntity.ACTIVITY_NONE);
                }
            }
            case NONE -> {
            }
        }
    }

    /** The jaws are down at the floor: it lets go, and, if there is room and nothing presses, goes round to its head. */
    private void layDown(ServerLevel level) {
        AbstractAntEntity hurt = ant.carriedNestmate();
        List<Vec3> round = way;
        Vec3 there = hurt == null ? null : ahead(ant.position(), ant.yBodyRot, ant.heldAhead(hurt));
        setDown(level);
        if (hurt == null || round.isEmpty() || !hurt.isLaid() || hurt.position().distanceToSqr(there) > 0.05 * 0.05 || pressed(level, hurt)) {
            endScene();
            return;
        }
        laid = hurt;
        laidAt = hurt.position();
        hurt.layOnItsBack(level.getGameTime() + LIES_ON);
        hurt.tendedBy(ant.getUUID(), level.getGameTime() + LIES_ON);
        begin(level, Scene.STEP_BACK);
    }

    /**
     * Whether something is more pressing than asking a nestmate how it is: trouble here, a fight order, or another hurt
     * nestmate still to be fetched.
     */
    private boolean pressed(ServerLevel level, AbstractAntEntity hurt) {
        Colony colony = ant.getColony();
        if (colony == null || colony.isAlarmed(level, ant.blockPosition()) || ant.getTarget() != null || ant.getFightSpot() != null) {
            return true;
        }
        return !level.getEntitiesOfClass(AbstractAntEntity.class, ant.getBoundingBox().inflate(OTHERS_REACH),
                other -> other != hurt && other != ant && colony.getId().equals(other.getColonyId())
                        && other.waitsForRescue(level)).isEmpty();
    }

    /**
     * The places of the scene, the nestmate held at this heading: a step back, out to the side past it, beside its head,
     * at its head, the head itself, and a step off again. Side 1: to the right of the heading, -1: to the left.
     */
    private List<Vec3> wayRound(AbstractAntEntity hurt, float yaw, int side) {
        double mine = ant.bodyLength();
        double its = hurt.bodyLength();
        Vec3 from = ant.position();
        Vec3 head = ahead(from, yaw, ant.heldAhead(hurt) + HEAD_AHEAD * its);
        float out = yaw + 90.0F * side;
        double wide = ROUND * (mine + its) / 2.0;
        return List.of(ahead(from, yaw, -BACK * mine), ahead(ahead(from, yaw, (0.35 - BACK) * mine), out, wide),
                ahead(ahead(head, yaw, -0.1 * mine), out, wide), ahead(head, out, ASK_AHEAD * mine), head,
                ahead(head, out, (ASK_AHEAD + LEAVE) * mine));
    }

    private static Vec3 ahead(Vec3 from, float yaw, double blocks) {
        double a = yaw * Mth.DEG_TO_RAD;
        return from.add(-Math.sin(a) * blocks, 0.0, Math.cos(a) * blocks);
    }

    /** Whether the whole of it can lie there, head to tail, on level floor. */
    private boolean lies(ServerLevel level, AbstractAntEntity hurt, float yaw) {
        double middle = ant.heldAhead(hurt);
        double half = 0.4 * hurt.bodyLength();
        return stands(level, hurt, ahead(ant.position(), yaw, middle)) && stands(level, hurt, ahead(ant.position(), yaw, middle + half))
                && stands(level, hurt, ahead(ant.position(), yaw, middle - half));
    }

    /** Whether this body has room and floor there. */
    private static boolean stands(ServerLevel level, AbstractAntEntity body, Vec3 at) {
        AABB box = body.getType().getDimensions().scale(body.getScale()).makeBoundingBox(at).deflate(0.01);
        return level.noBlockCollision(body, box) && !level.noBlockCollision(body, box.move(0.0, -0.1, 0.0));
    }

    /** One small step straight there, whichever way it faces. True once there. */
    private boolean stepTo(Vec3 to, double share) {
        Vec3 way = new Vec3(to.x - ant.getX(), 0.0, to.z - ant.getZ());
        double left = way.length();
        double step = share * ant.bodyLength();
        if (left > 0.01) {
            ant.move(MoverType.SELF, left <= step ? way : way.scale(step / left));
        }
        return left <= Math.max(step, 0.01);
    }

    private float yawTo(Vec3 at) {
        double dx = at.x - ant.getX();
        double dz = at.z - ant.getZ();
        return dx * dx + dz * dz < 1.0E-4 ? ant.yBodyRot : (float) (Mth.atan2(dz, dx) * Mth.RAD_TO_DEG) - 90.0F;
    }

    /** Turns some of the way to this heading, the whole body. True once it has it. */
    private boolean turnTo(float yaw) {
        float now = Mth.approachDegrees(ant.yBodyRot, yaw, TURN);
        ant.setYRot(now);
        ant.setYBodyRot(now);
        ant.setYHeadRot(now);
        return Math.abs(Mth.degreesDifference(now, yaw)) < 1.0F;
    }

    private void face(double x, double z) {
        double dx = x - ant.getX();
        double dz = z - ant.getZ();
        if (dx * dx + dz * dz < 1.0E-4) {
            return;
        }
        float yaw = Mth.approachDegrees(ant.getYRot(), (float) (Mth.atan2(dz, dx) * Mth.RAD_TO_DEG) - 90.0F, 20.0F);
        ant.setYRot(yaw);
        ant.setYBodyRot(yaw);
        ant.setYHeadRot(yaw);
    }
}
