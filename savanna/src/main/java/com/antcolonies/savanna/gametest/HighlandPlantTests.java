package com.antcolonies.savanna.gametest;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.block.plant.Blooming;
import com.antcolonies.savanna.block.river.CreviceFernBlock;
import com.antcolonies.savanna.block.river.QuiverAloeBlock;
import com.antcolonies.savanna.block.river.SpearTorchBlock;
import com.antcolonies.savanna.registry.GroundBlocks;
import com.antcolonies.savanna.registry.RiverPlantBlocks;
import com.antcolonies.savanna.registry.SavannaItems;
import com.antcolonies.savanna.worldgen.HighlandRivers;
import com.antcolonies.savanna.worldgen.HighlandPlantFeature;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** The highland rivers' small plants ({@code docs/plans/highland.md}, step 7): where new land puts them, how they stand, grow and break. */
@GameTestHolder(SavannaMod.MODID)
@PrefixGameTestTemplate(false)
public class HighlandPlantTests {
    private static final int GRASS = WarthogBurrowTests.GRASS;
    /** The gorge of the first test: water so many columns wide, then its bank, then a wall so high up to the rim. */
    private static final int WATER = 3, BANK = 4, HIGH = 7;

    private static boolean its(BlockState state) {
        return state.is(RiverPlantBlocks.QUIVER_ALOE.get()) || state.is(RiverPlantBlocks.SPEAR_TORCH.get()) || state.is(RiverPlantBlocks.RESTIO_REED.get())
                || state.is(RiverPlantBlocks.CREVICE_FERN.get());
    }

    /**
     * A gorge of three chunks by three, its river along the west, half of it in a fall's spray, through the view new land gives: ferns on its wall only,
     * thicker in the spray; reeds on its bank only; torches and aloes up on the rim only, each whole; and every chunk the same whichever was first.
     */
    @GameTest(template = "arena", timeoutTicks = 400, skyAccess = true)
    public static void thePlantsStandAlongTheRiver(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos a = helper.absolutePos(new BlockPos(0, GRASS, 0)), b = helper.absolutePos(new BlockPos(63, GRASS, 63));
        int x0 = (Math.min(a.getX(), b.getX()) + 15) & ~15, z0 = (Math.min(a.getZ(), b.getZ()) + 15) & ~15, y = a.getY();
        List<Map<BlockPos, BlockState>> both = new ArrayList<>();
        HighlandPlantFeature.Laid laid = HighlandPlantFeature.Laid.NONE;
        for (boolean backwards : new boolean[] {false, true}) {
            for (BlockPos p : BlockPos.betweenClosed(x0, y - 2, z0, x0 + 47, y + HIGH + 10, z0 + 47)) {
                int dx = p.getX() - x0, top = dx < WATER ? y - 1 : dx < WATER + BANK ? y : y + HIGH;
                level.setBlock(p, p.getY() <= top ? (top > y ? GroundBlocks.STEPPE_GRIT : GroundBlocks.WET_GRANITE).get().defaultBlockState()
                        : (p.getY() <= y && dx < WATER ? Blocks.WATER : Blocks.AIR).defaultBlockState(), 2 | 16);
            }
            for (int n = 0; n < 9; n++) {
                int c = backwards ? 8 - n : n, cx = x0 + 16 * (c % 3), cz = z0 + 16 * (c / 3);
                HighlandPlantFeature.Laid here = HighlandPlantFeature.lay(NewLandView.of(level, cx - 16, cz - 16), gorge(cx - 1, cz - 1, x0, y), (x, z) -> z < z0 + 24, cx, cz, y + 2);
                laid = backwards ? laid : laid.and(here);
            }
            Map<BlockPos, BlockState> found = new HashMap<>();
            for (BlockPos p : BlockPos.betweenClosed(x0, y, z0, x0 + 47, y + HIGH + 10, z0 + 47)) {
                if (its(level.getBlockState(p))) {
                    found.put(p.immutable(), level.getBlockState(p));
                }
            }
            both.add(found);
        }
        SavannaMod.LOGGER.info("[highland plants] in a gorge of nine chunks: {}", laid);
        helper.assertTrue(both.get(0).equals(both.get(1)), "other plants when the chunks come the other way round");
        int sprayed = 0, ferns = 0;
        for (Map.Entry<BlockPos, BlockState> e : both.get(0).entrySet()) {
            BlockPos p = e.getKey();
            BlockState state = e.getValue();
            int dx = p.getX() - x0;
            String where = state + " " + dx + " from the river's far side, " + (p.getY() - y) + " up";
            helper.assertTrue(state.canSurvive(level, p), "cannot stay: " + where);
            if (state.is(RiverPlantBlocks.CREVICE_FERN.get())) {
                helper.assertTrue(dx == WATER + BANK - 1 && state.getValue(CreviceFernBlock.FACING) == Direction.WEST && p.getY() <= y + HIGH, "not on the wall: " + where);
                ferns++;
                sprayed += p.getZ() < z0 + 24 ? 1 : 0;
            } else if (state.is(RiverPlantBlocks.RESTIO_REED.get())) {
                helper.assertTrue(dx >= WATER && dx < WATER + 3 && p.getY() == y + 1, "not on the bank: " + where);
            } else {
                helper.assertTrue(dx >= WATER + 5 && p.getY() > y + HIGH, "not up on the rim: " + where);
                if (state.is(RiverPlantBlocks.SPEAR_TORCH.get())) {
                    boolean lower = state.getValue(SpearTorchBlock.HALF) == DoubleBlockHalf.LOWER;
                    helper.assertTrue(both.get(0).get(lower ? p.above() : p.below()) == state.setValue(SpearTorchBlock.HALF, lower ? DoubleBlockHalf.UPPER : DoubleBlockHalf.LOWER), "half a torch: " + where);
                } else {
                    int part = state.getValue(QuiverAloeBlock.PART), blocks = state.getValue(QuiverAloeBlock.SIZE).blocks;
                    helper.assertTrue(part == blocks - 1 || both.get(0).get(p.above()) == state.setValue(QuiverAloeBlock.PART, part + 1), "an aloe cut off: " + where);
                }
            }
        }
        helper.assertTrue(laid.reeds() >= 4 && ferns == laid.ferns() && ferns >= 6 && sprayed > ferns - sprayed && laid.torches() + laid.quivers() >= 3, "too little, or the spray does not count: " + laid
                + ", " + sprayed + " ferns in the spray");
        helper.succeed();
    }

    /** The numbers a river would give for that gorge. */
    private static HighlandRivers.Square gorge(int fromX, int fromZ, int x0, int y) {
        int side = 18, n = side * side;
        short[] ground = new short[n], water = new short[n], level = new short[n];
        float[] away = new float[n];
        byte[] kind = new byte[n];
        for (int i = 0; i < n; i++) {
            int dx = fromX + i / side - x0;
            ground[i] = (short) (dx < WATER ? y - 1 : dx < WATER + BANK ? y : y + HIGH);
            water[i] = (short) (dx < WATER ? y : 0);
            level[i] = (short) y;
            away[i] = dx - WATER + 0.5F;
            kind[i] = dx < WATER ? HighlandRivers.WATER : dx < WATER + BANK ? HighlandRivers.BANK : HighlandRivers.LAND;
        }
        return new HighlandRivers.Square(fromX, fromZ, side, ground, water, level, away, kind, new float[n], ground.clone());
    }

    private static void use(GameTestHelper helper, Player player, Item item, BlockPos on, Direction side) {
        ItemStack stack = new ItemStack(item, 1);
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        stack.useOn(new UseOnContext(player, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(on).relative(side, 0.5), side, on, false)));
    }

    /**
     * A quiver aloe set down is a young one, on rock and never on planks; it grows to its two bigger sizes, not under a roof; flowers only once
     * grown, its flowers by its heads; its trunk stops bodies and its crown does not. Broken anywhere the whole goes and gives one aloe, to a creative player none.
     */
    @GameTest(template = "arena", timeoutTicks = 200, skyAccess = true)
    public static void theQuiverAloeGrowsAndBreaksWhole(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        WarthogBurrowTests.deepField(helper, 0, 0, 24, 16, 4);
        QuiverAloeBlock aloe = RiverPlantBlocks.QUIVER_ALOE.get();
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        BlockPos planks = helper.absolutePos(new BlockPos(4, GRASS, 4)), rock = helper.absolutePos(new BlockPos(10, GRASS, 8)), foot = rock.above();
        level.setBlock(planks, Blocks.OAK_PLANKS.defaultBlockState(), Block.UPDATE_ALL);
        level.setBlock(rock, GroundBlocks.BEDROCK_PAVEMENT.get().defaultBlockState(), Block.UPDATE_ALL);
        use(helper, player, SavannaItems.QUIVER_ALOE.get(), planks, Direction.UP);
        helper.assertTrue(level.getBlockState(planks.above()).isAir(), "an aloe on planks");
        use(helper, player, SavannaItems.QUIVER_ALOE.get(), rock, Direction.UP);
        BlockState young = level.getBlockState(foot);
        helper.assertTrue(young.is(aloe) && young.getValue(QuiverAloeBlock.SIZE) == QuiverAloeBlock.Size.YOUNG && blocks(level, foot) == 2 && aloe.blooms(young) == 0, "set down: " + young);
        level.setBlock(foot.above(3), Blocks.STONE.defaultBlockState(), Block.UPDATE_ALL);
        helper.assertTrue(!aloe.grow(level, foot) && blocks(level, foot) == 2, "it grew into a roof");
        level.setBlock(foot.above(3), Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        helper.assertTrue(aloe.grow(level, foot) && blocks(level, foot) == 4 && aloe.grow(level, foot) && blocks(level, foot) == 7 && !aloe.grow(level, foot), "it does not grow: " + blocks(level, foot));
        for (Direction facing : Direction.Plane.HORIZONTAL) {
            BlockState old = level.getBlockState(foot).setValue(QuiverAloeBlock.FACING, facing);
            helper.assertTrue(aloe.blooms(old) == Blooming.FLOWER && aloe.flowers(old).size() == 2 && aloe.flowers(old).stream().allMatch(f -> f.y > 5 && f.y < 7 && Math.hypot(f.x - 0.5, f.z - 0.5) < 1.6),
                    "its flowers: " + aloe.flowers(old));
        }
        Vec3 south = aloe.flowers(level.getBlockState(foot).setValue(QuiverAloeBlock.FACING, Direction.SOUTH)).get(0), west = aloe.flowers(level.getBlockState(foot).setValue(QuiverAloeBlock.FACING, Direction.WEST)).get(0);
        helper.assertTrue(Math.abs(west.x - 0.5 + (south.z - 0.5)) < 0.01 && Math.abs(west.z - 0.5 - (south.x - 0.5)) < 0.01, "its flowers do not turn with it: " + south + ", " + west); // (a model's "y": 90)
        helper.assertTrue(!level.getBlockState(foot.above(2)).getCollisionShape(level, foot.above(2)).isEmpty() && level.getBlockState(foot.above(4)).getCollisionShape(level, foot.above(4)).isEmpty(),
                "its trunk and its crown");
        level.destroyBlock(foot.above(5), true, player);
        helper.runAfterDelay(2, () -> {
            helper.assertTrue(blocks(level, foot) == 0 && dropped(level, foot) == 1, "broken high up, " + blocks(level, foot) + " blocks left and " + dropped(level, foot) + " aloes given");
            level.getEntitiesOfClass(ItemEntity.class, new AABB(foot).inflate(6)).forEach(ItemEntity::discard);
            aloe.stand(level, foot, QuiverAloeBlock.Size.GROWN, Direction.EAST);
            Player creative = helper.makeMockPlayer(GameType.CREATIVE);
            BlockPos high = foot.above(2);
            aloe.playerWillDestroy(level, high, level.getBlockState(high), creative);
            level.removeBlock(high, false);
            helper.runAfterDelay(2, () -> {
                helper.assertTrue(blocks(level, foot) == 0 && dropped(level, foot) == 0, "a creative player leaves " + blocks(level, foot) + " blocks and " + dropped(level, foot) + " aloes");
                helper.succeed();
            });
        });
    }

    private static int blocks(ServerLevel level, BlockPos foot) {
        int n = 0;
        for (int up = 0; up < QuiverAloeBlock.MOST + 1; up++) {
            n += level.getBlockState(foot.above(up)).is(RiverPlantBlocks.QUIVER_ALOE.get()) ? 1 : 0;
        }
        return n;
    }

    private static int dropped(ServerLevel level, BlockPos foot) {
        return level.getEntitiesOfClass(ItemEntity.class, new AABB(foot).inflate(6), i -> i.getItem().is(SavannaItems.QUIVER_ALOE.get())).stream().mapToInt(i -> i.getItem().getCount()).sum();
    }

    /** The torch, the reed and the fern set down by hand: on rock by the river, not on planks; the torch whole and bee food; the fern only on a wall, leaning out of it, gone with it. */
    @GameTest(template = "arena", timeoutTicks = 100, skyAccess = true)
    public static void theTorchTheReedAndTheFernAreSetDown(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        WarthogBurrowTests.deepField(helper, 0, 0, 24, 16, 4);
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        BlockPos rock = helper.absolutePos(new BlockPos(5, GRASS, 8)), planks = rock.east(4), wall = rock.east(9).above(2);
        for (Item item : new Item[] {SavannaItems.SPEAR_TORCH.get(), SavannaItems.RESTIO_REED.get()}) {
            level.setBlock(rock, GroundBlocks.WET_GRANITE.get().defaultBlockState(), Block.UPDATE_ALL);
            level.setBlock(planks, Blocks.OAK_PLANKS.defaultBlockState(), Block.UPDATE_ALL);
            use(helper, player, item, rock, Direction.UP);
            use(helper, player, item, planks, Direction.UP);
            BlockState state = level.getBlockState(rock.above());
            helper.assertTrue(state.is(Block.byItem(item)) && level.getBlockState(planks.above()).isAir(), item + " on rock " + state + ", on planks " + level.getBlockState(planks.above()));
            if (state.getBlock() instanceof SpearTorchBlock torch) {
                BlockState upper = level.getBlockState(rock.above(2));
                helper.assertTrue(upper == state.setValue(SpearTorchBlock.HALF, DoubleBlockHalf.UPPER) && torch.blooms(state) == Blooming.FLOWER && torch.blooms(upper) == 0 && torch.flowers(state).size() == 1,
                        "a torch: " + state + ", " + upper);
            }
            level.destroyBlock(rock.above(), false);
            helper.assertTrue(level.getBlockState(rock.above(2)).isAir(), "half a plant left");
        }
        level.setBlock(wall, Blocks.STONE.defaultBlockState(), Block.UPDATE_ALL);
        use(helper, player, SavannaItems.CREVICE_FERN.get(), wall, Direction.WEST);
        BlockPos fern = wall.west();
        helper.assertTrue(level.getBlockState(fern).is(RiverPlantBlocks.CREVICE_FERN.get()) && level.getBlockState(fern).getValue(CreviceFernBlock.FACING) == Direction.WEST, "on a wall: " + level.getBlockState(fern));
        level.setBlock(wall, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        helper.assertTrue(level.getBlockState(fern).isAir(), "a fern on no wall");
        use(helper, player, SavannaItems.CREVICE_FERN.get(), rock, Direction.UP);
        helper.assertTrue(level.getBlockState(rock.above()).isAir(), "a fern on open ground");
        helper.succeed();
    }
}
