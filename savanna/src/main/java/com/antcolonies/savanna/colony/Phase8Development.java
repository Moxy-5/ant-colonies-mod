package com.antcolonies.savanna.colony;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import org.jetbrains.annotations.Nullable;

import com.antcolonies.colony.Brood;
import com.antcolonies.colony.Caste;
import com.antcolonies.colony.Colony;
import com.antcolonies.colony.ColonyManager;
import com.antcolonies.colony.LandReady;
import com.antcolonies.colony.LineageBrood;
import com.antcolonies.colony.RoyalLineage;
import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.SavannaSpecies;
import com.antcolonies.colony.LineageBrood.Sex;
import com.antcolonies.savanna.entity.TermiteAlateEntity;
import com.antcolonies.savanna.entity.TermiteSoldierEntity.Rank;
import com.antcolonies.savanna.registry.SavannaEntities;
import com.antcolonies.savanna.sandbox.Phase8Settlement;
import com.antcolonies.savanna.sandbox.TermiteSandboxSession;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.Vec3;

/** Trial-only developmental gate and single home authority. Body absence never retires a record. */
public final class Phase8Development implements Brood.LineageCare {
    /** Population is necessary, not sufficient; the passive flight readout displays this same rule. */
    public static final int WORKER_THRESHOLD = 150;
    private static final int REPRODUCTIVE_YOUNG_CAP = 2, HOME_CAP = 8, SEX_TARGET = 4;
    private static final String KEY = "lineageDevelopment";
    private static final int FORMAT = 2, FLIGHT_FORMAT = 3, HOME_ARCHIVE = 4, FLIGHT_ARCHIVE = 5;
    private static final int RECENT_RETIREMENTS = 64, HOME_HISTORY_LIMIT = 2048, WORDS_PER_RETIREMENT = 4;
    private static final String PRIOR_KEY = "priorRetirements";
    private static final Set<String> RECORD_KEYS = Set.of("format", "owner", "clock", "qualifyingSince", "lastBroodMeal", "home", "retired");
    private static final Set<String> HOME_KEYS = Set.of("member", "sex", "born", "fed", "issued");
    private static final Set<String> RETIRED_KEYS = Set.of("member", "sex", "at", "reason");
    private static final String FLIGHT_KEY = "departures";
    private final Colony colony;
    private final Map<UUID, Home> home = new LinkedHashMap<>();
    private final Map<UUID, Retired> retired = new LinkedHashMap<>();
    @Nullable private Phase8DepartureLedger departures;
    private boolean stagingHome;
    private long clock;
    private long qualifyingSince = -1;
    private long lastBroodMeal = -1;

    Phase8Development(Colony colony) {
        this.colony = colony;
    }

    private record Home(Sex sex, long bornAt, long fedAt, boolean issued) {
        Home issuedOnce() { return new Home(sex, bornAt, fedAt, true); }
        Home fed(long now) { return new Home(sex, bornAt, now, issued); }
    }

    private enum Exit {
        DEATH(1), STARVATION(2), PROMOTION(3), ISSUED_STARVATION(4);

        final int code;
        Exit(int code) { this.code = code; }
        static Exit fromCode(long code) {
            for (var reason : values()) if (reason.code == code) return reason;
            throw new IllegalArgumentException("Unsupported retirement code");
        }
    }
    private record Retired(Sex sex, long at, Exit reason) {}

    public enum Kind { HOME_ADULT, REPRODUCTIVE_YOUNG, OPEN_YOUNG }
    public record Candidate(UUID member, Sex sex, Kind kind) {}
    public record CohortView(boolean complete, List<Candidate> candidates) {}

    private boolean active() {
        return Phase8Trial.active(colony);
    }

    private boolean clockAllows(ServerLevel level) {
        return level.getGameTime() >= clock;
    }

    /** Conflicting histories are held in place. Absence is not death or permission to reissue. */
    private boolean allowsHome(ServerLevel level, UUID id) {
        if (id == null || colony.getId().equals(id) || !active() || !clockAllows(level)
                || !level.getServer().isSameThread() || !runtimeScope(level)) return false;
        var manager = ColonyManager.get(level);
        return manager.getColony(colony.getId()) == colony && !manager.recordsFounder(colony.getId(), id)
                && TermiteSandboxSession.get(level).permitsNatalHome(level, colony, id);
    }

    private long noteNow(ServerLevel level) {
        return clock = level.getGameTime();
    }

    @Override
    public void kingCargo(UUID carrier, boolean held) {
        var care = colony.part(SavannaParts.KING_CARE).orElseThrow();
        if (held) care.pickedUp(carrier);
        else care.putDown();
    }

    @Override
    public boolean ownsMature(UUID member) {
        return home.containsKey(member) || retired.containsKey(member) || departures != null && departures.contains(member);
    }

    @Override
    public boolean hasHomeAdults() {
        // Keep natal authority alive for independent fliers when a royal loss later ends the household.
        return !home.isEmpty() || departures != null
                && (!departures.activeEntries().isEmpty() || departures.hasAwaitingFailedLanding());
    }

    @Nullable
    private static UUID verifiedArena(ServerLevel level, @Nullable Colony colony) {
        if (colony == null || !Phase8Trial.active(colony) || !level.getServer().isSameThread()
                || ColonyManager.get(level).getColony(colony.getId()) != colony) return null;
        return TermiteSandboxSession.get(level).flightArenaFor(level, colony);
    }

    private boolean runtimeScope(ServerLevel level) {
        return departures == null || departures.arena().equals(verifiedArena(level, colony));
    }

    @Nullable
    private static Phase8Development flightHost(ServerLevel level, Colony colony, UUID arena) {
        var state = FoodCycle.development(colony);
        return state != null && arena != null && arena.equals(verifiedArena(level, colony))
                && state.clockAllows(level) && (state.departures == null || arena.equals(state.departures.arena())) ? state : null;
    }

    public static boolean observeFlightClock(ServerLevel level, Colony colony, UUID arena, long dayTime, boolean raining) {
        var state = flightHost(level, colony, arena);
        if (state == null) return false;
        if (state.departures == null) state.departures = new Phase8DepartureLedger(colony.getId(), arena, colony.getCenter());
        long now = state.noteNow(level);
        state.departures.observe(now, dayTime, raining);
        ColonyManager.get(level).markChanged();
        return true;
    }

    @Nullable
    public static Phase8DepartureLedger.ClockView flightClock(ServerLevel level, Colony colony, UUID arena,
                                                             Phase8FlightClock.LaunchGates gates) {
        var state = flightHost(level, colony, arena);
        return state == null || state.departures == null ? null
                : state.departures.clockView(level.getGameTime(), gates, row -> state.unclaimedTerminal(level, row));
    }

    /** Available working slots, including those safely recyclable on the next actual commit. */
    public static int departureCapacity(ServerLevel level, Colony parent, UUID arena) {
        var state = flightHost(level, parent, arena);
        return state == null ? -1 : state.departures == null ? Phase8DepartureLedger.LIMIT
                : state.departures.remaining(row -> state.unclaimedTerminal(level, row));
    }

    private boolean unclaimedTerminal(ServerLevel level, Phase8DepartureLedger.Entry row) {
        // A grounded death could still be waiting for the corroborating seal pointer in a
        // different save. Never move it out of the working set while another authority claims it.
        return !row.grounded() || allowsHome(level, row.progress().member());
    }

    public static boolean reproductiveReady(ServerLevel level, Colony colony) {
        var state = FoodCycle.development(colony);
        return state != null && state.active() && state.runtimeScope(level) && state.clockAllows(level)
                && state.parentsReady(level) && state.earnedBroodCycle(level);
    }

    public static List<BlockPos> starterBeds(ServerLevel level, Colony colony) {
        var arena = verifiedArena(level, colony);
        if (arena == null || flightHost(level, colony, arena) == null) return List.of();
        var garden = colony.part(SavannaParts.FUNGUS_GARDEN).orElse(null);
        if (garden == null) return List.of();
        return garden.getCombs(level).stream().filter(p -> LandReady.at(level, p) && garden.hasLineageStarterSource(level, p))
                .sorted(Comparator.comparingDouble((BlockPos p) -> p.distSqr(colony.getCenter()))
                        .thenComparingLong(BlockPos::asLong)).limit(8).toList();
    }

    public static List<TermiteAlateEntity> loadedHomeAdults(ServerLevel level, Colony colony) {
        return verifiedArena(level, colony) == null ? List.of() : homeFeedingBodies(level, colony);
    }

    public static List<Phase8DepartureLedger.Entry> departures(ServerLevel level, Colony colony, UUID arena) {
        var state = flightHost(level, colony, arena);
        return state == null || state.departures == null ? List.of() : state.departures.activeEntries();
    }

    /** Recorded physical departures for a bounded reset fence, not a scan or claim from nearby bodies. */
    @Nullable
    public static Map<UUID, Sex> issuedDepartureMembers(ServerLevel level, Colony colony, UUID arena) {
        var state = flightHost(level, colony, arena);
        return state == null ? null : state.departures == null ? Map.of() : state.departures.issuedMembers();
    }

    @Nullable
    public static Phase8DepartureLedger.Entry departureFor(ServerLevel level, UUID natal, UUID member) {
        var colony = ColonyManager.get(level).getColony(natal);
        var arena = verifiedArena(level, colony);
        var state = arena == null ? null : flightHost(level, colony, arena);
        return state == null || state.departures == null ? null : state.departures.entry(member).orElse(null);
    }

    @Nullable
    private static Phase8DepartureLedger.Entry departureOfBody(ServerLevel level, TermiteAlateEntity body) {
        if (body.natal() == null || body.sex() == null || level.getEntity(body.getUUID()) != body) return null;
        var row = departureFor(level, body.natal(), body.getUUID());
        return row != null && row.progress().sex() == body.sex() ? row : null;
    }

    @Nullable
    public static Phase8DepartureLedger.Entry departedBody(ServerLevel level, TermiteAlateEntity body) {
        var row = departureOfBody(level, body);
        return row != null && row.activeBody() && body.isAlive() ? row : null;
    }

    /** One C1 permit, one C3 course/clock, one current C4 scope and a single HOME owner. */
    public static boolean commitDeparture(ServerLevel level, Colony colony, TermiteAlateEntity body, UUID arena,
                                          Phase8DepartureAuthority.DeparturePermit permit, Phase8FlightProgress progress,
                                          Phase8FlightClock.LaunchGates gates) {
        var state = flightHost(level, colony, arena);
        if (state == null || state.departures == null || permit == null || progress == null || !gates.open()
                || loadedHomeAdult(level, colony, body.getUUID(), body.sex()) != body
                || !Phase8DepartureAuthority.recheck(level, colony, body, permit)
                || permit.starter() != null && !Phase8DepartureLedger.natalGardenCell(colony.getCenter(), permit.starter().source())
                || !permit.key().member().id().equals(progress.member()) || !body.getUUID().equals(progress.member())
                || permit.key().generation() != progress.generation() || permit.key().departedAt() != progress.departedAt()
                || !colony.getCenter().equals(progress.course().mound())) return false;
        var session = TermiteSandboxSession.get(level);
        if (!(state.parentsReady(level) && state.earnedBroodCycle(level)
                || session.controlledFlightPrepared(level, colony))) return false;
        var actual = Phase8FlightMotion.plan(level, body, colony.getCenter(), progress.course().outlet(),
                progress.spell(), session.flightBoundsFor(arena));
        if (actual.isEmpty() || !actual.get().equals(progress.course())) return false;
        long now = level.getGameTime();
        // No callbacks between the positive clock insertion and release of this exact HOME row.
        if (!state.departures.commitDeparture(progress, permit.starter(), now, gates,
                row -> state.unclaimedTerminal(level, row))) return false;
        state.home.remove(body.getUUID());
        state.noteNow(level);
        body.getNavigation().stop();
        body.setDeltaMovement(Vec3.ZERO);
        body.setNoGravity(true);
        body.syncDepartureLook(state.departures.entry(body.getUUID()).orElseThrow(), false);
        ColonyManager.get(level).markChanged();
        return true;
    }

    public static boolean advanceFlight(ServerLevel level, Colony colony, TermiteAlateEntity body,
                                        Phase8FlightProgress expected, Phase8FlightProgress proposed) {
        var arena = verifiedArena(level, colony);
        var state = arena == null ? null : flightHost(level, colony, arena);
        var current = departedBody(level, body);
        if (state == null || state.departures == null || current == null || expected == null || proposed == null
                || !current.progress().equals(expected) || !state.departures.arena().equals(arena)) return false;
        if (proposed.stage() != Phase8FlightProgress.Stage.FAILED_GROUNDED) {
            var local = Phase8FlightMotion.inspect(level, body, expected, TermiteSandboxSession.get(level).flightBoundsFor(arena));
            if (proposed.stage() == Phase8FlightProgress.Stage.FAILED) {
                if (local.action() != Phase8FlightMotion.Action.BLOCKED) return false;
            } else if (!proposed.equals(local.next())) return false;
        }
        long now = level.getGameTime();
        if (!state.departures.compareAndAdvance(expected, proposed, now)) return false;
        state.noteNow(level);
        body.setNoGravity(proposed.stage().airborne());
        body.syncDepartureLook(state.departures.entry(body.getUUID()).orElseThrow(), false);
        ColonyManager.get(level).markChanged();
        if (proposed.stage() == Phase8FlightProgress.Stage.GROUNDED) {
            // A transient visual only, emitted once after the saved landing/shedding CAS.
            level.sendParticles(ParticleTypes.POOF, body.getX(), body.getY() + .12, body.getZ(),
                    3, .12, .03, .12, .005);
        }
        return true;
    }

    /** Reconcile two previously departed owners only after positive C4 seal and C1 registered child. */
    public static boolean finishVerifiedSettlement(ServerLevel level, Phase8Settlement.Seal seal) {
        if (seal == null || !Phase8DaughterBinding.hasPublishedBirth(level, seal)) return false;
        var manager = ColonyManager.get(level);
        var child = manager.getColony(seal.daughter());
        var birth = child == null ? null : child.royalLineage().map(RoyalLineage::birth).orElse(null);
        if (birth == null) return false;
        var femaleColony = manager.getColony(seal.female().natal());
        var maleColony = manager.getColony(seal.male().natal());
        var femaleState = flightHost(level, femaleColony, seal.arena());
        var maleState = flightHost(level, maleColony, seal.arena());
        if (femaleState == null || maleState == null || femaleState.departures == null || maleState.departures == null) return false;
        var f = femaleState.departures.entry(seal.female().member()).orElse(null);
        var m = maleState.departures.entry(seal.male().member()).orElse(null);
        var want = seal.starter();
        var pointer = new Phase8DepartureLedger.SealPointer(seal.arena(), seal.plot(), seal.pair(), seal.daughter(),
                seal.sealedAt(), birth.boundAt());
        long now = level.getGameTime();
        if (!settlementRow(f, Sex.FEMALE, pointer, now) || !settlementRow(m, Sex.MALE, pointer, now)
                || f.starter() != null || m.starter() == null || want == null
                || !m.starter().token().equals(want.token()) || !m.progress().member().equals(want.member())
                || !m.progress().natal().equals(want.natal()) || !m.starter().source().equals(want.source())
                || m.progress().generation() != want.generation() || m.progress().departedAt() != want.tick()
                || m.starter().observedAt() != want.observedAt()) return false;
        // Reconcile independently saved rows, even if one authority already had its ack.
        // The exact parent bodies are not needed, and a clean proof never remints a starter.
        if (!Phase8DepartureLedger.acknowledgeVerifiedPair(femaleState.departures, f.progress().member(),
                maleState.departures, m.progress().member(), pointer, now)) return false;
        femaleState.noteNow(level);
        maleState.noteNow(level);
        manager.markChanged();
        retireSettledBody(level, f);
        retireSettledBody(level, m);
        return true;
    }

    private static boolean settlementRow(@Nullable Phase8DepartureLedger.Entry entry, Sex sex,
                                         Phase8DepartureLedger.SealPointer pointer, long now) {
        return entry != null && entry.progress().sex() == sex && entry.grounded()
                && (entry.diedAt() < 0 || entry.diedAt() >= pointer.boundAt())
                && pointer.boundAt() <= now && pointer.at() >= entry.progress().shedAt()
                && (entry.seal() == null || entry.seal().equals(pointer));
    }

    private static void retireSettledBody(ServerLevel level, Phase8DepartureLedger.Entry prior) {
        if (level.getEntity(prior.progress().member()) instanceof TermiteAlateEntity body
                && prior.progress().sex() == body.sex() && prior.progress().natal().equals(body.natal())) {
            var committed = departureOfBody(level, body);
            if (committed != null && committed.seal() != null) {
                body.syncDepartureLook(committed, true);
                body.discard();
            }
        }
    }

    private void retire(ServerLevel level, UUID member, Home adult, Exit reason) {
        home.remove(member);
        retired.put(member, new Retired(adult.sex, noteNow(level), reason));
    }

    // Every HOME, even an unissued away commitment, reserves its own final receipt. A death
    // or a promotion exchanges one for one; no event at saturation can evict another witness.
    private int remainingHistory() {
        return HOME_HISTORY_LIMIT - retired.size() - home.size();
    }

    public static int remainingHomeHistory(ServerLevel level, Colony colony) {
        var state = FoodCycle.development(colony);
        if (state == null || !state.active() || !state.clockAllows(level) || !level.getServer().isSameThread()
                || ColonyManager.get(level).getColony(colony.getId()) != colony || !state.runtimeScope(level)
                || !TermiteSandboxSession.get(level).hasNatalAuthority(level, colony)) return -1;
        return state.remainingHistory();
    }

    private static boolean recentlyCared(long now, long lastFed, long interval) {
        return interval > 0 && lastFed >= 0 && lastFed <= now && now - lastFed < interval;
    }

    private boolean parentsReady(ServerLevel level) {
        var state = colony.royalLineage().orElse(null);
        var king = colony.part(SavannaParts.KING_CARE).orElse(null);
        long now = level.getGameTime(), interval = colony.profile().worker().mealIntervalTicks();
        // Read incumbent care clocks only: wantsFood/hunger checks can rebase those clocks.
        // Phase 8 trial freshness uses the ordinary worker meal interval, not nest stock as a substitute.
        return state != null && state.hasLivingPair() && king != null
                && recentlyCared(now, colony.queenCare().getQueenLastFed(), interval)
                && recentlyCared(now, king.getLastFed(), interval)
                && colony.getCount(Caste.WORKER) >= WORKER_THRESHOLD
                && colony.getCount(Rank.MINOR.caste()) > 0 && colony.getCount(Rank.MAJOR.caste()) > 0
                && colony.nurseFood().counted(level) > 0;
    }

    /** The current parent condition, separate from the earned fed-brood cycle and candidate capacity. */
    public static boolean fedParentsReady(ServerLevel level, Colony colony) {
        var care = FoodCycle.development(colony);
        return care != null && care.active() && care.clockAllows(level) && care.parentsReady(level);
    }

    void fedBrood(ServerLevel level, boolean harvested) {
        if (!active() || !clockAllows(level) || !runtimeScope(level)) return;
        long now = noteNow(level), cycle = Phase8Trial.broodCycleTicks(colony);
        // A marked meal starts a new window; either kind can continue an unexpired one.
        // A transfer can precede maintenance, so never leave half an expired pair in memory.
        boolean continuing = qualifyingSince >= 0 && now - lastBroodMeal <= cycle;
        if (!parentsReady(level) || !continuing && !harvested) {
            qualifyingSince = lastBroodMeal = -1;
        } else {
            if (!continuing) qualifyingSince = now;
            lastBroodMeal = now;
        }
    }

    @Override
    public boolean recruit(ServerLevel level, UUID member, Sex sex) {
        if (!active() || !clockAllows(level) || sex == null || !parentsReady(level)) return false;
        return allowsHome(level, member) && earnedBroodCycle(level) && projectedCapacity(level, 1, sex);
    }

    private boolean earnedBroodCycle(ServerLevel level) {
        long now = level.getGameTime(), cycle = Phase8Trial.broodCycleTicks(colony);
        return qualifyingSince >= 0 && now - qualifyingSince >= cycle && lastBroodMeal > qualifyingSince
                && now - lastBroodMeal <= cycle;
    }

    /** Both regular recruitment and explicit succession choose a path in already-occupied nursery places. */
    private boolean projectedCapacity(ServerLevel level, int added, @Nullable Sex sexTarget) {
        return projectedCapacity(level, added, sexTarget, List.of());
    }

    private boolean projectedCapacity(ServerLevel level, int added, @Nullable Sex sexTarget, List<Issue> prepared) {
        if (added < 0 || added > REPRODUCTIVE_YOUNG_CAP) return false;
        if (added == 0) return true;
        if (!colony.brood().reconcileLineageArrivals(level)) return false;
        if (colony.brood().countBrood(level) > colony.profile().brood().maxYoung()) return false;
        var young = colony.brood().lineageYoung(level);
        Set<UUID> known = new HashSet<>();
        int pending = 0, sameSex = 0, female = 0;
        for (var record : young) {
            var c = record.commitment();
            if (!known.add(c.id()) || ownsMature(c.id())) return false;
            if (LineageBrood.isReproductive(c)) {
                pending++;
                if (LineageBrood.sex(c) == Sex.FEMALE) female++;
                if (sexTarget == LineageBrood.sex(c)) sameSex++;
            }
        }
        for (var c : colony.away().unfoldedLineageYoung()) {
            if (!known.add(c.id()) || ownsMature(c.id())) return false;
            if (LineageBrood.isReproductive(c)) {
                pending++;
                if (LineageBrood.sex(c) == Sex.FEMALE) female++;
                if (sexTarget == LineageBrood.sex(c)) sameSex++;
            }
        }
        for (var adult : home.values()) {
            if (adult.sex == Sex.FEMALE) female++;
            if (adult.sex == sexTarget) sameSex++;
        }
        int total = home.size() + pending + added;
        if (total > HOME_CAP || pending + added > remainingHistory()) return false;
        if (!prepared.isEmpty()) {
            // These adults skip the nursery, not the reservations already earned there.
            for (var request : prepared) {
                if (!known.add(request.id)) return false;
                if (request.record.sex == Sex.FEMALE) female++;
            }
            return pending <= REPRODUCTIVE_YOUNG_CAP && female <= SEX_TARGET && total - female <= SEX_TARGET;
        }
        return pending + added <= REPRODUCTIVE_YOUNG_CAP && (sexTarget == null || sameSex + added <= SEX_TARGET);
    }

    @Override
    public boolean mature(ServerLevel level, Brood.Commitment member, @Nullable Vec3 physicalPosition) {
        if (!active() || !runtimeScope(level) || !LineageBrood.isReproductive(member) || ownsMature(member.id()) || home.size() >= HOME_CAP) return false;
        return addHome(level, member.id(), LineageBrood.sex(member), physicalPosition);
    }

    private boolean newHomeAllowed(ServerLevel level, UUID id, Sex sex) {
        return sex != null && remainingHistory() > 0 && allowsHome(level, id) && !ownsMature(id) && level.getEntity(id) == null;
    }

    private boolean addHome(ServerLevel level, UUID id, Sex sex, @Nullable Vec3 where) {
        if (stagingHome || home.size() >= HOME_CAP || !newHomeAllowed(level, id, sex)) return false;
        long now = level.getGameTime();
        var record = new Home(sex, now, now, false);
        if (where != null) return issue(level, List.of(new Issue(id, record, where, false)));
        // A distant molt creates the one pending record, not an issued physical adult.
        home.put(id, record);
        noteNow(level);
        ColonyManager.get(level).markChanged();
        return true;
    }

    private record Issue(UUID id, Home record, Vec3 at, boolean pending) {}

    private boolean canStage(ServerLevel level, Issue request) {
        return !request.record.issued && level.getEntity(request.id) == null
                && LandReady.at(level, BlockPos.containing(request.at))
                && (request.pending ? home.get(request.id) == request.record && allowsHome(level, request.id)
                        : newHomeAllowed(level, request.id, request.record.sex));
    }

    /** Neither an unconfirmed body nor half a prepared pair becomes a HOME authority inside a join callback. */
    private boolean issue(ServerLevel level, List<Issue> requests) {
        return issue(level, requests, false);
    }

    private boolean issue(ServerLevel level, List<Issue> requests, boolean prepared) {
        int additions = (int) requests.stream().filter(r -> !r.pending).count();
        if (stagingHome || home.size() + additions > HOME_CAP || additions > remainingHistory()
                || prepared && !projectedCapacity(level, additions, null, requests)) return false;
        var incumbent = colony.royalLineage().orElse(null);
        var staged = new ArrayList<TermiteAlateEntity>(requests.size());
        boolean committed = false;
        stagingHome = true;
        try {
            for (var request : requests) {
                if (!canStage(level, request)) return false;
                var body = SavannaEntities.TERMITE_ALATE.get().create(level);
                if (body == null) return false;
                staged.add(body);
                body.bind(request.id, colony.getId(), request.record.sex);
                var at = request.at;
                body.moveTo(at.x, at.y, at.z, colony.random().nextFloat() * 360F, 0F);
                if (!level.noCollision(body) || !level.addFreshEntity(body)) return false;
            }
            // Recheck the first actor too: a listener for the second insertion may invalidate either.
            if (colony.royalLineage().orElse(null) != incumbent || home.size() + additions > HOME_CAP
                    || additions > remainingHistory()
                    || prepared && !projectedCapacity(level, additions, null, requests)) return false;
            for (int i = 0; i < requests.size(); i++) {
                var request = requests.get(i);
                var body = staged.get(i);
                if (!body.isAlive() || level.getEntity(request.id) != body || !body.getUUID().equals(request.id)
                        || !colony.getId().equals(body.natal()) || body.sex() != request.record.sex
                        || !body.position().equals(request.at) || !allowsHome(level, request.id)
                        || (request.pending ? home.get(request.id) != request.record : ownsMature(request.id))) return false;
            }
            // No callback between the final read and these writes. A failed materialization leaves a
            // pending distant commitment exactly as it was, including its original birth and care clock.
            for (var request : requests) home.put(request.id, request.record.issuedOnce());
            noteNow(level);
            committed = true;
            ColonyManager.get(level).markChanged();
            return true;
        } finally {
            if (!committed) for (var body : staged) body.discard();
            stagingHome = false;
        }
    }

    private void tick(ServerLevel level, boolean away) {
        if (!active() || !clockAllows(level) || !runtimeScope(level)) return;
        long now = noteNow(level);
        if (qualifyingSince >= 0 && (!parentsReady(level) || now - lastBroodMeal > Phase8Trial.broodCycleTicks(colony))) {
            qualifyingSince = lastBroodMeal = -1;
            ColonyManager.get(level).markChanged();
        }
        for (UUID id : List.copyOf(home.keySet())) {
            Home adult = home.get(id);
            if (adult == null || !allowsHome(level, id)) continue;
            var living = loadedHomeAdult(level, colony, id, adult.sex);
            if (colony.isHungerOn() && now - adult.fedAt >= colony.profile().brood().larvaStarveTicks()) {
                if (living != null) {
                    living.hurt(level.damageSources().starve(), 1000);
                    continue;
                }
                retire(level, id, adult, adult.issued ? Exit.ISSUED_STARVATION : Exit.STARVATION);
                lost(level, id);
                ColonyManager.get(level).markChanged();
                continue;
            }
            if (away && living == null && hungry(now, adult) && colony.nurseFood().counted(level) > 0) {
                colony.nurseFood().takeCounted(level, false); // Return value means rich, not success.
                colony.ledger().addNurseFood(-1);
                home.put(id, adult.fed(now));
                ColonyManager.get(level).markChanged();
            } else if (!away && !adult.issued) {
                for (BlockPos cell : colony.nest().getNurseryCells(level)) {
                    if (!LandReady.at(level, cell) || !level.getBlockState(cell).isAir()) continue;
                    if (issue(level, List.of(new Issue(id, adult, Vec3.atBottomCenterOf(cell), true)))) break;
                }
            }
        }
    }

    void tickNear(ServerLevel level) {
        if (active()) colony.brood().reconcileLineageArrivals(level);
        tick(level, false);
    }
    void tickAway(ServerLevel level) { tick(level, true); }

    private boolean hungry(long now, Home record) {
        return colony.isHungerOn() && now - record.fedAt >= colony.profile().worker().mealIntervalTicks();
    }

    @Override
    public void lost(ServerLevel level, UUID member) {
        Phase8Trial.candidateLost(level, colony, member);
    }

    @Nullable
    private static Phase8Development forBody(ServerLevel level, TermiteAlateEntity body) {
        if (body.natal() == null) return null;
        var colony = ColonyManager.get(level).getColony(body.natal());
        var state = FoodCycle.development(colony);
        if (state == null || !state.active() || !state.runtimeScope(level) || !state.clockAllows(level) || level.getEntity(body.getUUID()) != body) return null;
        Home member = state.home.get(body.getUUID());
        return member != null && member.issued && member.sex == body.sex()
                && state.allowsHome(level, body.getUUID()) ? state : null;
    }

    public static boolean ownsBody(ServerLevel level, TermiteAlateEntity body) {
        return forBody(level, body) != null;
    }

    /** Only a matching persisted terminal receipt authorizes removal. Missing or
     * unsupported owners/rows are unresolved and keep their bodies inert. */
    public static void retireUnownedBody(ServerLevel level, TermiteAlateEntity body) {
        if (body.natal() == null) return;
        var state = FoodCycle.development(ColonyManager.get(level).getColony(body.natal()));
        if (state == null || !state.active() || !state.clockAllows(level) || state.home.containsKey(body.getUUID())) return;
        var receipt = state.retired.get(body.getUUID());
        if (receipt != null && receipt.sex == body.sex() && receipt.reason != Exit.STARVATION
                && state.allowsHome(level, body.getUUID())) body.discard();
        else {
            var flight = departureOfBody(level, body);
            if (flight != null && (flight.diedAt() >= 0 || flight.withdrawnAt() >= 0)) body.discard();
            else if (flight != null && flight.seal() != null) {
                if (publishedPointerMatches(level, flight)) {
                    body.syncDepartureLook(flight, true);
                    body.discard();
                }
            }
        }
    }

    /** Ordinary gravity, only for the exact active arena's failed body above known dry terrain. */
    public static boolean allowFailedBodyGravity(ServerLevel level, TermiteAlateEntity body) {
        var failed = departureOfBody(level, body);
        if (failed == null || !failed.awaitingFailedLanding() || !Phase8FlightMotion.owns(level, body, failed.progress())
                || !level.isPositionEntityTicking(body.blockPosition())) return false;
        var colony = ColonyManager.get(level).getColony(body.natal());
        var arena = verifiedArena(level, colony);
        var state = arena == null ? null : flightHost(level, colony, arena);
        if (state == null || state.departures == null) return false;
        var bounds = TermiteSandboxSession.get(level).flightBoundsFor(arena);
        body.syncDepartureLook(failed, false);
        if (Phase8FlightMotion.grounded(level, body, bounds)) {
            long now = level.getGameTime();
            if (state.departures.withdrawObservedAlive(failed, now)) {
                state.noteNow(level);
                ColonyManager.get(level).markChanged();
                SavannaMod.LOGGER.info("[p8-flight] t={} member={} stage={} outcome=grounded-alive-withdrawal",
                        now, body.getUUID(), failed.progress().stage());
                body.discard(); // no death, corpse, drop, nutrition credit or return to natal succession
            }
            return false;
        }
        return Phase8FlightMotion.hasSafeFailedLanding(level, body, bounds);
    }

    private static boolean publishedPointerMatches(ServerLevel level, Phase8DepartureLedger.Entry flight) {
        var pointer = flight.seal();
        if (pointer == null || pointer.boundAt() > level.getGameTime()) return false;
        var session = TermiteSandboxSession.get(level);
        if (!Phase8DaughterBinding.hasPublishedBirthForPointer(level, pointer.arena(), pointer.plot(), pointer.pair(),
                pointer.daughter(), pointer.at())) return false;
        var registered = ColonyManager.get(level).getColony(pointer.daughter());
        var birth = registered == null ? null : registered.royalLineage().map(RoyalLineage::birth).orElse(null);
        if (birth == null || !SavannaSpecies.MACROTERMES.equals(registered.getSpecies())
                || registered.getCenter().asLong() != birth.site() || !registered.getId().equals(birth.daughter())
                || !pointer.arena().equals(birth.arena()) || pointer.plot() != birth.plot()
                || !pointer.pair().equals(birth.pair()) || pointer.at() != birth.sealedAt()
                || pointer.boundAt() != birth.boundAt() || !session.matchesBirthAnchor(level, birth)) return false;
        return samePublishedMember(flight, birth);
    }

    /** Check both original records before admitting a daughter, including the initial sealed
     * publication before either parent has its pointer. No physical parent, stock or body lookup. */
    public static boolean natalHistoryAgrees(ServerLevel level, RoyalLineage.BirthOrigin birth) {
        var pointer = new Phase8DepartureLedger.SealPointer(birth.arena(), birth.plot(), birth.pair(), birth.daughter(),
                birth.sealedAt(), birth.boundAt());
        return corroborates(level, birth, pointer, birth.kingNatal(), birth.kingMember(), Sex.MALE)
                && corroborates(level, birth, pointer, birth.queenNatal(), birth.queenMember(), Sex.FEMALE);
    }

    private static boolean corroborates(ServerLevel level, RoyalLineage.BirthOrigin birth,
                                        Phase8DepartureLedger.SealPointer pointer, UUID natal, UUID member, Sex sex) {
        var manager = ColonyManager.get(level);
        var parent = manager.getColony(natal);
        if (parent == null) {
            // A genuinely ended natal household cannot erase a committed daughter. Mere absence
            // or a quarantined owner is not positive evidence that this parent has ended.
            return manager.endedAway(natal) && !manager.inactiveVersion(natal)
                    && TermiteSandboxSession.get(level).matchesCommittedSealPointer(birth.arena(), birth.plot(),
                            birth.pair(), birth.daughter(), birth.sealedAt());
        }
        if (manager.endedAway(natal) || !parent.lineageClockValid(level.getGameTime())) return false;
        var state = flightHost(level, parent, birth.arena());
        var entry = state == null || state.departures == null ? null : state.departures.entry(member).orElse(null);
        return settlementRow(entry, sex, pointer, level.getGameTime()) && samePublishedMember(entry, birth)
                && entry.progress().generation() <= parent.royalLineage().orElseThrow().generation();
    }

    /** A structurally valid plot pointer is not evidence that this particular alate was a founder. */
    static boolean samePublishedMember(Phase8DepartureLedger.Entry flight, RoyalLineage.BirthOrigin birth) {
        var member = flight.progress();
        if (member.sex() == Sex.FEMALE) {
            return flight.starter() == null && member.natal().equals(birth.queenNatal()) && member.member().equals(birth.queenMember());
        }
        var starter = flight.starter();
        return starter != null && member.natal().equals(birth.kingNatal()) && member.member().equals(birth.kingMember())
                && starter.token().equals(birth.starter()) && starter.source().asLong() == birth.starterSource()
                && starter.key().generation() == birth.starterGeneration()
                && starter.key().departedAt() == birth.startDeparture() && starter.observedAt() == birth.starterObservedAt();
    }

    @Nullable
    public static Path reservePath(ServerLevel level, TermiteAlateEntity body) {
        var state = forBody(level, body);
        if (state == null || !Phase8Trial.isReservedHomeMember(state.colony, body.getUUID())) return null;
        var court = state.colony.nest().getHomeChamber(level);
        if (court == null || !level.isPositionEntityTicking(court.center()) || Phase8Trial.withinRoom(body, court)) return null;
        var center = court.center();
        // The small body can finish a path short of the target. Try safe interior cells
        // nearest the center first; the same actual court cells govern promotion.
        var targets = court.room().stream()
                .filter(at -> at.getY() == center.getY() && Math.abs(at.getX() - center.getX()) <= 1
                        && Math.abs(at.getZ() - center.getZ()) <= 1)
                .sorted(Comparator.comparingDouble((BlockPos at) -> at.distSqr(center))
                        .thenComparingLong(BlockPos::asLong)).toList();
        for (BlockPos at : targets) {
            BlockPos floor = at.below();
            if (!LandReady.at(level, at) || !level.getBlockState(at).isAir() || !level.getFluidState(at).isEmpty()
                    || !level.getBlockState(floor).isFaceSturdy(level, floor, Direction.UP)) continue;
            var delta = Vec3.atBottomCenterOf(at).subtract(body.position());
            var occupied = body.getBoundingBox().move(delta);
            if (level.getBlockCollisions(body, occupied).iterator().hasNext()) continue;
            Path path = body.getNavigation().createPath(at, 0);
            if (path != null && path.canReach() && !path.isDone()) return path;
        }
        return null;
    }

    public static boolean adultHungry(ServerLevel level, TermiteAlateEntity body) {
        var state = forBody(level, body);
        return state != null && state.hungry(level.getGameTime(), state.home.get(body.getUUID()));
    }

    public static void feedAdult(ServerLevel level, TermiteAlateEntity body) {
        var state = forBody(level, body);
        if (state == null) return;
        Home member = state.home.get(body.getUUID());
        if (!state.hungry(level.getGameTime(), member)) return;
        state.home.put(body.getUUID(), member.fed(state.noteNow(level)));
        ColonyManager.get(level).markChanged();
    }

    public static void bodyDied(ServerLevel level, TermiteAlateEntity body) {
        var state = forBody(level, body);
        if (state == null) {
            var departed = departureOfBody(level, body);
            if (departed != null && departed.seal() == null) {
                var colony = ColonyManager.get(level).getColony(body.natal());
                var host = FoodCycle.development(colony);
                if (host != null && host.departures != null
                        && host.departures.recordObservedDeath(body.getUUID(), level.getGameTime())) {
                    host.noteNow(level);
                    ColonyManager.get(level).markChanged();
                }
            }
            return;
        }
        var member = state.home.get(body.getUUID());
        if (member == null) return;
        state.retire(level, body.getUUID(), member, Exit.DEATH);
        state.lost(level, body.getUUID());
        ColonyManager.get(level).markChanged();
    }

    public static CohortView candidates(ServerLevel level, Colony colony, Sex sex) {
        var state = FoodCycle.development(colony);
        if (state == null || !state.active() || !state.clockAllows(level) || !state.runtimeScope(level)
                || !level.getServer().isSameThread() || ColonyManager.get(level).getColony(colony.getId()) != colony
                || !TermiteSandboxSession.get(level).hasNatalAuthority(level, colony)) return new CohortView(false, List.of());
        var list = new ArrayList<Candidate>();
        boolean complete = colony.brood().completeLineageCensus(level);
        Set<UUID> known = new HashSet<>(state.home.keySet());
        for (var member : state.home.entrySet()) {
            if (member.getValue().sex != sex || !state.allowsHome(level, member.getKey())) continue;
            list.add(new Candidate(member.getKey(), sex, Kind.HOME_ADULT));
        }
        for (var young : colony.brood().lineageYoung(level)) {
            var member = young.commitment();
            if (!known.add(member.id()) || !colony.brood().uniqueLineageYoung(level, member)) {
                complete = false;
                continue;
            }
            if (!young.eligible() || LineageBrood.sex(member) != sex || state.ownsMature(member.id())
                    || !state.allowsHome(level, member.id())) continue;
            list.add(new Candidate(member.id(), sex, LineageBrood.isReproductive(member) ? Kind.REPRODUCTIVE_YOUNG : Kind.OPEN_YOUNG));
        }
        list.sort(Comparator.comparing(Candidate::kind).thenComparing(Candidate::member));
        return new CohortView(complete, List.copyOf(list));
    }

    private static @Nullable Candidate matchingCandidate(CohortView view, UUID member) {
        if (!view.complete) return null;
        return view.candidates.stream().filter(c -> c.member.equals(member)).findFirst().orElse(null);
    }

    /** Read both candidates and their shared budget before either is reserved or committed. */
    public static boolean canPreparePair(ServerLevel level, Colony colony, UUID female, UUID male) {
        var state = FoodCycle.development(colony);
        if (state == null || female == null || male == null || female.equals(male)) return false;
        Candidate f = matchingCandidate(candidates(level, colony, Sex.FEMALE), female);
        Candidate m = matchingCandidate(candidates(level, colony, Sex.MALE), male);
        if (f == null || m == null) return false;
        int added = (f.kind == Kind.OPEN_YOUNG ? 1 : 0) + (m.kind == Kind.OPEN_YOUNG ? 1 : 0);
        return state.projectedCapacity(level, added, null);
    }

    public static boolean prepareCandidate(ServerLevel level, Colony colony, UUID member, Sex sex) {
        var state = FoodCycle.development(colony);
        var candidate = matchingCandidate(candidates(level, colony, sex), member);
        if (state == null || candidate == null) return false;
        if (candidate.kind == Kind.HOME_ADULT) return true;
        if (candidate.kind == Kind.OPEN_YOUNG && !state.projectedCapacity(level, 1, null)) return false;
        if (!colony.brood().prepareLineageYoung(level, member, sex)) return false;
        ColonyManager.get(level).markChanged();
        return true;
    }

    @Nullable
    public static TermiteAlateEntity loadedHomeAdult(ServerLevel level, Colony colony, UUID member, Sex sex) {
        if (!(level.getEntity(member) instanceof TermiteAlateEntity body) || !body.isAlive() || body.sex() != sex
                || !colony.getId().equals(body.natal()) || !ownsBody(level, body)) return null;
        return body;
    }

    /** The reset authority may record exact issued identities without loading their bodies. */
    @Nullable
    public static Map<UUID, Sex> issuedHomeMembers(ServerLevel level, Colony colony) {
        var state = FoodCycle.development(colony);
        if (state == null || !state.active() || !state.clockAllows(level)) return null;
        var result = new LinkedHashMap<UUID, Sex>();
        state.home.forEach((id, record) -> { if (record.issued) result.put(id, record.sex); });
        return Map.copyOf(result);
    }

    /** Live issued roster plus exact terminal evidence; never infer a body from an unissued away record. */
    @Nullable
    public static Map<UUID, Sex> resetHomeMembers(ServerLevel level, Colony colony) {
        var issued = issuedHomeMembers(level, colony);
        var state = FoodCycle.development(colony);
        if (issued == null || state == null || !state.runtimeScope(level)) return null;
        var result = new LinkedHashMap<>(issued);
        for (var retired : state.retired.entrySet()) {
            // Older STARVATION records do not prove the adult was ever materialized.
            if (retired.getValue().reason != Exit.STARVATION) result.put(retired.getKey(), retired.getValue().sex);
        }
        for (UUID id : result.keySet()) if (!state.allowsHome(level, id)) return null;
        return Map.copyOf(result);
    }

    public static List<TermiteAlateEntity> homeFeedingBodies(ServerLevel level, Colony colony) {
        var state = FoodCycle.development(colony);
        if (state == null || !state.active()) return List.of();
        var list = new ArrayList<TermiteAlateEntity>();
        state.home.forEach((id, home) -> {
            var body = loadedHomeAdult(level, colony, id, home.sex);
            if (body != null) list.add(body);
        });
        return list;
    }

    boolean stagingPromotion;

    /** No discard or event may run between these journal writes and binding the replacement pair. */
    static boolean retireForPromotion(ServerLevel level, Colony colony, UUID female, UUID male) {
        var queen = loadedHomeAdult(level, colony, female, Sex.FEMALE);
        var king = loadedHomeAdult(level, colony, male, Sex.MALE);
        var state = FoodCycle.development(colony);
        if (state == null || king == null || queen == null || !Phase8Trial.isReservedHomeMember(colony, female)
                || !Phase8Trial.isReservedHomeMember(colony, male)) return false;
        state.retire(level, female, state.home.get(female), Exit.PROMOTION);
        state.retire(level, male, state.home.get(male), Exit.PROMOTION);
        ColonyManager.get(level).markChanged();
        return true;
    }

    /** Prepared sandbox route; callers must separately match and authorize the disposable scene. */
    @Nullable
    public static TermiteAlateEntity seedHomeAdultForControlledTrial(ServerLevel level, Colony colony, UUID id, Sex sex, BlockPos pos) {
        var state = FoodCycle.development(colony);
        long now = level.getGameTime();
        return state != null && state.active() && state.issue(level, List.of(
                new Issue(id, new Home(sex, now, now, false), Vec3.atBottomCenterOf(pos), false)), true)
                ? loadedHomeAdult(level, colony, id, sex) : null;
    }

    @Nullable
    public static TermiteAlateEntity seedHomeAdultForTests(ServerLevel level, Colony colony, UUID id, Sex sex, BlockPos pos) {
        return seedHomeAdultForControlledTrial(level, colony, id, sex, pos);
    }

    /** Prepare both or neither. Does not run from ordinary colony ticks. */
    public static boolean seedHomePairForControlledTrial(ServerLevel level, Colony colony, UUID female, BlockPos femalePos,
                                                         UUID male, BlockPos malePos) {
        var state = FoodCycle.development(colony);
        if (state == null || !state.active() || female.equals(male) || femalePos.equals(malePos)) return false;
        long now = level.getGameTime();
        return state.issue(level, List.of(
                new Issue(female, new Home(Sex.FEMALE, now, now, false), Vec3.atBottomCenterOf(femalePos), false),
                new Issue(male, new Home(Sex.MALE, now, now, false), Vec3.atBottomCenterOf(malePos), false)), true);
    }

    private static int format(boolean flight, boolean archived) {
        if (archived) return flight ? FLIGHT_ARCHIVE : HOME_ARCHIVE;
        return flight ? FLIGHT_FORMAT : FORMAT;
    }

    private void validateBroodCycle() {
        if (clock < 0 || clock == Long.MAX_VALUE || lastBroodMeal > clock || qualifyingSince < -1
                || lastBroodMeal < qualifyingSince || (qualifyingSince == -1) != (lastBroodMeal == -1))
            throw new IllegalArgumentException("Invalid brood cycle");
    }

    void save(CompoundTag tag) {
        if (!active()) return;
        validateBroodCycle();
        var data = new CompoundTag();
        int older = Math.max(0, retired.size() - RECENT_RETIREMENTS);
        data.putInt("format", format(departures != null, older != 0));
        data.putUUID("owner", colony.getId());
        data.putLong("clock", clock);
        data.putLong("qualifyingSince", qualifyingSince);
        data.putLong("lastBroodMeal", lastBroodMeal);
        var adults = new ListTag();
        home.forEach((id, row) -> {
            var entry = new CompoundTag();
            entry.putUUID("member", id);
            entry.putString("sex", row.sex.name());
            entry.putLong("born", row.bornAt);
            entry.putLong("fed", row.fedAt);
            entry.putBoolean("issued", row.issued);
            adults.add(entry);
        });
        data.put("home", adults);
        var terminal = new ListTag();
        var receipts = retired.entrySet().iterator();
        if (older > 0) {
            // Keep exact identity, sex, time and disposition. This is not a probabilistic filter.
            var words = new long[older * WORDS_PER_RETIREMENT];
            for (int i = 0; i < words.length; i += WORDS_PER_RETIREMENT) {
                var olderRow = receipts.next();
                var receipt = olderRow.getValue();
                words[i] = olderRow.getKey().getMostSignificantBits();
                words[i + 1] = olderRow.getKey().getLeastSignificantBits();
                words[i + 2] = receipt.at;
                words[i + 3] = receipt.reason.code | (receipt.sex == Sex.MALE ? 16 : 0);
            }
            data.putLongArray(PRIOR_KEY, words);
        }
        while (receipts.hasNext()) {
            var row = receipts.next();
            var id = row.getKey();
            var receipt = row.getValue();
            var entry = new CompoundTag();
            entry.putUUID("member", id);
            entry.putString("sex", receipt.sex.name());
            entry.putLong("at", receipt.at);
            entry.putString("reason", receipt.reason.name());
            terminal.add(entry);
        }
        data.put("retired", terminal);
        if (departures != null) data.put(FLIGHT_KEY, departures.save());
        tag.put(KEY, data);
    }

    void load(CompoundTag full, CompoundTag food) {
        home.clear();
        retired.clear();
        departures = null;
        clock = 0;
        qualifyingSince = lastBroodMeal = -1;
        boolean hasRoyal = full.contains(com.antcolonies.colony.RoyalLineage.KEY);
        if (food.getAllKeys().stream().anyMatch(k -> k.startsWith(KEY) && !k.equals(KEY))
                || hasRoyal != food.contains(KEY)) throw new IllegalArgumentException("Missing/unknown lineage companion");
        if (!hasRoyal) return;
        if (!full.contains(com.antcolonies.colony.RoyalLineage.KEY, Tag.TAG_COMPOUND) || !food.contains(KEY, Tag.TAG_COMPOUND))
            throw new IllegalArgumentException("Unsupported lineage development owner marker");
        var data = food.getCompound(KEY);
        boolean containsFlight = data.contains(FLIGHT_KEY, Tag.TAG_COMPOUND);
        boolean hasEarlier = data.contains(PRIOR_KEY, Tag.TAG_LONG_ARRAY);
        var expectedKeys = new HashSet<>(RECORD_KEYS);
        if (containsFlight) expectedKeys.add(FLIGHT_KEY);
        if (hasEarlier) expectedKeys.add(PRIOR_KEY);
        if (!data.getAllKeys().equals(expectedKeys) || !data.contains("format", Tag.TAG_INT)
                || data.getInt("format") != format(containsFlight, hasEarlier) || !data.hasUUID("owner")
                || !colony.getId().equals(data.getUUID("owner")) || !data.contains("clock", Tag.TAG_LONG) || !data.contains("qualifyingSince", Tag.TAG_LONG)
                || !data.contains("lastBroodMeal", Tag.TAG_LONG) || !data.contains("home", Tag.TAG_LIST)
                || !data.contains("retired", Tag.TAG_LIST))
            throw new IllegalArgumentException("Malformed home development for " + colony.getId());
        clock = data.getLong("clock");
        qualifyingSince = data.getLong("qualifyingSince");
        lastBroodMeal = data.getLong("lastBroodMeal");
        // Earlier writers could clear only the start after an unmarked, already-expired meal.
        // Only repair that strictly expired orphan in a known format; never confer eligibility.
        if (qualifyingSince == -1 && lastBroodMeal >= 0 && clock > lastBroodMeal
                && clock - lastBroodMeal > Phase8Trial.broodCycleTicks(colony)) {
            lastBroodMeal = -1;
        }
        validateBroodCycle();
        ListTag all = (ListTag) data.get("home");
        if (all.size() > HOME_CAP || !all.isEmpty() && all.getElementType() != Tag.TAG_COMPOUND)
            throw new IllegalArgumentException("Invalid home capacity");
        for (int i = 0; i < all.size(); i++) {
            CompoundTag entry = all.getCompound(i);
            if (!entry.getAllKeys().equals(HOME_KEYS) || !entry.hasUUID("member") || !entry.contains("sex", Tag.TAG_STRING) || !entry.contains("born", Tag.TAG_LONG)
                    || !entry.contains("fed", Tag.TAG_LONG) || !entry.contains("issued", Tag.TAG_BYTE))
                throw new IllegalArgumentException("Malformed home alate");
            UUID member = entry.getUUID("member");
            long born = entry.getLong("born"), fed = entry.getLong("fed");
            if (born < 0 || fed < born || fed > clock || entry.getByte("issued") < 0 || entry.getByte("issued") > 1
                    || home.putIfAbsent(member, new Home(Sex.valueOf(entry.getString("sex")), born, fed, entry.getBoolean("issued"))) != null)
                throw new IllegalArgumentException("Invalid/duplicate home alate " + member);
        }
        ListTag receipts = (ListTag) data.get("retired");
        if (receipts.size() > RECENT_RETIREMENTS || hasEarlier && receipts.size() != RECENT_RETIREMENTS
                || !receipts.isEmpty() && receipts.getElementType() != Tag.TAG_COMPOUND)
            throw new IllegalArgumentException("Invalid lineage receipt capacity");
        if (hasEarlier) {
            long[] words = data.getLongArray(PRIOR_KEY);
            if (words.length == 0 || words.length % WORDS_PER_RETIREMENT != 0
                    || words.length / WORDS_PER_RETIREMENT > remainingHistory() - RECENT_RETIREMENTS)
                throw new IllegalArgumentException("Invalid retirement history length");
            for (int i = 0; i < words.length; i += WORDS_PER_RETIREMENT) {
                var id = new UUID(words[i], words[i + 1]);
                long at = words[i + 2], code = words[i + 3];
                var sex = (code & 16L) == 0 ? Sex.FEMALE : Sex.MALE;
                var reason = Exit.fromCode(code & ~16L);
                if (at < 0 || at > clock || home.containsKey(id)
                        || retired.putIfAbsent(id, new Retired(sex, at, reason)) != null)
                    throw new IllegalArgumentException("Invalid or repeated older retirement");
            }
        }
        for (int i = 0; i < receipts.size(); i++) {
            var entry = receipts.getCompound(i);
            if (!entry.getAllKeys().equals(RETIRED_KEYS) || !entry.hasUUID("member") || !entry.contains("sex", Tag.TAG_STRING)
                    || !entry.contains("at", Tag.TAG_LONG) || !entry.contains("reason", Tag.TAG_STRING))
                throw new IllegalArgumentException("Malformed lineage terminal receipt");
            UUID member = entry.getUUID("member");
            long at = entry.getLong("at");
            if (at < 0 || at > clock || home.containsKey(member)
                    || retired.putIfAbsent(member, new Retired(Sex.valueOf(entry.getString("sex")), at,
                            Exit.valueOf(entry.getString("reason")))) != null)
                throw new IllegalArgumentException("Invalid/duplicate adult receipt " + member);
        }
        validatePromotedTenure(full.getCompound(RoyalLineage.KEY));
        if (containsFlight) {
            var raw = data.getCompound(FLIGHT_KEY);
            var blocked = new HashSet<>(home.keySet());
            blocked.addAll(retired.keySet());
            if (!raw.hasUUID("arena")) throw new IllegalArgumentException("Missing 8B arena heading");
            departures = Phase8DepartureLedger.read(raw, colony.getId(), raw.getUUID("arena"), colony.getCenter(), clock, blocked)
                    .orElseThrow(() -> new IllegalArgumentException("Unsupported 8B departure ledger"));
            if (!departures.matchesHousehold(full.getCompound(RoyalLineage.KEY).getLong("generation")))
                throw new IllegalArgumentException("Departure does not match natal garden or generation");
        }
    }

    /**
     * A second loss replaces RESTORED with a fresh attempt. The two permanent promotion
     * receipts still identify the actual start of this tenure, even in the compact archive.
     * Never apply this to generation-one parents or newly sealed daughters.
     */
    private void validatePromotedTenure(CompoundTag royal) {
        if (royal.getLong("generation") <= 1) return;
        if (!royal.hasUUID("queenMember") || !royal.hasUUID("kingMember"))
            throw new IllegalArgumentException("Missing promoted members");
        var queen = retired.get(royal.getUUID("queenMember"));
        var king = retired.get(royal.getUUID("kingMember"));
        if (queen == null || king == null || queen.reason != Exit.PROMOTION || king.reason != Exit.PROMOTION
                || queen.sex != Sex.FEMALE || king.sex != Sex.MALE || queen.at != king.at)
            throw new IllegalArgumentException("Promoted members do not share a matching appointment");
        var attempt = royal.getCompound("attempt");
        long q = royal.getLong("queenDiedAt"), k = royal.getLong("kingDiedAt");
        if (queen.at > royal.getLong("clockAt")
                || q != RoyalLineage.NO_TIME && q < queen.at || k != RoyalLineage.NO_TIME && k < queen.at
                || royal.contains("firstPaidEgg") && royal.getCompound("firstPaidEgg").getLong("at") < queen.at
                || RoyalLineage.Status.RESTORED.name().equals(attempt.getString("status"))
                        && attempt.getLong("resolvedAt") != queen.at)
            throw new IllegalArgumentException("History disagrees with the recorded promotion");
    }
}
