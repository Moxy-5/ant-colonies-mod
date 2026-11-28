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
 * instead while a turn plays; the move control still pushes it on at its speed, so it goes round the clip's curve.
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
    }

    private final float maxTurn;

    public HeavyTurn(Mob mob, float maxTurn) {
        super(mob);
        this.maxTurn = maxTurn;
    }

    @Override
    public void tick() {
        float before = mob.getYRot();
        boolean moving = hasWanted();               // (the tick clears it)
        super.tick();
        Float handed = mob instanceof Handed h ? h.handedHeading(moving, before) : null;
        if (handed != null) {
            mob.setYRot(handed);
            return;
        }
        float turned = Mth.wrapDegrees(mob.getYRot() - before);
        if (Math.abs(turned) > maxTurn) {
            mob.setYRot(before + Math.copySign(maxTurn, turned));
        }
    }
}
