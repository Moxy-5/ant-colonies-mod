package com.antcolonies.savanna.colony;

import java.util.UUID;

import org.jetbrains.annotations.Nullable;

import com.antcolonies.colony.Colony;
import com.antcolonies.colony.NurseFood;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;

/** Accepted portions, not a parallel food store. Only a witnessed, attributable serving can establish recruitment. */
public final class Nutrition implements NurseFood.Care {
    private final Colony colony;
    private int queenMeals;
    private int kingMeals;
    private int broodMeals;
    private int harvestedBroodMeals;
    @Nullable private UUID firstBrood;

    Nutrition(Colony colony) {
        this.colony = colony;
    }

    @Override
    public boolean active() {
        return FoodCycle.active(colony);
    }

    public int queenMeals() { return queenMeals; }
    public int kingMeals() { return kingMeals; }
    public int broodMeals() { return broodMeals; }
    public int harvestedBroodMeals() { return harvestedBroodMeals; }
    public boolean harvestedMeal() { return harvestedBroodMeals > 0; }
    @Nullable public UUID firstBrood() { return firstBrood; }

    @Override
    public void served(ServerLevel level, NurseFood.Recipient recipient, @Nullable UUID broodId, boolean harvested,
            boolean counted, long before, long after) {
        if (!active()) return;
        switch (recipient) {
            case QUEEN -> {
                if (after == before + 1) queenMeals++;
            }
            case KING -> {
                if (before == 1 && after == 0) kingMeals++;
            }
            case BROOD -> {
                if (after != before + 1) return;
                broodMeals++;
                var development = FoodCycle.development(colony);
                if (development != null) development.fedBrood(level, harvested);
                // For counted meals the garden must still prove the origin before the debit.
                if (harvested && broodId != null) {
                    if (harvestedBroodMeals == 0) firstBrood = broodId;
                    harvestedBroodMeals++;
                }
            }
            case SOLDIER -> { } // Adult upkeep is not a meal to developing brood.
        }
    }

    void save(CompoundTag tag) {
        tag.putInt("queenMeals", queenMeals);
        tag.putInt("kingMeals", kingMeals);
        tag.putInt("broodMeals", broodMeals);
        tag.putInt("harvestedBroodMeals", harvestedBroodMeals);
        if (firstBrood != null) tag.putUUID("firstHarvestBrood", firstBrood);
    }

    void load(CompoundTag tag) {
        for (var key : new String[]{"queenMeals", "kingMeals", "broodMeals", "harvestedBroodMeals"}) {
            if (!tag.contains(key, Tag.TAG_INT) || tag.getInt(key) < 0)
                throw new IllegalArgumentException("Invalid trial counter " + key);
        }
        queenMeals = tag.getInt("queenMeals");
        kingMeals = tag.getInt("kingMeals");
        broodMeals = tag.getInt("broodMeals");
        harvestedBroodMeals = tag.getInt("harvestedBroodMeals");
        if (harvestedBroodMeals > broodMeals || (harvestedBroodMeals > 0) != tag.contains("firstHarvestBrood")
                || tag.contains("firstHarvestBrood") && !tag.hasUUID("firstHarvestBrood"))
            throw new IllegalArgumentException("Invalid first harvest receipt");
        firstBrood = harvestedBroodMeals > 0 ? tag.getUUID("firstHarvestBrood") : null;
    }
}
