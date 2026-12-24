package com.antcolonies.savanna.animal;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.Mth;

/**
 * How full a hunter is ({@code docs/plans/real-hunger.md}): its stomach, 1 (it can eat no more) to 0 (empty), empties with the
 * world's time and is filled by what it really eats, bite by bite. What it does follows from it ({@link Mood}); nothing
 * starves to death. Every number is my pick.
 */
public final class Hunger {
    /** What its stomach makes of it. */
    public enum Mood {
        /** Lazes about; prey may walk past. */
        FULL,
        /** Takes an easy chance near it, at its usual hours. */
        PECKISH,
        /** Goes out to find prey, near or far, at any hour. */
        HUNGRY,
        /** The same, and bolder: bigger risks, others' kills. */
        STARVING;

        /** Whether it sets out for food. */
        public boolean searches() {
            return this == HUNGRY || this == STARVING;
        }
    }

    /** Full above the first share of a stomach, peckish above the second, hungry above the third, else starving. */
    static final float FULL_ABOVE = 0.6F, PECKISH_ABOVE = 0.35F, HUNGRY_ABOVE = 0.1F;

    /** A full stomach is empty after this long (ticks). */
    private final int lasts;
    /** What was in it at that time of the world. */
    private float food = PECKISH_ABOVE;
    private long at = Long.MIN_VALUE;

    Hunger(int lasts) {
        this.lasts = lasts;
    }

    /** What is in it now, 0 to 1 ({@code now}: the level's game time). */
    public float food(long now) {
        return at == Long.MIN_VALUE ? food : Mth.clamp(food - (float) Math.max(0L, now - at) / lasts, 0.0F, 1.0F);
    }

    public Mood mood(long now) {
        float f = food(now);
        return f > FULL_ABOVE ? Mood.FULL : f > PECKISH_ABOVE ? Mood.PECKISH : f > HUNGRY_ABOVE ? Mood.HUNGRY : Mood.STARVING;
    }

    /** Eats this share of a stomach. */
    void ate(long now, float share) {
        set(now, food(now) + share);
    }

    void set(long now, float food) {
        this.food = Mth.clamp(food, 0.0F, 1.0F);
        at = now;
    }

    /** Just into a mood: the most that is in it then (a game test's or a new animal's start). */
    void set(long now, Mood mood) {
        set(now, switch (mood) {
            case FULL -> 1.0F;
            case PECKISH -> FULL_ABOVE;
            case HUNGRY -> PECKISH_ABOVE;
            case STARVING -> HUNGRY_ABOVE;
        });
    }

    void save(CompoundTag tag, long now) {
        tag.putFloat("Food", food(now));
        tag.putLong("FoodAt", now);
    }

    /** False when nothing was saved (an animal from before this): its owner picks a start. */
    boolean load(CompoundTag tag) {
        if (!tag.contains("Food")) {
            return false;
        }
        food = Mth.clamp(tag.getFloat("Food"), 0.0F, 1.0F);
        at = tag.getLong("FoodAt");
        return true;
    }

    /** For the animal's {@code about()} line: "HUNGRY 0.31". */
    public String about(long now) {
        return mood(now) + String.format(java.util.Locale.ROOT, " %.2f", food(now));
    }

    /**
     * Whether a player put it down (a spawn egg, {@code /summon}, a dispenser): such a hunter starts starving, whichever kind it
     * is, so that it goes hunting at once (the user, 2026-12-23: easier to test). What the world sends starts as it did.
     */
    static boolean byHand(net.minecraft.world.entity.MobSpawnType how) {
        return how == net.minecraft.world.entity.MobSpawnType.SPAWN_EGG || how == net.minecraft.world.entity.MobSpawnType.COMMAND
                || how == net.minecraft.world.entity.MobSpawnType.DISPENSER;
    }
}
