package com.antcolonies.savanna.gametest;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import com.antcolonies.savanna.tree.DoumShape;
import com.antcolonies.animal.Sex;
import com.antcolonies.gametest.TestClock;
import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.animal.AfricanElephantEntity;
import com.antcolonies.savanna.animal.LionEntity;
import com.antcolonies.savanna.animal.RemainsEntity;
import com.antcolonies.savanna.block.HangingFruit;
import com.antcolonies.savanna.registry.AcaciaBlocks;
import com.antcolonies.savanna.registry.SavannaEntities;
import com.antcolonies.savanna.registry.TreeBlocks;
import com.antcolonies.savanna.worldgen.BigSavanna;
import com.antcolonies.savanna.tree.Forest;
import com.antcolonies.savanna.tree.TreeStage;
import com.antcolonies.savanna.worldgen.EagleHomes;
import com.antcolonies.savanna.worldgen.ElephantHerds;
import com.antcolonies.savanna.worldgen.GiantTreePiece;
import com.antcolonies.savanna.worldgen.GiantTreeStructure;
import com.antcolonies.savanna.worldgen.SiteBiomes;

import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.entity.Pose;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.biome.Climate;
import net.minecraft.world.level.biome.MultiNoiseBiomeSource;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.PlayLevelSoundEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The African elephant ({@code docs/plans/african-elephant.md}): what nobody sees by looking. New land lays herds and lone
 * bulls in the woodlands only, rarely, by water; a calf, a tusker and a calf on the way outlive a save; births stop at the
 * limit; a herd drives a lion off its calf; it gets over a step, under a tree's crown and out of deep water, and its body feeds others.
 */
@GameTestHolder(SavannaMod.MODID)
@PrefixGameTestTemplate(false)
public class ElephantTests {
    private static final int GROUND = LeopardTortoiseTests.GROUND, FEET = LeopardTortoiseTests.FEET;

    /** By the land's own noise: every site is woodland with water near, no two of a world nearer than {@link ElephantHerds#APART}, and there are some. */
    @GameTest(template = "arena", timeoutTicks = 1200, batch = "savanna_maps")
    public static void elephantSitesAreRareWoodlandByWater(GameTestHelper helper) {
        var registries = helper.getLevel().registryAccess();
        int half = 1024, land = 0, all = 0;
        long slowest = 0;
        for (long seed : SavannaWorldTests.GROUND_SEEDS) {
            Climate.Sampler sampler = BiomeMaps.sampler(registries, seed);
            MultiNoiseBiomeSource source = BiomeMaps.bigSavannaSource(registries, seed);
            List<int[]> sites = new ArrayList<>();
            for (int cx = -half / 16; cx < half / 16; cx++) {
                for (int cz = -half / 16; cz < half / 16; cz++) {
                    if (!ElephantHerds.land(SiteBiomes.at(source, sampler, cx * 16 + 8, cz * 16 + 8)) || !BigSavanna.livesAt(source, sampler, cx * 16 + 8, cz * 16 + 8)) {
                        continue;
                    }
                    land++;
                    long was = System.nanoTime();
                    boolean site = ElephantHerds.site(source, sampler, seed, cx, cz);
                    slowest = Math.max(slowest, System.nanoTime() - was);
                    if (site) {
                        for (int[] o : sites) {
                            helper.assertTrue(Math.hypot(o[0] - cx, o[1] - cz) * 16 > ElephantHerds.APART, "two sites " + Math.hypot(o[0] - cx, o[1] - cz) * 16 + " apart");
                        }
                        helper.assertTrue(ElephantHerds.waterNear(source, sampler, seed, cx, cz), "a site with no water near at chunk " + cx + " " + cz);
                        sites.add(new int[] {cx, cz});
                    }
                }
            }
            all += sites.size();
        }
        SavannaMod.LOGGER.info("[elephant sites] {} sites in three worlds of 2048 x 2048 blocks, {} chunks of them woodland; the slowest answer {} ms", all, land, slowest / 1_000_000L);
        helper.assertTrue(all >= 3, all + " elephant sites in three worlds");
        helper.succeed();
    }

    /** Eight squares laid by eight seeds: lone bulls and whole herds, each standing on the grass with one home. */
    @GameTest(template = "arena", timeoutTicks = 100, skyAccess = true, batch = "elephantlay")
    public static void newLandLaysAHerdOrALoneBull(GameTestHelper helper) {
        LeopardTortoiseTests.field(helper, 0, 0, 63, 20);
        BlockPos corner = helper.absolutePos(new BlockPos(24, GROUND, 2));
        int lone = 0, herds = 0;
        for (int seed = 0; seed < 8; seed++) {
            List<AfricanElephantEntity> laid = ElephantHerds.lay(helper.getLevel(), RandomSource.create(40 + seed), corner.getX(), corner.getZ());
            long bulls = laid.stream().filter(e -> !e.isCalf() && e.life().isMale()).count(), calves = laid.stream().filter(AfricanElephantEntity::isCalf).count();
            long cows = laid.stream().filter(AfricanElephantEntity::cow).count();
            for (AfricanElephantEntity e : laid) {
                helper.assertTrue(helper.getLevel().getBlockState(e.blockPosition().below()).is(Blocks.GRASS_BLOCK) && laid.get(0).home().equals(e.home()),
                        "one laid badly at " + e.blockPosition());
            }
            if (laid.size() == 1 && bulls == 1) {
                lone++;
            } else {
                herds++;
                helper.assertTrue(cows >= 3 && cows <= 4 && calves >= 1 && calves <= 2 && bulls == 1, "a herd of " + cows + " cows, " + calves + " calves, " + bulls + " bulls");
            }
            laid.forEach(AfricanElephantEntity::discard);
        }
        helper.assertTrue(lone > 0 && herds > 0, lone + " lone bulls and " + herds + " herds");
        helper.succeed();
    }

    /** A calf loads as one, by its home; a cow's calf on the way and a tusker's tusks are kept. A due cow drops her calf, and one with nine about her does not breed. */
    @GameTest(template = "arena", timeoutTicks = 200, skyAccess = true, batch = "elephantbirth")
    public static void elephantsOutliveASaveAndStopBreedingAtTheLimit(GameTestHelper helper) {
        TestClock.still(helper, 9.0);
        LeopardTortoiseTests.field(helper, 0, 0, 40, 40);
        AfricanElephantEntity cow = one(helper, 20, 20, false, Sex.FEMALE);
        AfricanElephantEntity tusker = one(helper, 30, 30, false, Sex.MALE);
        tusker.setTusker(true);
        cow.setCarrying(500);
        AfricanElephantEntity calf = one(helper, 20, 26, true, null);
        AfricanElephantEntity c = again(helper, cow), t = again(helper, tusker), y = again(helper, calf);
        helper.assertTrue(c.carryingLeft() == 500 && c.look() == AfricanElephantEntity.Look.COW && cow.home().equals(c.home()), "the cow loaded " + c.about() + ", carrying " + c.carryingLeft());
        helper.assertTrue(t.look() == AfricanElephantEntity.Look.TUSKER && t.getMaxHealth() == 150.0F, "the tusker loaded as " + t.look());
        helper.assertTrue(y.isCalf() && y.getMaxHealth() == 30.0F && y.getBbHeight() < 2.6F, "the calf loaded as " + y.look() + ", " + y.getBbHeight() + " tall");
        helper.assertTrue(cow.roomToBreed(helper.getLevel()), "no room among four");
        cow.setCarrying(0);
        helper.succeedWhen(() -> {
            int all = near(helper).size();
            helper.assertTrue(all == 4 && cow.carryingLeft() < 0, all + " elephants, the cow carrying " + cow.carryingLeft());
            for (int i = 0; i < 5; i++) {
                one(helper, 5 + 6 * i, 5, false, Sex.FEMALE);
            }
            helper.assertFalse(cow.roomToBreed(helper.getLevel()), "still room among nine");
        });
    }

    /** A lioness who does not move, by a herd with a calf: she is warned, charged and tossed, the calf kept off her. */
    @GameTest(template = "arena", timeoutTicks = 1400, skyAccess = true, batch = "elephantlion")
    public static void aHerdDrivesALionFromItsCalf(GameTestHelper helper) {
        TestClock.still(helper, 9.0);
        LeopardTortoiseTests.field(helper, 0, 0, 50, 40);
        AfricanElephantEntity cow = one(helper, 15, 20, false, Sex.FEMALE), aunt = one(helper, 15, 28, false, Sex.FEMALE);
        AfricanElephantEntity calf = one(helper, 11, 20, true, null);
        calf.bornOf(cow);
        LionEntity lion = helper.spawn(SavannaEntities.LIONESS.get(), new BlockPos(24, FEET, 20));
        lion.setNoAi(true);
        List<String> heard = heard(helper);
        boolean[] warned = {false};
        helper.onEachTick(() -> warned[0] |= cow.doing() == AfricanElephantEntity.FLARE || aunt.doing() == AfricanElephantEntity.FLARE);
        helper.startSequence().thenWaitUntil(() -> {
            helper.assertTrue(warned[0] && lion.getHealth() < lion.getMaxHealth(), "the lion is not driven off: " + cow.about() + "; " + aunt.about());
            helper.assertTrue(calf.distanceTo(lion) > 7.0F, "the calf stands " + calf.distanceTo(lion) + " from the lion: " + calf.about());
            helper.assertTrue(Collections.frequency(heard, "calf_startle") == 1 && !heard.contains("calf_lost") && Collections.frequency(heard, "warning") == 1
                    && Collections.frequency(heard, "charge") == 1, "not one cry, one warning and one charge heard: " + heard);
        }).thenSucceed();
    }

    /** Two calves 15 blocks from their mother when a lion comes near her: one of them calls out, once; that lion gone and forgotten, the next one gets a cry again. */
    @GameTest(template = "arena", timeoutTicks = 900, skyAccess = true, batch = "elephantcry")
    public static void frightenedCalvesCryOnceForTheHerd(GameTestHelper helper) {
        TestClock.still(helper, 9.0);
        LeopardTortoiseTests.field(helper, 0, 0, 50, 40);
        AfricanElephantEntity cow = one(helper, 18, 20, false, Sex.FEMALE);
        List<AfricanElephantEntity> calves = List.of(one(helper, 3, 18, true, null), one(helper, 3, 23, true, null));
        calves.forEach(c -> c.bornOf(cow));
        List<String> heard = heard(helper);
        LionEntity[] lion = {helper.spawn(SavannaEntities.LIONESS.get(), new BlockPos(28, FEET, 20))};
        lion[0].setNoAi(true);
        helper.startSequence().thenIdle(60).thenExecute(() -> {
            helper.assertTrue(cries(heard).equals(List.of("calf_lost")), "not one far call: " + heard + "; " + calves.get(0).about());
            lion[0].discard();
        }).thenIdle(200).thenExecute(() -> {
            helper.assertTrue(cries(heard).size() == 1, "a cry with nothing there: " + heard);
            lion[0] = helper.spawn(SavannaEntities.LIONESS.get(), cow.blockPosition().subtract(helper.absolutePos(BlockPos.ZERO)).east(8));
            lion[0].setNoAi(true);
        }).thenIdle(60).thenExecute(() -> helper.assertTrue(cries(heard).size() == 2, "not one cry more for a new lion: " + heard + "; " + calves.get(0).about())).thenSucceed();
    }

    private static List<String> cries(List<String> heard) {
        return heard.stream().filter(s -> s.equals("calf_startle") || s.equals("calf_lost")).toList();
    }

    /** The elephants' own sounds played in this test from now on, by the ends of their names. */
    private static List<String> heard(GameTestHelper helper) {
        List<String> heard = new ArrayList<>();
        String own = "african_elephant_";
        NeoForge.EVENT_BUS.addListener(PlayLevelSoundEvent.AtPosition.class, ev -> {
            if (ev.getLevel() == helper.getLevel() && ev.getSound() != null && helper.getBounds().contains(ev.getPosition())) {
                String name = ev.getSound().value().getLocation().getPath();
                if (name.startsWith(own) && !name.endsWith("step")) {
                    heard.add(name.substring(own.length()));
                }
            }
        });
        return heard;
    }

    /**
     * A bull sent 30 blocks on, over a step a block high, back down it, and through a tree crown's leaves hanging across the
     * whole way from 3 blocks up: he gets there. Then he dies, and his body lies there with a feast on it.
     */
    @GameTest(template = "arena", timeoutTicks = 1600, skyAccess = true, batch = "elephantway")
    public static void aBullCrossesAStepAndACrownAndLeavesABody(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        LeopardTortoiseTests.field(helper, 0, 0, 50, 14);
        for (int z = 0; z <= 14; z++) {
            for (int x = 14; x <= 24; x++) {
                level.setBlock(helper.absolutePos(new BlockPos(x, FEET, z)), Blocks.GRASS_BLOCK.defaultBlockState(), 2);
            }
            for (int x = 32; x <= 35; x++) {
                for (int y = FEET + 3; y <= FEET + 5; y++) {
                    level.setBlock(helper.absolutePos(new BlockPos(x, y, z)), AcaciaBlocks.UMBRELLA_THORN.leaves().get().defaultBlockState(), 2);
                }
            }
        }
        AfricanElephantEntity bull = one(helper, 5, 7, false, Sex.MALE);
        bull.led = true;
        BlockPos to = helper.absolutePos(new BlockPos(42, FEET, 7));
        long[] worst = {0};
        helper.onEachTick(() -> {
            if (bull.isAlive() && bull.getNavigation().isDone() && bull.rider().play() == null && bull.tickCount % 20 == 1) {
                long was = System.nanoTime();
                bull.sendForTests(to);
                worst[0] = Math.max(worst[0], System.nanoTime() - was);
            }
        });
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(bull.position().distanceTo(to.getBottomCenter()) < 3.0, "he is only at " + helper.relativePos(bull.blockPosition())))
                .thenExecute(() -> {
                    SavannaMod.LOGGER.info("[elephant] over the step and through the crown in {} ticks; his longest search for a way {} ms", bull.tickCount, worst[0] / 1.0E6);
                    bull.kill();
                }).thenWaitUntil(() -> {
                    var bodies = level.getEntitiesOfClass(RemainsEntity.class, bull.getBoundingBox().inflate(3.0));
                    helper.assertTrue(bodies.size() == 1 && bodies.get(0).kind() == RemainsEntity.Kind.ELEPHANT && bodies.get(0).carcass()
                            && bodies.get(0).bitesLeft() > 80, "his body: " + bodies);
                }).thenSucceed();
    }

    /** A bull by seven small acacias, his time come: he pushes one over, and no second. */
    @GameTest(template = "arena", timeoutTicks = 1500, skyAccess = true, batch = "elephanttree")
    public static void aBullPushesOverOneTreeWhereThereAreEnough(GameTestHelper helper) {
        TestClock.still(helper, 8.0);
        ServerLevel level = helper.getLevel();
        LeopardTortoiseTests.field(helper, 0, 0, 62, 62);
        Forest forest = Forest.get(level);
        String kind = "umbrella_thorn_v2";
        List<Forest.Tree> trees = new ArrayList<>();
        int[][] feet = {{10, 10}, {31, 8}, {52, 10}, {10, 50}, {52, 50}, {31, 54}, {31, 36}};
        for (int i = 0; i < feet.length; i++) {
            BlockPos foot = helper.absolutePos(new BlockPos(feet[i][0], FEET, feet[i][1]));
            while (EagleHomes.hasEagle(foot)) {
                foot = foot.east();                          // (an eagle's tree is left alone, by its place's own dice)
            }
            GiantTreePiece.put(level, new GiantTreeStructure.Pick(kind, 100 + i, 0.5, TreeStage.LIVING), foot);
            trees.add(forest.near(foot, 1).get(0));
        }
        helper.assertTrue(forest.mayBePushed(trees.get(6)), "a small acacia among seven may not be pushed");
        AfricanElephantEntity bull = one(helper, 31, 24, false, Sex.MALE);
        bull.setHome(helper.absolutePos(new BlockPos(31, FEET, 24)));
        bull.pushNext(0);
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(trees.stream().anyMatch(t -> t.fell), "no tree pushed over: " + bull.about()))
                .thenIdle(200).thenExecute(() -> {
                    helper.assertTrue(trees.stream().filter(t -> t.fell).count() == 1 && bull.getHealth() == bull.getMaxHealth(),
                            trees.stream().filter(t -> t.fell).count() + " trees down, the bull at " + bull.getHealth());
                }).thenSucceed();
    }

    /** A cow in a pool 2 deep, a bull and a calf in one 4 deep: each comes out onto the grass (a route never gets a big body through water that deep). */
    @GameTest(template = "arena", timeoutTicks = 1200, skyAccess = true, batch = "elephantpool")
    public static void elephantsComeOutOfDeepWater(GameTestHelper helper) {
        TestClock.still(helper, 9.0);
        ServerLevel level = helper.getLevel();
        int top = 5;
        for (int x = 0; x <= 50; x++) {
            for (int z = 0; z <= 22; z++) {
                for (int y = 0; y <= top; y++) {
                    boolean pool = z >= 5 && z <= 17 && (x >= 5 && x <= 17 && y > top - 2 || x >= 29 && x <= 45 && y > top - 4);
                    level.setBlock(helper.absolutePos(new BlockPos(x, y, z)), (pool ? Blocks.WATER : y == top ? Blocks.GRASS_BLOCK : Blocks.DIRT).defaultBlockState(), 2);
                }
            }
        }
        List<AfricanElephantEntity> all = List.of(one(helper, 11, 11, false, Sex.FEMALE), one(helper, 34, 11, false, Sex.MALE), one(helper, 41, 11, true, null));
        all.get(0).moveTo(all.get(0).getX(), all.get(0).getY() + top - 1 - FEET, all.get(0).getZ());
        boolean[] wet = new boolean[3];
        helper.onEachTick(() -> {
            for (int i = 0; i < 3; i++) {
                wet[i] |= all.get(i).isInWater();
            }
        });
        helper.succeedWhen(() -> {
            for (int i = 0; i < 3; i++) {
                AfricanElephantEntity e = all.get(i);
                helper.assertTrue(wet[i] && !e.isInWater() && e.onGround(), "number " + i + (wet[i] ? " is in the pool still, " : " was never wet, ") + e.getFluidHeight(net.minecraft.tags.FluidTags.WATER) + " deep; " + e.about());
            }
        });
    }

    /** A calm cow takes one apple of two from a player's hand and trusts them, through a save; hurt by them, she takes no more. */
    @GameTest(template = "arena", timeoutTicks = 1400, skyAccess = true, batch = "elephantfruit")
    public static void aCalmElephantTakesFruitAndAnAngryOneDoesNot(GameTestHelper helper) {
        TestClock.still(helper, 9.0);
        LeopardTortoiseTests.field(helper, 0, 0, 40, 40);
        AfricanElephantEntity cow = one(helper, 14, 20, false, Sex.FEMALE);
        ServerPlayer p = helper.makeMockServerPlayerInLevel();
        p.setGameMode(GameType.SURVIVAL);
        p.setInvulnerable(true);
        p.moveTo(Vec3.atBottomCenterOf(helper.absolutePos(new BlockPos(25, FEET, 20))));
        p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.APPLE, 2));
        cow.setHealth(50.0F);
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(p.getMainHandItem().getCount() == 1 && cow.getHealth() > 50.0F && cow.carried().isEmpty(),
                "not taken and eaten: " + p.getMainHandItem() + ", " + cow.about() + ", " + cow.distanceTo(p) + " off")).thenExecute(() -> {
            helper.assertTrue(cow.trust(p) == 1 && again(helper, cow).trust(p) == 1, "trust " + cow.trust(p) + ", after a save " + again(helper, cow).trust(p));
            cow.hurt(helper.getLevel().damageSources().playerAttack(p), 1.0F);
        }).thenIdle(300).thenExecute(() -> {
            helper.assertTrue(p.getMainHandItem().getCount() == 1 && cow.trust(p) == 0, "an angry one took it: " + p.getMainHandItem() + ", trust " + cow.trust(p));
            p.discard();
        }).thenSucceed();
    }

    /** She walks off from a player who comes up; followed, she warns; they stop, and she lets them be uncharged, and takes fruit from them soon after. */
    @GameTest(template = "arena", timeoutTicks = 1600, skyAccess = true, batch = "elephantroom")
    public static void anElephantMakesRoomThenWarnsAndForgivesWhoeverStops(GameTestHelper helper) {
        AfricanElephantEntity cow = metBy(helper);
        ServerPlayer p = stranger(helper);
        List<String> heard = heard(helper);
        double start = cow.getX();
        int[] fed = new int[1];
        boolean[] tossed = {false};
        helper.onEachTick(() -> tossed[0] |= cow.doing() == AfricanElephantEntity.GORE);
        comeOn(helper, p, cow, 0.12, () -> cow.distanceTo(p) > 10.0F && start - cow.getX() < 0.5);
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(start - cow.getX() > 5.0, "she does not walk off: " + cow.about()))
                .thenExecute(() -> helper.assertTrue(!heard.contains("warning"), "a warning before she made room: " + heard))
                .thenExecute(() -> comeOn(helper, p, cow, 0.2, () -> !heard.contains("warning") && cow.distanceTo(p) > 3.5F))
                .thenWaitUntil(() -> helper.assertTrue(heard.contains("warning"), "no warning for one who follows: " + cow.about() + heard))
                .thenWaitUntil(() -> helper.assertTrue(!cow.about().contains(p.getName().getString()), "not let be: " + cow.about()))
                .thenExecute(() -> {
                    p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.APPLE, 2));
                    fed[0] = (int) helper.getTick();
                }).thenWaitUntil(() -> helper.assertTrue(p.getMainHandItem().getCount() == 1, "no fruit taken after a warning: " + cow.about()))
                .thenExecute(() -> {
                    helper.assertTrue(helper.getTick() - fed[0] < 400, "fruit taken only after " + (helper.getTick() - fed[0]));
                    helper.assertTrue(!tossed[0] && !heard.contains("charge"), "one who stopped was charged: " + heard);
                    p.discard();
                }).thenSucceed();
    }

    /** Whoever walks on at her after the warning is tossed. */
    @GameTest(template = "arena", timeoutTicks = 1200, skyAccess = true, batch = "elephantpushed")
    public static void anElephantChargesWhoeverComesOnAfterTheWarning(GameTestHelper helper) {
        AfricanElephantEntity cow = metBy(helper);
        ServerPlayer p = stranger(helper);
        List<String> heard = heard(helper);
        boolean[] tossed = {false};
        helper.onEachTick(() -> tossed[0] |= cow.doing() == AfricanElephantEntity.GORE);
        comeOn(helper, p, cow, 0.2, () -> cow.doing() != AfricanElephantEntity.FLARE);
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(heard.contains("warning"), "no warning: " + cow.about()))
                .thenIdle(20).thenExecute(() -> helper.assertTrue(!tossed[0], "tossed before she was done warning"))
                .thenExecute(() -> comeOn(helper, p, cow, 0.1, () -> !tossed[0] && cow.distanceTo(p) > 1.0F))
                .thenWaitUntil(() -> helper.assertTrue(tossed[0], "not tossed: " + cow.about() + ", " + cow.distanceTo(p) + " off, " + heard))
                .thenExecute(p::discard).thenSucceed();
    }

    /** A cow long enough in the world to mind who comes up to her. */
    private static AfricanElephantEntity metBy(GameTestHelper helper) {
        TestClock.still(helper, 9.0);
        LeopardTortoiseTests.field(helper, 0, 0, 50, 40);
        AfricanElephantEntity cow = one(helper, 30, 20, false, Sex.FEMALE);
        cow.tickCount = 1000;
        return cow;
    }

    private static ServerPlayer stranger(GameTestHelper helper) {
        ServerPlayer p = MatabeleDefenceTests.survivalPlayer(helper);      // (the game's own mock player is always creative: never charged)
        p.setInvulnerable(true);
        p.moveTo(Vec3.atBottomCenterOf(helper.absolutePos(new BlockPos(47, FEET, 20))));
        return p;
    }

    /** From now on the player walks at her, so many blocks a tick, while this holds. */
    private static void comeOn(GameTestHelper helper, ServerPlayer p, AfricanElephantEntity cow, double step, java.util.function.BooleanSupplier on) {
        boolean[] over = {false};
        helper.onEachTick(() -> {
            over[0] |= !on.getAsBoolean();
            if (!over[0] && !p.isRemoved()) {
                Vec3 way = cow.position().subtract(p.position()).multiply(1.0, 0.0, 1.0);
                p.setPos(p.position().add(way.normalize().scale(Math.min(step, way.length()))));
            }
        });
    }

    /** At the water with its mother, a calf goes to the edge by itself and kneels with its mouth over the water; hurt, it is up at once. */
    @GameTest(template = "arena", timeoutTicks = 1800, skyAccess = true, batch = "elephantkneel")
    public static void aCalfKneelsAtTheWatersEdge(GameTestHelper helper) {
        TestClock.still(helper, 10.5);
        LeopardTortoiseTests.field(helper, 0, 0, 40, 40);
        for (int x = 26; x <= 34; x++) {
            for (int z = 12; z <= 28; z++) {
                helper.setBlock(new BlockPos(x, FEET - 1, z), Blocks.WATER);
            }
        }
        AfricanElephantEntity cow = one(helper, 16, 20, false, Sex.FEMALE), calf = one(helper, 13, 20, true, null);
        calf.bornOf(cow);
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(calf.doing() == AfricanElephantEntity.KNEEL, "not kneeling: " + calf.about() + ", its mother " + cow.about())).thenExecute(() -> {
            double r = Math.toRadians(calf.yBodyRot), s = calf.drawnSize();
            BlockPos bank = BlockPos.containing(calf.getX() - Math.sin(r) * 0.4 * s, calf.getY() - 0.5, calf.getZ() + Math.cos(r) * 0.4 * s);
            BlockPos mouth = BlockPos.containing(calf.getX() - Math.sin(r) * 1.15 * s, calf.getY() - 0.5, calf.getZ() + Math.cos(r) * 1.15 * s);
            helper.assertTrue(helper.getLevel().getFluidState(bank).isEmpty() && !helper.getLevel().getFluidState(mouth).isEmpty(), "its knees or its mouth in the wrong place: " + calf.position() + ", facing " + calf.yBodyRot);
            calf.hurt(helper.getLevel().damageSources().generic(), 1.0F);
            helper.assertTrue(calf.doing() == AfricanElephantEntity.CALM, "hurt, it still does " + calf.doing());
        }).thenSucceed();
    }

    /** At noon a cow with mud near by goes to it by herself and comes out of her bath covered in it, once. */
    @GameTest(template = "arena", timeoutTicks = 1800, skyAccess = true, batch = "elephantmud")
    public static void anElephantBathesInMudAtNoon(GameTestHelper helper) {
        TestClock.still(helper, 12.0);
        LeopardTortoiseTests.field(helper, 0, 0, 40, 40);
        for (int x = 25; x <= 27; x++) {
            for (int z = 19; z <= 21; z++) {
                helper.setBlock(new BlockPos(x, FEET - 1, z), Blocks.MUD);
            }
        }
        AfricanElephantEntity cow = one(helper, 14, 20, false, Sex.FEMALE);
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(cow.doing() == AfricanElephantEntity.MUD_BATH, "no bath: " + cow.about()))
                .thenWaitUntil(() -> helper.assertTrue(cow.doing() != AfricanElephantEntity.MUD_BATH, "still bathing")).thenExecute(() -> {
                    int mud = com.antcolonies.coat.MudCoat.coverage(cow);
                    helper.assertTrue(mud == 6, "mud on her: " + mud + " of 6");
                }).thenExecuteFor(200, () -> helper.assertTrue(cow.doing() != AfricanElephantEntity.MUD_BATH, "she bathes again")).thenSucceed();
    }

    /** A cow of a feeding herd sees ripe figs hang over her, goes there, picks them and eats: the bunch is bare, she is better. */
    @GameTest(template = "arena", timeoutTicks = 1600, skyAccess = true, batch = "elephantpicks")
    public static void anElephantPicksRipeFruitAndTheBunchIsBare(GameTestHelper helper) {
        TestClock.still(helper, 9.0);
        LeopardTortoiseTests.field(helper, 0, 0, 40, 40);
        BlockPos fruit = helper.absolutePos(new BlockPos(20, FEET + 5, 20));
        ServerLevel level = helper.getLevel();
        level.setBlock(fruit.above(), Blocks.OAK_LOG.defaultBlockState(), 2);
        level.setBlock(fruit, TreeBlocks.FIG_BUNCH.get().defaultBlockState().setValue(HangingFruit.STAGE, HangingFruit.RIPE), 2);
        AfricanElephantEntity cow = one(helper, 12, 20, false, Sex.FEMALE);
        cow.setHealth(50.0F);
        helper.succeedWhen(() -> helper.assertTrue(level.getBlockState(fruit).is(TreeBlocks.FIG_BUNCH.get())
                        && level.getBlockState(fruit).getValue(HangingFruit.STAGE) == HangingFruit.BARE && cow.getHealth() > 50.0F && cow.carried().isEmpty(),
                "not picked and eaten: " + level.getBlockState(fruit) + ", " + cow.about() + ", at " + helper.relativePos(cow.blockPosition())));
    }

    /** Still, a player is smelled; crouching then, patted; jumping, they give her a fright and she walks back, and lets them be. */
    @GameTest(template = "arena", timeoutTicks = 2000, skyAccess = true, batch = "elephantpats")
    public static void anElephantPatsWhoeverCrouchesAndBacksFromAJump(GameTestHelper helper) {
        TestClock.still(helper, 9.0);
        LeopardTortoiseTests.field(helper, 0, 0, 40, 40);
        AfricanElephantEntity cow = one(helper, 14, 20, false, Sex.FEMALE);
        ServerPlayer p = helper.makeMockServerPlayerInLevel();
        p.setGameMode(GameType.SURVIVAL);
        p.setInvulnerable(true);
        Vec3 at = Vec3.atBottomCenterOf(helper.absolutePos(new BlockPos(25, FEET, 20)));
        p.moveTo(at);
        p.setOnGround(true);
        double[] off = new double[1];
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(cow.doing() == AfricanElephantEntity.SNIFF, "not smelled: " + cow.about())).thenExecute(() -> p.setPose(Pose.CROUCHING))
                .thenWaitUntil(() -> {
                    p.setPose(Pose.CROUCHING);
                    helper.assertTrue(cow.doing() == AfricanElephantEntity.PAT, "not patted: " + cow.about());
                }).thenIdle(70).thenExecute(() -> {
                    off[0] = cow.position().distanceTo(at);
                    p.setPos(at.add(0, 0.5, 0));
                    p.setOnGround(false);
                }).thenWaitUntil(() -> helper.assertTrue(cow.doing() == AfricanElephantEntity.FLINCH, "no fright: " + cow.about())).thenExecute(() -> {
                    p.setPos(at);
                    p.setOnGround(true);
                }).thenIdle(60).thenExecute(() -> {
                    double back = cow.position().distanceTo(at) - off[0];
                    helper.assertTrue(back > 1.0 && back < 2.6, "walked back " + back);
                    p.discard();
                }).thenSucceed();
    }

    /** A cow of a feeding herd near a ripe doum palm shoves it; its nuts come down and she eats some off the ground. */
    @GameTest(template = "arena", timeoutTicks = 2400, skyAccess = true, batch = "elephantnuts")
    public static void anElephantShakesDoumNutsDownAndEatsThem(GameTestHelper helper) {
        TestClock.still(helper, 9.0);
        LeopardTortoiseTests.field(helper, 0, 0, 40, 40);
        ServerLevel level = helper.getLevel();
        BlockPos foot = helper.absolutePos(new BlockPos(20, FEET, 20));
        DoumShape.make(3, DoumShape.Age.byId("grown")).placed().setDown(level, foot);
        List<BlockPos> bunches = new ArrayList<>();
        for (BlockPos q : BlockPos.betweenClosed(foot.offset(-9, -1, -9), foot.offset(9, 25, 9))) {
            BlockState s = level.getBlockState(q);
            if (s.is(TreeBlocks.DOUM_NUT_BUNCH.get())) {
                level.setBlock(q, s.setValue(HangingFruit.STAGE, HangingFruit.RIPE), 2);
                bunches.add(q.immutable());
            } else if (s.is(TreeBlocks.FALLEN_DOUM_NUTS.get())) {
                level.removeBlock(q, false);
            }
        }
        helper.assertTrue(!bunches.isEmpty(), "a palm without nuts");
        AfricanElephantEntity cow = one(helper, 11, 20, false, Sex.FEMALE);
        cow.setHealth(50.0F);
        helper.succeedWhen(() -> helper.assertTrue(cow.getHealth() >= 52.0F && bunches.stream().anyMatch(q -> level.getBlockState(q).getValue(HangingFruit.STAGE) == HangingFruit.BARE),
                "no nuts shaken down and eaten: " + cow.about() + ", at " + helper.relativePos(cow.blockPosition())));
    }

    private static List<AfricanElephantEntity> near(GameTestHelper helper) {
        return new ArrayList<>(helper.getLevel().getEntitiesOfClass(AfricanElephantEntity.class, helper.getBounds().inflate(4.0), AfricanElephantEntity::isAlive));
    }

    private static AfricanElephantEntity one(GameTestHelper helper, int x, int z, boolean calf, Sex sex) {
        AfricanElephantEntity e = helper.spawn(SavannaEntities.AFRICAN_ELEPHANT.get(), new BlockPos(x, FEET, z));
        e.become(calf, sex, e.getRandom());
        e.setTusker(false);
        e.setHome(helper.absolutePos(new BlockPos(20, FEET, 20)));
        return e;
    }

    /** The same one, saved and loaded. */
    private static AfricanElephantEntity again(GameTestHelper helper, AfricanElephantEntity e) {
        CompoundTag saved = new CompoundTag();
        e.saveWithoutId(saved);
        AfricanElephantEntity loaded = SavannaEntities.AFRICAN_ELEPHANT.get().create(helper.getLevel());
        loaded.load(saved);
        return loaded;
    }
}
