package com.antcolonies.savanna.gametest;

import com.antcolonies.gametest.AwayKit;
import com.antcolonies.gametest.TestAnts;
import com.antcolonies.gametest.TestFilter;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

import com.antcolonies.colony.Brood;
import com.antcolonies.colony.Caste;
import com.antcolonies.colony.ColonyHooks;
import com.antcolonies.savanna.colony.Mound;
import com.antcolonies.savanna.colony.SavannaParts;
import com.antcolonies.savanna.entity.TermiteSoldierEntity;
import com.antcolonies.savanna.entity.TermiteKingEntity;
import com.antcolonies.savanna.entity.TermiteWorkerEntity;
import com.antcolonies.savanna.registry.SavannaBlocks;
import com.antcolonies.savanna.registry.SavannaEntities;
import com.antcolonies.savanna.SavannaSpecies;
import com.antcolonies.species.SpeciesBodies;

import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.Entity;

/**
 * The savanna's game tests (the split, step S4): its test classes in their categories, its own checks of every colony's
 * parts, and its lone insects for a test to walk around by hand.
 */
public final class SavannaTests {
    private SavannaTests() {
    }

    /** Signs up the savanna's tests (once, from {@code SavannaMod}). */
    public static void signUp() {
        // The categories, broad to narrow (the user, 2026-12-19). A change runs the narrowest one that covers it: a new
        // animal its own category, never the whole of "land". The list for people is in docs/TESTING.md.
        TestFilter.addGroup("colonies", "legs", "body", "mound", "termitefood", "soldiers", "raids", "colony", "away", "hills", "replays");
        TestFilter.addGroup("animals", "land", "insects", "river", "bees", "life");
        TestFilter.addGroup("land", "buffalo", "lion", "hare", "eagle", "python", "warthog", "impala", "gemsbok", "cheetah", "hyena", "elephant", "vulture", "tortoise", "badger", "routes");
        TestFilter.addGroup("insects", "spider", "locust", "beetle", "dragonfly", "singers", "moth");
        TestFilter.addGroup("river", "riverlife", "shark", "waterbug", "riverplants");
        TestFilter.addGroup("bees", "hives", "honeybees", "hivedefence", "harvest", "swarms", "wildhives");
        TestFilter.addGroup("plants", "trees", "flowers");
        TestFilter.addGroup("trees", "treelife", "acacia", "treeholes", "shepherd", "steppetrees", "rivertrees", "mopane");
        TestFilter.addGroup("flowers", "raisin", "lilies", "woodland", "thorns", "finds", "steppeflora", "riverplants");
        TestFilter.addGroup("world", "lands", "worldgen", "landedge", "landsaving", "speed", "highland", "ground", "mud");
        TestFilter.addGroup("ground", "dryground", "kopje", "wind", "air");

        // --- colonies: the termites and the Matabele ants ---
        // The legs: climbing, crawling through termite tunnels, reloads of climbing insects, the Matabele up a pillar.
        TestFilter.addCategory("legs", TermiteClimbingTests.class, TermiteTunnelTests.class, TermitePassageTests.class, MatabeleTests.class, LegsTests.class);
        // The body (the animation engine): what the server decides about how a termite holds itself.
        TestFilter.addCategory("body", TermiteBodyTests.class, MatabeleBodyTests.class);
        // The termite mound: its blocks, the cathedral, doorways and chimney mouths, mending the nest.
        TestFilter.addCategory("mound", TermiteMoundTests.class, TermiteCathedralTests.class, TermiteRepairTests.class, TermiteNewLandTests.class);
        // Termite food: foraging and its holes, the garden, new holes, dead wood, runways, bare patches, mushrooms.
        TestFilter.addCategory("termitefood", TermiteFoodTests.class, TermiteForagingTests.class, TermiteNewHoleTests.class,
                TermiteRunwayTests.class, TermiteBarePatchTests.class, TermitomycesTests.class);
        TestFilter.addCategory("phase5garden", Phase5GardenTests.class);
        TestFilter.addCategory("phase5nutrition", TermiteNutritionTests.class);
        TestFilter.addCategory("phase5player", TermiteFoodSceneTests.class);
        TestFilter.addCategory("phase5recruit", Phase5RecruitmentTests.class, Phase5NursedMinorTests.class);
        TestFilter.addCategory("phase5scope", Phase5ScopeTests.class);
        TestFilter.addCategory("phase7defense", Phase7ScopeTests.class, Phase7GuardTests.class, Phase7AlarmTests.class,
                Phase7RetreatBaselineTests.class, Phase7PhysicalRetreatTests.class, Phase7SoldierDevelopmentTests.class,
                Phase7MixedScopeTests.class, Phase7CathedralDefenseTests.class, Phase7IncidentReplayTests.class,
                com.antcolonies.savanna.sandbox.Phase7DefenseSceneTests.class);
        TestFilter.addCategory("phase7raid", com.antcolonies.savanna.sandbox.Phase7RaidReplayTests.class);
        TestFilter.addCategory("phase7majorreplay", Phase7MajorReplayTests.class);
        TestFilter.addCategory("phase7performance", com.antcolonies.savanna.sandbox.Phase7WorkloadTests.class);
        TestFilter.skipInFullRuns("stressPhase7DefenseWorkload");
        TestFilter.addCategory("phase6player", com.antcolonies.savanna.sandbox.TermiteGrowthSceneTests.class,
                com.antcolonies.savanna.sandbox.TermiteGrowthShelterTests.class);
        TestFilter.addCategory("phase6build", Phase6MoundBuildTests.class);
        TestFilter.addCategory("phase6geometry", Phase6CathedralGeometryTests.class);
        TestFilter.addCategory("phase6nest", Phase6NestExcavationTests.class);
        TestFilter.addCategory("phase6scope", Phase6QuarantineTests.class);
        TestFilter.addCategory("phase6perf", Phase6WorkloadTests.class);
        TestFilter.skipInFullRuns("phase6PerfOriginal");
        TestFilter.skipInFullRuns("phase6PerfCathedral");
        TestFilter.addCategory("phase6replay", Phase6RouteReplayTests.class);
        TestFilter.skipInFullRuns("stressPhase6RouteRestart");
        // The longest test (about 13 minutes, 2026-11-23, the user's rule): out of full runs, checked by its category's
        // run (termitefood) when a change touches termite foraging or its holes.
        TestFilter.skipInFullRuns("termitesOpenTheirForagingHolesAtNightAndPlugThemByDay");
        // Soldiers and the alarm; the fights.
        TestFilter.addCategory("soldiers", TermiteSoldierTests.class, TermiteAlarmTests.class, MatabeleFightTests.class, TermiteRaidDefenceTests.class,
                MatabeleDefenceTests.class);
        // The Matabele raids: the scouts, the raids, the whole-chain tests.
        TestFilter.addCategory("raids", MatabeleRaidTests.class, MatabeleRaidChainTests.class);
        // The colony: founding, jobs by age, the virtual population, neighbours.
        TestFilter.addCategory("colony", TermiteTests.class, TermiteEggTests.class, TermiteJobsByAgeTests.class, TermitePopulationTests.class,
                TermiteNeighbourTests.class, MatabeleColonyTests.class, MatabeleNestTests.class, MatabeleFoodTests.class,
                MatabeleNewLandTests.class, IdleTests.class, TermiteNestLifeTests.class);
        TestFilter.addCategory("termitesandbox", TermiteForkSceneTests.class, TermiteSandboxResetTests.class);
        // Colonies that live while the player is away.
        TestFilter.addCategory("away", TermiteAwayTests.class, MatabeleAwayTests.class);
        // Hills and uneven ground: the side tunnels, the mound on a slope.
        TestFilter.addCategory("hills", TermiteHillTests.class);
        // The raid test bench's replays: saved reports put back and run again (ReplayTests, one test each).
        TestFilter.addCategory("replays", ReplayTests.class);
        TestFilter.addCategoryPrefix("replays", "replay_");

        // --- animals: the land animals, one category each ---
        TestFilter.addCategory("buffalo", BuffaloTests.class);
        TestFilter.addCategory("lion", LionTests.class, LionHuntTests.class, LionAmbushTests.class);
        TestFilter.addCategory("hare", ScrubHareTests.class);
        TestFilter.addCategory("eagle", MartialEagleTests.class, EagleNestTests.class, EaglePreyTests.class,
                EagleTreeTests.class);
        TestFilter.addCategory("python", RockPythonTests.class, PythonHuntTests.class);
        TestFilter.addCategory("warthog", WarthogTests.class, WarthogBirthTests.class, WarthogBurrowTests.class);
        TestFilter.addCategory("impala", ImpalaTests.class);
        TestFilter.addCategory("gemsbok", GemsbokTests.class);
        TestFilter.addCategory("cheetah", CheetahTests.class);
        TestFilter.addCategory("vulture", VultureTests.class);
        TestFilter.addCategory("hyena", SpottedHyenaTests.class);
        TestFilter.addCategory("elephant", ElephantTests.class);
        TestFilter.addCategory("tortoise", LeopardTortoiseTests.class);
        TestFilter.addCategory("badger", HoneyBadgerTests.class);
        // Every land animal's routes past a root step on a raised block (BUGS 567): run it when the shared route
        // reading (animal/TrueFloors) changes.
        TestFilter.addCategory("routes", RootTrapTests.class);

        // --- animals: the insects and the spider ---
        TestFilter.addCategory("spider", SmallCreatureTests.class, SpiderBurrowTests.class, SpiderHuntTests.class, SpiderDigTests.class);
        TestFilter.addCategory("locust", SavannaLocustTests.class);
        TestFilter.addCategory("beetle", RhinocerosBeetleTests.class);
        TestFilter.addCategory("dragonfly", DragonflyTests.class);
        TestFilter.addCategory("singers", SingingInsectTests.class);   // the cicada and the field cricket
        TestFilter.addCategory("moth", DeathsHeadHawkMothTests.class);

        // --- animals: river life ---
        // The river's own class holds every older river animal; the narrow categories pick one animal's tests out of it.
        TestFilter.addCategory("riverlife", RiverLifeTests.class);
        TestFilter.addCategoryNames("otter", RiverLifeTests.class, "otter");
        TestFilter.addCategoryNames("hippo", RiverLifeTests.class, "hippo");
        TestFilter.addCategoryNames("crocodile", RiverLifeTests.class, "crocodile");
        TestFilter.addCategoryNames("monitor", RiverLifeTests.class, "monitor");
        TestFilter.addCategoryNames("crab", RiverLifeTests.class, "crab", "snail");
        TestFilter.addCategoryNames("fish", RiverLifeTests.class, "tilapia", "catfish", "barb", "fish", "algae");
        TestFilter.addCategory("shark", BullSharkTests.class);
        TestFilter.addCategory("waterbug", GiantWaterBugTests.class);

        // --- animals: the honey bees ---
        TestFilter.addCategory("hives", HiveTests.class);              // the hives as blocks
        TestFilter.addCategory("honeybees", HoneyBeeTests.class);      // the real bees
        TestFilter.addCategory("hivedefence", HiveDefenceTests.class);
        TestFilter.addCategory("harvest", HiveHarvestTests.class);     // smoke and the harvest
        TestFilter.addCategory("swarms", HiveSwarmTests.class);        // swarming and leaving
        TestFilter.addCategory("wildhives", WildHiveTests.class);      // wild hives in new land

        // --- animals: the shared life kit (sex, age, own size, saving) ---
        TestFilter.addCategory("life", AnimalLifeTests.class);

        // --- plants: the trees ---
        TestFilter.addCategory("treelife", TreeTests.class, TreeGrowthTests.class, DeadTreeTests.class);   // blocks, shapes, growth, fall
        TestFilter.addCategory("acacia", NewAcaciaTests.class, TrunkRingsTests.class);
        TestFilter.addCategory("treeholes", TreeHoleTests.class);
        TestFilter.addCategory("shepherd", ShepherdTreeTests.class);
        TestFilter.addCategory("steppetrees", SteppeTreeTests.class);
        TestFilter.addCategory("rivertrees", RiverTreeTests.class);
        TestFilter.addCategory("mopane", MopaneTests.class);

        // --- plants: the bushes, flowers and small plants ---
        TestFilter.addCategory("raisin", RaisinBushTests.class);
        TestFilter.addCategory("lilies", LilyTests.class);
        TestFilter.addCategory("woodland", WoodlandPlantTests.class);
        TestFilter.addCategory("thorns", ThornBushTests.class);        // the thorn bushes and the flame lily
        TestFilter.addCategory("finds", ThornveldFindTests.class);     // melons, devil's claws, truffles
        TestFilter.addCategory("steppeflora", SteppeFloraTests.class);
        TestFilter.addCategory("riverplants", RiverPlantTests.class);

        // --- world: new land, the ground and its weather ---
        TestFilter.addCategory("lands", LandSharesTests.class);         // which animal lives in which land
        TestFilter.addCategory("worldgen", SavannaWorldTests.class, SavannaLoadingTests.class);
        TestFilter.addCategory("landsaving", LandSavingTests.class);    // a chunk written to the world's files
        TestFilter.addCategory("landedge", LandEdgeTests.class);        // Minecraft's blocks beside land still being made
        TestFilter.addCategory("speed", SpeedTests.class);              // the shortcuts in Minecraft's own work give its answers
        TestFilter.addCategory("highland", HighlandTests.class);
        TestFilter.addCategory("dryground", DryGroundTests.class);
        TestFilter.addCategory("kopje", KopjeTests.class, KopjeCavernTests.class);
        TestFilter.addCategory("wind", TumbleweedTests.class, DustDevilTests.class);
        TestFilter.addCategory("air", ThornveldAirTests.class);
        TestFilter.addCategory("mud", MudTests.class);

        // Performance (only when named, never in a full run).
        TestFilter.addCategory("stress", TermiteStressTests.class, SpawnerCostTests.class);

        AwayKit.addPartsCheck(SavannaTests::partsAreTheSavannas);
    }

    /**
     * The savanna's checks of a colony's parts (every colony saved and loaded in a test, of any species), as they were
     * in the shared away tests before the split: its nurses' food, mound, alarm, king, soldiers, bodies and crust are
     * today's.
     */
    private static void partsAreTheSavannas(GameTestHelper helper, com.antcolonies.colony.Colony colony) {
        // Step 8b: the nurses' food is today's (a fungus garden's nodules first).
        colony.part(SavannaParts.FUNGUS_GARDEN).ifPresent(garden -> helper.assertTrue(colony.nurseFood() == garden,
                "a " + colony.getSpecies() + " colony's nurses' food should be its " + garden.getClass().getSimpleName() + ", not " + colony.nurseFood()));
        // Step 8a: the answers are today's (the mound's own checks).
        helper.assertTrue(colony.buildsMound() == colony.part(SavannaParts.MOUND).map(mound -> mound.numbers() != null).orElse(false)
                && colony.buildsOverNestNow() == colony.part(SavannaParts.MOUND).map(Mound::isActive).orElse(false),
                "a " + colony.getSpecies() + " colony should build a mound exactly when its mound part says so");
        // Step 9a: the answers and sockets are today's (the alarm's troubles, the king beside the queen, the soldiers fed by nurses).
        helper.assertTrue(colony.isAlarmed(helper.getLevel(), colony.getCenter())
                == colony.part(SavannaParts.ALARM).map(alarm -> alarm.keepsIn(helper.getLevel(), colony.getCenter())).orElse(false),
                "a " + colony.getSpecies() + " colony should be alarmed at a place exactly when its alarm feels a foe or a breach there");
        ColonyHooks.CoFounders founder = colony.hooks().first(ColonyHooks.CO_FOUNDERS);
        helper.assertTrue(colony.has(SavannaParts.KING_CARE) == (founder != null)
                && (founder == null || founder.caste().equals(TermiteKingEntity.CASTE)
                        && founder.count() == (colony.part(SavannaParts.KING_CARE).orElseThrow().isAlive() ? 1 : 0)),
                "a " + colony.getSpecies() + " colony's founder beside the queen should be the termite king exactly when it cares for one");
        List<Entity> fed = new ArrayList<>();
        colony.hooks().all(ColonyHooks.CASTES).forEach(castes -> fed.addAll(castes.fedByNurses(helper.getLevel())));
        helper.assertTrue(fed.equals(colony.part(SavannaParts.SOLDIERS).map(soldiers -> soldiers.getSoldiers(helper.getLevel()))
                .orElse(List.of())), "a " + colony.getSpecies() + " colony's nurses should feed exactly its soldiers besides the queen and king");
        // Step 9c: each species' bodies come from its table, as they did when the shared code asked "is this Macrotermes?".
        boolean termites = colony.getSpecies().equals(SavannaSpecies.MACROTERMES);
        SpeciesBodies bodies = SpeciesBodies.of(colony.getSpecies());
        if (termites) {
            helper.assertTrue(bodies.typeFor(Caste.WORKER) == SavannaEntities.TERMITE_WORKER.get()
                    && bodies.corpse().get() == SavannaEntities.TERMITE_CORPSE.get()
                    && bodies.young().get() == SavannaEntities.TERMITE_NYMPH.get(),
                    "a " + colony.getSpecies() + " colony's worker, body and young should be the species' own");
        }
        for (TermiteSoldierEntity.Rank rank : TermiteSoldierEntity.Rank.values()) {
            String caste = rank.caste();
            helper.assertTrue(colony.isOwnCaste(caste) == termites
                    && bodies.typeFor(caste) == (!termites ? null : rank == TermiteSoldierEntity.Rank.MINOR
                            ? SavannaEntities.TERMITE_MINOR_SOLDIER.get() : SavannaEntities.TERMITE_MAJOR_SOLDIER.get())
                    && (!termites || Brood.savedAs(colony, caste).equals(rank.name()) // (saved as before)
                            && Brood.fromSaved(colony, rank.name()).equals(caste)),
                    "a " + colony.getSpecies() + " colony's " + caste + " should be its own caste, body and save word exactly for termites");
        }
        // Step 10: the soldiers' caste numbers as synced and saved before (1 minor, 2 major); a species without, 0.
        for (TermiteSoldierEntity.Rank rank : TermiteSoldierEntity.Rank.values()) {
            helper.assertTrue(colony.casteNumber(rank.caste()) == (termites ? rank.id() : 0)
                    && Objects.equals(colony.casteOfNumber(rank.id()), termites ? rank.caste() : null),
                    "a " + colony.getSpecies() + " colony's " + rank.caste() + " number should be " + (termites ? rank.id() : 0)
                            + ", not " + colony.casteNumber(rank.caste()));
        }
        // Step 9c: the crust a colony plasters with is the mud crust, for the species that build a mound.
        helper.assertTrue(colony.hooks().first(ColonyHooks.CRUST) == (colony.has(SavannaParts.MOUND) ? SavannaBlocks.MUD_CRUST.get() : null),
                "a " + colony.getSpecies() + " colony should plaster with the mud crust exactly when it builds a mound");
    }

    /** A termite worker with no mind of its own and no colony, for a test to walk around by hand ({@link TestAnts#lone}). */
    static TermiteWorkerEntity loneTermite(GameTestHelper helper, int x, int y, int z) {
        return TestAnts.lone(helper, SavannaEntities.TERMITE_WORKER.get(), x, y, z);
    }

    /** A termite soldier of this kind with no colony, with its own mind (it wanders, drums when told), for a test to watch. */
    static TermiteSoldierEntity loneSoldier(GameTestHelper helper, boolean major, int x, int y, int z) {
        return TestAnts.loneWithAMind(helper, major ? SavannaEntities.TERMITE_MAJOR_SOLDIER.get() : SavannaEntities.TERMITE_MINOR_SOLDIER.get(), x, y, z);
    }
}
