package com.antcolonies.savanna.gametest;

import java.util.Comparator;
import java.util.List;
import java.util.UUID;

import com.antcolonies.colony.Colony;
import com.antcolonies.colony.ColonyManager;
import com.antcolonies.gametest.TestClock;
import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.colony.FoodCycle;
import com.antcolonies.savanna.colony.RaidDefence;
import com.antcolonies.savanna.colony.SavannaParts;
import com.antcolonies.savanna.entity.MatabeleEntity;
import com.antcolonies.savanna.entity.TermiteWorkerEntity;
import com.antcolonies.savanna.registry.SavannaEntities;
import com.antcolonies.savanna.sandbox.TermiteForkScene;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Tests of the inherited trial, without the Phase 7 marker. Positions, initial load and breach stimulus are prepared. */
@GameTestHolder(SavannaMod.MODID)
@PrefixGameTestTemplate(false)
public final class Phase7RetreatBaselineTests {
    private record Scene(Colony colony, RaidDefence raid, BlockPos breach, BlockPos plug, BlockPos stand,
            TermiteWorkerEntity helper, TermiteWorkerEntity carrier, TermiteWorkerEntity spare, long stored, int markedLayers) {
        RaidDefence reload() {
            return Colony.load(colony.save()).part(SavannaParts.RAID_DEFENCE).orElseThrow();
        }

        void jawStillOwnsLoad(GameTestHelper h) {
            h.assertTrue(carrier.isAlive() && carrier.getCarriedSeed().getCount() == 1
                    && ItemStack.isSameItemSameComponents(carrier.getCarriedSeed(), colony.food().harvestedPiece())
                    && colony.ledger().store() == stored
                    && colony.part(SavannaParts.FUNGUS_GARDEN).orElseThrow().harvestLayers() == markedLayers,
                    "retreat changed the carrier or credited its load");
        }
    }

    @GameTest(template = "arena", timeoutTicks = 160, skyAccess = true, batch = "phase7_baseline_retreat")
    public static void phase7BaselineStoppedAndStaleArrival(GameTestHelper h) {
        var s = scene(h);
        var worker = s.carrier;
        var assigned = s.raid.retreatFor(worker.getUUID());
        var outside = worker.blockPosition();
        h.runAfterDelay(5, () -> {
            // A real block obstructs the way; why the movement goal stopped is immaterial to cleanup.
            h.getLevel().setBlockAndUpdate(s.plug, net.minecraft.world.level.block.Blocks.STONE.defaultBlockState());
            s.raid.retreatStopped(worker.getUUID());
            h.assertTrue(assigned.equals(s.raid.retreatFor(worker.getUUID())), "stop removed the inherited trial assignment");
            h.assertTrue(!s.raid.reachedRetreat(worker, assigned), "accepted the correct destination from the wrong cell");
            h.assertTrue(!s.raid.reachedRetreat(worker, outside), "accepted physical presence at a stale destination");
            s.jawStillOwnsLoad(h);
            SavannaMod.LOGGER.info("[p7-retreat-baseline] stop/stale carrier={} at={} target={} jaw=1 credited=0",
                    worker.getUUID(), outside, assigned);
            h.succeed();
        });
    }

    @GameTest(template = "arena", timeoutTicks = 440, skyAccess = true, batch = "phase7_baseline_missing_helper")
    public static void phase7BaselineLostPluggerStaysOpen(GameTestHelper h) {
        var s = scene(h);
        s.helper.discard(); // administrative absence fixture, not evidence of a combat death
        place(s.carrier, s.raid.retreatFor(s.carrier.getUUID()));
        h.assertTrue(s.raid.reachedRetreat(s.carrier, s.carrier.blockPosition()), "marked carrier did not clear its assignment");
        place(s.spare, s.stand); // physically available but no replacement path in the inherited implementation
        h.runAfterDelay(300, () -> {
            h.assertTrue(s.spare.isAlive() && s.stand.equals(s.spare.blockPosition()), "spare left its prepared stand");
            h.assertTrue(h.getLevel().getBlockState(s.plug).isAir() && s.raid.seals().isEmpty(),
                    "inherited trial conjured a remote seal for a missing helper");
            h.assertTrue(s.raid.retreatFor(s.spare.getUUID()) == null
                    && s.raid.plannedSealNear(s.breach) != null, "unexpected inherited replacement or early expiry");
            s.jawStillOwnsLoad(h);
            SavannaMod.LOGGER.info("[p7-retreat-baseline] helper={} missing, spare={} unassigned at {}, face={} remains open tick={}",
                    s.helper.getUUID(), s.spare.getUUID(), s.stand, s.plug, h.getTick());
            h.succeed();
        });
    }

    @GameTest(template = "arena", timeoutTicks = 160, skyAccess = true, batch = "phase7_baseline_pending")
    public static void phase7BaselinePendingRetreatRoundTrip(GameTestHelper h) {
        var s = scene(h);
        var loaded = s.reload(); // NBT round trip only; fresh-world replay is separate.
        h.assertTrue(s.plug.equals(loaded.plannedSealNear(s.breach))
                && s.stand.equals(loaded.retreatFor(s.helper.getUUID()))
                && s.raid.retreatFor(s.carrier.getUUID()).equals(loaded.retreatFor(s.carrier.getUUID()))
                && loaded.seals().isEmpty(), "pending destination, helper or open face lost in inherited save");
        s.jawStillOwnsLoad(h);
        SavannaMod.LOGGER.info("[p7-retreat-baseline] NBT pending carrier={} helper={} stand={} face={}",
                s.carrier.getUUID(), s.helper.getUUID(), s.stand, s.plug);
        h.succeed();
    }

    @GameTest(template = "arena", timeoutTicks = 160, skyAccess = true, batch = "phase7_baseline_shared_worker")
    public static void phase7BaselineSharedWorker(GameTestHelper h) {
        var s = scene(h);
        // Synthetic overlapping OLD assignments model a shared UUID (not two observed breaches).
        var tag = s.colony.save();
        var rows = tag.getList("raidSeals", Tag.TAG_COMPOUND);
        h.assertTrue(rows.size() == 1, "missing inherited pending row");
        var second = rows.getCompound(0).copy();
        var other = s.stand.offset(0, 0, 4);
        second.put("deeper", NbtUtils.writeBlockPos(other));
        second.put("at", NbtUtils.writeBlockPos(s.breach.south(4)));
        second.put("plug", NbtUtils.writeBlockPos(s.plug.south(4)));
        rows.add(second);
        var loaded = Colony.load(tag).part(SavannaParts.RAID_DEFENCE).orElseThrow();
        var worker = s.carrier;
        BlockPos first = loaded.retreatFor(worker.getUUID());
        place(worker, first);
        h.assertTrue(loaded.reachedRetreat(worker, first) && other.equals(loaded.retreatFor(worker.getUUID())),
                "clearing the first assignment erased the valid second one");
        h.assertTrue(!loaded.reachedRetreat(worker, other) && other.equals(loaded.retreatFor(worker.getUUID())),
                "credited the second destination without movement");
        place(worker, other);
        h.assertTrue(loaded.reachedRetreat(worker, other) && !loaded.reachedRetreat(worker, other),
                "second arrival was lost or credited twice");
        s.jawStillOwnsLoad(h);
        SavannaMod.LOGGER.info("[p7-retreat-baseline] staged shared older assignment carrier={} old={} next={}; no duplicate arrival",
                worker.getUUID(), first, other);
        h.succeed();
    }

    @GameTest(template = "arena", timeoutTicks = 160, skyAccess = true, batch = "phase7_baseline_sealed_save")
    public static void phase7BaselineSealedEscortRecord(GameTestHelper h) {
        var s = scene(h);
        var level = h.getLevel();
        var escort = SavannaEntities.TERMITE_MINOR_SOLDIER.get().create(level);
        if (escort == null) throw new IllegalStateException("fixture unavailable");
        escort.joinColony(s.colony);
        escort.setNoAi(true);
        place(escort, s.breach);
        h.assertTrue(level.addFreshEntity(escort), "escort could not join");
        place(s.helper, s.stand);
        place(s.carrier, s.raid.retreatFor(s.carrier.getUUID()));
        h.assertTrue(s.raid.reachedRetreat(s.carrier, s.carrier.blockPosition()), "carrier did not clear its assignment");
        h.succeedWhen(() -> {
            h.assertTrue(s.raid.seals().contains(s.plug) && s.raid.isShutOut(escort.getUUID()),
                    "waiting for inherited trial plug and outside escort");
            var loaded = s.reload();
            h.assertTrue(loaded.seals().contains(s.plug) && !loaded.isShutOut(escort.getUUID()),
                    "the inherited format did not show the sealed-escort persistence gap");
            s.jawStillOwnsLoad(h);
            SavannaMod.LOGGER.info("[p7-retreat-baseline] sealed={} live outside={} in memory, absent from inherited NBT",
                    s.plug, escort.getUUID());
        });
    }

    private static Scene scene(GameTestHelper h) {
        TestClock.still(h, 0.0);
        var level = h.getLevel();
        BlockPos origin = h.absolutePos(new BlockPos(12, 12, 12));
        var manager = ColonyManager.get(level);
        var colony = manager.getColony(TermiteForkScene.start(level, origin));
        h.assertTrue(colony != null, "fixture failed to make the inherited fork");
        FoodCycle.enable(colony); // Phase 5 mark belongs to this actual prepared cargo, not a counted credit.
        colony.setRainForTests(false);
        colony.population().setOnForTests(false);
        level.getEntitiesOfClass(TermiteWorkerEntity.class, new AABB(origin).inflate(12),
                worker -> colony.getId().equals(worker.getColonyId())).forEach(worker -> {
                    worker.setNoAi(true);
                    // Fork starts some workers in its arms. Keep unrelated residents at the royal room.
                    place(worker, colony.nest().getHomeChamber(level).center());
                });
        var arm = colony.foragingHoles().tunnels(level).stream()
                .max(Comparator.comparingInt(t -> t.tunnel().size())).orElseThrow();
        List<BlockPos> cells = arm.tunnel();
        int i = cells.size() - 1;
        h.assertTrue(i >= 6, "fixture tunnel cannot fit two destinations");
        BlockPos breach = cells.get(i);
        BlockPos plug = cells.get(i - 4);
        BlockPos stand = cells.get(i - 5);
        var helper = worker(level, colony, cells.get(i - 3));
        var carrier = worker(level, colony, cells.get(i - 2));
        var spare = worker(level, colony, cells.get(Math.max(0, i - 6)));
        carrier.setCarriedSeed(colony.food().harvestedPiece().copy());
        MatabeleEntity ant = SavannaEntities.MATABELE_MAJOR.get().create(level);
        if (ant == null) throw new IllegalStateException("fixture unavailable");
        // Call the inherited listener with a real foe; not a test of the scout or the bite.
        ant.keepOutOfColonies();
        ant.setNoAi(true);
        place(ant, breach.above(2));
        var raid = colony.part(SavannaParts.RAID_DEFENCE).orElseThrow();
        raid.brokenOpen(level, breach, ant);
        h.assertTrue(plug.equals(raid.plannedSealNear(breach)) && stand.equals(raid.retreatFor(helper.getUUID()))
                && raid.retreatFor(carrier.getUUID()) != null
                && raid.retreatFor(spare.getUUID()) == null, "fixture did not create distinct inherited assignments: "
                        + "case " + cells + "; expected plug=" + plug + " stand=" + stand
                        + "; actual plug=" + raid.plannedSealNear(breach)
                        + " helper=" + raid.retreatFor(helper.getUUID()) + " carrier=" + raid.retreatFor(carrier.getUUID())
                        + " spare=" + raid.retreatFor(spare.getUUID()) + " inside="
                        + colony.nest().isInside(level, helper.blockPosition()) + "/"
                        + colony.nest().isInside(level, carrier.blockPosition()) + "/"
                        + colony.nest().isInside(level, spare.blockPosition()));
        return new Scene(colony, raid, breach, plug, stand, helper, carrier, spare, colony.ledger().store(),
                colony.part(SavannaParts.FUNGUS_GARDEN).orElseThrow().harvestLayers());
    }

    private static TermiteWorkerEntity worker(ServerLevel level, Colony colony, BlockPos cell) {
        var w = SavannaEntities.TERMITE_WORKER.get().create(level);
        if (w == null) throw new IllegalStateException("fixture unavailable");
        w.restoreWorkerForm(colony, false);
        w.joinColony(colony);
        w.setNoAi(true);
        place(w, cell);
        if (!level.addFreshEntity(w)) throw new IllegalStateException("worker could not join");
        return w;
    }

    private static void place(net.minecraft.world.entity.Entity w, BlockPos cell) {
        w.moveTo(cell.getX() + .5, cell.getY(), cell.getZ() + .5, 0, 0);
    }
}
