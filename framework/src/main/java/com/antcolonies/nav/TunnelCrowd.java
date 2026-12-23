package com.antcolonies.nav;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

import com.antcolonies.entity.AbstractAntEntity;

import org.joml.Vector3d;

import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;

/**
 * Who is where in the tunnels dug by cubes, as {@link Crowd} is for the floors: every insect whose place {@link TunnelWalk}
 * sets writes itself in once a tick, and reads how the others stood the tick before, so the order they tick in does not
 * matter. One for each world, on the server thread only.
 */
public final class TunnelCrowd {
    /**
     * One body as it was last tick. {@code middle}: the middle of the tunnel where it is, whichever side of it it keeps to;
     * {@code pace}: how fast it went along its line (blocks a tick); {@code lane}: how far to its own right of the middle it is;
     * {@code rests}: it is going nowhere.
     */
    record Body(TunnelWalk walk, AbstractAntEntity ant, Vector3d middle, Vector3d forward, Vector3d up, double pace, double lane, boolean rests) {
    }

    private static final Map<Level, TunnelCrowd> CROWDS = new WeakHashMap<>();

    private Long2ObjectOpenHashMap<List<Body>> reading = new Long2ObjectOpenHashMap<>();
    private Long2ObjectOpenHashMap<List<Body>> writing = new Long2ObjectOpenHashMap<>();
    private long writingTick = Long.MIN_VALUE;

    private TunnelCrowd() {
    }

    static TunnelCrowd of(Level level) {
        return CROWDS.computeIfAbsent(level, l -> new TunnelCrowd());
    }

    /** Forgets every world (the server stopped: a body holds its insect, and so its world). */
    public static void clear() {
        CROWDS.clear();
    }

    void note(Body body, long now) {
        roll(now);
        writing.computeIfAbsent(BlockPos.containing(body.middle.x, body.middle.y, body.middle.z).asLong(), k -> new ArrayList<>(2)).add(body);
    }

    /** The others within {@code reach} (a block at most) of a place, as they were last tick. */
    List<Body> near(AbstractAntEntity self, Vector3d middle, double reach, long now) {
        roll(now);
        if (reading.isEmpty()) {
            return List.of();
        }
        List<Body> found = null;
        BlockPos cell = BlockPos.containing(middle.x, middle.y, middle.z);
        for (int i = 0; i < 27; i++) {
            List<Body> here = reading.get(BlockPos.asLong(cell.getX() + i % 3 - 1, cell.getY() + i / 3 % 3 - 1, cell.getZ() + i / 9 - 1));
            for (int k = 0; here != null && k < here.size(); k++) {
                Body body = here.get(k);
                if (body.ant != self && body.ant.isAlive() && body.middle.distanceSquared(middle) < reach * reach) {
                    found = found == null ? new ArrayList<>(4) : found;
                    found.add(body);
                }
            }
        }
        return found == null ? List.of() : found;
    }

    private void roll(long now) {
        if (now == writingTick) {
            return;
        }
        Long2ObjectOpenHashMap<List<Body>> old = reading;
        reading = writing;
        writing = old;
        writing.clear();
        if (now != writingTick + 1) {
            reading.clear();                    // (nobody was in a tunnel for a while)
        }
        writingTick = now;
    }
}
