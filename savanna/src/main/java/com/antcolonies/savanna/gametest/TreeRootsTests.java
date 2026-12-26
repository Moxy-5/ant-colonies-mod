package com.antcolonies.savanna.gametest;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import com.antcolonies.cubes.CubeDig;
import com.antcolonies.cubes.CubeMask;
import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.block.TreeRootsBlockEntity;
import com.antcolonies.savanna.registry.GroundBlocks;
import com.antcolonies.savanna.registry.RootBlocks;
import com.antcolonies.savanna.tree.TreeStage;
import com.antcolonies.savanna.worldgen.FloodplainTreePiece;
import com.antcolonies.savanna.worldgen.FloodplainTreeStructure;
import com.antcolonies.savanna.worldgen.TreePlacer;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.data.worldgen.features.TreeFeatures;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ImposterProtoChunk;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.storage.ChunkSerializer;
import net.minecraft.world.level.chunk.storage.RegionStorageInfo;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** The soil full of roots under our trees, and the thin roots it leaves when it is dug (docs/plans/tree-roots.md): what could break unseen. */
@GameTestHolder(SavannaMod.MODID)
@PrefixGameTestTemplate(false)
public class TreeRootsTests {
    private static final int TOP = 9;

    /** Turf on two of red earth on dirt, new each time. */
    private static void ground(GameTestHelper helper, int x0, int x1) {
        for (int x = x0; x <= x1; x++) {
            for (int z = 20; z <= 44; z++) {
                for (int y = 1; y <= TOP; y++) {
                    helper.setBlock(x, y, z, y == TOP ? Blocks.GRASS_BLOCK : y > TOP - 3 ? GroundBlocks.RED_EARTH.get() : Blocks.DIRT);
                }
                for (int y = TOP + 1; y < TOP + 6; y++) {
                    helper.setBlock(x, y, z, Blocks.AIR);
                }
            }
        }
    }

    private static boolean isRooted(BlockState state) {
        return state.is(RootBlocks.ROOTED_DIRT.get()) || state.is(RootBlocks.ROOTED_RED_EARTH.get());
    }

    private static Set<BlockPos> rooted(GameTestHelper helper, int x0, int x1) {
        Set<BlockPos> found = new HashSet<>();
        for (BlockPos at : BlockPos.betweenClosed(x0, 1, 20, x1, TOP, 44)) {
            if (isRooted(helper.getBlockState(at))) {
                found.add(at.immutable());
            }
        }
        return found;
    }

    /** Every kind of tree of ours that new land puts down, chunk by chunk, has roots in its soil, the same whichever chunk comes first; Minecraft's oak has none. */
    @GameTest(template = "arena", timeoutTicks = 100)
    public static void onlyOurTreesRootTheirSoil(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos middle = new BlockPos(32, TOP + 1, 32), foot = helper.absolutePos(middle);
        for (String kind : KINDS) {
            FloodplainTreeStructure.Tree plain = kind.equals("fig") || kind.equals("doum") ? new FloodplainTreeStructure.Tree(kind, 5, "grown", foot) : null;
            TreePlacer.Placed tree = plain != null ? null : TreePlacer.placed(kind, 5, 1, kind.equals("leadwood") ? TreeStage.SNAG : TreeStage.LIVING);
            BoundingBox box = plain != null ? FloodplainTreePiece.shape(plain).box(foot) : tree.box(foot);
            List<BoundingBox> chunks = new ArrayList<>();
            for (int cx = foot.getX() - 16 >> 4; cx <= foot.getX() + 16 >> 4; cx++) {
                for (int cz = foot.getZ() - 16 >> 4; cz <= foot.getZ() + 16 >> 4; cz++) {
                    chunks.add(new BoundingBox(cx << 4, box.minY(), cz << 4, (cx << 4) + 15, box.maxY(), (cz << 4) + 15));
                }
            }
            Set<BlockPos> before = null;
            for (List<BoundingBox> order : List.of(chunks, chunks.reversed())) {
                ground(helper, 20, 44);
                for (BoundingBox chunk : order) {
                    if (plain != null) {
                        FloodplainTreePiece.putDown(level, plain, chunk);
                    } else {
                        TreePlacer.place(level, tree, foot, chunk, Block.UPDATE_CLIENTS);
                    }
                }
                Set<BlockPos> now = rooted(helper, 20, 44);
                helper.assertTrue(now.size() >= 20, kind + ": only " + now.size() + " blocks of its soil have roots");
                helper.assertTrue(now.stream().allMatch(at -> at.getY() < TOP || !helper.getBlockState(at.above()).isAir()), kind + ": roots lie bare on the ground");
                helper.assertTrue(now.stream().anyMatch(at -> helper.getBlockState(at).is(RootBlocks.ROOTED_RED_EARTH.get()))
                        && now.stream().anyMatch(at -> helper.getBlockState(at).is(RootBlocks.ROOTED_DIRT.get())), kind + ": red earth and dirt should each keep their colour");
                helper.assertTrue(before == null || before.equals(now), kind + ": other soil when its chunks are made the other way round");
                before = now;
            }
            clear(helper);
        }
        ground(helper, 20, 44);
        var oak = level.registryAccess().registryOrThrow(Registries.CONFIGURED_FEATURE).getOrThrow(TreeFeatures.OAK);
        boolean grew = false;
        for (int seed = 0; seed < 10 && !grew; seed++) {
            grew = oak.place(level, level.getChunkSource().getGenerator(), RandomSource.create(seed), foot);
        }
        helper.assertTrue(grew && helper.getBlockState(middle).is(Blocks.OAK_LOG), "Minecraft's oak did not grow");
        helper.assertTrue(rooted(helper, 20, 44).isEmpty(), "Minecraft's oak has our roots");
        clear(helper);
        helper.succeed();
    }

    private static void clear(GameTestHelper helper) {
        for (BlockPos at : BlockPos.betweenClosed(2, TOP + 1, 2, 61, 30, 61)) {
            if (!helper.getBlockState(at).isAir() && !helper.getBlockState(at).is(Blocks.BARRIER)) {
                helper.getLevel().setBlock(helper.absolutePos(at), Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
            }
        }
    }

    /** Taken whole or cube by cube, rooted soil leaves roots where something is over them, and is dropped as ever; they go with their hold, and are in the world's file. */
    @GameTest(template = "arena", timeoutTicks = 100)
    public static void dugSoilLeavesRootsThatHang(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockState soil = RootBlocks.ROOTED_RED_EARTH.get().defaultBlockState();
        BlockPos whole = new BlockPos(6, 4, 6), cubes = whole.east(2), bare = whole.east(4), held = whole.east(6), begun = whole.east(8), termites = whole.east(10);
        for (BlockPos at : List.of(whole, cubes, bare, held, begun, termites)) {
            helper.setBlock(at, soil);
            helper.setBlock(at.above(), at == bare ? Blocks.STONE.defaultBlockState() : soil);
        }
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        player.setGameMode(GameType.SURVIVAL);
        player.moveTo(Vec3.atBottomCenterOf(helper.absolutePos(held.offset(2, 0, 4))));
        for (BlockPos at : List.of(whole, bare, held, begun)) {
            if (at == begun) {
                CubeDig.dig(level, null, helper.absolutePos(at), 0xFFFFL, null, null, CubeDig.NO_VERSION);
            }
            helper.assertTrue(player.gameMode.destroyBlock(helper.absolutePos(at)), "the player could not dig");
        }
        CubeDig.dig(level, null, helper.absolutePos(cubes), 0xFFFFL, null, null, CubeDig.NO_VERSION);
        CubeDig.dig(level, null, helper.absolutePos(cubes), CubeMask.FULL, null, null, CubeDig.NO_VERSION);
        level.removeBlock(helper.absolutePos(termites), false); // (as a gallery is dug)
        helper.runAfterDelay(5, () -> {
            for (BlockPos at : List.of(whole, cubes, held, begun)) {
                helper.assertBlockPresent(RootBlocks.TREE_ROOTS.get(), at);
            }
            helper.assertBlockPresent(Blocks.AIR, bare);
            helper.assertBlockPresent(Blocks.AIR, termites);
            helper.assertTrue(level.getEntitiesOfClass(ItemEntity.class, new AABB(helper.absolutePos(whole)).inflate(2.0)).stream().anyMatch(i -> i.getItem().is(soil.getBlock().asItem())),
                    "the soil was not dropped");
            BlockPos at = helper.absolutePos(whole);
            CompoundTag saved = ChunkSerializer.write(level, level.getChunkAt(at));
            LevelChunk back = ((ImposterProtoChunk) ChunkSerializer.read(level, level.getPoiManager(), new RegionStorageInfo("test", level.dimension(), "chunk"),
                    new ChunkPos(at), saved)).getWrapped();
            back.runPostLoad();
            helper.assertTrue(back.getBlockState(at) == level.getBlockState(at) && back.getBlockEntity(at) instanceof TreeRootsBlockEntity, "the roots were not saved");
            player.discard();
            helper.setBlock(held.above(), Blocks.AIR);
            helper.assertBlockPresent(Blocks.AIR, held);
            helper.succeed();
        });
    }

    /** One of each way a tree is worked out and put down. */
    private static final String[] KINDS = {"baobab", "umbrella_thorn_v2", "leadwood", "shepherds_tree", "corkwood", "river_willow", "mopane", "fig", "doum"};
}
