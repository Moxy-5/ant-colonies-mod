package com.antcolonies.savanna.colony;

import com.antcolonies.colony.LandReady;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import org.jetbrains.annotations.Nullable;

import com.antcolonies.colony.Colony;
import com.antcolonies.colony.NestPlan;
import com.antcolonies.colony.ColonyManager;
import com.antcolonies.block.FacedWall;
import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.block.MoundSoil;
import com.antcolonies.entity.AbstractAntEntity;
import com.antcolonies.fight.Fights;
import com.antcolonies.savanna.entity.TermiteSoldierEntity;
import com.antcolonies.savanna.entity.TermiteWorkerEntity;
import com.antcolonies.savanna.species.SavannaNumbers;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import com.antcolonies.nav.AntPathFinder;
import com.antcolonies.nav.Foothold;
import com.antcolonies.nav.LevelCellMap;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * M8 step 2f, the termites' side of a raid ({@code docs/DESIGN.md}, "Steps 2e and 2f"): what real Macrotermes do when
 * Matabele ants break into a gallery. The soldiers near the break drum (their head bang, felt through the walls) and face
 * it, the drumming running {@code drum_reach} blocks along the gallery and no further; the workers in that reach between
 * the break and the nest go deeper, and the one furthest in packs the gallery shut {@code plug_back} blocks back from the
 * break toward the nest, behind the soldiers, shutting them out (most real ones die there). Those still alive once the
 * raiders have gone wait by the seal, and are let back in at night: in the foraging time, once no foe has come near the
 * break for a while, the seal is bitten open again.
 *
 * <p>Heard from the colony news ({@code BROKEN_OPEN}, told by a Matabele major biting the cover open); the drumming is the
 * alarm's (a breach, {@link Alarm#trouble}). All colonies save packed seals. Trial colonies also save pending
 * breaches and their worker assignments. Shut-out soldiers still find their own way home after a reload.
 */
public class RaidDefence {
    /** How near (blocks) a break must be to a tunnel cell to break into that tunnel. */
    private static final double INTO_TUNNEL = 2.5;
    /** At most this many breaks are looked after at once (the oldest unsealed one is forgotten). */
    private static final int MOST = 8;
    /** How often (ticks) the breaks are looked at. */
    private static final int TICKS = 10;

    /** The numbers when the species file has none (a test giving this part to another species). */
    /**
     * The raid test bench, B7 (nothing waits for ever): a seal opens at the first foraging time this long after it was due
     * (ticks, a game day) even with a foe still near the break. A raider stuck in a pit by the gallery (BUGS 111) or a lone
     * ant wandering by would otherwise keep it shut, and the soldiers outside waiting by it, for ever (my pick; real
     * termites reopen sealed galleries once the attack is over, and a day of one stray ant nearby is no attack).
     */
    static final long SEAL_MOST = 24000;
    /** How far (blocks) inside the seal's place a soldier counts as on its way out to the break (my pick). */
    private static final double COMING = 8.0;
    private static final SavannaNumbers.RaidNumbers DEFAULT = new SavannaNumbers.RaidNumbers(16, 4, 40, 200, 8, 600);

    /** One break into a gallery, and its seal. */
    private static final class Breach {
        /** Where the raider broke in. */
        final BlockPos at;
        /** The tunnel cell that is packed shut ({@code plug_back} cells back toward the nest). */
        final BlockPos plug;
        /** The cell just behind the plug (the nest side): where the worker packing it stands. */
        final BlockPos behind;
        /** Deeper still: where the other workers go. */
        final BlockPos deeper;
        /** The cell just outside the plug (the break's side): where the shut-out soldiers wait. */
        final BlockPos waitAt;
        /** When the plug is due (the workers' time to get behind it). */
        long due;
        /** The worker that packs it (the furthest in of those retreating), or null for none real. */
        @Nullable
        UUID plugger;
        /** The workers going deeper (to {@link #deeper}, the plugger to {@link #behind}). */
        final Set<UUID> retreating = new LinkedHashSet<>();
        /** The soldiers shut out when it was packed. */
        final Set<UUID> shutOut = new LinkedHashSet<>();
        /** Whether it is packed; whether this part packed it (and so may bite it open: never a block that was there). */
        boolean sealed;
        boolean ours;
        /** The last time a foe was near the break. */
        long lastFoe;
        @Nullable Physical physical;

        Breach(BlockPos at, BlockPos plug, BlockPos behind, BlockPos deeper, BlockPos waitAt, long due) {
            this.at = at;
            this.plug = plug;
            this.behind = behind;
            this.deeper = deeper;
            this.waitAt = waitAt;
            this.due = due;
            this.lastFoe = due;
        }
    }

    private final Colony colony;
    private final List<Breach> breaches = new ArrayList<>();
    private long tickedAt = -TICKS;
    private long physicalClock;

    RaidDefence(Colony colony) {
        this.colony = colony;
    }

    SavannaNumbers.RaidNumbers numbers() {
        return colony.profile().section(SavannaNumbers.RAID).orElse(DEFAULT);
    }

    // --- the break ------------------------------------------------------------------------------------------------

    /**
     * {@code by} broke the cover open at {@code where}: if it is a foe and the break opens one of the colony's tunnels, the
     * soldiers near drum, the workers between the break and the nest go deeper and the gallery is to be packed behind them.
     */
    public void brokenOpen(ServerLevel level, BlockPos where, LivingEntity by) {
        if (!Fights.isFoe(colony.profile(), colony.getSpecies(), colony.getId(), by)) {
            return;
        }
        SavannaNumbers.RaidNumbers numbers = numbers();
        if (physicalMode()) {
            physicalBreak(level, where, by, numbers);
            return;
        }
        colony.part(SavannaParts.ALARM).ifPresent(alarm -> alarm.trouble(level, Alarm.Kind.BREACH, where, by));
        long now = level.getGameTime();
        for (Breach breach : breaches) {
            if (breach.at.distSqr(where) <= INTO_TUNNEL * INTO_TUNNEL || breach.plug.distSqr(where) <= 4) {
                breach.lastFoe = now; // the same break, bitten again (or beside it): its seal is under way
                return;
            }
        }
        Breach breach = planSeal(level, where, now + numbers.plugAfterTicks());
        if (breach == null) {
            return; // not into a tunnel (a runway on the ground, a cast): only the drumming
        }
        // The workers in reach that are nearer the break than the plug go deeper; the furthest in packs it.
        double plugToBreak = Math.sqrt(breach.plug.distSqr(where));
        double reach = numbers.drumReach();
        List<TermiteWorkerEntity> going = new ArrayList<>(level.getEntitiesOfClass(TermiteWorkerEntity.class, new AABB(where).inflate(reach),
                worker -> worker.isAlive() && !worker.isDowned() && colony.getId().equals(worker.getColonyId())
                        && colony.nest().isInside(level, worker.blockPosition())
                        && worker.position().distanceTo(Vec3.atCenterOf(where)) <= plugToBreak + 0.5));
        going.sort(Comparator.comparingDouble(worker -> worker.blockPosition().distSqr(breach.plug)));
        for (TermiteWorkerEntity worker : going) {
            breach.retreating.add(worker.getUUID());
        }
        if (!going.isEmpty()) {
            breach.plugger = going.get(0).getUUID();
        }
        breaches.add(breach);
        while (breaches.size() > MOST) {
            Breach oldest = breaches.stream().filter(b -> !b.sealed).findFirst().orElse(breaches.get(0));
            breaches.remove(oldest);
        }
    }

    /** The seal for a break at {@code where}: the tunnel it opens, the cell {@code plug_back} back from it; null for none. */
    @Nullable
    private Breach planSeal(ServerLevel level, BlockPos where, long due) {
        NestPlan.ForagingTunnel best = null;
        int bestIndex = -1;
        double bestDistance = INTO_TUNNEL * INTO_TUNNEL;
        for (NestPlan.ForagingTunnel tunnel : colony.foragingHoles().tunnels(level)) {
            List<BlockPos> cells = tunnel.tunnel();
            for (int i = 0; i < cells.size(); i++) {
                double distance = cells.get(i).distSqr(where);
                if (distance <= bestDistance) {
                    best = tunnel;
                    bestIndex = i;
                    bestDistance = distance;
                }
            }
        }
        if (best == null) {
            return null;
        }
        List<BlockPos> cells = best.tunnel();
        int plug = bestIndex - numbers().plugBack();
        if (plug < 1) {
            return null; // the break is right by the nest: nowhere to pack behind it
        }
        return new Breach(where.immutable(), cells.get(plug), cells.get(plug - 1), cells.get(Math.max(0, plug - 3)),
                cells.get(Math.min(cells.size() - 1, plug + 1)), due);
    }

    // --- every half second ----------------------------------------------------------------------------------------

    void tick(ServerLevel level) {
        long now = level.getGameTime();
        if (now - tickedAt < TICKS && now >= tickedAt) {
            return;
        }
        tickedAt = now;
        if (physicalMode()) physicalClock = Math.max(physicalClock, now);
        SavannaNumbers.RaidNumbers numbers = numbers();
        for (Breach breach : new ArrayList<>(breaches)) {
            if (breach.physical != null) {
                if (physicalMode()) {
                    // Leases are process-clock decisions, not terrain writes: they still expire while the face is absent.
                    if (breach.physical.helper != null && now >= breach.physical.helperUntil) {
                        releaseInvalidFace(level, breach);
                    }
                    if (LandReady.at(level, breach.plug)) tickPhysical(level, breach, now, numbers);
                }
                continue;
            }
            if (!LandReady.at(level, breach.plug)) continue;
            if (physicalMode()) continue; // never act on an old, unscoped record in an opted-in plot
            if (foeWithin(level, Vec3.atCenterOf(breach.at), numbers.drumReach())) {
                breach.lastFoe = now;
            }
            if (!breach.sealed) {
                trySeal(level, breach, now, numbers);
            } else if (breach.ours && !level.getBlockState(breach.plug).is(plugState().getBlock())) {
                breaches.remove(breach); // the seal is gone (a player broke it)
            } else if (colony.isForagingTime(level) && (now - breach.lastFoe >= numbers.overAfterTicks() || now - breach.due >= SEAL_MOST)) {
                open(level, breach); // (B7: a foe stuck by the break for ever no longer keeps it shut for ever)
            }
        }
    }

    /** Trial seals require clearance and a present plugger even after the original grace period. */
    private void trySeal(ServerLevel level, Breach breach, long now, SavannaNumbers.RaidNumbers numbers) {
        if (now < breach.due) {
            return;
        }
        if (now - breach.due < numbers.plugGiveUpTicks() && soldierComing(level, breach)) {
            return; // a soldier just inside is on its way out to the break: the workers seal behind the soldiers
        }
        if (now - breach.due > numbers.plugGiveUpTicks() * 3L) {
            breaches.remove(breach); // never got shut (something sat in the way all along): forgotten
            return;
        }
        BlockState there = level.getBlockState(breach.plug);
        if (!there.getCollisionShape(level, breach.plug).isEmpty()) {
            breach.sealed = true; // already shut (soil fell in, a player): nothing of ours to open later
            breach.ours = false;
            shutOut(level, breach);
            return;
        }
        if (!level.getEntitiesOfClass(LivingEntity.class, new AABB(breach.plug), LivingEntity::isAlive).isEmpty()) {
            return; // someone stands in it: wait
        }
        TermiteWorkerEntity plugger = breach.plugger != null && level.getEntity(breach.plugger) instanceof TermiteWorkerEntity worker
                && worker.isAlive() ? worker : null;
        boolean behind = plugger != null && plugger.position().distanceTo(Vec3.atBottomCenterOf(breach.behind)) <= 1.2;
        if (plugger != null && !behind && now - breach.due < numbers.plugGiveUpTicks()) {
            return; // the one furthest in is still on its way behind it
        }
        if (colony.version() == SavannaParts.TERMITE_TRIAL) {
            // Expiry above releases unfinished work. It never supplies a missing worker.
            if (plugger == null || plugger.isDowned() || plugger.isPinned()
                    || !breach.behind.equals(plugger.blockPosition())
                    || !colony.getId().equals(plugger.getColonyId())) return;
            if (breach.retreating.stream().anyMatch(id -> !id.equals(breach.plugger))) return;
        }
        BlockState plug = plugState();
        level.setBlockAndUpdate(breach.plug, plug);
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, plug), breach.plug.getX() + 0.5, breach.plug.getY() + 0.5,
                breach.plug.getZ() + 0.5, 10, 0.25, 0.25, 0.25, 0.0);
        level.playSound(null, breach.plug, SoundEvents.ROOTED_DIRT_PLACE, SoundSource.BLOCKS, 0.6F, 1.2F);
        breach.sealed = true;
        breach.ours = true;
        breach.retreating.clear();
        shutOut(level, breach);
    }

    /**
     * The alarm rework, step 3 (in place of 3S's wait for the waves): whether a soldier stands on the nest side of the
     * seal's place within {@link #COMING} blocks of it. The drumming reaches it within seconds and it runs out to the
     * break, so the seal waits for it, at most the workers' give-up time.
     */
    private boolean soldierComing(ServerLevel level, Breach breach) {
        double plugToBreak = Math.sqrt(breach.plug.distSqr(breach.at));
        Vec3 at = Vec3.atCenterOf(breach.at);
        for (TermiteSoldierEntity soldier : colony.part(SavannaParts.SOLDIERS).map(part -> part.getSoldiers(level)).orElse(List.of())) {
            double distance = soldier.position().distanceTo(at);
            if (breach.physical != null && (affects(level, breach, soldier.blockPosition())
                    || !nearInnerRoute(level, breach, soldier.blockPosition()))) continue;
            if (soldier.isAlive() && !soldier.isDowned() && distance >= plugToBreak + 0.5 && distance <= plugToBreak + COMING) {
                return true;
            }
        }
        return false;
    }

    /** The soldiers left outside the seal (nearer the break than the plug, within the drumming's reach). */
    private void shutOut(ServerLevel level, Breach breach) {
        double plugToBreak = Math.sqrt(breach.plug.distSqr(breach.at));
        Vec3 at = Vec3.atCenterOf(breach.at);
        for (TermiteSoldierEntity soldier : colony.part(SavannaParts.SOLDIERS).map(part -> part.getSoldiers(level)).orElse(List.of())) {
            double distance = soldier.position().distanceTo(at);
            if (breach.physical != null && !affects(level, breach, soldier.blockPosition())
                    && (!breach.at.closerThan(soldier.blockPosition(), 2.0)
                    || colony.nest().isInside(level, soldier.blockPosition()))) continue;
            if (distance <= numbers().drumReach() && distance < plugToBreak + 0.5) {
                breach.shutOut.add(soldier.getUUID());
            }
        }
    }

    /** The raid is over and it is night: the seal is bitten open, the shut-out soldiers may come home. */
    private void open(ServerLevel level, Breach breach) {
        BlockState plug = level.getBlockState(breach.plug);
        if (breach.ours && plug.is(plugState().getBlock())) {
            level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, plug), breach.plug.getX() + 0.5, breach.plug.getY() + 0.5,
                    breach.plug.getZ() + 0.5, 10, 0.25, 0.25, 0.25, 0.0);
            level.playSound(null, breach.plug, SoundEvents.ROOTED_DIRT_BREAK, SoundSource.BLOCKS, 0.6F, 1.2F);
            level.removeBlock(breach.plug, false);
        }
        breaches.remove(breach);
    }

    private BlockState plugState() {
        return colony.profile().nest().plugState();
    }

    private boolean foeWithin(ServerLevel level, Vec3 at, double reach) {
        return !level.getEntitiesOfClass(LivingEntity.class, new AABB(BlockPos.containing(at)).inflate(reach),
                living -> living.distanceToSqr(at) <= reach * reach && Fights.isFoe(colony.profile(), colony.getSpecies(), colony.getId(), living)).isEmpty();
    }

    // --- asked by the insects -------------------------------------------------------------------------------------

    /** Where this worker goes to get away from a break (deeper, behind the seal to be), or null: it has nowhere to go. */
    @Nullable
    public BlockPos retreatFor(UUID worker) {
        if (physicalMode()) {
            for (Breach b : breaches) {
                Physical p = b.physical;
                if (p == null || p.reopenedAt >= 0) continue;
                if (worker.equals(p.helper)) return b.behind;
                Participant w = p.workers.get(worker);
                if (w != null && !b.sealed && unresolved(w.state)) return w.retreatTo != null ? w.retreatTo : b.deeper;
            }
            return null;
        }
        for (Breach breach : breaches) {
            if (!breach.sealed && breach.retreating.contains(worker)) {
                return worker.equals(breach.plugger) ? breach.behind : breach.deeper;
            }
        }
        return null;
    }

    /** Report only the current incident, while the worker is physically at its destination. */
    public boolean reachedRetreat(AbstractAntEntity worker, BlockPos destination) {
        if (physicalMode() || colony.version() != SavannaParts.TERMITE_TRIAL || !worker.blockPosition().equals(destination)
                || worker.isDowned() || worker.isPinned()) return false;
        UUID id = worker.getUUID();
        for (Breach breach : breaches) {
            if (breach.sealed || !breach.retreating.contains(id)) continue;
            return !id.equals(breach.plugger) && breach.deeper.equals(destination) && breach.retreating.remove(id);
        }
        return false;
    }

    /** Legacy cleanup treated any interruption as completion across all breaches. */
    public void retreatStopped(UUID worker) {
        if (colony.version() == SavannaParts.TERMITE_TRIAL) return;
        for (Breach breach : breaches) {
            if (!worker.equals(breach.plugger)) {
                breach.retreating.remove(worker);
            }
        }
    }

    /**
     * The beat of a soldier shut out by a seal (the alarm rework, step 3: no statues): the cell just outside the seal,
     * and the seal it looks toward, till it opens at night; null for a soldier not shut out. The alarm still calls it
     * away while a trouble lasts.
     */
    @Nullable
    public BlockPos[] sealBeat(UUID soldier) {
        for (Breach breach : breaches) {
            if (breach.sealed && breach.shutOut.contains(soldier)) {
                return new BlockPos[] {breach.waitAt, breach.plug};
            }
        }
        return null;
    }

    /**
     * Whether an alarm's spot {@code cell} lies past a seal from this soldier (it is inside, the break outside the
     * seal): it does not try to go to it.
     */
    public boolean cutOff(TermiteSoldierEntity soldier, BlockPos cell) {
        for (Breach breach : breaches) {
            if (breach.physical != null) {
                if (physicalMode() && breach.sealed && !breach.shutOut.contains(soldier.getUUID())
                        && (breach.at.equals(cell) || affects(soldier.level(), breach, cell))) return true;
                continue;
            }
            if (breach.sealed && !breach.shutOut.contains(soldier.getUUID())
                    && cell.distSqr(breach.at) <= cell.distSqr(breach.plug) && cell.distSqr(breach.at) <= numbers().drumReach() * numbers().drumReach()) {
                return true;
            }
        }
        return false;
    }

    /** Whether this soldier is shut out by a seal now. */
    public boolean isShutOut(UUID soldier) {
        return breaches.stream().anyMatch(breach -> breach.sealed && breach.shutOut.contains(soldier));
    }

    /**
     * The raid test bench (the seals-open rule): a seal standing now, how long since it was due (ticks), how long since a
     * foe was near it, and how many soldiers it shut out.
     */
    public record SealAge(BlockPos plug, long sinceDue, long sinceFoe, int shutOut, boolean ours) {
    }

    public List<SealAge> sealAges(long now) {
        return breaches.stream().filter(breach -> breach.sealed)
                .map(breach -> new SealAge(breach.plug, now - breach.due, now - breach.lastFoe, breach.shutOut.size(), breach.ours)).toList();
    }

    /** The seals standing now (tests and the list). */
    public List<BlockPos> seals() {
        return breaches.stream().filter(breach -> breach.sealed).map(breach -> breach.plug).toList();
    }

    /** The seal planned for a break near {@code where} (sealed or not), or null (tests). */
    @Nullable
    public BlockPos plannedSealNear(BlockPos where) {
        return breaches.stream().filter(breach -> breach.at.distSqr(where) <= INTO_TUNNEL * INTO_TUNNEL).map(breach -> breach.plug).findFirst().orElse(null);
    }

    /** Its words in the colony list (nothing while no break is looked after). */
    public String describe(ServerLevel level) {
        if (breaches.isEmpty()) {
            return "";
        }
        long sealed = breaches.stream().filter(breach -> breach.sealed).count();
        int out = breaches.stream().mapToInt(breach -> breach.shutOut.size()).sum();
        return " | raid breaks " + breaches.size() + ", sealed " + sealed + ", soldiers shut out " + out;
    }

    // --- Phase 7: the same list, with local, tokened work ---------------------------------------------

    public enum Role { RETREAT, SEAL, REOPEN }
    public enum Outcome { RETREATING, WAITING, PINNED, DOWNED, ABSENT, SHELTERED, CANCELLED, STRANDED, RESCUED, CAPTURED, COLLECTED, DEAD }
    public enum IncidentState { OPEN, SEALED, REOPENED, ALTERED }

    public record RetreatTask(BlockPos incident, BlockPos destination, Role role, long token) {}
    public record WorkerView(UUID worker, Outcome outcome, BlockPos lastCell) {}
    public record IncidentView(BlockPos incident, BlockPos breach, BlockPos plug, BlockPos stand, BlockPos deep,
            BlockPos waitOutside, long due, long lastFoe, IncidentState state, @Nullable UUID helper,
            List<WorkerView> workers, Set<UUID> soldiersOutside) {}

    private static final int WORK_RETRY = 40;
    private static final int WORK_LEASE = 140;
    private static final int RESTORED_TRACE = 100;
    private static final int MAX_PARTICIPANTS = 64;
    private long taskToken;

    private static final class Participant {
        long token;
        Outcome state;
        BlockPos lastCell;
        long nextTry;
        long nextShelterCheck;
        @Nullable BlockPos retreatTo;
        Participant(Outcome state, BlockPos lastCell, long token) {
            this.state = state;
            this.lastCell = lastCell.immutable();
            this.token = token;
        }
    }

    private static final class Physical {
        final BlockPos route;
        final Map<UUID, Participant> workers = new LinkedHashMap<>();
        @Nullable UUID helper;
        @Nullable UUID failedHelper;
        long helperToken;
        long helperUntil;
        final Phase7SealWork.Search helperSearch = new Phase7SealWork.Search();
        long helperRetry;
        long helperArrived = -1;
        long reopenedAt = -1;
        boolean altered;
        Physical(BlockPos route) { this.route = route.immutable(); }
    }

    public boolean physicalMode() { return Phase7Trial.active(colony); }

    public List<IncidentView> incidents() {
        if (!physicalMode()) return List.of();
        return breaches.stream().filter(b -> b.physical != null).map(b -> {
            Physical p = b.physical;
            return new IncidentView(b.plug, b.at, b.plug, b.behind, b.deeper, b.waitAt, b.due, b.lastFoe,
                    p.altered ? IncidentState.ALTERED
                            : p.reopenedAt >= 0 ? IncidentState.REOPENED : b.sealed ? IncidentState.SEALED : IncidentState.OPEN,
                    p.helper, p.workers.entrySet().stream()
                            .map(e -> new WorkerView(e.getKey(), e.getValue().state, e.getValue().lastCell)).toList(),
                    Set.copyOf(b.shutOut));
        }).toList();
    }

    public boolean keepsPhysical(UUID id) { return keepsPhysical(id, tickedAt); }

    public boolean keepsPhysical(UUID id, long now) {
        if (!physicalMode()) return false;
        for (Breach b : breaches) {
            Physical p = b.physical;
            if (p == null) continue;
            if (id.equals(p.helper) && now < p.helperUntil || b.shutOut.contains(id)) return true;
            Participant member = p.workers.get(id);
            if (member != null && unresolved(member.state)) return true;
        }
        return false;
    }

    @Nullable
    public BlockPos workStand(BlockPos anchor) {
        Breach b = incident(anchor);
        return b == null || b.physical.reopenedAt >= 0 ? null : b.behind;
    }

    private @Nullable Breach incident(BlockPos anchor) {
        for (Breach b : breaches) if (b.physical != null && b.plug.equals(anchor)) return b;
        return null;
    }

    public boolean affects(Level level, BlockPos anchor, BlockPos cell) {
        Breach b = incident(anchor);
        return b != null && physicalMode() && b.physical.reopenedAt < 0 && affects(level, b, cell);
    }

    private boolean affects(Level level, Breach b, BlockPos cell) {
        var route = route(level, b.physical.route);
        if (route == null) return false;
        int i = route.tunnel().indexOf(b.plug);
        return i >= 0 && (route.tunnel().subList(i, route.tunnel().size()).contains(cell)
                || route.hole().equals(cell) || route.hole().above().equals(cell) || belongsToExtension(route, cell));
    }

    private boolean belongsToExtension(NestPlan.ForagingTunnel route, BlockPos cell) {
        var ways = colony.nest().foodWays();
        var runway = ways.runwayAt(route.hole());
        if (runway != null) {
            if (runway.food().equals(cell) || runway.cells().contains(cell)) return true;
            // The three trial plants use different stands on the same runway.
            if (runway.cells().isEmpty()) return false;
            BlockPos offset = runway.food().subtract(runway.cells().getLast());
            if (offset.distManhattan(BlockPos.ZERO) == 1 && runway.cells().contains(cell.subtract(offset))) return true;
        }
        var newWay = ways.newTunnelAt(route.hole());
        return newWay != null && (newWay.food().equals(cell) || newWay.gallery() != null && newWay.gallery().contains(cell));
    }

    private @Nullable NestPlan.ForagingTunnel route(Level level, BlockPos mouth) {
        return colony.foragingHoles().tunnels(level).stream().filter(t -> t.hole().equals(mouth)).findFirst().orElse(null);
    }

    /** Only the route touching the actual opening, or its registered feeding extension, can own this incident. */
    private @Nullable Breach physicalPlan(ServerLevel level, BlockPos where, long due) {
        NestPlan.ForagingTunnel best = null;
        int index = -1;
        int distance = 2;
        boolean tied = false;
        for (NestPlan.ForagingTunnel route : colony.foragingHoles().tunnels(level)) {
            List<BlockPos> cells = route.tunnel();
            int thisIndex = -1;
            int nearest = 2;
            for (int i = 0; i < cells.size(); i++) {
                int d = cells.get(i).distManhattan(where);
                if (d < nearest) { nearest = d; thisIndex = i; }
            }
            if (thisIndex < 0 && (where.equals(route.hole()) || extensionBreach(level, route, where))) {
                thisIndex = cells.size() - 1;
                nearest = 1;
            }
            if (thisIndex < 0) continue;
            if (nearest < distance) { best = route; index = thisIndex; distance = nearest; tied = false; }
            else if (nearest == distance && best != null && !best.hole().equals(route.hole())) tied = true;
        }
        if (best == null || tied) return null;
        int at = index - numbers().plugBack();
        if (at < 1 || at + 1 >= best.tunnel().size()) return null;
        List<BlockPos> cells = best.tunnel();
        Breach b = new Breach(where.immutable(), cells.get(at), cells.get(at - 1), cells.get(Math.max(0, at - 3)),
                cells.get(at + 1), due);
        b.physical = new Physical(best.hole());
        return b;
    }

    private boolean extensionBreach(ServerLevel level, NestPlan.ForagingTunnel route, BlockPos where) {
        if (!LandReady.at(level, where) || !level.getBlockState(where).getCollisionShape(level, where).isEmpty()) return false;
        if (belongsToExtension(route, where) || belongsToExtension(route, where.below())) return true;
        for (Direction face : Direction.Plane.HORIZONTAL)
            if (belongsToExtension(route, where.relative(face))) return true;
        return false;
    }

    /** Different route limbs may be nearer than the old Euclidean merge radius. */
    private void physicalBreak(ServerLevel level, BlockPos where, LivingEntity by, SavannaNumbers.RaidNumbers numbers) {
        long now = level.getGameTime();
        Breach found = breaches.stream().filter(b -> b.physical != null && b.physical.reopenedAt < 0
                && (b.at.equals(where) || b.plug.equals(where))).findFirst().orElse(null);
        Breach newBreach = physicalPlan(level, where, now + numbers.plugAfterTicks());
        if (found == null && newBreach != null) {
            found = breaches.stream().filter(b -> b.physical != null && b.physical.reopenedAt < 0
                    && (b.plug.equals(newBreach.plug)
                    || b.physical.route.equals(newBreach.physical.route))).findFirst().orElse(null);
        }
        if (found == null) {
            if (newBreach == null) {
                colony.part(SavannaParts.ALARM).ifPresent(a -> a.trouble(level, Alarm.Kind.BREACH, where, by));
                return; // no owned route work face, no physical change
            }
            var recent = incident(newBreach.plug);
            if (recent != null && recent.physical.reopenedAt >= 0) {
                // A new actual bite may reuse the same face before a survivor made it home. Transfer only
                // unresolved identities and their last known side; a completed assignment is not resurrected.
                for (var entry : recent.physical.workers.entrySet()) {
                    Participant old = entry.getValue();
                    if (unresolved(old.state)) newBreach.physical.workers.put(entry.getKey(),
                            carryUnresolved(old, newBreach.deeper));
                }
                newBreach.shutOut.addAll(recent.shutOut);
                breaches.remove(recent);
            }
            if (breaches.size() >= MOST) return; // never evict a still-owned plug or a surviving body's record
            found = newBreach;
            breaches.add(found);
            event(level, found, "open", null, found.at);
        } else if (found.sealed && LandReady.at(level, found.plug) && level.getBlockState(found.plug).isAir()) {
            // The attacker bit through our soft plug. It may be sealed again only by another completed physical job.
            found.sealed = false;
            found.ours = false;
            found.physical.altered = false;
            found.due = now + numbers.plugAfterTicks();
            releaseWorker(found.physical, now, false);
        }
        found.lastFoe = now;
        enroll(level, found);
        var b = found;
        colony.part(SavannaParts.ALARM).ifPresent(a -> a.phase7Breach(level, b.plug, where, by));
        changed(level);
    }

    private Participant carryUnresolved(Participant old, BlockPos fallback) {
        Participant copy = new Participant(old.state, old.lastCell, ++taskToken);
        copy.retreatTo = fallback;
        return copy;
    }

    private void enroll(ServerLevel level, Breach b) {
        Physical p = b.physical;
        if (b.sealed) return;
        for (TermiteWorkerEntity w : level.getEntitiesOfClass(TermiteWorkerEntity.class,
                new AABB(b.at).inflate(numbers().drumReach()), w -> w.isAlive() && colony.getId().equals(w.getColonyId())
                        && affects(level, b, w.blockPosition()))) {
            if (p.workers.size() >= MAX_PARTICIPANTS) break;
            if (p.workers.containsKey(w.getUUID())) continue;
            // A repeat bite can catch the assigned sealer outside. Retreat supersedes its lease.
            if (w.getUUID().equals(p.helper)) releaseWorker(p, level.getGameTime(), false);
            BlockPos cell = w.blockPosition();
            var state = w.isDowned() ? Outcome.DOWNED : w.isPinned() ? Outcome.PINNED : Outcome.RETREATING;
            var record = new Participant(state, cell, ++taskToken);
            record.retreatTo = b.deeper;
            p.workers.put(w.getUUID(), record);
            event(level, b, state.name(), w.getUUID(), cell);
        }
    }

    private static boolean unresolved(Outcome state) {
        return switch (state) {
            case RETREATING, WAITING, PINNED, DOWNED, ABSENT, STRANDED -> true;
            default -> false;
        };
    }

    @Nullable
    public RetreatTask retreatTask(UUID id, long now) {
        if (!physicalMode()) return null;
        for (Breach b : breaches) {
            Physical p = b.physical;
            if (p == null || p.reopenedAt >= 0) continue;
            if (id.equals(p.helper) && now < p.helperUntil)
                return new RetreatTask(b.plug, b.behind, b.sealed ? Role.REOPEN : Role.SEAL, p.helperToken);
            Participant w = p.workers.get(id);
            if (w != null && !b.sealed && w.retreatTo != null
                    && (w.state == Outcome.RETREATING || w.state == Outcome.WAITING)
                    && now >= w.nextTry) return new RetreatTask(b.plug, w.retreatTo, Role.RETREAT, w.token);
        }
        return null;
    }

    public boolean taskCurrent(UUID actor, RetreatTask task, long now) {
        if (!physicalMode()) return false;
        var b = incident(task.incident());
        if (b == null || b.physical.reopenedAt >= 0) return false;
        Physical p = b.physical;
        if (task.role() == Role.RETREAT) {
            Participant w = p.workers.get(actor);
            return !b.sealed && w != null && task.destination().equals(w.retreatTo) && task.token() == w.token
                    && (w.state == Outcome.RETREATING || w.state == Outcome.WAITING) && now >= w.nextTry;
        }
        return actor.equals(p.helper) && now < p.helperUntil && task.token() == p.helperToken && b.behind.equals(task.destination())
                && b.sealed == (task.role() == Role.REOPEN);
    }

    /** True terminates the movement goal, not the worker's subsequent job or its carried load. */
    public boolean reachedRetreat(AbstractAntEntity worker, RetreatTask task) {
        if (!(worker.level() instanceof ServerLevel level)
                || !colony.getId().equals(worker.getColonyId()) || !worker.isAlive() || worker.isPinned() || worker.isDowned()
                || worker.isPassenger() || !worker.blockPosition().equals(task.destination())
                || !LandReady.at(level, task.destination())
                || !level.getBlockState(task.destination()).getCollisionShape(level, task.destination()).isEmpty()
                || !colony.nest().isInside(level, task.destination())
                || !taskCurrent(worker.getUUID(), task, level.getGameTime())) return false;
        Breach b = incident(task.incident());
        Physical p = b.physical;
        if (task.role() == Role.RETREAT) {
            if (!safeShelter(level, task.destination())) return false;
            state(level, b, worker.getUUID(), p.workers.get(worker.getUUID()), Outcome.SHELTERED, worker.blockPosition());
            return true;
        }
        if (worker instanceof TermiteWorkerEntity w && Phase7SealWork.canStand(level, colony, b.behind, b.plug, w)
                && p.helperArrived < 0) {
            p.helperArrived = level.getGameTime();
            event(level, b, "worker-at-face/" + task.role(), worker.getUUID(), b.behind);
            changed(level);
        }
        return false;
    }

    public void retreatStopped(AbstractAntEntity worker, RetreatTask task) {
        if (!(worker.level() instanceof ServerLevel level) || !taskCurrent(worker.getUUID(), task, level.getGameTime())) return;
        var b = incident(task.incident());
        Physical p = b.physical;
        if (task.role() == Role.RETREAT) {
            Participant record = p.workers.get(worker.getUUID());
            record.nextTry = level.getGameTime() + WORK_RETRY / 2;
            // A safe destination can still be unreachable. Replan on the next bounded retry.
            record.retreatTo = null;
            record.nextShelterCheck = record.nextTry;
            changed(level);
            state(level, b, worker.getUUID(), record,
                    worker.isDowned() ? Outcome.DOWNED : worker.isPinned() ? Outcome.PINNED : Outcome.WAITING, worker.blockPosition());
        } else {
            releaseWorker(p, level.getGameTime(), true);
            changed(level);
        }
    }

    public void memberCollected(ServerLevel level, AbstractAntEntity worker, boolean captured) {
        finishMember(level, worker, captured ? Outcome.CAPTURED : Outcome.COLLECTED);
    }

    public void memberLost(ServerLevel level, AbstractAntEntity worker, boolean captured) {
        finishMember(level, worker, captured ? Outcome.CAPTURED : Outcome.DEAD);
    }

    private void finishMember(ServerLevel level, AbstractAntEntity worker, Outcome outcome) {
        if (!physicalMode()) return;
        for (Breach b : breaches) {
            Physical p = b.physical;
            if (p == null) continue;
            UUID id = worker.getUUID();
            Participant record = p.workers.get(id);
            if (record != null) state(level, b, id, record, outcome, worker.blockPosition());
            if (b.shutOut.remove(id)) changed(level);
            if (id.equals(p.helper)) {
                releaseWorker(p, level.getGameTime(), true);
                changed(level);
            }
        }
    }

    private void changed(ServerLevel level) {
        physicalClock = Math.max(physicalClock, level.getGameTime());
        ColonyManager.get(level).markChanged();
    }

    private void event(ServerLevel level, Breach b, String event, @Nullable UUID worker, BlockPos cell) {
        SavannaMod.LOGGER.info("[p7-defense] tick={} colony={} incident={} event={} subject={} cell={}",
                level.getGameTime(), colony.getId(), b.plug, event, worker, cell);
    }

    private void state(ServerLevel level, Breach b, UUID id, Participant p, Outcome state, BlockPos cell) {
        boolean moved = !p.lastCell.equals(cell);
        p.lastCell = cell.immutable();
        if (state != p.state) {
            if (unresolved(state) && id.equals(b.physical.helper)) releaseWorker(b.physical, level.getGameTime(), false);
            p.state = state;
            if (state == Outcome.PINNED || state == Outcome.DOWNED || state == Outcome.ABSENT || state == Outcome.WAITING)
                p.token = ++taskToken;
            event(level, b, state.name(), id, cell);
            changed(level);
        } else if (moved) changed(level);
    }

    private void releaseWorker(Physical p, long now, boolean failed) {
        if (failed) p.failedHelper = p.helper;
        p.helper = null;
        p.helperArrived = -1;
        p.helperToken = 0;
        p.helperRetry = now + (failed ? WORK_RETRY / 2 : 0);
    }

    private void reconcile(ServerLevel level, Breach b) {
        var p = b.physical;
        if (b.shutOut.removeIf(id -> level.getEntity(id) instanceof TermiteSoldierEntity soldier
                && (!soldier.isAlive() || !colony.getId().equals(soldier.getColonyId())
                || reachedInside(level, b, soldier.blockPosition())))) changed(level);
        for (var entry : p.workers.entrySet()) {
            var w = entry.getValue();
            UUID id = entry.getKey();
            if (!b.sealed && p.reopenedAt < 0 && w.state == Outcome.SHELTERED
                    && level.getEntity(id) instanceof TermiteWorkerEntity returned && returned.isAlive()
                    && colony.getId().equals(returned.getColonyId())) {
                BlockPos at = returned.blockPosition();
                // A real body seen again at this mouth, or at the same stand after a cover change,
                // is no longer a safe arrival. Unloading a previously safe body is not evidence of this.
                if ((at.equals(w.lastCell) || affects(level, b, at) || exposedLateral(level, b, at))
                        && LandReady.round(level, at, AbstractAntEntity.OPENING_STEPS + 1) && !safeShelter(level, at)) {
                    w.token = ++taskToken;
                    w.nextTry = level.getGameTime();
                    w.nextShelterCheck = w.nextTry;
                    state(level, b, id, w, Outcome.RETREATING, at);
                }
            }
            if (!unresolved(w.state)) continue;
            if (!(level.getEntity(id) instanceof TermiteWorkerEntity worker)) {
                // An unload/reload gap is not a casualty. Keep its last known side and owner.
                state(level, b, id, w, Outcome.ABSENT, w.lastCell);
                continue;
            }
            BlockPos cell = worker.blockPosition();
            if (!colony.getId().equals(worker.getColonyId())) state(level, b, id, w, Outcome.CANCELLED, cell);
            else if (!worker.isAlive()) state(level, b, id, w, Outcome.DEAD, cell);
            else if (worker.isDowned()) state(level, b, id, w, Outcome.DOWNED, cell);
            else if (worker.isPinned()) state(level, b, id, w, Outcome.PINNED, cell);
            else if (b.sealed) state(level, b, id, w,
                    reachedInside(level, b, cell) ? Outcome.RESCUED : Outcome.STRANDED, cell);
            else if (p.reopenedAt >= 0) {
                if (reachedInside(level, b, cell)) state(level, b, id, w, Outcome.RESCUED, cell);
                else state(level, b, id, w, Outcome.STRANDED, cell);
            } else {
                checkRetreatDestination(level, b, worker, w);
                state(level, b, id, w, w.retreatTo == null || level.getGameTime() < w.nextTry
                        ? Outcome.WAITING : Outcome.RETREATING, cell);
            }
        }
    }

    /** A lateral opening may expose a prior evacuee; do not pull workers off a different, registered route. */
    private boolean exposedLateral(ServerLevel level, Breach b, BlockPos at) {
        if (!LandReady.at(level, at) || !at.closerThan(b.at, numbers().drumReach())) return false;
        for (var route : colony.foragingHoles().tunnels(level)) {
            if (!route.hole().equals(b.physical.route)
                    && (route.tunnel().contains(at) || route.hole().equals(at) || belongsToExtension(route, at))) return false;
        }
        var state = level.getBlockState(at);
        if (!state.getCollisionShape(level, at).isEmpty()) return false;
        for (Direction direction : Direction.Plane.HORIZONTAL) {
            BlockPos neighbour = at.relative(direction);
            if (!LandReady.at(level, neighbour) || !affects(level, b, neighbour)) continue;
            var connected = level.getBlockState(neighbour);
            if (!FacedWall.hasFace(state, direction) && !FacedWall.hasFace(connected, direction.getOpposite())
                    && connected.getCollisionShape(level, neighbour).isEmpty()) return true;
        }
        return false;
    }

    private boolean safeShelter(ServerLevel level, BlockPos shelter) {
        return LandReady.round(level, shelter, AbstractAntEntity.OPENING_STEPS + 1)
                && level.isPositionEntityTicking(shelter)
                && AbstractAntEntity.shelteredAt(level, colony, shelter);
    }

    private void checkRetreatDestination(ServerLevel level, Breach b, TermiteWorkerEntity worker, Participant member) {
        long now = level.getGameTime();
        if (now < member.nextShelterCheck) return;
        member.nextShelterCheck = now + WORK_RETRY;
        if (member.retreatTo != null && safeShelter(level, member.retreatTo)) return;
        var tunnel = route(level, b.physical.route);
        if (tunnel == null) return;
        int plug = tunnel.tunnel().indexOf(b.plug);
        if (plug < 1) return;
        var options = new LinkedHashSet<>(tunnel.tunnel().subList(0, plug));
        colony.nest().getAllRoomCells(level).stream()
                .filter(p -> p.closerThan(b.behind, numbers().drumReach())).forEach(options::add);
        options.removeIf(p -> !safeShelter(level, p));
        var map = new LevelCellMap(level, worker);
        Foothold from = worker.getNavigator().getHold();
        if (from == null || !from.cell().equals(worker.blockPosition()) || !from.isValid(map)) {
            BlockPos floor = AntPathFinder.floorCell(map, worker.blockPosition());
            from = floor == null ? null : Foothold.floor(floor);
        }
        var path = from == null || options.isEmpty() ? null
                : AntPathFinder.find(map, List.of(from), options, 500, AntPathFinder.StepCosts.NONE);
        BlockPos next = path == null ? null : path.end().cell();
        if (!java.util.Objects.equals(next, member.retreatTo)) {
            member.retreatTo = next;
            member.token = ++taskToken;
            member.nextTry = Math.max(member.nextTry, now);
            event(level, b, next == null ? "no-sheltered-destination" : "alternate-shelter", worker.getUUID(),
                    next == null ? worker.blockPosition() : next);
            changed(level);
        }
    }

    private boolean reachedInside(ServerLevel level, Breach b, BlockPos cell) {
        var route = route(level, b.physical.route);
        if (route == null) return false;
        int there = route.tunnel().indexOf(cell);
        return (there >= 0 && there < route.tunnel().indexOf(b.plug) || colony.nest().getAllRoomCells(level).contains(cell))
                && safeShelter(level, cell);
    }

    private boolean localFoe(ServerLevel level, Breach b, int radius) {
        double squared = radius * radius;
        Vec3 center = Vec3.atCenterOf(b.at);
        return !level.getEntitiesOfClass(LivingEntity.class, new AABB(b.at).inflate(radius),
                foe -> foe.distanceToSqr(center) <= squared
                        && Fights.isFoe(colony.profile(), colony.getSpecies(), colony.getId(), foe)
                        && closestIncident(level, foe, radius) == b).isEmpty();
    }

    private @Nullable Breach closestIncident(ServerLevel level, LivingEntity foe, int radius) {
        Breach best = null;
        boolean ownRoute = false;
        double nearest = radius * radius;
        var cell = foe.blockPosition();
        for (Breach b : breaches) {
            if (b.physical == null || b.physical.reopenedAt >= 0) continue;
            double d = foe.distanceToSqr(Vec3.atCenterOf(b.at));
            if (d > radius * radius) continue;
            boolean on = b.at.equals(cell) || affects(level, b, cell);
            if (best == null || on && !ownRoute || on == ownRoute && d < nearest) {
                best = b;
                ownRoute = on;
                nearest = d;
            }
        }
        return best;
    }

    private boolean faceReady(ServerLevel level, Breach b) {
        return LandReady.at(level, b.plug) && LandReady.at(level, b.behind) && LandReady.at(level, b.waitAt)
                && LandReady.at(level, b.deeper) && level.isPositionEntityTicking(b.plug)
                && level.isPositionEntityTicking(b.behind) && level.isPositionEntityTicking(b.waitAt)
                && level.isPositionEntityTicking(b.deeper);
    }

    private boolean workTerrain(ServerLevel level, Breach b) {
        var route = route(level, b.physical.route);
        if (route == null) return false;
        int i = route.tunnel().indexOf(b.plug);
        if (i < 1 || i + 1 >= route.tunnel().size() || !b.behind.equals(route.tunnel().get(i - 1))
                || !b.waitAt.equals(route.tunnel().get(i + 1)) || !b.deeper.equals(route.tunnel().get(Math.max(0, i - 3))))
            return false;
        // Only the exact, currently loaded face is writable. An unknown block, fluid or block entity is never a plug.
        return LandReady.at(level, b.behind) && LandReady.at(level, b.waitAt) && LandReady.at(level, b.deeper)
                && level.isPositionEntityTicking(b.plug) && level.isPositionEntityTicking(b.behind)
                && level.isPositionEntityTicking(b.waitAt) && level.isPositionEntityTicking(b.deeper)
                && !level.getBlockState(b.behind).hasBlockEntity()
                && level.getFluidState(b.behind).isEmpty()
                && level.getBlockState(b.behind).getCollisionShape(level, b.behind).isEmpty()
                && !level.getBlockState(b.plug).hasBlockEntity()
                && level.getFluidState(b.plug).isEmpty();
    }

    private boolean vacant(ServerLevel level, BlockPos cell) {
        return level.getEntitiesOfClass(LivingEntity.class, new AABB(cell), LivingEntity::isAlive).isEmpty();
    }

    /** Ordinary drying is not an ownership change; a different block or a changed layer still is. */
    private boolean samePhysicalPlug(BlockState found) {
        BlockState installed = plugState();
        if (found == installed) return true;
        return found.is(installed.getBlock()) && found.hasProperty(MoundSoil.AGE) && installed.hasProperty(MoundSoil.AGE)
                && found.getValue(MoundSoil.AGE) >= installed.getValue(MoundSoil.AGE)
                && found.setValue(MoundSoil.AGE, installed.getValue(MoundSoil.AGE)) == installed;
    }

    private boolean routeOpens(ServerLevel level, Breach b) {
        // The stored local route must still have clear nest and outside passage, not a new wall or fluid.
        var route = route(level, b.physical.route);
        if (route == null) return false;
        List<BlockPos> cells = route.tunnel();
        int first = cells.indexOf(b.deeper);
        int last = cells.indexOf(b.waitAt);
        if (first < 0 || last <= first) return false;
        for (BlockPos p : cells.subList(first, cells.size())) {
            if (p.equals(b.plug)) continue;
            if (!LandReady.at(level, p) || !level.getFluidState(p).isEmpty()
                    || !level.getBlockState(p).getCollisionShape(level, p).isEmpty()) return false;
        }
        return true;
    }

    private boolean helperAvailable(ServerLevel level, Breach b, long now) {
        Physical p = b.physical;
        if (p.helper != null) {
            if (level.getEntity(p.helper) instanceof TermiteWorkerEntity w
                    && Phase7SealWork.canStand(level, colony, b.behind, b.plug, w)) {
                if (now < p.helperUntil && w.blockPosition().equals(b.behind) && p.helperArrived >= 0) return true;
                if (now < p.helperUntil) { p.helperArrived = -1; return false; }
            }
            if (now < p.helperUntil && level.getEntity(p.helper) == null) return false; // bounded load grace
            event(level, b, "worker-released", p.helper, b.behind);
            releaseWorker(p, now, true);
            changed(level);
        }
        if (now < p.helperRetry) return false;
        p.helperRetry = now + WORK_RETRY;
        TermiteWorkerEntity selected = Phase7SealWork.choose(level, colony, b.behind, b.plug,
                w -> !w.getUUID().equals(p.failedHelper) && !keepsPhysical(w.getUUID()) && !affects(level, b, w.blockPosition()), p.helperSearch);
        if (selected == null) {
            p.failedHelper = null; // after another bounded check, allow a recovered worker to try again
            return false;
        }
        p.helper = selected.getUUID();
        p.helperToken = ++taskToken;
        p.helperUntil = now + WORK_LEASE;
        event(level, b, b.sealed ? "reopen-assigned" : "seal-assigned", p.helper, selected.blockPosition());
        changed(level);
        return false;
    }

    private void tickPhysical(ServerLevel level, Breach b, long now, SavannaNumbers.RaidNumbers numbers) {
        Physical p = b.physical;
        reconcile(level, b);
        if (p.reopenedAt >= 0) {
            if (now - p.reopenedAt > RESTORED_TRACE && p.workers.values().stream().noneMatch(w -> unresolved(w.state))
                    && b.shutOut.isEmpty()) removePhysical(level, b);
            return;
        }
        if (localFoe(level, b, numbers.drumReach())) {
            b.lastFoe = now;
            changed(level);
        }
        if (!b.sealed && now - b.due > numbers.plugGiveUpTicks() * 3L) {
            for (var entry : p.workers.entrySet())
                if (unresolved(entry.getValue().state))
                    state(level, b, entry.getKey(), entry.getValue(), Outcome.CANCELLED, entry.getValue().lastCell);
            event(level, b, "open-expired", p.helper, b.plug);
            removePhysical(level, b);
            return;
        }
        if (!faceReady(level, b)) return; // disk/chunk loading has not yet supplied evidence against this lease
        BlockState there = level.getBlockState(b.plug);
        if (b.sealed && (!b.ours || !samePhysicalPlug(there))) {
            noteAlteration(level, b, there, now);
            return;
        }
        if (!workTerrain(level, b)) {
            releaseInvalidFace(level, b);
            return;
        }
        if (!b.sealed) {
            if (!there.isAir()) {
                releaseInvalidFace(level, b);
                return;
            }
            if (!vacant(level, b.plug)) {
                if (p.helper != null && now >= p.helperUntil) releaseInvalidFace(level, b);
                return;
            }
            boolean helperReady = helperAvailable(level, b, now);
            if (now < b.due || !helperReady || now - p.helperArrived < 2
                    || now - b.due < numbers.plugGiveUpTicks() && soldierComing(level, b)
                    || p.workers.values().stream().anyMatch(w -> w.state == Outcome.RETREATING
                            || w.state == Outcome.WAITING || w.state == Outcome.ABSENT)) return;
            BlockState plug = plugState();
            if (!level.setBlockAndUpdate(b.plug, plug) || level.getBlockState(b.plug) != plug) return;
            b.sealed = true;
            b.ours = true;
            for (var e : p.workers.entrySet()) if (unresolved(e.getValue().state))
                state(level, b, e.getKey(), e.getValue(), Outcome.STRANDED, e.getValue().lastCell);
            shutOut(level, b);
            event(level, b, "sealed", p.helper, b.behind);
            releaseWorker(p, now, false);
            colony.nest().waysChanged();
            changed(level);
        } else if (colony.isForagingTime(level)
                && (now - b.lastFoe >= numbers.overAfterTicks() || now - b.due >= SEAL_MOST) && routeOpens(level, b)) {
            if (!vacant(level, b.plug) || !helperAvailable(level, b, now) || now - p.helperArrived < 2) return;
            if (!level.removeBlock(b.plug, false) || !level.getBlockState(b.plug).isAir()) return;
            event(level, b, "reopened", p.helper, b.behind);
            b.sealed = false;
            b.ours = false;
            p.reopenedAt = now;
            releaseWorker(p, now, false);
            clearAlarm(b);
            colony.nest().waysChanged();
            changed(level);
        } else if (p.helper != null) {
            releaseWorker(p, now, false); // renewed local alarm, daylight or a changed return path
            changed(level);
        }
    }

    private void noteAlteration(ServerLevel level, Breach b, BlockState there, long now) {
        Physical p = b.physical;
        // A different block (including a block entity) is not ours to remove. Keep the outside identities
        // and distinguish a foreign obstruction and eventual external clearance from native reopening.
        if (!p.altered) {
            p.altered = true;
            b.ours = false;
            releaseWorker(p, now, false);
            clearAlarm(b);
            event(level, b, "cover-changed-externally", null, b.plug);
            changed(level);
        }
        if (there.isAir()) {
            b.sealed = false;
            p.reopenedAt = now;
            event(level, b, "external-clearance", null, b.plug);
            changed(level);
        }
    }

    private void releaseInvalidFace(ServerLevel level, Breach b) {
        var p = b.physical;
        if (p.helper == null) return;
        event(level, b, "worker-released/invalid-face", p.helper, b.behind);
        releaseWorker(p, level.getGameTime(), true);
        changed(level);
    }

    private void clearAlarm(Breach b) {
        colony.part(SavannaParts.ALARM).ifPresent(a -> a.phase7Clear(b.plug));
    }

    private void removePhysical(ServerLevel level, Breach b) {
        breaches.remove(b);
        clearAlarm(b);
        changed(level);
    }
    private boolean nearInnerRoute(ServerLevel level, Breach b, BlockPos cell) {
        var route = route(level, b.physical.route);
        if (route == null) return false;
        int i = route.tunnel().indexOf(b.plug);
        return i >= 1 && route.tunnel().subList(0, i).contains(cell);
    }

    // --- saving ---------------------------------------------------------------------------------------------------

    void save(CompoundTag tag) {
        ListTag list = new ListTag();
        for (Breach breach : breaches) {
            if (breach.physical == null && !breach.sealed && colony.version() != SavannaParts.TERMITE_TRIAL) continue;
            CompoundTag one = new CompoundTag();
            one.put("at", NbtUtils.writeBlockPos(breach.at));
            one.put("plug", NbtUtils.writeBlockPos(breach.plug));
            one.put("behind", NbtUtils.writeBlockPos(breach.behind));
            one.put("deeper", NbtUtils.writeBlockPos(breach.deeper));
            one.put("wait", NbtUtils.writeBlockPos(breach.waitAt));
            one.putLong("due", breach.due);
            one.putLong("lastFoe", breach.lastFoe);
            one.putBoolean("ours", breach.ours);
            if (!breach.sealed) one.putBoolean("pending", true);
            if (breach.physical != null) {
                one.put(PHYSICAL_KEY, savePhysical(breach));
            } else if (!breach.sealed) {
                if (breach.plugger != null) one.putUUID("plugger", breach.plugger);
                ListTag retreating = new ListTag();
                breach.retreating.forEach(id -> retreating.add(NbtUtils.createUUID(id)));
                one.put("retreating", retreating);
            }
            list.add(one);
        }
        tag.put("raidSeals", list);
        if (physicalMode()) tag.putLong(PHYSICAL_CLOCK_KEY, physicalClock);
    }

    void load(CompoundTag tag) {
        breaches.clear();
        boolean marked = physicalMode();
        if (!marked && tag.contains(PHYSICAL_CLOCK_KEY)) throw sealData("clock without an opted-in colony");
        physicalClock = marked ? clock(tag, PHYSICAL_CLOCK_KEY, 0, MAX_PHYSICAL_TICK) : 0;
        var physicalFaces = new LinkedHashSet<BlockPos>();
        var liveRoutes = new LinkedHashSet<BlockPos>();
        var liveHelpers = new LinkedHashSet<UUID>();
        ListTag saved = marked ? typedList(tag, "raidSeals", Tag.TAG_COMPOUND, MOST)
                : tag.getList("raidSeals", Tag.TAG_COMPOUND);
        for (Tag t : saved) {
            CompoundTag one = (CompoundTag) t;
            if (one.contains(PHYSICAL_KEY)) {
                Breach physical = loadPhysical(one);
                if (!physicalFaces.add(physical.plug)
                        || physical.physical.reopenedAt < 0 && !liveRoutes.add(physical.physical.route)
                        || physical.physical.helper != null && !liveHelpers.add(physical.physical.helper))
                    throw sealData("duplicate face, route or helper lease");
                breaches.add(physical);
                continue;
            }
            if (marked) throw sealData("missing physical state");
            BlockPos at = NbtUtils.readBlockPos(one, "at").orElse(null);
            BlockPos plug = NbtUtils.readBlockPos(one, "plug").orElse(null);
            BlockPos behind = NbtUtils.readBlockPos(one, "behind").orElse(plug);
            BlockPos deeper = NbtUtils.readBlockPos(one, "deeper").orElse(plug);
            BlockPos wait = NbtUtils.readBlockPos(one, "wait").orElse(plug);
            if (at == null || plug == null) {
                continue;
            }
            Breach breach = new Breach(at, plug, behind, deeper, wait, one.getLong("due"));
            breach.lastFoe = one.getLong("lastFoe");
            breach.sealed = !one.getBoolean("pending");
            if (!breach.sealed) {
                if (colony.version() != SavannaParts.TERMITE_TRIAL) continue;
                if (one.hasUUID("plugger")) breach.plugger = one.getUUID("plugger");
                for (Tag id : one.getList("retreating", Tag.TAG_INT_ARRAY))
                    breach.retreating.add(NbtUtils.loadUUID(id));
            }
            breach.ours = one.getBoolean("ours");
            breaches.add(breach);
        }
    }

    private static final String PHYSICAL_KEY = "phase7";
    private static final String PHYSICAL_CLOCK_KEY = "phase7IncidentClock";
    private static final int PHYSICAL_FORMAT = 1;
    // Absolute world game time, not day/weather time. A century of uninterrupted server ticks leaves
    // ample support for real worlds while rejecting values that can keep corrupt work active forever.
    private static final long MAX_PHYSICAL_TICK = 20L * 86_400 * 366 * 100;
    private static final Set<String> PHYSICAL_FIELDS = Set.of(
            "format", "owner", "site", "route", "reopened", "altered", "signal", "search", "helper", "failedHelper", "helperUntil", "helperRetry", "workers", "outside");
    private static final Set<String> WORKER_FIELDS = Set.of("id", "outcome", "lastCell", "retreatTo", "nextTry");

    private CompoundTag savePhysical(Breach breach) {
        var p = breach.physical;
        var extension = new CompoundTag();
        extension.putInt("format", PHYSICAL_FORMAT);
        extension.putUUID("owner", colony.getId());
        extension.putLong("site", colony.getCenter().asLong());
        extension.putLong("route", p.route.asLong());
        extension.putLong("reopened", p.reopenedAt);
        extension.putBoolean("altered", p.altered);
        if (p.reopenedAt < 0) colony.part(SavannaParts.ALARM).map(a -> a.signal(breach.plug)).ifPresent(s -> {
            var signal = new CompoundTag();
            signal.putLong("started", s.started());
            signal.putLong("fed", s.fed());
            signal.putDouble("base", s.base());
            signal.putBoolean("insects", s.insects());
            physicalClock = Math.max(physicalClock, s.fed());
            extension.put("signal", signal);
        });
        if (p.helper != null) extension.putUUID("helper", p.helper);
        if (p.failedHelper != null) extension.putUUID("failedHelper", p.failedHelper);
        extension.putLong("helperUntil", p.helperUntil);
        extension.putLong("helperRetry", p.helperRetry);
        if (p.helperSearch.next > 0) extension.putInt("search", p.helperSearch.next);
        var travellers = new ListTag();
        for (var e : p.workers.entrySet()) {
            var w = e.getValue();
            var witness = new CompoundTag();
            witness.putUUID("id", e.getKey());
            witness.putString("outcome", w.state.name());
            witness.putLong("lastCell", w.lastCell.asLong());
            if (w.retreatTo != null) witness.putLong("retreatTo", w.retreatTo.asLong());
            witness.putLong("nextTry", w.nextTry);
            travellers.add(witness);
        }
        extension.put("workers", travellers);
        var escorts = new ListTag();
        for (var id : breach.shutOut) escorts.add(NbtUtils.createUUID(id));
        extension.put("outside", escorts);
        // A worker's arrival proof and running-goal token belong to this live process, never the save.
        return extension;
    }

    private Breach loadPhysical(CompoundTag one) {
        if (!physicalMode() || !(one.get(PHYSICAL_KEY) instanceof CompoundTag cfg)
                || !PHYSICAL_FIELDS.containsAll(cfg.getAllKeys())
                || !cfg.contains("format", Tag.TAG_INT) || cfg.getInt("format") != PHYSICAL_FORMAT
                || !cfg.hasUUID("owner") || !colony.getId().equals(cfg.getUUID("owner"))
                || !cfg.contains("site", Tag.TAG_LONG) || cfg.getLong("site") != colony.getCenter().asLong()
                || !flag(one, "ours") || one.contains("pending") && !flag(one, "pending")
                || one.contains("plugger") || one.contains("retreating")) throw sealData("unsupported state");
        BlockPos at = loadFace(one, "at");
        BlockPos plug = loadFace(one, "plug");
        BlockPos behind = loadFace(one, "behind");
        BlockPos deep = loadFace(one, "deeper");
        BlockPos wait = loadFace(one, "wait");
        var b = new Breach(at, plug, behind, deep, wait,
                clock(one, "due", 0, physicalClock + Math.max(0, numbers().plugAfterTicks())));
        b.lastFoe = clock(one, "lastFoe", 0, physicalClock);
        b.sealed = !one.getBoolean("pending");
        b.ours = one.getBoolean("ours");
        if (b.ours && !b.sealed || behind.equals(plug) || wait.equals(plug) || wait.equals(behind)
                || deep.equals(plug) || behind.distSqr(plug) > 2 || wait.distSqr(plug) > 2)
            throw sealData("inconsistent face");
        var route = packedPos(cfg, "route", true);
        var p = b.physical = new Physical(route);
        p.reopenedAt = clock(cfg, "reopened", -1, physicalClock);
        if (!flag(cfg, "altered")) throw sealData("invalid alteration witness");
        p.altered = cfg.getBoolean("altered");
        if (b.sealed && b.ours == p.altered || p.altered && (b.ours || !b.sealed && p.reopenedAt < 0))
            throw sealData("inconsistent ownership");
        if (p.reopenedAt >= 0 && p.reopenedAt < b.lastFoe) throw sealData("reopening before the last threat");
        if (cfg.contains("search")) {
            if (!cfg.contains("search", Tag.TAG_INT) || cfg.getInt("search") < 0) throw sealData("invalid helper search");
            p.helperSearch.next = cfg.getInt("search");
        }
        p.helper = optionalId(cfg, "helper");
        p.failedHelper = optionalId(cfg, "failedHelper");
        p.helperUntil = clock(cfg, "helperUntil", 0, physicalClock + WORK_LEASE);
        p.helperRetry = clock(cfg, "helperRetry", 0, physicalClock + WORK_RETRY);
        if (p.helper != null && p.helperUntil == 0 || p.reopenedAt >= 0 && b.sealed
                || (p.reopenedAt >= 0 || p.altered) && p.helper != null) throw sealData("inconsistent helper lease");
        if (p.helper != null) p.helperToken = ++taskToken;
        // Replay never accepts a saved worker-at-stand flag. Shape and actual arrival are certified on live ticks.
        for (Tag t : typedList(cfg, "workers", Tag.TAG_COMPOUND, MAX_PARTICIPANTS)) {
            CompoundTag w = (CompoundTag) t;
            if (!WORKER_FIELDS.containsAll(w.getAllKeys()) || !w.hasUUID("id") || !w.contains("outcome", Tag.TAG_STRING))
                throw sealData("invalid worker");
            UUID id = w.getUUID("id");
            var slot = new Participant(Outcome.valueOf(w.getString("outcome")), packedPos(w, "lastCell", false), ++taskToken);
            slot.nextTry = clock(w, "nextTry", 0, physicalClock + WORK_RETRY);
            if (w.contains("retreatTo")) slot.retreatTo = packedPos(w, "retreatTo", true);
            if (p.workers.putIfAbsent(id, slot) != null
                    || id.equals(p.helper) && unresolved(slot.state)) throw sealData("duplicate work");
        }
        if (cfg.contains("signal")) {
            var signal = cfg.getCompound("signal");
            long fed = clock(signal, "fed", 0, physicalClock);
            long started = clock(signal, "started", 0, fed);
            double base = signal.getDouble("base");
            if (p.reopenedAt >= 0 || !flag(signal, "insects") || !signal.contains("base", Tag.TAG_DOUBLE)
                    || !Double.isFinite(base) || base <= 0) throw sealData("invalid branch signal");
            var saved = new Alarm.Signal(started, fed, base, signal.getBoolean("insects"));
            colony.part(SavannaParts.ALARM).ifPresent(a -> a.restoreSignal(b.plug, b.at, saved, physicalClock));
        }
        for (Tag t : typedList(cfg, "outside", Tag.TAG_INT_ARRAY, MAX_PARTICIPANTS)) {
            UUID id = NbtUtils.loadUUID(t);
            if (!b.shutOut.add(id) || p.workers.containsKey(id) || id.equals(p.helper)) throw sealData("duplicate outside identity");
        }
        return b;
    }

    /** Loaded coordinates are validated before any block read; route shape is tested once the chunks are awake. */
    private BlockPos loadFace(CompoundTag tag, String key) {
        var p = NbtUtils.readBlockPos(tag, key).orElseThrow(() -> sealData("invalid " + key));
        if (!localPosition(p)) throw sealData("non-local " + key);
        return p;
    }

    private BlockPos packedPos(CompoundTag tag, String key, boolean local) {
        if (!tag.contains(key, Tag.TAG_LONG)) throw sealData("missing " + key);
        BlockPos pos = BlockPos.of(tag.getLong(key));
        if (local && !localPosition(pos) || Math.abs(pos.getX()) > 30_000_000 || Math.abs(pos.getZ()) > 30_000_000)
            throw sealData("impossible " + key);
        return pos;
    }

    private boolean localPosition(BlockPos p) {
        return p.distSqr(colony.getCenter()) <= Math.pow(Math.max(32, colony.foragingRadius() + 16), 2);
    }

    private static @Nullable UUID optionalId(CompoundTag tag, String key) {
        if (!tag.contains(key)) return null;
        if (!tag.hasUUID(key)) throw sealData("invalid " + key);
        return tag.getUUID(key);
    }

    private static boolean flag(CompoundTag tag, String key) {
        return tag.contains(key, Tag.TAG_BYTE) && (tag.getByte(key) == 0 || tag.getByte(key) == 1);
    }

    private static long clock(CompoundTag tag, String key, long minimum, long maximum) {
        if (!tag.contains(key, Tag.TAG_LONG)) throw sealData("invalid " + key);
        long value = tag.getLong(key);
        if (value < minimum || value > MAX_PHYSICAL_TICK || value > maximum) throw sealData("out-of-range " + key);
        return value;
    }

    private static ListTag typedList(CompoundTag tag, String key, int type, int max) {
        if (!(tag.get(key) instanceof ListTag list) || list.size() > max
                || !list.isEmpty() && list.getElementType() != type) throw sealData("invalid " + key + " list");
        return list;
    }

    private static IllegalArgumentException sealData(String reason) {
        return new IllegalArgumentException("Invalid Phase 7 incident data: " + reason);
    }

    /** Tests: a seal of every kind of field, so the save and load check sees them all. */
    void fillForTests(ServerLevel level) {
        BlockPos at = colony.getCenter().offset(12, -2, 0);
        Breach breach = new Breach(at, at.west(4), at.west(5), at.west(7), at.west(3), 100);
        breach.sealed = true;
        breach.ours = true;
        breach.lastFoe = 120;
        breaches.add(breach);
    }
}
