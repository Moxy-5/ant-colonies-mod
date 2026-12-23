package com.antcolonies.savanna.animal;

import com.antcolonies.colony.GroundTop;
import com.antcolonies.colony.LandReady;
import java.util.ArrayList;
import java.util.List;

import javax.annotation.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * A light a night flier senses and is pulled to: the death's-head hawk moth's rule ({@code docs/plans/prey-batch-2-game.md}
 * step 4), made shared 2026-12-10 for the giant water bug's night flights ({@code docs/plans/giant-water-bug-game.md} step
 * 4), never a copy. Block light reaching where it is, or a point {@link #SENSE} blocks round it, is followed up to where it
 * is brightest; the block there must give {@link #LEAST} or more (a torch, a lantern, glowstone, a campfire), never fire or
 * lava.
 */
public final class LightSense {
    /** It senses light at these distances round it (blocks). */
    public static final int[] SENSE = {12, 20};
    /** A light's block gives this much light or more. */
    public static final int LEAST = 10;

    private LightSense() {
    }

    /** The light block it senses from {@code at} (where it is), or null when there is none. */
    @Nullable
    public static BlockPos find(ServerLevel level, Vec3 at) {
        BlockPos best = null;
        int bestLight = 0;
        List<BlockPos> samples = new ArrayList<>();
        samples.add(BlockPos.containing(at.x, at.y + 0.2, at.z));
        for (int far : SENSE) {
            for (int i = 0; i < 8; i++) {
                double a = i * Math.PI / 4;
                double x = at.x + Math.cos(a) * far, z = at.z + Math.sin(a) * far;
                int bx = Mth.floor(x), bz = Mth.floor(z);
                if (LandReady.chunk(level, bx >> 4, bz >> 4)) {
                    // (over the real ground: over a tall crown's top a light under it would never be sensed)
                    samples.add(BlockPos.containing(x, Math.max(at.y + 0.2, GroundTop.y(level, bx, bz) + 0.5), z));
                }
            }
        }
        for (BlockPos s : samples) {
            if (!LandReady.at(level, s)) {
                continue;
            }
            int l = level.getBrightness(LightLayer.BLOCK, s);
            if (l > bestLight) {
                bestLight = l;
                best = s;
            }
        }
        if (best == null) {
            return null;
        }
        BlockPos p = best;
        for (int step = 0; step < 24; step++) {
            BlockPos up = null;
            int upLight = bestLight;
            for (Direction d : Direction.values()) {
                BlockPos n = p.relative(d);
                if (LandReady.at(level, n)) {
                    int l = level.getBrightness(LightLayer.BLOCK, n);
                    if (l > upLight) {
                        upLight = l;
                        up = n;
                    }
                }
            }
            if (up == null) {
                break;
            }
            p = up;
            bestLight = upLight;
        }
        for (BlockPos q : BlockPos.betweenClosed(p.offset(-1, -1, -1), p.offset(1, 1, 1))) {
            if (shines(level, q)) {
                return q.immutable();
            }
        }
        return null;
    }

    /** Whether a block is a light that pulls a night flier ({@link #LEAST} or more, never fire, never in water). */
    public static boolean shines(LevelReader level, BlockPos p) {
        BlockState s = level.getBlockState(p);
        return s.getLightEmission(level, p) >= LEAST && !s.is(BlockTags.FIRE) && s.getFluidState().isEmpty();
    }
}
