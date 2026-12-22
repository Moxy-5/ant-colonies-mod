package com.antcolonies.savanna.gametest;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.UUID;

import com.antcolonies.colony.Colony;
import com.antcolonies.colony.ColonyManager;
import com.antcolonies.colony.ColonyRole;
import com.antcolonies.colony.FoodWays;
import com.antcolonies.colony.NestPlan;
import com.antcolonies.entity.AbstractAntEntity;
import com.antcolonies.entity.AntLarvaEntity;
import com.antcolonies.entity.goal.FeedLarvaGoal;
import com.antcolonies.gametest.TestClock;
import com.antcolonies.gametest.TestIsolation;
import com.antcolonies.nav.LevelCellMap;
import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.block.FungusCombBlock;
import com.antcolonies.savanna.colony.Alarm;
import com.antcolonies.savanna.colony.FoodCycle;
import com.antcolonies.savanna.colony.Phase7SealWork;
import com.antcolonies.savanna.colony.Phase7Trial;
import com.antcolonies.savanna.colony.RaidDefence;
import com.antcolonies.savanna.colony.SavannaParts;
import com.antcolonies.savanna.colony.Soldiers;
import com.antcolonies.savanna.entity.TermiteKingEntity;
import com.antcolonies.savanna.entity.TermiteSoldierEntity;
import com.antcolonies.savanna.entity.TermiteWorkerEntity;
import com.antcolonies.savanna.registry.SavannaBlocks;
import com.antcolonies.savanna.registry.SavannaEntities;
import com.antcolonies.savanna.sandbox.TermiteForkScene;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(SavannaMod.MODID)
@PrefixGameTestTemplate(false)
public final class Phase7AlarmTests {
    /**
     * Prepared two adjacent feeding branches; real Alarm/DefendGoal and guided native FeedLarvaGoal run.
     * The fixture delivers the ordinary breach listener after removing cover, not a natural Matabele raid.
     */
    @GameTest(template = "arena", timeoutTicks = 1400, skyAccess = true, batch = "phase7_distinct_alarm")
    public static void phase7TwoNearbyBreachesStaffSeparatePostsAndNurseFeeds(GameTestHelper h) {
        var level = h.getLevel();
        var origin = h.absolutePos(new BlockPos(27, 14, 26));
        var colony = marked(h, origin);
        var alarm = colony.part(SavannaParts.ALARM).orElseThrow();
        var raid = colony.part(SavannaParts.RAID_DEFENCE).orElseThrow();
        var p = colony.nest().getShaftBottom(level);
        var left = branch(level, colony, p, -2);
        var right = branch(level, colony, p, 2);
        h.assertTrue(left.distSqr(right) < 8 * 8 && alarm.isCalm(level), "bad adjacent branch geometry");
        var workers = TestIsolation.insectsOf(level, colony, TermiteWorkerEntity.class);
        var nurse = workers.stream().filter(w -> w.hasRole(ColonyRole.NURSE)).findFirst()
                .orElseThrow(() -> new IllegalStateException("no native nurse in prepared workforce"));
        workers.forEach(w -> w.setNoAi(true)); // prepared traffic; only the independent nurse resumes below
        colony.getQueen(level).setNoAi(true);
        var king = (TermiteKingEntity) colony.getKing(level);
        king.setLastFed(level.getGameTime()); // prepared timing; the only hungry dependent below is the larva
        king.setNoAi(true);
        nurse.setLastAte(level.getGameTime());
        var garden = colony.part(SavannaParts.FUNGUS_GARDEN).orElseThrow();
        garden.setAgeingSpeedForTests(0.0F);
        // A controlled, safe five-cell household matching the guided feeding control's real engine setup.
        // Existing prepared beds may vary; three physical reserve beds are deliberate and declared.
        var dry = colony.nest().getGardens(level).stream().map(room -> room.room().stream()
                        .filter(level::isEmptyBlock)
                        .filter(cell -> level.getBlockState(cell.below()).isCollisionShapeFullBlock(level, cell.below()))
                        .filter(cell -> AbstractAntEntity.shelteredAt(level, colony, cell)).toList())
                .filter(cells -> cells.size() >= 5).findFirst().orElseThrow();
        for (var bed : dry.subList(0, 3)) {
            h.assertTrue(colony.food().depositSeed(level, bed), "could not prepare a physical nodule reserve");
            level.setBlockAndUpdate(bed, level.getBlockState(bed).setValue(FungusCombBlock.NODULES, 3));
        }
        place(nurse, dry.get(4));
        nurse.setOnGround(true);
        List<TermiteSoldierEntity> guards = new ArrayList<>();
        for (int x : new int[] {-2, 2}) for (int z : new int[] {5, 7}) {
            var type = z == 5 ? SavannaEntities.TERMITE_MAJOR_SOLDIER.get() : SavannaEntities.TERMITE_MINOR_SOLDIER.get();
            var guard = type.create(level);
            guard.joinColony(colony);
            guard.setLastFed(level.getGameTime());
            guard.setGrownUpAt(level.getGameTime() - 100000);
            place(guard, p.offset(x, 0, z));
            h.assertTrue(level.addFreshEntity(guard), "could not put a native guard in the fixture");
            guards.add(guard);
        }
        AntLarvaEntity[] larva = {null};
        long[] nursed = {-1}, leftAt = {-1}, rightAt = {-1}, footAt = {-1}, cropNearYoung = {-1};
        boolean[] drummed = {false}, careRunning = {false};
        // Guide task selection only, exactly as the native G6 feeding control does: competing royal
        // errands can consume the whole incident overlap. The real goal still picks its own bed,
        // claims the actual dependent, walks, takes a visible nodule and performs physical delivery.
        var care = new FeedLarvaGoal(nurse);
        var reached = new HashMap<UUID, BlockPos>();
        h.runAfterDelay(5, () -> {
            var player = h.makeMockPlayer(GameType.SURVIVAL);
            place(player, origin.south(3));
            player.setShiftKeyDown(true);
            alarm.footsteps(level, player);
            h.assertTrue(alarm.isCalm(level) && raid.incidents().isEmpty(), "sneaking raised a breach");
            player.setShiftKeyDown(false);
            alarm.footsteps(level, player);
            h.assertTrue(alarm.worst(level) == Alarm.Kind.FELT && !alarm.anyKeptIn(level) && raid.incidents().isEmpty(),
                    "a real local footsteps hook incorrectly starts a defense incident");
            footAt[0] = h.getTick();
        });
        h.runAfterDelay(20, () -> {
            h.assertTrue(drummed[0], "no guard used the existing visible drum in response to footsteps alone");
            breach(h, raid, left);
            leftAt[0] = h.getTick();
            h.assertTrue(raid.incidents().size() == 1
                    && !alarm.keepsIn(level, right) && !alarm.keepsIn(level, colony.nest().getHomeChamber(level).center()),
                    "first registered branch blocked its neighbour or royal room: " + raid.incidents());
        });
        h.runAfterDelay(60, () -> {
            breach(h, raid, right);
            rightAt[0] = h.getTick();
            h.assertTrue(raid.incidents().size() == 2 && alarm.keepsIn(level, left) && alarm.keepsIn(level, right),
                    "nearby branches were combined or their real territory was missed: " + raid.incidents());
            var at = dry.get(3);
            h.assertTrue(!alarm.keepsIn(level, at) && !alarm.keepsIn(level, nurse.blockPosition())
                    && !nurse.hasFullMandibles(), "safe nurse has no clean starting errand");
            larva[0] = colony.brood().spawnLarva(level, at.getX() + 0.5, at.getY(), at.getZ() + 0.5);
            larva[0].setLastFed(level.getGameTime());
            h.assertTrue(larva[0].getFed() == 0 && colony.nurseFood().available(level) >= 3,
                    "expected real stored food and a hungry dependent");
            nurse.forgetGoalsForFilm();
            nurse.setNoAi(false);
        });
        h.onEachTick(() -> {
            if (footAt[0] >= 0 && leftAt[0] < 0) drummed[0] |= guards.stream().anyMatch(TermiteSoldierEntity::isDrumming);
            if (rightAt[0] < 0) return;
            if (careRunning[0] && !care.canContinueToUse()) {
                care.stop();
                careRunning[0] = false;
            }
            if (!careRunning[0] && care.canUse()) {
                care.start();
                careRunning[0] = true;
            }
            if (careRunning[0]) care.tick();
            var incidents = raid.incidents();
            var byCell = new HashMap<BlockPos, UUID>();
            var posts = new HashMap<BlockPos, UUID>();
            for (var guard : guards) {
                var task = alarm.taskFor(level, guard);
                if (task == null || task.drumOnArrival() || !List.of(left, right).contains(task.guard())) continue;
                h.assertTrue(byCell.put(task.cell(), guard.getUUID()) == null, "two incidents share a guard post");
                h.assertTrue(incidents.stream().noneMatch(i -> i.stand().equals(task.cell()) || i.plug().equals(task.cell())),
                        "guard assignment obstructs an active work face");
                h.assertTrue(new LevelCellMap(level, guard).channelSides(task.cell()) == 0,
                        "assigned a guard inside a worker-only channel");
                if (guard.blockPosition().equals(task.cell()) && !guard.isClimbing()) {
                    posts.put(task.guard(), guard.getUUID());
                    reached.put(guard.getUUID(), task.guard());
                }
            }
            if (larva[0] != null && nurse.isFoodInCrop() && nurse.isCarryingBread()
                    && nurse.distanceToSqr(larva[0]) <= 4 && careRunning[0]) {
                cropNearYoung[0] = h.getTick();
            }
            if (larva[0] != null && larva[0].getFed() > 0 && nursed[0] < 0) {
                h.assertTrue(incidents.size() == 2 && alarm.keepsIn(level, left) && alarm.keepsIn(level, right)
                        && AbstractAntEntity.shelteredAt(level, colony, larva[0].blockPosition()) && cropNearYoung[0] >= rightAt[0],
                        "no witnessed native safe meal from the named nurse while both incidents remained live");
                nursed[0] = h.getTick();
            }
            if (h.getTick() % 100 == 0) SavannaMod.LOGGER.info(
                    "[p7-posts] sample={} nursed={} cropNear={} nurseCell={} nativeCareRunning={} goal={} failed={} "
                            + "stock={} crop={} larva={} wants={} sight={} assigned={} physical={} incidents={}",
                    h.getTick(), nursed[0], cropNearYoung[0], nurse.blockPosition(), careRunning[0],
                    nurse.getNavigator().getGoal(), nurse.getNavigator().whyNoWay(), colony.nurseFood().available(level),
                    nurse.isFoodInCrop(), larva[0].blockPosition(), larva[0].wantsFood(),
                    nurse.hasLineOfSight(larva[0]), byCell, posts, incidents);
            if (posts.size() != 2 || nursed[0] < rightAt[0] || !drummed[0]) return;
            var rightGuard = posts.get(right);
            // Inject only the alarm-layer notification for this assertion. Actual reopening is a separate test.
            alarm.phase7Clear(incidents.stream().filter(i -> i.breach().equals(left)).findFirst().orElseThrow().incident());
            h.assertTrue(guards.stream().filter(g -> g.getUUID().equals(rightGuard))
                            .anyMatch(g -> alarm.taskFor(level, g) != null && alarm.taskFor(level, g).guard().equals(right))
                            && alarm.felt(level).stream().noneMatch(f -> f.kind() == Alarm.Kind.BREACH && f.at().equals(left)),
                    "releasing one local response cleared/displaced the other");
            SavannaMod.LOGGER.info("[p7-posts] t={} leftAt={} rightAt={} visibleDrum={} posted={} nursedAt={} larva={} uuidNurse={} reached={}",
                    h.getTick(), leftAt[0], rightAt[0], drummed[0], posts, nursed[0], larva[0].getUUID(), nurse.getUUID(), reached);
            h.succeed();
        });
    }

    @GameTest(template = "arena", timeoutTicks = 180, skyAccess = true, batch = "phase7_physical_probe")
    public static void phase7SealWorkRejectsCargoAndRemoteFace(GameTestHelper h) {
        var level = h.getLevel();
        var origin = h.absolutePos(new BlockPos(27, 14, 26));
        var colony = marked(h, origin);
        var c = colony.nest().getShaftBottom(level);
        branch(level, colony, c, 2);
        var stand = c.offset(2, 0, 6);
        var plug = stand.south();
        var minor = SavannaEntities.TERMITE_WORKER.get().create(level);
        minor.restoreWorkerForm(colony, false);
        minor.joinColony(colony);
        minor.setNoAi(true);
        place(minor, stand.north());
        h.assertTrue(level.addFreshEntity(minor), "could not add prepared helper");
        h.runAfterDelay(5, () -> {
            // A floor contact is an explicit fixture setup, backed by an actual loaded native floor.
            // A no-AI mob freshly placed at integer Y does not establish this naturally.
            var map = new LevelCellMap(level, minor);
            h.assertTrue(minor.blockPosition().equals(stand.north())
                    && com.antcolonies.nav.Foothold.floor(minor.blockPosition()).isValid(map)
                    && colony.nest().isInside(level, minor.blockPosition()), "prepared helper has no exact native floor");
            minor.setOnGround(true);
            var allowed = (java.util.function.Predicate<TermiteWorkerEntity>) w -> w == minor;
            var load = colony.food().harvestedPiece().copy();
            minor.setCarriedSeed(load);
            h.assertTrue(Phase7SealWork.choose(level, colony, stand, plug, allowed) == null
                    && minor.getCarriedSeed().getCount() == 1 && level.getBlockState(plug).isAir(),
                    "candidate probe borrowed a carried fragment or placed remotely");
            minor.setCarriedSeed(net.minecraft.world.item.ItemStack.EMPTY);
            h.assertTrue(Phase7SealWork.choose(level, colony, stand, plug, allowed) == minor,
                    "reachable prepared minor not found");
            h.assertTrue(!Phase7SealWork.canStand(level, colony, stand.north(3), plug, minor)
                    && level.getBlockState(plug).isAir() && minor.getNavigator().isDone(),
                    "candidate-only probe moved a worker or edited the plug");
            level.setBlockAndUpdate(stand, Blocks.STONE.defaultBlockState());
            h.assertTrue(Phase7SealWork.choose(level, colony, stand, plug, allowed) == null
                    && level.getBlockState(plug).isAir(), "filled work face was accepted");
            SavannaMod.LOGGER.info("[p7-posts] work stand={} plug={} helper={} cargo rejection and side-effect-free route probe confirmed",
                    stand, plug, minor.getUUID());
            h.succeed();
        });
    }

    @GameTest(template = "arena", timeoutTicks = 2000, skyAccess = true, batch = "phase7_escort_recovery")
    public static void phase7EscortPhysicallyReturnsAndResumesNormalBeat(GameTestHelper h) {
        var level = h.getLevel();
        var origin = h.absolutePos(new BlockPos(27, 14, 26));
        var colony = marked(h, origin);
        var raid = colony.part(SavannaParts.RAID_DEFENCE).orElseThrow();
        var alarm = colony.part(SavannaParts.ALARM).orElseThrow();
        var patrols = colony.part(SavannaParts.SOLDIERS).orElseThrow();
        var arm = colony.foragingHoles().tunnels(level).get(1); // other arm gets first ordinary covered-day beat
        var cells = arm.tunnel();
        int edge = cells.size() - 1;
        h.assertTrue(edge >= 7, "prepared arm must have a real work face and inside route");
        var plug = cells.get(edge - 4);
        var stand = cells.get(edge - 5);
        var inside = cells.subList(0, edge - 4);
        var outside = cells.get(edge - 1);
        var workers = TestIsolation.insectsOf(level, colony, TermiteWorkerEntity.class);
        var nursery = colony.nest().getHomeChamber(level).center();
        workers.forEach(w -> {
            w.setNoAi(true);
            place(w, nursery);
            w.setCarriedSeed(colony.food().harvestedPiece().copy()); // unavailable as seal helpers
        });
        colony.getQueen(level).setNoAi(true);
        colony.getKing(level).setNoAi(true);
        var helper = SavannaEntities.TERMITE_WORKER.get().create(level);
        helper.restoreWorkerForm(colony, false);
        helper.joinColony(colony);
        helper.setLastAte(level.getGameTime());
        helper.setNoAi(true);
        place(helper, stand);
        helper.setOnGround(true);
        h.assertTrue(level.addFreshEntity(helper), "cannot add actual nest-side worker");
        var escort = SavannaEntities.TERMITE_MINOR_SOLDIER.get().create(level);
        escort.joinColony(colony);
        escort.setLastFed(level.getGameTime());
        escort.setGrownUpAt(level.getGameTime() - 100000);
        escort.setNoAi(true);
        place(escort, outside);
        escort.setOnGround(true);
        h.assertTrue(level.addFreshEntity(escort), "cannot add actual outside escort");
        var id = escort.getUUID();
        long[] tick = {-1, -1, -1};
        var positions = new java.util.LinkedHashSet<BlockPos>();
        h.runAfterDelay(5, () -> breach(h, raid, cells.getLast()));
        h.onEachTick(() -> {
            if (h.getTick() < 5) return;
            h.assertTrue(level.getEntity(id) == escort && escort.isAlive(), "escort identity lost");
            var incident = raid.incidents().stream().filter(i -> i.plug().equals(plug)).findFirst().orElse(null);
            if (incident != null && id.equals(incident.helper())) h.fail("escort somehow assigned a worker's task");
            if (incident != null && helper.getUUID().equals(incident.helper())) helper.setNoAi(false);
            if (tick[0] < 0 && incident != null && incident.state() == RaidDefence.IncidentState.SEALED) {
                h.assertTrue(raid.isShutOut(id) && incident.soldiersOutside().contains(id)
                        && escort.blockPosition().equals(outside) && !level.getBlockState(plug).isAir(),
                        "worker closure lost the actual trapped escort");
                tick[0] = h.getTick();
                helper.setNoAi(true);
                helper.setOnGround(true);
            }
            if (tick[0] >= 0 && tick[1] < 0 && incident != null && incident.state() == RaidDefence.IncidentState.REOPENED) {
                h.assertTrue(escort.blockPosition().equals(outside) && level.getBlockState(plug).isAir()
                        && incident.soldiersOutside().contains(id) && !raid.isShutOut(id) && alarm.taskFor(level, escort) == null,
                        "physical reopening moved, deleted or left an obsolete task on the escort");
                tick[1] = h.getTick();
                helper.setNoAi(true);
                // Start the ordinary covered-day routine only after the actual quiet, night-gated reopen.
                TestClock.still(h, 9.0);
                escort.setNoAi(false);
            }
            if (tick[1] < 0) return;
            if (h.getTick() % 2 == 0) positions.add(escort.blockPosition());
            boolean recovered = (inside.contains(escort.blockPosition())
                    || colony.nest().getAllRoomCells(level).contains(escort.blockPosition()))
                    && !raid.keepsPhysical(id);
            if (tick[2] < 0 && recovered) {
                tick[2] = h.getTick();
                // This disposable observation enclosure roofs the actual surface mouths with glass.
                // Leave the original entrance positions and floor, but uncover the tiny mouth cells
                // needed to step up to normal outdoor sentry posts before resuming the night routine.
                for (var originalArm : colony.foragingHoles().tunnels(level)) {
                    var roof = originalArm.hole().above(2);
                    if (level.getBlockState(roof).is(Blocks.GLASS)) level.removeBlock(roof, false);
                }
                colony.nest().waysChanged();
                TestClock.still(h, 0.0); // start ordinary night escorting with the usual priorities
            }
            var post = patrols.beatOf(level, escort);
            if (h.getTick() % 100 == 0) SavannaMod.LOGGER.info(
                    "[p7-escort] t={} seal/open/return={}/{}/{} escort={} place={} route={} post={} outdoors={} goals={} recoveryRecord={}",
                    h.getTick(), tick[0], tick[1], tick[2], id, escort.blockPosition().subtract(origin),
                    escort.getNavigator().getRoute(), post, patrols.outsidePosts(level), escort.runningGoals(), incident);
            if (tick[2] >= 0 && post != null
                    && (post.kind() == Soldiers.Kind.WAY_OUT || post.kind() == Soldiers.Kind.TRAIL)
                    && TermiteSoldierTests.offItsBeat(escort, post) == null) {
                h.assertTrue(positions.size() >= 3 && tick[2] > tick[1] && level.getBlockState(plug).isAir(),
                        "escort did not physically walk before resuming ordinary watch");
                SavannaMod.LOGGER.info("[p7-escort] same={} sealed={} reopened={} returned={} ordinaryPost={} t={} actualCells={}",
                        id, tick[0], tick[1], tick[2], post, h.getTick(), positions.size());
                h.succeed();
            }
        });
    }

    private static Colony marked(GameTestHelper h, BlockPos origin) {
        var level = h.getLevel();
        level.getServer().tickRateManager().setTickRate(2000.0F);
        TestClock.still(h, 0.0);
        var colony = ColonyManager.get(level).getColony(TermiteForkScene.start(level, origin));
        FoodCycle.enable(colony);
        Phase7Trial.enable(colony, Phase7Trial.Layout.TWO_ROUTE);
        colony.random().setSeed(42L);
        colony.setHungerOn(true);
        colony.population().setOnForTests(false);
        return colony;
    }

    private static BlockPos branch(ServerLevel level, Colony colony, BlockPos root, int x) {
        List<BlockPos> cells = new ArrayList<>();
        for (int z = 3; z <= 11; z++) {
            var at = root.offset(x, 0, z);
            cells.add(at);
            level.setBlockAndUpdate(at, Blocks.AIR.defaultBlockState());
            level.setBlockAndUpdate(at.above(), Blocks.STONE.defaultBlockState());
            level.setBlockAndUpdate(at.below(), Blocks.STONE.defaultBlockState());
        }
        BlockPos end = cells.getLast();
        var mouth = end.above(2);
        var food = mouth.south();
        level.setBlockAndUpdate(food, Blocks.HAY_BLOCK.defaultBlockState());
        colony.nest().foodWays().addNewTunnelForTests(new FoodWays.NewTunnel(
                new NestPlan.ForagingTunnel(cells, mouth, Direction.SOUTH), food, List.copyOf(cells.subList(6, cells.size()))));
        colony.nest().waysChanged();
        return end;
    }

    private static void breach(GameTestHelper h, RaidDefence raid, BlockPos at) {
        var level = h.getLevel();
        level.removeBlock(at.above(), false);
        var raider = SavannaEntities.MATABELE_MAJOR.get().create(level);
        raider.keepOutOfColonies();
        place(raider, at.above());
        raid.brokenOpen(level, at, raider);
    }

    private static void place(Entity body, BlockPos at) {
        body.moveTo(Vec3.atBottomCenterOf(at));
    }
}
