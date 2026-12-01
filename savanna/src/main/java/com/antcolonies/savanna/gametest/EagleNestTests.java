package com.antcolonies.savanna.gametest;

import static com.antcolonies.savanna.gametest.MartialEagleTests.FEET;

import java.util.List;

import com.antcolonies.animal.AnimalLives;
import com.antcolonies.animal.EggClutchBlockEntity;
import com.antcolonies.animal.Sex;
import com.antcolonies.gametest.TestClock;
import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.animal.MartialEagleChickEntity;
import com.antcolonies.savanna.animal.MartialEagleEntity;
import com.antcolonies.savanna.block.EagleEggBlock;
import com.antcolonies.savanna.block.EagleNestBlock;
import com.antcolonies.savanna.registry.SavannaBlocks;
import com.antcolonies.savanna.registry.SavannaEntities;
import com.antcolonies.savanna.tree.TreeStage;
import com.antcolonies.savanna.worldgen.EagleNests;
import com.antcolonies.savanna.worldgen.TreePlacer;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The martial eagle's nest (2026-11-30, {@code docs/plans/eagle-nest.md}): a pair at a real umbrella thorn, where she comes
 * home under the crown along the nest's open side, lands on it and lays her egg; an egg that hatches when its time is up
 * and someone is near, its chick playing its hatching and leaving its shells; a chick that begs when a parent lands and
 * sleeps at night; a brancher that exercises its wings and, grown, fledges into an eagle that flies off for good. Each
 * test lays its own flat grass field (as {@link MartialEagleTests}) and keeps its own still clock.
 */
@GameTestHolder(SavannaMod.MODID)
@PrefixGameTestTemplate(false)
public class EagleNestTests {
    /** The test tree: a grown umbrella thorn whose nest is in its fork under the crown (the shape's own seed, my pick). */
    static final String TREE = "umbrella_thorn";
    static final long TREE_SEED = 3L;

    /**
     * The film's scene of her sitting on her egg (2026-11-30 evening, {@code tools/film/eagle_sitting_frames.film}): the
     * field, a bare snag at 32, 32 with a lined nest on its top and her egg in it, and her standing beside its middle
     * ("film-eagle", her own mind on), her mate held still on the ground.
     */
    public static void signUpFilms() {
        com.antcolonies.debug.FilmStages.signUp("eagle_sit", (level, corner) -> {
            MartialEagleTests.field(level, corner, 0, 0, 64, 64);
            BlockPos nest = MartialEagleTests.snag(level, corner, 32, 32).above();
            level.setBlock(nest, SavannaBlocks.EAGLE_EYRIE.get().defaultBlockState().setValue(EagleNestBlock.BUILD, EagleNestBlock.LINED),
                    Block.UPDATE_ALL);
            EagleEggBlock.lay(level, nest, SavannaEntities.MARTIAL_EAGLE.get());
            BlockPos foot = corner.offset(32, FEET, 32);
            MartialEagleEntity she = MartialEagleTests.eagle(level, corner, 32.5, nest.getY() - corner.getY() + 0.75, 32.5, foot, 0.0F);
            she.life().setUp(false, Sex.FEMALE, level.getRandom());
            she.life().setOwnSize(1.0F);
            she.nestForTests(nest);
            she.setCustomName(net.minecraft.network.chat.Component.literal("film-eagle"));
            MartialEagleEntity he = MartialEagleTests.eagle(level, corner, 8.5, FEET, 8.5, foot, 0.0F);
            he.led = true;
            he.setNoGravity(false);
            she.pairWith(he);
            return null;
        });
    }

    /** A grown eagle of this sex in the air at x, y, z (relative), its tree's foot its home, its nest this one. */
    private static MartialEagleEntity eagle(GameTestHelper helper, double x, double y, double z, BlockPos foot, BlockPos nest, Sex sex) {
        MartialEagleEntity e = MartialEagleTests.eagle(helper.getLevel(), helper.absolutePos(BlockPos.ZERO), x, y, z, foot, 0.0F);
        e.life().setUp(false, sex, helper.getLevel().getRandom());
        e.life().setOwnSize(1.0F);
        e.life().apply();
        e.nestForTests(nest);
        e.soarHeight = 24.0;                                // the game's (over the trees), not MartialEagleTests' low 8
        return e;
    }

    /** A real grown umbrella thorn at x, z (relative) on the field, and its nest (lined, empty) put in its fork. */
    private static BlockPos[] treeWithNest(GameTestHelper helper, int x, int z) {
        ServerLevel level = helper.getLevel();
        BlockPos foot = helper.absolutePos(new BlockPos(x, FEET, z));
        TreePlacer.Placed tree = TreePlacer.placed(TREE, TREE_SEED, 1.0, TreeStage.LIVING);
        TreePlacer.place(level, tree, foot, tree.box(foot), Block.UPDATE_CLIENTS);
        BlockPos nest = EagleNests.putEmpty(level, tree, foot, EagleNestBlock.LINED);
        helper.assertTrue(nest != null, "the test tree has no place for a nest");
        return new BlockPos[] {foot, nest};
    }

    /** A bare snag 8 blocks tall at x, z (relative) with a lined nest on its top (open all round). */
    private static BlockPos snagWithNest(GameTestHelper helper, int x, int z) {
        BlockPos top = MartialEagleTests.snag(helper.getLevel(), helper.absolutePos(BlockPos.ZERO), x, z);
        BlockPos nest = top.above();
        helper.getLevel().setBlock(nest, SavannaBlocks.EAGLE_EYRIE.get().defaultBlockState().setValue(EagleNestBlock.BUILD, EagleNestBlock.LINED),
                Block.UPDATE_ALL);
        return nest;
    }

    /** Whether its box is in a block. */
    private static boolean inBlock(MartialEagleEntity e) {
        return !e.level().noBlockCollision(e, e.getBoundingBox().deflate(0.05));
    }

    /** The blocks its box is in, for a test's message. */
    private static String blocksIn(MartialEagleEntity e) {
        StringBuilder out = new StringBuilder();
        net.minecraft.world.phys.AABB box = e.getBoundingBox().deflate(0.05);
        for (BlockPos p : BlockPos.betweenClosed(BlockPos.containing(box.minX, box.minY, box.minZ), BlockPos.containing(box.maxX, box.maxY, box.maxZ))) {
            BlockState s = e.level().getBlockState(p);
            if (!s.getCollisionShape(e.level(), p).isEmpty() && s.getCollisionShape(e.level(), p).bounds().move(p).intersects(box)) {
                out.append(' ').append(s.getBlock().getDescriptionId().replace("block.", "")).append('@').append(p.toShortString());
            }
        }
        return out.toString();
    }

    /**
     * Laying (9:00): a pair whose wait is over, both in the air 20 blocks off a real umbrella thorn; she keeps to her empty
     * lined nest in its fork, comes in under the crown along its open side (never in a block, the crown's leaves
     * included), lands on it, lays one egg there (low in the lined cup) and sits on it (2026-11-30 evening); both have
     * bred (their wait starts).
     */
    @GameTest(template = "arena", timeoutTicks = 2000, skyAccess = true)
    public static void sheComesHomeUnderTheCrownAndLaysInHerNest(GameTestHelper helper) {
        TestClock.still(helper, 9.0);
        MartialEagleTests.field(helper.getLevel(), helper.absolutePos(BlockPos.ZERO), 0, 0, 64, 64);
        BlockPos[] tree = treeWithNest(helper, 32, 32);
        BlockPos foot = tree[0], nest = tree[1];
        int nestY = nest.getY() - helper.absolutePos(BlockPos.ZERO).getY();
        MartialEagleEntity she = eagle(helper, 32.5, nestY + 14.0, 12.5, foot, nest, Sex.FEMALE);
        MartialEagleEntity he = eagle(helper, 12.5, nestY + 14.0, 32.5, foot, nest, Sex.MALE);
        she.pairWith(he);
        String[] bad = {""};
        int[] landedAt = {-1}, laidAt = {-1};
        helper.onEachTick(() -> {
            if (bad[0].isEmpty() && she.airborne() && inBlock(she)) {
                bad[0] = "in a block at t" + helper.getTick() + " (" + blocksIn(she) + "): " + she.about() + ", nest " + nest.toShortString();
            }
            if (landedAt[0] < 0 && "PERCHED".equals(she.phaseForTests()) && she.position().distanceTo(Vec3.atBottomCenterOf(nest)) < 1.0) {
                landedAt[0] = (int) helper.getTick();
            }
            if (laidAt[0] < 0 && EagleEggBlock.egg(helper.getLevel(), nest)) {
                laidAt[0] = (int) helper.getTick();
            }
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(bad[0].isEmpty(), "she flew " + bad[0]);
            helper.assertTrue(landedAt[0] >= 0, "she never landed on her nest: " + she.about() + ", nest " + nest.toShortString());
            helper.assertTrue(laidAt[0] >= landedAt[0], "no egg in her nest: " + she.about());
            helper.assertTrue(helper.getTick() >= laidAt[0] + 200, "not 10 s on her egg yet");
            BlockState egg = helper.getLevel().getBlockState(nest.above());
            helper.assertTrue(egg.getValue(EagleEggBlock.LOOK) == EagleEggBlock.Look.SINGLE && egg.getValue(EagleEggBlock.LOW),
                    "her egg is " + egg + ", not one egg low in the lined cup");
            helper.assertTrue(helper.getLevel().getBlockEntity(nest.above()) instanceof EggClutchBlockEntity c
                    && c.motherKind() == SavannaEntities.MARTIAL_EAGLE.get() && c.count() == 1, "her egg's clutch is not one martial eagle egg");
            helper.assertTrue(she.keepsNestForTests() && "PERCHED".equals(she.phaseForTests())
                    && she.position().distanceTo(Vec3.atBottomCenterOf(nest)) < 1.0, "she left her egg: " + she.about());
            helper.assertTrue(she.sitting(), "she is not sitting on her egg: " + she.about());
            helper.assertTrue(she.life().restLeft() > 0 && he.life().restLeft() > 0, "the pair has not bred (its wait not started)");
            SavannaMod.LOGGER.info("[eagle] laying: landed on her nest at t{}, laid at t{}", landedAt[0], laidAt[0]);
        });
    }

    /**
     * Hatching (9:00): an egg in a lined nest shows its crack late in its time (pipping) and hatches only once its time is
     * up and someone is near; its chick comes out where it lay, plays its hatching (6.8 s) and then leaves the shells in
     * the cup, standing on the nest's floor, a hatchling, moved out of its shells' way to the cup's north or south side.
     */
    @GameTest(template = "arena", timeoutTicks = 400, skyAccess = true)
    public static void anEggPipsThenHatchesIntoAChickThatLeavesItsShells(GameTestHelper helper) {
        TestClock.still(helper, 9.0);
        ServerLevel level = helper.getLevel();
        MartialEagleTests.field(level, helper.absolutePos(BlockPos.ZERO), 24, 24, 40, 40);
        BlockPos nest = snagWithNest(helper, 32, 32), at = nest.above();
        helper.assertTrue(EagleEggBlock.lay(level, nest, SavannaEntities.MARTIAL_EAGLE.get()), "no egg laid in a lined nest");
        long hatch = AnimalLives.get(SavannaEntities.MARTIAL_EAGLE.get()).hatchTicks();
        try {
            age(level, at, hatch / 2);
            tick(level, at);
            helper.assertTrue(look(level, at) == EagleEggBlock.Look.SINGLE, "an egg half its time old is " + look(level, at));
            age(level, at, (long) (hatch * 0.85));
            tick(level, at);
            helper.assertTrue(look(level, at) == EagleEggBlock.Look.PIPPING, "an egg late in its time does not show its crack: " + look(level, at));
            age(level, at, hatch);
            com.antcolonies.colony.Watchers.setPretend(List.of());
            tick(level, at);
            helper.assertTrue(look(level, at) == EagleEggBlock.Look.PIPPING, "an egg hatched with nobody near");
            com.antcolonies.colony.Watchers.setPretend(List.of(Vec3.atCenterOf(at)));
            tick(level, at);
        } finally {
            com.antcolonies.colony.Watchers.setPretend(List.of());
        }
        helper.assertTrue(!level.getBlockState(at).is(SavannaBlocks.EAGLE_EGG.get()), "an egg old enough and watched did not hatch");
        List<MartialEagleChickEntity> chicks = level.getEntitiesOfClass(MartialEagleChickEntity.class, new AABB(at).inflate(1.5));
        helper.assertTrue(chicks.size() == 1, chicks.size() + " chicks from one egg");
        MartialEagleChickEntity chick = chicks.get(0);
        helper.assertTrue(chick.doing() == MartialEagleChickEntity.HATCH && !chick.brancher() && chick.life().age() == 0,
                "the new chick is " + chick.about());
        long hatchedAt = helper.getTick();
        int[] hatchingFor = {0};
        helper.onEachTick(() -> {
            if (chick.doing() == MartialEagleChickEntity.HATCH) {
                hatchingFor[0]++;
            }
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(chick.doing() == MartialEagleChickEntity.IDLE, "still " + chick.about());
            helper.assertTrue(hatchingFor[0] >= 136, "its hatching played " + hatchingFor[0] + " ticks, not its clip's 136");
            BlockState shells = level.getBlockState(at);
            helper.assertTrue(shells.is(SavannaBlocks.EAGLE_EGG.get()) && shells.getValue(EagleEggBlock.LOOK) == EagleEggBlock.Look.HATCHED
                    && shells.getValue(EagleEggBlock.LOW), "no shells left low in the cup: " + shells);
            double floor = nest.getY() + EagleNestBlock.floor(level.getBlockState(nest));
            helper.assertTrue(Math.abs(chick.getY() - floor) < 0.05, "the chick stands " + (chick.getY() - floor) + " over the nest's floor: " + chick.about());
            double aside = Math.hypot(chick.getX() - at.getX() - 0.5, chick.getZ() - at.getZ() - 0.5);
            helper.assertTrue(Math.abs(aside - 0.3) < 0.02 && Math.abs(chick.getX() - at.getX() - 0.5) < 0.02,
                    "the chick sits " + aside + " off the cup's middle, not 0.3 to the north or south out of its shells' way: " + chick.about());
            SavannaMod.LOGGER.info("[eagle] hatching: {} ticks of hatching, idle by t{}", hatchingFor[0], helper.getTick() - hatchedAt);
        });
    }

    private static void age(ServerLevel level, BlockPos at, long ticks) {
        EggClutchBlockEntity clutch = (EggClutchBlockEntity) level.getBlockEntity(at);
        clutch.lay(clutch.motherKind(), clutch.count(), level.getGameTime() - ticks);
    }

    private static void tick(ServerLevel level, BlockPos at) {
        level.getBlockState(at).randomTick(level, at, level.random);
    }

    private static EagleEggBlock.Look look(ServerLevel level, BlockPos at) {
        BlockState s = level.getBlockState(at);
        return s.is(SavannaBlocks.EAGLE_EGG.get()) ? s.getValue(EagleEggBlock.LOOK) : null;
    }

    /**
     * Begging and sleeping (9:00, then 20:00): a hatchling alone in its nest sits quiet; its mother flies in and lands
     * beside it, and it begs (its head up, calling) for 8 s, then sits quiet again; at night it sleeps.
     */
    @GameTest(template = "arena", timeoutTicks = 1400, skyAccess = true)
    public static void aChickBegsWhenItsMotherLandsAndSleepsAtNight(GameTestHelper helper) {
        TestClock clock = TestClock.still(helper, 9.0);
        ServerLevel level = helper.getLevel();
        MartialEagleTests.field(level, helper.absolutePos(BlockPos.ZERO), 0, 0, 64, 64);
        BlockPos nest = snagWithNest(helper, 32, 32);
        MartialEagleChickEntity chick = MartialEagleChickEntity.setDown(level, nest, 0, level.getRandom());
        BlockPos foot = helper.absolutePos(new BlockPos(32, FEET, 32));
        MartialEagleEntity[] mother = {null};
        int[] landedAt = {-1}, begFrom = {-1}, begTo = {-1}, nightAt = {-1};
        String[] bad = {""};
        helper.onEachTick(() -> {
            long t = helper.getTick();
            if (t == 40) {
                helper.assertTrue(chick.doing() == MartialEagleChickEntity.IDLE, "alone by day the chick is " + chick.about());
                mother[0] = eagle(helper, 32.5, FEET + 16.0, 14.5, foot, nest, Sex.FEMALE);
            }
            MartialEagleEntity m = mother[0];
            if (m == null) {
                return;
            }
            if (bad[0].isEmpty() && m.airborne() && inBlock(m)) {
                bad[0] = "in a block at t" + t + " (" + blocksIn(m) + "): " + m.about();
            }
            if (landedAt[0] < 0 && !m.airborne() && m.position().distanceTo(Vec3.atBottomCenterOf(nest)) < 1.0) {
                landedAt[0] = (int) t;
            }
            if (begFrom[0] < 0 && chick.doing() == MartialEagleChickEntity.BEG) {
                begFrom[0] = (int) t;
            }
            if (begFrom[0] >= 0 && begTo[0] < 0 && chick.doing() != MartialEagleChickEntity.BEG) {
                begTo[0] = (int) t;
                clock.skipTo(20.0);                         // the evening: she roosts on it, it sleeps
                nightAt[0] = (int) t;
            }
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(bad[0].isEmpty(), "she flew " + bad[0]);
            helper.assertTrue(landedAt[0] > 0, "the mother never landed on the nest: " + (mother[0] == null ? "none" : mother[0].about()));
            helper.assertTrue(begFrom[0] >= landedAt[0] && begFrom[0] <= landedAt[0] + 20,
                    "the chick began to beg at t" + begFrom[0] + ", its mother landed at t" + landedAt[0]);
            helper.assertTrue(begTo[0] - begFrom[0] >= 150 && begTo[0] - begFrom[0] <= 175, "it begged " + (begTo[0] - begFrom[0]) + " ticks, not 8 s");
            helper.assertTrue(helper.getTick() >= nightAt[0] + 20 && chick.doing() == MartialEagleChickEntity.SLEEP,
                    "at night the chick is " + chick.about());
        });
    }

    /**
     * Sitting on her egg (9:00, 2026-11-30 evening; Neon's clips): a female on her lined nest on a bare snag with her egg
     * in it sits down on it (over its middle), broods, turns it when a turn is due and broods again; she gets up when it
     * pips (to watch it hatch, beside its middle, still on her nest), sits again on a whole egg, and a player too near
     * gets her up off it before she flies.
     */
    @GameTest(template = "arena", timeoutTicks = 1200, skyAccess = true)
    public static void sheSitsOnHerEggTurnsItAndStandsUpToGo(GameTestHelper helper) {
        TestClock.still(helper, 9.0);
        ServerLevel level = helper.getLevel();
        MartialEagleTests.field(level, helper.absolutePos(BlockPos.ZERO), 0, 0, 64, 64);
        BlockPos nest = snagWithNest(helper, 32, 32);
        helper.assertTrue(EagleEggBlock.lay(level, nest, SavannaEntities.MARTIAL_EAGLE.get()), "no egg laid in the test nest");
        int nestY = nest.getY() - helper.absolutePos(BlockPos.ZERO).getY();
        BlockPos foot = helper.absolutePos(new BlockPos(32, FEET, 32));
        MartialEagleEntity she = eagle(helper, 32.5, nestY + 0.75, 32.5, foot, nest, Sex.FEMALE);
        MartialEagleEntity he = eagle(helper, 8.5, FEET, 8.5, foot, nest, Sex.MALE);
        he.led = true;
        he.setNoGravity(false);
        she.pairWith(he);
        Vec3 middle = new Vec3(nest.getX() + 0.5, nest.getY() + 0.75, nest.getZ() + 0.5);
        int[] sat = {-1}, turned = {-1}, pipped = {-1}, stood = {-1}, resat = {-1}, flushed = {-1}, flew = {-1};
        boolean[] turning = {false}, upFirst = {false};
        String[] bad = {""};
        ServerPlayer[] player = {null};
        helper.onEachTick(() -> {
            int t = (int) helper.getTick();
            byte d = she.doing();
            boolean onEgg = she.position().distanceTo(middle) < 0.05;
            if (bad[0].isEmpty() && d == MartialEagleEntity.INCUBATE && !onEgg) {
                bad[0] = "brooding off her egg's middle at t" + t + ": " + she.about();
            }
            if (sat[0] < 0 && d == MartialEagleEntity.INCUBATE) {
                sat[0] = t;
            }
            if (sat[0] > 0 && turned[0] < 0) {
                if (t == sat[0] + 20) {
                    she.turnEggNowForTests();
                }
                turning[0] |= d == MartialEagleEntity.EGG_TURN;
                if (turning[0] && d == MartialEagleEntity.INCUBATE) {
                    turned[0] = t;
                }
            }
            if (turned[0] > 0 && pipped[0] < 0 && t == turned[0] + 20) {
                pipped[0] = t;
                level.setBlock(nest.above(), level.getBlockState(nest.above()).setValue(EagleEggBlock.LOOK, EagleEggBlock.Look.PIPPING), Block.UPDATE_ALL);
            }
            if (pipped[0] > 0 && stood[0] < 0 && d == MartialEagleEntity.PERCH && !she.airborne()) {
                stood[0] = t;
                helper.assertTrue(she.position().distanceTo(middle) > 0.3 && she.position().distanceTo(middle) < 0.6,
                        "she stood up off her pipping egg but not beside its middle: " + she.about());
                level.setBlock(nest.above(), level.getBlockState(nest.above()).setValue(EagleEggBlock.LOOK, EagleEggBlock.Look.SINGLE), Block.UPDATE_ALL);
            }
            if (stood[0] > 0 && resat[0] < 0 && d == MartialEagleEntity.INCUBATE) {
                resat[0] = t;
            }
            if (resat[0] > 0 && flushed[0] < 0 && t == resat[0] + 20) {
                flushed[0] = t;
                player[0] = helper.makeMockServerPlayerInLevel();
                player[0].moveTo(she.getX() + 4.0, she.getY(), she.getZ(), 90.0F, 0.0F);
            }
            if (flushed[0] > 0 && flew[0] < 0) {
                upFirst[0] |= d == MartialEagleEntity.STAND_UP;
                if (she.airborne()) {
                    flew[0] = t;
                }
            }
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(bad[0].isEmpty(), "she was " + bad[0]);
            helper.assertTrue(sat[0] > 0, "she never sat on her egg: " + she.about());
            helper.assertTrue(turned[0] > 0, "she never turned her egg (or never brooded after): " + she.about());
            helper.assertTrue(stood[0] > 0, "she did not get up off her pipping egg: " + she.about());
            helper.assertTrue(resat[0] > 0, "she did not sit again on her whole egg: " + she.about());
            helper.assertTrue(flew[0] > 0, "a player 4 blocks off did not flush her: " + she.about());
            helper.assertTrue(upFirst[0], "she flew off her egg without standing up first");
            SavannaMod.LOGGER.info("[eagle] sitting: sat at t{}, turned by t{}, up off the pipping egg at t{}, sat again at t{}, flew at t{}",
                    sat[0], turned[0], stood[0], resat[0], flew[0]);
        });
    }

    /**
     * Fledging (9:00): a brancher a little short of grown (its brancher look) in its nest in a real umbrella thorn's fork
     * exercises its wings now and then; grown, it becomes a pale young eagle of its sex (a teen of its life, stage 3,
     * 2026-11-30 evening) that stays at home on its nest, its mother not laying while it is there (she would otherwise:
     * ready, her mate alive); its days at home over, it takes off from the nest out under the crown along the nest's open
     * side (never in a block), flies off for good, gone once nobody is near, and its mother may lay again.
     */
    @GameTest(template = "arena", timeoutTicks = 1700, skyAccess = true)
    public static void aBrancherFlapsAndFledgesIntoAnEagleThatLeaves(GameTestHelper helper) {
        TestClock.still(helper, 9.0);
        ServerLevel level = helper.getLevel();
        MartialEagleTests.field(level, helper.absolutePos(BlockPos.ZERO), 0, 0, 64, 64);
        BlockPos nest = treeWithNest(helper, 32, 32)[1];
        int grown = AnimalLives.get(SavannaEntities.MARTIAL_EAGLE_CHICK.get()).grownAge();
        MartialEagleChickEntity chick = MartialEagleChickEntity.setDown(level, nest, grown - 700, level.getRandom());
        // its parents, held still on the ground at the field's edge (led: their minds off): she is ready to lay
        MartialEagleEntity mother = MartialEagleTests.eagle(level, helper.absolutePos(BlockPos.ZERO), 4.5, FEET, 4.5, nest, 0.0F);
        mother.life().setUp(false, Sex.FEMALE, level.getRandom());
        MartialEagleEntity father = MartialEagleTests.eagle(level, helper.absolutePos(BlockPos.ZERO), 6.5, FEET, 4.5, nest, 0.0F);
        for (MartialEagleEntity parent : List.of(mother, father)) {
            parent.led = true;
            parent.setNoGravity(false);
            parent.nestForTests(nest);
        }
        mother.pairWith(father);
        ServerPlayer p = helper.makeMockServerPlayerInLevel();
        Vec3 far = helper.absoluteVec(new Vec3(32.5 + 40.0, FEET, 32.5));
        p.moveTo(far.x, far.y, far.z, 90.0F, 0.0F);
        Sex sex = chick.life().sex();
        boolean[] flapped = {false}, settled = {false}, heldBack = {false}, laysAgain = {false};
        MartialEagleEntity[] young = {null};
        int[] fledgedAt = {-1}, leftAt = {-1}, goneAt = {-1};
        double[] out = {0};
        String[] bad = {""};
        helper.onEachTick(() -> {
            long t = helper.getTick();
            helper.assertTrue(t > 5 || chick.brancher(), "a chick 700 ticks short of grown is not a brancher: " + chick.about());
            flapped[0] |= chick.isAlive() && chick.doing() == MartialEagleChickEntity.FLAP;
            if (young[0] == null && chick.isRemoved()) {
                fledgedAt[0] = (int) t;
                List<MartialEagleEntity> found = level.getEntitiesOfClass(MartialEagleEntity.class, new AABB(nest).inflate(4.0), MartialEagleEntity::young);
                helper.assertTrue(found.size() == 1, found.size() + " young eagles fledged from one chick");
                young[0] = found.get(0);
            }
            MartialEagleEntity y = young[0];
            if (y == null) {
                return;
            }
            if (bad[0].isEmpty() && !y.isRemoved() && y.airborne() && inBlock(y)) {
                bad[0] = "in a block at t" + t + " (" + blocksIn(y) + "): " + y.about() + ", nest " + nest.toShortString();
            }
            if (t == fledgedAt[0] + 60) {
                // at home: perched on its nest, not leaving; its mother, ready, does not lay while it is there
                settled[0] = !y.leaving() && "PERCHED".equals(y.phaseForTests())
                        && Math.hypot(y.getX() - nest.getX() - 0.5, y.getZ() - nest.getZ() - 0.5) < 0.6;
                heldBack[0] = !mother.keepsNestForTests();
                y.life().setAge(MartialEagleEntity.HOME_TICKS - 20);   // its days at home almost over
            }
            if (leftAt[0] < 0 && y.leaving()) {
                leftAt[0] = (int) t;
            }
            if (leftAt[0] > 0 && goneAt[0] < 0) {
                out[0] = Math.max(out[0], Math.hypot(y.getX() - nest.getX() - 0.5, y.getZ() - nest.getZ() - 0.5));
                if (t == leftAt[0] + 40) {
                    laysAgain[0] = mother.keepsNestForTests();
                }
                if (t == leftAt[0] + 200) {
                    level.getServer().getPlayerList().remove(p);   // nobody near now: it goes
                }
                if (y.isRemoved()) {
                    goneAt[0] = (int) t;
                }
            }
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(flapped[0], "the brancher never exercised its wings");
            helper.assertTrue(fledgedAt[0] > 0, "it never fledged: " + chick.about());
            helper.assertTrue(bad[0].isEmpty(), "the young eagle flew " + bad[0]);
            MartialEagleEntity y = young[0];
            helper.assertTrue(y.life().sex() == sex && y.young(), "it fledged into a " + y.life().sex() + " " + y.life().stage());
            helper.assertTrue(settled[0], "the young eagle was not perched on its nest 3 s after fledging");
            helper.assertTrue(heldBack[0], "its mother would lay with her young still at home");
            helper.assertTrue(leftAt[0] > 0, "the young eagle never left home: " + y.about());
            helper.assertTrue(laysAgain[0], "its mother would not lay with her young gone");
            helper.assertTrue(out[0] > 8.0, "the young eagle went only " + out[0] + " blocks from its nest in 10 s");
            helper.assertTrue(goneAt[0] > leftAt[0] + 200, "the young eagle is still here with nobody near: " + y.about());
            SavannaMod.LOGGER.info("[eagle] fledging: fledged at t{}, left at t{}, {} blocks off in 10 s, gone at t{}", fledgedAt[0],
                    leftAt[0], out[0], goneAt[0]);
        });
    }
}
