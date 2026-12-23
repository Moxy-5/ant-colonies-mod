package com.antcolonies.cubes;

import java.util.Map;
import java.util.WeakHashMap;

import com.antcolonies.ColonyFrameworkMod;
import com.antcolonies.colony.LandReady;

import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.ChunkEvent;

/**
 * Whether the ground of an area has changed since somebody looked (half-size tunnels; the "version" agreed with Astra,
 * {@code docs/reviews/half-tunnels-answer-to-astra.md}). Ask {@link #version}, keep the number, ask again later: the same
 * number means the same ground. Areas are the game's sections of 16 blocks, so a change next door can move the number for
 * nothing; it never stays when something changed. On the server's thread only. Never saved: after a start all is new.
 *
 * <p><b>The one marking method is {@link #mark}</b>, for digging, filling and repairs alike. Today only {@link CutSoils}
 * calls it (it must: most bites change the block's stored cubes and no block state). <b>The hook where a chunk stores a
 * block comes with the walking (piece 5 of {@code docs/plans/half-tunnels.md})</b>: one call to {@link #mark} from
 * {@code LevelChunk.setBlockState}, server only, when the state really changed, and nothing else in it. Until then a
 * block placed or broken by a player does not move the number.
 */
@EventBusSubscriber(modid = ColonyFrameworkMod.MODID)
public final class GroundVersions {
    private static final Map<Level, AreaClock> CLOCKS = new WeakHashMap<>();

    private GroundVersions() {
    }

    /** The ground at {@code pos} has changed. */
    public static void mark(ServerLevel level, BlockPos pos) {
        AreaClock clock = CLOCKS.get(level);
        if (clock != null) {                    // (nobody has asked in this world yet: nothing to tell)
            clock.mark(ChunkPos.asLong(pos), level.getSectionIndex(pos.getY()));
        }
    }

    /** The version of all the ground in {@code area}: the newest of its sections. New every time while some of it is not loaded. */
    public static long version(ServerLevel level, BoundingBox area) {
        AreaClock clock = CLOCKS.computeIfAbsent(level, l -> new AreaClock());
        long newest = 0;
        for (int cx = SectionPos.blockToSectionCoord(area.minX()); cx <= SectionPos.blockToSectionCoord(area.maxX()); cx++) {
            for (int cz = SectionPos.blockToSectionCoord(area.minZ()); cz <= SectionPos.blockToSectionCoord(area.maxZ()); cz++) {
                boolean loaded = LandReady.chunk(level, cx, cz);
                for (int s = level.getSectionIndex(area.minY()); s <= level.getSectionIndex(area.maxY()); s++) {
                    newest = Math.max(newest, clock.version(ChunkPos.asLong(cx, cz), s, level.getSectionsCount(), loaded));
                }
            }
        }
        return newest;
    }

    /** A closed world is let go of (called when the server stops). */
    public static void clear() {
        CLOCKS.clear();
    }

    @SubscribeEvent
    static void onChunkUnload(ChunkEvent.Unload event) {
        if (event.getLevel() instanceof ServerLevel level) {
            AreaClock clock = CLOCKS.get(level);
            if (clock != null) {
                clock.forget(event.getChunk().getPos().toLong());
            }
        }
    }
}
