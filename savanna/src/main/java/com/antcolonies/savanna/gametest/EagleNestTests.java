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
import com.antcolonies.savanna.animal.ScrubHareEntity;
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
    /**
     * The test tree: a grown umbrella thorn whose nest is in its fork under the crown (the shape's own seed, my pick); Neon's
     * new one since the acacias remake's step 8, its reference tree A 1 (the nest finder finds a nest on every reference tree).
     */
    static final String TREE = "umbrella_thorn_v2";
    static final long TREE_SEED = com.antcolonies.savanna.tree.acacia.AcaciaPlacer.gameSeed(TreePlacer.kind(TREE), 'A', 1);

    /**
     * The film's scene of her sitting on her egg (2026-11-30 evening, {@code tools/film/eagle_sitting_frames.film}): the
     * field, a bare snag at 32, 32 with a lined nest on its top and her egg in it, and her standing beside its middle
     * ("film-eagle", her own mind on), her mate held still on the ground.
     */
    public static void signUpFilms() {
        signUpFoodFilm();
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
        // building (2026-11-30 night, tools/film/eagle_building_frames.film): a bare snag at 32, 32 with a half-built nest on
        // its top (step 10, its next load a stick; or step 24, its next dry grass), the load lying 10 blocks east in the
        // open, and her over the nest with her own mind on ("film-eagle"), her mate held still on the ground
        for (boolean grass : new boolean[] {false, true}) {
            com.antcolonies.debug.FilmStages.signUp(grass ? "eagle_build_grass" : "eagle_build_stick", (level, corner) -> {
                MartialEagleTests.field(level, corner, 0, 0, 64, 64);
                BlockPos nest = MartialEagleTests.snag(level, corner, 32, 32).above();
                level.setBlock(nest, SavannaBlocks.EAGLE_EYRIE.get().defaultBlockState().setValue(EagleNestBlock.BUILD, grass ? 24 : 10),
                        Block.UPDATE_ALL);
                BlockPos load = corner.offset(42, FEET, 32);
                level.setBlock(load, grass ? SavannaBlocks.DRY_GRASS.get().defaultBlockState()
                        : com.antcolonies.savanna.block.EagleStickBlock.lying(SavannaBlocks.EAGLE_STICK.get(),
                                com.antcolonies.savanna.block.EagleStickBlock.Look.FORK, net.minecraft.core.Direction.NORTH), Block.UPDATE_ALL);
                BlockPos foot = corner.offset(32, FEET, 32);
                MartialEagleEntity she = MartialEagleTests.eagle(level, corner, 32.5, nest.getY() - corner.getY() + 6.0, 26.5, foot, 0.0F);
                she.life().setUp(false, Sex.FEMALE, level.getRandom());
                she.life().setOwnSize(1.0F);
                she.nestForTests(nest);
                she.range = 20.0;
                she.soarHeight = 12.0;
                she.setCustomName(net.minecraft.network.chat.Component.literal("film-eagle"));
                MartialEagleEntity he = MartialEagleTests.eagle(level, corner, 8.5, FEET, 8.5, foot, 0.0F);
                he.led = true;
                he.setNoGravity(false);
                she.pairWith(he);
                return null;
            });
        }
    }

    /**
     * Food for the chick (2026-12-01, {@code tools/film/eagle_chick_food_frames.film}): the scene of the test
     * {@link #heBringsAHareHomeAndSheFeedsTheChick}: a real umbrella thorn at 20, 32 with a chick in its lined nest, her
     * (fed, "film-mother") flying in from the south, him ("film-eagle") on a hare he has just killed out on the field
     * at 50, 32, both with their own minds on.
     */
    static void signUpFoodFilm() {
        com.antcolonies.debug.FilmStages.signUp("eagle_food", (level, corner) -> {
            MartialEagleTests.field(level, corner, 0, 0, 64, 64);
            BlockPos foot = corner.offset(20, FEET, 32);
            TreePlacer.Placed tree = TreePlacer.placed(TREE, TREE_SEED, 1.0, TreeStage.LIVING);
            TreePlacer.place(level, tree, foot, tree.box(foot), Block.UPDATE_CLIENTS);
            BlockPos nest = EagleNests.putEmpty(level, tree, foot, EagleNestBlock.LINED);
            if (nest == null) {
                return null;
            }
            MartialEagleChickEntity.setDown(level, nest, 0, level.getRandom());
            ScrubHareEntity hare = MartialEagleTests.grazingHare(level, corner, 50, 32, -90.0F);
            int nestY = nest.getY() - corner.getY();
            MartialEagleEntity she = MartialEagleTests.eagle(level, corner, 24.5, nestY + 14.0, 12.5, foot, 0.0F);
            she.life().setUp(false, Sex.FEMALE, level.getRandom());
            she.life().setOwnSize(1.0F);
            she.life().apply();
            MartialEagleEntity he = MartialEagleTests.eagle(level, corner, 50.5, FEET, 32.5, foot, -90.0F);   // (over it, as his swoop leaves him)
            he.setNoGravity(false);
            for (MartialEagleEntity e : List.of(she, he)) {
                e.nestForTests(nest);
                e.soarHeight = 24.0;
                e.range = BUILD_RANGE;
            }
            she.pairWith(he);
            she.fedForTests();
            she.setCustomName(net.minecraft.network.chat.Component.literal("film-mother"));
            he.setCustomName(net.minecraft.network.chat.Component.literal("film-eagle"));
            he.killForTests(hare);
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
        return treeWithNest(helper, x, z, EagleNestBlock.LINED);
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
     * The ground sticks (2026-11-30 night, step 4): round a grown umbrella thorn new land lays 3 to 6 small dead sticks,
     * out to past its crown's edge, and the tree drops more day by day, through its crown to the ground (never on its
     * leaves); some lie under open sky (where an eagle can take one); a stick needs ground under it, breaks into a stick,
     * and is termite food as much as a dry grass tuft (not rich: no feeding galleries or raids for it).
     */
    @GameTest(template = "arena", timeoutTicks = 100, skyAccess = true)
    public static void sticksLieRoundAGrownAcaciaAndAreTermiteFood(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        MartialEagleTests.field(level, helper.absolutePos(BlockPos.ZERO), 0, 0, 64, 64);
        BlockPos foot = helper.absolutePos(new BlockPos(32, FEET, 32));
        TreePlacer.Placed tree = TreePlacer.placed(TREE, TREE_SEED, 1.0, TreeStage.LIVING);
        TreePlacer.place(level, tree, foot, tree.box(foot), Block.UPDATE_CLIENTS);
        double trunk = TreePlacer.kind(TREE).trunk().radius();
        com.antcolonies.savanna.tree.GroundSticks.lay(level, TREE, 1.0, tree, foot,
                net.minecraft.world.level.levelgen.structure.BoundingBox.fromCorners(foot.offset(-40, -4, -40), foot.offset(40, 4, 40)),
                (x, z) -> foot.getY(), trunk);
        int laid = com.antcolonies.savanna.tree.GroundSticks.lyingRound(level, foot, tree);
        helper.assertTrue(laid >= 3 && laid <= 6, laid + " sticks laid round the tree, not 3 to 6");
        java.util.Random dice = new java.util.Random(7);
        for (int i = 0; i < 10; i++) {
            helper.assertTrue(com.antcolonies.savanna.tree.GroundSticks.drop(level, foot, tree, dice, trunk), "the tree dropped no stick on try " + i);
        }
        List<BlockPos> sticks = new java.util.ArrayList<>();
        for (BlockPos p : BlockPos.betweenClosed(foot.offset(-40, -1, -40), foot.offset(40, 30, 40))) {
            if (level.getBlockState(p).getBlock() instanceof com.antcolonies.savanna.block.EagleStickBlock) {
                sticks.add(p.immutable());
            }
        }
        helper.assertTrue(sticks.size() == laid + 10, sticks.size() + " sticks lie round it, not " + (laid + 10));
        int open = 0;
        for (BlockPos p : sticks) {
            helper.assertTrue(p.getY() == foot.getY(), "a stick lies at " + p.toShortString() + ", not on the ground (" + foot.getY() + ")");
            open += level.canSeeSky(p) ? 1 : 0;
        }
        helper.assertTrue(open > 0, "no stick lies under open sky (an eagle could take none)");
        BlockPos first = sticks.get(0);
        level.setBlock(first.below(), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        helper.assertTrue(level.getBlockState(first).isAir(), "a stick with no ground under it stayed: " + level.getBlockState(first));
        BlockPos second = sticks.get(1);
        level.destroyBlock(second, true);
        helper.assertTrue(!level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, new AABB(second).inflate(1.5),
                it -> it.getItem().is(net.minecraft.world.item.Items.STICK)).isEmpty(), "a broken stick dropped no stick");
        var food = com.antcolonies.species.SpeciesProfiles.get(com.antcolonies.savanna.SavannaSpecies.MACROTERMES).food();
        var plant = food.plantFor(level.getBlockState(sticks.get(2)));
        var tuft = food.plantFor(SavannaBlocks.DRY_GRASS.get().defaultBlockState());
        helper.assertTrue(plant != null && plant.pieces() == tuft.pieces() && !plant.rich(),
                "a stick is not small termite food like a dry grass tuft: " + plant);
        helper.succeed();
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
        she.relinedForTests(true);                          // (her fresh lining brought: the relining is its own test)
        he.toppedUpForTests(true);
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
     * New land's pairs (review R13-1, 2026-12-03): world making saves an eagle the moment it is added
     * ({@code ProtoChunk.addEntity}), so the pair is made, paired and set before either is added. Each eagle laid is saved
     * as it is handed over, as the land does, and loaded again: each names the other as its mate, and a pair whose nest
     * holds an egg or a chick has bred (its wait started). Added first (as before the fix), neither knew its mate and
     * the pair never laid.
     */
    @GameTest(template = "arena", timeoutTicks = 20)
    public static void newLandPairsAreSavedKnowingTheirMate(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos corner = helper.absolutePos(BlockPos.ZERO);
        int pairs = 0, bred = 0;
        for (int i = 0; i < 96 && pairs < 8; i++) {
            BlockPos foot = corner.offset(i % 12 * 5, FEET, i / 12 * 5);
            if (!com.antcolonies.savanna.worldgen.EagleHomes.hasEagle(foot)) {
                continue;
            }
            List<net.minecraft.nbt.CompoundTag> saved = new java.util.ArrayList<>();
            com.antcolonies.savanna.worldgen.EagleHomes.layForTests(level, foot,
                    net.minecraft.world.level.levelgen.structure.BoundingBox.fromCorners(foot, foot), foot.above(12), e -> {
                        net.minecraft.nbt.CompoundTag tag = new net.minecraft.nbt.CompoundTag();
                        e.save(tag);                        // (as the land being made does when an entity is added)
                        saved.add(tag);
                    });
            helper.assertTrue(saved.size() == 2, saved.size() + " eagles laid at a nest tree, not a pair");
            MartialEagleEntity a = (MartialEagleEntity) net.minecraft.world.entity.EntityType.create(saved.get(0), level).orElseThrow();
            MartialEagleEntity b = (MartialEagleEntity) net.minecraft.world.entity.EntityType.create(saved.get(1), level).orElseThrow();
            helper.assertTrue(b.getUUID().equals(a.mateForTests()) && a.getUUID().equals(b.mateForTests()),
                    "a new-land pair was saved not knowing its mate: " + a.mateForTests() + " / " + b.mateForTests());
            boolean shouldHave = com.antcolonies.savanna.worldgen.EagleHomes.bredForTests(foot);
            helper.assertTrue(a.life().restLeft() > 0 == shouldHave && b.life().restLeft() > 0 == shouldHave,
                    "a new-land pair " + (shouldHave ? "with an egg or chick was saved not having bred" : "with an empty nest was saved having bred"));
            pairs++;
            bred += shouldHave ? 1 : 0;
        }
        helper.assertTrue(pairs >= 4, "only " + pairs + " nest trees with eagles found to lay");
        SavannaMod.LOGGER.info("[eagle] new-land pairs: {} laid and saved, {} of them having bred", pairs, bred);
        helper.succeed();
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
        mother.relinedForTests(true);                       // (ready to lay but for her young at home)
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
    /** A real grown umbrella thorn at x, z (relative) on the field, its nest built this far put in its fork. */
    private static BlockPos[] treeWithNest(GameTestHelper helper, int x, int z, int build) {
        ServerLevel level = helper.getLevel();
        BlockPos foot = helper.absolutePos(new BlockPos(x, FEET, z));
        TreePlacer.Placed tree = TreePlacer.placed(TREE, TREE_SEED, 1.0, TreeStage.LIVING);
        TreePlacer.place(level, tree, foot, tree.box(foot), Block.UPDATE_CLIENTS);
        BlockPos nest = EagleNests.putEmpty(level, tree, foot, build);
        helper.assertTrue(nest != null, "the test tree has no place for a nest");
        return new BlockPos[] {foot, nest};
    }

    /** Ground sticks out on the open field (relative x, z pairs), under the sky. */
    private static List<BlockPos> sticksAt(GameTestHelper helper, int... xz) {
        List<BlockPos> out = new java.util.ArrayList<>();
        for (int i = 0; i + 1 < xz.length; i += 2) {
            BlockPos at = helper.absolutePos(new BlockPos(xz[i], FEET, xz[i + 1]));
            helper.getLevel().setBlock(at, com.antcolonies.savanna.block.EagleStickBlock.lying(SavannaBlocks.EAGLE_STICK.get(),
                    com.antcolonies.savanna.block.EagleStickBlock.Look.values()[i / 2 % 4], net.minecraft.core.Direction.NORTH), Block.UPDATE_ALL);
            out.add(at);
        }
        return out;
    }

    /** Dry grass tufts out on the open field (relative x, z pairs). */
    private static List<BlockPos> tuftsAt(GameTestHelper helper, int... xz) {
        List<BlockPos> out = new java.util.ArrayList<>();
        for (int i = 0; i + 1 < xz.length; i += 2) {
            BlockPos at = helper.absolutePos(new BlockPos(xz[i], FEET, xz[i + 1]));
            helper.getLevel().setBlock(at, SavannaBlocks.DRY_GRASS.get().defaultBlockState(), Block.UPDATE_ALL);
            out.add(at);
        }
        return out;
    }

    private static int build(ServerLevel level, BlockPos nest) {
        BlockState s = level.getBlockState(nest);
        return s.getBlock() instanceof EagleNestBlock ? s.getValue(EagleNestBlock.BUILD) : 0;
    }

    /** The building pair's range: its own field only (never another test's sticks or grass). */
    static final double BUILD_RANGE = 34.0;

    /**
     * Building (9:00, 2026-11-30 night, step 5): a pair whose nest in a real umbrella thorn's fork is half built (step 10)
     * fetch the next sticks from the open field, each a different step: drop down by one, pick it up (gone from the
     * ground), fly home with it in the beak (never in a block, the crown's leaves included), and work it into the nest,
     * which grows a step for each.
     */
    @GameTest(template = "arena", timeoutTicks = 3000, skyAccess = true)
    public static void thePairBuildsTheirNestStickByStick(GameTestHelper helper) {
        TestClock.still(helper, 9.0);
        ServerLevel level = helper.getLevel();
        MartialEagleTests.field(level, helper.absolutePos(BlockPos.ZERO), 0, 0, 64, 64);
        BlockPos[] tree = treeWithNest(helper, 32, 32, 10);
        BlockPos foot = tree[0], nest = tree[1];
        List<BlockPos> sticks = sticksAt(helper, 10, 10, 54, 10, 10, 54, 54, 54, 32, 6, 6, 32);
        int nestY = nest.getY() - helper.absolutePos(BlockPos.ZERO).getY();
        MartialEagleEntity she = eagle(helper, 32.5, nestY + 14.0, 12.5, foot, nest, Sex.FEMALE);
        MartialEagleEntity he = eagle(helper, 12.5, nestY + 14.0, 32.5, foot, nest, Sex.MALE);
        she.pairWith(he);
        for (MartialEagleEntity e : List.of(she, he)) {
            e.range = BUILD_RANGE;
        }
        String[] bad = {""};
        boolean[] gathered = {false}, carried = {false}, placed = {false}, both = {false};
        java.util.Set<Integer> claims = new java.util.HashSet<>();
        helper.onEachTick(() -> {
            for (MartialEagleEntity e : List.of(she, he)) {
                if (bad[0].isEmpty() && e.airborne() && inBlock(e)) {
                    bad[0] = "in a block at t" + helper.getTick() + " (" + blocksIn(e) + "): " + e.about() + ", nest " + nest.toShortString();
                }
                gathered[0] |= e.doing() == MartialEagleEntity.STICK_GATHER;
                carried[0] |= e.airborne() && e.load() != MartialEagleEntity.LOAD_NONE && !e.carriesGrass()
                        && e.doing() == MartialEagleEntity.CARRY_STICK;
                placed[0] |= e.doing() == MartialEagleEntity.PLACE_STICK;
                if (e.claimForTests() > 0) {
                    claims.add(e.claimForTests());
                }
            }
            both[0] |= she.claimForTests() > 0 && he.claimForTests() > 0 && she.claimForTests() != he.claimForTests();
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(bad[0].isEmpty(), "a bird flew " + bad[0]);
            helper.assertTrue(build(level, nest) >= 12, "the nest is at step " + build(level, nest) + ", not 12: " + she.about() + " / " + he.about());
            long left = sticks.stream().filter(p -> level.getBlockState(p).getBlock() instanceof com.antcolonies.savanna.block.EagleStickBlock).count();
            helper.assertTrue(left <= sticks.size() - 2, (sticks.size() - left) + " sticks taken off the field, not 2 or more");
            helper.assertTrue(gathered[0] && carried[0] && placed[0], "no pick-up, carry home and placing seen (" + gathered[0] + ", "
                    + carried[0] + ", " + placed[0] + ")");
            helper.assertTrue(both[0], "the pair never fetched two steps at once (claims " + claims + ")");
            SavannaMod.LOGGER.info("[eagle] building: nest at step {} at t{}, claims {}", build(level, nest), helper.getTick(), claims);
        });
    }

    /**
     * A player by the nest (9:00, BUGS 623, 2026-12-09): the pair builds (as {@link #thePairBuildsTheirNestStickByStick})
     * with a player standing 6 blocks off their nest. Neither comes in to the nest while the player is there: each circles
     * over the tree with its stick and, after its wait, lets it fall. The player gone, they build again. (Before the fix
     * each landed with its stick, was flushed at once, and came in again, for good: the nest never grew.)
     */
    @GameTest(template = "arena", timeoutTicks = 4500, skyAccess = true)
    public static void thePairHoldsOffTheNestWhileAPlayerStandsByIt(GameTestHelper helper) {
        TestClock.still(helper, 9.0);
        ServerLevel level = helper.getLevel();
        MartialEagleTests.field(level, helper.absolutePos(BlockPos.ZERO), 0, 0, 64, 64);
        BlockPos[] tree = treeWithNest(helper, 32, 32, 10);
        BlockPos foot = tree[0], nest = tree[1];
        sticksAt(helper, 10, 10, 54, 10, 10, 54, 54, 54, 32, 6, 6, 32);
        int nestY = nest.getY() - helper.absolutePos(BlockPos.ZERO).getY();
        MartialEagleEntity she = eagle(helper, 32.5, nestY + 14.0, 12.5, foot, nest, Sex.FEMALE);
        MartialEagleEntity he = eagle(helper, 12.5, nestY + 14.0, 32.5, foot, nest, Sex.MALE);
        she.pairWith(he);
        for (MartialEagleEntity e : List.of(she, he)) {
            e.range = BUILD_RANGE;
        }
        ServerPlayer p = helper.makeMockServerPlayerInLevel();
        Vec3 by = new Vec3(nest.getX() + 0.5, nest.getY(), nest.getZ() + 6.5);
        p.setNoGravity(true);
        p.moveTo(by.x, by.y, by.z, 0.0F, 0.0F);
        Vec3 onNest = Vec3.atBottomCenterOf(nest);
        String[] landed = {""};
        long[] goneAt = {-1};
        java.util.Set<MartialEagleEntity> carried = new java.util.HashSet<>(), fell = new java.util.HashSet<>();
        helper.onEachTick(() -> {
            long t = helper.getTick();
            if (goneAt[0] >= 0) {
                return;
            }
            p.moveTo(by.x, by.y, by.z, 0.0F, 0.0F);         // (it stands there, never pushed or falling)
            for (MartialEagleEntity e : List.of(she, he)) {
                if (landed[0].isEmpty() && !e.airborne() && e.position().distanceTo(onNest) < 1.5) {
                    landed[0] = "at t" + t + ": " + e.about();
                }
                if (e.airborne() && e.load() != MartialEagleEntity.LOAD_NONE) {
                    carried.add(e);
                } else if (carried.contains(e) && e.airborne() && e.load() == MartialEagleEntity.LOAD_NONE) {
                    fell.add(e);                            // its stick let fall in the air after its wait
                }
            }
            if (fell.size() == 2 || t >= 2200) {
                goneAt[0] = t;
                level.getServer().getPlayerList().remove(p);   // the player goes: they may build again
            }
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(landed[0].isEmpty(), "an eagle came in to its nest with a player 6 blocks off it " + landed[0]);
            helper.assertTrue(!carried.isEmpty(), "neither bird flew home with a stick: " + she.about() + " / " + he.about());
            helper.assertTrue(!fell.isEmpty(), "no stick let fall with the player by the nest: " + she.about() + " / " + he.about());
            helper.assertTrue(goneAt[0] >= 0, "the player is still there");
            helper.assertTrue(build(level, nest) > 10, "the player gone, the nest is still at step " + build(level, nest) + ": "
                    + she.about() + " / " + he.about());
            SavannaMod.LOGGER.info("[eagle] a player by the nest: {} carried, {} let fall, the player gone at t{}, the nest at step {} at t{}",
                    carried.size(), fell.size(), goneAt[0], build(level, nest), helper.getTick());
        });
    }

    /**
     * The down (9:00): her nest at step 26 (its grass in), she comes home to it, preens, and her down goes into the lining
     * (step 27) with no trip; he fetches nothing for it.
     */
    @GameTest(template = "arena", timeoutTicks = 1600, skyAccess = true)
    public static void sheAddsHerDownToTheLiningAfterPreening(GameTestHelper helper) {
        TestClock.still(helper, 9.0);
        ServerLevel level = helper.getLevel();
        MartialEagleTests.field(level, helper.absolutePos(BlockPos.ZERO), 0, 0, 64, 64);
        BlockPos[] tree = treeWithNest(helper, 32, 32, 26);
        BlockPos foot = tree[0], nest = tree[1];
        int nestY = nest.getY() - helper.absolutePos(BlockPos.ZERO).getY();
        MartialEagleEntity she = eagle(helper, 32.5, nestY + 14.0, 12.5, foot, nest, Sex.FEMALE);
        MartialEagleEntity he = eagle(helper, 12.5, nestY + 14.0, 32.5, foot, nest, Sex.MALE);
        she.pairWith(he);
        for (MartialEagleEntity e : List.of(she, he)) {
            e.range = BUILD_RANGE;
        }
        boolean[] preenedOnNest = {false}, heFetched = {false};
        helper.onEachTick(() -> {
            preenedOnNest[0] |= she.doing() == MartialEagleEntity.PERCH_PREEN && she.position().distanceTo(Vec3.atBottomCenterOf(nest)) < 1.0;
            heFetched[0] |= he.claimForTests() != 0;
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(build(level, nest) == 27, "the nest is at step " + build(level, nest) + ", not 27: " + she.about());
            helper.assertTrue(preenedOnNest[0], "the down went in without her preening on the nest");
            helper.assertTrue(!heFetched[0], "he went for a load for the down");
        });
    }

    /**
     * Before her egg (9:00): a lined nest, empty, her wait over; she fetches one fresh tuft of dry grass (plucked: the
     * tuft cut back to green, nothing new drawn in the nest), he brings the nest's next step (a stick: step 29), and only
     * then she lays.
     */
    @GameTest(template = "arena", timeoutTicks = 3000, skyAccess = true)
    public static void sheLinesTheNestAndHeTopsItUpBeforeHerEgg(GameTestHelper helper) {
        TestClock.still(helper, 9.0);
        ServerLevel level = helper.getLevel();
        MartialEagleTests.field(level, helper.absolutePos(BlockPos.ZERO), 0, 0, 64, 64);
        BlockPos[] tree = treeWithNest(helper, 32, 32, EagleNestBlock.LINED);
        BlockPos foot = tree[0], nest = tree[1];
        List<BlockPos> tufts = tuftsAt(helper, 12, 12, 52, 52);
        sticksAt(helper, 52, 12, 12, 52);
        int nestY = nest.getY() - helper.absolutePos(BlockPos.ZERO).getY();
        MartialEagleEntity she = eagle(helper, 32.5, nestY + 14.0, 12.5, foot, nest, Sex.FEMALE);
        MartialEagleEntity he = eagle(helper, 12.5, nestY + 14.0, 32.5, foot, nest, Sex.MALE);
        she.pairWith(he);
        for (MartialEagleEntity e : List.of(she, he)) {
            e.range = BUILD_RANGE;
        }
        int[] toppedAt = {-1}, laidAt = {-1}, plucked = {-1};
        boolean[] grassHome = {false};
        helper.onEachTick(() -> {
            int t = (int) helper.getTick();
            if (plucked[0] < 0 && tufts.stream().anyMatch(p -> level.getBlockState(p).is(SavannaBlocks.DRY_GRASS.get())
                    && level.getBlockState(p).getValue(com.antcolonies.savanna.block.DryGrassBlock.GROWTH) == com.antcolonies.savanna.block.DryGrassBlock.Growth.GREEN)) {
                plucked[0] = t;
            }
            grassHome[0] |= she.doing() == MartialEagleEntity.PLACE_GRASS;
            if (toppedAt[0] < 0 && build(level, nest) == EagleNestBlock.LINED + 1) {
                toppedAt[0] = t;
            }
            if (laidAt[0] < 0 && EagleEggBlock.egg(level, nest)) {
                laidAt[0] = t;
            }
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(plucked[0] > 0, "she plucked no tuft (none cut back to green): " + she.about());
            helper.assertTrue(grassHome[0], "she never worked a tuft into the nest: " + she.about());
            helper.assertTrue(toppedAt[0] > 0, "he never brought step 29: " + he.about());
            helper.assertTrue(laidAt[0] > 0 && laidAt[0] > toppedAt[0], "no egg laid after the lining and his top-up (topped up t"
                    + toppedAt[0] + ", laid t" + laidAt[0] + "): " + she.about());
            SavannaMod.LOGGER.info("[eagle] before her egg: plucked t{}, topped up t{}, laid t{}", plucked[0], toppedAt[0], laidAt[0]);
        });
    }

    /**
     * A broken nest (9:00): a player breaks the half-built nest out of its fork (sticks drop); the pair keeps its place
     * and builds it again from step 1 with sticks from the field.
     */
    @GameTest(template = "arena", timeoutTicks = 3000, skyAccess = true)
    public static void aBrokenNestIsBuiltAgainInItsFork(GameTestHelper helper) {
        TestClock.still(helper, 9.0);
        ServerLevel level = helper.getLevel();
        MartialEagleTests.field(level, helper.absolutePos(BlockPos.ZERO), 0, 0, 64, 64);
        BlockPos[] tree = treeWithNest(helper, 32, 32, 6);
        BlockPos foot = tree[0], nest = tree[1];
        sticksAt(helper, 10, 10, 54, 10, 10, 54, 54, 54);
        level.destroyBlock(nest, true);
        helper.assertTrue(!level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, new AABB(nest).inflate(2.0),
                it -> it.getItem().is(net.minecraft.world.item.Items.STICK)).isEmpty(), "the broken nest dropped no sticks");
        int nestY = nest.getY() - helper.absolutePos(BlockPos.ZERO).getY();
        MartialEagleEntity she = eagle(helper, 32.5, nestY + 14.0, 12.5, foot, nest, Sex.FEMALE);
        MartialEagleEntity he = eagle(helper, 12.5, nestY + 14.0, 32.5, foot, nest, Sex.MALE);
        she.pairWith(he);
        for (MartialEagleEntity e : List.of(she, he)) {
            e.range = BUILD_RANGE;
        }
        helper.succeedWhen(() -> {
            helper.assertTrue(build(level, nest) >= 1, "no nest built again in its place: " + level.getBlockState(nest) + ", " + she.about());
            helper.assertTrue(nest.equals(she.nestForTests()) && nest.equals(he.nestForTests()), "the pair gave up its nest's place");
        });
    }

    /**
     * A nest lost under a load (review R13-2, 2026-12-03; 9:00): the pair builds (as {@link #thePairBuildsTheirNestStickByStick});
     * as soon as one of them flies home with a stick, the nest's place is filled with stone (never to be built in again).
     * It cannot land on its nest: down on the ground its stick falls, the pair gives the place up, and neither carries a
     * load again. (Before the fix the stick was kept for good: home to a nest it could not land on, onto the ground and up
     * again, never to perch, hunt or build.)
     */
    @GameTest(template = "arena", timeoutTicks = 3000, skyAccess = true)
    public static void aLoadFallsWhenItsNestIsLost(GameTestHelper helper) {
        TestClock.still(helper, 9.0);
        ServerLevel level = helper.getLevel();
        MartialEagleTests.field(level, helper.absolutePos(BlockPos.ZERO), 0, 0, 64, 64);
        BlockPos[] tree = treeWithNest(helper, 32, 32, 10);
        BlockPos foot = tree[0], nest = tree[1];
        sticksAt(helper, 10, 10, 54, 10, 10, 54, 54, 54);
        int nestY = nest.getY() - helper.absolutePos(BlockPos.ZERO).getY();
        MartialEagleEntity she = eagle(helper, 32.5, nestY + 14.0, 12.5, foot, nest, Sex.FEMALE);
        MartialEagleEntity he = eagle(helper, 12.5, nestY + 14.0, 32.5, foot, nest, Sex.MALE);
        she.pairWith(he);
        for (MartialEagleEntity e : List.of(she, he)) {
            e.range = BUILD_RANGE;
        }
        long[] filledAt = {-1}, fellAt = {-1};
        MartialEagleEntity[] carrier = {null};
        helper.onEachTick(() -> {
            if (carrier[0] == null) {
                for (MartialEagleEntity e : List.of(she, he)) {
                    if (e.airborne() && e.load() != MartialEagleEntity.LOAD_NONE) {
                        carrier[0] = e;
                        filledAt[0] = helper.getTick();
                        level.setBlock(nest, net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(), Block.UPDATE_ALL);
                        break;
                    }
                }
            } else if (fellAt[0] < 0 && carrier[0].load() == MartialEagleEntity.LOAD_NONE) {
                fellAt[0] = helper.getTick();
            }
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(carrier[0] != null, "neither bird flew home with a stick: " + she.about() + " / " + he.about());
            helper.assertTrue(fellAt[0] >= 0, "its stick was kept with its nest lost: " + carrier[0].about());
            helper.assertTrue(she.nestForTests() == null && he.nestForTests() == null, "the pair kept its lost nest's place");
            helper.assertTrue(helper.getTick() >= fellAt[0] + 200, "not 10 s since the stick fell");
            helper.assertTrue(she.load() == MartialEagleEntity.LOAD_NONE && he.load() == MartialEagleEntity.LOAD_NONE,
                    "a bird carries a load again: " + she.about() + " / " + he.about());
            SavannaMod.LOGGER.info("[eagle] lost nest: filled at t{}, the stick fell at t{}", filledAt[0], fellAt[0]);
        });
    }

    /**
     * Food for the chick (17:30, hares out; 2026-12-01, step 6): a pair with a chick in their nest in a real umbrella
     * thorn's fork; he takes a grazing hare out on the field and, his chick's, carries it home in his talons (heavy beats
     * climbing, gliding), never in a block; she, on the nest, calls and gets off it out of his way; he drops it on the nest
     * as he lands (land_carry) and goes; she comes back, feeds the chick three bites from it (the chick begging), and what
     * is left is gone. He is not fed by it (it was the chick's); she is.
     */
    @GameTest(template = "arena", timeoutTicks = 4000, skyAccess = true)
    public static void heBringsAHareHomeAndSheFeedsTheChick(GameTestHelper helper) {
        TestClock.still(helper, 17.5);
        ServerLevel level = helper.getLevel();
        MartialEagleTests.field(level, helper.absolutePos(BlockPos.ZERO), 0, 0, 64, 64);
        BlockPos[] tree = treeWithNest(helper, 20, 32);
        BlockPos foot = tree[0], nest = tree[1];
        MartialEagleChickEntity chick = MartialEagleChickEntity.setDown(level, nest, 0, level.getRandom());
        ScrubHareEntity hare = MartialEagleTests.grazingHare(level, helper.absolutePos(BlockPos.ZERO), 50, 32, -90.0F);
        int nestY = nest.getY() - helper.absolutePos(BlockPos.ZERO).getY();
        MartialEagleEntity she = eagle(helper, 24.5, nestY + 14.0, 12.5, foot, nest, Sex.FEMALE);
        // (he stands by the hare and kills it as his swoop would: the swoop itself is the hunt's own test's, MartialEagleTests;
        // landing on a perch in the crown, leaves near the end are let through, as its flights allow)
        MartialEagleEntity he = eagle(helper, 49.5, MartialEagleTests.FEET, 32.5, foot, nest, Sex.MALE);
        he.setNoGravity(false);
        she.pairWith(he);
        she.fedForTests();                                  // (she hunts nothing herself: the hare is his)
        for (MartialEagleEntity e : List.of(she, he)) {
            e.range = BUILD_RANGE;
        }
        String[] bad = {""};
        int[] carriedAt = {-1}, flapped = {0}, glided = {0}, offNest = {-1}, droppedAt = {-1}, fedAt = {-1}, begFed = {0}, goneAt = {-1};
        helper.onEachTick(() -> {
            int t = (int) helper.getTick();
            if (t == 5) {
                he.killForTests(hare);
            }
            for (MartialEagleEntity e : List.of(she, he)) {
                // (a flight down to a perch lets leaves through in its last 3 blocks, then its 1.1-block settle: 4.5 off it)
                boolean nearPerch = e.perchForTests() != null && e.position().distanceTo(Vec3.atCenterOf(e.perchForTests())) < 4.5;
                if (bad[0].isEmpty() && e.airborne() && inBlock(e) && !nearPerch) {
                    bad[0] = "in a block at t" + t + " (" + blocksIn(e) + "): " + e.about() + ", nest " + nest.toShortString();
                }
            }
            if (he.carriesHare() && he.airborne()) {
                if (carriedAt[0] < 0) {
                    carriedAt[0] = t;
                }
                flapped[0] += he.doing() == MartialEagleEntity.CARRY_FLAP ? 1 : 0;
                glided[0] += he.doing() == MartialEagleEntity.GLIDE_CARRY ? 1 : 0;
                if (offNest[0] < 0 && she.airborne()) {
                    offNest[0] = t;
                }
            }
            if (droppedAt[0] < 0 && hare.nestFood()) {
                droppedAt[0] = t;
                helper.assertTrue(he.doing() == MartialEagleEntity.LAND_CARRY, "the hare was dropped while he was " + he.about());
                helper.assertTrue(hare.position().distanceTo(Vec3.atCenterOf(nest)) < 1.2, "the hare lies " + hare.position()
                        + ", not on the nest at " + nest.toShortString());
            }
            if (fedAt[0] < 0 && she.doing() == MartialEagleEntity.FEED_CHICK) {
                fedAt[0] = t;
            }
            if (she.doing() == MartialEagleEntity.FEED_CHICK && chick.doing() == MartialEagleChickEntity.BEG) {
                begFed[0]++;
            }
            if (goneAt[0] < 0 && droppedAt[0] > 0 && hare.isRemoved()) {
                goneAt[0] = t;
            }
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(bad[0].isEmpty(), "a bird flew " + bad[0]);
            helper.assertTrue(carriedAt[0] > 0, "he never carried a hare home: " + he.about() + " / hare " + hare.about());
            helper.assertTrue(flapped[0] > 0 && glided[0] > 0, "carrying he flapped " + flapped[0] + " and glided " + glided[0] + " ticks");
            helper.assertTrue(droppedAt[0] > 0, "the hare never lay on the nest: " + he.about() + " / " + she.about());
            helper.assertTrue(fedAt[0] > droppedAt[0], "she never fed the chick: " + she.about());
            helper.assertTrue(chick.bitesForTests() == 3, "the chick was fed " + chick.bitesForTests() + " bites, not 3");
            helper.assertTrue(begFed[0] > 60, "the chick begged only " + begFed[0] + " ticks while fed");
            helper.assertTrue(goneAt[0] > 0, "the leftovers are still on the nest: " + hare.about());
            helper.assertTrue(he.broughtForTests() == 1, "he counts " + he.broughtForTests() + " hares brought today");
            SavannaMod.LOGGER.info("[eagle] chick fed: carried t{} (flapped {}, glided {}), she off the nest t{}, dropped t{}, fed from t{}, gone t{}",
                    carriedAt[0], flapped[0], glided[0], offNest[0], droppedAt[0], fedAt[0], goneAt[0]);
        });
    }

    /** The hare soak's days: the first half with no chick in the nest, the second half with one (2026-12-01, step 7). */
    static final int SOAK_DAYS = 8;

    /**
     * The hare soak (step 7; a measure, not a check: it runs only when named, {@code ANTCOLONIES_TESTS==stressEagleHares}):
     * a pair at their nest in a real umbrella thorn on open land, game soaring heights, their range the field (34 blocks);
     * hares out from 17:00 to 7:00 as in the game, stood in for by up to 8 grazing hares (the hares' spawn group's cap)
     * topped up at 17:00 and gone at 7:00 (a game test has no player round whom Minecraft would spawn them). A moving clock
     * over {@link #SOAK_DAYS} days; a chick is put in the nest at the half. Each day's hares taken (eaten on the kill or
     * carried home), the hunts begun (lining up), the stoops and the swoops, are logged ("[eagle-balance]").
     */
    @GameTest(template = "arena", timeoutTicks = SOAK_DAYS * 24000 + 2000, skyAccess = true)
    public static void stressEagleHares(GameTestHelper helper) {
        TestClock.moving(helper, 6.0);
        ServerLevel level = helper.getLevel();
        BlockPos corner = helper.absolutePos(BlockPos.ZERO);
        MartialEagleTests.field(level, corner, 0, 0, 64, 64);
        BlockPos[] tree = treeWithNest(helper, 32, 32);
        BlockPos foot = tree[0], nest = tree[1];
        int nestY = nest.getY() - corner.getY();
        MartialEagleEntity she = eagle(helper, 32.5, nestY + 14.0, 12.5, foot, nest, Sex.FEMALE);
        MartialEagleEntity he = eagle(helper, 12.5, nestY + 14.0, 32.5, foot, nest, Sex.MALE);
        she.pairWith(he);
        for (MartialEagleEntity e : List.of(she, he)) {
            e.range = BUILD_RANGE;
            e.removeTag("diary");
        }
        List<ScrubHareEntity> hares = new java.util.ArrayList<>();
        java.util.Set<Integer> takenSeen = new java.util.HashSet<>();
        int[] taken = new int[SOAK_DAYS], carried = new int[SOAK_DAYS], linings = new int[SOAK_DAYS], stoops = new int[SOAK_DAYS],
                swoops = new int[SOAK_DAYS], bites = new int[SOAK_DAYS];
        String[] phaseWas = {"", ""};
        int[] bitesWas = {0}, broughtWas = {0};
        MartialEagleChickEntity[] chick = {null};
        long start = helper.getTick();
        helper.onEachTick(() -> {
            long t = helper.getTick() - start;
            int day = (int) Math.min(SOAK_DAYS - 1, t / 24000L);
            long hourTicks = t % 24000L;                    // (0 = 6:00)
            if (hourTicks == 11000L) {
                hares.removeIf(h -> h.isRemoved() || h.taken());
                var rnd = level.getRandom();
                for (int tries = 0; hares.size() < 8 && tries < 100; tries++) {
                    int x = 2 + rnd.nextInt(61), z = 2 + rnd.nextInt(61);
                    if (Math.hypot(x - 32, z - 32) < 12) {
                        continue;                           // (not under the crown)
                    }
                    hares.add(MartialEagleTests.grazingHare(level, corner, x, z, rnd.nextFloat() * 360.0F - 180.0F));
                }
            } else if (hourTicks == 1000L) {
                for (ScrubHareEntity h : hares) {
                    if (!h.taken() && !h.isRemoved()) {
                        h.discard();                        // into their forms for the day
                    }
                }
                hares.removeIf(h -> !h.taken());
            }
            if (day == SOAK_DAYS / 2 && chick[0] == null) {
                chick[0] = MartialEagleChickEntity.setDown(level, nest, 0, level.getRandom());
            }
            for (ScrubHareEntity h : hares) {
                if (h.taken() && takenSeen.add(h.getId())) {
                    taken[day]++;
                }
            }
            MartialEagleEntity[] pair = {she, he};
            for (int i = 0; i < 2; i++) {
                String p = pair[i].phaseForTests();
                if (!p.equals(phaseWas[i])) {
                    linings[day] += p.equals("LINING_UP") ? 1 : 0;
                    stoops[day] += p.equals("STOOPING") ? 1 : 0;
                    swoops[day] += p.equals("DUET") ? 1 : 0;
                    phaseWas[i] = p;
                }
            }
            int b = chick[0] != null ? chick[0].bitesForTests() : 0;
            bites[day] += b - bitesWas[0];
            bitesWas[0] = b;
            int brought = he.broughtForTests();
            if (brought > broughtWas[0]) {
                carried[day] += brought - broughtWas[0];
            }
            broughtWas[0] = brought;
        });
        helper.runAfterDelay(SOAK_DAYS * 24000L, () -> {
            int[] sum = new int[2], sumCarried = new int[2];
            for (int d = 0; d < SOAK_DAYS; d++) {
                int half = d < SOAK_DAYS / 2 ? 0 : 1;
                sum[half] += taken[d];
                sumCarried[half] += carried[d];
                SavannaMod.LOGGER.info("[eagle-balance] day {} ({}): hares taken {}, carried home {}, the chick's bites {}; hunts begun {}, stoops {}, swoops {}",
                        d, half == 0 ? "no chick" : "a chick", taken[d], carried[d], bites[d], linings[d], stoops[d], swoops[d]);
            }
            int n = SOAK_DAYS / 2;
            SavannaMod.LOGGER.info("[eagle-balance] hares a day: {} with no chick, {} with a chick ({} of them carried home); chick {}",
                    String.format("%.2f", sum[0] / (double) n), String.format("%.2f", sum[1] / (double) n),
                    String.format("%.2f", sumCarried[1] / (double) n), chick[0] == null ? "none" : chick[0].about());
            helper.succeed();
        });
    }
}
