package com.antcolonies.entity.goal;

import java.util.EnumSet;

import org.jetbrains.annotations.Nullable;

import com.antcolonies.colony.Colony;
import com.antcolonies.entity.AbstractAntEntity;
import com.antcolonies.species.SpeciesProfile;

import net.minecraft.world.entity.ai.goal.Goal;

/**
 * Cleaning the antennae (the animation engine, step 7, 2026-10-16). Real ants groom often, the antennae most of all: an
 * ant stops, draws each antenna through the comb on the front leg of its side (the strigil) a few times, then cleans the
 * comb in its jaws (Farish 1972; Hackmann et al. 2015). Here an insect standing about with nothing to do now and then
 * stops and cleans one antenna, or both one after the other, with its profile's {@code body_language.groom}; a species
 * without it never does (M8 step 3Q gave the Matabele and the termites their cleaning clips; a termite, whose antennae
 * start far ahead of its short front legs, swings each antenna down and back to the leg and the mouth). Mind only: it says "stand still and clean
 * this side"; the body's clips do the rest. Every job comes before it, but a clean once begun is finished unless the
 * insect is hurt, gets wet, loses its footing or the alarm goes (a real ant breaks off at once).
 */
public class GroomGoal extends Goal {
    private final AbstractAntEntity insect;
    private byte side;
    private int ticksLeft;
    /** Not again before this tick: at least a second standing between two cleanings (my pick), so each clip plays anew. */
    private int restUntil;

    public GroomGoal(AbstractAntEntity insect) {
        this.insect = insect;
        setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    @Override
    public boolean canUse() {
        if (insect.tickCount % 20 != (insect.getId() + 8) % 20 || insect.tickCount < restUntil || !insect.isIdle() || !mayCleanHere()) {
            return false; // (asked once a second, not on the same tick as a nap; the game only looks for new goals on every other tick, so the offset must be even)
        }
        Clean clean = pick(insect);
        if (clean == null) {
            return false;
        }
        side = clean.side();
        ticksLeft = clean.ticks();
        return true;
    }

    /** One cleaning: which antenna (an activity), and how long it takes (the clip, the blend into it and a little to settle back). */
    public record Clean(byte side, int ticks) {
    }

    /**
     * The one rule of how often an insect standing about cleans an antenna, asked once a second (this goal, and a
     * species' own waiting, as a Matabele raider at its place in a raid): by its profile's {@code body_language.groom}
     * chance, a restless one more often than a calm one (its personality); null for none now, or a species without it.
     */
    @Nullable
    public static Clean pick(AbstractAntEntity insect) {
        SpeciesProfile.Groom groom = insect.profile().bodyLanguage().flatMap(SpeciesProfile.BodyLanguage::groom).orElse(null);
        if (groom == null) {
            return null;
        }
        float chance = insect.groomChanceForTests() >= 0.0F ? insect.groomChanceForTests()
                : groom.chancePerSecond() * (0.5F + insect.restlessness());
        if (insect.getRandom().nextFloat() >= chance) {
            return null;
        }
        boolean both = insect.getRandom().nextFloat() < groom.bothShare();
        byte side = both ? AbstractAntEntity.ACTIVITY_GROOM_BOTH
                : insect.getRandom().nextBoolean() ? AbstractAntEntity.ACTIVITY_GROOM_L : AbstractAntEntity.ACTIVITY_GROOM_R;
        return new Clean(side, (both ? AbstractAntEntity.GROOM_BOTH_TICKS : AbstractAntEntity.GROOM_ONE_TICKS)
                + AbstractAntEntity.GROOM_SETTLE_TICKS + 2);
    }

    /** Whether it may stop and clean here: standing on a floor with empty jaws, awake, unhurt, dry, with no alarm. */
    private boolean mayCleanHere() {
        if (!insect.onGround() || insect.isClimbing() || insect.hasFullMandibles() || insect.hurtTime > 0 || insect.isInWater()
                || insect.isAsleep() || insect.getNoticing() != AbstractAntEntity.NOTICE_NONE || insect.getFightSpot() != null) {
            return false;
        }
        Colony colony = insect.getColony();
        return colony == null || !colony.isAlarmed(insect.level(), insect.blockPosition());
    }

    @Override
    public boolean canContinueToUse() {
        return ticksLeft > 0 && insect.onGround() && insect.hurtTime == 0 && !insect.isInWater() && insect.getFightSpot() == null
                && (insect.getColony() == null || !insect.getColony().isAlarmed(insect.level(), insect.blockPosition()));
    }

    @Override
    public boolean requiresUpdateEveryTick() {
        return true; // it counts its time in ticks, and must end with the clip (the game ticks other goals only every other tick)
    }

    @Override
    public void start() {
        insect.getNavigator().stop();
        insect.setActivity(side);
    }

    @Override
    public void tick() {
        ticksLeft--;
    }

    @Override
    public void stop() {
        insect.setActivity(AbstractAntEntity.ACTIVITY_NONE);
        restUntil = insect.tickCount + 20;
    }
}
