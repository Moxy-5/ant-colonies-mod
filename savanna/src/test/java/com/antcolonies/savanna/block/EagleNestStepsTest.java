package com.antcolonies.savanna.block;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;

import org.junit.jupiter.api.Test;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

/**
 * The eagles build their nest by the loads Neon's build list names (2026-11-30 night, {@code docs/plans/eagle-nest.md}
 * step 5): {@link EagleNestBlock#LOADS} says each of the 32 steps' load as the list does, so a new export of the list
 * that changes a step's load shows here.
 */
class EagleNestStepsTest {
    @Test
    void theNestsLoadsAreNeonsBuildList() throws Exception {
        try (InputStream in = EagleNestStepsTest.class.getResourceAsStream("/assets/antcolonies/nest/eagle_eyrie_build_plan.json")) {
            JsonObject plan = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
            StringBuilder loads = new StringBuilder();
            for (JsonElement step : plan.getAsJsonArray("steps")) {
                String material = step.getAsJsonObject().get("material").getAsString();
                loads.append(switch (material) {
                    case "fork" -> 'f';
                    case "thorn" -> 't';
                    case "green" -> 'g';
                    case "scatter" -> 's';
                    case "dead_grass" -> 'd';
                    case "down" -> 'w';
                    default -> '?';
                });
            }
            assertEquals(EagleNestBlock.FULL, loads.length(), "steps in the build list");
            assertEquals(loads.toString(), EagleNestBlock.LOADS, "the nest's loads against the build list");
        }
    }
}
