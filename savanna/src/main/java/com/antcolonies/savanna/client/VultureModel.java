package com.antcolonies.savanna.client;

import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.animal.VultureEntity;

import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import software.bernie.geckolib.animation.AnimationState;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.model.DefaultedEntityGeoModel;

/**
 * The vulture's model (2026-12-21): Neon's one model in its three coats, its clips as made. Sitting or standing calm, its
 * neck and head turn toward what catches its eye ({@link VultureEntity#attention}); else its clips carry its head alone.
 */
public class VultureModel extends DefaultedEntityGeoModel<VultureEntity> {
    /** Looking about only within this many blocks of the camera, how far forward of its middle its eyes are (model px), and its head's turn at most (degrees). */
    private static final double NEAR = 40.0, EYES_AHEAD = 14.0, HEAD_TURN = 70.0;
    private static final ResourceLocation[] COATS = {coat("vulture"), coat("vulture_bleached"), coat("vulture_griffon")};

    public VultureModel() {
        super(ResourceLocation.fromNamespaceAndPath(SavannaMod.MODID, "vulture"));
    }

    private static ResourceLocation coat(String name) {
        return ResourceLocation.fromNamespaceAndPath(SavannaMod.MODID, "textures/entity/" + name + ".png");
    }

    @Override
    public ResourceLocation getTextureResource(VultureEntity vulture) {
        return COATS[Mth.clamp(vulture.coat(), 0, COATS.length - 1)];
    }

    @Override
    public void setCustomAnimations(VultureEntity vulture, long instanceId, AnimationState<VultureEntity> state) {
        super.setCustomAnimations(vulture, instanceId, state);
        float pt = state.getPartialTick();
        double x = Mth.lerp(pt, vulture.xo, vulture.getX()), y = Mth.lerp(pt, vulture.yo, vulture.getY()), z = Mth.lerp(pt, vulture.zo, vulture.getZ());
        if (Minecraft.getInstance().gameRenderer.getMainCamera().getPosition().distanceToSqr(x, y, z) > NEAR * NEAR) {
            return;
        }
        boolean looks = !vulture.isDeadOrDying() && !vulture.walking() && !vulture.isNoGravity()
                && (vulture.doing() == VultureEntity.CALM || vulture.doing() == VultureEntity.PERCH)
                && !(vulture.getCustomName() != null && vulture.getCustomName().getString().startsWith("film:"));
        float yaw = Mth.rotLerp(pt, vulture.yBodyRotO, vulture.yBodyRot);
        double ahead = EYES_AHEAD * VultureEntity.MODEL_SCALE * vulture.getScale() / 16.0;
        vulture.attention.aim(vulture, pt, x - Mth.sin(yaw * Mth.DEG_TO_RAD) * ahead, z + Mth.cos(yaw * Mth.DEG_TO_RAD) * ahead, yaw,
                looks ? HEAD_TURN : 0.0);
        if (Math.abs(vulture.attention.headAim) > 1.0E-3) {      // eased out, never dropped
            turnY(getAnimationProcessor().getBone("neck_1"), vulture.attention.headAim * 0.25);
            turnY(getAnimationProcessor().getBone("neck_2"), vulture.attention.headAim * 0.3);
            turnY(getAnimationProcessor().getBone("head"), vulture.attention.headAim * 0.45);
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
