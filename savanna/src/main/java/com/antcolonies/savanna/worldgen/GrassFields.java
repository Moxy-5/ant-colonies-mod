package com.antcolonies.savanna.worldgen;

/**
 * Where the dry savanna's grass stands (the drylands, step 2, {@code docs/plans/dry-savanna.md}, "The grass fields and
 * the trails"; the user, 2026-12-13: "to look like a proper field with pathways"): the one rule, worked out from the
 * world's seed, the place and the dryness number alone, as {@link DryGround} is, so a field and a trail run on over
 * chunk borders without a seam. New land lays it with {@link GrassFieldsFeature}.
 *
 * <p>It is drawn the way Minecraft draws its rivers: a trail is the line along which a slow noise crosses its middle,
 * so it winds, forks where two noises' lines cross, and leads on.
 * <ul>
 * <li><b>Trails:</b> game trails with no grass on them, two kinds: main ones about 3 blocks wide, bare down to worn
 * ochre earth along the middle here and there ({@link #worn}, read by {@link DryGround#kind}), and side ones about
 * 1.7 wide. (They slow a grass fire; only a gap of three blocks and more surely stops one.)</li>
 * <li><b>Fields:</b> between the trails the grass stands shoulder to shoulder in big soft-edged patches, 19 blocks in 20
 * of a patch's inside filled, thinning out over a few blocks at its edge. A slower noise makes one stretch a sea of
 * grass and another thin, open land; thorn country is thinner.</li>
 * <li><b>Tall grass</b> in pockets deep inside a patch, never beside a trail, so the way ahead stays open.</li>
 * <li><b>Green tufts in patches of their own</b> (not single dots), and more of them in a big tree's shade, where real
 * savanna grass stays green longest.</li>
 * </ul>
 * On the deadwood flats ({@link DryGround#fade}) the fields thin out over the same 40 blocks as the turf breaks up, tall
 * grass first, the last tufts clipped short. Out on the bare pan grass holds on only where something shelters it
 * ({@link #tucked}): round a boulder, round some of the dead trees ({@link DeadForest#grassy}), under a step of the ground; in the open hardly one
 * tuft in four hundred blocks (the user, 2026-12-13: "instead of random yellow confetti").
 * All the numbers are my picks, from the layout the user said yes to (2026-12-13); {@code GrassFieldsTest} counts it and
 * draws it as a map ({@code references/drylands/fields_map.png}) to look at after any change.
 */
public final class GrassFields {
    /** What grows on a block of turf; the plumes, pink rose plume grass, on the red thornveld's bare earth too. */
    public enum Plant {
        NONE, SHORT, TALL, CLIPPED, PLUME, TALL_PLUME, /** The rocky steppe's: wine-red grass, and silver grass tall and short. */ WINE, SILVER_TALL, SILVER_SHORT;

        public boolean plume() {
            return this == PLUME || this == TALL_PLUME;
        }
    }

    /** The fields begin, thin, at the first dryness number (the dry savanna's edge) and are full at the second. */
    public static final double FIELDS_FROM = 0.58, FIELDS_FULL = 0.70;
    /** Half a trail's width in blocks, main and side. */
    static final double MAIN_HALF = 1.45, SIDE_HALF = 0.85;
    /** The same deep in the red thornveld, where the trails are the land's open lanes: the main ones 4 to 7 blocks wide, the side ones about 3. */
    static final double RED_MAIN_HALF = 2.75, RED_SIDE_HALF = 1.5, RED_WANDER = 1.5;
    /** The share of the thornveld's turf with a tuft of gold grass on it (Neon's). */
    static final double POCKET = 0.62;
    /** The same of the rocky steppe's last turf (Neon's). */
    static final double STONY_POCKET = 0.42;
    /** The shares of the blocks along a thornveld trail with rose plume grass, by how many blocks off its edge, where a stretch of it grows. */
    private static final double[] PLUMES = {0.50, 0.80, 0.60, 0.35, 0.15};
    /** A trail that only runs round a ring less than this many blocks across is left out, and how many ways round a spot that is looked for. */
    private static final int RING = 22, LOOKS = 12;
    /** How much greener a big tree's shade is (on the 0 to 1 noise the green patches are cut from). */
    static final double SHADE = 0.12;
    private static final double GREEN = 0.79, DRYING = 0.715;
    /** The plains' lasting green ({@link #lasting}) begins where the wet noise passes the first number and is whole this much further on. */
    static final double LASTING = 0.60, LASTING_RIM = 0.08;
    /** The share of the open pan's blocks with a lone clipped tuft, and what more the fade holds at its outer edge. */
    static final double LONE = 0.0025, LAST = 0.08;
    /** How far from a rock, a trunk or a step sheltered grass grows. */
    static final int SHELTER = 2;
    /** The shares of the sheltered blocks with a tuft, by how near: inside a clump, and between the clumps; a step's, along its sheltered stretches. */
    private static final double[] CLUMP = {0.72, 0.42}, GAP = {0.10, 0.02}, STEP = {0.34, 0.10};

    private GrassFields() {
    }

    /** How far the fields are there at a dryness number: 0 at the dry savanna's edge to 1. */
    static double full(double dryness) {
        return smooth((dryness - FIELDS_FROM) / (FIELDS_FULL - FIELDS_FROM));
    }

    /** The slow noise whose middle is the main trails ({@code side}: the side trails). */
    private static double lay(long seed, double x, double z, boolean side) {
        return side ? 0.82 * turned(seed, x, z, 40, 403, 2.0) + 0.18 * turned(seed, x, z, 15, 404, 0.3)
                : 0.80 * turned(seed, x, z, 62, 401, 0.5) + 0.20 * turned(seed, x, z, 21, 402, 1.1);
    }

    /**
     * About how many blocks a spot lies from the middle of the nearest main (or side) trail: how far the noise is from
     * its middle over how steep it is here. A line that closes on itself in a small ring is no trail.
     */
    static double to(long seed, int x, int z, boolean side) {
        return to(seed, x, z, side, MAIN_HALF);
    }

    /** {@code half}: half the width of the widest trail asked about (only so near a line is it looked at whether it is a ring). */
    private static double to(long seed, int x, int z, boolean side, double half) {
        double overX = lay(seed, x + 1, z, side) - lay(seed, x - 1, z, side), overZ = lay(seed, x, z + 1, side) - lay(seed, x, z - 1, side);
        // (a floor on the steepness: where the noise is flat a trail widens into a small clearing, no more)
        double away = Math.abs(lay(seed, x, z, side) - 0.5) / Math.max(0.006, 0.5 * Math.hypot(overX, overZ));
        return away < half + 0.5 && ring(seed, x, z, side) ? RING : away;
    }

    /** Whether the line here only runs round a small ring: everything {@link #RING} blocks off lies on one side of it. */
    private static boolean ring(long seed, int x, int z, boolean side) {
        int over = 0;
        for (int k = 0; k < LOOKS; k++) {
            double way = 2 * Math.PI * k / LOOKS;
            over += lay(seed, x + RING * Math.cos(way), z + RING * Math.sin(way), side) > 0.5 ? 1 : 0;
        }
        return over == 0 || over == LOOKS;
    }

    /** About how many blocks of grass lie between a spot and the nearest trail's edge; under 0 on a trail. */
    public static double fromTrail(long seed, int x, int z) {
        return Math.min(to(seed, x, z, false) - MAIN_HALF, to(seed, x, z, true) - SIDE_HALF) + 0.7 * (DryGround.noise(seed, x, z, 2.6, 405) - 0.5);
    }

    /** The same where the land has turned {@code t} of the way to the red thornveld ({@link DryGround#fade}): the same trails, wider. */
    public static double fromTrail(long seed, int x, int z, double t) {
        if (t <= 0) {
            return fromTrail(seed, x, z);
        }
        double wander = RED_WANDER * (DryGround.noise(seed, x, z, 19, 415) - 0.5);
        double main = MAIN_HALF + t * (RED_MAIN_HALF + wander - MAIN_HALF), side = SIDE_HALF + t * (RED_SIDE_HALF - SIDE_HALF);
        return Math.min(to(seed, x, z, false, RED_MAIN_HALF + RED_WANDER) - main, to(seed, x, z, true, RED_SIDE_HALF) - side)
                + 0.7 * (DryGround.noise(seed, x, z, 2.6, 405) - 0.5);
    }

    /** Whether a main trail's middle is worn down to bare earth at this spot of turf. */
    public static boolean worn(long seed, int x, int z, double dryness) {
        double full = full(dryness);
        return full > 0 && DryGround.noise(seed, x, z, 4, 406) > 0.46 + 0.54 * (1 - full) && to(seed, x, z, false) < 0.85;
    }

    /** What grows on the flats' bare ground at a spot {@code into} blocks inside them: a clipped tuft here and there, fewer the deeper in. */
    public static Plant stubble(long seed, int x, int z, double into) {
        double t = DryGround.fade(seed, x, z, into);
        return DryGround.hash(seed, x, z, 508) < LAST * Math.max(0, 1 - t / 0.60) + LONE ? Plant.CLIPPED : Plant.NONE;
    }

    /**
     * Whether a clipped tuft is tucked in on the flats' bare ground at a spot {@code cover} blocks off the nearest rock, trunk or
     * stump and {@code step} off ground a block higher (more than {@link #SHELTER}: none near). In clumps, so that a rock
     * has a few thick ones round it and not a ring, and by a step only along stretches of it, or the grass would draw the
     * land's contour lines.
     */
    public static boolean tucked(long seed, int x, int z, int cover, int step) {
        if (Math.min(cover, step) > SHELTER) {
            return false;
        }
        double clump = DryGround.noise(seed, x, z, 2.6, 523), share = 0;
        if (cover <= SHELTER) {
            share = clump > 0.5 ? CLUMP[cover - 1] : GAP[cover - 1];
        }
        if (step <= SHELTER && clump > 0.42) {
            share = Math.max(share, STEP[step - 1] * smooth((DryGround.noise(seed, x, z, 11, 524) - 0.55) / 0.12));
        }
        return DryGround.hash(seed, x, z, 522) < share;
    }

    public static Plant plant(long seed, int x, int z, double dryness) {
        return plant(seed, x, z, dryness, 0);
    }

    /** What grows on the turf at a spot of dry land with this dryness number, {@code into} blocks inside the deadwood flats (0 or less: outside). */
    public static Plant plant(long seed, int x, int z, double dryness, double into) {
        double t = DryGround.fade(seed, x, z, into);
        double trail = fromTrail(seed, x, z);
        if (trail < 0) {
            return Plant.NONE;
        }
        // 0: thin, open land; 1: a sea of grass
        double sea = smooth((0.6 * turned(seed, x, z, 120, 407, 0.9) + 0.4 * turned(seed, x, z, 47, 408, 0.2) - 0.24) / 0.34)
                * (1 - 0.45 * DryGround.thorn(seed, x, z));
        double patch = 0.55 * turned(seed, x, z, 24, 409, 0.7) + 0.30 * turned(seed, x, z, 10, 410, 1.9) + 0.15 * DryGround.noise(seed, x, z, 3, 411);
        double edge = 0.50 - 0.23 * sea + 0.20 * (1 - full(dryness)) + 0.36 * t;
        double in = (patch - edge) / 0.05; // over 1: inside a patch; under -1.2: open ground
        double filled = in > 1 ? 0.95 : in > -1.2 ? 0.10 + 0.36 * (in + 1.2) : 0.025;
        if (DryGround.hash(seed, x, z, 55) >= filled) {
            return Plant.NONE;
        }
        if (t > 0.48 && DryGround.hash(seed, x, z, 509) < t - 0.35) {
            return Plant.CLIPPED;
        }
        return t < 0.28 && patch > edge + 0.14 && trail > 2 && turned(seed, x, z, 9, 412, 0.4) > 0.60 && DryGround.hash(seed, x, z, 89) < 0.6
                ? Plant.TALL : Plant.SHORT;
    }

    /**
     * What grows at a spot of the red thornveld ({@code into} blocks inside it; {@code turf}: on turf, else on its bare earth):
     * nothing on a trail; pink rose plume grass in stretches along the trails' rims, as it springs up along dirt roads and
     * wherever soil was torn open; gold grass only on the turf, the plain's fields giving way to pockets of it, tall only in the
     * heart of a pocket.
     */
    public static Plant thornveld(long seed, int x, int z, double dryness, double into, boolean turf) {
        double t = DryGround.fade(seed, x, z, into);
        if (t <= 0) {
            return turf ? plant(seed, x, z, dryness) : Plant.NONE;
        }
        double trail = fromTrail(seed, x, z, t);
        if (trail < 0) {
            return Plant.NONE;
        }
        if (trail < PLUMES.length) {
            double stretch = smooth((0.7 * turned(seed, x, z, 26, 416, 0.6) + 0.3 * turned(seed, x, z, 8, 417, 1.7) - 0.50) / 0.09);
            if (DryGround.hash(seed, x, z, 418) < t * stretch * PLUMES[(int) trail]) {
                return trail >= 1 && stretch > 0.8 && DryGround.hash(seed, x, z, 419) < 0.3 ? Plant.TALL_PLUME : Plant.PLUME;
            }
        }
        if (!turf) {
            return Plant.NONE;
        }
        // each block of turf asks the plain's fields or the pockets' own rule, more of them the latter the deeper in
        if (DryGround.hash(seed, x, z, 420) >= t) {
            return plant(seed, x, z, dryness);
        }
        return DryGround.hash(seed, x, z, 421) >= POCKET ? Plant.NONE
                : trail > 3 && DryGround.deepTurf(seed, x, z) && DryGround.hash(seed, x, z, 89) < 0.5 ? Plant.TALL : Plant.SHORT;
    }

    /**
     * What grows on a rocky steppe's silver turf at a spot (the page's rule, the user's approved look): wine-red grass in patches,
     * silver grass everywhere else, thicker here and thinner there, most of it tall. None of the plain's gold grass.
     */
    public static Plant steppe(long seed, int x, int z, double dryness, double into) {
        double sx = x + Math.floorMod(seed, 4099), sz = z + Math.floorMod(seed >> 13, 4099), dice = DryGround.hash(seed, x, z, 425);
        if (Highland.fbm(sx * 0.11, sz * 0.11, 411) > 0.66) {
            return dice < 0.62 ? Plant.WINE : Plant.NONE;
        }
        return dice >= 0.30 + 0.5 * Highland.noise(sx * 0.07, sz * 0.07, 421) ? Plant.NONE : DryGround.hash(seed, x, z, 426) < 0.62 ? Plant.SILVER_TALL : Plant.SILVER_SHORT;
    }

    /** How far through its year the plume grass at a spot is: 0 wine red, 1 dusty pink, 2 silver; in patches, most of it fresh (the rains, till there are seasons). */
    public static int plumeStage(long seed, int x, int z) {
        double n = 0.75 * turned(seed, x, z, 15, 422, 1.0) + 0.25 * DryGround.hash(seed, x, z, 423);
        return n < 0.56 ? 0 : n < 0.72 ? 1 : 2;
    }

    /** How dry the plant at a spot is: 0 green, 1 drying, 2 dry (gold, nearly all of it). */
    public static int dried(long seed, int x, int z, boolean shade) {
        double wet = wet(seed, x, z, shade);
        return wet > GREEN ? 0 : wet > DRYING || DryGround.hash(seed, x, z, 90) < 0.03 ? 1 : 2;
    }

    /**
     * Whether the tuft at a spot of the gold grass plains is one of their lasting green ones (the user, 2026-12-19: "add more
     * green grass to the golden fields, just not a bright green ... I need impalas to be there"): grass that stays a soft
     * olive green for good ({@code DryGrassBlock.Growth.LUSH}), so the plains' grazers always find fresh grass. The green
     * tufts of {@link #dried} dry to gold in about three game days and never come back, so the plains held no lasting food.
     * In soft-edged patches where the same slow noise runs wettest (so the old green patches are their hearts), thinning
     * out tuft by tuft over their rims, and more of them in a tree's shade. About a fifth of the plains' grass (my pick;
     * {@code GrassFieldsTest} counts it).
     */
    public static boolean lasting(long seed, int x, int z, boolean shade) {
        return DryGround.hash(seed, x, z, 92) < smooth((wet(seed, x, z, shade) - LASTING) / LASTING_RIM);
    }

    /** How wet a spot of the fields is, 0 to about 1, a tree's shade wetter: what the green patches are cut from. */
    private static double wet(long seed, int x, int z, boolean shade) {
        return 0.7 * turned(seed, x, z, 17, 413, 1.3) + 0.3 * DryGround.noise(seed, x, z, 4, 414) + (shade ? SHADE : 0);
    }

    private static double turned(long seed, double x, double z, double scale, int salt, double angle) {
        return DryGround.turned(seed, x, z, scale, salt, angle);
    }

    private static double smooth(double t) {
        return DryGround.smooth(t);
    }
}
