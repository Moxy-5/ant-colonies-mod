package com.antcolonies.savanna.gametest;

import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.animal.FieldCricketEntity;
import com.antcolonies.savanna.driver.hunt.Catch;
import com.antcolonies.savanna.driver.trail.PlainAnts;
import com.antcolonies.savanna.driver.trail.SmellTrails;
import com.antcolonies.savanna.entity.DriverAntEntity;
import com.antcolonies.savanna.registry.SavannaEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;
import java.util.stream.IntStream;

/** Driver ants catch a cricket (docs/plans/driver-ants-behaviour.md, step 2). */
@GameTestHolder(SavannaMod.MODID)
@PrefixGameTestTemplate(false)
public class CricketCatchTests {
    private static final BlockPos HOME = new BlockPos(32, 1, 32);

    private static void ground(GameTestHelper helper) {
        for (int x = 4; x < 61; x++) {
            for (int z = 4; z < 61; z++) {
                helper.setBlock(x, 0, z, Blocks.DIRT);
            }
        }
    }

    private static FieldCricketEntity cricketBy(GameTestHelper helper, DriverAntEntity ant) {
        FieldCricketEntity cricket = SavannaEntities.FIELD_CRICKET.get().create(helper.getLevel());
        cricket.moveTo(ant.getX() + 0.3, ant.getY(), ant.getZ(), 0.0F, 0.0F);
        cricket.setPersistenceRequired();
        helper.getLevel().addFreshEntity(cricket);
        return cricket;
    }

    private static boolean busyWithIt(DriverAntEntity ant) {
        return List.of("bite", "clamp_hold", "let_go").contains(ant.acts());
    }

    /** One of them comes upon a cricket, the others come running, it is held down and dies; then all let go and walk their trail again. */
    @GameTest(template = "arena", timeoutTicks = 6000, skyAccess = true)
    public static void driverAntsCatchACricketTogetherAndGoBackToTheirTrail(GameTestHelper helper) {
        ground(helper);
        BlockPos home = helper.absolutePos(HOME);
        List<DriverAntEntity> ants = PlainAnts.make(helper.getLevel(), home, 14);
        FieldCricketEntity[] cricket = {null};
        int[] most = {0}, deadAt = {0}, foundAt = {0}, letGoAt = {0};
        Vec3[] diedAt = {null};
        double[] moved = {0.0};
        boolean[] cameHome = {false};
        helper.onEachTick(() -> {
            if (cricket[0] == null) {
                if (SmellTrails.get(helper.getLevel()).trail(helper.getLevel(), ants.getFirst().trail()).longest() >= 5) {
                    cricket[0] = cricketBy(helper, ants.stream().filter(ant -> !ant.blockPosition().closerThan(home, 3.0)).findFirst().orElse(ants.getFirst()));
                    foundAt[0] = (int) helper.getTick();
                }
                return;
            }
            most[0] = Math.max(most[0], Catch.holdersForTests(cricket[0]));
            if (deadAt[0] == 0 && cricket[0].isDeadOrDying()) {
                deadAt[0] = (int) helper.getTick();
                diedAt[0] = cricket[0].position();
            }
            if (diedAt[0] != null && !cricket[0].isRemoved()) {
                moved[0] = Math.max(moved[0], cricket[0].position().distanceTo(diedAt[0]));
                if (letGoAt[0] == 0 && IntStream.range(0, 6).allMatch(leg -> cricket[0].pulledBy(leg) == 0)) {
                    letGoAt[0] = (int) helper.getTick();
                }
            }
            cameHome[0] |= deadAt[0] > 0 && helper.getTick() > deadAt[0] + 100 && ants.stream().anyMatch(ant -> ant.blockPosition().closerThan(home, 1.5) && ant.getNavigator().isDone());
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(cricket[0] != null, "no trail yet");
            helper.assertTrue(deadAt[0] > 0, "the cricket lives; at most " + most[0] + " held it, it tore loose " + Catch.tearsForTests(cricket[0]) + " times");
            helper.assertTrue(most[0] >= 2, "only " + most[0] + " held it");
            helper.assertTrue(moved[0] < 0.02, "dying it jumped " + moved[0] + " blocks");
            helper.assertTrue(letGoAt[0] > deadAt[0] + 10, "they do not hold it as it dies: let go at " + letGoAt[0] + ", dead at " + deadAt[0]);
            helper.assertTrue(helper.getTick() > deadAt[0] + 100 && ants.stream().noneMatch(CricketCatchTests::busyWithIt), "some still hang on to it");
            helper.assertTrue(cameHome[0], "nobody walks home again");
            SavannaMod.LOGGER.info("[catch] found at {}, dead at {}, held by {}, all let go at {}", foundAt[0], deadAt[0], most[0], letGoAt[0]);
        });
    }

    /** One small ant alone is thrown off, gives up, and the cricket lives. One that vanishes in their jaws leaves nobody hanging on. */
    @GameTest(template = "arena", timeoutTicks = 3000, skyAccess = true)
    public static void oneDriverAntAloneCannotHoldACricket(GameTestHelper helper) {
        ground(helper);
        DriverAntEntity ant = SavannaEntities.DRIVER_ANT_SMALL.get().create(helper.getLevel());
        BlockPos at = helper.absolutePos(HOME);
        ant.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, 0.0F, 0.0F);
        ant.keepOutOfColonies();
        helper.getLevel().addFreshEntity(ant);
        FieldCricketEntity cricket = cricketBy(helper, ant);
        int[] thrown = {0};
        boolean[] held = {false}, gone = {false};
        helper.onEachTick(() -> {
            boolean now = Catch.holdersForTests(cricket) > 0;
            if (held[0] && !now && cricket.isAlive() && !gone[0]) {
                thrown[0]++;
            }
            held[0] = now;
            if (thrown[0] >= 2 && now && !gone[0]) {
                gone[0] = true;
                cricket.discard();
            }
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(!cricket.isDeadOrDying() || gone[0], "she killed it alone");
            helper.assertTrue(gone[0], "thrown off " + thrown[0] + " times");
            helper.assertTrue(!busyWithIt(ant), "she hangs on to nothing");
        });
    }
}
