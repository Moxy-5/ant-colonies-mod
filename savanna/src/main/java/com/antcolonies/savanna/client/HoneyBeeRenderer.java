package com.antcolonies.savanna.client;

import org.joml.Quaternionf;

import com.antcolonies.client.BoneMeshRenderer;
import com.antcolonies.savanna.animal.HoneyBeeEntity;

import com.mojang.blaze3d.vertex.PoseStack;

import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * Draws a real honey bee (the bees' plan, stage 3): its model at Neon's scale, see-through where its wings are (as the
 * hive's still wall draws them). On what it sits on it is turned as it clings there (on the comb tipped as the wall's
 * bees are, {@link HoneyBeeEntity#surface}); in the air along its heading and pitch; taking off it turns from the one to
 * the other over its takeoff, and landing back, so a bee leaving the upright comb rights itself as it goes. A stinger
 * clinging to a creature (stage 4) is drawn where its cling point is on that creature this frame, turned with its body,
 * so it rides it with no lag.
 */
public class HoneyBeeRenderer extends BoneMeshRenderer<HoneyBeeEntity> {
    public HoneyBeeRenderer(EntityRendererProvider.Context context) {
        super(context, new HoneyBeeModel());
        withScale(HoneyBeeEntity.MODEL_SCALE);
        shadowRadius = 0.08F;
    }

    @Override
    public RenderType getRenderType(HoneyBeeEntity bee, ResourceLocation texture, MultiBufferSource buffers, float partialTick) {
        return RenderType.entityTranslucent(texture);
    }

    /** How far it is turned from its perch's turn toward its flight's (0 sitting, 1 flying). */
    static float airborne(HoneyBeeEntity bee, float partialTick) {
        float t = bee.doingFor() + partialTick;
        return switch (bee.doing()) {
            case HoneyBeeEntity.TAKEOFF -> Mth.clamp(t / HoneyBeeEntity.TAKEOFF_TICKS, 0.0F, 1.0F);
            case HoneyBeeEntity.LAND -> 1.0F - Mth.clamp(t / HoneyBeeEntity.LAND_TICKS, 0.0F, 1.0F);
            default -> bee.inAir() ? 1.0F : 0.0F;
        };
    }

    @Override
    public Vec3 getRenderOffset(HoneyBeeEntity bee, float partialTick) {
        net.minecraft.world.entity.Entity on = bee.riding();
        if (on == null || bee.isDeadOrDying()) {
            return super.getRenderOffset(bee, partialTick);
        }
        return com.antcolonies.savanna.animal.BeeDefender.place(on, bee.ridePoint(), partialTick).subtract(bee.getPosition(partialTick));
    }

    @Override
    protected void applyRotations(HoneyBeeEntity bee, PoseStack poseStack, float ageInTicks, float rotationYaw, float partialTick,
            float nativeScale) {
        net.minecraft.world.entity.Entity on = bee.riding();
        if (on != null && !bee.isDeadOrDying()) {
            poseStack.mulPose(com.antcolonies.savanna.animal.BeeDefender.clingTurn(on, bee.ridePoint(), partialTick));
            return;
        }
        float yaw = Mth.rotLerp(partialTick, bee.yRotO, bee.getYRot());
        float pitch = Mth.lerp(partialTick, bee.xRotO, bee.getXRot());
        Quaternionf air = HoneyBeeEntity.turnOf(HoneyBeeEntity.headAt(yaw, pitch), new Vec3(0, 1, 0));
        float t = airborne(bee, partialTick);
        t = t * t * (3 - 2 * t);
        poseStack.mulPose(t >= 1.0F ? air : bee.surface().slerp(air, t));
    }

    @Override
    protected float getDeathMaxRotation(HoneyBeeEntity bee) {
        return 0;
    }
}
