package com.antcolonies.savanna.block.bush;

import com.antcolonies.savanna.block.plant.WoodlandBushBlock;

import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * Where small insects hide in a bush by day (2026-12-09, the user: "lets make it so crickets hide in bushes during the day
 * with a maximum of 3 per bush"). A grown bush that is alive (the raisin bush, the woodland bush, the natal plum, the kei
 * apple, the popcorn cassia; a burned one hides nothing) has {@link #PLACES} places on the ground under its crown, round
 * the foot of its stems; an insect that hides in bushes ({@code SmallCreature.hidesInBushes}) walks in under it to a
 * free one. A bush's blocks have nothing to bump into, so such an insect's routes go through them
 * ({@link #bushBlock}); every other animal's still go round.
 * <p>
 * Fun first, inspired by real armored crickets and katydids sheltering in shrubs by day; every number my pick.
 */
public final class BushHides {
    /** Places in one bush (the user's three). */
    public static final int PLACES = 3;
    /**
     * How far each place is from the bush's middle (blocks): a third of a turn apart, 0.78 blocks between two crickets'
     * middles (a cricket is 0.32 long), all inside the root block, so under the crown's thickest part; the stems rise
     * steeply from within 2 px of the middle, at 7 px out they are over 9 px up, the cricket 3 px tall.
     */
    static final double OUT = 0.45;

    private BushHides() {
    }

    /** Whether this is one of a bush's blocks that are walls to routes (its root block or a guard). */
    public static boolean bushBlock(BlockState s) {
        Block b = s.getBlock();
        return b instanceof RaisinBushBlock || b instanceof WoodlandBushBlock || b instanceof PlantGuardBlock g && g.walls();
    }

    /** Whether the bush whose root block this is hides insects now: grown and alive (not burned). */
    public static boolean shelters(BlockState root) {
        return root.getBlock() instanceof RaisinBushBlock && RaisinBushBlock.living(root)
                || root.getBlock() instanceof WoodlandBushBlock bush && bush.living(root);
    }

    /** The bush's place i (0 to {@link #PLACES} - 1), on the ground under it; turned by where the bush stands, so bushes differ. */
    public static Vec3 place(BlockPos root, int i) {
        double a = (Math.floorMod(Mth.getSeed(root), 360L) + i * 360.0 / PLACES) * Mth.DEG_TO_RAD;
        return new Vec3(root.getX() + 0.5 + OUT * Math.cos(a), root.getY(), root.getZ() + 0.5 + OUT * Math.sin(a));
    }
}
