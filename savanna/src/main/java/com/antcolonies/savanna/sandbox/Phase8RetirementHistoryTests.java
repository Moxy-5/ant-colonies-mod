package com.antcolonies.savanna.sandbox;

import java.util.ArrayList;
import java.util.Set;
import java.util.UUID;

import com.antcolonies.colony.Colony;
import com.antcolonies.colony.ColonyManager;
import com.antcolonies.colony.LineageBrood.Sex;
import com.antcolonies.colony.RoyalLineage;
import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.colony.Phase8Development;
import com.antcolonies.savanna.entity.TermiteAlateEntity;
import com.antcolonies.savanna.registry.SavannaEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Controlled 8A histories. No allegation that saturation or split saves occur at these rates. */
@GameTestHolder(SavannaMod.MODID)
@PrefixGameTestTemplate(false)
public final class Phase8RetirementHistoryTests {
    private static final String SESSION = "antcolonies_termite_sandbox";
    private Phase8RetirementHistoryTests() {}

    private static TermiteSandboxSession start(GameTestHelper h) {
        var level = h.getLevel();
        var session = TermiteSandboxSession.get(level);
        session.startLineage(level, h.absolutePos(new BlockPos(32, 30, 24)), TermiteSandboxSession.Kind.LINEAGE);
        return session;
    }

    private static CompoundTag development(CompoundTag snapshot) {
        return snapshot.getCompound("foodCycleTrial").getCompound("lineageDevelopment");
    }

    @GameTest(template = "arena", batch = "p8_unread_session", skyAccess = true, timeoutTicks = 1000)
    public static void phase8UnreadSessionPreservesSuccession(GameTestHelper h) {
        var level = h.getLevel();
        var session = start(h);
        var parent = session.lineageColony(level, false);
        session.prepareRetainedPair(level, false);
        var roster = Phase8Development.issuedHomeMembers(level, parent);
        h.assertTrue(roster.size() == 2 && Phase8Development.homeFeedingBodies(level, parent).size() == 2,
                "Controlled pair was not issued");
        session.challengeRoyalLoss(level, false, RoyalLineage.Role.KING);
        session.challengeRoyalLoss(level, false, RoyalLineage.Role.QUEEN);
        var waiting = parent.royalLineage().orElseThrow().attempt();
        h.assertTrue(waiting.status() == RoyalLineage.Status.WAITING, "Need the unresolved attempt");
        var raw = session.save(new CompoundTag(), level.registryAccess()).copy();
        raw.putInt("format", Integer.MAX_VALUE);
        var unknown = TermiteSandboxSession.load(raw.copy(), level.registryAccess());
        level.getDataStorage().set(SESSION, unknown);
        h.runAtTickTime(95, () -> {
            var female = Phase8Development.candidates(level, parent, Sex.FEMALE);
            var male = Phase8Development.candidates(level, parent, Sex.MALE);
            var observed = parent.royalLineage().orElseThrow().attempt();
            boolean live = roster.keySet().stream().allMatch(id -> level.getEntity(id) != null && level.getEntity(id).isAlive());
            boolean intact = raw.equals(unknown.save(new CompoundTag(), level.registryAccess()))
                    && roster.equals(Phase8Development.issuedHomeMembers(level, parent));
            level.getDataStorage().set(SESSION, session);
            SavannaMod.LOGGER.info("[p8-unread] controlled t={} observed={} due={} female={} male={} live={} intact={}",
                    level.getGameTime(), observed.status(), waiting.dueAt(), female, male, live, intact);
            h.assertTrue(level.getGameTime() < waiting.dueAt() && live && intact && waiting.equals(observed)
                    && !female.complete() && !male.complete() && female.candidates().isEmpty() && male.candidates().isEmpty(),
                    "Unrecognized session authorized a founder or destroyed a pending attempt");
            h.assertTrue(Phase8Development.homeFeedingBodies(level, parent).size() == 2, "Restored owner lost an adult");
        });
        h.onEachTick(() -> {
            var pair = parent.royalLineage().orElseThrow();
            if (h.getTick() < 96 || pair.generation() != 2) return;
            h.assertTrue(pair.attempt().status() == RoyalLineage.Status.RESTORED && parent.getQueen(level) != null
                    && parent.getKing(level) != null && roster.keySet().equals(Set.of(pair.queenMember(), pair.kingMember())),
                    "The restored session promoted a different membership");
            SavannaMod.LOGGER.info("[p8-unread] same retained adults restored t={} generation={} female={} male={}",
                    level.getGameTime(), pair.generation(), pair.queenMember(), pair.kingMember());
            h.succeed();
        });
    }

    @GameTest(template = "arena", batch = "p8_retire_pressure", skyAccess = true, timeoutTicks = 300)
    public static void phase8ResetIncludesSixtyFifthDeath(GameTestHelper h) {
        var level = h.getLevel();
        var session = start(h);
        var parent = session.lineageColony(level, false);
        var late = new ArrayList<TermiteAlateEntity>();
        for (int i = 1; i <= 65; ++i) {
            var body = Phase8Development.seedHomeAdultForTests(level, parent, UUID.randomUUID(),
                    i % 2 == 0 ? Sex.MALE : Sex.FEMALE, parent.getCenter().above(5));
            h.assertTrue(body != null && body.isAlive() && Phase8Development.ownsBody(level, body), "Unissued actor " + i);
            var copy = SavannaEntities.TERMITE_ALATE.get().create(level);
            copy.load(body.saveWithoutId(new CompoundTag()));
            late.add(copy);
            h.assertTrue(body.hurt(level.damageSources().genericKill(), Float.MAX_VALUE) && !body.isAlive()
                    && !Phase8Development.issuedHomeMembers(level, parent).containsKey(body.getUUID()), "No death receipt " + i);
            body.discard();
            var data = development(parent.save());
            if (i <= 64) h.assertTrue(data.getInt("format") == 2 && !data.contains("priorRetirements")
                    && data.getList("retired", Tag.TAG_COMPOUND).size() == i, "Changed an unpressured legacy save");
        }
        var afterDeath = parent.save();
        var reread = Colony.load(afterDeath.copy());
        ColonyManager.get(level).replaceForTests(reread);
        var first = late.getFirst();
        h.assertTrue(development(afterDeath).equals(development(reread.save())), "Receipt save/load changed bytes");
        h.assertTrue(Phase8Development.seedHomeAdultForTests(level, reread, first.getUUID(), first.sex(),
                reread.getCenter().above(5)) == null, "The oldest exact identity could be issued again");
        session.validateReset(level, null);
        session.clearForReset(level);
        var reset = TermiteSandboxSession.load(session.save(new CompoundTag(), level.registryAccess()), level.registryAccess());
        var visitor = SavannaEntities.TERMITE_ALATE.get().create(level);
        visitor.bind(UUID.randomUUID(), parent.getId(), Sex.FEMALE);
        var wrong = SavannaEntities.TERMITE_ALATE.get().create(level);
        wrong.bind(first.getUUID(), parent.getId(), Sex.MALE);
        var count = late.stream().filter(reset::rejectsRetiredEntity).count();
        SavannaMod.LOGGER.info("[p8-retirement] controlled registered deaths={} exactFenced={} oldest={} newest={} visitor={} wrongSex={}",
                late.size(), count, reset.rejectsRetiredEntity(first), reset.rejectsRetiredEntity(late.getLast()),
                reset.rejectsRetiredEntity(visitor), reset.rejectsRetiredEntity(wrong));
        h.assertTrue(count == 65 && !reset.rejectsRetiredEntity(visitor) && !reset.rejectsRetiredEntity(wrong),
                "Reset lost an older receipt or fenced an unproved actor");
        h.succeed();
    }

    @GameTest(template = "arena", batch = "p8_retire_full", skyAccess = true, timeoutTicks = 300)
    public static void phase8RetirementLimitIsAtomic(GameTestHelper h) {
        saturation(h, false);
    }

    @GameTest(template = "arena", batch = "p8_retire_flight_full", skyAccess = true, timeoutTicks = 300)
    public static void phase8RetirementWithFlightLedger(GameTestHelper h) {
        saturation(h, true);
    }

    /** Synthetic pressure through slot 2047; only the last registration and death are real here. */
    private static void saturation(GameTestHelper h, boolean flying) {
        var level = h.getLevel();
        var session = TermiteSandboxSession.get(level);
        session.startLineage(level, h.absolutePos(new BlockPos(32, 30, 24)),
                flying ? TermiteSandboxSession.Kind.LINEAGE_FLIGHT : TermiteSandboxSession.Kind.LINEAGE);
        var parent = session.lineageColony(level, false);
        var arena = session.flightArenaFor(level, parent);
        long now = level.getGameTime();
        if (flying) h.assertTrue(Phase8Development.observeFlightClock(level, parent, arena, level.getDayTime(), false),
                "Could not observe the controlled 8B clock");
        var artificial = parent.save();
        var owner = development(artificial);
        h.assertTrue(owner.getInt("format") == (flying ? 3 : 2) && Phase8Development.remainingHomeHistory(level, parent) == 2048,
                "Legacy payload was not intact");
        owner.putLong("clock", now);
        owner.putInt("format", flying ? 5 : 4);
        var packed = new long[4 * (2047 - 64)];
        for (int i = 0; i < packed.length; i += 4) {
            packed[i] = 512;
            packed[i + 1] = i / 4;
            packed[i + 2] = now;
            packed[i + 3] = i == 0 ? 2 : i == 4 ? 1 : 20; // ambiguous older starvation, death, then issued male starvation
        }
        owner.putLongArray("priorRetirements", packed);
        var recent = owner.getList("retired", Tag.TAG_COMPOUND);
        for (int i = 0; i < 64; ++i) {
            var row = new CompoundTag();
            row.putUUID("member", new UUID(513, i));
            row.putLong("at", now);
            row.putString("sex", "FEMALE");
            row.putString("reason", "DEATH");
            recent.add(row);
        }
        var almost = Colony.load(artificial.copy());
        var manager = ColonyManager.get(level);
        manager.replaceForTests(almost);
        var floor = almost.getCenter().above(5);
        var f = UUID.randomUUID();
        var m = UUID.randomUUID();
        var saved = development(almost.save());
        h.assertTrue(saved.equals(owner) && Phase8Development.remainingHomeHistory(level, almost) == 1
                && (flying || session.status(level).contains("HOME history slots left 1"))
                && !Phase8Development.seedHomePairForControlledTrial(level, almost, f, floor, m, floor.east())
                && level.getEntity(f) == null && level.getEntity(m) == null && saved.equals(development(almost.save())),
                "Half a pair or a read changed the last reserved slot");
        var finalBody = Phase8Development.seedHomeAdultForTests(level, almost, f, Sex.FEMALE, floor);
        h.assertTrue(finalBody != null && Phase8Development.ownsBody(level, finalBody)
                && Phase8Development.remainingHomeHistory(level, almost) == 0
                && Phase8Development.seedHomeAdultForTests(level, almost, m, Sex.MALE, floor.east()) == null
                && level.getEntity(m) == null && finalBody.hurt(level.damageSources().genericKill(), Float.MAX_VALUE)
                && !finalBody.isAlive(), "Retirement reservation failed at true saturation");
        finalBody.discard();
        var full = Colony.load(almost.save());
        manager.replaceForTests(full);
        var bodies = Phase8Development.resetHomeMembers(level, full);
        var ambiguous = new UUID(512, 0);
        h.assertTrue(Phase8Development.remainingHomeHistory(level, full) == 0
                && (flying ? Phase8Development.departureCapacity(level, full, arena) == 32
                        : session.status(level).contains("HOME history full"))
                && bodies.size() == 2047 && !bodies.containsKey(ambiguous) && bodies.get(f) == Sex.FEMALE
                && bodies.get(new UUID(512, 2)) == Sex.MALE && bodies.get(new UUID(512, 1)) == Sex.FEMALE
                && Phase8Development.seedHomeAdultForTests(level, full, m, Sex.MALE, floor) == null,
                "Refusal or a last retirement lost an exact prior issuance or certified an ambiguous row");
        var unknown = stale(level, full, ambiguous, Sex.FEMALE, floor);
        var proven = stale(level, full, new UUID(512, 1), Sex.FEMALE, floor.east());
        Phase8Development.retireUnownedBody(level, unknown);
        Phase8Development.retireUnownedBody(level, proven);
        h.assertTrue(unknown.isAlive() && !Phase8Development.ownsBody(level, unknown) && proven.isRemoved(),
                "Ambiguous or confirmed body received the wrong late-join disposition");
        var world = manager.save(new CompoundTag(), level.registryAccess());
        for (String attack : java.util.List.of("truncated", "wrong-code", "future", "duplicate", "mixed", "oversize",
                "format", "legacy", "missing", "clock", "typed", "owner")) reject(h, world.copy(), full.getId(), attack);
        SavannaMod.LOGGER.info("[p8-retirement] synthetic prior=2047 flight={} lastRegisteredAndKilled={} exactRoster={} "
                + "ambiguousHeld={} lateExactRemoved={} malformedQuarantined=12 slots=0", flying, f, bodies.size(),
                unknown.isAlive(), proven.isRemoved());
        h.succeed();
    }

    private static TermiteAlateEntity stale(ServerLevel level, Colony parent, UUID member, Sex sex, BlockPos where) {
        var body = SavannaEntities.TERMITE_ALATE.get().create(level);
        body.bind(member, parent.getId(), sex);
        body.moveTo(where.getX() + .5, where.getY(), where.getZ() + .5);
        if (!level.addFreshEntity(body)) throw new IllegalStateException("No controlled stale actor");
        return body;
    }

    private static void reject(GameTestHelper h, CompoundTag world, UUID owner, String attack) {
        var level = h.getLevel();
        var host = (CompoundTag) world.getList("colonies", Tag.TAG_COMPOUND).stream()
                .filter(t -> ((CompoundTag)t).getUUID("id").equals(owner)).findFirst().orElseThrow();
        var data = development(host);
        var words = data.getLongArray("priorRetirements");
        switch (attack) {
            case "truncated" -> data.putLongArray("priorRetirements", new long[]{1, 2, 3});
            case "wrong-code" -> words[3] = 0x100000001L;
            case "future" -> words[2] = data.getLong("clock") + 1;
            case "duplicate" -> words[1] = words[5];
            case "mixed" -> {
                var id = data.getList("retired", Tag.TAG_COMPOUND).getCompound(0).getUUID("member");
                words[0] = id.getMostSignificantBits();
                words[1] = id.getLeastSignificantBits();
            }
            case "oversize" -> data.putLongArray("priorRetirements", java.util.Arrays.copyOf(words, words.length + 4));
            case "format" -> data.putInt("format", Integer.MAX_VALUE);
            case "legacy" -> data.putInt("format", data.contains("departures") ? 3 : 2);
            case "missing" -> data.remove("priorRetirements");
            case "clock" -> words[2] = -1;
            case "typed" -> data.putIntArray("priorRetirements", new int[]{1, 2, 3, 4});
            case "owner" -> data.putUUID("owner", UUID.randomUUID());
            default -> throw new IllegalArgumentException(attack);
        }
        var held = ColonyManager.loadForTests(world.copy(), level.getGameTime());
        h.assertTrue(held.getColony(owner) == null && held.inactiveVersion(owner)
                && held.save(new CompoundTag(), level.registryAccess()).getList("colonies", Tag.TAG_COMPOUND).contains(host),
                "Activated or rewrote a contradictory retirement: " + attack);
    }
}
