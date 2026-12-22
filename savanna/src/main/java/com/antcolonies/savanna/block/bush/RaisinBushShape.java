package com.antcolonies.savanna.block.bush;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * One raisin bush shape as {@code tools/raisin_bush.py game} grew it (the plan's step 2, {@code docs/plans/raisin-bush.md}):
 * its rough outline (three boxes stacked, for clicking and the block's outline), and for the insects at the fruit (the
 * plan's step 5) its perches and climbing lines. The tool writes them in pixels round the root crown, y up from the
 * ground, unturned ({@code data/antcolonies/raisin_bush/<kind>_<n>.json}); a bush's block state turns them by its facing,
 * a quarter turn clockwise (seen from above) for each step from north, as its block state's {@code y} turns its model.
 */
public final class RaisinBushShape {
    /** The three looks a bush grows through, each in {@link #SHAPES} shapes. */
    public enum Kind {
        SPROUT, YOUNG, GROWN;

        String file(int shape) {
            return name().toLowerCase(java.util.Locale.ROOT) + "_" + shape;
        }
    }

    /** The shapes of each kind (the tool's SEEDS). */
    public static final int SHAPES = 3;

    /**
     * A perch: a point on a twig over a fruit joint, the way an insect sitting there faces, the berry under it, whether a
     * berry box is drawn there, and its climbing line (an index into {@link #climbs}).
     */
    public record Perch(Vec3 at, Vec3 face, Vec3 berry, boolean box, int climb) {
        Perch turned(int quarters) {
            return new Perch(inBlock(at, quarters), turn(face, quarters), inBlock(berry, quarters), box, climb);
        }
    }

    private static final Map<Kind, RaisinBushShape[]> ALL = new EnumMap<>(Kind.class);

    private final double[][] outline;
    private final List<Perch> perches = new ArrayList<>();
    private final List<List<Vec3>> climbs = new ArrayList<>();
    private final Map<Integer, VoxelShape> shapes = new ConcurrentHashMap<>();

    private RaisinBushShape(JsonObject json) {
        JsonArray boxes = json.getAsJsonArray("outline");
        outline = new double[boxes.size()][];
        for (int i = 0; i < boxes.size(); i++) {
            JsonArray b = boxes.get(i).getAsJsonArray();
            outline[i] = new double[6];
            for (int k = 0; k < 6; k++) {
                outline[i][k] = b.get(k).getAsDouble();
            }
        }
        for (JsonElement line : json.getAsJsonArray("climbs")) {
            List<Vec3> points = new ArrayList<>();
            for (JsonElement p : line.getAsJsonArray()) {
                points.add(vec(p));
            }
            climbs.add(points);
        }
        for (JsonElement e : json.getAsJsonArray("perches")) {
            JsonObject p = e.getAsJsonObject();
            perches.add(new Perch(vec(p.get("at")), vec(p.get("face")), vec(p.get("berry")), p.get("box").getAsBoolean(),
                    p.get("climb").getAsInt()));
        }
    }

    private static Vec3 vec(JsonElement e) {
        JsonArray a = e.getAsJsonArray();
        return new Vec3(a.get(0).getAsDouble(), a.get(1).getAsDouble(), a.get(2).getAsDouble());
    }

    public static synchronized RaisinBushShape of(Kind kind, int shape) {
        RaisinBushShape[] shapes = ALL.computeIfAbsent(kind, k -> {
            RaisinBushShape[] made = new RaisinBushShape[SHAPES];
            for (int n = 0; n < SHAPES; n++) {
                String path = "/data/antcolonies/raisin_bush/" + k.file(n) + ".json";
                try (InputStream in = RaisinBushShape.class.getResourceAsStream(path)) {
                    if (in == null) {
                        throw new IllegalStateException("no raisin bush file " + path + " (tools/raisin_bush.py game writes it)");
                    }
                    made[n] = new RaisinBushShape(JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8))
                            .getAsJsonObject());
                } catch (java.io.IOException e) {
                    throw new IllegalStateException(e);
                }
            }
            return made;
        });
        return shapes[Math.floorMod(shape, SHAPES)];
    }

    /** A bush's quarter turns (clockwise from above) from its facing: north none, east one, south two, west three. */
    public static int quarters(Direction facing) {
        return switch (facing) {
            case EAST -> 1;
            case SOUTH -> 2;
            case WEST -> 3;
            default -> 0;
        };
    }

    /** A direction (or a point round the crown) turned by quarters, clockwise from above: x, z to -z, x each quarter. */
    static Vec3 turn(Vec3 v, int quarters) {
        double x = v.x, z = v.z;
        for (int i = 0; i < Math.floorMod(quarters, 4); i++) {
            double t = x;
            x = -z;
            z = t;
        }
        return new Vec3(x, v.y, z);
    }

    /** A point of the bush (pixels round its root crown) in blocks from its root block's lowest corner, turned. */
    public static Vec3 inBlock(Vec3 px, int quarters) {
        Vec3 t = turn(px, quarters);
        return new Vec3(t.x / 16.0 + 0.5, t.y / 16.0, t.z / 16.0 + 0.5);
    }

    /**
     * The outline seen from the block at (ox, oy, oz) from the root block (the root itself 0, 0, 0; a guard round it), in
     * that block's own coordinates: the whole bush's outline wherever it is clicked, so it is outlined as one.
     */
    public VoxelShape outline(int quarters, int ox, int oy, int oz) {
        int key = Math.floorMod(quarters, 4) * 1000 + (ox + 4) * 100 + (oy + 4) * 10 + (oz + 4);
        return shapes.computeIfAbsent(key, k -> {
            VoxelShape all = Shapes.empty();
            for (double[] b : outline) {
                Vec3 lo = inBlock(new Vec3(b[0], b[1], b[2]), quarters), hi = inBlock(new Vec3(b[3], b[4], b[5]), quarters);
                all = Shapes.or(all, Shapes.box(Math.min(lo.x, hi.x) - ox, lo.y - oy, Math.min(lo.z, hi.z) - oz,
                        Math.max(lo.x, hi.x) - ox, hi.y - oy, Math.max(lo.z, hi.z) - oz));
            }
            return all.optimize();
        });
    }

    /** Its perches turned, in blocks from its root block's lowest corner (their way faced turned too). */
    public List<Perch> perches(int quarters) {
        return perches.stream().map(p -> p.turned(quarters)).toList();
    }

    /** Its climbing lines turned, in blocks from its root block's lowest corner: from the ground outside up to a twig. */
    public List<List<Vec3>> climbs(int quarters) {
        return climbs.stream().map(line -> line.stream().map(p -> inBlock(p, quarters)).toList()).toList();
    }

    /** The outline's top, in blocks. */
    public double top() {
        double top = 0;
        for (double[] b : outline) {
            top = Math.max(top, b[4] / 16.0);
        }
        return top;
    }
}
