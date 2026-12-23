package com.antcolonies.savanna.colony;

import org.jetbrains.annotations.Nullable;

import com.antcolonies.colony.Colony;
import com.antcolonies.savanna.SavannaSpecies;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;

/** Explicit, saved Phase 7 opt-in. A Phase 5/6 trial alone is not a defense trial. */
public final class Phase7Trial {
    static final String KEY = Colony.PHASE7_DEFENSE_KEY;
    private static final int FORMAT = 1;

    public enum Layout {
        TWO_ROUTE("two"), SINGLE_ROUTE("single"), EMPTY_SITE("empty");

        private final String key;
        Layout(String key) { this.key = key; }
    }

    private Phase7Trial() {}

    public static boolean active(@Nullable Colony colony) {
        return layout(colony) != null;
    }

    public static @Nullable Layout layout(@Nullable Colony colony) {
        if (colony == null || !eligible(colony)) return null;
        return colony.part(SavannaParts.FOOD_CYCLE).map(FoodCycle::defenseLayout).orElse(null);
    }

    /** Only the disposable scene builder and its fixtures call this, after enabling its food cycle. */
    public static void enable(Colony colony, Layout layout) {
        java.util.Objects.requireNonNull(layout);
        if (!eligible(colony)) throw new IllegalStateException("Phase 7 needs a marked Macrotermes food trial");
        colony.part(SavannaParts.FOOD_CYCLE).orElseThrow().enableDefense(layout);
    }

    private static boolean eligible(Colony colony) {
        return colony.version() == SavannaParts.TERMITE_TRIAL
                && SavannaSpecies.MACROTERMES.equals(colony.getSpecies()) && FoodCycle.active(colony);
    }

    static void save(Colony colony, CompoundTag colonyTag, @Nullable Layout layout) {
        if (layout == null) return;
        var tag = new CompoundTag();
        tag.putInt("format", FORMAT);
        tag.putString("layout", layout.key);
        tag.putUUID("owner", colony.getId());
        tag.putLong("site", colony.getCenter().asLong());
        colonyTag.put(KEY, tag);
    }

    static @Nullable Layout load(Colony colony, CompoundTag colonyTag, boolean supportedFood) {
        var raw = colonyTag.get(KEY);
        if (raw == null) return null;
        if (colony.version() != SavannaParts.TERMITE_TRIAL || !SavannaSpecies.MACROTERMES.equals(colony.getSpecies())
                || !supportedFood || !(raw instanceof CompoundTag tag)
                || !tag.contains("format", Tag.TAG_INT) || tag.getInt("format") != FORMAT
                || !tag.contains("layout", Tag.TAG_STRING) || !tag.hasUUID("owner")
                || !tag.getUUID("owner").equals(colony.getId())
                || !tag.contains("site", Tag.TAG_LONG) || tag.getLong("site") != colony.getCenter().asLong()) {
            throw new IllegalArgumentException("Unsupported " + KEY + " for " + colony.getId());
        }
        for (Layout layout : Layout.values()) if (layout.key.equals(tag.getString("layout"))) return layout;
        throw new IllegalArgumentException("Unknown " + KEY + " layout for " + colony.getId());
    }
}
