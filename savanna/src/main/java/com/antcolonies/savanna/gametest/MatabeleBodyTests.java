package com.antcolonies.savanna.gametest;

import static com.antcolonies.gametest.TestScenes.*;

import com.antcolonies.client.SideRoom;
import com.antcolonies.entity.AbstractAntEntity;
import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.command.NarrowPassage;
import com.antcolonies.savanna.entity.MatabeleEntity;
import com.antcolonies.savanna.registry.SavannaEntities;

import java.util.List;

import org.joml.Matrix4f;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The body (the animation engine): what the server decides about how a Matabele ant holds itself (naps, cleaning its
 * antennae, personality). The look itself is checked by eye (the animation lab, the pose viewer and the in-game camera).
 * These were the red harvester ant's body tests until it left the mod (2026-11-23); the rules are the shared goals'
 * ({@code NapGoal}, {@code GroomGoal}), which the Matabele run with their own numbers. The termites' part is in
 * {@link TermiteBodyTests}.
 */
@GameTestHolder(SavannaMod.MODID)
@PrefixGameTestTemplate(false)
public class MatabeleBodyTests {
    /**
     * A Matabele with nothing to do falls asleep (here it takes every chance, so the test is quick) and wakes at once when
     * hurt. One holding a load never naps (a termite never does: {@link TermiteBodyTests}). In the same scene, cleaning
     * the antennae: an idle ant that does not nap stops and cleans an antenna (or both), and goes back to standing when
     * the clip is over; the one holding a load never does. And personality: drawn once (each trait 0 to 1), kept, and
     * saved with the insect.
     */
    @GameTest(template = "arena", timeoutTicks = 600)
    public static void idleMatabeleNapAndWakeWhenHurt(GameTestHelper helper) {
        MatabeleEntity sleeper = helper.spawn(SavannaEntities.MATABELE_MINOR.get(), MIDDLE, SURFACE, MIDDLE);
        sleeper.keepOutOfColonies();
        sleeper.setNapChanceForTests(1.0F);
        MatabeleEntity holder = helper.spawn(SavannaEntities.MATABELE_MINOR.get(), MIDDLE + 4, SURFACE, MIDDLE);
        holder.keepOutOfColonies();
        holder.setNapChanceForTests(1.0F);
        holder.setCarriedBlock(Blocks.DIRT.defaultBlockState());
        MatabeleEntity groomer = helper.spawn(SavannaEntities.MATABELE_MINOR.get(), MIDDLE, SURFACE, MIDDLE + 4);
        groomer.keepOutOfColonies();
        groomer.setNapChanceForTests(0.0F);
        groomer.setGroomChanceForTests(1.0F);
        holder.setGroomChanceForTests(1.0F);

        float curiosity = groomer.curiosity();
        float restlessness = groomer.restlessness();
        float boldness = groomer.boldness();
        helper.assertTrue(curiosity >= 0.0F && curiosity <= 1.0F && restlessness >= 0.0F && restlessness <= 1.0F
                && boldness >= 0.0F && boldness <= 1.0F, "a personality trait is out of 0 to 1");
        helper.assertTrue(groomer.curiosity() == curiosity && groomer.boldness() == boldness, "its personality changed when asked again");
        CompoundTag saved = groomer.saveWithoutId(new CompoundTag());
        MatabeleEntity loaded = SavannaEntities.MATABELE_MINOR.get().create(helper.getLevel());
        loaded.load(saved);
        helper.assertTrue(loaded.curiosity() == curiosity && loaded.restlessness() == restlessness && loaded.boldness() == boldness,
                "its personality was not saved");

        int[] groomedTicks = {0, 0};   // this cleaning so far; the longest finished one
        helper.onEachTick(() -> {
            if (holder.getActivity() != AbstractAntEntity.ACTIVITY_NONE) {
                helper.fail("an ant holding a load started cleaning its antennae");
            }
            if (groomer.getActivity() != AbstractAntEntity.ACTIVITY_NONE) {
                groomedTicks[0]++;
                if (groomedTicks[0] > AbstractAntEntity.GROOM_BOTH_TICKS + 20) {
                    helper.fail("the cleaning ant went on cleaning for " + groomedTicks[0] + " ticks");
                }
            } else if (groomedTicks[0] > 0) {
                groomedTicks[1] = Math.max(groomedTicks[1], groomedTicks[0]);
                groomedTicks[0] = 0;
            }
            if (holder.isAsleep()) {
                helper.fail("an ant holding a load fell asleep");
            }
        });
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(sleeper.isAsleep(), "the idle ant has not fallen asleep"))
                .thenExecute(() -> sleeper.hurt(helper.getLevel().damageSources().generic(), 0.1F))
                .thenWaitUntil(() -> helper.assertFalse(sleeper.isAsleep(), "the hurt ant sleeps on"))
                .thenWaitUntil(() -> helper.assertTrue(groomedTicks[1] >= AbstractAntEntity.GROOM_ONE_TICKS,
                        "the idle ant has not cleaned an antenna and stood again (" + groomedTicks[0] + " ticks cleaning)"))
                .thenSucceed();
    }

    /**
     * The passage of {@code /antcolonies legsin} (docs/plans/half-tunnels.md, piece 1): the bodies of a 15 mm Matabele and
     * the biggest really go through a passage 8 pixels wide and 8 tall, there and back, past each other, touching nothing.
     */
    @GameTest(template = "arena", timeoutTicks = 2400)
    public static void bigMatabeleWalkAPassageEightPixelsWide(GameTestHelper helper) {
        BlockPos middle = helper.absolutePos(new BlockPos(MIDDLE, SURFACE, MIDDLE));
        List<MatabeleEntity> ants = NarrowPassage.build(helper.getLevel(), middle, Direction.SOUTH);
        // What the legs-in walk sees of the real stairs and glass: 4 pixels to each side; and what looking costs.
        SideRoom room = new SideRoom();
        MatabeleEntity first = ants.get(0);
        Matrix4f body = new Matrix4f().translation(0.5F, 0.5F, 0.25F).rotateY((float) Math.PI / 2.0F).scale(0.336F);
        long best = Long.MAX_VALUE;
        for (int round = 0; round < 20; round++) {
            long start = System.nanoTime();
            for (int i = 0; i < 2000; i++) {
                room.gather(helper.getLevel(), first, middle, body, 0.3, 1.2, 2.4);
            }
            best = Math.min(best, (System.nanoTime() - start) / 2000);
        }
        com.antcolonies.ColonyFrameworkMod.LOGGER.info("[legs-in] looking at the blocks beside one insect: {} ns", best);
        helper.assertTrue(room.look(body, 0.3, 0.0, 0.8) && Math.abs(room.left * 16.0 - 4.0) < 0.01 && Math.abs(room.right * 16.0 - 4.0) < 0.01,
                "the passage is not 8 pixels wide to the legs: " + room.left * 16.0 + " and " + room.right * 16.0);
        AABB inside = new AABB(middle).inflate(0.5, 0.0, 0.0);
        int[] ticksInside = new int[2];
        int[] together = new int[1];
        helper.onEachTick(() -> {
            together[0] += inside.contains(ants.get(0).position()) && inside.contains(ants.get(1).position()) ? 1 : 0;
            for (int i = 0; i < 2; i++) {
                MatabeleEntity ant = ants.get(i);
                if (inside.contains(ant.position())) {
                    ticksInside[i]++;
                    helper.assertTrue(helper.getLevel().noCollision(ant, ant.getBoundingBox()), "a body is in the wall");
                    helper.assertTrue(Math.abs(ant.getY() - middle.getY() - 0.5) < 0.01, "a body is not on the passage's floor: " + ant.position());
                }
            }
        });
        helper.succeedWhen(() -> {
            for (int i = 0; i < 2; i++) {
                helper.assertTrue(NarrowPassage.turnsOf(ants.get(i)) >= 3 && ticksInside[i] > 20, "ant " + i + " has not walked through and back: "
                        + NarrowPassage.turnsOf(ants.get(i)) + " turns, " + ticksInside[i] + " ticks inside, at " + ants.get(i).position().subtract(net.minecraft.world.phys.Vec3.atBottomCenterOf(middle)));
            }
            helper.assertTrue(together[0] > 0, "the two were never in the passage together");
            com.antcolonies.ColonyFrameworkMod.LOGGER.info("[legs-in] three times through in {} ticks, {} ticks inside, {} together",
                    helper.getTick(), ticksInside[0], together[0]);
            ants.forEach(net.minecraft.world.entity.Entity::discard);
        });
    }
}
