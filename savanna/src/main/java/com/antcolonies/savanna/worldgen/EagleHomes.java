package com.antcolonies.savanna.worldgen;

import com.antcolonies.savanna.animal.MartialEagleEntity;
import com.antcolonies.savanna.registry.SavannaEntities;

import java.util.function.Consumer;

import javax.annotation.Nullable;

import com.antcolonies.animal.Sex;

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
 * home to it to roost). Giant trees are one to every 4 by 4 chunks, about every 64 blocks ({@code big_savanna_trees.json}),
 * so an eagle tree is about every 128 blocks of big savanna, less those lying dead and the savannas too small to live in.
 * My picks. Since 2026-11-30 a tree with a nest has a pair, and most have one: about 10 to 15 eagles in a player's loaded
 * land (worked out in review R13-26, not measured).
 */
public final class EagleHomes {
    static final int ONE_IN = 4;
    static final int ABOVE = 40;
    private static final long EAGLE_DICE = 0x2545F4914F6CDD1DL;

    private EagleHomes() {
    }

    /** Whether the giant tree with this foot has an eagle, at a land's usual share. */
    public static boolean hasEagle(BlockPos foot) {
        return hasEagle(foot, 1);
    }

    /** The same at a land's share ({@code animal/LandShares}): one tree in {@link #ONE_IN} times that (2: one in two). */
    static boolean hasEagle(BlockPos foot, float share) {
        return RandomSource.create(foot.asLong() ^ EAGLE_DICE).nextFloat() < share / ONE_IN;
    }

    /** Whether the giant tree of new land with this foot has an eagle, by the land it stands in. */
    static boolean hasEagle(WorldGenLevel level, BlockPos foot) {
        return hasEagle(foot, com.antcolonies.savanna.animal.LandShares.atTree(SavannaEntities.MARTIAL_EAGLE.get(), level.getLevel(), foot));
    }

    /**
     * Lays its eagles, if it has any, when the chunk being made ({@code box}) holds the tree's foot: a pair, a male and a
     * female, when the tree has a nest ({@link EagleNests}, 2026-11-30), else one; a pair whose nest holds an egg or a
     * chick has bred (its wait till the next starts). Both are made, paired and set before either is added: in world
     * making the land saves an eagle the moment it is added (review R13-1, 2026-12-03: added first, the pair never knew
     * its mate and never laid).
     */
    static void lay(WorldGenLevel level, BlockPos foot, BoundingBox box, @Nullable BlockPos nest) {
        lay(level, foot, box, nest, level::addFreshEntity);
    }

    /** {@link #lay} with the eagles handed to {@code add} as the land would take them (tests: saved as they are added). */
    public static void layForTests(WorldGenLevel level, BlockPos foot, BoundingBox box, @Nullable BlockPos nest,
            Consumer<MartialEagleEntity> add) {
        lay(level, foot, box, nest, add);
    }

    private static void lay(WorldGenLevel level, BlockPos foot, BoundingBox box, @Nullable BlockPos nest, Consumer<MartialEagleEntity> add) {
        if (!box.isInside(foot.getX(), box.minY(), foot.getZ()) || !hasEagle(level, foot)) {
            return;
        }
        if (nest == null) {
            MartialEagleEntity one = eagle(level, foot, null, null, 0.0);
            if (one != null) {
                add.accept(one);
            }
            return;
        }
        MartialEagleEntity male = eagle(level, foot, nest, Sex.MALE, 0.0), female = eagle(level, foot, nest, Sex.FEMALE, Math.PI);
        if (male == null || female == null) {
            return;
        }
        male.pairWith(female);
        if (bred(foot)) {
            male.life().bred();
            female.life().bred();
        }
        add.accept(male);
        add.accept(female);
    }

    /** Whether new land's pair at this tree has bred: its nest holds an egg or a chick. */
    private static boolean bred(BlockPos foot) {
        return EagleNests.holds(foot) != EagleNests.Holds.NOTHING;
    }

    /** {@link #bred} (tests). */
    public static boolean bredForTests(BlockPos foot) {
        return bred(foot);
    }

    /** An eagle made and set at the tree (not yet added to the land). */
    @Nullable
    private static MartialEagleEntity eagle(WorldGenLevel level, BlockPos foot, @Nullable BlockPos nest, @Nullable Sex sex, double side) {
        MartialEagleEntity eagle = SavannaEntities.MARTIAL_EAGLE.get().create(level.getLevel());
        if (eagle == null) {
            return null;
        }
        BlockPos at = foot.above(ABOVE);
        eagle.moveTo(at.getX() + 0.5 + Math.cos(side) * 4.0, at.getY(), at.getZ() + 0.5 + Math.sin(side) * 4.0,
                level.getRandom().nextFloat() * 360.0F, 0.0F);
        eagle.finalizeSpawn(level, level.getCurrentDifficultyAt(at), MobSpawnType.CHUNK_GENERATION, null);
        if (sex != null) {
            eagle.life().setUp(false, sex, level.getRandom());
        }
        eagle.homeForTests(foot, null);
        eagle.nestForTests(nest);
        eagle.setNoGravity(true);
        return eagle;
    }
}
