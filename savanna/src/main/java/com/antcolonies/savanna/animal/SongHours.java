package com.antcolonies.savanna.animal;

import net.minecraft.util.Mth;

/**
 * When the savanna's singing insects sing and how loud (2026-12-15, {@code docs/plans/singing-insects.md}; the hours of the
 * red thornveld's first voices, 2026-12-14, moved here: the insects sing by them on the server, and each one's sound is as
 * loud as them on the player's side). By the day clock (Minecraft's scale: 0 is 6:00, 1000 an hour).
 */
public final class SongHours {
    private SongHours() {
    }

    /** How loud the cicadas are, 0 to 1: they strike up from 9:00 in the heat, are loudest at noon and fall silent by 17:30. */
    public static double cicadas(long dayTime) {
        double t = Math.floorMod(dayTime, 24000L);
        return smooth(3000, 5500, t) * (1 - smooth(9500, 11500, t));
    }

    /** How loud the crickets are: from 17:45 on, loudest through the dusk, fewer in the small hours, silent by sunrise. */
    public static double crickets(long dayTime) {
        double t = Math.floorMod(dayTime, 24000L);
        return smooth(11750, 13000, t) * (1 - 0.45 * smooth(15500, 18000, t)) * (1 - smooth(22000, 23300, t));
    }

    private static double smooth(double from, double to, double v) {
        double t = Mth.clamp((v - from) / (to - from), 0.0, 1.0);
        return t * t * (3 - 2 * t);
    }
}
