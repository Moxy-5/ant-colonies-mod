package com.antcolonies.savanna.driver.life;

import com.antcolonies.colony.Caste;
import com.antcolonies.colony.Colony;
import com.antcolonies.colony.ColonyManager;
import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.driver.nest.DriverHome;
import com.antcolonies.savanna.driver.nest.DriverPlan;
import com.antcolonies.savanna.entity.DriverAntQueenEntity;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** The driver ants' colony life (docs/plans/driver-ants-game/nest-plan.md, section 9): what could break unseen. */
@GameTestHolder(SavannaMod.MODID)
@PrefixGameTestTemplate(false)
public class DriverLifeTests {
    /** A queen and 20 workers are put down as one colony; saved and loaded it is the same colony, plan and food too. */
    @GameTest(template = "arena", timeoutTicks = 200, skyAccess = true)
    public static void aDriverAntColonyIsOneColonyAndSurvivesASave(GameTestHelper helper) {
        for (int x = 0; x < 16; x++) {
            for (int z = 0; z < 16; z++) {
                helper.setBlock(x, 0, z, Blocks.DIRT);
            }
        }
        DriverPlan plan = new DriverPlan(helper.absolutePos(new BlockPos(8, 1, 8)), Direction.NORTH, 11L, true, 4, 4, helper.absolutePos(new BlockPos(8, 1, 7)));
        Colony colony = DriverColonies.make(helper.getLevel(), Vec3.atBottomCenterOf(helper.absolutePos(new BlockPos(8, 1, 4))), plan, 20, false);
        helper.assertTrue(colony != null, "no colony");
        DriverFood.of(colony).orElseThrow().add(5);
        helper.runAfterDelay(60, () -> {
            helper.assertTrue(colony.getCount(Caste.WORKER) == 20, colony.getCount(Caste.WORKER) + " workers counted, not 20");
            int real = colony.population().realMembers(helper.getLevel()).size();
            helper.assertTrue(real == 20, real + " real workers, not 20");
            helper.assertTrue(colony.getQueen(helper.getLevel()) instanceof DriverAntQueenEntity, "no queen");
            CompoundTag saved = colony.save();
            Colony back = Colony.load(saved);
            helper.assertTrue(plan.equals(DriverHome.of(back).orElseThrow().plan()), "the plan came back as " + DriverHome.of(back).orElseThrow().plan());
            helper.assertTrue(DriverFood.of(back).orElseThrow().count() == 65, "food came back as " + DriverFood.of(back).orElseThrow().count());
            helper.assertTrue(back.save().equals(saved), "a second save differs");
            ColonyManager.get(helper.getLevel()).kill(helper.getLevel(), colony);
            helper.succeed();
        });
    }
}
