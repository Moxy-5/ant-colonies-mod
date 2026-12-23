package com.antcolonies.savanna.sandbox;

import java.util.List;
import java.util.Set;
import java.util.UUID;

import com.antcolonies.colony.Colony;
import com.antcolonies.colony.LineageBrood.Sex;
import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.colony.Phase8DepartureAuthority;
import com.antcolonies.savanna.colony.Phase8Tandem;
import com.antcolonies.savanna.colony.SavannaParts;
import com.antcolonies.savanna.colony.Phase8FlankTrial.Side;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Explicit live-arena admission and reset isolation; not evidence of a launch or a daughter. */
@GameTestHolder(SavannaMod.MODID)
@PrefixGameTestTemplate(false)
public final class Phase8LiveArenaTests {
    @GameTest(template = "arena", batch = "p8_live_arena_gate", skyAccess = true, timeoutTicks = 300)
    public static void phase8LiveArenaUsesPrivateScopeAndWeather(GameTestHelper h) {
        var level = h.getLevel();
        var origin = h.absolutePos(new BlockPos(32, 30, 24));
        var session = TermiteSandboxSession.get(level);
        long actualDay = level.getDayTime();
        boolean actualRain = level.isRaining();
        session.startLineage(level, origin, TermiteSandboxSession.Kind.LINEAGE);
        var earlier = session.lineageColony(level, false);
        h.assertTrue(earlier != null && session.flightArenaFor(level, earlier) == null
                && session.activeFlight() == null
                && earlier.part(SavannaParts.FUNGUS_GARDEN).orElseThrow().privateForagingSky(level) == null,
                "8A became an enabled flight arena or received a new feeding schedule");
        session.clearForReset(level);

        var scene = session.startLineage(level, origin, TermiteSandboxSession.Kind.LINEAGE_FLIGHT_PAIR);
        var flight = session.activeFlight();
        var left = session.lineageColony(level, false);
        var right = session.lineageColony(level, true);
        h.assertTrue(flight != null && left != null && right != null && left != right
                && scene.colonyId().equals(session.flightArenaFor(level, left))
                && scene.colonyId().equals(session.flightArenaFor(level, right))
                && session.flightArenaFor(level, earlier) == null,
                "Exact two-parent opt-in arena did not establish independent owner records");
        h.assertTrue(session.flightBoundsFor(scene.colonyId()).test(new AABB(origin))
                && !session.flightBoundsFor(earlier.getId()).test(new AABB(origin)),
                "The flight footprint was granted to an earlier arena or refused for this one");
        for (var parent : flight.parents(level)) for (var side : Side.values())
            h.assertTrue(flight.ownsFlank(level, parent, side) && !flight.outletOpen(level, parent, side),
                    "Authored flank did not begin as a recognized closed native checkpoint");
        var weather = flight.weather(level, left);
        var leftSky = left.part(SavannaParts.FUNGUS_GARDEN).orElseThrow().privateForagingSky(level);
        var rightSky = right.part(SavannaParts.FUNGUS_GARDEN).orElseThrow().privateForagingSky(level);
        var detachedSameId = Colony.load(left.save());
        var impostorGarden = detachedSameId.part(SavannaParts.FUNGUS_GARDEN).orElseThrow();
        h.assertTrue(leftSky != null && leftSky.equals(rightSky) && leftSky.dayTime() == weather.skyTime()
                && leftSky.raining() == weather.raining() && impostorGarden.privateForagingSky(level) == null,
                "The exact original 8B parents did not share private sky from creation, or a detached same-ID copy did");
        boolean expected = left.profile().food().foragesNow(
                Colony.isSunUp(level, leftSky.dayTime()) || Colony.isBeforeDawn(leftSky.dayTime()), leftSky.raining());
        h.assertTrue(left.isForagingTime(level) == expected && right.isForagingTime(level) == expected
                && !session.controlledFlightPrepared(level, left), "Native foraging ignored the private sky or used prepared readiness");
        session.prepareFlightWeather(level);
        h.assertTrue(session.controlledFlightPrepared(level, left) && session.controlledFlightPrepared(level, right)
                && !session.controlledFlightPrepared(level, earlier) && flight.weather(level, left).skyTime() >= actualDay
                && !flight.weather(level, left).raining() && actualDay == level.getDayTime() && actualRain == level.isRaining(),
                "Private clock went backwards/escaped the exact scene or mutated the world's weather");
        var snapshot = session.save(new CompoundTag(), level.registryAccess());
        var read = TermiteSandboxSession.load(snapshot, level.registryAccess());
        h.assertTrue(snapshot.equals(read.save(new CompoundTag(), level.registryAccess())) && read.scene().equals(scene)
                && read.controlledFlightPrepared(level, left), "The exact flight scene did not round-trip");
        checkPairChronology(h, session, snapshot, scene, right.getId());
        var unknown = snapshot.copy();
        unknown.getCompound("flight").putString("future", "unread state");
        var held = TermiteSandboxSession.load(unknown, level.registryAccess());
        h.assertTrue(held.flightArenaFor(level, left) == null && held.scene() == null
                && unknown.equals(held.save(new CompoundTag(), level.registryAccess())), "A future flight record was not preserved inert");
        session.clearForReset(level);
        h.assertTrue(session.scene() == null && session.activeFlight() == null && session.isRetired(left.getId())
                && session.isRetired(right.getId()) && actualDay == level.getDayTime(), "Pristine 8B reset leaked an owner or changed the global clock");
        SavannaMod.LOGGER.info("[p8-live-gate] exact 8A exclusion, native closed flanks, private sky and rain, two-parent save/read and pristine reset");
        h.succeed();
    }

    private static void checkPairChronology(GameTestHelper h, TermiteSandboxSession session, CompoundTag snapshot,
            TermiteSandboxSession.Scene scene, UUID secondParent) {
        // Deliberately staged NBT, never installed in the real dimension or counted as a live pair.
        var arena = scene.colonyId();
        var daughter = session.nextId();
        var origin = scene.origin();
        var registries = h.getLevel().registryAccess();
        var female = new Phase8Tandem.Member(UUID.randomUUID(), arena, Sex.FEMALE);
        var male = new Phase8Tandem.Member(UUID.randomUUID(), arena, Sex.MALE);
        var pair = UUID.randomUUID();
        var layout = new Phase8Settlement(arena, origin, Set.of(arena, secondParent));
        var save = snapshot.copy();
        var flight = save.getCompound("flight");
        flight.putLong("beganAt", 0);
        flight.putLong("controlledAt", -1);
        flight.putLong("clock", 26);
        var plots = layout.save();
        var row = new CompoundTag();
        row.putUUID("pair", pair);
        row.put("female", founder(female));
        row.put("male", founder(male));
        var starter = founder(male);
        starter.putUUID("token", Phase8DepartureAuthority.starterToken(
                new Phase8DepartureAuthority.Member(arena, male.id(), Sex.MALE)));
        // The former chronology fixture put starter evidence in the vertical shaft. A valid
        // positive must name a real natal bed; preserve that exact old coordinate as a veto.
        var natalBed = session.lineageColony(h.getLevel(), false).nest().getGardenCells(h.getLevel()).getFirst();
        starter.putLong("source", natalBed.asLong());
        starter.putLong("generation", 1);
        starter.putLong("tick", 5);
        starter.putLong("observedAt", 4);
        row.put("starter", starter);
        row.putLong("pairedAt", 6);
        row.putUUID("daughter", daughter);
        row.putInt("plot", 0);
        row.putString("state", "DIGGING");
        row.putLong("started", 10);
        row.putLong("last", 10);
        row.putLong("mask", 0);
        row.putInt("f", 0);
        row.putInt("m", 0);
        row.putLong("sealed", -1);
        plots.getList("rows", 10).add(row);
        plots.putLong("clock", 10);
        flight.put("plots", plots);
        var contact = new Phase8Tandem.Pair(pair, female, male, 6, 26, -1, origin).save();
        flight.getList("pairs", 10).add(contact);

        var exact = TermiteSandboxSession.load(save, registries);
        h.assertTrue(exact.activeFlight() != null && save.equals(exact.save(new CompoundTag(), registries)),
                "A valid chronological pair and reservation did not round-trip");
        var shaft = save.copy();
        var oldSource = Phase8Arena.parent(origin, false).below(3);
        shaft.getCompound("flight").getCompound("plots").getList("rows", 10).getCompound(0)
                .getCompound("starter").putLong("source", oldSource.asLong());
        var invalid = TermiteSandboxSession.load(shaft, registries);
        SavannaMod.LOGGER.info("[p8-live-gate] real bed={} active=true; shaft={} active={} preserved={}",
                natalBed, oldSource, invalid.activeFlight() != null, shaft.equals(invalid.save(new CompoundTag(), registries)));
        h.assertTrue(!natalBed.equals(oldSource) && invalid.scene() == null
                && shaft.equals(invalid.save(new CompoundTag(), registries)), "Shaft used as starter evidence or raw input lost");
        for (long differentClock : List.of(4L, 8L, 14L)) {
            var wrong = save.copy();
            wrong.getCompound("flight").getList("pairs", 10).getCompound(0).putLong("pairedAt", differentClock);
            var held = TermiteSandboxSession.load(wrong, registries);
            h.assertTrue(held.scene() == null && wrong.equals(held.save(new CompoundTag(), registries)),
                    "Contradictory reciprocal contact clock " + differentClock + " did not preserve raw scene inert");
        }

        // Structural torn-save fixture only: a canonical preexisting acknowledgment can outlive its C3 row.
        row.putLong("mask", layout.geometry(0).fullMask());
        row.putInt("f", 1);
        row.putInt("m", layout.geometry(0).digCells().size() - 1);
        long sealed = 10 + 8L * (layout.geometry(0).digCells().size() + 1);
        row.putString("state", "BOUND");
        row.putLong("last", sealed);
        row.putLong("sealed", sealed);
        plots.putLong("clock", sealed);
        flight.putLong("clock", sealed);
        flight.put("pairs", new ListTag());
        var loaded = TermiteSandboxSession.load(save, registries).activeFlight();
        h.assertTrue(loaded != null && loaded.settlementOwnsMember(male) && loaded.settlementOwnsMember(female),
                "Durable terminal receipt allowed the settled originals back into the loose pool");

        var impossibleReplay = new Phase8Tandem.Pair(UUID.randomUUID(), female, male, 26, 26, -1, origin);
        h.assertTrue(!loaded.writePair(null, impossibleReplay), "Settled originals were admitted as a new loose pair");
        flight.getList("pairs", 10).add(impossibleReplay.save());
        var held = TermiteSandboxSession.load(save, registries);
        h.assertTrue(held.scene() == null && save.equals(held.save(new CompoundTag(), registries)),
                "Contradictory loose pair reused settled members after a torn save");
    }

    private static CompoundTag founder(Phase8Tandem.Member member) {
        var result = new CompoundTag();
        result.putUUID("natal", member.natal());
        result.putUUID("member", member.id());
        return result;
    }
}
