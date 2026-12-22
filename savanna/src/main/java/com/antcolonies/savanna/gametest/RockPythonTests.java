package com.antcolonies.savanna.gametest;

import com.antcolonies.gametest.TestClock;
import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.animal.RockPythonEntity;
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
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The African rock python (2026-12-02, {@code docs/plans/rock-python-game.md}): spawning by itself (the spawning check list,
 * with the world's own checks), its evening walk to an ambush spot (its slither's and creep's paces measured, the tongue
 * as it stops, its body's hit boxes along its way), basking coiled and rearing up into its fortress at a player and
 * retreating watchfully, warning and then striking a player who comes too close (the bite on the strike's own tick, two
 * strikes and away), and swimming afloat across deep water and out. Each test lays its own flat grass field (stone at
 * relative y 0, grass at y 1; a python lies at y 2), open to the sky, and keeps its own still clock. Every python is made
 * size 1 (no giant rolled), so the numbers are the plan's.
 */
@GameTestHolder(SavannaMod.MODID)
@PrefixGameTestTemplate(false)
public class RockPythonTests {
    /** The ground's top block (relative y), and where a python lies. */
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

    /** A grown python of size 1 lying at x, y, z (relative), heading this way, as the world spawns one (its own mind on). */
    private static RockPythonEntity python(GameTestHelper helper, double x, int y, double z, float yaw) {
        ServerLevel level = helper.getLevel();
        RockPythonEntity p = SavannaEntities.ROCK_PYTHON.get().create(level);
        BlockPos at = helper.absolutePos(new BlockPos(Mth.floor(x), y, Mth.floor(z)));
        p.moveTo(at.getX() + x - Mth.floor(x), at.getY(), at.getZ() + z - Mth.floor(z), yaw, 0.0F);
        p.finalizeSpawn(level, level.getCurrentDifficultyAt(at), MobSpawnType.SPAWN_EGG, null);
        p.life().setUp(false, level.getRandom());
        p.life().setOwnSize(1.0F);
        p.life().apply();
        p.grew();
        p.setHealth(p.getMaxHealth());
        p.setPersistenceRequired();                         // (a stand-in player another test left in the world must not despawn it)
        level.addFreshEntity(p);
        return p;
    }

    /** A test player standing at x, z (relative, at the field's top), not crouching. */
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

    private static double flat(double ax, double az, double bx, double bz) {
        return Math.hypot(ax - bx, az - bz);
    }

    /** Where its head's way points (a unit step along its heading). */
    private static Vec3 ahead(RockPythonEntity p, double blocks) {
        float r = p.getYRot() * Mth.DEG_TO_RAD;
        return new Vec3(p.getX() - Mth.sin(r) * blocks, p.getY(), p.getZ() + Mth.cos(r) * blocks);
    }

    /** The farthest of its hit boxes from its box (blocks, along the ground). */
    private static double farthestBead(RockPythonEntity p) {
        double far = 0;
        for (var bead : p.beadsForTests()) {
            far = Math.max(far, flat(bead.getX(), bead.getZ(), p.getX(), p.getZ()));
        }
        return far;
    }

    /**
     * The spawning check list (CLAUDE.md): the python has its own group (cap 2, no other kind in its spawn lists), is in
     * every savanna biome's list alone; the world's own checks pass it on grass, sand, coarse dirt and under leaves, at the
     * ground's top only, never in water, on mud or stone, or under a roof of stone; and never within 48 blocks of another
     * python. Its own batch: no other test's python may be near. The share of a column's heights it passes at is logged.
     */
    @GameTest(template = "arena", timeoutTicks = 100, skyAccess = true, batch = "rock_python_spawns")
    public static void rockPythonsSpawnByThemselvesOnOpenGroundAlone(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        var type = SavannaEntities.ROCK_PYTHON.get();
        // 1. its group and its spawn lists
        helper.assertTrue(type.getCategory() == SavannaMobCategories.rockPython() && type.getCategory().getMaxInstancesPerChunk() == 2,
                "the python is in group " + type.getCategory().getName() + " (cap " + type.getCategory().getMaxInstancesPerChunk() + "), not its own of 2");
        var biomes = level.registryAccess().registryOrThrow(Registries.BIOME);
        int[] savannas = {0};
        biomes.holders().forEach(b -> {
            var list = b.value().getMobSettings().getMobs(SavannaMobCategories.rockPython()).unwrap();
            helper.assertTrue(list.stream().allMatch(d -> d.type == type), b.key().location() + " spawns another kind in the pythons' group");
            if (b.is(BiomeTags.IS_SAVANNA)) {
                savannas[0]++;
                helper.assertTrue(list.stream().anyMatch(d -> d.type == type && d.minCount == 1 && d.maxCount == 1),
                        b.key().location() + " has no rock pythons (alone) in its spawn list");
            }
        });
        helper.assertTrue(savannas[0] > 0, "no savanna biome found");
        // 2. a field of grounds: grass, sand, coarse dirt, under leaves; water, mud, stone, a stone roof
        field(helper, 0, 0, 30, 30);
        level.setBlock(helper.absolutePos(new BlockPos(8, GROUND, 12)), Blocks.SAND.defaultBlockState(), 2);
        level.setBlock(helper.absolutePos(new BlockPos(12, GROUND, 12)), Blocks.COARSE_DIRT.defaultBlockState(), 2);
        level.setBlock(helper.absolutePos(new BlockPos(20, FEET + 3, 20)), Blocks.ACACIA_LEAVES.defaultBlockState(), 2);
        level.setBlock(helper.absolutePos(new BlockPos(12, GROUND, 4)), Blocks.WATER.defaultBlockState(), 2);
        level.setBlock(helper.absolutePos(new BlockPos(14, GROUND, 4)), Blocks.MUD.defaultBlockState(), 2);
        level.setBlock(helper.absolutePos(new BlockPos(16, GROUND, 4)), Blocks.STONE.defaultBlockState(), 2);
        level.setBlock(helper.absolutePos(new BlockPos(4, FEET + 3, 20)), Blocks.STONE.defaultBlockState(), 2);
        int[][] yes = {{4, 4}, {8, 12}, {12, 12}, {20, 20}};
        int[][] no = {{12, 4}, {14, 4}, {16, 4}, {4, 20}};
        for (int[] c : yes) {
            for (int y = GROUND - 1; y <= FEET + 2; y++) {
                boolean passes = RiverLifeTests.worldWouldSpawn(level, type, helper.absolutePos(new BlockPos(c[0], y, c[1])));
                helper.assertTrue(passes == (y == FEET), "at " + c[0] + ", " + y + ", " + c[1] + " the world " + (passes ? "would" : "would not")
                        + " spawn a python (" + level.getBlockState(helper.absolutePos(new BlockPos(c[0], GROUND, c[1]))) + " under it)");
            }
        }
        for (int[] c : no) {
            for (int y = GROUND - 1; y <= FEET + 2; y++) {
                helper.assertFalse(RiverLifeTests.worldWouldSpawn(level, type, helper.absolutePos(new BlockPos(c[0], y, c[1]))),
                        "the world would spawn a python at " + c[0] + ", " + y + ", " + c[1] + " over "
                                + level.getBlockState(helper.absolutePos(new BlockPos(c[0], GROUND, c[1]))));
            }
        }
        int spots = 0, tried = 0;
        for (int x = 0; x <= 30; x++) {
            for (int z = 0; z <= 30; z++) {
                for (int y = GROUND - 1; y <= FEET + 3; y++) {
                    tried++;
                    if (RiverLifeTests.worldWouldSpawn(level, type, helper.absolutePos(new BlockPos(x, y, z)))) {
                        spots++;
                    }
                }
            }
        }
        SavannaMod.LOGGER.info("[python spawns] the world would spawn a python at {} of {} spots over the field (one height in {} of a column's), weight 10, alone in its group, cap 2",
                spots, tried, FEET + 4 - GROUND + 1);
        // 3. a python lying 30 blocks off: no other spawns there
        RockPythonEntity other = python(helper, 30.5, FEET, 30.5, 0.0F);
        helper.assertFalse(RiverLifeTests.worldWouldSpawn(level, type, helper.absolutePos(new BlockPos(4, FEET, 4))),
                "the world would spawn a python 37 blocks from another");
        other.discard();
        // 4. the world's own spawn gives it a home where it came; kept near a player, removed far off
        RockPythonEntity p = type.create(level);
        BlockPos at = helper.absolutePos(new BlockPos(4, FEET, 4));
        p.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, 0, 0);
        p.finalizeSpawn(level, level.getCurrentDifficultyAt(at), MobSpawnType.NATURAL, null);
        helper.assertTrue(p.removeWhenFarAway(130 * 130) && !p.removeWhenFarAway(90 * 90), "a python is not kept near a player and removed far off");
        p.discard();
        helper.succeed();
    }

    /**
     * Its evening (22:00): it slithers off to an ambush spot 12 to 32 blocks away at about 2 blocks a second (1.6 to 2.5 at
     * its fastest over a second), its hit boxes lying back along its way (the last 5 or more blocks behind its head), creeps
     * the last stretch (no faster than 1.9), tastes the air as it stops, and lies there resting (coiled where the ground takes
     * its coil, its box moved onto the coil's middle).
     */
    @GameTest(template = "arena", timeoutTicks = 1400, skyAccess = true)
    public static void aPythonSlithersToAnAmbushSpotAtEveningCreepsInAndRests(GameTestHelper helper) {
        TestClock.still(helper, 22.0);
        field(helper, 0, 0, 64, 64);
        RockPythonEntity p = python(helper, 32.5, FEET, 32.5, 0.0F);
        Vec3 start = p.position();
        double[] slither = {0}, creep = {0}, bead = {0};
        int[] prowlRun = {0};
        boolean[] crept = {false}, tasted = {false}, walked = {false};
        java.util.ArrayDeque<double[]> trail = new java.util.ArrayDeque<>();
        helper.onEachTick(() -> {
            trail.addLast(new double[] {p.getX(), p.getZ(), p.prowling() ? 1 : 0});
            prowlRun[0] = p.prowling() ? prowlRun[0] + 1 : 0;
            crept[0] |= p.prowling() && p.walking();
            if (p.walking()) {
                walked[0] = true;
                if (flat(p.getX(), p.getZ(), start.x, start.z) > 8.0) {
                    bead[0] = Math.max(bead[0], farthestBead(p));
                }
            }
            if (walked[0] && p.doing() == RockPythonEntity.FLICK) {
                tasted[0] = true;
            }
            if (!p.walking() || p.coilSpot() != null || p.doing() != RockPythonEntity.CALM) {
                trail.clear();                               // (only a second slithering all through counts: never the box's hop onto its coil)
            }
            if (trail.size() > 21) {
                trail.removeFirst();
                double[] a = trail.peekFirst(), b = trail.peekLast();
                double v = flat(a[0], a[1], b[0], b[1]);           // blocks a second, over 20 ticks
                if (prowlRun[0] >= 21) {
                    creep[0] = Math.max(creep[0], v);
                } else if (!p.prowling() && a[2] == 0) {
                    slither[0] = Math.max(slither[0], v);
                }
            }
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(p.restingForTests() && p.doingForTests() > 40
                    && (p.doing() == RockPythonEntity.COILED || p.doing() == RockPythonEntity.CALM && !p.walking()),
                    "the python is not resting at an ambush spot yet: " + p.about());
            double went = flat(p.getX(), p.getZ(), start.x, start.z);
            helper.assertTrue(went >= 5.5, "it rests only " + went + " blocks from where it started: " + p.about());   // (coiled, its box is the coil's middle, 3.5 behind its head)
            helper.assertTrue(slither[0] >= 1.6 && slither[0] <= 2.5, "its slither peaked at " + slither[0] + " blocks a second, not 1.6 to 2.5");
            helper.assertTrue(crept[0], "it never crept the last stretch to its ambush spot");
            helper.assertTrue(creep[0] <= 1.9, "its creep went " + creep[0] + " blocks a second, over 1.9");
            helper.assertTrue(tasted[0], "it did not taste the air as it stopped");
            helper.assertTrue(bead[0] >= 5.0, "its farthest hit box lay only " + bead[0] + " blocks behind its head on the move");
            if (p.doing() == RockPythonEntity.COILED) {
                RockPythonEntity.Coil c = p.coilSpot();
                helper.assertTrue(c != null && flat(c.x(), c.z(), p.getX(), p.getZ()) < 0.05, "coiled, its box is not on the coil's middle: " + p.about());
                helper.assertTrue(farthestBead(p) <= 1.0, "coiled, a hit box lies " + farthestBead(p) + " blocks from the coil's middle");
            }
            SavannaMod.LOGGER.info("[python] evening: slither {} b/s, creep {} b/s, went {} blocks, last hit box {} behind, resting {}",
                    slither[0], creep[0], went, bead[0], p.about());
        });
    }

    /**
     * Basking (8:00): it coils in the open sun; a player walking up is met with its fortress (the turret) at about 5 blocks,
     * never a strike from the coil; the player pressing right up to the coil sends it off in its watchful retreat (the
     * turret's way out) and away, 8 or more blocks from the player within 10 s.
     */
    @GameTest(template = "arena", timeoutTicks = 1600, skyAccess = true)
    public static void aBaskingPythonRearsUpAtAPlayerThenRetreatsWatching(GameTestHelper helper) {
        TestClock.still(helper, 8.0);
        field(helper, 0, 0, 64, 64);
        RockPythonEntity p = python(helper, 32.5, FEET, 32.5, 0.0F);
        ServerPlayer[] w = {null};
        double[] turretAt = {-1}, outAt = {-1};
        int[] coiledFrom = {-1}, fledAt = {-1};
        boolean[] struck = {false};
        helper.onEachTick(() -> {
            long t = helper.getTick();
            struck[0] |= p.doing() == RockPythonEntity.STRIKE;
            if (coiledFrom[0] < 0 && p.doing() == RockPythonEntity.COILED) {
                coiledFrom[0] = (int) t;
            }
            if (coiledFrom[0] >= 0 && w[0] == null && t >= coiledFrom[0] + 40) {
                RockPythonEntity.Coil c = p.coilSpot();
                helper.assertTrue(c != null, "coiled with no coil spot: " + p.about());
                BlockPos o = helper.absolutePos(BlockPos.ZERO);
                w[0] = walker(helper, c.x() - o.getX() + 12.0, c.z() - o.getZ());    // 12 blocks off, walking up at 2 blocks a second
            }
            if (w[0] == null) {
                return;
            }
            RockPythonEntity.Coil c = p.coilSpot();
            double d = c != null ? flat(c.x(), c.z(), w[0].getX(), w[0].getZ()) : flat(p.getX(), p.getZ(), w[0].getX(), w[0].getZ());
            if (outAt[0] < 0 && d > 1.2 + 0.3) {
                w[0].moveTo(w[0].getX() - 0.1, w[0].getY(), w[0].getZ(), 90.0F, 0.0F);
            }
            if (turretAt[0] < 0 && (p.doing() == RockPythonEntity.TURRET || p.doing() == RockPythonEntity.TURRET_IN)) {
                turretAt[0] = d;
            }
            if (outAt[0] < 0 && p.doing() == RockPythonEntity.TURRET_OUT) {
                outAt[0] = d;
            }
            if (fledAt[0] < 0 && p.fleeingForTests()) {
                fledAt[0] = (int) t;
            }
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(coiledFrom[0] >= 0, "the python never coiled to bask: " + p.about());
            helper.assertTrue(fledAt[0] >= 0, "the python never retreated: " + p.about());
            double off = flat(p.getX(), p.getZ(), w[0].getX(), w[0].getZ());
            helper.assertTrue(off >= 8.0, "the python is only " + off + " blocks from the player: " + p.about());
            helper.assertTrue(helper.getTick() <= fledAt[0] + 200, "the python got away too slowly: " + p.about());
            helper.assertTrue(turretAt[0] <= 5.6 && turretAt[0] > 3.5, "it reared into its fortress " + turretAt[0] + " blocks off, not at about 5");
            helper.assertTrue(outAt[0] >= 0 && outAt[0] <= 2.2, "it retreated with the player " + outAt[0] + " blocks off, not right up to its coil");
            helper.assertFalse(struck[0], "it struck from its coil");
            SavannaMod.LOGGER.info("[python] basking: fortress at {} blocks, retreat at {}, {} blocks off {} ticks later", turretAt[0], outAt[0],
                    off, helper.getTick() - fledAt[0]);
            gone(helper, w[0]);
        });
    }

    /**
     * Out in the evening (22:00), a player stepping in front of a slithering python: it stops and tastes the air, then hisses
     * (its warning) facing the player; the player stepping right in front of its head is struck, bitten on the strike's own
     * tick (the player loses health), and struck again; after its second strike it gives up warning and flees, 8 or more
     * blocks off within 10 s.
     */
    @GameTest(template = "arena", timeoutTicks = 1400, skyAccess = true)
    public static void aPythonHissesThenStrikesAPlayerTooCloseThenFlees(GameTestHelper helper) {
        TestClock.still(helper, 22.0);
        field(helper, 0, 0, 64, 64);
        RockPythonEntity p = python(helper, 32.5, FEET, 32.5, 0.0F);
        ServerPlayer[] w = {null};
        int[] walkedFor = {0}, hissFrom = {-1}, firstStrike = {-1}, fledAt = {-1};
        boolean[] tasted = {false}, hissedFirst = {false}, close = {false};
        float[] health = {0};
        helper.onEachTick(() -> {
            long t = helper.getTick();
            if (w[0] == null) {
                walkedFor[0] = p.walking() ? walkedFor[0] + 1 : 0;
                if (walkedFor[0] >= 30) {
                    Vec3 at = ahead(p, 4.0);
                    w[0] = MatabeleDefenceTests.survivalPlayer(helper);    // (the game's own test player plays in creative: no bite lands)
                    w[0].moveTo(at.x, helper.absolutePos(new BlockPos(0, FEET, 0)).getY(), at.z, p.getYRot() + 180.0F, 0.0F);
                    health[0] = w[0].getHealth();
                }
                return;
            }
            w[0].invulnerableTime = 0;                       // (a stand-in player never ticks its own hurt time down)
            byte d = p.doing();
            tasted[0] |= d == RockPythonEntity.FLICK;
            if (hissFrom[0] < 0 && d == RockPythonEntity.HISS) {
                hissFrom[0] = (int) t;
            }
            if (!close[0] && hissFrom[0] >= 0 && t >= hissFrom[0] + 20) {
                Vec3 at = ahead(p, 1.2);                     // right in front of its head
                w[0].moveTo(at.x, at.y, at.z, p.getYRot() + 180.0F, 0.0F);
                close[0] = true;
            }
            if (firstStrike[0] < 0 && d == RockPythonEntity.STRIKE) {
                firstStrike[0] = (int) t;
                hissedFirst[0] = hissFrom[0] >= 0;
            }
            if (fledAt[0] < 0 && p.fleeingForTests()) {
                fledAt[0] = (int) t;
            }
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(w[0] != null, "the python never set off: " + p.about());
            helper.assertTrue(fledAt[0] >= 0, "the python never fled: " + p.about());
            double off = flat(p.getX(), p.getZ(), w[0].getX(), w[0].getZ());
            helper.assertTrue(off >= 8.0, "the python is only " + off + " blocks from the player: " + p.about());
            helper.assertTrue(helper.getTick() <= fledAt[0] + 200, "the python got away too slowly: " + p.about());
            helper.assertTrue(tasted[0], "it did not taste the air at the player first");
            helper.assertTrue(hissedFirst[0], "it struck before it hissed");
            helper.assertTrue(w[0].getHealth() < health[0], "the strikes never bit the player (health " + w[0].getHealth() + " of " + health[0] + ")");
            SavannaMod.LOGGER.info("[python] the strike: hissed from tick {}, first strike {}, fled {}, player health {} of {}, {} blocks off",
                    hissFrom[0], firstStrike[0], fledAt[0], w[0].getHealth(), health[0], off);
            gone(helper, w[0]);
        });
    }

    /**
     * Put in deep water (a channel 13 wide and 3 deep) at night, it swims afloat with its crown at the surface (never on the
     * bed, at no more than 3.2 blocks a second, at least 1.2 at its fastest) and climbs out onto the bank, unhurt.
     */
    @GameTest(template = "arena", timeoutTicks = 1200, skyAccess = true)
    public static void aPythonSwimsAfloatAndClimbsOutOntoTheBank(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        TestClock.still(helper, 22.0);
        int top = 3;
        for (int x = 0; x <= 64; x++) {
            for (int z = 0; z <= 64; z++) {
                boolean channel = x >= 26 && x <= 38;
                for (int y = 0; y <= top; y++) {
                    BlockState s = y == 0 ? Blocks.STONE.defaultBlockState() : channel ? Blocks.WATER.defaultBlockState()
                            : y == top ? Blocks.GRASS_BLOCK.defaultBlockState() : Blocks.DIRT.defaultBlockState();
                    level.setBlock(helper.absolutePos(new BlockPos(x, y, z)), s, 2);
                }
            }
        }
        RockPythonEntity p = python(helper, 32.5, top, 32.5, 0.0F);
        double surface = helper.absolutePos(new BlockPos(0, top, 0)).getY() + 0.889;   // a full water block's top
        double[] fastest = {0}, lowest = {Double.MAX_VALUE};
        boolean[] onBed = {false};
        int[] outAt = {-1};
        float health = p.getHealth();
        java.util.ArrayDeque<double[]> trail = new java.util.ArrayDeque<>();
        helper.onEachTick(() -> {
            if (p.isInWater()) {
                if (helper.getTick() > 40) {
                    lowest[0] = Math.min(lowest[0], p.getY());
                    onBed[0] |= p.onGround() && p.getY() < surface - 1.5;
                }
                trail.addLast(new double[] {p.getX(), p.getZ()});
                if (trail.size() > 21) {
                    trail.removeFirst();
                    double[] a = trail.peekFirst(), b = trail.peekLast();
                    fastest[0] = Math.max(fastest[0], flat(a[0], a[1], b[0], b[1]));
                }
            } else {
                trail.clear();
                if (outAt[0] < 0 && p.onGround()) {
                    outAt[0] = (int) helper.getTick();
                }
            }
        });
        helper.succeedWhen(() -> {
            BlockPos o = helper.absolutePos(BlockPos.ZERO);
            double rx = p.getX() - o.getX();
            helper.assertTrue(outAt[0] >= 0 && (rx < 26 || rx > 39) && !p.isInWater() && p.onGround(),
                    "the python is not out on the bank: " + p.about());
            helper.assertFalse(onBed[0], "it sank to the bed");
            helper.assertTrue(lowest[0] > surface - 0.75, "afloat it sank to " + (surface - lowest[0]) + " blocks under the surface");
            helper.assertTrue(fastest[0] <= 3.2 && fastest[0] >= 1.2, "it swam at " + fastest[0] + " blocks a second at its fastest, not 1.2 to 3.2");
            helper.assertTrue(p.getHealth() >= health, "it was hurt in the water (" + p.getHealth() + " of " + health + ")");
            SavannaMod.LOGGER.info("[python] swimming: fastest {} b/s, lowest {} under the surface, out at tick {}", fastest[0],
                    surface - lowest[0], outAt[0]);
        });
    }

    /**
     * The user's report "giant python got permanently stuck here" (2026-12-04, BUGS 565): a ridge one block high lies across
     * its way, and right in front of it the ridge's block is topped by a sycamore fig's low root step (5 px: 1.3 blocks up
     * from the ground). Sent across, its route never steps onto the root step's square (Minecraft's own route finder read
     * that square as one block up and sent it there, and the python, which never jumps, pressed into it for minutes), and
     * it gets there, never pressed against a block for two seconds on end.
     */
    @GameTest(template = "arena", timeoutTicks = 600, skyAccess = true)
    public static void aPythonGoesRoundARootStepTooHighToClimb(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        TestClock.still(helper, 13.0);
        field(helper, 0, 0, 36, 23);
        for (int z = 0; z <= 23; z++) {
            level.setBlock(helper.absolutePos(new BlockPos(20, FEET, z)), Blocks.DIRT.defaultBlockState(), 2);
        }
        BlockPos root = helper.absolutePos(new BlockPos(20, FEET + 1, 11));
        level.setBlock(root, com.antcolonies.savanna.registry.TreeBlocks.FIG_ROOT.get().defaultBlockState()
                .setValue(com.antcolonies.savanna.block.FigRootBlock.LOW, true), 2);
        RockPythonEntity p = python(helper, 24.5, FEET, 11.5, 90.0F);   // facing west, the root step straight ahead
        p.led = true;                                       // (only where the test sends it)
        BlockPos goal = helper.absolutePos(new BlockPos(12, FEET, 11));
        int[] pressed = {0}, mostPressed = {0};
        boolean[] overRoot = {false};
        helper.onEachTick(() -> {
            var path = p.getNavigation().getPath();
            if (path == null || path.isDone()) {
                p.getNavigation().moveTo(goal.getX() + 0.5, goal.getY(), goal.getZ() + 0.5, 1.0);   // (sent again, as its mind does)
                path = p.getNavigation().getPath();
            }
            for (int i = 0; path != null && i < path.getNodeCount(); i++) {
                overRoot[0] |= path.getNode(i).asBlockPos().equals(root);
            }
            pressed[0] = p.horizontalCollision ? pressed[0] + 1 : 0;
            mostPressed[0] = Math.max(mostPressed[0], pressed[0]);
        });
        helper.succeedWhen(() -> {
            helper.assertFalse(overRoot[0], "its route went over the root step's square, 1.3 blocks up: " + p.about());
            helper.assertTrue(flat(p.getX(), p.getZ(), goal.getX() + 0.5, goal.getZ() + 0.5) < 2.5, "it is not across yet: " + p.about());
            helper.assertTrue(mostPressed[0] < 40, "it pressed against a block " + mostPressed[0] + " ticks on end");
            SavannaMod.LOGGER.info("[python] round the root step: across at tick {}, pressed at most {} ticks on end", helper.getTick(), mostPressed[0]);
        });
    }
}
