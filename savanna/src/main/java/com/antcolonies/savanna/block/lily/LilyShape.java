package com.antcolonies.savanna.block.lily;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import com.antcolonies.savanna.block.bush.RaisinBushShape;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import net.minecraft.core.Vec3i;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * One savanna lily shape as {@code tools/savanna_lilies.py game} grew it ({@code docs/plans/lilies-and-moth.md}, step
 * 2), from {@code data/antcolonies/<river_lily | impala_lily>/<size>_<form>.json}, and the woodland plants' in the same
 * layout (Neon's {@code tools/woodland_flowers.js} and {@code woodland_plants.js}; {@code docs/plans/woodland-color.md}): each stage's rough outline (three
 * boxes stacked, for clicking and the block's outline) and perches (a point a moth hovers at, facing an open flower),
 * the blocks round and over its root block its model reaches into at any stage (where a grown one's guards stand), and
 * for a one-sided shape the way it leans. All in pixels round the root block's foot, y up from the ground, unturned; a
 * block state turns them by its facing, a quarter turn clockwise (seen from above) for each step from north, as its
 * block state's {@code y} turns its model ({@link RaisinBushShape#quarters}).
 */
public final class LilyShape {
    /** The five forms of each species (the tool's RIVER_FORMS and IMPALA_FORMS). */
    public static final int FORMS = 5;

    /** A moth's place at a flower: where it hovers, the way it faces, the flower's middle (in blocks once turned). */
    public record Perch(Vec3 at, Vec3 face, Vec3 flower) {
        Perch turned(int quarters) {
            return new Perch(RaisinBushShape.inBlock(at, quarters), turn(face, quarters), RaisinBushShape.inBlock(flower, quarters));
        }
    }

    private static final Map<String, LilyShape> ALL = new ConcurrentHashMap<>();

    private final Map<String, double[][]> outlines = new HashMap<>();
    private final Map<String, List<Perch>> perches = new HashMap<>();
    /** A water plant's floating pads a dragonfly perches on (the lotus's, Neon's {@code pad_perches}), by stage. */
    private final Map<String, List<Vec3>> pads = new HashMap<>();
    private final List<Vec3i> guards = new ArrayList<>();
    /** A woodland bush's climbing lines (Neon's {@code climbs}): from the ground outside to a stem's foot, up it and out a branch. */
    private final List<List<Vec3>> climbs = new ArrayList<>();
    private final double facing;
    private final double climbsToward;
    private final Map<String, VoxelShape> shapes = new ConcurrentHashMap<>();

    private LilyShape(JsonObject json) {
        for (Map.Entry<String, JsonElement> e : json.getAsJsonObject("outlines").entrySet()) {
            JsonArray boxes = e.getValue().getAsJsonArray();
            double[][] out = new double[boxes.size()][6];
            for (int i = 0; i < boxes.size(); i++) {
                for (int k = 0; k < 6; k++) {
                    out[i][k] = boxes.get(i).getAsJsonArray().get(k).getAsDouble();
                }
            }
            outlines.put(e.getKey(), out);
        }
        // a lily's or flower's perches are {at, face, flower}; a woodland bush's (Neon's flower_perches) bare points at its
        // blossoms, a visitor's place on the flower itself, facing down onto it; a young one's file may have none
        String perchKey = json.has("perches") ? "perches" : json.has("flower_perches") ? "flower_perches" : null;
        if (perchKey != null) {
            for (Map.Entry<String, JsonElement> e : json.getAsJsonObject(perchKey).entrySet()) {
                List<Perch> list = new ArrayList<>();
                for (JsonElement p : e.getValue().getAsJsonArray()) {
                    if (p.isJsonArray()) {
                        Vec3 at = vec(p);
                        list.add(new Perch(at, new Vec3(0, -1, 0), at));
                    } else {
                        JsonObject o = p.getAsJsonObject();
                        list.add(new Perch(vec(o.get("at")), vec(o.get("face")), vec(o.get("flower"))));
                    }
                }
                perches.put(e.getKey(), List.copyOf(list));
            }
        }
        if (json.has("pad_perches")) {
            for (Map.Entry<String, JsonElement> e : json.getAsJsonObject("pad_perches").entrySet()) {
                List<Vec3> list = new ArrayList<>();
                e.getValue().getAsJsonArray().forEach(p -> list.add(vec(p)));
                pads.put(e.getKey(), List.copyOf(list));
            }
        }
        for (JsonElement g : json.getAsJsonArray("guards")) {
            JsonArray a = g.getAsJsonArray();
            guards.add(new Vec3i(a.get(0).getAsInt(), a.get(1).getAsInt(), a.get(2).getAsInt()));
        }
        facing = json.has("facing") ? json.get("facing").getAsDouble() : Double.NaN;
        climbsToward = json.has("climbs_toward") ? json.get("climbs_toward").getAsDouble() : Double.NaN;
        if (json.has("climbs")) {
            for (JsonElement line : json.getAsJsonArray("climbs")) {
                List<Vec3> points = new ArrayList<>();
                for (JsonElement p : line.getAsJsonArray()) {
                    points.add(vec(p));
                }
                climbs.add(List.copyOf(points));
            }
        }
    }

    private static Vec3 vec(JsonElement e) {
        JsonArray a = e.getAsJsonArray();
        return new Vec3(a.get(0).getAsDouble(), a.get(1).getAsDouble(), a.get(2).getAsDouble());
    }

    /**
     * The shape of a species (river_lily, impala_lily or one of the woodland plants, {@code block/plant/WoodlandPlant}),
     * size (grown, young, sprout or seedling) and form (0 to 4; a woodland bush's 0 to 2).
     */
    public static LilyShape of(String species, String size, int form) {
        String path = "/data/antcolonies/" + species + "/" + size + "_" + Math.floorMod(form, FORMS) + ".json";
        return ALL.computeIfAbsent(path, p -> {
            try (InputStream in = LilyShape.class.getResourceAsStream(p)) {
                if (in == null) {
                    throw new IllegalStateException("no lily file " + p + " (tools/savanna_lilies.py game writes it)");
                }
                return new LilyShape(JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject());
            } catch (java.io.IOException e) {
                throw new IllegalStateException(e);
            }
        });
    }

    /** A direction (or a point round the root) turned by quarters, clockwise from above (as the raisin bush's). */
    static Vec3 turn(Vec3 v, int quarters) {
        double x = v.x, z = v.z;
        for (int i = 0; i < Math.floorMod(quarters, 4); i++) {
            double t = x;
            x = -z;
            z = t;
        }
        return new Vec3(x, v.y, z);
    }

    /**
     * The outline of a stage seen from the block at (ox, oy, oz) from the root block, in that block's own coordinates:
     * the whole plant's wherever it is clicked, so it is outlined as one.
     */
    public VoxelShape outline(String stage, int quarters, int ox, int oy, int oz) {
        String key = stage + "/" + Math.floorMod(quarters, 4) + "/" + ox + "/" + oy + "/" + oz;
        return shapes.computeIfAbsent(key, k -> {
            double[][] boxes = outlines.getOrDefault(stage, outlines.values().iterator().next());
            VoxelShape all = Shapes.empty();
            for (double[] b : boxes) {
                Vec3 lo = RaisinBushShape.inBlock(new Vec3(b[0], b[1], b[2]), quarters);
                Vec3 hi = RaisinBushShape.inBlock(new Vec3(b[3], b[4], b[5]), quarters);
                all = Shapes.or(all, Shapes.box(Math.min(lo.x, hi.x) - ox, lo.y - oy, Math.min(lo.z, hi.z) - oz,
                        Math.max(lo.x, hi.x) - ox, hi.y - oy, Math.max(lo.z, hi.z) - oz));
            }
            return all.optimize();
        });
    }

    /** Where a grown one's guards stand (the blocks its model reaches into at any stage), turned. */
    public List<Vec3i> guards(int quarters) {
        return guards.stream().map(g -> {
            Vec3 t = turn(new Vec3(g.getX(), g.getY(), g.getZ()), quarters);
            return new Vec3i((int) Math.round(t.x), g.getY(), (int) Math.round(t.z));
        }).toList();
    }

    /** A stage's perches turned, in blocks from its root block's lowest corner (none when no flower is open). */
    public List<Perch> perches(String stage, int quarters) {
        return perches.getOrDefault(stage, List.of()).stream().map(p -> p.turned(quarters)).toList();
    }

    /** Its climbing lines turned, in blocks from its root block's lowest corner (none but a woodland bush's). */
    public List<List<Vec3>> climbs(int quarters) {
        return climbs.stream().map(line -> line.stream().map(p -> RaisinBushShape.inBlock(p, quarters)).toList()).toList();
    }

    /**
     * A stage's floating pads a dragonfly perches on (the prey batch 2 plan, step 3), turned, in blocks from its root
     * block's lowest corner (none for a plant with no pads).
     */
    public List<Vec3> pads(String stage, int quarters) {
        return pads.getOrDefault(stage, List.of()).stream().map(p -> RaisinBushShape.inBlock(p, quarters)).toList();
    }

    /** Whether it is a one-sided shape, leaning one way. */
    public boolean oneSided() {
        return !Double.isNaN(facing);
    }

    /** The way a one-sided shape leans, unturned: degrees round from +x toward +z. */
    public double leaning() {
        return facing;
    }

    /** Whether it is a climber's shape, leaning into a bush beside it (the flame lily's). */
    public boolean climber() {
        return !Double.isNaN(climbsToward);
    }

    /** The way a climber leans into its bush, unturned: degrees round from +x toward +z. */
    public double climbsToward() {
        return climbsToward;
    }

    /** How far a stage's outline reaches out from its root block's middle, sideways, in blocks (its farthest box side). */
    public double reach(String stage) {
        double reach = 0;
        for (double[] b : outlines.getOrDefault(stage, new double[0][])) {
            reach = Math.max(reach, Math.max(Math.max(Math.abs(b[0]), Math.abs(b[3])), Math.max(Math.abs(b[2]), Math.abs(b[5]))) / 16.0);
        }
        return reach;
    }

    /** A stage's outline top, in blocks. */
    public double top(String stage) {
        double top = 0;
        for (double[] b : outlines.getOrDefault(stage, new double[0][])) {
            top = Math.max(top, b[4] / 16.0);
        }
        return top;
    }
}
