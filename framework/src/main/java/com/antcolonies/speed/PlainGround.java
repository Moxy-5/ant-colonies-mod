package com.antcolonies.speed;

import net.minecraft.core.Cursor3D;
import net.minecraft.core.SectionPos;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.phys.AABB;

/**
 * A mover on plain ground looks only at the cells it is in.
 *
 * <p>Every tick every animal asks twice what it stands on and what is in its way. Minecraft's search goes over the cells
 * its box touches and one more ring of cells all round, 36 to 64 for a chicken standing still, though in the ring only
 * blocks that reach out of their own cell count (fences, walls, a moving piston). Measured (2026-12-22, a player standing
 * in the dry savanna among 520 animals) that was 13 of every 100 parts of the server's work.
 *
 * <p>Each section of land remembers whether it may hold such a block at all ({@link PlainSection}); where none of those the
 * ring lies in does, the ring is left out. The answer is the same block for block and in the same order.
 *
 * <p>Switched in by {@code mixin/PlainGroundMixin}. Only in the worlds themselves (not in land being made, where many
 * threads write).
 */
public final class PlainGround {
    /** Whether the ring is left out where it can be (false: Minecraft's own way). */
    public static boolean on = !Boolean.getBoolean("antcolonies.plainGroundOff");
    /** A box over more chunks than this either way is searched as before: a dragon's, a command's. */
    private static final int WIDEST = 2;

    private PlainGround() {
    }

    /** The cells of the box alone, or null: something in the ring round them may reach in. */
    public static Cursor3D inside(Level level, AABB box) {
        int x0 = Mth.floor(box.minX - 1.0E-7), x1 = Mth.floor(box.maxX + 1.0E-7);
        int y0 = Mth.floor(box.minY - 1.0E-7), y1 = Mth.floor(box.maxY + 1.0E-7);
        int z0 = Mth.floor(box.minZ - 1.0E-7), z1 = Mth.floor(box.maxZ + 1.0E-7);
        int cx0 = SectionPos.blockToSectionCoord(x0 - 1), cx1 = SectionPos.blockToSectionCoord(x1 + 1);
        int cz0 = SectionPos.blockToSectionCoord(z0 - 1), cz1 = SectionPos.blockToSectionCoord(z1 + 1);
        if (cx1 - cx0 >= WIDEST || cz1 - cz0 >= WIDEST) {
            return null;
        }
        int s0 = Math.max(level.getSectionIndex(y0 - 1), 0), s1 = Math.min(level.getSectionIndex(y1 + 1), level.getSectionsCount() - 1);
        for (int cx = cx0; cx <= cx1; cx++) {
            for (int cz = cz0; cz <= cz1; cz++) {
                if (level.getChunkForCollisions(cx, cz) instanceof ChunkAccess chunk) {   // (land not there has nothing in the way)
                    LevelChunkSection[] sections = chunk.getSections();
                    for (int s = s0; s <= s1; s++) {
                        if (!(sections[s] instanceof PlainSection plain) || plain.antcolonies$mayReachOut()) {
                            return null;
                        }
                    }
                }
            }
        }
        return new Inside(x0, y0, z0, x1, y1, z1);
    }

    /** Cells that are all inside, none in a ring. */
    private static final class Inside extends Cursor3D {
        Inside(int x0, int y0, int z0, int x1, int y1, int z1) {
            super(x0, y0, z0, x1, y1, z1);
        }

        @Override
        public int getNextType() {
            return TYPE_INSIDE;
        }
    }
}
