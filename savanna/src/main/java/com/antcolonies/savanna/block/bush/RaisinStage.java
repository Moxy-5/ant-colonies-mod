package com.antcolonies.savanna.block.bush;

import net.minecraft.util.StringRepresentable;

/**
 * A grown raisin bush's round (the plan's "Its round", {@code docs/plans/raisin-bush.md}): leafy, then flowers, green
 * berries, ripe berries, raisins (the berries left on it dried), leafy again; about 10 days a round, each stage lasting
 * its {@link #days} on average (my picks from the plan). The look of each stage is a sheet of paint
 * ({@code tools/raisin_bush.py}, its SHEETS), picked by {@link #sheet}.
 */
public enum RaisinStage implements StringRepresentable {
    LEAFY("leafy", 2.0F),
    FLOWERS("flowers", 1.0F),
    GREEN("green", 2.0F),
    RIPE("ripe", 2.0F),
    RAISINS("raisins", 3.0F),
    /**
     * Top-killed by a fire (the plan's step 3): charred twigs and a few scorched leaves, no fruit, food for termites; not
     * in the round. Its root crown lives: it sprouts again as a young bush after about its {@link #days} (the rains
     * only), or as soon as termites have eaten its dead wood (my picks; real Grewia resprouts from its roots after fire).
     */
    BURNED("burned", 8.0F);

    /** The fruit a bush holds when it ripens: the bites an insect, an impala or a player takes (the plan's "fruit left"). */
    public static final int FULL = 12;

    private final String name;
    /** How long the stage lasts on average, in game days. */
    public final float days;

    RaisinStage(String name, float days) {
        this.name = name;
        this.days = days;
    }

    @Override
    public String getSerializedName() {
        return name;
    }

    /** The next stage of the round (raisins go back to leafy; a burned bush has no next stage, it sprouts again). */
    public RaisinStage next() {
        return this == RAISINS ? LEAFY : this == BURNED ? BURNED : values()[ordinal() + 1];
    }

    /** Whether there is fruit to eat at this stage (ripe berries or raisins). */
    public boolean fruiting() {
        return this == RIPE || this == RAISINS;
    }

    /**
     * The sheet the bush is painted with: its stage's, the half-eaten one with 6 bites or fewer left, the leafy one when
     * picked bare (the tool's {@code sheet_for} writes the block states by the same rule; {@code RaisinBushModelsTest}
     * holds them together).
     */
    public String sheet(int bites) {
        if (!fruiting()) {
            return name;
        }
        return bites > FULL / 2 ? name : bites > 0 ? name + "_half" : "leafy";
    }

    public static RaisinStage byName(String name) {
        for (RaisinStage s : values()) {
            if (s.name.equals(name)) {
                return s;
            }
        }
        return null;
    }
}
