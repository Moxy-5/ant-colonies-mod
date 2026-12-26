package com.antcolonies.savanna.driver.hunt;

import com.antcolonies.savanna.driver.nest.DriverStep;
import com.antcolonies.savanna.entity.DriverAntEntity;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.phys.Vec3;

import org.jetbrains.annotations.Nullable;
import java.util.EnumSet;

/**
 * A driver ant takes a part of a dead bug ({@link BugInPieces}): the leg she already hangs on to, or one she smells and runs to. She bites,
 * tugs till it comes off, and has it; the way home is the trail's ({@code SmellTrailGoal}), laying it down {@link LayPartGoal}'s.
 * Every number is my pick.
 */
public class CarryPartGoal extends Goal {
    private static final int LOOKS = 10, PLANS = 10;
    /** From this near she goes straight for it (blocks). */
    private static final double CLOSE = 0.85, RUNS = 1.4;
    /** She tugs so long (ticks, from and to), and longer at a part that is heavy. A part by itself she only takes up. */
    private static final int TUGS_FROM = 50, TUGS_TO = 130, HEAVY = 15, TAKES_UP = 8;
    /** Her jaws closed, she backs off for so long till the leg is straight (ticks). */
    private static final int PULLS = 14;
    /** Nowhere to stand just right, or her legs bring her no nearer (a slope): from so far up or down she creeps up to it, so long at most (ticks), and takes it. */
    private static final double HIGH = 0.95;
    private static final int CREEPS = 25;
    /** Not there after so long, or something in her way so long: she lets it be, and looks at none for a while (ticks). */
    private static final int TRIES = 300, BLOCKED = 15, GIVES_UP = 200;
    /** And so much longer for every block she has to go to it (ticks). */
    private static final int A_BLOCK = 20;

    private final DriverAntEntity ant;
    @Nullable
    private BugInPieces body;
    @Nullable
    private PreyBug.Part part;
    private int nextLook, tries, blocked, fails, plannedAt, clip, bitten, tugs;
    /** Ticks since she began to creep up to it (0: she does not). */
    private int creeps;
    private boolean done;

    public CarryPartGoal(DriverAntEntity ant) {
        this.ant = ant;
        setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    @Override
    public boolean canUse() {
        if (ant.curtain() != 0 || ant.hasFullMandibles() || !ant.isAlive()) {
            return false;
        }
        body = BugInPieces.takenBy(ant);
        if (body == null) {
            if (ant.tickCount < nextLook || ant.isActing() || !ant.carriesParts() || !ant.onGround() && !ant.isClimbing()) {
                return false;
            }
            nextLook = ant.tickCount + LOOKS;
            body = BugInPieces.smelt(ant);
            if (body == null) {
                return false;
            }
            body.claim(ant);
        }
        part = body.takenPart(ant);
        return part != null;
    }

    @Override
    public void start() {
        tries = -(int) (ant.distanceTo(body) * A_BLOCK);
        blocked = 0;
        fails = 0;
        plannedAt = -PLANS;
        clip = 0;
        done = false;
        creeps = 0;
        bitten = body.holds(part) ? JawReach.closesAfter(ant) + PULLS : 0; // (handed over: her jaws have it, and the leg is straight)
        tugs = body.alone() ? TAKES_UP : Mth.nextInt(ant.getRandom(), TUGS_FROM, TUGS_TO) + HEAVY * part.weight();
        ant.getNavigator().stop();
    }

    @Override
    public boolean canContinueToUse() {
        return !done;
    }

    @Override
    public boolean requiresUpdateEveryTick() {
        return true;
    }

    @Override
    public void stop() {
        body.leave(ant);
        if (bitten > 0) {
            ant.stopActing();
        }
        ant.getNavigator().stop();
    }

    @Override
    public void tick() {
        if (body.isRemoved() || body.takenPart(ant) != part || !body.has(part)) {
            done = true;
            return;
        }
        if (creeps > 0) {
            takeFromHere();
            return;
        }
        double pulled = bitten == 0 ? 0.0 : Mth.clamp((bitten - JawReach.closesAfter(ant)) / (double) PULLS, 0.0, 1.0);
        Vec3 stand = body.stand(part, ant, pulled), at = body.holdAt(part, pulled);
        if (bitten > 0) {
            tug(stand, at);
            return;
        }
        if (++tries > TRIES || fails > 3) {
            letBe();
            return;
        }
        if (JawReach.far(ant, body.position()) > (body.alone() ? CLOSE : body.preyBug().near) || Math.abs(body.getY() - ant.getY()) > 0.3 || !ant.onGround() || ant.isClimbing() || body.noRoom(part)) {
            run();
            return;
        }
        if (!JawReach.goTo(ant, stand, body.alone() ? at : body.position(), body.alone() ? 0.3 : body.preyBug().round * body.size(), at) && ++blocked > BLOCKED) {
            letBe();
            return;
        }
        if (JawReach.far(ant, stand) < 0.025 && JawReach.faces(ant, at)) {
            bitten = 1;
            clip = ant.act("bite");
        }
    }

    private void run() {
        var legs = ant.getNavigator();
        if (ant.tickCount - plannedAt < PLANS || !legs.isDone() && body.blockPosition().equals(legs.getGoal())) {
            return;
        }
        if (plannedAt >= 0 && legs.isDone() && JawReach.far(ant, body.position()) < CLOSE && Math.abs(body.getY() - ant.getY()) < HIGH) {
            creeps = 1;                                 // (as near as her legs bring her)
            return;
        }
        plannedAt = ant.tickCount;
        if (ant.blockPosition().equals(body.blockPosition()) || !legs.moveTo(body.blockPosition(), RUNS)) {
            fails++;
        }
    }

    /** On a slope: straight up to it as far as it goes, a bite, and it is hers. */
    private void takeFromHere() {
        Vec3 at = body.holdAt(part, 0.0);
        JawReach.turn(ant, at);
        if (bitten == 0) {
            boolean goes = JawReach.far(ant, at) > JawReach.jaws(ant) && DriverStep.toward(ant, at, JawReach.RUSH);
            if (!goes || ++creeps > CREEPS) {
                bitten = 1;
                ant.act("bite");
            }
        } else if (++bitten > JawReach.closesAfter(ant)) {
            takeIt();
        }
    }

    private void tug(Vec3 stand, Vec3 at) {
        DriverStep.toward(ant, stand, JawReach.RUSH);
        JawReach.turn(ant, at);
        if (++bitten == JawReach.closesAfter(ant)) {
            body.hold(part);
        }
        if (bitten < JawReach.closesAfter(ant) || --tugs > 0) {
            if (--clip <= 1) {
                clip = ant.act("clamp_hold");
            }
            return;
        }
        takeIt();
    }

    private void takeIt() {
        ant.setLoad(body.take(part)); // (gone there and hers in one tick)
        HelpCarryGoal.tookUp(ant);
        done = true;
    }

    private void letBe() {
        nextLook = ant.tickCount + GIVES_UP;
        done = true;
    }
}
