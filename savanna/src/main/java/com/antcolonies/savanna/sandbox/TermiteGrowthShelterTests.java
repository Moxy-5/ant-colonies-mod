package com.antcolonies.savanna.sandbox;

import java.util.List;
import java.util.UUID;

import com.antcolonies.colony.Colony;
import com.antcolonies.colony.ColonyManager;
import com.antcolonies.colony.FoodWays;
import com.antcolonies.colony.NestPlan;
import com.antcolonies.entity.AbstractAntEntity;
import com.antcolonies.fight.Fights;
import com.antcolonies.gametest.TestClock;
import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.colony.Alarm;
import com.antcolonies.savanna.colony.SavannaParts;
import com.antcolonies.savanna.entity.MatabeleEntity;
import com.antcolonies.savanna.entity.TermiteWorkerEntity;
import com.antcolonies.savanna.registry.SavannaEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Deliberately prepared breach fixture, not a free raid, a natural excavation, or a claim about raid balance. */
@GameTestHolder(SavannaMod.MODID)
@PrefixGameTestTemplate(false)
public final class TermiteGrowthShelterTests {
    @GameTest(template = "arena", timeoutTicks = 1400, skyAccess = true, batch = "phase6_shelter")
    public static void phase6ShelterOrdinaryAndAlarmGuardInCathedral(GameTestHelper h) {
        check(h, true);
    }

    @GameTest(template = "arena", timeoutTicks = 1400, skyAccess = true, batch = "phase6_shelter")
    public static void phase6ShelterOrdinaryAndAlarmGuardInControl(GameTestHelper h) {
        check(h, false);
    }

    private static void check(GameTestHelper h, boolean cathedral) {
        ServerLevel level = h.getLevel();
        TestClock.still(h, 0);
        BlockPos origin = h.absolutePos(new BlockPos(32, 14, 32));
        var id = TermiteGrowthScene.start(level, origin, UUID.randomUUID(), cathedral, 42);
        Colony colony = ColonyManager.get(level).getColony(id);
        var nest = colony.nest();
        BlockPos breach = origin.offset(10, -3, 3);
        BlockPos near = breach.north(2);
        BlockPos deep = breach.north(3);
        BlockPos post = breach.north(4);
        BlockPos guardWait = breach.north(5);
        BlockPos adjacent = breach.east(2).north();
        BlockPos below = breach.below(2);
        for (BlockPos pos : List.of(breach, breach.north(), near, deep, post, guardWait, adjacent, below,
                breach.above(), breach.above(2))) {
            level.setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState());
        }
        // Stone keeps normal repair from changing the prepared distance while we observe it.
        for (var pos : List.of(breach.north(), near, deep, post, guardWait, adjacent, below)) {
            level.setBlockAndUpdate(pos.below(), Blocks.STONE.defaultBlockState());
            level.setBlockAndUpdate(pos.above(), Blocks.STONE.defaultBlockState());
        }
        nest.foodWays().addNewTunnelForTests(new FoodWays.NewTunnel(
                new NestPlan.ForagingTunnel(List.of(guardWait, post, deep, near, breach.north(), breach, adjacent, below),
                        breach.above(2), Direction.SOUTH), breach.south(2).above(2), null));

        var worker = worker(level, colony, deep);
        var sideWorker = worker(level, colony, adjacent);
        var lowerWorker = worker(level, colony, below);
        var guard = SavannaEntities.TERMITE_MINOR_SOLDIER.get().create(level);
        guard.joinColony(colony);
        guard.setLastFed(level.getGameTime());
        spawn(level, guard, guardWait);
        guard.forgetGoalsForFilm(); // guided navigator remains active

        // A controlled command starts a real raider only after the worker enters the exposed cell.
        // The goal itself chooses a foe; we never inject a target.
        MatabeleEntity raider = SavannaEntities.MATABELE_MINOR.get().create(level);
        raider.keepOutOfColonies();
        spawn(level, raider, breach);
        raider.setNoAi(true);
        var alarm = colony.part(SavannaParts.ALARM).orElseThrow();
        int[] phase = {0};
        long[] raidStart = {0}, guardStart = {0};
        h.onEachTick(() -> {
            if (h.getTick() % 120 == 0) SavannaMod.LOGGER.info(
                    "[p6-shelter] variant={} t={} phase={} worker={} actual={} goal={} done={} why={} guardAt={} guardDone={} chosen={}",
                    cathedral, h.getTick(), phase[0], worker.getUUID(), worker.blockPosition().subtract(origin),
                    worker.getNavigator().getGoal(), worker.getNavigator().isDone(), worker.getNavigator().whyNoWay(),
                    guard.blockPosition().subtract(origin), guard.getNavigator().isDone(), raider.huntedFoe());
            if (phase[0] == 0 && h.getTick() >= 12) {
                h.assertTrue(!nest.isStructureCell(level, deep) && !nest.isFeedingWay(deep),
                        "the ordinary tunnel is neither mound nor feeding way");
                assertProtected(h, worker, deep);
                h.assertTrue(Fights.stepsToTheOpen(level, deep, 3, p -> nest.isStructureCell(level, p)) == 3,
                        "the deep worker is not exactly three connected steps from the breach");
                assertProtected(h, sideWorker, adjacent);
                assertProtected(h, lowerWorker, below);
                assertProtected(h, guard, guardWait);
                h.assertTrue(guard.getNavigator().moveTo(post, 1.0), "the guard could not walk to the inner post");
                h.assertTrue(worker.getNavigator().moveTo(near, 1.0), "no real walk from three steps to two");
                phase[0] = 1;
            } else if (phase[0] == 1 && worker.blockPosition().equals(near)) {
                h.assertTrue(worker.isIndoors() && worker.stepsToAnOpening() == 2 && !worker.isSheltered()
                        && !nest.isFeedingWay(near), "the ordinary worker at two steps must be exposed, not a feeder");
                h.assertTrue(Fights.mayAttack(raider, worker), "the raider does not recognize Macrotermes as prey");
                raider.setNoAi(false);
                raider.orderToFight(breach, level.getGameTime() + 120, 4.0);
                raidStart[0] = h.getTick();
                phase[0] = 2;
            } else if (phase[0] == 2) {
                assertProtected(h, sideWorker, adjacent);
                assertProtected(h, lowerWorker, below);
                if (worker.getUUID().equals(raider.huntedFoe())) {
                    phase[0] = 3;
                    raider.discard();
                    h.assertTrue(worker.getNavigator().moveTo(deep, 1.0), "no real retreat from two steps back to three");
                } else if (h.getTick() - raidStart[0] > 100) {
                    h.fail("raider did not select the exposed worker; selected " + raider.huntedFoe());
                }
            } else if (phase[0] == 3 && worker.blockPosition().equals(deep) && guard.blockPosition().equals(post)) {
                assertProtected(h, worker, deep);
                assertProtected(h, guard, post);
                alarm.calmForTests();
                alarm.trouble(level, Alarm.Kind.BREACH, breach);
                guardStart[0] = h.getTick();
                phase[0] = 4;
            } else if (phase[0] == 4 && h.getTick() - guardStart[0] > 5) {
                alarm.listen(level, guard);
                var task = alarm.taskFor(level, guard);
                h.assertTrue(task != null && alarm.holdsPlace(guard.getUUID()) && !guard.isSheltered()
                        && AbstractAntEntity.shelteredAt(level, colony, guard.blockPosition()),
                        "a real alarm-assigned guard did not take the shelter exception");
                assertProtected(h, worker, deep);
                // The very same roofed cell with the very same approach now serves food.
                // This fixture changes feeding-way classification only; no part of raid logic is patched.
                nest.foodWays().addNewTunnelForTests(new FoodWays.NewTunnel(
                        new NestPlan.ForagingTunnel(List.of(deep), post.above(2), Direction.NORTH),
                        post.north(2).above(2), List.of(deep)));
                nest.waysChanged();
                h.assertTrue(nest.isInside(level, deep) && nest.isFeedingWay(deep)
                        && !worker.isIndoors() && !worker.isSheltered(),
                        "an enclosed feeding cell was incorrectly treated as a sheltered room");
                SavannaMod.LOGGER.info("[p6-shelter] cathedral={} tick={} worker={} walked 3->2->3, selected at exposure; "
                        + "adjacent={} lower={} guard={} assigned-post={} feeding-control={}", cathedral, h.getTick(),
                        worker.getUUID(), adjacent.subtract(origin), below.subtract(origin), guard.getUUID(),
                        task.cell().subtract(origin), deep.subtract(origin));
                h.succeed();
            }
        });
    }

    private static void assertProtected(GameTestHelper h, AbstractAntEntity member, BlockPos at) {
        h.assertTrue(member.blockPosition().equals(at) && member.isIndoors() && member.stepsToAnOpening() < 0
                && member.isSheltered() && !member.isParalysed(), "covered ordinary nest member was not sheltered at "
                + at + " (actual " + member.blockPosition() + ", opening " + member.stepsToAnOpening() + ")");
    }

    private static TermiteWorkerEntity worker(ServerLevel level, Colony colony, BlockPos at) {
        var worker = SavannaEntities.TERMITE_WORKER.get().create(level);
        worker.restoreWorkerForm(colony, false);
        worker.joinColony(colony);
        worker.setLastAte(level.getGameTime());
        worker.forgetGoalsForFilm(); // let the real navigator, not an autonomous goal, guide the worker
        spawn(level, worker, at);
        return worker;
    }

    private static void spawn(ServerLevel level, AbstractAntEntity member, BlockPos at) {
        member.moveTo(Vec3.atBottomCenterOf(at));
        if (!level.addFreshEntity(member)) throw new IllegalStateException("Could not place the shelter fixture member");
    }
}
