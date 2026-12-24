package com.antcolonies.savanna.driver.hunt;

import com.antcolonies.savanna.animal.SmallCreature;
import com.antcolonies.savanna.driver.nest.DriverStep;
import com.antcolonies.savanna.entity.DriverAntEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;
import java.util.EnumSet;
import java.util.List;

/**
 * A driver ant on a trail of smell, with no nest or out on her colony's raid, comes upon a bug, or smells the alarm of one who has: she runs there, takes it by a leg that is
 * free and hangs on ({@code bite}, {@code clamp_hold}) till it throws her off or is dead; then she lets go and goes back to her
 * trail. Every number is my pick.
 */
public class CatchGoal extends Goal {
    /** She smells it this near (blocks from her box, to the sides and up or down), and she looks so often (ticks). */
    private static final double FEELS = 2.5, UP = 1.0;
    /** A locust that sits still she all but walks past: only this near does she find it. */
    private static final double FEELS_STILL = 0.8;
    private static final int LOOKS = 5;
    /** From this near she knows where it is, else she runs to where the alarm smells. */
    private static final double KNOWS = 4.0;
    private static final double RUNS = 1.6;
    /** She plans her way to it anew at most this often (ticks). */
    private static final int PLANS = 10;
    /** Without any hold for this long she gives up (ticks), and then minds no cricket for a while. */
    private static final int TRIES = 300, GIVES_UP = 200;
    /** Thrown off this often she has had enough of it too. */
    private static final int THROWN = 4, SLIPPED = 3;
    /** Something in her way to that leg for so long: she lets another try (ticks). And this far from it she no longer has hold of it (blocks). */
    private static final int BLOCKED = 15;
    private static final double TORN_OFF = 0.3;
    /** Her jaws closed, she backs off for so long till the leg is straight (ticks). */
    private static final int PULLS = 14;

    private final DriverAntEntity ant;
    @Nullable
    private Catch quarry;
    private int nextLook, leg = -1, clip, tries, plannedAt, fails, thrown, blocked;
    /** Ticks since she bit, and till her jaws are open (0: they are). */
    private int bitten, opens;
    private boolean holds, leaves, done, felt;

    public CatchGoal(DriverAntEntity ant) {
        this.ant = ant;
        setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    @Override
    public boolean canUse() {
        if (ant.tickCount < nextLook || ant.getColonyId() != null && ant.trail() == null || ant.curtain() != 0 || ant.isActing() || ant.hasFullMandibles() || !ant.onGround() && !ant.isClimbing()) {
            return false;
        }
        nextLook = ant.tickCount + LOOKS;
        quarry = Catch.smelt(ant);
        if (quarry == null) {
            List<SmallCreature> near = ant.level().getEntitiesOfClass(SmallCreature.class, ant.getBoundingBox().inflate(FEELS, UP, FEELS), this::finds);
            if (near.isEmpty()) {
                return false;
            }
            near.sort(java.util.Comparator.comparingDouble(ant::distanceToSqr));
            quarry = Catch.of(near.getFirst(), ant);
        }
        return quarry != null && quarry.join(ant);
    }

    private boolean finds(SmallCreature one) {
        return one.preyBug() != null && one.onItsFeet() && Catch.fair(one)
                && (one.preyBug() != PreyBug.SAVANNA_LOCUST || one.walking() || one.gripped() || one.distanceToSqr(ant) < FEELS_STILL * FEELS_STILL);
    }

    @Override
    public void start() {
        leg = -1;
        clip = 0;
        tries = 0;
        fails = 0;
        thrown = 0;
        blocked = 0;
        opens = 0;
        plannedAt = -PLANS;
        holds = false;
        leaves = false;
        done = false;
        felt = false;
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
        quarry.forsake(ant);
        if (holds) {
            ant.stopActing();
        }
        holds = false;
        ant.getNavigator().stop();
        nextLook = Math.max(nextLook, ant.tickCount + LOOKS);
    }

    @Override
    public void tick() {
        quarry.tick();
        if (leaves) {
            if (opens > 0 && --opens == 0) {
                quarry.leave(ant);                      // (now its leg goes slack)
            }
            done = !ant.isActing();
            return;
        }
        if (leg >= 0 && !quarry.hasLeg(leg, ant)) {
            leg = -1;
            thrown += holds ? 1 : 0;                    // it threw her off (before the next question: she flinches, also when it is over)
            holds = false;
        }
        if (quarry.over()) {
            if (holds && quarry.caught()) {
                hang();                                 // (it dies in their jaws)
                return;
            }
            if (holds && quarry.goesOnWith(ant)) {
                holds = false;                          // (nothing changes for her: now she tugs at its body)
                done = true;
                return;
            }
            letGo();
            return;
        }
        if (holds) {
            hang();
            return;
        }
        if (ant.isActing()) {
            return;
        }
        boolean shell = quarry.bug == PreyBug.RHINOCEROS_BEETLE;
        if (++tries > TRIES || fails > 3 || thrown >= (shell ? SLIPPED : THROWN)) {
            giveUp(shell);
            return;
        }
        SmallCreature prey = quarry.prey;
        if (quarry.bug == PreyBug.SAVANNA_LOCUST && quarry.away()) {
            if (leg >= 0) {
                quarry.leave(ant);
                leg = -1;
                quarry.join(ant);
            }
            ant.getNavigator().stop();                  // it is in the air: she feels where it went, till she smells it again
            if (!felt) {
                felt = true;
                ant.act(ant.getRandom().nextBoolean() ? "feel" : "feel_r");
            }
            return;
        }
        felt = false;
        double far = Math.hypot(prey.getX() - ant.getX(), prey.getZ() - ant.getZ()), up = Math.abs(prey.getY() - ant.getY());
        if (far < quarry.bug.near * prey.getScale() && up < 0.3 && !quarry.away() && ant.onGround() && !ant.isClimbing()) {
            rush();
            return;
        }
        if (leg >= 0) {
            quarry.leave(ant);                          // it hopped off as she came
            leg = -1;
            quarry.join(ant);
        }
        run(far < KNOWS && up < 2.0 ? prey.blockPosition() : BlockPos.containing(quarry.smell().add(0.0, 0.05, 0.0)));
    }

    /** It is dead or gone: she opens her jaws if she held it, and is done. */
    private void letGo() {
        leaves = true;
        if (holds) {
            holds = false;
            ant.stopActing();
            if (ant.act("let_go") > 0) {
                opens = opensAfter();
            }
        }
        done = !ant.isActing();
    }

    /** So long after the start of her {@code let_go} her jaws open (ticks, the blend into the clip too). */
    private int opensAfter() {
        return ant.build() == DriverAntEntity.Build.SOLDIER ? 22 : 12;
    }

    private void giveUp(boolean feels) {
        nextLook = ant.tickCount + GIVES_UP;
        ant.getNavigator().stop();
        leaves = true;
        if (feels) {
            ant.act(ant.getRandom().nextBoolean() ? "feel" : "feel_r");
        }
        done = !ant.isActing();
    }

    private void run(BlockPos to) {
        var legs = ant.getNavigator();
        if (ant.tickCount - plannedAt < PLANS || !legs.isDone() && to.equals(legs.getGoal())) {
            return;
        }
        plannedAt = ant.tickCount;
        if (ant.blockPosition().equals(to)) {
            fails++;                                    // (here, and nothing to be found or reached)
        } else if (!legs.moveTo(to, RUNS)) {
            fails++;
        }
    }

    /** The last bit, straight at a leg nobody has yet. */
    private void rush() {
        if (leg < 0) {
            leg = quarry.takeLeg(ant);
            if (leg < 0) {
                giveUp(true);                           // (no leg left for her: she feels what is there and goes)
                return;
            }
        }
        Vec3 stand = quarry.stand(leg, ant, 0.0), foot = quarry.leg(leg, 0.0);
        if (!JawReach.goTo(ant, stand, quarry.prey.position(), quarry.bug.round * quarry.prey.getScale(), foot) && ++blocked > BLOCKED) {
            giveUp(false);
            return;
        }
        if (JawReach.far(ant, stand) < 0.025 && JawReach.faces(ant, foot)) {
            holds = true;
            tries = 0;
            bitten = 0;
            quarry.bite(leg);
            clip = ant.act("bite");
        }
    }

    /** Her jaws close on its foot, she backs off till the leg is straight, and hangs on. */
    private void hang() {
        if (++bitten == JawReach.closesAfter(ant)) {
            quarry.close(leg);
        }
        double pulled = Mth.clamp((bitten - JawReach.closesAfter(ant)) / (double) PULLS, 0.0, 1.0);
        Vec3 stand = quarry.stand(leg, ant, pulled);
        if (stand.distanceToSqr(ant.position()) > TORN_OFF * TORN_OFF) {
            holds = false;                              // (the ground went from under one of them)
            leg = -1;
            quarry.leave(ant);
            quarry.join(ant);
            ant.stopActing();
            return;
        }
        DriverStep.toward(ant, stand, JawReach.RUSH);
        JawReach.turn(ant, quarry.leg(leg, pulled));
        if (--clip <= 1) {
            clip = ant.act("clamp_hold");               // (again before it ends, so it runs on without a break)
        }
    }
}
