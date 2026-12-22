package com.antcolonies.savanna.gametest;

import com.antcolonies.gametest.TestClock;
import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.animal.LeopardTortoiseEntity;
import com.antcolonies.savanna.registry.SavannaEntities;
import com.antcolonies.savanna.registry.SavannaMobCategories;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BiomeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoublePlantBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The leopard tortoise (2026-12-10, {@code docs/plans/leopard-tortoise-game.md}): spawning by itself (the spawning check
 * list, with the world's own checks), its night asleep in its shell in cover, the morning sun, the midday shade, its drink,
 * grazing at its plod, its shell against a player coming near and its snap at a face that struck it. Each test lays its
 * own flat grass field (stone at relative y 0, grass at y 1; a tortoise stands at y 2), with sky access, and keeps its own
 * still clock.
 */
@GameTestHolder(SavannaMod.MODID)
@PrefixGameTestTemplate(false)
public class LeopardTortoiseTests {
    /** The ground's top block (relative y), and where a tortoise's feet stand. */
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

    /** A tuft of tall grass standing at x, z (relative), on the field. */
    private static void tallGrass(GameTestHelper helper, int x, int z) {
        ServerLevel level = helper.getLevel();
        level.setBlock(helper.absolutePos(new BlockPos(x, FEET, z)),
                Blocks.TALL_GRASS.defaultBlockState().setValue(DoublePlantBlock.HALF, DoubleBlockHalf.LOWER), 2);
        level.setBlock(helper.absolutePos(new BlockPos(x, FEET + 1, z)),
                Blocks.TALL_GRASS.defaultBlockState().setValue(DoublePlantBlock.HALF, DoubleBlockHalf.UPPER), 2);
    }

    /** A grown tortoise standing at x, z (relative) facing {@code yaw}, as the world spawns one (its own goals on). */
    private static LeopardTortoiseEntity tortoise(GameTestHelper helper, int x, int z, float yaw) {
        ServerLevel level = helper.getLevel();
        LeopardTortoiseEntity t = SavannaEntities.LEOPARD_TORTOISE.get().create(level);
        BlockPos at = helper.absolutePos(new BlockPos(x, FEET, z));
        t.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, yaw, 0.0F);
        t.finalizeSpawn(level, level.getCurrentDifficultyAt(at), MobSpawnType.SPAWN_EGG, null);
        t.life().setUp(false, level.getRandom());
        t.life().apply();
        t.setPersistenceRequired();                         // (a stand-in player another test left in the world must not despawn it)
        level.addFreshEntity(t);
        return t;
    }

    /** A test player standing at x, z (relative), not crouching or sprinting (the game's test player plays in creative). */
    private static ServerPlayer walker(GameTestHelper helper, double x, double z) {
        ServerPlayer p = helper.makeMockServerPlayerInLevel();
        BlockPos at = helper.absolutePos(new BlockPos(0, FEET, 0));
        p.moveTo(at.getX() + x, at.getY(), at.getZ() + z, 0.0F, 0.0F);
        return p;
    }

    /** Takes a test player out of the world (a player left behind changes later tests' spawning). */
    private static void gone(GameTestHelper helper, ServerPlayer p) {
        helper.getLevel().getServer().getPlayerList().remove(p);
    }

    private static double flat(LeopardTortoiseEntity t, double x, double z) {
        return Math.hypot(t.getX() - x, t.getZ() - z);
    }

    /** Whether it stands on this spot (relative x, z): its middle within half a block of the spot's middle. */
    private static boolean on(GameTestHelper helper, LeopardTortoiseEntity t, int x, int z) {
        BlockPos at = helper.absolutePos(new BlockPos(x, FEET, z));
        return flat(t, at.getX() + 0.5, at.getZ() + 0.5) < 0.5;
    }

    /**
     * The spawning check list (CLAUDE.md): the tortoise has its own group (cap 2, no other kind in its spawn lists), is in
     * every savanna biome's list alone in its groups of one; the world's own checks pass it on grass, coarse dirt and a
     * grass tuft open to the sky at the ground's top only, never in or over water, on mud or stone, or under a roof. Spawned
     * by the world, its home is where it came, and it is kept near a player and removed far off.
     */
    @GameTest(template = "arena", timeoutTicks = 100, skyAccess = true)
    public static void leopardTortoisesSpawnByThemselvesOnOpenGrass(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        var type = SavannaEntities.LEOPARD_TORTOISE.get();
        // 1. its group and its spawn lists
        helper.assertTrue(type.getCategory() == SavannaMobCategories.leopardTortoise() && type.getCategory().getMaxInstancesPerChunk() == 2,
                "the tortoise is in group " + type.getCategory().getName() + " (cap " + type.getCategory().getMaxInstancesPerChunk() + "), not its own of 2");
        var biomes = level.registryAccess().registryOrThrow(Registries.BIOME);
        int[] savannas = {0};
        biomes.holders().forEach(b -> {
            var list = b.value().getMobSettings().getMobs(SavannaMobCategories.leopardTortoise()).unwrap();
            helper.assertTrue(list.stream().allMatch(d -> d.type == type), b.key().location() + " spawns another kind in the tortoises' group");
            if (b.is(BiomeTags.IS_SAVANNA)) {
                savannas[0]++;
                helper.assertTrue(list.stream().anyMatch(d -> d.type == type && d.minCount == 1 && d.maxCount == 1),
                        b.key().location() + " has no leopard tortoises (alone) in its spawn list");
            }
        });
        helper.assertTrue(savannas[0] > 0, "no savanna biome found");
        // 2. a field of grounds: grass, coarse dirt, a tuft, water, mud, stone, a roofed spot
        field(helper, 0, 0, 20, 20);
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
                        + " spawn a tortoise (" + level.getBlockState(helper.absolutePos(new BlockPos(c[0], GROUND, c[1]))) + " under it)");
            }
        }
        for (int[] c : no) {
            for (int y = GROUND - 1; y <= FEET + 2; y++) {
                helper.assertFalse(RiverLifeTests.worldWouldSpawn(level, type, helper.absolutePos(new BlockPos(c[0], y, c[1]))),
                        "the world would spawn a tortoise at " + c[0] + ", " + y + ", " + c[1] + " over "
                                + level.getBlockState(helper.absolutePos(new BlockPos(c[0], GROUND, c[1]))));
            }
        }
        int spots = 0, tried = 0;
        for (int x = 0; x <= 20; x++) {
            for (int z = 0; z <= 20; z++) {
                for (int y = GROUND - 1; y <= FEET + 3; y++) {
                    tried++;
                    if (RiverLifeTests.worldWouldSpawn(level, type, helper.absolutePos(new BlockPos(x, y, z)))) {
                        spots++;
                    }
                }
            }
        }
        SavannaMod.LOGGER.info("[tortoise spawns] the world would spawn a tortoise at {} of {} spots over the field (one height in {} of a column's), weight 10, alone in its group",
                spots, tried, FEET + 4 - GROUND + 1);
        // 3. the world's own spawn gives it a home where it came
        LeopardTortoiseEntity t = type.create(level);
        BlockPos at = helper.absolutePos(new BlockPos(4, FEET, 4));
        t.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, 0, 0);
        t.finalizeSpawn(level, level.getCurrentDifficultyAt(at), MobSpawnType.NATURAL, null);
        helper.assertTrue(at.equals(t.homeForTests()), "a spawned tortoise's home is " + t.homeForTests() + ", not where it came " + at);
        helper.assertTrue(t.removeWhenFarAway(130 * 130) && !t.removeWhenFarAway(90 * 90), "a tortoise is not kept near a player and removed far off");
        t.discard();
        helper.succeed();
    }

    /** At night (20:00) it plods to the tall grass 6 blocks off and sleeps there in its shell. */
    @GameTest(template = "arena", timeoutTicks = 1600, skyAccess = true)
    public static void aTortoiseSleepsInItsShellInCoverAtNight(GameTestHelper helper) {
        TestClock.still(helper, 20.0);
        field(helper, 0, 0, 32, 32);
        tallGrass(helper, 22, 16);
        LeopardTortoiseEntity t = tortoise(helper, 16, 16, 0.0F);
        helper.succeedWhen(() -> {
            helper.assertTrue(t.doing() == LeopardTortoiseEntity.RETRACT_HOLD && t.doingForTests() > 20,
                    "the tortoise is not asleep in its shell: " + t.about());
            helper.assertTrue(on(helper, t, 22, 16), "it sleeps at " + t.blockPosition() + ", not in the tall grass: " + t.about());
            SavannaMod.LOGGER.info("[tortoise] asleep in cover after {} ticks", helper.getTick());
        });
    }

    /** In the morning (7:00), out on open grass with the sky over it, it lies down to bask where it is. */
    @GameTest(template = "arena", timeoutTicks = 300, skyAccess = true)
    public static void aTortoiseBasksInTheMorningSun(GameTestHelper helper) {
        TestClock.still(helper, 7.0);
        field(helper, 0, 0, 32, 32);
        LeopardTortoiseEntity t = tortoise(helper, 16, 16, 0.0F);
        helper.succeedWhen(() -> {
            helper.assertTrue(t.doing() == LeopardTortoiseEntity.BASK, "the tortoise is not basking: " + t.about());
            helper.assertTrue(on(helper, t, 16, 16), "it basks at " + t.blockPosition() + ", not where it stood in the sun");
        });
    }

    /** In the midday heat (12:00) it plods to the shade of a leafy canopy 8 blocks off and lies there. */
    @GameTest(template = "arena", timeoutTicks = 1800, skyAccess = true)
    public static void aTortoiseLiesInTheShadeAtMidday(GameTestHelper helper) {
        TestClock.still(helper, 12.0);
        field(helper, 0, 0, 32, 32);
        ServerLevel level = helper.getLevel();
        for (int x = 24; x <= 27; x++) {
            for (int z = 14; z <= 18; z++) {
                level.setBlock(helper.absolutePos(new BlockPos(x, FEET + 3, z)),
                        Blocks.OAK_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true), 2);
            }
        }
        LeopardTortoiseEntity t = tortoise(helper, 16, 16, 0.0F);
        helper.succeedWhen(() -> {
            helper.assertTrue(t.doing() == LeopardTortoiseEntity.BASK, "the tortoise is not lying down: " + t.about());
            helper.assertTrue(helper.getLevel().getBlockState(t.blockPosition().above(3)).is(Blocks.OAK_LEAVES),
                    "it lies at " + t.blockPosition() + ", not under the leaves: " + t.about());
            SavannaMod.LOGGER.info("[tortoise] in the shade after {} ticks", helper.getTick());
        });
    }

    /**
     * In the afternoon (16:00), not having drunk today, it plods to the bank of a pool 8 blocks off and drinks there; the
     * day is marked drunk.
     */
    @GameTest(template = "arena", timeoutTicks = 1800, skyAccess = true)
    public static void aTortoiseDrinksAtWaterInTheAfternoon(GameTestHelper helper) {
        TestClock.still(helper, 16.0);
        field(helper, 0, 0, 32, 32);
        ServerLevel level = helper.getLevel();
        for (int x = 24; x <= 27; x++) {
            for (int z = 14; z <= 18; z++) {
                level.setBlock(helper.absolutePos(new BlockPos(x, GROUND, z)), Blocks.WATER.defaultBlockState(), 2);
            }
        }
        LeopardTortoiseEntity t = tortoise(helper, 16, 16, 0.0F);
        boolean[] drank = {false};
        helper.onEachTick(() -> drank[0] |= t.doing() == LeopardTortoiseEntity.DRINK);
        helper.succeedWhen(() -> {
            helper.assertTrue(drank[0], "the tortoise never drank: " + t.about());
            helper.assertTrue(t.drankDayForTests() >= 0, "its drink is not marked: " + t.about());
            // on the bank: its middle within a block and a bit of the pool's edge (x 24 to 27, z 14 to 18), not in it
            BlockPos a = helper.absolutePos(new BlockPos(24, GROUND, 14)), b = helper.absolutePos(new BlockPos(27, GROUND, 18));
            double ox = Math.max(0, Math.max(a.getX() - t.getX(), t.getX() - (b.getX() + 1)));
            double oz = Math.max(0, Math.max(a.getZ() - t.getZ(), t.getZ() - (b.getZ() + 1)));
            double off = Math.hypot(ox, oz);
            helper.assertTrue(off > 0.2 && off < 1.3 && !t.isInWater(), "it drank " + off + " blocks off the pool's edge, not on the bank: " + t.about());
            SavannaMod.LOGGER.info("[tortoise] drank after {} ticks", helper.getTick());
        });
    }

    /**
     * Grazing (10:00) among tufts of tall grass: it grazes, crops a tall tuft short, and plods between them at 0.15 to
     * 0.4 blocks a second at its fastest over a second, never faster.
     */
    @GameTest(template = "arena", timeoutTicks = 1700, skyAccess = true)
    public static void aTortoiseGrazesAndPlods(GameTestHelper helper) {
        TestClock.still(helper, 10.0);
        field(helper, 0, 0, 40, 32);
        int[][] tufts = {{20, 16}, {24, 18}, {27, 14}, {22, 21}};
        for (int[] c : tufts) {
            tallGrass(helper, c[0], c[1]);
        }
        LeopardTortoiseEntity t = tortoise(helper, 16, 16, 0.0F);
        boolean[] grazed = {false};
        double[] fastest = {0};
        java.util.ArrayDeque<double[]> trail = new java.util.ArrayDeque<>();
        helper.onEachTick(() -> {
            grazed[0] |= t.doing() == LeopardTortoiseEntity.GRAZE;
            trail.addLast(new double[] {t.getX(), t.getZ()});
            if (trail.size() > 21) {
                trail.removeFirst();
                double[] a = trail.peekFirst(), b = trail.peekLast();
                fastest[0] = Math.max(fastest[0], Math.hypot(b[0] - a[0], b[1] - a[1]));   // blocks a second, over 20 ticks
            }
        });
        helper.runAtTickTime(1600, () -> {
            int cropped = 0;
            for (int[] c : tufts) {
                if (helper.getLevel().getBlockState(helper.absolutePos(new BlockPos(c[0], FEET, c[1]))).is(Blocks.SHORT_GRASS)) {
                    cropped++;
                }
            }
            helper.assertTrue(grazed[0], "the tortoise never grazed: " + t.about());
            helper.assertTrue(cropped >= 1, "no tuft was cropped short: " + t.about());
            helper.assertTrue(fastest[0] >= 0.15 && fastest[0] <= 0.4, "its plod peaked at " + fastest[0] + " blocks a second, not 0.15 to 0.4");
            SavannaMod.LOGGER.info("[tortoise] grazing: {} tufts cropped, fastest {} b/s at size {}", cropped, fastest[0], t.getScale());
            helper.succeed();
        });
    }

    /**
     * Grazing (10:00), a player walking up pulls it into its shell at about 3 blocks; it stays in while the player stands
     * 2 blocks off, and comes out 5 to 8 s after the player has gone.
     */
    @GameTest(template = "arena", timeoutTicks = 900, skyAccess = true)
    public static void aTortoisePullsInFromAPlayerAndComesOutWhenTheyGo(GameTestHelper helper) {
        TestClock.still(helper, 10.0);
        field(helper, 0, 0, 40, 32);
        LeopardTortoiseEntity t = tortoise(helper, 16, 16, 0.0F);
        ServerPlayer[] p = {null};
        double[] inAt = {-1};
        int[] stoodFrom = {-1}, goneAt = {-1}, outAt = {-1};
        boolean[] stayedIn = {true};
        helper.onEachTick(() -> {
            long tick = helper.getTick();
            if (tick == 40) {
                p[0] = walker(helper, t.getX() - helper.absolutePos(BlockPos.ZERO).getX() + 9.0, t.getZ() - helper.absolutePos(BlockPos.ZERO).getZ());
            }
            if (p[0] == null) {
                return;
            }
            double d = flat(t, p[0].getX(), p[0].getZ());
            if (inAt[0] < 0) {
                p[0].moveTo(p[0].getX() - 0.1, p[0].getY(), p[0].getZ(), 90.0F, 0.0F);   // walking up at 2 blocks a second
                if (t.inShell()) {
                    inAt[0] = d;
                }
                return;
            }
            if (stoodFrom[0] < 0) {
                if (d > 2.0) {
                    p[0].moveTo(p[0].getX() - 0.1, p[0].getY(), p[0].getZ(), 90.0F, 0.0F);
                } else {
                    stoodFrom[0] = (int) tick;
                }
                return;
            }
            if (goneAt[0] < 0) {
                stayedIn[0] &= t.doing() == LeopardTortoiseEntity.RETRACT_HOLD || t.doing() == LeopardTortoiseEntity.RETRACT_IN;
                if (tick >= stoodFrom[0] + 100) {
                    p[0].moveTo(p[0].getX() + 14.0, p[0].getY(), p[0].getZ(), 90.0F, 0.0F);
                    goneAt[0] = (int) tick;
                }
                return;
            }
            if (outAt[0] < 0 && t.doing() == LeopardTortoiseEntity.RETRACT_OUT) {
                outAt[0] = (int) tick;
            }
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(inAt[0] >= 0, "the tortoise never pulled in: " + t.about());
            helper.assertTrue(outAt[0] >= 0, "the tortoise has not come out yet: " + t.about());
            helper.assertTrue(inAt[0] >= 2.6 && inAt[0] <= 3.9, "it pulled in with the player " + inAt[0] + " blocks off, not at about 3");
            helper.assertTrue(stayedIn[0], "it came out while the player stood 2 blocks off");
            int out = outAt[0] - goneAt[0];
            helper.assertTrue(out >= 95 && out <= 170, "it came out " + out + " ticks after the player went, not 5 to 8 s");
            SavannaMod.LOGGER.info("[tortoise] shell: in at {} blocks, out {} ticks after the player went", inAt[0], out);
            gone(helper, p[0]);
        });
    }

    /**
     * Struck in the face by a survival player close in front while it grazes (10:00), a grown tortoise snaps back (half a
     * heart) and then pulls in; struck in its shell, it takes a quarter of the blow and is not knocked back.
     */
    @GameTest(template = "arena", timeoutTicks = 400, skyAccess = true)
    public static void aTortoiseStruckInTheFaceSnapsThenPullsIn(GameTestHelper helper) {
        TestClock.still(helper, 10.0);
        field(helper, 0, 0, 32, 32);
        tallGrass(helper, 15, 16);                          // grass at its beak: it grazes it, facing it
        LeopardTortoiseEntity t = tortoise(helper, 16, 16, 90.0F);
        Player p = helper.makeMockPlayer(GameType.SURVIVAL);
        int[] hitAt = {-1}, inAt = {-1};
        float[] before = {0}, inShellLoss = {-1};
        double[] knock = {-1};
        boolean[] snapped = {false};
        helper.onEachTick(() -> {
            long tick = helper.getTick();
            if (hitAt[0] < 0 && t.doing() == LeopardTortoiseEntity.GRAZE && t.doingForTests() > 20) {
                float yaw = t.getYRot() * Mth.DEG_TO_RAD;
                p.moveTo(t.getX() - Mth.sin(yaw) * 1.6, t.getY(), t.getZ() + Mth.cos(yaw) * 1.6, t.getYRot() + 180.0F, 0.0F);
                t.hurt(helper.getLevel().damageSources().playerAttack(p), 2.0F);
                helper.assertTrue(t.doing() == LeopardTortoiseEntity.BITE, "struck in the face it did not snap: " + t.about());
                hitAt[0] = (int) tick;
                return;
            }
            if (hitAt[0] < 0) {
                return;
            }
            snapped[0] |= p.getHealth() < p.getMaxHealth();
            if (inAt[0] < 0 && t.doing() == LeopardTortoiseEntity.RETRACT_HOLD) {
                inAt[0] = (int) tick;
            }
            if (inAt[0] >= 0 && tick == inAt[0] + 20) {
                before[0] = t.getHealth();
                double x = t.getX(), z = t.getZ();
                t.hurt(helper.getLevel().damageSources().playerAttack(p), 4.0F);
                inShellLoss[0] = before[0] - t.getHealth();
                knock[0] = Math.hypot(t.getDeltaMovement().x, t.getDeltaMovement().z) + Math.hypot(t.getX() - x, t.getZ() - z);
            }
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(hitAt[0] >= 0, "the tortoise never grazed facing the grass: " + t.about());
            helper.assertTrue(snapped[0], "its snap never landed on the player in front of it");
            helper.assertTrue(inAt[0] >= 0 && inAt[0] - hitAt[0] <= 60, "it did not pull in after its snap: " + t.about());
            helper.assertTrue(inShellLoss[0] >= 0, "not yet struck in its shell");
            helper.assertTrue(inShellLoss[0] > 0.0F && inShellLoss[0] <= 1.05F, "struck for 4 in its shell it lost " + inShellLoss[0] + ", not a quarter or less");
            helper.assertTrue(knock[0] < 0.01, "struck in its shell it was knocked " + knock[0]);
            SavannaMod.LOGGER.info("[tortoise] snap: in its shell {} ticks after the blow, lost {} to a blow of 4 there", inAt[0] - hitAt[0], inShellLoss[0]);
        });
    }
}
