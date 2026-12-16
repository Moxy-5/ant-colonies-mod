package com.antcolonies.savanna.gametest;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.block.ground.RockPoolBlock;
import com.antcolonies.savanna.block.kopje.CaveRootBlock;
import com.antcolonies.savanna.block.kopje.RockGongBlock;
import com.antcolonies.savanna.registry.GroundBlocks;
import com.antcolonies.savanna.registry.KopjeBlocks;
import com.antcolonies.savanna.tree.Forest;
import com.antcolonies.savanna.worldgen.DryGroundFeature;
import com.antcolonies.savanna.worldgen.Drylands;
import com.antcolonies.savanna.worldgen.KopjeCavernPiece;
import com.antcolonies.savanna.worldgen.KopjePiece;
import com.antcolonies.savanna.worldgen.KopjeStructure;
import com.antcolonies.savanna.client.dust.LevelSteppe;
import com.antcolonies.savanna.client.dust.Sunbeam;
import com.antcolonies.savanna.worldgen.kopje.Grotto;
import com.antcolonies.savanna.worldgen.kopje.Kopje;
import com.antcolonies.savanna.worldgen.kopje.KopjeCavernPlacer;
import com.antcolonies.savanna.worldgen.kopje.KopjeCavernShape;
import com.antcolonies.savanna.worldgen.kopje.KopjePlacer;
import com.antcolonies.savanna.worldgen.kopje.KopjeShape;
import com.antcolonies.savanna.worldgen.kopje.KopjeThings;
import com.antcolonies.savanna.worldgen.kopje.Kopjes;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.QuartPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.biome.Climate;
import net.minecraft.world.level.biome.MultiNoiseBiomeSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SculkSensorBlock;
import net.minecraft.world.level.block.state.properties.SculkSensorPhase;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The rocky steppe's kopjes ({@code docs/plans/rocky-steppe.md}, step 2) in a world: put up as their shape says, whole whichever chunk is made
 * first; their rain pools; and where they stand in new land. (The shapes against Neon's page and the ways up: {@code KopjeShapeTest}, {@code KopjeTest}.)
 */
@GameTestHolder(SavannaMod.MODID)
@PrefixGameTestTemplate(false)
public class KopjeTests {
    private static final int GRASS = WarthogBurrowTests.GRASS;

    /**
     * Every shape, put up chunk by chunk in two orders from its saved piece: the same blocks come out, every cell what its shape says, rock under all
     * of its foot (the ground falls a step there), its pools full and staying where they are, flat granite at its foot. How dark its dens are is
     * written down: darker than 8 by day a monster could stay in one.
     */
    @GameTest(template = "arena", timeoutTicks = 400, skyAccess = true)
    public static void aKopjeStandsWholeWhicheverChunkIsFirst(GameTestHelper helper) {
        next(helper, 0, new StringBuilder());
    }

    private static void next(GameTestHelper helper, int n, StringBuilder dark) {
        KopjeShape.Kind[] kinds = KopjeShape.Kind.values();
        if (n == kinds.length) {
            SavannaMod.LOGGER.info("[kopjes] the sky's light in the dens: {}", dark);
            helper.succeed();
            return;
        }
        ServerLevel level = helper.getLevel();
        BlockPos middle = helper.absolutePos(new BlockPos(32, GRASS + 1, 32));
        int y = middle.getY() - 1; // (the lower ground's first free height)
        Kopje.Pick pick = KopjeStructure.numbered(kinds[n], 12 + n);
        Kopje k = Kopje.of(pick);
        KopjePiece made = new KopjePiece(pick, new BlockPos(middle.getX(), y, middle.getZ()), true);
        CompoundTag saved = made.createTag(StructurePieceSerializationContext.fromLevel(level));
        KopjePiece piece = new KopjePiece(saved);
        helper.assertTrue(piece.pick().equals(pick) && piece.foot().equals(made.foot()) && piece.wet() && piece.getBoundingBox().equals(made.getBoundingBox()),
                "a kopje's piece comes back from the save as " + piece.pick() + " at " + piece.foot());
        BoundingBox box = KopjePlacer.box(k, piece.foot());
        List<Map<BlockPos, BlockState>> came = new ArrayList<>();
        for (int turn = 0; turn < 2; turn++) {
            for (BlockPos p : BlockPos.betweenClosed(box.minX() - 1, y - 9, box.minZ() - 1, box.maxX() + 1, y + k.tall + 1, box.maxZ() + 1)) {
                int top = p.getX() < middle.getX() ? y : y - 1; // half of it a block higher
                level.setBlock(p, (p.getY() > top ? Blocks.AIR : p.getY() == top ? Blocks.GRASS_BLOCK : p.getY() > y - 4 ? Blocks.DIRT : Blocks.STONE).defaultBlockState(), 2 | 16);
            }
            List<int[]> chunks = new ArrayList<>();
            for (int cx = box.minX() >> 4; cx <= box.maxX() >> 4; cx++) {
                for (int cz = box.minZ() >> 4; cz <= box.maxZ() >> 4; cz++) {
                    chunks.add(new int[] {cx, cz});
                }
            }
            if (turn == 1) {
                java.util.Collections.reverse(chunks);
            }
            for (int[] c : chunks) {
                BoundingBox part = new BoundingBox(c[0] << 4, level.getMinBuildHeight(), c[1] << 4, (c[0] << 4) + 15, level.getMaxBuildHeight() - 1, (c[1] << 4) + 15);
                piece.postProcess(NewLandView.of(level, (c[0] - 1) << 4, (c[1] - 1) << 4), level.structureManager(), level.getChunkSource().getGenerator(), level.random, part,
                        new net.minecraft.world.level.ChunkPos(c[0], c[1]), piece.foot());
            }
            Map<BlockPos, BlockState> now = new HashMap<>();
            for (BlockPos p : BlockPos.betweenClosed(box.minX(), y - 8, box.minZ(), box.maxX(), y + k.tall, box.maxZ())) {
                now.put(p.immutable(), level.getBlockState(p));
            }
            came.add(now);
        }
        for (Map.Entry<BlockPos, BlockState> e : came.get(0).entrySet()) {
            helper.assertTrue(e.getValue() == came.get(1).get(e.getKey()), kinds[n] + ": " + e.getValue() + " or " + came.get(1).get(e.getKey()) + " by which chunk is first");
        }
        Set<BlockPos> water = new HashSet<>();
        int granite = 0;
        for (int x = -k.half; x < k.half; x++) {
            for (int z = -k.half; z < k.half; z++) {
                for (int up = 0; up < k.tall; up++) {
                    BlockPos p = new BlockPos(middle.getX() + x, y + up, middle.getZ() + z);
                    BlockState there = level.getBlockState(p);
                    byte want = k.at(x, up, z);
                    if (want == KopjeShape.WATER) {
                        water.add(p);
                        helper.assertTrue(there.getFluidState().isSource() && level.getBlockState(p.below()).is(GroundBlocks.ROCK_POOL.get()), kinds[n] + ": a pool of " + there);
                    } else if (want != KopjeShape.AIR) {
                        helper.assertTrue(!there.isAir() && there.getFluidState().isEmpty() && (want != KopjeShape.FULL || there.isSolidRender(level, p)), kinds[n] + ": " + there + " for cell " + want);
                    } else if (up > 0 || k.grotto != null && k.grotto.floor(x, z)) {
                        helper.assertTrue(there.isAir() || there.is(com.antcolonies.savanna.registry.SteppeTreeBlocks.ROCK_FIG.limb().get()) || kopjeThing(there),
                                kinds[n] + ": " + there + " where its shape has air, " + up + " up");
                    }
                }
                BlockPos under = new BlockPos(middle.getX() + x, y - 1, middle.getZ() + z);
                if (k.grotto != null && k.grotto.floor(x, z)) {
                    helper.assertTrue(level.getBlockState(under).is(Blocks.PACKED_MUD) || level.getBlockState(under).getFluidState().isSource(), kinds[n] + "'s grotto floor is " + level.getBlockState(under));
                } else if (k.at(x, 0, z) != KopjeShape.AIR) {
                    helper.assertTrue(level.getBlockState(under).is(Blocks.DRIPSTONE_BLOCK), kinds[n] + " stands on " + level.getBlockState(under));
                } else {
                    granite += level.getBlockState(under).is(GroundBlocks.BEDROCK_PAVEMENT.get()) || level.getBlockState(under.above()).is(GroundBlocks.BEDROCK_PAVEMENT.get()) ? 1 : 0;
                }
            }
        }
        helper.assertTrue(granite > 20, kinds[n] + ": only " + granite + " blocks of flat granite round its foot");
        for (BlockPos p : water) { // (a tick for each, as a neighbour's change gives one)
            level.scheduleTick(p, net.minecraft.world.level.material.Fluids.WATER, 1);
        }
        helper.runAfterDelay(30, () -> {
            int cells = 0, dim = 0, least = 15;
            for (int x = -k.half; x < k.half; x++) {
                for (int z = -k.half; z < k.half; z++) {
                    for (int up = 0; up < k.tall; up++) {
                        BlockPos p = new BlockPos(middle.getX() + x, y + up, middle.getZ() + z);
                        BlockState there = level.getBlockState(p);
                        helper.assertTrue(there.getFluidState().isEmpty() || water.contains(p), kinds[n] + ": water ran out of a pool to " + p.toShortString());
                        if (there.isAir() && up < k.top(x, z) && level.getBlockState(p.above()).isAir() && level.getBlockState(p.below()).isFaceSturdy(level, p.below(), Direction.UP)) {
                            int sky = level.getBrightness(LightLayer.SKY, p);
                            cells++;
                            dim += sky < 8 ? 1 : 0;
                            least = Math.min(least, sky);
                        }
                    }
                }
            }
            dark.append(String.format("%s: %d floors under rock, the darkest %d, %d under 8; ", kinds[n], cells, least, dim));
            for (BlockPos p : BlockPos.betweenClosed(box.minX() - 1, y - 9, box.minZ() - 1, box.maxX() + 1, y + k.tall + 1, box.maxZ() + 1)) {
                level.setBlock(p, (p.getY() < y ? Blocks.DIRT : Blocks.AIR).defaultBlockState(), 2 | 16);
            }
            next(helper, n + 1, dark);
        });
    }

    /** Whether a block is one of a kopje's grotto, paintings or gong ({@code worldgen/kopje/KopjeThings}). */
    static boolean kopjeThing(BlockState state) {
        return state.is(KopjeBlocks.GROTTO_MOSS.get()) || state.is(KopjeBlocks.GROTTO_FERN.get()) || state.is(KopjeBlocks.SALT_VEIN.get())
                || state.is(KopjeBlocks.CAVE_ROOT.get()) || state.is(KopjeBlocks.ROCK_ART.get()) || state.is(KopjeBlocks.ROCK_GONG.get());
    }

    /** The hero kopjes the grotto test stands, each the first of its shape from 0 on whose grotto has a fig's roots hanging in it. */
    private static final KopjeShape.Kind[] GROTTOS = {KopjeShape.Kind.CASTLE_KOPJE, KopjeShape.Kind.WHALEBACK_CROWN, KopjeShape.Kind.SENTINEL_PROMONTORY};

    /**
     * A grotto ({@code docs/plans/rocky-steppe.md}, step 5) put up by the command's way, with its figs, on land rising on one side: its chamber
     * clear, its floor trodden mud with daylight 8 or more on every cell of it but its pool (no monster can stay there by day), its pool full and
     * held, its mouth open with the land cut down before it, and every fig root, fern, moss and salt crust in place.
     */
    @GameTest(template = "arena", timeoutTicks = 600, skyAccess = true)
    public static void aGrottoIsLitWithItsPoolHeldAndItsMouthOpen(GameTestHelper helper) {
        grotto(helper, 0, new StringBuilder());
    }

    private static void grotto(GameTestHelper helper, int n, StringBuilder said) {
        if (n == GROTTOS.length) {
            SavannaMod.LOGGER.info("[kopjes] grottos: {}", said);
            helper.succeed();
            return;
        }
        ServerLevel level = helper.getLevel();
        KopjeShape.Kind kind = GROTTOS[n];
        int number = -1;
        Kopje k = null;
        for (int i = n; i < 3000 && number < 0; i += KopjeShape.Kind.values().length) {
            Kopje maybe = Kopje.of(KopjeStructure.numbered(kind, i));
            if (maybe.grotto != null && maybe.things().stream().anyMatch(t -> t.kind() == KopjeThings.Kind.ROOT)) {
                number = i;
                k = maybe;
            }
        }
        helper.assertTrue(k != null, kind + ": no grotto with fig roots among 3000 numbers");
        Kopje kopje = k;
        BlockPos middle = helper.absolutePos(new BlockPos(32, GRASS + 1, 32));
        int y = middle.getY() - 1;
        BoundingBox room = new BoundingBox(middle.getX() - kopje.half - 6, y - 10, middle.getZ() - kopje.half - 6, middle.getX() + kopje.half + 6, y + kopje.tall + 24, middle.getZ() + kopje.half + 6);
        for (BlockPos p : BlockPos.betweenClosed(room.minX(), room.minY(), room.minZ(), room.maxX(), room.maxY(), room.maxZ())) {
            int top = p.getZ() < middle.getZ() ? y + 1 : y; // (half the land two blocks higher than its foot)
            level.setBlock(p, (p.getY() > top ? Blocks.AIR : p.getY() == top ? Blocks.GRASS_BLOCK : p.getY() > y - 4 ? Blocks.DIRT : Blocks.STONE).defaultBlockState(), 2 | 16);
        }
        BlockPos foot = KopjeStructure.put(level, new Kopjes.Place(KopjeStructure.numbered(kind, number), middle.getX(), middle.getZ()), y + 2, true);
        int made = number;
        helper.runAfterDelay(40, () -> {
            var g = kopje.grotto;
            int floors = 0, least = 15;
            for (long c : g.floor()) {
                int x = BlockPos.getX(c), z = BlockPos.getZ(c);
                BlockPos p = foot.offset(x, 0, z);
                for (int up = 0; up < kopje.tall; up++) {
                    BlockState there = level.getBlockState(foot.offset(x, up, z));
                    if (g.hollow(x, up, z)) {
                        helper.assertTrue(there.isAir() || kopjeThing(there) || there.is(BlockTags.LEAVES) || there.is(BlockTags.LOGS),
                                kind + " " + made + ": " + there + " in its grotto, " + up + " up at " + x + ", " + z);
                    }
                }
                helper.assertTrue(level.getBlockState(p).getFluidState().isEmpty(), kind + " " + made + ": water on its floor at " + x + ", " + z);
                if (kopjeFloor(kopje, x, z)) {
                    helper.assertTrue(level.getBlockState(p.below()).is(Blocks.PACKED_MUD), kind + " " + made + ": its floor is " + level.getBlockState(p.below()));
                    int sky = level.getBrightness(LightLayer.SKY, p);
                    floors++;
                    least = Math.min(least, sky);
                    helper.assertTrue(sky >= Grotto.LIT, kind + " " + made + ": its floor at " + x + ", " + z + " has only " + sky + " of daylight");
                } else if (kopje.at(x, 0, z) == KopjeShape.AIR) {
                    helper.assertTrue(level.getBlockState(p.below()).getFluidState().isSource() && level.getBlockState(p.below(2)).is(Blocks.TUFF),
                            kind + " " + made + ": its pool at " + x + ", " + z + " is " + level.getBlockState(p.below()) + " on " + level.getBlockState(p.below(2)));
                }
            }
            for (long m : g.mouth()) { // the way in: room to stand, and the land before it no higher than its floor
                int x = BlockPos.getX(m), z = BlockPos.getZ(m);
                int[] out = KopjeShape.WAYS[g.way];
                helper.assertTrue(!level.getBlockState(foot.offset(x, 1, z)).isSolid(), kind + " " + made + ": its mouth is shut at " + x + ", " + z);
                if (kopje.at(x + out[0], 0, z + out[1]) == KopjeShape.AIR && !g.floor(x + out[0], z + out[1])) {
                    BlockState before = level.getBlockState(foot.offset(x + out[0], 0, z + out[1]));
                    helper.assertTrue(!before.isCollisionShapeFullBlock(level, foot.offset(x + out[0], 0, z + out[1])), kind + " " + made + ": " + before + " before its mouth");
                }
            }
            int things = 0;
            for (KopjeThings.Thing thing : kopje.things()) {
                if (thing.kind() == KopjeThings.Kind.GONG || thing.kind() == KopjeThings.Kind.ART) {
                    continue; // (the paintings and the gong: the other test)
                }
                BlockState there = level.getBlockState(foot.offset(thing.x(), thing.y(), thing.z()));
                helper.assertTrue(there.getBlock() == KopjePlacer.thing(thing).getBlock(), kind + " " + made + ": " + there + " for its " + thing);
                things++;
            }
            // the air of step 6 reads it from its blocks: its pool, roofs to drip from, sunlit rock on top, its sunbeams
            com.antcolonies.savanna.client.dust.LevelSteppe air = new com.antcolonies.savanna.client.dust.LevelSteppe();
            air.begin(level);
            int pools = 0, roofs = 0, shaded = 0, hot = 0;
            for (long c : g.floor()) {
                int x = BlockPos.getX(c), z = BlockPos.getZ(c);
                var read = air.read(foot.getX() + x, foot.getZ() + z);
                pools += read.pool() ? 1 : 0;
                boolean onTop = level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE, foot.getX() + x, foot.getZ() + z) > foot.getY() + 1;
                helper.assertTrue(!read.pool() || g.pool(x, z) || onTop, kind + " " + made + ": a pool read off its pool, at " + x + ", " + z); // (or a rain pool up on its rock)
                if (!g.shaft(x, z)) { // (under its roof, or at its mouth under the open sky)
                    boolean sky = level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE, foot.getX() + x, foot.getZ() + z) <= foot.getY() + 1;
                    helper.assertTrue(read.roof() || read.crown() || sky, kind + " " + made + ": no roof read over its floor at " + x + ", " + z + ": " + column(level, foot.offset(x, 0, z)));
                    roofs += read.roof() ? 1 : 0;
                    shaded += read.shaded() ? 1 : 0;
                }
            }
            int beams = 0, inGrotto = 0;
            StringBuilder outside = new StringBuilder();
            for (int x = -kopje.half - 2; x <= kopje.half + 2; x++) {
                for (int z = -kopje.half - 2; z <= kopje.half + 2; z++) {
                    var read = air.read(foot.getX() + x, foot.getZ() + z);
                    hot += read.hotRock() ? 1 : 0;
                    if (read.beam()) { // (the user: "make sure it doesnt clip through any blocks")
                        beams++;
                        inGrotto += g.floor(x, z) ? 1 : 0;
                        if (!g.floor(x, z)) {
                            outside.append(String.format(" [%d, %d: %.1f to %.0f up, %s]", x, z, read.ground() - foot.getY(), read.beamTop() - foot.getY(),
                                    column(level, BlockPos.containing(foot.getX() + x, read.ground(), foot.getZ() + z))));
                        }
                        String clips = sunbeamClips(level, foot.getX() + x, foot.getZ() + z, read);
                        helper.assertTrue(clips == null, kind + " " + made + ": the sunbeam at " + x + ", " + z + " shows in " + clips + "; its floor "
                                + (read.ground() - foot.getY()) + ", top " + (read.beamTop() - foot.getY()) + "; the column " + column(level, foot.offset(x, 0, z)) + "; west " + column(level, foot.offset(x - 1, 0, z)) + "; west 2 "
                                + column(level, foot.offset(x - 2, 0, z)));
                    }
                }
            }
            helper.assertTrue(hot > 0, kind + " " + made + ": no sunlit rock read on it");
            said.append(String.format("%s %d: %d floor cells, the darkest %d, %d of its things; the air reads %d pool, %d roofed cells (%d shaded), %d of sunlit rock, "
                    + "%d sunbeams (%d on its floor; elsewhere:%s), none in a block at any hour; ", kind, made, floors, least, things, pools, roofs, shaded, hot, beams,
                    inGrotto, outside));
            Forest.get(level).forgetInside(net.minecraft.world.phys.AABB.of(room.inflatedBy(16)));
            for (BlockPos p : BlockPos.betweenClosed(room.minX(), room.minY(), room.minZ(), room.maxX(), room.maxY(), room.maxZ())) {
                level.setBlock(p, (p.getY() < y ? Blocks.DIRT : Blocks.AIR).defaultBlockState(), 2 | 16);
            }
            grotto(helper, n + 1, said);
        });
    }

    /**
     * Where a sunbeam would show inside a block, or null: a grid of points over its two ribbons and the corners round every speck over a minute, each
     * looked up among the real blocks (as {@code client/SunbeamParticle} draws it, from the same numbers).
     */
    private static String sunbeamClips(ServerLevel level, int x, int z, com.antcolonies.savanna.client.dust.LevelSteppe.Read read) {
        double floor = read.ground(), top = read.beamTop(), cx = x + 0.5, cz = z + 0.5, h = Sunbeam.HALF;
        int steps = (int) Math.ceil((top - floor - Sunbeam.FOOT) * 8);
        for (int k = 0; k <= steps; k++) {
            double y = Math.min(top - 1e-4, floor + Sunbeam.FOOT + k / 8.0); // (every eighth of a block, and its very top)
            for (double s = -h; s <= h + 1e-9; s += h / 4) {
                if (!lit(level, cx + s, y, cz) || !lit(level, cx, y, cz + s)) {
                    return String.format("its ribbons at %.2f, %.2f up", s, y - floor);
                }
            }
        }
        double[] mote = new double[4];
        for (double s = 0; s < 60; s += 0.5) {
            for (int m = 0; m < Sunbeam.motes(top - floor); m++) {
                Sunbeam.mote(m, 7, s, floor, top, mote);
                for (int c = 0; c < 8; c++) {
                    double r = Sunbeam.MOTE_REACH;
                    if (!lit(level, cx + mote[0] + ((c & 1) == 0 ? -r : r), mote[1] + ((c & 2) == 0 ? -r : r), cz + mote[2] + ((c & 4) == 0 ? -r : r))) {
                        return String.format("a speck at %.2f, %.2f, %.2f", mote[0], mote[1] - floor, mote[2]);
                    }
                }
            }
        }
        return null;
    }

    /** Whether light may show at a point: in no block, no water. */
    private static boolean lit(ServerLevel level, double x, double y, double z) {
        BlockPos p = BlockPos.containing(x, y, z);
        BlockState s = level.getBlockState(p);
        return s.getFluidState().isEmpty() && !s.isSolidRender(level, p) && s.getCollisionShape(level, p).isEmpty();
    }

    /** The blocks of a column from its top down to {@code floor}, for a message. */
    private static String column(ServerLevel level, BlockPos floor) {
        StringBuilder s = new StringBuilder();
        int top = level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE, floor.getX(), floor.getZ());
        for (int y = top; y >= floor.getY() - 1; y--) {
            s.append(y - floor.getY()).append('=').append(net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(level.getBlockState(floor.atY(y)).getBlock()).getPath()).append(' ');
        }
        return s.toString();
    }

    /** Whether a grotto's floor column is trodden mud underfoot (not its pool, not a step of rock). */
    private static boolean kopjeFloor(Kopje k, int x, int z) {
        return k.at(x, 0, z) == KopjeShape.AIR && !(k.grotto.pool(x, z) && KopjePlacer.holds(k, x, z));
    }

    /**
     * The paintings and the gong: every kopje of the first 60 numbers with paintings has each on a wall of whole rock facing open air, and
     * a gong stands on whole rock; struck, a gong is heard (a sculk sensor 6 blocks off hears it), and a fig root falls with the rock it hung from.
     */
    @GameTest(template = "arena", timeoutTicks = 200)
    public static void paintingsHangOnRockAndAGongRings(GameTestHelper helper) {
        int art = 0, gongs = 0;
        for (int i = 0; i < 60; i++) {
            KopjeShape.Kind kind = KopjeShape.Kind.values()[i % KopjeShape.Kind.values().length];
            Kopje k = Kopje.of(KopjeStructure.numbered(kind, i));
            for (KopjeThings.Thing t : k.things()) {
                if (t.kind() == KopjeThings.Kind.ART) {
                    int[] w = KopjeShape.WAYS[t.way()];
                    helper.assertTrue(k.at(t.x() - w[0], t.y(), t.z() - w[1]) == KopjeShape.FULL && k.at(t.x(), t.y(), t.z()) == KopjeShape.AIR
                            && k.at(t.x() + w[0], t.y(), t.z() + w[1]) == KopjeShape.AIR, kind + " " + i + ": a painting not on a wall, " + t);
                    art++;
                } else if (t.kind() == KopjeThings.Kind.GONG) {
                    helper.assertTrue(k.at(t.x(), t.y() - 1, t.z()) == KopjeShape.FULL && k.at(t.x(), t.y(), t.z()) == KopjeShape.AIR, kind + " " + i + ": a gong not on rock, " + t);
                    gongs++;
                }
            }
        }
        helper.assertTrue(art > 0 && gongs > 0, "the first 60 kopjes have " + art + " paintings and " + gongs + " gongs");
        int paintings = art, rang = gongs;
        for (int x = 0; x < 12; x++) {
            for (int z = 0; z < 12; z++) {
                helper.setBlock(new BlockPos(x, 1, z), Blocks.STONE);
            }
        }
        BlockPos gong = new BlockPos(3, 2, 3), sensor = new BlockPos(9, 2, 3);
        helper.setBlock(gong, KopjeBlocks.ROCK_GONG.get().lying(Direction.NORTH, RockGongBlock.Pitch.LOW));
        helper.setBlock(sensor, Blocks.SCULK_SENSOR);
        helper.setBlock(new BlockPos(6, 6, 8), Blocks.STONE);
        for (int y = 5; y >= 3; y--) {
            BlockPos p = new BlockPos(6, y, 8);
            helper.setBlock(p, KopjeBlocks.CAVE_ROOT.get().defaultBlockState().setValue(CaveRootBlock.PART, y == 3 ? CaveRootBlock.Part.TIP : y == 5 ? CaveRootBlock.Part.TOP : CaveRootBlock.Part.MID));
        }
        helper.runAfterDelay(25, () -> {
            helper.useBlock(gong);
            helper.runAfterDelay(15, () -> {
                helper.assertTrue(helper.getBlockState(sensor).getValue(SculkSensorBlock.PHASE) != SculkSensorPhase.INACTIVE, "nobody heard the gong");
                helper.setBlock(new BlockPos(6, 6, 8), Blocks.AIR);
                helper.runAfterDelay(5, () -> {
                    for (int y = 3; y <= 5; y++) {
                        helper.assertBlockNotPresent(KopjeBlocks.CAVE_ROOT.get(), new BlockPos(6, y, 8));
                    }
                    SavannaMod.LOGGER.info("[kopjes] in the first 60: {} paintings, {} gongs", paintings, rang);
                    helper.succeed();
                });
            });
        });
    }

    /**
     * The rocky steppe's flat granite has small pools worn in it, whole granite all round each, and laid again on the same ground nothing
     * more changes; a pool fills and dries as one, and no water runs out.
     */
    @GameTest(template = "arena", timeoutTicks = 200, skyAccess = true)
    public static void rainPoolsLieInTheFlatGranite(GameTestHelper helper) {
        WarthogBurrowTests.deepField(helper, 0, 0, 48, 48, 4);
        ServerLevel level = helper.getLevel();
        BlockPos a = helper.absolutePos(new BlockPos(0, GRASS, 0)), b = helper.absolutePos(new BlockPos(47, GRASS, 47));
        int x0 = (Math.min(a.getX(), b.getX()) + 15) & ~15, z0 = (Math.min(a.getZ(), b.getZ()) + 15) & ~15, y = a.getY(), tried = 0;
        Drylands.Corners none = Drylands.Corners.all(0), driest = Drylands.Corners.all(1), deep = Drylands.Corners.all(60);
        List<BlockPos> beds = List.of();
        for (long seed = 1; beds.size() < 4 && seed < 400; seed++, tried++) {
            for (BlockPos p : BlockPos.betweenClosed(x0, y - 3, z0, x0 + 15, y + 1, z0 + 15)) {
                level.setBlock(p, (p.getY() > y ? Blocks.AIR : p.getY() == y ? Blocks.GRASS_BLOCK : Blocks.DIRT).defaultBlockState(), 2);
            }
            DryGroundFeature.lay(level, x0, z0, seed, driest, none, none, deep, true);
            for (BlockPos p : BlockPos.betweenClosed(x0, y - 1, z0, x0 + 15, y - 1, z0 + 15)) {
                if (level.getBlockState(p).is(GroundBlocks.ROCK_POOL.get())) {
                    beds = RockPoolBlock.floor(level, p);
                }
            }
        }
        helper.assertTrue(beds.size() >= 4, "no pool of 4 blocks in " + tried + " chunks of flat granite");
        for (BlockPos bed : beds) {
            for (Direction way : Direction.Plane.HORIZONTAL) {
                BlockPos side = bed.relative(way).above();
                helper.assertTrue(beds.contains(side.below()) || level.getBlockState(side).is(GroundBlocks.BEDROCK_PAVEMENT.get()), "a pool's side is " + level.getBlockState(side));
            }
        }
        List<BlockPos> pool = beds;
        RockPoolBlock.fill(level, pool.get(0), true);
        helper.assertTrue(RockPoolBlock.fill(level, pool.get(0), false) == pool.size(), "a pool does not dry up as one");
        helper.assertTrue(RockPoolBlock.fill(level, pool.get(0), true) == pool.size(), "a pool does not fill as one");
        pool.forEach(p -> level.scheduleTick(p.above(), net.minecraft.world.level.material.Fluids.WATER, 1));
        helper.runAfterDelay(40, () -> {
            for (BlockPos p : BlockPos.betweenClosed(x0 - 1, y, z0 - 1, x0 + 16, y + 1, z0 + 16)) {
                helper.assertTrue(level.getBlockState(p).getFluidState().isEmpty() || pool.contains(p.below()) || level.getBlockState(p.below()).is(GroundBlocks.ROCK_POOL.get()),
                        "water ran out of a pool");
            }
            RockPoolBlock.fill(level, pool.get(0), false);
            for (BlockPos p : pool) {
                helper.assertTrue(level.getBlockState(p.above()).isAir(), "a dried pool holds " + level.getBlockState(p.above()));
            }
            helper.succeed();
        });
    }

    /**
     * The kopjes planned as world generation plans them, at the structure set's own places in the rocky steppe of the survey seeds: none nearer its
     * neighbour than "far apart" lets it, nearly all of those well inside their land standing; how many of each kind, why a place stays empty, how far it is to the
     * nearest one, and what the planning costs.
     */
    @GameTest(template = "arena", timeoutTicks = 800, batch = "savanna_maps")
    public static void kopjesStandFarApartInTheRockySteppe(GameTestHelper helper) {
        var level = helper.getLevel();
        var registries = level.registryAccess();
        var set = registries.registryOrThrow(Registries.STRUCTURE_SET).get(ResourceLocation.fromNamespaceAndPath(SavannaMod.MODID, "kopjes"));
        helper.assertTrue(set != null, "no structure set for the kopjes");
        var structure = set.structures().get(0).structure().value();
        var grid = (RandomSpreadStructurePlacement) set.placement();
        int s = grid.spacing(), places = 0, groups = 0, planned = 0, heroes = 0, stand = 0;
        double closest = 1e9, farthest = 0;
        long nanos = 0, slowest = 0;
        Map<String, Integer> kinds = new TreeMap<>(), fates = new TreeMap<>(), trees = new TreeMap<>();
        for (long seed : SavannaWorldTests.GROUND_SEEDS) {
            Climate.Sampler sampler = BiomeMaps.sampler(registries, seed);
            MultiNoiseBiomeSource source = BiomeMaps.bigSavannaSource(registries, seed);
            BiomeMaps.Ground ground = BiomeMaps.ground(registries, source, seed, level);
            List<BlockPos> feet = new ArrayList<>();
            int here = 0, wide = BiomeMaps.HALF / (16 * s);
            for (int gx = -wide; gx <= wide && here < 60; gx++) {
                for (int gz = -wide; gz <= wide && here < 60; gz++) {
                    var chunk = grid.getPotentialStructureChunk(seed, gx * s, gz * s);
                    if (!source.getNoiseBiome(QuartPos.fromSection(chunk.x) + 2, QuartPos.fromBlock(com.antcolonies.savanna.worldgen.SavannaSpawn.SAMPLE_Y),
                            QuartPos.fromSection(chunk.z) + 2, sampler).is(Drylands.ROCKY_STEPPE)) {
                        continue;
                    }
                    here++;
                    for (Kopjes.Place place : KopjeStructure.group(seed, chunk)) {
                        planned++;
                        fates.merge(KopjeStructure.fate(place, source, ground.generator(), level, ground.random(), seed), 1, Integer::sum);
                    }
                    var context = new Structure.GenerationContext(registries, ground.generator(), source, ground.random(), level.getStructureManager(), seed, chunk, level,
                            structure.biomes()::contains);
                    long start = System.nanoTime();
                    var stub = structure.findValidGenerationPoint(context);
                    long took = System.nanoTime() - start;
                    nanos += took;
                    slowest = Math.max(slowest, took);
                    if (stub.isEmpty()) {
                        continue;
                    }
                    groups++;
                    for (var piece : stub.get().getPiecesBuilder().build().pieces()) {
                        BoundingBox box = piece.getBoundingBox();
                        farthest = Math.max(farthest, Math.max(Math.max((box.maxX() >> 4) - chunk.x, chunk.x - (box.minX() >> 4)), Math.max((box.maxZ() >> 4) - chunk.z, chunk.z - (box.minZ() >> 4))));
                        if (piece instanceof com.antcolonies.savanna.worldgen.GiantTreePiece tree) {
                            trees.merge(tree.pick().kind(), 1, Integer::sum);
                            continue;
                        }
                        KopjePiece kopje = (KopjePiece) piece;
                        BlockPos foot = kopje.foot();
                        for (BlockPos other : feet) {
                            closest = Math.min(closest, Math.hypot(foot.getX() - other.getX(), foot.getZ() - other.getZ()));
                        }
                        feet.add(foot);
                        stand++;
                        heroes += kopje.pick().kind().hero ? 1 : 0;
                        kinds.merge(kopje.pick().kind().name().toLowerCase(java.util.Locale.ROOT), 1, Integer::sum);
                    }
                }
            }
            places += here;
        }
        double km2 = places * Math.pow(16 * s, 2) / 1e6;
        String report = String.format("%d places in the rocky steppe (%.1f km2): %d groups; %d kopjes of %d planned (%.0f a km2), %d heroes, %s; what became of them: %s; their trees %s; the nearest two %.1f apart, "
                + "the farthest block %.0f chunks from its start; %.1f ms a place, %.0f at most", places, km2, groups, stand, planned, stand / km2, heroes, kinds,
                fates, trees, closest, farthest, nanos / 1e6 / Math.max(1, places), slowest / 1e6);
        SavannaMod.LOGGER.info("[biome maps] kopjes: {}", report);
        helper.assertTrue(trees.getOrDefault("rock_fig", 0) * 4 > stand && trees.getOrDefault("corkwood", 0) * 2 > stand, "too few trees at the kopjes: " + report);
        helper.assertTrue(places >= 40, "too little rocky steppe on the survey maps to judge: " + report);
        helper.assertTrue(closest >= 18 && farthest <= 8, "kopjes too near each other, or too far from their start: " + report);
        helper.assertTrue(stand == fates.getOrDefault("stands", 0) && stand * 100 >= (planned - fates.getOrDefault("outside", 0) - fates.getOrDefault("edge", 0)) * 90, "too few of the kopjes well inside their land stand: " + report);
        helper.assertTrue(heroes * 100 > stand * 25 && heroes * 100 < stand * 55 && kinds.size() == 6, "the shapes' shares are off: " + report);
        helper.succeed();
    }

    /** The steppe's lone baobabs planned as world generation plans them on the same maps: how many stand, none within reach of a kopje, every one on the flat granite. */
    @GameTest(template = "arena", timeoutTicks = 800, batch = "savanna_maps")
    public static void baobabsStandAloneOnTheSteppesFlatRock(GameTestHelper helper) {
        var level = helper.getLevel();
        var registries = level.registryAccess();
        var sets = registries.registryOrThrow(Registries.STRUCTURE_SET);
        var set = sets.get(ResourceLocation.fromNamespaceAndPath(SavannaMod.MODID, "steppe_baobabs"));
        var kopjes = (RandomSpreadStructurePlacement) sets.get(ResourceLocation.fromNamespaceAndPath(SavannaMod.MODID, "kopjes")).placement();
        var structure = set.structures().get(0).structure().value();
        var grid = (RandomSpreadStructurePlacement) set.placement();
        int s = grid.spacing(), places = 0, stand = 0;
        double nearest = 1e9;
        long nanos = 0, slowest = 0;
        for (long seed : SavannaWorldTests.GROUND_SEEDS) {
            Climate.Sampler sampler = BiomeMaps.sampler(registries, seed);
            MultiNoiseBiomeSource source = BiomeMaps.bigSavannaSource(registries, seed);
            BiomeMaps.Ground ground = BiomeMaps.ground(registries, source, seed, level);
            int here = 0, wide = BiomeMaps.HALF / (16 * s);
            for (int gx = -wide; gx <= wide && here < 40; gx++) {
                for (int gz = -wide; gz <= wide && here < 40; gz++) {
                    var chunk = grid.getPotentialStructureChunk(seed, gx * s, gz * s);
                    if (!source.getNoiseBiome(QuartPos.fromSection(chunk.x) + 2, QuartPos.fromBlock(com.antcolonies.savanna.worldgen.SavannaSpawn.SAMPLE_Y),
                            QuartPos.fromSection(chunk.z) + 2, sampler).is(Drylands.ROCKY_STEPPE)) {
                        continue;
                    }
                    here++;
                    var context = new Structure.GenerationContext(registries, ground.generator(), source, ground.random(), level.getStructureManager(), seed, chunk, level,
                            structure.biomes()::contains);
                    long start = System.nanoTime();
                    var stub = structure.findValidGenerationPoint(context);
                    long took = System.nanoTime() - start;
                    nanos += took;
                    slowest = Math.max(slowest, took);
                    if (stub.isEmpty()) {
                        continue;
                    }
                    stand++;
                    var tree = (com.antcolonies.savanna.worldgen.GiantTreePiece) stub.get().getPiecesBuilder().build().pieces().get(0);
                    BlockPos foot = tree.foot();
                    helper.assertTrue(tree.pick().kind().equals("baobab") && com.antcolonies.savanna.worldgen.DryGround.steppe(seed, foot.getX(), foot.getZ(), 1, 60)
                            == com.antcolonies.savanna.worldgen.DryGround.Kind.PAVEMENT, "a " + tree.pick().kind() + " off the flat rock at " + foot.toShortString());
                    int ks = kopjes.spacing();
                    for (int kx = -2; kx <= 2; kx++) {
                        for (int kz = -2; kz <= 2; kz++) {
                            for (Kopjes.Place k : KopjeStructure.group(seed, kopjes.getPotentialStructureChunk(seed, (foot.getX() >> 4) + kx * ks, (foot.getZ() >> 4) + kz * ks))) {
                                nearest = Math.min(nearest, Math.hypot(k.x() - foot.getX(), k.z() - foot.getZ()));
                            }
                        }
                    }
                }
            }
            places += here;
        }
        String report = String.format("%d places in the rocky steppe (%.1f km2): %d baobabs, one to %.0f blocks square; the nearest kopje %.0f off; %.1f ms a place, %.0f at most", places,
                places * Math.pow(16 * s, 2) / 1e6, stand, 16 * s * Math.sqrt(places / (double) Math.max(1, stand)), nearest, nanos / 1e6 / Math.max(1, places), slowest / 1e6);
        SavannaMod.LOGGER.info("[biome maps] the steppe's baobabs: {}", report);
        helper.assertTrue(stand * 4 > places && nearest >= 28, "baobabs too rare, or too near a kopje: " + report);
        helper.succeed();
    }

    /**
     * Shallow Kopje Caverns (Step 7) placed chunk by chunk in two orders from their saved piece:
     * identical blocks regardless of chunk order, open Sun-Shaft Sinkhole skylight, held Rimstone Pools,
     * Kitum Salt Gallery pillars/crusts/veins/murals, and {@link LevelSteppe} cavern roof &amp; pool detection.
     */
    @GameTest(template = "arena", timeoutTicks = 400, skyAccess = true)
    public static void aKopjeCavernStandsWholeWithSkylightRimstonePoolsAndSaltGallery(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos middle = helper.absolutePos(new BlockPos(32, GRASS + 1, 32));
        int surfaceY = middle.getY() + 18; // leave plenty of solid stone underground inside the flat arena
        KopjeCavernShape.Archetype[] archetypes = KopjeCavernShape.Archetype.values();
        StringBuilder summary = new StringBuilder();

        for (int idx = 0; idx < archetypes.length; idx++) {
            KopjeCavernShape.Archetype arch = archetypes[idx];
            int seed = 104729 + idx * 17;
            int turn = idx & 3;
            int halfX = (turn & 1) == 0 ? KopjeCavernShape.SX / 2 : KopjeCavernShape.SZ / 2;
            int halfZ = (turn & 1) == 0 ? KopjeCavernShape.SZ / 2 : KopjeCavernShape.SX / 2;
            BlockPos origin = new BlockPos(middle.getX() - halfX, surfaceY, middle.getZ() - halfZ);

            KopjeCavernPiece made = new KopjeCavernPiece(arch, seed, turn, origin);
            CompoundTag saved = made.createTag(StructurePieceSerializationContext.fromLevel(level));
            KopjeCavernPiece piece = new KopjeCavernPiece(saved);
            helper.assertTrue(piece.archetype() == arch && piece.seed() == seed && piece.turn() == turn && piece.origin().equals(origin),
                    arch + ": round-trip NBT mismatch");

            BoundingBox box = KopjeCavernPlacer.box(origin, turn);
            List<Map<BlockPos, BlockState>> runs = new ArrayList<>();
            for (int order = 0; order < 2; order++) {
                for (BlockPos p : BlockPos.betweenClosed(box.minX() - 1, box.minY() - 1, box.minZ() - 1, box.maxX() + 1, surfaceY + 4, box.maxZ() + 1)) {
                    BlockState fill = p.getY() > surfaceY ? Blocks.AIR.defaultBlockState()
                            : p.getY() == surfaceY ? GroundBlocks.STEPPE_GRIT.get().defaultBlockState()
                            : Blocks.STONE.defaultBlockState();
                    level.setBlock(p, fill, 2 | 16);
                }
                List<int[]> chunks = new ArrayList<>();
                for (int cx = box.minX() >> 4; cx <= box.maxX() >> 4; cx++) {
                    for (int cz = box.minZ() >> 4; cz <= box.maxZ() >> 4; cz++) {
                        chunks.add(new int[] {cx, cz});
                    }
                }
                if (order == 1) {
                    java.util.Collections.reverse(chunks);
                }
                for (int[] c : chunks) {
                    BoundingBox part = new BoundingBox(c[0] << 4, level.getMinBuildHeight(), c[1] << 4, (c[0] << 4) + 15, level.getMaxBuildHeight() - 1, (c[1] << 4) + 15);
                    piece.postProcess(NewLandView.of(level, (c[0] - 1) << 4, (c[1] - 1) << 4), level.structureManager(),
                            level.getChunkSource().getGenerator(), level.random, part, new net.minecraft.world.level.ChunkPos(c[0], c[1]), origin);
                }
                Map<BlockPos, BlockState> snap = new HashMap<>();
                for (BlockPos p : BlockPos.betweenClosed(box.minX(), box.minY(), box.minZ(), box.maxX(), surfaceY + 4, box.maxZ())) {
                    snap.put(p.immutable(), level.getBlockState(p));
                }
                runs.add(snap);
            }
            for (Map.Entry<BlockPos, BlockState> e : runs.get(0).entrySet()) {
                helper.assertTrue(e.getValue() == runs.get(1).get(e.getKey()),
                        arch + ": chunk order mismatch at " + e.getKey().toShortString() + " (" + e.getValue() + " vs " + runs.get(1).get(e.getKey()) + ")");
            }

            int travertine = 0, wetTravertine = 0, waterOnWet = 0, saltPillars = 0, saltCrusts = 0, saltVeins = 0, murals = 0, seepCurtains = 0, seepCress = 0;
            for (BlockPos p : BlockPos.betweenClosed(box.minX(), box.minY(), box.minZ(), box.maxX(), surfaceY + 4, box.maxZ())) {
                BlockState s = level.getBlockState(p);
                if (s.is(KopjeBlocks.TRAVERTINE_RIMSTONE.get()) || s.is(KopjeBlocks.TRAVERTINE_RIMSTONE_SLAB.get())) travertine++;
                if (s.is(KopjeBlocks.WET_TRAVERTINE.get())) {
                    wetTravertine++;
                    if (level.getBlockState(p.above()).getFluidState().isSource()) waterOnWet++;
                }
                if (s.is(KopjeBlocks.SALT_PILLAR.get())) saltPillars++;
                if (s.is(KopjeBlocks.SALT_CRUST.get())) saltCrusts++;
                if (s.is(KopjeBlocks.SALT_VEIN.get())) saltVeins++;
                if (s.is(KopjeBlocks.ROCK_ART.get())) murals++;
                if (s.is(KopjeBlocks.CAVE_SEEP_CURTAIN.get())) seepCurtains++;
                if (s.is(KopjeBlocks.SEEP_CRESS.get())) seepCress++;
            }
            helper.assertTrue(travertine > 10 && wetTravertine > 4 && waterOnWet > 4,
                    arch + ": missing rimstone pools (travertine=" + travertine + ", wet=" + wetTravertine + ", water=" + waterOnWet + ")");
            helper.assertTrue(saltPillars > 2 && saltCrusts > 0 && saltVeins > 0 && murals >= 1,
                    arch + ": missing salt gallery/murals (pillars=" + saltPillars + ", crusts=" + saltCrusts + ", veins=" + saltVeins + ", murals=" + murals + ")");
            helper.assertTrue(seepCurtains > 0 && seepCress > 0,
                    arch + ": missing wet flora/seep curtains (curtains=" + seepCurtains + ", cress=" + seepCress + ")");

            // Check skylight is open directly to sky and LevelSteppe detects cavern roofs
            KopjeCavernShape shape = KopjeCavernShape.generate(arch, seed);
            int openSkyCols = 0, roofCols = 0;
            LevelSteppe air = new LevelSteppe();
            air.begin(level);
            for (int gz = 0; gz < KopjeCavernShape.SZ; gz++) {
                for (int gx = 0; gx < KopjeCavernShape.SX; gx++) {
                    int wx = KopjeCavernPlacer.worldX(origin, gx, gz, turn);
                    int wz = KopjeCavernPlacer.worldZ(origin, gx, gz, turn);
                    if (shape.isSkylightColumn(gx, gz)) {
                        boolean clear = true;
                        for (int wy = surfaceY; wy <= surfaceY + 4; wy++) {
                            if (level.getBlockState(new BlockPos(wx, wy, wz)).blocksMotion()) {
                                clear = false;
                                break;
                            }
                        }
                        if (clear) openSkyCols++;
                    }
                    if (air.read(wx, wz).roof()) {
                        roofCols++;
                    }
                }
            }
            helper.assertTrue(openSkyCols >= 5, arch + ": skylight not open (" + openSkyCols + " clear columns)");
            helper.assertTrue(roofCols >= 20, arch + ": LevelSteppe missed cavern roofs (" + roofCols + " roof columns)");
            summary.append(String.format("%s[sky=%d,roof=%d,pool=%d,pillars=%d,murals=%d] ", arch.name(), openSkyCols, roofCols, waterOnWet, saltPillars, murals));
        }

        // Clean up test volume
        for (BlockPos p : BlockPos.betweenClosed(middle.getX() - 32, middle.getY() - 2, middle.getZ() - 32, middle.getX() + 32, surfaceY + 5, middle.getZ() + 32)) {
            level.setBlock(p, (p.getY() < middle.getY() ? Blocks.DIRT : Blocks.AIR).defaultBlockState(), 2 | 16);
        }
        SavannaMod.LOGGER.info("[kopje caverns] placed cleanly: {}", summary);
        helper.succeed();
    }

    /** Shallow Kopje Caverns planned on the real survey maps: every Rocky Steppe spawns natural caverns without colliding with kopjes. */
    @GameTest(template = "arena", timeoutTicks = 800, batch = "savanna_maps")
    public static void kopjeCavernsSpawnAcrossTheRockySteppeOnTheSurveyMaps(GameTestHelper helper) {
        var level = helper.getLevel();
        var registries = level.registryAccess();
        var sets = registries.registryOrThrow(Registries.STRUCTURE_SET);
        var set = sets.get(ResourceLocation.fromNamespaceAndPath(SavannaMod.MODID, "kopje_caverns"));
        helper.assertTrue(set != null, "missing structure_set antcolonies:kopje_caverns");
        var structure = set.structures().get(0).structure().value();
        var grid = (RandomSpreadStructurePlacement) set.placement();
        int s = grid.spacing(), places = 0, stand = 0;
        Map<String, Integer> archetypes = new TreeMap<>();
        long nanos = 0, slowest = 0;
        for (long seed : SavannaWorldTests.GROUND_SEEDS) {
            Climate.Sampler sampler = BiomeMaps.sampler(registries, seed);
            MultiNoiseBiomeSource source = BiomeMaps.bigSavannaSource(registries, seed);
            BiomeMaps.Ground ground = BiomeMaps.ground(registries, source, seed, level);
            int here = 0, wide = BiomeMaps.HALF / (16 * s);
            for (int gx = -wide; gx <= wide && here < 40; gx++) {
                for (int gz = -wide; gz <= wide && here < 40; gz++) {
                    var chunk = grid.getPotentialStructureChunk(seed, gx * s, gz * s);
                    if (!source.getNoiseBiome(QuartPos.fromSection(chunk.x) + 2, QuartPos.fromBlock(com.antcolonies.savanna.worldgen.SavannaSpawn.SAMPLE_Y),
                            QuartPos.fromSection(chunk.z) + 2, sampler).is(Drylands.ROCKY_STEPPE)) {
                        continue;
                    }
                    here++;
                    var context = new Structure.GenerationContext(registries, ground.generator(), source, ground.random(), level.getStructureManager(), seed, chunk, level,
                            structure.biomes()::contains);
                    long start = System.nanoTime();
                    var stub = structure.findValidGenerationPoint(context);
                    long took = System.nanoTime() - start;
                    nanos += took;
                    slowest = Math.max(slowest, took);
                    if (stub.isEmpty()) {
                        continue;
                    }
                    stand++;
                    var piece = (KopjeCavernPiece) stub.get().getPiecesBuilder().build().pieces().get(0);
                    archetypes.merge(piece.archetype().name().toLowerCase(java.util.Locale.ROOT), 1, Integer::sum);
                }
            }
            places += here;
        }
        double km2 = places * Math.pow(16 * s, 2) / 1e6;
        double per500 = (stand / Math.max(0.01, km2)) * 0.25; // 500x500m = 0.25 km^2
        String report = String.format("%d places in the rocky steppe (%.1f km2): %d caverns (%.1f per 500x500 steppe), archetypes=%s; %.1f ms a place, %.0f at most",
                places, km2, stand, per500, archetypes, nanos / 1e6 / Math.max(1, places), slowest / 1e6);
        SavannaMod.LOGGER.info("[biome maps] kopje caverns: {}", report);
        helper.assertTrue(places >= 20 && stand >= 8, "too few kopje caverns spawned in rocky steppe: " + report);
        helper.assertTrue(archetypes.size() >= 2, "missing cavern archetype variety: " + report);
        helper.succeed();
    }
}
