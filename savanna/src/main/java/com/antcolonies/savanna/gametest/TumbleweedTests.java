package com.antcolonies.savanna.gametest;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.antcolonies.gametest.TestClock;
import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.registry.GroundBlocks;
import com.antcolonies.savanna.registry.SavannaEntities;
import com.antcolonies.savanna.tree.leadwood.LeadwoodShape;
import com.antcolonies.savanna.weather.DrylandsWeather;
import com.antcolonies.savanna.weather.TumbleweedEntity;
import com.antcolonies.savanna.worldgen.BoulderFeature;
import com.antcolonies.savanna.worldgen.BoulderShape;
import com.antcolonies.savanna.worldgen.DeadForestFeature;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** The tumbleweeds of the drylands' wind ({@code docs/plans/drylands-wind.md}, part 3). */
@GameTestHolder(SavannaMod.MODID)
@PrefixGameTestTemplate(false)
public class TumbleweedTests {
    private static final int GROUND = WarthogBurrowTests.GRASS, FEET = WarthogBurrowTests.FEET;

    /** The flats' bare ground from x0, z0 to x1, z1 (relative). */
    static void pan(GameTestHelper helper, int x0, int z0, int x1, int z1) {
        WarthogBurrowTests.deepField(helper, x0, z0, x1, z1, 3);
        for (int x = x0; x <= x1; x++) {
            for (int z = z0; z <= z1; z++) {
                helper.getLevel().setBlock(helper.absolutePos(new BlockPos(x, GROUND, z)), GroundBlocks.HARDPAN_FLAT.get().defaultBlockState(), 2);
            }
        }
    }

    static TumbleweedEntity weed(GameTestHelper helper, double x, double z, boolean silver, double gust) {
        return weed(helper, x, z, silver ? TumbleweedEntity.Colour.SILVER : TumbleweedEntity.Colour.GOLD, gust);
    }

    static TumbleweedEntity weed(GameTestHelper helper, double x, double z, TumbleweedEntity.Colour colour, double gust) {
        TumbleweedEntity weed = SavannaEntities.TUMBLEWEED.get().create(helper.getLevel());
        Vec3 at = helper.absoluteVec(new Vec3(x, FEET, z));
        weed.moveTo(at.x, at.y, at.z, 0, 0);
        weed.look(colour);
        weed.blow(1, 0, gust);
        helper.assertTrue(helper.getLevel().addFreshEntity(weed), "no tumbleweed came");
        return weed;
    }

    private static List<ItemStack> dropped(GameTestHelper helper, Vec3 near) {
        return helper.getLevel().getEntitiesOfClass(ItemEntity.class, AABB.ofSize(near, 6, 6, 6)).stream().map(ItemEntity::getItem).toList();
    }

    /**
     * Four side by side in a wind from the west: one hops a step of the ground and rolls up a ramp; one is held by a boulder and one by a dead
     * leadwood's trunk, tremble there, and in the end get round; one in a lull goes far slower. None is ever inside a block.
     */
    @GameTest(template = "arena", timeoutTicks = 2400, skyAccess = true)
    public static void aTumbleweedRollsHopsAStepAndIsHeldByRocksAndTrunks(GameTestHelper helper) {
        TestClock.still(helper, 12);
        ServerLevel level = helper.getLevel();
        pan(helper, 0, 0, 60, 50);
        for (int x = 14; x <= 60; x++) { // the first one's way: a block up at 14, a ramp up at 22
            for (int z = 0; z <= 8; z++) {
                helper.setBlock(new BlockPos(x, FEET, z), GroundBlocks.HARDPAN_FLAT.get());
                if (x == 22) {
                    helper.setBlock(new BlockPos(x, FEET + 1, z), GroundBlocks.HARDPAN_FLAT_RAMP.get().defaultBlockState().setValue(com.antcolonies.block.SoilRampBlock.FACING, Direction.EAST));
                } else if (x > 22) {
                    helper.setBlock(new BlockPos(x, FEET + 1, z), GroundBlocks.HARDPAN_FLAT.get());
                }
            }
        }
        BlockPos rock = helper.absolutePos(new BlockPos(22, FEET, 20));
        BoulderShape shape = new BoulderShape(BoulderShape.Kind.DOME, 1, true, 1, BoulderShape.Kind.DOME.sink);
        BlockPos lies = BoulderFeature.fits(level, shape, rock.getX(), rock.getZ(), (x, z) -> true, true);
        helper.assertTrue(lies != null, "no room for a boulder");
        BoulderFeature.lay(level, shape, lies);
        BlockPos foot = helper.absolutePos(new BlockPos(22, FEET, 36));
        helper.assertTrue(DeadForestFeature.stand(level, LeadwoodShape.seed(LeadwoodShape.Form.STAG, 1), foot.getX(), foot.getZ()) != null, "no room for a dead leadwood");

        TumbleweedEntity stepper = weed(helper, 3.5, 4.5, false, 0.9), byRock = weed(helper, 12.5, 20.5, true, 0.9), byTree = weed(helper, 12.5, 36.5, false, 0.9),
                slow = weed(helper, 3.5, 48, false, 0.15);
        TumbleweedEntity[] all = {stepper, byRock, byTree, slow};
        String[] names = {"the one at the step", "the one at the boulder", "the one at the dead tree", "the slow one"};
        boolean[] wasHeld = new boolean[4], through = new boolean[4];
        double[] most = new double[4];
        Vec3[] last = new Vec3[4];
        helper.onEachTick(() -> {
            for (int i = 0; i < 4; i++) {
                if (all[i].isRemoved() || through[i]) {
                    continue;
                }
                Vec3 at = helper.relativeVec(all[i].position());
                helper.assertTrue(level.noCollision(all[i], all[i].getBoundingBox().deflate(0.01)), names[i] + " is inside a block at " + at);
                wasHeld[i] |= all[i].state() == TumbleweedEntity.HELD;
                if (last[i] != null) {
                    most[i] = Math.max(most[i], at.subtract(last[i]).horizontalDistance() * 20);
                }
                last[i] = at;
                through[i] = at.x > 34;
                if (through[i] || i == 3 && at.x > 8) {
                    through[i] = true;
                    all[i].discard();
                }
            }
        });
        helper.succeedWhen(() -> {
            for (int i = 0; i < 4; i++) {
                helper.assertTrue(through[i], names[i] + " has only come to " + last[i]);
            }
            helper.assertTrue(last[0].y > FEET + 1.9, "the first one did not climb its two blocks: " + last[0]);
            helper.assertTrue(!wasHeld[0], "a step of the ground held one");
            helper.assertTrue(wasHeld[1], "the boulder held nothing");
            helper.assertTrue(wasHeld[2], "the dead tree held nothing");
            helper.assertTrue(most[0] > 2 && most[0] < 4, "in a gust one rolls at " + most[0] + " blocks a second");
            helper.assertTrue(most[3] > 0.4 && most[3] < 1, "in a lull one rolls at " + most[3] + " blocks a second");
        });
    }

    /**
     * Opened, one gives sticks and one find on its eleventh tick and is gone on its nineteenth; broken it gives a stick or two
     * and no find, and a creative player gets none; lit, it burns out by itself and sets nothing alight. None is saved with the world.
     */
    @GameTest(template = "arena", timeoutTicks = 200, skyAccess = true)
    public static void aTumbleweedIsOpenedBrokenOrBurnt(GameTestHelper helper) {
        TestClock.still(helper, 12);
        ServerLevel level = helper.getLevel();
        pan(helper, 0, 0, 40, 12);
        WarthogBurrowTests.tufts(helper, 26, 0, 40, 12); // (grass all round the burning one)
        Player player = helper.makeMockPlayer(GameType.SURVIVAL), creative = helper.makeMockPlayer(GameType.CREATIVE);
        creative.getAbilities().instabuild = true;
        TumbleweedEntity opened = weed(helper, 4.5, 6.5, true, 0), broken = weed(helper, 12.5, 6.5, false, 0), gone = weed(helper, 20.5, 6.5, false, 0), lit = weed(helper, 30.5, 6.5, false, 0);
        helper.assertTrue(!opened.save(new CompoundTag()), "a tumbleweed would be saved with the world");
        Vec3 where = opened.position();
        int[] ticks = {0, -1, -1, -1};
        helper.runAfterDelay(20, () -> {
            helper.assertTrue(opened.interact(player, InteractionHand.MAIN_HAND).consumesAction(), "it would not open");
            helper.assertTrue(opened.state() == TumbleweedEntity.OPENING, "it is not opening");
            helper.assertTrue(!opened.interact(player, InteractionHand.MAIN_HAND).consumesAction(), "it opens twice");
            helper.assertTrue(broken.hurt(level.damageSources().playerAttack(player), 1), "a blow does not break it");
            helper.assertTrue(gone.hurt(level.damageSources().playerAttack(creative), 1), "a creative player's blow does not break it");
            List<ItemStack> sticks = dropped(helper, broken.position());
            helper.assertTrue(broken.isRemoved() && sticks.size() == 1 && sticks.get(0).is(Items.STICK) && sticks.get(0).getCount() <= 2, "broken it gave " + sticks);
            helper.assertTrue(gone.isRemoved() && dropped(helper, gone.position()).isEmpty(), "broken by a creative player it gave " + dropped(helper, gone.position()));
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.FLINT_AND_STEEL));
            helper.assertTrue(lit.interact(player, InteractionHand.MAIN_HAND).consumesAction() && lit.isOnFire(), "it does not take fire");
            ticks[0] = 1;
        });
        helper.onEachTick(() -> {
            if (ticks[0] == 0) {
                return;
            }
            ticks[0]++;
            if (ticks[1] < 0 && !dropped(helper, where).isEmpty()) {
                ticks[1] = ticks[0];
                List<ItemStack> finds = dropped(helper, where);
                helper.assertTrue(finds.size() == 2 && finds.stream().filter(f -> f.is(Items.STICK)).count() == 1, "opened it gave " + finds);
            }
            ticks[2] = ticks[2] < 0 && opened.isRemoved() ? ticks[0] : ticks[2];
            ticks[3] = ticks[3] < 0 && lit.isRemoved() ? ticks[0] : ticks[3];
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(ticks[1] > 0 && ticks[2] > 0 && ticks[3] > 0, "opened, gone and burnt out on ticks " + ticks[1] + ", " + ticks[2] + ", " + ticks[3]);
            helper.assertTrue(Math.abs(ticks[1] - TumbleweedEntity.POP_TICK) <= 2, "its finds fell out on tick " + ticks[1]);
            helper.assertTrue(ticks[2] - ticks[1] == TumbleweedEntity.GONE_TICK - TumbleweedEntity.POP_TICK, "it was gone " + (ticks[2] - ticks[1]) + " ticks after its finds");
            helper.assertTrue(Math.abs(ticks[3] - TumbleweedEntity.BURNS) <= 3, "it burnt " + ticks[3] + " ticks");
            for (BlockPos p : BlockPos.betweenClosed(helper.absolutePos(new BlockPos(26, FEET, 0)), helper.absolutePos(new BlockPos(40, FEET + 1, 12)))) {
                helper.assertTrue(!(level.getBlockState(p).getBlock() instanceof BaseFireBlock), "it set the grass alight");
            }
        });
    }

    /**
     * What they give, by the user's own list (2026-12-13): iron from one gold one in ten, a diamond from one in a hundred, a netherite ingot from one in a
     * thousand, and a silver one twice as lucky at all that is worth having. And every loot list of the mod is one the game could read
     * (it drops a whole list for one thing it does not know).
     */
    @GameTest(template = "arena", timeoutTicks = 100)
    public static void theirFindsAreAsLikelyAsTheListSays(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        var read = level.getServer().reloadableRegistries().getKeys(Registries.LOOT_TABLE);
        int lists = 0;
        for (ResourceLocation file : level.getServer().getResourceManager().listResources("loot_table", f -> f.getPath().endsWith(".json")).keySet()) {
            if (file.getNamespace().equals(SavannaMod.MODID)) {
                ResourceLocation list = file.withPath(p -> p.substring("loot_table/".length(), p.length() - ".json".length()));
                helper.assertTrue(read.contains(list), "the game could not read the loot list " + list);
                lists++;
            }
        }
        helper.assertTrue(lists > 100, "only " + lists + " loot lists found");
        TumbleweedEntity weed = SavannaEntities.TUMBLEWEED.get().create(level);
        LootParams with = new LootParams.Builder(level).withParameter(LootContextParams.ORIGIN, Vec3.ZERO).withParameter(LootContextParams.THIS_ENTITY, weed).create(LootContextParamSets.GIFT);
        int many = 40000;
        for (boolean silver : new boolean[] {false, true}) {
            LootTable list = level.getServer().reloadableRegistries().getLootTable(silver ? TumbleweedEntity.SILVER_FINDS : TumbleweedEntity.GOLD_FINDS);
            Map<Item, Integer> found = new HashMap<>();
            int rare = 0;
            for (int n = 0; n < many; n++) {
                List<ItemStack> finds = list.getRandomItems(with, n * 7919L + 1);
                helper.assertTrue(finds.size() == 2 && finds.get(0).is(Items.STICK) && finds.get(0).getCount() <= 3 && !finds.get(1).is(Items.STICK), "one gave " + finds);
                ItemStack find = finds.get(1);
                found.merge(find.getItem(), 1, Integer::sum);
                rare += find.is(TumbleweedEntity.RARE_FINDS) ? 1 : 0;
                helper.assertTrue(!find.is(Items.BOOK) && (!find.is(Items.ENCHANTED_BOOK) || !find.get(DataComponents.STORED_ENCHANTMENTS).isEmpty()), "a book with nothing in it");
            }
            int lucky = silver ? 2 : 1;
            about(helper, found, many, Items.IRON_INGOT, 0.10 * lucky);
            about(helper, found, many, Items.GOLD_NUGGET, 0.06 * lucky);
            about(helper, found, many, Items.DIAMOND, 0.01 * lucky);
            about(helper, found, many, Items.NETHERITE_INGOT, 0.001 * lucky);
            about(helper, found, many, Items.STRING, silver ? 0.046 : 0.12);
            helper.assertTrue(Math.abs(rare / (double) many - 0.05 * lucky) < 0.006, "rare finds from " + rare + " of " + many);
            about(helper, found, many, com.antcolonies.savanna.registry.SavannaItems.DEVILS_CLAW_POD.get(), silver ? 0.007 : 0.02);
            helper.assertTrue(found.size() == 24, "there are " + found.size() + " different finds: " + found.keySet());
        }
        helper.succeed();
    }

    /** Within five times the luck of the draw of what it should be. */
    private static void about(GameTestHelper helper, Map<Item, Integer> found, int many, Item what, double chance) {
        double got = found.getOrDefault(what, 0), should = many * chance;
        helper.assertTrue(Math.abs(got - should) < 5 * Math.sqrt(should), what + " from " + got + " of " + many + ", not about " + should);
    }

    /**
     * All the bare flats ground round a player is kept stocked with them, whichever way the wind blows and wherever he stands: none over grass, none nearer another
     * than they should be, none coming up before his eyes; where he has turned his back more come, and in the place of one that is opened another. One goes once it
     * is far from everybody, and an old one once nobody looks its way.
     */
    @GameTest(template = "arena", timeoutTicks = 100, skyAccess = true)
    public static void theBareGroundRoundAPlayerIsKeptStocked(GameTestHelper helper) {
        TestClock.still(helper, 12);
        ServerLevel level = helper.getLevel();
        WarthogBurrowTests.deepField(helper, 0, 0, 60, 60, 3);
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        List<ServerPlayer> players = List.of(player);
        Vec3 middle = helper.absoluteVec(new Vec3(30.5, FEET, 30.5));
        player.moveTo(middle.x, middle.y, middle.z, 0, 0); // (looking south)
        List<TumbleweedEntity> sent = new ArrayList<>();
        stock(level, player, sent);
        helper.assertTrue(sent.isEmpty(), "one came up on grass");
        pan(helper, 0, 0, 60, 60);
        stock(level, player, sent);
        int behind = sent.size();
        helper.assertTrue(behind >= 3 && behind <= 12, behind + " came up behind a player's back");
        helper.assertTrue(sent.stream().allMatch(w -> w.getZ() < middle.z + 12), "one came up before the player's eyes");
        player.moveTo(middle.x, middle.y, middle.z, 180, 0); // (and now north)
        stock(level, player, sent);
        helper.assertTrue(sent.size() > behind && sent.stream().anyMatch(w -> w.getZ() > middle.z + 12), "none came up where the player no longer looks");
        for (TumbleweedEntity one : sent) {
            double far = one.position().subtract(middle).horizontalDistance();
            helper.assertTrue(far > 15 && far < 31, "one came up " + far + " blocks from the player");
            helper.assertTrue(sent.stream().allMatch(w -> w == one || w.position().subtract(one.position()).horizontalDistance() > DrylandsWeather.APART - 1.5), "two came up close together");
        }
        TumbleweedEntity taken = sent.stream().filter(w -> w.getZ() > middle.z + 12).findFirst().orElseThrow();
        taken.discard();
        sent.remove(taken);
        int left = sent.size();
        stock(level, player, sent);
        helper.assertTrue(sent.size() > left, "none came in the place of one that was opened");

        TumbleweedEntity weed = sent.get(0);
        player.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, weed.position());
        weed.tickCount = 100;
        helper.assertTrue(!DrylandsWeather.done(weed, players), "a fresh one near the player is gone");
        weed.tickCount = 3000;
        helper.assertTrue(!DrylandsWeather.done(weed, players), "one is gone before the player's eyes");
        player.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, middle.add(middle.subtract(weed.position()).scale(5)).add(0, 1.6, 0));
        helper.assertTrue(DrylandsWeather.done(weed, players), "an old one stays though nobody looks");
        weed.tickCount = 100;
        player.moveTo(middle.x, middle.y + 100, middle.z, 0, 0);
        helper.assertTrue(DrylandsWeather.done(weed, players), "one stays though the player is far off");
        sent.forEach(TumbleweedEntity::discard);
        level.getServer().getPlayerList().remove(player);
        helper.succeed();
    }

    /**
     * The dead forest as new land plants it lets the wind through: trunks hold tumbleweeds for a while (about a third of the time; they roll at two thirds of
     * their pace over open ground), none for good; and a dust devil finds a place to rise nearly every time.
     */
    @GameTest(template = "arena", timeoutTicks = 1100, skyAccess = true)
    public static void theWindGetsThroughTheDeadForest(GameTestHelper helper) {
        TestClock.still(helper, 12);
        ServerLevel level = helper.getLevel();
        pan(helper, 0, 0, 63, 63);
        BlockPos a = helper.absolutePos(new BlockPos(0, FEET, 0)), b = helper.absolutePos(new BlockPos(63, FEET, 63));
        int x0 = Math.min(a.getX(), b.getX()), z0 = Math.min(a.getZ(), b.getZ()), trees = 0;
        for (int cx = x0 >> 4; cx <= x0 + 63 >> 4; cx++) {
            for (int cz = z0 >> 4; cz <= z0 + 63 >> 4; cz++) {
                trees += DeadForestFeature.byCommand(level, cx, cz, (x, z) -> x < x0 + 2 || z < z0 + 2 || x > x0 + 61 || z > z0 + 61 ? 0 : 64);
            }
        }
        int planted = trees;
        List<TumbleweedEntity> weeds = new ArrayList<>();
        for (int i = 0; i < 20; i++) { // (along the east side: the wind comes from there)
            TumbleweedEntity weed = SavannaEntities.TUMBLEWEED.get().create(level);
            weed.moveTo(x0 + 50.5 + i % 3 * 4, a.getY() + 0.05, z0 + 2.5 + i * 3, 0, 0);
            if (level.noCollision(weed) && level.addFreshEntity(weed)) {
                weeds.add(weed);
            }
        }
        Vec3[] from = weeds.stream().map(TumbleweedEntity::position).toArray(Vec3[]::new);
        double[] far = new double[weeds.size()];
        int[] ticks = new int[2]; // all, held
        helper.onEachTick(() -> {
            for (int i = 0; i < far.length; i++) {
                TumbleweedEntity weed = weeds.get(i);
                if (weed.isRemoved()) {
                    continue;
                }
                far[i] = from[i].x - weed.getX();
                ticks[0]++;
                ticks[1] += weed.state() == TumbleweedEntity.HELD ? 1 : 0;
                if (weed.getX() < x0 + 1 || weed.getZ() < z0 + 1 || weed.getZ() > z0 + 62) {
                    far[i] = Math.max(far[i], 20);
                    weed.discard();
                }
            }
        });
        helper.runAfterDelay(900, () -> {
            double all = java.util.Arrays.stream(far).sum(), least = java.util.Arrays.stream(far).min().orElse(0), held = ticks[1] / (double) ticks[0], pace = 20 * all / ticks[0];
            String report = planted + " trees, " + far.length + " tumbleweeds: held " + held + " of the time, " + pace + " blocks a second, the slowest came " + least + " blocks";
            SavannaMod.LOGGER.info("[tumbleweeds] {}", report);
            weeds.forEach(TumbleweedEntity::discard);
            helper.assertTrue(planted >= 16 && far.length >= 14, report);
            helper.assertTrue(held < 0.65 && pace > 0.5 && least > 6, "the dead forest holds the tumbleweeds: " + report);
            ServerPlayer player = helper.makeMockServerPlayerInLevel();
            player.moveTo(x0 + 12, a.getY(), z0 + 32, 0, 0);
            int rose = 0;
            for (int n = 0; n < 100; n++) {
                var devil = DrylandsWeather.sendDevil(level, player, new ArrayList<>());
                if (devil != null) {
                    rose++;
                    devil.discard();
                }
            }
            level.getServer().getPlayerList().remove(player);
            com.antcolonies.savanna.tree.Forest.get(level).forgetInside(helper.getBounds());
            helper.assertTrue(rose > 80, "a dust devil found a place among the trees " + rose + " times in 100");
            helper.succeed();
        });
    }

    /** A minute of it, all in one tick, on this test's own ground. */
    private static void stock(ServerLevel level, ServerPlayer player, List<TumbleweedEntity> sent) {
        for (int second = 0; second < 60; second++) {
            DrylandsWeather.stock(level, player, List.of(player), sent, 29);
        }
    }
}
