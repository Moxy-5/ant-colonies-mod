package com.antcolonies.cubes;

import net.minecraft.nbt.CompoundTag;

/**
 * The soil a colony has dug and not yet carried as a whole pellet (half-size tunnels; agreed with Astra,
 * {@code docs/reviews/half-tunnels-answer-to-astra.md}): every cube is 5 points, every 64 points a pellet, so a whole
 * block is 5 pellets and nothing is lost to rounding. A part of every colony ({@code ColonyParts}); what is left over,
 * always under 64, is saved.
 */
public final class SoilPoints {
    public static final int A_CUBE = 5;
    public static final int A_PELLET = 64;

    private int left;

    /** Points of {@code cubes} more cubes put in; gives back the whole pellets that makes and keeps the rest. */
    public int add(int cubes) {
        if (cubes < 0) {
            throw new IllegalArgumentException("cubes dug: " + cubes);
        }
        int points = left + cubes * A_CUBE;
        left = points % A_PELLET;
        return points / A_PELLET;
    }

    /** The points left over, 0 to 63. */
    public int left() {
        return left;
    }

    public void save(CompoundTag tag) {
        tag.putInt("soilPoints", left);
    }

    public void load(CompoundTag tag) {
        left = Math.clamp(tag.getInt("soilPoints"), 0, A_PELLET - 1);
    }
}
