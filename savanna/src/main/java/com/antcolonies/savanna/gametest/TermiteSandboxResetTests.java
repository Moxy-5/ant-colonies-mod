package com.antcolonies.savanna.gametest;

import java.util.UUID;

import com.antcolonies.colony.ColonyManager;
import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.SavannaSpecies;
import com.antcolonies.savanna.colony.DeadMounds;
import com.antcolonies.savanna.entity.TermiteWorkerEntity;
import com.antcolonies.savanna.registry.SavannaItems;
import com.antcolonies.savanna.sandbox.TermiteSandboxExperiments;
import com.antcolonies.savanna.sandbox.TermiteSandboxSession;
import com.antcolonies.savanna.sandbox.TermiteSandboxSession.Kind;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Exercise the same server operations as the player commands, in one disposable arena. */
@GameTestHolder(SavannaMod.MODID)
@PrefixGameTestTemplate(false)
public final class TermiteSandboxResetTests {
    @GameTest(template = "arena", timeoutTicks = 200, skyAccess = true)
    public static void trialFoundingSceneVisitAndSwitch(GameTestHelper h) {
        var level = h.getLevel();
        var manager = ColonyManager.get(level);
        var session = TermiteSandboxSession.get(level);
        var origin = h.absolutePos(new BlockPos(32, 12, 32));
        var marker = origin.west(13);
        level.setBlock(marker, Blocks.EMERALD_BLOCK.defaultBlockState(), 3);
        var other = manager.createColony(SavannaSpecies.MACROTERMES, UUID.randomUUID(), marker);
        var item = new ItemEntity(level, origin.getX(), origin.getY() + 2, origin.getZ(), new ItemStack(Items.DIAMOND));
        h.assertTrue(session.scene() == null, "A scene already owns this dimension");
        try {
            // A legacy pointer and matching ordinary death are not authority to erase this plot.
            var deadId = UUID.randomUUID();
            var dead = DeadMounds.get(level);
            var legacy = session.save(new net.minecraft.nbt.CompoundTag(), level.registryAccess());
            legacy.putInt("format", 1);
            legacy.remove("family");
            legacy.putString("kind", "fork");
            legacy.putUUID("colony", deadId);
            legacy.putLong("origin", origin.asLong());
            var oldSite = new TermiteSandboxSession.Scene(deadId, origin);
            legacy.putLong("min", oldSite.min().asLong());
            legacy.putLong("max", oldSite.max().asLong());
            var old = TermiteSandboxSession.load(legacy, level.registryAccess());
            h.assertTrue(oldSite.equals(old.scene()), "Legacy fork record was not read");
            level.setBlock(origin, Blocks.DIAMOND_BLOCK.defaultBlockState(), 3);
            try {
                dead.died(level, deadId, origin);
                refused(h, () -> old.clearForReset(level));
                h.assertTrue(level.getBlockState(origin).is(Blocks.DIAMOND_BLOCK) && dead.get(deadId) != null,
                        "A legacy ID authorized erasure of an unrelated dead colony");
            } finally {
                dead.forgetForTests(deadId);
                level.setBlock(origin, Blocks.AIR.defaultBlockState(), 3);
            }
            var site = session.build(level, origin, Kind.FOUNDING);
            var colony = session.colony(level);
            h.assertTrue(colony != null && site.kind() == Kind.FOUNDING && session.visit(level, Kind.FOUNDING).equals(site)
                    && session.status(level).contains("workers 0") && session.status(level).contains(site.colonyId().toString()),
                    "Visit or status did not identify the new founding scene");
            var record = session.save(new net.minecraft.nbt.CompoundTag(), level.registryAccess());
            var restored = TermiteSandboxSession.load(record, level.registryAccess());
            h.assertTrue(restored.visit(level, Kind.FOUNDING).equals(site) && restored.colony(level) == colony,
                    "Saving and loading the session lost the active founders");
            record.putString("kind", "fork");
            var forged = TermiteSandboxSession.load(record, level.registryAccess());
            refused(h, () -> forged.visit(level, Kind.FORK));
            refused(h, () -> forged.clearForReset(level));
            refused(h, () -> session.visit(level, Kind.FORK));
            refused(h, () -> session.build(level, origin, Kind.FORK));
            refused(h, () -> TermiteSandboxExperiments.route(level, true, true));
            refused(h, () -> TermiteSandboxExperiments.removeFood(level, false));
            refused(h, () -> TermiteSandboxExperiments.alarm(level, true));
            h.assertTrue(level.isEmptyBlock(site.route(true)) && session.colony(level) == colony, "Wrong scene was edited");
            h.assertTrue(level.addFreshEntity(item), "could not add unrelated item");
            var queen = colony.getQueen(level);
            level.setBlock(site.max(), Blocks.CHEST.defaultBlockState(), 3);
            refused(h, () -> session.clearForReset(level));
            h.assertTrue(session.colony(level) == colony && queen.isAlive(), "unsafe reset discarded the queen");
            level.setBlock(site.max(), Blocks.AIR.defaultBlockState(), 3);
            manager.removeColony(site.colonyId());
            refused(h, () -> session.clearForReset(level));
            refused(h, () -> session.visit(level, Kind.FOUNDING));
            manager.replaceForTests(colony);
            var next = session.build(level, session.clearForReset(level), Kind.FORK);
            h.assertTrue(queen.isRemoved() && manager.getColony(site.colonyId()) == null
                    && session.visit(level, Kind.FORK).equals(next) && level.getBlockState(next.patch(true)).is(Blocks.HAY_BLOCK),
                    "Failed to return to fork");
            refused(h, () -> session.visit(level, Kind.FOUNDING));
            var replacement = session.build(level, session.clearForReset(level), Kind.FOUNDING);
            h.assertTrue(replacement.kind() == Kind.FOUNDING && session.colony(level).getCount(TermiteWorkerEntity.CASTE) == 0
                    && manager.getColony(next.colonyId()) == null && manager.getColony(other.getId()) == other
                    && !item.isRemoved() && level.getBlockState(marker).is(Blocks.EMERALD_BLOCK), "Unsafe scene switch");
        } finally {
            item.discard();
            manager.removeColony(other.getId());
            if (session.scene() != null) session.clearForReset(level);
        }
        h.succeed();
    }

    @GameTest(template = "arena", timeoutTicks = 200, skyAccess = true)
    public static void sandboxForkReset(GameTestHelper h) {
        var level = h.getLevel();
        var session = TermiteSandboxSession.get(level);
        var manager = ColonyManager.get(level);
        BlockPos origin = h.absolutePos(new BlockPos(32, 12, 32));
        BlockPos marker = origin.west(18);
        h.assertTrue(session.scene() == null, "a scene already owns the test dimension");
        level.setBlock(marker, Blocks.EMERALD_BLOCK.defaultBlockState(), 3);
        level.setBlock(origin, Blocks.DIAMOND_BLOCK.defaultBlockState(), 3);
        refused(h, () -> session.build(level, origin));
        h.assertTrue(session.scene() == null && level.getBlockState(origin).is(Blocks.DIAMOND_BLOCK),
                "build overwrote occupied space");
        level.setBlock(origin, Blocks.AIR.defaultBlockState(), 3);

        var other = manager.createColony(SavannaSpecies.MACROTERMES, UUID.randomUUID(), marker);
        var item = new ItemEntity(level, origin.getX() + 0.5, origin.getY() + 3, origin.getZ() + 0.5,
                new ItemStack(Items.DIAMOND));
        try {
            var first = session.build(level, origin);
            var colony = session.colony(level);
            h.assertTrue(colony != null && first.colonyId().equals(colony.getId()), "wrong trial");
            refused(h, () -> session.build(level, origin));
            h.assertTrue(session.scene().equals(first), "duplicate start changed the active trial");
            h.assertTrue(level.addFreshEntity(item), "could not add unrelated item");
            var members = level.getEntitiesOfClass(TermiteWorkerEntity.class,
                    new net.minecraft.world.phys.AABB(origin).inflate(13), w -> first.colonyId().equals(w.getColonyId()));
            h.assertTrue(!members.isEmpty(), "missing worker");
            // Controlled fixture only: a carrier has wandered outside the experiment before reset.
            var carrier = members.get(0);
            carrier.moveTo(marker.getX() + 0.5, marker.getY() + 1, marker.getZ() + 0.5, 0, 0);
            carrier.setCarriedSeed(new ItemStack(SavannaItems.FORAGE.get()));
            for (boolean left : new boolean[] {true, false}) {
                TermiteSandboxExperiments.route(level, left, true);
                h.assertTrue(level.getBlockState(first.route(left)).is(Blocks.RED_CONCRETE), "gate missing");
            }
            TermiteSandboxExperiments.route(level, false, false);
            h.assertTrue(level.isEmptyBlock(first.route(false)), "gate did not reopen");
            TermiteSandboxExperiments.removeFood(level, true);
            h.assertTrue(level.isEmptyBlock(first.patch(true)) && level.getBlockState(first.patch(false)).is(Blocks.HAY_BLOCK),
                    "removing one patch damaged the other");
            h.assertTrue(carrier.isCarryingSeed() && carrier.getCarriedSeed().getCount() == 1, "disruption lost cargo");
            TermiteSandboxExperiments.alarm(level, true);
            h.assertTrue(colony.isAlarmed(level, first.route(true)) && !colony.isAlarmed(level, first.route(false)),
                    "alarm did not isolate the selected arm");

            var corner = first.max();
            level.setBlock(corner, Blocks.CHEST.defaultBlockState(), 3);
            refused(h, () -> session.clearForReset(level));
            h.assertTrue(session.colony(level) == colony && !carrier.isRemoved(), "unsafe reset partly ran");
            level.setBlock(corner, Blocks.AIR.defaultBlockState(), 3);

            // One old load is loose in the lane. A visually identical player item must survive.
            var lane = first.route(false);
            var victim = members.get(1);
            victim.moveTo(lane.getX() + 0.5, lane.getY(), lane.getZ() + 0.5, 0, 0);
            victim.setCarriedSeed(new ItemStack(SavannaItems.FORAGE.get()));
            victim.kill();
            var old = level.getEntitiesOfClass(ItemEntity.class, new net.minecraft.world.phys.AABB(lane).inflate(1),
                    drop -> drop.getItem().is(SavannaItems.FORAGE.get()));
            h.assertTrue(old.size() == 1, "missing carrier drop");
            var playerFood = new ItemEntity(level, lane.getX() + 0.5, lane.getY(), lane.getZ() + 0.5,
                    new ItemStack(SavannaItems.FORAGE.get()));
            h.assertTrue(level.addFreshEntity(playerFood) && !ItemStack.isSameItemSameComponents(
                    old.getFirst().getItem(), playerFood.getItem()), "old cargo could merge with player food");
            var second = session.build(level, session.clearForReset(level));
            h.assertTrue(old.getFirst().isRemoved() && playerFood.isAlive(), "reset confused old cargo with player food");
            playerFood.discard();
            h.assertTrue(session.colony(level).food().findSeed(level, lane, java.util.Set.of()) == null,
                    "replacement can gather old cargo");
            h.assertTrue(!second.colonyId().equals(first.colonyId()) && manager.getColony(first.colonyId()) == null
                    && carrier.isRemoved() && session.colony(level) != null, "reset left an old trial or worker");
            h.assertTrue(level.getBlockState(second.patch(true)).is(Blocks.HAY_BLOCK)
                    && level.isEmptyBlock(second.route(true)), "damage persisted across reset");
            var third = session.build(level, session.clearForReset(level));
            h.assertTrue(manager.getColony(second.colonyId()) == null && session.colony(level) != null
                    && third.origin().equals(origin), "second reset lost the site");
            h.assertTrue(manager.getColony(other.getId()) == other && !item.isRemoved()
                    && level.getBlockState(marker).is(Blocks.EMERALD_BLOCK), "reset erased another owner");
        } finally {
            item.discard();
            manager.removeColony(other.getId());
            if (session.scene() != null) session.clearForReset(level);
        }
        h.succeed();
    }

    private static void refused(GameTestHelper h, Runnable operation) {
        try {
            operation.run();
        } catch (IllegalStateException expected) {
            return;
        }
        h.fail("an unsafe sandbox operation was allowed");
    }
}
