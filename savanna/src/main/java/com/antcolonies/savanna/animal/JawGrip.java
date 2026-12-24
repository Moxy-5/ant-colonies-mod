package com.antcolonies.savanna.animal;

import com.antcolonies.savanna.driver.hunt.BugInPieces;
import com.antcolonies.savanna.driver.hunt.PreyBug;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

import java.util.Arrays;

/**
 * A small creature in driver ants' jaws (docs/plans/driver-ants-behaviour.md, steps 2 and 5): who has it by which leg, that it cannot go,
 * that it died there. Who bites and when it tears loose is {@code driver/hunt/Catch}; what it does about it is its kind's own
 * ({@link SmallCreature#inJaws}). Everything is said anew every tick, so nobody has to set it free.
 */
public final class JawGrip {
    /** Their dead bug lies this long before it goes (ticks; my pick: it is a body in pieces long before). */
    static final int LIES = 1200;

    private final SmallCreature of;
    final PreyBug bug;
    /** "by": which ants have it by which leg (their numbers in the game, 0: nobody); and that it was killed by them. */
    private final EntityDataAccessor<CompoundTag> held;
    private final EntityDataAccessor<Boolean> caught;
    /** They have it till then (its ticks). */
    private int grippedUntil, pulledUntil;
    private boolean wasGripped;
    /** How long it has struggled in their jaws (ticks, both sides). */
    private int struggles;
    /** Drawing only: how its held legs are drawn now ({@code client/HeldLegs}). */
    final PulledLegs legs;

    JawGrip(SmallCreature of, PreyBug bug, EntityDataAccessor<CompoundTag> held, EntityDataAccessor<Boolean> caught) {
        this.of = of;
        this.bug = bug;
        this.held = held;
        this.caught = caught;
        legs = new PulledLegs(bug.legs.size(), false);
    }

    /** Said every tick, also when it is dead: who has it by which leg (null: nobody). */
    public void pulledBy(LivingEntity[] ants) {
        pulledUntil = of.tickCount + 3;
        say(Arrays.stream(ants).mapToInt(ant -> ant == null ? 0 : ant.getId()).toArray());
    }

    private void say(int[] by) {
        if (!Arrays.equals(by, of.getEntityData().get(held).getIntArray("by"))) {
            CompoundTag tag = new CompoundTag();
            tag.putIntArray("by", by);
            of.getEntityData().set(held, tag);
        }
    }

    int pulledBy(int leg) {
        int[] by = of.getEntityData().get(held).getIntArray("by");
        return leg < by.length ? by[leg] : 0;
    }

    /** Said every tick while they bite at it or have it by the legs: it stands, or it can only defend itself. */
    public void grip(boolean struggle) {
        if (!gripped()) {
            of.gripStarts();
            of.halt();
        }
        of.heldStill();
        grippedUntil = of.tickCount + 3;
        wasGripped = true;
        of.setDeltaMovement(0.0, of.getDeltaMovement().y, 0.0);
        if (struggle) {
            of.struggle();
        }
    }

    public boolean gripped() {
        return of.tickCount < grippedUntil;
    }

    /** It is loose, and away from them. */
    public void tearLoose(Vec3 from) {
        grippedUntil = 0;
        wasGripped = false;
        of.setDoing(SmallCreature.CALM);
        of.tornLoose(from);
    }

    /** It dies where they hold it, and stays lying. (Never by a blow: a blow knocks its victim up and away.) */
    public void caughtBy(LivingEntity ant) {
        of.getEntityData().set(caught, true);
        of.setDeltaMovement(Vec3.ZERO);
        of.setHealth(0.0F);
        of.die(of.damageSources().mobAttack(ant));
    }

    boolean caught() {
        return of.getEntityData().get(caught);
    }

    /** Both sides, every tick. */
    void tick() {
        boolean any = false;
        for (int id : of.getEntityData().get(held).getIntArray("by")) {
            any |= id != 0;
        }
        struggles = any ? struggles + 1 : 0;
        if (of.level().isClientSide) {
            return;
        }
        if (of.tickCount == pulledUntil) {
            say(new int[0]);
        }
        if (wasGripped && !gripped() && of.isAlive()) {
            wasGripped = false;
            of.gripEnds();
        }
    }

    /** In their jaws it tires: it struggles slower and slower. */
    double tired() {
        return Math.max(0.45, 1.0 - struggles / (1.8 * bug.dies));
    }

    /** Its death played out in their jaws, it becomes a body in pieces, and whoever holds a leg goes on holding that. */
    void dying() {
        if (caught() && !of.isRemoved() && of.deathTime == of.clips().ticks("death") + of.blend()) {
            BugInPieces.open(of, bug, of.coat());
        }
    }
}
