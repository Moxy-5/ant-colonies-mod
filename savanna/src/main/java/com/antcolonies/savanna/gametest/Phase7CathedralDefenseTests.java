package com.antcolonies.savanna.gametest;

import java.util.Comparator;
import java.util.UUID;

import com.antcolonies.colony.ColonyManager;
import com.antcolonies.colony.ColonyRole;
import com.antcolonies.gametest.TestClock;
import com.antcolonies.gametest.TestIsolation;
import com.antcolonies.nav.Foothold;
import com.antcolonies.nav.LevelCellMap;
import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.block.TermiteMoundBlock;
import com.antcolonies.savanna.colony.Alarm;
import com.antcolonies.savanna.colony.FoodCycle;
import com.antcolonies.savanna.colony.MoundPlan;
import com.antcolonies.savanna.colony.MoundReach;
import com.antcolonies.savanna.colony.Phase7Trial;
import com.antcolonies.savanna.colony.SavannaParts;
import com.antcolonies.savanna.entity.TermiteWorkerEntity;
import com.antcolonies.savanna.registry.SavannaBlocks;
import com.antcolonies.savanna.registry.SavannaEntities;
import com.antcolonies.savanna.sandbox.TermiteGrowthScene;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Prepared high-wall damage; repair, route, drum and post are the production actions. No claim of a free raid. */
@GameTestHolder(SavannaMod.MODID)
@PrefixGameTestTemplate(false)
public final class Phase7CathedralDefenseTests {
    @GameTest(template = "arena", timeoutTicks = 1800, skyAccess = true, batch = "phase7_high_channel")
    public static void phase7CathedralHighWallRepairUsesWorkerChannel(GameTestHelper h) {
        var level = h.getLevel();
        level.getServer().tickRateManager().setTickRate(2000.0F);
        TestClock.still(h, 0);
        var origin = h.absolutePos(new BlockPos(32, 14, 32));
        var colony = ColonyManager.get(level).getColony(TermiteGrowthScene.start(level, origin, UUID.randomUUID(), true, 42L));
        FoodCycle.enable(colony);
        Phase7Trial.enable(colony, Phase7Trial.Layout.TWO_ROUTE);
        colony.setRainForTests(false);
        colony.population().setOnForTests(false);
        colony.away().setOnForTests(false);
        var mound = colony.part(SavannaParts.MOUND).orElseThrow();
        var raid = colony.part(SavannaParts.RAID_DEFENCE).orElseThrow();
        var alarm = colony.part(SavannaParts.ALARM).orElseThrow();
        var soldiers = colony.part(SavannaParts.SOLDIERS).orElseThrow();
        var workers = TestIsolation.insectsOf(level, colony, TermiteWorkerEntity.class);
        workers.forEach(w -> {
            colony.roleOf(level, w);
            w.setNoAi(true);
        });
        colony.getQueen(level).setNoAi(true);
        colony.getKing(level).setNoAi(true);
        mound.buildInstantly(level, 13);
        var repair = origin.offset(0, 8, -1);
        var channel = origin.above(8);
        var before = level.getBlockState(repair);
        h.assertTrue(mound.getStage(level) == 13 && mound.partsNow(level).get(repair) == MoundPlan.Part.WALL
                && before.is(SavannaBlocks.TERMITE_MOUND.get())
                && before.getValue(TermiteMoundBlock.LAYERS) == TermiteMoundBlock.FINISHED, "wrong prepared high wall");
        var builder = workers.stream().filter(w -> !w.secondWorkerForm() && w.hasRole(ColonyRole.BUILDER))
                .min(Comparator.comparing(TermiteWorkerEntity::getUUID)).orElseThrow(() -> new IllegalStateException("no native minor builder"));
        var guard = SavannaEntities.TERMITE_MAJOR_SOLDIER.get().create(level);
        guard.joinColony(colony);
        guard.setLastFed(level.getGameTime());
        guard.setGrownUpAt(level.getGameTime() - 100000);
        var floor = colony.nest().getHomeChamber(level).tunnelEnd();
        guard.moveTo(Vec3.atBottomCenterOf(floor));
        h.assertTrue(level.addFreshEntity(guard), "guard spawn failed");
        h.assertTrue(new LevelCellMap(level, builder).channelSides(channel) != 0
                && new LevelCellMap(level, guard).channelSides(channel) == 0
                && MoundReach.canBuildFrom(level, colony, Foothold.channel(channel), repair, true),
                "a high repair must have a worker-only work face");
        long[] broken = {-1};
        boolean[] drummed = {false}, guarded = {false};
        BlockPos[] post = {null};
        int[] maxBodies = {0}, retry = {0};
        h.runAfterDelay(20, () -> {
            // A real opening prepared for the ordinary breach listener, not a native Matabele wall strike.
            // A solid four-layer wall would block the existing direct channel aperture.
            level.removeBlock(repair, false);
            h.assertTrue(level.getBlockState(repair).isAir() && TermiteMoundBlock.canStartAt(level, repair),
                    "removed upper wall left no supported repair face");
            var foe = SavannaEntities.MATABELE_MAJOR.get().create(level);
            foe.keepOutOfColonies();
            foe.moveTo(Vec3.atBottomCenterOf(repair.above()));
            raid.brokenOpen(level, repair, foe);
            h.assertTrue(alarm.worst(level) == Alarm.Kind.BREACH && raid.incidents().isEmpty()
                    && raid.plannedSealNear(repair) == null,
                    "a high break with no gallery work face must not create a remote plug");
            // Give the real goal one physical worker in the channel and one owned soil pellet.
            builder.moveTo(channel.getX() + 0.5, channel.getY() + 0.45, channel.getZ() + 0.5, 0, 0);
            builder.getNavigator().restoreHold(Foothold.channel(channel), 0);
            var source = origin.offset(7, -2, 0);
            h.assertTrue(mound.takePellet(level, source, builder.getUUID()), "could not acquire owned prepared soil");
            builder.setCarriedBlock(Blocks.DIRT.defaultBlockState());
            builder.setNoAi(false);
            broken[0] = h.getTick();
        });
        h.onEachTick(() -> {
            if (broken[0] < 0) return;
            var hold = guard.getNavigator().getFoothold();
            h.assertTrue(hold == null || !hold.isChannel(), "soldier entered a worker-only channel");
            drummed[0] |= guard.isDrumming();
            var job = alarm.taskFor(level, guard);
            if (job != null && guard.blockPosition().equals(job.cell())
                    && hold != null && hold.isFloor() && !guard.isClimbing()) {
                guarded[0] = true;
                post[0] = job.cell();
            }
            retry[0] = Math.max(retry[0], Math.max(guard.getNavigator().getReplans(), builder.getNavigator().getReplans()));
            int active = (int) workers.stream().filter(w -> w.isAlive() && level.getEntity(w.getUUID()) == w).count()
                    + soldiers.getSoldiers(level).size();
            maxBodies[0] = Math.max(maxBodies[0], active);
            var press = mound.lastPhase6Press();
            if (h.getTick() % 100 == 0) SavannaMod.LOGGER.info("[p7-high] t={} guard={} hold={} job={} builder={} work={} builderHold={} nav={} cargo={} repair={} press={} maxBodies={}",
                    h.getTick(), guard.blockPosition().subtract(origin), hold, job, builder.blockPosition().subtract(origin),
                    builder.runningGoals(), builder.getNavigator().getFoothold(), builder.getNavigator().whyNoWay(),
                    builder.hasFullMandibles(), level.getBlockState(repair), press, maxBodies[0]);
            if (press == null || !press.at().equals(repair) || !drummed[0] || !guarded[0]) return;
            h.assertTrue(press.worker().equals(builder.getUUID()) && press.from().equals(channel)
                    && press.before().isAir()
                    && press.after().getValue(TermiteMoundBlock.LAYERS) == 1 && !builder.hasFullMandibles()
                    && raid.incidents().isEmpty() && maxBodies[0] <= 50,
                    "first high-wall repair layer was not one paid worker job from the channel");
            SavannaMod.LOGGER.info("[p7-high] seed=42 t={} repair={} from={} worker={} paid=1 guard={} floor={} maxBodies={} maxObservedActorReplans={}",
                    h.getTick(), repair.subtract(origin), channel.subtract(origin), builder.getUUID(), guard.getUUID(),
                    post[0].subtract(origin), maxBodies[0], retry[0]);
            h.succeed();
        });
    }
}
