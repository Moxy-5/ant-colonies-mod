package com.antcolonies.savanna.gametest;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;

import com.antcolonies.animal.Sex;
import com.antcolonies.coat.MudCoat;
import com.antcolonies.gametest.TestClock;
import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.animal.WarthogEntity;
import com.antcolonies.savanna.block.SavannaMudBlock;
import com.antcolonies.savanna.registry.SavannaBlocks;
import com.antcolonies.savanna.registry.SavannaEntities;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoublePlantBlock;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The warthog (2026-12-03, {@code docs/plans/warthog-game.md}, step 1): its looks and sizes by age and sex, grazing on its
 * knees at a walk's pace (a bite every 5 s, the grass cropped), piglets keeping to their mother, the family's flight tail
 * up from a player (noticed, watched, then run from), the midday wallow in wet mud and its coat, the day's drink, and the
 * tusks turned on a player who hits it. No hunting of it yet (the user, 2026-12-03). Each test lays its own flat grass
 * field (stone at relative y 0, grass at y 1; a warthog stands at y 2) with sky access, and keeps its own still clock.
 */
@GameTestHolder(SavannaMod.MODID)
@PrefixGameTestTemplate(false)
public class WarthogTests {
    /** The ground's top block (relative y), and where a warthog's feet stand. */
    static final int GROUND = 1, FEET = 2;

    /** A flat field from x0, z0 to x1, z1 (relative): stone under grass, open air over it. */
    static void field(GameTestHelper helper, int x0, int z0, int x1, int z1) {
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

    private static int tallGrassLeft(GameTestHelper helper, int x0, int z0, int x1, int z1) {
        int n = 0;
        for (int x = x0; x <= x1; x++) {
            for (int z = z0; z <= z1; z++) {
                if (helper.getLevel().getBlockState(helper.absolutePos(new BlockPos(x, FEET, z))).is(Blocks.TALL_GRASS)) {
                    n++;
                }
            }
        }
        return n;
    }

    /** A warthog standing at x, z (relative) of this sex, a piglet when young, its home where it stands unless given. */
    static WarthogEntity warthog(GameTestHelper helper, int x, int z, Sex sex, boolean young, BlockPos home) {
        ServerLevel level = helper.getLevel();
        WarthogEntity w = SavannaEntities.WARTHOG.get().create(level);
        BlockPos at = helper.absolutePos(new BlockPos(x, FEET, z));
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

    /** A sow at x, z with this many piglets round her, one home for all. */
    private static List<WarthogEntity> family(GameTestHelper helper, int x, int z, int piglets) {
        List<WarthogEntity> all = new ArrayList<>();
        BlockPos home = new BlockPos(x, FEET, z);
        all.add(warthog(helper, x, z, Sex.FEMALE, false, home));
        for (int i = 0; i < piglets; i++) {
            all.add(warthog(helper, x + (i % 2 == 0 ? 2 : -2), z + (i / 2 == 0 ? 1 : -1), i % 2 == 0 ? Sex.MALE : Sex.FEMALE, true, home));
        }
        return all;
    }

    /** A test player standing at x, z (relative), not crouching or sprinting (in creative unless set otherwise). */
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

    private static double flat(WarthogEntity w, net.minecraft.world.entity.Entity e) {
        return Math.hypot(w.getX() - e.getX(), w.getZ() - e.getZ());
    }

    /** Blocks a second over the last 20 ticks of a trail (kept at 21 points). */
    private static double pace(ArrayDeque<double[]> trail, WarthogEntity w) {
        trail.addLast(new double[] {w.getX(), w.getZ()});
        if (trail.size() <= 21) {
            return 0;
        }
        trail.removeFirst();
        double[] a = trail.peekFirst(), b = trail.peekLast();
        return Math.hypot(b[0] - a[0], b[1] - a[1]);
    }

    /**
     * A sow and her 4 piglets out at 8:00 for a minute and a half: no piglet is ever more than 8 blocks from her (they keep
     * within 6; one that pushed at her flank took itself for cut off and strayed up to 20), and they graze standing beside her
     * ({@code graze_stand}).
     */
    @GameTest(template = "arena", timeoutTicks = 2000, skyAccess = true)
    public static void pigletsKeepToTheirMother(GameTestHelper helper) {
        TestClock.still(helper, 8.0);
        field(helper, 0, 0, 64, 64);
        tallGrass(helper, 16, 16, 48, 48);
        List<WarthogEntity> fam = family(helper, 32, 32, 4);
        WarthogEntity sow = fam.get(0);
        boolean[] grazedStanding = {false};
        helper.onEachTick(() -> {
            for (WarthogEntity p : fam.subList(1, fam.size())) {
                grazedStanding[0] |= p.doing() == WarthogEntity.GRAZE_STAND;
                helper.assertTrue(flat(p, sow) <= 8.0, "a piglet is " + flat(p, sow) + " blocks from its mother: " + p.about());
            }
        });
        helper.runAtTickTime(1800, () -> {
            for (WarthogEntity p : fam.subList(1, fam.size())) {
                helper.assertTrue(p.mother() == sow, "a piglet has no mother: " + p.about());
            }
            helper.assertTrue(grazedStanding[0], "no piglet grazed standing beside its mother");
            helper.succeed();
        });
    }

    /**
     * A sow and 3 piglets out at 8:00, a player walking up: she notices them first (by 12 blocks) and stands to watch
     * ({@code mood_alert}), then the whole family runs when the player is about 7 blocks from the nearest of them (that
     * one's alarm sets them all off; the sow's run 4.5 to 7.5 blocks a second at its fastest; a sprinting player runs 5.6),
     * the piglets with her; they stop 18 or more blocks off and look back.
     */
    @GameTest(template = "arena", timeoutTicks = 900, skyAccess = true)
    public static void aWarthogFamilyWatchesThenRunsFromAPlayer(GameTestHelper helper) {
        TestClock.still(helper, 8.0);
        field(helper, 0, 0, 72, 64);
        List<WarthogEntity> fam = family(helper, 36, 32, 3);
        WarthogEntity sow = fam.get(0);
        ServerPlayer[] p = {null};
        double[] waryAt = {-1}, fleeAt = {-1}, fastest = {0};
        boolean[] alert = {false}, allRan = new boolean[fam.size()];
        int[] fleeTick = {-1}, stopTick = {-1};
        ArrayDeque<double[]> trail = new ArrayDeque<>();
        helper.onEachTick(() -> {
            long t = helper.getTick();
            if (t == 40) {
                p[0] = walker(helper, 36.5 + 18.0, 32.5);
            }
            if (p[0] == null) {
                return;
            }
            for (int i = 0; i < fam.size(); i++) {
                allRan[i] |= fam.get(i).fleeing();
            }
            double d = flat(sow, p[0]), nearest = d;
            for (WarthogEntity w : fam) {
                nearest = Math.min(nearest, flat(w, p[0]));
            }
            if (fleeAt[0] < 0) {
                p[0].moveTo(p[0].getX() - 0.1, p[0].getY(), p[0].getZ(), 90.0F, 0.0F);
                if (waryAt[0] < 0 && sow.waryForTests() == p[0]) {
                    waryAt[0] = d;
                }
                alert[0] |= sow.doing() == WarthogEntity.MOOD_ALERT;
                if (fam.stream().anyMatch(WarthogEntity::fleeing)) {
                    fleeAt[0] = nearest;
                    fleeTick[0] = (int) t;
                }
                return;
            }
            fastest[0] = Math.max(fastest[0], pace(trail, sow));
            if (stopTick[0] < 0 && !sow.fleeing() && t > fleeTick[0] + 10) {
                stopTick[0] = (int) t;
            }
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(stopTick[0] >= 0 && helper.getTick() >= stopTick[0] + 20, "the sow has not stopped running yet: " + sow.about());
            helper.assertTrue(waryAt[0] > 7.5 && waryAt[0] <= 12.3, "she noticed the player " + waryAt[0] + " blocks off, not 7.5 to 12");
            helper.assertTrue(alert[0], "she did not stand to watch (mood_alert) before running");
            helper.assertTrue(fleeAt[0] >= 5.5 && fleeAt[0] <= 7.3, "they ran when the player was " + fleeAt[0] + " blocks from the nearest, not about 7");
            helper.assertTrue(fastest[0] >= 4.5 && fastest[0] <= 7.5, "her run peaked at " + fastest[0] + " blocks a second, not 4.5 to 7.5");
            for (int i = 1; i < fam.size(); i++) {
                helper.assertTrue(allRan[i], "piglet " + i + " never ran: " + fam.get(i).about());
            }
            helper.assertTrue(flat(sow, p[0]) >= 18.0, "she stopped only " + flat(sow, p[0]) + " blocks off the player");
            SavannaMod.LOGGER.info("[warthog] flight: watched at {}, ran at {}, fastest {} b/s, stopped {} blocks off after {} ticks",
                    waryAt[0], fleeAt[0], fastest[0], flat(sow, p[0]), stopTick[0] - fleeTick[0]);
            gone(helper, p[0]);
        });
    }

    /**
     * At midday (11:30), wet savanna mud 10 blocks off (kept wet by a pool beside it): a sow goes to it, wallows
     * ({@code wallow_roll}) and comes out coated, and her piglet wallows beside her. A boar coming from the south wallows
     * too (review R14-5: from the south or the east a grown one stopped at the mud's edge and gave up).
     */
    @GameTest(template = "arena", timeoutTicks = 1600, skyAccess = true)
    public static void warthogsWallowInWetMudAtMidday(GameTestHelper helper) {
        TestClock.still(helper, 11.5);
        field(helper, 0, 0, 48, 48);
        ServerLevel level = helper.getLevel();
        var mud = ((SavannaMudBlock) SavannaBlocks.SAVANNA_MUD.get()).with(SavannaMudBlock.Wetness.SOUPY, 3, SavannaMudBlock.Tone.RED);
        for (int x = 30; x <= 34; x++) {
            for (int z = 22; z <= 26; z++) {
                level.setBlock(helper.absolutePos(new BlockPos(x, GROUND, z)), mud, 2);
            }
        }
        level.setBlock(helper.absolutePos(new BlockPos(35, GROUND, 24)), Blocks.WATER.defaultBlockState(), 2);   // keeps it wet
        List<WarthogEntity> fam = family(helper, 20, 24, 1);
        WarthogEntity sow = fam.get(0), piglet = fam.get(1), boar = warthog(helper, 32, 36, Sex.MALE, false, null);
        boolean[] sowRolled = {false}, pigletRolled = {false}, boarRolled = {false};
        helper.onEachTick(() -> {
            boarRolled[0] |= boar.doing() == WarthogEntity.WALLOW_ROLL;
            sowRolled[0] |= sow.doing() == WarthogEntity.WALLOW_ROLL;
            pigletRolled[0] |= piglet.doing() == WarthogEntity.WALLOW_ROLL;
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(sowRolled[0], "the sow has not wallowed yet: " + sow.about());
            helper.assertTrue(boarRolled[0], "the boar from the south has not wallowed yet: " + boar.about());
            helper.assertTrue(pigletRolled[0], "her piglet has not wallowed yet: " + piglet.about());
            helper.assertTrue(MudCoat.coverage(sow) >= 4, "the sow's coat is only " + MudCoat.coverage(sow) + " of 7 mud");
            helper.assertTrue(MudCoat.coverage(piglet) >= 2, "the piglet's coat is only " + MudCoat.coverage(piglet) + " of 7 mud");
            SavannaMod.LOGGER.info("[warthog] wallow: the sow coated {} of 7, the piglet {}, after {} ticks",
                    MudCoat.coverage(sow), MudCoat.coverage(piglet), helper.getTick());
        });
    }

    /**
     * At 9:30 a boar with a pool 10 blocks off goes and drinks at its edge ({@code drink}, its snout over the water), then
     * goes on grazing and does not drink again that day. So does one coming from the east (review R14-5).
     */
    @GameTest(template = "arena", timeoutTicks = 1600, skyAccess = true)
    public static void aWarthogDrinksOnceADay(GameTestHelper helper) {
        TestClock.still(helper, 9.5);
        field(helper, 0, 0, 48, 48);
        ServerLevel level = helper.getLevel();
        for (int x = 30; x <= 33; x++) {
            for (int z = 22; z <= 26; z++) {
                level.setBlock(helper.absolutePos(new BlockPos(x, GROUND, z)), Blocks.WATER.defaultBlockState(), 2);
            }
        }
        WarthogEntity w = warthog(helper, 20, 24, Sex.MALE, false, null);
        WarthogEntity east = warthog(helper, 43, 24, Sex.MALE, false, null);
        int[] drankAt = {-1}, doneAt = {-1};
        boolean[] again = {false}, eastDrank = {false};
        helper.onEachTick(() -> {
            eastDrank[0] |= east.doing() == WarthogEntity.DRINK;
            boolean drinking = w.doing() == WarthogEntity.DRINK;
            if (drinking && drankAt[0] < 0) {
                drankAt[0] = (int) helper.getTick();
            }
            if (!drinking && drankAt[0] >= 0 && doneAt[0] < 0) {
                doneAt[0] = (int) helper.getTick();
            }
            if (drinking && doneAt[0] >= 0) {
                again[0] = true;
            }
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(drankAt[0] >= 0, "it has not drunk yet: " + w.about());
            helper.assertTrue(doneAt[0] >= 0 && helper.getTick() >= doneAt[0] + 400, "it has not finished drinking and grazed on a while");
            helper.assertTrue(eastDrank[0], "the one from the east has not drunk: " + east.about());
            helper.assertFalse(again[0], "it drank a second time the same day");
            SavannaMod.LOGGER.info("[warthog] drink: at tick {}, done at {}", drankAt[0], doneAt[0]);
        });
    }

    /**
     * A boar hit by a player (in survival: animals ignore a creative player) 3 blocks off turns his tusks on them: he paws and feints ({@code threat_charge}),
     * hooks ({@code tusk_gore}) and then runs; a piglet hit runs and its mother turns on the player instead.
     */
    @GameTest(template = "arena", timeoutTicks = 600, skyAccess = true)
    public static void aWarthogHitTurnsItsTusksOnThePlayer(GameTestHelper helper) {
        TestClock.still(helper, 8.0);
        field(helper, 0, 0, 64, 64);
        WarthogEntity boar = warthog(helper, 16, 32, Sex.MALE, false, null);
        List<WarthogEntity> fam = family(helper, 44, 32, 1);
        WarthogEntity sow = fam.get(0), piglet = fam.get(1);
        ServerPlayer[] p = {null, null};
        boolean[] charged = {false}, gored = {false}, ranAfter = {false}, sowCharged = {false}, pigletFought = {false};
        helper.onEachTick(() -> {
            long t = helper.getTick();
            if (t == 20) {
                p[0] = MatabeleDefenceTests.survivalPlayer(helper);
                p[0].moveTo(boar.getX() + 3.0, boar.getY(), boar.getZ());
                boar.hurt(helper.getLevel().damageSources().playerAttack(p[0]), 1.0F);
                p[1] = MatabeleDefenceTests.survivalPlayer(helper);
                p[1].moveTo(piglet.getX() + 2.0, piglet.getY(), piglet.getZ());
                piglet.hurt(helper.getLevel().damageSources().playerAttack(p[1]), 1.0F);
            }
            if (t < 20) {
                return;
            }
            charged[0] |= boar.doing() == WarthogEntity.THREAT_CHARGE;
            gored[0] |= boar.doing() == WarthogEntity.TUSK_GORE;
            ranAfter[0] |= gored[0] && boar.fleeing();
            sowCharged[0] |= sow.doing() == WarthogEntity.THREAT_CHARGE || sow.foeForTests() == p[1];
            pigletFought[0] |= piglet.doing() == WarthogEntity.THREAT_CHARGE || piglet.doing() == WarthogEntity.TUSK_GORE;
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(charged[0], "the boar did not paw and feint: " + boar.about());
            helper.assertTrue(gored[0], "the boar did not hook with his tusks: " + boar.about());
            helper.assertTrue(ranAfter[0], "the boar did not run after his hook: " + boar.about());
            helper.assertTrue(sowCharged[0], "the sow did not turn on the player who hit her piglet: " + sow.about());
            helper.assertFalse(pigletFought[0], "the piglet fought");
            gone(helper, p[0]);
            gone(helper, p[1]);
        });
    }

    /**
     * New land's warthogs ({@code worldgen/WarthogFamilyFeature}, 2026-12-03): laid on six chunk-sized squares of open
     * grass, each with a pool and a log in it, by six seeds: each square gets a lone grown boar or a grown sow with 2 to 4
     * piglets of one age within 3.5 blocks of her, every one standing on the grass (never in the pool or on the log), its
     * home the sow's (or boar's) spot, the piglets' mother the sow; the seeds lay both kinds.
     */
    @GameTest(template = "arena", timeoutTicks = 100, skyAccess = true)
    public static void newLandLaysAWarthogFamilyOrALoneBoar(GameTestHelper helper) {
        TestClock.still(helper, 7.0);
        field(helper, 0, 0, 63, 63);
        ServerLevel level = helper.getLevel();
        int boars = 0, families = 0;
        for (int k = 0; k < 6; k++) {
            int rx = 2 + (k % 3) * 20, rz = 4 + (k / 3) * 28;
            level.setBlock(helper.absolutePos(new BlockPos(rx + 4, GROUND, rz + 4)), Blocks.WATER.defaultBlockState(), 2);
            level.setBlock(helper.absolutePos(new BlockPos(rx + 11, FEET, rz + 9)), Blocks.OAK_LOG.defaultBlockState(), 2);
            BlockPos corner = helper.absolutePos(new BlockPos(rx, GROUND, rz));
            int laid = com.antcolonies.savanna.worldgen.WarthogFamilyFeature.lay(level, net.minecraft.util.RandomSource.create(11 + k),
                    corner.getX(), corner.getZ());
            List<WarthogEntity> here = level.getEntitiesOfClass(WarthogEntity.class,
                    new net.minecraft.world.phys.AABB(corner.getX(), corner.getY(), corner.getZ(), corner.getX() + 16, corner.getY() + 6, corner.getZ() + 16));
            helper.assertTrue(here.size() == laid && laid > 0, "square " + k + ": " + laid + " laid, " + here.size() + " found");
            WarthogEntity head = here.stream().filter(WarthogEntity::grownUp).findFirst().orElse(null);
            helper.assertTrue(head != null && here.stream().filter(WarthogEntity::grownUp).count() == 1, "square " + k + ": one grown warthog wanted");
            for (WarthogEntity w : here) {
                BlockPos feet = w.blockPosition();
                helper.assertTrue(feet.getY() == helper.absolutePos(new BlockPos(0, FEET, 0)).getY()
                        && level.getBlockState(feet.below()).is(Blocks.GRASS_BLOCK) && level.getBlockState(feet).isAir(),
                        "square " + k + ": a warthog not standing on the grass at " + feet);
                helper.assertTrue(head.blockPosition().equals(w.home()), "square " + k + ": every home should be the family's spot");
            }
            if (here.size() == 1) {
                helper.assertTrue(head.life().isMale(), "square " + k + ": a warthog alone should be a boar");
                boars++;
                continue;
            }
            helper.assertTrue(!head.life().isMale() && here.size() >= 3 && here.size() <= 5,
                    "square " + k + ": a family should be a sow and 2 to 4 piglets, " + here.size());
            int age = -1;
            for (WarthogEntity w : here) {
                if (w == head) {
                    continue;
                }
                helper.assertTrue(w.life().isYoung() && (age < 0 || w.life().age() == age), "square " + k + ": her piglets should be one litter");
                age = w.life().age();
                helper.assertTrue(w.distanceTo(head) <= 3.6, "square " + k + ": a piglet " + w.distanceTo(head) + " from her");
                helper.assertTrue(w.mother() == head, "square " + k + ": a piglet's mother should be the sow");
            }
            families++;
        }
        SavannaMod.LOGGER.info("[warthog] laid with new land: {} lone boars, {} families", boars, families);
        helper.assertTrue(boars > 0 && families > 0, "the seeds should lay both kinds, " + boars + " boars, " + families + " families");
        helper.succeed();
    }

    /**
     * What a lion kills leaves its body (2026-12-22): a warthog and an impala each lie as a carcass where they fell, whole at
     * first; an eater's bites take its pieces off, what is gone stays gone through a save and load, and with the last bite
     * every piece of meat is.
     */
    @GameTest(template = "arena", timeoutTicks = 200, batch = "warthogbody")
    public static void aKilledWarthogAndImpalaLeaveBodiesEatenPieceByPiece(GameTestHelper helper) {
        TestClock.still(helper, 8.0);
        field(helper, 0, 0, 24, 14);
        ServerLevel level = helper.getLevel();
        WarthogEntity w = warthog(helper, 6, 7, Sex.FEMALE, false, null);
        var impala = helper.spawn(SavannaEntities.IMPALA.get(), new BlockPos(16, FEET, 7));
        var lion = helper.spawn(SavannaEntities.LIONESS.get(), new BlockPos(22, FEET, 12));
        lion.setNoAi(true);
        List<net.minecraft.world.entity.LivingEntity> dead = List.of(w, impala);
        String[] animals = {w.look().model, impala.look().model};
        helper.runAtTickTime(5, () -> dead.forEach(a -> a.hurt(level.damageSources().mobAttack(lion), Float.MAX_VALUE)));
        helper.runAtTickTime(60, () -> {
            for (int i = 0; i < 2; i++) {
                var bodies = level.getEntitiesOfClass(com.antcolonies.savanna.animal.RemainsEntity.class, dead.get(i).getBoundingBox().inflate(3.0));
                helper.assertTrue(bodies.size() == 1 && animals[i].equals(bodies.get(0).animal()), "the " + animals[i] + " left " + bodies.size() + " bodies");
                var body = bodies.get(0);
                helper.assertTrue(body.eaten() == 0 && body.bitesLeft() == body.fullBites(), "its body is not whole: " + body.eaten());
                body.bite(lion);
                int first = body.eaten();
                helper.assertTrue(first != 0, "a bite took no piece off the " + animals[i]);
                net.minecraft.nbt.CompoundTag tag = new net.minecraft.nbt.CompoundTag();
                body.saveWithoutId(tag);
                var copy = SavannaEntities.REMAINS.get().create(level);
                copy.load(tag);
                helper.assertTrue(copy.eaten() == first && copy.bitesLeft() == body.bitesLeft() && animals[i].equals(copy.animal()),
                        "the body did not keep through a save: " + copy.animal() + ", " + copy.eaten());
                while (body.bite(lion)) {
                    helper.assertTrue((body.eaten() & first) == first, "a piece eaten came back");
                }
                var pieces = com.antcolonies.savanna.animal.CarcassPieces.of("remains_" + animals[i] + "_meaty");
                helper.assertTrue(pieces.meatGone(body.eaten()) == pieces.meatPieces(), "meat left on a body eaten bare: " + body.eaten());
            }
            helper.succeed();
        });
    }
}
