package com.antcolonies.savanna.animal;

import javax.annotation.Nullable;

import net.minecraft.util.Mth;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.control.MoveControl;

/**
 * Minecraft's move control with its turn held to a most a tick (its own allows 90; made for the Cape buffalo, shared with
 * the lions 2026-11-25): a long heavy body swings round over a few ticks instead of its head jumping blocks in one.
 * <p>
 * An animal that turns by its clips (the Motion Studio phase 3, part C step 5: {@link Handed}) is handed its heading
 * instead while a turn plays; the move control still pushes it on at its speed, so it goes round the clip's curve. A
 * handed turn turns it about its drawn model's origin, the point its turn clips walk round, not its box's middle: each
 * tick's turn swings the box round that point (BUGS 528: the buffalo is drawn 10 px ahead of its box, so turned about
 * the box its drawn body swung sideways off the clip's curve and every planted hoof slid 0.5 px a tick; the lioness's
 * 2.85 px behind, BUGS 500).
 */
public final class HeavyTurn extends MoveControl {
    /**
     * An animal whose turns are clips: the heading its turn hands it this tick, or null (the move control steers).
     * {@code moving}: whether it is on its way to a place this tick (its route's next point); {@code before}: its heading
     * before this tick's steering (Minecraft's own has already turned it, up to 90 degrees, when this is asked).
     */
    public interface Handed {
        @Nullable
        Float handedHeading(boolean moving, float before);

        /** How far ahead of its box's middle its model's origin is drawn (blocks, at its size; - behind): its turns' point. */
        double drawnAhead();
    }

    private final float maxTurn;
    /** How it builds up to a run and slows down out of it, or null: Minecraft's own, at once. */
    @Nullable
    private final RunUp runUp;

    public HeavyTurn(Mob mob, float maxTurn) {
        this(mob, maxTurn, null);
    }

    HeavyTurn(Mob mob, float maxTurn, @Nullable RunUp runUp) {
        super(mob);
        this.maxTurn = maxTurn;
        this.runUp = runUp;
    }

    @Override
    public void tick() {
        float before = mob.getYRot();
        boolean moving = hasWanted();               // (the tick clears it)
        if (runUp != null && moving) {
            speedModifier = runUp.toward(speedModifier);   // (whoever sends it on names its pace afresh each tick)
        }
        super.tick();
        if (runUp != null && !moving && operation == Operation.WAIT) {
            runUp.runOut();
        }
        Handed h = mob instanceof Handed x ? x : null;
        Float handed = h == null ? null : h.handedHeading(moving, before);
        if (handed != null) {
            swing(before, handed, h.drawnAhead());
            mob.setYRot(handed);
            return;
        }
        float turned = Mth.wrapDegrees(mob.getYRot() - before);
        if (Math.abs(turned) > maxTurn) {
            mob.setYRot(before + Math.copySign(maxTurn, turned));
        }
    }

    /**
     * Turned from {@code from} to {@code to} about the point {@code ahead} blocks before its box's middle: the box swung
     * round it so that point stays where it was (when the swung box has room; against a wall it turns about its middle).
     */
    private void swing(float from, float to, double ahead) {
        double a = Math.toRadians(from), b = Math.toRadians(to);
        double dx = ahead * (Math.sin(b) - Math.sin(a)), dz = ahead * (Math.cos(a) - Math.cos(b));
        if ((dx != 0.0 || dz != 0.0) && mob.level().noCollision(mob, mob.getBoundingBox().move(dx, 0.0, dz))) {
            mob.setPos(mob.getX() + dx, mob.getY(), mob.getZ() + dz);
        }
    }
}
