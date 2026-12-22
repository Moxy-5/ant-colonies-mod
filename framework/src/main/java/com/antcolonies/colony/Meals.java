package com.antcolonies.colony;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import org.jetbrains.annotations.Nullable;

import com.antcolonies.species.SpeciesProfile;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;

/**
 * The meals of the colony's members that are numbers (the brain, part 2, step 2b). The user's decision (2026-10-14):
 * they eat whether a player is near or not, by the same rules as the real ones. Kept as counts by when they last ate (to
 * the minute), next to their ages in {@link Population} (a number's age and its hunger are kept apart: two lists, not
 * one per insect). Once a second, the ones whose meal is due eat, the hungriest first, as long as there is food:
 * workers by their diet ({@link WorkerFood}: a seed from the store, eaten raw like the real ants; for termites the young
 * share a fungus nodule, the older ones old comb), soldiers a piece of the nurses' food (a fungus nodule). Which worker
 * numbers are young is not kept per meal: their share of the meals is the young share of the worker numbers. A worker
 * number gone the profile's starve time without a meal dies and leaves its body; so does a soldier (review R5-69: a
 * soldier cannot feed itself, the workers bring its food, so it starves by the workers' starve time when nobody brings
 * it; before, it only got slow, and a colony of soldiers alone lived on for ever).
 *
 * <p>Species-neutral: any caste with a meal in its profile (the workers when {@code worker.eats}, the soldiers).
 */
class Meals {
    private final Colony colony;
    /** Caste -> (the minute they last ate -> how many). Saved. */
    private final Map<String, TreeMap<Long, Integer>> lastAte = new LinkedHashMap<>();
    /** The young workers' share of the meals not given out yet (a fraction carried over). Not saved. */
    private double youngMeals;

    /** What one caste eats: how often, how long until it starves (0: never), and whether by the workers' diet or the nurses' food. */
    record Diet(long interval, long starveAfter, boolean workers) {
    }

    Meals(Colony colony) {
        this.colony = colony;
    }

    /** What this caste eats, or null if it does not eat (workers whose profile says {@code eats: false}). */
    @Nullable
    Diet dietOf(String caste) {
        if (Caste.WORKER.equals(Population.casteOf(caste))) {
            var worker = colony.profile().worker();
            return worker.eats() && worker.mealIntervalTicks() > 0 ? new Diet(worker.mealIntervalTicks(), worker.starveAfterTicks(), true) : null;
        }
        ColonyHooks.Castes castes = colony.isOwnCaste(caste) ? colony.hooks().first(ColonyHooks.CASTES) : null;
        int interval = castes == null ? 0 : castes.mealIntervalTicks(caste);
        var worker = colony.profile().worker();
        return interval > 0 ? new Diet(interval, worker.eats() ? worker.starveAfterTicks() : 0, false) : null; // (R5-69: the workers' starve time)
    }

    private static long minute(long time) {
        return Math.floorDiv(time, Population.AGE_STEP) * Population.AGE_STEP;
    }

    /** One more number of this caste, which last ate at {@code ateAt} ({@link Colony#NOT_SET}: now). */
    void add(String caste, long ateAt, long now) {
        if (dietOf(caste) == null) {
            return;
        }
        lastAte.computeIfAbsent(caste, c -> new TreeMap<>()).merge(minute(ateAt == Colony.NOT_SET ? now : ateAt), 1, Integer::sum);
    }

    /**
     * One number of this caste comes out as a real mob: when it last ate (picked at random, more likely where there are
     * more), or {@code now} if none is known.
     */
    long take(String caste, RandomSource random, long now) {
        TreeMap<Long, Integer> times = lastAte.get(caste);
        if (times == null || times.isEmpty()) {
            return now;
        }
        long minute = pick(times, random);
        remove(times, minute, 1);
        return minute + random.nextInt((int) Population.AGE_STEP);
    }

    private static long pick(TreeMap<Long, Integer> times, RandomSource random) {
        int total = times.values().stream().mapToInt(Integer::intValue).sum();
        int pick = random.nextInt(Math.max(1, total));
        for (Map.Entry<Long, Integer> entry : times.entrySet()) {
            pick -= entry.getValue();
            if (pick < 0) {
                return entry.getKey();
            }
        }
        return times.firstKey();
    }

    private static void remove(TreeMap<Long, Integer> times, long minute, int count) {
        int left = times.getOrDefault(minute, 0) - count;
        if (left > 0) {
            times.put(minute, left);
        } else {
            times.remove(minute);
        }
    }

    void trimTo(String group, int remaining) {
        var times = lastAte.get(group);
        for (int extra = total(times) - remaining; extra > 0; extra--) {
            remove(times, pick(times, colony.random()), 1);
        }
    }

    private static int total(@Nullable TreeMap<Long, Integer> times) {
        return times == null ? 0 : times.values().stream().mapToInt(Integer::intValue).sum();
    }

    /**
     * The meal lists follow the headcount inside: numbers that joined without a known meal (hatched into the numbers,
     * the population command, a colony new land put in) ate some time in the last meal's length, spread evenly over it
     * as {@code Population.growOld} spreads deaths (one alone: just now); ones that left without saying so (old age) are
     * taken at random. (Before, a whole colony put in at once shared one meal minute and ate a block's worth of comb in
     * one tick once a day, or starved to the last one in one second; review R1-37.)
     */
    void keepUp(ServerLevel level, Population population) {
        long now = level.getGameTime();
        lastAte.keySet().removeIf(caste -> dietOf(caste) == null);
        for (String caste : population.groupsInside()) {
            if (dietOf(caste) == null) {
                continue;
            }
            TreeMap<Long, Integer> times = lastAte.computeIfAbsent(caste, c -> new TreeMap<>());
            int have = total(times);
            int want = population.groupSize(caste);
            int joined = want - have;
            long interval = dietOf(caste).interval();
            for (int i = 0; i < joined; i++) {
                times.merge(minute(now - interval * i / joined), 1, Integer::sum);
            }
            if (have > want) trimTo(caste, want);
        }
        lastAte.forEach((caste, times) -> {
            if (population.groupSize(caste) == 0) {
                times.clear();
            }
        });
    }

    /**
     * Once a second, here or away: the numbers whose meal is due eat, the hungriest first, while there is food; worker
     * numbers that have gone their starve time without food die ({@link Population#starved}). With the colony's hunger
     * off (the game tests; termites before their first comb), the time is not counted: every meal clock moves on with
     * the game's, so each number is as near its next meal after as it was before.
     */
    void tick(ServerLevel level, Population population) {
        keepUp(level, population);
        long now = level.getGameTime();
        double youngShare = youngShare(population, now);
        for (Map.Entry<String, TreeMap<Long, Integer>> entry : lastAte.entrySet()) {
            String caste = entry.getKey();
            TreeMap<Long, Integer> times = entry.getValue();
            Diet diet = dietOf(caste);
            if (diet == null || times.isEmpty()) {
                continue;
            }
            if (!colony.isHungerOn() || diet.workers() && !colony.workerFood().hungerRuns()) {
                if (minute(now) != minute(now - 20)) { // (a new minute of the list began this second: all one minute on)
                    TreeMap<Long, Integer> later = new TreeMap<>();
                    times.forEach((minute, count) -> later.merge(Math.min(minute(now), minute + Population.AGE_STEP), count, Integer::sum));
                    times.clear();
                    times.putAll(later);
                }
                continue;
            }
            int fed = 0;
            boolean food = true;
            for (long minute : new ArrayList<>(times.keySet())) {
                if (now - minute < diet.interval()) {
                    break; // the rest ate later
                }
                int count = times.get(minute);
                int ate = 0;
                while (food && ate < count) {
                    food = diet.workers() ? colony.workerFood().eatForNumbers(level, nextWorkerFood(youngShare))
                            : colony.life().takeNurseFood(level);
                    if (food) {
                        ate++;
                    }
                }
                remove(times, minute, ate);
                fed += ate;
                if (!food) {
                    break;
                }
            }
            if (fed > 0) {
                times.merge(minute(now), fed, Integer::sum);
                colony.away().note(level, AwayReport.What.MEALS, fed);
            }
            if (diet.starveAfter() > 0 && colony.workerFood().hungerRuns()) { // (fed by the workers: starves only once theirs runs)
                int starved = 0;
                for (long minute : new ArrayList<>(times.keySet())) {
                    if (now - minute < diet.starveAfter()) {
                        break;
                    }
                    starved += times.remove(minute);
                }
                if (starved > 0) {
                    population.starved(level, caste, starved);
                }
            }
        }
    }

    /** The share of the worker numbers that are young (of nurse age), who eat the young workers' food. */
    private static double youngShare(Population population, long now) {
        int[] ages = population.insideByAge(now);
        int all = 0;
        for (int count : ages) {
            all += count;
        }
        return all == 0 ? 0 : (double) ages[ColonyRole.NURSE.ordinal()] / all;
    }

    /** What the next worker number to eat usually eats: the young ones get their share of the meals. */
    private SpeciesProfile.MealFood nextWorkerFood(double youngShare) {
        var diet = colony.profile().worker().diet();
        youngMeals += youngShare;
        if (youngMeals >= 1) {
            youngMeals--;
            return diet.young();
        }
        return diet.older();
    }

    /** How many numbers of all castes have gone longer than a meal without one (for the colony list). */
    int hungry(long now) {
        int hungry = 0;
        for (Map.Entry<String, TreeMap<Long, Integer>> entry : lastAte.entrySet()) {
            Diet diet = dietOf(entry.getKey());
            if (diet == null) {
                continue;
            }
            for (Map.Entry<Long, Integer> group : entry.getValue().entrySet()) {
                if (now - group.getKey() >= diet.interval()) {
                    hungry += group.getValue();
                }
            }
        }
        return hungry;
    }

    /** Tests only: every number of this caste last ate at this game time. */
    void setLastAteForTests(String caste, long time) {
        TreeMap<Long, Integer> times = lastAte.get(caste);
        if (times != null) {
            int all = total(times);
            times.clear();
            times.put(minute(time), all);
        }
    }

    void save(CompoundTag tag) {
        ListTag list = new ListTag();
        lastAte.forEach((caste, times) -> times.forEach((minute, count) -> {
            CompoundTag entry = new CompoundTag();
            entry.putString("caste", caste);
            entry.putLong("ateAt", minute);
            entry.putInt("count", count);
            list.add(entry);
        }));
        tag.put("mealsInside", list);
    }

    void load(CompoundTag tag) {
        lastAte.clear();
        ListTag list = tag.getList("mealsInside", Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size(); i++) {
            CompoundTag entry = list.getCompound(i);
            lastAte.computeIfAbsent(entry.getString("caste"), c -> new TreeMap<>()).merge(entry.getLong("ateAt"), entry.getInt("count"), Integer::sum);
        }
    }
}
