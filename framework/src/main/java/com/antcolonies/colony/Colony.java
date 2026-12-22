package com.antcolonies.colony;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import org.jetbrains.annotations.Nullable;

import com.antcolonies.entity.AbstractAntEntity;
import com.antcolonies.species.SpeciesProfile;
import com.antcolonies.species.SpeciesProfiles;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;

/**
 * One colony's "brain" data. Species-neutral: the species is an id that points at a species profile ({@link #profile()}).
 * Member counts are stored per caste (mostly virtual, not real mobs).
 *
 * <p>The colony itself holds who it is, its headcount and the workers' roles. Everything else lives in its parts, one
 * per subject. Every colony has the shared ones, such as {@link #nest()} (the underground plan and digging), {@link #walls()}
 * (sealing the nest), {@link #food()} (seeds), {@link #queenCare()} (feeding the queen and her eggs), {@link #brood()} (eggs
 * and larvae), {@link #refuse()} (dead ants), {@link #foragingHoles()} (the termites' ways out to forage) and
 * {@link #population()} (the members that are numbers inside the nest, and which are real mobs). The others belong to
 * some species only (the ant hill and bread, the termite mound, fungus garden, soldiers and alarm, ...): the species file
 * lists them, and code asks for one with {@link #part}, which is empty for a colony whose species does not list it.
 */
public class Colony {
    /** "No time saved": a hunger clock that has not started yet. */
    public static final long NOT_SET = Long.MIN_VALUE;

    private final UUID id;
    private final ResourceLocation species;
    // Zero is the original untagged format. Only a species that opts in can read tagged colonies.
    public static final String VERSION_KEY = "colonyVersion";
    public static final String PHASE7_DEFENSE_KEY = "phase7Defense";
    private static final String FOOD_CYCLE_TRIAL_KEY = "foodCycleTrial";
    private static final String LINEAGE_DEVELOPMENT_KEY = "lineageDevelopment";
    /** Reserved daughter starter namespace within the food-cycle companion, including future variants. */
    public static final String LINEAGE_FIRST_COMB_KEY = "firstComb";
    private static final Map<ResourceLocation, Integer> trialVersions = new java.util.concurrent.ConcurrentHashMap<>();
    private final int version;
    private static final Map<ResourceLocation, java.util.function.Predicate<Colony>> lineageTrials =
            new java.util.concurrent.ConcurrentHashMap<>();
    @Nullable private RoyalLineage royalLineage;
    private static final Map<ResourceLocation, java.util.function.BiPredicate<ServerLevel, RoyalLineage.BirthOrigin>>
            royalBirthWitnesses = new java.util.concurrent.ConcurrentHashMap<>();

    // Only installRoyalPromotion assigns a replacement, for a validated lineage trial.
    private UUID queenId;
    private final BlockPos center;
    private final Map<String, Integer> casteCounts = new LinkedHashMap<>();

    /** The role of each worker: ant -> role, worked out from the ages below. Not saved (the ages are, on the workers). */
    private final Map<UUID, ColonyRole> roles = new HashMap<>();
    /** When each worker known to the colony grew up (the worker's own saved age). Not saved. */
    private final Map<UUID, Long> grownUp = new HashMap<>();
    /** The game time the roles were last worked out. */
    private long rolesWorkedOutAt = Long.MIN_VALUE;
    /** How many workers of unknown age (spawn eggs, older saves) were given one, for the next one's age. Not saved. */
    private int agesGiven;
    /** Whether the workers of this colony get hungry. On, except in some tests. Not saved. */
    private boolean hungerOn = true;
    /** When the queen died (a queenless colony carries on without her and dwindles), or NOT_SET while she lives. Saved. */
    private long queenDiedAt = NOT_SET;
    /** Tests only: pretend it rains on the nest or not (null: the real weather). Not saved. */
    @Nullable
    private Boolean rainForTests;
    /**
     * Game test server only: what each test's own clock shows at a spot ({@code gametest.TestClock}; the tests share one
     * world and its one sun, but each starts at its own moment). Null in a normal game: the real time of day. Not saved.
     */
    @Nullable
    private static TestTime testTime;
    /**
     * Game test server only: the seed of the dice of a colony at a spot ({@code gametest.TestIsolation}: from its test's
     * name), so a test rolls the same dice whether it runs alone or beside others. Null in a normal game. Not saved.
     */
    @Nullable
    private static java.util.function.Function<BlockPos, Long> testSeeds;
    /** The colony's own dice ({@link #random}). Not saved. */
    @Nullable
    private net.minecraft.util.RandomSource random;
    /** The biome's heat at the nest (its base temperature), for a day clock's midday rest; read once. Not saved. */
    @Nullable
    private Float heat;

    private final Nest nest;
    private final NestWalls walls;
    private final FoodStore food;
    private final FoodMap foodMap;
    private final QueenCare queenCare;
    private final Brood brood;
    private final Refuse refuse;
    private final ForagingHoles foragingHoles;
    private final ForagingTrails trails;
    private final DangerMap danger;
    private final Neighbours neighbours;
    /** When the colony was founded (game time; brain step 4g, step 5: old colonies yield to neighbours). Saved. */
    private long bornAt = NOT_SET;
    private final Population population;
    private final AwayLife away;
    private final NestLedger ledger;
    private final NestLife life;
    private final FieldLife field;
    private final BuildLife building;
    private final WorkerFood workerFood;
    /** The parts this colony has (the shared ones and those its species lists), in the order they are made, saved and loaded. */
    private final List<ColonyPart<?>> parts;
    /** The parts this colony has, by kind (for {@link #part}). */
    private final Map<ColonyParts.Type<?>, Object> byType = new java.util.IdentityHashMap<>();
    /** The parts that tick while the nest is loaded, in their tick order. */
    private final List<ColonyPart<?>> ticking;
    /** The parts that tick while the colony is away, in their tick order. */
    private final List<ColonyPart<?>> tickingAway;
    /** What happened, told to the parts that listen (colony parts step 4, {@link ColonyNews}). */
    private final ColonyNews news = new ColonyNews();
    /** Yes/no questions the parts answer (colony parts steps 6 and 7, {@link ColonyQuestions}). */
    private final ColonyQuestions questions = new ColonyQuestions();
    /** What the parts plug into the shared code's sockets (colony parts step 8b, {@link ColonyHooks}). */
    private final ColonyHooks hooks = new ColonyHooks();
    /** Species and parts whose data in an old save was skipped (logged once each). */
    private static final java.util.Set<String> skippedLogged = java.util.concurrent.ConcurrentHashMap.newKeySet();

    public static void registerTrialVersion(ResourceLocation species, int version) {
        if (version <= 0 || trialVersions.putIfAbsent(species, version) != null) {
            throw new IllegalArgumentException("Invalid or duplicate colony version for " + species);
        }
    }

    /** Register the narrow species prerequisites for a separately opted-in lineage record. */
    public static void registerRoyalLineageTrial(ResourceLocation species, java.util.function.Predicate<Colony> eligible) {
        if (!trialVersions.containsKey(species) || lineageTrials.putIfAbsent(species, eligible) != null) {
            throw new IllegalArgumentException("No registered trial or duplicate royal lineage gate for " + species);
        }
    }

    /** A species owns its sealed site journal; framework only asks whether that exact immutable anchor still matches. */
    public static void registerRoyalBirthWitness(ResourceLocation species,
            java.util.function.BiPredicate<ServerLevel, RoyalLineage.BirthOrigin> witness) {
        if (!lineageTrials.containsKey(species) || royalBirthWitnesses.putIfAbsent(species, witness) != null) {
            throw new IllegalArgumentException("No lineage trial or duplicate birth witness for " + species);
        }
    }

    private static final Map<ResourceLocation, java.util.function.BiPredicate<ServerLevel, Colony>> parentWitnesses =
            new java.util.HashMap<>();

    /** A sandbox owner index is independent of the manager and the entity chunks. Hold a skewed parent just
     * like a daughter missing its birth witness: no brain, member ticks, freeze, care or loss callbacks. */
    public static void registerRoyalParentWitness(ResourceLocation species,
            java.util.function.BiPredicate<ServerLevel, Colony> witness) {
        if (!lineageTrials.containsKey(species) || parentWitnesses.putIfAbsent(species, witness) != null)
            throw new IllegalArgumentException("No lineage trial or duplicate parent witness for " + species);
    }

    public boolean lineageBirthAllowed(ServerLevel level) {
        if (royalLineage == null) return true;
        if (royalLineage.birth() == null) {
            var parent = parentWitnesses.get(species);
            return parent == null || parent.test(level, this);
        }
        var witness = royalBirthWitnesses.get(species);
        return witness != null && witness.test(level, royalLineage.birth());
    }

    /** Used only on an unregistered staged child. C4's exact witness is checked again when publication is attempted. */
    public void initializeSealedDaughter(RoyalLineage.BirthOrigin birth) {
        var founder = hooks().first(ColonyHooks.CO_FOUNDERS);
        if (!permitsRoyalLineage() || royalLineage != null || isQueenless() || founder == null || getMemberCount() != 0
                || !id.equals(birth.daughter()) || center.asLong() != birth.site() || !queenId.equals(birth.queenBody())) {
            throw new IllegalStateException("Cannot initialize sealed daughter for " + id);
        }
        royalLineage = RoyalLineage.bornFrom(birth);
        setCount(founder.caste(), 1);
    }

    private boolean permitsRoyalLineage() {
        var eligible = lineageTrials.get(species);
        return version != 0 && Integer.valueOf(version).equals(trialVersions.get(species))
                && eligible != null && eligible.test(this);
    }

    public Optional<RoyalLineage> royalLineage() {
        return Optional.ofNullable(royalLineage);
    }

    /** Nominal isolated cycle: existing hatch time plus normal larval portions at the founding care interval. */
    public long lineageBroodCycleTicks() {
        var brood = profile().brood();
        return (long) brood.hatchTicks() + (long) brood.larvaMeal() * profile().founding().orElseThrow().feedIntervalTicks();
    }

    public long lineageAttemptTicks() {
        return Math.max(lineageBroodCycleTicks(), profile().brood().larvaStarveTicks());
    }

    public boolean lineageClockValid(long now) {
        return royalLineage == null || now >= royalLineage.clockAt();
    }

    public boolean isCurrentRoyal(RoyalLineage.Role role, UUID occupant) {
        if (royalLineage == null) return true;
        return role == RoyalLineage.Role.QUEEN ? royalLineage.queen().equals(occupant) && !isQueenless()
                : royalLineage.king().equals(occupant) && royalLineage.kingDiedAt() == RoyalLineage.NO_TIME;
    }

    /** Confirm at the exact loaded death or authoritative away starvation, never a failed entity search. */
    public boolean confirmRoyalLoss(ServerLevel level, RoyalLineage.Role role, UUID occupant, long expectedGeneration) {
        if (royalLineage == null || !lineageBirthAllowed(level)) return false;
        long now = level.getGameTime();
        var next = royalLineage.confirmLoss(role, occupant, expectedGeneration, now, lineageBroodCycleTicks());
        if (next == royalLineage) return false;
        if (role == RoyalLineage.Role.QUEEN) {
            queenDiedAt = now;
        } else {
            var founder = hooks().first(ColonyHooks.CO_FOUNDERS);
            if (founder == null) return false;
            setCount(founder.caste(), 0);
        }
        royalLineage = next.openAttempt(lineageAttemptTicks());
        ColonyManager.get(level).markChanged();
        return true;
    }

    public boolean reserveLineageCandidates(ServerLevel level, UUID female, UUID male) {
        return royalLineage != null && updateRoyalLineage(level, royalLineage.reserve(level.getGameTime(), female, male));
    }

    public boolean failLineageAttempt(ServerLevel level) {
        return royalLineage != null && updateRoyalLineage(level, royalLineage.fail(level.getGameTime()));
    }

    public boolean lineageMayLay(long now) {
        return royalLineage == null || royalLineage.canLayViable(now);
    }

    public boolean hasSuccessorRoyals() {
        return royalLineage != null && royalLineage.generation() > 1;
    }

    void notePaidLineageEgg(ServerLevel level, @Nullable Brood.Commitment brood) {
        if (royalLineage != null && brood != null) {
            updateRoyalLineage(level, royalLineage.notePaidEgg(brood.id(), level.getGameTime()));
        }
    }

    private boolean updateRoyalLineage(ServerLevel level, RoyalLineage next) {
        if (next == royalLineage) return false;
        royalLineage = next;
        ColonyManager.get(level).markChanged();
        return true;
    }

    public boolean canInstallRoyalPromotion(ServerLevel level, UUID queen, UUID king, RoyalLineage expected) {
        return expected != null && royalLineage == expected && hooks().first(ColonyHooks.CO_FOUNDERS) != null
                && expected.restored(level.getGameTime(), queen, king) != expected;
    }

    /** Caller has staged both live replacement bodies and retired the exclusive C2 waiting owners in this tick. */
    public boolean installRoyalPromotion(ServerLevel level, UUID queen, UUID king, RoyalLineage expected) {
        if (!canInstallRoyalPromotion(level, queen, king, expected)) return false;
        var next = expected.restored(level.getGameTime(), queen, king);
        queenDiedAt = NOT_SET;
        queenSeen();
        queenId = next.queen();
        queenCare.resetForSuccessor();
        setCount(hooks().first(ColonyHooks.CO_FOUNDERS).caste(), 1);
        return updateRoyalLineage(level, next);
    }

    /** Disposable new scene setup only; never regenerate an existing record. */
    public void enableRoyalLineage(UUID king) {
        var founder = hooks().first(ColonyHooks.CO_FOUNDERS);
        if (!permitsRoyalLineage() || royalLineage != null || !queenCare.isAlive()
                || founder == null || founder.count() != 1 || getCount(founder.caste()) != 1) {
            throw new IllegalStateException("Cannot enable royal lineage for " + id);
        }
        royalLineage = RoyalLineage.newPair(queenId, king);
    }

    /** New trial only; do not turn a live colony into another version by replacing its state. */
    static Colony newTrial(UUID id, ResourceLocation species, UUID queenId, BlockPos center, int version) {
        if (!Integer.valueOf(version).equals(trialVersions.get(species))) {
            throw new IllegalArgumentException("Unsupported trial version for " + species + ": " + version);
        }
        return new Colony(id, species, queenId, center, version);
    }

    public int version() {
        return version;
    }

    public Colony(UUID id, ResourceLocation species, UUID queenId, BlockPos center) {
        this(id, species, queenId, center, 0);
    }

    private Colony(UUID id, ResourceLocation species, UUID queenId, BlockPos center, int version) {
        this.version = version;
        this.id = id;
        this.species = species;
        this.queenId = queenId;
        this.center = center;
        // The shared kinds of part and those the species file lists, in the registry's order, which is the order they are
        // made, saved and loaded (ColonyParts; Project Apex, colony parts steps 1 to 3). A kind the species does not list
        // is not made at all: code that means something only for some species asks for it first (see part).
        java.util.Set<String> listed = java.util.Set.copyOf(profile().parts());
        Map<ColonyParts.Type<?>, ColonyPart<?>> made = new LinkedHashMap<>();
        for (ColonyParts.Type<?> type : ColonyParts.all()) {
            if (type.shared() || listed.contains(type.name())) {
                ColonyPart<?> part = type.make(this);
                made.put(type, part);
                byType.put(type, part.part());
            }
        }
        this.nest = made(made, ColonyParts.NEST);
        this.walls = made(made, ColonyParts.NEST_WALLS);
        this.food = made(made, ColonyParts.FOOD_STORE);
        this.foodMap = made(made, ColonyParts.FOOD_MAP);
        this.queenCare = made(made, ColonyParts.QUEEN_CARE);
        this.brood = made(made, ColonyParts.BROOD);
        this.refuse = made(made, ColonyParts.REFUSE);
        this.foragingHoles = made(made, ColonyParts.FORAGING_HOLES);
        this.trails = made(made, ColonyParts.FORAGING_TRAILS);
        this.danger = made(made, ColonyParts.DANGER_MAP);
        this.neighbours = made(made, ColonyParts.NEIGHBOURS);
        this.population = made(made, ColonyParts.POPULATION);
        this.away = made(made, ColonyParts.AWAY_LIFE);
        this.ledger = made(made, ColonyParts.NEST_LEDGER);
        this.life = made(made, ColonyParts.NEST_LIFE);
        this.field = made(made, ColonyParts.FIELD_LIFE);
        this.building = made(made, ColonyParts.BUILD_LIFE);
        this.workerFood = made(made, ColonyParts.WORKER_FOOD);
        this.parts = List.copyOf(made.values());
        this.ticking = ColonyPart.ticking(this.parts);
        this.tickingAway = ColonyPart.tickingAway(this.parts);
        for (ColonyPart<?> part : this.parts) {
            part.signUp(news, questions, hooks); // (each part's row in ColonyParts says what news it hears, what it answers and what it plugs in)
        }
    }

    @SuppressWarnings("unchecked")
    private static <T> T made(Map<ColonyParts.Type<?>, ColonyPart<?>> made, ColonyParts.Type<T> type) {
        return ((ColonyPart<T>) made.get(type)).part(); // (a shared kind: every colony has it)
    }

    /**
     * This colony's part of a kind its species may not have (a kind that is not shared, {@link ColonyParts}): the part,
     * or empty when the species file does not list it (a harvester colony has no mound, a termite colony no bakery).
     * Never a do-nothing stand-in: code that only means something for some species asks first (Project Apex, colony
     * parts step 3, "ask before use").
     */
    public <T> Optional<T> part(ColonyParts.Type<T> type) {
        return Optional.ofNullable(type.cast(byType.get(type)));
    }

    /** Whether this colony has a part of this kind (its species lists it, or every colony has it). */
    public boolean has(ColonyParts.Type<?> type) {
        return byType.containsKey(type);
    }

    /**
     * The colony's news: tell it what happened (a member hurt, food found, ...) and the parts that listen hear it, without
     * the teller naming them (colony parts step 4, {@link ColonyNews}).
     */
    public ColonyNews news() {
        return news;
    }

    /**
     * The colony's questions: ask them and the parts that answer them say yes or no, without the one asking naming them
     * (colony parts steps 6 and 7, {@link ColonyQuestions}).
     */
    public ColonyQuestions questions() {
        return questions;
    }

    /**
     * The colony's hooks: the sockets in the shared code its parts plug their own answers and work into (the reach of
     * its trails, its door, the structure over its nest, ...), without the shared code naming them (colony parts step 8b,
     * {@link ColonyHooks}).
     */
    public ColonyHooks hooks() {
        return hooks;
    }

    /**
     * The split, step S2: the colony's web of galleries under the ground ({@link ColonyHooks#UNDERGROUND}, the termites'),
     * or null when it has none or it is switched off.
     */
    @Nullable
    public ColonyHooks.Underground underground() {
        ColonyHooks.Underground web = hooks.first(ColonyHooks.UNDERGROUND);
        return web != null && web.isOn() ? web : null;
    }

    /**
     * Whether the colony keeps its foragers off {@code pos} for a lasting reason (danger, a neighbour it yields to, where
     * members were attacked): asked of every part ({@link ColonyQuestions#KEEP_OFF}).
     */
    public boolean keepsOff(Level level, BlockPos pos) {
        return questions.ask(level, ColonyQuestions.KEEP_OFF, pos);
    }

    /** The name of the part that keeps the foragers off {@code pos}, or null (for the test messages and the logs). */
    @Nullable
    public String whoKeepsOff(Level level, BlockPos pos) {
        return questions.whoSaysYes(level, ColonyQuestions.KEEP_OFF, pos);
    }

    /** Whether this foraging hole is kept shut now (for danger, termites): asked of every part ({@link ColonyQuestions#HOLE_KEPT_SHUT}). */
    public boolean isHoleKeptShut(Level level, BlockPos hole) {
        return questions.ask(level, ColonyQuestions.HOLE_KEPT_SHUT, hole);
    }

    /** The parts this colony has, in the order they are made, saved and loaded (for the save and load test). */
    public List<ColonyPart<?>> parts() {
        return parts;
    }

    /**
     * Once a second while the colony is away (from {@link AwayLife#tickAway}): the parts that live on as numbers, in
     * their order while away (see the constructor).
     */
    void tickPartsAway(ServerLevel level) {
        for (ColonyPart<?> part : tickingAway) {
            long started = System.nanoTime();
            part.tickAway(level);
            com.antcolonies.debug.Perf.brainPart(part.name() + " (away)", System.nanoTime() - started);
        }
    }

    /** Whether this colony builds a termite mound (its species has the mound part and the profile's {@code mound} numbers). */
    public boolean buildsMound() {
        return questions.ask(null, ColonyQuestions.BUILDS_OVER_NEST, null);
    }

    /** Whether the structure over the nest is being built now (a mound, past founding; {@link Mound#isActive}): asked of every part ({@link ColonyQuestions#BUILDING_OVER_NEST}). */
    public boolean buildsOverNestNow() {
        return questions.ask(null, ColonyQuestions.BUILDING_OVER_NEST, null);
    }

    /**
     * Whether the colony feels trouble at this place now (a foe, a broken wall: the members there stay in and do not
     * groom or nap): asked of every part ({@link ColonyQuestions#ALARMED}; local since the termite alarm rework, step 3).
     */
    public boolean isAlarmed(Level level, BlockPos pos) {
        return questions.ask(level, ColonyQuestions.ALARMED, pos);
    }

    /** Whether there is a place in the store for this forager's piece, which it claims. */
    public boolean claimPlaceForAPiece(ServerLevel level, UUID forager) {
        return food().claimStorePlace(level, forager);
    }

    /**
     * The blocks of the structure built over the nest (the termite mound, {@link ColonyHooks#STRUCTURE}), each with what
     * it is to its builders; none for a species without one. Shared code only asks which cells are in it.
     */
    public Map<BlockPos, ?> moundParts(Level level) {
        ColonyHooks.Structure structure = hooks.first(ColonyHooks.STRUCTURE);
        return structure == null ? Map.of() : structure.parts(level);
    }

    /** The underground nest: its plan, the next block to dig, and the dug-out cells of each room. */
    public Nest nest() {
        return nest;
    }

    /** The nest walls: openings to seal. */
    public NestWalls walls() {
        return walls;
    }


    /** Seeds: fetching, clipping, storing and taking them. */
    public FoodStore food() {
        return food;
    }

    /** The food plants the colony knows of (found by its workers) and which ones a worker has found but not yet told of. */
    public FoodMap foodMap() {
        return foodMap;
    }


    /** The queen: feeding her, her eggs and her hunger. */
    public QueenCare queenCare() {
        return queenCare;
    }


    /** Eggs and larvae. */
    public Brood brood() {
        return brood;
    }

    /** Dead ants and the refuse chamber. */
    public Refuse refuse() {
        return refuse;
    }




    /** Where the foragers have been finding food lately and by which way out they went (the trails the minor soldiers line). */
    public ForagingTrails trails() {
        return trails;
    }





    /** Where the colony's insects were hurt or killed, or saw hostile mobs (brain step 4g; species with {@code colony.danger}). */
    public DangerMap danger() {
        return danger;
    }


    /** Where the colony met neighbouring colonies of its species, and which ways it yields (brain step 4g, step 5). */
    public Neighbours neighbours() {
        return neighbours;
    }

    /**
     * How old the colony is, in game days since it was founded (an older save without a founding time counts from its
     * first load; real colony age is what makes harvester ants yield to neighbours, Gordon and Kulig).
     */
    public double ageDays(Level level) {
        return ageDaysAt(level.getGameTime());
    }

    /** The colony's age at game time {@code now}, in game days (0 before its first tick). */
    public double ageDaysAt(long now) {
        return bornAt == NOT_SET ? 0 : Math.max(0, now - bornAt) / 24000.0;
    }

    /** The colony was founded {@code days} game days ago (a colony placed in new land, M8 step 1b, has lived there long). */
    public void setAge(Level level, double days) {
        bornAt = level.getGameTime() - Math.round(days * 24000.0);
    }

    /** Game tests only: the colony was founded {@code days} game days ago. */
    public void setAgeForTests(Level level, double days) {
        setAge(level, days);
    }

    /** Whether a forager may go for food at {@code pos} now: no part keeps the foragers off it ({@link #keepsOff}). */
    public boolean mayForageAt(Level level, BlockPos pos) {
        return !keepsOff(level, pos);
    }





    /** The members that are numbers inside the nest, and which ones are real mobs (the brain, part 1). */
    public Population population() {
        return population;
    }

    /** Going away and coming back: the insects frozen in unloaded land, and what is owed to the nest (the brain, part 2). */
    public AwayLife away() {
        return away;
    }

    /** What the counts have changed and the nest's blocks have not caught up with yet (put right out of sight). */
    public NestLedger ledger() {
        return ledger;
    }

    /** Life in the nest as numbers: the young that are numbers, and while away the queen, the nurses and the fungus. */
    public NestLife life() {
        return life;
    }

    /** The foragers among the numbers: what they gather from the plants the colony knows, out of every player's sight. */
    public FieldLife field() {
        return field;
    }

    /** The builders among the numbers: what they dig and build while away, done out of sight on return. */
    public BuildLife building() {
        return building;
    }

    /** Where the workers' own meals come from (the real ones and the numbers). */
    public WorkerFood workerFood() {
        return workerFood;
    }

    /**
     * What the nurses feed the queen and the young: fungus nodules for a species with a fungus garden, ant bread
     * otherwise (null only for a species with neither part).
     */
    public NurseFood nurseFood() {
        return hooks.first(ColonyHooks.NURSE_FOOD);
    }

    /** The foraging holes and their tunnels (only species whose profile has {@code nest.foraging_holes}). */
    public ForagingHoles foragingHoles() {
        return foragingHoles;
    }

    /**
     * Whether it is time to forage (the profile's {@code food.day_clock} if it has one: harvester ants by day with a
     * midday rest, never in the rain; otherwise its {@code food.forage_at}: termites at night and in the rain). Outside this time the foragers stay home, the foraging holes are plugged, and a species that
     * keeps to a schedule does no work outside the nest and the mound at all (it stays in, out of the sun). The end of the
     * night already counts as day ({@link #isBeforeDawn}): they head in before the sun is up. An alarm no longer
     * ends it for the whole colony (the termite alarm rework, step 3): only the members where the trouble is felt go in
     * ({@link #isAlarmed}).
     */
    public boolean isForagingTime(net.minecraft.world.level.Level level) {
        Optional<SpeciesProfile.DayClock> clock = profile().food().dayClock();
        var sky = food.privateForagingSky(level);
        if (sky != null) {
            return clock.isPresent() ? clock.get().outAt(sky.dayTime(), heat(level), sky.raining())
                    : profile().food().foragesNow(isSunUp(level, sky.dayTime()) || isBeforeDawn(sky.dayTime()), sky.raining());
        }
        boolean wet = rainsNow(level); // (review R5-60: the one judge, as the night's holes and the raids ask it)
        if (clock.isPresent()) {
            return clock.get().outAt(timeOfDay(level), heat(level), wet);
        }
        return profile().food().foragesNow(isDay(level), wet);
    }

    /**
     * How many ticks of the day clock's span from {@code from} to {@code to} (at most its last day) were foraging time
     * for this species on a dry day, by the same rule as {@link #isForagingTime}: for a night the clock jumped over
     * (a player slept; {@link FieldLife}, review R1-35).
     */
    public long foragingTicksBetween(net.minecraft.world.level.Level level, long from, long to) {
        if (level.dimensionType().hasFixedTime()) {
            return 0;
        }
        Optional<SpeciesProfile.DayClock> clock = profile().food().dayClock();
        long ticks = 0;
        for (long time = Math.max(from, to - 24000L); time < to; time += 100) {
            boolean out = clock.isPresent() ? clock.get().outAt(time, heat(level), false)
                    : profile().food().foragesNow(isSunUp(level, time) || isBeforeDawn(time), false);
            if (out) {
                ticks += Math.min(100, to - time);
            }
        }
        return ticks;
    }

    /** Whether it counts as day at the nest: the sun is up, or it is the end of the night ({@link #isBeforeDawn}). */
    private boolean isDay(net.minecraft.world.level.Level level) {
        if (testTime == null) {
            return level.isDay() || isBeforeDawn(level);
        }
        long time = timeOfDay(level);
        return !level.dimensionType().hasFixedTime() && (isSunUp(level, time) || isBeforeDawn(time));
    }

    /**
     * Whether the sun is up at this time of day, by Minecraft's own sun ({@code Level.updateSkyBrightness}, without the
     * weather): from about 5:28 (23460) to 18:33 (12550). For the test clocks, which keep their own time.
     */
    public static boolean isSunUp(net.minecraft.world.level.Level level, long dayTime) {
        float sun = level.dimensionType().timeOfDay(dayTime);
        double light = 0.5 + 2.0 * net.minecraft.util.Mth.clamp(net.minecraft.util.Mth.cos(sun * (float) (Math.PI * 2)), -0.25, 0.25);
        return (int) ((1.0 - light) * 11.0) < 4;
    }

    /** Whether a test clock is set (the game test server): the colonies do not go by the world's own day clock. */
    public static boolean hasTestClock() {
        return testTime != null;
    }

    /** The time of day for the day clock (see {@link #isForagingTime}). */
    public long timeOfDay(net.minecraft.world.level.Level level) {
        return testTime != null ? testTime.dayTimeAt(level, center) : level.getDayTime();
    }

    /**
     * The day time at a spot by the one shared day clock (Level#getDayTime's scale; on the game test server, the spot's
     * test clock): what anything outside a colony that goes by day and night asks (an animal's breeding time).
     */
    public static long dayTimeAt(net.minecraft.world.level.Level level, BlockPos pos) {
        return testTime != null ? testTime.dayTimeAt(level, pos) : level.getDayTime();
    }

    /** Game test server only: what each test's clock shows at a spot (Level#getDayTime's scale: 0 is 6:00, 1000 an hour). */
    public interface TestTime {
        long dayTimeAt(net.minecraft.world.level.Level level, BlockPos pos);
    }

    /** Game test server only: the test clocks every colony reads (see {@link #testTime}). */
    public static void setTestTime(@Nullable TestTime time) {
        testTime = time;
    }

    /**
     * The colony's own dice, for its decisions (which seed heap, which way to search, who dies of old age, ...). Each
     * colony rolls its own, never the world's shared dice: on the test server the tests run side by side in one world, and
     * with shared dice every colony's luck changed with whatever its neighbours rolled (the test health plan, 2026-10-16).
     * In a game: seeded from the colony's id; on the test server: from its test (the same dice every run).
     */
    public net.minecraft.util.RandomSource random() {
        if (random == null) {
            Long seed = testSeeds == null ? null : testSeeds.apply(center);
            random = net.minecraft.util.RandomSource.create(seed != null ? seed : id.getMostSignificantBits() ^ id.getLeastSignificantBits());
        }
        return random;
    }

    /**
     * The raid test bench's replay (round 2, B3): the colony rolls fresh dice from this seed, so a scene put back from a
     * report can be run again with other luck.
     */
    public void reseedDice(long seed) {
        random = net.minecraft.util.RandomSource.create(seed);
    }

    /** Game test server only: where each colony's dice come from (see {@link #testSeeds}). */
    public static void setTestSeeds(@Nullable java.util.function.Function<BlockPos, Long> seeds) {
        testSeeds = seeds;
    }

    /** The biome's heat at the nest (its base temperature: plains 0.8, badlands, desert and savanna 2.0). */
    public float heat(net.minecraft.world.level.Level level) {
        if (heat == null) {
            heat = level.getBiome(center).value().getBaseTemperature();
        }
        return heat;
    }

    /**
     * Whether the weather is wet at the nest now (as the colony sees it: a game test may pretend, see
     * {@link #setRainForTests}): the world's weather is rain. The one judge for the foraging time, the night's holes and
     * the raids (review R5-60: the foraging time asked the world's weather and the holes and the raids asked whether rain
     * falls on the nest's biome, and no savanna has rain to fall in Minecraft, so the two never agreed: termites came out
     * by day under a "dry" sky while the rain's extra holes and the raids' turning home never ran). The world's weather
     * still turns wet over a savanna (the sky darkens), and real Macrotermes forage on wet, overcast days; the dry-sky
     * look is for the seasons work to make right.
     */
    public boolean rainsNow(net.minecraft.world.level.Level level) {
        return rainForTests != null ? rainForTests : level.isRaining();
    }

    /**
     * The time of day (ticks, 0 to 24000) from which the night counts as over: the last in-game hour or so before the sun
     * comes up (it rises at about 23000; my pick). The user's idea, like real termites: they head in before dawn, so the
     * holes and windows are plugged and everybody is inside when the sun is up.
     */
    public static final long HEAD_IN_FROM = 22000;

    /** Whether it is the end of the night, when a species out at night heads in (see {@link #HEAD_IN_FROM}). */
    public static boolean isBeforeDawn(net.minecraft.world.level.Level level) {
        return !level.dimensionType().hasFixedTime() && isBeforeDawn(level.getDayTime());
    }

    /** Whether this time of day ({@link net.minecraft.world.level.Level#getDayTime}) is the end of the night. */
    public static boolean isBeforeDawn(long dayTime) {
        return dayTime % 24000 >= HEAD_IN_FROM;
    }

    /** Whether this colony's species goes out at some times only (so it stays inside the rest of the time). */
    public boolean keepsASchedule() {
        return !profile().food().forageAt().containsAll(SpeciesProfile.FoodNumbers.ALWAYS);
    }

    /**
     * Tests only: pretend it rains on the nest or not (null: the real weather). Only this colony sees it: the test
     * world's real rain would reach every test running beside it.
     */
    public void setRainForTests(@Nullable Boolean raining) {
        rainForTests = raining;
    }

    public UUID getId() {
        return id;
    }

    public ResourceLocation getSpecies() {
        return species;
    }

    /** The numbers this colony runs on, from its species profile (a JSON file, see {@link SpeciesProfiles}). */
    public SpeciesProfile profile() {
        return SpeciesProfiles.get(species);
    }

    public UUID getQueenId() {
        return queenId;
    }

    public BlockPos getCenter() {
        return center;
    }

    /** The queen (of whatever species), if she is loaded and alive. */
    @Nullable
    public AbstractAntEntity getQueen(ServerLevel level) {
        if (isQueenless() || !lineageClockValid(level.getGameTime()) || !lineageBirthAllowed(level)) {
            return null;
        }
        return level.getEntity(queenId) instanceof AbstractAntEntity queen && queen.isAlive()
                && (royalLineage == null || id.equals(queen.getColonyId()))
                && servesRoyalHousehold(queen, RoyalLineage.Role.QUEEN) ? queen : null;
    }

    /**
     * The founder beside the queen (the termite king, {@link ColonyHooks#CO_FOUNDERS}), if he is loaded and alive: he
     * stays beside the queen, so he is looked for round her.
     */
    @Nullable
    public AbstractAntEntity getKing(ServerLevel level) {
        ColonyHooks.CoFounders founder = hooks().first(ColonyHooks.CO_FOUNDERS);
        if (royalLineage != null) {
            if (founder == null || royalLineage.kingDiedAt() != RoyalLineage.NO_TIME
                    || !lineageClockValid(level.getGameTime()) || !lineageBirthAllowed(level)) return null;
            return level.getEntity(royalLineage.king()) instanceof AbstractAntEntity king
                    && founder.isOne(king) && king.isAlive() && id.equals(king.getColonyId())
                    && servesRoyalHousehold(king, RoyalLineage.Role.KING) ? king : null;
        }
        if (founder == null || getCount(founder.caste()) <= 0) {
            return null;
        }
        AbstractAntEntity queen = getQueen(level);
        net.minecraft.world.phys.AABB around = queen != null ? queen.getBoundingBox().inflate(16)
                : new net.minecraft.world.phys.AABB(center).inflate(32);
        return level.getEntitiesOfClass(AbstractAntEntity.class, around,
                        king -> founder.isOne(king) && king.isAlive() && id.equals(king.getColonyId())
                                && servesRoyalHousehold(king, RoyalLineage.Role.KING))
                .stream().findFirst().orElse(null);
    }

    private boolean servesRoyalHousehold(AbstractAntEntity body, RoyalLineage.Role role) {
        if (royalLineage != null && (!species.equals(body.species()) || !(body instanceof RoyalLineage.Body))) return false;
        return !(body instanceof RoyalLineage.Body stamped) || stamped.servesRoyalHousehold(this, role);
    }

    /** Step 9c: whether this caste is one of the species' own castes beyond the worker (the termite soldiers, {@link ColonyHooks#CASTES}). */
    public boolean isOwnCaste(@Nullable String caste) {
        return caste != null && hooks.all(ColonyHooks.CASTES).stream().anyMatch(castes -> castes.castes().contains(caste));
    }

    /** Step 10: the number a young one growing into this caste is synced and saved as ({@link ColonyHooks.Castes#numberOf}); 0: a worker. */
    public byte casteNumber(@Nullable String caste) {
        if (caste != null) {
            for (ColonyHooks.Castes castes : hooks.all(ColonyHooks.CASTES)) {
                byte number = castes.numberOf(caste);
                if (number != 0) {
                    return number;
                }
            }
        }
        return 0;
    }

    /** Step 10: the caste a young one with this number grows into ({@link #casteNumber}), or null: a worker. */
    @Nullable
    public String casteOfNumber(int number) {
        if (number != 0) {
            for (ColonyHooks.Castes castes : hooks.all(ColonyHooks.CASTES)) {
                String caste = castes.casteOf(number);
                if (caste != null) {
                    return caste;
                }
            }
        }
        return null;
    }

    /** How many founders beside the queen the colony counts (the termite king; none for a lone queen's species). */
    public int coFounderCount() {
        ColonyHooks.CoFounders founder = hooks().first(ColonyHooks.CO_FOUNDERS);
        return founder == null ? 0 : getCount(founder.caste());
    }

    /**
     * Whether the queen has died. Like a real queenless colony, it carries on without her: the workers keep working and
     * raise the eggs and young already there, but no new eggs come, so it dwindles as its workers die of old age, until
     * the nest is empty and abandoned (see {@link #tick}).
     */
    public boolean isQueenless() {
        return queenDiedAt != NOT_SET;
    }

    /** How long a queen may be missing from loaded, ticking land before she counts as dead: 5 minutes (my pick). */
    static final long QUEEN_LOST_TICKS = 6_000;
    /** Game time the queen was first not found with the land round the nest loaded and ticking. Not saved: counted again after a load. */
    private long queenMissedAt = NOT_SET;
    /** Tests only: the wait for this colony, in ticks (the rule is off on the test server otherwise: scenes clear queens away on purpose). */
    @Nullable
    private Long queenLostAfterForTests;

    /** Tests only: this colony's queen counts as lost after this many ticks missing from ticking land. */
    public void setQueenLostAfterForTests(@Nullable Long ticks) {
        queenLostAfterForTests = ticks;
    }

    /**
     * Called once a second while the colony is here and its queen is not found: whether she is lost for good. Her land
     * not loaded (the 3 by 3 chunks round the nest's middle must tick their animals) means only "not there yet", and
     * the wait starts again; missing from ticking land for {@link #QUEEN_LOST_TICKS} she is gone without having died
     * (discarded, through a portal, lost with a chunk), and the colony takes the queen-died path. (Before, such a
     * colony was skipped for ever: a mound standing still that never died out; review R1-46.)
     */
    boolean queenLost(ServerLevel level) {
        boolean on = queenLostAfterForTests != null || !(level.getServer() instanceof net.minecraft.gametest.framework.GameTestServer);
        if (!on || !landTicksRoundTheMiddle(level)) {
            queenMissedAt = NOT_SET;
            return false;
        }
        long now = level.getGameTime();
        if (queenMissedAt == NOT_SET) {
            queenMissedAt = now;
        }
        return now - queenMissedAt >= (queenLostAfterForTests != null ? queenLostAfterForTests : QUEEN_LOST_TICKS);
    }

    /** The queen was found: no wait runs. */
    void queenSeen() {
        queenMissedAt = NOT_SET;
    }

    private boolean landTicksRoundTheMiddle(ServerLevel level) {
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                if (!level.isPositionEntityTicking(center.offset(dx * 16, 0, dz * 16))) {
                    return false;
                }
            }
        }
        return true;
    }

    /** The queen has died. Returns true if the colony carries on without her, false if nobody is left (it is gone). */
    public boolean queenDied(ServerLevel level) {
        queenDiedAt = level.getGameTime();
        return !isEmpty(level);
    }

    /**
     * Review R5-24: away, the colony has died out: its queen dead or starved (as far as the brain knows) and nobody left
     * in the numbers. (Near, the queen's body ends it when she dies, and {@link #tick} when nobody is left.)
     */
    public boolean diedOutAway(ServerLevel level) {
        return !queenCare().isAlive() && isEmpty(level);
    }

    /** Nobody left: no workers or soldiers, no eggs or young. */
    private boolean isEmpty(ServerLevel level) {
        if (royalLineage != null && (royalLineage.kingDiedAt() == RoyalLineage.NO_TIME
                || royalLineage.attempt() != null && royalLineage.attempt().pending())) return false;
        return getMemberCount() - coFounderCount() <= 0 && !brood.hasLivingLineageDependents()
                && brood().getEggs(level).isEmpty() && brood().getLarvae(level).isEmpty() && brood().insideCount() == 0;
    }

    /**
     * Once a second for every colony whose middle is loaded (called from {@code ModEvents}, not by the queen, so a
     * colony's own clock keeps going without her): the fungus garden, the mound's leftovers, the mushrooms, the alarm,
     * the food map, the grass growing back and the members that are numbers. A queenless colony with nobody left is abandoned: it ends, and its nest stays in the ground.
     * Returns false once the colony has ended.
     */
    /** A brain tick this long names its parts in the log (50 ms; {@code -Dantcolonies.slowBrainMs=20} to see more while measuring). */
    private static final long SLOW_BRAIN_NANOS = Integer.getInteger("antcolonies.slowBrainMs", 50) * 1_000_000L;

    public boolean tick(ServerLevel level) {
        if (isQueenless() && isEmpty(level)) {
            return false;
        }
        if (bornAt == NOT_SET || bornAt > level.getGameTime()) {
            bornAt = level.getGameTime(); // (founded now, or an older save: counted from its first load)
        }
        long tickStarted = System.nanoTime();
        StringBuilder slow = null;
        for (ColonyPart<?> part : ticking) {
            long started = System.nanoTime();
            part.tick(level);
            long took = System.nanoTime() - started;
            com.antcolonies.debug.Perf.brainPart(part.name(), took);
            if (took >= 1_000_000) {
                slow = (slow == null ? new StringBuilder() : slow.append(", ")).append(part.name()).append(' ').append(took / 100_000 / 10.0);
            }
        }
        // A slow brain tick names its parts in the log (tick spikes, the coming-back tick: which part, and how long, ms).
        long all = System.nanoTime() - tickStarted;
        if (all >= SLOW_BRAIN_NANOS) {
            com.antcolonies.ColonyFrameworkMod.LOGGER.info("[spike] colony {}'s brain tick took {} ms: {}", getId(), all / 1_000_000, slow);
        }
        return true;
    }

    /**
     * How far (blocks, sideways from the nest's middle) the colony forages: the profile's food radius (a young colony's
     * reach), or farther once its trunk trails reach farther (long trails: the range is the trails, the user's decision
     * of 2026-10-17, see {@link TrunkTrails}), or once its tunnels do (new holes near food: the reach grows with the
     * colony, see {@code nest.new_holes}).
     */
    public int foragingRadius() {
        int reached = profile().food().radius();
        for (ColonyHooks.Reach reach : hooks.all(ColonyHooks.REACH)) {
            reached = Math.max(reached, reach.reach()); // (the trunk trails' longest tip)
        }
        int radius = reached;
        ColonyHooks.Underground web = underground();
        int galleries = web == null ? 0 : web.range();
        if (galleries > 0) {
            // Termites underground (step 2a): the range is the galleries, the farthest hole and the graze round it, in
            // place of the size table.
            return Math.max(radius, galleries);
        }
        return profile().nest().newHoles().map(holes -> Math.max(radius, holes.reach(getCount(Caste.WORKER)))).orElse(radius);
    }

    /**
     * How far (blocks, sideways from the nest's middle) the colony's searchers may get at most: the foraging range
     * (until 2026-11-23 the harvester's drifting searches reached a stretch past it).
     */
    public int searchReach() {
        return foragingRadius();
    }

    /** The nest area reaches at least this far sideways (blocks; it was the food radius, 24, before a young harvester colony's reach became 12). */
    private static final int NEST_AREA_LEAST = 24;

    /** The area (around the nest, down to the refuse chamber) where the colony's eggs, larvae and dead ants are looked for. */

    public AABB nestArea() {
        int radius = Math.max(NEST_AREA_LEAST, profile().food().radius());
        return new AABB(center).inflate(radius, 0, radius).expandTowards(0, 8, 0).expandTowards(0, -12, 0);
    }

    /** Whether the colony is still being founded: nobody yet but the queen (and her king, for termites). */
    public boolean isFounding() {
        return !hasSuccessorRoyals() && !isQueenless() && getMemberCount() - coFounderCount() == 0;
    }

    public boolean isHungerOn() {
        return hungerOn;
    }

    public void setHungerOn(boolean on) {
        hungerOn = on;
    }

    /**
     * The role of this worker. A worker's age decides its usual job (see the profile's {@code worker} numbers): a nurse
     * while young, then a builder, then a forager. The colony is flexible: when a job is short-handed (fewer nurses than
     * {@code nurses_from_workers} asks for, or fewer than a third of the others builders or foragers) it moves over the
     * workers nearest in age, so the jobs stay in age order (the youngest nurse, the oldest forage). Worked out once a
     * second, or at once when a new worker turns up.
     */
    public ColonyRole roleOf(ServerLevel level, AbstractAntEntity ant) {
        long now = level.getGameTime();
        if (ant.getGrownUpAt() == AbstractAntEntity.AGE_NOT_SET) {
            ant.setGrownUpAt(now - ageForUnknownWorker());
        }
        Long known = grownUp.put(ant.getUUID(), ant.getGrownUpAt());
        if (known == null || known != ant.getGrownUpAt() || now - rolesWorkedOutAt >= 20 || now < rolesWorkedOutAt) {
            workOutRoles(level, now);
        }
        return roles.getOrDefault(ant.getUUID(), ColonyRole.BUILDER);
    }

    /** Last assigned role, without registering a worker or rebalancing jobs just to inspect it. */
    public Optional<ColonyRole> assignedRole(UUID worker) {
        return Optional.ofNullable(roles.get(worker));
    }

    /** The role of the worker with this id (for tests and the colony list); a builder if it is not loaded. */
    public ColonyRole roleOf(ServerLevel level, UUID ant) {
        return level.getEntity(ant) instanceof AbstractAntEntity worker ? roleOf(level, worker) : roles.getOrDefault(ant, ColonyRole.BUILDER);
    }

    /** How many foragers the colony has now: its real workers whose job is foraging, and the forager numbers inside. */
    public int foragersNow(ServerLevel level) {
        workOutRoles(level, level.getGameTime());
        int real = 0;
        for (ColonyRole role : roles.values()) {
            real += role == ColonyRole.FORAGER ? 1 : 0;
        }
        return real + field.foragersInside(level);
    }

    /**
     * For the colony list: how many workers are young, middle-aged and old, and how many do each job, such as
     * "ages 2 young, 3 middle, 1 old, jobs 1 nurse, 3 builders, 2 foragers" (only the workers known to the colony).
     */
    public String describeJobs(ServerLevel level) {
        long now = level.getGameTime();
        workOutRoles(level, now);
        int[] ages = new int[ColonyRole.values().length];
        for (long grew : grownUp.values()) {
            ages[profile().worker().roleForAge(now - grew).ordinal()]++;
        }
        int[] jobs = new int[ColonyRole.values().length];
        for (ColonyRole role : roles.values()) {
            jobs[role.ordinal()]++;
        }
        return "ages " + ages[ColonyRole.NURSE.ordinal()] + " young, " + ages[ColonyRole.BUILDER.ordinal()] + " middle, "
                + ages[ColonyRole.FORAGER.ordinal()] + " old, jobs " + jobs[ColonyRole.NURSE.ordinal()] + " nurses, "
                + jobs[ColonyRole.BUILDER.ordinal()] + " builders, " + jobs[ColonyRole.FORAGER.ordinal()] + " foragers";
    }

    /**
     * How old a worker that turned up without an age is made (from a spawn egg, or an older save): a grown-up worker,
     * in the middle of the builder or the forager years, two builders to one forager, so a handful of them shares the
     * jobs out as before ages existed.
     */
    private long ageForUnknownWorker() {
        var numbers = profile().worker();
        long builderYears = Math.max(1, numbers.builderUntilTicks() - numbers.nurseUntilTicks());
        boolean forager = agesGiven++ % 3 == 1;
        return forager ? numbers.builderUntilTicks() + builderYears / 2 : numbers.nurseUntilTicks() + builderYears / 2;
    }

    /** Optional species policy for the cached real-worker assignments. Do not register or start work here. */
    @FunctionalInterface
    public interface JobPreferences {
        void adjust(ServerLevel level, Map<UUID, ColonyRole> assignments);
    }

    public static final ColonyHooks.Kind<JobPreferences> JOB_PREFERENCES = ColonyHooks.Kind.of("job_preferences");

    private void workOutRoles(ServerLevel level, long now) {
        rolesWorkedOutAt = now;
        grownUp.keySet().removeIf(id -> !(level.getEntity(id) instanceof AbstractAntEntity worker && worker.isAlive()
                && getId().equals(worker.getColonyId())));
        // Every worker's age as it is now (one may have changed since it last asked for its job).
        grownUp.replaceAll((id, grew) -> level.getEntity(id) instanceof AbstractAntEntity worker
                && worker.getGrownUpAt() != AbstractAntEntity.AGE_NOT_SET ? worker.getGrownUpAt() : grew);
        List<Map.Entry<UUID, Long>> workers = new ArrayList<>(grownUp.entrySet());
        // Youngest first (grew up last); same age: by id, so the order does not change from one second to the next.
        workers.sort(Comparator.comparing((Map.Entry<UUID, Long> entry) -> -entry.getValue()).thenComparing(Map.Entry::getKey));
        int total = workers.size();
        int[] natural = new int[ColonyRole.values().length];
        for (Map.Entry<UUID, Long> entry : workers) {
            natural[profile().worker().roleForAge(now - entry.getValue()).ordinal()]++;
        }
        int[] counts = shareOut(total, profile().colony().nurses(total), natural);
        roles.clear();
        int index = 0;
        for (ColonyRole role : new ColonyRole[] {ColonyRole.NURSE, ColonyRole.BUILDER, ColonyRole.FORAGER}) {
            for (int i = 0; i < counts[role.ordinal()]; i++) {
                roles.put(workers.get(index++).getKey(), role);
            }
        }
        var preferences = hooks.first(JOB_PREFERENCES);
        if (preferences != null) preferences.adjust(level, roles);
    }

    /**
     * How many workers do each job: as many as their ages say ({@code natural}), but at least {@code nursesWanted}
     * nurses and a third of the rest builders and a third foragers (rounded up; with too few workers for all of that,
     * builders come first, then foragers). A short job takes workers from the job with the most to spare. Public for
     * the tests (test revamp R4: the jobs test checks this rule over the workers' real ages).
     */
    public static int[] shareOut(int total, int nursesWanted, int[] natural) {
        int nurse = ColonyRole.NURSE.ordinal(), builder = ColonyRole.BUILDER.ordinal(), forager = ColonyRole.FORAGER.ordinal();
        int minNurses = Math.min(total, nursesWanted);
        int rest = total - minNurses;
        int minBuilders = Math.min(rest, (rest + 2) / 3);
        int minForagers = Math.min(rest - minBuilders, (rest + 2) / 3);
        int[] counts = new int[ColonyRole.values().length];
        counts[nurse] = Math.max(natural[nurse], minNurses);
        counts[forager] = Math.max(natural[forager], minForagers);
        counts[builder] = total - counts[nurse] - counts[forager];
        while (counts[builder] < minBuilders) {
            int spareNurses = counts[nurse] - minNurses;
            int spareForagers = counts[forager] - minForagers;
            if (spareNurses <= 0 && spareForagers <= 0) {
                break;
            }
            counts[spareNurses >= spareForagers ? nurse : forager]--;
            counts[builder]++;
        }
        return counts;
    }

    public int getCount(String caste) {
        return casteCounts.getOrDefault(caste, 0);
    }

    public void setCount(String caste, int count) {
        casteCounts.put(caste, Math.max(0, count));
    }

    /** Total members across all castes (the queen is not counted). */
    public int getMemberCount() {
        return casteCounts.values().stream().mapToInt(Integer::intValue).sum();
    }

    public Map<String, Integer> getCasteCounts() {
        return casteCounts;
    }

    /** Writes the colony to the save. The parts write their own numbers into the same tag (the key names are kept, so old saves load). */
    public CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        tag.putUUID("id", id);
        if (version != 0) {
            tag.putInt(VERSION_KEY, version);
        }
        tag.putString("species", species.toString());
        tag.putUUID("queen", queenId);
        tag.putLong("center", center.asLong());
        if (isQueenless()) {
            tag.putLong("queenDiedAt", queenDiedAt);
        }
        CompoundTag castes = new CompoundTag();
        casteCounts.forEach(castes::putInt);
        tag.put("castes", castes);
        tag.putLong("bornAt", bornAt);
        for (ColonyPart<?> part : parts) {
            part.save(tag);
        }
        if (royalLineage != null) tag.put(RoyalLineage.KEY, royalLineage.save(id, center.asLong()));
        return tag;
    }

    /** The saved Phase 6 mound companion keys must never be interpreted by an unmarked legacy nest. */
    static boolean hasPhase6MoundState(CompoundTag tag) {
        return tag.getAllKeys().stream().anyMatch(key -> key.startsWith("phase6Mound"));
    }

    static boolean hasRoyalLineageState(CompoundTag tag) {
        return tag.getAllKeys().stream().anyMatch(key -> key.startsWith("phase8")
                || key.startsWith(LineageArrivals.KEY) || key.startsWith(Brood.DAUGHTER_CLUTCH_MOLT_KEY))
                || tag.getCompound(FOOD_CYCLE_TRIAL_KEY).getAllKeys().stream()
                    .anyMatch(key -> key.startsWith(LINEAGE_DEVELOPMENT_KEY) || key.startsWith(LINEAGE_FIRST_COMB_KEY));
    }

    /** Check the saved developmental epoch against the reopened level clock before activating its parts. */
    private static void validateBirthClock(CompoundTag tag, long now) {
        var raw = tag.getCompound(FOOD_CYCLE_TRIAL_KEY).get(LINEAGE_DEVELOPMENT_KEY);
        if (raw == null) return; // the species codec validates presence and association
        if (!(raw instanceof CompoundTag data) || !data.contains("clock", Tag.TAG_LONG)
                || data.getLong("clock") < 0 || data.getLong("clock") == Long.MAX_VALUE || data.getLong("clock") > now) {
            throw new IllegalArgumentException("Unsupported lineage development clock");
        }
    }

    /** No contradictory copy may make a different gameplay subsystem see a different pair. */
    private void validateRoyalLineageIncumbents(CompoundTag tag, RoyalLineage lineage) {
        boolean queenSame = lineage.queenDiedAt() == RoyalLineage.NO_TIME
                ? !tag.contains("queenDiedAt") && queenCare.isAlive()
                : tag.contains("queenDiedAt", Tag.TAG_LONG) && tag.getLong("queenDiedAt") == lineage.queenDiedAt();
        var founder = hooks().first(ColonyHooks.CO_FOUNDERS);
        int expectedKing = lineage.kingDiedAt() == RoyalLineage.NO_TIME ? 1 : 0;
        boolean kingSame = founder != null && tag.get("castes") instanceof CompoundTag castes
                && castes.contains(founder.caste(), Tag.TAG_INT) && castes.getInt(founder.caste()) == expectedKing
                && founder.count() == expectedKing;
        boolean matchesAttempt = !lineage.bothLost() || lineage.attempt() != null && lineage.attempt().generation() == lineage.generation();
        boolean fertilitySame = lineage.kingDiedAt() == RoyalLineage.NO_TIME
                || lineage.fertilityEndsAt() - lineage.kingDiedAt() == lineageBroodCycleTicks();
        boolean deadlineSame = lineage.attempt() == null
                || lineage.attempt().dueAt() - lineage.attempt().startedAt() == lineageAttemptTicks();
        // The load flag is a mirror, never an extra egg or proof of a living incumbent.
        boolean cargoSame = tag.contains("kingWithEgg")
                ? expectedKing == 1 && tag.hasUUID("kingWithEgg") && lineage.king().equals(tag.getUUID("kingWithEgg"))
                        && brood.holdsEgg(lineage.king())
                : !brood.holdsEgg(lineage.king());
        if (!queenSame || !kingSame || !matchesAttempt || !fertilitySame || !deadlineSame || !cargoSame) {
            throw new IllegalArgumentException("Contradictory royal lineage record for " + id);
        }
    }

    public static Colony load(CompoundTag tag) {
        return load(tag, Long.MAX_VALUE);
    }

    /** Actual level clocks are available in ColonyManager; fixtures may use the structural-only overload. */
    static Colony load(CompoundTag tag, long now) {
        validateBirthClock(tag, now);
        ResourceLocation species = ResourceLocation.parse(tag.getString("species"));
        if (!Nest.canReadPhase6(tag) || !Nest.hasPhase6Record(tag) && hasPhase6MoundState(tag)) {
            // Reject before parts can apply legacy writes. The manager keeps this entire compound verbatim.
            throw new IllegalArgumentException("Unsupported Phase 6 nest record for " + species);
        }
        int version = 0;
        if (tag.contains(VERSION_KEY)) {
            // Reject before even constructing the parts. ColonyManager preserves the complete unread tag.
            if (!tag.contains(VERSION_KEY, net.minecraft.nbt.Tag.TAG_INT)
                    || !Integer.valueOf(tag.getInt(VERSION_KEY)).equals(trialVersions.get(species))) {
                throw new IllegalArgumentException("Unsupported colony version for " + species + ": " + tag.get(VERSION_KEY));
            }
            version = tag.getInt(VERSION_KEY);
        }
        Colony colony = new Colony(tag.getUUID("id"), species, tag.getUUID("queen"),
                BlockPos.of(tag.getLong("center")), version);
        // Preserve an unread defense record on a species without the part that validates it.
        if (tag.contains(PHASE7_DEFENSE_KEY) && !colony.profile().parts().contains("food_cycle")) {
            throw new IllegalArgumentException("Unsupported Phase 7 defense record for " + species);
        }
        CompoundTag castes = tag.getCompound("castes");
        for (String key : castes.getAllKeys()) {
            colony.casteCounts.put(key, castes.getInt(key));
        }
        if (tag.contains("queenDiedAt")) {
            colony.queenDiedAt = tag.getLong("queenDiedAt");
        }
        colony.bornAt = tag.contains("bornAt") ? tag.getLong("bornAt") : NOT_SET;
        for (ColonyPart<?> part : colony.parts) {
            part.load(tag); // (in the order they are made: see the constructor)
        }
        if (hasRoyalLineageState(tag)) {
            if (!colony.permitsRoyalLineage() || tag.getAllKeys().stream()
                    .anyMatch(key -> key.startsWith("phase8") && !key.equals(RoyalLineage.KEY))) {
                throw new IllegalArgumentException("Unsupported royal lineage record for " + species);
            }
            var lineage = RoyalLineage.load(tag.get(RoyalLineage.KEY), colony.id, colony.center.asLong(), colony.queenId);
            colony.validateRoyalLineageIncumbents(tag, lineage);
            if (lineage.clockAt() > now) throw new IllegalArgumentException("Future royal lineage clock for " + colony.id);
            colony.royalLineage = lineage;
            colony.queenCare().validateDaughterClutch(tag, lineage, now);
        }
        // New major brood is validated only after its opt-in part has finished loading.
        colony.brood.validateLoadedTrialCommitments(tag);
        colony.away.validateLoadedTrialCommitments(tag, now);
        colony.skipUnused(tag);
        return colony;
    }

    /**
     * An older save holds every part, as every colony once had them all: a part this species no longer lists is skipped.
     * Logged once per species and part when the save held more than a fresh part would (left-over defaults are not news).
     * To know such a part's save keys, a throwaway one is made here, only while loading, and never kept.
     */
    private void skipUnused(CompoundTag tag) {
        for (ColonyParts.Type<?> type : ColonyParts.all()) {
            if (has(type)) {
                continue;
            }
            ColonyPart<?> part = type.make(this);
            if (!part.isSaved()) {
                continue;
            }
            CompoundTag fresh = new CompoundTag();
            part.save(fresh); // (never loaded: as new)
            boolean held = false;
            for (String key : fresh.getAllKeys()) {
                held |= tag.contains(key) && !tag.get(key).equals(fresh.get(key));
            }
            if (held && skippedLogged.add("skipped " + species + " " + part.name())) {
                com.antcolonies.ColonyFrameworkMod.LOGGER.info("[parts] a saved {} colony held data for the part {}, which its species file no longer lists: skipped",
                        species, part.name());
            }
        }
    }
}
