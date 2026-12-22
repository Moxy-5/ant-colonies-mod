package com.antcolonies.savanna.client;

import org.joml.Quaternionf;

import com.antcolonies.client.BoneMeshRenderer;
import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.animal.HoneyBeeQueenEntity;

import com.mojang.blaze3d.vertex.PoseStack;

import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.model.DefaultedEntityGeoModel;

/**
 * Draws an opened hollow's queen (the bees' plan, stage 5, part E): Neon's queen model at the card's scale, see-through
 * where her wings are (as the workers), clinging on the comb's edge in her perch's turn and spun about the way out of the
 * comb as she turns round on it; her stinger hidden (it shows only in the workers' sting clips).
 */
public class HoneyBeeQueenRenderer extends BoneMeshRenderer<HoneyBeeQueenEntity> {
    public HoneyBeeQueenRenderer(EntityRendererProvider.Context context) {
        super(context, new Model());
        withScale(HoneyBeeQueenEntity.MODEL_SCALE);
        shadowRadius = 0.0F;
    }

    static final class Model extends DefaultedEntityGeoModel<HoneyBeeQueenEntity> {
        Model() {
            super(ResourceLocation.fromNamespaceAndPath(SavannaMod.MODID, "honey_bee_queen"));
        }

        @Override
        public ResourceLocation getAnimationResource(HoneyBeeQueenEntity queen) {
            return ResourceLocation.fromNamespaceAndPath(SavannaMod.MODID, "animations/entity/honey_bee.animation.json");
        }

        @Override
        public void setCustomAnimations(HoneyBeeQueenEntity queen, long instanceId,
                software.bernie.geckolib.animation.AnimationState<HoneyBeeQueenEntity> state) {
            super.setCustomAnimations(queen, instanceId, state);
            for (String name : new String[] {"stinger", "pollen_l", "pollen_r"}) {
                software.bernie.geckolib.cache.object.GeoBone bone = getAnimationProcessor().getBone(name);
                if (bone != null) {
                    bone.setHidden(true);
                }
            }
        }
    }

    @Override
    public RenderType getRenderType(HoneyBeeQueenEntity queen, ResourceLocation texture, MultiBufferSource buffers, float partialTick) {
        return RenderType.entityTranslucent(texture);
    }

    @Override
    protected void applyRotations(HoneyBeeQueenEntity queen, PoseStack poseStack, float ageInTicks, float rotationYaw, float partialTick,
            float nativeScale) {
        poseStack.mulPose(new Quaternionf(queen.base()).rotateY(queen.spin(partialTick)));
    }

    @Override
    protected float getDeathMaxRotation(HoneyBeeQueenEntity queen) {
        return 0;
    }
}
