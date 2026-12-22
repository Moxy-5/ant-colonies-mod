package com.antcolonies.savanna.gametest;

import java.util.List;
import java.util.UUID;

import com.antcolonies.animal.Sex;
import com.antcolonies.gametest.TestClock;
import com.antcolonies.gametest.TestIsolation;
import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.animal.WarthogBurrow;
import com.antcolonies.savanna.animal.WarthogDen;
import com.antcolonies.savanna.animal.WarthogEntity;
import com.antcolonies.savanna.registry.SavannaEntities;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.MobSpawnType;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Warthog births (step 3, {@code docs/plans/warthog-game.md}, "Step 3, births"): the boar's visit, the birth in the
 * chamber and the newborns kept below, the room a family leaves, a grown son leaving, and a daughter never leading over
 * her mother. Each test lays its own deep field ({@link WarthogBurrowTests#deepField}) with its own clock.
 */
@GameTestHolder(SavannaMod.MODID)
@PrefixGameTestTemplate(false)
public class WarthogBirthTests {
    static final int FEET = WarthogBurrowTests.FEET;

    /** A warthog at x, z (relative), grown or young, its home there unless given, with this id when given (before it is added). */
    static WarthogEntity warthog(GameTestHelper helper, int x, int z, Sex sex, boolean young, BlockPos home, UUID id) {
        ServerLevel level = helper.getLevel();
        WarthogEntity w = SavannaEntities.WARTHOG.get().create(level);
        BlockPos at = helper.absolutePos(new BlockPos(x, FEET, z));
        if (id != null) {
            w.setUUID(id);
        }
        w.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, 90.0F, 0.0F);
        w.finalizeSpawn(level, level.getCurrentDifficultyAt(at), MobSpawnType.SPAWN_EGG, null);
        w.life().setUp(young, sex, level.getRandom());
        w.life().apply();
        w.fitHealth();
        w.setHealth(w.getMaxHealth());
        w.setHome(home != null ? helper.absolutePos(home) : at);
        level.addFreshEntity(w);
        return w;
    }

    /**
     * The visit: on an afternoon a grown boar 26 blocks off trots to a ready sow of another home and she comes to carry her
     * life file's 4 days; her own grown son, living 10 blocks from her at a home of his own, never visits her.
     */
    @GameTest(template = "arena", timeoutTicks = 1200, skyAccess = true)
    public static void aBoarVisitsAReadySowOnAnAfternoon(GameTestHelper helper) {
        TestClock.still(helper, 15.0);
        WarthogBurrowTests.deepField(helper, 0, 0, 40, 40, 4);
        WarthogEntity sow = warthog(helper, 8, 20, Sex.FEMALE, false, null, null);
        WarthogEntity son = warthog(helper, 8, 30, Sex.MALE, false, null, null);
        son.setMother(sow.getUUID());
        WarthogEntity boar = warthog(helper, 34, 20, Sex.MALE, false, null, null);
        helper.assertTrue(sow.breeder(), "a grown sow alone should be the one of her family who breeds");
        helper.succeedWhen(() -> {
            helper.assertTrue(sow.carryingLeft() > 0, "she should be carrying: the boar " + boar.about() + ", " + boar.distanceTo(sow) + " off");
            int days = Math.round(sow.carryingLeft() / 24000.0F);
            helper.assertTrue(days == 4, "she should carry 4 days, " + sow.carryingLeft());
            helper.assertTrue(boar.distanceTo(sow) < 4.0, "the boar should have come to her side, " + boar.distanceTo(sow));
            helper.assertTrue(son.distanceTo(sow) > 6.0, "her son should not have come to her, " + son.distanceTo(sow));
        });
    }

    /**
     * BUGS 646: a boar standing in a pool a block deep still sets off and comes to a ready sow (before, Minecraft's swim
     * goal took the jump every warthog goal asked for too, so in water over 0.4 deep his visit was stopped as soon as it
     * began, again and again, and he stood there).
     */
    @GameTest(template = "arena", timeoutTicks = 1400, skyAccess = true)
    public static void aBoarWadingInAPoolStillGetsToTheSow(GameTestHelper helper) {
        TestClock.still(helper, 15.0);
        WarthogBurrowTests.deepField(helper, 0, 0, 40, 40, 4);
        for (int x = 29; x <= 39; x++) {
            for (int z = 15; z <= 25; z++) {
                helper.getLevel().setBlock(helper.absolutePos(new BlockPos(x, WarthogBurrowTests.GRASS, z)),
                        net.minecraft.world.level.block.Blocks.WATER.defaultBlockState(), 2);
            }
        }
        WarthogEntity sow = warthog(helper, 8, 20, Sex.FEMALE, false, null, null);
        WarthogEntity boar = warthog(helper, 34, 20, Sex.MALE, false, null, null);
        helper.succeedWhen(() -> {
            helper.assertTrue(sow.carryingLeft() > 0, "she should be carrying: the boar " + boar.about() + " at "
                    + boar.blockPosition().toShortString() + ", " + boar.distanceTo(sow) + " off");
        });
    }

    /**
     * BUGS 646: setting off is the boar's one try of the day; a visit cut short (here she stops being ready for a few
     * seconds on his way) is given up till tomorrow, never begun again at once, so she is not bred that day.
     */
    @GameTest(template = "arena", timeoutTicks = 1400, skyAccess = true)
    public static void aBoarsVisitCutShortIsGivenUpForTheDay(GameTestHelper helper) {
        TestClock.still(helper, 15.0);
        WarthogBurrowTests.deepField(helper, 0, 0, 40, 40, 4);
        WarthogEntity sow = warthog(helper, 8, 20, Sex.FEMALE, false, null, null);
        WarthogEntity boar = warthog(helper, 34, 20, Sex.MALE, false, null, null);
        int[] cutAt = {-1};
        helper.onEachTick(() -> {
            long t = helper.getTick();
            if (cutAt[0] < 0 && boar.distanceTo(sow) < 18.0) {
                cutAt[0] = (int) t;
                sow.setCarrying(200);                        // not ready for a while: his visit stops
            } else if (cutAt[0] >= 0 && t == cutAt[0] + 60) {
                sow.setCarrying(-1);                         // ready again, the same afternoon
            }
        });
        helper.runAtTickTime(1300, () -> {
            helper.assertTrue(cutAt[0] >= 0, "the boar should have set off towards her, " + boar.about() + ", "
                    + boar.distanceTo(sow) + " off");
            helper.assertTrue(sow.carryingLeft() < 0, "she should not be bred again the same day, " + sow.carryingLeft());
            helper.succeed();
        });
    }

    /**
     * The birth: a sow lying in her chamber with her litter due gives birth there to 2 to 4 piglets of her family, each
     * young, knowing her, lying at a place in the chamber; at 7:00 she goes out and the newborns stay below; at midday she
     * comes home to them and backs in.
     */
    @GameTest(template = "arena", timeoutTicks = 4000, skyAccess = true)
    public static void aSowGivesBirthInHerBurrowAndComesHomeAtMidday(GameTestHelper helper) {
        TestClock clock = TestClock.still(helper, 22.0);
        WarthogBurrowTests.deepField(helper, 0, 0, 40, 40, 6);
        WarthogBurrow.Site site = new WarthogBurrow.Site(helper.absolutePos(new BlockPos(20, FEET, 8)), Direction.SOUTH);
        WarthogEntity sow = WarthogBurrowTests.familyAtBurrow(helper, site, 0).get(0);
        int[] stage = {0};
        @SuppressWarnings("unchecked")
        List<WarthogEntity>[] litter = new List[] {List.of()};
        helper.runAtTickTime(2, () -> {
            sow.denForTests().settle(sow, site);
            sow.setCarrying(0);
        });
        helper.onEachTick(() -> {
            switch (stage[0]) {
                case 0 -> {
                    List<WarthogEntity> young = TestIsolation.insectsOf(helper, WarthogEntity.class, w -> !w.grownUp());
                    if (young.isEmpty()) {
                        return;
                    }
                    litter[0] = young;
                    helper.assertTrue(young.size() >= 2 && young.size() <= 4, "a litter of 2 to 4, " + young.size());
                    for (WarthogEntity p : young) {
                        double[] f = WarthogBurrowTests.inFrame(site, p);
                        helper.assertTrue(sow.getUUID().equals(p.motherId()), "each should know her");
                        helper.assertTrue(p.life().age() < 100, "each newborn, " + p.life().age());
                        helper.assertTrue(site.equals(p.burrow()), "each of her burrow");
                        helper.assertTrue(p.den() == WarthogDen.INSIDE && p.doing() == WarthogEntity.REST, "each lying inside, " + p.about());
                        helper.assertTrue(f[0] >= 0 && f[0] <= 3 && f[1] >= 9 && f[1] <= 12, "each in the chamber, " + f[0] + " " + f[1]);
                        helper.assertTrue(p.nestling(), "each kept below its first days");
                    }
                    helper.assertTrue(sow.carryingLeft() < 0, "she carries nothing now");
                    stage[0] = 1;
                    clock.skipTo(7.0);
                }
                case 1 -> {
                    if (sow.den() == WarthogDen.OUT && !sow.denForTests().onLine()) {
                        for (WarthogEntity p : litter[0]) {
                            helper.assertTrue(p.den() == WarthogDen.INSIDE, "the newborns should stay below when she goes out, " + p.about());
                        }
                        stage[0] = 2;
                        clock.skipTo(11.5);
                    }
                }
                case 2 -> {
                    if (sow.den() == WarthogDen.INSIDE && !sow.denForTests().onLine()) {
                        stage[0] = 3;
                    }
                }
                default -> {
                }
            }
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(stage[0] == 3, "stage " + stage[0] + ": the sow " + sow.den() + " " + sow.about() + ", litter "
                    + litter[0].stream().map(WarthogEntity::den).toList());
            for (WarthogEntity p : litter[0]) {
                helper.assertTrue(p.den() == WarthogDen.INSIDE, "the newborns still below");
            }
        });
    }

    /**
     * Room: a family of a sow and 6 young (7 of its local limit of 8) has no room for a litter of 2, so a boar near on an
     * afternoon never comes to her; her litter made due anyway is cut to the 1 there is room for.
     */
    @GameTest(template = "arena", timeoutTicks = 600, skyAccess = true)
    public static void aFullFamilyIsNotBredAndALitterIsCutToTheRoom(GameTestHelper helper) {
        TestClock.still(helper, 15.0);
        WarthogBurrowTests.deepField(helper, 0, 0, 40, 40, 4);
        BlockPos home = new BlockPos(10, FEET, 20);
        WarthogEntity sow = warthog(helper, 10, 20, Sex.FEMALE, false, home, null);
        for (int i = 0; i < 6; i++) {
            warthog(helper, 8 + (i % 3) * 2, 18 + (i / 3) * 4, i % 2 == 0 ? Sex.MALE : Sex.FEMALE, true, home, null).setMother(sow.getUUID());
        }
        WarthogEntity boar = warthog(helper, 30, 20, Sex.MALE, false, null, null);
        helper.runAtTickTime(400, () -> {
            helper.assertTrue(sow.carryingLeft() < 0, "a full family should not be bred");
            helper.assertTrue(boar.distanceTo(sow) > 10.0, "the boar should not have come, " + boar.distanceTo(sow));
            List<WarthogEntity> born = sow.giveBirthNow();
            helper.assertTrue(born.size() <= 1, "a litter cut to the room left (1), " + born.size());
            helper.succeed();
        });
    }

    /**
     * A grown son (a grown male living with his mother) leaves for the nearest home of boars only with room within 160;
     * a son with no boar home near stays with his family.
     */
    @GameTest(template = "arena", timeoutTicks = 600, skyAccess = true)
    public static void aGrownSonLeavesForTheBoarsAndStaysWithNone(GameTestHelper helper) {
        TestClock.still(helper, 9.0);
        WarthogBurrowTests.deepField(helper, 0, 0, 40, 40, 4);
        BlockPos home = new BlockPos(8, FEET, 20);
        WarthogEntity sow = warthog(helper, 8, 20, Sex.FEMALE, false, home, null);
        WarthogEntity son = warthog(helper, 10, 20, Sex.MALE, false, home, null);
        son.setMother(sow.getUUID());
        WarthogEntity boar = warthog(helper, 34, 30, Sex.MALE, false, null, null);
        BlockPos boarHome = boar.home();
        helper.succeedWhen(() -> helper.assertTrue(boarHome.equals(son.home()), "the son should have joined the boar's home, " + son.about()));
    }

    @GameTest(template = "arena", timeoutTicks = 600, skyAccess = true)
    public static void aGrownSonWithNoBoarsNearStaysWithHisFamily(GameTestHelper helper) {
        TestClock.still(helper, 9.0);
        WarthogBurrowTests.deepField(helper, 0, 0, 40, 40, 4);
        BlockPos home = new BlockPos(8, FEET, 20);
        WarthogEntity sow = warthog(helper, 8, 20, Sex.FEMALE, false, home, null);
        WarthogEntity son = warthog(helper, 10, 20, Sex.MALE, false, home, null);
        son.setMother(sow.getUUID());
        BlockPos own = son.home();
        helper.runAtTickTime(450, () -> {
            helper.assertTrue(own.equals(son.home()), "with no boars near he should stay, " + son.about());
            helper.succeed();
        });
    }

    /**
     * A grown daughter never leads (sleeps in the doorway, breeds) while her mother lives in the family, though she comes
     * first by id; once her mother is gone, she does.
     */
    @GameTest(template = "arena", timeoutTicks = 200, skyAccess = true)
    public static void aDaughterLeadsOnlyOnceHerMotherIsGone(GameTestHelper helper) {
        TestClock.still(helper, 12.0);
        WarthogBurrowTests.deepField(helper, 0, 0, 40, 40, 6);
        WarthogBurrow.Site site = new WarthogBurrow.Site(helper.absolutePos(new BlockPos(20, FEET, 8)), Direction.SOUTH);
        WarthogBurrow.digWhole(helper.getLevel(), site);
        BlockPos top = helper.relativePos(site.top());
        WarthogEntity sow = warthog(helper, 15, 3, Sex.FEMALE, false, top, new UUID(Long.MAX_VALUE, 7L));
        WarthogEntity daughter = warthog(helper, 17, 3, Sex.FEMALE, false, top, new UUID(0L, 1L));
        daughter.setMother(sow.getUUID());
        for (WarthogEntity w : List.of(sow, daughter)) {
            w.moveTo(w.getX(), helper.absolutePos(new BlockPos(0, FEET, 0)).getY(), w.getZ());
            w.setBurrow(site);
        }
        helper.runAtTickTime(30, () -> {
            helper.assertTrue(sow.breeder(), "the mother should lead and breed");
            helper.assertTrue(!daughter.breeder(), "her daughter should not while she lives");
            sow.discard();
        });
        helper.runAtTickTime(80, () -> {
            helper.assertTrue(daughter.breeder(), "with her mother gone the daughter should lead");
            helper.succeed();
        });
    }
}
