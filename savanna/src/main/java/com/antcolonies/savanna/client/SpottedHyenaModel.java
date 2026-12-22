package com.antcolonies.savanna.client;

import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.animal.SpottedHyenaEntity;

import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import software.bernie.geckolib.animation.AnimationState;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.model.DefaultedEntityGeoModel;

/**
 * The spotted hyena's model (2026-12-21): Neon's one model in its two coats, and the cub's dark one; its clips as made.
 * Standing calm, sitting or lying, its neck and head turn toward what catches its eye ({@link SpottedHyenaEntity#attention});
 * in every other clip and on the move its clips carry its head alone. On a block move it is drawn on the move's path.
 */
public class SpottedHyenaModel extends DefaultedEntityGeoModel<SpottedHyenaEntity> {
    /** Looking about only within this many blocks of the camera, how far forward of its middle its eyes are (model px), and its head's turn at most (degrees). */
    private static final double NEAR = 40.0, EYES_AHEAD = 14.0, HEAD_TURN = 50.0;
    private static final ResourceLocation OCHRE = coat("spotted_hyena"), ASH = coat("spotted_hyena_ash"), CUB = coat("spotted_hyena_cub");

    public SpottedHyenaModel() {
        super(ResourceLocation.fromNamespaceAndPath(SavannaMod.MODID, "spotted_hyena"));
    }

    private static ResourceLocation coat(String name) {
        return ResourceLocation.fromNamespaceAndPath(SavannaMod.MODID, "textures/entity/" + name + ".png");
    }

    @Override
    public ResourceLocation getTextureResource(SpottedHyenaEntity hyena) {
        return hyena.isCub() ? CUB : hyena.coat() == SpottedHyenaEntity.COAT_ASH ? ASH : OCHRE;
    }

    @Override
    public void setCustomAnimations(SpottedHyenaEntity hyena, long instanceId, AnimationState<SpottedHyenaEntity> state) {
        super.setCustomAnimations(hyena, instanceId, state);
        float pt = state.getPartialTick();
        double x = Mth.lerp(pt, hyena.xo, hyena.getX()), y = Mth.lerp(pt, hyena.yo, hyena.getY()), z = Mth.lerp(pt, hyena.zo, hyena.getZ());
        boolean onMove = hyena.rider().play() != null;
        if (!onMove && Minecraft.getInstance().gameRenderer.getMainCamera().getPosition().distanceToSqr(x, y, z) > NEAR * NEAR) {
            hyena.rider().notDrawn();
            return;
        }
        float yaw = Mth.rotLerp(pt, hyena.yBodyRotO, hyena.yBodyRot);
        StandTilt.nudge(getAnimationProcessor().getBone("root"), hyena.rider().drawnShift(x, y, z, yaw, pt));
        byte doing = hyena.doing();
        boolean looks = !hyena.isDeadOrDying() && !hyena.walking() && !onMove && !hyena.duet().on()
                && (doing == SpottedHyenaEntity.CALM || doing == SpottedHyenaEntity.SIT || doing == SpottedHyenaEntity.REST)
                && !(hyena.getCustomName() != null && hyena.getCustomName().getString().startsWith("film:"));
        double ahead = EYES_AHEAD * SpottedHyenaEntity.MODEL_SCALE * hyena.getScale() / 16.0;
        hyena.attention.aim(hyena, pt, x - Mth.sin(yaw * Mth.DEG_TO_RAD) * ahead, z + Mth.cos(yaw * Mth.DEG_TO_RAD) * ahead, yaw,
                looks ? HEAD_TURN : 0.0);
        if (Math.abs(hyena.attention.headAim) > 1.0E-3) {      // eased out, never dropped
            turnY(getAnimationProcessor().getBone("neck"), hyena.attention.headAim * 0.4);
            turnY(getAnimationProcessor().getBone("head"), hyena.attention.headAim * 0.6);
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
