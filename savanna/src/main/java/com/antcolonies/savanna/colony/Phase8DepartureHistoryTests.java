package com.antcolonies.savanna.colony;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import com.antcolonies.colony.LineageBrood.Sex;
import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.colony.Phase8DepartureAuthority.DepartureKey;
import com.antcolonies.savanna.colony.Phase8DepartureAuthority.Member;
import com.antcolonies.savanna.colony.Phase8DepartureAuthority.StarterReceipt;
import com.antcolonies.savanna.colony.Phase8DepartureLedger.Entry;
import com.antcolonies.savanna.colony.Phase8DepartureLedger.SealPointer;
import com.antcolonies.savanna.colony.Phase8FlightClock.LaunchGates;
import com.antcolonies.savanna.colony.Phase8FlightProgress.Course;
import com.antcolonies.savanna.colony.Phase8FlightProgress.Stage;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Detached pressure test. The clock, exits, deaths, withdrawals and seal links are synthetic. */
@GameTestHolder(SavannaMod.MODID)
@PrefixGameTestTemplate(false)
public final class Phase8DepartureHistoryTests {
    private Phase8DepartureHistoryTests() {}
    private static final LaunchGates READY = new LaunchGates(true, true, true, false);
    private static final LaunchGates BLOCKED = new LaunchGates(true, true, true, true);
    private static final UUID OWNER = new UUID(0x11228877, 1);
    private static final BlockPos CENTER = new BlockPos(20, 5, -30);
    private enum History { DEAD, WITHDRAWN, MIXED, FULL }

    public static UUID member(int n) { return new UUID(2, n); }

    private static void require(boolean ok, String reason) {
        if (!ok) throw new IllegalStateException(reason);
    }

    private static boolean launch(Phase8DepartureLedger ledger, UUID owner, BlockPos mound, BlockPos source, int n,
                                  long now, LaunchGates gates) {
        var sex = n % 2 == 0 ? Sex.MALE : Sex.FEMALE;
        var id = new Member(owner, member(n), sex);
        var receipt = sex == Sex.MALE ? new StarterReceipt(Phase8DepartureAuthority.starterToken(id),
                new DepartureKey(id, 1, now), source, now - 15) : null;
        var course = new Course(mound, mound.east(8), mound.east(22), mound.getY() + 16);
        var flight = Phase8FlightProgress.departure(id.id(), owner, sex, 1, ledger.clockView(now, gates).spell(),
                now, course, receipt == null ? null : receipt.token());
        return ledger.commitDeparture(flight, receipt, now, gates);
    }

    private static void dispose(Phase8DepartureLedger ledger, int n, long at, History mode) {
        var id = member(n);
        var p = ledger.entry(id).orElseThrow().progress();
        for (var step : new Stage[]{Stage.CRUISE, Stage.DESCEND, Stage.GROUNDED}) {
            var next = p.advance(step, p.changedAt() + 1).orElseThrow();
            require(ledger.compareAndAdvance(p, next, next.changedAt()), "Stage advance refused");
            p = next;
        }
        if (mode == History.FULL || mode == History.MIXED && (n <= 2 || n == 31)) return;
        if (mode == History.DEAD || mode == History.MIXED && n % 2 == 0 && n != 32) {
            require(ledger.recordObservedDeath(id, at + 4), "Death refused");
        } else {
            var failed = p.failGrounded(at + 4).orElseThrow();
            require(ledger.compareAndAdvance(p, failed, at + 4), "Failed landing refused");
            if (mode == History.MIXED && n == 32) return; // unresolved failed body, not a withdrawal
            require(ledger.withdrawObservedAlive(ledger.entry(id).orElseThrow(), at + 5)
                    && !ledger.recordObservedDeath(id, at + 6), "Withdrawal lost or changed to death");
        }
    }

    @GameTest(template = "arena", batch = "p8_history_pressure", timeoutTicks = 300)
    public static void phase8TerminalDeparturePressure(GameTestHelper h) {
        int failures = 0;
        for (var mode : History.values()) if (!exercise(mode)) failures++;
        h.assertTrue(failures == 0, "Another eligible spell refused after 32 resolved departures: variants=" + failures);
        h.succeed();
    }

    private static boolean exercise(History mode) {
        var ledger = new Phase8DepartureLedger(OWNER, OWNER, CENTER);
        var floor = CENTER.offset(0, -3, -9);
        var seal = new SealPointer(OWNER, 1, member(5000), new UUID(3, 1), 36520, 36525);
        var expected = new LinkedHashMap<UUID, Entry>();
        long prior = -1;
        for (int i = 1; i <= 35; i++) {
            long at = 36000L + ((i - 1) / 8) * 48000L + (i - 1) % 8 * 65L;
            for (long t = prior + 1; t <= at; t++) ledger.observe(t, t, t % 48000 >= 24000 && t % 48000 < 25200);
            var before = ledger.save();
            var view = ledger.clockView(at, READY);
            if (i == 33 && mode == History.DEAD) {
                var held = ledger.clockView(at, READY, row -> false);
                require(ledger.remaining(row -> false) == 0 && !held.preparationOpen() && !held.mayDepart()
                        && held.spell() == view.spell() && held.windows() == view.windows()
                        && before.equals(ledger.save()), "Competing seal evidence did not veto or mutated a status read");
            }
            if (i >= 33) {
                require(!launch(ledger, OWNER, CENTER, floor, 2, at, READY)
                        && !launch(ledger, OWNER, CENTER, floor, 3, at, READY)
                        && !launch(ledger, OWNER, CENTER, floor, i, at, BLOCKED)
                        && before.equals(ledger.save()), "Replay or alarm spent capacity or changed the clock");
            }
            boolean admitted = launch(ledger, OWNER, CENTER, floor, i, at, READY);
            if (i >= 31) SavannaMod.LOGGER.info(
                    "[p8-history] synthetic={} n={} t={} spell={} mayDepart={} accepted={} total={} active={} unchanged={}",
                    mode, i, at, view.spell(), view.mayDepart(), admitted, ledger.size(), ledger.activeEntries().size(), before.equals(ledger.save()));
            if (mode == History.FULL && i == 33) {
                require(!admitted && !view.mayDepart() && !view.preparationOpen() && ledger.remaining(row -> true) == 0
                        && ledger.activeEntries().size() == 32 && before.equals(ledger.save())
                        && ledger.clockView(at, READY).firstDeparture() == -1, "Unresolved owners were sacrificed");
                return true;
            }
            if (i == 33 && !admitted && view.mayDepart() && before.equals(ledger.save())) return false;
            require(view.mayDepart() && admitted && !launch(ledger, OWNER, CENTER, floor, i, at, READY), "Bad admission " + i);
            for (long t = at + 1; t <= at + 55; t++) ledger.observe(t, t, false);
            dispose(ledger, i, at, mode);
            prior = at + 55;
            expected.put(member(i), ledger.entry(member(i)).orElseThrow());
            if (mode == History.MIXED && i == 8) {
                for (long t = prior + 1; t <= 36525; t++) ledger.observe(t, t, false);
                prior = 36525;
                require(Phase8DepartureLedger.acknowledgeVerifiedPair(ledger, member(1), ledger, member(2), seal, prior),
                        "Pair acknowledgment failed");
                for (int j = 1; j <= 2; j++) expected.put(member(j), ledger.entry(member(j)).orElseThrow());
            }
            var saved = ledger.save();
            ledger = Phase8DepartureLedger.read(saved, OWNER, OWNER, CENTER, prior, Set.of()).orElseThrow();
            require(saved.equals(ledger.save()) && ledger.size() == i && ledger.issuedMembers().size() == i, "Non-idempotent read");
            for (Map.Entry<UUID, Entry> e : expected.entrySet())
                require(ledger.entry(e.getKey()).orElseThrow().equals(e.getValue()), "Lost or edited exact historical evidence");
            require(Phase8DepartureLedger.read(saved, OWNER, OWNER, CENTER, prior, Set.of(member(1))).isEmpty(),
                    "Old identity was simultaneously admitted HOME");
            var unknown = saved.copy();
            unknown.putInt("format", Integer.MAX_VALUE);
            require(Phase8DepartureLedger.read(unknown, OWNER, OWNER, CENTER, prior, Set.of()).isEmpty(), "Unknown version active");
            if (i <= 32) require(saved.getInt("format") == 1 && saved.getList("departed", Tag.TAG_COMPOUND).size() == i,
                    "Old-format ledger was migrated without pressure");
            else require(saved.getInt("format") == 2 && saved.getList("departed", Tag.TAG_COMPOUND).size() == 32
                            && history(saved).size() == i - 32, "Archive did not preserve the working bound");
            if (i == 33) {
                var old = history(saved).getCompound(0);
                var id = old.getUUID("member");
                var original = before.getList("departed", Tag.TAG_COMPOUND).stream().map(CompoundTag.class::cast)
                        .filter(row -> row.getCompound("progress").getUUID("member").equals(id)).findFirst().orElseThrow();
                require(old.sizeInBytes() < original.sizeInBytes() / 2, "Archived row was not compacted");
                require(Phase8DepartureLedger.read(saved, OWNER, OWNER, CENTER, prior, Set.of(id)).isEmpty(),
                        "An archived member became a new HOME authority");
                var oldProof = ledger.entry(id).orElseThrow();
                require(!ledger.recordObservedDeath(id, prior + 1) && !ledger.withdrawObservedAlive(oldProof, prior + 1)
                        && !ledger.acknowledgeVerifiedSeal(id, seal, prior) && saved.equals(ledger.save()),
                        "Archive supported a second disposition or a new seal");
                SavannaMod.LOGGER.info("[p8-history] synthetic={} firstPacked={} previousNbtEstimate={} packedNbtEstimate={} remaining={}",
                        mode, id, original.sizeInBytes(), old.sizeInBytes(), ledger.remaining(row -> true));
            }
        }
        if (mode == History.MIXED) require(ledger.activeEntries().size() == 1 && ledger.activeEntries().getFirst().progress().member().equals(member(31))
                && ledger.hasAwaitingFailedLanding() && ledger.entry(member(32)).orElseThrow().awaitingFailedLanding()
                && Phase8DepartureLedger.acknowledgeVerifiedPair(ledger, member(1), ledger, member(2), seal, prior),
                "Sealed, active or unresolved evidence changed disposition");
        else require(ledger.activeEntries().isEmpty() && !ledger.hasAwaitingFailedLanding(), "Terminal row reactivated");
        if (mode == History.DEAD) challengeArchive(ledger, prior);
        return true;
    }

    private static net.minecraft.nbt.ListTag history(CompoundTag data) {
        return data.getList("archive", Tag.TAG_COMPOUND);
    }

    private static void reject(CompoundTag raw, long now) {
        var copy = raw.copy();
        require(Phase8DepartureLedger.read(raw, OWNER, OWNER, CENTER, now, Set.of()).isEmpty() && copy.equals(raw),
                "Malformed history activated or changed");
    }

    private static void challengeArchive(Phase8DepartureLedger ledger, long now) {
        var bad = ledger.save();
        history(bad).add(history(bad).getCompound(0).copy());
        reject(bad, now);
        bad = ledger.save();
        var id = bad.getList("departed", Tag.TAG_COMPOUND).getCompound(2).getCompound("progress").getUUID("member");
        history(bad).getCompound(0).putUUID("member", id); // cross-index duplicate
        reject(bad, now);
        bad = ledger.save();
        bad.putInt("format", 1);
        reject(bad, now);
        bad = ledger.save();
        bad.remove("archive");
        reject(bad, now);
        bad = ledger.save();
        history(bad).getCompound(0).putLongArray("words", new long[]{1, 2});
        reject(bad, now);
        bad = ledger.save();
        history(bad).getCompound(0).getLongArray("words")[8] = now + 1;
        reject(bad, now);
        bad = ledger.save();
        history(bad).getCompound(0).getLongArray("words")[8] = -1;
        reject(bad, now);
        bad = ledger.save();
        history(bad).getCompound(1).getLongArray("words")[10] ^= 1; // changed male token
        reject(bad, now);
        bad = ledger.save();
        history(bad).getCompound(1).getLongArray("words")[12] = CENTER.east(1000).asLong();
        reject(bad, now);
        var full = ledger.save();
        var rows = history(full);
        while (rows.size() < Phase8DepartureLedger.ARCHIVE_LIMIT) {
            var another = rows.getCompound(0).copy();
            another.putUUID("member", new UUID(3, rows.size()));
            rows.add(another);
        }
        var capped = Phase8DepartureLedger.read(full, OWNER, OWNER, CENTER, now, Set.of()).orElseThrow();
        capped.observe(++now, now, false);
        var before = capped.save();
        var clock = capped.clockView(now, READY);
        require(!clock.preparationOpen() && !clock.mayDepart() && capped.remaining(row -> true) == 0
                && !launch(capped, OWNER, CENTER, CENTER.offset(0, -3, -9), 37, now, READY)
                && before.equals(capped.save()), "Full terminal storage lost history or spent a launch");
        rows.add(rows.getCompound(0).copy());
        reject(full, now);
        SavannaMod.LOGGER.info("[p8-history] synthetic saturation={} room=0 time={} atomicRefusal=true", capped.size(), now);
    }

    /**
     * Test only. Replay a synthetic pressure schedule under the arena's own private sky.
     * No worker, alate flight, meal, death or successful landing is inferred from this.
     * Continuations read the actual ledger from the re-opened owner, never the trace.
     */
    public static CompoundTag pressureSchedule(CompoundTag raw, UUID natal, UUID arena, BlockPos center,
            BlockPos source, int target, long now, long start, java.util.function.LongUnaryOperator sky,
            java.util.function.LongPredicate rain) {
        boolean first = target == 31;
        var ledger = first ? new Phase8DepartureLedger(natal, arena, center)
                : Phase8DepartureLedger.read(raw, natal, arena, center, now, Set.of()).orElseThrow();
        require(ledger.size() == (first ? 0 : target - 1), "Wrong prior ledger length");
        long prior = first ? start : raw.getCompound("clock").getLong("last");
        for (int i = first ? 1 : target; i <= target; ++i) {
            long at = first ? start + 25201 + 7L * (i - 1) : now + 1;
            for (long t = prior + 1; t <= at; ++t) ledger.observe(t, sky.applyAsLong(t), rain.test(t));
            if (!first) {
                var before = ledger.save();
                require(!launch(ledger, natal, center, source, 1, at, READY)
                        && !launch(ledger, natal, center, source, 2, at, READY)
                        && before.equals(ledger.save()), "Earlier member or male starter replayed");
            }
            require(launch(ledger, natal, center, source, i, at, READY),
                    "Synthetic departure refused at " + i + ": " + ledger.clockView(at, READY));
            dispose(ledger, i, at, i % 2 == 1 ? History.DEAD : History.WITHDRAWN);
            prior = at;
        }
        for (long t = prior + 1; t <= now + 8; ++t) ledger.observe(t, sky.applyAsLong(t), rain.test(t));
        return ledger.save();
    }
}
