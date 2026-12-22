package com.antcolonies.savanna.client;

import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.animal.HoneyBeeEntity;

import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.animation.AnimationState;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.model.DefaultedEntityGeoModel;

/**
 * A real honey bee's model (the bees' plan, stage 3; Neon's models, {@code docs/handoff/east_african_honey_bee.md}): the
 * worker's, or the drone's with its own coat (the same clips), the very model the hive's still wall is made of. The
 * stinger shows only in its two sting clips (the defence, stage 4); the pollen baskets only on a forager that has packed
 * them.
 */
public class HoneyBeeModel extends DefaultedEntityGeoModel<HoneyBeeEntity> {
    private static final ResourceLocation DRONE_GEO = ResourceLocation.fromNamespaceAndPath(SavannaMod.MODID, "geo/entity/honey_bee_drone.geo.json"),
            DRONE_COAT = ResourceLocation.fromNamespaceAndPath(SavannaMod.MODID, "textures/entity/honey_bee_drone.png");

    public HoneyBeeModel() {
        super(ResourceLocation.fromNamespaceAndPath(SavannaMod.MODID, "honey_bee"));
    }

    @Override
    public ResourceLocation getModelResource(HoneyBeeEntity bee) {
        return bee.drone() ? DRONE_GEO : super.getModelResource(bee);
    }

    @Override
    public ResourceLocation getTextureResource(HoneyBeeEntity bee) {
        return bee.drone() ? DRONE_COAT : super.getTextureResource(bee);
    }

    @Override
    public void setCustomAnimations(HoneyBeeEntity bee, long instanceId, AnimationState<HoneyBeeEntity> state) {
        super.setCustomAnimations(bee, instanceId, state);
        hide("stinger", !bee.stinging());
        hide("pollen_l", !bee.pollen());
        hide("pollen_r", !bee.pollen());
    }

    private void hide(String name, boolean hidden) {
        GeoBone bone = getAnimationProcessor().getBone(name);
        if (bone != null) {
            bone.setHidden(hidden);
        }
    }
}
