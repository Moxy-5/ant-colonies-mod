package com.antcolonies.savanna.gametest;

import java.util.List;

import com.antcolonies.colony.Colony;
import com.antcolonies.colony.ColonyManager;
import com.antcolonies.entity.AbstractAntEntity;
import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.colony.SavannaParts;
import com.antcolonies.savanna.entity.TermiteSoldierEntity.Rank;
import com.antcolonies.savanna.entity.TermiteWorkerEntity;
import com.antcolonies.savanna.registry.SavannaEntities;
import com.antcolonies.savanna.registry.SavannaItems;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.jetbrains.annotations.Nullable;

/** Exercise the actual legs with scripted destinations. No worker-only mound channels. */
@GameTestHolder(SavannaMod.MODID)
@PrefixGameTestTemplate(false)
public class TermitePassageTests {
    @GameTest(template = "arena", timeoutTicks = 2400, skyAccess = true)
    public static void trialPassageWorkers(GameTestHelper h) {
        passage(h, false, null);
    }

    @GameTest(template = "arena", timeoutTicks = 2400, skyAccess = true)
    public static void trialPassageMinorWithMinorSoldier(GameTestHelper h) {
        passage(h, false, Rank.MINOR);
    }

    @GameTest(template = "arena", timeoutTicks = 2400, skyAccess = true)
    public static void trialPassageMinorWithMajorSoldier(GameTestHelper h) {
        passage(h, false, Rank.MAJOR);
    }

    @GameTest(template = "arena", timeoutTicks = 2400, skyAccess = true)
    public static void trialPassageMajorWithMinorSoldier(GameTestHelper h) {
        passage(h, true, Rank.MINOR);
    }

    @GameTest(template = "arena", timeoutTicks = 2400, skyAccess = true)
    public static void trialPassageMajorWithMajorSoldier(GameTestHelper h) {
        passage(h, true, Rank.MAJOR);
    }

    private static TermiteWorkerEntity carrier(ServerLevel level, Colony c, boolean major) {
        var w = SavannaEntities.TERMITE_WORKER.get().create(level);
        w.restoreWorkerForm(c, major);
        w.joinColony(c);
        w.setCarriedSeed(new ItemStack(SavannaItems.FORAGE.get()));
        return w;
    }

    private static void place(ServerLevel level, AbstractAntEntity ant, BlockPos at) {
        ant.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, 0, 0);
        ant.removeFreeWill();
        level.addFreshEntity(ant);
    }

    private static void passage(GameTestHelper h, boolean major, @Nullable Rank rank) {
        var level = h.getLevel();
        Runnable[] check = {() -> {}};
        h.onEachTick(() -> check[0].run());
        TermiteScenes.colony(h, List.of(), original -> {
            var tag = original.save();
            tag.putInt(Colony.VERSION_KEY, SavannaParts.TERMITE_TRIAL);
            var c = Colony.load(tag);
            ColonyManager.get(level).replaceForTests(c);
            c.population().setOnForTests(false);
            c.setHungerOn(false);
            // U-shaped passage above the mound. Opposing traffic meets on the long leg.
            var along = rank == Rank.MAJOR ? Direction.SOUTH : Direction.EAST;
            var across = along.getClockWise();
            var origin = c.getCenter().above(8).relative(along, -7).relative(across, -2);
            var left = origin.relative(across, 4);
            var right = left.relative(along, 14);
            for (int x = -1; x <= 15; x++) for (int z = -1; z <= 5; z++) {
                var p = origin.relative(along, x).relative(across, z);
                boolean open = x >= 0 && x <= 14 && z >= 0 && z <= 4 && (z == 0 || x == 0 || x == 14);
                level.setBlock(p.below(), Blocks.STONE.defaultBlockState(), 3);
                level.setBlock(p, (open ? Blocks.AIR : Blocks.STONE).defaultBlockState(), 3);
                level.setBlock(p.above(), Blocks.STONE.defaultBlockState(), 3);
            }
            var a = carrier(level, c, major);
            AbstractAntEntity b;
            if (rank == null) b = carrier(level, c, true);
            else {
                var soldier = (rank == Rank.MINOR ? SavannaEntities.TERMITE_MINOR_SOLDIER
                        : SavannaEntities.TERMITE_MAJOR_SOLDIER).get().create(level);
                soldier.joinColony(c);
                b = soldier;
            }
            place(level, a, left);
            place(level, b, right);
            var label = along + " " + a.workerForm() + "/" + (rank == null ? "MAJOR worker" : rank + " soldier");
            long start = h.getTick() + 10;
            check[0] = new Runnable() {
                int legs, overlaps;
                boolean walking, crossed;
                double closest = Double.MAX_VALUE;

                public void run() {
                    if (h.getTick() < start) return;
                    boolean forward = legs % 2 == 0;
                    var goalA = forward ? right : left;
                    var goalB = forward ? left : right;
                    for (var ant : List.of(a, b)) {
                        h.assertTrue(ant.isAlive() && ant.getHealth() == ant.getMaxHealth()
                                && ant.blockPosition().getY() == origin.getY() && level.noCollision(ant),
                                label + " damaged or clipped at " + ant.position());
                        if (ant instanceof TermiteWorkerEntity w)
                            h.assertTrue(w.secondWorkerForm() == (w == b || major) && w.isCarryingSeed()
                                    && w.getCarriedSeed().is(SavannaItems.FORAGE.get()) && w.getCarriedSeed().getCount() == 1,
                                    label + " changed form or cargo");
                        else h.assertTrue(!ant.isCarrying(), "soldier took cargo");
                    }
                    h.assertTrue(c.food().getFood() == 0 && c.ledger().store() == 0, "false delivery");
                    if (!walking) {
                        h.assertTrue(a.getNavigator().moveTo(goalA, 1.0) && b.getNavigator().moveTo(goalB, 1.0),
                                label + " no route");
                        walking = true;
                    }
                    closest = Math.min(closest, a.distanceTo(b));
                    if (a.getBoundingBox().intersects(b.getBoundingBox())) overlaps++;
                    double gap = along == Direction.EAST ? b.getX() - a.getX() : b.getZ() - a.getZ();
                    if (!crossed && (forward ? gap <= 0 : gap >= 0)) {
                        h.assertTrue(a.blockPosition().get(across.getAxis()) == origin.get(across.getAxis())
                                && b.blockPosition().get(across.getAxis()) == origin.get(across.getAxis()),
                                label + " missed head-on pass");
                        crossed = true;
                    }
                    if (!a.getNavigator().isDone() || !b.getNavigator().isDone()) return;
                    h.assertTrue(crossed && !a.getNavigator().hasFailed() && !b.getNavigator().hasFailed()
                            && a.blockPosition().equals(goalA) && b.blockPosition().equals(goalB),
                            label + " stalled at " + a.position() + " / " + b.position());
                    legs++;
                    walking = crossed = false;
                    if (legs == 4) {
                        SavannaMod.LOGGER.info("[passage] {} ticks={} passes={} widths={}/{} closest={} overlapTicks={}",
                                label, h.getTick() - start, legs, a.getBbWidth(), b.getBbWidth(), closest, overlaps);
                        h.assertTrue(overlaps == 0, label + " overlapping bodies on " + overlaps + " ticks");
                        h.succeed();
                    }
                }
            };
        });
    }
}
