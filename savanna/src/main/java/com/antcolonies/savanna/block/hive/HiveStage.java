package com.antcolonies.savanna.block.hive;

import java.util.List;
import java.util.Locale;

import net.minecraft.util.StringRepresentable;

/**
 * A honey bee hive's stage (Neon's card, {@code docs/handoff/east_african_honey_bee.md}; the bees' plan
 * {@code docs/plans/honey-bees-game.md}, stage 1): the founding swarm's cluster ({@code stage_0}), the first combs
 * ({@code stage_1}, {@code stage_2}), the growing hive ({@code stage_3} to {@code stage_5}), the mature hive
 * ({@code stage_6}), swarming ({@code stage_7}, queen cups), torn open by a honey badger ({@code raided}) and left
 * ({@code abandoned}). The names are Neon's block state values.
 */
public enum HiveStage implements StringRepresentable {
    STAGE_0, STAGE_1, STAGE_2, STAGE_3, STAGE_4, STAGE_5, STAGE_6, STAGE_7, RAIDED, ABANDONED;

    /** The stages a hollow-tree hive has (Neon made seven for the cavity). */
    public static final List<HiveStage> CAVITY = List.of(STAGE_1, STAGE_3, STAGE_5, STAGE_6, STAGE_7, RAIDED, ABANDONED);

    @Override
    public String getSerializedName() {
        return name().toLowerCase(Locale.ROOT);
    }

    /** Whether a hanging hive of this stage takes the block under its upper block too (Neon's {@code uses_lower_block}). */
    public boolean twoBlocks() {
        return this != STAGE_0 && this != STAGE_1 && this != STAGE_2;
    }

    /** The stage of this name ({@code stage_6}, {@code raided}), or null. */
    public static HiveStage named(String name) {
        for (HiveStage stage : values()) {
            if (stage.getSerializedName().equals(name)) {
                return stage;
            }
        }
        return null;
    }
}
