package com.antcolonies.savanna.gametest;

import java.util.ArrayList;
import java.util.List;

import com.antcolonies.gametest.TestClock;
import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.block.stone.BoulderBlock;
import com.antcolonies.savanna.registry.GroundBlocks;
import com.antcolonies.savanna.registry.SavannaEntities;
import com.antcolonies.savanna.weather.DevilWind;
import com.antcolonies.savanna.weather.DrylandsWeather;
import com.antcolonies.savanna.weather.DustDevilEntity;
import com.antcolonies.savanna.weather.TumbleweedEntity;
import com.antcolonies.savanna.worldgen.BoulderFeature;
import com.antcolonies.savanna.worldgen.BoulderShape;
import com.antcolonies.savanna.worldgen.DrylandsWind;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** The dust devils of the drylands' wind ({@code docs/plans/drylands-wind.md}, part 4): what the server knows of them. How one looks is {@code DustDevilTest}'s. */
@GameTestHolder(SavannaMod.MODID)
@PrefixGameTestTemplate(false)
public class DustDevilTests {
    private static final int FEET = WarthogBurrowTests.FEET;

    /** One of the page's size, {@code age} ticks old, going east, as {@code /summon} makes it. */
    private static DustDevilEntity devil(GameTestHelper helper, double x, double z, int age, int ticks) {
        CompoundTag tag = new CompoundTag();
        tag.putString("id", "antcolonies:dust_devil");
        tag.putFloat("size", 1);
        tag.putInt("ticks", ticks);
        tag.putInt("age", age);
        tag.putFloat("way", -90);
        Vec3 at = helper.absoluteVec(new Vec3(x, FEET, z));
        Entity made = EntityType.loadEntityRecursive(tag, helper.getLevel(), e -> {
            e.moveTo(at.x, at.y, at.z, 0, 0);
            return e;
        });
        helper.assertTrue(made instanceof DustDevilEntity && helper.getLevel().addFreshEntity(made), "no dust devil came");
        return (DustDevilEntity) made;
    }

    private static <T extends Mob> T stands(GameTestHelper helper, EntityType<T> type, double x, double z) {
        T mob = type.create(helper.getLevel());
        Vec3 at = helper.absoluteVec(new Vec3(x, FEET, z));
        mob.moveTo(at.x, at.y, at.z, 0, 0);
        mob.setNoAi(true); // (what moves it now is not its own legs)
        mob.setPersistenceRequired();
        helper.assertTrue(helper.getLevel().addFreshEntity(mob), "no " + type + " came");
        return mob;
    }

    private static ItemEntity item(GameTestHelper helper, double x, double z) {
        Vec3 at = helper.absoluteVec(new Vec3(x, FEET, z));
        ItemEntity item = new ItemEntity(helper.getLevel(), at.x, at.y, at.z, new ItemStack(Items.STICK, 3), 0, 0, 0);
        helper.getLevel().addFreshEntity(item);
        return item;
    }

    private static Arrow arrow(GameTestHelper helper, double x, double z) {
        Vec3 at = helper.absoluteVec(new Vec3(x, FEET + 1.6, z));
        Arrow arrow = new Arrow(helper.getLevel(), at.x, at.y, at.z, new ItemStack(Items.ARROW), null);
        arrow.setDeltaMovement(0, 0.1, 1.2);
        helper.getLevel().addFreshEntity(arrow);
        return arrow;
    }

    /**
     * A full one goes over ants, termites, animals, a tumbleweed, dropped items and a player. It lifts the tumbleweed and flings it away, whirls up the item and lets it fall, turns an
     * arrow, and forgives the player's fall; nothing alive is moved or even pushed, and an item under a roof lies still.
     */
    @GameTest(template = "arena", timeoutTicks = 400, skyAccess = true)
    public static void aDustDevilMovesLooseThingsAndNeverAnAnimal(GameTestHelper helper) {
        TestClock.still(helper, 12);
        ServerLevel level = helper.getLevel();
        TumbleweedTests.pan(helper, 0, 0, 50, 40);
        helper.setBlock(new BlockPos(13, FEET + 2, 21), Blocks.GLASS);
        DustDevilEntity devil = devil(helper, 8.5, 20.5, 80, 300);
        List<Mob> alive = new ArrayList<>(List.of(stands(helper, SavannaEntities.TERMITE_WORKER.get(), 12.5, 20.5), stands(helper, SavannaEntities.TERMITE_MAJOR_SOLDIER.get(), 13.5, 19.5),
                stands(helper, SavannaEntities.MATABELE_MAJOR.get(), 14.5, 20.8), stands(helper, SavannaEntities.SAVANNA_LOCUST.get(), 15.5, 20.2), stands(helper, SavannaEntities.SCRUB_HARE.get(), 16.5, 21),
                stands(helper, EntityType.CHICKEN, 17.5, 20.5)));
        List<Vec3> stood = alive.stream().map(Entity::position).toList();
        TumbleweedEntity weed = TumbleweedTests.weed(helper, 15.5, 21.5, false, 0);
        ItemEntity item = item(helper, 14.5, 20), roofed = item(helper, 13.5, 21.5);
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        Vec3 by = helper.absoluteVec(new Vec3(10.5, FEET, 21.5));
        player.moveTo(by.x, by.y, by.z, 0, 0);
        Vec3 weedFrom = weed.position(), itemFrom = item.position(), roofedFrom = roofed.position();
        double[] high = {0, 0, 0};
        boolean[] forgiven = {false};
        Arrow[] arrows = new Arrow[2];
        double[] turned = {0};
        helper.onEachTick(() -> {
            for (int i = 0; i < alive.size(); i++) {
                Mob mob = alive.get(i);
                helper.assertTrue(mob.position().distanceTo(stood.get(i)) < 0.05 && mob.getDeltaMovement().horizontalDistance() < 1e-4 && mob.getDeltaMovement().y < 1e-4,
                        mob.getType().getDescriptionId() + " was moved from " + stood.get(i) + " to " + mob.position() + ", pushed by " + mob.getDeltaMovement());
            }
            high[0] = Math.max(high[0], weed.getY() - weedFrom.y);
            high[1] = Math.max(high[1], item.getY() - itemFrom.y);
            high[2] = Math.max(high[2], roofed.position().distanceTo(roofedFrom));
            if (devil.isRemoved()) {
                return;
            }
            Vec3 at = helper.relativeVec(devil.position());
            if (player.position().distanceTo(devil.position()) < 3) {
                forgiven[0] |= player.fallDistance == 0;
                player.fallDistance = 9;
            }
            if (arrows[0] == null && at.x > 11) {
                arrows[0] = arrow(helper, at.x + 1, at.z - 6);
                arrows[1] = arrow(helper, at.x + 1, 2);
            }
            if (arrows[0] != null && arrows[0].tickCount == 9) {
                Vec3 one = arrows[0].getDeltaMovement(), other = arrows[1].getDeltaMovement();
                turned[0] = one.distanceTo(other);
            }
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(devil.isRemoved(), "it is still there");
            helper.assertTrue(high[0] > 0.8 && weed.position().subtract(weedFrom).horizontalDistance() > 3, "the tumbleweed went " + high[0] + " up and " + weed.position().subtract(weedFrom) + " off");
            helper.assertTrue(high[1] > 1 && high[1] < 6, "the item went " + high[1] + " up");
            helper.assertTrue(item.onGround() && !item.isRemoved() && item.getItem().getCount() == 3, "the item does not lie on the ground: " + helper.relativeVec(item.position()));
            helper.assertTrue(high[2] < 0.3, "an item under a roof went " + high[2] + " blocks");
            helper.assertTrue(turned[0] > 0.1 && turned[0] < 1, "it turned an arrow by " + turned[0]);
            helper.assertTrue(forgiven[0], "a fall in it still counts");
            SavannaMod.LOGGER.info("[dust devil] the tumbleweed went {} up and {} off, the item {} up and {} off, the arrow turned by {}", high[0], weed.position().subtract(weedFrom).horizontalDistance(), high[1],
                    item.position().subtract(itemFrom).horizontalDistance(), turned[0]);
            level.getServer().getPlayerList().remove(player);
        });
    }

    /**
     * Three set off east over a pan 20 wide with a boulder in the middle of the first one's way and grass all round: none is ever in the rock or far out over the grass, each is strong only
     * after four seconds, each is gone at its time or, with nowhere to go, before. One told to die down is gone in a little over two seconds.
     */
    @GameTest(template = "arena", timeoutTicks = 700, skyAccess = true)
    public static void aDustDevilGoesRoundRocksAndKeepsToThePan(GameTestHelper helper) {
        TestClock.still(helper, 12);
        ServerLevel level = helper.getLevel();
        WarthogBurrowTests.deepField(helper, 0, 0, 62, 62, 3);
        TumbleweedTests.pan(helper, 4, 4, 54, 24);
        TumbleweedTests.pan(helper, 4, 34, 24, 54);
        BlockPos rock = helper.absolutePos(new BlockPos(20, FEET, 14));
        BoulderShape shape = new BoulderShape(BoulderShape.Kind.DOME, 1, true, 1, BoulderShape.Kind.DOME.sink);
        BlockPos lies = BoulderFeature.fits(level, shape, rock.getX(), rock.getZ(), (x, z) -> true, true);
        helper.assertTrue(lies != null, "no room for a boulder");
        BoulderFeature.lay(level, shape, lies);
        DustDevilEntity[] all = {devil(helper, 8.5, 14.5, 0, 400), devil(helper, 30.5, 14.5, 0, 400), devil(helper, 8.5, 44.5, 0, 400), devil(helper, 30.5, 10.5, 200, 400)};
        long[] gone = new long[4];
        int[] off = new int[4];
        double[] farthest = new double[4];
        Vec3[] from = new Vec3[4], last = new Vec3[4];
        for (int i = 0; i < 4; i++) {
            from[i] = last[i] = all[i].position();
        }
        long start = helper.getTick();
        helper.assertTrue(!all[0].save(new CompoundTag()), "a dust devil would be saved with the world");
        all[3].dieDown();
        helper.onEachTick(() -> {
            for (int i = 0; i < 4; i++) {
                long now = helper.getTick() - start;
                if (all[i].isRemoved()) {
                    gone[i] = gone[i] == 0 ? now : gone[i];
                    continue;
                }
                Vec3 at = all[i].position();
                BlockPos under = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING, BlockPos.containing(at)).below();
                helper.assertTrue(!(level.getBlockState(under).getBlock() instanceof BoulderBlock), "number " + i + " went into the boulder at " + helper.relativeVec(at));
                helper.assertTrue(at.distanceTo(last[i]) * 20 < 3, "number " + i + " jumped " + at.distanceTo(last[i]));
                helper.assertTrue(Math.abs(at.y - helper.absolutePos(new BlockPos(0, FEET, 0)).getY()) < 0.6, "number " + i + " left the ground: " + helper.relativeVec(at));
                off[i] = GroundBlocks.onFlats(level.getBlockState(under)) ? 0 : off[i] + 1;
                helper.assertTrue(off[i] < 45, "number " + i + " went out over the grass to " + helper.relativeVec(at));
                farthest[i] = Math.max(farthest[i], at.distanceTo(from[i]));
                last[i] = at;
                if (i < 3 && all[i].age() == 40) {
                    helper.assertTrue(all[i].strength() < 0.7 * DevilWind.strength(6, 20, 1), "half built up it blows at " + all[i].strength());
                }
                if (i == 0 && all[i].age() == 80) {
                    helper.assertTrue(all[i].strength() > 0.99 * DevilWind.strength(6, 20, 1), "after four seconds it blows at " + all[i].strength());
                }
            }
        });
        helper.succeedWhen(() -> {
            for (int i = 0; i < 4; i++) {
                helper.assertTrue(gone[i] > 0, "number " + i + " is still there");
            }
            helper.assertTrue(farthest[0] > 14, "the first one did not get past the boulder: " + farthest[0] + " blocks, gone after " + gone[0]);
            helper.assertTrue(gone[0] > 395 && gone[0] < 406, "one of 400 ticks was there for " + gone[0]);
            helper.assertTrue(gone[1] <= 406 && gone[2] <= 406, "they were there for " + gone[1] + " and " + gone[2]);
            helper.assertTrue(gone[3] > 40 && gone[3] < 50, "told to die down it took " + gone[3]);
        });
    }

    /** They rise between 10 and 16 o'clock on a clear day, two or three of them, on open bare ground upwind of a player, two near one player at most, each for 16 to 24 seconds. */
    @GameTest(template = "arena", timeoutTicks = 100, skyAccess = true)
    public static void dustDevilsRiseOnTheOpenPanAtMidday(GameTestHelper helper) {
        TestClock.still(helper, 12);
        ServerLevel level = helper.getLevel();
        double day = 0;
        for (int t = 0; t < 24000; t += 20) {
            double chance = DrylandsWeather.devilChance(48000 + t, false);
            helper.assertTrue(chance > 0 == (t >= 4000 && t < 10000), "at " + t + " the chance is " + chance);
            helper.assertTrue(DrylandsWeather.devilChance(48000 + t, true) == 0, "they rise in the rain");
            day += chance;
        }
        helper.assertTrue(day > 2 && day < 3, day + " a day");
        WarthogBurrowTests.deepField(helper, 0, 0, 62, 62, 3);
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        Vec3 middle = helper.absoluteVec(new Vec3(31.5, FEET, 31.5));
        player.moveTo(middle.x, middle.y, middle.z, 0, 0);
        List<DustDevilEntity> here = new ArrayList<>();
        helper.assertTrue(DrylandsWeather.sendDevil(level, player, here) == null && here.isEmpty(), "one rose on grass");
        TumbleweedTests.pan(helper, 0, 0, 62, 62);
        double wx = DrylandsWind.x(level.getGameTime()), wz = DrylandsWind.z(level.getGameTime());
        for (int n = 0; n < 40; n++) {
            DustDevilEntity devil = DrylandsWeather.sendDevil(level, player, here);
            if (devil != null) {
                double back = -((devil.getX() - middle.x) * wx + (devil.getZ() - middle.z) * wz), off = Math.hypot(devil.getX() - middle.x, devil.getZ() - middle.z);
                helper.assertTrue(back > 8 && off > 10 && off < 45, "one rose " + back + " upwind and " + off + " off");
                helper.assertTrue(devil.size() >= DevilWind.SMALLEST && devil.size() <= DevilWind.BIGGEST, "one of size " + devil.size());
            }
        }
        helper.assertTrue(here.size() == DrylandsWeather.MOST_DEVILS, here.size() + " near one player");
        helper.runAfterDelay(3, () -> {
            for (DustDevilEntity devil : here) {
                helper.assertTrue(devil.life() >= 320 && devil.life() <= 480, "one lives " + devil.life() + " ticks");
                helper.assertTrue(!devil.over() && devil.age() <= 3, "a new one is " + devil.age() + " ticks old");
                devil.discard();
            }
            level.getServer().getPlayerList().remove(player);
            helper.succeed();
        });
    }
}
