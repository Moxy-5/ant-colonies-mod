package com.antcolonies.savanna.client;

import java.util.Map;

import com.mojang.blaze3d.vertex.PoseStack;

import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;

/**
 * Lays a dead animal on the ground, not in it (2026-12-22). One death clip serves models of several sizes, so most of them
 * ended it sunk into the ground (a piglet 5 px of its model, a boar 3) or a little over it, while Neon's bodies lie on it:
 * each is moved up or down by its own share as it falls, so it lands where its body will lie and nothing hops when the
 * body takes its place. Measured offline, each death clip's last frame against Neon's body from above.
 */
final class LyingBody {
    /** How far each model is moved up as it falls (px of its model). */
    private static final Map<String, Float> UP = Map.ofEntries(Map.entry("buffalo", 0.0F), Map.entry("buffalo_calf", -3.2F),
            Map.entry("impala", -0.2F), Map.entry("impala_female", 0.25F), Map.entry("impala_fawn", 2.95F),
            Map.entry("warthog", 3.1F), Map.entry("warthog_sow", 3.35F), Map.entry("warthog_piglet", 5.2F),
            Map.entry("gemsbok", 0.0F), Map.entry("gemsbok_female", 0.3F), Map.entry("gemsbok_baby", 1.9F));
    /** It is down after this long (ticks: the shortest of the four death clips). */
    private static final float FALL = 20.0F;

    private LyingBody() {
    }

    /** Moves the whole of its fall's share (a body lying already). */
    static void lie(PoseStack pose, String model) {
        pose.translate(0.0F, UP.getOrDefault(model, 0.0F) / 16.0F, 0.0F);
    }

    /** The same for an animal still falling: as far as it has fallen (call it from the renderer's {@code applyRotations}). */
    static void fall(PoseStack pose, LivingEntity animal, String model, float partialTick) {
        if (animal.deathTime > 0) {
            float f = Mth.clamp((animal.deathTime - 1 + partialTick) / FALL, 0.0F, 1.0F);
            pose.translate(0.0F, f * f * (3.0F - 2.0F * f) * UP.getOrDefault(model, 0.0F) / 16.0F, 0.0F);
        }
    }
}
