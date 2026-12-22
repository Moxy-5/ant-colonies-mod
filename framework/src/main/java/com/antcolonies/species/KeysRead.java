package com.antcolonies.species;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.datafixers.util.Pair;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.JsonOps;
import com.mojang.serialization.MapLike;

/**
 * Review R6-14: the species files' readers (the codecs) take a default for an optional key that is not there and
 * pass over a key they do not know, so a misspelt key or section ("defense", "keep_gong") quietly used a number nobody
 * chose, or switched a whole system off, with nothing in the log. This reads a file as the game does and notes every
 * key some reader asked for; {@link #unread} lists the rest, each a likely misspelling. Notes (keys starting with
 * {@code _}) are for people and never read.
 */
final class KeysRead extends JsonOps {
    private final Map<JsonObject, Set<String>> read = new IdentityHashMap<>();

    KeysRead() {
        super(false);
    }

    /** A reader asked for this key of this object (a section's path found in the file, say). */
    void mark(JsonObject object, String key) {
        read.computeIfAbsent(object, any -> new HashSet<>()).add(key);
    }

    private void markAll(JsonObject object) {
        read.computeIfAbsent(object, any -> new HashSet<>()).addAll(object.keySet());
    }

    @Override
    public DataResult<MapLike<JsonElement>> getMap(JsonElement input) {
        DataResult<MapLike<JsonElement>> map = super.getMap(input);
        if (!(input instanceof JsonObject object)) {
            return map;
        }
        return map.map(inner -> new MapLike<>() {
            @Override
            public JsonElement get(JsonElement key) {
                if (key != null && key.isJsonPrimitive()) {
                    mark(object, key.getAsString());
                }
                return inner.get(key);
            }

            @Override
            public JsonElement get(String key) {
                mark(object, key);
                return inner.get(key);
            }

            @Override
            public Stream<Pair<JsonElement, JsonElement>> entries() {
                markAll(object); // (a map read whole, such as a body per caste)
                return inner.entries();
            }

            @Override
            public String toString() {
                return inner.toString();
            }
        });
    }

    @Override
    public DataResult<Stream<Pair<JsonElement, JsonElement>>> getMapValues(JsonElement input) {
        if (input instanceof JsonObject object) {
            markAll(object);
        }
        return super.getMapValues(input);
    }

    /** Every key of the file no reader asked for, by its path ({@code raids.column.spaceing}), notes aside. */
    List<String> unread(JsonElement file) {
        List<String> out = new ArrayList<>();
        walk(file, "", out);
        return out;
    }

    private void walk(JsonElement element, String path, List<String> out) {
        if (element instanceof JsonArray array) {
            for (int i = 0; i < array.size(); i++) {
                walk(array.get(i), path + "[" + i + "]", out);
            }
            return;
        }
        if (!(element instanceof JsonObject object)) {
            return;
        }
        Set<String> asked = read.getOrDefault(object, Set.of());
        for (Map.Entry<String, JsonElement> entry : object.entrySet()) {
            String key = entry.getKey();
            if (key.startsWith("_")) {
                continue;
            }
            String at = path.isEmpty() ? key : path + "." + key;
            if (!asked.contains(key)) {
                out.add(at);
            } else {
                walk(entry.getValue(), at, out);
            }
        }
    }
}
