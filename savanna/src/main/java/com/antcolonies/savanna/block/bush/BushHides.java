package com.antcolonies.savanna.block.bush;

import com.antcolonies.savanna.block.lily.GrownLilyBlock;
import com.antcolonies.savanna.block.plant.WoodlandBushBlock;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * Where small insects hide in a bush by day (2026-12-09, the user: crickets "crawl up into the bush so there fully covered
 * and with a maximum of 2 crickets"; the first take, three on the ground under it, came the same day). A grown bush that
 * is alive (the raisin bush, the woodland bush, the natal plum, the kei apple, the popcorn cassia, the black thorn; the sickle bush, too open, has no roosts; a burned one hides
 * nothing) has {@link #PLACES} roosts up in its crown, each on one of its climbing lines (the bush files' {@code climbs}:
 * from the ground outside its crown in to a stem's foot, up the stem and out along a branch). An insect that hides in
 * bushes ({@code SmallCreature.hidesInBushes}) walks to a free roost's line at its foot and climbs it to the roost
 * ({@code animal/BushClimb}). A bush's blocks have nothing to bump into, so such an insect's routes go through them
 * ({@link #bushBlock}); every other animal's still go round.
 * <p>
 * The roosts are found offline, by looking: {@code tools/bush_roosts.js} sets a cricket at every point of the bush's lines
 * at least 6 px up, as the climb sets it, and draws lines from its body to the eyes of players standing round the bush
 * through the bush's real model and leaf pictures; each grown form keeps the two it hides best, written to its
 * {@code data/antcolonies/<bush>/roosts.json} (the build check {@code BushRoostsTest} keeps them on their lines). Two rules
 * by height and nearness to the stems came first the same day, and both left crickets glimpsed through gaps in the
 * leaves in the films. Fun first, inspired by real armored crickets and katydids sheltering in shrubs by day.
 */
public final class BushHides {
    /** Roosts in one bush (the user's two). */
    public static final int PLACES = 2;

    /** Each bush's roosts by its grown form ("grown_0" ...), read from its roosts file once. */
    private static final Map<String, Map<String, List<Roost>>> ROOSTS = new ConcurrentHashMap<>();

    /** A roost: on climbing line {@code line}, past its point {@code point} and {@code frac} of the stretch after it. */
    private record Roost(int line, int point, double frac) {
    }

    private BushHides() {
    }

    /** Whether this is one of a bush's blocks that are walls to routes (its root block or a guard). */
    public static boolean bushBlock(BlockState s) {
        Block b = s.getBlock();
        return b instanceof RaisinBushBlock || b instanceof WoodlandBushBlock || b instanceof PlantGuardBlock g && g.walls();
    }

    /**
     * Whether this is a living bush's leaves at the ground (a low guard of any of our bushes, not burned): cover beside it
     * for the scrub hare ({@code ScrubHareGoals.coverAt}).
     */
    public static boolean leafyAt(BlockGetter level, BlockPos pos, BlockState state) {
        return state.getBlock() instanceof PlantGuardBlock g && g.walls() && state.getValue(PlantGuardBlock.OY) == 0
                && shelters(level.getBlockState(PlantGuardBlock.root(pos, state)));
    }

    /** Whether the bush whose root block this is hides insects now: grown and alive (not burned). */
    public static boolean shelters(BlockState root) {
        return root.getBlock() instanceof RaisinBushBlock && RaisinBushBlock.living(root)
                || root.getBlock() instanceof WoodlandBushBlock bush && bush.living(root);
    }

    /**
     * The climbs to the bush's roosts (index: the roost, {@link #PLACES} of them; each from the ground outside its crown to
     * the roost at its end, in world blocks), for the bush whose root block this is; none for anything else.
     */
    public static List<List<Vec3>> climbs(BlockPos root, BlockState state) {
        List<List<Vec3>> out = new ArrayList<>();
        for (List<Vec3> line : walks(state)) {
            out.add(line.stream().map(p -> p.add(root.getX(), root.getY(), root.getZ())).toList());
        }
        return out;
    }

    /** The walks up the bush's climbing lines to its roosts (blocks from its root block's lowest corner, turned). */
    private static List<List<Vec3>> walks(BlockState state) {
        String bush;
        int form;
        List<List<Vec3>> lines;
        if (state.getBlock() instanceof RaisinBushBlock) {
            bush = "raisin_bush";
            form = state.getValue(RaisinBushBlock.SHAPE);
            lines = RaisinBushBlock.shapeOf(state).climbs(RaisinBushShape.quarters(state.getValue(RaisinBushBlock.FACING)));
        } else if (state.getBlock() instanceof WoodlandBushBlock woodland) {
            bush = woodland.species();
            form = state.getValue(woodland.shapeProperty());
            lines = woodland.shapeOf(state).climbs(GrownLilyBlock.quarters(state));
        } else {
            return List.of();
        }
        List<List<Vec3>> out = new ArrayList<>();
        for (Roost r : roosts(bush).getOrDefault("grown_" + form, List.of())) {
            if (r.line() >= lines.size() || r.point() + (r.frac() > 0.0 ? 1 : 0) >= lines.get(r.line()).size()) {
                continue;                       // (a file behind its bush: the build check catches it)
            }
            List<Vec3> line = lines.get(r.line());
            List<Vec3> walk = new ArrayList<>(line.subList(0, r.point() + 1));
            if (r.frac() > 0.0) {
                walk.add(line.get(r.point()).lerp(line.get(r.point() + 1), r.frac()));
            }
            out.add(List.copyOf(walk));
        }
        return out;
    }

    /** A bush's roosts by grown form, from its {@code roosts.json} (none when it has no file). */
    private static Map<String, List<Roost>> roosts(String bush) {
        return ROOSTS.computeIfAbsent(bush, b -> {
            Map<String, List<Roost>> forms = new HashMap<>();
            try (InputStream in = BushHides.class.getResourceAsStream("/data/antcolonies/" + b + "/roosts.json")) {
                if (in == null) {
                    return forms;
                }
                JsonObject json = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
                for (Map.Entry<String, JsonElement> e : json.entrySet()) {
                    if (!e.getValue().isJsonArray()) {
                        continue;                   // (its note)
                    }
                    List<Roost> list = new ArrayList<>();
                    for (JsonElement r : e.getValue().getAsJsonArray()) {
                        JsonObject o = r.getAsJsonObject();
                        list.add(new Roost(o.get("line").getAsInt(), o.get("point").getAsInt(), o.get("frac").getAsDouble()));
                    }
                    forms.put(e.getKey(), List.copyOf(list));
                }
            } catch (IOException e) {
                throw new IllegalStateException(e);
            }
            return forms;
        });
    }
}
