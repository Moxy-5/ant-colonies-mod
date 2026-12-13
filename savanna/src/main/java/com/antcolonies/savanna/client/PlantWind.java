package com.antcolonies.savanna.client;

/**
 * A wind near the ground that bends the plants it blows over ({@link LilySway}), as one player's computer knows it. Today that is a dust devil's
 * ({@code client/dust/DustDevil}); the land's own gusts ({@code worldgen/DrylandsWind}) can be one more.
 */
public interface PlantWind {
    /** Its middle, on the ground. */
    double windX();

    double windY();

    double windZ();

    /** How far from its middle it bends plants now (blocks); 0 when it has none left. */
    double bendsWithin();

    /** How it bends a plant standing at x, z: the way and how hard, toward x and toward z, 1 a full gust. */
    double[] bend(double x, double z);

    /** Asked every tick for each tuft of dry grass it bends, {@code y} near its tip: it may tear a straw loose there. */
    void mayTear(double x, double y, double z);
}
