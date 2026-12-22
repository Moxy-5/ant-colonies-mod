package com.antcolonies.savanna.gametest;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;

import com.antcolonies.animal.Sex;
import com.antcolonies.entity.body.MoveRider;
import com.antcolonies.gametest.TestClock;
import com.antcolonies.gametest.TestIsolation;
import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.animal.ImpalaEntity;
import com.antcolonies.savanna.registry.SavannaEntities;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoublePlantBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The impala (2026-12-04, {@code docs/plans/impala-game.md}, step 1): its looks and sizes by age and sex, its paces against
 * its clips, grazing with one head always up, drinking with a watcher, the midday shade in turns, the night in the open
 * with one standing, the herd's explosion from a player and its meeting again, a sprinting player never catching one,
 * fawns at their mothers in their mothers' coats, and its coat kept through a save. Each test lays its own flat grass
 * field (stone at relative y 0, grass at y 1; an impala stands at y 2) with sky access, and keeps its own still clock.
 */
@GameTestHolder(SavannaMod.MODID)
@PrefixGameTestTemplate(false)
public class ImpalaTests {
    /** The ground's top block (relative y), and where an impala's feet stand. */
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

    /** Tall grass on every other cell from x0, z0 to x1, z1 (relative), on the field. */
    private static void tallGrass(GameTestHelper helper, int x0, int z0, int x1, int z1) {
        ServerLevel level = helper.getLevel();
        for (int x = x0; x <= x1; x++) {
            for (int z = z0; z <= z1; z++) {
                if ((x + z) % 2 != 0) {
                    continue;
                }
                level.setBlock(helper.absolutePos(new BlockPos(x, FEET, z)),
                        Blocks.TALL_GRASS.defaultBlockState().setValue(DoublePlantBlock.HALF, DoubleBlockHalf.LOWER), 2);
                level.setBlock(helper.absolutePos(new BlockPos(x, FEET + 1, z)),
                        Blocks.TALL_GRASS.defaultBlockState().setValue(DoublePlantBlock.HALF, DoubleBlockHalf.UPPER), 2);
            }
        }
    }

    /** An impala standing at x, z (relative) of this sex, a fawn when young (a newborn), its home at {@code home} (relative) or where it stands. */
    static ImpalaEntity impala(GameTestHelper helper, double x, double z, Sex sex, boolean young, BlockPos home) {
        return impala(helper, x, z, sex, young, home, null);
    }

    /** The same with its id set (a herd's leader is its first grown ewe by id). */
    static ImpalaEntity impala(GameTestHelper helper, double x, double z, Sex sex, boolean young, BlockPos home, java.util.UUID id) {
        ServerLevel level = helper.getLevel();
        ImpalaEntity i = SavannaEntities.IMPALA.get().create(level);
        if (id != null) {
            i.setUUID(id);
        }
        BlockPos at = helper.absolutePos(new BlockPos(0, FEET, 0));
        i.moveTo(at.getX() + x, at.getY(), at.getZ() + z, 90.0F, 0.0F);
        i.finalizeSpawn(level, level.getCurrentDifficultyAt(at), MobSpawnType.SPAWN_EGG, null);
        i.life().setUp(young, sex, level.getRandom());
        if (young) {
            i.life().setAge(0);
        }
        i.life().apply();
        i.fitHealth();
        i.setHealth(i.getMaxHealth());
        i.refreshDimensions();
        i.setHome(home != null ? helper.absolutePos(home) : i.blockPosition());
        level.addFreshEntity(i);
        return i;
    }

    /** A herd at x, z (relative): a ram and {@code ewes} ewes round the spot, one home for all. */
    private static List<ImpalaEntity> herd(GameTestHelper helper, int x, int z, boolean ram, int ewes) {
        List<ImpalaEntity> all = new ArrayList<>();
        BlockPos home = new BlockPos(x, FEET, z);
        if (ram) {
            all.add(impala(helper, x + 0.5, z + 0.5, Sex.MALE, false, home));
        }
        for (int k = 0; k < ewes; k++) {
            double a = k * 2.4;
            all.add(impala(helper, x + 0.5 + Math.cos(a) * 2.5, z + 0.5 + Math.sin(a) * 2.5, Sex.FEMALE, false, home));
        }
        return all;
    }

    /** A test player standing at x, z (relative), not crouching or sprinting. */
    private static ServerPlayer walker(GameTestHelper helper, double x, double z) {
        @SuppressWarnings("removal")
        ServerPlayer p = helper.makeMockServerPlayerInLevel();
        BlockPos at = helper.absolutePos(new BlockPos(0, FEET, 0));
        p.moveTo(at.getX() + x, at.getY(), at.getZ() + z, 0.0F, 0.0F);
        return p;
    }

    /** Takes a test player out of the world (a player left behind changes later tests). */
    private static void gone(GameTestHelper helper, ServerPlayer p) {
        helper.getLevel().getServer().getPlayerList().remove(p);
    }

    private static double flat(net.minecraft.world.entity.Entity a, net.minecraft.world.entity.Entity b) {
        return Math.hypot(a.getX() - b.getX(), a.getZ() - b.getZ());
    }

    /** Blocks a second over the last 20 ticks of a trail (kept at 21 points). */
    private static double pace(ArrayDeque<double[]> trail, net.minecraft.world.entity.Entity e) {
        trail.addLast(new double[] {e.getX(), e.getZ()});
        if (trail.size() <= 21) {
            return 0;
        }
        trail.removeFirst();
        double[] a = trail.peekFirst(), b = trail.peekLast();
        return Math.hypot(b[0] - a[0], b[1] - a[1]);
    }

    /**
     * Its looks by age and sex (the fawn's model while young, the ewe's for a teen ewe, the ram's for a teen ram and a grown
     * one, the ewe's for a grown ewe) and its sizes (Neon's own, the user's call 2026-12-04): a ram's box 0.85 to 0.97
     * wide, a ewe's 0.75 to 0.83, a newborn fawn's about 0.5, and a newborn drawn at its own model's size (0.93 to 1.07
     * of it); health by size; each picks its coat within its first two seconds.
     */
    @GameTest(template = "arena", timeoutTicks = 100, skyAccess = true)
    public static void impalaLookAndMeasureByAgeAndSex(GameTestHelper helper) {
        TestClock.still(helper, 8.0);
        field(helper, 0, 0, 30, 20);
        ImpalaEntity ram = impala(helper, 4.5, 4.5, Sex.MALE, false, null);
        ImpalaEntity ewe = impala(helper, 10.5, 4.5, Sex.FEMALE, false, null);
        ImpalaEntity fawn = impala(helper, 16.5, 4.5, Sex.FEMALE, true, null);
        ImpalaEntity teenRam = impala(helper, 22.5, 4.5, Sex.MALE, false, null);
        ImpalaEntity teenEwe = impala(helper, 28.5, 4.5, Sex.FEMALE, false, null);
        for (ImpalaEntity t : List.of(teenRam, teenEwe)) {
            t.life().setAge(t.life().numbers().grownAge() - 2000);
            t.life().apply();
            t.refreshDimensions();
        }
        helper.runAtTickTime(50, () -> {
            helper.assertTrue(ram.look() == ImpalaEntity.Look.RAM, "a grown male looks " + ram.look());
            helper.assertTrue(ewe.look() == ImpalaEntity.Look.EWE, "a grown female looks " + ewe.look());
            helper.assertTrue(fawn.look() == ImpalaEntity.Look.FAWN, "a young one looks " + fawn.look());
            helper.assertTrue(teenRam.look() == ImpalaEntity.Look.RAM && !teenRam.grownUp(), "a teen ram looks " + teenRam.look());
            helper.assertTrue(teenEwe.look() == ImpalaEntity.Look.EWE && !teenEwe.grownUp(), "a teen ewe looks " + teenEwe.look());
            helper.assertTrue(ram.getBbWidth() >= 0.85 && ram.getBbWidth() <= 0.97, "a ram's box is " + ram.getBbWidth() + " wide");
            helper.assertTrue(ram.getBbHeight() >= 1.5 && ram.getBbHeight() <= 1.7, "a ram's box is " + ram.getBbHeight() + " tall");
            helper.assertTrue(ewe.getBbWidth() >= 0.75 && ewe.getBbWidth() <= 0.83, "a ewe's box is " + ewe.getBbWidth() + " wide");
            helper.assertTrue(fawn.getBbWidth() >= 0.45 && fawn.getBbWidth() <= 0.55, "a newborn fawn's box is " + fawn.getBbWidth() + " wide");
            double drawn = fawn.getScale() * ImpalaEntity.MODEL_SCALE / ImpalaEntity.Look.FAWN.share;
            helper.assertTrue(drawn >= 0.93 && drawn <= 1.07, "a newborn fawn is drawn at " + drawn + " of its model, not its own size");
            helper.assertTrue(ram.getMaxHealth() > ewe.getMaxHealth() && ewe.getMaxHealth() > fawn.getMaxHealth(),
                    "health by size: ram " + ram.getMaxHealth() + ", ewe " + ewe.getMaxHealth() + ", fawn " + fawn.getMaxHealth());
            for (ImpalaEntity i : List.of(ram, ewe, fawn, teenRam, teenEwe)) {
                helper.assertTrue(i.coatPicked(), "no coat picked yet: " + i.about());
            }
            helper.succeed();
        });
    }

    /**
     * Its paces against its clips: three rams led along straight lanes at its walk, trot and gallop paces, each moving
     * near its pace (walk 1.0 to 1.5 blocks a second, trot 2.1 to 2.9, gallop 6.8 to 8.4: over a sprinting player's 5.6),
     * drawn in that gait, and its clip played within the gait's limits (its hooves never sliding).
     */
    @GameTest(template = "arena", timeoutTicks = 400, skyAccess = true)
    public static void impalaPacesMatchTheirClips(GameTestHelper helper) {
        TestClock.still(helper, 8.0);
        field(helper, 0, 0, 72, 40);
        double[] paces = {ImpalaEntity.WALK_PACE, ImpalaEntity.TROT_PACE, ImpalaEntity.GALLOP_PACE};
        String[] gaits = {"walk", "trot", "gallop"};
        double[][] bounds = {{1.0, 1.5}, {2.1, 2.9}, {6.8, 8.4}};
        List<ImpalaEntity> rams = new ArrayList<>();
        List<ArrayDeque<double[]>> trails = new ArrayList<>();
        double[] fastest = new double[3];
        boolean[] drawnRight = new boolean[3];
        String[] wrong = new String[3];
        for (int k = 0; k < 3; k++) {
            ImpalaEntity r = impala(helper, 4.5, 8.5 + 12 * k, Sex.MALE, false, null);
            r.led = true;
            rams.add(r);
            trails.add(new ArrayDeque<>());
        }
        helper.onEachTick(() -> {
            for (int k = 0; k < 3; k++) {
                ImpalaEntity r = rams.get(k);
                BlockPos end = helper.absolutePos(new BlockPos(70, FEET, 8 + 12 * k));
                if (helper.getTick() >= 10 && r.getNavigation().isDone() && r.getX() < end.getX() - 4) {
                    r.getNavigation().moveTo(end.getX() + 0.5, end.getY(), end.getZ() + 0.5, r.speedForTests(paces[k]));
                }
                double p = pace(trails.get(k), r);
                if (p > fastest[k]) {
                    fastest[k] = p;
                }
                if (helper.getTick() > 60 && r.walking() && r.getX() < end.getX() - 6) {
                    double[] need = r.gaitNeedForTests();
                    boolean ok = r.gaitForTests().equals(gaits[k]) && need[0] >= need[1] - 0.05 && need[0] <= need[2] + 0.05;
                    if (ok) {
                        drawnRight[k] = true;
                    } else if (wrong[k] == null) {
                        wrong[k] = r.gaitForTests() + " at " + String.format("%.2f", need[0]) + " of its clip (" + need[1] + " to " + need[2] + ")";
                    }
                }
            }
        });
        helper.runAtTickTime(380, () -> {
            for (int k = 0; k < 3; k++) {
                helper.assertTrue(fastest[k] >= bounds[k][0] && fastest[k] <= bounds[k][1],
                        "its " + gaits[k] + " pace peaked at " + fastest[k] + " blocks a second, not " + bounds[k][0] + " to " + bounds[k][1]);
                helper.assertTrue(drawnRight[k] && wrong[k] == null, "at its " + gaits[k] + " pace it was drawn as " + wrong[k]);
            }
            SavannaMod.LOGGER.info("[impala] paces: walk {}, trot {}, gallop {} b/s", fastest[0], fastest[1], fastest[2]);
            helper.succeed();
        });
    }

    /**
     * A herd (a ram and 4 ewes) at 8:00 in tall grass for two minutes: they graze head down ({@code graze_loop}) and one
     * head is always up: every grown one has its head down at once for at most 2 s at a time and under a tenth of the
     * time; each stands watching for the herd now and then; they stay together (each within 12 blocks of its leader).
     */
    @GameTest(template = "arena", timeoutTicks = 2600, skyAccess = true)
    public static void aGrazingHerdKeepsOneHeadUp(GameTestHelper helper) {
        TestClock.still(helper, 8.0);
        field(helper, 0, 0, 64, 64);
        tallGrass(helper, 8, 8, 56, 56);
        List<ImpalaEntity> herd = herd(helper, 32, 32, true, 4);
        int[] allDown = {0}, run = {0}, longest = {0}, seen = {0};
        boolean[] grazed = new boolean[herd.size()];
        helper.onEachTick(() -> {
            if (helper.getTick() < 100) {
                return;
            }
            seen[0]++;
            boolean every = true;
            for (int k = 0; k < herd.size(); k++) {
                ImpalaEntity i = herd.get(k);
                grazed[k] |= i.doing() == ImpalaEntity.GRAZE_LOOP;
                every &= i.headDown();
            }
            if (every) {
                allDown[0]++;
                run[0]++;
                longest[0] = Math.max(longest[0], run[0]);
            } else {
                run[0] = 0;
            }
        });
        helper.runAtTickTime(2500, () -> {
            for (int k = 0; k < herd.size(); k++) {
                helper.assertTrue(grazed[k], "impala " + k + " never grazed: " + herd.get(k).about());
                ImpalaEntity lead = herd.get(k).leader();
                helper.assertTrue(flat(herd.get(k), lead) <= 12.0, "impala " + k + " is " + flat(herd.get(k), lead) + " blocks from its leader");
            }
            helper.assertTrue(longest[0] <= 40, "every head was down at once for " + longest[0] + " ticks");
            helper.assertTrue(allDown[0] < seen[0] / 10, "every head was down " + allDown[0] + " of " + seen[0] + " ticks");
            SavannaMod.LOGGER.info("[impala] one head up: every head down {} of {} ticks, longest {}", allDown[0], seen[0], longest[0]);
            helper.succeed();
        });
    }

    /**
     * Late morning (10:36), a pool 12 blocks off: a herd of 3 ewes goes to it and each drinks ({@code drink}); while one
     * drinks another stands watching ({@code mood_alert}), never all three drinking at once; all have drunk by the end.
     */
    @GameTest(template = "arena", timeoutTicks = 2400, skyAccess = true)
    public static void aHerdDrinksWithAWatcher(GameTestHelper helper) {
        TestClock.still(helper, 10.6);
        field(helper, 0, 0, 56, 56);
        ServerLevel level = helper.getLevel();
        for (int x = 34; x <= 38; x++) {
            for (int z = 22; z <= 34; z++) {
                level.setBlock(helper.absolutePos(new BlockPos(x, GROUND, z)), Blocks.WATER.defaultBlockState(), 2);
            }
        }
        List<ImpalaEntity> herd = herd(helper, 22, 28, false, 3);
        boolean[] drank = new boolean[herd.size()];
        boolean[] watched = {false}, allAtOnce = {false};
        helper.onEachTick(() -> {
            int drinking = 0;
            boolean alert = false;
            for (int k = 0; k < herd.size(); k++) {
                ImpalaEntity i = herd.get(k);
                if (i.doing() == ImpalaEntity.DRINK) {
                    drank[k] = true;
                    drinking++;
                }
                alert |= i.doing() == ImpalaEntity.MOOD_ALERT;
            }
            watched[0] |= drinking > 0 && alert;
            allAtOnce[0] |= drinking == herd.size();
        });
        helper.succeedWhen(() -> {
            for (int k = 0; k < herd.size(); k++) {
                helper.assertTrue(drank[k] && herd.get(k).drankToday(), "impala " + k + " has not drunk yet (seen at a sip " + drank[k]
                        + ", done for today " + herd.get(k).drankToday() + "): " + herd.get(k).about());
            }
            helper.assertTrue(watched[0], "nobody stood watching while the others drank");
            helper.assertFalse(allAtOnce[0], "all three drank at once with nobody watching");
            SavannaMod.LOGGER.info("[impala] drink: all drank by tick {}", helper.getTick());
        });
    }

    /**
     * Midday (12:00, drunk already), a tree's crown 14 blocks off (leaves over the grass): a herd of 4 ewes goes under it,
     * and some lie ({@code rest}) while others stand, at the same time.
     */
    @GameTest(template = "arena", timeoutTicks = 1600, skyAccess = true)
    public static void atMiddayTheHerdRestsInTheShadeInTurns(GameTestHelper helper) {
        TestClock.still(helper, 12.0);
        field(helper, 0, 0, 56, 56);
        ServerLevel level = helper.getLevel();
        var leaves = Blocks.ACACIA_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true);
        for (int x = 30; x <= 40; x++) {
            for (int z = 22; z <= 34; z++) {
                level.setBlock(helper.absolutePos(new BlockPos(x, FEET + 4, z)), leaves, 2);
            }
        }
        List<ImpalaEntity> herd = herd(helper, 18, 28, false, 4);
        herd.forEach(ImpalaEntity::drankTodayForTests);
        boolean[] mixed = {false};
        helper.onEachTick(() -> {
            int lying = 0, standing = 0;
            for (ImpalaEntity i : herd) {
                if (!shaded(level, i)) {
                    return;
                }
                if (i.doing() == ImpalaEntity.REST) {
                    lying++;
                } else if (!i.down()) {
                    standing++;
                }
            }
            mixed[0] |= lying > 0 && standing > 0;
        });
        helper.succeedWhen(() -> {
            for (ImpalaEntity i : herd) {
                helper.assertTrue(shaded(level, i), "an impala is not in the shade (at " + helper.relativePos(i.blockPosition())
                        .toShortString() + " in the test; the crown over x 30 to 40, z 22 to 34): " + i.about());
            }
            helper.assertTrue(mixed[0], "they never lay and stood in turns in the shade");
        });
    }

    private static boolean shaded(ServerLevel level, ImpalaEntity i) {
        return level.getHeight(Heightmap.Types.MOTION_BLOCKING, i.getBlockX(), i.getBlockZ()) > i.getBlockY() + 2;
    }

    /**
     * Night (20:00), a herd of 4 ewes under a tree: they walk out to open ground (no crown within 6 blocks over them) and
     * lie down, all but one, who stands on watch.
     */
    @GameTest(template = "arena", timeoutTicks = 1600, skyAccess = true)
    public static void atNightTheHerdLiesInTheOpenWithOneOnWatch(GameTestHelper helper) {
        TestClock.still(helper, 20.0);
        field(helper, 0, 0, 56, 56);
        ServerLevel level = helper.getLevel();
        for (int y = FEET; y < FEET + 4; y++) {
            level.setBlock(helper.absolutePos(new BlockPos(28, y, 28)), Blocks.ACACIA_LOG.defaultBlockState(), 2);
        }
        var leaves = Blocks.ACACIA_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true);
        for (int x = 25; x <= 31; x++) {
            for (int z = 25; z <= 31; z++) {
                level.setBlock(helper.absolutePos(new BlockPos(x, FEET + 4, z)), leaves, 2);
            }
        }
        List<ImpalaEntity> herd = herd(helper, 28, 32, false, 4);
        BlockPos trunk = helper.absolutePos(new BlockPos(28, FEET, 28));
        helper.succeedWhen(() -> {
            int lying = 0;
            for (ImpalaEntity i : herd) {
                double d = Math.hypot(i.getX() - trunk.getX() - 0.5, i.getZ() - trunk.getZ() - 0.5);
                helper.assertTrue(d >= 6.0, "an impala lies only " + d + " blocks from the tree: " + i.about());
                if (i.doing() == ImpalaEntity.REST) {
                    lying++;
                }
            }
            helper.assertTrue(lying == herd.size() - 1, lying + " of " + herd.size() + " lie, not all but one");
        });
    }

    /**
     * A herd (a ram and 4 ewes) at 8:00, a player walking up: the first to see the player snorts ({@code snort_alarm}) and
     * the herd stands watching; at about 8 blocks it explodes: every one runs, at least two in high bounds ({@code pronk}),
     * fanned out (their ways from the herd's middle at least 50 degrees apart); then they meet again on the far side
     * (all within 14 blocks of each other, 25 or more from the player).
     */
    @GameTest(template = "arena", timeoutTicks = 1600, skyAccess = true)
    public static void aHerdExplodesFromAPlayerAndMeetsAgain(GameTestHelper helper) {
        TestClock.still(helper, 8.0);
        field(helper, 0, 0, 72, 64);
        List<ImpalaEntity> herd = herd(helper, 24, 32, true, 4);
        ServerPlayer[] p = {null};
        boolean[] snorted = {false}, alert = {false};
        boolean[] ran = new boolean[herd.size()], bounded = new boolean[herd.size()];
        int[] fleeTick = {-1}, settled = {-1};
        double[] spread = {0}, fleeAt = {-1};
        double[] mid = new double[2];
        helper.onEachTick(() -> {
            long t = helper.getTick();
            if (t == 40) {
                p[0] = walker(helper, 2.0, 32.5);
            }
            if (p[0] == null) {
                return;
            }
            for (int k = 0; k < herd.size(); k++) {
                ImpalaEntity i = herd.get(k);
                snorted[0] |= i.doing() == ImpalaEntity.SNORT_ALARM;
                alert[0] |= i.doing() == ImpalaEntity.MOOD_ALERT;
                ran[k] |= i.fleeing();
                bounded[k] |= i.pronking();
            }
            if (fleeTick[0] < 0) {
                p[0].moveTo(p[0].getX() + 0.1, p[0].getY(), p[0].getZ(), -90.0F, 0.0F);
                if (herd.stream().anyMatch(ImpalaEntity::fleeing)) {
                    fleeTick[0] = (int) t;
                    double nearest = Double.MAX_VALUE;
                    for (ImpalaEntity i : herd) {
                        mid[0] += i.getX() / herd.size();
                        mid[1] += i.getZ() / herd.size();
                        nearest = Math.min(nearest, flat(i, p[0]));
                    }
                    fleeAt[0] = nearest;
                }
                return;
            }
            if (t == fleeTick[0] + 60) {
                double lo = Double.MAX_VALUE, hi = -Double.MAX_VALUE;
                for (ImpalaEntity i : herd) {
                    double a = Math.toDegrees(Math.atan2(i.getZ() - mid[1], i.getX() - mid[0]));
                    lo = Math.min(lo, a);
                    hi = Math.max(hi, a);
                }
                spread[0] = hi - lo;
            }
            if (settled[0] < 0 && t > fleeTick[0] + 100 && herd.stream().noneMatch(ImpalaEntity::fleeing)) {
                settled[0] = (int) t;
            }
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(settled[0] >= 0, "the herd has not stopped running yet: " + herd.get(0).about());
            helper.assertTrue(snorted[0], "nobody snorted at the player");
            helper.assertTrue(alert[0], "the herd never stood watching before it ran");
            helper.assertTrue(fleeAt[0] >= 6.0 && fleeAt[0] <= 9.5, "they ran when the player was " + fleeAt[0] + " blocks from the nearest, not about 8");
            int bounds = 0;
            for (int k = 0; k < herd.size(); k++) {
                helper.assertTrue(ran[k], "impala " + k + " never ran: " + herd.get(k).about());
                bounds += bounded[k] ? 1 : 0;
            }
            helper.assertTrue(bounds >= 2, "only " + bounds + " bounded high (pronk)");
            helper.assertTrue(spread[0] >= 50.0, "they fanned out only " + spread[0] + " degrees");
            double apart = 0, off = Double.MAX_VALUE;
            for (ImpalaEntity a : herd) {
                off = Math.min(off, flat(a, p[0]));
                for (ImpalaEntity b : herd) {
                    apart = Math.max(apart, flat(a, b));
                }
            }
            helper.assertTrue(apart <= 14.0, "they met again only " + apart + " blocks apart");
            helper.assertTrue(off >= 25.0, "they met again only " + off + " blocks from the player");
            SavannaMod.LOGGER.info("[impala] explosion: ran at {}, fanned {} degrees, {} bounded, met {} apart, {} off, after {} ticks",
                    fleeAt[0], spread[0], bounds, apart, off, settled[0] - fleeTick[0]);
            gone(helper, p[0]);
        });
    }

    /**
     * A sprinting player (5.6 blocks a second) runs straight at a ewe from 12 blocks: she bounds and gallops off and the
     * gap only grows (never under 4 blocks; 5 more at the end than when she ran); her gallop peaks at 6.8 or more blocks a
     * second.
     */
    @GameTest(template = "arena", timeoutTicks = 400, skyAccess = true)
    public static void aSprintingPlayerNeverCatchesAnImpala(GameTestHelper helper) {
        TestClock.still(helper, 8.0);
        field(helper, 0, 0, 72, 72);
        ImpalaEntity ewe = impala(helper, 14.5, 14.5, Sex.FEMALE, false, null);
        ServerPlayer[] p = {null};
        double[] startGap = {-1}, closest = {Double.MAX_VALUE}, fastest = {0};
        int[] fleeTick = {-1};
        ArrayDeque<double[]> trail = new ArrayDeque<>();
        helper.onEachTick(() -> {
            long t = helper.getTick();
            if (t == 20) {
                p[0] = walker(helper, 6.0, 6.0);
                p[0].setSprinting(true);
            }
            if (p[0] == null) {
                return;
            }
            double dx = ewe.getX() - p[0].getX(), dz = ewe.getZ() - p[0].getZ(), d = Math.hypot(dx, dz);
            if (fleeTick[0] < 0 && ewe.fleeing()) {
                fleeTick[0] = (int) t;
                startGap[0] = d;
            }
            if (fleeTick[0] >= 0 && d > 0.01) {
                p[0].moveTo(p[0].getX() + dx / d * 0.28, p[0].getY(), p[0].getZ() + dz / d * 0.28, p[0].getYRot(), 0.0F);
                p[0].setSprinting(true);
                closest[0] = Math.min(closest[0], d);
                fastest[0] = Math.max(fastest[0], pace(trail, ewe));
            }
        });
        helper.runAtTickTime(200, () -> {
            double gap = flat(ewe, p[0]);
            helper.assertTrue(fleeTick[0] >= 0, "she never ran from the sprinting player: " + ewe.about());
            helper.assertTrue(closest[0] >= 4.0, "the player got within " + closest[0] + " blocks of her");
            helper.assertTrue(gap >= startGap[0] + 5.0, "the gap went from " + startGap[0] + " to only " + gap);
            helper.assertTrue(fastest[0] >= 6.8, "her gallop peaked at only " + fastest[0] + " blocks a second");
            SavannaMod.LOGGER.info("[impala] chase: gap {} to {}, closest {}, fastest {} b/s", startGap[0], gap, closest[0], fastest[0]);
            gone(helper, p[0]);
            helper.succeed();
        });
    }

    /**
     * Two ewes, each with a newborn fawn beside her, at 8:00 for a minute and a half: each fawn keeps its own mother
     * (within 7 blocks at the end, on average within 4), wears her coat, and grazes as she grazes.
     */
    @GameTest(template = "arena", timeoutTicks = 2000, skyAccess = true)
    public static void fawnsKeepToTheirMothersInTheirCoats(GameTestHelper helper) {
        TestClock.still(helper, 8.0);
        field(helper, 0, 0, 64, 64);
        tallGrass(helper, 12, 12, 52, 52);
        BlockPos home = new BlockPos(32, FEET, 32);
        ImpalaEntity m1 = impala(helper, 28.5, 32.5, Sex.FEMALE, false, home);
        ImpalaEntity m2 = impala(helper, 37.5, 32.5, Sex.FEMALE, false, home);
        ImpalaEntity f1 = impala(helper, 28.5, 34.0, Sex.MALE, true, home);
        ImpalaEntity f2 = impala(helper, 37.5, 34.0, Sex.FEMALE, true, home);
        boolean[] grazed = {false};
        double[] sum = {0};
        int[] n = {0};
        helper.onEachTick(() -> {
            for (ImpalaEntity f : List.of(f1, f2)) {
                grazed[0] |= f.doing() == ImpalaEntity.GRAZE_LOOP;
                if (helper.getTick() > 100) {
                    sum[0] += flat(f, f.mother() != null ? f.mother() : f);
                    n[0]++;
                }
            }
        });
        helper.runAtTickTime(1800, () -> {
            helper.assertTrue(f1.mother() == m1, "the first fawn's mother is not the ewe it was born beside: " + f1.about());
            helper.assertTrue(f2.mother() == m2, "the second fawn's mother is not the ewe it was born beside: " + f2.about());
            for (ImpalaEntity f : List.of(f1, f2)) {
                helper.assertTrue(flat(f, f.mother()) <= 7.0, "a fawn is " + flat(f, f.mother()) + " blocks from its mother: " + f.about());
                helper.assertTrue(f.coat() == f.mother().coat(), "a fawn wears coat " + f.coat() + ", its mother " + f.mother().coat());
            }
            double mean = sum[0] / Math.max(1, n[0]);
            helper.assertTrue(mean <= 4.0, "the fawns kept on average " + mean + " blocks from their mothers");
            helper.assertTrue(grazed[0], "no fawn grazed beside its mother");
            SavannaMod.LOGGER.info("[impala] fawns: on average {} blocks from their mothers", mean);
            helper.succeed();
        });
    }

    /** Its coat, home and sex are kept through a save: an impala of coat B saved and loaded again is coat B. */
    @GameTest(template = "arena", timeoutTicks = 60, skyAccess = true)
    public static void anImpalasCoatIsKeptThroughASave(GameTestHelper helper) {
        TestClock.still(helper, 8.0);
        field(helper, 0, 0, 12, 12);
        ImpalaEntity i = impala(helper, 6.5, 6.5, Sex.MALE, false, null);
        i.setCoat(ImpalaEntity.COAT_B);
        helper.runAtTickTime(10, () -> {
            CompoundTag tag = new CompoundTag();
            i.saveWithoutId(tag);
            ImpalaEntity again = SavannaEntities.IMPALA.get().create(helper.getLevel());
            again.load(tag);
            helper.assertTrue(again.coat() == ImpalaEntity.COAT_B && again.coatPicked(), "the coat came back as " + again.coat());
            helper.assertTrue(i.home() != null && i.home().equals(again.home()), "the home came back as " + again.home());
            helper.assertTrue(again.life().isMale() && again.look() == ImpalaEntity.Look.RAM, "it came back as " + again.look());
            again.discard();
            helper.succeed();
        });
    }

    /**
     * New land's impala ({@code worldgen/ImpalaHerds}, step 2 part A): laid on eight chunk-sized squares of open grass, each
     * with a pool and a log in it, by eight seeds: each square gets a bachelor herd (2 to 5 rams) or a breeding herd (one
     * ram, 4 to 7 ewes, at most 3 fawns of one age, each beside its own mother and in her coat), every one standing on the
     * grass (never in the pool or on the log), the grown 2 or more apart, one home for the herd; the seeds lay both kinds.
     */
    @GameTest(template = "arena", timeoutTicks = 100, skyAccess = true)
    public static void newLandLaysABreedingOrABachelorHerd(GameTestHelper helper) {
        TestClock.still(helper, 7.0);
        field(helper, 0, 0, 63, 63);
        ServerLevel level = helper.getLevel();
        int[] kinds = new int[2];
        List<List<ImpalaEntity>> herds = new ArrayList<>();
        for (int k = 0; k < 8; k++) {
            int rx = 2 + (k % 4) * 15, rz = 4 + (k / 4) * 28;
            level.setBlock(helper.absolutePos(new BlockPos(rx + 4, GROUND, rz + 4)), Blocks.WATER.defaultBlockState(), 2);
            level.setBlock(helper.absolutePos(new BlockPos(rx + 11, FEET, rz + 9)), Blocks.OAK_LOG.defaultBlockState(), 2);
            BlockPos corner = helper.absolutePos(new BlockPos(rx, GROUND, rz));
            List<ImpalaEntity> herd = com.antcolonies.savanna.worldgen.ImpalaHerds.lay(level, net.minecraft.util.RandomSource.create(21 + k),
                    corner.getX(), corner.getZ());
            helper.assertTrue(!herd.isEmpty(), "square " + k + ": nothing laid");
            herds.add(herd);
            List<ImpalaEntity> grown = herd.stream().filter(ImpalaEntity::grownUp).toList();
            long rams = grown.stream().filter(i -> i.life().isMale()).count(), ewes = grown.size() - rams;
            int fawns = herd.size() - grown.size();
            for (ImpalaEntity i : herd) {
                BlockPos feet = i.blockPosition();
                helper.assertTrue(feet.getY() == helper.absolutePos(new BlockPos(0, FEET, 0)).getY()
                        && level.getBlockState(feet.below()).is(Blocks.GRASS_BLOCK) && level.getBlockState(feet).isAir(),
                        "square " + k + ": an impala not standing on the grass at " + feet);
                helper.assertTrue(herd.get(0).home().equals(i.home()), "square " + k + ": one home for the herd");
                for (ImpalaEntity o : herd) {
                    double near = i.grownUp() && o.grownUp() ? com.antcolonies.savanna.worldgen.ImpalaHerds.APART_IN_HERD
                            : com.antcolonies.savanna.worldgen.ImpalaHerds.FAWN_APART;
                    helper.assertTrue(o == i || flat(i, o) >= near - 0.01, "square " + k + ": two impala " + flat(i, o) + " apart");
                }
            }
            if (ewes == 0) {
                helper.assertTrue(rams >= 2 && rams <= 5 && fawns == 0, "square " + k + ": a bachelor herd of " + rams + " rams and " + fawns + " fawns");
                kinds[0]++;
                continue;
            }
            helper.assertTrue(rams == 1 && ewes >= 4 && ewes <= 7 && fawns <= 3,
                    "square " + k + ": a breeding herd of " + rams + " rams, " + ewes + " ewes, " + fawns + " fawns");
            kinds[1]++;
            int age = -1;
            for (ImpalaEntity f : herd) {
                if (f.grownUp()) {
                    continue;
                }
                helper.assertTrue(f.fawn() && (age < 0 || f.life().age() == age), "square " + k + ": its fawns should be of one age");
                age = f.life().age();
                ImpalaEntity m = f.mother();
                helper.assertTrue(m != null && m.grownUp() && !m.life().isMale() && flat(f, m) <= com.antcolonies.savanna.worldgen.ImpalaHerds.FAWN_FAR + 0.01,
                        "square " + k + ": a fawn " + (m == null ? "with no mother" : flat(f, m) + " from its mother"));
                helper.assertTrue(herd.stream().filter(o -> o != f && o.fawn() && o.mother() == m).findAny().isEmpty(), "square " + k + ": two fawns of one mother");
            }
        }
        SavannaMod.LOGGER.info("[impala] laid with new land: {} bachelor herds, {} breeding herds", kinds[0], kinds[1]);
        helper.assertTrue(kinds[0] > 0 && kinds[1] > 0, "the seeds should lay both kinds, " + kinds[0] + " bachelor, " + kinds[1] + " breeding herds");
        // a fawn wears its mother's coat from its first ticks
        helper.runAtTickTime(20, () -> {
            for (List<ImpalaEntity> herd : herds) {
                for (ImpalaEntity f : herd) {
                    helper.assertTrue(!f.fawn() || f.coatPicked() && f.coat() == f.mother().coat(), "a laid fawn's coat is not its mother's");
                }
            }
            helper.succeed();
        });
    }

    // --- step 2, part B: births and growing up ---------------------------------------------------------------------

    /**
     * Births (step 2 part B): a ewe with a grown ram of her herd within 16 comes to carry; a ewe ready to breed with no ram
     * near, and a full herd (a ram and 10 ewes: 11 within 48, the life file's local limit), do not. Due at 9:00 she waits;
     * at midday her fawn is born at her side: a newborn of her herd, knowing her, in her coat, lying hidden at the nearest
     * tall grass within 6.
     */
    @GameTest(template = "arena", timeoutTicks = 700, skyAccess = true)
    public static void aEweWithHerRamNearCarriesAndDropsHerFawnAtMidday(GameTestHelper helper) {
        com.antcolonies.gametest.TestClock clock = TestClock.still(helper, 9.0);
        field(helper, 0, 0, 63, 63);
        tallGrass(helper, 0, 0, 10, 10);
        // the full herd 58 blocks along x from the pair: out of each other's 48 (the life kit counts a box 48 out)
        List<ImpalaEntity> pair = herd(helper, 3, 3, true, 1);
        ImpalaEntity ewe = pair.get(1);
        ImpalaEntity alone = impala(helper, 3.5, 40.5, Sex.FEMALE, false, new BlockPos(3, FEET, 40));
        List<ImpalaEntity> full = herd(helper, 61, 61, true, 10);
        for (ImpalaEntity i : full) {
            i.led = true;                                    // kept still where they stand (their own mind off; breeding counts them)
        }
        full.get(1).led = false;                             // one ewe of the full herd free to breed if there were room
        helper.runAtTickTime(230, () -> {
            helper.assertTrue(ewe.carryingLeft() > 0, "the ewe beside her ram did not come to carry: " + ewe.about());
            helper.assertTrue(alone.carryingLeft() < 0, "a ewe with no ram near came to carry");
            helper.assertTrue(full.get(1).carryingLeft() < 0, "a ewe of a full herd (11 within 48) came to carry");
            ewe.setCarrying(1);                              // due now, at 9:00
        });
        helper.runAtTickTime(300, () -> {
            helper.assertTrue(ewe.carryingLeft() == 0, "a due ewe should wait for midday, carrying " + ewe.carryingLeft());
            helper.assertTrue(TestIsolation.insectsOf(helper, ImpalaEntity.class).stream().noneMatch(ImpalaEntity::fawn), "a fawn born at 9:00");
            clock.skipTo(12.0);
        });
        helper.runAtTickTime(360, () -> {
            List<ImpalaEntity> fawns = TestIsolation.insectsOf(helper, ImpalaEntity.class).stream().filter(ImpalaEntity::fawn).toList();
            helper.assertTrue(fawns.size() == 1, fawns.size() + " fawns born at midday, 1 wanted");
            ImpalaEntity f = fawns.get(0);
            helper.assertTrue(f.life().age() < 100 && f.mother() == ewe && ewe.home().equals(f.home()), "the newborn: " + f.about());
            helper.assertTrue(f.coatPicked() && f.coat() == ewe.coat(), "the newborn's coat is not its mother's");
            helper.assertTrue(f.hidden() && f.hideSpot() != null, "the newborn is not hidden");
            BlockPos bed = f.hideSpot();
            helper.assertTrue(helper.getLevel().getBlockState(bed).is(Blocks.TALL_GRASS) && Math.hypot(bed.getX() + 0.5 - ewe.getX(), bed.getZ() + 0.5 - ewe.getZ()) < 8.0,
                    "the newborn's hiding place is not tall grass by its birth: " + bed);
            helper.assertTrue(ewe.carryingLeft() < 0, "she still carries after the birth");
            helper.succeed();
        });
    }

    /**
     * The hidden newborn: it walks to its hiding place and lies there; when its mother comes to it, it gets up and stands
     * at her flank, then lies down again where it was. Then the lead ewe is put 50 blocks off (kept there): the ram
     * follows her, while the mother goes out toward her and stops within 20 of her fawn (plus a little for her body). (The
     * ram grazes his way out, so his pace varies: 3,600 ticks were too few beside other tests, 6,000 leave room.)
     */
    @GameTest(template = "arena", timeoutTicks = 6000, skyAccess = true)
    public static void aNewbornLiesHiddenWhileItsMotherKeepsNearAndVisits(GameTestHelper helper) {
        TestClock.still(helper, 16.0);
        field(helper, 0, 0, 63, 63);
        tallGrass(helper, 0, 0, 63, 63);
        BlockPos home = new BlockPos(12, FEET, 12);
        ImpalaEntity lead = impala(helper, 12.5, 14.5, Sex.FEMALE, false, home, new java.util.UUID(0L, 1L));
        ImpalaEntity mother = impala(helper, 10.5, 12.5, Sex.FEMALE, false, home, new java.util.UUID(0L, 2L));
        ImpalaEntity ram = impala(helper, 12.5, 10.5, Sex.MALE, false, home, new java.util.UUID(0L, 3L));
        for (ImpalaEntity i : List.of(lead, mother, ram)) {
            i.drankTodayForTests();
        }
        helper.assertTrue(mother.leader() == lead, "the lead ewe should lead");
        ImpalaEntity[] fawn = new ImpalaEntity[1];
        double[] farthest = {0}, motherOut = {0}, ramOff = {0};
        boolean[] lay = {false}, stoodAtHer = {false}, layAgain = {false};
        helper.runAtTickTime(2, () -> fawn[0] = mother.giveBirth(helper.getLevel()));
        helper.onEachTick(() -> {
            ImpalaEntity f = fawn[0];
            if (f == null || helper.getTick() < 3) {
                return;
            }
            BlockPos bed = f.hideSpot();
            helper.assertTrue(bed != null, "the newborn stopped hiding: " + f.about());
            double fromBed = Math.hypot(bed.getX() + 0.5 - f.getX(), bed.getZ() + 0.5 - f.getZ());
            boolean down = f.doing() == ImpalaEntity.REST;
            if (!lay[0] && down && fromBed < 1.0) {
                lay[0] = true;
                mother.visitInForTests(300);
            }
            double mum = Math.hypot(bed.getX() + 0.5 - mother.getX(), bed.getZ() + 0.5 - mother.getZ());
            farthest[0] = Math.max(farthest[0], mum);
            if (mother.nursing() && !f.down() && flat(f, mother) < 1.6) {
                stoodAtHer[0] = true;
            }
            if (stoodAtHer[0] && !layAgain[0] && !mother.nursing() && down && fromBed < 1.0) {
                layAgain[0] = true;
                lead.led = true;                             // the lead ewe off to the far side of the field, and kept there
                BlockPos at = helper.absolutePos(new BlockPos(55, FEET, 55));
                lead.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, 0.0F, 0.0F);
            }
            if (layAgain[0]) {
                motherOut[0] = Math.max(motherOut[0], mum);
                ramOff[0] = Math.max(ramOff[0], Math.hypot(bed.getX() + 0.5 - ram.getX(), bed.getZ() + 0.5 - ram.getZ()));
            }
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(lay[0], "the newborn never lay at its hiding place: " + (fawn[0] == null ? "none" : fawn[0].about()));
            helper.assertTrue(stoodAtHer[0], "the newborn never stood at its mother's flank: " + fawn[0].about() + " / " + mother.about());
            helper.assertTrue(layAgain[0], "the newborn did not lie down again after her visit: " + fawn[0].about());
            helper.assertTrue(farthest[0] <= ImpalaEntity.TETHER + 3.0, "its mother went " + farthest[0] + " from its hiding place");
            helper.assertTrue(ramOff[0] >= ImpalaEntity.TETHER + 8.0, "the ram did not follow the lead ewe off, at most " + ramOff[0] + ": " + ram.about());
            helper.assertTrue(motherOut[0] >= ImpalaEntity.TETHER - 8.0, "its mother never went out toward her herd, at most " + motherOut[0] + ": " + mother.about());
            SavannaMod.LOGGER.info("[impala] the hidden newborn: its mother at most {} blocks off, the ram {}", String.format("%.1f", farthest[0]),
                    String.format("%.1f", ramOff[0]));
        });
    }

    /**
     * A hidden fawn stays down when a walking player sends its herd running (it is never in the explosion), and bolts only
     * when the player comes within 3 of it: then its hiding is over and it runs.
     */
    @GameTest(template = "arena", timeoutTicks = 800, skyAccess = true)
    public static void aHiddenFawnStaysDownWhenTheHerdRunsAndBoltsWhenNearlyTrodOn(GameTestHelper helper) {
        TestClock.still(helper, 16.0);
        field(helper, 0, 0, 63, 63);
        List<ImpalaEntity> herd = herd(helper, 30, 30, true, 2);
        ImpalaEntity mother = herd.get(1);
        ImpalaEntity[] fawn = new ImpalaEntity[1];
        ServerPlayer[] p = new ServerPlayer[1];
        helper.runAtTickTime(2, () -> fawn[0] = mother.giveBirth(helper.getLevel()));
        helper.runAtTickTime(200, () -> {
            ImpalaEntity f = fawn[0];
            helper.assertTrue(f.hidden() && f.down(), "the newborn is not lying hidden: " + f.about());
            // a walking player 7 blocks from the mother, on the far side from the fawn: in her flight reach (8), out of its 3
            double ax = mother.getX() - f.getX(), az = mother.getZ() - f.getZ(), len = Math.max(0.1, Math.hypot(ax, az));
            BlockPos origin = helper.absolutePos(new BlockPos(0, FEET, 0));
            p[0] = walker(helper, mother.getX() + ax / len * 7.0 - origin.getX(), mother.getZ() + az / len * 7.0 - origin.getZ());
        });
        helper.runAtTickTime(260, () -> {
            ImpalaEntity f = fawn[0];
            helper.assertTrue(mother.fleeing(), "the herd did not run from the player 7 blocks off: " + mother.about());
            helper.assertTrue(f.hidden() && !f.fleeing() && f.down(), "the hidden fawn got up and ran with the herd: " + f.about());
            p[0].moveTo(f.getX() + 2.0, f.getY(), f.getZ(), 0.0F, 0.0F);
        });
        helper.runAtTickTime(300, () -> {
            ImpalaEntity f = fawn[0];
            helper.assertTrue(!f.hidden() && f.fleeing(), "the fawn did not bolt from a player 2 blocks off: " + f.about());
            gone(helper, p[0]);
            helper.succeed();
        });
    }

    /**
     * A young ram leaves as a teen: from a breeding herd, he takes the home of the nearest bachelor herd with room (a full
     * one of 6 nearer is passed by); a young ewe stays. His horns grow through his teen days: small as he turns teen, full
     * when grown.
     */
    @GameTest(template = "arena", timeoutTicks = 400, skyAccess = true)
    public static void aYoungRamLeavesForABachelorHerdAndHisHornsGrow(GameTestHelper helper) {
        TestClock.still(helper, 8.0);
        field(helper, 0, 0, 63, 63);
        List<ImpalaEntity> breeding = herd(helper, 8, 8, true, 2);
        BlockPos home = breeding.get(0).home();
        ImpalaEntity son = impala(helper, 10.5, 10.5, Sex.MALE, true, new BlockPos(8, FEET, 8));
        ImpalaEntity daughter = impala(helper, 6.5, 10.5, Sex.FEMALE, true, new BlockPos(8, FEET, 8));
        var n = son.life().numbers();
        son.life().setAge(n.youngTicks() + 10);
        daughter.life().setAge(n.youngTicks() + 10);
        son.grew();
        daughter.grew();
        List<ImpalaEntity> fullBachelors = new ArrayList<>();
        for (int k = 0; k < ImpalaEntity.BACHELOR_MOST; k++) {
            fullBachelors.add(impala(helper, 26.5 + (k % 3) * 2.5, 8.5 + (k / 3) * 2.5, Sex.MALE, false, new BlockPos(28, FEET, 9)));
        }
        List<ImpalaEntity> bachelors = List.of(impala(helper, 50.5, 50.5, Sex.MALE, false, new BlockPos(50, FEET, 50)),
                impala(helper, 53.5, 50.5, Sex.MALE, false, new BlockPos(50, FEET, 50)));
        for (ImpalaEntity i : TestIsolation.insectsOf(helper, ImpalaEntity.class)) {
            i.led = i != son && i != daughter;               // the others stand where they are (son and daughter look on their own)
        }
        float small = son.horns();
        helper.assertTrue(Math.abs(small - ImpalaEntity.TEEN_HORNS) < 0.02, "a ram just turned teen should have small horns, " + small);
        helper.succeedWhen(() -> {
            helper.assertTrue(son.home().equals(bachelors.get(0).home()), "the young ram did not take the bachelors' home: " + son.about());
            helper.assertTrue(daughter.home().equals(home), "the young ewe left her herd: " + daughter.about());
            son.life().setAge(n.youngTicks() + n.teenTicks() / 2);
            son.grew();
            float mid = son.horns();
            son.life().setAge(n.grownAge());
            son.grew();
            float full = son.horns();
            helper.assertTrue(mid > small + 0.15 && mid < 0.95 && full > 0.99, "his horns should grow, " + small + " then " + mid + " then " + full);
        });
    }

    // --- the rams (step 3: the herd ram herding and seeing off, sons, a herd with no ram, the bachelors' visit and play) --

    /** A grown ram of this size (its own size, a share of the usual) and age past grown (ticks). */
    private static ImpalaEntity ram(GameTestHelper helper, double x, double z, float size, int older, BlockPos home) {
        ImpalaEntity r = impala(helper, x, z, Sex.MALE, false, home);
        r.life().setOwnSize(size);
        r.life().setAge(r.life().numbers().grownAge() + older);
        r.grew();
        r.fitHealth();
        r.setHealth(r.getMaxHealth());
        r.refreshDimensions();
        return r;
    }

    /** Ids in order: the lead ewe is the first grown ewe by id. */
    private static java.util.UUID id(int n) {
        return new java.util.UUID(0L, n);
    }

    /**
     * A ewe grazing 20 blocks out from her lead ewe is herded back by the herd ram: he goes round to her far side, prods her
     * rump with his horns at the clip's hit (no hurt) and she trots back to her spot round the lead ewe.
     */
    @GameTest(template = "arena", timeoutTicks = 1400, skyAccess = true, batch = "impala_a_herd_ram_herds_a_straying_ewe_back")
    public static void aHerdRamHerdsAStrayingEweBack(GameTestHelper helper) {
        TestClock.still(helper, 8.0);
        field(helper, 0, 0, 63, 63);
        tallGrass(helper, 26, 4, 38, 16);
        BlockPos home = new BlockPos(10, FEET, 10);
        ImpalaEntity lead = impala(helper, 10.5, 10.5, Sex.FEMALE, false, home, id(1));
        ImpalaEntity mate = impala(helper, 12.5, 12.5, Sex.FEMALE, false, home, id(2));
        ImpalaEntity stray = impala(helper, 31.5, 10.5, Sex.FEMALE, false, home, id(3));
        ImpalaEntity herdRam = ram(helper, 24.5, 12.5, 1.0F, 2000, home);
        lead.led = true;
        mate.led = true;
        float health = stray.getHealth();
        boolean[] prodded = {false};
        helper.onEachTick(() -> {
            if (stray.herdedNow()) {
                prodded[0] = true;
            }
        });
        helper.succeedWhen(() -> {
            helper.assertTrue("herd_ram".equals(herdRam.ramRole()), "he should be the herd's ram, " + herdRam.ramRole());
            helper.assertTrue(prodded[0], "the ram never prodded the stray: " + herdRam.about() + " / " + stray.about());
            helper.assertTrue(flat(stray, lead) < 8.0, "the stray is not back by the lead ewe yet, " + String.format("%.1f", flat(stray, lead)));
            helper.assertTrue(stray.getHealth() >= health, "a prod should never hurt her");
        });
    }

    /** A smaller grown ram of another herd 14 blocks off: the herd ram walks at him, and he trots off without a spar, then keeps away. */
    @GameTest(template = "arena", timeoutTicks = 1200, skyAccess = true, batch = "impala_a_smaller_rival_trots_off_from_the_herd_")
    public static void aSmallerRivalTrotsOffFromTheHerdRam(GameTestHelper helper) {
        TestClock.still(helper, 8.0);
        field(helper, 0, 0, 63, 63);
        BlockPos home = new BlockPos(4, FEET, 10);
        ImpalaEntity e1 = impala(helper, 3.5, 28.5, Sex.FEMALE, false, home, id(1));
        ImpalaEntity e2 = impala(helper, 3.5, 32.5, Sex.FEMALE, false, home, id(2));
        e1.led = true;
        e2.led = true;
        ImpalaEntity herdRam = ram(helper, 12.5, 30.5, 1.0F, 2000, home);
        ImpalaEntity rival = ram(helper, 26.5, 30.5, 0.9F, 2000, new BlockPos(58, FEET, 50));
        Vec3 from = rival.position();
        boolean[] seen = {false}, sparred = {false};
        helper.onEachTick(() -> {
            seen[0] |= rival.seenOffForTests() == herdRam;
            sparred[0] |= rival.sparForTests() != null;
        });
        helper.succeedWhen(() -> {
            helper.assertFalse(sparred[0], "a smaller rival should give way without a spar");
            helper.assertTrue(seen[0], "the herd ram never went at the rival: " + herdRam.about());
            helper.assertTrue(rival.keptAwayToday() && rival.seenOffForTests() == null,
                    "the rival is not done giving way: " + rival.about());
            helper.assertTrue(rival.position().distanceTo(from) > 14.0, "the rival should have trotted well off, "
                    + String.format("%.1f", rival.position().distanceTo(from)));
        });
    }

    /**
     * A rival bigger than him (about a tenth) stands up to the herd ram: they spar the longest fight (three
     * pushes), the herd ram wins, the rival gallops off, and neither is hurt.
     */
    @GameTest(template = "arena", timeoutTicks = 1600, skyAccess = true, batch = "impala_a_bigger_rival_stands_spars_and_loses")
    public static void aBiggerRivalStandsSparsAndLoses(GameTestHelper helper) {
        TestClock.still(helper, 8.0);
        field(helper, 0, 0, 63, 63);
        BlockPos home = new BlockPos(4, FEET, 10);
        ImpalaEntity e1 = impala(helper, 3.5, 28.5, Sex.FEMALE, false, home, id(1));
        ImpalaEntity e2 = impala(helper, 3.5, 32.5, Sex.FEMALE, false, home, id(2));
        e1.led = true;
        e2.led = true;
        ImpalaEntity herdRam = ram(helper, 14.5, 30.5, 0.96F, 2000, home);
        ImpalaEntity rival = ram(helper, 28.5, 30.5, 1.05F, 2000, new BlockPos(58, FEET, 50));
        float hr = herdRam.getHealth(), rr = rival.getHealth();
        String[] spar = {null};
        boolean[] galloped = {false};
        helper.onEachTick(() -> {
            if (rival.sparForTests() != null) {
                spar[0] = rival.sparForTests();
            }
            if (spar[0] != null && rival.sparForTests() == null && rival.seenOffForTests() != null) {
                galloped[0] = true;
            }
        });
        helper.succeedWhen(() -> {
            helper.assertTrue("impala_spar_lose_3".equals(spar[0]), "they should spar the three-push fight, got " + spar[0]
                    + ": " + herdRam.about() + " / " + rival.about());
            helper.assertTrue(galloped[0] && rival.keptAwayToday(), "the rival should have gone after the spar: " + rival.about());
            helper.assertTrue(flat(rival, herdRam) > 16.0, "the rival should be well off, " + String.format("%.1f", flat(rival, herdRam)));
            helper.assertTrue(herdRam.getHealth() >= hr && rival.getHealth() >= rr, "nobody is hurt in a spar");
        });
    }

    /** A grown son of the herd (smaller than its ram, the biggest) is seen off by its ram like any rival and sets up alone, his home 64 to 96 blocks away. */
    @GameTest(template = "arena", timeoutTicks = 1200, skyAccess = true, batch = "impala_a_grown_son_is_seen_off_and_sets_up_alon")
    public static void aGrownSonIsSeenOffAndSetsUpAlone(GameTestHelper helper) {
        TestClock.still(helper, 8.0);
        field(helper, 0, 0, 63, 63);
        BlockPos home = new BlockPos(8, FEET, 30);
        ImpalaEntity e1 = impala(helper, 7.5, 28.5, Sex.FEMALE, false, home, id(1));
        ImpalaEntity e2 = impala(helper, 7.5, 32.5, Sex.FEMALE, false, home, id(2));
        e1.led = true;
        e2.led = true;
        ImpalaEntity herdRam = ram(helper, 10.5, 30.5, 1.0F, 0, home);
        ImpalaEntity son = ram(helper, 20.5, 30.5, 0.95F, 0, home);
        BlockPos was = son.home();
        helper.succeedWhen(() -> {
            helper.assertTrue("herd_ram".equals(herdRam.ramRole()), "the older ram should hold the herd, " + herdRam.ramRole());
            helper.assertTrue(!son.home().equals(was), "the son was not seen off: " + son.about());
            double far = Math.sqrt(son.home().distSqr(was));
            helper.assertTrue(far >= 60.0 && far <= 100.0, "his new home should lie 64 to 96 blocks off, " + Math.round(far));
            helper.assertTrue("bachelor".equals(son.ramRole()), "alone, he is a bachelor, " + son.ramRole());
        });
    }

    /** A breeding herd with no grown ram: the biggest ram of the nearest bachelor herd takes it (makes its home his). */
    @GameTest(template = "arena", timeoutTicks = 600, skyAccess = true, batch = "impala_an_empty_herd_takes_a_bachelor_ram")
    public static void anEmptyHerdTakesABachelorRam(GameTestHelper helper) {
        TestClock.still(helper, 8.0);
        field(helper, 0, 0, 63, 63);
        BlockPos home = new BlockPos(4, FEET, 4);
        for (int k = 0; k < 3; k++) {
            impala(helper, 3.5 + k * 2.0, 4.5, Sex.FEMALE, false, home, id(k + 1)).led = k > 0;   // (the lead ewe calls)
        }
        BlockPos theirs = new BlockPos(56, FEET, 56);
        ImpalaEntity small = ram(helper, 54.5, 56.5, 0.95F, 0, theirs);
        ImpalaEntity big = ram(helper, 57.5, 56.5, 1.05F, 0, theirs);
        small.led = true;
        helper.succeedWhen(() -> {
            helper.assertTrue(helper.absolutePos(home).equals(big.home()), "the biggest bachelor should take the herd: " + big.about());
            helper.assertTrue(small.home().equals(helper.absolutePos(theirs)), "only one ram takes it: " + small.about());
            helper.assertTrue("herd_ram".equals(big.ramRole()), "he is its ram now, " + big.ramRole());
        });
    }

    /**
     * From 15:00 a bachelor herd travels toward the nearest breeding herd within 200 blocks, its leader stopping some 14
     * blocks short of the nearest ewe (just within the herd ram's reach), its mate with it.
     */
    @GameTest(template = "arena", timeoutTicks = 2000, skyAccess = true, batch = "impala_bachelors_visit_the_nearest_breeding_her")
    public static void bachelorsVisitTheNearestBreedingHerdInTheAfternoon(GameTestHelper helper) {
        TestClock.still(helper, 15.5);
        field(helper, 0, 0, 63, 63);
        BlockPos home = new BlockPos(6, FEET, 6);
        ImpalaEntity ewe = impala(helper, 6.5, 6.5, Sex.FEMALE, false, home, id(1));
        ewe.led = true;
        ram(helper, 8.5, 6.5, 1.0F, 2000, home).led = true;   // (stands still: he would see the visitors off)
        BlockPos theirs = new BlockPos(58, FEET, 58);
        ImpalaEntity b1 = ram(helper, 57.5, 58.5, 1.0F, 0, theirs);
        ImpalaEntity b2 = ram(helper, 59.5, 57.5, 1.0F, 0, theirs);
        double start = flat(b1, ewe);
        helper.succeedWhen(() -> {
            ImpalaEntity lead = b1.leader();
            double d = flat(lead, ewe);
            helper.assertTrue(d < 24.0, "the bachelors' leader should come within 24 of the ewe (from " + Math.round(start) + "), "
                    + String.format("%.1f", d) + ": " + lead.about());
            helper.assertTrue(d > 10.0, "it stops short of her, " + String.format("%.1f", d));
            helper.assertTrue(flat(b1, b2) < 12.0, "the two keep together, " + String.format("%.1f", flat(b1, b2)));
        });
    }

    /** Two bachelors grazing near each other after the midday rest spar in play (two pushes, neither goes), once that afternoon. */
    @GameTest(template = "arena", timeoutTicks = 1600, skyAccess = true, batch = "impala_two_bachelors_spar_in_play_after_the_mid")
    public static void twoBachelorsSparInPlayAfterTheMiddayRest(GameTestHelper helper) {
        TestClock.still(helper, 15.5);
        field(helper, 0, 0, 63, 63);
        BlockPos home = new BlockPos(30, FEET, 30);
        ImpalaEntity b1 = ram(helper, 29.5, 30.5, 1.0F, 0, home);
        ImpalaEntity b2 = ram(helper, 31.5, 30.5, 1.02F, 0, home);
        int[] spars = {0};
        String[] name = {null};
        boolean[] was = {false};
        int[] endedAt = {-1};
        helper.onEachTick(() -> {
            boolean on = b1.sparForTests() != null;
            if (on && !was[0]) {
                spars[0]++;
                name[0] = b1.sparForTests();
            }
            if (!on && was[0]) {
                endedAt[0] = b1.tickCount;
            }
            was[0] = on;
        });
        helper.succeedWhen(() -> {
            helper.assertTrue("impala_spar_2".equals(name[0]), "the two grown bachelors should spar in play, got " + name[0]
                    + ": " + b1.about() + " / " + b2.about());
            helper.assertTrue(endedAt[0] >= 0 && b1.tickCount - endedAt[0] > 400, "watching on after the spar");
            helper.assertTrue(spars[0] == 1, "only once that afternoon, " + spars[0]);
            helper.assertTrue(b1.sparredToday() && b2.sparredToday(), "both sparred today");
            helper.assertTrue(b1.seenOffForTests() == null && b2.seenOffForTests() == null && !b1.keptAwayToday(),
                    "a play spar sends nobody off");
        });
    }

    static final int RAM_SOAK_DAYS = 2;

    /**
     * The rams over {@link #RAM_SOAK_DAYS} game days (run only when named: {@code ANTCOLONIES_TESTS==stressImpalaRams};
     * step 3, part D): a breeding herd (a ram, 6 ewes, 2 fawns) and a bachelor herd of 4, their homes 150 blocks apart on
     * one long walled grass field (its chunks held loaded), on a moving clock from 6:00 over the whole field. Each day's herdings, see-offs, fights and
     * play spars, the bachelors' nearest approach to a ewe in the afternoon and the impala's cost a tick are logged
     * ("[impala rams soak]"). It fails if an impala dies, the breeding herd loses its ram, the bachelors never come within
     * 30 blocks of a ewe, or the impala cost 2 ms a tick or more on average.
     */
    @GameTest(template = "arena", timeoutTicks = RAM_SOAK_DAYS * 24000 + 2000, skyAccess = true, batch = "impala_rams_soak")
    public static void stressImpalaRams(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos o = helper.absolutePos(BlockPos.ZERO);
        final int x0 = -30, x1 = 200, z0 = -16, z1 = 60;
        // (a test's own clock covers only its arena: this one covers the whole field, 2026-12-06's first run froze the
        // bachelors at 7:00)
        TestClock.movingOver(helper, new net.minecraft.world.phys.AABB(o.getX() + x0, o.getY() - 8, o.getZ() + z0, o.getX() + x1 + 1,
                o.getY() + 24, o.getZ() + z1 + 1), 0L);
        java.util.Set<Long> forced = new java.util.HashSet<>();
        for (int x = x0; x <= x1 + 15; x += 16) {
            for (int z = z0; z <= z1 + 15; z += 16) {
                int cx = (o.getX() + x) >> 4, cz = (o.getZ() + z) >> 4;
                if (forced.add(net.minecraft.world.level.ChunkPos.asLong(cx, cz))) {
                    level.setChunkForced(cx, cz, true);
                }
            }
        }
        field(helper, x0, z0, x1, z1);
        for (int z = z0 + 1; z < z1; z += 4) {
            for (int x = x0 + 1; x < x1; x += 5) {
                tallGrass(helper, x, z, x + 1, z + 1);
            }
        }
        for (int x = x0; x <= x1; x++) {
            for (int z = z0; z <= z1; z++) {
                if (x == x0 || x == x1 || z == z0 || z == z1) {   // a wall two high round it (nothing walks off the edge)
                    level.setBlock(helper.absolutePos(new BlockPos(x, FEET, z)), Blocks.STONE.defaultBlockState(), 2);
                    level.setBlock(helper.absolutePos(new BlockPos(x, FEET + 1, z)), Blocks.STONE.defaultBlockState(), 2);
                }
            }
        }
        List<ImpalaEntity> breeding = family(helper, 10, 22, true, 6, 2);
        ImpalaEntity herdRam = breeding.get(0);
        List<ImpalaEntity> bachelors = new ArrayList<>();
        for (int k = 0; k < 4; k++) {
            bachelors.add(impala(helper, 158.5 + (k % 2) * 2.5, 21.5 + (k / 2) * 2.5, Sex.MALE, false, new BlockPos(160, FEET, 22)));
        }
        List<ImpalaEntity> all = new ArrayList<>(breeding);
        all.addAll(bachelors);
        all.forEach(ImpalaEntity::drankTodayForTests);
        java.util.Set<net.minecraft.world.entity.Entity> ours = new java.util.HashSet<>(all);
        long[] began = {0L}, spent = {0L};
        java.util.function.Consumer<net.neoforged.neoforge.event.tick.EntityTickEvent.Pre> pre = e -> {
            if (ours.contains(e.getEntity())) {
                began[0] = System.nanoTime();
            }
        };
        java.util.function.Consumer<net.neoforged.neoforge.event.tick.EntityTickEvent.Post> post = e -> {
            if (began[0] != 0L && ours.contains(e.getEntity())) {
                spent[0] += System.nanoTime() - began[0];
                began[0] = 0L;
            }
        };
        var bus = net.neoforged.neoforge.common.NeoForge.EVENT_BUS;
        bus.addListener(net.neoforged.bus.api.EventPriority.HIGHEST, false, net.neoforged.neoforge.event.tick.EntityTickEvent.Pre.class, pre);
        bus.addListener(net.neoforged.bus.api.EventPriority.LOWEST, false, net.neoforged.neoforge.event.tick.EntityTickEvent.Post.class, post);
        java.util.Map<ImpalaEntity, String> sparWas = new java.util.HashMap<>();
        java.util.Map<ImpalaEntity, Boolean> offWas = new java.util.HashMap<>(), herdedWas = new java.util.HashMap<>();
        int[] herdings = {0}, seenOff = {0}, fights = {0}, plays = {0}, cut = {0};
        double[] nearest = {Double.MAX_VALUE}, everNearest = {Double.MAX_VALUE};
        long t0 = helper.getTick();
        helper.onEachTick(() -> {
            long t = helper.getTick() - t0;
            for (ImpalaEntity i : all) {
                if (!i.isAlive()) {
                    continue;
                }
                String s = i.sparForTests();
                String was = sparWas.put(i, s);
                if (s != null && was == null && i == sparLeader(i, s)) {
                    if (s.contains("lose")) {
                        fights[0]++;
                    } else {
                        plays[0]++;
                    }
                }
                boolean off = i.seenOffForTests() != null;
                if (off && !Boolean.TRUE.equals(offWas.put(i, off))) {
                    seenOff[0]++;
                } else if (!off) {
                    offWas.put(i, false);
                }
                boolean h = i.herdedNow();
                if (h && !Boolean.TRUE.equals(herdedWas.put(i, h))) {
                    herdings[0]++;
                } else if (!h) {
                    herdedWas.put(i, false);
                }
            }
            long day = t % 24000L;
            if (day >= 9000L && day < 12500L && t % 20 == 0) {
                ImpalaEntity lead = bachelors.get(0).leader();
                double now = Double.MAX_VALUE;
                for (ImpalaEntity e : breeding) {
                    if (e.isAlive() && !e.fawn() && !e.life().isMale()) {
                        now = Math.min(now, flat(lead, e));
                    }
                }
                nearest[0] = Math.min(nearest[0], now);
                if (day % 500 == 0) {
                    SavannaMod.LOGGER.info("[impala rams soak] {}:{} the bachelors' leader {} blocks from the nearest ewe: {}", 6 + day / 1000,
                            day % 1000 == 0 ? "00" : "30", String.format("%.1f", now), lead.about());
                }
            }
            if (day == 6000L) {
                ImpalaEntity lead = bachelors.get(0).leader();
                SavannaMod.LOGGER.info("[impala rams soak] 12:00 the bachelors' leader {} blocks from its home", String.format("%.1f",
                        HomeGroupView.flat(lead)));
            }
            if (t > 0 && t % 24000 == 0) {
                everNearest[0] = Math.min(everNearest[0], nearest[0]);
                SavannaMod.LOGGER.info("[impala rams soak] day {}: {} herdings, {} seen off, {} fights, {} play spars; the bachelors came within {} of a ewe; the herd's ram {} ({}); {} ms a tick for {} impala",
                        t / 24000, herdings[0], seenOff[0], fights[0], plays[0], nearest[0] == Double.MAX_VALUE ? "-" : String.format("%.1f", nearest[0]),
                        herdRam.getId(), herdRam.ramRole(), String.format("%.3f", spent[0] / 1.0e6 / t), all.size());
                herdings[0] = seenOff[0] = fights[0] = plays[0] = 0;
                nearest[0] = Double.MAX_VALUE;
            }
        });
        helper.runAfterDelay(RAM_SOAK_DAYS * 24000L + 10, () -> {
            bus.unregister(pre);
            bus.unregister(post);
            double ms = spent[0] / 1.0e6 / (RAM_SOAK_DAYS * 24000.0);
            long dead = all.stream().filter(i -> !i.isAlive()).count();
            all.forEach(net.minecraft.world.entity.Entity::discard);
            forced.forEach(c -> level.setChunkForced(net.minecraft.world.level.ChunkPos.getX(c), net.minecraft.world.level.ChunkPos.getZ(c), false));
            helper.assertTrue(dead == 0, dead + " impala died in the soak");
            helper.assertTrue("herd_ram".equals(herdRam.ramRole()), "the breeding herd lost its ram: " + herdRam.ramRole());
            helper.assertTrue(everNearest[0] < 30.0, "the bachelors never came within 30 blocks of a ewe: " + everNearest[0]);
            helper.assertTrue(ms < 2.0, "the impala cost " + String.format("%.3f", ms) + " ms a tick");
            helper.succeed();
        });
    }

    /** Flat distance from its home (blocks). */
    private static final class HomeGroupView {
        static double flat(ImpalaEntity i) {
            BlockPos h = i.home();
            return h == null ? 0.0 : Math.hypot(i.getX() - (h.getX() + 0.5), i.getZ() - (h.getZ() + 0.5));
        }
    }

    /** A spar's first ram (counted once a spar): the one with the lower id of the two sparring under that name now. */
    private static ImpalaEntity sparLeader(ImpalaEntity i, String spar) {
        ImpalaEntity best = i;
        for (ImpalaEntity o : i.level().getEntitiesOfClass(ImpalaEntity.class, i.getBoundingBox().inflate(12.0), o -> spar.equals(o.sparForTests()))) {
            if (o.getId() < best.getId()) {
                best = o;
            }
        }
        return best;
    }

    // --- up and down a block (step 2, part C: the walking moves and, at a trot, the running ones) ------------------------

    /** A grown ram at the step lane's start, facing up it, led (only where it is sent moves it). */
    private static ImpalaEntity onStepLane(GameTestHelper helper) {
        Vec3 s = StepScene.start();
        ImpalaEntity ram = impala(helper, s.x, s.z, Sex.MALE, false, BlockPos.containing(s.x, FEET, s.z));
        ram.led = true;
        return StepScene.face(ram);
    }

    /** A ram walking up a one-block step and back down plays Neon's walking moves both ways, never cut, never in a block. */
    @GameTest(template = "arena", timeoutTicks = 1600, skyAccess = true)
    public static void anImpalaWalksUpAndDownABlockOnItsMoves(GameTestHelper helper) {
        TestClock.still(helper, 7.0);
        StepScene.lane(helper, 0, 0);
        ImpalaEntity ram = onStepLane(helper);
        StepScene.upAndDown(helper, ram, ram.rider(), ram.speedForTests(ImpalaEntity.WALK_PACE), MoveRider.Edge.UP, MoveRider.Edge.DOWN,
                "the walking ram", StepScene.UP_TO, StepScene.DOWN_TO);
    }

    /** A ram trotting up a one-block step and back down plays the running moves both ways (not the walking ones), never cut. */
    @GameTest(template = "arena", timeoutTicks = 1600, skyAccess = true)
    public static void anImpalaTrotsUpAndDownABlockOnItsRunningMoves(GameTestHelper helper) {
        TestClock.still(helper, 7.0);
        StepScene.lane(helper, 0, 0);
        ImpalaEntity ram = onStepLane(helper);
        StepScene.upAndDown(helper, ram, ram.rider(), ram.speedForTests(ImpalaEntity.TROT_PACE), MoveRider.Edge.RUN_UP, MoveRider.Edge.RUN_DOWN,
                "the trotting ram", StepScene.UP_TO, StepScene.DOWN_TO);
    }

    // --- the check (step 2, part D) -----------------------------------------------------------------------------------

    /** A herd at home x, z (relative): a ram (or none), the ewes round him, and fawns each its own ewe's (by her place). */
    private static List<ImpalaEntity> family(GameTestHelper helper, int x, int z, boolean ram, int ewes, int fawns) {
        List<ImpalaEntity> all = herd(helper, x, z, ram, ewes);
        int first = ram ? 1 : 0;
        for (int k = 0; k < fawns; k++) {
            ImpalaEntity mother = all.get(first + k);
            ImpalaEntity f = impala(helper, mother.getX() - helper.absolutePos(BlockPos.ZERO).getX() + 1.0,
                    mother.getZ() - helper.absolutePos(BlockPos.ZERO).getZ(), k % 2 == 0 ? Sex.MALE : Sex.FEMALE, true, new BlockPos(x, FEET, z));
            mother.adopt(f);
            all.add(f);
        }
        return all;
    }

    /**
     * What herds cost the server (run only when named: {@code ANTCOLONIES_TESTS==stressImpalaHerds}): two breeding herds of
     * 11 (a ram, 7 ewes, 3 fawns) and a bachelor herd of 5 on a 64-block field with tall grass (more than a player meets
     * at once: the plan's about 6 herds in 12 chunks of simulation, spread over 400 blocks), each impala's own tick timed
     * (NeoForge's tick events round it: its goals, legs, body, life and herd lookups), 600 ticks each grazing at 9:00,
     * resting at 12:30 and on watch at 22:00, after 100 to settle. Logged; it fails only past 5 ms a tick in all.
     */
    @GameTest(template = "arena", timeoutTicks = 2400, skyAccess = true)
    public static void stressImpalaHerds(GameTestHelper helper) {
        TestClock clock = TestClock.still(helper, 9.0);
        field(helper, 0, 0, 63, 63);
        tallGrass(helper, 0, 0, 63, 63);
        java.util.Set<net.minecraft.world.entity.Entity> ours = new java.util.HashSet<>();
        ours.addAll(family(helper, 14, 14, true, 7, 3));
        ours.addAll(family(helper, 48, 48, true, 7, 3));
        for (int k = 0; k < 5; k++) {
            ours.add(impala(helper, 48.5 + k * 2.2, 14.5, Sex.MALE, false, new BlockPos(50, FEET, 14)));
        }
        for (net.minecraft.world.entity.Entity e : ours) {
            ((ImpalaEntity) e).drankTodayForTests();
        }
        long[] began = {0L}, spent = new long[3];
        int[] phase = {-1};
        java.util.function.Consumer<net.neoforged.neoforge.event.tick.EntityTickEvent.Pre> pre = e -> {
            if (ours.contains(e.getEntity())) {
                began[0] = System.nanoTime();
            }
        };
        java.util.function.Consumer<net.neoforged.neoforge.event.tick.EntityTickEvent.Post> post = e -> {
            if (began[0] != 0L && ours.contains(e.getEntity())) {
                if (phase[0] >= 0) {
                    spent[phase[0]] += System.nanoTime() - began[0];
                }
                began[0] = 0L;
            }
        };
        var bus = net.neoforged.neoforge.common.NeoForge.EVENT_BUS;
        bus.addListener(net.neoforged.bus.api.EventPriority.HIGHEST, false, net.neoforged.neoforge.event.tick.EntityTickEvent.Pre.class, pre);
        bus.addListener(net.neoforged.bus.api.EventPriority.LOWEST, false, net.neoforged.neoforge.event.tick.EntityTickEvent.Post.class, post);
        int[] tick = {0};
        final int settle = 100, measure = 600;
        double[] hours = {9.0, 12.5, 22.0};
        helper.onEachTick(() -> {
            int t = ++tick[0];
            int round = (t - 1) / (settle + measure), in = (t - 1) % (settle + measure);
            phase[0] = round < 3 && in >= settle ? round : -1;
            if (round < 3 && in == 0 && round > 0) {
                clock.skipTo(hours[round]);
            }
            if (round == 3) {
                bus.unregister(pre);
                bus.unregister(post);
                int n = ours.size();
                double[] ms = new double[3];
                for (int k = 0; k < 3; k++) {
                    ms[k] = spent[k] / 1.0e6 / measure;
                }
                long alive = ours.stream().filter(net.minecraft.world.entity.Entity::isAlive).count();
                SavannaMod.LOGGER.info("[impala cost] {} impala ({} alive at the end) cost {} ms a tick grazing (9:00), {} resting (12:30), {} at night (22:00); {}, {}, {} ms each",
                        n, alive, String.format("%.3f", ms[0]), String.format("%.3f", ms[1]), String.format("%.3f", ms[2]),
                        String.format("%.4f", ms[0] / n), String.format("%.4f", ms[1] / n), String.format("%.4f", ms[2] / n));
                helper.assertTrue(ms[0] < 5.0 && ms[1] < 5.0 && ms[2] < 5.0, n + " impala should cost well under 5 ms a tick: " + java.util.Arrays.toString(ms));
                ours.forEach(net.minecraft.world.entity.Entity::discard);
                helper.succeed();
            }
        });
    }

    /** Game days the river herd lives beside its crocodile (6: the first breedings and births; 20 took over an hour, the user: "way too long"). */
    static final int SOAK_DAYS = 6;

    /**
     * A river herd beside a crocodile (run only when named: {@code ANTCOLONIES_TESTS==stressImpalaRiverHerd}; the plan's
     * "Losses"): a river 7 wide and 4 deep along the field's west side with a grown crocodile in it, and a herd (a ram,
     * 6 ewes, 2 fawns) at home 17 blocks from its bank, drinking at it every day, on a moving clock for {@link #SOAK_DAYS}
     * game days. Each day's herd (grown, teens, fawns, hidden), its births and deaths (only this herd's: other tests'
     * impala and a copy loaded again are not births, an impala unloaded is no death), and how long it was split over
     * {@link com.antcolonies.animal.RoomToBreed#REACH} blocks are logged ("[impala soak]"). It fails if the herd is nearly
     * gone (under 5), no fawn was born, or it grew past its limit of 11 (BUGS 602); the rest is read from the log.
     */
    @GameTest(template = "arena", timeoutTicks = SOAK_DAYS * 24000 + 2000, skyAccess = true)
    public static void stressImpalaRiverHerd(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        TestClock.moving(helper, 6.0);
        field(helper, 0, 0, 63, 63);
        for (int z = 0; z <= 63; z += 4) {
            for (int x = 10; x <= 63; x += 6) {
                tallGrass(helper, x, z, x + 1, z + 1);
            }
        }
        for (int x = -1; x <= 7; x++) {
            for (int z = -1; z <= 64; z++) {
                boolean wall = x < 0 || x > 6 || z < 0 || z > 63;
                for (int y = -3; y <= GROUND; y++) {
                    boolean river = !wall && y > -3;
                    if (x == 7 && y >= 0) {
                        continue;                                   // (the field's own bank)
                    }
                    level.setBlock(helper.absolutePos(new BlockPos(x, y, z)), (river ? Blocks.WATER : Blocks.STONE).defaultBlockState(), 2);
                }
            }
        }
        var croc = helper.spawn(SavannaEntities.CROCODILE.get(), new BlockPos(3, -1, 32));
        croc.life().setUp(false, croc.getRandom());
        croc.setPersistenceRequired();
        List<ImpalaEntity> start = family(helper, 24, 32, true, 6, 2);
        java.util.Map<java.util.UUID, ImpalaEntity> known = new java.util.HashMap<>();
        start.forEach(i -> known.put(i.getUUID(), i));
        net.minecraft.world.phys.AABB area = new net.minecraft.world.phys.AABB(helper.absolutePos(BlockPos.ZERO)).inflate(96.0, 24.0, 96.0)
                .move(32.0, 0.0, 32.0);
        BlockPos home = start.get(0).home();
        int[] born = {0}, died = {0}, bornToday = {0}, diedToday = {0}, splitToday = {0};
        double[] farthestToday = {0.0};
        long t0 = helper.getTick();
        helper.onEachTick(() -> {
            long t = helper.getTick() - t0;
            if (t % 100 == 0) {
                for (ImpalaEntity i : level.getEntitiesOfClass(ImpalaEntity.class, area, ImpalaEntity::isAlive)) {
                    if (!home.equals(i.home())) {
                        continue;                       // another test's impala, not this herd
                    }
                    if (known.put(i.getUUID(), i) == null) {
                        born[0]++;
                        bornToday[0]++;
                    }                                   // (one known already: its copy loaded again, the same impala)
                }
                ImpalaEntity lead = null;
                for (ImpalaEntity i : known.values()) {
                    if (i.isAlive()) {
                        lead = i.leader();
                        break;
                    }
                }
                double farthest = 0.0;
                for (ImpalaEntity i : known.values()) {
                    if (lead != null && i.isAlive() && i.grownUp()) {
                        farthest = Math.max(farthest, i.distanceTo(lead));
                    }
                }
                farthestToday[0] = Math.max(farthestToday[0], farthest);
                splitToday[0] += farthest > com.antcolonies.animal.RoomToBreed.REACH ? 1 : 0;
                for (var it = known.values().iterator(); it.hasNext();) {
                    ImpalaEntity i = it.next();
                    if (!i.isAlive() && (i.getRemovalReason() == null || i.getRemovalReason().shouldDestroy())) {   // (not unloaded)
                        died[0]++;
                        diedToday[0]++;
                        SavannaMod.LOGGER.info("[impala soak] day {}: a {} died at {} ({})", t / 24000 + 1, i.look(), i.blockPosition(),
                                i.getLastDamageSource() == null ? "?" : i.getLastDamageSource().getMsgId());
                        it.remove();
                    }
                }
            }
            if (t > 0 && t % 24000 == 0) {
                int grown = 0, teens = 0, fawns = 0, hidden = 0;
                for (ImpalaEntity i : known.values()) {
                    if (!i.isAlive()) {
                        continue;                       // unloaded just now
                    }
                    if (i.fawn()) {
                        fawns++;
                        hidden += i.hidden() ? 1 : 0;
                    } else if (i.grownUp()) {
                        grown++;
                    } else {
                        teens++;
                    }
                }
                SavannaMod.LOGGER.info("[impala soak] day {}: {} impala ({} grown, {} teens, {} fawns, {} hidden), born {} died {} today; the crocodile {};"
                        + " the herd at most {} blocks from its leader, split over {} for {} s", t / 24000, known.size(), grown, teens, fawns, hidden,
                        bornToday[0], diedToday[0], croc.isAlive() ? "alive" : "gone", Math.round(farthestToday[0]), (int) com.antcolonies.animal.RoomToBreed.REACH,
                        splitToday[0] * 5);
                bornToday[0] = 0;
                diedToday[0] = 0;
                splitToday[0] = 0;
                farthestToday[0] = 0.0;
            }
            if (t >= SOAK_DAYS * 24000L) {
                SavannaMod.LOGGER.info("[impala soak] after {} days: {} impala (started with {}), {} born, {} died", SOAK_DAYS, known.size(),
                        start.size(), born[0], died[0]);
                helper.assertTrue(known.size() >= 5, "the river herd is nearly gone: " + known.size() + " left, " + died[0] + " died");
                helper.assertTrue(born[0] > 0, "no fawn was born in " + SOAK_DAYS + " days");
                helper.assertTrue(known.size() <= 11, "the river herd grew past its limit of 11 to " + known.size() + " (BUGS 602)");
                known.values().forEach(net.minecraft.world.entity.Entity::discard);
                croc.discard();
                helper.succeed();
            }
        });
    }
}
