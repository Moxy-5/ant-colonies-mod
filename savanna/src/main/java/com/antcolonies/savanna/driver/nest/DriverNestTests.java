package com.antcolonies.savanna.driver.nest;

import com.antcolonies.savanna.SavannaMod;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** The driver ants' nest and its digging. (Step 0: the plan's save only; the digging session's.) */
@GameTestHolder(SavannaMod.MODID)
@PrefixGameTestTemplate(false)
public class DriverNestTests {
    @GameTest(template = "arena", timeoutTicks = 100)
    public static void aDriverAntNestPlanSurvivesASave(GameTestHelper helper) {
        DriverPlan plan = new DriverPlan(new BlockPos(5, 60, -3), Direction.WEST, -7L, true, 3, 6, new BlockPos(4, 60, -3));
        helper.assertTrue(plan.equals(DriverPlan.load(plan.save()).orElse(null)), "it came back as " + DriverPlan.load(plan.save()));
        helper.succeed();
    }
}
