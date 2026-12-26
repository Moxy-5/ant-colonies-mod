package com.antcolonies.savanna.gametest;

import java.util.List;

import com.antcolonies.gametest.TestAnts;
import com.antcolonies.gametest.TestWatch;
import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.entity.DriverAnt;
import com.antcolonies.savanna.entity.DriverAntEntity.Build;
import com.antcolonies.savanna.registry.SavannaEntities;
import com.antcolonies.savanna.registry.SavannaItems;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.common.DeferredSpawnEggItem;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** The driver ants' bodies (docs/plans/driver-ants-game, part 1): what could break without the user seeing it. */
@GameTestHolder(SavannaMod.MODID)
@PrefixGameTestTemplate(false)
public class DriverAntTests {
    /** Each spawn egg gives its ant, she rolls a length her build allows, and a save and load gives the same length back. */
    @GameTest(template = "arena", timeoutTicks = 200, skyAccess = true)
    public static void driverAntsHatchFromTheirEggsAndKeepTheirSizeOverASave(GameTestHelper helper) {
        helper.setBlock(3, 0, 3, Blocks.DIRT);
        List<DeferredSpawnEggItem> eggs = List.of(SavannaItems.DRIVER_ANT_SMALL_SPAWN_EGG.get(), SavannaItems.DRIVER_ANT_MEDIUM_SPAWN_EGG.get(),
                SavannaItems.DRIVER_ANT_SOLDIER_SPAWN_EGG.get(), SavannaItems.DRIVER_ANT_QUEEN_SPAWN_EGG.get());
        List<DriverAnt> ants = eggs.stream().map(egg -> {
            Entity ant = egg.getType(egg.getDefaultInstance()).spawn(helper.getLevel(), helper.absolutePos(new BlockPos(3, 1, 3)), MobSpawnType.SPAWN_EGG);
            helper.assertTrue(ant instanceof DriverAnt, egg + " gave " + ant);
            return (DriverAnt) ant;
        }).toList();
        helper.runAfterDelay(20, () -> {
            for (DriverAnt ant : ants) {
                float length = ant.getLengthMm();
                helper.assertTrue(length > 0.0F, ant + " has no length");
                helper.assertTrue(Math.abs(ant.bodyLength() * 30.0 - length) < 0.01, ant + " is " + length + " mm but drawn "
                        + ant.bodyLength() * 30.0);
                CompoundTag saved = new CompoundTag();
                helper.assertTrue(ant.saveAsPassenger(saved), ant + " is not saved");
                ant.discard();
                Entity back = EntityType.create(saved, helper.getLevel()).orElseThrow();
                helper.assertTrue(helper.getLevel().addFreshEntity(back), "not put back: " + back);
                helper.runAfterDelay(20, () -> {
                    DriverAnt again = (DriverAnt) back;
                    helper.assertTrue(again.isAlive() && again.getLengthMm() == length && Math.abs(again.bodyLength() * 30.0 - length) < 0.01,
                            again + " was " + length + " mm, came back " + again.getLengthMm() + ", drawn " + again.bodyLength() * 30.0);
                });
            }
        });
        helper.runAfterDelay(60, helper::succeed);
    }

    /** Struck by a player on open ground (a blow that throws her into the air), she lands and runs off, at least two blocks away from the player. */
    @GameTest(template = "arena", timeoutTicks = 300, skyAccess = true)
    public static void aStruckDriverAntRunsOffOnceSheLands(GameTestHelper helper) {
        for (int x = 0; x < 16; x++) {
            for (int z = 0; z < 16; z++) {
                helper.setBlock(x, 0, z, Blocks.DIRT);
            }
        }
        DriverAnt ant = TestAnts.loneWithAMind(helper, SavannaEntities.DRIVER_ANT_SOLDIER.get(), 4, 1, 8);
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        player.moveTo(ant.getX() - 1.5, ant.getY(), ant.getZ());
        helper.runAfterDelay(5, () -> {
            helper.assertTrue(ant.hurt(helper.getLevel().damageSources().playerAttack(player), 1.0F), "the blow did not land");
            helper.assertTrue(ant.getDeltaMovement().y > 0.1, "the blow did not throw her");
        });
        // she strolls by herself too, but not that fast: 60 ticks at her walk are under 2 blocks
        helper.runAfterDelay(65, () -> {
            double gone = ant.position().distanceTo(player.position()) - 1.5;
            helper.assertTrue(gone >= 2.0, "only " + gone + " blocks away 3 seconds after the blow");
            helper.succeed();
        });
    }

    /** The smallest, a medium one, the longest soldier and the queen walk up a pillar 3 blocks tall, over its top and down again. */
    @GameTest(template = "arena", timeoutTicks = 3600, skyAccess = true)
    public static void driverAntsOfEverySizeClimbAPillarAndComeDown(GameTestHelper helper) {
        for (int x = 0; x < 13; x++) {
            for (int z = 0; z < 16; z++) {
                helper.setBlock(x, 0, z, Blocks.DIRT);
            }
        }
        Climb[] climbs = {new Climb(helper, SavannaEntities.DRIVER_ANT_SMALL.get(), Build.SMALL.shortest, 2),
                new Climb(helper, SavannaEntities.DRIVER_ANT_MEDIUM.get(), Build.MEDIUM.commonest, 6),
                new Climb(helper, SavannaEntities.DRIVER_ANT_SOLDIER.get(), Build.SOLDIER.longest, 10),
                new Climb(helper, SavannaEntities.DRIVER_ANT_QUEEN.get(), 0.0F, 14)};
        helper.onEachTick(() -> {
            for (Climb climb : climbs) {
                climb.tick(helper);
            }
        });
        helper.succeedWhen(() -> {
            for (Climb climb : climbs) {
                helper.assertTrue(climb.phase == 3, climb.ant + " is still climbing, phase " + climb.phase);
            }
        });
    }

    /** One ant in her own lane: to the pillar's top, then down its far side. */
    private static final class Climb {
        final DriverAnt ant;
        final BlockPos top;
        final BlockPos beyond;
        int phase;

        Climb(GameTestHelper helper, EntityType<? extends DriverAnt> type, float mm, int lane) {
            for (int y = 1; y <= 3; y++) {
                helper.setBlock(6, y, lane, Blocks.STONE);
            }
            ant = TestAnts.lone(helper, type, 4, 1, lane);
            if (mm > 0.0F) {
                ant.setLengthMm(mm);
            }
            TestWatch.watch(helper, ant, false);
            top = helper.absolutePos(new BlockPos(6, 4, lane));
            beyond = helper.absolutePos(new BlockPos(8, 1, lane));
        }

        void tick(GameTestHelper helper) {
            if (phase == 0 && helper.getTick() >= 10) {
                helper.assertTrue(ant.getNavigator().moveTo(top, 1.0), "no route up for " + ant);
                phase = 1;
            } else if (phase == 1 && ant.getNavigator().isDone()) {
                helper.assertTrue(!ant.getNavigator().hasFailed() && ant.blockPosition().equals(top), ant + " did not get onto the top");
                helper.assertTrue(ant.getNavigator().moveTo(beyond, 1.0), "no route down for " + ant);
                phase = 2;
            } else if (phase == 2 && ant.getNavigator().isDone()) {
                helper.assertTrue(!ant.getNavigator().hasFailed() && ant.blockPosition().equals(beyond), ant + " did not get down");
                phase = 3;
            }
        }
    }
}
