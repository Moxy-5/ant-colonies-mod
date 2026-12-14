package com.antcolonies.savanna.gametest;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import com.antcolonies.gametest.TestClock;
import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.animal.Grazing;
import com.antcolonies.savanna.animal.LeopardTortoiseEntity;
import com.antcolonies.savanna.animal.WarthogEntity;
import com.antcolonies.animal.Sex;
import com.antcolonies.savanna.block.ground.Turf;
import com.antcolonies.savanna.block.lily.GrownLilyBlock;
import com.antcolonies.savanna.block.plant.Blooming;
import com.antcolonies.savanna.block.thornveld.CreepingPlant;
import com.antcolonies.savanna.block.thornveld.CreepingPlantBlock;
import com.antcolonies.savanna.block.thornveld.TruffleBlock;
import com.antcolonies.savanna.registry.GroundBlocks;
import com.antcolonies.savanna.registry.SavannaItems;
import com.antcolonies.savanna.registry.ThornveldFindBlocks;
import com.antcolonies.savanna.tree.Forest;
import com.antcolonies.savanna.worldgen.DryGroundFeature;
import com.antcolonies.savanna.worldgen.Drylands;
import com.antcolonies.savanna.worldgen.GrassFields;
import com.antcolonies.savanna.worldgen.GrassFieldsFeature;
import com.antcolonies.savanna.worldgen.ThornveldFindsFeature;
import com.antcolonies.savanna.worldgen.ThornveldTrees;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** The red thornveld's small finds ({@code docs/plans/red-thornveld.md}, step 4): the tsamma melon, the devil's claw, the truffles; who eats them, where new land lays them. */
@GameTestHolder(SavannaMod.MODID)
@PrefixGameTestTemplate(false)
public class ThornveldFindTests {
    private static final int FEET = WarthogBurrowTests.FEET, GRASS = WarthogBurrowTests.GRASS;

    private static CreepingPlantBlock block(CreepingPlant plant) {
        return ThornveldFindBlocks.of(plant).get();
    }

    private static InteractionResult use(ServerLevel level, Player player, BlockPos at) {
        return level.getBlockState(at).useWithoutItem(level, player, new BlockHitResult(Vec3.atCenterOf(at), Direction.UP, at, false));
    }

    private static ItemStack crafted(ServerLevel level, Item from) {
        return level.getRecipeManager().getRecipeFor(RecipeType.CRAFTING, CraftingInput.of(1, 1, List.of(new ItemStack(from))), level)
                .map(r -> r.value().getResultItem(level.registryAccess())).orElse(ItemStack.EMPTY);
    }

    /**
     * The melon and the devil's claw: a seed plants a sprout on red earth and on grass, not on stone; on random ticks each goes round its stages, about its
     * days in each; picked in fruit it gives what is drawn on it and is in leaf again, in leaf nothing; broken in fruit three seeds
     * and its fruit, else one seed; gone with the ground under it; a flower for the bees in flower only. A melon is cut into slices, a slice into a
     * seed, a pod into two.
     */
    @GameTest(template = "arena", timeoutTicks = 200, skyAccess = true)
    public static void theMelonAndTheClawGrowArePickedAndGrowAgain(GameTestHelper helper) {
        TestClock.still(helper, 12.0);
        ServerLevel level = helper.getLevel();
        WarthogBurrowTests.deepField(helper, 0, 0, 24, 16, 4);
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        Map<CreepingPlant, Item> fruit = Map.of(CreepingPlant.TSAMMA_MELON, SavannaItems.TSAMMA_MELON.get(), CreepingPlant.DEVILS_CLAW, SavannaItems.DEVILS_CLAW_POD.get());
        int k = 0;
        for (CreepingPlant plant : CreepingPlant.ALL) {
            CreepingPlantBlock block = block(plant);
            Item seed = plant.seed().get();
            int many = plant == CreepingPlant.TSAMMA_MELON ? 2 : 1, z = 3 + 8 * k++;
            BlockPos at = null;
            for (int g = 0; g < 3; g++) {
                BlockPos ground = helper.absolutePos(new BlockPos(3 + 5 * g, GRASS, z));
                level.setBlock(ground, (g == 0 ? Blocks.STONE : g == 1 ? Blocks.GRASS_BLOCK : GroundBlocks.RED_EARTH.get()).defaultBlockState(), Block.UPDATE_ALL);
                ItemStack seeds = new ItemStack(seed, 2);
                player.setItemInHand(InteractionHand.MAIN_HAND, seeds);
                InteractionResult r = seeds.useOn(new UseOnContext(player, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(ground).add(0, 0.5, 0), Direction.UP, ground, false)));
                at = ground.above();
                helper.assertTrue(r.consumesAction() == g > 0 && level.getBlockState(at).equals(g > 0 ? block.at(plant.sprout()) : Blocks.AIR.defaultBlockState()),
                        plant.id() + "'s seed on " + level.getBlockState(ground) + ": " + r + ", " + level.getBlockState(at));
            }
            // its round
            RandomSource random = RandomSource.create(5);
            List<String> stages = plant.stage().names();
            long[] ticks = new long[4];
            int[] seen = new int[4];
            String was = plant.sprout();
            int since = 0;
            for (int i = 0; i < 2_000_000 && seen[3] < 150; i++) {
                level.getBlockState(at).randomTick(level, at, random);
                since++;
                String now = block.stageName(level.getBlockState(at));
                if (!now.equals(was)) {
                    helper.assertTrue(now.equals(plant.next(was)), plant.id() + " went from " + was + " to " + now);
                    ticks[stages.indexOf(was)] += since;
                    seen[stages.indexOf(was)]++;
                    since = 0;
                    was = now;
                }
            }
            for (int s = 1; s < 4; s++) {
                double mean = ticks[s] / (double) seen[s] / GrownLilyBlock.TICKS_A_DAY, want = plant.days().get(stages.get(s));
                helper.assertTrue(Math.abs(mean - want) < 0.25 * want, plant.id() + " was " + stages.get(s) + " for " + mean + " days, not " + want);
            }
            for (String stage : stages) {
                boolean ripe = stage.equals(plant.fruit());
                // picked
                level.setBlock(at, block.at(stage), Block.UPDATE_ALL);
                helper.assertTrue(block.blooms(level.getBlockState(at)) == (stage.equals(plant.flowers()) ? Blooming.FLOWER : 0), plant.id() + " " + stage + " as bee food");
                InteractionResult r = use(level, player, at);
                int got = WoodlandPlantTests.lying(level, at, fruit.get(plant));
                helper.assertTrue(r.consumesAction() == ripe && got == (ripe ? many : 0) && block.stageName(level.getBlockState(at)).equals(ripe ? plant.leaves() : stage),
                        plant.id() + " " + stage + " picked: " + r + ", " + got + ", then " + level.getBlockState(at));
                WoodlandPlantTests.sweep(level, at);
                // broken
                level.setBlock(at, block.at(stage), Block.UPDATE_ALL);
                level.destroyBlock(at, true);
                int seeds = WoodlandPlantTests.lying(level, at, seed), fruits = WoodlandPlantTests.lying(level, at, fruit.get(plant));
                helper.assertTrue(seeds == (ripe ? 3 : 1) && fruits == (ripe ? many : 0), plant.id() + " " + stage + " broken: " + seeds + " seeds, " + fruits + " fruits");
                WoodlandPlantTests.sweep(level, at);
            }
            level.setBlock(at, block.at(plant.leaves()), Block.UPDATE_ALL);
            level.setBlock(at.below(), Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
            helper.assertTrue(level.getBlockState(at).isAir(), plant.id() + " hangs in the air");
            WoodlandPlantTests.sweep(level, at);
        }
        ItemStack slices = crafted(level, SavannaItems.TSAMMA_MELON.get()), seeds = crafted(level, SavannaItems.TSAMMA_MELON_SLICE.get()), hooks = crafted(level, SavannaItems.DEVILS_CLAW_POD.get());
        helper.assertTrue(slices.is(SavannaItems.TSAMMA_MELON_SLICE.get()) && slices.getCount() == 4 && slices.has(DataComponents.FOOD) && seeds.is(SavannaItems.TSAMMA_MELON_SEEDS.get())
                && hooks.is(SavannaItems.DEVILS_CLAW_SEEDS.get()) && hooks.getCount() == 2, "cut up: " + slices + ", " + seeds + ", " + hooks);
        helper.succeed();
    }

    /**
     * The truffles: in dry weather the cracked earth stays as it is; in the rain it swells, a stage in about a day of it, and no further than two
     * lying bare. Picked it gives the ones that show and cracks again; nothing shows in the first cracks, but dug up they give one,
     * and the place is gone. Sliced, two from one; roasted over any fire.
     */
    @GameTest(template = "arena", timeoutTicks = 100, skyAccess = true)
    public static void trufflesComeUpInTheRain(GameTestHelper helper) {
        TestClock.still(helper, 12.0);
        ServerLevel level = helper.getLevel();
        WarthogBurrowTests.deepField(helper, 0, 0, 12, 12, 4);
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        BlockPos at = helper.absolutePos(new BlockPos(6, FEET, 6));
        level.setBlock(at.below(), GroundBlocks.RED_EARTH.get().defaultBlockState(), Block.UPDATE_ALL);
        BlockState cracks = ThornveldFindBlocks.TRUFFLE.get().defaultBlockState();
        level.setBlock(at, cracks, Block.UPDATE_ALL);
        helper.assertTrue(level.getBlockState(at).is(ThornveldFindBlocks.TRUFFLE.get()) && cracks.getValue(TruffleBlock.STAGE) == TruffleBlock.Stage.BLISTER, "no cracked earth: " + level.getBlockState(at));
        RandomSource random = RandomSource.create(9);
        float was = level.getRainLevel(1);
        long swells = 0;
        int times = 200;
        try { // (the weather is the whole world's: changed and put back within this one tick)
            level.setRainLevel(0);
            for (int i = 0; i < 2000; i++) {
                level.getBlockState(at).randomTick(level, at, random);
            }
            helper.assertTrue(level.getBlockState(at) == cracks, "it swelled in dry weather: " + level.getBlockState(at));
            level.setRainLevel(1);
            for (int n = 0; n < times; n++) {
                level.setBlock(at, cracks, Block.UPDATE_CLIENTS);
                while (level.getBlockState(at).getValue(TruffleBlock.STAGE) != TruffleBlock.Stage.EXPOSED && swells < 1_000_000) {
                    level.getBlockState(at).randomTick(level, at, random);
                    swells++;
                }
            }
        } finally {
            level.setRainLevel(was);
        }
        double days = swells / (2.0 * times) / GrownLilyBlock.TICKS_A_DAY;
        helper.assertTrue(days > 0.6 && days < 1.3, "a stage takes " + days + " days of rain");
        int[] shown = {0, 1, 2};
        for (TruffleBlock.Stage stage : TruffleBlock.Stage.values()) {
            level.setBlock(at, cracks.setValue(TruffleBlock.STAGE, stage), Block.UPDATE_ALL);
            InteractionResult r = use(level, player, at);
            int got = WoodlandPlantTests.lying(level, at, SavannaItems.KALAHARI_TRUFFLE.get());
            helper.assertTrue(r.consumesAction() == shown[stage.ordinal()] > 0 && got == shown[stage.ordinal()] && level.getBlockState(at) == cracks, stage + " picked: " + r + ", " + got + ", then " + level.getBlockState(at));
            WoodlandPlantTests.sweep(level, at);
            level.setBlock(at, cracks.setValue(TruffleBlock.STAGE, stage), Block.UPDATE_ALL);
            level.destroyBlock(at, true);
            got = WoodlandPlantTests.lying(level, at, SavannaItems.KALAHARI_TRUFFLE.get());
            helper.assertTrue(got == Math.max(1, shown[stage.ordinal()]) && level.getBlockState(at).isAir(), stage + " dug up gave " + got);
            WoodlandPlantTests.sweep(level, at);
        }
        ItemStack sliced = crafted(level, SavannaItems.KALAHARI_TRUFFLE.get());
        helper.assertTrue(sliced.is(SavannaItems.SLICED_KALAHARI_TRUFFLE.get()) && sliced.getCount() == 2, "sliced: " + sliced);
        SingleRecipeInput raw = new SingleRecipeInput(new ItemStack(SavannaItems.KALAHARI_TRUFFLE.get()));
        ItemStack[] roasted = {
                level.getRecipeManager().getRecipeFor(RecipeType.SMELTING, raw, level).map(r -> r.value().getResultItem(level.registryAccess())).orElse(ItemStack.EMPTY),
                level.getRecipeManager().getRecipeFor(RecipeType.SMOKING, raw, level).map(r -> r.value().getResultItem(level.registryAccess())).orElse(ItemStack.EMPTY),
                level.getRecipeManager().getRecipeFor(RecipeType.CAMPFIRE_COOKING, raw, level).map(r -> r.value().getResultItem(level.registryAccess())).orElse(ItemStack.EMPTY)};
        for (ItemStack r : roasted) {
            helper.assertTrue(r.is(SavannaItems.ROASTED_KALAHARI_TRUFFLE.get()), "a truffle roasted is " + r);
        }
        helper.succeed();
    }

    /** Puts ripe melons on a block of red earth in an animal's field. */
    private static BlockPos melons(GameTestHelper helper, int x, int z) {
        BlockPos at = helper.absolutePos(new BlockPos(x, LeopardTortoiseTests.FEET, z)); // (the warthogs' field is as high)
        helper.getLevel().setBlock(at.below(), GroundBlocks.RED_EARTH.get().defaultBlockState(), Block.UPDATE_ALL);
        helper.getLevel().setBlock(at, block(CreepingPlant.TSAMMA_MELON).at(CreepingPlant.TSAMMA_MELON.fruit()), Block.UPDATE_ALL);
        return at;
    }

    /** A tortoise out grazing goes by the grass at its feet to ripe melons 9 blocks off and eats them; the vine is left, and no melon lies about. */
    @GameTest(template = "arena", timeoutTicks = 2400, skyAccess = true)
    public static void aTortoiseGoesToRipeMelonsAndEatsThem(GameTestHelper helper) {
        TestClock.still(helper, 10.0);
        LeopardTortoiseTests.field(helper, 0, 0, 40, 32);
        for (int x = 14; x < 34; x += 2) {
            for (int z = 8; z < 26; z += 3) {
                helper.setBlock(new BlockPos(x, LeopardTortoiseTests.FEET, z), Blocks.SHORT_GRASS);
            }
        }
        BlockPos at = melons(helper, 25, 17);
        LeopardTortoiseEntity t = LeopardTortoiseTests.tortoise(helper, 16, 16, 0.0F);
        eaten(helper, at, 2300, t::about);
    }

    /** A warthog out grazing walks up to ripe melons 10 blocks off and eats them; a melon in flower or in leaf is nothing to it. */
    @GameTest(template = "arena", timeoutTicks = 2400, skyAccess = true)
    public static void aWarthogGoesToRipeMelonsAndEatsThem(GameTestHelper helper) {
        TestClock.still(helper, 8.0);
        WarthogTests.field(helper, 0, 0, 64, 64);
        BlockPos at = melons(helper, 41, 35);
        helper.assertTrue(Grazing.edible(helper.getLevel().getBlockState(at)), "ripe melons are no food");
        for (String stage : List.of("sprout", "vine", "flowering")) {
            helper.assertTrue(!Grazing.edible(block(CreepingPlant.TSAMMA_MELON).at(stage)), "a melon's " + stage + " is food");
        }
        helper.assertTrue(!Grazing.edible(block(CreepingPlant.DEVILS_CLAW).at("pod")), "a devil's claw is food");
        WarthogEntity w = WarthogTests.warthog(helper, 32, 32, Sex.MALE, false, null);
        eaten(helper, at, 2300, w::about);
    }

    private static void eaten(GameTestHelper helper, BlockPos at, int by, java.util.function.Supplier<String> who) {
        long from = helper.getLevel().getGameTime();
        helper.onEachTick(() -> {
            BlockState now = helper.getLevel().getBlockState(at);
            if (now.equals(block(CreepingPlant.TSAMMA_MELON).at(CreepingPlant.TSAMMA_MELON.leaves()))) {
                helper.assertTrue(WoodlandPlantTests.lying(helper.getLevel(), at, SavannaItems.TSAMMA_MELON.get()) == 0, "a melon was left lying");
                SavannaMod.LOGGER.info("[thornveld finds] the melons were eaten after {} s", (helper.getLevel().getGameTime() - from) / 20);
                helper.succeed();
            }
        });
        helper.runAtTickTime(by, () -> helper.fail("the melons were not eaten: " + helper.getLevel().getBlockState(at) + "; " + who.get()));
    }

    /**
     * New land's finds on nine chunks of the thornveld's own ground, laid over and over with other dice: about as many as they should be; each on bare
     * red or ochre earth off the trails; truffles only by a mopane's foot or a melon vine. And a baobab of the command's stands on a bare apron, with
     * turf beyond it.
     */
    @GameTest(template = "arena", timeoutTicks = 200, skyAccess = true, batch = "thornveld_finds")
    public static void newLandLaysItsFindsOnTheBareEarth(GameTestHelper helper) {
        TestClock.still(helper, 12.0);
        ServerLevel level = helper.getLevel();
        WarthogBurrowTests.deepField(helper, 0, 0, 64, 64, 4);
        BlockPos a = helper.absolutePos(new BlockPos(0, FEET, 0)), b = helper.absolutePos(new BlockPos(64, FEET, 64));
        int x0 = (Math.min(a.getX(), b.getX()) + 15) & ~15, z0 = (Math.min(a.getZ(), b.getZ()) + 15) & ~15, y = a.getY();
        long seed = 11;
        Drylands.Corners deep = Drylands.Corners.all(64), dry = Drylands.Corners.all(1), none = Drylands.Corners.all(0);
        for (int c = 0; c < 9; c++) {
            DryGroundFeature.lay(level, x0 + 16 * (c % 3), z0 + 16 * (c / 3), seed, dry, none, deep, true);
            GrassFieldsFeature.lay(level, x0 + 16 * (c % 3), z0 + 16 * (c / 3), seed, dry, none, deep, true);
        }
        List<BlockPos> mopanes = List.of(new BlockPos(x0 + 8, y, z0 + 8), new BlockPos(x0 + 30, y, z0 + 34));
        int rounds = 120, melons = 0, claws = 0, truffles = 0, patches = 0;
        for (int n = 0; n < rounds; n++) {
            for (int c = 0; c < 9; c++) {
                var got = ThornveldFindsFeature.forTests(level, RandomSource.create(n * 31L + c), seed, x0 + 16 * (c % 3), z0 + 16 * (c / 3), mopanes);
                melons += got.melons();
                patches += got.melons() > 0 ? 1 : 0;
                claws += got.claws();
                truffles += got.truffles();
            }
            List<BlockPos> laid = new ArrayList<>(), vines = new ArrayList<>();
            for (int dx = 0; dx < 48; dx++) {
                for (int dz = 0; dz < 48; dz++) {
                    BlockPos p = new BlockPos(x0 + dx, y, z0 + dz);
                    BlockState s = level.getBlockState(p);
                    if (s.getBlock() instanceof CreepingPlantBlock || s.getBlock() instanceof TruffleBlock) {
                        laid.add(p);
                        helper.assertTrue(GroundBlocks.openRed(level.getBlockState(p.below())) && GrassFields.fromTrail(seed, p.getX(), p.getZ(), 1) > 0, s + " on " + level.getBlockState(p.below()));
                        if (s.is(block(CreepingPlant.TSAMMA_MELON))) {
                            vines.add(p);
                        }
                    }
                }
            }
            for (BlockPos p : laid) {
                helper.assertTrue(!(level.getBlockState(p).getBlock() instanceof TruffleBlock) || mopanes.stream().anyMatch(m -> m.closerThan(p, 8)) || vines.stream().anyMatch(v -> v.closerThan(p, 8)),
                        "a truffle with no roots near");
            }
            laid.forEach(p -> level.setBlock(p, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS));
        }
        double chunks = 9.0 * rounds;
        SavannaMod.LOGGER.info("[thornveld finds] {} chunks laid: {} melon vines in {} patches, {} devil's claws, {} truffles", (int) chunks, melons, patches, claws, truffles);
        helper.assertTrue(patches > chunks / 10 * 0.6 && patches < chunks / 10 * 1.3 && melons > 1.4 * patches && claws > chunks / 14 * 0.6 && claws < chunks / 14 * 1.4 && truffles > 10,
                "over " + chunks + " chunks: " + patches + " patches of " + melons + " vines, " + claws + " claws, " + truffles + " truffles");
        // the baobab's apron
        WarthogBurrowTests.deepField(helper, 0, 0, 64, 64, 4);
        BlockPos foot = ThornveldTrees.stand(level, ThornveldTrees.pick(RandomSource.create(3), "baobab"), helper.absolutePos(new BlockPos(32, FEET, 32)));
        helper.assertTrue(foot != null, "no baobab stood");
        ThornveldTrees.aprons(level, foot, 1);
        int bare = 0, left = 0, beyond = 0;
        for (int dx = -15; dx <= 15; dx++) {
            for (int dz = -15; dz <= 15; dz++) {
                double off = Math.hypot(dx, dz);
                BlockState ground = level.getBlockState(new BlockPos(foot.getX() + dx, y - 1, foot.getZ() + dz));
                bare += GroundBlocks.openRed(ground) ? 1 : 0;
                left += off < 9 && Turf.is(ground) ? 1 : 0;
                beyond += off > 14 && GroundBlocks.openRed(ground) ? 1 : 0;
            }
        }
        Forest.get(level).forgetInside(helper.getBounds());
        helper.assertTrue(bare > 170 && left == 0 && beyond == 0, "the baobab's apron: " + bare + " bare, " + left + " turf left under it, " + beyond + " bare far out");
        helper.succeed();
    }
}
