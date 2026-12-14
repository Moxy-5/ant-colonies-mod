package com.antcolonies.savanna.worldgen;

import com.antcolonies.savanna.block.bone.BuffaloRibcageBlock;
import com.antcolonies.savanna.block.bone.BuffaloSkullBlock;
import com.antcolonies.savanna.registry.BoneBlocks;
import com.antcolonies.savanna.registry.GroundBlocks;
import com.mojang.serialization.Codec;

import java.util.ArrayList;
import java.util.List;

import org.jetbrains.annotations.Nullable;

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
 * Old bones lying about the deadwood flats ({@code docs/plans/deadwood-flats.md}, step 3 and "Fuller flats"), away from the
 * dried pans (whose own bones {@link DriedPan} lays): something to about one chunk in ten. Most of it lies by a boulder or
 * a dead tree, where the last shade was (the user, 2026-12-13: "died seeking the last shade"): a whole buffalo, its ribs half
 * gone into the dust with the skull by them, a skull. Out on the open pan it is mostly a few loose bones. On the flats' own
 * bare ground only, never on the last gold grass. Laid after the boulders, so that it finds them.
 */
public class BonesFeature extends Feature<NoneFeatureConfiguration> {
    /** The pieces a buffalo leaves ({@link BoneBlocks}). */
    public enum Piece {
        FRONT, REAR, BURIED, SKULL, SKULL_AND_JAW, LOOSE
    }

    /** What lies at a find. */
    public enum Find {
        CARCASS, BURIED, SKULL, LOOSE
    }

    /** One chunk in this many holds something, where a boulder or a dead tree stands in it and where none does (my picks). */
    static final int SHADED_ONE_IN = 13, OPEN_ONE_IN = 18;
    /** Of twenty finds by a rock or a tree, and out in the open, how many are of each kind ({@link Find}'s order). */
    static final int[] SHADED = {3, 4, 5, 8}, OPEN = {1, 2, 5, 12};
    /** So near a rock or dead wood counts as by it, in blocks. */
    static final int SHADE = 2;
    /** So many blocks inside the flats, as the whole dead trees. */
    static final double FIRST = DeadForest.WHOLE;
    private static final int TRIES = 40;

    public BonesFeature(Codec<NoneFeatureConfiguration> codec) {
        super(codec);
    }

    @Override
    public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> context) {
        WorldGenLevel level = context.level();
        int x0 = context.origin().getX() & ~15, z0 = context.origin().getZ() & ~15;
        return lay(level, context.random(), x0, z0, Drylands.Corners.intoFlats(level.getLevel().getChunkSource().randomState().sampler(), x0, z0)) != null;
    }

    /** What one chunk of the flats is given, by the dice and what stands in it (the command's and the tests' way in too); null: nothing. */
    public static @Nullable Find lay(WorldGenLevel level, RandomSource random, int x0, int z0, Drylands.Corners intoFlats) {
        double roll = random.nextDouble();
        if (roll >= 1.0 / SHADED_ONE_IN || intoFlats.most() < FIRST) {
            return null; // (the dice first: most chunks need no look round)
        }
        List<BlockPos> shaded = shaded(level, x0, z0);
        if (shaded.isEmpty() && roll >= 1.0 / OPEN_ONE_IN) {
            return null;
        }
        Find find = find(random.nextInt(20), shaded.isEmpty() ? OPEN : SHADED);
        for (int i = 0; i < TRIES; i++) {
            int x = x0 + random.nextInt(16), z = z0 + random.nextInt(16);
            if (!shaded.isEmpty()) {
                BlockPos by = shaded.get(random.nextInt(shaded.size()));
                x = by.getX();
                z = by.getZ();
            }
            if (intoFlats.at(x - x0, z - z0) < FIRST) {
                continue;
            }
            List<DriedPan.Bone> bones = switch (find) {
                case CARCASS -> carcass(random, x, z);
                case BURIED -> carcass(random, x, z).stream().filter(b -> b.piece() != Piece.REAR) // (its hips are gone, or under the dust)
                        .map(b -> b.piece() == Piece.FRONT ? new DriedPan.Bone(b.x(), b.z(), Piece.BURIED, b.head()) : b).toList();
                case SKULL -> List.of(new DriedPan.Bone(x, z, random.nextInt(3) == 0 ? Piece.SKULL_AND_JAW : Piece.SKULL, Direction.from2DDataValue(random.nextInt(4))));
                case LOOSE -> List.of(new DriedPan.Bone(x, z, Piece.LOOSE, Direction.NORTH));
            };
            if (level(level, bones, x0, z0)) {
                bones.forEach(b -> put(level, b.x(), b.z(), b.piece(), b.head()));
                if (find == Find.CARCASS || find == Find.BURIED) {
                    com.antcolonies.savanna.SavannaMod.LOGGER.info("[world pans] {} on the flats at {}, {}, {}", find == Find.CARCASS ? "a whole skeleton" : "buried ribs", x, z,
                            shaded.isEmpty() ? "in the open" : "by a rock or a dead tree");
                }
                return find;
            }
        }
        return null;
    }

    /** The command's way in: a chunk's bones and old wood ({@link OldWoodFeature}), the same each time; whether it got any. */
    public static boolean byCommand(WorldGenLevel level, int cx, int cz, Drylands.Corners intoFlats) {
        RandomSource random = RandomSource.create(level.getSeed() ^ cx * 341873128712L ^ cz * 132897987541L ^ 0x626F6E6573L);
        boolean bones = lay(level, random, cx << 4, cz << 4, intoFlats) != null;
        return OldWoodFeature.lay(level, random, cx << 4, cz << 4, intoFlats) > 0 || bones;
    }

    private static Find find(int roll, int[] of) {
        for (Find f : Find.values()) {
            if ((roll -= of[f.ordinal()]) < 0) {
                return f;
            }
        }
        return Find.LOOSE;
    }

    /**
     * A whole buffalo's bones with its ribs at a column: its hips behind them, its skull before them, or in one of three
     * dragged a little way off with the jaw beside it. Always in that order.
     */
    static List<DriedPan.Bone> carcass(RandomSource random, int x, int z) {
        Direction head = Direction.from2DDataValue(random.nextInt(4)), side = random.nextBoolean() ? head.getClockWise() : head.getCounterClockWise();
        int off = random.nextInt(3) == 0 ? 1 + random.nextInt(2) : 0, far = off == 0 ? 1 : 2, aside = off == 2 ? 1 : 0;
        return List.of(new DriedPan.Bone(x, z, Piece.FRONT, head), new DriedPan.Bone(x - head.getStepX(), z - head.getStepZ(), Piece.REAR, head),
                new DriedPan.Bone(x + far * head.getStepX() + aside * side.getStepX(), z + far * head.getStepZ() + aside * side.getStepZ(),
                        off == 0 ? Piece.SKULL : Piece.SKULL_AND_JAW, off == 2 ? side : head));
    }

    /** The chunk's bare columns within {@link #SHADE} blocks of a boulder or dead wood standing in it (a neighbour's may not be there yet). */
    private static List<BlockPos> shaded(WorldGenLevel level, int x0, int z0) {
        Cover cover = Cover.read(level, x0, z0, 0);
        List<BlockPos> out = new ArrayList<>();
        for (int x = x0; x < x0 + 16; x++) {
            for (int z = z0; z < z0 + 16; z++) {
                if (!cover.stands(x, z) && cover.off(x, z, SHADE) <= SHADE) {
                    out.add(new BlockPos(x, 0, z));
                }
            }
        }
        return out;
    }

    /** Whether all of these can lie: in this chunk, on the flats' bare ground, at one height, nothing there yet. */
    private static boolean level(WorldGenLevel level, List<DriedPan.Bone> bones, int x0, int z0) {
        int height = Integer.MIN_VALUE;
        for (DriedPan.Bone b : bones) {
            int ground = b.x() >> 4 == x0 >> 4 && b.z() >> 4 == z0 >> 4 ? bare(level, b.x(), b.z()) : Integer.MIN_VALUE;
            if (ground == Integer.MIN_VALUE || height != Integer.MIN_VALUE && ground != height) {
                return false;
            }
            height = ground;
        }
        return true;
    }

    /** The height of the flats' bare ground in a column with nothing on it; {@link Integer#MIN_VALUE} if something else is there. */
    static int bare(WorldGenLevel level, int x, int z) {
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
        int ground = DryGroundFeature.grassTop(level, at, x, z);
        return ground != Integer.MIN_VALUE && GroundBlocks.onFlats(level.getBlockState(at.set(x, ground, z))) && DriedPan.open(level.getBlockState(at.set(x, ground + 1, z)))
                ? ground : Integer.MIN_VALUE;
    }

    /** Puts a piece down on the flats' bare ground in a column, if that is what lies there with nothing on it. */
    public static boolean put(WorldGenLevel level, int x, int z, Piece piece, Direction head) {
        int ground = bare(level, x, z);
        return ground != Integer.MIN_VALUE && level.setBlock(new BlockPos(x, ground + 1, z), state(piece, head), Block.UPDATE_CLIENTS);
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
