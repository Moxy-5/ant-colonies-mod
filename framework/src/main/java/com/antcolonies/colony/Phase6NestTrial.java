package com.antcolonies.colony;

import org.jetbrains.annotations.Nullable;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;

/** Identity only, not geometry or a second copy of the colony state. */
record Phase6NestTrial(boolean cathedral, long seed) {
    private static final int FORMAT = 1;
    private static final String MACROTERMES = "antcolonies:macrotermes";

    static boolean supports(String species, int colonyVersion) {
        return colonyVersion > 0 && MACROTERMES.equals(species);
    }

    CompoundTag save() {
        CompoundTag record = new CompoundTag();
        record.putInt("format", FORMAT);
        record.putBoolean("cathedral", cathedral);
        record.putLong("seed", seed);
        return record;
    }

    @Nullable
    static Phase6NestTrial read(CompoundTag colonyTag) {
        if (!colonyTag.contains(Nest.PHASE6_KEY, Tag.TAG_COMPOUND)
                || !colonyTag.contains(Colony.VERSION_KEY, Tag.TAG_INT)
                || !supports(colonyTag.getString("species"), colonyTag.getInt(Colony.VERSION_KEY))) {
            return null;
        }
        CompoundTag record = colonyTag.getCompound(Nest.PHASE6_KEY);
        if (record.size() != 3 || !record.contains("format", Tag.TAG_INT) || record.getInt("format") != FORMAT
                || !record.contains("cathedral", Tag.TAG_BYTE) || !record.contains("seed", Tag.TAG_LONG)
                || (record.getByte("cathedral") != 0 && record.getByte("cathedral") != 1)) {
            return null;
        }
        return new Phase6NestTrial(record.getBoolean("cathedral"), record.getLong("seed"));
    }
}
