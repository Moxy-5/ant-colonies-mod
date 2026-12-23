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
 * <p><b>The red thornveld</b> ({@link #thornveld}; {@code docs/plans/red-thornveld.md}, Neon's panorama): over the same
 * {@link #FADE} blocks the turf shrinks to pockets, each in a belt of worn ochre earth, with red earth between. One noise
 * draws all three, as heights draw a map's contour lines, so red never meets turf but through its ochre, and the share
 * each has grows evenly with the fade. The plain's game trails run on through it, wider, red and pebbly
 * ({@link GrassFields#fromTrail}); beside them lie the hollows where the animals bathe in the dust ({@link #hollow}).
 * <p><b>The rocky steppe</b> ({@link #steppe}; {@code docs/plans/rocky-steppe.md}, Neon's ground page): over the same
 * {@link #FADE} blocks gravelly earth comes up through the turf, then flat granite peeks through the gravel, small stones
 * lying along its edges, till only pockets of turf are left. One noise again, so the rock lies in its gravel, never in turf.
 * <p>All the numbers are my picks, read off the page's four scenes; {@code DryGroundTest} draws the rule as a map
 * ({@code references/drylands/ground_map.png}) to look at after any change.
 */
public final class DryGround {
    /** A spot's ground: the land's own turf (see {@link #straw}), or one of the bare earths. */
    public enum Kind {
        TURF, OCHRE, RED, PEBBLE, RED_DUST, TRACKS, STEPPE, PAVEMENT, DUST, HARDPAN, CRACKED, GRIT, /** The steppe's broken rock, on its shelves' faces and in its stony patches. */ ROCK;

        /** One of the deadwood flats' own grounds (the rocky steppe has their pebble grit too). */
        public boolean flats() {
            return ordinal() >= DUST.ordinal() && this != ROCK;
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

    /**
     * Deep in the red thornveld, off its trails: the share of the ground that is not turf, and the share that is red. With the
     * trails' own red that comes to Neon's panorama, about 46 red, 34 ochre, 20 turf ({@code RedThornveldTest} counts it).
     */
    static final double NO_TURF = 0.77, ALL_RED = 0.32;
    /** The share of the red earth full of small stones: on a trail and off it. */
    static final double PEBBLES_TRAIL = 0.28, PEBBLES = 0.18;
    /** The dust hollows' grid: at most one in each square of this many blocks, in this share of them, where one of so many spots lies beside a trail. */
    static final int HOLLOWS = 54;
    private static final double HOLLOW_SHARE = 0.75;
    private static final int HOLLOW_SPOTS = 5;
    /** How far into the fade a hollow may lie: where the ground round it is red already. */
    private static final double HOLLOWS_FROM = 0.7;

    /**
     * Deep in the rocky steppe: the share of the ground that is bare granite, how much more round it has small stones (with
     * gaps), and the share that is not turf; and how far into the fade the first granite shows (Neon's, about 12 blocks in).
     */
    static final double ROCK = 0.27, MARGIN = 0.10, NO_STEPPE_TURF = 0.92, ROCK_FROM = 0.22;
    /** The share of the steppe's gravel with loose stones on it. */
    static final double STONES = 0.03;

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

    /** The ground at a spot of dry land with this dryness number, {@code into} blocks inside the red thornveld ({@link Drylands#intoThornveld}; 0 or less: outside). */
    public static Kind thornveld(long seed, int x, int z, double dryness, double into) {
        double t = fade(seed, x, z, into);
        Kind plain = t < 0.5 ? kind(seed, x, z, dryness) : Kind.TURF; // the plain's own small openings, while it is more plain than not
        if (t <= 0) {
            return plain;
        }
        double hollow = t > HOLLOWS_FROM ? hollow(seed, x, z) : 9;
        if (hollow < 1) {
            return hollow > 0.3 && hollow < 0.85 && hash(seed, x, z, 609) < 0.4 ? Kind.TRACKS : Kind.RED_DUST;
        }
        double trail = GrassFields.fromTrail(seed, x, z, t);
        if (trail < 0 && 0.6 * noise(seed, x, z, 3.5, 604) + 0.4 * hash(seed, x, z, 605) < 0.1 + 1.3 * t) {
            return hash(seed, x, z, 606) < PEBBLES_TRAIL ? Kind.PEBBLE : Kind.RED; // worn red in spots at first, then all along
        }
        double lie = lie(seed, x, z);
        if (lie < ALL_RED * t || plain == Kind.RED) {
            return hash(seed, x, z, 607) < PEBBLES * t ? Kind.PEBBLE : Kind.RED;
        }
        boolean rim = trail < 1.1 && hash(seed, x, z, 608) < 0.75 * t; // a trail's trodden edge
        return lie < NO_TURF * t || rim || plain == Kind.OCHRE ? Kind.OCHRE : Kind.TURF;
    }

    /** How far outside a steppe's edge its gravel and flat granite still lie, at most, in blocks. */
    public static final double STEPPE_FRINGE = 24;

    /** {@link #steppe(long, int, int, double, double, double)} on level ground. */
    public static Kind steppe(long seed, int x, int z, double dryness, double into) {
        return steppe(seed, x, z, dryness, into, 0);
    }

    /**
     * The ground at a spot {@code into} blocks inside a rocky steppe ({@link Drylands#intoSteppe}; under 0: so far outside), as
     * the user approved it on the page ({@code tools/drylands/steppe_land/page.template.html}, 2026-12-17): inside, silver turf
     * ({@link Kind#TURF}: the steppe's own) with gravel and bare granite in patches, the granite showing on every step of its
     * shelves ({@code slope}: how many blocks the spot stands over the lowest ground beside it); round its edge a frayed fringe
     * of gravel and flat rock, which reaches a little way out into the land before it. Outside, {@link Kind#TURF} says: none of
     * the steppe's ground here, the land's own rule goes on. {@code dryness} is not asked (a steppe is dry all through).
     */
    public static Kind steppe(long seed, int x, int z, double dryness, double into, double slope) {
        if (into < -STEPPE_FRINGE) {
            return Kind.TURF;
        }
        double sx = x + Math.floorMod(seed, 4099), sz = z + Math.floorMod(seed >> 13, 4099); // (the page's noise, moved by the world's seed)
        int ix = (int) sx, iz = (int) sz;
        double fray = into + (Highland.fbm(sx * 0.055, sz * 0.055, 821) - 0.5) * 44, lie = Highland.fbm(sx * 0.075, sz * 0.075, 301) - 0.10 * slope;
        if (fray < -6) {
            return Kind.TURF;
        }
        if (fray < 12) { // the frayed edge: gravel and flat rock among the turf, more of them the further in
            return Highland.hash(ix, iz, 822) < 0.5 + fray * 0.03 ? lie < 0.42 ? Kind.PAVEMENT : Kind.STEPPE : Kind.TURF;
        }
        if (fray < 30 && lie < 0.56) {
            return lie < 0.46 ? Kind.PAVEMENT : Kind.STEPPE;
        }
        if (lie < 0.43 || slope > 0 && Highland.noise(sx * 0.16, sz * 0.16, 317) > 0.62) {
            return slope > 0 || Highland.noise(sx * 0.2, sz * 0.2, 333) <= 0.38 ? Kind.ROCK : Kind.PAVEMENT;
        }
        return lie < 0.485 || Highland.hash(ix, iz, 511) < 0.03 ? Kind.STEPPE : Kind.TURF;
    }

    /** Whether loose stones lie on the gravel at a spot {@code into} blocks inside the rocky steppe (the first ones in its fade). */
    public static boolean stones(long seed, int x, int z, double into) {
        return into > 0 && hash(seed, x, z, 708) < STONES && hash(seed, x, z, 709) < 2 * fade(seed, x, z, into);
    }

    /** How high a spot lies on {@link #thornveld}'s noise (the one below). */
    static double lie(long seed, int x, int z) {
        return lie(seed, x, z, 601, 11);
    }

    /**
     * How high a spot lies on a land's noise, its lumps about {@code scale} blocks across, as a share of all the land: a
     * tenth of it lies under 0.1, half under 0.5. (The three smooth noises added up fall in a bell round a half; this is
     * the curve of their sum, read off it.)
     */
    private static double lie(long seed, int x, int z, int salt, double scale) {
        double n = 0.5 * turned(seed, x, z, scale, salt, 0.8) + 0.3 * turned(seed, x, z, 4.8, salt + 1, 2.1) + 0.2 * turned(seed, x, z, STRETCH, salt + 2, 1.2);
        return 1 / (1 + Math.exp(-(n - 0.5) / 0.071));
    }

    /** Whether a spot lies in the heart of one of the red thornveld's pockets of turf. */
    static boolean deepTurf(long seed, int x, int z) {
        return lie(seed, x, z) > 1 - 0.45 * (1 - NO_TURF);
    }

    /**
     * Where a spot lies in the red thornveld's dust hollows: 0 in the middle of one, 1 at its edge, over 1 outside. Neon's,
     * 4 to 6 blocks across, worn by warthogs (and elephants, one day) rolling in the dust, always beside a trail.
     */
    static double hollow(long seed, int x, int z) {
        int cx0 = Math.floorDiv(x, HOLLOWS), cz0 = Math.floorDiv(z, HOLLOWS);
        double nearest = 9;
        for (int cx = cx0 - 1; cx <= cx0 + 1; cx++) {
            for (int cz = cz0 - 1; cz <= cz0 + 1; cz++) {
                if (hash(seed, cx, cz, 610) >= HOLLOW_SHARE) {
                    continue;
                }
                double rx = 2.1 + 1.0 * hash(seed, cx, cz, 611), rz = 2.1 + 1.0 * hash(seed, cx, cz, 612);
                for (int k = 0; k < HOLLOW_SPOTS; k++) { // the square's first spot beside a trail
                    int mx = (int) Math.floor((cx + hash(seed, cx, cz, 620 + k)) * HOLLOWS), mz = (int) Math.floor((cz + hash(seed, cx, cz, 630 + k)) * HOLLOWS);
                    double d = Math.hypot((x - mx) / rx, (z - mz) / rz);
                    if (d < 2.5 || k < HOLLOW_SPOTS - 1 && reaches(seed, cx, cz, k, x, z)) {
                        double beside = GrassFields.fromTrail(seed, mx, mz, 1);
                        if (beside > 2 && beside < 5) {
                            nearest = Math.min(nearest, d + 0.5 * (noise(seed, x, z, 2.4, 613) - 0.5));
                            break;
                        }
                    }
                }
            }
        }
        return nearest;
    }

    /** The middle ({x, z}) of the dust hollow nearest a spot, within so many blocks (one square of their grid at most); null with none. */
    static int @org.jetbrains.annotations.Nullable [] hollowNear(long seed, int x, int z, int within) {
        int[] nearest = null;
        double best = within;
        for (int cx = Math.floorDiv(x - within, HOLLOWS); cx <= Math.floorDiv(x + within, HOLLOWS); cx++) {
            for (int cz = Math.floorDiv(z - within, HOLLOWS); cz <= Math.floorDiv(z + within, HOLLOWS); cz++) {
                for (int k = 0; k < HOLLOW_SPOTS && hash(seed, cx, cz, 610) < HOLLOW_SHARE; k++) { // (as hollow() picks its spot)
                    int mx = (int) Math.floor((cx + hash(seed, cx, cz, 620 + k)) * HOLLOWS), mz = (int) Math.floor((cz + hash(seed, cx, cz, 630 + k)) * HOLLOWS);
                    double beside = GrassFields.fromTrail(seed, mx, mz, 1);
                    if (beside > 2 && beside < 5) {
                        if (Math.hypot(x - mx, z - mz) < best) {
                            best = Math.hypot(x - mx, z - mz);
                            nearest = new int[] {mx, mz};
                        }
                        break;
                    }
                }
            }
        }
        return nearest;
    }

    /** Whether a later spot of this square lies near enough to count here (then whether this one is beside a trail must be known). */
    private static boolean reaches(long seed, int cx, int cz, int k, int x, int z) {
        for (int later = k + 1; later < HOLLOW_SPOTS; later++) {
            if (Math.abs((cx + hash(seed, cx, cz, 620 + later)) * HOLLOWS - x) < 8 && Math.abs((cz + hash(seed, cx, cz, 630 + later)) * HOLLOWS - z) < 8) {
                return true;
            }
        }
        return false;
    }

    /** How many layers of kicked-up red dust lie at a spot: round a hollow's rim, deepest against it, with gaps; 0 for none. */
    public static int redDrift(long seed, int x, int z, double into) {
        if (fade(seed, x, z, into) <= HOLLOWS_FROM) {
            return 0;
        }
        double hollow = hollow(seed, x, z);
        return hollow < 1 || hollow >= 1.75 || hash(seed, x, z, 614) < 0.35 ? 0 : hollow < 1.35 ? 2 : 1;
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
    public static double hash(long seed, int x, int z, int salt) {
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
