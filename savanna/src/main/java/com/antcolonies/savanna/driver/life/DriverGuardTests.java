package com.antcolonies.savanna.driver.life;

import static com.antcolonies.gametest.TestScenes.SURFACE;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.antcolonies.colony.Colony;
import com.antcolonies.colony.ColonyManager;
import com.antcolonies.gametest.TestIsolation;
import com.antcolonies.gametest.TestScenes;
import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.driver.nest.DriverHome;
import com.antcolonies.savanna.driver.nest.DriverPlan;
import com.antcolonies.savanna.entity.DriverAntEntity;
import com.antcolonies.savanna.entity.DriverAntQueenEntity;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** The soldiers round their waiting queen ({@link DriverGuardGoal}): what could break unseen. */
@GameTestHolder(SavannaMod.MODID)
@PrefixGameTestTemplate(false)
public class DriverGuardTests {
    private static final BlockPos GROUND = new BlockPos(20, SURFACE, 12);

    /**
     * Twenty arrive with at least three soldiers. While the room is not dug at least two stand on guard at once, away from each
     * other, their backs to the queen; they stay when she
     * is pushed a block aside and walks back; struck, one leaves her watch at once; and past them the queen walks in as soon as her room is ready.
     */
    @GameTest(template = "arena", timeoutTicks = 6000, skyAccess = true)
    public static void soldiersGuardTheWaitingQueenAndSheStillGetsIn(GameTestHelper helper) {
        helper.getLevel().getServer().tickRateManager().setTickRate(2000.0F);
        Colony[] colony = new Colony[1];
        Map<DriverAntEntity, String> stood = new HashMap<>();
        DriverAntEntity[] struck = new DriverAntEntity[1];
        helper.startSequence().thenIdle(20).thenExecute(() -> {
            TestScenes.shapeGround(helper, 40, (x, z) -> 0);
            // (she waits where she does in the game: two blocks before her first hole, one to the side of the carriers' way)
            DriverPlan plan = new DriverPlan(helper.absolutePos(GROUND), Direction.SOUTH, 11L, true, 4, 4, helper.absolutePos(GROUND));
            BlockPos wait = plan.mouth(plan.firstHole()).relative(plan.outward(plan.firstHole()), 2).relative(plan.front(), 1);
            plan = new DriverPlan(plan.ground(), plan.front(), 11L, true, 4, 4, wait);
            colony[0] = DriverColonies.make(helper.getLevel(), Vec3.atBottomCenterOf(wait), plan, 20, false);
            helper.assertTrue(colony[0] != null, "no colony");
            long soldiers = soldiers(helper, colony[0]).size();
            helper.assertTrue(soldiers >= 3, "only " + soldiers + " soldiers came along");
        }).thenWaitUntil(() -> {
            List<DriverAntEntity> guards = guards(helper, colony[0]);
            helper.assertTrue(guards.size() >= 2, guards.size() + " stand on guard; " + soldiers(helper, colony[0]).stream().map(DriverAntEntity::runningGoals).toList());
            Vec3 middle = Vec3.atBottomCenterOf(home(colony[0]).plan().waitPlace());
            for (DriverAntEntity guard : guards) {
                Vec3 out = guard.position().subtract(middle);
                float outward = (float) (Mth.atan2(-out.x, out.z) * Mth.RAD_TO_DEG);
                helper.assertTrue(Mth.degreesDifferenceAbs(outward, guard.yBodyRot) < 30.0F, "a guard does not look away from the queen");
                helper.assertTrue(guards.stream().allMatch(other -> other == guard || other.distanceTo(guard) > 0.6F && !other.acts().equals(guard.acts())), "two guards stand together, or move alike");
            }
        }).thenExecute(() -> {
            guards(helper, colony[0]).forEach(guard -> stood.put(guard, guard.acts()));
            DriverPlan plan = home(colony[0]).plan();
            var queen = colony[0].getQueen(helper.getLevel());
            Vec3 aside = queen.position().add(Vec3.atLowerCornerOf(plan.front().getNormal()));
            queen.setPos(aside.x, aside.y, aside.z);
        }).thenIdle(300).thenExecute(() -> {
            helper.assertTrue(!home(colony[0]).roomReady(), "the room is ready already");
            // (longer than any of the clips, shorter than any watch; one of them may be near the end of hers)
            struck[0] = stood.keySet().stream().filter(guard -> guard.acts().equals(stood.get(guard))).findFirst().orElse(null);
            helper.assertTrue(struck[0] != null, "nobody kept her watch when the queen stirred");
            struck[0].hurt(helper.getLevel().damageSources().generic(), 0.5F);
            helper.assertTrue(struck[0].acts().startsWith("flinch"), "a struck guard plays " + struck[0].acts());
        }).thenIdle(4).thenExecute(() -> {
            helper.assertTrue(!struck[0].acts().startsWith("guard"), "a struck soldier still stands on guard");
            home(colony[0]).cutNow(helper.getLevel(), 20);
        }).thenIdle(4).thenExecute(() -> helper.assertTrue(guards(helper, colony[0]).isEmpty(), "the room is ready and they still stand on guard"))
                .thenWaitUntil(() -> helper.assertTrue(colony[0].getQueen(helper.getLevel()) instanceof DriverAntQueenEntity queen && DriverQueenGoal.liesAt(queen, home(colony[0]).plan()),
                        "she does not lie in her place; " + DriverLifeCommands.describe(helper.getLevel(), colony[0])))
                .thenExecute(() -> ColonyManager.get(helper.getLevel()).kill(helper.getLevel(), colony[0])).thenSucceed();
    }

    private static DriverHome home(Colony colony) {
        return DriverHome.of(colony).orElseThrow();
    }

    private static List<DriverAntEntity> soldiers(GameTestHelper helper, Colony colony) {
        return TestIsolation.insectsOf(helper.getLevel(), colony, DriverAntEntity.class).stream().filter(ant -> ant.build() == DriverAntEntity.Build.SOLDIER).toList();
    }

    private static List<DriverAntEntity> guards(GameTestHelper helper, Colony colony) {
        return soldiers(helper, colony).stream().filter(ant -> ant.acts().startsWith("guard")).toList();
    }
}
