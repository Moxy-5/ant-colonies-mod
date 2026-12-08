package com.antcolonies.savanna.bee;

import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import org.joml.Matrix4f;
import org.joml.Vector3f;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;

/**
 * Neon's places for the bees on a hive ({@code assets/antcolonies/beehive/curtain_slots.json}), read on both sides: the
 * still wall drawn into the hive block's picture ({@code client/bee/BeeWall}) and the real bees landing on the comb and
 * the apron (the bees' plan {@code docs/plans/honey-bees-game.md}, stage 3) stand on the same slots, so a bee comes down
 * where the wall's bees sit.
 *
 * <p>A slot is seven numbers: x y z from the middle of the bottom of the hive's upper block, the outward normal x y z,
 * and the bee's turn about that normal. A stage's slots are in the card's launch order: the first fly off first when
 * the hive is angry ({@link #launched}), the last stay when it is smoked ({@link #smoked}).
 */
public final class HiveSlots {
    private static JsonObject file;

    private HiveSlots() {
    }

    private static synchronized JsonObject file() {
        if (file == null) {
            try (var in = HiveSlots.class.getResourceAsStream("/assets/antcolonies/beehive/curtain_slots.json")) {
                file = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
            } catch (IOException | RuntimeException e) {
                throw new IllegalStateException("no beehive/curtain_slots.json", e);
            }
        }
        return file;
    }

    /** One of the card's numbers about the bee model ({@code bee_model} in the file). */
    public static float number(String key) {
        return file().getAsJsonObject("bee_model").get(key).getAsFloat();
    }

    /** The slots of a hanging hive's stage, {@code stage} as the file names it ({@code kind} is {@code hanging}). */
    public static float[][] slots(String kind, String stage) {
        return read(file().getAsJsonObject(kind).getAsJsonObject(stage).getAsJsonArray("slots"));
    }

    /** The guards' slots on a hollow-tree hive's landing apron, outside the bark (Neon's {@code exterior_slots}). */
    public static float[][] apron(String stage) {
        return read(file().getAsJsonObject("cavity").getAsJsonObject(stage).getAsJsonArray("exterior_slots"));
    }

    /**
     * The bees of a hollow-tree hive's stage: closed, only the guards on the landing apron outside the bark; opened,
     * those and the bees on the combs inside ({@code interior_slots}).
     */
    public static float[][] cavity(String stage, boolean opened) {
        float[][] out = apron(stage);
        if (!opened) {
            return out;
        }
        float[][] in = court(read(file().getAsJsonObject("cavity").getAsJsonObject(stage).getAsJsonArray("interior_slots")), queenPerch(stage));
        float[][] both = Arrays.copyOf(out, out.length + in.length);
        System.arraycopy(in, 0, both, out.length, in.length);
        return both;
    }

    /** Room the nurses leave round the queen (blocks, from her perch: across, below and above, her walk up included). */
    static final float COURT_ACROSS = 0.2F, COURT_BELOW = 0.22F, COURT_ABOVE = 0.4F;

    /**
     * An opened hollow's nurses less those on the queen's patch of comb (stage 5): a real queen's court stands in a ring
     * round her, facing her, so she is seen among them (filmed: with every nurse slot drawn she was lost in the crowd).
     */
    private static float[][] court(float[][] nurses, @javax.annotation.Nullable float[] perch) {
        if (perch == null) {
            return nurses;
        }
        List<float[]> out = new ArrayList<>();
        for (float[] n : nurses) {
            float dx = n[0] - perch[0], dy = n[1] - perch[1];
            if (Math.abs(dx) < COURT_ACROSS && dy > -COURT_BELOW && dy < COURT_ABOVE) {
                continue;
            }
            out.add(n);
        }
        return out.toArray(new float[0][]);
    }

    /**
     * Where the queen of an opened hollow of this stage clings (Neon's {@code queen_perch}: the middle comb's front edge,
     * from the middle of the bottom of the upper block, before the facing's turn), or null when the stage has none (a new
     * hollow's first combs, an empty one).
     */
    @javax.annotation.Nullable
    public static float[] queenPerch(String stage) {
        JsonObject s = file().getAsJsonObject("cavity").getAsJsonObject(stage);
        if (s == null || !s.has("queen_perch") || s.get("queen_perch").isJsonNull()) {
            return null;
        }
        JsonArray p = s.getAsJsonArray("queen_perch");
        return new float[] {p.get(0).getAsFloat(), p.get(1).getAsFloat(), p.get(2).getAsFloat()};
    }

    /**
     * The slots of one of a hive's two blocks, in that block's own frame: the upper block's are those from its floor up,
     * the lower block's those below it, lifted a block (the file's are all from the upper block's floor). Each half's
     * bees are drawn and lit with its own block.
     */
    public static float[][] half(float[][] slots, boolean lower) {
        List<float[]> out = new ArrayList<>();
        for (float[] slot : slots) {
            if ((slot[1] < 0) == lower) {
                float[] s = slot.clone();
                if (lower) {
                    s[1] += 1;
                }
                out.add(s);
            }
        }
        return out.toArray(new float[0][]);
    }

    private static float[][] read(JsonArray list) {
        float[][] slots = new float[list.size()][7];
        for (int i = 0; i < slots.length; i++) {
            JsonObject slot = list.get(i).getAsJsonObject();
            JsonArray pos = slot.getAsJsonArray("pos"), norm = slot.getAsJsonArray("norm");
            for (int k = 0; k < 3; k++) {
                slots[i][k] = pos.get(k).getAsFloat();
                slots[i][3 + k] = norm.get(k).getAsFloat();
            }
            slots[i][6] = slot.get("yaw_j").getAsFloat();
        }
        return slots;
    }

    /** How many of a wall's bees fly off when the hive is angry (the card: up to 120, at most 52 in 100). */
    public static int launched(int wall) {
        return Math.min(120, (int) Math.floor(wall * 0.52));
    }

    /**
     * Every bee a hive in this state can show with its wall full: a hanging comb's curtain, a hollow's apron (and the
     * bees on its combs inside when it is opened).
     */
    public static float[][] all(com.antcolonies.savanna.block.hive.HiveBlock hive, net.minecraft.world.level.block.state.BlockState state) {
        String stage = hive.stage(state).getSerializedName();
        return hive instanceof com.antcolonies.savanna.block.hive.CavityHiveBlock
                ? cavity(stage, state.getValue(com.antcolonies.savanna.block.hive.CavityHiveBlock.OPENED))
                : slots("hanging", stage);
    }

    /** The bees its wall shows now, as its wall state says (full, thinned after a swarm flew off, parted by smoke). */
    public static float[][] shown(com.antcolonies.savanna.block.hive.HiveBlock hive, net.minecraft.world.level.block.state.BlockState state) {
        float[][] all = all(hive, state);
        return switch (state.getValue(com.antcolonies.savanna.block.hive.HiveBlock.WALL)) {
            case FULL -> all;
            case THINNED -> afterLaunch(all, launched(all.length));
            case PARTED -> smoked(all);
        };
    }

    /**
     * The places the bees of an angry swarm fly off from (and back onto), lowest launch rank first (the bees' plan, stage
     * 4): a hanging comb's first {@link #launched} curtain slots, the very bees its wall leaves out when it thins; a
     * hollow's colony is inside its trunk, so its swarm is as many as its combs inside would launch and they pour out of
     * its slit over its apron's guards, round and round them.
     */
    public static float[][] launchers(com.antcolonies.savanna.block.hive.HiveBlock hive, net.minecraft.world.level.block.state.BlockState state) {
        String stage = hive.stage(state).getSerializedName();
        if (hive instanceof com.antcolonies.savanna.block.hive.CavityHiveBlock) {
            float[][] apron = apron(stage);
            int n = apron.length == 0 ? 0 : launched(cavity(stage, true).length);
            float[][] out = new float[n][];
            for (int i = 0; i < n; i++) {
                out[i] = apron[i % apron.length];
            }
            return out;
        }
        float[][] all = slots("hanging", stage);
        return Arrays.copyOf(all, launched(all.length));
    }

    /** The wall an angry hive keeps: the first {@code flown} slots are in the air. */
    public static float[][] afterLaunch(float[][] slots, int flown) {
        return Arrays.copyOfRange(slots, Math.min(flown, slots.length), slots.length);
    }

    /** The wall a smoked hive keeps: the last 34 in 100 (the file's {@code smoked_keep_ratio}), up at the crown. */
    public static float[][] smoked(float[][] slots) {
        return Arrays.copyOfRange(slots, slots.length - Math.round(slots.length * number("smoked_keep_ratio")), slots.length);
    }

    /**
     * A bee's place on the wall, in the block's own blocks (0 to 1 across the hive's upper block): head up along the
     * comb, its feet on it, tipped like a roof tile (the card's basis). {@code quarterTurns} turns the whole hive about
     * its middle, a quarter a step, for the block's facing. Its columns: the bee model's x (across it), y (out of the
     * comb) and z (from its head to its tail), and its place.
     */
    public static Matrix4f cling(float[] slot, int quarterTurns) {
        Vector3f at = new Vector3f(slot[0], slot[1], slot[2]), n = new Vector3f(slot[3], slot[4], slot[5]).normalize();
        float turn = (float) (Math.PI / 2) * quarterTurns;
        at.rotateY(turn);
        n.rotateY(turn);
        Vector3f u = new Vector3f(0, 1, 0).sub(new Vector3f(n).mul(n.y()));
        if (u.lengthSquared() < 1.0E-4F) {
            u.set(0, 0, 1).rotateY(turn);
        }
        u.normalize().rotateAxis(slot[6], n.x(), n.y(), n.z());
        Vector3f x = new Vector3f(u).cross(n);
        Matrix4f m = new Matrix4f(x.x(), x.y(), x.z(), 0, n.x(), n.y(), n.z(), 0, -u.x(), -u.y(), -u.z(), 0,
                at.x() + 0.5F, at.y(), at.z() + 0.5F, 1);
        return m.rotateX(number("curtain_shingle_pitch_rad"));
    }

    /** A real bee's place on a slot in the world: where its feet are, the way out of the comb, the way its head points. */
    public record Spot(Vec3 at, Vec3 out, Vec3 head) {
    }

    /**
     * A slot of the hive whose upper block is at {@code upper} as a real bee's place, lifted {@code proud} blocks out of
     * the comb (a real bee lands on the wall's still bees, not inside them).
     */
    public static Spot spot(BlockPos upper, float[] slot, int quarterTurns, double proud) {
        Matrix4f m = cling(slot, quarterTurns);
        Vector3f at = m.getTranslation(new Vector3f());
        Vector3f out = m.getColumn(1, new Vector3f()).normalize(), head = m.getColumn(2, new Vector3f()).negate().normalize();
        return new Spot(new Vec3(upper.getX() + at.x() + out.x() * proud, upper.getY() + at.y() + out.y() * proud,
                upper.getZ() + at.z() + out.z() * proud), new Vec3(out.x(), out.y(), out.z()), new Vec3(head.x(), head.y(), head.z()));
    }
}
