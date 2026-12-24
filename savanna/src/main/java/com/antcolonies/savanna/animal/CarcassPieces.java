package com.antcolonies.savanna.animal;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.ToDoubleFunction;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import net.minecraft.world.phys.Vec3;

/**
 * The pieces a carcass is eaten away in (Neon's peelable bodies, {@code docs/handoff/prey_carcasses.md}): each a bit of the
 * body's one number ({@link RemainsEntity#eaten}), the bones hidden once it is gone, the pieces over it that go first, and
 * where it lies. Read from {@code assets/antcolonies/carcasses/<model>.json} on both sides (the jar holds it on a server too).
 */
public final class CarcassPieces {
    /**
     * One piece: its bit, whether it is a bare bone (left when the meat is gone), the bits that go before it, its middle (model px), its bones;
     * of a bug, also where jaws take it (model px) and who can carry it off ({@code small}, {@code medium}, {@code team}).
     */
    public record Piece(String id, int bit, boolean bone, int before, Vec3 middle, List<String> bones, Vec3 grip, String carriers) {
    }

    private static final Map<String, CarcassPieces> LOADED = new ConcurrentHashMap<>();
    private final List<Piece> pieces = new ArrayList<>();
    /** The bits of every piece with meat on it (all but the bare bones). */
    private int meat;

    /** The pieces of this body model ({@code remains_impala_meaty}). */
    public static CarcassPieces of(String model) {
        return LOADED.computeIfAbsent(model, CarcassPieces::new);
    }

    private CarcassPieces(String model) {
        String path = "/assets/antcolonies/carcasses/" + model + ".json";
        try (InputStream in = CarcassPieces.class.getResourceAsStream(path)) {
            if (in == null) {
                throw new IllegalStateException("no carcass pieces " + path);
            }
            var list = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject().getAsJsonArray("pieces");
            Map<String, Integer> bits = new java.util.HashMap<>();
            for (JsonElement e : list) {
                bits.put(e.getAsJsonObject().get("id").getAsString(), e.getAsJsonObject().get("bit").getAsInt());
            }
            for (JsonElement e : list) {
                JsonObject o = e.getAsJsonObject();
                int before = 0;
                for (JsonElement r : o.getAsJsonArray("requires")) {
                    before |= 1 << bits.get(r.getAsString());
                }
                List<String> bones = new ArrayList<>();
                o.getAsJsonArray("bones").forEach(b -> bones.add(b.getAsString()));
                Vec3 middle = point(o, "centerPx");
                Piece p = new Piece(o.get("id").getAsString(), o.get("bit").getAsInt(), o.has("layer") && "bone".equals(o.get("layer").getAsString()), before,
                        middle, List.copyOf(bones), o.has("grip") ? point(o, "grip") : middle, o.has("carriers") ? o.get("carriers").getAsString() : "");
                pieces.add(p);
                if (!p.bone()) {
                    meat |= 1 << p.bit();
                }
            }
        } catch (IOException e) {
            throw new java.io.UncheckedIOException(path, e);
        }
    }

    private static Vec3 point(JsonObject o, String name) {
        var c = o.getAsJsonArray(name);
        return new Vec3(c.get(0).getAsDouble(), c.get(1).getAsDouble(), c.get(2).getAsDouble());
    }

    public List<Piece> pieces() {
        return pieces;
    }

    /** How many pieces have meat on them. */
    public int meatPieces() {
        return Integer.bitCount(meat);
    }

    /** How many of those are gone from a body eaten so far. */
    public int meatGone(int eaten) {
        return Integer.bitCount(eaten & meat);
    }

    /** The body with one more piece of meat gone: of those with nothing left over them the one this scores lowest; the same when none is left. */
    public int eat(int eaten, ToDoubleFunction<Piece> far) {
        Piece best = null;
        double least = Double.MAX_VALUE;
        for (Piece p : pieces) {
            if (!p.bone() && (eaten & 1 << p.bit()) == 0 && (eaten & p.before()) == p.before()) {
                double d = far.applyAsDouble(p);
                if (d < least) {
                    least = d;
                    best = p;
                }
            }
        }
        return best == null ? eaten : eaten | 1 << best.bit();
    }
}
