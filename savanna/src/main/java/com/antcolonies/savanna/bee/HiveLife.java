package com.antcolonies.savanna.bee;

import com.antcolonies.savanna.block.hive.HiveStage;
import com.antcolonies.savanna.block.hive.HiveWall;

/**
 * A hive's life as sums (the bees' plan {@code docs/plans/honey-bees-game.md}, stage 2): bees, honey and comb worked on
 * from the flowers within reach, the same sums for a few seconds in sight and for days caught up after time away. Fun
 * first, inspired by the real bee (Apis mellifera scutellata: small colonies quick to grow, a few kg of honey), every
 * number my pick, fixed against the woodland's flowers (the woodland plan's counts: about 31 flowers and 7 bushes in
 * flower within 48 blocks of a woodland hive, 52 points; the open savanna about 12).
 *
 * <p>A day: the foragers bring in honey, as much as the flowers give or the bees can carry, whichever is less; the bees
 * and their brood eat. What is over goes into the comb's store and raises more bees, as fast as the spare share of the
 * income allows, until the comb is full of bees; then, with a reserve of honey, they build the next stage's comb. Short
 * of food they eat their store; with none left the bees die off as fast as they are short. Below {@link #GONE} bees
 * the hive has died out (its leaving as a swarm comes with the plan's stage 6). The hours and the rain do not enter the
 * sums (they matter to the bees seen flying, stage 3): a day's income is spread over the whole day.
 *
 * <p>Measured by {@code HiveLifeTest}: woodland, a new swarm to a mature hive in about 10 days, its store full a week
 * later; the open savanna, it grows to stage 3 and holds there; no flowers, a mature hive lives on its store about 12
 * days and is gone in about 20, a new swarm in about 10. Lived an hour a step or a few seconds a step, the same.
 */
public final class HiveLife {
    /** Honey a day each flower point within reach gives (kg). */
    public static final double NECTAR = 0.06;
    /** Honey a day one bee can bring in at most (kg): a mature hive 3.6, a new swarm 1.2. */
    public static final double FORAGE = 0.0003;
    /** Honey a day one bee and its share of the brood eat (kg): a mature hive 1.2. */
    public static final double EAT = 0.0001;
    /** How fast the bees grow when all their income is spare (a share a day). */
    public static final double GROW = 0.3;
    /** How fast they die with no honey and no income (a share a day). */
    public static final double STARVE = 0.2;
    /** Days to build a stage's comb, and the honey a day building it costs (kg). */
    public static final double COMB_DAYS = 1.5, WAX = 0.4;
    /** The bees each stage's comb holds (0, a cluster with no comb, to 6, mature). */
    static final double[] ROOM = {4000, 4500, 6000, 7500, 9000, 10500, 12000};
    /** The honey each stage's comb stores (kg). */
    static final double[] STORE = {1, 2.5, 5, 7.5, 10, 12.5, 15};
    /** The most comb a hive builds (stage 6; stage 7's queen cups come with swarming, the plan's stage 6). */
    public static final int MATURE = 6;
    /** Fewer bees than this and the hive has died out. */
    public static final double GONE = 800;
    /** The wall thins when the bees fall below this share of what the comb holds, and fills again above {@link #FULL}. */
    static final double THIN = 0.5, FULL = 0.6;
    /** The bees must fill this share of the comb, and the store hold this share, before the next comb is built. */
    static final double CROWDED = 0.85, RESERVE = 0.3;
    /** The longest step of the sums (a game hour). */
    static final double STEP = 1.0 / 24;

    private HiveLife() {
    }

    /** The bees this hive's comb holds. */
    public static double room(Hive h) {
        return ROOM[h.comb];
    }

    /** The honey this hive's comb stores (kg). */
    public static double store(Hive h) {
        return STORE[h.comb];
    }

    /** The numbers of a hive put down at a stage of comb: its comb nine tenths full of bees, its store half full. */
    public static void startAt(Hive h, int comb) {
        h.comb = Math.max(0, Math.min(MATURE, comb));
        h.bees = ROOM[h.comb] * 0.9;
        h.honey = STORE[h.comb] * 0.5;
        h.building = 0;
    }

    /** The comb of a hive block's stage (stage 7 and a raided hive are mature comb). */
    public static int combOf(HiveStage stage) {
        return switch (stage) {
            case STAGE_0 -> 0;
            case STAGE_1 -> 1;
            case STAGE_2 -> 2;
            case STAGE_3 -> 3;
            case STAGE_4 -> 4;
            case STAGE_5 -> 5;
            default -> MATURE;
        };
    }

    /** The block's stage for this much comb: a hanging hive has a stage for each, a hollow for 1, 3, 5 and 6. */
    public static HiveStage stageFor(int comb, boolean hollow) {
        if (hollow) {
            return comb <= 2 ? HiveStage.STAGE_1 : comb <= 4 ? HiveStage.STAGE_3 : comb == 5 ? HiveStage.STAGE_5 : HiveStage.STAGE_6;
        }
        return HiveStage.values()[Math.max(0, Math.min(MATURE, comb))];
    }

    /** The wall of bees it should show, from how full of bees its comb is (thinning and filling a little apart). */
    public static HiveWall wallFor(Hive h, HiveWall now) {
        double full = h.bees / room(h);
        if (now == HiveWall.THINNED) {
            return full >= FULL ? HiveWall.FULL : HiveWall.THINNED;
        }
        return full < THIN ? HiveWall.THINNED : HiveWall.FULL;
    }

    public static boolean diedOut(Hive h) {
        return h.bees < GONE;
    }

    /** Honey a day brought in and eaten, at these flower points (kg). */
    public static double income(Hive h, int flowers) {
        return Math.min(flowers * NECTAR, h.bees * FORAGE);
    }

    public static double upkeep(Hive h) {
        return h.bees * EAT;
    }

    /**
     * Lives {@code days} days on {@code flowers} points, its comb no higher than {@code combCap} (a hanging comb with no
     * room under it stops at stage 2), a game hour a step at most. Stops when it has died out.
     */
    public static void live(Hive h, double days, int flowers, int combCap) {
        double left = days;
        while (left > 1.0E-9 && !diedOut(h)) {
            double dt = Math.min(STEP, left);
            step(h, dt, Math.max(0, flowers), Math.min(MATURE, combCap));
            left -= dt;
        }
    }

    private static void step(Hive h, double dt, int flowers, int combCap) {
        double income = income(h, flowers), upkeep = upkeep(h), spare = income - upkeep;
        if (spare > 0) {
            h.honey = Math.min(store(h), h.honey + spare * dt);
            if (h.bees < room(h)) {
                h.bees = Math.min(room(h), h.bees + GROW * h.bees * (spare / income) * dt);
            }
        } else {
            h.honey += spare * dt;
            if (h.honey <= 0) {
                h.honey = 0;
                h.bees -= STARVE * h.bees * (-spare / upkeep) * dt;
            }
        }
        if (h.comb < combCap && h.bees >= CROWDED * room(h) && h.honey >= RESERVE * store(h)) {
            h.building += dt / COMB_DAYS;
            h.honey = Math.max(0, h.honey - WAX * dt);
            if (h.building >= 1) {
                h.comb++;
                h.building = 0;
            }
        }
    }

    /** What it is doing, for {@code /antcolonies hive info}. */
    public static String doing(Hive h) {
        if (h.flowers < 0) {
            return "looking round its land for flowers";
        }
        double spare = income(h, h.flowers) - upkeep(h);
        if (spare <= 0) {
            return h.honey > 0 ? "short of flowers, eating its store" : "starving";
        }
        if (h.building > 0) {
            return "building comb";
        }
        return h.bees < room(h) - 1 ? "growing" : h.honey < store(h) - 0.01 ? "filling its store" : "full";
    }
}
