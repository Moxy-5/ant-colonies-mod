package com.antcolonies.savanna.sandbox;

import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import com.antcolonies.colony.Colony;
import com.antcolonies.colony.LineageBrood.Sex;
import com.antcolonies.colony.RoyalLineage;
import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.colony.Alarm;
import com.antcolonies.savanna.colony.Phase8DepartureAuthority;
import com.antcolonies.savanna.colony.Phase8DepartureLedger;
import com.antcolonies.savanna.colony.Phase8Development;
import com.antcolonies.savanna.colony.Phase8FlankTrial;
import com.antcolonies.savanna.colony.Phase8FlightClock;
import com.antcolonies.savanna.colony.Phase8FlightProgress;
import com.antcolonies.savanna.colony.Phase8FlightProgress.Stage;
import com.antcolonies.savanna.colony.SavannaParts;
import com.antcolonies.savanna.entity.TermiteAlateEntity;
import com.antcolonies.savanna.entity.TermiteAlateEntity.AdultLook;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Exact-name opt-ins, each in a new disposable JVM. An observation finishing is not a successful flight. */
@GameTestHolder(SavannaMod.MODID)
@PrefixGameTestTemplate(false)
public final class Phase8MilestoneTests {
    private Phase8MilestoneTests() {}

    @GameTest(template = "arena", batch = "p8_both_native", timeoutTicks = 34_000, skyAccess = true)
    public static void stressPhase8BothSexesSurviveLanding(GameTestHelper h) {
        new Run(h, "stock-one", Goal.BOTH).start();
    }

    @GameTest(template = "arena", batch = "p8_late_supply", timeoutTicks = 34_000, skyAccess = true)
    public static void stressPhase8BothSexesLateSupply(GameTestHelper h) {
        new Run(h, "late-one", Goal.BOTH).start();
    }

    @GameTest(template = "arena", batch = "p8_negative_female", timeoutTicks = 34_000, skyAccess = true)
    public static void stressPhase8FemaleOnlyAndLandingLoss(GameTestHelper h) {
        new Run(h, "stock-one", Goal.LOSS).start();
    }

    @GameTest(template = "arena", batch = "p8_full_spell", timeoutTicks = 62_000, skyAccess = true)
    public static void stressPhase8ObserveFullSpell(GameTestHelper h) {
        new Run(h, System.getenv("P8_FLIGHT_MODE"), Goal.OBSERVE).start();
    }

    @GameTest(template = "arena", batch = "p8_family", timeoutTicks = 152_000, skyAccess = true)
    public static void stressPhase8ContinuousFamily(GameTestHelper h) {
        new Run(h, System.getenv("P8_FLIGHT_MODE"), Goal.FAMILY).start();
    }

    @GameTest(template = "arena", batch = "p8_flight_read", timeoutTicks = 220, skyAccess = true)
    public static void phase8FlightStatusIsPassive(GameTestHelper h) {
        var level = h.getLevel();
        var session = TermiteSandboxSession.get(level);
        session.startLineage(level, h.absolutePos(new BlockPos(32, 30, 24)), TermiteSandboxSession.Kind.LINEAGE_FLIGHT_PAIR);
        session.prepareRetainedPair(level, false);
        session.prepareFlightWeather(level);
        h.runAfterDelay(25, () -> {
            var host = session.activeFlight();
            var parents = host.parents(level);
            var before = session.save(new net.minecraft.nbt.CompoundTag(), level.registryAccess());
            var state = parents.stream().map(Colony::save).toList();
            var result = session.status(level);
            h.assertTrue(result.contains("HOME F/M 1/1") && result.contains("HOME F/M 0/0")
                    && result.contains("issued F/M 0/0") && result.contains("free departure slots 32")
                    && result.contains("HOME history left 2046") && result.contains("HOME history left 2048")
                    && session.status(level).equals(result)
                    && before.equals(session.save(new net.minecraft.nbt.CompoundTag(), level.registryAccess()))
                    && state.equals(parents.stream().map(Colony::save).toList()),
                    "Reading the flight status moved a clock, owner or count: " + result);
            SavannaMod.LOGGER.info("[p8-read] unchanged session and both households: {}", result);
            h.succeed();
        });
    }

    /** Grounded by construction. This checks only native excavation beyond an actual staged contact. */
    @GameTest(template = "arena", batch = "p8_native_excavate", timeoutTicks = 30_000, skyAccess = true)
    public static void stressPhase8NativeExcavationFromContact(GameTestHelper h) {
        Phase8LiveBindingFixture.observeExcavation(h);
    }

    @GameTest(template = "arena", batch = "p8_mid_burst", timeoutTicks = 34_000, skyAccess = true)
    public static void stressPhase8InterruptAfterLaunch(GameTestHelper h) {
        new Run(h, "midburst-one", Goal.INTERRUPT).start();
    }

    enum Goal { BOTH, LOSS, OBSERVE, FAMILY, INTERRUPT }

    /** Exact live entity identity plus the active receipt. An unloaded or removed one is not proven alive. */
    static boolean liveShed(ServerLevel level, TermiteAlateEntity original, Sex expected, long firstSeen) {
        if (firstSeen < 0 || original.sex() != expected || level.getEntity(original.getUUID()) != original
                || !original.isAlive() || original.adultLook() != AdultLook.SHED) return false;
        var row = Phase8Development.departedBody(level, original);
        return row != null && row.grounded() && row.progress().shedAt() >= firstSeen - 1
                && row.progress().shedAt() <= firstSeen && row.progress().member().equals(original.getUUID())
                && row.progress().natal().equals(original.natal()) && row.progress().sex() == expected;
    }

    static final class Track {
        final TermiteAlateEntity body;
        final Sex sex;
        final UUID natal;
        final Set<BlockPos> cells = new HashSet<>();
        BlockPos previous;
        Phase8FlightProgress first;
        Stage stage;
        boolean crossed, survived;
        long landed = -1;
        int returns, looseTicks, withinReach, missing;
        double nearest = Double.POSITIVE_INFINITY;

        Track(TermiteAlateEntity body) {
            this.body = body;
            sex = body.sex();
            natal = body.natal();
        }

        void loose(List<Track> others) {
            looseTicks++;
            var here = body.blockPosition();
            if (!here.equals(previous) && !cells.add(here)) returns++;
            previous = here;
            double closest = Double.POSITIVE_INFINITY;
            for (var other : others) if (other.sex != sex)
                closest = Math.min(closest, body.distanceToSqr(other.body));
            nearest = Math.min(nearest, closest);
            if (closest <= .65 * .65) withinReach++;
        }
    }

    private static final class Run {
        private static final Set<Long> BOUNDARIES = Set.of(0L, 24000L, 24001L, 25200L, 25201L, 27001L,
                36200L, 36201L, 37201L, 49200L, 49201L, 51001L, 60200L, 60201L, 61201L);
        final GameTestHelper h;
        final ServerLevel level;
        final TermiteSandboxSession session;
        final Phase8FlightScene host;
        final List<Colony> parents;
        final Map<UUID, Track> watched = new LinkedHashMap<>();
        record Window(UUID parent, long spell) {}
        final Map<Window, Long> burst = new HashMap<>();
        final Phase8FamilyProof family;
        final Goal goal;
        final String mode;
        final String challenge;
        boolean challenged;
        final long began;
        long now, elapsed;

        Run(GameTestHelper h, String mode, Goal goal) {
            challenge = goal == Goal.INTERRUPT ? System.getenv("P8_FLIGHT_INTERRUPT") : "none";
            h.assertTrue(goal != Goal.INTERRUPT || challenge != null && Set.of("alarm", "lost-royal", "clear").contains(challenge),
                    "Choose one P8_FLIGHT_INTERRUPT control");
            h.assertTrue(goal == Goal.INTERRUPT || mode != null && Set.of("stock-one", "stock-two", "late-one", "late-two", "prepared-one", "prepared-two",
                    "cohort-one", "cohort-two", "free-one", "free-two").contains(mode), "Choose one fresh P8_FLIGHT_MODE lane");
            this.h = h;
            this.goal = goal;
            this.mode = mode;
            level = h.getLevel();
            session = TermiteSandboxSession.get(level);
            boolean two = mode.endsWith("-two"), prepared = !mode.startsWith("free-");
            session.startLineage(level, h.absolutePos(new BlockPos(32, 30, 24)), two
                    ? TermiteSandboxSession.Kind.LINEAGE_FLIGHT_PAIR : TermiteSandboxSession.Kind.LINEAGE_FLIGHT);
            host = session.activeFlight();
            parents = host.parents(level);
            began = level.getGameTime();
            h.assertTrue(parents.size() == (two ? 2 : 1), "Missing original household");
            if (prepared) {
                for (int i = 0; i < parents.size(); ++i) session.prepareRetainedPair(level, i == 1);
                if (mode.startsWith("cohort-")) for (var parent : parents) crowd(parent);
                session.prepareFlightWeather(level);
                rememberHome();
                int perParent = mode.startsWith("cohort-") ? 8 : 2;
                h.assertTrue(watched.size() == perParent * parents.size(), "Not all controlled HOME adults registered");
            }
            if (mode.startsWith("stock-"))
                h.runAfterDelay(24000, () -> parents.forEach(c -> Phase8LiveFlightTests.prepareStock(level, c)));
            if (mode.startsWith("late-") || mode.startsWith("cohort-"))
                h.runAfterDelay(24900, () -> parents.forEach(c -> Phase8LiveFlightTests.prepareLateStock(level, c)));
            if (goal == Goal.LOSS) {
                var male = watched.values().stream().filter(t -> t.sex == Sex.MALE).findFirst().orElseThrow().body;
                h.assertTrue(male.hurt(level.damageSources().genericKill(), Float.MAX_VALUE) && !male.isAlive(),
                        "Negative control requires a confirmed male loss before departure");
            }
            family = goal == Goal.FAMILY || goal == Goal.OBSERVE
                    ? new Phase8FamilyProof(h, host, began, goal == Goal.FAMILY) : null;
            SavannaMod.LOGGER.info("[p8-proof] mode={} goal={} start={} seed={} moundSeed={} arena={} parents={} "
                    + "preparedAdultsAndEligibility={} stocked={} maleLoss={} forcedMeet=false",
                    mode, goal, began, level.getSeed(), Phase8Household.SEED, host.id(), session.lineageParents(),
                    prepared, mode.startsWith("stock-") || mode.startsWith("late-") || mode.startsWith("cohort-"),
                    goal == Goal.LOSS);
        }

        /**
         * Separate high-density control. Use unoccupied cells of this parent's two prepared rooms.
         * No starter stock yet, no selected ID, destination, mate, gate, course, contact or claim.
         * The normal trial cap is four of each sex; every actor is a real registered HOME sibling.
         */
        private void crowd(Colony parent) {
            var spaces = java.util.stream.Stream.concat(parent.nest().getHomeChamber(level).room().stream(),
                            parent.nest().getGardens(level).getFirst().room().stream())
                    .distinct().filter(level::isEmptyBlock)
                    .filter(pos -> level.isPositionEntityTicking(pos) && level.getBlockState(pos.below()).isSolidRender(level, pos.below()))
                    .filter(pos -> level.getEntitiesOfClass(LivingEntity.class, new AABB(pos), Entity::isAlive).isEmpty())
                    .limit(6).toList();
            h.assertTrue(spaces.size() == 6, "No room for this separate high-density control");
            for (int i = 0; i < spaces.size(); i += 2) {
                h.assertTrue(Phase8Development.seedHomePairForControlledTrial(level, parent,
                        UUID.randomUUID(), spaces.get(i), UUID.randomUUID(), spaces.get(i + 1)), "Cohort HOME join failed");
            }
            var roster = Phase8Development.loadedHomeAdults(level, parent);
            h.assertTrue(roster.size() == 8 && roster.stream().filter(b -> b.sex() == Sex.MALE).count() == 4,
                    "Wrong retained sex ratio");
            SavannaMod.LOGGER.info("[p8-proof-density] natal={} prepared F=4 M=4 extraInitialCells={} playerRoute=false",
                    parent.getId(), spaces);
        }

        void start() { h.onEachTick(this::tick); }

        void rememberHome() {
            for (var parent : parents) for (var body : Phase8Development.loadedHomeAdults(level, parent)) {
                if (watched.putIfAbsent(body.getUUID(), new Track(body)) == null)
                    SavannaMod.LOGGER.info("[p8-proof] dt={} HOME natal={} member={} sex={} feet={} look={}",
                            elapsed, parent.getId(), body.getUUID(), body.sex(), body.position(), body.adultLook());
            }
        }

        void tick() {
            now = level.getGameTime();
            elapsed = now - began;
            if (BOUNDARIES.contains(elapsed) || elapsed % 5000 == 0) boundary();
            if (elapsed < 24_000) return;
            if (elapsed <= 27_000 && elapsed % 100 == 0) {
                for (var parent : parents) {
                    var garden = parent.part(com.antcolonies.savanna.colony.SavannaParts.FUNGUS_GARDEN).orElseThrow();
                    SavannaMod.LOGGER.info("[p8-supply] dt={} natal={} markedTips={} visibleSources={}",
                            elapsed, parent.getId(), garden.harvestTips(), Phase8Development.starterBeds(level, parent));
                }
            }
            if (mode.startsWith("free-") || elapsed % 100 == 0) rememberHome();
            var loose = new java.util.ArrayList<Track>();
            var paired = new HashSet<UUID>();
            for (var p : host.pairs()) {
                h.assertTrue(paired.add(p.female().id()) && paired.add(p.male().id()), "Double partner ownership");
            }
            for (var parent : parents) {
                for (var row : Phase8Development.departures(level, parent, host.id())) {
                    var p = row.progress();
                    var t = watched.get(p.member());
                    h.assertTrue(t != null && t.natal.equals(parent.getId()) && t.sex == p.sex(),
                            "A launch cannot be inferred without first witnessing its HOME identity");
                    flight(t, row);
                    if (!paired.contains(p.member()) && liveShed(level, t.body, t.sex, t.landed)) loose.add(t);
                }
            }
            loose.forEach(t -> t.loose(loose));
            if (family != null) family.observe(watched);
            if (goal == Goal.FAMILY) {
                if (elapsed >= 61_220 && (family.success() || !family.childSeen() || elapsed >= 151_500)) {
                    report();
                    h.assertTrue(family.success(), "No continuous family with a later paid worker alive at +400; see pair log");
                    h.succeed();
                }
                return;
            }
            if (goal == Goal.INTERRUPT && interruption()) return;
            if (goal == Goal.LOSS && loss()) return;
            if (goal == Goal.BOTH && both()) {
                report();
                h.succeed();
                return;
            }
            if ((goal == Goal.OBSERVE && elapsed >= 61_220) || (goal != Goal.OBSERVE && elapsed >= 33_900)) {
                report();
                h.assertTrue(goal == Goal.OBSERVE, "Missed required " + goal + " milestone; see individual receipts");
                h.succeed(); // completed observation only, including all missed opportunities
            }
        }

        void flight(Track t, Phase8DepartureLedger.Entry row) {
            var p = row.progress();
            var body = t.body;
            if (level.getEntity(p.member()) != body || !body.isAlive()) {
                t.missing++;
                return;
            }
            h.assertTrue(p.member().equals(body.getUUID()) && p.natal().equals(t.natal)
                    && Phase8Development.departedBody(level, body) == row, "Changed live flight identity");
            if (t.stage != p.stage()) {
                SavannaMod.LOGGER.info("[p8-proof] dt={} tick={} natal={} sex={} member={} stage={} feet={} "
                                + "look={} shed={} health={} fall={} course={} starter={}",
                        elapsed, now, p.natal(), p.sex(), p.member(), p.stage(), body.position(),
                        body.adultLook(), p.shedAt(), body.getHealth(), body.fallDistance, p.course(), row.starter());
                switch (p.stage()) {
                    case ASCEND -> launch(t, row);
                    case CRUISE -> h.assertTrue(t.stage == Stage.ASCEND && t.crossed
                            && Math.abs(body.getY() - p.course().cruiseY()) < .25, "No physical ascent through the aperture");
                    case DESCEND -> h.assertTrue(t.stage == Stage.CRUISE && body.adultLook() == AdultLook.AIRBORNE
                            && body.position().distanceToSqr(Vec3.atBottomCenterOf(p.course().landing())
                                    .with(net.minecraft.core.Direction.Axis.Y, p.course().cruiseY())) < .25, "Skipped cruise");
                    case GROUNDED -> {
                        t.landed = now;
                        h.assertTrue(t.stage == Stage.DESCEND && body.fallDistance == 0
                                && body.position().distanceToSqr(Vec3.atBottomCenterOf(p.course().landing())) < .01
                                && liveShed(level, body, t.sex, now), "Did not physically land and shed once");
                    }
                    default -> h.fail("Inactive departure inside live observation");
                }
                t.stage = p.stage();
            }
            h.assertTrue(t.first != null && t.first.departedAt() == p.departedAt()
                    && t.first.course().equals(p.course()) && t.first.spell() == p.spell()
                    && java.util.Objects.equals(t.first.starter(), p.starter()), "Flight identity or receipt changed");
            if (row.airborne()) {
                h.assertTrue(body.adultLook() == AdultLook.AIRBORNE && body.isNoGravity(), "Wrong airborne projection");
                if (p.stage() == Stage.ASCEND && body.blockPosition().equals(p.course().outlet())) t.crossed = true;
            }
            if (t.landed >= 0 && !t.survived && now - t.landed >= 400) {
                t.survived = liveShed(level, body, t.sex, t.landed);
                if (t.survived) SavannaMod.LOGGER.info("[p8-proof] dt={} survived400 member={} sex={} shed={} health={}",
                        elapsed, p.member(), t.sex, p.shedAt(), body.getHealth());
            }
        }

        void launch(Track t, Phase8DepartureLedger.Entry row) {
            var p = row.progress();
            long dt = p.departedAt() - p.spell();
            long first = burst.computeIfAbsent(new Window(p.natal(), p.spell()), id -> p.departedAt());
            h.assertTrue(t.first == null && now - p.departedAt() <= 1 && now >= p.departedAt()
                    && p.spell() >= began && (p.spell() - began) % Phase8SceneWeather.PERIOD == Phase8SceneWeather.CLEAR_AFTER
                    && (dt >= 0 && dt < 1_800 || dt >= 24_000 && dt < 25_800)
                    && p.departedAt() - first < Phase8FlightClock.BURST_TICKS, "Wrong burst or repeated departure");
            var parent = parents.stream().filter(c -> c.getId().equals(t.natal)).findFirst().orElseThrow();
            var side = p.course().outlet().getX() < parent.getCenter().getX()
                    ? Phase8FlankTrial.Side.WEST : Phase8FlankTrial.Side.EAST;
            h.assertTrue(host.outletOpen(level, parent, side) && !host.weather(level, parent).raining()
                    && Phase8Development.loadedHomeAdult(level, parent, p.member(), p.sex()) == null,
                    "Missing true outlet or simultaneous HOME ownership");
            var seen = host.getLaunch(p.member());
            h.assertTrue(seen != null && p.member().equals(seen.member()) && seen.side() == side
                    && seen.departedAt() == p.departedAt() && !seen.worker().equals(seen.guard())
                    && level.getEntity(seen.worker()) instanceof com.antcolonies.savanna.entity.TermiteWorkerEntity w
                    && w.isAlive() && t.natal.equals(w.getColonyId())
                    && level.getEntity(seen.guard()) instanceof com.antcolonies.savanna.entity.TermiteSoldierEntity g
                    && g.isAlive() && t.natal.equals(g.getColonyId()), "Missing exact physical crew at this launch");
            SavannaMod.LOGGER.info("[p8-proof] dt={} sex={} crewAndContact={}", elapsed, t.sex, seen);
            if (p.sex() == Sex.MALE) {
                var r = row.starter();
                h.assertTrue(r != null && r.token().equals(Phase8DepartureAuthority.starterToken(r.key().member()))
                        && r.source().equals(seen.source()) && r.observedAt() == seen.observedAt() && seen.contactFeet() != null
                        && seen.contactFeet().add(0, t.body.getEyeHeight(), 0).distanceToSqr(Vec3.atCenterOf(r.source())) <= 2.25001
                        && r.source().distSqr(p.course().outlet()) > 1 && r.observedAt() < p.departedAt()
                        && r.observedAt() >= began && p.departedAt() - r.observedAt() <= Phase8DepartureAuthority.STARTER_PROOF_TICKS,
                        "Missing or mismatched actual male starter passage");
            } else h.assertTrue(row.starter() == null && seen.source() == null && seen.observedAt() < 0
                    && seen.contactFeet() == null, "Female received a starter");
            t.first = p;
        }

        boolean both() {
            return java.util.Arrays.stream(Sex.values()).allMatch(sex -> watched.values().stream()
                    .anyMatch(t -> t.sex == sex && t.crossed && t.survived && liveShed(level, t.body, sex, t.landed)));
        }

        // In contrast to the pre-dusk workload controls, let a real alate leave first. This lane
        // prepares stock only AFTER takeoff. It is not a claim of earned hunger or successful care.
        boolean interruption() {
            var female = watched.values().stream().filter(t -> t.sex == Sex.FEMALE).findFirst().orElseThrow();
            var male = watched.values().stream().filter(t -> t.sex == Sex.MALE).findFirst().orElseThrow();
            if (female.first == null) return false;
            var parent = parents.getFirst();
            long age = now - female.first.departedAt();
            if (!challenged) {
                h.assertTrue(age <= 1 && female.stage == Stage.ASCEND && male.first == null
                        && Phase8Development.loadedHomeAdult(level, parent, male.body.getUUID(), Sex.MALE) == male.body,
                        "Need a genuinely ascending female and a waiting eligible male, not a post-hoc loss");
                Phase8LiveFlightTests.prepareLateStock(level, parent);
                var sources = Phase8Development.starterBeds(level, parent);
                h.assertTrue(!sources.isEmpty(), "No valid marked bed during the control");
                if ("lost-royal".equals(challenge)) session.challengeRoyalLoss(level, false, RoyalLineage.Role.KING);
                challenged = true;
                SavannaMod.LOGGER.info("[p8-midburst] dt={} stimulus={} alreadyAscending={} HOME={} nowAvailable={}",
                        elapsed, challenge, female.body.getUUID(), male.body.getUUID(), sources);
            }
            if ("lost-royal".equals(challenge)) {
                h.assertTrue(parent.royalLineage().orElseThrow().kingDiedAt() >= female.first.departedAt(),
                        "Missing actual incumbent loss after takeoff");
            }
            if ("alarm".equals(challenge)) {
                var alarm = parent.part(SavannaParts.ALARM).orElseThrow();
                for (var side : Phase8FlankTrial.Side.values()) {
                    var plug = Phase8FlankTrial.flank(parent.getCenter(), side).plug();
                    if (age < 2 || age % 10 == 0) alarm.trouble(level, Alarm.Kind.FOE, plug);
                    h.assertTrue(parent.isAlarmed(level, plug), "The actual flank was not alarmed");
                }
            }
            boolean control = "clear".equals(challenge);
            if (!control) h.assertTrue(male.first == null && Phase8Development.departureFor(level, male.natal, male.body.getUUID()) == null,
                    "Blocked trial continued releasing members");
            if (age < Phase8FlightClock.BURST_TICKS + 10 || !female.survived || control && !male.survived) return false;
            h.assertTrue(liveShed(level, female.body, Sex.FEMALE, female.landed)
                    && (control ? both() : Phase8Development.loadedHomeAdult(level, parent, male.body.getUUID(), Sex.MALE) == male.body),
                    "Waiting or already airborne identity changed during the interrupted burst");
            SavannaMod.LOGGER.info("[p8-midburst] dt={} stimulus={} age={} femaleSurvived={} maleExited={}",
                    elapsed, challenge, age, female.survived, male.first != null);
            report();
            h.succeed();
            return true;
        }

        boolean loss() {
            var female = watched.values().stream().filter(t -> t.sex == Sex.FEMALE).findFirst().orElseThrow();
            if (female.landed < 0 || now - female.landed < 400) return false;
            h.assertTrue(female.survived && !both() && liveShed(level, female.body, female.sex, female.landed)
                    && female.body.hurt(level.damageSources().genericKill(), Float.MAX_VALUE)
                    && !liveShed(level, female.body, female.sex, female.landed),
                    "A female-only flight or dead female satisfied a later live predicate");
            var row = Phase8Development.departureFor(level, female.natal, female.body.getUUID());
            h.assertTrue(row != null && row.diedAt() == now && row.withdrawnAt() < 0 && row.seal() == null,
                    "Negative control lacks exact post-landing death receipt");
            report();
            h.succeed();
            return true;
        }

        void boundary() {
            for (var parent : parents) {
                var sky = host.weather(level, parent);
                var clock = Phase8Development.flightClock(level, parent, host.id(),
                        new Phase8FlightClock.LaunchGates(true, true, true, false));
                SavannaMod.LOGGER.info("[p8-proof] dt={} tick={} mode={} natal={} sky={} rain={} clockOnlyIfAllLocalGatesOpen={} home={} "
                                + "west={} east={} activePairs={} issued={}",
                        elapsed, now, mode, parent.getId(), sky.skyTime(), sky.raining(), clock,
                        Phase8Development.loadedHomeAdults(level, parent).size(),
                        host.outletOpen(level, parent, Phase8FlankTrial.Side.WEST),
                        host.outletOpen(level, parent, Phase8FlankTrial.Side.EAST), host.pairs().size(),
                        Phase8Development.issuedDepartureMembers(level, parent, host.id()));
                SavannaMod.LOGGER.info("[p8-proof] dt={} natal={} audit={}", elapsed, parent.getId(), host.diagnostics(parent.getId()));
            }
        }

        void report() {
            if (family != null) family.report();
            for (var t : watched.values()) {
                var row = Phase8Development.departureFor(level, t.natal, t.body.getUUID());
                SavannaMod.LOGGER.info("[p8-proof-final] dt={} mode={} goal={} member={} sex={} crossed={} shedSeen={} "
                                + "survived400={} looseTicks={} cells={} revisits={} minDistance={} withinReachTicks={} "
                                + "missingActiveTicks={} activeLiveShed={} issued={}", elapsed, mode, goal, t.body.getUUID(), t.sex,
                        t.crossed, t.landed < 0 ? -1 : t.landed - began, t.survived, t.looseTicks, t.cells.size(), t.returns,
                        Math.sqrt(t.nearest), t.withinReach, t.missing, liveShed(level, t.body, t.sex, t.landed), row);
            }
            SavannaMod.LOGGER.info("[p8-proof-result] dt={} goal={} mode={} watched={} bothLiveShed400={} pairsAtEnd={}",
                    elapsed, goal, mode, watched.size(), both(), host.pairs().size());
        }
    }
}
