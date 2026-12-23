package com.antcolonies.savanna.gametest;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import com.antcolonies.colony.Colony;
import com.antcolonies.colony.ColonyManager;
import com.antcolonies.colony.FoodStore;
import com.antcolonies.gametest.TestClock;
import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.block.MoundSoil;
import com.antcolonies.savanna.colony.FoodCycle;
import com.antcolonies.savanna.colony.Phase7Trial;
import com.antcolonies.savanna.colony.RaidDefence;
import com.antcolonies.savanna.colony.RaidDefence.IncidentState;
import com.antcolonies.savanna.colony.RaidDefence.IncidentView;
import com.antcolonies.savanna.colony.RaidDefence.Outcome;
import com.antcolonies.savanna.colony.RaidDefence.Role;
import com.antcolonies.savanna.colony.SavannaParts;
import com.antcolonies.savanna.entity.MatabeleEntity;
import com.antcolonies.savanna.entity.TermiteWorkerEntity;
import com.antcolonies.savanna.entity.goal.RetreatGoal;
import com.antcolonies.savanna.registry.SavannaEntities;
import com.antcolonies.savanna.sandbox.TermiteForkScene;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.ai.goal.WrappedGoal;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Controlled local incident cases; actual walking/placement, but the real-foe breach stimulus is staged. */
@GameTestHolder(SavannaMod.MODID)
@PrefixGameTestTemplate(false)
public final class Phase7PhysicalRetreatTests {
    record Branch(BlockPos at, BlockPos plug, BlockPos stand, BlockPos deeper, BlockPos outside, BlockPos next) {}
    record Fixture(Colony colony, RaidDefence raid, MatabeleEntity foe, List<Branch> branches,
            List<TermiteWorkerEntity> untouched) {
        IncidentView incident(GameTestHelper h, Branch arm) {
            return raid.incidents().stream().filter(v -> arm.plug.equals(v.incident())).findFirst()
                    .orElseThrow(() -> new IllegalStateException("No active incident at " + arm.plug + ": " + raid.incidents()));
        }

        void open(GameTestHelper h, Branch arm) {
            raid.brokenOpen(h.getLevel(), arm.at, foe);
            h.assertTrue(incident(h, arm).state() == IncidentState.OPEN, "branch not open");
        }

        void claim(GameTestHelper h, TermiteWorkerEntity worker, Branch arm) {
            var task = raid.retreatTask(worker.getUUID(), h.getLevel().getGameTime());
            h.assertTrue(task != null && task.role() == Role.RETREAT && task.incident().equals(arm.plug),
                    "wrong retreat assignment: " + task + " for " + worker.getUUID() + " " + raid.incidents());
        }
    }

    @GameTest(template = "arena", skyAccess = true, timeoutTicks = 500, batch = "phase7_local_retreat")
    public static void phase7PhysicalInterruptionAndLocalRenewal(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        var f = fixture(h);
        var a = f.branches.get(0);
        var b = f.branches.get(1);
        var one = worker(level, f.colony, a.outside, true, true);
        var two = worker(level, f.colony, b.outside, true, true);
        var garden = f.colony.part(SavannaParts.FUNGUS_GARDEN).orElseThrow();
        int before = garden.harvestLayers();
        f.open(h, a);
        f.open(h, b);
        f.claim(h, one, a);
        f.claim(h, two, b);
        long otherAlarm = f.incident(h, b).lastFoe();
        var old = f.raid.retreatTask(one.getUUID(), level.getGameTime());
        long[] interrupted = {-1};
        boolean[] released = {false};
        one.setNoAi(false);
        h.onEachTick(() -> {
            if (interrupted[0] < 0) {
                var goal = one.goalSelector.getAvailableGoals().stream().filter(WrappedGoal::isRunning)
                        .filter(wrapped -> wrapped.getGoal() instanceof RetreatGoal).findFirst();
                if (goal.isEmpty()) return;
                h.assertTrue(!a.deeper.equals(one.blockPosition()), "already sheltered before obstruction");
                level.setBlockAndUpdate(a.plug, Blocks.STONE.defaultBlockState());
                goal.get().stop(); // exercise the real movement goal cleanup, not clean completion
                interrupted[0] = h.getTick();
                f.open(h, a);
                h.assertTrue(f.incident(h, a).lastFoe() > otherAlarm && f.incident(h, b).lastFoe() == otherAlarm,
                        "one renewal affected the other breach");
                h.assertTrue(!f.raid.reachedRetreat(one, old), "stopped/stale token counted as arrival");
                return;
            }
            if (!released[0]) {
                h.assertTrue(f.raid.keepsPhysical(one.getUUID()) && f.raid.keepsPhysical(two.getUUID()),
                        "interruption lost an active body");
                h.assertTrue(one.isCarryingSeed() && garden.harvestLayers() == before,
                        "blocked retreat credited or moved the cargo");
                h.assertTrue(f.incident(h, a).state() == IncidentState.OPEN
                        && f.incident(h, b).state() == IncidentState.OPEN, "wrong or remotely closed branch");
                if (h.getTick() - interrupted[0] >= 55) {
                    level.setBlockAndUpdate(a.plug, Blocks.AIR.defaultBlockState());
                    f.colony.nest().waysChanged();
                    released[0] = true;
                }
                return;
            }
            var view = f.incident(h, a).workers().stream().filter(w -> w.worker().equals(one.getUUID())).findFirst().orElseThrow();
            if (view.outcome() != Outcome.SHELTERED) return;
            h.assertTrue(a.deeper.equals(view.lastCell()) && one.isCarryingSeed() && garden.harvestLayers() == before,
                    "did not retain the same marked cargo through physical arrival");
            f.claim(h, two, b);
            SavannaMod.LOGGER.info("[p7-test] interruption t={} actual arrival={} one={} two={} cleared={} other={}",
                    interrupted[0], h.getTick(), one.getUUID(), two.getUUID(), a.plug, b.plug);
            h.succeed();
        });
    }

    @GameTest(template = "arena", skyAccess = true, timeoutTicks = 200, batch = "phase71_repeat")
    public static void phase71RepeatBiteReleasesHelper(GameTestHelper h) {
        var level = h.getLevel();
        var f = fixture(h);
        var arm = f.branches.getFirst();
        var helper = worker(level, f.colony, arm.stand, false, true);
        f.open(h, arm);
        h.onEachTick(() -> {
            if (!helper.getUUID().equals(f.incident(h, arm).helper())) return;
            helper.moveTo(arm.outside.getX() + .5, arm.outside.getY(), arm.outside.getZ() + .5);
            f.open(h, arm);
            f.claim(h, helper, arm);
            h.assertTrue(f.incident(h, arm).helper() == null, "retreat retained the work lease");
            var saved = f.colony.save();
            var copy = Colony.load(saved);
            h.assertTrue(copy.part(SavannaParts.RAID_DEFENCE).orElseThrow().retreatTask(helper.getUUID(),
                    level.getGameTime()) != null, "lost retreat on load");
            h.assertTrue(!copy.part(SavannaParts.ALARM).orElseThrow().isCalm(level), "lost local alarm");
            var rows = new net.minecraft.nbt.ListTag();
            rows.add(saved);
            var second = saved.copy();
            second.putString("testMarker", "second");
            rows.add(second);
            var root = new net.minecraft.nbt.CompoundTag();
            root.put("colonies", rows);
            var read = com.antcolonies.colony.ColonyManager.loadForTests(root);
            h.assertTrue(read.unreadCount() == 2 && read.getColony(f.colony.getId()) == null
                    && read.unreadIn(new AABB(f.colony.getCenter()))
                    && rows.equals(read.save(new net.minecraft.nbt.CompoundTag(), level.registryAccess()).get("colonies")),
                    "ambiguous records must both survive and protect the site");
            h.succeed();
        });
    }

    @GameTest(template = "arena", skyAccess = true, timeoutTicks = 490, batch = "phase7_plugger_replacement")
    public static void phase7PhysicalMissingHelperIsReplaced(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        var f = fixture(h);
        var a = f.branches.getFirst();
        var initial = worker(level, f.colony, a.stand, false, true);
        var replacement = worker(level, f.colony, a.deeper, false, true);
        var carrier = worker(level, f.colony, a.outside, true, true);
        int before = f.colony.part(SavannaParts.FUNGUS_GARDEN).orElseThrow().harvestLayers();
        f.open(h, a);
        f.claim(h, carrier, a);
        long[] left = {-1};
        h.runAtTickTime(480, () -> h.fail("missing helper outcome: " + f.raid.incidents() + " initial="
                + initial.blockPosition() + "/" + initial.onGround() + " replacement=" + replacement.blockPosition()
                + "/" + replacement.onGround() + " native check=" + com.antcolonies.savanna.colony.Phase7SealWork.canStand(
                        level, f.colony, a.stand, a.plug, replacement)
                + " available=" + com.antcolonies.savanna.colony.Phase7SealWork.choose(
                        level, f.colony, a.stand, a.plug, w -> !f.raid.keepsPhysical(w.getUUID()))));
        h.onEachTick(() -> {
            var view = f.incident(h, a);
            if (left[0] < 0) {
                if (view.helper() == null) return;
                h.assertTrue(view.helper().equals(initial.getUUID()), "wrong initial helper " + view.helper());
                initial.discard(); // absence/lease expiry, not a reported death
                left[0] = h.getTick();
                carrier.paralyseForTests(); // staged actual paralysis, not a proof of a Matabele strike
                carrier.paralyseForTests(); // repeating the callback cannot release another item
                // Isolate sealing. A refuse trip would remove the downed subject before the lease expires.
                replacement.goalSelector.removeAllGoals(g -> g instanceof com.antcolonies.entity.goal.CarryCorpseGoal);
                replacement.setNoAi(false);
                return;
            }
            if (view.state() != IncidentState.SEALED) {
                h.assertTrue(level.getBlockState(a.plug).isAir(), "non-owned block wrote the closure");
                return;
            }
            var outside = view.workers().stream().filter(w -> w.worker().equals(carrier.getUUID())).findFirst().orElseThrow();
            int drops = level.getEntitiesOfClass(ItemEntity.class, new AABB(a.outside).inflate(2),
                    item -> f.colony.getId().equals(FoodStore.plotOwner(item.getItem())))
                    .stream().mapToInt(item -> item.getItem().getCount()).sum();
            h.assertTrue(drops == 1 && !carrier.isCarryingSeed()
                    && f.colony.part(SavannaParts.FUNGUS_GARDEN).orElseThrow().harvestLayers() == before,
                    "paralysis did not release one owned loose item without deposit: " + drops);
            h.assertTrue(h.getTick() > left[0] + 50 && level.getBlockState(a.plug).is(f.colony.profile().nest().plugState().getBlock())
                    && a.stand.equals(replacement.blockPosition()) && carrier.isAlive() && carrier.isDowned()
                    && a.outside.equals(carrier.blockPosition())
                    && outside.outcome() == Outcome.STRANDED && f.raid.keepsPhysical(carrier.getUUID()),
                    "closure did not follow replacement walk or displaced the stranded worker: " + view);
            SavannaMod.LOGGER.info("[p7-test] helper absent t={} replacement={} sealed t={} stand={} plug={} survivor={}",
                    left[0], replacement.getUUID(), h.getTick(), a.stand, a.plug, carrier.getUUID());
            h.succeed();
        });
    }

    @GameTest(template = "arena", skyAccess = true, timeoutTicks = 760, batch = "phase7_without_helper")
    public static void phase7PhysicalNoHelperExpiresOpen(GameTestHelper h) {
        var f = fixture(h);
        var a = f.branches.getFirst();
        var level = h.getLevel();
        var carrier = worker(level, f.colony, a.outside, true, true);
        f.open(h,a);
        f.claim(h, carrier, a);
        h.onEachTick(() -> {
            // No nearby worker can accept the work face. Neither timeout nor this held carrier can create soil.
            h.assertTrue(level.getBlockState(a.plug).isAir() && !f.raid.seals().contains(a.plug)
                    && carrier.isAlive() && carrier.isCarryingSeed() && a.outside.equals(carrier.blockPosition()),
                    "a deadline fabricated closure, lost a survivor or spent its forage");
            if (f.raid.incidents().isEmpty()) {
                h.assertTrue(h.getTick() > 600 && !f.raid.keepsPhysical(carrier.getUUID()),
                        "open incident/worker lease expired too early or partly");
                SavannaMod.LOGGER.info("[p7-test] empty helper set expired open t={} face={} unchanged carrier={}",
                        h.getTick(), a.plug, carrier.getUUID());
                h.succeed();
            }
        });
    }

    @GameTest(template = "arena", skyAccess = true, timeoutTicks = 1300, batch = "phase7_weathered_plug")
    public static void phase7PhysicalWeatheredPlugReopens(GameTestHelper h) {
        var f = fixture(h);
        var a = f.branches.get(0);
        var b = f.branches.get(1);
        var level = h.getLevel();
        var worker = worker(level, f.colony, a.deeper, false, true);
        var spare = worker(level, f.colony, a.stand, false, true);
        var time = new long[]{-1L, -1L};
        var escort = SavannaEntities.TERMITE_MINOR_SOLDIER.get().create(level);
        if (escort == null) throw new IllegalStateException("escort fixture unavailable");
        escort.joinColony(f.colony);
        escort.setNoAi(true);
        place(escort, a.outside);
        h.assertTrue(level.addFreshEntity(escort), "escort could not join");
        // Separate foreign obstruction: neither arm may treat it as its packed soil.
        level.setBlockAndUpdate(b.plug, Blocks.BRICKS.defaultBlockState());
        f.open(h, a);
        f.open(h, b);
        h.onEachTick(() -> {
            var view = f.incident(h, a);
            h.assertTrue(level.getBlockState(b.plug).is(Blocks.BRICKS), "clearing A removed a foreign block at B");
            if (view.helper() != null) {
                if (view.helper().equals(worker.getUUID())) worker.setNoAi(false);
                else if (view.helper().equals(spare.getUUID())) spare.setNoAi(false);
                else h.fail("unexpected physical helper " + view.helper());
            }
            if (time[0] < 0 && view.state() == IncidentState.SEALED) {
                h.assertTrue(view.soldiersOutside().contains(escort.getUUID()), "seal failed to retain actual escort");
                var random = RandomSource.create(42);
                for (int i = 0; i < 1000 && level.getBlockState(a.plug).getValue(MoundSoil.AGE) < 1; i++)
                    MoundSoil.age(level.getBlockState(a.plug), level, a.plug, random);
                h.assertTrue(level.getBlockState(a.plug).getValue(MoundSoil.AGE) >= 1,
                        "the actual worker-placed plug did not weather");
                time[0] = h.getTick();
                time[1] = view.lastFoe();
                worker.setNoAi(true);
                spare.setNoAi(true);
            } else if (time[0] >= 0 && view.state() == IncidentState.REOPENED) {
                h.assertTrue(level.getGameTime() - time[1] >= 600 && level.getBlockState(a.plug).isAir()
                        && (a.stand.equals(worker.blockPosition()) || a.stand.equals(spare.blockPosition())),
                        "weathered plug lost ownership or was removed without a real timely worker");
                h.assertTrue(f.raid.keepsPhysical(escort.getUUID()) && a.outside.equals(escort.blockPosition()),
                        "reopening deleted or moved the still-outside escort");
                f.open(h, a); // immediate real-foe stimulus after recovery, before the escort can return
                h.assertTrue(f.incident(h, a).soldiersOutside().contains(escort.getUUID()) && f.raid.keepsPhysical(escort.getUUID()),
                        "re-bite dropped the still-outside escort identity");
                SavannaMod.LOGGER.info("[p7-test] physical plug was weathered at t={}, removed by worker at stand={} t={}; re-bite kept escort {} and foreign face {} remains",
                        time[0], a.stand, h.getTick(), escort.getUUID(), b.plug);
                h.succeed();
            }
        });
    }

    @GameTest(template = "arena", skyAccess = true, timeoutTicks = 210, batch = "phase7_stale_work_face")
    public static void phase7PhysicalStaleHelperCannotCommit(GameTestHelper h) {
        var f = fixture(h);
        var a = f.branches.getFirst();
        var level = h.getLevel();
        var helper = worker(level, f.colony, a.stand, false, true);
        f.open(h, a);
        RaidDefence.RetreatTask[] saved = {null};
        long[] blockedAt = {-1L};
        h.onEachTick(() -> {
            if (saved[0] == null) {
                saved[0] = f.raid.retreatTask(helper.getUUID(), level.getGameTime());
                if (saved[0] == null) return;
                h.assertTrue(saved[0].role() == Role.SEAL, "wrong reserved task");
                level.setBlockAndUpdate(a.stand, Blocks.BRICKS.defaultBlockState());
                blockedAt[0] = h.getTick();
                return;
            }
            if (h.getTick() - blockedAt[0] < 30) return;
            h.assertTrue(!f.raid.taskCurrent(helper.getUUID(), saved[0], level.getGameTime())
                    && !f.raid.reachedRetreat(helper, saved[0]) && f.incident(h, a).helper() == null
                    && level.getBlockState(a.stand).is(Blocks.BRICKS) && level.getBlockState(a.plug).isAir(),
                    "stale claim survived a terrain change or fabricated closure");
            SavannaMod.LOGGER.info("[p7-test] changed work face t={} invalidated helper={} and left plug={} open",
                    blockedAt[0], helper.getUUID(), a.plug);
            h.succeed();
        });
    }

    @GameTest(template = "arena", skyAccess = true, timeoutTicks = 590, batch = "phase7_alternate_shelter")
    public static void phase7PhysicalRequiresActualShelter(GameTestHelper h) {
        var f = fixture(h);
        var a = f.branches.getFirst();
        var level = h.getLevel();
        var worker = worker(level, f.colony, a.outside, true, true);
        f.open(h, a);
        var old = f.raid.retreatTask(worker.getUUID(), level.getGameTime());
        h.assertTrue(old != null && a.deeper.equals(old.destination()), "missing initial shelter task");
        // This staged registered feeding branch deliberately makes the former retreat cell fair prey.
        var arm = f.colony.foragingHoles().tunnels(level).getFirst();
        f.colony.nest().foodWays().addNewTunnelForTests(
                new com.antcolonies.colony.FoodWays.NewTunnel(arm, a.deeper.above(2), List.of(a.deeper)));
        f.colony.nest().waysChanged();
        h.assertTrue(f.colony.nest().isInside(level, a.deeper)
                && !com.antcolonies.entity.AbstractAntEntity.shelteredAt(level, f.colony, a.deeper),
                "fixture did not distinguish inside from actual shelter");
        place(worker, a.deeper);
        h.assertTrue(!f.raid.reachedRetreat(worker, old), "the obsolete exposed destination was accepted as safe");
        place(worker, a.outside); // restore the staged start, then the actual alternate route is walked
        worker.setOnGround(true);
        worker.setNoAi(false);
        h.onEachTick(() -> {
            var row = f.incident(h, a).workers().stream().filter(w -> w.worker().equals(worker.getUUID())).findFirst().orElseThrow();
            if (row.outcome() != Outcome.SHELTERED) return;
            h.assertTrue(!row.lastCell().equals(a.deeper) && worker.isCarryingSeed()
                    && com.antcolonies.entity.AbstractAntEntity.shelteredAt(level, f.colony, row.lastCell()),
                    "alternate did not lead to real shelter with the same jaw load");
            SavannaMod.LOGGER.info("[p7-test] old inside-but-exposed={} denied; real alternate={} worker={} t={}",
                    a.deeper, row.lastCell(), worker.getUUID(), h.getTick());
            h.succeed();
        });
    }

    static Fixture fixture(GameTestHelper h) {
        TestClock.still(h, 0.0);
        return fixture(h, h.absolutePos(new BlockPos(12, 12, 12)));
    }

    static Fixture fixture(GameTestHelper h, BlockPos origin) {
        ServerLevel level = h.getLevel();
        var c = ColonyManager.get(level).getColony(TermiteForkScene.start(level, origin));
        if (c == null) throw new IllegalStateException("trial fixture unavailable");
        FoodCycle.enable(c);
        Phase7Trial.enable(c, Phase7Trial.Layout.TWO_ROUTE);
        c.setRainForTests(false);
        c.population().setOnForTests(false);
        var royal = c.nest().getHomeChamber(level).center();
        var workers = level.getEntitiesOfClass(TermiteWorkerEntity.class, new AABB(origin).inflate(12),
                worker -> c.getId().equals(worker.getColonyId()));
        for (var w : workers) {
            w.setNoAi(true);
            place(w, royal);
            // Not eligible to pack; carrying a marked item is not a source of soil or stock.
            w.setCarriedSeed(c.food().harvestedPiece().copy());
        }
        var branches = new ArrayList<Branch>();
        for (var arm : c.foragingHoles().tunnels(level)) {
            var cells = arm.tunnel();
            int i = cells.size() - 1;
            h.assertTrue(i >= 6, "insufficient prepared tunnel length");
            branches.add(new Branch(cells.get(i), cells.get(i - 4), cells.get(i - 5), cells.get(Math.max(0, i - 7)),
                    cells.get(i - 1), cells.get(i - 3)));
        }
        h.assertTrue(branches.size() == 2, "expected two inherited routes");
        var ant = SavannaEntities.MATABELE_MAJOR.get().create(level);
        if (ant == null) throw new IllegalStateException("Matabele fixture unavailable");
        ant.keepOutOfColonies();
        ant.setNoAi(true);
        place(ant, origin.above(2));
        return new Fixture(c, c.part(SavannaParts.RAID_DEFENCE).orElseThrow(), ant, branches, workers);
    }

    static TermiteWorkerEntity worker(ServerLevel level, Colony colony, BlockPos cell, boolean loaded, boolean held) {
        var w = SavannaEntities.TERMITE_WORKER.get().create(level);
        if (w == null) throw new IllegalStateException("worker fixture unavailable");
        w.restoreWorkerForm(colony, false);
        w.joinColony(colony);
        w.setNoAi(held);
        place(w, cell);
        w.setOnGround(true); // fixture stands on the real dug tunnel floor, even before its first physics tick
        if (loaded) w.setCarriedSeed(colony.food().harvestedPiece().copy());
        if (!level.addFreshEntity(w)) throw new IllegalStateException("worker could not join");
        return w;
    }

    static void place(Entity w, BlockPos cell) {
        w.moveTo(cell.getX() + .5, cell.getY(), cell.getZ() + .5, 0, 0);
    }

    @GameTest(template = "arena", timeoutTicks = 400, skyAccess = true)
    public static void phase7HelperSearchContinuesPastBlockedMinors(GameTestHelper h) {
        var level = h.getLevel();
        var f = fixture(h);
        var a = f.branches.getFirst();
        var blocked = f.branches.getLast().stand();
        for (var d : net.minecraft.core.Direction.values()) {
            level.setBlockAndUpdate(blocked.relative(d), Blocks.STONE.defaultBlockState());
        }
        var trapped = new ArrayList<TermiteWorkerEntity>();
        for (int i = 0; i < 9; i++) trapped.add(worker(level, f.colony, blocked, false, true));
        for (var x : trapped) x.setGrownUpAt(level.getGameTime() - 210000);
        var available = SavannaEntities.TERMITE_WORKER.get().create(level);
        available.restoreWorkerForm(f.colony, true);
        available.joinColony(f.colony);
        available.setNoAi(true);
        place(available, a.deeper);
        available.setOnGround(true);
        h.assertTrue(level.addFreshEntity(available), "Failed to place major");
        var best = com.antcolonies.savanna.colony.Phase7SealWork.choose(level, f.colony, a.stand, a.plug, w -> w == available);
        h.assertTrue(best == available, "Major not independently reachable");
        trapped.removeIf(x -> x.hasRole(com.antcolonies.colony.ColonyRole.NURSE));
        h.assertTrue(trapped.size() >= 4 && f.colony.nest().isInside(level,blocked), "Invalid trap fixture " + trapped.size() + " inside " + f.colony.nest().isInside(level,blocked));
        var four = trapped.subList(0, 4);
        for (var excluded : four) {
            var withThree = com.antcolonies.savanna.colony.Phase7SealWork.choose(level, f.colony, a.stand, a.plug, w -> w == available || (four.contains(w) && w != excluded));
            h.assertTrue(withThree == available, "Major not chosen after excluding one minor");
        }
        var search = new com.antcolonies.savanna.colony.Phase7SealWork.Search();
        java.util.function.Predicate<TermiteWorkerEntity> pool = w -> w == available || four.contains(w);
        h.assertTrue(com.antcolonies.savanna.colony.Phase7SealWork.choose(level, f.colony, a.stand, a.plug, pool, search) == null,
                "First pass exceeded the four-probe limit");
        h.assertTrue(com.antcolonies.savanna.colony.Phase7SealWork.choose(level, f.colony, a.stand, a.plug, pool, search) == available,
                "Next pass did not reach the available major");
        h.succeed();
    }

    @GameTest(template = "arena", timeoutTicks = 400, skyAccess = true)
    public static void phase7NestmateCollectionIsNotRaidCapture(GameTestHelper h) {
        var level = h.getLevel();
        var f = fixture(h);
        var arm = f.branches.getFirst();
        var collected = worker(level, f.colony, arm.outside, false, true);
        var prey = worker(level, f.colony, arm.outside, false, true);
        f.open(h, arm);
        collected.paralyseForTests();
        prey.paralyseForTests();
        collected.carriedOff(level, false);
        prey.carriedOff(level);
        var observed = f.incident(h, arm).workers();
        h.assertTrue(observed.stream().anyMatch(w -> w.worker().equals(collected.getUUID()) && w.outcome() == Outcome.COLLECTED),
                "Nestmate collection counted as an enemy capture");
        h.assertTrue(observed.stream().anyMatch(w -> w.worker().equals(prey.getUUID()) && w.outcome() == Outcome.CAPTURED),
                "Enemy pickup lost its capture outcome");
        h.succeed();
    }
}
