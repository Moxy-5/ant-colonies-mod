package com.antcolonies.savanna.gametest;

import com.antcolonies.cubes.CubeDig;
import com.antcolonies.cubes.CubeMask;
import com.antcolonies.cubes.CutSoilBlock;
import com.antcolonies.cubes.CutSoilBlockEntity;
import com.antcolonies.cubes.CutSoils;
import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.registry.GroundBlocks;
import com.antcolonies.speed.PlainSection;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ImposterProtoChunk;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.storage.ChunkSerializer;
import net.minecraft.world.level.chunk.storage.RegionStorageInfo;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** The block dug away cube by cube (docs/plans/half-tunnels.md, "The cube block"). */
@GameTestHolder(SavannaMod.MODID)
@PrefixGameTestTemplate(false)
public class CutSoilTests {
    private static final long TUNNEL = CubeMask.box(1, 1, 0, 3, 3, 4);

    private static CubeDig.Result dig(ServerLevel level, BlockPos pos, long cubes) {
        return CubeDig.dig(level, null, pos, cubes, null, null, CubeDig.NO_VERSION);
    }

    /**
     * Half dug blocks go to the world's file with their chunk and come back the same: the cubes, the soil with its own
     * properties, the sides, the shape. A soil of a mod that is gone comes back as dirt and is saved again as it was.
     */
    @GameTest(template = "arena", timeoutTicks = 100)
    public static void aHalfDugBlockSurvivesSaveAndLoad(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos grass = helper.absolutePos(new BlockPos(4, 3, 4)), turf = grass.east(), gone = turf.east();
        BlockState[] soils = {Blocks.GRASS_BLOCK.defaultBlockState(), GroundBlocks.ranked().get(0).defaultBlockState(), Blocks.CLAY.defaultBlockState()};
        long[] cubes = {TUNNEL, 0x8000_0000_1234_5678L, CubeMask.bit(3, 3, 3)};
        BlockPos[] at = {grass, turf, gone};
        for (int i = 0; i < at.length; i++) {
            level.setBlockAndUpdate(at[i], soils[i]);
            helper.assertTrue(dig(level, at[i], cubes[i]).removed() == cubes[i], soils[i] + " was not cut");
        }
        ChunkPos chunkPos = new ChunkPos(grass);
        BlockPos[] mine = java.util.Arrays.stream(at).filter(p -> new ChunkPos(p).equals(chunkPos)).toArray(BlockPos[]::new);
        CompoundTag saved = ChunkSerializer.write(level, level.getChunkAt(grass));
        CompoundTag lost = null;                                    // the last one's soil: of a mod nobody has
        for (Tag each : saved.getList("block_entities", Tag.TAG_COMPOUND)) {
            CompoundTag one = (CompoundTag) each;
            if (BlockEntity.getPosFromTag(one).equals(mine[mine.length - 1])) {
                lost = one.getCompound("soil");
                lost.putString("Name", "a_mod_taken_out:earth");
            }
        }
        helper.assertTrue(lost != null, "the cut block is not in the chunk's save");
        LevelChunk back = ((ImposterProtoChunk) ChunkSerializer.read(level, level.getPoiManager(),
                new RegionStorageInfo("test", level.dimension(), "chunk"), chunkPos, saved)).getWrapped();
        back.runPostLoad();
        for (int i = 0; i < mine.length; i++) {
            CutSoilBlockEntity.Cut cut = CutSoilBlock.cut(back, mine[i]);
            helper.assertTrue(back.getBlockState(mine[i]) == level.getBlockState(mine[i]), "other sides came back at " + mine[i]);
            helper.assertTrue(cut.cubes() == ~cubes[i], "other cubes came back: " + Long.toHexString(cut.cubes()));
            helper.assertTrue(cut.soil() == (i == mine.length - 1 ? Blocks.DIRT.defaultBlockState() : soils[i]), "another soil came back: " + cut.soil());
            VoxelShape was = level.getBlockState(mine[i]).getShape(level, mine[i], CollisionContext.empty()),
                    is = back.getBlockState(mine[i]).getShape(back, mine[i], CollisionContext.empty());
            helper.assertTrue(was.toAabbs().equals(is.toAabbs()) && is.toAabbs().size() > 1, "another shape came back");
        }
        CompoundTag again = back.getBlockEntity(mine[mine.length - 1]).saveWithoutMetadata(level.registryAccess());
        helper.assertTrue(again.getCompound("soil").equals(lost), "the unknown soil was not kept: " + again);
        helper.succeed();
    }

    /** What must be right in the world as cubes go: neighbours, plants, the last cube, and a block put there with nonsense in it. */
    @GameTest(template = "arena", timeoutTicks = 100)
    public static void cubesGoAndTheWorldFollows(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos pos = helper.absolutePos(new BlockPos(4, 3, 4)), above = pos.above();
        level.setBlockAndUpdate(pos, Blocks.GRASS_BLOCK.defaultBlockState());
        level.setBlockAndUpdate(above, Blocks.POPPY.defaultBlockState());
        dig(level, pos, TUNNEL);
        BlockState cut = level.getBlockState(pos);
        helper.assertTrue(cut.getBlock() instanceof CutSoilBlock, "no cut block but " + cut);
        helper.assertTrue(level.getBlockState(above).is(Blocks.POPPY), "the flower fell though the top is whole");
        helper.assertTrue(cut.isFaceSturdy(level, pos, Direction.UP) && !cut.isFaceSturdy(level, pos, Direction.NORTH),
                "the top should hold things and the open side not");
        helper.assertTrue(cut.is(BlockTags.DIRT) && !cut.is(BlockTags.ENDERMAN_HOLDABLE), "wrong tags");
        helper.assertTrue(cut.blocksMotion() && !PlainSection.reachesOut(cut), "a cut block should stop water and stay in its cell");
        dig(level, pos, CubeMask.bit(0, 3, 0));
        helper.assertTrue(level.getBlockState(above).isAir(), "the flower stands on an open top");

        CubeDig.Result last = dig(level, pos, CubeMask.FULL);
        helper.assertTrue(last.cubes() == 47 && level.getBlockState(pos).isAir() && level.getBlockEntity(pos) == null, "the last cubes should leave air: " + last);
        helper.assertTrue(dig(level, pos, CubeMask.FULL).outcome() == CubeDig.Outcome.NOTHING_LEFT, "air has cubes");
        level.setBlockAndUpdate(pos, Blocks.STONE.defaultBlockState());
        helper.assertTrue(dig(level, pos, 1).outcome() == CubeDig.Outcome.NOT_SOIL && level.getBlockState(pos).is(Blocks.STONE), "stone was dug");

        // Nonsense from a command: cut soil made of cut soil, all its sides called whole; it settles by itself.
        level.setBlockAndUpdate(pos, CutSoils.BLOCK.get().defaultBlockState());
        CompoundTag odd = new CompoundTag();
        odd.putLong("cubes", CubeMask.FULL & ~TUNNEL);
        CompoundTag itself = new CompoundTag();
        itself.putString("Name", BuiltInRegistries.BLOCK.getKey(CutSoils.BLOCK.get()).toString());
        odd.put("soil", itself);
        level.getBlockEntity(pos).loadWithComponents(odd, level.registryAccess());
        BlockPos bare = pos.east();
        level.setBlock(bare, CutSoils.BLOCK.get().defaultBlockState(), Block.UPDATE_ALL);  // (no data at all: whole dirt)
        helper.runAfterDelay(5, () -> {
            helper.assertTrue(CutSoils.soilAt(level, pos).is(Blocks.DIRT) && level.getBlockState(pos) == cut, "it did not settle: " + level.getBlockState(pos));
            helper.assertTrue(level.getBlockState(bare).is(Blocks.DIRT), "a cut block with no data should become dirt");
            helper.succeed();
        });
    }
}
