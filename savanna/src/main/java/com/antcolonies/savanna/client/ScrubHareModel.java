package com.antcolonies.savanna.client;

import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.animal.ScrubHareEntity;

import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import software.bernie.geckolib.animation.AnimationState;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.model.DefaultedEntityGeoModel;

/**
 * The scrub hare's model (2026-11-28): its clips as made ({@code tools/scrub_hare_models.py}); sitting up, or lying up with
 * its head raised, its neck and head turned toward what it watches ({@link ScrubHareEntity#attention}), shared between
 * the two (my picks). Grazing, washing, pressed flat or on the move, its clips carry its head alone.
 */
public class ScrubHareModel extends DefaultedEntityGeoModel<ScrubHareEntity> {
    /** Looking about only within this many blocks of the camera, how far forward of its middle its eyes are (model px), and its head's turn at most (degrees). */
    private static final double NEAR = 32.0, EYES_AHEAD = 4.5, HEAD_TURN = 60.0;

    public ScrubHareModel() {
        super(ResourceLocation.fromNamespaceAndPath(SavannaMod.MODID, "scrub_hare"));
    }

    @Override
    public void setCustomAnimations(ScrubHareEntity hare, long instanceId, AnimationState<ScrubHareEntity> state) {
        super.setCustomAnimations(hare, instanceId, state);
        float pt = state.getPartialTick();
        double x = Mth.lerp(pt, hare.xo, hare.getX()), y = Mth.lerp(pt, hare.yo, hare.getY()), z = Mth.lerp(pt, hare.zo, hare.getZ());
        if (Minecraft.getInstance().gameRenderer.getMainCamera().getPosition().distanceToSqr(x, y, z) > NEAR * NEAR) {
            return;
        }
        byte doing = hare.doing();
        boolean looks = !hare.isDeadOrDying() && !hare.walking() && (doing == ScrubHareEntity.CALM || doing == ScrubHareEntity.REST)
                && !(hare.getCustomName() != null && hare.getCustomName().getString().startsWith("film:"));
        float yaw = Mth.rotLerp(pt, hare.yBodyRotO, hare.yBodyRot);
        double ahead = EYES_AHEAD * ScrubHareEntity.MODEL_SCALE * hare.getScale() / 16.0;
        hare.attention.aim(hare, pt, x - Mth.sin(yaw * Mth.DEG_TO_RAD) * ahead, z + Mth.cos(yaw * Mth.DEG_TO_RAD) * ahead, yaw,
                looks ? HEAD_TURN : 0.0);
        if (Math.abs(hare.attention.headAim) > 1.0E-3) {      // eased out, never dropped
            turnY(getAnimationProcessor().getBone("neck"), hare.attention.headAim * 0.4);
            turnY(getAnimationProcessor().getBone("head"), hare.attention.headAim * 0.6);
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
