package com.antcolonies.savanna.block.hive;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import com.antcolonies.savanna.SavannaMod;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Neon's hive files read as the game draws them (the bees' plan, stage 1): which model and which turn a hive block's
 * state is drawn with (its block state file, {@code assets/antcolonies/blockstates/<block>.json}, the one place that
 * says so), and the block's outline from that model's boxes. Read from the mod's own files on either side: the server
 * needs the outlines, the client's wall of bees the turn ({@code client/bee/HiveWallModel}).
 */
public final class HiveModels {
    /** A line of a block state file: the property values it is for, its model and its turn about the up axis. */
    public record Variant(Map<String, String> when, String model, int y) {
    }

    private static final Map<String, List<Variant>> VARIANTS = new ConcurrentHashMap<>();
    private static final Map<BlockState, Variant> CHOSEN = new ConcurrentHashMap<>();
    private static final Map<BlockState, VoxelShape> SHAPES = new ConcurrentHashMap<>();
    private static final Map<String, double[]> BOUNDS = new ConcurrentHashMap<>();

    private HiveModels() {
    }

    private static JsonObject json(String path) {
        try (InputStream in = HiveModels.class.getResourceAsStream("/assets/" + SavannaMod.MODID + "/" + path)) {
            if (in == null) {
                throw new IllegalStateException("no file assets/" + SavannaMod.MODID + "/" + path);
            }
            return JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
        } catch (IOException e) {
            throw new IllegalStateException("cannot read " + path, e);
        }
    }

    /** Every line of a block's state file. */
    public static List<Variant> variants(String block) {
        return VARIANTS.computeIfAbsent(block, b -> {
            List<Variant> out = new ArrayList<>();
            for (Map.Entry<String, JsonElement> e : json("blockstates/" + b + ".json").getAsJsonObject("variants").entrySet()) {
                Map<String, String> when = new HashMap<>();
                for (String pair : e.getKey().split(",")) {
                    if (!pair.isEmpty()) {
                        String[] kv = pair.split("=");
                        when.put(kv[0], kv[1]);
                    }
                }
                JsonObject v = e.getValue().getAsJsonObject();
                String model = v.get("model").getAsString();
                out.add(new Variant(when, model.substring(model.indexOf(':') + 1), v.has("y") ? v.get("y").getAsInt() : 0));
            }
            return List.copyOf(out);
        });
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static String value(BlockState state, Property property) {
        return property.getName(state.getValue(property));
    }

    /** The line of its block's state file this state is drawn by (the first that fits it), or null. */
    public static Variant variant(BlockState state) {
        Variant known = CHOSEN.get(state);
        if (known != null) {
            return known;
        }
        Block block = state.getBlock();
        for (Variant v : variants(BuiltInRegistries.BLOCK.getKey(block).getPath())) {
            boolean fits = true;
            for (Map.Entry<String, String> w : v.when().entrySet()) {
                Property<?> property = block.getStateDefinition().getProperty(w.getKey());
                if (property == null || !value(state, property).equals(w.getValue())) {
                    fits = false;
                    break;
                }
            }
            if (fits) {
                CHOSEN.put(state, v);
                return v;
            }
        }
        return null;
    }

    /**
     * The model's turn as quarter turns for {@code client/bee/BeeWall#cling}: a state file's {@code y} turns a model
     * clockwise seen from above (Minecraft turns it by minus y about the up axis), the wall's quarter turns the other
     * way, so 90 is 3 (checked against Minecraft's own turn by {@code HiveModelsTest}).
     */
    public static int quarterTurns(BlockState state) {
        Variant v = variant(state);
        return v == null ? 0 : quarterTurns(v.y());
    }

    /** A state file's {@code y} (0, 90, 180, 270) as the wall's quarter turns. */
    public static int quarterTurns(int y) {
        return Math.floorMod(-y / 90, 4);
    }

    /**
     * A box's ground plan (x0 z0 x1 z1, pixels) turned as a state file's {@code y} turns its model: a clockwise quarter
     * seen from above a step, x' = 16 - z, z' = x.
     */
    public static double[] turned(double[] plan, int y) {
        double x0 = plan[0], z0 = plan[1], x1 = plan[2], z1 = plan[3];
        for (int i = 0; i < Math.floorMod(y / 90, 4); i++) {
            double nx0 = 16 - z1, nx1 = 16 - z0;
            z0 = x0;
            z1 = x1;
            x0 = nx0;
            x1 = nx1;
        }
        return new double[] {x0, z0, x1, z1};
    }

    /** A model's boxes' bounds in pixels (x0 y0 z0 x1 y1 z1), or null for a model with no boxes. */
    public static double[] bounds(String model) {
        double[] b = BOUNDS.computeIfAbsent(model, m -> {
            JsonObject json = json("models/" + m + ".json");
            if (!json.has("elements") || json.getAsJsonArray("elements").isEmpty()) {
                return new double[0];
            }
            double[] out = {16, 16, 16, 0, 0, 0};
            for (JsonElement e : json.getAsJsonArray("elements")) {
                var from = e.getAsJsonObject().getAsJsonArray("from");
                var to = e.getAsJsonObject().getAsJsonArray("to");
                for (int k = 0; k < 3; k++) {
                    out[k] = Math.min(out[k], Math.min(from.get(k).getAsDouble(), to.get(k).getAsDouble()));
                    out[3 + k] = Math.max(out[3 + k], Math.max(from.get(k).getAsDouble(), to.get(k).getAsDouble()));
                }
            }
            return out;
        });
        return b.length == 0 ? null : b;
    }

    /**
     * The outline of a hive block: the bounds of its model's boxes, turned as the state file turns the model, kept
     * inside the block (the wall's bees and a few combs reach a little past it; the outline does not).
     */
    public static VoxelShape shape(BlockState state) {
        return SHAPES.computeIfAbsent(state, s -> {
            Variant v = variant(s);
            double[] b = v == null ? null : bounds(v.model());
            if (b == null) {
                return Shapes.empty();
            }
            double[] plan = turned(new double[] {b[0], b[2], b[3], b[5]}, v.y());
            double x0 = plan[0], z0 = plan[1], x1 = plan[2], z1 = plan[3];
            double y0 = Math.max(0, b[1]), y1 = Math.min(16, b[4]);
            x0 = Math.max(0, x0);
            z0 = Math.max(0, z0);
            x1 = Math.min(16, x1);
            z1 = Math.min(16, z1);
            return x1 - x0 < 0.5 || y1 - y0 < 0.5 || z1 - z0 < 0.5 ? Shapes.empty() : Block.box(x0, y0, z0, x1, y1, z1);
        });
    }
}
