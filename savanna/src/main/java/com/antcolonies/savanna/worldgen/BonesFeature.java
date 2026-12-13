package com.antcolonies.savanna.worldgen;

import com.antcolonies.savanna.block.bone.BuffaloRibcageBlock;
import com.antcolonies.savanna.block.bone.BuffaloSkullBlock;
import com.antcolonies.savanna.registry.BoneBlocks;
import com.antcolonies.savanna.registry.GroundBlocks;
import com.mojang.serialization.Codec;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;

/**
 * Old bones lying about the deadwood flats ({@code docs/plans/deadwood-flats.md}, step 3), away from the dried pans (whose
 * own bones {@link DriedPan} lays): something to one chunk in {@link #ONE_IN}, mostly a few loose bones, now and then a lone
 * skull, the rarest a rib cage half gone into the dust. On the flats' own bare ground only, never on the last gold grass.
 */
public class BonesFeature extends Feature<NoneFeatureConfiguration> {
    /** The pieces a buffalo leaves ({@link BoneBlocks}). */
    public enum Piece {
        FRONT, REAR, BURIED, SKULL, SKULL_AND_JAW, LOOSE
    }

    /** One chunk in this many holds something: one to about 70 by 70 blocks (my pick). */
    static final int ONE_IN = 20;
    /** Of twenty finds, how many are loose bones, and how many a skull (the rest: buried ribs). */
    static final int LOOSE = 13, SKULLS = 5;
    /** So many blocks inside the flats, as the whole dead trees. */
    static final double FIRST = DeadGroves.WHOLE;

    public BonesFeature(Codec<NoneFeatureConfiguration> codec) {
        super(codec);
    }

    @Override
    public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> context) {
        WorldGenLevel level = context.level();
        RandomSource random = context.random();
        if (random.nextInt(ONE_IN) > 0) {
            return false;
        }
        int x = (context.origin().getX() & ~15) + random.nextInt(16), z = (context.origin().getZ() & ~15) + random.nextInt(16), roll = random.nextInt(20);
        Piece piece = roll < LOOSE ? Piece.LOOSE : roll >= LOOSE + SKULLS ? Piece.BURIED : random.nextInt(3) == 0 ? Piece.SKULL_AND_JAW : Piece.SKULL;
        Direction head = Direction.from2DDataValue(random.nextInt(4));
        return Drylands.intoFlats(level.getLevel().getChunkSource().randomState().sampler(), x, z) >= FIRST && put(level, x, z, piece, head);
    }

    /** Puts a piece down on the flats' bare ground in a column, if that is what lies there with nothing on it. */
    public static boolean put(WorldGenLevel level, int x, int z, Piece piece, Direction head) {
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
        int ground = DryGroundFeature.grassTop(level, at, x, z);
        if (ground == Integer.MIN_VALUE || !GroundBlocks.onFlats(level.getBlockState(at.set(x, ground, z)))
                || !DriedPan.open(level.getBlockState(at.set(x, ground + 1, z)))) {
            return false;
        }
        return level.setBlock(at, state(piece, head), Block.UPDATE_CLIENTS);
    }

    /** A piece's block, its head end (a skull's nose) pointing this way. */
    public static BlockState state(Piece piece, Direction head) {
        return switch (piece) {
            case FRONT -> BuffaloRibcageBlock.lying(BoneBlocks.BUFFALO_RIBCAGE.get().defaultBlockState(), BuffaloRibcageBlock.Part.FRONT, head);
            case REAR -> BuffaloRibcageBlock.lying(BoneBlocks.BUFFALO_RIBCAGE.get().defaultBlockState(), BuffaloRibcageBlock.Part.REAR, head);
            case BURIED -> BuffaloRibcageBlock.lying(BoneBlocks.BUFFALO_RIBCAGE.get().defaultBlockState(), BuffaloRibcageBlock.Part.BURIED, head);
            case SKULL, SKULL_AND_JAW -> BuffaloSkullBlock.looking(BoneBlocks.BUFFALO_SKULL.get().defaultBlockState(), head)
                    .setValue(BuffaloSkullBlock.JAW, piece == Piece.SKULL_AND_JAW);
            case LOOSE -> BoneBlocks.SAVANNA_BONES_SCATTER.get().defaultBlockState();
        };
    }
}
