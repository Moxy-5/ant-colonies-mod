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
        // The legs: climbing, crawling through termite tunnels, reloads of climbing insects, the Matabele up a pillar.
        TestFilter.addCategory("legs", TermiteClimbingTests.class, TermiteTunnelTests.class, TermitePassageTests.class, MatabeleTests.class, LegsTests.class);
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
        // Soldiers and the alarm; the fights (M8 step 2).
        TestFilter.addCategory("soldiers", TermiteSoldierTests.class, TermiteAlarmTests.class, MatabeleFightTests.class, TermiteRaidDefenceTests.class,
                MatabeleDefenceTests.class);
        // The Matabele raids (M8 step 3): the scouts, then the raids; and the raid rewrite's whole-chain tests (step 2 of
        // docs/plans/raid-rewrite.md, written before the new raid; in this category and in full runs since step 3 built it).
        TestFilter.addCategory("raids", MatabeleRaidTests.class, MatabeleRaidChainTests.class);
        // The colony: founding, jobs by age, the virtual population, neighbours.
        TestFilter.addCategory("colony", TermiteTests.class, TermiteEggTests.class, TermiteJobsByAgeTests.class, TermitePopulationTests.class,
                TermiteNeighbourTests.class, MatabeleColonyTests.class, MatabeleNestTests.class, MatabeleFoodTests.class,
                MatabeleNewLandTests.class, IdleTests.class, TermiteNestLifeTests.class);
        TestFilter.addCategory("termitesandbox", TermiteForkSceneTests.class, TermiteSandboxResetTests.class);
        // Colonies that live while the player is away: the termites' life while away; the Matabele raids out of sight (M8 step 3f).
        TestFilter.addCategory("away", TermiteAwayTests.class, MatabeleAwayTests.class);
        // Hills and uneven ground: the side tunnels, the mound on a slope.
        TestFilter.addCategory("hills", TermiteHillTests.class);
        // The body (the animation engine): what the server decides about how a termite holds itself.
        TestFilter.addCategory("body", TermiteBodyTests.class, MatabeleBodyTests.class);
        // The giant savanna trees (M7.5): their blocks, shapes, growth and fall.
        TestFilter.addCategory("trees", TreeTests.class, TreeGrowthTests.class, NewAcaciaTests.class, TrunkRingsTests.class,
                TreeHoleTests.class);
        // The raid test bench's replays (round 2, B3): saved reports put back and run again (ReplayTests, one test each).
        TestFilter.addCategory("replays", ReplayTests.class);
        TestFilter.addCategoryPrefix("replays", "replay_");
        // Performance (only when named, never in a full run).
        // big savannas in normal worlds (2026-11-06): biome maps measured against the agreed size and rarity
        // River life (M9): the algae on the bed, later the fish.
        TestFilter.addCategory("river", RiverLifeTests.class, RiverPlantTests.class);
        TestFilter.addCategory("river", BullSharkTests.class);      // the bull shark (2026-11-22)
        TestFilter.addCategory("river", GiantWaterBugTests.class);  // the giant water bug (2026-12-10)
        // Savanna mud (docs/plans/savanna-mud.md): sinking, drag, walking out, wetting and drying.
        TestFilter.addCategory("mud", MudTests.class);
        // The animal life kit (M9, docs/plans/animal-life-cycle.md): sex, age, own size, saving, breeding later.
        TestFilter.addCategory("life", AnimalLifeTests.class);
        // Savanna land animals (M9; docs/plans/buffalo.md): the Cape buffalo's herds, day, temper and paces.
        TestFilter.addCategory("land", BuffaloTests.class);
        TestFilter.addCategory("land", LionTests.class);
        TestFilter.addCategory("land", LionHuntTests.class);
        TestFilter.addCategory("land", ScrubHareTests.class);     // the scrub hare (2026-11-28)
        TestFilter.addCategory("land", MartialEagleTests.class);  // the martial eagle and its swoop on the hare (2026-11-29)
        TestFilter.addCategory("land", EagleNestTests.class);     // its nest, egg and chick (2026-11-30)
        TestFilter.addCategory("land", RockPythonTests.class);    // the African rock python (2026-12-02)
        TestFilter.addCategory("land", WarthogTests.class);       // the warthog (2026-12-03)
        TestFilter.addCategory("land", WarthogBirthTests.class);  // warthog births (2026-12-10)
        TestFilter.addCategory("land", PythonHuntTests.class);    // the rock python's hunt (2026-12-10)
        TestFilter.addCategory("land", WarthogBurrowTests.class); // the warthog's burrow (2026-12-03)
        TestFilter.addCategory("land", SmallCreatureTests.class); // the King Baboon spider and three prey insects (2026-12-03)
        TestFilter.addCategory("land", SavannaLocustTests.class); // the savanna locust (2026-12-08)
        TestFilter.addCategory("land", RhinocerosBeetleTests.class); // the rhinoceros beetle (2026-12-08)
        TestFilter.addCategory("land", DragonflyTests.class);     // the dragonfly (2026-12-09)
        TestFilter.addCategory("land", DeathsHeadHawkMothTests.class);   // the death's-head hawk moth (2026-12-09)
        TestFilter.addCategory("land", RootTrapTests.class);      // every land animal past a root step on a block (2026-12-04, BUGS 567)
        TestFilter.addCategory("land", ImpalaTests.class);        // the impala (2026-12-04)
        TestFilter.addCategory("land", LeopardTortoiseTests.class);   // the leopard tortoise (2026-12-10)
        TestFilter.addCategory("land", HoneyBadgerTests.class);       // the honey badger (2026-12-12)
        TestFilter.addCategory("land", SpiderBurrowTests.class);  // the spider's burrow (2026-12-03)
        TestFilter.addCategory("land", SpiderHuntTests.class);    // the spider's hunt (2026-12-04)
        TestFilter.addCategory("land", SpiderDigTests.class);     // the spider's dig, its blocks (2026-12-05)
        TestFilter.addCategory("land", RaisinBushTests.class);    // the raisin bush (2026-12-06)
        TestFilter.addCategory("land", LilyTests.class);          // the savanna lilies (2026-12-06)
        TestFilter.addCategory("land", WoodlandPlantTests.class); // the woodland flowers and bushes (2026-12-07)
        // The honey bees (docs/plans/honey-bees-game.md): the hives as blocks (stage 1, 2026-12-08).
        TestFilter.addCategory("bees", HiveTests.class);
        TestFilter.addCategory("bees", HoneyBeeTests.class);
        TestFilter.addCategory("bees", HiveDefenceTests.class);
        TestFilter.addCategory("bees", HiveHarvestTests.class);
        TestFilter.addCategory("bees", HiveSwarmTests.class);     // swarming and leaving (stage 6)
        TestFilter.addCategory("bees", WildHiveTests.class);      // wild hives in new land (stage 7)
        TestFilter.addCategory("worldgen", SavannaWorldTests.class, SavannaLoadingTests.class);
        TestFilter.addCategory("ground", DryGroundTests.class);     // the dry savanna's ground (the drylands, step 2, 2026-12-12)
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
