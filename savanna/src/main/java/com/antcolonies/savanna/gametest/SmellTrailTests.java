package com.antcolonies.savanna.gametest;

import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.driver.trail.PlainAnts;
import com.antcolonies.savanna.driver.trail.SmellTrail;
import com.antcolonies.savanna.driver.trail.SmellTrails;
import com.antcolonies.savanna.entity.DriverAntEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/** The driver ants' trail of smell (docs/plans/driver-ants-behaviour.md, step 1). */
@GameTestHolder(SavannaMod.MODID)
@PrefixGameTestTemplate(false)
public class SmellTrailTests {
    private static final int LONG_ENOUGH = 8;
    /** In the middle of the arena (65 blocks wide), so that nobody comes to its walls. */
    private static final BlockPos HOME = new BlockPos(32, 1, 32);
    /** The ring of wall stands this far from home. */
    private static final int RING = 3;

    private static SmellTrail trail(GameTestHelper helper, UUID id) {
        return SmellTrails.get(helper.getLevel()).trail(helper.getLevel(), id);
    }

    private static void ground(GameTestHelper helper) {
        for (int x = 4; x < 61; x++) {
            for (int z = 4; z < 61; z++) {
                helper.setBlock(x, 0, z, Blocks.DIRT);
            }
        }
    }

    /**
     * From nothing but a spot on the ground twelve ants make a trail and walk it out and home; a ring of wall with one
     * gap is put round home, so that every trail is cut, and they find a way past and go on walking out and home. Nobody is left standing somewhere for good.
     */
    @GameTest(template = "arena", timeoutTicks = 12000, skyAccess = true)
    public static void driverAntsMakeATrailAndFindItAgainPastAWall(GameTestHelper helper) {
        ground(helper);
        BlockPos home = helper.absolutePos(HOME);
        List<DriverAntEntity> ants = PlainAnts.make(helper.getLevel(), home, 12);
        UUID id = ants.getFirst().trail();
        Set<UUID> out = new HashSet<>(), back = new HashSet<>();
        int[] wallAt = {0};
        boolean[] building = {false};
        helper.onEachTick(() -> {
            for (DriverAntEntity ant : ants) {
                double far = Math.sqrt(ant.blockPosition().distSqr(home));
                if (far >= 6.0) {
                    out.add(ant.getUUID());
                } else if (far <= 1.5 && out.contains(ant.getUUID())) {
                    back.add(ant.getUUID());
                }
            }
            building[0] |= back.size() >= 6 && trail(helper, id).longest() >= LONG_ENOUGH;
            if (wallAt[0] == 0 && building[0]) {
                boolean whole = true;
                for (BlockPos at : BlockPos.betweenClosed(HOME.offset(-RING, 0, -RING), HOME.offset(RING, 2, RING))) {
                    int x = Math.abs(at.getX() - HOME.getX()), z = Math.abs(at.getZ() - HOME.getZ());
                    if (Math.max(x, z) == RING && !(at.getX() == HOME.getX() - RING && z == 0)) {
                        if (helper.getLevel().getEntitiesOfClass(DriverAntEntity.class, new net.minecraft.world.phys.AABB(helper.absolutePos(at))).isEmpty()) {
                            helper.setBlock(at, Blocks.STONE);
                        } else {
                            whole = false; // (an ant is in the way: this one a moment later)
                        }
                    }
                }
                if (!whole) {
                    return;
                }
                wallAt[0] = (int) helper.getTick();
                out.clear();
                back.clear();
            }
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(wallAt[0] > 0, "no trail yet: " + trail(helper, id).longest() + " long, " + out.size() + " went out, " + back.size() + " came home");
            helper.assertTrue(back.size() == ants.size(), "past the wall only " + out.size() + " went out and " + back.size() + " came home since tick " + wallAt[0] + "; not home: "
                    + ants.stream().filter(ant -> !back.contains(ant.getUUID())).map(ant -> ant.blockPosition().subtract(home).toShortString() + " " + ant.acts()).toList());
        });
    }

    /** An ant and her trail are written down and read back: she still knows it, and it leads home as before. */
    @GameTest(template = "arena", timeoutTicks = 2000, skyAccess = true)
    public static void aDriverAntsTrailIsKeptOverASave(GameTestHelper helper) {
        ground(helper);
        List<DriverAntEntity> ants = PlainAnts.make(helper.getLevel(), helper.absolutePos(HOME), 4);
        UUID id = ants.getFirst().trail();
        boolean[] done = {false};
        helper.succeedWhen(() -> {
            int longest = trail(helper, id).longest();
            helper.assertTrue(longest >= LONG_ENOUGH, "only " + longest + " long");
            if (!done[0]) {
                CompoundTag saved = new CompoundTag();
                helper.assertTrue(ants.getFirst().saveAsPassenger(saved), "she is not saved");
                Entity again = EntityType.create(saved, helper.getLevel()).orElseThrow();
                helper.assertTrue(again instanceof DriverAntEntity ant && id.equals(ant.trail()), "she forgot her trail");
                SmellTrail read = SmellTrails.readBackForTests(helper.getLevel(), id);
                helper.assertTrue(read != null && Math.abs(read.longest() - longest) <= 2 && Math.abs(read.size() - trail(helper, id).size()) <= 4, "the trail came back "
                        + (read == null ? "not at all" : read.longest() + " long instead of " + longest));
                done[0] = true;
            }
        });
    }

    /** Nobody walked for a long time and all smell is gone: an ant who was far out still comes home. */
    @GameTest(template = "arena", timeoutTicks = 1600, skyAccess = true)
    public static void aDriverAntFarOutWithNoSmellLeftComesHome(GameTestHelper helper) {
        ground(helper);
        BlockPos home = helper.absolutePos(HOME), out = helper.absolutePos(HOME.offset(22, 0, 0));
        DriverAntEntity ant = PlainAnts.make(helper.getLevel(), home, 1).getFirst();
        ant.moveTo(out.getX() + 0.5, out.getY(), out.getZ() + 0.5, 90.0F, 0.0F);
        boolean[] strayed = {false};
        helper.onEachTick(() -> strayed[0] |= ant.strays());
        helper.succeedWhen(() -> helper.assertTrue(!strayed[0] && ant.blockPosition().closerThan(home, 2.0), (strayed[0] ? "she gave up on the way, and " : "") + "she is at " + helper.relativePos(ant.blockPosition()).toShortString()));
    }
}
