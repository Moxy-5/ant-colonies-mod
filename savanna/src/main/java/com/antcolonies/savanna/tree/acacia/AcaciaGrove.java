package com.antcolonies.savanna.tree.acacia;

import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.zip.Deflater;
import java.util.zip.DeflaterOutputStream;

import com.antcolonies.savanna.tree.TreeStage;
import com.antcolonies.savanna.worldgen.TreePlacer;

import io.netty.buffer.Unpooled;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.NbtIo;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.protocol.game.ClientboundLevelChunkWithLightPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.storage.ChunkSerializer;

/**
 * A grove of grown acacias for measuring (the acacias remake, step 4, "The goal": the new trees as light as today's on
 * screen, saved and sent): 30 trees by default, 64 blocks apart (one tree per 4 x 4 chunks, the plan's count of about 30
 * trees in view), 6 a row, two umbrella thorns in three, forms A and B in turn, seeds 1 up; either Neon's new acacias or
 * today's ({@link TreePlacer}, same kinds and seeds), so the same layout weighs both. {@link #weigh} measures the chunks
 * the last grove touched: their save size (zlib, as a region file holds a chunk), the chunk packet the game sends a
 * player (raw and zlib, as a server compresses it), and the block entities in them. A test tool only.
 */
public final class AcaciaGrove {
    public static final int SPACING = 64;
    public static final int ROW = 6;
    /** The chunks the last grove touched (its trees' boxes), for {@link #weigh}. */
    private static final LongOpenHashSet lastChunks = new LongOpenHashSet();
    private static int lastTrees;
    private static boolean lastNew;

    private AcaciaGrove() {
    }

    /** Plants the grove round {@code middle} (on its height); says what it put and how long it took. */
    public static String plant(ServerLevel level, BlockPos middle, boolean fresh, int count) {
        lastChunks.clear();
        int rows = (count + ROW - 1) / ROW;
        int flags = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;
        long shapeNs = 0, placeNs = 0;
        int blocks = 0;
        for (int i = 0; i < count; i++) {
            int col = i % ROW, row = i / ROW;
            BlockPos foot = middle.offset((int) Math.round((col - (ROW - 1) / 2.0) * SPACING), 0,
                    (int) Math.round((row - (rows - 1) / 2.0) * SPACING));
            boolean umbrella = i % 3 != 2;
            char form = i % 2 == 0 ? 'A' : 'B';
            int seed = i + 1;
            long t0 = System.nanoTime();
            int minX, maxX, minZ, maxZ;
            if (fresh) {
                AcaciaTree t = AcaciaTree.living(umbrella, form, seed, 1.0);
                long t1 = System.nanoTime();
                AcaciaPlacer.Placed put = AcaciaPlacer.place(level, foot, umbrella, t, AcaciaTree.Dead.NONE, 1.0, flags);
                shapeNs += t1 - t0;
                placeNs += System.nanoTime() - t1;
                blocks += put.trunk() + put.limbBlocks() + put.leaves() - put.leafLimbs() + put.roots() + put.hanging();
                int[] box = box(t);
                minX = box[0];
                maxX = box[1];
                minZ = box[2];
                maxZ = box[3];
            } else {
                TreePlacer.Placed t = TreePlacer.placed(umbrella ? "umbrella_thorn" : "camel_thorn", seed, 1.0, TreeStage.LIVING);
                long t1 = System.nanoTime();
                blocks += TreePlacer.place(level, t, foot, t.box(foot), flags);
                shapeNs += t1 - t0;
                placeNs += System.nanoTime() - t1;
                minX = t.minX();
                maxX = t.maxX();
                minZ = t.minZ();
                maxZ = t.maxZ();
            }
            for (int cx = (foot.getX() + minX) >> 4; cx <= (foot.getX() + maxX) >> 4; cx++) {
                for (int cz = (foot.getZ() + minZ) >> 4; cz <= (foot.getZ() + maxZ) >> 4; cz++) {
                    lastChunks.add(ChunkPos.asLong(cx, cz));
                }
            }
        }
        lastTrees = count;
        lastNew = fresh;
        return String.format(java.util.Locale.ROOT, "%d %s acacias, %d apart: %d blocks over %d chunks; shapes %.0f ms, placing %.0f ms.",
                count, fresh ? "new" : "today's", SPACING, blocks, lastChunks.size(), shapeNs / 1e6, placeNs / 1e6);
    }

    /** The x and z reach of a new acacia's blocks from its foot: min x, max x, min z, max z. */
    private static int[] box(AcaciaTree t) {
        int[] b = { 0, 0, 0, 0 };
        java.util.function.BiConsumer<Integer, Integer> at = (x, z) -> {
            b[0] = Math.min(b[0], x);
            b[1] = Math.max(b[1], x);
            b[2] = Math.min(b[2], z);
            b[3] = Math.max(b[3], z);
        };
        t.trunk.forEach(w -> at.accept(w.x(), w.z()));
        t.limbs.forEach(c -> at.accept(Math.floorDiv(c.ix(), 4), Math.floorDiv(c.iz(), 4)));
        t.leaves.forEach(l -> at.accept(l.x(), l.z()));
        t.roots.forEach(r -> at.accept(r.x(), r.z()));
        t.hanging.forEach(h -> at.accept(h.x(), h.z()));
        return b;
    }

    /** Measures the chunks the last grove touched (see the class). */
    public static String weigh(ServerLevel level) throws IOException {
        if (lastChunks.isEmpty()) {
            return "No grove planted since the game started.";
        }
        long save = 0, sent = 0, sentZip = 0;
        int entities = 0, most = 0;
        for (long key : lastChunks) {
            LevelChunk chunk = level.getChunk(ChunkPos.getX(key), ChunkPos.getZ(key));
            ByteArrayOutputStream zip = new ByteArrayOutputStream();
            try (DataOutputStream out = new DataOutputStream(new DeflaterOutputStream(zip))) {
                NbtIo.write(ChunkSerializer.write(level, chunk), out);
            }
            save += zip.size();
            RegistryFriendlyByteBuf buf = new RegistryFriendlyByteBuf(Unpooled.buffer(), level.registryAccess());
            ClientboundLevelChunkWithLightPacket.STREAM_CODEC.encode(buf,
                    new ClientboundLevelChunkWithLightPacket(chunk, level.getLightEngine(), null, null));
            byte[] raw = new byte[buf.readableBytes()];
            buf.readBytes(raw);
            buf.release();
            sent += raw.length;
            Deflater deflater = new Deflater();
            deflater.setInput(raw);
            deflater.finish();
            byte[] out = new byte[raw.length + 64];
            int n = 0;
            while (!deflater.finished()) {
                n += deflater.deflate(out);
            }
            deflater.end();
            sentZip += n;
            int here = chunk.getBlockEntities().size();
            entities += here;
            most = Math.max(most, here);
        }
        int chunks = lastChunks.size();
        return String.format(java.util.Locale.ROOT,
                "Grove of %d %s acacias, %d chunks: saved %.0f KB (%.1f KB a chunk, %.1f KB a tree); sent %.0f KB raw, %.0f KB zipped"
                        + " (%.1f KB a tree zipped); %d block entities (%.0f a tree, at most %d in a chunk).",
                lastTrees, lastNew ? "new" : "today's", chunks, save / 1024.0, save / 1024.0 / chunks, save / 1024.0 / lastTrees,
                sent / 1024.0, sentZip / 1024.0, sentZip / 1024.0 / lastTrees, entities, (double) entities / lastTrees, most);
    }
}
