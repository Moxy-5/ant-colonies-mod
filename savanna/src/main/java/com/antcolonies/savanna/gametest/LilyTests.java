package com.antcolonies.savanna.gametest;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import com.antcolonies.gametest.TestClock;
import com.antcolonies.season.Seasons;
import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.block.bush.PlantGuardBlock;
import com.antcolonies.savanna.block.lily.GrownLilyBlock;
import com.antcolonies.savanna.block.lily.ImpalaLilyBlock;
import com.antcolonies.savanna.block.lily.ImpalaLilyStage;
import com.antcolonies.savanna.block.lily.LilyShape;
import com.antcolonies.savanna.block.lily.LilyYoungBlock;
import com.antcolonies.savanna.block.lily.RiverLilyBlock;
import com.antcolonies.savanna.block.lily.RiverLilyStage;
import com.antcolonies.savanna.registry.LilyBlocks;
import com.antcolonies.savanna.registry.SavannaItems;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Vec3i;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Cow;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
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
 * The savanna lilies in the game (the plan's step 2, {@code docs/plans/lilies-and-moth.md}): a grown river lily standing
 * in its block and the guard over it (walked through, broken whole, its corm dropped); an impala lily in every form and
 * turn standing in exactly its shape's guards (its trunk a wall two blocks tall, its crown not), broken whole with its
 * seeds; both rounds on random ticks (the river lily's nectar full as its flowers open, sipped and filled again in the
 * morning; the dry season holding its flowers and its young); the young growing into grown ones only with room; the corm
 * taking only by water and the seed on dirt or sand, a one-sided river lily leaning over the water; fire burning a river
 * lily to a stub and sparing the impala lily; the command putting every stage. Each test lays its own field
 * ({@link WarthogBurrowTests#deepField}) with its own clock.
 */
@GameTestHolder(SavannaMod.MODID)
@PrefixGameTestTemplate(false)
public class LilyTests {
    static final int FEET = WarthogBurrowTests.FEET, GRASS = WarthogBurrowTests.GRASS;
    private static final Direction[] FACINGS = {Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST};

    static BlockState river(int shape, Direction facing, RiverLilyStage stage) {
        return LilyBlocks.RIVER_LILY.get().defaultBlockState().setValue(GrownLilyBlock.SHAPE, shape).setValue(GrownLilyBlock.FACING, facing)
                .setValue(RiverLilyBlock.STAGE, stage).setValue(RiverLilyBlock.NECTAR, stage.open() ? RiverLilyBlock.FULL : 0);
    }

    static BlockState impala(int shape, Direction facing, ImpalaLilyStage stage) {
        return LilyBlocks.IMPALA_LILY.get().defaultBlockState().setValue(GrownLilyBlock.SHAPE, shape).setValue(GrownLilyBlock.FACING, facing)
                .setValue(ImpalaLilyBlock.STAGE, stage);
    }

    private static void command(ServerLevel level, BlockPos at, String command) {
        var source = level.getServer().createCommandSourceStack().withLevel(level).withSuppressedOutput()
                .withPosition(Vec3.atBottomCenterOf(at));
        level.getServer().getCommands().performPrefixedCommand(source, command);
    }

    /** null when the grown lily at root stands whole: its block, a guard pointing back at it in each of its shape's guard blocks and none elsewhere round it. */
    static String whole(ServerLevel level, BlockPos root) {
        BlockState state = level.getBlockState(root);
        if (!(state.getBlock() instanceof GrownLilyBlock lily)) {
            return "no lily at its root: " + state;
        }
        Set<Vec3i> want = new HashSet<>(lily.shapeOf(state).guards(GrownLilyBlock.quarters(state)));
        for (int y = 0; y <= 1; y++) {
            for (int x = -1; x <= 1; x++) {
                for (int z = -1; z <= 1; z++) {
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

    /** Whether nothing of a lily (grown, young or a guard) is left round root. */
    private static boolean gone(ServerLevel level, BlockPos root) {
        for (int y = 0; y <= 1; y++) {
            for (int x = -1; x <= 1; x++) {
                for (int z = -1; z <= 1; z++) {
                    Block b = level.getBlockState(root.offset(x, y, z)).getBlock();
                    if (b instanceof GrownLilyBlock || b instanceof LilyYoungBlock || b instanceof PlantGuardBlock) {
                        return false;
                    }
                }
            }
        }
        return true;
    }

    private static boolean same(AABB a, AABB b) {
        return Math.abs(a.minX - b.minX) < 1e-6 && Math.abs(a.minY - b.minY) < 1e-6 && Math.abs(a.minZ - b.minZ) < 1e-6
                && Math.abs(a.maxX - b.maxX) < 1e-6 && Math.abs(a.maxY - b.maxY) < 1e-6 && Math.abs(a.maxZ - b.maxZ) < 1e-6;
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

    private static Cow cow(GameTestHelper helper, BlockPos at) {
        Cow cow = EntityType.COW.create(helper.getLevel());
        helper.assertTrue(cow != null, "no cow");
        cow.moveTo(Vec3.atBottomCenterOf(at));
        return cow;
    }

    /**
     * A river lily put down by the command stands in its block and the guard over it (its spikes reaching up into it),
     * outlined as one from either; it is walked through (no collision, neither block a wall to routes). Broken from its
     * guard or its root, the whole plant goes and drops its corm; the spreading form stands in its own guards; dug out
     * from under, it goes; it grows on grass or dirt, not on stone.
     */
    @GameTest(template = "arena", timeoutTicks = 100, skyAccess = true)
    public static void aRiverLilyStandsIsWalkedThroughAndBreaksWhole(GameTestHelper helper) {
        TestClock.still(helper, 12.0);
        WarthogBurrowTests.deepField(helper, 0, 0, 16, 10, 4);
        ServerLevel level = helper.getLevel();
        BlockPos root = helper.absolutePos(new BlockPos(4, FEET, 5));
        command(level, root, "antcolonies bush river_lily full 1 north");
        helper.assertTrue(whole(level, root) == null, "the command's river lily: " + whole(level, root));
        BlockState s = level.getBlockState(root);
        helper.assertTrue(s.is(LilyBlocks.RIVER_LILY.get()) && s.getValue(GrownLilyBlock.SHAPE) == 0
                && s.getValue(GrownLilyBlock.FACING) == Direction.NORTH && s.getValue(RiverLilyBlock.STAGE) == RiverLilyStage.FULL
                && s.getValue(RiverLilyBlock.NECTAR) == RiverLilyBlock.FULL, "the command's river lily is " + s);
        AABB outline = s.getShape(level, root).bounds().move(root);
        helper.assertTrue(outline.maxY > root.getY() + 1.0, "its spikes do not reach over its block: " + outline);
        BlockPos guard = root.above();
        AABB seen = level.getBlockState(guard).getShape(level, guard).bounds().move(guard);
        helper.assertTrue(same(seen, outline), "its guard outlines " + seen + ", the lily " + outline);
        helper.assertTrue(s.getCollisionShape(level, root).isEmpty(), "a river lily is solid");
        Cow cow = cow(helper, root.offset(-4, 0, 0));
        for (BlockPos p : List.of(root, guard)) {
            PathType type = WalkNodeEvaluator.getPathTypeStatic(cow, p);
            helper.assertTrue(type != PathType.BLOCKED, "a river lily's block at " + p.subtract(root) + " is a wall to a route");
        }
        // broken from its guard: the whole plant, one corm
        level.destroyBlock(guard, true);
        helper.assertTrue(gone(level, root), "its guard broken left the lily");
        helper.assertTrue(lying(level, root, SavannaItems.RIVER_LILY_CORM.get()) == 1, "it dropped "
                + lying(level, root, SavannaItems.RIVER_LILY_CORM.get()) + " corms (1 wanted)");
        sweep(level, root);
        // broken at its root: its guard goes too
        command(level, root, "antcolonies bush river_lily leafy 2 east");
        helper.assertTrue(whole(level, root) == null, "the second river lily: " + whole(level, root));
        level.destroyBlock(root, true);
        helper.assertTrue(gone(level, root), "its root broken left its guard");
        helper.assertTrue(lying(level, root, SavannaItems.RIVER_LILY_CORM.get()) == 1, "its root dropped "
                + lying(level, root, SavannaItems.RIVER_LILY_CORM.get()) + " corms (1 wanted)");
        sweep(level, root);
        // the spreading form stands in its own guards (Neon's, 2026-12-07, 1.16 tall: one over it; the first was 0.94, none);
        // dug out from under, it goes
        BlockPos second = helper.absolutePos(new BlockPos(10, FEET, 5));
        command(level, second, "antcolonies bush river_lily seed 3 east");
        helper.assertTrue(whole(level, second) == null, "the spreading lily: " + whole(level, second));
        level.destroyBlock(second.below(), false);
        helper.assertTrue(gone(level, second), "a river lily with its soil dug out still stands");
        level.setBlock(second.below(), Blocks.STONE.defaultBlockState(), Block.UPDATE_ALL);
        BlockState grown = river(0, Direction.NORTH, RiverLilyStage.LEAFY);
        helper.assertTrue(LilyBlocks.RIVER_LILY.get().unfit(level, second, grown) != null, "a river lily would grow on stone");
        level.setBlock(second.below(), Blocks.GRASS_BLOCK.defaultBlockState(), Block.UPDATE_ALL);
        helper.assertTrue(LilyBlocks.RIVER_LILY.get().unfit(level, second, grown) == null, "a river lily does not fit on grass: "
                + LilyBlocks.RIVER_LILY.get().unfit(level, second, grown));
        level.setBlock(second.above(), Blocks.OAK_PLANKS.defaultBlockState(), Block.UPDATE_ALL);
        helper.assertTrue(LilyBlocks.RIVER_LILY.get().unfit(level, second, grown) != null, "a river lily fits under a plank");
        helper.succeed();
    }

    /**
     * An impala lily in each of its five forms and four turns (put down by the command) stands in exactly its shape's
     * guards, outlined as one from every block of it. Its trunk is solid (a post 0.75 blocks tall) and a wall to routes two
     * blocks high (its root and the guard over it); the rest of its crown is not. Broken from any block, the whole plant
     * goes: one seed from a flowering one, three from one in pods.
     */
    @GameTest(template = "arena", timeoutTicks = 100, skyAccess = true)
    public static void anImpalaLilyStandsInEveryFormAndTurnAndBreaksWhole(GameTestHelper helper) {
        TestClock.still(helper, 12.0);
        WarthogBurrowTests.deepField(helper, 0, 0, 20, 16, 4);
        ServerLevel level = helper.getLevel();
        Cow cow = cow(helper, helper.absolutePos(new BlockPos(0, FEET, 0)));
        for (int form = 0; form < LilyShape.FORMS; form++) {
            for (int q = 0; q < 4; q++) {
                BlockPos root = helper.absolutePos(new BlockPos(2 + 4 * form, FEET, 2 + 4 * q));
                command(level, root, "antcolonies bush impala_lily flowering " + (form + 1) + " " + FACINGS[q].getName());
                String what = "the impala lily of form " + (form + 1) + " facing " + FACINGS[q].getName();
                helper.assertTrue(whole(level, root) == null, what + ": " + whole(level, root));
                BlockState s = level.getBlockState(root);
                helper.assertTrue(s.getValue(GrownLilyBlock.SHAPE) == form && s.getValue(GrownLilyBlock.FACING) == FACINGS[q]
                        && s.getValue(ImpalaLilyBlock.STAGE) == ImpalaLilyStage.FLOWERING, what + " is " + s);
                AABB outline = s.getShape(level, root).bounds().move(root);
                AABB trunk = s.getCollisionShape(level, root).bounds();
                helper.assertTrue(Math.abs(trunk.maxY - ImpalaLilyBlock.TRUNK_TALL) < 1e-6 && trunk.getXsize() == 0.5, what
                        + ": its trunk is " + trunk);
                helper.assertTrue(WalkNodeEvaluator.getPathTypeStatic(cow, root) == PathType.BLOCKED, what + ": its trunk is no wall");
                for (Vec3i o : LilyBlocks.IMPALA_LILY.get().shapeOf(s).guards(GrownLilyBlock.quarters(s))) {
                    BlockPos p = root.offset(o);
                    BlockState g = level.getBlockState(p);
                    AABB seen = g.getShape(level, p).bounds().move(p);
                    helper.assertTrue(same(seen, outline), what + ": its guard at " + o + " outlines " + seen + ", the lily " + outline);
                    helper.assertTrue(g.getCollisionShape(level, p).isEmpty(), what + ": its guard at " + o + " is solid");
                    PathType type = WalkNodeEvaluator.getPathTypeStatic(cow, p);
                    boolean wall = o.getX() == 0 && o.getZ() == 0;
                    helper.assertTrue((type == PathType.BLOCKED) == wall, what + ": its guard at " + o + " is " + type + " to a route");
                }
            }
        }
        // broken from a guard in pods: the whole plant, three seeds
        BlockPos root = helper.absolutePos(new BlockPos(2, FEET, 2));
        level.setBlock(root, level.getBlockState(root).setValue(ImpalaLilyBlock.STAGE, ImpalaLilyStage.PODS), Block.UPDATE_CLIENTS);
        Vec3i first = LilyBlocks.IMPALA_LILY.get().shapeOf(level.getBlockState(root)).guards(0).get(0);
        level.destroyBlock(root.offset(first), true);
        helper.assertTrue(gone(level, root), "a guard broken left the impala lily");
        helper.assertTrue(lying(level, root, SavannaItems.IMPALA_LILY_SEED.get()) == 3, "one in pods dropped "
                + lying(level, root, SavannaItems.IMPALA_LILY_SEED.get()) + " seeds (3 wanted)");
        sweep(level, root);
        // broken at its root while flowering: one seed
        BlockPos other = helper.absolutePos(new BlockPos(2, FEET, 10));
        level.destroyBlock(other, true);
        helper.assertTrue(gone(level, other), "its root broken left its guards");
        helper.assertTrue(lying(level, other, SavannaItems.IMPALA_LILY_SEED.get()) == 1, "a flowering one dropped "
                + lying(level, other, SavannaItems.IMPALA_LILY_SEED.get()) + " seeds (1 wanted)");
        helper.succeed();
    }

    /**
     * A river lily's round on random ticks (a fixed random, so the same every run): leafy, buds, early, full, late, seed,
     * leafy, 200 rounds, each stage lasting its days on average (within 25%), its nectar full (3 sips) through its open
     * stages and none after. Sipped dry, it fills again only in the morning (by the shared day clock). In the dry season
     * a leafy one does not flower and a young one does not grow.
     */
    @GameTest(template = "arena", timeoutTicks = 100, skyAccess = true)
    public static void aRiverLilyGoesRoundItsStagesFullOfNectar(GameTestHelper helper) {
        TestClock clock = TestClock.still(helper, 12.0);
        WarthogBurrowTests.deepField(helper, 0, 0, 10, 10, 4);
        ServerLevel level = helper.getLevel();
        BlockPos root = helper.absolutePos(new BlockPos(5, FEET, 5));
        LilyBlocks.RIVER_LILY.get().plant(level, root, river(0, Direction.NORTH, RiverLilyStage.LEAFY), Block.UPDATE_ALL);
        RandomSource random = RandomSource.create(42);
        long[] ticks = new long[RiverLilyStage.values().length];
        int[] seen = new int[ticks.length];
        RiverLilyStage was = RiverLilyStage.LEAFY;
        int since = 0, rounds = 0;
        for (int i = 0; i < 1_000_000 && rounds < 200; i++) {
            level.getBlockState(root).randomTick(level, root, random);
            since++;
            BlockState now = level.getBlockState(root);
            RiverLilyStage stage = now.getValue(RiverLilyBlock.STAGE);
            if (stage == was) {
                continue;
            }
            helper.assertTrue(stage == was.next(), was.getSerializedName() + " went on to " + stage.getSerializedName());
            int want = stage.open() ? RiverLilyBlock.FULL : 0;
            helper.assertTrue(now.getValue(RiverLilyBlock.NECTAR) == want, stage.getSerializedName() + " came with "
                    + now.getValue(RiverLilyBlock.NECTAR) + " sips of nectar (" + want + " wanted)");
            ticks[was.ordinal()] += since;
            seen[was.ordinal()]++;
            since = 0;
            was = stage;
            if (stage == RiverLilyStage.LEAFY) {
                rounds++;
            }
        }
        helper.assertTrue(rounds == 200, "only " + rounds + " rounds");
        StringBuilder days = new StringBuilder();
        for (RiverLilyStage s : RiverLilyStage.values()) {
            double mean = ticks[s.ordinal()] / (double) seen[s.ordinal()] / GrownLilyBlock.TICKS_A_DAY;
            days.append(' ').append(s.getSerializedName()).append(String.format(" %.2f", mean));
            helper.assertTrue(Math.abs(mean - s.days) < 0.25 * s.days, s.getSerializedName() + " lasted " + mean + " days on average, "
                    + s.days + " wanted");
        }
        SavannaMod.LOGGER.info("[lilies] the river lily's 200 rounds, the stages' mean days:{}", days);
        // three sips, then none; at noon it stays dry, the next morning it is full again
        level.setBlock(root, river(0, Direction.NORTH, RiverLilyStage.FULL), Block.UPDATE_CLIENTS);
        for (int i = 0; i < RiverLilyBlock.FULL; i++) {
            helper.assertTrue(RiverLilyBlock.sip(level, root), "sip " + (i + 1) + " of " + RiverLilyBlock.FULL + " not there");
        }
        helper.assertTrue(!RiverLilyBlock.sip(level, root), "a fourth sip from a plant holding three");
        for (int i = 0; i < 40; i++) {
            level.getBlockState(root).randomTick(level, root, random);
        }
        helper.assertTrue(level.getBlockState(root).getValue(RiverLilyBlock.NECTAR) == 0, "sipped dry, it filled again in the afternoon: "
                + level.getBlockState(root));
        clock.skipTo(8.0);
        level.setBlock(root, river(0, Direction.NORTH, RiverLilyStage.FULL).setValue(RiverLilyBlock.NECTAR, 0), Block.UPDATE_CLIENTS);
        level.getBlockState(root).randomTick(level, root, random);
        BlockState morning = level.getBlockState(root);
        helper.assertTrue(morning.getValue(RiverLilyBlock.STAGE).open() && morning.getValue(RiverLilyBlock.NECTAR) == RiverLilyBlock.FULL,
                "in the morning it is " + morning);
        level.setBlock(root, river(0, Direction.NORTH, RiverLilyStage.BUDS), Block.UPDATE_CLIENTS);
        helper.assertTrue(!RiverLilyBlock.sip(level, root), "a sip from a lily in bud");
        // the dry season: no flowers on a leafy one, no growing for a young one
        BlockPos young = helper.absolutePos(new BlockPos(2, FEET, 2));
        level.setBlock(young, LilyBlocks.RIVER_LILY_YOUNG.get().defaultBlockState(), Block.UPDATE_ALL);
        level.setBlock(root, river(0, Direction.NORTH, RiverLilyStage.LEAFY), Block.UPDATE_CLIENTS);
        Seasons.setForTests(Seasons.Season.DRY);
        try {
            for (int i = 0; i < 3000; i++) {
                level.getBlockState(root).randomTick(level, root, random);
                level.getBlockState(young).randomTick(level, young, random);
            }
            helper.assertTrue(level.getBlockState(root).getValue(RiverLilyBlock.STAGE) == RiverLilyStage.LEAFY,
                    "a leafy river lily flowered in the dry season");
            helper.assertTrue(level.getBlockState(young).is(LilyBlocks.RIVER_LILY_YOUNG.get()), "a young river lily grew in the dry season: "
                    + level.getBlockState(young));
        } finally {
            Seasons.setForTests(null);
        }
        helper.succeed();
    }

    /**
     * An impala lily's round on random ticks: leafy, buds, flowering, pods, leafy, 200 rounds, each stage its days on
     * average (within 25%); all year for now, so a leafy one flowers in the dry season too.
     */
    @GameTest(template = "arena", timeoutTicks = 100, skyAccess = true)
    public static void anImpalaLilyGoesRoundItsStagesAllYear(GameTestHelper helper) {
        TestClock.still(helper, 12.0);
        WarthogBurrowTests.deepField(helper, 0, 0, 10, 10, 4);
        ServerLevel level = helper.getLevel();
        BlockPos root = helper.absolutePos(new BlockPos(5, FEET, 5));
        LilyBlocks.IMPALA_LILY.get().plant(level, root, impala(1, Direction.EAST, ImpalaLilyStage.LEAFY), Block.UPDATE_ALL);
        RandomSource random = RandomSource.create(42);
        long[] ticks = new long[ImpalaLilyStage.values().length];
        int[] seen = new int[ticks.length];
        ImpalaLilyStage was = ImpalaLilyStage.LEAFY;
        int since = 0, rounds = 0;
        for (int i = 0; i < 1_000_000 && rounds < 200; i++) {
            level.getBlockState(root).randomTick(level, root, random);
            since++;
            ImpalaLilyStage stage = level.getBlockState(root).getValue(ImpalaLilyBlock.STAGE);
            if (stage == was) {
                continue;
            }
            helper.assertTrue(stage == was.next(), was.getSerializedName() + " went on to " + stage.getSerializedName());
            ticks[was.ordinal()] += since;
            seen[was.ordinal()]++;
            since = 0;
            was = stage;
            if (stage == ImpalaLilyStage.LEAFY) {
                rounds++;
            }
        }
        helper.assertTrue(rounds == 200, "only " + rounds + " rounds");
        StringBuilder days = new StringBuilder();
        for (ImpalaLilyStage s : ImpalaLilyStage.values()) {
            double mean = ticks[s.ordinal()] / (double) seen[s.ordinal()] / GrownLilyBlock.TICKS_A_DAY;
            days.append(' ').append(s.getSerializedName()).append(String.format(" %.2f", mean));
            helper.assertTrue(Math.abs(mean - s.days) < 0.25 * s.days, s.getSerializedName() + " lasted " + mean + " days on average, "
                    + s.days + " wanted");
        }
        SavannaMod.LOGGER.info("[lilies] the impala lily's 200 rounds, the stages' mean days:{}", days);
        helper.assertTrue(whole(level, root) == null, "after its rounds: " + whole(level, root));
        level.setBlock(root, impala(1, Direction.EAST, ImpalaLilyStage.LEAFY), Block.UPDATE_CLIENTS);
        Seasons.setForTests(Seasons.Season.DRY);
        try {
            for (int i = 0; i < 3000 && level.getBlockState(root).getValue(ImpalaLilyBlock.STAGE) == ImpalaLilyStage.LEAFY; i++) {
                level.getBlockState(root).randomTick(level, root, random);
            }
            helper.assertTrue(level.getBlockState(root).getValue(ImpalaLilyBlock.STAGE) == ImpalaLilyStage.BUDS,
                    "a leafy impala lily in the dry season is " + level.getBlockState(root));
        } finally {
            Seasons.setForTests(null);
        }
        helper.succeed();
    }

    /**
     * A river lily sprout grows into a young one and that into a grown one, keeping its form and turn; an impala lily
     * seedling the same, its young one growing only when every block of the grown one's guards gives way (a tuft of grass
     * does, a plank does not), the tufts cleared for its guards.
     */
    @GameTest(template = "arena", timeoutTicks = 100, skyAccess = true)
    public static void aYoungLilyGrowsIntoAGrownOneOnlyWithRoom(GameTestHelper helper) {
        TestClock.still(helper, 12.0);
        WarthogBurrowTests.deepField(helper, 0, 0, 12, 8, 4);
        WarthogBurrowTests.tufts(helper, 0, 0, 12, 8);
        ServerLevel level = helper.getLevel();
        BlockPos r = helper.absolutePos(new BlockPos(3, FEET, 4));
        level.setBlock(r, LilyBlocks.RIVER_LILY_SPROUT.get().defaultBlockState().setValue(LilyYoungBlock.SHAPE, 3)
                .setValue(LilyYoungBlock.FACING, Direction.EAST), Block.UPDATE_ALL);
        helper.assertTrue(LilyBlocks.RIVER_LILY_SPROUT.get().grow(level, r, level.getBlockState(r)), "the river lily sprout did not grow");
        BlockState young = level.getBlockState(r);
        helper.assertTrue(young.is(LilyBlocks.RIVER_LILY_YOUNG.get()) && young.getValue(LilyYoungBlock.SHAPE) == 3
                && young.getValue(LilyYoungBlock.FACING) == Direction.EAST, "the sprout grew into " + young);
        helper.assertTrue(LilyBlocks.RIVER_LILY_YOUNG.get().grow(level, r, young), "the young river lily did not grow");
        BlockState grown = level.getBlockState(r);
        helper.assertTrue(whole(level, r) == null && grown.getValue(GrownLilyBlock.SHAPE) == 3
                && grown.getValue(GrownLilyBlock.FACING) == Direction.EAST && grown.getValue(RiverLilyBlock.STAGE) == RiverLilyStage.LEAFY,
                "the young river lily grew into " + grown + ": " + whole(level, r));
        // the impala lily (its first form; one guard of its grown form taken by a plank)
        BlockPos i = helper.absolutePos(new BlockPos(8, FEET, 4));
        level.setBlock(i, LilyBlocks.IMPALA_LILY_SEEDLING.get().defaultBlockState().setValue(LilyYoungBlock.SHAPE, 0)
                .setValue(LilyYoungBlock.FACING, Direction.SOUTH), Block.UPDATE_ALL);
        helper.assertTrue(LilyBlocks.IMPALA_LILY_SEEDLING.get().grow(level, i, level.getBlockState(i)), "the seedling did not grow");
        BlockState iy = level.getBlockState(i);
        helper.assertTrue(iy.is(LilyBlocks.IMPALA_LILY_YOUNG.get()), "the seedling grew into " + iy);
        List<Vec3i> guards = LilyBlocks.IMPALA_LILY.get().shapeOf(impala(0, Direction.SOUTH, ImpalaLilyStage.LEAFY)).guards(2);
        Vec3i up = guards.stream().filter(g -> g.getX() != 0 || g.getZ() != 0).findFirst().orElseThrow();
        level.setBlock(i.offset(up), Blocks.OAK_PLANKS.defaultBlockState(), Block.UPDATE_ALL);
        helper.assertTrue(!LilyBlocks.IMPALA_LILY_YOUNG.get().grow(level, i, iy), "the young impala lily grew over a plank");
        helper.assertTrue(level.getBlockState(i) == iy, "the young impala lily is now " + level.getBlockState(i));
        level.setBlock(i.offset(up), Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        helper.assertTrue(LilyBlocks.IMPALA_LILY_YOUNG.get().grow(level, i, iy), "the young impala lily did not grow with room");
        BlockState ig = level.getBlockState(i);
        helper.assertTrue(whole(level, i) == null && ig.getValue(GrownLilyBlock.SHAPE) == 0 && ig.getValue(GrownLilyBlock.FACING) == Direction.SOUTH
                && ig.getValue(ImpalaLilyBlock.STAGE) == ImpalaLilyStage.LEAFY, "it grew into " + ig + ": " + whole(level, i));
        helper.succeed();
    }

    /**
     * Planting: a corm used on grass far from water does nothing (and is kept); two blocks from water it plants a young
     * river lily (one corm used). A seed plants an impala lily seedling on sand, not on stone. A one-sided river lily put
     * down by water is turned to lean over it, wherever the water lies (its lean within 45 degrees of the water's way).
     */
    @GameTest(template = "arena", timeoutTicks = 100, skyAccess = true)
    public static void aCormTakesOnlyByWaterAndALopsidedLilyLeansOverIt(GameTestHelper helper) {
        TestClock.still(helper, 12.0);
        WarthogBurrowTests.deepField(helper, 0, 0, 20, 14, 4);
        ServerLevel level = helper.getLevel();
        level.setBlock(helper.absolutePos(new BlockPos(4, GRASS, 4)), Blocks.WATER.defaultBlockState(), Block.UPDATE_ALL);
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        player.moveTo(Vec3.atBottomCenterOf(helper.absolutePos(new BlockPos(10, FEET, 2))));
        ItemStack corms = new ItemStack(SavannaItems.RIVER_LILY_CORM.get(), 4);
        player.setItemInHand(InteractionHand.MAIN_HAND, corms);
        BlockPos far = helper.absolutePos(new BlockPos(16, GRASS, 4));
        InteractionResult r = corms.useOn(new UseOnContext(player, InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(far).add(0, 0.5, 0), Direction.UP, far, false)));
        helper.assertTrue(!r.consumesAction() && corms.getCount() == 4 && level.getBlockState(far.above()).isAir(),
                "a corm far from water: " + r + ", " + corms.getCount() + " left, " + level.getBlockState(far.above()));
        BlockPos near = helper.absolutePos(new BlockPos(6, GRASS, 4));
        r = corms.useOn(new UseOnContext(player, InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(near).add(0, 0.5, 0), Direction.UP, near, false)));
        helper.assertTrue(r.consumesAction() && corms.getCount() == 3 && level.getBlockState(near.above()).is(LilyBlocks.RIVER_LILY_YOUNG.get()),
                "a corm two blocks from water: " + r + ", " + corms.getCount() + " left, " + level.getBlockState(near.above()));
        // the seed: on sand, not on stone
        ItemStack seeds = new ItemStack(SavannaItems.IMPALA_LILY_SEED.get(), 2);
        player.setItemInHand(InteractionHand.MAIN_HAND, seeds);
        BlockPos sand = helper.absolutePos(new BlockPos(16, GRASS, 10));
        BlockPos stone = helper.absolutePos(new BlockPos(12, GRASS, 10));
        level.setBlock(sand, Blocks.SAND.defaultBlockState(), Block.UPDATE_ALL);
        level.setBlock(stone, Blocks.STONE.defaultBlockState(), Block.UPDATE_ALL);
        r = seeds.useOn(new UseOnContext(player, InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(stone).add(0, 0.5, 0), Direction.UP, stone, false)));
        helper.assertTrue(!r.consumesAction() && level.getBlockState(stone.above()).isAir(), "a seed took on stone");
        r = seeds.useOn(new UseOnContext(player, InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(sand).add(0, 0.5, 0), Direction.UP, sand, false)));
        helper.assertTrue(r.consumesAction() && seeds.getCount() == 1 && level.getBlockState(sand.above()).is(LilyBlocks.IMPALA_LILY_SEEDLING.get()),
                "a seed on sand: " + r + ", " + level.getBlockState(sand.above()));
        // the one-sided form leans over the water, wherever it lies
        int lopsided = -1;
        for (int n = 0; n < LilyShape.FORMS && lopsided < 0; n++) {
            if (LilyShape.of("river_lily", "grown", n).oneSided()) {
                lopsided = n;
            }
        }
        helper.assertTrue(lopsided >= 0, "no one-sided river lily");
        LilyShape shape = LilyShape.of("river_lily", "grown", lopsided);
        BlockPos at = helper.absolutePos(new BlockPos(14, FEET, 6));
        RandomSource random = RandomSource.create(3);
        for (Vec3i way : List.of(new Vec3i(3, 0, 0), new Vec3i(0, 0, 3), new Vec3i(-3, 0, 0), new Vec3i(0, 0, -3), new Vec3i(2, 0, 2))) {
            BlockPos water = at.offset(way).below();
            level.setBlock(water, Blocks.WATER.defaultBlockState(), Block.UPDATE_ALL);
            Direction facing = RiverLilyBlock.facingToward(level, at, lopsided, random);
            double lean = shape.leaning() + 90.0 * GrownLilyBlock.quarters(river(lopsided, facing, RiverLilyStage.LEAFY));
            double toWater = Math.toDegrees(Math.atan2(way.getZ(), way.getX()));
            double off = Math.abs(Math.IEEEremainder(lean - toWater, 360.0));
            helper.assertTrue(off <= 45.0 + 1e-6, "with the water at " + way + " it faces " + facing + ", leaning " + lean
                    + " degrees, " + off + " off the water's way");
            level.setBlock(water, Blocks.GRASS_BLOCK.defaultBlockState(), Block.UPDATE_ALL);
        }
        helper.succeed();
    }

    /**
     * Fire beside a river lily burns it to a stub, a sprout of its form and turn (its guard gone), which grows back in a
     * few days; a young one burns the same. An impala lily beside a fire is unharmed.
     */
    @GameTest(template = "arena", timeoutTicks = 100, skyAccess = true)
    public static void aFireBurnsARiverLilyToAStubAndSparesTheImpalaLily(GameTestHelper helper) {
        TestClock.still(helper, 12.0);
        WarthogBurrowTests.deepField(helper, 0, 0, 16, 12, 4);
        ServerLevel level = helper.getLevel();
        BlockPos root = helper.absolutePos(new BlockPos(3, FEET, 3));
        LilyBlocks.RIVER_LILY.get().plant(level, root, river(0, Direction.WEST, RiverLilyStage.FULL), Block.UPDATE_ALL);
        BlockPos young = helper.absolutePos(new BlockPos(9, FEET, 3));
        level.setBlock(young, LilyBlocks.RIVER_LILY_YOUNG.get().defaultBlockState().setValue(LilyYoungBlock.SHAPE, 2)
                .setValue(LilyYoungBlock.FACING, Direction.SOUTH), Block.UPDATE_ALL);
        BlockPos tall = helper.absolutePos(new BlockPos(9, FEET, 9));
        BlockState impala = impala(3, Direction.NORTH, ImpalaLilyStage.FLOWERING);
        LilyBlocks.IMPALA_LILY.get().plant(level, tall, impala, Block.UPDATE_ALL);
        helper.assertTrue(whole(level, tall) == null, "the impala lily: " + whole(level, tall));
        // the impala lily's fire on a side its guards leave free (Neon's forms, 2026-12-07, keep blocks round the root)
        BlockPos besideTall = Direction.Plane.HORIZONTAL.stream().map(tall::relative).filter(p -> level.getBlockState(p).isAir())
                .findFirst().orElseThrow(() -> new AssertionError("no free side by the impala lily"));
        for (BlockPos fire : List.of(root.east(), young.east(), besideTall)) {
            helper.assertTrue(level.getBlockState(fire).isAir(), "no room for the fire at " + fire);
            level.setBlock(fire, Blocks.FIRE.defaultBlockState(), Block.UPDATE_ALL);
        }
        BlockState stub = level.getBlockState(root);
        helper.assertTrue(stub.is(LilyBlocks.RIVER_LILY_SPROUT.get()) && stub.getValue(LilyYoungBlock.SHAPE) == 0
                && stub.getValue(LilyYoungBlock.FACING) == Direction.WEST, "a fire beside the river lily left " + stub);
        helper.assertTrue(level.getBlockState(root.above()).isAir(), "the burned lily's guard is left: " + level.getBlockState(root.above()));
        BlockState youngStub = level.getBlockState(young);
        helper.assertTrue(youngStub.is(LilyBlocks.RIVER_LILY_SPROUT.get()) && youngStub.getValue(LilyYoungBlock.SHAPE) == 2
                && youngStub.getValue(LilyYoungBlock.FACING) == Direction.SOUTH, "a fire beside the young lily left " + youngStub);
        helper.assertTrue(level.getBlockState(tall) == impala && whole(level, tall) == null, "the fire harmed the impala lily: "
                + level.getBlockState(tall) + ", " + whole(level, tall));
        for (BlockPos fire : List.of(root.east(), young.east(), besideTall)) {
            level.setBlock(fire, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        }
        RandomSource random = RandomSource.create(7);
        int ticks = 0;
        while (!(level.getBlockState(root).getBlock() instanceof RiverLilyBlock) && ticks < 20_000) {
            level.getBlockState(root).randomTick(level, root, random);
            ticks++;
        }
        float days = ticks / GrownLilyBlock.TICKS_A_DAY;
        SavannaMod.LOGGER.info("[lilies] the burned river lily grew back after {} random ticks ({} days)", ticks, days);
        helper.assertTrue(whole(level, root) == null && level.getBlockState(root).getValue(GrownLilyBlock.SHAPE) == 0,
                "the burned lily grew back as " + level.getBlockState(root) + ": " + whole(level, root));
        helper.assertTrue(days < 20, "the burned lily took " + days + " days to grow back");
        helper.succeed();
    }

    /** The command puts down every stage of both lilies: the small and young looks as their blocks, the grown ones' stages. */
    @GameTest(template = "arena", timeoutTicks = 100, skyAccess = true)
    public static void theCommandPutsEveryStageOfBothLilies(GameTestHelper helper) {
        TestClock.still(helper, 12.0);
        WarthogBurrowTests.deepField(helper, 0, 0, 18, 8, 4);
        ServerLevel level = helper.getLevel();
        String[] river = {"sprout", "young", "leafy", "buds", "early", "full", "late", "seed"};
        for (int k = 0; k < river.length; k++) {
            BlockPos at = helper.absolutePos(new BlockPos(1 + 2 * k, FEET, 2));
            command(level, at, "antcolonies bush river_lily " + river[k] + " " + (k % LilyShape.FORMS + 1) + " south");
            BlockState s = level.getBlockState(at);
            boolean ok = switch (river[k]) {
                case "sprout" -> s.is(LilyBlocks.RIVER_LILY_SPROUT.get());
                case "young" -> s.is(LilyBlocks.RIVER_LILY_YOUNG.get());
                default -> s.is(LilyBlocks.RIVER_LILY.get()) && s.getValue(RiverLilyBlock.STAGE) == RiverLilyStage.byName(river[k])
                        && whole(level, at) == null;
            };
            helper.assertTrue(ok && s.getValue(GrownLilyBlock.SHAPE) == k % LilyShape.FORMS && s.getValue(GrownLilyBlock.FACING) == Direction.SOUTH,
                    "the command's river lily " + river[k] + " is " + s);
        }
        String[] impala = {"seedling", "young", "leafy", "buds", "flowering", "pods"};
        for (int k = 0; k < impala.length; k++) {
            BlockPos at = helper.absolutePos(new BlockPos(1 + 3 * k, FEET, 6));
            command(level, at, "antcolonies bush impala_lily " + impala[k] + " " + (k % LilyShape.FORMS + 1) + " west");
            BlockState s = level.getBlockState(at);
            boolean ok = switch (impala[k]) {
                case "seedling" -> s.is(LilyBlocks.IMPALA_LILY_SEEDLING.get());
                case "young" -> s.is(LilyBlocks.IMPALA_LILY_YOUNG.get());
                default -> s.is(LilyBlocks.IMPALA_LILY.get()) && s.getValue(ImpalaLilyBlock.STAGE) == ImpalaLilyStage.byName(impala[k])
                        && whole(level, at) == null;
            };
            helper.assertTrue(ok && s.getValue(GrownLilyBlock.SHAPE) == k % LilyShape.FORMS && s.getValue(GrownLilyBlock.FACING) == Direction.WEST,
                    "the command's impala lily " + impala[k] + " is " + s);
        }
        // put again over itself: the old one cleared first, its guards with it
        BlockPos again = helper.absolutePos(new BlockPos(1 + 3 * 4, FEET, 6));
        command(level, again, "antcolonies bush impala_lily pods 2 north");
        helper.assertTrue(whole(level, again) == null && level.getBlockState(again).getValue(GrownLilyBlock.SHAPE) == 1,
                "put again: " + level.getBlockState(again) + ", " + whole(level, again));
        helper.succeed();
    }
}
