package com.antcolonies.savanna.driver.hunt;

import com.antcolonies.savanna.animal.FieldCricketEntity;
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
 * A driver ant with no nest comes upon a cricket, or smells the alarm of one who has: she runs there, takes it by a leg that is
 * free and hangs on ({@code bite}, {@code clamp_hold}) till it throws her off or is dead; then she lets go and goes back to her
 * trail. Every number is my pick.
 */
public class CatchGoal extends Goal {
    /** Her feelers find it this near (blocks from her box), and she looks so often (ticks). */
    private static final double FEELS = 0.35;
    private static final int LOOKS = 5;
    /** From this near she knows where it is, else she runs to where the alarm smells. */
    private static final double KNOWS = 4.0;
    /** From this near she goes straight for a leg, so fast (blocks a tick). */
    private static final double CLOSE = 0.85, RUSH = 0.07;
    private static final double RUNS = 1.6;
    /** She plans her way to it anew at most this often (ticks). */
    private static final int PLANS = 10;
    /** Without any hold for this long she gives up (ticks), and then minds no cricket for a while. */
    private static final int TRIES = 300, GIVES_UP = 200;
    /** Thrown off this often she has had enough of it too. */
    private static final int THROWN = 4;
    /** Something in her way to that leg for so long: she lets another try (ticks). And this far from it she no longer has hold of it (blocks). */
    private static final int BLOCKED = 15;
    private static final double TORN_OFF = 0.3;
    /** To the far side she goes round it: at most so many degrees on at a time, this far from its middle (blocks). */
    private static final double ROUND = 40.0, ROUND_IT = 0.3;
    /** Her jaws closed, she backs off for so long till the leg is straight (ticks). */
    private static final int PULLS = 14;
    /** When it is dead she hangs on so much longer (ticks, from and to): they do not all open their jaws at once. */
    private static final int HANGS_FROM = 20, HANGS_TO = 70;

    private final DriverAntEntity ant;
    @Nullable
    private Catch quarry;
    private int nextLook, leg = -1, clip, tries, plannedAt, fails, thrown, blocked;
    /** Ticks since she bit, till she lets go of the dead one, and till her jaws are open (0: they are). */
    private int bitten, hangs, opens;
    private boolean holds, leaves, done;

    public CatchGoal(DriverAntEntity ant) {
        this.ant = ant;
        setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    @Override
    public boolean canUse() {
        if (ant.tickCount < nextLook || ant.getColonyId() != null || ant.curtain() != 0 || ant.isActing() || ant.hasFullMandibles() || !ant.onGround() && !ant.isClimbing()) {
            return false;
        }
        nextLook = ant.tickCount + LOOKS;
        quarry = Catch.smelt(ant);
        if (quarry == null) {
            List<FieldCricketEntity> near = ant.level().getEntitiesOfClass(FieldCricketEntity.class, ant.getBoundingBox().inflate(FEELS, 0.2, FEELS), one -> Catch.fair(one) && !one.hopping());
            if (near.isEmpty()) {
                return false;
            }
            quarry = Catch.of(near.getFirst());
        }
        return quarry.join(ant);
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
        hangs = Mth.nextInt(ant.getRandom(), HANGS_FROM, HANGS_TO);
        plannedAt = -PLANS;
        holds = false;
        leaves = false;
        done = false;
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
        quarry.leave(ant);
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
        if (quarry.over()) {
            if (holds && quarry.caught() && --hangs > 0) {
                hang();
                return;
            }
            letGo();
            return;
        }
        if (leg >= 0 && !quarry.hasLeg(leg, ant)) {
            leg = -1;
            thrown += holds ? 1 : 0;                    // it threw her off
            holds = false;
        }
        if (holds) {
            hang();
            return;
        }
        if (ant.isActing()) {
            return;
        }
        if (++tries > TRIES || fails > 3 || thrown >= THROWN) {
            giveUp(false);
            return;
        }
        FieldCricketEntity cricket = quarry.cricket;
        double far = Math.hypot(cricket.getX() - ant.getX(), cricket.getZ() - ant.getZ()), up = Math.abs(cricket.getY() - ant.getY());
        if (far < CLOSE && up < 0.3 && !cricket.hopping() && ant.onGround() && !ant.isClimbing()) {
            rush();
            return;
        }
        if (leg >= 0) {
            quarry.leave(ant);                          // it hopped off as she came
            leg = -1;
            quarry.join(ant);
        }
        run(far < KNOWS && up < 2.0 ? cricket.blockPosition() : BlockPos.containing(quarry.smell().add(0.0, 0.05, 0.0)));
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

    /** So long after the start of her {@code bite} her jaws are shut, and after the start of her {@code let_go} they open (ticks, the blend into the clip too). */
    private int closesAfter() {
        return ant.build() == DriverAntEntity.Build.SOLDIER ? 19 : 12;
    }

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
        if (!ant.getNavigator().isDone()) {
            ant.getNavigator().stop();
        }
        Vec3 stand = quarry.stand(leg, ant, 0.0), middle = quarry.cricket.position();
        double far = Math.hypot(stand.x - ant.getX(), stand.z - ant.getZ());
        double is = Math.atan2(ant.getZ() - middle.z, ant.getX() - middle.x), be = Math.atan2(stand.z - middle.z, stand.x - middle.x);
        double round = Mth.wrapDegrees(Math.toDegrees(be - is));
        Vec3 to = stand;
        if (Math.abs(round) > ROUND) {
            double on = is + Math.toRadians(Math.copySign(ROUND, round));
            to = new Vec3(middle.x + Math.cos(on) * ROUND_IT, stand.y, middle.z + Math.sin(on) * ROUND_IT);
        }
        if (!DriverStep.toward(ant, to, RUSH) && ++blocked > BLOCKED) {
            giveUp(false);
            return;
        }
        Vec3 looks = far < 0.12 ? quarry.leg(leg, 0.0) : to;
        boolean faces = turn(looks);
        if (far < 0.025 && faces) {
            holds = true;
            tries = 0;
            bitten = 0;
            quarry.bite(leg);
            clip = ant.act("bite");
        }
    }

    /** Her jaws close on its foot, she backs off till the leg is straight, and hangs on. */
    private void hang() {
        if (++bitten == closesAfter()) {
            quarry.close(leg);
        }
        double pulled = Mth.clamp((bitten - closesAfter()) / (double) PULLS, 0.0, 1.0);
        Vec3 stand = quarry.stand(leg, ant, pulled);
        if (stand.distanceToSqr(ant.position()) > TORN_OFF * TORN_OFF) {
            holds = false;                              // (the ground went from under one of them)
            leg = -1;
            quarry.leave(ant);
            quarry.join(ant);
            ant.stopActing();
            return;
        }
        DriverStep.toward(ant, stand, RUSH);
        turn(quarry.leg(leg, pulled));
        if (--clip <= 1) {
            clip = ant.act("clamp_hold");               // (again before it ends, so it runs on without a break)
        }
    }

    private boolean turn(Vec3 to) {
        double x = to.x - ant.getX(), z = to.z - ant.getZ();
        float yaw = (float) (Mth.atan2(z, x) * Mth.RAD_TO_DEG) - 90.0F, now = Mth.approachDegrees(ant.yBodyRot, yaw, 25.0F);
        ant.setYRot(now);
        ant.setYBodyRot(now);
        ant.setYHeadRot(now);
        return Mth.degreesDifferenceAbs(now, yaw) < 5.0F;
    }
}
