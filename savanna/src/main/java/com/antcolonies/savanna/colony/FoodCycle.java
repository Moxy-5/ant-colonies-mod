package com.antcolonies.savanna.colony;

import java.util.Set;
import java.util.UUID;

import com.antcolonies.colony.Colony;
import com.antcolonies.colony.RoyalLineage;
import com.antcolonies.savanna.SavannaSpecies;
import com.antcolonies.savanna.sandbox.TermiteSandboxSession;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;

/** Saved opt-in for the Phase 5 experiment, not a change to ordinary Macrotermes. */
public final class FoodCycle {
    private static final String KEY = "foodCycleTrial";
    private static final int FORMAT = 1;
    private static final String FIRST_COMB = Colony.LINEAGE_FIRST_COMB_KEY;
    private @org.jetbrains.annotations.Nullable Phase8StarterGarden starterGarden;
    private final Colony colony;
    private int mode; // 0 absent, 1 original processing control, 2 delayed worker processing
    private final Nutrition nutrition;
    private final Phase8Development development;
    private @org.jetbrains.annotations.Nullable Phase7Trial.Layout defense;

    // Recruitment is separate from Phase 7 defense. In particular, never infer enrollment
    // from the mere presence of a royal pair, or upgrade a pre-8B.5 save on its first tick.
    private static final String GUARDS = "phase8GuardDemand";
    private static final int GUARDS_FORMAT = 1;
    private @org.jetbrains.annotations.Nullable UUID guardArena;

    // For the first household, arena == parent. Its neighbour has a distinct prefix
    // under the very same save-specific suffix. A ledger need not exist at tick zero.
    private static boolean sameFlightFamily(UUID parent, UUID arena) {
        return parent.version() == 8 && arena.version() == 8
                && parent.getLeastSignificantBits() == arena.getLeastSignificantBits();
    }

    public static void enableFlightGuards(ServerLevel level, Colony parent, UUID arena) {
        var part = of(parent);
        if (part == null || !part.eligible() || part.mode != 1 || part.defense != null || part.guardArena != null
                || !Phase8Trial.active(parent) || parent.royalLineage().orElseThrow().birth() != null
                || !sameFlightFamily(parent.getId(), arena)
                || !arena.equals(TermiteSandboxSession.get(level).flightArenaFor(level, parent)))
            throw new IllegalStateException("Guard demand needs a new 8B flight parent");
        part.guardArena = arena;
    }

    // Saved path validation runs while the session and bodies may not yet be loaded.
    static boolean hasGuardPath(Colony parent) {
        var part = of(parent);
        return part != null && part.guardArena != null && Phase8Trial.active(parent);
    }

    /** During load, do not attach a tagged household to the wrong scene or create a contradictory ledger. */
    public static boolean guardScopeMatches(Colony parent, @org.jetbrains.annotations.Nullable UUID flight) {
        var part = of(parent);
        return part == null || part.guardArena == null || part.guardArena.equals(flight);
    }

    // Only the currently registered household in its exact flight scene may allocate a new path.
    static boolean flightGuards(ServerLevel level, Colony parent) {
        var part = of(parent);
        return part != null && part.guardArena != null && level.getServer().isSameThread()
                && part.guardArena.equals(TermiteSandboxSession.get(level).flightArenaFor(level, parent));
    }

    Phase7Trial.Layout defenseLayout() { return defense; }

    boolean defenseSurvey() { return defense != null && mode != 0 && eligible(); }

    void enableDefense(Phase7Trial.Layout layout) {
        if (guardArena != null || defense != null && defense != layout) {
            throw new IllegalStateException("Start a fresh defense scene to change its layout");
        }
        defense = layout;
    }

    FoodCycle(Colony colony) {
        this.colony = colony;
        this.nutrition = new Nutrition(colony);
        this.development = new Phase8Development(colony);
    }

    @org.jetbrains.annotations.Nullable
    static Phase8Development development(Colony colony) {
        var food = of(colony);
        return food == null ? null : food.development;
    }

    static @org.jetbrains.annotations.Nullable Phase8StarterGarden starterGarden(Colony colony) {
        var part = of(colony);
        return part == null ? null : part.starterGarden;
    }

    static Phase8StarterGarden startGarden(Colony colony, com.antcolonies.colony.RoyalLineage.BirthOrigin birth) {
        var part = of(colony);
        if (part == null || part.mode != 2) throw new IllegalStateException("No daughter garden mode");
        if (part.starterGarden == null) part.starterGarden = Phase8StarterGarden.dormant(birth);
        return part.starterGarden;
    }

    void tickDevelopment(ServerLevel level) { development.tickNear(level); }
    void tickDevelopmentAway(ServerLevel level) { development.tickAway(level); }

    Nutrition nutrition() { return nutrition; }

    public static Nutrition nutrition(Colony colony) {
        var part = of(colony);
        return part == null ? null : part.nutrition;
    }

    private static FoodCycle of(Colony colony) {
        return colony == null ? null : colony.part(SavannaParts.FOOD_CYCLE).orElse(null);
    }

    public static boolean active(Colony colony) {
        var part = of(colony);
        return part != null && part.mode != 0;
    }

    public static void enable(Colony colony) { enable(colony, 1); }

    public static void enableProcessing(Colony colony) { enable(colony, 2); }

    private static void enable(Colony colony, int mode) {
        var part = of(colony);
        if (part == null || !part.eligible())
            throw new IllegalStateException("The food cycle needs a supported Macrotermes trial");
        if (part.mode != 0 && part.mode != mode)
            throw new IllegalStateException("Start a fresh trial to change processing mode");
        part.mode = mode;
    }

    public static boolean processing(Colony colony) {
        var part = of(colony);
        return part != null && part.mode == 2;
    }

    public static int acceptedHarvestBroodMeals(Colony colony) {
        var part = of(colony);
        return part == null ? 0 : part.nutrition.harvestedBroodMeals();
    }

    public static boolean hasAcceptedHarvestBroodMeal(Colony colony) {
        return acceptedHarvestBroodMeals(colony) > 0;
    }

    /** Provisional: proved real harvest-fed brood and still has an edible reserve. */
    public static boolean gardenCanSupportRecruitment(Colony colony, ServerLevel level) {
        return active(colony) && hasAcceptedHarvestBroodMeal(colony) && colony.nurseFood().counted(level) > 0;
    }

    private boolean eligible() {
        return colony.version() == SavannaParts.TERMITE_TRIAL && SavannaSpecies.MACROTERMES.equals(colony.getSpecies());
    }

    void save(CompoundTag colonyTag) {
        Phase7Trial.save(colony, colonyTag, defense);
        if (mode != 0) {
            var tag = new CompoundTag();
            tag.putInt("format", FORMAT);
            tag.putInt("mode", mode);
            nutrition.save(tag);
            development.save(tag);
            if (guardArena != null) {
                var guards = new CompoundTag();
                guards.putInt("format", GUARDS_FORMAT);
                guards.putUUID("owner", colony.getId());
                guards.putLong("site", colony.getCenter().asLong());
                guards.putUUID("arena", guardArena);
                tag.put(GUARDS, guards);
            }
            if (starterGarden != null) tag.put(FIRST_COMB, starterGarden.save());
            colonyTag.put(KEY, tag);
        }
    }

    void load(CompoundTag colonyTag) {
        mode = 0;
        defense = null;
        guardArena = null;
        starterGarden = null;
        var raw = colonyTag.get(KEY);
        if (raw == null) {
            if (colonyTag.contains(com.antcolonies.colony.RoyalLineage.KEY)) {
                throw new IllegalArgumentException("Phase 8 missing its food trial companion");
            }
            Phase7Trial.load(colony, colonyTag, false);
            return;
        }
        if (!(raw instanceof CompoundTag tag)) throw new IllegalArgumentException("Malformed " + KEY);
        if (tag.getAllKeys().stream().anyMatch(key -> key.startsWith(FIRST_COMB) && !key.equals(FIRST_COMB)))
            throw new IllegalArgumentException("Unsupported first-comb companion for " + colony.getId());
        int saved = tag.getInt("mode");
        if (!eligible() || !tag.contains("format", Tag.TAG_INT) || tag.getInt("format") != FORMAT
                || !tag.contains("mode", Tag.TAG_INT) || saved < 1 || saved > 2) {
            // ColonyManager will retain the whole compound, not a half-live colony with
            // stale phases and bed provenance discarded by its ordinary ticks.
            throw new IllegalArgumentException("Unsupported " + KEY + " for colony " + colony.getId());
        }
        mode = saved;
        defense = Phase7Trial.load(colony, colonyTag, true);
        nutrition.load(tag);
        if (tag.contains(FIRST_COMB)) {
            var lineage = colonyTag.getCompound(com.antcolonies.colony.RoyalLineage.KEY);
            if (mode != 2 || !lineage.contains("birth", Tag.TAG_COMPOUND))
                throw new IllegalArgumentException("First comb without an exact daughter birth");
            starterGarden = Phase8StarterGarden.load(tag.get(FIRST_COMB));
        }
        development.load(colonyTag, tag);
        if (tag.getAllKeys().stream().anyMatch(key -> key.startsWith(GUARDS) && !key.equals(GUARDS)))
            throw new IllegalArgumentException("Unsupported flight guard companion");
        if (tag.contains(GUARDS)) {
            var guards = tag.getCompound(GUARDS);
            var lineage = colonyTag.getCompound(RoyalLineage.KEY);
            var developmentData = tag.getCompound("lineageDevelopment");
            if (mode != 1 || defense != null || !colonyTag.contains(RoyalLineage.KEY, Tag.TAG_COMPOUND)
                    || lineage.contains("birth") || !guards.getAllKeys().equals(Set.of("format", "owner", "site", "arena"))
                    || !guards.contains("format", Tag.TAG_INT) || guards.getInt("format") != GUARDS_FORMAT
                    || !guards.hasUUID("owner") || !guards.getUUID("owner").equals(colony.getId())
                    || !guards.contains("site", Tag.TAG_LONG) || guards.getLong("site") != colony.getCenter().asLong()
                    || !guards.hasUUID("arena") || !sameFlightFamily(colony.getId(), guards.getUUID("arena"))
                    || developmentData.contains("departures")
                        && !guards.getUUID("arena").equals(developmentData.getCompound("departures").getUUID("arena")))
                throw new IllegalArgumentException("Unmatched flight guard companion for " + colony.getId());
            guardArena = guards.getUUID("arena");
        }
    }
}
