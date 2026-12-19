package com.antcolonies.savanna.gametest;

import com.antcolonies.gametest.TestIsolation;
import com.antcolonies.gametest.TestClock;
import com.antcolonies.gametest.TestScenes;
import static com.antcolonies.savanna.gametest.TermiteMoundTests.MIDDLE;
import static com.antcolonies.savanna.gametest.TermiteMoundTests.SURFACE;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import com.antcolonies.colony.Caste;
import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.colony.Alarm;
import com.antcolonies.colony.Colony;
import com.antcolonies.savanna.colony.SavannaParts;
import com.antcolonies.colony.ForagingHoles;
import com.antcolonies.colony.NestPlan;
import com.antcolonies.entity.AbstractAntEntity;
import com.antcolonies.savanna.entity.TermiteSoldierEntity;
import com.antcolonies.savanna.entity.TermiteSoldierEntity.Rank;
import com.antcolonies.savanna.entity.TermiteWorkerEntity;
import com.antcolonies.savanna.registry.SavannaEntities;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The alarm (M7 step 6c; local since the rework's step 3, 2026-11-12): a foe at the foragers sends them hurrying home, footsteps bring the minors within earshot to look and drum, a break-in spreads
 * the drumming through the nest and sends the soldiers to the breach while the workers seal it; break-ins again and
 * again are still only breaches (no level 4, nothing kept after a reload, the rest of the colony carries on).
 */
@GameTestHolder(SavannaMod.MODID)
@PrefixGameTestTemplate(false)
public class TermiteAlarmTests {

    /**
     * A break-in by day. A colony with its royal chamber and first garden dug, three builders, three minors and two majors
     * on their beats. A player breaks a side wall of the garden: a breach is felt there, the drumming runs out from it
     * (the soldiers feel it at different times), a soldier stands in the hole itself (a major if one is free: its head
     * fills it), the workers seal the hole behind it, and once everyone has felt it every soldier stands at its place:
     * the minors nearer the breach than the majors (but for the one that held the hole).
     */
    @GameTest(template = "arena", timeoutTicks = 6000, skyAccess = true)
    public static void aBreakInSpreadsTheDrummingAndSendsTheSoldiersToTheBreach(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        level.getServer().tickRateManager().setTickRate(2000.0F);
        List<TermiteSoldierEntity> soldiers = new ArrayList<>();
        BlockPos[] breach = new BlockPos[1];
        Set<UUID> stoodInTheBreach = new HashSet<>();
        TermiteScenes.colony(helper, List.of(), colony -> {
            helper.assertTrue(colony != null, "no termite colony");
            TestClock.still(helper, 12.0); // midday: everybody stays in
            TermiteScenes.digNestAtOnce(level, colony);
            List<BlockPos> room = colony.nest().getHomeChamber(level).room();
            for (int i = 0; i < 3; i++) {
                TermiteWorkerEntity worker = SavannaEntities.TERMITE_WORKER.get().create(level);
                BlockPos cell = room.get(room.size() - 1 - i);
                worker.moveTo(cell.getX() + 0.5, cell.getY(), cell.getZ() + 0.5, 0.0F, 0.0F);
                level.addFreshEntity(worker);
            }
            for (int i = 0; i < 5; i++) {
                soldiers.add(TermiteSoldierTests.put(level, i < 3 ? SavannaEntities.TERMITE_MINOR_SOLDIER.get() : SavannaEntities.TERMITE_MAJOR_SOLDIER.get(),
                        room.get(i)));
            }
        });
        helper.runAfterDelay(300, () -> {
            Colony colony = TermiteMoundTests.colony(helper);
            NestPlan.Chamber garden = colony.nest().getGardens(level).get(0);
            Set<BlockPos> planned = new HashSet<>();
            for (NestPlan.Chamber chamber : colony.nest().getPlannedChambers(level)) {
                planned.addAll(chamber.cells());
            }
            for (NestPlan.Chamber room : colony.nest().getGardens(level)) {
                planned.addAll(room.cells());
            }
            cut:
            for (Direction side : Direction.Plane.HORIZONTAL) {
                for (int along : new int[] {-1, 1}) {
                    BlockPos wall = garden.center().relative(side, 2).relative(side.getClockWise(), along);
                    if (!planned.contains(wall)) {
                        breach[0] = wall;
                        break cut;
                    }
                }
            }
            // As the game does it: the break is reported, then the block goes.
            colony.part(SavannaParts.ALARM).orElseThrow().blockBroken(level, breach[0], null);
            level.setBlock(breach[0], Blocks.AIR.defaultBlockState(), 3);
            SavannaMod.LOGGER.info("[alarm-test] tick {}: broke into the garden at {}; {}", helper.getTick(), breach[0].toShortString(),
                    colony.part(SavannaParts.ALARM).orElseThrow().describe(level));
        });
        helper.onEachTick(() -> {
            Colony colony = TermiteMoundTests.colony(helper);
            if (colony == null || breach[0] == null) {
                return;
            }
            for (TermiteSoldierEntity soldier : soldiers) {
                if (soldier.blockPosition().equals(breach[0])) {
                    stoodInTheBreach.add(soldier.getUUID());
                }
            }
            if (helper.getTick() % 200 == 0) {
                SavannaMod.LOGGER.info("[alarm-test] tick {}: breach {} stood in it {}, places {}", helper.getTick(), level.getBlockState(breach[0]),
                        stoodInTheBreach.size(), soldiers.stream().map(s -> {
                            Alarm.Task task = colony.part(SavannaParts.ALARM).orElseThrow().taskFor(level, s);
                            return task == null ? "none" : task.cell().toShortString();
                        }).toList());
                SavannaMod.LOGGER.info("[alarm-test] tick {}: soldiers {}; {}", helper.getTick(),
                        soldiers.stream().map(s -> s.getRank() + " " + s.blockPosition().toShortString() + (s.isDrumming() ? " drumming" : "")).toList(),
                        colony.part(SavannaParts.ALARM).orElseThrow().describe(level));
            }
        });
        helper.succeedWhen(() -> {
            Colony colony = TermiteMoundTests.colony(helper);
            helper.assertTrue(colony != null && breach[0] != null, "not broken into yet");
            helper.assertTrue(colony.part(SavannaParts.ALARM).orElseThrow().worst(level) == Alarm.Kind.BREACH, "no breach is felt");
            helper.assertTrue(soldiers.stream().allMatch(soldier -> colony.part(SavannaParts.ALARM).orElseThrow().hasHeard(soldier.getUUID())), "not every soldier felt the alarm");
            Set<Long> times = new HashSet<>();
            soldiers.forEach(soldier -> times.add(colony.part(SavannaParts.ALARM).orElseThrow().heardAt(soldier.getUUID())));
            helper.assertTrue(times.size() >= 2, "every soldier felt it at the same moment (no spreading)");
            helper.assertFalse(stoodInTheBreach.isEmpty(), "no soldier stood in the breach");
            helper.assertTrue(colony.profile().nest().isPlug(level.getBlockState(breach[0])), "the breach is not sealed");
            double farthestMinor = 0;
            double nearestMajor = Double.MAX_VALUE;
            for (TermiteSoldierEntity soldier : soldiers) {
                Alarm.Task task = colony.part(SavannaParts.ALARM).orElseThrow().taskFor(level, soldier);
                helper.assertTrue(task != null && soldier.blockPosition().equals(task.cell()),
                        soldier.getRank() + " at " + soldier.blockPosition().toShortString() + " is not at its spot " + (task == null ? null : task.cell()));
                if (stoodInTheBreach.contains(soldier.getUUID())) {
                    continue; // (the hole's own holder, a major first: it took what place was left once the hole was sealed)
                }
                double distance = task.cell().distSqr(breach[0]);
                if (soldier.getRank() == Rank.MINOR) {
                    farthestMinor = Math.max(farthestMinor, distance);
                } else {
                    nearestMajor = Math.min(nearestMajor, distance);
                }
            }
            // (places are spots within cells now, several to a cell: a neighbouring cell's near spot may go before a far one)
            helper.assertTrue(farthestMinor <= nearestMajor + 2, "a major stood nearer the breach than a minor");
        });
    }

    /**
     * The rework, step 3 (was "repeated break-ins make it level 4"): three break-ins into the royal chamber are one
     * breach felt there, and nothing more: the colony still forages elsewhere (it is "night"), wants no more soldiers,
     * the trouble is felt at the chamber and not 40 blocks away, footsteps there do not lower it, and nothing of it is
     * kept after a reload. What counts as a break-in is as before (the nest's and the mound's walls, by a player too).
     */
    @GameTest(template = "arena", timeoutTicks = 200)
    public static void breakInsAreBreachesFeltOnlyNearThem(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        TermiteScenes.colony(helper, List.of(), colony -> {
            helper.assertTrue(colony != null, "no termite colony");
            TestClock.still(helper, 0.0); // midnight: foraging time
            Alarm alarm = colony.part(SavannaParts.ALARM).orElseThrow();
            colony.setCount(Caste.WORKER, 20);
            helper.assertTrue(colony.part(SavannaParts.SOLDIERS).orElseThrow().wanted(level, Rank.MINOR) == 2 && colony.part(SavannaParts.SOLDIERS).orElseThrow().wanted(level, Rank.MAJOR) == 1,
                    "20 workers should want 2 minors and 1 major");
            TermiteScenes.digNestAtOnce(level, colony);
            BlockPos chamber = colony.nest().getHomeChamber(level).center();
            // Three blocks of the royal chamber's walls: under it, over it, and a side wall.
            BlockPos side = Direction.Plane.HORIZONTAL.stream().map(direction -> chamber.relative(direction, 2))
                    .filter(wall -> alarm.isBreakIn(level, wall)).findFirst().orElseThrow();
            BlockPos[] walls = {chamber.below(), chamber.above(), side};
            for (int i = 0; i < 3; i++) {
                helper.assertTrue(alarm.isBreakIn(level, walls[i]), "breaking " + walls[i].toShortString() + " is no break-in");
                if (i == 0) {
                    // The first one broken by a player, as in the game (the break event, ModEvents.onBreak), not by
                    // calling the alarm: the user's report of 2026-10-22, a broken mound and no drumming.
                    net.minecraft.server.level.ServerPlayer player = helper.makeMockServerPlayerInLevel();
                    player.moveTo(walls[i].getX() + 0.5, walls[i].getY() + 1, walls[i].getZ() + 0.5);
                    helper.assertTrue(player.gameMode.destroyBlock(walls[i]), "the player could not break " + walls[i].toShortString());
                } else {
                    alarm.blockBroken(level, walls[i], null);
                }
                helper.assertTrue(alarm.worst(level) == Alarm.Kind.BREACH && alarm.felt(level).size() == 1,
                        "after " + (i + 1) + " break-ins beside one another there should be one breach:" + alarm.describe(level));
            }
            helper.assertTrue(colony.isForagingTime(level), "break-ins at the royal chamber ended the foraging time for the whole colony");
            helper.assertTrue(colony.isAlarmed(level, chamber), "the breach is not felt at the royal chamber");
            helper.assertFalse(colony.isAlarmed(level, chamber.offset(40, 0, 0)), "the breach is felt 40 blocks away");
            helper.assertTrue(colony.part(SavannaParts.SOLDIERS).orElseThrow().wanted(level, Rank.MINOR) == 2 && colony.part(SavannaParts.SOLDIERS).orElseThrow().wanted(level, Rank.MAJOR) == 1,
                    "break-ins should not make the colony want more soldiers, it wants " + colony.part(SavannaParts.SOLDIERS).orElseThrow().wanted(level, Rank.MINOR) + " and "
                            + colony.part(SavannaParts.SOLDIERS).orElseThrow().wanted(level, Rank.MAJOR));
            alarm.trouble(level, Alarm.Kind.FELT, chamber);
            helper.assertTrue(alarm.worst(level) == Alarm.Kind.BREACH && alarm.felt(level).size() == 1, "footsteps lowered the alarm:" + alarm.describe(level));
            Colony loaded = Colony.load(colony.save());
            helper.assertTrue(loaded.part(SavannaParts.ALARM).orElseThrow().isCalm(level), "a trouble was kept after a reload");
            // A block far from the nest and the mound is no break-in.
            helper.assertFalse(alarm.isBreakIn(level, chamber.offset(8, 0, 8)), "a block away from the nest counted as a break-in");
            alarm.calmForTests();
            helper.assertTrue(alarm.isCalm(level), "the alarm is not calm");
            // A player breaking a wall of the mound (the user's report of 2026-10-22): a break-in too.
            colony.part(SavannaParts.MOUND).orElseThrow().buildInstantly(level, 3);
            BlockPos moundWall = com.antcolonies.savanna.colony.Mound.partsOf(colony, level).entrySet().stream()
                    .filter(part -> part.getValue() == com.antcolonies.savanna.colony.MoundPlan.Part.WALL && !level.getBlockState(part.getKey()).isAir())
                    .map(java.util.Map.Entry::getKey).max(java.util.Comparator.comparingInt(BlockPos::getY)).orElseThrow();
            net.minecraft.server.level.ServerPlayer builder = helper.makeMockServerPlayerInLevel();
            builder.moveTo(moundWall.getX() + 0.5, moundWall.getY() + 1, moundWall.getZ() + 0.5);
            helper.assertTrue(builder.gameMode.destroyBlock(moundWall), "the player could not break the mound at " + moundWall.toShortString());
            helper.assertTrue(alarm.worst(level) == Alarm.Kind.BREACH,
                    "breaking the mound at " + moundWall.toShortString() + " left the alarm at" + alarm.describe(level));
            alarm.calmForTests();
            helper.succeed();
        });
    }

    /**
     * Footsteps on the mound by day (something felt): the minors within earshot (6 blocks, shrinking) come to the nest
     * cells nearest the spot and drum once there; nobody is kept in; it is over after 30 seconds. (The rework, step 3:
     * it was "exactly the two nearest".)
     */
    @GameTest(template = "arena", timeoutTicks = 3000, skyAccess = true)
    public static void footstepsBringTheMinorsWithinEarshotToLookAndDrum(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        level.getServer().tickRateManager().setTickRate(2000.0F);
        List<TermiteSoldierEntity> minors = new ArrayList<>();
        Set<UUID> drummedAtTheSpot = new HashSet<>();
        long[] raised = {-1};
        TermiteScenes.colony(helper, List.of(), colony -> {
            helper.assertTrue(colony != null, "no termite colony");
            TestClock.still(helper, 12.0); // midday: everybody stays in
            TermiteScenes.digNestAtOnce(level, colony);
            List<BlockPos> room = colony.nest().getHomeChamber(level).room();
            for (int i = 0; i < 3; i++) {
                minors.add(TermiteSoldierTests.put(level, SavannaEntities.TERMITE_MINOR_SOLDIER.get(), room.get(i)));
            }
        });
        helper.runAfterDelay(200, () -> {
            Colony colony = TermiteMoundTests.colony(helper);
            colony.part(SavannaParts.ALARM).orElseThrow().trouble(level, Alarm.Kind.FELT, minors.get(0).blockPosition().above(3));
            helper.assertFalse(colony.isAlarmed(level, minors.get(0).blockPosition()), "footsteps kept the members in");
            raised[0] = helper.getTick();
        });
        helper.onEachTick(() -> {
            Colony colony = TermiteMoundTests.colony(helper);
            if (colony == null || raised[0] < 0 || colony.part(SavannaParts.ALARM).orElseThrow().isCalm(level)) {
                return;
            }
            for (TermiteSoldierEntity minor : minors) {
                Alarm.Task task = colony.part(SavannaParts.ALARM).orElseThrow().taskFor(level, minor);
                if (task != null && minor.blockPosition().equals(task.cell()) && minor.isDrumming()) {
                    drummedAtTheSpot.add(minor.getUUID());
                }
            }
        });
        helper.succeedWhen(() -> {
            Colony colony = TermiteMoundTests.colony(helper);
            helper.assertTrue(colony != null && raised[0] >= 0, "no footsteps yet");
            helper.assertFalse(drummedAtTheSpot.isEmpty(), "no minor came to look and drummed");
            helper.assertTrue(colony.part(SavannaParts.ALARM).orElseThrow().isCalm(level), "the alarm has not calmed down");
            helper.assertTrue(helper.getTick() - raised[0] <= 700, "footsteps were felt for " + (helper.getTick() - raised[0]) + " ticks, more than 30 seconds");
        });
    }
}
