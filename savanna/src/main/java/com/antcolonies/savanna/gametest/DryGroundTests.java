package com.antcolonies.savanna.gametest;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import com.antcolonies.block.SoilRamps;
import com.antcolonies.gametest.TestClock;
import com.antcolonies.registry.ModTags;
import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.block.DryGrassBlock;
import com.antcolonies.savanna.block.RosePlumeGrassBlock;
import com.antcolonies.savanna.block.TallDryGrassBlock;
import com.antcolonies.savanna.block.bone.CarcassBlock;
import com.antcolonies.savanna.block.ground.DustDriftBlock;
import com.antcolonies.savanna.block.ground.PanTracksBlock;
import com.antcolonies.savanna.block.ground.Turf;
import com.antcolonies.savanna.block.HollowLogBlock;
import com.antcolonies.savanna.block.stone.BoulderBlock;
import com.antcolonies.savanna.registry.BoneBlocks;
import com.antcolonies.savanna.registry.GroundBlocks;
import com.antcolonies.savanna.registry.SavannaBlocks;
import com.antcolonies.savanna.registry.StoneBlocks;
import com.antcolonies.savanna.worldgen.BonesFeature;
import com.antcolonies.savanna.worldgen.BoulderFeature;
import com.antcolonies.savanna.worldgen.BoulderShape;
import com.antcolonies.savanna.worldgen.DriedPan;
import com.antcolonies.savanna.worldgen.DryGround;
import com.antcolonies.savanna.worldgen.DryGroundFeature;
import com.antcolonies.savanna.worldgen.Drylands;
import com.antcolonies.savanna.worldgen.DustDriftFeature;
import com.antcolonies.savanna.worldgen.DustDrifts;
import com.antcolonies.savanna.worldgen.GrassFields;
import com.antcolonies.savanna.worldgen.GrassFieldsFeature;
import com.antcolonies.savanna.worldgen.OldWoodFeature;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The dry savanna's ground (the drylands, step 2, {@code docs/plans/dry-savanna.md}): the straw turf and the three bare
 * earths as blocks, the one judge of grass ground ({@link Turf}), and new land laying them by the one rule
 * ({@link DryGround}, {@link DryGroundFeature}) with its fields of grass and the trails between them ({@link GrassFields},
 * {@link GrassFieldsFeature}); and no cave opening in any savanna's ground ({@link com.antcolonies.savanna.worldgen.CaveRoof}).
 */
@GameTestHolder(SavannaMod.MODID)
@PrefixGameTestTemplate(false)
public class DryGroundTests {
    static final int GRASS = WarthogBurrowTests.GRASS, FEET = WarthogBurrowTests.FEET;

    private static BlockState straw() {
        return GroundBlocks.STRAW_TURF.get().defaultBlockState();
    }

    /** All are soil (plants, animals and colonies treat them as dirt); only the turf is grass ground. */
    @GameTest(template = "arena", timeoutTicks = 100, skyAccess = true)
    public static void theDryGroundsAreSoilAndOnlyTheTurfIsGrassGround(GameTestHelper helper) {
        WarthogBurrowTests.deepField(helper, 0, 0, 8, 8, 4);
        ServerLevel level = helper.getLevel();
        List<Block> grounds = new java.util.ArrayList<>(GroundBlocks.ranked());
        helper.assertTrue(grounds.remove(GroundBlocks.BEDROCK_PAVEMENT.get()), "the steppe's granite has no place among the grounds' edges");
        BlockState granite = GroundBlocks.BEDROCK_PAVEMENT.get().defaultBlockState();   // (the one that is rock)
        helper.assertTrue(!granite.is(BlockTags.DIRT) && !granite.is(ModTags.DIGGABLE) && granite.is(BlockTags.MINEABLE_WITH_PICKAXE) && !Turf.is(granite)
                && SoilRamps.carved(granite, Direction.NORTH) == null, "the steppe's granite is taken for soil");
        grounds.addAll(List.of(GroundBlocks.ALKALI_PAN_CLAY.get(), GroundBlocks.ALKALI_PAN_TRACKS_HOOF.get(), GroundBlocks.ALKALI_PAN_TRACKS_PAW.get()));
        for (Block ground : grounds) {
            BlockState s = ground.defaultBlockState();
            helper.assertTrue(s.is(BlockTags.DIRT), ground + " is not in minecraft:dirt (plants and animals would not take it for soil)");
            helper.assertTrue(s.is(ModTags.DIGGABLE), ground + " is not dug by the colonies");
            helper.assertTrue(s.is(BlockTags.MINEABLE_WITH_SHOVEL), ground + " is not dug with a shovel");
            helper.assertTrue(SoilRamps.carved(s, Direction.NORTH) != null, ground + " has no ramp to be carved into");
            helper.assertTrue(Turf.is(s) == (ground == GroundBlocks.STRAW_TURF.get()), ground + ": grass ground? " + Turf.is(s));
        }
        helper.assertTrue(Turf.is(Blocks.GRASS_BLOCK.defaultBlockState()), "Minecraft's grass block is not grass ground");
        helper.assertTrue(!Turf.is(Blocks.DIRT.defaultBlockState()), "dirt is grass ground");
        helper.assertTrue(Turf.bare(straw()).is(Blocks.DIRT), "straw turf with its grass gone is " + Turf.bare(straw()));
        helper.assertTrue(SoilRamps.carved(straw(), Direction.NORTH).is(SoilRamps.DIRT.get()), "a slope carved in straw turf shows the dirt under it");
        helper.assertTrue(SoilRamps.carved(GroundBlocks.RED_EARTH.get().defaultBlockState(), Direction.EAST).is(GroundBlocks.RED_EARTH_RAMP.get()),
                "red earth carves into its own ramp");
        // the savanna's grass tufts stand on straw turf; a tuft keeps to the land's own turf when ground is put back
        BlockPos turf = helper.absolutePos(new BlockPos(4, GRASS, 4));
        level.setBlock(turf, straw(), 3);
        BlockState tuft = SavannaBlocks.DRY_GRASS.get().defaultBlockState();
        helper.assertTrue(tuft.canSurvive(level, turf.above()), "dry grass cannot stand on straw turf");
        helper.assertTrue(Turf.of(level, turf).is(Blocks.GRASS_BLOCK), "outside the savanna the land's turf is " + Turf.of(level, turf));
        helper.succeed();
    }

    /**
     * The dry savanna grows only the savanna's own grass, laid as fields and trails, and none of Minecraft's (the user,
     * 2026-12-13); the woodland, the open woodland and the riverside grow the same grass, lush, and none of Minecraft's
     * either (the user, 2026-12-13), with the straw tufts after it, so they stay as few as they were. The fields come
     * before the bushes, which take their place. The deadwood flats grow the fields' last grass and nothing else: no
     * bush, flower, branch, burrow or family, no living tree. Read from the biomes as the world's makers see them, the mod's added
     * features included.
     */
    @GameTest(template = "arena", timeoutTicks = 100)
    public static void theDrySavannaGrowsOnlyItsOwnGrass(GameTestHelper helper) {
        Set<String> dry = plants(helper, "antcolonies", "dry_savanna");
        helper.assertTrue(dry.contains("antcolonies:grass_fields"), "the dry savanna's grass fields are missing: " + dry);
        List<String> order = List.copyOf(dry);
        helper.assertTrue(order.indexOf("antcolonies:grass_fields") < order.indexOf("antcolonies:raisin_bushes"),
                "the raisin bushes come before the grass: " + dry);
        helper.assertTrue(!dry.contains("antcolonies:patch_dry_grass") && !dry.contains("antcolonies:patch_tall_dry_grass"),
                "the dry savanna also grows the woodland's greener mix: " + dry);
        noneOfMinecrafts(helper, "the dry savanna", dry);
        Set<String> flats = plants(helper, "antcolonies", "deadwood_flats");
        noneOfMinecrafts(helper, "the deadwood flats", flats);
        // (the river's own are asked in every savanna land and laid only in or by its water)
        Set<String> harmless = Set.of("antcolonies:grass_fields", "minecraft:glow_lichen", "antcolonies:river_algae", "antcolonies:river_remains",
                "antcolonies:crocodile_nests", "antcolonies:hippo_pods", "antcolonies:river_plants");
        for (String plant : flats) {
            helper.assertTrue(harmless.contains(plant), "the deadwood flats grow " + plant + " (of " + flats + ")");
        }
        helper.assertTrue(flats.contains("antcolonies:grass_fields"), "the deadwood flats' last grass is missing: " + flats);
        var bare = helper.getLevel().registryAccess().registryOrThrow(net.minecraft.core.registries.Registries.BIOME).getHolderOrThrow(Drylands.DEADWOOD_FLATS);
        for (String tree : List.of("umbrella_thorn_v2", "camel_thorn_v2", "baobab", "fig", "doum")) {
            helper.assertTrue(!com.antcolonies.savanna.tree.TreeLands.mayStand(tree, bare), "a living " + tree + " may stand on the deadwood flats");
        }
        helper.assertTrue(!com.antcolonies.savanna.tree.TreeLands.alone(bare), "a lone tree may stand on the deadwood flats");
        helper.assertTrue(com.antcolonies.savanna.worldgen.MudSites.dryLand(bare) && !com.antcolonies.savanna.worldgen.MudSites.grassLand(bare)
                && !com.antcolonies.savanna.worldgen.WarthogFamilyFeature.land(bare), "the deadwood flats are land for burrows and herds");
        // the red thornveld (2026-12-14): the gold plain's own plants and its thorn thickets (laid in the grass, off the raisin bushes), no lone
        // tree, boulder or woodland bush, and no termite mound while the termites are being remade (the user's word); burrows and herds as on the plain
        List<String> inRed = List.copyOf(plants(helper, "antcolonies", "red_thornveld"));
        helper.assertTrue(inRed.indexOf("antcolonies:raisin_bushes") >= 0 && inRed.indexOf("antcolonies:grass_fields") < inRed.indexOf("antcolonies:raisin_bushes")
                && inRed.indexOf("antcolonies:raisin_bushes") < inRed.indexOf("antcolonies:thorn_thickets"), "the red thornveld's bushes come too early, or never: " + inRed);
        Set<String> thorns = new java.util.HashSet<>(inRed);
        thorns.removeAll(Set.of("antcolonies:thorn_thickets", "antcolonies:thornveld_finds"));
        helper.assertTrue(inRed.indexOf("antcolonies:thornveld_finds") > inRed.indexOf("antcolonies:thorn_thickets"), "the red thornveld's melons and truffles come too early, or never: " + inRed);
        helper.assertTrue(thorns.equals(dry), "the red thornveld lists other plants than the dry savanna, its thickets and its finds: " + inRed + " and " + dry);
        var red = helper.getLevel().registryAccess().registryOrThrow(net.minecraft.core.registries.Registries.BIOME).getHolderOrThrow(Drylands.RED_THORNVELD);
        var gold = helper.getLevel().registryAccess().registryOrThrow(net.minecraft.core.registries.Registries.BIOME).getHolderOrThrow(Drylands.DRY_SAVANNA);
        for (String tree : List.of("umbrella_thorn_v2", "camel_thorn_v2", "baobab", "fig", "doum", "shepherds_tree")) {
            helper.assertTrue(!com.antcolonies.savanna.tree.TreeLands.mayStand(tree, red), "a " + tree + " may stand in the red thornveld as in the woodland");
            boolean giant = tree.equals("camel_thorn_v2") || tree.equals("baobab"); // (one alone over the scrub, step 4)
            helper.assertTrue(com.antcolonies.savanna.tree.TreeLands.overTheThornveld(tree, red) == giant && !com.antcolonies.savanna.tree.TreeLands.overTheThornveld(tree, gold),
                    "a " + tree + " as a lone giant of the red thornveld");
        }
        helper.assertTrue(!com.antcolonies.savanna.tree.TreeLands.alone(red) && !com.antcolonies.savanna.tree.TreeLands.woodland(red),
                "the red thornveld is land for lone trees or the woodland's bushes");
        helper.assertTrue(com.antcolonies.savanna.worldgen.MudSites.grassLand(red) && com.antcolonies.savanna.worldgen.WarthogFamilyFeature.land(red),
                "the red thornveld is no land for burrows and herds");
        var mound = helper.getLevel().registryAccess().registryOrThrow(net.minecraft.core.registries.Registries.STRUCTURE)
                .getOrThrow(com.antcolonies.savanna.worldgen.MoundPlaces.STRUCTURE).biomes();
        // no mounds in any dryland till Termites 2.0 is finished (the user, 2026-12-14: they break the new lands); the woodlands keep theirs
        var open = helper.getLevel().registryAccess().registryOrThrow(net.minecraft.core.registries.Registries.BIOME).getHolderOrThrow(Drylands.OPEN_WOODLAND);
        var wooded = helper.getLevel().registryAccess().registryOrThrow(net.minecraft.core.registries.Registries.BIOME).getHolderOrThrow(net.minecraft.world.level.biome.Biomes.SAVANNA);
        helper.assertTrue(!mound.contains(red) && !mound.contains(gold) && !mound.contains(bare) && mound.contains(open) && mound.contains(wooded),
                "mounds in the red thornveld " + mound.contains(red) + ", the dry savanna " + mound.contains(gold) + ", the flats " + mound.contains(bare)
                        + ", the open woodland " + mound.contains(open) + ", the woodland " + mound.contains(wooded));
        for (var land : helper.getLevel().registryAccess().registryOrThrow(net.minecraft.core.registries.Registries.BIOME).getTagOrEmpty(Drylands.DRYLANDS)) {
            helper.assertTrue(!mound.contains(land), "mounds in a dryland: " + land.unwrapKey());
        }
        // the rocky steppe (2026-12-15): the gold plain's own plants and the rock's, no tree, boulder or woodland bush, loose stones on its gravel; burrows and herds as on the plain
        List<String> onSteppe = List.copyOf(plants(helper, "antcolonies", "rocky_steppe"));
        helper.assertTrue(onSteppe.indexOf("antcolonies:steppe_flora") > onSteppe.indexOf("antcolonies:raisin_bushes"), "the rocky steppe's own plants come too early, or never: " + onSteppe);
        Set<String> inSteppe = new java.util.HashSet<>(onSteppe);
        inSteppe.remove("antcolonies:steppe_flora"); // (its step 3: aloes, sansevieria, berries, the rain's plants)
        helper.assertTrue(inSteppe.equals(dry), "the rocky steppe lists other plants than the dry savanna and its own: " + onSteppe + " and " + dry);
        var steppe = helper.getLevel().registryAccess().registryOrThrow(net.minecraft.core.registries.Registries.BIOME).getHolderOrThrow(Drylands.ROCKY_STEPPE);
        for (String tree : List.of("umbrella_thorn_v2", "camel_thorn_v2", "baobab", "fig", "doum", "shepherds_tree")) {
            helper.assertTrue(!com.antcolonies.savanna.tree.TreeLands.mayStand(tree, steppe) && !com.antcolonies.savanna.tree.TreeLands.overTheThornveld(tree, steppe),
                    "a " + tree + " may stand on the rocky steppe");
        }
        helper.assertTrue(!com.antcolonies.savanna.tree.TreeLands.alone(steppe) && !com.antcolonies.savanna.tree.TreeLands.woodland(steppe),
                "the rocky steppe is land for lone trees or the woodland's bushes");
        helper.assertTrue(com.antcolonies.savanna.worldgen.MudSites.grassLand(steppe) && com.antcolonies.savanna.worldgen.WarthogFamilyFeature.land(steppe),
                "the rocky steppe is no land for burrows and herds");
        helper.assertTrue(!BoulderFeature.boulders(steppe) && !BoulderFeature.boulders(red) && BoulderFeature.boulders(gold) && BoulderFeature.boulders(bare),
                "boulders in the rocky steppe, or in the thornveld, or none on the plain");
        helper.assertTrue(steppe.is(Drylands.DRYLANDS), "the rocky steppe is no dryland");
        helper.assertTrue(!dry.contains("antcolonies:patch_lush_grass"), "the dry savanna grows the woodland's lush grass: " + dry);
        for (String land : List.of("minecraft:savanna", "minecraft:savanna_plateau", "minecraft:windswept_savanna", "antcolonies:open_woodland",
                "antcolonies:savanna_floodplain", "antcolonies:savanna_river")) {
            Set<String> wood = plants(helper, land.substring(0, land.indexOf(':')), land.substring(land.indexOf(':') + 1));
            helper.assertTrue(wood.contains("antcolonies:patch_lush_grass") && wood.contains("antcolonies:patch_tall_lush_grass"),
                    land + " has no lush grass: " + wood);
            if (!land.equals("antcolonies:savanna_river")) {      // (the river's own narrow land never had straw)
                List<String> laid = List.copyOf(wood);
                helper.assertTrue(wood.contains("antcolonies:patch_dry_grass") && wood.contains("antcolonies:patch_tall_dry_grass"),
                        land + " lost the savanna's grass tufts: " + wood);
                helper.assertTrue(laid.indexOf("antcolonies:patch_lush_grass") < laid.indexOf("antcolonies:patch_dry_grass"),
                        land + " lays the straw tufts before the lush grass: " + wood);
            }
            helper.assertTrue(!wood.contains("antcolonies:grass_fields"), land + " grows the dry savanna's fields: " + wood);
            noneOfMinecrafts(helper, land, wood);
        }
        helper.succeed();
    }

    /** Makes the arena's land (4 blocks under its ground to 12 over, a mound's hump too) this biome; the caller gives it back its old one. */
    static void land(GameTestHelper helper, String biome) {
        var level = helper.getLevel();
        for (int low : new int[] {TermiteMoundTests.SURFACE - 4, TermiteMoundTests.SURFACE, TermiteMoundTests.SURFACE + 4, TermiteMoundTests.SURFACE + 8}) { // (strips: one would be over the command's limit)
            net.minecraft.core.BlockPos a = helper.absolutePos(new net.minecraft.core.BlockPos(0, low, 0)), b = helper.absolutePos(new net.minecraft.core.BlockPos(64, low + 3, 64));
            level.getServer().getCommands().performPrefixedCommand(level.getServer().createCommandSourceStack().withSuppressedOutput().withLevel(level),
                    "fillbiome " + a.getX() + " " + a.getY() + " " + a.getZ() + " " + b.getX() + " " + b.getY() + " " + b.getZ() + " " + biome);
        }
    }

    private static void noneOfMinecrafts(GameTestHelper helper, String land, Set<String> plants) {
        for (String plant : plants) {
            helper.assertTrue(!plant.startsWith("minecraft:patch_grass") && !plant.contains("short_grass") && !plant.equals("minecraft:patch_tall_grass"),
                    land + " grows Minecraft's grass: " + plant);
        }
    }

    /** The names of everything a biome's plant step puts down in new land, in order. */
    private static Set<String> plants(GameTestHelper helper, String namespace, String path) {
        return laid(helper, namespace, path, net.minecraft.world.level.levelgen.GenerationStep.Decoration.VEGETAL_DECORATION);
    }

    private static Set<String> laid(GameTestHelper helper, String namespace, String path, net.minecraft.world.level.levelgen.GenerationStep.Decoration when) {
        var biome = helper.getLevel().registryAccess().registryOrThrow(net.minecraft.core.registries.Registries.BIOME)
                .get(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(namespace, path));
        helper.assertTrue(biome != null, "no biome " + namespace + ":" + path);
        Set<String> names = new java.util.LinkedHashSet<>();
        var steps = biome.getGenerationSettings().features();
        int step = when.ordinal();
        if (step < steps.size()) {
            steps.get(step).forEach(feature -> feature.unwrapKey().ifPresent(key -> names.add(key.location().toString())));
        }
        return names;
    }

    /** It lives as Minecraft's grass block does: onto dirt beside it in the light, back to dirt under a block. */
    @GameTest(template = "arena", timeoutTicks = 200, skyAccess = true)
    public static void strawTurfCreepsOntoDirtInTheLightAndDiesUnderABlock(GameTestHelper helper) {
        TestClock.still(helper, 12.0);
        WarthogBurrowTests.deepField(helper, 0, 0, 8, 8, 4);
        ServerLevel level = helper.getLevel();
        for (int x = 2; x <= 6; x++) {
            for (int z = 2; z <= 6; z++) {
                level.setBlock(helper.absolutePos(new BlockPos(x, GRASS, z)), Blocks.DIRT.defaultBlockState(), 3);
            }
        }
        BlockPos middle = helper.absolutePos(new BlockPos(4, GRASS, 4));
        level.setBlock(middle, straw(), 3);
        helper.runAtTickTime(20, () -> {
            for (int i = 0; i < 400; i++) {
                level.getBlockState(middle).randomTick(level, middle, level.random);
            }
            int spread = 0;
            for (int x = 3; x <= 5; x++) {
                for (int z = 3; z <= 5; z++) {
                    BlockState s = level.getBlockState(helper.absolutePos(new BlockPos(x, GRASS, z)));
                    helper.assertTrue(s.is(GroundBlocks.STRAW_TURF.get()) || s.is(Blocks.DIRT), "straw turf spread something else: " + s);
                    spread += s.is(GroundBlocks.STRAW_TURF.get()) ? 1 : 0;
                }
            }
            helper.assertTrue(spread >= 5, "after 400 ticks of the middle turf only " + spread + " of the 9 blocks are straw turf");
            level.setBlock(middle.above(), Blocks.STONE.defaultBlockState(), 3);
        });
        helper.runAtTickTime(40, () -> {
            for (int i = 0; i < 40; i++) {
                BlockState s = level.getBlockState(middle);
                if (s.isRandomlyTicking()) {
                    s.randomTick(level, middle, level.random);
                }
            }
            helper.assertTrue(level.getBlockState(middle).is(Blocks.DIRT), "straw turf under a stone block is still " + level.getBlockState(middle));
            helper.succeed();
        });
    }

    /**
     * New land's ground on a field: every grass block becomes what the one rule says for its place (straw turf, red
     * earth, its ochre rim), turf at a two-block step is turf as anywhere, a tuft on ground that turns bare goes,
     * one on turf stays, sand is left alone; and in woodland nothing is touched.
     */
    @GameTest(template = "arena", timeoutTicks = 100, skyAccess = true)
    public static void newLandLaysTheDryGroundByTheOneRule(GameTestHelper helper) {
        WarthogBurrowTests.deepField(helper, 0, 0, 48, 24, 4);
        WarthogBurrowTests.tufts(helper, 0, 0, 48, 24);
        ServerLevel level = helper.getLevel();
        int y = helper.absolutePos(new BlockPos(0, GRASS, 0)).getY();
        // the 16 by 16 square from relative 4, 4 (whichever way the test's arena is turned)
        BlockPos a = helper.absolutePos(new BlockPos(4, GRASS, 4)), b = helper.absolutePos(new BlockPos(19, GRASS, 19));
        int x0 = Math.min(a.getX(), b.getX()), z0 = Math.min(a.getZ(), b.getZ());
        BlockPos sand = new BlockPos(x0 + 2, y, z0 + 2);
        level.setBlock(sand, Blocks.SAND.defaultBlockState(), 3);
        level.setBlock(sand.above(), Blocks.AIR.defaultBlockState(), 3);
        // a step: a 3 by 3 block of ground two blocks higher, at 10..12
        Set<BlockPos> raised = new HashSet<>(), stepped = new HashSet<>();
        for (int dx = 10; dx <= 12; dx++) {
            for (int dz = 10; dz <= 12; dz++) {
                BlockPos column = new BlockPos(x0 + dx, y, z0 + dz);
                raised.add(column);
                level.setBlock(column, Blocks.DIRT.defaultBlockState(), 3);
                level.setBlock(column.above(), Blocks.DIRT.defaultBlockState(), 3);
                level.setBlock(column.above(2), Blocks.GRASS_BLOCK.defaultBlockState(), 3);
            }
        }
        for (BlockPos column : raised) {
            for (Direction side : Direction.Plane.HORIZONTAL) {
                if (!raised.contains(column.relative(side))) {
                    stepped.add(column);                    // the raised block's rim
                    stepped.add(column.relative(side));     // and the ground at its foot
                }
            }
        }
        // a seed whose square holds an opening with its rim, most of it turf, and turf at the step
        long seed = 0;
        int red = 0, ochre = 0, turf = 0, turfAtStep = 0;
        for (long s = 1; s < 4000; s++) {
            red = ochre = turf = turfAtStep = 0;
            for (int dx = 0; dx < 16; dx++) {
                for (int dz = 0; dz < 16; dz++) {
                    DryGround.Kind kind = DryGround.kind(s, x0 + dx, z0 + dz, 1.0);
                    red += kind == DryGround.Kind.RED ? 1 : 0;
                    ochre += kind == DryGround.Kind.OCHRE ? 1 : 0;
                    turf += kind == DryGround.Kind.TURF ? 1 : 0;
                    turfAtStep += kind == DryGround.Kind.TURF && stepped.contains(new BlockPos(x0 + dx, y, z0 + dz)) ? 1 : 0;
                }
            }
            if (red >= 4 && ochre >= 3 && turf >= 150 && turfAtStep >= 8) {
                seed = s;
                break;
            }
        }
        helper.assertTrue(seed != 0, "no seed under 4000 lays an opening, its rim and turf at the step in the test's square");
        int laid = DryGroundFeature.lay(level, x0, z0, seed, Drylands.Corners.all(1), Drylands.Corners.all(0), true);
        helper.assertTrue(laid >= 250, "only " + laid + " blocks of the square's 256 were laid (one is sand)");
        for (int dx = 0; dx < 16; dx++) {
            for (int dz = 0; dz < 16; dz++) {
                BlockPos column = new BlockPos(x0 + dx, y, z0 + dz);
                BlockPos top = raised.contains(column) ? column.above(2) : column;
                BlockState state = level.getBlockState(top), over = level.getBlockState(top.above());
                String where = " at " + dx + ", " + dz + " of the square (seed " + seed + ")";
                if (column.equals(sand)) {
                    helper.assertTrue(state.is(Blocks.SAND), "sand was changed to " + state);
                    continue;
                }
                DryGround.Kind kind = DryGround.kind(seed, column.getX(), column.getZ(), 1.0);
                if (kind == DryGround.Kind.TURF) {
                    helper.assertTrue(state.is(GroundBlocks.STRAW_TURF.get()), "the turf is " + state + where);
                    helper.assertTrue(raised.contains(column) || over.is(Blocks.SHORT_GRASS), "the tuft on turf became " + over + where);
                } else {
                    helper.assertTrue(state == DryGroundFeature.earth(kind), "the rule says " + kind + ", the ground is " + state + where);
                    helper.assertTrue(over.isAir(), "a plant stands on bare ground: " + over + where);
                }
            }
        }
        // woodland (the turf's turn to straw has not begun): nothing is touched
        BlockPos c = helper.absolutePos(new BlockPos(28, GRASS, 4)), d = helper.absolutePos(new BlockPos(43, GRASS, 19));
        int wx = Math.min(c.getX(), d.getX()), wz = Math.min(c.getZ(), d.getZ());
        double wood = DryGround.STRAW_FROM;
        helper.assertTrue(DryGroundFeature.lay(level, wx, wz, seed, Drylands.Corners.all(wood), Drylands.Corners.all(0), true) == 0, "woodland ground was changed");
        for (BlockPos p : List.of(new BlockPos(wx, y, wz), new BlockPos(wx + 8, y, wz + 8), new BlockPos(wx + 15, y, wz + 15))) {
            helper.assertTrue(level.getBlockState(p).is(Blocks.GRASS_BLOCK), "woodland grass became " + level.getBlockState(p));
        }
        helper.succeed();
    }

    /**
     * The deadwood flats' edge on a field, the border running through it: gold turf with its grass outside, the flats'
     * grounds inside, each block and each plant what the one rule says for its place; the last tufts clipped, standing on
     * bare pan too; no tall grass left deep in; and a clipped tuft is dead grass (no grazer eats it, bone meal grows a tall
     * dry plant of it).
     */
    @GameTest(template = "arena", timeoutTicks = 100, skyAccess = true)
    public static void theGoldFadesIntoTheDeadwoodFlatsByTheOneRule(GameTestHelper helper) {
        WarthogBurrowTests.deepField(helper, 0, 0, 48, 24, 4);
        ServerLevel level = helper.getLevel();
        BlockPos a = helper.absolutePos(new BlockPos(2, GRASS, 4)), b = helper.absolutePos(new BlockPos(17, GRASS, 19));
        BlockPos c = helper.absolutePos(new BlockPos(26, GRASS, 4)), d = helper.absolutePos(new BlockPos(41, GRASS, 19));
        int y = a.getY(), clippedOnPan = 0, clipped = 0, turf = 0;
        long seed = 20261213;
        // one square at the border (10 to 26 blocks in from corner to corner), one deep in
        for (Drylands.Corners into : new Drylands.Corners[] {new Drylands.Corners(10, 18, 18, 26), Drylands.Corners.all(60)}) {
            boolean edge = into.c00() < 60;
            int x0 = Math.min((edge ? a : c).getX(), (edge ? b : d).getX()), z0 = Math.min((edge ? a : c).getZ(), (edge ? b : d).getZ());
            DryGroundFeature.lay(level, x0, z0, seed, Drylands.Corners.all(1), into, true);
            GrassFieldsFeature.lay(level, x0, z0, seed, Drylands.Corners.all(1), into, true);
            for (int dx = 0; dx < 16; dx++) {
                for (int dz = 0; dz < 16; dz++) {
                    int x = x0 + dx, z = z0 + dz;
                    BlockState ground = level.getBlockState(new BlockPos(x, y, z)), over = level.getBlockState(new BlockPos(x, y + 1, z));
                    String where = " at " + dx + ", " + dz + (edge ? " of the edge" : " deep in");
                    DryGround.Kind kind = DryGround.kind(seed, x, z, 1, into.at(dx, dz));
                    helper.assertTrue(ground == (kind == DryGround.Kind.TURF ? straw() : DryGroundFeature.earth(kind)), "the rule says " + kind + ", there lies " + ground + where);
                    helper.assertTrue(GroundBlocks.onFlats(ground) == kind.flats(), ground + " is taken for the wrong land" + where);
                    GrassFields.Plant plant = kind == DryGround.Kind.TURF ? GrassFields.plant(seed, x, z, 1, into.at(dx, dz))
                            : kind.flats() ? GrassFields.stubble(seed, x, z, into.at(dx, dz)) : GrassFields.Plant.NONE;
                    helper.assertTrue(plant == GrassFields.Plant.NONE ? over.isAir() : plant == GrassFields.Plant.TALL ? over.is(SavannaBlocks.TALL_DRY_GRASS.get())
                            : over.is(SavannaBlocks.DRY_GRASS.get()), "the rule grows " + plant + ", there stands " + over + where);
                    if (plant == GrassFields.Plant.CLIPPED) {
                        clipped++;
                        helper.assertTrue(over.getValue(DryGrassBlock.GROWTH) == DryGrassBlock.Growth.CLIPPED && over.canSurvive(level, new BlockPos(x, y + 1, z)),
                                "a clipped tuft is " + over + where);
                        clippedOnPan += kind.flats() ? 1 : 0;
                    }
                    if (plant == GrassFields.Plant.SHORT || plant == GrassFields.Plant.TALL) {
                        // the plains' lasting green (2026-12-19): the tufts the rule names stand lush, fresh food that never dries
                        boolean stays = GrassFields.lasting(seed, x, z, false);
                        helper.assertTrue((over.getValue(DryGrassBlock.GROWTH) == DryGrassBlock.Growth.LUSH) == stays,
                                "the rule says lasting green " + stays + ", there stands " + over + where);
                        helper.assertTrue(!stays || com.antcolonies.savanna.animal.Grazing.edible(over) && !over.isRandomlyTicking(),
                                "a lasting green tuft is no lasting food: " + over + where);
                    }
                    turf += kind == DryGround.Kind.TURF ? 1 : 0;
                    helper.assertTrue(edge || kind != DryGround.Kind.TURF && plant != GrassFields.Plant.TALL && plant != GrassFields.Plant.SHORT, kind + " with " + plant + where);
                }
            }
        }
        helper.assertTrue(turf >= 40 && clipped >= 3 && clippedOnPan >= 1, turf + " turf at the edge, " + clipped + " clipped tufts, " + clippedOnPan + " on the pan");
        BlockPos spot = helper.absolutePos(new BlockPos(22, FEET, 12));
        BlockState stubble = SavannaBlocks.DRY_GRASS.get().defaultBlockState().setValue(DryGrassBlock.GROWTH, DryGrassBlock.Growth.CLIPPED);
        level.setBlock(spot, stubble, 3);
        helper.assertTrue(!com.antcolonies.savanna.animal.Grazing.edible(stubble), "a grazer eats a clipped tuft");
        helper.assertTrue(!stubble.isRandomlyTicking(), "a clipped tuft goes on drying");
        ((DryGrassBlock) stubble.getBlock()).performBonemeal(level, level.random, spot, stubble);
        helper.assertTrue(level.getBlockState(spot).is(SavannaBlocks.TALL_DRY_GRASS.get()) && level.getBlockState(spot).getValue(DryGrassBlock.GROWTH) == DryGrassBlock.Growth.DRY,
                "bone meal makes of a clipped tuft " + level.getBlockState(spot));
        helper.succeed();
    }

    /**
     * The rocky steppe on a field, its edge and deep in: each block of ground what the one rule says for its place (whole steppes,
     * 2026-12-17: silver turf, gravel, flat granite and broken rock), the rock all the way down through the soil; wine-red and silver
     * grass on the turf alone, none of the plain's gold; loose stones on the gravel where they belong, and nothing else.
     */
    @GameTest(template = "arena", timeoutTicks = 100, skyAccess = true)
    public static void theGoldFadesIntoTheRockySteppeByTheOneRule(GameTestHelper helper) {
        WarthogBurrowTests.deepField(helper, 0, 0, 48, 24, 4);
        ServerLevel level = helper.getLevel();
        BlockPos a = helper.absolutePos(new BlockPos(2, GRASS, 4)), b = helper.absolutePos(new BlockPos(17, GRASS, 19));
        BlockPos c = helper.absolutePos(new BlockPos(26, GRASS, 4)), d = helper.absolutePos(new BlockPos(41, GRASS, 19));
        int y = a.getY(), deepX = Math.min(c.getX(), d.getX()), deepZ = Math.min(c.getZ(), d.getZ());
        // a seed whose deep square holds granite, small stones, turf with grass, and loose stones
        long seed = 0;
        for (long s = 1; s < 20000 && seed == 0; s++) {
            int bare = 0, small = 0, grass = 0, wine = 0, loose = 0;
            for (int i = 0; i < 256; i++) {
                int x = deepX + (i & 15), z = deepZ + (i >> 4);
                DryGround.Kind kind = DryGround.steppe(s, x, z, 1, 60);
                boolean rock = kind == DryGround.Kind.PAVEMENT || kind == DryGround.Kind.ROCK;
                GrassFields.Plant plant = kind == DryGround.Kind.TURF ? GrassFields.steppe(s, x, z, 1, 60) : GrassFields.Plant.NONE;
                bare += rock ? 1 : 0;
                small += kind == DryGround.Kind.STEPPE ? 1 : 0;
                grass += plant == GrassFields.Plant.SILVER_TALL || plant == GrassFields.Plant.SILVER_SHORT ? 1 : 0;
                wine += plant == GrassFields.Plant.WINE ? 1 : 0;
                loose += kind == DryGround.Kind.STEPPE && DryGround.stones(s, x, z, 60) ? 1 : 0;
            }
            seed = bare >= 10 && small >= 5 && grass >= 6 && wine >= 3 && loose >= 1 ? s : 0;
        }
        helper.assertTrue(seed != 0, "no seed under 20000 has rock, gravel, both grasses and loose stones in the test's square");
        for (Drylands.Corners into : new Drylands.Corners[] {new Drylands.Corners(10, 18, 18, 26), Drylands.Corners.all(60)}) {
            boolean edge = into.c00() < 60;
            int x0 = edge ? Math.min(a.getX(), b.getX()) : deepX, z0 = edge ? Math.min(a.getZ(), b.getZ()) : deepZ;
            Drylands.Corners none = Drylands.Corners.all(0), driest = Drylands.Corners.all(1);
            DryGroundFeature.lay(level, x0, z0, seed, driest, none, none, into, true);
            BoulderFeature.stones(level, x0, z0, seed, into, true);
            GrassFieldsFeature.lay(level, x0, z0, seed, driest, none, none, into, true);
            for (int dx = 0; dx < 16; dx++) {
                for (int dz = 0; dz < 16; dz++) {
                    int x = x0 + dx, z = z0 + dz;
                    double in = into.at(dx, dz);
                    BlockState ground = level.getBlockState(new BlockPos(x, y, z)), over = level.getBlockState(new BlockPos(x, y + 1, z));
                    String where = " at " + dx + ", " + dz + (edge ? " of the edge" : " deep in") + " (seed " + seed + ")";
                    DryGround.Kind kind = DryGround.steppe(seed, x, z, 1, in);
                    boolean rock = kind == DryGround.Kind.PAVEMENT, broken = kind == DryGround.Kind.ROCK;
                    BlockState want = kind == DryGround.Kind.TURF ? GroundBlocks.STEPPE_TURF.get().defaultBlockState() : DryGroundFeature.earth(kind);
                    if (rock && level.getBlockState(new BlockPos(x, y - 1, z)).is(GroundBlocks.ROCK_POOL.get())) {
                        continue; // (a rain pool is worn into the granite here, wet or dry: where they lie goes by the place on the map)
                    }
                    helper.assertTrue(broken ? ground.is(Blocks.ANDESITE) || ground.is(Blocks.TUFF) || ground.is(Blocks.DRIPSTONE_BLOCK) : ground == want,
                            "the rule says " + kind + ", there lies " + ground + where);
                    for (int down = 1; down <= 2; down++) {
                        BlockState under = level.getBlockState(new BlockPos(x, y - down, z));
                        helper.assertTrue(under.is(GroundBlocks.BEDROCK_PAVEMENT.get()) == rock, under + " lies " + down + " under " + kind + where);
                    }
                    if (kind == DryGround.Kind.STEPPE) {
                        helper.assertTrue(DryGround.stones(seed, x, z, in) ? over.is(StoneBlocks.SAVANNA_COBBLES.get()) : over.isAir(), over + " on the gravel" + where);
                        continue;
                    }
                    GrassFields.Plant plant = kind == DryGround.Kind.TURF ? GrassFields.steppe(seed, x, z, 1, in) : GrassFields.Plant.NONE;
                    helper.assertTrue(plant == GrassFields.Plant.NONE ? over.isAir() : over.is(plant == GrassFields.Plant.WINE ? SavannaBlocks.WINE_GRASS.get()
                            : com.antcolonies.savanna.registry.SteppeFloraBlocks.SILVER_BUSHMAN_GRASS.get()), "the rule grows " + plant + ", there stands " + over + where);
                    helper.assertTrue(over.isAir() || over.canSurvive(level, new BlockPos(x, y + 1, z)), over + " cannot stand on " + ground + where);
                }
            }
        }
        helper.succeed();
    }

    /**
     * BUGS 660: the first {@link CaveRoof#ROOF} blocks under a savanna's ground are kept from Minecraft's cave and ravine
     * diggers, the rock below them is not, nor any other land's ground; and all three of the overworld's diggers are ours
     * (a ravine ran 26 deep through a savanna plain).
     */
    @GameTest(template = "arena", timeoutTicks = 100, skyAccess = true, batch = "cave_roof")
    public static void noCaveOpensInTheSavannasGround(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos top = helper.absolutePos(new BlockPos(24, TermiteMoundTests.SURFACE, 24)); // (at the height the biome is set at)
        level.setBlock(top, Blocks.GRASS_BLOCK.defaultBlockState(), 2);
        for (int up = 1; up < 10; up++) {
            level.setBlock(top.above(up), Blocks.AIR.defaultBlockState(), 2);
        }
        var chunk = level.getChunk(top);
        net.minecraft.world.level.levelgen.Heightmap.primeHeightmaps(chunk, java.util.EnumSet.of(net.minecraft.world.level.levelgen.Heightmap.Types.OCEAN_FLOOR_WG));
        String was = level.getBiome(top).unwrapKey().orElseThrow().location().toString();
        for (String land : List.of("antcolonies:dry_savanna", "antcolonies:rocky_steppe", "antcolonies:savanna_river", "minecraft:savanna", "minecraft:plains")) {
            land(helper, land);
            boolean savanna = !land.equals("minecraft:plains");
            helper.assertTrue(com.antcolonies.savanna.worldgen.CaveRoof.keeps(chunk, top) == savanna, "the top block of " + land + " kept? " + !savanna);
            helper.assertTrue(com.antcolonies.savanna.worldgen.CaveRoof.keeps(chunk, top.below(com.antcolonies.savanna.worldgen.CaveRoof.ROOF - 2)) == savanna, "the roof of " + land + " kept? " + !savanna);
            helper.assertTrue(!com.antcolonies.savanna.worldgen.CaveRoof.keeps(chunk, top.below(com.antcolonies.savanna.worldgen.CaveRoof.ROOF)), "deep rock under " + land + " is kept too");
        }
        land(helper, was);
        var diggers = level.registryAccess().registryOrThrow(net.minecraft.core.registries.Registries.CONFIGURED_CARVER);
        for (String name : List.of("cave", "cave_extra_underground", "canyon")) {
            var digger = diggers.get(net.minecraft.resources.ResourceLocation.withDefaultNamespace(name));
            var kind = net.minecraft.core.registries.BuiltInRegistries.CARVER.getKey(digger.worldCarver());
            helper.assertTrue(kind.getNamespace().equals(SavannaMod.MODID), "minecraft:" + name + " is dug by " + kind);
        }
        helper.succeed();
    }

    /**
     * The red thornveld on a field, its edge and deep in: each block of ground, each plant and each pile of kicked-up dust what
     * the one rule says for its place, the pink grass on bare earth too; and the pink grass is no termite's food (nothing
     * of the termites' changes before Termites 2.0), tall by bone meal, whole only to shears.
     */
    @GameTest(template = "arena", timeoutTicks = 100, skyAccess = true)
    public static void theGoldFadesIntoTheRedThornveldByTheOneRule(GameTestHelper helper) {
        WarthogBurrowTests.deepField(helper, 0, 0, 48, 24, 4);
        ServerLevel level = helper.getLevel();
        BlockPos a = helper.absolutePos(new BlockPos(2, GRASS, 4)), b = helper.absolutePos(new BlockPos(17, GRASS, 19));
        BlockPos c = helper.absolutePos(new BlockPos(26, GRASS, 4)), d = helper.absolutePos(new BlockPos(41, GRASS, 19));
        int y = a.getY(), deepX = Math.min(c.getX(), d.getX()), deepZ = Math.min(c.getZ(), d.getZ());
        // a seed whose deep square holds a dust hollow with its rim, a trail with pink grass, tall too, and a pocket of gold
        long seed = 0;
        for (long s = 1; s < 20000 && seed == 0; s++) {
            int dust = 0, piles = 0, pinkOnEarth = 0, tallPink = 0, gold = 0;
            for (int i = 0; i < 256; i++) {
                int x = deepX + (i & 15), z = deepZ + (i >> 4);
                DryGround.Kind kind = DryGround.thornveld(s, x, z, 1, 60);
                boolean hollow = kind == DryGround.Kind.RED_DUST || kind == DryGround.Kind.TRACKS;
                int pile = hollow ? 0 : DryGround.redDrift(s, x, z, 60);
                GrassFields.Plant plant = hollow || pile > 0 ? GrassFields.Plant.NONE : GrassFields.thornveld(s, x, z, 1, 60, kind == DryGround.Kind.TURF);
                dust += hollow ? 1 : 0;
                piles += pile > 0 ? 1 : 0;
                pinkOnEarth += plant.plume() && kind != DryGround.Kind.TURF ? 1 : 0;
                tallPink += plant == GrassFields.Plant.TALL_PLUME ? 1 : 0;
                gold += plant == GrassFields.Plant.SHORT ? 1 : 0;
            }
            seed = dust >= 12 && piles >= 6 && pinkOnEarth >= 6 && tallPink >= 1 && gold >= 10 ? s : 0;
        }
        helper.assertTrue(seed != 0, "no seed under 20000 has a hollow, pink grass and a pocket of gold in the test's square");
        for (Drylands.Corners into : new Drylands.Corners[] {new Drylands.Corners(10, 18, 18, 26), Drylands.Corners.all(60)}) {
            boolean edge = into.c00() < 60;
            int x0 = edge ? Math.min(a.getX(), b.getX()) : deepX, z0 = edge ? Math.min(a.getZ(), b.getZ()) : deepZ;
            DryGroundFeature.lay(level, x0, z0, seed, Drylands.Corners.all(1), Drylands.Corners.all(0), into, true);
            GrassFieldsFeature.lay(level, x0, z0, seed, Drylands.Corners.all(1), Drylands.Corners.all(0), into, true);
            for (int dx = 0; dx < 16; dx++) {
                for (int dz = 0; dz < 16; dz++) {
                    int x = x0 + dx, z = z0 + dz;
                    double in = into.at(dx, dz);
                    BlockState ground = level.getBlockState(new BlockPos(x, y, z)), over = level.getBlockState(new BlockPos(x, y + 1, z));
                    String where = " at " + dx + ", " + dz + (edge ? " of the edge" : " deep in") + " (seed " + seed + ")";
                    DryGround.Kind kind = DryGround.thornveld(seed, x, z, 1, in);
                    helper.assertTrue(ground == (kind == DryGround.Kind.TURF ? straw() : DryGroundFeature.earth(kind)), "the rule says " + kind + ", there lies " + ground + where);
                    helper.assertTrue(!GroundBlocks.onFlats(ground), ground + " is taken for the deadwood flats' ground" + where);
                    boolean hollow = kind == DryGround.Kind.RED_DUST || kind == DryGround.Kind.TRACKS;
                    int pile = hollow ? 0 : DryGround.redDrift(seed, x, z, in);
                    if (hollow || pile > 0) {
                        helper.assertTrue(hollow ? over.isAir() : over.is(GroundBlocks.RED_DUST_DRIFT.get())
                                && com.antcolonies.savanna.block.ground.DustDriftBlock.layers(over) == pile, "a hollow's rim of " + pile + " is " + over + where);
                        continue;
                    }
                    GrassFields.Plant plant = GrassFields.thornveld(seed, x, z, 1, in, kind == DryGround.Kind.TURF);
                    Block want = switch (plant) {
                        case SHORT, CLIPPED -> SavannaBlocks.DRY_GRASS.get();
                        case TALL -> SavannaBlocks.TALL_DRY_GRASS.get();
                        case PLUME -> SavannaBlocks.ROSE_PLUME_GRASS.get();
                        case TALL_PLUME -> SavannaBlocks.TALL_ROSE_PLUME_GRASS.get();
                        default -> Blocks.AIR;
                    };
                    helper.assertTrue(over.is(want), "the rule grows " + plant + ", there stands " + over + where);
                    helper.assertTrue(over.isAir() || over.canSurvive(level, new BlockPos(x, y + 1, z)), over + " cannot stand on " + ground + where);
                    if (plant.plume()) {
                        helper.assertTrue(over.getValue(RosePlumeGrassBlock.STAGE).ordinal() == GrassFields.plumeStage(seed, x, z) && !over.isRandomlyTicking(),
                                "the pink grass is " + over + where);
                    }
                }
            }
        }
        BlockPos spot = helper.absolutePos(new BlockPos(22, FEET, 12));
        BlockState pink = SavannaBlocks.ROSE_PLUME_GRASS.get().defaultBlockState().setValue(RosePlumeGrassBlock.STAGE, RosePlumeGrassBlock.Stage.DRYING);
        level.setBlock(spot, pink, 3);
        var food = com.antcolonies.species.SpeciesProfiles.get(com.antcolonies.savanna.SavannaSpecies.MACROTERMES).food();
        ((RosePlumeGrassBlock) pink.getBlock()).performBonemeal(level, level.random, spot, pink);
        BlockState grown = level.getBlockState(spot), top = level.getBlockState(spot.above());
        helper.assertTrue(grown.is(SavannaBlocks.TALL_ROSE_PLUME_GRASS.get()) && grown.getValue(RosePlumeGrassBlock.STAGE) == RosePlumeGrassBlock.Stage.DRYING
                && top.is(grown.getBlock()) && top.getValue(RosePlumeGrassBlock.STAGE) == RosePlumeGrassBlock.Stage.DRYING, "bone meal makes " + grown + " under " + top);
        for (BlockState s : List.of(pink, grown)) {
            helper.assertTrue(food.plantFor(s) == null, "termites eat " + s);
            helper.assertTrue(Block.getDrops(s, level, spot, null).isEmpty(), s + " drops " + Block.getDrops(s, level, spot, null) + " to a bare hand");
            helper.assertTrue(Block.getDrops(s, level, spot, null, null, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.SHEARS)).size() == 1,
                    s + " does not come away to shears");
        }
        helper.succeed();
    }

    /**
     * New land's grass on a field: every block of turf with air over it gets what the one rule says for its place
     * (nothing on a trail, a tuft or a tall plant in a field, a tuft where a tall one has no room), greener under a crown;
     * sand, bare earth and a spot that is taken are left alone; and beyond the chunk's own square nothing grows.
     */
    @GameTest(template = "arena", timeoutTicks = 100, skyAccess = true)
    public static void newLandGrowsTheFieldsByTheOneRule(GameTestHelper helper) {
        WarthogBurrowTests.deepField(helper, 0, 0, 24, 24, 4);
        ServerLevel level = helper.getLevel();
        int y = helper.absolutePos(new BlockPos(0, GRASS, 0)).getY();
        BlockPos a = helper.absolutePos(new BlockPos(4, GRASS, 4)), b = helper.absolutePos(new BlockPos(19, GRASS, 19));
        int x0 = Math.min(a.getX(), b.getX()), z0 = Math.min(a.getZ(), b.getZ());
        // a seed whose square holds a trail, tall plants, and one of them where a low limb will hang
        long seed = 0;
        BlockPos limb = null;
        for (long s = 1; s < 4000 && seed == 0; s++) {
            int trail = 0, tall = 0, tufts = 0;
            BlockPos one = null;
            for (int dx = 0; dx < 16; dx++) {
                for (int dz = 0; dz < 16; dz++) {
                    GrassFields.Plant plant = GrassFields.plant(s, x0 + dx, z0 + dz, 1.0);
                    trail += GrassFields.fromTrail(s, x0 + dx, z0 + dz) < 0 ? 1 : 0;
                    tufts += plant == GrassFields.Plant.SHORT ? 1 : 0;
                    if (plant == GrassFields.Plant.TALL) {
                        tall++;
                        one = new BlockPos(x0 + dx, y, z0 + dz);
                    }
                }
            }
            if (trail >= 30 && tall >= 8 && tufts >= 100) {
                seed = s;
                limb = one;
            }
        }
        helper.assertTrue(seed != 0, "no seed under 4000 grows a field with a trail and tall plants in the test's square");
        Set<BlockPos> taken = new HashSet<>(), shade = new HashSet<>();
        for (int dx = 0; dx < 16; dx++) {                       // two rows that are no turf, a row with a plant on it
            level.setBlock(new BlockPos(x0 + dx, y, z0), Blocks.SAND.defaultBlockState(), 3);
            level.setBlock(new BlockPos(x0 + dx, y, z0 + 1), GroundBlocks.RED_EARTH.get().defaultBlockState(), 3);
            level.setBlock(new BlockPos(x0 + dx, y + 1, z0 + 2), Blocks.DANDELION.defaultBlockState(), 3);
            for (int dz = 0; dz <= 2; dz++) {
                taken.add(new BlockPos(x0 + dx, y, z0 + dz));
            }
            for (int dz = 8; dz < 16; dz++) {                   // a crown over half the square
                BlockPos leaf = new BlockPos(x0 + dx, y + 6, z0 + dz);
                level.setBlock(leaf, Blocks.ACACIA_LEAVES.defaultBlockState().setValue(net.minecraft.world.level.block.LeavesBlock.PERSISTENT, true), 3);
                shade.add(leaf.below(6));
            }
        }
        if (taken.contains(limb)) {
            limb = null;
        } else {
            level.setBlock(limb.above(2), Blocks.ACACIA_LOG.defaultBlockState(), 3);
        }
        int set = GrassFieldsFeature.lay(level, x0, z0, seed, Drylands.Corners.all(1), Drylands.Corners.all(0), true);
        int grown = 0;
        for (int dx = -2; dx < 18; dx++) {
            for (int dz = -2; dz < 18; dz++) {
                BlockPos ground = new BlockPos(x0 + dx, y, z0 + dz);
                BlockState over = level.getBlockState(ground.above());
                String where = " at " + dx + ", " + dz + " of the square (seed " + seed + ")";
                if (taken.contains(ground)) {
                    helper.assertTrue(dz == 2 ? over.is(Blocks.DANDELION) : over.isAir(), "grass where none may stand: " + over + where);
                    continue;
                }
                if (dx < 0 || dz < 0 || dx > 15 || dz > 15) {
                    helper.assertTrue(over.isAir(), "grass outside the chunk's own square: " + over + where);
                    continue;
                }
                GrassFields.Plant plant = GrassFields.plant(seed, ground.getX(), ground.getZ(), 1.0);
                if (plant == GrassFields.Plant.NONE) {
                    helper.assertTrue(over.isAir(), "the rule grows nothing, there stands " + over + where);
                    continue;
                }
                grown++;
                boolean low = ground.equals(limb);
                Block want = (plant == GrassFields.Plant.TALL && !low ? SavannaBlocks.TALL_DRY_GRASS : SavannaBlocks.DRY_GRASS).get();
                helper.assertTrue(over.is(want), "the rule grows " + plant + (low ? " under a limb" : "") + ", there stands " + over + where);
                // (a lasting green tuft, 2026-12-19, stands lush; every other as dry as the old rule says)
                int dried = GrassFields.lasting(seed, ground.getX(), ground.getZ(), shade.contains(ground)) ? DryGrassBlock.Growth.LUSH.ordinal()
                        : GrassFields.dried(seed, ground.getX(), ground.getZ(), shade.contains(ground));
                helper.assertTrue(over.getValue(DryGrassBlock.GROWTH).ordinal() == dried, "its growth is " + over.getValue(DryGrassBlock.GROWTH)
                        + ", the rule says " + dried + where);
                if (want == SavannaBlocks.TALL_DRY_GRASS.get()) {
                    BlockState upper = level.getBlockState(ground.above(2));
                    helper.assertTrue(upper.is(want) && upper.getValue(TallDryGrassBlock.HALF) == DoubleBlockHalf.UPPER
                            && upper.getValue(DryGrassBlock.GROWTH) == over.getValue(DryGrassBlock.GROWTH), "a tall plant's upper half is " + upper + where);
                }
            }
        }
        helper.assertTrue(set == grown && grown >= 80, set + " plants set, " + grown + " stand by the rule");
        helper.succeed();
    }

    /**
     * A boulder on a field (Neon's, 2026-12-13): each of the three laid piece for piece as its shape says, standing on the
     * ground with stone under it, worn earth round its foot and no grass in it; no second one fits on top; an impala's
     * way to the other side goes round it, never into or onto it; and only the dry lands' new land lays them, after its
     * ground and before the plants.
     */
    @GameTest(template = "arena", timeoutTicks = 100, skyAccess = true)
    public static void aBoulderLiesAsItsShapeAndAnimalsGoRoundIt(GameTestHelper helper) {
        WarthogBurrowTests.deepField(helper, 0, 0, 48, 24, 4);
        WarthogBurrowTests.tufts(helper, 0, 0, 48, 24);
        ServerLevel level = helper.getLevel();
        int middle = 9;
        for (BoulderShape.Kind kind : BoulderShape.Kind.values()) {
            BlockPos spot = helper.absolutePos(new BlockPos(middle, FEET, 12));
            middle += 14;
            BoulderShape shape = new BoulderShape(kind, 1, true, 1, kind.sink);
            BlockPos at = BoulderFeature.fits(level, shape, spot.getX(), spot.getZ(), (x, z) -> true, true);
            helper.assertTrue(spot.equals(at), kind + " does not fit on a level field: " + at + " for " + spot);
            helper.assertTrue(BoulderFeature.fits(level, shape, spot.getX(), spot.getZ(), (x, z) -> false, true) == null, kind + " fits where it is kept off");
            BoulderFeature.lay(level, shape, at);
            int pieces = 0, worn = 0;
            for (int dx = -5; dx < 5; dx++) {
                for (int dz = -5; dz < 5; dz++) {
                    for (int y = 0; y < 5; y++) {
                        BlockState state = level.getBlockState(at.offset(dx, y, dz));
                        int cells = shape.cells(dx, y, dz);
                        String where = kind + " at " + dx + " " + y + " " + dz + ": ";
                        if (cells == 0) {
                            helper.assertTrue(state.isAir() || state.is(Blocks.SHORT_GRASS), where + "a piece too many: " + state);
                            continue;
                        }
                        pieces++;
                        helper.assertTrue(state.is(StoneBlocks.SAVANNA_BOULDER.get()) && BoulderBlock.cells(state) == cells, where + "the piece is " + state);
                        helper.assertTrue(state.getValue(BoulderBlock.FOOT) == (y == 0), where + "its foot is wrong");
                        helper.assertTrue(level.getBlockState(at.offset(dx, y + 1, dz)).getBlock() != Blocks.SHORT_GRASS, where + "grass left on it");
                    }
                    for (int y = -3; y < 0; y++) {
                        helper.assertTrue(level.getBlockState(at.offset(dx, y, dz)).is(StoneBlocks.SAVANNA_STONE.get()) == shape.stone(dx, y, dz, 0),
                                kind + " under the ground at " + dx + " " + y + " " + dz);
                    }
                    worn += level.getBlockState(at.offset(dx, -1, dz)).is(GroundBlocks.OCHRE_EARTH.get()) ? 1 : 0;
                }
            }
            helper.assertTrue(pieces >= 20 && worn >= 6, kind + " has " + pieces + " pieces and " + worn + " blocks of worn earth at its foot");
            helper.assertTrue(BoulderFeature.fits(level, shape, spot.getX(), spot.getZ(), (x, z) -> true, true) == null, "a second " + kind + " fits into the first");

            var impala = com.antcolonies.savanna.registry.SavannaEntities.IMPALA.get().create(level);
            BlockPos from = at.offset(0, 0, -6), to = at.offset(0, 0, 6);
            impala.moveTo(from.getX() + 0.5, from.getY(), from.getZ() + 0.5);
            impala.setOnGround(true);
            var way = impala.getNavigation().createPath(to, 0);
            helper.assertTrue(way != null && way.canReach(), "an impala finds no way round " + kind);
            for (int i = 0; i < way.getNodeCount(); i++) {
                BlockPos step = way.getNodePos(i);
                helper.assertTrue(step.getY() == at.getY() && !level.getBlockState(step).is(StoneBlocks.SAVANNA_BOULDER.get()),
                        "an impala's way past " + kind + " goes over it at " + step.subtract(at).toShortString());
            }
        }
        for (String land : List.of("antcolonies:dry_savanna", "antcolonies:deadwood_flats", "antcolonies:rocky_steppe", "antcolonies:open_woodland", "minecraft:savanna", "antcolonies:savanna_floodplain")) {
            List<String> ground = List.copyOf(laid(helper, land.substring(0, land.indexOf(':')), land.substring(land.indexOf(':') + 1),
                    net.minecraft.world.level.levelgen.GenerationStep.Decoration.FLUID_SPRINGS));
            helper.assertTrue(ground.contains("antcolonies:boulders") == (land.equals("antcolonies:dry_savanna") || land.equals("antcolonies:deadwood_flats")
                    || land.equals("antcolonies:rocky_steppe")), "boulders in " + land + ": " + ground);
            helper.assertTrue(!ground.contains("antcolonies:boulders") || ground.indexOf("antcolonies:boulders") > ground.indexOf("antcolonies:dry_ground"),
                    "the boulders come before the ground: " + ground);
            helper.assertTrue(ground.contains("antcolonies:bones") == land.equals("antcolonies:deadwood_flats"), "old bones in " + land + ": " + ground);
            helper.assertTrue(ground.contains("antcolonies:old_wood") == land.equals("antcolonies:deadwood_flats"), "stumps in " + land + ": " + ground);
            helper.assertTrue(!ground.contains("antcolonies:bones") || ground.indexOf("antcolonies:bones") > ground.indexOf("antcolonies:boulders")
                    && ground.indexOf("antcolonies:old_wood") > ground.indexOf("antcolonies:bones") && ground.indexOf("antcolonies:dust_drifts") > ground.indexOf("antcolonies:old_wood"),
                    "the bones, the old wood and the dust do not come in that order after the boulders: " + ground);
            helper.assertTrue(ground.contains("antcolonies:dust_drifts") == land.equals("antcolonies:deadwood_flats"), "dust piles in " + land + ": " + ground);
            helper.assertTrue(!ground.contains("antcolonies:dust_drifts") || ground.indexOf("antcolonies:dust_drifts") > ground.indexOf("antcolonies:boulders"),
                    "the dust is laid before the boulders it lies behind: " + ground);
        }
        helper.succeed();
    }

    /**
     * A dried pan of the deadwood flats (their plan, step 3) with a whole skeleton, dug chunk by chunk in no order into
     * their bare ground, half of it a block higher, with a log standing in it: every column what the plan says (its clay, the
     * prints the way the animal went, the ground over it gone), the log's left as it was, nothing past its ring touched; the
     * bones where they were planned. No grass grows in it after and no boulder fits; an impala walks down, across and
     * out, round the bones; a bone drops when its clay is dug. Loose bones lie on the flats' bare ground only.
     */
    @GameTest(template = "arena", timeoutTicks = 100, skyAccess = true)
    public static void aDriedPanIsDugAsItIsPlannedWithItsBones(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos a = helper.absolutePos(new BlockPos(0, GRASS, 0)), b = helper.absolutePos(new BlockPos(63, GRASS, 63));
        int x0 = (Math.min(a.getX(), b.getX()) + 15) & ~15, z0 = (Math.min(a.getZ(), b.getZ()) + 15) & ~15, y = a.getY(), bare = 0;
        Drylands.Corners deep = Drylands.Corners.all(60), dry = Drylands.Corners.all(1);
        WarthogBurrowTests.deepField(helper, 0, 0, 63, 63, 4);
        for (int x = x0; x < x0 + 48; x++) {
            for (int z = z0 + 24; z < z0 + 48; z++) {
                level.setBlock(new BlockPos(x, y, z), Blocks.DIRT.defaultBlockState(), 2);
                level.setBlock(new BlockPos(x, y + 1, z), Blocks.GRASS_BLOCK.defaultBlockState(), 2);
            }
        }
        DriedPan.Plan plan = null;
        for (int dice = 0; plan == null || !plan.skeleton() || plan.across() < 16 || plan.paws().isEmpty(); dice++) {
            plan = DriedPan.plan(net.minecraft.util.RandomSource.create(dice), x0 + 24, z0 + 24, (x, z) -> z < z0 + 24 ? y + 1 : y + 2);
        }
        helper.assertTrue(plan.middle().getY() == y, "the pan is not cut to the lowest ground: " + plan.middle());
        DriedPan.Bone ribs = plan.bones().get(0);
        long standing = plan.floor().keySet().stream().filter(c -> Math.hypot(BlockPos.getX(c) - ribs.x(), BlockPos.getZ(c) - ribs.z()) > 5).sorted().findFirst().orElseThrow();
        int[][] order = {{2, 1}, {0, 0}, {1, 1}, {2, 2}, {0, 2}, {1, 0}, {0, 1}, {2, 0}, {1, 2}};
        java.util.Map<BlockPos, BlockState> before = new java.util.HashMap<>();
        for (int[] o : order) {
            DryGroundFeature.lay(level, x0 + 16 * o[0], z0 + 16 * o[1], 20261213, dry, deep, true);
        }
        BlockPos log = new BlockPos(BlockPos.getX(standing), BlockPos.getZ(standing) < z0 + 24 ? y + 1 : y + 2, BlockPos.getZ(standing));
        level.setBlock(log, Blocks.OAK_LOG.defaultBlockState(), 2);
        for (BlockPos p : BlockPos.betweenClosed(x0, y - 3, z0, x0 + 47, y + 3, z0 + 47)) {
            before.put(p.immutable(), level.getBlockState(p));
        }
        for (int[] o : order) {
            DriedPan.lay(level, plan, x0 + 16 * o[0], z0 + 16 * o[1]);
        }
        java.util.Map<Long, DriedPan.Bone> bones = new java.util.HashMap<>();
        plan.bones().forEach(bone -> bones.put(BlockPos.asLong(bone.x(), 0, bone.z()), bone));
        for (int x = x0; x < x0 + 48; x++) {
            for (int z = z0; z < z0 + 48; z++) {
                long key = BlockPos.asLong(x, 0, z);
                int ground = z < z0 + 24 ? y : y + 1, top = plan.floor().containsKey(key) && key != standing ? plan.top(ground, key) : ground;
                String where = " at " + (x - x0) + ", " + (z - z0) + " of the pan";
                for (int k = y - 3; k <= y + 3; k++) {
                    BlockPos p = new BlockPos(x, k, z);
                    BlockState now = level.getBlockState(p), was = before.get(p);
                    if (plan.floor().containsKey(key) && key != standing && k >= top) {
                        BlockState want = k > top ? k == top + 1 && bones.containsKey(key) ? BonesFeature.state(bones.get(key).piece(), bones.get(key).head()) : Blocks.AIR.defaultBlockState()
                                : plan.paws().containsKey(key) ? GroundBlocks.ALKALI_PAN_TRACKS_PAW.get().defaultBlockState().setValue(PanTracksBlock.FACING, plan.paws().get(key))
                                : plan.hooves().containsKey(key) ? GroundBlocks.ALKALI_PAN_TRACKS_HOOF.get().defaultBlockState().setValue(PanTracksBlock.FACING, plan.hooves().get(key))
                                : GroundBlocks.ALKALI_PAN_CLAY.get().defaultBlockState();
                        helper.assertTrue(now == want, "the plan says " + want + ", there is " + now + where);
                    } else if (plan.floor().containsKey(key) && key != standing && k >= y - 1) {
                        helper.assertTrue(now.is(GroundBlocks.ALKALI_PAN_CLAY.get()), "the pan's side shows " + now + where);
                    } else {
                        helper.assertTrue(now == was || k == ground && plan.ring().contains(key) && now.is(GroundBlocks.HARDPAN_CRACKED.get()), was + " became " + now + where);
                    }
                }
                bare += plan.floor().containsKey(key) ? 1 : 0;
            }
        }
        helper.assertTrue(level.getBlockState(log).is(Blocks.OAK_LOG), "the log in the pan is gone");
        // nothing grows in it, no boulder lies in it
        for (int[] o : order) {
            GrassFieldsFeature.lay(level, x0 + 16 * o[0], z0 + 16 * o[1], 20261213, dry, deep, true);
            helper.assertTrue(DriedPan.lay(level, plan, x0 + 16 * o[0], z0 + 16 * o[1]) <= 1, "a pan is dug twice"); // (the log's column, its ground still bare)
        }
        for (long key : plan.floor().keySet()) {
            BlockPos over = new BlockPos(BlockPos.getX(key), plan.top(BlockPos.getZ(key) < z0 + 24 ? y : y + 1, key) + 1, BlockPos.getZ(key));
            helper.assertTrue(key == standing || bones.containsKey(key) || level.getBlockState(over).isAir(), "in the pan grows " + level.getBlockState(over));
        }
        helper.assertTrue(BoulderFeature.fits(level, new BoulderShape(BoulderShape.Kind.DOME, 0, false, 1, BoulderShape.Kind.DOME.sink), plan.middle().getX(), plan.middle().getZ(),
                (x, z) -> true, true) == null, "a boulder fits into the pan");

        // an impala goes down one side, past the bones and up the other
        BlockPos rib = new BlockPos(ribs.x(), plan.top(ribs.z() < z0 + 24 ? y : y + 1, BlockPos.asLong(ribs.x(), 0, ribs.z())) + 1, ribs.z());
        var impala = com.antcolonies.savanna.registry.SavannaEntities.IMPALA.get().create(level);
        BlockPos from = new BlockPos(x0 + 24, y + 1, z0 + 1), to = new BlockPos(x0 + 24, y + 2, z0 + 46);
        for (BlockPos goal : new BlockPos[] {plan.middle().below(plan.deep().contains(BlockPos.asLong(x0 + 24, 0, z0 + 24)) ? 1 : 0), to}) {
            impala.moveTo(from.getX() + 0.5, from.getY(), from.getZ() + 0.5);
            impala.setOnGround(true);
            var way = impala.getNavigation().createPath(goal, 1);
            helper.assertTrue(way != null && way.canReach(), "an impala finds no way from " + from.toShortString() + " to " + goal.toShortString());
            for (int i = 0; i < way.getNodeCount(); i++) {
                helper.assertTrue(!(level.getBlockState(way.getNodePos(i)).getBlock() instanceof CarcassBlock), "an impala's way goes through the bones");
            }
            from = goal;
        }
        helper.assertTrue(level.getBlockState(rib).getBlockPathType(level, rib, impala) == net.minecraft.world.level.pathfinder.PathType.FENCE, "the ribs are no fence to an animal");
        level.destroyBlock(rib.below(), false);
        helper.assertTrue(level.getBlockState(rib).isAir(), "the ribs hang in the air over dug clay");

        // loose bones: on the flats' bare ground, not on the gold grass, not in a pan, not on each other
        BlockPos free = null;
        for (BlockPos p : BlockPos.betweenClosed(x0, y, z0, x0 + 3, y, z0 + 3)) {
            free = GroundBlocks.onFlats(level.getBlockState(p)) && level.getBlockState(p.above()).isAir() ? p.immutable() : free;
        }
        helper.assertTrue(free != null && BonesFeature.put(level, free.getX(), free.getZ(), BonesFeature.Piece.LOOSE, Direction.NORTH)
                && level.getBlockState(free.above()).is(BoneBlocks.SAVANNA_BONES_SCATTER.get()), "no bones lie on bare hardpan at " + free);
        helper.assertTrue(!BonesFeature.put(level, free.getX(), free.getZ(), BonesFeature.Piece.SKULL, Direction.NORTH), "a skull on top of old bones");
        helper.assertTrue(!BonesFeature.put(level, plan.middle().getX(), plan.middle().getZ(), BonesFeature.Piece.SKULL, Direction.NORTH), "loose bones in a pan");
        level.setBlock(free.above(), Blocks.AIR.defaultBlockState(), 3);
        level.setBlock(free, straw(), 3);
        helper.assertTrue(!BonesFeature.put(level, free.getX(), free.getZ(), BonesFeature.Piece.SKULL, Direction.NORTH), "a skull on the gold grass");
        helper.assertTrue(bare > 150, "a pan of " + bare + " blocks");
        helper.succeed();
    }

    /**
     * The deadwood flats' still dust (the drylands' wind, part 1) on 3 by 3 chunks made one after the other, each with its ground,
     * its boulder and its dust, asking only of the land round it that is made: in two very different orders the same blocks come
     * out, every pile where the one rule puts it on the finished land, at the seams too: behind the boulders, a lying trunk
     * (laid where dust gathers round the dead wood, {@code worldgen/DeadForest#dusty}) and a step of the ground, on the flats' bare ground only, none windward, most of the ground open. The last grass keeps
     * off it, and stands the same in both orders: thick round the boulders, over the seams too, hardly any in the open. A pile is no ground: the ground finder looks through it, an ant and an impala walk through it as if it
     * were not there. It piles up in the hand's way to four layers, gives as many pieces, and goes when its ground is dug. (And the flats' hollow logs, put down by hand, join into whole ones.)
     */
    @GameTest(template = "arena", timeoutTicks = 200, skyAccess = true)
    public static void dustLiesBehindTheRocksWhicheverChunkIsFirst(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos a = helper.absolutePos(new BlockPos(0, GRASS, 0)), b = helper.absolutePos(new BlockPos(63, GRASS, 63));
        int x0 = (Math.min(a.getX(), b.getX()) + 15) & ~15, z0 = (Math.min(a.getZ(), b.getZ()) + 15) & ~15, y = a.getY();
        Drylands.Corners deep = Drylands.Corners.all(64), dry = Drylands.Corners.all(1);
        // a boulder in every second chunk, its dust over the chunk's western edge; each chunk's own
        int[][] rocks = {{0, 0, 4, 8}, {1, 1, 4, 5}, {2, 0, 5, 12}, {2, 2, 4, 12}, {0, 2, 12, 4}};
        int[][][] orders = {{{0, 0}, {1, 0}, {2, 0}, {0, 1}, {1, 1}, {2, 1}, {0, 2}, {1, 2}, {2, 2}}, {{2, 2}, {1, 1}, {0, 2}, {2, 0}, {0, 0}, {1, 2}, {2, 1}, {1, 0}, {0, 1}}};
        java.util.Map<BlockPos, BlockState> first = new java.util.HashMap<>();
        for (int[][] order : orders) {
            WarthogBurrowTests.deepField(helper, 0, 0, 63, 63, 4);
            for (int z = z0; z < z0 + 48; z++) { // the last 9 blocks east a block higher
                for (int x = x0 + 39; x < x0 + 48; x++) {
                    level.setBlock(new BlockPos(x, y, z), Blocks.DIRT.defaultBlockState(), 2);
                    level.setBlock(new BlockPos(x, y + 1, z), Blocks.GRASS_BLOCK.defaultBlockState(), 2);
                }
            }
            for (int z = z0 + 26; z < z0 + 33; z++) { // a trunk lying across two chunks (laid before any ground, as the dead trees are)
                level.setBlock(new BlockPos(x0 + 16, y + 1, z), com.antcolonies.savanna.registry.LeadwoodBlocks.LIMB.get().defaultBlockState(), 2);
            }
            for (int[] o : order) {
                int cx = x0 + 16 * o[0], cz = z0 + 16 * o[1];
                var view = NewLandView.of(level, cx - 16, cz - 16);
                DryGroundFeature.lay(view, cx, cz, level.getSeed(), dry, deep, true);
                for (int[] rock : rocks) {
                    if (rock[0] == o[0] && rock[1] == o[1]) {
                        BoulderShape shape = new BoulderShape(BoulderShape.Kind.DOME, 0, false, 1, BoulderShape.Kind.DOME.sink);
                        BlockPos at = BoulderFeature.fits(view, shape, cx + rock[2], cz + rock[3], (x, z) -> true, true);
                        helper.assertTrue(at != null, "no boulder fits into chunk " + o[0] + " " + o[1]);
                        BoulderFeature.lay(view, shape, at);
                    }
                }
                DustDriftFeature.lay(view, cx, cz);
                GrassFieldsFeature.lay(view, cx, cz, level.getSeed(), dry, deep, true);
            }
            for (BlockPos p : BlockPos.betweenClosed(x0, y, z0, x0 + 47, y + 2, z0 + 47)) {
                BlockState now = level.getBlockState(p), was = first.putIfAbsent(p.immutable(), now);
                helper.assertTrue(was == null || now == was,
                        "made in another order " + was + " is " + now + " at " + p.subtract(new BlockPos(x0, y, z0)).toShortString());
            }
        }
        DustDrifts.Land land = (x, h, z) -> {
            BlockState s = level.getBlockState(new BlockPos(x, h, z));
            return s.getBlock() instanceof BoulderBlock ? DustDrifts.Stops.ROCK : s.getBlock() instanceof com.antcolonies.savanna.block.CubeWoodBlock ? DustDrifts.Stops.WOOD
                    : s.is(BlockTags.DIRT) ? DustDrifts.Stops.GROUND : DustDrifts.Stops.NOTHING;
        };
        int dust = 0, bare = 0, overEdge = 0, byTrunk = 0, byStep = 0, tucked = 0, strewn = 0, inTheOpen = 0;
        BlockPos deepest = null;
        for (int x = x0; x < x0 + 44; x++) { // (the last columns lie behind land that was not made here)
            for (int z = z0 + 1; z < z0 + 47; z++) {
                int top = x < x0 + 39 ? y + 1 : y + 2;
                BlockPos p = new BlockPos(x, top, z);
                BlockState over = level.getBlockState(p);
                int layers = DustDriftBlock.layers(over), want = over.canBeReplaced() || over.isAir() ? DustDrifts.layers(level.getSeed(), x, top, z, land) : 0;
                String where = " at " + (x - x0) + ", " + (z - z0);
                helper.assertTrue(GroundBlocks.onFlats(level.getBlockState(p.below())) || layers == 0, "dust on " + level.getBlockState(p.below()) + where);
                helper.assertTrue(layers == want || !GroundBlocks.onFlats(level.getBlockState(p.below())), "the rule lays " + want + " layers, there are " + layers + " (" + over + ")" + where);
                bare += over.isAir() ? 1 : 0;
                if (GroundBlocks.onFlats(level.getBlockState(p.below())) && x >= x0 + 3 && x < x0 + 36 && z >= z0 + 3 && z < z0 + 45) { // (off the step)
                    boolean near = false;
                    for (BlockPos q : BlockPos.betweenClosed(p.offset(-2, 0, -2), p.offset(2, 0, 2))) {
                        DustDrifts.Stops stops = land.at(q.getX(), q.getY(), q.getZ());
                        near |= stops == DustDrifts.Stops.ROCK || stops == DustDrifts.Stops.WOOD;
                    }
                    boolean tuft = over.is(SavannaBlocks.DRY_GRASS.get());
                    tucked += tuft && near ? 1 : 0;
                    strewn += tuft && !near ? 1 : 0;
                    inTheOpen += near ? 0 : 1;
                }
                if (layers == 0) {
                    continue;
                }
                dust++;
                overEdge += (x & 15) >= 13 && (z - z0 < 16 && x < x0 + 32 || z - z0 >= 16) ? 1 : 0;
                byTrunk += x < x0 + 16 && x >= x0 + 13 && z >= z0 + 26 && z < z0 + 33 ? 1 : 0;
                byStep += x >= x0 + 36 ? 1 : 0;
                deepest = layers == 4 ? p : deepest;
            }
        }
        helper.assertTrue(dust >= 45 && bare > 1500 && overEdge >= 8 && (byTrunk >= 10 || com.antcolonies.savanna.worldgen.DeadForest.dusty(level.getSeed(), x0 + 15, z0 + 29) < 1) && byStep >= 5 && deepest != null, dust + " blocks with dust and " + bare + " open, "
                + overEdge + " of it over an edge from its rock, " + byTrunk + " behind the trunk, " + byStep + " behind the step, the deepest at " + deepest);
        helper.assertTrue(tucked >= 10 && strewn <= 0.012 * inTheOpen, tucked + " clipped tufts by the boulders and the trunk, " + strewn + " on " + inTheOpen + " blocks in the open");

        // no ground, and in nobody's way
        BlockState pile = level.getBlockState(deepest);
        helper.assertTrue(com.antcolonies.colony.GroundReader.surface(level, deepest.getX(), deepest.getZ()).equals(deepest.below()), "a dust pile is taken for ground");
        helper.assertTrue(new com.antcolonies.nav.LevelCellMap(level).isOpen(deepest), "an ant cannot walk through a dust pile");
        helper.assertTrue(pile.getCollisionShape(level, deepest).isEmpty() && pile.canBeReplaced(), "a dust pile is in the way");
        var impala = com.antcolonies.savanna.registry.SavannaEntities.IMPALA.get().create(level);
        BlockPos from = new BlockPos(x0 + 14, y + 1, z0 + 35), to = new BlockPos(x0 + 14, y + 1, z0 + 23);
        impala.moveTo(from.getX() + 0.5, from.getY(), from.getZ() + 0.5);
        impala.setOnGround(true);
        var way = impala.getNavigation().createPath(to, 0);
        helper.assertTrue(way != null && way.canReach() && way.getNodeCount() <= 14, "an impala's way along the trunk's dust has " + (way == null ? "none" : way.getNodeCount() + " steps"));

        theBlowingDustReadsIt(helper, x0, y, z0);

        // in the hand
        BlockPos spot = new BlockPos(x0 + 24, y + 1, z0 + 40);
        level.setBlock(spot, Blocks.AIR.defaultBlockState(), 3);
        level.setBlock(spot.below(), GroundBlocks.HARDPAN_FLAT.get().defaultBlockState(), 3);
        var stack = new net.minecraft.world.item.ItemStack(com.antcolonies.savanna.registry.SavannaItems.DUST_DRIFT.get(), 9);
        var player = helper.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL);
        for (int n = 1; n <= 6; n++) {
            var hit = new net.minecraft.world.phys.BlockHitResult(net.minecraft.world.phys.Vec3.atBottomCenterOf(spot), Direction.UP, n == 1 ? spot.below() : spot, false);
            stack.useOn(new net.minecraft.world.item.context.UseOnContext(level, player, net.minecraft.world.InteractionHand.MAIN_HAND, stack, hit));
            helper.assertTrue(DustDriftBlock.layers(level.getBlockState(spot)) == Math.min(4, n) || n > 4, n + " pieces laid down make " + level.getBlockState(spot));
        }
        helper.assertTrue(DustDriftBlock.layers(level.getBlockState(spot)) == 4, "a full pile is " + level.getBlockState(spot));
        int given = Block.getDrops(level.getBlockState(spot), level, spot, null).stream().mapToInt(net.minecraft.world.item.ItemStack::getCount).sum();
        helper.assertTrue(given == 4, "a full pile gives " + given + " pieces");
        level.destroyBlock(spot.below(), false);
        helper.assertTrue(level.getBlockState(spot).isAir(), "the dust hangs over dug ground: " + level.getBlockState(spot));
        // hollow logs put down one behind the other, the way the player looks: one whole log, then the next begins
        stack = new net.minecraft.world.item.ItemStack(com.antcolonies.savanna.registry.SavannaItems.SILVER_HOLLOW_LOG.get(), 9);
        BlockState log = null;
        for (int n = 0; n <= HollowLogBlock.LENGTH; n++) {
            BlockPos at = new BlockPos(x0 + 24, y + 9, z0 + 10).relative(player.getDirection(), n);
            stack.useOn(new net.minecraft.world.item.context.UseOnContext(level, player, net.minecraft.world.InteractionHand.MAIN_HAND, stack,
                    new net.minecraft.world.phys.BlockHitResult(net.minecraft.world.phys.Vec3.atBottomCenterOf(at), Direction.UP, at, false)));
            BlockState now = level.getBlockState(at);
            helper.assertTrue(now.is(com.antcolonies.savanna.registry.LeadwoodBlocks.HOLLOW_LOG.get()) && now.getValue(HollowLogBlock.SEGMENT) == n % HollowLogBlock.LENGTH
                    && now.getValue(HollowLogBlock.FACING) == player.getDirection() && (n == 0 || n == HollowLogBlock.LENGTH || now.getValue(HollowLogBlock.LOOK) == log.getValue(HollowLogBlock.LOOK)),
                    "block " + n + " of a log put down by hand is " + now);
            log = now;
        }
        helper.succeed();
    }

    /**
     * The deadwood flats' plants and pan finds (Neon's flora pack; the flats' plan, "The flats' plants and pan finds") laid over nine
     * chunks with a dried pan and a boulder, many dice over: samphire only along the pan's side (on its outermost clay or within two
     * blocks of it), mud plates and salt licks only on the pan's clay, a desert rose only by the pan or by dust, a starfish flower
     * only against something, hugging it and looking away from it, milkweed only on grit or cracked ground; no bone or print lost;
     * nothing where the land is not deep enough in. A young plant growing up by a wall hugs it; only the milkweed in flower feeds bees.
     */
    @GameTest(template = "arena", timeoutTicks = 200, skyAccess = true)
    public static void theFlatsPlantsGoWhereTheyBelong(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        WarthogBurrowTests.deepField(helper, 0, 0, 63, 63, 4);
        BlockPos a = helper.absolutePos(new BlockPos(0, GRASS, 0)), b = helper.absolutePos(new BlockPos(63, GRASS, 63));
        int x0 = (Math.min(a.getX(), b.getX()) + 15) & ~15, z0 = (Math.min(a.getZ(), b.getZ()) + 15) & ~15, y = a.getY();
        Drylands.Corners deep = Drylands.Corners.all(60);
        for (int c = 0; c < 9; c++) {
            DryGroundFeature.lay(level, x0 + 16 * (c % 3), z0 + 16 * (c / 3), 20261213, Drylands.Corners.all(1), deep, true);
        }
        DriedPan.Plan plan = null;
        for (int dice = 0; plan == null || plan.across() < 14; dice++) {
            plan = DriedPan.plan(net.minecraft.util.RandomSource.create(dice), x0 + 28, z0 + 28, (x, z) -> y + 1);
        }
        for (int c = 0; c < 9; c++) {
            DriedPan.lay(level, plan, x0 + 16 * (c % 3), z0 + 16 * (c / 3));
        }
        BoulderShape shape = new BoulderShape(BoulderShape.Kind.DOME, 0, false, 1, BoulderShape.Kind.DOME.sink);
        BlockPos rock = BoulderFeature.fits(level, shape, x0 + 6, z0 + 6, (x, z) -> true, true);
        helper.assertTrue(rock != null, "no boulder fits");
        BoulderFeature.lay(level, shape, rock);
        java.util.function.Predicate<BlockState> old = st -> st.getBlock() instanceof com.antcolonies.savanna.block.ground.PanTracksBlock
                || st.is(BoneBlocks.BUFFALO_SKULL.get()) || st.is(BoneBlocks.BUFFALO_RIBCAGE.get()) || st.is(BoneBlocks.SAVANNA_BONES_SCATTER.get());
        long before = BlockPos.betweenClosedStream(x0, y - 3, z0, x0 + 47, y + 3, z0 + 47).filter(p -> old.test(level.getBlockState(p))).count();
        for (int c = 0; c < 9; c++) {
            helper.assertTrue(com.antcolonies.savanna.worldgen.FlatsFloraFeature.lay(level, net.minecraft.util.RandomSource.create(c), x0 + 16 * (c % 3), z0 + 16 * (c / 3),
                    Drylands.Corners.all(6)).total() == 0, "plants 6 blocks in");
        }
        for (int dice = 0; dice < 40; dice++) {
            for (int c = 0; c < 9; c++) {
                com.antcolonies.savanna.worldgen.FlatsFloraFeature.lay(level, net.minecraft.util.RandomSource.create((dice * 9 + c + 1) * 0x9E3779B97F4A7C15L), x0 + 16 * (c % 3), z0 + 16 * (c / 3), deep); // (small seeds in a row roll the same first dice)
            }
        }
        helper.assertTrue(before == BlockPos.betweenClosedStream(x0, y - 3, z0, x0 + 47, y + 3, z0 + 47).filter(p -> old.test(level.getBlockState(p))).count(),
                "a print or a bone was lost");
        var samphire = com.antcolonies.savanna.registry.FlatsFloraBlocks.of(com.antcolonies.savanna.block.flats.FlatsPlant.ALKALI_SAMPHIRE).get();
        var starfish = com.antcolonies.savanna.registry.FlatsFloraBlocks.of(com.antcolonies.savanna.block.flats.FlatsPlant.CARRION_STARFISH).get();
        var milkweed = com.antcolonies.savanna.registry.FlatsFloraBlocks.of(com.antcolonies.savanna.block.flats.FlatsPlant.BALLOON_MILKWEED).get();
        int[] found = new int[6];
        for (BlockPos p : BlockPos.betweenClosed(x0, y - 3, z0, x0 + 47, y + 3, z0 + 47)) {
            BlockState state = level.getBlockState(p), under = level.getBlockState(p.below());
            String where = " at " + p.toShortString();
            int toFloor = 9, toGround = 9;
            for (BlockPos q : BlockPos.betweenClosed(p.offset(-2, -3, -2), p.offset(2, 1, 2))) {
                int off = Math.max(Math.abs(q.getX() - p.getX()), Math.abs(q.getZ() - p.getZ()));
                BlockState there = level.getBlockState(q);
                toFloor = GroundBlocks.driedPan(there) ? Math.min(toFloor, off) : toFloor;
                toGround = GroundBlocks.onFlats(there) ? Math.min(toGround, off) : toGround;
            }
            if (state.is(samphire)) {
                found[0]++;
                helper.assertTrue(GroundBlocks.driedPan(under) ? toGround <= 1 : GroundBlocks.onFlats(under) && toFloor <= 2, "samphire off the pan's side" + where);
            } else if (state.is(com.antcolonies.savanna.registry.FlatsFloraBlocks.MUD_CRUST_PLATES.get())) {
                found[1]++;
                helper.assertTrue(under.is(GroundBlocks.ALKALI_PAN_CLAY.get()), "mud plates off the clay" + where);
            } else if (state.is(com.antcolonies.savanna.registry.FlatsFloraBlocks.ALKALI_SALT_LICK.get())) {
                found[2]++;
                helper.assertTrue(under.is(GroundBlocks.ALKALI_PAN_CLAY.get()) && toGround > 2, "a salt lick not well inside a pan" + where);
            } else if (state.is(com.antcolonies.savanna.registry.FlatsFloraBlocks.DESERT_ROSE.get())) {
                found[3]++;
                boolean dust = false;
                for (Direction d : Direction.Plane.HORIZONTAL) {
                    dust |= level.getBlockState(p.relative(d)).getBlock() instanceof com.antcolonies.savanna.block.ground.DustDriftBlock;
                }
                helper.assertTrue(GroundBlocks.onFlats(under) && (toFloor <= 2 || dust), "a desert rose out in the open" + where);
            } else if (state.is(starfish)) {
                found[4]++;
                var kind = com.antcolonies.savanna.block.flats.FlatsPlant.CARRION_STARFISH;
                if (kind.grown(state.getValue(kind.stage()))) {
                    BlockPos back = p.relative(state.getValue(com.antcolonies.savanna.block.flats.FlatsPlantBlock.FACING).getOpposite());
                    helper.assertTrue(state.getValue(kind.form()) == kind.wallForm() && !level.getBlockState(back).getCollisionShape(level, back).isEmpty(),
                            "a starfish flower not against its wall" + where);
                }
            } else if (state.is(milkweed)) {
                found[5]++;
                helper.assertTrue(under.is(GroundBlocks.PEBBLE_GRIT.get()) || under.is(GroundBlocks.HARDPAN_CRACKED.get()), "milkweed on the wrong ground" + where);
            }
        }
        for (int i = 0; i < 6; i++) {
            // (a salt lick goes by its place alone, about one to 45 blocks of deep clay: a pan may have none)
            helper.assertTrue(found[i] > 0 || i == 2, "none laid of kind " + i + ": " + java.util.Arrays.toString(found));
        }
        // a plant's own life: a young one by a wall grows up hugging it; in the open it does not; its round comes back; the bees' food
        var weed = com.antcolonies.savanna.block.flats.FlatsPlant.BALLOON_MILKWEED;
        BlockPos open = null;
        for (BlockPos p : BlockPos.betweenClosed(x0 + 34, y + 1, z0 + 2, x0 + 45, y + 1, z0 + 12)) {
            if (open == null && level.getBlockState(p).isAir() && GroundBlocks.onFlats(level.getBlockState(p.below())) && level.getBlockState(p.east()).isAir()
                    && level.getBlockState(p.west()).isAir() && level.getBlockState(p.north()).isAir() && level.getBlockState(p.south()).isAir()) {
                open = p.immutable();
            }
        }
        helper.assertTrue(open != null, "no open spot for a plant");
        net.minecraft.util.RandomSource random = net.minecraft.util.RandomSource.create(7);
        BlockState grows = milkweed.sprout();
        helper.assertTrue(grows.canSurvive(level, open), "a sprout does not hold on the flats' ground");
        grows = milkweed.moveOn(level, open, grows, random);
        helper.assertTrue(grows.getValue(weed.stage()).equals("young") && milkweed.blooms(grows) == 0, "a sprout does not grow young");
        BlockState free = milkweed.moveOn(level, open, grows, random);
        helper.assertTrue(free.getValue(weed.stage()).equals("leafy") && free.getValue(weed.form()) < weed.wallForm(), "in the open it hugs a wall: " + free);
        level.setBlock(open.north(), Blocks.STONE.defaultBlockState(), 2);
        BlockState hugs = milkweed.moveOn(level, open, grows, random);
        helper.assertTrue(hugs.getValue(weed.form()) == weed.wallForm() && hugs.getValue(com.antcolonies.savanna.block.flats.FlatsPlantBlock.FACING) == Direction.SOUTH,
                "by a wall it does not hug it, looking away: " + hugs);
        int flowering = 0;
        for (int i = 0; i < 4; i++) {
            hugs = milkweed.moveOn(level, open, hugs, random);
            flowering += milkweed.blooms(hugs) > 0 ? 1 : 0;
            helper.assertTrue(hugs.getValue(weed.form()) == weed.wallForm(), "it lost its shape in its round");
        }
        helper.assertTrue(flowering == 1 && hugs.getValue(weed.stage()).equals("leafy"), "its round does not come back to leafy with one stage in flower: " + hugs);
        helper.assertTrue(starfish.blooms(starfish.grownAt(level, open, "flowering", random)) == 0, "bees go to the carrion flower");
        level.setBlock(open.below(), Blocks.STONE.defaultBlockState(), 2);
        helper.assertTrue(!hugs.canSurvive(level, open), "it holds on stone");
        helper.succeed();
    }

    /**
     * What one chunk of the deadwood flats is given of old bones and old wood (their plan, "Fuller flats"), over many dice on the
     * same land, half of it with a boulder in it: something more often by the boulder than in the open, there within 2 blocks of it
     * and oftener a whole buffalo; its bones always one skeleton at one height, on the flats' bare ground, in the chunk;
     * a stump never right by the boulder; a hollow log whole, its five blocks in a row; nothing where the land is not deep enough in.
     */
    @GameTest(template = "arena", timeoutTicks = 200, skyAccess = true)
    public static void bonesLieByTheLastShade(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        WarthogBurrowTests.deepField(helper, 0, 0, 63, 63, 4);
        BlockPos a = helper.absolutePos(new BlockPos(0, GRASS, 0)), b = helper.absolutePos(new BlockPos(63, GRASS, 63));
        int x0 = (Math.min(a.getX(), b.getX()) + 15) & ~15, z0 = (Math.min(a.getZ(), b.getZ()) + 15) & ~15, y = a.getY();
        Drylands.Corners deep = Drylands.Corners.all(60);
        for (int cx = 0; cx < 2; cx++) {
            DryGroundFeature.lay(level, x0 + 16 * cx, z0, 20261213, Drylands.Corners.all(1), deep, true);
        }
        BoulderShape shape = new BoulderShape(BoulderShape.Kind.DOME, 0, false, 1, BoulderShape.Kind.DOME.sink);
        BlockPos rock = BoulderFeature.fits(level, shape, x0 + 8, z0 + 8, (x, z) -> true, true);
        helper.assertTrue(rock != null, "no boulder fits");
        BoulderFeature.lay(level, shape, rock);
        java.util.Map<BlockPos, BlockState> before = new java.util.HashMap<>();
        BlockPos.betweenClosed(x0 - 1, y - 1, z0 - 1, x0 + 32, y + 4, z0 + 16).forEach(p -> before.put(p.immutable(), level.getBlockState(p)));
        int[][] finds = new int[2][BonesFeature.Find.values().length];
        int[] some = new int[2];
        int stumps = 0, curls = 0, logs = 0, rolls = 1500;
        for (int dice = 0; dice < rolls; dice++) {
            for (int open = 0; open < 2; open++) {
                int cx = x0 + 16 * open;
                var random = net.minecraft.util.RandomSource.create(dice * 31L + open);
                BonesFeature.Find find = BonesFeature.lay(level, random, cx, z0, deep);
                java.util.Map<BlockPos, BlockState> bones = changed(level, before);
                String where = " with the dice " + dice + (open == 1 ? " in the open" : " by the boulder") + ": " + find + " " + bones;
                helper.assertTrue(bones.size() == (find == null ? 0 : find == BonesFeature.Find.CARCASS ? 3 : find == BonesFeature.Find.BURIED ? 2 : 1), "not the bones it says" + where);
                if (find != null) {
                    some[open]++;
                    finds[open][find.ordinal()]++;
                    boolean near = false;
                    for (BlockPos p : bones.keySet()) {
                        helper.assertTrue(p.getY() == y + 1 && GroundBlocks.onFlats(before.get(p.below())) && p.getX() >> 4 == cx >> 4 && p.getZ() >> 4 == z0 >> 4, "a bone off the bare ground" + where);
                        near |= BlockPos.betweenClosedStream(p.offset(-2, 0, -2), p.offset(2, 0, 2)).anyMatch(q -> before.getOrDefault(q, Blocks.AIR.defaultBlockState()).getBlock() instanceof BoulderBlock);
                    }
                    helper.assertTrue(near || open == 1, "not by the boulder" + where);
                    if (find == BonesFeature.Find.CARCASS) {
                        long ribs = bones.values().stream().filter(s -> s.is(BoneBlocks.BUFFALO_RIBCAGE.get())).count();
                        helper.assertTrue(ribs == 2 && bones.values().stream().filter(s -> s.is(BoneBlocks.BUFFALO_SKULL.get())).count() == 1, "not a whole buffalo" + where);
                    }
                }
                bones.keySet().forEach(p -> level.setBlock(p, before.get(p), 2));
                if (OldWoodFeature.lay(level, random, cx, z0, deep) > 0) {
                    java.util.Map<BlockPos, BlockState> old = changed(level, before);
                    logs += wholeLog(helper, old, cx, z0, y + 1);
                    for (var wood : old.entrySet()) {
                        boolean stump = wood.getValue().is(com.antcolonies.savanna.registry.LeadwoodBlocks.DEAD_STUMP.get()), log = wood.getValue().is(com.antcolonies.savanna.registry.LeadwoodBlocks.HOLLOW_LOG.get());
                        stumps += stump ? 1 : 0;
                        curls += stump || log ? 0 : 1;
                        BlockPos p = wood.getKey();
                        helper.assertTrue(GroundBlocks.onFlats(before.get(p.below())) && (stump || log || wood.getValue().is(com.antcolonies.savanna.registry.LeadwoodBlocks.BARK_CURLS.get())),
                                "old wood " + wood.getValue() + " on " + before.get(p.below()));
                        int off = stump ? 3 : 1;
                        helper.assertTrue(!stump && !log || BlockPos.betweenClosedStream(p.offset(-off, 0, -off), p.offset(off, 0, off)).noneMatch(q -> before.getOrDefault(q, Blocks.AIR.defaultBlockState()).getBlock() instanceof BoulderBlock),
                                wood.getValue() + " right by the boulder at " + p.subtract(rock).toShortString());
                        level.setBlock(p, before.get(p), 2);
                    }
                }
                helper.assertTrue(BonesFeature.lay(level, net.minecraft.util.RandomSource.create(dice), cx, z0, Drylands.Corners.all(20)) == null, "bones 20 blocks in");
            }
        }
        String report = some[0] + " finds by a boulder " + java.util.Arrays.toString(finds[0]) + ", " + some[1] + " in the open " + java.util.Arrays.toString(finds[1]) + " (whole, buried, skull, loose); "
                + stumps + " stumps, " + curls + " bark curls, " + logs + " hollow logs, of " + rolls + " chunks each";
        SavannaMod.LOGGER.info("[dry ground] {}", report);
        helper.assertTrue(some[0] > rolls * 0.055 && some[0] < rolls * 0.11 && some[1] > rolls * 0.035 && some[1] < rolls * 0.08, "too many bones or too few: " + report);
        helper.assertTrue(finds[0][0] > 0.08 * some[0] && finds[0][0] + finds[0][1] + finds[0][2] > 0.45 * some[0] && finds[1][3] > 0.4 * some[1], "not the kinds asked for: " + report);
        helper.assertTrue(stumps > 0.07 * rolls && curls > 0.2 * rolls && logs > 0.4 * rolls && logs < 0.55 * rolls, "too little old wood: " + report);
        helper.succeed();
    }

    /** How many hollow logs are among the old wood (one at most): five blocks in a row on one height, in order the way they face, in the chunk. */
    private static int wholeLog(GameTestHelper helper, java.util.Map<BlockPos, BlockState> old, int x0, int z0, int y) {
        java.util.Map<Integer, BlockPos> parts = new java.util.TreeMap<>();
        BlockState first = null;
        for (var e : old.entrySet()) {
            if (e.getValue().is(com.antcolonies.savanna.registry.LeadwoodBlocks.HOLLOW_LOG.get())) {
                helper.assertTrue(parts.put(e.getValue().getValue(HollowLogBlock.SEGMENT), e.getKey()) == null, "two of one part of a log: " + old);
                first = e.getValue().getValue(HollowLogBlock.SEGMENT) == 0 ? e.getValue() : first;
            }
        }
        if (parts.isEmpty()) {
            return 0;
        }
        helper.assertTrue(parts.size() == HollowLogBlock.LENGTH && first != null, "a log of " + parts.size() + " blocks");
        for (var e : parts.entrySet()) {
            BlockPos at = parts.get(0).relative(first.getValue(HollowLogBlock.FACING), e.getKey());
            helper.assertTrue(e.getValue().equals(at) && at.getY() == y && old.get(at).equals(first.setValue(HollowLogBlock.SEGMENT, e.getKey())) && at.getX() >> 4 == x0 >> 4 && at.getZ() >> 4 == z0 >> 4,
                    "a log lies in pieces: " + parts);
        }
        return 1;
    }

    private static java.util.Map<BlockPos, BlockState> changed(ServerLevel level, java.util.Map<BlockPos, BlockState> before) {
        java.util.Map<BlockPos, BlockState> out = new java.util.HashMap<>();
        before.forEach((p, was) -> {
            BlockState now = level.getBlockState(p);
            if (now != was) {
                out.put(p, now);
            }
        });
        return out;
    }

    /**
     * The ground as the dust in the air finds it ({@code client/dust/LevelDustGround}, which every player's game asks), over that same land: bare
     * ground with its piles counted, through grass and boughs; the rocks' tops, the lying trunk's; no dust under a roof, up a standing trunk or on turf.
     */
    private static void theBlowingDustReadsIt(GameTestHelper helper, int x0, int y, int z0) {
        ServerLevel level = helper.getLevel();
        BlockPos open = null;
        for (int z = z0 + 2; z < z0 + 46 && open == null; z++) {
            for (int x = x0 + 2; x < x0 + 34 && open == null; x++) {
                boolean all = true;
                for (int k = 0; k < 4; k++) {
                    all &= GroundBlocks.onFlats(level.getBlockState(new BlockPos(x + k, y, z))) && level.getBlockState(new BlockPos(x + k, y + 1, z)).isAir();
                }
                open = all ? new BlockPos(x, y + 1, z) : null;
            }
        }
        helper.assertTrue(open != null, "no four open blocks side by side");
        var limb = com.antcolonies.savanna.registry.LeadwoodBlocks.LIMB.get().defaultBlockState();
        level.setBlock(open.above(4), limb, 2); // a bough over the first, a roof over the second, a standing trunk on the third, a dried pan's clay in the fourth
        level.setBlock(open.offset(1, 4, 0), Blocks.OAK_PLANKS.defaultBlockState(), 2);
        for (int k = 0; k < 4; k++) {
            level.setBlock(open.offset(2, k, 0), limb, 2);
        }
        level.setBlock(open.offset(3, -1, 0), GroundBlocks.ALKALI_PAN_TRACKS_HOOF.get().defaultBlockState(), 2);

        var ground = new com.antcolonies.savanna.client.dust.LevelDustGround();
        ground.begin(level, 1);
        int rocks = 0, wood = 0, dusty = 0, piles = 0;
        for (int x = x0; x < x0 + 48; x++) {
            for (int z = z0; z < z0 + 48; z++) {
                var c = ground.at(x, z);
                String where = " at " + (x - x0) + ", " + (z - z0) + " (top " + (c.top - y) + ", dusty " + c.dusty + ", " + c.stands + ")";
                int special = z == open.getZ() ? x - open.getX() : -1;
                if (special == 1 || special == 2) {
                    helper.assertTrue(!c.dusty && c.top > y + 4 && c.stands == com.antcolonies.savanna.client.dust.DustGround.Stands.NOTHING, (special == 1 ? "dust under a roof" : "a standing trunk") + where);
                    continue;
                }
                int top = y + 5;
                while (top > y - 2 && !(level.getBlockState(new BlockPos(x, top, z)).getBlock() instanceof BoulderBlock)) {
                    top--;
                }
                if (top > y - 2) {
                    rocks++;
                    helper.assertTrue(c.stands == com.antcolonies.savanna.client.dust.DustGround.Stands.ROCK && !c.dusty && c.top > top && c.top <= top + 1, "a rock" + where);
                    continue;
                }
                if (x == x0 + 16 && z >= z0 + 26 && z < z0 + 33) {
                    wood++;
                    helper.assertTrue(c.stands == com.antcolonies.savanna.client.dust.DustGround.Stands.WOOD && !c.dusty && Math.abs(c.top - (y + 1 + 10 / 16.0)) < 0.01, "the trunk" + where);
                    continue;
                }
                top = level.getBlockState(new BlockPos(x, y + 1, z)).blocksMotion() ? y + 1 : y;
                BlockState under = level.getBlockState(new BlockPos(x, top, z));
                boolean bare = GroundBlocks.onFlats(under) || under.getBlock() instanceof PanTracksBlock;
                int pile = DustDriftBlock.layers(level.getBlockState(new BlockPos(x, top + 1, z)));
                helper.assertTrue(c.dusty == bare && (!bare || c.pile == pile && Math.abs(c.top - (top + 1 + pile / 8.0)) < 0.01), under + " with " + pile + " layers of dust" + where);
                dusty += bare ? 1 : 0;
                piles += pile > 0 ? 1 : 0;
            }
        }
        helper.assertTrue(rocks >= 60 && wood == 7 && dusty > 1200 && piles >= 45, rocks + " columns of rock, " + wood + " of the trunk, " + dusty + " bare, " + piles + " with a pile");
        helper.assertTrue((ground.at(open.getX(), open.getZ()).light >> 20) == 15, "the light over open ground is " + ground.at(open.getX(), open.getZ()).light);
        for (int k = 0; k < 4; k++) {
            level.setBlock(open.offset(2, k, 0), Blocks.AIR.defaultBlockState(), 2);
            level.setBlock(open.offset(k, 4, 0), Blocks.AIR.defaultBlockState(), 2);
        }
    }

    /**
     * Whatever new land lays with grass on top asks which turf grows there only of land that is made (BUGS 656: a pan whose
     * grazed grass ran to the last blocks it may touch stopped the game while a new world was made): on every column of
     * the 3 by 3 chunks a feature may touch, and for whole pans, wet and dried, laid up to their edges on sloping ground.
     */
    @GameTest(template = "arena", timeoutTicks = 200, skyAccess = true)
    public static void turfIsAskedOnlyOfLandThatIsMade(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos a = helper.absolutePos(new BlockPos(0, GRASS, 0)), b = helper.absolutePos(new BlockPos(63, GRASS, 63));
        int x0 = (Math.min(a.getX(), b.getX()) + 15) & ~15, z0 = (Math.min(a.getZ(), b.getZ()) + 15) & ~15, y = a.getY(), laid = 0;
        var view = NewLandView.of(level, x0, z0);
        for (int x = x0; x < x0 + 48; x++) {
            for (int z = z0; z < z0 + 48; z++) {
                Turf.of(view, new BlockPos(x, y, z));
            }
        }
        int[] bounds = {x0, z0, x0 + 47, z0 + 47};
        for (int dice = 0; dice < 6; dice++) {
            WarthogBurrowTests.deepField(helper, 0, 0, 63, 63, 4);
            for (BlockPos p : BlockPos.betweenClosed(x0, y + 1, z0, x0 + 47, y + 3, z0 + 47)) { // up 3 blocks to one side
                int top = y + (p.getX() - x0) / 13;
                level.setBlock(p, p.getY() < top ? Blocks.DIRT.defaultBlockState() : p.getY() == top ? Blocks.GRASS_BLOCK.defaultBlockState() : Blocks.AIR.defaultBlockState(), 2);
            }
            var random = net.minecraft.util.RandomSource.create(dice);
            int mx = x0 + 20 + random.nextInt(9), mz = z0 + 20 + random.nextInt(9);
            if (dice < 4) {
                laid += com.antcolonies.savanna.worldgen.PanFeature.lay(view, random, mx, mz, bounds, y - 6, y + 8, 32, com.antcolonies.savanna.block.SavannaMudBlock.Tone.GOLDEN,
                        com.antcolonies.savanna.worldgen.OxbowFeature.Keepout.NONE) == null ? 0 : 1;
                continue;
            }
            DriedPan.Plan plan = DriedPan.plan(random, mx, mz, (x, z) -> y + 1 + (x - x0) / 13);
            for (int c = 0; plan != null && c < 9; c++) {
                laid += DriedPan.lay(view, plan, x0 + 16 * (c % 3), z0 + 16 * (c / 3)) > 0 && c == 4 ? 1 : 0;
            }
        }
        helper.assertTrue(laid >= 4, "only " + laid + " of 6 pans fitted");
        helper.succeed();
    }
}
