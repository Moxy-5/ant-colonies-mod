package com.antcolonies.savanna.animal;

import net.minecraft.sounds.SoundEvent;

/**
 * An insect that sings (2026-12-15, {@code docs/plans/singing-insects.md}): the player's side plays its song from where it is
 * for as long as it says it sings ({@code client/InsectVoices}), so every voice heard has its insect. Asked on both sides.
 */
public interface SingingInsect {
    /** Whether it sings now. */
    boolean singing();

    /** Its song: one loop. */
    SoundEvent song();

    /** How loud its song is at its loudest (Minecraft's volume). */
    float songLoud();

    /** How loud its kind sings at this time of day (0 to 1, {@link SongHours}). */
    double songHour(long dayTime);
}
