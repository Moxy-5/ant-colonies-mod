package com.antcolonies.colony;

import org.jetbrains.annotations.Nullable;

/**
 * Saved developmental identity rules for the opted-in Phase 8 trial. The brood ID
 * identifies the individual, even if there is no entity or its entity UUID changes.
 * This class never allocates a candidate, reserves a role, or changes a live body.
 */
public final class LineageBrood {
    private LineageBrood() {}

    public enum Sex { FEMALE, MALE }

    /** The owner determines stage/viability from the authoritative current form, not a missing entity. */
    public enum CandidateStage { VIABLE_EGG, VIABLE_FIRST_LARVA, INELIGIBLE }

    @Nullable
    public static Sex sex(@Nullable Brood.Commitment commitment) {
        if (commitment == null) return null;
        return switch (commitment.path()) {
            case FEMALE_FIRST, FEMALE_OPEN, FEMALE_MINOR_SOLDIER, FEMALE_MAJOR_SOLDIER,
                    LINEAGE_FEMALE_OPEN, LINEAGE_FEMALE_REPRODUCTIVE -> Sex.FEMALE;
            case MALE_SECOND, LINEAGE_MALE_OPEN, LINEAGE_MALE_REPRODUCTIVE -> Sex.MALE;
            case UNDECIDED -> null;
        };
    }

    public static boolean isOpen(Brood.WorkerPath path) {
        return path == Brood.WorkerPath.LINEAGE_FEMALE_OPEN || path == Brood.WorkerPath.LINEAGE_MALE_OPEN;
    }

    public static boolean isReproductive(Brood.WorkerPath path) {
        return path == Brood.WorkerPath.LINEAGE_FEMALE_REPRODUCTIVE || path == Brood.WorkerPath.LINEAGE_MALE_REPRODUCTIVE;
    }

    public static boolean isProtected(@Nullable Brood.Commitment commitment) {
        return commitment != null && (isOpen(commitment.path()) || isReproductive(commitment.path()));
    }

    /** The entire namespace is reserved, including unknown names from a future version. */
    static boolean isProtectedSaveName(String path) {
        return path.startsWith("LINEAGE_");
    }

    /** Raw check: a legacy reader may have skipped the commitment, including its ID. */
    static void requireInertSaveName(String path) {
        if (isProtectedSaveName(path)) {
            throw new IllegalArgumentException("Unsupported lineage brood path " + path);
        }
    }

    public static final int MEAL = 8;
    public static final int WING_PAD_MEALS = 4;

    public static boolean isReproductive(@Nullable Brood.Commitment commitment) {
        return commitment != null && isReproductive(commitment.path());
    }

    /** Unknown or incomplete records are retained verbatim by standalone bodies. */
    @Nullable
    public static net.minecraft.nbt.CompoundTag inertBodyData(net.minecraft.nbt.CompoundTag source, boolean larva) {
        boolean extension = source.getAllKeys().stream().anyMatch(k -> k.startsWith("phase8Brood"));
        if (!extension && !isProtectedSaveName(source.getString("workerPath"))) return null;
        try {
            var identity = Brood.Commitment.load(source);
            if (!extension && identity != null && source.hasUUID("colony") && validBodyClocks(source, identity, larva)) return null;
        } catch (IllegalArgumentException unsupported) {
            // Preserve the original typed tags below.
        }
        var raw = new net.minecraft.nbt.CompoundTag();
        for (String key : bodyKeys(larva)) {
            if (source.contains(key)) raw.put(key, source.get(key).copy());
        }
        for (String key : source.getAllKeys()) {
            if (key.startsWith("phase8Brood")) raw.put(key, source.get(key).copy());
        }
        return raw;
    }

    private static boolean validBodyClocks(net.minecraft.nbt.CompoundTag t, Brood.Commitment member, boolean larva) {
        if (!larva) return t.contains("hatchAt", net.minecraft.nbt.Tag.TAG_LONG) && t.getLong("hatchAt") >= -1
                && t.getLong("hatchAt") < Long.MAX_VALUE && isBoolean(t, "placed");
        long at = t.getLong("lastFed");
        int portions = t.getInt("fed");
        return t.contains("fed", net.minecraft.nbt.Tag.TAG_INT) && validPortions(member, portions)
                && t.contains("lastFed", net.minecraft.nbt.Tag.TAG_LONG)
                && (at >= 0 && at < Long.MAX_VALUE || at == Colony.NOT_SET && portions == 0)
                && t.contains("soldier", net.minecraft.nbt.Tag.TAG_BYTE) && t.getByte("soldier") == 0;
    }

    static boolean validPortions(Brood.Commitment member, int portions) {
        return portions >= 0 && portions <= (isReproductive(member) ? MEAL : 1);
    }

    static boolean isBoolean(net.minecraft.nbt.CompoundTag tag, String key) {
        return tag.contains(key, net.minecraft.nbt.Tag.TAG_BYTE) && tag.getByte(key) >= 0 && tag.getByte(key) <= 1;
    }

    private static String[] bodyKeys(boolean larva) {
        return larva ? new String[]{"workerPath", "broodId", "colony", "fed", "lastFed", "soldier"}
                : new String[]{"workerPath", "broodId", "colony", "hatchAt", "placed"};
    }

    public static void copyInertBodyData(net.minecraft.nbt.CompoundTag target, net.minecraft.nbt.CompoundTag raw, boolean larva) {
        for (String key : bodyKeys(larva)) target.remove(key);
        for (String key : raw.getAllKeys()) target.put(key, raw.get(key).copy());
    }

    /** A non-allocating, irreversible proposal. The caller must own the reservation before writing it. */
    @Nullable
    public static Brood.Commitment reproductiveChoice(@Nullable Brood.Commitment prior, CandidateStage stage, Sex needed) {
        if (prior == null || !isOpen(prior.path()) || stage == CandidateStage.INELIGIBLE || stage == null
                || needed == null || sex(prior) != needed) return null;
        return new Brood.Commitment(prior.id(), needed == Sex.FEMALE
                ? Brood.WorkerPath.LINEAGE_FEMALE_REPRODUCTIVE : Brood.WorkerPath.LINEAGE_MALE_REPRODUCTIVE);
    }
}
