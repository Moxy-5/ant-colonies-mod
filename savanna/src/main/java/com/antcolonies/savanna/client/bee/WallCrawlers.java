package com.antcolonies.savanna.client.bee;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import com.antcolonies.savanna.bee.HiveSlots;
import com.antcolonies.savanna.block.hive.CavityHiveBlock;
import com.antcolonies.savanna.block.hive.HiveBlock;
import com.antcolonies.savanna.block.hive.HiveModels;
import com.antcolonies.savanna.block.hive.HiveStage;
import com.antcolonies.savanna.block.hive.HiveWall;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.phys.Vec3;

/**
 * The moving wall (the bees' plan {@code docs/plans/honey-bees-game.md}, stage 4, part D): on every hive within
 * {@link #NEAR} blocks of the camera, about 15 in 100 of the bees its wall shows get a crawler drawn a bee's thickness
 * over them, a second layer on the baked wall (never a bee taken out of it: that would cost a chunk redraw; a real
 * curtain is many bees deep). Each crawler rests on its bee, now and then flicks its wings, then turns and walks to a
 * neighbouring bee on Neon's {@code walk} clip at the clip's own pace ({@link #PACE}, so no foot slides), rests there and
 * walks back. In a warning a wave of raised wings sweeps down the curtain every {@link #RIPPLE} seconds over 40 in 100 of
 * its bees (the shimmer that warns; the guards rise off the comb at the same time, the swarm's own drawing).
 *
 * <p>The hives are found once a second from the loaded chunk parts round the camera, passing over every part whose
 * palette holds no hive block. Drawn in {@link SwarmRenderer}'s one batch.
 */
final class WallCrawlers {
    /** How near the camera a hive's wall moves (blocks). */
    static final double NEAR = 16;
    /** The share of a wall's bees that crawl, and of its bees in the warning's wave. */
    static final float SHARE = 0.15F, RIPPLE_SHARE = 0.40F;
    /** Neon's walk clip's own pace (blocks a second, as the real bee is drawn). */
    static final double PACE = 0.1065;
    /** A crawler's turn on the spot before and after a walk (seconds), and its walk at most (blocks). */
    static final double TURN = 0.3, STEP_MIN = 0.03, STEP_MAX = 0.2;
    /** The warning's wave: one every this many seconds, this thick (blocks). */
    static final double RIPPLE = 0.8, BAND = 0.12;
    /** How often the hives round the camera are looked for (ticks). */
    static final int FIND_EVERY = 20;

    private static final List<BlockPos> HIVES = new ArrayList<>();
    private static ClientLevel foundIn;
    private static long foundAt = Long.MIN_VALUE;

    private record Key(Block block, HiveStage stage, boolean opened, HiveWall wall) {
    }

    /** A crawler: its own bee and the neighbour it walks to (null: it only rests and flicks), and its own numbers. */
    private record Crawler(float[] a, float[] b, double walk, double restA, double restB, double phase) {
        double period() {
            return restA + restB + (b == null ? 0 : 2 * walk);
        }
    }

    /** A wall's moving bees, worked out once a wall look: its crawlers, its wave's bees, how high its bees reach. */
    private record Wall(Crawler[] crawlers, float[][] wave, float top, float bottom) {
    }

    private static final Map<Key, Wall> WALLS = new LinkedHashMap<>(16, 0.75F, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<Key, Wall> eldest) {
            return size() > 24;
        }
    };

    private WallCrawlers() {
    }

    static void draw(SwarmRenderer.Draw draw, float partial, Set<BlockPos> warning) {
        ClientLevel level = draw.level;
        long now = level.getGameTime();
        if (level != foundIn || now - foundAt >= FIND_EVERY || now < foundAt) {
            find(level, draw.eye);
        }
        double time = (now + partial) / 20.0;
        for (BlockPos pos : HIVES) {
            if (pos.distToCenterSqr(draw.eye) > NEAR * NEAR) {
                continue;
            }
            BlockState state = level.getBlockState(pos);
            if (!(state.getBlock() instanceof HiveBlock hive) || !HiveBlock.upper(state)) {
                continue;
            }
            Wall wall = wall(hive, state);
            int turns = HiveModels.quarterTurns(state);
            goingIn(draw, pos, hive, state, turns, time);
            for (Crawler c : wall.crawlers) {
                crawler(draw, pos, turns, c, time);
            }
            if (warning.contains(pos)) {
                ripple(draw, pos, turns, wall, time);
            }
        }
    }

    // ---------------------------------------------------------------- one crawler

    private static void crawler(SwarmRenderer.Draw draw, BlockPos upper, int turns, Crawler c, double time) {
        double t = Mth.positiveModulo(time + c.phase, c.period());
        if (t < c.restA || c.b == null) {
            rest(draw, upper, turns, c.a, time, c.phase);
            return;
        }
        t -= c.restA;
        if (t < c.walk) {
            walk(draw, upper, turns, c.a, c.b, t, c.walk);
            return;
        }
        t -= c.walk;
        if (t < c.restB) {
            rest(draw, upper, turns, c.b, time, c.phase + 1.7);
            return;
        }
        walk(draw, upper, turns, c.b, c.a, t - c.restB, c.walk);
    }

    /** Resting on its bee; for a fifth of a second in every few it flicks its wings open. */
    private static void rest(SwarmRenderer.Draw draw, BlockPos upper, int turns, float[] slot, double time, double phase) {
        double every = 3.0 + 4.0 * Mth.frac(phase * 0.31);
        boolean flick = Mth.positiveModulo(time + phase * 2.3, every) < 0.2;
        draw.sit(upper, slot, turns, SwarmRenderer.PROUD, flick ? BeeFaces.wingsDown() : BeeFaces.rest(), SwarmRenderer.FOLDED);
    }

    /**
     * From bee {@code from} to bee {@code to}: a turn on the spot to face its way, the walk at the clip's pace, a turn
     * on the spot to its new bee's heading; the walk's poses a tick apart all the while.
     */
    private static void walk(SwarmRenderer.Draw draw, BlockPos upper, int turns, float[] from, float[] to, double t, double length) {
        BeeFaces pose = BeeFaces.walk((int) (t * 20));
        if (pose == null) {
            pose = BeeFaces.rest();
        }
        Matrix4f ca = HiveSlots.cling(from, turns), cb = HiveSlots.cling(to, turns);
        Vector3f pa = ca.getTranslation(new Vector3f()), pb = cb.getTranslation(new Vector3f());
        Vector3f na = normal(from, turns), nb = normal(to, turns);
        double going = length - 2 * TURN;
        float s = (float) Mth.clamp((t - TURN) / Math.max(1.0E-3, going), 0.0, 1.0);
        Vector3f n = new Vector3f(na).lerp(nb, s).normalize();
        Vector3f fwd = new Vector3f(pb).sub(pa);
        fwd.sub(new Vector3f(n).mul(fwd.dot(n)));
        Quaternionf walking = frame(fwd, n);
        Quaternionf q;
        if (t < TURN) {
            q = rotation(ca).slerp(walking, (float) (t / TURN));
        } else if (t > length - TURN) {
            q = new Quaternionf(walking).slerp(rotation(cb), (float) ((t - (length - TURN)) / TURN));
        } else {
            q = walking;
        }
        Vector3f at = new Vector3f(pa).lerp(pb, s).add(new Vector3f(n).mul((float) SwarmRenderer.PROUD));
        double x = upper.getX() + (double) at.x, y = upper.getY() + (double) at.y, z = upper.getZ() + (double) at.z;   // (in double: BUGS 611)
        int light = draw.light(x, y, z);
        if (light < 0) {
            return;
        }
        draw.m.translation((float) (x - draw.eye.x), (float) (y - draw.eye.y), (float) (z - draw.eye.z)).rotate(q);
        draw.batch.add(draw.m, pose, light, SwarmRenderer.FOLDED);
    }

    /** A bee's turn with its head along {@code fwd} and its back along {@code n} (the model's head is its -z). */
    private static Quaternionf frame(Vector3f fwd, Vector3f n) {
        if (fwd.lengthSquared() < 1.0E-8F) {
            fwd = Math.abs(n.y) < 0.9F ? new Vector3f(0, 1, 0) : new Vector3f(0, 0, 1);
            fwd.sub(new Vector3f(n).mul(fwd.dot(n)));
        }
        Vector3f f = new Vector3f(fwd).normalize(), x = new Vector3f(f).cross(n).normalize(), y = new Vector3f(f).negate().cross(x);
        Matrix3f m = new Matrix3f(x, y, new Vector3f(f).negate());
        return new Quaternionf().setFromNormalized(m);
    }

    private static Quaternionf rotation(Matrix4f cling) {
        return new Quaternionf().setFromNormalized(new Matrix3f(cling));
    }

    private static Vector3f normal(float[] slot, int turns) {
        return new Vector3f(slot[3], slot[4], slot[5]).normalize().rotateY((float) (Math.PI / 2) * turns);
    }

    // ---------------------------------------------------------------- smoked: the bees going in (stage 5, part B)

    /** How long the bees a parting wall leaves out take to go in (seconds, the last of them), and their hop off the comb. */
    static final double GO_IN = 4.0, HOP = 0.08;

    /** A wall that just parted: when, the bees it left out (lowest first) and the kept bee each goes in at. */
    private record Going(double start, float[][] from, float[][] to) {
    }

    private static final Map<BlockPos, HiveWall> SEEN = new java.util.HashMap<>();
    private static final Map<BlockPos, Going> GOING = new java.util.HashMap<>();

    /**
     * A wall near the camera that has just parted (smoke under it) loses two thirds of its bees in one swap of its
     * picture; for {@link #GO_IN} seconds each of them is drawn scrambling up the comb to the nearest bee the parted wall
     * keeps, in short fluttering hops (wings up and down by turns, a little off the comb), the lowest first, and is gone
     * into the crowd there (the real bees go into the comb to gorge on honey).
     */
    private static void goingIn(SwarmRenderer.Draw draw, BlockPos pos, HiveBlock hive, BlockState state, int turns, double time) {
        HiveWall now = state.getValue(HiveBlock.WALL), was = SEEN.put(pos, now);
        if (was != null && was != HiveWall.PARTED && now == HiveWall.PARTED) {
            float[][] all = HiveSlots.all(hive, state);
            int keepFrom = all.length - Math.round(all.length * HiveSlots.number("smoked_keep_ratio"));
            int from = was == HiveWall.THINNED ? Math.min(keepFrom, HiveSlots.launched(all.length)) : 0;
            float[][] leaving = java.util.Arrays.copyOfRange(all, from, keepFrom);
            float[][] to = new float[leaving.length][];
            for (int i = 0; i < leaving.length; i++) {
                double best = Double.MAX_VALUE;
                for (int k = keepFrom; k < all.length; k++) {
                    double d = dist(leaving[i], all[k]);
                    if (d < best) {
                        best = d;
                        to[i] = all[k];
                    }
                }
            }
            if (leaving.length > 0 && keepFrom < all.length) {
                GOING.put(pos.immutable(), new Going(time, leaving, to));
            }
        } else if (now != HiveWall.PARTED) {
            GOING.remove(pos);
        }
        Going g = GOING.get(pos);
        if (g == null) {
            return;
        }
        double t = time - g.start;
        if (t > GO_IN || t < 0) {
            GOING.remove(pos);
            return;
        }
        int n = g.from.length;
        for (int i = 0; i < n; i++) {
            double leave = 1.5 * i / n, takes = 1.0 + 1.5 * Mth.frac(i * 0.61803F + 0.17F);
            double u = t - leave;
            if (u < 0) {
                draw.sit(pos, g.from[i], turns, SwarmRenderer.PROUD, BeeFaces.rest(), SwarmRenderer.FOLDED);
            } else if (u < takes) {
                hop(draw, pos, turns, g.from[i], g.to[i], u / takes, (int) Math.floor(time * 20) + i);
            }
        }
    }

    /** A bee a share {@code s} of its way from its bee up to a kept one, fluttering a little off the comb. */
    private static void hop(SwarmRenderer.Draw draw, BlockPos upper, int turns, float[] from, float[] to, double s, int tick) {
        Matrix4f ca = HiveSlots.cling(from, turns), cb = HiveSlots.cling(to, turns);
        Vector3f pa = ca.getTranslation(new Vector3f()), pb = cb.getTranslation(new Vector3f());
        Vector3f n = new Vector3f(normal(from, turns)).lerp(normal(to, turns), (float) s).normalize();
        float e = (float) (s * s * (3 - 2 * s));
        Vector3f fwd = new Vector3f(pb).sub(pa);
        fwd.sub(new Vector3f(n).mul(fwd.dot(n)));
        Vector3f at = new Vector3f(pa).lerp(pb, e).add(new Vector3f(n).mul((float) (SwarmRenderer.PROUD + HOP * Math.sin(Math.PI * s))));
        double x = upper.getX() + (double) at.x, y = upper.getY() + (double) at.y, z = upper.getZ() + (double) at.z;   // (in double: BUGS 611)
        int light = draw.light(x, y, z);
        if (light < 0) {
            return;
        }
        draw.m.translation((float) (x - draw.eye.x), (float) (y - draw.eye.y), (float) (z - draw.eye.z)).rotate(frame(fwd, n));
        draw.batch.add(draw.m, (tick & 1) == 0 ? BeeFaces.wingsUp() : BeeFaces.wingsDown(), light, SwarmRenderer.BLUR);
    }

    // ---------------------------------------------------------------- the warning's wave

    private static void ripple(SwarmRenderer.Draw draw, BlockPos upper, int turns, Wall wall, double time) {
        double span = wall.top - wall.bottom + 2 * BAND;
        double wave = wall.top + BAND - Mth.frac(time / RIPPLE) * span;
        for (float[] slot : wall.wave) {
            if (Math.abs(slot[1] - wave) < BAND) {
                draw.sit(upper, slot, turns, SwarmRenderer.PROUD, BeeFaces.wingsUp(), SwarmRenderer.FOLDED);
            }
        }
    }

    // ---------------------------------------------------------------- a wall's moving bees, worked out once

    private static Wall wall(HiveBlock hive, BlockState state) {
        Key key = new Key(hive, hive.stage(state), state.hasProperty(CavityHiveBlock.OPENED) && state.getValue(CavityHiveBlock.OPENED),
                state.getValue(HiveBlock.WALL));
        Wall known = WALLS.get(key);
        if (known != null) {
            return known;
        }
        float[][] shown = HiveSlots.shown(hive, state);
        List<Crawler> crawlers = new ArrayList<>();
        List<float[]> wave = new ArrayList<>();
        float top = Float.NEGATIVE_INFINITY, bottom = Float.POSITIVE_INFINITY;
        for (int k = 0; k < shown.length; k++) {
            float[] a = shown[k];
            top = Math.max(top, a[1]);
            bottom = Math.min(bottom, a[1]);
            float h = Mth.frac(k * 0.7548F + 0.13F);
            if (h < SHARE) {
                float[] b = neighbour(shown, k);
                double walk = b == null ? 0 : dist(a, b) / PACE + 2 * TURN;
                float h2 = Mth.frac(k * 0.61803F + 0.29F);
                crawlers.add(new Crawler(a, b, walk, 2.0 + 4.0 * h2, 2.0 + 4.0 * Mth.frac(h2 * 7.1F), 37.0 * Mth.frac(k * 0.38197F)));
            } else if (Mth.frac(k * 0.38197F + 0.71F) < RIPPLE_SHARE) {
                wave.add(a);
            }
        }
        Wall made = new Wall(crawlers.toArray(new Crawler[0]), wave.toArray(new float[0][]), top, bottom);
        WALLS.put(key, made);
        return made;
    }

    /** The nearest bee to bee {@code k} it can walk to: a step away on the same face of the comb, or null. */
    private static float[] neighbour(float[][] shown, int k) {
        float[] a = shown[k], best = null;
        double bestD = Double.MAX_VALUE;
        for (int j = 0; j < shown.length; j++) {
            float[] b = shown[j];
            double d = dist(a, b);
            if (j == k || d < STEP_MIN || d > STEP_MAX || d >= bestD || a[3] * b[3] + a[4] * b[4] + a[5] * b[5] < 0.7F) {
                continue;
            }
            best = b;
            bestD = d;
        }
        return best;
    }

    private static double dist(float[] a, float[] b) {
        double dx = a[0] - b[0], dy = a[1] - b[1], dz = a[2] - b[2];
        return Math.sqrt(dx * dx + dy * dy + dz * dz);
    }

    // ---------------------------------------------------------------- finding the hives round the camera

    private static void find(ClientLevel level, Vec3 eye) {
        HIVES.clear();
        if (level != foundIn) {
            SEEN.clear();
            GOING.clear();
        }
        foundIn = level;
        foundAt = level.getGameTime();
        int r = (int) NEAR + 2;
        int x0 = SectionPos.blockToSectionCoord(Mth.floor(eye.x) - r), x1 = SectionPos.blockToSectionCoord(Mth.floor(eye.x) + r);
        int z0 = SectionPos.blockToSectionCoord(Mth.floor(eye.z) - r), z1 = SectionPos.blockToSectionCoord(Mth.floor(eye.z) + r);
        int y0 = SectionPos.blockToSectionCoord(Mth.floor(eye.y) - r), y1 = SectionPos.blockToSectionCoord(Mth.floor(eye.y) + r);
        for (int cx = x0; cx <= x1; cx++) {
            for (int cz = z0; cz <= z1; cz++) {
                LevelChunk chunk = level.getChunkSource().getChunk(cx, cz, false);
                if (chunk == null) {
                    continue;
                }
                LevelChunkSection[] sections = chunk.getSections();
                for (int sy = y0; sy <= y1; sy++) {
                    int i = chunk.getSectionIndexFromSectionY(sy);
                    if (i < 0 || i >= sections.length) {
                        continue;
                    }
                    LevelChunkSection section = sections[i];
                    if (section.hasOnlyAir() || !section.maybeHas(s -> s.getBlock() instanceof HiveBlock)) {
                        continue;
                    }
                    for (int y = 0; y < 16; y++) {
                        for (int z = 0; z < 16; z++) {
                            for (int x = 0; x < 16; x++) {
                                BlockState s = section.getBlockState(x, y, z);
                                if (s.getBlock() instanceof HiveBlock && HiveBlock.upper(s)) {
                                    HIVES.add(new BlockPos(SectionPos.sectionToBlockCoord(cx) + x, SectionPos.sectionToBlockCoord(sy) + y,
                                            SectionPos.sectionToBlockCoord(cz) + z));
                                }
                            }
                        }
                    }
                }
            }
        }
        SEEN.keySet().retainAll(new java.util.HashSet<>(HIVES));
    }
}
