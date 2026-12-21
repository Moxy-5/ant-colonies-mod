package com.antcolonies.savanna.worldgen.kopje;

import java.util.ArrayList;
import java.util.List;

import com.antcolonies.savanna.block.AcaciaLeavesBlock;
import com.antcolonies.savanna.block.kopje.CaveRootBlock;
import com.antcolonies.savanna.block.kopje.CaveSeepCurtainBlock;
import com.antcolonies.savanna.block.kopje.RockArtBlock;
import com.antcolonies.savanna.block.kopje.SaltCrustBlock;
import com.antcolonies.savanna.block.kopje.SaltPillarBlock;
import com.antcolonies.savanna.block.steppe.BerryShrubBlock;
import com.antcolonies.savanna.block.steppe.GraniteLichenBlock;
import com.antcolonies.savanna.registry.GroundBlocks;
import com.antcolonies.savanna.registry.KopjeBlocks;
import com.antcolonies.savanna.registry.SteppeFloraBlocks;
import com.antcolonies.savanna.registry.SteppeTreeBlocks;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

/**
 * Places a generated {@link KopjeCavernShape} into new land or an existing level (command/test),
 * handling 90-degree horizontal rotations, sky clearance above open Sun-Shaft Sinkholes,
 * multiface {@link com.antcolonies.savanna.block.kopje.SaltVeinBlock} wall overlays, and
 * chunk-bounded structure placement.
 */
public final class KopjeCavernPlacer {
    /** Extra blocks cleared above skylight columns so minor surface rises never cap an open Sun-Shaft Sinkhole. */
    private static final int SKY_CLEAR_ABOVE = 8;

    /** How far round it the land is let down to its openings ({@link #letDown}). */
    private static final int ROUND = 8;

    private KopjeCavernPlacer() {
    }

    /** World bounding box for a cavern placed with grid origin {@code (0, SURF_Y, 0)} anchored at {@code origin}. */
    public static BoundingBox box(BlockPos origin, int turn) {
        int maxX = (turn & 1) == 0 ? KopjeCavernShape.SX - 1 : KopjeCavernShape.SZ - 1;
        int maxZ = (turn & 1) == 0 ? KopjeCavernShape.SZ - 1 : KopjeCavernShape.SX - 1;
        return new BoundingBox(
                origin.getX() - ROUND, origin.getY() - KopjeCavernShape.SURF_Y, origin.getZ() - ROUND,
                origin.getX() + maxX + ROUND, origin.getY() + (KopjeCavernShape.SY - KopjeCavernShape.SURF_Y) + SKY_CLEAR_ABOVE, origin.getZ() + maxZ + ROUND);
    }

    /** Transforms local cavern grid coords (x, z) by 0..3 clockwise 90-degree turns into world offsets. */
    public static int worldX(BlockPos origin, int gx, int gz, int turn) {
        return origin.getX() + switch (turn & 3) {
            case 1 -> KopjeCavernShape.SZ - 1 - gz;
            case 2 -> KopjeCavernShape.SX - 1 - gx;
            case 3 -> gz;
            default -> gx;
        };
    }

    public static int worldZ(BlockPos origin, int gx, int gz, int turn) {
        return origin.getZ() + switch (turn & 3) {
            case 1 -> gx;
            case 2 -> KopjeCavernShape.SZ - 1 - gz;
            case 3 -> KopjeCavernShape.SX - 1 - gx;
            default -> gz;
        };
    }

    private static Direction rotateDir(Direction dir, int turn) {
        Direction out = dir;
        for (int i = 0; i < (turn & 3); i++) {
            out = out.getClockWise();
        }
        return out;
    }

    /**
     * The land round its openings (the way in, the sinkholes) let down to their rim a block at a time, as on the approved
     * page ({@code tools/drylands/steppe_land/openings.js}): it is set at the lowest ground of its footprint, so on a slope
     * the land stood up to 5 blocks over its way in and hid it, a pit with walls (review R17-2). Only earth is taken off,
     * never a kopje's rock, and none beside water. Each column goes by its own land alone, so the chunks' order changes
     * nothing.
     */
    private static void letDown(WorldGenLevel level, KopjeCavernShape cavern, BlockPos origin, int turn, BoundingBox bounds, int flags) {
        List<int[]> open = new ArrayList<>();
        for (int z = 0; z < KopjeCavernShape.SZ; z++) {
            for (int x = 0; x < KopjeCavernShape.SX; x++) {
                if (cavern.inShell(x, KopjeCavernShape.SURF_Y, z) && cavern.at(x, KopjeCavernShape.SURF_Y, z) == KopjeCavernShape.AIR) {
                    open.add(new int[] {x, z});
                }
            }
        }
        int rim = origin.getY(), top = rim + ROUND + SKY_CLEAR_ABOVE;
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int z = -ROUND; z < KopjeCavernShape.SZ + ROUND; z++) {
            for (int x = -ROUND; x < KopjeCavernShape.SX + ROUND; x++) {
                int wx = worldX(origin, x, z, turn), wz = worldZ(origin, x, z, turn);
                if (!bounds.isInside(wx, rim, wz)) {
                    continue;
                }
                int off = Integer.MAX_VALUE;
                for (int[] o : open) {
                    off = Math.min(off, Math.abs(o[0] - x) + Math.abs(o[1] - z));
                }
                int most = rim + Math.max(0, off - 2);
                if (off > ROUND + 2) {
                    continue;
                }
                int land = top;
                boolean wet = false;
                while (land > most && !wet) {
                    BlockState there = level.getBlockState(pos.set(wx, land, wz));
                    wet = !there.getFluidState().isEmpty();
                    if (there.isSolid() && !there.is(BlockTags.LEAVES) && !there.is(BlockTags.LOGS)) {
                        break;
                    }
                    land--;
                }
                BlockState turf = level.getBlockState(pos.set(wx, land, wz));
                if (wet || land <= most || !turf.is(BlockTags.DIRT) && !turf.is(GroundBlocks.STEPPE_GRIT.get())) {
                    continue;
                }
                for (Direction d : Direction.Plane.HORIZONTAL) {
                    for (int y = most + 1; !wet && y <= land; y++) {
                        wet = !level.getFluidState(pos.set(wx + d.getStepX(), y, wz + d.getStepZ())).isEmpty();
                    }
                }
                if (wet) {
                    continue;
                }
                for (int y = land + 1; y > most; y--) {
                    level.setBlock(pos.set(wx, y, wz), Blocks.AIR.defaultBlockState(), flags);
                }
                level.setBlock(pos.set(wx, most, wz), turf, flags);
            }
        }
    }

    /** Places the portion of {@code cavern} lying inside {@code bounds}. */
    public static void put(WorldGenLevel level, KopjeCavernShape cavern, BlockPos origin, int turn, BoundingBox bounds, int flags) {
        letDown(level, cavern, origin, turn, bounds, flags);
        int baseY = origin.getY() - KopjeCavernShape.SURF_Y;
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();

        // Pass 1: Solid shell, carved air chambers, water basins, and rimstone ledges
        for (int y = 0; y < KopjeCavernShape.SY; y++) {
            int wy = baseY + y;
            if (wy < bounds.minY() || wy > bounds.maxY() || wy <= level.getMinBuildHeight() + 1) continue;
            for (int z = 0; z < KopjeCavernShape.SZ; z++) {
                for (int x = 0; x < KopjeCavernShape.SX; x++) {
                    if (!cavern.inShell(x, y, z)) continue;
                    int wx = worldX(origin, x, z, turn);
                    int wz = worldZ(origin, x, z, turn);
                    if (!bounds.isInside(wx, wy, wz)) continue;

                    byte b = cavern.at(x, y, z);
                    if (isOverlayPass(b)) continue;
                    BlockState state = primaryState(b);
                    if (state != null) {
                        level.setBlock(pos.set(wx, wy, wz), state, flags);
                    }
                }
            }
        }

        // Clear any surface hill/foliage directly above open skylight columns so Sun-Shaft Sinkholes stay 100% open!
        for (int z = 0; z < KopjeCavernShape.SZ; z++) {
            for (int x = 0; x < KopjeCavernShape.SX; x++) {
                if (!cavern.isSkylightColumn(x, z)) continue;
                int wx = worldX(origin, x, z, turn);
                int wz = worldZ(origin, x, z, turn);
                if (wx < bounds.minX() || wx > bounds.maxX() || wz < bounds.minZ() || wz > bounds.maxZ()) continue;
                for (int dy = 1; dy <= SKY_CLEAR_ABOVE; dy++) {
                    int gy = KopjeCavernShape.SURF_Y + dy;
                    if (gy < KopjeCavernShape.SY && cavern.inShell(x, gy, z)) continue;
                    int wy = origin.getY() + dy;
                    if (wy < bounds.minY() || wy > bounds.maxY()) continue;
                    BlockState existing = level.getBlockState(pos.set(wx, wy, wz));
                    if (!existing.isAir()) {
                        level.setBlock(pos, Blocks.AIR.defaultBlockState(), flags);
                    }
                }
            }
        }

        // Pass 2: Delicate interior/surface decorations (roots, seep curtains, ferns, moss, seep-cress, salt crusts, cave art, lichen, salt veins)
        Direction[] horiz = {Direction.NORTH, Direction.SOUTH, Direction.EAST, Direction.WEST};
        for (int y = 0; y < KopjeCavernShape.SY; y++) {
            int wy = baseY + y;
            if (wy < bounds.minY() || wy > bounds.maxY()) continue;
            for (int z = 0; z < KopjeCavernShape.SZ; z++) {
                for (int x = 0; x < KopjeCavernShape.SX; x++) {
                    if (!cavern.inShell(x, y, z)) continue;
                    byte b = cavern.at(x, y, z);
                    int wx = worldX(origin, x, z, turn);
                    int wz = worldZ(origin, x, z, turn);
                    if (!bounds.isInside(wx, wy, wz)) continue;

                    if (b == KopjeCavernShape.AIR) {
                        // Place Kitum Salt Vein multiface crust in air cells touching SALT_VEIN tuff walls!
                        List<Direction> saltFaces = null;
                        for (Direction d : horiz) {
                            int nx = x + unrotateDx(d, turn), nz = z + unrotateDz(d, turn);
                            if (cavern.at(nx, y, nz) == KopjeCavernShape.SALT_VEIN) {
                                if (saltFaces == null) saltFaces = new ArrayList<>(2);
                                saltFaces.add(d);
                            }
                        }
                        if (saltFaces != null && level.getBlockState(pos.set(wx, wy, wz)).isAir()) {
                            level.setBlock(pos, KopjeBlocks.SALT_VEIN.get().on(saltFaces), flags);
                        }
                        continue;
                    }

                    if (!isOverlayPass(b)) continue;
                    BlockState decor = overlayState(b, turn);
                    if (decor != null) {
                        level.setBlock(pos.set(wx, wy, wz), decor, flags);
                    }
                }
            }
        }
    }

    private static int unrotateDx(Direction worldDir, int turn) {
        Direction local = rotateDir(worldDir, (4 - (turn & 3)) & 3);
        return local.getStepX();
    }

    private static int unrotateDz(Direction worldDir, int turn) {
        Direction local = rotateDir(worldDir, (4 - (turn & 3)) & 3);
        return local.getStepZ();
    }

    private static boolean isOverlayPass(byte b) {
        return b == KopjeCavernShape.CAVE_ROOT_TOP || b == KopjeCavernShape.CAVE_ROOT_MID || b == KopjeCavernShape.CAVE_ROOT_TIP
                || b == KopjeCavernShape.SEEP_CURTAIN_BODY || b == KopjeCavernShape.SEEP_CURTAIN_TIP
                || b == KopjeCavernShape.GROTTO_FERN || b == KopjeCavernShape.GROTTO_MOSS || b == KopjeCavernShape.SEEP_CRESS
                || b == KopjeCavernShape.SALT_CRUST_THIN || b == KopjeCavernShape.SALT_CRUST_THICK || b == KopjeCavernShape.SALT_CRUST_CLUSTER
                || b == KopjeCavernShape.ROCK_ART_ELAND || b == KopjeCavernShape.ROCK_ART_ELEPHANT || b == KopjeCavernShape.ROCK_ART_GIRAFFE
                || b == KopjeCavernShape.LICHEN_GOLD || b == KopjeCavernShape.KOPJE_BERRY_SHRUB;
    }

    private static BlockState primaryState(byte b) {
        return switch (b) {
            case KopjeCavernShape.AIR -> Blocks.AIR.defaultBlockState();
            case KopjeCavernShape.TUFF, KopjeCavernShape.SALT_VEIN -> Blocks.TUFF.defaultBlockState();
            case KopjeCavernShape.DRIPSTONE -> Blocks.DRIPSTONE_BLOCK.defaultBlockState();
            case KopjeCavernShape.ANDESITE -> Blocks.ANDESITE.defaultBlockState();
            case KopjeCavernShape.CALCITE -> Blocks.CALCITE.defaultBlockState();
            case KopjeCavernShape.PACKED_MUD -> Blocks.PACKED_MUD.defaultBlockState();
            case KopjeCavernShape.COBBLESTONE -> Blocks.COBBLESTONE.defaultBlockState();
            case KopjeCavernShape.ROOTED_DIRT -> Blocks.ROOTED_DIRT.defaultBlockState();
            case KopjeCavernShape.WATER -> Blocks.WATER.defaultBlockState();
            case KopjeCavernShape.TUFF_SLAB -> Blocks.TUFF_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.BOTTOM);
            case KopjeCavernShape.TUFF_SLAB_TOP -> Blocks.TUFF_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.TOP);
            case KopjeCavernShape.ANDESITE_SLAB -> Blocks.ANDESITE_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.BOTTOM);
            case KopjeCavernShape.STEPPE_GRIT -> GroundBlocks.STEPPE_GRIT.get().defaultBlockState();
            case KopjeCavernShape.BEDROCK_PAVEMENT -> GroundBlocks.BEDROCK_PAVEMENT.get().defaultBlockState();
            case KopjeCavernShape.TRAVERTINE -> KopjeBlocks.TRAVERTINE_RIMSTONE.get().defaultBlockState();
            case KopjeCavernShape.TRAVERTINE_SLAB -> KopjeBlocks.TRAVERTINE_RIMSTONE_SLAB.get().defaultBlockState().setValue(SlabBlock.TYPE, SlabType.BOTTOM);
            case KopjeCavernShape.WET_TRAVERTINE -> KopjeBlocks.WET_TRAVERTINE.get().defaultBlockState();
            case KopjeCavernShape.SALT_PILLAR_BASE -> KopjeBlocks.SALT_PILLAR.get().defaultBlockState().setValue(SaltPillarBlock.PART, SaltPillarBlock.Part.BASE);
            case KopjeCavernShape.SALT_PILLAR_MID -> KopjeBlocks.SALT_PILLAR.get().defaultBlockState().setValue(SaltPillarBlock.PART, SaltPillarBlock.Part.MID);
            case KopjeCavernShape.SALT_PILLAR_TOP -> KopjeBlocks.SALT_PILLAR.get().defaultBlockState().setValue(SaltPillarBlock.PART, SaltPillarBlock.Part.TOP);
            case KopjeCavernShape.SALT_PILLAR_STUMP -> KopjeBlocks.SALT_PILLAR.get().defaultBlockState().setValue(SaltPillarBlock.PART, SaltPillarBlock.Part.STUMP);
            case KopjeCavernShape.FIG_BARK -> SteppeTreeBlocks.ROCK_FIG.log().get().defaultBlockState();
            case KopjeCavernShape.FIG_LEAF_SHADE -> SteppeTreeBlocks.ROCK_FIG.leaves().get().defaultBlockState().setValue(AcaciaLeavesBlock.TONE, AcaciaLeavesBlock.Tone.SHADE);
            case KopjeCavernShape.FIG_LEAF_SUN -> SteppeTreeBlocks.ROCK_FIG.leaves().get().defaultBlockState().setValue(AcaciaLeavesBlock.TONE, AcaciaLeavesBlock.Tone.TOP);
            default -> null;
        };
    }

    private static BlockState overlayState(byte b, int turn) {
        return switch (b) {
            case KopjeCavernShape.CAVE_ROOT_TOP -> KopjeBlocks.CAVE_ROOT.get().defaultBlockState().setValue(CaveRootBlock.PART, CaveRootBlock.Part.TOP);
            case KopjeCavernShape.CAVE_ROOT_MID -> KopjeBlocks.CAVE_ROOT.get().defaultBlockState().setValue(CaveRootBlock.PART, CaveRootBlock.Part.MID);
            case KopjeCavernShape.CAVE_ROOT_TIP -> KopjeBlocks.CAVE_ROOT.get().defaultBlockState().setValue(CaveRootBlock.PART, CaveRootBlock.Part.TIP);
            case KopjeCavernShape.SEEP_CURTAIN_BODY -> KopjeBlocks.CAVE_SEEP_CURTAIN.get().defaultBlockState().setValue(CaveSeepCurtainBlock.PART, CaveSeepCurtainBlock.Part.BODY);
            case KopjeCavernShape.SEEP_CURTAIN_TIP -> KopjeBlocks.CAVE_SEEP_CURTAIN.get().defaultBlockState().setValue(CaveSeepCurtainBlock.PART, CaveSeepCurtainBlock.Part.TIP);
            case KopjeCavernShape.GROTTO_FERN -> KopjeBlocks.GROTTO_FERN.get().defaultBlockState();
            case KopjeCavernShape.GROTTO_MOSS -> KopjeBlocks.GROTTO_MOSS.get().defaultBlockState();
            case KopjeCavernShape.SEEP_CRESS -> KopjeBlocks.SEEP_CRESS.get().defaultBlockState();
            case KopjeCavernShape.SALT_CRUST_THIN -> KopjeBlocks.SALT_CRUST.get().defaultBlockState().setValue(SaltCrustBlock.STAGE, SaltCrustBlock.Stage.THIN);
            case KopjeCavernShape.SALT_CRUST_THICK -> KopjeBlocks.SALT_CRUST.get().defaultBlockState().setValue(SaltCrustBlock.STAGE, SaltCrustBlock.Stage.THICK);
            case KopjeCavernShape.SALT_CRUST_CLUSTER -> KopjeBlocks.SALT_CRUST.get().defaultBlockState().setValue(SaltCrustBlock.STAGE, SaltCrustBlock.Stage.CLUSTER);
            case KopjeCavernShape.ROCK_ART_ELAND -> KopjeBlocks.ROCK_ART.get().painted(rotateDir(Direction.SOUTH, turn), RockArtBlock.Motif.ELAND);
            case KopjeCavernShape.ROCK_ART_ELEPHANT -> KopjeBlocks.ROCK_ART.get().painted(rotateDir(Direction.SOUTH, turn), RockArtBlock.Motif.ELEPHANT);
            case KopjeCavernShape.ROCK_ART_GIRAFFE -> KopjeBlocks.ROCK_ART.get().painted(rotateDir(Direction.SOUTH, turn), RockArtBlock.Motif.GIRAFFE);
            case KopjeCavernShape.LICHEN_GOLD -> SteppeFloraBlocks.GRANITE_LICHEN.get().on(GraniteLichenBlock.Tone.GOLD, List.of(Direction.DOWN));
            case KopjeCavernShape.KOPJE_BERRY_SHRUB -> SteppeFloraBlocks.BERRY_SHRUB.get().defaultBlockState().setValue(BerryShrubBlock.STAGE, BerryShrubBlock.FRUITING);
            default -> null;
        };
    }
}
