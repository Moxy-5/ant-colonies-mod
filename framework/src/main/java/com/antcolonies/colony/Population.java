package com.antcolonies.colony;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import org.jetbrains.annotations.Nullable;

import com.antcolonies.entity.AbstractAntEntity;
import com.antcolonies.species.SpeciesProfile;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;

/**
 * The brain, part 1: most of the colony is numbers. The workers and soldiers that are not real mobs are kept here as
 * counts, by caste and by when they grew up (their age, which sets a worker's job and when it dies of old age). They are
 * inside the nest, out of sight; the headcount ({@link Colony#getCount}) is the real mobs and these together.
 *
 * <p>Once a second the colony decides how many of them should be real ({@link #targets}): while a player is near the
 * nest (the profile's {@code watch_radius}) up to {@code real_cap} real mobs (soldiers as many as have a post to guard,
 * the rest workers); with nobody near, a crew of {@code crew} workers keeps working. The user's decision (2026-10-14):
 * the crew is the whole real cap, so a loaded colony works just as before the brain whether a player is near or not
 * (soldiers keep their posts too); a smaller crew in the species file would save work on the server. Then a few
 * a second ({@code swaps_per_second}) come out of the numbers, in a room of the nest no player can see, or go back into
 * them: only one that holds nothing, is after no enemy, is out of every player's sight and is inside the nest or far from
 * every player. So nothing pops in or out in front of the player.
 *
 * <p>Inside, the numbers grow old and die (workers, at the profile's lifespan; an ant's body is laid in the refuse
 * chamber), and a young one hatches straight into them when no more real mobs are wanted and nobody can see it. They
 * eat by the same rules as the real ones, whether a player is near or not (the user's decision, part 2 step 2b; see
 * {@link Meals}), and starve without food.
 *
 * <p>Species-neutral: any caste a mob names in {@link AbstractAntEntity#nestCaste} can go into the numbers.
 */
public class Population {
    /** Ages are kept to the minute: a real mob going in is put with the others that grew up in the same minute. */
    static final long AGE_STEP = 1200;
    /** How far (blocks) from every player a real mob outside the nest must be to go into the numbers while watched. */
    private static final double FAR_FROM_PLAYERS = 24.0;
    /** How far (blocks) a player sees an insect at all (farther than this counts as out of sight). */
    public static final double SIGHT = 64.0;

    private final Colony colony;
    /** Population group -> (the minute they grew up -> how many). Saved. */
    private final Map<String, TreeMap<Long, Integer>> inside = new LinkedHashMap<>();
    /**
     * Review R3-38: the legs gone of the members inside that lost some, by caste (each its six bits and when the last
     * went). Legs are for life: an ant that lost legs keeps them lost however often it goes into the numbers and comes
     * out, near a player or with its colony away. The one coming out is one of them as often as they are among those
     * inside; never more than there are inside (the numbers die of age or hunger without names). Passing hurts (an open
     * wound, venom, a foe's jaws) keep the body real instead ({@link AbstractAntEntity#staysABody}). Saved.
     */
    private final Map<String, List<LegsGone>> legsInside = new HashMap<>();

    /** Review R3-38: one member inside with legs gone: which ({@code LostLegs}' six bits) and when the last went. */
    private record LegsGone(int lost, long at) {
    }
    /** When the numbers last ate. Saved. */
    private final Meals meals;
    /** Tests only: where players' eyes are (null: the real players). Not saved. */
    @Nullable
    private List<Vec3> viewersForTests;
    /** Tests only: whether the colony swaps real mobs and numbers (null: always, except on the game test server). */
    @Nullable
    private Boolean onForTests;
    /** Tests only: the crew while nobody is near (null: the profile's). Not saved. */
    @Nullable
    private Integer crewForTests;
    /** From the last second: how many real mobs of each caste there were and how many were wanted. Not saved. */
    private final Map<String, Integer> lastReal = new HashMap<>();
    private final Map<String, Integer> lastWanted = new HashMap<>();
    /** The stress test's real cap (null: none running). Not saved. */
    @Nullable
    private Integer stressCap;
    /** How many a second come out during a stress test. */
    private static final int STRESS_SWAPS = 10;

    Population(Colony colony) {
        this.colony = colony;
        this.meals = new Meals(colony);
    }

    private SpeciesProfile.ColonyNumbers numbers() {
        return colony.profile().colony();
    }

    /** How many real workers keep working while nobody is near. */
    private int crew() {
        if (stressCap != null) {
            return stressCap;
        }
        return crewForTests != null ? crewForTests : numbers().crew();
    }

    /** The most real mobs at once (the stress test's number while it runs). */
    private int realCap() {
        return stressCap != null ? stressCap : numbers().realCap();
    }

    /** How many come out of the numbers or go back in each second (faster during a stress test, to fill up quickly). */
    private int swapsPerSecond() {
        return stressCap != null ? Math.max(numbers().swapsPerSecond(), STRESS_SWAPS) : numbers().swapsPerSecond();
    }

    /**
     * The stress test (performance step 1, {@code /antcolonies stress}): this many real mobs at once instead of the
     * profile's cap, whether a player is near or not; null ends it. Not saved: a restart ends it too.
     */
    public void setStress(@Nullable Integer cap) {
        stressCap = cap;
    }

    @Nullable
    public Integer getStress() {
        return stressCap;
    }

    // --- the numbers --------------------------------------------------------------------------------------------

    // Stored adult forms share one worker headcount, crew target and role system.
    private static final String SECOND = "worker/second";

    public interface WorkerForms {
        boolean secondWorkerForm();
        void restoreWorkerForm(Colony colony, boolean second);
    }

    static String groupOf(AbstractAntEntity mob) {
        return mob instanceof WorkerForms worker && worker.secondWorkerForm() ? SECOND : mob.nestCaste();
    }

    static String casteOf(String group) {
        return SECOND.equals(group) ? Caste.WORKER : group;
    }

    public int secondWorkersInside() {
        return groupSize(SECOND);
    }

    /** Explicit adult cohort for experiments. No implicit ratio or change to brood development. */
    public void addSecondWorkers(long grownUpAt, int count) {
        if (colony.version() != 1 || count <= 0) throw new IllegalArgumentException("Expected trial adults");
        colony.setCount(Caste.WORKER, colony.getCount(Caste.WORKER) + count);
        putInside(SECOND, grownUpAt, count);
    }

    private String pickGroup(String caste, boolean fitOnly) {
        if (!Caste.WORKER.equals(caste) || !inside.containsKey(SECOND)) return caste;
        int second = fitOnly ? fitGroup(SECOND) : groupSize(SECOND);
        if (second == 0) return caste;
        int first = fitOnly ? fitGroup(caste) : groupSize(caste);
        return first == 0 || colony.random().nextInt(first + second) < second ? SECOND : caste;
    }

    /** How many of this caste are in the nest as numbers. */
    public int inside(String caste) {
        return groupSize(caste) + (Caste.WORKER.equals(caste) ? secondWorkersInside() : 0);
    }

    int groupSize(String caste) {
        TreeMap<Long, Integer> ages = inside.get(caste);
        return ages == null ? 0 : ages.values().stream().mapToInt(Integer::intValue).sum();
    }

    /** Storage groups with numbers in the nest (some may be empty). */
    java.util.Set<String> groupsInside() {
        return inside.keySet();
    }

    /** How many of all castes are in the nest as numbers. */
    public int insideTotal() {
        int total = 0;
        for (String caste : inside.keySet()) {
            total += groupSize(caste);
        }
        return total;
    }

    private void putInside(String caste, long grownUpAt, int count) {
        if (count <= 0) {
            return;
        }
        long minute = Math.floorDiv(grownUpAt, AGE_STEP) * AGE_STEP;
        inside.computeIfAbsent(caste, c -> new TreeMap<>()).merge(minute, count, Integer::sum);
    }

    private void takeInside(String caste, long minute, int count) {
        TreeMap<Long, Integer> ages = inside.get(caste);
        if (ages == null) {
            return;
        }
        int left = ages.getOrDefault(minute, 0) - count;
        if (left > 0) {
            ages.put(minute, left);
        } else {
            ages.remove(minute);
        }
        // Shrink injury records before a new worker can occupy a dead adult's place.
        if (colony.version() == 1 && Caste.WORKER.equals(casteOf(caste))) trimLegs(caste);
    }

    /**
     * New members that are numbers from the start: they join the headcount and are inside (a young one hatching when no
     * more real mobs are wanted, or the {@code /antcolonies population} command).
     */
    public void addNewMembers(String caste, long grownUpAt, int count) {
        colony.setCount(caste, colony.getCount(caste) + count);
        putInside(caste, grownUpAt, count);
    }

    /**
     * A real mob frozen in unloaded land is folded into the numbers (see {@link AwayLife}): it is counted already, so
     * only where it is changes, not the headcount.
     */
    public void foldIn(ServerLevel level, String caste, long grownUpAt, long lastMeal) {
        foldIn(level, caste, grownUpAt, lastMeal, 0, Long.MIN_VALUE);
    }

    /** {@link #foldIn}, with the legs it lost and when the last went (review R3-38: kept inside). */
    public void foldIn(ServerLevel level, String caste, long grownUpAt, long lastMeal, int lostLegs, long lostLegAt) {
        putInside(caste, grownUpAt, 1);
        meals.add(caste, lastMeal, level.getGameTime());
        keepLegs(caste, lostLegs, lostLegAt);
    }

    /** Review R3-38: a member going inside with legs gone is written down with them. */
    private void keepLegs(String caste, int lostLegs, long lostLegAt) {
        if (lostLegs == 0) {
            return;
        }
        List<LegsGone> hurt = legsInside.computeIfAbsent(caste, c -> new ArrayList<>());
        hurt.add(new LegsGone(lostLegs & 0x3F, lostLegAt));
        trimLegs(caste);
    }

    /** Review R3-38: never more members with legs gone than there are inside (the numbers die without names). */
    private void trimLegs(String caste) {
        List<LegsGone> hurt = legsInside.get(caste);
        if (hurt == null) {
            return;
        }
        while (hurt.size() > Math.max(0, groupSize(caste))) {
            hurt.remove(colony.random().nextInt(hurt.size()));
        }
        if (hurt.isEmpty()) {
            legsInside.remove(caste);
        }
    }

    /**
     * Review R3-38: the legs of the one of this caste coming out now: one of those written down, as often as they are
     * among those inside, else none (null). For a fight (a raid shown from the numbers), only one still fit to fight
     * comes out: never a crippled one ({@code LostLegs.CRIPPLED} or more gone), as a real one never raids again.
     */
    @Nullable
    private LegsGone takeLegs(String caste, boolean toFight) {
        trimLegs(caste);
        List<LegsGone> hurt = legsInside.get(caste);
        if (hurt == null) {
            return null;
        }
        List<LegsGone> may = toFight ? hurt.stream().filter(legs -> !crippled(legs)).toList() : hurt;
        int among = toFight ? groupSize(caste) - (hurt.size() - may.size()) : groupSize(caste);
        if (may.isEmpty() || among <= 0 || colony.random().nextInt(among) >= may.size()) {
            return null;
        }
        LegsGone legs = may.get(colony.random().nextInt(may.size()));
        hurt.remove(legs);
        if (hurt.isEmpty()) {
            legsInside.remove(caste);
        }
        return legs;
    }

    private static boolean crippled(LegsGone legs) {
        return com.antcolonies.entity.body.LostLegs.count(legs.lost()) >= com.antcolonies.entity.body.LostLegs.CRIPPLED;
    }

    /**
     * Review R3-38: how many of this caste inside are fit to fight (all but the crippled, who never raid again): a raid
     * taken from the numbers is never bigger.
     */
    public int fitInside(String caste) {
        return fitGroup(caste) + (Caste.WORKER.equals(caste) ? fitGroup(SECOND) : 0);
    }

    private int fitGroup(String caste) {
        trimLegs(caste);
        List<LegsGone> hurt = legsInside.get(caste);
        return groupSize(caste) - (hurt == null ? 0 : (int) hurt.stream().filter(Population::crippled).count());
    }

    /** Tests (review R3-38): how many of this caste inside have legs gone. */
    public int withLegsGoneInside(String caste) {
        return hurtGroup(caste) + (Caste.WORKER.equals(caste) ? hurtGroup(SECOND) : 0);
    }

    private int hurtGroup(String caste) {
        trimLegs(caste);
        List<LegsGone> hurt = legsInside.get(caste);
        return hurt == null ? 0 : hurt.size();
    }

    /** How many of this caste's numbers are of each job by age (young, middle-aged, old), for the colony list. */
    int[] insideByAge(long now) {
        int[] ages = new int[ColonyRole.values().length];
        addAges(ages, now, Caste.WORKER);
        addAges(ages, now, SECOND);
        return ages;
    }

    private void addAges(int[] ages, long now, String group) {
        TreeMap<Long, Integer> workers = inside.get(group);
        if (workers != null) {
            workers.forEach((minute, count) -> ages[colony.profile().worker().roleForAge(now - minute).ordinal()] += count);
        }
    }

    // --- once a second ------------------------------------------------------------------------------------------

    /** Once a second (from {@link Colony#tick}): the numbers grow old and eat, and real mobs and numbers are swapped. */
    void tick(ServerLevel level) {
        growOld(level);
        meals.tick(level, this);
        if (isOn(level)) {
            direct(level);
        }
    }

    /** Once a second while the colony is away (from {@link AwayLife#tickAway}): the numbers grow old and eat. */
    void tickAway(ServerLevel level) {
        growOld(level);
        meals.tick(level, this);
    }

    /** Whether this colony swaps real mobs and numbers (always in a game; the game tests turn it on where they test it). */
    public boolean isOn(Level level) {
        if (onForTests != null) {
            return onForTests;
        }
        return !(level.getServer() instanceof net.minecraft.gametest.framework.GameTestServer);
    }

    /**
     * Workers in the numbers die of old age like the real ones (the profile's {@code lifespan_ticks}, 10% more or less
     * for each): the ones of each minute die off one by one between 90% and 110% of the lifespan. A dead ant is laid in
     * the refuse chamber if there is room (its nestmates carried it there); termites eat their dead in the garden.
     */
    void growOld(ServerLevel level) {
        growOld(level, Caste.WORKER);
        if (inside.containsKey(SECOND)) growOld(level, SECOND);
    }

    private void growOld(ServerLevel level, String group) {
        TreeMap<Long, Integer> workers = inside.get(group);
        long lifespan = colony.profile().worker().lifespanTicks();
        if (workers == null || lifespan <= 0) {
            return;
        }
        long now = level.getGameTime();
        double from = lifespan * 0.9;
        double until = lifespan * 1.1;
        int died = 0;
        for (Map.Entry<Long, Integer> entry : new ArrayList<>(workers.entrySet())) {
            long age = now - entry.getKey();
            if (age < from) {
                break; // the rest grew up later
            }
            int count = entry.getValue();
            int deaths;
            if (age >= until) {
                deaths = count;
            } else {
                double expected = count * 20.0 / (until - age);
                deaths = (int) expected + (colony.random().nextDouble() < expected - (int) expected ? 1 : 0);
                deaths = Math.min(count, deaths);
            }
            if (deaths > 0) {
                takeInside(group, entry.getKey(), deaths);
                died += deaths;
            }
        }
        if (died == 0) {
            return;
        }
        colony.setCount(Caste.WORKER, colony.getCount(Caste.WORKER) - died);
        colony.away().note(level, AwayReport.What.OLD_AGE, died);
        buried(level, died);
    }

    /**
     * This many worker numbers have starved (see {@link Meals}): they die, any age, and leave their bodies. The meal
     * list has taken them off already.
     */
    void starved(ServerLevel level, String caste, int count) {
        TreeMap<Long, Integer> ages = inside.get(caste);
        int died = 0;
        while (ages != null && !ages.isEmpty() && died < count) {
            int total = ages.values().stream().mapToInt(Integer::intValue).sum();
            int pick = colony.random().nextInt(total);
            for (Map.Entry<Long, Integer> entry : ages.entrySet()) {
                pick -= entry.getValue();
                if (pick < 0) {
                    takeInside(caste, entry.getKey(), 1);
                    break;
                }
            }
            died++;
        }
        if (died == 0) {
            return;
        }
        colony.setCount(casteOf(caste), colony.getCount(casteOf(caste)) - died);
        colony.away().note(level, AwayReport.What.STARVED, died);
        com.antcolonies.ColonyFrameworkMod.LOGGER.info("[meals] colony {}: {} {} numbers starved", colony.getId(), died, caste);
        if (Caste.WORKER.equals(casteOf(caste))) {
            buried(level, died);
        }
    }

    /**
     * One worker number was lost out of sight in danger (brain step 4g, step 4): it dies, any age, and its body lies where
     * it fell (not carried home). False if there was none inside to lose.
     */
    boolean lostOutside(ServerLevel level) {
        return loseInside(level, Caste.WORKER, 1, AwayReport.What.LOST_IN_DANGER) > 0;
    }

    /**
     * How many real insects each counted member stands for (the profile's {@code colony.stands_for}, at least 1; M8 step
     * 3d, the user's "count stands for many": termites 1,000).
     */
    public int standsFor() {
        return Math.max(1, numbers().standsFor());
    }

    /**
     * M8 step 3d: whether one real insect taken by hunters costs a counted member: always where each counted member is one
     * insect, else one time in {@link #standsFor} (the rest came from the many it stands for). Dice from the colony's own.
     */
    public boolean takenCostsOne() {
        int many = standsFor();
        return many <= 1 || colony.random().nextInt(many) == 0;
    }

    /**
     * M8 step 3d, the termites' losses: hunters took {@code real} real insects of this caste out of sight (a raid's catch
     * from the termites feeding under the mud, who are numbers in their galleries). Each counted member stands for
     * {@link #standsFor} real ones, so the headcount loses {@code real / standsFor}, the odd part by chance (fair on the
     * whole: no remainder to save), never more than are inside. Returns the counted members lost.
     */
    public int loseToHunters(ServerLevel level, String caste, int real, AwayReport.What why) {
        if (real <= 0) {
            return 0;
        }
        int many = standsFor();
        int counted = real / many + (colony.random().nextInt(many) < real % many ? 1 : 0);
        return counted <= 0 ? 0 : loseInside(level, caste, counted, why);
    }

    /**
     * Up to {@code count} numbers of this caste die out of sight, any age (picked at random by how many of each age
     * there are), taken out of the headcount; the away report counts them under {@code why}. No body is owed (they fell
     * outside the nest). Returns how many died (never more than there are inside). Species-neutral: brain step 4g's
     * losses, and M8 step 3f's raids out of sight (raiders lost, and the prey colony's workers taken).
     */
    public int loseInside(ServerLevel level, String caste, int count, AwayReport.What why) {
        int lost = 0;
        while (lost < count) {
            String group = pickGroup(caste, false);
            TreeMap<Long, Integer> ages = inside.get(group);
            if (ages == null || ages.isEmpty()) break;
            int pick = colony.random().nextInt(Math.max(1, ages.values().stream().mapToInt(Integer::intValue).sum()));
            for (Map.Entry<Long, Integer> entry : ages.entrySet()) {
                pick -= entry.getValue();
                if (pick < 0) {
                    takeInside(group, entry.getKey(), 1);
                    if (colony.version() == 1 && Caste.WORKER.equals(caste)) meals.trimTo(group, groupSize(group));
                    break;
                }
            }
            lost++;
        }
        if (lost > 0) {
            colony.setCount(caste, colony.getCount(caste) - lost);
            colony.away().note(level, why, lost);
            ColonyManager.get(level).markChanged();
        }
        return lost;
    }

    /**
     * Bodies of numbers that died in the nest: laid in the refuse chamber (termites eat theirs), out of sight, now or
     * when the nest is loaded again (never touch unloaded land; see {@link NestLedger}).
     */
    private void buried(ServerLevel level, int died) {
        if (!colony.away().isHere(level)) {
            colony.ledger().addBodies(died);
        } else if (!colony.refuse().eatsOrBuries()) {
            for (int i = 0; i < died; i++) {
                BlockPos spot = colony.refuse().pickCorpseSpot(level, colony.random());
                if (spot == null || !colony.refuse().placeCorpse(level, spot)) {
                    break;
                }
            }
        }
        ColonyManager.get(level).markChanged();
    }

    /**
     * How many real mobs of each caste the colony wants now. Watched (a player near): soldiers as many as there are posts
     * for them (a few more minors at a break-in), up to a quarter of the real cap; the rest of the cap workers. Not
     * watched: the crew of workers, and soldiers only while the alarm is up (2 or more: an enemy at the foragers); a crew
     * as big as the cap is the same as watched.
     */
    Map<String, Integer> targets(ServerLevel level, boolean watched) {
        Map<String, Integer> wanted = new LinkedHashMap<>();
        int cap = realCap();
        watched = watched || crew() >= cap;
        int soldiers = 0;
        for (ColonyHooks.Castes castes : colony.hooks().all(ColonyHooks.CASTES)) {
            soldiers += castes.wantReal(level, watched, cap, wanted); // (the termite soldiers, before the workers)
        }
        wanted.put(Caste.WORKER, watched ? Math.max(0, cap - soldiers) : Math.min(crew(), cap));
        return wanted;
    }

    /** The colony's real members near the nest (out to its foraging radius and more), alive. */
    public List<AbstractAntEntity> realMembers(ServerLevel level) {
        int radius = colony.foragingRadius() + 16;
        AABB area = new AABB(colony.getCenter()).inflate(radius, 32, radius);
        return level.getEntitiesOfClass(AbstractAntEntity.class, area,
                mob -> mob.isAlive() && colony.getId().equals(mob.getColonyId()) && mob.nestCaste() != null);
    }

    /** Where the players near the nest (within the profile's {@code watch_radius}) have their eyes (none: nobody is watching). */
    List<Vec3> viewers(ServerLevel level) {
        return viewers(level, numbers().watchRadius(), false);
    }

    /**
     * Where the eyes are of every player within {@code radius} blocks of the nest (sideways). For what a player could
     * see this is the watch radius and the sight together, so one standing just outside the watch radius does not see an
     * insect pop in or out either.
     */
    private List<Vec3> viewers(ServerLevel level, int radius) {
        return viewers(level, radius, true);
    }

    /**
     * {@code seersOnly}: only the eyes things must be hidden from ({@link Watchers#hiddenFrom}: not a spectator's, who
     * sees through every block, so that nothing could ever appear near one). "Is anybody watching" counts spectators.
     */
    private List<Vec3> viewers(ServerLevel level, int radius, boolean seersOnly) {
        if (viewersForTests != null) {
            return viewersForTests;
        }
        BlockPos center = colony.getCenter();
        List<Vec3> eyes = new ArrayList<>();
        for (Vec3 eye : Watchers.pretend()) { // (a measuring run's pretend player; none in a game)
            double dx = eye.x - (center.getX() + 0.5);
            double dz = eye.z - (center.getZ() + 0.5);
            if (dx * dx + dz * dz <= (double) radius * radius && (radius == Integer.MAX_VALUE || Math.abs(eye.y - center.getY()) <= 64)) {
                eyes.add(eye);
            }
        }
        for (Player player : level.players()) {
            if (seersOnly ? !Watchers.hiddenFrom(player) : !Watchers.watches(player)) { // (spectators watch too, 2026-11-08)
                continue;
            }
            double dx = player.getX() - (center.getX() + 0.5);
            double dz = player.getZ() - (center.getZ() + 0.5);
            if (dx * dx + dz * dz <= (double) radius * radius && (radius == Integer.MAX_VALUE || Math.abs(player.getY() - center.getY()) <= 64)) {
                eyes.add(player.getEyePosition());
            }
        }
        return eyes;
    }

    /** Where the eyes are of every player who could see into the nest (the watch radius and the sight together). */
    public List<Vec3> viewersInSight(ServerLevel level) {
        return viewers(level, numbers().watchRadius() + (int) SIGHT);
    }

    /**
     * Where the eyes are of every player things must be hidden from, wherever in the world they stand: for an insect
     * far out from the nest, which a player past the nest's own watch radius may still see.
     */
    List<Vec3> seersAnywhere(ServerLevel level) {
        return viewers(level, Integer.MAX_VALUE, true);
    }

    /** Whether no player can see this point: too far, or a block is in the way. */
    public static boolean outOfSight(Level level, Vec3 point, List<Vec3> eyes) {
        for (Vec3 eye : eyes) {
            if (eye.distanceToSqr(point) > SIGHT * SIGHT) {
                continue;
            }
            HitResult hit = level.clip(new ClipContext(eye, point, ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, CollisionContext.empty()));
            if (hit.getType() != HitResult.Type.BLOCK || hit.getLocation().distanceToSqr(point) < 0.5 * 0.5) {
                return false; // nothing in the way (or only the block it stands against)
            }
        }
        return true;
    }

    /**
     * Whether no player can see the block at {@code pos} (loaded): too far, or another block is in the way. Unlike the
     * point above, a solid block (a hay bale, a log) that the look runs into is seen.
     */
    public static boolean outOfSight(Level level, BlockPos pos, List<Vec3> eyes) {
        Vec3 point = Vec3.atCenterOf(pos);
        for (Vec3 eye : eyes) {
            if (eye.distanceToSqr(point) > SIGHT * SIGHT) {
                continue;
            }
            HitResult hit = level.clip(new ClipContext(eye, point, ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, CollisionContext.empty()));
            if (hit.getType() != HitResult.Type.BLOCK || ((net.minecraft.world.phys.BlockHitResult) hit).getBlockPos().equals(pos)
                    || hit.getLocation().distanceToSqr(point) < 0.5 * 0.5) {
                return false;
            }
        }
        return true;
    }

    private void direct(ServerLevel level) {
        List<Vec3> eyes = viewers(level, numbers().watchRadius() + (int) SIGHT);
        Map<String, Integer> wanted = targets(level, !viewers(level).isEmpty());
        List<AbstractAntEntity> real = realMembers(level);
        Map<String, List<AbstractAntEntity>> byCaste = new HashMap<>();
        for (AbstractAntEntity mob : real) {
            byCaste.computeIfAbsent(mob.nestCaste(), c -> new ArrayList<>()).add(mob);
        }
        lastWanted.clear();
        lastWanted.putAll(wanted);
        lastReal.clear();
        byCaste.forEach((caste, mobs) -> lastReal.put(caste, mobs.size()));
        // Soldier targets are visited before workers. A slot is available only after
        // the previous body actually goes in. Hidden travellers still own their slots.
        int free = Integer.MAX_VALUE;
        if (colony.version() == 1) {
            free = realCap() - real.size();
            for (var away : colony.hooks().all(ColonyHooks.HIDDEN_AWAY)) {
                for (String caste : wanted.keySet()) free -= away.travelling(caste);
            }
        }
        int swaps = swapsPerSecond();
        List<BlockPos> rooms = null;
        boolean changed = false;
        for (Map.Entry<String, Integer> entry : wanted.entrySet()) {
            String caste = entry.getKey();
            List<AbstractAntEntity> mobs = byCaste.getOrDefault(caste, List.of());
            // The ones travelling unseen along the galleries are real ones too, out of the world for a while (HiddenTrips).
            int have = mobs.size();
            for (ColonyHooks.HiddenAway away : colony.hooks().all(ColonyHooks.HIDDEN_AWAY)) {
                have += away.travelling(caste);
            }
            int want = entry.getValue();
            boolean balance = colony.version() == 1 && Caste.WORKER.equals(caste) && have < want
                    && free > 0 && swaps > 0 && secondWorkersInside() > 0 && groupSize(caste) > 0;
            boolean firstActive = false, secondActive = false;
            if (balance) {
                for (var mob : mobs) {
                    if (SECOND.equals(groupOf(mob))) secondActive = true;
                    else firstActive = true;
                    if (firstActive && secondActive) break;
                }
            }
            while (have < want && free > 0 && swaps > 0 && inside(caste) > 0) {
                if (rooms == null) {
                    rooms = hiddenRoomCells(level, eyes);
                }
                if (rooms.isEmpty()) break;
                var cell = rooms.get(colony.random().nextInt(rooms.size()));
                // Fill a genuine vacancy from an absent form first. Once both are
                // represented, resume the normal weighted draw, even in this batch.
                String group = balance && firstActive != secondActive
                        ? (firstActive ? SECOND : caste) : pickGroup(caste, false);
                if (comeOut(level, group, cell, false) == null) break;
                if (SECOND.equals(group)) secondActive = true;
                else firstActive = true;
                have++;
                if (colony.version() == 1) free--;
                swaps--;
                changed = true;
            }
            if (have > want && swaps > 0) {
                for (AbstractAntEntity mob : goingIn(level, mobs, eyes)) {
                    if (have <= want || swaps <= 0) {
                        break;
                    }
                    goIn(level, mob);
                    if (colony.version() == 1) free++;
                    have--;
                    swaps--;
                    changed = true;
                }
            }
            lastReal.put(caste, have);
        }
        if (changed) {
            ColonyManager.get(level).markChanged();
        }
    }

    /**
     * The real mobs of one caste that may go into the numbers now, the best first: inside the nest before outside,
     * farthest from the players first. Each must hold nothing, be after no enemy, be out of every player's sight and,
     * outside the nest, far from every player.
     */
    private List<AbstractAntEntity> goingIn(ServerLevel level, List<AbstractAntEntity> mobs, List<Vec3> eyes) {
        List<AbstractAntEntity> may = new ArrayList<>();
        Map<AbstractAntEntity, Boolean> in = new HashMap<>();
        Map<AbstractAntEntity, Double> distance = new HashMap<>();
        for (AbstractAntEntity mob : mobs) {
            if (!mob.mayGoIntoNest() || colony.foodMap().pendingReturn(mob.getUUID(), false)
                    || colony.questions().ask(level, ColonyQuestions.MEMBER_KEPT_REAL, mob.getUUID())) {
                continue;
            }
            boolean insideNest = colony.nest().isInside(level, mob.blockPosition());
            double nearest = Double.MAX_VALUE;
            for (Vec3 eye : eyes) {
                nearest = Math.min(nearest, eye.distanceTo(mob.position()));
            }
            if (!insideNest && nearest < FAR_FROM_PLAYERS) {
                continue;
            }
            if (!outOfSight(level, mob.getEyePosition(), eyes) || !outOfSight(level, mob.position().add(0, 0.05, 0), eyes)) {
                continue;
            }
            may.add(mob);
            in.put(mob, insideNest);
            distance.put(mob, nearest);
        }
        may.sort(Comparator.comparing((AbstractAntEntity mob) -> !in.get(mob)).thenComparing(mob -> -distance.get(mob)));
        return may;
    }

    /** A real mob goes into the numbers: it is gone from the world (no death, no body) and counted inside, at its age. */
    private void goIn(ServerLevel level, AbstractAntEntity mob) {
        long grownUpAt = mob.getGrownUpAt() == AbstractAntEntity.AGE_NOT_SET ? level.getGameTime() : mob.getGrownUpAt();
        String group = groupOf(mob);
        putInside(group, grownUpAt, 1);
        meals.add(group, mob.getLastMeal(), level.getGameTime());
        keepLegs(group, mob.lostLegs(), mob.lostLegAt()); // (review R3-38)
        colony.foodMap().wentHome(mob.getUUID());
        mob.discard();
    }

    /**
     * The floor cells of the nest's rooms where one can come out unseen: dug out, a floor to stand on, out of every
     * player's sight. The shaft if no room is dug yet.
     */
    private List<BlockPos> hiddenRoomCells(ServerLevel level, List<Vec3> eyes) {
        List<BlockPos> cells = new ArrayList<>(colony.nest().getAllRoomCells(level));
        if (cells.isEmpty()) {
            BlockPos bottom = colony.nest().getShaftBottom(level);
            if (bottom != null) {
                for (BlockPos cell = bottom; cell.getY() < colony.getCenter().getY(); cell = cell.above()) {
                    cells.add(cell);
                }
            }
        }
        cells.removeIf(cell -> !Nest.isDugOut(level, cell) || !level.getBlockState(cell.below()).isFaceSturdy(level, cell.below(), Direction.UP)
                || !outOfSight(level, Vec3.atBottomCenterOf(cell).add(0, 0.2, 0), eyes));
        return cells;
    }

    /**
     * One of this caste comes out of the numbers as a real mob in this cell, called by a species' part (a termite
     * colony's soldiers coming out of the galleries at a raid's break in waves, M8 step 3S). The caller picks the cell
     * (in the colony's own galleries or rooms) and keeps the real mob wanted (or it goes back into the numbers when
     * out of sight). Null if none of the caste is inside or it could not be made.
     */
    @Nullable
    public AbstractAntEntity comeOutAt(ServerLevel level, String caste, BlockPos cell) {
        return comeOutAt(level, caste, cell, false);
    }

    /**
     * {@link #comeOutAt}; {@code toFight}: it comes out to fight (a raid shown from the numbers), so never a crippled one
     * (review R3-38). Null too if none fit is inside.
     */
    @Nullable
    public AbstractAntEntity comeOutAt(ServerLevel level, String caste, BlockPos cell, boolean toFight) {
        if (inside(caste) <= 0 || toFight && fitInside(caste) <= 0) {
            return null;
        }
        AbstractAntEntity mob = comeOut(level, pickGroup(caste, toFight), cell, toFight);
        if (mob != null) {
            ColonyManager.get(level).markChanged();
        }
        return mob;
    }

    /** Materialize one stored group member, keeping the shared caste for the entity type. */
    @Nullable
    private AbstractAntEntity comeOut(ServerLevel level, String group, BlockPos cell, boolean toFight) {
        String caste = casteOf(group);
        Long minute = pickAge(level, group);
        EntityType<? extends AbstractAntEntity> type = typeFor(caste);
        if (minute == null || type == null) {
            return null;
        }
        AbstractAntEntity mob = type.create(level);
        if (mob == null) {
            return null;
        }
        // On top of a low floor in the cell (fungus comb, a heap), never inside it (BUGS 112: stuck in the comb).
        double floorTop = NestWalls.lowFloorTop(level, cell);
        double standY = Double.isNaN(floorTop) ? cell.getY() : floorTop;
        mob.moveTo(cell.getX() + 0.5, standY, cell.getZ() + 0.5, colony.random().nextFloat() * 360.0F, 0.0F);
        // Somewhere in the minute it grew up, so the ones of the same minute are not all exactly the same age.
        mob.comeOutOfNest(colony, minute + colony.random().nextInt((int) AGE_STEP));
        if (colony.version() == 1 && mob instanceof WorkerForms worker) {
            worker.restoreWorkerForm(colony, SECOND.equals(group));
        }
        if (meals.dietOf(group) != null) {
            mob.setLastMeal(Math.min(level.getGameTime(), meals.take(group, colony.random(), level.getGameTime())));
        }
        LegsGone legs = takeLegs(group, toFight); // (review R3-38: the legs it lost stay lost)
        if (legs != null) {
            mob.comeOutWithLegsGone(legs.lost(), legs.at());
        }
        takeInside(group, minute, 1);
        level.addFreshEntity(mob);
        return mob;

    }

    /**
     * The minute the one coming out grew up: picked at random, more likely where there are more, but not one about to
     * die of old age (a real mob gets its own lifespan, which might already be over) unless only those are left.
     */
    @Nullable
    private Long pickAge(ServerLevel level, String caste) {
        TreeMap<Long, Integer> ages = inside.get(caste);
        if (ages == null || ages.isEmpty()) {
            return null;
        }
        long lifespan = Caste.WORKER.equals(casteOf(caste)) ? colony.profile().worker().lifespanTicks() : 0;
        long now = level.getGameTime();
        Map<Long, Integer> from = ages;
        if (lifespan > 0) {
            Map<Long, Integer> young = new LinkedHashMap<>();
            ages.forEach((minute, count) -> {
                if (now - minute < lifespan * 0.85) {
                    young.put(minute, count);
                }
            });
            if (!young.isEmpty()) {
                from = young;
            }
        }
        int total = from.values().stream().mapToInt(Integer::intValue).sum();
        int pick = colony.random().nextInt(total);
        for (Map.Entry<Long, Integer> entry : from.entrySet()) {
            pick -= entry.getValue();
            if (pick < 0) {
                return entry.getKey();
            }
        }
        return ages.firstKey();
    }

    /** The mob a new member of this caste of this colony's species is (the species' bodies, {@link SpeciesBodies}). */
    @Nullable
    private EntityType<? extends AbstractAntEntity> typeFor(String caste) {
        return com.antcolonies.species.SpeciesBodies.of(colony.getSpecies()).typeFor(caste, colony.random());
    }

    /**
     * Whether a young one of this caste grown up at this spot should go straight into the numbers instead of coming out
     * as a real mob: the colony has all the real mobs of this caste it wants, and no player can see the spot.
     */
    public boolean hatchesIntoNumbers(ServerLevel level, String caste, Vec3 at) {
        if (!isOn(level)) {
            return false;
        }
        return lastReal.getOrDefault(caste, 0) >= lastWanted.getOrDefault(caste, Integer.MAX_VALUE)
                && outOfSight(level, at, viewers(level, numbers().watchRadius() + (int) SIGHT));
    }

    enum MaturityPlace { BODY, NUMBERS, WAIT }

    /**
     * Opt-in hard cap at adulthood. Match the director's near-body area and hidden travellers. Do not
     * run the director (which updates posts) here, or turn a visible mature juvenile into a disappearing
     * number. It stays fed until a slot frees or maturity becomes out of sight.
     */
    MaturityPlace maturityPlace(ServerLevel level, String caste, Vec3 at, boolean strictTrialBodyCap) {
        if (!strictTrialBodyCap) {
            return hatchesIntoNumbers(level, caste, at) ? MaturityPlace.NUMBERS : MaturityPlace.BODY;
        }
        if (!isOn(level)) return MaturityPlace.BODY;
        boolean full = directedBodySlots(level) >= realCap();
        boolean rankReady = lastReal.getOrDefault(caste, 0) >= lastWanted.getOrDefault(caste, Integer.MAX_VALUE);
        if ((full || rankReady) && outOfSight(level, at, viewers(level, numbers().watchRadius() + (int) SIGHT))) {
            return MaturityPlace.NUMBERS;
        }
        return full ? MaturityPlace.WAIT : MaturityPlace.BODY;
    }

    private int directedBodySlots(ServerLevel level) {
        int occupied = realMembers(level).size();
        var hidden = colony.hooks().all(ColonyHooks.HIDDEN_AWAY);
        if (hidden.isEmpty()) return occupied;
        var castes = new java.util.HashSet<String>();
        castes.add(Caste.WORKER);
        for (var supporter : colony.hooks().all(ColonyHooks.CASTES)) castes.addAll(supporter.castes());
        for (var travellers : hidden) {
            for (String caste : castes) occupied += travellers.travelling(caste);
        }
        return occupied;
    }

    // --- the colony list ----------------------------------------------------------------------------------------

    /** For the colony list: " | real 12 (wants 50), in the nest 340 (young 80, middle 200, old 60)". */
    public String describe(ServerLevel level) {
        int real = colony.getMemberCount() - colony.coFounderCount() - insideTotal();
        int wanted = lastWanted.values().stream().mapToInt(Integer::intValue).sum();
        int[] ages = insideByAge(level.getGameTime());
        int hungry = meals.hungry(level.getGameTime());
        return " | real " + real + (isOn(level) ? " (wants " + wanted + (viewers(level).isEmpty() && crew() < numbers().realCap() ? ", nobody near: the crew" : "") + ")" : "")
                + ", in the nest " + insideTotal() + " (workers young " + ages[ColonyRole.NURSE.ordinal()] + ", middle "
                + ages[ColonyRole.BUILDER.ordinal()] + ", old " + ages[ColonyRole.FORAGER.ordinal()] + soldiersInside()
                + (hungry > 0 ? "; hungry " + hungry : "") + ")";
    }

    private String soldiersInside() {
        StringBuilder text = new StringBuilder();
        for (ColonyHooks.Castes castes : colony.hooks().all(ColonyHooks.CASTES)) {
            text.append(castes.inside(this));
        }
        return text.toString();
    }

    // --- tests ----------------------------------------------------------------------------------------------------

    /** Tests only: pretend players' eyes are here (null: the real players). */
    public void setViewersForTests(@Nullable List<Vec3> eyes) {
        viewersForTests = eyes;
    }

    /** Tests only: swap real mobs and numbers or not (null: as in a game). */
    public void setCrewForTests(@Nullable Integer crew) {
        crewForTests = crew;
    }

    public void setOnForTests(@Nullable Boolean on) {
        onForTests = on;
    }

    /** How many numbers of all castes have gone longer than a meal without one. */
    public int hungry(ServerLevel level) {
        return meals.hungry(level.getGameTime());
    }

    /** Tests only: how many numbers will have gone longer than a meal without one at this game time, if none eats till then. */
    public int hungryAtForTests(ServerLevel level, long time) {
        meals.keepUp(level, this);
        return meals.hungry(time);
    }

    /** Tests only: every number of this caste last ate at this game time. */
    public void setLastAteForTests(ServerLevel level, String caste, long time) {
        meals.keepUp(level, this); // (the meal list catches up with the numbers first)
        meals.setLastAteForTests(caste, time);
        if (Caste.WORKER.equals(caste)) meals.setLastAteForTests(SECOND, time);
    }

    // --- saving -----------------------------------------------------------------------------------------------------

    void save(CompoundTag tag) {
        ListTag list = new ListTag();
        inside.forEach((caste, ages) -> ages.forEach((minute, count) -> {
            CompoundTag entry = new CompoundTag();
            entry.putString("caste", caste);
            entry.putLong("grownUpAt", minute);
            entry.putInt("count", count);
            list.add(entry);
        }));
        tag.put("insideNest", list);
        ListTag legs = new ListTag();
        legsInside.forEach((caste, hurt) -> hurt.forEach(one -> {
            CompoundTag entry = new CompoundTag();
            entry.putString("caste", caste);
            entry.putByte("lost", (byte) one.lost());
            entry.putLong("at", one.at());
            legs.add(entry);
        }));
        tag.put("legsGoneInside", legs); // (review R3-38)
        meals.save(tag);
    }

    void load(CompoundTag tag) {
        inside.clear();
        ListTag list = tag.getList("insideNest", Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size(); i++) {
            CompoundTag entry = list.getCompound(i);
            putInside(entry.getString("caste"), entry.getLong("grownUpAt"), entry.getInt("count"));
        }
        legsInside.clear();
        ListTag legs = tag.getList("legsGoneInside", Tag.TAG_COMPOUND);
        for (int i = 0; i < legs.size(); i++) {
            CompoundTag entry = legs.getCompound(i);
            if ((entry.getByte("lost") & 0x3F) != 0) {
                legsInside.computeIfAbsent(entry.getString("caste"), c -> new ArrayList<>())
                        .add(new LegsGone(entry.getByte("lost") & 0x3F, entry.getLong("at")));
            }
        }
        meals.load(tag);
    }
}
