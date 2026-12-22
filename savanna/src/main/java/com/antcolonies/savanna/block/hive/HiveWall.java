package com.antcolonies.savanna.block.hive;

import java.util.Locale;

import net.minecraft.util.StringRepresentable;

/**
 * How much of a hive's wall of bees is on it (the bees' plan, stage 1): drawn into the hive's own picture
 * ({@code client/bee/BeeWall}), so a change is one swap of the block's state, never bee by bee. {@code full} the calm
 * wall; {@code thinned} after the angry swarm has flown off it (Neon's card: up to 120 bees, at most 52 in 100, the
 * lowest first); {@code parted} smoked, a third of the bees kept up at the crown so the combs show.
 */
public enum HiveWall implements StringRepresentable {
    FULL, THINNED, PARTED;

    @Override
    public String getSerializedName() {
        return name().toLowerCase(Locale.ROOT);
    }
}
