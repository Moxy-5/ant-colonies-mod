package com.antcolonies.savanna.client.trunk;

import static com.antcolonies.savanna.client.trunk.TrunkReach.BONES;
import static com.antcolonies.savanna.client.trunk.TrunkReach.POSE;
import static com.antcolonies.savanna.client.trunk.TrunkReach.along;
import static com.antcolonies.savanna.client.trunk.TrunkReach.mul;
import static com.antcolonies.savanna.client.trunk.TrunkReach.sub;
import static com.antcolonies.savanna.client.trunk.TrunkReach.transpose;
import static com.antcolonies.savanna.client.trunk.TrunkReach.turn;

import java.util.function.Function;

import javax.annotation.Nullable;

import com.antcolonies.savanna.animal.AfricanElephantEntity;
import com.antcolonies.savanna.client.WaterJet;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.Vec3;
import software.bernie.geckolib.cache.object.GeoBone;

/**
 * One elephant's living trunk, on each player's own computer: its clip moves the body, and this lays the trunk over it, every
 * frame, so the tip meets the real water however high or low it lies ({@link TrunkScene}, {@link TrunkReach}); and blows the
 * water out of it ({@link WaterJet}). At each key the tip is on its mark; between them the joints turn from one to the next,
 * the tip's first and the face's last, as a real curl runs up from the tip ({@code tools/elephant_trunk_scenes.py}, the films).
 */
public final class TrunkPlay {
    /** Seconds the tip is ahead of the face. */
    private static final double LEAD = 0.25;
    private static final String[] TO_HEAD = {"root", "body", "chest", "neck", "head"};
    /** The bull's trunk's face end, his jaw ahead of it, and a tusker's share of a dip of the head (his tusks would go into the ground). */
    private static final double BULL_Y = 54.2, BULL_Z = -52.2, BULL_JAW = 8.8, TUSKER_DIP = 0.3;

    private int doingId = Integer.MIN_VALUE, since, lastTick = -1;
    @Nullable
    private TrunkScene scene;
    private TrunkReach reach;
    private double big, high;
    /** The pose shown last, and when the scene was left: the trunk eases back into its clip from it. */
    private double[] shown;
    private double left = -1000;
    /** How far the water it drinks lies from where the scene has it (model pixels); null: there is none in reach. */
    @Nullable
    private double[] water;
    @Nullable
    private Vec3 lastTip;

    /** Lays the trunk for this frame. {@code scene}: what it does now with it, or null for whatever its clip says. */
    public void frame(AfricanElephantEntity e, @Nullable String name, float pt, Vec3 at, float yaw, Function<String, GeoBone> bone) {
        double now = e.tickCount + pt;
        if (e.doingId() != doingId || name == null) {
            if (scene != null) {
                left = now;
            }
            scene = name == null ? null : TrunkScene.ALL.get(name);
            doingId = e.doingId();
            since = e.tickCount;
            lastTip = null;
            water = null;
            if (scene != null) {
                measure(bone);
                water = findWater(e, at, yaw);
            }
        }
        double fade = scene != null || shown == null ? 0 : 1 - (now - left) / AfricanElephantEntity.BLEND;
        if (scene == null && fade <= 0) {
            shown = null;
            return;
        }
        double[] clip = new double[POSE];
        GeoBone[] bones = new GeoBone[BONES];
        for (int i = 0; i < BONES; i++) {
            bones[i] = bone.apply("trunk_" + (i + 1));
            if (bones[i] == null) {
                return;
            }
            read(bones[i], clip, 6 * i);
        }
        if (scene == null) {
            double f = Mth.smoothstep(Mth.clamp(fade, 0, 1));
            for (int i = 0; i < POSE; i++) {
                clip[i] += (shown[i] - clip[i]) * f;
            }
            lay(bones, clip, null, 0);
            return;
        }
        double t = Math.min(scene.length, (now - since - AfricanElephantEntity.BLEND) / 20.0);
        if (e.look() == AfricanElephantEntity.Look.TUSKER) {
            spareTusks(bone.apply("neck"));
            spareTusks(bone.apply("head"));
        }
        double[][] turned = TrunkReach.one();
        double[] shift = new double[3];
        for (String n : TO_HEAD) {
            GeoBone b = bone.apply(n);
            double[] v = new double[6], pivot = {-b.getPivotX(), b.getPivotY(), b.getPivotZ()};
            read(b, v, 0);
            double[][] r = turn(v[0], v[1], v[2]);
            double[] own = sub(along(pivot, new double[] {v[3], v[4], v[5]}, 1), mul(r, pivot));
            shift = along(shift, mul(turned, own), 1);
            turned = mul(turned, r);
        }
        double[] pose = pose(t, clip, turned, shift);
        lay(bones, pose, scene, t);
        shown = pose;
        if (e.tickCount != lastTick && t > 0) {
            lastTick = e.tickCount;
            blow(e, at, yaw, t, pose, turned, shift);
        }
    }

    private double[] pose(double t, double[] clip, double[][] turned, double[] shift) {
        double[][] keys = scene.keys, solved = new double[keys.length][];
        double[] pose = new double[POSE];
        for (int n = 0; n < BONES; n++) {
            double at = t - LEAD * (1 - n / 6.0);
            int i = 0;
            while (i < keys.length - 2 && keys[i + 1][TrunkScene.TIME] <= at) {
                i++;
            }
            int from = Math.max(0, i - 1), to = Math.min(keys.length, i + 3);
            for (int j = from; j < to; j++) {
                if (solved[j] == null) {
                    solved[j] = key(keys[j], clip, turned, shift);
                }
            }
            for (int c = 6 * n; c < 6 * n + 6; c++) {
                pose[c] = flowing(keys, solved, from, to, at, c);
            }
        }
        return pose;
    }

    /** A key's pose, worked out for where the head is now. */
    private double[] key(double[] k, double[] clip, double[][] turned, double[] shift) {
        if (k[TrunkScene.HOLD] < 0.5) {
            return clip;
        }
        boolean onHead = k[TrunkScene.ON_HEAD] > 0.5;
        double[] at = fit(k[1], k[2], k[3], onHead);
        double curl = Math.toRadians(k[TrunkScene.CURL]);
        double[] way = {k[TrunkScene.SIDE], -Math.cos(curl), Math.sin(curl)};
        if (water != null) {
            at = along(at, water, k[TrunkScene.AT_WATER]);
        }
        if (!onHead) {
            double[][] back = transpose(turned);
            at = mul(back, sub(at, shift));
            way = mul(back, way);
        }
        return reach.reach(at, way, new double[] {k[TrunkScene.LEAVE], k[TrunkScene.LEAVE + 1], k[TrunkScene.LEAVE + 2]}, k[TrunkScene.STRETCH], k[TrunkScene.BELLY]);
    }

    /** One number through the keys without stopping at each: it only rests where it turns round or stays. */
    private static double flowing(double[][] keys, double[][] v, int from, int to, double t, int c) {
        if (t <= keys[from][0]) {
            return v[from][c];
        }
        if (t >= keys[to - 1][0]) {
            return v[to - 1][c];
        }
        int i = from;
        while (t > keys[i + 1][0]) {
            i++;
        }
        double h = keys[i + 1][0] - keys[i][0], u = (t - keys[i][0]) / h;
        return (1 + 2 * u) * (1 - u) * (1 - u) * v[i][c] + u * (1 - u) * (1 - u) * h * slope(keys, v, from, to, i, c)
                + u * u * (3 - 2 * u) * v[i + 1][c] + u * u * (u - 1) * h * slope(keys, v, from, to, i + 1, c);
    }

    private static double slope(double[][] keys, double[][] v, int from, int to, int j, int c) {
        if (j == from || j == to - 1) {
            return 0;
        }
        double h0 = keys[j][0] - keys[j - 1][0], h1 = keys[j + 1][0] - keys[j][0], d0 = (v[j][c] - v[j - 1][c]) / h0, d1 = (v[j + 1][c] - v[j][c]) / h1;
        return d0 * d1 <= 0 ? 0 : 3 * (h0 + h1) / ((2 * h1 + h0) / d0 + (h1 + 2 * h0) / d1);
    }

    // --- its body -----------------------------------------------------------------------------------------------------

    private void measure(Function<String, GeoBone> bone) {
        double[][] pivots = new double[BONES][];
        for (int i = 0; i < BONES; i++) {
            GeoBone b = bone.apply("trunk_" + (i + 1));
            pivots[i] = new double[] {-b.getPivotX(), b.getPivotY(), b.getPivotZ()};
        }
        reach = new TrunkReach(pivots);
        big = (bone.apply("jaw").getPivotZ() - pivots[0][2]) / BULL_JAW;
        high = pivots[0][1] / BULL_Y;
    }

    /** A place in a scene, written for the bull, on this one's body. */
    private double[] fit(double x, double y, double z, boolean onHead) {
        return new double[] {x * big, onHead ? reach.base[1] + (y - BULL_Y) * big : y * high, reach.base[2] + (z - BULL_Z) * big};
    }

    private static void spareTusks(GeoBone b) {
        double down = -Math.toDegrees(b.getRotX());
        if (down > 0) {
            marked(b, () -> b.setRotX((float) -Math.toRadians(down * TUSKER_DIP)));
        }
    }

    /** A bone's turn and shift as its model file would write them (GeckoLib keeps it mirrored). */
    private static void read(GeoBone b, double[] out, int at) {
        out[at] = -Math.toDegrees(b.getRotX());
        out[at + 1] = -Math.toDegrees(b.getRotY());
        out[at + 2] = Math.toDegrees(b.getRotZ());
        out[at + 3] = b.getPosX();
        out[at + 4] = b.getPosY();
        out[at + 5] = b.getPosZ();
    }

    private static void lay(GeoBone[] bones, double[] v, @Nullable TrunkScene scene, double t) {
        double before = 1;
        for (int i = 0; i < BONES; i++) {
            GeoBone b = bones[i];
            int k = 6 * i;
            double fat = scene == null ? 1 : 1 + scene.swell(t, i), own = fat / before;       // (a bone's size passes on to the next)
            before = fat;
            marked(b, () -> {
                b.setRotX((float) -Math.toRadians(v[k]));
                b.setRotY((float) -Math.toRadians(v[k + 1]));
                b.setRotZ((float) Math.toRadians(v[k + 2]));
                b.setPosX((float) v[k + 3]);
                b.setPosY((float) v[k + 4]);
                b.setPosZ((float) v[k + 5]);
                b.setScaleX((float) own);
            });
        }
    }

    /** Changes a bone but leaves GeckoLib's marks as they were (every elephant is drawn with the same bones). */
    private static void marked(GeoBone b, Runnable change) {
        boolean marked = b.hasRotationChanged() || b.hasPositionChanged() || b.hasScaleChanged();
        change.run();
        if (!marked) {
            b.resetStateChanges();
        }
    }

    // --- the water ----------------------------------------------------------------------------------------------------

    /** A place of the model (its file's pixels) in the world, or a way of it when {@code at} is none. */
    private static Vec3 world(AfricanElephantEntity e, Vec3 at, float yaw, double[] p) {
        double s = e.drawnSize() / 16.0, sin = Math.sin(yaw * Mth.DEG_TO_RAD), cos = Math.cos(yaw * Mth.DEG_TO_RAD);
        return at.add((p[0] * cos + p[2] * sin) * s, p[1] * s, (p[0] * sin - p[2] * cos) * s);
    }

    /** The water nearest to where the scene has it, a little about the place its trunk comes down (null: none). */
    @Nullable
    private double[] findWater(AfricanElephantEntity e, Vec3 at, float yaw) {
        double s = 16.0 / e.drawnSize(), best = Double.MAX_VALUE;
        double[] found = null, drinks = null;
        for (double[] k : scene.keys) {
            if (k[TrunkScene.AT_WATER] > 0 && k[2] < 1.5) {
                drinks = fit(k[1], 0, k[3], false);
                break;
            }
        }
        if (drinks == null) {
            return null;
        }
        for (double ahead = -0.6; ahead <= 1.4; ahead += 0.2) {
            for (double side = -0.8; side <= 0.8; side += 0.4) {
                double cost = Math.abs(ahead) + Math.abs(side);
                if (cost >= best) {
                    continue;
                }
                Vec3 there = world(e, at, yaw, along(drinks, new double[] {side * s, 0, -ahead * s}, 1));
                double top = surface(e, there);
                if (!Double.isNaN(top)) {
                    best = cost;
                    found = new double[] {side * s, (top - at.y) * s, -ahead * s};
                }
            }
        }
        return found;
    }

    /** The top of the open water at a place, a block over its feet to two below; none: not a number. */
    private static double surface(AfricanElephantEntity e, Vec3 there) {
        for (int y = 1; y >= -2; y--) {
            BlockPos p = BlockPos.containing(there.x, there.y + y, there.z);
            FluidState fluid = e.level().getFluidState(p);
            if (fluid.is(FluidTags.WATER)) {
                return p.getY() + fluid.getHeight(e.level(), p);
            }
            if (!e.level().getBlockState(p).getCollisionShape(e.level(), p).isEmpty()) {
                return Double.NaN;
            }
        }
        return Double.NaN;
    }

    private void blow(AfricanElephantEntity e, Vec3 at, float yaw, double t, double[] pose, double[][] turned, double[] shift) {
        if (!(e.level() instanceof ClientLevel level)) {
            return;
        }
        double[][] end = reach.tip(pose);
        Vec3 tip = world(e, at, yaw, along(shift, mul(turned, end[0]), 1));
        Vec3 way = world(e, Vec3.ZERO, yaw, mul(turned, end[1])).normalize();
        double size = e.drawnSize() * big;
        if (water != null && scene.sucks(t)) {
            WaterJet.suck(level, tip);
        }
        float hard = (float) scene.hard(t);
        if (hard > 0.02F) {
            Vec3 mouth = null;
            if (scene.mouth != null) {
                mouth = world(e, at, yaw, along(shift, mul(turned, fit(scene.mouth[0], scene.mouth[1], scene.mouth[2], true)), 1));
                if (hard >= WaterJet.DRIPS) {
                    way = mouth.add(0, size / 16.0, 0).subtract(tip).normalize();       // at its own mouth, a little high: water falls
                }
            }
            double tall = e.drawnSize() * high;
            WaterJet.blow(level, lastTip == null ? tip : lastTip, tip, way, hard, scene.speed / 320.0 * size, scene.tight, size, mouth,
                    new WaterJet.Back(at, yaw, 72.0 / 16 * tall, 19.0 / 16 * size, 32.0 / 16 * size, 38.0 / 16 * size));
        }
        lastTip = tip;
    }
}
