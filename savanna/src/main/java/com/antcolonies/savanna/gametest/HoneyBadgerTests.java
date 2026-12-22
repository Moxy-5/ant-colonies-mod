package com.antcolonies.savanna.gametest;

import com.antcolonies.entity.body.MoveRider;
import com.antcolonies.gametest.TestClock;
import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.animal.ArmoredGroundCricketEntity;
import com.antcolonies.savanna.animal.HoneyBadgerEntity;
import com.antcolonies.savanna.registry.SavannaEntities;
import com.antcolonies.savanna.registry.SavannaMobCategories;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BiomeTags;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The honey badger (2026-12-12, {@code docs/plans/honey-badger-game.md}): spawning by himself (the spawning check list, with
 * the world's own checks), his sleep in a scraped bed in the shade, a grub sniffed out and dug up, an insect snapped up,
 * thrown honeycomb eaten, his drink, his snarl and snap at a player who stays, his charge at one who hit him, and his
 * moves up and down a block. Each test lays its own flat grass field (stone at relative y 0, grass at y 1; he stands at y
 * 2), with sky access, and keeps its own still clock.
 */
@GameTestHolder(SavannaMod.MODID)
@PrefixGameTestTemplate(false)
public class HoneyBadgerTests {
    /** The ground's top block (relative y), and where his feet stand. */
    static final int GROUND = 1, FEET = 2;

    /** A flat field from 0, 0 to x1, z1 (relative): stone under this ground, open air over it. */
    private static void field(GameTestHelper helper, int x1, int z1, net.minecraft.world.level.block.Block top) {
        ServerLevel level = helper.getLevel();
        for (int x = 0; x <= x1; x++) {
            for (int z = 0; z <= z1; z++) {
                level.setBlock(helper.absolutePos(new BlockPos(x, 0, z)), Blocks.STONE.defaultBlockState(), 2);
                level.setBlock(helper.absolutePos(new BlockPos(x, GROUND, z)), top.defaultBlockState(), 2);
            }
        }
    }

    /** A badger standing at x, z (relative) facing {@code yaw}, as a spawn egg makes one (his own goals on). */
    private static HoneyBadgerEntity badger(GameTestHelper helper, double x, double z, float yaw) {
        ServerLevel level = helper.getLevel();
        HoneyBadgerEntity b = SavannaEntities.HONEY_BADGER.get().create(level);
        Vec3 at = Vec3.atLowerCornerOf(helper.absolutePos(BlockPos.ZERO)).add(x, FEET, z);
        b.moveTo(at.x, at.y, at.z, yaw, 0.0F);
        b.yBodyRot = b.yHeadRot = yaw;
        b.finalizeSpawn(level, level.getCurrentDifficultyAt(b.blockPosition()), MobSpawnType.SPAWN_EGG, null);
        b.setPersistenceRequired();                         // (a stand-in player another test left in the world must not despawn him)
        level.addFreshEntity(b);
        return b;
    }

    /** A test player standing at x, z (relative), in survival or creative. */
    @SuppressWarnings("removal")
    private static ServerPlayer player(GameTestHelper helper, double x, double z, GameType mode) {
        ServerPlayer p = helper.makeMockServerPlayerInLevel();
        p.setGameMode(mode);
        Vec3 at = Vec3.atLowerCornerOf(helper.absolutePos(BlockPos.ZERO)).add(x, FEET, z);
        p.moveTo(at.x, at.y, at.z, 0.0F, 0.0F);
        return p;
    }

    /** Takes a test player out of the world (a player left behind changes later tests' spawning). */
    private static void gone(GameTestHelper helper, ServerPlayer p) {
        helper.getLevel().getServer().getPlayerList().remove(p);
    }

    /**
     * The spawning check list (CLAUDE.md): he has his own group (cap 1, no other kind in its spawn lists), is in every
     * savanna biome's list, alone; the world's own checks pass him on grass, coarse dirt and a grass tuft at the ground's
     * top only, never in or over water, on mud or stone, or under a roof. Spawned by the world, his home is where he came,
     * he is grown at Neon's own size, and he is kept near a player and removed far off.
     */
    @GameTest(template = "arena", timeoutTicks = 100, skyAccess = true)
    public static void honeyBadgersSpawnByThemselvesOnOpenGround(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        var type = SavannaEntities.HONEY_BADGER.get();
        helper.assertTrue(type.getCategory() == SavannaMobCategories.honeyBadger() && type.getCategory().getMaxInstancesPerChunk() == 1,
                "the badger is in group " + type.getCategory().getName() + " (cap " + type.getCategory().getMaxInstancesPerChunk() + "), not his own of 1");
        int[] savannas = {0};
        level.registryAccess().registryOrThrow(Registries.BIOME).holders().forEach(b -> {
            var list = b.value().getMobSettings().getMobs(SavannaMobCategories.honeyBadger()).unwrap();
            helper.assertTrue(list.stream().allMatch(d -> d.type == type), b.key().location() + " spawns another kind in the badgers' group");
            if (b.is(BiomeTags.IS_SAVANNA)) {
                savannas[0]++;
                helper.assertTrue(list.stream().anyMatch(d -> d.type == type && d.minCount == 1 && d.maxCount == 1),
                        b.key().location() + " has no honey badger (alone) in its spawn list");
            }
        });
        helper.assertTrue(savannas[0] > 0, "no savanna biome found");
        field(helper, 20, 20, Blocks.GRASS_BLOCK);
        level.setBlock(helper.absolutePos(new BlockPos(8, GROUND, 12)), Blocks.COARSE_DIRT.defaultBlockState(), 2);
        level.setBlock(helper.absolutePos(new BlockPos(6, FEET, 12)), Blocks.SHORT_GRASS.defaultBlockState(), 2);
        level.setBlock(helper.absolutePos(new BlockPos(12, GROUND, 4)), Blocks.WATER.defaultBlockState(), 2);
        level.setBlock(helper.absolutePos(new BlockPos(14, GROUND, 4)), Blocks.MUD.defaultBlockState(), 2);
        level.setBlock(helper.absolutePos(new BlockPos(16, GROUND, 4)), Blocks.STONE.defaultBlockState(), 2);
        level.setBlock(helper.absolutePos(new BlockPos(4, FEET + 3, 16)), Blocks.STONE.defaultBlockState(), 2);
        int[][] yes = {{4, 4}, {8, 12}, {6, 12}};
        int[][] no = {{12, 4}, {14, 4}, {16, 4}, {4, 16}};
        for (int[] c : yes) {
            for (int y = GROUND - 1; y <= FEET + 3; y++) {
                boolean passes = RiverLifeTests.worldWouldSpawn(level, type, helper.absolutePos(new BlockPos(c[0], y, c[1])));
                helper.assertTrue(passes == (y == FEET), "at " + c[0] + ", " + y + ", " + c[1] + " the world " + (passes ? "would" : "would not")
                        + " spawn a badger (" + level.getBlockState(helper.absolutePos(new BlockPos(c[0], GROUND, c[1]))) + " under him)");
            }
        }
        for (int[] c : no) {
            for (int y = GROUND - 1; y <= FEET + 2; y++) {
                helper.assertFalse(RiverLifeTests.worldWouldSpawn(level, type, helper.absolutePos(new BlockPos(c[0], y, c[1]))),
                        "the world would spawn a badger at " + c[0] + ", " + y + ", " + c[1] + " over "
                                + level.getBlockState(helper.absolutePos(new BlockPos(c[0], GROUND, c[1]))));
            }
        }
        HoneyBadgerEntity b = type.create(level);
        BlockPos at = helper.absolutePos(new BlockPos(4, FEET, 4));
        b.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, 0, 0);
        b.finalizeSpawn(level, level.getCurrentDifficultyAt(at), MobSpawnType.NATURAL, null);
        helper.assertTrue(at.equals(b.homeForTests()), "a spawned badger's home is " + b.homeForTests() + ", not where he came " + at);
        helper.assertTrue(!b.life().isYoung() && Math.abs(b.getScale() - 1.0F) < 1.0E-3, "a spawned badger is of size " + b.getScale() + ", not a grown one's 1");
        helper.assertTrue(b.removeWhenFarAway(130 * 130) && !b.removeWhenFarAway(90 * 90), "a badger is not kept near a player and removed far off");
        b.discard();
        helper.succeed();
    }

    /** In the midday heat (12:00) he goes to the shade of a canopy 8 blocks off, scrapes a bed there and sleeps curled up. */
    @GameTest(template = "arena", timeoutTicks = 900, skyAccess = true)
    public static void aHoneyBadgerSleepsInAScrapedBedInTheShade(GameTestHelper helper) {
        TestClock.still(helper, 12.0);
        field(helper, 32, 32, Blocks.GRASS_BLOCK);
        ServerLevel level = helper.getLevel();
        for (int x = 24; x <= 27; x++) {
            for (int z = 14; z <= 18; z++) {
                level.setBlock(helper.absolutePos(new BlockPos(x, FEET + 3, z)),
                        Blocks.OAK_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true), 2);
            }
        }
        HoneyBadgerEntity b = badger(helper, 16.5, 16.5, 0.0F);
        boolean[] scraped = {false};
        helper.onEachTick(() -> scraped[0] |= b.doing() == HoneyBadgerEntity.DIG_BED);
        helper.succeedWhen(() -> {
            helper.assertTrue(b.doing() == HoneyBadgerEntity.REST && b.doingForTests() > 60, "the badger is not asleep: " + b.about());
            helper.assertTrue(scraped[0], "he scraped no bed first");
            helper.assertTrue(level.getBlockState(b.blockPosition().above(3)).is(Blocks.OAK_LEAVES),
                    "he sleeps at " + b.blockPosition() + ", not under the leaves: " + b.about());
            SavannaMod.LOGGER.info("[badger] asleep in the shade after {} ticks", helper.getTick());
        });
    }

    /**
     * Hungry at night (20:00) on open turf, he sniffs, goes to ground with grubs in it, digs it up and eats: the grass
     * there is bare dirt, with him beside it.
     */
    @GameTest(template = "arena", timeoutTicks = 1600, skyAccess = true)
    public static void aHoneyBadgerSniffsOutAGrubAndDigsItUp(GameTestHelper helper) {
        TestClock.still(helper, 20.0);
        field(helper, 40, 40, Blocks.GRASS_BLOCK);
        HoneyBadgerEntity b = badger(helper, 20.5, 20.5, 0.0F);
        boolean[] did = {false, false, false};
        BlockPos[] dug = {null};
        double[] off = {-1};
        helper.onEachTick(() -> {
            did[0] |= b.doing() == HoneyBadgerEntity.SNIFF;
            did[1] |= did[0] && b.doing() == HoneyBadgerEntity.DIG && b.doingForTests() > 40;
            did[2] |= did[1] && b.doing() == HoneyBadgerEntity.EAT;
            if (dug[0] == null && did[1] && helper.getTick() % 5 == 0) {
                for (BlockPos p : BlockPos.betweenClosed(b.blockPosition().offset(-2, -1, -2), b.blockPosition().offset(2, -1, 2))) {
                    if (helper.getLevel().getBlockState(p).is(Blocks.DIRT)) {
                        dug[0] = p.immutable();
                        off[0] = Math.hypot(p.getX() + 0.5 - b.getX(), p.getZ() + 0.5 - b.getZ());
                    }
                }
            }
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(did[0], "he never sniffed: " + b.about());
            helper.assertTrue(did[1], "he never dug: " + b.about());
            helper.assertTrue(dug[0] != null, "no ground is dug up: " + b.about());
            helper.assertTrue(off[0] > 0.4 && off[0] < 1.2, "he dug " + off[0] + " blocks off his middle, not at his paws");
            helper.assertTrue(did[2], "he ate nothing after his dig: " + b.about());
            SavannaMod.LOGGER.info("[badger] dug a grub up {} off his middle after {} ticks", String.format("%.2f", off[0]), helper.getTick());
        });
    }

    /** Hungry at night (20:00), he trots to a cricket 5 blocks off, snaps it up and chews it. */
    @GameTest(template = "arena", timeoutTicks = 900, skyAccess = true)
    public static void aHoneyBadgerSnapsUpACricket(GameTestHelper helper) {
        TestClock.still(helper, 20.0);
        field(helper, 32, 32, Blocks.COARSE_DIRT);            // (no turf: no grubs, so only the cricket feeds him)
        HoneyBadgerEntity b = badger(helper, 16.5, 16.5, 0.0F);
        ArmoredGroundCricketEntity cricket = SmallCreatureTests.creature(helper, SavannaEntities.ARMORED_GROUND_CRICKET.get(), 21.5, FEET, 16.5);
        boolean[] did = {false, false};
        helper.onEachTick(() -> {
            did[0] |= b.doing() == HoneyBadgerEntity.BITE;
            did[1] |= did[0] && cricket.isRemoved() && b.doing() == HoneyBadgerEntity.EAT;
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(did[0], "he never snapped at the cricket: " + b.about() + "; the cricket is at " + cricket.blockPosition());
            helper.assertTrue(cricket.isRemoved(), "the cricket got away: " + b.about() + "; it is at " + cricket.blockPosition());
            helper.assertTrue(did[1], "he did not chew his catch: " + b.about());
            SavannaMod.LOGGER.info("[badger] caught the cricket after {} ticks", helper.getTick());
        });
    }

    /**
     * Asleep at midday, he smells honeycomb thrown 5 blocks off, gets up, goes to it and eats all three, a player standing
     * by: he neither snarls nor snaps at the one who fed him. Then he lies down again.
     */
    @GameTest(template = "arena", timeoutTicks = 1200, skyAccess = true)
    public static void aHoneyBadgerEatsThrownHoneycomb(GameTestHelper helper) {
        TestClock.still(helper, 12.0);
        field(helper, 32, 32, Blocks.GRASS_BLOCK);
        ServerLevel level = helper.getLevel();
        HoneyBadgerEntity b = badger(helper, 16.5, 16.5, 0.0F);
        ItemEntity[] comb = {null};
        ServerPlayer[] p = {null};
        boolean[] ate = {false};
        helper.onEachTick(() -> {
            if (comb[0] == null && b.doing() == HoneyBadgerEntity.REST && b.doingForTests() > 20) {
                comb[0] = new ItemEntity(level, b.getX() + 5.0, b.getY() + 0.3, b.getZ(), new ItemStack(Items.HONEYCOMB, 3), 0, 0, 0);
                comb[0].setPickUpDelay(32767);
                level.addFreshEntity(comb[0]);
            }
            if (b.doing() == HoneyBadgerEntity.EAT) {
                if (p[0] == null) {
                    Vec3 rel = b.position().subtract(Vec3.atLowerCornerOf(helper.absolutePos(BlockPos.ZERO)));
                    p[0] = player(helper, rel.x, rel.z + 1.8, GameType.CREATIVE);
                }
                ate[0] = true;
            }
            if (p[0] != null) {
                helper.assertTrue(b.doing() != HoneyBadgerEntity.SNARL && b.doing() != HoneyBadgerEntity.BITE, "he turned on the one who fed him: " + b.about());
            }
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(comb[0] != null, "he never fell asleep: " + b.about());
            helper.assertTrue(ate[0] && comb[0].isRemoved(), "the honeycomb is not eaten: " + b.about());
            helper.assertTrue(b.easyForTests(), "fed, he is not easy with players");
            helper.assertTrue(b.doing() == HoneyBadgerEntity.REST, "he did not lie down again: " + b.about());
            gone(helper, p[0]);
            SavannaMod.LOGGER.info("[badger] ate three combs and lay down again after {} ticks", helper.getTick());
        });
    }

    /** Woken (17:00), not having drunk today, he trots to the bank of a pool 8 blocks off and drinks there. */
    @GameTest(template = "arena", timeoutTicks = 900, skyAccess = true)
    public static void aHoneyBadgerDrinksOnceHeIsUp(GameTestHelper helper) {
        TestClock.still(helper, 17.0);
        field(helper, 32, 32, Blocks.GRASS_BLOCK);
        ServerLevel level = helper.getLevel();
        for (int x = 24; x <= 27; x++) {
            for (int z = 14; z <= 18; z++) {
                level.setBlock(helper.absolutePos(new BlockPos(x, GROUND, z)), Blocks.WATER.defaultBlockState(), 2);
            }
        }
        HoneyBadgerEntity b = badger(helper, 16.5, 16.5, 0.0F);
        int[] drank = {0};
        double[] off = {9};
        helper.onEachTick(() -> {
            if (b.doing() == HoneyBadgerEntity.DRINK) {
                drank[0]++;
                BlockPos a = helper.absolutePos(new BlockPos(24, GROUND, 14)), c = helper.absolutePos(new BlockPos(27, GROUND, 18));
                off[0] = Math.hypot(Math.max(0, Math.max(a.getX() - b.getX(), b.getX() - (c.getX() + 1))),
                        Math.max(0, Math.max(a.getZ() - b.getZ(), b.getZ() - (c.getZ() + 1))));
                helper.assertFalse(b.isInWater(), "he drinks standing in the water: " + b.about());
            }
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(drank[0] > 100 && b.drankDayForTests() >= 0, "he has not drunk his fill: " + drank[0] + " ticks, " + b.about());
            helper.assertTrue(off[0] > 0.1 && off[0] < 1.0, "he drank " + off[0] + " blocks off the water's edge");
            SavannaMod.LOGGER.info("[badger] drank {} blocks off the edge after {} ticks", String.format("%.2f", off[0]), helper.getTick());
        });
    }

    /**
     * A player 5 blocks off makes him look up, not snarl; one who comes within 2 and stays is snarled at first and only then
     * snapped at, and bitten; nobody makes him run.
     */
    @GameTest(template = "arena", timeoutTicks = 600, skyAccess = true)
    public static void aHoneyBadgerWarnsThenSnapsAtAPlayerWhoStays(GameTestHelper helper) {
        TestClock.still(helper, 20.0);
        field(helper, 32, 32, Blocks.COARSE_DIRT);
        HoneyBadgerEntity b = badger(helper, 16.5, 16.5, 0.0F);
        ServerPlayer p = player(helper, 16.5, 21.5, GameType.SURVIVAL);
        int[] alert = {0}, snarl = {0}, came = {-1};
        boolean[] snapped = {false};
        helper.onEachTick(() -> {
            byte d = b.doing();
            if (came[0] < 0) {
                helper.assertTrue(d != HoneyBadgerEntity.SNARL && d != HoneyBadgerEntity.BITE, "he snarls at a player 5 blocks off: " + b.about());
                if (d == HoneyBadgerEntity.ALERT && ++alert[0] > 30) {
                    came[0] = (int) helper.getTick();
                    p.teleportTo(b.getX(), b.getY(), b.getZ() + 1.7);
                }
                return;
            }
            if (d == HoneyBadgerEntity.SNARL) {
                snarl[0]++;
            }
            if (d == HoneyBadgerEntity.BITE && !snapped[0]) {
                helper.assertTrue(snarl[0] >= 40, "he snapped after only " + snarl[0] + " ticks of snarling");
                snapped[0] = true;
            }
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(came[0] > 0, "he never looked up at the player 5 blocks off: " + b.about());
            helper.assertTrue(snapped[0], "he never snapped at the player who stayed: " + b.about());
            helper.assertTrue(p.getHealth() < p.getMaxHealth(), "his snap did not bite: " + b.about());
            SavannaMod.LOGGER.info("[badger] snapped {} ticks after the player came, {} of them snarling", helper.getTick() - came[0], snarl[0]);
            gone(helper, p);
        });
    }

    /**
     * Hit by a survival player, he charges: the player put 10 blocks off, he runs there at over 3 blocks a second and
     * bites. Poison does not take on him. Once the player is gone he shakes himself.
     */
    @GameTest(template = "arena", timeoutTicks = 700, skyAccess = true)
    public static void aHoneyBadgerChargesWhoHitHim(GameTestHelper helper) {
        TestClock.still(helper, 20.0);
        field(helper, 40, 32, Blocks.COARSE_DIRT);
        HoneyBadgerEntity b = badger(helper, 8.5, 16.5, -90.0F);
        Player p = helper.makeMockPlayer(GameType.SURVIVAL);    // (the test player in the level always says it is creative)
        Vec3 by = Vec3.atLowerCornerOf(helper.absolutePos(BlockPos.ZERO)).add(10.5, FEET, 16.5);
        p.moveTo(by.x, by.y, by.z, 90.0F, 0.0F);
        int[] hitAt = {-1};
        double[] fastest = {0};
        boolean[] bitten = {false}, shook = {false};
        java.util.ArrayDeque<Vec3> trail = new java.util.ArrayDeque<>();
        helper.onEachTick(() -> {
            if (hitAt[0] < 0 && helper.getTick() >= 20) {
                hitAt[0] = (int) helper.getTick();
                b.hurt(helper.getLevel().damageSources().playerAttack(p), 2.0F);
                helper.assertTrue(b.foeForTests() == p, "hit, he is not after the player: " + b.about());
                helper.assertFalse(b.addEffect(new MobEffectInstance(MobEffects.POISON, 100)), "poison took on him");
                p.moveTo(b.getX() + 10.0, b.getY(), b.getZ(), 90.0F, 0.0F);
            }
            if (hitAt[0] < 0) {
                return;
            }
            trail.addLast(b.position());
            if (trail.size() > 10) {
                fastest[0] = Math.max(fastest[0], trail.removeFirst().distanceTo(b.position()) * 2.0);
            }
            if (!bitten[0] && p.getHealth() < p.getMaxHealth()) {
                bitten[0] = true;
                SavannaMod.LOGGER.info("[badger] bit the player {} ticks after the blow, at up to {} blocks a second", helper.getTick() - hitAt[0],
                        String.format("%.2f", fastest[0]));
                p.moveTo(p.getX() + 30.0, p.getY(), p.getZ(), 90.0F, 0.0F);   // off, out of his reach
            }
            shook[0] |= bitten[0] && b.doing() == HoneyBadgerEntity.SHAKE;
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(bitten[0], "he has not bitten who hit him: " + b.about());
            helper.assertTrue(fastest[0] > 3.0 && fastest[0] < 4.3, "he charged at " + fastest[0] + " blocks a second, not about 3.6");
            helper.assertTrue(shook[0], "the fight over, he did not shake himself: " + b.about());
        });
    }

    /** A badger at the step lane's start, facing up it, led (only where he is sent moves him). */
    private static HoneyBadgerEntity onStepLane(GameTestHelper helper) {
        TestClock.still(helper, 20.0);
        StepScene.lane(helper, 0, 0);
        Vec3 s = StepScene.start();
        HoneyBadgerEntity b = badger(helper, s.x, s.z, -90.0F);
        b.led = true;
        return StepScene.face(b);
    }

    /** Walking up a one-block step and back down he plays Neon's walking moves both ways, never cut, never in a block. */
    @GameTest(template = "arena", timeoutTicks = 1600, skyAccess = true)
    public static void aHoneyBadgerWalksUpAndDownABlockOnHisMoves(GameTestHelper helper) {
        HoneyBadgerEntity b = onStepLane(helper);
        StepScene.upAndDown(helper, b, b.rider(), b.speedForTests(HoneyBadgerEntity.WALK_PACE), MoveRider.Edge.UP, MoveRider.Edge.DOWN,
                "the walking badger", 22.0, 10.0);
    }

    /** Trotting, he plays the running moves both ways (not the walking ones), never cut. */
    @GameTest(template = "arena", timeoutTicks = 1600, skyAccess = true)
    public static void aHoneyBadgerTrotsUpAndDownABlockOnHisRunningMoves(GameTestHelper helper) {
        HoneyBadgerEntity b = onStepLane(helper);
        StepScene.upAndDown(helper, b, b.rider(), b.speedForTests(HoneyBadgerEntity.TROT_PACE), MoveRider.Edge.RUN_UP, MoveRider.Edge.RUN_DOWN,
                "the trotting badger", 22.0, 10.0);
    }

    /**
     * A soak (run by name only): one badger on a wide field with a few steps, a pool and a canopy, for a whole game day from
     * 15:00. The log says how long he did each thing, how many places he dug and how far he went; he must have slept, drunk
     * and dug, never stood still awake for a minute, and never been in a block.
     */
    @GameTest(template = "arena", timeoutTicks = 24400, skyAccess = true, batch = "stress_badger")
    public static void stressHoneyBadgerDay(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos o = helper.absolutePos(BlockPos.ZERO);
        // (a test's own clock and its loaded chunks cover only its arena: these cover his whole range)
        TestClock.movingOver(helper, new net.minecraft.world.phys.AABB(o.getX() - 32, o.getY() - 8, o.getZ() - 32, o.getX() + 161,
                o.getY() + 24, o.getZ() + 161), 9000L);
        for (int x = -32; x <= 160; x += 16) {
            for (int z = -32; z <= 160; z += 16) {
                level.setChunkForced((o.getX() + x) >> 4, (o.getZ() + z) >> 4, true);
            }
        }
        field(helper, 128, 128, Blocks.GRASS_BLOCK);
        for (int x = 0; x <= 128; x++) {
            for (int z = 0; z <= 128; z++) {
                for (int y = FEET; y <= FEET + 8; y++) {               // (the test's arena, 64 blocks wide, has an unseen wall round it)
                    level.setBlock(helper.absolutePos(new BlockPos(x, y, z)), Blocks.AIR.defaultBlockState(), 2);
                }
                int rise = (x / 16 + z / 16) % 3 == 0 ? 1 : 0;         // a plateau a block up here and there
                if (rise > 0) {
                    level.setBlock(helper.absolutePos(new BlockPos(x, FEET, z)), Blocks.GRASS_BLOCK.defaultBlockState(), 2);
                }
                if (x >= 70 && x <= 76 && z >= 54 && z <= 60) {
                    level.setBlock(helper.absolutePos(new BlockPos(x, FEET, z)), Blocks.AIR.defaultBlockState(), 2);
                    level.setBlock(helper.absolutePos(new BlockPos(x, GROUND, z)), Blocks.WATER.defaultBlockState(), 2);
                }
                if (x % 24 < 4 && z % 24 < 4) {
                    level.setBlock(helper.absolutePos(new BlockPos(x, FEET + 4, z)),
                            Blocks.OAK_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true), 2);
                }
            }
        }
        HoneyBadgerEntity b = badger(helper, 64.5, 64.5, 0.0F);
        int[] ticks = new int[13];
        int[] dug = {0}, idle = {0}, longest = {0}, inBlock = {0}, moves = {0}, going = {0};
        double[] went = {0}, farthest = {0};
        byte[] last = {0};
        Vec3[] was = {b.position()};
        String[] stuckAt = {""};
        boolean[] onMove = {false};
        helper.onEachTick(() -> {
            byte d = b.doing();
            ticks[d]++;
            if (d == HoneyBadgerEntity.EAT && last[0] == HoneyBadgerEntity.DIG) {
                dug[0]++;
            }
            last[0] = d;
            double step = b.position().distanceTo(was[0]);
            went[0] += step;
            was[0] = b.position();
            going[0] += step > 0.02 ? 1 : 0;
            idle[0] = d == HoneyBadgerEntity.CALM && step < 0.005 ? idle[0] + 1 : 0;
            if (idle[0] > longest[0]) {
                longest[0] = idle[0];
                stuckAt[0] = b.about();
            }
            if (!level.noCollision(b, b.getBoundingBox().deflate(0.01))) {
                inBlock[0]++;
            }
            boolean move = b.rider().play() != null;
            moves[0] += move && !onMove[0] ? 1 : 0;
            onMove[0] = move;
            BlockPos h = b.homeForTests();
            farthest[0] = h == null ? 0 : Math.max(farthest[0], Math.hypot(b.getX() - h.getX(), b.getZ() - h.getZ()));
        });
        helper.runAtTickTime(24200, () -> {
            for (int x = -32; x <= 160; x += 16) {
                for (int z = -32; z <= 160; z += 16) {
                    level.setChunkForced((o.getX() + x) >> 4, (o.getZ() + z) >> 4, false);
                }
            }
            StringBuilder s = new StringBuilder();
            String[] names = {"calm", "alert", "sniff", "snarl", "bite", "dig", "bed", "eat", "drink", "shake", "down", "asleep", "up"};
            for (int i = 0; i < names.length; i++) {
                s.append(names[i]).append(' ').append(ticks[i]).append(", ");
            }
            SavannaMod.LOGGER.info("[badger day] ticks: {}on the move {}; dug {} places, went {} blocks, at most {} from home, {} block moves, {} ticks in a block, stood at most {} ticks ({})",
                    s, going[0], dug[0], (int) went[0], (int) farthest[0], moves[0], inBlock[0], longest[0], stuckAt[0]);
            helper.assertTrue(ticks[HoneyBadgerEntity.REST] > 4000, "he slept only " + ticks[HoneyBadgerEntity.REST] + " ticks of the heat's 6000");
            helper.assertTrue(dug[0] >= 4, "he dug only " + dug[0] + " places in a day");
            helper.assertTrue(b.drankDayForTests() >= 0 && ticks[HoneyBadgerEntity.DRINK] > 100, "he never drank");
            helper.assertTrue(longest[0] < 1200, "he stood still awake " + longest[0] + " ticks: " + stuckAt[0]);
            helper.assertTrue(inBlock[0] == 0, "he was in a block " + inBlock[0] + " ticks");
            helper.succeed();
        });
    }
}
