package com.antcolonies.savanna.block.lily;

import net.minecraft.util.StringRepresentable;

/**
 * A grown impala lily's round ({@code docs/plans/lilies-and-moth.md}, "Its round, until the seasons come"): leafy, red
 * buds, flowering on near bare branches (fallen flowers under it), horn pods in a V (their silky seeds drifting off),
 * leafy again: about 11 days, each stage lasting its {@link #days} on average.
 */
public enum ImpalaLilyStage implements StringRepresentable {
    LEAFY("leafy", 4.0F),
    BUDS("buds", 1.0F),
    FLOWERING("flowering", 4.0F),
    PODS("pods", 2.0F);

    private final String name;
    /** How long the stage lasts on average, in game days. */
    public final float days;

    ImpalaLilyStage(String name, float days) {
        this.name = name;
        this.days = days;
    }

    @Override
    public String getSerializedName() {
        return name;
    }

    /** The next stage of the round (pods go back to leafy). */
    public ImpalaLilyStage next() {
        return this == PODS ? LEAFY : values()[ordinal() + 1];
    }

    public static ImpalaLilyStage byName(String name) {
        for (ImpalaLilyStage s : values()) {
            if (s.name.equals(name)) {
                return s;
            }
        }
        return null;
    }
}
