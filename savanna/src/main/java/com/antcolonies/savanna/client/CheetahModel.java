package com.antcolonies.savanna.client;

import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.animal.CheetahEntity;

import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import software.bernie.geckolib.animation.AnimationState;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.model.DefaultedEntityGeoModel;

/**
 * The cheetah's model (2026-12-21): Neon's one model in its two coats, its clips as made. Standing calm, sitting on its
 * lookout or lying awake, its neck and head turn toward what catches its eye ({@link CheetahEntity#attention}); in every other
 * clip (its long {@code lookout} too) and on the move its clips carry its head alone. On a block move it is drawn on the move's path, not its box.
 */
public class CheetahModel extends DefaultedEntityGeoModel<CheetahEntity> {
    /** Looking about only within this many blocks of the camera, how far forward of its middle its eyes are (model px), and its head's turn at most (degrees). */
    private static final double NEAR = 40.0, EYES_AHEAD = 13.0, HEAD_TURN = 50.0;
    private static final ResourceLocation CLASSIC = ResourceLocation.fromNamespaceAndPath(SavannaMod.MODID, "textures/entity/cheetah.png"),
            KING = ResourceLocation.fromNamespaceAndPath(SavannaMod.MODID, "textures/entity/cheetah_king.png");

    public CheetahModel() {
        super(ResourceLocation.fromNamespaceAndPath(SavannaMod.MODID, "cheetah"));
    }

    @Override
    public ResourceLocation getTextureResource(CheetahEntity cheetah) {
        return cheetah.coat() == CheetahEntity.COAT_KING ? KING : CLASSIC;
    }

    @Override
    public void setCustomAnimations(CheetahEntity cheetah, long instanceId, AnimationState<CheetahEntity> state) {
        super.setCustomAnimations(cheetah, instanceId, state);
        float pt = state.getPartialTick();
        double x = Mth.lerp(pt, cheetah.xo, cheetah.getX()), y = Mth.lerp(pt, cheetah.yo, cheetah.getY()), z = Mth.lerp(pt, cheetah.zo, cheetah.getZ());
        boolean onMove = cheetah.rider().play() != null;
        if (!onMove && Minecraft.getInstance().gameRenderer.getMainCamera().getPosition().distanceToSqr(x, y, z) > NEAR * NEAR) {
            cheetah.rider().notDrawn();
            return;
        }
        float yaw = Mth.rotLerp(pt, cheetah.yBodyRotO, cheetah.yBodyRot);
        StandTilt.nudge(getAnimationProcessor().getBone("root"), cheetah.rider().drawnShift(x, y, z, yaw, pt));
        byte doing = cheetah.doing();
        boolean looks = !cheetah.isDeadOrDying() && !cheetah.walking() && !onMove
                && !cheetah.duet().on() && !cheetah.stalking()
                && (doing == CheetahEntity.CALM || doing == CheetahEntity.SIT || doing == CheetahEntity.REST)
                && !(cheetah.getCustomName() != null && cheetah.getCustomName().getString().startsWith("film:"));
        double ahead = EYES_AHEAD * CheetahEntity.MODEL_SCALE * cheetah.getScale() / 16.0;
        cheetah.attention.aim(cheetah, pt, x - Mth.sin(yaw * Mth.DEG_TO_RAD) * ahead, z + Mth.cos(yaw * Mth.DEG_TO_RAD) * ahead, yaw,
                looks ? HEAD_TURN : 0.0);
        if (Math.abs(cheetah.attention.headAim) > 1.0E-3) {      // eased out, never dropped
            turnY(getAnimationProcessor().getBone("neck_upper"), cheetah.attention.headAim * 0.4);
            turnY(getAnimationProcessor().getBone("head"), cheetah.attention.headAim * 0.6);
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
