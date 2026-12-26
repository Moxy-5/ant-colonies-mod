package com.antcolonies.savanna.gametest;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.curtain.CurtainMotion;
import com.antcolonies.savanna.curtain.LivingCurtain;
import com.antcolonies.savanna.entity.DriverAntEntity;
import com.antcolonies.savanna.registry.SavannaEntities;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** The driver ants' living curtain (docs/plans/driver-ants-game/curtain-game.md): what could break without the user seeing it. */
@GameTestHolder(SavannaMod.MODID)
@PrefixGameTestTemplate(false)
public class LivingCurtainTests {
    private static final int REAL = 20;

    /** The floor, the roof of 4 by 3 and the window of 4 by 2; the curtain in the middle, its window to the south. */
    private static LivingCurtain hollow(GameTestHelper helper) {
        for (int x = 4; x < 8; x++) {
            for (int z = 4; z < 8; z++) {
                helper.setBlock(x, 0, z, Blocks.DIRT);
                helper.setBlock(x, 3, z, Blocks.DIRT);
            }
            helper.setBlock(x, 1, 7, Blocks.GLASS);
            helper.setBlock(x, 2, 7, Blocks.GLASS);
        }
        LivingCurtain curtain = SavannaEntities.LIVING_CURTAIN.get().create(helper.getLevel());
        Vec3 at = helper.absoluteVec(new Vec3(6.0, 1.0, 5.5));
        curtain.moveTo(at.x, at.y, at.z, 0.0F, 0.0F);
        curtain.setAtOnce(200, REAL);
        curtain.setRoom(-2.0F, 2.0F, -1.5F, 1.5F, true, false);
        helper.assertTrue(helper.getLevel().addFreshEntity(curtain), "the curtain was not put in");
        return curtain;
    }

    private static List<DriverAntEntity> hanging(GameTestHelper helper, LivingCurtain curtain) {
        return helper.getLevel().getEntitiesOfClass(DriverAntEntity.class, curtain.getBoundingBox().inflate(4), a -> a.isAlive() && a.curtain() == curtain.getId());
    }

    private static void expect(GameTestHelper helper, LivingCurtain curtain, int real, String when) {
        List<DriverAntEntity> ants = hanging(helper, curtain);
        Set<Vec3> places = new HashSet<>();
        for (DriverAntEntity ant : ants) {
            places.add(ant.position());
            helper.assertTrue(ant.getY() > curtain.getY() + 0.3, when + ": " + ant + " does not hang");
        }
        helper.assertTrue(ants.size() == real && places.size() == real, when + ": " + ants.size() + " real ants in " + places.size() + " places, not " + real);
        helper.assertTrue(helper.getLevel().getEntitiesOfClass(DriverAntEntity.class, curtain.getBoundingBox().inflate(6), a -> a.isAlive() && a.curtain() != 0
                && a.curtain() != curtain.getId()).isEmpty(), when + ": ants of a curtain that is not there");
    }

    /** Saved and read back, a curtain has its real ants once and not twice, and the place of one that was struck stays empty. */
    @GameTest(template = "arena", timeoutTicks = 200, skyAccess = true)
    public static void aCurtainsRealAntsComeBackOnceAfterASaveAndAStruckOneStaysAway(GameTestHelper helper) {
        LivingCurtain curtain = hollow(helper);
        helper.runAfterDelay(15, () -> {
            expect(helper, curtain, REAL, "at first");
            DriverAntEntity struck = hanging(helper, curtain).get(3);
            helper.assertTrue(struck.hurt(helper.getLevel().damageSources().generic(), 0.5F), "the blow did not land");
            helper.assertTrue(struck.curtain() == 0 && !struck.isNoGravity(), "a struck ant still hangs");
            helper.assertTrue(hanging(helper, curtain).stream().noneMatch(DriverAntEntity::shouldBeSaved), "a hanging ant would be saved beside her curtain");
        });
        helper.runAfterDelay(30, () -> {
            expect(helper, curtain, REAL - 1, "after a blow");
            CompoundTag saved = new CompoundTag();
            helper.assertTrue(curtain.saveAsPassenger(saved), "the curtain is not saved");
            curtain.discard();
            helper.assertTrue(hanging(helper, curtain).isEmpty(), "ants left of a curtain taken away");
            Entity back = EntityType.create(saved, helper.getLevel()).orElseThrow();
            helper.assertTrue(helper.getLevel().addFreshEntity(back), "not put back");
            helper.runAfterDelay(15, () -> {
                expect(helper, (LivingCurtain) back, REAL - 1, "after the save");
                helper.assertTrue(((LivingCurtain) back).ants() == 200, "it came back with " + ((LivingCurtain) back).ants() + " ants");
                helper.assertTrue(((LivingCurtain) back).room().equals(curtain.room()) && !curtain.room().own(), "it came back in another room: " + ((LivingCurtain) back).room());
                helper.succeed();
            });
        });
    }

    /** The window broken: every ant lets go and is on the floor; when it is over all hang again, but not under a roof block that is gone. */
    @GameTest(template = "arena", timeoutTicks = 2400, skyAccess = true)
    public static void aBrokenWindowDropsTheCurtainAndItHangsUpAgain(GameTestHelper helper) {
        LivingCurtain curtain = hollow(helper);
        int over = (int) (CurtainMotion.DROP_OVER * 20.0F);
        helper.runAfterDelay(15, () -> {
            expect(helper, curtain, REAL, "at first");
            helper.setBlock(5, 1, 7, Blocks.AIR);
        });
        helper.runAfterDelay(90, () -> {
            helper.assertTrue(curtain.state().dropping(), "a broken window frightens nobody");
            List<DriverAntEntity> ants = hanging(helper, curtain);
            helper.assertTrue(ants.size() == REAL && ants.stream().allMatch(a -> a.getY() < curtain.getY() + 0.2), "not all " + REAL + " are on the floor");
        });
        helper.runAfterDelay(over + 60, () -> {
            helper.assertTrue(!curtain.state().dropping(), "the fright never ends");
            expect(helper, curtain, REAL, "after the fright");
            for (int x = 4; x < 8; x++) {
                for (int z = 4; z < 7; z++) {
                    helper.setBlock(x, 3, z, Blocks.AIR);
                }
            }
        });
        helper.runAfterDelay(2 * over + 160, () -> {
            helper.assertTrue(hanging(helper, curtain).isEmpty(), "ants hang where there is no roof");
            helper.succeed();
        });
    }
}
