package com.antcolonies.savanna.gametest;

import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import com.antcolonies.gametest.TestClock;
import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.animal.Grazing;
import com.antcolonies.savanna.block.flats.FlatsPlant;
import com.antcolonies.savanna.block.flats.FlatsPlantBlock;
import com.antcolonies.savanna.block.lily.GrownLilyBlock;
import com.antcolonies.savanna.block.plant.Blooming;
import com.antcolonies.savanna.block.steppe.BerryShrubBlock;
import com.antcolonies.savanna.block.steppe.GraniteLichenBlock;
import com.antcolonies.savanna.block.steppe.RainPlantBlock;
import com.antcolonies.savanna.registry.FlatsFloraBlocks;
import com.antcolonies.savanna.registry.GroundBlocks;
import com.antcolonies.savanna.registry.SavannaItems;
import com.antcolonies.savanna.registry.SavannaTags;
import com.antcolonies.savanna.registry.SteppeFloraBlocks;
import com.antcolonies.savanna.worldgen.DryGroundFeature;
import com.antcolonies.savanna.worldgen.Drylands;
import com.antcolonies.savanna.worldgen.KopjeStructure;
import com.antcolonies.savanna.worldgen.RockShade;
import com.antcolonies.savanna.worldgen.SteppeFloraFeature;
import com.antcolonies.savanna.worldgen.kopje.KopjeShape;
import com.antcolonies.savanna.worldgen.kopje.Kopjes;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.MultifaceBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** The rocky steppe's plants ({@code docs/plans/rocky-steppe.md}, step 3): where new land puts them, the rain that wakes them, the berries. */
@GameTestHolder(SavannaMod.MODID)
@PrefixGameTestTemplate(false)
public class SteppeFloraTests {
    private static final int GRASS = WarthogBurrowTests.GRASS;

    /**
     * A hero kopje on its ground with its plants, through the view new land gives: every plant has ground to live on and air where it was; the aloes
     * sunny, on rock or in its pockets; the sansevieria in the shade beside rock; every lichen on rock, on a top or a face that looks east or south, in the sun; the
     * shrubs and the sleeping lilies on the ground by its foot. Over the three heroes there is some of everything.
     */
    @GameTest(template = "arena", timeoutTicks = 400, skyAccess = true)
    public static void thePlantsStandWhereTheirRockAndShadeSay(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos a = helper.absolutePos(new BlockPos(0, GRASS, 0)), b = helper.absolutePos(new BlockPos(63, GRASS, 63));
        int x0 = (Math.min(a.getX(), b.getX()) + 15) & ~15, z0 = (Math.min(a.getZ(), b.getZ()) + 15) & ~15, y = a.getY();
        Drylands.Corners none = Drylands.Corners.all(0), driest = Drylands.Corners.all(1), deep = Drylands.Corners.all(60);
        Map<String, Integer> found = new TreeMap<>();
        SteppeFloraFeature.Laid all = SteppeFloraFeature.byCommand(level, x0 >> 4, z0 >> 4, Drylands.Corners.all(1));
        helper.assertTrue(all.total() == 0, "plants a block inside the steppe: " + all);
        for (KopjeShape.Kind kind : KopjeShape.Kind.values()) {
            if (!kind.hero) {
                continue;
            }
            for (BlockPos p : BlockPos.betweenClosed(x0, y - 4, z0, x0 + 47, y + 30, z0 + 47)) {
                level.setBlock(p, (p.getY() > y ? Blocks.AIR : p.getY() == y ? Blocks.GRASS_BLOCK : Blocks.DIRT).defaultBlockState(), 2 | 16);
            }
            for (int c = 0; c < 9; c++) {
                DryGroundFeature.lay(level, x0 + 16 * (c % 3), z0 + 16 * (c / 3), 77, driest, none, none, deep, true);
            }
            KopjeStructure.put(level, new Kopjes.Place(KopjeStructure.numbered(kind, 43), x0 + 24, z0 + 24), y + 1, false);
            SteppeFloraFeature.Laid here = new SteppeFloraFeature.Laid(0, 0, 0, 0, 0, 0, 0, 0);
            for (int c = 0; c < 9; c++) {
                int cx = x0 + 16 * (c % 3), cz = z0 + 16 * (c / 3);
                here = here.and(SteppeFloraFeature.lay(NewLandView.of(level, cx - 16, cz - 16), RandomSource.create(c * 0x9E3779B97F4A7C15L), cx, cz, deep));
            }
            all = all.and(here);
            SavannaMod.LOGGER.info("[steppe flora] on {}: {}", kind, here);
            for (BlockPos p : BlockPos.betweenClosed(x0, y - 3, z0, x0 + 47, y + 30, z0 + 47)) {
                BlockState state = level.getBlockState(p), under = level.getBlockState(p.below());
                if (!SteppeFloraFeature.its(state)) {
                    continue;
                }
                String where = kind + ": " + state + " on " + under + " at " + p.toShortString();
                helper.assertTrue(state.canSurvive(level, p), "cannot live: " + where);
                boolean sunny = RockShade.sunny(level, p), rock = under.is(SavannaTags.PLANTS_ROOT_IN_ROCK) && !under.is(GroundBlocks.BEDROCK_PAVEMENT.get());
                if (state.is(FlatsFloraBlocks.of(FlatsPlant.SAVANNA_ALOE).get())) {
                    helper.assertTrue(sunny && (rock || !level.getBlockState(p.below(2)).is(Blocks.DIRT)), "no sunny ledge: " + where);
                    found.merge(state.getValue(FlatsPlant.SAVANNA_ALOE.stage()), 1, Integer::sum);
                } else if (state.is(FlatsFloraBlocks.of(FlatsPlant.SANSEVIERIA).get())) {
                    helper.assertTrue(!sunny, "in the sun: " + where);
                } else if (state.is(SteppeFloraBlocks.GRANITE_LICHEN.get())) {
                    helper.assertTrue(sunny && !MultifaceBlock.hasFace(state, Direction.EAST) && !MultifaceBlock.hasFace(state, Direction.SOUTH) && !MultifaceBlock.hasFace(state, Direction.UP),
                            "on a face out of the sun: " + where);
                    found.merge(state.getValue(GraniteLichenBlock.TONE).getSerializedName(), 1, Integer::sum);
                } else if (state.is(SteppeFloraBlocks.BERRY_SHRUB.get()) || state.is(SteppeFloraBlocks.RAIN_LILY.get())) {
                    helper.assertTrue(!rock, "up on the rock: " + where);
                } else if (state.is(SteppeFloraBlocks.RESURRECTION_BUSH.get())) {
                    helper.assertTrue(state == SteppeFloraBlocks.RESURRECTION_BUSH.get().at(0) && !under.is(GroundBlocks.STEPPE_GRIT.get()), "not a dry bush in a crack: " + where);
                }
            }
        }
        SavannaMod.LOGGER.info("[steppe flora] on three heroes {}, {}", all, found);
        helper.assertTrue(all.aloes() >= 10 && all.sansevieria() >= 6 && all.grass() >= 10 && all.shrubs() >= 10 && all.rainLilies() >= 5 && all.bushes() >= 8 && all.lichen() >= 60,
                "too little on three kopjes: " + all);
        helper.assertTrue(found.getOrDefault("flowering", 0) >= 2 && found.getOrDefault("rosette", 0) > found.getOrDefault("flowering", 0) && found.containsKey("orange")
                && found.containsKey("gold") && found.containsKey("sage"), "the looks are off: " + found);
        helper.succeed();
    }

    /**
     * The resurrection bush and the fireball lily: dry weather leaves them asleep, rain wakes them, under a roof it does not; the bush is alive in a quarter of a minute
     * by itself, after a bucket of water too (which comes back empty); still raining it stays awake, dry again it goes back to sleep. The lily in bloom, and
     * only then, is food for the bees and the moth. Broken, each gives itself.
     */
    @GameTest(template = "arena", timeoutTicks = 500, skyAccess = true)
    public static void theRainWakesTheBushAndTheLily(GameTestHelper helper) {
        TestClock.still(helper, 12.0);
        ServerLevel level = helper.getLevel();
        WarthogBurrowTests.deepField(helper, 0, 0, 24, 16, 4);
        RandomSource random = RandomSource.create(4);
        float was = level.getRainLevel(1);
        BlockPos[] at = new BlockPos[2];
        for (RainPlantBlock plant : List.of(SteppeFloraBlocks.RESURRECTION_BUSH.get(), SteppeFloraBlocks.RAIN_LILY.get())) {
            boolean lily = plant == SteppeFloraBlocks.RAIN_LILY.get();
            BlockPos pos = helper.absolutePos(new BlockPos(4 + (lily ? 8 : 0), GRASS + 1, 4)), roofed = pos.south(4);
            at[lily ? 1 : 0] = pos;
            level.setBlock(pos.below(), (lily ? GroundBlocks.STEPPE_GRIT.get() : GroundBlocks.BEDROCK_PAVEMENT.get()).defaultBlockState(), Block.UPDATE_ALL);
            level.setBlock(roofed.above(2), Blocks.STONE.defaultBlockState(), Block.UPDATE_ALL);
            for (BlockPos p : new BlockPos[] {pos, roofed}) {
                level.setBlock(p, plant.defaultBlockState(), Block.UPDATE_ALL);
            }
            try {
                level.setRainLevel(0);
                plant.defaultBlockState().randomTick(level, pos, random);
                helper.assertTrue(plant.how(level.getBlockState(pos)) == 0, plant + " wakes with no rain");
                level.setRainLevel(1);
                plant.defaultBlockState().randomTick(level, pos, random);
                plant.defaultBlockState().randomTick(level, roofed, random);
                helper.assertTrue(plant.how(level.getBlockState(pos)) == 1, plant + " sleeps in the rain");
                helper.assertTrue(plant.how(level.getBlockState(roofed)) == 0, plant + " wakes under a roof");
                plant.at(2).tick(level, pos, random);
                helper.assertTrue(plant.how(level.getBlockState(pos)) == 1, plant + " is told to sleep in the rain");
            } finally {
                level.setRainLevel(was);
            }
            for (int how = 0; how < 3; how++) {
                BlockState state = plant.at(how);
                helper.assertTrue(plant.blooms(state) == (lily && how == 2 ? Blooming.FLOWER : 0) && plant.nightNectar(state) == (lily && how == 2), state + " as a flower");
                List<ItemStack> drops = Block.getDrops(state, level, pos, null);
                Item own = lily ? SavannaItems.KOPJE_RAIN_LILY_BULB.get() : SavannaItems.RESURRECTION_BUSH.get();
                helper.assertTrue(drops.size() == 1 && drops.get(0).is(own) && drops.get(0).getCount() == 1, state + " gives " + drops);
            }
        }
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.WATER_BUCKET));
        BlockPos watered = at[0].east(3);
        RainPlantBlock bush = SteppeFloraBlocks.RESURRECTION_BUSH.get();
        level.setBlock(watered, bush.defaultBlockState(), Block.UPDATE_ALL);
        level.getBlockState(watered).useItemOn(player.getMainHandItem(), level, player, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(watered), Direction.UP, watered, false));
        helper.assertTrue(bush.how(level.getBlockState(watered)) == 1 && player.getMainHandItem().is(Items.BUCKET), "a bucket of water leaves " + level.getBlockState(watered) + " and "
                + player.getMainHandItem());
        helper.runAfterDelay(260, () -> {
            helper.assertTrue(bush.how(level.getBlockState(at[0])) == 2 && bush.how(level.getBlockState(watered)) == 2, "after 13 s the bushes are " + level.getBlockState(at[0]) + ", "
                    + level.getBlockState(watered));
            helper.assertTrue(level.getBlockTicks().hasScheduledTick(at[0], bush), "nothing ends a bush's waking");
            for (BlockPos p : at) {
                RainPlantBlock plant = (RainPlantBlock) level.getBlockState(p).getBlock();
                level.setRainLevel(0);
                plant.at(2).tick(level, p, random);
                level.setRainLevel(was);
                helper.assertTrue(plant.how(level.getBlockState(p)) == 0, plant + " does not go back to sleep");
            }
            helper.succeed();
        });
    }

    /**
     * The aloe and the sansevieria set down on rock, on gravel and not on wood; against a rock the shape that hugs it; the aloe goes round its stages and is
     * bee food in flower only; the sansevieria grows up and stays. The berry shrub goes round leaf, flower and fruit; its berries are picked or eaten by a
     * grazer, and the shrub stays.
     */
    @GameTest(template = "arena", timeoutTicks = 200, skyAccess = true)
    public static void aloesSansevieriaAndBerriesGrow(GameTestHelper helper) {
        TestClock.still(helper, 12.0);
        ServerLevel level = helper.getLevel();
        WarthogBurrowTests.deepField(helper, 0, 0, 24, 16, 4);
        RandomSource random = RandomSource.create(9);
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        int k = 0;
        for (FlatsPlant plant : List.of(FlatsPlant.SAVANNA_ALOE, FlatsPlant.SANSEVIERIA)) {
            FlatsPlantBlock block = FlatsFloraBlocks.of(plant).get();
            BlockPos at = null;
            for (Block ground : new Block[] {Blocks.OAK_PLANKS, GroundBlocks.STEPPE_GRIT.get(), Blocks.DRIPSTONE_BLOCK}) {
                BlockPos on = helper.absolutePos(new BlockPos(3 + 5 * (k % 3), GRASS, 3 + 5 * (k / 3)));
                k++;
                level.setBlock(on, ground.defaultBlockState(), Block.UPDATE_ALL);
                at = on.above();
                level.setBlock(at.north(), (ground == Blocks.DRIPSTONE_BLOCK ? Blocks.TUFF : Blocks.AIR).defaultBlockState(), Block.UPDATE_ALL);
                ItemStack item = new ItemStack(plant.seed().get(), 2);
                player.setItemInHand(InteractionHand.MAIN_HAND, item);
                item.useOn(new UseOnContext(player, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(on).add(0, 0.5, 0), Direction.UP, on, false)));
                helper.assertTrue(level.getBlockState(at).is(block) == (ground != Blocks.OAK_PLANKS), plant.id() + " on " + ground + ": " + level.getBlockState(at));
            }
            BlockState hugs = level.getBlockState(at);
            helper.assertTrue(block.stageName(hugs).equals(plant.first()) && hugs.getValue(plant.form()) == plant.wallForm() && hugs.getValue(FlatsPlantBlock.FACING) == Direction.SOUTH,
                    plant.id() + " against a rock to its north: " + hugs);
            BlockState state = block.sprout();
            for (int i = 0; i < 2; i++) {
                state = block.moveOn(level, at, state, random);
            }
            for (String stage : plant.round()) {
                helper.assertTrue(block.stageName(state).equals(stage), plant.id() + " is " + state + ", not yet " + stage);
                helper.assertTrue(block.blooms(state) == (stage.equals("flowering") ? Blooming.FLOWER : 0), state + " as a flower");
                state = block.moveOn(level, at, state, random);
            }
            helper.assertTrue(block.stageName(state).equals(plant.first()), plant.id() + " ends its round as " + state);
        }
        // the flats' three: a seed plants a sprout, the creative list's own item a grown one (review R18-8: the other way round)
        for (FlatsPlant plant : List.of(FlatsPlant.CARRION_STARFISH, FlatsPlant.ALKALI_SAMPHIRE, FlatsPlant.BALLOON_MILKWEED)) {
            FlatsPlantBlock block = FlatsFloraBlocks.of(plant).get();
            Item own = BuiltInRegistries.ITEM.get(BuiltInRegistries.BLOCK.getKey(block));
            BlockPos on = helper.absolutePos(new BlockPos(14, GRASS, 13));
            level.setBlock(on, BuiltInRegistries.BLOCK.stream().map(Block::defaultBlockState).filter(plant.ground()::test).findFirst().orElseThrow(), Block.UPDATE_ALL);
            for (Item item : new Item[] {plant.seed().get(), own}) {
                level.setBlock(on.above(), Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
                ItemStack stack = new ItemStack(item);
                player.setItemInHand(InteractionHand.MAIN_HAND, stack);
                stack.useOn(new UseOnContext(player, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(on).add(0, 0.5, 0), Direction.UP, on, false)));
                BlockState put = level.getBlockState(on.above());
                helper.assertTrue(put.is(block) && block.stageName(put).equals(FlatsPlant.SPROUT) == (item != own), item + " on " + level.getBlockState(on) + " puts down " + put);
            }
        }
        BerryShrubBlock shrub = SteppeFloraBlocks.BERRY_SHRUB.get();
        BlockPos at = helper.absolutePos(new BlockPos(20, GRASS + 1, 8));
        level.setBlock(at, shrub.defaultBlockState(), Block.UPDATE_ALL);
        int[] seen = new int[3];
        for (int i = 0; i < (int) (GrownLilyBlock.TICKS_A_DAY * 600); i++) {
            BlockState state = level.getBlockState(at);
            int stage = BerryShrubBlock.STAGE.names().indexOf(state.getValue(BerryShrubBlock.STAGE));
            seen[stage]++;
            helper.assertTrue(Grazing.edible(state) == (stage == 2) && shrub.blooms(state) == (stage == 1 ? Blooming.BUSH : 0), state + ": food " + Grazing.edible(state));
            state.randomTick(level, at, random);
        }
        helper.assertTrue(seen[0] > seen[2] && seen[2] > seen[1] && seen[1] > 0, "the shrub's leaf, flower and fruit: " + java.util.Arrays.toString(seen));
        BlockState ripe = shrub.defaultBlockState().setValue(BerryShrubBlock.STAGE, BerryShrubBlock.FRUITING);
        level.setBlock(at, ripe, Block.UPDATE_ALL);
        ripe.useWithoutItem(level, player, new BlockHitResult(Vec3.atCenterOf(at), Direction.UP, at, false));
        helper.assertTrue(level.getBlockState(at) == shrub.defaultBlockState(), "picked, the shrub is " + level.getBlockState(at));
        level.setBlock(at, ripe, Block.UPDATE_ALL);
        var cow = helper.spawnWithNoFreeWill(net.minecraft.world.entity.EntityType.COW, new BlockPos(18, GRASS + 1, 8));
        helper.assertTrue(Grazing.crop(cow, at, true) && level.getBlockState(at) == shrub.defaultBlockState(), "eaten, the shrub is " + level.getBlockState(at));
        helper.assertTrue(ripe.is(SavannaTags.HARE_COVER), "no cover for a hare");
        helper.succeed();
    }
}
