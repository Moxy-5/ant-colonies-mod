package com.antcolonies.savanna.gametest;

import java.util.List;

import com.antcolonies.animal.Sex;
import com.antcolonies.gametest.TestClock;
import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.animal.Hunger;
import com.antcolonies.savanna.animal.ImpalaEntity;
import com.antcolonies.savanna.animal.LionEntity;
import com.antcolonies.savanna.animal.RemainsEntity;
import com.antcolonies.savanna.animal.SpottedHyenaEntity;
import com.antcolonies.savanna.registry.GroundBlocks;
import com.antcolonies.savanna.registry.SavannaEntities;
import com.antcolonies.savanna.registry.SavannaMobCategories;
import com.antcolonies.savanna.worldgen.Drylands;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The spotted hyena ({@code docs/plans/spotted-hyena.md}): what nobody sees by looking. It spawns by itself, only on the
 * deadwood flats, and brings its clan; a cub and an eaten meal outlive a save; a clan eats a carcass bones and all; one alone
 * runs from a lion and three stand; it is up by night and lies by day; two fight over a body's leg bone once, to the end, and
 * hurt in the middle both are free; a clan runs an impala down to a body, and one saved and loaded in the middle of a hunt
 * is free and joins it again; its stomach empties, is filled by bites and outlives a save; a hungry clan goes out together, by
 * day too, to prey out of its sight, and a full one lets prey beside it be; its idle moments each come to an end, and one broken
 * off leaves both of a pair free. Each with a carcass, a lion or an hour of its own in a
 * batch of its own: a hyena smells a carcass in the next test's arena.
 */
@GameTestHolder(SavannaMod.MODID)
@PrefixGameTestTemplate(false)
public class SpottedHyenaTests {
    private static final int GROUND = LeopardTortoiseTests.GROUND, FEET = LeopardTortoiseTests.FEET;

    /** Its own spawn group, held by the deadwood flats' spawn list alone; the world's own checks pass it at the ground's top only; the one sent brings a clan. */
    @GameTest(template = "arena", timeoutTicks = 100, skyAccess = true, batch = "hyenaspawn")
    public static void hyenasSpawnByThemselvesOnlyOnTheDeadwoodFlatsAsAClan(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        var type = SavannaEntities.SPOTTED_HYENA.get();
        helper.assertTrue(type.getCategory() == SavannaMobCategories.spottedHyena(), "the hyena is in group " + type.getCategory().getName() + ", not its own");
        int[] flats = {0};
        level.registryAccess().registryOrThrow(Registries.BIOME).holders().forEach(b -> {
            var list = b.value().getMobSettings().getMobs(SavannaMobCategories.spottedHyena()).unwrap();
            if (b.is(Drylands.DEADWOOD_FLATS)) {
                flats[0]++;
                helper.assertTrue(list.size() == 1 && list.get(0).type == type && list.get(0).maxCount == 1, "the flats' list: " + list);
            } else {
                helper.assertTrue(list.isEmpty(), "a hyena would spawn in " + b.key().location());
            }
        });
        helper.assertTrue(flats[0] == 1, "the deadwood flats biome was not found");
        LeopardTortoiseTests.field(helper, 0, 0, 20, 20);
        level.setBlock(helper.absolutePos(new BlockPos(4, GROUND, 4)), GroundBlocks.HARDPAN_CRACKED.get().defaultBlockState(), 2);
        level.setBlock(helper.absolutePos(new BlockPos(16, GROUND, 16)), Blocks.WATER.defaultBlockState(), 2);
        for (int y = GROUND - 1; y <= FEET + 3; y++) {
            boolean passes = RiverLifeTests.worldWouldSpawn(level, type, helper.absolutePos(new BlockPos(4, y, 4)));
            helper.assertTrue(passes == (y == FEET), "at height " + y + " the world " + (passes ? "would" : "would not") + " spawn a hyena");
            helper.assertFalse(RiverLifeTests.worldWouldSpawn(level, type, helper.absolutePos(new BlockPos(16, y, 16))), "the world would spawn a hyena over water at height " + y);
        }
        SpottedHyenaEntity first = type.create(level);
        BlockPos at = helper.absolutePos(new BlockPos(10, FEET, 10));
        first.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, 0, 0);
        first.finalizeSpawn(level, level.getCurrentDifficultyAt(at), MobSpawnType.NATURAL, null);
        level.addFreshEntity(first);
        List<SpottedHyenaEntity> all = level.getEntitiesOfClass(SpottedHyenaEntity.class, first.getBoundingBox().inflate(9.0));
        long cubs = all.stream().filter(SpottedHyenaEntity::isCub).count(), grown = all.size() - cubs;
        helper.assertTrue(grown >= 3 && grown <= 5 && cubs <= 2, "a clan of " + grown + " grown and " + cubs + " cubs");
        helper.succeed();
    }

    /** An ash-coated cub loads as one, a cub's health and size; one that has eaten loads full. */
    @GameTest(template = "arena", timeoutTicks = 40)
    public static void aHyenaStaysWhatItIsOverASaveAndLoad(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        SpottedHyenaEntity cub = SavannaEntities.SPOTTED_HYENA.get().create(level);
        cub.becomeCub();
        cub.setCoat(SpottedHyenaEntity.COAT_ASH);
        helper.assertTrue(cub.hungry(), "one not from the world is not hungry at once");
        cub.moodForTests(Hunger.Mood.FULL);
        CompoundTag saved = new CompoundTag();
        cub.saveWithoutId(saved);
        SpottedHyenaEntity loaded = SavannaEntities.SPOTTED_HYENA.get().create(level);
        loaded.load(saved);
        helper.assertTrue(loaded.isCub() && loaded.getMaxHealth() == 10.0F, "a saved cub loaded " + (loaded.isCub() ? "" : "grown, ") + "with " + loaded.getMaxHealth() + " health");
        helper.assertTrue(loaded.getBbHeight() < 0.95F, "the loaded cub is " + loaded.getBbHeight() + " blocks tall");
        helper.assertTrue(loaded.coat() == SpottedHyenaEntity.COAT_ASH, "it lost its coat");
        helper.assertFalse(loaded.hungry(), "it loaded hungry");
        helper.succeed();
    }

    /** By night a clan of three smells an impala's carcass 25 blocks off, eats the meat left on it, and cracks the bones till nothing is left. */
    @GameTest(template = "arena", timeoutTicks = 3000, skyAccess = true, batch = "hyenafeeds")
    public static void aClanFindsACarcassAndEatsItBonesAndAll(GameTestHelper helper) {
        TestClock.still(helper, 23.0);
        LeopardTortoiseTests.field(helper, 0, 0, 44, 20);
        List<SpottedHyenaEntity> clan = clan(helper, 7, 10, 3);
        Vec3 at = helper.absoluteVec(new Vec3(34.5, FEET, 10.5));
        RemainsEntity carcass = RemainsEntity.leave(helper.getLevel(), RemainsEntity.Kind.IMPALA, at, 0.0F, 1.0F, 0);
        carcass.setBitesLeft(9);
        boolean[] ate = {false};
        helper.onEachTick(() -> ate[0] |= carcass.isAlive() && carcass.bitesLeft() < 6);
        helper.succeedWhen(() -> {
            helper.assertTrue(ate[0], carcass.bitesLeft() + " of 9 bites left; " + clan.get(0).about());
            helper.assertFalse(carcass.isAlive(), "its bones still lie there; " + clan.get(0).about());
        });
    }

    /** Two crack the leg bone off a body: they carry it off, play their tug of war to its end, once, the leg is gone, and they come back for the rest. */
    @GameTest(template = "arena", timeoutTicks = 2400, skyAccess = true, batch = "hyenatug")
    public static void twoHyenasPullOnALegBoneOnceAndToTheEnd(GameTestHelper helper) {
        TestClock.still(helper, 23.0);
        LeopardTortoiseTests.field(helper, 0, 0, 44, 20);
        RemainsEntity bones = bareBones(helper);
        List<SpottedHyenaEntity> clan = clan(helper, 22, 12, 2);
        int[] tugs = {0}, clip = {0};
        boolean[] in = {false}, leg = {false};
        helper.onEachTick(() -> {
            boolean now = clan.get(0).inTugForTests();
            tugs[0] += now && !in[0] ? 1 : 0;
            in[0] = now;
            leg[0] |= clan.stream().anyMatch(SpottedHyenaEntity::holdsLeg);
            clip[0] = Math.max(clip[0], Math.min(clan.get(0).duet().clipTick(), clan.get(1).duet().clipTick()));
        });
        helper.succeedWhen(() -> {
            helper.assertFalse(bones.isAlive(), "its bones still lie there; " + tugs[0] + " tugs, to clip tick " + clip[0] + "; " + clan.get(0).about());
            helper.assertTrue(tugs[0] == 1 && clip[0] >= 225, tugs[0] + " tugs of war, to clip tick " + clip[0] + " of 227");
            helper.assertTrue(leg[0], "neither carried the leg off");
            clan.forEach(h -> helper.assertTrue(!h.inTugForTests() && !h.duet().on() && !h.holdsLeg(), "one is still at it: " + h.about()));
        });
    }

    /** One is hurt in the middle of the tug of war: within a few ticks both are out of it with no leg in their jaws, and they go on eating. */
    @GameTest(template = "arena", timeoutTicks = 2400, skyAccess = true, batch = "hyenatugcut")
    public static void aTugOfWarCutShortLeavesBothFree(GameTestHelper helper) {
        TestClock.still(helper, 23.0);
        LeopardTortoiseTests.field(helper, 0, 0, 44, 20);
        RemainsEntity bones = bareBones(helper);
        List<SpottedHyenaEntity> clan = clan(helper, 22, 12, 2);
        long[] hurt = {-1};
        helper.onEachTick(() -> {
            if (hurt[0] < 0 && clan.get(0).duet().clipTick() == 60) {
                hurt[0] = helper.getTick();
                clan.get(0).hurt(helper.getLevel().damageSources().generic(), 1.0F);
            } else if (hurt[0] >= 0 && helper.getTick() == hurt[0] + 5) {
                clan.forEach(h -> helper.assertTrue(!h.inTugForTests() && !h.duet().on() && !h.holdsLeg(), "one is still at it: " + h.about()));
            }
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(hurt[0] >= 0, "no tug of war; " + clan.get(0).about());
            helper.assertFalse(bones.isAlive(), "they never ate on; " + clan.get(0).about() + "; " + clan.get(1).about());
        });
    }

    /** A lion comes to one alone at its meal: it leaves the carcass and runs (it crashed the game: R20-1). */
    @GameTest(template = "arena", timeoutTicks = 1600, skyAccess = true, batch = "hyenamealfright")
    public static void aHyenaFrightenedOffItsMealRuns(GameTestHelper helper) {
        TestClock.still(helper, 23.0);
        LeopardTortoiseTests.field(helper, 0, 0, 44, 20);
        SpottedHyenaEntity h = clan(helper, 24, 10, 1).get(0);
        Vec3 at = helper.absoluteVec(new Vec3(18.5, FEET, 10.5));
        RemainsEntity carcass = RemainsEntity.leave(helper.getLevel(), RemainsEntity.Kind.IMPALA, at, 0.0F, 1.0F, 0);
        int full = carcass.bitesLeft();
        LionEntity[] lion = {null};
        helper.onEachTick(() -> {
            if (lion[0] == null && carcass.bitesLeft() < full) {
                lion[0] = lion(helper, 8, 10);
            }
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(lion[0] != null, "it never ate; " + h.about());
            helper.assertTrue(h.frightened() && h.distanceTo(lion[0]) > 16.0F, "it does not run; " + h.about());
        });
    }

    /** One alone runs from a lion standing 9 blocks off. */
    @GameTest(template = "arena", timeoutTicks = 500, skyAccess = true, batch = "hyenalone")
    public static void aLoneHyenaRunsFromALion(GameTestHelper helper) {
        TestClock.still(helper, 23.0);
        LeopardTortoiseTests.field(helper, 0, 0, 44, 20);
        LionEntity lion = lion(helper, 6, 10);
        SpottedHyenaEntity h = clan(helper, 15, 10, 1).get(0);
        helper.succeedWhen(() -> helper.assertTrue(h.distanceTo(lion) > 18.0F, "it is only " + h.distanceTo(lion) + " blocks from the lion; " + h.about()));
    }

    /** Three together stand up to the same lion: after ten seconds all three are still by it, their hackles have been up, and the lion is unhurt. */
    @GameTest(template = "arena", timeoutTicks = 400, skyAccess = true, batch = "hyenaclan")
    public static void threeHyenasStandUpToALion(GameTestHelper helper) {
        TestClock.still(helper, 23.0);
        LeopardTortoiseTests.field(helper, 0, 0, 44, 20);
        LionEntity lion = lion(helper, 20, 10);
        List<SpottedHyenaEntity> clan = clan(helper, 30, 10, 3);
        boolean[] bristled = new boolean[3];
        helper.onEachTick(() -> {
            for (int i = 0; i < 3; i++) {
                bristled[i] |= clan.get(i).doing() == SpottedHyenaEntity.BRISTLE;
                helper.assertFalse(clan.get(i).frightened(), "one of three runs from a lion: " + clan.get(i).about());
            }
        });
        helper.runAtTickTime(240, () -> {
            for (int i = 0; i < 3; i++) {
                helper.assertTrue(bristled[i], "one never bristled: " + clan.get(i).about());
                helper.assertTrue(clan.get(i).distanceTo(lion) < 14.0F, "one has gone: " + clan.get(i).about());
            }
            helper.assertTrue(lion.getHealth() == lion.getMaxHealth(), "the lion was hurt: " + lion.getHealth());
            helper.succeed();
        });
    }

    /** Up at 23:00, lying at noon, up again at 23:00. */
    @GameTest(template = "arena", timeoutTicks = 2400, skyAccess = true, batch = "hyenaday")
    public static void hyenasAreUpByNightAndLieByDay(GameTestHelper helper) {
        LeopardTortoiseTests.field(helper, 0, 0, 30, 30);
        TestClock clock = TestClock.still(helper, 23.0);
        List<SpottedHyenaEntity> clan = clan(helper, 15, 15, 2);
        boolean[] lay = {false};
        helper.onEachTick(() -> lay[0] |= clan.stream().anyMatch(h -> h.doing() == SpottedHyenaEntity.REST));
        helper.startSequence().thenExecuteAfter(300, () -> {
            helper.assertFalse(lay[0], "one lies by night: " + clan.get(0).about() + "; " + clan.get(1).about());
            clock.skipTo(12.0);
        }).thenWaitUntil(() -> clan.forEach(h -> helper.assertTrue(h.doing() == SpottedHyenaEntity.REST, "one does not lie by day: " + h.about())))
                .thenExecute(() -> clock.skipTo(23.0))
                .thenWaitUntil(() -> clan.forEach(h -> helper.assertFalse(h.down(), "one lies on by night: " + h.about()))).thenSucceed();
    }

    /** By night a hungry clan of three goes after the nearest impala of a herd of seven: bitten on the run and brought down, its body lies there, and the hunt is over for all. */
    @GameTest(template = "arena", timeoutTicks = 1600, skyAccess = true, batch = "hyenahunt")
    public static void aClanRunsAnImpalaDownAndItsBodyStays(GameTestHelper helper) {
        TestClock.still(helper, 23.0);
        LeopardTortoiseTests.field(helper, 0, 0, 44, 20);
        ImpalaEntity prey = runner(helper);
        List<SpottedHyenaEntity> clan = clan(helper, 4, 10, 3);
        boolean[] seen = {false, false};
        helper.onEachTick(() -> {
            seen[0] |= clan.stream().anyMatch(SpottedHyenaEntity::inHuntForTests);
            seen[1] |= clan.stream().anyMatch(h -> h.doing() == SpottedHyenaEntity.RUN_BITE);
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(seen[0], "no hunt; " + clan.get(0).about());
            helper.assertTrue(prey.isRemoved(), "the impala runs on with " + prey.getHealth() + " health; " + clan.get(0).about());
            helper.assertTrue(seen[1], "it was never bitten on the run");
            helper.assertTrue(helper.getLevel().getEntitiesOfClass(RemainsEntity.class, prey.getBoundingBox().inflate(3.0), RemainsEntity::carcass).size() == 1, "no body where it fell");
            clan.forEach(h -> helper.assertFalse(h.inHuntForTests() || h.doing() == SpottedHyenaEntity.RUN_BITE, "one hunts on: " + h.about()));
        });
    }

    /** One of a hunting clan is saved and loaded in the middle of it: it loads free, standing and hungry, and joins the hunt again. */
    @GameTest(template = "arena", timeoutTicks = 800, skyAccess = true, batch = "hyenahuntsave")
    public static void aHyenaSavedInAHuntLoadsFreeAndJoinsItAgain(GameTestHelper helper) {
        TestClock.still(helper, 23.0);
        LeopardTortoiseTests.field(helper, 0, 0, 44, 20);
        ImpalaEntity prey = runner(helper);
        List<SpottedHyenaEntity> clan = clan(helper, 4, 10, 3);
        SpottedHyenaEntity[] loaded = {null};
        helper.onEachTick(() -> {
            SpottedHyenaEntity h = clan.get(2);
            if (loaded[0] == null && h.inHuntForTests() && prey.isAlive()) {
                CompoundTag saved = new CompoundTag();
                h.saveWithoutId(saved);
                h.discard();
                SpottedHyenaEntity again = SavannaEntities.SPOTTED_HYENA.get().create(helper.getLevel());
                again.load(saved);
                helper.assertTrue(!again.inHuntForTests() && again.doing() == SpottedHyenaEntity.CALM && again.hungry(), "it loaded not free: " + again.about());
                helper.getLevel().addFreshEntity(again);
                loaded[0] = again;
            }
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(loaded[0] != null, "it never hunted; " + clan.get(2).about());
            helper.assertTrue(loaded[0].inHuntForTests(), "it does not hunt again; " + loaded[0].about());
        });
    }

    /** A stomach just hungry is full after ten bites, half a stomach emptier half its time later, and the same after a save; an old save's meal counts. */
    @GameTest(template = "arena", timeoutTicks = 100, skyAccess = true, batch = "hyenahunger")
    public static void aHyenasStomachEmptiesIsFilledByBitesAndIsSaved(GameTestHelper helper) {
        SpottedHyenaEntity h = SavannaEntities.SPOTTED_HYENA.get().create(helper.getLevel());
        float start = h.foodForTests(0);
        helper.assertTrue(h.hungry() && start < 0.4F, "it starts with " + start);
        for (int i = 0; i < 10; i++) {
            h.biteForTests();
        }
        float full = h.foodForTests(0);
        helper.assertTrue(full > 0.97F && !h.hungry(), "ten bites filled it to " + full);
        helper.assertTrue(Math.abs(full - h.foodForTests(30000) - 0.5F) < 0.01F, "30,000 ticks on: " + h.foodForTests(30000) + " of " + full);
        CompoundTag saved = new CompoundTag();
        h.saveWithoutId(saved);
        SpottedHyenaEntity loaded = SavannaEntities.SPOTTED_HYENA.get().create(helper.getLevel());
        loaded.load(saved);
        helper.assertTrue(Math.abs(loaded.foodForTests(0) - full) < 0.001F, "it loaded with " + loaded.foodForTests(0) + ", not " + full);
        saved.remove("Food");
        saved.putLong("HungryAt", helper.getLevel().getGameTime() + 18000L);
        loaded.load(saved);
        helper.assertTrue(!loaded.hungry() && loaded.foodForTests(18100) <= 0.35F, "one that had eaten in an old save loaded with " + loaded.foodForTests(0));
        saved.putLong("HungryAt", 0L);
        loaded.load(saved);
        helper.assertTrue(loaded.foodForTests(0) == start, "a hungry one in an old save loaded with " + loaded.foodForTests(0));
        loaded.finalizeSpawn(helper.getLevel(), helper.getLevel().getCurrentDifficultyAt(loaded.blockPosition()), net.minecraft.world.entity.MobSpawnType.COMMAND, null);
        helper.assertTrue(loaded.foodForTests(0) <= 0.1F, "a summoned one is not starving: " + loaded.foodForTests(0));
        helper.succeed();
    }

    /** At noon, one of three hungry and an impala 86 blocks off, out of their sight: they get up, go out together, cub and all, and hunt it there, though their leader is saved and loaded on the way. */
    @GameTest(template = "arena", timeoutTicks = 2000, skyAccess = true, batch = "hyenasearch")
    public static void aHungryClanGoesOutTogetherToPreyOutOfSight(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        TestClock.still(helper, 12.0);
        // (past the arena's own unseen wall: its ground runs 32 blocks on)
        java.util.Map<BlockPos, net.minecraft.world.level.block.state.BlockState> was = new java.util.HashMap<>();
        for (int x = 60; x <= 96; x++) {
            for (int z = 0; z <= 20; z++) {
                for (int y = GROUND; y <= FEET + 4; y++) {
                    BlockPos p = helper.absolutePos(new BlockPos(x, y, z));
                    was.put(p, level.getBlockState(p));
                    level.setBlock(p, Blocks.AIR.defaultBlockState(), 2);
                }
            }
        }
        LeopardTortoiseTests.field(helper, 0, 0, 96, 20);
        ImpalaEntity prey = ImpalaTests.impala(helper, 90.5, 10.5, Sex.FEMALE, false, null);
        prey.led = true;
        List<SpottedHyenaEntity> clan = clan(helper, 4, 10, 3);
        SpottedHyenaEntity cub = clan(helper, 2, 10, 1).get(0);
        cub.becomeCub();
        for (int i = 0; i < 3; i++) {
            clan.get(i).moodForTests(i == 0 ? Hunger.Mood.HUNGRY : Hunger.Mood.FULL);
        }
        boolean[] out = {false}, again = {false};
        double[] apart = {0};
        helper.onEachTick(() -> {
            boolean now = clan.stream().anyMatch(SpottedHyenaEntity::outForTests);
            out[0] |= now;
            for (int i = 0; i < 3 && !again[0]; i++) {
                SpottedHyenaEntity h = clan.get(i);
                if (h.outForTests() && h.getX() > helper.absoluteVec(new Vec3(25.0, FEET, 0.0)).x) {
                    CompoundTag saved = new CompoundTag();
                    h.saveWithoutId(saved);
                    h.discard();
                    SpottedHyenaEntity loaded = SavannaEntities.SPOTTED_HYENA.get().create(level);
                    loaded.load(saved);
                    helper.assertFalse(loaded.outForTests(), "it loaded leading them");
                    level.addFreshEntity(loaded);
                    clan.set(i, loaded);
                    again[0] = true;
                }
            }
            for (SpottedHyenaEntity h : now ? clan : List.<SpottedHyenaEntity>of()) {
                apart[0] = Math.max(apart[0], Math.max(h.distanceTo(clan.get(0)), cub.distanceTo(clan.get(0))));
            }
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(out[0] && again[0], "nobody led them out; " + clan.get(0).about());
            clan.forEach(h -> helper.assertTrue(h.inHuntForTests(), "one does not hunt it; " + h.about()));
            helper.assertTrue(apart[0] < 20.0, "on the way they were " + apart[0] + " blocks apart");
            SavannaMod.LOGGER.info("[hyena] test: at their prey after {} ticks, at most {} blocks apart", helper.getTick(), apart[0]);
            was.forEach((p, state) -> level.setBlock(p, state, 2));
        });
    }

    /** By night three full ones with a herd in their sight, one of it running by, let it be. */
    @GameTest(template = "arena", timeoutTicks = 800, skyAccess = true, batch = "hyenafull")
    public static void aFullClanLetsPreyBesideItBe(GameTestHelper helper) {
        TestClock.still(helper, 23.0);
        LeopardTortoiseTests.field(helper, 0, 0, 44, 20);
        ImpalaEntity prey = runner(helper);
        List<SpottedHyenaEntity> clan = clan(helper, 4, 10, 3);
        clan.forEach(h -> h.moodForTests(Hunger.Mood.FULL));
        helper.onEachTick(() -> clan.forEach(h -> helper.assertFalse(h.inHuntForTests() || h.outForTests(), "a full one hunts; " + h.about())));
        helper.runAtTickTime(600, () -> {
            helper.assertTrue(prey.isAlive() && prey.getHealth() == prey.getMaxHealth(), "the impala was hurt");
            helper.succeed();
        });
    }

    /** A herd of seven led impala: six stand along the field's side, and a ewe, the nearest to its start, runs up and down it. */
    private static ImpalaEntity runner(GameTestHelper helper) {
        BlockPos home = new BlockPos(22, FEET, 14);
        for (int n = 0; n < 6; n++) {
            ImpalaTests.impala(helper, 22.5 + 3.0 * n, 17.5, n == 0 ? Sex.MALE : Sex.FEMALE, false, home).led = true;
        }
        ImpalaEntity ewe = ImpalaTests.impala(helper, 16.5, 9.5, Sex.FEMALE, false, home);
        ewe.led = true;
        boolean[] back = {false};
        helper.onEachTick(() -> {
            if (!ewe.isAlive()) {
                return;
            }
            Vec3 to = helper.absoluteVec(new Vec3(back[0] ? 6.5 : 38.5, FEET, 9.5));
            if (Math.abs(ewe.getX() - to.x) < 2.0) {
                back[0] = !back[0];
            } else if (helper.getTick() % 10 == 0) {
                ewe.getNavigation().moveTo(to.x, to.y, to.z, ewe.speedForTests(3.4));
            }
        });
        return ewe;
    }

    /** An impala's bare bones, both ribs off: the leg bone is the next to come off. */
    private static RemainsEntity bareBones(GameTestHelper helper) {
        RemainsEntity bones = RemainsEntity.leave(helper.getLevel(), RemainsEntity.Kind.IMPALA, helper.absoluteVec(new Vec3(22.5, FEET, 10.5)), 0.0F, 1.0F, 0);
        bones.setBitesLeft(0);
        bones.snapBone();
        bones.snapBone();
        return bones;
    }

    /** By night every idle moment it has alone, asked for by its tag, plays right through and lets go of its animals, the stick chewed up. */
    @GameTest(template = "arena", timeoutTicks = 4000, skyAccess = true, batch = "hyenamoments")
    public static void aHyenasIdleMomentsPlayToTheirEnd(GameTestHelper helper) {
        TestClock.still(helper, 23.0);
        LeopardTortoiseTests.field(helper, 0, 0, 44, 20);
        for (int x = 4; x <= 40; x += 6) {
            helper.setBlock(new BlockPos(x, FEET, 6), Blocks.SHORT_GRASS);
            helper.setBlock(new BlockPos(x, FEET, 14), Blocks.SHORT_GRASS);
        }
        java.util.Map<String, SpottedHyenaEntity> left = new java.util.TreeMap<>();
        java.util.Map<String, Integer> played = new java.util.HashMap<>();
        String[] names = {"scratch_ear", "yawn_stretch", "roll_back", "cub_shy", "cub_doze", "cub_whoop", "cub_stick"};
        for (int i = 0; i < names.length; i++) {
            SpottedHyenaEntity h = helper.spawn(SavannaEntities.SPOTTED_HYENA.get(), new BlockPos(12 + i * 3, FEET, i % 2 == 0 ? 8 : 12));
            if (i >= 3) {
                h.becomeCub();
            }
            h.moodForTests(Hunger.Mood.FULL);
            h.addTag("idle." + names[i]);
            left.put(names[i], h);
        }
        helper.onEachTick(() -> left.entrySet().removeIf(e -> {
            SpottedHyenaEntity h = e.getValue();
            int ticks = played.merge(e.getKey(), h.doingClip().equals(e.getKey()) ? 1 : 0, Integer::sum);
            if (h.inMomentForTests()) {
                return false;
            }
            if (ticks < h.momentTicks(e.getKey())) {
                played.put(e.getKey(), 0);                   // (broken off: it tries again)
                return false;
            }
            h.removeTag("idle." + e.getKey());
            helper.assertTrue(h.stick() == SpottedHyenaEntity.NO_STICK && h.doing() == SpottedHyenaEntity.CALM, e.getKey() + " left it " + h.about());
            return true;
        }));
        helper.succeedWhen(() -> helper.assertTrue(left.isEmpty(), "never played out: " + left.entrySet().stream().map(e -> e.getKey() + " (" + e.getValue().about() + ")").toList()));
    }

    /** By day a cub gets up, climbs on a resting grown one and lies down again, she resting on. By night two pull at a stick to the end: the other has it and chews it up; and again, one of them hurt: both are free and no stick is left. */
    @GameTest(template = "arena", timeoutTicks = 5000, skyAccess = true, batch = "hyenapairs")
    public static void aCubClimbsOnARestingOneAndAHurtEndsAGameForBoth(GameTestHelper helper) {
        TestClock clock = TestClock.still(helper, 12.0);
        LeopardTortoiseTests.field(helper, 0, 0, 44, 20);
        SpottedHyenaEntity she = clan(helper, 20, 10, 1).get(0);
        List<SpottedHyenaEntity> cubs = clan(helper, 24, 10, 2);
        cubs.forEach(SpottedHyenaEntity::becomeCub);
        for (SpottedHyenaEntity h : List.of(she, cubs.get(0), cubs.get(1))) {
            h.moodForTests(Hunger.Mood.FULL);
        }
        cubs.get(0).addTag("idle.cub_climb");
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue("cub_climb_a".equals(she.duet().clip()), "no cub climbs on her; she: " + she.about() + "; the cub: " + cubs.get(0).about()))
                .thenExecute(() -> cubs.get(0).removeTag("idle.cub_climb"))
                .thenWaitUntil(() -> helper.assertTrue(!she.duet().on() && !she.inMomentForTests() && she.doing() == SpottedHyenaEntity.REST
                        && cubs.get(0).doing() == SpottedHyenaEntity.REST, "they do not rest again; she: " + she.about() + "; the cub: " + cubs.get(0).about()))
                .thenExecute(() -> {
                    clock.skipTo(23.0);
                    cubs.get(0).addTag("idle.cub_tug");
                })
                .thenWaitUntil(() -> helper.assertTrue(cubs.get(1).stick() == SpottedHyenaEntity.LONG_STICK && cubs.get(0).stick() == SpottedHyenaEntity.NO_STICK
                        && cubs.get(1).doing() == SpottedHyenaEntity.CRUNCH, "no tug played out: " + cubs.get(0).about() + "; " + cubs.get(1).about()))
                .thenWaitUntil(() -> helper.assertTrue(cubs.get(1).stick() == SpottedHyenaEntity.NO_STICK, "the stick is not chewed up: " + cubs.get(1).about()))
                .thenWaitUntil(() -> helper.assertTrue(cubs.get(0).duet().on() && cubs.get(0).stick() == SpottedHyenaEntity.LONG_STICK, "no second tug: " + cubs.get(0).about() + "; " + cubs.get(1).about()))
                .thenIdle(60)
                .thenExecute(() -> {
                    cubs.get(0).removeTag("idle.cub_tug");
                    cubs.get(1).hurt(helper.getLevel().damageSources().cactus(), 1.0F);
                })
                .thenIdle(3)
                .thenExecute(() -> cubs.forEach(c -> helper.assertTrue(!c.duet().on() && !c.inMomentForTests() && c.stick() == SpottedHyenaEntity.NO_STICK, "one is not free: " + c.about())))
                .thenSucceed();
    }

    /** Grown hyenas side by side, 2 blocks apart. */
    private static List<SpottedHyenaEntity> clan(GameTestHelper helper, int x, int z, int count) {
        List<SpottedHyenaEntity> all = new java.util.ArrayList<>();
        for (int i = 0; i < count; i++) {
            all.add(helper.spawn(SavannaEntities.SPOTTED_HYENA.get(), new BlockPos(x, FEET, z + (i + 1) / 2 * (i % 2 == 0 ? 2 : -2))));
        }
        return all;
    }

    /** A lioness that stands where she is and does nothing. */
    private static LionEntity lion(GameTestHelper helper, int x, int z) {
        LionEntity lion = helper.spawn(SavannaEntities.LIONESS.get(), new BlockPos(x, FEET, z));
        lion.setNoAi(true);
        return lion;
    }
}
