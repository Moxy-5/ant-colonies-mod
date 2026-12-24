package com.antcolonies.savanna.gametest;

import java.util.ArrayList;
import java.util.List;

import com.antcolonies.animal.Sex;
import com.antcolonies.gametest.TestClock;
import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.animal.ImpalaEntity;
import com.antcolonies.savanna.animal.LionEntity;
import com.antcolonies.savanna.animal.LionHunt;
import com.antcolonies.savanna.animal.RemainsEntity;
import com.antcolonies.savanna.registry.SavannaEntities;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.Entity;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * A lioness's ambush of an impala ({@code docs/plans/lioness-hunts.md}), what nobody sees by looking: the whole hunt by the
 * pride's own rule with no player near, the scene cut in the middle, and a save in the creep. The herd is led (it stands,
 * heads up, facing west; it turns to her rustle), so none walks off the test's field.
 */
@GameTestHolder(SavannaMod.MODID)
@PrefixGameTestTemplate(false)
public class LionAmbushTests {
    private static final int FEET = LeopardTortoiseTests.FEET;

    /** Seven grown impala, one a ram, 3 blocks apart in a row of a herd of their own, standing still. */
    private static List<ImpalaEntity> herd(GameTestHelper helper) {
        BlockPos home = new BlockPos(26, FEET, 23);
        List<ImpalaEntity> all = new ArrayList<>();
        for (int n = 0; n < 7; n++) {
            ImpalaEntity i = ImpalaTests.impala(helper, 24.5 + 3.0 * (n % 2), 14.5 + 3.0 * n, n == 0 ? Sex.MALE : Sex.FEMALE, false, home);
            i.led = true;
            all.add(i);
        }
        helper.onEachTick(() -> all.forEach(ImpalaEntity::listenForTests));
        return all;
    }

    /** A hungry lioness alone in her pride, no buffalo about, at dawn (the clock held at 6:18): not one from an egg. */
    private static LionEntity lioness(GameTestHelper helper, double x, double z) {
        return LionScenes.lion(helper.getLevel(), helper.absolutePos(BlockPos.ZERO), SavannaEntities.LIONESS.get(), x, z,
                helper.absolutePos(new BlockPos(5, FEET, 41)), LionHunt.HUNGRY);
    }

    private static long alive(List<ImpalaEntity> herd) {
        return herd.stream().filter(Entity::isAlive).count();
    }

    /** From the creep to the body: she takes one of seven in the scene, and feeds on its body, which lies limp where it fell. */
    @GameTest(template = "arena", timeoutTicks = 5000, skyAccess = true, batch = "lionambush")
    public static void aHungryLionessAmbushesAnImpalaAndFeedsOnIt(GameTestHelper helper) {
        TestClock.still(helper, 6.3);
        LeopardTortoiseTests.field(helper, 0, 0, 46, 46);
        List<ImpalaEntity> herd = herd(helper);
        LionEntity she = lioness(helper, 5.5, 34.5);
        boolean[] caught = {false};
        helper.onEachTick(() -> caught[0] |= herd.stream().anyMatch(ImpalaEntity::caught));
        helper.succeedWhen(() -> {
            helper.assertTrue(alive(herd) == 6, alive(herd) + " of 7 impala left; " + she.about());
            helper.assertTrue(caught[0], "it died outside the scene");
            var bodies = helper.getLevel().getEntitiesOfClass(RemainsEntity.class, she.getBoundingBox().inflate(48.0), r -> r.kind() == RemainsEntity.Kind.IMPALA);
            helper.assertTrue(bodies.size() == 1 && bodies.get(0).limp(), bodies.size() + " bodies; " + she.about());
            helper.assertTrue(bodies.get(0).bitesTaken() > 0 && LionHunt.feedOffForTests(she) >= 0.0 && LionHunt.feedOffForTests(she) < 0.1,
                    bodies.get(0).bitesTaken() + " bites taken, " + LionHunt.feedOffAbout(she) + "; " + she.about());
        });
    }

    /**
     * Among posts, where the scene has nowhere to play, she does not lie waiting: she rushes one, brings it down with her
     * own clips, and feeds on its body (the herd is led, so it stands: how many get away on open ground is not tested).
     */
    @GameTest(template = "arena", timeoutTicks = 4000, skyAccess = true, batch = "lionambushrush")
    public static void whereTheSceneHasNoRoomSheRushesAnImpala(GameTestHelper helper) {
        TestClock.still(helper, 12.0);
        LeopardTortoiseTests.field(helper, 0, 0, 46, 46);
        for (int x = 18; x <= 36; x += 4) {
            for (int z = 8; z <= 40; z += 4) {
                helper.setBlock(new BlockPos(x, FEET, z), net.minecraft.world.level.block.Blocks.STONE);
            }
        }
        List<ImpalaEntity> herd = herd(helper);
        LionEntity she = lioness(helper, 5.5, 34.5);
        boolean[] seen = {false, false};
        helper.onEachTick(() -> {
            seen[0] |= herd.stream().anyMatch(ImpalaEntity::caught);
            seen[1] |= she.ambushRushForTests();
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(seen[1] && !seen[0], "rushed " + seen[1] + ", in the scene " + seen[0] + "; " + she.about());
            helper.assertTrue(alive(herd) == 6, alive(herd) + " of 7 impala left; " + she.about());
            var bodies = helper.getLevel().getEntitiesOfClass(RemainsEntity.class, she.getBoundingBox().inflate(48.0), r -> r.kind() == RemainsEntity.Kind.IMPALA);
            helper.assertTrue(bodies.size() == 1 && bodies.get(0).bitesTaken() > 0, bodies.size() + " bodies; " + she.about());
        });
    }

    /** She is hurt in the middle of the scene: both stand free and alive, in no duet, and nothing lies dead. */
    @GameTest(template = "arena", timeoutTicks = 5000, skyAccess = true, batch = "lionambushcut")
    public static void aCatchCutInTheMiddleLeavesBothFree(GameTestHelper helper) {
        TestClock.still(helper, 6.3);
        LeopardTortoiseTests.field(helper, 0, 0, 46, 46);
        List<ImpalaEntity> herd = herd(helper);
        LionEntity she = lioness(helper, 5.5, 34.5);
        int[] cutAt = {-1};
        helper.onEachTick(() -> {
            if (cutAt[0] < 0 && she.duet().on() && she.duet().clipTick() >= 90) {
                she.hurt(helper.getLevel().damageSources().generic(), 1.0F);
                cutAt[0] = she.tickCount;
            }
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(cutAt[0] >= 0 && she.tickCount > cutAt[0] + 40, "not cut yet; " + she.about());
            helper.assertTrue(alive(herd) == 7 && she.isAlive(), alive(herd) + " of 7 impala left");
            helper.assertTrue(!she.duet().on() && herd.stream().noneMatch(i -> i.duet().on()), "still in it; " + she.about());
            helper.assertTrue(helper.getLevel().getEntitiesOfClass(RemainsEntity.class, she.getBoundingBox().inflate(48.0)).isEmpty(), "a body lies there");
        });
    }

    /** Saved and loaded in her creep she lies frozen where she was, unseen, and goes on to the catch. */
    @GameTest(template = "arena", timeoutTicks = 5000, skyAccess = true, batch = "lionambushload")
    public static void aLionessLoadedInHerCreepGoesOn(GameTestHelper helper) {
        TestClock.still(helper, 6.3);
        LeopardTortoiseTests.field(helper, 0, 0, 46, 46);
        List<ImpalaEntity> herd = herd(helper);
        LionEntity[] she = {lioness(helper, 5.5, 34.5)};
        boolean[] loaded = {false};
        helper.onEachTick(() -> {
            if (!loaded[0] && she[0].ambushCreepForTests() && she[0].tickCount > 200) {
                CompoundTag saved = new CompoundTag();
                she[0].saveWithoutId(saved);
                she[0].discard();
                LionEntity again = SavannaEntities.LIONESS.get().create(helper.getLevel());
                saved.remove("UUID");
                again.load(saved);
                helper.assertTrue(again.frozen(), "she came back on her feet: " + again.about());
                helper.getLevel().addFreshEntity(again);
                she[0] = again;
                loaded[0] = true;
            }
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(loaded[0], "she was never saved in her creep; " + she[0].about());
            helper.assertTrue(she[0].duet().on() && herd.stream().anyMatch(ImpalaEntity::caught), "no catch yet; " + she[0].about());
        });
    }

    /**
     * Two hungry lionesses and two cubs of one pride by each other, the herd across the field: one hunts, the others watch, and
     * a cub made keen on it copies her beside the one that stays (either lioness may be the one that goes).
     */
    private static List<LionEntity> family(GameTestHelper helper) {
        List<LionEntity> all = new ArrayList<>();
        all.add(lioness(helper, 5.5, 38.5));
        all.add(lioness(helper, 10.5, 38.5));
        for (int k = 0; k < 2; k++) {
            LionEntity cub = LionScenes.lion(helper.getLevel(), helper.absolutePos(BlockPos.ZERO), SavannaEntities.LION_CUB.get(), 5.5 + 5.0 * k, 42.5,
                    helper.absolutePos(new BlockPos(5, FEET, 41)), 3000);
            cub.addTag("play.copies");
            all.add(cub);
        }
        return all;
    }

    /** The cub that copies her, by the family's own rule with no player near: to its end, both lying there after, the hunter still at her hunt when it began. */
    @GameTest(template = "arena", timeoutTicks = 5000, skyAccess = true, batch = "lioncopies")
    public static void aCubCopiesTheHunterUnderHerPaw(GameTestHelper helper) {
        TestClock.still(helper, 6.3);
        LeopardTortoiseTests.field(helper, 0, 0, 46, 46);
        herd(helper);
        List<LionEntity> all = family(helper);
        int[] furthest = {-1, 0};
        helper.onEachTick(() -> {
            for (LionEntity l : all) {
                if (l.isCub() && l.duet().on() && "cub_copies_her".equals(l.duet().duet().name())) {
                    furthest[0] = Math.max(furthest[0], l.duet().clipTick());
                    furthest[1] = l.duet().duet().ticks();
                }
            }
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(furthest[0] >= 0 && furthest[0] >= furthest[1] - 2, "played to " + furthest[0] + " of " + furthest[1] + "; " + all.stream().map(LionEntity::about).toList());
            helper.assertTrue(all.stream().noneMatch(l -> l.isCub() && l.duet().on()), "still in it");
        });
    }

    /** The one with her paw on the cub is hurt in the middle of it: both are free at once, and up and about after. */
    @GameTest(template = "arena", timeoutTicks = 5000, skyAccess = true, batch = "lioncopiescut")
    public static void aCubsCopyingCutInTheMiddleLeavesBothFree(GameTestHelper helper) {
        TestClock.still(helper, 6.3);
        LeopardTortoiseTests.field(helper, 0, 0, 46, 46);
        herd(helper);
        List<LionEntity> all = family(helper);
        LionEntity[] hurt = {null};
        int[] at = {-1};
        helper.onEachTick(() -> {
            if (hurt[0] == null && all.stream().anyMatch(l -> l.isCub() && l.duet().on() && l.duet().clipTick() >= 100)) {
                hurt[0] = all.stream().filter(l -> !l.isCub() && l.duet().on() && l.duet().clipTick() >= 100).findFirst().orElse(null);
                if (hurt[0] != null) {
                    hurt[0].hurt(helper.getLevel().damageSources().generic(), 1.0F);
                    at[0] = hurt[0].tickCount;
                }
            }
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(at[0] >= 0 && hurt[0].tickCount > at[0] + 10, "not cut yet; " + all.stream().map(LionEntity::about).toList());
            helper.assertTrue(!hurt[0].duet().on() && !hurt[0].about().contains("copy her") && all.stream().noneMatch(l -> l.isCub() && l.duet().on()),
                    "still in it; " + all.stream().map(LionEntity::about).toList());
        });
    }
}
