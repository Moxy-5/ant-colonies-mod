package com.antcolonies.savanna.block.lily;

import net.minecraft.util.StringRepresentable;

/**
 * A grown river lily's round (the crimson flag, {@code docs/plans/lilies-and-moth.md}, "Its round"): leafy, buds, the
 * lowest flowers opening, full flower, fading (the lowest spent, the top ones open), seed (green capsules up the spike),
 * leafy again: about 12 days, each stage lasting its {@link #days} on average. Each stage is a shape of its own
 * ({@code tools/savanna_lilies.py}, its STAGES), the same painted flowers on all.
 */
public enum RiverLilyStage implements StringRepresentable {
    LEAFY("leafy", 5.0F),
    BUDS("buds", 1.0F),
    EARLY("early", 1.0F),
    FULL("full", 2.0F),
    LATE("late", 1.0F),
    SEED("seed", 2.0F);

    private final String name;
    /** How long the stage lasts on average, in game days. */
    public final float days;

    RiverLilyStage(String name, float days) {
        this.name = name;
        this.days = days;
    }

    @Override
    public String getSerializedName() {
        return name;
    }

    /** The next stage of the round (seed goes back to leafy). */
    public RiverLilyStage next() {
        return this == SEED ? LEAFY : values()[ordinal() + 1];
    }

    /** Whether it has open flowers (and nectar). */
    public boolean open() {
        return this == EARLY || this == FULL || this == LATE;
    }

    public static RiverLilyStage byName(String name) {
        for (RiverLilyStage s : values()) {
            if (s.name.equals(name)) {
                return s;
            }
        }
        return null;
    }
}
