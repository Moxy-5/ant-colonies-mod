package com.antcolonies.savanna.gametest;

import com.antcolonies.gametest.TestIsolation;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import com.antcolonies.colony.Colony;
import com.antcolonies.colony.NestPlan;
import com.antcolonies.entity.LostLegEntity;
import com.antcolonies.entity.body.LostLegs;
import com.antcolonies.gametest.TestAnts;
import com.antcolonies.gametest.TestClock;
import com.antcolonies.gametest.TestScenes;
import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.entity.MatabeleEntity;
import com.antcolonies.savanna.entity.TermiteSoldierEntity;
import com.antcolonies.savanna.entity.TermiteWorkerEntity;
import com.antcolonies.savanna.registry.SavannaBlocks;
import com.antcolonies.savanna.registry.SavannaEntities;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The shared fight system's first pieces (M8 steps 2a and 2b, {@code docs/plans/m8-matabele.md}): the health and damage
 * of each body come from its species file's {@code fight} numbers; a Matabele sent to fight stings a termite and the
 * termite falls paralysed, alive (the venom, not the wound), and is not stung again; a termite soldier's bite hurts a
 * Matabele by the soldier's damage and does not paralyse it; a Matabele major bites open the mud over a termite it
 * cannot reach and stings it. The termite soldiers, major and minor, are stung still too (the user's ask, 2026-10-25:
 * the fights are tested on the soldier bodies as well as the worker's).
 *
 * <p>M8 fight polish, round A: a blow plays its clip and lands only at the sting moment (the termite falls no sooner
 * than {@link #STING_MOMENT} ticks after the blow began), the venom then takes the termite's {@code venom_ticks} to fell
 * it (it staggers, then lies paralysed), and an ant on a wall never strikes (the user's rule).
 *
 * <p>Round B: grabs can fail (a termite twists away, a soldier bites first); a ten-ant skirmish at a feeding spot lasts
 * minutes, with workers fleeing down the holes ({@link #tenMatabelesAtAFeedingSpotTakeMinutesAndManyTermitesEscape}).
 */
@GameTestHolder(SavannaMod.MODID)
@PrefixGameTestTemplate(false)
public class MatabeleFightTests {
    /** Ticks from the start of a Matabele's blow to its sting going in (attack_a and attack_b, {@code MatabeleEntity}). */
    private static final int STING_MOMENT = 11;
    /** The venom's time on a termite worker (macrotermes.json, {@code venom_ticks}). */
    private static final int WORKER_VENOM = 50;

    /**
     * The user's rule (M8 fight polish, round A): nothing strikes unless standing on a floor. A termite sits on top of a
     * block two high; the Matabele sent at it climbs the side, and on the wall, with the termite within reach, it never
     * begins a blow; once on top it stings it.
     */
    @GameTest(template = "arena", timeoutTicks = 1600, skyAccess = true)
    public static void matabeleOnAWallNeverStrikes(GameTestHelper helper) {
        floor(helper);
        for (int x = 7; x <= 9; x++) {
            for (int z = 5; z <= 7; z++) {
                helper.setBlock(x, 1, z, Blocks.STONE);
                helper.setBlock(x, 2, z, Blocks.STONE);
            }
        }
        TermiteWorkerEntity worker = TestAnts.lone(helper, SavannaEntities.TERMITE_WORKER.get(), 8, 3, 6);
        MatabeleEntity minor = TestAnts.loneWithAMind(helper, SavannaEntities.MATABELE_MINOR.get(), 3, 1, 6);
        minor.orderToFight(helper.absolutePos(new BlockPos(8, 3, 6)), helper.getLevel().getGameTime() + 2400);
        boolean[] climbed = {false};
        boolean[] inBlow = {false};
        helper.onEachTick(() -> {
            if (minor.isClimbing()) {
                climbed[0] = true;
            }
            if (minor.isInABlow() && !inBlow[0]) {
                helper.assertTrue(!minor.isClimbing(), "the Matabele began a blow while on a wall (" + minor.getSurface() + ")");
            }
            inBlow[0] = minor.isInABlow();
            helper.assertTrue(!worker.isPinned() || !minor.isClimbing(), "the termite is held by a Matabele on a wall");
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(climbed[0], "the Matabele has not climbed the block yet (at " + helper.relativePos(minor.blockPosition()) + ")");
            helper.assertTrue(worker.isDowned() && worker.isAlive(), "the Matabele has not stung the termite on top yet (at "
                    + helper.relativePos(minor.blockPosition()) + ", " + minor.getSurface() + ")");
        });
    }

    /**
     * M8 step 2d, in the soldier's bite above: a soldier's bite that cuts (its leg_cut made certain here) takes one leg
     * off the Matabele from the knee down, the piece dropping beside it, and slows it about 30 percent at once; a day
     * later it walks nearly as fast as before (Frank et al. 2017); with 3 gone it fights no more; the legs are saved.
     */
    private static void checkLostLegs(GameTestHelper helper, TermiteSoldierEntity soldier, MatabeleEntity major) {
        net.minecraft.world.entity.ai.attributes.AttributeInstance speed =
                major.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED);
        major.setLostLegsForTests(0, 0); // the bite above may have cut one already (its own 30 percent)
        double healthy = speed.getValue();
        major.setHealth(major.getMaxHealth());
        soldier.setLegCutForTests(1.0);
        major.invulnerableTime = 0; // the bite just above leaves it a moment the game ignores new hits in
        soldier.bite(major);
        soldier.setLegCutForTests(-1.0);
        major.setHealth(major.getMaxHealth());
        helper.assertTrue(LostLegs.count(major.lostLegs()) == 1, "a cutting bite should take one leg off, gone: " + LostLegs.gone(major.lostLegs()));
        helper.assertTrue(!helper.getLevel().getEntitiesOfClass(LostLegEntity.class, major.getBoundingBox().inflate(2.0)).isEmpty(),
                "the bitten-off piece of leg should lie by the Matabele");
        helper.assertTrue(Math.abs(speed.getValue() / healthy - 0.70) < 0.01,
                "just after losing a leg it should walk 30 percent slower, walks at " + speed.getValue() / healthy);
        helper.assertTrue(major.standsToFight() || !major.onGround(), "with one leg gone it should still fight");
        net.minecraft.nbt.CompoundTag saved = new net.minecraft.nbt.CompoundTag();
        major.addAdditionalSaveData(saved);
        helper.assertTrue(saved.getByte("LostLegs") == major.lostLegs(), "the lost legs should be saved");
        major.setLostLegsForTests(major.lostLegs(), LostLegs.RECOVERY_TICKS);
        helper.assertTrue(Math.abs(speed.getValue() / healthy - 0.96) < 0.01,
                "a day after losing a leg it should walk nearly as fast as before (0.96), walks at " + speed.getValue() / healthy);
        major.setLostLegsForTests(0b000111, LostLegs.RECOVERY_TICKS);
        helper.assertTrue(major.isCrippled() && !major.standsToFight(), "with 3 legs gone it should fight no more");
        helper.assertTrue(Math.abs(speed.getValue() / healthy - 0.5) < 0.01, "with 3 legs gone it should limp at half speed");
        helper.assertTrue("walk_lost_l1_r1".equals(LostLegs.walkClip(major.lostLegs())), "with 3 gone it walks the walk of the first two");
        major.setLostLegsForTests(0, 0);
        helper.assertTrue(Math.abs(speed.getValue() / healthy - 1.0) < 1.0E-3, "with all six it walks as before");
    }

    /** The major's leg the dead head is locked on (M8 step 2c, set by {@link #checkClamp}). */
    private static final Map<UUID, Integer> HEAD_LEG = new HashMap<>();

    /**
     * M8 step 2c, in the soldier's bite above: a soldier's bite that clamps (its clamp chance made certain here) locks on
     * to one of the Matabele's legs instead of cutting it: the soldier rides along on it, the ant 75 percent slower and
     * fighting no more; a squeeze that cuts takes the held leg off and the soldier with it; clamped again, the clamp is
     * saved, and the soldier killed on the leg (as a nestmate's sting does) leaves its head ({@link #checkClampedHead}).
     */
    private static void checkClamp(GameTestHelper helper, TermiteSoldierEntity soldier, MatabeleEntity major) {
        net.minecraft.world.entity.ai.attributes.AttributeInstance speed =
                major.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED);
        double healthy = speed.getValue();
        major.setHealth(major.getMaxHealth());
        soldier.setClampForTests(1.0);
        major.invulnerableTime = 0;
        soldier.bite(major);
        soldier.setClampForTests(0.0);
        major.setHealth(major.getMaxHealth());
        helper.assertTrue(major.clamp().isLiving() && soldier.clampingOn() == major, "a clamping bite should lock the soldier on a leg");
        helper.assertTrue(LostLegs.count(major.lostLegs()) == 0, "a clamping bite should not cut the leg, gone: " + LostLegs.gone(major.lostLegs()));
        helper.assertTrue(Math.abs(speed.getValue() / healthy - 0.25) < 0.01,
                "with a soldier clamped on it should crawl 75 percent slower, walks at " + speed.getValue() / healthy);
        helper.assertTrue(major.fightsNoMore() && !major.standsToFight(), "with a soldier clamped on it should fight no more");
        // A squeeze that cuts: the held leg off, the soldier with it.
        int held = major.clamp().leg();
        soldier.setLegCutForTests(1.0);
        com.antcolonies.fight.Fights.squeeze(soldier, major, 0.33);
        soldier.setLegCutForTests(-1.0);
        helper.assertTrue(LostLegs.isGone(major.lostLegs(), held), "a cutting squeeze should take the held leg off");
        helper.assertTrue(!major.clamp().isOn() && soldier.clampingOn() == null, "the soldier should come off with the leg");
        helper.assertTrue(Math.abs(speed.getValue() / healthy - 0.70) < 0.01,
                "one leg gone, nothing clamped: 30 percent slower, walks at " + speed.getValue() / healthy);
        major.setLostLegsForTests(0, 0);
        major.setHealth(major.getMaxHealth());
        // Clamped again and saved; then the soldier dies on the leg.
        helper.assertTrue(major.clamp().clampOn(soldier), "the soldier could not clamp on again");
        net.minecraft.nbt.CompoundTag saved = new net.minecraft.nbt.CompoundTag();
        major.addAdditionalSaveData(saved);
        helper.assertTrue(saved.getByte("ClampLeg") == major.clamp().leg() && !saved.getBoolean("ClampDead"), "the clamp should be saved");
        HEAD_LEG.put(major.getUUID(), major.clamp().leg());
        soldier.kill();
    }

    /**
     * A few ticks on: the soldier killed on the leg left its head locked on (shown on the leg), the ant only 10 percent
     * slower and able to fight again; a nestmate's work takes it off (the care itself in the nest is checked in
     * {@code MatabeleFoodTests}).
     */
    private static void checkClampedHead(GameTestHelper helper, MatabeleEntity major) {
        net.minecraft.world.entity.ai.attributes.AttributeInstance speed =
                major.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED);
        Integer leg = HEAD_LEG.remove(major.getUUID());
        helper.assertTrue(major.clamp().isHead(), "the soldier killed on the leg should leave its head locked on");
        helper.assertTrue(leg != null && major.clampedHeadLeg() == leg, "the head should be shown on leg " + leg + ", is on " + major.clampedHeadLeg());
        helper.assertTrue(!major.clampedHeadLook().isEmpty() && major.clampedHeadSize() > 0.05F, "the head has no look or size");
        helper.assertTrue(!major.fightsNoMore(), "with only a dead head on it should fight again");
        double slowed = speed.getValue();
        helper.assertTrue(major.clamp().takeOff(helper.getLevel()), "taking the head off should finish the work");
        helper.assertTrue(!major.clamp().isOn() && major.clampedHeadLeg() < 0, "the head should be gone");
        major.setLostLegsForTests(0, 0); // (one time in ten the leg comes off with it)
        helper.assertTrue(Math.abs(slowed / speed.getValue() - 0.90) < 0.01, "a head on the leg should slow it 10 percent, walks at " + slowed / speed.getValue());
    }

    /** Raid flow: how many of the break-in test's two mud casts have been bitten open. */
    private static int castsOpened(GameTestHelper helper) {
        return (helper.getBlockState(new BlockPos(7, 3, 10)).isAir() ? 1 : 0) + (helper.getBlockState(new BlockPos(9, 3, 10)).isAir() ? 1 : 0);
    }

    /** How many blocks of the break-in test's ground have been opened (the gallery and tunnel dug by the test aside). */
    private static int opened(GameTestHelper helper) {
        int count = 0;
        for (int x = 0; x < 20; x++) {
            for (int z = 0; z < 20; z++) {
                for (int y = 1; y <= 2; y++) {
                    boolean dug = y == 2 && z == 10 && x >= 6 && x <= 10 || y == 1 && z == 10 && x >= 10 && x <= 15;
                    if (!dug && helper.getBlockState(new BlockPos(x, y, z)).isAir()) {
                        count++;
                    }
                }
            }
        }
        return count;
    }

    /**
     * BUGS 102 (the user's report of 2026-11-05: termite workers sealed Matabele in and they stood stuck for ever): three
     * ants each shut in a little closed tunnel under the ground. A major under a roof of soil and a minor behind soil
     * walls with a two-block roof bite their way out; a third, a major in a cell walled all round with dry termite
     * mound soil (hard as stone), bites nothing and stays. The user's rule (2026-11-05): fresh termite soil they bite
     * through, aged they cannot: a fourth, a major in a cell of dry soil sealed by one block of setting soil (a plug
     * packed during a raid), bites the plug and gets out.
     */
    @GameTest(template = "arena", timeoutTicks = 2400, skyAccess = true)
    public static void aMatabeleShutInUnderTheGroundBitesItsWayOutButNeverThroughTheMound(GameTestHelper helper) {
        floor(helper);
        // A bank of soil 3 high over the floor (y 1 to 3).
        for (int x = 1; x <= 14; x++) {
            for (int z = 1; z <= 12; z++) {
                for (int y = 1; y <= 3; y++) {
                    helper.setBlock(x, y, z, Blocks.DIRT);
                }
            }
        }
        // The major's tunnel: 3 long at y 2, one block of soil over it, then the sky.
        for (int x = 3; x <= 5; x++) {
            helper.setBlock(x, 2, 3, Blocks.AIR);
        }
        // The minor's tunnel: 3 long at y 1, two blocks of soil over it.
        for (int x = 3; x <= 5; x++) {
            helper.setBlock(x, 1, 8, Blocks.AIR);
        }
        // The mound cell: walled all round with termite mound soil, inside the bank.
        for (int x = 9; x <= 13; x++) {
            for (int z = 2; z <= 6; z++) {
                for (int y = 1; y <= 3; y++) {
                    helper.setBlock(x, y, z, hardSoil());
                }
            }
        }
        for (int x = 10; x <= 12; x++) {
            helper.setBlock(x, 2, 4, Blocks.AIR);
        }
        // The plugged cell: the same, dry soil all round, but its east end a plug of setting soil, the bank's dirt past it.
        for (int x = 9; x <= 13; x++) {
            for (int z = 8; z <= 12; z++) {
                for (int y = 1; y <= 3; y++) {
                    helper.setBlock(x, y, z, hardSoil());
                }
            }
        }
        for (int x = 10; x <= 12; x++) {
            helper.setBlock(x, 2, 10, Blocks.AIR);
        }
        helper.setBlock(13, 2, 10, hardSoil().setValue(com.antcolonies.savanna.block.MoundSoil.AGE, 1));
        MatabeleEntity major = TestAnts.loneWithAMind(helper, SavannaEntities.MATABELE_MAJOR.get(), 4, 2, 3);
        MatabeleEntity minor = TestAnts.loneWithAMind(helper, SavannaEntities.MATABELE_MINOR.get(), 4, 1, 8);
        MatabeleEntity walledIn = TestAnts.loneWithAMind(helper, SavannaEntities.MATABELE_MAJOR.get(), 11, 2, 4);
        MatabeleEntity plugged = TestAnts.loneWithAMind(helper, SavannaEntities.MATABELE_MAJOR.get(), 11, 2, 10);
        ServerLevel level = helper.getLevel();
        helper.assertTrue(com.antcolonies.fight.Fights.isShutIn(level, major.blockPosition())
                && com.antcolonies.fight.Fights.isShutIn(level, minor.blockPosition()), "the tunnels are not shut in");
        // docs/BUGS.md 113: open grass under a tree's crown is not shut in (our leaves are solid blocks, so the game's
        // height map counted the crown as a roof, and a scout under a camel thorn stood still for ever looking for a bite).
        for (int x = 16; x <= 22; x++) {
            for (int z = 2; z <= 8; z++) {
                helper.setBlock(x, 8, z, com.antcolonies.savanna.registry.TreeBlocks.CAMEL_THORN.leaves().get());
            }
        }
        helper.assertTrue(!com.antcolonies.fight.Fights.isShutIn(level, helper.absolutePos(new BlockPos(19, 1, 5))),
                "open ground under a tree's crown counts as shut in");
        // docs/BUGS.md 116: the shared ground top under the same crown is the grass, not the crown's top 8 blocks up
        // (scouts, raid columns, new-land mounds, mushrooms and the prey heap all aim at it); wood under it still counts.
        for (int x = 16; x <= 22; x++) {
            for (int z = 2; z <= 8; z++) {
                helper.setBlock(x, 0, z, Blocks.DIRT);
            }
        }
        helper.setBlock(20, 3, 6, com.antcolonies.savanna.registry.TreeBlocks.CAMEL_THORN.log().get());
        BlockPos underCrown = helper.absolutePos(new BlockPos(18, 1, 4));
        BlockPos underLimb = helper.absolutePos(new BlockPos(20, 1, 6));
        helper.assertTrue(com.antcolonies.colony.GroundTop.y(level, underCrown.getX(), underCrown.getZ()) == underCrown.getY(),
                "the ground top under a tree's crown is not the grass (got y "
                        + com.antcolonies.colony.GroundTop.y(level, underCrown.getX(), underCrown.getZ()) + ", wanted " + underCrown.getY() + ")");
        helper.assertTrue(com.antcolonies.colony.GroundReader.surface(level, underCrown.getX(), underCrown.getZ()).equals(underCrown.below()),
                "the ground reader's surface under a tree's crown is not the grass");
        helper.assertTrue(!com.antcolonies.colony.GroundTop.isRoofed(level, underCrown), "a tree's crown counts as a roof");
        helper.assertTrue(com.antcolonies.colony.GroundTop.y(level, underLimb.getX(), underLimb.getZ()) == underLimb.getY() + 3,
                "a limb of wood under a crown is not counted as the top");
        int[] moundLeft = {0};
        // When each got out (game ticks from the start; -1 still shut in): once out a lone ant wanders where it likes.
        long start = level.getGameTime();
        long[] outAt = {-1, -1, -1};
        int[] plugCellLeft = {0};
        helper.onEachTick(() -> {
            List<MatabeleEntity> three = List.of(major, minor, plugged);
            for (int i = 0; i < 3; i++) {
                if (outAt[i] < 0 && three.get(i).isAlive() && !com.antcolonies.fight.Fights.isShutIn(level, three.get(i).blockPosition())) {
                    outAt[i] = level.getGameTime() - start;
                    com.antcolonies.savanna.SavannaMod.LOGGER.info("[bite out test] the {} got out after {} s", new String[] {"major", "minor", "plugged major"}[i], outAt[i] / 20);
                }
            }
            int plugLeft = 0;
            for (int x = 9; x <= 13; x++) {
                for (int z = 8; z <= 12; z++) {
                    for (int y = 1; y <= 3; y++) {
                        if (helper.getBlockState(new BlockPos(x, y, z)).is(SavannaBlocks.TERMITE_MOUND.get())) {
                            plugLeft++;
                        }
                    }
                }
            }
            plugCellLeft[0] = plugLeft;
            int left = 0;
            for (int x = 9; x <= 13; x++) {
                for (int z = 2; z <= 6; z++) {
                    for (int y = 1; y <= 3; y++) {
                        if (helper.getBlockState(new BlockPos(x, y, z)).is(SavannaBlocks.TERMITE_MOUND.get())) {
                            left++;
                        }
                    }
                }
            }
            moundLeft[0] = left;
        });
        int moundAll = 5 * 5 * 3 - 3;
        helper.runAfterDelay(2000, () -> {
            helper.assertTrue(moundLeft[0] == moundAll, "a block of the mound was bitten: " + (moundAll - moundLeft[0]) + " gone");
            helper.assertTrue(walledIn.isAlive() && com.antcolonies.fight.Fights.isShutIn(level, walledIn.blockPosition()),
                    "the ant walled in by the mound got out (it may never bite the mound)");
            helper.assertTrue(outAt[0] >= 0, "the major is still shut in at " + helper.relativePos(major.blockPosition()).toShortString());
            helper.assertTrue(outAt[1] >= 0, "the minor is still shut in at " + helper.relativePos(minor.blockPosition()).toShortString());
            helper.assertTrue(outAt[2] >= 0, "the major behind a plug of setting termite soil is still shut in at "
                    + helper.relativePos(plugged.blockPosition()).toShortString() + " (it may bite fresh or setting soil)");
            helper.assertTrue(plugCellLeft[0] == moundAll - 1, "the plugged cell lost " + (moundAll - plugCellLeft[0])
                    + " blocks (only its plug may go: the dry soil round it is too hard)");
            // (it digs one straight way out, not a cave round itself: 2 blocks, about 12 s for a minor)
            helper.assertTrue(outAt[0] <= 800 && outAt[1] <= 800, "too slow out: the major after " + outAt[0] / 20 + " s, the minor after " + outAt[1] / 20 + " s");
            helper.succeed();
        });
    }

    /**
     * BUGS 361 (the BUGS 351 replay, 2026-11-25 and 26): a major that chased a termite into its gallery hung from the
     * ceiling of a one-cell pocket when the termites plugged both ends. Its bite-out picked a block to bite from its own
     * cell, took "in the cell" for "at its stand" though it was not on the floor, gave every block up, let go for 30 s and
     * stood walled in for good. Now it steps down onto the pocket's floor and bites its way out: a block of soil each side,
     * out well before the old code's first second try (30 s).
     */
    @GameTest(template = "arena", timeoutTicks = 1200, skyAccess = true)
    public static void aMatabeleHangingFromThePocketsCeilingStepsDownAndBitesItsWayOut(GameTestHelper helper) {
        floor(helper);
        // A bank of soil 3 wide and 3 high; the pocket in its middle at the bottom, two blocks of soil over it.
        for (int x = 3; x <= 5; x++) {
            for (int z = 3; z <= 5; z++) {
                for (int y = 1; y <= 3; y++) {
                    helper.setBlock(x, y, z, Blocks.DIRT);
                }
            }
        }
        BlockPos pocket = new BlockPos(4, 1, 4);
        helper.setBlock(pocket, Blocks.AIR);
        ServerLevel level = helper.getLevel();
        MatabeleEntity major = TestAnts.loneWithAMind(helper, SavannaEntities.MATABELE_MAJOR.get(), 4, 1, 4);
        BlockPos cell = helper.absolutePos(pocket);
        major.getNavigator().restoreHold(com.antcolonies.nav.Foothold.ceiling(cell), 0.0F);
        major.setPos(cell.getX() + 0.5, cell.getY() + 1.0 - major.getBbHeight(), cell.getZ() + 0.5);
        helper.assertTrue(com.antcolonies.fight.Fights.isShutIn(level, cell), "the pocket is not shut in");
        long[] outAt = {-1};
        helper.onEachTick(() -> {
            if (outAt[0] < 0 && major.isAlive() && !com.antcolonies.fight.Fights.isShutIn(level, major.blockPosition())) {
                outAt[0] = helper.getTick();
                SavannaMod.LOGGER.info("[bite out test] the major hanging from the ceiling got out after {} s", outAt[0] / 20);
            }
        });
        helper.runAfterDelay(3, () -> helper.assertTrue(major.getNavigator().getSurface() == Direction.UP,
                "the major does not hang from the pocket's ceiling at the start (surface " + major.getNavigator().getSurface() + ")"));
        helper.runAfterDelay(500, () -> {
            helper.assertTrue(outAt[0] >= 0, "the major is still shut in after 25 s at " + helper.relativePos(major.blockPosition()).toShortString()
                    + " (" + String.format(java.util.Locale.ROOT, "%.2f", major.getY() - cell.getY()) + " over the pocket's floor, holding its "
                    + major.getNavigator().getSurface() + ")");
            helper.succeed();
        });
    }

    /**
     * BUGS 361 (the third raid soak of 2026-11-27, server 4): 13 raiders stood till night in the hollow under a log, its
     * one way out through two cells held by termite soldiers. The legs take a held cell for a wall (no route), but the
     * bite-out judged the trap by the blocks alone, saw the open past the soldiers and never started. Now a held cell is
     * a wall to it too: a major in a hollow under a log, the only way out through a cell a soldier holds, bites its way
     * out through the soil beside it (it cannot fight the soldier: one holding its cell shows only its armoured head).
     */
    @GameTest(template = "arena", timeoutTicks = 1200, skyAccess = true)
    public static void aMatabeleWhoseOnlyWayOutASoldierHoldsBitesItsWayOutThroughTheSoil(GameTestHelper helper) {
        floor(helper);
        // A bank of soil; a hollow 1 high along it under a log, its mouth at the east end open to the sky.
        for (int x = 2; x <= 9; x++) {
            for (int z = 3; z <= 5; z++) {
                for (int y = 1; y <= 2; y++) {
                    helper.setBlock(x, y, z, Blocks.DIRT);
                }
            }
        }
        for (int x = 3; x <= 7; x++) {
            helper.setBlock(x, 1, 4, Blocks.AIR);
        }
        for (int x = 3; x <= 6; x++) {
            helper.setBlock(x, 2, 4, Blocks.OAK_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.X));
        }
        helper.setBlock(7, 2, 4, Blocks.AIR); // (the mouth)
        ServerLevel level = helper.getLevel();
        TermiteSoldierEntity holder = TestAnts.lone(helper, SavannaEntities.TERMITE_MINOR_SOLDIER.get(), 7, 1, 4);
        BlockPos held = holder.blockPosition();
        com.antcolonies.fight.HeldCells.hold(holder, held);
        MatabeleEntity major = TestAnts.loneWithAMind(helper, SavannaEntities.MATABELE_MAJOR.get(), 4, 1, 4);
        helper.assertTrue(!com.antcolonies.fight.Fights.isShutIn(level, major.blockPosition()), "the hollow is shut in by its blocks alone");
        helper.assertTrue(com.antcolonies.fight.Fights.isShutIn(level, major.blockPosition(), major), "the hollow is not shut in behind the held cell");
        long[] outAt = {-1};
        helper.onEachTick(() -> {
            if (holder.isAlive()) {
                com.antcolonies.fight.HeldCells.hold(holder, held); // (it stands there head out, as a soldier at its place does)
            }
            if (major.blockPosition().equals(held) || major.blockPosition().equals(held.above())) {
                helper.fail("the major walked out through the held cell");
            }
            if (outAt[0] < 0 && major.isAlive() && !com.antcolonies.fight.Fights.isShutIn(level, major.blockPosition(), major)) {
                outAt[0] = helper.getTick();
                SavannaMod.LOGGER.info("[bite out test] the major behind the held mouth got out after {} s", outAt[0] / 20);
            }
        });
        helper.runAfterDelay(800, () -> {
            helper.assertTrue(outAt[0] >= 0, "the major is still shut in behind the held cell after 40 s at "
                    + helper.relativePos(major.blockPosition()).toShortString());
            helper.succeed();
        });
    }

    /** Termite mound soil dried hard (age 2, a pickaxe for a player): too hard for a Matabele's jaws. */
    private static net.minecraft.world.level.block.state.BlockState hardSoil() {
        return SavannaBlocks.TERMITE_MOUND.get().defaultBlockState()
                .setValue(com.antcolonies.savanna.block.TermiteMoundBlock.LAYERS, com.antcolonies.savanna.block.TermiteMoundBlock.FINISHED)
                .setValue(com.antcolonies.savanna.block.MoundSoil.AGE, 2);
    }

    private static void floor(GameTestHelper helper) {
        for (int x = 0; x < 16; x++) {
            for (int z = 0; z < 16; z++) {
                helper.setBlock(x, 0, z, Blocks.DIRT);
            }
        }
    }
}
