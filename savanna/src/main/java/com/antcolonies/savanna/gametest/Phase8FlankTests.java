package com.antcolonies.savanna.gametest;

import java.util.EnumMap;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

import com.antcolonies.colony.ColonyManager;
import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.colony.Alarm;
import com.antcolonies.savanna.colony.Phase8FlankTrial;
import com.antcolonies.savanna.colony.Phase8FlankTrial.Side;
import com.antcolonies.savanna.colony.Phase8FlankTrial.Status;
import com.antcolonies.savanna.colony.Phase8FlightClock;
import com.antcolonies.savanna.colony.Phase8Trial;
import com.antcolonies.savanna.colony.SavannaParts;
import com.antcolonies.savanna.entity.TermiteSoldierEntity;
import com.antcolonies.savanna.entity.TermiteWorkerEntity;
import com.antcolonies.savanna.registry.SavannaEntities;
import com.antcolonies.savanna.sandbox.TermiteGrowthScene;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(SavannaMod.MODID)
@PrefixGameTestTemplate(false)
public final class Phase8FlankTests {
    /** Controlled readiness only. The camera fixture directs real navigators; no autonomous flight or colony claims. */
    @GameTest(template = "arena", timeoutTicks = 1000, skyAccess = true, batch = "phase8_flank")
    public static void phase8PreparedFlanksHaveGuardedNativeApproaches(GameTestHelper h) {
        var level = h.getLevel();
        BlockPos origin = h.absolutePos(new BlockPos(32, 12, 32));
        var c = ColonyManager.get(level).getColony(TermiteGrowthScene.start(level, origin, UUID.randomUUID(), true, 42));
        var king = c.getKing(level);
        h.assertTrue(king != null && !Phase8Trial.active(c), "prepared older growth fixture has invalid starting owner");
        try {
            Phase8FlankTrial.bindPrepared(level, c);
            h.fail("unmarked growth fixture granted Phase 8 work");
        } catch (IllegalArgumentException expected) {
            // No geometry or scene writes were made.
        }
        Phase8Trial.enable(c, king.getUUID());
        var mound = c.part(SavannaParts.MOUND).orElseThrow();
        mound.buildInstantly(level, 13);
        Map<BlockPos, BlockState> taper = mound.partsNow(level).keySet().stream()
                .filter(p -> p.getY() >= origin.getY() + 9)
                .collect(Collectors.toMap(p -> p, level::getBlockState));
        h.assertTrue(!taper.isEmpty(), "prepared Cathedral missing its actual taper");

        var crew = new EnumMap<Side, TermiteWorkerEntity>(Side.class);
        var watch = new EnumMap<Side, TermiteSoldierEntity>(Side.class);
        BlockState air = Blocks.AIR.defaultBlockState();
        BlockState earth = Blocks.DIRT.defaultBlockState();
        BlockState packed = c.profile().nest().plugState();
        for (Side side : Side.values()) {
            var f = Phase8FlankTrial.flank(origin, side);
            h.assertTrue((f.plug().getX() - origin.getX()) == (side == Side.EAST ? 8 : -8),
                    "flank is not on its declared side");
            for (BlockPos p : f.approach()) {
                level.setBlockAndUpdate(p, air);
                level.setBlockAndUpdate(p.below(), earth);
            }
            level.setBlockAndUpdate(f.plug(), packed);
            level.setBlockAndUpdate(f.plug().above(), air);
            level.setBlockAndUpdate(f.plug().above(2), air);
            var w = SavannaEntities.TERMITE_WORKER.get().create(level);
            w.restoreWorkerForm(c, false);
            w.joinColony(c);
            w.forgetGoalsForFilm();
            var start = f.approach().getFirst();
            w.moveTo(start.getX() + .5, start.getY(), start.getZ() + .5);
            level.addFreshEntity(w);
            crew.put(side, w);
            var g = (side == Side.WEST ? SavannaEntities.TERMITE_MINOR_SOLDIER : SavannaEntities.TERMITE_MAJOR_SOLDIER)
                    .get().create(level);
            g.joinColony(c);
            g.forgetGoalsForFilm();
            var postStart = f.approach().get(1);
            g.moveTo(postStart.getX() + .5, postStart.getY(), postStart.getZ() + .5);
            level.addFreshEntity(g);
            watch.put(side, g);
        }
        var proof = Phase8FlankTrial.bindPrepared(level, c);
        c.queenCare().setQueenLastFed(level.getGameTime());
        c.part(SavannaParts.KING_CARE).orElseThrow().setLastFed(level.getGameTime());

        // A local fixture sample stream uses the real decision function without moving the whole world's clocks.
        var clock = new Phase8FlightClock();
        for (int i = 0; i < 25200; i++) clock.observe(i, i, i >= 24000);
        final long sample = 25199;
        h.runAfterDelay(8, () -> {
            for (Side side : Side.values()) {
                var f = Phase8FlankTrial.flank(origin, side);
                var w = crew.get(side);
                var g = watch.get(side);
                h.assertTrue(proof.readiness(c, side, clock, sample, true, w, g) == Status.ARRIVAL,
                        "route did not resolve, or preparation counted feet not yet there: " + side + " "
                                + proof.readiness(c, side, clock, sample, true, w, g));
                h.assertTrue(w.getNavigator().moveTo(f.worker(), 1.0, Phase8FlankTrial.keepUnderFlank(f)),
                        "real worker has no route under " + side);
                h.assertTrue(g.getNavigator().moveTo(f.guard(), 1.0, Phase8FlankTrial.keepUnderFlank(f)),
                        "real guard has no inside floor route under " + side);
            }
        });
        h.succeedWhen(() -> {
            for (Side side : Side.values()) {
                var f = Phase8FlankTrial.flank(origin, side);
                h.assertTrue(crew.get(side).blockPosition().equals(f.worker()) && watch.get(side).blockPosition().equals(f.guard()),
                        "waiting for real route arrival " + side);
            }
            for (Side side : Side.values()) {
                var f = Phase8FlankTrial.flank(origin, side);
                var w = crew.get(side);
                var g = watch.get(side);
                h.assertTrue(proof.readiness(c, side, clock, sample, true, w, g) == Status.READY,
                        "both native approaches should be proven at their exact feet");
                h.assertTrue(proof.readiness(c, side, clock, sample, false, w, g) == Status.CARE,
                        "hungry brood control approved a flank");
                h.assertTrue(proof.readiness(c, side, new Phase8FlightClock(), sample, true, w, g) == Status.WEATHER,
                        "insufficient weather approved a flank");
                level.setBlockAndUpdate(f.plug(), Blocks.CHEST.defaultBlockState());
                h.assertTrue(proof.readiness(c, side, clock, sample, true, w, g) == Status.ALTERED
                        && !proof.openControlled(c, side, clock, sample, true, w, g)
                        && level.getBlockState(f.plug()).is(Blocks.CHEST), "foreign block entity was not preserved");
                level.setBlockAndUpdate(f.plug(), Blocks.WATER.defaultBlockState());
                h.assertTrue(proof.readiness(c, side, clock, sample, true, w, g) == Status.WET, "wet exit was accepted");
                level.setBlockAndUpdate(f.plug(), packed);
                var chicken = EntityType.CHICKEN.create(level);
                chicken.moveTo(f.plug().getX() + .5, f.plug().above().getY(), f.plug().getZ() + .5);
                level.addFreshEntity(chicken);
                h.assertTrue(proof.readiness(c, side, clock, sample, true, w, g) == Status.OCCUPIED, "foreign visitor was ignored");
                chicken.discard();

                BlockPos middle = f.approach().get(3);
                level.setBlockAndUpdate(middle, Blocks.STONE.defaultBlockState());
                h.assertTrue(proof.readiness(c, side, clock, sample, true, w, g) == Status.BLOCKED,
                        "body at the hole hid an obstructed route");
                level.setBlockAndUpdate(middle, air);
                h.assertTrue(proof.openControlled(c, side, clock, sample, true, w, g)
                        && level.getBlockState(f.plug()).isAir(), "provisional local plug did not open");
                var visitor = EntityType.CHICKEN.create(level);
                visitor.moveTo(f.plug().getX() + .5, f.plug().above().getY(), f.plug().getZ() + .5);
                level.addFreshEntity(visitor);
                h.assertTrue(!proof.restoreControlled(c, side) && level.isEmptyBlock(f.plug()),
                        "restoration buried a visitor");
                visitor.discard();
                h.assertTrue(proof.restoreControlled(c, side) && level.getBlockState(f.plug()).equals(packed),
                        "exact local plug was not restored");
                SavannaMod.LOGGER.info("[p8-flank-controlled] side={} tick={} plug={} worker={} @{} guard={} @{} open+restore observed",
                        side, level.getGameTime(), f.plug(), w.getUUID(), w.blockPosition(), g.getUUID(), g.blockPosition());
            }
            var east = Phase8FlankTrial.flank(origin, Side.EAST);
            c.part(SavannaParts.ALARM).orElseThrow().trouble(level, Alarm.Kind.BREACH, east.plug());
            h.assertTrue(proof.readiness(c, Side.EAST, clock, sample, true, crew.get(Side.EAST), watch.get(Side.EAST))
                    == Status.ALARM, "real local breach alarm did not gate the flank");
            king.kill();
            h.assertTrue(proof.readiness(c, Side.EAST, clock, sample, true, crew.get(Side.EAST), watch.get(Side.EAST))
                    == Status.ROYALS, "one live royal approved the flank");
            h.assertTrue(taper.entrySet().stream().allMatch(row -> level.getBlockState(row.getKey()).equals(row.getValue())),
                    "provisional operations changed the actual Cathedral taper");
            h.assertTrue(clock.firstDeparture() == -1 && clock.windowsUsed() == 0, "8A fixture spent a departure");
        });
    }
}
