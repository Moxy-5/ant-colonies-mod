package com.antcolonies.savanna.sandbox;

import java.util.UUID;

import com.antcolonies.colony.AwayLife;
import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.colony.FoodCycle;
import com.antcolonies.savanna.colony.SavannaParts;
import com.antcolonies.savanna.entity.TermiteWorkerEntity;
import com.antcolonies.savanna.registry.SavannaBlocks;
import com.antcolonies.savanna.sandbox.TermiteSandboxSession.Kind;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Prepared scene checks, not evidence that workers pressed a ring or fed the royal pair. */
@GameTestHolder(SavannaMod.MODID)
@PrefixGameTestTemplate(false)
public final class TermiteGrowthSceneTests {
    @GameTest(template = "arena", timeoutTicks = 200, skyAccess = true)
    public static void phase6SandboxMatchedGrowthScenes(GameTestHelper h) {
        var level = h.getLevel();
        var session = TermiteSandboxSession.get(level);
        var origin = h.absolutePos(new BlockPos(32, 14, 32));
        var upper = origin.above(24); // In the growth record only, outside all old scene footprints.
        var outside = origin.east(17).above();
        h.assertTrue(session.scene() == null, "a prior test still owns the scene");
        level.setBlock(outside, Blocks.EMERALD_BLOCK.defaultBlockState(), 3);
        level.setBlock(upper, Blocks.DIAMOND_BLOCK.defaultBlockState(), 3);
        try {
            var fork = session.build(level, origin, Kind.FORK);
            h.assertTrue(fork.max().getY() == origin.getY() + 4, "legacy ownership changed");
            boolean refused = false;
            try {
                session.validateReplacement(level, fork, Kind.GROWTH_CATHEDRAL, null);
            } catch (IllegalStateException expected) {
                refused = true;
            }
            h.assertTrue(refused && session.scene().equals(fork) && session.colony(level) != null
                    && level.getBlockState(upper).is(Blocks.DIAMOND_BLOCK), "growth switch overwrote the unclaimed sky");
            level.setBlock(upper, Blocks.AIR.defaultBlockState(), 3);
            session.validateReplacement(level, fork, Kind.GROWTH_CONTROL, null);
            h.assertTrue(session.clearForReset(level).equals(origin), "reset lost the plot origin");

            String prior = null;
            for (Kind kind : new Kind[]{Kind.GROWTH_CONTROL, Kind.GROWTH_CATHEDRAL}) {
                var scene = session.build(level, origin, kind);
                var colony = session.colony(level);
                h.assertTrue(colony != null && colony.getQueen(level) != null && !colony.isFounding()
                        && colony.getCount(TermiteWorkerEntity.CASTE) == 12, "the prepared workforce or royals are missing");
                h.assertTrue(FoodCycle.active(colony) && FoodCycle.acceptedHarvestBroodMeals(colony) == 0, "false harvest credit");
                h.assertTrue(colony.nest().phase6Active() && colony.nest().phase6Seed() == 42
                        && colony.nest().phase6Cathedral() == (kind == Kind.GROWTH_CATHEDRAL), "wrong trial identity");
                var garden = colony.part(SavannaParts.FUNGUS_GARDEN).orElseThrow();
                h.assertTrue(garden.countCombLayers(level) == 2 && garden.available(level) == 6,
                        "the prepared nutrition is not matched");
                int plants = 0;
                for (int x : new int[]{-8, 8}) for (int z = -6; z <= 6; z += 2)
                    if (level.getBlockState(origin.offset(x, 0, z)).is(SavannaBlocks.DRY_GRASS.get())) plants++;
                h.assertTrue(plants == 14, "the matching food supply is not present");
                var status = TermiteGrowthScene.ringStatus(level, origin);
                h.assertTrue(status.equals("ring soil cells 0/8, visible soil layers 0/40; center open")
                        && (prior == null || prior.equals(status)), "a ring was prebuilt: " + status);
                prior = status;
                var tag = session.save(new CompoundTag(), level.registryAccess());
                var tick = level.getGameTime();
                h.assertTrue(TermiteGrowthScene.observe(level, origin, colony, "press").contains("No experimental press")
                        && TermiteGrowthScene.observe(level, origin, colony, "return").contains("not a measured route")
                        && TermiteGrowthScene.observe(level, origin, colony, "link").contains("not a measured path")
                        && TermiteGrowthScene.observe(level, origin, colony, "tip").contains("compact tip checkpoint"),
                        "observation claimed a starting press or route");
                h.assertTrue(tick == level.getGameTime() && status.equals(TermiteGrowthScene.ringStatus(level, origin))
                        && tag.equals(session.save(new CompoundTag(), level.registryAccess())),
                        "read-only observation advanced time or changed the start or save");
                var read = TermiteSandboxSession.load(tag, level.registryAccess());
                h.assertTrue(tag.getInt("format") == 3 && scene.equals(read.scene()) && read.colony(level) == colony,
                        "the new record did not resolve the exact live colony");
                level.setBlock(upper, Blocks.DIAMOND_BLOCK.defaultBlockState(), 3);
                if (kind == Kind.GROWTH_CATHEDRAL) resetDroppedSoil(h, session, origin, scene.colonyId());
                else session.clearForReset(level);
                h.assertTrue(level.isEmptyBlock(upper) && level.getBlockState(outside).is(Blocks.EMERALD_BLOCK),
                        "growth reset failed to clear only its larger owned volume");
            }
        } finally {
            if (session.scene() != null) session.clearForReset(level);
            level.setBlock(upper, Blocks.AIR.defaultBlockState(), 3);
            level.setBlock(outside, Blocks.AIR.defaultBlockState(), 3);
        }
        h.succeed();
    }

    /** Controlled item fixture: equality at the stack level does not imply shared ownership. */
    private static void resetDroppedSoil(GameTestHelper h, TermiteSandboxSession session, BlockPos origin, UUID owner) {
        var level = h.getLevel();
        var owned = dirt(level, origin.above());
        var foreign = dirt(level, origin.above());
        var plain = dirt(level, origin.above());
        var other = UUID.randomUUID(); // Not a live colony here; its orphan tag is still not ours.
        AwayLife.markPhase6Pellet(owned, owner);
        AwayLife.markPhase6Pellet(foreign, other);
        h.assertTrue(ItemStack.isSameItemSameComponents(owned.getItem(), plain.getItem())
                && ItemStack.isSameItemSameComponents(foreign.getItem(), plain.getItem()),
                "drop ownership leaked into otherwise plain dirt stacks");
        // Save/load the same entity data that would be in an unloaded chunk. The GameTest world
        // isn't the dedicated sandbox; exercise the guard's predicate, not a real chunk reload.
        var late = dirt(level, origin.above());
        late.load(owned.saveWithoutId(new CompoundTag()));
        h.assertTrue(owner.equals(AwayLife.phase6PelletOwner(late)) && !session.rejectsRetiredEntity(late),
                "the loose pellet did not persist its current trial owner");
        h.assertTrue(level.addFreshEntity(owned) && level.addFreshEntity(foreign) && level.addFreshEntity(plain),
                "could not add the three matched dirt items");
        try {
            session.clearForReset(level);
            h.assertTrue(owned.isRemoved() && plain.isAlive() && foreign.isAlive()
                    && other.equals(AwayLife.phase6PelletOwner(foreign)), "reset touched foreign or unmarked ground soil");
            h.assertTrue(session.rejectsRetiredEntity(late) && !session.rejectsRetiredEntity(plain)
                    && !session.rejectsRetiredEntity(foreign), "late join confused retired soil with foreign or plain soil");
        } finally {
            foreign.discard();
            plain.discard();
        }
    }

    private static ItemEntity dirt(ServerLevel level, BlockPos at) {
        return new ItemEntity(level, at.getX() + 0.5, at.getY(), at.getZ() + 0.5, new ItemStack(Items.DIRT));
    }
}
