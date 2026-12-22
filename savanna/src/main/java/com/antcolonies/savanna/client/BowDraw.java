package com.antcolonies.savanna.client;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

import com.antcolonies.entity.body.BodyPlans;
import com.antcolonies.entity.body.Turns;

import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.model.GeoModel;

/**
 * Drawing a steered walk bowed round its curve (the turn clips' bow, {@link Turns.Bow}; the Motion Studio phase 3, part C
 * step 5 part 3): each drawn piece no leg hangs from is turned its gain times the curve. Shared by every animal whose plan
 * has a bow (the lioness's, then the buffalo's, 2026-11-29).
 */
final class BowDraw {
    /** Each drawn piece's own turn a degree-a-px of curve (its bow), by the geo model it is drawn on. */
    private static final Map<ResourceLocation, Map<String, Double>> GAINS = new HashMap<>();

    private BowDraw() {
    }

    /**
     * The bow's gains by bone name (the plan's {@code turns.bow} on the pieces no leg hangs from, {@link Turns.Bow#gains}),
     * worked out once a geo model from its bones' parents; empty for no bow, or while its bones are not all there yet.
     */
    static Map<String, Double> gains(GeoModel<?> model, ResourceLocation geo, Turns.Bow bow) {
        if (bow == null) {
            return Map.of();
        }
        Map<String, Double> known = GAINS.get(geo);
        if (known != null) {
            return known;
        }
        BodyPlans.Plan plan = BodyPlans.ofGeo(geo);
        Set<String> carriers = new HashSet<>();
        for (String leg : bow.legs()) {
            GeoBone b = model.getAnimationProcessor().getBone(plan == null ? leg : plan.bone(leg));
            if (b == null) {
                return Map.of();                        // (never bow a piece a leg may hang from)
            }
            for (b = b.getParent(); b != null; b = b.getParent()) {
                carriers.add(b.getName());
            }
        }
        Map<String, Double> gains = new HashMap<>();
        bow.gains(role -> carriers.contains(plan == null ? role : plan.bone(role)))
                .forEach((role, gain) -> gains.put(plan == null ? role : plan.bone(role), gain));
        GAINS.put(geo, Map.copyOf(gains));
        return GAINS.get(geo);
    }

    /** Every bowed piece but {@code skip} (drawn by its caller, null: none) turned its gain times the curve. */
    static void apply(GeoModel<?> model, Map<String, Double> gains, double curve, String skip) {
        for (Map.Entry<String, Double> e : gains.entrySet()) {
            if (!e.getKey().equals(skip)) {
                turnBone(model.getAnimationProcessor().getBone(e.getKey()), curve * e.getValue());
            }
        }
    }

    /** A bone turned {@code left} degrees more about its own Y, as the clips' own turns are kept (+ to the animal's left). */
    static void turnBone(GeoBone bone, double left) {
        if (bone == null || Math.abs(left) < 1.0E-3) {
            return;
        }
        boolean marked = bone.hasRotationChanged() || bone.hasPositionChanged() || bone.hasScaleChanged();
        bone.setRotY(bone.getRotY() + (float) Math.toRadians(left));
        if (!marked) {
            bone.resetStateChanges();
        }
    }
}
