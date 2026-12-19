package com.antcolonies.savanna.worldgen.kopje;

import com.antcolonies.savanna.block.kopje.CaveRootBlock;
import com.antcolonies.savanna.block.kopje.RockArtBlock;
import com.antcolonies.savanna.block.kopje.RockGongBlock;
import com.antcolonies.savanna.registry.GroundBlocks;
import com.antcolonies.savanna.registry.KopjeBlocks;
import com.antcolonies.savanna.tree.steppe.FigRoots;
import com.antcolonies.savanna.worldgen.DryGround;
import com.antcolonies.savanna.worldgen.DryGroundFeature;
import com.antcolonies.savanna.worldgen.TreePlacer;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.WallBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.block.state.properties.WallSide;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

/**
 * Puts a kopje ({@link Kopje}) into a world, in Minecraft's own stone (Neon's palette A): its rock, its roots going on down into the land so
 * none floats, its rain pools wet or dry, and the ground round its foot, flat granite first, then small stones and the turf the rain
 * running off it feeds (the page's {@code addSteppeGround}).
 */
public final class KopjePlacer {
    /** How deep its rock goes on under its foot, and how far at most where the land falls away. */
    static final int ROOT = 3, ROOT_MOST = 8;
    private static final Direction[] WAYS = {Direction.NORTH, Direction.SOUTH, Direction.EAST, Direction.WEST};

    private KopjePlacer() {
    }

    /** The box it may put blocks in, its middle column's corner and its lowest rock at {@code foot}. */
    public static BoundingBox box(Kopje k, BlockPos foot) {
        int more = k.grotto == null ? 0 : APRON; // (the land levelled before its mouth)
        return new BoundingBox(foot.getX() - k.half - more, foot.getY() - ROOT_MOST, foot.getZ() - k.half - more, foot.getX() + k.half - 1 + more, foot.getY() + k.tall, foot.getZ() + k.half - 1 + more);
    }

    /** Puts in the part of it inside {@code box}; how many blocks of rock. {@code ground}: the first free height of a column. */
    public static int put(WorldGenLevel level, Kopje k, BlockPos foot, BoundingBox box, TreePlacer.Ground ground, boolean wet, int flags) {
        int x0 = Math.max(box.minX(), foot.getX() - k.half), x1 = Math.min(box.maxX(), foot.getX() + k.half - 1);
        int z0 = Math.max(box.minZ(), foot.getZ() - k.half), z1 = Math.min(box.maxZ(), foot.getZ() + k.half - 1);
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
        int set = 0;
        for (int wx = x0; wx <= x1; wx++) {
            for (int wz = z0; wz <= z1; wz++) {
                int x = wx - foot.getX(), z = wz - foot.getZ();
                Grotto g = k.grotto;
                boolean floor = g != null && g.floor(x, z);
                if (!floor) {
                    lay(level, at, k, x, z, wx, ground.freeY(wx, wz), wz);
                }
                for (int y = 0; y < k.tall; y++) {
                    if (k.at(x, y, z) != KopjeShape.AIR) {
                        BlockState state = k.at(x, y + 1, z) == KopjeShape.WATER ? GroundBlocks.ROCK_POOL.get().defaultBlockState() : state(k, x, y, z, wet);
                        level.setBlock(at.set(wx, foot.getY() + y, wz), state, flags);
                        set++;
                    } else if (g != null && g.hollow(x, y, z) && !level.getBlockState(at.set(wx, foot.getY() + y, wz)).isAir()) {
                        level.setBlock(at, Blocks.AIR.defaultBlockState(), flags); // (the land may rise into its chamber)
                    }
                }
                int rooted = 1;
                if (floor) { // its floor of trodden mud, its seep pool sunk a block into it
                    boolean pool = g.pool(x, z) && holds(k, x, z);
                    level.setBlock(at.set(wx, foot.getY() - 1, wz), pool ? Blocks.WATER.defaultBlockState() : Blocks.PACKED_MUD.defaultBlockState(), flags);
                    rooted = 2;
                    if (pool) {
                        level.setBlock(at.set(wx, foot.getY() - 2, wz), Blocks.TUFF.defaultBlockState(), flags);
                        rooted = 3;
                    }
                }
                if (k.at(x, 0, z) != KopjeShape.AIR || floor) {
                    for (int down = rooted; down <= ROOT_MOST; down++) {
                        at.set(wx, foot.getY() - down, wz);
                        if (down > ROOT && level.getBlockState(at).isSolidRender(level, at)) {
                            break;
                        }
                        level.setBlock(at, Blocks.DRIPSTONE_BLOCK.defaultBlockState(), flags);
                    }
                }
            }
        }
        for (KopjeTrees.Planted tree : k.trees()) { // a fig's pocket of grit and its roots; the trees themselves are the tree book's
            for (BlockPos soil : tree.soil()) {
                if (box.isInside(at.setWithOffset(foot, soil))) {
                    level.setBlock(at, GroundBlocks.STEPPE_GRIT.get().defaultBlockState(), flags);
                }
            }
            if (!tree.roots().isEmpty()) {
                TreePlacer.place(level, FigRoots.ROOTS.placed(tree.roots()), foot.offset(tree.x(), tree.y(), tree.z()), box, flags);
            }
        }
        if (k.grotto != null) {
            apron(level, k, foot, box, at, flags);
        }
        for (KopjeThings.Thing thing : k.things()) {
            if (box.isInside(at.setWithOffset(foot, thing.x(), thing.y(), thing.z()))) {
                level.setBlock(at, thing(thing), flags);
            }
        }
        return set;
    }

    /** Whether a pool column's water is held on every side at its depth: by more pool, the mud floor or the kopje's rock and its roots. */
    public static boolean holds(Kopje k, int x, int z) {
        for (int[] d : KopjeShape.WAYS) {
            int nx = x + d[0], nz = z + d[1];
            if (!k.grotto.floor(nx, nz) && k.at(nx, 0, nz) == KopjeShape.AIR) {
                return false;
            }
        }
        return true;
    }

    /** How far out in front of a grotto's mouth the land is levelled so it is seen and walked into from the plain ({@link #apron}), and how wide either side. */
    static final int APRON = 16, APRON_WIDE = 9;
    /** Before the mouth the land is level this far out and this far to either side, and brought up to the floor where it lies lower nearer than that. */
    private static final int LEVEL_OUT = 3, LEVEL_WIDE = 5, FILLED = 6;

    /**
     * The land in front of a grotto's mouth (the page's rule, {@code tools/drylands/steppe_land/openings.js}): its foot lies at the lowest
     * ground round it, so the land on its other sides may stand higher than its floor and hide the mouth. Level with the floor's mud 3 blocks
     * out and 5 to either side, then rising 3 blocks in 5 to the land as it was; right before the mouth land lying lower is brought up to the
     * floor. Its top block is what lay on top there before. Never by water.
     */
    private static void apron(WorldGenLevel level, Kopje k, BlockPos foot, BoundingBox box, BlockPos.MutableBlockPos at, int flags) {
        Grotto g = k.grotto;
        int[] out = KopjeShape.WAYS[g.way];
        int floor = foot.getY() - 1;
        for (int x = -k.half - APRON; x < k.half + APRON; x++) {
            for (int z = -k.half - APRON; z < k.half + APRON; z++) {
                int[] b = g.before(x, z);
                if (b == null || b[0] >= APRON || Math.abs(b[1]) > APRON_WIDE || k.at(x, 0, z) != KopjeShape.AIR || g.floor(x, z)) {
                    continue;
                }
                int wx = foot.getX() + x, wz = foot.getZ() + z, most = floor + (int) Math.floor(Math.max(0, Math.max(b[0] - LEVEL_OUT, Math.abs(b[1]) - LEVEL_WIDE)) * 0.6);
                if (!box.isInside(at.set(wx, most, wz))) {
                    continue;
                }
                int land = Integer.MIN_VALUE; // the land's top under anything of the kopje's own (an overhang over the mouth)
                boolean wet = false;
                for (int y = foot.getY() + APRON; y > floor - 6 && !wet; y--) {
                    BlockState there = level.getBlockState(at.set(wx, y, wz));
                    wet = !there.getFluidState().isEmpty();
                    if (k.at(x, y - foot.getY(), z) == KopjeShape.AIR && there.isSolid() && !there.is(BlockTags.LEAVES) && !there.is(BlockTags.LOGS)) {
                        land = y;
                        break;
                    }
                }
                if (wet || land == Integer.MIN_VALUE || land == most) {
                    continue;
                }
                for (int[] d : KopjeShape.WAYS) { // (nor beside water that would run into the cut)
                    for (int y = Math.min(most, land) + 1; !wet && y <= Math.max(most, land) + 1; y++) {
                        wet = !level.getFluidState(at.set(wx + d[0], y, wz + d[1])).isEmpty();
                    }
                }
                if (wet || land == Integer.MIN_VALUE || land == most) {
                    continue;
                }
                BlockState top = level.getBlockState(at.set(wx, land, wz));
                top = top.isCollisionShapeFullBlock(level, at) ? top : Blocks.PACKED_MUD.defaultBlockState();
                if (land > most) {
                    for (int y = land + 1; y > most; y--) {
                        if (k.at(x, y - foot.getY(), z) == KopjeShape.AIR) {
                            level.setBlock(at.set(wx, y, wz), Blocks.AIR.defaultBlockState(), flags);
                        }
                    }
                    level.setBlock(at.set(wx, most, wz), top, flags);
                } else if (b[0] < FILLED && Math.abs(b[1]) < FILLED && most == floor) {
                    BlockState under = level.getBlockState(at.set(wx, land - 1, wz));
                    under = under.isCollisionShapeFullBlock(level, at) ? under : top;
                    for (int y = land; y < floor; y++) {
                        level.setBlock(at.set(wx, y, wz), under, flags);
                    }
                    for (int y = floor + 1; y <= floor + 2; y++) { // (a plant that stood on it)
                        if (k.at(x, y - foot.getY(), z) == KopjeShape.AIR && !level.getBlockState(at.set(wx, y, wz)).isSolid()) {
                            level.setBlock(at, Blocks.AIR.defaultBlockState(), flags);
                        }
                    }
                    level.setBlock(at.set(wx, floor, wz), top, flags);
                }
            }
        }
    }

    /** A grotto's, a painting's or a gong's block. */
    public static BlockState thing(KopjeThings.Thing thing) {
        return switch (thing.kind()) {
            case MOSS -> KopjeBlocks.GROTTO_MOSS.get().defaultBlockState();
            case FERN -> KopjeBlocks.GROTTO_FERN.get().defaultBlockState();
            case SALT -> {
                java.util.List<Direction> sides = new java.util.ArrayList<>();
                for (int w = 0; w < 4; w++) {
                    if ((thing.way() & 1 << w) != 0) {
                        sides.add(WAYS[w]);
                    }
                }
                yield KopjeBlocks.SALT_VEIN.get().on(sides);
            }
            case ROOT -> KopjeBlocks.CAVE_ROOT.get().defaultBlockState().setValue(CaveRootBlock.PART, CaveRootBlock.Part.values()[thing.which()]);
            case ART -> KopjeBlocks.ROCK_ART.get().painted(WAYS[thing.way()], RockArtBlock.Motif.values()[thing.which()]);
            case GONG -> KopjeBlocks.ROCK_GONG.get().lying(WAYS[thing.way()], RockGongBlock.Pitch.values()[thing.which()]);
        };
    }

    /** The ground of a column round its foot or under its overhangs. */
    private static void lay(WorldGenLevel level, BlockPos.MutableBlockPos at, Kopje k, int x, int z, int wx, int free, int wz) {
        DryGround.Kind kind = ground(k, x, z);
        if (kind == null) {
            return;
        }
        BlockState was = level.getBlockState(at.set(wx, free - 1, wz));
        if (!was.is(BlockTags.DIRT) && !GroundBlocks.ranked().contains(was.getBlock())) {
            return;
        }
        for (int up = 1; up >= 0; up--) { // (what grows there already: only where a command lays it)
            BlockState over = level.getBlockState(at.set(wx, free + up, wz));
            if (!over.isAir() && over.canBeReplaced() && over.getFluidState().isEmpty()) {
                level.setBlock(at, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
            }
        }
        at.set(wx, free - 1, wz);
        if (kind == DryGround.Kind.PAVEMENT) {
            DryGroundFeature.pave(level, at);
        } else {
            level.setBlock(at, kind == DryGround.Kind.TURF ? GroundBlocks.STEPPE_TURF.get().defaultBlockState() : DryGroundFeature.earth(kind), Block.UPDATE_CLIENTS);
        }
    }

    /** What the ground of a column is made of, or null where the kopje has no say and the land's own rule goes on. */
    static DryGround.Kind ground(Kopje k, int x, int z) {
        if (k.top(x, z) >= 0) {
            return DryGround.Kind.PAVEMENT;
        }
        if (KopjeTrees.grit(k, x, z)) {
            return DryGround.Kind.GRIT; // (the soil a corkwood stands in)
        }
        double round = k.pick.kind().hero ? 12.0 : 6.8; // (the page's)
        double out = 0.9 + k.off(x, z) / round + (KopjeShape.fbm2(x * 0.15, z * 0.15, k.pick.seed() + 404) - 0.5) * 0.45;
        double n = KopjeShape.fbm2(x * 0.11 + 5.2, z * 0.11 - 3.1, k.pick.seed() + 202);
        return out < 1.10 ? DryGround.Kind.PAVEMENT : out < 1.30 && n > 0.46 ? DryGround.Kind.GRIT : out > 1.24 && out < 1.48 && n > 0.55 ? DryGround.Kind.TURF : null;
    }

    private static BlockState state(Kopje k, int x, int y, int z, boolean wet) {
        byte rock = k.rock(x, y, z);
        return switch (k.at(x, y, z)) {
            case KopjeShape.WATER -> (wet ? Blocks.WATER : Blocks.AIR).defaultBlockState();
            case KopjeShape.SOIL -> GroundBlocks.STEPPE_GRIT.get().defaultBlockState();
            case KopjeShape.SLAB -> cut(rock, Blocks.ANDESITE_SLAB, Blocks.TUFF_SLAB, Blocks.COBBLESTONE_SLAB).setValue(SlabBlock.TYPE, SlabType.BOTTOM);
            case KopjeShape.TOP_SLAB -> cut(rock, Blocks.ANDESITE_SLAB, Blocks.TUFF_SLAB, Blocks.COBBLESTONE_SLAB).setValue(SlabBlock.TYPE, SlabType.TOP);
            case KopjeShape.STAIR -> stair(k, x, y, z, rock, Half.BOTTOM);
            case KopjeShape.TOP_STAIR -> stair(k, x, y, z, rock, Half.TOP);
            case KopjeShape.WALL -> wall(k, x, y, z, cut(rock, Blocks.ANDESITE_WALL, Blocks.TUFF_WALL, Blocks.COBBLESTONE_WALL));
            default -> (switch (rock) {
                case KopjeShape.WARM -> Blocks.ANDESITE;
                case KopjeShape.DARK, KopjeShape.STREAK, KopjeShape.WET -> Blocks.TUFF;
                case KopjeShape.BASE -> Blocks.PACKED_MUD;
                case KopjeShape.ACCENT -> Blocks.COBBLESTONE;
                default -> Blocks.DRIPSTONE_BLOCK;
            }).defaultBlockState();
        };
    }

    /** A cut piece's stone: dripstone and packed mud have none of their own, and are cut in andesite (Neon's card). */
    private static BlockState cut(byte rock, Block pale, Block dark, Block broken) {
        return (switch (rock) {
            case KopjeShape.DARK, KopjeShape.STREAK, KopjeShape.WET -> dark;
            case KopjeShape.ACCENT -> broken;
            default -> pale;
        }).defaultBlockState();
    }

    private static BlockState stair(Kopje k, int x, int y, int z, byte rock, Half half) {
        return cut(rock, Blocks.ANDESITE_STAIRS, Blocks.TUFF_STAIRS, Blocks.COBBLESTONE_STAIRS).setValue(StairBlock.HALF, half)
                .setValue(StairBlock.FACING, WAYS[k.facing(x, y, z)]);
    }

    /** A wall joined to the whole rock and the walls beside it, as Minecraft joins one. */
    private static BlockState wall(Kopje k, int x, int y, int z, BlockState wall) {
        byte over = k.at(x, y + 1, z);
        boolean covered = over == KopjeShape.FULL || over == KopjeShape.SOIL || over == KopjeShape.SLAB || over == KopjeShape.STAIR;
        boolean[] joined = new boolean[4];
        for (int w = 0; w < 4; w++) {
            byte beside = k.at(x + KopjeShape.WAYS[w][0], y, z + KopjeShape.WAYS[w][1]);
            joined[w] = beside == KopjeShape.FULL || beside == KopjeShape.SOIL || beside == KopjeShape.WALL;
        }
        WallSide side = covered ? WallSide.TALL : WallSide.LOW;
        boolean straight = joined[0] == joined[1] && joined[2] == joined[3] && joined[0] != joined[2];
        return wall.setValue(WallBlock.NORTH_WALL, joined[0] ? side : WallSide.NONE).setValue(WallBlock.SOUTH_WALL, joined[1] ? side : WallSide.NONE)
                .setValue(WallBlock.EAST_WALL, joined[2] ? side : WallSide.NONE).setValue(WallBlock.WEST_WALL, joined[3] ? side : WallSide.NONE)
                .setValue(WallBlock.UP, !straight);
    }
}
