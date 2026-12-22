package com.antcolonies.speed;

import net.minecraft.core.SectionPos;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.phys.AABB;

/**
 * An animal on dry land does not feel for water in every cell it is in.
 *
 * <p>Every tick every animal and thing looks up the fluid of each cell it touches, and first whether all the land round it is
 * loaded, to float in it and drift with it. Where none of the 16-block cubes of land it is in holds any fluid
 * ({@link PlainSection} remembers it) the answer is known: nothing happens. Measured (2026-12-22) 4 of every 100 parts of the
 * server's work.
 *
 * <p>Switched in by {@code mixin/DryGroundMixin}.
 */
public final class DryGround {
    /** Whether dry land is passed over (false: Minecraft's own way). */
    public static boolean on = !Boolean.getBoolean("antcolonies.dryGroundOff");

    private DryGround() {
    }

    /** Whether it is sure that no cell of this box holds a fluid. */
    public static boolean dry(Level level, AABB body) {
        AABB box = body.deflate(0.001);
        int cx0 = SectionPos.blockToSectionCoord(Mth.floor(box.minX)), cx1 = SectionPos.blockToSectionCoord(Mth.ceil(box.maxX));
        int cz0 = SectionPos.blockToSectionCoord(Mth.floor(box.minZ)), cz1 = SectionPos.blockToSectionCoord(Mth.ceil(box.maxZ));
        if (cx1 - cx0 > 1 || cz1 - cz0 > 1) {
            return false;
        }
        int s0 = Math.max(level.getSectionIndex(Mth.floor(box.minY)), 0);
        int s1 = Math.min(level.getSectionIndex(Mth.ceil(box.maxY)), level.getSectionsCount() - 1);
        for (int cx = cx0; cx <= cx1; cx++) {
            for (int cz = cz0; cz <= cz1; cz++) {
                if (!(level.getChunkForCollisions(cx, cz) instanceof ChunkAccess chunk)) {
                    return false;
                }
                LevelChunkSection[] sections = chunk.getSections();
                for (int s = s0; s <= s1; s++) {
                    if (!(sections[s] instanceof PlainSection plain) || plain.antcolonies$mayBeWet()) {
                        return false;
                    }
                }
            }
        }
        return true;
    }
}
