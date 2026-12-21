package com.antcolonies.savanna.gametest;

import com.antcolonies.gametest.TestClock;
import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.animal.Grazing;
import com.antcolonies.savanna.animal.SavannaLocustEntity;
import com.antcolonies.savanna.animal.SmallCreature;
import com.antcolonies.savanna.registry.SavannaEntities;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The savanna locust (2026-12-08, {@code docs/plans/prey-batch-2-game.md} step 1): it leaps away from a player by day and
 * by night (crouch, kick-off, flight, glide down, landing), grazes green grass in its hours and sits still in the grass at
 * night, leaps up a step and down again on its route (it has no block moves), and walks at its clip's own pace. Each test
 * lays its own flat grass field ({@link SmallCreatureTests#field}: stone at relative y 0, grass at y 1; they stand at y 2),
 * with sky access, and keeps its own still clock.
 */
@GameTestHolder(SavannaMod.MODID)
@PrefixGameTestTemplate(false)
public class SavannaLocustTests {
    static final int GROUND = 1, FEET = 2;

    /** Short grass over the whole field from x0, z0 to x1, z1 (relative): a meadow, as most of a savanna is. */
    private static void meadow(GameTestHelper helper, int x0, int z0, int x1, int z1) {
        for (int x = x0; x <= x1; x++) {
            for (int z = z0; z <= z1; z++) {
                helper.getLevel().setBlock(helper.absolutePos(new BlockPos(x, FEET, z)), Blocks.SHORT_GRASS.defaultBlockState(), 2);
            }
        }
    }

    // --- its leap ---------------------------------------------------------------------------------------------------

    /**
     * A locust in a meadow, a survival player put 2 blocks from it: it crouches, kicks off, flies, glides down and lands, in
     * that order, 5 or more blocks from where it was and 4 or more from the player, on the ground; its box never in a block.
     */
    private static void leapsAwayFromAPlayer(GameTestHelper helper, double hour) {
        ServerLevel level = helper.getLevel();
        TestClock.still(helper, hour);
        SmallCreatureTests.field(helper, 0, 0, 32, 32);
        meadow(helper, 0, 0, 32, 32);
        SavannaLocustEntity l = SmallCreatureTests.creature(helper, SavannaEntities.SAVANNA_LOCUST.get(), 16.5, FEET, 16.5);
        ServerPlayer[] p = {null};
        Vec3[] from = {null};
        long[] first = {-1, -1, -1, -1, -1, -1, -1};
        long[] downAt = {-1};
        helper.onEachTick(() -> {
            long t = helper.getTick();
            helper.assertTrue(level.noCollision(l, l.getBoundingBox().deflate(0.01)), "the locust is inside a block at "
                    + SmallCreatureTests.rel(helper, l.position()));
            if (t == 20) {
                from[0] = l.position();
                Vec3 r = SmallCreatureTests.rel(helper, l.position());
                p[0] = SmallCreatureTests.player(helper, r.x + 2.0, r.z);
            }
            byte d = l.doing();
            if (t >= 20 && first[d] < 0) {
                first[d] = t;
            }
            if (first[SavannaLocustEntity.LAND] >= 0 && downAt[0] < 0 && !l.flying()) {
                downAt[0] = t;
            }
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(downAt[0] >= 0, "the locust has not leapt and landed yet: " + l.about());
            helper.assertTrue(first[SavannaLocustEntity.CHARGE] >= 0 && first[SavannaLocustEntity.LAUNCH] > first[SavannaLocustEntity.CHARGE]
                    && first[SavannaLocustEntity.FLY] > first[SavannaLocustEntity.LAUNCH]
                    && first[SavannaLocustEntity.GLIDE] > first[SavannaLocustEntity.FLY]
                    && first[SavannaLocustEntity.LAND] > first[SavannaLocustEntity.GLIDE],
                    "the locust's leap went out of order (crouch, kick-off, fly, glide, land at ticks " + first[SavannaLocustEntity.CHARGE]
                            + ", " + first[SavannaLocustEntity.LAUNCH] + ", " + first[SavannaLocustEntity.FLY] + ", "
                            + first[SavannaLocustEntity.GLIDE] + ", " + first[SavannaLocustEntity.LAND] + ")");
            double off = Math.hypot(l.getX() - from[0].x, l.getZ() - from[0].z);
            helper.assertTrue(off >= 5.0, "the locust leapt only " + String.format("%.2f", off) + " blocks");
            helper.assertTrue(l.distanceTo(p[0]) >= 4.0, "the locust landed " + String.format("%.2f", l.distanceTo(p[0])) + " blocks from the player");
            helper.assertTrue(l.onGround(), "the locust is not on the ground after its leap: " + l.about());
            SavannaMod.LOGGER.info("[locust] at {}:00 leapt {} blocks: crouch at {}, kick-off {}, fly {}, glide {}, land {}, down {}",
                    (int) hour, String.format("%.2f", off), first[SavannaLocustEntity.CHARGE] - 20, first[SavannaLocustEntity.LAUNCH] - 20,
                    first[SavannaLocustEntity.FLY] - 20, first[SavannaLocustEntity.GLIDE] - 20, first[SavannaLocustEntity.LAND] - 20, downAt[0] - 20);
            SmallCreatureTests.gone(helper, p[0]);
        });
    }

    @GameTest(template = "arena", timeoutTicks = 400, skyAccess = true)
    public static void theLocustLeapsAwayFromAPlayerByDay(GameTestHelper helper) {
        leapsAwayFromAPlayer(helper, 12.0);
    }

    /** At night it sits in the grass, and leaps away all the same (real grasshoppers jump in the dark). */
    @GameTest(template = "arena", timeoutTicks = 400, skyAccess = true)
    public static void theLocustLeapsAwayFromAPlayerAtNight(GameTestHelper helper) {
        leapsAwayFromAPlayer(helper, 22.0);
    }

    /** Saved in mid-leap and loaded again, it comes down to the ground and does not hang in the air for good. */
    @GameTest(template = "arena", timeoutTicks = 600, skyAccess = true)
    public static void aLocustSavedInTheAirComesDownAfterTheLoad(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        TestClock.still(helper, 12.0);
        SmallCreatureTests.field(helper, 0, 0, 32, 32);
        SavannaLocustEntity l = SmallCreatureTests.creature(helper, SavannaEntities.SAVANNA_LOCUST.get(), 16.5, FEET, 16.5);
        SavannaLocustEntity[] loaded = {null};
        helper.onEachTick(() -> {
            if (loaded[0] == null && l.onGround() && !l.flying()) {
                l.flyAwayFromForTests(l.position().add(1, 0, 0));
            }
            if (loaded[0] == null && l.isNoGravity() && l.getY() > helper.absolutePos(new BlockPos(0, FEET, 0)).getY() + 0.5) {
                net.minecraft.nbt.CompoundTag tag = new net.minecraft.nbt.CompoundTag();
                l.saveWithoutId(tag);
                l.discard();
                loaded[0] = SavannaEntities.SAVANNA_LOCUST.get().create(level);
                loaded[0].load(tag);
                loaded[0].setUUID(java.util.UUID.randomUUID());
                level.addFreshEntity(loaded[0]);
            }
        });
        helper.succeedWhen(() -> helper.assertTrue(loaded[0] != null && loaded[0].onGround(),
                loaded[0] == null ? "it never flew: " + l.about() : "it hangs in the air: " + loaded[0].about()));
    }

    // --- its day ----------------------------------------------------------------------------------------------------

    /**
     * At 10:00 a locust on bare grass beside a patch of short grass walks into it and grazes there ({@code graze_chomp},
     * standing in a plant it eats); at 20:00 it sits still in the grass (calm, in a plant it hides in, not moving for 2 s).
     */
    @GameTest(template = "arena", timeoutTicks = 1400, skyAccess = true)
    public static void theLocustGrazesByDayAndSitsInTheGrassAtNight(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        TestClock clock = TestClock.still(helper, 10.0);
        SmallCreatureTests.field(helper, 0, 0, 16, 16);
        for (int x = 9; x <= 11; x++) {
            for (int z = 7; z <= 9; z++) {
                level.setBlock(helper.absolutePos(new BlockPos(x, FEET, z)), Blocks.SHORT_GRASS.defaultBlockState(), 2);
            }
        }
        SavannaLocustEntity l = SmallCreatureTests.creature(helper, SavannaEntities.SAVANNA_LOCUST.get(), 7.8, FEET, 8.5);
        long[] grazedAt = {-1}, nightAt = {-1}, stillSince = {-1};
        Vec3[] last = {null};
        helper.onEachTick(() -> {
            long t = helper.getTick();
            if (grazedAt[0] < 0 && l.doing() == SavannaLocustEntity.GRAZE && Grazing.edible(level.getBlockState(l.blockPosition()))) {
                grazedAt[0] = t;
                clock.skipTo(20.0);
                nightAt[0] = t;
            }
            if (nightAt[0] >= 0 && t > nightAt[0] + 20) {
                boolean still = l.doing() == SmallCreature.CALM && last[0] != null && l.position().distanceToSqr(last[0]) < 1.0E-6;
                stillSince[0] = still ? (stillSince[0] < 0 ? t : stillSince[0]) : -1;
            }
            last[0] = l.position();
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(grazedAt[0] >= 0, "the locust has not grazed the grass yet: " + l.about());
            helper.assertTrue(stillSince[0] >= 0 && helper.getTick() - stillSince[0] >= 40,
                    "the locust is not sitting still at night: " + l.about());
            helper.assertTrue(Grazing.edible(level.getBlockState(l.blockPosition())),
                    "the locust is not in the grass at night: in " + level.getBlockState(l.blockPosition()));
            SavannaMod.LOGGER.info("[locust] grazed after {} ticks; sitting still in the grass at night", grazedAt[0]);
        });
    }

    // --- over a step ------------------------------------------------------------------------------------------------

    /**
     * Led along a lane with a one-block step, a locust leaps up the step and later down it again (its crouch seen each
     * time), never climbing it on foot (never more than 0.3 blocks up in a tick while calm on the ground), its box never in
     * a block; it ends on the low ground past the step.
     */
    @GameTest(template = "arena", timeoutTicks = 2400, skyAccess = true)
    public static void theLocustLeapsUpAStepAndDownAgain(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        TestClock.still(helper, 10.0);
        SmallCreatureTests.field(helper, 0, 0, 24, 10);
        for (int x = 12; x <= 24; x++) {
            for (int z = 0; z <= 10; z++) {
                level.setBlock(helper.absolutePos(new BlockPos(x, FEET, z)), Blocks.GRASS_BLOCK.defaultBlockState(), 2);
                level.setBlock(helper.absolutePos(new BlockPos(x, GROUND, z)), Blocks.DIRT.defaultBlockState(), 2);
            }
        }
        SavannaLocustEntity l = SmallCreatureTests.creature(helper, SavannaEntities.SAVANNA_LOCUST.get(), 10.3, FEET, 5.5);
        l.led = true;
        int[] leaps = {0};
        boolean[] up = {false}, back = {false};
        double[] worst = {0.0};
        byte[] was = {SmallCreature.CALM};
        double[] lastY = {l.getY()};
        helper.onEachTick(() -> {
            helper.assertTrue(level.noCollision(l, l.getBoundingBox().deflate(0.01)), "the locust is inside a block at "
                    + SmallCreatureTests.rel(helper, l.position()));
            byte d = l.doing();
            if (d == SavannaLocustEntity.CHARGE && was[0] != SavannaLocustEntity.CHARGE) {
                leaps[0]++;
            }
            was[0] = d;
            if (!l.flying()) {
                worst[0] = Math.max(worst[0], l.getY() - lastY[0]);
            }
            lastY[0] = l.getY();
            Vec3 r = SmallCreatureTests.rel(helper, l.position());
            if (!up[0] && !l.flying() && l.onGround() && r.y > FEET + 0.9 && r.x >= 12.5) {
                up[0] = true;
                l.getNavigation().stop();
            }
            if (up[0] && !back[0] && !l.flying() && l.onGround() && r.y < FEET + 0.1 && r.x <= 11.5) {
                back[0] = true;
            }
            if (!l.flying() && l.getNavigation().isDone() && !back[0]) {
                BlockPos to = helper.absolutePos(up[0] ? new BlockPos(9, FEET, 5) : new BlockPos(14, FEET + 1, 5));
                l.getNavigation().moveTo(to.getX() + 0.5, to.getY(), to.getZ() + 0.5, l.speedFor(l.pace("walk")));
            }
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(up[0], "the locust has not got up the step yet: " + l.about());
            helper.assertTrue(back[0], "the locust has not got back down the step yet: " + l.about());
            helper.assertTrue(leaps[0] >= 2, "the locust crouched for only " + leaps[0] + " leaps (one up, one down)");
            helper.assertTrue(worst[0] <= 0.3, "the locust climbed " + String.format("%.2f", worst[0]) + " blocks in a tick on foot");
            SavannaMod.LOGGER.info("[locust] over the step and back in {} leaps by tick {}", leaps[0], helper.getTick());
        });
    }

    // --- its pace ---------------------------------------------------------------------------------------------------

    /** Led along a flat lane at its walk, it keeps its clip's own pace (its body plan's speed at its drawn scale) within a fifth, timed over 2 blocks; it never leaps on the flat. */
    @GameTest(template = "arena", timeoutTicks = 2000, skyAccess = true)
    public static void theLocustWalksAtItsClipsPace(GameTestHelper helper) {
        TestClock.still(helper, 10.0);
        SmallCreatureTests.field(helper, 0, 0, 12, 4);
        SavannaLocustEntity l = SmallCreatureTests.creature(helper, SavannaEntities.SAVANNA_LOCUST.get(), 2.5, FEET, 2.5);
        l.led = true;
        double pace = l.pace("walk");
        long[] at = {-1, -1};
        boolean[] leapt = {false};
        helper.onEachTick(() -> {
            leapt[0] |= l.flying();
            if (l.getNavigation().isDone() && at[1] < 0) {
                BlockPos to = helper.absolutePos(new BlockPos(10, FEET, 2));
                l.getNavigation().moveTo(to.getX() + 0.5, to.getY(), to.getZ() + 0.5, l.speedFor(pace));
            }
            double x = SmallCreatureTests.rel(helper, l.position()).x;
            if (at[0] < 0 && x >= 4.0) {
                at[0] = helper.getTick();
            }
            if (at[1] < 0 && x >= 6.0) {
                at[1] = helper.getTick();
            }
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(at[1] >= 0, "the locust has not walked past x 6 yet: " + l.about());
            helper.assertFalse(leapt[0], "the locust leapt on the flat");
            double bps = 2.0 / ((at[1] - at[0]) / 20.0);
            helper.assertTrue(bps >= pace * 0.8 && bps <= pace * 1.2, "the locust walked " + String.format("%.3f", bps)
                    + " blocks a second, not its clip's " + String.format("%.3f", pace));
            SavannaMod.LOGGER.info("[locust] walked {} blocks a second (clip {})", String.format("%.3f", bps), String.format("%.3f", pace));
        });
    }
}
