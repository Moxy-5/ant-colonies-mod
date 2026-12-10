package com.antcolonies.savanna.gametest;

import java.util.HashSet;
import java.util.Set;

import com.antcolonies.gametest.TestClock;
import com.antcolonies.season.Seasons;
import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.block.bush.PlantGuardBlock;
import com.antcolonies.savanna.block.lily.GrownLilyBlock;
import com.antcolonies.savanna.block.lily.LilyYoungBlock;
import com.antcolonies.savanna.block.plant.BlueNileLotusBlock;
import com.antcolonies.savanna.block.plant.HornedMelonBlock;
import com.antcolonies.savanna.block.plant.WoodlandBushBlock;
import com.antcolonies.savanna.block.plant.WoodlandFlowerBlock;
import com.antcolonies.savanna.block.plant.WoodlandPlant;
import com.antcolonies.savanna.registry.SavannaItems;
import com.antcolonies.savanna.registry.WoodlandPlantBlocks;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Vec3i;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Cow;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.level.pathfinder.WalkNodeEvaluator;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Neon's woodland flowers and bushes in the game ({@code docs/plans/woodland-color.md}, step 2): every plant in every
 * form standing in exactly its shape's guards (the flowers walked through, the bushes walls to routes), broken whole with
 * its seeds; every round on random ticks (each stage its days on average, a flower's nectar full while it is open, the dry
 * season holding the leafy ones and the burned bushes); picking fruit (the sodom apple poisonous); a seed taking on grass
 * and growing into a grown plant; fire burning a flower to a sprout and top-killing a bush that sprouts again; the command
 * putting every stage. Each test lays its own field ({@link WarthogBurrowTests#deepField}) with its own clock.
 */
@GameTestHolder(SavannaMod.MODID)
@PrefixGameTestTemplate(false)
public class WoodlandPlantTests {
    static final int FEET = WarthogBurrowTests.FEET, GRASS = WarthogBurrowTests.GRASS;
    private static final Direction[] FACINGS = {Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST};

    private static GrownLilyBlock grown(WoodlandPlant plant) {
        return WoodlandPlantBlocks.of(plant).grown().get();
    }

    private static int forms(WoodlandPlant plant) {
        return grown(plant).forms();
    }

    /** The plant grown at a stage, in a form and turn. */
    static BlockState at(WoodlandPlant plant, int form, Direction facing, String stage) {
        GrownLilyBlock g = grown(plant);
        BlockState s = g.defaultBlockState().setValue(g.shapeProperty(), form).setValue(GrownLilyBlock.FACING, facing);
        return g instanceof WoodlandBushBlock bush ? bush.at(s, stage) : ((WoodlandFlowerBlock) g).at(s, stage);
    }

    private static String stage(WoodlandPlant plant, BlockState state) {
        return state.getValue(plant.stage());
    }

    private static void command(ServerLevel level, BlockPos at, String command) {
        var source = level.getServer().createCommandSourceStack().withLevel(level).withSuppressedOutput()
                .withPosition(Vec3.atBottomCenterOf(at));
        level.getServer().getCommands().performPrefixedCommand(source, command);
    }

    /** null when the grown plant at root stands whole: a guard pointing back at it in each of its shape's guard blocks and none elsewhere round it. */
    static String whole(ServerLevel level, BlockPos root) {
        BlockState state = level.getBlockState(root);
        if (!(state.getBlock() instanceof GrownLilyBlock plant)) {
            return "no plant at its root: " + state;
        }
        Set<Vec3i> want = new HashSet<>(plant.shapeOf(state).guards(GrownLilyBlock.quarters(state)));
        for (int y = 0; y <= 2; y++) {
            for (int x = -2; x <= 2; x++) {
                for (int z = -2; z <= 2; z++) {
                    if (x == 0 && y == 0 && z == 0) {
                        continue;
                    }
                    BlockPos p = root.offset(x, y, z);
                    BlockState g = level.getBlockState(p);
                    boolean guard = g.getBlock() instanceof PlantGuardBlock && PlantGuardBlock.root(p, g).equals(root);
                    if (guard != want.contains(new Vec3i(x, y, z))) {
                        return (guard ? "a guard where its shape has none" : "no guard of it") + " at " + x + "," + y + "," + z + ": " + g;
                    }
                }
            }
        }
        return null;
    }

    /** Whether nothing of a woodland plant (grown, young or a guard) is left round root. */
    private static boolean gone(ServerLevel level, BlockPos root) {
        for (int y = 0; y <= 2; y++) {
            for (int x = -2; x <= 2; x++) {
                for (int z = -2; z <= 2; z++) {
                    Block b = level.getBlockState(root.offset(x, y, z)).getBlock();
                    if (b instanceof GrownLilyBlock || b instanceof LilyYoungBlock || b instanceof PlantGuardBlock) {
                        return false;
                    }
                }
            }
        }
        return true;
    }

    /** Whether no guard round root points back at it. */
    private static boolean noGuards(ServerLevel level, BlockPos root) {
        for (int y = 0; y <= 2; y++) {
            for (int x = -2; x <= 2; x++) {
                for (int z = -2; z <= 2; z++) {
                    BlockPos p = root.offset(x, y, z);
                    BlockState g = level.getBlockState(p);
                    if (g.getBlock() instanceof PlantGuardBlock && PlantGuardBlock.root(p, g).equals(root)) {
                        return false;
                    }
                }
            }
        }
        return true;
    }

    private static AABB round(BlockPos root) {
        return new AABB(root).inflate(3);
    }

    private static int lying(ServerLevel level, BlockPos root, Item item) {
        return level.getEntitiesOfClass(ItemEntity.class, round(root)).stream().filter(e -> e.getItem().is(item))
                .mapToInt(e -> e.getItem().getCount()).sum();
    }

    private static void sweep(ServerLevel level, BlockPos root) {
        level.getEntitiesOfClass(ItemEntity.class, round(root)).forEach(e -> e.discard());
    }

    private static boolean same(AABB a, AABB b) {
        return Math.abs(a.minX - b.minX) < 1e-6 && Math.abs(a.minY - b.minY) < 1e-6 && Math.abs(a.minZ - b.minZ) < 1e-6
                && Math.abs(a.maxX - b.maxX) < 1e-6 && Math.abs(a.maxY - b.maxY) < 1e-6 && Math.abs(a.maxZ - b.maxZ) < 1e-6;
    }

    /**
     * Every plant in each of its forms (five for a flower, three for a bush), each turned another way, put down by the
     * command at a grown stage, stands in exactly its shape's guards, outlined as one from every block of it and solid in
     * none. A flower is walked through (no block of it a wall to routes); a bush is a wall in every block, as the raisin
     * bush. Broken from its root, the whole plant goes: a flower its seed, a bush its seed and a stick or two.
     */
    @GameTest(template = "arena", timeoutTicks = 100, skyAccess = true)
    public static void everyPlantStandsInEveryFormAndBreaksWhole(GameTestHelper helper) {
        TestClock.still(helper, 12.0);
        WarthogBurrowTests.deepField(helper, 0, 0, 22, 36, 4);
        ServerLevel level = helper.getLevel();
        Cow cow = EntityType.COW.create(level);
        helper.assertTrue(cow != null, "no cow");
        cow.moveTo(Vec3.atBottomCenterOf(helper.absolutePos(new BlockPos(0, FEET, 0))));
        for (int k = 0; k < WoodlandPlant.ALL.size(); k++) {
            WoodlandPlant plant = WoodlandPlant.ALL.get(k);
            String stage = plant.round().get(plant.round().size() / 2);
            for (int form = 0; form < forms(plant); form++) {
                Direction facing = FACINGS[(form + k) % 4];
                BlockPos root = helper.absolutePos(new BlockPos(2 + 4 * form, FEET, 2 + 4 * k));
                command(level, root, "antcolonies bush " + plant.id() + " " + stage + " " + (form + 1) + " " + facing.getName());
                String what = plant.id() + " form " + (form + 1) + " facing " + facing.getName();
                helper.assertTrue(whole(level, root) == null, what + ": " + whole(level, root));
                BlockState s = level.getBlockState(root);
                helper.assertTrue(s.getValue(grown(plant).shapeProperty()) == form && s.getValue(GrownLilyBlock.FACING) == facing
                        && stage(plant, s).equals(stage), what + " is " + s);
                AABB outline = s.getShape(level, root).bounds().move(root);
                helper.assertTrue(s.getCollisionShape(level, root).isEmpty(), what + ": its root is solid");
                PathType rootType = WalkNodeEvaluator.getPathTypeStatic(cow, root);
                helper.assertTrue((rootType == PathType.BLOCKED) == plant.bush(), what + ": its root is " + rootType + " to a route");
                for (Vec3i o : grown(plant).shapeOf(s).guards(GrownLilyBlock.quarters(s))) {
                    BlockPos p = root.offset(o);
                    BlockState g = level.getBlockState(p);
                    AABB seen = g.getShape(level, p).bounds().move(p);
                    helper.assertTrue(same(seen, outline), what + ": its guard at " + o + " outlines " + seen + ", the plant " + outline);
                    helper.assertTrue(g.getCollisionShape(level, p).isEmpty(), what + ": its guard at " + o + " is solid");
                    PathType type = WalkNodeEvaluator.getPathTypeStatic(cow, p);
                    helper.assertTrue((type == PathType.BLOCKED) == plant.bush(), what + ": its guard at " + o + " is " + type + " to a route");
                }
            }
            // broken at the first one's root: the whole plant, its seed (and a bush's sticks)
            BlockPos root = helper.absolutePos(new BlockPos(2, FEET, 2 + 4 * k));
            level.destroyBlock(root, true);
            helper.assertTrue(gone(level, root), plant.id() + ": its root broken left its guards");
            int seeds = lying(level, root, plant.seed().get()), sticks = lying(level, root, Items.STICK);
            helper.assertTrue(seeds == plant.seedsAt(stage), plant.id() + " at " + stage + " dropped " + seeds + " seeds ("
                    + plant.seedsAt(stage) + " wanted)");
            helper.assertTrue(plant.bush() ? sticks >= 1 && sticks <= 2 : sticks == 0, plant.id() + " dropped " + sticks + " sticks");
            sweep(level, root);
        }
        helper.succeed();
    }

    /**
     * Each plant's round on random ticks (a fixed random, the same every run): 200 rounds, each stage lasting its days on
     * average (within 25%), going on only to the next; a flower's nectar full as it opens, kept while open and none once
     * closed; a bush never burned by its round. In the dry season a leafy plant does not flower and a burned bush does not
     * sprout.
     */
    @GameTest(template = "arena", timeoutTicks = 100, skyAccess = true)
    public static void everyPlantGoesRoundItsStages(GameTestHelper helper) {
        TestClock.still(helper, 12.0);
        WarthogBurrowTests.deepField(helper, 0, 0, 10, 36, 4);
        ServerLevel level = helper.getLevel();
        RandomSource random = RandomSource.create(42);
        StringBuilder log = new StringBuilder();
        for (int k = 0; k < WoodlandPlant.ALL.size(); k++) {
            WoodlandPlant plant = WoodlandPlant.ALL.get(k);
            BlockPos root = helper.absolutePos(new BlockPos(4, FEET, 2 + 4 * k));
            grown(plant).plant(level, root, at(plant, 0, Direction.NORTH, plant.first()), Block.UPDATE_ALL);
            helper.assertTrue(whole(level, root) == null, plant.id() + ": " + whole(level, root));
            java.util.List<String> round = plant.round();
            long[] ticks = new long[round.size()];
            int[] seen = new int[round.size()];
            String was = plant.first();
            int since = 0, rounds = 0;
            for (int i = 0; i < 2_000_000 && rounds < 200; i++) {
                level.getBlockState(root).randomTick(level, root, random);
                since++;
                BlockState now = level.getBlockState(root);
                String stage = stage(plant, now);
                if (stage.equals(was)) {
                    continue;
                }
                helper.assertTrue(stage.equals(plant.next(was)), plant.id() + ": " + was + " went on to " + stage);
                if (!plant.bush()) {
                    int want = plant.open().contains(stage) ? WoodlandFlowerBlock.FULL : 0;
                    helper.assertTrue(now.getValue(WoodlandFlowerBlock.NECTAR) == want, plant.id() + ": " + stage + " came with "
                            + now.getValue(WoodlandFlowerBlock.NECTAR) + " sips of nectar (" + want + " wanted)");
                }
                ticks[round.indexOf(was)] += since;
                seen[round.indexOf(was)]++;
                since = 0;
                was = stage;
                if (stage.equals(plant.first())) {
                    rounds++;
                }
            }
            helper.assertTrue(rounds == 200, plant.id() + ": only " + rounds + " rounds");
            log.append(' ').append(plant.id()).append(':');
            for (int i = 0; i < round.size(); i++) {
                double mean = ticks[i] / (double) seen[i] / GrownLilyBlock.TICKS_A_DAY;
                float want = plant.daysOf(round.get(i));
                log.append(' ').append(round.get(i)).append(String.format(" %.2f", mean));
                helper.assertTrue(Math.abs(mean - want) < 0.25 * want, plant.id() + ": " + round.get(i) + " lasted " + mean
                        + " days on average, " + want + " wanted");
            }
        }
        SavannaMod.LOGGER.info("[woodland plants] 200 rounds each, the stages' mean days:{}", log);
        // the dry season: no flowers on a leafy plant, no new shoots from a burned bush
        Seasons.setForTests(Seasons.Season.DRY);
        try {
            for (int k = 0; k < WoodlandPlant.ALL.size(); k++) {
                WoodlandPlant plant = WoodlandPlant.ALL.get(k);
                BlockPos root = helper.absolutePos(new BlockPos(4, FEET, 2 + 4 * k));
                String rest = plant.bush() && k % 2 == 0 ? WoodlandPlant.BURNED : plant.first();
                level.setBlock(root, at(plant, 0, Direction.NORTH, rest), Block.UPDATE_CLIENTS);
                for (int i = 0; i < 3000; i++) {
                    level.getBlockState(root).randomTick(level, root, random);
                }
                BlockState after = level.getBlockState(root);
                helper.assertTrue(after.is(grown(plant)) && stage(plant, after).equals(rest), plant.id() + " " + rest
                        + " moved on in the dry season: " + after);
            }
        } finally {
            Seasons.setForTests(null);
        }
        helper.succeed();
    }

    /**
     * Picking: a sodom apple in fruit gives three apples (poisonous to eat) and is leafy after, its nectar gone; a ripe
     * natal plum four plums, a half-eaten kei apple two; a plant out of fruit gives nothing.
     */
    @GameTest(template = "arena", timeoutTicks = 100, skyAccess = true)
    public static void ripeFruitIsPickedAndTheSodomAppleIsPoisonous(GameTestHelper helper) {
        TestClock.still(helper, 12.0);
        WarthogBurrowTests.deepField(helper, 0, 0, 20, 10, 4);
        ServerLevel level = helper.getLevel();
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        record Pick(WoodlandPlant plant, String stage, Item fruit, int count) {
        }
        Pick[] picks = {new Pick(WoodlandPlant.SODOM_APPLE, "fruiting", SavannaItems.SODOM_APPLE.get(), 3),
                new Pick(WoodlandPlant.NATAL_PLUM, "ripe", SavannaItems.NATAL_PLUM.get(), 4),
                new Pick(WoodlandPlant.KEI_APPLE, "ripe_half", SavannaItems.KEI_APPLE.get(), 2),
                new Pick(WoodlandPlant.KEI_APPLE, "green", SavannaItems.KEI_APPLE.get(), 0),
                new Pick(WoodlandPlant.SUN_DAISY, "flowering", SavannaItems.SODOM_APPLE.get(), 0)};
        for (int k = 0; k < picks.length; k++) {
            Pick pick = picks[k];
            BlockPos root = helper.absolutePos(new BlockPos(2 + 4 * k, FEET, 4));
            grown(pick.plant).plant(level, root, at(pick.plant, 0, Direction.NORTH, pick.stage), Block.UPDATE_ALL);
            player.moveTo(Vec3.atBottomCenterOf(root.south(2)));
            InteractionResult r = level.getBlockState(root).useWithoutItem(level, player,
                    new BlockHitResult(Vec3.atCenterOf(root), Direction.SOUTH, root, false));
            int got = lying(level, root, pick.fruit);
            String what = pick.plant.id() + " " + pick.stage;
            helper.assertTrue(got == pick.count && r.consumesAction() == (pick.count > 0), what + " picked: " + r + ", " + got
                    + " fruit (" + pick.count + " wanted)");
            BlockState after = level.getBlockState(root);
            String want = pick.count > 0 ? pick.plant.first() : pick.stage;
            helper.assertTrue(stage(pick.plant, after).equals(want), what + " is " + stage(pick.plant, after) + " after picking");
            if (!pick.plant.bush()) {
                helper.assertTrue(pick.count == 0 || after.getValue(WoodlandFlowerBlock.NECTAR) == 0, what + " kept its nectar: " + after);
            }
            sweep(level, root);
        }
        FoodProperties food = new ItemStack(SavannaItems.SODOM_APPLE.get()).get(DataComponents.FOOD);
        helper.assertTrue(food != null && food.effects().stream().anyMatch(e -> e.effect().is(MobEffects.POISON)),
                "a sodom apple is not poisonous: " + food);
        helper.succeed();
    }

    /**
     * Every plant's seed takes on grass (not on stone), as its sprout; on random ticks the sprout grows young and the
     * young one grows into a grown plant of the same form and turn, standing whole, within a few weeks.
     */
    @GameTest(template = "arena", timeoutTicks = 100, skyAccess = true)
    public static void aSeedTakesOnGrassAndGrowsIntoAGrownPlant(GameTestHelper helper) {
        TestClock.still(helper, 12.0);
        WarthogBurrowTests.deepField(helper, 0, 0, 12, 36, 4);
        ServerLevel level = helper.getLevel();
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        player.moveTo(Vec3.atBottomCenterOf(helper.absolutePos(new BlockPos(0, FEET, 0))));
        RandomSource random = RandomSource.create(5);
        StringBuilder log = new StringBuilder();
        for (int k = 0; k < WoodlandPlant.ALL.size(); k++) {
            WoodlandPlant plant = WoodlandPlant.ALL.get(k);
            WoodlandPlantBlocks.PlantBlocks blocks = WoodlandPlantBlocks.of(plant);
            ItemStack seeds = new ItemStack(plant.seed().get(), 2);
            player.setItemInHand(InteractionHand.MAIN_HAND, seeds);
            BlockPos stone = helper.absolutePos(new BlockPos(10, GRASS, 2 + 4 * k));
            level.setBlock(stone, Blocks.STONE.defaultBlockState(), Block.UPDATE_ALL);
            InteractionResult r = seeds.useOn(new UseOnContext(player, InteractionHand.MAIN_HAND,
                    new BlockHitResult(Vec3.atCenterOf(stone).add(0, 0.5, 0), Direction.UP, stone, false)));
            helper.assertTrue(!r.consumesAction() && seeds.getCount() == 2 && level.getBlockState(stone.above()).isAir(),
                    plant.id() + ": a seed took on stone");
            BlockPos ground = helper.absolutePos(new BlockPos(4, GRASS, 2 + 4 * k));
            r = seeds.useOn(new UseOnContext(player, InteractionHand.MAIN_HAND,
                    new BlockHitResult(Vec3.atCenterOf(ground).add(0, 0.5, 0), Direction.UP, ground, false)));
            BlockPos root = ground.above();
            BlockState sprout = level.getBlockState(root);
            helper.assertTrue(r.consumesAction() && seeds.getCount() == 1 && sprout.is(blocks.sprout().get()),
                    plant.id() + ": a seed on grass: " + r + ", " + sprout);
            LilyYoungBlock small = blocks.sprout().get();
            int form = sprout.getValue(small.shapeProperty());
            Direction facing = sprout.getValue(LilyYoungBlock.FACING);
            int ticks = 0;
            boolean wasYoung = false;
            while (!(level.getBlockState(root).getBlock() instanceof GrownLilyBlock) && ticks < 50_000) {
                level.getBlockState(root).randomTick(level, root, random);
                wasYoung |= level.getBlockState(root).is(blocks.young().get());
                ticks++;
            }
            BlockState grownState = level.getBlockState(root);
            float days = ticks / GrownLilyBlock.TICKS_A_DAY;
            log.append(String.format(" %s %.1f", plant.id(), days));
            helper.assertTrue(wasYoung && grownState.is(blocks.grown().get()) && whole(level, root) == null, plant.id()
                    + ": the sprout grew into " + grownState + " (young on the way: " + wasYoung + "): " + whole(level, root));
            helper.assertTrue(grownState.getValue(grown(plant).shapeProperty()) == form && grownState.getValue(GrownLilyBlock.FACING) == facing,
                    plant.id() + ": the sprout of form " + form + " facing " + facing + " grew into " + grownState);
            helper.assertTrue(stage(plant, grownState).equals(plant.first()), plant.id() + ": grew in at " + stage(plant, grownState));
            helper.assertTrue(days < 40, plant.id() + ": took " + days + " days to grow");
        }
        SavannaMod.LOGGER.info("[woodland plants] a seed to a grown plant, days:{}", log);
        helper.succeed();
    }

    /**
     * A fire beside a flower burns it to a sprout of its form and turn, its guards gone; beside a young flower the same.
     * Beside a bush it is top-killed: burned, its guards kept, its fruit gone; on random ticks the burned bush sprouts
     * again as a young bush of its form, which grows into a grown one.
     */
    @GameTest(template = "arena", timeoutTicks = 100, skyAccess = true)
    public static void aFireBurnsAFlowerToASproutAndTopKillsABush(GameTestHelper helper) {
        TestClock.still(helper, 12.0);
        WarthogBurrowTests.deepField(helper, 0, 0, 24, 12, 4);
        ServerLevel level = helper.getLevel();
        WoodlandPlant daisy = WoodlandPlant.SUN_DAISY, plum = WoodlandPlant.NATAL_PLUM;
        BlockPos flower = helper.absolutePos(new BlockPos(3, FEET, 4));
        grown(daisy).plant(level, flower, at(daisy, 2, Direction.EAST, "flowering"), Block.UPDATE_ALL);
        BlockPos young = helper.absolutePos(new BlockPos(9, FEET, 4));
        LilyYoungBlock youngBlock = WoodlandPlantBlocks.of(daisy).young().get();
        level.setBlock(young, youngBlock.defaultBlockState().setValue(LilyYoungBlock.SHAPE, 4).setValue(LilyYoungBlock.FACING, Direction.SOUTH),
                Block.UPDATE_ALL);
        BlockPos bush = helper.absolutePos(new BlockPos(16, FEET, 5));
        BlockState ripe = at(plum, 1, Direction.WEST, "ripe");
        grown(plum).plant(level, bush, ripe, Block.UPDATE_ALL);
        helper.assertTrue(whole(level, bush) == null, "the natal plum: " + whole(level, bush));
        BlockPos besideFlower = freeSide(level, flower), besideBush = freeSide(level, bush);
        helper.assertTrue(besideFlower != null && besideBush != null, "no free side for a fire");
        for (BlockPos fire : java.util.List.of(besideFlower, young.east(), besideBush)) {
            level.setBlock(fire, Blocks.FIRE.defaultBlockState(), Block.UPDATE_ALL);
        }
        BlockState stub = level.getBlockState(flower);
        helper.assertTrue(stub.is(WoodlandPlantBlocks.of(daisy).sprout().get()) && stub.getValue(LilyYoungBlock.SHAPE) == 2
                && stub.getValue(LilyYoungBlock.FACING) == Direction.EAST, "a fire beside the sun daisy left " + stub);
        helper.assertTrue(noGuards(level, flower), "the burned flower's guards are left");
        BlockState youngStub = level.getBlockState(young);
        helper.assertTrue(youngStub.is(WoodlandPlantBlocks.of(daisy).sprout().get()) && youngStub.getValue(LilyYoungBlock.SHAPE) == 4
                && youngStub.getValue(LilyYoungBlock.FACING) == Direction.SOUTH, "a fire beside the young daisy left " + youngStub);
        BlockState burned = level.getBlockState(bush);
        helper.assertTrue(burned.is(grown(plum)) && stage(plum, burned).equals(WoodlandPlant.BURNED) && whole(level, bush) == null,
                "a fire beside the natal plum left " + burned + ": " + whole(level, bush));
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        InteractionResult r = burned.useWithoutItem(level, player, new BlockHitResult(Vec3.atCenterOf(bush), Direction.UP, bush, false));
        helper.assertTrue(!r.consumesAction() && lying(level, bush, SavannaItems.NATAL_PLUM.get()) == 0, "a burned bush gave fruit");
        for (BlockPos fire : java.util.List.of(besideFlower, young.east(), besideBush)) {
            level.setBlock(fire, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        }
        RandomSource random = RandomSource.create(7);
        int ticks = 0;
        boolean sprouted = false;
        while (!(level.getBlockState(bush).is(grown(plum)) && !stage(plum, level.getBlockState(bush)).equals(WoodlandPlant.BURNED))
                && ticks < 50_000) {
            level.getBlockState(bush).randomTick(level, bush, random);
            sprouted |= level.getBlockState(bush).is(WoodlandPlantBlocks.of(plum).young().get());
            ticks++;
        }
        float days = ticks / GrownLilyBlock.TICKS_A_DAY;
        SavannaMod.LOGGER.info("[woodland plants] the burned natal plum grew back after {} days", days);
        BlockState back = level.getBlockState(bush);
        helper.assertTrue(sprouted && whole(level, bush) == null && back.getValue(WoodlandBushBlock.SHAPE3) == 1
                && back.getValue(GrownLilyBlock.FACING) == Direction.WEST, "the burned bush grew back as " + back + " (sprouted: "
                + sprouted + "): " + whole(level, bush));
        helper.assertTrue(days < 30, "the burned bush took " + days + " days to grow back");
        helper.succeed();
    }

    /** A side of the plant at root where a fire can go: air, beside the root or one of its guards, and no block of the plant. */
    private static BlockPos freeSide(ServerLevel level, BlockPos root) {
        BlockState s = level.getBlockState(root);
        java.util.List<BlockPos> blocks = new java.util.ArrayList<>(java.util.List.of(root));
        if (s.getBlock() instanceof GrownLilyBlock g) {
            for (Vec3i o : g.shapeOf(s).guards(GrownLilyBlock.quarters(s))) {
                if (o.getY() == 0) {
                    blocks.add(root.offset(o));
                }
            }
        }
        for (BlockPos b : blocks) {
            for (Direction d : Direction.Plane.HORIZONTAL) {
                BlockPos p = b.relative(d);
                if (level.getBlockState(p).isAir()) {
                    return p;
                }
            }
        }
        return null;
    }

    /**
     * New land's woodland plants and lilies ({@code worldgen/WoodlandPlantFeature}, the plan's step 3) laid three times
     * over nine squares of 16 on flat grass with a water channel, a small pan, a strip of sand and one of mud: every grown plant whole;
     * every woodland bush on level plain soil, 3 blocks clear of water, mud and sand, and its clump (bushes within 4.3 of
     * each other) at least 3 free blocks from every other clump and raisin bush; flowers off the wet; river lilies on grass
     * within the corm's reach of the water (a patch put by each square of the channel, without the dice); impala lilies
     * at least 8 blocks from it; blue Nile lotuses on the still water, horned melons on open grass near it (step 4); some of
 * each laid.
     */
    @GameTest(template = "arena", timeoutTicks = 100, skyAccess = true)
    public static void newLandLaysThicketsDriftsAndLiliesByTheirRules(GameTestHelper helper) {
        TestClock.still(helper, 12.0);
        ServerLevel level = helper.getLevel();
        WarthogBurrowTests.deepField(helper, 0, 0, 64, 64, 4);
        for (int z = 9; z <= 56; z++) {
            for (int x = 31; x <= 32; x++) {
                level.setBlock(helper.absolutePos(new BlockPos(x, GRASS, z)), Blocks.WATER.defaultBlockState(), 2);
            }
        }
        pond(helper, 44, 12, 51, 19);                    // a small pan (the channel is too narrow for a lotus's pads)
        for (int x = 41; x <= 56; x++) {
            for (int z = 41; z <= 46; z++) {
                level.setBlock(helper.absolutePos(new BlockPos(x, GRASS, z)), Blocks.SAND.defaultBlockState(), 2);
                level.setBlock(helper.absolutePos(new BlockPos(x - 32, GRASS, z)), Blocks.MUD.defaultBlockState(), 2);
            }
        }
        int laid = 0;
        for (int pass = 0; pass < 3; pass++) {
            for (int i = 0; i < 3; i++) {
                for (int k = 0; k < 3; k++) {
                    BlockPos corner = helper.absolutePos(new BlockPos(9 + 16 * i, FEET, 9 + 16 * k));
                    laid += com.antcolonies.savanna.worldgen.WoodlandPlantFeature.lay(level, RandomSource.create(1000 * pass + 10 * i + k),
                            corner.getX(), corner.getZ(), true);
                }
            }
        }
        // a patch by the channel in each of its squares, without the dice for whether a chunk has one
        int patches = 0;
        for (int k = 0; k < 3; k++) {
            BlockPos corner = helper.absolutePos(new BlockPos(25, FEET, 9 + 16 * k));
            int n = com.antcolonies.savanna.worldgen.WoodlandPlantFeature.riverPatch(level, RandomSource.create(77 + k), corner.getX(), corner.getZ());
            laid += n;
            patches += n > 0 ? 1 : 0;
        }
        helper.assertTrue(patches == 3, "only " + patches + " of the 3 squares by the water took a river lily patch");
        // and a lotus cluster on the pan's square, without the dice (half the chunks with water have one)
        BlockPos pan = helper.absolutePos(new BlockPos(41, FEET, 9));
        int cluster = com.antcolonies.savanna.worldgen.WoodlandPlantFeature.lotusCluster(level, RandomSource.create(91), pan.getX(), pan.getZ());
        laid += cluster;
        java.util.List<BlockPos> bushes = new java.util.ArrayList<>();
        int flowers = 0, river = 0, impala = 0, roots = 0, lotus = 0, melon = 0;
        java.util.function.BiPredicate<BlockPos, Integer> waterWithin = (p, r) -> {
            for (int dx = -r; dx <= r; dx++) {
                for (int dz = -r; dz <= r; dz++) {
                    if (level.getFluidState(p.offset(dx, -1, dz)).is(net.minecraft.tags.FluidTags.WATER)) {
                        return true;
                    }
                }
            }
            return false;
        };
        java.util.function.BiPredicate<BlockPos, Integer> wetWithin = (p, r) -> {
            for (int dx = -r; dx <= r; dx++) {
                for (int dz = -r; dz <= r; dz++) {
                    BlockState g = level.getBlockState(p.offset(dx, -1, dz));
                    if (!g.getFluidState().isEmpty() || g.is(Blocks.SAND) || g.is(Blocks.MUD)) {
                        return true;
                    }
                }
            }
            return false;
        };
        for (int x = 9; x <= 56; x++) {
            for (int z = 9; z <= 56; z++) {
                BlockPos p = helper.absolutePos(new BlockPos(x, FEET, z));
                BlockState s = level.getBlockState(p);
                Block b = s.getBlock();
                GrownLilyBlock grown = b instanceof GrownLilyBlock g ? g : b instanceof LilyYoungBlock y ? y.grown() : null;
                if (grown == null) {
                    continue;
                }
                roots++;
                String what = b + " at " + new BlockPos(x, FEET, z);
                if (b instanceof GrownLilyBlock) {
                    helper.assertTrue(whole(level, p) == null, what + ": " + whole(level, p));
                }
                if (grown instanceof WoodlandBushBlock) {
                    bushes.add(p);
                    helper.assertTrue(!wetWithin.test(p, 4), what + ": a bush within 3 blocks of water, mud or sand");
                    for (int dx = -1; dx <= 1; dx++) {
                        for (int dz = -1; dz <= 1; dz++) {
                            BlockState g = level.getBlockState(p.offset(dx, -1, dz));
                            helper.assertTrue(g.is(Blocks.GRASS_BLOCK) && level.getBlockState(p.offset(dx, 0, dz)).getCollisionShape(level, p).isEmpty(),
                                    what + ": a bush not on level grass at " + dx + "," + dz);
                        }
                    }
                } else if (grown instanceof WoodlandFlowerBlock) {
                    flowers++;
                    helper.assertTrue(!wetWithin.test(p, 1), what + ": a flower by water, mud or sand");
                } else if (grown instanceof com.antcolonies.savanna.block.lily.RiverLilyBlock) {
                    river++;
                    helper.assertTrue(level.getBlockState(p.below()).is(Blocks.GRASS_BLOCK)
                            && com.antcolonies.savanna.block.lily.RiverLilyBlock.waterNear(level, p) != null, what + ": a river lily off the water's grass");
                } else if (grown instanceof BlueNileLotusBlock) {
                    lotus++;
                    helper.assertTrue(level.getFluidState(p.below()).is(net.minecraft.tags.FluidTags.WATER)
                            && grown.unfit(level, p, s) == null, what + ": a lotus off still water");
                } else if (grown instanceof HornedMelonBlock) {
                    melon++;
                    helper.assertTrue(level.getBlockState(p.below()).is(Blocks.GRASS_BLOCK) && !wetWithin.test(p, 2)
                            && waterWithin.test(p, 12), what + ": a horned melon off the open grass near water");
                } else {
                    impala++;
                    helper.assertTrue(!waterWithin.test(p, 8), what + ": an impala lily within 8 blocks of water");
                }
            }
        }
        // the thickets: bushes within 4.3 of each other one clump; clumps 3 free blocks apart (roots 6 apart or more)
        int[] clump = new int[bushes.size()];
        java.util.Arrays.fill(clump, -1);
        int clumps = 0;
        for (int i = 0; i < bushes.size(); i++) {
            if (clump[i] >= 0) {
                continue;
            }
            java.util.ArrayDeque<Integer> todo = new java.util.ArrayDeque<>(java.util.List.of(i));
            clump[i] = clumps;
            while (!todo.isEmpty()) {
                int a = todo.pop();
                for (int j = 0; j < bushes.size(); j++) {
                    if (clump[j] < 0 && bushes.get(a).distSqr(bushes.get(j)) <= 4.3 * 4.3) {
                        clump[j] = clumps;
                        todo.push(j);
                    }
                }
            }
            clumps++;
        }
        for (int i = 0; i < bushes.size(); i++) {
            for (int j = i + 1; j < bushes.size(); j++) {
                BlockPos a = bushes.get(i), c = bushes.get(j);
                int apart = Math.max(Math.abs(a.getX() - c.getX()), Math.abs(a.getZ() - c.getZ()));
                helper.assertTrue(clump[i] == clump[j] || apart >= 6, "bushes of two clumps " + apart + " apart (roots): "
                        + helper.relativePos(a) + ", " + helper.relativePos(c));
            }
        }
        SavannaMod.LOGGER.info("[woodland plants] new land's rules over 9 squares, 3 passes: {} plants said laid, {} found: {} bushes in {} clumps, "
                + "{} flowers, {} river lilies, {} impala lilies", laid, roots, bushes.size(), clumps, flowers, river, impala);
        helper.assertTrue(roots == laid, laid + " plants said laid, " + roots + " found");
        SavannaMod.LOGGER.info("[woodland plants] and {} blue Nile lotuses ({} of them the pan's cluster laid without the dice), {} horned melons",
                lotus, cluster, melon);
        helper.assertTrue(!bushes.isEmpty() && flowers > 0 && river > 0 && impala > 0 && lotus > 0 && melon > 0, "not every kind laid: "
                + bushes.size() + " bushes, " + flowers + " flowers, " + river + " river lilies, " + impala + " impala lilies, " + lotus
                + " lotuses, " + melon + " melons");
        helper.succeed();
    }

    /**
     * New land reads the ground under a tree's crown (BUGS 641): a crown of acacia leaves 5 blocks over a deep field (the
     * mod's own leaves, which Minecraft's height map "without leaves" takes for the ground); under it every spot finder of
     * new land finds the grass as in the open beside it: an impala's and a warthog's stand, a spider's burrow, a raisin
     * bush, a woodland plant's flat soil and a warthog's burrow.
     */
    @GameTest(template = "arena", timeoutTicks = 100, skyAccess = true)
    public static void newLandFindsTheGroundUnderATreesCrown(GameTestHelper helper) {
        TestClock.still(helper, 12.0);
        ServerLevel level = helper.getLevel();
        WarthogBurrowTests.deepField(helper, 0, 0, 48, 48, 4);
        BlockState leaf = com.antcolonies.savanna.registry.AcaciaBlocks.UMBRELLA_THORN.leaves().get().defaultBlockState();
        for (int x = 2; x <= 28; x++) {
            for (int z = 2; z <= 46; z++) {
                level.setBlock(helper.absolutePos(new BlockPos(x, FEET + 5, z)), leaf, 2);
            }
        }
        int sea = Integer.MIN_VALUE / 2;                 // the arena lies under the test world's sea
        int[][] spots = {{14, 14, 1}, {14, 34, 1}, {40, 24, 0}};    // two under the crown, one in the open
        for (int[] s : spots) {
            String where = (s[2] == 1 ? "under the crown" : "in the open") + " at " + s[0] + ", " + s[1];
            BlockPos at = helper.absolutePos(new BlockPos(s[0], FEET, s[1]));
            int x = at.getX(), z = at.getZ();
            BlockPos impala = com.antcolonies.savanna.worldgen.ImpalaHerds.stand(level, x, z);
            helper.assertTrue(at.equals(impala), where + " an impala should stand on the grass, " + impala);
            BlockPos warthog = com.antcolonies.savanna.worldgen.WarthogFamilyFeature.stand(level, x, z);
            helper.assertTrue(at.equals(warthog), where + " a warthog should stand on the grass, " + warthog);
            var spider = com.antcolonies.savanna.worldgen.SpiderBurrowFeature.fits(level, RandomSource.create(5), x, z);
            helper.assertTrue(spider != null, where + " a spider's burrow should fit in the grass");
            BlockPos bush = com.antcolonies.savanna.worldgen.RaisinBushFeature.spot(level, x, z, true);
            helper.assertTrue(at.equals(bush), where + " a raisin bush should stand on the grass, " + bush);
            BlockPos feet = com.antcolonies.savanna.worldgen.WoodlandPlantFeature.feet(level, x, z);
            helper.assertTrue(at.equals(feet) && com.antcolonies.savanna.worldgen.WoodlandPlantFeature.flat(level, feet, false),
                    where + " a woodland plant should find flat soil, its feet at " + feet);
            var burrow = com.antcolonies.savanna.animal.WarthogBurrow.best(level, at, sea, RandomSource.create(7));
            helper.assertTrue(burrow != null, where + " a warthog's burrow should fit in the grass");
        }
        helper.succeed();
    }

    /** The command puts down every stage of every plant: its sprout and young look as their blocks, each grown stage whole. */
    @GameTest(template = "arena", timeoutTicks = 100, skyAccess = true)
    public static void theCommandPutsEveryStageOfEveryPlant(GameTestHelper helper) {
        TestClock.still(helper, 12.0);
        WarthogBurrowTests.deepField(helper, 0, 0, 34, 36, 4);
        ServerLevel level = helper.getLevel();
        for (int k = 0; k < WoodlandPlant.ALL.size(); k++) {
            WoodlandPlant plant = WoodlandPlant.ALL.get(k);
            WoodlandPlantBlocks.PlantBlocks blocks = WoodlandPlantBlocks.of(plant);
            java.util.List<String> stages = new java.util.ArrayList<>(java.util.List.of("sprout", "young"));
            stages.addAll(plant.stages());
            for (int i = 0; i < stages.size(); i++) {
                String stage = stages.get(i);
                int form = i % forms(plant);
                BlockPos at = helper.absolutePos(new BlockPos(2 + 4 * i, FEET, 2 + 4 * k));
                command(level, at, "antcolonies bush " + plant.id() + " " + stage + " " + (form + 1) + " south");
                BlockState s = level.getBlockState(at);
                boolean ok = switch (stage) {
                    case "sprout" -> s.is(blocks.sprout().get()) && s.getValue(blocks.sprout().get().shapeProperty()) == form;
                    case "young" -> s.is(blocks.young().get()) && s.getValue(blocks.young().get().shapeProperty()) == form;
                    default -> s.is(blocks.grown().get()) && stage(plant, s).equals(stage) && whole(level, at) == null
                            && s.getValue(grown(plant).shapeProperty()) == form;
                };
                helper.assertTrue(ok && s.getValue(GrownLilyBlock.FACING) == Direction.SOUTH, "the command's " + plant.id() + " "
                        + stage + " is " + s + (s.getBlock() instanceof GrownLilyBlock ? ": " + whole(level, at) : ""));
            }
        }
        // put again over itself: the old one cleared first, its guards with it
        BlockPos again = helper.absolutePos(new BlockPos(2 + 4 * 3, FEET, 2 + 4 * 5));
        command(level, again, "antcolonies bush natal_plum leafy 3 north");
        helper.assertTrue(whole(level, again) == null && level.getBlockState(again).getValue(WoodlandBushBlock.SHAPE3) == 2,
                "put again: " + level.getBlockState(again) + ", " + whole(level, again));
        helper.succeed();
    }

    // ---- the lotus and the melon (the plan's step 4) ----

    /** A pond of still water one deep from x0, z0 to x1, z1 (relative), on the field's grass level. */
    private static void pond(GameTestHelper helper, int x0, int z0, int x1, int z1) {
        for (int x = x0; x <= x1; x++) {
            for (int z = z0; z <= z1; z++) {
                helper.getLevel().setBlock(helper.absolutePos(new BlockPos(x, GRASS, z)), Blocks.WATER.defaultBlockState(), 2);
            }
        }
    }

    /**
     * The blue Nile lotus: its rhizome takes on still water (not on grass), its three forms by the command stand whole on
     * the water in their guards, walked and swum through; a flower is open by day and shut at night by the test's clock,
     * and looks at the clock again on its own (a scheduled tick); over random ticks its flowers come up and sink only at
     * night, each lasting about its days; broken, its rhizome; with its water gone it goes.
     */
    @GameTest(template = "arena", timeoutTicks = 200, skyAccess = true)
    public static void theLotusFloatsOnStillWaterOpenByDayShutAtNight(GameTestHelper helper) {
        TestClock clock = TestClock.still(helper, 12.0);
        WarthogBurrowTests.deepField(helper, 0, 0, 20, 12, 4);
        pond(helper, 1, 1, 19, 11);
        ServerLevel level = helper.getLevel();
        BlueNileLotusBlock lotus = WoodlandPlantBlocks.LOTUS.get();
        // the command's three forms, at noon: open
        for (int form = 0; form < 3; form++) {
            BlockPos root = helper.absolutePos(new BlockPos(3 + 5 * form, FEET, 3));
            command(level, root.below(), "antcolonies bush blue_nile_lotus bud " + (form + 1) + " " + FACINGS[form].getName());
            BlockState s = level.getBlockState(root);
            helper.assertTrue(s.is(lotus) && whole(level, root) == null && s.getValue(BlueNileLotusBlock.SHAPE3) == form,
                    "the command's lotus form " + (form + 1) + ": " + s + ", " + whole(level, root));
            for (Vec3i o : lotus.shapeOf(s).guards(GrownLilyBlock.quarters(s))) {
                BlockPos p = root.offset(o);
                helper.assertTrue(level.getFluidState(p.below()).is(net.minecraft.tags.FluidTags.WATER)
                        && level.getBlockState(p).getCollisionShape(level, p).isEmpty(), "a lotus pad's guard off the water or solid at " + o);
            }
            helper.assertTrue(level.getBlockTicks().hasScheduledTick(root, lotus), "a lotus in flower does not look at the clock");
            lotus.followTheSun(level, root, s);
            helper.assertTrue(level.getBlockState(root).getValue(BlueNileLotusBlock.STAGE).equals("open"), "a lotus at noon is "
                    + level.getBlockState(root));
        }
        // night: shut; morning (past its own delay): open again
        BlockPos root = helper.absolutePos(new BlockPos(3, FEET, 3));
        clock.skipTo(22.0);
        lotus.followTheSun(level, root, level.getBlockState(root));
        helper.assertTrue(level.getBlockState(root).getValue(BlueNileLotusBlock.STAGE).equals("bud"), "a lotus at 22:00 is "
                + level.getBlockState(root));
        clock.skipTo(7.0);
        lotus.followTheSun(level, root, level.getBlockState(root));
        helper.assertTrue(level.getBlockState(root).getValue(BlueNileLotusBlock.STAGE).equals("open"), "a lotus at 7:00 is "
                + level.getBlockState(root));
        // pads never flower by day; at night a flower comes up and later sinks, each about its days
        RandomSource random = RandomSource.create(9);
        BlockPos pads = helper.absolutePos(new BlockPos(8, FEET, 8));
        lotus.plant(level, pads, lotus.defaultBlockState(), Block.UPDATE_ALL);
        clock.skipTo(12.0);
        for (int i = 0; i < 20_000; i++) {
            level.getBlockState(pads).randomTick(level, pads, random);
        }
        helper.assertTrue(level.getBlockState(pads).getValue(BlueNileLotusBlock.STAGE).equals("pad"), "a flower came up by day");
        clock.skipTo(0.0);
        long[] ticks = new long[2];
        int[] seen = new int[2];
        String was = "pad";
        int since = 0;
        for (int i = 0; i < 2_000_000 && seen[1] < 100; i++) {
            level.getBlockState(pads).randomTick(level, pads, random);
            since++;
            String now = level.getBlockState(pads).getValue(BlueNileLotusBlock.STAGE);
            if (!now.equals(was)) {
                int k = was.equals("pad") ? 0 : 1;
                ticks[k] += since;
                seen[k]++;
                since = 0;
                was = now;
            }
        }
        // at night only: a night is half the random ticks of a day
        double padDays = ticks[0] / (double) seen[0] * 2 / GrownLilyBlock.TICKS_A_DAY, flowerDays = ticks[1] / (double) seen[1] * 2
                / GrownLilyBlock.TICKS_A_DAY;
        SavannaMod.LOGGER.info("[woodland plants] the lotus: pads {} days, a flower {} days on average", String.format("%.2f", padDays),
                String.format("%.2f", flowerDays));
        helper.assertTrue(Math.abs(padDays - BlueNileLotusBlock.PAD_DAYS) < 0.25 * BlueNileLotusBlock.PAD_DAYS
                && Math.abs(flowerDays - BlueNileLotusBlock.FLOWER_DAYS) < 0.25 * BlueNileLotusBlock.FLOWER_DAYS,
                "the lotus's days: pads " + padDays + ", a flower " + flowerDays);
        // its rhizome, used looking down as a lily pad is: on still water yes, on grass no
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        BlockPos grass = helper.absolutePos(new BlockPos(0, GRASS, 0));
        ItemStack rhizome = new ItemStack(SavannaItems.BLUE_NILE_LOTUS_RHIZOME.get(), 2);
        player.setItemInHand(InteractionHand.MAIN_HAND, rhizome);
        player.moveTo(Vec3.atBottomCenterOf(grass.above(2)), 0, 90);
        rhizome.use(level, player, InteractionHand.MAIN_HAND);
        helper.assertTrue(rhizome.getCount() == 2 && !level.getBlockState(grass.above()).is(lotus), "a rhizome took on grass");
        BlockPos water = helper.absolutePos(new BlockPos(13, GRASS, 8));
        player.moveTo(Vec3.atBottomCenterOf(water.above(2)), 0, 90);
        var r = rhizome.use(level, player, InteractionHand.MAIN_HAND);
        helper.assertTrue(r.getResult().consumesAction() && rhizome.getCount() == 1 && level.getBlockState(water.above()).is(lotus)
                && whole(level, water.above()) == null, "a rhizome on still water: " + r.getResult() + ", "
                + level.getBlockState(water.above()) + ", " + whole(level, water.above()));
        // broken: its rhizome; its water gone: it goes
        BlockPos broken = helper.absolutePos(new BlockPos(13, FEET, 3));
        level.destroyBlock(broken, true);
        helper.assertTrue(gone(level, broken) && lying(level, broken, SavannaItems.BLUE_NILE_LOTUS_RHIZOME.get()) == 1,
                "a broken lotus: gone " + gone(level, broken));
        sweep(level, broken);
        level.setBlock(water, Blocks.DIRT.defaultBlockState(), Block.UPDATE_ALL);
        helper.assertTrue(!level.getBlockState(water.above()).is(lotus), "a lotus stayed with no water under it");
        helper.succeed();
    }

    /**
     * The horned melon: its seed plants a sprout with the grown vine's guards (not on stone); the command's three forms
     * stand whole, walked through; on random ticks its round goes sprout, vine, flowering, unripe, ripe and back to vine,
     * each stage about its days; picked ripe it gives 2 or 3 melons and is a vine again; a melon is cut into 4 slices and
     * a slice into a seed; broken ripe, 3 seeds and its melons; a fire burns it to a sprout.
     */
    @GameTest(template = "arena", timeoutTicks = 200, skyAccess = true)
    public static void theHornedMelonGrowsIsPickedBackToVineAndSliced(GameTestHelper helper) {
        TestClock.still(helper, 12.0);
        WarthogBurrowTests.deepField(helper, 0, 0, 24, 16, 4);
        ServerLevel level = helper.getLevel();
        HornedMelonBlock melon = WoodlandPlantBlocks.MELON.get();
        Cow cow = EntityType.COW.create(level);
        helper.assertTrue(cow != null, "no cow");
        cow.moveTo(Vec3.atBottomCenterOf(helper.absolutePos(new BlockPos(0, FEET, 0))));
        for (int form = 0; form < 3; form++) {
            BlockPos root = helper.absolutePos(new BlockPos(3 + 5 * form, FEET, 3));
            command(level, root, "antcolonies bush horned_melon ripe " + (form + 1) + " " + FACINGS[form].getName());
            BlockState s = level.getBlockState(root);
            helper.assertTrue(s.is(melon) && whole(level, root) == null && s.getValue(HornedMelonBlock.SHAPE3) == form,
                    "the command's melon form " + (form + 1) + ": " + s + ", " + whole(level, root));
            helper.assertTrue(WalkNodeEvaluator.getPathTypeStatic(cow, root) != PathType.BLOCKED, "a melon vine is a wall to routes");
        }
        // picked ripe: 2 or 3 melons, a vine again; unripe: nothing
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        BlockPos root = helper.absolutePos(new BlockPos(3, FEET, 3));
        player.moveTo(Vec3.atBottomCenterOf(root.south(2)));
        InteractionResult r = level.getBlockState(root).useWithoutItem(level, player, new BlockHitResult(Vec3.atCenterOf(root), Direction.SOUTH, root, false));
        int got = lying(level, root, SavannaItems.HORNED_MELON.get());
        helper.assertTrue(r.consumesAction() && got >= 2 && got <= 3 && melon.stageName(level.getBlockState(root)).equals("vine"),
                "a ripe melon picked: " + r + ", " + got + " melons, then " + level.getBlockState(root));
        sweep(level, root);
        r = level.getBlockState(root).useWithoutItem(level, player, new BlockHitResult(Vec3.atCenterOf(root), Direction.SOUTH, root, false));
        helper.assertTrue(!r.consumesAction() && lying(level, root, SavannaItems.HORNED_MELON.get()) == 0, "a vine gave melons");
        // broken ripe: 3 seeds and its melons
        BlockPos ripe = helper.absolutePos(new BlockPos(8, FEET, 3));
        level.destroyBlock(ripe, true);
        int melons = lying(level, ripe, SavannaItems.HORNED_MELON.get());
        helper.assertTrue(gone(level, ripe) && lying(level, ripe, SavannaItems.HORNED_MELON_SEEDS.get()) == 3 && melons >= 2 && melons <= 3,
                "a broken ripe melon: gone " + gone(level, ripe) + ", " + melons + " melons");
        sweep(level, ripe);
        // slices and seeds (crafting, as Minecraft's melon)
        var recipes = level.getRecipeManager();
        var slice = recipes.getRecipeFor(net.minecraft.world.item.crafting.RecipeType.CRAFTING,
                net.minecraft.world.item.crafting.CraftingInput.of(1, 1, java.util.List.of(new ItemStack(SavannaItems.HORNED_MELON.get()))), level);
        helper.assertTrue(slice.isPresent() && slice.get().value().getResultItem(level.registryAccess()).is(SavannaItems.HORNED_MELON_SLICE.get())
                && slice.get().value().getResultItem(level.registryAccess()).getCount() == 4, "a melon is not cut into 4 slices");
        var seed = recipes.getRecipeFor(net.minecraft.world.item.crafting.RecipeType.CRAFTING,
                net.minecraft.world.item.crafting.CraftingInput.of(1, 1, java.util.List.of(new ItemStack(SavannaItems.HORNED_MELON_SLICE.get()))), level);
        helper.assertTrue(seed.isPresent() && seed.get().value().getResultItem(level.registryAccess()).is(SavannaItems.HORNED_MELON_SEEDS.get()),
                "a slice does not give a seed");
        helper.assertTrue(new ItemStack(SavannaItems.HORNED_MELON_SLICE.get()).get(DataComponents.FOOD) != null, "a slice is not food");
        // a seed: not on stone; on grass a sprout in the grown vine's guards
        ItemStack seeds = new ItemStack(SavannaItems.HORNED_MELON_SEEDS.get(), 2);
        player.setItemInHand(InteractionHand.MAIN_HAND, seeds);
        BlockPos stone = helper.absolutePos(new BlockPos(20, GRASS, 12));
        level.setBlock(stone, Blocks.STONE.defaultBlockState(), Block.UPDATE_ALL);
        r = seeds.useOn(new UseOnContext(player, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(stone).add(0, 0.5, 0), Direction.UP, stone, false)));
        helper.assertTrue(!r.consumesAction() && seeds.getCount() == 2, "a melon seed took on stone");
        BlockPos ground = helper.absolutePos(new BlockPos(8, GRASS, 11));
        r = seeds.useOn(new UseOnContext(player, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(ground).add(0, 0.5, 0), Direction.UP, ground, false)));
        BlockPos sprout = ground.above();
        helper.assertTrue(r.consumesAction() && seeds.getCount() == 1 && level.getBlockState(sprout).is(melon)
                && melon.stageName(level.getBlockState(sprout)).equals("sprout") && whole(level, sprout) == null,
                "a melon seed on grass: " + r + ", " + level.getBlockState(sprout) + ", " + whole(level, sprout));
        // its round on random ticks
        RandomSource random = RandomSource.create(3);
        java.util.List<String> stages = HornedMelonBlock.STAGE.names();
        long[] ticks = new long[stages.size()];
        int[] seen = new int[stages.size()];
        String was = "sprout";
        int since = 0, rounds = 0;
        for (int i = 0; i < 2_000_000 && rounds < 150; i++) {
            level.getBlockState(sprout).randomTick(level, sprout, random);
            since++;
            String now = melon.stageName(level.getBlockState(sprout));
            if (now.equals(was)) {
                continue;
            }
            helper.assertTrue(now.equals(HornedMelonBlock.next(was)), "the melon went from " + was + " to " + now);
            ticks[stages.indexOf(was)] += since;
            seen[stages.indexOf(was)]++;
            since = 0;
            was = now;
            if (now.equals("vine")) {
                rounds++;
            }
        }
        StringBuilder log = new StringBuilder();
        for (int k = 1; k < stages.size(); k++) {
            double mean = ticks[k] / (double) seen[k] / GrownLilyBlock.TICKS_A_DAY;
            float want = HornedMelonBlock.DAYS.get(stages.get(k));
            log.append(' ').append(stages.get(k)).append(String.format(" %.2f", mean));
            helper.assertTrue(Math.abs(mean - want) < 0.25 * want, "the melon's " + stages.get(k) + " lasted " + mean + " days, " + want + " wanted");
        }
        SavannaMod.LOGGER.info("[woodland plants] the horned melon, 150 rounds, the stages' mean days:{}", log);
        // a fire beside it: a sprout again, its guards kept
        level.setBlock(sprout, melon.at(level.getBlockState(sprout), "unripe"), Block.UPDATE_ALL);
        com.antcolonies.savanna.block.plant.WoodlandPlants.fireBeside(level, sprout.above(), Blocks.FIRE.defaultBlockState());
        helper.assertTrue(melon.stageName(level.getBlockState(sprout)).equals("sprout") && whole(level, sprout) == null,
                "a fire beside a melon left " + level.getBlockState(sprout));
        helper.succeed();
    }
}
