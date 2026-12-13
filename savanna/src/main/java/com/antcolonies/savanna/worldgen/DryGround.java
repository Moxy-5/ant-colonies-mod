package com.antcolonies.savanna.worldgen;

/**
 * Which ground a spot of savanna shows (the drylands, step 2, {@code docs/plans/dry-savanna.md}): the one rule, worked
 * out from the world's seed, the place and the dryness number ({@link Drylands#dryness}) alone, so it is the same
 * whoever asks and whenever (new land lays it with {@link DryGroundFeature}; later steps' plants can ask it where the
 * bare ground lies before a chunk is made).
 *
 * <p>What it draws is the looks page's scenes (the user's approved look, "The Drylands: the New Blocks"):
 * <ul>
 * <li><b>The turf turns to straw</b> where the land turns dry: Minecraft's grass up to dryness {@link #STRAW_FROM},
 * all straw turf from {@link #STRAW_FULL}, a loose mix of the two between (about 30 blocks), so the gold begins as
 * flecks and small clumps in the woodland's edge, not at a line.</li>
 * <li><b>Openings of bare red earth</b> with a broken rim of worn ochre earth: none below dryness {@link #OPEN_FROM},
 * their full number from {@link #OPEN_FULL}. Over most of the dry savanna (the gold plain) they are small and few,
 * 4 to 7 blocks across, about one to 26 blocks; in thorn country (a slow noise: about a sixth of the dry land is deep
 * thorn country, a third on the way to it) they are 8 to 16 across and often touch: about a fifth of the ground red,
 * a tenth worn ochre, as the page's red thorn scene.</li>
 * <li><b>The game trails' worn middles</b> ({@link GrassFields}, which says where the grass stands): ochre earth.</li>
 * </ul>
 * No stony earth (the user, 2026-12-13, on its grey patches: "I think it looks better without them for minecraft"): the
 * one opening in six that was stony is left out, so the turf and its grass run on over it.
 * <p><b>The deadwood flats</b> ({@code docs/plans/deadwood-flats.md}; Neon's rule, approved on its page): over {@link #FADE} blocks from their border inward ({@link #fade}) the turf breaks up into islands with dusty
 * earth between, then hard flat pan with cracked pan in patches and a little pebble grit. Neon's patches, 5 to 10 blocks across, made a scene 76 blocks long; over
 * a flat of 700 the same mix everywhere read as camouflage, so a slow noise ({@link #STRETCH}) makes one stretch clean
 * pan, another cracked, another dusty, as many of each as Neon's overall (my pick). Neon's fade stands in for the
 * plain's openings there: an opening or a worn trail on an island of turf is dust past the fade's first third.
 * <p>All the numbers are my picks, read off the page's four scenes; {@code DryGroundTest} draws the rule as a map
 * ({@code references/drylands/ground_map.png}) to look at after any change.
 */
public final class DryGround {
    /** A spot's ground: the land's own turf (see {@link #straw}), or one of the bare earths. */
    public enum Kind {
        TURF, OCHRE, RED, DUST, HARDPAN, CRACKED, GRIT;

        /** One of the deadwood flats' own grounds. */
        public boolean flats() {
            return ordinal() >= DUST.ordinal();
        }
    }

    /** The turf turns from Minecraft's grass to straw between these dryness numbers (the dry savanna begins at 0.61). */
    public static final double STRAW_FROM = 0.54, STRAW_FULL = 0.66;
    /** The openings begin at the first dryness number and reach their full number at the second. */
    public static final double OPEN_FROM = 0.56, OPEN_FULL = 0.85;
    /** The openings' grid: at most one in each square of this many blocks, its middle anywhere in the square. */
    static final int CELL = 16;
    /** How big thorn country's slow noise is, in blocks, and the part of it that counts as thorn country (0 to 1). */
    static final double COUNTRY = 110, COUNTRY_FROM = 0.52, COUNTRY_FULL = 0.68;
    /** One opening in this many is left out (it was stony; the red ones stay as many and where they were). */
    static final int LEFT_OUT_ONE_IN = 6;

    /** How many blocks inside the flats' border the ground has turned for good, and how far in the plain's red earth still shows. */
    public static final double FADE = 40, EARTHS_TO = 0.33;
    /** How big the flats' stretches of clean, cracked and dusty pan are, in blocks. */
    static final double STRETCH = 44;

    private DryGround() {
    }

    /**
     * How far the land has turned to flats, 0 to 1, at a spot {@code into} blocks inside them
     * ({@link Drylands#intoFlats}): 0 outside and on their border, 1 from {@link #FADE} blocks in, the line between
     * wandering a few blocks so it is never straight.
     */
    public static double fade(long seed, int x, int z, double into) {
        if (into <= 0) {
            return 0;
        }
        return smooth((into + 7.5 * (noise(seed, x, z, 8.0, 501) - 0.5) + 2.8 * (noise(seed, x, z, 3.2, 502) - 0.5)) / FADE);
    }

    /** The ground at a spot of dry land with this dryness number, {@code into} blocks inside the deadwood flats (0 or less: outside). */
    public static Kind kind(long seed, int x, int z, double dryness, double into) {
        double t = fade(seed, x, z, into);
        if (t <= 0) {
            return kind(seed, x, z, dryness);
        }
        if (t < 0.82 && 0.65 * turned(seed, x, z, 5.2, 503, 0.6) + 0.35 * noise(seed, x, z, 2.3, 504) > t * 1.18 - 0.10) {
            Kind plain = kind(seed, x, z, dryness);
            return plain == Kind.TURF || t < EARTHS_TO ? plain : Kind.DUST;
        }
        // each patch's noise lifted or lowered by its stretch, the more the deeper in
        double dust = turned(seed, x, z, 5.8, 505, 1.1) + t * 0.9 * (turned(seed, x, z, STRETCH, 511, 0.4) - 0.5);
        if (t < 0.52 || dust > 0.72 || dust > 0.58 && t < 0.85) {
            return Kind.DUST;
        }
        double crack = turned(seed, x, z, 7.0, 506, 1.8) + t * 1.2 * (turned(seed, x, z, STRETCH, 512, 1.4) - 0.5);
        if (t > 0.62 && crack > 0.76 - 0.24 * smooth((t - 0.62) / 0.38)) {
            return Kind.CRACKED;
        }
        return turned(seed, x, z, 4.6, 507, 0.9) > 0.74 ? Kind.GRIT : Kind.HARDPAN;
    }

    /** Whether the turf at a spot is straw turf (else Minecraft's grass block). */
    public static boolean straw(long seed, int x, int z, double dryness) {
        double t = (dryness - STRAW_FROM) / (STRAW_FULL - STRAW_FROM);
        // flecks and clumps a few blocks across, more of them the drier it gets
        return t >= 1 || t > 0 && 0.45 * hash(seed, x, z, 1) + 0.55 * noise(seed, x, z, 3.0, 12) < smooth(t);
    }

    /** How much a spot is thorn country: 0 on the gold plain, 1 deep in the red. */
    public static double thorn(long seed, int x, int z) {
        double n = 0.65 * noise(seed, x, z, COUNTRY, 2) + 0.35 * noise(seed, x, z, COUNTRY / 2.7, 3);
        return smooth((n - COUNTRY_FROM) / (COUNTRY_FULL - COUNTRY_FROM));
    }

    /** The ground at a spot of savanna land with this dryness number. */
    public static Kind kind(long seed, int x, int z, double dryness) {
        double share = Math.min(1, (dryness - OPEN_FROM) / (OPEN_FULL - OPEN_FROM));
        if (share <= 0) {
            return Kind.TURF;
        }
        Kind found = GrassFields.worn(seed, x, z, dryness) ? Kind.OCHRE : Kind.TURF; // a game trail's trodden middle
        double ragged = 0.5 * (noise(seed, x, z, 3.0, 4) - 0.5);
        int cx0 = Math.floorDiv(x, CELL), cz0 = Math.floorDiv(z, CELL);
        for (int cx = cx0 - 1; cx <= cx0 + 1; cx++) {
            for (int cz = cz0 - 1; cz <= cz0 + 1; cz++) {
                double mx = (cx + hash(seed, cx, cz, 5)) * CELL, mz = (cz + hash(seed, cx, cz, 6)) * CELL;
                double thorn = thorn(seed, (int) mx, (int) mz);
                // gold plain: about one square in three holds a small opening; thorn country: more than half a big one
                if (hash(seed, cx, cz, 7) >= share * (0.36 + 0.19 * thorn)
                        || (int) (hash(seed, cx, cz, 10) * 1000) % LEFT_OUT_ONE_IN == 0) {
                    continue;
                }
                double rx = lerp(1.8, 4.0, thorn) + hash(seed, cx, cz, 8) * lerp(1.6, 4.0, thorn);
                double rz = lerp(1.8, 4.0, thorn) + hash(seed, cx, cz, 9) * lerp(1.6, 4.0, thorn);
                double d = Math.hypot((x + 0.5 - mx) / rx, (z + 0.5 - mz) / rz) + ragged;
                if (d < 1) {
                    return Kind.RED;
                }
                if (d < 1 + lerp(1.3, 1.9, thorn) / Math.min(rx, rz) && hash(seed, x, z, 11) > 0.22) {
                    found = Kind.OCHRE; // the worn rim, broken here and there
                }
            }
        }
        return found;
    }

    private static double lerp(double a, double b, double t) {
        return a + (b - a) * t;
    }

    static double smooth(double t) {
        t = Math.max(0, Math.min(1, t));
        return t * t * (3 - 2 * t);
    }

    /** A number from 0 to under 1, the same for the same seed, place and salt. */
    static double hash(long seed, int x, int z, int salt) {
        long h = seed ^ x * 0x9E3779B97F4A7C15L ^ z * 0xC2B2AE3D27D4EB4FL ^ salt * 0x165667B19E3779F9L;
        h ^= h >>> 33;
        h *= 0xFF51AFD7ED558CCDL;
        h ^= h >>> 33;
        h *= 0xC4CEB9FE1A85EC53L;
        h ^= h >>> 33;
        return (h >>> 11) * 0x1.0p-53;
    }

    /** {@link #noise} with its grid turned by an angle, so nothing it draws runs along the rows of blocks. */
    static double turned(long seed, double x, double z, double scale, int salt, double angle) {
        double c = Math.cos(angle), s = Math.sin(angle);
        return noise(seed, x * c - z * s, x * s + z * c, scale, salt);
    }

    /** Smooth noise from 0 to 1 whose lumps are about {@code scale} blocks across. */
    static double noise(long seed, double x, double z, double scale, int salt) {
        double fx = x / scale, fz = z / scale;
        int x0 = (int) Math.floor(fx), z0 = (int) Math.floor(fz);
        double tx = fx - x0, tz = fz - z0;
        tx = tx * tx * (3 - 2 * tx);
        tz = tz * tz * (3 - 2 * tz);
        double a = hash(seed, x0, z0, salt) * (1 - tx) + hash(seed, x0 + 1, z0, salt) * tx;
        double b = hash(seed, x0, z0 + 1, salt) * (1 - tx) + hash(seed, x0 + 1, z0 + 1, salt) * tx;
        return a * (1 - tz) + b * tz;
    }
}
