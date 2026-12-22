package com.antcolonies.savanna.sandbox;

import java.util.UUID;
import java.util.function.Predicate;

import com.antcolonies.colony.LandReady;
import com.antcolonies.colony.LineageBrood.Sex;
import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.colony.Phase8Development;
import com.antcolonies.savanna.colony.Phase8FlankTrial;
import com.antcolonies.savanna.colony.Phase8FlightClock;
import com.antcolonies.savanna.colony.Phase8FlightMotion;
import com.antcolonies.savanna.entity.TermiteAlateEntity;
import com.antcolonies.savanna.registry.SavannaEntities;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** F03: historical seed inputs in a fresh arena. No HOME registration, departure or mating is staged here. */
@GameTestHolder(SavannaMod.MODID)
@PrefixGameTestTemplate(false)
public final class Phase8CourseRepairTests {
    private static final String REPEAT3 = "abcf7ca2-c8f1-42b5-b040-39c6cc2b8858";
    private static final String NATAL = "8bb5ac2c-4c76-81a3-bae7-809b514911f1";
    private static final long SPELL = 25_236;

    @GameTest(template = "arena", batch = "p8_course_replay", timeoutTicks = 180, skyAccess = true)
    public static void phase8RepeatThreeBoundedCourse(GameTestHelper h) {
        var level = h.getLevel();
        var session = TermiteSandboxSession.get(level);
        var origin = h.absolutePos(new BlockPos(32, 30, 24));
        var scene = session.startLineage(level, origin, TermiteSandboxSession.Kind.LINEAGE_FLIGHT);
        var host = session.activeFlight();
        var parent = host.parents(level).getFirst();
        var mound = parent.getCenter();
        var allowed = host.bounds();
        h.assertTrue(mound.equals(origin.offset(-20, 0, -4)) && scene.min().equals(origin.offset(-42, -8, -19))
                && scene.max().equals(origin.offset(42, 18, 24)), "Not the historical arena geometry");
        for (var side : Phase8FlankTrial.Side.values())
            h.assertTrue(host.writeOutlet(level, parent, side, true), "Staging a real opening failed");
        var west = mound.west(8);
        var east = mound.east(8);
        var actor = fixture(h, west, REPEAT3, NATAL);
        var otherSide = fixture(h, east, REPEAT3, NATAL);
        h.assertTrue(Phase8FlightMotion.emergence(level, actor, west, allowed) == Phase8FlightMotion.Clearance.CLEAR,
                "Repeat3 west did not have physical clearance");
        var first = Phase8FlightMotion.plan(level, actor, mound, west, SPELL, allowed);
        var alternate = Phase8FlightMotion.plan(level, otherSide, mound, east, SPELL, allowed).orElseThrow();
        SavannaMod.LOGGER.info("[p8-course-replay] staged ID={} natal={} spell={} west={} counterfactualEast={} origin={}",
                actor.getUUID(), actor.natal(), SPELL, first, alternate.landing().subtract(origin), origin);
        h.assertTrue(first.isPresent() && first.get().landing().getX() < mound.getX()
                && allowed.test(new AABB(first.get().landing())) && first.get().landing().getY() == mound.getY()
                && alternate.landing().equals(origin.offset(12, 0, 8)), "Clear repeat3 course or east control failed");
        // The same spell, not a fresh random seed, is supplied on both opportunities. This is a planner replay;
        // it does not claim a second departure after spending the first window.
        var clock = new Phase8FlightClock();
        var gates = new Phase8FlightClock.LaunchGates(true, true, true, false);
        for (int dt = -25_200; dt <= Phase8FlightClock.DAY_TICKS; dt++) {
            clock.observe(SPELL + dt, 36_000L + dt, dt >= -1_200 && dt < 0);
            if (dt != 0 && dt != Phase8FlightClock.DAY_TICKS) continue;
            h.assertTrue(clock.permitsDeparture(SPELL + dt, gates) && clock.spell() == SPELL
                    && Phase8FlightMotion.plan(level, actor, mound, west, clock.spell(), allowed).equals(first),
                    "Changed course seed at unchanged unspent dusk");
            SavannaMod.LOGGER.info("[p8-course-replay] clockOnlyDusk={} spell={} eligible=true spent=false",
                    clock.windowsUsed(), clock.spell());
        }
        for (int attempt = 0; attempt < 10; attempt++) {
            h.assertTrue(Phase8FlightMotion.plan(level, actor, mound, west, SPELL, allowed).equals(first),
                    "Identical live terrain and seed produced a different commitment course");
        }
        var fresh = fixture(h, west, "5e151c55-a44b-439d-aade-b5f362132e0a", "d6fe493a-3e22-874e-b4c9-2ba16feb0704");
        var prior = fixture(h, west, "774f6a06-549a-43e9-a5c5-093faf0b9e7d", "8298ec3c-735e-8285-9ddd-610437ab914b");
        h.assertTrue(Phase8FlightMotion.plan(level, fresh, mound, west, 25_256, allowed).orElseThrow().landing()
                .equals(origin.offset(-23, 0, 16)) && Phase8FlightMotion.plan(level, prior, mound, west, 25_243, allowed)
                .orElseThrow().landing().equals(origin.offset(-36, 0, 10)), "Positive historical west landing changed");
        var at = first.orElseThrow().landing();
        var feet = actor.position();
        level.setBlockAndUpdate(at, Blocks.WATER.defaultBlockState());
        var dry = Phase8FlightMotion.plan(level, actor, mound, west, SPELL, allowed).orElseThrow();
        h.assertTrue(!dry.landing().equals(at) && level.getFluidState(dry.landing()).isEmpty(),
                "Wet first choice did not defer to loaded dry ground");
        level.setBlockAndUpdate(at, Blocks.AIR.defaultBlockState());
        level.setBlockAndUpdate(at.above(7), Blocks.STONE.defaultBlockState());
        h.assertTrue(!Phase8FlightMotion.plan(level, actor, mound, west, SPELL, allowed).orElseThrow().landing().equals(at),
                "Accepted an obstructed descent");
        level.setBlockAndUpdate(at.above(7), Blocks.AIR.defaultBlockState());
        if (!new net.minecraft.world.level.ChunkPos(at).equals(new net.minecraft.world.level.ChunkPos(west))) {
            LandReady.pretendNotReadyForTests(at, 0, true);
            try {
                var stagedUnknown = Phase8FlightMotion.plan(level, actor, mound, west, SPELL, allowed);
                h.assertTrue(stagedUnknown.isEmpty() || !stagedUnknown.get().landing().equals(at),
                        "A simulated unready column was accepted");
                SavannaMod.LOGGER.info("[p8-course-replay] simulated-missing={} alternative={}", at, stagedUnknown);
            } finally {
                LandReady.pretendNotReadyForTests(at, 0, false);
            }
        }
        Predicate<AABB> tiny = box -> allowed.test(box) && box.minX >= mound.getX() - 10 && box.maxX <= mound.getX() + 10
                && box.minZ >= mound.getZ() - 2 && box.maxZ <= mound.getZ() + 2;
        h.assertTrue(Phase8FlightMotion.plan(level, actor, mound, west, SPELL, tiny).isEmpty(),
                "Planner escaped a scope with no valid landing");
        level.setBlockAndUpdate(west.above(4), Blocks.STONE.defaultBlockState());
        h.assertTrue(Phase8FlightMotion.plan(level, actor, mound, west, SPELL, allowed).isEmpty(),
                "Planner overlooked a blocked ascent");
        level.setBlockAndUpdate(west.above(4), Blocks.WATER.defaultBlockState());
        h.assertTrue(Phase8FlightMotion.plan(level, actor, mound, west, SPELL, allowed).isEmpty(),
                "Planner overlooked a flooded ascent");
        level.setBlockAndUpdate(west.above(4), Blocks.AIR.defaultBlockState());
        h.assertTrue(Phase8FlightMotion.plan(level, actor, mound, west, SPELL, allowed).equals(first)
                && actor.position().equals(feet)
                && Phase8Development.issuedDepartureMembers(level, parent, host.id()).isEmpty(),
                "A diagnostic attempt moved a body or spent a departure");
        SavannaMod.LOGGER.info("[p8-course-replay] west={} retryDry={} historicalControls=2 dryWaterAndBlockVeto=true published=0",
                at.subtract(origin), dry.landing().subtract(origin));
        h.succeed();
    }

    private static TermiteAlateEntity fixture(GameTestHelper h, BlockPos outlet, String id, String natal) {
        var level = h.getLevel();
        var body = SavannaEntities.TERMITE_ALATE.get().create(level);
        if (body == null) throw new IllegalStateException("No controlled alate");
        body.bind(UUID.fromString(id), UUID.fromString(natal), Sex.FEMALE);
        body.moveTo(outlet.getX() + .880487984, outlet.getY() - 1.99, outlet.getZ() + .492456213, 0, 0);
        body.move(MoverType.SELF, new Vec3(0, -.03, 0));
        h.assertTrue(body.onGround() && body.blockPosition().equals(outlet.below(2))
                && level.getEntity(body.getUUID()) == null, "Expected an unregistered, actually grounded fixture");
        return body;
    }
}
