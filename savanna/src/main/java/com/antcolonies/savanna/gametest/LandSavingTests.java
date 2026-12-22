package com.antcolonies.savanna.gametest;

import java.util.Random;

import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.worldgen.QuickSections;
import com.mojang.serialization.Codec;

import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.chunk.PalettedContainer;
import net.minecraft.world.level.chunk.ProtoChunk;
import net.minecraft.world.level.chunk.UpgradeData;
import net.minecraft.world.level.chunk.storage.ChunkSerializer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Chunks as they are written to the world's files (the framework's {@code worldgen/QuickSections}). */
@GameTestHolder(SavannaMod.MODID)
@PrefixGameTestTemplate(false)
public class LandSavingTests {
    /**
     * A chunk with every sort of section is saved with the blocks exactly as Minecraft's own codec writes them, by the
     * quick way (it fails when that is not hooked in): one block, a few, too many for the smallest numbers, blocks that
     * were there and are gone, a removed mod's blocks (listed twice as air), and one of over 256 kinds, left to Minecraft (the air it began as counts as one).
     */
    @GameTest(template = "arena", timeoutTicks = 20)
    public static void aSavedChunkHoldsMinecraftsOwnNumbers(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Codec<PalettedContainer<BlockState>> codec = PalettedContainer.codecRW(Block.BLOCK_STATE_REGISTRY, BlockState.CODEC,
                PalettedContainer.Strategy.SECTION_STATES, Blocks.AIR.defaultBlockState());
        ProtoChunk chunk = new ProtoChunk(new ChunkPos(0, 0), UpgradeData.EMPTY, level, level.registryAccess().registryOrThrow(Registries.BIOME), null);
        LevelChunkSection[] sections = chunk.getSections();
        int[] kinds = {1, 2, 5, 16, 17, 33, 100, 200, 255, 300};
        Random random = new Random(5);
        for (int s = 1; s <= kinds.length; s++) {                   // (section 0 stays air)
            PalettedContainer<BlockState> blocks = sections[s].getStates();
            int first = 1 + random.nextInt(5_000);
            for (int i = 0; i < 4096; i++) {
                int kind = i < kinds[s - 1] ? kinds[s - 1] - 1 - i : random.nextInt(kinds[s - 1]);
                blocks.set(i & 15, i >> 8, i >> 4 & 15, Block.stateById(first + kind));
            }
        }
        int gone = kinds.length + 1;                                // 40 kinds once, now 3 of them: their numbers shrink
        for (int i = 0; i < 4096; i++) {
            sections[gone].getStates().set(i & 15, i >> 8, i >> 4 & 15, Block.stateById(100 + i % 40));
        }
        for (int i = 0; i < 4096; i++) {
            sections[gone].getStates().set(i & 15, i >> 8, i >> 4 & 15, Block.stateById(130 + i / 7 % 3));
        }
        CompoundTag old = (CompoundTag) codec.encodeStart(NbtOps.INSTANCE, sections[3].getStates()).getOrThrow();
        for (int k = 1; k < 4; k += 2) {
            CompoundTag name = new CompoundTag();
            name.putString("Name", "a_mod_taken_out:block_" + k);
            old.getList("palette", Tag.TAG_COMPOUND).set(k, name);
        }
        int removed = gone + 1;
        sections[removed] = new LevelChunkSection(codec.parse(NbtOps.INSTANCE, old).resultOrPartial(error -> { }).orElseThrow(), sections[0].getBiomes());

        long before = QuickSections.packed();
        ListTag saved = ChunkSerializer.write(level, chunk).getList("sections", Tag.TAG_COMPOUND);
        long quick = QuickSections.packed() - before;
        int seen = 0;
        for (Tag each : saved) {
            CompoundTag section = (CompoundTag) each;
            int s = chunk.getSectionIndexFromSectionY(section.getByte("Y"));
            if (!section.contains("block_states")) {
                continue;
            }
            seen++;
            Tag right = codec.encodeStart(NbtOps.INSTANCE, sections[s].getStates()).getOrThrow();
            helper.assertTrue(right.equals(section.get("block_states")), "section " + s + " is saved otherwise than Minecraft saves it");
        }
        helper.assertTrue(seen == sections.length, seen + " sections of " + sections.length + " were saved");
        helper.assertTrue(quick == sections.length - 1, quick + " sections were packed the quick way, of " + (sections.length - 1)
                + " (0: mixin/QuickSectionsMixin is not hooked in)");
        helper.succeed();
    }
}
