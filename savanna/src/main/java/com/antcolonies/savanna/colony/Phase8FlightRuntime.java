package com.antcolonies.savanna.colony;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Predicate;

import com.antcolonies.colony.Colony;
import com.antcolonies.colony.ColonyManager;
import com.antcolonies.colony.LandReady;
import com.antcolonies.colony.LineageBrood.Sex;
import com.antcolonies.entity.AbstractAntEntity;
import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.colony.Phase8DepartureAuthority.StarterProof;
import com.antcolonies.savanna.colony.Phase8FlankTrial.Side;
import com.antcolonies.savanna.colony.Phase8FlightClock.LaunchGates;
import com.antcolonies.savanna.colony.Phase8FlightMotion.Action;
import com.antcolonies.savanna.entity.TermiteAlateEntity;
import com.antcolonies.savanna.entity.TermiteSoldierEntity;
import com.antcolonies.savanna.entity.TermiteWorkerEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * Local Phase 8B coordinator. An active, exact versioned arena supplies current ownership on each tick.
 * The C2 parent ledger owns departures; C4 owns physical outlet writes, reciprocal pair rows and plot claims.
 * Everything held here is a bounded transient work choice, not authority or a replayable launch record.
 */
public final class Phase8FlightRuntime {
    private static final LaunchGates READ_CLOCK = new LaunchGates(true, true, true, false);
    private static final int PREPARE_TICKS = 40;
    // Leave at least six decision slots within the original witness life after the first eligible dusk.
    private static final long PICKUP_LEAD = Phase8DepartureAuthority.STARTER_PROOF_TICKS - 120;
    private static final int RETRY_EVERY = 20;
    private static final int STUCK_TICKS = 100;
    private static final int MAX_CANDIDATES = 64;

    public record Weather(long skyTime, boolean raining) {}

    public interface Scope {
        UUID id();
        List<Colony> parents(ServerLevel level);
        Predicate<AABB> bounds();
        Weather weather(ServerLevel level, Colony parent);
        /** Never treat an unrecognized sky history as a fresh night. */
        default long firstDawn(ServerLevel level, Colony parent, Phase8FlightProgress p) { return -1; }
        boolean controlledPrepared(ServerLevel level, Colony parent);
        boolean ownsFlank(ServerLevel level, Colony parent, Side side);
        boolean outletOpen(ServerLevel level, Colony parent, Side side);
        boolean writeOutlet(ServerLevel level, Colony parent, Side side, boolean open);
        List<Phase8Tandem.Pair> pairs();
        boolean writePair(@Nullable Phase8Tandem.Pair before, @Nullable Phase8Tandem.Pair after);
        default boolean settlementOwns(UUID pair) { return false; }
        /** Positive canonical claim/seal authority, even when the original tandem row was already removed. */
        default boolean settlementOwnsMember(Phase8Tandem.Member member) { return false; }
        @Nullable BlockPos nextWaypoint(ServerLevel level, Phase8Tandem.Pair pair, TermiteAlateEntity female,
                TermiteAlateEntity male);
        void trySettle(ServerLevel level, Phase8Tandem.Pair pair, TermiteAlateEntity female, TermiteAlateEntity male);
    }

    private record Outlet(UUID colony, Side side) {}
    private record PreparedStarter(StarterProof proof, long at, Vec3 feet) {}
    private record Approach(@Nullable Side side, long seen, Phase8HomeRoute route) {}
    private record Retry(Side side, long until) {}
    private record Present(Colony parent, TermiteAlateEntity body, Phase8DepartureLedger.Entry row) {}

    /** A bounded, in-memory observation of an actual commit. Never an authority read or a replayable permit. */
    public record LaunchObservation(UUID member, @Nullable BlockPos source, long observedAt, @Nullable Vec3 contactFeet,
                                    Side side, UUID worker, UUID guard, long departedAt) {}

    private static final class Work {
        @Nullable Phase8FlankDuty worker;
        @Nullable Phase8FlankDuty guard;
        long seen = -1;
        int ticks;
        String result = "idle";
        long handled = -1;

        boolean present() {
            return worker != null && guard != null && worker.present() && guard.present();
        }

        void release() {
            if (worker != null) worker.release();
            if (guard != null) guard.release();
            worker = guard = null;
            ticks = 0;
        }
    }

    private static final class Audit {
        long routes;
        String female = "waiting", male = "waiting", progress = "not started";

        void note(Sex sex, String detail) {
            if (sex == Sex.MALE) male = detail;
            else female = detail;
        }
    }

    private final Map<UUID, Audit> diary = new HashMap<>(2);
    private final Map<UUID, Retry> retry = new HashMap<>(16);
    private final Map<UUID, Long> resting = new HashMap<>();
    private final LinkedHashMap<UUID, LaunchObservation> launches = new LinkedHashMap<>();

    public @Nullable LaunchObservation getLaunch(UUID member) { return launches.get(member); }

    public String diagnostics(UUID parent) {
        var a = diary.get(parent);
        if (a == null) return "No current flight observations.";
        return "W=" + sideStatus(parent, Side.WEST) + " E=" + sideStatus(parent, Side.EAST)
                + " female=" + a.female + " male=" + a.male + " last=" + a.progress + " homeRoutes=" + a.routes;
    }

    private String sideStatus(UUID parent, Side side) {
        var work = outlets.get(new Outlet(parent, side));
        return work == null ? "idle" : work.result;
    }

    private static final class Blockage {
        long seen = -1;
        int ticks;
    }

    private final Map<Outlet, Work> outlets = new HashMap<>(4);
    private final Map<UUID, PreparedStarter> pickup = new HashMap<>(16);
    private final Map<UUID, Approach> approaches = new HashMap<>(16);
    private final Map<UUID, Blockage> obstructions = new HashMap<>();
    private long lastTick = -1;

    public void tick(ServerLevel level, Scope scope) {
        long now = level.getGameTime();
        if (!level.getServer().isSameThread() || now <= lastTick) return;
        if (now - lastTick > 1) {
            pickup.clear();
            approaches.clear();
        }
        lastTick = now;
        var parents = List.copyOf(scope.parents(level));
        if (parents.size() > 2 || parents.stream().map(Colony::getId).distinct().count() != parents.size()) return;
        var actual = new HashMap<UUID, Present>();
        pickup.entrySet().removeIf(e -> now - e.getValue().at() > Phase8DepartureAuthority.STARTER_PROOF_TICKS
                || !(level.getEntity(e.getKey()) instanceof TermiteAlateEntity body) || !body.isAlive()
                || !LandReady.at(level, body.blockPosition()) || !level.isPositionEntityTicking(body.blockPosition()));
        approaches.entrySet().removeIf(e -> now - e.getValue().seen() > 500);
        resting.values().removeIf(until -> now >= until);
        retry.values().removeIf(at -> now >= at.until());
        for (Colony parent : parents) {
            if (!Phase8Trial.active(parent) || ColonyManager.get(level).getColony(parent.getId()) != parent) continue;
            if (level.isPositionEntityTicking(parent.getCenter()) && !parent.away().isAway(level)) {
                sampleAndPrepare(level, scope, parent);
            }
            for (var row : Phase8Development.departures(level, parent, scope.id())) {
                var p = row.progress();
                if (actual.size() >= MAX_CANDIDATES || row.seal() != null || !p.natal().equals(parent.getId())
                        || scope.settlementOwnsMember(new Phase8Tandem.Member(p.member(), p.natal(), p.sex()))
                        || !(level.getEntity(p.member()) instanceof TermiteAlateEntity body)
                        || !Phase8FlightMotion.owns(level, body, p) || !LandReady.at(level, body.blockPosition())
                        || !scope.bounds().test(body.getBoundingBox())) continue;
                var entry = new Present(parent, body, row);
                if (row.airborne()) airborne(level, scope, entry);
                if (row.grounded()) actual.put(p.member(), entry);
            }
        }
        for (var work : outlets.values()) if (work.handled != now) work.release();
        obstructions.entrySet().removeIf(e -> now - e.getValue().seen > 1);
        ground(level, scope, actual);
    }

    private void sampleAndPrepare(ServerLevel level, Scope scope, Colony parent) {
        long now = level.getGameTime();
        Weather weather = scope.weather(level, parent);
        if (weather.skyTime() < 0 || !Phase8Development.observeFlightClock(level, parent, scope.id(),
                weather.skyTime(), weather.raining())) return;
        var time = Phase8Development.flightClock(level, parent, scope.id(), READ_CLOCK);
        if (time == null) return;
        var audit = diary.computeIfAbsent(parent.getId(), id -> new Audit());
        long phase = weather.skyTime() % Phase8FlightClock.DAY_TICKS;
        long beforeDusk = Phase8FlightClock.DUSK_START - phase;
        // Clock permission also spans the entire gap between two unspent dusks. Do not post a
        // full-day shift, leave unused holes open or spend the male's witness in that gap.
        boolean imminent = time.mayDepart() || beforeDusk > 0 && beforeDusk <= Phase8FlightClock.MIN_RAIN_TICKS;
        boolean prepare = time.preparationOpen() && imminent && royals(level, parent) && fed(level, scope, parent);
        var ready = new ArrayList<Side>(2);
        var open = new ArrayList<Side>(2);
        for (Side side : Side.values()) {
            boolean staffed = prepareFlank(level, scope, parent, side, prepare, audit);
            if (staffed) ready.add(side);
            if (prepare && scope.outletOpen(level, parent, side)) {
                var f = Phase8FlankTrial.flank(parent.getCenter(), side);
                if (!alarm(level, parent, f) && apertureVeto(level, f) == null) open.add(side);
            }
        }
        if (!prepare) return;
        if (now % RETRY_EVERY == Math.floorMod(parent.getId().hashCode(), RETRY_EVERY)) {
            homeAdults(level, scope, parent, open, ready, now, time.mayDepart() || beforeDusk <= PICKUP_LEAD, audit);
        }
        // Only advance an already selected live HOME route here. Never plan paths on this tick loop.
        if (!approaches.isEmpty()) {
            for (var adult : Phase8Development.loadedHomeAdults(level, parent)) {
                var approach = approaches.get(adult.getUUID());
                if (approach == null) continue;
                var side = approach.side();
                var movement = side != null && !open.contains(side) ? Phase8HomeRoute.Step.BLOCKED
                        : approach.route().step(level, parent, adult, scope.bounds());
                if (movement == Phase8HomeRoute.Step.MOVING) continue;
                approaches.remove(adult.getUUID());
                if (movement == Phase8HomeRoute.Step.BLOCKED && side != null)
                    retry.put(adult.getUUID(), new Retry(side, now + 80));
                audit.note(adult.sex(), (side == null ? "bed" : side.name()) + "-" + movement);
            }
        }
    }

    private static boolean fed(ServerLevel level, Scope scope, Colony parent) {
        return scope.controlledPrepared(level, parent) || Phase8Development.reproductiveReady(level, parent);
    }

    private static boolean royals(ServerLevel level, Colony parent) {
        return parent.royalLineage().filter(p -> p.hasLivingPair()
                && parent.getQueen(level) != null && parent.getKing(level) != null).isPresent();
    }

    /** Guarded native approach plus a timed action at the actual interior face. */
    private boolean prepareFlank(ServerLevel level, Scope scope, Colony c, Side side, boolean wantOpen, Audit audit) {
        long now = level.getGameTime();
        var work = outlets.computeIfAbsent(new Outlet(c.getId(), side), unused -> new Work());
        work.handled = now;
        var f = Phase8FlankTrial.flank(c.getCenter(), side);
        if (!scope.ownsFlank(level, c, side) || !LandReady.round(level, f.plug(), 2)
                || !LandReady.round(level, f.worker(), 1)) {
            work.release();
            return status(level, c, side, work, "unowned-or-unloaded");
        }
        boolean open = scope.outletOpen(level, c, side);
        if (!wantOpen && !open || alarm(level, c, f)) {
            work.release();
            return status(level, c, side, work, !wantOpen && !open ? "closed" : "alarm");
        }
        String veto = apertureVeto(level, f);
        if (!wantOpen && veto == null) veto = closeVeto(level, c, f);
        // Workers cannot remedy foreign blocks, water or unloaded land. Do not keep posting them there.
        if (veto != null && !"outside-member".equals(veto) && !"occupied-mouth".equals(veto)) {
            work.release();
            return status(level, c, side, work, veto);
        }
        // Keep a bounded closing shift even during short occupancy. An attendant itself may be
        // outside on its ordinary patrol; it must walk back first, not be dismissed at the rim.
        work.worker = duty(level, scope, c, side, work.worker, f.worker(), true);
        work.guard = duty(level, scope, c, side, work.guard, f.guard(), false);
        if (!work.present() || veto != null) {
            work.ticks = 0;
            return status(level, c, side, work, veto != null ? veto
                    : work.worker == null ? "need-builder" : work.guard == null ? "need-guard" : "approaching");
        }
        if (wantOpen == open) {
            work.ticks = 0;
            return status(level, c, side, work, "ready");
        }
        work.ticks = now - work.seen == 1 ? work.ticks + 1 : 1;
        work.seen = now;
        if (work.ticks < PREPARE_TICKS) return status(level, c, side, work, wantOpen ? "opening" : "closing");
        work.ticks = 0;
        if (!scope.writeOutlet(level, c, side, wantOpen)) return status(level, c, side, work, "write-refused");
        SavannaMod.LOGGER.info("[p8-outlet] t={} colony={} side={} open={} worker={} guard={}",
                now, c.getId(), side, wantOpen, work.worker.actor.getUUID(), work.guard.actor.getUUID());
        audit.progress = (wantOpen ? "opened-" : "closed-") + side + "@" + now;
        if (!wantOpen) work.release();
        return status(level, c, side, work, wantOpen ? "ready" : "closed");
    }

    private static boolean status(ServerLevel level, Colony parent, Side side, Work work, String reason) {
        work.result = reason;
        if (trace(level, parent) && !reason.equals("closed")) {
            var w = work.worker == null ? null : work.worker.actor;
            var g = work.guard == null ? null : work.guard.actor;
            SavannaMod.LOGGER.info("[p8-crew] t={} colony={} side={} reason={} paid={} worker={}:{}:{} guard={}:{}:{}",
                    level.getGameTime(), parent.getId(), side, reason, work.ticks,
                    w == null ? null : w.getUUID(), w == null ? null : w.position(), w == null ? null : w.runningGoals(),
                    g == null ? null : g.getUUID(), g == null ? null : g.position(), g == null ? null : g.runningGoals());
        }
        return "ready".equals(reason);
    }

    private @Nullable Phase8FlankDuty duty(ServerLevel level, Scope scope, Colony parent, Side side,
            @Nullable Phase8FlankDuty prior, BlockPos post, boolean worker) {
        long now = level.getGameTime();
        if (prior != null) {
            if (prior.retain(level, parent)) return prior;
            resting.put(prior.actor.getUUID(), now + 100);
            prior.release();
        }
        if (now % RETRY_EVERY != side.ordinal() * 3) return null;
        var other = outlets.get(new Outlet(parent.getId(), side == Side.WEST ? Side.EAST : Side.WEST));
        var taken = other == null ? null : worker ? other.worker : other.guard;
        var allowed = scope.bounds();
        var candidate = parent.population().realMembers(level).stream()
                .filter(a -> worker ? a instanceof TermiteWorkerEntity : a instanceof TermiteSoldierEntity)
                .filter(a -> (taken == null || taken.actor != a) && !resting.containsKey(a.getUUID())
                        && allowed.test(a.getBoundingBox()) && post.distSqr(a.blockPosition()) <= 20 * 20
                        && Phase8FlankDuty.available(level, parent, a))
                .min(Comparator.comparingDouble(a -> post.distSqr(a.blockPosition()))).orElse(null);
        return candidate == null ? null : new Phase8FlankDuty(candidate, post, allowed);
    }

    private static boolean alarm(ServerLevel level, Colony c, Phase8FlankTrial.Flank f) {
        return c.isAlarmed(level, f.worker()) || c.isAlarmed(level, f.guard()) || c.isAlarmed(level, f.plug())
                || c.isAlarmed(level, f.plug().above());
    }

    private static @Nullable String apertureVeto(ServerLevel level, Phase8FlankTrial.Flank f) {
        if (!LandReady.round(level, f.plug(), 2)) return "aperture-unloaded";
        if (!level.isEmptyBlock(f.plug().above()) || !level.isEmptyBlock(f.plug().above(2))) return "foreign-cover";
        for (var d : Direction.Plane.HORIZONTAL)
            if (!level.getFluidState(f.plug().relative(d)).isEmpty()) return "wet-neighbor";
        var mouth = new AABB(f.plug()).minmax(new AABB(f.plug().above(2))).inflate(.025);
        return level.getEntitiesOfClass(LivingEntity.class, mouth, LivingEntity::isAlive).isEmpty()
                ? null : "occupied-mouth";
    }

    private static @Nullable String closeVeto(ServerLevel level, Colony colony, Phase8FlankTrial.Flank flank) {
        var outside = flank.plug().above();
        if (!LandReady.round(level, outside, 6)) return "closure-radius-unloaded";
        return level.getEntitiesOfClass(AbstractAntEntity.class, new AABB(outside).inflate(6, 1, 6),
                a -> a.isAlive() && colony.getId().equals(a.getColonyId())
                        && a.getBoundingBox().maxY > outside.getY() && !colony.nest().isInside(level, a.blockPosition())).isEmpty()
                ? null : "outside-member";
    }

    private void homeAdults(ServerLevel level, Scope scope, Colony parent, List<Side> open, List<Side> ready,
            long now, boolean seekStarter, Audit audit) {
        // If both are at their posts, consider the more time-limited witness first.
        var roster = Phase8Development.loadedHomeAdults(level, parent).stream()
                .sorted(Comparator.comparingInt(a -> a.sex() == Sex.MALE ? 0 : 1)).toList();
        for (var adult : roster) {
            var id = adult.getUUID();
            if (Phase8Trial.isReservedHomeMember(parent, id) || !scope.bounds().test(adult.getBoundingBox())
                    || adult.isPassenger() || adult.isNoAi() || parent.isAlarmed(level, adult.blockPosition())) {
                approaches.remove(id);
                continue;
            }
            var source = pickup.get(id);
            if (source != null) {
                var state = Phase8DepartureAuthority.checkStarter(level, parent, adult, source.proof());
                if (state != Phase8DepartureAuthority.Contact.VALID) {
                    SavannaMod.LOGGER.info("[p8-starter-veto] t={} member={} age={} reason={}", now, id, now - source.at(), state);
                    pickup.remove(id);
                    approaches.remove(id);
                    source = null;
                }
            }
            if (adult.sex() == Sex.MALE && source == null) {
                if (!seekStarter) {
                    audit.note(Sex.MALE, "waiting-for-dusk-approach");
                    continue;
                }
                var beds = Phase8Development.starterBeds(level, parent).stream()
                        .sorted(Comparator.comparingInt((BlockPos b) -> Phase8HomeRoute.bedCost(level, b))
                                .thenComparingDouble(b -> b.distSqr(adult.blockPosition()))).toList();
                for (var bed : beds) {
                    if (!adult.onGround()) break;
                    var proof = Phase8DepartureAuthority.observeStarter(level, parent, adult, bed).orElse(null);
                    if (proof == null) continue;
                    source = new PreparedStarter(proof, now, adult.position());
                    pickup.put(id, source);
                    approaches.remove(id);
                    audit.progress = "contact@" + now;
                    SavannaMod.LOGGER.info("[p8-starter-contact] t={} colony={} member={} natalBed={} actualFeet={}",
                            now, parent.getId(), id, bed, adult.position());
                    break;
                }
                if (source == null) {
                    var previous = approaches.get(id);
                    if (previous == null || previous.side() != null || !beds.contains(previous.route().destination())) {
                        approaches.remove(id);
                        if (!beds.isEmpty() && adult.onGround()) {
                            audit.routes++;
                            var path = Phase8HomeRoute.plan(level, parent, adult, beds, scope.bounds());
                            if (path != null) approaches.put(id, new Approach(null, now, path));
                        }
                    }
                    denied(level, parent, adult, beds.isEmpty() ? "no-live-source"
                            : approaches.containsKey(id) ? "seeking-bed" : "bed-unreachable", beds);
                    continue;
                }
            }
            if (open.isEmpty()) {
                approaches.remove(id);
                denied(level, parent, adult, "no-clear-open-flank", source == null ? "-" : now - source.at());
                continue;
            }
            var previous = approaches.get(id);
            var failed = retry.get(id);
            // Never let an old open-but-unattended side outrank a currently ready route.
            var choices = open.stream().sorted(Comparator
                    .comparingInt((Side s) -> failed != null && failed.side() == s ? 2 : ready.contains(s) ? 0 : 1)
                    .thenComparingInt(s -> previous != null && previous.side() == s ? 0 : 1)
                    .thenComparingDouble(s -> Phase8FlankTrial.flank(parent.getCenter(), s).worker().distSqr(adult.blockPosition())))
                    .toList();
            for (Side side : choices) {
                var f = Phase8FlankTrial.flank(parent.getCenter(), side);
                if (!adult.onGround()) break;
                if (!f.worker().equals(adult.blockPosition()) || Phase8FlightMotion.emergence(level, adult,
                        f.plug().above(), scope.bounds()) == Phase8FlightMotion.Clearance.OUTSIDE) {
                    if (previous != null && previous.side() == side) break;
                    audit.routes++;
                    var path = Phase8HomeRoute.plan(level, parent, adult, List.of(f.worker()), scope.bounds());
                    if (path == null) {
                        denied(level, parent, adult, "unreachable-" + side, f.worker());
                        continue;
                    }
                    approaches.put(id, new Approach(side, now, path));
                    audit.note(adult.sex(), "walking-" + side);
                    break;
                }
                approaches.remove(id);
                var gate = liveGate(level, scope, parent, side);
                var time = Phase8Development.flightClock(level, parent, scope.id(), gate);
                if (time == null || !time.mayDepart()) {
                    denied(level, parent, adult, "clock-or-gate-" + side, gate);
                    break;
                }
                var permit = Phase8DepartureAuthority.authorize(level, parent, adult,
                        source == null ? null : source.proof()).orElse(null);
                if (permit == null) {
                    denied(level, parent, adult, "C1-permit", parent.royalLineage().orElse(null));
                    pickup.remove(id);
                    break;
                }
                var plan = Phase8FlightMotion.inspectPlan(level, adult, parent.getCenter(), f.plug().above(),
                        time.spell(), scope.bounds());
                var course = plan.course();
                if (course == null) {
                    denied(level, parent, adult, plan.reason(), side);
                    retry.put(id, new Retry(side, now + 320));
                    continue;
                }
                var row = Phase8FlightProgress.departure(id, parent.getId(), adult.sex(), permit.key().generation(),
                        time.spell(), now, course, permit.starter() == null ? null : permit.starter().token());
                // Refresh after planning, not from a stale earlier observation of this or the other flank.
                var actual = liveGate(level, scope, parent, side);
                var work = outlets.get(new Outlet(parent.getId(), side));
                if (actual.open() && Phase8Development.commitDeparture(level, parent, adult, scope.id(), permit, row, actual)) {
                    pickup.remove(id);
                    retry.remove(id);
                    var receipt = permit.starter();
                    if (launches.size() >= 16) launches.pollFirstEntry();
                    var seen = new LaunchObservation(id, receipt == null ? null : receipt.source(),
                            receipt == null ? -1 : receipt.observedAt(), source == null ? null : source.feet(),
                            side, work.worker.actor.getUUID(), work.guard.actor.getUUID(), now);
                    launches.put(id, seen);
                    audit.note(adult.sex(), "departed-" + side + "@" + now);
                    audit.progress = "departure@" + now;
                    SavannaMod.LOGGER.info("[p8-departure] t={} colony={} member={} sex={} spell={} outlet={} landing={} mode={} "
                                    + "crew={} witnessAge={}",
                            now, parent.getId(), id, adult.sex(), time.spell(), course.outlet(), course.landing(),
                            scope.controlledPrepared(level, parent) ? "prepared" : "unassisted", seen,
                            source == null ? -1 : now - source.at());
                    return; // One real release per parent per decision slot.
                }
                denied(level, parent, adult, "C2-CAS", row);
                break;
            }
        }
    }

    private LaunchGates liveGate(ServerLevel level, Scope scope, Colony parent, Side side) {
        var sky = scope.weather(level, parent);
        var f = Phase8FlankTrial.flank(parent.getCenter(), side);
        var work = outlets.get(new Outlet(parent.getId(), side));
        boolean current = sky.skyTime() >= 0 && Phase8Development.observeFlightClock(level, parent, scope.id(),
                sky.skyTime(), sky.raining()) && !sky.raining();
        boolean ready = current && work != null && work.handled == level.getGameTime() && work.present()
                && work.worker.retain(level, parent) && work.guard.retain(level, parent)
                && scope.ownsFlank(level, parent, side) && scope.outletOpen(level, parent, side)
                && apertureVeto(level, f) == null;
        return new LaunchGates(royals(level, parent), fed(level, scope, parent), ready, alarm(level, parent, f));
    }

    private static boolean trace(ServerLevel level, Colony parent) {
        return level.getServer() instanceof net.minecraft.gametest.framework.GameTestServer
                && level.getGameTime() % 100 == Math.floorMod(parent.getId().hashCode(), RETRY_EVERY);
    }

    private void denied(ServerLevel level, Colony parent, TermiteAlateEntity adult, String reason, Object detail) {
        diary.get(parent.getId()).note(adult.sex(), reason);
        if (trace(level, parent)) SavannaMod.LOGGER.info("[p8-veto] t={} member={} sex={} feet={} floor={} reason={} detail={}",
                level.getGameTime(), adult.getUUID(), adult.sex(), adult.position(), adult.onGround(), reason, detail);
    }

    private void airborne(ServerLevel level, Scope scope, Present live) {
        var body = live.body();
        var p = live.row().progress();
        var step = Phase8FlightMotion.inspect(level, body, p, scope.bounds());
        if (step.action() == Action.MOVE) {
            Phase8FlightMotion.move(level, body, p, step, scope.bounds());
            obstructions.remove(body.getUUID());
        } else if (step.next() != null) {
            if (Phase8Development.advanceFlight(level, live.parent(), body, p, step.next())) {
                obstructions.remove(body.getUUID());
                SavannaMod.LOGGER.info("[p8-flight] t={} body={} stage={} position={} shed={}", level.getGameTime(),
                        body.getUUID(), step.next().stage(), body.position(), step.next().shedAt());
            }
        } else if (step.action() == Action.BLOCKED) {
            var delay = obstructions.computeIfAbsent(body.getUUID(), id -> new Blockage());
            long now = level.getGameTime();
            delay.ticks = now - delay.seen == 1 ? delay.ticks + 1 : 1;
            delay.seen = now;
            if (delay.ticks == STUCK_TICKS) {
                p.advance(Phase8FlightProgress.Stage.FAILED, now).filter(next ->
                        Phase8Development.advanceFlight(level, live.parent(), body, p, next)).ifPresent(next ->
                        SavannaMod.LOGGER.info("[p8-flight] t={} body={} reason=continuously-blocked", now, body.getUUID()));
            }
        } else {
            obstructions.remove(body.getUUID()); // neither inferred blockage nor loss when a chunk is unavailable
        }
    }

    private static void ground(ServerLevel level, Scope scope, Map<UUID, Present> actual) {
        long now = level.getGameTime();
        Set<UUID> paired = new HashSet<>();
        if (scope.pairs().size() > MAX_CANDIDATES / 2) return;
        for (var pair : List.copyOf(scope.pairs())) {
            paired.add(pair.female().id());
            paired.add(pair.male().id());
            if (scope.settlementOwns(pair.id())) continue;
            if (confirmedDeath(level, pair.female()) || confirmedDeath(level, pair.male())) {
                if (scope.writePair(pair, null)) {
                    releaseNavigation(actual, paired, pair.female().id());
                    releaseNavigation(actual, paired, pair.male().id());
                    SavannaMod.LOGGER.info("[p8-contact] t={} pair={} reason=confirmed-departure-death", now, pair.id());
                }
                continue;
            }
            var f = actual.get(pair.female().id());
            var m = actual.get(pair.male().id());
            var a = f == null ? null : f.body();
            var b = m == null ? null : m.body();
            var observation = Phase8Tandem.observe(level, pair, a, b, scope.bounds());
            if (observation.observation() == Phase8Tandem.Observation.RELEASE) {
                if (scope.writePair(pair, null)) {
                    releaseNavigation(actual, paired, pair.female().id());
                    releaseNavigation(actual, paired, pair.male().id());
                    SavannaMod.LOGGER.info("[p8-contact] t={} pair={} reason=observed-separation", now, pair.id());
                }
                continue;
            }
            if (observation.current() == pair || !scope.writePair(pair, observation.current())) continue;
            BlockPos next = null;
            if (observation.observation() == Phase8Tandem.Observation.CONTACT) {
                scope.trySettle(level, observation.current(), a, b);
                if (scope.settlementOwns(pair.id())) continue;
                next = scope.nextWaypoint(level, observation.current(), a, b);
            }
            Phase8Tandem.guide(level, observation, a, b, next, scope.bounds());
        }
        if (actual.isEmpty()) return;

        // Trial tie rule: reconcile a prior reciprocal pair and any settlement first. At the first
        // dawn (including equality), or on the first observed return after it, the loose cohort
        // loses this opportunity BEFORE any new proposal. No body / uncertain witness = no debit.
        boolean matching = now % 5 == 0;
        var loose = new ArrayList<Present>();
        for (var member : actual.values()) {
            var body = member.body();
            if (paired.contains(body.getUUID())) continue;
            var p = member.row().progress();
            if (scope.settlementOwnsMember(new Phase8Tandem.Member(p.member(), p.natal(), p.sex()))) continue;
            long cutoff = scope.firstDawn(level, member.parent(), p);
            if (cutoff < 0 || now >= cutoff) {
                body.getNavigation().stop();
                if (cutoff >= 0) p.failGrounded(now)
                        .filter(next -> Phase8Development.advanceFlight(level, member.parent(), body, p, next))
                        .ifPresent(next -> SavannaMod.LOGGER.info("[p8-contact] t={} body={} reason=observed-dawn-unpaired "
                                + "cutoff={} lateBy={} shed={}", now, body.getUUID(), cutoff, now - cutoff, p.shedAt()));
                continue;
            }
            if (matching) loose.add(member);
        }
        if (loose.isEmpty()) return;
        loose.sort(Comparator.comparing(g -> g.body().getUUID()));
        match(level, scope, paired, loose);
        var explorers = loose.stream().map(Present::body).filter(b -> !paired.contains(b.getUUID())).toList();
        for (var body : explorers) Phase8Tandem.seekLoose(level, body, explorers, scope.bounds());
    }

    private static void releaseNavigation(Map<UUID, Present> actual, Set<UUID> paired, UUID id) {
        paired.remove(id);
        var live = actual.get(id);
        if (live != null) live.body().getNavigation().stop();
    }

    /** Sorted, exact, bounded: at most 64 total loose bodies, so at most 1,024 opposite-sex
     * distance checks per five ticks. Occluded bodies must never consume all candidate slots. */
    private static void match(ServerLevel level, Scope scope, Set<UUID> paired, List<Present> loose) {
        for (var female : loose) {
            var a = female.body();
            if (a.sex() != Sex.FEMALE || paired.contains(a.getUUID())) continue;
            var nearby = loose.stream().filter(m -> m.body().sex() == Sex.MALE && !paired.contains(m.body().getUUID())
                    && a.distanceToSqr(m.body()) <= Phase8Tandem.CONTACT * Phase8Tandem.CONTACT)
                    .sorted(Comparator.comparingDouble((Present m) -> a.distanceToSqr(m.body()))
                            .thenComparing(m -> m.body().getUUID())).toList();
            if (nearby.isEmpty()) continue;
            var eligible = new ArrayList<Phase8Tandem.Pair>();
            UUID proposal = UUID.randomUUID();
            for (var male : nearby)
                Phase8Tandem.tryPair(level, proposal, a, female.row().progress(), male.body(), male.row().progress(),
                        scope.bounds()).ifPresent(eligible::add);
            if (eligible.isEmpty()) continue;
            var pair = eligible.getFirst();
            if (!scope.writePair(null, pair)) continue;
            paired.add(a.getUUID());
            paired.add(pair.male().id());
            var b = nearby.stream().map(Present::body).filter(body -> body.getUUID().equals(pair.male().id()))
                    .findFirst().orElseThrow();
            a.getNavigation().stop();
            b.getNavigation().stop();
            SavannaMod.LOGGER.info("[p8-contact] t={} pair={} female={} male={} sameNatal={} alternatives={} "
                    + "femaleFeet={} maleFeet={} separation={} visible=true eligible={} rejected={}",
                    level.getGameTime(), pair.id(), a.getUUID(), b.getUUID(), a.natal().equals(b.natal()), nearby.size(),
                    a.position(), b.position(), a.position().distanceTo(b.position()),
                    eligible.stream().map(p -> p.male().id()).toList(), nearby.size() - eligible.size());
        }
    }

    private static boolean confirmedDeath(ServerLevel level, Phase8Tandem.Member member) {
        var receipt = Phase8Development.departureFor(level, member.natal(), member.id());
        return receipt != null && receipt.progress().natal().equals(member.natal())
                && receipt.progress().member().equals(member.id()) && receipt.progress().sex() == member.sex()
                && receipt.diedAt() >= 0 && receipt.diedAt() <= level.getGameTime();
    }
}
