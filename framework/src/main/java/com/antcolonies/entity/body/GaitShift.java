package com.antcolonies.entity.body;

import javax.annotation.Nullable;

import software.bernie.geckolib.animation.AnimationController;

/**
 * Which gait is drawn: the one its speed asks for, at once, a slower one only when it is well under the drawn one's start
 * (a speed wobbling about a gait's start would change back and forth). The change itself never halts the legs and needs no
 * footfall to wait for: {@link StrideFade} enters the new stride where it matches the legs (2026-12-25; before, a change
 * waited for the moment nearest the new clip's first frame, and GeckoLib's blend then held the legs there: a freeze at
 * every change of a run-up).
 * <p>
 * Drawing only (one per animal, asked from its clip player's handler each frame); species-neutral.
 */
public final class GaitShift {
    /** How far under its own start a gait is still drawn when slowing down (a share of that start). */
    static final double HOLDS = 0.07;

    /** The gait drawn now, or null before the first. */
    @Nullable
    private Gaits.Gait shown;

    /** The gait to draw at {@code speed} (what its clip is played for: blocks a tick at size 1, {@link Gaits#perSize}). */
    public Gaits.Gait shown(Gaits.Gait wanted, double speed, AnimationController<?> player) {
        var playing = player.getCurrentAnimation();
        boolean onShown = shown != null && playing != null && playing.animation().name().equals(shown.clip());
        if (!onShown || wanted.from() >= shown.from() || speed <= shown.from() * (1.0 - HOLDS)) {
            shown = wanted;
        }
        if (player instanceof SteadyController<?> steady) {
            steady.stride(shown, speed);
        }
        return shown;
    }
}
