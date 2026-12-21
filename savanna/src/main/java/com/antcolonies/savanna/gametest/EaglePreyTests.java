package com.antcolonies.savanna.gametest;

import static com.antcolonies.savanna.gametest.MartialEagleTests.FEET;

import com.antcolonies.gametest.TestClock;
import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.animal.MartialEagleChickEntity;
import com.antcolonies.savanna.animal.MartialEagleEntity;
import com.antcolonies.savanna.animal.ScrubHareEntity;
import com.antcolonies.savanna.block.EagleNestBlock;
import com.antcolonies.savanna.registry.SavannaBlocks;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * A martial eagle's taken hare saved and loaded (reviews R13-20 and R13-32, 2026-12-21): eaten on the ground, carried home
 * and lying on the nest it comes back as it was, dead, one hare and no drops, never taken away for being far from a player,
 * and it ends by itself when nobody comes back for it. The hare is killed as the swoop would leave it.
 */
@GameTestHolder(SavannaMod.MODID)
@PrefixGameTestTemplate(false)
public class EaglePreyTests {
    /** A taken hare lies this long once its eagle has left it, and this long on a nest (ticks, {@link ScrubHareEntity}'s). */
    static final int BODY_LEFT = 600, NEST_KEPT = 6000;

    /** A field, a male eagle standing over a hare on it, and (with a nest) his chick in a nest on a bare snag. */
    private static final class Scene {
        final GameTestHelper helper;
        final ServerLevel level;
        MartialEagleEntity eagle;
        ScrubHareEntity hare;
        BlockPos nest;
        boolean killed;

        Scene(GameTestHelper helper, boolean withNest) {
            this.helper = helper;
            level = helper.getLevel();
            TestClock.still(helper, 17.5);
            BlockPos corner = helper.absolutePos(BlockPos.ZERO);
            MartialEagleTests.field(level, corner, 0, 0, 64, 64);
            BlockPos foot = corner.offset(20, FEET, 32);
            if (withNest) {
                nest = MartialEagleTests.snag(level, corner, 20, 32).above();
                level.setBlock(nest, SavannaBlocks.EAGLE_EYRIE.get().defaultBlockState().setValue(EagleNestBlock.BUILD, EagleNestBlock.LINED),
                        Block.UPDATE_ALL);
                MartialEagleChickEntity.setDown(level, nest, 0, level.getRandom());
            }
            hare = MartialEagleTests.grazingHare(level, corner, 44, 32, -90.0F);
            eagle = MartialEagleTests.eagle(level, corner, 43.5, FEET, 32.5, foot, 90.0F);
            eagle.setNoGravity(false);
            eagle.nestForTests(nest);
            helper.onEachTick(this::check);
        }

        /** Killed in its feet; from here the hare is an ordinary wild one (the grazing hare of the tests is a led one). */
        void kill() {
            hare.led = false;
            eagle.killForTests(hare);
            killed = true;
        }

        /** Every tick once killed: one hare at most, never alive, and nothing dropped. */
        private void check() {
            if (!killed) {
                return;
            }
            AABB arena = helper.getBounds().inflate(8.0);
            var hares = level.getEntitiesOfClass(ScrubHareEntity.class, arena);
            helper.assertTrue(hares.size() <= 1, hares.size() + " hares from one");
            helper.assertTrue(hares.isEmpty() || hares.get(0).isDeadOrDying() && hares.get(0).taken(), "the taken hare lives again");
            helper.assertTrue(level.getEntitiesOfClass(ItemEntity.class, arena).isEmpty(), "the taken hare dropped something");
        }

        /** Saved and gone with its land. */
        CompoundTag saved(Entity one) {
            CompoundTag tag = one.saveWithoutId(new CompoundTag());
            one.discard();
            return tag;
        }

        void loadHare(CompoundTag tag) {
            hare = (ScrubHareEntity) loaded(hare, tag);
            helper.assertTrue(!hare.removeWhenFarAway(200.0 * 200.0), "far from a player the taken hare would be removed");
        }

        void loadEagle(CompoundTag tag) {
            eagle = (MartialEagleEntity) loaded(eagle, tag);
        }

        private Entity loaded(Entity was, CompoundTag tag) {
            Entity one = was.getType().create(level);
            one.load(tag);
            helper.assertTrue(level.addFreshEntity(one), "it did not load");
            return one;
        }
    }

    /**
     * Saved 35 s into the eagle's meal (longer than an unwatched body lies): the hare lies where it lay, still there 20 s
     * later though the eagle has forgotten its meal, and gone after its 30 s.
     */
    @GameTest(template = "arena", timeoutTicks = 1600, skyAccess = true)
    public static void aHareBeingEatenSurvivesASaveAndEnds(GameTestHelper helper) {
        Scene s = new Scene(helper, false);
        int savedAt = 700;
        Vec3[] lay = {null};
        helper.runAtTickTime(5, s::kill);
        helper.runAtTickTime(savedAt, () -> {
            helper.assertTrue(s.eagle.onKill() && !s.hare.isRemoved(), "the eagle does not feed: " + s.eagle.about());
            lay[0] = s.hare.position();
            CompoundTag hare = s.saved(s.hare), eagle = s.saved(s.eagle);
            s.loadHare(hare);
            s.loadEagle(eagle);
        });
        helper.runAtTickTime(savedAt + 400, () -> helper.assertTrue(!s.hare.isRemoved() && s.hare.position().distanceTo(lay[0]) < 0.3,
                "20 s after the load the hare is gone or moved: " + s.hare.about()));
        helper.runAtTickTime(savedAt + BODY_LEFT + 20, () -> {
            helper.assertTrue(s.hare.isRemoved(), "the hare lies there for good: " + s.hare.about());
            helper.succeed();
        });
    }

    /**
     * Saved while he carries it home: the eagle loaded half a second before the hare, then the hare before the eagle, he has
     * it in his talons again each time; loaded without its eagle it falls to the ground, lies and is gone.
     */
    @GameTest(template = "arena", timeoutTicks = 2400, skyAccess = true)
    public static void aCarriedHareSurvivesASaveInEitherOrder(GameTestHelper helper) {
        Scene s = new Scene(helper, true);
        helper.runAtTickTime(5, s::kill);
        CompoundTag[] hare = {null}, eagle = {null};
        long[] from = {-1};
        helper.onEachTick(() -> {
            if (from[0] < 0) {
                if (s.killed && s.eagle.carriesHare() && s.eagle.airborne()) {
                    from[0] = helper.getTick() + 5;
                }
                return;
            }
            switch ((int) (helper.getTick() - from[0])) {
                case 0, 40 -> {
                    hare[0] = s.saved(s.hare);
                    eagle[0] = s.saved(s.eagle);
                    if (helper.getTick() == from[0]) {
                        s.loadEagle(eagle[0]);
                    } else {
                        s.loadHare(hare[0]);
                    }
                }
                case 10 -> s.loadHare(hare[0]);
                case 50 -> s.loadEagle(eagle[0]);
                case 20, 60 -> helper.assertTrue(s.eagle.carriesHare() && s.eagle.carriedHare() == s.hare && s.hare.carried()
                        && s.hare.position().distanceTo(s.eagle.position()) < 1.5, "he lost his hare in the load: " + s.eagle.about()
                                + " / " + s.hare.about());
                case 70 -> {
                    hare[0] = s.saved(s.hare);
                    s.eagle.discard();
                    s.loadHare(hare[0]);
                }
                case 70 + 200 -> helper.assertTrue(!s.hare.isRemoved() && !s.hare.carried() && s.hare.onGround(),
                        "with no eagle the hare did not fall and lie: " + s.hare.about());
                case 70 + BODY_LEFT + 80 -> {
                    helper.assertTrue(s.hare.isRemoved(), "the fallen hare lies there for good: " + s.hare.about());
                    helper.succeed();
                }
                default -> {
                }
            }
        });
    }

    /**
     * Saved lying on the nest as the chick's food: it lies there as it lay, still food, and with no mother to feed the chick
     * it goes when its 5 minutes are over (the clock of its lying there moved on to 5 s before that).
     */
    @GameTest(template = "arena", timeoutTicks = 3000, skyAccess = true)
    public static void theHareOnTheNestSurvivesASaveAndEnds(GameTestHelper helper) {
        Scene s = new Scene(helper, true);
        helper.runAtTickTime(5, s::kill);
        long[] at = {-1};
        Vec3[] lay = {null};
        helper.onEachTick(() -> {
            if (at[0] < 0) {
                if (s.hare.nestFood()) {
                    at[0] = helper.getTick();
                    lay[0] = s.hare.position();
                    s.loadHare(s.saved(s.hare));
                }
                return;
            }
            int t = (int) (helper.getTick() - at[0]);
            if (t == 100) {
                helper.assertTrue(s.hare.nestFood() && s.hare.position().distanceTo(lay[0]) < 0.05, "after the load it is no food on the nest: "
                        + s.hare.about());
                s.hare.deathTime += NEST_KEPT - 200;
            } else if (t == 180) {
                helper.assertTrue(s.hare.nestFood(), "it went before its time");
            } else if (t == 220) {
                helper.assertTrue(s.hare.isRemoved(), "the hare lies on the nest for good: " + s.hare.about());
                helper.succeed();
            }
        });
    }
}
