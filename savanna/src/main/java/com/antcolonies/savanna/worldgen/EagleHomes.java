package com.antcolonies.savanna.worldgen;

import com.antcolonies.savanna.animal.MartialEagleEntity;
import com.antcolonies.savanna.registry.SavannaEntities;

import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

/**
 * New land's martial eagles (2026-11-29, {@code docs/plans/martial-eagle-game.md}; the land plan's big-animal way,
 * {@code docs/plans/land-animal-homes.md}: laid with the land, kept for good, never from the spawner): one giant tree in
 * {@link #ONE_IN} (a dice roll from its foot) gets an eagle, laid with the tree in the chunk that holds its foot,
 * {@link #ABOVE} blocks over the foot in the air: it finds its perch on the tree's crown itself (it soars by day and comes
 * home to it to roost). Giant trees are about every 96 blocks, so an eagle about every 190 blocks of big savanna. My picks.
 */
public final class EagleHomes {
    static final int ONE_IN = 4;
    static final int ABOVE = 40;
    private static final long EAGLE_DICE = 0x2545F4914F6CDD1DL;

    private EagleHomes() {
    }

    /** Whether the giant tree with this foot has an eagle. */
    public static boolean hasEagle(BlockPos foot) {
        return RandomSource.create(foot.asLong() ^ EAGLE_DICE).nextInt(ONE_IN) == 0;
    }

    /** Lays its eagle, if it has one, when the chunk being made ({@code box}) holds the tree's foot. */
    static void lay(WorldGenLevel level, BlockPos foot, BoundingBox box) {
        if (!box.isInside(foot.getX(), box.minY(), foot.getZ()) || !hasEagle(foot)) {
            return;
        }
        MartialEagleEntity eagle = SavannaEntities.MARTIAL_EAGLE.get().create(level.getLevel());
        if (eagle == null) {
            return;
        }
        BlockPos at = foot.above(ABOVE);
        eagle.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, level.getRandom().nextFloat() * 360.0F, 0.0F);
        eagle.finalizeSpawn(level, level.getCurrentDifficultyAt(at), MobSpawnType.CHUNK_GENERATION, null);
        eagle.homeForTests(foot, null);
        eagle.setNoGravity(true);
        level.addFreshEntity(eagle);
    }
}
