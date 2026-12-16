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
        return new BoundingBox(foot.getX() - k.half, foot.getY() - ROOT_MOST, foot.getZ() - k.half, foot.getX() + k.half - 1, foot.getY() + k.tall, foot.getZ() + k.half - 1);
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
                TreePlacer.place(level, FigRoots.placed(tree.roots()), foot.offset(tree.x(), tree.y(), tree.z()), box, flags);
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

    /** How far out in front of a grotto's mouth the land is cut down so it can be walked into ({@link #apron}), and how wide either side. */
    static final int APRON = 4, APRON_WIDE = 1;

    /**
     * The land in front of a grotto's mouth, cut down where it rises (its foot lies at the lowest ground round it, so the land on its other
     * sides may stand higher than its floor): {@code d} blocks out its top is at most {@code d - 1} above the floor's mud, a ramp of a
     * block a step up to the land, its top block what lay on top there before.
     */
    private static void apron(WorldGenLevel level, Kopje k, BlockPos foot, BoundingBox box, BlockPos.MutableBlockPos at, int flags) {
        Grotto g = k.grotto;
        int[] out = KopjeShape.WAYS[g.way], side = {out[1], -out[0]};
        it.unimi.dsi.fastutil.longs.LongOpenHashSet done = new it.unimi.dsi.fastutil.longs.LongOpenHashSet();
        g.mouth.forEach((long m) -> {
            int mx = BlockPos.getX(m), mz = BlockPos.getZ(m);
            for (int d = 1; d <= APRON; d++) {
                for (int s = -APRON_WIDE; s <= APRON_WIDE; s++) {
                    int x = mx + out[0] * d + side[0] * s, z = mz + out[1] * d + side[1] * s;
                    if (k.at(x, 0, z) != KopjeShape.AIR || g.floor(x, z) || !done.add(BlockPos.asLong(x, 0, z))) {
                        continue;
                    }
                    int wx = foot.getX() + x, wz = foot.getZ() + z, most = foot.getY() + d - 2;
                    if (!box.isInside(at.set(wx, most, wz))) {
                        continue;
                    }
                    int land = Integer.MIN_VALUE; // the land's top under anything of the kopje's own (an overhang over the mouth)
                    for (int y = foot.getY() + APRON + 3; y > most; y--) {
                        BlockState there = level.getBlockState(at.set(wx, y, wz));
                        if (k.at(x, y - foot.getY(), z) == KopjeShape.AIR && there.isSolid() && !there.is(BlockTags.LEAVES) && !there.is(BlockTags.LOGS)) {
                            land = y;
                            break;
                        }
                    }
                    if (land <= most) {
                        continue;
                    }
                    BlockState top = level.getBlockState(at.set(wx, land, wz));
                    for (int y = land + 1; y > most; y--) {
                        if (k.at(x, y - foot.getY(), z) == KopjeShape.AIR) {
                            level.setBlock(at.set(wx, y, wz), Blocks.AIR.defaultBlockState(), flags);
                        }
                    }
                    level.setBlock(at.set(wx, most, wz), top.isCollisionShapeFullBlock(level, at) ? top : Blocks.PACKED_MUD.defaultBlockState(), flags);
                }
            }
        });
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
            DryGroundFeature.pave(level, at, DryGround.lichen(k.pick.seed(), wx, wz));
        } else {
            level.setBlock(at, kind == DryGround.Kind.TURF ? GroundBlocks.STRAW_TURF.get().defaultBlockState() : DryGroundFeature.earth(kind), Block.UPDATE_CLIENTS);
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
