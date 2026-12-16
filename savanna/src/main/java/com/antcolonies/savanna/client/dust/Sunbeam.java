package com.antcolonies.savanna.client.dust;

/**
 * Volumetric cave sunbeam and moonbeam math ({@code docs/plans/rocky-steppe.md}): natural spreading light shafts for Kopje grottos, Kopje caverns,
 * and any natural cave skylight. Handles daytime warm-gold transitions, clear-night silver-blue moonbeams, smooth rain/storm attenuation, gentle
 * sun/moon tilt across the sky, natural outward cone spread below the ceiling throat, and drifting dust motes.
 *
 * <p>Pure numbers with no rendering or world dependencies, verified offline by {@code SunbeamTest}.
 */
public final class Sunbeam {
    /** Half width of a single-block skylight reference column (kept for compatibility with tests). */
    public static final double HALF = 0.49;
    /** Vertical floor clearance for legacy mote bounds. */
    public static final double FOOT = 0.15;

    /** Midday, mid-morning/afternoon golden, and low-sun amber colours. */
    public static final float[] DAY = {1.00F, 0.96F, 0.82F};
    public static final float[] GOLDEN = {1.00F, 0.85F, 0.56F};
    public static final float[] WARM = {1.00F, 0.71F, 0.40F};
    /** Clear-night silver-blue moonbeam colour and low-moon tint. */
    public static final float[] MOON = {0.64F, 0.81F, 1.00F};
    public static final float[] MOON_LOW = {0.54F, 0.70F, 0.94F};

    /** Reference midday & dusk alpha values. */
    public static final double DAY_ALPHA = 0.17, WARM_ALPHA = 0.14, MOON_ALPHA = 0.11;
    public static final double SOFT = 1.5;

    /** Maximum gentle horizontal tilt (blocks horizontal per 1 block vertical drop, ~16.7 deg). */
    public static final double MAX_TILT = 0.30;
    /** Subtle constant north/south latitude bias so midday shafts still feel slightly organic. */
    public static final double LATITUDE_TILT_Z = 0.045;

    /** Mote visual sizing and colour constants. */
    static final double MOTES_A_BLOCK = 8 / 5.35;
    static final int LEAST_MOTES = 5, MOST_MOTES = 36;
    public static final double MOTE_HALF = 0.052, MOTE_ALPHA = 0.82, SWAY = 0.35;
    public static final float[] MOTE = {1.00F, 0.94F, 0.74F};
    public static final float[] MOON_MOTE = {0.68F, 0.86F, 1.00F};
    public static final double MOTE_REACH = MOTE_HALF * Math.sqrt(2);

    /** Sun zenith angles (degrees) where daylight begins fading and fades completely. */
    static final double DAY_FADES = 42, DAY_GONE = 78;
    /** Moon zenith angles (degrees) where moonlight begins fading and fades completely. */
    static final double MOON_FADES = 38, MOON_GONE = 74;

    private Sunbeam() {
    }

    /** Sun's angle from straight overhead in degrees: negative in the morning (east), 0 at noon, positive in the afternoon (west). */
    public static double sun(long dayTime) {
        double d = frac(dayTime / 24000.0 - 0.25), e = 0.5 - Math.cos(d * Math.PI) / 2.0, a = (d * 2.0 + e) / 3.0 * 360;
        return a > 180 ? a - 360 : a;
    }

    /** Moon's angle from straight overhead in degrees (opposite the sun: 0 at midnight). */
    public static double moon(long dayTime) {
        return sun(dayTime + 12000L);
    }

    /** Daytime sunbeam strength, 0 to 1: full while sun is high, softly lingering into early morning and late afternoon, 0 at night. */
    public static double strength(long dayTime) {
        return 1 - smooth(DAY_FADES, DAY_GONE, Math.abs(sun(dayTime)));
    }

    /** Nighttime moonbeam strength, 0 to 1: peaks near midnight, softly modulated by moon phase ({@code moonBrightness} 0..1). */
    public static double moonStrength(long dayTime, float moonBrightness) {
        double sky = 1 - smooth(MOON_FADES, MOON_GONE, Math.abs(moon(dayTime)));
        double phase = 0.55 + 0.45 * Math.max(0.0, Math.min(1.0, moonBrightness));
        return sky * phase;
    }

    /** Smooth weather clarity multiplier, 0 to 1: rain and storms gradually dim cave shafts instead of snapping off. */
    public static double weatherClear(double rainLevel, double thunderLevel) {
        return (1 - smooth(0.0, 0.65, rainLevel)) * (1 - 0.55 * smooth(0.0, 0.5, thunderLevel));
    }

    /** True when the active cave beam is moonlight rather than sunlight. */
    public static boolean isMoon(long dayTime, float moonBrightness) {
        return moonStrength(dayTime, moonBrightness) > strength(dayTime);
    }

    /** Overall active shaft strength (day sunbeam or night moonbeam) with smooth weather attenuation. */
    public static double activeStrength(long dayTime, float moonBrightness, double rainLevel, double thunderLevel) {
        return Math.max(strength(dayTime), moonStrength(dayTime, moonBrightness)) * weatherClear(rainLevel, thunderLevel);
    }

    /** Daytime colour warmth, 0 (crisp midday gold) to 1 (rich low-sun amber). */
    public static double warmth(long dayTime) {
        return smooth(18, 64, Math.abs(sun(dayTime)));
    }

    /** Legacy colour helper (daytime clear weather), kept for compatibility. */
    public static void colour(long dayTime, float[] rgba) {
        colour(dayTime, 1.0F, 0.0, 0.0, rgba);
    }

    /**
     * Active RGB colour and normalized base alpha into {@code rgba} (length 4) for the current time of day, moon phase, and weather.
     * Daytime transitions smoothly from crisp midday gold through honey gold to warm amber; clear nights glow cool silver-blue.
     */
    public static void colour(long dayTime, float moonBrightness, double rainLevel, double thunderLevel, float[] rgba) {
        double clear = weatherClear(rainLevel, thunderLevel);
        double dayS = strength(dayTime);
        double moonS = moonStrength(dayTime, moonBrightness);
        if (dayS >= moonS) {
            float w = (float) warmth(dayTime);
            for (int i = 0; i < 3; i++) {
                if (w < 0.5F) {
                    float k = w * 2.0F;
                    rgba[i] = DAY[i] + (GOLDEN[i] - DAY[i]) * k;
                } else {
                    float k = (w - 0.5F) * 2.0F;
                    rgba[i] = GOLDEN[i] + (WARM[i] - GOLDEN[i]) * k;
                }
            }
            double baseA = DAY_ALPHA + (WARM_ALPHA - DAY_ALPHA) * w;
            rgba[3] = (float) (baseA * SOFT * dayS * clear);
        } else {
            float low = (float) smooth(18, 60, Math.abs(moon(dayTime)));
            for (int i = 0; i < 3; i++) {
                rgba[i] = MOON[i] + (MOON_LOW[i] - MOON[i]) * low;
            }
            rgba[3] = (float) (MOON_ALPHA * SOFT * moonS * clear);
        }
    }

    /** Active dust mote RGB colour (warm golden cream by day, cool silver-blue by night) into {@code rgb}. */
    public static void moteColour(long dayTime, float moonBrightness, float[] rgb) {
        if (isMoon(dayTime, moonBrightness)) {
            rgb[0] = MOON_MOTE[0];
            rgb[1] = MOON_MOTE[1];
            rgb[2] = MOON_MOTE[2];
        } else {
            float w = (float) warmth(dayTime);
            rgb[0] = MOTE[0];
            rgb[1] = MOTE[1] - 0.12F * w;
            rgb[2] = MOTE[2] - 0.22F * w;
        }
    }

    /**
     * Gentle horizontal ray tilt (blocks X and Z per 1 block vertical drop) into {@code outXZ}.
     * In Minecraft the sun rises in East (+X) and sets in West (-X), so morning light slants softly westward (-X)
     * and afternoon light slants softly eastward (+X), smoothly bounded within {@link #MAX_TILT}.
     */
    public static void tilt(long dayTime, float moonBrightness, double[] outXZ) {
        boolean moon = isMoon(dayTime, moonBrightness);
        double deg = moon ? moon(dayTime) : sun(dayTime);
        double clampedDeg = Math.max(-72, Math.min(72, deg));
        // Positive deg (afternoon, sun in -X West) -> ray travels toward +X East
        // Negative deg (morning, sun in +X East) -> ray travels toward -X West
        double rawX = Math.tan(Math.toRadians(clampedDeg)) * 0.36;
        outXZ[0] = MAX_TILT * Math.tanh(rawX / MAX_TILT);
        outXZ[1] = LATITUDE_TILT_Z * (moon ? -0.6 : 1.0);
    }

    /**
     * Natural inner luminous core radius at {@code drop} blocks below the cave ceiling lip.
     * Hugs tight inside the rock throat ({@code drop <= 0}), then gently flares outward into the open cave chamber.
     */
    public static double coreRadius(double apertureRadius, double drop) {
        if (drop <= 0) {
            return apertureRadius * 0.90;
        }
        double ease = drop / (1.0 + drop * 0.045);
        return apertureRadius * 0.92 + Math.min(1.25, ease * 0.14);
    }

    /**
     * Natural outer atmospheric scatter halo radius at {@code drop} blocks below the cave ceiling lip.
     * Spreads softly outward to create a wide, dreamy light transition into the surrounding cave shadows.
     */
    public static double haloRadius(double apertureRadius, double drop) {
        if (drop <= 0) {
            return apertureRadius * 0.96;
        }
        double ease = drop / (1.0 + drop * 0.032);
        return apertureRadius * 1.04 + Math.min(3.10, ease * 0.36);
    }

    /** Number of dust motes for a single-column height (legacy helper). */
    public static int motes(double deep) {
        return Math.max(LEAST_MOTES, Math.min(16, (int) Math.round(deep * MOTES_A_BLOCK)));
    }

    /** Number of dust motes scaled smoothly for both aperture radius and shaft height (grotto cracks to big cavern sinkholes). */
    public static int motes(double avgRadius, double deep) {
        double scale = Math.max(1.0, Math.sqrt(Math.max(0.5, avgRadius * 2.0)));
        return Math.max(LEAST_MOTES, Math.min(MOST_MOTES, (int) Math.round(deep * MOTES_A_BLOCK * scale)));
    }

    /**
     * Legacy single-column mote motion (kept for compatibility with {@code SunbeamTest}).
     */
    public static void mote(int m, int seed, double seconds, double floor, double top, double[] out) {
        double u = frac(seconds * 0.08 + m * 0.13 + seed * 0.4), low = floor + FOOT + MOTE_REACH, high = top - MOTE_REACH;
        out[0] = Math.sin(seconds * 0.9 + m * 2.1 + seed) * SWAY;
        out[1] = Math.max(low, Math.min(high, floor + 0.4 + u * (top - floor - 0.8)));
        out[2] = Math.cos(seconds * 0.7 + m * 1.7 + seed) * SWAY;
        out[3] = Math.sin(u * Math.PI);
    }

    /**
     * Volumetric dust mote state for mote {@code m} inside a spreading shaft: returns normalized height {@code out[0]} (0=top..1=bottom),
     * angle in radians {@code out[1]}, radial fraction {@code out[2]} (0..0.85 of carved air radius), and shimmer alpha {@code out[3]} (0..1).
     */
    public static void volumeMote(int m, int seed, double seconds, double[] out) {
        double h1 = frac(Math.sin(m * 12.9898 + seed * 78.233) * 43758.5453);
        double h2 = frac(Math.sin(m * 39.346 + seed * 11.135) * 24634.6345);
        double h3 = frac(Math.sin(m * 73.156 + seed * 52.719) * 19283.7465);
        // Gentle slow lazy drift (some drift slowly up in warm air, some slowly down)
        double dir = (m & 1) == 0 ? -1.0 : 0.75;
        double speed = 0.032 + 0.028 * h1;
        double vFrac = frac(h2 + seconds * speed * dir);
        double ang = h3 * Math.PI * 2.0 + seconds * (0.16 + 0.14 * h1) * ((m & 2) == 0 ? 1 : -1)
                + 0.35 * Math.sin(seconds * 0.55 + m * 1.9);
        double rFrac = (0.14 + 0.68 * Math.sqrt(h1)) * (0.88 + 0.12 * Math.sin(seconds * 0.8 + m * 2.7));
        double env = Math.sin(vFrac * Math.PI);
        double twinkle = 0.68 + 0.32 * Math.sin(seconds * (1.8 + 1.4 * h2) + m * 3.1 + seed);
        out[0] = vFrac;
        out[1] = ang;
        out[2] = Math.min(0.84, rFrac);
        out[3] = env * twinkle;
    }

    public static double smooth(double from, double to, double v) {
        if (to == from) {
            return v >= to ? 1 : 0;
        }
        double t = Math.max(0, Math.min(1, (v - from) / (to - from)));
        return t * t * (3 - 2 * t);
    }

    private static double frac(double v) {
        return v - Math.floor(v);
    }
}
