package com.antcolonies.savanna.gametest;

import java.util.ArrayList;
import java.util.List;

import com.antcolonies.gametest.TestClock;
import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.block.MopaneLeavesBlock;
import com.antcolonies.savanna.block.MopaneLeavesBlock.Coat;
import com.antcolonies.savanna.block.TreeLeavesBlock;
import com.antcolonies.savanna.block.plant.WoodlandPlant;
import com.antcolonies.savanna.client.dust.LevelCanopy;
import com.antcolonies.savanna.registry.GroundBlocks;
import com.antcolonies.savanna.registry.MopaneBlocks;
import com.antcolonies.savanna.registry.SavannaSounds;
import com.antcolonies.savanna.registry.WoodlandPlantBlocks;
import com.antcolonies.savanna.weather.DrylandsWeather;
import com.antcolonies.savanna.weather.TumbleweedEntity;
import com.antcolonies.savanna.weather.TumbleweedEntity.Colour;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The red thornveld's air and sounds ({@code docs/plans/red-thornveld.md}, step 5): what they ask of real blocks, and the copper tumbleweeds the thorns catch. How thick the
 * leaves, the specks and the steam are is counted offline ({@code GroveAirTest}).
 */
@GameTestHolder(SavannaMod.MODID)
@PrefixGameTestTemplate(false)
public class ThornveldAirTests {
    private static final int GROUND = WarthogBurrowTests.GRASS, FEET = WarthogBurrowTests.FEET;

    private static void lay(GameTestHelper helper, int x0, int z0, int x1, int z1, Block ground) {
        for (int x = x0; x <= x1; x++) {
            for (int z = z0; z <= z1; z++) {
                helper.getLevel().setBlock(helper.absolutePos(new BlockPos(x, GROUND, z)), ground.defaultBlockState(), 2);
            }
        }
    }

    private static void bush(GameTestHelper helper, WoodlandPlant plant, int x, int z) {
        BlockPos root = helper.absolutePos(new BlockPos(x, FEET, z));
        WoodlandPlantBlocks.of(plant).grown().get().plant(helper.getLevel(), root, WoodlandPlantTests.at(plant, 1, Direction.NORTH, "leafy"), Block.UPDATE_CLIENTS);
    }

    /**
     * Rain falls in the red thornveld and in every other savanna land, though the dry ones' own files say none does ({@code worldgen/RainModifier} adds it): without it no steam would ever
     * rise off the red clay, nor a truffle swell.
     */
    @GameTest(template = "arena", timeoutTicks = 60)
    public static void rainFallsInTheRedThornveld(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        var biomes = level.registryAccess().registryOrThrow(Registries.BIOME);
        BlockPos at = new BlockPos(0, 70, 0);
        for (String land : new String[] {"antcolonies:red_thornveld", "antcolonies:dry_savanna", "antcolonies:deadwood_flats", "antcolonies:rocky_steppe", "antcolonies:open_woodland", "minecraft:savanna"}) {
            Biome biome = biomes.get(ResourceLocation.parse(land));
            helper.assertTrue(biome != null && biome.getPrecipitationAt(at) == Biome.Precipitation.RAIN, "no rain falls in " + land);
        }
        helper.succeed();
    }

    /**
     * The land as the leaves, the steam and the singers ask for it: under a crown its colour and the room to the ground; a burnt crown, a trunk and a roof are none; the red clay open to
     * the sky is clay, under a crown or a roof it is not, and gold turf never; a black thorn is one over its whole crown. And what a look costs.
     */
    @GameTest(template = "arena", timeoutTicks = 100, skyAccess = true)
    public static void theAirReadsTheGroveFromItsBlocks(GameTestHelper helper) {
        TestClock.still(helper, 12);
        ServerLevel level = helper.getLevel();
        WarthogBurrowTests.deepField(helper, 0, 0, 40, 40, 3);
        lay(helper, 0, 0, 40, 20, GroundBlocks.RED_EARTH.get());
        BlockState leaves = MopaneBlocks.LEAVES.get().defaultBlockState();
        for (int x = 4; x <= 8; x++) {
            for (int z = 4; z <= 8; z++) {
                for (int y = 4; y <= 6; y++) {
                    helper.setBlock(new BlockPos(x, FEET + y, z), leaves.setValue(MopaneLeavesBlock.COAT, Coat.OCHRE));
                    helper.setBlock(new BlockPos(x + 10, FEET + y, z), leaves.setValue(MopaneLeavesBlock.COAT, Coat.COPPER).setValue(TreeLeavesBlock.SCORCHED, true));
                }
                helper.setBlock(new BlockPos(x, FEET, z), MopaneBlocks.LEAF_LITTER.get());
                helper.setBlock(new BlockPos(x + 20, FEET + 4, z), Blocks.STONE);
            }
        }
        for (int y = 0; y < 5; y++) {
            helper.setBlock(new BlockPos(6, FEET + y, 6), MopaneBlocks.LOG.get());
        }
        bush(helper, WoodlandPlant.BLACK_THORN, 34, 12);
        bush(helper, WoodlandPlant.SICKLE_BUSH, 24, 14);
        helper.runAfterDelay(20, () -> { // (the light has come down by then)
            LevelCanopy land = new LevelCanopy();
            land.begin(level);
            LevelCanopy.Read under = read(helper, land, 5, 5), trunk = read(helper, land, 6, 6), burnt = read(helper, land, 15, 5), roof = read(helper, land, 25, 5), open = read(helper, land, 10, 12),
                    turf = read(helper, land, 10, 30), thorn = read(helper, land, 33, 13), sickle = read(helper, land, 24, 14);
            helper.assertTrue(under.crown() == Coat.OCHRE && Math.abs(under.room() - 4) < 1.0E-6 && !under.clay(), "under a crown: " + under);
            helper.assertTrue(trunk.crown() == null && burnt.crown() == null && roof.crown() == null && open.crown() == null, "crowns at " + trunk + " " + burnt + " " + roof + " " + open);
            helper.assertTrue(!burnt.clay() && !roof.clay() && !turf.clay() && !trunk.clay(), "clay at " + burnt + " " + roof + " " + turf + " " + trunk);
            boolean rains = level.getBiome(helper.absolutePos(new BlockPos(10, FEET, 12))).value().getPrecipitationAt(helper.absolutePos(new BlockPos(10, FEET, 12))) == Biome.Precipitation.RAIN;
            helper.assertTrue(open.clay() == rains, "open red earth: " + open + ", rain falls there: " + rains);
            helper.assertTrue(thorn.thorn() && !sickle.thorn() && !open.thorn(), "black thorn at " + thorn + " " + sickle + " " + open);

            BlockPos corner = helper.absolutePos(BlockPos.ZERO);
            long start = System.nanoTime();
            int looks = 0, crowns = 0;
            for (int round = 0; round < 40; round++) {
                for (int x = 0; x <= 40; x++) {
                    for (int z = 0; z <= 40; z++) {
                        crowns += land.read(corner.getX() + x, corner.getZ() + z).crown() != null ? 1 : 0;
                        looks++;
                    }
                }
            }
            double each = (System.nanoTime() - start) / 1.0E3 / looks;
            SavannaMod.LOGGER.info("[thornveld air] a look at a block column takes {} microseconds: about {} ms a tick for the 19 of one ({} crowns seen)", String.format("%.3f", each), String.format("%.4f", each * 19 / 1000), crowns);
            helper.assertTrue(each < 50, "a look takes " + each + " microseconds");
            helper.succeed();
        });
    }

    private static LevelCanopy.Read read(GameTestHelper helper, LevelCanopy land, int x, int z) {
        BlockPos at = helper.absolutePos(new BlockPos(x, FEET, z));
        return land.read(at.getX(), at.getZ());
    }

    /** Leaves crunch underfoot: the litter and the twigs, not the earth under them, are what a walker is heard on, and they sound of dry leaves. */
    @GameTest(template = "arena", timeoutTicks = 60)
    public static void leavesCrunchUnderfoot(GameTestHelper helper) {
        for (BlockState on : new BlockState[] {MopaneBlocks.LEAF_LITTER.get().defaultBlockState(), MopaneBlocks.TWIGS.get().defaultBlockState()}) {
            helper.assertTrue(on.is(BlockTags.INSIDE_STEP_SOUND_BLOCKS), on + " is walked over unheard");
            helper.assertTrue(on.getSoundType(helper.getLevel(), helper.absolutePos(BlockPos.ZERO), null).getStepSound() == SavannaSounds.LITTER_STEP.get(), on + " does not crunch");
        }
        helper.assertTrue(Blocks.PINK_PETALS.defaultBlockState().is(BlockTags.INSIDE_STEP_SOUND_BLOCKS), "Minecraft's own list is gone");
        helper.succeed();
    }

    /**
     * A tumbleweed blown into a black thorn or a sickle bush, whatever its colour, hangs in its crown and stays there through a lull however long; a strong gust lifts it over and on. One in
     * a woodland bush's way rolls on through, as before; one whose bush is gone rolls on at once.
     */
    @GameTest(template = "arena", timeoutTicks = 2400, skyAccess = true)
    public static void thornsCatchTumbleweedsTillAStrongGust(GameTestHelper helper) {
        TestClock.still(helper, 12);
        ServerLevel level = helper.getLevel();
        TumbleweedTests.pan(helper, 0, 0, 60, 50);
        bush(helper, WoodlandPlant.BLACK_THORN, 16, 6);
        bush(helper, WoodlandPlant.SICKLE_BUSH, 16, 18);
        bush(helper, WoodlandPlant.WOODLAND_BUSH, 16, 30);
        bush(helper, WoodlandPlant.BLACK_THORN, 16, 42);
        TumbleweedEntity copper = TumbleweedTests.weed(helper, 8.5, 6.5, Colour.COPPER, 0.5), gold = TumbleweedTests.weed(helper, 8.5, 18.5, Colour.GOLD, 0.5),
                free = TumbleweedTests.weed(helper, 8.5, 30.5, Colour.GOLD, 0.5), loose = TumbleweedTests.weed(helper, 8.5, 42.5, Colour.COPPER, 0.5);
        helper.assertTrue(copper.colour() == Colour.COPPER && gold.colour() == Colour.GOLD, "their colours");
        double x0 = helper.absoluteVec(Vec3.ZERO).x;
        long[] caught = new long[1];
        helper.onEachTick(() -> {
            long t = helper.getTick();
            if (caught[0] == 0) {
                if (copper.state() == TumbleweedEntity.HELD && gold.state() == TumbleweedEntity.HELD && loose.state() == TumbleweedEntity.HELD) {
                    caught[0] = t;
                    for (TumbleweedEntity weed : new TumbleweedEntity[] {copper, gold, loose}) {
                        double in = weed.getX() - x0;
                        helper.assertTrue(in > 14.9 && in < 15.6, "caught at x " + in + ", its bush from 15 on");
                    }
                    BlockPos root = helper.absolutePos(new BlockPos(16, FEET, 42));
                    level.setBlock(root, Blocks.AIR.defaultBlockState(), 3);
                }
                helper.assertTrue(t < 400 || caught[0] > 0, "not caught: " + copper.state() + " " + gold.state() + " " + loose.state() + " at x " + (copper.getX() - x0) + " " + (gold.getX() - x0));
                return;
            }
            long since = t - caught[0];
            if (since < 900) {
                helper.assertTrue(copper.state() == TumbleweedEntity.HELD && gold.state() == TumbleweedEntity.HELD, "out of the thorns in a lull after " + since + " ticks");
                if (since == 300) {
                    helper.assertTrue(loose.getX() - x0 > 17, "the one whose bush is gone still hangs there at x " + (loose.getX() - x0));
                    helper.assertTrue(free.getX() - x0 > 19, "a woodland bush held one at x " + (free.getX() - x0));
                }
            } else if (since == 900) {
                copper.blow(1, 0, 0.95);
                gold.blow(1, 0, 0.95);
            } else if (copper.getX() - x0 > 20 && gold.getX() - x0 > 20) {
                SavannaMod.LOGGER.info("[thornveld air] tumbleweeds caught at tick {}, through the bush {} ticks after the gust came", caught[0], since - 900);
                helper.succeed();
            } else {
                helper.assertTrue(since < 1200, "the gust did not lift them: x " + (copper.getX() - x0) + " " + (gold.getX() - x0));
            }
        });
    }

    /** The thornveld's dusty ground is kept stocked with copper ones only, farther apart than the flats' are; its red clay, which the gold plain has too, with none. */
    @GameTest(template = "arena", timeoutTicks = 100, skyAccess = true)
    public static void copperOnesComeUpOnTheThornveldsDustyGround(GameTestHelper helper) {
        TestClock.still(helper, 12);
        ServerLevel level = helper.getLevel();
        WarthogBurrowTests.deepField(helper, 0, 0, 60, 60, 3);
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        Vec3 middle = helper.absoluteVec(new Vec3(30.5, FEET, 30.5));
        List<TumbleweedEntity> sent = new ArrayList<>();
        lay(helper, 0, 0, 60, 60, GroundBlocks.RED_EARTH.get());
        round(level, player, middle, sent);
        helper.assertTrue(sent.isEmpty(), "one came up on plain red earth");
        lay(helper, 0, 0, 60, 60, GroundBlocks.RED_EARTH_PEBBLE.get());
        round(level, player, middle, sent);
        helper.assertTrue(sent.size() >= 2 && sent.size() <= 6, sent.size() + " copper ones came up");
        for (TumbleweedEntity one : sent) {
            helper.assertTrue(one.colour() == Colour.COPPER, "a " + one.colour() + " one came up in the thornveld");
            helper.assertTrue(sent.stream().allMatch(w -> w == one || w.position().subtract(one.position()).horizontalDistance() > DrylandsWeather.COPPER_APART - 1.5), "two came up close together");
        }
        SavannaMod.LOGGER.info("[thornveld air] {} copper tumbleweeds round a player on 60 by 60 blocks of dusty ground", sent.size());
        sent.forEach(TumbleweedEntity::discard);
        level.getServer().getPlayerList().remove(player);
        helper.succeed();
    }

    /** A while on, the player looking each way by turns. */
    private static void round(ServerLevel level, ServerPlayer player, Vec3 middle, List<TumbleweedEntity> sent) {
        for (int s = 0; s < 40; s++) {
            player.moveTo(middle.x, middle.y, middle.z, s % 4 * 90, 0);
            DrylandsWeather.stock(level, player, List.of(player), sent, 30);
        }
    }
}
