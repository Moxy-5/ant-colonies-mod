package com.antcolonies.savanna.bee;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import org.junit.jupiter.api.Test;

import com.antcolonies.season.Seasons.Season;

import net.minecraft.core.BlockPos;

/**
 * The stage 6 soak of the numbers (the bees' plan, "Stage 6 in parts", F): a few wild hives on a woodland map lived 400
 * game days by the hive book's own sums ({@link HiveLife}) and home rules ({@link HiveHomes}' numbers: homes 40 to 120
 * blocks off, 100 from every living hive, old empty combs first): the numbers hold, swarms find homes, and the hives
 * never grow without end (the spacing caps them near one in every 100 blocks).
 *
 * <p>The map: 640 by 640 blocks, woodland (52 flower points a hive) on its west half, open savanna (12) on its east
 * half; free limbs in tree crowns on a 10-block grid with a little jitter (a woodland's crowns), none in the savanna.
 * Each day every hive lives a day; a swarm due finds its home now (as unseen land does); a leaving leaves its comb empty.
 */
class HiveSwarmSoakTest {
    static final int SIZE = 640, DAYS = 400;

    record Place(BlockPos pos, boolean woodland) {
    }

    @Test
    void hivesSpreadThroughTheWoodlandAndThenHold() {
        Random random = new Random(6);
        List<Place> limbs = new ArrayList<>();
        for (int x = 5; x < SIZE / 2; x += 10) {
            for (int z = 5; z < SIZE; z += 10) {
                limbs.add(new Place(new BlockPos(x + random.nextInt(5) - 2, 70, z + random.nextInt(5) - 2), true));
            }
        }
        List<Hive> hives = new ArrayList<>();
        List<Integer> flowers = new ArrayList<>();
        List<BlockPos> empty = new ArrayList<>();
        // three wild hives as new land lays them (stage 7's spacing, 150 to 200 apart) and one in the savanna
        for (int[] at : new int[][] {{80, 120}, {240, 300}, {100, 480}, {450, 300}}) {
            Hive h = new Hive(new BlockPos(at[0], 70, at[1]));
            HiveLife.startAt(h, HiveLife.MATURE);
            h.time = 0;
            h.settledAt = -random.nextInt(12) * 24000L;
            hives.add(h);
            flowers.add(at[0] < SIZE / 2 ? 52 : 12);
        }
        int swarms = 0, homed = 0, lost = 0, left = 0, most = 0;
        List<Integer> counts = new ArrayList<>();
        for (int day = 0; day < DAYS; day++) {
            for (int i = 0; i < hives.size(); i++) {
                Hive h = hives.get(i);
                int f = flowers.get(i);
                double rest = 1;
                for (int guard = 0; guard < 4 && rest > 0; guard++) {
                    rest = HiveLife.live(h, rest, f, HiveLife.MATURE, Season.RAINS);
                    if (rest <= 0) {
                        break;
                    }
                    HiveLife.Due due = HiveLife.due(h, f, Season.RAINS);
                    double colony, honey;
                    if (due == HiveLife.Due.SWARM) {
                        swarms++;
                        colony = h.bees * HiveLife.SWARM_SHARE;
                        honey = h.honey * HiveLife.SWARM_HONEY;
                        HiveLife.swarmed(h);
                    } else {
                        left++;
                        colony = h.bees;
                        honey = h.honey;
                        empty.add(h.pos);
                        hives.remove(i);
                        flowers.remove(i);
                        i--;
                    }
                    BlockPos from = h.pos;
                    BlockPos home = home(from, hives, empty, limbs, random);
                    if (home == null) {
                        lost++;
                    } else {
                        homed++;
                        empty.remove(home);
                        Hive n = new Hive(home);
                        HiveLife.startAt(n, 0);
                        n.bees = colony;
                        n.honey = Math.min(honey, HiveLife.store(n));
                        n.time = h.time;
                        n.settledAt = h.time;
                        hives.add(n);
                        flowers.add(home.getX() < SIZE / 2 ? 52 : 12);
                    }
                    if (due != HiveLife.Due.SWARM) {
                        break;
                    }
                }
            }
            hives.removeIf(HiveLife::diedOut);
            // (a died-out hive's flower count is dropped with it: rebuild the list from the places)
            flowers.clear();
            for (Hive h : hives) {
                flowers.add(h.pos.getX() < SIZE / 2 ? 52 : 12);
            }
            for (Hive h : hives) {
                assertTrue(h.honey >= 0 && h.honey <= HiveLife.store(h) + 1e-6 && h.bees >= 0 && h.bees <= HiveLife.ROOM[HiveLife.MATURE] + 1e-3,
                        "numbers in bounds on day " + day + ": " + h.bees + " bees, " + h.honey + " kg");
            }
            for (int a = 0; a < hives.size(); a++) {
                for (int b = a + 1; b < hives.size(); b++) {
                    assertTrue(HiveHomes.across(hives.get(a).pos, hives.get(b).pos) >= HiveHomes.SPACING || a < 4 && b < 4,
                            "two hives closer than the spacing on day " + day);
                }
            }
            counts.add(hives.size());
            most = Math.max(most, hives.size());
        }
        // the woodland half holds about one hive in every 100 blocks at most: 320 by 640 blocks with disks of 50 round each
        int cap = (int) Math.ceil(SIZE / 2.0 * SIZE / (HiveHomes.SPACING * HiveHomes.SPACING * 0.866)) + 4;
        String said = "swarms " + swarms + ", homed " + homed + ", lost " + lost + ", left " + left + ", hives at the end "
                + hives.size() + " (most " + most + ", cap " + cap + "), on days 100/200/300/399: " + counts.get(100) + "/"
                + counts.get(200) + "/" + counts.get(300) + "/" + counts.get(DAYS - 1);
        System.out.println("[bee soak] " + said);
        try {
            java.nio.file.Files.writeString(java.nio.file.Path.of("build", "bee_soak.txt"), said + System.lineSeparator());
        } catch (java.io.IOException ignored) {
            // (the numbers are only for reading)
        }
        assertTrue(swarms >= 10 && homed >= 6, "the woodland hives swarm and find homes: " + said);
        assertTrue(most <= cap, "the hives never grow without end: " + said);
        assertTrue(counts.get(DAYS - 1) <= counts.get(300) + 3, "the count holds in the last hundred days: " + said);
        for (Hive h : hives) {
            assertTrue(h.pos.getX() < SIZE / 2 || h.pos.getX() == 450, "no new hive in the savanna (no limbs there)");
        }
    }

    /** {@link HiveHomes#home}'s rule on the map: the nearest old comb in reach and spaced, else a random limb in reach and spaced. */
    static BlockPos home(BlockPos from, List<Hive> hives, List<BlockPos> empty, List<Place> limbs, Random random) {
        BlockPos best = null;
        double bestD = Double.MAX_VALUE;
        for (BlockPos old : empty) {
            double d = HiveHomes.across(from, old);
            if (d >= HiveHomes.HOME_NEAR && d <= HiveHomes.HOME_FAR && d < bestD && spaced(old, hives)) {
                best = old;
                bestD = d;
            }
        }
        if (best != null) {
            return best;
        }
        for (int t = 0; t < HiveHomes.TRIES; t++) {
            double angle = random.nextDouble() * Math.PI * 2, r = HiveHomes.HOME_NEAR + random.nextDouble() * (HiveHomes.HOME_FAR - HiveHomes.HOME_NEAR);
            int x = from.getX() + (int) Math.round(Math.cos(angle) * r), z = from.getZ() + (int) Math.round(Math.sin(angle) * r);
            for (Place p : limbs) {
                if (Math.abs(p.pos().getX() - x) <= 2 && Math.abs(p.pos().getZ() - z) <= 2 && spaced(p.pos(), hives)) {
                    return p.pos();
                }
            }
        }
        return null;
    }

    static boolean spaced(BlockPos p, List<Hive> hives) {
        for (Hive h : hives) {
            if (HiveHomes.across(p, h.pos) < HiveHomes.SPACING) {
                return false;
            }
        }
        return true;
    }
}
