package com.antcolonies.savanna.gametest;

import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.animal.ArmoredGroundCricketEntity;
import com.antcolonies.savanna.animal.KingBaboonSpiderEntity;
import com.antcolonies.savanna.animal.RhinocerosBeetleEntity;
import com.antcolonies.savanna.animal.SavannaLocustEntity;
import com.antcolonies.savanna.animal.SmallCreature;
import com.antcolonies.savanna.animal.SpiderBurrow;
import com.antcolonies.gametest.TestClock;
import com.antcolonies.savanna.driver.hunt.BugInPieces;
import com.antcolonies.savanna.driver.hunt.Catch;
import com.antcolonies.savanna.driver.trail.PlainAnts;
import com.antcolonies.savanna.driver.trail.SmellTrails;
import com.antcolonies.savanna.entity.DriverAntEntity;
import com.antcolonies.savanna.registry.SavannaEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;
import java.util.function.Consumer;
import java.util.function.Function;

/** Driver ants and the bugs that fight back (docs/plans/driver-ants-behaviour.md, step 5): each its own way, and what comes of it. */
@GameTestHolder(SavannaMod.MODID)
@PrefixGameTestTemplate(false)
public class BugDefenceTests {
    private static final BlockPos HOME = new BlockPos(32, 1, 32);

    private static <T extends SmallCreature> T by(GameTestHelper helper, EntityType<T> kind, Vec3 at) {
        T bug = kind.create(helper.getLevel());
        bug.moveTo(at.x, at.y, at.z, 90.0F, 0.0F);
        bug.setPersistenceRequired();
        helper.getLevel().addFreshEntity(bug);
        return bug;
    }

    /** Such a bug on their trail is caught, however it fights ({@code fought}: null, or what it did not do), and every part of it is laid down at home. */
    private static <T extends SmallCreature> void caughtAndCarriedHome(GameTestHelper helper, EntityType<T> kind, int ants, Consumer<T> watch, Function<T, String> fought) {
        CricketCatchTests.ground(helper);
        BlockPos home = helper.absolutePos(HOME);
        List<DriverAntEntity> all = PlainAnts.make(helper.getLevel(), home, ants);
        List<T> bug = new java.util.ArrayList<>();
        int[] deadAt = {0}, atHome = {0}, most = {0}, tears = {0};
        Vec3[] diedAt = {null};
        double[] moved = {0.0};
        helper.onEachTick(() -> {
            if (bug.isEmpty()) {
                if (SmellTrails.get(helper.getLevel()).trail(helper.getLevel(), all.getFirst().trail()).longest() >= 5) {
                    Vec3 at = all.stream().filter(ant -> !ant.blockPosition().closerThan(home, 3.0)).findFirst().orElse(all.getFirst()).position();
                    bug.add(by(helper, kind, at.add(0.3, 0.0, 0.0)));
                }
                return;
            }
            T it = bug.getFirst();
            if (it.isAlive() && it.onItsFeet() && Catch.holdersForTests(it) == 0 && helper.getTick() % 100 == 0 && all.stream().noneMatch(ant -> ant.distanceToSqr(it) < 9.0)) {
                DriverAntEntity near = all.stream().filter(ant -> !ant.isActing()).findFirst().orElse(all.getFirst()); // (it flew off to feed before one of them met it)
                it.moveTo(near.getX() + 0.3, near.getY(), near.getZ(), 90.0F, 0.0F);
            }
            watch.accept(it);
            most[0] = Math.max(most[0], Catch.holdersForTests(it));
            tears[0] = Math.max(tears[0], Catch.tearsForTests(it));
            if (deadAt[0] == 0 && it.isDeadOrDying()) {
                deadAt[0] = (int) helper.getTick();
                diedAt[0] = it.position();
            }
            if (diedAt[0] != null && !it.isRemoved()) {
                moved[0] = Math.max(moved[0], it.position().distanceTo(diedAt[0]));
            }
            for (BugInPieces body : CricketCatchTests.bodies(helper)) {
                if (body.served() && body.blockPosition().closerThan(home, 2.0)) {
                    atHome[0] |= body.parts();
                }
            }
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(!bug.isEmpty(), "no trail yet");
            T it = bug.getFirst();
            helper.assertTrue(deadAt[0] > 0, "it lives, at " + helper.relativePos(it.blockPosition()) + "; at most " + most[0] + " held it, it tore loose " + tears[0] + " times; "
                    + fought.apply(it));
            helper.assertTrue(fought.apply(it) == null, fought.apply(it));
            helper.assertTrue(moved[0] < 0.02, "dying it jumped " + moved[0] + " blocks");
            helper.assertTrue(atHome[0] == it.preyBug().all(), "at home are the parts " + Integer.toBinaryString(atHome[0]) + "; " + CricketCatchTests.bodies(helper).stream()
                    .filter(body -> !body.served()).map(body -> Integer.toBinaryString(body.parts()) + " lies at " + helper.relativePos(body.blockPosition())).toList());
            helper.assertTrue(all.stream().noneMatch(CricketCatchTests::busyWithIt), "some still hang on to it");
            SavannaMod.LOGGER.info("[catch] {} dead at {}, held by {}, tore loose {} times, all home at {}{}", it.preyBug(), deadAt[0], most[0], tears[0], helper.getTick(),
                    it instanceof SavannaLocustEntity locust ? ", kicked " + locust.kicksForTests() : "");
        });
    }

    /** A locust kicks and leaps off till they have it by both hind legs. */
    @GameTest(template = "arena", timeoutTicks = 12000, skyAccess = true)
    public static void driverAntsCatchALocustByItsHindLegs(GameTestHelper helper) {
        boolean[] both = {false};
        caughtAndCarriedHome(helper, SavannaEntities.SAVANNA_LOCUST.get(), 16, locust -> {
            if (locust.isAlive()) {
                both[0] = locust.pulledBy(4) != 0 && locust.pulledBy(5) != 0;
            }
        }, locust -> both[0] ? null : "not held by both hind legs");
    }

    /** An armored ground cricket squirts its blood at them, and has no more. */
    @GameTest(template = "arena", timeoutTicks = 12000, skyAccess = true)
    public static void driverAntsCatchAnArmoredCricketOnceItsBloodIsGone(GameTestHelper helper) {
        caughtAndCarriedHome(helper, SavannaEntities.ARMORED_GROUND_CRICKET.get(), 16, cricket -> {
        }, cricket -> ((ArmoredGroundCricketEntity) cricket).squirtsForTests() > 0 ? null : "it squirted no blood");
    }

    /** A king baboon spider with no burrow strikes at one after the other, and many of them hold it all the same. */
    @GameTest(template = "arena", timeoutTicks = 14000, skyAccess = true)
    public static void manyDriverAntsCatchASpiderWithNoBurrow(GameTestHelper helper) {
        caughtAndCarriedHome(helper, SavannaEntities.KING_BABOON_SPIDER.get(), 24, spider -> {
        }, spider -> ((KingBaboonSpiderEntity) spider).strikesForTests() > 1 ? null : "it struck " + ((KingBaboonSpiderEntity) spider).strikesForTests() + " times");
    }

    /** One with a burrow, caught outside, gets away from as many, home and down. */
    @GameTest(template = "arena", timeoutTicks = 5000, skyAccess = true)
    public static void aSpiderWithABurrowGetsHomeFromDriverAnts(GameTestHelper helper) {
        TestClock.still(helper, 19.5);
        SpiderBurrow.Site[] site = {null};
        KingBaboonSpiderEntity spider = SpiderBurrowTests.spiderAtHome(helper, site, true);
        int[] held = {0}, homeAt = {0};
        List<DriverAntEntity> ants = new java.util.ArrayList<>();
        helper.onEachTick(() -> {
            if (ants.isEmpty() && !spider.den().inside() && Math.hypot(spider.getX() - site[0].mouth().getX() - 0.5, spider.getZ() - site[0].mouth().getZ() - 0.5) > 2.5) {
                ants.addAll(PlainAnts.make(helper.getLevel(), spider.blockPosition(), 24));
            }
            held[0] = Math.max(held[0], Catch.holdersForTests(spider));
            if (homeAt[0] == 0 && held[0] > 0 && spider.den().inside()) {
                homeAt[0] = (int) helper.getTick();
            }
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(!spider.isDeadOrDying(), "they killed it");
            helper.assertTrue(held[0] >= 4, "only " + held[0] + " held it, " + spider.about());
            helper.assertTrue(homeAt[0] > 0, "it is not home, " + spider.about());
            helper.assertTrue(helper.getTick() > homeAt[0] + 100 && ants.stream().noneMatch(CricketCatchTests::busyWithIt), "some still hang on to it");
        });
    }

    /** A rhinoceros beetle sits down on its legs, their jaws slip off, they leave it alone, and it gets up and goes. */
    @GameTest(template = "arena", timeoutTicks = 4000, skyAccess = true)
    public static void theRhinocerosBeetleWinsAgainstDriverAnts(GameTestHelper helper) {
        TestClock.still(helper, 20.0);
        CricketCatchTests.ground(helper);
        BlockPos home = helper.absolutePos(HOME);
        List<DriverAntEntity> ants = PlainAnts.make(helper.getLevel(), home, 14);
        RhinocerosBeetleEntity beetle = by(helper, SavannaEntities.RHINOCEROS_BEETLE.get(), Vec3.atBottomCenterOf(home).add(0.6, 0.0, 0.0));
        float health = beetle.getHealth();
        int[] slips = {0}, tucked = {0};
        helper.onEachTick(() -> {
            slips[0] = Math.max(slips[0], Catch.slipsForTests(beetle));
            tucked[0] += beetle.tucked() ? 1 : 0;
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(slips[0] >= 4, "their jaws slipped off " + slips[0] + " times");
            helper.assertTrue(Catch.leftForTests(beetle), "they do not leave it alone");
            helper.assertTrue(tucked[0] > 100 && !beetle.tucked(), "it sat for " + tucked[0] + " ticks and " + (beetle.tucked() ? "sits still" : "is up"));
            helper.assertTrue(beetle.isAlive() && beetle.getHealth() == health, "it is hurt");
            helper.assertTrue(ants.stream().allMatch(ant -> ant.isAlive() && !CricketCatchTests.busyWithIt(ant)), "some still bite at it");
            helper.assertTrue(CricketCatchTests.bodies(helper).isEmpty(), "there is a body");
        });
    }
}
