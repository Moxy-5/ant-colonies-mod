package com.antcolonies.savanna.client;

import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.animal.LeopardTortoiseEntity;

import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import software.bernie.geckolib.animation.AnimationState;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.model.DefaultedEntityGeoModel;

/**
 * The leopard tortoise's model (2026-12-10): Neon's clips as made ({@code tools/leopard_tortoise_models.py}); standing calm,
 * its neck and head turn toward what catches its eye ({@link LeopardTortoiseEntity#attention}), shared along the neck (my
 * picks). Grazing, drinking, walking, in its shell or lying, its clips carry its head alone.
 */
public class LeopardTortoiseModel extends DefaultedEntityGeoModel<LeopardTortoiseEntity> {
    /** Looking about only within this many blocks of the camera, how far forward of its middle its eyes are (model px), and its head's turn at most (degrees). */
    private static final double NEAR = 32.0, EYES_AHEAD = 12.0, HEAD_TURN = 50.0;

    public LeopardTortoiseModel() {
        super(ResourceLocation.fromNamespaceAndPath(SavannaMod.MODID, "leopard_tortoise"));
    }

    @Override
    public void setCustomAnimations(LeopardTortoiseEntity tortoise, long instanceId, AnimationState<LeopardTortoiseEntity> state) {
        super.setCustomAnimations(tortoise, instanceId, state);
        float pt = state.getPartialTick();
        double x = Mth.lerp(pt, tortoise.xo, tortoise.getX()), y = Mth.lerp(pt, tortoise.yo, tortoise.getY()), z = Mth.lerp(pt, tortoise.zo, tortoise.getZ());
        if (Minecraft.getInstance().gameRenderer.getMainCamera().getPosition().distanceToSqr(x, y, z) > NEAR * NEAR) {
            return;
        }
        boolean looks = !tortoise.isDeadOrDying() && !tortoise.walking() && tortoise.doing() == LeopardTortoiseEntity.CALM
                && !(tortoise.getCustomName() != null && tortoise.getCustomName().getString().startsWith("film:"));
        float yaw = Mth.rotLerp(pt, tortoise.yBodyRotO, tortoise.yBodyRot);
        double ahead = EYES_AHEAD * LeopardTortoiseEntity.MODEL_SCALE * tortoise.getScale() / 16.0;
        tortoise.attention.aim(tortoise, pt, x - Mth.sin(yaw * Mth.DEG_TO_RAD) * ahead, z + Mth.cos(yaw * Mth.DEG_TO_RAD) * ahead, yaw,
                looks ? HEAD_TURN : 0.0);
        if (Math.abs(tortoise.attention.headAim) > 1.0E-3) {      // eased out, never dropped
            turnY(getAnimationProcessor().getBone("neck_1"), tortoise.attention.headAim * 0.25);
            turnY(getAnimationProcessor().getBone("neck_2"), tortoise.attention.headAim * 0.3);
            turnY(getAnimationProcessor().getBone("head"), tortoise.attention.headAim * 0.45);
        }
    }

    /** Turns a bone this many degrees more about its up axis (toward its right for positive), leaving the marks. */
    private static void turnY(GeoBone bone, double degrees) {
        if (bone == null) {
            return;
        }
        boolean marked = bone.hasRotationChanged() || bone.hasPositionChanged() || bone.hasScaleChanged();
        bone.setRotY(bone.getRotY() - (float) Math.toRadians(degrees));
        if (!marked) {
            bone.resetStateChanges();
        }
    }
}
