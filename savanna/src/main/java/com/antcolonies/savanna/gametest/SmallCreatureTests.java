package com.antcolonies.savanna.gametest;

import java.util.ArrayList;
import java.util.List;

import com.antcolonies.animal.Sex;
import com.antcolonies.gametest.TestClock;
import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.animal.ArmoredGroundCricketEntity;
import com.antcolonies.savanna.animal.KingBaboonSpiderEntity;
import com.antcolonies.savanna.animal.PicassoShieldBugEntity;
import com.antcolonies.savanna.animal.SmallCreature;
import com.antcolonies.savanna.animal.SunBeetleEntity;
import com.antcolonies.savanna.registry.SavannaEntities;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The King Baboon spider and the three prey insects (2026-12-03, {@code docs/plans/tarantula-and-prey-game.md}, step 1):
 * each walks at its clips' own paces, goes up and down a block on Neon's step moves, and answers what comes near as its
 * kind does (the spider rears, rasps and bites; the cricket hunkers and nips when touched; the shield bug flattens with a
 * stink and runs when kept near; the sun beetle flies to a flower and lands there, and flies off from a player). Each test
 * lays its own flat grass field (stone at relative y 0, grass at y 1; they stand at y 2), with sky access, and keeps its
 * own still clock.
 */
@GameTestHolder(SavannaMod.MODID)
@PrefixGameTestTemplate(false)
public class SmallCreatureTests {
    /** The ground's top block (relative y), and where their feet stand. */
    static final int GROUND = 1, FEET = 2;

    /** A flat field from x0, z0 to x1, z1 (relative): stone under grass, open air over it. */
    private static void field(GameTestHelper helper, int x0, int z0, int x1, int z1) {
        ServerLevel level = helper.getLevel();
        for (int x = x0; x <= x1; x++) {
            for (int z = z0; z <= z1; z++) {
                level.setBlock(helper.absolutePos(new BlockPos(x, 0, z)), Blocks.STONE.defaultBlockState(), 2);
                level.setBlock(helper.absolutePos(new BlockPos(x, GROUND, z)), Blocks.GRASS_BLOCK.defaultBlockState(), 2);
            }
        }
    }

    /** A grown one of this kind, a female of its usual size 1, standing at x, z (relative) facing along x (its goals on). */
    static <T extends SmallCreature> T creature(GameTestHelper helper, EntityType<T> type, double x, double y, double z) {
        ServerLevel level = helper.getLevel();
        T c = type.create(level);
        BlockPos at = helper.absolutePos(BlockPos.containing(x, y, z));
        Vec3 abs = Vec3.atLowerCornerOf(helper.absolutePos(BlockPos.ZERO)).add(x, y, z);
        c.moveTo(abs.x, abs.y, abs.z, -90.0F, 0.0F);
        c.yBodyRot = -90.0F;
        c.yHeadRot = -90.0F;
        c.finalizeSpawn(level, level.getCurrentDifficultyAt(at), MobSpawnType.SPAWN_EGG, null);
        c.life().setUp(false, Sex.FEMALE, level.getRandom());
        c.life().setOwnSize(1.0F);
        c.life().apply();
        c.setHome(at);
        c.setPersistenceRequired();
        level.addFreshEntity(c);
        return c;
    }

    /** A test player in survival (the game's own plays in creative) standing at x, z (relative), not crouching. */
    private static ServerPlayer player(GameTestHelper helper, double x, double z) {
        ServerPlayer p = MatabeleDefenceTests.survivalPlayer(helper);
        place(helper, p, x, z);
        return p;
    }

    private static void place(GameTestHelper helper, ServerPlayer p, double x, double z) {
        BlockPos o = helper.absolutePos(new BlockPos(0, FEET, 0));
        p.moveTo(o.getX() + x, o.getY(), o.getZ() + z, 90.0F, 0.0F);
    }

    /** Takes a test player out of the world (a player left behind changes later tests). */
    private static void gone(GameTestHelper helper, ServerPlayer p) {
        helper.getLevel().getServer().getPlayerList().remove(p);
    }

    private static Vec3 rel(GameTestHelper helper, Vec3 at) {
        return at.subtract(Vec3.atLowerCornerOf(helper.absolutePos(BlockPos.ZERO)));
    }

    // --- paces --------------------------------------------------------------------------------------------------------

    /**
     * All four, led along a lane each at their walk and at their fast walk: each keeps its clip's own pace (its body
     * plan's speed at its drawn scale) within a fifth, timed over 4 blocks once on its way.
     */
    @GameTest(template = "arena", timeoutTicks = 1400, skyAccess = true)
    public static void smallCreaturesWalkAtTheirClipsPaces(GameTestHelper helper) {
        TestClock.still(helper, 10.0);
        field(helper, 0, 0, 20, 26);
        List<EntityType<? extends SmallCreature>> kinds = List.of(SavannaEntities.KING_BABOON_SPIDER.get(),
                SavannaEntities.ARMORED_GROUND_CRICKET.get(), SavannaEntities.PICASSO_SHIELD_BUG.get(), SavannaEntities.SUN_BEETLE.get());
        String[] gaits = {"walk", "walk_fast"};
        List<SmallCreature> all = new ArrayList<>();
        List<String> names = new ArrayList<>();
        List<double[]> times = new ArrayList<>();   // {pace, tick at x 4, tick at x 8}
        int lane = 0;
        for (EntityType<? extends SmallCreature> kind : kinds) {
            for (String gait : gaits) {
                double z = 1.5 + lane * 3;
                SmallCreature c = creature(helper, kind, 2.5, FEET, z);
                c.led = true;
                all.add(c);
                names.add(c.model() + " " + gait);
                times.add(new double[] {c.pace(gait), -1, -1});
                lane++;
            }
        }
        helper.onEachTick(() -> {
            for (int i = 0; i < all.size(); i++) {
                SmallCreature c = all.get(i);
                double[] t = times.get(i);
                if (c.getNavigation().isDone() && t[2] < 0) {
                    BlockPos to = helper.absolutePos(BlockPos.containing(16.5, FEET, 1.5 + i * 3));
                    c.getNavigation().moveTo(to.getX() + 0.5, to.getY(), to.getZ() + 0.5, c.speedFor(t[0]));
                }
                double x = rel(helper, c.position()).x;
                if (t[1] < 0 && x >= 6.0) {
                    t[1] = helper.getTick();
                }
                if (t[2] < 0 && x >= 10.0) {
                    t[2] = helper.getTick();
                }
            }
        });
        helper.succeedWhen(() -> {
            StringBuilder log = new StringBuilder();
            for (int i = 0; i < all.size(); i++) {
                double[] t = times.get(i);
                helper.assertTrue(t[2] >= 0, names.get(i) + " has not walked 8 blocks yet: " + all.get(i).about());
                double bps = 4.0 / ((t[2] - t[1]) / 20.0);
                helper.assertTrue(bps >= t[0] * 0.8 && bps <= t[0] * 1.2,
                        names.get(i) + " walked " + String.format("%.3f", bps) + " blocks a second, not its clip's " + String.format("%.3f", t[0]));
                log.append(String.format("%s %.3f (clip %.3f); ", names.get(i), bps, t[0]));
            }
            SavannaMod.LOGGER.info("[small creatures] paces: {}", log);
        });
    }

    // --- turning as they walk (BUGS 566) -------------------------------------------------------------------------------

    /**
     * All four, led at their walk to a place behind them round the end of a wall: each turns at most its walking turn a
     * tick ({@link SmallCreature#walkTurn}: its feet slide about half a model px) on its way, sets off turning as it walks
     * and gets round both corners, and gets there (never circling a point). Shown to fail on the old turn (Minecraft's
     * move control, 30 degrees a tick).
     */
    @GameTest(template = "arena", timeoutTicks = 1600, skyAccess = true)
    public static void smallCreaturesTurnGentlyAsTheyWalk(GameTestHelper helper) {
        TestClock.still(helper, 10.0);
        field(helper, 0, 0, 20, 26);
        List<EntityType<? extends SmallCreature>> kinds = List.of(SavannaEntities.KING_BABOON_SPIDER.get(),
                SavannaEntities.ARMORED_GROUND_CRICKET.get(), SavannaEntities.PICASSO_SHIELD_BUG.get(), SavannaEntities.SUN_BEETLE.get());
        List<SmallCreature> all = new ArrayList<>();
        List<BlockPos> goals = new ArrayList<>();
        double[] most = new double[kinds.size()], allowed = new double[kinds.size()];
        float[] last = new float[kinds.size()];
        boolean[] there = new boolean[kinds.size()];
        for (int i = 0; i < kinds.size(); i++) {
            int z0 = 2 + i * 6;
            for (int z = z0 - 1; z <= z0 + 2; z++) {
                for (int y = FEET; y <= FEET + 1; y++) {
                    helper.getLevel().setBlock(helper.absolutePos(new BlockPos(9, y, z)), Blocks.STONE.defaultBlockState(), 2);
                }
            }
            SmallCreature c = creature(helper, kinds.get(i), 12.5, FEET, z0 + 0.5);
            c.led = true;
            all.add(c);
            goals.add(helper.absolutePos(new BlockPos(5, FEET, z0)));
            last[i] = c.getYRot();
            double walk = c.pace("walk");
            allowed[i] = c.walkTurn(walk / 20.0) + 0.01;
        }
        helper.onEachTick(() -> {
            for (int i = 0; i < all.size(); i++) {
                SmallCreature c = all.get(i);
                BlockPos g = goals.get(i);
                double left = Math.hypot(g.getX() + 0.5 - c.getX(), g.getZ() + 0.5 - c.getZ());
                if (left < 0.9) {
                    there[i] = true;
                }
                if (helper.getTick() == 5) {
                    com.antcolonies.animal.GoExactly.to(c, g.getX() + 0.5, g.getY(), g.getZ() + 0.5, c.speedFor(c.pace("walk")));
                }
                float yaw = c.getYRot();
                if (helper.getTick() > 6 && !there[i] && left > 1.5) {
                    most[i] = Math.max(most[i], Math.abs(net.minecraft.util.Mth.wrapDegrees(yaw - last[i])));
                }
                last[i] = yaw;
            }
        });
        helper.succeedWhen(() -> {
            StringBuilder log = new StringBuilder();
            for (int i = 0; i < all.size(); i++) {
                SmallCreature c = all.get(i);
                helper.assertTrue(there[i], "the " + c.model() + " has not got round the wall yet: " + c.about());
                helper.assertTrue(most[i] <= allowed[i], "the " + c.model() + " turned " + String.format("%.1f", most[i])
                        + " degrees in a tick on its way, more than its walking turn " + String.format("%.2f", allowed[i]));
                log.append(String.format("%s at most %.2f a tick (allowed %.2f); ", c.model(), most[i], allowed[i]));
            }
            SavannaMod.LOGGER.info("[small creatures] walking turns: {}", log);
        });
    }

    // --- up and down a block ------------------------------------------------------------------------------------------

    /** One of them at its fast walk up a one-block step and back down on a short lane, on its moves, never cut. */
    private static void stepsUpAndDown(GameTestHelper helper, EntityType<? extends SmallCreature> type) {
        TestClock.still(helper, 10.0);
        StepScene.lane(helper, 0, 0);
        SmallCreature c = creature(helper, type, StepScene.STEP_X - 6.0, StepScene.LOW_FEET, StepScene.MIDDLE);
        c.led = true;
        // (the lane sends it with Minecraft's own route, which ends a block short of its goal: sent a block past the line)
        StepScene.upAndDown(helper, c, c.rider(), c.speedFor(c.pace("walk_fast")), true, "the " + c.model(),
                StepScene.STEP_X + 5.0, StepScene.STEP_X - 7.0);
    }

    @GameTest(template = "arena", timeoutTicks = 2400, skyAccess = true)
    public static void aKingBaboonSpiderGoesUpAndDownABlockOnItsMoves(GameTestHelper helper) {
        stepsUpAndDown(helper, SavannaEntities.KING_BABOON_SPIDER.get());
    }

    @GameTest(template = "arena", timeoutTicks = 2400, skyAccess = true)
    public static void anArmoredGroundCricketGoesUpAndDownABlockOnItsMoves(GameTestHelper helper) {
        stepsUpAndDown(helper, SavannaEntities.ARMORED_GROUND_CRICKET.get());
    }

    @GameTest(template = "arena", timeoutTicks = 2400, skyAccess = true)
    public static void aPicassoShieldBugGoesUpAndDownABlockOnItsMoves(GameTestHelper helper) {
        stepsUpAndDown(helper, SavannaEntities.PICASSO_SHIELD_BUG.get());
    }

    @GameTest(template = "arena", timeoutTicks = 2400, skyAccess = true)
    public static void aSunBeetleGoesUpAndDownABlockOnItsMoves(GameTestHelper helper) {
        stepsUpAndDown(helper, SavannaEntities.SUN_BEETLE.get());
    }

    // --- the spider ---------------------------------------------------------------------------------------------------

    /**
     * A survival player stepping within 3 blocks makes the spider rear up ({@code threat_in}, then {@code threat_hold})
     * facing them; staying within its fangs' reach a second, they are bitten (hurt and poisoned); gone, it folds its
     * fangs away ({@code threat_out}) and is calm again.
     */
    @GameTest(template = "arena", timeoutTicks = 600, skyAccess = true)
    public static void theSpiderRearsAtAPlayerAndBitesOneWhoStays(GameTestHelper helper) {
        TestClock.still(helper, 10.0);
        field(helper, 0, 0, 20, 20);
        KingBaboonSpiderEntity s = creature(helper, SavannaEntities.KING_BABOON_SPIDER.get(), 10.5, FEET, 10.5);
        ServerPlayer[] p = {null};
        int[] rearedAt = {-1}, heldAt = {-1}, bitAt = {-1}, goneAt = {-1}, outAt = {-1}, calmAt = {-1};
        helper.onEachTick(() -> {
            long t = helper.getTick();
            if (t == 20) {
                p[0] = player(helper, 13.0, 10.5);         // 2.5 blocks off
            }
            if (p[0] == null) {
                return;
            }
            byte d = s.doing();
            if (rearedAt[0] < 0 && d == KingBaboonSpiderEntity.THREAT_IN) {
                rearedAt[0] = (int) t;
            }
            if (heldAt[0] < 0 && d == KingBaboonSpiderEntity.THREAT_HOLD) {
                heldAt[0] = (int) t;
                place(helper, p[0], 11.4, 10.5);           // into its fangs' reach
            }
            if (bitAt[0] < 0 && d == KingBaboonSpiderEntity.THREAT_BITE) {
                bitAt[0] = (int) t;
            }
            if (bitAt[0] >= 0 && goneAt[0] < 0 && t >= bitAt[0] + 30) {
                goneAt[0] = (int) t;
                gone(helper, p[0]);
            }
            if (goneAt[0] >= 0 && outAt[0] < 0 && d == KingBaboonSpiderEntity.THREAT_OUT) {
                outAt[0] = (int) t;
            }
            if (outAt[0] >= 0 && calmAt[0] < 0 && !s.displaying()) {
                calmAt[0] = (int) t;
            }
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(rearedAt[0] >= 0 && rearedAt[0] <= 60, "the spider did not rear at the player within 2 s: " + s.about());
            helper.assertTrue(heldAt[0] >= 0, "the spider never held its display: " + s.about());
            helper.assertTrue(bitAt[0] >= 0 && bitAt[0] - heldAt[0] <= 40, "the spider did not bite the player in its reach: " + s.about());
            helper.assertTrue(goneAt[0] >= 0, "waiting for the bite to land");
            helper.assertTrue(p[0].getHealth() < p[0].getMaxHealth(), "the bite did not hurt the player");
            helper.assertTrue(p[0].hasEffect(MobEffects.POISON) || p[0].getHealth() <= p[0].getMaxHealth() - 2.0F,
                    "the bite did not poison the player");
            helper.assertTrue(outAt[0] >= 0 && calmAt[0] >= 0 && calmAt[0] - goneAt[0] <= 80,
                    "the spider did not fold its fangs away and calm down after the player left: " + s.about());
            SavannaMod.LOGGER.info("[spider] reared after {} ticks, bit {} ticks after holding, calm {} ticks after the player left",
                    rearedAt[0] - 20, bitAt[0] - heldAt[0], calmAt[0] - goneAt[0]);
        });
    }

    // --- the cricket --------------------------------------------------------------------------------------------------

    /**
     * Out at night (22:00), a cricket hunkers ({@code threat_hunker}) at a survival player within 2 blocks, facing them;
     * touched, it nips them (half a heart) and scuttles 3 or more blocks off.
     */
    @GameTest(template = "arena", timeoutTicks = 600, skyAccess = true)
    public static void theCricketHunkersThenNipsAndRunsWhenTouched(GameTestHelper helper) {
        TestClock.still(helper, 22.0);
        field(helper, 0, 0, 24, 24);
        ArmoredGroundCricketEntity c = creature(helper, SavannaEntities.ARMORED_GROUND_CRICKET.get(), 12.5, FEET, 12.5);
        ServerPlayer[] p = {null};
        int[] hunkerAt = {-1}, touchAt = {-1}, fledAt = {-1};
        Vec3[] from = {null};
        helper.onEachTick(() -> {
            long t = helper.getTick();
            if (t == 20) {
                Vec3 r = rel(helper, c.position());
                p[0] = player(helper, r.x + 1.7, r.z);     // 1.7 blocks off
            }
            if (p[0] == null) {
                return;
            }
            if (hunkerAt[0] < 0 && c.doing() == ArmoredGroundCricketEntity.HUNKER) {
                hunkerAt[0] = (int) t;
            }
            if (hunkerAt[0] >= 0 && touchAt[0] < 0 && t >= hunkerAt[0] + 20) {
                touchAt[0] = (int) t;
                from[0] = c.position();
                Vec3 r = rel(helper, c.position());
                place(helper, p[0], r.x + 0.8, r.z);       // touching it
            }
            if (touchAt[0] >= 0 && fledAt[0] < 0 && c.fleeing()) {
                fledAt[0] = (int) t;
            }
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(hunkerAt[0] >= 0 && hunkerAt[0] <= 60, "the cricket did not hunker within 2 s: " + c.about());
            helper.assertTrue(fledAt[0] >= 0 && fledAt[0] - touchAt[0] <= 20, "the touched cricket did not run: " + c.about());
            helper.assertTrue(p[0].getHealth() < p[0].getMaxHealth(), "the cricket did not nip the player who touched it");
            double off = Math.hypot(c.getX() - from[0].x, c.getZ() - from[0].z);
            helper.assertTrue(off >= 3.0, "the cricket is only " + off + " blocks from where it was touched");
            SavannaMod.LOGGER.info("[cricket] hunkered after {} ticks, ran {} ticks after the touch, {} blocks off", hunkerAt[0] - 20,
                    fledAt[0] - touchAt[0], off);
            gone(helper, p[0]);
        });
    }

    /**
     * The insects' creeping rule (the hunt plan's part A): out at night (22:00), a cricket feeding on its grass does not
     * notice a spider creeping up at 0.12 blocks a second to 1.2 blocks off (inside its 2-block reach) and holding still
     * there 2 s; once the spider walks off at 0.31 blocks a second it hunkers within a second. The spider is moved a
     * set step a tick (its own mind off), so its speed is exact.
     */
    @GameTest(template = "arena", timeoutTicks = 600, skyAccess = true)
    public static void aCreepingSpiderIsNotNoticedButAWalkingOneIs(GameTestHelper helper) {
        TestClock.still(helper, 22.0);
        field(helper, 0, 0, 24, 24);
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                helper.setBlock(new BlockPos(12 + dx, FEET, 12 + dz), Blocks.SHORT_GRASS.defaultBlockState());
            }
        }
        ArmoredGroundCricketEntity c = creature(helper, SavannaEntities.ARMORED_GROUND_CRICKET.get(), 12.5, FEET, 12.5);
        KingBaboonSpiderEntity s = creature(helper, SavannaEntities.KING_BABOON_SPIDER.get(), 12.5 - 2.4, FEET, 12.5);
        s.led = true;
        final double creep = 0.12 / 20.0, walk = 0.31 / 20.0;
        int[] phase = {0}, heldFrom = {-1}, walkFrom = {-1}, hunkerAt = {-1}, noticedInCreep = {-1};
        double[] closest = {99.0};
        helper.onEachTick(() -> {
            long t = helper.getTick();
            double d = Math.hypot(s.getX() - c.getX(), s.getZ() - c.getZ());
            boolean hunkered = c.doing() == ArmoredGroundCricketEntity.HUNKER || c.dangerForTests() == s;
            if (phase[0] <= 1 && hunkered && noticedInCreep[0] < 0) {
                noticedInCreep[0] = (int) t;
            }
            if (t < 20) {
                return;
            }
            // the spider always faces the cricket; it creeps in, holds, then walks off the way it came
            float yaw = (float) (Mth.atan2(c.getZ() - s.getZ(), c.getX() - s.getX()) * Mth.RAD_TO_DEG) - 90.0F;
            s.setYRot(yaw);
            s.yBodyRot = yaw;
            s.yHeadRot = yaw;
            double ux = (c.getX() - s.getX()) / Math.max(1e-6, d), uz = (c.getZ() - s.getZ()) / Math.max(1e-6, d);
            if (phase[0] == 0) {
                double step = Math.min(creep, d - 1.2);
                s.setPos(s.getX() + ux * step, s.getY(), s.getZ() + uz * step);
                closest[0] = Math.min(closest[0], d);
                if (d - 1.2 <= 1e-4) {
                    phase[0] = 1;
                    heldFrom[0] = (int) t;
                }
            } else if (phase[0] == 1) {
                if (t >= heldFrom[0] + 40) {
                    phase[0] = 2;
                    walkFrom[0] = (int) t;
                }
            } else {
                s.setPos(s.getX() - ux * walk, s.getY(), s.getZ() - uz * walk);
                if (hunkerAt[0] < 0 && hunkered) {
                    hunkerAt[0] = (int) t;
                }
            }
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(phase[0] == 2 && walkFrom[0] >= 0, "the spider has not crept in and held yet: " + s.about());
            helper.assertTrue(closest[0] <= 1.21, "the spider got only " + closest[0] + " blocks from the cricket");
            helper.assertTrue(noticedInCreep[0] < 0, "the cricket noticed the creeping spider at tick " + noticedInCreep[0] + ": "
                    + c.about());
            helper.assertTrue(hunkerAt[0] >= 0 && hunkerAt[0] - walkFrom[0] <= 20,
                    "the cricket did not notice the spider walking off within a second: " + c.about());
            SavannaMod.LOGGER.info("[creep] the spider crept to {} blocks unnoticed, held 2 s; walking off it was noticed after {} ticks",
                    String.format("%.2f", closest[0]), hunkerAt[0] - walkFrom[0]);
        });
    }

    // --- the shield bug -----------------------------------------------------------------------------------------------

    /**
     * Out by day (10:00), a shield bug flattens its dome ({@code stink_hunker}) at a player within 1.5 blocks; kept near,
     * it scuttles off within 6 s, out of the player's reach (past 2.25 blocks, where its watch lets a danger go).
     */
    @GameTest(template = "arena", timeoutTicks = 800, skyAccess = true)
    public static void theShieldBugFlattensThenRunsWhenKeptNear(GameTestHelper helper) {
        TestClock.still(helper, 10.0);
        field(helper, 0, 0, 24, 24);
        PicassoShieldBugEntity b = creature(helper, SavannaEntities.PICASSO_SHIELD_BUG.get(), 12.5, FEET, 12.5);
        ServerPlayer[] p = {null};
        int[] hunkerAt = {-1}, fledAt = {-1};
        Vec3[] from = {null};
        helper.onEachTick(() -> {
            long t = helper.getTick();
            if (t == 20) {
                from[0] = b.position();
                Vec3 r = rel(helper, b.position());
                p[0] = player(helper, r.x + 1.3, r.z);     // 1.3 blocks off, out of its touch
            }
            if (p[0] == null) {
                return;
            }
            if (hunkerAt[0] < 0 && b.doing() == PicassoShieldBugEntity.HUNKER) {
                hunkerAt[0] = (int) t;
            }
            if (fledAt[0] < 0 && b.fleeing()) {
                fledAt[0] = (int) t;
            }
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(hunkerAt[0] >= 0 && hunkerAt[0] <= 60, "the shield bug did not flatten within 2 s: " + b.about());
            helper.assertTrue(fledAt[0] >= 0 && fledAt[0] - hunkerAt[0] <= 120, "the shield bug kept near did not run: " + b.about());
            double off = Math.hypot(b.getX() - from[0].x, b.getZ() - from[0].z), fromPlayer = b.distanceTo(p[0]);
            helper.assertTrue(fromPlayer > 1.5 * 1.5, "the shield bug ran only to " + fromPlayer + " blocks from the player (its watch holds a danger to 2.25)");
            SavannaMod.LOGGER.info("[shield bug] flattened after {} ticks, ran after {} more, {} blocks off, {} from the player", hunkerAt[0] - 20,
                    fledAt[0] - hunkerAt[0], off, fromPlayer);
            gone(helper, p[0]);
        });
    }

    // --- the sun beetle -----------------------------------------------------------------------------------------------

    /**
     * Out by day (10:00), a sun beetle 10 blocks from the only flower takes off ({@code buzz_takeoff}), flies there
     * ({@code buzz_fly}, up over a block wall on the way), lands ({@code buzz_land}) on the flower and nibbles it; its box
     * is never in a block.
     */
    @GameTest(template = "arena", timeoutTicks = 800, skyAccess = true)
    public static void theSunBeetleFliesToAFlowerAndLandsOnIt(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        TestClock.still(helper, 10.0);
        field(helper, 0, 0, 24, 24);
        BlockPos flower = helper.absolutePos(new BlockPos(16, FEET, 12));
        level.setBlock(flower, Blocks.DANDELION.defaultBlockState(), 2);
        for (int z = 10; z <= 14; z++) {
            level.setBlock(helper.absolutePos(new BlockPos(11, FEET, z)), Blocks.STONE.defaultBlockState(), 2);
            level.setBlock(helper.absolutePos(new BlockPos(11, FEET + 1, z)), Blocks.STONE.defaultBlockState(), 2);
        }
        SunBeetleEntity b = creature(helper, SavannaEntities.SUN_BEETLE.get(), 6.5, FEET, 12.5);
        boolean[] tookOff = {false}, flew = {false}, landed = {false};
        double[] highest = {0};
        helper.onEachTick(() -> {
            helper.assertTrue(level.noCollision(b, b.getBoundingBox().deflate(0.01)), "the beetle is inside a block at " + rel(helper, b.position()));
            byte d = b.doing();
            tookOff[0] |= d == SunBeetleEntity.TAKEOFF;
            flew[0] |= d == SunBeetleEntity.FLY;
            landed[0] |= d == SunBeetleEntity.LAND;
            highest[0] = Math.max(highest[0], rel(helper, b.position()).y - FEET);
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(tookOff[0] && flew[0] && landed[0], "the beetle did not take off, fly and land: " + b.about());
            helper.assertTrue(highest[0] >= 2.0, "the beetle flew only " + highest[0] + " blocks up (a wall 2 high on its way)");
            double off = Math.hypot(b.getX() - flower.getX() - 0.5, b.getZ() - flower.getZ() - 0.5);
            helper.assertTrue(b.doing() == SunBeetleEntity.NIBBLE && off < 0.35 && b.onGround(),
                    "the beetle is not nibbling at the flower (" + String.format("%.2f", off) + " off): " + b.about());
            SavannaMod.LOGGER.info("[sun beetle] flew {} blocks up, nibbling at the flower after {} ticks", highest[0], helper.getTick());
        });
    }

    /**
     * A player coming within 2.5 blocks of a sun beetle nibbling at a flower by day: it flies off, lands 6 or more blocks
     * away, and does not fly straight back to that flower.
     */
    @GameTest(template = "arena", timeoutTicks = 600, skyAccess = true)
    public static void theSunBeetleFliesOffFromAPlayer(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        TestClock.still(helper, 10.0);
        field(helper, 0, 0, 32, 32);
        level.setBlock(helper.absolutePos(new BlockPos(16, FEET, 16)), Blocks.POPPY.defaultBlockState(), 2);
        SunBeetleEntity b = creature(helper, SavannaEntities.SUN_BEETLE.get(), 16.5, FEET, 16.5);
        ServerPlayer[] p = {null};
        Vec3[] from = {null};
        boolean[] flew = {false};
        int[] downAt = {-1};
        helper.onEachTick(() -> {
            long t = helper.getTick();
            helper.assertTrue(level.noCollision(b, b.getBoundingBox().deflate(0.01)), "the beetle is inside a block at " + rel(helper, b.position()));
            if (t == 20) {
                from[0] = b.position();
                Vec3 r = rel(helper, b.position());
                p[0] = player(helper, r.x + 2.0, r.z);
            }
            flew[0] |= b.doing() == SunBeetleEntity.FLY;
            if (flew[0] && downAt[0] < 0 && b.doing() == SunBeetleEntity.LAND) {
                downAt[0] = (int) t;
            }
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(flew[0] && downAt[0] >= 0, "the beetle did not fly off and land: " + b.about());
            double off = Math.hypot(b.getX() - from[0].x, b.getZ() - from[0].z);
            helper.assertTrue(off >= 6.0, "the beetle landed only " + off + " blocks from where it was");
            helper.assertTrue(b.leftForTests(BlockPos.containing(from[0])), "the beetle did not give up the flower it was scared off");
            SavannaMod.LOGGER.info("[sun beetle] flew off {} blocks, down {} ticks after the player came", off, downAt[0] - 20);
            gone(helper, p[0]);
        });
    }
}
