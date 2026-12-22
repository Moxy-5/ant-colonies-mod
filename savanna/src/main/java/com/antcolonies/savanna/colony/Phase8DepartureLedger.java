package com.antcolonies.savanna.colony;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Predicate;

import com.antcolonies.colony.LineageBrood.Sex;
import com.antcolonies.colony.NestPlan;
import com.antcolonies.savanna.colony.Phase8DepartureAuthority.StarterReceipt;
import com.antcolonies.savanna.colony.Phase8FlightProgress.Stage;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import org.jetbrains.annotations.Nullable;

/**
 * Dormant parent-side 8B authority. Attach only to the exact 8B arena/parent compound after the
 * 8A gate. This class has no game tick, spawn, world edit, food debit, or settlement side effect.
 */
public final class Phase8DepartureLedger {
    private static final int FORMAT = 1, ARCHIVE_FORMAT = 2;
    static final int LIMIT = 32, ARCHIVE_LIMIT = 1024;
    private static final Set<String> ARCHIVE_KEYS = Set.of("format", "natal", "arena", "mound", "clock", "departed", "archive");
    private static final Set<String> KEYS = Set.of("format", "natal", "arena", "mound", "clock", "departed");
    private static final Set<String> SEAL_KEYS = Set.of("arena", "plot", "pair", "daughter", "at", "boundAt");

    private final UUID natal;
    private final UUID arena;
    private final BlockPos mound;
    private final Phase8FlightClock clock;
    private final Map<UUID, Entry> departed = new LinkedHashMap<>();
    private final Map<UUID, Phase8ArchivedDeparture> archive = new LinkedHashMap<>();
    private final Set<UUID> spentStarters = new java.util.HashSet<>();

    Phase8DepartureLedger(UUID natal, UUID arena, BlockPos mound) {
        this(natal, arena, mound, new Phase8FlightClock());
    }

    private Phase8DepartureLedger(UUID natal, UUID arena, BlockPos mound, Phase8FlightClock clock) {
        this.natal = Objects.requireNonNull(natal);
        this.arena = Objects.requireNonNull(arena);
        this.mound = Objects.requireNonNull(mound).immutable();
        this.clock = Objects.requireNonNull(clock);
    }

    /** A corroborating pointer, not authority to create a daughter, bind a royal, or transfer a token. */
    public record SealPointer(UUID arena, int plot, UUID pair, UUID daughter, long at, long boundAt) {
        public SealPointer {
            Objects.requireNonNull(arena);
            Objects.requireNonNull(pair);
            Objects.requireNonNull(daughter);
            if (plot < 0 || plot >= 3 || at < 0 || boundAt < at || boundAt == Long.MAX_VALUE || pair.equals(daughter))
                throw new IllegalArgumentException("Unsupported settlement pointer");
        }
    }

    /** One ledger row owns one departed member; a pointer never replaces the arena's full sealed witness. */
    public record Entry(Phase8FlightProgress progress, @Nullable StarterReceipt starter, @Nullable SealPointer seal,
                        long diedAt, long withdrawnAt) {
        public Entry(Phase8FlightProgress progress, @Nullable StarterReceipt starter, @Nullable SealPointer seal, long diedAt) {
            this(progress, starter, seal, diedAt, -1);
        }
        public Entry {
            Objects.requireNonNull(progress);
            if ((progress.sex() == Sex.MALE) != (starter != null)) throw new IllegalArgumentException("Wrong starter sex");
            if (starter != null) {
                var key = starter.key();
                if (!starter.token().equals(progress.starter()) || !key.member().natal().equals(progress.natal())
                        || !key.member().id().equals(progress.member()) || key.member().sex() != progress.sex()
                        || key.generation() != progress.generation() || key.departedAt() != progress.departedAt())
                    throw new IllegalArgumentException("Starter proof does not belong to this exact departing male");
            }
            if (diedAt < -1 || diedAt == Long.MAX_VALUE || diedAt >= 0 && (diedAt < progress.changedAt() || seal != null && diedAt < seal.boundAt())
                    || seal != null && (progress.stage() != Stage.GROUNDED || seal.at() < progress.shedAt())
                    || withdrawnAt < -1 || withdrawnAt == Long.MAX_VALUE
                    || withdrawnAt >= 0 && (!isFailed(progress) || withdrawnAt <= progress.changedAt() || diedAt >= 0 || seal != null)) {
                throw new IllegalArgumentException("Contradictory terminal disposition");
            }
        }

        public boolean airborne() { return progress.stage().airborne(); }
        public boolean grounded() { return progress.stage() == Stage.GROUNDED; }
        public boolean activeBody() { return diedAt == -1 && seal == null && (airborne() || grounded()); }
        boolean awaitingFailedLanding() { return isFailed(progress) && diedAt == -1 && withdrawnAt == -1; }

        private static boolean isFailed(Phase8FlightProgress progress) {
            return progress.stage() == Stage.FAILED || progress.stage() == Stage.FAILED_GROUNDED;
        }
    }

    public record ClockView(long spell, int windows, long firstDeparture, boolean soaking,
                            boolean preparationOpen, boolean mayDepart) {}

    UUID arena() { return arena; }

    java.util.List<Entry> activeEntries() {
        return departed.values().stream().filter(Entry::activeBody).toList();
    }

    boolean hasAwaitingFailedLanding() {
        return departed.values().stream().anyMatch(Entry::awaitingFailedLanding);
    }

    void observe(long now, long dayTime, boolean raining) {
        clock.observe(now, dayTime, raining);
    }

    public ClockView clockView(long now, Phase8FlightClock.LaunchGates gates) {
        return clockView(now, gates, row -> true);
    }

    ClockView clockView(long now, Phase8FlightClock.LaunchGates gates, Predicate<Entry> clear) {
        boolean room = departed.size() < LIMIT || compactable(clear) != null;
        return new ClockView(clock.spell(), clock.windowsUsed(), clock.firstDeparture(),
                clock.soakingRain(now), room && clock.mayPrepare(now), room && clock.permitsDeparture(now, gates));
    }

    public Optional<Entry> entry(UUID member) {
        var packed = archive.get(member);
        return Optional.ofNullable(packed == null ? departed.get(member) : packed.unpack(member, natal, mound));
    }

    boolean contains(UUID member) { return departed.containsKey(member) || archive.containsKey(member); }

    public int size() { return departed.size() + archive.size(); }

    /** No lifetime walk on the launch path: at most 32 working slots, plus an archive size lookup. */
    int remaining(Predicate<Entry> clear) {
        int reusable = 0;
        for (Entry row : departed.values()) {
            if (Phase8ArchivedDeparture.terminal(row) && clear.test(row)) reusable++;
        }
        return LIMIT - departed.size() + Math.min(reusable, ARCHIVE_LIMIT - archive.size());
    }

    private @Nullable Entry compactable(Predicate<Entry> clear) {
        if (archive.size() == ARCHIVE_LIMIT) return null;
        for (Entry row : departed.values())
            if (Phase8ArchivedDeparture.terminal(row) && clear.test(row)) return row;
        return null;
    }

    Map<UUID, Sex> issuedMembers() {
        var out = new LinkedHashMap<UUID, Sex>();
        archive.forEach((id, receipt) -> out.put(id, receipt.sex()));
        departed.forEach((id, entry) -> out.put(id, entry.progress().sex()));
        return Map.copyOf(out);
    }

    /** The host first proves the same loaded HOME owner, C1 permit and actual flank. No mutation on refusal. */
    boolean commitDeparture(Phase8FlightProgress progress, @Nullable StarterReceipt starter, long now,
                            Phase8FlightClock.LaunchGates gates) {
        return commitDeparture(progress, starter, now, gates, row -> true);
    }

    boolean commitDeparture(Phase8FlightProgress progress, @Nullable StarterReceipt starter, long now,
                            Phase8FlightClock.LaunchGates gates, Predicate<Entry> clear) {
        if (progress == null || !belongsToHost(progress) || progress.stage() != Stage.ASCEND
                || progress.departedAt() != now || progress.spell() != clock.spell()
                || contains(progress.member()) || starter != null && (!withinNatalFootprint(mound, starter.source())
                || spentStarters.contains(starter.token()))) return false;
        final Entry candidate;
        try {
            candidate = new Entry(progress, starter, null, -1);
        } catch (IllegalArgumentException unsupported) {
            return false;
        }
        // Stage exactly one terminal certificate before stamping the clock. A failed gate must not
        // compact, spend a starter, move an identity or change the v1 encoding.
        var old = departed.size() < LIMIT ? null : compactable(clear);
        if (old == null && departed.size() == LIMIT) return false;
        var packed = old == null ? null : Phase8ArchivedDeparture.pack(old);
        if (!clock.recordDeparture(now, gates)) return false;
        if (old != null) {
            archive.put(old.progress().member(), packed);
            departed.remove(old.progress().member());
        }
        if (starter != null) spentStarters.add(starter.token());
        departed.put(progress.member(), candidate);
        return true;
    }

    /** Exact before-state CAS; cannot change key, course, starter, natal or sex on stage advance. */
    boolean compareAndAdvance(Phase8FlightProgress before, Phase8FlightProgress after, long now) {
        if (before == null || after == null || after.changedAt() != now) return false;
        Entry old = departed.get(before.member());
        if (old == null || !old.activeBody() || !old.progress().equals(before)) return false;
        if ((after.stage() == Stage.FAILED_GROUNDED ? before.failGrounded(now) : before.advance(after.stage(), now))
                .filter(after::equals).isEmpty()) return false;
        departed.put(before.member(), new Entry(after, old.starter(), null, -1));
        return true;
    }

    boolean recordObservedDeath(UUID member, long now) {
        var old = departed.get(member);
        if (old == null || old.seal() != null || old.withdrawnAt() >= 0
                || now < old.progress().changedAt() || now == Long.MAX_VALUE) return false;
        if (old.diedAt() != -1) return old.diedAt() == now;
        departed.put(member, new Entry(old.progress(), old.starter(), null, now));
        return true;
    }

    /** Host-only CAS after ordinary gravity or real dawn left the exact living alate on safe ground. */
    boolean withdrawObservedAlive(Entry expected, long now) {
        var member = expected.progress().member();
        if (!expected.equals(departed.get(member)) || !expected.awaitingFailedLanding()
                || now <= expected.progress().changedAt() || now == Long.MAX_VALUE) return false;
        departed.put(member, new Entry(expected.progress(), expected.starter(), null, -1, now));
        return true;
    }

    private boolean canAcknowledgeVerifiedSeal(UUID member, SealPointer pointer, long now) {
        var old = departed.get(member);
        return old != null && pointer != null && old.grounded() && arena.equals(pointer.arena())
                && pointer.boundAt() <= now && pointer.at() >= old.progress().shedAt()
                && (old.diedAt() < 0 || old.diedAt() >= pointer.boundAt())
                && (old.seal() == null || old.seal().equals(pointer));
    }

    /** Only after checking the exact C4 witness and the C1 published birth anchor. Never recreate a body. */
    boolean acknowledgeVerifiedSeal(UUID member, SealPointer pointer, long now) {
        if (!canAcknowledgeVerifiedSeal(member, pointer, now)) return false;
        var old = departed.get(member);
        if (old.seal() == null) departed.put(member, new Entry(old.progress(), old.starter(), pointer, old.diedAt()));
        return true;
    }

    /** Check both original records before either ack. No entity read or callback is part of this reconciliation. */
    static boolean acknowledgeVerifiedPair(Phase8DepartureLedger femaleLedger, UUID female,
                                           Phase8DepartureLedger maleLedger, UUID male, SealPointer pointer, long now) {
        if (female.equals(male) || !femaleLedger.canAcknowledgeVerifiedSeal(female, pointer, now)
                || !maleLedger.canAcknowledgeVerifiedSeal(male, pointer, now)
                || femaleLedger.departed.get(female).progress().sex() != Sex.FEMALE
                || maleLedger.departed.get(male).progress().sex() != Sex.MALE) return false;
        // Each write preserves the old departure/starter and any chronologically compatible positive death.
        femaleLedger.acknowledgeVerifiedSeal(female, pointer, now);
        maleLedger.acknowledgeVerifiedSeal(male, pointer, now);
        return true;
    }

    CompoundTag save() {
        var tag = new CompoundTag();
        tag.putInt("format", archive.isEmpty() ? FORMAT : ARCHIVE_FORMAT);
        if (!archive.isEmpty()) {
            var history = new ListTag();
            archive.forEach((member, receipt) -> history.add(receipt.save(member)));
            tag.put("archive", history);
        }
        tag.putUUID("natal", natal);
        tag.putUUID("arena", arena);
        tag.putLong("mound", mound.asLong());
        tag.put("clock", clock.save());
        var rows = new ListTag();
        for (Entry entry : departed.values()) {
            var row = new CompoundTag();
            row.put("progress", entry.progress().save());
            if (entry.starter() != null) row.put("starter", entry.starter().save());
            if (entry.seal() != null) row.put("seal", saveSeal(entry.seal()));
            if (entry.diedAt() >= 0) row.putLong("diedAt", entry.diedAt());
            if (entry.withdrawnAt() >= 0) row.putLong("withdrawnAt", entry.withdrawnAt());
            rows.add(row);
        }
        tag.put("departed", rows);
        return tag;
    }

    /** The host must quarantine the raw companion on empty; absence must not become fresh flight authority. */
    static Optional<Phase8DepartureLedger> read(CompoundTag raw, UUID natal, UUID arena, BlockPos mound, long now,
                                              Set<UUID> stillHomeOrRetired) {
        boolean packed = raw.contains("archive");
        if (!raw.getAllKeys().equals(packed ? ARCHIVE_KEYS : KEYS) || !raw.contains("format", Tag.TAG_INT)
                || raw.getInt("format") != (packed ? ARCHIVE_FORMAT : FORMAT)
                || !raw.hasUUID("natal") || !natal.equals(raw.getUUID("natal"))
                || !raw.hasUUID("arena") || !arena.equals(raw.getUUID("arena"))
                || !raw.contains("mound", Tag.TAG_LONG) || !mound.equals(BlockPos.of(raw.getLong("mound")))
                || !raw.contains("clock", Tag.TAG_COMPOUND) || !(raw.get("departed") instanceof ListTag rows)
                || rows.size() > LIMIT || !rows.isEmpty() && rows.getElementType() != Tag.TAG_COMPOUND) return Optional.empty();
        var time = Phase8FlightClock.read(raw.getCompound("clock"), now);
        if (time.isEmpty()) return Optional.empty();
        var result = new Phase8DepartureLedger(natal, arena, mound, time.get());
        try {
            if (packed) {
                if (rows.size() != LIMIT || !(raw.get("archive") instanceof ListTag history) || history.isEmpty()
                        || history.size() > ARCHIVE_LIMIT || history.getElementType() != Tag.TAG_COMPOUND) return Optional.empty();
                for (int i = 0; i < history.size(); i++) {
                    var tag = history.getCompound(i);
                    var certificate = Phase8ArchivedDeparture.read(tag);
                    UUID member = tag.getUUID("member");
                    if (!result.acceptSaved(certificate.unpack(member, natal, mound), now, stillHomeOrRetired))
                        return Optional.empty();
                    result.archive.put(member, certificate);
                }
            }
            for (int i = 0; i < rows.size(); i++) {
                var row = rows.getCompound(i);
                if (row.getAllKeys().stream().anyMatch(k -> !Set.of("progress", "starter", "seal", "diedAt", "withdrawnAt").contains(k))
                        || !row.contains("progress", Tag.TAG_COMPOUND)) return Optional.empty();
                var data = Phase8FlightProgress.read(row.getCompound("progress"), now);
                if (data.isEmpty()) return Optional.empty();
                var flight = data.get();
                var receipt = row.contains("starter") ? StarterReceipt.load(row.get("starter")) : null;
                var seal = row.contains("seal") ? readSeal(row.get("seal"), arena, now) : null;
                if (row.contains("diedAt") && (!row.contains("diedAt", Tag.TAG_LONG)
                        || row.getLong("diedAt") < 0 || row.getLong("diedAt") > now)) return Optional.empty();
                long diedAt = row.contains("diedAt") ? row.getLong("diedAt") : -1;
                if (row.contains("withdrawnAt") && (!row.contains("withdrawnAt", Tag.TAG_LONG)
                        || row.getLong("withdrawnAt") < 0 || row.getLong("withdrawnAt") > now)) return Optional.empty();
                long withdrawnAt = row.contains("withdrawnAt") ? row.getLong("withdrawnAt") : -1;
                var entry = new Entry(flight, receipt, seal, diedAt, withdrawnAt);
                if (!result.acceptSaved(entry, now, stillHomeOrRetired)) return Optional.empty();
                result.departed.put(flight.member(), entry);
            }
        } catch (IllegalArgumentException unsupported) {
            return Optional.empty();
        }
        return Optional.of(result);
    }

    private boolean acceptSaved(Entry entry, long now, Set<UUID> blocked) {
        var p = entry.progress();
        var receipt = entry.starter();
        return belongsToHost(p) && !blocked.contains(p.member()) && !contains(p.member())
                && p.changedAt() <= now && entry.diedAt() <= now && entry.withdrawnAt() <= now
                && p.spell() <= clock.spell()
                && (p.spell() != clock.spell() || clock.firstDeparture() >= 0
                        && p.departedAt() >= clock.firstDeparture()
                        && p.departedAt() - clock.firstDeparture() < Phase8FlightClock.BURST_TICKS)
                && (receipt == null || withinNatalFootprint(mound, receipt.source()) && spentStarters.add(receipt.token()));
    }

    /** Outer bounds for the detached codec. The actual host also checks the planned garden floor. */
    public static boolean withinNatalFootprint(BlockPos mound, BlockPos source) {
        int dz = source.getZ() - mound.getZ(), dy = source.getY() - mound.getY();
        return Math.abs((long) source.getX() - mound.getX()) <= 5 && dz >= -14 && dz <= 0 && dy >= -4 && dy <= -3;
    }

    // Shared historical geometry for authenticated natal ledgers and arena journals. Excludes
    // the shaft, doors and walls even inside the bounding box. Never consult today's tip stock.
    private static final Set<BlockPos> GARDEN_OFFSETS = NestPlan.gardens(
            NestPlan.chambers(BlockPos.ZERO.below(3), Direction.NORTH, 1).getFirst(), Direction.NORTH, NestPlan.MAX_GARDENS)
            .stream().flatMap(bed -> bed.room().stream()).collect(java.util.stream.Collectors.toUnmodifiableSet());

    public static boolean natalGardenCell(BlockPos mound, BlockPos source) {
        return GARDEN_OFFSETS.contains(source.subtract(mound));
    }

    boolean matchesHousehold(long generation) {
        for (var packed : archive.values()) if (!packed.matchesHousehold(mound, generation)) return false;
        for (var row : departed.values()) {
            if (row.progress().generation() > generation || row.starter() != null
                    && !natalGardenCell(mound, row.starter().source())) return false;
        }
        return true;
    }

    private boolean belongsToHost(Phase8FlightProgress progress) {
        return natal.equals(progress.natal()) && mound.equals(progress.course().mound());
    }

    private static CompoundTag saveSeal(SealPointer pointer) {
        var tag = new CompoundTag();
        tag.putUUID("arena", pointer.arena());
        tag.putInt("plot", pointer.plot());
        tag.putUUID("pair", pointer.pair());
        tag.putUUID("daughter", pointer.daughter());
        tag.putLong("at", pointer.at());
        tag.putLong("boundAt", pointer.boundAt());
        return tag;
    }

    private static SealPointer readSeal(Tag raw, UUID arena, long now) {
        if (!(raw instanceof CompoundTag tag) || !tag.getAllKeys().equals(SEAL_KEYS) || !tag.hasUUID("arena")
                || !arena.equals(tag.getUUID("arena")) || !tag.contains("plot", Tag.TAG_INT) || !tag.hasUUID("pair")
                || !tag.hasUUID("daughter") || !tag.contains("at", Tag.TAG_LONG) || !tag.contains("boundAt", Tag.TAG_LONG)
                || tag.getLong("boundAt") > now)
            throw new IllegalArgumentException("Unsupported seal pointer");
        return new SealPointer(arena, tag.getInt("plot"), tag.getUUID("pair"), tag.getUUID("daughter"), tag.getLong("at"), tag.getLong("boundAt"));
    }
}
